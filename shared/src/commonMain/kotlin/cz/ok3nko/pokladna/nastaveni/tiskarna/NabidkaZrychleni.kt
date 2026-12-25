package cz.ok3nko.pokladna.nastaveni.tiskarna

import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.PosunEscJ
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku

/** Kdy a s jakým blokem nabízet zrychlení BLE (docs/47 kap. 13.7). */
object NabidkaZrychleni {
    /** Cíl bloku při zápisu s odezvou (Q15). */
    private const val BLOK_BLE_S_ODEZVOU = 360

    /** Cíl bloku bez odezvy (tok nic neřídí); pod ním se zrychluje jen blokem. */
    private const val BLOK_BLE_RYCHLY = 180

    /** „Zrychlit tisk“ by teď zvětšil blok (ne přeskakování). */
    fun jeKrokBloku(p: ProfilTiskarny): Boolean = p.druh == DruhPripojeni.BLE && p.paketB < BLOK_BLE_RYCHLY

    /** Skutečný blok spojení je menší, než aby větší blok k něčemu byl. */
    fun jeMalyBlok(blokB: Int): Boolean = blokB < BLOK_BLE_RYCHLY

    fun cilovyBlok(p: ProfilTiskarny): Int = if (p.ble?.sOdezvou == true) BLOK_BLE_S_ODEZVOU else BLOK_BLE_RYCHLY

    /**
     * Ukázat „Zrychlit tisk“: [lzeZrychlit] = hned po „V pořádku“, jinak trvale u BLE s odezvou po 20 B nebo při
     * pomalém tisku.
     *
     * @param selhalo zrychlení se na této obrazovce nepovedlo
     * @param blokNedostupny spojení nedovolilo blok aspoň 180 B: zbývá jen přeskakování
     */
    fun nabidnout(p: ProfilTiskarny, lzeZrychlit: Boolean, selhalo: Boolean, blokNedostupny: Boolean): Boolean {
        if (!p.overeno || PruvodceTisku.zrychli(p, blokNedostupny) == null) return false
        val pomalyPrenos = p.paketB == ProfilTiskarny.PAKET_BLE || PruvodceTisku.jePomaly(p)
        val trvale = !selhalo && lzeBlokRovnou(p) && pomalyPrenos
        return lzeZrychlit || trvale
    }

    /**
     * „Tisknout s diakritikou“ z textového režimu rovnou s větším blokem; `null` = obyčejný návrat. Zkouší se jen
     * blok: přeskakování s neověřenou jednotkou se vypne, jinak by se obsluha ptala na značky.
     */
    fun sDiakritikouSBlokem(p: ProfilTiskarny, selhalo: Boolean, blokNedostupny: Boolean): ProfilTiskarny? {
        val smiZkusit = !selhalo && !blokNedostupny
        val lze = p.rezim == RezimTisku.TEXT_BEZ_DIAKRITIKY && smiZkusit && jeKrokBloku(p) && lzeBlokRovnou(p)
        if (!lze) return null
        return p.copy(
            rezim = RezimTisku.RASTR,
            paketB = cilovyBlok(p),
            preskakovatPrazdne = p.preskakovatPrazdne && p.posunEscJ != PosunEscJ.NEOVERENO,
            overeno = false,
        )
    }

    /** Větší blok bez předchozího „V pořádku“: jen BLE s odezvou a nezpomalený. */
    private fun lzeBlokRovnou(p: ProfilTiskarny) =
        p.druh == DruhPripojeni.BLE && p.ble?.sOdezvou == true && p.maVychoziProdlevu
}
