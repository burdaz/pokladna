@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.log

import android.content.Context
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

/** Adresář logů hlavního procesu a zkušebního procesu (docs/45 kap. 3.1) v `noBackupFilesDir`. */
internal const val ADRESAR_LOGU = "logs"
internal const val ADRESAR_LOGU_ZKOUSKY = "logs-zkouska"

private val instance = InstanceLogovani()
private val platformaRef = AtomicReference<PlatformaExportu?>(null)

/**
 * Inicializuje logování procesu a vrátí jedinou instanci (idempotentní, vláknově bezpečné).
 * Logy: `noBackupFilesDir/logs` (vždy mimo cloudovou zálohu i přenos zařízení), exporty:
 * `cacheDir/export-logu` (sdílí je FileKitFileProvider, cesta v `res/xml/filekit_file_paths.xml`).
 * Volá jen start (`provedStart`, docs/27) po vyhodnocení pojistky prostředí:
 * [ladiciBuild] `true` jen u ověřeného ladicího buildu (od Verbose + Logcat), jinak release (od Info, jen soubor).
 * [typBinarky] (`debug`/`release`/`?`) jde do hlavičky exportu – skutečný typ binárky, ne úroveň logování.
 * Globální Kermit dostane stejné writery jen jako pojistku – kód má používat [Logovani.logger].
 * Chyby souborů aplikaci neshodí (viz [Logovani.problemy]).
 *
 * @throws IllegalStateException při opakovaném volání s jinými parametry
 */
internal fun inicializujLogovani(
    kontext: Context,
    ladiciBuild: Boolean,
    typBinarky: String,
    adresarLogu: String = ADRESAR_LOGU,
): Logovani {
    val app = kontext.applicationContext
    val nastaveni = NastaveniLogu(
        adresar = File(app.noBackupFilesDir, adresarLogu).absolutePath,
        ladiciBuild = ladiciBuild,
    )
    return instance.ziskej(nastaveni) { n ->
        val logovani = Logovani.vytvor(n)
        Logger.setLogWriters(logovani.writery)
        Logger.setMinSeverity(logovani.minUroven)
        val platforma = PlatformaExportu(
            adresar = File(app.cacheDir, "export-logu").absolutePath,
            hlavicka = { hlavicka(app, typBinarky) },
        )
        // zkouška (logs-zkouska) při startu exporty neuklízí; kopie starší 24 h maže až sdílení logu
        // v kterémkoli procesu
        if (adresarLogu == ADRESAR_LOGU) logovani.uklidExporty(platforma.adresar)
        platformaRef.store(platforma)
        // verze je jen popis: její chyba nesmí zabránit startu
        zapniZachytPadu(n.adresar, logovani.logger, runCatching { verze(app) }.getOrDefault("?"))
        logovani
    }
}

private fun verze(app: Context): String {
    val balicek = app.packageManager.getPackageInfo(app.packageName, 0)
    return "${balicek.versionName} (${balicek.longVersionCode})"
}

internal actual fun logovaniProcesu(): Logovani? = instance.aktualni

internal actual fun platformaExportu(): PlatformaExportu =
    checkNotNull(platformaRef.load()) { "Nejdřív zavolej inicializujLogovani(kontext)" }

private fun hlavicka(app: Context, typBinarky: String) = HlavickaExportu(
    verzeAplikace = verze(app),
    os = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    model = "${Build.MANUFACTURER} ${Build.MODEL}",
    typBuildu = typBinarky,
    pasmo = TimeZone.getDefault().id,
)
