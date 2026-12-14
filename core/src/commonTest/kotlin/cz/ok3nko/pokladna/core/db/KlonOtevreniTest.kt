package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Krok 7 end-to-end v PRODUKCI (docs/24 kap. 4, 7, 10 `KlonOtevreniTest`, `RestartRadyTest`). */
class KlonOtevreniTest {

    /** Obal čtení jen pro čtení počítá otevření (krok 7 nesmí otevřít žádný odložený soubor, bz S3). */
    private fun Otevirac.pocitejCteni(): () -> Int {
        var n = 0
        cteni = { puvodni ->
            { nazev ->
                n++
                puvodni(nazev)
            }
        }
        return { n }
    }

    @Test
    fun radek3NovaDbVedleOdlozenych() = sCore { adresar ->
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val cteni = o.pocitejCteni()
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        val r = c.krok7.rozhodnuti!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        assertFalse(r.trezorNedostupny)
        assertFalse(r.puvodniTelefonPovolen)
        assertEquals(0, o.trezor.zapisyZnacky, "značka se do vyřešení nezapisuje")
        assertEquals(0, cteni())
        inv.over(o.trezor)
        assertEquals(emptyList(), inv.nove)
    }

    /** Ř. 3 platí i při nedostupném trezoru: `NOVA_DB` + `TrezorNedostupny` + audit (op S1 2. kola 22). */
    @Test
    fun radek3SNedostupnymTrezorem() = sCore { adresar ->
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.NOVA_DB, c.krok7.rozhodnuti!!.duvod)
        assertTrue(c.krok7.rozhodnuti!!.trezorNedostupny)
        assertEquals(-34018, c.krok7.trezorNedostupny)
        assertEquals(listOf("TREZOR_NEDOSTUPNY|op=ZNACKA;kod=-34018"), c.udalosti())
    }

    @Test
    fun radek2Preskocit() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        assertNull(c.krok7.rozhodnuti)
        assertEquals(-34018, c.krok7.trezorNedostupny)
        assertFalse(c.krok7.uplny)
        assertEquals(StavZnacky.NEZJISTENO, c.krok7.znacka)
        assertEquals(listOf("TREZOR_NEDOSTUPNY|op=ZNACKA;kod=-34018"), inv.nove)
        assertEquals(0, o.trezor.zapisyZnacky)
        inv.over(o.trezor)
    }

    /** Výjimka trezoru v kroku 1a i v kroku 7 → `Nedostupny(KOD_VYJIMKA_TREZORU)`, ne `NeocekavanaChyba` (nález 14). */
    @Test
    fun vyjimkaTrezoru() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.hazet = setOf("znackaInstalace")
        val c = o.prod()
        assertEquals(KOD_VYJIMKA_TREZORU, c.krok7.trezorNedostupny)
        assertEquals(listOf("TREZOR_NEDOSTUPNY|op=ZNACKA;kod=$KOD_VYJIMKA_TREZORU"), c.udalosti())
        c.zavri()
        // krok 7: výjimka z existujeAlias (ř. 11)
        o.trezor.hazet = setOf("existujeAlias")
        val c2 = o.prod()
        assertNull(c2.krok7.rozhodnuti)
        assertEquals(KOD_VYJIMKA_TREZORU, c2.krok7.trezorNedostupny)
        assertTrue(c2.udalosti().contains("TREZOR_NEDOSTUPNY|op=ALIAS;kod=$KOD_VYJIMKA_TREZORU"))
    }

    @Test
    fun radek4NovaDbCiziZnacka() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        assertEquals(DuvodRozhodnuti.NOVA_DB, c.krok7.rozhodnuti!!.duvod)
        assertEquals(emptyList(), inv.nove)
        assertEquals(0, o.trezor.zapisyZnacky)
        inv.over(o.trezor)
    }

    @Test
    fun radek5JinaInstalace() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c.krok7.rozhodnuti!!.duvod)
        assertFalse(c.krok7.rozhodnuti!!.puvodniTelefonPovolen)
        assertEquals(listOf("KLON_INSTALACE|zjisteno;duvod=JINA_INSTALACE"), inv.nove)
        inv.over(o.trezor)
        c.zavri()
        // záznam zjištění se nezdvojí
        val c2 = o.prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c2.krok7.rozhodnuti!!.duvod)
        assertEquals(1, c2.udalosti().count { it.startsWith("KLON_INSTALACE") })
    }

    @Test
    fun radek6BeznyStart() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        assertNull(c.krok7.rozhodnuti)
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertTrue(c.krok7.uplny)
        assertEquals(emptyList(), inv.nove)
        assertEquals(0, o.trezor.zapisyZnacky)
        assertEquals(0, o.trezor.dotazyAlias)
        inv.over(o.trezor)
    }

    /** Ř. 7: první instalace zapíše značku; selhání → první konfigurace stojí, audit ZAPIS. */
    @Test
    fun radek7NovaInstalace() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        assertNull(c.krok7.rozhodnuti)
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(1, o.trezor.zapisyZnacky)
        assertEquals(Trezor.Nalezeno(c.driver.dbInfo().instalace), o.trezor.znackaInstalace(PROD))
        assertEquals(emptyList(), c.udalosti())
        c.zavri()
        // selhání zápisu
        val a2 = cesta(adresar, "b")
        platforma.mkdir(a2)
        val o2 = Otevirac(a2)
        o2.trezor.zapisUspeje = false
        val c2 = o2.prod()
        assertEquals(StavZnacky.CEKA_BLOKUJE, c2.krok7.znacka)
        assertEquals(listOf("TREZOR_NEDOSTUPNY|op=ZAPIS;kod=0"), c2.udalosti())
    }

    /** Ř. 8: pád mezi založením a zápisem značky – nenakonfigurováno, prázdná evidence. */
    @Test
    fun radek8BezKonfigurace() = sCore { adresar ->
        val inst = pripravProdukci(adresar)
        val o = Otevirac(adresar)
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        assertNull(c.krok7.rozhodnuti)
        assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
        assertEquals(listOf("TREZOR_ZNACKA_OBNOVENA|duvod=BEZ_KONFIGURACE"), inv.nove)
        inv.over(o.trezor)
    }

    /** Ř. 9: alias aktivního certifikátu existuje → značka + audit; `false` → jen opakovat (prodej běží). */
    @Test
    fun radek9Alias() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        assertNull(c.krok7.rozhodnuti)
        assertEquals(StavZnacky.CEKA_NEBLOKUJE, c.krok7.znacka)
        assertEquals(listOf("TREZOR_NEDOSTUPNY|op=ZAPIS;kod=0"), c.udalosti())
        c.zavri()
        o.trezor.zapisUspeje = true
        val inv = InvariantKroku7()
        val c2 = o.prod(haky = inv.haky())
        assertEquals(StavZnacky.ZAPSANA, c2.krok7.znacka)
        assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
        assertEquals(listOf("TREZOR_ZNACKA_OBNOVENA|duvod=ALIAS"), inv.nove)
        inv.over(o.trezor)
    }

    @Test
    fun radek10ZnackaChybi() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        val r = c.krok7.rozhodnuti!!
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, r.duvod)
        assertEquals(!o.uloziste().jeIos, r.puvodniTelefonPovolen) // [K1 A]: jen Android
        assertEquals(1, r.aktualniZ)
        assertEquals(2027, r.rok)
        assertEquals(listOf("KLON_INSTALACE|zjisteno;duvod=ZNACKA_CHYBI"), inv.nove)
        assertEquals(1, o.trezor.dotazyAlias)
        assertEquals(0, o.trezor.zapisyZnacky)
        inv.over(o.trezor)
    }

    @Test
    fun radek10BezCertifikatu() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(certifikat = false) }
        val o = Otevirac(adresar)
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, c.krok7.rozhodnuti!!.duvod)
        assertEquals(0, o.trezor.dotazyAlias)
    }

    @Test
    fun radek11AliasNedostupny() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nedostupny(-25300)
        val c = o.prod()
        assertNull(c.krok7.rozhodnuti)
        assertEquals(-25300, c.krok7.trezorNedostupny)
        assertEquals(StavZnacky.NEZJISTENO, c.krok7.znacka)
        assertEquals(listOf("TREZOR_NEDOSTUPNY|op=ALIAS;kod=-25300"), c.udalosti())
        assertEquals(0, o.trezor.zapisyZnacky)
    }

    /** Rate-limit `TREZOR_NEDOSTUPNY`: 86 399 s → ne, 86 400 s → ano, čas v budoucnosti → ano (bz N2, op N1). */
    @Test
    fun rateLimitNedostupny() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        suspend fun pocet(): Int = o.prod().let { c ->
            c.udalosti().count { it.startsWith("TREZOR_NEDOSTUPNY") }.also { c.zavri() }
        }
        assertEquals(1, pocet())
        o.hodiny.posun(86_399)
        assertEquals(1, pocet())
        o.hodiny.posun(1)
        assertEquals(2, pocet())
        o.hodiny.cas -= 2 * 86_400 // hodiny zpět: poslední záznam je v budoucnosti → zapsat
        assertEquals(3, pocet())
        // jiný kód = jiný detail
        o.trezor.znacka = Trezor.Nedostupny(-1)
        assertEquals(4, pocet())
    }

    /** K5 A: ≥ 4 záznamy za 96 h + neprázdná evidence → blokace prodeje; přechodný kód jen varuje. */
    @Test
    fun k5DlouhodobaNedostupnost() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        repeat(3) {
            val k = o.krok7Prod()
            assertFalse(k.dlouhodobe)
            assertFalse(k.k5Blokuje)
            o.hodiny.posun(86_400)
        }
        val k = o.krok7Prod()
        assertTrue(k.dlouhodobe)
        assertTrue(k.k5Blokuje)
        o.trezor.prechodneKody = setOf(-34018)
        val k2 = o.krok7Prod()
        assertTrue(k2.dlouhodobe)
        assertFalse(k2.k5Blokuje)
        // trezor zase dostupný → bez K5
        o.trezor.prechodneKody = emptySet()
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val k3 = o.krok7Prod()
        assertFalse(k3.dlouhodobe)
        assertFalse(k3.k5Blokuje)
    }

    /** K5 A: prázdná evidence → nikdy blokace; trvale nezapsaná značka (ř. 9) blokuje. */
    @Test
    fun k5PrazdnaEvidenceAZnacka() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        repeat(4) {
            o.krok7Prod()
            o.hodiny.posun(86_400)
        }
        val k = o.krok7Prod()
        assertTrue(k.dlouhodobe)
        assertFalse(k.k5Blokuje)
        // ř. 9 se selhávajícím zápisem značky
        val a2 = cesta(adresar, "z")
        platforma.mkdir(a2)
        pripravProdukci(a2) { it.provoz() }
        val o2 = Otevirac(a2)
        o2.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        o2.trezor.zapisUspeje = false
        repeat(3) {
            assertFalse(o2.krok7Prod().k5Blokuje)
            o2.hodiny.posun(86_400)
        }
        val k2 = o2.krok7Prod()
        assertEquals(StavZnacky.CEKA_NEBLOKUJE, k2.znacka)
        assertTrue(k2.znackaDlouhodobe)
        assertTrue(k2.k5Blokuje)
    }

    /** iOS přeinstalace (Keychain přežije, DB ne): onboarding ZALOZIT + cizí značka → `NOVA_DB` (ř. 4). */
    @Test
    fun preinstalaceIosAAndroid() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("znacka-predchozi-instalace")
        assertEquals(DuvodRozhodnuti.NOVA_DB, o.krok7Prod().rozhodnuti!!.duvod)
        // Android přeinstalace: KeyStore smazán s aplikací → ř. 7, nic nezjistí (řeší onboarding PR 5)
        val a2 = cesta(adresar, "a")
        platforma.mkdir(a2)
        val o2 = Otevirac(a2)
        val k = o2.krok7Prod()
        assertNull(k.rozhodnuti)
        assertEquals(1, o2.trezor.zapisyZnacky)
    }

    // --- restart řady (docs/24 kap. 6) ---

    @Test
    fun restartRady() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(trzeb = 5) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 10), StavRady(2026, 1, 999), StavRady(2027, 2, 50))
        val inv = InvariantKroku7()
        val c = o.prod(haky = inv.haky())
        val r = c.krok7.rozhodnuti!!
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r.duvod)
        assertEquals(listOf(RozdilRady(2027, 1, 5, 10)), r.rozdily)
        assertFalse(r.puvodniTelefonPovolen)
        assertEquals(emptyList(), inv.nove)
        inv.over(o.trezor)
        c.zavri()
        // trezor pozadu → OK
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 3))
        assertNull(o.krok7Prod().rozhodnuti)
        // osamělý odlehlý rok se ignoruje
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2099, 1, 1))
        assertNull(o.krok7Prod().rozhodnuti)
    }

    @Test
    fun restartBezPodporyNedostupnyAHodiny() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 10))
        // Android bez stavů (K6 A až PR 7): cteniStavu == 0
        o.trezor.podpora = false
        assertNull(o.krok7Prod().rozhodnuti)
        assertEquals(0, o.trezor.cteniStavu)
        o.trezor.podpora = true
        // nevěrohodné hodiny → přeskočit (prodej zastaví kontrola hodin PR 5)
        val cas = o.hodiny.cas
        o.hodiny.cas = 4_200_000_000L
        assertNull(o.krok7Prod().rozhodnuti)
        assertEquals(0, o.trezor.cteniStavu)
        o.hodiny.cas = cas
        // stavy nedostupné → audit, TrezorNedostupny
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        val k = o.krok7Prod()
        assertNull(k.rozhodnuti)
        assertEquals(-7, k.trezorNedostupny)
        assertFalse(k.uplny)
        assertTrue(udalostiProdukce(adresar).contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=-7"))
    }

    /** Ř. 9 → kontrola řady (restart i po obnovené značce). */
    @Test
    fun restartPoRadku9() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 10))
        val k = o.krok7Prod()
        assertEquals(DuvodRozhodnuti.RESTART_RADY, k.rozhodnuti!!.duvod)
        assertEquals(StavZnacky.ZAPSANA, k.znacka)
    }

    @Test
    fun neZakladatBezDb() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.otevri(PROD, zalozeni = Zalozeni.NEZAKLADAT)
        assertEquals(0, o.trezor.zapisyZnacky)
    }
}
