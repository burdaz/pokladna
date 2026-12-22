package cz.ok3nko.pokladna.core.mazani

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Mazací dotazy a zápis auditu ročního mazání smí v produkčním kódu volat jen `RocniMazaniDb` (docs/48 kap. 3.3).
 * Zdroje `core` i `shared`; ostatní soubory smějí typ `ROCNI_MAZANI` jen číst (validátor, výčet, mapa triggerů).
 */
class MazaniJenVBalikuJvmTest {
    private val labely = listOf(
        "prevestStornaMazani",
        "smazatRokMazani",
        "smazatRezervaceMazani",
        "smazatCislaMazani",
        "smazatRadyMazani",
        "zapsatRocniMazani",
    )

    private val soubory = listOf(File("src"), File("../shared/src")).flatMap { m ->
        m.listFiles().orEmpty().filter { it.isDirectory && !it.name.contains("Test") }
            .flatMap { z -> z.walkTopDown().filter { it.extension == "kt" } }
    }

    @Test
    fun mazaciDotazyVolaJenSluzba() {
        assertTrue(soubory.size > 100, "sken musí najít produkční zdroje: ${soubory.size}")
        for (l in labely) {
            assertEquals(listOf("RocniMazaniDb.kt"), soubory.filter { l in it.readText() }.map { it.name }, l)
        }
    }

    /** Obecný `zapsat` s typem `ROCNI_MAZANI` nesmí obejít `zapsatRocniMazani`. */
    @Test
    fun typAudituJenVeVyctuAValidatoru() {
        val vyraz = Regex("""TypUdalosti\.ROCNI_MAZANI""")
        assertEquals(emptyList(), soubory.filter { vyraz.containsMatchIn(it.readText()) }.map { it.name })
    }
}
