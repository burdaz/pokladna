package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.OdeslaniVysledek

/**
 * Zdroj ověření podpisu odpovědi FS (docs/28 kap. 10.3, bz 1): jediný zdroj hodnoty `podpisOveren` (Z18).
 * PR 6: [VYCHOZI] vrací vždy `null` (fail-closed); fáze 5 dodá skutečný zdroj přes [zdrojOvereniPro].
 */
internal fun interface ZdrojOvereniPodpisu {
    /** `true` = podpis odpovědi ověřen; `false`/`null` = neověřeno. */
    fun overeno(o: OdeslaniVysledek): Boolean?

    companion object {
        val VYCHOZI = ZdrojOvereniPodpisu { null }

        /**
         * v3.1 (bz): jediné místo výběru zdroje; `PokladnaCore` ho volá povinně. PR 6: vždy [VYCHOZI].
         *
         * **Požadavek fáze 5** (review PR 6, bz 1): pro každé prostředí vracet **stabilní instanci** (týž objekt při
         * opakovaném volání) a pro PRODUKCI jinou než [VYCHOZI] – test `otevriPredaZdrojOvereniProVProdukci` porovnává
         * identitu instance předané frontě s `zdrojOvereniPro(PRODUKCE)` a tripwire (b) `BranaB2VazbaTest` vyžaduje
         * odlišnost od [VYCHOZI]. Do fáze 5 je identitní test v PRODUKCI slabý (obě prostředí vrací [VYCHOZI]).
         */
        internal fun zdrojOvereniPro(@Suppress("UNUSED_PARAMETER") prostredi: EetEnvironment): ZdrojOvereniPodpisu =
            VYCHOZI
    }
}
