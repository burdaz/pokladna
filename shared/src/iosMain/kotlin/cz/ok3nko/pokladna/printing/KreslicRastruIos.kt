@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.MeridloTextu
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextAddLineToPoint
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextMoveToPoint
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextScaleCTM
import platform.CoreGraphics.CGContextSetLineWidth
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGContextSetRGBStrokeColor
import platform.CoreGraphics.CGContextStrokePath
import platform.CoreGraphics.CGContextTranslateCTM
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSString
import platform.Foundation.create
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UIGraphicsPopContext
import platform.UIKit.UIGraphicsPushContext
import platform.UIKit.drawAtPoint
import platform.UIKit.sizeWithAttributes
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Účtenka do rastru tiskárny na iPhonu (docs/47 kap. 6.1, docs/53 kap. 6.2): rozvržení je společné s PDF, kreslí se
 * po pruzích do bitmapy jen o výšce pruhu (CoreGraphics, systémové písmo), takže paměť nezávisí na délce účtenky.
 * Logo z uložených pixelů se skládá přímo do 1bitového pruhu (bod na bod, bez filtrace).
 */
internal class KreslicRastruIos : KreslicRastru {
    override val podporovano = true

    override fun plan(u: Uctenka, sirkaBodu: Int): PlanRastru {
        val rozmery = RozmeryVystupu.rastr(sirkaBodu)
        val pisma = StylRadku.entries.associateWith { pismo(rozmery, it) }
        fun atributy(styl: StylRadku): Map<Any?, Any?> =
            mapOf(NSFontAttributeName to pisma.getValue(styl), NSForegroundColorAttributeName to UIColor.blackColor)
        fun sirka(text: String, styl: StylRadku): Float =
            NSString.create(string = text).sizeWithAttributes(atributy(styl)).useContents { width.toFloat() }
        val strana = autoreleasepool {
            val radky = Rozvrzeni.rozvrhni(u, rozmery.sirkaObsahu.toFloat(), MeridloTextu(::sirka))
            rozmery.sestav(radky, ::sirka)
        }
        return PlanRastru(strana.vyska) { odY, vyska ->
            autoreleasepool { pruh(rozmery, strana, ::atributy, odY, vyska) }
        }
    }

    private fun pismo(rozmery: RozmeryVystupu, styl: StylRadku): UIFont {
        val velikost = rozmery.pismo(styl).toDouble()
        return if (styl.tucny) UIFont.boldSystemFontOfSize(velikost) else UIFont.systemFontOfSize(velikost)
    }

    private fun pruh(
        rozmery: RozmeryVystupu,
        strana: StranaVystupu,
        atributy: (StylRadku) -> Map<Any?, Any?>,
        odY: Int,
        vyska: Int,
    ): ByteArray {
        val sirka = rozmery.sirka
        val rgba = ByteArray(sirka * vyska * BAJTU_NA_BOD)
        val prostor = CGColorSpaceCreateDeviceRGB()
        try {
            rgba.usePinned { pin ->
                val kontext = checkNotNull(
                    CGBitmapContextCreate(
                        pin.addressOf(0),
                        sirka.toULong(),
                        vyska.toULong(),
                        BITU_NA_SLOZKU,
                        (sirka * BAJTU_NA_BOD).toULong(),
                        prostor,
                        CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value,
                    ),
                ) { "Kontext rastru nevznikl" }
                try {
                    nakresli(kontext, rozmery, strana, atributy, odY, vyska)
                } finally {
                    CGContextRelease(kontext)
                }
            }
        } finally {
            CGColorSpaceRelease(prostor)
        }
        val vystup = Rastr.zArgb(argb(rgba), sirka, vyska)
        for (p in strana.prvky) {
            if (p is PrvekVystupu.Obrazek) slozLogo(vystup, sirka, odY, vyska, p)
        }
        return vystup
    }

    private fun nakresli(
        kontext: CGContextRef,
        rozmery: RozmeryVystupu,
        strana: StranaVystupu,
        atributy: (StylRadku) -> Map<Any?, Any?>,
        odY: Int,
        vyska: Int,
    ) {
        CGContextSetRGBFillColor(kontext, 1.0, 1.0, 1.0, 1.0)
        CGContextFillRect(kontext, CGRectMake(0.0, 0.0, rozmery.sirka.toDouble(), vyska.toDouble()))
        // počátek vlevo nahoře jako v UIKit, pak posun na pruh
        CGContextTranslateCTM(kontext, 0.0, vyska.toDouble())
        CGContextScaleCTM(kontext, 1.0, -1.0)
        CGContextTranslateCTM(kontext, 0.0, -odY.toDouble())
        CGContextSetRGBStrokeColor(kontext, 0.0, 0.0, 0.0, 1.0)
        CGContextSetLineWidth(kontext, rozmery.tloustkaCary.toDouble())
        UIGraphicsPushContext(kontext)
        try {
            // prvky daleko od pruhu se nekreslí; rezerva pokryje výšku řádku největšího písma
            val rezerva = rozmery.pismoNadpis * REZERVA_PISMA
            for (p in strana.prvky) {
                if (!zasahuje(p, odY - rezerva, odY + vyska + rezerva)) continue
                when (p) {
                    is PrvekVystupu.Text -> NSString.create(string = p.text).drawAtPoint(
                        CGPointMake(p.x.toDouble(), p.y.toDouble()),
                        withAttributes = atributy(p.styl),
                    )

                    is PrvekVystupu.Cara -> cara(kontext, rozmery, p)

                    // logo se skládá až do 1bitového pruhu
                    is PrvekVystupu.Obrazek -> Unit
                }
            }
        } finally {
            UIGraphicsPopContext()
        }
    }

    /** Horní okraj řádku textu nebo osa čáry leží v mezích; logo se kreslí jinde. */
    private fun zasahuje(p: PrvekVystupu, od: Float, kam: Float): Boolean = when (p) {
        is PrvekVystupu.Text -> p.y > od && p.y < kam
        is PrvekVystupu.Cara -> p.y > od && p.y < kam
        is PrvekVystupu.Obrazek -> false
    }

    private fun cara(kontext: CGContextRef, rozmery: RozmeryVystupu, p: PrvekVystupu.Cara) {
        val od = rozmery.okraj.toDouble()
        val kam = (rozmery.sirka - rozmery.okraj).toDouble()
        val posun = if (p.dvojita) rozmery.posunDvojite else 0f
        val posuny = if (p.dvojita) listOf(-posun, posun) else listOf(0f)
        for (d in posuny) {
            CGContextMoveToPoint(kontext, od, (p.y + d).toDouble())
            CGContextAddLineToPoint(kontext, kam, (p.y + d).toDouble())
            CGContextStrokePath(kontext)
        }
    }

    /** Bajty R, G, B, A po řádcích → ARGB; pozadí je bílé a neprůhledné. */
    private fun argb(rgba: ByteArray): IntArray = IntArray(rgba.size / BAJTU_NA_BOD) { i ->
        val z = i * BAJTU_NA_BOD
        fun slozka(posun: Int) = rgba[z + posun].toInt() and PLNE
        (slozka(SLOZKA_A) shl POSUN_A) or (slozka(SLOZKA_R) shl POSUN_R) or (slozka(SLOZKA_G) shl POSUN_G) or
            slozka(SLOZKA_B)
    }

    /**
     * Logo bod na bod (docs/51 kap. 6.1): 1 : 1 na celočíselné pozici; jen u loga širšího než papír se zmenší
     * nejbližším sousedem. Přesahy mimo pruh nebo papír se oříznou.
     */
    private fun slozLogo(vystup: ByteArray, sirka: Int, odY: Int, vyska: Int, p: PrvekVystupu.Obrazek) {
        val logo = p.logo
        val x0 = p.x.toInt()
        val y0 = p.y.toInt()
        val cilSirka = p.sirka.roundToInt()
        val cilVyska = p.vyska.roundToInt()
        val naRadek = sirka / BITU
        for (y in maxOf(y0, odY) until minOf(y0 + cilVyska, odY + vyska)) {
            val zy = zdroj(y - y0, cilVyska, logo.vyska)
            for (x in maxOf(x0, 0) until minOf(x0 + cilSirka, sirka)) {
                if (!logo.cerny(zdroj(x - x0, cilSirka, logo.sirka), zy)) continue
                val i = (y - odY) * naRadek + x / BITU
                vystup[i] = (vystup[i].toInt() or (NEJVYSSI_BIT shr (x % BITU))).toByte()
            }
        }
    }

    /** Zdrojový bod nejbližším sousedem (střed bodu); při 1 : 1 totožný. */
    private fun zdroj(cil: Int, cilDelka: Int, delka: Int): Int =
        floor((cil + STRED_BODU) * delka / cilDelka).toInt().coerceIn(0, delka - 1)

    private companion object {
        const val BITU = 8
        const val NEJVYSSI_BIT = 0x80
        const val BAJTU_NA_BOD = 4
        const val PLNE = 0xFF
        const val STRED_BODU = 0.5
        const val REZERVA_PISMA = 2
        const val SLOZKA_R = 0
        const val SLOZKA_G = 1
        const val SLOZKA_B = 2
        const val SLOZKA_A = 3
        const val POSUN_A = 24
        const val POSUN_R = 16
        const val POSUN_G = 8
        const val BITU_NA_SLOZKU: ULong = 8u
    }
}
