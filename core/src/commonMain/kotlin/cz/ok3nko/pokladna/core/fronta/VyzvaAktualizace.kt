package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.DuvodPokusu

/**
 * Výzva k aktualizaci aplikace (docs/49 kap. 13): FS odpovídá, ale aplikace opakovaně nezná vydavatele jejího
 * podpisového certifikátu nebo řetězec k času odpovědi neplatí. **Jen informace pro obsluhu**: čte už uzavřené pokusy,
 * klasifikaci, bránu B-2, frontu ani stav tržeb neovlivňuje (neověřená tržba dál čeká).
 */
internal object VyzvaAktualizace {
    /** Kolik posledních potvrzení FS po sobě musí skončit neověřeným vydavatelem nebo platností. */
    const val POCET = 2

    /** Začátek `pokus_odeslani.text` u `PODPIS_NEOVEREN` (`Klasifikace.textPodpisu`, docs/37 kap. 8.2). */
    private const val PREDPONA = "podpis: "

    private val DUVODY = setOf(DuvodNeovereni.VYDAVATEL.name, DuvodNeovereni.PLATNOST.name)

    /**
     * Posledních [POCET] potvrzení FS (přijatá i neověřená; výpadky a chybové kódy se přeskočí) má důvod z [DUVODY].
     * Jediné ověřené potvrzení výzvu ruší. V PLAYGROUNDU nikdy.
     */
    fun plati(db: PokladnaDb, prostredi: EetEnvironment): Boolean {
        if (prostredi != EetEnvironment.PRODUKCE) return false
        val l = db.pokusQueries.posledniPotvrzeniFs(POCET.toLong()).executeAsList()
        return l.size == POCET && l.all { it.duvod == DuvodPokusu.PODPIS_NEOVEREN && resiAktualizace(it.text) }
    }

    /** Text je `podpis: <duvod>[ <detail>]`; rozhoduje celé slovo důvodu, detail (text z certifikátu) nikdy. */
    fun resiAktualizace(text: String?): Boolean =
        text != null && text.startsWith(PREDPONA) && text.removePrefix(PREDPONA).substringBefore(' ') in DUVODY
}
