package cz.ok3nko.pokladna.di

import android.content.Context
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.CoroutineScope
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify
import kotlin.test.Test

/** Statická kontrola obou grafů (docs/27 kap. 4.1); typy z platformního modulu jako extraTypes. */
@OptIn(KoinExperimentalAPI::class)
class KoinVerifyTest {

    // RelacePokladny a aplikační scope dodává ModulyProstredi (graf Povoleno); Long = trzbaId (parametersOf)
    private val platformniTypy = listOf(
        Context::class,
        Logovani::class,
        Logger::class,
        RelacePokladny::class,
        CoroutineScope::class,
        Long::class,
    )

    @Test
    fun grafPovolenoJeUplny() {
        for (vstupy in listOf(VstupyPojistky(true, ID_LADICI), VstupyPojistky(false, ID_PRODUKCE))) {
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
