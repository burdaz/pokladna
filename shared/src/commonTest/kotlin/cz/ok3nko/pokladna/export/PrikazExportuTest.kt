package cz.ok3nko.pokladna.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PrikazExportuTest {
    @Test
    fun zakodovaniADekodovaniKazdehoDruhu() {
        val prikazy = listOf(
            PrikazExportu.Rocni(2027, 11),
            PrikazExportu.Rocni(2027, null),
            PrikazExportu.KopiePredMazanim(2027, 5),
            PrikazExportu.KopiePredMazanim(2027, null),
            PrikazExportu.RocniNeuplny(2028),
            PrikazExportu.Uzaverky,
        )
        prikazy.forEach { assertEquals(it, PrikazExportu.dekoduj(it.zakoduj())) }
    }

    @Test
    fun porusenyZapisSeZahodi() {
        val porusene = listOf(null, "", "X", "R", "R:abc:1", "R:2027:x", "N:", "N:x", "M:", "M:2027:x")
        porusene.forEach { assertNull(PrikazExportu.dekoduj(it), it) }
    }

    @Test
    fun zapisNeseJenDruhRokAId() {
        // nikdy URI, cesta ani bajty: jen krátký textový tvar
        assertEquals("R:2027:11", PrikazExportu.Rocni(2027, 11).zakoduj())
        assertEquals("M:2027:11", PrikazExportu.KopiePredMazanim(2027, 11).zakoduj())
        assertEquals("R:2027:", PrikazExportu.Rocni(2027, null).zakoduj())
        assertEquals("N:2028", PrikazExportu.RocniNeuplny(2028).zakoduj())
        assertEquals("U", PrikazExportu.Uzaverky.zakoduj())
    }

    @Test
    fun druhTextuPodlePrikazu() {
        assertEquals(DruhTextuExportu.ROCNI, PrikazExportu.Rocni(2027, null).druhTextu)
        assertEquals(DruhTextuExportu.NEUPLNY, PrikazExportu.RocniNeuplny(2027).druhTextu)
        assertEquals(DruhTextuExportu.UZAVERKY, PrikazExportu.Uzaverky.druhTextu)
    }
}
