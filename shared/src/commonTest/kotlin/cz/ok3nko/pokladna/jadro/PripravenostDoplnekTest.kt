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
