package cz.ok3nko.pokladna.ui.formaty

import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.model.Halere

private const val NBSP = ' '
private const val STO = 100L
private const val TISIC = 1_000L
private const val SKUPINA = 3
private const val POZICE_HH = 11
private const val POZICE_HH_MM_KONEC = 16
private const val POZICE_DATA_KONEC = 10

/** Částka v celých Kč se mezerou mezi tisíci a pevnou mezerou před „Kč“; haléře jen jsou-li nenulové. */
fun formatKc(c: Halere): String = formatKc(c.hodnota)

fun formatKc(halere: Long): String {
    val znamenko = if (halere < 0) "-" else ""
    val a = if (halere < 0) -halere else halere
    val kc = a / STO
    val hal = a % STO
    val celeKc = seskup(kc)
    val desetinna = if (hal == 0L) "" else "," + hal.toString().padStart(2, '0')
    return "$znamenko$celeKc$desetinna${NBSP}Kč"
}

private fun seskup(n: Long): String {
    if (n < TISIC) return n.toString()
    val s = n.toString()
    return buildString {
        s.forEachIndexed { i, ch ->
            if (i > 0 && (s.length - i) % SKUPINA == 0) append(NBSP)
            append(ch)
        }
    }
}

/** Počet se stejným oddělováním tisíců jako částky. */
fun formatPocet(n: Int): String = seskup(n.toLong())

/** `HH:MM` v českém čase (SEČ/SELČ) z epoch sekund. */
fun formatCas(epochSekundy: Long): String = PragueTime.format(epochSekundy).substring(POZICE_HH, POZICE_HH_MM_KONEC)

/** `D. M. RRRR HH:MM` v českém čase z epoch sekund. */
fun datumACas(epochSekundy: Long): String = formatDatum(epochSekundy) + " " + formatCas(epochSekundy)

/** `DD.MM.RRRR` (s nulami) v českém čase z epoch sekund; tvar, který obsluha opisuje při potvrzení času. */
fun formatDatumDdMmRrrr(epochSekundy: Long): String {
    val iso = PragueTime.format(epochSekundy).substring(0, POZICE_DATA_KONEC)
    val (r, m, d) = iso.split('-')
    return "$d.$m.$r"
}

/** `D. M. RRRR` v českém čase z epoch sekund. */
fun formatDatum(epochSekundy: Long): String {
    val iso = PragueTime.format(epochSekundy).substring(0, POZICE_DATA_KONEC)
    val (r, m, d) = iso.split('-')
    return "${d.toInt()}. ${m.toInt()}. $r"
}
