package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.StavFronty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    /** Odmítnutá tržba se sama neodesílá: pruhy „čekají přes 24 h“ a „odesílá se dál“ ji nesmí počítat. */
    @Test
    fun odmitnutaNeniVPruzichLhut() {
        val jen = StavFronty.POCATECNI.copy(odmitnute = 1, po24h = 1, po48h = 1, odmitnutePo24h = 1, odmitnutePo48h = 1)
        val pruh = p(jen).pruhy.single() as PruhProdeje.Fronta
        assertEquals(1, pruh.odmitnute)
        assertEquals(0, pruh.po24h)
        assertEquals(0, pruh.po48h)
        assertTrue(pruh.maDuvod)

        val smes = p(
            StavFronty.POCATECNI.copy(
                cekajici = 3,
                odmitnute = 2,
                po24h = 5,
                po48h = 3,
                odmitnutePo24h = 2,
                odmitnutePo48h = 1,
            ),
        ).pruhy.single() as PruhProdeje.Fronta
        assertEquals(3, smes.po24h)
        assertEquals(2, smes.po48h)
    }

    /** „Odesílá se dál“ neplatí při vypnuté frontě ani při blokaci, kterou pruh sám neukazuje. */
    @Test
    fun stojiciOdesilaniPoznaPruh48h() {
        val ceka = StavFronty.POCATECNI.copy(cekajici = 1, po24h = 1, po48h = 1)
        fun stoji(f: StavFronty) = p(f).pruhy.filterIsInstance<PruhProdeje.Fronta>().single().odesilaniStoji
        assertFalse(stoji(ceka))
        assertTrue(stoji(ceka.copy(aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.CHYBA))))
        assertTrue(stoji(ceka.copy(blokace = setOf(Blokace.PROSTREDI_NEPOVOLENO))))
        assertTrue(stoji(ceka.copy(blokace = setOf(Blokace.SYSTEMOVA))))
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
