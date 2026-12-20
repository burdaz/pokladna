package cz.ok3nko.pokladna.zkouska

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** docs/45 kap. 3.4: „Tohle není ostrý provoz“ před prvním prodejem po spuštění a pak každý další den. */
class PripominkaZkouskyTest {
    private var dnes = "20. 12. 2026"
    private val prodeje = mutableListOf<String>()
    private val brana = BranaProdeje(PripominkaZkousky { dnes })

    private fun prodej(nazev: String) = brana.pust { prodeje += nazev }

    @Test
    fun prvniProdejCekaNaPotvrzeniADalsiTyzDenUzNe() {
        prodej("a")
        assertNotNull(brana.ceka)
        assertEquals(emptyList(), prodeje)

        brana.pokracuj()
        assertEquals(listOf("a"), prodeje)
        assertNull(brana.ceka)

        prodej("b")
        assertEquals(listOf("a", "b"), prodeje)
        assertNull(brana.ceka)
    }

    @Test
    fun dalsiDenSePripomeneZnovu() {
        prodej("a")
        brana.pokracuj()
        dnes = "21. 12. 2026"
        prodej("b")
        assertEquals(listOf("a"), prodeje)
        brana.pokracuj()
        prodej("c")
        assertEquals(listOf("a", "b", "c"), prodeje)
    }

    @Test
    fun zruseniNicNeprodaAPripomeneSePriDalsimProdeji() {
        prodej("a")
        brana.zavri()
        brana.pokracuj() // opožděné ťuknutí na zavřený dialog
        assertEquals(emptyList(), prodeje)

        prodej("b")
        assertEquals(emptyList(), prodeje)
        brana.pokracuj()
        assertEquals(listOf("b"), prodeje)
    }

    @Test
    fun dvojiTuknutiNaPokracovatProdaJednou() {
        prodej("a")
        repeat(2) { brana.pokracuj() }
        assertEquals(listOf("a"), prodeje)
    }

    @Test
    fun mimoZkouskuSeNicNepripomina() {
        BranaProdeje(null).pust { prodeje += "ostry" }
        assertEquals(listOf("ostry"), prodeje)
    }
}
