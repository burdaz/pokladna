package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.Uctenka

/** Platformní kreslení účtenky do rastru (PT2a; iOS do „iOS release“ nepodporuje). */
interface KreslicRastru {
    val podporovano: Boolean

    /** Jen rozvržení: výška a pruhy na požádání. */
    fun plan(u: Uctenka, sirkaBodu: Int): PlanRastru
}

/**
 * @property vyska výška v bodech
 * @property pruh hotový 1bitový pruh (`sirkaBodu / 8 * vyska` bajtů, MSB vlevo, 1 = černá)
 */
class PlanRastru(val vyska: Int, val pruh: (odY: Int, vyska: Int) -> ByteArray) {
    override fun toString() = "PlanRastru(vyska=$vyska)"
}

/** Převod na 1 bit (docs/47 kap. 6.1): práh luminance 50 %, průhlednost přes bílou, bez ditheringu. */
object Rastr {
    private const val BITU = 8
    private const val NEJVYSSI_BIT = 0x80
    private const val PLNE = 255
    private const val POSUN_A = 24
    private const val POSUN_R = 16
    private const val POSUN_G = 8
    private const val VAHA_R = 299
    private const val VAHA_G = 587
    private const val VAHA_B = 114

    /** 50 % z 255 v tisícinách (váhy dávají dohromady 1000). */
    private const val PRAH = 127_500

    /** [pixely] ARGB po řádcích (`sirka * vyska`); [sirka] je násobek 8. */
    fun zArgb(pixely: IntArray, sirka: Int, vyska: Int): ByteArray {
        require(sirka > 0 && sirka % BITU == 0) { "Šířka musí být násobek 8" }
        require(vyska >= 0 && pixely.size >= sirka * vyska) { "Málo pixelů" }
        val naRadek = sirka / BITU
        val vystup = ByteArray(naRadek * vyska)
        for (y in 0 until vyska) {
            for (x in 0 until sirka) {
                if (jeCerny(pixely[y * sirka + x])) {
                    val i = y * naRadek + x / BITU
                    vystup[i] = (vystup[i].toInt() or (NEJVYSSI_BIT shr (x % BITU))).toByte()
                }
            }
        }
        return vystup
    }

    private fun jeCerny(argb: Int): Boolean {
        val a = argb ushr POSUN_A
        fun naBile(slozka: Int) = (slozka * a + PLNE * (PLNE - a)) / PLNE
        val r = naBile((argb shr POSUN_R) and PLNE)
        val g = naBile((argb shr POSUN_G) and PLNE)
        val b = naBile(argb and PLNE)
        return VAHA_R * r + VAHA_G * g + VAHA_B * b < PRAH
    }
}
