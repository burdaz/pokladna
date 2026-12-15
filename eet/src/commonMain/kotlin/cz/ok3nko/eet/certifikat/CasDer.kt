package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.certifikat.DerCtecka.Companion.BAJT
import cz.ok3nko.eet.format.PragueTime

/** Čas v certifikátu (UTCTime, GeneralizedTime) → sekundy od epochy UTC (docs/31 kap. 2.2). */
object CasDer {

    private const val S_ZA_DEN = 86_400L
    private const val S_ZA_HODINU = 3_600L
    private const val S_ZA_MINUTU = 60L
    private const val MAX_ROK = 9_999
    private const val MESICU = 12
    private const val HODIN = 23
    private const val MINUT = 59
    private const val UTC_DELKA = 13
    private const val GEN_DELKA = 15
    private const val UTC_HRANICE_STOLETI = 50
    private const val ROK_1900 = 1_900
    private const val ROK_2000 = 2_000
    private const val CIFER_ROKU_UTC = 2
    private const val CIFER_ROKU_GEN = 4
    private const val CIFER_POLE = 2
    private const val POLI_ZA_ROKEM = 5
    private const val MESIC = 0
    private const val DEN = 1
    private const val HODINA = 2
    private const val MINUTA = 3
    private const val SEKUNDA = 4
    private const val DESET = 10
    private const val UNOR = 2
    private const val DNU_DLOUHY = 31
    private const val DNU_KRATKY = 30
    private const val DNU_UNOR = 28
    private const val DNU_UNOR_PRESTUPNY = 29
    private val KRATKE_MESICE = setOf(4, 6, 9, 11)

    /** Sekundy od epochy UTC, nebo null pro neplatné datum či čas (bez přestupné sekundy). */
    fun utc(rok: Int, mesic: Int, den: Int, h: Int, m: Int, s: Int): Long? {
        val datum = rok in 1..MAX_ROK && mesic in 1..MESICU && den in 1..dniVMesici(rok, mesic)
        val cas = h in 0..HODIN && m in 0..MINUT && s in 0..MINUT
        return if (datum && cas) {
            PragueTime.daysFromCivil(rok, mesic, den) * S_ZA_DEN + h * S_ZA_HODINU + m * S_ZA_MINUTU + s
        } else {
            null
        }
    }

    /**
     * `Time` z certifikátu: UTCTime `YYMMDDHHMMSSZ` (13 znaků, YY ≥ 50 → 19YY) nebo GeneralizedTime
     * `YYYYMMDDHHMMSSZ` (15 znaků, bez zlomků). Každá číslice se kontroluje výslovně `'0'..'9'`.
     */
    internal fun cas(b: ByteArray, t: Tlv): Long {
        val gen = when (t.tag) {
            DerTag.UTC_TIME -> false
            DerTag.GENERALIZED_TIME -> true
            else -> chybaDer(ChybaDer.NEOCEKAVANY_TAG, t.zacatek)
        }
        if (t.delka != (if (gen) GEN_DELKA else UTC_DELKA) || znak(b, t.konec - 1) != 'Z') {
            chybaDer(ChybaDer.CAS, t.zacatek)
        }
        val c = IntArray(t.delka - 1) { cislice(b, t.od + it) }
        if (c.any { it < 0 }) chybaDer(ChybaDer.CAS, t.zacatek)
        val ciferRoku = if (gen) CIFER_ROKU_GEN else CIFER_ROKU_UTC
        val cisloRoku = (0 until ciferRoku).fold(0) { a, i -> a * DESET + c[i] }
        val rok = when {
            gen -> cisloRoku
            cisloRoku >= UTC_HRANICE_STOLETI -> ROK_1900 + cisloRoku
            else -> ROK_2000 + cisloRoku
        }
        // měsíc, den, hodina, minuta, sekunda – po dvou cifrách za rokem
        val p = IntArray(POLI_ZA_ROKEM) { i ->
            val j = ciferRoku + i * CIFER_POLE
            c[j] * DESET + c[j + 1]
        }
        return utc(rok, p[MESIC], p[DEN], p[HODINA], p[MINUTA], p[SEKUNDA]) ?: chybaDer(ChybaDer.CAS, t.zacatek)
    }

    private fun znak(b: ByteArray, i: Int): Char = (b[i].toInt() and BAJT).toChar()

    private fun cislice(b: ByteArray, i: Int): Int {
        val c = znak(b, i)
        return if (c in '0'..'9') c - '0' else -1
    }

    private fun dniVMesici(rok: Int, mesic: Int): Int = when {
        mesic == UNOR -> if (prestupny(rok)) DNU_UNOR_PRESTUPNY else DNU_UNOR
        mesic in KRATKE_MESICE -> DNU_KRATKY
        else -> DNU_DLOUHY
    }

    @Suppress("MagicNumber") // pravidla gregoriánského kalendáře
    private fun prestupny(rok: Int): Boolean = rok % 4 == 0 && (rok % 100 != 0 || rok % 400 == 0)
}
