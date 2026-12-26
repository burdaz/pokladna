package cz.ok3nko.pokladna.nastaveni.uctenka.logo

private const val BAJT = 255
private const val ZDROJ_R = 2126
private const val ZDROJ_G = 7152
private const val ZDROJ_B = 722
private const val DELITEL = 10_000

/**
 * Jas Rec. 709 (0–255) bodu sRGB s alfou [a] (neassociované složky 0–255) nad bílým pozadím. Společné pro Android
 * (`Bitmap.getPixels`) i iOS, aby stejný bod dal na obou platformách stejný jas.
 */
internal fun jasNadBilou(r: Int, g: Int, b: Int, a: Int = BAJT): Int {
    val rr = naBilou(r, a)
    val gg = naBilou(g, a)
    val bb = naBilou(b, a)
    return (ZDROJ_R * rr + ZDROJ_G * gg + ZDROJ_B * bb + DELITEL / 2) / DELITEL
}

private fun naBilou(slozka: Int, alfa: Int): Int = (slozka * alfa + BAJT * (BAJT - alfa) + BAJT / 2) / BAJT
