package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/**
 * Napojení Nastavení › Účtenka na ViewModel. Zavření (Zpět, ←, po „Zahodit změny“) jde přes ViewModel, aby se při
 * neuložených změnách nejdřív zeptal; [onZpet] se volá, až když je odchod potvrzený.
 */
@Composable
fun UctenkaTextyRoute(onZpet: () -> Unit, viewModel: UctenkaTextyViewModel = koinViewModel()) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    LaunchedEffect(stav.odejit) { if (stav.odejit) onZpet() }
    ZachytZpet(aktivni = stav.zmeneno && !stav.dialogOdchodu, onZpet = viewModel::pozadavekZpet)
    val akce = remember(viewModel) {
        UctenkaTextyAkce(
            odstavec = AkceOdstavce(
                onText = viewModel::zmenText,
                onVelikost = viewModel::zmenVelikost,
                onTucne = viewModel::zmenTucne,
                onZarovnani = viewModel::zmenZarovnani,
                onSmazat = viewModel::smaz,
                onFokusPrevzat = viewModel::fokusPrevzat,
            ),
            onZpet = viewModel::pozadavekZpet,
            onPridat = viewModel::pridej,
            onUlozit = viewModel::uloz,
            onZkusitZnovu = viewModel::nacti,
            onZahodit = viewModel::zahodZmeny,
            onPokracovat = viewModel::zrusOdchod,
        )
    }
    UctenkaTextyObsah(stav, akce)
}
