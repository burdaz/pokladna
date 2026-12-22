package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Testy jen pro JVM (11, 12, 19). */
class JvmOtevreniDbTest {

    /** 11: neshoda pragmat → typovaná výjimka, soubor beze změny, další otevření projde (O10). */
    @Test
    fun neshodaPragmatOdmitneDb() = vAdresari { adresar ->
        val p = parametry()
        val dir = File(adresar)
        otevriDb(JvmDriverFactory(dir), p).close()
        val db = File(dir, p.soubor.nazev)
        val pred = db.readBytes()

        val e = assertFailsWith<NeshodaPragmatException> {
            otevriDb(JvmDriverFactory(dir, JvmDriverFactory.VYCHOZI + ("synchronous" to "NORMAL")), p)
        }
        assertEquals(listOf(NeshodaPragmy("synchronous", "2", "1")), e.neshody)
        val po = db.readBytes()
        assertContentEquals(pred, po)
        assertEquals(VERZE_KODU, userVersionZHlavicky(po))

        otevriDb(JvmDriverFactory(dir), p).pouzij { d -> assertEquals(p.instalace, d.dbInfo().instalace) }
    }

    /** 12: over ze dvou vláken (každé vlákno má u JdbcSqliteDriver vlastní spojení). */
    @Test
    fun overZeDvouVlaken() = vAdresari { adresar ->
        otevriDb(JvmDriverFactory(File(adresar)), parametry()).pouzij { d ->
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val vysledky = (1..2).map {
                    pool.submit<List<NeshodaPragmy>> {
                        start.await()
                        PragmyDb.over(d)
                    }
                }
                start.countDown()
                vysledky.forEach { assertEquals(emptyList(), it.get(30, TimeUnit.SECONDS)) }
            } finally {
                pool.shutdownNow()
            }
        }
    }

    /** 19a: zavritPriChybe zavře driver a chybu zavření připojí jako potlačenou (O6). */
    @Test
    fun zavritPriChybePripojiPotlacenou() = vAdresari { adresar ->
        val zavreni = IllegalStateException("zavreni selhalo")
        val d = CitaciDriver(JdbcSqliteDriver("jdbc:sqlite:" + File(adresar, "x.db").absolutePath), zavreni)
        val chyba = IllegalStateException("puvodni")
        val e = assertFailsWith<IllegalStateException> { d.zavritPriChybe { throw chyba } }
        assertSame(chyba, e)
        assertEquals(1, d.zavreno)
        assertSame(zavreni, e.suppressedExceptions.single())
    }

    /** 19b: výjimka ze SpravaVerze.proved → továrna driver zavře, další otevření projde. */
    @Test
    fun tovarnaZavreDriverPriChybe() = vAdresari { adresar ->
        val dir = File(adresar)
        val p = parametry()
        val drivery = mutableListOf<CitaciDriver>()
        val f = JvmDriverFactory(dir, JvmDriverFactory.VYCHOZI) { url, props ->
            CitaciDriver(JdbcSqliteDriver(url, props)).also { drivery += it }
        }
        val selhavajici = object : CitaciSprava(ZalozeniDb(p)) {
            override fun zaloz(driver: SqlDriver) = throw IllegalStateException("umele selhani")
        }
        assertFailsWith<IllegalStateException> { f.otevri(p.soubor, selhavajici) }
        assertEquals(1, drivery.single().zavreno)

        otevriDb(f, p).pouzij { d ->
            assertEquals(p.instalace, d.dbInfo().instalace)
            assertEquals(0, drivery[1].zavreno)
        }
    }

    private class CitaciDriver(private val d: SqlDriver, private val chybaZavreni: Throwable? = null) : SqlDriver by d {
        var zavreno = 0
        override fun close() {
            zavreno++
            d.close()
            chybaZavreni?.let { throw it }
        }
    }

    /**
     * Bod 2 review: dvě souběžná otevření nové DB (dva drivery = dvě spojení) ji nezaloží dvakrát.
     * `user_version` se čte znovu uvnitř transakce; pozdější zápis nad starým snímkem skončí
     * `SQLITE_BUSY`, nikdy druhým založením. Opakuje se kvůli načasování.
     */
    @Test
    fun soubezneOtevreniNezaloziDvakrat() {
        var selhani = 0
        repeat(25) {
            vAdresari { adresar ->
                val dir = File(adresar)
                val pp = listOf(parametry(), parametry())
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(2)
                val vysledky = try {
                    val ulohy = pp.map { p ->
                        pool.submit<Result<String>> {
                            start.await()
                            runCatching { otevriDb(JvmDriverFactory(dir), p).pouzij { d -> d.dbInfo().instalace } }
                        }
                    }
                    start.countDown()
                    ulohy.map { it.get(60, TimeUnit.SECONDS) }
                } finally {
                    pool.shutdownNow()
                }
                val ok = vysledky.mapNotNull { it.getOrNull() }
                selhani += vysledky.size - ok.size
                vysledky.mapNotNull { it.exceptionOrNull() }.forEach { e ->
                    assertTrue(e.zpravy().contains("SQLITE_BUSY"), "nečekaná chyba: ${e.zpravy()}")
                }
                otevriDb(JvmDriverFactory(dir), pp[0]).pouzij { d ->
                    assertEquals(1L, d.dotazLong("SELECT count(*) FROM db_info"))
                    val instalace = d.dbInfo().instalace
                    assertTrue(instalace in pp.map { it.instalace })
                    ok.forEach { assertEquals(instalace, it) }
                }
            }
        }
        println("souběžné otevření: $selhani z 50 pokusů skončilo SQLITE_BUSY")
    }
}
