package cz.ok3nko.pokladna.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Instrumentační testy `SouboryExportuAndroid` (docs/40 kap. 8, „EX1a – Android“; AVD API 31):
 * `"wt"` zkrátí (i proti `MediaStore.Downloads`), provider bez `"wt"` → ústup na `"w"` se zalogovaným typem a zbytek
 * odhalí čtení, `file://` a vlastní authority → `NeplatnyCil`, čtení limit + 1 B, kopie jen v adresáři, úklid jen
 * `isFile` + platný název + `lastModified` bez rekurze, neplatný název.
 */
class SouboryExportuAndroidTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var adresar: File
    private lateinit var tmpSoubor: File
    private val log = mutableListOf<String>()
    private val vytvoreneUri = mutableListOf<Uri>()

    private class Zachyt(private val cil: MutableList<String>) : LogWriter() {
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            cil += message
        }
    }

    private val logger = Logger(StaticConfig(logWriterList = listOf(Zachyt(log))), "Test")

    @BeforeTest
    fun priprava() {
        adresar = File(ctx.cacheDir, "export-csv-test-" + System.nanoTime())
        tmpSoubor = File(ctx.cacheDir, "provider-" + System.nanoTime() + ".bin")
    }

    @AfterTest
    fun uklid() {
        adresar.deleteRecursively()
        tmpSoubor.delete()
        vytvoreneUri.forEach { runCatching { ctx.contentResolver.delete(it, null, null) } }
    }

    private fun soubory(
        otevirak: OtevirakObsahu = ResolverOtevirak(ctx),
        ted: () -> Long = { System.currentTimeMillis() / 1000 },
    ) = SouboryExportuAndroid(otevirak, adresar, ctx.packageName, logger, ted)

    private fun pf(uri: Uri) = PlatformFile(AndroidFile.UriWrapper(uri))

    /**
     * Testovací „provider“ nad souborem [tmpSoubor]; [wt] = podporuje `"wt"` (jinak výjimka režimu jako u některých
     * providerů). Režim `"w"` soubor nezkracuje (zbytek starého obsahu zůstane).
     */
    private fun otevirakSouboru(wt: Boolean) = object : OtevirakObsahu {
        override fun vystup(uri: Uri, rezim: String): OutputStream? {
            if (rezim == "wt" && !wt) throw IllegalArgumentException("Invalid mode: wt")
            return RafVystup(tmpSoubor, zkratit = rezim == "wt")
        }

        override fun vstup(uri: Uri): InputStream? = tmpSoubor.inputStream()
    }

    /** Výstup, který při `zkratit = false` přepisuje od začátku bez zkrácení souboru. */
    private class RafVystup(soubor: File, zkratit: Boolean) : OutputStream() {
        private val raf = RandomAccessFile(soubor, "rw").also { if (zkratit) it.setLength(0) }

        override fun write(b: Int) = raf.write(b)

        override fun write(b: ByteArray, off: Int, len: Int) = raf.write(b, off, len)

        override fun close() = raf.close()
    }

    private val uriTest: Uri = Uri.parse("content://$AUTHORITY_TEST/soubor")

    @Test
    fun wtZkratiNaTestovacimProvideru() = runBlocking {
        val s = soubory(otevirakSouboru(wt = true))
        val dlouhy = ByteArray(1_000) { 7 }
        val kratky = ByteArray(10) { 1 }
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uriTest), dlouhy))
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uriTest), kratky))
        assertContentEquals(kratky, assertIs<CteniSouboru.Ok>(s.precti(pf(uriTest))).bajty)
        assertTrue(log.none { it.contains("ZapisBezZkraceni") })
    }

    @Test
    fun wtZkratiProtiMediaStoreDownloads() = runBlocking {
        val hodnoty = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "pokladna_TEST_2027_e1_v1_${System.nanoTime()}.csv")
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, hodnoty)!!
        vytvoreneUri += uri
        val s = soubory()
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uri), ByteArray(5_000) { 9 }))
        val kratky = "a;b\n1;2\n".encodeToByteArray()
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uri), kratky))
        assertContentEquals(kratky, assertIs<CteniSouboru.Ok>(s.precti(pf(uri))).bajty)
    }

    @Test
    fun providerBezWtUstoupiNaWAZbytekOdhaliCteni() = runBlocking {
        val s = soubory(otevirakSouboru(wt = false))
        val dlouhy = ByteArray(1_000) { 7 }
        val kratky = ByteArray(10) { 1 }
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uriTest), dlouhy))
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uriTest), kratky))
        assertTrue(log.any { it.contains("ZapisBezZkraceni") }, log.toString())
        // zbytek starého obsahu: čtení je delší než zapsané → ověření (délka / otisk) selže
        val precteno = assertIs<CteniSouboru.Ok>(s.precti(pf(uriTest))).bajty
        assertEquals(1_000, precteno.size)
        assertContentEquals(kratky, precteno.copyOf(10))
        // do logu jen typ, nikdy URI
        assertTrue(log.none { it.contains(AUTHORITY_TEST) || it.contains("content://") }, log.toString())
    }

    @Test
    fun fileAVlastniAuthorityJeNeplatnyCilBezIo() = runBlocking {
        val s = soubory()
        val soubor = File(ctx.cacheDir, "nesmi-vzniknout-" + System.nanoTime() + ".csv")
        assertEquals(VysledekSouboru.NeplatnyCil, s.zapis(pf(Uri.fromFile(soubor)), byteArrayOf(1)))
        assertEquals(VysledekSouboru.NeplatnyCil, s.zapis(PlatformFile(soubor), byteArrayOf(1)))
        assertFalse(soubor.exists())
        for (authority in listOf(ctx.packageName, ctx.packageName + ".filekit", ctx.packageName + ".x")) {
            val uri = Uri.parse("content://$authority/export-csv/x.csv")
            assertEquals(VysledekSouboru.NeplatnyCil, s.zapis(pf(uri), byteArrayOf(1)), authority)
            assertEquals(CteniSouboru.NeplatnyCil, s.precti(pf(uri)), authority)
        }
        // authority jen začínající stejným řetězcem (bez tečky) je cizí: neodmítne se jako cíl, selže až při otevření
        val cizi = Uri.parse("content://${ctx.packageName}evil/x")
        assertIs<VysledekSouboru.Chyba>(s.zapis(pf(cizi), byteArrayOf(1)))
    }

    @Test
    fun readLimitAPlusJedenBajt() = runBlocking {
        val s = soubory(otevirakSouboru(wt = true))
        tmpSoubor.writeBytes(ByteArray(100) { 3 })
        assertEquals(CteniSouboru.PrilisVelky, s.precti(pf(uriTest), limit = 99))
        assertEquals(100, assertIs<CteniSouboru.Ok>(s.precti(pf(uriTest), limit = 100)).bajty.size)
        assertEquals(100, assertIs<CteniSouboru.Ok>(s.precti(pf(uriTest), limit = 1_000)).bajty.size)
    }

    @Test
    fun kopieJenVAdresariAOdmitneNeplatnyNazev() = runBlocking {
        val s = soubory()
        val nazev = "pokladna_TEST_2027_e11_v1.csv"
        val r = assertIs<VysledekSouboru.Ok>(s.kopieProSdileni(nazev, "a;b\n".encodeToByteArray()))
        val soubor = File(requireNotNull(r.cesta))
        assertEquals(adresar.canonicalFile, soubor.canonicalFile.parentFile)
        assertEquals("a;b\n", soubor.readText())
        assertFalse(File(adresar, "$nazev.tmp").exists())
        for (zly in listOf("../x.csv", "a/b.csv", "pokladna_TEST_2027_e11_v1.csv/", "x.csv", "", "..")) {
            assertEquals(VysledekSouboru.NeplatnyNazev, s.kopieProSdileni(zly, byteArrayOf(1)), zly)
        }
        assertEquals(listOf(nazev), adresar.list()!!.toList())
        assertFalse(File(ctx.cacheDir, "x.csv").exists())
    }

    @Test
    fun uklidJenSouboryPlatnehoNazvuStarsiNez24hBezRekurze() = runBlocking {
        val ted = 2_000_000_000L
        adresar.mkdirs()
        val stare = (ted - 25 * 3600) * 1000
        val nove = (ted - 23 * 3600) * 1000
        fun soubor(nazev: String, kdy: Long, rodic: File = adresar) = File(rodic, nazev).apply {
            writeText("x")
            setLastModified(kdy)
        }

        val staryPlatny = soubor("pokladna_TEST_2027_e1_v1.csv", stare)
        val staryTmp = soubor("pokladna_TEST_2027_e2_v1.csv.tmp", stare)
        val novyPlatny = soubor("pokladna_TEST_2027_e3_v1.csv", nove)
        val staryCizi = soubor("jiny-soubor.csv", stare)
        val podadresar = File(adresar, "pokladna_TEST_2027_e4_v1.csv").apply { mkdirs() }
        val vPodadresari = soubor("pokladna_TEST_2027_e5_v1.csv", stare, rodic = podadresar)

        soubory(ted = { ted }).uklid()

        assertFalse(staryPlatny.exists())
        assertFalse(staryTmp.exists())
        assertTrue(novyPlatny.exists())
        assertTrue(staryCizi.exists())
        // podadresář se jménem exportu se nemaže (není soubor) a nic uvnitř se nehledá (bez rekurze)
        assertTrue(podadresar.isDirectory)
        assertTrue(vPodadresari.exists())
    }

    private companion object {
        const val AUTHORITY_TEST = "cz.ok3nko.pokladna.test.cizi"
    }
}
