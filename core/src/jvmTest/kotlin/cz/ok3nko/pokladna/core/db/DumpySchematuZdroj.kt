package cz.ok3nko.pokladna.core.db

import java.io.File

/**
 * Vykreslení `DumpySchematuData.kt` (commonTest) z `databases/N.sql`. Sdílí ho [OtiskSchematuGenerator] (zápis)
 * a `DumpSchematuJvmTest` (kontrola shody commitnutého souboru s dumpy). Výstup se nikdy neupravuje ručně.
 */
object DumpySchematuZdroj {
    /** Kousky kvůli limitu konstanty 64 KiB a délce řádku (nejhůře každý znak escapovaný: 2 × 50 + odsazení). */
    private const val KUS = 50

    /** `N.sql` v adresáři `databases` podle čísla verze. */
    fun nactiDumpy(databases: File): Map<Long, String> = databases.listFiles().orEmpty()
        .mapNotNull { f -> Regex("""(\d+)\.sql""").matchEntire(f.name)?.let { it.groupValues[1].toLong() to f } }
        .sortedBy { it.first }
        .associate { (n, f) -> n to f.readText() }

    fun vykresli(dumpy: Map<Long, String>): String = buildString {
        appendLine("// Generováno OtiskSchematuGenerator z databases/N.sql; neupravovat.")
        appendLine("package cz.ok3nko.pokladna.core.db")
        appendLine()
        appendLine("internal val DUMPY_SCHEMATU: Map<Long, String> = mapOf(")
        for ((n, text) in dumpy.toSortedMap()) {
            appendLine("    ${n}L to listOf(")
            for (kus in text.chunked(KUS)) {
                val e = kus.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
                    .replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t")
                appendLine("        \"$e\",")
            }
            appendLine("    ).joinToString(\"\"),")
        }
        appendLine(")")
    }
}
