package cz.ok3nko.pokladna.core.uctenka

/**
 * Znaky povolené ve vlastním textu účtenky a jejich náhrada v ASCII (docs/51 kap. 6.3). **Jediné místo**: používá
 * ho editor, [ValidaceVzhledu], [KodekVzhledu] i rychlý režim tisku ([BezDiakritiky]). Povolené jsou jen znaky, které
 * umí vykreslit písmo rastru a které nemohou do tiskárny poslat řídicí bajty.
 *
 * Povoleno: LF, ASCII 0x20–0x7E, U+00C0–U+00FF kromě `×` a `÷`, U+0100–U+017F a `° § · – — ‘ ’ ‚ “ ” „ • … €`.
 * Vše ostatní (C0 kromě LF, C1, U+00A0, U+00AD, U+2028/2029, kombinující znaky, bidi a neviditelné znaky, emoji,
 * jiná písma) se odmítne.
 */
object ZnakyUctenky {
    private const val LF = 0x0A
    private const val PRVNI_ASCII = 0x20
    private const val POSLEDNI_ASCII = 0x7E
    private const val PRVNI_LATIN1 = 0xC0
    private const val POSLEDNI_LATIN1 = 0xFF
    private const val NASOBENI = 0xD7
    private const val DELENI = 0xF7
    private const val PRVNI_LATIN_A = 0x100
    private const val POSLEDNI_LATIN_A = 0x17F

    /** Bloky kombinujících znaků (základní, rozšířené, doplněk, pro symboly, půlené značky). */
    private val KOMBINUJICI: List<IntRange> = listOf(
        0x300..0x36F,
        0x1AB0..0x1AFF,
        0x1DC0..0x1DFF,
        0x20D0..0x20FF,
        0xFE20..0xFE2F,
    )

    /** Vyjmenované znaky mimo bloky výše a jejich náhrada v ASCII. */
    private val VYJMENOVANE: Map<Int, String> = mapOf(
        0xB0 to "o", // °
        0xA7 to "S", // §
        0xB7 to "-", // ·
        0x2013 to "-", // –
        0x2014 to "-", // —
        0x2018 to "'", // ‘
        0x2019 to "'", // ’
        0x201A to "'", // ‚
        0x201C to "\"", // “
        0x201D to "\"", // ”
        0x201E to "\"", // „
        0x2022 to "*", // •
        0x2026 to "...", // …
        0x20AC to "EUR", // €
    )

    // U+00C0–U+00FF po 16 (na místě × a ÷ je zástupný `_`, nikdy se nepoužije)
    private val LATIN1: List<String> = (
        "A A A A A A AE C E E E E I I I I " +
            "D N O O O O O _ O U U U U Y TH ss " +
            "a a a a a a ae c e e e e i i i i " +
            "d n o o o o o _ o u u u u y th y"
        ).split(' ')

    // U+0100–U+017F po 8
    private val LATIN_A: List<String> = (
        "A a A a A a C c " +
            "C c C c C c D d " +
            "D d E e E e E e " +
            "E e E e G g G g " +
            "G g G g H h H h " +
            "I i I i I i I i " +
            "I i IJ ij J j K k " +
            "k L l L l L l L " +
            "l L l N n N n N " +
            "n n N n O o O o " +
            "O o OE oe R r R r " +
            "R r S s S s S s " +
            "S s T t T t T t " +
            "U u U u U u U u " +
            "U u U u W w Y y " +
            "Y Z z Z z Z z s"
        ).split(' ')

    /** Je [kodovyBod] povolený ve vlastním textu účtenky? (LF je povolený; CR, tabulátor a ostatní řídicí ne.) */
    fun povolen(kodovyBod: Int): Boolean = when (kodovyBod) {
        LF -> true
        in PRVNI_ASCII..POSLEDNI_ASCII -> true
        NASOBENI, DELENI -> false
        in PRVNI_LATIN1..POSLEDNI_LATIN1 -> true
        in PRVNI_LATIN_A..POSLEDNI_LATIN_A -> true
        else -> kodovyBod in VYJMENOVANE
    }

    /**
     * Náhrada povoleného znaku v ASCII 0x20–0x7E (LF zůstane LF); nepovolený znak dává `?`. Nikdy neposílá znak mimo
     * 0x20–0x7E a LF.
     */
    fun ascii(kodovyBod: Int): String = when {
        kodovyBod == LF -> "\n"
        !povolen(kodovyBod) -> "?"
        kodovyBod in PRVNI_ASCII..POSLEDNI_ASCII -> kodovyBod.toChar().toString()
        kodovyBod in PRVNI_LATIN1..POSLEDNI_LATIN1 -> LATIN1[kodovyBod - PRVNI_LATIN1]
        kodovyBod in PRVNI_LATIN_A..POSLEDNI_LATIN_A -> LATIN_A[kodovyBod - PRVNI_LATIN_A]
        else -> VYJMENOVANE.getValue(kodovyBod)
    }

    /**
     * Kombinující znak (rozložená diakritika, NFD): odmítá se jako ostatní, ale UI k němu ukáže vlastní nápovědu
     * „napište písmeno s diakritikou přímo“.
     */
    fun jeKombinujici(kodovyBod: Int): Boolean = KOMBINUJICI.any { kodovyBod in it }

    /** Kódový bod na pozici [i] v [text] (osamocený surogát = hodnota samotné jednotky, tedy nepovolená). */
    internal fun kodovyBodNa(text: String, i: Int): Int {
        val c = text[i]
        if (c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
            return ((c.code - HIGH_SURROGATE) shl SURROGATE_SHIFT) + (text[i + 1].code - LOW_SURROGATE) + SUPLEMENT
        }
        return c.code
    }

    private const val HIGH_SURROGATE = 0xD800
    private const val LOW_SURROGATE = 0xDC00
    private const val SURROGATE_SHIFT = 10
    private const val SUPLEMENT = 0x10000
}
