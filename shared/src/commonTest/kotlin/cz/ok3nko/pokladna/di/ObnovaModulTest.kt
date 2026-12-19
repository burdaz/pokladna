package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.obnova.FakeObnovaPristup
import cz.ok3nko.pokladna.obnova.ObnovaPristup
import cz.ok3nko.pokladna.obnova.SpravceObnovy
import cz.ok3nko.pokladna.obnova.StavObnovy
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

/** Zapojení obnovy ve Koin grafu Povoleno (docs/43 kap. 6.3, Z3c): jeden správce na proces nad `RelaceDb`. */
class ObnovaModulTest {
    private val overene = OvereneProstredi.vyhodnot(VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI))

    @Test
    fun spravceObnovyJeJedenNaProcesAZacinaVKlidu() {
        val app = koinApplication {
            modules(
                modulyGrafu(overene) +
                    platformniModulPovoleno(overene, falesnaPlatforma(), emptyList()) +
                    module {
                        single<SouboryExportu> { FakeSouboryExportu() }
                        // `ObnovaZalohy` potřebuje skutečné úložiště; zde stačí falešný přístup
                        single<ObnovaPristup> { FakeObnovaPristup() }
                    },
            )
        }
        try {
            val spravce = app.koin.get<SpravceObnovy>()
            assertSame(spravce, app.koin.get<SpravceObnovy>())
            assertEquals(StavObnovy.Klid, spravce.stav.value)
            assertNotNull(app.koin.get<RelaceDb>())
        } finally {
            app.close()
        }
    }
}
