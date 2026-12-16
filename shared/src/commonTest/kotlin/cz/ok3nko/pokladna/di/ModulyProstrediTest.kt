package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.PlanovacPopredi
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Graf Povoleno: úplnost platformních služeb (docs/32 kap. 8a.2, O-8a-4) a hradlo Zablokovano. */
class ModulyProstrediTest {

    private val ladici = VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI)
    private val produkce = VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE)

    private val falesneModuly = listOf(module { single<ZarizeniTrezor> { FalesnyTrezor } })

    @Test
    fun zablokovanoHradloNepustiPlatformuAniDodatecneModuly() {
        for (duvod in DuvodBlokace.entries) {
            val app = koinApplication {
                modules(platformniModulPovoleno(StavStartu.Zablokovano(duvod, "?"), falesnaPlatforma(), falesneModuly))
            }
            try {
                assertNull(app.koin.getOrNull<ZarizeniTrezor>(), "trezor: $duvod")
                assertNull(app.koin.getOrNull<PlatformaPozadi>(), "PlatformaPozadi: $duvod")
                assertNull(app.koin.getOrNull<UlozisteKlicu>(), "UlozisteKlicu: $duvod")
                assertNull(app.koin.getOrNull<Hodiny>(), "Hodiny: $duvod")
            } finally {
                app.close()
            }
        }
    }

    @Test
    fun grafPovolenoJeUplnyPriPlatforme() {
        for (vstupy in listOf(ladici, produkce)) {
            val overene = OvereneProstredi.vyhodnot(vstupy)
            val app = koinApplication {
                modules(modulyGrafu(overene) + platformniModulPovoleno(overene, falesnaPlatforma(), emptyList()))
            }
            try {
                assertNotNull(app.koin.get<RelacePokladny>())
                assertNotNull(app.koin.get<PlanovacOdesilani>())
                assertNotNull(app.koin.get<PlanovacPopredi>())
                assertNotNull(app.koin.get<ZarizeniTrezor>())
                assertNotNull(app.koin.get<Hodiny>())
                assertIs<StavRelace.Neotevreno>(app.koin.get<RelacePokladny>().stav.value)
            } finally {
                app.close()
            }
        }
    }

    @Test
    fun bezPlatformnihoModuluGrafSpadne() {
        for (vstupy in listOf(ladici, produkce)) {
            val app = koinApplication { modules(modulyGrafu(OvereneProstredi.vyhodnot(vstupy))) }
            try {
                assertFailsWith<Exception> { app.koin.get<RelacePokladny>() }
                assertFailsWith<Exception> { app.koin.get<PlanovacOdesilani>() }
            } finally {
                app.close()
            }
        }
    }

    @Test
    fun relaceBezIoPoVytvoreniAProdukceNaPlatformeBezPovoleniSeNeotevre() = runTest {
        val overene = OvereneProstredi.vyhodnot(produkce)
        val app = koinApplication {
            modules(modulyGrafu(overene) + platformniModulPovoleno(overene, falesnaPlatforma(false), emptyList()))
        }
        try {
            // lambdy platformy hází (bez I/O): NepovolenaDb se vrátí dřív, než se na ně sáhne
            val vysledek = app.koin.get<RelacePokladny>().otevri(Zalozeni.NEZAKLADAT)
            assertEquals(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"), vysledek)
        } finally {
            app.close()
        }
    }
}
