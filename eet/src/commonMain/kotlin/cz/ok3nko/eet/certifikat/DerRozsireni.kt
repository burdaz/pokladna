package cz.ok3nko.eet.certifikat

/** Přečtená rozšíření certifikátu (vnitřní, bez kopií). */
internal class Rozsireni {
    var ski: ByteArray? = null
    var aki: ByteArray? = null
    val politiky: MutableList<String> = mutableListOf()
    var keyUsage: Set<KeyUsage>? = null
    var jeCa: Boolean? = null
    val kritickaNeznama: MutableList<String> = mutableListOf()
}

/**
 * Rozšíření X.509 v3 (docs/31 kap. 2.2): duplicitní OID → chyba; neznámé jen do `kritickaNeznama` (je-li
 * kritické); známé se čte z `extnValue` jako nový DER s hloubkou od 0 a musí ho přečíst celé
 * ([ChybaDer.NADBYTECNA_DATA]).
 */
internal object CteniRozsireni {

    const val MAX_ROZSIRENI = 32
    const val MAX_POLITIK = 16

    private const val OID_SKI = "2.5.29.14"
    private const val OID_KU = "2.5.29.15"
    private const val OID_BC = "2.5.29.19"
    private const val OID_POLITIKY = "2.5.29.32"
    private const val OID_AKI = "2.5.29.35"
    private val ZNAMA = setOf(OID_SKI, OID_KU, OID_BC, OID_POLITIKY, OID_AKI)

    /** [r] = čtečka obsahu `[3] EXPLICIT`. */
    fun precti(b: ByteArray, r: DerCtecka): Rozsireni {
        val vysledek = Rozsireni()
        val seznamTlv = r.dalsi(DerTag.SEQUENCE)
        r.konec()
        val seznam = r.uvnitr(seznamTlv)
        val videne = mutableSetOf<String>()
        while (!seznam.jeKonec()) {
            val extTlv = seznam.dalsi(DerTag.SEQUENCE)
            if (videne.size >= MAX_ROZSIRENI) chybaDer(ChybaDer.LIMIT_POCTU, extTlv.zacatek)
            val ext = seznam.uvnitr(extTlv)
            val oidTlv = ext.dalsi(DerTag.OID)
            val oid = DerHodnoty.oid(b, oidTlv)
            if (!videne.add(oid)) chybaDer(ChybaDer.ROZSIRENI_DUPLICITNI, oidTlv.zacatek)
            val kriticke = ext.dalsiTag() == DerTag.BOOLEAN
            if (kriticke) DerHodnoty.pravda(b, ext.dalsi(DerTag.BOOLEAN))
            val hodnota = ext.dalsi(DerTag.OCTET_STRING)
            ext.konec()
            zpracuj(b, oid, kriticke, DerCtecka(b, hodnota.od, hodnota.konec, 0), vysledek)
        }
        return vysledek
    }

    private fun zpracuj(b: ByteArray, oid: String, kriticke: Boolean, h: DerCtecka, v: Rozsireni) {
        if (oid !in ZNAMA) {
            if (kriticke) v.kritickaNeznama += oid
            return // obsah neznámého rozšíření se nečte
        }
        when (oid) {
            OID_SKI -> v.ski = neprazdne(b, h.dalsi(DerTag.OCTET_STRING))
            OID_AKI -> v.aki = aki(b, h)
            OID_KU -> v.keyUsage = keyUsage(b, h.dalsi(DerTag.BIT_STRING))
            OID_BC -> v.jeCa = basicConstraints(b, h)
            else -> politiky(b, h, v.politiky)
        }
        h.konec() // známé rozšíření musí přečíst celý extnValue
    }

    private fun neprazdne(b: ByteArray, t: Tlv): ByteArray? = if (t.delka == 0) null else b.copyOfRange(t.od, t.konec)

    /** `SEQUENCE { [0] keyIdentifier OPTIONAL, [1] authorityCertIssuer OPTIONAL, [2] serial OPTIONAL }`. */
    private fun aki(b: ByteArray, h: DerCtecka): ByteArray? {
        val r = h.uvnitr(h.dalsi(DerTag.SEQUENCE))
        val id = if (r.dalsiTag() == DerTag.KONTEXT_0_PRIM) neprazdne(b, r.dalsi(DerTag.KONTEXT_0_PRIM)) else null
        if (r.dalsiTag() == DerTag.KONTEXT_1) r.dalsi(DerTag.KONTEXT_1) // GeneralNames se nečtou
        if (r.dalsiTag() == DerTag.KONTEXT_2_PRIM) DerHodnoty.integer(b, r.dalsi(DerTag.KONTEXT_2_PRIM))
        r.konec()
        return id
    }

    private fun keyUsage(b: ByteArray, t: Tlv): Set<KeyUsage> {
        val bity = DerHodnoty.pojmenovaneBity(b, t)
        return KeyUsage.entries.filter { it.ordinal in bity }.toSet()
    }

    /** `SEQUENCE { cA BOOLEAN DEFAULT FALSE, pathLenConstraint INTEGER (0..MAX) OPTIONAL }`. */
    private fun basicConstraints(b: ByteArray, h: DerCtecka): Boolean {
        val r = h.uvnitr(h.dalsi(DerTag.SEQUENCE))
        val ca = r.dalsiTag() == DerTag.BOOLEAN
        if (ca) DerHodnoty.pravda(b, r.dalsi(DerTag.BOOLEAN))
        if (r.dalsiTag() == DerTag.INTEGER) DerHodnoty.nezapornyInteger(b, r.dalsi(DerTag.INTEGER))
        r.konec()
        return ca
    }

    /** `SEQUENCE OF PolicyInformation { OID, policyQualifiers OPTIONAL }`; kvalifikátory = neprůhledný TLV. */
    private fun politiky(b: ByteArray, h: DerCtecka, cil: MutableList<String>) {
        val r = h.uvnitr(h.dalsi(DerTag.SEQUENCE))
        while (!r.jeKonec()) {
            val piTlv = r.dalsi(DerTag.SEQUENCE)
            if (cil.size >= MAX_POLITIK) chybaDer(ChybaDer.LIMIT_POCTU, piTlv.zacatek)
            val pi = r.uvnitr(piTlv)
            cil += DerHodnoty.oid(b, pi.dalsi(DerTag.OID))
            if (!pi.jeKonec()) pi.dalsi(DerTag.SEQUENCE) // policyQualifiers se nečtou (neprůhledně)
            pi.konec()
        }
    }
}
