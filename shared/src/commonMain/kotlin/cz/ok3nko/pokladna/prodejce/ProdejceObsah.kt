@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // obrazovka = pomocné composable + třída akcí

package cz.ok3nko.pokladna.prodejce

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.pokladna.core.konfigurace.ChybaUctu
import cz.ok3nko.pokladna.core.nastaveni.ChybaPoleProdejce
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import cz.ok3nko.pokladna.onboarding.POCET_KROKU_ONBOARDINGU
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.error_db
import cz.ok3nko.pokladna.resources.error_generic
import cz.ok3nko.pokladna.resources.seller_account
import cz.ok3nko.pokladna.resources.seller_account_hint
import cz.ok3nko.pokladna.resources.seller_address
import cz.ok3nko.pokladna.resources.seller_continue
import cz.ok3nko.pokladna.resources.seller_default_description
import cz.ok3nko.pokladna.resources.seller_default_description_hint
import cz.ok3nko.pokladna.resources.seller_err_account_checksum
import cz.ok3nko.pokladna.resources.seller_err_account_digits
import cz.ok3nko.pokladna.resources.seller_err_account_format
import cz.ok3nko.pokladna.resources.seller_err_account_iban_length
import cz.ok3nko.pokladna.resources.seller_err_account_not_cz
import cz.ok3nko.pokladna.resources.seller_err_chars
import cz.ok3nko.pokladna.resources.seller_err_format_ico
import cz.ok3nko.pokladna.resources.seller_err_ico_checksum
import cz.ok3nko.pokladna.resources.seller_err_length
import cz.ok3nko.pokladna.resources.seller_err_required
import cz.ok3nko.pokladna.resources.seller_footer
import cz.ok3nko.pokladna.resources.seller_footer_hint
import cz.ok3nko.pokladna.resources.seller_ico
import cz.ok3nko.pokladna.resources.seller_instant
import cz.ok3nko.pokladna.resources.seller_instant_hint
import cz.ok3nko.pokladna.resources.seller_later
import cz.ok3nko.pokladna.resources.seller_load_failed
import cz.ok3nko.pokladna.resources.seller_loading
import cz.ok3nko.pokladna.resources.seller_name
import cz.ok3nko.pokladna.resources.seller_name_hint
import cz.ok3nko.pokladna.resources.seller_onb_intro
import cz.ok3nko.pokladna.resources.seller_onb_title
import cz.ok3nko.pokladna.resources.seller_premises
import cz.ok3nko.pokladna.resources.seller_qr_message
import cz.ok3nko.pokladna.resources.seller_res_ico_missing
import cz.ok3nko.pokladna.resources.seller_res_instant_failed
import cz.ok3nko.pokladna.resources.seller_res_invalid
import cz.ok3nko.pokladna.resources.seller_res_verify_only
import cz.ok3nko.pokladna.resources.seller_save
import cz.ok3nko.pokladna.resources.seller_save_continue
import cz.ok3nko.pokladna.resources.seller_skip_account
import cz.ok3nko.pokladna.resources.seller_title
import cz.ok3nko.pokladna.resources.seller_warn_mod11
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Akce formuláře prodejce (volá ViewModel; navigace přichází z NavHostu). */
class ProdejceAkce(
    val onZpet: (() -> Unit)?,
    val onZmena: (PoleFormulare, String) -> Unit,
    val onOkamzita: (Boolean) -> Unit,
    val onUlozit: () -> Unit,
    val onPreskocitUcet: () -> Unit,
    val onPotvrditVarovani: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    /** Jen onboarding: „Vyplnit později“ (údaje se neuloží, krok lze dokončit z Nastavení). */
    val onPozdeji: () -> Unit,
) {
    companion object {
        val Zadne = ProdejceAkce(null, { _, _ -> }, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Bezstavový obsah formuláře prodejce a účtu pro QR (preview, testy; docs/36 kap. 6.1). [onboarding]: krok
 * „Prodejce a účet pro QR“ (jméno, IČO a sídlo povinné, účet volitelný, „Přeskočit účet“, „Vyplnit později“), jinak
 * Nastavení › Prodejce.
 */
@Composable
fun ProdejceObsah(stav: ProdejceUiState, onboarding: Boolean, akce: ProdejceAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(
            if (onboarding) {
                stringResource(
                    Res.string.seller_onb_title,
                    KrokOnboardingu.PRODEJCE.ordinal + 1,
                    POCET_KROKU_ONBOARDINGU,
                )
            } else {
                stringResource(Res.string.seller_title)
            },
            akce.onZpet,
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            if (onboarding) {
                Text(
                    stringResource(Res.string.seller_onb_intro),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            when {
                stav.nacitam -> Text(
                    stringResource(Res.string.seller_loading),
                    style = MaterialTheme.typography.bodyLarge,
                )

                stav.nacteniSelhalo -> KartaBlokace(
                    titulek = stringResource(Res.string.seller_title),
                    text = stringResource(Res.string.seller_load_failed),
                ) {
                    SekundarniAkce(stringResource(Res.string.common_try_again), akce.onZkusitZnovu)
                }

                else -> Formular(stav, akce)
            }
            stav.vysledek?.let { KartaVysledku(it) }
        }
        if (!stav.nacitam && !stav.nacteniSelhalo) HlavniAkce(stav, onboarding, akce)
    }
}

/** Výsledek uložení na konci formuláře; odroluje se na něj, jinak by vznikl pod viditelnou částí bez povšimnutí. */
@Composable
private fun KartaVysledku(vysledek: VysledekUlozeni) {
    val pozice = remember { BringIntoViewRequester() }
    LaunchedEffect(vysledek) { pozice.bringIntoView() }
    Box(Modifier.bringIntoViewRequester(pozice)) {
        KartaBlokace(
            titulek = stringResource(Res.string.seller_title),
            text = stringResource(textVysledku(vysledek)),
        )
    }
}

/** Údaje o prodejci, které jdou na účtenku (docs/51 kap. 2). */
@Composable
private fun PoleUctenky(stav: ProdejceUiState, akce: ProdejceAkce) {
    val f = stav.formular
    Pole(
        Res.string.seller_name,
        f.jmeno,
        PoleFormulare.JMENO,
        stav,
        akce,
        povinne = true,
        napoveda = Res.string.seller_name_hint,
    )
    Pole(Res.string.seller_address, f.adresa, PoleFormulare.ADRESA, stav, akce, povinne = true)
    Pole(
        Res.string.seller_ico,
        f.ico,
        PoleFormulare.ICO,
        stav,
        akce,
        povinne = true,
        klavesnice = KeyboardType.Number,
    )
    Pole(Res.string.seller_premises, f.provozovna, PoleFormulare.PROVOZOVNA, stav, akce)
    Pole(
        Res.string.seller_footer,
        f.textPaticka,
        PoleFormulare.PATICKA,
        stav,
        akce,
        napoveda = Res.string.seller_footer_hint,
    )
}

@Composable
private fun Formular(stav: ProdejceUiState, akce: ProdejceAkce) {
    val f = stav.formular
    // obě skupiny sdílejí sloupec rodiče (mezery beze změny)
    PoleUctenky(stav, akce)
    Pole(
        Res.string.seller_default_description,
        f.vychoziPopis,
        PoleFormulare.POPIS,
        stav,
        akce,
        napoveda = Res.string.seller_default_description_hint,
    )
    Pole(
        Res.string.seller_account,
        f.ucet,
        PoleFormulare.UCET,
        stav,
        akce,
        napoveda = Res.string.seller_account_hint,
    )
    Pole(Res.string.seller_qr_message, f.qrZprava, PoleFormulare.QR_ZPRAVA, stav, akce)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable { akce.onOkamzita(!f.okamzita) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(Res.string.seller_instant), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(Res.string.seller_instant_hint), style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = f.okamzita, onCheckedChange = akce.onOkamzita)
    }
    if (stav.varovaniUctu.isNotEmpty()) {
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.seller_warn_mod11))
    }
}

@Composable
private fun Pole(
    popisek: StringResource,
    hodnota: String,
    pole: PoleFormulare,
    stav: ProdejceUiState,
    akce: ProdejceAkce,
    modifier: Modifier = Modifier,
    povinne: Boolean = false,
    klavesnice: KeyboardType = KeyboardType.Text,
    napoveda: StringResource? = null,
) {
    val chyba = pole.naPoleCore()?.let { stav.chyby[it] }
    val textChyby = chyba?.let { textChyby(it) }
    OutlinedTextField(
        value = hodnota,
        onValueChange = { akce.onZmena(pole, it) },
        label = { Text(stringResource(popisek) + if (povinne) " *" else "") },
        isError = chyba != null,
        supportingText = when {
            textChyby != null -> ({ Text(textChyby) })
            napoveda != null -> ({ Text(stringResource(napoveda)) })
            else -> null
        },
        singleLine = pole != PoleFormulare.ADRESA,
        keyboardOptions = KeyboardOptions(keyboardType = klavesnice),
        enabled = !stav.uklada,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun HlavniAkce(stav: ProdejceUiState, onboarding: Boolean, akce: ProdejceAkce) {
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
        if (stav.varovaniUctu.isNotEmpty()) {
            PrimaryActionButton(stringResource(Res.string.seller_continue), akce.onPotvrditVarovani)
            return
        }
        if (onboarding) {
            SekundarniAkce(
                text = stringResource(Res.string.seller_skip_account),
                onClick = akce.onPreskocitUcet,
                enabled = stav.lzeUlozit,
            )
            TextButton(
                onClick = akce.onPozdeji,
                modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) {
                Text(stringResource(Res.string.seller_later), style = MaterialTheme.typography.labelLarge)
            }
        }
        PrimaryActionButton(
            text = stringResource(if (onboarding) Res.string.seller_save_continue else Res.string.seller_save),
            onClick = akce.onUlozit,
            enabled = stav.lzeUlozit,
        )
    }
}

@Composable
private fun textChyby(c: ChybaPoleProdejce): String = when (c) {
    ChybaPoleProdejce.Povinne -> stringResource(Res.string.seller_err_required)
    is ChybaPoleProdejce.Delka -> stringResource(Res.string.seller_err_length, c.max)
    ChybaPoleProdejce.ZakazaneZnaky -> stringResource(Res.string.seller_err_chars)
    ChybaPoleProdejce.Format -> stringResource(Res.string.seller_err_format_ico)
    ChybaPoleProdejce.KontrolniCislice -> stringResource(Res.string.seller_err_ico_checksum)
    is ChybaPoleProdejce.Ucet -> stringResource(textChybyUctu(c.chyba))
}

private fun textChybyUctu(c: ChybaUctu): StringResource = when (c) {
    ChybaUctu.PRAZDNY, ChybaUctu.NEZNAMY_FORMAT -> Res.string.seller_err_account_format

    ChybaUctu.NENI_CZ -> Res.string.seller_err_account_not_cz

    ChybaUctu.IBAN_DELKA -> Res.string.seller_err_account_iban_length

    ChybaUctu.IBAN_KONTROLNI_SOUCET,
    ChybaUctu.PREDCISLI_KONTROLNI_SOUCET,
    ChybaUctu.CISLO_KONTROLNI_SOUCET,
    -> Res.string.seller_err_account_checksum

    ChybaUctu.CISLO_MALO_CISLIC -> Res.string.seller_err_account_digits
}

private fun textVysledku(v: VysledekUlozeni): StringResource = when (v) {
    VysledekUlozeni.JEN_OVERENI -> Res.string.seller_res_verify_only
    VysledekUlozeni.OKAMZITA_NEULOZENA -> Res.string.seller_res_instant_failed
    VysledekUlozeni.CHYBI_ICO -> Res.string.seller_res_ico_missing
    VysledekUlozeni.NEPLATNE_UDAJE -> Res.string.seller_res_invalid
    VysledekUlozeni.DB_NEDOSTUPNA -> Res.string.error_db
    VysledekUlozeni.CHYBA, VysledekUlozeni.ZAVRENO -> Res.string.error_generic
}
