package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra

/** Oprávnění a stav Bluetooth před tiskem (platforma, PT2a). */
interface PodminkyTisku {
    /** `null` = lze pokračovat. */
    suspend fun over(druh: DruhPripojeni): ChybaTisku?
}

/** Jediný zápis, který tisk smí udělat: vydání účtenky kanálem TISK. */
interface VydavatelTisku {
    /** `null` = evidence není otevřená. */
    suspend fun vydej(trzbaId: TrzbaId, popisSortimentu: String?): VysledekUctenky<VydanaUctenka>?
}

/** [VydavatelTisku] nad otevřenou evidencí; volá jen `uctenky.vydej(…, TISK, …)`. */
class VydavatelTiskuJadro(private val zdroj: ZdrojJadra, private val texty: suspend () -> TextyUctenky) :
    VydavatelTisku {
    override suspend fun vydej(trzbaId: TrzbaId, popisSortimentu: String?): VysledekUctenky<VydanaUctenka>? {
        val jadro = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return null
        return jadro.uctenky.vydej(trzbaId, KanalUctenky.TISK, popisSortimentu, texty())
    }
}
