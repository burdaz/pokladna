@file:OptIn(ExperimentalKermitApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.log

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * Náhrada testu „podvržený FileSystem“ z návrhu: `kotlinx.io.files.FileSystem` je `sealed`, nejde
 * podvrhnout. Stav, kdy zapisovací korutina kermit-io po jiné než `IOException` skončí a `log()`
 * blokuje, tu simuluje vnitřní writer, který se navždy zablokuje nebo hází výjimky.
 */
class NeblokujiciLogWriterTest {
    /** Jako mrtvý `RollingFileLogWriter`: každé volání blokuje vlákno, dokud test neuvolní. */
    private class BlokujiciWriter : LogWriter() {
        val uvolni = CompletableDeferred<Unit>()
        val volani = AtomicInt(0)
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            volani.incrementAndFetch()
            runBlocking { uvolni.await() }
        }
    }

    @Test
    fun zablokovanyCilNeblokujeVolajiciho() = runTest {
        val cil = BlokujiciWriter()
        val w = NeblokujiciLogWriter(cil, TestHodiny(), kapacita = 16)
        try {
            val start = TimeSource.Monotonic.markNow()
            repeat(200) { w.log(Severity.Info, "zpráva $it", Tagy.FRONTA, null) }
            assertTrue(start.elapsedNow().inWholeSeconds < 2, "200× log() trvalo ${start.elapsedNow()}")
            cekej { cil.volani.load() == 1 }
            // 1 zpráva visí ve vnitřním writeru, ve frontě nejvýš 16, zbytek zahozený
            assertTrue(w.zahozeneZpravy >= 200 - 1 - 16, "zahozeno ${w.zahozeneZpravy}")
        } finally {
            cil.uvolni.complete(Unit)
            w.zavri()
        }
    }

    @Test
    fun vyjimkaCileNezastaviPredavani() = runTest {
        val dorucene = TestLogWriter(Severity.Verbose)
        val cil = object : LogWriter() {
            override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                if ("bum" in message) throw IllegalStateException("simulovaná chyba zápisu")
                dorucene.log(severity, message, tag, throwable)
            }
        }
        val w = NeblokujiciLogWriter(cil, TestHodiny())
        try {
            repeat(200) { w.log(Severity.Info, if (it % 2 == 0) "bum $it" else "ok $it", "", null) }
            cekej { dorucene.logs.any { it.message.endsWith("ok 199") } }
            assertEquals(100, dorucene.logs.size)
        } finally {
            w.zavri()
        }
    }

    @Test
    fun poZahozeniHlasiPocet() = runTest {
        val cil = BlokujiciWriter()
        val dorucene = TestLogWriter(Severity.Verbose)
        val prvniBlokuje = object : LogWriter() {
            override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                if (message.endsWith("první")) cil.log(severity, message, tag, throwable)
                dorucene.log(severity, message, tag, throwable)
            }
        }
        val w = NeblokujiciLogWriter(prvniBlokuje, TestHodiny(), kapacita = 2)
        try {
            w.log(Severity.Info, "první", "", null)
            cekej { cil.volani.load() == 1 }
            repeat(10) { w.log(Severity.Info, "z$it", "", null) } // 2 ve frontě, 8 zahozeno
            assertEquals(8, w.zahozeneZpravy)
            cil.uvolni.complete(Unit)
            cekej { dorucene.logs.any { it.message.endsWith("z1") } }
            w.log(Severity.Info, "po uvolnění", "", null)
            cekej { dorucene.logs.any { it.message.endsWith("po uvolnění") } }
            val zpravy = dorucene.logs.map { it.message.substringAfter("Z ") }
            assertEquals(
                listOf(
                    "Info: první",
                    "Info: z0",
                    "Info: z1",
                    "Warn: (Log) zahozeno 8 zpráv logu (plná fronta)",
                    "Info: po uvolnění",
                ),
                zpravy,
            )
        } finally {
            cil.uvolni.complete(Unit)
            w.zavri()
        }
    }

    @Test
    fun soubeznyLogNicNezapocitaDvakrat() = runTest {
        val cil = BlokujiciWriter()
        val dorucene = TestLogWriter(Severity.Verbose)
        val prvniBlokuje = object : LogWriter() {
            override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                if (message.endsWith("první")) cil.log(severity, message, tag, throwable)
                dorucene.log(severity, message, tag, throwable)
            }
        }
        val w = NeblokujiciLogWriter(prvniBlokuje, TestHodiny(), kapacita = 4)
        try {
            w.log(Severity.Info, "první", "", null)
            cekej { cil.volani.load() == 1 }
            val vlaken = 4
            val naVlakno = 500
            coroutineScope {
                repeat(vlaken) { v ->
                    launch(Dispatchers.Default) {
                        repeat(naVlakno) { i ->
                            w.log(Severity.Info, "v$v-$i", "", null)
                            // občas uvolnit místo, ať se značky střídají se zprávami
                            if (i == naVlakno / 2 && v == 0) cil.uvolni.complete(Unit)
                        }
                    }
                }
            }
            cil.uvolni.complete(Unit)
            // poslední zpráva po vyprázdnění fronty odnese i zbylý čítač
            cekej { dorucene.logs.size >= 2 && !w.frontaMaZpravy() }
            w.log(Severity.Info, "konec", "", null)
            cekej { dorucene.logs.any { it.message.endsWith("konec") } }
            val zpravy = dorucene.logs.map { it.message }
            val doruceno = zpravy.count { Regex("Info: v\\d+-\\d+$").containsMatchIn(it) }
            val nahlaseno = zpravy.sumOf {
                Regex("zahozeno (\\d+) zpráv").find(it)?.groupValues?.get(1)?.toLong() ?: 0L
            }
            assertEquals((vlaken * naVlakno).toLong(), doruceno + nahlaseno, "doručeno $doruceno, nahlášeno $nahlaseno")
            assertEquals(w.zahozeneZpravy, nahlaseno)
        } finally {
            cil.uvolni.complete(Unit)
            w.zavri()
        }
    }

    @Test
    fun tvarRadkuSCasemUdalosti() = runTest {
        val dorucene = TestLogWriter(Severity.Verbose)
        val hodiny = TestHodiny()
        val w = NeblokujiciLogWriter(dorucene, hodiny)
        try {
            w.log(Severity.Info, "pokus OK porad_cis=2610000123", Tagy.FRONTA, null)
            hodiny.ms += 1_000
            w.log(Severity.Debug, "bez tagu", "", null)
            cekej { dorucene.logs.size == 2 }
            assertEquals(
                "2026-12-12T09:15:30.123Z Info: (Fronta) pokus OK porad_cis=2610000123",
                dorucene.logs[0].message,
            )
            assertEquals("2026-12-12T09:15:31.123Z Debug: bez tagu", dorucene.logs[1].message)
            assertEquals("", dorucene.logs[0].tag)
        } finally {
            w.zavri()
        }
    }
}
