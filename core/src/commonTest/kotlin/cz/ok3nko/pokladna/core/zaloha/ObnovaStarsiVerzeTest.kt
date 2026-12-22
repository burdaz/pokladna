package cz.ok3nko.pokladna.core.zaloha

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.FALESNA_VERZE
import cz.ok3nko.pokladna.core.db.HakyOtevreni
import cz.ok3nko.pokladna.core.db.OTISKY
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.OtiskSchematu
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.SchemaKodu
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.VERZE_KODU
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Obnova zálohy se starším schématem (docs/48 kap. 4.1): kód zná falešnou verzi [FALESNA_VERZE] (nová tabulka a
 * vyměněný trigger), záloha je starší. Vstupem je zlatá záloha v1 ([ZlataZalohaV1]) nebo DB ve verzi kódu.
 * Na iOS (balení stub) se přeskočí.
 */
@OptIn(ExperimentalEncodingApi::class)
class ObnovaStarsiVerzeTest {
    private val pg = EetEnvironment.PLAYGROUND
    private val s = SouborDb(pg)

    private val tabulka = "CREATE TABLE test_v2 (a INTEGER)"
    private val trigger = "CREATE TRIGGER rada_nemazat BEFORE DELETE ON ciselna_rada\n" +
        "WHEN old.posledni > 0 BEGIN SELECT RAISE(ABORT, 'radu nelze smazat'); END"

    private val otisky = OTISKY + (
        FALESNA_VERZE to OTISKY.getValue(VERZE_KODU) + mapOf(
            "table:test_v2:test_v2" to setOf(OtiskSchematu.otisk(tabulka)),
            "trigger:rada_nemazat:ciselna_rada" to setOf(OtiskSchematu.otisk(trigger)),
        )
        )

    private fun migruj(d: SqlDriver, z: Long) {
        if (z < VERZE_KODU) PokladnaDb.Schema.migrate(d, z, VERZE_KODU).value
        d.exec(tabulka)
        d.exec("DROP TRIGGER rada_nemazat")
        d.exec(trigger)
    }

    private val schema = SchemaKodu(FALESNA_VERZE, otisky) { d, z, _ -> migruj(d, z) }

    private fun zlata() = Base64.decode(ZlataZalohaV1.CASTI.joinToString(""))

    private fun obnova(adresar: String, schema: SchemaKodu = this.schema, hak: (String) -> Unit = {}) = ObnovaZalohyDb(
        platforma.uloziste(adresar),
        pg,
        FakeHodiny(CAS_ZALOHY),
        0,
        null,
        hakVymeny = hak,
        schemaKodu = schema,
    )

    private fun podporovano(adresar: String) = platforma.uloziste(adresar).baleni.podporovano

    /** ZIP z DB ve verzi kódu po úpravě [uprav]; manifest hlásí [schema]. */
    private fun zip(schema: Long = VERZE_KODU, uprav: (TestDb) -> Unit = {}): ByteArray {
        val a = platforma.novyAdresar()
        try {
            pripravDb(a, pg) { t ->
                naplnVsechnyTabulky(t)
                uprav(t)
            }
            return zabalDb(a, schema = schema)
        } finally {
            platforma.smaz(a)
        }
    }

    private fun dotaz(adresar: String, sql: String): List<String> =
        platforma.uloziste(adresar).otevriJenProCteni(s.db).use { c ->
            c.dotaz(sql).map { r -> r.joinToString("|") }
        }

    private suspend fun kodNacteni(zip: ByteArray, schema: SchemaKodu = this.schema): String {
        val novy = platforma.novyAdresar()
        try {
            val kod = kodVysledku(obnova(novy, schema).nacti(zip))
            assertEquals(emptySet(), platforma.vypis(novy), "po odmítnutí nezůstane kopie")
            return kod
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Prázdný telefon s provozní DB (verze kódu). */
    private suspend fun telefon(): String {
        val a = platforma.novyAdresar()
        assertIs<OtevreniVysledek.Ok>(Otevirac(a, FakeHodiny(CAS_ZALOHY)).otevri()).core.zavri()
        return a
    }

    @Test
    fun zlataZalohaV1SeObnoviDoNovejsiVerze() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val zip = zlata()
        val puvodni = platforma.novyAdresar()
        platforma.zapis("$puvodni/${s.nazev}", platforma.uloziste(a).baleni.rozbalDb(zip))
        val dataSql = "SELECT id, porad_cis, data_xml FROM trzba ORDER BY id"
        val data = dotaz(puvodni, dataSql)
        val instalace = dotaz(puvodni, "SELECT instalace FROM db_info")
        platforma.smaz(puvodni)

        val o = obnova(a)
        val n = o.nahled(zip)
        assertEquals(1L, n.schema)
        assertEquals(4L, n.pocetTrzeb)
        assertEquals(2L, n.ceka)
        val v = o.obnov(n.token)
        val hodnota = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v, kodVysledku(v)).hodnota
        assertEquals(1, hodnota.propadlychQr)

        assertEquals(listOf("$FALESNA_VERZE"), dotaz(a, "PRAGMA user_version"))
        assertEquals(data, dotaz(a, dataSql), "Data tržeb se nemění")
        assertTrue(instalace != dotaz(a, "SELECT instalace FROM db_info"), "nová instalace")
        // audit obnovy je poslední před změnou instalace (tu zapisuje trigger jako KLON_INSTALACE), migrace je dřív
        val udalosti = dotaz(a, "SELECT typ FROM udalost ORDER BY id")
        assertEquals(listOf("OBNOVA_ZALOHY", "KLON_INSTALACE"), udalosti.takeLast(2))
        assertTrue("MIGRACE" in udalosti.dropLast(2), "$udalosti")
        assertEquals(
            listOf("z=1;na=$FALESNA_VERZE;snimek=zaloha"),
            dotaz(a, "SELECT detail FROM udalost WHERE typ = 'MIGRACE'"),
        )
        assertEquals(listOf("0"), dotaz(a, "SELECT count(*) FROM cislo_dokladu WHERE stav = 'REZERVOVANO'"))
        val bezPokusu = "SELECT count(*) FROM trzba t WHERE stav_eet = 'CEKA' " +
            "AND NOT EXISTS (SELECT 1 FROM pokus_odeslani p WHERE p.trzba_id = t.id)"
        assertEquals(listOf("0"), dotaz(a, bezPokusu), "čekající tržba má umělý pokus")
        assertEquals(emptyList(), platforma.vypis(a).filter { "pred-migraci" in it || ".obnova.tmp" in it })

        // běžné otevření kódem nové verze: otisk sedí, migrace už neběží
        val haky = HakyOtevreni(FALESNA_VERZE, migrace = { _, _, _ -> error("nemá migrovat") }, otisky = otisky)
        val r = Otevirac(a, FakeHodiny(CAS_ZALOHY)).otevri(zalozeni = Zalozeni.NEZAKLADAT, haky = haky)
        val c = assertIs<OtevreniVysledek.Ok>(r).core
        assertEquals(4L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        c.zavri()
    }

    /** Záloha verze kódu (a kód téže verze) se nemigruje: žádný audit `MIGRACE`, stejné schéma jako dřív. */
    @Test
    fun aktualniVerzeSeNemigruje() = sCore { a ->
        if (!podporovano(a)) return@sCore
        val o = obnova(a, SchemaKodu(migrace = { _, _, _ -> error("nemá migrovat") }))
        val n = o.nahled(zip())
        val v = o.obnov(n.token)
        assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v, kodVysledku(v))
        assertEquals(listOf("$VERZE_KODU"), dotaz(a, "PRAGMA user_version"))
        assertEquals(listOf("0"), dotaz(a, "SELECT count(*) FROM udalost WHERE typ = 'MIGRACE'"))
    }

    @Test
    fun verzeAOtiskMusiSedet() = sCore { a ->
        if (!podporovano(a)) return@sCore
        assertEquals("Ok", kodVysledku(obnova(a).nacti(zip())), "základ bez zásahu projde")
        // změněný trigger ve starší verzi
        assertEquals("schema", kodNacteni(zip { it.sql("DROP TRIGGER rada_nemazat") }))
        val zmeneny = zip {
            it.sql("DROP TRIGGER rada_nemazat")
            it.sql(trigger)
        }
        assertEquals("schema", kodNacteni(zmeneny), "trigger novější verze ve starší DB")
        // user_version ≠ manifest, oběma směry
        assertEquals("verze", kodNacteni(zip(schema = FALESNA_VERZE)))
        val vydavana: (TestDb) -> Unit = { it.sql("PRAGMA user_version = $FALESNA_VERZE") }
        assertEquals("verze", kodNacteni(zip(uprav = vydavana)))
        // user_version i manifest novější, schéma starší
        assertEquals("schema", kodNacteni(zip(FALESNA_VERZE, vydavana)))
        // starší verze bez otisku a verze novější než kód
        val bezOtisku = SchemaKodu(FALESNA_VERZE, otisky - VERZE_KODU, schema.migrace)
        assertEquals("schema", kodNacteni(zip(), bezOtisku))
        assertEquals("NovejsiVerze", kodNacteni(zip(schema = FALESNA_VERZE + 1)))
    }

    /** Chyba před výměnou v kterémkoli kroku: provozní DB bajtově beze změny, `.tmp` pryč, další pokus projde. */
    @Test
    fun chybaMigraceNezmeniProvozniDb() = sCore { x ->
        if (!podporovano(x)) return@sCore
        val zip = zlata()
        val pada = SchemaKodu(FALESNA_VERZE, otisky) { d, z, _ ->
            migruj(d, z)
            error("migrace selhala")
        }
        val jineSchema = SchemaKodu(FALESNA_VERZE, otisky) { d, _, _ -> d.exec(tabulka) }
        fun hak(krok: String): (String) -> Unit = { if (it == krok) error("pád $krok") }
        val pripady = listOf<Triple<String, SchemaKodu, (String) -> Unit>>(
            Triple("migrace hodí výjimku", pada) {},
            Triple("výsledek migrace neodpovídá otisku", jineSchema) {},
            Triple("před přípravou", schema, hak("pred-priprava")),
            Triple("po přípravě", schema, hak("po-priprava")),
        )
        for ((popis, sch, hak) in pripady) {
            val a = telefon()
            try {
                val pred = platforma.cti("$a/${s.nazev}")
                val o = obnova(a, sch, hak)
                val v = o.obnov(o.nahled(zip).token)
                assertIs<ObnovaVysledek.Chyba>(v, "$popis: ${kodVysledku(v)}")
                assertContentEquals(pred, platforma.cti("$a/${s.nazev}"), popis)
                // čtení evidence smí nechat vedle DB prázdný -wal a -shm, nic jiného
                val navic = platforma.vypis(a) - setOf(s.nazev, "${s.nazev}-wal", "${s.nazev}-shm")
                assertEquals(emptySet(), navic, popis)
                if (platforma.existuje("$a/${s.nazev}-wal")) {
                    assertEquals(0, platforma.cti("$a/${s.nazev}-wal").size, "$popis: -wal")
                }

                val druha = obnova(a)
                val v2 = druha.obnov(druha.nahled(zip).token)
                assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v2, "$popis: ${kodVysledku(v2)}")
                assertEquals(listOf("$FALESNA_VERZE"), dotaz(a, "PRAGMA user_version"), popis)
            } finally {
                platforma.smaz(a)
            }
        }
    }
}
