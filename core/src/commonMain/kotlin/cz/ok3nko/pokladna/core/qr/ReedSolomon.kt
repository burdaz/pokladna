/*
 * Port knihovny „QR Code generator library“ (Java) do Kotlin Multiplatform – UPRAVENO: jen aritmetika
 * Reed–Solomon, hodnoty jako Int.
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
@file:Suppress("MagicNumber") // aritmetika GF(2^8)

package cz.ok3nko.pokladna.core.qr

/** Reed–Solomon nad GF(2^8) s polynomem 0x11D (ISO/IEC 18004). */
internal object ReedSolomon {
    private const val POLYNOM = 0x11D
    private const val BYTE_MASKA = 0xFF

    /** Dělitel (generující polynom) stupně [stupen] bez vedoucího členu 1. */
    fun delitel(stupen: Int): IntArray {
        require(stupen in 1..BYTE_MASKA) { "Neplatný stupeň" }
        val vysledek = IntArray(stupen)
        vysledek[stupen - 1] = 1
        var koren = 1
        for (i in 0 until stupen) {
            for (j in 0 until stupen) {
                vysledek[j] = nasob(vysledek[j], koren)
                if (j + 1 < stupen) vysledek[j] = vysledek[j] xor vysledek[j + 1]
            }
            koren = nasob(koren, 2)
        }
        return vysledek
    }

    /** Zbytek po dělení polynomu [data] (bajty 0–255) dělitelem [delitel]. */
    fun zbytek(data: IntArray, delitel: IntArray): IntArray {
        val vysledek = IntArray(delitel.size)
        for (b in data) {
            val faktor = (b xor vysledek[0]) and BYTE_MASKA
            vysledek.copyInto(vysledek, 0, 1, vysledek.size)
            vysledek[vysledek.size - 1] = 0
            for (i in vysledek.indices) vysledek[i] = vysledek[i] xor nasob(delitel[i], faktor)
        }
        return vysledek
    }

    private fun nasob(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * POLYNOM)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }
}
