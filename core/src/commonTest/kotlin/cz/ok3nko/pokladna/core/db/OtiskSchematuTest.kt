package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Otisk `sqlite_master` (docs/32 kap. 5.4): čerstvá DB patří do `OTISKY[aktuální]` (JVM, iOS, Android API 31 a 35).
 * Při neshodě se vypíšou **jen chybějící varianty k doplnění** (generátor), nikdy celá nová množina.
 */
class OtiskSchematuTest {
    private val verze = PokladnaDb.Schema.version

    @Test
    fun cerstvaDbPatriDoPovolenychOtisku() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val povolene = OTISKY[verze] ?: fail("OTISKY neobsahuje aktuální verzi – spusť generátor")
            val skutecne = OtiskSchematu.spocti(d)
            val chybejici = skutecne.filter { (k, o) -> o !in povolene[k].orEmpty() }
            if (chybejici.isNotEmpty() || skutecne.keys != povolene.keys) {
                fail(
                    "Otisky schématu neodpovídají; spusť OtiskSchematuGenerator.\n" +
                        "Chybějící varianty: " + chybejici.entries.joinToString { "${it.key} = ${it.value}" } +
                        "\nObjekty navíc: ${skutecne.keys - povolene.keys}" +
                        "\nObjekty chybí: ${povolene.keys - skutecne.keys}",
                )
            }
            assertNull(OtiskSchematu.over(d, verze, OTISKY))
        }
    }

    @Test
    fun otiskPokryvaVsechnyObjektyBezInternich() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val klice = OtiskSchematu.spocti(d).keys
            // `sqlite_sequence` a autoindexy (`sql IS NULL`) jsou deterministické a do otisku patří
            val interni = klice.filter { it.split(':')[1].startsWith("sqlite_") }.toSet()
            assertEquals(ZLATY_SEZNAM_V1.toSet(), klice - interni)
            val sekvence = "table:sqlite_sequence:sqlite_sequence"
            assertTrue(interni.all { it == sekvence || "index:sqlite_autoindex_" in it }, "$interni")
        }
    }

    /** Vynechané jsou jen statistiky plánovače a `android_metadata`; ostatní (i index nad nimi) je součástí otisku. */
    @Test
    fun vynechaneJenPresnyAllowlist() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            d.exec("ANALYZE") // vytvoří sqlite_stat1
            d.exec("CREATE TABLE IF NOT EXISTS android_metadata (locale TEXT)")
            assertNull(OtiskSchematu.over(d, verze, OTISKY))
            d.exec("CREATE INDEX am_i ON android_metadata (locale)")
            val n = assertNotNull(OtiskSchematu.over(d, verze, OTISKY))
            assertEquals(listOf("index:am_i:android_metadata"), n.navic)
        }
    }

    /** Produkční háky otevření používají přímo [OTISKY] (žádná jiná, nepřepsatelná kopie). */
    @Test
    fun produkcniHakyPouzivajiOtisky() {
        assertSame(OTISKY, HakyOtevreni().otisky)
    }

    @Test
    fun zmenaObjektuJeNeshoda() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            d.exec("DROP TRIGGER udalost_typ_i")
            val n = assertNotNull(OtiskSchematu.over(d, verze, OTISKY))
            assertEquals(listOf("trigger:udalost_typ_i:udalost"), n.chybi)
            assertEquals(emptyList(), n.navic)
            assertEquals(emptyList(), n.zmenene)
            d.exec("CREATE TABLE navic (a INTEGER)")
            val n2 = assertNotNull(OtiskSchematu.over(d, verze, OTISKY))
            assertEquals(listOf("table:navic:navic"), n2.navic)
            assertEquals(2, n2.pocet)
        }
    }

    @Test
    fun zmenenaMezeraJeNeshoda() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val klic = "index:trzba_cas:trzba"
            val povolene = OTISKY.getValue(verze)
            val jinyOtisk = mapOf(verze to (povolene + (klic to setOf("0".repeat(64)))))
            val n = assertNotNull(OtiskSchematu.over(d, verze, jinyOtisk))
            assertEquals(listOf(klic), n.zmenene)
            // povolená varianta navíc (po upgradu SQLDelight) shodu nenarušuje
            val dveVarianty = mapOf(verze to (povolene + (klic to (povolene.getValue(klic) + "1".repeat(64)))))
            assertNull(OtiskSchematu.over(d, verze, dveVarianty))
        }
    }

    @Test
    fun chybejiciVerzeVOtiscichJeNeshodaFailClosed() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val n = assertNotNull(OtiskSchematu.over(d, 99, OTISKY))
            assertEquals(OtiskSchematu.spocti(d).keys.sorted(), n.navic)
            assertTrue(n.navic.containsAll(ZLATY_SEZNAM_V1))
        }
    }

    @Test
    fun crlfSeNormalizujeJenNaLf() {
        assertEquals(OtiskSchematu.otisk("a\nb"), OtiskSchematu.otisk("a\r\nb"))
        assertTrue(OtiskSchematu.otisk("a b") != OtiskSchematu.otisk("a  b"), "bílé znaky se nenormalizují")
        assertTrue(OtiskSchematu.otisk("a") != OtiskSchematu.otisk("A"))
        assertEquals(64, OtiskSchematu.otisk("").length)
    }

    @Test
    fun sanitaceNazvuProLog() {
        assertEquals("trigger:udalost_typ_i:udalost", OtiskSchematu.sanitujNazev("trigger:udalost_typ_i:udalost"))
        assertEquals("<jiný>", OtiskSchematu.sanitujNazev("a b"))
        assertEquals("<jiný>", OtiskSchematu.sanitujNazev("příliš"))
        assertEquals("<jiný>", OtiskSchematu.sanitujNazev("a".repeat(65)))
        assertEquals("a".repeat(64), OtiskSchematu.sanitujNazev("a".repeat(64)))
    }
}
