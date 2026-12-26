package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zaloha.NahledObnovy
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.core.zaloha.ObnovaZalohyDb
import cz.ok3nko.pokladna.core.zaloha.VysledekObnovy
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Volba Z na iPhonu v PRODUKCI (docs/54 kap. 7.3, R-Z1; Q4 A): trezor, který systém může vrátit do staršího stavu
 * (`muzeVratitStarsiStav`), dělá **každou** volbu Z neúplnou – bez návrhu, s povinným potvrzením a se zápisem ve
 * stávajícím tvaru (`neuplna=1`, žádný nový klíč). Bez příznaku (Android) beze změny. R-Z2: DB v záloze telefonu.
 */
class VolbaZTest {
    private fun iPhone(adresar: String) = Otevirac(adresar, trezor = FakeTrezor(produkcni = true, staryStav = true))

    private fun overNeuplnou(v: VolbaZVysledek.Volba, popis: String) {
        assertEquals(listOf<Neuplnost>(Neuplnost.TrezorMuzeBytStary), v.neuplnost, popis)
        assertFalse(v.uplne, popis)
        assertNull(v.navrhZ(), "$popis: Z se nenavrhuje")
        assertTrue(v.volnaZ.isNotEmpty(), "$popis: Z jde vybrat ručně")
    }

    /** Bez potvrzení nic nezapíše, s potvrzením projde a záznam volby nese `neuplna=1` bez nové hodnoty `duvod`. */
    private suspend fun PokladnaCore.zvolSPotvrzenim(r: RozhodnutiZarizeni?, puvodniProdava: Boolean?, popis: String) {
        val v = volba(r)
        overNeuplnou(v, popis)
        val z = v.volnaZ.first()
        val pred = udalosti()
        val bez = zvolZ(v, z, NOVE_ID, OdpovediVolby(puvodniProdava, false))
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, bez, popis)
        assertEquals(pred, udalosti(), "$popis: odmítnutá volba nic nezapíše")
        assertEquals(ZmenaZVysledek.Zmeneno(true), zvolZ(v, z, NOVE_ID, OdpovediVolby(puvodniProdava, true)), popis)
        assertEquals(z.toLong(), zDb(), popis)
        val zaznam = udalosti().last { "z=" in it }
        assertTrue(";neuplna=1" in zaznam, "$popis: $zaznam")
        val duvod = Regex("duvod=([A-Z_]+)").find(zaznam)?.groupValues?.get(1)
        assertEquals(r?.duvod?.name, duvod, "$popis: $zaznam")
    }

    @Test
    fun prvniKonfiguraceNaIPhonu() = sCore { adresar ->
        val c = iPhone(adresar).prod()
        assertNull(c.rozhodnutiZarizeni.value)
        val v = c.volba(null)
        overNeuplnou(v, "první konfigurace")
        val pred = c.udalosti()
        val bez = c.konfigurace.zalozPokladnu(v, UDAJE, 3, OdpovediOnboardingu(false, RucniVylouceni()), emptySet())
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, bez)
        assertNull(c.zDb())
        assertEquals(pred, c.udalosti())
        val onb = OdpovediOnboardingu(false, RucniVylouceni(), potvrzeniNeuplne = true)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 3, onb, emptySet()))
        assertEquals(3L, c.zDb())
        assertEquals(
            listOf("ZMENA_POKLADNY|konce;rady=;neuplna=1", "ZMENA_POKLADNY|prvni;z=->3;drivePouzivano=0;neuplna=1"),
            c.udalosti().takeLast(2),
        )
    }

    /** Onboarding s `NOVA_DB` (docs/54 kap. 7.2 ř. 2): starší trezor nezná Z použité po záloze, jen potvrzení. */
    @Test
    fun onboardingPoObnoveIPhonu() = sCore { adresar ->
        pripravProdukci(adresar)
        val o = iPhone(adresar)
        o.trezor.znacka = Trezor.Nalezeno(CIZI)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 2, 9))
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        overNeuplnou(v, "onboarding NOVA_DB")
        assertFalse(2 in v.volnaZ, "Z z trezoru")
        val pred = c.udalosti()
        val bez = OdpovediOnboardingu(false, RucniVylouceni())
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.konfigurace.zalozPokladnu(v, UDAJE, 3, bez, emptySet()))
        assertEquals(pred, c.udalosti())
        val s = OdpovediOnboardingu(false, RucniVylouceni(), potvrzeniNeuplne = true)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 3, s, emptySet()))
        val (konce, volba) = c.udalosti().takeLast(2)
        assertEquals("ZMENA_POKLADNY|konce;rady=2720000009;neuplna=1", konce)
        assertEquals(
            "ROZHODNUTI_ZARIZENI|situace=${r.situace};duvod=NOVA_DB;volba=NOVE_Z;z=->3;drivePouzivano=0;neuplna=1",
            volba,
        )
    }

    /** Zadané poslední číslo (VS poslední QR platby) Z tvrdě vyloučí; potvrzení je potřeba i s ním. */
    @Test
    fun posledniCisloVylouciZAlePotvrzeniTrva() = sCore { adresar ->
        val c = iPhone(adresar).prod()
        val rucne = RucniVylouceni(posledniCislo = "2740000123")
        val v = c.volba(null, rucne)
        overNeuplnou(v, "s posledním číslem")
        assertFalse(4 in v.volnaZ)
        val bez = OdpovediOnboardingu(true, rucne)
        val s = OdpovediOnboardingu(true, rucne, potvrzeniNeuplne = true)
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.konfigurace.zalozPokladnu(v, UDAJE, 4, s, emptySet()))
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.konfigurace.zalozPokladnu(v, UDAJE, 5, bez, emptySet()))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 5, s, emptySet()))
        assertEquals(
            "ZMENA_POKLADNY|prvni;z=->5;drivePouzivano=1;neuplna=1;posledni=2740000123",
            c.udalosti().last(),
        )
    }

    @Test
    fun klonARestartRadyNaIPhonu() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = iPhone(adresar)
        o.trezor.znacka = Trezor.Nalezeno(CIZI)
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, r.duvod)
        c.zvolSPotvrzenim(r, puvodniProdava = true, "klon")
        // změna v nastavení (bez rozhodnutí)
        assertNull(c.rozhodnutiZarizeni.value)
        c.zvolSPotvrzenim(null, puvodniProdava = null, "nastavení")
        // restart řady: trezor má víc než DB
        val z = checkNotNull(c.zDb()).toInt()
        c.zavri()
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, z, 9))
        val c2 = o.prod()
        val r2 = assertNotNull(c2.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r2.duvod)
        c2.zvolSPotvrzenim(r2, puvodniProdava = null, "restart řady")
    }

    /**
     * Nová DB s nakonfigurovanou pokladnou: na iPhonu stávající Z nezůstane ani po potvrzení (volba není nikdy úplná,
     * docs/25 kap. 6.1 podmínka c); na Androidu zůstat smí (`PrvniKonfiguraceTest.novaDbStavajiciZ`).
     */
    @Test
    fun novaDbNaIPhonuStavajiciZNepodrzi() = sCore { adresar ->
        pripravProdukci(adresar) { it.pokladna(1) }
        val o = iPhone(adresar)
        o.trezor.znacka = Trezor.Nalezeno(CIZI)
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        assertFalse(1 in v.volnaZ)
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 1, ID_POKL, OdpovediVolby(null, true)))
        c.zvolSPotvrzenim(r, puvodniProdava = null, "nová DB")
    }

    /** Ostatní důvody neúplnosti zůstávají vedle nového; v PLAYGROUNDU se nevolí ani na iPhonu. */
    @Test
    fun ostatniDuvodyZustavaji() = sCore { adresar ->
        val o = iPhone(adresar)
        o.trezor.stavyVysledek = Trezor.Nedostupny(-9)
        val c = o.prod()
        assertEquals(
            setOf(Neuplnost.TrezorMuzeBytStary, Neuplnost.TrezorNedostupny(-9)),
            c.volba(null).neuplnost.toSet(),
        )
        c.zavri()
        assertEquals(VolbaZVysledek.Neaktualni, iPhone(adresar).ok().nactiVolbuZ())
    }

    /** Regrese Androidu: bez příznaku je volba úplná, navrhuje Z, projde bez potvrzení a zápis je beze změny. */
    @Test
    fun bezPriznakuBezeZmeny() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val v = c.volba(null)
        assertTrue(v.uplne, "${v.neuplnost}")
        val z = assertNotNull(v.navrhZ())
        val onb = OdpovediOnboardingu(false, RucniVylouceni())
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, z, onb, emptySet()))
        assertEquals("ZMENA_POKLADNY|prvni;z=->$z;drivePouzivano=0", c.udalosti().last())
    }

    /** Výjimka z vlastnosti trezoru = neúplná volba (fail-closed); log nenese zprávu výjimky. */
    @Test
    fun vyjimkaTrezoruJeNeuplna() = sCore { adresar ->
        val log = Zachyt()
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(log))))
        o.trezor.hazet = setOf("muzeVratitStarsiStav")
        overNeuplnou(o.prod().volba(null), "výjimka")
        assertTrue(log.zaznamy.any { "ze zálohy telefonu" in it }, "příčina je v logu")
        assertTrue(log.zaznamy.none { FakeTrezor.TAJEMSTVI in it })
    }

    /** Záznamy volby z iPhonu projdou validátorem obnovy na Androidu; po obnově je Z z iPhonu vyloučené. */
    @Test
    fun zalohaZIPhonuSeObnoviNaAndroidu() = sCore { adresar ->
        val o = iPhone(adresar)
        val c = o.prod()
        val onb = OdpovediOnboardingu(false, RucniVylouceni(), potvrzeniNeuplne = true)
        val zalozeno = c.konfigurace.zalozPokladnu(c.volba(null), UDAJE, 3, onb, emptySet())
        assertEquals(ZmenaZVysledek.Zmeneno(true), zalozeno)
        val v = c.volba(null, RucniVylouceni(setOf(6), "2750000001"))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 7, NOVE_ID, OdpovediVolby(null, true)))
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore // platforma bez balení
        val novy = platforma.novyAdresar()
        try {
            val android = Otevirac(novy, o.hodiny)
            android.prod().zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), PROD, o.hodiny, 0, null)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token))
            val po = android.prod()
            val r = assertNotNull(po.rozhodnutiZarizeni.value)
            assertEquals(DuvodRozhodnuti.OBNOVA, r.duvod)
            val volba = po.volba(r)
            assertFalse(Neuplnost.TrezorMuzeBytStary in volba.neuplnost, "Android")
            for (z in listOf(5, 6, 7)) assertFalse(z in volba.volnaZ, "Z $z")
            po.zavri()
            // táž obnova na iPhonu je navíc neúplná (R-Z3)
            val druhyIPhone = iPhone(novy).also { it.hodiny.cas = o.hodiny.cas }
            val naIPhonu = druhyIPhone.prod()
            val rr = assertNotNull(naIPhonu.rozhodnutiZarizeni.value)
            assertEquals(DuvodRozhodnuti.OBNOVA, rr.duvod)
            naIPhonu.zvolSPotvrzenim(rr, puvodniProdava = null, "obnova")
            naIPhonu.zavri()
            val vyresena = druhyIPhone.prod()
            assertNull(vyresena.rozhodnutiZarizeni.value, "příznak čekající volby je smazaný")
            vyresena.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }

    /** R-Z2: nevyloučená DB = trvalé upozornění jen v PRODUKCI, prodej neblokuje a po opravě zmizí. */
    @Test
    fun dbVZalozeTelefonuUpozorni() = sCore { adresar ->
        val o = Otevirac(adresar, dbVZaloze = true)
        val c = o.prod()
        val u = UpozorneniPriOtevreni.DbVZalozeTelefonu
        assertTrue(u in c.upozorneni.value)
        c.potvrd(u)
        assertTrue(u in c.upozorneni.value, "trvalé nejde potvrdit")
        c.zavri()
        o.dbVZaloze = false
        assertFalse(u in o.prod().upozorneni.value)
        o.dbVZaloze = true
        assertFalse(u in o.ok().upozorneni.value, "PLAYGROUND")
    }

    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += message
        }
    }

    private companion object {
        const val CIZI = "cizi-znacka"
        const val NOVE_ID = "MOBIL-NEW1"
        val UDAJE = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
    }
}
