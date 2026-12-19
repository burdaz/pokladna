package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class VstupyPraceTest {
    // druh procesu (hlavní, zkouška, jiný) testuje DruhProcesuTest: odvozuje se jen v adaptéru pojistky (docs/45)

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
