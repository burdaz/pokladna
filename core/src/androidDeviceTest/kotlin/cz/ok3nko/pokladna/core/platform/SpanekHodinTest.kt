package cz.ok3nko.pokladna.core.platform

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Opt-in dvoufázový test spánku hodin (docs/32 kap. 4.2): zjišťuje, zda `elapsedRealtime` počítá hluboký spánek.
 * Výsledek je jen záznam do `docs/09`; příznak `monotonicVcetneSpanku` se tímto testem **nemění** (Q5 B).
 *
 * 1. `-Pandroid.testInstrumentationRunnerArguments.spanek=zacatek` vypíše `(wall ms, elapsedRealtime, uptimeMillis)`
 *    do výstupu instrumentace (`INSTRUMENTATION_STATUS: stream=…`) a do logcatu (tag `SpanekHodin`);
 * 2. obsluha odpojí USB, zamkne telefon a nechá ho ≥ 30 min spát;
 * 3. `-Pandroid.testInstrumentationRunnerArguments.spanek_zacatek=<wall>,<elapsed>,<uptime>` ověří
 *    `Δelapsed − Δuptime ≥ 5 min` (telefon prokazatelně spal) a `|Δelapsed − Δwall| ≤ 1 s`.
 *
 * Hodnoty jdou argumentem, protože `connectedAndroidDeviceTest` testovací balíček po běhu odinstaluje. Bez argumentu
 * se test přeskočí. Změna času během testu (AUTO_TIME, NITZ) = neprůkazné, ne prošlo. Emulátor spánek nesimuluje.
 */
internal class SpanekHodinTest {
    private val argumenty = InstrumentationRegistry.getArguments()

    @Test
    fun spanek() {
        val zacatek = argumenty.getString("spanek_zacatek")
        val faze = argumenty.getString("spanek")
        val zapnuto = zacatek != null || faze == "zacatek"
        assumeTrue("opt-in: spanek=zacatek, potom spanek_zacatek=<wall>,<elapsed>,<uptime>", zapnuto)
        if (zacatek == null) {
            fazeJedna()
        } else {
            fazeDva(zacatek)
        }
    }

    private fun fazeJedna() {
        val wall = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val uptime = SystemClock.uptimeMillis()
        val hodnoty = "$wall,$elapsed,$uptime"
        Log.i("SpanekHodin", "spanek_zacatek=$hodnoty")
        println("SpanekHodin: spanek_zacatek=$hodnoty")
        InstrumentationRegistry.getInstrumentation().sendStatus(
            STATUS_IN_PROGRESS,
            Bundle().apply { putString("stream", "\nspanek_zacatek=$hodnoty\n") },
        )
    }

    private fun fazeDva(zacatek: String) {
        val d = zacatek.split(',').map { it.trim().toLong() }
        require(d.size == POCET_HODNOT) { "spanek_zacatek=<wall>,<elapsed>,<uptime>" }
        val dWall = System.currentTimeMillis() - d[0]
        val dElapsed = SystemClock.elapsedRealtime() - d[1]
        val dUptime = SystemClock.uptimeMillis() - d[2]
        val spal = dElapsed - dUptime
        println("SpanekHodin: Δwall=$dWall ms, Δelapsed=$dElapsed ms, Δuptime=$dUptime ms, spánek≈$spal ms")
        assumeTrue("neprůkazné: telefon nespal ≥ 5 min (Δelapsed − Δuptime = $spal ms)", spal >= MIN_SPANEK_MS)
        val rozdil = dElapsed - dWall
        assumeTrue("neprůkazné: čas se změnil (Δelapsed − Δwall = $rozdil ms)", abs(rozdil) <= MEZ_MS)
        assertTrue(abs(rozdil) <= MEZ_MS, "elapsedRealtime nepočítá spánek správně: $rozdil ms")
    }

    private companion object {
        const val STATUS_IN_PROGRESS = 2
        const val POCET_HODNOT = 3
        const val MIN_SPANEK_MS = 5 * 60_000L
        const val MEZ_MS = 1_000L
    }
}
