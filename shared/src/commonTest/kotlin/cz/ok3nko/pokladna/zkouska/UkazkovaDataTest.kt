package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/45 kap. 3.5: ukázková data, pořadí kroků, přerušení po každém kroku a opakované otevření. */
class UkazkovaDataTest {

    /** Náhrada `core`: stav v paměti, krok číslo [selheKrok] (1 = prodejce, 2–4 předvolby, 5 = pokladna) selže. */
    private class FakeData(var selheKrok: Int? = null) : ZdrojeUkazkovychDat {
        var pokladna = false
        var prodejceUlozen = 0
        val predvolby = mutableListOf<String>()
        val zapisy = mutableListOf<String>()
        var ctenaChyba = false
        private var krok = 0

        private fun zapis(nazev: String): Boolean {
            krok++
            if (selheKrok == krok) return false
            zapisy += nazev
            return true
        }

        override suspend fun pokladnaExistuje(): Boolean? = if (ctenaChyba) null else pokladna

        override suspend fun ulozProdejce(): Boolean = zapis("prodejce").also { if (it) prodejceUlozen++ }

        override suspend fun nazvyPredvoleb(): Set<String>? = if (ctenaChyba) null else predvolby.toSet()

        override suspend fun pridejPredvolbu(p: NovaPredvolba): Boolean = zapis("predvolba").also {
            if (it) predvolby += p.nazev
        }

        override suspend fun zalozPokladnu(): Boolean = zapis("pokladna").also { if (it) pokladna = true }

        fun dalsiOtevreni() {
            krok = 0
            selheKrok = null
        }
    }

    @Test
    fun cistaDbDostaneVseAPokladnuAzNaKonci() = runTest {
        val d = FakeData()
        assertTrue(zalozUkazkovaData(d))
        assertEquals(listOf("prodejce", "predvolba", "predvolba", "predvolba", "pokladna"), d.zapisy)
        assertEquals(UKAZKA_PREDVOLBY.map { it.nazev }, d.predvolby)
        assertTrue(d.pokladna)
    }

    @Test
    fun prerusenyKrokNeznamenaZalozenouPokladnuADalsiOtevreniDokonci() = runTest {
        // krok 1 = prodejce, 2–4 = předvolby, 5 = pokladna: přerušení po každém z nich
        for (krok in 1..5) {
            val d = FakeData(selheKrok = krok)
            assertFalse(zalozUkazkovaData(d), "krok $krok má selhat")
            assertFalse(d.pokladna, "pokladna se zakládá poslední, po selhání kroku $krok nesmí existovat")
            d.dalsiOtevreni()
            assertTrue(zalozUkazkovaData(d), "další otevření po selhání kroku $krok")
            assertTrue(d.pokladna)
            assertEquals(UKAZKA_PREDVOLBY.map { it.nazev }.sorted(), d.predvolby.sorted(), "předvolby po kroku $krok")
            assertEquals(d.predvolby.size, d.predvolby.toSet().size, "žádná předvolba dvakrát (krok $krok)")
        }
    }

    @Test
    fun opakovaneOtevreniNicNemeni() = runTest {
        val d = FakeData()
        assertTrue(zalozUkazkovaData(d))
        val zapisu = d.zapisy.size
        repeat(3) { assertTrue(zalozUkazkovaData(d)) }
        assertEquals(zapisu, d.zapisy.size, "hotová zkouška se znovu nezakládá")
        assertEquals(1, d.prodejceUlozen)
    }

    @Test
    fun chybaCteniNeniPrazdnaDbAZalozeniOdmitne() = runTest {
        val d = FakeData().also { it.ctenaChyba = true }
        assertFalse(zalozUkazkovaData(d))
        assertTrue(d.zapisy.isEmpty(), "při chybě čtení se nic nezapisuje")
    }

    @Test
    fun ukazkovaDataMajiOcekavanyObsah() {
        assertEquals("CZ00000019", UKAZKA_EIC)
        assertEquals("UKAZKA", UKAZKA_ID_POKL)
        assertEquals("UKÁZKA – zkušební stánek", UKAZKA_PRODEJCE)
        assertEquals("19-2000145399/0800", UKAZKA_UCET)
        assertEquals(3, UKAZKA_PREDVOLBY.size)
        assertNull(UKAZKA_PREDVOLBY.firstOrNull { it.cena.hodnota <= 0 })
        assertEquals(UKAZKA_PREDVOLBY.size, UKAZKA_PREDVOLBY.map { it.nazev }.toSet().size)
    }
}
