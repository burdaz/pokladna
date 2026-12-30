package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.PlanovacPopredi
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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

    /**
     * Koin drží vytvořené `single` v objektu `Module`: tentýž modul ve dvou grafech jednoho procesu (zkouška na iPhonu)
     * by zapsal zkušební prodej do ostré evidence. Každé složení proto musí mít vlastní moduly.
     */
    @Test
    fun kazdyGrafMaVlastniModuly() {
        val zkouska = VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.ZKOUSKA)
        val stavy = listOf(ladici, produkce, zkouska).map(OvereneProstredi::vyhodnot)
        for (prvni in stavy) {
            for (druhy in stavy) {
                val moduly = modulyGrafu(prvni)
                val spolecne = modulyGrafu(druhy).count { m -> moduly.any { it === m } }
                assertEquals(0, spolecne, "$prvni, $druhy")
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
                // služby, které si lambda otevření bere až při otevření (chybějící = tiché vypnutí evidence)
                assertNotNull(app.koin.get<UlozisteKlicu>())
                assertNotNull(app.koin.get<StavPopredi>())
                assertNotNull(app.koin.get<PlanovacPozadi>())
                assertNotNull(app.koin.get<PlatformaPozadi>())
                assertNotNull(app.koin.get<RelaceDb>())
                assertIs<StavRelace.Neotevreno>(app.koin.get<RelacePokladny>().stav.value)
            } finally {
                app.close()
            }
        }
    }

    /**
     * Zapojení startu: `spustPlanovani` → první viditelnost → `RelaceDb.znovuOtevrit` → lambda otevření. Platforma
     * bez I/O (`ulozisteDb` hází), takže otevření skončí `Chyba(NeocekavanaChyba)` – důkaz, že se o otevření pokusilo.
     * Před první viditelností se nic neotevírá (start procesu bez UI DB nezakládá).
     */
    @Test
    fun startPlanovaniOtevreDbAzPriPrvnimPopredi() = runTest {
        val overene = OvereneProstredi.vyhodnot(ladici)
        val popredi = MutableStateFlow(Popredi(viditelne = false, odemceno = false))
        val stavPopredi = object : StavPopredi {
            override val stav: StateFlow<Popredi> = popredi
        }
        val platforma = falesnaPlatforma(stavPopredi = stavPopredi)
        val app = koinApplication {
            modules(modulyGrafu(overene) + platformniModulPovoleno(overene, platforma, emptyList()))
        }
        try {
            spustPlanovani(app.koin)
            val relace = app.koin.get<RelacePokladny>()
            withContext(Dispatchers.Default) { delay(CEKANI_BEZ_POPREDI) }
            assertIs<StavRelace.Neotevreno>(relace.stav.value)

            popredi.value = Popredi(viditelne = true, odemceno = true)
            val vysledek = withContext(Dispatchers.Default) {
                withTimeout(LIMIT_OTEVRENI) { relace.stav.first { it is StavRelace.Chyba } }
            }
            assertIs<OtevreniVysledek.NeocekavanaChyba>(assertIs<StavRelace.Chyba>(vysledek).vysledek)
        } finally {
            app.close()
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

    private companion object {
        val CEKANI_BEZ_POPREDI = 200.milliseconds
        val LIMIT_OTEVRENI = 5.seconds
    }
}
