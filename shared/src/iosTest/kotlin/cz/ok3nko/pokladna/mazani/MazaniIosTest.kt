package cz.ok3nko.pokladna.mazani

import cz.ok3nko.pokladna.export.exportDatDostupny
import kotlin.test.Test
import kotlin.test.assertFalse

class MazaniIosTest {
    /** Mazání vyžaduje uloženou a zpětně přečtenou kopii: dokud iOS nemá soubory, není cesta na Export ani na ně. */
    @Test
    fun bezExportuDatNeniMazani() = assertFalse(exportDatDostupny())
}
