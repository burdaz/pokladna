package cz.ok3nko.pokladna.jadro

import kotlin.math.abs
import kotlin.math.roundToLong

/** Nápověda k odchylce hodin telefonu (docs/29 kap. 11): vede vždy k automatickému času, nikdy k opsání času FS. */
sealed interface NapovedaCasu {
    /** Odchylka je (téměř) celý počet hodin – nejspíš špatné časové pásmo nebo letní čas; 12 h = AM/PM. */
    data class CeleHodiny(val hodiny: Int) : NapovedaCasu

    /** Odchylka ≥ 23 h – nejspíš špatné datum. */
    data object ZkontrolujteDatum : NapovedaCasu

    data object Zadna : NapovedaCasu

    companion object {
        private const val HODINA_S = 3_600L
        private const val DATUM_PRAH_S = 23 * HODINA_S
        private const val MIN_TOLERANCE_S = 300L

        /** [odchylkaS] = hodiny telefonu proti FS (znaménko nerozhoduje), [nejistotaS] = nejistota měření. */
        @Suppress("ReturnCount") // řetěz předčasných návratů podle pásma
        fun z(odchylkaS: Long?, nejistotaS: Long?): NapovedaCasu {
            if (odchylkaS == null) return Zadna
            val a = abs(odchylkaS)
            if (a >= DATUM_PRAH_S) return ZkontrolujteDatum
            val h = (a.toDouble() / HODINA_S).roundToLong()
            if (h < 1) return Zadna
            val tolerance = maxOf(nejistotaS ?: 0L, MIN_TOLERANCE_S)
            return if (abs(a - h * HODINA_S) <= tolerance) CeleHodiny(h.toInt()) else Zadna
        }
    }
}
