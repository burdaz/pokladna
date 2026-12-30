package cz.ok3nko.pokladna.oznameni

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.notif_allow
import cz.ok3nko.pokladna.resources.notif_ask_text
import cz.ok3nko.pokladna.resources.notif_ask_text_ios
import cz.ok3nko.pokladna.resources.notif_ask_title
import cz.ok3nko.pokladna.resources.notif_not_now
import cz.ok3nko.pokladna.resources.notif_off_bar
import cz.ok3nko.pokladna.resources.notif_open_settings
import cz.ok3nko.pokladna.resources.notif_settings_failed
import cz.ok3nko.pokladna.resources.notif_settings_short
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import org.jetbrains.compose.resources.stringResource

/** Pruh „Oznámení jsou vypnutá“ (Stav EET, konec prvního nastavení); zapnutá nebo nepodporovaná = nic. */
@Composable
internal fun OznameniPruh(o: OznameniStav) {
    if (!o.vypnuta) return
    StavovyPruh(
        uroven = UrovenStavu.VAROVANI,
        text = stringResource(Res.string.notif_off_bar),
        // vypnutá v telefonu: žádost by nepomohla, ťuknutí otevře nastavení
        akce = stringResource(
            if (o.stav == StavOznameni.CHYBI_OPRAVNENI) Res.string.notif_allow else Res.string.notif_settings_short,
        ),
        onAkce = o::zmenit,
    )
    OznameniDoplnek(o)
}

/** Dialog vysvětlení, cesta do nastavení telefonu po odmítnutí a návod, když se neotevře. */
@Composable
internal fun OznameniDoplnek(o: OznameniStav) {
    if (o.odmitnuto) SekundarniAkce(stringResource(Res.string.notif_open_settings), o::otevriNastaveni)
    if (o.nastaveniSelhalo) StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.notif_settings_failed))
    if (o.dialog) {
        AlertDialog(
            onDismissRequest = o::tedNe,
            title = { Text(stringResource(Res.string.notif_ask_title)) },
            text = {
                val text = if (o.jenCekajiciTrzby) Res.string.notif_ask_text_ios else Res.string.notif_ask_text
                Text(stringResource(text))
            },
            confirmButton = { TextButton(onClick = o::povolit) { Text(stringResource(Res.string.notif_allow)) } },
            dismissButton = { TextButton(onClick = o::tedNe) { Text(stringResource(Res.string.notif_not_now)) } },
        )
    }
}
