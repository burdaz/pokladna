package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.HashRsa
import cz.ok3nko.eet.crypto.OvereniPodpisuRsa
import cz.ok3nko.eet.xml.Ocisteni

/** Výsledek [KontrolaCertifikatuFs.over]. */
internal sealed interface VysledekCertifikatuFs {
    /** Certifikát v pořádku; [prostredi] podle CN, null = neznámé CN (docs/37 kap. 6.4). */
    class Ok(val prostredi: EetEnvironment?, val otisk: String) : VysledekCertifikatuFs

    /** [detail] očištěný, nejvýš [KontrolaCertifikatuFs.MAX_DETAIL] znaků, bez obsahu těla odpovědi. */
    class Chyba(val duvod: DuvodNeovereni, val detail: String?) : VysledekCertifikatuFs
}

/**
 * Kontrola certifikátu podpisu odpovědi FS (docs/37 kap. 6.2–6.5) k času [over] `cas` = ověřené `dat_prij`:
 *
 * 1. DER (strukturálně, [DerCteni], limit [MAX_DER_CA_B]) → `CERTIFIKAT`;
 * 2. zakázaný otisk, vydavatel = subjekt kotvy (DER) a AKI = SKI kotvy, algoritmus sha256/384/512WithRSAEncryption
 *    (parametry NULL nebo chybí; PSS ne; vnější = vnitřní hlídá parser), podpis `tbsCertificate` klíčem kotvy
 *    → `VYDAVATEL`; z kotev se shodným subjektem a SKI se použije první, jejíž klíč podpis ověří a která platí;
 * 3. kotva i certifikát platí k [cas], obě meze včetně (R8) → `PLATNOST`;
 * 4. ne CA, keyUsage s digitalSignature (jiné bity nevadí), RSA 2048–4096, bez neznámých kritických rozšíření
 *    → `CERTIFIKAT`;
 * 5. O = „Generální finanční ředitelství“, organizationIdentifier = NTRCZ-72080043 (každý právě 1×, přesně),
 *    OID politiky [OID_POLITIKY_GFR], bez givenName/surname/pseudonym → `SUBJEKT`;
 * 6. CN: přesně CN prostředí → [VysledekCertifikatuFs.Ok.prostredi], jinak null (neznámé).
 *
 * Revokace se nekontroluje (R7), nouzově [KotvyFs.zakazaneOtisky].
 */
internal object KontrolaCertifikatuFs {

    const val O_GFR = "Generální finanční ředitelství"
    const val ORG_ID_GFR = "NTRCZ-72080043"
    const val OID_POLITIKY_GFR = "1.3.6.1.4.1.23624.10.1.71.1.1"
    const val CN_PLAYGROUND = "NEOSTRE - playground prostredi EET"
    const val CN_PRODUKCE = "Spolecne technicke zarizeni spravce dane EET"

    const val MAX_DETAIL = 120

    private const val OID_O = "2.5.4.10"
    private const val OID_ORG_ID = "2.5.4.97"
    private const val OTISK_V_DETAILU = 16

    /** givenName, surname, pseudonym. */
    private val OID_OSOBA = listOf("2.5.4.42", "2.5.4.4", "2.5.4.65")

    private val HASH_PODPISU = mapOf(
        "1.2.840.113549.1.1.11" to HashRsa.SHA256,
        "1.2.840.113549.1.1.12" to HashRsa.SHA384,
        "1.2.840.113549.1.1.13" to HashRsa.SHA512,
    )

    fun over(der: ByteArray, cas: Long, kotvy: KotvyFs): VysledekCertifikatuFs {
        val r = DerCteni.certifikat(der, MAX_DER_CA_B)
        if (r !is VysledekDer.Ok) return chyba(DuvodNeovereni.CERTIFIKAT, "DER ${(r as VysledekDer.Chyba).duvod}")
        val leaf = r.udaje
        val kratky = "otisk ${leaf.otiskSha256.take(OTISK_V_DETAILU)}"
        // všechny kotvy se shodným subjektem a AKI = SKI (např. obnovená kotva se stejným klíčem); vybere se první,
        // jejíž klíč podpis ověří a která platí k [cas] (ke D3)
        val kandidati = kotvy.kotvy.filter { k ->
            val aki = leaf.akiSurove
            leaf.vydavatel.derSurove.contentEquals(k.subjekt.derSurove) && aki != null && aki.contentEquals(k.skiSurove)
        }
        val podepsane = kandidati.filter { podepsanoKotvou(leaf, it) }
        val kotva = podepsane.firstOrNull { cas in it.platnyOd..it.platnyDo }
        val chyba = when {
            leaf.otiskSha256 in kotvy.zakazaneOtisky -> chyba(DuvodNeovereni.VYDAVATEL, "zakázaný $kratky")

            kandidati.isEmpty() -> chyba(DuvodNeovereni.VYDAVATEL, popisVydavatele(leaf))

            podepsane.isEmpty() ->
                chyba(DuvodNeovereni.VYDAVATEL, "podpis vydavatelem neplatný, ${popisVydavatele(leaf)}")

            kotva == null -> chyba(DuvodNeovereni.PLATNOST, "kotva neplatí k dat_prij")

            cas !in leaf.platnyOd..leaf.platnyDo -> chyba(DuvodNeovereni.PLATNOST, "$kratky neplatí k dat_prij")

            else -> chybaLeaf(leaf, kratky) ?: chybaSubjektu(leaf, kratky)
        }
        return chyba ?: VysledekCertifikatuFs.Ok(prostrediPodleCn(leaf.subjekt.cn), leaf.otiskSha256)
    }

    /** Krok 4: ne CA, keyUsage s digitalSignature, RSA 2048–4096, bez neznámých kritických rozšíření. */
    private fun chybaLeaf(leaf: X509Udaje, kratky: String): VysledekCertifikatuFs.Chyba? {
        val bitu = leaf.rsaBitu
        val ku = leaf.keyUsage
        val rsa = leaf.algoritmusKlice == X509Udaje.OID_RSA && bitu != null &&
            bitu in KontrolaLeaf.MIN_RSA_BITU..KontrolaLeaf.MAX_RSA_BITU
        val proc = when {
            leaf.jeCa == true -> "je CA"
            ku == null || KeyUsage.DIGITAL_SIGNATURE !in ku -> "bez digitalSignature"
            !rsa -> "klíč není RSA 2048–4096"
            leaf.kritickaNeznama.isNotEmpty() -> "neznámé kritické rozšíření"
            else -> null
        }
        return proc?.let { p -> chyba(DuvodNeovereni.CERTIFIKAT, "$kratky $p") }
    }

    /**
     * Krok 5: O, organizationIdentifier (každý právě 1×, přesně), OID politiky GFŘ a subjekt bez atributů fyzické
     * osoby (givenName, surname, pseudonym – certifikát zaměstnance GFŘ od téže CA, bz N2).
     */
    private fun chybaSubjektu(leaf: X509Udaje, kratky: String): VysledekCertifikatuFs.Chyba? {
        val proc = when {
            leaf.subjekt.atribut(OID_O) != O_GFR -> "O"
            leaf.subjekt.atribut(OID_ORG_ID) != ORG_ID_GFR -> "organizationIdentifier"
            OID_POLITIKY_GFR !in leaf.politiky -> "bez OID politiky GFŘ"
            OID_OSOBA.any { leaf.subjekt.obsahuje(it) } -> "atribut fyzické osoby"
            else -> null
        }
        return proc?.let { p -> chyba(DuvodNeovereni.SUBJEKT, "$kratky $p") }
    }

    /** CN přesně rovný CN prostředí; jinak null (neznámé, docs/37 kap. 6.4). */
    fun prostrediPodleCn(cn: String?): EetEnvironment? = when (cn) {
        CN_PLAYGROUND -> EetEnvironment.PLAYGROUND
        CN_PRODUKCE -> EetEnvironment.PRODUKCE
        else -> null
    }

    /** Podpis `tbsCertificate` klíčem kotvy (RSA PKCS#1 v1.5, SHA-256/384/512; parametry NULL nebo chybí). */
    private fun podepsanoKotvou(leaf: X509Udaje, kotva: X509Udaje): Boolean {
        val p = leaf.podpisVydavatele
        val hash = HASH_PODPISU[p.algoritmus]
        val klic = kotva.rsaSurovy
        val parametry = p.parametry == -1 || p.parametry == DerTag.NULL
        return hash != null && klic != null && parametry &&
            OvereniPodpisuRsa.overKlicem(hash, kotva.spkiSurove, klic.pkcs1, p.tbs, p.hodnota)
    }

    /** CN vydavatele a AKI (diagnostika, docs/37 kap. 6.6, bz N7: očištěné). */
    private fun popisVydavatele(leaf: X509Udaje): String {
        val aki = leaf.akiSurove?.naHex()?.take(OTISK_V_DETAILU) ?: "–"
        return "vydavatel ${leaf.vydavatel.cn ?: "?"}, AKI $aki"
    }

    private fun chyba(duvod: DuvodNeovereni, detail: String) =
        VysledekCertifikatuFs.Chyba(duvod, Ocisteni.text(detail, MAX_DETAIL))
}
