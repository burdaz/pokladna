package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.KodDb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Výčty v Kotlinu = literály v `sqlite_master`: stabilní výčty v CHECK `IN (…)`, často měněné (O11 [F2], docs/28
 * kap. 3.3) ve vyměnitelných triggerech `new.<sloupec> NOT IN (…)` pro INSERT i UPDATE. Každý kód projde, cizí selže.
 */
class VycetCheckTest {

    private data class Sloupec(val tabulka: String, val sloupec: String, val kody: Set<String>)

    /** Výčet v triggerech [triggery] (všechny se stejným seznamem); sloupec už nemá CHECK `IN`. */
    private data class VTriggeru(
        val tabulka: String,
        val sloupec: String,
        val kody: Set<String>,
        val triggery: List<String>,
    )

    private fun kody(e: List<KodDb>) = e.map { it.kod }.toSet()

    private fun literaly(seznam: String) = Regex("""'([^']*)'""").findAll(seznam).map { it.groupValues[1] }.toSet()

    private val sloupce = listOf(
        Sloupec("trzba", "stav_eet", kody(StavEet.entries)),
        Sloupec("trzba", "typ", kody(TypTrzby.entries)),
        Sloupec("trzba", "prostredi", EetEnvironment.entries.map { it.kodDb }.toSet()),
        Sloupec("cislo_dokladu", "ucel", kody(UcelCisla.entries)),
        Sloupec("cislo_dokladu", "stav", kody(StavCisla.entries)),
        Sloupec("pokus_odeslani", "stav", kody(StavPokusu.entries)),
        // docs/35 kap. 3.4, oponent D1: enum portu docs/34; typ AS KanalUctenky přidá PR B
        Sloupec("vydana_uctenka", "kanal", kody(KanalUctenky.entries)),
    )

    private val vTriggerech = listOf(
        VTriggeru(
            "cislo_dokladu",
            "duvod_propadnuti",
            kody(DuvodPropadnuti.entries),
            listOf("cislo_propadnuti_i", "cislo_propadnuti_u"),
        ),
        VTriggeru("pokus_odeslani", "spoustec", kody(Spoustec.entries), listOf("pokus_spoustec_i", "pokus_spoustec_u")),
        VTriggeru("pokus_odeslani", "duvod", kody(DuvodPokusu.entries), listOf("pokus_vysledek_i", "pokus_vysledek_u")),
        VTriggeru("udalost", "typ", kody(TypUdalosti.entries), listOf("udalost_typ_i", "udalost_typ_u")),
        VTriggeru("trzba", "duvod_bez_vazby", kody(DuvodBezVazby.entries), listOf("trzba_storno")),
    )

    @Test
    fun kodyOdpovidajiCheck() = sDb { t ->
        val ddl = snimekSchematu(t.d).filter { it.typ == "table" }.associate { it.nazev to it.sql!! }
        for (s in sloupce) {
            val m = Regex("""\b${s.sloupec} IN \(([^)]*)\)""").find(ddl.getValue(s.tabulka))
                ?: error("CHECK IN pro ${s.tabulka}.${s.sloupec} nenalezen")
            assertEquals(s.kody, literaly(m.groupValues[1]), "${s.tabulka}.${s.sloupec}")
        }
    }

    @Test
    fun kodyOdpovidajiTriggerum() = sDb { t ->
        val objekty = snimekSchematu(t.d)
        val ddl = objekty.filter { it.typ == "table" }.associate { it.nazev to it.sql!! }
        val triggery = objekty.filter { it.typ == "trigger" }.associate { it.nazev to it }
        for (s in vTriggerech) {
            // přesunutý výčet už není v CHECK tabulky (jinak by výměna triggeru nestačila)
            assertNull(Regex("""\b${s.sloupec} IN \(""").find(ddl.getValue(s.tabulka)), "${s.tabulka}.${s.sloupec}")
            for (nazev in s.triggery) {
                val tr = triggery[nazev] ?: error("trigger $nazev chybí")
                assertEquals(s.tabulka, tr.tabulka, nazev)
                val m = Regex("""\bnew\.${s.sloupec} NOT IN \(([^)]*)\)""").find(tr.sql!!)
                    ?: error("NOT IN pro ${s.sloupec} v $nazev nenalezen")
                assertEquals(s.kody, literaly(m.groupValues[1]), "$nazev: ${s.sloupec}")
            }
        }
        // INSERT i UPDATE (bz 5); trzba_storno jen INSERT (sloupce storna hlídá trzba_data_nemenna)
        for (s in vTriggerech.filter { it.triggery.size == 2 }) {
            assertTrue(
                triggery.getValue(s.triggery[0]).sql!!.contains(" BEFORE INSERT ON ${s.tabulka} "),
                s.triggery[0],
            )
            assertTrue(
                triggery.getValue(s.triggery[1]).sql!!.contains(" BEFORE UPDATE ON ${s.tabulka} "),
                s.triggery[1],
            )
        }
        assertEquals(22, DuvodPokusu.entries.size)
        assertEquals(27, TypUdalosti.entries.size)
        assertEquals(9, Spoustec.entries.size)
    }

    /** Skupiny důvodů v konzistenci pokusu (`new.stav = 'X' AND coalesce(new.duvod IN (…)`) = [stavDuvodu]. */
    @Test
    fun skupinyDuvoduVTriggeru() = sDb { t ->
        val triggery = snimekSchematu(t.d).filter { it.typ == "trigger" }.associate { it.nazev to it.sql!! }
        for (nazev in listOf("pokus_vysledek_i", "pokus_vysledek_u")) {
            val sql = triggery.getValue(nazev)
            val skupiny = Regex("""new\.stav = '([A-Z_]+)' AND coalesce\(new\.duvod IN \(([^)]*)\)""").findAll(sql)
                .associate { it.groupValues[1] to literaly(it.groupValues[2]) }
            val ocekavane = DuvodPokusu.entries.groupBy { stavDuvodu(it) }.mapValues { (_, d) -> kody(d) }
            for (s in listOf(StavPokusu.NEDORUCENO, StavPokusu.LOKALNI_CHYBA, StavPokusu.NEPLATNA_ODPOVED)) {
                assertEquals(ocekavane.getValue(s), skupiny.getValue(s.kod), "$nazev: ${s.kod}")
            }
            assertEquals(setOf("NEDORUCENO", "LOKALNI_CHYBA", "NEPLATNA_ODPOVED"), skupiny.keys, nazev)
            assertTrue(sql.contains("new.duvod IS 'FAULT_CLIENT'"), nazev)
            assertTrue(sql.contains("new.duvod IS 'FAULT_SERVER'"), nazev)
        }
    }

    @Test
    fun kodyCislaProjdou() = sDb { t ->
        for (u in UcelCisla.entries) t.cislo(u)
        t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        for (dv in DuvodPropadnuti.entries) {
            val porad = t.d.dotazString("SELECT porad_cis FROM cislo_dokladu WHERE stav = 'REZERVOVANO'")!!
            t.db.ciselnaRadaQueries.propadnout(t.cas, dv, porad)
            if (dv != DuvodPropadnuti.entries.last()) t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        }
        assertEquals(3L, t.pocet("cislo_dokladu", "stav = 'PROPADLO'"))
        // duvod_propadnuti mimo výčet: UPDATE (propadnutí rezervace) i INSERT (cislo_propadnuti_u/_i)
        t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        t.odmitneSql(
            "duvod propadnuti mimo vycet",
            "UPDATE cislo_dokladu SET stav = 'PROPADLO', uzavren = 1, duvod_propadnuti = 'JINY' " +
                "WHERE stav = 'REZERVOVANO'",
            "cislo_dokladu",
        )
        // řádek bez vloženého čísla: další dalsiPoradi by rada_po_jedne odmítl, proto až na konci
        val r = t.cisloRadek()
        t.odmitneSql(
            "duvod propadnuti mimo vycet",
            t.insert(
                "cislo_dokladu",
                r + ("ucel" to "'QR'") + ("stav" to "'PROPADLO'") + ("duvod_propadnuti" to "'JINY'"),
            ),
            "cislo_dokladu",
        )
        t.selze(
            "INSERT INTO cislo_dokladu (${r.keys.joinToString()}) VALUES (${(r + ("ucel" to "'JINY'")).values.joinToString()})",
            "cislo_dokladu",
        )
        t.selze(
            "INSERT INTO cislo_dokladu (${r.keys.joinToString()}) VALUES (${(r + ("stav" to "'JINY'")).values.joinToString()})",
            "cislo_dokladu",
        )
    }

    @Test
    fun kodyTrzbyProjdou() {
        for (p in EetEnvironment.entries) {
            sDb(p) { t ->
                val prodej = t.trzba()
                t.storno(prodej, -100)
                // ODMITNUTA jen s odmítnutým pokusem, zpět jen s auditem (trzba_odmitnuti, trzba_znovu_audit)
                t.ukonci(t.pokus(prodej), StavPokusu.ODMITNUTO)
                t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $prodej")
                t.zasahOdmitnuta(t.auditTrzby(prodej))
                t.sql("UPDATE trzba SET stav_eet = 'CEKA' WHERE id = $prodej")
                t.potvrd(prodej)
                t.selze("UPDATE trzba SET stav_eet = 'JINY' WHERE typ = 'STORNO'", "trzba")
                t.selze(
                    "INSERT INTO trzba (${t.trzbaRadek().keys.joinToString()}) VALUES (${(t.trzbaRadek() + ("typ" to "'JINY'")).values.joinToString()})",
                    "trzba",
                )
                t.selze(
                    "INSERT INTO trzba (${t.trzbaRadek().keys.joinToString()}) VALUES (${(t.trzbaRadek() + ("prostredi" to "'TEST'")).values.joinToString()})",
                    "trzba",
                )
                for (d in DuvodBezVazby.entries) t.stornoBezVazby(-10, d.kod)
                assertEquals(DuvodBezVazby.entries.size.toLong(), t.pocet("trzba", "duvod_bez_vazby IS NOT NULL"))
                assertEquals(
                    kody(DuvodBezVazby.entries),
                    t.d.radky(
                        "SELECT DISTINCT duvod_bez_vazby FROM trzba WHERE duvod_bez_vazby IS NOT NULL",
                        1,
                    ).toSet(),
                )
                t.odmitne("duvod storna bez vazby mimo vycet", "trzba") { t.stornoBezVazby(-10, "JINY") }
            }
        }
    }

    @Test
    fun kodyPokusuProjdou() = sDb { t ->
        for (s in Spoustec.entries) t.pokus(t.trzba(), s)
        for (s in StavPokusu.entries.filter { it != StavPokusu.PROBIHA }) {
            val p = t.pokus(t.trzba())
            val duvod = t.vychoziDuvod(s)
            val pok = if (s == StavPokusu.PRIJATO) pok(t.uuid(p)) else null
            t.ukonci(p, s, duvod, pok, if (pok != null) t.cas else null)
            assertEquals(s.kod, t.d.dotazString("SELECT stav FROM pokus_odeslani WHERE id = $p"))
        }
        // každý důvod ve stavu své skupiny (konzistence pokusu, docs/16 kap. 5.2)
        val trzba = t.trzba()
        for (dv in DuvodPokusu.entries) {
            val p = t.pokus(trzba)
            when (val s = stavDuvodu(dv)) {
                StavPokusu.LOKALNI_CHYBA -> t.lokalniChyba(p, dv)
                else -> t.ukonci(p, s, dv)
            }
        }
        assertEquals(22L, t.pocet("pokus_odeslani", "trzba_id = $trzba AND duvod IS NOT NULL"))
        val p = t.pokus(t.trzba())
        t.selze("UPDATE pokus_odeslani SET stav = 'JINY', ukonceno = 1 WHERE id = $p", "pokus_odeslani")
        t.odmitneSql(
            "duvod pokusu mimo vycet",
            "UPDATE pokus_odeslani SET stav = 'LOKALNI_CHYBA', duvod = 'JINY', ukonceno = 1 WHERE id = $p",
            "pokus_odeslani",
        )
        val r = t.pokusRadek(t.trzba())
        t.odmitneSql(
            "spoustec pokusu mimo vycet",
            t.insert("pokus_odeslani", r + ("spoustec" to "'JINY'")),
            "pokus_odeslani",
        )
        t.odmitneSql(
            "spoustec pokusu mimo vycet",
            t.insert("pokus_odeslani", r + ("spoustec" to "'prodej'")),
            "pokus_odeslani",
        )
        t.odmitneSql("duvod pokusu mimo vycet", t.insert("pokus_odeslani", r + ("duvod" to "'JINY'")), "pokus_odeslani")
    }

    private fun stavDuvodu(d: DuvodPokusu): StavPokusu = when (d) {
        DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY, DuvodPokusu.KLIC_CHYBI, DuvodPokusu.PODPIS, DuvodPokusu.VELIKOST,
        DuvodPokusu.SESTAVENI, DuvodPokusu.ZASTARALA, DuvodPokusu.PRED_ODESLANIM,
        -> StavPokusu.LOKALNI_CHYBA

        DuvodPokusu.POK_NEPLATNY, DuvodPokusu.DAT_PRIJ_NEPLATNY, DuvodPokusu.STRUKTURA, DuvodPokusu.UUID_NESOUHLASI,
        DuvodPokusu.TEST_PRIZNAK, DuvodPokusu.OVERENI_V_OSTREM, DuvodPokusu.PODPIS_NEOVEREN,
        -> StavPokusu.NEPLATNA_ODPOVED

        DuvodPokusu.FAULT_SERVER -> StavPokusu.DOCASNA_CHYBA

        DuvodPokusu.FAULT_CLIENT -> StavPokusu.ODMITNUTO

        DuvodPokusu.TIMEOUT, DuvodPokusu.SIT, DuvodPokusu.HTTP, DuvodPokusu.REDIRECT, DuvodPokusu.NENI_XML,
        DuvodPokusu.TELO_PRILIS_VELKE,
        -> StavPokusu.NEDORUCENO
    }

    @Test
    fun kodyUdalostiProjdou() = sDb { t ->
        // test výčtu: typy se strážním triggerem detailu by bez platného detailu odmítly qr_po_restartu (Q5 A)
        // a udalost_overeni_spojeni (O12) a udalost_certifikat_detail (docs/31 kap. 5.5)
        t.sql("DROP TRIGGER qr_po_restartu")
        t.sql("DROP TRIGGER udalost_overeni_spojeni")
        t.sql("DROP TRIGGER udalost_certifikat_detail")
        t.sql("DROP TRIGGER udalost_certifikat_rez")
        t.sql("DROP TRIGGER udalost_rocni_mazani")
        for (typ in TypUdalosti.entries) t.udalost(typ)
        assertEquals(27L, t.pocet("udalost"))
        assertEquals(kody(TypUdalosti.entries), t.d.radky("SELECT DISTINCT typ FROM udalost", 1).toSet())
        t.odmitneSql("typ udalosti mimo vycet", "INSERT INTO udalost (cas, typ) VALUES (1, 'JINY')", "udalost")
        t.odmitneSql("typ udalosti mimo vycet", "INSERT INTO udalost (cas, typ) VALUES (1, NULL)", "udalost")
    }

    @Test
    fun kodAdapter() {
        val a = KodAdapter(StavPokusu.entries)
        for (s in StavPokusu.entries) assertEquals(s, a.decode(a.encode(s)))
        assertFailsWith<IllegalStateException> { a.decode("JINY") }
        assertFailsWith<IllegalStateException> { a.decode("probiha") }
        assertFailsWith<IllegalArgumentException> { KodAdapter(listOf(Dvojity.A, Dvojity.B)) }
        for (p in EetEnvironment.entries) assertEquals(p, prostrediAdapter.decode(prostrediAdapter.encode(p)))
        assertFailsWith<IllegalStateException> { prostrediAdapter.decode("TEST") }
        tamAZpet(DuvodBezVazby.entries)
        tamAZpet(Spoustec.entries)
        tamAZpet(DuvodPokusu.entries)
        tamAZpet(TypUdalosti.entries)
    }

    private fun <E> tamAZpet(e: List<E>) where E : Enum<E>, E : KodDb {
        val k = KodAdapter(e)
        for (x in e) assertEquals(x, k.decode(k.encode(x)))
    }

    private enum class Dvojity(override val kod: String) : KodDb { A("X"), B("X") }
}
