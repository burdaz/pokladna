@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // obrazovka = akce + composable + její bloky

package cz.ok3nko.pokladna.mazani

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.pokladna.core.mazani.PrehledMazani
import cz.ok3nko.pokladna.export.DruhTextuExportu
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.export.nabizetLog
import cz.ok3nko.pokladna.export.textChyby
import cz.ok3nko.pokladna.oaplikaci.HlaseniALog
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.delete_block_gone
import cz.ok3nko.pokladna.resources.delete_block_new_sale
import cz.ok3nko.pokladna.resources.delete_block_new_year_qr
import cz.ok3nko.pokladna.resources.delete_block_older_export
import cz.ok3nko.pokladna.resources.delete_block_oldest
import cz.ok3nko.pokladna.resources.delete_block_oldest_stuck
import cz.ok3nko.pokladna.resources.delete_block_oldest_stuck_refund
import cz.ok3nko.pokladna.resources.delete_block_open_qr
import cz.ok3nko.pokladna.resources.delete_block_refund
import cz.ok3nko.pokladna.resources.delete_block_rejected
import cz.ok3nko.pokladna.resources.delete_block_running
import cz.ok3nko.pokladna.resources.delete_block_unresolved_qr
import cz.ok3nko.pokladna.resources.delete_block_waiting
import cz.ok3nko.pokladna.resources.delete_err_db
import cz.ok3nko.pokladna.resources.delete_err_expired
import cz.ok3nko.pokladna.resources.delete_err_failed
import cz.ok3nko.pokladna.resources.delete_err_interrupted
import cz.ok3nko.pokladna.resources.delete_err_mismatch
import cz.ok3nko.pokladna.resources.delete_err_new_export
import cz.ok3nko.pokladna.resources.delete_err_not_saved
import cz.ok3nko.pokladna.resources.delete_err_nothing
import cz.ok3nko.pokladna.resources.delete_err_space
import cz.ok3nko.pokladna.resources.delete_err_time
import cz.ok3nko.pokladna.resources.delete_err_unknown
import cz.ok3nko.pokladna.resources.delete_err_verify_only
import cz.ok3nko.pokladna.resources.delete_err_year
import cz.ok3nko.pokladna.resources.delete_loading
import cz.ok3nko.pokladna.resources.delete_screen_title
import cz.ok3nko.pokladna.resources.delete_summary_amount
import cz.ok3nko.pokladna.resources.delete_summary_checked
import cz.ok3nko.pokladna.resources.delete_summary_file
import cz.ok3nko.pokladna.resources.delete_summary_name
import cz.ok3nko.pokladna.resources.delete_summary_remains
import cz.ok3nko.pokladna.resources.delete_traces
import cz.ok3nko.pokladna.resources.delete_year_action
import cz.ok3nko.pokladna.resources.delete_year_back
import cz.ok3nko.pokladna.resources.delete_year_body
import cz.ok3nko.pokladna.resources.delete_year_confirm
import cz.ok3nko.pokladna.resources.delete_year_converted
import cz.ok3nko.pokladna.resources.delete_year_copy_action
import cz.ok3nko.pokladna.resources.delete_year_copy_first
import cz.ok3nko.pokladna.resources.delete_year_counts
import cz.ok3nko.pokladna.resources.delete_year_deferred
import cz.ok3nko.pokladna.resources.delete_year_deferred_unknown
import cz.ok3nko.pokladna.resources.delete_year_done
import cz.ok3nko.pokladna.resources.delete_year_done_others
import cz.ok3nko.pokladna.resources.delete_year_law
import cz.ok3nko.pokladna.resources.delete_year_no_closure
import cz.ok3nko.pokladna.resources.delete_year_progress
import cz.ok3nko.pokladna.resources.delete_year_proof
import cz.ok3nko.pokladna.resources.delete_year_refunds
import cz.ok3nko.pokladna.resources.delete_year_restored
import cz.ok3nko.pokladna.resources.delete_year_title
import cz.ok3nko.pokladna.resources.delete_year_type
import cz.ok3nko.pokladna.resources.export_action_choose
import cz.ok3nko.pokladna.resources.export_action_new
import cz.ok3nko.pokladna.resources.export_go_eet
import cz.ok3nko.pokladna.resources.export_go_sale
import cz.ok3nko.pokladna.resources.export_progress_preparing
import cz.ok3nko.pokladna.resources.export_progress_verifying
import cz.ok3nko.pokladna.resources.export_progress_writing
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.datumACas
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.formaty.formatPocet
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

class MazaniAkce(
    val onZpet: () -> Unit = {},
    val onUlozKopii: () -> Unit = {},
    val onVybratZnovu: () -> Unit = {},
    val onSmazatDialog: () -> Unit = {},
    val onZavritDialog: () -> Unit = {},
    val onOpsat: (String) -> Unit = {},
    val onSmazat: () -> Unit = {},
    val onZkusitZnovu: () -> Unit = {},
    val onStavEet: () -> Unit = {},
    val onProdej: () -> Unit = {},
)

/**
 * Obrazovka smazání roku (docs/48 kap. 11.1). Průběh, výsledek i chyba jsou vždy nahoře a seznam se po změně vrací na
 * začátek, takže je obsluha po akci vidí i na malém displeji. Během mazání není Zpět ani nic jiného než průběh.
 */
@Composable
fun MazaniObsah(uiState: MazaniUiState, tok: StavToku, akce: MazaniAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    val faze = uiState.faze
    val rolovani = rememberScrollState()
    LaunchedEffect(faze::class, uiState.problem, tok::class) { rolovani.scrollTo(0) }
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        if (faze == FazeMazani.Maze) {
            Mazu(uiState.rok)
        } else {
            ObrazovkaHlavicka(stringResource(Res.string.delete_screen_title, uiState.rok), akce.onZpet)
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rolovani),
                verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
            ) {
                uiState.problem?.let { Problem(uiState.rok, it, akce) }
                Obsah(uiState, tok, akce)
            }
        }
    }
    if (faze is FazeMazani.Souhrn && uiState.dialog) DialogSmazani(uiState, faze, akce)
}

@Composable
private fun Mazu(rok: Int) {
    Column(
        modifier = Modifier.fillMaxSize().semantics { liveRegion = LiveRegionMode.Assertive },
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.okraj, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(stringResource(Res.string.delete_year_progress, rok), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Obsah(uiState: MazaniUiState, tok: StavToku, akce: MazaniAkce) {
    when (val f = uiState.faze) {
        FazeMazani.Nacita -> Pokrok(stringResource(Res.string.delete_loading))
        FazeMazani.Nenacteno -> SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
        is FazeMazani.Nelze -> f.duvody.forEach { Duvod(uiState.rok, it, akce) }
        is FazeMazani.Kopie -> Kopie(f.prehled, uiState.problem, tok, akce)
        is FazeMazani.Souhrn -> Souhrn(uiState.rok, f, akce)
        is FazeMazani.Hotovo -> Hotovo(f, akce)
        FazeMazani.Maze -> Unit
    }
}

@Composable
private fun Text16(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Pokrok(text: String) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        CircularProgressIndicator()
        Text16(text)
    }
}

@Composable
private fun Vysledek(uroven: UrovenStavu, text: String) {
    StavovyPruh(uroven, text, Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite })
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající `when` nad `DuvodNelze`: jedna větev = jeden text a akce
private fun Duvod(rok: Int, duvod: DuvodNelze, akce: MazaniAkce) {
    val text = when (duvod) {
        DuvodNelze.NeniVEvidenci -> stringResource(Res.string.delete_block_gone, rok)

        DuvodNelze.Neukonceny -> stringResource(Res.string.delete_block_running, rok)

        is DuvodNelze.NejdrivStarsi -> stringResource(Res.string.delete_block_oldest, duvod.rok)

        is DuvodNelze.StarsiUvizl -> stringResource(
            if (duvod.odmitnute) {
                Res.string.delete_block_oldest_stuck
            } else {
                Res.string.delete_block_oldest_stuck_refund
            },
            duvod.rok,
        )

        DuvodNelze.DalsiProdej -> stringResource(Res.string.delete_block_new_sale)

        DuvodNelze.CekajiciTrzby -> stringResource(Res.string.delete_block_waiting)

        is DuvodNelze.OdmitnuteTrzby -> stringResource(Res.string.delete_block_rejected, formatPocet(duvod.pocet))

        DuvodNelze.OtevrenaQr -> stringResource(Res.string.delete_block_open_qr)

        DuvodNelze.NevyrizenaQr -> stringResource(Res.string.delete_block_unresolved_qr)

        DuvodNelze.QrVNovemRoce -> stringResource(Res.string.delete_block_new_year_qr, rok, rok + 1)

        DuvodNelze.StornoPozdejsiho -> stringResource(Res.string.delete_block_refund)
    }
    Vysledek(UrovenStavu.VAROVANI, text)
    when (duvod) {
        DuvodNelze.CekajiciTrzby, is DuvodNelze.OdmitnuteTrzby ->
            SekundarniAkce(stringResource(Res.string.export_go_eet), akce.onStavEet)

        is DuvodNelze.StarsiUvizl -> if (duvod.odmitnute) {
            SekundarniAkce(stringResource(Res.string.export_go_eet), akce.onStavEet)
        }

        DuvodNelze.OtevrenaQr, DuvodNelze.NevyrizenaQr ->
            SekundarniAkce(stringResource(Res.string.export_go_sale), akce.onProdej)

        // „Po dalším prodeji“ bez tlačítka Prodej: text říká, ať se kvůli mazání neprodává
        DuvodNelze.DalsiProdej,
        DuvodNelze.NeniVEvidenci, DuvodNelze.Neukonceny, is DuvodNelze.NejdrivStarsi, DuvodNelze.QrVNovemRoce,
        DuvodNelze.StornoPozdejsiho,
        -> Unit
    }
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající `when` nad `ProblemMazani`: jedna větev = jeden text
private fun textProblemu(rok: Int, p: ProblemMazani): String = when (p) {
    ProblemMazani.NovyExport -> stringResource(Res.string.delete_err_new_export)
    ProblemMazani.Vyprsel -> stringResource(Res.string.delete_err_expired)
    ProblemMazani.Nesouhlasi -> stringResource(Res.string.delete_err_mismatch)
    ProblemMazani.Cas -> stringResource(Res.string.delete_err_time)
    is ProblemMazani.MaloMista -> stringResource(Res.string.delete_err_space, p.mb)
    ProblemMazani.JenOvereni -> stringResource(Res.string.delete_err_verify_only)
    ProblemMazani.Db -> stringResource(Res.string.delete_err_db)
    ProblemMazani.Selhalo -> stringResource(Res.string.delete_err_failed)
    ProblemMazani.RokNeopsan -> stringResource(Res.string.delete_err_year)
    is ProblemMazani.StarsiExport -> stringResource(Res.string.delete_block_older_export, rok, p.nazev)
    ProblemMazani.Prerusene -> stringResource(Res.string.delete_err_interrupted)
    ProblemMazani.Neovereno -> stringResource(Res.string.delete_err_unknown)
    ProblemMazani.Neulozeno -> stringResource(Res.string.delete_err_not_saved)
    is ProblemMazani.Ulozeni -> textChyby(p.chyba, DruhTextuExportu.ROCNI)
}

/** Texty, které „Nic se nesmazalo“ samy neříkají, ho dostanou navíc. */
private fun rikaNicSeNesmazalo(p: ProblemMazani): Boolean = when (p) {
    ProblemMazani.NovyExport, ProblemMazani.Db, ProblemMazani.Selhalo, ProblemMazani.Prerusene,
    ProblemMazani.JenOvereni, ProblemMazani.Neovereno,
    -> true

    else -> false
}

@Composable
private fun Problem(rok: Int, p: ProblemMazani, akce: MazaniAkce) {
    val text = textProblemu(rok, p)
    val cely = if (rikaNicSeNesmazalo(p)) text else text + " " + stringResource(Res.string.delete_err_nothing)
    Vysledek(UrovenStavu.CHYBA, cely)
    if (p == ProblemMazani.Cas) SekundarniAkce(stringResource(Res.string.export_go_sale), akce.onProdej)
    if (p == ProblemMazani.Selhalo || (p is ProblemMazani.Ulozeni && nabizetLog(p.chyba))) HlaseniALog()
}

@Composable
private fun Kopie(prehled: PrehledMazani, problem: ProblemMazani?, tok: StavToku, akce: MazaniAkce) {
    val prubeh = when (tok) {
        StavToku.Pripravuje -> stringResource(Res.string.export_progress_preparing)
        is StavToku.VybratUmisteni, StavToku.Zapisuje -> stringResource(Res.string.export_progress_writing)
        StavToku.Overuje -> stringResource(Res.string.export_progress_verifying)
        else -> null
    }
    prubeh?.let { Pokrok(it) }
    if (tok is StavToku.VybratUmisteni && tok.spusteno) {
        SekundarniAkce(stringResource(Res.string.export_action_choose), akce.onVybratZnovu)
    }
    Text16(
        stringResource(Res.string.delete_year_counts, formatPocet(prehled.pocetTrzeb), formatPocet(prehled.pocetCisel)),
    )
    Text16(stringResource(Res.string.delete_year_copy_first))
    OdlozeneDb(prehled.odlozeneDb)
    // ještě před kopií: po uzavření směny by v ní nebyl stejný obsah
    if (prehled.mimoUzaverku > 0) {
        StavovyPruh(
            UrovenStavu.VAROVANI,
            stringResource(Res.string.delete_year_no_closure, formatPocet(prehled.mimoUzaverku)),
        )
    }
    if (prehled.poObnove) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.delete_year_restored))
    val popisek = if (problem == ProblemMazani.NovyExport) {
        Res.string.export_action_new
    } else {
        Res.string.delete_year_copy_action
    }
    PlnaAkce(stringResource(popisek), akce.onUlozKopii, enabled = prubeh == null)
}

@Composable
private fun OdlozeneDb(n: Int) {
    if (n > 0) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.delete_year_deferred, n))
    if (n < 0) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.delete_year_deferred_unknown))
}

@Composable
private fun Souhrn(rok: Int, f: FazeMazani.Souhrn, akce: MazaniAkce) {
    val p = f.navrh.prehled
    Vysledek(UrovenStavu.OK, stringResource(Res.string.delete_summary_checked))
    Text(
        stringResource(Res.string.delete_year_counts, formatPocet(p.pocetTrzeb), formatPocet(p.pocetCisel)),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
    Text16(stringResource(Res.string.delete_summary_amount, formatKc(p.castka)))
    Text16(stringResource(Res.string.delete_summary_file, f.navrh.nazevSouboru, datumACas(f.navrh.kontrolovano)))
    Text16(stringResource(Res.string.delete_summary_name))
    Text16(stringResource(Res.string.delete_summary_remains))
    Text16(stringResource(Res.string.delete_traces))
    SekundarniAkce(stringResource(Res.string.delete_year_action, rok), akce.onSmazatDialog)
    SekundarniAkce(stringResource(Res.string.common_cancel), akce.onZpet)
}

@Composable
private fun Hotovo(f: FazeMazani.Hotovo, akce: MazaniAkce) {
    val s = f.smazany
    Vysledek(UrovenStavu.OK, stringResource(Res.string.delete_year_done, s.rok, formatPocet(s.pocetTrzeb)))
    if (f.exportyZnovu) StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.delete_year_done_others))
    Text16(stringResource(Res.string.delete_traces))
    PlnaAkce(stringResource(Res.string.delete_year_back), akce.onZpet)
}

/** Potvrzení opsáním roku (Q4 A): výchozí fokus „Zrušit“, obsah roluje, „Smazat“ až po shodě. */
@Composable
internal fun DialogSmazani(uiState: MazaniUiState, f: FazeMazani.Souhrn, akce: MazaniAkce) {
    val fokusZrusit = remember { FocusRequester() }
    AlertDialog(
        // bez `imePadding` zůstanou na malém displeji tlačítka pod klávesnicí
        modifier = Modifier.imePadding(),
        onDismissRequest = akce.onZavritDialog,
        title = { Text(stringResource(Res.string.delete_year_title, uiState.rok)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
            ) {
                VarovaniDialogu(uiState.rok, f)
                PoleRoku(uiState, akce.onOpsat)
            }
        },
        confirmButton = {
            TextButton(
                onClick = akce.onSmazat,
                enabled = uiState.rokOpsan,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.delete_year_confirm)) }
        },
        dismissButton = {
            // fokus se žádá až uvnitř okna dialogu, kde je `FocusRequester` už připojený
            LaunchedEffect(Unit) { fokusZrusit.requestFocus() }
            TextButton(
                onClick = akce.onZavritDialog,
                modifier = Modifier.focusRequester(fokusZrusit).heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun VarovaniDialogu(rok: Int, f: FazeMazani.Souhrn) {
    val p = f.navrh.prehled
    Text(stringResource(Res.string.delete_year_body, formatPocet(p.pocetTrzeb), formatPocet(p.pocetCisel), rok))
    Text(stringResource(Res.string.delete_year_proof, f.navrh.nazevSouboru, datumACas(f.navrh.kontrolovano)))
    Text(stringResource(Res.string.delete_year_refunds, rok))
    if (p.prevedeStoren > 0) {
        Text(stringResource(Res.string.delete_year_converted, formatPocet(p.prevedeStoren)))
    }
    Text(stringResource(Res.string.delete_year_law))
    if (p.mimoUzaverku > 0) {
        Text(stringResource(Res.string.delete_year_no_closure, formatPocet(p.mimoUzaverku)))
    }
    if (p.odlozeneDb > 0) Text(stringResource(Res.string.delete_year_deferred, p.odlozeneDb))
    if (p.odlozeneDb < 0) Text(stringResource(Res.string.delete_year_deferred_unknown))
    if (p.poObnove) Text(stringResource(Res.string.delete_year_restored))
}

/** Popisek je nad polem (v rámečku se lámal přes okraj), pole ho nese i pro TalkBack. „Hotovo“ nikdy nemaže. */
@Composable
private fun PoleRoku(uiState: MazaniUiState, onOpsat: (String) -> Unit) {
    val fokus = LocalFocusManager.current
    val klavesnice = LocalSoftwareKeyboardController.current
    val popisek = stringResource(Res.string.delete_year_type, uiState.rok)
    Text(popisek, style = MaterialTheme.typography.titleSmall)
    OutlinedTextField(
        value = uiState.opsano,
        onValueChange = onOpsat,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(
            onDone = {
                fokus.clearFocus()
                klavesnice?.hide()
            },
        ),
        textStyle = MaterialTheme.typography.titleLarge,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "$popisek ${uiState.opsano}" },
    )
}
