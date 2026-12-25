@file:OptIn(ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.pozadi.SlozeniDispleje
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** Displej během tisku na iPhonu a jeho složení s volbou „Nezhasínat“ a QR obrazovkou (docs/53 kap. 6.3). */
class NezhasinaniPriTiskuIosTest {
    private val zapisy = mutableListOf<Boolean>()
    private val slozeni = SlozeniDispleje(naHlavnim = { it() }, zapis = { zapisy += it })

    @Test
    fun zdrojeSiDisplejNevypnou() {
        slozeni.tisk(true)
        slozeni.qrObrazovka(true)
        slozeni.tisk(false)
        assertEquals(true, zapisy.last(), "QR drží dál")
        slozeni.qrObrazovka(false)
        assertEquals(false, zapisy.last())

        slozeni.nezhasinat(true)
        slozeni.tisk(true)
        slozeni.nezhasinat(false)
        assertEquals(true, zapisy.last(), "tisk drží dál")
        slozeni.tisk(false)
        assertEquals(false, zapisy.last())
    }

    @Test
    fun drziteleTiskuSePocitaji() {
        slozeni.tisk(true)
        slozeni.tisk(true)
        slozeni.tisk(false)
        assertEquals(true, zapisy.last())
        slozeni.tisk(false)
        assertEquals(false, zapisy.last())
        slozeni.tisk(false) // navíc: počítadlo neklesne pod nulu
        slozeni.tisk(true)
        assertEquals(true, zapisy.last())
    }

    @Test
    fun zamekUvolniDisplejPoChybeIZruseniAObsazenyZamekNaNejNesaha() = runTest {
        val volani = mutableListOf<Boolean>()
        val zamek = ZamekTiskuIos { volani += it }
        assertFailsWith<IllegalStateException> { zamek.pod { error("x") } }
        assertEquals(listOf(true, false), volani)

        volani.clear()
        val bezici = launch { zamek.pod { awaitCancellation() } }
        runCurrent()
        assertNull(zamek.pod { 1 })
        assertEquals(listOf(true), volani)
        bezici.cancel()
        runCurrent()
        assertEquals(listOf(true, false), volani)
    }
}
