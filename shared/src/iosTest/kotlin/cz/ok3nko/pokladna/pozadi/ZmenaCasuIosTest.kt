package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSSystemClockDidChangeNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Posluchač změny systémového času (docs/52 kap. 8). */
class ZmenaCasuIosTest {
    private class FakeOznameni {
        var jmeno: String? = null
        var akce: () -> Unit = {}
        var odhlaseno = false

        fun pozoruj(jmeno: String?, akce: () -> Unit): () -> Unit {
            this.jmeno = jmeno
            this.akce = akce
            return { odhlaseno = true }
        }
    }

    @Test
    fun zmenaCasuPrepocitaVsechnaProstredi() {
        val oznameni = FakeOznameni()
        val prepocteno = mutableListOf<EetEnvironment>()
        val odhlas = pozorujZmenuCasu({ prepocteno += it }, logger = null, pozoruj = oznameni::pozoruj)
        assertEquals(NSSystemClockDidChangeNotification, oznameni.jmeno)
        assertTrue(prepocteno.isEmpty())
        oznameni.akce()
        assertEquals(EetEnvironment.entries.toList(), prepocteno)
        odhlas()
        assertTrue(oznameni.odhlaseno)
    }

    @Test
    fun vyjimkaUJednohoProstrediNezastaviDalsi() {
        val oznameni = FakeOznameni()
        val zkouseno = mutableListOf<EetEnvironment>()
        pozorujZmenuCasu(
            {
                zkouseno += it
                error("selhalo")
            },
            logger = null,
            pozoruj = oznameni::pozoruj,
        )
        oznameni.akce()
        assertEquals(EetEnvironment.entries.toList(), zkouseno)
    }

    @Test
    fun skutecneOznameniSystemuSeDoruci() {
        var pocet = 0
        val odhlas = pozorujZmenuCasu({ pocet++ }, logger = null)
        val centrum = NSNotificationCenter.defaultCenter
        // z hlavního vlákna na hlavní frontu se blok provede hned
        centrum.postNotificationName(NSSystemClockDidChangeNotification, `object` = null)
        assertEquals(EetEnvironment.entries.size, pocet)
        odhlas()
        centrum.postNotificationName(NSSystemClockDidChangeNotification, `object` = null)
        assertEquals(EetEnvironment.entries.size, pocet)
    }
}
