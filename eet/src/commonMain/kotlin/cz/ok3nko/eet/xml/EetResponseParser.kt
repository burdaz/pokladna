package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.Varovani

/**
 * Převod odpovědi společného technického zařízení na [EetResult]
 * (Popis rozhraní v1.2, kap. 3.4 a 3.5).
 *
 * TODO: ověřování podpisu potvrzení (certifikát GFŘ vydaný I.CA) – docs/02, kap. 1.1.
 */
object EetResponseParser {

    fun parse(status: Int, body: String?, transactionId: String?): EetResult {
        if (body.isNullOrBlank()) return EetResult.Nedoruceno("HTTP $status bez těla odpovědi")

        val root = try {
            MiniXml.parse(body)
        } catch (e: XmlParseException) {
            return EetResult.Nedoruceno("HTTP $status, odpověď není XML: ${e.message}")
        }

        val odpoved = root.first("Odpoved")
        if (odpoved == null) {
            val fault = root.first("Fault")
            if (fault != null) {
                val text = fault.first("faultstring")?.text?.trim().orEmpty().ifEmpty { "SOAP Fault" }
                return EetResult.Odmitnuto(kod = null, text = text, transactionId = transactionId)
            }
            return EetResult.Nedoruceno("HTTP $status, odpověď neobsahuje <Odpoved>")
        }

        val hlavicka = odpoved.first("Hlavicka")
        val varovani = odpoved.descendants("Varovani").map {
            Varovani(kod = it.attr("kod_varov")?.toIntOrNull() ?: 0, text = it.text.trim())
        }

        odpoved.first("Potvrzeni")?.let { p ->
            return EetResult.Prijato(
                pok = p.attr("pok").orEmpty(),
                datPrij = hlavicka?.attr("dat_prij"),
                test = p.attr("test").toBool(),
                varovani = varovani,
                transactionId = transactionId,
            )
        }

        odpoved.first("Chyba")?.let { ch ->
            val kod = ch.attr("kod")?.toIntOrNull()
                ?: return EetResult.Odmitnuto(null, "Chybová odpověď bez kódu", transactionId)
            val text = ch.text.trim()
            return when {
                kod == 0 -> EetResult.OverenoOk(ch.attr("test").toBool(), varovani, transactionId)
                kod < 0 || kod == 8 -> EetResult.DocasnaChyba(kod, text, transactionId)
                else -> EetResult.Odmitnuto(kod, text, transactionId)
            }
        }

        return EetResult.Nedoruceno("HTTP $status, <Odpoved> bez potvrzení i chyby")
    }

    private fun String?.toBool(): Boolean = this == "true" || this == "1"
}
