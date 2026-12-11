package cz.ok3nko.eet.api

/** Prostředí systému EET (docs/02-certifikaty-a-prostredi.md, kap. 1). */
enum class EetEnvironment(val endpoint: String) {
    PLAYGROUND("https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4"),
    PRODUKCE("https://trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4"),
}

/** Výsledek jednoho pokusu o odeslání (docs/01, kap. 5 a 6). */
sealed interface EetResult {
    /** Potvrzení s POK; varování (propustné chyby) nebrání přijetí. */
    data class Prijato(
        val pok: String,
        val datPrij: String?,
        val test: Boolean,
        val varovani: List<Varovani>,
        val transactionId: String?,
    ) : EetResult

    /** Ověřovací mód: chyba 0 = zpráva by byla přijata. */
    data class OverenoOk(
        val test: Boolean,
        val varovani: List<Varovani>,
        val transactionId: String?,
    ) : EetResult

    /** Chyba −1, 8 (a rezervované záporné kódy): opakovat později. */
    data class DocasnaChyba(val kod: Int, val text: String, val transactionId: String?) : EetResult

    /** Kritická chyba (2, 3, 4, 6, 7, SOAP Fault): opakování stejných dat nepomůže. */
    data class Odmitnuto(val kod: Int?, val text: String, val transactionId: String?) : EetResult

    /** Timeout, výpadek sítě, HTTP chyba bez odpovědi EET: stav neznámý, tržba zůstává ve frontě. */
    data class Nedoruceno(val reason: String) : EetResult
}

data class Varovani(val kod: Int, val text: String)
