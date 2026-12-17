package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.certifikat.DerCtecka.Companion.BAJT

/** Řetězce v X.500 jménech (docs/31 kap. 2.1, 2.2): striktní dekódování a bezpečné zobrazení. */
internal object DerRetezce {

    private const val ASCII = 0x80
    private const val MAX_BMP = 0xFFFF
    private const val MAX_KOD = 0x10FFFF
    private const val SUROGAT_OD = 0xD800
    private const val SUROGAT_DO = 0xDFFF
    private const val NIZKY_SUROGAT = 0xDC00
    private const val DOPLNKOVA_OD = 0x10000
    private const val POSUN_SUROGATU = 10
    private const val MASKA_SUROGATU = 0x3FF
    private const val POKRACOVANI_MASKA = 0xC0
    private const val POKRACOVANI = 0x80
    private const val DATA_POKRACOVANI = 0x3F
    private const val POSUN_POKRACOVANI = 6
    private const val HEX_CISLIC = 4

    /** Úvodní bajt vícebajtové sekvence UTF-8; [minimum] = nejmenší kód bez přesahu (overlong). */
    private class HlavickaUtf8(val maska: Int, val hodnota: Int, val pokracovacich: Int, val minimum: Int)

    private val HLAVICKY = arrayOf(
        HlavickaUtf8(0xE0, 0xC0, 1, 0x80),
        HlavickaUtf8(0xF0, 0xE0, 2, 0x800),
        HlavickaUtf8(0xF8, 0xF0, 3, 0x10000),
    )

    /** Formátovací znaky (Cf) mimo BMP – `Char.category` je nevidí (Unicode 15). */
    private val CF_MIMO_BMP = arrayOf(
        0x110BD..0x110BD,
        0x110CD..0x110CD,
        0x13430..0x1343F,
        0x1BCA0..0x1BCA3,
        0x1D173..0x1D17A,
        0xE0001..0xE0001,
        0xE0020..0xE007F,
    )

    /** Bity hlavičky UTF-8 navíc k počtu pokračovacích bajtů (`110x`, `1110`, `11110`). */
    private const val BITU_HLAVICKY = 2
    private const val SESTNACTKOVA = 16

    private const val PRINTABLE_ZNAKY = " '()+,-./:=?"

    /**
     * Striktní UTF-8 → řetězec: bez přesahu (overlong), bez surogátů, nejvýš U+10FFFF, bez useknuté sekvence.
     * Vada → null (o odmítnutí rozhoduje volající: [ChybaDer.RETEZEC] jen u CN, Q-4a-2 A).
     */
    fun utf8(b: ByteArray, t: Tlv): String? {
        val sb = StringBuilder(t.delka)
        var i = t.od
        var platne = true
        while (platne && i < t.konec) {
            val bajtu = dalsiZnak(b, i, t.konec, sb)
            platne = bajtu > 0
            i += bajtu
        }
        return if (platne) sb.toString() else null
    }

    /** Jeden znak UTF-8 od [i] do [sb]; vrací počet přečtených bajtů, 0 = vada. */
    private fun dalsiZnak(b: ByteArray, i: Int, konec: Int, sb: StringBuilder): Int {
        val v = b[i].toInt() and BAJT
        val h = if (v < ASCII) null else HLAVICKY.firstOrNull { (v and it.maska) == it.hodnota }
        val kod = when {
            v < ASCII -> v
            h == null -> -1
            else -> vicebajtovy(b, i, konec, h)
        }
        if (kod >= 0) pridej(sb, kod)
        return when {
            kod < 0 -> 0
            h == null -> 1
            else -> h.pokracovacich + 1
        }
    }

    /** Kód vícebajtové sekvence s hlavičkou [h] na [i], −1 = vada (useknutá, pokračování, overlong, surogát). */
    private fun vicebajtovy(b: ByteArray, i: Int, konec: Int, h: HlavickaUtf8): Int {
        if (konec - i - 1 < h.pokracovacich) return -1
        var kod = (b[i].toInt() and BAJT) and (BAJT ushr (h.pokracovacich + BITU_HLAVICKY))
        var pokracovani = true
        for (j in 1..h.pokracovacich) {
            val p = b[i + j].toInt() and BAJT
            pokracovani = pokracovani && (p and POKRACOVANI_MASKA) == POKRACOVANI
            kod = (kod shl POSUN_POKRACOVANI) or (p and DATA_POKRACOVANI)
        }
        val vRozsahu = kod >= h.minimum && kod <= MAX_KOD
        return if (pokracovani && vRozsahu && kod !in SUROGAT_OD..SUROGAT_DO) kod else -1
    }

    /** PrintableString: jen `A–Z a–z 0–9` a `' ()+,-./:=?`, jinak null. */
    fun printable(b: ByteArray, t: Tlv): String? = ascii(b, t) { c ->
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c in PRINTABLE_ZNAKY
    }

    /** BMPString (UCS-2, big endian): sudá délka, bez surogátů, jinak null. */
    fun bmp(b: ByteArray, t: Tlv): String? {
        val sb = StringBuilder(t.delka / 2)
        var platne = t.delka % 2 == 0
        var i = t.od
        while (platne && i < t.konec) {
            val kod = ((b[i].toInt() and BAJT) shl DerCtecka.BITU_V_BAJTU) or (b[i + 1].toInt() and BAJT)
            platne = kod !in SUROGAT_OD..SUROGAT_DO
            sb.append(kod.toChar())
            i += 2
        }
        return if (platne) sb.toString() else null
    }

    /** IA5String: jen 0x00–0x7F, jinak null. */
    fun ia5(b: ByteArray, t: Tlv): String? = ascii(b, t) { true }

    private inline fun ascii(b: ByteArray, t: Tlv, povolen: (Char) -> Boolean): String? {
        val sb = StringBuilder(t.delka)
        var platne = true
        for (i in t.od until t.konec) {
            val v = b[i].toInt() and BAJT
            val c = v.toChar()
            platne = platne && v < ASCII && povolen(c)
            sb.append(c)
        }
        return if (platne) sb.toString() else null
    }

    /** Kódový bod do řetězce (mimo BMP jako surogátní pár). */
    fun pridej(sb: StringBuilder, kod: Int) {
        if (kod <= MAX_BMP) {
            sb.append(kod.toChar())
        } else {
            val k = kod - DOPLNKOVA_OD
            sb.append((SUROGAT_OD + (k ushr POSUN_SUROGATU)).toChar())
            sb.append((NIZKY_SUROGAT + (k and MASKA_SUROGATU)).toChar())
        }
    }

    /**
     * Znak k zobrazení escapovat jako `\uXXXX`: řídicí (Cc), formátovací (Cf, mj. bidi), oddělovače řádku
     * a odstavce (Zl, Zp) a osamocené surogáty; [kod] je kódový bod.
     */
    fun escapovat(kod: Int): Boolean =
        if (kod <= MAX_BMP) kod.toChar().category in ESCAPOVANE else CF_MIMO_BMP.any { kod in it }

    private val ESCAPOVANE = setOf(
        CharCategory.CONTROL,
        CharCategory.FORMAT,
        CharCategory.LINE_SEPARATOR,
        CharCategory.PARAGRAPH_SEPARATOR,
        CharCategory.SURROGATE,
    )

    /** `\uXXXX` (u doplňkových znaků obě poloviny surogátního páru). */
    fun escape(sb: StringBuilder, kod: Int) {
        if (kod <= MAX_BMP) {
            sb.append("\\u").append(kod.toString(SESTNACTKOVA).uppercase().padStart(HEX_CISLIC, '0'))
        } else {
            val k = kod - DOPLNKOVA_OD
            escape(sb, SUROGAT_OD + (k ushr POSUN_SUROGATU))
            escape(sb, NIZKY_SUROGAT + (k and MASKA_SUROGATU))
        }
    }

    /** Kódové body řetězce (surogátní pár → jeden bod, osamocený surogát zůstane). */
    fun kodoveBody(s: String): List<Int> {
        val body = ArrayList<Int>(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()) {
                body += DOPLNKOVA_OD + ((c.code - SUROGAT_OD) shl POSUN_SUROGATU) + (s[i + 1].code - NIZKY_SUROGAT)
                i += 2
            } else {
                body += c.code
                i++
            }
        }
        return body
    }
}
