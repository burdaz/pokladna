package cz.ok3nko.eet.format

/**
 * Formát času pro EET: lokální čas ČR s povinnou zónou, `rrrr-mm-ddThh:mm:ss+01:00` (SEČ)
 * nebo `+02:00` (SELČ). Popis rozhraní v1.2, kap. 3.3.3.2.
 *
 * Bez knihovny: pravidlo EU pro letní čas (od poslední neděle v březnu 01:00 UTC
 * do poslední neděle v říjnu 01:00 UTC) + převod dní na kalendářní datum
 * (algoritmus H. Hinnanta). Ověřeno proti IANA tz `Europe/Prague` – viz testy
 * a tools/eet-verify/verify_prague_time.py.
 */
object PragueTime {

    private const val SECONDS_PER_DAY = 86_400L
    private const val CET = 3_600
    private const val CEST = 7_200

    /** Posun proti UTC v sekundách pro daný okamžik. */
    fun offsetSeconds(epochSeconds: Long): Int {
        val year = civilFromDays(floorDiv(epochSeconds, SECONDS_PER_DAY))[0]
        val start = lastSunday(year, 3) * SECONDS_PER_DAY + 3_600
        val end = lastSunday(year, 10) * SECONDS_PER_DAY + 3_600
        return if (epochSeconds in start until end) CEST else CET
    }

    /** `2027-01-09T04:25:28+01:00` */
    fun format(epochSeconds: Long): String {
        val offset = offsetSeconds(epochSeconds)
        val local = epochSeconds + offset
        val days = floorDiv(local, SECONDS_PER_DAY)
        val secOfDay = (local - days * SECONDS_PER_DAY).toInt()
        val (y, m, d) = civilFromDays(days).let { Triple(it[0], it[1], it[2]) }
        return buildString(25) {
            append(pad(y.toLong(), 4))
            append('-')
            append(pad(m.toLong(), 2))
            append('-')
            append(pad(d.toLong(), 2))
            append('T')
            append(pad((secOfDay / 3600).toLong(), 2))
            append(':')
            append(pad((secOfDay / 60 % 60).toLong(), 2))
            append(':')
            append(pad((secOfDay % 60).toLong(), 2))
            append(if (offset == CEST) "+02:00" else "+01:00")
        }
    }

    /**
     * Kalendářní rok v ČR (SEČ/SELČ) pro daný okamžik – stejnou cestou jako [format], takže vždy
     * `rok(t) == format(t).take(4).toInt()` (docs/16 kap. 10 E8, docs/24 kap. 6.1). Např.
     * 31. 12. 23:00:00 UTC je už 1. 1. následujícího roku.
     */
    fun rok(epochSeconds: Long): Int =
        civilFromDays(floorDiv(epochSeconds + offsetSeconds(epochSeconds), SECONDS_PER_DAY))[0]

    // ------------------------------------------------------------------ kalendář

    /** Den (od 1970-01-01) poslední neděle v měsíci (březen/říjen mají 31 dní). */
    internal fun lastSunday(year: Int, month: Int): Long {
        val last = daysFromCivil(year, month, 31)
        val weekday = floorMod(last + 4, 7) // 0 = neděle (1970-01-01 byl čtvrtek = 4)
        return last - weekday
    }

    /** [rok, měsíc, den] z počtu dní od 1970-01-01. */
    internal fun civilFromDays(days: Long): IntArray {
        val z = days + 719_468
        val era = (if (z >= 0) z else z - 146_096) / 146_097
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
        var y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        if (m <= 2) y += 1
        return intArrayOf(y.toInt(), m.toInt(), d.toInt())
    }

    internal fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val y = (if (month <= 2) year - 1 else year).toLong()
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val mp = if (month > 2) month - 3 else month + 9
        val doy = (153L * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146_097 + doe - 719_468
    }

    private fun floorDiv(a: Long, b: Long): Long {
        val q = a / b
        return if ((a % b != 0L) && ((a < 0) != (b < 0))) q - 1 else q
    }

    private fun floorMod(a: Long, b: Long): Long = a - floorDiv(a, b) * b

    private fun pad(v: Long, width: Int): String = v.toString().padStart(width, '0')
}
