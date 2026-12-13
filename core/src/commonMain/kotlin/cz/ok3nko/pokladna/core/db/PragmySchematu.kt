package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/**
 * Pravidlo #26 (docs/16 kap. 3.5 krok 4, rozhodnutí autora 13. 12. 2026): pragmy nad schématem
 * (`table_info`, `index_list`, `foreign_key_list`, `foreign_key_check`, `quick_check`,
 * `integrity_check` …) se v produkci čtou **jen uvnitř transakce** – na Androidu tak na primárním
 * spojení poolu, iOS na spojení pro zápis, JVM na spojení připnutém k vláknu.
 *
 * Důvod: na Androidu 12 (SQLite 3.32) vrací tyto pragmy na čtecím spojení WAL po DDL na jiném spojení
 * (založení, migrace) výsledek podle zastaralého schématu (`table_info` prázdné, `foreign_key_check`
 * falešně bez porušení). Ověřeno na AVD `Pokladna_API_31`.
 *
 * Výjimky čekající na rozhodnutí autora (docs/22, oponent V1): kontrola na pozadí
 * (`PokladnaCore.spustKontroluNaPozadi`) a [CteciDb.integrityCheck] tento pomocník nepoužívají.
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

    /** `PRAGMA integrity_check(10)` uvnitř transakce = jediný řádek `ok`. */
    fun integrityCheckOk(d: SqlDriver): Boolean =
        radky(d, "PRAGMA integrity_check(10)", 1).map { it[0] } == listOf("ok")
}
