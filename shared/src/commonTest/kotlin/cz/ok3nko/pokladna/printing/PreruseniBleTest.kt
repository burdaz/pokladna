package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Odpojení tiskárny uprostřed zápisu přes skutečný [BleTransport] (ne fake transport): výsledek tisku, rozpracovaný
 * stav profilu, zavření a log bez adresy a názvu (docs/53 kap. 6.3, 6.4).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PreruseniBleTest {
    private class Zaznam : LogWriter() {
        val zpravy = mutableListOf<String>()

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zpravy += "$tag $message ${throwable?.message.orEmpty()}"
        }
    }

    private class Periferie(private val priZapisu: suspend (poradi: Int) -> Unit) : PeriferieBle {
        var zapisu = 0
        var zavreno = 0
        override val mtu: Int? = null

        override suspend fun pripoj(mtu: Int?) = Unit

        override fun charakteristiky() =
            listOf(GattCharakteristika(TEST_BLE_CIL.sluzba, TEST_BLE_CIL.charakteristika, true, false, false))

        override suspend fun maxZapis(sOdezvou: Boolean) = 180

        override fun vysokaPriorita() = false

        override suspend fun zapis(cil: BleCil, data: ByteArray) = priZapisu(zapisu++)

        override suspend fun zavri() {
            zavreno++
        }
    }

    private val adresa = "1b0e8c4a-3d9f-4f6e-9b2a-7c1d2e3f4a5b"
    private val zaznam = Zaznam()

    private fun TestScope.over(priOdpojeni: suspend () -> Unit) {
        val periferie = Periferie { if (it == 2) priOdpojeni() }
        val platforma = object : PlatformaBle {
            override fun inzeraty(): Flow<InzeratBle> = emptyFlow()

            override suspend fun periferie(p: ProfilTiskarny) = periferie
        }
        val log = Logger(loggerConfigInit(zaznam, minSeverity = Severity.Verbose), "test")
        val profil = testProfilBle().copy(adresa = adresa, nazev = "Tajný stánek", paketB = 20)
        val uloziste = FakeUloziste(profil)
        val vydavatel = FakeVydavatel()
        val sluzba = TiskovaSluzba(
            transporty = listOf(BleTransport(platforma, log)),
            uloziste = uloziste,
            zamek = FakeZamek(),
            kreslic = FakeKreslic(),
            vydavatel = vydavatel,
            podminky = FakePodminky(),
            textyStranky = { testTextyStranky() },
            scope = this,
            cas = testTimeSource,
            logger = log,
        )
        assertTrue(sluzba.tiskni(testZadani()))
        advanceUntilIdle()
        val konec = assertIs<StavTisku.Chyba>(sluzba.stav.value)
        assertEquals(ChybaTisku.PRERUSENO, konec.druh)
        assertEquals(true, konec.vydaniZapsano, "vydání už je zapsané")
        assertEquals(1, vydavatel.volani)
        assertEquals(true, uloziste.profil?.mozneRozpracovano, "další úloha začne výplní")
        assertEquals(1, periferie.zavreno)
        assertEquals(3, periferie.zapisu, "po chybě se už nezapisuje")
        assertFalse(zaznam.zpravy.any { adresa in it || "Tajný" in it }, "${zaznam.zpravy}")
    }

    @Test
    fun vyjimkaKnihovnyPriZapisuJePreruseno() = runTest {
        over { throw IllegalStateException("Disconnected $adresa Tajný stánek") }
    }

    @Test
    fun zruseniOdKnihovnyPriOdpojeniJePreruseno() = runTest {
        over { throw CancellationException("Connection lost $adresa") }
    }

    @Test
    fun zapisKteryPoOdpojeniNeodpoviJePreruseno() = runTest {
        over { awaitCancellation() }
    }
}
