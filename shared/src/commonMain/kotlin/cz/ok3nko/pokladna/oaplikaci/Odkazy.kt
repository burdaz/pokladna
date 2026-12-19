package cz.ok3nko.pokladna.oaplikaci

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.about_open_failed
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.report_dialog_open
import cz.ok3nko.pokladna.resources.report_dialog_text
import cz.ok3nko.pokladna.resources.report_dialog_title
import cz.ok3nko.pokladna.resources.report_title
import cz.ok3nko.pokladna.ui.components.SdiletLogTlacitko
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

internal const val URL_KODU = "https://github.com/burdaz/pokladna"
internal const val URL_HLASENI = "$URL_KODU/issues/new/choose"
internal const val URL_ZASAD = "https://pokladna.ok3nko.cz/soukromi.html"
internal const val EMAIL_OSOBNI_UDAJE = "pokladna@ok3nko.cz"

/** Otevírání pevných adres v jiné aplikaci; [nejdeOtevrit] = adresa, pro kterou telefon žádnou aplikaci nemá. */
@Stable
internal class Odkazy(private val uriHandler: UriHandler) {
    var nejdeOtevrit by mutableStateOf<String?>(null)
        private set

    fun otevri(adresa: String) {
        nejdeOtevrit = try {
            uriHandler.openUri(adresa)
            null
        } catch (@Suppress("SwallowedException") _: IllegalArgumentException) {
            adresa.removePrefix("mailto:")
        }
    }
}

@Composable
internal fun rememberOdkazy(): Odkazy {
    val uriHandler = LocalUriHandler.current
    return remember(uriHandler) { Odkazy(uriHandler) }
}

/** Adresa k opsání, když ji telefon nemá čím otevřít. */
@Composable
internal fun ChybaOdkazu(odkazy: Odkazy) {
    val adresa = odkazy.nejdeOtevrit ?: return
    Text(
        text = stringResource(Res.string.about_open_failed, adresa),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Varování před otevřením veřejného hlášení na GitHubu. */
@Composable
internal fun DialogHlaseni(onOtevrit: () -> Unit, onZrusit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onZrusit,
        title = { Text(stringResource(Res.string.report_dialog_title)) },
        text = {
            Text(
                text = stringResource(Res.string.report_dialog_text),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = onOtevrit) { Text(stringResource(Res.string.report_dialog_open)) } },
        dismissButton = { TextButton(onClick = onZrusit) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

/** Chyba, kterou uživatel sám nevyřeší: nejdřív hlášení, pod ním log s upozorněním, komu ho poslat. */
@Composable
internal fun HlaseniALog() {
    NahlasitChybuTlacitko()
    SdiletLogTlacitko()
}

/** „Nahlásit chybu“ přímo na obrazovce, ze které se do Nastavení nejde dostat (evidence neběží, první nastavení). */
@Composable
internal fun NahlasitChybuTlacitko(modifier: Modifier = Modifier) {
    val odkazy = rememberOdkazy()
    var dialog by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        SekundarniAkce(text = stringResource(Res.string.report_title), onClick = { dialog = true })
        ChybaOdkazu(odkazy)
    }
    if (dialog) {
        DialogHlaseni(
            onOtevrit = {
                dialog = false
                odkazy.otevri(URL_HLASENI)
            },
            onZrusit = { dialog = false },
        )
    }
}
