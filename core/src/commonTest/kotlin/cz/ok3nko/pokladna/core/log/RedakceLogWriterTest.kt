@file:OptIn(ExperimentalKermitApi::class)

package cz.ok3nko.pokladna.core.log

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RedakceLogWriterTest {
    private val cil = TestLogWriter(Severity.Verbose)
    private val w = RedakceLogWriter(cil)

    private fun posledni() = cil.logs.last()

    @Test
    fun vyjimkaSEmailemNaErrorRedigovanyStacktrace() {
        w.log(
            Severity.Error,
            "selhalo pro jan@example.cz",
            Tagy.FRONTA,
            IllegalStateException("adresát jan@example.cz"),
        )
        val z = posledni()
        assertNull(z.throwable)
        assertEquals(Severity.Error, z.severity)
        assertFalse("jan@example.cz" in z.message)
        val radky = z.message.split('\n')
        assertEquals("selhalo pro <email>", radky[0])
        assertTrue(radky.size > 2, "čekám rámce stacktrace")
        radky.drop(1).forEach { assertTrue(it.startsWith(Redakce.PREDPONA_STACKTRACE), it) }
        assertTrue(radky[1].contains("IllegalStateException: adresát <email>"), radky[1])
    }

    @Test
    fun vyjimkaNaInfoJenPrvniRadek() {
        w.log(Severity.Info, "varování", "", IllegalArgumentException("špatně"))
        val radky = posledni().message.split('\n')
        assertEquals(2, radky.size)
        assertTrue(radky[1].startsWith(Redakce.PREDPONA_STACKTRACE))
        assertTrue(radky[1].endsWith("IllegalArgumentException: špatně"), radky[1])
    }

    @Test
    fun zruseniNeniChyba() {
        w.log(Severity.Error, "přerušeno", Tagy.FRONTA, CancellationException("job zrušen"))
        val z = posledni()
        assertEquals(Severity.Info, z.severity)
        assertEquals("přerušeno\n${Redakce.PREDPONA_STACKTRACE}zrušeno: CancellationException", z.message)
        // nižší úroveň se nezvyšuje
        w.log(Severity.Debug, "x", "", CancellationException())
        assertEquals(Severity.Debug, posledni().severity)
    }

    @Test
    fun timeoutJeChyba() {
        val timeout = try {
            runBlocking { withTimeout(1) { delay(1_000) } }
            error("nevypršelo")
        } catch (e: TimeoutCancellationException) {
            e
        }
        w.log(Severity.Error, "odeslání nestihlo odpověď", Tagy.FRONTA, timeout)
        val z = posledni()
        assertEquals(Severity.Error, z.severity)
        assertTrue("TimeoutCancellationException" in z.message, z.message)
        assertFalse("zrušeno:" in z.message)
    }

    @Test
    fun crLfARidiciZnakyEscapovane() {
        w.log(Severity.Info, "a\nb\r\n2026-12-12T09:15:30.123Z Error: (Eet) podvrh\u001b[31m ‮\u0085", "", null)
        val m = posledni().message
        assertFalse(m.any { it == '\n' || it == '\r' || it == '\u001b' || it == ' ' || it == '‮' || it == '\u0085' })
        assertEquals("a\\nb\\r\\n2026-12-12T09:15:30.123Z Error: (Eet) podvrh\\u001b[31m\\u2028\\u202e\\u0085", m)
        // TAB zůstává
        w.log(Severity.Info, "a\tb", "", null)
        assertEquals("a\tb", posledni().message)
    }

    @Test
    fun radkyStacktraceEscapovane() {
        w.log(Severity.Warn, "x", "", RuntimeException("řádek1\r\nřádek2 \u001b"))
        val radky = posledni().message.split('\n')
        radky.drop(1).forEach { assertTrue(it.startsWith(Redakce.PREDPONA_STACKTRACE), it) }
        assertFalse(posledni().message.contains('\u001b'))
        assertTrue(radky.any { it == "${Redakce.PREDPONA_STACKTRACE}řádek2 \\u001b" }, radky.joinToString("|"))
    }

    @Test
    fun orezZpravyAStacktrace() {
        w.log(Severity.Info, "slovo ".repeat(4_000), "", null)
        val m = posledni().message
        assertTrue(m.length < Redakce.LIMIT_ZPRAVY + 40, "délka ${m.length}")
        assertTrue(m.endsWith(" znaků]") && "…[oříznuto " in m, m.takeLast(60))

        w.log(Severity.Error, "e", "", RuntimeException("b ".repeat(40_000)))
        val s = posledni().message.substringAfter('\n')
        assertTrue(s.length < Redakce.LIMIT_STACKTRACE + 40, "délka ${s.length}")
        assertTrue(s.contains("…[oříznuto "))
    }

    @Test
    fun tvrdyLimitVstupuPredRedakci() {
        // 100 kB bez konce: redakce běží nad nejvýš 64 kB
        val vstup = "<v4:Data " + "x".repeat(100_000)
        w.log(Severity.Info, vstup, "", null)
        assertEquals(Redakce.XML, posledni().message)
    }

    @Test
    fun tagEscapovanyAIsLoggableDelegovany() {
        w.log(Severity.Info, "x", "Ta\ng", null)
        assertEquals("Ta\\ng", posledni().tag)
        val jenWarn = RedakceLogWriter(TestLogWriter(Severity.Warn))
        assertFalse(jenWarn.isLoggable("", Severity.Info))
        assertTrue(jenWarn.isLoggable("", Severity.Error))
    }
}
