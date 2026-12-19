package cz.ok3nko.pokladna.certifikat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.overeni.AkceTestu
import cz.ok3nko.pokladna.overeni.TestSpojeniViewModel
import cz.ok3nko.pokladna.qr.ZachytitZpet
import org.koin.compose.viewmodel.koinViewModel

/** Napojení výměny certifikátu (docs/44 kap. 2) na ViewModely; navigace přichází lambdami z NavHostu. */
@Composable
fun CertifikatRoute(
    onZpet: () -> Unit,
    onUdajePokladny: () -> Unit,
    viewModel: CertifikatViewModel = koinViewModel(),
    test: TestSpojeniViewModel = koinViewModel(),
) {
    val cert by viewModel.stav.collectAsStateWithLifecycle()
    val aktivni by viewModel.aktivni.collectAsStateWithLifecycle()
    val stavTestu by test.stav.collectAsStateWithLifecycle()
    val (soubor, vybratSoubor) = rememberVyberP12(onVybrano = viewModel::zahod)
    // návrat (i z Údajů pokladny): skutečný certifikát z DB, starý výsledek testu neplatí
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.nactiAktivni()
        test.vynuluj()
    }
    val jineEic = cert.chyba == ChybaCertifikatu.JINE_EIC
    LaunchedEffect(cert.aktivovano, jineEic) { if (cert.aktivovano || jineEic) soubor.zahod() }
    if (cert.uklada) ZachytitZpet {}
    val akce = remember(viewModel, soubor, vybratSoubor, onZpet, onUdajePokladny) {
        CertifikatAkce(
            onZpet = onZpet,
            onVybrat = vybratSoubor,
            onNacti = { heslo -> viewModel.nacti(soubor, heslo) },
            onVymenit = viewModel::vymen,
            onPotvrditVymenu = viewModel::potvrdVymenu,
            onPotvrditVarovani = viewModel::potvrdVarovani,
            onZrusitDialog = viewModel::zrusDialog,
            onUdajePokladny = {
                viewModel.zapomenJineEic()
                onUdajePokladny()
            },
        )
    }
    // „Certifikát“ z výsledku testu: zpět na formulář, výsledek testu patřil předchozímu certifikátu
    val akceTestu = remember(viewModel, test, onUdajePokladny) {
        AkceTestu(
            onTestovat = test::otestuj,
            onUdajePokladny = onUdajePokladny,
            onCertifikat = {
                test.vynuluj()
                viewModel.zahod()
            },
        )
    }
    CertifikatObsah(cert, aktivni, soubor.nazev, soubor.chyba, akce, test = stavTestu, akceTestu = akceTestu)
}
