package cz.ok3nko.pokladna.core.uctenka

/**
 * Logo na začátku účtenky (docs/51 kap. 3): 1 bit na bod, řádky zarovnané na celý bajt, nejvyšší bit vlevo,
 * `1` = černá. Výplňové bity na konci řádku jsou vždy 0. Obranná kopie dat, `equals` přes obsah; `toString` nese
 * jen rozměry (logo může být vlastní podpis prodejce).
 */
class LogoUctenky private constructor(val sirka: Int, val vyska: Int, private val bity: ByteArray) {
    /** Kopie dat: `ceil(sirka / 8) × vyska` bajtů. */
    fun data(): ByteArray = bity.copyOf()

    /** Počet bajtů jednoho řádku. */
    val bajtuNaRadek: Int get() = bajtuNaRadek(sirka)

    /** Je bod ([x], [y]) černý? Mimo rozměry `false`. */
    fun cerny(x: Int, y: Int): Boolean {
        if (x !in 0 until sirka || y !in 0 until vyska) return false
        val b = bity[y * bajtuNaRadek + x / BITU].toInt()
        return (b shr (BITU - 1 - x % BITU)) and 1 == 1
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        return other is LogoUctenky && sirka == other.sirka && vyska == other.vyska && bity.contentEquals(other.bity)
    }

    override fun hashCode(): Int = 31 * (31 * sirka + vyska) + bity.contentHashCode()

    override fun toString() = "LogoUctenky(${sirka}x$vyska)"

    companion object {
        const val MAX_SIRKA = 384
        const val MAX_VYSKA = 240
        const val MIN = 8
        private const val BITU = 8

        /** Počet bajtů řádku široký [sirka] bodů. */
        fun bajtuNaRadek(sirka: Int): Int = (sirka + BITU - 1) / BITU

        /**
         * Logo z hotových bitů, nebo `null`: rozměry mimo [MIN]–[MAX_SIRKA] × [MIN]–[MAX_VYSKA], špatná délka dat
         * nebo nenulový výplňový bit. Data se zkopírují.
         */
        fun z(sirka: Int, vyska: Int, data: ByteArray): LogoUctenky? {
            val naRadek = bajtuNaRadek(sirka)
            val platne = sirka in MIN..MAX_SIRKA && vyska in MIN..MAX_VYSKA && data.size == naRadek * vyska &&
                vyplnJeNulova(sirka, vyska, data)
            return if (platne) LogoUctenky(sirka, vyska, data.copyOf()) else null
        }

        /** Výplňové bity (za posledním bodem řádku) jsou ve všech řádcích 0. */
        private fun vyplnJeNulova(sirka: Int, vyska: Int, data: ByteArray): Boolean {
            val naRadek = bajtuNaRadek(sirka)
            val maska = (1 shl (naRadek * BITU - sirka)) - 1
            return (0 until vyska).all { y -> data[y * naRadek + naRadek - 1].toInt() and maska == 0 }
        }
    }
}
