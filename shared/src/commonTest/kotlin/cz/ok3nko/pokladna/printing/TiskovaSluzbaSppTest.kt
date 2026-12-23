package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Konec úlohy u SPP (docs/47 kap. 13.4, O1 a O2): výplň a `ESC @` před každou úlohou, stavový dotaz po datech, učení
 * `potvrzujeKonec`, „Zrušit“ v dotisku. BLE (transport nečte) zůstává beze změny.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TiskovaSluzbaSppTest {
    private class Zaznam : LogWriter() {
        val zpravy = mutableListOf<String>()

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zpravy += "$tag $message"
        }
    }

    private class Odpojeno(zprava: String) : Exception(zprava)

    private class S(test: TestScope, profil: ProfilTiskarny = testProfil(), odpovida: Boolean = true) {
        val denik = DenikTisku()
        val transport = FakeTransport(profil.druh, denik)
        val spojeni = transport.spojeni
        val prijem = spojeni.sPrijmem(test.testTimeSource).also { if (!odpovida) it.odpoved = null }
        val uloziste = FakeUloziste(profil)
        val vydavatel = FakeVydavatel(denik)
        val kreslic = FakeKreslic()
        val log = Zaznam()
        val sluzba = TiskovaSluzba(
            transporty = listOf(transport),
            uloziste = uloziste,
            zamek = FakeZamek(denik),
            kreslic = kreslic,
            vydavatel = vydavatel,
            podminky = FakePodminky(),
            textyStranky = { testTextyStranky() },
            scope = test,
            cas = test.testTimeSource,
            logger = Logger(loggerConfigInit(log), "test"),
        )
        val stav get() = sluzba.stav.value

        /** Bajty, které jdou do tiskárny po nulové výplni a `ESC @`: data účtenky, `ESC d 4` a případný dotaz. */
        val pocetDotazu get() = spojeni.pocetDotazu
    }

    private fun TestScope.tisk(s: S, z: ZadaniTisku = testZadani()): StavTisku {
        assertTrue(s.sluzba.tiskni(z))
        advanceUntilIdle()
        return s.stav
    }

    private fun jeVypln(b: ByteArray) = b.size == EscPos.vypln().bajty.size && b.all { it == 0.toByte() }

    private fun spoj(davky: Sequence<DavkaTisku>) = davky.fold(ByteArray(0)) { a, d -> a + d.bajty }

    // --- O2: výplň a ESC @ před každou úlohou

    @Test
    fun sppKazdaUlohaZacneVyplniAResetemIPoPotvrzenemKonci() = runTest {
        val s = S(this)
        assertIs<StavTisku.Hotovo>(tisk(s))
        assertIs<StavTisku.Hotovo>(tisk(s, testZadani(2)))
        val vsechno = s.spojeni.data
        val vyplnB = EscPos.vypln().bajty.size
        val zacatek = vyplnB + EscPos.init().bajty.size
        assertTrue(vsechno.copyOfRange(0, vyplnB).all { it == 0.toByte() })
        assertContentEquals(EscPos.init().bajty, vsechno.copyOfRange(vyplnB, zacatek))
        // druhá úloha: výplň a reset znovu, příznak se u SPP nepoužívá
        val druha = vsechno.indexOfSubsequence(EscPos.konec().bajty + EscPos.dotazStavu())
        assertTrue(druha > 0)
        val pocatek2 = druha + EscPos.konec().bajty.size + EscPos.dotazStavu().size
        assertTrue(vsechno.copyOfRange(pocatek2, pocatek2 + vyplnB).all { it == 0.toByte() })
        assertContentEquals(EscPos.init().bajty, vsechno.copyOfRange(pocatek2 + vyplnB, pocatek2 + zacatek))
        assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
        assertTrue(s.uloziste.ulozene.none { it.mozneRozpracovano })
        assertEquals(2, s.vydavatel.volani)
    }

    @Test
    fun sppUlohaPoZruseniZacneVyplni() = runTest {
        val s = S(this)
        // 10 bloků výplně, ESC @, první blok dat: zrušení uprostřed rastru
        s.spojeni.priZapisu = { poradi, _ -> if (poradi == PRVNI_BLOK_DAT + 1) s.sluzba.zrus() }
        assertIs<StavTisku.Chyba>(tisk(s))
        assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
        s.spojeni.priZapisu = { _, _ -> }
        s.spojeni.bloky.clear()
        assertIs<StavTisku.Hotovo>(tisk(s, testZadani(2)))
        assertTrue(jeVypln(s.spojeni.data.copyOfRange(0, EscPos.vypln().bajty.size)))
        assertContentEquals(
            EscPos.init().bajty,
            s.spojeni.data.copyOfRange(EscPos.vypln().bajty.size, EscPos.vypln().bajty.size + 2),
        )
    }

    // --- O1: stavový dotaz

    @Test
    fun sppDotazSeZapisujeJednouPoDatechAPoEscD4() = runTest {
        val s = S(this)
        assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(1, s.pocetDotazu)
        assertContentEquals(EscPos.dotazStavu(), s.spojeni.bloky.last())
        assertContentEquals(EscPos.konec().bajty, s.spojeni.bloky[s.spojeni.bloky.lastIndex - 1])
        assertEquals(1, s.vydavatel.volani)
    }

    @Test
    fun bleProudJeBezDotazuAVyplnJenPodlePriznaku() = runTest {
        for (priznak in listOf(false, true)) {
            val s = S(this, testProfilBle().copy(mozneRozpracovano = priznak))
            s.transport.zjistenyBle = TEST_BLE_CIL
            s.spojeni.prijem = null
            assertIs<StavTisku.Hotovo>(tisk(s))
            val plan = PlanRastru(60) { _, h -> ByteArray(384 / 8 * h) { 0x55 } }
            val ocekavane = (if (priznak) EscPos.vypln().bajty else ByteArray(0)) + EscPos.init().bajty +
                spoj(EscPos.rastr(plan, 384, PrikazRastru.GS_V_0, false)) + EscPos.konec().bajty
            assertContentEquals(ocekavane, s.spojeni.data, "priznak=$priznak")
            assertEquals(0, s.pocetDotazu)
            assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
            assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
        }
    }

    @Test
    fun bleSeUlozenymPriznakemNeuciPotvrzujeKonec() = runTest {
        val s = S(this, testProfilBle().copy(potvrzujeKonec = true))
        s.transport.zjistenyBle = TEST_BLE_CIL
        s.spojeni.prijem = null
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertFalse(h.nepotvrzenyKonec)
        assertEquals(true, s.uloziste.profil?.potvrzujeKonec)
    }

    // --- učení potvrzujeKonec

    @Test
    fun odpovedNaDotazNauciPotvrzujeKonecAMlceniHoVrati() = runTest {
        for (zadani in listOf(testZadani(), ZadaniTisku.ZkusebniStranka)) {
            val s = S(this)
            assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
            assertIs<StavTisku.Hotovo>(tisk(s, zadani))
            assertEquals(true, s.uloziste.profil?.potvrzujeKonec, "$zadani")
            s.prijem.odpoved = null
            // jediná úloha bez odpovědi vrátí krátkou rezervu
            val h = assertIs<StavTisku.Hotovo>(tisk(s, zadani))
            assertEquals(false, s.uloziste.profil?.potvrzujeKonec, "$zadani")
            assertTrue(h.nepotvrzenyKonec, "tiskárna odpovídala a teď mlčí")
            s.prijem.odpoved = 0x12
            assertIs<StavTisku.Hotovo>(tisk(s, zadani))
            assertEquals(true, s.uloziste.profil?.potvrzujeKonec, "další odpověď vrací true")
        }
    }

    @Test
    fun novaTiskarnaBezOdpovediCekaJenRezervuARuzneHodnotyBezVarovani() = runTest {
        val s = S(this, odpovida = false)
        val od = currentTime
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        val bajtu = s.spojeni.data.size - EscPos.vypln().bajty.size - EscPos.init().bajty.size - 3
        val rezerva = (bajtu * 1_000L / 4_000).coerceIn(1_000, 10_000)
        val limit = minOf(20_000L, 3_000 + bajtu * 1_000L / 2_000)
        assertEquals(rezerva, currentTime - od, "rezerva K-A, ne limit $limit")
        assertTrue(rezerva < limit)
        assertFalse(h.nepotvrzenyKonec, "tiskárna, která nikdy neodpověděla, se nehlásí")
        assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
    }

    @Test
    fun uceneTiskarnaBezOdpovediCekaLimitAHlasiNepotvrzenyKonec() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true), odpovida = false)
        val od = currentTime
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        val bajtu = s.spojeni.data.size - EscPos.vypln().bajty.size - EscPos.init().bajty.size - 3
        val limit = minOf(20_000L, 3_000 + bajtu * 1_000L / 2_000)
        assertTrue(currentTime - od in limit..limit + CekaniNaKonec.KROK_MS, "${currentTime - od} / $limit")
        assertTrue(h.nepotvrzenyKonec)
        assertEquals(false, s.uloziste.profil?.potvrzujeKonec)
        assertEquals(1, s.vydavatel.volani)
        // hotovo = kopie ani vydání se nemění: o KOPII rozhoduje evidence
        assertFalse(h.kopie)
    }

    @Test
    fun potvrzenyKonecNeniNepotvrzenyAUceneZustane() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true))
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertFalse(h.nepotvrzenyKonec)
        assertEquals(true, s.uloziste.profil?.potvrzujeKonec)
    }

    @Test
    fun stavDotiskuRikaZeSeCekaNaPotvrzeniJenUUcene() = runTest {
        for (ucena in listOf(false, true)) {
            val s = S(this, testProfil().copy(potvrzujeKonec = ucena), odpovida = false)
            assertTrue(s.sluzba.tiskni(testZadani()))
            runCurrent()
            while (s.stav !is StavTisku.Dotisk) advanceTimeBy(10)
            assertEquals(ucena, assertIs<StavTisku.Dotisk>(s.stav).cekaNaPotvrzeni)
            advanceUntilIdle()
        }
    }

    // --- „Zrušit“ v dotisku

    @Test
    fun zrusitVDotiskuDaHotovoNepotvrzenyAUvolniDriveNezLimitANavic() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true, dotiskNavicMs = 30_000), odpovida = false)
        assertTrue(s.sluzba.tiskni(testZadani()))
        runCurrent()
        while (!(s.stav is StavTisku.Dotisk)) advanceTimeBy(10)
        val dotisk = assertIs<StavTisku.Dotisk>(s.stav)
        assertTrue(dotisk.cekaNaPotvrzeni)
        advanceTimeBy(500)
        val zrusenoV = currentTime
        s.sluzba.zrus()
        advanceTimeBy(CekaniNaKonec.KROK_MS * 2)
        val h = assertIs<StavTisku.Hotovo>(s.stav)
        assertTrue(h.nepotvrzenyKonec)
        assertTrue(currentTime - zrusenoV < 200, "bez čekání na limit i dotiskNavicMs")
        assertEquals(1, s.spojeni.zavreno)
        assertEquals(true, s.uloziste.profil?.potvrzujeKonec, "učení se nemění")
        assertEquals(1, s.vydavatel.volani)
        assertTrue(s.denik.udalosti.takeLast(2) == listOf("zavri", "odemceno"))
        // zámek je volný: další úloha jde spustit
        assertTrue(s.sluzba.tiskni(testZadani(2)))
    }

    @Test
    fun socketZustaneOtevrenyAzDoKoncePoDotiskuNavic() = runTest {
        val s = S(this, testProfil().copy(dotiskNavicMs = 8_000))
        assertTrue(s.sluzba.tiskni(testZadani()))
        runCurrent()
        advanceTimeBy(7_900)
        assertEquals(0, s.spojeni.zavreno)
        assertIs<StavTisku.Dotisk>(s.stav)
        advanceTimeBy(500)
        assertEquals(1, s.spojeni.zavreno)
        assertIs<StavTisku.Hotovo>(s.stav)
    }

    // --- chyby

    @Test
    fun vyjimkaCteniDaPreruseniALogJenTypVyjimky() = runTest {
        val s = S(this)
        s.prijem.chyba = Odpojeno("00:11:22:33:44:55 tajné")
        val c = assertIs<StavTisku.Chyba>(tisk(s))
        assertEquals(ChybaTisku.PRERUSENO, c.druh)
        assertTrue(c.vydaniZapsano)
        assertEquals(1, s.vydavatel.volani)
        assertTrue(s.log.zpravy.any { "Odpojeno" in it })
        assertTrue(s.log.zpravy.none { "00:11" in it || "tajné" in it }, s.log.zpravy.toString())
        // další úloha uklidí výplní
        s.prijem.chyba = null
        s.spojeni.bloky.clear()
        assertIs<StavTisku.Hotovo>(tisk(s, testZadani(2)))
        assertTrue(jeVypln(s.spojeni.data.copyOfRange(0, EscPos.vypln().bajty.size)))
    }

    @Test
    fun visiciZapisDotazuJeNepotvrzenoAUlohaDobehne() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true))
        s.spojeni.priZapisu = { _, blok -> if (blok.contentEquals(EscPos.dotazStavu())) awaitCancellation() }
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(h.nepotvrzenyKonec)
        assertTrue(currentTime >= Odesilac.WATCHDOG_MS)
        assertEquals(1, s.spojeni.zavreno)
        assertEquals(1, s.vydavatel.volani)
    }

    @Test
    fun zahlceniCiziBajtyDaNepotvrzenoAHotovo() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true))
        s.prijem.zahlcovatPoDotazu = true
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(h.nepotvrzenyKonec)
        assertEquals(CekaniNaKonec.BUFFER_B, s.prijem.nejvetsiCil)
    }

    @Test
    fun nepotvrzenyKonecNespustiDalsiTisk() = runTest {
        val s = S(this, testProfil().copy(potvrzujeKonec = true), odpovida = false)
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(h.nepotvrzenyKonec)
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(1, s.vydavatel.volani)
        assertEquals(1, s.denik.udalosti.count { it == "pripoj" })
    }

    @Test
    fun logObsahujeJenPoctyAVysledekNikdyBajty() = runTest {
        val s = S(this)
        s.prijem.samovolne = byteArrayOf(0x55, 0x66)
        assertIs<StavTisku.Hotovo>(tisk(s))
        val konec = s.log.zpravy.single { "konec" in it }
        assertTrue("POTVRZENO" in konec && "prijato=3" in konec && "cekaniMs=" in konec, konec)
        assertFalse(s.log.zpravy.any { "0x" in it }, s.log.zpravy.toString())
    }

    private companion object {
        /** Výplň (10 bloků po 256 B) a `ESC @`: první blok dat má pořadí 11. */
        const val PRVNI_BLOK_DAT = 11
    }

    private fun ByteArray.indexOfSubsequence(vzor: ByteArray): Int =
        (0..size - vzor.size).firstOrNull { i -> vzor.indices.all { this[i + it] == vzor[it] } } ?: -1
}
