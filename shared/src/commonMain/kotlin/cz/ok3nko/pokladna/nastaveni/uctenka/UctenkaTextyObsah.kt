@file:Suppress("MatchingDeclarationName") // obrazovka = pomocné composable + třída akcí

package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoAkce
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoSekce
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoUiState
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.receipt_sample_help
import cz.ok3nko.pokladna.resources.receipt_sample_section
import cz.ok3nko.pokladna.resources.receipt_text_add
import cz.ok3nko.pokladna.resources.receipt_text_add_max
import cz.ok3nko.pokladna.resources.receipt_text_counter
import cz.ok3nko.pokladna.resources.receipt_text_damaged
import cz.ok3nko.pokladna.resources.receipt_text_empty
import cz.ok3nko.pokladna.resources.receipt_text_err_chars_total
import cz.ok3nko.pokladna.resources.receipt_text_err_lines
import cz.ok3nko.pokladna.resources.receipt_text_help_copies
import cz.ok3nko.pokladna.resources.receipt_text_help_register
import cz.ok3nko.pokladna.resources.receipt_text_help_time
import cz.ok3nko.pokladna.resources.receipt_text_leave_discard
import cz.ok3nko.pokladna.resources.receipt_text_leave_stay
import cz.ok3nko.pokladna.resources.receipt_text_leave_text
import cz.ok3nko.pokladna.resources.receipt_text_leave_title
import cz.ok3nko.pokladna.resources.receipt_text_load_failed
import cz.ok3nko.pokladna.resources.receipt_text_loading
import cz.ok3nko.pokladna.resources.receipt_text_res_db
import cz.ok3nko.pokladna.resources.receipt_text_res_error
import cz.ok3nko.pokladna.resources.receipt_text_res_invalid
import cz.ok3nko.pokladna.resources.receipt_text_res_saved
import cz.ok3nko.pokladna.resources.receipt_text_res_verify_only
import cz.ok3nko.pokladna.resources.receipt_text_save
import cz.ok3nko.pokladna.resources.receipt_text_saving
import cz.ok3nko.pokladna.resources.receipt_text_section
import cz.ok3nko.pokladna.resources.receipt_text_title
import cz.ok3nko.pokladna.uctenka.UctenkaNahled
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Akce obrazovky Nastavení › Účtenka (volá ViewModel; navigace přichází z NavHostu). */
class UctenkaTextyAkce(
    val odstavec: AkceOdstavce,
    val onZpet: () -> Unit,
    val onPridat: () -> Unit,
    val onUlozit: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onZahodit: () -> Unit,
    val onPokracovat: () -> Unit,
) {
    companion object {
        val Zadne = UctenkaTextyAkce(AkceOdstavce.Zadne, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Bezstavový obsah Nastavení › Účtenka (preview, testy; docs/51 kap. 8.2): nápověda, karty odstavců, náhled VZOR
 * a dole počítadlo s tlačítkem Uložit. Nad textem na konci je sekce Logo ([LogoSekce]); jeho úprava je vlastní
 * obrazovka ([LogoUpravaObsah]).
 */
@Composable
fun UctenkaTextyObsah(
    stav: UctenkaTextyUiState,
    akce: UctenkaTextyAkce,
    logo: LogoUiState,
    logoAkce: LogoAkce,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.receipt_text_title), akce.onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            if (logo.viditelna) {
                LogoSekce(logo, logoAkce)
                HorizontalDivider(modifier = Modifier.padding(vertical = rozmery.mezera))
            }
            when (stav.faze) {
                FazeEditoru.NACITANI -> Text(
                    text = stringResource(Res.string.receipt_text_loading),
                    style = MaterialTheme.typography.bodyLarge,
                )

                FazeEditoru.NACTENI_SELHALO -> {
                    StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.receipt_text_load_failed))
                    SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
                }

                FazeEditoru.EDITACE -> Editor(stav, akce)
            }
        }
        if (stav.faze == FazeEditoru.EDITACE) Spodek(stav, akce)
    }
    if (stav.dialogOdchodu) DialogZahoditZmeny(akce.onZahodit, akce.onPokracovat)
}

@Composable
private fun Editor(stav: UctenkaTextyUiState, akce: UctenkaTextyAkce) {
    val rozmery = PokladnaTheme.rozmery
    if (stav.poskozeno) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.receipt_text_damaged))
    Text(
        text = stringResource(Res.string.receipt_text_section),
        style = MaterialTheme.typography.titleLarge,
    )
    Napoveda()
    if (stav.odstavce.isEmpty()) {
        Text(
            text = stringResource(Res.string.receipt_text_empty),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    val povolit = !stav.uklada
    stav.odstavce.forEachIndexed { i, o ->
        key(o.id) {
            KartaOdstavce(
                poradi = i + 1,
                odstavec = o,
                chyby = stav.chyby[o.id].orEmpty(),
                znaku = stav.znakyKaret[o.id] ?: 0,
                povolit = povolit,
                ziskatFokus = stav.fokusId == o.id,
                akce = akce.odstavec,
            )
        }
    }
    SekundarniAkce(stringResource(Res.string.receipt_text_add), akce.onPridat, enabled = stav.lzePridat)
    if (stav.odstavce.size >= UctenkaTextyUiState.MAX_ODSTAVCU) {
        Text(
            text = stringResource(Res.string.receipt_text_add_max, UctenkaTextyUiState.MAX_ODSTAVCU),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = rozmery.mezera))
    Text(
        text = stringResource(Res.string.receipt_sample_section),
        style = MaterialTheme.typography.titleLarge,
    )
    Text(text = stringResource(Res.string.receipt_sample_help), style = MaterialTheme.typography.bodyMedium)
    stav.nahled?.let { UctenkaNahled(it, na58mm = true) }
}

/** Trvalá nápověda (docs/51 kap. 8.2): zápis v rejstříku, dopad na kopie, doba tisku. */
@Composable
private fun Napoveda() {
    val rozmery = PokladnaTheme.rozmery
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2),
        ) {
            Text(stringResource(Res.string.receipt_text_help_register), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(Res.string.receipt_text_help_copies), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(Res.string.receipt_text_help_time), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Dole přišpendlené: výsledek uložení, počítadlo řádků a znaků (s chybou při překročení) a Uložit. */
@Composable
private fun Spodek(stav: UctenkaTextyUiState, akce: UctenkaTextyAkce) {
    val rozmery = PokladnaTheme.rozmery
    Column(verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2)) {
        stav.vysledek?.let { VysledekPruh(it) }
        val prekroceno = stav.prekrocenRadku || stav.prekrocenZnaku
        Text(
            text = stringResource(
                Res.string.receipt_text_counter,
                stav.radku,
                UctenkaTextyUiState.MAX_RADKU,
                stav.znaku,
                UctenkaTextyUiState.MAX_ZNAKU,
            ),
            style = MaterialTheme.typography.titleSmall,
            color = if (prekroceno) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (stav.prekrocenRadku) {
            ChybaLimitu(stringResource(Res.string.receipt_text_err_lines, UctenkaTextyUiState.MAX_RADKU))
        }
        if (stav.prekrocenZnaku) {
            ChybaLimitu(stringResource(Res.string.receipt_text_err_chars_total, UctenkaTextyUiState.MAX_ZNAKU))
        }
        PrimaryActionButton(
            text = stringResource(if (stav.uklada) Res.string.receipt_text_saving else Res.string.receipt_text_save),
            onClick = akce.onUlozit,
            enabled = stav.lzeUlozit,
        )
    }
}

@Composable
private fun ChybaLimitu(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun VysledekPruh(v: VysledekUlozeniTextu) {
    val (uroven, text) = when (v) {
        VysledekUlozeniTextu.ULOZENO -> UrovenStavu.OK to Res.string.receipt_text_res_saved
        VysledekUlozeniTextu.JEN_OVERENI -> UrovenStavu.VAROVANI to Res.string.receipt_text_res_verify_only
        VysledekUlozeniTextu.NEPLATNE_UDAJE -> UrovenStavu.CHYBA to Res.string.receipt_text_res_invalid
        VysledekUlozeniTextu.DB_NEDOSTUPNA -> UrovenStavu.CHYBA to Res.string.receipt_text_res_db
        VysledekUlozeniTextu.CHYBA -> UrovenStavu.CHYBA to Res.string.receipt_text_res_error
    }
    StavovyPruh(uroven, stringResource(text))
}

/** Odchod s neuloženými změnami: zahodit, nebo pokračovat v úpravách (zavření dialogu = pokračovat). */
@Composable
private fun DialogZahoditZmeny(onZahodit: () -> Unit, onPokracovat: () -> Unit) {
    AlertDialog(
        onDismissRequest = onPokracovat,
        title = { Text(stringResource(Res.string.receipt_text_leave_title)) },
        text = { Text(stringResource(Res.string.receipt_text_leave_text)) },
        confirmButton = {
            TextButton(
                onClick = onPokracovat,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) {
                Text(stringResource(Res.string.receipt_text_leave_stay))
            }
        },
        dismissButton = {
            TextButton(onClick = onZahodit, modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)) {
                Text(stringResource(Res.string.receipt_text_leave_discard))
            }
        },
    )
}
