package cz.ok3nko.eet.certifikat

/**
 * Atribut jména: OID, dekódovaná hodnota a celý TLV hodnoty. Hodnota null = nepodporovaný typ řetězce
 * nebo vadný řetězec (jen mimo CN, Q-4a-2 A); v zobrazení pak `#hex`.
 */
internal class AtributJmena(val oid: String, val hodnota: String?, val tlv: ByteArray)

/**
 * X.500 jméno (subjekt nebo vydavatel). [der] je celé `Name` (SEQUENCE) jako kopie.
 * `toString()` obsah nevypisuje (subjekt nese EIČ nebo RČ, docs/31 kap. 2.4).
 */
class JmenoX500 internal constructor(private val derJmena: ByteArray, private val rdn: List<List<AtributJmena>>) {

    /** Celé `Name` v DER (kopie). */
    val der: ByteArray get() = derJmena.copyOf()

    /**
     * commonName; null, když chybí nebo je víc než jeden. Surová hodnota bez escapování.
     * **Osobní údaj (u subjektu leaf EIČ, může být RČ) – nelogovat**, k zobrazení [zobrazeni].
     */
    val cn: String? = rdn.flatten().filter { it.oid == OID_CN }.singleOrNull()?.hodnota

    internal val derSurove: ByteArray get() = derJmena

    /** Jméno má aspoň jeden atribut [oid] (v libovolném RDN, s jakoukoli hodnotou). */
    internal fun obsahuje(oid: String): Boolean = rdn.any { r -> r.any { it.oid == oid } }

    /**
     * Hodnota atributu [oid] pro kontrolu certifikátu FS (docs/37 kap. 6.2): null, když chybí, je víckrát
     * nebo není platný UTF8String, PrintableString či BMPString (striktně, vč. BMP bez surogátů).
     * [zobrazeni] a [cn] se tím nemění (BMPString tam zůstává `#hex`).
     */
    internal fun atribut(oid: String): String? {
        val a = rdn.flatten().filter { it.oid == oid }.singleOrNull() ?: return null
        val t = DerCtecka(a.tlv, 0, a.tlv.size, 0).dalsi()
        return when (t.tag) {
            DerTag.UTF8_STRING -> DerRetezce.utf8(a.tlv, t)
            DerTag.PRINTABLE_STRING -> DerRetezce.printable(a.tlv, t)
            DerTag.BMP_STRING -> DerRetezce.bmp(a.tlv, t)
            else -> null
        }
    }

    /**
     * RFC 4514 (pořadí RDN obráceně, víc atributů v RDN přes `+`): CN, O, C, organizationIdentifier, description
     * jménem, jiné jako OID; nepodporovaný typ hodnoty jako `#hex`. Unicode Cc a Cf (a Zl, Zp) → `\uXXXX`;
     * nejvýš [MAX_ZOBRAZENI] znaků. Zkracuje se po celých výstupních jednotkách (znak i se surogátním párem,
     * escape `\uXXXX` nebo `\,`, název atributu, bajt `#hex`), takže řez nikdy nerozdělí surogát ani escape.
     * Do DB a UI, ne do logu.
     */
    fun zobrazeni(): String {
        val jednotky = mutableListOf<String>()
        rdn.asReversed().forEachIndexed { i, atributy ->
            if (i > 0) jednotky += ","
            atributy.forEachIndexed { j, a ->
                if (j > 0) jednotky += "+"
                jednotky += (NAZVY[a.oid] ?: a.oid) + "="
                if (a.hodnota != null) {
                    hodnota(jednotky, a.hodnota)
                } else {
                    jednotky += "#"
                    a.tlv.forEach { jednotky += byteArrayOf(it).naHex() }
                }
            }
        }
        return zkrat(jednotky)
    }

    override fun toString(): String = "JmenoX500(***)"

    /** Celé jednotky do [MAX_ZOBRAZENI] znaků; přesahuje-li celek, nejvýš `MAX − 1` znaků jednotek + „…“. */
    private fun zkrat(jednotky: List<String>): String {
        val sb = StringBuilder()
        if (jednotky.sumOf { it.length } <= MAX_ZOBRAZENI) {
            jednotky.forEach { sb.append(it) }
        } else {
            for (j in jednotky) {
                if (sb.length + j.length > MAX_ZOBRAZENI - 1) break
                sb.append(j)
            }
            sb.append('…')
        }
        return sb.toString()
    }

    private fun hodnota(jednotky: MutableList<String>, hodnota: String) {
        val body = DerRetezce.kodoveBody(hodnota)
        body.forEachIndexed { i, kod ->
            val c = if (kod <= Char.MAX_VALUE.code) kod.toChar() else null
            val sb = StringBuilder()
            when {
                DerRetezce.escapovat(kod) -> DerRetezce.escape(sb, kod)
                c != null && c in RFC4514_ZVLASTNI -> sb.append('\\').append(c)
                c == ' ' && (i == 0 || i == body.lastIndex) -> sb.append("\\ ")
                c == '#' && i == 0 -> sb.append("\\#")
                else -> DerRetezce.pridej(sb, kod)
            }
            jednotky += sb.toString()
        }
    }

    internal companion object {
        const val OID_CN = "2.5.4.3"
        const val MAX_ZOBRAZENI = 256
        private const val RFC4514_ZVLASTNI = "\"+,;<>\\"
        private val NAZVY = mapOf(
            OID_CN to "CN",
            "2.5.4.10" to "O",
            "2.5.4.6" to "C",
            "2.5.4.97" to "organizationIdentifier",
            "2.5.4.13" to "description",
        )
    }
}

/** Čtení `Name` (docs/31 kap. 2.2: řetězce a limity). */
internal object CteniJmena {

    const val MAX_RDN = 32
    const val MAX_ATV_V_RDN = 4
    const val MAX_ATV = 32
    const val MAX_HODNOTA_B = 256

    fun precti(b: ByteArray, r: DerCtecka): JmenoX500 {
        val t = r.dalsi(DerTag.SEQUENCE)
        val jmeno = r.uvnitr(t)
        val rdn = mutableListOf<List<AtributJmena>>()
        var atvCelkem = 0
        while (!jmeno.jeKonec()) {
            val setTlv = jmeno.dalsi(DerTag.SET)
            if (rdn.size >= MAX_RDN) chybaDer(ChybaDer.LIMIT_POCTU, setTlv.zacatek)
            val set = jmeno.uvnitr(setTlv)
            val atributy = mutableListOf<AtributJmena>()
            while (!set.jeKonec()) {
                val atv = set.dalsi(DerTag.SEQUENCE)
                atvCelkem++
                if (atributy.size >= MAX_ATV_V_RDN || atvCelkem > MAX_ATV) chybaDer(ChybaDer.LIMIT_POCTU, atv.zacatek)
                atributy += atribut(b, set.uvnitr(atv))
            }
            if (atributy.isEmpty()) chybaDer(ChybaDer.NENI_DER, setTlv.zacatek) // RDN je SET SIZE (1..MAX)
            rdn += atributy
        }
        return JmenoX500(b.tlvBajty(t), rdn)
    }

    private fun atribut(b: ByteArray, a: DerCtecka): AtributJmena {
        val oid = DerHodnoty.oid(b, a.dalsi(DerTag.OID))
        val h = a.dalsi()
        a.konec()
        if (h.delka > MAX_HODNOTA_B) chybaDer(ChybaDer.LIMIT_POCTU, h.zacatek)
        val hodnota = when (h.tag) {
            DerTag.UTF8_STRING -> DerRetezce.utf8(b, h)
            DerTag.PRINTABLE_STRING -> DerRetezce.printable(b, h)
            DerTag.IA5_STRING -> if (oid == JmenoX500.OID_CN) null else DerRetezce.ia5(b, h)
            else -> null
        }
        // CN (z něj EIČ) jen platný UTF8String nebo PrintableString, jinak RETEZEC. Ostatní atributy s vadným
        // nebo nepodporovaným řetězcem se nečtou: hodnota null, v zobrazeni() jako #hex (Q-4a-2 A).
        // Strukturální chyby DER (délky, tagy, limity) odmítají vždy.
        if (oid == JmenoX500.OID_CN && hodnota == null) chybaDer(ChybaDer.RETEZEC, h.zacatek)
        return AtributJmena(oid, hodnota, b.tlvBajty(h))
    }
}
