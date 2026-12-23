package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.ok3nko.pokladna.export.UmisteniFileKit
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoAkce
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoUpravaObsah
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoViewModel
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import org.koin.compose.viewmodel.koinViewModel

/**
 * Napojení Nastavení › Účtenka na ViewModely. Zavření (Zpět, ←, po „Zahodit změny“) jde přes ViewModel, aby se při
 * neuložených změnách nejdřív zeptal; [onZpet] se volá, až když je odchod potvrzený. Úprava loga je vlastní obrazovka
 * uvnitř téže trasy: dokud trvá, Zpět patří jí („Zahodit úpravy?“). Logo do náhledu VZOR (uložené, nebo rozpracované)
 * předává obrazovka textovému ViewModelu.
 */
@Composable
fun UctenkaTextyRoute(
    onZpet: () -> Unit,
    viewModel: UctenkaTextyViewModel = koinViewModel(),
    logoViewModel: LogoViewModel = koinViewModel(),
) {
    val stav by viewModel.stav.collectAsStateWithLifecycle()
    val logo by logoViewModel.stav.collectAsStateWithLifecycle()
    LaunchedEffect(stav.odejit) { if (stav.odejit) onZpet() }
    LaunchedEffect(logo.logoProVzor) { viewModel.nastavLogo(logo.logoProVzor) }
    // soubor se předá ViewModelu jen jako UmisteniFileKit; URI ani název se nikde neukládají ani nelogují
    val vyber = rememberFilePickerLauncher(
        type = FileKitType.Image,
        onError = { logoViewModel.vybrano(null) },
    ) { soubor -> logoViewModel.vybrano(soubor?.let(::UmisteniFileKit)) }
    val logoAkce = remember(logoViewModel, vyber) {
        LogoAkce(
            onVybrat = {
                logoViewModel.vybrat()
                vyber.launch()
            },
            onOdebrat = logoViewModel::odebrat,
            onPotvrdOdebrani = logoViewModel::potvrdOdebrani,
            onZrusOdebrani = logoViewModel::zrusOdebrani,
            onZkusitZnovu = logoViewModel::nacti,
            onPotvrdChybu = logoViewModel::potvrdChybu,
            onZavriVysledek = logoViewModel::zavriVysledek,
            onTmavost = logoViewModel::zmenTmavost,
            onUlozit = logoViewModel::uloz,
            onZpet = logoViewModel::pozadavekZpet,
            onZahodit = logoViewModel::zahodUpravy,
            onPokracovat = logoViewModel::zrusZahozeni,
        )
    }
    if (logo.vUprave) {
        ZachytZpet(aktivni = !logo.dialogZahodit, onZpet = logoViewModel::pozadavekZpet)
        LogoUpravaObsah(logo, stav.nahled, logoAkce)
        return
    }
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
    UctenkaTextyObsah(stav, akce, logo, logoAkce)
}
