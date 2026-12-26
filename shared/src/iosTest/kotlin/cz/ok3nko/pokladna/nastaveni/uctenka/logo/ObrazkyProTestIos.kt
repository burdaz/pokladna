@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringRef
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGColorSpaceCreateDeviceGray
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetGrayFillColor
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGBitmapByteOrder32Big
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSMutableData
import platform.ImageIO.CGImageDestinationAddImage
import platform.ImageIO.CGImageDestinationCreateWithData
import platform.ImageIO.CGImageDestinationFinalize
import platform.ImageIO.kCGImageDestinationLossyCompressionQuality
import platform.ImageIO.kCGImagePropertyOrientation

/** Programově generované obrázky pro testy iOS dekodéru loga (žádné binární soubory v repu). */
internal object ObrazkyProTestIos {
    const val PNG = "public.png"
    const val JPEG = "public.jpeg"

    private fun klic(k: CFStringRef?): Any? = CFBridgingRelease(CFRetain(k))

    /**
     * Obrázek [sirka] × [vyska] z kontextu sRGB (RGBA premultiplikovaný; [bezAlfy] = bez průhlednosti, pro JPEG).
     * Počátek [kresli] je vlevo dole (CG), kontext začíná průhledný (u [bezAlfy] černý).
     */
    fun obrazek(sirka: Int, vyska: Int, bezAlfy: Boolean = false, kresli: (CGContextRef) -> Unit): CGImageRef {
        val prostor = checkNotNull(CGColorSpaceCreateWithName(kCGColorSpaceSRGB))
        val alfa = if (bezAlfy) {
            CGImageAlphaInfo.kCGImageAlphaNoneSkipLast
        } else {
            CGImageAlphaInfo.kCGImageAlphaPremultipliedLast
        }
        val info = alfa.value or kCGBitmapByteOrder32Big
        val kontext = checkNotNull(CGBitmapContextCreate(null, sirka.toULong(), vyska.toULong(), 8u, 0u, prostor, info))
        try {
            kresli(kontext)
            return checkNotNull(CGBitmapContextCreateImage(kontext))
        } finally {
            CGContextRelease(kontext)
            CGColorSpaceRelease(prostor)
        }
    }

    /** 8bitový šedotónový obrázek (DeviceGray) vyplněný hodnotou [sedost] 0.0–1.0. */
    fun sedyObrazek(sirka: Int, vyska: Int, sedost: Double): CGImageRef {
        val prostor = CGColorSpaceCreateDeviceGray()
        val info = CGImageAlphaInfo.kCGImageAlphaNone.value
        val kontext = checkNotNull(CGBitmapContextCreate(null, sirka.toULong(), vyska.toULong(), 8u, 0u, prostor, info))
        try {
            CGContextSetGrayFillColor(kontext, sedost, 1.0)
            CGContextFillRect(kontext, cely(sirka, vyska))
            return checkNotNull(CGBitmapContextCreateImage(kontext))
        } finally {
            CGContextRelease(kontext)
            CGColorSpaceRelease(prostor)
        }
    }

    private fun cely(sirka: Int, vyska: Int) = CGRectMake(0.0, 0.0, sirka.toDouble(), vyska.toDouble())

    /** Jednobarevný obrázek (složky 0.0–1.0, [a] = alfa, kreslí se jako premultiplikovaná). */
    fun jednobarevny(
        sirka: Int,
        vyska: Int,
        r: Double,
        g: Double,
        b: Double,
        a: Double = 1.0,
        bezAlfy: Boolean = false,
    ) = obrazek(sirka, vyska, bezAlfy) { k ->
        CGContextSetRGBFillColor(k, r, g, b, a)
        CGContextFillRect(k, cely(sirka, vyska))
    }

    /**
     * Zakóduje [obrazky] do PNG ([typ] = [PNG]) nebo JPEG ([JPEG]); [orientace] (EXIF 1–8) a [kvalita] jdou do
     * vlastností. Obrázky se neuvolňují (patří volajícímu). Nepovedené kódování = výjimka testu.
     */
    fun zakoduj(vararg obrazky: CGImageRef, typ: String, orientace: Int? = null, kvalita: Double? = null): ByteArray {
        val data = NSMutableData()
        val cfData = CFBridgingRetain(data)
        val cfTyp = CFBridgingRetain(typ)
        val cil = checkNotNull(
            CGImageDestinationCreateWithData(cfData?.reinterpret(), cfTyp?.reinterpret(), obrazky.size.toULong(), null),
        )
        try {
            val vlastnosti = mutableMapOf<Any?, Any?>()
            if (orientace != null) vlastnosti[klic(kCGImagePropertyOrientation)] = orientace
            if (kvalita != null) vlastnosti[klic(kCGImageDestinationLossyCompressionQuality)] = kvalita
            val cfVlastnosti = CFBridgingRetain(vlastnosti)
            try {
                for (o in obrazky) CGImageDestinationAddImage(cil, o, cfVlastnosti?.reinterpret())
            } finally {
                CFRelease(cfVlastnosti)
            }
            check(CGImageDestinationFinalize(cil)) { "kódování $typ selhalo" }
        } finally {
            CFRelease(cil)
            CFRelease(cfTyp)
            CFRelease(cfData)
        }
        return checkNotNull(data.bytes).readBytes(data.length.toInt())
    }

    fun uvolni(o: CGImageRef) = CGImageRelease(o)

    // --- ruční stavba PNG (hlavička, paleta + tRNS) ---

    private fun crc32(bajty: ByteArray): Int {
        var c = -1
        for (b in bajty) {
            c = c xor (b.toInt() and 0xFF)
            repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor CRC_POLYNOM else c ushr 1 }
        }
        return c.inv()
    }

    private fun adler32(bajty: ByteArray): Int {
        var a = 1
        var b = 0
        for (x in bajty) {
            a = (a + (x.toInt() and 0xFF)) % ADLER_MOD
            b = (b + a) % ADLER_MOD
        }
        return (b shl 16) or a
    }

    private fun ByteArray.plusInt(v: Int) =
        this + byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    private fun chunk(typ: String, data: ByteArray): ByteArray {
        val telo = typ.encodeToByteArray() + data
        return ByteArray(0).plusInt(data.size) + telo + ByteArray(0).plusInt(crc32(telo))
    }

    /** Zlib proud z nekomprimovaných bloků po nejvýš 65 535 B. */
    private fun zlibBezKomprese(data: ByteArray): ByteArray {
        val vystup = ByteArrayBuilder()
        vystup.add(byteArrayOf(0x78, 0x01))
        var od = 0
        do {
            val delka = minOf(MAX_STORED, data.size - od)
            val posledni = od + delka >= data.size
            vystup.add(
                byteArrayOf(
                    if (posledni) 1 else 0,
                    delka.toByte(),
                    (delka ushr 8).toByte(),
                    delka.inv().toByte(),
                    (delka.inv() ushr 8).toByte(),
                ),
            )
            vystup.add(data.copyOfRange(od, od + delka))
            od += delka
        } while (!posledni)
        vystup.add(ByteArray(0).plusInt(adler32(data)))
        return vystup.toByteArray()
    }

    private class ByteArrayBuilder {
        private val casti = mutableListOf<ByteArray>()

        fun add(b: ByteArray) {
            casti += b
        }

        fun toByteArray(): ByteArray {
            val vysledek = ByteArray(casti.sumOf { it.size })
            var pozice = 0
            for (c in casti) {
                c.copyInto(vysledek, pozice)
                pozice += c.size
            }
            return vysledek
        }
    }

    /** Platný 1bitový šedotónový PNG [sirka] × [vyska], samé nuly (černá); s plnými daty, takže ho ImageIO dekóduje. */
    fun pngCernyJedenBit(sirka: Int, vyska: Int): ByteArray {
        val radek = 1 + (sirka + 7) / 8
        return PODPIS_PNG + ihdr(sirka, vyska, 1, 0) + chunk("IDAT", zlibBezKomprese(ByteArray(radek * vyska))) +
            chunk("IEND", ByteArray(0))
    }

    private val PODPIS_PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    private fun ihdr(sirka: Int, vyska: Int, bitu: Int, typBarvy: Int): ByteArray {
        val zbytek = byteArrayOf(bitu.toByte(), typBarvy.toByte(), 0, 0, 0)
        return chunk("IHDR", ByteArray(0).plusInt(sirka).plusInt(vyska) + zbytek)
    }

    /** PNG jen s hlavičkou RGBA 8 bit a krátkým IDAT (jeden nulový řádek): dekodér má selhat až při dekódování dat. */
    fun pngJenHlavicka(sirka: Int, vyska: Int): ByteArray =
        PODPIS_PNG + ihdr(sirka, vyska, 8, 6) + chunk("IDAT", zlibBezKomprese(ByteArray(17))) +
            chunk("IEND", ByteArray(0))

    /**
     * Paletový PNG 8 × 8 (8 bit): vlevo 4 sloupce index 0 = červená (alfa 255), vpravo index 1 = modrá s alfou 0
     * (`tRNS`).
     */
    fun pngPaletaSPruhlednosti(): ByteArray {
        // řádek = filtr 0 + 8 indexů: 4× index 0, pak 4× index 1
        val data = ByteArray(8 * 9) { if (it % 9 >= 5) 1 else 0 }
        return PODPIS_PNG + ihdr(8, 8, 8, 3) +
            chunk("PLTE", byteArrayOf(-1, 0, 0, 0, 0, -1)) +
            chunk("tRNS", byteArrayOf(-1, 0)) +
            chunk("IDAT", zlibBezKomprese(data)) + chunk("IEND", ByteArray(0))
    }

    private const val CRC_POLYNOM = 0xEDB88320.toInt()
    private const val ADLER_MOD = 65_521
    private const val MAX_STORED = 65_535
}
