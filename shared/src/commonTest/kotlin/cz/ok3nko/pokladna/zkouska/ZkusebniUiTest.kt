package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.potvrzeni.RadekEet
import cz.ok3nko.pokladna.potvrzeni.UrovenRadku
import cz.ok3nko.pokladna.potvrzeni.radekEet
import cz.ok3nko.pokladna.ui.navigation.Certifikat
import cz.ok3nko.pokladna.ui.navigation.Diagnostika
import cz.ok3nko.pokladna.ui.navigation.Historie
import cz.ok3nko.pokladna.ui.navigation.Nastaveni
import cz.ok3nko.pokladna.ui.navigation.Onboarding
import cz.ok3nko.pokladna.ui.navigation.Prodej
import cz.ok3nko.pokladna.ui.navigation.TRASY_BEZ_ZKOUSKY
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

    @Test
    fun vsechnaMistaZTabulky33Jsou() {
        val jmena = MistoZkousky.entries.map { it.name }.toSet()
        // chip fronty, Potvrzení (nadpis, EET), Historie (nadpis, chip), Detail, QR (Zaplaceno, opakované, čas),
        // dialog času, Uzávěrka, Export, Stav EET, popisky tlačítek
        listOf(
            "CHIP_FRONTY", "POTVRZENI_NADPIS", "POTVRZENI_EET", "HISTORIE_NADPIS", "HISTORIE_CHIP_EET", "DETAIL_EET",
            "QR_ZAPLACENO", "QR_UZ_VYRIZENO", "QR_POZDE", "CAS_QR_POZNAMKA", "PRODEJ_ULOZENO", "UZAVERKA_NADPIS",
            "UZAVERKA_EET_RADEK", "UZAVERKA_EET_NADPIS", "UZAVERKA_PATICKA", "EXPORT_NEPOTVRZENE", "STAV_EET_ODSTAVEC",
            "PRODEJ_HOTOVE", "PRODEJ_QR",
        ).forEach { assertTrue(it in jmena, "chybí místo $it") }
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
        assertEquals(RadekEet.Neodeslano48h, radekEet(ceka, StavFronty.POCATECNI, test = false))
        assertEquals(RadekEet.Neodeslano48h, radekEet(ceka, StavFronty.POCATECNI, test = false, zkusebni = false))
        assertTrue(radekEet(ceka, blokovana, test = true) is RadekEet.ZablokovanoFrontou)
        assertEquals(RadekEet.Neexistuje, radekEet(StavEetTrzby.Neexistuje, StavFronty.POCATECNI, test = true))
    }

    // --- trasy ---

    @Test
    fun zkusebniGrafNemaVypnuteTrasy() {
        assertEquals(setOf(Onboarding::class, Certifikat::class, Diagnostika::class), TRASY_BEZ_ZKOUSKY)
        TRASY_BEZ_ZKOUSKY.forEach { assertFalse(trasaDostupna(it, zkusebni = true), "${it.simpleName} ve zkoušce") }
        // ostatní trasy ve zkoušce zůstávají
        listOf(Prodej::class, Historie::class, Nastaveni::class, Uzaverka::class).forEach {
            assertTrue(trasaDostupna(it, zkusebni = true), "${it.simpleName} ve zkoušce chybí")
        }
    }

    @Test
    fun mimoZkouskuJsouVsechnyTrasy() {
        TRASY_BEZ_ZKOUSKY.forEach { assertTrue(trasaDostupna(it, zkusebni = false), "${it.simpleName} mimo zkoušku") }
        assertTrue(trasaDostupna(Onboarding::class, false))
    }
}
