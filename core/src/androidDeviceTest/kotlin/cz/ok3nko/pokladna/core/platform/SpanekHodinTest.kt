package cz.ok3nko.pokladna.core.platform

import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.fail

/**
 * Opt-in dvoufázový test spánku hodin (docs/32 kap. 4.2): zjišťuje, zda `elapsedRealtime` počítá hluboký spánek.
 * Výsledek je jen záznam do `docs/09`; příznak `monotonicVcetneSpanku` se tímto testem **nemění** (Q5 B).
 *
 * 1. `-Pandroid.testInstrumentationRunnerArguments.spanek=zacatek` vypíše `(wall ms, elapsedRealtime, uptimeMillis,
 *    AUTO_TIME)` do výstupu instrumentace (`INSTRUMENTATION_STATUS: stream=…`) a do logcatu (tag `SpanekHodin`);
 * 2. obsluha odpojí USB, zamkne telefon a nechá ho ≥ 30 min spát;
 * 3. `-Pandroid.testInstrumentationRunnerArguments.spanek_zacatek=<wall>,<elapsed>,<uptime>,<auto>` ověří
 *    `Δelapsed − Δuptime ≥ 5 min` (telefon prokazatelně spal) a `|Δelapsed − Δwall| ≤ 1 s`.
 *
 * Neprůkazné (`assume`, ne prošlo) je jen: telefon nespal ≥ 5 min, nebo odchylka > 1 s při zapnutém automatickém
 * čase (`AUTO_TIME` v kterékoli fázi: NTP/NITZ mohly hodiny přestavit). Odchylka > 1 s při vypnutém automatickém čase
 * test **shodí** (hodiny podle `elapsedRealtime` spánek nepočítají správně). Hodnoty jdou argumentem, protože
 * `connectedAndroidDeviceTest` testovací balíček po běhu odinstaluje. Bez argumentu se test přeskočí. Emulátor spánek
 * nesimuluje. Výsledek se vždy vypíše do výstupu instrumentace.
 */
internal class SpanekHodinTest {
    private val argumenty = InstrumentationRegistry.getArguments()

    @Test
    fun spanek() {
        val zacatek = argumenty.getString("spanek_zacatek")
        val zapnuto = zacatek != null || argumenty.getString("spanek") == "zacatek"
        assumeTrue("opt-in: spanek=zacatek, potom spanek_zacatek=<wall>,<elapsed>,<uptime>,<auto>", zapnuto)
        if (zacatek == null) {
            fazeJedna()
        } else {
            fazeDva(zacatek)
        }
    }

    private fun autoCas(): Int {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        return Settings.Global.getInt(ctx.contentResolver, Settings.Global.AUTO_TIME, 0)
    }

    private fun vypis(text: String) {
        Log.i("SpanekHodin", text)
        println("SpanekHodin: $text")
        InstrumentationRegistry.getInstrumentation().sendStatus(
            STATUS_IN_PROGRESS,
            Bundle().apply { putString("stream", "\nSpanekHodin: $text\n") },
        )
    }

    private fun fazeJedna() {
        val hodnoty = "${System.currentTimeMillis()},${SystemClock.elapsedRealtime()}," +
            "${SystemClock.uptimeMillis()},${autoCas()}"
        vypis("spanek_zacatek=$hodnoty")
    }

    private fun fazeDva(zacatek: String) {
        val d = zacatek.split(',').map { it.trim().toLong() }
        require(d.size == POCET_HODNOT) { "spanek_zacatek=<wall>,<elapsed>,<uptime>,<auto>" }
        val dWall = System.currentTimeMillis() - d[0]
        val dElapsed = SystemClock.elapsedRealtime() - d[1]
        val dUptime = SystemClock.uptimeMillis() - d[2]
        val auto = d[AUTO_INDEX] != 0L || autoCas() != 0
        val spal = dElapsed - dUptime
        val rozdil = dElapsed - dWall
        vypis(
            "Δwall=$dWall ms, Δelapsed=$dElapsed ms, Δuptime=$dUptime ms, spánek≈$spal ms, " +
                "Δelapsed−Δwall=$rozdil ms, auto=$auto",
        )
        assumeTrue("neprůkazné: telefon nespal ≥ 5 min (Δelapsed − Δuptime = $spal ms)", spal >= MIN_SPANEK_MS)
        if (abs(rozdil) > MEZ_MS) {
            assumeTrue("neprůkazné: automatický čas mohl hodiny přestavit (Δelapsed − Δwall = $rozdil ms)", !auto)
            fail("elapsedRealtime nepočítá spánek správně: Δelapsed − Δwall = $rozdil ms (automatický čas vypnut)")
        }
        vypis("výsledek: elapsedRealtime počítá spánek (|Δelapsed − Δwall| ≤ 1 s)")
    }

    private companion object {
        const val STATUS_IN_PROGRESS = 2
        const val POCET_HODNOT = 4
        const val AUTO_INDEX = 3
        const val MIN_SPANEK_MS = 5 * 60_000L
        const val MEZ_MS = 1_000L
    }
}
