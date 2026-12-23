package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kritické cesty systémového tisku (docs/47 kap. 5.4, 8.1) nad skutečným `UctenkyService` a evidencí v paměti:
 * zápis vydání před předáním systému (U23) a KOPII určuje `core`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UctenkaSystemovyTiskKritickeTest {
    private val bajty = byteArrayOf(1, 2, 3)
    private val nacti: suspend (String) -> ByteArray = { bajty }

    @Test
    fun vydaniSeZapiseDrivNezSeCokolivPredaAPoNeuspechuSeNevraci() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm(nactiPdf = nacti)
        assertEquals(1, s.evidence.pocet(KanalUctenky.DISPLEJ))
        vm.vytiskniPresSystem()
        // PDF čeká na obrazovku, nikdo nic nepředal, ale vydání už je v evidenci
        assertNotNull(vm.uiState.value.systemovyTisk)
        assertEquals(1, s.evidence.pocet(KanalUctenky.TISK))
        assertTrue(vm.uiState.value.dalsiVydaniJeKopie)
        vm.predano(false)
        assertEquals(1, s.evidence.pocet(KanalUctenky.TISK), "neúspěšné předání vydání nevrací")
        assertTrue(vm.uiState.value.dalsiVydaniJeKopie)
    }

    @Test
    fun vydaniSeZapiseIKdyzSeNaPredaniNikdyNedojde() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm(nactiPdf = nacti)
        vm.vytiskniPresSystem()
        vm.odejdi() // obrazovka zanikla dřív než předala PDF
        assertEquals(1, s.evidence.pocet(KanalUctenky.TISK))
        val novy = s.vm(nactiPdf = nacti)
        assertTrue(novy.uiState.value.dalsiVydaniJeKopie, "nový ViewModel vidí, že už se vydávalo")
    }

    @Test
    fun dalsiVydaniJeKopieSPoradimVydani() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm(nactiPdf = nacti)
        assertFalse(vm.uiState.value.dalsiVydaniJeKopie)
        vm.vytiskniPresSystem()
        assertTrue(vm.uiState.value.dalsiVydaniJeKopie)
        vm.predano(true)
        advanceTimeBy(1_600)
        vm.vytiskniPresSystem()
        vm.predano(true)
        advanceTimeBy(1_600)
        assertEquals(2, s.evidence.pocet(KanalUctenky.TISK))
        assertEquals(2, s.pdf.volani.size)
        assertFalse(s.pdf.volani[0].jeKopie)
        assertTrue(s.pdf.volani[1].jeKopie)
        // pořadí vydání: DISPLEJ = 1, pak TISK = 2 a 3
        assertEquals(listOf(2, 3), s.pdf.volani.map { it.poradi })
        assertEquals(1, s.evidence.pocet(KanalUctenky.DISPLEJ))
    }

    @Test
    fun pdfPoSystemovemTisku() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm(nactiPdf = nacti)
        vm.vytiskniPresSystem()
        vm.predano(true)
        advanceTimeBy(1_600)
        vm.poslatPdf()
        advanceTimeBy(1_600)
        assertTrue(s.pdf.volani.last().jeKopie, "kanály TISK i PDF zakládají KOPII")
        assertEquals(3, s.pdf.volani.last().poradi)
    }

    @Test
    fun nouzoveVydaniMaKopiiANouzoveVPdf() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm(nactiPdf = nacti)
        s.evidence.zapisSelze = true
        vm.vytiskniPresSystem()
        assertNotNull(vm.uiState.value.systemovyTisk, "při selhání zápisu se účtenka vydá nouzově")
        assertTrue(vm.uiState.value.nouzove)
        assertFalse(vm.uiState.value.dalsiVydaniJeKopie)
        val volani = s.pdf.volani.single()
        assertTrue(volani.jeKopie, "nouzové vydání nese KOPII")
        assertNull(volani.poradi, "nouzové vydání nemá pořadí")
        assertEquals(0, s.evidence.pocet(KanalUctenky.TISK))
    }

    @Test
    fun behemBeziciBleTiskuSeSystemovyTiskNespusti() = testVm {
        val s = StanekTisku(this)
        val brana = CompletableDeferred<Unit>()
        s.priPripojeni = { brana.await().let { null } }
        val vm = s.vm(nactiPdf = nacti)
        vm.vytiskni()
        runCurrent()
        assertTrue(vm.uiState.value.tisk.tiskne)
        val tiskPred = s.evidence.pocet(KanalUctenky.TISK)
        vm.vytiskniPresSystem()
        assertNull(vm.uiState.value.systemovyTisk)
        assertTrue(s.pdf.volani.isEmpty())
        assertEquals(tiskPred, s.evidence.pocet(KanalUctenky.TISK), "systémový tisk nic nevydal")
        assertTrue(vm.uiState.value.tisk.tiskne, "BLE tisk běží dál")
        brana.complete(Unit)
        advanceUntilIdle()
        assertTrue(s.pdf.volani.isEmpty())
    }

    @Test
    fun behemSystemovehoTiskuSeBleTiskNespusti() = testVm {
        val s = StanekTisku(this)
        val vm = s.vm(nactiPdf = nacti)
        vm.vytiskniPresSystem()
        val tiskPred = s.evidence.pocet(KanalUctenky.TISK)
        vm.vytiskni()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.tisk.tiskne)
        assertTrue(s.spojeni.isEmpty(), "BLE se ani nepřipojilo")
        assertEquals(tiskPred, s.evidence.pocet(KanalUctenky.TISK))
    }
}
