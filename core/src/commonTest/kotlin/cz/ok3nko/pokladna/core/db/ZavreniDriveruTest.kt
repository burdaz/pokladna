package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Zavírání driveru právě jednou a bez výjimky (op S1, bz 5, Q10) a přepočet upozornění u instance
 * z registru (tester 3). docs/22 kap. 5.3.
 */
class ZavreniDriveruTest {
    /** Sdílený stav poruch: `Otevirac` sestavuje úložiště při každém `otevri` znovu. */
    private class Stav {
        var zavreni = 0
        var closeSelze = false
        var chybaVypisu: Throwable? = null
    }

    /** Driver, který počítá `close()` a volitelně z něj vyhodí výjimku se „zprávou s cestou“. */
    private class PocitanyDriver(private val d: SqlDriver, private val st: Stav) : SqlDriver by d {
        override fun close() {
            st.zavreni++
            d.close()
            if (st.closeSelze) throw IllegalStateException("/data/user/0/cesta.db")
        }
    }

    private fun otevirac(adresar: String, st: Stav) = Otevirac(
        adresar,
        // výpis adresáře selže – trefí přepočet upozornění v kroku 9
        upravy = { u ->
            object : UpravySouboruDb by u {
                override fun vypis(): List<String> = st.chybaVypisu?.let { throw it } ?: u.vypis()
            }
        },
        tovarna = { f ->
            object : DriverFactory by f {
                override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
                    PocitanyDriver(f.otevri(soubor, sprava, priPoskozeni), st)
            }
        },
    )

    /** CORRUPT v přepočtu upozornění (krok 9, ještě v režimu otevírání): odložení, driver zavřen právě jednou. */
    @Test
    fun korupceVPrepoctuZavreJednou() = sCore { adresar ->
        pripravDb(adresar)
        val st = Stav().apply { chybaVypisu = SqliteKodException(KodSqlite.CORRUPT) }
        val o = otevirac(adresar, st)
        assertIs<OtevreniVysledek.Poskozena>(o.otevri())
        assertEquals(1, st.zavreni)
        assertNull(RegistrDb.zaznam(o.klicRegistru()).instance)
    }

    /** Výjimka z `close()` se nepropaguje (Q10): `otevri` vrátí výsledek chyby, ne výjimku. */
    @Test
    fun vyjimkaZeZavreniNepropaguje() = sCore { adresar ->
        pripravDb(adresar)
        val st = Stav().apply {
            chybaVypisu = SqliteKodException(KodSqlite.IOERR)
            closeSelze = true
        }
        assertEquals(OtevreniVysledek.ChybaIo(KodSqlite.IOERR), otevirac(adresar, st).otevri())
        assertEquals(1, st.zavreni)
    }

    /** Zavření instance se selhávajícím `close()`: `zavri()` nevyhodí, druhé zavření driver znovu nezavírá. */
    @Test
    fun zavriInstanceJednouBezVyjimky() = sCore { adresar ->
        val st = Stav()
        val c = otevirac(adresar, st).ok()
        st.closeSelze = true
        c.zavri()
        c.zavri()
        c.brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA) // po zavření: jen příznak, nic se nezavírá znovu
        assertEquals(1, st.zavreni)
        assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value)
    }

    /** Op N1: hlášení poškození i ve stavu `ZAVRENA` zapíše příznak `ZJISTENO`. */
    @Test
    fun hlaseniPoZavreniZapisePriznak() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        c.zavri()
        c.brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
        val prz = Odkladani(platforma.uloziste(adresar).upravy, c.prostrediSoubor(), { 0 }).nactiPriznak()
        assertEquals(StavPriznaku.ZJISTENO, prz?.stav)
        assertEquals(DuvodPoskozeni.KONTROLA, prz?.duvod)
    }

    /** Tester 3: přechodná chyba přepočtu u zdravé instance z registru → `Ok` s posledními upozorněními, nezavírat. */
    @Test
    fun prechodnaChybaPrepoctuUZdraveInstance() = sCore { adresar ->
        pripravDb(adresar)
        val st = Stav()
        val o = otevirac(adresar, st)
        val c = o.ok()
        val upozorneni = c.upozorneni.value
        st.chybaVypisu = SqliteKodException(KodSqlite.IOERR)
        val r = assertIs<OtevreniVysledek.Ok>(o.otevri())
        assertSame(c, r.core)
        assertEquals(upozorneni, r.upozorneni)
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        assertEquals(0, st.zavreni)
    }

    private fun cz.ok3nko.pokladna.core.PokladnaCore.prostrediSoubor() = SouborDb(prostredi)
}
