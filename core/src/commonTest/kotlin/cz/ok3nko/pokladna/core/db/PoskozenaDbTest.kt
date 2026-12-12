package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

/**
 * Poškozená DB se nikdy nemaže ani nepřejmenovává (D5, docs/16 3.5 krok 2; testy 15–17).
 * Odložení a příznak přijdou s PR 2b; tady se ověřuje jen, že soubory zůstanou.
 */
class PoskozenaDbTest {
    private val p = parametry()
    private val nazev = p.soubor.nazev

    /**
     * 15: nesmyslný soubor + existující -wal a -shm s náhodným obsahem.
     *
     * `.db` zůstane bajtově beze změny a nic se nepřejmenuje. `-wal` a `-shm` ale spravuje SQLite sám
     * (odchylka od návrhu PR 1, B1): neplatný WAL (bez platných rámců) při zavření posledního spojení
     * smaže (JVM/xerial), `-shm` (wal-index, jen odvozená data) přepíše (iOS) nebo smaže (JVM).
     * Náš kód ani androidx je nemažou. Zachování `-wal`/`-shm` beze změny vyžaduje kontrolu hlavičky
     * před otevřením (PR 2b, krok 2).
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

        val e = assertFails { otevriDb(platforma.tovarna(adresar), p).close() }
        val po = platforma.vypis(adresar)
        println("15 ${platforma.nazev}: ${e.zpravy()}; soubory po: $po")

        assertContentEquals(db, platforma.cti(cesta(adresar, nazev)))
        if ("$nazev-wal" in po) {
            assertContentEquals(wal, platforma.cti(cesta(adresar, "$nazev-wal")), "-wal přepsán")
        } else {
            println("15 ${platforma.nazev}: SQLite smazal neplatný -wal")
        }
        val nove = po - pred
        assertTrue(nove.all { it == "$nazev-journal" }, "nečekané soubory: $nove")
        nove.forEach { assertEquals(0, platforma.cti(cesta(adresar, it)).size, "$it není prázdný") }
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
        assertTrue(bajty[o].toInt() == 0x0D, "na offsetu $o není list b-stromu tabulky (0x0D)")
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
