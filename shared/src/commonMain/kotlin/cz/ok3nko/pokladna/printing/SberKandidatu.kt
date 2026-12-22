package cz.ok3nko.pokladna.printing

/**
 * Sbírá kandidáty skenu: nejvýš [MAX] zařízení (záplava inzerátů paměť nezahltí), bez duplicit podle adresy,
 * s očištěným názvem. Řazení: pravděpodobné tiskárny, pak silnější signál, pak název.
 */
class SberKandidatu {
    private val podleAdresy = mutableMapOf<String, KandidatTiskarny>()

    /** Přidá nebo obnoví zařízení a vrátí seřazený seznam. */
    fun pridej(
        druh: DruhPripojeni,
        adresa: String,
        nazev: String,
        rssi: Int?,
        pravdepodobneTiskarna: Boolean,
    ): List<KandidatTiskarny> {
        // další inzerát téhož zařízení nemusí nést název ani službu: co už víme, se neztratí
        val znamy = podleAdresy[adresa]
        val novy = KandidatTiskarny(
            druh = druh,
            adresa = adresa,
            nazev = ocistiNazev(nazev).ifEmpty { znamy?.nazev.orEmpty() },
            konecAdresy = konecAdresy(adresa),
            rssi = rssi,
            pravdepodobneTiskarna = pravdepodobneTiskarna || znamy?.pravdepodobneTiskarna == true,
        )
        if (adresa !in podleAdresy && podleAdresy.size >= MAX) {
            val nejhorsi = podleAdresy.values.maxWith(RAZENI)
            if (RAZENI.compare(novy, nejhorsi) >= 0) return seznam()
            podleAdresy.remove(nejhorsi.adresa)
        }
        podleAdresy[adresa] = novy
        return seznam()
    }

    fun seznam(): List<KandidatTiskarny> = podleAdresy.values.sortedWith(RAZENI)

    companion object {
        const val MAX = 100
        private const val ZNAKU_KONCE = 4

        private val RAZENI: Comparator<KandidatTiskarny> =
            compareByDescending<KandidatTiskarny> { it.pravdepodobneTiskarna }
                .thenByDescending { it.rssi ?: Int.MIN_VALUE }
                .thenBy { it.nazev }

        /** Poslední 2 bajty adresy (MAC i iOS UUID) jako `A1:B2`. */
        fun konecAdresy(adresa: String): String =
            adresa.filter { it.isLetterOrDigit() }.takeLast(ZNAKU_KONCE).chunked(2).joinToString(":")
    }
}
