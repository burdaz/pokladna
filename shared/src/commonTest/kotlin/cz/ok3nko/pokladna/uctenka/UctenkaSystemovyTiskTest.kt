package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePdfUctenky
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * „Vytisknout přes systém…“ (docs/47 kap. 5.4, 8.1): `vytiskniPresSystem` a `predano` nad fake jádrem. Kritické cesty
 * nad skutečným `UctenkyService` (vydání před předáním, KOPIE) má [UctenkaSystemovyTiskKritickeTest].
 */
class UctenkaSystemovyTiskTest {
    private class S(
        val vm: UctenkaViewModel,
        val jadro: FakeJadro,
        val pdf: FakePdfUctenky,
        val sdilene: MutableList<String>,
        val nactene: MutableList<String>,
    ) {
        val stav get() = vm.uiState.value
    }

    private val bajty = byteArrayOf(0x25, 0x50, 0x44, 0x46, 1, 2, 3)

    private fun TestScope.sestav(
        pdf: FakePdfUctenky = FakePdfUctenky(),
        nacti: (suspend (String) -> ByteArray)? = { bajty },
        pripravJadro: (FakeJadro) -> Unit = {},
    ): S {
        val jadro = FakeJadro()
        jadro.historie.detaily[1] = detail(radek(1))
        var vydani = 0
        var dalsi = 1
        jadro.uctenky.vydani = { k, _ ->
            val kopie = k != KanalUctenky.DISPLEJ && vydani++ > 0
            VysledekUctenky.Ok(VydanaUctenka(testUctenka(), dalsi++, zaznamenano = true, jeKopie = kopie))
        }
        pripravJadro(jadro)
        val sdilene = mutableListOf<String>()
        val nactene = mutableListOf<String>()
        val vm = UctenkaViewModel(
            trzbaId = 1,
            zdroj = FakeZdroj(jadro),
            pdf = pdf,
            texty = { testTextyUctenky() },
            sdilej = { sdilene += it },
            nactiPdf = nacti?.let { n ->
                { cesta ->
                    nactene += cesta
                    n(cesta)
                }
            },
        )
        return S(vm, jadro, pdf, sdilene, nactene)
    }

    private fun TestScope.poProdleve() = testScheduler.advanceTimeBy(1_600)

    @Test
    fun predaniPripravenoPdfSDatyANazvemBezPripony() = testVm {
        val s = sestav()
        s.vm.vytiskniPresSystem()
        val pdf = assertNotNull(s.stav.systemovyTisk)
        assertContentEquals(bajty, pdf.data)
        assertEquals("uctenka-test-2710000001", pdf.nazev)
        assertEquals(listOf("/cache/uctenky/uctenka-test-2710000001.pdf"), s.nactene)
        assertTrue(s.stav.bezi, "bezi drží až do predano")
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.TISK))
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        assertTrue(s.sdilene.isEmpty(), "systémový tisk nesdílí")
    }

    @Test
    fun nazevUlohyUOstreTestuAKopii() = testVm {
        val nazvy = mapOf(
            "/c/uctenka-2710000001.pdf" to "uctenka-2710000001",
            "/c/uctenka-test-2710000001-kopie-3.pdf" to "uctenka-test-2710000001-kopie-3",
            "/c/uctenka-2710000001-kopie.pdf" to "uctenka-2710000001-kopie",
            "uctenka-2710000001-kopie-12.pdf" to "uctenka-2710000001-kopie-12",
        )
        for ((cesta, nazev) in nazvy) {
            val s = sestav(pdf = FakePdfUctenky().also { it.vysledek = VysledekPdf.Ok(cesta) })
            s.vm.vytiskniPresSystem()
            assertEquals(nazev, s.stav.systemovyTisk?.nazev, cesta)
        }
    }

    @Test
    fun predanoUspesneVolnoAzPoProdleve() = testVm {
        val s = sestav()
        s.vm.vytiskniPresSystem()
        s.vm.predano(true)
        assertNull(s.stav.systemovyTisk)
        assertNull(s.stav.chybaVystupu)
        assertTrue(s.stav.bezi, "tiskový dialog se ještě nevykreslil")
        testScheduler.advanceTimeBy(1_400)
        assertTrue(s.stav.bezi)
        s.vm.vytiskniPresSystem()
        s.vm.poslatPdf()
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.TISK), "ťuknutí v prodlevě nic nevydá")
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        poProdleve()
        assertFalse(s.stav.bezi)
        s.vm.vytiskniPresSystem()
        assertEquals(2, s.jadro.uctenky.pocet(KanalUctenky.TISK))
    }

    @Test
    fun predanoNeuspesneHlasiChybuAHnedUvolni() = testVm {
        val s = sestav()
        s.vm.vytiskniPresSystem()
        s.vm.predano(false)
        assertEquals(ChybaVystupu.SYSTEMOVY_TISK, s.stav.chybaVystupu)
        assertNull(s.stav.systemovyTisk)
        assertFalse(s.stav.bezi, "po chybě se hned zkusit znovu")
        // další pokus chybu smaže
        s.vm.vytiskniPresSystem()
        assertNull(s.stav.chybaVystupu)
        assertNotNull(s.stav.systemovyTisk)
    }

    @Test
    fun predanoBezCekajicihoPdfNicNemeni() = testVm {
        val s = sestav()
        val pred = s.stav
        s.vm.predano(true)
        s.vm.predano(false)
        assertEquals(pred, s.stav)
        // ani při běžícím PDF (čeká se na jádro) se stav nezmění
        val brana = CompletableDeferred<Unit>()
        val b = sestav(pripravJadro = { it.uctenky.branaPdf = brana })
        b.vm.poslatPdf()
        val behem = b.stav
        assertTrue(behem.bezi)
        b.vm.predano(false)
        assertEquals(behem, b.stav)
        brana.complete(Unit)
    }

    @Test
    fun predanoPodruheNicNemeni() = testVm {
        val s = sestav()
        s.vm.vytiskniPresSystem()
        s.vm.predano(false)
        s.vm.predano(true) // opožděné druhé hlášení nesmí chybu smazat ani zdržet
        assertEquals(ChybaVystupu.SYSTEMOVY_TISK, s.stav.chybaVystupu)
        assertFalse(s.stav.bezi)
    }

    @Test
    fun dvojiTuknutiJeJednoVydani() = testVm {
        val brana = CompletableDeferred<ByteArray>()
        val s = sestav(nacti = { brana.await() })
        s.vm.vytiskniPresSystem()
        assertTrue(s.stav.bezi)
        s.vm.vytiskniPresSystem()
        s.vm.vytiskniPresSystem()
        s.vm.poslatPdf()
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.TISK))
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        brana.complete(bajty)
        assertNotNull(s.stav.systemovyTisk)
        // do předání dál nic nevydá ani poslatPdf, ani druhý systémový tisk
        s.vm.vytiskniPresSystem()
        s.vm.poslatPdf()
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.TISK))
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        assertEquals(1, s.pdf.volani.size)
    }

    @Test
    fun poslatPdfBehemVydaniNeblokujeSystemovyTiskPoUvolneni() = testVm {
        val s = sestav()
        s.vm.poslatPdf()
        poProdleve()
        s.vm.vytiskniPresSystem()
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.PDF))
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.TISK))
        // PDF z TISKU je KOPIE po dřívějším PDF
        assertTrue(s.pdf.volani.last().jeKopie)
    }

    @Test
    fun bezNactiPdfSeNicNevydava() = testVm {
        val s = sestav(nacti = null)
        s.vm.vytiskniPresSystem()
        assertEquals(0, s.jadro.uctenky.pocet(KanalUctenky.TISK))
        assertFalse(s.stav.bezi)
        assertNull(s.stav.systemovyTisk)
        assertTrue(s.pdf.volani.isEmpty())
        // a PDF dál funguje
        s.vm.poslatPdf()
        assertEquals(1, s.sdilene.size)
    }

    @Test
    fun limitVydaniJeChybaLimit() = testVm {
        val s = sestav(pripravJadro = {
            val puvodni = it.uctenky.vydani
            it.uctenky.vydani = { k, p -> if (k == KanalUctenky.TISK) VysledekUctenky.LimitVydani else puvodni(k, p) }
        })
        s.vm.vytiskniPresSystem()
        assertEquals(ChybaVystupu.LIMIT, s.stav.chybaVystupu)
        assertUvolneno(s)
        assertTrue(s.pdf.volani.isEmpty())
    }

    @Test
    fun jineSelhaniVydaniJeChybaZapis() = testVm {
        val s = sestav(pripravJadro = {
            val puvodni = it.uctenky.vydani
            it.uctenky.vydani = { k, p ->
                if (k == KanalUctenky.TISK) VysledekUctenky.Chyba("DbChyba") else puvodni(k, p)
            }
        })
        s.vm.vytiskniPresSystem()
        assertEquals(ChybaVystupu.ZAPIS, s.stav.chybaVystupu)
        assertUvolneno(s)
        assertTrue(s.nactene.isEmpty())
    }

    @Test
    fun prilisDlouhaUctenka() = testVm {
        val s = sestav(pdf = FakePdfUctenky().also { it.vysledek = VysledekPdf.PrilisDlouha })
        s.vm.vytiskniPresSystem()
        assertEquals(ChybaVystupu.PRILIS_DLOUHA, s.stav.chybaVystupu)
        assertUvolneno(s)
        assertTrue(s.nactene.isEmpty())
    }

    @Test
    fun chybaPdfJeChybaPdf() = testVm {
        val s = sestav(pdf = FakePdfUctenky().also { it.vysledek = VysledekPdf.Chyba("IOException") })
        s.vm.vytiskniPresSystem()
        assertEquals(ChybaVystupu.PDF, s.stav.chybaVystupu)
        assertUvolneno(s)
        assertTrue(s.nactene.isEmpty())
    }

    @Test
    fun vyjimkaZNactiPdfJeChybaPdf() = testVm {
        val s = sestav(nacti = { throw IllegalStateException("čtení selhalo") })
        s.vm.vytiskniPresSystem()
        assertEquals(ChybaVystupu.PDF, s.stav.chybaVystupu)
        assertUvolneno(s)
        assertEquals(1, s.jadro.uctenky.pocet(KanalUctenky.TISK), "vydání je zapsané a nevrací se (U23)")
    }

    @Test
    fun vyjimkaZVytvoreniPdfJeChybaPdf() = testVm {
        val s = sestav(pdf = FakePdfUctenky().also { it.vyjimka = IllegalStateException("pdf") })
        s.vm.vytiskniPresSystem()
        assertEquals(ChybaVystupu.PDF, s.stav.chybaVystupu)
        assertUvolneno(s)
    }

    @Test
    fun poChybeSeDaZkusitZnovu() = testVm {
        val s = sestav(pdf = FakePdfUctenky().also { it.vysledek = VysledekPdf.Chyba("IOException") })
        s.vm.vytiskniPresSystem()
        s.pdf.vysledek = VysledekPdf.Ok("/c/uctenka-2710000001-kopie-3.pdf")
        s.vm.vytiskniPresSystem()
        assertNull(s.stav.chybaVystupu)
        assertEquals("uctenka-2710000001-kopie-3", s.stav.systemovyTisk?.nazev)
        assertEquals(2, s.jadro.uctenky.pocet(KanalUctenky.TISK))
    }

    private fun assertUvolneno(s: S) {
        assertFalse(s.stav.bezi)
        assertNull(s.stav.systemovyTisk)
    }
}
