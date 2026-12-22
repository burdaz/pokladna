@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.db.DriverFactory
import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.SpravaSchematu
import cz.ok3nko.pokladna.core.db.SqliteKodException
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.pripravPlnyDisk
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.uvolniDisk
import cz.ok3nko.pokladna.core.db.zaplnDisk
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.delay
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Plné úložiště a fronta EET (docs/16 kap. 5.7, 5.8): nic se neztratí ani nezdvojí, další pokus je vždy v plánu. */
class FrontaPlnyDiskTest {
    /** Odpověď FS se nevejde do DB: po uvolnění místa PRERUSENO a nový pokus s týmiž Daty, jeden POK. */
    @Test
    fun plnyDiskPriZapisuOdpovedi() = sCore { a ->
        val f = FrontaTest(a)
        // dat_odesl jde z reálných hodin a zpráva smí být stará nejvýš 50 s: první pokus o 30 s dřív
        var posun = -30L
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(realnyCas = { epochSecondsNow() + posun }))
        c.driver.pripravPlnyDisk()
        c.frontaImpl.repo.hak = { if (it == RepozitarFronty.FazeHaku.T5) c.driver.zaplnDisk() }
        assertEquals(VysledekDavky.Chyba("ZapisSelhal"), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, f.odesilac.pocet)
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertEquals(1.minutes, f.eet.planovac.plany.load().last())
        assertEquals(0L, c.pocet("SELECT count(*) FROM trzba WHERE pok IS NOT NULL"))

        c.frontaImpl.repo.hak = null
        c.uvolniDisk()
        posun = 0
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("PRERUSENO|||1", "PRIJATO|||0"), c.pokusy())
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(1L, c.pocet("SELECT count(*) FROM trzba WHERE pok IS NOT NULL"))
        val (prvni, druhy) = f.odesilac.odeslane.load()
        assertNotEquals(prvni.uuidZpravy, druhy.uuidZpravy)
        assertTrue(druhy.datOdesl >= prvni.datOdesl + 30, "nový dat_odesl")
        assertEquals(listOf(true, false), listOf(prvni.prvniZaslani, druhy.prvniZaslani))
        val data = f.odesilac.pripravene.load().map { it.second }
        assertEquals(2, data.size)
        assertEquals(data[0], data[1])
        assertEquals(c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = 1"), data[1])
    }

    /** Pokus nejde ani zapsat: nic se neodešle a po uvolnění místa jde o první zaslání. */
    @Test
    fun plnyDiskPredOdeslanimNicNeodesle() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        c.driver.pripravPlnyDisk()
        c.frontaImpl.repo.hak = { if (it == RepozitarFronty.FazeHaku.T4) c.driver.zaplnDisk() }
        assertEquals(VysledekDavky.Chyba("ZapisSelhal"), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(0, f.odesilac.pocet)
        assertEquals(emptyList(), c.pokusy())
        assertEquals(1.minutes, f.eet.planovac.plany.load().last())
        c.frontaImpl.repo.hak = null
        c.uvolniDisk()
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
    }

    /**
     * Trvale plný disk: průchod skončí výjimkou už při úklidu osiřelého pokusu. Každý průchod naplánuje právě jeden
     * další – za 1 min, dřív jen podle budoucího termínu backoffu tržby (prošlý nevede ke smyčce po sekundě).
     */
    @Test
    fun trvalePlnyDiskVzdyNaplanujeDalsiPokus() = sCore { a ->
        val f = FrontaTest(a)
        lateinit var t: PoruchovaTovarna
        f.o.tovarna = { d -> PoruchovaTovarna(d).also { t = it } }
        val c = f.otevri(trzeb = 1)
        // disk se zaplní, než přijde odpověď: nejde zapsat výsledek ani přerušení
        f.odesilac.odpoved = { z, _ ->
            t.zapisSelze = true
            f.odesilac.prijato(z)
        }
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(listOf("PROBIHA|||1"), c.pokusy())
        f.odesilac.odpoved = { z, _ -> f.odesilac.prijato(z) }

        suspend fun overPlan(ocekavany: Duration, termin: Long?) {
            t.zapisSelze = false
            termin?.let { po -> c.zapis.zapis { trzbaQueries.neuspech(po, 1) } }
            t.zapisSelze = true
            val pred = f.eet.planovac.plany.load().size
            assertEquals(VysledekDavky.Chyba("SqliteKodException"), realne { c.fronta.zpracuj(Spoustec.PLAN) })
            assertEquals(listOf(ocekavany), f.eet.planovac.plany.load().drop(pred), "termín $termin")
            assertEquals(1, f.odesilac.pocet)
        }
        val ted = f.hodiny.cas
        overPlan(1.minutes, null) // žádná tržba v backoffu: dřív bez plánu
        overPlan(1.minutes, null)
        overPlan(20.seconds, ted + 20)
        overPlan(1.minutes, ted + 600)
        t.cteniTerminuSelze = true
        overPlan(1.minutes, ted + 20) // termín nejde přečíst
        t.cteniTerminuSelze = false

        // termín uplynul: přepočet stavu zařadí nejvýš jeden průchod navíc, plán je vždy za 1 min
        val pred = f.eet.planovac.plany.load().size
        f.hodiny.cas = ted + 50
        assertEquals(VysledekDavky.Chyba("SqliteKodException"), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        realne { delay(500) }
        val plany = f.eet.planovac.plany.load().drop(pred)
        assertTrue(plany.size in 1..2 && plany.all { it == 1.minutes }, "$plany")

        t.zapisSelze = false
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1", "PRIJATO|||0"), c.pokusy())
    }

    /** Zápisy (`INSERT`, `UPDATE`) a čtení termínu backoffu lze přepnout na chybu. */
    private class PoruchovaTovarna(private val f: DriverFactory) : DriverFactory by f {
        @Volatile
        var zapisSelze = false

        @Volatile
        var cteniTerminuSelze = false

        override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver =
            Obal(f.otevri(soubor, sprava, priPoskozeni))

        override fun obnovPragmy(driver: SqlDriver) = f.obnovPragmy((driver as Obal).d)

        inner class Obal(val d: SqlDriver) : SqlDriver by d {
            override fun execute(
                identifier: Int?,
                sql: String,
                parameters: Int,
                binders: (SqlPreparedStatement.() -> Unit)?,
            ): QueryResult<Long> {
                if (zapisSelze && ZAPIS.containsMatchIn(sql)) throw SqliteKodException(KodSqlite.FULL)
                return d.execute(identifier, sql, parameters, binders)
            }

            override fun <R> executeQuery(
                identifier: Int?,
                sql: String,
                mapper: (SqlCursor) -> QueryResult<R>,
                parameters: Int,
                binders: (SqlPreparedStatement.() -> Unit)?,
            ): QueryResult<R> {
                if (cteniTerminuSelze && "min(dalsi_pokus_po)" in sql) throw SqliteKodException(KodSqlite.IOERR)
                return d.executeQuery(identifier, sql, mapper, parameters, binders)
            }
        }
    }

    private companion object {
        val ZAPIS = Regex("""^\s*(INSERT|UPDATE)\b""")
    }
}
