package cz.ok3nko.pokladna.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.eet.crypto.MAX_P12_B
import cz.ok3nko.pokladna.certifikat.CertifikatViewModel
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.size
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

/**
 * Jeden krok onboardingu. Bajty `.p12` (zašifrované heslem) a heslo žijí jen v kompozici (`remember`, ne
 * `rememberSaveable`, nikdy `SavedStateHandle`). Soubor zůstává pro nový pokus při špatném heslu, po aktivaci,
 * přeskočení nebo opuštění kroku se přepíše nulami a zahodí. Velikost se kontroluje před načtením (limit
 * `MAX_P12_B`, ochrana proti OOM). Heslo je v `TextFieldState` (`OutlinedSecureTextField`) a po předání
 * ViewModelu se vymaže; **známé omezení:** Compose ani IME heslo z paměti neodstraní garantovaně.
 */
@Composable
@Suppress("LongMethod") // jedna route = stav souboru a hesla + napojení všech akcí kroků
fun OnboardingRoute(
    krok: KrokOnboardingu,
    onZpet: (() -> Unit)?,
    onDale: () -> Unit,
    onEvidenceNebezi: () -> Unit,
    oprava: Boolean = false,
    viewModel: OnboardingViewModel = koinViewModel(),
    certVm: CertifikatViewModel = koinViewModel(),
) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    val cert by certVm.stav.collectAsStateWithLifecycle()
    var soubor by remember { mutableStateOf<ByteArray?>(null) }
    var nazev by remember { mutableStateOf<String?>(null) }
    var souborMoc by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val zahodSoubor = {
        soubor?.fill(0)
        soubor = null
        nazev = null
    }
    DisposableEffect(Unit) { onDispose { zahodSoubor() } }
    LaunchedEffect(cert.aktivovano) { if (cert.aktivovano) zahodSoubor() }
    // Bez filtru přípon: Android převádí přípony na MIME typy a .p12/.pfx by mohly být nevybratelné.
    val picker = rememberFilePickerLauncher(type = FileKitType.File(), onError = {}) { file ->
        if (file != null) {
            scope.launch {
                zahodSoubor()
                // velikost před načtením do paměti (limit P12Import)
                souborMoc = file.size() > MAX_P12_B
                if (!souborMoc) {
                    soubor = file.readBytes()
                    nazev = file.name
                }
            }
        }
    }
    LaunchedEffect(krok) { if (krok == KrokOnboardingu.UDAJE) viewModel.nactiUdaje() }
    LaunchedEffect(stav.hotovo) { if (stav.hotovo) onDale() }
    // jednorázové události odpovědnosti: DB otevřena → další krok; otevření selhalo → karta „Evidence neběží“
    LaunchedEffect(stav.odpovednostHotova) {
        if (stav.odpovednostHotova) {
            viewModel.odpovednostSpotrebovana()
            onDale()
        }
    }
    LaunchedEffect(stav.evidenceNebezi) {
        if (stav.evidenceNebezi) {
            viewModel.odpovednostSpotrebovana()
            onEvidenceNebezi()
        }
    }
    // v části Zařízení vede Zpět na formulář údajů, ne z obrazovky
    val vZarizeni = stav.faze == FazeUdaju.ZARIZENI
    val akce = remember(viewModel, certVm, onZpet, vZarizeni) {
        OnboardingAkce(
            onZpet = if (vZarizeni) viewModel::zpetNaFormular else onZpet,
            onOdpovednost = viewModel::potvrdOdpovednost,
            onDale = if (krok == KrokOnboardingu.ODPOVEDNOST) viewModel::pokracujPoOdpovednosti else onDale,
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
                zahodSoubor()
                onDale()
            },
            onEic = viewModel::zmenEic,
            onIdJednotky = viewModel::zmenIdJednotky,
            onIdPokl = viewModel::zmenIdPokl,
            onUlozit = viewModel::uloz,
            onPotvrditVarovaniUdaju = viewModel::potvrdVarovani,
            onZrusitDialogUdaju = viewModel::zrusDialog,
            onPokracovat = viewModel::pokracuj,
            onZkusZnacku = viewModel::zkusZapsatZnacku,
            onOdpovedDrive = viewModel::odpovedDrive,
            onDrivePouzitaZ = viewModel::zmenDrivePouzitaZ,
            onPosledniCislo = viewModel::zmenPosledniCislo,
            onNactiVolbu = viewModel::nactiVolbu,
            onVyberZ = viewModel::vyberZ,
            onPotvrdNeuplnou = viewModel::potvrdNeuplnou,
            onZmenOdpoved = viewModel::zmenOdpoved,
            onZaloz = viewModel::zaloz,
        )
    }
    OnboardingObsah(krok, stav, cert, nazev, akce, souborMoc = souborMoc, oprava = oprava)
}
