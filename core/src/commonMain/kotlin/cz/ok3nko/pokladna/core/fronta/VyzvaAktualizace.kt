package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.DuvodPokusu

/**
 * Výzva k aktualizaci aplikace (docs/49 kap. 13): FS odpovídá, ale aplikace opakovaně nepřijme certifikát, kterým FS
 * odpověď podepsala (vydavatel, platnost, subjekt, druh klíče). **Jen informace pro obsluhu**: čte už uzavřené pokusy,
 * klasifikaci, bránu B-2, frontu ani stav tržeb neovlivňuje (neověřená tržba dál čeká).
 */
internal object VyzvaAktualizace {
    /** Kolik posledních potvrzení FS po sobě musí skončit nepřijatým certifikátem FS. */
    const val POCET = 2

    /** Začátek `pokus_odeslani.text` u `PODPIS_NEOVEREN` (`Klasifikace.textPodpisu`, docs/37 kap. 8.2). */
    private const val PREDPONA = "podpis: "

    /** Certifikát FS není ten, který tato verze zná (docs/37 kap. 6); vadný podpis nebo zpráva sem nepatří. */
    private val DUVODY = setOf(
        DuvodNeovereni.CERTIFIKAT.name,
        DuvodNeovereni.VYDAVATEL.name,
        DuvodNeovereni.PLATNOST.name,
        DuvodNeovereni.SUBJEKT.name,
    )

    /**
     * Posledních [POCET] potvrzení FS (přijatá i neověřená; výpadky a chybové kódy se přeskočí) má důvod z [DUVODY].
     * Jediné ověřené potvrzení výzvu ruší. V PLAYGROUNDU nikdy.
     *
     * @return id pokusu, který výzvu naposledy potvrdil, nebo `null` = výzva neplatí
     */
    fun pokus(db: PokladnaDb, prostredi: EetEnvironment): Long? {
        if (prostredi != EetEnvironment.PRODUKCE) return null
        val l = db.pokusQueries.posledniPotvrzeniFs(POCET.toLong()).executeAsList()
        val plati = l.size == POCET && l.all { it.duvod == DuvodPokusu.PODPIS_NEOVEREN && resiAktualizace(it.text) }
        return if (plati) l.first().id else null
    }

    /** Text je `podpis: <duvod>[ <detail>]`; rozhoduje celé slovo důvodu, detail (text z certifikátu) nikdy. */
    fun resiAktualizace(text: String?): Boolean =
        text != null && text.startsWith(PREDPONA) && text.removePrefix(PREDPONA).substringBefore(' ') in DUVODY
}
