package cz.ok3nko.pokladna.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import cz.ok3nko.pokladna.core.zaloha.PosledniZaloha
import cz.ok3nko.pokladna.core.zaloha.PotvrzeniZalohy
import cz.ok3nko.pokladna.core.zaloha.PrehledZalohy
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.backup_action_save
import cz.ok3nko.pokladna.resources.backup_action_send
import cz.ok3nko.pokladna.resources.backup_done_shared
import cz.ok3nko.pokladna.resources.backup_intro
import cz.ok3nko.pokladna.resources.backup_last_checked
import cz.ok3nko.pokladna.resources.backup_last_shared
import cz.ok3nko.pokladna.resources.backup_missing_deferred
import cz.ok3nko.pokladna.resources.backup_missing_deferred_unknown
import cz.ok3nko.pokladna.resources.backup_no_eet_send
import cz.ok3nko.pokladna.resources.backup_none
import cz.ok3nko.pokladna.resources.backup_offer_last
import cz.ok3nko.pokladna.resources.backup_offer_none
import cz.ok3nko.pokladna.resources.backup_offer_save
import cz.ok3nko.pokladna.resources.backup_offer_send
import cz.ok3nko.pokladna.resources.backup_offer_skip
import cz.ok3nko.pokladna.resources.backup_offer_title
import cz.ok3nko.pokladna.resources.backup_shared_ask
import cz.ok3nko.pokladna.resources.backup_shared_big
import cz.ok3nko.pokladna.resources.backup_shared_size
import cz.ok3nko.pokladna.resources.backup_title
import cz.ok3nko.pokladna.resources.backup_unknown
import cz.ok3nko.pokladna.resources.export_no
import cz.ok3nko.pokladna.resources.export_yes
import cz.ok3nko.pokladna.resources.restore_card_action
import cz.ok3nko.pokladna.resources.restore_card_has_sales
import cz.ok3nko.pokladna.resources.restore_card_hint
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** „19. 12. 2026 18:05“ (pražský čas). */
@Composable
private fun cas(epochS: Long): String = formatDatum(epochS) + " " + formatCas(epochS)

/**
 * Karta „Záloha“ nahoře na obrazovce Export dat (docs/41 kap. 6.1). Obnova (docs/43 kap. 2.2) jde jen na telefonu
 * bez tržeb: je-li [maTrzby], karta má jen text, že obnova by tržby nahradila (doslání zatím v aplikaci není);
 * jinak tlačítko [onObnovit].
 */
@Composable
fun KartaZalohy(
    zaloha: PrehledZalohyUi,
    bezi: Boolean,
    onUlozit: () -> Unit,
    onPoslat: () -> Unit,
    maTrzby: Boolean = false,
    onObnovit: () -> Unit = {},
) {
    val rozmery = PokladnaTheme.rozmery
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            Text(
                stringResource(Res.string.backup_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(Res.string.backup_intro), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(Res.string.backup_no_eet_send), style = MaterialTheme.typography.bodyMedium)
            StavPosledniZalohy(zaloha, MaterialTheme.typography.bodyLarge)
            SekundarniAkce(stringResource(Res.string.backup_action_save), onUlozit, enabled = !bezi)
            SekundarniAkce(stringResource(Res.string.backup_action_send), onPoslat, enabled = !bezi)
            if (maTrzby) {
                Text(stringResource(Res.string.restore_card_has_sales), style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(stringResource(Res.string.restore_card_hint), style = MaterialTheme.typography.bodyMedium)
                SekundarniAkce(stringResource(Res.string.restore_card_action), onObnovit, enabled = !bezi)
            }
        }
    }
}

/** Odložené DB a poslední záloha; nezjištěný přehled má vlastní text (tlačítka zůstávají funkční). */
@Composable
private fun StavPosledniZalohy(zaloha: PrehledZalohyUi, styl: TextStyle) {
    when (zaloha) {
        is PrehledZalohyUi.Zname -> {
            val prehled = zaloha.prehled
            if (prehled.odlozeneDb > 0) Text(stringResource(Res.string.backup_missing_deferred, prehled.odlozeneDb))
            if (prehled.odlozeneDb < 0) Text(stringResource(Res.string.backup_missing_deferred_unknown))
            Text(textPosledni(prehled), style = styl)
        }

        PrehledZalohyUi.Nezjisteno -> Text(stringResource(Res.string.backup_unknown), style = styl)

        PrehledZalohyUi.Skryto -> Unit
    }
}

@Composable
private fun textPosledni(prehled: PrehledZalohy): String {
    val p: PosledniZaloha = prehled.posledni ?: return stringResource(Res.string.backup_none)
    val kdy = cas(p.vytvoreno)
    return if (p.potvrzeni == PotvrzeniZalohy.SDILENO) {
        stringResource(Res.string.backup_last_shared, kdy, prehled.trzebOdPosledni)
    } else {
        stringResource(Res.string.backup_last_checked, kdy, prehled.trzebOdPosledni)
    }
}

/** Nad touto velikostí e-mail velkou přílohu často odmítne (docs/41 kap. 2.3). */
private const val VAROVANI_EMAIL_BAJTU = 15L * 1024 * 1024
private const val BAJTU_V_MB = 1_000_000L

/**
 * Karta po sdílení zálohy (docs/41 kap. 4.3): „Záloha předána ke sdílení…“, velikost (nad 15 MiB varování pro
 * e-mail) a otázka, jestli dorazila. „Ano“ zapíše poslední zálohu jako potvrzenou.
 */
@Composable
internal fun KartaSdileniZalohy(velikostBajtu: Long, akce: ExportAkce) {
    val rozmery = PokladnaTheme.rozmery
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            Text(stringResource(Res.string.backup_done_shared), style = MaterialTheme.typography.bodyLarge)
            if (velikostBajtu > 0) {
                val mb = (velikostBajtu + BAJTU_V_MB - 1) / BAJTU_V_MB
                Text(stringResource(Res.string.backup_shared_size, mb), style = MaterialTheme.typography.bodyMedium)
            }
            if (velikostBajtu > VAROVANI_EMAIL_BAJTU) {
                Text(stringResource(Res.string.backup_shared_big), style = MaterialTheme.typography.bodyMedium)
            }
            Text(stringResource(Res.string.backup_shared_ask), style = MaterialTheme.typography.bodyLarge)
            SekundarniAkce(stringResource(Res.string.export_no), akce.onSdileniNe)
            PlnaAkce(stringResource(Res.string.export_yes), akce.onSdileniAno)
        }
    }
}

/** Nabídka „Zálohovat teď?“ pod pruhem „Uzávěrka uložena“ (docs/41 kap. 6.1); nic neblokuje. */
@Composable
fun NabidkaZalohy(
    zaloha: PrehledZalohyUi,
    bezi: Boolean,
    onUlozit: () -> Unit,
    onPoslat: () -> Unit,
    onTedNe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            Text(
                stringResource(Res.string.backup_offer_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            when (zaloha) {
                is PrehledZalohyUi.Zname -> {
                    val prehled = zaloha.prehled
                    if (prehled.odlozeneDb > 0) {
                        Text(stringResource(Res.string.backup_missing_deferred, prehled.odlozeneDb))
                    }
                    if (prehled.odlozeneDb < 0) Text(stringResource(Res.string.backup_missing_deferred_unknown))
                    val posledni = prehled.posledni
                    Text(
                        text = if (posledni == null) {
                            stringResource(Res.string.backup_offer_none)
                        } else {
                            stringResource(
                                Res.string.backup_offer_last,
                                cas(posledni.vytvoreno),
                                prehled.trzebOdPosledni,
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                PrehledZalohyUi.Nezjisteno -> Text(stringResource(Res.string.backup_unknown))

                PrehledZalohyUi.Skryto -> Unit
            }
            // pod sebou: při velkém písmu se tři tlačítka vedle sebe nevejdou
            SekundarniAkce(stringResource(Res.string.backup_offer_save), onUlozit, enabled = !bezi)
            SekundarniAkce(stringResource(Res.string.backup_offer_send), onPoslat, enabled = !bezi)
            TextButton(onClick = onTedNe) { Text(stringResource(Res.string.backup_offer_skip)) }
        }
    }
}
