package cz.ok3nko.pokladna.prostredi

import cz.ok3nko.pokladna.pozadi.jeHlavniProces
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/45 kap. 3.1: druh procesu z názvu procesu (jediné místo odvození v adaptéru pojistky). */
class DruhProcesuTest {
    private val balicek = "cz.ok3nko.pokladna"

    @Test
    fun presnaShodaJeHlavni() {
        assertEquals(DruhProcesu.HLAVNI, druhProcesu(balicek, balicek))
    }

    @Test
    fun presnaPriponaZkouskaJeZkouska() {
        assertEquals(DruhProcesu.ZKOUSKA, druhProcesu("$balicek:zkouska", balicek))
    }

    @Test
    fun cokolivJinehoJeJiny() {
        val jine = listOf(
            null,
            "",
            "$balicek:remote",
            "$balicek:Zkouska",
            "$balicek:zkouska2",
            "$balicek:zkouska:x",
            "$balicek:",
            "$balicek.debug:zkouska",
            "$balicek.zkouska",
            "x$balicek",
            " $balicek",
            "$balicek ",
            "$balicek:zkouska ",
        )
        for (nazev in jine) assertEquals(DruhProcesu.JINY, druhProcesu(nazev, balicek), "nazev=$nazev")
    }

    /** Ladicí binárka má jiný balíček: zkouška v ní vychází z jeho názvu (a pojistka ji pak zablokuje, P7). */
    @Test
    fun ladiciBalicekMaVlastniZkusebniProces() {
        assertEquals(DruhProcesu.ZKOUSKA, druhProcesu("$balicek.debug:zkouska", "$balicek.debug"))
        assertEquals(DruhProcesu.JINY, druhProcesu("$balicek:zkouska", "$balicek.debug"))
    }

    @Test
    fun jeHlavniProcesJeJenHlavni() {
        assertTrue(jeHlavniProces(balicek, balicek))
        assertFalse(jeHlavniProces("$balicek:zkouska", balicek))
        assertFalse(jeHlavniProces(null, balicek))
    }
}
