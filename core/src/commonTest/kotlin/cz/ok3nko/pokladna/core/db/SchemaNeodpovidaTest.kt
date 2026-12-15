package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Reakce na neshodu otisku schématu (docs/32 kap. 5.3, 5.5): PRODUKCE = `SchemaNeodpovida` bez zápisu a se záznamem
 * mimo DB, PLAYGROUND = cesta poškození, audit po nápravě. Rozsáhlou sadu doplní tester.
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

    @Test
    fun auditPoNapraveASmazaniZaznamu() = sCore { adresar ->
        val sql = pozmen(adresar, prod)
        val o = Otevirac(adresar)
        assertIs<OtevreniVysledek.SchemaNeodpovida>(o.otevri(prod))
        val cas = o.hodiny.ted()
        assertTrue(platforma.existuje(zaznam(adresar, prod)))
        prime(adresar, prod) { it.exec(sql) }
        o.hodiny.posun(60)
        val core = assertIs<OtevreniVysledek.Ok>(o.otevri(prod)).core
        val u = core.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsOne()
        assertEquals("schema=1;rozdilu=1;zjisteno=$cas", u.detail)
        assertFalse(platforma.existuje(zaznam(adresar, prod)), "záznam po auditu smazán")
        core.zavri()
        // bez záznamu už audit nevzniká
        val core2 = assertIs<OtevreniVysledek.Ok>(o.otevri(prod)).core
        val pocet = core2.db.udalostQueries.pocetTypuOd(TypUdalosti.POSKOZENI_NEPOTVRZENO, 0).executeAsOne()
        assertEquals(1L, pocet)
    }

    @Test
    fun neplatnyZaznamPriNapraveAuditujeBezPodrobnosti() = sCore { adresar ->
        pripravDb(adresar, prod)
        platforma.zapis(zaznam(adresar, prod), "cokoli\u0000\n".encodeToByteArray())
        val core = assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(prod)).core
        val u = core.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsOne()
        assertEquals("schema=1", u.detail)
        assertFalse(platforma.existuje(zaznam(adresar, prod)))
    }

    @Test
    fun existenceZaznamuNepreskociKontroluOtisku() = sCore { adresar ->
        pozmen(adresar, prod)
        platforma.zapis(zaznam(adresar, prod), "v1;cas=5;rozdilu=3".encodeToByteArray())
        assertIs<OtevreniVysledek.SchemaNeodpovida>(Otevirac(adresar).otevri(prod))
        assertEquals("v1;cas=5;rozdilu=3", textZaznamu(adresar))
    }

    /** Hák před migrací: zmrazená vydaná verze s neshodou → žádná migrace, žádný snímek, driver zavřený. */
    @Test
    fun neshodaPredMigraciMigraciNespusti() = sCore { adresar ->
        pozmen(adresar, prod)
        var migrovano = 0
        val otisky = mapOf(1L to OTISKY.getValue(1L), 2L to OTISKY.getValue(1L))
        val haky = HakyOtevreni(verze = 2, migrace = { _, _, _ -> migrovano++ }, otisky = otisky)
        assertEquals(OtevreniVysledek.SchemaNeodpovida(1, 1), Otevirac(adresar).otevri(prod, haky = haky))
        assertEquals(0, migrovano)
        assertEquals(emptyList(), platforma.vypis(adresar).filter { ".pred-migraci-" in it })
        assertEquals(1L, prime(adresar, prod) { it.userVersion() })
    }
}
