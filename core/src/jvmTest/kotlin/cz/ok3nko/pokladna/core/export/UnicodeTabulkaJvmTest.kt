package cz.ok3nko.pokladna.core.export

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pevná tabulka ([UnicodeTabulka], Unicode 15.1) proti kategoriím JVM pro celý BMP. Povolené rozdíly: kódové body,
 * které přidal Unicode > 13 a starší JDK je nezná (U+0890/0891 jsou Cf od Unicode 14). Jiný rozdíl = chyba tabulky.
 */
class UnicodeTabulkaJvmTest {
    private val znameRozdily = setOf(0x0890, 0x0891)

    @Test
    fun tabulkaOdpovidaKategoriimJvmProCelyBmp() {
        val rozdily = mutableListOf<String>()
        for (cp in 0..0xFFFF) {
            if (cp in 0xD800..0xDFFF) continue
            val typ = Character.getType(cp)
            val cf = typ == Character.FORMAT.toInt()
            val zs = typ == Character.SPACE_SEPARATOR.toInt()
            if (cf != UnicodeTabulka.jeCf(cp) || zs != UnicodeTabulka.jeZs(cp)) {
                if (cp !in znameRozdily) rozdily += "U+${cp.toString(16)} jvm(cf=$cf, zs=$zs)"
            }
            val zlzp = typ == Character.LINE_SEPARATOR.toInt() || typ == Character.PARAGRAPH_SEPARATOR.toInt()
            assertEquals(zlzp, UnicodeTabulka.jeZlZp(cp), "Zl/Zp U+${cp.toString(16)}")
        }
        assertEquals(emptyList(), rozdily)
    }

    @Test
    fun cfMimoBmpOdpovidaJvm() {
        for (cp in 0x10000..0x10FFFF) {
            val cf = Character.getType(cp) == Character.FORMAT.toInt()
            if (cf != UnicodeTabulka.jeCf(cp)) {
                // novější Unicode než tabulka nesmí přidat Cf mimo tabulku bez vědomé změny verze formátu
                assertEquals(false, cf, "JVM má Cf U+${cp.toString(16)} mimo tabulku")
                assertEquals(false, UnicodeTabulka.jeCf(cp), "tabulka má Cf U+${cp.toString(16)}, JVM ne")
            }
        }
    }
}
