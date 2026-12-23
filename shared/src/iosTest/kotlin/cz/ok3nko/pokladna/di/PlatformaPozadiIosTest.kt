package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pojistka PRODUKCE na iOS (docs/52 kap. 6.1, B3; slib docs/32 ř. 780): od PR A je trezor iOS skutečný
 * (`produkcni = true`), takže PRODUKCI drží zavřenou jen `produkcePovolena = false` skutečné platformy – relace
 * vydané aplikace (PRODUKCE) DB neotevře (`NepovolenaDb`) a nesáhne na úložiště.
 */
class PlatformaPozadiIosTest {
    @Test
    fun produkceNaIosNeniPovolena() {
        val p = platformaPozadi()
        assertFalse(p.produkcePovolena, "PRODUKCI na iOS povolí až PR C (BZ-16)")
        assertTrue(p.trezor().produkcni, "skutečný trezor v Keychainu")
    }

    @Test
    fun relaceProdukceSeNaIosNeotevre() = runTest {
        val overene = OvereneProstredi.vyhodnot(VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE))
        val app = koinApplication {
            modules(modulyGrafu(overene) + platformniModulPovoleno(overene, platformaPozadi(), emptyList()))
        }
        try {
            assertTrue(app.koin.get<ZarizeniTrezor>().produkcni)
            val vysledek = app.koin.get<RelacePokladny>().otevri(Zalozeni.NEZAKLADAT)
            assertEquals(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"), vysledek)
        } finally {
            app.close()
        }
    }
}
