package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.di.FalesnyStavPopredi
import cz.ok3nko.pokladna.di.FalesnyTrezor
import cz.ok3nko.pokladna.di.PlatformaPozadi
import cz.ok3nko.pokladna.di.platformniModulPovoleno
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.test.runTest
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** docs/45 kap. 3.5, 4: co z přepínání zkoušky je ve kterém grafu. */
class GrafZkouskyTest {
    private val vyvoj = VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI)
    private val ostry = VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE)
    private val zkouska = VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.ZKOUSKA)

    private class NastavitelneHodiny(var ted: Long = 0) : Hodiny {
        override fun ted(): Long = ted
        override fun monotonicMs(): Long = 0
    }

    private val hodiny = NastavitelneHodiny()

    private fun <T> sGrafem(vstupy: VstupyPojistky, prepinac: PrepinacZkousky, test: (Koin) -> T): T {
        val stav = OvereneProstredi.vyhodnot(vstupy)
        val platforma = PlatformaPozadi(
            ulozisteDb = { error("bez I/O") },
            trezor = { FalesnyTrezor },
            hodiny = hodiny,
            stavPopredi = FalesnyStavPopredi,
            pozadi = PlanovacPozadiLog(null),
            verzeAplikace = { error("bez I/O") },
            produkcePovolena = false,
            prepinacZkousky = prepinac,
        )
        val app = koinApplication {
            modules(modulyGrafu(stav) + platformniModulPovoleno(stav, platforma, emptyList()))
        }
        return try {
            test(app.koin)
        } finally {
            app.close()
        }
    }

    @Test
    fun prepinacDavaGrafuJenPlatforma() {
        val ostryPrepinac = PrepinacZkouskyOstry(FakeOperaceZkousky())
        sGrafem(ostry, ostryPrepinac) { assertSame<PrepinacZkousky>(ostryPrepinac, it.get()) }
        for (vstupy in listOf(vyvoj, ostry, zkouska)) {
            sGrafem(vstupy, PrepinacNedostupny) { assertFalse(it.get<PrepinacZkousky>().dostupny) }
        }
    }

    /** iOS, vývoj a zkušební proces: nic se neotevře a kořen aplikace se nezavře za přechodovou obrazovku. */
    @Test
    fun nedostupnyPrepinacNicNeotevreAKorenNezavre() = runTest {
        assertEquals(VysledekOtevreni.NESPUSTENO, PrepinacNedostupny.otevri(nova = true, kontext = null))
        assertEquals(VysledekOtevreni.NESPUSTENO, PrepinacNedostupny.otevri(nova = false, kontext = null))
        assertEquals(StavZnacky.NENI, PrepinacNedostupny.znacka.value)
    }

    /** Konec zkoušky v ostrém grafu by ukončil ostrou pokladnu; připomínka by tam tvrdila, že prodej není ostrý. */
    @Test
    fun konecAPripominkuMaJenZkusebniGraf() {
        for (vstupy in listOf(vyvoj, ostry)) {
            sGrafem(vstupy, PrepinacNedostupny) {
                assertNull(it.getOrNull<KonecZkousky>())
                assertNull(it.getOrNull<PripominkaZkousky>())
            }
        }
        sGrafem(zkouska, PrepinacNedostupny) {
            // pruh, dialog i Activity musí mluvit o tomtéž konci
            assertSame(assertNotNull(it.getOrNull<KonecZkousky>()), it.get<KonecZkousky>())
            assertSame(assertNotNull(it.getOrNull<PripominkaZkousky>()), it.get<PripominkaZkousky>())
        }
    }

    /** „Každý další den“ = půlnoc v Praze, ne v UTC. */
    @Test
    fun denPripominkyMeniPrazskaPulnoc() {
        // 1. 7. 2026 22:00 UTC a 20. 12. 2026 23:00 UTC = půlnoc v Praze (SELČ, SEČ)
        for (pulnoc in listOf(1_782_943_200L, 1_797_807_600L)) {
            sGrafem(zkouska, PrepinacNedostupny) {
                val p = it.get<PripominkaZkousky>()
                hodiny.ted = pulnoc - 1
                p.potvrd()
                assertFalse(p.jeTreba(), "$pulnoc")
                hodiny.ted = pulnoc
                assertTrue(p.jeTreba(), "$pulnoc")
            }
        }
    }
}
