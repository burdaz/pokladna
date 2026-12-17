package cz.ok3nko.eet.certifikat

/** Typovaná chyba DER uvnitř parseru; ven se nedostane ([DerCteni.certifikat] ji převede na výsledek). */
internal class DerVyjimka(val chyba: ChybaDer, val offset: Int) : Exception()

internal fun chybaDer(chyba: ChybaDer, offset: Int): Nothing = throw DerVyjimka(chyba, offset)

/** Tagy DER (jen nízký tvar, číslo tagu < 31). */
internal object DerTag {
    const val BOOLEAN = 0x01
    const val INTEGER = 0x02
    const val BIT_STRING = 0x03
    const val OCTET_STRING = 0x04
    const val NULL = 0x05
    const val OID = 0x06
    const val UTF8_STRING = 0x0C
    const val PRINTABLE_STRING = 0x13
    const val IA5_STRING = 0x16
    const val BMP_STRING = 0x1E
    const val UTC_TIME = 0x17
    const val GENERALIZED_TIME = 0x18
    const val SEQUENCE = 0x30
    const val SET = 0x31

    /** `[0]` primitivní (AKI keyIdentifier). */
    const val KONTEXT_0_PRIM = 0x80

    /** `[1]`/`[2]` IMPLICIT BIT STRING (unique ID) a `[2]` AKI authorityCertSerialNumber. */
    const val KONTEXT_1_PRIM = 0x81
    const val KONTEXT_2_PRIM = 0x82

    /** `[0]` EXPLICIT (verze), `[1]` (AKI authorityCertIssuer), `[3]` EXPLICIT (rozšíření). */
    const val KONTEXT_0 = 0xA0
    const val KONTEXT_1 = 0xA1
    const val KONTEXT_3 = 0xA3

    const val KONSTRUOVANY = 0x20
    const val CISLO_MASKA = 0x1F
}

/** Jeden TLV: [zacatek] = offset tagu, obsah je `[od, konec)`. */
internal class Tlv(val tag: Int, val zacatek: Int, val od: Int, val konec: Int) {
    val delka: Int get() = konec - od
}

/**
 * Čtení po sobě jdoucích TLV v rozsahu `[od, konec)` pole [b] (docs/31 kap. 2.2).
 *
 * - délky jen definitní, krátký tvar < 128, dlouhý jen 1–2 B v minimálním tvaru (`0x81` 128–255, `0x82` ≥ 256);
 * - délka se kontroluje odečtením (`delka > konec − pos`), každý bajt `and 0xFF`;
 * - vnoření ([uvnitr]) zvyšuje [hloubka]; nad [MAX_HLOUBKA] → [ChybaDer.HLOUBKA].
 */
internal class DerCtecka(private val b: ByteArray, od: Int, private val konec: Int, val hloubka: Int) {
    var pos: Int = od
        private set

    fun jeKonec(): Boolean = pos >= konec

    /** Tag dalšího TLV, −1 na konci rozsahu. */
    fun dalsiTag(): Int = if (pos < konec) bajt(pos) else -1

    /** Další TLV s tagem [ocekavany]; jiný tag → [ChybaDer.NEOCEKAVANY_TAG], konec rozsahu → [ChybaDer.ORIZNUTY]. */
    fun dalsi(ocekavany: Int): Tlv {
        if (pos >= konec) chybaDer(ChybaDer.ORIZNUTY, pos)
        if (bajt(pos) != ocekavany) chybaDer(ChybaDer.NEOCEKAVANY_TAG, pos)
        return dalsi()
    }

    /** Další TLV s libovolným tagem nízkého tvaru. */
    fun dalsi(): Tlv {
        val zacatek = pos
        if (konec - pos < 2) chybaDer(ChybaDer.ORIZNUTY, zacatek)
        val tag = bajt(pos)
        if ((tag and DerTag.CISLO_MASKA) == DerTag.CISLO_MASKA) chybaDer(ChybaDer.NEOCEKAVANY_TAG, zacatek)
        val prvni = bajt(pos + 1)
        pos += 2
        val delka = when {
            prvni < KRATKY_TVAR -> prvni
            prvni == DLOUHY_1B -> delka(1, zacatek)
            prvni == DLOUHY_2B -> delka(2, zacatek)
            else -> chybaDer(ChybaDer.NENI_DER, zacatek) // 0x80 neurčitá, 0x83+ (nad limitem)
        }
        if (delka > konec - pos) chybaDer(ChybaDer.ORIZNUTY, zacatek)
        val tlv = Tlv(tag, zacatek, pos, pos + delka)
        pos += delka
        return tlv
    }

    /** Čtečka obsahu konstruovaného TLV o úroveň hlouběji. */
    fun uvnitr(t: Tlv): DerCtecka {
        if ((t.tag and DerTag.KONSTRUOVANY) == 0) chybaDer(ChybaDer.NEOCEKAVANY_TAG, t.zacatek)
        if (hloubka >= MAX_HLOUBKA) chybaDer(ChybaDer.HLOUBKA, t.zacatek)
        return DerCtecka(b, t.od, t.konec, hloubka + 1)
    }

    /** Konec rozsahu; zbylá data → [ChybaDer.NADBYTECNA_DATA]. */
    fun konec() {
        if (pos != konec) chybaDer(ChybaDer.NADBYTECNA_DATA, pos)
    }

    private fun delka(bajtu: Int, zacatek: Int): Int {
        if (konec - pos < bajtu) chybaDer(ChybaDer.ORIZNUTY, zacatek)
        val hodnota = if (bajtu == 1) bajt(pos) else (bajt(pos) shl BITU_V_BAJTU) or bajt(pos + 1)
        pos += bajtu
        // minimální tvar: 0x81 jen pro 128–255, 0x82 jen pro ≥ 256 (bez úvodní nuly)
        if (hodnota < (if (bajtu == 1) KRATKY_TVAR else MIN_DVOUBAJTOVA)) chybaDer(ChybaDer.NENI_DER, zacatek)
        return hodnota
    }

    private fun bajt(i: Int): Int = b[i].toInt() and BAJT

    companion object {
        /** Nejvyšší hloubka vnoření; obsah `extnValue` se čte jako nový DER s hloubkou od 0. */
        const val MAX_HLOUBKA = 10
        const val BAJT = 0xFF
        const val BITU_V_BAJTU = 8
        private const val KRATKY_TVAR = 0x80
        private const val DLOUHY_1B = 0x81
        private const val DLOUHY_2B = 0x82
        private const val MIN_DVOUBAJTOVA = 0x100
    }
}
