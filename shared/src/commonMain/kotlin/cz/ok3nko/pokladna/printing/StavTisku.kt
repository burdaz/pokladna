package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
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

    /** [cekaNaPotvrzeni] = čeká se na odpověď tiskárny (SPP); jen tehdy má smysl „Zrušit“. */
    data class Dotisk(override val zadani: ZadaniTisku, val cekaNaPotvrzeni: Boolean = false) : StavTisku

    /**
     * [dobaMs] = doba přenosu dat; [vydana] = co se vytisklo (jen u účtenky); [nepotvrzenyKonec] = tiskárna, která
     * jindy odpovídá, konec úlohy nepotvrdila, nebo obsluha čekání ukončila (výtisk mohl být useknutý).
     */
    data class Hotovo(
        override val zadani: ZadaniTisku,
        val kopie: Boolean,
        val nouzove: Boolean,
        val dobaMs: Long,
        val vydana: VydanaUctenka? = null,
        val nepotvrzenyKonec: Boolean = false,
        /** Skutečný blok spojení; `null` = neznámo. */
        val blokB: Int? = null,
    ) : StavTisku

    /**
     * [vydaniZapsano] = vydání je v evidenci, další výtisk bude KOPIE. [vydana] = účtenka vydaná před chybou
     * (i nouzově), část mohla vyjet.
     */
    data class Chyba(
        override val zadani: ZadaniTisku,
        val druh: ChybaTisku,
        val vydaniZapsano: Boolean,
        val vydana: VydanaUctenka? = null,
    ) : StavTisku
}

enum class ChybaTisku {
    BEZ_TISKARNY,
    NEOVERENO,
    CHYBI_OPRAVNENI,
    BT_VYPNUTY,
    BT_NEPODPOROVAN,

    /** Bluetooth omezený správcem nebo rodičovskou kontrolou (jen iOS). */
    BT_OMEZENY,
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
