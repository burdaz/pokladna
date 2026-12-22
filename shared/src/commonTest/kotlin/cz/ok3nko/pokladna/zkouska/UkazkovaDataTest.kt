package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import cz.ok3nko.pokladna.core.predvolby.Predvolba
import cz.ok3nko.pokladna.core.predvolby.Predvolby
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.jadro.FakeKonfigurace
import cz.ok3nko.pokladna.jadro.FakeNastaveni
import cz.ok3nko.pokladna.prostredi.Provoz
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/45 kap. 3.5: ukázková data, pořadí kroků, přerušení po každém kroku a opakované otevření. */
class UkazkovaDataTest {

    /**
     * Co skutečná implementace pošle do `core` jako prodejce: bez IČO. Že tyto hodnoty projdou skutečnou validací,
     * ověřuje `UkazkovaDataZkouskyTest` v `core` (povinné IČO je jen ve formuláři, docs/51 kap. 8.3).
     */
    @Test
    fun prodejceUkazkyJdeDoCoreBezIca() = runTest {
        val nastaveni = FakeNastaveni()
        val data = ZdrojeUkazkovychDatCore(FakeKonfigurace(), nastaveni, NevolanePredvolby)
        assertTrue(data.ulozProdejce())
        assertEquals(
            UdajeProdejce(UKAZKA_PRODEJCE, null, UKAZKA_ADRESA, null, null, null, UKAZKA_UCET, null),
            nastaveni.ulozene.single(),
        )
    }

    private object NevolanePredvolby : Predvolby {
        override val aktivni: Flow<List<Predvolba>> = emptyFlow()
        override suspend fun vsechny(): PredvolbyVysledek<List<Predvolba>> = error("nevolá se")
        override suspend fun pridej(p: NovaPredvolba): PredvolbyVysledek<Predvolba> = error("nevolá se")
        override suspend fun uprav(id: PredvolbaId, p: NovaPredvolba): PredvolbyVysledek<Predvolba> = error("nevolá se")
        override suspend fun archivuj(id: PredvolbaId): PredvolbyVysledek<Unit> = error("nevolá se")
        override suspend fun obnov(id: PredvolbaId): PredvolbyVysledek<Unit> = error("nevolá se")
        override suspend fun serad(poradi: List<PredvolbaId>): PredvolbyVysledek<Unit> = error("nevolá se")
    }

    /** Náhrada `core`: stav v paměti, krok číslo [selheKrok] (1 = prodejce, 2–4 předvolby, 5 = pokladna) selže. */
    private class FakeData(var selheKrok: Int? = null) : ZdrojeUkazkovychDat {
        var pokladna = false
        var prodejceUlozen = 0
        val predvolby = mutableListOf<String>()
        val zapisy = mutableListOf<String>()
        var ctenaChyba = false
        var cteni = 0
        private var krok = 0

        private fun zapis(nazev: String): Boolean {
            krok++
            if (selheKrok == krok) return false
            zapisy += nazev
            return true
        }

        override suspend fun pokladnaExistuje(): Boolean? {
            cteni++
            return if (ctenaChyba) null else pokladna
        }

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

    private val pg = EetEnvironment.PLAYGROUND

    @Test
    fun cistaDbDostaneVseAPokladnuAzNaKonci() = runTest {
        val d = FakeData()
        assertTrue(zalozUkazkovaData(pg, d))
        assertEquals(listOf("prodejce", "predvolba", "predvolba", "predvolba", "pokladna"), d.zapisy)
        assertEquals(UKAZKA_PREDVOLBY.map { it.nazev }, d.predvolby)
        assertTrue(d.pokladna)
    }

    @Test
    fun prerusenyKrokNeznamenaZalozenouPokladnuADalsiOtevreniDokonci() = runTest {
        // krok 1 = prodejce, 2–4 = předvolby, 5 = pokladna: přerušení po každém z nich
        for (krok in 1..5) {
            val d = FakeData(selheKrok = krok)
            assertFalse(zalozUkazkovaData(pg, d), "krok $krok má selhat")
            assertFalse(d.pokladna, "pokladna se zakládá poslední, po selhání kroku $krok nesmí existovat")
            d.dalsiOtevreni()
            assertTrue(zalozUkazkovaData(pg, d), "další otevření po selhání kroku $krok")
            assertTrue(d.pokladna)
            assertEquals(UKAZKA_PREDVOLBY.map { it.nazev }.sorted(), d.predvolby.sorted(), "předvolby po kroku $krok")
            assertEquals(d.predvolby.size, d.predvolby.toSet().size, "žádná předvolba dvakrát (krok $krok)")
        }
    }

    @Test
    fun opakovaneOtevreniNicNemeni() = runTest {
        val d = FakeData()
        assertTrue(zalozUkazkovaData(pg, d))
        val zapisu = d.zapisy.size
        repeat(3) { assertTrue(zalozUkazkovaData(pg, d)) }
        assertEquals(zapisu, d.zapisy.size, "hotová zkouška se znovu nezakládá")
        assertEquals(1, d.prodejceUlozen)
    }

    @Test
    fun chybaCteniNeniPrazdnaDbAZalozeniOdmitne() = runTest {
        val d = FakeData().also { it.ctenaChyba = true }
        assertFalse(zalozUkazkovaData(pg, d))
        assertTrue(d.zapisy.isEmpty(), "při chybě čtení se nic nezapisuje")
    }

    @Test
    fun jinePostrediNezPlaygroundSeOdmitneDrivNezSeCokoliZapise() = runTest {
        EetEnvironment.entries.filter { it != pg }.forEach { p ->
            val d = FakeData()
            assertFalse(zalozUkazkovaData(p, d), "$p")
            assertTrue(d.zapisy.isEmpty(), "$p: nic se nezapíše")
            assertEquals(0, d.cteni, "$p: nic se ani nepřečte")
        }
    }

    /** Hodnoty musí být shodné s testem `core` (`UkazkovaDataZkouskyTest`), který je ověřuje na skutečné DB. */
    @Test
    fun ukazkovaDataMajiPresneHodnotyJakoVCoreTestu() {
        assertEquals("CZ00000019", UKAZKA_EIC)
        assertEquals("UKAZKA", UKAZKA_ID_POKL)
        assertEquals(11, UKAZKA_ID_JEDNOTKY)
        assertEquals(3_000L, UKAZKA_MEZNI_DOBA_MS)
        assertEquals("UKÁZKA – zkušební stánek", UKAZKA_PRODEJCE)
        assertEquals("Ukázková 1, Praha", UKAZKA_ADRESA)
        assertEquals("19-2000145399/0800", UKAZKA_UCET)
        assertEquals(
            listOf("Káva" to 4_000L, "Koláč" to 3_500L, "Limonáda" to 3_000L),
            UKAZKA_PREDVOLBY.map { it.nazev to it.cena.hodnota },
        )
    }

    // --- rozhodnutí po otevření (`dokonciUkazkovaData`) ---

    private class Zavreni {
        var zdroje = 0
        var zavreno = 0
    }

    private suspend fun dokonci(
        provoz: Provoz,
        otevreno: Boolean = true,
        z: Zavreni,
        zdroj: () -> ZdrojeUkazkovychDat,
        prostredi: EetEnvironment = pg,
    ) = dokonciUkazkovaData(provoz, prostredi, otevreno, { z.zdroje++.let { zdroj() } }, { z.zavreno++ })

    @Test
    fun ostryAVyvojNevolajiNicAJadroNezavrou() = runTest {
        listOf(Provoz.OSTRY, Provoz.VYVOJ).forEach { p ->
            val z = Zavreni()
            assertTrue(dokonci(p, z = z, zdroj = { error("nesmí se volat") }, prostredi = EetEnvironment.PRODUKCE))
            assertEquals(0, z.zdroje, "$p")
            assertEquals(0, z.zavreno, "$p")
        }
    }

    @Test
    fun zkouskaSNeotevrenymJadremNicNevola() = runTest {
        val z = Zavreni()
        assertTrue(dokonci(Provoz.ZKUSEBNI, otevreno = false, z = z, zdroj = { error("nesmí se volat") }))
        assertEquals(0, z.zdroje)
        assertEquals(0, z.zavreno)
    }

    @Test
    fun zkouskaUspechJadroNezavre() = runTest {
        val z = Zavreni()
        assertTrue(dokonci(Provoz.ZKUSEBNI, z = z, zdroj = { FakeData() }))
        assertEquals(0, z.zavreno)
    }

    @Test
    fun zkouskaChybaKrokuZavreJadroPraveJednou() = runTest {
        val z = Zavreni()
        assertFalse(dokonci(Provoz.ZKUSEBNI, z = z, zdroj = { FakeData(selheKrok = 3) }))
        assertEquals(1, z.zavreno)
    }

    @Test
    fun zkouskaVyjimkaZavreJadroPraveJednou() = runTest {
        val z = Zavreni()
        assertFalse(dokonci(Provoz.ZKUSEBNI, z = z, zdroj = { error("zdroj") }))
        assertEquals(1, z.zavreno)
    }

    @Test
    fun zkouskaVyjimkaVKrokuZavreJadroPraveJednou() = runTest {
        val z = Zavreni()
        val d = object : ZdrojeUkazkovychDat by FakeData() {
            override suspend fun ulozProdejce(): Boolean = error("krok")
        }
        assertFalse(dokonci(Provoz.ZKUSEBNI, z = z, zdroj = { d }))
        assertEquals(1, z.zavreno)
    }

    @Test
    fun zkouskaZruseniZavreJadroPraveJednouAZruseniPropusti() = runTest {
        val z = Zavreni()
        val d = object : ZdrojeUkazkovychDat by FakeData() {
            override suspend fun ulozProdejce(): Boolean = throw CancellationException("zrušeno")
        }
        assertFailsWith<CancellationException> { dokonci(Provoz.ZKUSEBNI, z = z, zdroj = { d }) }
        assertEquals(1, z.zavreno)
    }

    @Test
    fun zkouskaSPostredimProdukceJadroZavreAnicNezapise() = runTest {
        val z = Zavreni()
        val d = FakeData()
        assertFalse(dokonci(Provoz.ZKUSEBNI, z = z, zdroj = { d }, prostredi = EetEnvironment.PRODUKCE))
        assertEquals(1, z.zavreno)
        assertTrue(d.zapisy.isEmpty())
    }
}
