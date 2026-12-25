package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import com.juul.kable.PlatformAdvertisement
import com.juul.kable.Scanner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Hledání tiskárny podle UUID před připojením (docs/53 kap. 6.4). Připojení se netestuje: Kable `Peripheral` by
 * vytvořil skutečný `CBCentralManager`, proto žádný test nevolá `PeriferieBle.pripoj`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlatformaBleIosTest {
    private class Zaznam : LogWriter() {
        val zpravy = mutableListOf<String>()

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zpravy += "$tag $message ${throwable?.message.orEmpty()}"
        }
    }

    private val adresa = "1b0e8c4a-3d9f-4f6e-9b2a-7c1d2e3f4a5b"
    private val profil = ProfilTiskarny(
        druh = DruhPripojeni.BLE,
        adresa = adresa,
        nazev = "Tajný stánek",
        overeno = true,
        ble = TEST_BLE_CIL,
    )

    private var opravneni = OpravneniBt.POVOLENO
    private var centralu = 0
    private var skeneru = 0
    private var ukonceno = 0
    private val zaznam = Zaznam()
    private val log = Logger(loggerConfigInit(zaznam, minSeverity = Severity.Verbose), "test")
    private val central = CentralBluetooth(opravneniSystemu = { opravneni }, tovarna = { centralu++ })

    private fun platforma(inzeraty: Flow<PlatformAdvertisement>) = PlatformaBleIos(central, log) {
        skeneru++
        object : Scanner<PlatformAdvertisement> {
            override val advertisements = inzeraty.onCompletion { ukonceno++ }
        }
    }

    private fun nicNenajde(): Flow<PlatformAdvertisement> = flow { awaitCancellation() }

    @Test
    fun nenalezenaTiskarnaPoPetiSekundachVratiPeriferiiPodleUuid() = runTest {
        val hledani = async { platforma(nicNenajde()).periferie(profil) }
        advanceTimeBy(4_999)
        assertFalse(hledani.isCompleted)
        advanceTimeBy(2)
        runCurrent()
        assertTrue(hledani.isCompleted)
        assertNotNull(hledani.await(), "připojení ji ohlásí jako nedostupnou, ne „nekompatibilní“")
        assertEquals(1, ukonceno, "hledání se po vypršení zastaví")
        assertEquals(1, centralu)
    }

    @Test
    fun skoncenyNeboVadnySkenNecekaANeprozradiAdresu() = runTest {
        assertNotNull(platforma(emptyFlow()).periferie(profil))
        assertNotNull(platforma(flow { error("chyba $adresa Tajný stánek") }).periferie(profil))
        assertEquals(0, currentTime)
        assertTrue(zaznam.zpravy.any { "IllegalStateException" in it }, "${zaznam.zpravy}")
        assertFalse(zaznam.zpravy.any { adresa in it || "Tajný" in it }, "${zaznam.zpravy}")
    }

    @Test
    fun zruseniBehemHledaniZastaviSkenANevratiPeriferii() = runTest {
        val hledani = async { platforma(nicNenajde()).periferie(profil) }
        advanceTimeBy(1_000)
        hledani.cancel()
        runCurrent()
        assertTrue(hledani.isCancelled)
        assertEquals(1, ukonceno)
        assertTrue(zaznam.zpravy.isEmpty(), "zrušení není chyba: ${zaznam.zpravy}")
    }

    @Test
    fun neplatnaUlozenaAdresaNehledaANesahneNaBluetooth() = runTest {
        for (spatna in listOf("", "nesmysl", "00:11:22:AA:BB:CC", adresa.dropLast(1), "$adresa ")) {
            assertNull(platforma(nicNenajde()).periferie(profil.copy(adresa = spatna)), "„$spatna“")
        }
        assertEquals(0, skeneru)
        assertEquals(0, centralu)
        assertNotNull(platforma(emptyFlow()).periferie(profil.copy(adresa = adresa.uppercase())), "velká písmena")
    }

    @Test
    fun nepripojenaPeriferieNicNezapiseAJdeZavrit() = runTest {
        val p = assertNotNull(platforma(emptyFlow()).periferie(profil))
        assertTrue(p.charakteristiky().isEmpty())
        assertFailsWith<ChybaSpojeniBle> { p.maxZapis(true) }
        assertFailsWith<ChybaSpojeniBle> { p.zapis(TEST_BLE_CIL, ByteArray(20)) }
        assertFalse(p.vysokaPriorita())
        assertNull(p.mtu)
        p.zavri()
    }

    @Test
    fun hledaniVOkoliVytvoriVlastniCentralJenSOpravnenim() {
        for (o in listOf(OpravneniBt.NEURCENO, OpravneniBt.ZAKAZANO, OpravneniBt.OMEZENO)) {
            opravneni = o
            platforma(emptyFlow()).inzeraty()
            assertEquals(0, centralu, "$o")
        }
        opravneni = OpravneniBt.POVOLENO
        platforma(emptyFlow()).inzeraty()
        assertEquals(1, centralu)
    }

    private fun TestScope.sluzba(vydavatel: FakeVydavatel) = TiskovaSluzba(
        transporty = listOf(BleTransport(platforma(nicNenajde()), log)),
        uloziste = FakeUloziste(profil),
        zamek = ZamekTiskuIos(),
        kreslic = FakeKreslic(),
        vydavatel = vydavatel,
        podminky = FakePodminky(),
        textyStranky = { testTextyStranky() },
        scope = this,
        cas = testTimeSource,
        logger = log,
    )

    @Test
    fun zrusTiskuBehemHledaniSkonciZrusenoBezVydani() = runTest {
        val vydavatel = FakeVydavatel()
        val sluzba = sluzba(vydavatel)
        assertTrue(sluzba.tiskni(testZadani()))
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(1, skeneru, "hledá se")
        sluzba.zrus()
        advanceUntilIdle()
        assertEquals(ChybaTisku.ZRUSENO, assertIs<StavTisku.Chyba>(sluzba.stav.value).druh)
        assertEquals(1, ukonceno)
        assertEquals(0, vydavatel.volani)
        assertTrue(currentTime < 5_000, "nečeká na konec hledání: $currentTime")
    }
}
