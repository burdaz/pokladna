package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Výčty v Kotlinu = literály CHECK `IN (…)` v `sqlite_master`; každý kód projde, cizí hodnota selže. */
class VycetCheckTest {

    private data class Sloupec(val tabulka: String, val sloupec: String, val kody: Set<String>)

    private fun kody(e: List<KodDb>) = e.map { it.kod }.toSet()

    private val sloupce = listOf(
        Sloupec("trzba", "stav_eet", kody(StavEet.entries)),
        Sloupec("trzba", "typ", kody(TypTrzby.entries)),
        Sloupec("trzba", "prostredi", EetEnvironment.entries.map { it.kodDb }.toSet()),
        Sloupec("cislo_dokladu", "ucel", kody(UcelCisla.entries)),
        Sloupec("cislo_dokladu", "stav", kody(StavCisla.entries)),
        Sloupec("cislo_dokladu", "duvod_propadnuti", kody(DuvodPropadnuti.entries)),
        Sloupec("pokus_odeslani", "spoustec", kody(Spoustec.entries)),
        Sloupec("pokus_odeslani", "stav", kody(StavPokusu.entries)),
        Sloupec("pokus_odeslani", "duvod", kody(DuvodPokusu.entries)),
        Sloupec("udalost", "typ", kody(TypUdalosti.entries)),
    )

    @Test
    fun kodyOdpovidajiCheck() = sDb { t ->
        val ddl = snimekSchematu(t.d).filter { it.typ == "table" }.associate { it.nazev to it.sql!! }
        for (s in sloupce) {
            val m = Regex("""\b${s.sloupec} IN \(([^)]*)\)""").find(ddl.getValue(s.tabulka))
                ?: error("CHECK IN pro ${s.tabulka}.${s.sloupec} nenalezen")
            val literaly = Regex("""'([^']*)'""").findAll(m.groupValues[1]).map { it.groupValues[1] }.toSet()
            assertEquals(s.kody, literaly, "${s.tabulka}.${s.sloupec}")
        }
        assertEquals(20, DuvodPokusu.entries.size)
        assertEquals(23, TypUdalosti.entries.size)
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
        val r = t.cisloRadek()
        t.selze(
            "INSERT INTO cislo_dokladu (${r.keys.joinToString()}) VALUES (${(r + ("ucel" to "'JINY'")).values.joinToString()})",
            "cislo_dokladu",
        )
        t.selze(
            "INSERT INTO cislo_dokladu (${r.keys.joinToString()}) VALUES (${(r + ("stav" to "'JINY'")).values.joinToString()})",
            "cislo_dokladu",
        )
        t.selze("UPDATE cislo_dokladu SET duvod_propadnuti = 'JINY' WHERE stav = 'PROPADLO'", "cislo_dokladu")
    }

    @Test
    fun kodyTrzbyProjdou() {
        for (p in EetEnvironment.entries) {
            sDb(p) { t ->
                val prodej = t.trzba()
                t.storno(prodej, -100)
                t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $prodej")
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
        // každý důvod ve stavu své skupiny (CHECK konzistence pokusu, docs/16 kap. 5.2)
        val trzba = t.trzba()
        for (dv in DuvodPokusu.entries) {
            val p = t.pokus(trzba)
            when (val s = stavDuvodu(dv)) {
                StavPokusu.LOKALNI_CHYBA -> t.lokalniChyba(p, dv)
                else -> t.ukonci(p, s, dv)
            }
        }
        assertEquals(20L, t.pocet("pokus_odeslani", "trzba_id = $trzba AND duvod IS NOT NULL"))
        val p = t.pokus(t.trzba())
        t.selze("UPDATE pokus_odeslani SET stav = 'JINY', ukonceno = 1 WHERE id = $p", "pokus_odeslani")
        t.selze(
            "UPDATE pokus_odeslani SET stav = 'LOKALNI_CHYBA', duvod = 'JINY', ukonceno = 1 WHERE id = $p",
            "pokus_odeslani",
        )
        val r = t.pokusRadek(t.trzba())
        t.selze(
            "INSERT INTO pokus_odeslani (${r.keys.joinToString()}) VALUES (${(r + ("spoustec" to "'JINY'")).values.joinToString()})",
            "pokus_odeslani",
        )
    }

    private fun stavDuvodu(d: DuvodPokusu): StavPokusu = when (d) {
        DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY, DuvodPokusu.KLIC_CHYBI, DuvodPokusu.PODPIS, DuvodPokusu.VELIKOST,
        DuvodPokusu.SESTAVENI, DuvodPokusu.ZASTARALA,
        -> StavPokusu.LOKALNI_CHYBA

        DuvodPokusu.POK_NEPLATNY, DuvodPokusu.DAT_PRIJ_NEPLATNY, DuvodPokusu.STRUKTURA, DuvodPokusu.UUID_NESOUHLASI,
        DuvodPokusu.TEST_PRIZNAK, DuvodPokusu.OVERENI_V_OSTREM,
        -> StavPokusu.NEPLATNA_ODPOVED

        DuvodPokusu.FAULT_SERVER -> StavPokusu.DOCASNA_CHYBA

        DuvodPokusu.FAULT_CLIENT -> StavPokusu.ODMITNUTO

        DuvodPokusu.TIMEOUT, DuvodPokusu.SIT, DuvodPokusu.HTTP, DuvodPokusu.REDIRECT, DuvodPokusu.NENI_XML,
        DuvodPokusu.TELO_PRILIS_VELKE,
        -> StavPokusu.NEDORUCENO
    }

    @Test
    fun kodyUdalostiProjdou() = sDb { t ->
        // test CHECK výčtu: OPRAVA_PLATBY bez platného detailu by jinak odmítl trigger oprava_platby_jednou (Q1 A)
        t.sql("DROP TRIGGER oprava_platby_jednou")
        for (typ in TypUdalosti.entries) t.udalost(typ)
        assertEquals(23L, t.pocet("udalost"))
        t.odmitneSql("CHECK constraint failed", "INSERT INTO udalost (cas, typ) VALUES (1, 'JINY')", "udalost")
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
    }

    private enum class Dvojity(override val kod: String) : KodDb { A("X"), B("X") }
}
