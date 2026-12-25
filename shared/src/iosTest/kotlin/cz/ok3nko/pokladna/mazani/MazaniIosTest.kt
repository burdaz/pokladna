package cz.ok3nko.pokladna.mazani

import cz.ok3nko.pokladna.export.exportDatDostupny
import kotlin.test.Test
import kotlin.test.assertTrue

class MazaniIosTest {
    /** Soubory exportu (zápis, čtení zpět, kopie) na iOS jsou (docs/53, B1b): Export a mazání roku mají podklad. */
    @Test
    fun sExportemDatJeMazaniDostupne() = assertTrue(exportDatDostupny())
}
