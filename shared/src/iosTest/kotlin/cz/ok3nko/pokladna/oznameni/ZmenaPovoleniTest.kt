package cz.ok3nko.pokladna.oznameni

import kotlin.test.Test
import kotlin.test.assertEquals

/** Přeplánování po povolení oznámení (docs/54 kap. 5.5, „Pro C4“). */
class ZmenaPovoleniTest {
    private var povoleno = 0
    private val zmena = ZmenaPovoleni { povoleno++ }

    private fun precti(vararg stavy: StavOznameni) = stavy.forEach(zmena::precteno)

    @Test
    fun povoleniZDialoguIZNastaveniPreplanujeJednou() {
        precti(StavOznameni.CHYBI_OPRAVNENI, StavOznameni.ZAPNUTA, StavOznameni.ZAPNUTA)
        assertEquals(1, povoleno)
        precti(StavOznameni.VYPNUTA_V_TELEFONU, StavOznameni.ZAPNUTA)
        assertEquals(2, povoleno)
    }

    /** Při startu už plánuje `startPokladnaDi`; odmítnutí nic neplánuje. */
    @Test
    fun prvniStavAOdmitnutiNicNedelaji() {
        precti(StavOznameni.ZAPNUTA)
        assertEquals(0, povoleno)
        precti(StavOznameni.CHYBI_OPRAVNENI, StavOznameni.VYPNUTA_V_TELEFONU)
        assertEquals(0, povoleno)
    }
}
