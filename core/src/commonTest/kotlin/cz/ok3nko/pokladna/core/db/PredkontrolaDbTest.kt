package cz.ok3nko.pokladna.core.db

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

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

    /**
     * Chybějící nebo 0B `.db` + `-journal` s daty → normální založení: rollback žurnál k prázdné DB
     * nenese data a vzniká běžně při založení a přepnutí na WAL (review oponenta).
     */
    @Test
    fun prazdnaDbSJournalemSeZalozi() {
        for (prazdna in listOf(false, true)) {
            vAdresari { adresar ->
                if (prazdna) platforma.zapis(cesta(adresar, nazev), ByteArray(0))
                platforma.zapis(cesta(adresar, "$nazev-journal"), Random(17).nextBytes(512))
                otevri(adresar).pouzij { d ->
                    assertEquals(p.instalace, d.dbInfo().instalace)
                    assertEquals(VERZE_KODU, d.userVersion())
                }
            }
        }
    }

    /** 0 B `.db` bez žurnálu → normální založení. */
    @Test
    fun prazdnaDbBezZurnaluSeZalozi() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, nazev), ByteArray(0))
        otevri(adresar).pouzij { d ->
            assertEquals(p.instalace, d.dbInfo().instalace)
            assertEquals(VERZE_KODU, d.userVersion())
        }
    }

    /** (b) 1–99 B → poškozená (i když začíná hlavičkou SQLite), soubor beze změny. */
    @Test
    fun kratkySouborSeNeotevre() {
        for (delka in listOf(1, 16, 99)) {
            vAdresari { adresar ->
                val bajty = "SQLite format 3\u0000".encodeToByteArray().copyOf(delka)
                platforma.zapis(cesta(adresar, nazev), bajty)
                val e = assertFailsWith<PoskozenaDbException> { otevri(adresar) }
                assertEquals(DuvodPoskozeni.KRATKY_SOUBOR, e.duvod)
                assertContentEquals(bajty, platforma.cti(cesta(adresar, nazev)))
                assertEquals(setOf(nazev), platforma.vypis(adresar))
            }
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

        val e2 =
            ocekavejVyjimku<PoskozenaDbException> { f.otevri(p.soubor, ZalozeniDb(p)).pouzij { PragmyDb.over(it) } }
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

    /**
     * Záporná nebo nulová `user_version` jen ve WAL (hlavička platná, 1): předkontrola projde,
     * rozhodne kontrola v SQLite. Data se neztratí: buď zůstanou `.db` i `-wal` beze změny, nebo
     * SQLite při zavření spojení potvrzené rámce zapíše do `.db` (checkpoint, verze z WAL v hlavičce).
     */
    @Test
    fun zapornaVerzeJenVeWal() = vAdresari { zdroj ->
        vAdresari { kopie ->
            kopieSWalem(zdroj, kopie, p, "PRAGMA user_version = -1")
            val e = overJenVeWal(kopie, -1L)
            assertEquals(DuvodPoskozeni.ZAPORNA_VERZE, e.duvod)
        }
    }

    @Test
    fun nulovaVerzeJenVeWalNezalozi() = vAdresari { zdroj ->
        vAdresari { kopie ->
            kopieSWalem(zdroj, kopie, p, "PRAGMA user_version = 0")
            val e = overJenVeWal(kopie, 0L)
            assertEquals(DuvodPoskozeni.NEPRAZDNE_SCHEMA, e.duvod)
        }
    }

    private fun overJenVeWal(kopie: String, verzeVeWal: Long): PoskozenaDbException {
        val db = cesta(kopie, nazev)
        val wal = cesta(kopie, "$nazev-wal")
        val dbPred = platforma.cti(db)
        val walPred = platforma.cti(wal)
        assertEquals(VERZE_KODU, userVersionZHlavicky(dbPred))
        val pred = platforma.vypis(kopie)

        val e = ocekavejVyjimku<PoskozenaDbException> { otevri(kopie) }

        val nove = platforma.vypis(kopie) - pred
        assertTrue(nove.all { it == "$nazev-shm" || it == "$nazev-journal" }, "nečekané soubory: $nove")
        val walPo = if (platforma.existuje(wal)) platforma.cti(wal) else ByteArray(0)
        if (walPo.contentEquals(walPred)) {
            assertContentEquals(dbPred, platforma.cti(db))
            println("jen ve WAL ${platforma.nazev}: .db i -wal beze změny")
        } else {
            assertEquals(verzeVeWal, userVersionZHlavicky(platforma.cti(db)), "rámce z WAL nejsou v .db")
            println("jen ve WAL ${platforma.nazev}: SQLite při zavření provedl checkpoint")
        }
        return e
    }

    /** user_version v hlavičce je se znaménkem (big-endian). */
    @Test
    fun verzeZHlavickySeZnamenkem() {
        val h = ByteArray(100)
        h[60] = 0xFF.toByte()
        h[61] = 0xFF.toByte()
        h[62] = 0xFF.toByte()
        h[63] = 0xFE.toByte()
        assertEquals(-2L, PredkontrolaDb.userVersionZHlavicky(h))
        h[60] = 0
        h[61] = 0
        h[62] = 1
        h[63] = 2
        assertEquals(258L, PredkontrolaDb.userVersionZHlavicky(h))
    }
}
