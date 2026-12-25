package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Kritické cesty stavového automatu (docs/47 kap. 8.2, 8.3); hlavní průchody jsou v [TiskovaSluzbaTest]. */
@OptIn(ExperimentalCoroutinesApi::class)
class TiskovaSluzbaKritickeTest {
    private class Zaznam : LogWriter() {
        val zpravy = mutableListOf<String>()
        val vyjimky = mutableListOf<Throwable>()

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zpravy += "$tag $message"
            throwable?.let { vyjimky += it }
        }
    }

    private class S(
        test: TestScope,
        profil: ProfilTiskarny? = testProfilBle(),
        scope: CoroutineScope = test,
        transporty: (FakeTransport) -> List<TransportTisku> = { listOf(it) },
    ) {
        val denik = DenikTisku()
        val transport = FakeTransport(profil?.druh ?: DruhPripojeni.SPP, denik)
            .also { if (profil?.ble == TEST_BLE_CIL) it.zjistenyBle = TEST_BLE_CIL }
        val spojeni = transport.spojeni
        val uloziste = FakeUloziste(profil)
        val zamek = FakeZamek(denik)
        val kreslic = FakeKreslic()
        val vydavatel = FakeVydavatel(denik)
        val podminky = FakePodminky()
        val log = Zaznam()
        var texty: suspend () -> TextyZkusebniStranky = { testTextyStranky() }
        val sluzba = TiskovaSluzba(
            transporty = transporty(transport),
            uloziste = uloziste,
            zamek = zamek,
            kreslic = kreslic,
            vydavatel = vydavatel,
            podminky = podminky,
            textyStranky = { texty() },
            scope = scope,
            cas = test.testTimeSource,
            logger = Logger(loggerConfigInit(log), "test"),
        )
        val stav get() = sluzba.stav.value

        /** Spojení zavřeno právě [spojeno]krát a každý zámek uvolněn. */
        fun overUklid(popis: String = "", spojeno: Int = 1) {
            assertEquals(spojeno, spojeni.zavreno, "zavřeno $popis")
            assertEquals(denik.udalosti.count { it == "zamek" }, denik.udalosti.count { it == "odemceno" }, popis)
        }

        /** Všechny porty zase fungují. */
        fun oprav() {
            uloziste.vyjimkaNacti = null
            podminky.vyjimka = null
            zamek.vyjimka = null
            kreslic.priPlanu = {}
            kreslic.pruh = { w, _, h -> ByteArray(w / 8 * h) { 0x55 } }
            spojeni.priZapisu = { _, _ -> }
            transport.priPripojeni = { VysledekPripojeni.Ok(spojeni, TEST_BLE_CIL, 512, null) }
        }
    }

    private fun TestScope.tisk(s: S, z: ZadaniTisku = testZadani()): StavTisku {
        assertTrue(s.sluzba.tiskni(z))
        advanceUntilIdle()
        return s.stav
    }

    /** Rezerva před zavřením BLE (4 kB/s, bez prodlev): data úlohy bez úvodního `ESC @`. */
    private fun rezervaMs(s: S): Long = (s.spojeni.data.size - EscPos.init().bajty.size) * 1_000L / 4_000

    private fun overChybu(stav: StavTisku, druh: ChybaTisku, zapsano: Boolean, popis: String = "") {
        val c = assertIs<StavTisku.Chyba>(stav, popis)
        assertEquals(druh to zapsano, c.druh to c.vydaniZapsano, popis)
    }

    private class Odpojeno : Exception()

    private fun jeInit(b: ByteArray) = b.contentEquals(EscPos.init().bajty)

    private fun vydana(u: Uctenka = testUctenka(), zaznamenano: Boolean = true, jeKopie: Boolean = false) =
        VysledekUctenky.Ok(VydanaUctenka(u, if (zaznamenano) 1 else null, zaznamenano, jeKopie))

    // --- pořadí a vydání

    @Test
    fun vydejAzPoDokoncenemResetuAPredDaty() = runTest {
        val s = S(this)
        val vydanoPriZapisu = mutableListOf<Int>()
        s.spojeni.priZapisu = { _, _ ->
            delay(100)
            vydanoPriZapisu += s.vydavatel.volani
        }
        var blokuPriVydani = -1
        s.vydavatel.vysledek = {
            blokuPriVydani = s.spojeni.bloky.size
            vydana()
        }
        assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(1, blokuPriVydani)
        assertTrue(jeInit(s.spojeni.bloky.first()))
        assertEquals(0, vydanoPriZapisu.first())
        assertTrue(vydanoPriZapisu.size > 2 && vydanoPriZapisu.drop(1).all { it == 1 })
        s.overUklid()
    }

    @Test
    fun selhaniResetuNikdyNevydava() = runTest {
        val selhani = listOf<Pair<suspend () -> Unit, ChybaTisku>>(
            Pair({ throw ZapisOdmitnut() }, ChybaTisku.NEKOMPATIBILNI),
            Pair({ throw Odpojeno() }, ChybaTisku.NEDOSTUPNA),
            Pair({ throw CancellationException("knihovna") }, ChybaTisku.NEDOSTUPNA),
            Pair({ awaitCancellation() }, ChybaTisku.NEDOSTUPNA),
            Pair({ error("program") }, ChybaTisku.JINA),
        )
        for ((i, p) in selhani.withIndex()) {
            for (rozpracovano in listOf(false, true)) {
                val s = S(this, testProfilBle().copy(mozneRozpracovano = rozpracovano))
                // u rozpracovaného tisku selže až ESC @ po nulové výplni
                s.spojeni.priZapisu = { _, blok -> if (jeInit(blok)) p.first() }
                overChybu(tisk(s), p.second, zapsano = false, "$i $rozpracovano")
                assertEquals(0, s.vydavatel.volani)
                assertEquals(rozpracovano, s.uloziste.profil?.mozneRozpracovano, "$i")
                s.overUklid("$i")
            }
        }
    }

    @Test
    fun tiskneSeVydanaUctenkaNeNahled() = runTest {
        val kopie = Uctenka(listOf(Radek.Upozorneni("KOPIE"), Radek.Text("vydaná")))
        for (rezim in RezimTisku.entries) {
            val s = S(this, testProfilBle().copy(rezim = rezim))
            s.vydavatel.vysledek = { vydana(kopie, jeKopie = true) }
            val h = assertIs<StavTisku.Hotovo>(tisk(s))
            assertTrue(h.kopie && !h.nouzove)
            if (rezim == RezimTisku.RASTR) {
                assertTrue(s.kreslic.plany.last() === kopie)
            } else {
                assertTrue(s.kreslic.plany.isEmpty())
                val text = s.spojeni.data.decodeToString()
                assertTrue("KOPIE" in text && "vydana" in text && "CELKEM" !in text)
            }
        }
    }

    @Test
    fun vydanaDelsiNezLimitSePrestoVytiskne() = runTest {
        // po zápisu vydání se už délka neposuzuje: originál je spotřebovaný
        val s = S(this)
        s.kreslic.vyska = 39_800
        s.kreslic.priPlanu = { if (s.vydavatel.volani == 1) s.kreslic.vyska = 40_100 }
        assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(40_100, s.kreslic.vyska)
    }

    @Test
    fun nouzoveVydaniNeniZapsano() = runTest {
        val s = S(this)
        s.vydavatel.vysledek = { vydana(zaznamenano = false, jeKopie = true) }
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertTrue(h.kopie && h.nouzove)
        val preruseny = S(this)
        preruseny.vydavatel.vysledek = { vydana(zaznamenano = false, jeKopie = true) }
        preruseny.spojeni.priZapisu = { poradi, _ -> if (poradi == 1) throw ZapisOdmitnut() }
        overChybu(tisk(preruseny), ChybaTisku.PRERUSENO, zapsano = false)
    }

    @Test
    fun vydavatelVolaJenKanalTisk() = runTest {
        val jadro = FakeJadro()
        val vydavatel = VydavatelTiskuJadro(FakeZdroj(jadro)) { testTextyUctenky() }
        assertIs<VysledekUctenky.Ok<VydanaUctenka>>(vydavatel.vydej(TrzbaId(1), "popis"))
        assertEquals(listOf<Pair<KanalUctenky, String?>>(KanalUctenky.TISK to "popis"), jadro.uctenky.vydaniVolani)
        assertEquals(0, jadro.uctenky.pocetPripravit)
        val zavrene = VydavatelTiskuJadro(FakeZdroj(StavJadra.Neotevreno)) { testTextyUctenky() }
        assertNull(zavrene.vydej(TrzbaId(1), null))
    }

    // --- chyby před připojením a při něm

    @Test
    fun chybyPodminekBezZamkuAPripojeni() = runTest {
        for (druh in listOf(ChybaTisku.CHYBI_OPRAVNENI, ChybaTisku.BT_VYPNUTY, ChybaTisku.BT_NEPODPOROVAN)) {
            val s = S(this)
            s.podminky.chyba = druh
            overChybu(tisk(s), druh, zapsano = false)
            assertTrue(s.denik.udalosti.isEmpty())
        }
    }

    @Test
    fun nepodporovanoPlatformou() = runTest {
        val bezTransportu = S(this, transporty = { emptyList() })
        overChybu(tisk(bezTransportu), ChybaTisku.NEPODPOROVANO_PLATFORMOU, zapsano = false)
        val bezKresleni = S(this)
        bezKresleni.kreslic.podporovano = false
        overChybu(tisk(bezKresleni), ChybaTisku.NEPODPOROVANO_PLATFORMOU, zapsano = false)
        assertTrue(bezKresleni.denik.udalosti.isEmpty())
        // textový režim kreslení nepotřebuje a výšku rastru nehlídá
        val textem = S(this, testProfilBle().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY))
        textem.kreslic.podporovano = false
        textem.kreslic.vyska = 100_000
        assertIs<StavTisku.Hotovo>(tisk(textem))
    }

    @Test
    fun hranicePrilisDlouhe() = runTest {
        val vejdeSe = S(this)
        vejdeSe.kreslic.vyska = 39_800
        assertIs<StavTisku.Hotovo>(tisk(vejdeSe))
        val nevejdeSe = S(this)
        nevejdeSe.kreslic.vyska = 39_801
        overChybu(tisk(nevejdeSe), ChybaTisku.PRILIS_DLOUHA, zapsano = false)
        assertTrue(nevejdeSe.denik.udalosti.isEmpty())
    }

    @Test
    fun vysledkyPripojeni() = runTest {
        val pripady = listOf(
            VysledekPripojeni.Nedostupna to ChybaTisku.NEDOSTUPNA,
            VysledekPripojeni.Nekompatibilni to ChybaTisku.NEKOMPATIBILNI,
            VysledekPripojeni.Chyba("GattException") to ChybaTisku.JINA,
        )
        for ((vysledek, druh) in pripady) {
            val s = S(this)
            s.transport.priPripojeni = { vysledek }
            overChybu(tisk(s), druh, zapsano = false)
            assertEquals(listOf("zamek", "pripoj", "odemceno"), s.denik.udalosti)
        }
    }

    @Test
    fun timeoutPripojeniPo12SekundachUvolniZamek() = runTest {
        val s = S(this)
        var uklizeno = false
        s.transport.priPripojeni = {
            try {
                awaitCancellation()
            } finally {
                uklizeno = true
            }
        }
        overChybu(tisk(s), ChybaTisku.NEDOSTUPNA, zapsano = false)
        assertEquals(12_000, currentTime)
        assertTrue(uklizeno)
        s.overUklid(spojeno = 0)
    }

    @Test
    fun pozdeHotoveSpojeniSeVzdyZavre() = runTest {
        // transport zrušení nestihne a vrátí hotové spojení: po timeoutu i po zrušení obsluhou
        for (zrusit in listOf(false, true)) {
            val s = S(this)
            s.transport.priPripojeni = {
                withContext(NonCancellable) {
                    delay(12_500)
                    s.denik.pridej("otevreno")
                }
                VysledekPripojeni.Ok(s.spojeni, TEST_BLE_CIL, 512, null)
            }
            // výsledek se nesmí ztratit na zrušeném withContext: vrací ho až za ním
            assertTrue(s.sluzba.tiskni(testZadani()))
            runCurrent()
            if (zrusit) s.sluzba.zrus()
            advanceUntilIdle()
            assertTrue("otevreno" in s.denik.udalosti)
            if (zrusit) overChybu(s.stav, ChybaTisku.ZRUSENO, zapsano = false)
            s.overUklid("zrusit=$zrusit")
        }
    }

    // --- zrušení v každé fázi

    @Test
    fun zrusHnedPoSpusteni() = runTest {
        val s = S(this)
        assertTrue(s.sluzba.tiskni(testZadani()))
        s.sluzba.zrus()
        advanceUntilIdle()
        overChybu(s.stav, ChybaTisku.ZRUSENO, zapsano = false)
        assertEquals(0, s.vydavatel.volani)
        assertTrue(s.spojeni.bloky.isEmpty())
        s.overUklid()
    }

    @Test
    fun zrusBehemResetuNevydava() = runTest {
        val s = S(this)
        s.spojeni.priZapisu = { _, _ -> s.sluzba.zrus() }
        overChybu(tisk(s), ChybaTisku.ZRUSENO, zapsano = false)
        assertEquals(0, s.vydavatel.volani)
        assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
        s.overUklid()
    }

    @Test
    fun zrusBehemVyplneNechaPriznakRozpracovani() = runTest {
        val s = S(this, testProfilBle().copy(mozneRozpracovano = true))
        s.spojeni.priZapisu = { poradi, _ -> if (poradi == 0) s.sluzba.zrus() }
        overChybu(tisk(s), ChybaTisku.ZRUSENO, zapsano = false)
        assertEquals(0, s.vydavatel.volani)
        assertEquals(true, s.uloziste.profil?.mozneRozpracovano)
        s.overUklid()
    }

    @Test
    fun zrusBehemVydaniSeUplatniAzPoNem() = runTest {
        val s = S(this)
        var dokonceno = false
        s.vydavatel.vysledek = {
            s.sluzba.zrus()
            delay(500)
            dokonceno = true
            vydana()
        }
        overChybu(tisk(s), ChybaTisku.ZRUSENO, zapsano = true)
        assertTrue(dokonceno)
        assertEquals(1, s.vydavatel.volani)
        // do tiskárny šel jen ESC @, nic z účtenky
        assertContentEquals(EscPos.init().bajty, s.spojeni.data)
        assertTrue(s.uloziste.ulozene.isEmpty())
        s.overUklid()
    }

    @Test
    fun zrusBehemDatDopisePruhAPriznakSmaze() = runTest {
        val s = S(this)
        s.spojeni.priZapisu = { poradi, _ -> if (poradi == 2) s.sluzba.zrus() }
        overChybu(tisk(s), ChybaTisku.ZRUSENO, zapsano = true)
        assertEquals(1, s.vydavatel.volani)
        assertTrue(jeInit(s.spojeni.bloky.last()))
        val d = DekoderEscPos(384).dekoduj(s.spojeni.data)
        assertEquals(24, d.radky.size)
        assertFalse(d.utrzeno)
        assertEquals(true, s.uloziste.ulozene.first().mozneRozpracovano)
        assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
        s.overUklid()
    }

    /** Bez odezvy ATT nic nepotvrzuje, že dopsaný pruh a `ESC @` odešly z telefonu: příznak zůstane (13.6). */
    @Test
    fun zrusBezOdezvyNechaPriznakADalsiUlohaZacneVyplni() = runTest {
        val bezOdezvy = TEST_BLE_CIL.copy(sOdezvou = false)
        val s = S(this, testProfilBle().copy(ble = bezOdezvy))
        s.transport.zjistenyBle = bezOdezvy
        s.spojeni.priZapisu = { poradi, _ -> if (poradi == 2) s.sluzba.zrus() }
        overChybu(tisk(s), ChybaTisku.ZRUSENO, zapsano = true)
        assertTrue(jeInit(s.spojeni.bloky.last()))
        assertEquals(true, s.uloziste.profil?.mozneRozpracovano)

        s.spojeni.priZapisu = { _, _ -> }
        val pred = s.spojeni.bloky.size
        assertIs<StavTisku.Hotovo>(tisk(s, testZadani(2)))
        val dalsi = s.spojeni.bloky.drop(pred).fold(ByteArray(0)) { a, b -> a + b }
        assertTrue(dalsi.take(EscPos.vypln().bajty.size).all { it == 0.toByte() }, "začne nulovou výplní")
        assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
    }

    @Test
    fun zrusSeZtracenymSpojenimNechaPriznak() = runTest {
        val s = S(this)
        s.spojeni.priZapisu = { poradi, _ ->
            if (poradi == 2) s.sluzba.zrus()
            if (poradi > 2) throw ZapisOdmitnut()
        }
        overChybu(tisk(s), ChybaTisku.ZRUSENO, zapsano = true)
        assertEquals(true, s.uloziste.profil?.mozneRozpracovano)
        s.overUklid()
    }

    @Test
    fun zrusBehemDotiskuAPoKonciNicNemeni() = runTest {
        val s = S(this)
        s.kreslic.vyska = 480 // dotisk 1 s, po blocích přes 20 B se čeká rezerva
        assertTrue(s.sluzba.tiskni(testZadani()))
        s.sluzba.stav.first { it is StavTisku.Dotisk }
        s.sluzba.zrus()
        // data mohou být ještě v bufferu: konec procesu během dotisku musí nechat příznak
        assertEquals(true, s.uloziste.profil?.mozneRozpracovano)
        advanceUntilIdle()
        assertIs<StavTisku.Hotovo>(s.stav)
        assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
        assertEquals(rezervaMs(s), currentTime)
        s.sluzba.zrus()
        assertIs<StavTisku.Hotovo>(tisk(s, testZadani(2)))
    }

    @Test
    fun zanikScopeBehemVydaniVydaniDokonciAZavre() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val s = S(this, scope = scope)
        var dokonceno = false
        s.vydavatel.vysledek = {
            delay(500)
            dokonceno = true
            vydana()
        }
        assertTrue(s.sluzba.tiskni(testZadani()))
        runCurrent()
        assertEquals(1, s.vydavatel.volani)
        scope.cancel()
        advanceUntilIdle()
        assertTrue(dokonceno)
        assertEquals(1, s.vydavatel.volani)
        assertContentEquals(EscPos.init().bajty, s.spojeni.data)
        overChybu(s.stav, ChybaTisku.ZRUSENO, zapsano = true)
        s.overUklid()
    }

    // --- konec úlohy

    @Test
    fun koncovyStavAzPoZavreniAOdemceni() = runTest {
        val s = S(this)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            s.sluzba.stav.collect { if (it is StavTisku.Hotovo || it is StavTisku.Chyba) s.denik.pridej("konec") }
        }
        tisk(s)
        assertEquals(listOf("zavri", "odemceno", "konec"), s.denik.udalosti.takeLast(3))
        s.denik.udalosti.clear()
        s.spojeni.priZapisu = { _, _ -> throw ZapisOdmitnut() }
        tisk(s)
        assertEquals(listOf("zavri", "odemceno", "konec"), s.denik.udalosti.takeLast(3))
    }

    @Test
    fun hnedPoKoncovemStavuJdeSpustitDalsi() = runTest {
        val s = S(this)
        assertTrue(s.sluzba.tiskni(testZadani(1)))
        s.sluzba.stav.first { it is StavTisku.Hotovo }
        assertTrue(s.sluzba.tiskni(testZadani(2)))
        assertEquals(TrzbaId(2), assertIs<ZadaniTisku.Uctenka>(s.stav.zadani).trzbaId)
        advanceUntilIdle()
        assertIs<StavTisku.Hotovo>(s.stav)
        assertEquals(2, s.vydavatel.volani)
    }

    /** Pozorovatel dostane koncový stav uvnitř jeho zápisu: další úloha musí jít spustit a nesmí se přepsat. */
    @Test
    fun dalsiUlohaPrimoZPozorovateleKoncovehoStavu() = runTest {
        val s = S(this)
        var druha: Boolean? = null
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            s.sluzba.stav.collect {
                if (it is StavTisku.Hotovo && druha == null) druha = s.sluzba.tiskni(testZadani(2))
            }
        }
        tisk(s, testZadani(1))
        assertEquals(true, druha)
        assertEquals(TrzbaId(2), assertIs<ZadaniTisku.Uctenka>(assertIs<StavTisku.Hotovo>(s.stav).zadani).trzbaId)
        assertEquals(2, s.vydavatel.volani)
    }

    /** Přerušeno na 576 bodech, profil přepnut na 384: výplň musí stačit i na původní širší pruh. */
    @Test
    fun zmenaSirkyPoPreruseniDaCistyVytisk() = runTest {
        val s = S(this, testProfilBle().copy(sirkaBodu = 576))
        s.spojeni.priZapisu = { i, _ -> if (i == 2) throw ZapisOdmitnut() }
        assertEquals(ChybaTisku.PRERUSENO, assertIs<StavTisku.Chyba>(tisk(s)).druh)
        s.spojeni.priZapisu = { _, _ -> }
        s.uloziste.profil = s.uloziste.profil?.copy(sirkaBodu = 384)
        assertIs<StavTisku.Hotovo>(tisk(s))
        val d = DekoderEscPos(576).dekoduj(s.spojeni.data)
        assertEquals(emptyList(), d.chyby)
        assertEquals(2, d.resety.size)
    }

    @Test
    fun prubehNikdyNepresahneCelek() = runTest {
        for (prikaz in PrikazRastru.entries) {
            for (preskakovat in listOf(false, true)) {
                val s = S(this, testProfilBle().copy(prikazRastru = prikaz, preskakovatPrazdne = preskakovat))
                val stavy = mutableListOf<StavTisku.Odesilani>()
                val sber = launch(UnconfinedTestDispatcher(testScheduler)) {
                    s.sluzba.stav.collect { if (it is StavTisku.Odesilani) stavy += it }
                }
                tisk(s)
                sber.cancel()
                assertTrue(stavy.all { it.radek <= it.radku }, "$prikaz ${stavy.map { it.radek to it.radku }}")
                assertEquals(stavy.last().radku, stavy.last().radek, "$prikaz")
            }
        }
    }

    @Test
    fun selhaniNeboUvazleZavreniNemeniVysledek() = runTest {
        for (vyjimka in listOf(Exception("a"), IllegalStateException("b"), NotImplementedError("c"))) {
            val s = S(this)
            s.spojeni.vyjimkaZavri = vyjimka
            assertIs<StavTisku.Hotovo>(tisk(s))
            s.overUklid()
        }
        val s = S(this)
        val uvazle = object : PripojeniTisku by s.spojeni {
            override suspend fun zavri() = awaitCancellation()
        }
        s.transport.priPripojeni = { VysledekPripojeni.Ok(uvazle, TEST_BLE_CIL, 512, null) }
        assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals("odemceno", s.denik.udalosti.last())
    }

    @Test
    fun soubezneSpusteniZViceVlakenPustiJednu() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val s = S(this, scope = scope)
        val brana = CompletableDeferred<Unit>()
        s.transport.priPripojeni = {
            brana.await()
            VysledekPripojeni.Nedostupna
        }
        val spusteno = withContext(Dispatchers.Default) {
            (1L..64L).map { async { s.sluzba.tiskni(testZadani(it)) } }.awaitAll()
        }
        assertEquals(1, spusteno.count { it })
        brana.complete(Unit)
        withContext(Dispatchers.Default) { s.sluzba.stav.first { it is StavTisku.Chyba } }
        assertEquals(1, s.denik.udalosti.count { it == "pripoj" })
        scope.cancel()
    }

    @Test
    fun potvrdJenKoncovyStavStejneTrzby() = runTest {
        val s = S(this)
        assertTrue(s.sluzba.tiskni(testZadani(1)))
        s.sluzba.potvrd(testZadani(1))
        assertIs<StavTisku.Pripojovani>(s.stav)
        advanceUntilIdle()
        s.sluzba.potvrd(ZadaniTisku.ZkusebniStranka)
        assertIs<StavTisku.Hotovo>(s.stav)
        // jiný náhled a popis (nová instance ViewModelu), stejná tržba
        s.sluzba.potvrd(ZadaniTisku.Uctenka(TrzbaId(1), "jiný", Uctenka(emptyList())))
        assertEquals(StavTisku.Necinny, s.stav)
        // chyba se potvrzuje stejně; zkušební stránku účtenka nepotvrdí
        s.transport.priPripojeni = { VysledekPripojeni.Nedostupna }
        tisk(s, ZadaniTisku.ZkusebniStranka)
        s.sluzba.potvrd(testZadani(1))
        assertIs<StavTisku.Chyba>(s.stav)
        s.sluzba.potvrd(ZadaniTisku.ZkusebniStranka)
        assertEquals(StavTisku.Necinny, s.stav)
    }

    // --- profil

    @Test
    fun priznakRozpracovaniPlatiOdPrvnihoBajtuDat() = runTest {
        val s = S(this)
        val priznaky = mutableListOf<Boolean?>()
        s.spojeni.priZapisu = { _, _ -> priznaky += s.uloziste.profil?.mozneRozpracovano }
        assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(false, priznaky.first())
        assertTrue(priznaky.size > 2 && priznaky.drop(1).all { it == true })
        assertEquals(testProfilBle(), s.uloziste.profil)
    }

    @Test
    fun poPreruseniVyjdeDalsiVytiskCisty() = runTest {
        for (prikaz in PrikazRastru.entries) {
            val s = S(this, testProfilBle().copy(prikazRastru = prikaz, paketB = 100))
            var selhat = 7
            s.spojeni.priZapisu = { poradi, _ -> if (poradi == selhat) throw Odpojeno() }
            overChybu(tisk(s), ChybaTisku.PRERUSENO, zapsano = true)
            selhat = -1
            s.vydavatel.vysledek = { vydana(jeKopie = true) }
            assertTrue(assertIs<StavTisku.Hotovo>(tisk(s)).kopie)
            val d = DekoderEscPos(384).dekoduj(s.spojeni.data)
            assertEquals(emptyList(), d.chyby, "$prikaz")
            // vzor kresliče 0x55, za ním doplnění pruhu ESC * a posuv ESC d 4
            val vytisk = d.radky.drop(d.resety.last().first).obraz()
            assertEquals(List(60) { ".#".repeat(192) }, vytisk.take(60), "$prikaz")
            assertTrue(vytisk.drop(60).all { '#' !in it }, "$prikaz")
            assertEquals(false, s.uloziste.profil?.mozneRozpracovano)
        }
    }

    @Test
    fun soubeznaZmenaProfiluSeNeprepise() = runTest {
        val jina = testProfilBle().copy(adresa = "AA:BB:CC:DD:EE:FF", nazev = "Nová")
        val zmeny = listOf(
            // jiná tiskárna, jiný druh a zapomenutí: beze změny
            jina to jina,
            testProfil(DruhPripojeni.SPP) to testProfil(DruhPripojeni.SPP),
            null to null,
            // tatáž tiskárna: nastavení obsluhy zůstane, smaže se jen příznak
            testProfilBle().copy(paketB = 99, mozneRozpracovano = true) to testProfilBle().copy(paketB = 99),
        )
        for ((i, z) in zmeny.withIndex()) {
            for (zadani in listOf(testZadani(), ZadaniTisku.ZkusebniStranka)) {
                val s = S(this)
                s.spojeni.priZapisu = { poradi, _ -> if (poradi == 2) s.uloziste.profil = z.first }
                assertIs<StavTisku.Hotovo>(tisk(s, zadani))
                // rychlost ze zkušební stránky patří jen téže tiskárně
                val rychlost = zadani == ZadaniTisku.ZkusebniStranka && i == 3
                assertEquals(rychlost, s.uloziste.profil?.zmerenoBps != null, "$i")
                assertEquals(z.second, s.uloziste.profil?.copy(zmerenoBps = null), "$i")
            }
        }
    }

    @Test
    fun selhaniUlozeniProfiluTiskNezastavi() = runTest {
        for (vyjimka in listOf(Exception("disk"), IllegalStateException("disk"))) {
            val s = S(this)
            s.uloziste.vyjimkaUloz = vyjimka
            assertIs<StavTisku.Hotovo>(tisk(s))
        }
    }

    @Test
    fun uctenkaJenNaOverenyCilBle() = runTest {
        val a = BleCil(UUID_A, UUID_A, true)
        val ble = testProfil(DruhPripojeni.BLE).copy(ble = a)
        val stejny = S(this, ble)
        stejny.transport.zjistenyBle = a
        assertIs<StavTisku.Hotovo>(tisk(stejny))
        // jiná charakteristika, jiný způsob zápisu, dosud neznámý cíl
        val pripady = listOf(
            ble to a.copy(charakteristika = UUID_B),
            ble to a.copy(sOdezvou = false),
            ble.copy(ble = null) to a,
        )
        for ((profil, zjisteny) in pripady) {
            val s = S(this, profil)
            s.transport.zjistenyBle = zjisteny
            overChybu(tisk(s), ChybaTisku.NEOVERENO, zapsano = false)
            assertTrue(s.spojeni.bloky.isEmpty())
            // účtenka uložený cíl nepřepíše, jen zruší ověření
            assertEquals(profil.copy(overeno = false), s.uloziste.profil)
            s.overUklid()
        }
        // zkušební stránka nový cíl uloží, ale za ověřený ho nepovažuje
        val stranka = S(this, ble)
        stranka.transport.zjistenyBle = a.copy(charakteristika = UUID_B)
        assertIs<StavTisku.Hotovo>(tisk(stranka, ZadaniTisku.ZkusebniStranka))
        assertEquals(a.copy(charakteristika = UUID_B), stranka.uloziste.profil?.ble)
        assertEquals(false, stranka.uloziste.profil?.overeno)
    }

    /** Zápis s odezvou řídí tok sám: při prvním zjištění cíle zmizí jen výchozí prodleva, ne volba obsluhy. */
    @Test
    fun prvniCilBleUpraviVychoziProdlevu() = runTest {
        val cil = BleCil(UUID_A, UUID_A, true)
        val vychozi = testProfil(DruhPripojeni.BLE).copy(prodlevaMs = ProfilTiskarny.PRODLEVA_BLE)
        val pripady = listOf(
            Triple(vychozi, cil, 0),
            Triple(vychozi, cil.copy(sOdezvou = false), ProfilTiskarny.PRODLEVA_BLE),
            Triple(vychozi.copy(prodlevaMs = 50), cil, 50),
            Triple(vychozi.copy(ble = cil.copy(charakteristika = UUID_B)), cil, ProfilTiskarny.PRODLEVA_BLE),
        )
        for ((i, p) in pripady.withIndex()) {
            val s = S(this, p.first)
            s.transport.zjistenyBle = p.second
            val h = assertIs<StavTisku.Hotovo>(tisk(s, ZadaniTisku.ZkusebniStranka))
            assertEquals(p.third, s.uloziste.profil?.prodlevaMs, "$i")
            assertEquals(p.second, s.uloziste.profil?.ble, "$i")
            assertEquals(false, s.uloziste.profil?.overeno, "$i")
            assertEquals(p.third == 0, h.dobaMs == 0L, "$i: prodleva platí už pro tuto úlohu")
        }
    }

    @Test
    fun bleBezCileJeNekompatibilni() = runTest {
        val s = S(this, testProfil(DruhPripojeni.BLE).copy(ble = BleCil(UUID_A, UUID_A, true)))
        overChybu(tisk(s), ChybaTisku.NEKOMPATIBILNI, zapsano = false)
        assertTrue(s.spojeni.bloky.isEmpty())
        s.overUklid()
    }

    @Test
    fun dotiskNavicProdlouziCekaniPredZavrenim() = runTest {
        val s = S(this, testProfilBle().copy(dotiskNavicMs = 8_000))
        s.kreslic.vyska = 480 // dotisk 1 s, po blocích přes 20 B se čeká rezerva
        val h = assertIs<StavTisku.Hotovo>(tisk(s))
        assertEquals(rezervaMs(s) + 8_000, currentTime)
        assertEquals(0, h.dobaMs)
    }

    @Test
    fun uctenkaTextemBezDiakritiky() = runTest {
        val profil = testProfilBle().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)
        val u = Uctenka(listOf(Radek.Nadpis("KOPIE"), Radek.Text("Příliš žluťoučký kůň")))
        val s = S(this, profil)
        s.vydavatel.vysledek = { vydana(u, jeKopie = true) }
        val prubeh = mutableListOf<Pair<Int, Int>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            s.sluzba.stav.collect { if (it is StavTisku.Odesilani) prubeh += it.radek to it.radku }
        }
        assertTrue(assertIs<StavTisku.Hotovo>(tisk(s)).kopie)
        val d = DekoderEscPos(384).dekoduj(s.spojeni.data)
        assertEquals(emptyList(), d.chyby)
        assertEquals(listOf("KOPIE", "Prilis zlutoucky kun"), d.texty.map { it.trim() })
        assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), prubeh)
        // text nepotřebuje kreslič
        assertTrue(s.kreslic.plany.isEmpty())

        val zruseny = S(this, profil)
        zruseny.vydavatel.vysledek = { vydana(u) }
        zruseny.spojeni.priZapisu = { i, _ -> if (i == 1) zruseny.sluzba.zrus() }
        overChybu(tisk(zruseny), ChybaTisku.ZRUSENO, zapsano = true)
        assertTrue(jeInit(zruseny.spojeni.bloky.last()))
        assertEquals(false, zruseny.uloziste.profil?.mozneRozpracovano)
    }

    @Test
    fun blokPodleSpojeniAProdlevaZProfilu() = runTest {
        for ((max, blok) in listOf(512 to 180, 50 to 50, 3 to 20)) {
            val s = S(this, testProfilBle().copy(paketB = 180, prodlevaMs = 30))
            s.transport.maxZapisB = max
            val zacatek = currentTime
            val h = assertIs<StavTisku.Hotovo>(tisk(s))
            assertEquals(blok, s.spojeni.bloky.maxOf { it.size }, "$max")
            // bez ESC @, který se posílá před měřením; dotisk 60 řádků = 125 ms, po blocích přes 20 B rezerva 1 s
            assertEquals((s.spojeni.bloky.size - 1) * 30L, h.dobaMs, "$max")
            val dotisk = if (blok > 20) 1_000L else 125L
            assertEquals(s.spojeni.bloky.size * 30L + dotisk, currentTime - zacatek, "$max")
        }
    }

    @Test
    fun prubehVRadcich() = runTest {
        val s = S(this, testProfilBle().copy(prodlevaMs = 10))
        val prubeh = mutableListOf<Pair<Int, Int>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            s.sluzba.stav.collect { if (it is StavTisku.Odesilani) prubeh += it.radek to it.radku }
        }
        tisk(s)
        assertEquals(listOf(0 to 60, 24 to 60, 48 to 60, 60 to 60), prubeh)
    }

    // --- výjimky portů

    @Test
    fun vyjimkaZKterehokoliPortuNeshodiSluzbu() = runTest {
        val porty = listOf<Triple<String, (S, Throwable) -> Unit, Boolean>>(
            Triple("nacti", { s, e -> s.uloziste.vyjimkaNacti = e }, false),
            Triple("podminky", { s, e -> s.podminky.vyjimka = e }, false),
            Triple("zamek", { s, e -> s.zamek.vyjimka = e }, false),
            Triple("plan nahledu", { s, e -> s.kreslic.priPlanu = { throw e } }, false),
            Triple("pripoj", { s, e -> s.transport.priPripojeni = { throw e } }, false),
            Triple("reset", { s, e -> s.spojeni.priZapisu = { _, _ -> throw e } }, false),
            Triple("plan vydane", { s, e -> s.kreslic.priPlanu = { if (s.vydavatel.volani == 1) throw e } }, true),
            Triple("pruh", { s, e -> s.kreslic.pruh = { _, _, _ -> throw e } }, true),
            Triple("data", { s, e -> s.spojeni.priZapisu = { i, _ -> if (i == 2) throw e } }, true),
        )
        val bezSpojeni = setOf("nacti", "podminky", "zamek", "plan nahledu", "pripoj")
        for ((port, nastav, zapsano) in porty) {
            for (e in listOf(IllegalStateException(TAJNE), NotImplementedError(TAJNE))) {
                val s = S(this)
                nastav(s, e)
                val popis = "$port ${e::class.simpleName}"
                overChybu(tisk(s), ChybaTisku.JINA, zapsano, popis)
                s.overUklid(popis, spojeno = if (port in bezSpojeni) 0 else 1)
                s.oprav()
                assertIs<StavTisku.Hotovo>(tisk(s), popis)
            }
        }
    }

    @Test
    fun vyjimkaZVydaniUlozeniATextu() = runTest {
        val errorVydani = S(this)
        errorVydani.vydavatel.vysledek = { throw NotImplementedError(TAJNE) }
        overChybu(tisk(errorVydani), ChybaTisku.JINA, zapsano = false)
        errorVydani.overUklid()
        val vyjimkaVydani = S(this)
        vyjimkaVydani.vydavatel.vysledek = { error(TAJNE) }
        overChybu(tisk(vyjimkaVydani), ChybaTisku.ZAPIS_VYDANI, zapsano = false)
        assertEquals(1, vyjimkaVydani.vydavatel.volani)
        val ulozeni = S(this)
        ulozeni.uloziste.vyjimkaUloz = NotImplementedError(TAJNE)
        overChybu(tisk(ulozeni), ChybaTisku.JINA, zapsano = true)
        ulozeni.overUklid()
        val texty = S(this)
        texty.texty = { error(TAJNE) }
        overChybu(tisk(texty, ZadaniTisku.ZkusebniStranka), ChybaTisku.JINA, zapsano = false)
        texty.overUklid()
    }

    // --- log a toString

    @Test
    fun logAStavyBezCitlivychUdaju() = runTest {
        val tajna = Exception(TAJNE)
        val scenare = listOf<(S) -> Unit>(
            {},
            { it.transport.priPripojeni = { throw IllegalStateException(TAJNE) } },
            { it.transport.priPripojeni = { throw NotImplementedError(TAJNE) } },
            { it.transport.priPripojeni = { VysledekPripojeni.Chyba("GattException") } },
            { it.transport.zjistenyBle = BleCil(UUID_B, UUID_B, true) },
            { s -> s.spojeni.priZapisu = { _, _ -> throw tajna } },
            { s -> s.spojeni.priZapisu = { i, _ -> if (i == 3) throw tajna } },
            { s -> s.spojeni.priZapisu = { i, _ -> if (i == 3) s.sluzba.zrus() } },
            { it.spojeni.vyjimkaZavri = tajna },
            { it.vydavatel.vysledek = { throw tajna } },
            { it.uloziste.vyjimkaUloz = tajna },
        )
        val zakazane = listOf("00:11:22", "Testovací", "SORTIMENT", "Párek", "2710000001", "tajn", UUID_A, UUID_B)
        val uctenka = ZadaniTisku.Uctenka(TrzbaId(77), "SORTIMENT", testUctenka())
        for ((i, nastav) in scenare.withIndex()) {
            for (z in listOf(uctenka, ZadaniTisku.ZkusebniStranka)) {
                val s = S(this, testProfil(DruhPripojeni.BLE).copy(ble = BleCil(UUID_A, UUID_A, true)))
                s.transport.zjistenyBle = BleCil(UUID_A, UUID_A, true)
                nastav(s)
                val stav = tisk(s, z)
                val vse = (s.log.zpravy + stav.toString()).joinToString("\n")
                for (t in zakazane) assertFalse(t in vse, "$i: '$t' v:\n$vse")
                assertTrue(s.log.zpravy.isNotEmpty() && s.log.vyjimky.isEmpty(), "$i")
                if (z is ZadaniTisku.Uctenka) assertTrue("trzba=77" in vse, vse)
            }
        }
    }

    private companion object {
        const val UUID_A = "e7810a71-73ae-499d-8c15-faa9aef0c3f2"
        const val UUID_B = "49535343-fe7d-4ae5-8fa9-9fafd205e455"
        const val TAJNE = "tajná chyba 00:11:22:33:44:55 Testovací tiskárna"
    }
}
