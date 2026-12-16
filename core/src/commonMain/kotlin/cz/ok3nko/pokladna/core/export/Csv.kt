package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.format.PragueTime

/**
 * Formátovače CSV exportu (docs/35 kap. 7.2, 7.5). Jediné místo, kde vznikají textová, číselná, časová a částková
 * pole; `tools/export-verify/verify_export.py` kontroluje výstup stejným algoritmem neutralizace.
 */
internal object Csv {
    const val ODDELOVAC = ';'
    const val KONEC_RADKU = "\r\n"

    /** UTF-8 BOM na začátku souboru (Excel jinak čte jako Windows-1250). */
    val BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    /**
     * Neutralizace textu proti CSV injection (`bz` Z-1), **přesně v tomto pořadí**:
     * 1. osamocené surogáty → U+FFFD;
     * 2. řídicí znaky (C0, C1 vč. NEL) a kategorie Zl/Zp (U+2028/2029) → mezera;
     * 3. odstranit celou kategorii Cf (vč. ZWSP, BOM, bidi řízení; i mimo BMP, [jeFormatMimoBmp]);
     * 4. přeskočit úvodní bílé znaky vč. Zs (NBSP); je-li první další znak `= + - @ TAB CR LF` nebo plnošířkový
     *    `＝ ＋ － ＠`, předřadit `'` (před celý text).
     *
     * Uvozovky ([text]) přidává až volající. Výsledek je idempotentní.
     */
    @Suppress("MagicNumber") // převod surogátového páru na kódový bod
    fun neutralizuj(vstup: String): String {
        val sb = StringBuilder(vstup.length + 1)
        var i = 0
        while (i < vstup.length) {
            val c = vstup[i]
            when {
                c.isHighSurrogate() && i + 1 < vstup.length && vstup[i + 1].isLowSurrogate() -> {
                    val cp = 0x10000 + ((c.code - 0xD800) shl 10) + (vstup[i + 1].code - 0xDC00)
                    if (!jeFormatMimoBmp(cp)) sb.append(c).append(vstup[i + 1])
                    i++
                }

                c.isSurrogate() -> sb.append(NAHRADNI_ZNAK)

                c.isISOControl() || c.category == CharCategory.LINE_SEPARATOR ||
                    c.category == CharCategory.PARAGRAPH_SEPARATOR -> sb.append(' ')

                c.category == CharCategory.FORMAT -> Unit

                else -> sb.append(c)
            }
            i++
        }
        val prvni = sb.firstOrNull { !jeBilyZnak(it) }
        if (prvni != null && prvni in NEBEZPECNE_PRVNI) sb.insert(0, '\'')
        return sb.toString()
    }

    /** Textové pole: vždy v uvozovkách, vnitřní `"` zdvojené, neutralizované; `null` = prázdné pole bez uvozovek. */
    fun text(hodnota: String?): String =
        if (hodnota == null) "" else "\"" + neutralizuj(hodnota).replace("\"", "\"\"") + "\""

    /** Částka v haléřích → `-?[0-9]+,[0-9]{2}`; `null` = prázdné pole. */
    @Suppress("MagicNumber") // haléře → koruny
    fun castka(halere: Long?): String {
        if (halere == null) return ""
        val abs = if (halere < 0) -halere else halere
        val znamenko = if (halere < 0) "-" else ""
        return znamenko + (abs / 100) + "," + (abs % 100).toString().padStart(2, '0')
    }

    /** Celé číslo bez uvozovek; `null` = prázdné pole. */
    fun cislo(n: Long?): String = n?.toString() ?: ""

    /** Čas ISO 8601 s offsetem Prahy (`PragueTime.format`, jako v EET); `null` = prázdné pole. */
    fun cas(epochS: Long?): String = if (epochS == null) "" else PragueTime.format(epochS)

    /**
     * Kategorie Cf mimo BMP (surogátové páry; `Char.category` je u nich nevidí): U+110BD, U+110CD, U+13430–1343F,
     * U+1BCA0–1BCA3, U+1D173–1D17A, U+E0001, U+E0020–E007F.
     */
    @Suppress("MagicNumber") // rozsahy kódových bodů Unicode
    private fun jeFormatMimoBmp(cp: Int): Boolean = cp == 0x110BD || cp == 0x110CD || cp in 0x13430..0x1343F ||
        cp in 0x1BCA0..0x1BCA3 || cp in 0x1D173..0x1D17A || cp == 0xE0001 || cp in 0xE0020..0xE007F

    private fun jeBilyZnak(c: Char): Boolean = c.isWhitespace() || c.category == CharCategory.SPACE_SEPARATOR

    private const val NAHRADNI_ZNAK = '�'
    private val NEBEZPECNE_PRVNI = setOf('=', '+', '-', '@', '\t', '\r', '\n', '＝', '＋', '－', '＠')
}
