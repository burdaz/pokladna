@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // obrazovka = pomocné composable + třída akcí

package cz.ok3nko.pokladna.onboarding

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.pokladna.certifikat.CertifikatUiState
import cz.ok3nko.pokladna.certifikat.ChybaCertifikatu
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.cert_activated
import cz.ok3nko.pokladna.resources.cert_confirm_title
import cz.ok3nko.pokladna.resources.cert_err_content
import cz.ok3nko.pokladna.resources.cert_err_damaged
import cz.ok3nko.pokladna.resources.cert_err_environment
import cz.ok3nko.pokladna.resources.cert_err_expired
import cz.ok3nko.pokladna.resources.cert_err_invalid
import cz.ok3nko.pokladna.resources.cert_err_key_mismatch
import cz.ok3nko.pokladna.resources.cert_err_keystore
import cz.ok3nko.pokladna.resources.cert_err_not_yet_valid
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
import cz.ok3nko.pokladna.resources.common_continue
import cz.ok3nko.pokladna.resources.dev_incomplete_confirm
import cz.ok3nko.pokladna.resources.error_db
import cz.ok3nko.pokladna.resources.error_generic
import cz.ok3nko.pokladna.resources.error_time
import cz.ok3nko.pokladna.resources.onb_cert_skip_warning
import cz.ok3nko.pokladna.resources.onb_cert_text
import cz.ok3nko.pokladna.resources.onb_cert_title
import cz.ok3nko.pokladna.resources.onb_confirm_title
import cz.ok3nko.pokladna.resources.onb_data_title
import cz.ok3nko.pokladna.resources.onb_dev_change_answer
import cz.ok3nko.pokladna.resources.onb_dev_create
import cz.ok3nko.pokladna.resources.onb_dev_exclusion_note
import cz.ok3nko.pokladna.resources.onb_dev_last_number
import cz.ok3nko.pokladna.resources.onb_dev_last_number_invalid
import cz.ok3nko.pokladna.resources.onb_dev_load
import cz.ok3nko.pokladna.resources.onb_dev_no
import cz.ok3nko.pokladna.resources.onb_dev_question
import cz.ok3nko.pokladna.resources.onb_dev_title
import cz.ok3nko.pokladna.resources.onb_dev_used_z
import cz.ok3nko.pokladna.resources.onb_dev_yes
import cz.ok3nko.pokladna.resources.onb_dev_z_exhausted
import cz.ok3nko.pokladna.resources.onb_dev_z_incomplete
import cz.ok3nko.pokladna.resources.onb_dev_z_none
import cz.ok3nko.pokladna.resources.onb_dev_z_proposal
import cz.ok3nko.pokladna.resources.onb_dev_z_title
import cz.ok3nko.pokladna.resources.onb_field_eic
import cz.ok3nko.pokladna.resources.onb_field_invalid
import cz.ok3nko.pokladna.resources.onb_field_register
import cz.ok3nko.pokladna.resources.onb_field_unit
import cz.ok3nko.pokladna.resources.onb_go_to_sale
import cz.ok3nko.pokladna.resources.onb_prod_cert_required
import cz.ok3nko.pokladna.resources.onb_prod_cert_text
import cz.ok3nko.pokladna.resources.onb_prod_data_next
import cz.ok3nko.pokladna.resources.onb_prod_eic_hint
import cz.ok3nko.pokladna.resources.onb_prod_id_register_hint
import cz.ok3nko.pokladna.resources.onb_prod_previous_set_aside
import cz.ok3nko.pokladna.resources.onb_prod_responsibility_text
import cz.ok3nko.pokladna.resources.onb_res_closed
import cz.ok3nko.pokladna.resources.onb_res_needs_confirm
import cz.ok3nko.pokladna.resources.onb_res_new_register_id
import cz.ok3nko.pokladna.resources.onb_res_not_allowed
import cz.ok3nko.pokladna.resources.onb_res_stale
import cz.ok3nko.pokladna.resources.onb_res_tag_not_written
import cz.ok3nko.pokladna.resources.onb_res_tag_pending
import cz.ok3nko.pokladna.resources.onb_res_tag_pending_prod
import cz.ok3nko.pokladna.resources.onb_res_z_exhausted
import cz.ok3nko.pokladna.resources.onb_res_z_taken
import cz.ok3nko.pokladna.resources.onb_responsibility_text
import cz.ok3nko.pokladna.resources.onb_responsibility_title
import cz.ok3nko.pokladna.resources.onb_result_title
import cz.ok3nko.pokladna.resources.onb_save
import cz.ok3nko.pokladna.resources.onb_save_activate
import cz.ok3nko.pokladna.resources.onb_save_start
import cz.ok3nko.pokladna.resources.onb_skip
import cz.ok3nko.pokladna.resources.onb_step
import cz.ok3nko.pokladna.resources.onb_understand
import cz.ok3nko.pokladna.resources.onb_warn_eic_cert
import cz.ok3nko.pokladna.resources.onb_warn_eic_checksum
import cz.ok3nko.pokladna.resources.onb_warn_eic_unsent
import cz.ok3nko.pokladna.resources.onb_warn_unit_unassigned
import cz.ok3nko.pokladna.resources.onb_warn_unsent
import cz.ok3nko.pokladna.resources.tag_retry
import cz.ok3nko.pokladna.resources.tag_retry_failed
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

class OnboardingAkce(
    val onZpet: (() -> Unit)?,
    val onOdpovednost: (Boolean) -> Unit,
    val onDale: () -> Unit,
    val onVybratP12: () -> Unit,
    val onNactiP12: (CharArray) -> Unit,
    val onAktivovat: () -> Unit,
    val onPotvrditVarovaniCertifikatu: () -> Unit,
    val onZrusitDialogCertifikatu: () -> Unit,
    val onPreskocit: () -> Unit,
    val onEic: (String) -> Unit,
    val onIdJednotky: (String) -> Unit,
    val onIdPokl: (String) -> Unit,
    val onUlozit: () -> Unit,
    val onPotvrditVarovaniUdaju: () -> Unit,
    val onZrusitDialogUdaju: () -> Unit,
    val onPokracovat: () -> Unit,
    val onZkusZnacku: () -> Unit = {},
    // PRODUKCE: Zařízení a volba Z (U10a)
    val onOdpovedDrive: (Boolean) -> Unit = {},
    val onDrivePouzitaZ: (String) -> Unit = {},
    val onPosledniCislo: (String) -> Unit = {},
    val onNactiVolbu: () -> Unit = {},
    val onVyberZ: (Int) -> Unit = {},
    val onPotvrdNeuplnou: (Boolean) -> Unit = {},
    val onZmenOdpoved: () -> Unit = {},
    val onZaloz: () -> Unit = {},
) {
    companion object {
        val Zadne = OnboardingAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** Obsah jednoho kroku onboardingu PG („Krok N z 3“, dole jedna hlavní akce). */
@Composable
fun OnboardingObsah(
    krok: KrokOnboardingu,
    stav: OnboardingUiState,
    cert: CertifikatUiState,
    nazevSouboru: String?,
    akce: OnboardingAkce,
    modifier: Modifier = Modifier,
    souborMoc: Boolean = false,
    /** Krok otevřený z Nastavení / z testu spojení: bez čísla kroku v záhlaví a s tlačítkem „Uložit“. */
    oprava: Boolean = false,
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        val titulek = if (oprava) {
            stringResource(
                if (krok ==
                    KrokOnboardingu.CERTIFIKAT
                ) {
                    Res.string.onb_cert_title
                } else {
                    Res.string.onb_data_title
                },
            )
        } else {
            stringResource(Res.string.onb_step, krok.ordinal + 1, POCET_KROKU_ONBOARDINGU)
        }
        ObrazovkaHlavicka(titulek, akce.onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            when (krok) {
                KrokOnboardingu.ODPOVEDNOST -> Odpovednost(stav, akce)

                KrokOnboardingu.CERTIFIKAT -> CertifikatKrok(cert, nazevSouboru, akce, souborMoc, stav.produkce)

                KrokOnboardingu.UDAJE -> if (stav.produkce && stav.faze == FazeUdaju.ZARIZENI) {
                    ZarizeniKrok(stav, akce)
                } else {
                    UdajeKrok(stav, akce)
                }

                // vlastní obrazovky (ProdejceRoute, TestSpojeniKrokRoute)
                KrokOnboardingu.PRODEJCE, KrokOnboardingu.OVERENI -> Unit
            }
        }
        HlavniAkceKroku(krok, stav, cert, akce, oprava)
    }
    cert.dialog?.let { DialogCertifikatu(it.varovani, it.neodeslanychJinyEic, akce) }
    stav.dialog?.let { DialogUdaju(it.varovani, it.neodeslanych, akce) }
}

/** Počet kroků onboardingu: odpovědnost, certifikát, údaje (v PRODUKCI i zařízení), prodejce, test spojení. */
const val POCET_KROKU_ONBOARDINGU = 5

@Composable
private fun HlavniAkceKroku(
    krok: KrokOnboardingu,
    stav: OnboardingUiState,
    cert: CertifikatUiState,
    akce: OnboardingAkce,
    oprava: Boolean,
) {
    when (krok) {
        KrokOnboardingu.ODPOVEDNOST -> PrimaryActionButton(
            text = stringResource(Res.string.common_continue),
            onClick = akce.onDale,
            enabled = stav.odpovednostPotvrzena && !stav.prace,
        )

        KrokOnboardingu.CERTIFIKAT -> if (cert.aktivovano) {
            PrimaryActionButton(stringResource(Res.string.common_continue), akce.onDale)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                // PRODUKCE: certifikát je povinný, krok nejde přeskočit
                if (!stav.produkce) SekundarniAkce(stringResource(Res.string.onb_skip), akce.onPreskocit)
                PrimaryActionButton(
                    text = stringResource(Res.string.onb_save_activate),
                    onClick = akce.onAktivovat,
                    enabled = cert.nacteny != null && !cert.prace,
                )
            }
        }

        KrokOnboardingu.UDAJE -> HlavniAkceUdaju(stav, akce, oprava)

        KrokOnboardingu.PRODEJCE, KrokOnboardingu.OVERENI -> Unit
    }
}

private val ZNACKOVE_VYSLEDKY = setOf(
    VysledekUdaju.ZNACKA_ZAPISUJE_SE,
    VysledekUdaju.ZNACKA_NEZAPSANA,
    VysledekUdaju.ZNACKA_ZATIM_NE,
)

@Composable
private fun HlavniAkceUdaju(stav: OnboardingUiState, akce: OnboardingAkce, oprava: Boolean) {
    val zakladani = stav.produkce && !stav.uprava
    val znacka = stav.vysledek in ZNACKOVE_VYSLEDKY
    when {
        // pokladna je založená, značka čeká: zkusit zapsat, nebo pokračovat na Prodej (stojí, dokud se nezapíše)
        znacka && stav.uprava -> Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
            SekundarniAkce(stringResource(Res.string.tag_retry), akce.onZkusZnacku, enabled = !stav.prace)
            PrimaryActionButton(stringResource(Res.string.onb_go_to_sale), akce.onPokracovat)
        }

        // `ZnackaNezapsana` před založením: po zápisu se znovu zadá Založit
        znacka -> PrimaryActionButton(stringResource(Res.string.tag_retry), akce.onZkusZnacku, enabled = !stav.prace)

        !zakladani -> PrimaryActionButton(
            text = stringResource(if (oprava) Res.string.onb_save else Res.string.onb_save_start),
            onClick = akce.onUlozit,
            enabled = !stav.prace,
        )

        stav.faze == FazeUdaju.FORMULAR -> PrimaryActionButton(
            text = stringResource(Res.string.onb_prod_data_next),
            onClick = akce.onUlozit,
            enabled = !stav.prace && stav.certifikatAktivni == true,
        )

        stav.zarizeni.volba == null -> PrimaryActionButton(
            text = stringResource(Res.string.onb_dev_load),
            onClick = akce.onNactiVolbu,
            enabled = !stav.prace && stav.zarizeni.drivePouzivano != null,
        )

        else -> PrimaryActionButton(
            text = stringResource(Res.string.onb_dev_create),
            onClick = akce.onZaloz,
            enabled = !stav.prace && stav.zarizeni.lzeZalozit,
        )
    }
}

@Composable
private fun Odpovednost(stav: OnboardingUiState, akce: OnboardingAkce) {
    Text(stringResource(Res.string.onb_responsibility_title), style = MaterialTheme.typography.headlineSmall)
    Text(
        stringResource(
            if (stav.produkce) Res.string.onb_prod_responsibility_text else Res.string.onb_responsibility_text,
        ),
        style = MaterialTheme.typography.bodyLarge,
    )
    if (stav.predchoziOdlozena) {
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.onb_prod_previous_set_aside))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable { akce.onOdpovednost(!stav.odpovednostPotvrzena) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = stav.odpovednostPotvrzena, onCheckedChange = akce.onOdpovednost)
        Text(stringResource(Res.string.onb_understand), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CertifikatKrok(
    cert: CertifikatUiState,
    nazevSouboru: String?,
    akce: OnboardingAkce,
    souborMoc: Boolean,
    produkce: Boolean,
) {
    // heslo v TextFieldState (ne v String), po předání se vymaže; známé omezení: IME/Compose paměť negarantuje
    val heslo = remember { TextFieldState() }
    Text(stringResource(Res.string.onb_cert_title), style = MaterialTheme.typography.headlineSmall)
    Text(
        stringResource(if (produkce) Res.string.onb_prod_cert_text else Res.string.onb_cert_text),
        style = MaterialTheme.typography.bodyLarge,
    )
    if (cert.aktivovano) {
        StavovyPruh(UrovenStavu.OK, stringResource(Res.string.cert_activated))
        cert.aktivovanoInfo.forEach { StavovyPruh(UrovenStavu.INFO, textVarovaniCertifikatu(it)) }
        return
    }
    SekundarniAkce(stringResource(Res.string.cert_pick_file), akce.onVybratP12, enabled = !cert.prace)
    nazevSouboru?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    OutlinedSecureTextField(
        state = heslo,
        label = { Text(stringResource(Res.string.cert_password)) },
        modifier = Modifier.fillMaxWidth(),
    )
    PlnaAkce(
        text = stringResource(Res.string.cert_load),
        onClick = {
            val text = heslo.text
            akce.onNactiP12(CharArray(text.length) { text[it] })
            heslo.clearText()
        },
        enabled = nazevSouboru != null && heslo.text.isNotEmpty() && !cert.prace,
    )
    if (souborMoc) StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.cert_err_too_big))
    cert.nacteny?.let {
        StavovyPruh(
            UrovenStavu.OK,
            stringResource(Res.string.cert_loaded, formatDatum(it.platnyDo)) +
                (it.eic?.let { eic -> " " + stringResource(Res.string.cert_loaded_eic, eic) } ?: ""),
        )
    }
    cert.chyba?.let { StavovyPruh(UrovenStavu.CHYBA, textChybyCertifikatu(it)) }
    if (!produkce) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.onb_cert_skip_warning))
}

@Composable
private fun UdajeKrok(stav: OnboardingUiState, akce: OnboardingAkce) {
    Text(stringResource(Res.string.onb_data_title), style = MaterialTheme.typography.headlineSmall)
    if (stav.certifikatAktivni == false) {
        val text = if (stav.produkce) Res.string.onb_prod_cert_required else Res.string.onb_cert_skip_warning
        StavovyPruh(if (stav.produkce) UrovenStavu.CHYBA else UrovenStavu.VAROVANI, stringResource(text))
    }
    PoleText(stav.formular.eic, akce.onEic, Res.string.onb_field_eic, PoleUdaju.EIC in stav.chybnaPole)
    if (stav.produkce) Text(stringResource(Res.string.onb_prod_eic_hint), style = MaterialTheme.typography.bodyMedium)
    PoleText(
        stav.formular.idJednotky,
        akce.onIdJednotky,
        Res.string.onb_field_unit,
        PoleUdaju.ID_JEDNOTKY in stav.chybnaPole,
        KeyboardType.Number,
    )
    PoleText(stav.formular.idPokl, akce.onIdPokl, Res.string.onb_field_register, PoleUdaju.ID_POKL in stav.chybnaPole)
    if (stav.produkce) {
        Text(stringResource(Res.string.onb_prod_id_register_hint), style = MaterialTheme.typography.bodyMedium)
    }
    VysledekUdajuKarta(stav)
}

@Composable
private fun VysledekUdajuKarta(stav: OnboardingUiState) {
    stav.vysledek?.let {
        KartaBlokace(
            titulek = stringResource(Res.string.onb_result_title),
            text = stringResource(textVysledkuUdaju(it, stav.produkce)),
            uroven = if (it == VysledekUdaju.ZNACKA_ZAPISUJE_SE) UrovenStavu.VAROVANI else UrovenStavu.CHYBA,
        )
    }
}

@Composable
private fun ZarizeniKrok(stav: OnboardingUiState, akce: OnboardingAkce) {
    val z = stav.zarizeni
    Text(stringResource(Res.string.onb_dev_title), style = MaterialTheme.typography.headlineSmall)
    if (z.volba == null) OtazkaDrive(z, akce, stav.prace) else VolbaZObsah(z, akce, stav.prace)
    VysledekUdajuKarta(stav)
}

@Composable
private fun OtazkaDrive(z: ZarizeniUiState, akce: OnboardingAkce, prace: Boolean) {
    Text(stringResource(Res.string.onb_dev_question), style = MaterialTheme.typography.titleLarge)
    // bez výchozí odpovědi: dokud obsluha nevybere, tlačítko dole zůstává zakázané; během práce jsou vstupy zakázané
    VolbaRadek(stringResource(Res.string.onb_dev_no), z.drivePouzivano == false, !prace) { akce.onOdpovedDrive(false) }
    VolbaRadek(stringResource(Res.string.onb_dev_yes), z.drivePouzivano == true, !prace) { akce.onOdpovedDrive(true) }
    if (z.drivePouzivano == true) {
        OutlinedTextField(
            value = z.drivePouzitaZ,
            onValueChange = akce.onDrivePouzitaZ,
            enabled = !prace,
            label = { Text(stringResource(Res.string.onb_dev_used_z)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = z.posledniCislo,
            onValueChange = akce.onPosledniCislo,
            enabled = !prace,
            label = { Text(stringResource(Res.string.onb_dev_last_number)) },
            isError = z.posledniNeplatne,
            supportingText = if (z.posledniNeplatne) {
                ({ Text(stringResource(Res.string.onb_dev_last_number_invalid)) })
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.onb_dev_exclusion_note))
    }
}

@Composable
private fun VolbaZObsah(z: ZarizeniUiState, akce: OnboardingAkce, prace: Boolean) {
    val volba = z.volba ?: return
    Text(stringResource(Res.string.onb_dev_z_title), style = MaterialTheme.typography.titleLarge)
    if (volba.volnaZ.isEmpty()) {
        StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.onb_dev_z_exhausted))
    } else {
        // `navrhZ()` je náhodný: návrh se losuje jednou při načtení volby (ViewModel), tady se jen ukazuje výběr
        if (z.vybraneZ != null) {
            Text(stringResource(Res.string.onb_dev_z_proposal, z.vybraneZ), style = MaterialTheme.typography.bodyLarge)
        } else if (z.vyzadujePotvrzeni) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.onb_dev_z_none))
        }
        volba.volnaZ.chunked(CHIPU_V_RADE).forEach { rada ->
            Row(horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                rada.forEach { cislo ->
                    FilterChip(
                        selected = z.vybraneZ == cislo,
                        enabled = !prace,
                        onClick = { akce.onVyberZ(cislo) },
                        label = { Text(cislo.toString(), style = MaterialTheme.typography.titleMedium) },
                        modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
                    )
                }
            }
        }
        if (z.vyzadujePotvrzeni) {
            StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.onb_dev_z_incomplete))
            VolbaRadekCheckbox(
                text = stringResource(Res.string.dev_incomplete_confirm),
                zaskrtnuto = z.potvrzeniNeuplne,
                enabled = !prace,
            ) { akce.onPotvrdNeuplnou(it) }
        }
        Text(stringResource(Res.string.onb_prod_id_register_hint), style = MaterialTheme.typography.bodyMedium)
    }
    SekundarniAkce(stringResource(Res.string.onb_dev_change_answer), akce.onZmenOdpoved, enabled = !prace)
}

private const val CHIPU_V_RADE = 5

@Composable
private fun VolbaRadek(text: String, vybrano: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = vybrano, onClick = onClick, enabled = enabled)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun VolbaRadekCheckbox(text: String, zaskrtnuto: Boolean, enabled: Boolean, onZmena: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
            .clickable(enabled = enabled) { onZmena(!zaskrtnuto) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = zaskrtnuto, onCheckedChange = onZmena, enabled = enabled)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PoleText(
    hodnota: String,
    onZmena: (String) -> Unit,
    popisek: StringResource,
    chyba: Boolean,
    klavesnice: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = hodnota,
        onValueChange = onZmena,
        label = { Text(stringResource(popisek)) },
        isError = chyba,
        supportingText = if (chyba) ({ Text(stringResource(Res.string.onb_field_invalid)) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = klavesnice),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DialogCertifikatu(varovani: Set<VarovaniCertifikatu>, neodeslanych: Int, akce: OnboardingAkce) {
    AlertDialog(
        onDismissRequest = akce.onZrusitDialogCertifikatu,
        title = { Text(stringResource(Res.string.cert_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                varovani.forEach { Text(textVarovaniCertifikatu(it, neodeslanych)) }
            }
        },
        confirmButton = {
            TextButton(onClick = akce.onPotvrditVarovaniCertifikatu) { Text(stringResource(Res.string.common_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = akce.onZrusitDialogCertifikatu) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun DialogUdaju(varovani: Set<VarovaniUdaju>, neodeslanych: Int, akce: OnboardingAkce) {
    AlertDialog(
        onDismissRequest = akce.onZrusitDialogUdaju,
        title = { Text(stringResource(Res.string.onb_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                varovani.forEach { Text(stringResource(textVarovaniUdaju(it))) }
                if (neodeslanych > 0) Text(stringResource(Res.string.onb_warn_unsent, neodeslanych))
            }
        },
        confirmButton = {
            TextButton(onClick = akce.onPotvrditVarovaniUdaju) { Text(stringResource(Res.string.common_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = akce.onZrusitDialogUdaju) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

@Composable
private fun textVarovaniCertifikatu(v: VarovaniCertifikatu, neodeslanych: Int = 0): String = when (v) {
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

private fun textVarovaniUdaju(v: VarovaniUdaju) = when (v) {
    VarovaniUdaju.EIC_KONTROLNI_SOUCET -> Res.string.onb_warn_eic_checksum
    VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA -> Res.string.onb_warn_unit_unassigned
    VarovaniUdaju.EIC_NEODESLANE_TRZBY -> Res.string.onb_warn_eic_unsent
    VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT -> Res.string.onb_warn_eic_cert
}

private fun textVysledkuUdaju(v: VysledekUdaju, produkce: Boolean) = when (v) {
    VysledekUdaju.ZNACKA_ZAPISUJE_SE ->
        if (produkce) Res.string.onb_res_tag_pending_prod else Res.string.onb_res_tag_pending

    VysledekUdaju.NEAKTUALNI -> Res.string.onb_res_stale

    VysledekUdaju.Z_NENI_VOLNE -> Res.string.onb_res_z_taken

    VysledekUdaju.Z_VYCERPANO -> Res.string.onb_res_z_exhausted

    VysledekUdaju.ID_POKL_MUSI_BYT_NOVE -> Res.string.onb_res_new_register_id

    VysledekUdaju.ZNACKA_NEZAPSANA -> Res.string.onb_res_tag_not_written

    VysledekUdaju.ZNACKA_ZATIM_NE -> Res.string.tag_retry_failed

    VysledekUdaju.NEVEROHODNY_CAS -> Res.string.error_time

    VysledekUdaju.NEPOVOLENO -> Res.string.onb_res_not_allowed

    VysledekUdaju.ZAVRENO -> Res.string.onb_res_closed

    VysledekUdaju.CHYBA -> Res.string.error_generic

    VysledekUdaju.VYZADUJE_POTVRZENI -> Res.string.onb_res_needs_confirm
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování enumu na texty
private fun textChybyCertifikatu(c: ChybaCertifikatu): String = stringResource(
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
    },
)
