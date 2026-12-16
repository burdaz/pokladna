package cz.ok3nko.pokladna.prodej

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Napojení Prodeje na ViewModel; navigace přichází lambdami z NavHostu. */
@Composable
fun ProdejRoute(
    onPotvrzeni: (Long) -> Unit,
    onStavEet: () -> Unit,
    onNastaveni: () -> Unit,
    onOnboarding: () -> Unit,
    onPredvolby: () -> Unit,
    viewModel: ProdejViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val test = koinInject<SestaveniInfo>().jeLadici
    // při návratu do popředí se přepočítají hodiny (docs/33 kap. 2.2)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.priNavratuDoPopredi() }
    // jednorázová událost (přechod Probiha → Hotovo), ne stav: Potvrzení se po návratu znovu neotevře
    LaunchedEffect(viewModel) { viewModel.otevreniPotvrzeni.collect { onPotvrzeni(it) } }
    val kontext = platformniKontext()
    val akce = remember(viewModel, kontext) {
        ProdejAkce(
            onCislice = viewModel::cislice,
            onDveNuly = viewModel::dveNuly,
            onSmazPosledni = viewModel::smazPosledni,
            onSmazVse = viewModel::smazVse,
            onPredvolba = viewModel::pridejPredvolbu,
            onOdeberJednotku = viewModel::odeberJednotku,
            onHotove = viewModel::hotove,
            onZavritHotove = viewModel::zavriHotove,
            onPrijato = viewModel::nastavPrijato,
            onPotvrditHotove = viewModel::potvrditHotove,
            onOverZnovu = viewModel::overZnovu,
            onZahodChybu = viewModel::zahodChybu,
            onZavriUpozorneni = viewModel::zavriUpozorneni,
            onStavEet = onStavEet,
            onNastaveni = onNastaveni,
            onPosledni = onPotvrzeni,
            onOnboarding = onOnboarding,
            onNastavitCas = { viewModel.nastavitCas(kontext) },
            onDalsiPredvolby = viewModel::otevriPredvolby,
            onZavritPredvolby = viewModel::zavriPredvolby,
            onPridatPredvolby = onPredvolby,
        )
    }
    ProdejObsah(uiState = uiState, test = test, akce = akce)
}
