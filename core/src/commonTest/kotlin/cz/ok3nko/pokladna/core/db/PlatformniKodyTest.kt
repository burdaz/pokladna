package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

/** Skutečné chyby platformních driverů → kód SQLite a mapování (docs/22 kap. 4.2, 11; riziko R2). */
class PlatformniKodyTest {
    private val p = parametry()
    private val nazev = p.soubor.nazev

    private fun kody(t: Throwable) = generateSequence(t) { it.cause }.take(16).map {
        it::class.simpleName to
            sqliteKod(it)
    }.toList()

    /** Poškozená stránka `db_info` → CORRUPT (11) → odložit. */
    @Test
    fun poskozenaStrankaJeKorupce() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        val root = otevriDb(f, p).pouzij { d ->
            d.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'db_info'")!!
        }
        val db = cesta(adresar, nazev)
        val b = platforma.cti(db)
        b[((root - 1) * velikostStranky(b)).toInt()] = 0
        platforma.zapis(db, b)
        val e = assertFails { otevriDb(f, p).pouzij { it.dbInfo() } }
        println("PlatformniKody ${platforma.nazev} stránka: ${kody(e)}")
        assertEquals(Mapovani.Odlozit(DuvodPoskozeni.SQLITE_CORRUPT), mapuj(e, jeIos = false) { true })
        assertTrue(jeKorupce(e))
    }

    /** Nesmysl s velikostí stránek otevřený továrnou bez předkontroly → NOTADB (26) nebo CORRUPT (11). */
    @Test
    fun nesmyslJeNotadb() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, nazev), deterministickeBajty(8192, 26))
        val e = assertFails { platforma.tovarna(adresar).otevri(p.soubor, ZalozeniDb(p)).pouzij { PragmyDb.over(it) } }
        println("PlatformniKody ${platforma.nazev} nesmysl: ${kody(e)}")
        assertEquals(Mapovani.Odlozit(DuvodPoskozeni.SQLITE_CORRUPT), mapuj(e, jeIos = false) { true })
    }

    /**
     * Neexistující adresář → CANTOPEN (14) → `ChybaIo`, nikdy `Chybi` ani odložení. Android framework
     * (`ContextImpl.getDatabasePath`) adresář sám založí a otevření projde – v aplikaci ho stejně
     * zakládá krok 1b.
     */
    @Test
    fun neexistujiciAdresarJeCantopen() = vAdresari { adresar ->
        val r = runCatching {
            platforma.tovarna(cesta(adresar, "neni/a")).otevri(p.soubor, ZalozeniDb(p)).pouzij { PragmyDb.over(it) }
        }
        val e = r.exceptionOrNull()
        if (e == null) {
            assertTrue(platforma.nazev.startsWith("Android"), "čekána chyba otevření")
            return@vAdresari
        }
        println("PlatformniKody ${platforma.nazev} adresář: ${kody(e)}")
        val m = mapuj(e, jeIos = false) { true }
        assertTrue(m is Mapovani.ChybaIo && m.kod in setOf(14, 10), "čekáno ChybaIo(14): $m")
    }
}
