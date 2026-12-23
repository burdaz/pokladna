package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.ZadaniTisku

/** Co obrazovka Účtenka nabízí pro tisk (docs/47 kap. 8.1). */
enum class DostupnostTisku {
    /** Platforma tisk neumí: obrazovka ho vůbec nenabízí. */
    NEPODPOROVANO,

    /** Žádná nebo neověřená tiskárna: PDF zůstává hlavní, k tomu „Nastavit tiskárnu“. */
    BEZ_OVERENE,
    OVERENA,
}

/** Průběh tisku, jak ho vidí obrazovka jedné tržby (K1). */
sealed interface PrubehUctenky {
    data object Nic : PrubehUctenky

    data object Pripojovani : PrubehUctenky

    /** Průběh v řádcích. */
    data class Odesilani(val radek: Int, val radku: Int) : PrubehUctenky

    /** [cekaNaPotvrzeni] = čeká se na odpověď tiskárny: nabízí se „Zrušit“. */
    data class Dotisk(val cekaNaPotvrzeni: Boolean = false) : PrubehUctenky

    /** Tiskne se něco jiného: jiná účtenka, nebo ([zkusebniStranka]) zkušební stránka z Nastavení. */
    data class CiziUloha(val zkusebniStranka: Boolean) : PrubehUctenky

    /** [nepotvrzenyKonec] = tiskárna nepotvrdila konec úlohy, výtisk mohl být useknutý. */
    data class Hotovo(val kopie: Boolean, val nouzove: Boolean, val nepotvrzenyKonec: Boolean = false) :
        PrubehUctenky

    data class Chyba(val druh: ChybaTisku, val vydaniZapsano: Boolean) : PrubehUctenky
}

data class TiskUctenky(
    val dostupnost: DostupnostTisku = DostupnostTisku.NEPODPOROVANO,
    val prubeh: PrubehUctenky = PrubehUctenky.Nic,
) {
    /** Běží tisk této účtenky. */
    val tiskne: Boolean
        get() = prubeh is PrubehUctenky.Pripojovani || prubeh is PrubehUctenky.Odesilani ||
            prubeh is PrubehUctenky.Dotisk
}

/** Chyba, kterou obsluha mezitím odstranila povolením oprávnění nebo zapnutím Bluetooth. */
internal fun ChybaTisku.pominula(bluetooth: StavBluetoothUi): Boolean = when (this) {
    ChybaTisku.CHYBI_OPRAVNENI -> bluetooth != StavBluetoothUi.CHYBI_OPRAVNENI
    ChybaTisku.BT_VYPNUTY -> bluetooth == StavBluetoothUi.ZAPNUTY
    else -> false
}

/**
 * Stav služby z pohledu obrazovky tržby [id] (K1). Cizí běžící úloha = [PrubehUctenky.CiziUloha]; `null` = stav se
 * obrazovky netýká (nic neběží, nebo skončila cizí úloha).
 */
internal fun StavTisku.prubehProTrzbu(id: TrzbaId): PrubehUctenky? {
    val z = zadani ?: return null
    val vlastni = z is ZadaniTisku.Uctenka && z.trzbaId == id
    val cizi = PrubehUctenky.CiziUloha(z == ZadaniTisku.ZkusebniStranka)
    return when (this) {
        StavTisku.Necinny -> null
        is StavTisku.Pripojovani -> if (vlastni) PrubehUctenky.Pripojovani else cizi
        is StavTisku.Odesilani -> if (vlastni) PrubehUctenky.Odesilani(radek, radku) else cizi
        is StavTisku.Dotisk -> if (vlastni) PrubehUctenky.Dotisk(cekaNaPotvrzeni) else cizi
        is StavTisku.Hotovo -> if (vlastni) PrubehUctenky.Hotovo(kopie, nouzove, nepotvrzenyKonec) else null
        is StavTisku.Chyba -> if (vlastni) PrubehUctenky.Chyba(druh, vydaniZapsano) else null
    }
}
