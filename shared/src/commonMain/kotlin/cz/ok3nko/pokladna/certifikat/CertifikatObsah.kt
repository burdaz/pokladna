@file:Suppress("MatchingDeclarationName") // obrazovka = obsah + třída akcí

package cz.ok3nko.pokladna.certifikat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.overeni.AkceTestu
import cz.ok3nko.pokladna.overeni.StavTestu
import cz.ok3nko.pokladna.overeni.TestSpojeniKarta
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.cert_activated
import cz.ok3nko.pokladna.resources.cert_current_eic
import cz.ok3nko.pokladna.resources.cert_current_expired
import cz.ok3nko.pokladna.resources.cert_current_key_missing
import cz.ok3nko.pokladna.resources.cert_current_key_unknown
import cz.ok3nko.pokladna.resources.cert_current_none
import cz.ok3nko.pokladna.resources.cert_current_soon
import cz.ok3nko.pokladna.resources.cert_current_title
import cz.ok3nko.pokladna.resources.cert_current_unavailable
import cz.ok3nko.pokladna.resources.cert_current_valid
import cz.ok3nko.pokladna.resources.cert_done
import cz.ok3nko.pokladna.resources.cert_fix_data
import cz.ok3nko.pokladna.resources.cert_key_restored
import cz.ok3nko.pokladna.resources.cert_leaked_note
import cz.ok3nko.pokladna.resources.cert_new_text
import cz.ok3nko.pokladna.resources.cert_new_text_replace
import cz.ok3nko.pokladna.resources.cert_new_title
import cz.ok3nko.pokladna.resources.cert_replace
import cz.ok3nko.pokladna.resources.cert_replace_confirm
import cz.ok3nko.pokladna.resources.cert_replace_keep_file
import cz.ok3nko.pokladna.resources.cert_replace_new
import cz.ok3nko.pokladna.resources.cert_replace_new_no_eic
import cz.ok3nko.pokladna.resources.cert_replace_old
import cz.ok3nko.pokladna.resources.cert_replace_old_unknown
import cz.ok3nko.pokladna.resources.cert_replace_queue
import cz.ok3nko.pokladna.resources.cert_replace_shorter
import cz.ok3nko.pokladna.resources.cert_replace_title
import cz.ok3nko.pokladna.resources.cert_row_title
import cz.ok3nko.pokladna.resources.cert_save
import cz.ok3nko.pokladna.resources.cert_saving
import cz.ok3nko.pokladna.resources.cert_unchanged
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Akce obrazovky výměny certifikátu. */
class CertifikatAkce(
    val onZpet: () -> Unit,
    val onVybrat: () -> Unit,
    val onNacti: (CharArray) -> Unit,
    val onVymenit: () -> Unit,
    val onPotvrditVymenu: () -> Unit,
    val onPotvrditVarovani: () -> Unit,
    val onZrusitDialog: () -> Unit,
    val onUdajePokladny: () -> Unit,
) {
    companion object {
        val Zadne = CertifikatAkce({}, {}, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Nastavení › Certifikát (docs/44 kap. 2): aktivní certifikát, import nového s potvrzením a po výměně test spojení.
 * Během ukládání zmizí „←“: potvrzená výměna se dokončí i po odchodu, obsluha by ale neviděla výsledek.
 */
@Composable
fun CertifikatObsah(
    cert: CertifikatUiState,
    aktivni: AktivniCertifikat,
    nazevSouboru: String?,
    chybaSouboru: ChybaSouboru?,
    akce: CertifikatAkce,
    modifier: Modifier = Modifier,
    test: StavTestu = StavTestu.Nespusteno,
    akceTestu: AkceTestu = AkceTestu.Zadne,
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.cert_row_title), if (cert.uklada) null else akce.onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            if (cert.aktivovano) VysledekVymeny(cert)
            AktivniCertifikatUdaje(aktivni)
            if (cert.aktivovano) {
                TestSpojeniKarta(test, akceTestu)
            } else {
                val stary = aktivni is AktivniCertifikat.Je && aktivni.pasmo != PasmoCertifikatu.NEPOUZITELNY
                NovyCertifikat(cert, stary, nazevSouboru, chybaSouboru, akce)
            }
        }
        if (cert.aktivovano) {
            PrimaryActionButton(stringResource(Res.string.cert_done), akce.onZpet)
        } else {
            PrimaryActionButton(
                text = stringResource(
                    if (aktivni == AktivniCertifikat.Zadny) Res.string.cert_save else Res.string.cert_replace,
                ),
                onClick = akce.onVymenit,
                enabled = cert.nacteny != null && !cert.prace && aktivni != AktivniCertifikat.Nacita,
            )
        }
    }
    val novy = cert.nacteny
    if (cert.vymena && novy != null) DialogVymeny(novy, aktivni as? AktivniCertifikat.Je, akce)
    cert.dialog?.let { DialogVarovaniCertifikatuObsah(it, akce.onPotvrditVarovani, akce.onZrusitDialog) }
}

@Composable
private fun VysledekVymeny(cert: CertifikatUiState) {
    val text = when (cert.zmena) {
        ZmenaCertifikatu.BEZ_ZMENY -> Res.string.cert_unchanged
        ZmenaCertifikatu.KLIC_OBNOVEN -> Res.string.cert_key_restored
        ZmenaCertifikatu.NOVY, ZmenaCertifikatu.ZNOVU_AKTIVOVAN, null -> Res.string.cert_activated
    }
    StavovyPruh(UrovenStavu.OK, stringResource(text))
    cert.aktivovanoInfo.forEach { StavovyPruh(UrovenStavu.INFO, textVarovaniCertifikatu(it)) }
}

@Composable
private fun AktivniCertifikatUdaje(aktivni: AktivniCertifikat) {
    Text(stringResource(Res.string.cert_current_title), style = MaterialTheme.typography.headlineSmall)
    when (aktivni) {
        AktivniCertifikat.Nacita -> Unit

        AktivniCertifikat.Zadny ->
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.cert_current_none))

        AktivniCertifikat.Nedostupny ->
            StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.cert_current_unavailable))

        is AktivniCertifikat.Je -> {
            aktivni.eic?.let {
                Text(stringResource(Res.string.cert_current_eic, it), style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                stringResource(
                    Res.string.cert_current_valid,
                    formatDatum(aktivni.platnyOd),
                    formatDatum(aktivni.platnyDo),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            // záznam certifikátu bez klíče (po obnově na novém telefonu) není „v pořádku“: odesílání nepůjde
            when (aktivni.klic) {
                StavKlice.CHYBI ->
                    StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.cert_current_key_missing))

                StavKlice.NEZJISTENO ->
                    StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.cert_current_key_unknown))

                StavKlice.POUZITELNY, StavKlice.BEZ_CERTIFIKATU, StavKlice.NEPODPOROVANO -> Unit
            }
            when (aktivni.pasmo) {
                null -> Unit

                PasmoCertifikatu.BRZY, PasmoCertifikatu.VELMI_BRZY -> StavovyPruh(
                    if (aktivni.pasmo == PasmoCertifikatu.BRZY) UrovenStavu.VAROVANI else UrovenStavu.CHYBA,
                    stringResource(Res.string.cert_current_soon),
                )

                PasmoCertifikatu.NEPOUZITELNY ->
                    StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.cert_current_expired))
            }
        }
    }
}

@Composable
private fun NovyCertifikat(
    cert: CertifikatUiState,
    dosavadniPlati: Boolean,
    nazevSouboru: String?,
    chybaSouboru: ChybaSouboru?,
    akce: CertifikatAkce,
) {
    Text(stringResource(Res.string.cert_new_title), style = MaterialTheme.typography.headlineSmall)
    Text(
        stringResource(if (dosavadniPlati) Res.string.cert_new_text_replace else Res.string.cert_new_text),
        style = MaterialTheme.typography.bodyLarge,
    )
    FormularP12(cert, nazevSouboru, chybaSouboru, akce.onVybrat, akce.onNacti)
    if (cert.uklada) StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.cert_saving))
    if (cert.chyba == ChybaCertifikatu.JINE_EIC) {
        SekundarniAkce(stringResource(Res.string.cert_fix_data), akce.onUdajePokladny)
    }
    Text(stringResource(Res.string.cert_leaked_note), style = MaterialTheme.typography.bodyMedium)
}

/** Nový certifikát končí dřív aspoň o den; certifikáty vydané týž den se liší jen časem a varovat není proč. */
internal fun konciDriv(novyDo: Long, staryDo: Long): Boolean =
    novyDo < staryDo && formatDatum(novyDo) != formatDatum(staryDo)

/** „Vyměnit certifikát?“ (bez PINu); [stary] je `null`, když ho nejde přečíst. */
@Composable
private fun DialogVymeny(novy: PopisCertifikatu, stary: AktivniCertifikat.Je?, akce: CertifikatAkce) {
    val platiDo = formatDatum(novy.platnyDo)
    AlertDialog(
        onDismissRequest = akce.onZrusitDialog,
        title = { Text(stringResource(Res.string.cert_replace_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
            ) {
                Text(
                    if (novy.eic != null) {
                        stringResource(Res.string.cert_replace_new, novy.eic, platiDo)
                    } else {
                        stringResource(Res.string.cert_replace_new_no_eic, platiDo)
                    },
                )
                if (stary != null && konciDriv(novy.platnyDo, stary.platnyDo)) {
                    StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.cert_replace_shorter))
                }
                Text(
                    if (stary != null) {
                        stringResource(Res.string.cert_replace_old, formatDatum(stary.platnyDo))
                    } else {
                        stringResource(Res.string.cert_replace_old_unknown)
                    },
                )
                Text(stringResource(Res.string.cert_replace_queue))
                Text(stringResource(Res.string.cert_replace_keep_file))
            }
        },
        confirmButton = {
            TextButton(onClick = akce.onPotvrditVymenu) { Text(stringResource(Res.string.cert_replace_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = akce.onZrusitDialog) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}
