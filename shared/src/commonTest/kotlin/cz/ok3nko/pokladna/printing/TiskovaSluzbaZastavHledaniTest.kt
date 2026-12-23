package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Před připojením jakýmkoli transportem služba ukončí hledání všech transportů (docs/47 kap. 5.2, 13.6). */
@OptIn(ExperimentalCoroutinesApi::class)
class TiskovaSluzbaZastavHledaniTest {
    private class Sledovany(
        private val zaklad: FakeTransport,
        private val denik: DenikTisku,
        private val jmeno: String,
    ) : TransportTisku by zaklad {
        override suspend fun zastavHledani() {
            denik.pridej("zastav $jmeno")
        }

        override suspend fun pripoj(p: ProfilTiskarny): VysledekPripojeni {
            denik.pridej("pripoj $jmeno")
            return zaklad.pripoj(p)
        }
    }

    private fun sluzba(
        scope: kotlinx.coroutines.test.TestScope,
        profil: ProfilTiskarny,
        transporty: List<TransportTisku>,
    ) = TiskovaSluzba(
        transporty = transporty,
        uloziste = FakeUloziste(profil),
        zamek = FakeZamek(),
        kreslic = FakeKreslic(),
        vydavatel = FakeVydavatel(),
        podminky = FakePodminky(),
        textyStranky = { testTextyStranky() },
        scope = scope,
        cas = scope.testTimeSource,
    )

    private fun pocet(denik: DenikTisku, udalost: String) = denik.udalosti.count { it == udalost }

    @Test
    fun priTiskuPresSppSeZastaviHledaniVsechTransportuPredPripojenim() = runTest {
        val denik = DenikTisku()
        val spp = Sledovany(FakeTransport(DruhPripojeni.SPP, denik), denik, "spp")
        val ble = Sledovany(FakeTransport(DruhPripojeni.BLE, denik).jakoBle(), denik, "ble")
        val sluzba = sluzba(this, testProfil(DruhPripojeni.SPP), listOf(spp, ble))
        assertTrue(sluzba.tiskni(testZadani()))
        advanceUntilIdle()
        val u = denik.udalosti
        val pripoj = u.indexOf("pripoj spp")
        assertTrue(pripoj >= 0, "$u")
        assertTrue(u.indexOf("zastav spp") in 0 until pripoj, "$u")
        assertTrue(u.indexOf("zastav ble") in 0 until pripoj, "$u")
        assertEquals(0, pocet(denik, "pripoj ble"))
    }

    @Test
    fun priTiskuPresBleSeZastaviHledaniIPoslednihoSppTransportu() = runTest {
        val denik = DenikTisku()
        val spp = Sledovany(FakeTransport(DruhPripojeni.SPP, denik), denik, "spp")
        val ble = Sledovany(FakeTransport(DruhPripojeni.BLE, denik).jakoBle(), denik, "ble")
        val sluzba = sluzba(this, testProfilBle(), listOf(spp, ble))
        assertTrue(sluzba.tiskni(testZadani()))
        advanceUntilIdle()
        assertIs<StavTisku.Hotovo>(sluzba.stav.value)
        val u = denik.udalosti
        val pripoj = u.indexOf("pripoj ble")
        assertTrue(u.indexOf("zastav spp") in 0 until pripoj, "$u")
        assertTrue(u.indexOf("zastav ble") in 0 until pripoj, "$u")
    }

    @Test
    fun hledaniSeZastaviPrimoPoKazdeUloze() = runTest {
        val denik = DenikTisku()
        val ble = Sledovany(FakeTransport(DruhPripojeni.BLE, denik).jakoBle(), denik, "ble")
        val sluzba = sluzba(this, testProfilBle(), listOf(ble))
        repeat(2) {
            assertTrue(sluzba.tiskni(testZadani(it + 1L)))
            advanceUntilIdle()
        }
        assertEquals(2, pocet(denik, "zastav ble"))
        assertEquals(2, pocet(denik, "pripoj ble"))
    }
}
