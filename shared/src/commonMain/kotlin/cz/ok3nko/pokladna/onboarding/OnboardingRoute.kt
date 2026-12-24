package cz.ok3nko.pokladna.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.certifikat.CertifikatViewModel
import cz.ok3nko.pokladna.certifikat.ChybaCertifikatu
import cz.ok3nko.pokladna.certifikat.nacti
import cz.ok3nko.pokladna.certifikat.rememberVyberP12
import cz.ok3nko.pokladna.pozadi.PozadiKarta
import cz.ok3nko.pokladna.pozadi.PozadiViewModel
import org.koin.compose.viewmodel.koinViewModel

/**
 * Jeden krok onboardingu. Soubor `.p12` drží [cz.ok3nko.pokladna.certifikat.SouborP12] jen v kompozici; po aktivaci,
 * přeskočení, odmítnutí jiného EIČ nebo opuštění kroku se přepíše nulami a zahodí.
 */
@Composable
@Suppress("LongMethod") // jedna route = napojení všech akcí kroků
fun OnboardingRoute(
    krok: KrokOnboardingu,
    onZpet: (() -> Unit)?,
    onDale: () -> Unit,
    onEvidenceNebezi: () -> Unit,
    oprava: Boolean = false,
    onCertifikat: () -> Unit = {},
    onZkouska: (() -> Unit)? = null,
    viewModel: OnboardingViewModel = koinViewModel(),
    certVm: CertifikatViewModel = koinViewModel(),
    pozadiVm: PozadiViewModel = koinViewModel(),
) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    val pozadiStav by pozadiVm.uiState.collectAsStateWithLifecycle()
    val cert by certVm.stav.collectAsStateWithLifecycle()
    val (soubor, vybratSoubor) = rememberVyberP12(onVybrano = certVm::zahod)
    val jineEic = cert.chyba == ChybaCertifikatu.JINE_EIC
    LaunchedEffect(cert.aktivovano, jineEic) { if (cert.aktivovano || jineEic) soubor.zahod() }
    LaunchedEffect(krok) { if (krok == KrokOnboardingu.UDAJE) viewModel.nactiUdaje() }
    // mimo onboarding se po změně EIČ nejdřív nabídne výměna certifikátu (docs/44 kap. 7)
    val nabidka = oprava && stav.hotovo && stav.nabidnoutCertifikat
    LaunchedEffect(stav.hotovo, nabidka) {
        if (stav.hotovo && !nabidka) {
            viewModel.hotovoSpotrebovano()
            onDale()
        }
    }
    if (nabidka) {
        DialogNabidkyCertifikatu(
            onNahrat = {
                viewModel.hotovoSpotrebovano()
                onCertifikat()
            },
            onPozdeji = {
                viewModel.hotovoSpotrebovano()
                onDale()
            },
        )
    }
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
            onVybratP12 = vybratSoubor,
            onNactiP12 = { heslo -> certVm.nacti(soubor, heslo) },
            onAktivovat = certVm::aktivuj,
            onPotvrditVarovaniCertifikatu = certVm::potvrdVarovani,
            onZrusitDialogCertifikatu = certVm::zrusDialog,
            onPreskocit = {
                certVm.zahod()
                soubor.zahod()
                onDale()
            },
            onZkouska = onZkouska?.takeIf { !oprava }?.let { otevri ->
                {
                    certVm.zahod()
                    soubor.zahod()
                    otevri()
                }
            },
            onEic = viewModel::zmenEic,
            onIdJednotky = viewModel::zmenIdJednotky,
            onIdPokl = viewModel::zmenIdPokl,
            onUlozit = viewModel::uloz,
            onPotvrditVarovaniUdaju = viewModel::potvrdVarovani,
            onZrusitDialogUdaju = viewModel::zrusDialog,
            onPokracovat = viewModel::pokracuj,
            onZkusZnacku = viewModel::zkusZapsatZnacku,
            onPotvrditZmeny = viewModel::potvrdZmeny,
            onNacistUdaje = viewModel::nactiUdaje,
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
    OnboardingObsah(
        krok,
        stav,
        cert,
        soubor.nazev,
        akce,
        chybaSouboru = soubor.chyba,
        oprava = oprava,
        pozadi = { PozadiKarta(pozadiStav) },
    )
}
