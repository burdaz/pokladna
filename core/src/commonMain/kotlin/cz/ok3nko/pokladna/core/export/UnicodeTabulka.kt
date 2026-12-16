package cz.ok3nko.pokladna.core.export

/**
 * Pevná tabulka kategorií Unicode pro neutralizaci CSV (docs/35 kap. 7.5): **Unicode 15.1**, kategorie Cf, Zs a Zl/Zp
 * (zdroj: UnicodeData.txt 15.1.0, unicode.org/Public/15.1.0/ucd). Platformní `Char.category` se nepoužívá, protože se
 * liší verzí Unicode (JVM, Android 12 = Unicode 13, Kotlin/Native), a otisk exportu musí být na všech platformách
 * stejný. Stejná tabulka je v `tools/export-verify/verify_export.py`. Změna tabulky mění výstup exportu = nová verze
 * formátu (docs/35 kap. 7.2).
 */
@Suppress("MagicNumber") // rozsahy kódových bodů Unicode
internal object UnicodeTabulka {
    /** Cf (Format): dvojice [od, do] včetně, vzestupně. */
    private val CF = intArrayOf(
        0x00AD, 0x00AD, 0x0600, 0x0605, 0x061C, 0x061C, 0x06DD, 0x06DD, 0x070F, 0x070F, 0x0890, 0x0891,
        0x08E2, 0x08E2, 0x180E, 0x180E, 0x200B, 0x200F, 0x202A, 0x202E, 0x2060, 0x2064, 0x2066, 0x206F,
        0xFEFF, 0xFEFF, 0xFFF9, 0xFFFB, 0x110BD, 0x110BD, 0x110CD, 0x110CD, 0x13430, 0x1343F, 0x1BCA0, 0x1BCA3,
        0x1D173, 0x1D17A, 0xE0001, 0xE0001, 0xE0020, 0xE007F,
    )

    /** Zs (Space Separator). */
    private val ZS = intArrayOf(
        0x0020, 0x0020, 0x00A0, 0x00A0, 0x1680, 0x1680, 0x2000, 0x200A, 0x202F, 0x202F, 0x205F, 0x205F, 0x3000, 0x3000,
    )

    fun jeCf(cp: Int): Boolean = vRozsahu(CF, cp)

    fun jeZs(cp: Int): Boolean = vRozsahu(ZS, cp)

    /** Zl (U+2028) a Zp (U+2029). */
    fun jeZlZp(cp: Int): Boolean = cp == 0x2028 || cp == 0x2029

    /** Rozsahy tabulky Cf a Zs pro testy (stejné údaje, jaké čte [jeCf] a [jeZs]). */
    internal val cfRozsahy: IntArray get() = CF
    internal val zsRozsahy: IntArray get() = ZS

    private fun vRozsahu(t: IntArray, cp: Int): Boolean {
        var i = 0
        while (i < t.size) {
            if (cp >= t[i] && cp <= t[i + 1]) return true
            i += 2
        }
        return false
    }
}
