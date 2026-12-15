/*
 * Port knihovny „QR Code generator library“ (Java) do Kotlin Multiplatform – UPRAVENO: jen alfanumerický režim,
 * jen úroveň korekce M, bez ECI a bez Kanji, matice jako pole booleanů, bez kreslení do obrázku, penalizace masky
 * podle ISO/IEC 18004 kap. 7.8.3 (shodně s orákulem segno, viz tools/qr-verify).
 * Zdroj: https://www.nayuki.io/page/qr-code-generator-library (https://github.com/nayuki/QR-Code-generator)
 *
 * Copyright (c) Project Nayuki. (MIT License)
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
 * the Software, and to permit persons to whom the Software is furnished to do so,
 * subject to the following conditions:
 * - The above copyright notice and this permission notice shall be included in
 *   all copies or substantial portions of the Software.
 * - The Software is provided "as is", without warranty of any kind, express or
 *   implied, including but not limited to the warranties of merchantability,
 *   fitness for a particular purpose and noninfringement. In no event shall the
 *   authors or copyright holders be liable for any claim, damages or other
 *   liability, whether in an action of contract, tort or otherwise, arising from,
 *   out of or in connection with the Software or the use or other dealings in the
 *   Software.
 */
@file:Suppress("MagicNumber", "TooManyFunctions", "ComplexCondition") // numerický port normy ISO/IEC 18004

package cz.ok3nko.pokladna.core.qr

import kotlin.math.abs

sealed interface VysledekQr {
    class Ok(val matice: QrMatice) : VysledekQr {
        override fun toString() = "VysledekQr.Ok(…)"
    }

    data object PrilisDlouhe : VysledekQr

    data object NepodporovanyZnak : VysledekQr
}

/** Úroveň korekce chyb; v1 se používá jen M (docs/34 kap. 5). */
internal enum class UrovenKorekce(val bityFormatu: Int) {
    M(0),
}

/**
 * Kodér QR kódu: jediný segment v alfanumerickém režimu, korekce M, verze 1–40, maska podle penalizace z normy
 * (docs/34 kap. 5). Text mimo 45 alfanumerických znaků QR se odmítne ([VysledekQr.NepodporovanyZnak]).
 */
object QrKoder {
    const val ALFANUMERICKE_ZNAKY = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"
    internal const val MIN_VERZE = 1
    internal const val MAX_VERZE = 40

    private const val PENALTA_N2 = 3
    private const val PENALTA_N3 = 40
    private const val PENALTA_N4 = 10
    private const val REZERVA_BAJT_1 = 0xEC
    private const val REZERVA_BAJT_2 = 0x11

    // Korekční slova na blok a počet bloků pro úroveň M, index = verze (0 se nepoužívá)
    private val KOREKCNI_SLOVA_M = intArrayOf(
        -1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26, 26, 28, 28, 28, 28,
        28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28,
    )
    private val BLOKY_M = intArrayOf(
        -1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20, 21, 23, 25, 26, 28,
        29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49,
    )

    fun koduj(text: String): VysledekQr = koduj(text, UrovenKorekce.M, null, null)

    /** Testovací vstup: pevná [verze] (jinak nejmenší vyhovující) a pevná [maska] (jinak podle penalizace). */
    @Suppress("ReturnCount", "UNUSED_PARAMETER")
    internal fun koduj(text: String, korekce: UrovenKorekce, verze: Int?, maska: Int?): VysledekQr {
        require(verze == null || verze in MIN_VERZE..MAX_VERZE) { "Neplatná verze" }
        require(maska == null || maska in 0..7) { "Neplatná maska" }
        val hodnoty = IntArray(text.length)
        for (i in text.indices) {
            val h = ALFANUMERICKE_ZNAKY.indexOf(text[i])
            if (h < 0) return VysledekQr.NepodporovanyZnak
            hodnoty[i] = h
        }
        val minVerze = verze ?: MIN_VERZE
        val maxVerze = verze ?: MAX_VERZE
        var v = minVerze
        while (delkaBitu(text.length, v) > pocetDatovychSlov(v) * 8) {
            if (v >= maxVerze) return VysledekQr.PrilisDlouhe
            v++
        }
        val data = datoveBajty(hodnoty, v)
        val slova = pridejKorekciAProloz(data, v)
        return VysledekQr.Ok(sestavMatici(v, slova, maska))
    }

    // --- kapacita ---

    internal fun pocetDatovychSlov(verze: Int): Int =
        pocetSyrovychModulu(verze) / 8 - KOREKCNI_SLOVA_M[verze] * BLOKY_M[verze]

    private fun pocetSyrovychModulu(verze: Int): Int {
        var vysledek = (16 * verze + 128) * verze + 64
        if (verze >= 2) {
            val pocetZarovnani = verze / 7 + 2
            vysledek -= (25 * pocetZarovnani - 10) * pocetZarovnani - 55
            if (verze >= 7) vysledek -= 36
        }
        return vysledek
    }

    private fun bityPoctuZnaku(verze: Int) = when {
        verze <= 9 -> 9
        verze <= 26 -> 11
        else -> 13
    }

    private fun delkaBitu(znaku: Int, verze: Int) = 4 + bityPoctuZnaku(verze) + (znaku / 2) * 11 + (znaku % 2) * 6

    // --- datové bajty ---

    internal fun datoveBajty(hodnoty: IntArray, verze: Int): IntArray {
        val kapacita = pocetDatovychSlov(verze) * 8
        val bity = ArrayList<Boolean>(kapacita)
        fun pridej(hodnota: Int, delka: Int) {
            for (i in delka - 1 downTo 0) bity.add(((hodnota ushr i) and 1) == 1)
        }
        pridej(0x2, 4) // alfanumerický režim
        pridej(hodnoty.size, bityPoctuZnaku(verze))
        var i = 0
        while (i + 1 < hodnoty.size) {
            pridej(hodnoty[i] * 45 + hodnoty[i + 1], 11)
            i += 2
        }
        if (i < hodnoty.size) pridej(hodnoty[i], 6)
        pridej(0, minOf(4, kapacita - bity.size))
        pridej(0, (8 - bity.size % 8) % 8)
        var rezerva = REZERVA_BAJT_1
        while (bity.size < kapacita) {
            pridej(rezerva, 8)
            rezerva = rezerva xor (REZERVA_BAJT_1 xor REZERVA_BAJT_2)
        }
        val bajty = IntArray(bity.size / 8)
        for (k in bity.indices) if (bity[k]) bajty[k ushr 3] = bajty[k ushr 3] or (1 shl (7 - (k and 7)))
        return bajty
    }

    internal fun pridejKorekciAProloz(data: IntArray, verze: Int): IntArray {
        val pocetBloku = BLOKY_M[verze]
        val korekcniDelka = KOREKCNI_SLOVA_M[verze]
        val syrovaSlova = pocetSyrovychModulu(verze) / 8
        val kratkychBloku = pocetBloku - syrovaSlova % pocetBloku
        val kratkyBlok = syrovaSlova / pocetBloku
        val delitel = ReedSolomon.delitel(korekcniDelka)
        val bloky = ArrayList<IntArray>(pocetBloku)
        var k = 0
        for (i in 0 until pocetBloku) {
            val datDelka = kratkyBlok - korekcniDelka + if (i < kratkychBloku) 0 else 1
            val dat = data.copyOfRange(k, k + datDelka)
            k += datDelka
            val ecc = ReedSolomon.zbytek(dat, delitel)
            val blok = IntArray(kratkyBlok + 1)
            dat.copyInto(blok)
            // krátké bloky mají na konci dat nevyužité místo (index kratkyBlok - korekcniDelka)
            ecc.copyInto(blok, kratkyBlok + 1 - korekcniDelka)
            bloky.add(blok)
        }
        val vysledek = IntArray(syrovaSlova)
        var o = 0
        for (i in 0..kratkyBlok) {
            for (j in 0 until pocetBloku) {
                if (i != kratkyBlok - korekcniDelka || j >= kratkychBloku) vysledek[o++] = bloky[j][i]
            }
        }
        return vysledek
    }

    // --- matice ---

    internal fun bityFormatu(maska: Int): Int {
        val data = (UrovenKorekce.M.bityFormatu shl 3) or maska
        var zbytek = data
        repeat(10) { zbytek = (zbytek shl 1) xor ((zbytek ushr 9) * 0x537) }
        return ((data shl 10) or zbytek) xor 0x5412
    }

    internal fun bityVerze(verze: Int): Int {
        var zbytek = verze
        repeat(12) { zbytek = (zbytek shl 1) xor ((zbytek ushr 11) * 0x1F25) }
        return (verze shl 12) or zbytek
    }

    private fun sestavMatici(verze: Int, slova: IntArray, pevnaMaska: Int?): QrMatice {
        val m = Platno(verze)
        m.nakresliFunkcniVzory()
        m.nakresliSlova(slova)
        var maska = pevnaMaska ?: -1
        if (maska == -1) {
            var minPenalta = Int.MAX_VALUE
            for (i in 0..7) {
                m.aplikujMasku(i)
                val penalta = m.penalta()
                if (penalta < minPenalta) {
                    maska = i
                    minPenalta = penalta
                }
                m.aplikujMasku(i) // zpět
            }
        }
        m.aplikujMasku(maska)
        m.nakresliBityFormatu(maska)
        return QrMatice(verze, maska, m.moduly)
    }

    private class Platno(val verze: Int) {
        val velikost = verze * 4 + 17
        val moduly = BooleanArray(velikost * velikost)
        private val funkcni = BooleanArray(velikost * velikost)

        /** Moduly s informací o formátu a verzi: při hodnocení masky se berou jako světlé. */
        private val rezervovano = BooleanArray(velikost * velikost)

        private fun nastav(x: Int, y: Int, tmavy: Boolean, rezerva: Boolean = false) {
            moduly[y * velikost + x] = tmavy
            funkcni[y * velikost + x] = true
            if (rezerva) rezervovano[y * velikost + x] = true
        }

        private fun bit(cislo: Int, i: Int) = ((cislo ushr i) and 1) != 0

        fun nakresliFunkcniVzory() {
            for (i in 0 until velikost) {
                nastav(6, i, i % 2 == 0)
                nastav(i, 6, i % 2 == 0)
            }
            nakresliHledacek(3, 3)
            nakresliHledacek(velikost - 4, 3)
            nakresliHledacek(3, velikost - 4)
            val pozice = poziceZarovnani()
            val n = pozice.size
            for (i in 0 until n) {
                for (j in 0 until n) {
                    if (!((i == 0 && j == 0) || (i == 0 && j == n - 1) || (i == n - 1 && j == 0))) {
                        nakresliZarovnani(pozice[i], pozice[j])
                    }
                }
            }
            nakresliBityFormatu(0) // jen rezervace místa
            nakresliBityVerze()
        }

        private fun poziceZarovnani(): IntArray {
            if (verze == 1) return IntArray(0)
            val n = verze / 7 + 2
            val krok = if (verze == 32) 26 else (verze * 4 + n * 2 + 1) / (n * 2 - 2) * 2
            val vysledek = IntArray(n)
            vysledek[0] = 6
            var pos = velikost - 7
            for (i in n - 1 downTo 1) {
                vysledek[i] = pos
                pos -= krok
            }
            return vysledek
        }

        fun nakresliBityFormatu(maska: Int) {
            val bity = bityFormatu(maska)
            for (i in 0..5) nastav(8, i, bit(bity, i), true)
            nastav(8, 7, bit(bity, 6), true)
            nastav(8, 8, bit(bity, 7), true)
            nastav(7, 8, bit(bity, 8), true)
            for (i in 9..14) nastav(14 - i, 8, bit(bity, i), true)
            for (i in 0..7) nastav(velikost - 1 - i, 8, bit(bity, i), true)
            for (i in 8..14) nastav(8, velikost - 15 + i, bit(bity, i), true)
            nastav(8, velikost - 8, true, true)
        }

        private fun nakresliBityVerze() {
            if (verze < 7) return
            val bity = bityVerze(verze)
            for (i in 0 until 18) {
                val b = bit(bity, i)
                val a = velikost - 11 + i % 3
                val c = i / 3
                nastav(a, c, b, true)
                nastav(c, a, b, true)
            }
        }

        private fun nakresliHledacek(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val vzdalenost = maxOf(abs(dx), abs(dy))
                    val xx = cx + dx
                    val yy = cy + dy
                    if (xx in 0 until velikost && yy in 0 until velikost) {
                        nastav(xx, yy, vzdalenost != 2 && vzdalenost != 4)
                    }
                }
            }
        }

        private fun nakresliZarovnani(cx: Int, cy: Int) {
            for (dy in -2..2) {
                for (dx in -2..2) nastav(cx + dx, cy + dy, maxOf(abs(dx), abs(dy)) != 1)
            }
        }

        fun nakresliSlova(slova: IntArray) {
            var i = 0
            var pravy = velikost - 1
            while (pravy >= 1) {
                if (pravy == 6) pravy = 5
                for (svisle in 0 until velikost) {
                    for (j in 0..1) {
                        val x = pravy - j
                        val nahoru = ((pravy + 1) and 2) == 0
                        val y = if (nahoru) velikost - 1 - svisle else svisle
                        if (!funkcni[y * velikost + x] && i < slova.size * 8) {
                            moduly[y * velikost + x] = bit(slova[i ushr 3], 7 - (i and 7))
                            i++
                        }
                    }
                }
                pravy -= 2
            }
        }

        fun aplikujMasku(maska: Int) {
            for (y in 0 until velikost) {
                for (x in 0 until velikost) {
                    val invertovat = when (maska) {
                        0 -> (x + y) % 2 == 0
                        1 -> y % 2 == 0
                        2 -> x % 3 == 0
                        3 -> (x + y) % 3 == 0
                        4 -> (x / 3 + y / 2) % 2 == 0
                        5 -> x * y % 2 + x * y % 3 == 0
                        6 -> (x * y % 2 + x * y % 3) % 2 == 0
                        else -> ((x + y) % 2 + x * y % 3) % 2 == 0
                    }
                    val idx = y * velikost + x
                    moduly[idx] = moduly[idx] xor (invertovat && !funkcni[idx])
                }
            }
        }

        /**
         * Penalizace masky podle ISO/IEC 18004 kap. 7.8.3 (upraveno proti Nayuki, aby výběr masky odpovídal
         * orákulu segno): hodnotí se matice bez informací o formátu a verzi (světlé), vzor 1:1:3:1:1 jen v
         * rozměru jednoho modulu a s 4 světlými moduly na jedné straně (okraj se počítá jako světlý).
         */
        fun penalta(): Int {
            val m = BooleanArray(moduly.size) { moduly[it] && !rezervovano[it] }
            var vysledek = 0
            val radek = BooleanArray(velikost)
            for (a in 0 until velikost) {
                for (b in 0 until velikost) radek[b] = m[a * velikost + b]
                vysledek += penaltaN1(radek) + penaltaN3(radek)
                for (b in 0 until velikost) radek[b] = m[b * velikost + a]
                vysledek += penaltaN1(radek) + penaltaN3(radek)
            }
            for (y in 0 until velikost - 1) {
                for (x in 0 until velikost - 1) {
                    val barva = m[y * velikost + x]
                    if (barva == m[y * velikost + x + 1] &&
                        barva == m[(y + 1) * velikost + x] &&
                        barva == m[(y + 1) * velikost + x + 1]
                    ) {
                        vysledek += PENALTA_N2
                    }
                }
            }
            val tmavych = m.count { it }
            val celkem = velikost * velikost
            return vysledek + PENALTA_N4 * (abs(tmavych * 100 - celkem * 50) / (celkem * 5))
        }

        private fun penaltaN1(radek: BooleanArray): Int {
            var vysledek = 0
            var delkaBehu = 1
            for (i in 1 until radek.size) {
                if (radek[i] == radek[i - 1]) {
                    delkaBehu++
                } else {
                    if (delkaBehu >= 5) vysledek += delkaBehu - 2
                    delkaBehu = 1
                }
            }
            if (delkaBehu >= 5) vysledek += delkaBehu - 2
            return vysledek
        }

        private fun penaltaN3(radek: BooleanArray): Int {
            var vysledek = 0
            var idx = najdiVzor(radek, 0)
            while (idx != -1) {
                var dalsi = idx + 7
                val svetleVpredu = (maxOf(idx - 4, 0) until minOf(idx, velikost)).none { radek[it] }
                val svetleZa = (dalsi until minOf(dalsi + 4, velikost)).none { radek[it] }
                if (idx == 0 || idx == velikost - 7 || svetleVpredu || svetleZa) {
                    vysledek += PENALTA_N3
                } else {
                    dalsi = idx + 4
                }
                idx = najdiVzor(radek, dalsi)
            }
            return vysledek
        }

        /** Index prvního výskytu tmavý-světlý-3×tmavý-světlý-tmavý od [od], nebo -1. */
        private fun najdiVzor(radek: BooleanArray, od: Int): Int {
            for (i in od..velikost - 7) {
                if (radek[i] && !radek[i + 1] && radek[i + 2] && radek[i + 3] && radek[i + 4] &&
                    !radek[i + 5] && radek[i + 6]
                ) {
                    return i
                }
            }
            return -1
        }
    }
}
