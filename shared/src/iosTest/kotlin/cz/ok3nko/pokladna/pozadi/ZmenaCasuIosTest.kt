package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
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
    fun zmenaCasuPrepocitaPovolenaProstredi() {
        val oznameni = FakeOznameni()
        val prepocteno = mutableListOf<EetEnvironment>()
        val odhlas = pozorujZmenuCasu(setOf(PG, PROD), { prepocteno += it }, logger = null, pozoruj = oznameni::pozoruj)
        assertEquals(NSSystemClockDidChangeNotification, oznameni.jmeno)
        assertTrue(prepocteno.isEmpty())
        oznameni.akce()
        assertEquals(listOf(PG, PROD), prepocteno)
        odhlas()
        assertTrue(oznameni.odhlaseno)
    }

    @Test
    fun vyjimkaUJednohoProstrediNezastaviDalsi() {
        val oznameni = FakeOznameni()
        val zkouseno = mutableListOf<EetEnvironment>()
        pozorujZmenuCasu(
            setOf(PG, PROD),
            {
                zkouseno += it
                error("selhalo")
            },
            logger = null,
            pozoruj = oznameni::pozoruj,
        )
        oznameni.akce()
        assertEquals(listOf(PG, PROD), zkouseno)
    }

    @Test
    fun skutecneOznameniSystemuSeDoruci() {
        var pocet = 0
        val odhlas = pozorujZmenuCasu(setOf(PG, PROD), { pocet++ }, logger = null)
        val centrum = NSNotificationCenter.defaultCenter
        // z hlavního vlákna na hlavní frontu se blok provede hned
        centrum.postNotificationName(NSSystemClockDidChangeNotification, `object` = null)
        assertEquals(2, pocet)
        odhlas()
        centrum.postNotificationName(NSSystemClockDidChangeNotification, `object` = null)
        assertEquals(2, pocet)
    }

    @Test
    fun chybaTypuErrorNeprojdeDoBlokuALogNemaTextVyjimky() {
        val oznameni = FakeOznameni()
        val zkouseno = mutableListOf<EetEnvironment>()
        val zapsano = mutableListOf<String>()
        val writer = object : LogWriter() {
            override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                zapsano += "$severity $tag $message ${throwable ?: ""}"
            }
        }
        pozorujZmenuCasu(
            setOf(PG, PROD),
            {
                zkouseno += it
                throw AssertionError("EIČ CZ1234567890")
            },
            logger = Logger(StaticConfig(logWriterList = listOf(writer))),
            pozoruj = oznameni::pozoruj,
        )
        oznameni.akce()
        assertEquals(listOf(PG, PROD), zkouseno)
        assertEquals(2, zapsano.size, "$zapsano")
        assertTrue(zapsano.all { "AssertionError" in it && "CZ1234567890" !in it }, "$zapsano")
    }
}
