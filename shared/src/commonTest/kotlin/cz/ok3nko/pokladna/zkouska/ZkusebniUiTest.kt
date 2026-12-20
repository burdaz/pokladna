package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.export.StavRoku
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.potvrzeni.RadekEet
import cz.ok3nko.pokladna.potvrzeni.UrovenRadku
import cz.ok3nko.pokladna.potvrzeni.radekEet
import cz.ok3nko.pokladna.potvrzeni.radekNacitani
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.closure_list_eet_ok
import cz.ok3nko.pokladna.resources.closure_list_eet_unrecorded
import cz.ok3nko.pokladna.ui.navigation.Certifikat
import cz.ok3nko.pokladna.ui.navigation.Diagnostika
import cz.ok3nko.pokladna.ui.navigation.Historie
import cz.ok3nko.pokladna.ui.navigation.Nastaveni
import cz.ok3nko.pokladna.ui.navigation.Obnova
import cz.ok3nko.pokladna.ui.navigation.ObnovaOtazka
import cz.ok3nko.pokladna.ui.navigation.Onboarding
import cz.ok3nko.pokladna.ui.navigation.Prodej
import cz.ok3nko.pokladna.ui.navigation.Prodejce
import cz.ok3nko.pokladna.ui.navigation.Uctenka
import cz.ok3nko.pokladna.ui.navigation.Uzaverka
import cz.ok3nko.pokladna.ui.navigation.trasaDostupna
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** docs/45 kap. 3.3, 3.4: každé místo ukáže ve zkoušce vlastní text, v ostrém provozu a ve vývoji původní. */
class ZkusebniUiTest {

    @Test
    fun kazdeMistoMaVlastniZkusebniKlic() {
        MistoZkousky.entries.forEach { m ->
            assertTrue(m.zkusebni.key.startsWith("zk_"), "${m.name}: zkušební klíč ${m.zkusebni.key} bez předpony zk_")
            assertFalse(m.puvodni.key.startsWith("zk_"), "${m.name}: původní klíč ${m.puvodni.key} je zkušební")
            assertNotEquals(m.puvodni, m.zkusebni, "${m.name}: stejný text ve zkoušce i v ostrém provozu")
        }
    }

    @Test
    fun klicPodleRezimu() {
        MistoZkousky.entries.forEach { m ->
            assertEquals(m.zkusebni, m.klic(true), m.name)
            assertEquals(m.puvodni, m.klic(false), m.name)
        }
    }

    // --- Potvrzení ---

    private val ceka = StavEetTrzby.Ceka(2, null, null, null, false, 1_800_000_100, Lhuta.KRITICKE_48H, false)
    private val blokovana = StavFronty.POCATECNI.copy(blokace = setOf(Blokace.PODPIS))

    @Test
    fun potvrzeniVeZkouseNeukazeStavFronty() {
        val stavy = listOf(
            ceka,
            ceka.copy(lhuta = Lhuta.OK, odesilaSe = true),
            StavEetTrzby.Neexistuje,
            StavEetTrzby.Odmitnuta(2, null, Lhuta.OK),
        )
        stavy.forEach { s ->
            listOf(StavFronty.POCATECNI, blokovana).forEach { f ->
                val r = radekEet(s, f, test = true, zkusebni = true)
                assertEquals(RadekEet.ZkusebniProdej, r)
                assertEquals(UrovenRadku.NEUTRALNI, r.uroven, "ve zkoušce žádná zelená ani červená")
            }
        }
    }

    @Test
    fun potvrzeniMimoZkouskuBezeZmeny() {
        assertEquals(RadekEet.Neodeslano48h, radekEet(ceka, StavFronty.POCATECNI, test = false, zkusebni = false))
        assertTrue(radekEet(ceka, blokovana, test = true, zkusebni = false) is RadekEet.ZablokovanoFrontou)
        val neexistuje = radekEet(StavEetTrzby.Neexistuje, StavFronty.POCATECNI, test = true, zkusebni = false)
        assertEquals(RadekEet.Neexistuje, neexistuje)
    }

    @Test
    fun potvrzeniPriNacitaniAZavreneDbJeRovnoZkusebniProdej() {
        assertEquals(RadekEet.ZkusebniProdej, radekNacitani(zkusebni = true))
        assertEquals(RadekEet.Nacitam, radekNacitani(zkusebni = false))
    }

    // --- rozhodnutí obrazovek bez Compose ---

    @Test
    fun filtrySeSkrytiJenVeZkousce() {
        assertEquals(listOf(ChipHistorie.VSE, ChipHistorie.STORNA), chipyHistorie(zkusebni = true))
        assertEquals(ChipHistorie.entries.toList(), chipyHistorie(zkusebni = false))
    }

    @Test
    fun kartaEetDetailuJeZkusebniJenVeZkousce() {
        assertEquals(KartaEetDetailu.ZKUSEBNI, kartaEetDetailu(zkusebni = true))
        assertEquals(KartaEetDetailu.STAV_FRONTY, kartaEetDetailu(zkusebni = false))
    }

    @Test
    fun radekUzaverkyMaVeZkouseVlastniTextCekani() {
        assertEquals(MistoZkousky.UZAVERKA_SEZNAM_EET.zkusebni, popisEetUzaverky("!", zkusebni = true))
        assertEquals(MistoZkousky.UZAVERKA_SEZNAM_EET.puvodni, popisEetUzaverky("!", zkusebni = false))
        listOf(true, false).forEach {
            assertEquals(Res.string.closure_list_eet_unrecorded, popisEetUzaverky("✕", it))
            assertEquals(Res.string.closure_list_eet_ok, popisEetUzaverky("✓", it))
        }
    }

    @Test
    fun exportVeZkouseJenNeuplnyAVetaNeodeslanoUBeziciho() {
        val blokovano = StavRoku.Blokovano(setOf(PrekazkaUplnosti.NEPOTVRZENE_TRZBY))
        assertTrue(jenNeuplnyExport(StavRoku.Probiha, zkusebni = true))
        assertTrue(jenNeuplnyExport(blokovano, zkusebni = true))
        assertFalse(jenNeuplnyExport(StavRoku.Probiha, zkusebni = false))
        assertFalse(jenNeuplnyExport(blokovano, zkusebni = false))
        assertFalse(jenNeuplnyExport(StavRoku.BezExportu, zkusebni = true))
        assertTrue(vetaNeodeslanoRoku(StavRoku.Probiha, zkusebni = true))
        assertFalse(vetaNeodeslanoRoku(blokovano, zkusebni = true), "blokovaný rok má větu mezi překážkami")
        assertFalse(vetaNeodeslanoRoku(StavRoku.Probiha, zkusebni = false))
    }

    // --- trasy ---

    @Test
    fun zkusebniGrafNemaVypnuteTrasy() {
        VYPNUTE.forEach {
            assertFalse(trasaDostupna(it, zkusebni = true), "${it.simpleName} ve zkoušce")
        }
        // ostatní trasy ve zkoušce zůstávají
        listOf(Prodej::class, Historie::class, Nastaveni::class, Uzaverka::class, Uctenka::class).forEach {
            assertTrue(trasaDostupna(it, zkusebni = true), "${it.simpleName} ve zkoušce chybí")
        }
    }

    @Test
    fun mimoZkouskuJsouVsechnyTrasy() {
        VYPNUTE.forEach {
            assertTrue(trasaDostupna(it, zkusebni = false), "${it.simpleName} mimo zkoušku")
        }
    }

    private companion object {
        val VYPNUTE = listOf(
            Onboarding::class,
            Certifikat::class,
            Prodejce::class,
            Diagnostika::class,
            ObnovaOtazka::class,
            Obnova::class,
        )
    }
}
