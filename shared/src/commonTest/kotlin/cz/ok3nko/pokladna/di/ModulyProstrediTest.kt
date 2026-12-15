package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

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

    private val platformaDb = PlatformaDb({ error("bez I/O") }, { error("bez I/O") })

    private object FalesnyTrezor : ZarizeniTrezor {
        override fun znackaInstalace(prostredi: EetEnvironment) = Trezor.Chybi
        override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String) = false
        override val podporujeStavRady = false
        override fun stavyRady(prostredi: EetEnvironment) = Trezor.Nalezeno(emptyList<StavRady>())
        override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady) = false
        override fun casFs(prostredi: EetEnvironment) = Trezor.Chybi
        override fun ulozCasFs(prostredi: EetEnvironment, cas: Long) = false
        override fun existujeAlias(alias: String, instalace: String) = Trezor.Nalezeno(false)
    }

    private val falesneModuly = listOf(module { single<ZarizeniTrezor> { FalesnyTrezor } })

    @Test
    fun zablokovanoHradloNepustiPlatformuAniDodatecneModuly() {
        for (duvod in DuvodBlokace.entries) {
            val app = koinApplication {
                modules(platformniModulPovoleno(StavStartu.Zablokovano(duvod, "?"), platformaDb, falesneModuly))
            }
            try {
                assertNull(app.koin.getOrNull<ZarizeniTrezor>(), "trezor: $duvod")
                assertNull(app.koin.getOrNull<PlatformaDb>(), "PlatformaDb: $duvod")
                assertNull(app.koin.getOrNull<UlozisteKlicu>(), "UlozisteKlicu: $duvod")
            } finally {
                app.close()
            }
        }
    }

    @Test
    fun povolenoHradloPustiPlatformuIDodatecneModuly() {
        val app = koinApplication {
            modules(platformniModulPovoleno(OvereneProstredi.vyhodnot(ladici), platformaDb, falesneModuly))
        }
        try {
            assertNotNull(app.koin.getOrNull<ZarizeniTrezor>())
            assertNotNull(app.koin.getOrNull<PlatformaDb>())
            assertNotNull(app.koin.getOrNull<UlozisteKlicu>())
        } finally {
            app.close()
        }
    }

    @Test
    fun guardOtevreniVraciExistujiciJenVeStavuOtevreno() {
        // pozitivní větev (Otevreno → existující Ok) vyžaduje skutečné PokladnaCore (interní konstruktor, DB);
        // pokrývá ji zkouška na zařízení. Zde: ostatní stavy guard nepustí.
        assertNull(existujiciOk(StavRelace.Neotevreno))
        assertNull(existujiciOk(StavRelace.Otevira))
        assertNull(existujiciOk(StavRelace.Chyba(OtevreniVysledek.NeocekavanaChyba("x"))))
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
