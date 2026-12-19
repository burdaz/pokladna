package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.prostredi.Provoz
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/45 kap. 3.5, 4: podmínky úklidu (jen ZKUSEBNI, jen „nová“, jen dokud DB nebyla otevřená). */
class PodminkyUklidu {
    @Test
    fun jenZkusebniNovaAZavrenaDb() {
        for (provoz in Provoz.entries) {
            for (nova in listOf(true, false, null)) {
                for (otevrena in listOf(true, false)) {
                    val ocekavano = provoz == Provoz.ZKUSEBNI && nova == true && !otevrena
                    assertEquals(ocekavano, smiUklidit(provoz, nova, otevrena), "$provoz $nova $otevrena")
                }
            }
        }
        assertTrue(smiUklidit(Provoz.ZKUSEBNI, nova = true, dbOtevrena = false))
        assertFalse(smiUklidit(Provoz.OSTRY, nova = true, dbOtevrena = false))
    }

    @Test
    fun stavDbSeJednouOtevreniNevraci() {
        val s = StavDbZkousky()
        assertFalse(s.jeOtevrena())
        s.oznacOtevreni()
        assertTrue(s.jeOtevrena())
    }
}
