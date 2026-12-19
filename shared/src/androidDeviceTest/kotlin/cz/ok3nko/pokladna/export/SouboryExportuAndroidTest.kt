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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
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
        // úklid Stažených se ověřuje: nesmazaný soubor by v zařízení zůstal bez povšimnutí
        val smazano = vytvoreneUri.sumOf { ctx.contentResolver.delete(it, null, null) }
        assertEquals(vytvoreneUri.size, smazano, "soubor ve Stažených zůstal")
    }

    private fun soubory(
        otevirak: OtevirakObsahu = ResolverOtevirak(ctx),
        ted: () -> Long = { System.currentTimeMillis() / 1000 },
    ) = SouboryExportuAndroid(otevirak, adresar, ctx.packageName, logger, ted)

    private fun pf(uri: Uri) = UmisteniFileKit(PlatformFile(AndroidFile.UriWrapper(uri)))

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
    fun wtZkratiNaTestovacimProvideru() = runBlocking<Unit> {
        val s = soubory(otevirakSouboru(wt = true))
        val dlouhy = ByteArray(1_000) { 7 }
        val kratky = ByteArray(10) { 1 }
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uriTest), dlouhy))
        assertIs<VysledekSouboru.Ok>(s.zapis(pf(uriTest), kratky))
        assertContentEquals(kratky, assertIs<CteniSouboru.Ok>(s.precti(pf(uriTest))).bajty)
        assertTrue(log.none { it.contains("ZapisBezZkraceni") })
    }

    @Test
    fun wtZkratiProtiMediaStoreDownloads() = runBlocking<Unit> {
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
    fun providerBezWtUstoupiNaWAZbytekOdhaliCteni() = runBlocking<Unit> {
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

    /** Odmítnutí `"wt"` hlásí provideři různými výjimkami; ústup na `"w"` a záznam typu platí pro každou. */
    @Test
    fun ustupNaWPoKazdeVyjimceRezimu() = runBlocking<Unit> {
        val vyjimky = listOf(
            IllegalArgumentException("content://tajne"),
            UnsupportedOperationException("content://tajne"),
            SecurityException("content://tajne"),
            FileNotFoundException("content://tajne"),
        )
        for (v in vyjimky) {
            val typ = v::class.simpleName
            log.clear()
            val rezimy = mutableListOf<String>()
            val otevirak = object : OtevirakObsahu {
                override fun vystup(uri: Uri, rezim: String): OutputStream? {
                    rezimy += rezim
                    if (rezim == "wt") throw v
                    return RafVystup(tmpSoubor, zkratit = false)
                }

                override fun vstup(uri: Uri): InputStream? = tmpSoubor.inputStream()
            }
            assertIs<VysledekSouboru.Ok>(soubory(otevirak).zapis(pf(uriTest), byteArrayOf(1)), typ)
            assertEquals(listOf("wt", "w"), rezimy, typ)
            assertEquals(listOf("export ZapisBezZkraceni vyjimka=$typ"), log)
        }
    }

    /** Selhání otevření, zápisu i zavření proudu je chyba, nikdy `Ok`; do logu jen typ. */
    @Test
    fun selhaniProuduJeChybaSTypem() = runBlocking<Unit> {
        fun otevirak(vystup: () -> OutputStream?, vstup: () -> InputStream?) = object : OtevirakObsahu {
            override fun vystup(uri: Uri, rezim: String) = vystup()

            override fun vstup(uri: Uri) = vstup()
        }

        val priZavreni = object : ByteArrayOutputStream() {
            override fun close() = throw IOException("content://tajne")
        }
        val priCteni = object : InputStream() {
            override fun read(): Int = throw IOException("content://tajne")
        }
        val chyba = VysledekSouboru.Chyba("IOException")
        assertEquals(chyba, soubory(otevirak({ null }, { null })).zapis(pf(uriTest), byteArrayOf(1)))
        assertEquals(chyba, soubory(otevirak({ priZavreni }, { null })).zapis(pf(uriTest), byteArrayOf(1)))
        val cteniChyba = CteniSouboru.Chyba("IOException")
        assertEquals(cteniChyba, soubory(otevirak({ null }, { null })).precti(pf(uriTest)))
        assertEquals(cteniChyba, soubory(otevirak({ null }, { priCteni })).precti(pf(uriTest)))
        assertTrue(log.isNotEmpty() && log.none { it.contains("tajne") }, log.toString())
    }

    @Test
    fun fileAVlastniAuthorityJeNeplatnyCilBezIo() = runBlocking<Unit> {
        val bezIo = object : OtevirakObsahu {
            override fun vystup(uri: Uri, rezim: String): OutputStream? = error("I/O nad odmítnutým cílem")

            override fun vstup(uri: Uri): InputStream? = error("I/O nad odmítnutým zdrojem")
        }
        val existujici = File(ctx.cacheDir, tmpSoubor.name).apply { writeText("x") }
        assertEquals(CteniSouboru.NeplatnyCil, soubory(bezIo).precti(pf(Uri.fromFile(existujici))))
        assertEquals(CteniSouboru.NeplatnyCil, soubory(bezIo).precti(UmisteniFileKit(PlatformFile(existujici))))
        assertEquals(VysledekSouboru.NeplatnyCil, soubory(bezIo).zapis(pf(Uri.fromFile(existujici)), byteArrayOf(1)))
        for (uri in listOf("content://${ctx.packageName}.filekit/x", "content:/x", "http://example.com/x", "x")) {
            assertEquals(VysledekSouboru.NeplatnyCil, soubory(bezIo).zapis(pf(Uri.parse(uri)), byteArrayOf(1)), uri)
            assertEquals(CteniSouboru.NeplatnyCil, soubory(bezIo).precti(pf(Uri.parse(uri))), uri)
        }
        val s = soubory()
        val soubor = File(ctx.cacheDir, "nesmi-vzniknout-" + System.nanoTime() + ".csv")
        assertEquals(VysledekSouboru.NeplatnyCil, s.zapis(pf(Uri.fromFile(soubor)), byteArrayOf(1)))
        assertEquals(VysledekSouboru.NeplatnyCil, s.zapis(UmisteniFileKit(PlatformFile(soubor)), byteArrayOf(1)))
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

    /**
     * Známá chyba produkčního kódu (po opravě odstranit @Ignore): `ContentResolver` předponu uživatele (`0@`)
     * z authority odstraní, takže adresa vede na vlastní provider, ale kontrola ji bere jako cizí.
     */
    @Test
    fun vlastniAuthoritySPredponouUzivateleJeNeplatnyCil() = runBlocking<Unit> {
        // důkaz, že systém předponu odstraní: zápis přes `0@media` dorazí do téhož souboru
        val hodnoty = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "pokladna_TEST_predpona_${System.nanoTime()}.csv")
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
        }
        val media = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, hodnoty)!!
        vytvoreneUri += media
        val sPredponou = media.buildUpon().encodedAuthority("0@${media.authority}").build()
        assertIs<VysledekSouboru.Ok>(soubory().zapis(pf(sPredponou), byteArrayOf(5)))
        assertEquals(1, assertIs<CteniSouboru.Ok>(soubory().precti(pf(media))).bajty.size)

        val uri = Uri.parse("content://0@${ctx.packageName}.filekit/export-csv/x.csv")
        assertEquals(VysledekSouboru.NeplatnyCil, soubory(otevirakSouboru(wt = true)).zapis(pf(uri), byteArrayOf(1)))
    }

    @Test
    fun readLimitAPlusJedenBajt() = runBlocking<Unit> {
        val s = soubory(otevirakSouboru(wt = true))
        tmpSoubor.writeBytes(ByteArray(100) { 3 })
        assertEquals(CteniSouboru.PrilisVelky, s.precti(pf(uriTest), limit = 99))
        assertEquals(100, assertIs<CteniSouboru.Ok>(s.precti(pf(uriTest), limit = 100)).bajty.size)
        assertEquals(100, assertIs<CteniSouboru.Ok>(s.precti(pf(uriTest), limit = 1_000)).bajty.size)
    }

    /**
     * Nekonečný zdroj s lživým `available()`: čtení se zastaví podle vlastního počítadla nejvýš blok (64 KiB) za
     * limitem a proud zavře.
     */
    @Test
    fun cteniNekonecnehoZdrojeSeZastaviPodlePocitadla() = runBlocking<Unit> {
        val limit = 200_000
        var vydano = 0L
        var zavreno = false
        val proud = object : InputStream() {
            override fun read(): Int = 1.also { vydano++ }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val n = minOf(len, 1_000) // provider vrací kratší části, než si čtenář řekne
                vydano += n
                return n
            }

            override fun available(): Int = 0

            override fun close() {
                zavreno = true
            }
        }
        val otevirak = object : OtevirakObsahu {
            override fun vystup(uri: Uri, rezim: String): OutputStream? = null

            override fun vstup(uri: Uri): InputStream? = proud
        }
        assertEquals(CteniSouboru.PrilisVelky, soubory(otevirak).precti(pf(uriTest), limit))
        assertTrue(vydano in (limit + 1L)..(limit + 64L * 1024), "přečteno $vydano B")
        assertTrue(zavreno)
    }

    @Test
    fun kopiePrepiseStarouAPredZapisemUklidi() = runBlocking<Unit> {
        val s = soubory()
        adresar.mkdirs()
        val staraKopie = File(adresar, "pokladna_TEST_2027_e1_v1.csv").apply {
            writeText("x")
            setLastModified(System.currentTimeMillis() - 25 * 3600 * 1000L)
        }
        val nazev = "pokladna_TEST_2027_e2_v1.csv"
        s.kopieProSdileni(nazev, "dlouhy puvodni obsah".encodeToByteArray())
        s.kopieProSdileni(nazev, "a".encodeToByteArray())
        assertEquals("a", File(adresar, nazev).readText())
        assertFalse(staraKopie.exists())
        assertEquals(listOf(nazev), adresar.list()!!.toList())
        val diakritika = "pokladna_TEST_2027_é1_v1.csv"
        val zle = listOf("$nazev\n", "$nazev.tmp", "/$nazev", "./$nazev", diakritika, "$nazev\u0000")
        for (n in zle) assertEquals(VysledekSouboru.NeplatnyNazev, s.kopieProSdileni(n, byteArrayOf(1)), n)
        assertEquals(listOf(nazev), adresar.list()!!.toList())
    }

    @Test
    fun uklidBezAdresareANaHranici24h() = runBlocking<Unit> {
        val ted = 2_000_000_000L
        val s = soubory(ted = { ted })
        s.uklid() // adresář ještě neexistuje
        assertFalse(adresar.exists())
        adresar.mkdirs()
        fun soubor(nazev: String, stariS: Long) = File(adresar, nazev).apply {
            writeText("x")
            setLastModified((ted - stariS) * 1000)
        }

        val presne = soubor("pokladna_TEST_2027_e1_v1.csv", 24 * 3600L)
        val starsi = soubor("pokladna_TEST_2027_e2_v1.csv", 24 * 3600L + 1)
        val ciziTmp = soubor("zaloha.db.tmp", 48 * 3600L)
        s.uklid()
        assertTrue(presne.exists())
        assertFalse(starsi.exists())
        assertTrue(ciziTmp.exists())
    }

    @Test
    fun kopieJenVAdresariAOdmitneNeplatnyNazev() = runBlocking<Unit> {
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
    fun uklidJenSouboryPlatnehoNazvuStarsiNez24hBezRekurze() = runBlocking<Unit> {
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
