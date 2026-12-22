package cz.ok3nko.pokladna.core.db

import android.database.sqlite.SQLiteFullException
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.nedoruceno
import cz.ok3nko.pokladna.core.fronta.pocet
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.UUID
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Skutečně plné úložiště (bez `max_page_count`): test zaplní `/data` výplňovým souborem až po rezervu systému, prodává
 * do chyby, výplň smaže a prodává dál v témže procesu. Jen na vyžádání a jen na emulátoru:
 * `-Pandroid.testInstrumentationRunnerArguments.plneUloziste=1`. Výplň se maže vždy (`finally`).
 */
@OptIn(ExperimentalAtomicApi::class)
class AndroidPlneUlozisteTest {
    private val adresarVyplne = InstrumentationRegistry.getInstrumentation().targetContext.noBackupFilesDir

    @Test
    fun prodejPriPlnemUlozistiAPoUvolneni() = sVyplni(::prubeh)

    /** Spuštění s plným úložištěm: soubory DB nezmizí ani se neodloží, po uvolnění jde otevřít a prodávat. */
    @Test
    fun otevreniPriPlnemUlozisti() = sVyplni { vypln ->
        sCore { a ->
            val o = Otevirac(a)
            val c = o.prodejni()
            val prvni = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis.toLong()
            c.zavri()
            val soubory = platforma.vypis(a)
            vypln.dopln()
            val v = o.otevri()
            println("PlneUloziste: otevření $v, soubory ${platforma.vypis(a)}, volno ${vypln.volnoB()} B")
            assertIs<OtevreniVysledek.ChybaIo>(v)
            RegistrDb.vycistiProTesty()
            vypln.smaz()
            assertEquals(emptySet(), soubory - platforma.vypis(a), "žádný soubor DB nezmizel")
            val znovu = o.ok()
            assertEquals(prvni + 1, znovu.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis.toLong())
            assertTrue(PragmySchematu.quickCheckOk(znovu.driver))
            overInvariantRady(znovu.driver)
        }
    }

    private fun sVyplni(blok: (Vypln) -> Unit) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("plneUloziste") == "1")
        val vypln = Vypln(File(adresarVyplne, "vypln-" + UUID.randomUUID()))
        try {
            blok(vypln)
        } finally {
            vypln.smaz()
        }
    }

    private fun prubeh(vypln: Vypln) = sCore { a ->
        val f = FrontaTest(a)
        f.odesilac.skript(nedoruceno)
        val c = f.otevri(trzeb = 0)
        c.driver.pripravPlnyDisk()
        val prvni = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis.toLong()

        // WAL má ještě volné místo: prodeje procházejí, dokud soubor nemusí růst
        vypln.dopln()
        var uspesnych = 1L
        var chyba: ProdejVysledek.Chyba? = null
        while (chyba == null && uspesnych < MAX_PRODEJU) {
            when (val v = c.prodej.prodejHotove(listOf(pol()), h(4_500))) {
                is ProdejVysledek.Ok -> uspesnych++
                else -> chyba = assertIs<ProdejVysledek.Chyba>(v, "$v")
            }
            vypln.dopln()
        }
        println("PlneUloziste: úspěšných $uspesnych, pak $chyba, volno ${vypln.volnoB()} B")
        assertTrue(checkNotNull(chyba) { "úložiště se nepodařilo zaplnit" }.plneUloziste, "$chyba")

        // opakovaně (víc vláken Dispatchers.IO): pokaždé FULL, nikdy „Vnořená zápisová transakce“
        repeat(OPAKOVANI) {
            vypln.dopln()
            val v = c.prodej.prodejHotove(listOf(pol()), h(4_500))
            assertEquals<ProdejVysledek<*>>(ProdejVysledek.Chyba("SQLiteFullException", true), v)
        }
        overFazi(c, "malý zápis", "INSERT INTO zaplneni VALUES (zeroblob(100000))", "endTransaction")
        overFazi(c, "zápis nad cache", "INSERT INTO zaplneni VALUES (zeroblob(16000000))", "execute")

        // fronta při plném disku: nic se neztratí, další odeslání je v plánu
        val planu = f.eet.planovac.plany.load().size
        vypln.dopln()
        val davka = realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val plany = f.eet.planovac.plany.load().drop(planu)
        println("PlneUloziste: fronta $davka, plány $plany")
        assertIs<VysledekDavky.Chyba>(davka)
        assertTrue(plany.isNotEmpty() && plany.last() <= 1.minutes, "$plany")
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        assertEquals(uspesnych, c.pocet("SELECT count(*) FROM trzba WHERE stav_eet = 'CEKA'"))

        vypln.smaz()
        println("PlneUloziste: po smazání výplně volno ${vypln.volnoB()} B")
        repeat(OPAKOVANI) {
            uspesnych++
            assertEquals(prvni + uspesnych - 1, c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis.toLong())
        }
        assertTrue(PragmySchematu.quickCheckOk(c.driver))
        overInvariantRady(c.driver)

        f.odesilac.odpoved = { z, _ -> f.odesilac.prijato(z) }
        cekejNa {
            c.fronta.zpracuj(Spoustec.RUCNE)
            c.stavyTrzeb().all { it == "POTVRZENA" }
        }
        assertEquals(uspesnych, c.stavyTrzeb().size.toLong())
        assertEquals(uspesnych, c.pocet("SELECT count(*) FROM trzba WHERE pok IS NOT NULL"))
    }

    /** Kód a fáze skutečné chyby: metoda frameworku na zásobníku ([metoda]) rozliší příkaz a `COMMIT`. */
    private suspend fun overFazi(c: PokladnaCore, nazev: String, sql: String, metoda: String) {
        val e = assertFailsWith<SQLiteFullException> {
            c.zapis.zapis {
                udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                c.driver.exec(sql)
            }
        }
        val zasobnik = e.stackTrace.filter { it.className.startsWith("android.database.sqlite.") }.map { it.methodName }
        println("PlneUloziste: $nazev: ${e.message} | potlačené ${e.suppressedExceptions} | $zasobnik")
        assertEquals(KodSqlite.FULL, kodZeZpravy(e.message)?.and(0xFF), "${e.message}")
        assertTrue(zasobnik.any { it.startsWith(metoda) }, "$zasobnik")
    }

    /** Výplňový soubor: `posix_fallocate` bloky zabere, ale nezapisuje je (rychlé, nezvětší obraz emulátoru). */
    private class Vypln(private val soubor: File) {
        private var velikost = 0L

        fun volnoB(): Long = Os.statvfs(soubor.parent).let { it.f_bavail * it.f_frsize }

        /** Zabere vše, co aplikace může (rezerva systému zůstane); nejmenší krok je jeden blok. */
        fun dopln() {
            val fd = Os.open(soubor.path, OsConstants.O_CREAT or OsConstants.O_WRONLY, PRAVA)
            try {
                var krok = NEJVETSI_KROK
                while (krok >= BLOK) {
                    try {
                        Os.posix_fallocate(fd, velikost, krok)
                        velikost += krok
                    } catch (e: ErrnoException) {
                        if (e.errno != OsConstants.ENOSPC) throw e
                        krok /= 2
                    }
                }
            } finally {
                Os.close(fd)
            }
        }

        fun smaz() {
            soubor.delete()
            check(!soubor.exists()) { "výplň nesmazána" }
            velikost = 0
        }
    }

    private companion object {
        const val MAX_PRODEJU = 2_000L
        const val OPAKOVANI = 5
        const val NEJVETSI_KROK = 1L shl 30
        const val BLOK = 4_096L
        const val PRAVA = 0x180 // 0600
    }
}
