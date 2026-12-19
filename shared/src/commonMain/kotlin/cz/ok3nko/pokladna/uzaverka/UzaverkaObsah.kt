@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // obrazovka = akce + composable + pomocné části

package cz.ok3nko.pokladna.uzaverka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.closure_cash_end
import cz.ok3nko.pokladna.resources.closure_cash_invalid
import cz.ok3nko.pokladna.resources.closure_cash_range
import cz.ok3nko.pokladna.resources.closure_cash_start
import cz.ok3nko.pokladna.resources.closure_cash_title
import cz.ok3nko.pokladna.resources.closure_close_empty
import cz.ok3nko.pokladna.resources.closure_close_shift
import cz.ok3nko.pokladna.resources.closure_closing
import cz.ok3nko.pokladna.resources.closure_confirm_note
import cz.ok3nko.pokladna.resources.closure_confirm_text
import cz.ok3nko.pokladna.resources.closure_confirm_text_first
import cz.ok3nko.pokladna.resources.closure_confirm_text_unknown
import cz.ok3nko.pokladna.resources.closure_confirm_title
import cz.ok3nko.pokladna.resources.closure_confirm_title_empty
import cz.ok3nko.pokladna.resources.closure_confirm_unconfirmed
import cz.ok3nko.pokladna.resources.closure_confirm_yes
import cz.ok3nko.pokladna.resources.closure_confirm_yes_empty
import cz.ok3nko.pokladna.resources.closure_eet_title
import cz.ok3nko.pokladna.resources.closure_eet_title_today
import cz.ok3nko.pokladna.resources.closure_empty
import cz.ok3nko.pokladna.resources.closure_load_error
import cz.ok3nko.pokladna.resources.closure_loading
import cz.ok3nko.pokladna.resources.closure_loading_sums
import cz.ok3nko.pokladna.resources.closure_loading_today
import cz.ok3nko.pokladna.resources.closure_msg_not_saved
import cz.ok3nko.pokladna.resources.closure_msg_open_qr
import cz.ok3nko.pokladna.resources.closure_msg_stale
import cz.ok3nko.pokladna.resources.closure_msg_verify_only
import cz.ok3nko.pokladna.resources.closure_open_list
import cz.ok3nko.pokladna.resources.closure_open_qr
import cz.ok3nko.pokladna.resources.closure_range
import cz.ok3nko.pokladna.resources.closure_since_last
import cz.ok3nko.pokladna.resources.closure_since_start
import cz.ok3nko.pokladna.resources.closure_tab_shift
import cz.ok3nko.pokladna.resources.closure_tab_today
import cz.ok3nko.pokladna.resources.closure_title
import cz.ok3nko.pokladna.resources.closure_today_empty
import cz.ok3nko.pokladna.resources.closure_today_note
import cz.ok3nko.pokladna.resources.closure_unconfirmed_more
import cz.ok3nko.pokladna.resources.closure_unconfirmed_title
import cz.ok3nko.pokladna.resources.closure_waiting_db
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

class UzaverkaAkce(
    val onZpet: () -> Unit,
    val onZalozka: (ZalozkaUzaverky) -> Unit,
    val onPocatek: (String) -> Unit,
    val onKonec: (String) -> Unit,
    val onUzavrit: () -> Unit,
    val onPotvrdit: () -> Unit,
    val onZavritDialog: () -> Unit,
    val onZavritHlasku: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onSeznam: () -> Unit,
    val onStavEet: () -> Unit,
    val onTrzba: (Long) -> Unit,
    val onQrPlatba: (String) -> Unit,
) {
    companion object {
        val Zadne = UzaverkaAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** Bezstavový obsah Uzávěrky (docs/40 kap. 3, 7.1): záložky Směna | Dnes, součty, hotovost, Uzavřít. */
@Composable
fun UzaverkaObsah(uiState: UzaverkaUiState, akce: UzaverkaAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(
            titulek = stringResource(Res.string.closure_title),
            onZpet = if (uiState.faze == FazeUzaverky.UZAVIRA) null else akce.onZpet,
        )
        Zalozky(uiState.zalozka, akce.onZalozka, povoleno = uiState.faze != FazeUzaverky.UZAVIRA)
        when (uiState.zalozka) {
            ZalozkaUzaverky.SMENA -> Smena(uiState, akce)
            ZalozkaUzaverky.DNES -> Dnes(uiState, akce)
        }
    }
    val navrh = uiState.navrh
    if (uiState.dialog && navrh != null) DialogUzavreni(navrh, uiState.predchozi, akce)
}

@Composable
private fun Zalozky(vybrana: ZalozkaUzaverky, onZalozka: (ZalozkaUzaverky) -> Unit, povoleno: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
        ZalozkaUzaverky.entries.forEach { z ->
            FilterChip(
                selected = z == vybrana,
                onClick = { onZalozka(z) },
                enabled = povoleno,
                label = {
                    val smena = z == ZalozkaUzaverky.SMENA
                    Text(
                        text = stringResource(
                            if (smena) Res.string.closure_tab_shift else Res.string.closure_tab_today,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin),
            )
        }
    }
}

// --- záložka Směna ---

@Composable
private fun Smena(uiState: UzaverkaUiState, akce: UzaverkaAkce) {
    val rozmery = PokladnaTheme.rozmery
    val navrh = uiState.navrh
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
        // mimo rolovanou část: po „Uzavřít“ dole by hláška nahoře nebyla vidět
        uiState.hlaska?.let { Hlaska(it, akce) }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            if (uiState.faze == FazeUzaverky.NACITA) {
                Text(
                    text = stringResource(
                        if (uiState.limitNula) Res.string.closure_loading_sums else Res.string.closure_loading,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (navrh != null) {
                TeloNavrhu(uiState, navrh, akce)
            } else if (uiState.faze != FazeUzaverky.NACITA) {
                ChybaNacteniBlok(uiState.chyba, akce.onZkusitZnovu)
            }
        }
        // „Uzávěrky“ je dostupné i při chybě načtení návrhu; Uzavřít jen s návrhem
        AkceDole(uiState, navrh, akce)
    }
}

@Composable
private fun TeloNavrhu(uiState: UzaverkaUiState, navrh: NavrhUzaverky, akce: UzaverkaAkce) {
    val s = navrh.souhrn
    HlavickaObdobi(uiState.predchozi, s.casOd, s.casDo)
    if (s.jePrazdny()) {
        Text(stringResource(Res.string.closure_empty), style = MaterialTheme.typography.bodyLarge)
        PropadlaCisla(s)
    } else {
        SouhrnBlok(s)
    }
    Text(stringResource(Res.string.closure_eet_title), style = MaterialTheme.typography.titleSmall)
    EetRadek(s)
    Nepotvrzene(navrh, akce.onTrzba)
    FrontaBlok(navrh.fronta, akce.onStavEet)
    SekceHotovosti(uiState, akce)
}

@Composable
private fun HlavickaObdobi(predchozi: PredchoziUzaverka, casOd: Long?, casDo: Long?) {
    when (predchozi) {
        PredchoziUzaverka.Nenacteno -> Unit

        PredchoziUzaverka.Zadna ->
            Text(stringResource(Res.string.closure_since_start), style = MaterialTheme.typography.titleMedium)

        is PredchoziUzaverka.Cas -> Text(
            text = stringResource(Res.string.closure_since_last, formatDatumCas(predchozi.vytvoreno)),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    if (casOd != null && casDo != null) {
        val (od, doCasu) = okrajeRozsahu(casOd, casDo, den = epochSecondsNow())
        Text(
            text = stringResource(Res.string.closure_range, od, doCasu),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Nepotvrzene(navrh: NavrhUzaverky, onTrzba: (Long) -> Unit) {
    if (navrh.nepotvrzene.isEmpty()) return
    Text(stringResource(Res.string.closure_unconfirmed_title), style = MaterialTheme.typography.titleSmall)
    navrh.nepotvrzene.forEach { t -> RadekNepotvrzene(t, onClick = { onTrzba(t.id.hodnota) }) }
    if (navrh.maDalsiNepotvrzene()) {
        Text(stringResource(Res.string.closure_unconfirmed_more), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SekceHotovosti(uiState: UzaverkaUiState, akce: UzaverkaAkce) {
    var rozbaleno by rememberSaveable { mutableStateOf(uiState.pocatek.isNotEmpty() || uiState.konec.isNotEmpty()) }
    val povoleno = uiState.faze == FazeUzaverky.NAVRH
    // chyba pole musí být vidět: sekce se při ní nedá skrýt
    val maChybu = uiState.chybaPocatek != null || uiState.chybaKonec != null
    val otevrena = rozbaleno || maChybu
    TextButton(
        onClick = { if (!maChybu) rozbaleno = !rozbaleno },
        modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
    ) {
        Text(
            text = (if (otevrena) "▾ " else "▸ ") + stringResource(Res.string.closure_cash_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (!otevrena) return
    PoleHotovosti(uiState.pocatek, uiState.chybaPocatek, Res.string.closure_cash_start, povoleno, akce.onPocatek)
    PoleHotovosti(uiState.konec, uiState.chybaKonec, Res.string.closure_cash_end, povoleno, akce.onKonec)
    uiState.rozdil?.let { rozdil ->
        // při psaní konečného stavu by rozdíl zůstal schovaný pod klávesnicí
        val pozice = remember { BringIntoViewRequester() }
        LaunchedEffect(rozdil) { pozice.bringIntoView() }
        RozdilHotovosti(rozdil, Modifier.bringIntoViewRequester(pozice))
    }
}

@Composable
private fun PoleHotovosti(
    hodnota: String,
    chyba: ChybaHotovosti?,
    popisek: org.jetbrains.compose.resources.StringResource,
    povoleno: Boolean,
    onZmena: (String) -> Unit,
) {
    OutlinedTextField(
        value = hodnota,
        onValueChange = onZmena,
        label = { Text(stringResource(popisek)) },
        isError = chyba != null,
        supportingText = chyba?.let { duvod ->
            {
                val mimo = duvod == ChybaHotovosti.MIMO_ROZSAH
                Text(stringResource(if (mimo) Res.string.closure_cash_range else Res.string.closure_cash_invalid))
            }
        },
        singleLine = true,
        enabled = povoleno,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Hlaska(h: HlaskaUzaverky, akce: UzaverkaAkce) {
    when (h) {
        is HlaskaUzaverky.OtevrenaRezervace -> StavovyPruh(
            uroven = UrovenStavu.VAROVANI,
            text = stringResource(Res.string.closure_msg_open_qr, h.poradCis),
            akce = stringResource(Res.string.closure_open_qr),
            onAkce = { akce.onQrPlatba(h.poradCis) },
        )

        HlaskaUzaverky.Neaktualni ->
            StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.closure_msg_stale))

        HlaskaUzaverky.Neulozena ->
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.closure_msg_not_saved))

        HlaskaUzaverky.JenOvereni ->
            StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.closure_msg_verify_only))
    }
}

@Composable
private fun ChybaNacteniBlok(chyba: ChybaNacteni?, onZkusitZnovu: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        Text(
            text = stringResource(
                when (chyba) {
                    ChybaNacteni.CEKA_NA_DB -> Res.string.closure_waiting_db
                    ChybaNacteni.JEN_OVERENI -> Res.string.closure_msg_verify_only
                    ChybaNacteni.CHYBA, null -> Res.string.closure_load_error
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (chyba != ChybaNacteni.JEN_OVERENI) {
            SekundarniAkce(stringResource(Res.string.common_try_again), onZkusitZnovu)
        }
    }
}

@Composable
private fun AkceDole(uiState: UzaverkaUiState, navrh: NavrhUzaverky?, akce: UzaverkaAkce) {
    val uzavira = uiState.faze == FazeUzaverky.UZAVIRA
    val prazdna = navrh?.souhrn?.jePrazdny() == true
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        if (navrh != null) {
            PrimaryActionButton(
                text = stringResource(
                    when {
                        uzavira -> Res.string.closure_closing
                        prazdna -> Res.string.closure_close_empty
                        else -> Res.string.closure_close_shift
                    },
                ),
                onClick = akce.onUzavrit,
                enabled = uiState.faze == FazeUzaverky.NAVRH &&
                    uiState.chybaPocatek == null &&
                    uiState.chybaKonec == null,
            )
        }
        SekundarniAkce(stringResource(Res.string.closure_open_list), akce.onSeznam, enabled = !uzavira)
    }
}

// --- záložka Dnes ---

@Composable
private fun Dnes(uiState: UzaverkaUiState, akce: UzaverkaAkce) {
    val dnes = uiState.dnes
    val mezera = PokladnaTheme.rozmery.mezera
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(mezera)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(mezera),
        ) {
            Text(stringResource(Res.string.closure_today_note), style = MaterialTheme.typography.bodyMedium)
            when {
                uiState.dnesNacita ->
                    Text(stringResource(Res.string.closure_loading_today), style = MaterialTheme.typography.bodyLarge)

                dnes != null -> {
                    if (dnes.jePrazdny()) {
                        Text(stringResource(Res.string.closure_today_empty), style = MaterialTheme.typography.bodyLarge)
                        PropadlaCisla(dnes)
                    } else {
                        SouhrnBlok(dnes)
                        Text(
                            text = stringResource(Res.string.closure_eet_title_today),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        EetRadek(dnes)
                    }
                }

                uiState.chybaDnes -> ChybaNacteniBlok(ChybaNacteni.CHYBA, akce.onZkusitZnovu)
            }
        }
        SekundarniAkce(stringResource(Res.string.closure_open_list), akce.onSeznam)
    }
}

// --- dialog ---

/** Potvrzení uzavření (docs/40 kap. 3.4): výchozí fokus „Zrušit“, potvrzovací tlačítko v jiné poloze. */
@Composable
private fun DialogUzavreni(navrh: NavrhUzaverky, predchozi: PredchoziUzaverka, akce: UzaverkaAkce) {
    val fokusZrusit = remember { FocusRequester() }
    val s = navrh.souhrn
    val prazdna = s.jePrazdny()
    AlertDialog(
        onDismissRequest = akce.onZavritDialog,
        title = {
            Text(
                stringResource(
                    if (prazdna) Res.string.closure_confirm_title_empty else Res.string.closure_confirm_title,
                ),
            )
        },
        text = { TextDialogu(s, predchozi) },
        confirmButton = {
            TextButton(
                onClick = akce.onPotvrdit,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) {
                Text(
                    stringResource(
                        if (prazdna) Res.string.closure_confirm_yes_empty else Res.string.closure_confirm_yes,
                    ),
                )
            }
        },
        dismissButton = {
            // fokus se žádá až uvnitř okna dialogu, kde je `FocusRequester` už připojený
            LaunchedEffect(Unit) { fokusZrusit.requestFocus() }
            TextButton(
                onClick = akce.onZavritDialog,
                modifier = Modifier
                    .focusRequester(fokusZrusit)
                    .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun TextDialogu(s: SouhrnTrzeb, predchozi: PredchoziUzaverka) {
    val nepotvrzene = s.nepotvrzeno()
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        Text(
            text = when (predchozi) {
                is PredchoziUzaverka.Cas ->
                    stringResource(Res.string.closure_confirm_text, formatDatumCas(predchozi.vytvoreno))

                PredchoziUzaverka.Zadna -> stringResource(Res.string.closure_confirm_text_first)

                PredchoziUzaverka.Nenacteno -> stringResource(Res.string.closure_confirm_text_unknown)
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(stringResource(Res.string.closure_confirm_note), style = MaterialTheme.typography.bodyMedium)
        if (nepotvrzene > 0) {
            Text(
                text = pluralStringResource(
                    Res.plurals.closure_confirm_unconfirmed,
                    nepotvrzene,
                    nepotvrzene,
                    s.eetOdmitnuto,
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
