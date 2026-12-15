package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.format.PragueTime

/** Formáty hodnot na účtence (docs/34 kap. 6.2). Čisté funkce, bez JVM API. */
internal object FormatUctenky {
    private const val GRUPA = 3
    private const val STO = 100UL
    private const val TISIC = 1000UL

    private const val MESIC_DEN_ZNAKU = 6 // `-mm-dd`
    private const val CAS_ZNAKU = 5 // `hh:mm`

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

    /**
     * Epoch s → `7. 1. 2027 14:32` (Europe/Prague, z [PragueTime.format]). Den, měsíc a čas se čtou od konce data
     * a od `T`, takže pracuje i s rokem mimo 0–9999 (rok se vypíše, jak ho [PragueTime.format] vrátí, i záporný
     * nebo víceciferný). Nedefinované jen pro epoch, u kterého [PragueTime] přeteče (blízko mezí `Long`).
     */
    fun datum(epochSekundy: Long): String {
        val iso = PragueTime.format(epochSekundy) // [-]rrrr-mm-ddThh:mm:ss+hh:mm
        val datum = iso.substringBefore('T') // vždy končí `-mm-dd`
        val rok = datum.dropLast(MESIC_DEN_ZNAKU)
        val mesic = datum.takeLast(MESIC_DEN_ZNAKU).substring(1, 3).toInt()
        val den = datum.takeLast(2).toInt()
        val cas = iso.substringAfter('T').take(CAS_ZNAKU)
        return "$den. $mesic. $rok $cas"
    }
}
