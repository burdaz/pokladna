package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VstupyPraceTest {
    @Test
    fun hlavniProcesJenPriShodeSBalickem() {
        assertTrue(jeHlavniProces("cz.ok3nko.pokladna", "cz.ok3nko.pokladna"))
        assertFalse(jeHlavniProces("cz.ok3nko.pokladna:remote", "cz.ok3nko.pokladna"))
        assertFalse(jeHlavniProces(null, "cz.ok3nko.pokladna"))
        assertFalse(jeHlavniProces("", "cz.ok3nko.pokladna"))
    }

    @Test
    fun spoustecZVstupuJenTriPovoleneHodnoty() {
        assertEquals(Spoustec.PLAN, spoustecZVstupu("PLAN"))
        assertEquals(Spoustec.POZADI, spoustecZVstupu("POZADI"))
        assertEquals(Spoustec.SIT, spoustecZVstupu("SIT"))
        for (neplatny in listOf("START", "POPREDI", "RUCNE", "plan", "", " PLAN")) {
            assertNull(spoustecZVstupu(neplatny), neplatny)
        }
        assertNull(spoustecZVstupu(null))
    }

    @Test
    fun vstupSpoustecePrijmaJenPovolene() {
        for (s in listOf(Spoustec.PLAN, Spoustec.POZADI, Spoustec.SIT)) {
            assertEquals(s, spoustecZVstupu(vstupSpoustece(s)))
        }
        assertFailsWith<IllegalStateException> { vstupSpoustece(Spoustec.RUCNE) }
    }
}
