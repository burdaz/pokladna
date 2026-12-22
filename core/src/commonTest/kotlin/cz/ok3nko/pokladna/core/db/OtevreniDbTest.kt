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
                listOf("foreign_keys", "journal_mode", "synchronous", "recursive_triggers", "ignore_check_constraints")
                    .map { d.dotazString("PRAGMA $it")?.lowercase() }
            }
            assertEquals(listOf("1", "wal", "2", "1", "0"), hodnoty)
        }
    }

    /**
     * S5: zapnuté ignore_check_constraints na zapisujícím spojení zpětné čtení odhalí. Nastaví se
     * uvnitř transakce (spojení je připnuté), [PragmyDb.over] běží jako vnořená transakce.
     */
    @Test
    fun ignoreCheckConstraintsJeNeshoda() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            vTransakci(d) {
                d.exec("PRAGMA ignore_check_constraints = 1")
                try {
                    assertEquals(listOf(NeshodaPragmy("ignore_check_constraints", "0", "1")), PragmyDb.over(d))
                } finally {
                    d.exec("PRAGMA ignore_check_constraints = 0")
                }
            }
            assertEquals(emptyList(), PragmyDb.over(d))
        }
    }

    /** 2: db_info po založení odpovídá ParametryDb i názvu souboru (O3); očekávané hodnoty jako literály. */
    @Test
    fun dbInfoPoZalozeni() {
        data class Pripad(
            val prostredi: EetEnvironment,
            val rezim: RezimDb,
            val kod: String,
            val kodRezimu: String,
            val soubor: String,
        )
        val pripady = listOf(
            Pripad(EetEnvironment.PLAYGROUND, RezimDb.PLNY, "PLAYGROUND", "PLNY", "pokladna-playground.db"),
            Pripad(EetEnvironment.PRODUKCE, RezimDb.PLNY, "PRODUKCE", "PLNY", "pokladna-produkce.db"),
            Pripad(
                EetEnvironment.PLAYGROUND,
                RezimDb.JEN_OVERENI,
                "PLAYGROUND",
                "JEN_OVERENI",
                "pokladna-playground.db",
            ),
        )
        for (c in pripady) {
            vAdresari { adresar ->
                val p = parametry(c.prostredi, c.rezim)
                otevriDb(platforma.tovarna(adresar), p).pouzij { d ->
                    assertEquals(1L, d.dotazLong("SELECT count(*) FROM db_info"))
                    val info = d.dbInfo()
                    assertEquals(c.kod, info.prostredi)
                    assertEquals(c.kodRezimu, info.rezim)
                    assertEquals(p.instalace, info.instalace)
                    assertEquals(36, info.instalace.length)
                    assertEquals(VYTVORENO, info.vytvoreno)
                    assertEquals(VERZE_KODU, d.userVersion())
                }
                assertEquals(setOf(c.soubor), platforma.vypis(adresar).filter { it.endsWith(".db") }.toSet())
            }
        }
    }

    /** O3: přetížení se správou jiného prostředí, než má soubor, se odmítne dřív, než cokoli vznikne. */
    @Test
    fun spravaJinehoProstrediSeOdmitne() = vAdresari { adresar ->
        assertFailsWith<IllegalArgumentException> {
            otevriDb(
                platforma.tovarna(adresar),
                SouborDb(EetEnvironment.PRODUKCE),
                ZalozeniDb(parametry(EetEnvironment.PLAYGROUND)),
            )
        }
        assertEquals(emptySet(), platforma.vypis(adresar))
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

    /**
     * 8: novější schéma → typovaná výjimka na všech platformách (O10), soubor beze změny.
     * Rychle ji vyhodí už předkontrola z hlavičky; kontrola v SQLite (verze jen ve WAL) se ověří
     * přímým otevřením továrnou bez předkontroly.
     */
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
        assertContentEquals(pred, platforma.cti(db))

        val e2 =
            ocekavejVyjimku<NovejsiSchemaException> { f.otevri(p.soubor, ZalozeniDb(p)).pouzij { PragmyDb.over(it) } }
        assertEquals(99L, e2.verzeVDb)
        assertEquals(99L, userVersionZHlavicky(platforma.cti(db)))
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

        var objekty: List<String>? = null
        var verzePredZalozenim = -1L
        val zaznamova = object : CitaciSprava(ZalozeniDb(p)) {
            override fun zaloz(driver: SqlDriver) {
                objekty = objektySchematu(driver)
                verzePredZalozenim = driver.userVersion()
                super.zaloz(driver)
            }
        }
        otevriDb(f, p.soubor, zaznamova).pouzij { d ->
            assertEquals(emptyList(), objekty)
            assertEquals(0L, verzePredZalozenim)
            assertEquals(1, zaznamova.zalozVolano)
            assertEquals(p.instalace, d.dbInfo().instalace)
            assertEquals(VERZE_KODU, d.userVersion())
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
        val snimek = cesta(adresar, "${p.soubor.nazev}.pred-migraci-v$VERZE_KODU")
        val v2 = object : SpravaSchematu {
            var predMigraci = 0
            var migruj = 0
            override val verze = FALESNA_VERZE
            override val prostredi: EetEnvironment? = null
            override fun predMigraci(driver: SqlDriver, z: Long, na: Long) {
                predMigraci++
                assertEquals(VERZE_KODU, z)
                assertEquals(FALESNA_VERZE, na)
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
            assertEquals(FALESNA_VERZE, d.userVersion())
            assertEquals(p.instalace, d.dbInfo().instalace)
        }
        assertTrue(v2.predMigraci >= 1)
        assertTrue(v2.migruj >= 1)
        assertTrue(platforma.existuje(snimek), "snímek před migrací chybí")
        val bajty = platforma.cti(snimek)
        assertEquals(VERZE_KODU, userVersionZHlavicky(bajty))

        vAdresari { kopie ->
            platforma.zapis(cesta(kopie, p.soubor.nazev), bajty)
            otevriDb(platforma.tovarna(kopie), p).pouzij { d ->
                assertEquals(VERZE_KODU, d.userVersion())
                assertEquals(p.instalace, d.dbInfo().instalace)
            }
        }
    }
}
