@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // dialog = hlavní obsah + pomocné composable + akce

package cz.ok3nko.pokladna.zarizeni

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.DialogPotvrzeniCasu
import cz.ok3nko.pokladna.cas.textHlasky
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.oaplikaci.NahlasitChybuTlacitko
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_confirm
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.dev_dialog_closed
import cz.ok3nko.pokladna.resources.dev_dialog_continue
import cz.ok3nko.pokladna.resources.dev_dialog_error
import cz.ok3nko.pokladna.resources.dev_dialog_id_register
import cz.ok3nko.pokladna.resources.dev_dialog_id_register_hint
import cz.ok3nko.pokladna.resources.dev_dialog_invalid_data
import cz.ok3nko.pokladna.resources.dev_dialog_needs_confirm
import cz.ok3nko.pokladna.resources.dev_dialog_new_db
import cz.ok3nko.pokladna.resources.dev_dialog_new_id_required
import cz.ok3nko.pokladna.resources.dev_dialog_not_allowed
import cz.ok3nko.pokladna.resources.dev_dialog_original_sells
import cz.ok3nko.pokladna.resources.dev_dialog_original_sells_no
import cz.ok3nko.pokladna.resources.dev_dialog_original_sells_yes
import cz.ok3nko.pokladna.resources.dev_dialog_original_unused_note
import cz.ok3nko.pokladna.resources.dev_dialog_other_install
import cz.ok3nko.pokladna.resources.dev_dialog_other_phone
import cz.ok3nko.pokladna.resources.dev_dialog_other_phone_hint
import cz.ok3nko.pokladna.resources.dev_dialog_question
import cz.ok3nko.pokladna.resources.dev_dialog_restart
import cz.ok3nko.pokladna.resources.dev_dialog_restored
import cz.ok3nko.pokladna.resources.dev_dialog_same_phone
import cz.ok3nko.pokladna.resources.dev_dialog_same_phone_confirm_text
import cz.ok3nko.pokladna.resources.dev_dialog_same_phone_confirm_title
import cz.ok3nko.pokladna.resources.dev_dialog_stale
import cz.ok3nko.pokladna.resources.dev_dialog_tag_missing
import cz.ok3nko.pokladna.resources.dev_dialog_tag_not_written
import cz.ok3nko.pokladna.resources.dev_dialog_time
import cz.ok3nko.pokladna.resources.dev_dialog_title
import cz.ok3nko.pokladna.resources.dev_dialog_z_exhausted
import cz.ok3nko.pokladna.resources.dev_dialog_z_taken
import cz.ok3nko.pokladna.resources.dev_qr_failed
import cz.ok3nko.pokladna.resources.dev_qr_failed_storage_full
import cz.ok3nko.pokladna.resources.dev_qr_no
import cz.ok3nko.pokladna.resources.dev_qr_no_confirm
import cz.ok3nko.pokladna.resources.dev_qr_no_confirm_text
import cz.ok3nko.pokladna.resources.dev_qr_no_confirm_title
import cz.ok3nko.pokladna.resources.dev_qr_not_recorded
import cz.ok3nko.pokladna.resources.dev_qr_text
import cz.ok3nko.pokladna.resources.dev_qr_title
import cz.ok3nko.pokladna.resources.dev_qr_unknown
import cz.ok3nko.pokladna.resources.dev_qr_yes
import cz.ok3nko.pokladna.resources.dev_read_failed
import cz.ok3nko.pokladna.resources.dev_unsent_note
import cz.ok3nko.pokladna.resources.dev_unsent_note_restored
import cz.ok3nko.pokladna.resources.dev_z_use_numbers
import cz.ok3nko.pokladna.resources.dev_z_use_numbers_first
import cz.ok3nko.pokladna.resources.komb_dev_clone
import cz.ok3nko.pokladna.resources.komb_dev_no_confirm_text
import cz.ok3nko.pokladna.resources.onb_dev_exclusion_note
import cz.ok3nko.pokladna.resources.onb_dev_z_none
import cz.ok3nko.pokladna.resources.onb_dev_z_title
import cz.ok3nko.pokladna.resources.start_loading
import cz.ok3nko.pokladna.resources.time_correct
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Akce dialogu rozhodnutí o zařízení. */
class AkceZarizeni(
    val onQrAno: () -> Unit = {},
    val onQrNevim: () -> Unit = {},
    val onQrNe: () -> Unit = {},
    val onQrNeZrusit: () -> Unit = {},
    val onQrNePotvrd: () -> Unit = {},
    val onZkusZnovuCteni: () -> Unit = {},
    val cas: AkceCasu = AkceCasu.Zadne,
    val onHodinySpravne: () -> Unit = {},
    val onJinyTelefon: (Boolean) -> Unit = {},
    val onPuvodniProdava: (Boolean) -> Unit = {},
    val onIdPokl: (String) -> Unit = {},
    val onVyberZ: (Int) -> Unit = {},
    val onPotvrdNeuplnou: (Boolean) -> Unit = {},
    val onDrivePouzitaZ: (String) -> Unit = {},
    val onPosledniCislo: (String) -> Unit = {},
    val onPouzijUdaje: () -> Unit = {},
    val onNactiZnovu: () -> Unit = {},
    val onZvolZ: () -> Unit = {},
    val onZeptejSeNaPuvodni: () -> Unit = {},
    val onZavriPotvrzeniPuvodni: () -> Unit = {},
    val onPotvrdPuvodni: () -> Unit = {},
)

/**
 * Modální dialog rozhodnutí o zařízení (klon, nová DB, restart řady) nad obrazovkou; ukáže se, jen když `core` drží
 * `rozhodnutiZarizeni`. Prodej je do rozhodnutí zakázaný (karta `ZARIZENI_CEKA`).
 */
@Composable
fun RozhodnutiZarizeniHost(viewModel: RozhodnutiZarizeniViewModel = koinViewModel()) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    val akce = remember(viewModel) {
        AkceZarizeni(
            onQrAno = viewModel::qrAno,
            onQrNevim = viewModel::qrNevim,
            onQrNe = viewModel::qrNe,
            onQrNeZrusit = viewModel::zavriPotvrzeniNe,
            onQrNePotvrd = viewModel::potvrdQrNe,
            onZkusZnovuCteni = viewModel::zkusZnovuCteni,
            onHodinySpravne = viewModel::hodinySpravne,
            cas = AkceCasu(
                onNastavitCas = {},
                onHodinySpravne = viewModel::hodinySpravne,
                onVstup = viewModel::casVstup,
                onPotvrdit = viewModel::casPotvrd,
                onZavrit = viewModel::casZavri,
            ),
            onJinyTelefon = viewModel::vyberJinyTelefon,
            onPuvodniProdava = viewModel::odpovedPuvodniProdava,
            onIdPokl = viewModel::zmenIdPokl,
            onVyberZ = viewModel::vyberZ,
            onPotvrdNeuplnou = viewModel::potvrdNeuplnou,
            onDrivePouzitaZ = viewModel::zmenDrivePouzitaZ,
            onPosledniCislo = viewModel::zmenPosledniCislo,
            onPouzijUdaje = viewModel::pouzijUdaje,
            onNactiZnovu = viewModel::nactiZnovu,
            onZvolZ = viewModel::zvolZ,
            onZeptejSeNaPuvodni = viewModel::zeptejSeNaPuvodni,
            onZavriPotvrzeniPuvodni = viewModel::zavriPotvrzeniPuvodni,
            onPotvrdPuvodni = viewModel::potvrdPuvodniTelefon,
        )
    }
    stav?.let { RozhodnutiZarizeniDialog(it, akce) }
}

/** Bezstavový obsah dialogu (preview, testy). */
@Composable
fun RozhodnutiZarizeniDialog(stav: DialogZarizeniUi, akce: AkceZarizeni) {
    val nemodalni = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    when (stav.faze) {
        FazeDialogu.NACITAM -> AlertDialog(
            onDismissRequest = {},
            properties = nemodalni,
            title = { Text(stringResource(Res.string.dev_dialog_title)) },
            text = { Text(stringResource(Res.string.start_loading)) },
            confirmButton = {},
        )

        FazeDialogu.CTENI_SELHALO -> AlertDialog(
            onDismissRequest = {},
            properties = nemodalni,
            title = { Text(stringResource(Res.string.dev_dialog_title)) },
            text = { Text(stringResource(Res.string.dev_read_failed)) },
            confirmButton = {
                TextButton(onClick = akce.onZkusZnovuCteni) { Text(stringResource(Res.string.common_try_again)) }
            },
        )

        FazeDialogu.QR_OTAZKA -> QrOtazka(stav, akce, nemodalni)

        FazeDialogu.VOLBA -> VolbaDialog(stav, akce, nemodalni)
    }
}

/** K1: „Přišla platba za QR č. X (Y Kč)?“ – Ano i Nevím zapíšou stisk, Ne jen u čisté QR bez karty. */
@Composable
private fun QrOtazka(stav: DialogZarizeniUi, akce: AkceZarizeni, vlastnosti: DialogProperties) {
    val q = stav.qr ?: return
    AlertDialog(
        onDismissRequest = {},
        properties = vlastnosti,
        // otázka i potvrzení na QR část (u čisté QR shodná s celkem, docs/50 kap. 4.4)
        title = { Text(stringResource(Res.string.dev_qr_title, q.poradCis, formatKc(q.castkaQr))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
                Text(stringResource(Res.string.dev_qr_text, formatCas(q.pridelen)))
                stav.hlaska?.let { Hlaska(it) }
                stav.cas.poznamka?.let { StavovyPruh(UrovenStavu.VAROVANI, stringResource(textHlasky(it))) }
                // `NeverohodnyCas` s tokenem: potvrdit čas (dialog z U2b s opsáním data) a stisk se zopakuje
                if (stav.cas.lzePotvrdit) {
                    SekundarniAkce(stringResource(Res.string.time_correct), akce.onHodinySpravne)
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                PlnaAkce(stringResource(Res.string.dev_qr_yes), akce.onQrAno, enabled = !stav.prace)
                SekundarniAkce(stringResource(Res.string.dev_qr_unknown), akce.onQrNevim, enabled = !stav.prace)
                SekundarniAkce(stringResource(Res.string.dev_qr_no), akce.onQrNe, enabled = !stav.prace)
            }
        },
    )
    stav.cas.dialog?.let { DialogPotvrzeniCasu(it, akce.cas) }
    if (stav.potvrzeniNe) {
        AlertDialog(
            onDismissRequest = akce.onQrNeZrusit,
            title = { Text(stringResource(Res.string.dev_qr_no_confirm_title)) },
            text = {
                Text(
                    if (q.castHotove.hodnota > 0) {
                        stringResource(
                            Res.string.komb_dev_no_confirm_text,
                            q.poradCis,
                            formatKc(q.castkaQr),
                            formatKc(q.castHotove),
                        )
                    } else {
                        stringResource(Res.string.dev_qr_no_confirm_text, q.poradCis, formatKc(q.celkem))
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = akce.onQrNePotvrd) { Text(stringResource(Res.string.dev_qr_no_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = akce.onQrNeZrusit) { Text(stringResource(Res.string.common_back)) }
            },
        )
    }
}

@Composable
@Suppress("LongMethod") // obsah dialogu: důvod, odpovědi o klonu, Z, hlášky
private fun VolbaDialog(stav: DialogZarizeniUi, akce: AkceZarizeni, vlastnosti: DialogProperties) {
    val r = stav
    AlertDialog(
        onDismissRequest = {},
        properties = vlastnosti,
        title = { Text(stringResource(Res.string.dev_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
            ) {
                Text(stringResource(textDuvodu(r.duvod)), style = MaterialTheme.typography.bodyMedium)
                if (r.duvod != DuvodRozhodnuti.RESTART_RADY) {
                    // docs/22 kap. 15: neodeslané tržby původního telefonu / předchozí instalace
                    // po obnově ze zálohy platí jiná pravidla než u klonu (docs/43): neodeslané odešle tento telefon
                    val obnova = r.duvod == DuvodRozhodnuti.OBNOVA
                    val poznamka = if (obnova) Res.string.dev_unsent_note_restored else Res.string.dev_unsent_note
                    Text(stringResource(poznamka), style = MaterialTheme.typography.bodyMedium)
                }
                if (stav.puvodniTelefonPovolen) {
                    // výchozí vždy „Jiný telefon“; „Tentýž telefon“ jen při `puvodniTelefonPovolen`
                    Text(stringResource(Res.string.dev_dialog_question), style = MaterialTheme.typography.titleMedium)
                    RadekVolby(stringResource(Res.string.dev_dialog_other_phone), stav.jinyTelefon) {
                        akce.onJinyTelefon(true)
                    }
                    RadekVolby(stringResource(Res.string.dev_dialog_same_phone), !stav.jinyTelefon) {
                        akce.onJinyTelefon(false)
                    }
                }
                if (stav.jinyTelefon) {
                    JinyTelefon(stav, akce)
                }
                stav.hlaska?.let { Hlaska(it) }
            }
        },
        confirmButton = {
            if (stav.jinyTelefon) {
                TextButton(onClick = akce.onZvolZ, enabled = stav.lzeZvolit) {
                    Text(stringResource(Res.string.dev_dialog_continue))
                }
            } else {
                TextButton(onClick = akce.onZeptejSeNaPuvodni, enabled = !stav.prace) {
                    Text(stringResource(Res.string.dev_dialog_continue))
                }
            }
        },
    )
    if (stav.potvrzeniPuvodni) PotvrzeniPuvodniDialog(akce)
}

/** Klon „originál prodává dál“: otevřená kombinovaná QR tu propadne bez karty (docs/50 kap. 4.4). */
@Composable
private fun VarovaniPropadneQr(stav: DialogZarizeniUi) {
    val q = stav.qr ?: return
    if (stav.puvodniProdava != true || q.castHotove.hodnota <= 0) return
    StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.komb_dev_clone, formatKc(q.castHotove)))
}

/** iPhone (docs/54 kap. 7.3, R-Z1): dřívější čísla, která starší trezor nezná; použijí se až tlačítkem. */
@Composable
private fun DrivejsiCisla(volba: VolbaZ, stav: DialogZarizeniUi, akce: AkceZarizeni) {
    VysvetleniZalohyTelefonu(volba)
    PoleDrivejsichCisel(
        stav.drivePouzitaZ,
        stav.posledniCislo,
        stav.posledniNeplatne,
        enabled = !stav.prace,
        onDrivePouzitaZ = akce.onDrivePouzitaZ,
        onPosledniCislo = akce.onPosledniCislo,
    )
    if (stav.udajeNepouzite) {
        StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.onb_dev_exclusion_note))
        SekundarniAkce(stringResource(Res.string.dev_z_use_numbers), akce.onPouzijUdaje, enabled = !stav.prace)
    }
}

@Composable
@Suppress("LongMethod") // odpovědi o klonu + volba Z + potvrzení neúplné volby na jednom místě
private fun JinyTelefon(stav: DialogZarizeniUi, akce: AkceZarizeni) {
    val volba = stav.volba
    if (stav.puvodniTelefonPovolen) {
        Text(stringResource(Res.string.dev_dialog_other_phone_hint), style = MaterialTheme.typography.bodySmall)
    }
    if (stav.klon) OdpovedOPuvodnim(stav, akce)
    Text(stringResource(Res.string.onb_dev_z_title), style = MaterialTheme.typography.titleMedium)
    if (volba?.trezorMuzeBytStary == true) DrivejsiCisla(volba, stav, akce)
    when {
        // načtení se zadanými čísly (jen iPhone) selhalo: vstupy s volbou zmizely, zůstává jen opakování
        volba == null && stav.nacteniSCislySelhalo ->
            SekundarniAkce(stringResource(Res.string.common_try_again), akce.onNactiZnovu)

        volba == null -> Text(stringResource(Res.string.start_loading))

        volba.volnaZ.isEmpty() -> {
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.dev_dialog_z_exhausted))
            NahlasitChybuTlacitko()
        }

        else -> {
            if (stav.vybraneZ != null) {
                Text(textVybranehoZ(volba, stav.vybraneZ))
            } else if (stav.vyzadujePotvrzeni) {
                StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.onb_dev_z_none))
            }
            volba.volnaZ.chunked(CHIPU_V_RADE).forEach { rada ->
                Row(horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                    rada.forEach { cislo ->
                        FilterChip(
                            selected = stav.vybraneZ == cislo,
                            enabled = !stav.prace,
                            onClick = { akce.onVyberZ(cislo) },
                            label = { Text(cislo.toString(), style = MaterialTheme.typography.titleMedium) },
                            modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
                        )
                    }
                }
            }
            if (stav.vyzadujePotvrzeni) PotvrzeniNeuplneVolby(volba, stav, akce)
        }
    }
}

/** U klonu povinná odpověď bez výchozí hodnoty: „prodává se na původním telefonu dál?“ */
@Composable
private fun OdpovedOPuvodnim(stav: DialogZarizeniUi, akce: AkceZarizeni) {
    Text(stringResource(Res.string.dev_dialog_original_sells), style = MaterialTheme.typography.titleMedium)
    RadekVolby(stringResource(Res.string.dev_dialog_original_sells_yes), stav.puvodniProdava == true) {
        akce.onPuvodniProdava(true)
    }
    RadekVolby(stringResource(Res.string.dev_dialog_original_sells_no), stav.puvodniProdava == false) {
        akce.onPuvodniProdava(false)
    }
    VarovaniPropadneQr(stav)
    if (stav.puvodniProdava == false) {
        // docs/25 kap. 6.4: „ne“ → `id_pokl` beze změny + upozornění
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.dev_dialog_original_unused_note))
    }
    if (stav.puvodniProdava == true) {
        OutlinedTextField(
            value = stav.idPokl,
            onValueChange = akce.onIdPokl,
            label = { Text(stringResource(Res.string.dev_dialog_id_register)) },
            supportingText = { Text(stringResource(Res.string.dev_dialog_id_register_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PotvrzeniNeuplneVolby(volba: VolbaZ, stav: DialogZarizeniUi, akce: AkceZarizeni) {
    DuvodyNeuplnosti(volba, jinyDuvod = stav.potvrzeniVyzadovano)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable(enabled = !stav.prace) { akce.onPotvrdNeuplnou(!stav.potvrzeniNeuplne) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = stav.potvrzeniNeuplne,
            onCheckedChange = akce.onPotvrdNeuplnou,
            enabled = !stav.prace,
        )
        Text(textPotvrzeni(volba))
    }
    // iPhone: jinak by nebylo vidět, proč nejde pokračovat (tlačítko „Použít zadaná čísla“ je výš)
    if (stav.udajeNepouzite) {
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.dev_z_use_numbers_first))
    }
}

@Composable
private fun PotvrzeniPuvodniDialog(akce: AkceZarizeni) {
    AlertDialog(
        onDismissRequest = akce.onZavriPotvrzeniPuvodni,
        title = { Text(stringResource(Res.string.dev_dialog_same_phone_confirm_title)) },
        text = { Text(stringResource(Res.string.dev_dialog_same_phone_confirm_text)) },
        confirmButton = {
            TextButton(onClick = akce.onPotvrdPuvodni) { Text(stringResource(Res.string.common_confirm)) }
        },
        dismissButton = {
            // výchozí cesta je „zpět“: bez potvrzení se nic nezapíše
            TextButton(onClick = akce.onZavriPotvrzeniPuvodni) { Text(stringResource(Res.string.common_back)) }
        },
    )
}

@Composable
private fun RadekVolby(text: String, vybrano: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = vybrano, onClick = onClick)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Hlaska(h: HlaskaZarizeni) {
    StavovyPruh(UrovenStavu.CHYBA, stringResource(textHlasky(h)))
}

private const val CHIPU_V_RADE = 5

private fun textDuvodu(d: DuvodRozhodnuti): StringResource = when (d) {
    DuvodRozhodnuti.NOVA_DB -> Res.string.dev_dialog_new_db
    DuvodRozhodnuti.JINA_INSTALACE -> Res.string.dev_dialog_other_install
    DuvodRozhodnuti.ZNACKA_CHYBI -> Res.string.dev_dialog_tag_missing
    DuvodRozhodnuti.RESTART_RADY -> Res.string.dev_dialog_restart
    DuvodRozhodnuti.OBNOVA -> Res.string.dev_dialog_restored
}

@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování enumu na texty
private fun textHlasky(h: HlaskaZarizeni): StringResource = when (h) {
    HlaskaZarizeni.NEAKTUALNI -> Res.string.dev_dialog_stale
    HlaskaZarizeni.Z_NENI_VOLNE -> Res.string.dev_dialog_z_taken
    HlaskaZarizeni.Z_VYCERPANO -> Res.string.dev_dialog_z_exhausted
    HlaskaZarizeni.ID_POKL_MUSI_BYT_NOVE -> Res.string.dev_dialog_new_id_required
    HlaskaZarizeni.VYZADUJE_POTVRZENI -> Res.string.dev_dialog_needs_confirm
    HlaskaZarizeni.NEVEROHODNY_CAS -> Res.string.dev_dialog_time
    HlaskaZarizeni.NEPLATNE_UDAJE -> Res.string.dev_dialog_invalid_data
    HlaskaZarizeni.ZNACKA_NEZAPSANA -> Res.string.dev_dialog_tag_not_written
    HlaskaZarizeni.NEPOVOLENO -> Res.string.dev_dialog_not_allowed
    HlaskaZarizeni.ZAVRENO -> Res.string.dev_dialog_closed
    HlaskaZarizeni.CHYBA -> Res.string.dev_dialog_error
    HlaskaZarizeni.QR_NEZAPSANO -> Res.string.dev_qr_not_recorded
    HlaskaZarizeni.QR_CHYBA -> Res.string.dev_qr_failed
    HlaskaZarizeni.QR_PLNE_ULOZISTE -> Res.string.dev_qr_failed_storage_full
}
