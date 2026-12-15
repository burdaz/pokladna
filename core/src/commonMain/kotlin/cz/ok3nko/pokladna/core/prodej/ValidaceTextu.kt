package cz.ok3nko.pokladna.core.prodej

/**
 * Kontrola zakázaných znaků v textech od obsluhy (název položky, popis sortimentu; bezpecak N3). Probíhá po kódových
 * bodech: řídicí znaky, Unicode Cf (BMP přes [CharCategory], mimo BMP explicitní rozsahy – Kotlin/Native nemá
 * `Character.getType(int)`), U+2028/2029 a osamocené náhradní znaky. Platné páry (emoji) projdou.
 */
internal object ValidaceTextu {
    private const val OFFSET_MIMO_BMP = 0x10000
    private const val POSUN_HORNIHO = 10
    private const val ZACATEK_HORNIHO = 0xD800
    private const val ZACATEK_DOLNIHO = 0xDC00
    private const val ODDELOVAC_RADKU = 0x2028
    private const val ODDELOVAC_ODSTAVCE = 0x2029

    private const val KAITHI_CISLO = 0x110BD
    private const val KAITHI_CISLO_2 = 0x110CD
    private const val HIEROGLYFY_OD = 0x13430
    private const val HIEROGLYFY_DO = 0x1343F
    private const val ZKRATKOPIS_OD = 0x1BCA0
    private const val ZKRATKOPIS_DO = 0x1BCA3
    private const val HUDBA_OD = 0x1D173
    private const val HUDBA_DO = 0x1D17A
    private const val TAG_JAZYK = 0xE0001
    private const val TAG_OD = 0xE0020
    private const val TAG_DO = 0xE007F

    /** Kódové body kategorie Cf mimo BMP (Unicode 16): kaithi, hieroglyfy, zkratkopis, hudba, značky (tags). */
    private val cfMimoBmp = listOf(
        KAITHI_CISLO..KAITHI_CISLO,
        KAITHI_CISLO_2..KAITHI_CISLO_2,
        HIEROGLYFY_OD..HIEROGLYFY_DO,
        ZKRATKOPIS_OD..ZKRATKOPIS_DO,
        HUDBA_OD..HUDBA_DO,
        TAG_JAZYK..TAG_JAZYK,
        TAG_OD..TAG_DO,
    )

    fun obsahujeZakazany(text: String): Boolean {
        var i = 0
        var zakazany = false
        while (i < text.length && !zakazany) {
            val ch = text[i]
            val dalsi = text.getOrNull(i + 1)
            if (ch.isHighSurrogate() && dalsi != null && dalsi.isLowSurrogate()) {
                val horni = (ch.code - ZACATEK_HORNIHO) shl POSUN_HORNIHO
                val cp = OFFSET_MIMO_BMP + horni + (dalsi.code - ZACATEK_DOLNIHO)
                zakazany = cfMimoBmp.any { cp in it }
                i += 2
            } else {
                zakazany = zakazanyBmp(ch)
                i++
            }
        }
        return zakazany
    }

    private fun zakazanyBmp(ch: Char): Boolean = ch.isISOControl() || ch.isSurrogate() ||
        ch.code == ODDELOVAC_RADKU || ch.code == ODDELOVAC_ODSTAVCE || ch.category == CharCategory.FORMAT
}
