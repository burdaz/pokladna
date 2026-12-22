package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.PokladnaCore

// Skutečný SQLITE_FULL bez zaplnění disku: `PRAGMA max_page_count` platí jen pro spojení, proto se nastavuje
// uvnitř transakce na zapisujícím spojení. Vkládá se do pomocné tabulky bez triggerů a indexů: SQLite pak nemá
// statement journal a po FULL vrátí celou transakci sám. Je to horší z obou průběhů (selže i ROLLBACK); na zařízení
// je ve WAL pravděpodobnější chyba až při COMMIT, kdy se stránky zapisují do souboru -wal.

/** Pomocná tabulka mimo schéma: dokud existuje, DB nejde znovu otevřít ani zálohovat (otisk schématu nesedí). */
internal fun SqlDriver.pripravPlnyDisk() = exec("CREATE TABLE zaplneni (x BLOB)")

/** Uvnitř transakce: limit na aktuální velikost (SQLite menší hodnotu zvýší) a zápis, který se nevejde. */
internal fun SqlDriver.zaplnDisk() {
    omezStranky(1)
    exec("INSERT INTO zaplneni VALUES (zeroblob(400000))")
}

/** Uvnitř transakce: zruší limit na zapisujícím spojení (iOS a Android ho drží i po transakci). */
internal fun SqlDriver.uvolniDisk() = omezStranky(MAX_STRANEK)

/** Uvolní místo a odstraní pomocnou tabulku (záloha kontroluje otisk schématu). */
internal suspend fun PokladnaCore.uvolniDisk() = zapis.zapis {
    driver.uvolniDisk()
    driver.exec("DROP TABLE zaplneni")
}

private fun SqlDriver.omezStranky(n: Long) {
    dotazLong("PRAGMA max_page_count = $n")
}

private const val MAX_STRANEK = 1_073_741_823L
