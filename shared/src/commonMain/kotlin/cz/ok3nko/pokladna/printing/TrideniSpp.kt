package cz.ok3nko.pokladna.printing

/** Spárované zařízení, jak ho dodá platforma. [major] = `BluetoothClass.Device.Major`, `null` = neznámá třída. */
class ZarizeniSpp(val adresa: String, val nazev: String, val major: Int?, val maSpp: Boolean) {
    override fun toString() = "ZarizeniSpp(major=$major, spp=$maSpp)"
}

/** Zařazení jednoho zařízení; menší [poradi] je v seznamu výš. */
data class TridaSpp(val pravdepodobneTiskarna: Boolean, val jineZarizeni: Boolean, val poradi: Int)

/**
 * Třídění spárovaných zařízení pro oddíl SPP (docs/47 kap. 5.2, B1): IMAGING (tiskárna), pak se službou Serial Port
 * (1101) v cache, pak ostatní a nakonec zařízení, která tiskárna nejspíš nejsou. MISC, UNCATEGORIZED ani neznámou
 * třídu neskrýváme: levné tiskárny ji mívají.
 */
object TrideniSpp {
    /** `BluetoothClass.Device.Major.IMAGING`. */
    private const val IMAGING = 0x600

    /** COMPUTER, PHONE, NETWORKING, AUDIO_VIDEO, PERIPHERAL, WEARABLE, TOY, HEALTH. */
    private val JINA_ZARIZENI = setOf(0x100, 0x200, 0x300, 0x400, 0x500, 0x700, 0x800, 0x900)

    private const val PORADI_TISKARNA = 0
    private const val PORADI_SPP = 1
    private const val PORADI_OSTATNI = 2
    private const val PORADI_JINE = 3

    fun zarad(major: Int?, maSpp: Boolean): TridaSpp {
        val tiskarna = major == IMAGING
        val jine = major in JINA_ZARIZENI
        val poradi = when {
            tiskarna -> PORADI_TISKARNA
            jine -> PORADI_JINE
            maSpp -> PORADI_SPP
            else -> PORADI_OSTATNI
        }
        return TridaSpp(tiskarna, jine, poradi)
    }

    /** Seřazení kandidáti, nejvýš [SberKandidatu.MAX]; uvnitř skupiny podle očištěného názvu. */
    fun kandidati(zarizeni: Collection<ZarizeniSpp>): List<KandidatTiskarny> = zarizeni
        .map { z ->
            val trida = zarad(z.major, z.maSpp)
            trida.poradi to KandidatTiskarny(
                druh = DruhPripojeni.SPP,
                adresa = z.adresa,
                nazev = ocistiNazev(z.nazev),
                konecAdresy = SberKandidatu.konecAdresy(z.adresa),
                rssi = null,
                pravdepodobneTiskarna = trida.pravdepodobneTiskarna,
                jineZarizeni = trida.jineZarizeni,
            )
        }
        .sortedWith(
            compareBy<Pair<Int, KandidatTiskarny>> { it.first }
                .thenBy { it.second.nazev.lowercase() }
                .thenBy { it.second.adresa },
        )
        .take(SberKandidatu.MAX)
        .map { it.second }
}
