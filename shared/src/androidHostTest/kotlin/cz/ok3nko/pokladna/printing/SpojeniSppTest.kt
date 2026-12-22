package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Logika SPP socketu s falešným socketem a skutečnými vlákny (blokující volání se virtuálním časem nezkusí). */
class SpojeniSppTest {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @AfterTest
    fun uklid() = io.cancel()

    /**
     * Chování jako `BluetoothSocket`: `close` uvolní blokované volání a další volání po něm hodí `IOException`.
     * [connectUspejeSeZavrenim] = `connect` uspěje i přesto, že mezitím přišlo `close`.
     */
    private class Falesny(
        private val selzeConnect: Exception? = null,
        private val visiConnect: Boolean = false,
        private val visiWrite: Boolean = false,
        private val chybaWrite: Exception? = null,
        private val connectUspejeSeZavrenim: Boolean = false,
    ) : SocketSpp {
        val zacal = CompletableDeferred<Unit>()
        val skoncil = CountDownLatch(1)
        val uvolnit = CountDownLatch(1)

        @Volatile
        var zavrenych = 0

        val zapsano = mutableListOf<Byte>()

        override fun connect() {
            try {
                overOtevreny()
                zacal.complete(Unit)
                if (visiConnect) {
                    cekej()
                    if (!connectUspejeSeZavrenim) overOtevreny()
                }
                selzeConnect?.let { throw it }
            } finally {
                skoncil.countDown()
            }
        }

        override fun write(bajty: ByteArray) {
            overOtevreny()
            chybaWrite?.let { throw it }
            zacal.complete(Unit)
            try {
                if (visiWrite) {
                    cekej()
                    overOtevreny()
                }
                zapsano += bajty.toList()
            } finally {
                skoncil.countDown()
            }
        }

        private fun overOtevreny() {
            if (zavrenych > 0) throw IOException("zavřeno")
        }

        private fun cekej() = check(uvolnit.await(CEKANI_S, TimeUnit.SECONDS)) { "nikdo nezavřel" }

        override fun close() {
            zavrenych++
            uvolnit.countDown()
        }

        fun dobehl() = skoncil.await(CEKANI_S, TimeUnit.SECONDS)
    }

    private fun test(blok: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(LIMIT_MS) { blok() } }

    private fun spojeni(s: Falesny) = PripojeniSpp(io, s, null)

    @Test
    fun uspechJeZabezpecenyASocketZustaneOtevreny() = test {
        val s = Falesny()
        val v = assertIs<VysledekPripojeni.Ok>(pripojSpp(io, { s }, null))
        assertEquals(true, v.zabezpecene)
        assertNull(v.zjistenyBle)
        assertEquals(ProfilTiskarny.PAKET_MAX, v.maxZapisB)
        assertEquals(0, s.zavrenych)

        v.spojeni.zapis(byteArrayOf(1, 2))
        v.spojeni.zavri()
        assertEquals(listOf<Byte>(1, 2), s.zapsano)
        assertEquals(1, s.zavrenych)
    }

    @Test
    fun poIOExceptionJednouNezabezpeceny() = test {
        val prvni = Falesny(selzeConnect = IOException())
        val druhy = Falesny()
        val pokusy = mutableListOf<Boolean>()
        val v = pripojSpp(
            io,
            { zabezpecene ->
                pokusy += zabezpecene
                if (zabezpecene) prvni else druhy
            },
            null,
        )
        assertEquals(false, assertIs<VysledekPripojeni.Ok>(v).zabezpecene)
        assertEquals(listOf(true, false), pokusy)
        assertTrue(prvni.zavrenych > 0)
        assertEquals(0, druhy.zavrenych)
    }

    @Test
    fun obaPokusyNeuspejiJeNedostupna() = test {
        val sockety = mutableListOf<Falesny>()
        val v = pripojSpp(io, { Falesny(selzeConnect = IOException()).also { sockety += it } }, null)
        assertEquals(VysledekPripojeni.Nedostupna, v)
        assertEquals(2, sockety.size)
        assertTrue(sockety.all { it.zavrenych > 0 })
    }

    @Test
    fun securityExceptionJeChybaBezDalsihoPokusu() = test {
        var pokusu = 0
        val s = Falesny(selzeConnect = SecurityException("tajné"))
        val v = pripojSpp(
            io,
            {
                pokusu++
                s
            },
            null,
        )
        assertEquals("SecurityException", assertIs<VysledekPripojeni.Chyba>(v).typ)
        assertEquals(1, pokusu)
        assertTrue(s.zavrenych > 0)
    }

    @Test
    fun zruseniBehemConnectZavreSocketANezkusiNezabezpeceny() = test {
        var pokusu = 0
        val s = Falesny(visiConnect = true)
        val uloha = launch(Dispatchers.Default) {
            pripojSpp(
                io,
                {
                    pokusu++
                    s
                },
                null,
            )
        }
        s.zacal.await()
        uloha.cancelAndJoin()
        assertTrue(s.dobehl())
        assertTrue(s.zavrenych > 0)
        assertEquals(1, pokusu)
    }

    @Test
    fun timeoutVolajicihoUvolniBlokovanyConnect() = test {
        val s = Falesny(visiConnect = true)
        assertNull(withTimeoutOrNull(KRATCE_MS) { pripojSpp(io, { s }, null) })
        assertTrue(s.dobehl())
        assertTrue(s.zavrenych > 0)
    }

    @Test
    fun uspechSoubeznySeZrusenimSocketZavre() = test {
        val s = Falesny(visiConnect = true, connectUspejeSeZavrenim = true)
        val vysledek = async(Dispatchers.Default) { pripojSpp(io, { s }, null) }
        s.zacal.await()
        vysledek.cancelAndJoin()
        assertTrue(vysledek.isCancelled)
        assertTrue(s.dobehl())
        assertTrue(s.zavrenych > 0)
    }

    @Test
    fun zruseniZablokovanehoZapisuZavreSocket() = test {
        val s = Falesny(visiWrite = true)
        assertNull(withTimeoutOrNull(KRATCE_MS) { spojeni(s).zapis(byteArrayOf(1)) })
        assertTrue(s.dobehl())
        assertTrue(s.zavrenych > 0)
    }

    @Test
    fun chybyZapisu() = test {
        assertFailsWith<IOException> { spojeni(Falesny(chybaWrite = IOException())).zapis(byteArrayOf(1)) }
        assertFailsWith<ZapisOdmitnut> { spojeni(Falesny(chybaWrite = SecurityException())).zapis(byteArrayOf(1)) }
    }

    private companion object {
        const val CEKANI_S = 10L
        const val LIMIT_MS = 30_000L
        const val KRATCE_MS = 200L
    }
}
