package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Požadavky z UI U10 (docs/36 REQ U10-1 až U10-4): brána B-2 v prodeji, stráž `zrusQr`, značka, továrna volby Z. */
@OptIn(JenProTesty::class)
class PozadavkyU10Test {

    /** REQ U10-1: v PRODUKCI se zavřenou bránou B-2 každá cesta tržby skončí `ProstrediNepovoleno`, nic se nezapíše. */
    @Test
    fun branaB2ZastaviProdejVProdukci() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false // produkční nastavení: PolitikaProstredi.vyhodnot(PRODUKCE, PLNY) ≠ null
        var porad = ""
        var trzba = 0L
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(10_000, 10_000, polozek = 1, rok = STARSI)
            trzba = t.trzba()
        }
        val pred = c.udalosti()
        val cislaPred = c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu")
        val trzebPred = c.driver.dotazLong("SELECT count(*) FROM trzba")
        val ocekavano = ProdejVysledek.ProstrediNepovoleno
        assertEquals(ocekavano, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(ocekavano, c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals(ocekavano, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals(ocekavano, c.prodej.storno(TrzbaId(trzba), h(1_000), ZpusobVraceni.HOTOVE))
        assertEquals(pred, c.udalosti(), "bez auditu")
        assertEquals(cislaPred, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"), "číslo se nespotřebuje")
        assertEquals(trzebPred, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertEquals("REZERVOVANO", c.driver.dotazString("SELECT stav FROM cislo_dokladu WHERE porad_cis = '$porad'"))
    }

    /** PLAYGROUND se nemění: brána B-2 se ho netýká ani při zavřené bráně. */
    @Test
    fun playgroundBezZmeny() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false
        val c = o.prodejni()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
    }

    /** REQ U10-2: stisk Zaplaceno před restartem řady → `zrusQr` rezervaci nezruší. */
    @Test
    fun zrusQrNezrusiZaplacenouPredRestartem() = sCore { adresar ->
        val o = Otevirac(adresar)
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(10_000, 10_000, polozek = 2, rok = STARSI)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        o.hodiny.posun(600)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        val pred = c.udalosti()
        assertEquals(ProdejVysledek.ZaplacenoPredRestartem, c.prodej.zrusQr(porad))
        assertEquals(ProdejVysledek.ZaplacenoPredRestartem, c.prodej.zrusQr(porad), "opakovaně totéž")
        assertEquals(pred, c.udalosti(), "nic se nezapsalo")
        assertEquals("REZERVOVANO", c.stavCisla(porad))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka WHERE porad_cis = '$porad'"))
    }

    /** REQ U10-2: bez stisku se `zrusQr` chová jako dřív. */
    @Test
    fun zrusQrBezStiskuFunguje() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.prodej.zrusQr(r.poradCis).ok()
        assertEquals("PROPADLO/ZRUSENO", c.stavCisla(r.poradCis))
    }

    /** REQ U10-3: veřejné `zkusZapsatZnacku` – značka zapsaná → `true`, opakované volání nic nezapíše. */
    @Test
    fun zkusZapsatZnackuJeIdempotentni() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni(EetEnvironment.PRODUKCE)
        assertTrue(c.zkusZapsatZnacku())
        val pred = c.udalosti()
        assertTrue(c.zkusZapsatZnacku())
        assertEquals(pred, c.udalosti())
    }

    /** REQ U10-3: po zavření DB nehází; značka je zapsaná ze stavu v paměti, takže `true` bez I/O. */
    @Test
    fun zkusZapsatZnackuPoZavreniNehazi() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni(EetEnvironment.PRODUKCE)
        c.zavri()
        assertTrue(c.zkusZapsatZnacku())
    }

    /** REQ U10-4: továrna `volbaZ` – volná Z, neúplnost; skutečné `zvolZ` ji odmítne jako `Neaktualni`. */
    @Test
    fun tovarnaVolbyZ() = sCore { adresar ->
        val vychozi = TestovaciTovarny.volbaZ()
        assertEquals((1..9).toList(), vychozi.volnaZ)
        assertTrue(vychozi.uplne)
        val vsechnaVyloucena = TestovaciTovarny.volbaZ(
            vyloucena = (1..9).map { VyloucenaZ(it, 2026, ZdrojZ.OBSLUHA, tvrda = true) },
            neuplnost = listOf(Neuplnost.HodinyNeverohodne),
        )
        assertEquals(emptyList(), vsechnaVyloucena.volnaZ)
        assertFalse(vsechnaVyloucena.uplne)
        assertNull(vsechnaVyloucena.navrhZ())

        val c = Otevirac(adresar).prodejni(EetEnvironment.PRODUKCE)
        assertEquals(
            ZmenaZVysledek.Neaktualni,
            c.zvolZ(vychozi, 2, "MOBIL-AB23", OdpovediVolby(null, false)),
        )
    }
}
