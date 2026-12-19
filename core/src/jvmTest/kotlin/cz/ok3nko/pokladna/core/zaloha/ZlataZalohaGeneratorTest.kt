package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.sCore
import java.io.File
import java.util.Base64
import kotlin.test.Test

/**
 * Generátor zlaté zálohy formátu v1 (docs/43 kap. 6.2), **opt-in**: `POKLADNA_ZLATA=1 tools/claude/gradle.sh
 * :core:jvmTest --tests '*ZlataZalohaGenerator*' --rerun`. Vezme skutečný výstup `Zaloha.vytvor()` nad fixturou všech
 * tabulek (smyšlená data, žádné reálné EIČ ani IBAN) a přepíše `ZlataZalohaV1.kt` (Base64 po částech pod 64 kB, ZIP ani
 * DB v gitu být nesmí). Přegenerovat smí jen autor při vědomé změně formátu; jinak zlatá záloha zůstává beze změny.
 */
class ZlataZalohaGeneratorTest {
    @Test
    fun generuj() = sCore { adresar ->
        if (System.getenv("POKLADNA_ZLATA") != "1") {
            println("ZlataZalohaGenerator PŘESKOČENO (opt-in POKLADNA_ZLATA=1)")
            return@sCore
        }
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        val zip = c.vytvorNeboNull()!!.bajty
        c.zavri()
        val base64 = Base64.getEncoder().encodeToString(zip)
        val casti = base64.chunked(CAST)
        val zdroj = buildString {
            appendLine("package cz.ok3nko.pokladna.core.zaloha")
            appendLine()
            appendLine("// GENEROVÁNO, NEUPRAVOVAT (ZlataZalohaGeneratorTest, docs/43 kap. 6.2). Smyšlená data, žádné reálné údaje.")
            appendLine("// Zlatá záloha formátu v1: skutečný výstup Zaloha.vytvor() nad fixturou všech tabulek.")
            appendLine("internal object ZlataZalohaV1 {")
            appendLine("    /** Počet bajtů ZIPu (kontrola, že se Base64 nepoškodilo). */")
            appendLine("    const val BAJTU = ${zip.size}")
            appendLine()
            appendLine("    /** Base64 po částech (konstanta JVM má nejvýš 64 kB). */")
            appendLine("    val CASTI: List<String> = listOf(")
            for (cast in casti) appendLine("        \"$cast\",")
            appendLine("    )")
            appendLine("}")
        }
        File("src/commonTest/kotlin/cz/ok3nko/pokladna/core/zaloha/ZlataZalohaV1.kt").writeText(zdroj)
        println("ZlataZaloha: ${zip.size} B ZIP, ${casti.size} částí")
    }

    private companion object {
        /** Délka jednoho řádku (kontrola délky řádku v ktlintu a detektu je 120). */
        const val CAST = 100
    }
}
