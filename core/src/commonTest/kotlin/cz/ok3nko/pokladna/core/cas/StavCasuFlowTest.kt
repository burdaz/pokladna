package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/32 kap. 4.3: `StavCasu.monoNespolehlive` ze `SnimekPameti` (UI fáze 4 z něj odvodí nápovědu k hodinám). */
class StavCasuFlowTest {
    @Test
    fun monoNespolehliveSeObjeviVeStavuCasu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        assertFalse(c.cas.value.monoNespolehlive)
        o.mereni(c, napredS = 0)
        assertFalse(c.cas.value.monoNespolehlive)
        // monotónní hodiny spánek nepočítají: další měření kotvě neodpovídá
        o.hodiny.spanek(8 * 3_600, monoPocita = false)
        o.mereni(c, napredS = 0, pokusId = 2, trzbaId = 2)
        assertTrue(c.cas.value.monoNespolehlive)
        assertFalse(c.cas.value.zivy)
    }
}
