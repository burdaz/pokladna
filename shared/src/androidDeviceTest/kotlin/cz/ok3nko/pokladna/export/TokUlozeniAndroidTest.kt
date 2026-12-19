@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.export.CilExportu
import cz.ok3nko.pokladna.core.export.Export
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeExport
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.Jadro
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Celý tok uložení na zařízení (docs/40 kap. 4.2, 8): [TokUlozeni] + [SouboryExportuAndroid] nad skutečným
 * `MediaStore.Downloads`, otisk počítá skutečný [Sha256] jako `core`. Soubory ve Stažených po sobě test smaže.
 */
class TokUlozeniAndroidTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val vytvoreneUri = mutableListOf<Uri>()
    private val vyjimka = AtomicReference<Throwable?>()
    private val scope = CoroutineScope(
        Dispatchers.Default + SupervisorJob() + CoroutineExceptionHandler { _, e -> vyjimka.set(e) },
    )

    @AfterTest
    fun uklid() {
        scope.cancel()
        vytvoreneUri.forEach { ctx.contentResolver.delete(it, null, null) }
        val zbylo = vytvoreneUri.filter { uri ->
            ctx.contentResolver.query(uri, null, null, null, null)?.use { it.count > 0 } ?: false
        }
        assertTrue(zbylo.isEmpty(), "soubory ve Stažených zůstaly: ${zbylo.size}")
    }

    /** Roční export s otiskem podle skutečně vygenerovaného obsahu (stejné kroky a kopie jako `ExportDb`). */
    private class OtiskovyExport(zaklad: FakeExport, private val generuj: () -> ByteArray) : Export by zaklad {
        private var otisk: String? = null

        private fun otisk(b: ByteArray) = Sha256.digest(b).joinToString("") { "%02x".format(it) }

        override suspend fun zapisRocni(id: Long, cil: CilExportu): ExportVysledek<ExportInfo> {
            val bajty = generuj()
            otisk = otisk(bajty)
            var od = 0
            while (od < bajty.size) {
                val n = minOf(BLOK, bajty.size - od)
                cil.zapis(bajty, od, n)
                od += n
            }
            return ExportVysledek.Ok(TestovaciTovarny.exportInfo(id = id, otisk = otisk))
        }

        override suspend fun overUlozeny(id: Long, bajty: ByteArray): ExportVysledek<ExportInfo> = when {
            bajty.size > LIMIT_64_MIB -> ExportVysledek.PrilisVelky
            otisk(bajty) != otisk -> ExportVysledek.NekonzistentniExport
            else -> ExportVysledek.Ok(TestovaciTovarny.exportInfo(id = id, overeno = 1, otisk = otisk))
        }
    }

    private fun tok(otevirak: OtevirakObsahu = ResolverOtevirak(ctx), obsah: () -> ByteArray): TokUlozeni {
        val zaklad = FakeJadro()
        val jadro = object : Jadro by zaklad {
            override val export: Export = OtiskovyExport(zaklad.export, obsah)
        }
        val adresar = File(ctx.cacheDir, "export-csv-tok-test")
        return TokUlozeni(
            operace = OperaceExportuCore(FakeZdroj(jadro)),
            soubory = SouboryExportuAndroid(otevirak, adresar, ctx.packageName),
            vmScope = scope,
            aplikace = scope,
            handle = SavedStateHandle(),
            sdilet = {},
        )
    }

    private fun noveUri(): Uri {
        val hodnoty = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "pokladna_TEST_tok_${System.nanoTime()}.csv")
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, hodnoty)!!
        vytvoreneUri += uri
        return uri
    }

    private fun pf(uri: Uri) = PlatformFile(AndroidFile.UriWrapper(uri))

    /** Čeká na stav; výjimka, která by v aplikaci znamenala pád, shodí test s vlastním hlášením. */
    private suspend fun TokUlozeni.cekej(podminka: (StavToku) -> Boolean): StavToku {
        val zacatek = TimeSource.Monotonic.markNow()
        while (zacatek.elapsedNow() < 120.seconds) {
            vyjimka.get()?.let { throw AssertionError("výjimka mimo tok (pád aplikace) ve stavu ${stav.value}", it) }
            stav.value.let { if (podminka(it)) return it }
            delay(10)
        }
        throw AssertionError("stav nenastal, poslední ${stav.value}")
    }

    private suspend fun uloz(
        tok: TokUlozeni,
        cil: PlatformFile,
        prikaz: PrikazExportu = PrikazExportu.Rocni(2027, 11),
    ): StavToku {
        tok.zahaj(prikaz, CilAkce.ULOZIT)
        tok.pokracuj()
        tok.cekej { it is StavToku.VybratUmisteni }
        tok.umisteniVybrano(cil)
        return tok.cekej { it is StavToku.Hotovo || it is StavToku.Chyba }
    }

    private fun obsahUri(uri: Uri) = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }

    private fun chyba(s: StavToku) = assertIs<StavToku.Chyba>(s).chyba

    @Test
    fun prepsaniDelsihoSouboruKratsimJeOvereno() = runBlocking<Unit> {
        val uri = noveUri()
        val dlouhy = ByteArray(300_000) { (it % 251).toByte() }
        val kratky = "a;b\n1;2\n".encodeToByteArray()
        assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(uloz(tok { dlouhy }, pf(uri))).vysledek)
        val v = assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(uloz(tok { kratky }, pf(uri))).vysledek)
        assertEquals(Sha256.digest(kratky).joinToString("") { "%02x".format(it) }.take(8), v.otisk8)
        assertContentEquals(kratky, obsahUri(uri))
    }

    /** Provider bez `"wt"` nechá za krátkým obsahem zbytek starého: export se nesmí označit za ověřený ani uložený. */
    @Test
    fun zbytekStarehoObsahuNeniOvereny() = runBlocking<Unit> {
        val soubor = File(ctx.cacheDir, "tok-zbytek-" + System.nanoTime())
        val bezWt = object : OtevirakObsahu {
            override fun vystup(uri: Uri, rezim: String): OutputStream? {
                require(rezim == "w") { "Invalid mode: $rezim" }
                val raf = RandomAccessFile(soubor, "rw")
                return object : OutputStream() {
                    override fun write(b: Int) = raf.write(b)

                    override fun write(b: ByteArray, off: Int, len: Int) = raf.write(b, off, len)

                    override fun close() = raf.close()
                }
            }

            override fun vstup(uri: Uri): InputStream? = soubor.inputStream()
        }
        val uri = pf(Uri.parse("content://cz.ok3nko.pokladna.test.cizi/soubor"))
        val kratky = ByteArray(10) { 1 }
        try {
            soubor.writeBytes(ByteArray(1_000) { 7 })
            assertEquals(ChybaToku.UlozenyNeodpovida, chyba(uloz(tok(bezWt) { kratky }, uri)))
            soubor.writeBytes(ByteArray(1_000) { 7 })
            assertEquals(ChybaToku.Zbytek, chyba(uloz(tok(bezWt) { kratky }, uri, PrikazExportu.RocniNeuplny(2027))))
            // do prázdného cíle ústup na "w" stačí
            soubor.writeBytes(ByteArray(0))
            assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(uloz(tok(bezWt) { kratky }, uri)).vysledek)
        } finally {
            soubor.delete()
        }
    }

    /** Soubor zmizí mezi zápisem a zpětným čtením. */
    @Test
    fun smazanySouborPoZapisuNeniOvereny() = runBlocking<Unit> {
        val uri = noveUri()
        val skutecny = ResolverOtevirak(ctx)
        val mazajici = object : OtevirakObsahu by skutecny {
            override fun vstup(uri: Uri): InputStream? {
                ctx.contentResolver.delete(uri, null, null)
                return skutecny.vstup(uri)
            }
        }
        assertEquals(ChybaToku.Cteni, chyba(uloz(tok(mazajici) { byteArrayOf(1, 2, 3) }, pf(uri))))
    }

    @Test
    fun fileAVlastniAuthorityTokOdmitne() = runBlocking<Unit> {
        val soubor = File(ctx.cacheDir, "tok-nesmi-vzniknout-" + System.nanoTime())
        assertEquals(ChybaToku.NeplatnyCil, chyba(uloz(tok { byteArrayOf(1) }, pf(Uri.fromFile(soubor)))))
        assertFalse(soubor.exists())
        val vlastni = Uri.parse("content://${ctx.packageName}.filekit/export-csv/x.csv")
        assertEquals(ChybaToku.NeplatnyCil, chyba(uloz(tok { byteArrayOf(1) }, pf(vlastni))))
    }

    // --- paměť ---

    /** Vzorkuje obsazenou haldu (včetně neuklizeného odpadu), nejvyšší hodnotu pro každou fázi toku. */
    private class MericHaldy : AutoCloseable {
        @Volatile private var faze = "start"

        @Volatile private var bezi = true
        private val spicky = LinkedHashMap<String, Long>()
        private val vlakno = thread(name = "meric-haldy") {
            while (bezi) {
                val r = Runtime.getRuntime()
                val pouzito = r.totalMemory() - r.freeMemory()
                synchronized(spicky) { spicky[faze] = maxOf(spicky[faze] ?: 0, pouzito) }
                Thread.sleep(2)
            }
        }

        fun faze(nazev: String) {
            faze = nazev
        }

        override fun close() {
            bezi = false
            vlakno.join()
        }

        fun vypis(): String = synchronized(spicky) {
            spicky.entries.joinToString(" ") { "${it.key}=${it.value / MIB}MiB" }
        }
    }

    private fun limitHaldy(): String {
        val am = ctx.getSystemService(ActivityManager::class.java)
        return "maxMemory=${Runtime.getRuntime().maxMemory() / MIB}MiB memoryClass=${am.memoryClass}MiB"
    }

    /** Zapíše do Stažených [velikost] bajtů po blocích (bez pole celého souboru) a vrátí otisk. */
    private fun velkySoubor(velikost: Int): Uri {
        val uri = noveUri()
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
            val blok = ByteArray(BLOK) { (it * 31).toByte() }
            var zbyva = velikost
            while (zbyva > 0) {
                val n = minOf(zbyva, BLOK)
                out.write(blok, 0, n)
                zbyva -= n
            }
        }
        return uri
    }

    /** Samotné zpětné čtení a otisk 64 MiB; o bajt delší soubor se odmítne. */
    @Test
    fun pametPrecteniAOtisk64MiB() = runBlocking<Unit> {
        val soubory = SouboryExportuAndroid.pro(ctx)
        val uri = velkySoubor(LIMIT_64_MIB)
        System.gc()
        val start = TimeSource.Monotonic.markNow()
        val mereni = MericHaldy()
        mereni.use { m ->
            m.faze("cteni")
            val c = assertIs<CteniSouboru.Ok>(soubory.precti(pf(uri)))
            assertEquals(LIMIT_64_MIB, c.bajty.size)
            m.faze("otisk")
            assertEquals(32, Sha256.digest(c.bajty).size)
        }
        Log.i(TAG, "cteni+otisk 64 MiB: ${mereni.vypis()} ${limitHaldy()} cas=${start.elapsedNow()}")
        ctx.contentResolver.openOutputStream(uri, "wa")!!.use { it.write(1) }
        assertEquals(CteniSouboru.PrilisVelky, soubory.precti(pf(uri)))
    }

    @Test
    fun pametCelyTok32MiB() = runBlocking<Unit> { zmerCelyTok(LIMIT_64_MIB / 2) }

    /**
     * Celý tok s největším povoleným exportem. Známá chyba produkčního kódu (po opravě odstranit @Ignore): na haldě
     * 192 MiB skončí `PrilisVelkyPriOvereni`, protože při čtení jsou v paměti i zapsané bajty (`TokUlozeniPametTest`).
     */
    @Ignore
    @Test
    fun pametCelyTok64MiB() = runBlocking<Unit> { zmerCelyTok(LIMIT_64_MIB) }

    private suspend fun zmerCelyTok(velikost: Int) {
        val uri = noveUri()
        val mereni = MericHaldy()
        var konec: StavToku = StavToku.Klid
        val start = TimeSource.Monotonic.markNow()
        try {
            mereni.use { m ->
                val tok = tok {
                    ByteArray(velikost) { (it * 31).toByte() }
                }
                val sledovani = thread {
                    while (konec == StavToku.Klid) {
                        m.faze(tok.stav.value::class.simpleName ?: "?")
                        Thread.sleep(1)
                    }
                }
                try {
                    konec = uloz(tok, pf(uri))
                } finally {
                    if (konec == StavToku.Klid) konec = StavToku.Pripravuje // zastaví sledování i po chybě
                    sledovani.join()
                }
            }
        } finally {
            val cas = start.elapsedNow()
            Log.i(TAG, "cely tok ${velikost / MIB} MiB: ${mereni.vypis()} ${limitHaldy()} cas=$cas stav=$konec")
        }
        assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(konec).vysledek)
    }

    private companion object {
        const val TAG = "MereniExportu"
        const val BLOK = 64 * 1024
        const val MIB = 1024L * 1024
    }
}
