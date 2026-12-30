package cz.ok3nko.pokladna.prostredi

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.nastaveni.NastaveniViewModel
import cz.ok3nko.pokladna.ui.prostredi.ChybaProstrediViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tok startu (docs/27 kap. 2.4): vyhodnocení → logování → Koin; výjimky a minimální graf při blokaci.
 * Koin vždy izolovaně (koinApplication), nikdy startKoin; globální Kermit se po testu vrací.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProvedStartTest {

    private val udalosti = mutableListOf<String>()
    private val aplikace = mutableListOf<KoinApplication>()
    private lateinit var puvodniWritery: List<LogWriter>
    private lateinit var puvodniUroven: Severity

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        puvodniWritery = Logger.config.logWriterList
        puvodniUroven = Logger.config.minSeverity
    }

    @AfterTest
    fun tearDown() {
        aplikace.forEach { it.close() }
        Logger.setLogWriters(puvodniWritery)
        Logger.setMinSeverity(puvodniUroven)
        Dispatchers.resetMain()
    }

    private fun spust(
        vstupy: VstupyPojistky,
        initLogu: (Boolean, String) -> Logovani = { ladici, typ ->
            udalosti += "initLogu:$ladici:$typ"
            logovaniProTest(udalosti)
        },
    ): Pair<StavStartu, KoinApplication?> {
        var app: KoinApplication? = null
        val stav = provedStart(
            vstupy = vstupy,
            initLogu = initLogu,
            platformniModul = { stav, logovani ->
                udalosti += "platformniModul:${stav::class.simpleName}:${logovani != null}"
                module {
                    if (logovani != null) single { logovani }
                    // ZdrojJadra je jinak nad relací a aplikační scope dodává modul prostředí (platformní služby tu
                    // nejsou): skutečná vazba NastaveniProdejeJadro zůstává
                    single<ZdrojJadra> { FakeZdroj() }
                    single(NAZEV_SCOPE_APLIKACE) { CoroutineScope(SupervisorJob() + Dispatchers.Unconfined) }
                }
            },
            spustKoin = { moduly: List<Module> ->
                udalosti += "koin"
                app = koinApplication { modules(moduly) }.also { aplikace += it }
            },
        )
        return stav to app
    }

    private fun vydaniSInstalaci(instalace: InstalaceIos) =
        VstupyPojistky(false, ID_PRODUKCE, null, DruhProcesu.HLAVNI, instalace, zkouskaVGrafu = true)

    @Test
    fun radekStartuNeseInstalaci() {
        spust(vydaniSInstalaci(InstalaceIos.OBCHOD))
        assertTrue(
            "log:Info:Prostredi:start: binarka=release instalace=OBCHOD" in udalosti,
            udalosti.toString(),
        )
    }

    @Test
    fun povolenoPoradiVyhodnoceniLogKoin() {
        val (stav, app) = spust(VstupyPojistky(true, ID_LADICI))
        assertIs<StavStartu.Povoleno>(stav)
        val bezLogu = udalosti.filterNot { it.startsWith("log:") }
        assertEquals(listOf("initLogu:true:debug", "platformniModul:Povoleno:true", "koin"), bezLogu)
        // řádek startu i prostředí se zapíší před startem Koinu
        val iKoin = udalosti.indexOf("koin")
        val iStart = udalosti.indexOfFirst { it.startsWith("log:Info:Prostredi:start: binarka=debug") }
        val iProstredi = udalosti.indexOfFirst { it.contains("prostředí=playground") }
        assertTrue(iStart in 0 until iKoin, udalosti.toString())
        assertTrue(iProstredi in 0 until iKoin, udalosti.toString())
        val koin = assertNotNull(app).koin
        assertSame(stav.overene, koin.get<OvereneProstredi>())
        assertTrue(koin.get<SestaveniInfo>().jeLadici)
        assertSame(stav, koin.get<StavStartu>())
        assertEquals("playground", koin.get<Logovani>().prostredi)
        assertNotNull(koin.getOrNull<NastaveniViewModel>())
        assertNull(koin.getOrNull<ChybaProstrediViewModel>())
    }

    @Test
    fun ladiciBuildJenURadku1() {
        spust(VstupyPojistky(false, ID_PRODUKCE))
        assertEquals("initLogu:false:release", udalosti.first())
        udalosti.clear()
        spust(VstupyPojistky(true, ID_PRODUKCE))
        assertEquals("initLogu:false:debug", udalosti.first())
        udalosti.clear()
        spust(VstupyPojistky(false, ID_LADICI))
        assertEquals("initLogu:false:release", udalosti.first())
        udalosti.clear()
        spust(VstupyPojistky(null, ID_LADICI))
        assertEquals("initLogu:false:?", udalosti.first())
        udalosti.clear()
        spust(VstupyPojistky(true, ID_LADICI, "X"))
        assertEquals("initLogu:false:debug", udalosti.first())
    }

    @Test
    fun releaseZaznamenaProdukci() {
        val (stav, app) = spust(VstupyPojistky(false, ID_PRODUKCE))
        assertEquals(EetEnvironment.PRODUKCE, assertIs<StavStartu.Povoleno>(stav).overene.prostredi)
        val koin = assertNotNull(app).koin
        assertEquals("produkce", koin.get<Logovani>().prostredi)
        assertEquals(false, koin.get<SestaveniInfo>().jeLadici)
    }

    @Test
    fun vyjimkaLogovaniVPovolenoPropadneAKoinNebezi() {
        assertFailsWith<IllegalStateException> {
            spust(VstupyPojistky(true, ID_LADICI), initLogu = { _, _ -> error("init logu") })
        }
        assertTrue("koin" !in udalosti)
        assertTrue(udalosti.none { it.startsWith("platformniModul") })
    }

    @Test
    fun blokaceZapiseJedenRadekWarn() {
        val (stav, app) = spust(VstupyPojistky(true, ID_PRODUKCE))
        assertEquals(DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID, assertIs<StavStartu.Zablokovano>(stav).duvod)
        val warn = udalosti.filter { it.startsWith("log:Warn:Prostredi:") }
        assertEquals(
            listOf(
                "log:Warn:Prostredi:pojistka: ZABLOKOVANO kod=P5 binarka=debug id=cz.ok3nko.pokladna " +
                    "instalace=NEPOUZIVA_SE",
            ),
            warn,
        )
        // při blokaci se prostředí nezaznamená a start se nehlásí
        assertTrue(udalosti.none { it.contains("prostředí=") || it.contains("start: binarka") }, udalosti.toString())
        assertEquals("koin", udalosti.last())
        val koin = assertNotNull(app).koin
        assertNull(koin.get<Logovani>().prostredi)
        assertNotNull(koin.getOrNull<ChybaProstrediViewModel>())
    }

    @Test
    fun vyjimkaLogovaniPriBlokaciSeSpolkneAKermitSeZtlumi() {
        Logger.setLogWriters(ZachytLogu(udalosti))
        Logger.setMinSeverity(Severity.Verbose)
        val (stav, app) = spust(VstupyPojistky(false, ID_LADICI), initLogu = { _, _ -> error("init logu") })
        assertIs<StavStartu.Zablokovano>(stav)
        assertTrue(Logger.config.logWriterList.isEmpty())
        assertEquals(Severity.Assert, Logger.config.minSeverity)
        assertEquals(listOf("platformniModul:Zablokovano:false", "koin"), udalosti)
        val koin = assertNotNull(app).koin
        assertNull(koin.getOrNull<Logovani>())
        val vm = assertNotNull(koin.getOrNull<ChybaProstrediViewModel>())
        assertEquals(false, vm.uiState.value.sdileniDostupne)
        assertEquals("P6", vm.uiState.value.kod)
    }

    @Test
    fun errorLogovaniPriBlokaciSeSpolkneAKermitSeZtlumi() {
        Logger.setLogWriters(ZachytLogu(udalosti))
        Logger.setMinSeverity(Severity.Verbose)
        val (stav, app) = spust(VstupyPojistky(true, ID_PRODUKCE), initLogu = { _, _ -> throw NotImplementedError() })
        assertEquals(DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID, assertIs<StavStartu.Zablokovano>(stav).duvod)
        assertTrue(Logger.config.logWriterList.isEmpty())
        assertEquals(Severity.Assert, Logger.config.minSeverity)
        assertEquals(listOf("platformniModul:Zablokovano:false", "koin"), udalosti)
        val koin = assertNotNull(app).koin
        assertNull(koin.getOrNull<Logovani>())
        assertNull(koin.getOrNull<OvereneProstredi>())
        assertNull(koin.getOrNull<NastaveniViewModel>())
        assertEquals("P5", assertNotNull(koin.getOrNull<ChybaProstrediViewModel>()).uiState.value.kod)
    }

    @Test
    fun zruseniPriBlokaciPropadneAKoinNebezi() {
        assertFailsWith<CancellationException> {
            spust(VstupyPojistky(true, ID_PRODUKCE), initLogu = { _, _ -> throw CancellationException("zrušeno") })
        }
        assertTrue("koin" !in udalosti)
    }

    @Test
    fun errorLogovaniVPovolenoPropadne() {
        assertFailsWith<NotImplementedError> {
            spust(VstupyPojistky(true, ID_LADICI), initLogu = { _, _ -> throw NotImplementedError() })
        }
        assertTrue("koin" !in udalosti)
    }

    @Test
    fun kazdyDuvodBlokaceVedeNaMinimalniGraf() {
        val vstupy = mapOf(
            DuvodBlokace.CHYBA_CTENI to VstupyPojistky(true, ID_LADICI, "SecurityException"),
            DuvodBlokace.TYP_NEZJISTEN to VstupyPojistky(null, ID_PRODUKCE),
            DuvodBlokace.ID_NEZJISTENO to VstupyPojistky(false, null),
            DuvodBlokace.CIZI_ID to VstupyPojistky(true, "cz.ok3nko.pokladna.shared.test"),
            DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID to VstupyPojistky(true, ID_PRODUKCE),
            DuvodBlokace.VYDANI_BINARKA_LADICI_ID to VstupyPojistky(false, ID_LADICI),
            DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE to
                VstupyPojistky(true, ID_LADICI, druhProcesu = DruhProcesu.ZKOUSKA),
            DuvodBlokace.JINY_PROCES to VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.JINY),
            DuvodBlokace.PRODUKCE_NA_SIMULATORU to vydaniSInstalaci(InstalaceIos.SIMULATOR),
            DuvodBlokace.PRODUKCE_NA_MACU to vydaniSInstalaci(InstalaceIos.MAC),
            DuvodBlokace.VYVOJOVA_INSTALACE to vydaniSInstalaci(InstalaceIos.VYVOJOVA),
            DuvodBlokace.INSTALACE_NEZJISTENA to vydaniSInstalaci(InstalaceIos.NEZJISTENO),
        )
        assertEquals(DuvodBlokace.entries.toSet(), vstupy.keys)
        for ((duvod, v) in vstupy) {
            val (stav, app) = spust(v)
            assertEquals(duvod, assertIs<StavStartu.Zablokovano>(stav).duvod)
            val koin = assertNotNull(app).koin
            assertNull(koin.getOrNull<OvereneProstredi>(), "$duvod")
            assertNull(koin.getOrNull<SestaveniInfo>(), "$duvod")
            assertNull(koin.getOrNull<NastaveniViewModel>(), "$duvod")
            assertSame(stav, koin.get<StavStartu>())
            assertEquals(duvod.kod, assertNotNull(koin.getOrNull<ChybaProstrediViewModel>()).uiState.value.kod)
        }
    }

    @Test
    fun modulyGrafuZablokovanoNeobsahujiPlnyGraf() {
        val app = koinApplication {
            modules(modulyGrafu(StavStartu.Zablokovano(DuvodBlokace.CIZI_ID, "?")))
        }.also { aplikace += it }
        assertNull(app.koin.getOrNull<NastaveniViewModel>())
        assertNull(app.koin.getOrNull<SestaveniInfo>())
        assertNull(app.koin.getOrNull<OvereneProstredi>())
    }

    @Test
    fun vyjimkaKoinuVPovolenoPropadne() {
        assertFailsWith<IllegalStateException> {
            provedStart(
                vstupy = VstupyPojistky(true, ID_LADICI),
                initLogu = { _, _ -> logovaniProTest(udalosti) },
                platformniModul = { _, _ -> module { } },
                spustKoin = { error("koin") },
            )
        }
    }

    @Test
    fun vyjimkaKoinuPriBlokaciPropadneAPredanyGrafJeMinimalni() {
        var predaneModuly: List<Module> = emptyList()
        assertFailsWith<IllegalStateException> {
            provedStart(
                vstupy = VstupyPojistky(true, ID_PRODUKCE),
                initLogu = { _, _ -> logovaniProTest(udalosti) },
                platformniModul = { _, _ -> module { } },
                spustKoin = { moduly ->
                    predaneModuly = moduly
                    error("koin")
                },
            )
        }
        val app = koinApplication { modules(predaneModuly) }.also { aplikace += it }
        assertNull(app.koin.getOrNull<OvereneProstredi>())
        assertNull(app.koin.getOrNull<NastaveniViewModel>())
        assertNotNull(app.koin.getOrNull<ChybaProstrediViewModel>())
    }

    @Test
    fun blokacePoradiInitWarnModulKoin() {
        spust(VstupyPojistky(false, ID_LADICI))
        val poradi = udalosti.map {
            when {
                it.startsWith("initLogu") -> "init"
                it.startsWith("log:Warn") -> "warn"
                it.startsWith("platformniModul") -> "modul"
                it == "koin" -> "koin"
                else -> "jine:$it"
            }
        }
        assertEquals(listOf("init", "warn", "modul", "koin"), poradi)
    }

    @Test
    fun cizieIdSInjekciSeVLoguNeobjevi() {
        spust(VstupyPojistky(true, "x\npojistka: Povoleno"))
        val warn = udalosti.filter { it.startsWith("log:Warn:") }
        assertEquals(1, warn.size)
        // značka v hranatých závorkách – „<…>“ by redakce logu (core) nahradila „<xml odstraněno>“
        assertTrue(
            warn.single().startsWith(
                "log:Warn:Prostredi:pojistka: ZABLOKOVANO kod=P4 binarka=debug id=[neplatne, delka 20]",
            ),
            warn.single(),
        )
        assertTrue(!warn.single().contains("Povoleno"), warn.single())
        assertTrue(!warn.single().contains('\n'), warn.single())
    }
}
