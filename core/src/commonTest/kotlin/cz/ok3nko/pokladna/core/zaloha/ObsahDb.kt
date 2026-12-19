package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.NazevSouboru

/** Obsah celé DB pro porovnání: schéma, `user_version` a všechny tabulky včetně `rowid` (docs/41 kap. 4.1). */
internal class ObsahDb(
    val schema: List<List<String?>>,
    val verze: String?,
    val tabulky: Map<String, List<List<String?>>>,
) {
    companion object {
        /** Obsah DB [n] v úložišti [u] (čtení jen pro čtení); sloupce přes `quote()` (BLOB, NULL a typy bez ztráty). */
        fun precti(u: UlozisteDb, n: NazevSouboru): ObsahDb = u.otevriJenProCteni(n).use { s ->
            val schema = s.dotaz("SELECT type, name, tbl_name, sql FROM sqlite_master ORDER BY type, name")
            val nazvy = s.dotaz(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name <> 'android_metadata' " +
                    "AND name NOT LIKE 'sqlite_stat%' ORDER BY name",
            ).map { it[0]!! }
            val tabulky = nazvy.associateWith { t ->
                val sloupce = s.dotaz("PRAGMA table_info($t)").map { it[1]!! }
                val vyber = sloupce.joinToString("") { ", quote($it)" }
                s.dotaz("SELECT rowid$vyber FROM $t ORDER BY rowid")
            }
            ObsahDb(schema, s.dotaz("PRAGMA user_version").single().single(), tabulky)
        }
    }
}
