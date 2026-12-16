package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver

/**
 * Textový dump `sqlite_master` (`databases/N.sql`, docs/32 kap. 5.4): čitelná podoba binárního `N.db` pro review
 * a zdroj pro `OtiskMigraceTest` na všech cílech. Formát: pro každý objekt hlavička `-- <typ>:<název>:<tabulka>`
 * a syrové `sql` (jen `\r\n` → `\n`), objekty oddělené prázdným řádkem. Pořadí: tabulky, indexy, pohledy, triggery
 * (tak, aby šlo dump znovu spustit), uvnitř podle názvu. Syrové SQL nesmí obsahovat řádek začínající `-- `
 * (hlídá `SchemaSnimekTest`: DDL bez komentářů).
 */
internal object DumpSchematu {
    private val PORADI = listOf("table", "index", "view", "trigger")
    private const val ZNACKA = "-- "

    fun format(objekty: List<ObjektSchematu>): String {
        val razene = objekty.sortedWith(compareBy({ PORADI.indexOf(it.typ).also { i -> check(i >= 0) } }, { it.nazev }))
        return razene.joinToString("\n\n", postfix = "\n") { o ->
            val sql = (o.sqlSurove ?: error("Objekt ${o.klic} bez SQL")).replace("\r\n", "\n")
            check(sql.lines().none { it.startsWith(ZNACKA) }) { "SQL objektu ${o.klic} obsahuje řádek komentáře" }
            "$ZNACKA${o.klic}\n$sql"
        }
    }

    /** Objekty z dumpu v pořadí dumpu; `sqlSurove` je přesný text. */
    fun parse(text: String): List<ObjektSchematu> {
        val v = mutableListOf<ObjektSchematu>()
        var hlavicka: List<String>? = null
        val telo = mutableListOf<String>()
        fun uzavri() {
            val h = hlavicka ?: return
            v += ObjektSchematu(h[0], h[1], h[2], telo.joinToString("\n").trimEnd('\n'))
            telo.clear()
        }
        for (r in text.lines()) {
            if (r.startsWith(ZNACKA)) {
                uzavri()
                hlavicka = r.removePrefix(ZNACKA).split(":").also { check(it.size == 3) { "Neplatná hlavička dumpu" } }
            } else {
                check(hlavicka != null || r.isEmpty()) { "Text před první hlavičkou dumpu" }
                if (hlavicka != null) telo += r
            }
        }
        uzavri()
        return v
    }

    /** Vytvoří objekty z dumpu na prázdné DB (tabulky před indexy a triggery). */
    fun vytvor(d: SqlDriver, objekty: List<ObjektSchematu>) {
        for (o in objekty) d.exec(o.sqlSurove!!)
    }
}
