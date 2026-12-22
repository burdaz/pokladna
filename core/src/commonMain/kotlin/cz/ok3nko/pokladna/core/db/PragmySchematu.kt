package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/**
 * Pravidlo docs/16 kap. 3.5 krok 4 (#26; rozhodnutí autora 13. 12. 2026, varianta A po oponentu V1).
 *
 * **Povinně přes tento pomocník** (čtení uvnitř transakce – Android primární spojení poolu, iOS spojení
 * pro zápis, JVM spojení připnuté k vláknu): `table_info`, `index_list`, `foreign_key_list`,
 * `foreign_key_check`. Důvod: na Androidu 12 (SQLite 3.32) vrací tyto pragmy na čtecím spojení WAL po
 * DDL na jiném spojení (založení, migrace) výsledek podle zastaralého schématu (`table_info` prázdné,
 * `foreign_key_check` falešně bez porušení). Ověřeno na AVD `Pokladna_API_31`.
 *
 * **Výjimka:** `quick_check` a `integrity_check` – ověřují schema cookie a při změně schématu se připraví
 * znovu (na API 31 vrátily správně). Kontrola na pozadí proto zůstává na čtecím spojení bez transakce
 * (transakce by po celou kontrolu blokovala prodej) a čerstvé spojení jen pro čtení po příznaku
 * ([CteciDb.integrityCheck]) transakci nezačíná (Android < 35 by ji na RO spojení začal `BEGIN EXCLUSIVE`
 * → READONLY). Synchronní `quick_check` po migraci (R5, `VZDY_SYNCHRONNE`) běží přes [quickCheckOk] v transakci.
 *
 * **Výjimka pro zálohu (docs/41 kap. 3.2):** `foreign_key_check` nad zálohovým snímkem ([SnimekZalohy]) běží
 * na čerstvém čtecím spojení bez transakce; zastaralé schéma tu nevzniká (spojení je nové a snímek už nikdo
 * nemění). Ověřuje to test se souborem s porušeným cizím klíčem.
 */
internal object PragmySchematu {
    /**
     * Řádky `PRAGMA …` uvnitř transakce; v rozběhnuté transakci se čte přímo (totéž spojení).
     * [sloupcu] = počet čtených sloupců; NULL = `null`.
     */
    fun radky(d: SqlDriver, sql: String, sloupcu: Int): List<List<String?>> {
        require(sql.trimStart().startsWith("PRAGMA ", ignoreCase = true)) { "Jen PRAGMA" }
        require(sloupcu >= 1)
        val cti = {
            d.executeQuery(
                null,
                sql,
                { c ->
                    val v = mutableListOf<List<String?>>()
                    while (c.next().value) v += (0 until sloupcu).map { c.getString(it) }
                    QueryResult.Value(v)
                },
                0,
            ).value
        }
        return if (d.currentTransaction() != null) cti() else vTransakci(d, cti)
    }

    /** `PRAGMA quick_check(10)` uvnitř transakce = jediný řádek `ok` (synchronní kontrola, krok 4). */
    fun quickCheckOk(d: SqlDriver): Boolean = radky(d, "PRAGMA quick_check(10)", 1).map { it[0] } == listOf("ok")

    /** `PRAGMA foreign_key_check` uvnitř transakce = žádný řádek. */
    fun ciziKliceOk(d: SqlDriver): Boolean = radky(d, "PRAGMA foreign_key_check", 1).isEmpty()

    /** `PRAGMA integrity_check(10)` uvnitř transakce = jediný řádek `ok`. */
    fun integrityCheckOk(d: SqlDriver): Boolean =
        radky(d, "PRAGMA integrity_check(10)", 1).map { it[0] } == listOf("ok")
}
