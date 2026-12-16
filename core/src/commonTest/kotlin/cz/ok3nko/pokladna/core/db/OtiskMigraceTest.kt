package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Každé `databases/N.db` (v podobě textového dumpu `N.sql`, generovaného do `DUMPY_SCHEMATU`) se znovu postaví,
 * zmigruje na aktuální verzi a jeho otisk musí patřit mezi povolené (docs/32 kap. 5.4; JVM, iOS i Android).
 */
class OtiskMigraceTest {

    @Test
    fun dumpyExistujiProVsechnyVerze() {
        assertTrue(DUMPY_SCHEMATU.isNotEmpty(), "žádný dump databases/N.sql")
        assertTrue(PokladnaDb.Schema.version in DUMPY_SCHEMATU.keys, "chybí dump aktuální verze")
    }

    @Test
    fun kazdaStaraDbSeZmigrujeNaPovolenyOtisk() {
        for ((n, text) in DUMPY_SCHEMATU) {
            vAdresari { adresar ->
                val objekty = DumpSchematu.parse(text)
                otevriDb(platforma.tovarna(adresar), parametry().soubor, ZDumpu(n, objekty)).pouzij { d ->
                    assertEquals(n, d.userVersion())
                    assertShoda(d, n, "N.db v$n")
                    val aktualni = PokladnaDb.Schema.version
                    if (n < aktualni) {
                        vTransakci(d) { PokladnaDb.Schema.migrate(d, n, aktualni).value }
                        assertShoda(d, aktualni, "v$n po migraci")
                    }
                }
            }
        }
    }

    private fun assertShoda(d: SqlDriver, verze: Long, popis: String) {
        val neshoda = OtiskSchematu.over(d, verze, OTISKY)
        if (neshoda != null) {
            val skutecne = OtiskSchematu.spocti(d)
            fail(
                "$popis: otisk neodpovídá povoleným (chybí ${neshoda.chybi}, navíc ${neshoda.navic}, " +
                    "změněno ${neshoda.zmenene}); chybějící varianty: " +
                    neshoda.zmenene.joinToString { "$it = ${skutecne[it]}" },
            )
        }
    }

    /** Správa schématu, která DB založí z dumpu s `user_version = N` (jako ji založila stará verze aplikace). */
    private class ZDumpu(override val verze: Long, private val objekty: List<ObjektSchematu>) : SpravaSchematu {
        override val prostredi: EetEnvironment? = null
        override fun predMigraci(driver: SqlDriver, z: Long, na: Long) = Unit
        override fun zaloz(driver: SqlDriver) = DumpSchematu.vytvor(driver, objekty)
        override fun migruj(driver: SqlDriver, z: Long, na: Long) = error("nečekaná migrace")
        override fun novejsi(z: Long, na: Long): Nothing = error("nečekaná novější verze")
    }
}
