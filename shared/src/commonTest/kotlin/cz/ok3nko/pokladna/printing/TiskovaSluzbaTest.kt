package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Hlavní průchody služby; podrobné (kritické) testy doplní tester (docs/47 kap. 11). */
@OptIn(ExperimentalCoroutinesApi::class)
class TiskovaSluzbaTest {
    private class S(scope: TestScope, profil: ProfilTiskarny? = testProfilBle(), scopeUloh: CoroutineScope = scope) {
        val denik = DenikTisku()
        val transport = FakeTransport(profil?.druh ?: DruhPripojeni.SPP, denik)
            .also { if (profil?.ble == TEST_BLE_CIL) it.zjistenyBle = TEST_BLE_CIL }
        val uloziste = FakeUloziste(profil)
        val zamek = FakeZamek(denik)
        val kreslic = FakeKreslic()
        val vydavatel = FakeVydavatel(denik)
        val podminky = FakePodminky()
        val sluzba = TiskovaSluzba(
            transporty = listOf(transport),
            uloziste = uloziste,
            zamek = zamek,
            kreslic = kreslic,
            vydavatel = vydavatel,
            podminky = podminky,
            textyStranky = { testTextyStranky() },
            scope = scopeUloh,
            cas = scope.testTimeSource,
        )
        val stav get() = sluzba.stav.value
    }

    private fun TestScope.tisk(s: S, z: ZadaniTisku = testZadani()): StavTisku {
        assertTrue(s.sluzba.tiskni(z))
        advanceUntilIdle()
        return s.stav
    }

    private fun chyba(s: StavTisku) = assertIs<StavTisku.Chyba>(s)

    @Test
    fun uspesnyTiskVPoradi() = runTest {
        val s = S(this)
        val konec = assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(false, konec.kopie)
        assertEquals(listOf("zamek", "pripoj", "vydej", "zavri", "odemceno"), s.denik.udalosti)
        assertContentEquals(EscPos.init().bajty, s.transport.spojeni.bloky.first())
        assertContentEquals(EscPos.konec().bajty, s.transport.spojeni.bloky.last())
        assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
        assertEquals(true, s.uloziste.ulozene.first().mozneRozpracovano)
    }

    @Test
    fun bezProfiluNeboOvereniNicNedela() = runTest {
        assertEquals(ChybaTisku.BEZ_TISKARNY, chyba(tisk(S(this, profil = null))).druh)
        val neovereno = S(this, testProfilBle(overeno = false))
        assertEquals(ChybaTisku.NEOVERENO, chyba(tisk(neovereno)).druh)
        assertTrue(neovereno.denik.udalosti.isEmpty())
    }

    @Test
    fun selhaniPripojeniNebereOriginal() = runTest {
        val s = S(this)
        s.transport.priPripojeni = { VysledekPripojeni.Nedostupna }
        val c = chyba(tisk(s))
        assertEquals(ChybaTisku.NEDOSTUPNA, c.druh)
        assertEquals(false, c.vydaniZapsano)
        assertEquals(0, s.vydavatel.volani)
    }

    @Test
    fun selhaniPrvnihoZapisuNebereOriginal() = runTest {
        val s = S(this)
        s.transport.spojeni.priZapisu = { _, _ -> throw ZapisOdmitnut() }
        assertEquals(ChybaTisku.NEKOMPATIBILNI, chyba(tisk(s)).druh)
        assertEquals(0, s.vydavatel.volani)
        assertEquals(1, s.transport.spojeni.zavreno)
    }

    @Test
    fun pripojeniSeZastaviTimeoutem() = runTest {
        val s = S(this)
        s.transport.priPripojeni = { awaitCancellation() }
        assertEquals(ChybaTisku.NEDOSTUPNA, chyba(tisk(s)).druh)
    }

    @Test
    fun zrusBehemPripojovaniANeovlivniDalsiUlohu() = runTest {
        val s = S(this)
        s.transport.priPripojeni = { awaitCancellation() }
        s.sluzba.tiskni(testZadani())
        runCurrent()
        s.sluzba.zrus()
        runCurrent()
        assertEquals(ChybaTisku.ZRUSENO, chyba(s.stav).druh)
        s.transport.priPripojeni = { VysledekPripojeni.Ok(s.transport.spojeni, TEST_BLE_CIL, 512, null) }
        assertIs<StavTisku.Hotovo>(tisk(s))
    }

    @Test
    fun chybyVydani() = runTest {
        val pripady = listOf(
            VysledekUctenky.LimitVydani to ChybaTisku.LIMIT,
            VysledekUctenky.Soubeh to ChybaTisku.SOUBEH,
            VysledekUctenky.Chyba("X") to ChybaTisku.ZAPIS_VYDANI,
            null to ChybaTisku.ZAPIS_VYDANI,
        )
        for ((vysledek, ocekavana) in pripady) {
            val s = S(this)
            s.vydavatel.vysledek = { vysledek }
            val c = chyba(tisk(s))
            assertEquals(ocekavana, c.druh)
            assertEquals(false, c.vydaniZapsano)
        }
    }

    @Test
    fun preruseniPriDatechPoznamenaRozpracovani() = runTest {
        val s = S(this)
        s.transport.spojeni.priZapisu = { poradi, _ -> if (poradi == 3) throw ZapisOdmitnut() }
        val c = chyba(tisk(s))
        assertEquals(ChybaTisku.PRERUSENO, c.druh)
        assertEquals(true, c.vydaniZapsano)
        assertEquals(true, s.uloziste.profil?.mozneRozpracovano)
        // další úloha začne nulovou výplní a ESC @
        s.transport.spojeni.priZapisu = { _, _ -> }
        s.transport.spojeni.bloky.clear()
        assertIs<StavTisku.Hotovo>(tisk(s))
        val vypln = EscPos.vypln().bajty.size
        val data = s.transport.spojeni.data
        assertTrue(data.take(vypln).all { it == 0.toByte() })
        assertContentEquals(EscPos.init().bajty, data.copyOfRange(vypln, vypln + 2))
    }

    @Test
    fun runtimeVyjimkaTransportuJeJinaAProcesZije() = runTest {
        val s = S(this)
        s.transport.priPripojeni = { error("tajná adresa 00:11:22:33:44:55") }
        assertEquals(ChybaTisku.JINA, chyba(tisk(s)).druh)
        s.transport.priPripojeni = { VysledekPripojeni.Ok(s.transport.spojeni, TEST_BLE_CIL, 512, null) }
        assertIs<StavTisku.Hotovo>(tisk(s))
    }

    @Test
    fun tiskneJinde() = runTest {
        val s = S(this)
        s.zamek.drziJiny = true
        assertEquals(ChybaTisku.TISKNE_JINDE, chyba(tisk(s)).druh)
        assertTrue(s.denik.udalosti.isEmpty())
    }

    @Test
    fun dotiskBleSVelkymBlokemCekaRezervu() = runTest {
        val s = S(this)
        s.kreslic.vyska = 480
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(256, h.blokB)
        // 480 řádků = asi 23 kB: rezerva podle rychlosti je delší než doba tisku (1 s)
        assertTrue(testScheduler.currentTime in 5_000L..10_000L, "${testScheduler.currentTime}")
    }

    @Test
    fun dotiskBlePo20BajtechBeZeZmeny() = runTest {
        val s = S(this)
        s.kreslic.vyska = 480
        s.transport.maxZapisB = 20
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(20, h.blokB, "skutečný blok, ne paketB")
        assertEquals(1_000L, testScheduler.currentTime, "jen doba tisku")
    }

    @Test
    fun jednaUlohaAStavNeseZadani() = runTest {
        val s = S(this)
        assertTrue(s.sluzba.tiskni(testZadani(1)))
        assertEquals(false, s.sluzba.tiskni(testZadani(2)))
        advanceUntilIdle()
        s.sluzba.potvrd(testZadani(2))
        assertIs<StavTisku.Hotovo>(s.stav)
        s.sluzba.potvrd(testZadani(1))
        assertEquals(StavTisku.Necinny, s.stav)
    }

    /** Konec zkoušky na iPhonu: úloha by se nikdy nespustila a obrazovka by zůstala na „Připojování“. */
    @Test
    fun poKonciGrafuSeTiskNezacne() = runTest {
        val scopeGrafu = CoroutineScope(coroutineContext + Job())
        val s = S(this, scopeUloh = scopeGrafu)
        scopeGrafu.cancel()
        assertEquals(false, s.sluzba.tiskni(testZadani()))
        assertEquals(StavTisku.Necinny, s.stav)
    }

    @Test
    fun zmenaBleCileUctenkuNetiskne() = runTest {
        val s = S(this, testProfil(DruhPripojeni.BLE).copy(ble = BleCil(UUID_A, UUID_A, true)))
        s.transport.zjistenyBle = BleCil(UUID_B, UUID_B, true)
        assertEquals(ChybaTisku.NEOVERENO, chyba(tisk(s)).druh)
        assertEquals(false, s.uloziste.profil?.overeno)
        assertEquals(0, s.vydavatel.volani)
    }

    @Test
    fun prilisDlouhaSeOveriPredZapisem() = runTest {
        val s = S(this)
        s.kreslic.vyska = 39_801
        assertEquals(ChybaTisku.PRILIS_DLOUHA, chyba(tisk(s)).druh)
        assertEquals(0, s.vydavatel.volani)
    }

    @Test
    fun zkusebniStrankaUlozRychlostANevydava() = runTest {
        val s = S(this, testProfilBle(overeno = false).copy(prodlevaMs = 10))
        assertIs<StavTisku.Hotovo>(tisk(s, ZadaniTisku.ZkusebniStranka))
        assertEquals(0, s.vydavatel.volani)
        assertTrue((s.uloziste.profil?.zmerenoBps ?: 0) > 0)
    }

    private companion object {
        const val UUID_A = "e7810a71-73ae-499d-8c15-faa9aef0c3f2"
        const val UUID_B = "49535343-fe7d-4ae5-8fa9-9fafd205e455"
    }
}
