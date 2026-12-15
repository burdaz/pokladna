package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.certifikat.DerCtecka.Companion.BAJT

/** Primitivní hodnoty DER (docs/31 kap. 2.2). Chyby jako [DerVyjimka]. */
internal object DerHodnoty {

    private const val MAX_OID_B = 64
    private const val ZNAMENKO = 0x80
    private const val POKRACOVANI = 0x80
    private const val SEDM_BITU = 0x7F
    private const val POSUN_ARCU = 7
    private const val PRVNI_ARC_DELITEL = 40L
    private const val MAX_PRVNI_ARC = 2L
    private const val PRAVDA = 0xFF
    private const val MAX_NEVYUZITYCH_BITU = 7

    /** INTEGER v minimálním tvaru, neprázdný; vrací obsah (s případnou úvodní nulou). */
    fun integer(b: ByteArray, t: Tlv): Tlv {
        if (t.tag != DerTag.INTEGER && t.tag != DerTag.KONTEXT_2_PRIM) chybaDer(ChybaDer.NEOCEKAVANY_TAG, t.zacatek)
        if (t.delka == 0) chybaDer(ChybaDer.NENI_DER, t.zacatek)
        if (t.delka > 1) {
            val a = b[t.od].toInt() and BAJT
            val c = b[t.od + 1].toInt() and BAJT
            val nadbytecnaNula = a == 0 && c < ZNAMENKO
            val nadbytecneJednicky = a == BAJT && c >= ZNAMENKO
            if (nadbytecnaNula || nadbytecneJednicky) chybaDer(ChybaDer.NENI_DER, t.zacatek)
        }
        return t
    }

    /** Kladný INTEGER bez úvodní nuly (kopie). Nula nebo záporné → [ChybaDer.NENI_DER]. */
    fun kladnyInteger(b: ByteArray, t: Tlv): ByteArray {
        integer(b, t)
        val prvni = b[t.od].toInt() and BAJT
        if (prvni >= ZNAMENKO || (t.delka == 1 && prvni == 0)) chybaDer(ChybaDer.NENI_DER, t.zacatek)
        return b.copyOfRange(if (prvni == 0) t.od + 1 else t.od, t.konec)
    }

    /** INTEGER ≥ 0 (pathLenConstraint). */
    fun nezapornyInteger(b: ByteArray, t: Tlv) {
        integer(b, t)
        if ((b[t.od].toInt() and ZNAMENKO) != 0) chybaDer(ChybaDer.NENI_DER, t.zacatek)
    }

    /**
     * OBJECT IDENTIFIER: minimální base-128, 1–64 B; přetečení arcu se hlídá před posunem
     * (`arc > Long.MAX_VALUE ushr 7`) → [ChybaDer.OID].
     */
    fun oid(b: ByteArray, t: Tlv): String {
        if (t.tag != DerTag.OID) chybaDer(ChybaDer.NEOCEKAVANY_TAG, t.zacatek)
        if (t.delka !in 1..MAX_OID_B) chybaDer(ChybaDer.OID, t.zacatek)
        val sb = StringBuilder()
        var arc = 0L
        var zacatekArcu = true
        for (i in t.od until t.konec) {
            val v = b[i].toInt() and BAJT
            if (zacatekArcu && v == POKRACOVANI) chybaDer(ChybaDer.OID, i) // nadbytečná úvodní 0x80
            if (arc > (Long.MAX_VALUE ushr POSUN_ARCU)) chybaDer(ChybaDer.OID, i)
            arc = (arc shl POSUN_ARCU) or (v and SEDM_BITU).toLong()
            zacatekArcu = (v and POKRACOVANI) == 0
            if (zacatekArcu) {
                pridejArc(sb, arc)
                arc = 0L
            }
        }
        if (!zacatekArcu) chybaDer(ChybaDer.OID, t.zacatek) // poslední bajt s příznakem pokračování
        return sb.toString()
    }

    private fun pridejArc(sb: StringBuilder, arc: Long) {
        if (sb.isEmpty()) {
            val prvni = minOf(arc / PRVNI_ARC_DELITEL, MAX_PRVNI_ARC)
            sb.append(prvni).append('.').append(arc - prvni * PRVNI_ARC_DELITEL)
        } else {
            sb.append('.').append(arc)
        }
    }

    /** BIT STRING s 0 nevyužitými bity; vrací offset prvního datového bajtu. */
    fun bitString0(b: ByteArray, t: Tlv): Int {
        if (t.tag != DerTag.BIT_STRING) chybaDer(ChybaDer.NEOCEKAVANY_TAG, t.zacatek)
        if (t.delka == 0 || b[t.od].toInt() != 0) chybaDer(ChybaDer.NENI_DER, t.zacatek)
        return t.od + 1
    }

    /**
     * BIT STRING jako DER named bit list (keyUsage): nevyužité bity 0–7 a nulové, bez koncových nulových bitů;
     * vrací množinu nastavených bitů (bit 0 = nejvyšší bit prvního bajtu).
     */
    fun pojmenovaneBity(b: ByteArray, t: Tlv): Set<Int> {
        if (t.tag != DerTag.BIT_STRING || t.delka == 0) chybaDer(ChybaDer.NENI_DER, t.zacatek)
        val nevyuzite = b[t.od].toInt() and BAJT
        if (nevyuzite > MAX_NEVYUZITYCH_BITU || (t.delka == 1 && nevyuzite != 0)) {
            chybaDer(ChybaDer.NENI_DER, t.zacatek)
        }
        val bity = mutableSetOf<Int>()
        for (i in t.od + 1 until t.konec) {
            val v = b[i].toInt() and BAJT
            for (j in 0 until DerCtecka.BITU_V_BAJTU) {
                if ((v and (ZNAMENKO ushr j)) != 0) bity += (i - t.od - 1) * DerCtecka.BITU_V_BAJTU + j
            }
        }
        if (t.delka > 1) {
            val posledni = b[t.konec - 1].toInt() and BAJT
            // nevyužité bity nulové a nejnižší využitý bit nastavený (DER: bez koncových nul)
            if ((posledni and ((1 shl nevyuzite) - 1)) != 0 || (posledni and (1 shl nevyuzite)) == 0) {
                chybaDer(ChybaDer.NENI_DER, t.zacatek)
            }
        }
        return bity
    }

    /** BOOLEAN s hodnotou TRUE (`0xFF`); explicitní FALSE u `DEFAULT FALSE` není DER → [ChybaDer.NENI_DER]. */
    fun pravda(b: ByteArray, t: Tlv) {
        if (t.delka != 1 || (b[t.od].toInt() and BAJT) != PRAVDA) chybaDer(ChybaDer.NENI_DER, t.zacatek)
    }

    /** AlgorithmIdentifier: `SEQUENCE { OID, parametry (jeden libovolný TLV) OPTIONAL }`; vrací OID. */
    fun algoritmus(b: ByteArray, r: DerCtecka, t: Tlv): String {
        val a = r.uvnitr(t)
        val oid = oid(b, a.dalsi(DerTag.OID))
        if (!a.jeKonec()) {
            // parametry: NULL bez obsahu, OID (pojmenovaná křivka) platný, jiné neprůhledně
            val parametry = a.dalsi()
            if (parametry.tag == DerTag.NULL && parametry.delka != 0) chybaDer(ChybaDer.NENI_DER, parametry.zacatek)
            if (parametry.tag == DerTag.OID) oid(b, parametry)
        }
        a.konec()
        return oid
    }
}

private const val HEX_ZNAKY = "0123456789abcdef"
private const val PULBAJT = 4
private const val PULBAJT_MASKA = 0x0F

/** Malá hex bez oddělovačů. */
internal fun ByteArray.naHex(): String {
    val sb = StringBuilder(size * 2)
    for (x in this) {
        val v = x.toInt() and BAJT
        sb.append(HEX_ZNAKY[v ushr PULBAJT]).append(HEX_ZNAKY[v and PULBAJT_MASKA])
    }
    return sb.toString()
}

/** Celý TLV (tag, délka, obsah) jako kopie. */
internal fun ByteArray.tlvBajty(t: Tlv): ByteArray = copyOfRange(t.zacatek, t.konec)
