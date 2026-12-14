package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [MERGE] Kontrola proti trezoru (docs/25 kap. 3.3, 3.4, 5.3; docs/24 kap. 14 ř. 3, 8, 17):
 * (b) `n ≤ posledni` v trezoru, T2a, K5 stavů v běhu, fail-closed `TREZOR_BEZ_PODPORY`.
 */
class PrideleniTrezorTest {

    private val restartAudit = Regex("^RESTART_RADY\\|zjisteno;rok=2027;z=1;vDb=\\d+;vTrezoru=\\d+$")

    /** (b) odmítne: žádné číslo ani prázdná řada, audit, rozhodnutí RESTART_RADY; další prodej stojí. */
    @Test
    fun prideleniOdmitneNizsiNezTrezor() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        assertNull(c.rozhodnutiZarizeni.value)
        // stav řady se načte až při 1. prodeji v běhu (krok 7 ho při otevření v trezoru neviděl)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 5))
        assertEquals(ProdejVysledek.RestartRady, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        overRestart(c, RozdilRady(2027, 1, null, 5))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM ciselna_rada"), "ani prázdná řada nevznikla")
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
        for (v in listOf(
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
            c.prodej.rezervujQr(listOf(pol()), h(4_500)),
        )) {
            assertEquals(ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI), v)
        }
    }

    /** Ř. 17 [MERGE]: (b) i po potlačení `CIZI_ZNACKA` (krok 7 restart nekontroluje). */
    @Test
    fun poPotlaceniCiziZnacky() = sCore { adresar ->
        val (o, c) = potlacenaCiziZnacka(adresar, rezervace = false)
        assertNull(c.rozhodnutiZarizeni.value)
        val v = c.prodej.prodejHotove(listOf(pol()), h(4_500))
        assertEquals(ProdejVysledek.RestartRady, v)
        overRestart(c, RozdilRady(2027, 1, 1, 5))
        assertEquals(1L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"), "číslo nevzniklo")
        // další prodej zastaví už overZarizeniProProdej, audit se neopakuje
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI),
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        )
        assertEquals(1, c.udalosti().count { restartAudit.matches(it) })
        assertEquals(0, o.trezor.zapisyStavu)
    }

    /** Ř. 17 [MERGE]: (b) i po `potvrdPuvodniTelefon`. */
    @Test
    fun poPotvrzeniPuvodnihoTelefonu() = sCore { adresar ->
        val c = potvrzenyTelefon(adresar, rezervace = false) ?: return@sCore
        assertEquals(ProdejVysledek.RestartRady, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        overRestart(c, RozdilRady(2027, 1, 1, 5))
    }

    /** T2a [MERGE] (oponent 3): rezervace ze starší kopie DB (DB 5, trezor 10) → `RestartRady` na obou cestách. */
    @Test
    fun zaplacenoQrKontrolujeTrezorPoPotlaceni() = sCore { adresar ->
        val (_, c) = potlacenaCiziZnacka(adresar, rezervace = true)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr("2710000005", h(10_000), h(0)))
        overRestart(c, RozdilRady(2027, 1, 5, 10))
        assertEquals(listOf("REZERVOVANO"), c.driver.radky("SELECT stav FROM cislo_dokladu WHERE poradi = 5", 1))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba WHERE porad_cis = '2710000005'"))
    }

    @Test
    fun zaplacenoQrKontrolujeTrezorPoPotvrzeni() = sCore { adresar ->
        val c = potvrzenyTelefon(adresar, rezervace = true) ?: return@sCore
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr("2710000005", h(10_000), h(0)))
        overRestart(c, RozdilRady(2027, 1, 5, 10))
    }

    /** Jiný rok nebo jiné Z v trezoru prodeji nevadí; po prodeji se stav zapíše. */
    @Test
    fun jinyRokAJineZNevadi() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 2, 50), StavRady(2026, 1, 50))
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        assertEquals("2710000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        realne { c.stavRady.dokonci() }
        assertTrue(StavRady(2027, 1, 1) in o.trezor.stavy[PROD]!!)
        overInvariantRady(c.driver)
    }

    /** Stavy nedostupné → prodej projde, audit `op=STAVY`. */
    @Test
    fun nedostupneStavyProdejProjde() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=-7"))
    }

    /** K5 (bezpecak S3, N-2.3): 4 záznamy `op=STAVY` za 96 h i se střídajícími se kódy → `TREZOR_DLOUHODOBE`. */
    @Test
    fun k5StavyStridaveKody() = sCore { adresar ->
        val o = Otevirac(adresar)
        val ted = o.hodiny.cas
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            for ((i, kod) in listOf(-1, -2, -3).withIndex()) {
                t.db.udalostQueries.zapsat(ted - (3 - i) * 86_400L, TypUdalosti.TREZOR_NEDOSTUPNY, "op=STAVY;kod=$kod")
            }
        }
        o.trezor.stavyVysledek = Trezor.Nedostupny(-4)
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.TREZOR_DLOUHODOBE),
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        )
        // i ostatní prodejní cesty (oponent N4); Zrušit nic neeviduje
        val k5 = ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.TREZOR_DLOUHODOBE)
        assertEquals(k5, c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals(k5, c.prodej.zaplacenoQr("2710000009", h(4_500), h(0)))
        assertEquals(k5, c.prodej.storno(TrzbaId(1), h(100), ZpusobVraceni.HOTOVE))
        assertTrue(
            c.upozorneni.value.contains(cz.ok3nko.pokladna.core.UpozorneniPriOtevreni.TrezorNedostupny(-4, true, true)),
        )
        // známý přechodný kód neblokuje
        val o2 = Otevirac(cesta(adresar, "b").also { platforma.mkdir(it) })
        val c2 = o2.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            repeat(3) { i ->
                t.db.udalostQueries.zapsat(ted - (3 - i) * 86_400L, TypUdalosti.TREZOR_NEDOSTUPNY, "op=STAVY;kod=-4")
            }
        }
        o2.trezor.stavyVysledek = Trezor.Nedostupny(-4)
        o2.trezor.prechodneKody = setOf(-4)
        c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c2.zavri()
    }

    /** Bezpecak V2 [MERGE]: trezor bez podpory stavu řady v PRODUKCI → všechny prodejní cesty stojí, Zrušit jde. */
    @Test
    fun bezPodporyFailClosed() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.podpora = false
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            t.rezervace()
        }
        val blok = ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.TREZOR_BEZ_PODPORY)
        assertEquals(blok, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(blok, c.prodej.zaplacenoQr("2710000002", h(10_000), h(0)))
        assertEquals(blok, c.prodej.storno(TrzbaId(1), h(100), ZpusobVraceni.HOTOVE))
        c.prodej.zrusQr("2710000002").ok()
        assertEquals(blok, c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals(
            listOf("2|2"),
            c.driver.radky("SELECT posledni, (SELECT count(*) FROM cislo_dokladu) FROM ciselna_rada", 2),
        )
    }

    /** PLAYGROUND: stav řady se nečte ani nezapisuje. */
    @Test
    fun playgroundBezTrezoru() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.podpora = false
        val c = o.prodejni()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        realne { c.stavRady.dokonci() }
        assertEquals(0, o.trezor.cteniStavu)
        assertEquals(0, o.trezor.zapisyStavu)
    }

    // --- přípravy ---

    /**
     * ř. 5 potlačený (docs/24 kap. 7.3): cizí značka s auditem vyřešení, provoz Z = 1, trezor řady 2027/1 = 5
     * (s rezervací: DB 4 tržby + rezervace č. 5, trezor 10).
     */
    private suspend fun potlacenaCiziZnacka(adresar: String, rezervace: Boolean): Pair<Otevirac, PokladnaCore> {
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, if (rezervace) 10 else 5))
        o.trezor.casyFs[PROD] = o.hodiny.cas - 60
        pripravProdukci(adresar) { t ->
            t.vyreseni(Podklad.CiziZnacka(t.d.dbInfo().instalace, "cizi"), "NOVA_DB")
            t.provoz(trzeb = if (rezervace) 4 else 1, certifikat = false)
            if (rezervace) t.rezervace()
        }
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value, "ř. 5 potlačen")
        return o to c
    }

    /** `ZNACKA_CHYBI` → `potvrdPuvodniTelefon` (jen Android/JVM; iOS volbu nenabízí → `null`). */
    private suspend fun potvrzenyTelefon(adresar: String, rezervace: Boolean): PokladnaCore? {
        val o = Otevirac(adresar)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, if (rezervace) 10 else 5))
        pripravProdukci(adresar) { t ->
            t.provoz(trzeb = if (rezervace) 4 else 1)
            if (rezervace) t.rezervace()
        }
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, r.duvod)
        // iOS volbu „původní telefon“ záměrně nenabízí ([K1 A]); jinde musí být povolena (oponent N4)
        val ios = platforma.uloziste(adresar).jeIos
        assertEquals(!ios, r.puvodniTelefonPovolen)
        if (ios) return null
        assertEquals(PotvrzeniZarizeni.Potvrzeno(true), c.potvrdPuvodniTelefon(r))
        c.overZarizeniProProdej()
        return c
    }

    private fun overRestart(c: PokladnaCore, rozdil: RozdilRady) {
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r.duvod)
        assertEquals(listOf(rozdil), r.rozdily)
        assertEquals(1, c.udalosti().count { restartAudit.matches(it) })
        assertTrue(
            c.udalosti().contains(
                "RESTART_RADY|zjisteno;rok=${rozdil.rok};z=${rozdil.z};" +
                    "vDb=${rozdil.vDb ?: 0};vTrezoru=${rozdil.vTrezoru}",
            ),
        )
        overInvariantRady(c.driver)
    }
}
