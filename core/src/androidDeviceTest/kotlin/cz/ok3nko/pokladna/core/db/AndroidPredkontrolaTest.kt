package cz.ok3nko.pokladna.core.db

import android.database.sqlite.SQLiteDatabaseCorruptException
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Předkontrola jen pro čtení před androidx helperem (rozhodnutí autora po S7). */
class AndroidPredkontrolaTest {
    private val p = parametry()
    private val nazev = p.soubor.nazev

    /**
     * Zdravá zavřená DB: předkontrola do `.db` nic nezapíše. Spojení jen pro čtení ve WAL založí
     * prázdný `-wal` a `-shm` (wal-index, jen odvozená data) a bez zámku pro zápis je při zavření
     * nesmaže (S7, API 31 a 35); helper je při dalším zavření uklidí. Jiné soubory nevzniknou.
     */
    @Test
    fun predkontrolaNicNezapise() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).close()
        val db = File(adresar, nazev)
        val pred = platforma.vypis(adresar)
        val bajty = db.readBytes()
        AndroidDriverFactory.predkontrola(db, ZalozeniDb(p))
        assertContentEquals(bajty, db.readBytes())
        val nove = platforma.vypis(adresar) - pred
        val povolene = setOf("$nazev-wal", "$nazev-shm", "$nazev-journal")
        assertTrue(nove.all { it in povolene }, "nečekané soubory: $nove")
        listOf("$nazev-wal", "$nazev-journal").filter { it in nove }
            .forEach { assertEquals(0L, File(adresar, it).length(), "$it není prázdný") }
    }

    /**
     * WAL s nezapsanými rámci (kopie souborů za běhu = simulace pádu): předkontrola nezapíše do `.db`
     * ani nesmaže `-wal`; data z WAL zůstanou dostupná.
     */
    @Test
    fun predkontrolaZachovaWalSDaty() = vAdresari { zdroj ->
        vAdresari { kopie ->
            otevriDb(platforma.tovarna(zdroj), p).pouzij { d ->
                d.exec("UPDATE db_info SET instalace = 'z-walu'")
                for (n in listOf(nazev, "$nazev-wal", "$nazev-shm")) {
                    File(kopie, n).writeBytes(File(zdroj, n).readBytes())
                }
            }
            val db = File(kopie, nazev)
            val wal = File(kopie, "$nazev-wal")
            assertTrue(wal.length() > 0, "WAL bez rámců – simulace pádu neplatí")
            val dbPred = db.readBytes()
            val walPred = wal.readBytes()

            AndroidDriverFactory.predkontrola(db, ZalozeniDb(p))

            assertContentEquals(dbPred, db.readBytes())
            assertTrue(wal.exists(), "předkontrola smazala -wal")
            assertContentEquals(walPred, wal.readBytes())
            otevriDb(platforma.tovarna(kopie), p).pouzij { d -> assertEquals("z-walu", d.dbInfo().instalace) }
        }
    }

    /** 15 přísně: nesmyslný soubor se přes SQLite vůbec neotevře, `.db`, `-wal` i `-shm` beze změny. */
    @Test
    fun nesmyslnySouborSeNeotevre() = vAdresari { adresar ->
        val db = deterministickeBajty(8192, 15)
        val wal = Random(1501).nextBytes(4096)
        val shm = Random(1502).nextBytes(32768)
        platforma.zapis(cesta(adresar, nazev), db)
        platforma.zapis(cesta(adresar, "$nazev-wal"), wal)
        platforma.zapis(cesta(adresar, "$nazev-shm"), shm)
        val pred = platforma.vypis(adresar)

        assertFailsWith<SQLiteDatabaseCorruptException> { otevriDb(platforma.tovarna(adresar), p) }

        assertEquals(pred, platforma.vypis(adresar))
        assertContentEquals(db, platforma.cti(cesta(adresar, nazev)))
        assertContentEquals(wal, platforma.cti(cesta(adresar, "$nazev-wal")))
        assertContentEquals(shm, platforma.cti(cesta(adresar, "$nazev-shm")))
    }

    /** Novější schéma odmítne už předkontrola, helper se neotevře (žádný zápis). */
    @Test
    fun novejsiSchemaOdmitnePredkontrola() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).pouzij { d -> d.exec("PRAGMA user_version = 99") }
        val db = File(adresar, nazev)
        val e = assertFailsWith<NovejsiSchemaException> { AndroidDriverFactory.predkontrola(db, ZalozeniDb(p)) }
        assertEquals(99L, e.verzeVDb)
    }
}
