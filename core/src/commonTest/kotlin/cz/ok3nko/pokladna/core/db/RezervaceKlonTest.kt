package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Rezervace QR s klonem (docs/25 kap. 5.4, 6.3; docs/24 kap. 14; `RezervaceKlonTest`, 15.1 ř. 2): do vyřešení
 * Zaplaceno stojí; „originál prodává dál“ = ano → rezervace propadne (`NEDOKONCENO`, `CISLO_PROPADLO` před auditem
 * vyřešení), ne → zůstane a klon ji smí dokončit. Restart řady → propadne vždy (`VolbaZZapisTest`).
 */
class RezervaceKlonTest {

    private suspend fun Otevirac.klonSRezervaci(): Pair<PokladnaCore, String> {
        var porad = ""
        pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            porad = t.rezervace()
        }
        trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = prod()
        assertTrue(c.upozorneni.value.any { it is UpozorneniPriOtevreni.NedokoncenaQr })
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI),
            c.prodej.zaplacenoQr(porad, h(10_000), h(0)),
        )
        return c to porad
    }

    @Test
    fun originalProdavaRezervacePropadne() = sCore { adresar ->
        val (c, porad) = Otevirac(adresar).klonSRezervaci()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(), 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        assertEquals("PROPADLO/NEDOKONCENO", c.stavCisla(porad))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka WHERE porad_cis = '$porad'"))
        val posledni = c.udalosti().takeLast(3)
        assertEquals("CISLO_PROPADLO|porad=$porad;duvod=NEDOKONCENO", posledni[0], "klon: bez ;restart=1")
        assertTrue(posledni[1].startsWith("KLON_INSTALACE|situace="), posledni[1])
        assertEquals("KLON_INSTALACE|spotrebovano;instalace", posledni[2])
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr })
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        // klon není restart řady: zaplacenou QR nejde zaevidovat pod novým číslem (Q1 A)
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)))
        overInvariantRady(c.driver)
    }

    /**
     * Rezervace 2026 (Z 1), trezor (2026, 1) = 3, prodej v 2027: Zaplaceno → `RestartRady`, volba Z 2 → rezervace
     * propadne s `;restart=1` a položky zůstanou (Q1 A).
     */
    private suspend fun Otevirac.restartSRezervaci(
        castkaQr: Long = 10_000,
        celkem: Long = castkaQr,
    ): Pair<PokladnaCore, String> {
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(castkaQr, celkem, polozek = 2, rok = STARSI)
        }
        trezor.znacka = Trezor.Nalezeno(inst)
        trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = prod()
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(celkem), h(celkem - castkaQr)))
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals("PROPADLO/NEDOKONCENO", c.stavCisla(porad))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka WHERE porad_cis = '$porad'"))
        return c to porad
    }

    /**
     * Q1 A: QR zaplacená před restartem řady → nové QR číslo nového Z (rezervace hned použitá) a tržba `CEKA`
     * s Daty z aktuální konfigurace, položkami propadlé rezervace a auditem `OPRAVA_PLATBY`; jen jednou.
     */
    @Test
    fun zaplacenaPredRestartemZaevidovana() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.restartSRezervaci(castkaQr = 6_000, celkem = 10_000)
        val pred = c.udalosti()
        assertEquals(ProdejVysledek.NesouladCastky, c.prodej.zaevidujPropadlouQr(porad, h(9_000), h(3_000)))
        assertEquals(ProdejVysledek.NesouladCastky, c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(3_000)))
        assertEquals(pred, c.udalosti(), "odmítnutí nic nezapíše")
        o.hodiny.posun(7_200)
        val t = c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)).ok()
        assertEquals("2720000001", t.poradCis)
        assertEquals(o.hodiny.cas, t.datTrzby)
        assertTrue(t.varovani.any { it is VarovaniProdeje.DokoncenoPozde }, "${t.varovani}")
        assertEquals("POUZITO", c.stavCisla(t.poradCis))
        assertEquals(
            listOf("PRODEJ|CEKA|10000|4000|6000|MOBIL-AB23|${o.hodiny.cas}"),
            c.driver.radky(
                "SELECT typ, stav_eet, celk_trzba, castka_hotove, castka_qr, id_pokl, dat_trzby FROM trzba " +
                    "WHERE id = ${t.id.hodnota}",
                7,
            ),
        )
        assertEquals(
            listOf("QR|${o.hodiny.cas}|${o.hodiny.cas}|6000|10000"),
            c.driver.radky(
                "SELECT c.ucel, c.pridelen, c.uzavren, r.castka_qr, r.celkem FROM cislo_dokladu c " +
                    "JOIN rezervace_qr r ON r.porad_cis = c.porad_cis WHERE c.porad_cis = '${t.poradCis}'",
                5,
            ),
        )
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM polozka WHERE trzba_id = ${t.id.hodnota}"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        assertEquals("OPRAVA_PLATBY|porad=${t.poradCis};puvodni=$porad", c.udalosti().last())
        // Data bajtově z aktuální konfigurace a času (a invariant řady: count = posledni, tržba ↔ číslo)
        val p = c.konfigurace.pokladna().ok()!!
        assertEquals(
            DataTrzby.sestav(p, t.poradCis, o.hodiny.cas, 10_000),
            c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = ${t.id.hodnota}"),
        )
        overInvariantRady(c.driver)
        // jen jednou (aplikace i trigger)
        assertEquals(ProdejVysledek.UzZaevidovano(porad), c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)))
        TestDb(c.driver, PROD).odmitneSql(
            JEN_JEDNOU,
            "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'OPRAVA_PLATBY', 'porad=${t.poradCis};puvodni=$porad')",
            "udalost",
        )
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /** Čísla, která nepropadla po restartu (zrušená, po pádu, neexistující), ani jiný formát nejdou (Q1 A). */
    @Test
    fun jenCisloPropadlePoRestartu() = sCore { adresar ->
        var poPadu = ""
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            poPadu = t.rezervace()
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value)
        c.prodej.zrusQr(poPadu).ok()
        assertEquals("PROPADLO/NEDOKONCENO", c.stavCisla(poPadu))
        val zrusena = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok().poradCis
        c.prodej.zrusQr(zrusena).ok()
        assertEquals("PROPADLO/ZRUSENO", c.stavCisla(zrusena))
        for (porad in listOf(poPadu, zrusena, "2719999999", "27x0000001", "")) {
            assertEquals(
                ProdejVysledek.RezervaceNeplatna,
                c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)),
                porad,
            )
        }
        // trigger: audit k číslu bez ;restart=1 i chybný tvar odmítne
        val t = TestDb(c.driver, PROD)
        val pouzite = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis
        for (detail in listOf("porad=$pouzite;puvodni=$poPadu", "porad=$pouzite;puvodni=$zrusena", "x", null)) {
            t.odmitneSql(
                JEN_JEDNOU,
                "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'OPRAVA_PLATBY', ${lit(detail)})",
                "udalost",
            )
        }
        overInvariantRady(c.driver)
    }

    /** PLAYGROUND (restart řady neexistuje) → `RezervaceNeplatna`; `JEN_OVERENI` → `JenOvereni`. */
    @Test
    fun propadlaQrMimoProdukci() = sCore { adresar ->
        val pg = Otevirac(adresar).prodejni()
        val porad = pg.prodej.rezervujQr(listOf(pol()), h(4_500)).ok().poradCis
        pg.prodej.zrusQr(porad).ok()
        assertEquals(ProdejVysledek.RezervaceNeplatna, pg.prodej.zaevidujPropadlouQr(porad, h(4_500), h(0)))
        val a2 = cesta(adresar, "jo").also { platforma.mkdir(it) }
        val jo = Otevirac(a2).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ProdejVysledek.JenOvereni, jo.prodej.zaevidujPropadlouQr("2700000001", h(4_500), h(0)))
    }

    @Test
    fun originalNeprodavaRezervaceZustane() = sCore { adresar ->
        val (c, porad) = Otevirac(adresar).klonSRezervaci()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(), 2, ID_POKL, OdpovediVolby(false, false)))
        assertEquals("REZERVOVANO", c.stavCisla(porad))
        val t = c.prodej.zaplacenoQr(porad, h(10_000), h(0)).ok()
        assertEquals(porad, t.poradCis)
        assertEquals("POUZITO", c.stavCisla(porad))
        overInvariantRady(c.driver)
    }

    private companion object {
        const val JEN_JEDNOU = "oprava platby jen jednou k cislu propadlemu po restartu"
    }
}
