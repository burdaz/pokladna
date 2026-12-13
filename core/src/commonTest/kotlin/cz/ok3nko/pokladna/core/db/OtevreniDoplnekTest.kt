package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.KontrolaDb
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Doplněk `OtevreniPokladnyTest` / `PoskozeniTest` / `PriznakKontrolaTest` / `PoskozeniZaBehuTest`
 * (docs/22 kap. 3, 5, 6, 11): identita bez zápisu, souběh, registr s nezdravou instancí, příznak
 * end-to-end, Android `onCorruption` (simulace továrnou), synchronní kontrola.
 */
class OtevreniDoplnekTest {
    private val pg = SouborDb(EetEnvironment.PLAYGROUND)
    private val prod = SouborDb(EetEnvironment.PRODUKCE)

    /**
     * Soubory adresáře → SHA-256; porovnání „beze změny“. Bez `-shm` (odvozený index WAL) a bez **prázdného**
     * `-wal`: Apple SQLite má perzistentní WAL – po zavření nechá 0B `-wal` (data nenese; že driver je
     * opravdu zavřený, ověřuje `IosPopisovaceTest`).
     */
    private fun stav(adresar: String): Map<String, String> = platforma.vypis(adresar)
        .filterNot { it.endsWith("-shm") }
        .filterNot { it.endsWith("-wal") && platforma.cti(cesta(adresar, it)).isEmpty() }
        .filter { platforma.jeSoubor(cesta(adresar, it)) }
        .associateWith { sha(platforma.cti(cesta(adresar, it))) }

    private fun poskodStranku(adresar: String, nazev: String, tabulka: String): ByteArray {
        val root = otevriDb(
            platforma.tovarna(adresar),
            parametry(
                if (nazev ==
                    prod.nazev
                ) {
                    EetEnvironment.PRODUKCE
                } else {
                    EetEnvironment.PLAYGROUND
                },
            ),
        )
            .pouzij { it.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = '$tabulka'")!! }
        val b = platforma.cti(cesta(adresar, nazev))
        b[((root - 1) * velikostStranky(b)).toInt()] = 0
        platforma.zapis(cesta(adresar, nazev), b)
        return b
    }

    // --- identita před migrací (op V5), Chybi (op S3) ---

    /**
     * PG soubor pod jménem PROD s nižší verzí: `NesouladProstredi`, adresář **přesně** beze změny
     * (žádný snímek, `.tmp`, příznak ani WAL s daty), trezor bez zápisu. Totéž bez migrace.
     */
    @Test
    fun identitaBezJakehokoliZapisu() = sCore { adresar ->
        vAdresari { jinde ->
            pripravDb(jinde) { t -> t.trzba() }
            platforma.zapis(cesta(adresar, prod.nazev), platforma.cti(cesta(jinde, pg.nazev)))
        }
        val pred = stav(adresar)
        val o = Otevirac(adresar)
        for (haky in listOf(
            HakyOtevreni(verze = 2, migrace = { _, _, _ ->
                error("migrace nesmí běžet")
            }),
            HakyOtevreni(),
        )) {
            for (zalozeni in Zalozeni.entries) {
                assertEquals(
                    OtevreniVysledek.NesouladProstredi(EetEnvironment.PLAYGROUND),
                    o.otevri(EetEnvironment.PRODUKCE, zalozeni = zalozeni, haky = haky),
                    "verze ${haky.verze}, $zalozeni",
                )
                assertEquals(pred, stav(adresar), "verze ${haky.verze}, $zalozeni")
            }
        }
        assertEquals(emptyList(), o.trezor.zapisy)
    }

    /** `JEN_OVERENI` v DB, otevírá se `PLNY` (a obráceně) před migrací: `NesouladRezimu`, adresář beze změny ([Q2 A]). */
    @Test
    fun rezimObemaSmeryBezZapisu() = sCore { adresar ->
        for ((vDb, ocekavany) in listOf(RezimDb.JEN_OVERENI to RezimDb.PLNY, RezimDb.PLNY to RezimDb.JEN_OVERENI)) {
            val a = cesta(adresar, vDb.kod)
            platforma.mkdir(a)
            pripravDb(a, rezim = vDb)
            val pred = stav(a)
            assertEquals(
                OtevreniVysledek.NesouladRezimu(vDb),
                Otevirac(a).otevri(
                    rezim = ocekavany,
                    haky = HakyOtevreni(verze = 2, migrace = { _, _, _ ->
                        error("ne")
                    }),
                ),
            )
            assertEquals(pred, stav(a), vDb.kod)
        }
    }

    /** `NEZAKLADAT` + `user_version = 0` (pád při zakládání): `Chybi(…, true)` a `.db` bajtově beze změny (op S3). */
    @Test
    fun nulovaVerzeBezZapisu() = sCore { adresar ->
        val p = parametry(EetEnvironment.PRODUKCE)
        val selze = object : CitaciSprava(ZalozeniDb(p)) {
            override fun zaloz(driver: SqlDriver) = throw IllegalStateException("pád při zakládání")
        }
        runCatching { otevriDb(platforma.tovarna(adresar), p.soubor, selze) }
        val pred = platforma.cti(cesta(adresar, prod.nazev))
        val vypis = platforma.vypis(adresar).filterNot { it.endsWith("-shm") }.toSet()
        repeat(2) {
            assertEquals(
                OtevreniVysledek.Chybi(emptyList(), true),
                Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
            )
        }
        assertContentEquals(pred, platforma.cti(cesta(adresar, prod.nazev)))
        assertEquals(0L, userVersionZHlavicky(platforma.cti(cesta(adresar, prod.nazev))))
        assertEquals(vypis, platforma.vypis(adresar).filterNot { it.endsWith("-shm") }.toSet())
        assertFalse(platforma.existuje(cesta(adresar, prod.priznak.nazev)))
    }

    /** Cizí soubor s tabulkami a `user_version = 0` → `Poskozena` (`NEPRAZDNE_SCHEMA`), ne `Chybi` ani založení. */
    @Test
    fun neprazdneSchemaOdlozi() = sCore { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry(EetEnvironment.PRODUKCE)).pouzij {
            it.exec("PRAGMA user_version = 0")
        }
        val b = platforma.cti(cesta(adresar, prod.nazev))
        assertEquals(0L, userVersionZHlavicky(b))
        val pred = otiskyAdresare(adresar)
        for (zalozeni in Zalozeni.entries) {
            val a = cesta(adresar, zalozeni.name)
            platforma.mkdir(a)
            platforma.zapis(cesta(a, prod.nazev), b)
            val r =
                assertIs<OtevreniVysledek.Poskozena>(
                    Otevirac(a).otevri(EetEnvironment.PRODUKCE, zalozeni = zalozeni),
                    "$zalozeni",
                )
            assertTrue(r.odlozeniDokonceno)
            if (platforma.frameworkoveTabulky.isEmpty()) {
                assertContentEquals(
                    b,
                    platforma.cti(cesta(a, r.odlozenySoubor)),
                )
            }
        }
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
    }

    /** `db_info` s neplatným kódem prostředí (porušený CHECK) → `Poskozena`, ne `NesouladProstredi`. */
    @Test
    fun neplatneDbInfoOdlozi() = sCore { adresar ->
        pripravDb(adresar) { t ->
            t.sql("DROP TRIGGER db_info_nemenne")
            vTransakci(t.d) {
                // pragma platí pro spojení – jedno spojení přes transakci
                t.sql("PRAGMA ignore_check_constraints = ON")
                t.sql("UPDATE db_info SET prostredi = 'JINE'")
                t.sql("PRAGMA ignore_check_constraints = OFF")
            }
        }
        val pred = otiskyAdresare(adresar)
        val r = assertIs<OtevreniVysledek.Poskozena>(Otevirac(adresar).otevri())
        assertTrue(r.odlozeniDokonceno)
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
        assertFalse(platforma.existuje(cesta(adresar, pg.nazev)))
    }

    /** Nepřístupný adresář DB → `ChybaIo(3)` (iOS podle [Q9 A]), nic se nezaloží ani nepřesune. */
    @Test
    fun nepristupnyAdresar() = sCore { adresar ->
        val a = cesta(adresar, "db")
        platforma.mkdir(a)
        pripravDb(a)
        val pred = stav(a)
        platforma.chmod(a, 0)
        try {
            assertEquals(OtevreniVysledek.ChybaIo(KodSqlite.PERM), Otevirac(a).otevri(chranena = true))
            assertEquals(
                if (platforma.nazev ==
                    "iOS"
                ) {
                    OtevreniVysledek.NedostupnaDoOdemceni
                } else {
                    OtevreniVysledek.ChybaIo(KodSqlite.PERM)
                },
                Otevirac(a).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT, chranena = null),
            )
        } finally {
            platforma.chmod(a, 0x1C0)
        }
        assertEquals(pred, stav(a))
    }

    // --- souběh (kap. 5.1) ---

    /** Souběžná otevření DB, která potřebuje migraci: jedna instance, jeden snímek, jedna migrace. */
    @Test
    fun soubeznaOtevreniSMigraci() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val v2 =
            HakyOtevreni(verze = 2, migrace = { d, _, _ -> d.execute(null, "CREATE TABLE test_v2 (a INTEGER)", 0) })
        val o = Otevirac(adresar)
        val r = coroutineScope { (1..6).map { async { o.otevri(haky = v2) } }.awaitAll() }
        val instance = r.map { assertIs<OtevreniVysledek.Ok>(it).core }
        assertTrue(instance.all { it === instance[0] })
        assertEquals(listOf(pg.snimek(1, 1).nazev), platforma.vypis(adresar).filter { "pred-migraci" in it })
        assertEquals(1L, instance[0].driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'MIGRACE'"))
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.Migrace(1, 2, pg.snimek(1, 1).nazev)),
            instance[0].upozorneni.value,
        )
    }

    /** Souběžná otevření poškozené PROD DB: právě jedno odložení, ostatní `Chybi([T])`; nic se neztratí. */
    @Test
    fun soubeznaOtevreniPoskozene() = sCore { adresar ->
        platforma.zapis(cesta(adresar, prod.nazev), deterministickeBajty(8192, 9))
        platforma.zapis(cesta(adresar, "${prod.nazev}-wal"), deterministickeBajty(4096, 10))
        val pred = otiskyAdresare(adresar)
        val o = Otevirac(adresar)
        val r = coroutineScope {
            (1..6).map { async { o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT) } }.awaitAll()
        }
        val poskozena = r.filterIsInstance<OtevreniVysledek.Poskozena>()
        assertEquals(1, poskozena.size, "$r")
        assertTrue(poskozena.single().odlozeniDokonceno)
        val t = poskozena.single().odlozenySoubor
        assertEquals(List(5) { OtevreniVysledek.Chybi(listOf(t), false) }, r.filterIsInstance<OtevreniVysledek.Chybi>())
        assertEquals(setOf(t, "$t-wal"), platforma.vypis(adresar))
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
    }

    /** Souběžné `zavri()` z více korutin během zápisu: idempotentní, bez výjimky, zápis celý nebo vůbec. */
    @Test
    fun soubeznaZavreni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        coroutineScope {
            val zapis = async {
                runCatching {
                    c.zapis.zapis { repeat(500) { udalostQueries.zapsat(it.toLong(), TypUdalosti.MIGRACE, null) } }
                }
            }
            (1..5).map { async { c.zavri() } }.awaitAll()
            val z = zapis.await()
            assertTrue(z.isSuccess || z.exceptionOrNull() is DbZavrenaException, "${z.exceptionOrNull()}")
            assertEquals(
                if (z.isSuccess) 500L else 0L,
                o.ok().driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'MIGRACE'"),
            )
        }
        assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value)
    }

    // --- registr s nezdravou instancí (kap. 3.1, 5.1, 6.4) ---

    private suspend fun instanceVRegistru(adresar: String, prostredi: EetEnvironment = EetEnvironment.PLAYGROUND) =
        RegistrDb.zaznam(platforma.uloziste(adresar).klic + "/" + SouborDb(prostredi).nazev).instance

    /**
     * Nezdravá instance v registru (driver ještě otevřený) + příznak `ZJISTENO` + skutečně poškozená stránka:
     * další `otevri` instanci zavře, kontrola jen pro čtení selže → `Poskozena`, T = bajty souboru po zavření.
     */
    @Test
    fun nezdravaInstanceVRegistruOdlozi() = sCore { adresar ->
        pripravDb(adresar) { t -> repeat(30) { t.trzba() } }
        val root = otevriDb(platforma.tovarna(adresar), parametry()).pouzij {
            it.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'trzba'")!!
        }
        val o = Otevirac(adresar)
        val c = o.ok()
        c.pockejNaKontrolu()
        c.brana.zavri() // nezdravá, ale stále v registru s otevřeným driverem
        assertTrue(instanceVRegistru(adresar) === c)
        Odkladani(platforma.uloziste(adresar).upravy, pg, { 5 }).zapisZjisteno(DuvodPoskozeni.SQLITE_CORRUPT)
        val b = platforma.cti(cesta(adresar, pg.nazev))
        b[((root - 1) * velikostStranky(b)).toInt()] = 0
        platforma.zapis(cesta(adresar, pg.nazev), b)
        val r = assertIs<OtevreniVysledek.Poskozena>(o.otevri())
        assertTrue(r.odlozeniDokonceno)
        assertEquals(null, instanceVRegistru(adresar))
        assertContentEquals(b, platforma.cti(cesta(adresar, r.odlozenySoubor)))
        assertFalse(platforma.existuje(cesta(adresar, pg.priznak.nazev)))
        // další otevření: nová prázdná DB vedle odložené, trvalé OdlozeneDb
        val c2 = o.ok()
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.OdlozeneDb(listOf(r.odlozenySoubor))),
            c2.upozorneni.value,
        )
        assertEquals(0L, c2.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /**
     * Poškození za běhu spouštěčem (a) – výjimka CORRUPT v zápisové transakci: `POSKOZENA`, příznak
     * `ZJISTENO`, registr se vyprázdní (zavření ve scope registru, bz S1), zápis je odmítnut; pak skutečné
     * poškození souboru → další `otevri` odloží.
     */
    @Test
    fun korupceVZapisuAZavreniVRegistru() = sCore { adresar ->
        pripravDb(adresar) { t -> repeat(30) { t.trzba() } }
        val o = Otevirac(adresar)
        val c = o.ok()
        c.pockejNaKontrolu()
        val e = runCatching { c.zapis.zapis { throw SqliteKodException(KodSqlite.CORRUPT) } }.exceptionOrNull()
        assertIs<SqliteKodException>(e)
        assertEquals(ZdraviDb.POSKOZENA, c.zdravi.value)
        assertEquals(
            StavPriznaku.ZJISTENO,
            Odkladani(platforma.uloziste(adresar).upravy, pg, {
                0
            }).nactiPriznak()?.stav,
        )
        assertIs<DbZavrenaException>(
            runCatching {
                c.zapis.zapis { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
            }.exceptionOrNull(),
        )
        cekejNa { instanceVRegistru(adresar) == null }
        assertEquals(null, instanceVRegistru(adresar), "registr se nevyprázdnil")
        assertEquals(ZdraviDb.POSKOZENA, c.zdravi.value, "POSKOZENA zůstane i po zavření")
        // soubor je teď zavřený: skutečně poškodit
        val b = poskodStranku(adresar, pg.nazev, "trzba")
        // příznak z hlášení trvá (otevření výše pro rootpage šlo mimo OtevreniDb)
        assertEquals(
            StavPriznaku.ZJISTENO,
            Odkladani(platforma.uloziste(adresar).upravy, pg, {
                0
            }).nactiPriznak()?.stav,
        )
        val r = assertIs<OtevreniVysledek.Poskozena>(o.otevri())
        assertContentEquals(b, platforma.cti(cesta(adresar, r.odlozenySoubor)))
    }

    // --- příznak end-to-end (kap. 6.3, [Q1 A]) ---

    /** Neplatný příznak (> 256 B, binární, ne-ASCII) na zdravé DB = `ZJISTENO`: kontrola → `Ok` + `PoskozeniNepotvrzeno`, příznak pryč. */
    @Test
    fun neplatnyPriznakNaZdraveDb() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val o = Otevirac(adresar)
        val vadne = listOf(
            ByteArray(257) { 'v'.code.toByte() },
            ByteArray(4096) { 0 },
            "v1;stav=ZJISTENO;cil=1;duvod=KONTROLA;cas=1š".encodeToByteArray(),
            Priznak(
                StavPriznaku.ZJISTENO,
                1,
                1,
                DuvodPoskozeni.KONTROLA,
                1,
            ).text().replace("cas=1", "cas=1234567890123").encodeToByteArray(),
            ByteArray(0),
        )
        for ((i, v) in vadne.withIndex()) {
            platforma.zapis(cesta(adresar, pg.priznak.nazev), v)
            val db = platforma.cti(cesta(adresar, pg.nazev))
            val c = assertIs<OtevreniVysledek.Ok>(o.otevri(), "příznak $i").core
            assertEquals(
                1,
                c.upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.PoskozeniNepotvrzeno>().size,
                "příznak $i",
            )
            assertFalse(platforma.existuje(cesta(adresar, pg.priznak.nazev)), "příznak $i")
            assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"), "příznak $i")
            c.zavri()
            assertTrue(db.isNotEmpty())
        }
        assertTrue(platforma.vypis(adresar).none { ".poskozena-" in it }, "zdravá DB odložena")
    }

    /** Příznak `ZJISTENO`, `.db` chybí → příznak smazán, `Chybi` (PRODUKCE se potichu nezaloží, op S6). */
    @Test
    fun priznakBezDb() = sCore { adresar ->
        platforma.zapis(
            cesta(adresar, prod.priznak.nazev),
            Priznak(StavPriznaku.ZJISTENO, 1, 1, DuvodPoskozeni.KONTROLA, 1).bajty(),
        )
        assertEquals(
            OtevreniVysledek.Chybi(emptyList(), false),
            Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
        )
        assertEquals(emptySet(), platforma.vypis(adresar))
    }

    /** Zbylý `.tmp` příznaku (pád při zápisu) + zdravá DB → `Ok` bez upozornění, nic se neodloží. */
    @Test
    fun zbylyTmpPriznaku() = sCore { adresar ->
        pripravDb(adresar)
        platforma.zapis(
            cesta(adresar, pg.priznakTmp.nazev),
            Priznak(StavPriznaku.ODKLADANI, 1, 1, DuvodPoskozeni.KONTROLA, 1).bajty(),
        )
        val c = Otevirac(adresar).ok()
        assertEquals(emptyList(), c.upozorneni.value)
        assertTrue(platforma.vypis(adresar).none { ".poskozena-" in it })
    }

    /** Příznak `ODKLADANI` s krajními hodnotami (`cas` 12 číslic, `n` = 9999) se dokončí a výpis ho najde. */
    @Test
    fun odkladaniKrajniHodnoty() = sCore { adresar ->
        pripravDb(adresar)
        val db = platforma.cti(cesta(adresar, pg.nazev))
        val prz = Priznak(StavPriznaku.ODKLADANI, SouborDb.MAX_CAS, SouborDb.MAX_N, DuvodPoskozeni.KONTROLA, 1)
        platforma.zapis(cesta(adresar, pg.priznak.nazev), prz.bajty())
        val t = pg.odlozeny(SouborDb.MAX_CAS, SouborDb.MAX_N).nazev
        assertEquals(OtevreniVysledek.Poskozena(t, true), Otevirac(adresar).otevri())
        assertContentEquals(db, platforma.cti(cesta(adresar, t)))
        assertEquals(OtevreniVysledek.Chybi(listOf(t), false), Otevirac(adresar).otevri(zalozeni = Zalozeni.NEZAKLADAT))
    }

    /**
     * Příznak `ODKLADANI`, jehož cíl T už existuje (cizí soubor): nic se nepřepíše ani nesmaže, `.db` zůstane,
     * výsledek `Poskozena(T, false)` opakovaně (fail-closed).
     */
    @Test
    fun odkladaniDoObsazenehoCile() = sCore { adresar ->
        pripravDb(adresar)
        val t = pg.odlozeny(100, 1).nazev
        platforma.zapis(cesta(adresar, t), byteArrayOf(4, 2))
        platforma.zapis(
            cesta(adresar, pg.priznak.nazev),
            Priznak(StavPriznaku.ODKLADANI, 100, 1, DuvodPoskozeni.KONTROLA, 1).bajty(),
        )
        val pred = stav(adresar)
        repeat(2) { assertEquals(OtevreniVysledek.Poskozena(t, false), Otevirac(adresar).otevri()) }
        assertEquals(pred, stav(adresar))
    }

    /** Eskalace [Q1 A]: přesně 30 dní → `opakovane`, 30 dní + 1 s → ne; audit nese `opakovane=1`. */
    @Test
    fun opakovaneNepotvrzeniHranice() = sCore { adresar ->
        pripravDb(adresar)
        val o = Otevirac(adresar)
        val zjisteno = Priznak(StavPriznaku.ZJISTENO, 1, 1, DuvodPoskozeni.SQLITE_CORRUPT, 1).bajty()
        fun nepotvrzeno(c: cz.ok3nko.pokladna.core.PokladnaCore) =
            c.upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.PoskozeniNepotvrzeno>().single()
        for ((posun, opakovane) in listOf(0L to false, 30L * 86_400 to true, 30L * 86_400 + 1 to false, 1L to true)) {
            o.hodiny.posun(posun)
            platforma.zapis(cesta(adresar, pg.priznak.nazev), zjisteno)
            val c = o.ok()
            assertEquals(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(opakovane), nepotvrzeno(c), "posun $posun")
            assertEquals(
                if (opakovane) "opakovane=1" else null,
                c.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsOne().detail,
                "posun $posun",
            )
            c.zavri()
        }
    }

    /** Tester 5: hodiny posunuté zpět – událost „v budoucnosti“ se počítá do okna (fail-safe), i daleko zpět. */
    @Test
    fun opakovaneNepotvrzeniHodinyZpet() = sCore { adresar ->
        pripravDb(adresar)
        val o = Otevirac(adresar)
        val zjisteno = Priznak(StavPriznaku.ZJISTENO, 1, 1, DuvodPoskozeni.SQLITE_CORRUPT, 1).bajty()
        platforma.zapis(cesta(adresar, pg.priznak.nazev), zjisteno)
        o.ok().zavri()
        o.hodiny.posun(-100L * 86_400)
        platforma.zapis(cesta(adresar, pg.priznak.nazev), zjisteno)
        val c = o.ok()
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(true)),
            c.upozorneni.value,
        )
        assertTrue(c.upozorneni.value.single().trvale)
    }

    /**
     * Op nový 1: příznak `ZJISTENO` + kontrola jen pro čtení selže přechodnou I/O (READONLY_ROLLBACK, IOERR)
     * → `ChybaIo(cekaPriznak = true)`, příznak i `.db` beze změny; bez příznaku `cekaPriznak = false`;
     * po odeznění poruchy `Ok` + `PoskozeniNepotvrzeno`. Výpis bez citlivých dat.
     */
    @Test
    fun chybaIoSCekajicimPriznakem() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val db = platforma.cti(cesta(adresar, pg.nazev))
        val zjisteno = Priznak(StavPriznaku.ZJISTENO, 1, 1, DuvodPoskozeni.SQLITE_CORRUPT, 1).bajty()
        platforma.zapis(cesta(adresar, pg.priznak.nazev), zjisteno)
        var chyba: Int? = 776
        val o = Otevirac(adresar, cteni = { c -> { n -> chyba?.let { throw SqliteKodException(it) } ?: c(n) } })
        for (k in listOf(776, 10, 266)) {
            chyba = k
            val r = assertIs<OtevreniVysledek.ChybaIo>(o.otevri(), "kód $k")
            assertEquals(OtevreniVysledek.ChybaIo(k and 0xFF, cekaPriznak = true), r, "kód $k")
            assertEquals("ChybaIo(kod=${k and 0xFF}, cekaPriznak=true)", r.toString())
            assertContentEquals(zjisteno, platforma.cti(cesta(adresar, pg.priznak.nazev)), "kód $k")
            assertContentEquals(db, platforma.cti(cesta(adresar, pg.nazev)), "kód $k")
        }
        chyba = null
        val c = o.ok()
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(false)),
            c.upozorneni.value,
        )
        assertFalse(platforma.existuje(cesta(adresar, pg.priznak.nazev)))
        c.zavri()
        // bez příznaku: stejná porucha čtení (tady I/O adresáře) nenastaví cekaPriznak
        RegistrDb.vycistiProTesty()
        val bez = Otevirac(adresar, upravy = { PoruchoveUpravyVse(it, 1) })
        val r = assertIs<OtevreniVysledek.ChybaIo>(bez.otevri())
        assertFalse(r.cekaPriznak)
    }

    // --- Android onCorruption při otevírání (simulace továrnou, kap. 6.4, op S5 / N7 2. kola) ---

    private class KorupcniTovarna(private val d: DriverFactory, private val kolikrat: Int) : DriverFactory by d {
        var volano = 0
        override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver {
            val drv = d.otevri(soubor, sprava, priPoskozeni)
            if (volano++ < kolikrat) priPoskozeni()
            return drv
        }
    }

    /** `onCorruption` + úspěšné znovuotevření: zavřít, příznak, kontrola jen pro čtení → `Ok` + `PoskozeniNepotvrzeno`. */
    @Test
    fun onCorruptionJednouJeNepotvrzeno() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        var tovarna: KorupcniTovarna? = null
        val o = Otevirac(adresar, tovarna = { d -> KorupcniTovarna(d, 1).also { tovarna = it } })
        val c = o.ok()
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(false)),
            c.upozorneni.value,
        )
        assertEquals(2, tovarna!!.volano)
        assertTrue(platforma.vypis(adresar).none { ".poskozena" in it })
    }

    /** Druhé `onCorruption` v témže otevření → rovnou odložit; bajty `.db` zachované. */
    @Test
    fun onCorruptionDvakratOdlozi() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val pred = otiskyAdresare(adresar)
        val db = platforma.cti(cesta(adresar, pg.nazev))
        val o = Otevirac(adresar, tovarna = { d -> KorupcniTovarna(d, 2) })
        val r = assertIs<OtevreniVysledek.Poskozena>(o.otevri())
        assertTrue(r.odlozeniDokonceno)
        if (platforma.frameworkoveTabulky.isEmpty()) {
            assertContentEquals(
                db,
                platforma.cti(cesta(adresar, r.odlozenySoubor)),
            )
        }
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
        assertFalse(platforma.existuje(cesta(adresar, pg.priznak.nazev)))
    }

    // --- quick_check (kap. 3.4) ---

    /** `VZDY_SYNCHRONNE` + poškozená stránka: `Poskozena` před `Ok`; bajty zachované. */
    @Test
    fun synchronniKontrolaOdlozi() = sCore { adresar ->
        pripravDb(adresar) { t -> repeat(30) { t.trzba() } }
        val b = poskodStranku(adresar, pg.nazev, "trzba")
        val r = assertIs<OtevreniVysledek.Poskozena>(Otevirac(adresar).otevri(kontrola = KontrolaDb.VZDY_SYNCHRONNE))
        assertTrue(r.odlozeniDokonceno)
        assertContentEquals(b, platforma.cti(cesta(adresar, r.odlozenySoubor)))
    }

    /** `PODLE_PRAVIDEL` + poškozená stránka: `Ok`, kontrola na pozadí → `POSKOZENA`, registr prázdný, další `otevri` odloží. */
    @Test
    fun kontrolaNaPozadiPoskozeniPredOtevrenim() = sCore { adresar ->
        pripravDb(adresar) { t -> repeat(30) { t.trzba() } }
        val b = poskodStranku(adresar, pg.nazev, "trzba")
        val o = Otevirac(adresar)
        val c = o.ok()
        c.pockejNaKontrolu()
        assertEquals(ZdraviDb.POSKOZENA, c.zdravi.value)
        cekejNa { instanceVRegistru(adresar) == null }
        assertEquals(null, instanceVRegistru(adresar))
        val r = assertIs<OtevreniVysledek.Poskozena>(o.otevri())
        assertContentEquals(b, platforma.cti(cesta(adresar, r.odlozenySoubor)))
    }
}
