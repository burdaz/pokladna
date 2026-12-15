package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Záznam neshody schématu mimo DB (docs/32 kap. 5.3): tvar, zápis bez přepsání, parser, výpisy. */
class ZaznamNeshodyTest {
    private val pg = SouborDb(EetEnvironment.PLAYGROUND)
    private val prod = SouborDb(EetEnvironment.PRODUKCE)

    @Test
    fun nazvySouboru() {
        assertEquals("pokladna-produkce.neshoda-schematu", prod.neshodaSchematu.nazev)
        assertEquals("pokladna-produkce.neshoda-schematu.tmp", prod.neshodaSchematuTmp.nazev)
        assertEquals("pokladna-playground.neshoda-schematu", pg.neshodaSchematu.nazev)
    }

    @Test
    fun parserJeStriktni() {
        val platny = "v1;cas=1800000000;rozdilu=3".encodeToByteArray()
        assertEquals(ZaznamNeshody(1_800_000_000, 3), ZaznamNeshody.parse(platny))
        val neplatne = listOf(
            "", "v2;cas=1;rozdilu=1", "v1;cas=1;rozdilu=", "v1;cas=-1;rozdilu=1", "v1;cas=1;rozdilu=1\n",
            "v1;cas=1;rozdilu=1;x", "v1;cas=1234567890123;rozdilu=1", "v1;cas=1;rozdilu=1234567890",
            "V1;cas=1;rozdilu=1", "v1;cas=1;rozdilu=1\u0000", "v1;cas=1;rozdilu=á", "SELECT 1",
            "v1;cas=1;rozdilu=1" + " ".repeat(300),
        )
        for (t in neplatne) assertEquals(ZaznamNeshody.NEZNAMY, ZaznamNeshody.parse(t.encodeToByteArray()), t)
        assertEquals(ZaznamNeshody.NEZNAMY, ZaznamNeshody.parse(ByteArray(257) { 'a'.code.toByte() }))
        assertFailsWith<IllegalArgumentException> { ZaznamNeshody.NEZNAMY.bajty() }
    }

    @Test
    fun zapisNepripisujeAExistujiciNeprepisuje() = vAdresari { adresar ->
        val u = platforma.uloziste(adresar).upravy
        u.zalozAdresar()
        val o = Odkladani(u, prod) { 0 }
        assertNull(o.nactiNeshoduSchematu())
        o.zapisNeshoduSchematu(100, 2)
        assertEquals(ZaznamNeshody(100, 2), o.nactiNeshoduSchematu())
        o.zapisNeshoduSchematu(200, 9)
        assertEquals(ZaznamNeshody(100, 2), o.nactiNeshoduSchematu(), "trvalá stopa prvního výskytu")
        assertEquals(listOf(prod.neshodaSchematu.nazev), platforma.vypis(adresar).toList(), "žádný zbylý .tmp")
        o.smazNeshoduSchematu()
        assertNull(o.nactiNeshoduSchematu())
        assertEquals(emptyList(), platforma.vypis(adresar).toList())
    }

    @Test
    fun zbylyTmpSeNahradi() = vAdresari { adresar ->
        val u = platforma.uloziste(adresar).upravy
        u.zalozAdresar()
        platforma.zapis(cesta(adresar, prod.neshodaSchematuTmp.nazev), "smetí".encodeToByteArray())
        Odkladani(u, prod) { 0 }.zapisNeshoduSchematu(7, 1)
        assertEquals("v1;cas=7;rozdilu=1", platforma.cti(cesta(adresar, prod.neshodaSchematu.nazev)).decodeToString())
    }

    @Test
    fun neplatnyObsahJeZnamyZaznam() = vAdresari { adresar ->
        val u = platforma.uloziste(adresar).upravy
        u.zalozAdresar()
        platforma.zapis(cesta(adresar, prod.neshodaSchematu.nazev), ByteArray(5000) { 'x'.code.toByte() })
        assertEquals(ZaznamNeshody.NEZNAMY, Odkladani(u, prod) { 0 }.nactiNeshoduSchematu())
    }

    /** Výpisy odložených a snímků záznam nevezmou za DB ani za odloženou/snímek. */
    @Test
    fun vypisyZaznamIgnoruji() {
        val nazvy = listOf(prod.neshodaSchematu.nazev, prod.neshodaSchematuTmp.nazev, pg.neshodaSchematu.nazev)
        assertEquals(emptyList(), prod.odlozeneZVypisu(nazvy))
        assertEquals(emptyList(), pg.odlozeneZVypisu(nazvy))
        assertTrue(nazvy.none { Regex("""\.poskozena|pred-migraci""").containsMatchIn(it) })
    }

    @Test
    fun zaznamBezDbNeniDbAniOdlozena() = sCore { adresar ->
        platforma.zapis(cesta(adresar, prod.neshodaSchematu.nazev), "v1;cas=1;rozdilu=1".encodeToByteArray())
        val r = Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
        assertEquals(OtevreniVysledek.Chybi(emptyList(), false), r)
        assertEquals(listOf(prod.neshodaSchematu.nazev), platforma.vypis(adresar).toList())
    }

    /** Záznamy obou prostředí a jejich `.tmp` vedle (bez DB): obsah napodobuje hlavičku SQLite. */
    private fun zapisZaznamy(adresar: String) {
        val hlavicka = "SQLite format 3\u0000".encodeToByteArray() + ByteArray(4096)
        for (n in listOf(prod.neshodaSchematu, prod.neshodaSchematuTmp, pg.neshodaSchematu, pg.neshodaSchematuTmp)) {
            platforma.zapis(cesta(adresar, n.nazev), hlavicka)
        }
    }

    /** `PredkontrolaDb`: samotné záznamy (i s hlavičkou SQLite) nejsou DB – `CHYBI`; vedle zdravé DB `EXISTUJE`. */
    @Test
    fun predkontrolaZaznamNeniDb() = vAdresari { adresar ->
        zapisZaznamy(adresar)
        val f = platforma.tovarna(adresar)
        for (s in listOf(prod, pg)) {
            assertEquals(StavSouboru.CHYBI, PredkontrolaDb.proved(f.soubory, s, PokladnaDb.Schema.version))
        }
        pripravDb(adresar, EetEnvironment.PRODUKCE)
        assertEquals(StavSouboru.EXISTUJE, PredkontrolaDb.proved(f.soubory, prod, PokladnaDb.Schema.version))
    }

    /** `Chybi(odlozene)` bez DB: záznamy ani jejich `.tmp` nejsou odložené DB; nic se nesmaže ani nevznikne. */
    @Test
    fun chybiNevypisujeZaznamy() = sCore { adresar ->
        zapisZaznamy(adresar)
        val pred = platforma.vypis(adresar)
        for (p in EetEnvironment.entries) {
            val r = Otevirac(adresar).otevri(p, zalozeni = Zalozeni.NEZAKLADAT)
            assertEquals(OtevreniVysledek.Chybi(emptyList(), false), r, "$p")
        }
        assertEquals(pred, platforma.vypis(adresar))
    }

    /**
     * `nactiVolbuZ` (PRODUKCE): záznamy vedle DB nejsou odložené DB – volba úplná, bez neúplnosti a vyloučení navíc,
     * zpevněné čtení odložených se nespustí.
     */
    @Test
    fun volbaZIgnorujeZaznam() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        val pred = c.volba()
        zapisZaznamy(adresar)
        val po = c.volba()
        assertTrue(po.uplne, "$po")
        assertEquals(pred.vyloucena, po.vyloucena)
        assertEquals(pred.volnaZ, po.volnaZ)
        assertEquals(0, o.neduveryhodnych, "záznam se nečetl jako odložená DB")
        c.zavri()
    }

    /**
     * Snímek před migrací se záznamem v adresáři: vznikne snímek `-v1` (n = 1, záznam nekoliduje), po úspěšné
     * migraci audit nápravy a záznam smazán; `.tmp` záznamu zůstane (není to snímek ani jeho `.tmp`).
     */
    @Test
    fun snimekPredMigraciIgnorujeZaznam() = sCore { adresar ->
        pripravDb(adresar, EetEnvironment.PRODUKCE)
        platforma.zapis(cesta(adresar, prod.neshodaSchematu.nazev), "v1;cas=7;rozdilu=2".encodeToByteArray())
        platforma.zapis(cesta(adresar, prod.neshodaSchematuTmp.nazev), "x".encodeToByteArray())
        val haky = HakyOtevreni(verze = 2, migrace = { d, _, _ -> d.exec("CREATE TABLE test_v2 (a INTEGER)") })
        val ok = assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, haky = haky))
        assertEquals(
            listOf(prod.snimek(1, 1).nazev),
            platforma.vypis(adresar).filter { ".pred-migraci-" in it },
        )
        assertEquals(
            "schema=1;rozdilu=2;zjisteno=7",
            ok.core.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsOne().detail,
        )
        val nazvy = platforma.vypis(adresar)
        assertTrue(prod.neshodaSchematu.nazev !in nazvy)
        assertTrue(prod.neshodaSchematuTmp.nazev in nazvy)
        ok.core.zavri()
    }

    /**
     * Odložení poškozené DB (PRODUKCE, neplatná hlavička) nepřesune ani nesmaže záznam (není pomocný soubor DB);
     * další otevření založí novou DB a provede audit nápravy.
     */
    @Test
    fun odlozeniPoskozeneNechaZaznam() = sCore { adresar ->
        platforma.zapis(cesta(adresar, SouborDb(EetEnvironment.PRODUKCE).nazev), ByteArray(4096) { 1 })
        platforma.zapis(cesta(adresar, prod.neshodaSchematu.nazev), "v1;cas=7;rozdilu=2".encodeToByteArray())
        val o = Otevirac(adresar)
        assertIs<OtevreniVysledek.Poskozena>(o.otevri(EetEnvironment.PRODUKCE))
        assertEquals("v1;cas=7;rozdilu=2", platforma.cti(cesta(adresar, prod.neshodaSchematu.nazev)).decodeToString())
        val c = o.prod()
        assertEquals(
            "schema=1;rozdilu=2;zjisteno=7",
            c.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsOne().detail,
        )
        c.zavri()
    }

    @Test
    fun mapovaniVyjimky() {
        val n = Neshoda(listOf("trigger:a:b"), emptyList(), emptyList())
        for ((ios, ch) in listOf(false to null, true to true, true to null)) {
            assertEquals(
                Mapovani.SchemaNeodpovida(n, 1),
                mapuj(SchemaNeodpovidaException(n, 1, true), ios) { ch },
            )
            assertEquals(
                Mapovani.Odlozit(DuvodPoskozeni.KONTROLA),
                mapuj(SchemaNeodpovidaException(n, 1, false), ios) { ch },
            )
        }
        // zabalená (Android: androidx výjimku z callbacku obalí)
        val obal = IllegalStateException("obal", SchemaNeodpovidaException(n, 1, true))
        assertIs<Mapovani.SchemaNeodpovida>(mapuj(obal, false) { null })
        // zpráva bez názvů objektů
        assertTrue("trigger" !in SchemaNeodpovidaException(n, 1, true).message!!)
    }
}
