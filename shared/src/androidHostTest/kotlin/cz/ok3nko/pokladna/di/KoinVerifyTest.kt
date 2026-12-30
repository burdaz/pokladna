package cz.ok3nko.pokladna.di

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazku
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.pozadi.StavPozadiPlatformy
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.zkouska.PrepinacZkousky
import cz.ok3nko.pokladna.zkouska.SouboryProdukce
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify
import kotlin.test.Test

/** Statická kontrola obou grafů (docs/27 kap. 4.1); typy z platformního modulu jako extraTypes. */
@OptIn(KoinExperimentalAPI::class)
class KoinVerifyTest {

    // Long = trzbaId (parametersOf); RelacePokladny a aplikační scope jsou v grafu (ModulyProstredi)
    private val platformniTypy = listOf(
        Context::class,
        Logovani::class,
        Logger::class,
        Long::class,
        ChipHistorie::class,
        kotlinx.coroutines.flow.StateFlow::class,
        kotlinx.coroutines.CoroutineScope::class,
        Set::class,
        Boolean::class,
        Function0::class,
        Function1::class,
        Function2::class,
        Function3::class,
        kotlin.coroutines.CoroutineContext::class,
        kotlinx.coroutines.CoroutineDispatcher::class,
        PlatformaPozadi::class,
        ZarizeniTrezor::class,
        Hodiny::class,
        StavPopredi::class,
        PlanovacPozadi::class,
        UlozisteKlicu::class,
        PrepinacZkousky::class,
        SouboryProdukce::class,
        StavPozadiPlatformy::class,
        SouboryExportu::class,
        PdfUctenky::class,
        TiskPlatformy::class,
        // dekodér loga účtenky dodává platformní modul (PokladnaDi.android/ios, docs/51 kap. 7.2)
        DekoderObrazku::class,
        // dodá Koin z CreationExtras při `koinViewModel` (ExportViewModel)
        SavedStateHandle::class,
    )

    @Test
    fun grafPovolenoJeUplny() {
        val vstupyGrafu = listOf(
            VstupyPojistky(true, ID_LADICI),
            VstupyPojistky(false, ID_PRODUKCE),
            // zkušební graf (docs/45 kap. 3.2)
            VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.ZKOUSKA),
        )
        for (vstupy in vstupyGrafu) {
            module { includes(modulyGrafu(OvereneProstredi.vyhodnot(vstupy))) }.verify(extraTypes = platformniTypy)
        }
    }

    @Test
    fun grafZablokovanoJeUplny() {
        // DuvodBlokace nejde z grafu: modulyGrafu ho předává ViewModelu přímo ze stavu (verify to nevidí)
        for (duvod in DuvodBlokace.entries) {
            module { includes(modulyGrafu(StavStartu.Zablokovano(duvod, "?"))) }
                .verify(extraTypes = platformniTypy + DuvodBlokace::class)
        }
    }
}
