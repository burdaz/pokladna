package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.format.EetValidation
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Validace údajů pokladny (docs/25 kap. 6.4, 6.5; kontrolor 3, P4 A) – čistá. */
class ValidacePokladnyTest {

    /** Platné EIČ (FS vzory, IČO mod 11, RČ dělitelné 11, výjimka RČ 1954–1985, RČ před 1954) bez varování. */
    @Test
    fun kontrolniSoucetEic() {
        for (eic in listOf("CZ00000019", "CZ683555118", "CZ8551015704", "CZ5401010110", "CZ25596641")) {
            assertTrue(ValidacePokladny.eicKontrolniSoucet(eic), eic)
        }
        for (eic in listOf("CZ00000018", "CZ8551015705", "CZ5401010111", "CZ25596642", "CZ1", "SK00000019")) {
            assertFalse(ValidacePokladny.eicKontrolniSoucet(eic), eic)
        }
    }

    @Test
    fun tvrdaPoleAVarovani() {
        val ok = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2_000)
        assertEquals(emptyList(), ValidacePokladny.neplatnaPole(ok))
        assertEquals(emptySet(), ValidacePokladny.varovani(ok))
        assertEquals(
            listOf("eicPopl", "idJednotky", "idPokl", "mezniDobaMs"),
            ValidacePokladny.neplatnaPole(UdajePokladny("CZ123", 1_000_000_000, "a".repeat(21), 20_001)),
        )
        assertEquals(listOf("idPokl"), ValidacePokladny.neplatnaPole(ok.copy(idPokl = "")))
        assertEquals(listOf("idPokl"), ValidacePokladny.neplatnaPole(ok.copy(idPokl = "Pokladna č. 1")))
        assertEquals(emptyList(), ValidacePokladny.neplatnaPole(ok.copy(mezniDobaMs = 20_000)))
        val spatne = UdajePokladny("CZ00000018", 15, "MOBIL-AB23", 2_000)
        assertEquals(setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA), ValidacePokladny.varovani(spatne))
        assertEquals(emptySet(), ValidacePokladny.varovani(spatne, idJednotky = false))
    }

    /** Chybný součet je chyba, ledaže je EIČ shodný s certifikátem; 9 číslic a správný součet projdou. */
    @Test
    fun eicSoucetChyba() {
        assertTrue(ValidacePokladny.eicSoucetChyba("CZ00000018") { false })
        assertTrue(ValidacePokladny.eicSoucetChyba("CZ1234567890") { false })
        assertFalse(ValidacePokladny.eicSoucetChyba("CZ00000018") { true })
        assertFalse(ValidacePokladny.eicSoucetChyba("CZ00000019") { false })
        assertFalse(ValidacePokladny.eicSoucetChyba("CZ683555118") { false })
    }

    /** P4 A: `MOBIL-` + 4 znaky bez 0/O, 1/I; projde STRING20; náhodné (ne ze Z), deterministické se semínkem. */
    @Test
    fun vychoziIdPokl() {
        val vzor = Regex("^MOBIL-[A-HJ-NP-Z2-9]{4}$")
        assertEquals(32, UdajePokladny.ABECEDA_ID_POKL.length)
        assertTrue(UdajePokladny.ABECEDA_ID_POKL.none { it in "0O1I" })
        val vse = (0 until 500).map { UdajePokladny.vychoziIdPokl(Random(it)) }
        assertTrue(vse.all { vzor.matches(it) && EetValidation.STRING20.matches(it) }, vse.toString())
        assertTrue(vse.toSet().size > 400, "náhodné: ${vse.toSet().size}")
        assertEquals(UdajePokladny.vychoziIdPokl(Random(3)), UdajePokladny.vychoziIdPokl(Random(3)))
        assertEquals(UdajePokladny.ABECEDA_ID_POKL.toSet(), vse.joinToString("") { it.drop(6) }.toSet())
    }
}
