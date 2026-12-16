package cz.ok3nko.pokladna.core.export

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pevná tabulka ([UnicodeTabulka], Unicode 15.1) proti kategoriím JVM. JVM zná jen svou verzi Unicode (JDK 17 v CI
 * = Unicode 13, JDK 21 = 15.0, JDK 22+ = 15.1): kódový bod, který tabulka má a JVM ho **vůbec nezná**
 * (`Character.isDefined` = false), je povolený rozdíl novější verze Unicode (např. U+0890/0891 od 14, U+13439 od 15).
 * Jiný rozdíl = chyba tabulky. Kategorie, kterou JVM zná a tabulka ne (novější Unicode než 15.1), test zastaví
 * záměrně: změna tabulky mění výstup exportu, tedy verzi formátu.
 */
class UnicodeTabulkaJvmTest {
    /** Rozdíl jen proto, že JVM kódový bod nezná (starší Unicode než tabulka). */
    private fun novejsiNezJvm(cp: Int, jvm: Boolean, tabulka: Boolean): Boolean =
        tabulka && !jvm && !Character.isDefined(cp)

    @Test
    fun tabulkaOdpovidaKategoriimJvmProCelyBmp() {
        val rozdily = mutableListOf<String>()
        for (cp in 0..0xFFFF) {
            if (cp in 0xD800..0xDFFF) continue
            val typ = Character.getType(cp)
            val cf = typ == Character.FORMAT.toInt()
            val zs = typ == Character.SPACE_SEPARATOR.toInt()
            val cfOk = cf == UnicodeTabulka.jeCf(cp) || novejsiNezJvm(cp, cf, UnicodeTabulka.jeCf(cp))
            val zsOk = zs == UnicodeTabulka.jeZs(cp) || novejsiNezJvm(cp, zs, UnicodeTabulka.jeZs(cp))
            if (!cfOk || !zsOk) rozdily += "U+${cp.toString(16)} jvm(cf=$cf, zs=$zs)"
            val zlzp = typ == Character.LINE_SEPARATOR.toInt() || typ == Character.PARAGRAPH_SEPARATOR.toInt()
            assertEquals(zlzp, UnicodeTabulka.jeZlZp(cp), "Zl/Zp U+${cp.toString(16)}")
        }
        assertEquals(emptyList(), rozdily)
    }

    @Test
    fun cfMimoBmpOdpovidaJvm() {
        val rozdily = mutableListOf<String>()
        for (cp in 0x10000..0x10FFFF) {
            val cf = Character.getType(cp) == Character.FORMAT.toInt()
            val tabulka = UnicodeTabulka.jeCf(cp)
            if (cf != tabulka && !novejsiNezJvm(cp, cf, tabulka)) {
                val bod = "U+${cp.toString(16)}"
                rozdily += if (cf) "JVM má Cf $bod mimo tabulku" else "tabulka má Cf $bod, JVM ne"
            }
        }
        assertEquals(emptyList(), rozdily)
    }

    @Test
    fun znameNovejsiBodyJsouVTabulce() {
        // nezávisle na verzi JDK: body přidané po Unicode 13 tabulka obsahuje (determinismus mezi platformami)
        for (cp in listOf(0x0890, 0x0891, 0x13439, 0x1343F)) {
            assertEquals(true, UnicodeTabulka.jeCf(cp), "U+${cp.toString(16)}")
        }
    }
}
