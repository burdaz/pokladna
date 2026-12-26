@file:Suppress("MatchingDeclarationName") // obrazovka = třída akcí + composable sekce a úpravy

package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.receipt_logo_damaged
import cz.ok3nko.pokladna.resources.receipt_logo_darkness
import cz.ok3nko.pokladna.resources.receipt_logo_darkness_dark
import cz.ok3nko.pokladna.resources.receipt_logo_darkness_desc
import cz.ok3nko.pokladna.resources.receipt_logo_darkness_light
import cz.ok3nko.pokladna.resources.receipt_logo_darkness_value
import cz.ok3nko.pokladna.resources.receipt_logo_decoding
import cz.ok3nko.pokladna.resources.receipt_logo_discard_stay
import cz.ok3nko.pokladna.resources.receipt_logo_discard_text
import cz.ok3nko.pokladna.resources.receipt_logo_discard_title
import cz.ok3nko.pokladna.resources.receipt_logo_discard_yes
import cz.ok3nko.pokladna.resources.receipt_logo_edit_preview
import cz.ok3nko.pokladna.resources.receipt_logo_edit_title
import cz.ok3nko.pokladna.resources.receipt_logo_err_busy
import cz.ok3nko.pokladna.resources.receipt_logo_err_damaged
import cz.ok3nko.pokladna.resources.receipt_logo_err_dimensions
import cz.ok3nko.pokladna.resources.receipt_logo_err_format
import cz.ok3nko.pokladna.resources.receipt_logo_err_timeout
import cz.ok3nko.pokladna.resources.receipt_logo_err_too_big
import cz.ok3nko.pokladna.resources.receipt_logo_help_responsibility
import cz.ok3nko.pokladna.resources.receipt_logo_help_size
import cz.ok3nko.pokladna.resources.receipt_logo_load_failed
import cz.ok3nko.pokladna.resources.receipt_logo_loading
import cz.ok3nko.pokladna.resources.receipt_logo_none
import cz.ok3nko.pokladna.resources.receipt_logo_ok
import cz.ok3nko.pokladna.resources.receipt_logo_pick
import cz.ok3nko.pokladna.resources.receipt_logo_reading
import cz.ok3nko.pokladna.resources.receipt_logo_remove
import cz.ok3nko.pokladna.resources.receipt_logo_remove_keep
import cz.ok3nko.pokladna.resources.receipt_logo_remove_text
import cz.ok3nko.pokladna.resources.receipt_logo_remove_title
import cz.ok3nko.pokladna.resources.receipt_logo_remove_yes
import cz.ok3nko.pokladna.resources.receipt_logo_res_db
import cz.ok3nko.pokladna.resources.receipt_logo_res_error
import cz.ok3nko.pokladna.resources.receipt_logo_res_removed
import cz.ok3nko.pokladna.resources.receipt_logo_res_saved
import cz.ok3nko.pokladna.resources.receipt_logo_res_verify_only
import cz.ok3nko.pokladna.resources.receipt_logo_save
import cz.ok3nko.pokladna.resources.receipt_logo_saving
import cz.ok3nko.pokladna.resources.receipt_logo_section
import cz.ok3nko.pokladna.resources.receipt_logo_warn_black
import cz.ok3nko.pokladna.resources.receipt_logo_warn_empty
import cz.ok3nko.pokladna.resources.receipt_sample_help
import cz.ok3nko.pokladna.resources.receipt_sample_section
import cz.ok3nko.pokladna.uctenka.LogoNahled
import cz.ok3nko.pokladna.uctenka.UctenkaNahled
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Akce editoru loga (volá [LogoViewModel]; systémový výběr souboru otevírá [onVybrat] v Route). */
class LogoAkce(
    val onVybrat: () -> Unit,
    val onOdebrat: () -> Unit,
    val onPotvrdOdebrani: () -> Unit,
    val onZrusOdebrani: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onPotvrdChybu: () -> Unit,
    val onZavriVysledek: () -> Unit,
    val onTmavost: (Int) -> Unit,
    val onUlozit: () -> Unit,
    val onZpet: () -> Unit,
    val onZahodit: () -> Unit,
    val onPokracovat: () -> Unit,
) {
    companion object {
        val Zadne = LogoAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

private val NAHLED_VYSKA_MIN = 96.dp

/**
 * Sekce Logo v Nastavení › Účtenka (docs/51 kap. 8.2): náhled uloženého loga (přesné bity), Vybrat obrázek a Odebrat.
 * Při [LogoUiState.podporovano] `false` se výběr nezobrazí; uložené logo (například z obnovy) se ukáže a jde odebrat.
 */
@Composable
fun LogoSekce(stav: LogoUiState, akce: LogoAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
        Text(text = stringResource(Res.string.receipt_logo_section), style = MaterialTheme.typography.titleLarge)
        when (stav.faze) {
            FazeLogo.NACITANI -> Text(
                text = stringResource(Res.string.receipt_logo_loading),
                style = MaterialTheme.typography.bodyLarge,
            )

            FazeLogo.NACTENI_SELHALO -> {
                StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.receipt_logo_load_failed))
                SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
            }

            else -> Obsah(stav, akce)
        }
    }
    if (stav.dialogOdebrat) DialogOdebrat(akce.onPotvrdOdebrani, akce.onZrusOdebrani)
}

@Composable
private fun Obsah(stav: LogoUiState, akce: LogoAkce) {
    val rozmery = PokladnaTheme.rozmery
    stav.vysledek?.let { VysledekPruh(it, akce.onZavriVysledek) }
    val chyba = stav.chyba
    if (stav.faze == FazeLogo.CHYBA && chyba != null) {
        StavovyPruh(
            uroven = UrovenStavu.CHYBA,
            text = textChyby(chyba),
            akce = stringResource(Res.string.receipt_logo_ok),
            onAkce = akce.onPotvrdChybu,
        )
    }
    if (stav.poskozeneLogo) {
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_logo_damaged))
    } else {
        PapirLogo(stav.ulozene)
    }
    Text(
        text = stringResource(Res.string.receipt_logo_help_responsibility),
        style = MaterialTheme.typography.bodyMedium,
    )
    Zaneprazdneno(stav)
    if (stav.podporovano) {
        Text(
            text = stringResource(
                Res.string.receipt_logo_help_size,
                LogoUctenky.MAX_SIRKA,
                LogoUctenky.MAX_VYSKA,
                MezeRozmeru.MAX_STRANA,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    val povolit = stav.faze == FazeLogo.NECINNY || stav.faze == FazeLogo.VYBER
    Row(horizontalArrangement = Arrangement.spacedBy(rozmery.mezera), modifier = Modifier.fillMaxWidth()) {
        if (stav.podporovano) {
            SekundarniAkce(
                text = stringResource(Res.string.receipt_logo_pick),
                onClick = akce.onVybrat,
                modifier = Modifier.weight(1f),
                enabled = povolit,
            )
        }
        if (stav.lzeOdebrat) {
            SekundarniAkce(
                text = stringResource(Res.string.receipt_logo_remove),
                onClick = akce.onOdebrat,
                modifier = Modifier.weight(1f),
                enabled = povolit,
            )
        }
    }
}

/** Průběh čtení, dekódování a ukládání; čtečka dostane text, ne jen pruh. */
@Composable
private fun Zaneprazdneno(stav: LogoUiState) {
    val text = when (stav.faze) {
        FazeLogo.CTENI -> Res.string.receipt_logo_reading
        FazeLogo.DEKODOVANI -> Res.string.receipt_logo_decoding
        FazeLogo.UKLADANI -> Res.string.receipt_logo_saving
        else -> return
    }
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
        Text(text = stringResource(text), style = MaterialTheme.typography.bodyLarge)
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

/** Logo jako na papíře: bílé pozadí a rámeček i v tmavém režimu (černé body na bílé jsou přesně to, co se vytiskne). */
@Composable
private fun PapirLogo(logo: LogoUctenky?) {
    Surface(
        color = Color.White,
        contentColor = Color.Black,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().heightIn(min = NAHLED_VYSKA_MIN),
    ) {
        Column(
            modifier = Modifier.padding(PokladnaTheme.rozmery.mezera),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (logo != null) {
                LogoNahled(logo)
            } else {
                Text(
                    text = stringResource(Res.string.receipt_logo_none),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Black,
                )
            }
        }
    }
}

@Composable
private fun textChyby(c: ChybaLoga): String = when (c) {
    ChybaLoga.PRILIS_VELKY_SOUBOR -> stringResource(Res.string.receipt_logo_err_too_big)

    ChybaLoga.NEPODPOROVANY_FORMAT -> stringResource(Res.string.receipt_logo_err_format)

    ChybaLoga.PRILIS_VELKE_ROZMERY -> stringResource(
        Res.string.receipt_logo_err_dimensions,
        LogoUctenky.MAX_SIRKA,
        LogoUctenky.MAX_VYSKA,
        MezeRozmeru.MAX_STRANA,
    )

    ChybaLoga.POSKOZENY -> stringResource(Res.string.receipt_logo_err_damaged)

    ChybaLoga.CAS_VYPRSEL -> stringResource(Res.string.receipt_logo_err_timeout)

    ChybaLoga.ZANEPRAZDNENO -> stringResource(Res.string.receipt_logo_err_busy)
}

@Composable
private fun VysledekPruh(v: VysledekLoga, onZavrit: () -> Unit) {
    val (uroven, text) = when (v) {
        VysledekLoga.ULOZENO -> UrovenStavu.OK to Res.string.receipt_logo_res_saved
        VysledekLoga.ODEBRANO -> UrovenStavu.OK to Res.string.receipt_logo_res_removed
        VysledekLoga.JEN_OVERENI -> UrovenStavu.VAROVANI to Res.string.receipt_logo_res_verify_only
        VysledekLoga.DB_NEDOSTUPNA -> UrovenStavu.CHYBA to Res.string.receipt_logo_res_db
        VysledekLoga.CHYBA -> UrovenStavu.CHYBA to Res.string.receipt_logo_res_error
    }
    StavovyPruh(uroven, stringResource(text), akce = stringResource(Res.string.receipt_logo_ok), onAkce = onZavrit)
}

@Composable
private fun DialogOdebrat(onPotvrdit: () -> Unit, onZrusit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onZrusit,
        title = { Text(stringResource(Res.string.receipt_logo_remove_title)) },
        text = { Text(stringResource(Res.string.receipt_logo_remove_text)) },
        confirmButton = {
            TextButton(onClick = onPotvrdit, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)) {
                Text(stringResource(Res.string.receipt_logo_remove_yes))
            }
        },
        dismissButton = {
            TextButton(onClick = onZrusit, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)) {
                Text(stringResource(Res.string.receipt_logo_remove_keep))
            }
        },
    )
}

/**
 * Obrazovka Úprava loga (docs/51 kap. 7.3, 7.4): náhled přesně ukládaných bitů, posuvník Tmavost, varování u prázdného
 * nebo téměř černého loga (uložit jde) a náhled VZOR s rozpracovaným logem. Zpět se vždy ptá „Zahodit úpravy?“.
 */
@Composable
fun LogoUpravaObsah(stav: LogoUiState, vzor: Uctenka?, akce: LogoAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    val uklada = stav.faze == FazeLogo.UKLADANI
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.receipt_logo_edit_title), akce.onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Text(
                text = stringResource(Res.string.receipt_logo_edit_preview),
                style = MaterialTheme.typography.titleMedium,
            )
            PapirLogo(stav.nahled)
            Varovani(stav)
            PosuvnikTmavosti(stav.tmavost, !uklada, akce.onTmavost)
            HorizontalDivider(modifier = Modifier.padding(vertical = rozmery.mezera))
            Text(
                text = stringResource(Res.string.receipt_sample_section),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(text = stringResource(Res.string.receipt_sample_help), style = MaterialTheme.typography.bodyMedium)
            vzor?.let { UctenkaNahled(it, na58mm = true) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2)) {
            stav.vysledek?.let { VysledekPruh(it, akce.onZavriVysledek) }
            PrimaryActionButton(
                text = stringResource(
                    if (uklada) Res.string.receipt_logo_saving else Res.string.receipt_logo_save,
                ),
                onClick = akce.onUlozit,
                enabled = stav.faze == FazeLogo.UPRAVA,
            )
        }
    }
    if (stav.dialogZahodit) DialogZahodit(akce.onZahodit, akce.onPokracovat)
}

@Composable
private fun Varovani(stav: LogoUiState) {
    when {
        stav.prazdne -> StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_logo_warn_empty))
        stav.prilisCerne -> StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_logo_warn_black))
    }
}

/** Tmavost −50..+50 po jedné; hodnota se píše i číslem (stav se nikdy neukazuje jen polohou). */
@Composable
private fun PosuvnikTmavosti(tmavost: Int, povolit: Boolean, onZmena: (Int) -> Unit) {
    val rozmery = PokladnaTheme.rozmery
    val hodnota = if (tmavost > 0) "+$tmavost" else tmavost.toString()
    val popis = stringResource(Res.string.receipt_logo_darkness_desc)
    Column(verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.receipt_logo_darkness),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(Res.string.receipt_logo_darkness_value, hodnota),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Slider(
            value = tmavost.toFloat(),
            onValueChange = { onZmena(it.toInt()) },
            valueRange = PrevodLoga.MIN_TMAVOST.toFloat()..PrevodLoga.MAX_TMAVOST.toFloat(),
            enabled = povolit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = rozmery.tlacitkoVyska)
                .semantics {
                    contentDescription = popis
                    stateDescription = hodnota
                },
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(Res.string.receipt_logo_darkness_light),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(Res.string.receipt_logo_darkness_dark),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun DialogZahodit(onZahodit: () -> Unit, onPokracovat: () -> Unit) {
    AlertDialog(
        onDismissRequest = onPokracovat,
        title = { Text(stringResource(Res.string.receipt_logo_discard_title)) },
        text = { Text(stringResource(Res.string.receipt_logo_discard_text)) },
        confirmButton = {
            TextButton(
                onClick = onPokracovat,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) {
                Text(stringResource(Res.string.receipt_logo_discard_stay))
            }
        },
        dismissButton = {
            TextButton(onClick = onZahodit, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)) {
                Text(stringResource(Res.string.receipt_logo_discard_yes))
            }
        },
    )
}
