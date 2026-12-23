package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Skutečná [TiskovaSluzba], [pripojSpp], úložiště i zámek nad falešným socketem, jehož volání opravdu blokují vlákno.
 * Limity služby běží ve virtuálním čase: posouvá se jen tehdy, když vlákno prokazatelně stojí v socketu.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SluzbaSppTest {
    private val adresar: File = Files.createTempDirectory("tisk").toFile()
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sockety = CopyOnWriteArrayList<Socket>()

    @AfterTest
    fun uklid() {
        sockety.forEach { it.pustVse() }
        io.cancel()
        adresar.deleteRecursively()
    }

    private enum class Misto { CONNECT, WRITE, CLOSE }

    /**
     * @param visi kde volání zablokuje vlákno
     * @param visiOdZapisu pořadí prvního zaseknutého zápisu (1 = `ESC @`)
     * @param closeUvolni `close` přeruší zaseknuté volání jako u `BluetoothSocket`
     * @param connectUspeje zaseknutý `connect` po uvolnění uspěje, i když je socket zavřený
     */
    private class Socket(
        private val visi: Set<Misto> = emptySet(),
        private val visiOdZapisu: Int = 1,
        private val closeUvolni: Boolean = true,
        private val connectUspeje: Boolean = false,
        private val selzeConnect: Boolean = false,
    ) : SocketSpp {
        private val vlaknoSluzby = Thread.currentThread()
        private val latchVolani = CountDownLatch(1)
        private val latchClose = CountDownLatch(1)

        @Volatile
        var stoji: Misto? = null

        @Volatile
        var zavren = false

        @Volatile
        var zapisu = 0

        /** Zaseknuté `close` přišlo na vlákno služby: ve skutečnosti by ji zablokovalo natrvalo. */
        @Volatile
        var closeBlokujeSluzbu = false

        private fun zasekni(misto: Misto, latch: CountDownLatch) {
            stoji = misto
            check(latch.await(REALNY_LIMIT_S, TimeUnit.SECONDS)) { "nikdo neuvolnil" }
        }

        private fun overOtevreny() {
            if (zavren) throw IOException("zavřeno")
        }

        override fun connect() {
            overOtevreny()
            if (selzeConnect) throw IOException("nejde")
            if (Misto.CONNECT in visi) {
                zasekni(Misto.CONNECT, latchVolani)
                if (!connectUspeje) overOtevreny()
            }
        }

        override fun write(bajty: ByteArray) {
            overOtevreny()
            zapisu++
            if (Misto.WRITE in visi && zapisu >= visiOdZapisu) {
                zasekni(Misto.WRITE, latchVolani)
                overOtevreny()
            }
            zapsane += bajty.copyOf()
            if (odpovida && bajty.contentEquals(EscPos.dotazStavu())) stavovyBajt = true
        }

        /** Bloky, které `write` přijal (po případném zaseknutí). */
        val zapsane = CopyOnWriteArrayList<ByteArray>()

        /** Bajty od tiskárny; `odpovida` = po zápisu dotazu `DLE EOT 1` přijde stavový bajt. */
        @Volatile
        var odpovida = false

        @Volatile
        private var stavovyBajt = false

        override fun dostupne(): Int {
            overOtevreny()
            return if (stavovyBajt) 1 else 0
        }

        override fun precti(cil: ByteArray, max: Int): Int {
            overOtevreny()
            if (!stavovyBajt) return 0
            stavovyBajt = false
            cil[0] = STAV_BAJT.toByte()
            return 1
        }

        override fun close() {
            zavren = true
            if (closeUvolni) latchVolani.countDown()
            if (Misto.CLOSE in visi) {
                val naSluzbe = Thread.currentThread() === vlaknoSluzby
                if (naSluzbe) closeBlokujeSluzbu = true
                if (!naSluzbe) zasekni(Misto.CLOSE, latchClose)
            }
        }

        fun pustVse() {
            latchVolani.countDown()
            latchClose.countDown()
        }
    }

    private inner class Transport(private val nove: MutableList<Socket>) : TransportTisku {
        override val druh = DruhPripojeni.SPP

        override fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>> = emptyFlow()

        override suspend fun pripoj(p: ProfilTiskarny) =
            pripojSpp(io, { nove.removeAt(0).also { s -> sockety += s } }, null)
    }

    private inner class Prostredi(private val test: TestScope, vararg sockety: Socket) {
        val vydavatel = FakeVydavatel()
        val uloziste = UlozisteTiskarnySoubor(adresar, "pokladna")
        val sluzba = TiskovaSluzba(
            transporty = listOf(Transport(sockety.toMutableList())),
            uloziste = uloziste,
            zamek = ZamekTiskuSoubor(adresar),
            kreslic = FakeKreslic(),
            vydavatel = vydavatel,
            podminky = FakePodminky(),
            textyStranky = { testTextyStranky() },
            scope = test.backgroundScope,
            cas = test.testTimeSource,
        )

        suspend fun spust() {
            if (uloziste.nacti() == null) assertTrue(uloziste.uloz(testProfil()))
            assertTrue(sluzba.tiskni(testZadani()))
        }

        fun overChybu(druh: ChybaTisku, zapsano: Boolean) {
            val c = assertIs<StavTisku.Chyba>(sluzba.stav.value)
            assertEquals(druh to zapsano, c.druh to c.vydaniZapsano)
        }

        fun dokudNeskonci() =
            test.dokud("koncový stav") { sluzba.stav.value.let { it is StavTisku.Chyba || it is StavTisku.Hotovo } }

        /** Celý další tisk novým socketem: služba i zámek jsou volné. */
        suspend fun overDalsiTisk(s: Socket) {
            s.odpovida = true
            spust()
            test.dokud("dotisk") { sluzba.stav.value is StavTisku.Dotisk }
            test.dokudSCasem("koncový stav") { sluzba.stav.value is StavTisku.Hotovo }
            assertTrue(s.zavren)
            assertEquals(false, uloziste.nacti()?.mozneRozpracovano)
        }
    }

    /**
     * Jako [dokud], ale s postupem virtuálního času: čekání na tiskárnu je smyčka s `delay` a každé čtení je skok na
     * skutečné vlákno, takže čas i vlákna se musí střídat.
     */
    private fun TestScope.dokudSCasem(co: String, podminka: () -> Boolean) {
        val konec = System.nanoTime() + TimeUnit.SECONDS.toNanos(REALNY_LIMIT_S)
        while (true) {
            runCurrent()
            if (podminka()) return
            check(System.nanoTime() < konec) { "nenastalo: $co" }
            advanceTimeBy(KROK_CASU_MS)
            LockSupport.parkNanos(KROK_NS)
        }
    }

    /** Posune virtuální čas o [ms] po malých krocích, mezi kterými stihnou doběhnout skutečná vlákna. */
    private fun TestScope.postup(ms: Long) {
        var zbyva = ms
        while (zbyva > 0) {
            val krok = minOf(KROK_CASU_MS, zbyva)
            advanceTimeBy(krok)
            runCurrent()
            LockSupport.parkNanos(KROK_NS)
            zbyva -= krok
        }
    }

    /** Zpracovává práci skutečných vláken bez posunu virtuálního času. */
    private fun TestScope.dokud(co: String, podminka: () -> Boolean) {
        val konec = System.nanoTime() + TimeUnit.SECONDS.toNanos(REALNY_LIMIT_S)
        while (true) {
            runCurrent()
            if (podminka()) return
            check(System.nanoTime() < konec) { "nenastalo: $co" }
            LockSupport.parkNanos(KROK_NS)
        }
    }

    /** Všechna blokující volání doběhla a výsledek je předaný (ale ještě nezpracovaný). */
    private fun cekejNaIo() {
        val konec = System.nanoTime() + TimeUnit.SECONDS.toNanos(REALNY_LIMIT_S)
        while (io.coroutineContext.job.children.any()) {
            check(System.nanoTime() < konec) { "I/O nedoběhlo" }
            LockSupport.parkNanos(KROK_NS)
        }
    }

    // --- zápis

    @Test
    fun zaseklyZapisDatPrerusiWatchdogADalsiTiskJde() = runTest {
        val s = Socket(setOf(Misto.WRITE), visiOdZapisu = PRVNI_ZAPIS_DAT)
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("zápis stojí") { s.stoji == Misto.WRITE }
        advanceTimeBy(Odesilac.WATCHDOG_MS)
        assertFalse(s.zavren)
        assertIs<StavTisku.Odesilani>(p.sluzba.stav.value)
        assertFalse(p.sluzba.tiskni(testZadani(2)))
        advanceTimeBy(1)
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.PRERUSENO, zapsano = true)
        dokud("zavřený socket") { s.zavren }
        // u SPP se příznak nepoužívá: další úloha začne výplní vždy
        assertEquals(false, p.uloziste.nacti()?.mozneRozpracovano)
        cekejNaIo()
        p.overDalsiTisk(dalsi)
    }

    @Test
    fun zaseklyPrvniZapisJeNedostupnaBezVydani() = runTest {
        val s = Socket(setOf(Misto.WRITE))
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("zápis stojí") { s.stoji == Misto.WRITE }
        advanceTimeBy(Odesilac.WATCHDOG_MS + 1)
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.NEDOSTUPNA, zapsano = false)
        assertEquals(0, p.vydavatel.volani)
        dokud("zavřený socket") { s.zavren }
        p.overDalsiTisk(dalsi)
    }

    /** `write`, které nepustí ani zavření socketu, zabere jen jedno vlákno, ne službu. */
    @Test
    fun zapisKteryNepustiAniCloseSluzbuNezablokuje() = runTest {
        val s = Socket(setOf(Misto.WRITE), visiOdZapisu = PRVNI_ZAPIS_DAT, closeUvolni = false)
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("zápis stojí") { s.stoji == Misto.WRITE }
        advanceTimeBy(Odesilac.WATCHDOG_MS + 1)
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.PRERUSENO, zapsano = true)
        p.overDalsiTisk(dalsi)
        assertTrue(io.coroutineContext.job.children.any(), "zápis měl dál stát")
    }

    // --- připojení

    @Test
    fun zaseklyConnectPo12SekundachNedostupna() = runTest {
        val s = Socket(setOf(Misto.CONNECT))
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("connect stojí") { s.stoji == Misto.CONNECT }
        advanceTimeBy(PRIPOJENI_MS)
        assertFalse(s.zavren)
        assertIs<StavTisku.Pripojovani>(p.sluzba.stav.value)
        advanceTimeBy(1)
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.NEDOSTUPNA, zapsano = false)
        dokud("zavřený socket") { s.zavren }
        assertEquals(1, sockety.size, "po timeoutu se nezabezpečený socket nezkouší")
        p.overDalsiTisk(dalsi)
    }

    @Test
    fun limitPripojeniPlatiIProNezabezpecenySocket() = runTest {
        val prvni = Socket(selzeConnect = true)
        val druhy = Socket(setOf(Misto.CONNECT), closeUvolni = false)
        val dalsi = Socket()
        val p = Prostredi(this, prvni, druhy, dalsi)
        p.spust()
        dokud("druhý connect stojí") { druhy.stoji == Misto.CONNECT }
        dokud("zavřený socket") { prvni.zavren }
        advanceTimeBy(PRIPOJENI_MS + 1)
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.NEDOSTUPNA, zapsano = false)
        dokud("zavřený socket") { druhy.zavren }
        p.overDalsiTisk(dalsi)
    }

    @Test
    fun zrusBehemConnectBezCekani() = runTest {
        val s = Socket(setOf(Misto.CONNECT))
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("connect stojí") { s.stoji == Misto.CONNECT }
        p.sluzba.zrus()
        p.dokudNeskonci()
        assertEquals(0, testScheduler.currentTime)
        p.overChybu(ChybaTisku.ZRUSENO, zapsano = false)
        dokud("zavřený socket") { s.zavren }
        assertEquals(1, sockety.size)
        p.overDalsiTisk(dalsi)
    }

    /** `connect` uspěje až po zrušení (závod v ovladači): spojení se nepoužije a socket je zavřený. */
    @Test
    fun connectUspejePoZruseni() = runTest {
        val s = Socket(setOf(Misto.CONNECT), connectUspeje = true)
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("connect stojí") { s.stoji == Misto.CONNECT }
        p.sluzba.zrus()
        p.dokudNeskonci()
        cekejNaIo()
        p.overChybu(ChybaTisku.ZRUSENO, zapsano = false)
        dokud("zavřený socket") { s.zavren }
        assertEquals(0, s.zapisu)
        p.overDalsiTisk(dalsi)
    }

    /** `connect` uspěl a výsledek čeká na zpracování, když přijde zrušení. */
    @Test
    fun zrusHnedPoUspesnemConnectSpojeniZavre() = runTest {
        val s = Socket(setOf(Misto.CONNECT), connectUspeje = true)
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("connect stojí") { s.stoji == Misto.CONNECT }
        s.pustVse()
        cekejNaIo()
        assertFalse(s.zavren)
        p.sluzba.zrus()
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.ZRUSENO, zapsano = false)
        dokud("zavřený socket") { s.zavren }
        assertEquals(0, s.zapisu)
        assertEquals(0, p.vydavatel.volani)
        p.overDalsiTisk(dalsi)
    }

    /** Totéž přímo v transportu: zrušení zahodí hotový výsledek, který volající nikdy neuvidí. */
    @Test
    fun zahozenyVysledekConnectSocketZavre() = runTest {
        val s = Socket(setOf(Misto.CONNECT), connectUspeje = true)
        var vysledek: VysledekPripojeni? = null
        val uloha = launch { vysledek = pripojSpp(io, { s }, null) }
        dokud("connect stojí") { s.stoji == Misto.CONNECT }
        s.pustVse()
        cekejNaIo()
        uloha.cancel()
        runCurrent()
        assertTrue(uloha.isCompleted)
        assertEquals(null, vysledek)
        dokud("zavřený socket") { s.zavren }
    }

    // --- konec úlohy (docs/47 kap. 13.4)

    @Test
    fun tiskarnaKteraOdpovidaPotvrdiKonecAUlozeniUceni() = runTest {
        val s = Socket()
        s.odpovida = true
        val p = Prostredi(this, s)
        p.spust()
        dokudSCasem("hotovo") { p.sluzba.stav.value is StavTisku.Hotovo }
        assertFalse(assertIs<StavTisku.Hotovo>(p.sluzba.stav.value).nepotvrzenyKonec)
        assertTrue(s.zapsane.last().contentEquals(EscPos.dotazStavu()))
        assertEquals(1, s.zapsane.count { it.contentEquals(EscPos.dotazStavu()) })
        assertEquals(true, p.uloziste.nacti()?.potvrzujeKonec)
        assertTrue(s.zavren)
    }

    @Test
    fun tiskarnaKteraMlciDostaneJenRezervuABezVarovani() = runTest {
        val s = Socket()
        val p = Prostredi(this, s)
        p.spust()
        dokudSCasem("hotovo") { p.sluzba.stav.value is StavTisku.Hotovo }
        assertFalse(assertIs<StavTisku.Hotovo>(p.sluzba.stav.value).nepotvrzenyKonec)
        // rezerva 1 s, ne dlouhý limit (≈ 4,5 s); virtuální čas běží o něco dál, než stihnou skutečná vlákna
        assertTrue(testScheduler.currentTime in 1_000..3_000, "${testScheduler.currentTime}")
        assertEquals(false, p.uloziste.nacti()?.potvrzujeKonec)
        assertTrue(s.zavren)
    }

    @Test
    fun zrusitVDotiskuUSppDaHotovoADalsiUlohaZacneVyplni() = runTest {
        val s = Socket()
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        assertTrue(p.uloziste.uloz(testProfil().copy(potvrzujeKonec = true)))
        p.spust()
        dokud("dotisk") { p.sluzba.stav.value is StavTisku.Dotisk }
        assertTrue(assertIs<StavTisku.Dotisk>(p.sluzba.stav.value).cekaNaPotvrzeni)
        postup(500)
        p.sluzba.zrus()
        dokudSCasem("hotovo") { p.sluzba.stav.value is StavTisku.Hotovo }
        assertTrue(assertIs<StavTisku.Hotovo>(p.sluzba.stav.value).nepotvrzenyKonec)
        dokud("zavřený socket") { s.zavren }
        p.overDalsiTisk(dalsi)
        val vypln = dalsi.zapsane.take(10)
        assertTrue(vypln.all { b -> b.all { it == 0.toByte() } })
        assertEquals(EscPos.vypln().bajty.size, vypln.sumOf { it.size })
        assertTrue(dalsi.zapsane[10].contentEquals(EscPos.init().bajty), "po výplni jde ESC @")
        assertEquals(2, p.vydavatel.volani)
    }

    // --- zavření

    @Test
    fun zaseklyCloseNaKonciZdrziNejvys5Sekund() = runTest {
        val s = Socket(setOf(Misto.CLOSE))
        s.odpovida = true
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("dotisk") { p.sluzba.stav.value is StavTisku.Dotisk }
        dokudSCasem("close stojí") { s.stoji == Misto.CLOSE }
        postup(ZAVRENI_MS - 2 * KROK_CASU_MS * 10)
        assertIs<StavTisku.Dotisk>(p.sluzba.stav.value)
        postup(ZAVRENI_MS)
        p.dokudNeskonci()
        assertIs<StavTisku.Hotovo>(p.sluzba.stav.value)
        assertFalse(s.closeBlokujeSluzbu)
        p.overDalsiTisk(dalsi)
    }

    /**
     * `close` při zrušení nesmí běžet na vlákně, které ruší: zaseklé by zablokovalo službu natrvalo (stav, zámek),
     * limit 5 s by ho nezachytil.
     */
    @Test
    fun zaseklyClosePoWatchdoguNeblokujeSluzbu() = runTest {
        val s = Socket(setOf(Misto.WRITE, Misto.CLOSE), visiOdZapisu = PRVNI_ZAPIS_DAT)
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("zápis stojí") { s.stoji == Misto.WRITE }
        advanceTimeBy(Odesilac.WATCHDOG_MS + 1)
        dokud("close") { s.closeBlokujeSluzbu || s.stoji == Misto.CLOSE }
        assertFalse(s.closeBlokujeSluzbu, "close běží na vlákně služby")
        advanceTimeBy(ZAVRENI_MS + 1)
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.PRERUSENO, zapsano = true)
        p.overDalsiTisk(dalsi)
    }

    /** Totéž při timeoutu a zrušení připojení. */
    @Test
    fun zaseklyClosePriZruseniConnectNeblokujeSluzbu() = runTest {
        val s = Socket(setOf(Misto.CONNECT, Misto.CLOSE))
        val dalsi = Socket()
        val p = Prostredi(this, s, dalsi)
        p.spust()
        dokud("connect stojí") { s.stoji == Misto.CONNECT }
        p.sluzba.zrus()
        dokud("close") { s.closeBlokujeSluzbu || s.stoji == Misto.CLOSE }
        assertFalse(s.closeBlokujeSluzbu, "close běží na vlákně služby")
        p.dokudNeskonci()
        p.overChybu(ChybaTisku.ZRUSENO, zapsano = false)
        p.overDalsiTisk(dalsi)
    }

    private companion object {
        const val REALNY_LIMIT_S = 10L
        const val KROK_NS = 200_000L
        const val PRIPOJENI_MS = 12_000L
        const val ZAVRENI_MS = 5_000L

        /** Krok virtuálního času při čekání na skutečná vlákna. */
        const val KROK_CASU_MS = 10L

        /** Nulová výplň (10 bloků po 256 B) a `ESC @` předcházejí datům: první zápis dat je 12. */
        const val PRVNI_ZAPIS_DAT = 12

        /** Platný stavový bajt ESC/POS (pevné bity). */
        const val STAV_BAJT = 0x12
    }
}
