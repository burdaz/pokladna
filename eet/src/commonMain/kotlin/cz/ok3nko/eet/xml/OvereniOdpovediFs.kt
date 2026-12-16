package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.certifikat.DerCteni
import cz.ok3nko.eet.certifikat.KontrolaCertifikatuFs
import cz.ok3nko.eet.certifikat.KotvyFs
import cz.ok3nko.eet.certifikat.MAX_DER_CA_B
import cz.ok3nko.eet.certifikat.VysledekCertifikatuFs
import cz.ok3nko.eet.certifikat.VysledekDer
import cz.ok3nko.eet.crypto.OvereniPodpisuRsa
import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64

/**
 * Ověření XML podpisu potvrzení FS (docs/37 kap. 4): `Signature` nad `soapenv:Body`, exc-c14n, RSA-SHA256,
 * certifikát z `wsse:BinarySecurityToken` proti kotvě I.CA ([KontrolaCertifikatuFs]) k podepsanému `dat_prij`.
 *
 * Profil je **úzký záměrně** (krok 0, docs/37 kap. 3, P1–P10): co skutečná odpověď PG nemá, se odmítne
 * (`InclusiveNamespaces`, `X509Data`, Timestamp, další `Reference`, `Object`, komentáře, CDATA, PI, další `Id`).
 *
 * Odpověď se parsuje jednou ve věrném režimu ([MiniXml.parse] `verny = true`); prvky se hledají podle
 * (URI NS, lokální jméno) a identity instance, atributy jen přes [XmlElement.atribut]. Hodnoty pro
 * [PodpisOdpovedi.Overen] se čtou z **kanonických bajtů ověřeného Body** (see what is signed, bz D1).
 *
 * Obrana proti XSW (docs/37 kap. 4.3): právě jedno `soapenv:Body` v dokumentu jako dítě `Envelope`, reference
 * i `wsu:Id` jednoznačné a cílem je tatáž instance; přesná struktura `Security`/`Signature`/`SignedInfo`/`KeyInfo`.
 *
 * [over] nikdy nevyhodí: každá výjimka → `Neoveren(INTERNI)`. Volá se po HTTP výměně, mimo mezní dobu.
 */
internal object OvereniOdpovediFs {

    private const val DELKA_DIGESTU = 32
    private val ID_REFERENCE = Regex("#[A-Za-z_][A-Za-z0-9._-]*")
    private val JMENA_ID = setOf("Id", "ID", "id")

    /** Odmítnutí s důvodem; jen řízení toku uvnitř [over], ven se nedostane. */
    private class Odmitnuti(val duvod: DuvodNeovereni, val detail: String?) : Exception()

    private fun odmitni(duvod: DuvodNeovereni, detail: String? = null): Nothing = throw Odmitnuti(duvod, detail)

    /**
     * @param kotvy null = [KotvyFs.VYCHOZI]; vyhodnotí se až uvnitř (nenačtená vestavěná kotva = chyba programu →
     *   `Neoveren(INTERNI)`, ne výjimka ven).
     */
    fun over(text: String, prostredi: EetEnvironment, kotvy: KotvyFs? = null): PodpisOdpovedi = try {
        overInner(text, prostredi, kotvy ?: KotvyFs.VYCHOZI)
    } catch (e: Odmitnuti) {
        PodpisOdpovedi.Neoveren(e.duvod, e.detail)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // pojistka: chyba vlastního kódu nesmí vyletět ven (parser odpovědi nikdy nehází); testy INTERNI zakazují
        PodpisOdpovedi.Neoveren(DuvodNeovereni.INTERNI, Ocisteni.text(e::class.simpleName ?: "?", MAX_DETAIL))
    }

    private const val MAX_DETAIL = KontrolaCertifikatuFs.MAX_DETAIL

    @Suppress("CyclomaticComplexMethod", "LongMethod") // kroky 1–9 docs/37 kap. 4.2 v pořadí
    private fun overInner(text: String, prostredi: EetEnvironment, kotvy: KotvyFs): PodpisOdpovedi {
        // 1 věrný strom, obálka
        val koren = try {
            MiniXml.parse(text, verny = true)
        } catch (@Suppress("SwallowedException") e: XmlParseException) {
            // zpráva výjimky nese jen kategorii a pozici; do detailu nejde nic z těla
            odmitni(DuvodNeovereni.STRUKTURA, "věrný parser")
        }
        if (!koren.je(EetXml.NS_SOAP, "Envelope")) odmitni(DuvodNeovereni.STRUKTURA, "kořen není soap:Envelope")
        val vsechny = vsechnyPrvky(koren)
        presneAtributy(koren, DuvodNeovereni.STRUKTURA)
        val (header, body) = presneDeti(koren, DuvodNeovereni.STRUKTURA, S_HEADER, S_BODY)
        if (vsechny.count { it.je(EetXml.NS_SOAP, "Body") } != 1) odmitni(DuvodNeovereni.STRUKTURA, "více soap:Body")

        // 2 podpis a token
        val podpisy = vsechny.filter { it.localName == "Signature" }
        if (podpisy.isEmpty()) odmitni(DuvodNeovereni.CHYBI)
        if (podpisy.size > 1) odmitni(DuvodNeovereni.VICE_PODPISU)
        presneAtributy(header, DuvodNeovereni.STRUKTURA)
        val (security) = presneDeti(header, DuvodNeovereni.STRUKTURA, WSSE_SECURITY)
        if (security.atributyQ.any { !(it.namespaceUri == EetXml.NS_SOAP && it.localName == "mustUnderstand") }) {
            odmitni(DuvodNeovereni.STRUKTURA, "atribut wsse:Security")
        }
        val (token, signature) = presneDeti(security, DuvodNeovereni.STRUKTURA, WSSE_BST, DS_SIGNATURE)
        if (signature !== podpisy[0]) odmitni(DuvodNeovereni.STRUKTURA, "Signature mimo wsse:Security")
        presneAtributy(signature, DuvodNeovereni.STRUKTURA)
        val (signedInfo, signatureValue, keyInfo) =
            presneDeti(signature, DuvodNeovereni.STRUKTURA, DS_SIGNED_INFO, DS_SIGNATURE_VALUE, DS_KEY_INFO)

        // 3 SignedInfo
        presneAtributy(signedInfo, DuvodNeovereni.STRUKTURA)
        val (c14n, metoda, reference) =
            presneDeti(signedInfo, DuvodNeovereni.STRUKTURA, DS_C14N, DS_SIGNATURE_METHOD, DS_REFERENCE)
        algoritmus(c14n, EetXml.ALG_EXC_C14N)
        algoritmus(metoda, EetXml.ALG_RSA_SHA256)
        presneAtributy(reference, DuvodNeovereni.REFERENCE, null to "URI")
        val uri = reference.atribut(null, "URI")!!
        if (!ID_REFERENCE.matches(uri)) odmitni(DuvodNeovereni.REFERENCE, "URI reference")
        val (transforms, digestMethod, digestValue) =
            presneDeti(reference, DuvodNeovereni.STRUKTURA, DS_TRANSFORMS, DS_DIGEST_METHOD, DS_DIGEST_VALUE)
        presneAtributy(transforms, DuvodNeovereni.ALGORITMUS)
        val (transform) = presneDeti(transforms, DuvodNeovereni.ALGORITMUS, DS_TRANSFORM)
        algoritmus(transform, EetXml.ALG_EXC_C14N)
        algoritmus(digestMethod, EetXml.ALG_SHA256)
        val digest = hodnota(digestValue, DuvodNeovereni.REFERENCE)
        if (digest.size != DELKA_DIGESTU) odmitni(DuvodNeovereni.REFERENCE, "DigestValue")

        // 4 Id: jen wsu:Id, hodnoty unikátní, reference trefí tutéž instanci Body
        val ids = HashMap<String, XmlElement>()
        for (e in vsechny) {
            for (a in e.atributyQ) {
                val wsuId = a.namespaceUri == EetXml.NS_WSU && a.localName == "Id"
                if (!wsuId && a.localName in JMENA_ID) odmitni(DuvodNeovereni.STRUKTURA, "jiné Id než wsu:Id")
                if (wsuId && ids.put(a.value, e) != null) odmitni(DuvodNeovereni.REFERENCE, "duplicitní wsu:Id")
            }
        }
        if (ids[uri.substring(1)] !== body) odmitni(DuvodNeovereni.REFERENCE, "reference nevede na soap:Body")
        presneAtributy(body, DuvodNeovereni.STRUKTURA, EetXml.NS_WSU to "Id")

        // 5 digest
        val kanonickeBody = ExcC14n.kanonizuj(body) ?: odmitni(DuvodNeovereni.C14N, "Body")
        if (!Sha256.digest(kanonickeBody).contentEquals(digest)) odmitni(DuvodNeovereni.DIGEST)

        // 6 KeyInfo → BinarySecurityToken z kroku 2
        presneAtributy(keyInfo, DuvodNeovereni.KLIC_INFO)
        val (str) = presneDeti(keyInfo, DuvodNeovereni.KLIC_INFO, WSSE_STR)
        presneAtributy(str, DuvodNeovereni.KLIC_INFO)
        val (strRef) = presneDeti(str, DuvodNeovereni.KLIC_INFO, WSSE_REFERENCE)
        presneAtributy(strRef, DuvodNeovereni.KLIC_INFO, null to "URI", null to "ValueType")
        bezDeti(strRef, DuvodNeovereni.KLIC_INFO)
        val tokenUri = strRef.atribut(null, "URI")!!
        val tokenOk = ID_REFERENCE.matches(tokenUri) && ids[tokenUri.substring(1)] === token &&
            strRef.atribut(null, "ValueType") == EetXml.VT_X509V3
        if (!tokenOk) odmitni(DuvodNeovereni.KLIC_INFO, "SecurityTokenReference")
        presneAtributy(
            token,
            DuvodNeovereni.KLIC_INFO,
            EetXml.NS_WSU to "Id",
            null to "EncodingType",
            null to "ValueType",
        )
        if (token.atribut(null, "EncodingType") != EetXml.ENC_BASE64 ||
            token.atribut(null, "ValueType") != EetXml.VT_X509V3
        ) {
            odmitni(DuvodNeovereni.KLIC_INFO, "BinarySecurityToken")
        }
        val der = hodnota(token, DuvodNeovereni.KLIC_INFO)
        if (der.isEmpty() || der.size > MAX_DER_CA_B) odmitni(DuvodNeovereni.KLIC_INFO, "velikost certifikátu")
        val derChyba = DerCteni.certifikat(der, MAX_DER_CA_B) as? VysledekDer.Chyba
        if (derChyba != null) odmitni(DuvodNeovereni.CERTIFIKAT, "DER ${derChyba.duvod}")

        // 7 podpis SignedInfo; hodnoty z kanonických bajtů Body (see what is signed)
        val kanonickeSi = ExcC14n.kanonizuj(signedInfo) ?: odmitni(DuvodNeovereni.C14N, "SignedInfo")
        presneAtributy(signatureValue, DuvodNeovereni.STRUKTURA)
        val podpis = hodnota(signatureValue, DuvodNeovereni.PODPIS)
        if (!OvereniPodpisuRsa.over(der, kanonickeSi, podpis)) odmitni(DuvodNeovereni.PODPIS)
        val o = EetResponseParser.prijatoZKanonickehoBody(kanonickeBody)
            ?: odmitni(DuvodNeovereni.STRUKTURA, "podepsané Body není platné potvrzení")
        val uuid = o.uuidZpravy ?: odmitni(DuvodNeovereni.STRUKTURA, "podepsané Body bez uuid_zpravy")

        // 8 certifikát k dat_prij, prostředí podle CN
        return when (val c = KontrolaCertifikatuFs.over(der, o.datPrij, kotvy)) {
            is VysledekCertifikatuFs.Chyba -> PodpisOdpovedi.Neoveren(c.duvod, c.detail)

            is VysledekCertifikatuFs.Ok -> if (c.prostredi != null && c.prostredi != prostredi) {
                PodpisOdpovedi.JineProstredi(c.prostredi, o.pok, uuid, o.datPrij, o.test)
            } else {
                // 9
                PodpisOdpovedi.Overen(o.pok, uuid, o.datPrij, o.test, c.otisk, cnZnamy = c.prostredi != null)
            }
        }
    }

    // ------------------------------------------------------------------ pomocné

    private class Jmeno(val ns: String, val local: String)

    private val S_HEADER = Jmeno(EetXml.NS_SOAP, "Header")
    private val S_BODY = Jmeno(EetXml.NS_SOAP, "Body")
    private val WSSE_SECURITY = Jmeno(EetXml.NS_WSSE, "Security")
    private val WSSE_BST = Jmeno(EetXml.NS_WSSE, "BinarySecurityToken")
    private val WSSE_STR = Jmeno(EetXml.NS_WSSE, "SecurityTokenReference")
    private val WSSE_REFERENCE = Jmeno(EetXml.NS_WSSE, "Reference")
    private val DS_SIGNATURE = Jmeno(EetXml.NS_DS, "Signature")
    private val DS_SIGNED_INFO = Jmeno(EetXml.NS_DS, "SignedInfo")
    private val DS_SIGNATURE_VALUE = Jmeno(EetXml.NS_DS, "SignatureValue")
    private val DS_KEY_INFO = Jmeno(EetXml.NS_DS, "KeyInfo")
    private val DS_C14N = Jmeno(EetXml.NS_DS, "CanonicalizationMethod")
    private val DS_SIGNATURE_METHOD = Jmeno(EetXml.NS_DS, "SignatureMethod")
    private val DS_REFERENCE = Jmeno(EetXml.NS_DS, "Reference")
    private val DS_TRANSFORMS = Jmeno(EetXml.NS_DS, "Transforms")
    private val DS_TRANSFORM = Jmeno(EetXml.NS_DS, "Transform")
    private val DS_DIGEST_METHOD = Jmeno(EetXml.NS_DS, "DigestMethod")
    private val DS_DIGEST_VALUE = Jmeno(EetXml.NS_DS, "DigestValue")

    private fun XmlElement.je(ns: String, local: String): Boolean = namespaceUri == ns && localName == local

    /** Všechny prvky dokumentu v pořadí (bez rekurze). */
    private fun vsechnyPrvky(koren: XmlElement): List<XmlElement> {
        val out = ArrayList<XmlElement>()
        val zasobnik = ArrayList<XmlElement>()
        zasobnik.add(koren)
        while (zasobnik.isNotEmpty()) {
            val e = zasobnik.removeAt(zasobnik.lastIndex)
            out += e
            for (k in e.children.indices.reversed()) zasobnik.add(e.children[k])
        }
        return out
    }

    /** Text uzlu jen z bílých znaků XML a bez komentáře, PI či CDATA. */
    private fun jenBileTexty(e: XmlElement): Boolean =
        !e.mimoProfil && e.uzly.all { it !is Uzel.Text || it.text.all { c -> c in BILE } }

    /** Děti [e] přesně [jmena] v tomto pořadí, mezi nimi jen bílé texty; jinak [duvod]. */
    private fun presneDeti(e: XmlElement, duvod: DuvodNeovereni, vararg jmena: Jmeno): List<XmlElement> {
        val d = e.children
        val ok = d.size == jmena.size && d.indices.all { d[it].je(jmena[it].ns, jmena[it].local) } && jenBileTexty(e)
        if (!ok) odmitni(duvod, "děti ${e.localName}")
        return d
    }

    /** Atributy [e] přesně [jmena] (URI NS, lokální jméno), v libovolném pořadí; jinak [duvod]. */
    private fun presneAtributy(e: XmlElement, duvod: DuvodNeovereni, vararg jmena: Pair<String?, String>) {
        val ok = e.atributyQ.size == jmena.size && jmena.all { (ns, local) -> e.atribut(ns, local) != null }
        if (!ok) odmitni(duvod, "atributy ${e.localName}")
    }

    private fun bezDeti(e: XmlElement, duvod: DuvodNeovereni) {
        if (e.children.isNotEmpty() || !jenBileTexty(e)) odmitni(duvod, "obsah ${e.localName}")
    }

    /** Prvek metody: jen atribut `Algorithm` = [alg], bez dětí (ani `InclusiveNamespaces`); jinak ALGORITMUS. */
    private fun algoritmus(e: XmlElement, alg: String) {
        presneAtributy(e, DuvodNeovereni.ALGORITMUS, null to "Algorithm")
        bezDeti(e, DuvodNeovereni.ALGORITMUS)
        if (e.atribut(null, "Algorithm") != alg) odmitni(DuvodNeovereni.ALGORITMUS, e.localName)
    }

    /**
     * Base64 obsah prvku bez dětí (DigestValue, SignatureValue, BinarySecurityToken): bílé znaky XML se odstraní,
     * zbytek musí být kanonický Base64 RFC 4648 s paddingem; jinak [duvod].
     */
    private fun hodnota(e: XmlElement, duvod: DuvodNeovereni): ByteArray {
        if (e.children.isNotEmpty() || e.mimoProfil) odmitni(duvod, "obsah ${e.localName}")
        val b64 = e.text.filterNot { it in BILE }
        val bajty = try {
            Base64.decode(b64)
        } catch (@Suppress("SwallowedException") _: IllegalArgumentException) {
            odmitni(duvod, "Base64 ${e.localName}")
        }
        if (Base64.encode(bajty) != b64) odmitni(duvod, "Base64 ${e.localName}")
        return bajty
    }

    /** Bílé znaky XML (S). */
    private const val BILE = " \t\r\n"
}
