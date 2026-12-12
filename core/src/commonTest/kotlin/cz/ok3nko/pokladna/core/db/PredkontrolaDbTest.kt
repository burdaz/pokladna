package cz.ok3nko.pokladna.core.db

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Společná předkontrola souborů před otevřením přes SQLite a kontrola před založením (review PR 1). */
class PredkontrolaDbTest {
    private val p = parametry()
    private val nazev = p.soubor.nazev

    private fun otevri(adresar: String) = otevriDb(platforma.tovarna(adresar), p)

    /** Kontrola pokusu: kopie s WAL se bez zásahu otevře a data z WAL jsou v ní. */
    @Test
    fun kopieSWalemObsahujePotvrzenaData() = vAdresari { zdroj ->
        vAdresari { kopie ->
            kopieSWalem(zdroj, kopie, p)
            otevri(kopie).pouzij { d -> assertEquals("z-walu", d.dbInfo().instalace) }
        }
    }

    /** (a) 0 B `.db` + `-wal` s potvrzenými rámci → poškozená, `-wal` bajtově beze změny. */
    @Test
    fun prazdnaDbSWalemSeNeotevre() = vAdresari { zdroj ->
        vAdresari { kopie ->
            kopieSWalem(zdroj, kopie, p)
            platforma.zapis(cesta(kopie, nazev), ByteArray(0))
            val wal = platforma.cti(cesta(kopie, "$nazev-wal"))
            val pred = platforma.vypis(kopie)

            val e = assertFailsWith<PoskozenaDbException> { otevri(kopie) }
            assertEquals(DuvodPoskozeni.OSIRELY_ZURNAL, e.duvod)
            assertContentEquals(wal, platforma.cti(cesta(kopie, "$nazev-wal")))
            assertEquals(0, platforma.cti(cesta(kopie, nazev)).size)
            assertEquals(pred, platforma.vypis(kopie))
        }
    }

    /** (a) chybějící `.db` + `-journal` s daty → poškozená, nic nevznikne. */
    @Test
    fun chybejiciDbSJournalemSeNeotevre() = vAdresari { adresar ->
        val journal = Random(17).nextBytes(512)
        platforma.zapis(cesta(adresar, "$nazev-journal"), journal)
        val e = assertFailsWith<PoskozenaDbException> { otevri(adresar) }
        assertEquals(DuvodPoskozeni.OSIRELY_ZURNAL, e.duvod)
        assertEquals(setOf("$nazev-journal"), platforma.vypis(adresar))
        assertContentEquals(journal, platforma.cti(cesta(adresar, "$nazev-journal")))
    }

    /** 0 B `.db` bez žurnálu → normální založení. */
    @Test
    fun prazdnaDbBezZurnaluSeZalozi() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, nazev), ByteArray(0))
        otevri(adresar).pouzij { d ->
            assertEquals(p.instalace, d.dbInfo().instalace)
            assertEquals(1L, d.userVersion())
        }
    }

    /** (b) 1–99 B → poškozená (i když začíná hlavičkou SQLite), soubor beze změny. */
    @Test
    fun kratkySouborSeNeotevre() {
        for (delka in listOf(1, 16, 99)) vAdresari { adresar ->
            val bajty = "SQLite format 3\u0000".encodeToByteArray().copyOf(delka)
            platforma.zapis(cesta(adresar, nazev), bajty)
            val e = assertFailsWith<PoskozenaDbException> { otevri(adresar) }
            assertEquals(DuvodPoskozeni.KRATKY_SOUBOR, e.duvod)
            assertContentEquals(bajty, platforma.cti(cesta(adresar, nazev)))
            assertEquals(setOf(nazev), platforma.vypis(adresar))
        }
    }

    /** (c) `user_version = -1` → poškozená z hlavičky, soubor beze změny; i kontrola v SQLite (bez předkontroly). */
    @Test
    fun zapornaVerzeSeNeotevre() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        otevri(adresar).pouzij { d -> d.exec("PRAGMA user_version = -1") }
        val db = cesta(adresar, nazev)
        val pred = platforma.cti(db)
        assertEquals(-1L, userVersionZHlavicky(pred))

        val e = assertFailsWith<PoskozenaDbException> { otevri(adresar) }
        assertEquals(DuvodPoskozeni.ZAPORNA_VERZE, e.duvod)
        assertContentEquals(pred, platforma.cti(db))

        val e2 = ocekavejVyjimku<PoskozenaDbException> { f.otevri(p.soubor, ZalozeniDb(p)).pouzij { PragmyDb.over(it) } }
        assertEquals(DuvodPoskozeni.ZAPORNA_VERZE, e2.duvod)
        assertEquals(-1L, userVersionZHlavicky(platforma.cti(db)))
    }

    /** Poškozená hlavička + `-wal` s platnými rámci → poškozená, `.db` i `-wal` beze změny. */
    @Test
    fun poskozenaHlavickaSWalemZachovaWal() = vAdresari { zdroj ->
        vAdresari { kopie ->
            kopieSWalem(zdroj, kopie, p)
            val db = platforma.cti(cesta(kopie, nazev)).also { it[0] = 'X'.code.toByte() }
            platforma.zapis(cesta(kopie, nazev), db)
            val wal = platforma.cti(cesta(kopie, "$nazev-wal"))
            val pred = platforma.vypis(kopie)

            val e = assertFailsWith<PoskozenaDbException> { otevri(kopie) }
            assertEquals(DuvodPoskozeni.HLAVICKA, e.duvod)
            assertContentEquals(db, platforma.cti(cesta(kopie, nazev)))
            assertContentEquals(wal, platforma.cti(cesta(kopie, "$nazev-wal")))
            assertEquals(pred, platforma.vypis(kopie))
        }
    }

    /** Bod 1: `user_version = 0` nad neprázdným schématem (vynulovaná verze, cizí soubor) se nezakládá. */
    @Test
    fun vynulovanaVerzeSeNezalozi() = vAdresari { adresar ->
        otevri(adresar).pouzij { d -> d.exec("PRAGMA user_version = 0") }
        val db = cesta(adresar, nazev)
        val pred = platforma.cti(db)

        val e = assertFailsWith<PoskozenaDbException> { otevri(adresar) }
        assertEquals(DuvodPoskozeni.NEPRAZDNE_SCHEMA, e.duvod)
        assertContentEquals(pred, platforma.cti(db))
    }

    /** user_version v hlavičce je se znaménkem (big-endian). */
    @Test
    fun verzeZHlavickySeZnamenkem() {
        val h = ByteArray(100)
        h[60] = 0xFF.toByte(); h[61] = 0xFF.toByte(); h[62] = 0xFF.toByte(); h[63] = 0xFE.toByte()
        assertEquals(-2L, PredkontrolaDb.userVersionZHlavicky(h))
        h[60] = 0; h[61] = 0; h[62] = 1; h[63] = 2
        assertEquals(258L, PredkontrolaDb.userVersionZHlavicky(h))
    }
}
