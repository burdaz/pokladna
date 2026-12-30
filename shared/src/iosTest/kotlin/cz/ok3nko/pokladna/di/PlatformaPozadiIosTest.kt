package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.PlanovacBgTask
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.InstalaceIos
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Pojistka PRODUKCE na iOS (docs/52 kap. 6.1, B3; slib docs/32 ř. 780): od PR A je trezor iOS skutečný
 * (`produkcni = true`), takže PRODUKCI drží zavřenou jen `produkcePovolena = false` skutečné platformy – relace
 * vydané aplikace (PRODUKCE) DB neotevře (`NepovolenaDb`) a nesáhne na úložiště.
 */
class PlatformaPozadiIosTest {
    private fun vydanaZObchodu() =
        VstupyPojistky(false, ID_PRODUKCE, null, DruhProcesu.HLAVNI, InstalaceIos.OBCHOD, zkouskaVGrafu = true)

    /** Zkouška je zapnutá nezávisle na PRODUKCI (docs/56 Q6 A); bez továrny grafu se nenabízí. */
    @Test
    fun zkouskaSeNaIosNabizi() {
        assertTrue(ZKOUSKA_POVOLENA_IOS)
        val p = platformaPozadi(zkusebniBeh = { null })
        assertTrue(p.prepinacZkousky.dostupny)
        assertNotNull(p.behZkousky)
        assertFalse(p.produkcePovolena)
        val bez = platformaPozadi()
        assertSame(PrepinacNedostupny, bez.prepinacZkousky)
        assertNull(bez.behZkousky)
    }

    @Test
    fun produkceNaIosNeniPovolena() {
        val p = platformaPozadi()
        assertFalse(p.produkcePovolena, "PRODUKCI na iOS povolí až PR C (BZ-16)")
        assertTrue(p.trezor().produkcni, "skutečný trezor v Keychainu")
    }

    @Test
    fun relaceProdukceSeNaIosNeotevre() = runTest {
        val overene = OvereneProstredi.vyhodnot(vydanaZObchodu())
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

    /**
     * PRODUKCE se nezačne otevírat vůbec: skutečné vstupy platformy obalené počítadlem – úložiště DB, sonda ani
     * verze aplikace (čte se až uvnitř otevření) se nezavolají, i když se otevření zkusí opakovaně a se založením.
     */
    @Test
    fun produkceNesahaNaUlozisteANaSondu() = runTest {
        val p = platformaPozadi()
        var uloziste = 0
        var sonda = 0
        var verze = 0
        val obalena = PlatformaPozadi(
            ulozisteDb = {
                uloziste++
                p.ulozisteDb()
            },
            trezor = p.trezor,
            hodiny = p.hodiny,
            stavPopredi = p.stavPopredi,
            pozadi = p.pozadi,
            verzeAplikace = {
                verze++
                p.verzeAplikace()
            },
            produkcePovolena = p.produkcePovolena,
            prepinacZkousky = p.prepinacZkousky,
            chranenaDataDostupna = {
                sonda++
                p.chranenaDataDostupna()
            },
        )
        val overene = OvereneProstredi.vyhodnot(vydanaZObchodu())
        val app = koinApplication {
            modules(modulyGrafu(overene) + platformniModulPovoleno(overene, obalena, emptyList()))
        }
        try {
            val relace = app.koin.get<RelacePokladny>()
            for (z in listOf(Zalozeni.NEZAKLADAT, Zalozeni.ZALOZIT, Zalozeni.NEZAKLADAT)) {
                assertEquals(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"), relace.otevri(z), "$z")
            }
            assertEquals(0, uloziste, "úložiště DB PRODUKCE")
            assertEquals(0, sonda, "sonda")
            assertEquals(0, verze, "otevření nezačalo")
        } finally {
            app.close()
        }
    }

    /** E8: plánovač pozadí smí plánovat jen PLNY DB, kterou platforma smí otevřít (PRODUKCE na iOS zatím ne). */
    @Test
    fun planovacPozadiPlanujeJenPovolenouDb() {
        val pg = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)
        val prod = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)
        val jenOverit = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)
        assertEquals(emptySet(), (platformaPozadi().pozadi as PlanovacBgTask).povolene)
        assertEquals(setOf(EetEnvironment.PLAYGROUND), (platformaPozadi(setOf(pg)).pozadi as PlanovacBgTask).povolene)
        assertEquals(emptySet(), (platformaPozadi(setOf(prod)).pozadi as PlanovacBgTask).povolene, "release")
        assertEquals(emptySet(), (platformaPozadi(setOf(jenOverit)).pozadi as PlanovacBgTask).povolene)
    }

    @Test
    fun stavPopredinaStartuNeniPopredi() {
        assertEquals(Popredi(viditelne = false, odemceno = false), platformaPozadi().stavPopredi.stav.value)
    }

    /** Sonda chráněných dat je zapojená (ne výchozí `{ null }` Androidu): na simulátoru je čitelná. */
    @Test
    fun sondaJeZapojena() {
        assertEquals(true, platformaPozadi().chranenaDataDostupna())
    }
}
