@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import platform.posix.PATH_MAX
import platform.posix.fcntl
import platform.posix.getdtablesize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * bz pož. 9 na iOS: po výsledku ≠ `Ok` a po `zavri()` nezůstal otevřený popisovač souborů DB
 * (`fcntl(F_GETPATH)` přes všechny popisovače procesu). Odlišuje perzistentní 0B `-wal` Apple SQLite
 * od neuzavřeného driveru.
 */
class IosPopisovaceTest {
    private fun otevrenePopisovace(adresar: String): List<String> = memScoped {
        val buf = allocArray<ByteVar>(PATH_MAX)
        (0 until getdtablesize()).mapNotNull { fd ->
            if (fcntl(fd, F_GETPATH, buf) == 0) buf.toKString() else null
        }.filter { adresar.substringAfterLast("/") in it } // jedinečný core-test-<uuid>; cesta může být kanonizovaná
    }

    @Test
    fun nesouladProstrediZavreDriver() = sCore { adresar ->
        val pg = SouborDb(EetEnvironment.PLAYGROUND)
        val prod = SouborDb(EetEnvironment.PRODUKCE)
        vAdresari { jinde ->
            pripravDb(jinde)
            platforma.zapis(cesta(adresar, prod.nazev), platforma.cti(cesta(jinde, pg.nazev)))
        }
        assertEquals(
            OtevreniVysledek.NesouladProstredi(EetEnvironment.PLAYGROUND),
            Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
        )
        assertEquals(emptyList(), otevrenePopisovace(adresar))
        val wal = cesta(adresar, "${prod.nazev}-wal")
        println(
            "IosPopisovace: -wal po NesouladProstredi existuje=${platforma.existuje(wal)} " +
                "velikost=${if (platforma.existuje(wal)) platforma.cti(wal).size else -1}",
        )
        if (platforma.existuje(wal)) assertEquals(0, platforma.cti(wal).size, "-wal s daty po odmítnutí")
    }

    @Test
    fun poOdlozeniAZavreniZadnyPopisovac() = sCore { adresar ->
        val s = SouborDb(EetEnvironment.PRODUKCE)
        val root = otevriDb(platforma.tovarna(adresar), parametry(EetEnvironment.PRODUKCE)).pouzij {
            it.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'db_info'")!!
        }
        val b = platforma.cti(cesta(adresar, s.nazev))
        b[((root - 1) * velikostStranky(b)).toInt()] = 0
        platforma.zapis(cesta(adresar, s.nazev), b)
        val r =
            assertIs<OtevreniVysledek.Poskozena>(
                Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
            )
        assertTrue(r.odlozeniDokonceno)
        assertEquals(emptyList(), otevrenePopisovace(adresar), "po odložení")
        val c = Otevirac(adresar).ok()
        assertTrue(otevrenePopisovace(adresar).isNotEmpty(), "otevřená DB musí mít popisovač (test funguje)")
        c.zavri()
        assertEquals(emptyList(), otevrenePopisovace(adresar), "po zavri()")
    }

    private companion object {
        const val F_GETPATH = 50 // Darwin <sys/fcntl.h>
    }
}
