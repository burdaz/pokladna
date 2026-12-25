package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pevná ID notifikací evidence: různá pro každou dvojici a u starších důvodů neměnná mezi verzemi aplikace. */
class IdNotifikaceTest {
    @Test
    fun idJsouRuznaAStala() {
        val vse = EetEnvironment.entries.flatMap { p -> DuvodNotifikace.entries.map { idNotifikace(p, it) } }
        assertEquals(vse.size, vse.toSet().size)
        val puvodni = listOf(DuvodNotifikace.TRZBY_CEKAJI, DuvodNotifikace.EVIDENCE_NEBEZI, DuvodNotifikace.ODLOZENE_DB)
        assertEquals(
            (9100..9105).toList(),
            EetEnvironment.entries.flatMap { p -> puvodni.map { idNotifikace(p, it) } },
        )
    }
}
