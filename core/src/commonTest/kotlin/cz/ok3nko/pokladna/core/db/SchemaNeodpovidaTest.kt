package cz.ok3nko.pokladna.core.db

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

    private fun sqlTriggeru(d: app.cash.sqldelight.db.SqlDriver): String =
        d.dotazString("SELECT sql FROM sqlite_master WHERE name = '$trigger'")!!

    /** Zdravou DB prostředí [p] pozmění (`DROP TRIGGER`) a vrátí původní SQL triggeru. */
    private fun pozmen(adresar: String, p: EetEnvironment): String {
        pripravDb(adresar, p)
        var sql = ""
        otevriDb(platforma.tovarna(adresar), SouborDb(p), JenSchema).pouzij { d ->
            sql = sqlTriggeru(d)
            d.exec("DROP TRIGGER $trigger")
        }
        return sql
    }

    private fun opravDb(adresar: String, p: EetEnvironment, sql: String) {
        otevriDb(platforma.tovarna(adresar), SouborDb(p), JenSchema).pouzij { it.exec(sql) }
    }

    private fun pocetUdalosti(adresar: String, p: EetEnvironment): Long =
        otevriDb(platforma.tovarna(adresar), SouborDb(p), JenSchema).pouzij { it.dotazLong("SELECT count(*) FROM udalost")!! }

    private fun zaznam(adresar: String, p: EetEnvironment) = cesta(adresar, SouborDb(p).neshodaSchematu.nazev)

    @Test
    fun produkcePozmenenaDbJeSchemaNeodpovida() = sCore { adresar ->
        pozmen(adresar, EetEnvironment.PRODUKCE)
        val o = Otevirac(adresar)
        val r = o.otevri(EetEnvironment.PRODUKCE)
        assertEquals(OtevreniVysledek.SchemaNeodpovida(PokladnaDb.Schema.version, 1), r)
        val nazvy = platforma.vypis(adresar)
        val db = SouborDb(EetEnvironment.PRODUKCE)
        assertTrue(db.nazev in nazvy)
        assertFalse(db.priznak.nazev in nazvy, "bez příznaku poškození")
        assertEquals(emptyList(), db.odlozeneZVypisu(nazvy), "nic se neodložilo")
        assertEquals("v1;cas=${o.hodiny.ted()};rozdilu=1", platforma.cti(zaznam(adresar, EetEnvironment.PRODUKCE)).decodeToString())
        assertEquals(0L, pocetUdalosti(adresar, EetEnvironment.PRODUKCE), "do DB se nezapsalo")
        // opakované otevření: neshoda trvá, záznam prvního výskytu se nepřepíše
        o.hodiny.posun(100)
        assertIs<OtevreniVysledek.SchemaNeodpovida>(o.otevri(EetEnvironment.PRODUKCE))
        assertEquals("v1;cas=${o.hodiny.ted() - 100};rozdilu=1", platforma.cti(zaznam(adresar, EetEnvironment.PRODUKCE)).decodeToString())
    }

    @Test
    fun playgroundPozmenenaDbJePoskozena() = sCore { adresar ->
        pozmen(adresar, EetEnvironment.PLAYGROUND)
        val r = Otevirac(adresar).otevri(EetEnvironment.PLAYGROUND)
        assertIs<OtevreniVysledek.Poskozena>(r)
        assertFalse(platforma.existuje(zaznam(adresar, EetEnvironment.PLAYGROUND)), "v PG záznam neshody nevzniká")
        assertFalse(platforma.existuje(cesta(adresar, SouborDb(EetEnvironment.PLAYGROUND).nazev)), "DB se odložila")
    }

    @Test
    fun objektNaviCJeNeshoda() = sCore { adresar ->
        pripravDb(adresar, EetEnvironment.PRODUKCE)
        otevriDb(platforma.tovarna(adresar), SouborDb(EetEnvironment.PRODUKCE), JenSchema).pouzij {
            it.exec("CREATE TABLE cizi (a INTEGER)")
        }
        assertEquals(
            OtevreniVysledek.SchemaNeodpovida(PokladnaDb.Schema.version, 1),
            Otevirac(adresar).otevri(EetEnvironment.PRODUKCE),
        )
    }

    @Test
    fun poruchaZapisuZaznamuNezmeniVysledek() = sCore { adresar ->
        pozmen(adresar, EetEnvironment.PRODUKCE)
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
        assertIs<OtevreniVysledek.SchemaNeodpovida>(o.otevri(EetEnvironment.PRODUKCE))
        assertFalse(platforma.existuje(zaznam(adresar, EetEnvironment.PRODUKCE)))
    }

    @Test
    fun auditPoNapraveASmazaniZaznamu() = sCore { adresar ->
        val sql = pozmen(adresar, EetEnvironment.PRODUKCE)
        val o = Otevirac(adresar)
        assertIs<OtevreniVysledek.SchemaNeodpovida>(o.otevri(EetEnvironment.PRODUKCE))
        val cas = o.hodiny.ted()
        assertTrue(platforma.existuje(zaznam(adresar, EetEnvironment.PRODUKCE)))
        opravDb(adresar, EetEnvironment.PRODUKCE, sql)
        o.hodiny.posun(60)
        val core = assertIs<OtevreniVysledek.Ok>(o.otevri(EetEnvironment.PRODUKCE)).core
        val u = core.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsOne()
        assertEquals("schema=1;rozdilu=1;zjisteno=$cas", u.detail)
        assertFalse(platforma.existuje(zaznam(adresar, EetEnvironment.PRODUKCE)), "záznam po auditu smazán")
        core.zavri()
        // bez záznamu už audit nevzniká
        val core2 = assertIs<OtevreniVysledek.Ok>(o.otevri(EetEnvironment.PRODUKCE)).core
        assertEquals(1, core2.db.udalostQueries.pocetTypuOd(TypUdalosti.POSKOZENI_NEPOTVRZENO, 0).executeAsOne().toInt())
    }

    @Test
    fun neplatnyZaznamPriNapraveAuditujeBezPodrobnosti() = sCore { adresar ->
        pripravDb(adresar, EetEnvironment.PRODUKCE)
        platforma.zapis(zaznam(adresar, EetEnvironment.PRODUKCE), "cokoli\u0000\n".encodeToByteArray())
        val core = assertIs<OtevreniVysledek.Ok>(Otevirac(adresar).otevri(EetEnvironment.PRODUKCE)).core
        assertEquals("schema=1", core.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsOne().detail)
        assertFalse(platforma.existuje(zaznam(adresar, EetEnvironment.PRODUKCE)))
    }

    @Test
    fun existenceZaznamuNepreskociKontroluOtisku() = sCore { adresar ->
        pozmen(adresar, EetEnvironment.PRODUKCE)
        platforma.zapis(zaznam(adresar, EetEnvironment.PRODUKCE), "v1;cas=5;rozdilu=3".encodeToByteArray())
        assertIs<OtevreniVysledek.SchemaNeodpovida>(Otevirac(adresar).otevri(EetEnvironment.PRODUKCE))
        assertEquals("v1;cas=5;rozdilu=3", platforma.cti(zaznam(adresar, EetEnvironment.PRODUKCE)).decodeToString())
    }

    /** Hák před migrací: zmrazená vydaná verze s neshodou → žádná migrace, žádný snímek, driver zavřený. */
    @Test
    fun neshodaPredMigraciMigraciNespusti() = sCore { adresar ->
        pozmen(adresar, EetEnvironment.PRODUKCE)
        var migrovano = 0
        val otisky = mapOf(1L to OTISKY.getValue(1L), 2L to OTISKY.getValue(1L))
        val haky = HakyOtevreni(verze = 2, migrace = { _, _, _ -> migrovano++ }, otisky = otisky)
        val r = Otevirac(adresar).otevri(EetEnvironment.PRODUKCE, haky = haky)
        assertEquals(OtevreniVysledek.SchemaNeodpovida(1, 1), r)
        assertEquals(0, migrovano)
        assertEquals(emptyList(), platforma.vypis(adresar).filter { ".pred-migraci-" in it })
        assertEquals(1L, otevriDb(platforma.tovarna(adresar), SouborDb(EetEnvironment.PRODUKCE), JenSchema).pouzij { it.userVersion() })
    }
}
