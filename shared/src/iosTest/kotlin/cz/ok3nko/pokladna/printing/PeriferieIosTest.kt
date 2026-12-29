@file:OptIn(ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.printing

import com.juul.kable.PlatformAdvertisement
import com.juul.kable.Scanner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/** Periferie iOS a její napojení na `BleTransport` a tiskovou službu bez CoreBluetooth (docs/53 kap. 6.2). */
class PeriferieIosTest {
    private val cil = BleCil("0000ff00-0000-1000-8000-00805f9b34fb", "0000ff02-0000-1000-8000-00805f9b34fb", false)
    private val uuid = "1b0e8c4a-3d9f-4f6e-9b2a-7c1d2e3f4a5b"
    private val profil = ProfilTiskarny(
        druh = DruhPripojeni.BLE,
        adresa = uuid,
        nazev = "x",
        prodlevaMs = 0,
        ble = cil,
        overeno = true,
    )

    private inner class FakeKable : PeriferieKable {
        override var spojena = false
        var pripojVyjimka: Exception? = null
        var zapisu = 0
        var trvaniZapisuMs = 0L
        var priZapisu: (poradi: Int) -> Unit = {}

        override suspend fun pripoj() {
            pripojVyjimka?.let { throw it }
            spojena = true
        }

        override fun charakteristiky() =
            listOf(GattCharakteristika(cil.sluzba, cil.charakteristika, false, true, false))

        var maxSOdezvou = 182
        var maxBezOdezvy = 182

        override suspend fun maxZapis(sOdezvou: Boolean) = if (sOdezvou) maxSOdezvou else maxBezOdezvy

        override suspend fun zapis(cil: BleCil, data: ByteArray) {
            delay(trvaniZapisuMs)
            priZapisu(zapisu++)
        }

        override suspend fun zavri() {
            spojena = false
        }
    }

    private val kable = FakeKable()
    private var vytvorenoZInzeratu: PlatformAdvertisement? = null
    private var vytvorenoProUuid: Uuid? = null
    private var skenu = 0

    /** Hledání, které nic nenajde. */
    private val prazdnyScanner = object : Scanner<PlatformAdvertisement> {
        override val advertisements: Flow<PlatformAdvertisement> = flow {
            skenu++
            awaitCancellation()
        }
    }

    private val platforma = PlatformaBleIos(
        central = CentralBluetooth(opravneniSystemu = { OpravneniBt.POVOLENO }, tovarna = { Any() }),
        skener = { prazdnyScanner },
        periferieKable = { inzerat, id, _ ->
            vytvorenoZInzeratu = inzerat
            vytvorenoProUuid = id
            kable
        },
    )
    private val transport = BleTransport(platforma)

    @Test
    fun bezInzeratuSeVytvoriPodleUuidPoPetiSekundach() = runTest {
        assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        assertNull(vytvorenoZInzeratu)
        assertEquals(Uuid.parse(uuid), vytvorenoProUuid)
        assertEquals(1, skenu)
        assertEquals(5_000L, currentTime)
    }

    @Test
    fun maxZapisSOdezvouJeMensiZObouHodnot() = runTest {
        val periferie = PeriferieIos(kable)
        kable.maxSOdezvou = 512
        assertEquals(182, periferie.maxZapis(sOdezvou = true), "CoreBluetooth hlásí 512 bez ohledu na MTU")
        assertEquals(182, periferie.maxZapis(sOdezvou = false))
        kable.maxSOdezvou = 100
        assertEquals(100, periferie.maxZapis(sOdezvou = true))
        assertEquals(182, periferie.maxZapis(sOdezvou = false))
    }

    @Test
    fun neznameUuidJeNedostupna() = runTest {
        kable.pripojVyjimka = NoSuchElementException("Peripheral with UUID x not found")
        assertEquals(VysledekPripojeni.Nedostupna, transport.pripoj(profil))
    }

    @Test
    fun odpojeniBehemZapisuJeChybaSpojeni() = runTest {
        val spojeni = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil)).spojeni
        spojeni.zapis(byteArrayOf(1))
        assertTrue(spojeni.spojeno)
        kable.priZapisu = { kable.spojena = false }
        assertFailsWith<ChybaSpojeniBle> { spojeni.zapis(byteArrayOf(2)) }
        assertTrue(!spojeni.spojeno)
    }

    @Test
    fun poOdpojeniSeUzNezapisuje() = runTest {
        val spojeni = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil)).spojeni
        kable.spojena = false
        assertFailsWith<ChybaSpojeniBle> { spojeni.zapis(byteArrayOf(1)) }
        assertEquals(0, kable.zapisu)
    }

    @Test
    fun zapisDeleNezPetSekundJeChyba() = runTest {
        val spojeni = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil)).spojeni
        kable.trvaniZapisuMs = BleTransport.ZAPIS_MS + 1_000
        assertFailsWith<ChybaSpojeniBle> { spojeni.zapis(byteArrayOf(1)) }
    }

    @Test
    fun limitKableJeDelsiNezLimitZapisu() {
        assertTrue(CEKANI_NA_VOLNO_KABLE.inWholeMilliseconds > BleTransport.ZAPIS_MS)
    }

    private fun TestScope.sluzba(uloziste: FakeUloziste, nezhasinat: (Boolean) -> Unit = {}) = TiskovaSluzba(
        transporty = listOf(transport),
        uloziste = uloziste,
        zamek = ZamekTiskuIos(nezhasinat = nezhasinat),
        kreslic = FakeKreslic(),
        vydavatel = FakeVydavatel(),
        podminky = FakePodminky(),
        textyStranky = { testTextyStranky() },
        scope = this,
        cas = testScheduler.timeSource,
    )

    @Test
    fun uspesnyTiskJeHotovoADisplejSeUvolni() = runTest {
        val uloziste = FakeUloziste(profil)
        val displej = mutableListOf<Boolean>()
        val sluzba = sluzba(uloziste) { displej += it }
        sluzba.tiskni(testZadani())
        advanceUntilIdle()
        assertIs<StavTisku.Hotovo>(sluzba.stav.value)
        assertContentEquals(listOf(true, false).toBooleanArray(), displej.toBooleanArray())
        assertEquals(false, uloziste.profil?.mozneRozpracovano)
    }

    @Test
    fun odpojeniUprostredDaPreruseno() = runTest {
        val uloziste = FakeUloziste(profil)
        val displej = mutableListOf<Boolean>()
        kable.priZapisu = { if (it == 2) kable.spojena = false }
        val sluzba = sluzba(uloziste) { displej += it }
        sluzba.tiskni(testZadani())
        advanceUntilIdle()
        assertEquals(ChybaTisku.PRERUSENO, assertIs<StavTisku.Chyba>(sluzba.stav.value).druh)
        assertEquals(listOf(true, false), displej, "uvolní se i po chybě")
        assertEquals(true, uloziste.profil?.mozneRozpracovano)
    }

    @Test
    fun odpojeniPoPoslednimBlokuNeniHotovo() = runTest {
        val uloziste = FakeUloziste(profil)
        val sluzba = sluzba(uloziste)
        launch {
            sluzba.stav.first { it is StavTisku.Dotisk }
            kable.spojena = false
        }
        sluzba.tiskni(testZadani())
        advanceUntilIdle()
        val chyba = assertIs<StavTisku.Chyba>(sluzba.stav.value)
        assertEquals(ChybaTisku.PRERUSENO, chyba.druh)
        assertEquals(true, chyba.vydaniZapsano)
        assertEquals(true, uloziste.profil?.mozneRozpracovano, "další výtisk začne výplní")
    }
}
