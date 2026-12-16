package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PripravenostDoplnekTest {
    private fun p(f: StavFronty) =
        pripravenostProdeje(VstupPripravenosti(ZdraviDb.OK, false, emptyList(), StavCasu.NEOVERENO, f, true))

    @Test
    fun po48hJePruhAProdejPovolen() {
        val r = p(StavFronty.POCATECNI.copy(po48h = 2, cekajici = 2))
        assertTrue(r.prodejPovolen)
        assertEquals(2, (r.pruhy.single() as PruhProdeje.Fronta).po48h)
    }

    @Test
    fun trzbaVBudoucnostiJeSamostatnyPruhNe24h() {
        // F5: po24h z core obsahuje i tržby v budoucnosti; pruh 24 h je bez nich, budoucnost zvlášť
        val r = p(StavFronty.POCATECNI.copy(cekajici = 2, po24h = 2, vBudoucnosti = 1))
        val pruh = r.pruhy.single() as PruhProdeje.Fronta
        assertEquals(1, pruh.po24h)
        assertEquals(1, pruh.vBudoucnosti)
    }

    @Test
    fun jenBudoucnostStaciNaPruh() {
        val r = p(StavFronty.POCATECNI.copy(cekajici = 1, po24h = 1, vBudoucnosti = 1))
        val pruh = r.pruhy.single() as PruhProdeje.Fronta
        assertEquals(0, pruh.po24h)
        assertEquals(1, pruh.vBudoucnosti)
        assertTrue(pruh.maDuvod)
    }

    @Test
    fun podpisPredaCasAutomatickehoPokusu() {
        val r = p(StavFronty.POCATECNI.copy(blokace = setOf(Blokace.PODPIS), podpisAutomatPo = 1_800_000_000))
        assertEquals(1_800_000_000L, (r.pruhy.single() as PruhProdeje.Fronta).podpisAutomatPo)
    }

    @Test
    fun prazdnaFrontaBezPrijetiJeNeutralniNicNeceka() {
        val f = StavFronty.POCATECNI.copy(prepocteno = true, cekajici = 0, posledniPrijeti = null)
        assertEquals(ChipFronty.NicNeceka, chipFronty(f))
        assertEquals(BarvaChipu.NEUTRALNI, chipFronty(f).barva)
    }
}
