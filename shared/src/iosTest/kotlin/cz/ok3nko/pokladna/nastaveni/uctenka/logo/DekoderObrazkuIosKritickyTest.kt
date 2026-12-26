@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.ObrazkyProTestIos.JPEG
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.ObrazkyProTestIos.PNG
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGRectMake
import platform.posix.memset
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_RLE
import platform.zlib.Z_STREAM_END
import platform.zlib.Z_STREAM_ERROR
import platform.zlib.crc32
import platform.zlib.deflate
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2_
import platform.zlib.z_stream
import platform.zlib.zlibVersion
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Kritické testy iOS dekodéru loga (docs/51 kap. 7.2, návrh PR B3 kap. 4 test 9): fuzz mutací PNG a JPEG,
 * dekompresní bomby (platné, plně zakódované obrázky 30 000 × 30 000, malé po kompresi) a velký JPEG v časovém
 * limitu obalu. Vše přes [BezpecnyDekoder]; platforma je obalená [SledovanyDekoder]em, který zaznamená výjimky
 * (obal je smí převést na `Poskozeny`, test je jen vypíše).
 */
class DekoderObrazkuIosKritickyTest {
    /** Předá volání [DekoderObrazkuIos] a zapamatuje si typy výjimek, které obal převedl. */
    private class SledovanyDekoder(private val platforma: PlatformniDekoder = DekoderObrazkuIos()) :
        PlatformniDekoder {
        val vyjimky = mutableListOf<String>()
        override val podporovano: Boolean get() = platforma.podporovano

        override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani = try {
            platforma.dekoduj(bajty, format)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            vyjimky += e::class.simpleName ?: "?"
            throw e
        }
    }

    // --- 1. Fuzz ---

    @Test
    fun fuzzMutacePngNikdyNespadne(): Unit = runBlocking {
        val zaklady = listOf(pestryObrazek(PNG, 64, 48), ObrazkyProTestIos.pngPaletaSPruhlednosti())
        fuzz("PNG", zaklady, Random(SEMENO_PNG), ::mutujPng)
    }

    @Test
    fun fuzzMutaceJpegNikdyNespadne(): Unit = runBlocking {
        val zaklady = listOf(pestryObrazek(JPEG, 64, 48), pestryObrazek(JPEG, 48, 40, orientace = 6))
        fuzz("JPEG", zaklady, Random(SEMENO_JPEG), ::mutujJpeg)
    }

    private suspend fun fuzz(
        nazev: String,
        zaklady: List<ByteArray>,
        nahoda: Random,
        mutuj: (ByteArray, Random) -> ByteArray,
    ) {
        val sledovany = SledovanyDekoder()
        val dekoder = BezpecnyDekoder(sledovany)
        // základy musí projít, jinak fuzz zkouší jen odmítnutí
        for (z in zaklady) overOk(assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(z), "$nazev základ"), nazev)
        val pocty = mutableMapOf<String, Int>()
        var nejdele = Duration.ZERO
        repeat(ITERACI) { i ->
            val vstup = mutuj(zaklady[i % zaklady.size], nahoda)
            val start = TimeSource.Monotonic.markNow()
            val vysledek = dekoder.dekoduj(vstup)
            val trvani = start.elapsedNow()
            if (trvani > nejdele) nejdele = trvani
            val klic = overVysledek(vysledek, vstup, "$nazev iterace $i (${vstup.size} B)")
            pocty[klic] = (pocty[klic] ?: 0) + 1
        }
        println(
            "DekoderObrazkuIosKritickyTest: $nazev fuzz $ITERACI iterací → $pocty, nejdéle $nejdele, " +
                "výjimky platformy ${sledovany.vyjimky.groupingBy { it }.eachCount()}",
        )
        assertTrue((pocty["Ok"] ?: 0) > 0, "$nazev: aspoň některé mutace se mají dekódovat ($pocty)")
        assertTrue((pocty["Poskozeny"] ?: 0) > 0, "$nazev: aspoň některé mutace se mají odmítnout ($pocty)")
        assertTrue(nejdele < LIMIT_ITERACE, "$nazev: nejdelší iterace $nejdele")
    }

    /** Ověří jeden výsledek fuzzu a vrátí klíč do statistiky. */
    private fun overVysledek(vysledek: VysledekDekodovani, vstup: ByteArray, popis: String): String {
        when (vysledek) {
            is VysledekDekodovani.Ok -> overOk(vysledek, popis)

            VysledekDekodovani.Poskozeny, VysledekDekodovani.PrilisVelkeRozmery -> Unit

            // ImageIO smí po mutaci rozpoznat jiný typ; bez platné magie to musí odmítnout už obal
            VysledekDekodovani.NepodporovanyFormat -> Unit

            VysledekDekodovani.CasVyprsel, VysledekDekodovani.Zaneprazdneno -> fail("$popis: $vysledek")
        }
        val magie = rozpoznejFormat(vstup) != null
        if (!magie) assertEquals(VysledekDekodovani.NepodporovanyFormat, vysledek, "$popis: bez magie")
        return when {
            vysledek is VysledekDekodovani.Ok -> "Ok"
            vysledek == VysledekDekodovani.NepodporovanyFormat && magie -> "NepodporovanyTypImageIO"
            else -> vysledek.toString()
        }
    }

    private fun overOk(ok: VysledekDekodovani.Ok, popis: String) {
        assertTrue(ok.sirka in LogoUctenky.MIN..LogoUctenky.MAX_SIRKA, "$popis: šířka ${ok.sirka}")
        assertTrue(ok.vyska in LogoUctenky.MIN..LogoUctenky.MAX_VYSKA, "$popis: výška ${ok.vyska}")
        // cilovaVelikost zvětšuje i zmenšuje do rámečku: aspoň jedna strana je na maximu
        assertTrue(
            ok.sirka == LogoUctenky.MAX_SIRKA || ok.vyska == LogoUctenky.MAX_VYSKA,
            "$popis: ${ok.sirka}x${ok.vyska} nevyplňuje rámeček",
        )
        assertEquals(ok.sirka * ok.vyska, ok.jas.size, "$popis: délka jasu")
    }

    /** 1–3 náhodné mutace za sebou; u PNG navíc rozměry v IHDR (s přepočteným CRC i bez) a délky chunků. */
    private fun mutujPng(zaklad: ByteArray, n: Random): ByteArray {
        var b = zaklad.copyOf()
        repeat(n.nextInt(1, 4)) {
            b = when (n.nextInt(7)) {
                0, 1 -> rozmeryPng(b, n)
                2 -> delkaChunku(b, n)
                else -> obecnaMutace(b, n)
            }
        }
        return b
    }

    private fun mutujJpeg(zaklad: ByteArray, n: Random): ByteArray {
        var b = zaklad.copyOf()
        repeat(n.nextInt(1, 4)) {
            b = when (n.nextInt(7)) {
                0, 1 -> rozmeryJpeg(b, n)
                2 -> delkaSegmentu(b, n)
                else -> obecnaMutace(b, n)
            }
        }
        return b
    }

    /** Přepis bajtů, převrácení bitu, vložení, smazání úseku, useknutí. */
    private fun obecnaMutace(b: ByteArray, n: Random): ByteArray {
        if (b.isEmpty()) return byteArrayOf(n.nextInt().toByte())
        return when (n.nextInt(5)) {
            0 -> b.copyOf().also { c -> repeat(n.nextInt(1, 9)) { c[n.nextInt(c.size)] = n.nextInt().toByte() } }

            1 -> b.copyOf().also { c ->
                val i = n.nextInt(c.size)
                c[i] = (c[i].toInt() xor (1 shl n.nextInt(8))).toByte()
            }

            2 -> {
                val i = n.nextInt(b.size + 1)
                b.copyOfRange(0, i) + n.nextBytes(n.nextInt(1, 17)) + b.copyOfRange(i, b.size)
            }

            3 -> {
                val od = n.nextInt(b.size)
                val doKonce = minOf(b.size, od + n.nextInt(1, 65))
                b.copyOfRange(0, od) + b.copyOfRange(doKonce, b.size)
            }

            else -> b.copyOf(n.nextInt(b.size))
        }
    }

    private fun rozmeryPng(b: ByteArray, n: Random): ByteArray {
        if (b.size < IHDR_KONEC + 4) return obecnaMutace(b, n)
        val c = b.copyOf()
        if (n.nextBoolean()) zapisInt(c, IHDR_SIRKA, rozmer32(n))
        if (n.nextBoolean()) zapisInt(c, IHDR_SIRKA + 4, rozmer32(n))
        if (n.nextInt(4) == 0) c[IHDR_SIRKA + 8] = listOf(1, 2, 4, 8, 16, 3, 0, 255)[n.nextInt(8)].toByte()
        // CRC IHDR přepočtené (rozměry se uvěří) nebo ponechané (chunk je vadný)
        if (n.nextInt(4) != 0) zapisInt(c, IHDR_KONEC, crc(c.copyOfRange(IHDR_TYP, IHDR_KONEC)))
        return c
    }

    private fun rozmer32(n: Random): Int = listOf(
        0, 1, 7, 8, 63, 64, 384, 1000, 2000, 2001, 4096, 30_000, 65_535, Int.MAX_VALUE, Int.MIN_VALUE, -1,
        n.nextInt(1, 2000),
    )[n.nextInt(17)]

    private fun delkaChunku(b: ByteArray, n: Random): ByteArray {
        val zacatky = mutableListOf<Int>()
        var i = PODPIS_PNG.toLong()
        while (i + 8 <= b.size) {
            zacatky += i.toInt()
            i += 12 + (ctiInt(b, i.toInt()).toLong() and 0xFFFF_FFFFL)
        }
        if (zacatky.isEmpty()) return obecnaMutace(b, n)
        val c = b.copyOf()
        val kde = zacatky[n.nextInt(zacatky.size)]
        val puvodni = ctiInt(c, kde)
        zapisInt(c, kde, listOf(0, 1, puvodni + 1, puvodni - 1, Int.MAX_VALUE, -1, -16)[n.nextInt(7)])
        return c
    }

    private fun rozmeryJpeg(b: ByteArray, n: Random): ByteArray {
        val sof = (0 until b.size - 9).firstOrNull {
            b[it] == 0xFF.toByte() && (b[it + 1].toInt() and 0xFF) in 0xC0..0xC2
        } ?: return obecnaMutace(b, n)
        val c = b.copyOf()
        val hodnoty = listOf(0, 1, 7, 8, 240, 384, 2000, 2001, 4096, 30_000, 65_535, n.nextInt(1, 2000))
        if (n.nextBoolean()) zapisShort(c, sof + 5, hodnoty[n.nextInt(hodnoty.size)])
        if (n.nextBoolean()) zapisShort(c, sof + 7, hodnoty[n.nextInt(hodnoty.size)])
        if (n.nextInt(4) == 0) c[sof + 9] = listOf(0, 1, 2, 3, 4, 255)[n.nextInt(6)].toByte()
        return c
    }

    private fun delkaSegmentu(b: ByteArray, n: Random): ByteArray {
        val delky = mutableListOf<Int>()
        var i = 2
        while (i + 4 <= b.size && b[i] == 0xFF.toByte()) {
            val znacka = b[i + 1].toInt() and 0xFF
            delky += i + 2
            if (znacka == 0xDA) break
            i += 2 + ctiShort(b, i + 2)
        }
        if (delky.isEmpty()) return obecnaMutace(b, n)
        val c = b.copyOf()
        val kde = delky[n.nextInt(delky.size)]
        val puvodni = ctiShort(c, kde)
        zapisShort(c, kde, listOf(0, 1, 2, 0xFFFF, puvodni + 1, puvodni - 1)[n.nextInt(6)] and 0xFFFF)
        return c
    }

    // --- 2. Dekompresní bomby ---

    @Test
    fun pngBomba30000x30000JePrilisVelka(): Unit = runBlocking {
        val dekoder = BezpecnyDekoder(DekoderObrazkuIos())
        // tentýž generátor v malém dá platný černý obrázek: data jsou skutečně úplná a dekódovatelná
        for ((bitu, popis) in listOf(1 to "1bit", 8 to "8bit šedý")) {
            val maly = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(pngNuly(400, 300, bitu)), "$popis 400x300")
            overOk(maly, popis)
            assertTrue(maly.jas.all { (it.toInt() and 0xFF) < 10 }, "$popis: samé nuly jsou černé")
        }
        for (bitu in listOf(1, 8)) {
            val bomba = pngNuly(BOMBA, BOMBA, bitu)
            val rozbaleno = (1L + (BOMBA.toLong() * bitu + 7) / 8) * BOMBA
            println("DekoderObrazkuIosKritickyTest: PNG bomba $bitu bit ${bomba.size} B, rozbaleno $rozbaleno B")
            assertTrue(bomba.size < LIMIT_SOUBORU_LOGA, "bomba $bitu bit má ${bomba.size} B, má být pod 10 MiB")
            assertEquals(FormatObrazku.PNG, rozpoznejFormat(bomba))
            // rozměry se musí přečíst z vlastností před dekódováním: Poskozeny by znamenalo, že ImageIO
            // vlastnosti nevrátil, a Ok, že se 900 Mpx dekódovalo
            assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(bomba), "PNG bomba $bitu bit")
        }
    }

    @Test
    fun jpegBomba30000x30000JePrilisVelka(): Unit = runBlocking {
        val dekoder = BezpecnyDekoder(DekoderObrazkuIos())
        // tentýž generátor v malém dá platný šedý obrázek (DC 0 = úroveň 128)
        val maly = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(jpegSedy(800, 600)), "JPEG 800x600")
        overOk(maly, "JPEG 800x600")
        assertTrue(maly.jas.all { (it.toInt() and 0xFF) in 110..150 }, "JPEG ze samých nul je šedý (~128)")
        val bomba = jpegSedy(BOMBA, BOMBA)
        println("DekoderObrazkuIosKritickyTest: JPEG bomba ${bomba.size} B (900 Mpx)")
        assertTrue(bomba.size < LIMIT_SOUBORU_LOGA, "JPEG bomba má ${bomba.size} B")
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(bomba))
        // těsně nad a na mezi strany 2000: nad se odmítne, na mezi se plně zakódovaný dekóduje v limitu
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(jpegSedy(2_001, 10)))
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(jpegSedy(10, 2_001)))
        val start = TimeSource.Monotonic.markNow()
        val naHranici = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(jpegSedy(2_000, 2_000)))
        println("DekoderObrazkuIosKritickyTest: JPEG 2000x2000 za ${start.elapsedNow()}")
        overOk(naHranici, "JPEG 2000x2000")
    }

    // --- 3. Velký obrázek v časovém limitu ---

    @Test
    fun velkyJpeg2000x1250JeOkVCasovemLimitu(): Unit = runBlocking {
        val jpeg = pestryObrazek(JPEG, 2_000, 1_250)
        assertTrue(jpeg.size < LIMIT_SOUBORU_LOGA, "JPEG 2000x1250 má ${jpeg.size} B, má být pod 10 MiB")
        val start = TimeSource.Monotonic.markNow()
        // obal vrátí CasVyprsel po 10 s, Ok tedy znamená dokončení v limitu
        val ok = assertIs<VysledekDekodovani.Ok>(BezpecnyDekoder(DekoderObrazkuIos()).dekoduj(jpeg))
        val trvani = start.elapsedNow()
        println("DekoderObrazkuIosKritickyTest: JPEG 2000x1250 (${jpeg.size} B) za $trvani")
        assertTrue(trvani < 10.seconds, "trvalo $trvani")
        overOk(ok, "JPEG 2000x1250")
        assertEquals(LogoUctenky.MAX_SIRKA to LogoUctenky.MAX_VYSKA, ok.sirka to ok.vyska)
        // obsah zůstal (pestré obdélníky): jas není konstantní
        assertTrue(ok.jas.toSet().size > 10, "jas má být pestrý")
    }

    @Test
    fun velkePng2000x1250JeOkVCasovemLimitu(): Unit = runBlocking {
        // PNG se zmenšuje až po plném dekódování (2000 × 1250 RGBA ~10 MB přechodně)
        val png = pestryObrazek(PNG, 2_000, 1_250)
        assertTrue(png.size < LIMIT_SOUBORU_LOGA, "PNG 2000x1250 má ${png.size} B, má být pod 10 MiB")
        val start = TimeSource.Monotonic.markNow()
        val ok = assertIs<VysledekDekodovani.Ok>(BezpecnyDekoder(DekoderObrazkuIos()).dekoduj(png))
        println("DekoderObrazkuIosKritickyTest: PNG 2000x1250 (${png.size} B) za ${start.elapsedNow()}")
        overOk(ok, "PNG 2000x1250")
    }

    // --- generátory ---

    /** Obrázek s pestrými obdélníky (pevné semeno) zakódovaný jako [typ]; JPEG s kvalitou 0,8. */
    private fun pestryObrazek(typ: String, sirka: Int, vyska: Int, orientace: Int? = null): ByteArray {
        val n = Random(SEMENO_OBRAZKU)
        val obr = ObrazkyProTestIos.obrazek(sirka, vyska, bezAlfy = typ == JPEG) { k ->
            vypln(k, 1.0, 1.0, 1.0, 0, 0, sirka, vyska)
            repeat(OBDELNIKU) {
                val w = n.nextInt(1, maxOf(2, sirka / 4))
                val h = n.nextInt(1, maxOf(2, vyska / 4))
                vypln(k, n.nextDouble(), n.nextDouble(), n.nextDouble(), n.nextInt(sirka), n.nextInt(vyska), w, h)
            }
        }
        try {
            val kvalita = if (typ == JPEG) 0.8 else null
            return ObrazkyProTestIos.zakoduj(obr, typ = typ, orientace = orientace, kvalita = kvalita)
        } finally {
            ObrazkyProTestIos.uvolni(obr)
        }
    }

    private fun vypln(k: CGContextRef, r: Double, g: Double, b: Double, x: Int, y: Int, w: Int, h: Int) {
        CGContextSetRGBFillColor(k, r, g, b, 1.0)
        CGContextFillRect(k, CGRectMake(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble()))
    }

    /**
     * Platný šedotónový PNG [sirka] × [vyska] ([bitu] 1 nebo 8) ze samých nul, IDAT skutečně zkomprimovaný
     * (zlib, `Z_RLE`, proudově po 1 MiB nul, bez alokace rozbalených dat).
     */
    private fun pngNuly(sirka: Int, vyska: Int, bitu: Int): ByteArray {
        val radek = 1L + (sirka.toLong() * bitu + 7) / 8
        val ihdr = ByteArray(0).plusInt(sirka).plusInt(vyska) + byteArrayOf(bitu.toByte(), 0, 0, 0, 0)
        return byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + chunk("IHDR", ihdr) +
            chunk("IDAT", zlibNul(radek * vyska)) + chunk("IEND", ByteArray(0))
    }

    private fun zlibNul(pocet: Long): ByteArray = memScoped {
        val s = alloc<z_stream>()
        memset(s.ptr, 0, sizeOf<z_stream>().toULong())
        val vstup = allocArray<UByteVar>(VSTUP)
        memset(vstup, 0, VSTUP.toULong())
        val vystup = allocArray<UByteVar>(VYSTUP)
        val verze = zlibVersion()?.toKString()
        val rc = deflateInit2_(s.ptr, 9, Z_DEFLATED, 15, 9, Z_RLE, verze, sizeOf<z_stream>().toInt())
        check(rc == Z_OK) { "deflateInit2_: $rc" }
        val casti = mutableListOf<ByteArray>()
        try {
            var zbyva = pocet
            var stav = Z_OK
            do {
                val davka = minOf(zbyva, VSTUP.toLong()).toInt()
                zbyva -= davka
                s.next_in = vstup
                s.avail_in = davka.toUInt()
                val flush = if (zbyva == 0L) Z_FINISH else Z_NO_FLUSH
                do {
                    s.next_out = vystup
                    s.avail_out = VYSTUP.toUInt()
                    stav = deflate(s.ptr, flush)
                    check(stav != Z_STREAM_ERROR) { "deflate" }
                    val hotovo = VYSTUP - s.avail_out.toInt()
                    if (hotovo > 0) casti += vystup.reinterpret<ByteVar>().readBytes(hotovo)
                } while (s.avail_out == 0u)
            } while (flush != Z_FINISH)
            check(stav == Z_STREAM_END) { "deflate nedokončen: $stav" }
        } finally {
            deflateEnd(s.ptr)
        }
        val vysledek = ByteArray(casti.sumOf { it.size })
        var pozice = 0
        for (c in casti) {
            c.copyInto(vysledek, pozice)
            pozice += c.size
        }
        vysledek
    }

    /**
     * Platný baseline JPEG [sirka] × [vyska], 1 složka (šedý), všechny koeficienty 0 (úroveň 128). Vlastní Huffmanovy
     * tabulky s jediným kódem délky 1 (DC kategorie 0, AC EOB): blok = 2 bity `00`, entropická data jsou samé nuly
     * bez vkládání bajtů. 30 000 × 30 000 = 14 062 500 bloků ≈ 3,5 MB.
     */
    private fun jpegSedy(sirka: Int, vyska: Int): ByteArray {
        val jedinyKod = ByteArray(16).also { it[0] = 1 } + byteArrayOf(0)
        val hlavicka = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) +
            segment(0xDB, byteArrayOf(0) + ByteArray(64) { 1 }) +
            segment(0xC0, byteArrayOf(8) + short(vyska) + short(sirka) + byteArrayOf(1, 1, 0x11, 0)) +
            segment(0xC4, byteArrayOf(0x00) + jedinyKod) +
            segment(0xC4, byteArrayOf(0x10) + jedinyKod) +
            segment(0xDA, byteArrayOf(1, 1, 0x00, 0, 63, 0))
        val bloku = ((sirka + 7L) / 8) * ((vyska + 7L) / 8)
        val bitu = bloku * 2
        val data = ByteArray(((bitu + 7) / 8).toInt())
        // výplň posledního bajtu jedničkami (T.81 F.1.2.3)
        val zbytek = (bitu % 8).toInt()
        if (zbytek != 0) data[data.size - 1] = (0xFF ushr zbytek).toByte()
        return hlavicka + data + byteArrayOf(0xFF.toByte(), 0xD9.toByte())
    }

    private fun segment(znacka: Int, telo: ByteArray) =
        byteArrayOf(0xFF.toByte(), znacka.toByte()) + short(telo.size + 2) + telo

    private fun short(v: Int) = byteArrayOf((v ushr 8).toByte(), v.toByte())

    private fun ByteArray.plusInt(v: Int) =
        this + byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    private fun chunk(typ: String, data: ByteArray): ByteArray {
        val telo = typ.encodeToByteArray() + data
        return ByteArray(0).plusInt(data.size) + telo + ByteArray(0).plusInt(crc(telo))
    }

    private fun crc(bajty: ByteArray): Int = bajty.usePinned {
        crc32(0u, it.addressOf(0).reinterpret(), bajty.size.toUInt()).toInt()
    }

    private fun ctiInt(b: ByteArray, i: Int): Int = ((b[i].toInt() and 0xFF) shl 24) or
        ((b[i + 1].toInt() and 0xFF) shl 16) or ((b[i + 2].toInt() and 0xFF) shl 8) or (b[i + 3].toInt() and 0xFF)

    private fun zapisInt(b: ByteArray, i: Int, v: Int) {
        b[i] = (v ushr 24).toByte()
        b[i + 1] = (v ushr 16).toByte()
        b[i + 2] = (v ushr 8).toByte()
        b[i + 3] = v.toByte()
    }

    private fun ctiShort(b: ByteArray, i: Int): Int = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    private fun zapisShort(b: ByteArray, i: Int, v: Int) {
        b[i] = (v ushr 8).toByte()
        b[i + 1] = v.toByte()
    }

    private companion object {
        const val ITERACI = 200
        const val SEMENO_PNG = 20_261_225
        const val SEMENO_JPEG = 20_261_226
        const val SEMENO_OBRAZKU = 42
        const val OBDELNIKU = 300
        const val BOMBA = 30_000
        const val VSTUP = 1 shl 20
        const val VYSTUP = 1 shl 16
        const val PODPIS_PNG = 8
        const val IHDR_TYP = 12
        const val IHDR_SIRKA = 16
        const val IHDR_KONEC = 29
        val LIMIT_ITERACE = 5.seconds
    }
}
