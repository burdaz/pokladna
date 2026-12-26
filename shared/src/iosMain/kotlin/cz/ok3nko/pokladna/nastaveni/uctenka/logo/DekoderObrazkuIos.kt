@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.CPointer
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
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringRef
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextGetBytesPerRow
import platform.CoreGraphics.CGBitmapContextGetData
import platform.CoreGraphics.CGColorSpaceCreateWithName
import platform.CoreGraphics.CGColorSpaceRef
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRef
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
 * ořezem na ~2048 bodů delší strany (`kCGImageSourceSubsampleFactor` 2/4/8 jako `vzorek()` na Androidu; při mezi
 * 2000 px vychází 1, zůstává jako obrana do hloubky); zmenšení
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
        val data = vytvorData(bajty) ?: return VysledekDekodovani.Poskozeny
        try {
            return zData(data, format)
        } finally {
            CFRelease(data)
        }
    }

    /** Kopie [bajty] jako `CFData` (10 MiB), po odpinování pole na Kotlin nic neukazuje. */
    private fun vytvorData(bajty: ByteArray): CFDataRef? = bajty.takeIf { it.isNotEmpty() }?.usePinned { pin ->
        CFDataCreate(null, pin.addressOf(0).reinterpret<UByteVar>(), bajty.size.convert())
    }

    private fun zData(data: CFDataRef, format: FormatObrazku): VysledekDekodovani {
        val zdroj = sVolbami(mapOf<Any?, Any?>(klic(kCGImageSourceShouldCache) to false)) {
            CGImageSourceCreateWithData(data, it)
        } ?: return VysledekDekodovani.Poskozeny
        try {
            return zZdroje(zdroj, format)
        } finally {
            CFRelease(zdroj)
        }
    }

    private fun zZdroje(zdroj: CGImageSourceRef, format: FormatObrazku): VysledekDekodovani {
        // GetType je Get: nepřebírá se a neuvolňuje
        val typ = CGImageSourceGetType(zdroj)?.let { CFBridgingRelease(CFRetain(it)) as? String }
        val typOk = typ == if (format == FormatObrazku.PNG) TYP_PNG else TYP_JPEG
        val rozmery = if (typOk) rozmeryZVlastnosti(zdroj) else null
        return when {
            !typOk -> VysledekDekodovani.NepodporovanyFormat
            rozmery == null -> VysledekDekodovani.Poskozeny
            !MezeRozmeru.vyhovuje(rozmery.first, rozmery.second) -> VysledekDekodovani.PrilisVelkeRozmery
            else -> nahledAJas(zdroj, maxOf(rozmery.first, rozmery.second))
        }
    }

    /** Thumbnail snímku 0 (EXIF otočení, nejvýš 2048 bodů) a z něj jas; vše CF se uvolní. */
    private fun nahledAJas(zdroj: CGImageSourceRef, delsiStrana: Int): VysledekDekodovani {
        val volby = mutableMapOf<Any?, Any?>(
            klic(kCGImageSourceCreateThumbnailFromImageAlways) to true,
            klic(kCGImageSourceCreateThumbnailWithTransform) to true,
            klic(kCGImageSourceThumbnailMaxPixelSize) to MAX_PRVNI_KROK,
            klic(kCGImageSourceShouldCache) to false,
        )
        val faktor = vzorek(delsiStrana)
        if (faktor > 1) volby[klic(kCGImageSourceSubsampleFactor)] = faktor
        val nahled = sVolbami(volby) { CGImageSourceCreateThumbnailAtIndex(zdroj, 0u, it) }
            ?: return VysledekDekodovani.Poskozeny
        try {
            // stav se čte až po dekódování (u zdroje z dat je do té doby neúplný)
            val uplny = CGImageSourceGetStatusAtIndex(zdroj, 0u) == kCGImageStatusComplete
            return if (uplny) nakresliJas(nahled) else VysledekDekodovani.Poskozeny
        } finally {
            CGImageRelease(nahled)
        }
    }

    /** Surové rozměry (před EXIF otočením) z vlastností snímku 0, nebo `null` (chybí, ≤ 0). */
    private fun rozmeryZVlastnosti(zdroj: CGImageSourceRef): Pair<Int, Int>? {
        if (CGImageSourceGetCount(zdroj) < 1u) return null
        val vlastnosti = sVolbami(mapOf<Any?, Any?>(klic(kCGImageSourceShouldCache) to false)) {
            CGImageSourceCopyPropertiesAtIndex(zdroj, 0u, it)
        }
        // Copy: vlastnictví přebírá CFBridgingRelease
        val mapa = vlastnosti?.let { CFBridgingRelease(it) as? Map<*, *> }
        val sirka = kladne(cislo(mapa?.get(klic(kCGImagePropertyPixelWidth))))
        val vyska = kladne(cislo(mapa?.get(klic(kCGImagePropertyPixelHeight))))
        return if (sirka != null && vyska != null) sirka to vyska else null
    }

    /** Zmenší [nahled] do rámečku loga na bílém pozadí a vrátí jas; [nahled] patří volajícímu. */
    private fun nakresliJas(nahled: CGImageRef): VysledekDekodovani {
        val sirka = CGImageGetWidth(nahled).coerceAtMost(Int.MAX_VALUE.toULong()).toInt()
        val vyska = CGImageGetHeight(nahled).coerceAtMost(Int.MAX_VALUE.toULong()).toInt()
        // pojistka před alokací kontextu: thumbnail se nezvětšuje, takže po kontrole vlastností má nejvýš 2000 bodů;
        // větší znamená, že vlastnosti neodpovídaly datům → poškozený soubor
        if (!MezeRozmeru.vyhovuje(sirka, vyska)) return VysledekDekodovani.Poskozeny
        val (cs, cv) = PrevodLoga.cilovaVelikost(sirka, vyska)
        val prostor = CGColorSpaceCreateWithName(kCGColorSpaceSRGB)
        try {
            return if (prostor == null) VysledekDekodovani.Poskozeny else vKontextu(prostor, nahled, cs, cv)
        } finally {
            if (prostor != null) CGColorSpaceRelease(prostor)
        }
    }

    private fun vKontextu(prostor: CGColorSpaceRef, nahled: CGImageRef, cs: Int, cv: Int): VysledekDekodovani {
        // buffer vlastní CG (null); řádek může mít výplň, čte se podle bytesPerRow
        val info = CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value or kCGBitmapByteOrder32Big
        val kontext = CGBitmapContextCreate(null, cs.convert(), cv.convert(), 8u.convert(), 0u.convert(), prostor, info)
            ?: return VysledekDekodovani.Poskozeny
        try {
            return jasZKontextu(kontext, nahled, cs, cv)
        } finally {
            CGContextRelease(kontext)
        }
    }

    private fun jasZKontextu(kontext: CGContextRef, nahled: CGImageRef, cs: Int, cv: Int): VysledekDekodovani {
        val buffer = CGBitmapContextGetData(kontext)?.reinterpret<UByteVar>()
        val radek = CGBitmapContextGetBytesPerRow(kontext).toLong()
        if (buffer == null || radek < cs.toLong() * BAJTU_NA_BOD) return VysledekDekodovani.Poskozeny
        val cil = CGRectMake(0.0, 0.0, cs.toDouble(), cv.toDouble())
        CGContextSetRGBFillColor(kontext, 1.0, 1.0, 1.0, 1.0)
        CGContextFillRect(kontext, cil)
        CGContextSetInterpolationQuality(kontext, kCGInterpolationHigh)
        CGContextDrawImage(kontext, cil, nahled)
        return VysledekDekodovani.Ok(cs, cv, jasZBufferu(buffer, radek, cs, cv))
    }

    internal companion object {
        const val MAX_PRVNI_KROK = 2048
        private const val TYP_PNG = "public.png"
        private const val TYP_JPEG = "public.jpeg"
        private const val NEJVETSI_FAKTOR = 8

        /** Podvzorkování 1/2/4/8 podle delší strany (jako `vzorek()` na Androidu, nejvýš 8). */
        fun vzorek(delsiStrana: Int): Int {
            var v = 1
            while (delsiStrana / v > MAX_PRVNI_KROK && v < NEJVETSI_FAKTOR) v *= 2
            return v
        }
    }
}

private const val BAJTU_NA_BOD = 4

/** Číslo z vlastností ImageIO (`NSNumber`), nebo `null`. */
private fun cislo(hodnota: Any?): Long? = when (hodnota) {
    is NSNumber -> hodnota.longValue
    is Number -> hodnota.toLong()
    else -> null
}

/** Kladné číslo oříznuté na `Int` (nad [MezeRozmeru] se tak jen odmítne, bez přetečení), jinak `null`. */
private fun kladne(hodnota: Long?): Int? = hodnota?.takeIf { it > 0L }?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()

/** `CGBitmapContextGetData` vrací řádky shora, každý řádek má [radek] bajtů (RGBA, premultiplikované). */
private fun jasZBufferu(buffer: CPointer<UByteVar>, radek: Long, cs: Int, cv: Int): ByteArray {
    val jas = ByteArray(cs * cv)
    for (y in 0 until cv) {
        for (x in 0 until cs) {
            val o = y.toLong() * radek + x.toLong() * BAJTU_NA_BOD
            // pozadí je neprůhledné bílé, alfa je tedy vždy 255 a premultiplikace výsledek neovlivní
            jas[y * cs + x] = jasNadBilou(buffer[o].toInt(), buffer[o + 1].toInt(), buffer[o + 2].toInt()).toByte()
        }
    }
    return jas
}

/** Klíč `CFStringRef` jako Kotlin objekt do slovníku voleb (Get konstanta: retain a bridging release se vyrovnají). */
private fun klic(k: CFStringRef?): Any? = CFBridgingRelease(CFRetain(checkNotNull(k)))

/** Slovník voleb jako CF objekt jen po dobu volání [blok]; vždy se uvolní. */
private inline fun <T> sVolbami(volby: Map<Any?, Any?>, blok: (CFDictionaryRef?) -> T): T {
    val ref = CFBridgingRetain(volby)
    try {
        return blok(ref?.reinterpret())
    } finally {
        CFRelease(ref)
    }
}
