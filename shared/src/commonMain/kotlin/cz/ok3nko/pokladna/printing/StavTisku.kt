package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.uctenka.Uctenka as ObsahUctenky

/** Co se tiskne. `toString` bez popisu a obsahu účtenky. */
sealed interface ZadaniTisku {
    /** [nahled] slouží jen k ověření délky před zápisem; tiskne se vydaná účtenka. */
    data class Uctenka(val trzbaId: TrzbaId, val popisSortimentu: String?, val nahled: ObsahUctenky) : ZadaniTisku {
        override fun toString() = "ZadaniTisku.Uctenka(trzba=${trzbaId.hodnota})"
    }

    data object ZkusebniStranka : ZadaniTisku
}

/** Stejný předmět tisku: u účtenky stejná tržba (nová instance ViewModelu má jiný náhled). */
internal fun ZadaniTisku.stejne(jine: ZadaniTisku?): Boolean = when (this) {
    is ZadaniTisku.Uctenka -> jine is ZadaniTisku.Uctenka && jine.trzbaId == trzbaId
    ZadaniTisku.ZkusebniStranka -> jine == ZadaniTisku.ZkusebniStranka
}

/** Stav tisku (docs/47 kap. 4, 8.3); nese zadání, aby si ViewModel vybral jen své. */
sealed interface StavTisku {
    val zadani: ZadaniTisku?

    data object Necinny : StavTisku {
        override val zadani: ZadaniTisku? = null
    }

    data class Pripojovani(override val zadani: ZadaniTisku) : StavTisku

    /** Průběh v řádcích. */
    data class Odesilani(override val zadani: ZadaniTisku, val radek: Int, val radku: Int) : StavTisku

    data class Dotisk(override val zadani: ZadaniTisku) : StavTisku

    /** [dobaMs] = doba přenosu dat. */
    data class Hotovo(override val zadani: ZadaniTisku, val kopie: Boolean, val nouzove: Boolean, val dobaMs: Long) :
        StavTisku

    /** [vydaniZapsano] = vydání je v evidenci, další výtisk bude KOPIE. */
    data class Chyba(override val zadani: ZadaniTisku, val druh: ChybaTisku, val vydaniZapsano: Boolean) : StavTisku
}

enum class ChybaTisku {
    BEZ_TISKARNY,
    NEOVERENO,
    CHYBI_OPRAVNENI,
    BT_VYPNUTY,
    BT_NEPODPOROVAN,
    NEPODPOROVANO_PLATFORMOU,
    TISKNE_JINDE,
    NEDOSTUPNA,
    NEKOMPATIBILNI,
    ZAPIS_VYDANI,
    SOUBEH,
    LIMIT,
    PRILIS_DLOUHA,
    PRERUSENO,
    ZRUSENO,
    JINA,
}
