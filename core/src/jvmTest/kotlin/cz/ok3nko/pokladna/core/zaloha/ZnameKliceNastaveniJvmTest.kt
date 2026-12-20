package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.ZnameKliceNastaveni
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Každý klíč tabulky `nastaveni` deklarovaný v produkčním kódu `core` (`const val KLIC_… = "…"`, `KONTROLA_PO_MIGRACI`)
 * je v [ZnameKliceNastaveni] (nebo je to klíč stavu obnovy, který obnova maže). Nový klíč bez zápisu do seznamu test
 * shodí, takže ho obnova nezahodí jako neznámý.
 */
class ZnameKliceNastaveniJvmTest {
    private val deklarace = Regex("""const val (KLIC_[A-Z_]+|KONTROLA_PO_MIGRACI)\s*=\s*"([^"]+)"""")

    /** Klíče, které nejsou v `nastaveni`: audit `rucne=`/`posledni=` (volba Z) a stav obnovy mazaný přípravou. */
    private val mimoSeznam = setOf(
        "rucne",
        "posledni",
        "obnova.ceka_volba",
        "obnova.vylouceno",
        "obnova.neuplna",
        "zaloha.posledni",
    )

    @Test
    fun kazdyKlicVKoduJeVSeznamu() {
        val koren = File("src/commonMain/kotlin")
        val vse = koren.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { f ->
            deklarace.findAll(f.readText()).map { it.groupValues[2] }
        }.toList()
        assertTrue(vse.size >= 5, "sken musí najít deklarace klíčů")
        val chybi = vse.filter { it !in mimoSeznam && !ZnameKliceNastaveni.znamy(it, "1;x") }
        assertEquals(emptyList(), chybi, "klíče `nastaveni` mimo ZnameKliceNastaveni")
    }
}
