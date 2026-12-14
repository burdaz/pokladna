package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodNecitelnosti
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.zarizeni.CteniZ
import cz.ok3nko.pokladna.core.zarizeni.CteniZarizeni
import cz.ok3nko.pokladna.core.zarizeni.ObjektDdl
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * Doplňkové případy zpevněného čtení odložené DB (docs/24 kap. 5.3, 0.5; tester): virtuální tabulka,
 * generovaný sloupec, chybějící trigger, `user_version` záporná, podvržené odpovědi (db_info, schéma),
 * odkazy a adresáře u pomocných souborů, hranice velikosti, výjimky, skutečné přerušení dlouhého dotazu,
 * soubory vzniklé čtením, `immutable=1` v cestě se zvláštními znaky a přes odkaz na adresář.
 */
class CteniZarizeniDoplnekTest {
    private val prod = SouborDb(PROD)

    private fun odlozKopii(adresar: String, cas: Long, blok: (TestDb) -> Unit = {}): NazevSouboru.Odlozeny {
        val zdroj = cesta(adresar, "zdroj-$cas")
        platforma.mkdir(zdroj)
        val t = prod.odlozeny(cas, 1)
        pripravDb(zdroj, PROD, blok = blok)
        platforma.zapis(cesta(adresar, t.nazev), platforma.cti(cesta(zdroj, prod.nazev)))
        return t
    }

    private fun allowlist(d: SqlDriver): Set<ObjektDdl> = d.executeQuery(
        null,
        "SELECT type, name, tbl_name, sql FROM sqlite_master WHERE tbl_name IN " +
            "('db_info', 'pokladna', 'ciselna_rada', 'cislo_dokladu', 'trzba')",
        { c ->
            val v = mutableSetOf<ObjektDdl>()
            while (c.next().value) v += ObjektDdl.z(c.getString(0), c.getString(1), c.getString(2), c.getString(3))
            QueryResult.Value(v)
        },
        0,
    ).value

    private fun allowlistVzoru(adresar: String): Set<ObjektDdl> {
        val a = cesta(adresar, "vzor")
        if (!platforma.existuje(a)) platforma.mkdir(a)
        var v = emptySet<ObjektDdl>()
        pripravDb(a, PROD) { v = allowlist(it.d) }
        return v
    }

    private fun cteni(
        adresar: String,
        u: UlozisteDb = platforma.uloziste(adresar),
        allow: Set<ObjektDdl> = allowlistVzoru(adresar),
    ) = CteniZarizeni(u, prod, allow, PokladnaDb.Schema.version)

    /** Úložiště, které počítá zpevněná otevření a zaznamená `immutable`. */
    private class Sledovane(val u: UlozisteDb) {
        var otevreni = 0
        val immutable = mutableListOf<Boolean>()
        val uloziste: UlozisteDb =
            UlozisteDbImpl(u.klic, u.tovarna, u.upravy, u::otevriJenProCteni, u.jeIos) { n, i, r ->
                otevreni++
                immutable += i
                u.otevriNeduveryhodnou(n, i, r)
            }
    }

    private fun sFalesnymSpojenim(adresar: String, spojeni: () -> CteciSpojeni): UlozisteDb {
        val u = platforma.uloziste(adresar)
        return UlozisteDbImpl(u.klic, u.tovarna, u.upravy, u::otevriJenProCteni, u.jeIos) { _, _, _ -> spojeni() }
    }

    private fun odpovedi(f: (String) -> List<List<String?>>) = object : CteciSpojeni {
        override fun dotaz(sql: String) = f(sql)
        override fun close() = Unit
    }

    // --- schéma ---

    /** Virtuální tabulka (FTS4) a generovaný sloupec místo/v čtené tabulce → `NEZNAME_SCHEMA`. */
    @Test
    fun virtualniTabulkaAGenerovanySloupec() = sCore { adresar ->
        val c = cteni(adresar)
        val virt = odlozKopii(adresar, 300) { db ->
            db.sql("ALTER TABLE pokladna RENAME TO pokladna_puvodni")
            db.sql("CREATE VIRTUAL TABLE pokladna USING fts4(cislo_zarizeni)")
        }
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA), c.precti(virt, PROD, 2_000))
        val gen = odlozKopii(adresar, 301) { db ->
            db.sql("ALTER TABLE pokladna ADD COLUMN g INTEGER GENERATED ALWAYS AS (cislo_zarizeni + 1) VIRTUAL")
        }
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA), c.precti(gen, PROD, 2_000))
        // view jménem čtené tabulky, která sama zůstala pod jiným jménem a s jiným tbl_name
        val view = odlozKopii(adresar, 302) { db ->
            db.provoz(z = 3)
            db.sql("ALTER TABLE ciselna_rada RENAME TO rada_x")
            db.sql("CREATE VIEW ciselna_rada AS SELECT 2027 AS rok, 9 AS zarizeni, 1 AS posledni")
        }
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA), c.precti(view, PROD, 2_000))
    }

    /** Chybějící trigger čtení nevadí (čtení nic nespouští, docs/24 kap. 0.5); záporná `user_version` vadí. */
    @Test
    fun chybejiciTriggerAZapornaVerze() = sCore { adresar ->
        val c = cteni(adresar)
        val bezTriggeru = odlozKopii(adresar, 310) { db ->
            db.provoz(z = 5)
            db.sql("DROP TRIGGER rada_nemazat")
        }
        val p = assertIs<CteniZ.Precteno>(c.precti(bezTriggeru, PROD, 2_000))
        assertEquals(setOf(5), p.zPokladna)
        assertFalse(p.neverohodne)
        val zaporna = odlozKopii(adresar, 311) { db -> db.sql("PRAGMA user_version = -1") }
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA), c.precti(zaporna, PROD, 2_000))
    }

    /** Odložená DB bez konfigurace: čitelná, bez Z a bez nevěrohodnosti. */
    @Test
    fun prazdnaOdlozena() = sCore { adresar ->
        val t = odlozKopii(adresar, 320)
        val p = assertIs<CteniZ.Precteno>(cteni(adresar).precti(t, PROD, 2_000))
        assertEquals(emptySet(), p.zPokladna)
        assertEquals(emptySet(), p.rady)
        assertFalse(p.neverohodne)
        assertEquals(emptyList(), p.nalezy(2027))
    }

    /** Podvržené odpovědi: `db_info` bez řádku / 2 řádky / NULL, chybějící tabulka, strop schématu, divná `user_version`. */
    @Test
    fun podvrzeneOdpovedi() = sCore { adresar ->
        val t = prod.odlozeny(9, 1)
        platforma.zapis(cesta(adresar, t.nazev), ByteArray(4096))
        val allow = allowlistVzoru(adresar)
        val schema = allow.map { listOf(it.typ, it.nazev, it.tabulka, it.sql, "0") }
        fun precti(
            uv: List<List<String?>> = listOf(listOf("${PokladnaDb.Schema.version}")),
            sch: List<List<String?>> = schema,
            dbInfo: List<List<String?>> = listOf(listOf("PRODUKCE")),
            pokladna: List<List<String?>> = emptyList(),
            rady: List<List<String?>> = emptyList(),
            trzby: List<List<String?>> = emptyList(),
        ): CteniZ = cteni(
            adresar,
            sFalesnymSpojenim(adresar) {
                odpovedi { sql ->
                    when {
                        sql.startsWith("PRAGMA user_version") -> uv
                        "sqlite_master" in sql -> sch
                        "FROM db_info" in sql -> dbInfo
                        "FROM pokladna" in sql -> pokladna
                        "FROM ciselna_rada" in sql -> rady
                        "FROM cislo_dokladu" in sql -> emptyList()
                        "FROM trzba" in sql -> trzby
                        else -> error(sql)
                    }
                }
            },
            allow,
        ).precti(t, PROD, 2_000)
        val jine = CteniZ.Necitelne(DuvodNecitelnosti.JINE_PROSTREDI)
        val nezname = CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA)
        assertEquals(jine, precti(dbInfo = emptyList()))
        assertEquals(jine, precti(dbInfo = listOf(listOf("PRODUKCE"), listOf("PRODUKCE"))))
        assertEquals(jine, precti(dbInfo = listOf(listOf(null))))
        assertEquals(jine, precti(dbInfo = listOf(listOf("PRODUKCE", "x"))))
        assertEquals(jine, precti(dbInfo = listOf(listOf(EetEnvironment.PLAYGROUND.kodDb))))
        // chybějící čtená tabulka, strop 64 řádků schématu, řádek se 3 sloupci, cizí objekt
        assertEquals(nezname, precti(sch = schema.filterNot { it[0] == "table" && it[1] == "cislo_dokladu" }))
        assertEquals(nezname, precti(sch = (schema + List(64) { schema.first() }).take(64)))
        assertEquals(nezname, precti(sch = schema + listOf(listOf("index", "x", "trzba"))))
        assertEquals(
            nezname,
            precti(
                sch =
                schema + listOf(listOf("index", "x", "trzba", "CREATE INDEX x ON trzba (id)")),
            ),
        )
        // tabulka se správným jménem, ale jiným tbl_name (podvržený sqlite_master)
        assertEquals(
            nezname,
            precti(
                sch = schema.map {
                    if (it[0] == "table" &&
                        it[1] == "pokladna"
                    ) {
                        listOf("table", "pokladna", "jina", it[3])
                    } else {
                        it
                    }
                },
            ),
        )
        // user_version: text, prázdná odpověď, NULL, vyšší
        for (uv in listOf(
            listOf(listOf<String?>("abc")),
            emptyList(),
            listOf(listOf<String?>(null)),
            listOf(listOf<String?>("2")),
        )) {
            assertEquals(nezname, precti(uv = uv), "$uv")
        }
        // NULL v řadách a v pokladně, Z = 0 v porad_cis, krátké porad_cis → nevěrohodné; věrohodné zůstanou
        val p = assertIs<CteniZ.Precteno>(
            precti(
                pokladna = listOf(listOf(null)),
                rady = listOf(listOf(null, "1"), listOf("2027", null), listOf("2027", "3", "x"), listOf("2027", "3")),
                trzby = listOf(listOf("270"), listOf("27"), listOf(null), listOf("289")),
            ),
        )
        assertTrue(p.neverohodne)
        assertTrue(p.radyNeverohodne)
        assertEquals(emptySet(), p.zPokladna)
        assertEquals(setOf(2027 to 3, 2028 to 9), p.rady)
        // prázdné výsledky: věrohodné, nic nevylučují
        val prazdne = assertIs<CteniZ.Precteno>(precti())
        assertFalse(prazdne.neverohodne)
        assertEquals(emptyList(), prazdne.nalezy(2027))
    }

    // --- soubory: odkazy, adresáře, velikost ---

    /** `T-wal`, `T-shm`, `T-journal` jako symbolický odkaz nebo adresář → `NENI_SOUBOR` bez otevření. */
    @Test
    fun pomocneSouboryNeregularni() = sCore { adresar ->
        val cil = cesta(adresar, "cil")
        platforma.zapis(cil, ByteArray(10))
        var cas = 400L
        for (pripona in listOf("-wal", "-shm", "-journal")) {
            for (druh in listOf("odkaz", "adresar")) {
                val t = odlozKopii(adresar, cas++) { db -> db.provoz() }
                val pomocny = cesta(adresar, t.nazev + pripona)
                if (druh == "odkaz") platforma.symlink(pomocny, cil) else platforma.mkdir(pomocny)
                val s = Sledovane(platforma.uloziste(adresar))
                assertEquals(
                    CteniZ.Necitelne(DuvodNecitelnosti.NENI_SOUBOR),
                    cteni(adresar, s.uloziste).precti(t, PROD, 2_000),
                    "$pripona $druh",
                )
                assertEquals(0, s.otevreni, "$pripona $druh: neotevírat")
            }
        }
        // odkaz na neexistující cíl jako hlavní soubor
        val visici = prod.odlozeny(499, 1)
        platforma.symlink(cesta(adresar, visici.nazev), cesta(adresar, "neexistuje"))
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.NENI_SOUBOR), cteni(adresar).precti(visici, PROD, 2_000))
    }

    /** Hranice 512 MiB počítá `.db` + `-wal`: přesně limit se otevře, o bajt víc ne; `-shm` se nepočítá. */
    @Test
    fun hraniceVelikosti() = sCore { adresar ->
        val t = odlozKopii(adresar, 500) { db -> db.provoz() }
        val max = CteniZarizeni.MAX_VELIKOST
        fun s(db: Long, wal: Long?, shm: Long?): Sledovane = Sledovane(
            platforma.uloziste(adresar) { d ->
                object : UpravySouboruDb by d {
                    override fun velikostRegularniho(n: NazevSouboru): Long? = when (n.nazev) {
                        t.nazev -> db
                        t.nazev + "-wal" -> wal
                        t.nazev + "-shm" -> shm
                        else -> d.velikostRegularniho(n)
                    }
                }
            },
        )
        fun duvod(sl: Sledovane) = (cteni(adresar, sl.uloziste).precti(t, PROD, 2_000) as? CteniZ.Necitelne)?.duvod
        val presne = s(max, null, null)
        assertTrue(duvod(presne) != DuvodNecitelnosti.PRILIS_VELKY)
        assertEquals(1, presne.otevreni)
        val sWal = s(max - 10, 10, max) // součet = limit; velký -shm se nepočítá
        assertTrue(duvod(sWal) != DuvodNecitelnosti.PRILIS_VELKY)
        assertEquals(1, sWal.otevreni)
        val navic = s(max - 10, 11, null)
        assertEquals(DuvodNecitelnosti.PRILIS_VELKY, duvod(navic))
        assertEquals(0, navic.otevreni)
        val samWal = s(1, max, null)
        assertEquals(DuvodNecitelnosti.PRILIS_VELKY, duvod(samWal))
        // -wal s daty → bez immutable; -wal 0 B a bez -journal → immutable
        assertEquals(listOf(false), sWal.immutable)
        assertEquals(listOf(true), presne.immutable)
    }

    /** Chyba `lstat` → `CHYBA_CTENI` bez otevření. */
    @Test
    fun chybaLstat() = sCore { adresar ->
        val t = odlozKopii(adresar, 510) { db -> db.provoz() }
        val s = Sledovane(
            platforma.uloziste(adresar) { d ->
                object : UpravySouboruDb by d {
                    override fun velikostRegularniho(n: NazevSouboru): Long? = if (n.nazev ==
                        t.nazev + "-shm"
                    ) {
                        throw ChybaSouboruException(13, ChybaSouboruException.POSIX, true)
                    } else {
                        d.velikostRegularniho(n)
                    }
                }
            },
        )
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.CHYBA_CTENI), cteni(adresar, s.uloziste).precti(t, PROD, 2_000))
        assertEquals(0, s.otevreni)
    }

    // --- výjimky ze spojení ---

    /** Zrušení se propaguje; jiná výjimka → `CHYBA_CTENI`; časový limit už při otevření → `CASOVY_LIMIT`. */
    @Test
    fun vyjimkySpojeni() = sCore { adresar ->
        val t = odlozKopii(adresar, 520) { db -> db.provoz() }
        val allow = allowlistVzoru(adresar)
        var zavreno = 0
        fun hazejici(e: Exception) = object : CteciSpojeni {
            override fun dotaz(sql: String): List<List<String?>> = throw e
            override fun close() {
                zavreno++
            }
        }
        assertFailsWith<CancellationException> {
            cteni(
                adresar,
                sFalesnymSpojenim(adresar) {
                    hazejici(CancellationException("zrušeno"))
                },
                allow,
            ).precti(t, PROD, 2_000)
        }
        assertEquals(
            CteniZ.Necitelne(DuvodNecitelnosti.CHYBA_CTENI),
            cteni(
                adresar,
                sFalesnymSpojenim(adresar) {
                    hazejici(IllegalStateException("x"))
                },
                allow,
            ).precti(t, PROD, 2_000),
        )
        assertEquals(
            CteniZ.Necitelne(DuvodNecitelnosti.CASOVY_LIMIT),
            cteni(
                adresar,
                sFalesnymSpojenim(adresar) {
                    hazejici(CasovyLimitCteniException())
                },
                allow,
            ).precti(t, PROD, 2_000),
        )
        assertEquals(3, zavreno, "spojení se zavře i po výjimce")
        assertEquals(
            CteniZ.Necitelne(DuvodNecitelnosti.CASOVY_LIMIT),
            cteni(
                adresar,
                sFalesnymSpojenim(adresar) {
                    throw CasovyLimitCteniException()
                },
                allow,
            ).precti(t, PROD, 2_000),
        )
        assertEquals(
            CteniZ.Necitelne(DuvodNecitelnosti.CHYBA_CTENI),
            cteni(
                adresar,
                sFalesnymSpojenim(adresar) {
                    throw IllegalStateException("otevření")
                },
                allow,
            ).precti(t, PROD, 2_000),
        )
    }

    /**
     * Skutečné přerušení běžícího dotazu po rozpočtu (JVM `Statement.cancel`, Android `CancellationSignal`,
     * iOS `progress_handler`): dlouhý dotaz skončí `CasovyLimitCteniException` zhruba v rozpočtu, další dotaz
     * hned. Dotaz je omezený (≈ 10⁸ kroků), takže bez přerušení doběhne a test selže, ne zamrzne.
     */
    @Test
    fun preruseniDlouhehoDotazu() = sCore { adresar ->
        val t = odlozKopii(adresar, 530) { db -> db.provoz() }
        // iOS bez immutable nad WAL DB bez -wal neotevře (CANTOPEN, docs/24 nález 15)
        for (immutable in if (platforma.uloziste(adresar).jeIos) listOf(true) else listOf(true, false)) {
            platforma.uloziste(adresar).otevriNeduveryhodnou(t, immutable, 300).use { c ->
                val z = TimeSource.Monotonic.markNow()
                assertFailsWith<CasovyLimitCteniException>("immutable=$immutable") {
                    c.dotaz(
                        "WITH RECURSIVE r(x) AS (SELECT 1 UNION ALL SELECT x + 1 FROM r WHERE x < 100000000) SELECT count(*) FROM r",
                    )
                }
                val trvalo = z.elapsedNow().inWholeMilliseconds
                println("PreruseniDotazu ${platforma.nazev} immutable=$immutable: $trvalo ms")
                assertTrue(trvalo < 5_000, "přerušení trvalo $trvalo ms")
                assertFailsWith<CasovyLimitCteniException> { c.dotaz("SELECT 1") }
            }
        }
    }

    /** Rozpočet běží od otevření, ne od dotazu: po vyčerpání selže i triviální dotaz. */
    @Test
    fun rozpocetOdOtevreni() = sCore { adresar ->
        val t = odlozKopii(adresar, 540) { db -> db.provoz() }
        platforma.uloziste(adresar).otevriNeduveryhodnou(t, true, 200).use { c ->
            assertEquals(listOf(listOf<String?>("1")), c.dotaz("SELECT 1"))
            val z = TimeSource.Monotonic.markNow()
            while (z.elapsedNow().inWholeMilliseconds < 300) Unit
            assertFailsWith<CasovyLimitCteniException> { c.dotaz("SELECT 1") }
        }
    }

    // --- soubory vzniklé čtením, immutable ---

    /**
     * Čtení bez `-wal`: bajty `.db` beze změny; JVM a iOS (`immutable=1`) nezaloží nic, Android (bez
     * `immutable`) založí `T-wal` (0 B) a `T-shm` (docs/24 kap. 5.3). `-wal` 0 B zůstane 0 B.
     */
    @Test
    fun souboryVznikleCtenim() = sCore { adresar ->
        val t = odlozKopii(adresar, 600) { db -> db.provoz(z = 6) }
        val db = cesta(adresar, t.nazev)
        val pred = sha(platforma.cti(db))
        val u = platforma.uloziste(adresar)
        val c = cteni(adresar, u)
        assertEquals(setOf(6), assertIs<CteniZ.Precteno>(c.precti(t, PROD, 2_000)).zPokladna)
        assertEquals(pred, sha(platforma.cti(db)), "bajty .db se nesmí změnit")
        val nove = platforma.vypis(adresar).filter { it.startsWith(t.nazev + "-") }.toSet()
        println("SouboryPoCteni ${platforma.nazev}: $nove")
        if (platforma.nazev.startsWith("Android")) {
            assertTrue(t.nazev + "-wal" in nove, "$nove")
            assertEquals(0, platforma.cti("$db-wal").size)
        } else {
            assertEquals(emptySet(), nove, "immutable=1 nesmí založit -wal ani -shm")
        }
        // -wal 0 B: zůstane 0 B, .db beze změny
        if (!platforma.vypis(adresar).contains(t.nazev + "-wal")) platforma.zapis("$db-wal", ByteArray(0))
        assertIs<CteniZ.Precteno>(c.precti(t, PROD, 2_000))
        assertEquals(0, platforma.cti("$db-wal").size)
        assertEquals(pred, sha(platforma.cti(db)))
    }

    /** URI `immutable=1` v cestě se zvláštními znaky (mezera jako v `Application Support`, `#`, `%`, `?`, diakritika). */
    @Test
    fun immutableVCesteSeZvlastnimiZnaky() = sCore { adresar ->
        val a = cesta(adresar, "Application Support #1 %20 ř")
        platforma.mkdir(a)
        val t = odlozKopii(a, 700) { db -> db.provoz(z = 8) }
        val s = Sledovane(platforma.uloziste(a))
        val p = assertIs<CteniZ.Precteno>(cteni(a, s.uloziste).precti(t, PROD, 2_000))
        assertEquals(setOf(8), p.zPokladna)
        assertEquals(listOf(true), s.immutable)
        assertEquals(
            "file:/a%20b/c%3Fd%23e%25f%26g%3Dh/%C5%99.db?immutable=1",
            uriImmutable("/a b/c?d#e%f&g=h/ř.db"),
        )
        assertEquals("file:/A-z_0.9~/x?immutable=1", uriImmutable("/A-z_0.9~/x"))
    }

    /** Odkaz v cestě k adresáři (macOS/iOS `/var` → `/private/var`) čtení nebrání; koncový odkaz ano. */
    @Test
    fun odkazNaAdresarVCeste() = sCore { adresar ->
        val skutecny = cesta(adresar, "skutecny")
        platforma.mkdir(skutecny)
        val t = odlozKopii(skutecny, 800) { db -> db.provoz(z = 2) }
        val odkaz = cesta(adresar, "odkaz")
        platforma.symlink(odkaz, skutecny)
        val p = assertIs<CteniZ.Precteno>(cteni(odkaz).precti(t, PROD, 2_000))
        assertEquals(setOf(2), p.zPokladna)
    }
}
