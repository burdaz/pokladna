package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import co.touchlab.kermit.TestLogWriter
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.fronta.FakeEet
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Reakce na neshodu otisku schématu (docs/32 kap. 5.3, 5.5; tabulka testů kap. 11.2 ř. 884): PRODUKCE =
 * `SchemaNeodpovida` bez zápisu (DB bajtově beze změny, žádná `udalost`, driver zavřen, vedle vznikne právě záznam
 * neshody), PLAYGROUND = cesta poškození (odložení, důvod `SCHEMA`); `quick_check` při neshodě; kontrola před
 * migrací; ignorované interní tabulky; log bez SQL; audit po nápravě.
 */
class SchemaNeodpovidaTest {
    private val trigger = "udalost_typ_i"
    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND
    private val verze = PokladnaDb.Schema.version

    /** Přímý přístup k DB (bez kontroly otisku); stejné prostředí jako při otevření. */
    private fun <T> prime(adresar: String, p: EetEnvironment, blok: (SqlDriver) -> T): T =
        otevriDb(platforma.tovarna(adresar), SouborDb(p), JenSchema).pouzij(blok)

    /** Zdravou DB prostředí [p] pozmění (`DROP TRIGGER`) a vrátí původní SQL triggeru. */
    private fun pozmen(adresar: String, p: EetEnvironment): String {
        pripravDb(adresar, p)
        return prime(adresar, p) { d ->
            val sql = d.dotazString("SELECT sql FROM sqlite_master WHERE name = '$trigger'")!!
            d.exec("DROP TRIGGER $trigger")
            sql
        }
    }

    private fun pocetUdalosti(adresar: String, p: EetEnvironment): Long =
        prime(adresar, p) { it.dotazLong("SELECT count(*) FROM udalost")!! }

    private fun zaznam(adresar: String, p: EetEnvironment) = cesta(adresar, SouborDb(p).neshodaSchematu.nazev)

    private fun textZaznamu(adresar: String) = platforma.cti(zaznam(adresar, prod)).decodeToString()

    /**
     * Soubory adresáře → SHA-256 („beze změny“). Bez `-shm` (odvozený index WAL) a bez **prázdného** `-wal`
     * (Apple SQLite má perzistentní WAL – po zavření nechá 0B `-wal`), jako `OtevreniDoplnekTest`.
     */
    private fun stav(adresar: String): Map<String, String> = platforma.vypis(adresar)
        .filterNot { it.endsWith("-shm") }
        .filterNot { it.endsWith("-wal") && platforma.cti(cesta(adresar, it)).isEmpty() }
        .filter { platforma.jeSoubor(cesta(adresar, it)) }
        .associateWith { sha(platforma.cti(cesta(adresar, it))) }

    /** Počet driverů vrácených továrnou a jejich zavření (driver zavřen právě jednou). */
    private class Drivery {
        var otevreno = 0
        var zavreno = 0
    }

    private class PocitanyDriver(private val d: SqlDriver, private val p: Drivery) : SqlDriver by d {
        override fun close() {
            p.zavreno++
            d.close()
        }
    }

    /**
     * Otevírač, který počítá drivery a zachytí příznaky poškození zapsané při odkládání (důvod odložení).
     * Selže-li otevření už uvnitř továrny (JVM/iOS: hák správy schématu), zavře driver továrna sama
     * (`zavritPriChybe`) a do počtu se nezapočte.
     */
    private fun otevirac(
        adresar: String,
        drivery: Drivery = Drivery(),
        priznaky: MutableList<Priznak> = mutableListOf(),
        logger: Logger? = null,
    ) = Otevirac(
        adresar,
        logger = logger,
        tovarna = { f ->
            object : DriverFactory by f {
                override fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver {
                    val d = f.otevri(soubor, sprava, priPoskozeni)
                    drivery.otevreno++
                    return PocitanyDriver(d, drivery)
                }
            }
        },
        upravy = { u ->
            object : UpravySouboruDb by u {
                override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) {
                    if (n is NazevSouboru.Smazatelny.PriznakTmp) Priznak.parse(obsah)?.let { priznaky += it }
                    u.zapisNovy(n, obsah)
                }
            }
        },
    )

    /** Zásah do schématu pro řádek 884 docs/32: [zasah] nad zdravou DB, očekávaná klasifikace neshody. */
    private class Zasah(
        val popis: String,
        val chybi: List<String> = emptyList(),
        val navic: List<String> = emptyList(),
        val zmenene: List<String> = emptyList(),
        /** Zásah do souboru DB po zavření driveru (přepis bajtů); klasifikace se pak ověří znovu. */
        val poZasahu: ((String, EetEnvironment) -> Unit)? = null,
        val zasah: (SqlDriver) -> Unit,
    ) {
        val pocet: Int get() = chybi.size + navic.size + zmenene.size
    }

    /** Trigger znovu vytvořený se změněným textem ([zmena] musí text skutečně změnit). */
    private fun prepisTrigger(d: SqlDriver, nazev: String, zmena: (String) -> String) {
        val sql = d.dotazString("SELECT sql FROM sqlite_master WHERE name = '$nazev'")!!
        val nove = zmena(sql)
        assertTrue(nove != sql, "zásah text triggeru $nazev nezměnil")
        d.exec("DROP TRIGGER $nazev")
        d.exec(nove)
    }

    private val dropTrigger = Zasah("DROP TRIGGER", chybi = listOf("trigger:udalost_typ_i:udalost")) {
        it.exec("DROP TRIGGER udalost_typ_i")
    }
    private val triggerNavic = Zasah("trigger navíc", navic = listOf("trigger:cizi_t:udalost")) {
        it.exec("CREATE TRIGGER cizi_t AFTER INSERT ON udalost BEGIN SELECT 1; END")
    }
    private val zmeneneWhen = Zasah("změněné WHEN", zmenene = listOf("trigger:certifikat_id_nemenne:certifikat")) {
        prepisTrigger(it, "certifikat_id_nemenne") { s ->
            s.replace("WHEN new.id IS NOT old.id", "WHEN new.id IS NOT old.id AND 0")
        }
    }
    private val bileZnaky = Zasah("jen bílé znaky", zmenene = listOf("trigger:certifikat_id_nemenne:certifikat")) {
        prepisTrigger(it, "certifikat_id_nemenne") { s -> s.replace(" WHEN ", "  WHEN ") }
    }
    private val dropIndex = Zasah("DROP INDEX", chybi = listOf("index:trzba_cas:trzba")) {
        it.exec("DROP INDEX trzba_cas")
    }
    private val tabulkaNavic = Zasah("tabulka navíc", navic = listOf("table:cizi:cizi")) {
        it.exec("CREATE TABLE cizi (a INTEGER)")
    }
    private val pohledNavic = Zasah("pohled navíc", navic = listOf("view:cizi_v:cizi_v")) {
        it.exec("CREATE VIEW cizi_v AS SELECT 1 AS a")
    }

    /** Připraví DB [p], provede zásah a ověří klasifikaci neshody přímo nad driverem. */
    private fun priprav(adresar: String, p: EetEnvironment, z: Zasah) {
        pripravDb(adresar, p)
        val over = { d: SqlDriver ->
            val n = assertNotNull(OtiskSchematu.over(d, verze, OTISKY), z.popis)
            assertEquals(Neshoda(z.chybi.sorted(), z.navic.sorted(), z.zmenene.sorted()), n, z.popis)
        }
        prime(adresar, p) { d ->
            z.zasah(d)
            if (z.poZasahu == null) over(d)
        }
        z.poZasahu?.let { po ->
            po(adresar, p)
            prime(adresar, p) { over(it) }
        }
    }

    /**
     * PRODUKCE: `SchemaNeodpovida(verze, n)`; adresář beze změny kromě právě jednoho nového souboru (záznam s časem
     * a počtem), žádná nová `udalost`, každý driver zavřen, instance v registru není.
     */
    private suspend fun overProdukci(adresar: String, z: Zasah) {
        priprav(adresar, prod, z)
        val udalosti = pocetUdalosti(adresar, prod)
        val pred = stav(adresar)
        val drivery = Drivery()
        val o = otevirac(adresar, drivery)
        assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, z.pocet), o.otevri(prod), z.popis)
        val zaznamNazev = SouborDb(prod).neshodaSchematu.nazev
        val text = "v1;cas=${o.hodiny.ted()};rozdilu=${z.pocet}"
        assertEquals(pred + (zaznamNazev to sha(text.encodeToByteArray())), stav(adresar), z.popis)
        assertTrue(drivery.otevreno >= 1, z.popis)
        assertEquals(drivery.otevreno, drivery.zavreno, "${z.popis}: driver nezavřen")
        assertNull(RegistrDb.zaznam(o.klicRegistru(prod)).instance, z.popis)
        assertEquals(udalosti, pocetUdalosti(adresar, prod), "${z.popis}: do DB se nezapsalo")
    }

    /** PLAYGROUND: odložení s důvodem `SCHEMA`, odložený soubor = původní DB, záznam neshody nevzniká. */
    private suspend fun overPlayground(adresar: String, z: Zasah) {
        priprav(adresar, pg, z)
        val s = SouborDb(pg)
        val db = sha(platforma.cti(cesta(adresar, s.nazev)))
        val drivery = Drivery()
        val priznaky = mutableListOf<Priznak>()
        val r = assertIs<OtevreniVysledek.Poskozena>(otevirac(adresar, drivery, priznaky).otevri(pg), z.popis)
        assertTrue(r.odlozeniDokonceno, z.popis)
        assertEquals(listOf(r.odlozenySoubor), s.odlozeneZVypisu(platforma.vypis(adresar)).map { it.nazev })
        assertEquals(db, sha(platforma.cti(cesta(adresar, r.odlozenySoubor))), "${z.popis}: odložená = původní")
        assertFalse(platforma.existuje(cesta(adresar, s.nazev)), z.popis)
        assertFalse(platforma.existuje(zaznam(adresar, pg)), "${z.popis}: v PG záznam neshody nevzniká")
        assertEquals(setOf(DuvodPoskozeni.SCHEMA), priznaky.map { it.duvod }.toSet(), z.popis)
        assertEquals(drivery.otevreno, drivery.zavreno, "${z.popis}: driver nezavřen")
    }

    private suspend fun overObe(adresar: String, z: Zasah) {
        for ((nazev, p) in listOf("prod" to prod, "pg" to pg)) {
            val a = cesta(adresar, nazev)
            platforma.mkdir(a)
            if (p == prod) overProdukci(a, z) else overPlayground(a, z)
        }
    }

    /**
     * Trigger s vyhrazenou předponou `sqlite_` (i `SQLITE_`) – SQLite ho přes SQL odmítne (a SQLite 3.4x+ přes
     * `writable_schema` také, defensive režim), proto se podstrčí přímým přepsáním názvu v souboru DB (stejná délka,
     * jako by ho vložil root): vytvoří se `xxxxxxx_a`/`yyyyyyy_b` a bajty názvu (sloupec `name` i text SQL) se změní.
     */
    private val podstrcenySqlite = Zasah(
        "podstrčené sqlite__a a SQLITE__b",
        navic = listOf("trigger:SQLITE__b:udalost", "trigger:sqlite__a:udalost"),
        poZasahu = { adresar, p ->
            val soubor = cesta(adresar, SouborDb(p).nazev)
            val b = platforma.cti(soubor)
            for ((z, na) in listOf("xxxxxxx_a" to "sqlite__a", "yyyyyyy_b" to "SQLITE__b")) {
                val i = indexy(b, z.encodeToByteArray())
                assertEquals(2, i.size, "$z: název v řádku sqlite_master i v textu SQL")
                i.forEach { na.encodeToByteArray().copyInto(b, it) }
            }
            platforma.zapis(soubor, b)
        },
    ) {
        for (n in listOf("xxxxxxx_a", "yyyyyyy_b")) {
            it.exec("CREATE TRIGGER $n AFTER INSERT ON udalost BEGIN SELECT 1; END")
        }
    }

    /** Objekt s předponou `sqlite_` (i velkými písmeny) se nesmí skrýt před otiskem; PRODUKCE i PLAYGROUND. */
    @Test
    fun podstrcenyObjektSPrefixemSqlite() = sCore { adresar -> overObe(adresar, podstrcenySqlite) }

    /** Duplicitní klíč `typ:název:tabulka` se nepřepíše, ale skončí jako „navíc“. */
    @Test
    fun duplicitniKlicJeNeshoda() {
        val h = OtiskSchematu.otisk("a")
        val v = OtiskSchematu.sestav(listOf("trigger:t:u" to "a", "trigger:t:u" to "b", "trigger:t:u" to "c"))
        assertEquals(listOf("trigger:t:u", "trigger:t:u#duplicita1", "trigger:t:u#duplicita2"), v.keys.toList())
        assertEquals(h, v.getValue("trigger:t:u"), "první výskyt se nepřepíše")
        assertEquals(OtiskSchematu.otisk("c"), v.getValue("trigger:t:u#duplicita2"))
    }

    // --- zásahy do schématu (docs/32 ř. 884) ---

    @Test
    fun dropTrigger() = sCore { overObe(it, dropTrigger) }

    @Test
    fun triggerNavic() = sCore { overObe(it, triggerNavic) }

    @Test
    fun zmeneneWhen() = sCore { overObe(it, zmeneneWhen) }

    @Test
    fun zmenaJenVBilychZnacich() = sCore { overObe(it, bileZnaky) }

    @Test
    fun dropIndex() = sCore { overObe(it, dropIndex) }

    @Test
    fun tabulkaNavic() = sCore { overObe(it, tabulkaNavic) }

    @Test
    fun pohledNavic() = sCore { overObe(it, pohledNavic) }

    /** Víc rozdílů najednou: počet v `SchemaNeodpovida` i v záznamu = součet chybí + navíc + změněno. */
    @Test
    fun viceZasahuNajednou() = sCore { adresar ->
        val vse = listOf(dropTrigger, triggerNavic, zmeneneWhen, dropIndex, tabulkaNavic, pohledNavic)
        val z = Zasah(
            "vše",
            chybi = vse.flatMap { it.chybi },
            navic = vse.flatMap { it.navic },
            zmenene = vse.flatMap { it.zmenene },
        ) { d -> vse.forEach { it.zasah(d) } }
        overProdukci(adresar, z)
    }

    // --- původní testy kodera ---

    @Test
    fun produkcePozmenenaDbJeSchemaNeodpovida() = sCore { adresar ->
        pozmen(adresar, prod)
        val o = Otevirac(adresar)
        assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 1), o.otevri(prod))
        val nazvy = platforma.vypis(adresar)
        val db = SouborDb(prod)
        assertTrue(db.nazev in nazvy)
        assertFalse(db.priznak.nazev in nazvy, "bez příznaku poškození")
        assertEquals(emptyList(), db.odlozeneZVypisu(nazvy), "nic se neodložilo")
        assertEquals("v1;cas=${o.hodiny.ted()};rozdilu=1", textZaznamu(adresar))
        assertEquals(0L, pocetUdalosti(adresar, prod), "do DB se nezapsalo")
        // opakované otevření: neshoda trvá, záznam prvního výskytu se nepřepíše
        val prvni = o.hodiny.ted()
        o.hodiny.posun(100)
        assertIs<OtevreniVysledek.SchemaNeodpovida>(o.otevri(prod))
        assertEquals("v1;cas=$prvni;rozdilu=1", textZaznamu(adresar))
    }

    @Test
    fun playgroundPozmenenaDbJePoskozena() = sCore { adresar ->
        pozmen(adresar, pg)
        assertIs<OtevreniVysledek.Poskozena>(Otevirac(adresar).otevri(pg))
        assertFalse(platforma.existuje(zaznam(adresar, pg)), "v PG záznam neshody nevzniká")
        assertFalse(platforma.existuje(cesta(adresar, SouborDb(pg).nazev)), "DB se odložila")
    }

    @Test
    fun objektNaviCJeNeshoda() = sCore { adresar ->
        pripravDb(adresar, prod)
        prime(adresar, prod) { it.exec("CREATE TABLE cizi (a INTEGER)") }
        assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 1), Otevirac(adresar).otevri(prod))
    }

    @Test
    fun poruchaZapisuZaznamuNezmeniVysledek() = sCore { adresar ->
        pozmen(adresar, prod)
        val o = Otevirac(adresar, upravy = { u ->
            object : UpravySouboruDb by u {
                override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) {
                    if (n is NazevSouboru.Smazatelny.NeshodaSchematuTmp) {
                        throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
                    }
                    u.zapisNovy(n, obsah)
                }
            }
        })
        assertIs<OtevreniVysledek.SchemaNeodpovida>(o.otevri(prod))
        assertFalse(platforma.existuje(zaznam(adresar, prod)))
    }

    /** Každá operace zápisu záznamu (smazání `.tmp`, zápis, přesun, fsync) selže → stále `SchemaNeodpovida`. */
    @Test
    fun poruchaKazdehoKrokuZapisuZaznamu() = sCore { adresar ->
        // zapisující operace Odkladani.zapisNeshoduSchematu: smaz(.tmp), zapisNovy(.tmp), presun, fsyncAdresare
        for (k in 1..4) {
            val a = cesta(adresar, "k$k")
            platforma.mkdir(a)
            pozmen(a, prod)
            val db = sha(platforma.cti(cesta(a, SouborDb(prod).nazev)))
            var porucha: PoruchoveUpravy? = null
            val o = Otevirac(a, upravy = { u -> PoruchoveUpravy(u, k).also { porucha = it } })
            assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 1), o.otevri(prod), "porucha $k")
            assertTrue(porucha!!.operaci >= k, "porucha $k nenastala")
            assertEquals(db, sha(platforma.cti(cesta(a, SouborDb(prod).nazev))), "porucha $k")
            assertFalse(platforma.existuje(cesta(a, SouborDb(prod).priznak.nazev)), "porucha $k")
        }
    }

    @Test
    fun auditPoNapraveASmazaniZaznamu() = sCore { adresar ->
        val sql = pozmen(adresar, prod)
        val o = Otevirac(adresar)
        assertIs<OtevreniVysledek.SchemaNeodpovida>(o.otevri(prod))
        val cas = o.hodiny.ted()
        assertTrue(platforma.existuje(zaznam(adresar, prod)))
        prime(adresar, prod) { it.exec(sql) }
        o.hodiny.posun(60)
        val ok = assertIs<OtevreniVysledek.Ok>(o.otevri(prod))
        val core = ok.core
        val u = core.db.udalostQueries.posledniTypu(TypUdalosti.NESHODA_SCHEMATU).executeAsOne()
        assertEquals("rozdilu=1;zjisteno=$cas", u.detail)
        assertEquals(0L, core.db.udalostQueries.pocetTypuOd(TypUdalosti.POSKOZENI_NEPOTVRZENO, 0).executeAsOne())
        // rozhodnutí autora 16. 12. 2026 (varianta A): vlastní typ, ne MIGRACE, a nepočítá se do opakovaného poškození
        assertEquals(0L, core.db.udalostQueries.pocetTypuOd(TypUdalosti.MIGRACE, 0).executeAsOne())
        assertEquals(0L, PokladnaCore.pocetNepotvrzenychVOkne(core.db, o.hodiny.ted()))
        assertEquals(o.hodiny.ted(), u.cas)
        assertFalse(platforma.existuje(zaznam(adresar, prod)), "záznam po auditu smazán")
        // první audit neshody sám nevyvolá upozornění na poškození
        assertTrue(ok.upozorneni.none { it is UpozorneniPriOtevreni.PoskozeniNepotvrzeno }, "${ok.upozorneni}")
        core.zavri()
        // bez záznamu už audit nevzniká
        val core2 = assertIs<OtevreniVysledek.Ok>(o.otevri(prod)).core
        val pocet = core2.db.udalostQueries.pocetTypuOd(TypUdalosti.NESHODA_SCHEMATU, 0).executeAsOne()
        assertEquals(1L, pocet)
    }

    /** Selže-li smazání záznamu po auditu, otevření projde a audit se příště zopakuje (KDoc `OtevreniDb`). */
    @Test
    fun selhaniSmazaniZaznamuAuditZopakuje() = sCore { adresar ->
        pripravDb(adresar, prod)
        platforma.zapis(zaznam(adresar, prod), "v1;cas=5;rozdilu=2".encodeToByteArray())
        var selhat = true
        val o = Otevirac(adresar, upravy = { u ->
            object : UpravySouboruDb by u {
                override fun smaz(n: NazevSouboru.Smazatelny) {
                    if (selhat && n is NazevSouboru.Smazatelny.NeshodaSchematu) {
                        throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
                    }
                    u.smaz(n)
                }
            }
        })
        val c1 = assertIs<OtevreniVysledek.Ok>(o.otevri(prod)).core
        assertTrue(platforma.existuje(zaznam(adresar, prod)))
        c1.zavri()
        selhat = false
        val c2 = assertIs<OtevreniVysledek.Ok>(o.otevri(prod)).core
        assertEquals(2L, c2.db.udalostQueries.pocetTypuOd(TypUdalosti.NESHODA_SCHEMATU, 0).executeAsOne())
        assertFalse(platforma.existuje(zaznam(adresar, prod)))
    }

    /** Chyba čtení záznamu neshody evidenci nezastaví: `Ok`, bez auditu, záznam zůstane, v logu jen typ výjimky. */
    @Test
    fun chybaCteniZaznamuNezastaviOtevreni() = sCore { adresar ->
        pripravDb(adresar, prod)
        platforma.zapis(zaznam(adresar, prod), "v1;cas=5;rozdilu=2".encodeToByteArray())
        val zachyt = TestLogWriter(Severity.Verbose)
        val o = Otevirac(
            adresar,
            logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))),
            upravy = { u ->
                object : UpravySouboruDb by u {
                    override fun ctiSmazatelny(n: NazevSouboru.Smazatelny.Cteny): ByteArray? {
                        if (n is NazevSouboru.Smazatelny.NeshodaSchematu) {
                            throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
                        }
                        return u.ctiSmazatelny(n)
                    }
                }
            },
        )
        val core = assertIs<OtevreniVysledek.Ok>(o.otevri(prod)).core
        assertEquals(0L, core.db.udalostQueries.pocetTypuOd(TypUdalosti.NESHODA_SCHEMATU, 0).executeAsOne())
        assertTrue(platforma.existuje(zaznam(adresar, prod)), "záznam zůstal")
        val radek = zachyt.logs.single { "Čtení záznamu neshody schématu selhalo" in it.message }
        assertTrue(radek.message.endsWith("ChybaSouboruException"), radek.message)
        core.zavri()
    }

    @Test
    fun neplatnyZaznamPriNapraveAuditujeBezPodrobnosti() = sCore { adresar ->
        pripravDb(adresar, prod)
        platforma.zapis(zaznam(adresar, prod), "cokoli\u0000\n".encodeToByteArray())
        val core = assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(prod)).core
        val u = core.db.udalostQueries.posledniTypu(TypUdalosti.NESHODA_SCHEMATU).executeAsOne()
        assertNull(u.detail)
        assertFalse(platforma.existuje(zaznam(adresar, prod)))
    }

    /** Obří záznam (1 MiB, > limit čtení) u zdravé DB: bez výjimky, audit bez podrobností, záznam smazán. */
    @Test
    fun obriZaznamPriNapraveBezVyjimky() = sCore { adresar ->
        pripravDb(adresar, prod)
        platforma.zapis(zaznam(adresar, prod), ByteArray(1 shl 20) { 'v'.code.toByte() })
        val core = assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(prod)).core
        val u = core.db.udalostQueries.posledniTypu(TypUdalosti.NESHODA_SCHEMATU).executeAsOne()
        assertNull(u.detail)
        assertFalse(platforma.existuje(zaznam(adresar, prod)))
    }

    /** Obří nebo vadný záznam při trvající neshodě: `SchemaNeodpovida`, záznam se nepřepíše ani nesmaže. */
    @Test
    fun vadnyZaznamPriNeshodeBezVyjimky() = sCore { adresar ->
        pozmen(adresar, prod)
        for (obsah in listOf(ByteArray(1 shl 20) { 0 }, "v1;cas=1;rozdilu=1\n".encodeToByteArray(), ByteArray(0))) {
            platforma.zapis(zaznam(adresar, prod), obsah)
            assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 1), Otevirac(adresar).otevri(prod))
            assertEquals(sha(obsah), sha(platforma.cti(zaznam(adresar, prod))))
        }
    }

    @Test
    fun existenceZaznamuNepreskociKontroluOtisku() = sCore { adresar ->
        pozmen(adresar, prod)
        platforma.zapis(zaznam(adresar, prod), "v1;cas=5;rozdilu=3".encodeToByteArray())
        assertIs<OtevreniVysledek.SchemaNeodpovida>(Otevirac(adresar).otevri(prod))
        assertEquals("v1;cas=5;rozdilu=3", textZaznamu(adresar))
    }

    /** Záznam (i platný) v PG neshodu nepřeskočí: PG odloží; záznam PRODUKCE v témž adresáři zůstane beze změny. */
    @Test
    fun zaznamNeovlivniJineProstredi() = sCore { adresar ->
        pozmen(adresar, pg)
        platforma.zapis(zaznam(adresar, pg), "v1;cas=5;rozdilu=1".encodeToByteArray())
        platforma.zapis(zaznam(adresar, prod), "v1;cas=6;rozdilu=1".encodeToByteArray())
        assertIs<OtevreniVysledek.Poskozena>(Otevirac(adresar).otevri(pg))
        assertEquals("v1;cas=6;rozdilu=1", textZaznamu(adresar))
        assertEquals("v1;cas=5;rozdilu=1", platforma.cti(zaznam(adresar, pg)).decodeToString())
    }

    // --- review kontrolora EET ---

    /**
     * PRODUKCE s tržbou `CEKA` (uložená `data_xml`), pokusem a fronta **aktivní**: po `SchemaNeodpovida` jsou soubor DB
     * i obsah tabulek beze změny, nic se nepodepsalo ani neodeslalo.
     */
    @OptIn(ExperimentalAtomicApi::class)
    @Test
    fun produkceSTrzbouCekaBezZmeny() = sCore { adresar ->
        var trzbaId = 0L
        pripravProdukci(adresar) { t ->
            t.provoz(trzeb = 1)
            trzbaId = t.maxId("trzba")
            t.ukonci(t.pokus(trzbaId), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
        }
        val tabulky = listOf("trzba", "pokus_odeslani", "udalost", "cislo_dokladu", "ciselna_rada", "nastaveni")
        val obsah = {
            prime(adresar, prod) { d ->
                val t = TestDb(d, prod)
                assertEquals("CEKA", d.dotazString("SELECT stav_eet FROM trzba WHERE id = $trzbaId"))
                tabulky.map { t.tabulka(it) }
            }
        }
        prime(adresar, prod) { it.exec("DROP TRIGGER $trigger") }
        val predObsah = obsah()
        val pred = stav(adresar)
        val eet = FakeEet(prod)
        val o = Otevirac(adresar, eet = eet.parametry, fronta = NastaveniFronty())
        assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 1), o.otevri(prod))
        val zaznamNazev = SouborDb(prod).neshodaSchematu.nazev
        assertEquals(pred.keys + zaznamNazev, stav(adresar).keys)
        assertEquals(pred, stav(adresar) - zaznamNazev, "soubor DB bajtově beze změny")
        assertEquals(predObsah, obsah())
        assertEquals(0, eet.odesilac.pocet)
        assertEquals(0, eet.klice.podepisovacu.load())
        assertEquals(0, eet.tovarna.vytvoreni.load())
    }

    /**
     * Poškozená stránka `sqlite_master` (počet fragmentovaných bajtů v hlavičce b-stromu stránky 1 – čtení schématu
     * i otisku projde, `quick_check` ne) při neshodě → v PRODUKCI end-to-end `Poskozena` s důvodem `KONTROLA`
     * (ne `SchemaNeodpovida`), záznam neshody nevzniká.
     */
    @Test
    fun poskozenaStrankaSqliteMasterPriNeshodeJePoskozena() = sCore { adresar ->
        pozmen(adresar, prod)
        val s = SouborDb(prod)
        val b = platforma.cti(cesta(adresar, s.nazev))
        // hlavička b-stromu stránky 1 je za 100 B hlavičky DB; bajt 7 = počet fragmentovaných bajtů
        assertTrue(b[100].toInt() in setOf(0x0D, 0x05), "stránka 1 není b-strom tabulky")
        b[107] = (b[107] + 3).toByte()
        platforma.zapis(cesta(adresar, s.nazev), b)
        // předpoklad: otisk jde přečíst (neshoda), quick_check selže
        prime(adresar, prod) { d ->
            assertNotNull(OtiskSchematu.over(d, verze, OTISKY))
            assertFalse(PragmySchematu.quickCheckOk(d), "quick_check poškození nezachytil")
        }
        val drivery = Drivery()
        val priznaky = mutableListOf<Priznak>()
        val r = assertIs<OtevreniVysledek.Poskozena>(otevirac(adresar, drivery, priznaky).otevri(prod))
        assertContentEqualsSha(b, platforma.cti(cesta(adresar, r.odlozenySoubor)))
        assertEquals(setOf(DuvodPoskozeni.KONTROLA), priznaky.map { it.duvod }.toSet())
        assertFalse(platforma.existuje(zaznam(adresar, prod)), "záznam neshody při poškození nevzniká")
        assertEquals(drivery.otevreno, drivery.zavreno)
    }

    /**
     * Bitová chyba v textu SQL objektu `sqlite_master`, kterou `quick_check` nepozná (jedno písmeno ve zprávě
     * `RAISE`): neodlišitelná od zásahu → PRODUKCE `SchemaNeodpovida` (změněný objekt), DB beze změny.
     */
    @Test
    fun bitovaChybaVTextuSqlJeSchemaNeodpovida() = sCore { adresar ->
        pripravDb(adresar, prod)
        val s = SouborDb(prod)
        val b = platforma.cti(cesta(adresar, s.nazev))
        val hledany = "alias certifikatu neodpovida otisku".encodeToByteArray()
        val i = indexy(b, hledany)
        assertEquals(1, i.size, "text triggeru v souboru právě jednou")
        b[i.single()] = 'A'.code.toByte()
        platforma.zapis(cesta(adresar, s.nazev), b)
        prime(adresar, prod) { d ->
            assertTrue(PragmySchematu.quickCheckOk(d))
            assertEquals(
                listOf("trigger:certifikat_alias_presny:certifikat"),
                assertNotNull(OtiskSchematu.over(d, verze, OTISKY)).zmenene,
            )
        }
        assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 1), Otevirac(adresar).otevri(prod))
        assertContentEqualsSha(b, platforma.cti(cesta(adresar, s.nazev)))
    }

    /**
     * Pořadí R1: identita prostředí před otiskem. PG soubor s `db_info = PRODUKCE` a neshodou (i obráceně) →
     * `NesouladProstredi`, ne odložení ani záznam; adresář přesně beze změny (i s hákem před migrací).
     */
    @Test
    fun ciziProstrediSNeshodouJeNesoulad() = sCore { adresar ->
        for ((vDb, otevirane) in listOf(prod to pg, pg to prod)) {
            val a = cesta(adresar, vDb.name)
            val jinde = cesta(adresar, "zdroj-${vDb.name}")
            platforma.mkdir(a)
            platforma.mkdir(jinde)
            pozmen(jinde, vDb)
            platforma.zapis(cesta(a, SouborDb(otevirane).nazev), platforma.cti(cesta(jinde, SouborDb(vDb).nazev)))
            val pred = stav(a)
            val otisky = OTISKY + (FALESNA_VERZE to OTISKY.getValue(VERZE_KODU))
            val predMigraci = HakyOtevreni(FALESNA_VERZE, migrace = { _, _, _ -> error("ne") }, otisky = otisky)
            for (haky in listOf(HakyOtevreni(), predMigraci)) {
                assertEquals(
                    OtevreniVysledek.NesouladProstredi(vDb),
                    Otevirac(a).otevri(otevirane, haky = haky),
                    "$vDb jako $otevirane, verze ${haky.verze}",
                )
                assertEquals(pred, stav(a), "$vDb jako $otevirane, verze ${haky.verze}")
            }
        }
    }

    // --- ignorované objekty ---

    /** `sqlite_stat1` (ANALYZE) a `android_metadata` (tabulka frameworku) neshodu nevyvolají – ani v PRODUKCI. */
    @Test
    fun androidMetadataASqliteStatIgnorovany() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        prime(adresar, prod) { d ->
            d.exec("CREATE TABLE IF NOT EXISTS android_metadata (locale TEXT)")
            d.exec("ANALYZE")
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM sqlite_master WHERE name = 'sqlite_stat1'"))
            assertNull(OtiskSchematu.over(d, verze, OTISKY))
        }
        val c = assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(prod)).core
        assertFalse(platforma.existuje(zaznam(adresar, prod)))
        c.zavri()
    }

    /** Výjimka platí jen pro **tabulku** `android_metadata`: index na ní nebo trigger stejného jména = neshoda. */
    @Test
    fun androidMetadataVyjimkaJenProTabulku() = sCore { adresar ->
        for ((i, sql) in listOf(
            "CREATE INDEX am_i ON android_metadata (locale)",
            "CREATE TRIGGER android_metadata AFTER INSERT ON udalost BEGIN SELECT 1; END",
        ).withIndex()) {
            val a = cesta(adresar, "v$i")
            platforma.mkdir(a)
            pripravDb(a, prod)
            prime(a, prod) { d ->
                d.exec("CREATE TABLE IF NOT EXISTS android_metadata (locale TEXT)")
                d.exec(sql)
            }
            assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 1), Otevirac(a).otevri(prod), sql)
        }
    }

    // --- log ---

    /**
     * Log neshody: počty a nejvýš 10 sanitovaných názvů; žádný řádek neobsahuje SQL (`CREATE`, text z DDL),
     * ne-ASCII ani dlouhý název (→ `<jiný>`).
     */
    @Test
    fun logBezSqlASeSanitovanymiNazvy() = sCore { adresar ->
        val dlouhy = "a".repeat(70)
        val neAscii = "až_tabulka" // řadí se před cizi_* → padne mezi 10 názvů v logu
        pripravDb(adresar, prod)
        prime(adresar, prod) { d ->
            d.exec("CREATE TABLE \"$dlouhy\" (a INTEGER)")
            d.exec("CREATE TABLE \"$neAscii\" (tajne_sql_x INTEGER)")
            for (k in 1..10) d.exec("CREATE TABLE cizi_$k (a INTEGER)")
            d.exec("DROP TRIGGER $trigger")
        }
        val zachyt = TestLogWriter(Severity.Verbose)
        val o = otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt))))
        assertEquals(OtevreniVysledek.SchemaNeodpovida(verze, 13), o.otevri(prod))
        val radky = zachyt.logs.map { it.message + " " + (it.throwable?.stackTraceToString() ?: "") }
        assertTrue(radky.isNotEmpty())
        for (r in radky) {
            for (zakazane in listOf("CREATE", "DROP", "RAISE", "tajne_sql_x", dlouhy, neAscii, "SELECT", adresar)) {
                assertFalse(r.contains(zakazane), "log obsahuje „$zakazane“: $r")
            }
        }
        val neshoda = radky.single { "schéma neodpovídá" in it }
        assertTrue("chybí 1, navíc 12, změněno 0" in neshoda, neshoda)
        assertEquals(2, Regex("<jiný>").findAll(neshoda).count(), neshoda)
        // nejvýš 10 názvů: chybí trigger + 9 z navíc (seřazeno)
        assertEquals(10, Regex("""(table|trigger|<jiný>)""").findAll(neshoda.substringAfter("):")).count(), neshoda)
    }

    // --- kontrola před migrací (docs/32 kap. 5.3 bod 1) ---

    private val sqlV2 = "CREATE TABLE migrace_v2 (a INTEGER)"

    /** Otisky skutečných verzí a [FALESNA_VERZE] = verze kódu + tabulka z falešné migrace. */
    private val otiskyV2 = OTISKY + (
        FALESNA_VERZE to
            OTISKY.getValue(VERZE_KODU) + ("table:migrace_v2:migrace_v2" to setOf(OtiskSchematu.otisk(sqlV2)))
        )

    private fun hakyV2(migrovano: IntArray, otisky: Map<Long, Map<String, Set<String>>>? = otiskyV2) = HakyOtevreni(
        verze = FALESNA_VERZE,
        migrace = { d, _, _ ->
            migrovano[0]++
            d.exec(sqlV2)
        },
        otisky = otisky,
    )

    private fun snimky(adresar: String) = platforma.vypis(adresar).filter { ".pred-migraci-" in it }

    /** Verze kódu bez zásahu: kontrola před migrací projde, migrace proběhne (snímek) a otisk po migraci sedí. */
    @Test
    fun predMigraciBezZasahuMigrujeNaV2() = sCore { adresar ->
        pripravDb(adresar, prod)
        val m = IntArray(1)
        val ok = assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(prod, haky = hakyV2(m)))
        assertEquals(1, m[0])
        assertEquals(FALESNA_VERZE, ok.core.driver.userVersion())
        val snimek = SouborDb(prod).snimek(VERZE_KODU, 1).nazev
        assertTrue(UpozorneniPriOtevreni.Migrace(VERZE_KODU, FALESNA_VERZE, snimek) in ok.upozorneni)
        assertEquals(listOf(snimek), snimky(adresar))
        assertFalse(platforma.existuje(zaznam(adresar, prod)))
    }

    /**
     * Verze kódu se zásahem, PRODUKCE: `SchemaNeodpovida` z háku před migrací; migrace neproběhla (`user_version`
     * beze změny), žádný snímek, DB bajtově beze změny, vedle jen záznam, žádná `udalost`, driver zavřen.
     */
    @Test
    fun predMigraciSeZasahemProdukce() = sCore { adresar ->
        for ((i, z) in listOf(dropTrigger, zmeneneWhen, tabulkaNavic, dropIndex).withIndex()) {
            val a = cesta(adresar, "z$i")
            platforma.mkdir(a)
            priprav(a, prod, z)
            val udalosti = pocetUdalosti(a, prod)
            val pred = stav(a)
            val m = IntArray(1)
            val drivery = Drivery()
            val o = otevirac(a, drivery)
            val r = o.otevri(prod, haky = hakyV2(m))
            assertEquals(OtevreniVysledek.SchemaNeodpovida(VERZE_KODU, z.pocet), r, z.popis)
            assertEquals(0, m[0], z.popis)
            assertEquals(emptyList(), snimky(a), z.popis)
            val text = "v1;cas=${o.hodiny.ted()};rozdilu=${z.pocet}"
            val zaznamNazev = SouborDb(prod).neshodaSchematu.nazev
            assertEquals(pred + (zaznamNazev to sha(text.encodeToByteArray())), stav(a), z.popis)
            assertEquals(drivery.otevreno, drivery.zavreno, "${z.popis}: driver nezavřen")
            assertNull(RegistrDb.zaznam(o.klicRegistru(prod)).instance)
            assertEquals(VERZE_KODU, prime(a, prod) { it.userVersion() }, z.popis)
            assertEquals(udalosti, pocetUdalosti(a, prod), z.popis)
        }
    }

    /** Verze kódu se zásahem, PLAYGROUND: odložení (`SCHEMA`) z háku před migrací, migrace ani snímek neproběhly. */
    @Test
    fun predMigraciSeZasahemPlayground() = sCore { adresar ->
        priprav(adresar, pg, dropTrigger)
        val db = sha(platforma.cti(cesta(adresar, SouborDb(pg).nazev)))
        val m = IntArray(1)
        val priznaky = mutableListOf<Priznak>()
        val o = otevirac(adresar, priznaky = priznaky)
        val r = assertIs<OtevreniVysledek.Poskozena>(o.otevri(pg, haky = hakyV2(m)))
        assertEquals(0, m[0])
        assertEquals(emptyList(), snimky(adresar))
        assertEquals(db, sha(platforma.cti(cesta(adresar, r.odlozenySoubor))))
        assertEquals(setOf(DuvodPoskozeni.SCHEMA), priznaky.map { it.duvod }.toSet())
        assertFalse(platforma.existuje(zaznam(adresar, pg)))
    }

    /** Neshoda před migrací + selhání `quick_check` (PRODUKCE) → `Poskozena` (`KONTROLA`), migrace neproběhla. */
    @Test
    fun predMigraciNeshodaAPoskozeniJePoskozena() = sCore { adresar ->
        pozmen(adresar, prod)
        val s = SouborDb(prod)
        val b = platforma.cti(cesta(adresar, s.nazev))
        b[107] = (b[107] + 3).toByte()
        platforma.zapis(cesta(adresar, s.nazev), b)
        val m = IntArray(1)
        val priznaky = mutableListOf<Priznak>()
        assertIs<OtevreniVysledek.Poskozena>(otevirac(adresar, priznaky = priznaky).otevri(prod, haky = hakyV2(m)))
        assertEquals(0, m[0])
        assertEquals(emptyList(), snimky(adresar))
        assertEquals(setOf(DuvodPoskozeni.KONTROLA), priznaky.map { it.duvod }.toSet())
    }

    /**
     * Nezmrazená verze bez otisku (`OTISKY[z]` chybí): kontrola před migrací se nedělá (kap. 5.3 bod 1), migrace
     * proběhne a neshodu zachytí až krok 6c nad novou verzí → `SchemaNeodpovida(FALESNA_VERZE, n)`.
     */
    @Test
    fun bezOtiskuStareVerzeZachytiAzKrok6c() = sCore { adresar ->
        pozmen(adresar, prod)
        val m = IntArray(1)
        val r = Otevirac(adresar).otevri(prod, haky = hakyV2(m, otiskyV2 - VERZE_KODU))
        assertEquals(OtevreniVysledek.SchemaNeodpovida(FALESNA_VERZE, 1), r)
        assertEquals(1, m[0])
        assertEquals(listOf(SouborDb(prod).snimek(VERZE_KODU, 1).nazev), snimky(adresar))
    }

    /** Chybná migrace (výsledek ≠ otisk v2) se zachytí po migraci krokem 6c; snímek před migrací zůstane. */
    @Test
    fun chybnaMigraceZachycenaPoMigraci() = sCore { adresar ->
        pripravDb(adresar, prod)
        val m = IntArray(1)
        val haky = HakyOtevreni(
            verze = FALESNA_VERZE,
            migrace = { d, _, _ ->
                m[0]++
                d.exec("CREATE TABLE migrace_v2 (a INTEGER, b TEXT)")
            },
            otisky = otiskyV2,
        )
        val r = Otevirac(adresar).otevri(prod, haky = haky)
        assertEquals(OtevreniVysledek.SchemaNeodpovida(FALESNA_VERZE, 1), r)
        assertEquals(1, m[0])
        assertEquals(listOf(SouborDb(prod).snimek(VERZE_KODU, 1).nazev), snimky(adresar))
        assertEquals("v1;cas=1800000000;rozdilu=1", textZaznamu(adresar))
    }

    /** Hák před migrací: zmrazená vydaná verze s neshodou → žádná migrace, žádný snímek, driver zavřený. */
    @Test
    fun neshodaPredMigraciMigraciNespusti() = sCore { adresar ->
        pozmen(adresar, prod)
        var migrovano = 0
        val otisky = OTISKY + (FALESNA_VERZE to OTISKY.getValue(VERZE_KODU))
        val haky = HakyOtevreni(FALESNA_VERZE, migrace = { _, _, _ -> migrovano++ }, otisky = otisky)
        val r = Otevirac(adresar).otevri(prod, haky = haky)
        assertEquals(OtevreniVysledek.SchemaNeodpovida(VERZE_KODU, 1), r)
        assertEquals(0, migrovano)
        assertEquals(emptyList(), platforma.vypis(adresar).filter { ".pred-migraci-" in it })
        assertEquals(VERZE_KODU, prime(adresar, prod) { it.userVersion() })
    }

    private fun indexy(b: ByteArray, hledany: ByteArray): List<Int> = (0..b.size - hledany.size).filter { i ->
        hledany.indices.all { b[i + it] == hledany[it] }
    }

    private fun assertContentEqualsSha(ocekavane: ByteArray, skutecne: ByteArray) =
        assertEquals(sha(ocekavane), sha(skutecne))
}
