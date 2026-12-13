package cz.ok3nko.pokladna.core.db

import android.system.Os
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * bz pož. 9 (docs/22 kap. 11 `PoskozeniZaBehuTest`): po `Poskozena` nezůstal otevřený žádný popisovač
 * souborů DB ani odložených souborů (`/proc/self/fd`) – přesun probíhá se zavřeným driverem.
 */
class AndroidPopisovaceTest {
    private fun otevrenePopisovace(adresar: String): List<String> =
        File("/proc/self/fd").listFiles().orEmpty().mapNotNull {
            runCatching { Os.readlink(it.absolutePath) }.getOrNull()
        }
            .filter { adresar.substringAfterLast("/") in it } // jedinečný core-test-<uuid>; /data/user/0 ↔ /data/data

    @Test
    fun poOdlozeniZadnyOtevrenyPopisovac() = sCore { adresar ->
        val s = SouborDb(EetEnvironment.PRODUKCE)
        // poškozená stránka db_info: odhalí ji až SQLite při otevření (CORRUPT), ne předkontrola
        val root = otevriDb(platforma.tovarna(adresar), parametry(EetEnvironment.PRODUKCE)).pouzij {
            it.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'db_info'")!!
        }
        val b = platforma.cti(cesta(adresar, s.nazev))
        b[((root - 1) * velikostStranky(b)).toInt()] = 0
        platforma.zapis(cesta(adresar, s.nazev), b)
        val pred = otiskyAdresare(adresar)
        val r = assertIs<OtevreniVysledek.Poskozena>(
            Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
        )
        assertTrue(r.odlozeniDokonceno)
        assertEquals(emptyList(), otevrenePopisovace(adresar), "otevřené popisovače po odložení")
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
    }

    @Test
    fun poZavreniZadnyOtevrenyPopisovac() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        assertTrue(otevrenePopisovace(adresar).isNotEmpty(), "otevřená DB musí mít popisovač (test /proc funguje)")
        c.zavri()
        assertEquals(emptyList(), otevrenePopisovace(adresar), "otevřené popisovače po zavri()")
    }
}
