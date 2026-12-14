package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
