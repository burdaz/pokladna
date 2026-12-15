package cz.ok3nko.pokladna.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.certifikat.CertifikatViewModel
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

/**
 * Jeden krok onboardingu. `.p12` (bajty) a heslo žijí jen v kompozici (`remember`, ne `rememberSaveable`); heslo se
 * po předání ViewModelu vynuluje, `.p12` se po načtení zahodí.
 */
@Composable
fun OnboardingRoute(
    krok: KrokOnboardingu,
    onZpet: () -> Unit,
    onDale: () -> Unit,
    viewModel: OnboardingViewModel = koinViewModel(),
    certVm: CertifikatViewModel = koinViewModel(),
) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    val cert by certVm.stav.collectAsStateWithLifecycle()
    var soubor by remember { mutableStateOf<ByteArray?>(null) }
    var nazev by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // Bez filtru přípon: Android převádí přípony na MIME typy a .p12/.pfx by mohly být nevybratelné.
    val picker = rememberFilePickerLauncher(type = FileKitType.File(), onError = {}) { file ->
        if (file != null) {
            scope.launch {
                soubor = file.readBytes()
                nazev = file.name
            }
        }
    }
    LaunchedEffect(krok) { if (krok == KrokOnboardingu.UDAJE) viewModel.nactiUdaje() }
    LaunchedEffect(stav.hotovo) { if (stav.hotovo) onDale() }
    val akce = remember(viewModel, certVm) {
        OnboardingAkce(
            onZpet = onZpet,
            onOdpovednost = viewModel::potvrdOdpovednost,
            onDale = onDale,
            onVybratP12 = { picker.launch() },
            onNactiP12 = { heslo ->
                val s = soubor
                // soubor (zašifrovaný heslem) zůstává v kompozici pro nový pokus při špatném heslu
                if (s != null) {
                    certVm.nacti(s, heslo)
                } else {
                    heslo.fill('\u0000')
                }
            },
            onAktivovat = certVm::aktivuj,
            onPotvrditVarovaniCertifikatu = certVm::potvrdVarovani,
            onZrusitDialogCertifikatu = certVm::zrusDialog,
            onPreskocit = {
                certVm.zahod()
                onDale()
            },
            onEic = viewModel::zmenEic,
            onIdJednotky = viewModel::zmenIdJednotky,
            onIdPokl = viewModel::zmenIdPokl,
            onUlozit = viewModel::uloz,
            onPotvrditVarovaniUdaju = viewModel::potvrdVarovani,
            onZrusitDialogUdaju = viewModel::zrusDialog,
            onPokracovat = viewModel::pokracuj,
        )
    }
    OnboardingObsah(krok, stav, cert, nazev, akce)
}
