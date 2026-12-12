@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.log

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.HlavickaExportu
import cz.ok3nko.pokladna.core.log.InstanceLogovani
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.core.log.NastaveniLogu
import java.io.File
import java.util.TimeZone
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

private val instance = InstanceLogovani()
private val platformaRef = AtomicReference<PlatformaExportu?>(null)

/**
 * Inicializuje logování procesu a vrátí jedinou instanci (idempotentní, vláknově bezpečné).
 * Logy: `noBackupFilesDir/logs` (vždy mimo cloudovou zálohu i přenos zařízení), exporty:
 * `cacheDir/export-logu` (sdílí je FileKitFileProvider, cesta v `res/xml/filekit_file_paths.xml`).
 * Debug podle [ladiciBuild] (výchozí `FLAG_DEBUGGABLE`, fail-closed): od Verbose + Logcat; release: od Info, jen soubor.
 * Globální Kermit dostane stejné writery jen jako pojistku – kód má používat [Logovani.logger].
 * Chyby souborů aplikaci neshodí (viz [Logovani.problemy]).
 *
 * @throws IllegalStateException při opakovaném volání s jinými parametry
 */
fun inicializujLogovani(kontext: Context, ladiciBuild: Boolean = jeLadiciSestaveni(kontext)): Logovani {
    val app = kontext.applicationContext
    val nastaveni = NastaveniLogu(
        adresar = File(app.noBackupFilesDir, "logs").absolutePath,
        ladiciBuild = ladiciBuild,
    )
    return instance.ziskej(nastaveni) { n ->
        val logovani = Logovani.vytvor(n)
        Logger.setLogWriters(logovani.writery)
        Logger.setMinSeverity(logovani.minUroven)
        val platforma = PlatformaExportu(
            adresar = File(app.cacheDir, "export-logu").absolutePath,
            hlavicka = { hlavicka(app, n.ladiciBuild) },
        )
        logovani.uklidExporty(platforma.adresar)
        platformaRef.store(platforma)
        logovani
    }
}

/** Fail-closed: při jakékoli nejistotě release (stejná logika jako SestaveniInfo ve startPokladnaDi). */
fun jeLadiciSestaveni(kontext: Context): Boolean =
    runCatching { (kontext.applicationContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 }
        .getOrDefault(false)

internal actual fun platformaExportu(): PlatformaExportu =
    checkNotNull(platformaRef.load()) { "Nejdřív zavolej inicializujLogovani(kontext)" }

private fun hlavicka(app: Context, ladici: Boolean): HlavickaExportu {
    val balicek = app.packageManager.getPackageInfo(app.packageName, 0)
    return HlavickaExportu(
        verzeAplikace = "${balicek.versionName} (${balicek.longVersionCode})",
        os = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        model = "${Build.MANUFACTURER} ${Build.MODEL}",
        typBuildu = if (ladici) "debug" else "release",
        pasmo = TimeZone.getDefault().id,
    )
}
