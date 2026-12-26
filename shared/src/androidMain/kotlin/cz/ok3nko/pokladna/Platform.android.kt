package cz.ok3nko.pokladna

import android.os.Build

actual fun platformName(): String =
    "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}"

/** Android ochranu souborů iOS nepoužívá (adresář DB chrání sandbox a `allowBackup=false`). */
internal actual fun stavOchranySouboru(): String? = null

internal actual fun jeIos(): Boolean = false

/** Android stav pozadí nezjišťuje (`StavPozadiVzdyDostupne`). */
internal actual fun stavPozadiProDiagnostiku(): String? = null
