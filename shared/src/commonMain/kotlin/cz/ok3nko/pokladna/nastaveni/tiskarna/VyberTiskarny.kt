package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.printing.BluetoothStav
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.KandidatTiskarny
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.printer_bt_allow
import cz.ok3nko.pokladna.resources.printer_bt_app_settings
import cz.ok3nko.pokladna.resources.printer_bt_denied
import cz.ok3nko.pokladna.resources.printer_bt_denied_ios
import cz.ok3nko.pokladna.resources.printer_bt_off
import cz.ok3nko.pokladna.resources.printer_bt_off_hint_ios
import cz.ok3nko.pokladna.resources.printer_bt_on
import cz.ok3nko.pokladna.resources.printer_bt_permission
import cz.ok3nko.pokladna.resources.printer_bt_permission_ios
import cz.ok3nko.pokladna.resources.printer_bt_restricted
import cz.ok3nko.pokladna.resources.printer_bt_settings
import cz.ok3nko.pokladna.resources.printer_bt_settings_failed
import cz.ok3nko.pokladna.resources.printer_bt_settings_hint
import cz.ok3nko.pokladna.resources.printer_bt_unavailable
import cz.ok3nko.pokladna.resources.printer_is_printer
import cz.ok3nko.pokladna.resources.printer_nearby_again
import cz.ok3nko.pokladna.resources.printer_nearby_allow
import cz.ok3nko.pokladna.resources.printer_nearby_empty
import cz.ok3nko.pokladna.resources.printer_nearby_error
import cz.ok3nko.pokladna.resources.printer_nearby_hint
import cz.ok3nko.pokladna.resources.printer_nearby_hint_ios
import cz.ok3nko.pokladna.resources.printer_nearby_permission
import cz.ok3nko.pokladna.resources.printer_nearby_search
import cz.ok3nko.pokladna.resources.printer_nearby_searching
import cz.ok3nko.pokladna.resources.printer_nearby_title
import cz.ok3nko.pokladna.resources.printer_not_printer
import cz.ok3nko.pokladna.resources.printer_paired_empty
import cz.ok3nko.pokladna.resources.printer_paired_error
import cz.ok3nko.pokladna.resources.printer_paired_title
import cz.ok3nko.pokladna.resources.printer_show_all
import cz.ok3nko.pokladna.resources.printer_unnamed
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Věta proč a „Povolit“; po odmítnutí cesta do nastavení aplikace. */
@Composable
internal fun Opravneni(bluetooth: BluetoothStav) {
    val proc = if (bluetooth.ios) Res.string.printer_bt_permission_ios else Res.string.printer_bt_permission
    Text(stringResource(proc), style = MaterialTheme.typography.bodyLarge)
    PlnaAkce(stringResource(Res.string.printer_bt_allow), bluetooth::povolit)
    if (bluetooth.odmitnuto) {
        Zamitnuto(bluetooth)
    }
}

@Composable
private fun Zamitnuto(bluetooth: BluetoothStav) {
    val text = if (bluetooth.ios) Res.string.printer_bt_denied_ios else Res.string.printer_bt_denied
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    SekundarniAkce(stringResource(Res.string.printer_bt_app_settings), bluetooth::otevriNastaveniAplikace)
}

/** Vypnutý Bluetooth: na Androidu systémový dotaz „Zapnout?“, iOS ho z aplikace neumí, jen poradí. */
@Composable
internal fun ZapnoutBluetooth(bluetooth: BluetoothStav) {
    if (bluetooth.ios) {
        Text(stringResource(Res.string.printer_bt_off_hint_ios), style = MaterialTheme.typography.bodyLarge)
    } else {
        PlnaAkce(stringResource(Res.string.printer_bt_on), bluetooth::zapnout)
    }
}

@Composable
internal fun VyberTiskarny(vyber: VyberUi, bluetooth: BluetoothStav, akce: AkceTiskarny) {
    when (bluetooth.stav) {
        StavBluetoothUi.NEDOSTUPNY ->
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.printer_bt_unavailable))

        StavBluetoothUi.CHYBI_OPRAVNENI -> Opravneni(bluetooth)

        StavBluetoothUi.VYPNUTY -> {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.printer_bt_off))
            ZapnoutBluetooth(bluetooth)
        }

        StavBluetoothUi.OMEZENY ->
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.printer_bt_restricted))

        StavBluetoothUi.ZAPNUTY -> {
            // SPP (spárované tiskárny) umí jen Android
            if (vyber.lzeSparovat) Sparovane(vyber, bluetooth, akce)
            if (vyber.lzeHledat) VOkoli(vyber, bluetooth, akce)
        }
    }
    if (bluetooth.nastaveniSelhalo) {
        StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.printer_bt_settings_failed))
    }
}

/**
 * Oddíl „Hledat v okolí“ (BLE, docs/47 kap. 5.3): hledá se až na ťuknutí, oprávnění k hledání se žádá teprve tady
 * (docs/47 kap. 13.2). Nalezené zůstávají vidět i po skončení hledání.
 */
@Composable
private fun VOkoli(vyber: VyberUi, bluetooth: BluetoothStav, akce: AkceTiskarny) {
    Text(stringResource(Res.string.printer_nearby_title), style = MaterialTheme.typography.titleMedium)
    val hint = if (bluetooth.ios) Res.string.printer_nearby_hint_ios else Res.string.printer_nearby_hint
    Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium)
    if (!bluetooth.hledaniPovoleno) {
        Text(stringResource(Res.string.printer_nearby_permission), style = MaterialTheme.typography.bodyLarge)
        SekundarniAkce(stringResource(Res.string.printer_nearby_allow), bluetooth::povolitHledani)
        if (bluetooth.hledaniOdmitnuto) Zamitnuto(bluetooth)
        return
    }
    if (vyber.chybaHledani) StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.printer_nearby_error))
    vyber.okoli.forEach { k -> key(k.adresa) { Kandidat(k, akce.onVybrat) } }
    when {
        vyber.hledani -> StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.printer_nearby_searching))

        vyber.prohledano && vyber.okoli.isEmpty() && !vyber.chybaHledani ->
            Text(stringResource(Res.string.printer_nearby_empty), style = MaterialTheme.typography.bodyLarge)

        else -> Unit
    }
    if (!vyber.hledani) {
        val text = if (vyber.prohledano) Res.string.printer_nearby_again else Res.string.printer_nearby_search
        SekundarniAkce(stringResource(text), akce.onHledat)
    }
}

/** Oddíl spárovaných tiskáren (SPP). */
@Composable
private fun Sparovane(vyber: VyberUi, bluetooth: BluetoothStav, akce: AkceTiskarny) {
    Text(stringResource(Res.string.printer_paired_title), style = MaterialTheme.typography.titleMedium)
    if (vyber.chyba) StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.printer_paired_error))
    val (ostatni, tiskarny) = vyber.sparovane.partition { it.jineZarizeni }
    val zobrazene = if (vyber.zobrazitVse) tiskarny + ostatni else tiskarny
    if (zobrazene.isEmpty() && !vyber.chyba) {
        Text(stringResource(Res.string.printer_paired_empty), style = MaterialTheme.typography.bodyLarge)
    }
    zobrazene.forEach { Kandidat(it, akce.onVybrat) }
    if (!vyber.zobrazitVse && ostatni.isNotEmpty()) {
        SekundarniAkce(stringResource(Res.string.printer_show_all), akce.onZobrazitVse)
    }
    Text(stringResource(Res.string.printer_bt_settings_hint), style = MaterialTheme.typography.bodyMedium)
    SekundarniAkce(stringResource(Res.string.printer_bt_settings), bluetooth::otevriParovani)
}

@Composable
private fun Kandidat(k: KandidatTiskarny, onVybrat: (KandidatTiskarny) -> Unit) {
    val rozmery = PokladnaTheme.rozmery
    Surface(
        onClick = { onVybrat(k) },
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(rozmery.okraj)) {
            Text(
                k.nazev.ifBlank { stringResource(Res.string.printer_unnamed) },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(k.konecAdresy, style = MaterialTheme.typography.bodyMedium)
            if (k.jineZarizeni) {
                Text(stringResource(Res.string.printer_not_printer), style = MaterialTheme.typography.bodyMedium)
            } else if (k.druh == DruhPripojeni.BLE && k.pravdepodobneTiskarna) {
                Text(stringResource(Res.string.printer_is_printer), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
