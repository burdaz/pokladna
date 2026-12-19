package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.db.VysledekUklidu
import cz.ok3nko.pokladna.prostredi.Provoz
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** docs/45 kap. 3.5, 4: podmínky úklidu (jen ZKUSEBNI, jen „nová“, jen dokud DB nebyla otevřená). */
class PodminkyUklidu {
    private var volani = 0
    private val uklid = UklidZkousky {
        volani++
        VysledekUklidu.Uklizeno
    }

    @Test
    fun splneneVolaCore() {
        assertEquals(VysledekUklidu.Uklizeno, uklid.uklid(Provoz.ZKUSEBNI, nova = true, dbOtevrena = false))
        assertEquals(1, volani)
    }

    @Test
    fun jinyProvozNevolaCore() {
        for (p in listOf(Provoz.OSTRY, Provoz.VYVOJ)) assertNull(uklid.uklid(p, nova = true, dbOtevrena = false))
        assertEquals(0, volani)
    }

    @Test
    fun bezUdajeNovaNevolaCore() {
        assertNull(uklid.uklid(Provoz.ZKUSEBNI, nova = null, dbOtevrena = false))
        assertNull(uklid.uklid(Provoz.ZKUSEBNI, nova = false, dbOtevrena = false))
        assertEquals(0, volani)
    }

    @Test
    fun sOtevrenouDbNevolaCore() {
        assertNull(uklid.uklid(Provoz.ZKUSEBNI, nova = true, dbOtevrena = true))
        assertEquals(0, volani)
    }

    @Test
    fun stavDbSeJednouOtevreniNevraci() {
        val s = StavDbZkousky()
        assertEquals(false, s.jeOtevrena())
        s.oznacOtevreni()
        assertEquals(true, s.jeOtevrena())
    }
}
