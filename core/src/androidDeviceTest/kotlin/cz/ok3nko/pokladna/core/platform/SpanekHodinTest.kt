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
 *    prokazatelný spánek ≥ 5 min (vypnutý `AUTO_TIME`: `Δwall − Δuptime`, zapnutý: `Δelapsed − Δuptime`) a
 *    `|Δelapsed − Δwall| ≤ 1 s`. Restart mezi fázemi (záporné nebo nekonzistentní Δ) = neprůkazné.
 *
 * Spánek se při vypnutém automatickém čase měří jako `Δwall − Δuptime` (wall je spolehlivá reference; kdyby
 * `elapsedRealtime` spánek nepočítal, bylo by `Δelapsed ≈ Δuptime` a test by to nepoznal), při zapnutém jako
 * `Δelapsed − Δuptime`. Neprůkazné (`assume`, ne prošlo) je jen: telefon nespal ≥ 5 min, nebo odchylka > 1 s při
 * zapnutém automatickém čase (`AUTO_TIME` v kterékoli fázi: NTP/NITZ mohly hodiny přestavit). Odchylka > 1 s při
 * vypnutém automatickém čase test **shodí**. Výstup (instrumentace i logcat, tag `SpanekHodin`) vždy začíná
 * PROŠLO / SELHALO / NEPRŮKAZNÉ a nese všechny hodnoty Δ. Hodnoty jdou argumentem, protože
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
        val rozdil = dElapsed - dWall
        // vypnutý automatický čas: wall je spolehlivá reference, spánek = Δwall − Δuptime (i když elapsedRealtime
        // spánek nepočítá, Δelapsed ≈ Δuptime); zapnutý: wall mohl skočit, spánek = Δelapsed − Δuptime
        val spal = if (auto) dElapsed - dUptime else dWall - dUptime
        val hlavicka = "Δwall=$dWall ms, Δelapsed=$dElapsed ms, Δuptime=$dUptime ms, spánek≈$spal ms " +
            "(${if (auto) "Δelapsed−Δuptime" else "Δwall−Δuptime"}), Δelapsed−Δwall=$rozdil ms, auto=$auto"
        // restart mezi fázemi (čítače elapsedRealtime/uptimeMillis se vynulovaly): hodnoty nelze porovnat
        if (dElapsed < 0 || dUptime < 0 || dUptime > dElapsed + MEZ_MS) {
            vypis("NEPRŮKAZNÉ: restart mezi fázemi (záporné nebo nekonzistentní Δ); $hlavicka")
            assumeTrue("neprůkazné: restart mezi fázemi", false)
        }
        if (spal < MIN_SPANEK_MS) {
            val podleWall = dWall - dUptime
            val dodatek = if (auto && podleWall >= MIN_SPANEK_MS) {
                " – spal podle wall (Δwall−Δuptime=$podleWall ms), elapsedRealtime spánek nepočítá?"
            } else {
                ""
            }
            vypis("NEPRŮKAZNÉ: telefon nespal ≥ 5 min$dodatek; $hlavicka")
            assumeTrue("neprůkazné: telefon nespal ≥ 5 min", false)
        }
        if (abs(rozdil) <= MEZ_MS) {
            vypis("PROŠLO: elapsedRealtime počítá spánek (|Δelapsed − Δwall| ≤ 1 s); $hlavicka")
        } else if (auto) {
            vypis("NEPRŮKAZNÉ: automatický čas mohl hodiny přestavit; $hlavicka")
            assumeTrue("neprůkazné: automatický čas", false)
        } else {
            vypis("SELHALO: elapsedRealtime nepočítá spánek správně; $hlavicka")
            fail("elapsedRealtime nepočítá spánek správně: Δelapsed − Δwall = $rozdil ms (automatický čas vypnut)")
        }
    }

    private companion object {
        const val STATUS_IN_PROGRESS = 2
        const val POCET_HODNOT = 4
        const val AUTO_INDEX = 3
        const val MIN_SPANEK_MS = 5 * 60_000L
        const val MEZ_MS = 1_000L
    }
}
