package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Kontrola po příznaku [Q1 A] (docs/22 kap. 6.3): `integrity_check` jen pro čtení, bez zápisu. */
class PriznakKontrolaTest {
    private val p = parametry()
    private val s = p.soubor
    private val zjisteno = Priznak(StavPriznaku.ZJISTENO, 1, 1, DuvodPoskozeni.SQLITE_CORRUPT, 1)

    private fun vyhodnot(
        adresar: String,
        verze: Long = PokladnaDb.Schema.version,
        cteni: (
            (NazevSouboru) -> CteciSpojeni
        )? = null,
    ): PoPriznaku {
        val u = platforma.uloziste(adresar)
        val o = Odkladani(u.upravy, s, { 1 })
        platforma.zapis(cesta(adresar, s.priznak.nazev), zjisteno.bajty())
        return vyhodnotPriznak(zjisteno, u.soubory, u.upravy, s, o, verze, cteni ?: u::otevriJenProCteni)
    }

    @Test
    fun zdravaDbNepotvrzenoBezZapisu() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).close()
        val db = platforma.cti(cesta(adresar, s.nazev))
        assertEquals(PoPriznaku.Nepotvrzeno, vyhodnot(adresar))
        assertContentEquals(db, platforma.cti(cesta(adresar, s.nazev)))
        assertFalse(platforma.existuje(cesta(adresar, s.priznak.nazev)))
    }

    /** DB s rámci ve WAL (bez `-shm`): `.db` i `-wal` bajtově beze změny; nikdy trvalé `ChybaIo`. */
    @Test
    fun walBezShm() = vAdresari { zdroj ->
        vAdresari { adresar ->
            kopieSWalem(zdroj, adresar, p)
            val db = platforma.cti(cesta(adresar, s.nazev))
            val wal = platforma.cti(cesta(adresar, "${s.nazev}-wal"))
            val r = vyhodnot(adresar)
            println("PriznakKontrola ${platforma.nazev} WAL bez -shm: $r")
            assertTrue(r == PoPriznaku.Nepotvrzeno || r is PoPriznaku.Odlozit, "$r")
            assertContentEquals(db, platforma.cti(cesta(adresar, s.nazev)))
            assertContentEquals(wal, platforma.cti(cesta(adresar, "${s.nazev}-wal")))
        }
    }

    /** Trvalá chyba čtení (CANTOPEN/READONLY, op S2 2. kola) → odložit, ne trvalé `ChybaIo`; jiná I/O → výjimka. */
    @Test
    fun trvalaChybaCteniOdlozi() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).close()
        for (k in listOf(14, 8, 520)) {
            val r = vyhodnot(adresar) { throw SqliteKodException(k) }
            assertEquals(PoPriznaku.Odlozit(DuvodPoskozeni.KONTROLA, zjisteno), r, "kód $k")
        }
        val e = runCatching { vyhodnot(adresar) { throw SqliteKodException(10) } }.exceptionOrNull()
        assertIs<SqliteKodException>(e)
        assertTrue(platforma.existuje(cesta(adresar, s.priznak.nazev)), "příznak musí zůstat")
    }

    @Test
    fun poskozenaStrankaOdlozi() = vAdresari { adresar ->
        val root = otevriDb(platforma.tovarna(adresar), p).pouzij {
            it.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'trzba'")!!
        }
        val b = platforma.cti(cesta(adresar, s.nazev))
        val o = ((root - 1) * velikostStranky(b)).toInt()
        b[o] = 0 // typ stránky b-stromu
        platforma.zapis(cesta(adresar, s.nazev), b)
        assertIs<PoPriznaku.Odlozit>(vyhodnot(adresar))
        assertContentEquals(b, platforma.cti(cesta(adresar, s.nazev)))
    }

    @Test
    fun nizsiVerzeOdloziBezKontroly() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).close()
        val r = vyhodnot(adresar, verze = 2) { error("kontrola nesmí běžet") }
        assertEquals(PoPriznaku.Odlozit(DuvodPoskozeni.SQLITE_CORRUPT, zjisteno), r)
    }

    @Test
    fun chybejiciDbSmazePriznak() = vAdresari { adresar ->
        assertEquals(PoPriznaku.Pokracovat, vyhodnot(adresar))
        assertFalse(platforma.existuje(cesta(adresar, s.priznak.nazev)))
    }

    @Test
    fun odkladaniSeDokonci() = vAdresari { adresar ->
        val u = platforma.uloziste(adresar)
        val prz = zjisteno.copy(stav = StavPriznaku.ODKLADANI)
        val r = vyhodnotPriznak(prz, u.soubory, u.upravy, s, Odkladani(u.upravy, s, { 1 }), 1) { error("ne") }
        assertEquals(PoPriznaku.Odlozit(prz.duvod, prz), r)
    }
}
