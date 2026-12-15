package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Otisk `sqlite_master` (docs/32 kap. 5.4): čerstvá DB patří do `OTISKY[aktuální]` (JVM, iOS, Android API 31 a 35).
 * Při neshodě se vypíšou **jen chybějící varianty k doplnění** (generátor), nikdy celá nová množina.
 */
class OtiskSchematuTest {

    @Test
    fun cerstvaDbPatriDoPovolenychOtisku() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val povolene = OTISKY[PokladnaDb.Schema.version] ?: fail("OTISKY neobsahuje aktuální verzi – spusť generátor")
            val skutecne = OtiskSchematu.spocti(d)
            val chybejici = skutecne.filter { (k, o) -> o !in povolene[k].orEmpty() }
            if (chybejici.isNotEmpty() || skutecne.keys != povolene.keys) {
                fail(
                    "Otisky schématu neodpovídají; spusť OtiskSchematuGenerator.\n" +
                        "Chybějící varianty: " + chybejici.entries.joinToString { "${it.key} = ${it.value}" } +
                        "\nObjekty navíc: ${skutecne.keys - povolene.keys}\nObjekty chybí: ${povolene.keys - skutecne.keys}",
                )
            }
            assertNull(OtiskSchematu.over(d, PokladnaDb.Schema.version, OTISKY))
        }
    }

    @Test
    fun otiskPokryvaVsechnyObjektyBezInternich() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            assertEquals(ZLATY_SEZNAM_V1.toSet(), OtiskSchematu.spocti(d).keys)
        }
    }

    @Test
    fun zmenaObjektuJeNeshoda() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            d.exec("DROP TRIGGER udalost_typ_i")
            val n = assertNotNull(OtiskSchematu.over(d, PokladnaDb.Schema.version, OTISKY))
            assertEquals(listOf("trigger:udalost_typ_i:udalost"), n.chybi)
            assertEquals(emptyList(), n.navic)
            assertEquals(emptyList(), n.zmenene)
            d.exec("CREATE TABLE navic (a INTEGER)")
            val n2 = assertNotNull(OtiskSchematu.over(d, PokladnaDb.Schema.version, OTISKY))
            assertEquals(listOf("table:navic:navic"), n2.navic)
            assertEquals(2, n2.pocet)
        }
    }

    @Test
    fun zmenenaMezeraJeNeshoda() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val klic = "index:trzba_cas:trzba"
            val povolene = OTISKY.getValue(PokladnaDb.Schema.version)
            val upravene = povolene + (klic to setOf("0".repeat(64)))
            val n = assertNotNull(OtiskSchematu.over(d, PokladnaDb.Schema.version, mapOf(PokladnaDb.Schema.version to upravene)))
            assertEquals(listOf(klic), n.zmenene)
            // povolená varianta navíc (po upgradu SQLDelight) shodu nenarušuje
            val dvaVarianty = povolene + (klic to (povolene.getValue(klic) + "1".repeat(64)))
            assertNull(OtiskSchematu.over(d, PokladnaDb.Schema.version, mapOf(PokladnaDb.Schema.version to dvaVarianty)))
        }
    }

    @Test
    fun chybejiciVerzeVOtiscichJeNeshodaFailClosed() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val n = assertNotNull(OtiskSchematu.over(d, 99, OTISKY))
            assertEquals(ZLATY_SEZNAM_V1.sorted(), n.navic)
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
