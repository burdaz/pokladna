package cz.ok3nko.eet.api

/** Prostředí systému EET (docs/02-certifikaty-a-prostredi.md, kap. 1). */
enum class EetEnvironment(val endpoint: String) {
    PLAYGROUND("https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4"),
    PRODUKCE("https://trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4"),
}

/**
 * Výsledek jednoho pokusu o odeslání (docs/01, kap. 5 a 6; docs/18, kap. 2).
 *
 * Parser kontroluje jen to, co nezávisí na prostředí a na odeslané zprávě (formát POK,
 * `dat_prij`, kód chyby, strukturu). Shodu `uuid_zpravy`, `test` a `-ff` s prostředím
 * a kód 0 u ostré zprávy kontroluje `core` (docs/18, kap. 4).
 *
 * Všechny texty jsou očištěné (řídicí a bidi znaky) a zkrácené (docs/18, kap. 3.6).
 */
sealed interface EetResult {
    /** HTTP status; null jen tehdy, když nepřišla žádná HTTP odpověď (timeout, síť). */
    val httpStatus: Int?

    /** X-Global-Transaction-Id, očištěné, jen tisknutelné ASCII, max. 64 znaků. */
    val transactionId: String?

    /** Potvrzení: POK odpovídá EetValidation.POK, `dat_prij` je platné a věrohodné. UUID ani `test` proti prostředí parser nekontroluje. */
    data class Prijato(
        val pok: String,
        /** Surové `uuid_zpravy` z hlavičky (max. 64 znaků); porovná `core`. */
        val uuidZpravy: String?,
        /** `dat_prij` v sekundách od epochy, rok 2020–2099. */
        val datPrij: Long,
        /** Chybí = false. */
        val test: Boolean,
        /** Nejvýš 10 (XSD maxOccurs). */
        val varovani: List<Varovani>,
        /** Přišlo víc než 10 varování. */
        val varovaniZkracena: Boolean,
        override val httpStatus: Int,
        override val transactionId: String?,
        /**
         * Výsledek ověření podpisu odpovědi FS (docs/37 kap. 8.1). Hodnoty v [PodpisOdpovedi.Overen] jsou
         * z podepsaných bajtů; shodu s tímto `Prijato` porovná `core` (see what is signed, docs/37 R3).
         */
        val podpis: PodpisOdpovedi = PodpisOdpovedi.Neoveren(DuvodNeovereni.NEPROVEDENO, null),
    ) : EetResult

    /** Chyba 0 (ověřovací mód). Zda byla zpráva ověřovací, rozhodne `core`. */
    data class OverenoOk(
        val test: Boolean,
        val uuidZpravy: String?,
        val varovani: List<Varovani>,
        val varovaniZkracena: Boolean,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Chyba −1…−999 a 8: opakovat později. */
    data class DocasnaChyba(
        val kod: Int,
        /** Max. 300 znaků. */
        val text: String,
        /** V Chybě volitelné (ROZH 3.5.3). */
        val uuidZpravy: String?,
        val test: Boolean,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Chyba s kladným kódem kromě 8 (2, 3, 4, 6, 7, rezervované). Kód 4 rozliší `core` (R17). */
    data class Odmitnuto(
        val kod: Int,
        val text: String,
        val uuidZpravy: String?,
        val test: Boolean,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** SOAP Fault. Druh určí parser podle R28, dočasnost a odmítnutí rozhodne `core` (R20). */
    data class SoapFault(
        val druh: DruhFaultu,
        /** Surový, očištěný, max. 100 znaků; "" když chybí. */
        val faultcode: String,
        /** Očištěný, max. 300 znaků. */
        val faultstring: String,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Odpověď, která porušuje kontrakt, nebo selhání parseru. Tržba zůstává CEKA. */
    data class NeplatnaOdpoved(
        val duvod: DuvodNeplatnosti,
        /** Max. 64 znaků, jen tisknutelné ASCII; pro audit. */
        val surovyPok: String?,
        val uuidZpravy: String?,
        /** Technický popis bez obsahu těla, max. 200 znaků. */
        val popis: String,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Odpověď nelze přičíst službě EET: timeout, síť, 3xx, prázdné nebo příliš velké tělo, ne-XML či ne-SOAP. */
    data class Nedoruceno(
        val duvod: DuvodNedoruceni,
        /** Max. 200 znaků. */
        val popis: String,
        override val httpStatus: Int?,
        override val transactionId: String?,
    ) : EetResult
}

/** Druh SOAP Faultu podle R28 (lokální část `faultcode` před první tečkou, rozlišuje velikost písmen). */
enum class DruhFaultu { SERVER, CLIENT, NEROZPOZNANY }

enum class DuvodNeplatnosti { POK_NEPLATNY, DAT_PRIJ_NEPLATNY, STRUKTURA }

enum class DuvodNedoruceni { TIMEOUT, SIT, HTTP, REDIRECT, NENI_XML, TELO_PRILIS_VELKE }

/**
 * Výsledek ověření podpisu potvrzení FS (docs/37 kap. 4, 6, 8.1). Ověřuje se jen [EetResult.Prijato]; chyby
 * a Fault FS nepodepisuje (docs/37 P13, B-3).
 */
sealed interface PodpisOdpovedi {

    /**
     * Podpis, kotva I.CA a atributy certifikátu GFŘ v pořádku. [pok], [uuidZpravy], [datPrij] a [test] jsou
     * přečtené z kanonických bajtů podepsaného Body (docs/37 kap. 4.2 krok 7); `core` je porovná s
     * [EetResult.Prijato]. Vzniká jen ověřením v `eet` (konstruktor `internal`).
     *
     * [otiskCertifikatu] = SHA-256 DER certifikátu podpisu (malá hex); [cnZnamy] = false, když CN certifikátu
     * nepatří žádnému prostředí (přejmenování u FS potvrzování nezastaví, docs/37 kap. 6.4). [uuidZpravy] je
     * povinné: podepsané Body bez `uuid_zpravy` je `Neoveren(STRUKTURA)`.
     *
     * Rovnost podle hodnot (`Prijato` ze stejné odpovědi jsou si rovná); bez `copy` – nejde vyrobit mimo `eet`.
     */
    class Overen internal constructor(
        val pok: String,
        val uuidZpravy: String,
        val datPrij: Long,
        val test: Boolean,
        val otiskCertifikatu: String,
        val cnZnamy: Boolean,
    ) : PodpisOdpovedi {
        override fun equals(other: Any?): Boolean = other is Overen && pok == other.pok &&
            uuidZpravy == other.uuidZpravy && datPrij == other.datPrij && test == other.test &&
            otiskCertifikatu == other.otiskCertifikatu && cnZnamy == other.cnZnamy

        override fun hashCode(): Int = listOf(pok, uuidZpravy, datPrij, test, otiskCertifikatu, cnZnamy).hashCode()

        override fun toString(): String =
            "Overen(otisk=${otiskCertifikatu.take(OTISK_VE_VYPISU)}…, cnZnamy=$cnZnamy, test=$test)"
    }

    /**
     * Podpis platný, ale CN certifikátu patří druhému prostředí ([prostrediCertifikatu]) – `core` zablokuje
     * odesílání jako u příznaku `test` (docs/37 kap. 6.4, ke Z1). Hodnoty z podepsaných bajtů a rovnost jako u
     * [Overen].
     */
    class JineProstredi internal constructor(
        val prostrediCertifikatu: EetEnvironment,
        val pok: String,
        val uuidZpravy: String,
        val datPrij: Long,
        val test: Boolean,
    ) : PodpisOdpovedi {
        override fun equals(other: Any?): Boolean = other is JineProstredi &&
            prostrediCertifikatu == other.prostrediCertifikatu && pok == other.pok &&
            uuidZpravy == other.uuidZpravy && datPrij == other.datPrij && test == other.test

        override fun hashCode(): Int = listOf(prostrediCertifikatu, pok, uuidZpravy, datPrij, test).hashCode()

        override fun toString(): String = "JineProstredi($prostrediCertifikatu, test=$test)"
    }

    /** [detail]: očištěný, nejvýš 120 znaků (CN vydavatele, AKI, otisk nebo popis místa), bez obsahu těla. */
    data class Neoveren(val duvod: DuvodNeovereni, val detail: String?) : PodpisOdpovedi
}

private const val OTISK_VE_VYPISU = 16

/** Důvod neověření podpisu odpovědi (docs/37 kap. 4.2, 9). */
enum class DuvodNeovereni {
    /** Ověření neproběhlo (výchozí hodnota, parser bez prostředí). */
    NEPROVEDENO,

    /** Odpověď bez `Signature`. */
    CHYBI,
    VICE_PODPISU,

    /** Struktura mimo profil kroku 0 (obálka, Security, Signature, SignedInfo, Id, podepsané Odpoved). */
    STRUKTURA,
    ALGORITMUS,
    REFERENCE,

    /** Podepsaný podstrom mimo profil exc-c14n (komentář, PI, CDATA, `xml:*`). */
    C14N,
    DIGEST,
    KLIC_INFO,

    /** Podpis SignedInfo neplatný. */
    PODPIS,

    /** Certifikát podpisu: vadný DER, CA, keyUsage, klíč, neznámé kritické rozšíření. */
    CERTIFIKAT,

    /** Certifikát nevydala přibalená kotva I.CA (nebo je zakázaný). */
    VYDAVATEL,

    /** Kotva nebo certifikát neplatí k `dat_prij`. */
    PLATNOST,

    /** O, organizationIdentifier nebo OID politiky neodpovídá GFŘ. */
    SUBJEKT,

    /** Pojistka: výjimka ověření; testy ji zakazují. */
    INTERNI,
}

/** Varování (propustná chyba); neplatný `kod_varov` = 0, text max. 300 znaků. */
data class Varovani(val kod: Int, val text: String)
