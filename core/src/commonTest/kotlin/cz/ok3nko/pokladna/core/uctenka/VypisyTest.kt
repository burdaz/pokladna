package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertFalse

/** `toString` typů účtenky neobsahuje EIČ, adresu ani jméno a obsah účtenky (docs/34 U16). */
class VypisyTest {
    private val citlive = listOf("CZ12345678", "Medová", "Novák", "Brno", "12345678", "Med květový", "360,00")

    private fun overBezCitlivych(vararg objekty: Any) {
        for (o in objekty) {
            val s = o.toString()
            for (c in citlive) assertFalse(s.contains(c), "${o::class.simpleName}: '$s' obsahuje '$c'")
        }
    }

    @Test
    fun typyUctenky() {
        val v = vydani(eic = true, popis = "Med květový")
        val u = SestaveniUctenky.sestav(v, TEXTY)
        overBezCitlivych(v, v.doklad, v.prodejce, v.polozky.first(), u, *u.radky.toTypedArray())
    }

    @Test
    fun vystupRozvrzeni() {
        val u = SestaveniUctenky.sestav(vydani(eic = true), TEXTY)
        val r = Rozvrzeni.rozvrhni(u, 32f) { t, _ -> t.length.toFloat() }
        overBezCitlivych(*r.toTypedArray())
    }

    @Test
    fun vydaniAVysledky() {
        val u = SestaveniUctenky.sestav(vydani(), TEXTY)
        overBezCitlivych(VydanaUctenka(u, 1, true, false), NahledVydani(false, true, "Med květový"))
    }
}
