package cz.ok3nko.pokladna.log

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.HlavickaExportu
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.core.log.NastaveniLogu
import java.io.File
import java.util.TimeZone

private object DrzakLogovani {
    val zamek = Any()
    var logovani: Logovani? = null
    var platforma: PlatformaExportu? = null
}

/**
 * Inicializuje logování procesu a vrátí jedinou instanci (idempotentní, vláknově bezpečné).
 * Logy: `noBackupFilesDir/logs` (vždy mimo cloudovou zálohu i přenos zařízení), exporty:
 * `cacheDir/export-logu` (sdílí je FileKitFileProvider, cesta v `res/xml/filekit_file_paths.xml`).
 * Debug podle `FLAG_DEBUGGABLE`: od Verbose + Logcat; release: od Info, jen soubor.
 * Globální Kermit dostane stejné writery jen jako pojistku – kód má používat [Logovani.logger].
 *
 * @throws IllegalStateException při opakovaném volání s jinými parametry
 */
fun inicializujLogovani(kontext: Context): Logovani {
    val app = kontext.applicationContext
    val nastaveni = NastaveniLogu(
        adresar = File(app.noBackupFilesDir, "logs").absolutePath,
        ladiciBuild = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
    )
    synchronized(DrzakLogovani.zamek) {
        DrzakLogovani.logovani?.let { existujici ->
            check(existujici.nastaveni == nastaveni) { "Logování už je inicializované s jinými parametry" }
            return existujici
        }
        val logovani = Logovani.vytvor(nastaveni)
        Logger.setLogWriters(logovani.writery)
        Logger.setMinSeverity(logovani.minUroven)
        val platforma = PlatformaExportu(
            adresar = File(app.cacheDir, "export-logu").absolutePath,
            hlavicka = { hlavicka(app, nastaveni.ladiciBuild) },
        )
        logovani.uklidExporty(platforma.adresar)
        DrzakLogovani.platforma = platforma
        DrzakLogovani.logovani = logovani
        return logovani
    }
}

internal actual fun platformaExportu(): PlatformaExportu =
    synchronized(DrzakLogovani.zamek) {
        checkNotNull(DrzakLogovani.platforma) { "Nejdřív zavolej inicializujLogovani(kontext)" }
    }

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
