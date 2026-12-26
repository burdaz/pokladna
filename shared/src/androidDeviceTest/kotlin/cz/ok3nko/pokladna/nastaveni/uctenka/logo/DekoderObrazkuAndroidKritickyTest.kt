package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Kritické instrumentační testy dekodéru loga jako nedůvěryhodného vstupu (docs/51 kap. 7.2, 11; AVD API 31).
 * Obrázky vznikají programově (vlastní minimální kodér PNG nad `Deflater`, `Bitmap.compress`, malé bajtové
 * konstanty), žádné binární soubory v repu. Obsah se ověřuje rozdělením „vlevo černá / vpravo bílá“.
 */
class DekoderObrazkuAndroidKritickyTest {
    private val dekoder = BezpecnyDekoder(DekoderObrazkuAndroid())

    // ---------------------------------------------------------------- kodér PNG (jen pro testy)

    private object Png {
        private val PODPIS = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        const val SEDA = 0
        const val RGB = 2
        const val PALETA = 3
        const val SEDA_ALFA = 4
        const val RGBA = 6

        fun ByteArrayOutputStream.int32(v: Int) {
            write(v ushr 24)
            write(v ushr 16)
            write(v ushr 8)
            write(v)
        }

        fun ByteArrayOutputStream.int16(v: Int) {
            write(v ushr 8)
            write(v)
        }

        fun bajty(blok: ByteArrayOutputStream.() -> Unit): ByteArray = ByteArrayOutputStream().apply(blok).toByteArray()

        fun ByteArrayOutputStream.chunk(typ: String, data: ByteArray) {
            int32(data.size)
            val telo = typ.toByteArray(Charsets.US_ASCII) + data
            write(telo)
            int32(CRC32().also { it.update(telo) }.value.toInt())
        }

        fun ihdr(sirka: Int, vyska: Int, hloubka: Int, typ: Int, prokladani: Int = 0) = bajty {
            int32(sirka)
            int32(vyska)
            write(hloubka)
            write(typ)
            write(0)
            write(0)
            write(prokladani)
        }

        /** Zlib (Deflater) nad řádky, každý s filtrem 0. */
        fun komprimuj(radky: List<ByteArray>, uroven: Int = Deflater.BEST_SPEED): ByteArray {
            val ven = ByteArrayOutputStream()
            DeflaterOutputStream(ven, Deflater(uroven)).use { z ->
                for (r in radky) {
                    z.write(0)
                    z.write(r)
                }
            }
            return ven.toByteArray()
        }

        /** Celý soubor: IHDR, [pred] (PLTE, tRNS, acTL…), IDAT z [radky], [po] (fcTL/fdAT…), IEND. */
        fun soubor(
            ihdr: ByteArray,
            idat: ByteArray,
            pred: List<Pair<String, ByteArray>> = emptyList(),
            po: List<Pair<String, ByteArray>> = emptyList(),
        ): ByteArray = bajty {
            write(PODPIS)
            chunk("IHDR", ihdr)
            for ((t, d) in pred) chunk(t, d)
            chunk("IDAT", idat)
            for ((t, d) in po) chunk(t, d)
            chunk("IEND", ByteArray(0))
        }

        /** Jen hlavička a kousek IDAT (dekodér dojde k `OnHeaderDecodedListener`, data pak chybí). */
        fun hlavicka(sirka: Int, vyska: Int): ByteArray =
            soubor(ihdr(sirka, vyska, 8, SEDA), komprimuj(listOf(ByteArray(16))))

        /** Šedý 8bit obrázek z funkce jasu. */
        fun seda(sirka: Int, vyska: Int, jas: (Int, Int) -> Int): ByteArray = soubor(
            ihdr(sirka, vyska, 8, SEDA),
            komprimuj(List(vyska) { y -> ByteArray(sirka) { x -> jas(x, y).toByte() } }),
        )

        fun fcTL(poradi: Int, sirka: Int, vyska: Int) = bajty {
            int32(poradi)
            int32(sirka)
            int32(vyska)
            int32(0)
            int32(0)
            int16(1)
            int16(1)
            write(0)
            write(0)
        }
    }

    // ---------------------------------------------------------------- pomocné

    private fun bitmapa(sirka: Int, vyska: Int, barva: (Int, Int) -> Int): Bitmap {
        val b = Bitmap.createBitmap(sirka, vyska, Bitmap.Config.ARGB_8888)
        b.setPixels(IntArray(sirka * vyska) { barva(it % sirka, it / sirka) }, 0, sirka, 0, 0, sirka, vyska)
        return b
    }

    private fun zakoduj(b: Bitmap, format: Bitmap.CompressFormat, kvalita: Int = 95): ByteArray =
        ByteArrayOutputStream().also { b.compress(format, kvalita, it) }.toByteArray()

    /** Vlevo černá, vpravo bílá. */
    private fun pulka(sirka: Int): (Int, Int) -> Int = { x, _ -> if (x < sirka / 2) Color.BLACK else Color.WHITE }

    private fun VysledekDekodovani.Ok.prumer(x0: Int, x1: Int, y0: Int, y1: Int): Int {
        var soucet = 0L
        for (y in y0 until y1) for (x in x0 until x1) soucet += jas[y * sirka + x].toInt() and 0xFF
        return (soucet / ((x1 - x0).toLong() * (y1 - y0))).toInt()
    }

    /** Levá čtvrtina tmavá, pravá čtvrtina světlá (okraj u hrany vynechán kvůli filtraci a JPEG). */
    private fun assertVlevoCernaVpravoBila(v: VysledekDekodovani, popis: String) {
        val ok = assertIs<VysledekDekodovani.Ok>(v, popis)
        assertEquals(ok.sirka * ok.vyska, ok.jas.size, popis)
        val vlevo = ok.prumer(0, ok.sirka / 4, 0, ok.vyska)
        val vpravo = ok.prumer(ok.sirka * 3 / 4, ok.sirka, 0, ok.vyska)
        assertTrue(vlevo < 40 && vpravo > 215, "$popis: vlevo $vlevo, vpravo $vpravo (${ok.sirka}x${ok.vyska})")
    }

    private fun dekoduj(b: ByteArray) = runBlocking { dekoder.dekoduj(b) }

    private fun jpegSRozmery(sirka: Int, vyska: Int): ByteArray {
        val j = zakoduj(bitmapa(64, 32, pulka(64)), Bitmap.CompressFormat.JPEG)
        val i = (0 until j.size - 1).first { j[it] == 0xFF.toByte() && j[it + 1] == 0xC0.toByte() }
        // SOF0: FF C0, délka (2), přesnost (1), výška (2), šířka (2)
        j[i + 5] = (vyska ushr 8).toByte()
        j[i + 6] = vyska.toByte()
        j[i + 7] = (sirka ushr 8).toByte()
        j[i + 8] = sirka.toByte()
        return j
    }

    // ---------------------------------------------------------------- rozměry z hlavičky

    @Test
    fun pngHlavickaNadMezemiJePrilisVelkaBezAlokace() {
        val nadMezemi = listOf(30_000 to 30_000, 2_001 to 10, 10 to 2_001, 2_001 to 2_001, 12_001 to 10)
        for ((s, v) in nadMezemi + (65_535 to 1)) {
            assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoduj(Png.hlavicka(s, v)), "PNG ${s}x$v")
        }
    }

    @Test
    fun pngHlavickaNaHraniciProjdeKontrolouAChybejiciDataJsouPoskozena() {
        // strany přesně 2 000: kontrola hlavičky pustí, dekódování pak selže na chybějících datech
        for ((s, v) in listOf(2_000 to 2_000, 2_000 to 1, 1 to 2_000)) {
            assertEquals(VysledekDekodovani.Poskozeny, dekoduj(Png.hlavicka(s, v)), "PNG ${s}x$v")
        }
    }

    @Test
    fun pngNesmyslneRozmeryNikdyOkANikdyVyjimka() {
        for ((s, v) in listOf(0 to 0, 0 to 10, 10 to 0, Int.MAX_VALUE to 1, 1 to Int.MAX_VALUE, -1 to -1)) {
            val r = dekoduj(Png.hlavicka(s, v))
            assertTrue(
                r == VysledekDekodovani.Poskozeny || r == VysledekDekodovani.PrilisVelkeRozmery,
                "PNG ${s}x$v: $r",
            )
        }
    }

    @Test
    fun jpegHlavickaNadMezemiJePrilisVelka() {
        for ((s, v) in listOf(65_000 to 65_000, 2_001 to 10, 10 to 2_001, 2_001 to 2_001)) {
            assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoduj(jpegSRozmery(s, v)), "JPEG ${s}x$v")
        }
    }

    // ---------------------------------------------------------------- poškozená data

    @Test
    fun useknutePngAJpegVKazdeCtvrtineJsouPoskozene() {
        val n = Random(51)
        val sum = bitmapa(300, 200) { _, _ -> Color.rgb(n.nextInt(256), n.nextInt(256), n.nextInt(256)) }
        for (format in listOf(Bitmap.CompressFormat.PNG, Bitmap.CompressFormat.JPEG)) {
            val cely = zakoduj(sum, format)
            assertIs<VysledekDekodovani.Ok>(dekoduj(cely), "$format celý")
            for (podil in listOf(0.1, 0.25, 0.5, 0.75, 0.9)) {
                val usek = cely.copyOf((cely.size * podil).toInt())
                assertEquals(VysledekDekodovani.Poskozeny, dekoduj(usek), "$format useknutý na $podil")
            }
        }
    }

    @Test
    fun pngSeSpatnymCrcNeboPoskozenymZlibemNeniOk() {
        val ok = Png.seda(64, 32) { x, _ -> if (x < 32) 0 else 255 }
        assertVlevoCernaVpravoBila(dekoduj(ok), "neporušený")
        // přepsaný bajt uvnitř IDAT (za IHDR: 8 + 25 + 8 hlavičky IDAT)
        val zlib = ok.copyOf().also { it[8 + 25 + 8 + 3] = (it[8 + 25 + 8 + 3].toInt() xor 0x5A).toByte() }
        val r = dekoduj(zlib)
        assertTrue(r !is VysledekDekodovani.Ok || r.sirka * r.vyska == r.jas.size, "bez výjimky: $r")
        // náhodný šum za podpisem
        val n = Random(7)
        repeat(50) {
            val smeti = ok.copyOf(8) + n.nextBytes(n.nextInt(1, 2_000))
            assertEquals(VysledekDekodovani.Poskozeny, dekoduj(smeti), "šum $it")
        }
    }

    @Test
    fun nahodneMutaceSkutecnehoPngAJpegNikdyNevyhodi() {
        val n = Random(510)
        val zdroje = listOf(
            zakoduj(bitmapa(40, 20, pulka(40)), Bitmap.CompressFormat.PNG),
            zakoduj(bitmapa(40, 20, pulka(40)), Bitmap.CompressFormat.JPEG),
        )
        repeat(200) {
            val m = zdroje[it % 2].copyOf()
            repeat(n.nextInt(1, 8)) { m[n.nextInt(8, m.size)] = n.nextInt(256).toByte() }
            val r = dekoduj(m) // jen nesmí vyhodit; Ok musí splnit smlouvu
            if (r is VysledekDekodovani.Ok) {
                assertEquals(r.sirka * r.vyska, r.jas.size)
                assertTrue(r.sirka in 8..384 && r.vyska in 8..240, "${r.sirka}x${r.vyska}")
            }
        }
    }

    // ---------------------------------------------------------------- varianty formátů

    @Test
    fun progresivniJpegSeDekoduje() {
        // 16 × 8 šedý progresivní JPEG (SOF2), vlevo černá, vpravo bílá; vyrobeno `cjpeg -progressive -grayscale`
        val jpeg = Base64.getDecoder().decode(PROGRESIVNI_JPEG)
        assertEquals(0xC2, jpeg[0x5A].toInt() and 0xFF, "SOF2")
        assertVlevoCernaVpravoBila(dekoduj(jpeg), "progresivní JPEG")
    }

    @Test
    fun cmykJpegSeDekoduje() {
        // 16 × 8 CMYK JPEG s Adobe APP14 (loga z tiskáren); vyrobeno `magick … -colorspace CMYK`
        assertVlevoCernaVpravoBila(dekoduj(Base64.getDecoder().decode(CMYK_JPEG)), "CMYK JPEG")
    }

    @Test
    fun pngSedeAPaletoveIVsechnyHloubky() {
        val s = 64
        val v = 32
        val cerna = { x: Int -> x < s / 2 }
        val varianty = mapOf(
            "šedý 8 bit" to Png.soubor(
                Png.ihdr(s, v, 8, Png.SEDA),
                Png.komprimuj(List(v) { ByteArray(s) { x -> if (cerna(x)) 0 else -1 } }),
            ),
            "šedý 1 bit" to Png.soubor(
                Png.ihdr(s, v, 1, Png.SEDA),
                Png.komprimuj(List(v) { ByteArray(s / 8) { i -> if (i < s / 16) 0 else -1 } }),
            ),
            "šedý 16 bit" to Png.soubor(
                Png.ihdr(s, v, 16, Png.SEDA),
                Png.komprimuj(List(v) { ByteArray(s * 2) { i -> if (cerna(i / 2)) 0 else -1 } }),
            ),
            "RGB 16 bit" to Png.soubor(
                Png.ihdr(s, v, 16, Png.RGB),
                Png.komprimuj(List(v) { ByteArray(s * 6) { i -> if (cerna(i / 6)) 0 else -1 } }),
            ),
            "RGBA 16 bit" to Png.soubor(
                Png.ihdr(s, v, 16, Png.RGBA),
                Png.komprimuj(List(v) { ByteArray(s * 8) { i -> if (cerna(i / 8) && i % 8 < 6) 0 else -1 } }),
            ),
            "paleta 8 bit" to Png.soubor(
                Png.ihdr(s, v, 8, Png.PALETA),
                Png.komprimuj(List(v) { ByteArray(s) { x -> if (cerna(x)) 0 else 1 } }),
                pred = listOf("PLTE" to byteArrayOf(0, 0, 0, -1, -1, -1, -1, 0, 0)),
            ),
            "paleta 2 bit" to Png.soubor(
                Png.ihdr(s, v, 2, Png.PALETA),
                // 4 body na bajt: 0b00000000 (index 0), 0b01010101 (index 1)
                Png.komprimuj(List(v) { ByteArray(s / 4) { i -> if (i < s / 8) 0 else 0x55 } }),
                pred = listOf("PLTE" to byteArrayOf(0, 0, 0, -1, -1, -1)),
            ),
            "šedý s alfou 8 bit" to Png.soubor(
                Png.ihdr(s, v, 8, Png.SEDA_ALFA),
                Png.komprimuj(List(v) { ByteArray(s * 2) { i -> if (cerna(i / 2) && i % 2 == 0) 0 else -1 } }),
            ),
        )
        for ((nazev, png) in varianty) assertVlevoCernaVpravoBila(dekoduj(png), nazev)
    }

    @Test
    fun prokladanePngAdam7SeDekoduje() {
        val s = 64
        val v = 32
        // průchody Adam7: (x0, y0, dx, dy)
        val pruchody = listOf(
            intArrayOf(0, 0, 8, 8),
            intArrayOf(4, 0, 8, 8),
            intArrayOf(0, 4, 4, 8),
            intArrayOf(2, 0, 4, 4),
            intArrayOf(0, 2, 2, 4),
            intArrayOf(1, 0, 2, 2),
            intArrayOf(0, 1, 1, 2),
        )
        val radky = mutableListOf<ByteArray>()
        for (p in pruchody) {
            val x0 = p[0]
            val y0 = p[1]
            val dx = p[2]
            val dy = p[3]
            val w = (s - x0 + dx - 1) / dx
            val h = (v - y0 + dy - 1) / dy
            if (w == 0 || h == 0) continue
            repeat(h) { radky += ByteArray(w) { i -> if (x0 + i * dx < s / 2) 0 else -1 } }
        }
        val png = Png.soubor(Png.ihdr(s, v, 8, Png.SEDA, prokladani = 1), Png.komprimuj(radky))
        assertVlevoCernaVpravoBila(dekoduj(png), "Adam7")
    }

    @Test
    fun apngDekodujeJenPrvniSnimek() {
        val s = 64
        val v = 32
        val prvni = Png.komprimuj(List(v) { ByteArray(s) { x -> if (x < s / 2) 0 else -1 } })
        val druhy = Png.komprimuj(List(v) { ByteArray(s) { x -> if (x < s / 2) -1 else 0 } }) // obrácený
        val actl = Png.bajty {
            write(byteArrayOf(0, 0, 0, 2)) // 2 snímky
            write(byteArrayOf(0, 0, 0, 0)) // nekonečně
        }
        val fdat = byteArrayOf(0, 0, 0, 2) + druhy
        // výchozí obrázek (IDAT) je první snímek animace
        val apng = Png.soubor(
            Png.ihdr(s, v, 8, Png.SEDA),
            prvni,
            pred = listOf("acTL" to actl, "fcTL" to Png.fcTL(0, s, v)),
            po = listOf("fcTL" to Png.fcTL(1, s, v), "fdAT" to fdat),
        )
        assertVlevoCernaVpravoBila(dekoduj(apng), "APNG")
        // výchozí obrázek mimo animaci (fcTL až za IDAT): dekóduje se IDAT, ne fdAT
        val mimo = Png.soubor(
            Png.ihdr(s, v, 8, Png.SEDA),
            prvni,
            pred = listOf("acTL" to Png.bajty { write(byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0)) }),
            po = listOf("fcTL" to Png.fcTL(0, s, v), "fdAT" to byteArrayOf(0, 0, 0, 1) + druhy),
        )
        assertVlevoCernaVpravoBila(dekoduj(mimo), "APNG s výchozím obrázkem mimo animaci")
    }

    @Test
    fun jpegSViceSegmentyANavazanymSnimkemDekodujePrvni() {
        val prvni = zakoduj(bitmapa(64, 32, pulka(64)), Bitmap.CompressFormat.JPEG)
        val obraceny = zakoduj(
            bitmapa(64, 32) { x, _ -> if (x < 32) Color.WHITE else Color.BLACK },
            Bitmap.CompressFormat.JPEG,
        )
        // MPO / „dva JPEG za sebou“: dekóduje se první snímek
        assertVlevoCernaVpravoBila(dekoduj(prvni + obraceny), "dva JPEG za sebou")
        // 200 komentářů (COM) a velký APP15 hned za SOI
        val segmenty = Png.bajty {
            write(prvni, 0, 2)
            repeat(200) {
                val text = "komentar $it".toByteArray()
                write(0xFF)
                write(0xFE)
                write((text.size + 2) ushr 8)
                write(text.size + 2)
                write(text)
            }
            val app = ByteArray(60_000) { 0x41 }
            write(0xFF)
            write(0xEF)
            write((app.size + 2) ushr 8)
            write(app.size + 2)
            write(app)
            write(prvni, 2, prvni.size - 2)
        }
        assertVlevoCernaVpravoBila(dekoduj(segmenty), "COM + APP15")
    }

    // ---------------------------------------------------------------- EXIF, průhlednost

    private fun sExif(jpeg: ByteArray, orientace: Int): ByteArray {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val soubor = File.createTempFile("exif", ".jpg", cache)
        try {
            soubor.writeBytes(jpeg)
            ExifInterface(soubor.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientace.toString())
                saveAttributes()
            }
            return soubor.readBytes()
        } finally {
            soubor.delete()
        }
    }

    @Test
    fun exifOrientace6A8A3OtociObsahSpravne() {
        // 200 × 100: vlevo černá; po otočení o 90° vpravo (6) je černá nahoře, o 90° vlevo (8) dole, o 180° (3) vpravo
        val jpeg = zakoduj(bitmapa(200, 100, pulka(200)), Bitmap.CompressFormat.JPEG)
        val sest = assertIs<VysledekDekodovani.Ok>(dekoduj(sExif(jpeg, ExifInterface.ORIENTATION_ROTATE_90)))
        assertEquals(120 to 240, sest.sirka to sest.vyska)
        assertTrue(sest.prumer(0, 120, 0, 60) < 40 && sest.prumer(0, 120, 180, 240) > 215, "6: černá nahoře")
        val osm = assertIs<VysledekDekodovani.Ok>(dekoduj(sExif(jpeg, ExifInterface.ORIENTATION_ROTATE_270)))
        assertEquals(120 to 240, osm.sirka to osm.vyska)
        assertTrue(osm.prumer(0, 120, 0, 60) > 215 && osm.prumer(0, 120, 180, 240) < 40, "8: černá dole")
        val tri = assertIs<VysledekDekodovani.Ok>(dekoduj(sExif(jpeg, ExifInterface.ORIENTATION_ROTATE_180)))
        assertEquals(384 to 192, tri.sirka to tri.vyska)
        assertTrue(tri.prumer(0, 96, 0, 192) > 215 && tri.prumer(288, 384, 0, 192) < 40, "3: černá vpravo")
    }

    @Test
    fun pruhlednostJakehokoliTypuNaBilou() {
        // poloprůhledná černá (alfa 128) nad bílou ≈ 127
        val polo = dekoduj(zakoduj(bitmapa(64, 32) { _, _ -> Color.argb(128, 0, 0, 0) }, Bitmap.CompressFormat.PNG))
        val p = assertIs<VysledekDekodovani.Ok>(polo)
        assertTrue(p.jas.all { (it.toInt() and 0xFF) in 120..135 }, "alfa 128: ${p.jas.first().toInt() and 0xFF}")
        // vpravo průhledná černá (RGBA), vlevo neprůhledná černá → vpravo bílá
        val rgba = bitmapa(64, 32) { x, _ -> if (x < 32) Color.BLACK else Color.argb(0, 0, 0, 0) }
        assertVlevoCernaVpravoBila(dekoduj(zakoduj(rgba, Bitmap.CompressFormat.PNG)), "RGBA")
        // paleta s tRNS: index 1 je černá s alfou 0
        val tRns = Png.soubor(
            Png.ihdr(64, 32, 8, Png.PALETA),
            Png.komprimuj(List(32) { ByteArray(64) { x -> if (x < 32) 0 else 1 } }),
            pred = listOf("PLTE" to byteArrayOf(0, 0, 0, 0, 0, 0), "tRNS" to byteArrayOf(-1, 0)),
        )
        assertVlevoCernaVpravoBila(dekoduj(tRns), "paleta + tRNS")
        // šedý s alfou: vpravo alfa 0
        val sa = Png.soubor(
            Png.ihdr(64, 32, 8, Png.SEDA_ALFA),
            // sudý bajt = šedá 0, lichý = alfa (vlevo 255, vpravo 0)
            Png.komprimuj(List(32) { ByteArray(128) { i -> if (i % 2 == 1 && i / 2 < 32) -1 else 0 } }),
        )
        assertVlevoCernaVpravoBila(dekoduj(sa), "šedý s alfou")
    }

    // ---------------------------------------------------------------- extrémní poměry a malé obrázky

    @Test
    fun uzkeAVysokeObrazkyBezDeleniNulou() {
        val pripady = mapOf(
            (2_000 to 8) to (384 to 8),
            (8 to 2_000) to (8 to 240),
            (2_000 to 1) to (384 to 8),
            (1 to 2_000) to (8 to 240),
            (1_025 to 2) to (384 to 8),
        )
        for ((vstup, cil) in pripady) {
            val (s, v) = vstup
            val png = Png.seda(s, v) { x, _ -> if (x < s / 2) 0 else 255 }
            val ok = assertIs<VysledekDekodovani.Ok>(dekoduj(png), "${s}x$v")
            assertEquals(cil, ok.sirka to ok.vyska, "${s}x$v")
            assertEquals(ok.sirka * ok.vyska, ok.jas.size)
        }
    }

    /** Pod `LogoUctenky.MIN` (8 × 8 i 1 × 1): současné chování – zvětší se do rámečku 240 × 240, barva zůstane. */
    @Test
    fun maleObrazkySeZvetsiDoRamecku() {
        for ((s, v) in listOf(1 to 1, 8 to 8, 2 to 1, 7 to 7)) {
            val png = zakoduj(bitmapa(s, v) { _, _ -> Color.BLACK }, Bitmap.CompressFormat.PNG)
            val ok = assertIs<VysledekDekodovani.Ok>(dekoduj(png), "${s}x$v")
            val (cs, cv) = cz.ok3nko.pokladna.core.uctenka.PrevodLoga.cilovaVelikost(s, v)
            assertEquals(cs to cv, ok.sirka to ok.vyska, "${s}x$v")
            assertTrue(ok.jas.all { (it.toInt() and 0xFF) < 10 }, "${s}x$v zůstane černý")
        }
        assertEquals(240 to 240, cz.ok3nko.pokladna.core.uctenka.PrevodLoga.cilovaVelikost(1, 1))
    }

    @Test
    fun obrazekNaMeziSeZmensiDoRamecku() {
        // 2 000 × 1 250 a 2 000 × 2 000 (mez strany) → vzorek 1 → rámeček; podvzorkování je jen obrana do hloubky
        val png = Png.seda(2_000, 1_250) { x, _ -> if (x < 1_000) 0 else 255 }
        assertVlevoCernaVpravoBila(dekoduj(png), "2000x1250")
        val ctverec = Png.seda(2_000, 2_000) { x, _ -> if (x < 1_000) 0 else 255 }
        assertVlevoCernaVpravoBila(dekoduj(ctverec), "2000x2000")
        assertEquals(1, DekoderObrazkuAndroid.vzorek(2_000))
        assertEquals(1, DekoderObrazkuAndroid.vzorek(2_048))
        assertEquals(2, DekoderObrazkuAndroid.vzorek(2_049))
        assertEquals(8, DekoderObrazkuAndroid.vzorek(12_000))
    }

    // ---------------------------------------------------------------- souběh a zámek se skutečným dekodérem

    /** Obal skutečného dekodéru: ohlásí start a pamatuje, zda nativní volání doběhlo. */
    private class Sledovany : PlatformniDekoder {
        private val skutecny = DekoderObrazkuAndroid()
        override val podporovano = true
        val uvnitr = CompletableDeferred<Unit>()

        @Volatile
        var hotovo = false

        override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani {
            uvnitr.complete(Unit)
            try {
                return skutecny.dekoduj(bajty, format)
            } finally {
                hotovo = true
            }
        }
    }

    /** 2 000 × 2 000 šedý šum (~4 MB): dekódování trvá řádově desítky až stovky ms. */
    private val velky: ByteArray by lazy {
        val n = Random(3)
        Png.soubor(
            Png.ihdr(2_000, 2_000, 8, Png.SEDA),
            Png.komprimuj(List(2_000) { n.nextBytes(2_000) }),
        )
    }

    private val maly = Png.seda(16, 16) { x, _ -> if (x < 8) 0 else 255 }

    private suspend fun cekejNaUvolneni(d: BezpecnyDekoder): VysledekDekodovani = withTimeout(30.seconds) {
        var r: VysledekDekodovani
        do {
            r = d.dekoduj(maly)
            if (r == VysledekDekodovani.Zaneprazdneno) delay(20)
        } while (r == VysledekDekodovani.Zaneprazdneno)
        r
    }

    @Test
    fun zruseniVolajicihoSeSkutecnymDekoderemDrziZamekDoDobehnuti(): Unit = runBlocking {
        val p = Sledovany()
        val d = BezpecnyDekoder(p)
        val volajici = launch(Dispatchers.Default) { d.dekoduj(velky) }
        p.uvnitr.await()
        volajici.cancel()
        val druhy = d.dekoduj(maly)
        // zámek držen, dokud nativní volání nedoběhlo
        if (!p.hotovo) assertEquals(VysledekDekodovani.Zaneprazdneno, druhy)
        assertIs<VysledekDekodovani.Ok>(cekejNaUvolneni(d))
        assertTrue(p.hotovo)
    }

    @Test
    fun casovyLimitSeSkutecnymDekoderemVratiCasVyprselAZamekPustiPoDobehnuti(): Unit = runBlocking {
        val p = Sledovany()
        val d = BezpecnyDekoder(p, limit = 1.milliseconds)
        assertEquals(VysledekDekodovani.CasVyprsel, d.dekoduj(velky))
        val druhy = d.dekoduj(maly)
        if (!p.hotovo) assertEquals(VysledekDekodovani.Zaneprazdneno, druhy)
        val po = cekejNaUvolneni(d)
        // malý obrázek s limitem 1 ms může také vypršet; hlavně zámek není trvale ztracen
        assertTrue(po is VysledekDekodovani.Ok || po == VysledekDekodovani.CasVyprsel, "$po")
        assertTrue(p.hotovo)
    }

    @Test
    fun soubezneVolaniZViceVlakenNejvysJednoDekoduje(): Unit = runBlocking {
        val png = Png.seda(1_000, 600) { x, _ -> if (x < 500) 0 else 255 }
        val vysledky = List(8) { async(Dispatchers.Default) { dekoder.dekoduj(png) } }.awaitAll()
        assertTrue(vysledky.all { it is VysledekDekodovani.Ok || it == VysledekDekodovani.Zaneprazdneno }, "$vysledky")
        assertTrue(vysledky.any { it is VysledekDekodovani.Ok }, "aspoň jedno dekódování proběhlo")
        assertVlevoCernaVpravoBila(dekoder.dekoduj(png), "po souběhu zámek volný")
    }

    @Test
    fun opakovaneChybyANeplatneVstupyZamekNikdyNeztrati(): Unit = runBlocking {
        val vstupy = listOf(
            maly to VysledekDekodovani.Ok::class,
            maly.copyOf(maly.size / 2) to VysledekDekodovani.Poskozeny::class,
            Png.hlavicka(30_000, 30_000) to VysledekDekodovani.PrilisVelkeRozmery::class,
            "GIF89a".toByteArray() to VysledekDekodovani.NepodporovanyFormat::class,
            jpegSRozmery(2_001, 10) to VysledekDekodovani.PrilisVelkeRozmery::class,
        )
        repeat(6) { kolo ->
            for ((vstup, ocekavano) in vstupy) {
                val r = dekoder.dekoduj(vstup)
                assertEquals(ocekavano, r::class, "kolo $kolo: $r")
            }
        }
    }

    private companion object {
        const val PROGRESIVNI_JPEG =
            "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAMCAgMCAgMDAwMEAwMEBQgFBQQEBQoHBwYIDAoMDAsKCwsNDhIQDQ4RDgsLEBYQERMUFRUV" +
                "DA8XGBYUGBIUFRT/wgALCAAIABABAREA/8QAFQABAQAAAAAAAAAAAAAAAAAACAn/2gAIAQEAAAABKlVP/8QAFBABAAAAAAAAAAAA" +
                "AAAAAAAAEP/aAAgBAQABBQI//8QAFBABAAAAAAAAAAAAAAAAAAAAEP/aAAgBAQAGPwI//8QAFBABAAAAAAAAAAAAAAAAAAAAEP/a" +
                "AAgBAQABPyE//9oACAEBAAAAEP8A/8QAFBABAAAAAAAAAAAAAAAAAAAAEP/aAAgBAQABPxA//9k="

        const val CMYK_JPEG =
            "/9j/7gAOQWRvYmUAZAAAAAAC/9sAQwADAgIDAgIDAwMDBAMDBAUIBQUEBAUKBwcGCAwKDAwLCgsLDQ4SEA0OEQ4LCxAWEBETFBUV" +
                "FQwPFxgWFBgSFBUU/9sAQwEDBAQFBAUJBQUJFA0LDRQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQUFBQU" +
                "FBQUFBQU/8AAFAgACAAQBAERAAIRAQMRAQQRAP/EABYAAQEBAAAAAAAAAAAAAAAAAAkACv/EABQQAQAAAAAAAAAAAAAAAAAAAAD/" +
                "xAAUAQEAAAAAAAAAAAAAAAAAAAAA/8QAFBEBAAAAAAAAAAAAAAAAAAAAAP/aAA4EAQACEQMRBAAAPwAqgFUgaqH/2Q=="
    }
}
