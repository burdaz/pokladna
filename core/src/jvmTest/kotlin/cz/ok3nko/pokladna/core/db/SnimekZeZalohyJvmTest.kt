package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Migrace bez souboru snímku ([Snimek.ZeZalohy]) smí běžet jen nad dočasnou kopií zálohy (docs/48 kap. 4.1):
 * v produkčním kódu ho smí použít jen `PripravaObnovy`. Provozní DB bez snímku nemigruje.
 */
class SnimekZeZalohyJvmTest {
    @Test
    fun jenPripravaObnovyMigrujeBezSnimku() {
        val zdroje = File("src").listFiles().orEmpty().filter { it.name.endsWith("Main") || it.name == "jvmCommon" }
        val soubory = zdroje.flatMap { z -> z.walkTopDown().filter { it.extension == "kt" } }
        assertTrue(soubory.size > 50, "sken musí najít produkční zdroje")
        val pouziti = soubory.filter { "ZeZalohy" in it.readText() }.map { it.name }.toSet()
        assertEquals(setOf("SpravaSchematu.kt", "PripravaObnovy.kt"), pouziti)
        // ve správě schématu jen deklarace typu a větev s názvem pro audit, žádná výchozí hodnota
        val sprava = soubory.single { it.name == "SpravaSchematu.kt" }.readText()
        assertEquals(
            listOf(
                "data object ZeZalohy : Snimek",
                "Snimek.ZeZalohy -> if (sOtiskem) SNIMEK_ZALOHA else throw bezOtisku(z, na)",
            ),
            sprava.lines().map { it.trim() }.filter { "ZeZalohy" in it && !it.startsWith("*") },
        )
    }

    @Test
    fun provozniDbBezSnimkuNemigruje() = vAdresari { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val s = SouborDb(EetEnvironment.PLAYGROUND)
        val pred = platforma.cti(cesta(adresar, s.nazev))
        val sprava = ZalozeniDb(parametry(), verze = FALESNA_VERZE, migrace = { _, _, _ -> error("nemá běžet") })
        ocekavejChybu("Migrace bez snímku") { otevriDb(platforma.tovarna(adresar), s, sprava).close() }
        assertContentEquals(pred, platforma.cti(cesta(adresar, s.nazev)))
    }

    /** Kopie ze zálohy bez otisků nebo s verzí, kterou otisky neznají, se nemigruje (kontrola se nepřeskočí). */
    @Test
    fun zalohaBezOtiskuVerzeNemigruje() = vAdresari { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val s = SouborDb(EetEnvironment.PLAYGROUND)
        val pred = platforma.cti(cesta(adresar, s.nazev))
        for (otisky in listOf(null, OTISKY - VERZE_KODU)) {
            val sprava = ZalozeniDb(
                parametry(),
                kryti = Snimek.ZeZalohy,
                verze = FALESNA_VERZE,
                migrace = { _, _, _ -> error("nemá běžet") },
                otisky = otisky,
            )
            val e = ocekavejVyjimku<MigraceException> { otevriDb(platforma.tovarna(adresar), s, sprava).close() }
            assertEquals(VERZE_KODU to FALESNA_VERZE, e.z to e.na)
            assertEquals("Migrace zálohy bez otisku verze", e.cause?.message)
            assertContentEquals(pred, platforma.cti(cesta(adresar, s.nazev)))
        }
    }
}
