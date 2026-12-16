package cz.ok3nko.pokladna.core.overeni

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.OdeslaniVysledek

/** Výsledek pro volajícího, hodnota `V` auditu `OVERENI_SPOJENI` a kód (jen pokud ho trigger vyžaduje). */
internal class Verdikt(val vysledek: VysledekOvereniSpojeni, val audit: String, val kod: Int? = null)

/**
 * Vyhodnocení odpovědi na ověřovací zprávu. Pořadí jako `Klasifikace` fronty (F11): UUID, prostředí (`test`), kód.
 * Potvrzení (`Prijato`) není odpověď na ověřovací zprávu → neplatná odpověď (POK se nikam nekopíruje); chyba 0 bez
 * UUID také (úspěch vyžaduje shodné UUID).
 *
 * Mapování do auditu (`udalost_overeni_spojeni` vynucuje `kod` u `ODMITNUTO`/`DOCASNA_CHYBA`, Fault ho nemá):
 * SOAP Fault `Server` → `NEDORUCENO`, `Client`/nerozpoznaný → `NEPLATNA_ODPOVED`. Volajícímu se vrací věrně
 * (`DocasnaChyba(null)`, `Odmitnuto(null)`); audit je tedy hrubší než výsledek.
 */
internal object VyhodnoceniOvereni {
    private const val KOD_8 = 8
    private const val MIN_DOCASNY = -999
    private const val MAX_KOD = 999

    fun vyhodnot(o: OdeslaniVysledek, uuidOdeslany: String, prostredi: EetEnvironment): Verdikt {
        val r = o.result
        val ocekavanyTest = prostredi == EetEnvironment.PLAYGROUND
        if (cizeUuid(r, uuidOdeslany) || (r is EetResult.OverenoOk && r.uuidZpravy == null)) return neplatna()
        return when (r) {
            is EetResult.OverenoOk -> overenoOk(r, o, prostredi, ocekavanyTest)
            is EetResult.DocasnaChyba -> docasna(r, ocekavanyTest)
            is EetResult.Odmitnuto -> odmitnuto(r, ocekavanyTest)
            is EetResult.SoapFault -> fault(r)
            is EetResult.Nedoruceno -> Verdikt(VysledekOvereniSpojeni.Nedoruceno(r.duvod), "NEDORUCENO")
            is EetResult.Prijato, is EetResult.NeplatnaOdpoved -> neplatna()
        }
    }

    private fun neplatna() = Verdikt(VysledekOvereniSpojeni.NeplatnaOdpoved, "NEPLATNA_ODPOVED")

    private fun prostrediNesedi() = Verdikt(VysledekOvereniSpojeni.ProstrediNesedi, "PROSTREDI")

    private fun overenoOk(
        r: EetResult.OverenoOk,
        o: OdeslaniVysledek,
        prostredi: EetEnvironment,
        ocekavanyTest: Boolean,
    ): Verdikt = if (r.test != ocekavanyTest) {
        prostrediNesedi()
    } else {
        Verdikt(VysledekOvereniSpojeni.Ok(prostredi, r.varovani.map { it.kod }, o.durationMillis), "OK", 0)
    }

    private fun docasna(r: EetResult.DocasnaChyba, ocekavanyTest: Boolean): Verdikt = when {
        r.test != ocekavanyTest -> prostrediNesedi()

        r.kod == KOD_8 || r.kod in MIN_DOCASNY..-1 ->
            Verdikt(VysledekOvereniSpojeni.DocasnaChyba(r.kod), "DOCASNA_CHYBA", r.kod)

        else -> neplatna()
    }

    private fun odmitnuto(r: EetResult.Odmitnuto, ocekavanyTest: Boolean): Verdikt = when {
        r.test != ocekavanyTest -> prostrediNesedi()

        r.kod in 1..MAX_KOD && r.kod != KOD_8 ->
            Verdikt(VysledekOvereniSpojeni.Odmitnuto(r.kod), "ODMITNUTO", r.kod)

        else -> neplatna()
    }

    /** Fault nemá kód, který trigger u `ODMITNUTO`/`DOCASNA_CHYBA` vyžaduje: `NEDORUCENO`/`NEPLATNA_ODPOVED`. */
    private fun fault(r: EetResult.SoapFault): Verdikt = if (r.druh == DruhFaultu.SERVER) {
        Verdikt(VysledekOvereniSpojeni.DocasnaChyba(null), "NEDORUCENO")
    } else {
        Verdikt(VysledekOvereniSpojeni.Odmitnuto(null), "NEPLATNA_ODPOVED")
    }

    /** Uvedené jiné UUID (bez ohledu na velikost písmen) = odpověď jiné zprávy. */
    private fun cizeUuid(r: EetResult, uuidOdeslany: String): Boolean {
        val prijate = when (r) {
            is EetResult.Prijato -> r.uuidZpravy
            is EetResult.OverenoOk -> r.uuidZpravy
            is EetResult.DocasnaChyba -> r.uuidZpravy
            is EetResult.Odmitnuto -> r.uuidZpravy
            is EetResult.NeplatnaOdpoved -> r.uuidZpravy
            is EetResult.SoapFault, is EetResult.Nedoruceno -> null
        }
        return prijate != null && !prijate.equals(uuidOdeslany, ignoreCase = true)
    }
}
