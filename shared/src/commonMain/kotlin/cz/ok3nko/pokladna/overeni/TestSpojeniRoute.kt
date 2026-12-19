package cz.ok3nko.pokladna.overeni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.oznameni.OznameniPruh
import cz.ok3nko.pokladna.oznameni.rememberOznameni
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.onb_step
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Poslední krok onboardingu (PRODUKCE i PG): test spojení a povolení oznámení; „Dokončit“ vede do Prodeje. */
@Composable
fun TestSpojeniKrokRoute(
    cisloKroku: Int,
    pocetKroku: Int,
    onZpet: (() -> Unit)?,
    onUdajePokladny: () -> Unit,
    onCertifikat: () -> Unit,
    onDokoncit: () -> Unit,
    viewModel: TestSpojeniViewModel = koinViewModel(),
) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    // po návratu z opravy (údaje, certifikát) starý výsledek neplatí; test se sám nespustí
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.poNavratu() }
    val produkce = koinInject<RelacePokladny>().prostredi == EetEnvironment.PRODUKCE
    val akce = remember(viewModel, onUdajePokladny, onCertifikat) {
        akceTestuSOpravou(viewModel, onUdajePokladny, onCertifikat)
    }
    val oznameni = rememberOznameni()
    TestSpojeniKrokObsah(
        stav = stav,
        produkce = produkce,
        titulek = stringResource(Res.string.onb_step, cisloKroku, pocetKroku),
        akce = akce,
        onZpet = onZpet,
        onDokoncit = onDokoncit,
        oznameni = { OznameniPruh(oznameni) },
    )
}

/** Akce karty testu; odchod na opravu zneplatní výsledek ([TestSpojeniViewModel.odchodNaOpravu]). */
internal fun akceTestuSOpravou(test: TestSpojeniViewModel, onUdajePokladny: () -> Unit, onCertifikat: () -> Unit) =
    AkceTestu(
        onTestovat = test::otestuj,
        onUdajePokladny = {
            test.odchodNaOpravu()
            onUdajePokladny()
        },
        onCertifikat = {
            test.odchodNaOpravu()
            onCertifikat()
        },
    )
