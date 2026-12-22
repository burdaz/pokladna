package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Plán workeru po dávce (docs/16 kap. 5.8); zachování plánu z `core` ověřuje `PlanovacWorkManagerTest` na zařízení. */
class PlanPoDavceTest {
    @Test
    fun poChybeMezCoreSRezervouPoprediALimitBezeZmeny() {
        assertEquals(1.minutes + REZERVA_POPREDI, planPoDavce(VysledekDavky.Chyba("SqliteKodException")))
        assertEquals(30.seconds, planPoDavce(VysledekDavky.Limit))
        for (v in listOf(VysledekDavky.Hotovo, VysledekDavky.Backoff(1), VysledekDavky.KonecPoOdmitnuti)) {
            assertNull(planPoDavce(v), "$v")
        }
    }
}
