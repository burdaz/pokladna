package cz.ok3nko.pokladna.core.log

/**
 * Formátování času logu v UTC (bez závislosti na kotlinx-datetime): řádek logu má pevně
 * milisekundy (`2026-12-12T09:15:30.123Z`), název exportu kompaktní tvar (`20261212T091530Z`).
 * Převod dnů ↔ kalendářní datum podle algoritmu H. Hinnanta (proleptický gregoriánský kalendář).
 */
// Magická čísla jsou konstanty kalendářního algoritmu (Hinnant) a pevné šířky polí formátu;
// pojmenování by čitelnost zhoršilo.
@Suppress("MagicNumber")
internal object UtcCas {
    private const val S_DEN = 86_400L

    /** `2026-12-12T09:15:30.123Z` z epoch milisekund. */
    fun iso(epochMs: Long): String {
        val s = epochMs.floorDiv(1000L)
        val ms = epochMs.mod(1000L).toInt()
        return buildString(24) {
            datumACas(s, oddelovace = true)
            append('.')
            append(ms.toString().padStart(3, '0'))
            append('Z')
        }
    }

    /** `20261212T091530Z` z epoch sekund (název souboru exportu). */
    fun kompaktni(epochS: Long): String = buildString(16) {
        datumACas(epochS, oddelovace = false)
        append('Z')
    }

    /** `20261212T091530123Z` z epoch milisekund (název souboru exportu – unikátní i při rychlém opakování). */
    fun kompaktniMs(epochMs: Long): String = buildString(19) {
        datumACas(epochMs.floorDiv(1000L), oddelovace = false)
        append(epochMs.mod(1000L).toString().padStart(3, '0'))
        append('Z')
    }

    /** Opak [kompaktni] i [kompaktniMs] (epoch s, milisekundy se zahodí); `null`, pokud text tvar nemá. */
    fun zKompaktniho(text: String): Long? {
        if (!maTvarKompaktniho(text)) return null
        val cislice = text.substring(0, 8) + text.substring(9, 15)
        val rok = cislice.substring(0, 4).toInt()
        val mesic = cislice.substring(4, 6).toInt()
        val den = cislice.substring(6, 8).toInt()
        val hod = cislice.substring(8, 10).toInt()
        val min = cislice.substring(10, 12).toInt()
        val sek = cislice.substring(12, 14).toInt()
        val platne = mesic in 1..12 && den in 1..31 && jeCas(hod, min, sek)
        return if (platne) dnyOdEpochy(rok.toLong(), mesic, den) * S_DEN + hod * 3600L + min * 60L + sek else null
    }

    private fun jeCas(hod: Int, min: Int, sek: Int) = hod <= 23 && min <= 59 && sek <= 59

    /** `RRRRMMDDTHHMMSS[mmm]Z`: délka, písmena `T`/`Z` a jen číslice jinde. */
    private fun maTvarKompaktniho(text: String): Boolean {
        val delka = text.length
        if (delka != 16 && delka != 19) return false
        val pismenaOk = text[8] == 'T' && text[delka - 1] == 'Z'
        val msOk = delka != 19 || jenCislice(text.substring(15, 18))
        return pismenaOk && msOk && jenCislice(text.substring(0, 8) + text.substring(9, 15))
    }

    private fun jenCislice(text: String) = text.all { it in '0'..'9' }

    private fun StringBuilder.datumACas(epochS: Long, oddelovace: Boolean) {
        val dny = epochS.floorDiv(S_DEN)
        val sekDne = epochS.mod(S_DEN).toInt()
        val (rok, mesic, den) = kalendarniDatum(dny)
        append(rok.toString().padStart(4, '0'))
        if (oddelovace) append('-')
        append(dve(mesic))
        if (oddelovace) append('-')
        append(dve(den))
        append('T')
        append(dve(sekDne / 3600))
        if (oddelovace) append(':')
        append(dve(sekDne / 60 % 60))
        if (oddelovace) append(':')
        append(dve(sekDne % 60))
    }

    private fun dve(n: Int) = n.toString().padStart(2, '0')

    /** Rok, měsíc (1–12) a den (1–31) dne [dnyOdEpochy] (sdílí i čas DOS v ZIPu zálohy, `zaloha/FormatZip`). */
    internal fun kalendarniDatum(dnyOdEpochy: Long): Triple<Long, Int, Int> {
        val z = dnyOdEpochy + 719_468
        val era = z.floorDiv(146_097L)
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val den = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val mesic = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val rok = yoe + era * 400 + if (mesic <= 2) 1 else 0
        return Triple(rok, mesic, den)
    }

    private fun dnyOdEpochy(rok: Long, mesic: Int, den: Int): Long {
        val r = if (mesic <= 2) rok - 1 else rok
        val era = r.floorDiv(400L)
        val yoe = r - era * 400
        val doy = (153 * (if (mesic > 2) mesic - 3 else mesic + 9) + 2) / 5 + den - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146_097 + doe - 719_468
    }
}
