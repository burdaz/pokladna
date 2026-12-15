package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.format.PragueTime

/** Formáty hodnot na účtence (docs/34 kap. 6.2). Čisté funkce, bez JVM API. */
internal object FormatUctenky {
    private const val GRUPA = 3
    private const val STO = 100UL
    private const val TISIC = 1000UL

    // pozice v `rrrr-mm-ddThh:mm:ss…`
    private const val ROK_OD = 0
    private const val MESIC_OD = 5
    private const val DEN_OD = 8
    private const val HODINA_OD = 11
    private const val CAS_ZNAKU = 5

    /** Haléře → `1 234,50`; záporná hodnota `-1 234,50`. Totální (i `Long.MIN_VALUE`). */
    fun castka(halere: Long): String {
        val zaporna = halere < 0
        val a = if (zaporna) 0UL - halere.toULong() else halere.toULong()
        val cele = (a / STO).toString()
        val hal = (a % STO).toString().padStart(2, '0')
        val skupiny = StringBuilder()
        for ((i, c) in cele.withIndex()) {
            if (i > 0 && (cele.length - i) % GRUPA == 0) skupiny.append(' ')
            skupiny.append(c)
        }
        return (if (zaporna) "-" else "") + skupiny + "," + hal
    }

    /** Množství × 1000 → `1`, `1,5`, `0,25`, `-2`. */
    fun mnozstvi(tisiciny: Long): String {
        val zaporne = tisiciny < 0
        val a = if (zaporne) 0UL - tisiciny.toULong() else tisiciny.toULong()
        val cele = (a / TISIC).toString()
        val zlomek = (a % TISIC).toString().padStart(GRUPA, '0').trimEnd('0')
        return (if (zaporne) "-" else "") + cele + if (zlomek.isEmpty()) "" else ",$zlomek"
    }

    /** Epoch s → `7. 1. 2027 14:32` (Europe/Prague, z [PragueTime.format]). */
    fun datum(epochSekundy: Long): String {
        val iso = PragueTime.format(epochSekundy) // rrrr-mm-ddThh:mm:ss+hh:mm
        val rok = iso.substring(ROK_OD, MESIC_OD - 1)
        val mesic = iso.substring(MESIC_OD, MESIC_OD + 2).toInt()
        val den = iso.substring(DEN_OD, DEN_OD + 2).toInt()
        return "$den. $mesic. $rok ${iso.substring(HODINA_OD, HODINA_OD + CAS_ZNAKU)}"
    }
}
