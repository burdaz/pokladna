package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ExportRokyJenOvereniTest {
    @Test
    fun rokyVJenOvereniNicNevraci() = sCore { adresar ->
        pripravDb(adresar, rezim = RezimDb.JEN_OVERENI) { it.pokladna() }
        val c = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ExportVysledek.JenOvereni, c.export.roky())
    }

    @Test
    fun nazevZalohyJePlatnyJenVeSpravnemTvaru() {
        listOf(
            "pokladna_PROD_zaloha_20261219_1805_v1.zip",
            "pokladna_TEST_zaloha_20270109_0425_v1.zip",
        ).forEach { kotlin.test.assertTrue(NazvyExportu.jePlatny(it), it) }
        listOf(
            "pokladna_PROD_zaloha_20261219_1805_v1.csv",
            "pokladna_PROD_zaloha_20261219_1805_v1.zip.tmp",
            "pokladna_PROD_zaloha_2026_1805_v1.zip",
            "../pokladna_PROD_zaloha_20261219_1805_v1.zip",
            "pokladna_XXX_zaloha_20261219_1805_v1.zip",
        ).forEach { kotlin.test.assertFalse(NazvyExportu.jePlatny(it), it) }
    }

    @Test
    fun rokyVBeznemRezimuFunguji() = sCore { adresar ->
        pripravDb(adresar) { it.pokladna() }
        val c = Otevirac(adresar).ok()
        assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky())
    }
}
