package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import java.io.File
import java.util.Base64
import kotlin.test.Test

/**
 * Generátor přenosového vektoru (docs/53 kap. 5), **opt-in**: `POKLADNA_VEKTOR=1 tools/claude/gradle.sh :core:jvmTest
 * --tests '*PrenosovyVektorGenerator*' --rerun`. Záloha z JVM přes `BaleniZip` (jako Android) nad evidencí
 * [PrenosovyVektor.napln] s pevnými hodinami, instalací a `aplikace = 300`; přepíše `PrenosovyVektorV1.kt` (Base64
 * po částech, ZIP ani DB v gitu být nesmí). Přegenerovat jen při vědomé změně obsahu vektoru.
 */
class PrenosovyVektorGeneratorTest {
    @Test
    fun generuj() {
        if (System.getenv("POKLADNA_VEKTOR") != "1") {
            println("PrenosovyVektorGenerator PŘESKOČENO (opt-in POKLADNA_VEKTOR=1)")
            return
        }
        val adresar = platforma.novyAdresar()
        // čas DOS v `java.util.zip` je v pásmu JVM: pevně pásmo telefonu v ČR, ať výsledek nezávisí na stroji
        val pasmo = nastavPasmoProcesu("Europe/Prague")
        try {
            PrenosovyVektor.pripravDb(adresar)
            val baleni = BaleniZip(File(adresar))
            val db = SouborDb(PrenosovyVektor.PG).db
            val zip = baleni.zabal(PrenosovyVektor.manifest(baleni.otiskSouboru(db)), db, CAS_ZALOHY)
            val casti = Base64.getEncoder().encodeToString(zip).chunked(CAST)
            val zdroj = buildString {
                appendLine("package cz.ok3nko.pokladna.core.zaloha")
                appendLine()
                appendLine("// GENEROVÁNO, NEUPRAVOVAT (PrenosovyVektorGeneratorTest, docs/53 kap. 5). Jen smyšlená data.")
                appendLine("// Přenosový vektor: záloha PLAYGROUNDU z BaleniZip (JVM), aplikace = 300, pevné hodiny.")
                appendLine("internal object PrenosovyVektorV1 {")
                appendLine("    /** Počet bajtů ZIPu (kontrola, že se Base64 nepoškodilo). */")
                appendLine("    const val BAJTU = ${zip.size}")
                appendLine()
                appendLine("    /** Base64 po částech (konstanta JVM má nejvýš 64 kB). */")
                appendLine("    val CASTI: List<String> = listOf(")
                for (cast in casti) appendLine("        \"$cast\",")
                appendLine("    )")
                appendLine("}")
            }
            File("src/commonTest/kotlin/cz/ok3nko/pokladna/core/zaloha/PrenosovyVektorV1.kt").writeText(zdroj)
            println("PrenosovyVektor: ${zip.size} B ZIP, ${casti.size} částí")
        } finally {
            nastavPasmoProcesu(pasmo)
            platforma.smaz(adresar)
        }
    }

    private companion object {
        const val CAST = 100
    }
}
