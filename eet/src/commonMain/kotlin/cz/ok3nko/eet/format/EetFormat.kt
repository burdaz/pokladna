package cz.ok3nko.eet.format

import kotlin.uuid.Uuid

/** Textová reprezentace položek podle XSD v4.1 a Popisu rozhraní v1.2, kap. 3.3.3. */
object EetFormat {

    /** |částka| < 100 000 000 Kč = 10 000 000 000 haléřů. */
    private const val MAX_ABS_HALERE = 10_000_000_000L

    /**
     * Částka z haléřů: právě 2 desetinná místa, bez úvodních nul, bez `-0.00`.
     * Příklady: 45000 → "450.00", -18720 → "-187.20", 56 → "0.56", 0 → "0.00".
     */
    fun amount(halere: Long): String {
        require(halere > -MAX_ABS_HALERE && halere < MAX_ABS_HALERE) { "Částka mimo rozsah EET: $halere hal." }
        val sign = if (halere < 0) "-" else ""
        val abs = if (halere < 0) -halere else halere
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }

    /** Lokální čas ČR s vyznačením zóny (SEČ/SELČ). */
    fun dateTime(epochSeconds: Long): String = PragueTime.format(epochSeconds)

    /**
     * xsd:dateTime s povinnou zónou → sekundy od epochy; `null` = neplatné (docs/18, kap. 3.5).
     *
     * Ořez jen `[ \t\r\n]`, číslice jen ASCII, zlomky sekund (1–9 číslic) se zahodí, `24:00:00`
     * a offset nad ±14:00 neplatí. Věrohodnost roku nekontroluje (to dělá parser odpovědi).
     */
    fun parseDateTime(text: String): Long? {
        val t = trimXmlWs(text)
        if (t.length > MAX_DATE_TIME) return null
        val m = DATE_TIME_PARSE.matchEntire(t) ?: return null
        val g = m.groupValues
        val year = g[1].toInt()
        val month = g[2].toInt()
        val day = g[3].toInt()
        val hour = g[4].toInt()
        val minute = g[5].toInt()
        val second = g[6].toInt()
        if (month !in 1..12 || day !in 1..daysInMonth(year, month)) return null
        if (hour !in 0..23 || minute !in 0..59 || second !in 0..59) return null
        val zone = g[8]
        val offsetSeconds = if (zone == "Z") {
            0
        } else {
            val oh = zone.substring(1, 3).toInt()
            val om = zone.substring(4, 6).toInt()
            if (om !in 0..59 || oh * 60 + om > 14 * 60) return null
            (oh * 3600 + om * 60) * (if (zone[0] == '-') -1 else 1)
        }
        return PragueTime.daysFromCivil(year, month, day) * 86_400L +
            hour * 3600L + minute * 60L + second - offsetSeconds
    }

    fun bool(value: Boolean): String = if (value) "true" else "false"

    /** Ořez jen XML whitespace `[ \t\r\n]` (ne NBSP ani jiné Unicode mezery). */
    internal fun trimXmlWs(s: String): String = s.trim { it == ' ' || it == '\t' || it == '\r' || it == '\n' }

    private const val MAX_DATE_TIME = 35

    private val DATE_TIME_PARSE = Regex(
        "([0-9]{4})-([0-9]{2})-([0-9]{2})T([0-9]{2}):([0-9]{2}):([0-9]{2})(\\.[0-9]{1,9})?(Z|[+-][0-9]{2}:[0-9]{2})",
    )

    private fun daysInMonth(year: Int, month: Int): Int = when (month) {
        2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    /** UUID verze 4 (doporučená), malými písmeny. */
    fun newUuid(): String = Uuid.random().toString()
}
