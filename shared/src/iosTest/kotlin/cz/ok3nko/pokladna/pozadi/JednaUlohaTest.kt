package cz.ok3nko.pokladna.pozadi

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `JednaUloha`: právě jedno ukončení, i když expiration handler doběhne dřív než `zacni` vrátí `id`. */
class JednaUlohaTest {
    private class Fake(val vratNull: Boolean = false, val handlerHnedPriZacatku: Boolean = false) : SystemovePozadi {
        val ukonceno = mutableListOf<ULong>()
        var handler: (() -> Unit)? = null

        override fun zacni(priVypsreni: () -> Unit): ULong? {
            if (vratNull) return null
            handler = priVypsreni
            if (handlerHnedPriZacatku) priVypsreni()
            return 5uL
        }

        override fun skonci(id: ULong) {
            ukonceno += id
        }

        override fun zbyvaS(): Double = 30.0
    }

    @Test
    fun normalniKonecUkonciJednou() {
        val f = Fake()
        val u = JednaUloha(f)
        assertTrue(u.zacni {})
        u.skonci()
        u.skonci()
        assertEquals(listOf(5uL), f.ukonceno)
    }

    @Test
    fun handlerPoZacatkuUkonciJednouIPoPozdnimSkonci() {
        val f = Fake()
        var volano = 0
        val u = JednaUloha(f)
        assertTrue(u.zacni { volano++ })
        f.handler?.invoke()
        u.skonci()
        assertEquals(1, volano)
        assertEquals(listOf(5uL), f.ukonceno)
    }

    @Test
    fun handlerPredPrirazenimIdUkonciUlohuPoPrirazeni() {
        val f = Fake(handlerHnedPriZacatku = true)
        val u = JednaUloha(f)
        assertTrue(u.zacni {})
        assertEquals(listOf(5uL), f.ukonceno, "handler doběhl před id: úloha se ukončí hned po přiřazení")
        u.skonci()
        assertEquals(listOf(5uL), f.ukonceno)
    }

    @Test
    fun systemUlohuNedaNicSeNeukoncuje() {
        val f = Fake(vratNull = true)
        val u = JednaUloha(f)
        assertFalse(u.zacni {})
        u.skonci()
        assertTrue(f.ukonceno.isEmpty())
    }
}
