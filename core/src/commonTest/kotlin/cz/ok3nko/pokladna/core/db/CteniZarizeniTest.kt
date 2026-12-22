package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodNecitelnosti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.zarizeni.CteniZ
import cz.ok3nko.pokladna.core.zarizeni.CteniZarizeni
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Zpevněné čtení odložených DB a volba Z (docs/24 kap. 5, 10 `CteniZarizeniTest`) – JVM, iOS, Android. */
class CteniZarizeniTest {
    private val prod = SouborDb(PROD)

    /** Připraví DB v podadresáři a zkopíruje její `.db` jako odložený soubor PRODUKCE. */
    private fun odlozKopii(
        adresar: String,
        cas: Long,
        prostredi: EetEnvironment = PROD,
        blok: (TestDb) -> Unit = {},
    ): NazevSouboru.Odlozeny {
        val zdroj = cesta(adresar, "zdroj-$cas")
        platforma.mkdir(zdroj)
        val t = prod.odlozeny(cas, 1)
        pripravDb(zdroj, prostredi, blok = blok)
        platforma.zapis(cesta(adresar, t.nazev), platforma.cti(cesta(zdroj, SouborDb(prostredi).nazev)))
        return t
    }

    /** Schéma čtených tabulek vzorové DB (verze kódu) pro podvržené odpovědi. */
    private fun schemaVzoru(adresar: String): List<List<String?>> {
        val a = cesta(adresar, "vzor")
        platforma.mkdir(a)
        var v = emptyList<List<String?>>()
        pripravDb(a, PROD) { v = it.d.schemaCtenychTabulek() }
        return v
    }

    private fun cteni(adresar: String, u: UlozisteDb = platforma.uloziste(adresar)) = CteniZarizeni(u, prod)

    /** Úložiště s podvrženým zpevněným spojením (nevěrohodná data, která omezení schématu nepustí). */
    private fun sFalesnymSpojenim(adresar: String, odpovedi: (String) -> List<List<String?>>): UlozisteDb {
        val u = platforma.uloziste(adresar)
        return UlozisteDbImpl(u.klic, u.tovarna, u.upravy, u::otevriJenProCteni, u.jeIos) { _, _, _ ->
            object : CteciSpojeni {
                override fun dotaz(sql: String) = odpovedi(sql)
                override fun close() = Unit
            }
        }
    }

    /** Čitelná odložená DB: Z z `pokladna`, `ciselna_rada`, `cislo_dokladu` i `trzba`; `.db` beze změny. */
    @Test
    fun citelnaOdlozenaAVolba() = sCore { adresar ->
        val t = odlozKopii(adresar, 1_700_000_000) { db ->
            db.provoz(z = 3, trzeb = 2)
            db.rada(STARSI, 4)
            db.cislo(rok = STARSI, z = 5)
        }
        val pred = sha(platforma.cti(cesta(adresar, t.nazev)))
        val o = Otevirac(adresar)
        val c = o.prod()
        assertEquals(0, o.neduveryhodnych, "otevri nesmí odložené DB otevřít (bz S3)")
        val r = c.rozhodnutiZarizeni.value!!
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertEquals(1, o.neduveryhodnych)
        assertTrue(v.uplne, "${v.neuplnost}")
        assertTrue(VyloucenaZ(3, null, ZdrojZ.ODLOZENA_POKLADNA, true) in v.vyloucena)
        assertTrue(VyloucenaZ(3, ROK, ZdrojZ.ODLOZENA_RADA, true) in v.vyloucena)
        assertTrue(VyloucenaZ(4, STARSI, ZdrojZ.ODLOZENA_RADA, false) in v.vyloucena)
        assertTrue(VyloucenaZ(5, STARSI, ZdrojZ.ODLOZENA_RADA, false) in v.vyloucena)
        assertEquals(listOf(1, 2, 6, 7, 8, 9), v.volnaZ)
        assertEquals(pred, sha(platforma.cti(cesta(adresar, t.nazev))), "bajty .db se nesmí změnit")
        // nově založené -wal/-shm (Android) jen prázdné
        platforma.vypis(adresar).filter { it.startsWith(t.nazev + "-") }.forEach {
            if (it.endsWith("-wal")) assertEquals(0, platforma.cti(cesta(adresar, it)).size, it)
        }
        assertEquals(ZdraviDb.OK, c.zdravi.value)
    }

    /** `T-wal` s rámcem → běžné čtení vidí data z WAL; existující `-wal` se nemění (op V3). */
    @Test
    fun walSRamcem() = sCore { adresar ->
        val zdroj = cesta(adresar, "zdroj-wal")
        val kopie = cesta(adresar, "kopie-wal")
        platforma.mkdir(zdroj)
        platforma.mkdir(kopie)
        val p = parametry(PROD)
        pripravDb(zdroj, PROD) { db -> db.provoz(z = 6) }
        // změna Z jen s auditem těsně před ní (pokladna_z_audit, docs/25 kap. 2.5)
        val nazev = kopieSWalem(
            zdroj,
            kopie,
            p,
            "UPDATE pokladna SET cislo_zarizeni = 7, zmeneno = 0",
            "INSERT INTO udalost (cas, typ, detail) VALUES (0, 'ZMENA_POKLADNY', 'zmena;z=6->7')",
        )
        val t = prod.odlozeny(1_700_000_001, 1)
        platforma.zapis(cesta(adresar, t.nazev), platforma.cti(cesta(kopie, nazev)))
        platforma.zapis(cesta(adresar, t.nazev + "-wal"), platforma.cti(cesta(kopie, "$nazev-wal")))
        val wal = cesta(adresar, t.nazev + "-wal")
        val predDb = sha(platforma.cti(cesta(adresar, t.nazev)))
        val predWal = sha(platforma.cti(wal))
        var immutable: Boolean? = null
        val u = platforma.uloziste(adresar)
        val sledovane = UlozisteDbImpl(u.klic, u.tovarna, u.upravy, u::otevriJenProCteni, u.jeIos) { n, i, r ->
            immutable = i
            u.otevriNeduveryhodnou(n, i, r)
        }
        val v = assertIs<CteniZ.Precteno>(cteni(adresar, sledovane).precti(t, PROD, 2_000))
        assertEquals(false, immutable)
        assertEquals(setOf(7), v.zPokladna, "data z WAL")
        assertTrue(ROK to 6 in v.rady)
        assertEquals(predDb, sha(platforma.cti(cesta(adresar, t.nazev))))
        assertEquals(predWal, sha(platforma.cti(wal)))
    }

    /** Hranice `immutable=1` (op N-N6, bz N-c): bez `-wal` nebo s 0 B ano; s rámci nebo s `-journal` ne. */
    @Test
    fun hraniceImmutable() = sCore { adresar ->
        val t = odlozKopii(adresar, 1_700_000_002) { db -> db.provoz(z = 2) }
        val zaznam = mutableListOf<Boolean>()
        val u = platforma.uloziste(adresar)
        val sledovane = UlozisteDbImpl(u.klic, u.tovarna, u.upravy, u::otevriJenProCteni, u.jeIos) { n, i, r ->
            zaznam += i
            u.otevriNeduveryhodnou(n, i, r)
        }
        val c = cteni(adresar, sledovane)
        // bez -wal: iOS čte přes immutable=1 (jinak by CANTOPEN), JVM/Android běžně
        assertEquals(setOf(2), assertIs<CteniZ.Precteno>(c.precti(t, PROD, 2_000)).zPokladna)
        // -wal 0 B
        val wal = cesta(adresar, t.nazev + "-wal")
        if (!platforma.existuje(wal)) platforma.zapis(wal, ByteArray(0))
        assertEquals(0, platforma.cti(wal).size)
        assertIs<CteniZ.Precteno>(c.precti(t, PROD, 2_000))
        // -journal → bez immutable (horký žurnál by immutable potichu ignoroval)
        platforma.zapis(cesta(adresar, t.nazev + "-journal"), ByteArray(512))
        c.precti(t, PROD, 2_000)
        assertEquals(listOf(true, true, false), zaznam)
    }

    @Test
    fun necitelneSoubory() = sCore { adresar ->
        val c = cteni(adresar)
        fun duvod(n: NazevSouboru.Odlozeny) = assertIs<CteniZ.Necitelne>(c.precti(n, PROD, 2_000)).duvod
        // náhodné bajty
        val nahodne = prod.odlozeny(1, 1)
        platforma.zapis(cesta(adresar, nahodne.nazev), deterministickeBajty(8192, 5))
        assertEquals(DuvodNecitelnosti.CHYBA_CTENI, duvod(nahodne))
        // jen T-wal
        val jenWal = prod.odlozeny(2, 1)
        platforma.zapis(cesta(adresar, jenWal.nazev + "-wal"), ByteArray(100))
        assertEquals(DuvodNecitelnosti.CHYBI_HLAVNI_SOUBOR, duvod(jenWal))
        // adresář a symbolický odkaz
        val adr = prod.odlozeny(3, 1)
        platforma.mkdir(cesta(adresar, adr.nazev))
        assertEquals(DuvodNecitelnosti.NENI_SOUBOR, duvod(adr))
        val odkaz = prod.odlozeny(4, 1)
        platforma.symlink(cesta(adresar, odkaz.nazev), cesta(adresar, nahodne.nazev))
        assertEquals(DuvodNecitelnosti.NENI_SOUBOR, duvod(odkaz))
        // zkrácený soubor
        val cela = odlozKopii(adresar, 5) { db -> db.provoz() }
        val zkraceny = prod.odlozeny(6, 1)
        platforma.zapis(cesta(adresar, zkraceny.nazev), platforma.cti(cesta(adresar, cela.nazev)).copyOf(6000))
        assertTrue(duvod(zkraceny) in setOf(DuvodNecitelnosti.CHYBA_CTENI, DuvodNecitelnosti.NEZNAME_SCHEMA))
        // PG db_info
        val pg = odlozKopii(adresar, 7, prostredi = EetEnvironment.PLAYGROUND)
        assertEquals(DuvodNecitelnosti.JINE_PROSTREDI, duvod(pg))
    }

    /** > 512 MiB (falešná velikost) → `PRILIS_VELKY` bez otevření. */
    @Test
    fun prilisVelky() = sCore { adresar ->
        val t = odlozKopii(adresar, 8)
        val u = platforma.uloziste(adresar) { d ->
            object : UpravySouboruDb by d {
                override fun velikostRegularniho(n: NazevSouboru) =
                    if (n.nazev == t.nazev) CteniZarizeni.MAX_VELIKOST + 1 else d.velikostRegularniho(n)
            }
        }
        var otevreni = 0
        val sledovane = UlozisteDbImpl(u.klic, u.tovarna, u.upravy, u::otevriJenProCteni, u.jeIos) { n, i, r ->
            otevreni++
            u.otevriNeduveryhodnou(n, i, r)
        }
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.PRILIS_VELKY), cteni(adresar, sledovane).precti(t, PROD, 2_000))
        assertEquals(0, otevreni)
    }

    /** Neznámé schéma: index, trigger, view, cizí DDL, `user_version` 0 a 99 (bz N-b). */
    @Test
    fun nezmameSchema() = sCore { adresar ->
        val upravy = listOf(
            "CREATE INDEX cizi_index ON trzba (celk_trzba)",
            "CREATE TRIGGER cizi_trigger AFTER INSERT ON trzba BEGIN SELECT 1; END",
            "ALTER TABLE trzba ADD COLUMN cizi INTEGER",
            "PRAGMA user_version = 99",
            "PRAGMA user_version = 0",
        )
        val c = cteni(adresar)
        for ((i, sql) in upravy.withIndex()) {
            val t = odlozKopii(adresar, 100L + i) { db -> db.sql(sql) }
            assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA), c.precti(t, PROD, 2_000), sql)
        }
        // view místo tabulky
        val v = odlozKopii(adresar, 200) { db ->
            db.sql("ALTER TABLE pokladna RENAME TO pokladna_puvodni")
            db.sql("CREATE VIEW pokladna AS SELECT 7 AS cislo_zarizeni")
        }
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA), c.precti(v, PROD, 2_000))
    }

    /**
     * Odložená DB starší verze se přečte (docs/48 kap. 4.1): kód zná falešnou novější verzi se změněným triggerem,
     * soubor je ve verzi o jednu nižší. Verze bez otisku a schéma, které patří jiné verzi, se odmítnou.
     */
    @Test
    fun odlozenaStarsiVerze() = sCore { adresar ->
        val trigger = "trigger:rada_nemazat:ciselna_rada"
        val otisky = OTISKY + (FALESNA_VERZE to OTISKY.getValue(VERZE_KODU) + (trigger to setOf("0".repeat(64))))
        val cteni = CteniZarizeni(platforma.uloziste(adresar), prod, otisky)
        val stara = odlozKopii(adresar, 20) { db -> db.provoz(z = 6) }
        val v = assertIs<CteniZ.Precteno>(cteni.precti(stara, PROD, 2_000))
        assertEquals(setOf(6), v.zPokladna)
        assertTrue(ROK to 6 in v.rady)
        assertFalse(v.neverohodne)
        // starý trigger v souboru, který se vydává za novější verzi
        val nezname = CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA)
        val vydavana = odlozKopii(adresar, 21) { db -> db.sql("PRAGMA user_version = $FALESNA_VERZE") }
        assertEquals(nezname, cteni.precti(vydavana, PROD, 2_000))
        // verze bez otisku
        val bezOtisku = CteniZarizeni(platforma.uloziste(adresar), prod, otisky - VERZE_KODU)
        assertEquals(nezname, bezOtisku.precti(stara, PROD, 2_000))
    }

    /** Nevěrohodná data (podvržený soubor obejde omezení schématu): věrohodná Z zůstanou + `NEVEROHODNA_DATA`. */
    @Test
    fun neverohodnaData() = sCore { adresar ->
        val t = prod.odlozeny(9, 1)
        platforma.zapis(cesta(adresar, t.nazev), ByteArray(4096))
        val schema = schemaVzoru(adresar)
        fun spoj(pokladna: List<List<String?>>, rady: List<List<String?>>, trzby: List<List<String?>> = emptyList()) =
            sFalesnymSpojenim(adresar) { sql ->
                when {
                    sql.startsWith("PRAGMA user_version") -> listOf(listOf("${PokladnaDb.Schema.version}"))
                    "sqlite_master" in sql -> schema
                    "FROM db_info" in sql -> listOf(listOf("PRODUKCE"))
                    "FROM pokladna" in sql -> pokladna
                    "FROM ciselna_rada" in sql -> rady
                    "FROM cislo_dokladu" in sql -> emptyList()
                    "FROM trzba" in sql -> trzby
                    else -> error(sql)
                }
            }
        fun precti(u: UlozisteDb) = assertIs<CteniZ.Precteno>(CteniZarizeni(u, prod).precti(t, PROD, 2_000))
        // dva řádky pokladna, Z = 0 a 12
        val p = precti(spoj(listOf(listOf("0"), listOf("12")), emptyList()))
        assertTrue(p.neverohodne)
        assertEquals(emptySet(), p.zPokladna)
        // rok 2100 a Z mimo rozsah v řadách
        val r = precti(spoj(listOf(listOf("4")), listOf(listOf("2100", "1"), listOf("2027", "2"), listOf("2027", "0"))))
        assertTrue(r.neverohodne)
        assertTrue(r.radyNeverohodne)
        assertEquals(setOf(2027 to 2), r.rady)
        assertTrue(r.nalezy(2027).single { it.zdroj == ZdrojZ.ODLOZENA_POKLADNA }.vynutitTvrde)
        // dosažený LIMIT
        val l = precti(spoj(emptyList(), (1..200).map { listOf("2027", "${1 + it % 9}") }))
        assertTrue(l.radyNeverohodne)
        // porad_cis → RR + Z
        val tr = precti(spoj(emptyList(), emptyList(), listOf(listOf("271"), listOf("x9"))))
        assertEquals(setOf(2027 to 1), tr.rady)
        assertTrue(tr.neverohodne)
        // čistá data
        assertFalse(precti(spoj(listOf(listOf("4")), listOf(listOf("2027", "4")))).neverohodne)
    }

    /** Zpevňující pragmy platí (zpětné čtení; Android API 31 a 35 – device test, bz N-b). */
    @Test
    fun zpevnujiciPragmy() = sCore { adresar ->
        val t = odlozKopii(adresar, 11) { db -> db.provoz() }
        platforma.uloziste(adresar).otevriNeduveryhodnou(t, false, 2_000).use { c ->
            assertEquals(listOf(listOf<String?>("0")), c.dotaz("PRAGMA trusted_schema"))
            assertEquals(listOf(listOf<String?>("1")), c.dotaz("PRAGMA cell_size_check"))
            assertEquals(listOf(listOf<String?>("0")), c.dotaz("PRAGMA mmap_size"))
        }
    }

    /**
     * bz 2: obří hodnota v podvrženém souboru se do paměti nenačte – iOS a JVM `SQLITE_LIMIT_LENGTH` 1 MiB
     * (Android framework limity nevystavuje, chrání ho okno kurzoru). Čtení Z obří hodnotu v nečtené tabulce
     * nevadí.
     */
    @Test
    fun limityPameti() = sCore { adresar ->
        val obri = "x".repeat(2 * MAX_DELKA_HODNOTY)
        val t = odlozKopii(adresar, 12) { db ->
            db.provoz(z = 4)
            db.db.konfiguraceQueries.ulozitNastaveni("obri", obri)
        }
        val android = platforma.nazev.startsWith("Android")
        platforma.uloziste(adresar).otevriNeduveryhodnou(t, false, 2_000).use { c ->
            if (android) {
                println("limityPameti: Android – limit délky framework nevystavuje")
            } else {
                assertFails { c.dotaz("SELECT hodnota FROM nastaveni WHERE klic = 'obri'") }
                assertFails { c.dotaz("SELECT length(zeroblob(${2 * MAX_DELKA_HODNOTY}))") }
            }
        }
        val v = assertIs<CteniZ.Precteno>(cteni(adresar).precti(t, PROD, 2_000))
        assertEquals(setOf(4), v.zPokladna)
    }

    /** bz 2: `sql` v `sqlite_master` delší než 8192 znaků → `NEZNAME_SCHEMA` (podvržená odpověď). */
    @Test
    fun dlouheSqlSchematu() = sCore { adresar ->
        val t = prod.odlozeny(13, 1)
        platforma.zapis(cesta(adresar, t.nazev), ByteArray(4096))
        val schema = schemaVzoru(adresar)
        val u = sFalesnymSpojenim(adresar) { sql ->
            when {
                sql.startsWith("PRAGMA user_version") -> listOf(listOf("${PokladnaDb.Schema.version}"))
                "sqlite_master" in sql -> schema.mapIndexed { i, r -> if (i == 0) r.take(4) + "1" else r }
                else -> emptyList()
            }
        }
        assertEquals(
            CteniZ.Necitelne(DuvodNecitelnosti.NEZNAME_SCHEMA),
            CteniZarizeni(u, prod).precti(t, PROD, 2_000),
        )
    }

    /** Rozpočet vyčerpán → `CASOVY_LIMIT` (rozpočet 0: první dotaz po pragmách). */
    @Test
    fun casovyLimit() = sCore { adresar ->
        val t = odlozKopii(adresar, 10) { db -> db.provoz() }
        assertEquals(CteniZ.Necitelne(DuvodNecitelnosti.CASOVY_LIMIT), cteni(adresar).precti(t, PROD, 0))
    }

    /** CORRUPT odložené DB neovlivní zdraví aktuální DB; strop 8 souborů → `Limit`. */
    @Test
    fun poskozeneAStrop() = sCore { adresar ->
        for (i in 1..9) {
            platforma.zapis(
                cesta(adresar, prod.odlozeny(i.toLong(), 1).nazev),
                deterministickeBajty(4096, i.toLong()),
            )
        }
        val o = Otevirac(adresar)
        val c = o.prod()
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(c.rozhodnutiZarizeni.value!!))
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        assertEquals(8, o.neduveryhodnych)
        assertTrue(Neuplnost.Limit(1) in v.neuplnost)
        assertEquals(8, v.neuplnost.count { it is Neuplnost.OdlozenaNecitelna })
        assertFalse(v.uplne)
        // nejnovější soubory první: nepřečtený je nejstarší (cas = 1)
        assertTrue(
            v.neuplnost.filterIsInstance<Neuplnost.OdlozenaNecitelna>().none { it.nazev == prod.odlozeny(1, 1).nazev },
        )
    }
}
