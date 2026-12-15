package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Generátor otisků schématu (docs/32 kap. 5.4) – **nikdy ručně upravovat výstup, nikdy v CI**. Spouští se jen
 * s proměnnou (jinak se přeskočí; při `CI=true` s proměnnou selže):
 *
 *     POKLADNA_OTISK_ZAPIS=1 tools/claude/gradle.sh :core:jvmTest --tests '*OtiskSchematuGenerator*' --rerun
 *
 * Přepíše `OtiskSchematuData.kt` a ke každému `databases/N.db` zapíše textový dump `N.sql`.
 *
 * - Množinu objektů (klíče `typ:název:tabulka`) bere **jen z čerstvé DB**; migrovaná `N.db` s chybějícím nebo
 *   přebytečným objektem, nebo se strukturní neshodou (normalizované SQL jako `Schema1DbJvmTest`) = chyba,
 *   nic se nezapíše.
 * - `OTISKY[N]` (N < aktuální) = otisk `N.db` bez migrace; `OTISKY[aktuální]` = čerstvá DB ∪ varianty z každé
 *   `N.db` zmigrované na aktuální.
 * - Vydané verze ([OTISKY_VYDANE]) se jen doplní, nic se neodebere; nevydané verze se přepíší celé.
 */
class OtiskSchematuGenerator {

    @Test
    fun generuj() {
        if (System.getenv("POKLADNA_OTISK_ZAPIS") != "1") {
            println("PŘESKOČENO: generátor otisků schématu běží jen s POKLADNA_OTISK_ZAPIS=1")
            return
        }
        if (System.getenv("CI") == "true") fail("Generátor otisků schématu se v CI nikdy nespouští")
        val databases = File(System.getProperty("pokladna.schemaDatabases") ?: error("chybí pokladna.schemaDatabases"))
        val cil = File(System.getProperty("pokladna.otiskData") ?: error("chybí pokladna.otiskData"))
        assertTrue(databases.isDirectory, "adresář databases neexistuje")
        val aktualni = PokladnaDb.Schema.version
        val dbSoubory = databases.listFiles().orEmpty()
            .mapNotNull { f -> Regex("""(\d+)\.db""").matchEntire(f.name)?.let { it.groupValues[1].toLong() to f } }
            .sortedBy { it.first }
        assertTrue(dbSoubory.isNotEmpty(), "žádné databases/N.db")
        assertTrue(dbSoubory.all { it.first <= aktualni }, "databases/N.db novější než verze schématu")

        val cerstva = cerstvaDb()
        val klice = cerstva.otisky.keys
        val vysledek = sortedMapOf<Long, MutableMap<String, MutableSet<String>>>()
        val varianty = vysledek.getOrPut(aktualni) { jednoducheOtisky(cerstva.otisky) }
        val dumpy = mutableMapOf<Long, String>()
        for ((n, soubor) in dbSoubory) {
            // verzi určuje název souboru (SQLDelight `user_version` do N.db nezapisuje)
            val ctena = zKopie(soubor) { d ->
                Nacteno(snimekSchematu(d), OtiskSchematu.spocti(d))
            }
            dumpy[n] = DumpSchematu.format(ctena.snimek)
            if (n < aktualni) vysledek[n] = jednoducheOtisky(ctena.otisky)
            val migrovana = if (n == aktualni) {
                ctena
            } else {
                zKopie(soubor) { d ->
                    vTransakci(d) { PokladnaDb.Schema.migrate(d, n, aktualni).value }
                    Nacteno(snimekSchematu(d), OtiskSchematu.spocti(d))
                }
            }
            srovnej(n, cerstva.snimek, migrovana.snimek)
            assertTrue(migrovana.otisky.keys == klice, "po migraci z $n.db jiná množina objektů")
            for ((k, o) in migrovana.otisky) varianty.getValue(k) += o
        }
        for ((v, objekty) in OTISKY_VYDANE) {
            val m = vysledek.getOrPut(v) { sortedMapOf() }
            for ((k, o) in objekty) m.getOrPut(k) { sortedSetOf() } += o
        }
        for (n in dumpy.keys) File(databases, "$n.sql").writeText(dumpy.getValue(n))
        cil.writeText(zdroj(vysledek))
        println("Zapsáno: ${cil.name}, dumpy ${dumpy.keys.sorted().joinToString { "$it.sql" }}")
    }

    private class Nacteno(val snimek: List<ObjektSchematu>, val otisky: Map<String, String>)

    /** Objekt → množina s jediným otiskem (řazená mapa pro deterministický výstup). */
    private fun jednoducheOtisky(otisky: Map<String, String>): MutableMap<String, MutableSet<String>> {
        val m = sortedMapOf<String, MutableSet<String>>()
        for ((k, o) in otisky) m[k] = sortedSetOf(o)
        return m
    }

    private fun cerstvaDb(): Nacteno {
        var r: Nacteno? = null
        vAdresari { adresar ->
            otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
                r = Nacteno(snimekSchematu(d), OtiskSchematu.spocti(d))
            }
        }
        return r!!
    }

    private fun <T> zKopie(soubor: File, blok: (app.cash.sqldelight.db.SqlDriver) -> T): T {
        val adresar = Files.createTempDirectory("otisk-gen-").toFile()
        try {
            val kopie = File(adresar, "db.db")
            soubor.copyTo(kopie)
            return JdbcSqliteDriver("jdbc:sqlite:${kopie.absolutePath}").pouzij(blok)
        } finally {
            adresar.deleteRecursively()
        }
    }

    /** Stejné objekty a stejné normalizované SQL jako čerstvá DB; jinak chyba (varianta se nelegalizuje). */
    private fun srovnej(n: Long, cerstva: List<ObjektSchematu>, jina: List<ObjektSchematu>) {
        val c = cerstva.associateBy { it.klic }
        val j = jina.associateBy { it.klic }
        val chyby = buildList {
            addAll((c.keys - j.keys).map { "chybí: $it" })
            addAll((j.keys - c.keys).map { "navíc: $it" })
            for (k in c.keys.intersect(j.keys)) {
                if (c.getValue(k).sql != j.getValue(k).sql) add("strukturní neshoda: $k")
            }
        }
        if (chyby.isNotEmpty()) {
            fail("$n.db po migraci neodpovídá čerstvé DB; nic nezapsáno:\n" + chyby.sorted().joinToString("\n"))
        }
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
