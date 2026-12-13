package cz.ok3nko.eet.xml

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import kotlin.random.Random

/**
 * Serializace SOAP zprávy EET 2.0 přímo v KANONICKÉM tvaru (Exclusive XML Canonicalization 1.0).
 *
 * Zpráva má pevnou strukturu (Body → Trzba → Hlavicka + Data, jen atributy), proto nepotřebujeme
 * obecnou knihovnu pro XMLDSig/c14n (na mobilních platformách žádná není). `<soap:Body>`
 * a `<ds:SignedInfo>` zapisujeme do dokumentu rovnou v kanonické podobě, takže podepisujeme
 * bajtově totéž, co server spočítá kanonikalizací přijatého dokumentu.
 *
 * Ověřeno proti vzorovým zprávám FS (golden testy) a nezávisle přes lxml
 * (tools/eet-verify/verify_template.py čte konstanty a šablony přímo z tohoto souboru).
 *
 * Pravidla c14n, která tu ručně dodržujeme:
 *  - deklarace jmenných prostorů před atributy, seřazené podle prefixu,
 *  - atributy bez namespace seřazené podle názvu,
 *  - prázdné elementy jako pár `<a></a>`,
 *  - escapování hodnot atributů: `& < "` a `\t \n \r`,
 *  - žádné bílé znaky mezi elementy.
 *
 * Fragmenty obálky ([hlavickaElement], [body], [signedInfo], [envelope]) jsou `internal`: podepsaná
 * obálka vzniká mimo `eet` jen přes `EetPriprava` (bezpecak N1a, docs/20 v2.3). Veřejné zůstávají
 * atributy a [dataElement] – `<v4:Data>` serializuje `core` a ukládá k tržbě.
 */
object EetXml {

    const val NS_SOAP = "http://schemas.xmlsoap.org/soap/envelope/"
    const val NS_V4 = "http://fs.gov.cz/eet/schema/v4"
    const val NS_WSSE = "http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd"
    const val NS_WSU = "http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd"
    const val NS_DS = "http://www.w3.org/2000/09/xmldsig#"
    const val NS_EC = "http://www.w3.org/2001/10/xml-exc-c14n#"

    const val ALG_EXC_C14N = "http://www.w3.org/2001/10/xml-exc-c14n#"
    const val ALG_RSA_SHA256 = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"
    const val ALG_SHA256 = "http://www.w3.org/2001/04/xmlenc#sha256"
    const val ENC_BASE64 =
        "http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary"
    const val VT_X509V3 =
        "http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-x509-token-profile-1.0#X509v3"

    const val SOAP_ACTION = "http://fs.gov.cz/eet/OdeslaniTrzby"

    // ---------------------------------------------------------------- atributy z modelu

    fun hlavickaAttributes(h: TrzbaHlavicka): Map<String, String> = buildMap {
        put("uuid_zpravy", h.uuidZpravy)
        put("dat_odesl", EetFormat.dateTime(h.datOdesl))
        put("prvni_zaslani", EetFormat.bool(h.prvniZaslani))
        h.overeni?.let { put("overeni", EetFormat.bool(it)) }
    }

    fun dataAttributes(d: TrzbaData): Map<String, String> = buildMap {
        put("eic_popl", d.eicPopl)
        d.eicPoverujiciho?.let { put("eic_poverujiciho", it) }
        d.povereniVicePopl?.let { put("povereni_vice_popl", EetFormat.bool(it)) }
        put("id_jednotky", d.idJednotky.toString())
        put("id_pokl", d.idPokl)
        put("porad_cis", d.poradCis)
        put("dat_trzby", EetFormat.dateTime(d.datTrzby))
        put("celk_trzba", EetFormat.amount(d.celkTrzbaHalere))
        d.urcenoCerpZuctHalere?.let { put("urceno_cerp_zuct", EetFormat.amount(it)) }
        d.cerpZuctHalere?.let { put("cerp_zuct", EetFormat.amount(it)) }
    }

    // ---------------------------------------------------------------- kanonické fragmenty

    /** `<v4:Hlavicka …></v4:Hlavicka>` */
    internal fun hlavickaElement(attributes: Map<String, String>): String = v4Element("Hlavicka", attributes)

    /** `<v4:Data …></v4:Data>` – ukládá se k tržbě, při opakování se nemění. */
    fun dataElement(attributes: Map<String, String>): String = v4Element("Data", attributes)

    /** Kanonický `<soapenv:Body>` s e-tržbou; jeho SHA-256 je DigestValue. */
    internal fun body(bodyId: String, hlavickaElement: String, dataElement: String): String =
        "<soapenv:Body xmlns:soapenv=\"$NS_SOAP\" xmlns:v4=\"$NS_V4\" xmlns:wsu=\"$NS_WSU\" " +
            "wsu:Id=\"${escapeAttr(bodyId)}\">" +
            "<v4:Trzba>$hlavickaElement$dataElement</v4:Trzba>" +
            "</soapenv:Body>"

    /** Kanonický `<ds:SignedInfo>` (InclusiveNamespaces jako ve vzorech FS). */
    internal fun signedInfo(bodyId: String, digestBase64: String): String =
        "<ds:SignedInfo xmlns:ds=\"$NS_DS\" xmlns:soapenv=\"$NS_SOAP\" xmlns:v4=\"$NS_V4\">" +
            "<ds:CanonicalizationMethod Algorithm=\"$ALG_EXC_C14N\">" +
            "<ec:InclusiveNamespaces xmlns:ec=\"$NS_EC\" PrefixList=\"soapenv v4\"></ec:InclusiveNamespaces>" +
            "</ds:CanonicalizationMethod>" +
            "<ds:SignatureMethod Algorithm=\"$ALG_RSA_SHA256\"></ds:SignatureMethod>" +
            "<ds:Reference URI=\"#${escapeAttr(bodyId)}\">" +
            "<ds:Transforms><ds:Transform Algorithm=\"$ALG_EXC_C14N\">" +
            "<ec:InclusiveNamespaces xmlns:ec=\"$NS_EC\" PrefixList=\"v4\"></ec:InclusiveNamespaces>" +
            "</ds:Transform></ds:Transforms>" +
            "<ds:DigestMethod Algorithm=\"$ALG_SHA256\"></ds:DigestMethod>" +
            "<ds:DigestValue>$digestBase64</ds:DigestValue>" +
            "</ds:Reference>" +
            "</ds:SignedInfo>"

    /** Kompletní SOAP obálka s WS-Security hlavičkou (bez Timestamp a WS-Addressing). */
    internal fun envelope(
        ids: MessageIds,
        certificateBase64: String,
        signedInfo: String,
        signatureBase64: String,
        body: String,
    ): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
            "<soapenv:Envelope xmlns:soapenv=\"$NS_SOAP\" xmlns:v4=\"$NS_V4\">" +
            "<soapenv:Header>" +
            "<wsse:Security xmlns:wsse=\"$NS_WSSE\" xmlns:wsu=\"$NS_WSU\">" +
            "<wsse:BinarySecurityToken EncodingType=\"$ENC_BASE64\" ValueType=\"$VT_X509V3\" " +
            "wsu:Id=\"${escapeAttr(ids.x509Id)}\">$certificateBase64</wsse:BinarySecurityToken>" +
            "<ds:Signature xmlns:ds=\"$NS_DS\" Id=\"${escapeAttr(ids.signatureId)}\">" +
            signedInfo +
            "<ds:SignatureValue>$signatureBase64</ds:SignatureValue>" +
            "<ds:KeyInfo Id=\"${escapeAttr(ids.keyInfoId)}\">" +
            "<wsse:SecurityTokenReference wsu:Id=\"${escapeAttr(ids.strId)}\">" +
            "<wsse:Reference URI=\"#${escapeAttr(ids.x509Id)}\" ValueType=\"$VT_X509V3\"/>" +
            "</wsse:SecurityTokenReference>" +
            "</ds:KeyInfo>" +
            "</ds:Signature>" +
            "</wsse:Security>" +
            "</soapenv:Header>" +
            body +
            "</soapenv:Envelope>"

    // ---------------------------------------------------------------- pomocné

    private fun v4Element(name: String, attributes: Map<String, String>): String {
        val attrs = attributes.entries
            .sortedBy { it.key }
            .joinToString(separator = "") { (k, v) -> " $k=\"${escapeAttr(v)}\"" }
        return "<v4:$name$attrs></v4:$name>"
    }

    /** Escapování hodnoty atributu podle c14n. */
    fun escapeAttr(value: String): String = buildString(value.length) {
        for (c in value) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '"' -> append("&quot;")
            '\t' -> append("&#x9;")
            '\n' -> append("&#xA;")
            '\r' -> append("&#xD;")
            else -> append(c)
        }
    }
}

/** Identifikátory prvků WS-Security; pro každou zprávu nové. */
data class MessageIds(
    val bodyId: String,
    val x509Id: String,
    val signatureId: String,
    val keyInfoId: String,
    val strId: String,
) {
    companion object {
        private const val HEX = "0123456789ABCDEF"

        private fun hex(bytes: Int): String = buildString(bytes * 2) {
            Random.nextBytes(bytes).forEach {
                val v = it.toInt() and 0xff
                append(HEX[v ushr 4]); append(HEX[v and 0x0f])
            }
        }

        fun random(): MessageIds = MessageIds(
            bodyId = "id-${hex(16)}",
            x509Id = "X509-${hex(16)}",
            signatureId = "SIG-${hex(16)}",
            keyInfoId = "KI-${hex(16)}",
            strId = "STR-${hex(16)}",
        )
    }
}
