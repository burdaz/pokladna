package cz.ok3nko.pokladna.zkouska

import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** docs/56 kap. 4.1 (O1): značka „zkouška proběhla“ se na iOS ověří hned při startu a před každým návratem. */
class StartIosZnackaTest {
    private val pozorovane = mutableListOf<Pair<String?, () -> Unit>>()

    private fun sleduj(prepinac: PrepinacZkousky) = sledujZnackuIos(prepinac) { jmeno, akce ->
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
    }

    @Test
    fun bezZkouskySeNicNesleduje() {
        sleduj(PrepinacNedostupny)
        assertTrue(pozorovane.isEmpty())
        assertEquals(StavZnacky.NENI, PrepinacNedostupny.znacka.value)
        // výchozí pozorovatel: skutečné oznámení bez přepínače nic neudělá
        sledujZnackuIos(PrepinacNedostupny)
        NSNotificationCenter.defaultCenter.postNotificationName(UIApplicationWillEnterForegroundNotification, null)
    }
}
