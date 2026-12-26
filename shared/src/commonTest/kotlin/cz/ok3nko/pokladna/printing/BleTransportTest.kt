package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** BLE transport (docs/47 kap. 5.1, 13.6) nad falešnou platformou: MTU, cíl, chyby, hledání, log bez adres. */
@OptIn(ExperimentalCoroutinesApi::class)
class BleTransportTest {
    /** Odebrané oprávnění (`SecurityException` je jen na JVM, test běží i na iOS). */
    private class OdebraneOpravneni : Exception()

    private class Zaznam : LogWriter() {
        val zpravy = mutableListOf<String>()

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zpravy += "$tag $message"
        }
    }

    private class FakePeriferie : PeriferieBle {
        var charakteristik = listOf(
            GattCharakteristika(ZNAMA_SLUZBA, ZNAMA_CHAR, true, true, true),
        )
        var priPripojeni: suspend (Int?) -> Unit = {}
        var priZapisu: suspend (ByteArray) -> Unit = {}
        var vyzadanoMtu: Int? = -1
        var priorita = 0
        var zavreno = 0
        var priZavreni: suspend () -> Unit = {}
        val zapsano = mutableListOf<Pair<BleCil, ByteArray>>()
        override val mtu: Int? = 23

        override suspend fun pripoj(mtu: Int?) {
            vyzadanoMtu = mtu
            priPripojeni(mtu)
        }

        override fun charakteristiky() = charakteristik

        override suspend fun maxZapis(sOdezvou: Boolean) = if (sOdezvou) 180 else 182

        override fun vysokaPriorita(): Boolean {
            priorita++
            return true
        }

        override suspend fun zapis(cil: BleCil, data: ByteArray) {
            priZapisu(data)
            zapsano += cil to data
        }

        override suspend fun zavri() {
            zavreno++
            priZavreni()
        }
    }

    private class FakePlatforma : PlatformaBle {
        val periferie = FakePeriferie()
        var vratit: suspend (ProfilTiskarny) -> PeriferieBle? = { periferie }
        var zdroj: Flow<InzeratBle> = flow { awaitCancellation() }
        var sken = 0

        override fun inzeraty(): Flow<InzeratBle> = flow {
            sken++
            zdroj.collect { emit(it) }
        }

        override suspend fun periferie(p: ProfilTiskarny) = vratit(p)
    }

    private val log = Zaznam()
    private val platforma = FakePlatforma()
    private val transport = BleTransport(platforma, Logger(loggerConfigInit(log)))
    private val profil = testProfil(DruhPripojeni.BLE, overeno = false).copy(adresa = ADRESA, nazev = "Moje PTP")

    @Test
    fun vychoziBlokNezadaMtuAVybereZnamouCharakteristikuSOdezvou() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        assertNull(platforma.periferie.vyzadanoMtu, "20 B se vejde do výchozího MTU 23")
        assertEquals(BleCil(ZNAMA_SLUZBA, ZNAMA_CHAR, sOdezvou = true), ok.zjistenyBle)
        assertEquals(180, ok.maxZapisB)
        assertEquals(1, platforma.periferie.priorita)
        assertNull(ok.spojeni.prijem, "BLE z tiskárny nečte")
        assertEquals(0, platforma.periferie.zavreno)
    }

    @Test
    fun vetsiBlokZadaMtuSHlavickouAtt() = runTest {
        transport.pripoj(profil.copy(paketB = 180))
        assertEquals(183, platforma.periferie.vyzadanoMtu)
        transport.pripoj(profil.copy(paketB = 360))
        assertEquals(363, platforma.periferie.vyzadanoMtu)
        transport.pripoj(profil.copy(paketB = ProfilTiskarny.PAKET_MAX))
        assertEquals(ProfilTiskarny.PAKET_MAX + BleTransport.HLAVICKA_ATT, platforma.periferie.vyzadanoMtu)
        assertTrue(ProfilTiskarny.PAKET_MAX + BleTransport.HLAVICKA_ATT <= BleTransport.MTU_MAX)
    }

    @Test
    fun ulozenyCilZustavaDokudHoTiskarnaNabizi() = runTest {
        val bezOdezvy = BleCil(ZNAMA_SLUZBA, ZNAMA_CHAR, sOdezvou = false)
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil.copy(ble = bezOdezvy)))
        assertEquals(bezOdezvy, ok.zjistenyBle)
        assertEquals(182, ok.maxZapisB)
    }

    @Test
    fun bezZapisovatelneCharakteristikyNekompatibilniAZavre() = runTest {
        platforma.periferie.charakteristik = listOf(
            GattCharakteristika(
                "00001800-0000-1000-8000-00805f9b34fb",
                "00002a00-0000-1000-8000-00805f9b34fb",
                true,
                false,
                false,
            ),
        )
        assertEquals(VysledekPripojeni.Nekompatibilni, transport.pripoj(profil))
        assertEquals(1, platforma.periferie.zavreno)
    }

    @Test
    fun chybaPripojeniIRuntimeKnihovnyJeNedostupnaAZavre() = runTest {
        platforma.periferie.priPripojeni = { throw IllegalStateException("GATT 133 $ADRESA") }
        assertEquals(VysledekPripojeni.Nedostupna, transport.pripoj(profil))
        assertEquals(1, platforma.periferie.zavreno)
        assertTrue(log.zpravy.none { ADRESA in it || "133" in it }, "do logu jen typ výjimky")
    }

    @Test
    fun neplatnaAdresaNekompatibilniAChybaPlatformyJenTyp() = runTest {
        platforma.vratit = { null }
        assertEquals(VysledekPripojeni.Nekompatibilni, transport.pripoj(profil))
        platforma.vratit = { throw OdebraneOpravneni() }
        assertEquals(VysledekPripojeni.Chyba("OdebraneOpravneni"), transport.pripoj(profil))
    }

    @Test
    fun zruseniBehemPripojeniZavreAProbubla() = runTest {
        val vstup = CompletableDeferred<Unit>()
        platforma.periferie.priPripojeni = {
            vstup.complete(Unit)
            awaitCancellation()
        }
        val uloha = launch { transport.pripoj(profil) }
        vstup.await()
        uloha.cancel()
        uloha.join()
        assertEquals(1, platforma.periferie.zavreno)
    }

    @Test
    fun chybaZapisuNeniRuntimeException() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        platforma.periferie.priZapisu = { throw IllegalStateException("GattRequestRejected") }
        assertFailsWith<ChybaSpojeniBle> { ok.spojeni.zapis(ByteArray(20)) }
    }

    @Test
    fun zapisBezOdezvyDo5sJeChybaSpojeni() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        platforma.periferie.priZapisu = { awaitCancellation() }
        val chyba = runCatching { ok.spojeni.zapis(ByteArray(20)) }.exceptionOrNull()
        assertIs<ChybaSpojeniBle>(chyba)
        assertEquals(5_000L, testScheduler.currentTime)
    }

    @Test
    fun zapisJdeZrusitAZapisujeNaVybranyCil() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        ok.spojeni.zapis(byteArrayOf(1, 2))
        assertEquals(ok.zjistenyBle, platforma.periferie.zapsano.single().first)
        platforma.periferie.priZapisu = { awaitCancellation() }
        val uloha = launch { ok.spojeni.zapis(ByteArray(20)) }
        runCurrent()
        uloha.cancel()
        uloha.join()
        assertTrue(uloha.isCancelled)
        ok.spojeni.zavri()
        assertEquals(1, platforma.periferie.zavreno)
    }

    @Test
    fun hledaniSkryjeBezNazvuKromeTiskarnyAOznaciZnamouSluzbu() = runTest {
        platforma.zdroj = flow {
            emit(InzeratBle("AA:BB:CC:DD:EE:01", "PTP-II", -60, listOf(ZNAMA_SLUZBA.uppercase())))
            emit(InzeratBle("AA:BB:CC:DD:EE:02", null, -40, emptyList()))
            emit(InzeratBle("AA:BB:CC:DD:EE:03", "", -50, listOf(ZNAMA_SLUZBA)))
            emit(InzeratBle("AA:BB:CC:DD:EE:04", "Hodinky\u202E", -30, emptyList()))
            // další inzerát známého zařízení bez názvu ho neskryje
            emit(InzeratBle("AA:BB:CC:DD:EE:04", null, -35, emptyList()))
            awaitCancellation()
        }
        val posledni = transport.kandidati(8_000).toList().last()
        assertEquals(listOf("…01", "…03", "…04"), posledni.map { "…" + it.adresa.takeLast(2) })
        assertTrue(posledni[0].pravdepodobneTiskarna && posledni[1].pravdepodobneTiskarna)
        assertFalse(posledni[2].pravdepodobneTiskarna)
        assertEquals("Hodinky", posledni[2].nazev)
        assertTrue(posledni.all { it.druh == DruhPripojeni.BLE })
        assertEquals(8_000L, testScheduler.currentTime, "hledání skončí po zadané době")
    }

    @Test
    fun poradiNalezenychSeSeSignalemNemeni() = runTest {
        platforma.zdroj = flow {
            emit(InzeratBle("AA:BB:CC:DD:EE:01", "Prvni", -80, emptyList()))
            emit(InzeratBle("AA:BB:CC:DD:EE:02", "Druhy", -40, emptyList()))
            emit(InzeratBle("AA:BB:CC:DD:EE:01", "Prvni", -20, emptyList()))
        }
        val posledni = transport.kandidati(1_000).toList().last()
        assertEquals(listOf("Prvni", "Druhy"), posledni.map { it.nazev })
    }

    @Test
    fun chybaHledaniProbublaDoToku() = runTest {
        platforma.zdroj = flow { throw OdebraneOpravneni() }
        assertFailsWith<OdebraneOpravneni> { transport.kandidati(8_000).toList() }
    }

    @Test
    fun pripojeniZastaviBeziciHledani() = runTest {
        val zdroj = MutableSharedFlow<InzeratBle>()
        platforma.zdroj = zdroj
        var skoncilo = false
        var vysledek: Result<Unit>? = null
        val sber = launch {
            try {
                vysledek = runCatching { transport.kandidati(60_000).collect {} }
            } finally {
                skoncilo = true
            }
        }
        runCurrent()
        assertEquals(1, platforma.sken)
        transport.pripoj(profil)
        advanceUntilIdle()
        assertTrue(skoncilo, "hledání skončilo před připojením")
        assertTrue(sber.isCompleted)
        // sběratel (ViewModel) dostane běžný konec toku, ne zrušení: UI neukáže „Hledání se nepodařilo“
        assertTrue(vysledek!!.isSuccess, "$vysledek")
        assertTrue(testScheduler.currentTime < 60_000L)
    }

    @Test
    fun logBezAdresyNazvuADat() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil.copy(paketB = 180)))
        ok.spojeni.zapis(byteArrayOf(0x1B, 0x40))
        ok.spojeni.zavri()
        advanceTimeBy(1)
        assertTrue(log.zpravy.any { "mtu=23" in it && "vyzadano=183" in it && "priorita=HIGH" in it }, "${log.zpravy}")
        assertTrue(log.zpravy.none { ADRESA in it || "Moje PTP" in it || ZNAMA_SLUZBA in it })
    }

    @Test
    fun zastavHledaniBezBezicihoHledaniSeVratiAHledaniPakJede() = runTest {
        transport.zastavHledani()
        assertEquals(0, platforma.sken)
        platforma.zdroj = flow { emit(InzeratBle("AA:BB:CC:DD:EE:01", "Tisk", -50, emptyList())) }
        assertEquals(1, transport.kandidati(1_000).toList().last().size)
    }

    @Test
    fun dveSoubezneHledaniZastaviJedenZastavHledani() = runTest {
        platforma.zdroj = MutableSharedFlow()
        val skoncila = mutableListOf<Int>()
        val a = launch {
            try {
                transport.kandidati(60_000).collect {}
            } finally {
                skoncila += 1
            }
        }
        val b = launch {
            try {
                transport.kandidati(60_000).collect {}
            } finally {
                skoncila += 2
            }
        }
        runCurrent()
        assertEquals(2, platforma.sken)
        transport.zastavHledani()
        runCurrent()
        assertEquals(listOf(1, 2), skoncila.sorted())
        assertTrue(a.isCompleted && b.isCompleted)
        assertTrue(testScheduler.currentTime < 60_000L)
    }

    @Test
    fun zastavHledaniPoDobehnutiHledaniNicNedelaAHledaniJdeZnovu() = runTest {
        platforma.zdroj = flow { emit(InzeratBle("AA:BB:CC:DD:EE:01", "Tisk", -50, emptyList())) }
        transport.kandidati(1_000).toList()
        transport.zastavHledani()
        assertEquals(1, transport.kandidati(1_000).toList().last().size)
    }

    @Test
    fun hledaniBezInzeratuSkonciPoZadaneDobe() = runTest {
        assertTrue(transport.kandidati(3_000).toList().isEmpty())
        assertEquals(3_000L, testScheduler.currentTime)
    }

    @Test
    fun zavreniPeriferiePoChybePripojeniKteraVisiNezdrziVysledekDel5s() = runTest {
        platforma.periferie.priPripojeni = { throw IllegalStateException() }
        platforma.periferie.priZavreni = { awaitCancellation() }
        assertEquals(VysledekPripojeni.Nedostupna, transport.pripoj(profil))
        assertEquals(1, platforma.periferie.zavreno)
        assertEquals(5_000L, testScheduler.currentTime)
    }

    @Test
    fun zavreniKtereSelzeNezmeniVysledekPripojeni() = runTest {
        platforma.periferie.priZavreni = { throw IllegalStateException("GATT $ADRESA") }
        platforma.periferie.priPripojeni = { throw IllegalStateException() }
        assertEquals(VysledekPripojeni.Nedostupna, transport.pripoj(profil))
        platforma.periferie.priPripojeni = {}
        platforma.periferie.charakteristik = emptyList()
        assertEquals(VysledekPripojeni.Nekompatibilni, transport.pripoj(profil))
        assertEquals(2, platforma.periferie.zavreno)
        assertTrue(log.zpravy.none { ADRESA in it })
    }

    @Test
    fun zruseniKdyzZavreniVisiSkonciNejpozdejiPo5s() = runTest {
        val vstup = CompletableDeferred<Unit>()
        platforma.periferie.priPripojeni = {
            vstup.complete(Unit)
            awaitCancellation()
        }
        platforma.periferie.priZavreni = { awaitCancellation() }
        val uloha = launch { transport.pripoj(profil) }
        vstup.await()
        uloha.cancel()
        uloha.join()
        assertTrue(uloha.isCancelled)
        assertEquals(1, platforma.periferie.zavreno)
        assertEquals(5_000L, testScheduler.currentTime)
    }

    @Test
    fun uspesnyVysledekOkSeNezavreDokudHoNezavreSpojeni() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        advanceUntilIdle()
        assertEquals(0, platforma.periferie.zavreno)
        assertEquals(0L, testScheduler.currentTime)
        ok.spojeni.zavri()
        assertEquals(1, platforma.periferie.zavreno)
    }

    @Test
    fun zavreniSpojeniKtereSelzeJeChybaSpojeni() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        platforma.periferie.priZavreni = { throw IllegalStateException() }
        assertFailsWith<ChybaSpojeniBle> { ok.spojeni.zavri() }
    }

    @Test
    fun zapisKterySeVratiTesnePred5sNeniChyba() = runTest {
        val ok = assertIs<VysledekPripojeni.Ok>(transport.pripoj(profil))
        platforma.periferie.priZapisu = { delay(4_999) }
        ok.spojeni.zapis(ByteArray(20))
        assertEquals(1, platforma.periferie.zapsano.size)
        assertEquals(4_999L, testScheduler.currentTime)
    }

    @Test
    fun chybaPlatformyNeboNeplatnaAdresaNezavirajiNicCoNevzniklo() = runTest {
        platforma.vratit = { throw IllegalStateException() }
        assertEquals(VysledekPripojeni.Chyba("IllegalStateException"), transport.pripoj(profil))
        platforma.vratit = { null }
        assertEquals(VysledekPripojeni.Nekompatibilni, transport.pripoj(profil))
        assertEquals(0, platforma.periferie.zavreno)
    }

    @Test
    fun hledaniSkonciDrivNezPlatformaVytvoriPeriferii() = runTest {
        var sken = false
        platforma.zdroj = flow {
            try {
                sken = true
                awaitCancellation()
            } finally {
                sken = false
            }
        }
        launch { transport.kandidati(60_000).collect {} }
        runCurrent()
        assertTrue(sken)
        var skenPriVytvoreni: Boolean? = null
        platforma.vratit = {
            skenPriVytvoreni = sken
            null
        }
        transport.pripoj(profil)
        assertEquals(false, skenPriVytvoreni, "sken skončil dřív, než platforma vytváří periferii")
    }

    private companion object {
        const val ADRESA = "12:34:56:78:9A:BC"
        const val ZNAMA_SLUZBA = "e7810a71-73ae-499d-8c15-faa9aef0c3f2"
        const val ZNAMA_CHAR = "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"
    }
}
