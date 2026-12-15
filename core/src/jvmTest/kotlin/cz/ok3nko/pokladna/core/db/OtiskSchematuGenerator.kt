package cz.ok3nko.pokladna.core.db

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Generátor otisků schématu (docs/32 kap. 5.4) – **nikdy ručně upravovat výstup, nikdy v CI**. Spouští se jen
 * s proměnnou (jinak se přeskočí; s neprázdnou `CI` nebo `GITHUB_ACTIONS` při ní selže):
 *
 *     POKLADNA_OTISK_ZAPIS=1 tools/claude/gradle.sh :core:jvmTest --tests '*OtiskSchematuGenerator*' --rerun
 *
 * Přepíše `OtiskSchematuData.kt` a ke každému `databases/N.db` zapíše textový dump `N.sql`. Výpočet je v
 * [OtiskReprodukce] (sdílí ho `OtiskReprodukceTest`, který v CI hlídá, že data jdou z `.sq`/`N.db` zreprodukovat).
 * Vydané verze ([OTISKY_VYDANE]) se jen doplní: k dosavadním otiskům se přidává, nic se neodebere; nevydané verze se
 * přepíší celé.
 */
class OtiskSchematuGenerator {

    @Test
    fun generuj() {
        if (System.getenv("POKLADNA_OTISK_ZAPIS") != "1") {
            println("PŘESKOČENO: generátor otisků schématu běží jen s POKLADNA_OTISK_ZAPIS=1")
            return
        }
        if (!System.getenv("CI").isNullOrEmpty() || !System.getenv("GITHUB_ACTIONS").isNullOrEmpty()) {
            fail("Generátor otisků schématu se v CI nikdy nespouští")
        }
        val databases = File(System.getProperty("pokladna.schemaDatabases") ?: error("chybí pokladna.schemaDatabases"))
        val cil = File(System.getProperty("pokladna.otiskData") ?: error("chybí pokladna.otiskData"))
        assertTrue(databases.isDirectory, "adresář databases neexistuje")
        val v = OtiskReprodukce.spocti(databases, OTISKY_VYDANE, OTISKY)
        for ((n, dump) in v.dumpy) File(databases, "$n.sql").writeText(dump)
        cil.writeText(zdroj(v.otisky))
        println("Zapsáno: ${cil.name}, dumpy ${v.dumpy.keys.sorted().joinToString { "$it.sql" }}")
    }

    private fun zdroj(vysledek: Map<Long, Map<String, Set<String>>>): String = buildString {
        appendLine("// GENEROVÁNO, NEUPRAVOVAT. Zdroj: OtiskSchematuGenerator (docs/32 kap. 5.4).")
        appendLine("// Příkaz: POKLADNA_OTISK_ZAPIS=1 tools/claude/gradle.sh :core:jvmTest \\")
        appendLine("//   --tests '*OtiskSchematuGenerator*' --rerun")
        appendLine("package cz.ok3nko.pokladna.core.db")
        appendLine()
        appendLine("internal val OTISKY: Map<Long, Map<String, Set<String>>> = mapOf(")
        for ((v, objekty) in vysledek.toSortedMap()) {
            appendLine("    ${v}L to mapOf(")
            for ((k, o) in objekty.toSortedMap()) {
                appendLine("        \"$k\" to setOf(")
                for (h in o.sorted()) appendLine("            \"$h\",")
                appendLine("        ),")
            }
            appendLine("    ),")
        }
        appendLine(")")
    }
}
