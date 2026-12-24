// Posuny a hodnoty polí jsou dané formátem ZIP (PKWARE APPNOTE, kap. 4.3); pojmenování by čitelnost zhoršilo.
@file:Suppress("MagicNumber")

package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.log.UtcCas

/**
 * Pole formátu ZIP pro [BaleniZipKontejner] (docs/53 kap. 4.2): signatury, délky pevných částí, příznaky, čtení
 * little-endian (u32 vždy jako `Long`), čas DOS a kontrola `extra`. Porušení = [ZalohaZipException] s pevným kódem.
 */
internal object FormatZip {
    const val SIG_LOKALNI = 0x04034b50L
    const val SIG_CD = 0x02014b50L
    const val SIG_EOCD = 0x06054b50L
    const val SIG_DESKRIPTOR = 0x08074b50L

    /** Pevná část lokální hlavičky, záznamu adresáře, konce adresáře a datového deskriptoru (se signaturou). */
    const val LOKALNI_B = 30
    const val CD_B = 46
    const val EOCD_B = 22
    const val DESKRIPTOR_B = 16

    /** „Version needed“ i „made by“ (DEFLATE, MS-DOS), jako `java.util.zip`. */
    const val VERZE = 20
    const val DEFLATE = 8
    const val BIT_DESKRIPTOR = 0x0008
    const val BIT_UTF8 = 0x0800

    /** Jediné povolené příznaky (výčet): datový deskriptor a UTF-8 názvy. */
    const val PRIZNAKY = BIT_DESKRIPTOR or BIT_UTF8
    const val U16_MAX = 0xFFFF
    const val U32_MAX = 0xFFFFFFFFL
    const val EXTRA_ZIP64 = 0x0001

    /** Rozšířený čas (Info-ZIP „UT“): `java.util.zip` ho zapíše u času před 1980; příznaky + nejvýš 3 časy. */
    const val EXTRA_CAS = 0x5455
    const val EXTRA_CAS_MAX = 13
    private const val TLV_B = 4

    /** 1980-01-01T00:00:00Z a 2107-12-31T23:59:58Z (rozsah času DOS). */
    const val DOS_MIN = 315_532_800L
    const val DOS_MAX = 4_354_819_198L
    private const val S_DEN = 86_400L

    fun u16(b: ByteArray, i: Int): Int = (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8)

    fun u32(b: ByteArray, i: Int): Long = u16(b, i).toLong() or (u16(b, i + 2).toLong() shl 16)

    /**
     * Datum DOS (horních 16 bitů) a čas DOS (dolních 16 bitů) z epoch s **v UTC** (ne v pásmu telefonu); mimo rozsah
     * DOS se čas omezí na [DOS_MIN], resp. [DOS_MAX].
     */
    fun dosCas(cas: Long): Long {
        val s = cas.coerceIn(DOS_MIN, DOS_MAX)
        val sek = (s % S_DEN).toInt()
        val (rok, mesic, den) = UtcCas.kalendarniDatum(s / S_DEN)
        val datum = ((rok - 1980).toInt() shl 9) or (mesic shl 5) or den
        val cas16 = ((sek / 3600) shl 11) or ((sek / 60 % 60) shl 5) or (sek % 60 / 2)
        return (datum.toLong() shl 16) or cas16.toLong()
    }

    /** Bajty `b[od, od + delka)` jsou přesně ASCII [nazev] (název položky se nikdy nepoužije jako cesta). */
    fun jeNazev(b: ByteArray, od: Int, delka: Int, nazev: String): Boolean =
        delka == nazev.length && (0 until delka).all { b[od + it] == nazev[it].code.toByte() }

    /**
     * `extra` `b[od, od + delka)` jako TLV (ID u16, délka u16, data) s kontrolou mezí. Povolené je jen [EXTRA_CAS]
     * s délkou 1–[EXTRA_CAS_MAX] (jediné ID, které zapisuje `java.util.zip` v `BaleniZip`); ZIP64 = `zip64`, jiné ID
     * nebo záznam přes mez = `extra`.
     */
    fun overExtra(b: ByteArray, od: Int, delka: Int) {
        var i = od
        val konec = od + delka
        while (i < konec) {
            if (konec - i < TLV_B) chyba("extra")
            val id = u16(b, i)
            val n = u16(b, i + 2)
            if (id == EXTRA_ZIP64) chyba("zip64")
            val delkaOk = n in 1..EXTRA_CAS_MAX && n <= konec - i - TLV_B
            if (id != EXTRA_CAS || !delkaOk) chyba("extra")
            i += TLV_B + n
        }
    }

    fun chyba(duvod: String): Nothing = throw ZalohaZipException(duvod)
}

/** ZIP v paměti s horní mezí [limit] bajtů (přes ni [ZalohaPrilisVelkaException]); i sběrná paměť rozbalené DB. */
internal class VystupZip(private val limit: Int) {
    private var b = ByteArray(minOf(POCATEK, limit))

    var delka = 0
        private set

    private fun misto(n: Int) {
        if (n > limit - delka) throw ZalohaPrilisVelkaException()
        val potreba = delka + n
        if (potreba > b.size) {
            val dvojnasobek = minOf(limit.toLong(), b.size * 2L).toInt()
            b = b.copyOf(maxOf(potreba, dvojnasobek))
        }
    }

    fun bajty(z: ByteArray, od: Int, n: Int) {
        misto(n)
        z.copyInto(b, delka, od, od + n)
        delka += n
    }

    fun u16(v: Int) {
        misto(2)
        b[delka] = v.toByte()
        b[delka + 1] = (v ushr 8).toByte()
        delka += 2
    }

    fun u32(v: Long) {
        u16((v and 0xFFFF).toInt())
        u16(((v ushr 16) and 0xFFFF).toInt())
    }

    /** Přepíše u32 na [pozice] (doplnění CRC a velikostí do lokální hlavičky po kompresi). */
    fun prepis32(pozice: Int, v: Long) {
        for (k in 0 until 4) b[pozice + k] = (v ushr (8 * k)).toByte()
    }

    /** Obsah; zaplněné pole se vrátí bez kopie (u ZIPu blízko [LimityZalohy.MAX_ZIP] o 64 MiB méně v paměti). */
    fun hotovo(): ByteArray = if (b.size == delka) b else b.copyOf(delka)

    private companion object {
        const val POCATEK = 64 * 1024
    }
}
