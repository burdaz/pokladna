package cz.ok3nko.pokladna.ui.navigation

import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.createGraph
import androidx.navigation.toRoute
import androidx.savedstate.SavedState
import androidx.savedstate.read
import androidx.savedstate.savedState
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.oaplikaci.DruhDokumentu
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.InstalaceIos
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import kotlin.enums.enumEntries
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Celý graf tras na iOS. Na rozdíl od Androidu tu Navigation neumí odvodit typ argumentu reflexí: chybějící typ
 * (např. enum bez `TYPY_TRAS`) shodí aplikaci hned po startu, už při sestavení grafu.
 */
class GrafTrasIosTest {
    private val ladici = VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI)
    private val zkouska =
        VstupyPojistky(false, ID_PRODUKCE, null, DruhProcesu.ZKOUSKA, InstalaceIos.OBCHOD, zkouskaVGrafu = true)

    private fun controller(
        vstupy: VstupyPojistky = ladici,
        stav: SavedState? = null,
        zkouskaDostupna: Boolean = true,
        umiTisk: Boolean = true,
    ) = NavHostController().apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        stav?.let(::restoreState)
        val sestaveni = SestaveniInfo((OvereneProstredi.vyhodnot(vstupy) as StavStartu.Povoleno).overene)
        graph = createGraph(
            startDestination = Start,
            builder = grafTras(this, sestaveni, zkouskaDostupna, umiTisk),
        )
    }

    private inline fun <reified T : Any> NavHostController.aktualni(): T = checkNotNull(currentBackStackEntry).toRoute()

    /** Každá trasa jednou; trasy s enumem navíc pro každou hodnotu. */
    private val vsechny: List<Any> = listOf(
        Start, Prodej, Potvrzeni(1), Potvrzeni(2, puvodniId = 1), Vratka, Storno(1), StavEet, Nastaveni, Certifikat,
        OAplikaci, Predvolby, Prodejce, NastaveniUctenky, QrPlatba("2610000001"), Historie(), HistorieDetail(1),
        Uctenka(1), Uzaverka, Uzaverky, DetailUzaverky(1, nova = true), Export(), Export(2026), SmazatRok(2026),
        ObnovaOtazka, Obnova(zKarty = true), Tiskarna, Diagnostika, VstupZkousky,
    ) + KrokOnboardingu.entries.flatMap { listOf(Onboarding(it), Onboarding(it, zpetPoDokonceni = true)) } +
        DruhDokumentu.entries.map(::Dokument) + ChipHistorie.entries.map(::Historie)

    @Test
    fun naKazdouTrasuJdeNavigovat() {
        val nav = controller()
        vsechny.forEach { nav.navigate(it) }
        // nová trasa v grafu bez řádku ve `vsechny` = doplnit ji sem
        assertEquals(vsechny.map { it::class }.toSet().size, nav.graph.count())
    }

    /** Skutečný iOS: bez tisku i bez zkoušky. */
    @Test
    fun grafBezTiskuAZkouskySeSestavi() {
        val trasy = vsechny.filter { it != Tiskarna }
        val nav = controller(zkouskaDostupna = false, umiTisk = false)
        trasy.forEach { nav.navigate(it) }
        assertEquals(trasy.map { it::class }.toSet().size, nav.graph.count())
    }

    @Test
    fun zkusebniGrafSeSestavi() {
        val trasy = vsechny.filter { trasaDostupna(it::class, zkusebni = true) }
        val nav = controller(zkouska)
        trasy.forEach { nav.navigate(it) }
        assertEquals(trasy.map { it::class }.toSet().size, nav.graph.count())
    }

    @Test
    fun enumProjdeTamIZpet() {
        val nav = controller()
        for (krok in KrokOnboardingu.entries) {
            for (zpet in listOf(false, true)) {
                nav.navigate(Onboarding(krok, zpet))
                assertEquals(Onboarding(krok, zpet), nav.aktualni<Onboarding>())
            }
        }
        for (chip in ChipHistorie.entries) {
            nav.navigate(Historie(chip))
            assertEquals(Historie(chip), nav.aktualni<Historie>())
        }
        for (druh in DruhDokumentu.entries) {
            nav.navigate(Dokument(druh))
            assertEquals(Dokument(druh), nav.aktualni<Dokument>())
        }
        // zpět přes položky, které už jsou v zásobníku
        nav.popBackStack()
        assertEquals(Dokument(DruhDokumentu.entries.first()), nav.aktualni<Dokument>())
        nav.popBackStack<Historie>(inclusive = false)
        assertEquals(Historie(ChipHistorie.entries.last()), nav.aktualni<Historie>())
        nav.popBackStack<Onboarding>(inclusive = false)
        assertEquals(Onboarding(KrokOnboardingu.OVERENI, zpetPoDokonceni = true), nav.aktualni<Onboarding>())
    }

    @Test
    fun zasobnikSeObnoviZUlozenehoStavu() {
        val puvodni = controller()
        puvodni.navigate(Onboarding(KrokOnboardingu.UDAJE, zpetPoDokonceni = true))
        puvodni.navigate(Historie(ChipHistorie.ODMITNUTO))
        puvodni.navigate(Dokument(DruhDokumentu.LICENCE))

        val nav = controller(stav = puvodni.saveState())
        assertEquals(Dokument(DruhDokumentu.LICENCE), nav.aktualni<Dokument>())
        nav.popBackStack()
        assertEquals(Historie(ChipHistorie.ODMITNUTO), nav.aktualni<Historie>())
        nav.popBackStack()
        assertEquals(Onboarding(KrokOnboardingu.UDAJE, zpetPoDokonceni = true), nav.aktualni<Onboarding>())
    }

    /** Stav uložený jinou verzí aplikace (přejmenované konstanty): obnova nespadne a dá výchozí hodnoty. */
    @Test
    fun neznamaHodnotaVUlozenemStavuDaVychozi() {
        val puvodni = controller()
        puvodni.navigate(Onboarding(KrokOnboardingu.UDAJE, zpetPoDokonceni = true))
        puvodni.navigate(Historie(ChipHistorie.ODMITNUTO))
        puvodni.navigate(Dokument(DruhDokumentu.LICENCE))
        val nahrazene = mutableSetOf<String>()
        val zname = setOf(KrokOnboardingu.UDAJE.name, ChipHistorie.ODMITNUTO.name, DruhDokumentu.LICENCE.name)

        fun prepis(hodnota: Any?): Any? = when (hodnota) {
            is SavedState -> savedState(hodnota.read { toMap() }.mapValues { prepis(it.value) })
            is List<*> -> hodnota.map(::prepis)
            is Array<*> -> hodnota.map { prepis(it) as SavedState }.toTypedArray()
            in zname -> "ZRUSENA_KONSTANTA".also { nahrazene += hodnota as String }
            else -> hodnota
        }

        val nav = controller(stav = prepis(puvodni.saveState()) as SavedState)
        // jinak by test nic neověřil
        assertEquals(zname, nahrazene)
        assertEquals(Dokument(DruhDokumentu.ZASADY), nav.aktualni<Dokument>())
        nav.popBackStack()
        assertEquals(Historie(ChipHistorie.VSE), nav.aktualni<Historie>())
        nav.popBackStack()
        assertEquals(Onboarding(KrokOnboardingu.ODPOVEDNOST, zpetPoDokonceni = true), nav.aktualni<Onboarding>())
    }

    /** Chybějící klíč i hodnota jiného typu: výchozí hodnota, ne výjimka. */
    @Test
    fun chybejiciHodnotaAJinyTypDajiVychozi() {
        val typ = NavTypEnumu(enumEntries<ChipHistorie>(), ChipHistorie.VSE)
        assertEquals(ChipHistorie.VSE, typ.get(savedState(), "chip"))
        assertEquals(ChipHistorie.VSE, typ.get(savedState { putInt("chip", 1) }, "chip"))
    }
}
