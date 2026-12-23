package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky

/** Pixely loga pro platformní bitmapy (Android `Bitmap`, Compose `ImageBitmap`, iOS `CGImage`). */
internal object LogoPixely {
    const val CERNA: Int = 0xFF000000.toInt()
    const val BILA: Int = 0xFFFFFFFF.toInt()

    /** Logo jako neprůhledné ARGB po řádcích (`sirka * vyska`): černý bod = [CERNA], jinak [BILA]. */
    fun argb(logo: LogoUctenky): IntArray {
        val data = logo.data()
        val naRadek = logo.bajtuNaRadek
        return IntArray(logo.sirka * logo.vyska) { i ->
            val x = i % logo.sirka
            val y = i / logo.sirka
            val bit = (data[y * naRadek + x / BITU].toInt() shr (BITU - 1 - x % BITU)) and 1
            if (bit == 1) CERNA else BILA
        }
    }

    private const val BITU = 8
}
