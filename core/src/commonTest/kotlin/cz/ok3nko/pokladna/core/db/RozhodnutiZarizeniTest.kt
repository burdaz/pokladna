package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import cz.ok3nko.pokladna.core.zarizeni.ZarizeniNeovereneException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Rozhodnutí o zařízení v API (docs/24 kap. 2.1, 7, 8, 10): `ZapisZnackyTest`, `PotvrzeniZarizeniTest`,
 * `RozhodnutiSoubehTest`, upozornění a blokace prodeje (PR 5 `overZarizeniProProdej`).
 */
class RozhodnutiZarizeniTest {

    // --- zápis značky (op N-V1, N-S1) ---

    /** `NOVA_DB` → `zkusZapsatZnacku` odmítne bez volání trezoru, rozhodnutí trvá i po dalším otevření. */
    @Test
    fun zapisZnackyPriRozhodnutiOdmitnut() = sCore { adresar ->
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertFalse(c.zkusZapsatZnacku())
        assertEquals(0, o.trezor.zapisyZnacky)
        assertSame(r, c.rozhodnutiZarizeni.value)
        assertFailsWith<ZarizeniNeovereneException> { c.overZarizeniProProdej() }
        c.zavri()
        assertEquals(DuvodRozhodnuti.NOVA_DB, o.krok7Prod().rozhodnuti!!.duvod)
    }

    /** Ř. 7 `false` → první konfigurace (prodej) stojí; `zkusZapsatZnacku` zkusí znovu a odblokuje. */
    @Test
    fun radek7ZnackaCeka() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        assertEquals(listOf(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = true)), c.upozorneni.value)
        assertFailsWith<ZarizeniNeovereneException> { c.overZarizeniProProdej() }
        assertFalse(c.zkusZapsatZnacku())
        o.trezor.zapisUspeje = true
        assertTrue(c.zkusZapsatZnacku())
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(emptyList(), c.upozorneni.value)
        c.overZarizeniProProdej()
        assertEquals(Trezor.Nalezeno(c.driver.dbInfo().instalace), o.trezor.znackaInstalace(PROD))
    }

    /** Ř. 9 `false` → prodej povolen (jen opakovat), další `otevri` z registru zkusí znovu (s auditem ALIAS). */
    @Test
    fun radek9OpakovaniZRegistru() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        assertEquals(listOf(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = false)), c.upozorneni.value)
        c.overZarizeniProProdej()
        o.trezor.zapisUspeje = true
        val c2 = o.prod() // instance z registru
        assertSame(c, c2)
        assertEquals(StavZnacky.ZAPSANA, c2.krok7.znacka)
        assertEquals(emptyList(), c2.upozorneni.value)
        assertTrue(c2.udalosti().contains("TREZOR_ZNACKA_OBNOVENA|duvod=ALIAS"))
    }

    // --- potvrzení „tentýž telefon“ [K1 A] ---

    @Test
    fun potvrzeniPuvodnihoTelefonu() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        if (!r.puvodniTelefonPovolen) { // iOS: volba se nenabízí
            assertIs<PotvrzeniZarizeni.Chyba>(c.potvrdPuvodniTelefon(r))
            assertEquals(0, o.trezor.zapisyZnacky)
            return@sCore
        }
        var auditPredZapisem: Boolean? = null
        var rozhodnutiPriZapisu: Any? = Unit
        o.trezor.priZapisuZnacky = {
            auditPredZapisem = c.udalosti().any { it.startsWith("ROZHODNUTI_ZARIZENI") }
            rozhodnutiPriZapisu = c.rozhodnutiZarizeni.value
        }
        val p = c.potvrdPuvodniTelefon(r)
        assertEquals(true, auditPredZapisem, "značka až po commitu auditu")
        assertNull(rozhodnutiPriZapisu, "značka až po zrušení rozhodnutí")
        assertEquals(PotvrzeniZarizeni.Potvrzeno(true), p)
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
        assertEquals(inst, c.driver.dbInfo().instalace, "instalace se u PUVODNI nemění")
        val u = c.udalosti()
        assertTrue(
            u.any {
                it.startsWith("ROZHODNUTI_ZARIZENI|situace=") &&
                    it.endsWith(";duvod=ZNACKA_CHYBI;volba=PUVODNI")
            },
        )
        c.overZarizeniProProdej()
        // r už není aktuální
        assertEquals(PotvrzeniZarizeni.Neaktualni, c.potvrdPuvodniTelefon(r))
        c.zavri()
        // po vyřešení ř. 6 (značka zapsaná)
        assertNull(o.krok7Prod().rozhodnuti)
    }

    /** Trezor `false` → `Potvrzeno(false)`, prodej stojí; po restartu `ZNACKA_CHYBI` znovu (fail-closed). */
    @Test
    fun potvrzeniSeZnackouNezapsanou() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        o.trezor.zapisUspeje = false
        if (!r.puvodniTelefonPovolen) { // iOS: volba se nenabízí → Chyba, nic se nezapíše
            iosOdmitne(o, c, r)
            return@sCore
        }
        assertEquals(PotvrzeniZarizeni.Potvrzeno(false), c.potvrdPuvodniTelefon(r))
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        assertFailsWith<ZarizeniNeovereneException> { c.overZarizeniProProdej() }
        assertTrue(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = true) in c.upozorneni.value)
        c.zavri()
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
    }

    /** Změna aliasu nebo značky mezi detekcí a potvrzením → `Neaktualni`, nic se nezapíše (op S7). */
    @Test
    fun potvrzeniSeZmenouVstupu() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        if (!r.puvodniTelefonPovolen) {
            iosOdmitne(o, c, r)
            return@sCore
        }
        // [K2 A]: alias se s nevyřešeným klonem nezjišťuje → změna aliasu výsledek nemění; značka ano
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        assertEquals(PotvrzeniZarizeni.Neaktualni, c.potvrdPuvodniTelefon(r))
        assertSame(r, c.rozhodnutiZarizeni.value)
        assertEquals(0, o.trezor.zapisyZnacky)
        assertTrue(c.udalosti().none { it.startsWith("ROZHODNUTI_ZARIZENI") })
        // změna aktivního certifikátu **mezi** čtením trezoru a transakcí (op 7, tester 4) → Neaktualni
        o.trezor.znacka = Trezor.Chybi
        o.trezor.priCteniZnacky = {
            o.trezor.priCteniZnacky = null
            val t = TestDb(c.driver, PROD)
            t.sql("UPDATE certifikat SET aktivni = 0")
            t.certifikat("eet-prod-00000000000000aa", aktivni = true)
        }
        assertEquals(PotvrzeniZarizeni.Neaktualni, c.potvrdPuvodniTelefon(r))
        assertSame(r, c.rozhodnutiZarizeni.value)
        assertTrue(c.udalosti().none { it.startsWith("ROZHODNUTI_ZARIZENI") })
        // vstupy zase odpovídají (certifikát se čte znovu) → potvrzení projde
        assertIs<PotvrzeniZarizeni.Potvrzeno>(c.potvrdPuvodniTelefon(r))
    }

    /** iOS: „původní telefon“ se nenabízí → `Chyba(IllegalArgumentException)`, rozhodnutí trvá, nic se nezapíše. */
    private suspend fun iosOdmitne(
        o: Otevirac,
        c: cz.ok3nko.pokladna.core.PokladnaCore,
        r: cz.ok3nko.pokladna.core.RozhodnutiZarizeni,
    ) {
        assertTrue(o.uloziste().jeIos)
        assertEquals(PotvrzeniZarizeni.Chyba("IllegalArgumentException"), c.potvrdPuvodniTelefon(r))
        assertSame(r, c.rozhodnutiZarizeni.value)
        assertEquals(0, o.trezor.zapisyZnacky)
        assertTrue(c.udalosti().none { it.startsWith("ROZHODNUTI_ZARIZENI") })
        assertFailsWith<ZarizeniNeovereneException> { c.overZarizeniProProdej() }
    }

    @Test
    fun potvrzeniZavrenoAChyba() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        if (r.puvodniTelefonPovolen) {
            c.zavri()
            assertEquals(PotvrzeniZarizeni.Zavreno, c.potvrdPuvodniTelefon(r))
        } else {
            iosOdmitne(o, c, r)
            c.zavri()
            assertEquals(PotvrzeniZarizeni.Chyba("IllegalArgumentException"), c.potvrdPuvodniTelefon(r))
        }
        // jiná volba než ZNACKA_CHYBI (require) → Chyba
        val a2 = cesta(adresar, "nova")
        platforma.mkdir(a2)
        odlozProdukci(a2)
        val c2 = Otevirac(a2).prod()
        assertEquals(
            PotvrzeniZarizeni.Chyba("IllegalArgumentException"),
            c2.potvrdPuvodniTelefon(c2.rozhodnutiZarizeni.value!!),
        )
    }

    // --- registr a souběh (op S6, N-N1) ---

    /** Úplný běh se z registru nepřepočítá; běh s `Nedostupny` ano; stabilní instance. */
    @Test
    fun registrAStabilniInstance() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        val cteni = o.trezor.cteniZnacky
        assertSame(c, o.prod())
        assertEquals(cteni, o.trezor.cteniZnacky, "úplný běh se nepřepočítá")
        assertSame(r, c.rozhodnutiZarizeni.value)
        c.zavri()
        // ř. 3 s nedostupným trezorem: běh neúplný → z registru znovu; stejná situace = tatáž instance
        val a2 = cesta(adresar, "b")
        platforma.mkdir(a2)
        odlozProdukci(a2)
        val o2 = Otevirac(a2)
        o2.trezor.znacka = Trezor.Nedostupny(-34018)
        val c2 = o2.prod()
        val r2 = c2.rozhodnutiZarizeni.value!!
        assertTrue(r2.trezorNedostupny)
        val cteni2 = o2.trezor.cteniZnacky
        o2.prod()
        assertTrue(o2.trezor.cteniZnacky > cteni2)
        assertSame(r2, c2.rozhodnutiZarizeni.value)
        // změní se jen trezorNedostupny → nová instance
        o2.trezor.znacka = Trezor.Chybi
        o2.prod()
        val r3 = c2.rozhodnutiZarizeni.value!!
        assertNotSame(r2, r3)
        assertFalse(r3.trezorNedostupny)
        assertEquals(DuvodRozhodnuti.NOVA_DB, r3.duvod)
        assertTrue(c2.krok7.uplny)
    }

    /** Souběh `potvrd` + `otevri` + `zavri`: nejvýš jeden audit vyřešení. */
    @Test
    fun soubehPotvrzeni() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        val v = realne {
            coroutineScope {
                listOf(
                    async { c.potvrdPuvodniTelefon(r) },
                    async { c.potvrdPuvodniTelefon(r) },
                    async { o.otevri(PROD) },
                    async { c.zavri() },
                ).awaitAll()
            }
        }
        val potvrzeni = v.take(2)
        assertTrue(potvrzeni.count { it is PotvrzeniZarizeni.Potvrzeno } <= 1, "$potvrzeni")
        if (!r.puvodniTelefonPovolen) { // iOS: obě volání odmítnuta
            assertEquals(List(2) { PotvrzeniZarizeni.Chyba("IllegalArgumentException") }, potvrzeni)
            assertEquals(0, o.trezor.zapisyZnacky)
        }
        assertTrue(v[2] is OtevreniVysledek.Ok)
        assertTrue(udalostiProdukce(adresar).count { it.startsWith("ROZHODNUTI_ZARIZENI") } <= 1)
    }

    // --- K5 A a upozornění ---

    @Test
    fun upozorneniTrezoruAK5() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        repeat(3) {
            val c = o.prod()
            assertEquals(
                listOf(UpozorneniPriOtevreni.TrezorNedostupny(-34018)),
                c.upozorneni.value.filter {
                    it.trvale
                },
            )
            c.overZarizeniProProdej() // ř. 2 prodej neblokuje
            c.zavri()
            o.hodiny.posun(86_400)
        }
        val c = o.prod()
        assertTrue(
            UpozorneniPriOtevreni.TrezorNedostupny(-34018, dlouhodobe = true, blokuje = true) in c.upozorneni.value,
        )
        assertFailsWith<ZarizeniNeovereneException> { c.overZarizeniProProdej() }
        // trezor znovu dostupný → z registru znovu, upozornění zmizí
        o.trezor.znacka = Trezor.Nalezeno(c.driver.dbInfo().instalace)
        assertSame(c, o.prod())
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.TrezorNedostupny })
        c.overZarizeniProProdej()
        assertTrue(UpozorneniPriOtevreni.TrezorNedostupny(1).trvale)
        assertTrue(UpozorneniPriOtevreni.ZnackaNezapsana(false).trvale)
    }

    /** Playground nic neblokuje ani nehlásí (kap. 9, op 8): odložená DB playgroundu, selhávající zápis značky. */
    @Test
    fun playgroundNeblokuje() = sCore { adresar ->
        platforma.zapis(cesta(adresar, SouborDb(EetEnvironment.PLAYGROUND).odlozeny(1, 1).nazev), ByteArray(10))
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        val c = o.ok()
        assertNull(c.rozhodnutiZarizeni.value)
        c.overZarizeniProProdej()
        assertTrue(
            c.upozorneni.value.none {
                it is UpozorneniPriOtevreni.ZnackaNezapsana ||
                    it is UpozorneniPriOtevreni.TrezorNedostupny
            },
        )
        c.zavri()
        o.trezor.znacka = Trezor.Chybi // zápis selže → v PG stále bez upozornění
        val c2 = o.ok()
        assertEquals(StavZnacky.CEKA_NEBLOKUJE, c2.krok7.znacka)
        assertTrue(c2.upozorneni.value.none { it is UpozorneniPriOtevreni.ZnackaNezapsana }, "${c2.upozorneni.value}")
        c2.overZarizeniProProdej()
    }
}
