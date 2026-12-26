package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Instrumentační testy dekodéru loga na `ImageDecoder` (docs/51 kap. 7.2, 11; AVD API 31): rozměry z hlavičky před
 * alokací, poškozený soubor, formáty podle bajtů, EXIF orientace, průhlednost na bílou a souběh. Obrázky vznikají
 * programově, žádné binární soubory v repu.
 */
class DekoderObrazkuAndroidTest {
    private val dekoder = BezpecnyDekoder(DekoderObrazkuAndroid())

    private fun bitmapa(sirka: Int, vyska: Int, barva: Int): Bitmap =
        Bitmap.createBitmap(sirka, vyska, Bitmap.Config.ARGB_8888).also { it.eraseColor(barva) }

    private fun zakoduj(b: Bitmap, format: Bitmap.CompressFormat): ByteArray =
        ByteArrayOutputStream().also { b.compress(format, 95, it) }.toByteArray()

    /**
     * PNG s platným podpisem, IHDR (včetně CRC), krátkým IDAT a IEND – dekodér má selhat už na hlavičce. Krátký
     * IDAT je pojistka: Skia čte hlavičku PNG po první IDAT; bez něj může libpng skončit („Missing IDAT“) dřív, než
     * se zavolá `OnHeaderDecodedListener`, a test by místo `PrilisVelkeRozmery` dostal `Poskozeny`.
     */
    private fun pngJenHlavicka(sirka: Int, vyska: Int): ByteArray {
        val ihdr = ByteArrayOutputStream().apply {
            writeInt(sirka)
            writeInt(vyska)
            write(byteArrayOf(8, 6, 0, 0, 0)) // 8 bit, RGBA, bez prokládání
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
            chunk("IHDR", ihdr)
            // zlib s jedním nulovým řádkem 16 B: data obrázku zbytek chybí
            val idat = ByteArrayOutputStream().also { z ->
                java.util.zip.DeflaterOutputStream(z).use { it.write(ByteArray(17)) }
            }.toByteArray()
            chunk("IDAT", idat)
            chunk("IEND", ByteArray(0))
        }.toByteArray()
    }

    private fun ByteArrayOutputStream.writeInt(v: Int) {
        write(v ushr 24)
        write(v ushr 16)
        write(v ushr 8)
        write(v)
    }

    private fun ByteArrayOutputStream.chunk(typ: String, data: ByteArray) {
        writeInt(data.size)
        val telo = typ.toByteArray(Charsets.US_ASCII) + data
        write(telo)
        writeInt(CRC32().also { it.update(telo) }.value.toInt())
    }

    @Test
    fun hlavickaVelkaJakoTridsetTisicPrilisVelkeRozmery(): Unit = runBlocking {
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(pngJenHlavicka(30_000, 30_000)))
        // jedna strana nad 2 000
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(pngJenHlavicka(2_001, 10)))
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(pngJenHlavicka(10, 2_001)))
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(pngJenHlavicka(2_001, 2_001)))
    }

    @Test
    fun usekntyJpegJePoskozeny(): Unit = runBlocking {
        val b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val pixely = IntArray(400 * 400) { Color.rgb((it * 7) and 0xFF, (it * 13) and 0xFF, (it * 31) and 0xFF) }
        b.setPixels(pixely, 0, 400, 0, 0, 400, 400)
        val cely = zakoduj(b, Bitmap.CompressFormat.JPEG)
        assertEquals(VysledekDekodovani.Poskozeny, dekoder.dekoduj(cely.copyOf(cely.size / 3)))
    }

    @Test
    fun neplatnaDataSPlatnouMagiiJsouPoskozena(): Unit = runBlocking {
        val smeti = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3, 4)
        assertEquals(VysledekDekodovani.Poskozeny, dekoder.dekoduj(smeti))
    }

    @Test
    fun nepovoleneFormatyPodleBajtu(): Unit = runBlocking {
        val gif = "GIF89a".toByteArray() + ByteArray(20)
        val webp = "RIFF".toByteArray() + ByteArray(4) + "WEBPVP8 ".toByteArray() + ByteArray(20)
        val bmp = "BM".toByteArray() + ByteArray(40)
        for (vstup in listOf(gif, webp, bmp, ByteArray(0))) {
            assertEquals(VysledekDekodovani.NepodporovanyFormat, dekoder.dekoduj(vstup))
        }
    }

    @Test
    fun jpegAPngSeDekoduji(): Unit = runBlocking {
        val b = bitmapa(300, 100, Color.BLACK)
        for (format in listOf(Bitmap.CompressFormat.PNG, Bitmap.CompressFormat.JPEG)) {
            val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(zakoduj(b, format)))
            assertEquals(ok.sirka * ok.vyska, ok.jas.size)
            assertTrue(ok.sirka > ok.vyska, "poměr stran 3:1 se zachová")
            assertTrue(ok.jas.all { (it.toInt() and 0xFF) < 10 }, "černá zůstane černá")
        }
    }

    @Test
    fun exifOrientaceSestVymeniStrany(): Unit = runBlocking {
        val jpeg = zakoduj(bitmapa(200, 100, Color.BLACK), Bitmap.CompressFormat.JPEG)
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val soubor = File.createTempFile("exif", ".jpg", cache)
        try {
            soubor.writeBytes(jpeg)
            ExifInterface(soubor.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
            val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(soubor.readBytes()))
            assertTrue(ok.vyska > ok.sirka, "po otočení o 90° je obrázek na výšku (${ok.sirka}x${ok.vyska})")
        } finally {
            soubor.delete()
        }
    }

    @Test
    fun pruhlednostSeKresliNaBilou(): Unit = runBlocking {
        val ok = assertIs<VysledekDekodovani.Ok>(
            dekoder.dekoduj(zakoduj(bitmapa(100, 100, Color.TRANSPARENT), Bitmap.CompressFormat.PNG)),
        )
        assertTrue(ok.jas.all { (it.toInt() and 0xFF) == 255 }, "plně průhledné body mají být bílé")
    }

    @Test
    fun souceneDekodovaniDruheJeZaneprazdneno(): Unit = runBlocking {
        val brana = CompletableDeferred<Unit>()
        val uvnitr = CompletableDeferred<Unit>()
        val skutecny = DekoderObrazkuAndroid()
        val zdrzeny = object : PlatformniDekoder {
            override val podporovano = true

            override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani {
                uvnitr.complete(Unit)
                brana.await()
                return skutecny.dekoduj(bajty, format)
            }
        }
        val d = BezpecnyDekoder(zdrzeny)
        val png = zakoduj(bitmapa(50, 50, Color.BLACK), Bitmap.CompressFormat.PNG)
        val prvni = async { d.dekoduj(png) }
        uvnitr.await()
        assertEquals(VysledekDekodovani.Zaneprazdneno, d.dekoduj(png))
        brana.complete(Unit)
        assertIs<VysledekDekodovani.Ok>(prvni.await())
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(png))
    }

    @Test
    fun jasBoduRec709NadBilou() {
        assertEquals(0, DekoderObrazkuAndroid.jasBodu(Color.BLACK))
        assertEquals(255, DekoderObrazkuAndroid.jasBodu(Color.WHITE))
        assertEquals(255, DekoderObrazkuAndroid.jasBodu(Color.TRANSPARENT))
        assertEquals(54, DekoderObrazkuAndroid.jasBodu(Color.RED))
        assertEquals(182, DekoderObrazkuAndroid.jasBodu(Color.GREEN))
        assertEquals(18, DekoderObrazkuAndroid.jasBodu(Color.BLUE))
    }
}
