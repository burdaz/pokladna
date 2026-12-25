@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringRef
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextGetBytesPerRow
import platform.CoreGraphics.CGBitmapContextGetData
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetInterpolationQuality
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGBitmapByteOrder32Big
import platform.CoreGraphics.kCGColorSpaceSRGB
import platform.CoreGraphics.kCGInterpolationHigh
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSNumber
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateThumbnailAtIndex
import platform.ImageIO.CGImageSourceCreateWithData
import platform.ImageIO.CGImageSourceGetCount
import platform.ImageIO.CGImageSourceGetStatusAtIndex
import platform.ImageIO.CGImageSourceGetType
import platform.ImageIO.CGImageSourceRef
import platform.ImageIO.kCGImagePropertyPixelHeight
import platform.ImageIO.kCGImagePropertyPixelWidth
import platform.ImageIO.kCGImageSourceCreateThumbnailFromImageAlways
import platform.ImageIO.kCGImageSourceCreateThumbnailWithTransform
import platform.ImageIO.kCGImageSourceShouldCache
import platform.ImageIO.kCGImageSourceSubsampleFactor
import platform.ImageIO.kCGImageSourceThumbnailMaxPixelSize
import platform.ImageIO.kCGImageStatusComplete

/**
 * iOS dekodér loga přes ImageIO (docs/51 kap. 7.2, docs/53 kap. 6.7). Vstup je jen PNG nebo JPEG ověřený
 * [BezpecnyDekoder]em; tady se navíc typ, který ImageIO skutečně rozpoznal (`CGImageSourceGetType`), musí shodovat
 * s očekávaným formátem (`public.png`, `public.jpeg`), jinak [VysledekDekodovani.NepodporovanyFormat]. Rozdíl proti
 * Androidu: JPEG ve formátu MPO (`public.mpo-image`, z některých fotoaparátů) se na iOS odmítne.
 *
 * Postup: rozměry z vlastností zdroje před dekódováním ([MezeRozmeru]); thumbnail snímku 0 s EXIF otočením a s
 * ořezem na ~2048 bodů delší strany (`kCGImageSourceSubsampleFactor` 2/4/8 jako `vzorek()` na Androidu); zmenšení
 * do rámečku loga a jas Rec. 709 nad bílým ([jasNadBilou], tentýž kód jako na Androidu) z RGBA sRGB bufferu.
 *
 * Úplnost (rozdíl proti Androidu): ImageIO useknutý JPEG i PNG (1/4 až 3/4 souboru, simulátor iOS) dekóduje a
 * `CGImageSourceGetStatusAtIndex` po dekódování hlásí `Complete`, takže výsledek je `Ok` s neúplným (šedým nebo
 * prázdným) zbytkem, kdežto Android dá `Poskozeny`. Kontrola konce souboru (`FFD9`, `IEND`) se záměrně nedělá
 * (platný JPEG smí mít data za EOI); obsluha loga v editoru vidí náhled a může ho zahodit. Stav se čte až po
 * dekódování a ponechává se jako pojistka pro případ, že ImageIO nějaké useknutí ohlásí. Rozměry u PNG s
 * neúplnými daty ImageIO často nevrátí vůbec (`Poskozeny`).
 *
 * Nic z obsahu (URL, název, vlastnosti, EXIF) se nelogují; chyby převádí [BezpecnyDekoder].
 */
class DekoderObrazkuIos : PlatformniDekoder {
    override val podporovano: Boolean = true

    override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani =
        withContext(Dispatchers.Default) { autoreleasepool { dekodujBlokujici(bajty, format) } }

    private fun dekodujBlokujici(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani {
        if (bajty.isEmpty()) return VysledekDekodovani.Poskozeny
        val data = bajty.usePinned { pin ->
            CFDataCreate(null, pin.addressOf(0).reinterpret<UByteVar>(), bajty.size.convert())
        } ?: return VysledekDekodovani.Poskozeny
        try {
            val zdroj = sVolbami(mapOf<Any?, Any?>(klic(kCGImageSourceShouldCache) to false)) {
                CGImageSourceCreateWithData(data, it)
            } ?: return VysledekDekodovani.Poskozeny
            try {
                return zZdroje(zdroj, format)
            } finally {
                CFRelease(zdroj)
            }
        } finally {
            CFRelease(data)
        }
    }

    private fun zZdroje(zdroj: CGImageSourceRef, format: FormatObrazku): VysledekDekodovani {
        // GetType je Get: nepřebírá se a neuvolňuje
        val typ = CGImageSourceGetType(zdroj)?.let { CFBridgingRelease(CFRetain(it)) as? String }
        val ocekavany = if (format == FormatObrazku.PNG) TYP_PNG else TYP_JPEG
        if (typ != ocekavany) return VysledekDekodovani.NepodporovanyFormat
        if (CGImageSourceGetCount(zdroj) < 1u) return VysledekDekodovani.Poskozeny

        val (sirka, vyska) = rozmeryZVlastnosti(zdroj) ?: return VysledekDekodovani.Poskozeny
        if (!MezeRozmeru.vyhovuje(sirka, vyska)) return VysledekDekodovani.PrilisVelkeRozmery

        val volby = mutableMapOf<Any?, Any?>(
            klic(kCGImageSourceCreateThumbnailFromImageAlways) to true,
            klic(kCGImageSourceCreateThumbnailWithTransform) to true,
            klic(kCGImageSourceThumbnailMaxPixelSize) to MAX_PRVNI_KROK,
            klic(kCGImageSourceShouldCache) to false,
        )
        val faktor = vzorek(maxOf(sirka, vyska))
        if (faktor > 1) volby[klic(kCGImageSourceSubsampleFactor)] = faktor
        val nahled = sVolbami(volby) { CGImageSourceCreateThumbnailAtIndex(zdroj, 0u, it) }
            ?: return VysledekDekodovani.Poskozeny
        try {
            // stav se čte až po dekódování (u zdroje z dat je do té doby neúplný)
            if (CGImageSourceGetStatusAtIndex(zdroj, 0u) != kCGImageStatusComplete) return VysledekDekodovani.Poskozeny
            return nakresliJas(nahled)
        } finally {
            CGImageRelease(nahled)
        }
    }

    /** Surové rozměry (před EXIF otočením) z vlastností zdroje, nebo `null` (chybí, ≤ 0, mimo rozsah). */
    private fun rozmeryZVlastnosti(zdroj: CGImageSourceRef): Pair<Int, Int>? {
        val vlastnosti = sVolbami(mapOf<Any?, Any?>(klic(kCGImageSourceShouldCache) to false)) {
            CGImageSourceCopyPropertiesAtIndex(zdroj, 0u, it)
        } ?: return null
        // Copy: vlastnictví přebírá CFBridgingRelease
        val mapa = CFBridgingRelease(vlastnosti) as? Map<*, *> ?: return null
        val s = cislo(mapa[klic(kCGImagePropertyPixelWidth)])
        val v = cislo(mapa[klic(kCGImagePropertyPixelHeight)])
        if (s == null || v == null || s <= 0L || v <= 0L) return null
        // nad Int (a tedy nad MezeRozmeru) se hodnota ořízne na „příliš velké“ bez přetečení
        return minOf(s, Int.MAX_VALUE.toLong()).toInt() to minOf(v, Int.MAX_VALUE.toLong()).toInt()
    }

    private fun cislo(hodnota: Any?): Long? = when (hodnota) {
        is NSNumber -> hodnota.longValue
        is Number -> hodnota.toLong()
        else -> null
    }

    /** Zmenší [nahled] do rámečku loga na bílém pozadí a vrátí jas. Vše CF se uvolní (kromě [nahled], patří volajícímu). */
    private fun nakresliJas(nahled: CGImageRef): VysledekDekodovani {
        val tw = CGImageGetWidth(nahled).toLong()
        val th = CGImageGetHeight(nahled).toLong()
        if (tw <= 0L || th <= 0L || tw > MezeRozmeru.MAX_STRANA || th > MezeRozmeru.MAX_STRANA) {
            return VysledekDekodovani.Poskozeny
        }
        val (cs, cv) = PrevodLoga.cilovaVelikost(tw.toInt(), th.toInt())
        val prostor = CGColorSpaceCreateWithName(kCGColorSpaceSRGB) ?: return VysledekDekodovani.Poskozeny
        try {
            val info = CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value or kCGBitmapByteOrder32Big
            val kontext = CGBitmapContextCreate(null, cs.convert(), cv.convert(), 8u.convert(), 0u.convert(), prostor, info)
                ?: return VysledekDekodovani.Poskozeny
            try {
                val buffer = CGBitmapContextGetData(kontext)?.reinterpret<UByteVar>()
                    ?: return VysledekDekodovani.Poskozeny
                val radek = CGBitmapContextGetBytesPerRow(kontext).toLong()
                if (radek < cs.toLong() * BAJTU_NA_BOD) return VysledekDekodovani.Poskozeny
                CGContextSetRGBFillColor(kontext, 1.0, 1.0, 1.0, 1.0)
                CGContextFillRect(kontext, CGRectMake(0.0, 0.0, cs.toDouble(), cv.toDouble()))
                CGContextSetInterpolationQuality(kontext, kCGInterpolationHigh)
                CGContextDrawImage(kontext, CGRectMake(0.0, 0.0, cs.toDouble(), cv.toDouble()), nahled)
                // řádky shora (CGBitmapContextGetData je shora), každý řádek může mít výplň
                val jas = ByteArray(cs * cv)
                for (y in 0 until cv) {
                    val zacatek = y.toLong() * radek
                    for (x in 0 until cs) {
                        val o = zacatek + x.toLong() * BAJTU_NA_BOD
                        jas[y * cs + x] = jasNadBilou(
                            buffer[o].toInt(),
                            buffer[o + 1].toInt(),
                            buffer[o + 2].toInt(),
                            buffer[o + 3].toInt(),
                        ).toByte()
                    }
                }
                return VysledekDekodovani.Ok(cs, cv, jas)
            } finally {
                CGContextRelease(kontext)
            }
        } finally {
            CGColorSpaceRelease(prostor)
        }
    }

    /** Klíč `CFStringRef` jako Kotlin objekt do slovníku voleb (Get konstanta: retain a bridging release se vyrovnají). */
    private fun klic(k: CFStringRef?): Any? = CFBridgingRelease(CFRetain(k))

    /** Slovník voleb jako CF objekt jen po dobu volání [blok]; vždy se uvolní. */
    private inline fun <T> sVolbami(volby: Map<Any?, Any?>, blok: (CFDictionaryRef?) -> T): T {
        val ref = CFBridgingRetain(volby)
        try {
            return blok(ref?.reinterpret())
        } finally {
            CFRelease(ref)
        }
    }

    internal companion object {
        const val MAX_PRVNI_KROK = 2048
        private const val TYP_PNG = "public.png"
        private const val TYP_JPEG = "public.jpeg"
        private const val BAJTU_NA_BOD = 4
        private const val NEJVETSI_FAKTOR = 8

        /** Podvzorkování 1/2/4/8 podle delší strany (jako `vzorek()` na Androidu, nejvýš 8). */
        fun vzorek(delsiStrana: Int): Int {
            var v = 1
            while (delsiStrana / v > MAX_PRVNI_KROK && v < NEJVETSI_FAKTOR) v *= 2
            return v
        }
    }
}
