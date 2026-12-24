@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // obrazovka = akce + composable + její bloky

package cz.ok3nko.pokladna.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.jeIos
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.backup_dialog_downloads
import cz.ok3nko.pokladna.resources.backup_dialog_downloads_ios
import cz.ok3nko.pokladna.resources.backup_dialog_key
import cz.ok3nko.pokladna.resources.backup_dialog_personal
import cz.ok3nko.pokladna.resources.backup_dialog_title
import cz.ok3nko.pokladna.resources.backup_done_saved
import cz.ok3nko.pokladna.resources.backup_done_unrestorable
import cz.ok3nko.pokladna.resources.backup_missing_deferred
import cz.ok3nko.pokladna.resources.backup_missing_deferred_unknown
import cz.ok3nko.pokladna.resources.backup_no_eet_send
import cz.ok3nko.pokladna.resources.backup_progress_preparing
import cz.ok3nko.pokladna.resources.backup_progress_verifying
import cz.ok3nko.pokladna.resources.backup_progress_writing
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_continue
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.delete_block_oldest
import cz.ok3nko.pokladna.resources.delete_block_oldest_stuck
import cz.ok3nko.pokladna.resources.delete_block_oldest_stuck_refund
import cz.ok3nko.pokladna.resources.delete_entry_blocked
import cz.ok3nko.pokladna.resources.delete_entry_needs_copy
import cz.ok3nko.pokladna.resources.delete_entry_unconfirmed
import cz.ok3nko.pokladna.resources.delete_year_action
import cz.ok3nko.pokladna.resources.delete_year_history
import cz.ok3nko.pokladna.resources.export_action_choose
import cz.ok3nko.pokladna.resources.export_action_closures
import cz.ok3nko.pokladna.resources.export_action_closures_share
import cz.ok3nko.pokladna.resources.export_action_incomplete
import cz.ok3nko.pokladna.resources.export_action_incomplete_share
import cz.ok3nko.pokladna.resources.export_action_new
import cz.ok3nko.pokladna.resources.export_action_save_copy
import cz.ok3nko.pokladna.resources.export_action_save_full
import cz.ok3nko.pokladna.resources.export_action_save_verify
import cz.ok3nko.pokladna.resources.export_action_share
import cz.ok3nko.pokladna.resources.export_block_qr
import cz.ok3nko.pokladna.resources.export_block_reservation
import cz.ok3nko.pokladna.resources.export_close
import cz.ok3nko.pokladna.resources.export_closures_empty
import cz.ok3nko.pokladna.resources.export_deferred_db
import cz.ok3nko.pokladna.resources.export_deferred_unknown
import cz.ok3nko.pokladna.resources.export_dialog_deferred_db
import cz.ok3nko.pokladna.resources.export_dialog_downloads
import cz.ok3nko.pokladna.resources.export_dialog_downloads_ios
import cz.ok3nko.pokladna.resources.export_dialog_incomplete
import cz.ok3nko.pokladna.resources.export_dialog_incomplete_reminder
import cz.ok3nko.pokladna.resources.export_dialog_title
import cz.ok3nko.pokladna.resources.export_dialog_title_closures
import cz.ok3nko.pokladna.resources.export_dialog_title_incomplete
import cz.ok3nko.pokladna.resources.export_done_saved
import cz.ok3nko.pokladna.resources.export_done_shared
import cz.ok3nko.pokladna.resources.export_done_verified
import cz.ok3nko.pokladna.resources.export_done_verified_ios
import cz.ok3nko.pokladna.resources.export_empty
import cz.ok3nko.pokladna.resources.export_go_eet
import cz.ok3nko.pokladna.resources.export_go_sale
import cz.ok3nko.pokladna.resources.export_jen_overeni
import cz.ok3nko.pokladna.resources.export_load_error
import cz.ok3nko.pokladna.resources.export_loading
import cz.ok3nko.pokladna.resources.export_no
import cz.ok3nko.pokladna.resources.export_not_saved
import cz.ok3nko.pokladna.resources.export_progress_preparing
import cz.ok3nko.pokladna.resources.export_progress_verifying
import cz.ok3nko.pokladna.resources.export_progress_writing
import cz.ok3nko.pokladna.resources.export_shared_ask
import cz.ok3nko.pokladna.resources.export_shared_ask_year
import cz.ok3nko.pokladna.resources.export_state_confirmed
import cz.ok3nko.pokladna.resources.export_state_none
import cz.ok3nko.pokladna.resources.export_state_outdated
import cz.ok3nko.pokladna.resources.export_state_verified
import cz.ok3nko.pokladna.resources.export_state_written
import cz.ok3nko.pokladna.resources.export_waiting_db
import cz.ok3nko.pokladna.resources.export_year_header
import cz.ok3nko.pokladna.resources.export_year_note
import cz.ok3nko.pokladna.resources.export_yes
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatPocet
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import cz.ok3nko.pokladna.zkouska.jenNeuplnyExport
import cz.ok3nko.pokladna.zkouska.vetaNeodeslanoRoku
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

class ExportAkce(
    val onZpet: () -> Unit,
    val onUlozit: (rok: Int) -> Unit,
    val onSdilet: (rok: Int) -> Unit,
    val onNovy: (rok: Int) -> Unit,
    val onNeuplny: (rok: Int) -> Unit,
    val onPokracovat: () -> Unit,
    val onZrusitDialog: () -> Unit,
    val onZavritVysledek: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onZkusitZnovuTok: () -> Unit,
    val onSdileniAno: () -> Unit,
    val onSdileniNe: () -> Unit,
    val onZavritNeulozeno: () -> Unit,
    val onStavEet: () -> Unit,
    val onProdej: () -> Unit,
    val onVybratZnovu: () -> Unit = {},
    val onSdiletNeuplny: (rok: Int) -> Unit = {},
    val onUlozitZalohu: () -> Unit = {},
    val onPoslatZalohu: () -> Unit = {},
    val onObnovit: () -> Unit = {},
    val onUlozitUzaverky: () -> Unit = {},
    val onPoslatUzaverky: () -> Unit = {},
    /** Smazání roku z aplikace (docs/48); vstup jen u nejstaršího ukončeného roku. */
    val onSmazat: (rok: Int) -> Unit = {},
) {
    companion object {
        val Zadne = ExportAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** Obrazovka Export dat (docs/40 kap. 4.1, 7.3): karty roků, průběh toku, výsledek a dialog s upozorněním. */
@Composable
fun ExportObsah(
    uiState: ExportUiState,
    tok: StavToku,
    neulozeno: Boolean,
    akce: ExportAkce,
    modifier: Modifier = Modifier,
    zvyraznenyRok: Int? = null,
    druhToku: DruhTextuExportu? = null,
) {
    val rozmery = PokladnaTheme.rozmery
    val bezi = tok is StavToku.Pripravuje || tok is StavToku.Zapisuje || tok is StavToku.Overuje
    val seznam = rememberLazyListState()
    // pevná je jen hlavička; vše ostatní je v jednom seznamu, aby se při velkém písmu nic neoříznulo.
    val predPrubehem = polozekPredPrubehem(uiState)
    // po spuštění akce a po výsledku odrolovat na průběh, ať je vidět
    LaunchedEffect(tok::class) {
        if (tok !is StavToku.Klid && tok !is StavToku.PotvrditUdaje) seznam.animateScrollToItem(predPrubehem)
    }
    LaunchedEffect(zvyraznenyRok, uiState.karty.size) {
        val i = uiState.karty.indexOfFirst { it.rok == zvyraznenyRok }
        if (i >= 0) seznam.scrollToItem(predPrubehem + 1 + i)
    }
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(MistoZkousky.EXPORT_NADPIS.text(), akce.onZpet)
        LazyColumn(
            state = seznam,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            // záměrně bez `key`: karta zálohy se načte až po rocích a seznam s klíči by si podržel jejich pozici,
            // takže by zůstala schovaná nad horním okrajem
            if (uiState.playground) {
                item { StavovyPruh(UrovenStavu.INFO, MistoZkousky.EXPORT_PRUH.text()) }
            }
            if (uiState.odlozeneDb != 0) item { OdlozeneDb(uiState.odlozeneDb) }
            if (uzaverkyVidet(uiState)) item { Uzaverky(uiState.bezUzaverek, bezi, akce) }
            if (uiState.zaloha != PrehledZalohyUi.Skryto) {
                item {
                    // jakákoli tržba v telefonu = obnova by ji nahradila; autoritou je `core` (obnov vrátí důvod)
                    val maTrzby = uiState.karty.isNotEmpty()
                    KartaZalohy(uiState.zaloha, bezi, akce.onUlozitZalohu, akce.onPoslatZalohu, maTrzby, akce.onObnovit)
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
                    Prubeh(tok, neulozeno, akce, druhToku)
                }
            }
            kartyRoku(uiState, bezi, akce)
            smazaneRoky(uiState)
        }
    }
    if (tok is StavToku.PotvrditUdaje) {
        // připomenutí ročního exportu existuje jen v ostré pokladně (ne v playgroundu ani ve zkoušce)
        DialogUpozorneni(
            tok,
            akce.onPokracovat,
            akce.onZrusitDialog,
            pripominkaPlati = !uiState.playground && !LocalZkusebni.current,
        )
    }
}

/** Chyba čtení roků uzávěrkám nebrání; bez databáze a v ověřovacím režimu se nic neexportuje. */
internal fun uzaverkyVidet(uiState: ExportUiState) = !uiState.nacita &&
    uiState.chyba != ChybaNacteniExportu.CEKA_NA_DB && uiState.chyba != ChybaNacteniExportu.JEN_OVERENI

/** Položky před průběhem: pruh prostředí, odložené DB, uzávěrky, karta zálohy (pořadí jako v `LazyColumn`). */
private fun polozekPredPrubehem(uiState: ExportUiState): Int = listOf(
    uiState.playground,
    uiState.odlozeneDb != 0,
    uzaverkyVidet(uiState),
    uiState.zaloha != PrehledZalohyUi.Skryto,
).count { it }

@Composable
private fun OdlozeneDb(n: Int) {
    if (n > 0) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.export_deferred_db, n))
    if (n < 0) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.export_deferred_unknown))
}

/** Export všech uzávěrek (docs/40 kap. 4.4); bez uzávěrek jsou tlačítka vypnutá a je řečeno proč. */
@Composable
private fun Uzaverky(bezUzaverek: Boolean, bezi: Boolean, akce: ExportAkce) {
    val povolit = !bezi && !bezUzaverek
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        SekundarniAkce(stringResource(Res.string.export_action_closures), akce.onUlozitUzaverky, enabled = povolit)
        SekundarniAkce(
            stringResource(Res.string.export_action_closures_share),
            akce.onPoslatUzaverky,
            enabled = povolit,
        )
        if (bezUzaverek) {
            Text(stringResource(Res.string.export_closures_empty), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Roky (nebo hláška o jejich načítání) jako položky seznamu; vždy právě jedna skupina položek. */
private fun LazyListScope.kartyRoku(uiState: ExportUiState, bezi: Boolean, akce: ExportAkce) {
    val chyba = uiState.chyba
    when {
        uiState.nacita -> item(key = "stav") {
            Text(stringResource(Res.string.export_loading), style = MaterialTheme.typography.bodyLarge)
        }

        chyba == ChybaNacteniExportu.CEKA_NA_DB -> item(key = "stav") {
            Text(stringResource(Res.string.export_waiting_db), style = MaterialTheme.typography.bodyLarge)
        }

        chyba == ChybaNacteniExportu.JEN_OVERENI -> item(key = "stav") {
            Text(stringResource(Res.string.export_jen_overeni), style = MaterialTheme.typography.bodyLarge)
        }

        chyba != null -> item(key = "stav") {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
                Text(stringResource(Res.string.export_load_error), style = MaterialTheme.typography.bodyLarge)
                SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
            }
        }

        uiState.karty.isEmpty() -> item(key = "stav") {
            Text(stringResource(Res.string.export_empty), style = MaterialTheme.typography.bodyLarge)
        }

        else -> items(uiState.karty, key = { it.rok }) {
            KartaRokuObsah(it, bezi, akce, uiState.karty.minOf { k -> k.rok }, uiState.uvaznuti)
        }
    }
}

@Composable
private fun KartaRokuObsah(
    karta: KartaRoku,
    bezi: Boolean,
    akce: ExportAkce,
    nejstarsiRok: Int,
    uvaznuti: UvaznutiRoku?,
) {
    val rozmery = PokladnaTheme.rozmery
    val e = karta.evidence
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            Text(
                text = stringResource(Res.string.export_year_header, e.rok, e.pocetCisel, e.pocetTrzeb),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(Res.string.export_year_note), style = MaterialTheme.typography.bodySmall)
            val text = textStavu(karta)
            if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodyLarge)
            if (vetaNeodeslanoRoku(karta.stav, LocalZkusebni.current)) {
                Text(MistoZkousky.EXPORT_NEPOTVRZENE.text(e.nepotvrzene), style = MaterialTheme.typography.bodyLarge)
            }
            Prekazky(karta, akce)
            AkceKarty(karta, bezi, akce)
            VstupMazani(karta, vstupMazani(karta, nejstarsiRok, uvaznuti, LocalZkusebni.current), bezi, akce)
        }
    }
}

/** Blokovaný rok nemá vlastní větu; ve zkoušce místo ní „jde uložit jen neúplný export“. */
@Composable
private fun textBlokovanehoRoku(rok: Int, stav: StavRoku): String =
    if (jenNeuplnyExport(stav, LocalZkusebni.current)) MistoZkousky.EXPORT_STAV_ROKU.text(rok + 1) else ""

@Composable
private fun textStavu(karta: KartaRoku): String = when (val s = karta.stav) {
    StavRoku.Probiha -> MistoZkousky.EXPORT_STAV_ROKU.text(karta.rok + 1)
    is StavRoku.Blokovano -> textBlokovanehoRoku(karta.rok, s)
    StavRoku.BezExportu -> stringResource(Res.string.export_state_none)
    is StavRoku.Zapsano -> stringResource(Res.string.export_state_written)
    is StavRoku.Potvrzeno -> stringResource(Res.string.export_state_confirmed, formatDatum(s.cas))
    is StavRoku.Overeno -> stringResource(Res.string.export_state_verified, formatDatum(s.cas), s.otisk8)
    StavRoku.Zastaraly -> stringResource(Res.string.export_state_outdated)
}

/** Texty překážek (`PrekazkaUplnosti`) s odkazem na řešení. */
@Composable
private fun Prekazky(karta: KartaRoku, akce: ExportAkce) {
    val prekazky = (karta.stav as? StavRoku.Blokovano)?.prekazky ?: return
    val nepotvrzene = karta.evidence.nepotvrzene
    prekazky.forEach { p ->
        when (p) {
            PrekazkaUplnosti.NEPOTVRZENE_TRZBY -> {
                Text(
                    MistoZkousky.EXPORT_NEPOTVRZENE.text(nepotvrzene),
                    style = MaterialTheme.typography.bodyMedium,
                )
                // zkouška: Stav EET nic neřeší, odkaz se neukazuje
                if (!LocalZkusebni.current) {
                    TextButton(
                        onClick = akce.onStavEet,
                        modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin),
                    ) {
                        Text(stringResource(Res.string.export_go_eet))
                    }
                }
            }

            PrekazkaUplnosti.OTEVRENA_REZERVACE -> OdkazNaProdej(Res.string.export_block_reservation, akce)

            PrekazkaUplnosti.NEVYRIZENA_QR -> OdkazNaProdej(Res.string.export_block_qr, akce)

            PrekazkaUplnosti.ROK_NEUKONCEN -> Unit
        }
    }
}

/** Upozornění „soubor zůstává v telefonu“: na iPhonu „Na mém iPhonu“, na Androidu složka Stažené. */
private fun textZalohaVTelefonu(): StringResource =
    if (jeIos()) Res.string.backup_dialog_downloads_ios else Res.string.backup_dialog_downloads

private fun textExportOvereny(): StringResource =
    if (jeIos()) Res.string.export_done_verified_ios else Res.string.export_done_verified

private fun textExportVTelefonu(): StringResource =
    if (jeIos()) Res.string.export_dialog_downloads_ios else Res.string.export_dialog_downloads

@Composable
private fun OdkazNaProdej(text: StringResource, akce: ExportAkce) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    TextButton(onClick = akce.onProdej, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin)) {
        Text(stringResource(Res.string.export_go_sale))
    }
}

@Composable
private fun AkceKarty(karta: KartaRoku, bezi: Boolean, akce: ExportAkce) {
    val rok = karta.rok
    val povolit = !bezi
    when (karta.stav) {
        StavRoku.Probiha, is StavRoku.Blokovano -> {
            SekundarniAkce(
                stringResource(Res.string.export_action_incomplete),
                { akce.onNeuplny(rok) },
                enabled = povolit,
            )
            SekundarniAkce(
                stringResource(Res.string.export_action_incomplete_share),
                { akce.onSdiletNeuplny(rok) },
                enabled = povolit,
            )
        }

        StavRoku.BezExportu -> UlozitASdilet(Res.string.export_action_save_full, rok, povolit, akce, hlavni = true)

        is StavRoku.Zapsano, is StavRoku.Potvrzeno ->
            UlozitASdilet(Res.string.export_action_save_verify, rok, povolit, akce, hlavni = true)

        is StavRoku.Overeno -> UlozitASdilet(Res.string.export_action_save_copy, rok, povolit, akce, hlavni = false)

        StavRoku.Zastaraly ->
            PlnaAkce(stringResource(Res.string.export_action_new), { akce.onNovy(rok) }, enabled = povolit)
    }
}

@Composable
private fun UlozitASdilet(text: StringResource, rok: Int, povolit: Boolean, akce: ExportAkce, hlavni: Boolean) {
    val ulozit = { akce.onUlozit(rok) }
    if (hlavni) {
        PlnaAkce(stringResource(text), ulozit, enabled = povolit)
    } else {
        SekundarniAkce(stringResource(text), ulozit, enabled = povolit)
    }
    SekundarniAkce(stringResource(Res.string.export_action_share), { akce.onSdilet(rok) }, enabled = povolit)
}

/** Smazání roku na kartě: tlačítko jen u nejstaršího ověřeného, jinak věta, co tomu brání (docs/48 kap. 11.1). */
@Composable
private fun VstupMazani(karta: KartaRoku, vstup: VstupMazaniRoku, bezi: Boolean, akce: ExportAkce) {
    val veta = when (vstup) {
        VstupMazaniRoku.Zadny -> null

        VstupMazaniRoku.Tlacitko -> {
            SekundarniAkce(
                stringResource(Res.string.delete_year_action, karta.rok),
                { akce.onSmazat(karta.rok) },
                enabled = !bezi,
            )
            null
        }

        VstupMazaniRoku.PoOverenemExportu -> stringResource(Res.string.delete_entry_needs_copy, karta.rok)

        VstupMazaniRoku.Nepotvrzene -> stringResource(Res.string.delete_entry_unconfirmed, karta.rok)

        VstupMazaniRoku.BezUplnehoExportu -> stringResource(Res.string.delete_entry_blocked, karta.rok)

        is VstupMazaniRoku.NejdrivStarsi -> stringResource(Res.string.delete_block_oldest, vstup.rok)

        is VstupMazaniRoku.StarsiUvizl -> stringResource(
            when (vstup.duvod) {
                UvaznutiRoku.ODMITNUTE_TRZBY -> Res.string.delete_block_oldest_stuck
                UvaznutiRoku.STORNO -> Res.string.delete_block_oldest_stuck_refund
            },
            vstup.rok,
        )
    }
    if (veta != null) Text(veta, style = MaterialTheme.typography.bodyMedium)
}

/** Doklad o smazaných rocích (docs/48 kap. 7); zůstává i bez karet roků. */
private fun LazyListScope.smazaneRoky(uiState: ExportUiState) {
    items(uiState.smazane, key = { "smazany-${it.rok}" }) { s ->
        val text = stringResource(
            Res.string.delete_year_history,
            s.rok,
            formatDatum(s.cas),
            formatPocet(s.pocetTrzeb),
            s.nazevSouboru,
            s.otisk8,
        )
        StavovyPruh(UrovenStavu.INFO, text)
    }
}

// --- průběh a výsledek ---

@Composable
internal fun Prubeh(tok: StavToku, neulozeno: Boolean, akce: ExportAkce, druh: DruhTextuExportu? = null) {
    textPrubehu(tok, druh == DruhTextuExportu.ZALOHA)?.let { Pokrok(it) }
    when (tok) {
        is StavToku.VybratUmisteni ->
            // obnovený výběr (po smrti procesu) se nespouští sám, jen na tlačítko
            if (tok.spusteno) SekundarniAkce(stringResource(Res.string.export_action_choose), akce.onVybratZnovu)

        is StavToku.Hotovo -> HotovoBlok(tok, akce)

        is StavToku.Chyba -> ChybaBlok(tok, akce)

        else -> Unit
    }
    if (neulozeno && tok == StavToku.Klid) {
        StavovyPruh(
            UrovenStavu.INFO,
            stringResource(Res.string.export_not_saved),
            akce = stringResource(Res.string.export_close),
            onAkce = akce.onZavritNeulozeno,
        )
    }
}

/** Text probíhající fáze podle druhu textu („Připravuji zálohu…“, ne „export“); `null` = nic neběží. */
@Composable
private fun textPrubehu(tok: StavToku, zaloha: Boolean): String? {
    val res = when (tok) {
        StavToku.Pripravuje ->
            if (zaloha) Res.string.backup_progress_preparing else Res.string.export_progress_preparing

        is StavToku.VybratUmisteni, StavToku.Zapisuje ->
            if (zaloha) Res.string.backup_progress_writing else Res.string.export_progress_writing

        StavToku.Overuje ->
            if (zaloha) Res.string.backup_progress_verifying else Res.string.export_progress_verifying

        else -> null
    }
    return res?.let { stringResource(it) }
}

@Composable
private fun Pokrok(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        CircularProgressIndicator()
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun HotovoBlok(tok: StavToku.Hotovo, akce: ExportAkce) {
    val rok = tok.prikaz?.rokNeboNull()
    when (val v = tok.vysledek) {
        is VysledekToku.Overeno -> StavovyPruh(
            UrovenStavu.OK,
            // text podle druhu příkazu; rok nese příkaz, ne výsledek
            if (rok != null && tok.prikaz?.druhTextu == DruhTextuExportu.ROCNI) {
                stringResource(textExportOvereny(), rok)
            } else {
                stringResource(Res.string.export_done_saved)
            },
            akce = stringResource(Res.string.export_close),
            onAkce = akce.onZavritVysledek,
        )

        // kopie před smazáním roku má vlastní obrazovku a klíč operace, sem nepřijde
        is VysledekToku.KopieZkontrolovana -> Unit

        VysledekToku.Ulozeno -> StavovyPruh(
            UrovenStavu.OK,
            if (tok.prikaz?.druhTextu == DruhTextuExportu.ZALOHA) {
                stringResource(Res.string.backup_done_saved)
            } else {
                stringResource(Res.string.export_done_saved)
            },
            akce = stringResource(Res.string.export_close),
            onAkce = akce.onZavritVysledek,
        )

        VysledekToku.UlozenoSVarovanim -> StavovyPruh(
            UrovenStavu.VAROVANI,
            stringResource(Res.string.backup_done_unrestorable),
            akce = stringResource(Res.string.export_close),
            onAkce = akce.onZavritVysledek,
        )

        is VysledekToku.Sdileno -> Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
            // kontrola obnovitelnosti nad snímkem (docs/41 kap. 3.1): varování i u sdílené zálohy
            if (v.varovani) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.backup_done_unrestorable))
            if (v.ptatSe && tok.prikaz?.druhTextu == DruhTextuExportu.ZALOHA) {
                KartaSdileniZalohy(v.velikostBajtu, akce)
            } else if (v.ptatSe) {
                KartaSdileni(rok, akce)
            } else {
                StavovyPruh(
                    UrovenStavu.INFO,
                    stringResource(Res.string.export_done_shared),
                    akce = stringResource(Res.string.export_close),
                    onAkce = akce.onSdileniNe,
                )
            }
        }
    }
}

/** Trvalá karta po sdílení ročního exportu (docs/40 kap. 4.3): „Ano“ vypne připomenutí. */
@Composable
private fun KartaSdileni(rok: Int?, akce: ExportAkce) {
    val rozmery = PokladnaTheme.rozmery
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(rozmery.okraj), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
            val otazka = if (rok != null) {
                stringResource(Res.string.export_shared_ask_year, rok)
            } else {
                stringResource(Res.string.export_shared_ask)
            }
            Text(otazka, style = MaterialTheme.typography.bodyLarge)
            SekundarniAkce(stringResource(Res.string.export_no), akce.onSdileniNe)
            PlnaAkce(stringResource(Res.string.export_yes), akce.onSdileniAno)
        }
    }
}

// --- dialog ---

/** Upozornění před každým uložením i sdílením (docs/40 kap. 4.5): výchozí fokus „Zrušit“. */
@Composable
internal fun DialogUpozorneni(
    s: StavToku.PotvrditUdaje,
    onPokracovat: () -> Unit,
    onZrusit: () -> Unit,
    pripominkaPlati: Boolean = false,
) {
    val fokusZrusit = remember { FocusRequester() }
    val druh = s.prikaz.druhTextu
    AlertDialog(
        onDismissRequest = onZrusit,
        title = { Text(stringResource(nadpisDialogu(druh))) },
        text = {
            // rolování: při velkém písmu by se konec upozornění tiše ořízl
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
            ) {
                when (druh) {
                    DruhTextuExportu.ZALOHA -> {
                        Text(stringResource(Res.string.backup_dialog_personal))
                        Text(stringResource(Res.string.backup_dialog_key))
                        Text(stringResource(Res.string.backup_no_eet_send))
                        Text(stringResource(textZalohaVTelefonu()))
                    }

                    DruhTextuExportu.UZAVERKY -> Text(MistoZkousky.EXPORT_UZAVERKY.text())

                    else -> Text(MistoZkousky.EXPORT_OSOBNI.text())
                }
                if (druh == DruhTextuExportu.NEUPLNY) UpozorneniNeuplneho(pripominkaPlati)
                if (druh != DruhTextuExportu.ZALOHA) Text(stringResource(textExportVTelefonu()))
                // věta „soubor to neuvádí“ platí jen pro úplný roční export (ostatní soubory odložené DB neuvádějí)
                if (s.odlozeneDb > 0) {
                    val text = when (druh) {
                        DruhTextuExportu.ZALOHA -> Res.string.backup_missing_deferred
                        DruhTextuExportu.ROCNI -> Res.string.export_dialog_deferred_db
                        else -> Res.string.export_deferred_db
                    }
                    Text(stringResource(text, s.odlozeneDb))
                }
                if (s.odlozeneDb < 0) {
                    val text = if (druh == DruhTextuExportu.ZALOHA) {
                        Res.string.backup_missing_deferred_unknown
                    } else {
                        Res.string.export_deferred_unknown
                    }
                    Text(stringResource(text))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onPokracovat,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_continue)) }
        },
        dismissButton = {
            // fokus se žádá až uvnitř okna dialogu, kde je `FocusRequester` už připojený
            LaunchedEffect(Unit) { fokusZrusit.requestFocus() }
            TextButton(
                onClick = onZrusit,
                modifier = Modifier.focusRequester(fokusZrusit).heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun UpozorneniNeuplneho(pripominkaPlati: Boolean) {
    Text(stringResource(Res.string.export_dialog_incomplete))
    if (pripominkaPlati) Text(stringResource(Res.string.export_dialog_incomplete_reminder))
}

private fun nadpisDialogu(druh: DruhTextuExportu) = when (druh) {
    DruhTextuExportu.ROCNI -> Res.string.export_dialog_title
    DruhTextuExportu.NEUPLNY -> Res.string.export_dialog_title_incomplete
    DruhTextuExportu.UZAVERKY -> Res.string.export_dialog_title_closures
    DruhTextuExportu.ZALOHA -> Res.string.backup_dialog_title
}
