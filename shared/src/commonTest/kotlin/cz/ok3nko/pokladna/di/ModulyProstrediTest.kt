package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Dočasná relace (docs/32 kap. 8a.2): fail-closed bez platformních služeb, bez I/O. */
class ModulyProstrediTest {

    private val ladici = VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI)
    private val produkce = VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE)

    private suspend fun RelacePokladny.dokoncenyStav(): StavRelace =
        stav.first { it !is StavRelace.Neotevreno && it !is StavRelace.Otevira }

    private fun overBezPlatformy(vysledek: StavRelace) {
        val chyba = assertIs<StavRelace.Chyba>(vysledek)
        assertEquals(OtevreniVysledek.NeocekavanaChyba("BezPlatformy"), chyba.vysledek)
    }

    @Test
    fun bezPlatformnichSluzebJeChybaBezPlatformy() = runTest {
        for (vstupy in listOf(ladici, produkce)) {
            val app = koinApplication { modules(modulyGrafu(OvereneProstredi.vyhodnot(vstupy))) }
            try {
                overBezPlatformy(app.koin.get<RelacePokladny>().dokoncenyStav())
            } finally {
                app.close()
            }
        }
    }

    @Test
    fun vytvoreniSluzbyHodiVyjimkuJeChybaBezPlatformy() = runTest {
        val app = koinApplication {
            modules(
                modulyGrafu(OvereneProstredi.vyhodnot(ladici)) +
                    module { single<ZarizeniTrezor> { throw IllegalArgumentException("require(PLAYGROUND)") } },
            )
        }
        try {
            overBezPlatformy(app.koin.get<RelacePokladny>().dokoncenyStav())
        } finally {
            app.close()
        }
    }

    @Test
    fun vyslovneOtevriBezPlatformyVratiChybuBezIo() = runTest {
        val app = koinApplication { modules(modulyGrafu(OvereneProstredi.vyhodnot(ladici))) }
        try {
            val relace = app.koin.get<RelacePokladny>()
            assertEquals(OtevreniVysledek.NeocekavanaChyba("BezPlatformy"), relace.otevri(Zalozeni.ZALOZIT))
            overBezPlatformy(relace.stav.value)
        } finally {
            app.close()
        }
    }
}
