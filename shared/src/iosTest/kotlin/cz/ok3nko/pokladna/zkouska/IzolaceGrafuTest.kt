@file:OptIn(KoinInternalApi::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import cz.ok3nko.pokladna.certifikat.ZkusebniSpravaKlicu
import cz.ok3nko.pokladna.core.db.stejneUloziste
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.di.FabrikaEet
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.di.PlatformaPozadi
import cz.ok3nko.pokladna.di.platformaPozadi
import cz.ok3nko.pokladna.di.platformaPozadiZkousky
import cz.ok3nko.pokladna.di.platformniModulPovoleno
import cz.ok3nko.pokladna.di.zakladniModulIos
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.obnova.DokonceniNaPozadi
import cz.ok3nko.pokladna.obnova.ObnovaPristup
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.core.Koin
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.definition.BeanDefinition
import org.koin.core.definition.Kind
import org.koin.core.logger.Level
import org.koin.core.logger.Logger
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.reflect.KClass
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * docs/56 kap. 3.1, 3.3: zkušební graf vedle ostrého. Globální Koin je „jedovatý“: má jen stav ostrého startu a značku
 * a hlásí každý dotaz, i ten, který nic nenajde (`getOrNull` by jinak prošel tiše). Kontext Compose hlídá
 * `IzolovanyKontextKoinuTest`.
 */
class IzolaceGrafuTest {
    private class IdGrafu(val id: String)

    /** Dotazy na globální Koin (Koin je loguje na úrovni DEBUG). */
    private class DotazyKoinu : Logger(Level.DEBUG) {
        val dotazy = Zaznamy<String>()

        override fun display(level: Level, msg: String) = dotazy.pridej(msg)
    }

    private val domov = TestovaciDomov()
    private val globalni = DotazyKoinu()

    @BeforeTest
    fun start() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        startKoin {
            logger(globalni)
            modules(
                module {
                    single<StavStartu> { stavHlavni() }
                    single { IdGrafu("ostry") }
                },
            )
        }
        globalni.dotazy.vymaz()
    }

    @AfterTest
    fun konec() {
        stopKoin()
        Dispatchers.resetMain()
        domov.smaz()
    }

    private fun Koin.definice(): List<BeanDefinition<*>> =
        instanceRegistry.instances.values.map { it.beanDefinition }.distinct()

    private fun Koin.vyres(d: BeanDefinition<*>): Any = get(d.primaryType, d.qualifier) {
        // parametry tras obrazovek; ViewModel si vezme podle typu
        parametersOf(1L, "2600000001", ChipHistorie.entries.first(), 2026, true, SavedStateHandle())
    }

    /** Vyřeší všechno, co graf zkoušky umí; vrátí ViewModely všech obrazovek (zavře je konec běhu). */
    private fun ZkusebniBeh.vyresVse(): List<ViewModel> =
        koin.definice().map { koin.vyres(it) }.filterIsInstance<ViewModel>()
            .onEachIndexed { i, v -> vlastnikVm.viewModelStore.put("$i", v) }

    @Test
    fun celyZkusebniGrafSeVyresiBezGlobalnihoKoinu() {
        val beh = assertNotNull(novyZkusebniBeh())
        try {
            beh.start()
            val viewModely = beh.vyresVse()
            assertTrue(viewModely.any { it is KonecZkouskyViewModel })
            assertTrue(viewModely.size > MIN_VIEWMODELU, "nalezeno ${viewModely.size}")
            assertEquals(Provoz.ZKUSEBNI, assertIs<StavStartu.Povoleno>(beh.koin.get<StavStartu>()).overene.provoz)
            assertNull(beh.koin.getOrNull<IdGrafu>(), "služba ostrého grafu ve zkoušce není")
        } finally {
            vRealnemCase { beh.zavriEvidenci() }
            beh.zavriGraf()
        }
        assertEquals(emptyList(), globalni.dotazy.vse(), "dotazy na ostrý graf")
    }

    /** Protikus: dotaz na globální Koin by se poznal, i když nic nenajde. */
    @Test
    fun dotazNaGlobalniKoinSePozna() {
        val koin = org.koin.mp.KoinPlatform.getKoin()
        assertEquals("ostry", koin.get<IdGrafu>().id)
        assertTrue(globalni.dotazy.vse().isNotEmpty())
        globalni.dotazy.vymaz()
        assertNull(koin.getOrNull<RelaceDb>())
        assertTrue(globalni.dotazy.vse().isNotEmpty())
    }

    /** Ostrý graf a zkouška sestavená jeho vlastní platformou, tedy se skutečně předanými sdílenými objekty. */
    private fun sObemaGrafy(blok: (ostry: Koin, zkusebni: Koin) -> Unit) {
        val stav = assertIs<StavStartu.Povoleno>(stavHlavni())
        val platforma = platformaPozadi(stav.overene.povoleneDb()) { sdilene ->
            novyZkusebniBeh(platforma = platformaPozadiZkousky(sdilene))
        }
        val ostry = koinApplication {
            modules(
                modulyGrafu(stav) + zakladniModulIos(null) +
                    platformniModulPovoleno(stav, platforma, dodatecneModuly()),
            )
        }
        val behZkousky = ostry.koin.get<BehZkousky>()
        try {
            vRealnemCase {
                val p = assertIs<PrepinacZkouskyOstry>(ostry.koin.get<PrepinacZkousky>())
                assertEquals(VysledekOtevreni.OTEVRENA, p.otevri(nova = true, kontext = null))
            }
            blok(ostry.koin, assertNotNull(behZkousky.beh.value).koin)
        } finally {
            vRealnemCase { ostry.koin.get<PrepinacZkousky>().potvrdNavrat() }
            ostry.koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE).cancel()
            ostry.close()
        }
    }

    /**
     * Výčet sdílených objektů: porovnají se **všechny** služby, které mají oba grafy, takže nová sdílená služba test
     * shodí. `DokonceniNaPozadiIos` je bezstavový `object` (systémová úloha na dokončení zápisu souboru).
     */
    @Test
    fun grafySdiliJenHodinyAStavPopredi() = sObemaGrafy { ostry, zkusebni ->
        val sluzby = { k: Koin -> k.definice().filter { it.kind == Kind.Singleton } }
        val veZkousce = sluzby(zkusebni).associateBy { it.primaryType to it.qualifier }
        val spolecne = sluzby(ostry).filter { (it.primaryType to it.qualifier) in veZkousce }
        val sdilene = spolecne
            .filter { d -> ostry.vyres(d) === zkusebni.vyres(veZkousce.getValue(d.primaryType to d.qualifier)) }
            .map { it.primaryType }
            .toSet()
        assertEquals(setOf<KClass<*>>(Hodiny::class, StavPopredi::class, DokonceniNaPozadi::class), sdilene)

        // porovnání mělo co porovnávat
        val nesdilene = spolecne.map { it.primaryType }.toSet() - sdilene
        val povinne = setOf(
            RelaceDb::class, CoroutineScope::class, FabrikaEet::class, SpravaKlicu::class, ZarizeniTrezor::class,
            PlanovacPozadi::class, ObnovaPristup::class, PlatformaPozadi::class, PrepinacZkousky::class,
        )
        assertEquals(emptySet(), povinne - nesdilene)
    }

    /** Obě evidence otevřené, prodej stejnou cestou jako obrazovka Prodej (`ZdrojJadra` z grafu zkoušky). */
    @Test
    fun prodejVeZkousceNejdeDoOstreEvidence() = vRealnemCase {
        val graf = OstryGrafIos()
        try {
            val ostra = graf.otevri()
            // ostrá obrazovka už svou službu použila, jako při skutečném vstupu do zkoušky
            assertSame(ostra.zdravi, graf.koin.jadro().zdravi)
            val beh = graf.zacniZkousku()
            val zkouska = beh.cekejNaJadro()
            assertIs<ProdejVysledek.Ok<*>>(beh.koin.jadro().prodej.prodejHotove(KAVA, CENA_KAVY))
            assertEquals(0 to 1, ostra.pocetTrzeb() to zkouska.pocetTrzeb(), "tržby v ostré a zkušební evidenci")
        } finally {
            graf.zavri()
        }
    }

    private suspend fun Koin.jadro(): Jadro {
        val stav = get<ZdrojJadra>().stav
        cekejAz("otevřené jádro v grafu") { stav.value is StavJadra.Otevreno }
        return assertIs<StavJadra.Otevreno>(stav.value).jadro
    }

    /** Zavření zkušebního grafu nesmí zahodit služby ostrého: rozpracovaný prodej by přišel o stav. */
    @Test
    fun konecZkouskyNechaSluzbyOstrehoGrafu() = vRealnemCase {
        val graf = OstryGrafIos()
        try {
            val definice = graf.koin.definice().filter { it.kind == Kind.Singleton }
            val pred = definice.map { graf.koin.vyres(it) }
            val beh = graf.zacniZkousku()
            beh.vyresVse()
            graf.ukonciZkousku()
            graf.cekejNaUvolneni(beh)
            val vymenene = definice.filterIndexed { i, d -> graf.koin.vyres(d) !== pred[i] }
            assertEquals(emptyList(), vymenene.map { it.primaryType })
        } finally {
            graf.zavri()
        }
    }

    @Test
    fun rizeniZkouskyMaJenOstryGrafAKonecJenZkusebni() = sObemaGrafy { ostry, zkusebni ->
        assertNull(zkusebni.getOrNull<BehZkousky>())
        assertSame(PrepinacNedostupny, zkusebni.get<PrepinacZkousky>())
        assertNull(ostry.getOrNull<KonecZkousky>())
        assertSame(ZkusebniSpravaKlicu, zkusebni.get<SpravaKlicu>())
        assertNotSame(ostry.get<RelaceDb>(), zkusebni.get<RelaceDb>())
        val uloziste = { k: Koin -> k.get<PlatformaPozadi>().ulozisteDb() }
        assertTrue(!uloziste(ostry).stejneUloziste(uloziste(zkusebni)))
    }

    private companion object {
        /** Obrazovek je přes dvacet; menší počet = výčet definic nefunguje. */
        const val MIN_VIEWMODELU = 20
    }
}
