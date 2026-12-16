package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Snímek `sqlite_master` čerstvé DB (docs/16 kap. 9, návrh PR 2 kap. 8): zlatý seznam objektů
 * a strukturální kontroly (S2). Běží na JVM, iOS i Androidu; text SQL proti `1.db` jen na JVM
 * (`Schema1DbJvmTest`).
 */
class SchemaSnimekTest {

    @Test
    fun objektyOdpovidajiZlatemuSeznamu() = sCerstvouDb { d ->
        val skutecne = snimekSchematu(d).map { it.klic }
        if (skutecne != ZLATY_SEZNAM_V1) {
            fail(
                "Schéma neodpovídá zlatému seznamu.\nChybí: ${ZLATY_SEZNAM_V1 - skutecne.toSet()}\n" +
                    "Navíc: ${skutecne - ZLATY_SEZNAM_V1.toSet()}\nSkutečný stav:\n" +
                    skutecne.joinToString("\n") { "    \"$it\"," },
            )
        }
    }

    /** S2: žádná konfliktní klauzule v DDL (ON CONFLICT, OR REPLACE …). */
    @Test
    fun zadnaKonfliktniKlauzuleVDdl() = sCerstvouDb { d ->
        val konflikt =
            Regex(
                """\bON\s+CONFLICT\b|\bOR\s+(REPLACE|IGNORE|FAIL|ROLLBACK)\b|\bREPLACE\s+INTO\b""",
                RegexOption.IGNORE_CASE,
            )
        val porusene = snimekSchematu(d).filter { o -> o.sql?.let { konflikt.containsMatchIn(it) } == true }
        assertEquals(emptyList(), porusene.map { it.nazev })
    }

    /** S2: komentář uvnitř CREATE by se uložil do sqlite_master. */
    @Test
    fun zadneKomentareVCreate() = sCerstvouDb { d ->
        val porusene = snimekSchematu(d).filter { o -> o.sqlSurove?.let { "--" in it || "/*" in it } == true }
        assertEquals(emptyList(), porusene.map { it.nazev })
    }

    /**
     * V triggerech jen `SELECT RAISE(ABORT, '…')` s volitelným WHERE, bez DML (rekurze nemůže vzniknout). Jediná
     * výjimka (rozhodnutí autora 14. 12. 2026, docs/25 kap. 0.9 Q2 A): `db_info_instalace_spotreba` – AFTER UPDATE
     * OF instalace, jediný příkaz INSERT do `udalost` (značka spotřebování auditu; `udalost` nemá trigger, který by
     * na INSERT typu `KLON_INSTALACE` zapisoval, takže rekurze nevznikne).
     */
    @Test
    fun triggeryJenSelectRaise() = sCerstvouDb { d ->
        val prikaz = Regex("""^SELECT RAISE\(ABORT, '[^']*'\)( WHERE .+)?$""")
        val zakazane =
            Regex(
                """\b(INSERT|UPDATE|DELETE|REPLACE|DROP|CREATE|ALTER|PRAGMA|ATTACH|IGNORE)\b""",
                RegexOption.IGNORE_CASE,
            )
        val vsechny = snimekSchematu(d).filter { it.typ == "trigger" }
        val spotreba = vsechny.single { it.nazev == "db_info_instalace_spotreba" }.sql!!
        assertTrue(
            spotreba.startsWith("CREATE TRIGGER db_info_instalace_spotreba AFTER UPDATE OF instalace ON db_info "),
            spotreba,
        )
        // přesné WHEN (bezpecak 4): značka jen při skutečné změně instalace
        assertTrue(spotreba.contains(" ON db_info WHEN new.instalace IS NOT old.instalace BEGIN "), spotreba)
        val teloSpotreby = spotreba.substringAfter(" BEGIN ").removeSuffix("END").trim().removeSuffix(";")
        assertTrue(teloSpotreby.startsWith("INSERT INTO udalost (cas, typ, detail) VALUES"), teloSpotreby)
        assertTrue(teloSpotreby.endsWith("'KLON_INSTALACE', 'spotrebovano;instalace')"), teloSpotreby)
        assertEquals(1, Regex("""\b(INSERT|UPDATE|DELETE|REPLACE)\b""").findAll(teloSpotreby).count(), teloSpotreby)
        val triggery = vsechny.filter { it.nazev != "db_info_instalace_spotreba" }
        assertTrue(triggery.isNotEmpty())
        for (t in triggery) {
            val sql = t.sql!!
            assertTrue(sql.startsWith("CREATE TRIGGER ${t.nazev} BEFORE "), "${t.nazev}: jen BEFORE trigger")
            val zacatek = Regex("""\bBEGIN\b""").find(sql) ?: fail("${t.nazev}: chybí BEGIN")
            assertTrue(sql.endsWith("END"), "${t.nazev}: nekončí END")
            val telo = sql.substring(zacatek.range.last + 1, sql.length - "END".length)
            assertTrue(!zakazane.containsMatchIn(telo), "${t.nazev}: zakázané slovo v těle: $telo")
            val prikazy = prikazyTela(telo).map { it.trim() }.filter { it.isNotEmpty() }
            assertTrue(prikazy.isNotEmpty(), "${t.nazev}: prázdné tělo")
            for (p in prikazy) assertTrue(prikaz.matches(p), "${t.nazev}: příkaz není SELECT RAISE(ABORT …): $p")
        }
    }

    /** Příkazy těla triggeru oddělené `;` mimo řetězce '…' (literál smí `;` obsahovat, např. GLOB třídy znaků). */
    private fun prikazyTela(telo: String): List<String> {
        val v = mutableListOf<String>()
        val b = StringBuilder()
        var vRetezci = false
        for (z in telo) {
            if (z == '\'') vRetezci = !vRetezci
            if (z == ';' && !vRetezci) {
                v += b.toString()
                b.clear()
            } else {
                b.append(z)
            }
        }
        v += b.toString()
        return v
    }

    @Test
    fun integritaACiziKlice() = sCerstvouDb { d ->
        assertEquals(listOf("ok"), d.pragma("PRAGMA integrity_check", 1))
        assertEquals(emptyList(), d.pragma("PRAGMA foreign_key_check", 4))
    }

    /** Cíl každého FK je PK nebo UNIQUE bez podmínky (jinak SQLite hlásí chybu až při DML). */
    @Test
    fun cileCizichKlicuJsouKlice() = sCerstvouDb { d ->
        val tabulky = snimekSchematu(d).filter { it.typ == "table" }.map { it.nazev }
        var pocet = 0
        for (t in tabulky) {
            // id|seq|table|from|to
            val fk = d.pragma("PRAGMA foreign_key_list($t)", 5).map { it.split("|") }
            for ((_, sloupce) in fk.groupBy { it[0] }) {
                val cil = sloupce.first()[2]
                val cilove = sloupce.sortedBy { it[1].toInt() }.map { it[4] }
                val klice = kliceTabulky(d, cil)
                val shoda = if (cilove.all { it == "∅" }) {
                    klice.first().size == sloupce.size
                } else {
                    klice.any { it == cilove.toSet() }
                }
                assertTrue(shoda, "FK $t → $cil$cilove: cíl není PK ani UNIQUE")
                pocet++
            }
        }
        // docs/35 kap. 3: + vydana_uctenka → trzba, polozka a rezervace_polozka → predvolba
        assertEquals(12, pocet, "počet FK ve schématu v1")
    }

    /** Množiny sloupců klíčů tabulky: první = PK, pak UNIQUE indexy bez podmínky. */
    private fun kliceTabulky(d: SqlDriver, t: String): List<Set<String>> {
        // cid|name|type|notnull|dflt_value|pk
        val pk = d.pragma("PRAGMA table_info($t)", 6).map { it.split("|") }.filter { it[5] != "0" }
            .sortedBy { it[5].toInt() }.map { it[1] }.toSet()
        // seq|name|unique|origin|partial
        val unikatni = d.pragma("PRAGMA index_list($t)", 5).map { it.split("|") }
            .filter { it[2] == "1" && it[4] == "0" }
            .map { i -> d.pragma("PRAGMA index_info(${i[1]})", 3).map { it.split("|")[2] }.toSet() }
        return listOf(pk) + unikatni
    }

    private fun sCerstvouDb(blok: (SqlDriver) -> Unit) = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij(blok)
    }
}
