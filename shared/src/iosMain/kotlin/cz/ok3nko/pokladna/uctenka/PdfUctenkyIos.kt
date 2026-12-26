@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.MeridloTextu
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.printing.PrvekVystupu
import cz.ok3nko.pokladna.printing.StranaVystupu
import cz.ok3nko.pokladna.printing.tucny
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFRetain
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGBitmapContextGetBytesPerRow
import platform.CoreGraphics.CGBitmapContextGetData
import platform.CoreGraphics.CGColorSpaceCreateDeviceGray
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextAddLineToPoint
import platform.CoreGraphics.CGContextMoveToPoint
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextSetInterpolationQuality
import platform.CoreGraphics.CGContextSetLineWidth
import platform.CoreGraphics.CGContextStrokePath
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageRef
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGInterpolationNone
import platform.CoreGraphics.kCGPDFContextTitle
import platform.Foundation.CFBridgingRelease
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingAtomic
import platform.Foundation.NSDataWritingFileProtectionComplete
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeRegular
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UIGraphicsPDFRenderer
import platform.UIKit.UIGraphicsPDFRendererContext
import platform.UIKit.UIGraphicsPDFRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.drawAtPoint
import platform.UIKit.drawInRect
import platform.UIKit.sizeWithAttributes
import kotlin.coroutines.cancellation.CancellationException

/**
 * PDF účtenky na iOS (`UIGraphicsPDFRenderer`, docs/34 kap. 8): proužek 80 mm = 227 b, výška změřená předem, jedna
 * stránka. Soubory v [adresar] (`NSTemporaryDirectory()/uctenky`, mimo zálohy); adresář i soubory mají ochranu
 * `NSFileProtectionComplete`, zápis je atomický. Název dokumentu (v PLAYGROUNDU „Účtenka TEST …“) jde do metadat.
 */
class PdfUctenkyIos(
    private val adresar: String = NSTemporaryDirectory().trimEnd('/') + "/" + NazvyPdf.ADRESAR,
    private val ted: () -> Long = { NSDate().timeIntervalSince1970.toLong() },
) : PdfUctenky {
    private companion object {
        const val BITU_NA_SLOZKU: ULong = 8u
    }

    private fun font(styl: StylRadku): UIFont {
        val velikost = RozmeryPdf.pismo(styl).toDouble()
        return if (styl.tucny) UIFont.boldSystemFontOfSize(velikost) else UIFont.systemFontOfSize(velikost)
    }

    private fun atributy(styl: StylRadku): Map<Any?, Any?> =
        mapOf(NSFontAttributeName to font(styl), NSForegroundColorAttributeName to UIColor.blackColor)

    private fun sirka(text: String, styl: StylRadku): Float =
        NSString.create(string = text).sizeWithAttributes(atributy(styl)).useContents { width.toFloat() }

    override suspend fun vytvor(
        u: Uctenka,
        poradCis: String,
        prostredi: EetEnvironment,
        jeKopie: Boolean,
        poradi: Int?,
        texty: TextyUctenky,
    ): VysledekPdf = withContext(Dispatchers.Default) {
        val nazev = NazvyPdf.nazev(poradCis, prostredi, jeKopie, poradi)
        if (nazev == null) {
            VysledekPdf.Chyba("NeplatnyNazev")
        } else {
            try {
                zapis(u, nazev, NazvyPdf.titulek(poradCis, prostredi, texty))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
                // záměrně obecně: chyba kreslení nesmí shodit aplikaci, do výsledku jen typ (ne zpráva s údaji)
                VysledekPdf.Chyba(e::class.simpleName ?: "RuntimeException")
            }
        }
    }

    private fun zapis(u: Uctenka, nazev: String, titulek: String): VysledekPdf {
        val radky = Rozvrzeni.rozvrhni(u, RozmeryPdf.SIRKA_OBSAHU.toFloat(), MeridloTextu(::sirka))
        val strana = RozmeryPdf.sestav(radky, ::sirka)
        return when {
            strana.vyska > RozmeryPdf.MAX_VYSKA -> VysledekPdf.PrilisDlouha

            !pripravAdresar() -> VysledekPdf.Chyba("Adresar")

            else -> {
                uklid()
                val cesta = "$adresar/$nazev"
                val volby = NSDataWritingFileProtectionComplete or NSDataWritingAtomic
                val data = vykresli(strana, titulek)
                when {
                    data == null -> VysledekPdf.Chyba("Vykresleni")
                    data.writeToFile(cesta, volby, null) -> VysledekPdf.Ok(cesta)
                    else -> VysledekPdf.Chyba("Zapis")
                }
            }
        }
    }

    /**
     * Uvnitř bloku `PDFDataWithActions` se nesmí vyhodit Kotlin výjimka (přes hranici Objective-C by shodila
     * proces): chybějící kontext se řeší návratem a `null` výsledkem, vše ostatní se připraví předem.
     */
    private fun vykresli(strana: StranaVystupu, titulek: String): NSData? {
        val format = UIGraphicsPDFRendererFormat()
        val klic = CFBridgingRelease(CFRetain(kCGPDFContextTitle))
        format.documentInfo = mapOf<Any?, Any?>(klic to titulek)
        val hranice = CGRectMake(0.0, 0.0, RozmeryPdf.SIRKA.toDouble(), strana.vyska.toDouble())
        var vykresleno = false
        val data = UIGraphicsPDFRenderer(bounds = hranice, format = format).PDFDataWithActions { kontext ->
            if (kontext != null) {
                kontext.beginPage()
                UIColor.blackColor.setStroke()
                for (p in strana.prvky) kresli(kontext, p)
                vykresleno = true
            }
        }
        return data.takeIf { vykresleno }
    }

    private fun kresli(kontext: UIGraphicsPDFRendererContext, p: PrvekVystupu) {
        when (p) {
            is PrvekVystupu.Text ->
                NSString.create(string = p.text).drawAtPoint(
                    CGPointMake(p.x.toDouble(), p.y.toDouble()),
                    withAttributes = atributy(p.styl),
                )

            is PrvekVystupu.Cara -> {
                val cg = kontext.CGContext
                CGContextSetLineWidth(cg, RozmeryPdf.SIRKA_CARY.toDouble())
                val posuny = if (p.dvojita) listOf(-1.0, 1.0) else listOf(0.0)
                for (posun in posuny) {
                    CGContextMoveToPoint(cg, RozmeryPdf.OKRAJ.toDouble(), p.y + posun)
                    CGContextAddLineToPoint(cg, (RozmeryPdf.SIRKA - RozmeryPdf.OKRAJ).toDouble(), p.y + posun)
                    CGContextStrokePath(cg)
                }
            }

            is PrvekVystupu.Obrazek -> kresliLogo(kontext, p)
        }
    }

    /**
     * Logo jako 8bitový šedotónový obrázek bez interpolace (ostré okraje bodů), velikost = body loga × 72/203 b. Při
     * chybě (nelze vytvořit kontext) se logo vynechá; Kotlin výjimka se v bloku vykreslení vyhodit nesmí.
     */
    private fun kresliLogo(kontext: UIGraphicsPDFRendererContext, p: PrvekVystupu.Obrazek) {
        val obrazek = cgObrazek(p.logo) ?: return
        try {
            val cg = kontext.CGContext
            CGContextSetInterpolationQuality(cg, kCGInterpolationNone)
            UIImage.imageWithCGImage(obrazek).drawInRect(
                CGRectMake(p.x.toDouble(), p.y.toDouble(), p.sirka.toDouble(), p.vyska.toDouble()),
            )
        } finally {
            CGImageRelease(obrazek)
        }
    }

    /** 1 bit loga na 8bitový šedý `CGImage` (černá 0, bílá 255); volající ho uvolní `CGImageRelease`. */
    private fun cgObrazek(logo: LogoUctenky): CGImageRef? {
        val prostor = CGColorSpaceCreateDeviceGray()
        return try {
            // buffer vlastní kontext (null): obraz z `CGBitmapContextCreateImage` smí data sdílet líně (copy-on-write)
            // a pole Kotlinu by po `usePinned` mohl GC uvolnit; řádek může mít výplň, proto zápis podle bytesPerRow
            val kontext = CGBitmapContextCreate(
                null,
                logo.sirka.toULong(),
                logo.vyska.toULong(),
                BITU_NA_SLOZKU,
                0u,
                prostor,
                CGImageAlphaInfo.kCGImageAlphaNone.value,
            )
            try {
                kontext?.takeIf { zapisLogo(it, logo) }?.let { CGBitmapContextCreateImage(it) }
            } finally {
                if (kontext != null) CGContextRelease(kontext)
            }
        } finally {
            CGColorSpaceRelease(prostor)
        }
    }

    /** Vytvoří adresář s ochranou `Complete` (u existujícího ji nastaví znovu). */
    private fun pripravAdresar(): Boolean {
        val fm = NSFileManager.defaultManager
        val ochrana = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete)
        val vytvoren = fm.createDirectoryAtPath(adresar, true, ochrana, null)
        return vytvoren && fm.setAttributes(ochrana, ofItemAtPath = adresar, error = null)
    }

    /** Smaže účtenky a rozepsané soubory starší 24 h (vzor exportu logu). Best-effort. */
    override fun uklid() {
        val fm = NSFileManager.defaultManager
        val nazvy = fm.contentsOfDirectoryAtPath(adresar, error = null) ?: return
        val hranice = ted() - NazvyPdf.MAX_STARI_S
        val nase = nazvy.filterIsInstance<String>().filter { NazvyPdf.jeNazevUctenky(it) || NazvyPdf.jeRozepsany(it) }
        for (nazev in nase) {
            val cesta = "$adresar/$nazev"
            val atributy = fm.attributesOfItemAtPath(cesta, error = null)
            // jen běžné soubory, ne adresáře ani symbolické odkazy (attributesOfItemAtPath odkaz nenásleduje;
            // přísnější než File.isFile na Androidu, který odkaz na soubor následuje)
            if (atributy == null || atributy[NSFileType] != NSFileTypeRegular) continue
            val zmeneno = (atributy[NSFileModificationDate] as? NSDate)?.timeIntervalSince1970
            if (zmeneno != null && zmeneno < hranice) fm.removeItemAtPath(cesta, error = null)
        }
    }
}

private const val BILA_BAJT: UByte = 255u

/** Zapíše 1 bit loga do bufferu [kontext] po řádcích podle `bytesPerRow`; `false` bez bufferu nebo s krátkým řádkem. */
private fun zapisLogo(kontext: CGContextRef, logo: LogoUctenky): Boolean {
    val buffer = CGBitmapContextGetData(kontext)?.reinterpret<UByteVar>()
    val radek = CGBitmapContextGetBytesPerRow(kontext).toLong()
    if (buffer == null || radek < logo.sirka) return false
    for (y in 0 until logo.vyska) {
        for (x in 0 until logo.sirka) buffer[y * radek + x] = if (logo.cerny(x, y)) 0u else BILA_BAJT
    }
    return true
}
