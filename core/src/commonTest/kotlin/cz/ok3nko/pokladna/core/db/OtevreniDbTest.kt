package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Otevření a založení DB (docs/16 3.5 krok 3; implementační návrh PR 1, testy 1–3, 8–10, 18). */
class OtevreniDbTest {

    /** 1: čerstvá DB má po otevření požadované pragmy. */
    @Test
    fun cerstvaDbMaPozadovanePragmy() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            assertEquals(emptyList(), PragmyDb.over(d))
            val hodnoty = vTransakci(d) {
                listOf("foreign_keys", "journal_mode", "synchronous", "recursive_triggers")
                    .map { d.dotazString("PRAGMA $it")?.lowercase() }
            }
            assertEquals(listOf("1", "wal", "2", "1"), hodnoty)
        }
    }

    /** 2: db_info po založení odpovídá ParametryDb i názvu souboru (O3). */
    @Test
    fun dbInfoPoZalozeni() {
        val kombinace = listOf(
            EetEnvironment.PLAYGROUND to RezimDb.PLNY,
            EetEnvironment.PRODUKCE to RezimDb.PLNY,
            EetEnvironment.PLAYGROUND to RezimDb.JEN_OVERENI,
        )
        for ((prostredi, rezim) in kombinace) vAdresari { adresar ->
            val p = parametry(prostredi, rezim)
            otevriDb(platforma.tovarna(adresar), p).pouzij { d ->
                assertEquals(1L, d.dotazLong("SELECT count(*) FROM db_info"))
                val info = d.dbInfo()
                assertEquals(p.prostredi.name, info.prostredi)
                assertEquals(p.soubor.prostredi.name, info.prostredi)
                assertEquals(rezim.name, info.rezim)
                assertEquals(p.instalace, info.instalace)
                assertEquals(36, info.instalace.length)
                assertEquals(VYTVORENO, info.vytvoreno)
                assertEquals(1L, d.userVersion())
            }
            assertTrue(platforma.existuje(cesta(adresar, "pokladna-${prostredi.name.lowercase()}.db")))
        }
    }

    /** 3: znovuotevření nezakládá a nemění instalaci. */
    @Test
    fun znovuotevreniNezaklada() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        val p1 = parametry()
        otevriDb(f, p1).close()
        val sprava = CitaciSprava(ZalozeniDb(parametry()))
        otevriDb(f, p1.soubor, sprava).pouzij { d ->
            assertEquals(0, sprava.zalozVolano)
            assertEquals(0, sprava.migrujVolano)
            assertEquals(p1.instalace, d.dbInfo().instalace)
        }
    }

    /** 8: novější schéma → typovaná výjimka na všech platformách (O10), soubor beze změny. */
    @Test
    fun novejsiSchemaSeNeotevre() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        val p = parametry()
        otevriDb(f, p).pouzij { d -> d.exec("PRAGMA user_version = 99") }
        val db = cesta(adresar, p.soubor.nazev)
        val pred = platforma.cti(db)
        assertEquals(99L, userVersionZHlavicky(pred))

        val e = assertFailsWith<NovejsiSchemaException> { otevriDb(f, p) }
        assertEquals(99L, e.verzeVDb)
        assertEquals(PokladnaDb.Schema.version, e.verzeKodu)
        val po = platforma.cti(db)
        assertEquals(99L, userVersionZHlavicky(po))
        assertContentEquals(pred, po)
    }

    /** 9: verze SQLite na platformě (S7: Android 12 = 3.32), dialekt 3.30. */
    @Test
    fun verzeSqlite() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val verze = d.dotazString("SELECT sqlite_version()")!!
            println("S7 ${platforma.nazev}: sqlite_version() = $verze")
            val (hlavni, vedlejsi) = verze.split(".").map { it.toInt() }
            assertTrue(hlavni > 3 || (hlavni == 3 && vedlejsi >= 30), "SQLite $verze < 3.30.0")
        }
    }

    /** 10: založení je atomické – výjimka po Schema.create nezanechá schéma ani verzi. */
    @Test
    fun zalozeniJeAtomicke() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        val p = parametry()
        val selhavajici = object : CitaciSprava(ZalozeniDb(p)) {
            override fun zaloz(driver: SqlDriver) {
                zalozVolano++
                PokladnaDb.Schema.create(driver)
                throw IllegalStateException("umele selhani zalozeni")
            }
        }
        ocekavejChybu("umele selhani zalozeni") { otevriDb(f, p.soubor, selhavajici) }
        assertTrue(selhavajici.zalozVolano >= 1, "zaloz se nevolalo") // Android 2× (O5)

        var objektu = -1L
        var verzePredZalozenim = -1L
        val zaznamova = object : CitaciSprava(ZalozeniDb(p)) {
            override fun zaloz(driver: SqlDriver) {
                objektu = driver.dotazLong("SELECT count(*) FROM sqlite_master")!!
                verzePredZalozenim = driver.userVersion()
                super.zaloz(driver)
            }
        }
        otevriDb(f, p.soubor, zaznamova).pouzij { d ->
            assertEquals(0L, objektu)
            assertEquals(0L, verzePredZalozenim)
            assertEquals(1, zaznamova.zalozVolano)
            assertEquals(p.instalace, d.dbInfo().instalace)
            assertEquals(1L, d.userVersion())
        }
    }

    /**
     * 18: háček predMigraci (O2) běží mimo transakci (VACUUM INTO v transakci selže) a je idempotentní.
     * Na API 31 ověřuje, že VACUUM INTO funguje v onConfigure.
     */
    @Test
    fun predMigraciVytvoriSnimek() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        val p = parametry()
        otevriDb(f, p).close()
        val snimek = cesta(adresar, "${p.soubor.nazev}.pred-migraci-v1")
        val v2 = object : SpravaSchematu {
            var predMigraci = 0
            var migruj = 0
            override val verze = 2L
            override fun predMigraci(driver: SqlDriver, z: Long, na: Long) {
                predMigraci++
                assertEquals(1L, z)
                assertEquals(2L, na)
                if (platforma.existuje(snimek)) return
                driver.execute(null, "VACUUM INTO ?", 1) { bindString(0, snimek) }
            }
            override fun zaloz(driver: SqlDriver) = error("nečekané založení")
            override fun migruj(driver: SqlDriver, z: Long, na: Long) {
                migruj++
            }
            override fun novejsi(z: Long, na: Long): Nothing = error("nečekaná novější verze")
        }
        otevriDb(f, p.soubor, v2).pouzij { d ->
            assertEquals(2L, d.userVersion())
            assertEquals(p.instalace, d.dbInfo().instalace)
        }
        assertTrue(v2.predMigraci >= 1)
        assertTrue(v2.migruj >= 1)
        assertTrue(platforma.existuje(snimek), "snímek před migrací chybí")
        val bajty = platforma.cti(snimek)
        assertEquals(1L, userVersionZHlavicky(bajty))

        vAdresari { kopie ->
            platforma.zapis(cesta(kopie, p.soubor.nazev), bajty)
            otevriDb(platforma.tovarna(kopie), p).pouzij { d ->
                assertEquals(1L, d.userVersion())
                assertEquals(p.instalace, d.dbInfo().instalace)
            }
        }
    }
}
