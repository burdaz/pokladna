package cz.ok3nko.eet.certifikat

/**
 * Pravidla pokladního (leaf) certifikátu mimo parser (docs/31 kap. 3.2, krok 0; docs/02 kap. 2.2).
 * Parser je stejný pro leaf i CA; tady se leaf odliší.
 */
object KontrolaLeaf {

    /** Nejmenší a největší přijatá délka modulu RSA v bitech. */
    const val MIN_RSA_BITU: Int = 2_048
    const val MAX_RSA_BITU: Int = 4_096

    /** Bity keyUsage, které má jen CA. */
    private val KU_CA = setOf(KeyUsage.KEY_CERT_SIGN, KeyUsage.CRL_SIGN)

    /**
     * @return null = leaf vyhovuje; jinak první porušené pravidlo v pořadí `LEAF_PRILIS_VELKY` (DER nad
     *   [MAX_DER_CERTIFIKATU_B] – pojistka limitu obálky 12 000 B, i když volající leaf parsoval s [MAX_DER_CA_B]),
     *   `JE_CA`, `KEY_USAGE` (chybí, bez digitalSignature, nebo s keyCertSign/cRLSign), `KLIC_NENI_RSA`,
     *   `KLIC_VELIKOST` (mimo 2048–4096), `KRITICKE_NEZNAME`.
     */
    fun over(leaf: X509Udaje): DuvodOdmitnuti? {
        val ku = leaf.keyUsage
        val kuVyhovuje = ku != null && KeyUsage.DIGITAL_SIGNATURE in ku && ku.none { it in KU_CA }
        val bitu = leaf.rsaBitu
        return when {
            leaf.derSurove.size > MAX_DER_CERTIFIKATU_B -> DuvodOdmitnuti.LEAF_PRILIS_VELKY
            leaf.jeCa == true -> DuvodOdmitnuti.JE_CA
            !kuVyhovuje -> DuvodOdmitnuti.KEY_USAGE
            leaf.algoritmusKlice != X509Udaje.OID_RSA || bitu == null -> DuvodOdmitnuti.KLIC_NENI_RSA
            bitu !in MIN_RSA_BITU..MAX_RSA_BITU -> DuvodOdmitnuti.KLIC_VELIKOST
            leaf.kritickaNeznama.isNotEmpty() -> DuvodOdmitnuti.KRITICKE_NEZNAME
            else -> null
        }
    }
}
