package cz.ok3nko.pokladna.core.db

import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import cz.ok3nko.pokladna.core.model.TypUdalosti
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Správa aktuální transakce v [AndroidDriverSHelperem] (opravy SQLDelight #6387 a #6406). Odstranit spolu s vlastním
 * řešením. Společný průběh přes `ZapisDb` a prodej ověřuje [PlnyDiskTest] (běží i na zařízení).
 */
class AndroidPlnyDiskTest {
    /**
     * Skutečný FULL na jednom stálém vlákně: framework hlásí „cannot rollback“, odkaz na transakci nezůstane. Bez
     * vlastní správy transakce spadne druhé opakování na „Vnořená zápisová transakce“.
     */
    @Test
    fun plnyDiskNaJednomVlakne() = vAdresari { adresar ->
        val vlakno = Executors.newSingleThreadExecutor()
        try {
            vlakno.submit {
                otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
                    d.pripravPlnyDisk()
                    val z = ZapisDb(d, pokladnaDb(d), {}, brana(adresar))
                    repeat(3) {
                        val e = assertFailsWith<SQLiteFullException> {
                            z.zapisovaTransakce {
                                udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                                d.zaplnDisk()
                            }
                        }
                        val zprava = e.suppressedExceptions.single().zpravy()
                        assertTrue(zprava.contains("cannot rollback"), zprava)
                    }
                    assertNull(d.currentTransaction())
                    z.zapisovaTransakce {
                        d.uvolniDisk()
                        udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null)
                    }
                    assertEquals(1L, d.dotazLong("SELECT count(*) FROM udalost"))
                }
            }.get()
        } finally {
            vlakno.shutdown()
        }
    }

    /** Chyba `BEGIN`, označení úspěchu i `COMMIT`: odkaz nezůstane, nic se nezapíše, další zápis projde. */
    @Test
    fun chybaZahajeniAUkonceni() {
        val begin = SQLiteDatabaseLockedException("begin")
        val uspech = IllegalStateException("uspech")
        val commit = SQLiteFullException("commit")
        for ((poruchy, ocekavana) in listOf(
            Poruchy(begin = begin) to begin,
            Poruchy(uspech = uspech) to uspech,
            Poruchy(konec = commit) to commit,
            Poruchy(uspech = uspech, konec = commit) to uspech,
        )) {
            vAdresari { adresar ->
                otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
                    val helper = PoruchovyHelper((d as AndroidDriverSHelperem).helper)
                    val p = AndroidDriverSHelperem(helper)
                    val z = ZapisDb(p, pokladnaDb(p), {}, brana(adresar))
                    helper.poruchy = poruchy
                    val e = assertFailsWith<Exception> {
                        z.zapisovaTransakce { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
                    }
                    assertSame<Throwable>(ocekavana, e)
                    if (poruchy.uspech != null && poruchy.konec != null) {
                        assertSame<Throwable>(commit, e.suppressedExceptions.single(), "druhá chyba jen potlačená")
                    }
                    assertNull(p.currentTransaction())
                    helper.poruchy = Poruchy()
                    assertEquals(0L, d.dotazLong("SELECT count(*) FROM udalost"))
                    z.zapisovaTransakce { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
                    assertEquals(1L, d.dotazLong("SELECT count(*) FROM udalost"))
                }
            }
        }
    }

    /** Vnořená transakce SQLDelightu: ukončení vnitřní obnoví vnější, `COMMIT` udělá až vnější. */
    @Test
    fun vnorenaObnoviVnejsi() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val db = pokladnaDb(d)
            db.transaction {
                val vnejsi = d.currentTransaction()
                db.transaction { db.udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
                assertSame(vnejsi, d.currentTransaction())
            }
            assertNull(d.currentTransaction())
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM udalost"))
        }
    }

    private class Poruchy(
        val begin: SQLiteException? = null,
        val uspech: RuntimeException? = null,
        val konec: SQLiteException? = null,
    )

    /** Náhradní helper: skutečná DB s poruchou zahájení, označení úspěchu a ukončení transakce. */
    private class PoruchovyHelper(private val h: SupportSQLiteOpenHelper) : SupportSQLiteOpenHelper by h {
        var poruchy = Poruchy()

        override val writableDatabase: SupportSQLiteDatabase by lazy {
            val db = h.writableDatabase
            object : SupportSQLiteDatabase by db {
                override fun beginTransactionNonExclusive() {
                    poruchy.begin?.let { throw it }
                    db.beginTransactionNonExclusive()
                }

                override fun setTransactionSuccessful() {
                    // selhaný COMMIT = vrácená transakce, proto se úspěch při poruše ukončení neoznačí
                    poruchy.uspech?.let { throw it }
                    if (poruchy.konec == null) db.setTransactionSuccessful()
                }

                override fun endTransaction() {
                    db.endTransaction()
                    poruchy.konec?.let { throw it }
                }
            }
        }
    }

    private fun brana(adresar: String) =
        BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
}
