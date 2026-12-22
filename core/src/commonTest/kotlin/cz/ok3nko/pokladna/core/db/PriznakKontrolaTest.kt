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
        return vyhodnotPriznak(zjisteno, u.soubory, u.upravy, s, o, verze, cteni ?: u::otevriJenProCteni) {
            jeTrvalaChybaCteni(it, jeIos = false) { null }
        }
    }

    @Test
    fun zdravaDbNepotvrzenoBezZapisu() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).close()
        val db = platforma.cti(cesta(adresar, s.nazev))
        assertEquals(PoPriznaku.Nepotvrzeno, vyhodnot(adresar))
        assertContentEquals(db, platforma.cti(cesta(adresar, s.nazev)))
        // op N2: příznak se smaže až po commitu události v OtevreniDb
        assertTrue(platforma.existuje(cesta(adresar, s.priznak.nazev)))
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

    /** Trvalá chyba čtení (op S2 2. kola, zúženo op N5) → odložit, ne trvalé `ChybaIo`; jiná I/O → výjimka. */
    @Test
    fun trvalaChybaCteniOdlozi() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).close()
        val trvale = listOf(1288, 1544, 1032).map { SqliteKodException(it) } + SqliteKodException(14, errno = 21)
        for (e in trvale) {
            val r = vyhodnot(adresar) { throw e }
            assertEquals(PoPriznaku.Odlozit(DuvodPoskozeni.KONTROLA, zjisteno), r, "kód ${e.kod}")
        }
        val prechodne = listOf(10, 8, 520, 264, 14).map { SqliteKodException(it) } + SqliteKodException(14, errno = 24)
        for (e in prechodne) {
            val x = runCatching { vyhodnot(adresar) { throw e } }.exceptionOrNull()
            assertIs<SqliteKodException>(x, "kód ${e.kod}")
            assertTrue(platforma.existuje(cesta(adresar, s.priznak.nazev)), "příznak musí zůstat")
        }
    }

    /** Tester 6: `.db` 0 B bez `-wal` → příznak smazán, standardní cesta (nic neodkládat). */
    @Test
    fun prazdnaDbSmazePriznak() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, s.nazev), ByteArray(0))
        assertEquals(PoPriznaku.Pokracovat, vyhodnot(adresar) { error("kontrola nesmí běžet") })
        assertFalse(platforma.existuje(cesta(adresar, s.priznak.nazev)))
        assertEquals(0, platforma.cti(cesta(adresar, s.nazev)).size)
    }

    /** `.db` 0 B a `-wal` s daty → odložit (osiřelý žurnál), příznak zůstane. */
    @Test
    fun prazdnaDbSWalemOdlozi() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, s.nazev), ByteArray(0))
        platforma.zapis(cesta(adresar, "${s.nazev}-wal"), ByteArray(64) { 1 })
        assertEquals(PoPriznaku.Odlozit(DuvodPoskozeni.OSIRELY_ZURNAL, zjisteno), vyhodnot(adresar) { error("ne") })
    }

    /** Op N4: neúplné čtení hlavičky = I/O (`KOD_NEUPLNE_CTENI`), ne poškození ani IOOBE. */
    @Test
    fun neuplneCteniHlavicky() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), p).close()
        val u = platforma.uloziste(adresar)
        val kratke = object : SouboryDb by u.soubory {
            override fun ctiZacatek(nazev: String, n: Int) = u.soubory.ctiZacatek(nazev, n).copyOf(10)
        }
        platforma.zapis(cesta(adresar, s.priznak.nazev), zjisteno.bajty())
        val e = runCatching {
            val o = Odkladani(u.upravy, s, { 1 })
            vyhodnotPriznak(zjisteno, kratke, u.upravy, s, o, VERZE_KODU, { error("ne") }) { false }
        }.exceptionOrNull()
        assertEquals(ChybaSouboruException.KOD_NEUPLNE_CTENI, assertIs<ChybaSouboruException>(e).kod)
        assertTrue(platforma.existuje(cesta(adresar, s.priznak.nazev)))
    }

    /** Op N3: s `-wal` rozhoduje `user_version` přes spojení jen pro čtení, ne hlavička. */
    @Test
    fun verzeZWaluAktualni() = vAdresari { zdroj ->
        vAdresari { adresar ->
            // hlavička = verze kódu, ve WAL o jednu vyšší = aktuální pro falešnou verzi → kontrola, ne odložení
            kopieSWalem(zdroj, adresar, p, "PRAGMA user_version = $FALESNA_VERZE")
            assertEquals(VERZE_KODU, userVersionZHlavicky(platforma.cti(cesta(adresar, s.nazev))))
            assertEquals(PoPriznaku.Nepotvrzeno, vyhodnot(adresar, verze = FALESNA_VERZE))
        }
    }

    /** Op N3: hlavička 1, ve WAL 0 → nižší verze → odložit bez `integrity_check`. */
    @Test
    fun verzeZWaluNizsi() = vAdresari { zdroj ->
        vAdresari { adresar ->
            kopieSWalem(zdroj, adresar, p, "PRAGMA user_version = 0")
            assertEquals(PoPriznaku.Odlozit(zjisteno.duvod, zjisteno), vyhodnot(adresar))
        }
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
        val r = vyhodnot(adresar, verze = FALESNA_VERZE) { error("kontrola nesmí běžet") }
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
        val o = Odkladani(u.upravy, s, { 1 })
        val r = vyhodnotPriznak(prz, u.soubory, u.upravy, s, o, VERZE_KODU, { error("ne") }) { false }
        assertEquals(PoPriznaku.Odlozit(prz.duvod, prz), r)
    }
}
