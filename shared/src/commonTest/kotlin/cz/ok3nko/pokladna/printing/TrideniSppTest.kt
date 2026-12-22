package cz.ok3nko.pokladna.printing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrideniSppTest {

    private fun z(nazev: String, major: Int?, spp: Boolean = false, adresa: String = "AA:BB:CC:DD:EE:FF") =
        ZarizeniSpp(adresa, nazev, major, spp)

    @Test
    fun tiskarnaJeJenImaging() {
        assertTrue(TrideniSpp.zarad(0x600, false).pravdepodobneTiskarna)
        for (major in listOf(null, 0x000, 0x1F00, 0x100, 0x400)) {
            assertFalse(TrideniSpp.zarad(major, true).pravdepodobneTiskarna, "major=$major")
        }
    }

    @Test
    fun jineZarizeniJsouJenZnameNetiskovkyTridy() {
        for (major in listOf(0x100, 0x200, 0x300, 0x400, 0x500, 0x700, 0x800, 0x900)) {
            assertTrue(TrideniSpp.zarad(major, false).jineZarizeni, "major=$major")
        }
        for (major in listOf(null, 0x000, 0x600, 0x1F00, 0x1234)) {
            assertFalse(TrideniSpp.zarad(major, false).jineZarizeni, "major=$major")
        }
    }

    @Test
    fun poradiSkupinANazvu() {
        val seznam = TrideniSpp.kandidati(
            listOf(
                z("sluchátka", 0x400, spp = true),
                z("neznámé b", null),
                z("Neznámé a", 0x1F00),
                z("se službou", null, spp = true),
                z("tiskárna", 0x600),
                z("auto", 0x200),
            ),
        )
        assertEquals(
            listOf("tiskárna", "se službou", "Neznámé a", "neznámé b", "auto", "sluchátka"),
            seznam.map { it.nazev },
        )
        assertEquals(listOf(false, false, false, false, true, true), seznam.map { it.jineZarizeni })
    }

    @Test
    fun kandidatMaDruhKonecAdresyAOcistenyNazev() {
        val k = TrideniSpp.kandidati(listOf(z("PT\u202E-210\u0007", 0x600, adresa = "00:11:22:33:A1:B2"))).single()
        assertEquals(DruhPripojeni.SPP, k.druh)
        assertEquals("PT-210", k.nazev)
        assertEquals("A1:B2", k.konecAdresy)
        assertNull(k.rssi)
    }

    @Test
    fun nejvysMaxAZustanouNejlepsi() {
        val mnoho = (0 until SberKandidatu.MAX + 20).map { z("x$it", 0x400, adresa = "adresa$it") }
        val seznam = TrideniSpp.kandidati(mnoho + z("tiskárna", 0x600, adresa = "T"))
        assertEquals(SberKandidatu.MAX, seznam.size)
        assertEquals("tiskárna", seznam.first().nazev)
    }
}
