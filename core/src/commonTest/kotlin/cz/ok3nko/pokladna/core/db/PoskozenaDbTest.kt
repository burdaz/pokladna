package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Poškozená DB se nikdy nemaže ani nepřejmenovává (D5, docs/16 3.5 krok 2; testy 15–17).
 * Tady přímé `otevriDb` (bez odložení): soubory zůstanou beze změny. Odložení a příznak ověřují
 * `OdkladaniTest`, `PoskozeniOtevreniTest` a `PriznakKontrolaTest`.
 */
class PoskozenaDbTest {
    private val p = parametry()
    private val nazev = p.soubor.nazev

    /**
     * 15: nesmyslný soubor + existující -wal a -shm s náhodným obsahem. Předkontrola hlavičky
     * soubor přes SQLite vůbec neotevře, takže `.db`, `-wal` i `-shm` zůstanou bajtově beze změny
     * (bez ní SQLite neplatný `-wal` při zavření smazal a `-shm` přepsal).
     */
    @Test
    fun nesmyslnySouborZustane() = vAdresari { adresar ->
        val db = deterministickeBajty(8192, 15)
        val wal = Random(1501).nextBytes(4096)
        val shm = Random(1502).nextBytes(32768)
        platforma.zapis(cesta(adresar, nazev), db)
        platforma.zapis(cesta(adresar, "$nazev-wal"), wal)
        platforma.zapis(cesta(adresar, "$nazev-shm"), shm)
        val pred = platforma.vypis(adresar)

        val e = assertFailsWith<PoskozenaDbException> { otevriDb(platforma.tovarna(adresar), p) }
        assertEquals(DuvodPoskozeni.HLAVICKA, e.duvod)

        assertEquals(pred, platforma.vypis(adresar))
        assertContentEquals(db, platforma.cti(cesta(adresar, nazev)))
        assertContentEquals(wal, platforma.cti(cesta(adresar, "$nazev-wal")))
        assertContentEquals(shm, platforma.cti(cesta(adresar, "$nazev-shm")))
    }

    /**
     * 16: platná hlavička, poškozená stránka tabulky db_info.
     *
     * Android (S7, API 31 a 35): framework otevíral spojení s výchozím `journal_mode=TRUNCATE`
     * a v `onConfigure` přepínal zpět na WAL – dva zápisy hlavičky (čítač změn +2). Řeší to
     * `setWriteAheadLoggingEnabled(true)` před otevřením v `AndroidDriverFactory`; test proto
     * zůstává přísný (soubor bajtově shodný). `android_metadata` se při stejném locale nepřepisuje.
     */
    @Test
    fun poskozenaStrankaTabulkyZustane() = vAdresari { adresar ->
        val rootpage = vytvorDb(adresar) { d ->
            d.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'db_info'")!!
        }
        val poskozena = poskod(adresar) { bajty -> ((rootpage - 1) * velikostStranky(bajty)).toInt() }
        overPoskozeni(adresar, poskozena)
    }

    /** 17: jako 16, ale poškozená stránka 1 (sqlite_master) – chyba už při otevření nebo prvním čtení. */
    @Test
    fun poskozenaStrankaSchematuZustane() = vAdresari { adresar ->
        vytvorDb(adresar) { }
        val poskozena = poskod(adresar) { 100 } // hlavička b-stromu stránky 1 je za 100 B hlavičky DB
        overPoskozeni(adresar, poskozena)
    }

    private fun <T> vytvorDb(adresar: String, blok: (SqlDriver) -> T): T =
        // zavření posledního spojení provede checkpoint, data jsou pak v hlavním souboru
        otevriDb(platforma.tovarna(adresar), p).pouzij(blok)

    private fun poskod(adresar: String, offset: (ByteArray) -> Int): ByteArray {
        val bajty = platforma.cti(cesta(adresar, nazev))
        val o = offset(bajty)
        assertTrue(o in 1 until bajty.size)
        // 0x0D list, 0x05 vnitřní stránka b-stromu tabulky (sqlite_master jádra v1 se na jednu stránku nevejde)
        assertTrue(bajty[o].toInt() in setOf(0x0D, 0x05), "na offsetu $o není stránka b-stromu tabulky")
        bajty[o] = 0
        platforma.zapis(cesta(adresar, nazev), bajty)
        return bajty
    }

    private fun overPoskozeni(adresar: String, poskozena: ByteArray) {
        val pred = platforma.vypis(adresar)
        val e = assertFails {
            otevriDb(platforma.tovarna(adresar), p).pouzij { d -> d.dbInfo() }
        }
        println("poškozená stránka ${platforma.nazev}: ${e.zpravy()}")
        assertTrue(
            e.zpravy().contains("malformed", ignoreCase = true) || e.zpravy().contains("corrupt", ignoreCase = true),
            "čekáno SQLITE_CORRUPT: ${e.zpravy()}",
        )
        assertContentEquals(poskozena, platforma.cti(cesta(adresar, nazev)))
        val po = platforma.vypis(adresar)
        assertTrue(po.containsAll(pred), "smazáno nebo přejmenováno: ${pred - po}")
        val povolene = setOf("$nazev-wal", "$nazev-shm", "$nazev-journal")
        assertTrue((po - pred).all { it in povolene }, "nečekané soubory: ${po - pred}")
    }
}
