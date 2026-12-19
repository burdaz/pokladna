package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.certifikat.SpravaKlicuPlatforma
import cz.ok3nko.pokladna.certifikat.ZkusebniSpravaKlicu
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.jadro.SestavovacQr
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Dva grafy podle provozu (docs/45 kap. 3.2, 4): zkušební nemá klíče, továrnu na odesílač ani úložiště klíčů,
 * vývoj a ostrý provoz je mají; QR vybírá graf.
 */
class GrafyProvozuTest {
    private val vyvoj = VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI)
    private val ostry = VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE)
    private val zkouska = VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.ZKOUSKA)

    private fun <T> sGrafem(vstupy: VstupyPojistky, test: (Koin) -> T): T {
        val stav = OvereneProstredi.vyhodnot(vstupy)
        val app = koinApplication {
            modules(modulyGrafu(stav) + platformniModulPovoleno(stav, falesnaPlatforma(false), emptyList()))
        }
        return try {
            test(app.koin)
        } finally {
            app.close()
        }
    }

    @Test
    fun zkusebniGrafNemaUlozisteKlicuAZakazujeOdesilani() = sGrafem(zkouska) { koin ->
        assertNull(koin.getOrNull<UlozisteKlicu>())
        assertSame(ZkusebniSpravaKlicu, koin.get<SpravaKlicu>())
        val eet = koin.get<FabrikaEet>().vytvor(koin.get<PlanovacOdesilani>(), 7)
        for (prostredi in EetEnvironment.entries) {
            assertFailsWith<IllegalArgumentException> { eet.odesilace.vytvor(prostredi) }
            assertFailsWith<IllegalArgumentException> { eet.klice.podepisovac(prostredi, "a", ByteArray(1)) }
        }
        assertEquals(7, eet.verzeAplikace)
        assertSame(SESTAVOVAC_QR_UKAZKA, koin.get<SestavovacQr>())
        assertTrue(koin.get<PlanovacPozadi>() is PlanovacPozadiLog, "zkouška nemá práci na pozadí")
    }

    @Test
    fun ostryAVyvojovyGrafMajiKliceAUlozisteKlicu() {
        for (vstupy in listOf(vyvoj, ostry)) {
            sGrafem(vstupy) { koin ->
                assertNotNull(koin.getOrNull<UlozisteKlicu>())
                assertIs<SpravaKlicuPlatforma>(koin.get<SpravaKlicu>())
                assertNotNull(koin.get<FabrikaEet>())
                assertSame(SESTAVOVAC_QR_SKUTECNY, koin.get<SestavovacQr>())
            }
        }
    }

    @Test
    fun zkusebniGrafOdmitaKazdyImportKlice() = sGrafem(zkouska) { koin ->
        val klice = koin.get<SpravaKlicu>()
        assertEquals(emptySet(), klice.zapsaneVTomtoBehu())
        assertEquals(false, klice.smaz(EetEnvironment.PLAYGROUND, "alias"))
    }

    @Test
    fun zablokovanoGrafNeobsahujeAniJedenZGrafu() {
        val stav = StavStartu.Zablokovano(cz.ok3nko.pokladna.prostredi.DuvodBlokace.JINY_PROCES, "release")
        val app = koinApplication { modules(modulyGrafu(stav)) }
        try {
            assertNull(app.koin.getOrNull<SpravaKlicu>())
            assertNull(app.koin.getOrNull<SestavovacQr>())
            assertNull(app.koin.getOrNull<FabrikaEet>())
        } finally {
            app.close()
        }
    }
}
