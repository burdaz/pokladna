package cz.ok3nko.pokladna.zkouska

import kotlinx.coroutines.flow.MutableStateFlow
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** docs/56 kap. 4.1 (O1): značka „zkouška proběhla“ se na iOS ověří hned při startu a před každým návratem. */
class StartIosZnackaTest {
    private val pozorovane = mutableListOf<Pair<String?, () -> Unit>>()

    private class FakeRizeni : BehZkousky {
        var navratu = 0
        override val beh = MutableStateFlow<ZkusebniBeh?>(null)
        override val spousti = MutableStateFlow(false)

        override fun predNavratem() {
            navratu++
        }

        override fun stromSlozen(beh: ZkusebniBeh) = false

        override fun stromOdebran(beh: ZkusebniBeh) = Unit
    }

    private val rizeni = FakeRizeni()

    private fun sleduj(prepinac: PrepinacZkousky) = sledujZnackuIos(prepinac, rizeni) { jmeno, akce ->
        pozorovane += jmeno to akce
        {}
    }

    @Test
    fun poStartuJeStavVzdyZnamy() {
        for ((naDisku, ocekavano) in listOf(true to StavZnacky.JE, false to StavZnacky.NENI)) {
            val prepinac = PrepinacZkouskyOstry(FakeOperaceZkousky(znackaNaDisku = naDisku))
            assertEquals(StavZnacky.NEZJISTENO, prepinac.znacka.value)
            sleduj(prepinac)
            assertEquals(ocekavano, prepinac.znacka.value)
        }
    }

    /** Nečitelná značka = zkouška možná proběhla, ostrá část se neotevře bez potvrzení. */
    @Test
    fun chybaCteniZnamenaZnacku() {
        val prepinac = PrepinacZkouskyOstry(FakeOperaceZkousky().apply { cteniSelze = true })
        sleduj(prepinac)
        assertEquals(StavZnacky.JE, prepinac.znacka.value)
    }

    @Test
    fun predKazdymNavratemSeOveriZnovu() {
        val operace = FakeOperaceZkousky()
        val prepinac = PrepinacZkouskyOstry(operace)
        sleduj(prepinac)
        val (jmeno, navrat) = pozorovane.single()
        // dřív než `didBecomeActive`, které otevírá ostrou DB
        assertEquals(UIApplicationWillEnterForegroundNotification, jmeno)
        for (naDisku in listOf(true, false, true)) {
            operace.znackaNaDisku = naDisku
            navrat()
            assertEquals(if (naDisku) StavZnacky.JE else StavZnacky.NENI, prepinac.znacka.value)
        }
        // limit pobytu na pozadí se posoudí ve stejnou chvíli, při startu ne
        assertEquals(3, rizeni.navratu)
    }

    @Test
    fun bezZkouskySeNicNesleduje() {
        sleduj(PrepinacNedostupny)
        assertTrue(pozorovane.isEmpty())
        assertEquals(StavZnacky.NENI, PrepinacNedostupny.znacka.value)
        // výchozí pozorovatel: skutečné oznámení bez přepínače nic neudělá
        sledujZnackuIos(PrepinacNedostupny, null)
        NSNotificationCenter.defaultCenter.postNotificationName(UIApplicationWillEnterForegroundNotification, null)
    }
}
