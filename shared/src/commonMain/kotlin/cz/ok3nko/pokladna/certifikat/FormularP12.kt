package cz.ok3nko.pokladna.certifikat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.cert_confirm_title
import cz.ok3nko.pokladna.resources.cert_err_content
import cz.ok3nko.pokladna.resources.cert_err_damaged
import cz.ok3nko.pokladna.resources.cert_err_environment
import cz.ok3nko.pokladna.resources.cert_err_expired
import cz.ok3nko.pokladna.resources.cert_err_invalid
import cz.ok3nko.pokladna.resources.cert_err_key_mismatch
import cz.ok3nko.pokladna.resources.cert_err_keystore
import cz.ok3nko.pokladna.resources.cert_err_not_yet_valid
import cz.ok3nko.pokladna.resources.cert_err_other_eic
import cz.ok3nko.pokladna.resources.cert_err_password
import cz.ok3nko.pokladna.resources.cert_err_platform
import cz.ok3nko.pokladna.resources.cert_err_production_in_debug
import cz.ok3nko.pokladna.resources.cert_err_signature
import cz.ok3nko.pokladna.resources.cert_err_store
import cz.ok3nko.pokladna.resources.cert_err_timeout
import cz.ok3nko.pokladna.resources.cert_err_too_big
import cz.ok3nko.pokladna.resources.cert_err_unusable
import cz.ok3nko.pokladna.resources.cert_info_expires_soon
import cz.ok3nko.pokladna.resources.cert_info_issuer
import cz.ok3nko.pokladna.resources.cert_load
import cz.ok3nko.pokladna.resources.cert_loaded
import cz.ok3nko.pokladna.resources.cert_loaded_eic
import cz.ok3nko.pokladna.resources.cert_password
import cz.ok3nko.pokladna.resources.cert_pick_file
import cz.ok3nko.pokladna.resources.cert_warn_eic_cash_register
import cz.ok3nko.pokladna.resources.cert_warn_eic_queue
import cz.ok3nko.pokladna.resources.cert_warn_oid
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_confirm
import cz.ok3nko.pokladna.resources.error_db
import cz.ok3nko.pokladna.resources.error_generic
import cz.ok3nko.pokladna.resources.onb_res_closed
import cz.ok3nko.pokladna.resources.onb_res_stale
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Výběr souboru `.p12`, heslo, načtení a jeho výsledek; společné pro onboarding a výměnu z Nastavení (docs/44 kap. 5).
 * Vkládá se do sloupce s mezerami volajícího.
 */
@Composable
internal fun FormularP12(
    cert: CertifikatUiState,
    nazevSouboru: String?,
    chybaSouboru: ChybaSouboru?,
    onVybrat: () -> Unit,
    onNacti: (CharArray) -> Unit,
) {
    // heslo v TextFieldState (ne v String), po předání se vymaže; známé omezení: IME/Compose paměť negarantuje
    val heslo = remember { TextFieldState() }
    SekundarniAkce(stringResource(Res.string.cert_pick_file), onVybrat, enabled = !cert.prace)
    nazevSouboru?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    OutlinedSecureTextField(
        state = heslo,
        label = { Text(stringResource(Res.string.cert_password)) },
        // heslo k .p12: bez návrhů a učení klávesnice (docs/53 kap. 3)
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth(),
    )
    PlnaAkce(
        text = stringResource(Res.string.cert_load),
        onClick = {
            val text = heslo.text
            onNacti(CharArray(text.length) { text[it] })
            heslo.clearText()
        },
        enabled = nazevSouboru != null && heslo.text.isNotEmpty() && !cert.prace,
    )
    chybaSouboru?.let {
        val text = when (it) {
            ChybaSouboru.PRILIS_VELKY -> Res.string.cert_err_too_big
            ChybaSouboru.NECITELNY -> Res.string.cert_err_platform
        }
        StavovyPruh(UrovenStavu.CHYBA, stringResource(text))
    }
    cert.nacteny?.let { StavovyPruh(UrovenStavu.OK, textNactenehoCertifikatu(it)) }
    cert.chyba?.let { StavovyPruh(UrovenStavu.CHYBA, textChybyCertifikatu(it)) }
}

@Composable
private fun textNactenehoCertifikatu(p: PopisCertifikatu): String =
    stringResource(Res.string.cert_loaded, formatDatum(p.platnyDo)) +
        (p.eic?.let { eic -> " " + stringResource(Res.string.cert_loaded_eic, eic) } ?: "")

/** Potvrzení varování, která vrátil `core` (`VyzadujePotvrzeni`). */
@Composable
internal fun DialogVarovaniCertifikatuObsah(
    dialog: DialogVarovaniCertifikatu,
    onPotvrdit: () -> Unit,
    onZrusit: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onZrusit,
        title = { Text(stringResource(Res.string.cert_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                dialog.varovani.forEach { Text(textVarovaniCertifikatu(it, dialog.neodeslanychJinyEic)) }
            }
        },
        confirmButton = { TextButton(onClick = onPotvrdit) { Text(stringResource(Res.string.common_confirm)) } },
        dismissButton = { TextButton(onClick = onZrusit) { Text(stringResource(Res.string.common_cancel)) } },
    )
}

@Composable
internal fun textVarovaniCertifikatu(v: VarovaniCertifikatu, neodeslanych: Int = 0): String = when (v) {
    VarovaniCertifikatu.OID_NEZNAME -> stringResource(Res.string.cert_warn_oid)

    VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA -> stringResource(Res.string.cert_warn_eic_cash_register)

    VarovaniCertifikatu.EIC_FRONTA_JINY -> pluralStringResource(
        Res.plurals.cert_warn_eic_queue,
        neodeslanych,
        neodeslanych,
    )

    VarovaniCertifikatu.VYDAVATEL_PG_NEZNAMY -> stringResource(Res.string.cert_info_issuer)

    VarovaniCertifikatu.BRZY_KONCI -> stringResource(Res.string.cert_info_expires_soon)
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování enumu na texty
internal fun textChybyCertifikatu(c: ChybaCertifikatu): String = stringResource(
    when (c) {
        ChybaCertifikatu.P12_HESLO_NEBO_SOUBOR -> Res.string.cert_err_password

        ChybaCertifikatu.P12_POSKOZENY -> Res.string.cert_err_damaged

        ChybaCertifikatu.P12_PRILIS_VELKY -> Res.string.cert_err_too_big

        ChybaCertifikatu.P12_BEZ_KLICE, ChybaCertifikatu.P12_VICE_KLICU, ChybaCertifikatu.P12_BEZ_CERTIFIKATU ->
            Res.string.cert_err_content

        ChybaCertifikatu.P12_PLATFORMA -> Res.string.cert_err_platform

        ChybaCertifikatu.PRODUKCNI_V_DEBUG -> Res.string.cert_err_production_in_debug

        ChybaCertifikatu.VADNY_CERTIFIKAT -> Res.string.cert_err_invalid

        ChybaCertifikatu.JINE_PROSTREDI -> Res.string.cert_err_environment

        ChybaCertifikatu.PROSLY -> Res.string.cert_err_expired

        ChybaCertifikatu.JESTE_NEPLATI -> Res.string.cert_err_not_yet_valid

        ChybaCertifikatu.KLIC_NESOUHLASI -> Res.string.cert_err_key_mismatch

        ChybaCertifikatu.NEPOUZITELNY -> Res.string.cert_err_unusable

        ChybaCertifikatu.KLIC_NEDOSTUPNY -> Res.string.cert_err_keystore

        ChybaCertifikatu.ULOZENI_SELHALO -> Res.string.cert_err_store

        ChybaCertifikatu.OVERENI_PODPISU -> Res.string.cert_err_signature

        ChybaCertifikatu.NEAKTUALNI -> Res.string.onb_res_stale

        ChybaCertifikatu.DB_NEDOSTUPNA -> Res.string.error_db

        ChybaCertifikatu.ZAVRENO -> Res.string.onb_res_closed

        ChybaCertifikatu.CHYBA -> Res.string.error_generic

        ChybaCertifikatu.VYPRSELO -> Res.string.cert_err_timeout

        ChybaCertifikatu.JINE_EIC -> Res.string.cert_err_other_eic
    },
)
