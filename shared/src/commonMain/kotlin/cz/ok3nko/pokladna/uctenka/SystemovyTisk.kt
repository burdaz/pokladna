package cz.ok3nko.pokladna.uctenka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.receipt_screen_system_print
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import org.jetbrains.compose.resources.stringResource

/**
 * PDF účtenky připravené pro systémový tisk (docs/47 kap. 5.4): obsah z výsledku vydání TISK, [nazev] je název
 * souboru bez přípony (název úlohy, „Uložit jako PDF“ ho nabídne). `toString` bez obsahu.
 */
class PdfKTisku(val data: ByteArray, val nazev: String) {
    override fun toString() = "PdfKTisku(${data.size} B)"
}

/**
 * Systémový tisk platformy (Android `PrintManager`). [predej] je synchronní: mezi převzetím úlohy z ViewModelu a
 * předáním systému nic nečeká, takže ani otočení obrazovky úlohu nezdvojí. `false` = tisk nešel spustit.
 */
fun interface SystemovyTisk {
    fun predej(pdf: PdfKTisku): Boolean
}

/** Systémový tisk pro tuto obrazovku; `null` = platforma ho nenabízí (iOS, AirPrint až s „iOS release“). */
@Composable
internal expect fun rememberSystemovyTisk(): SystemovyTisk?

/**
 * „Vytisknout přes systém…“ pod ostatními tlačítky obrazovky Účtenka a předání připraveného PDF systému. Na platformě
 * bez systémového tisku nic nevykreslí.
 */
@Composable
internal fun SystemovyTiskUctenky(uiState: UctenkaUiState, onTisk: () -> Unit, onPredano: (Boolean) -> Unit) {
    val system = rememberSystemovyTisk() ?: return
    val pdf = uiState.systemovyTisk
    LaunchedEffect(pdf) {
        if (pdf != null) onPredano(system.predej(pdf))
    }
    SekundarniAkce(
        text = stringResource(Res.string.receipt_screen_system_print),
        onClick = onTisk,
        enabled = !uiState.bezi && !uiState.tisk.tiskne,
    )
}
