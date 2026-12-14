package cz.ok3nko.pokladna.printing

/**
 * Minimální generátor příkazů ESC/POS pro 58mm (384 bodů) a 80mm (576 bodů) termotiskárny.
 *
 * Pro ostrou účtenku budeme tisknout RASTREM (vykreslená bitmapa) kvůli diakritice;
 * textový režim s kódovou stránkou CP852 je tu jen pro test, jak se konkrétní tiskárna chová.
 */
class EscPos(private val widthDots: Int = 384) {

    private val buf = ArrayList<Byte>(4096)

    fun bytes(): ByteArray = buf.toByteArray()

    private fun raw(vararg b: Int) = apply { b.forEach { buf += it.toByte() } }
    private fun raw(b: ByteArray) = apply { b.forEach { buf += it } }

    /** ESC @ – reset tiskárny. */
    fun init() = raw(0x1B, 0x40)

    /** ESC a n – zarovnání 0 vlevo, 1 na střed, 2 vpravo. */
    fun align(n: Int) = raw(0x1B, 0x61, n)

    /** ESC E n – tučně. */
    fun bold(on: Boolean) = raw(0x1B, 0x45, if (on) 1 else 0)

    /** GS ! n – velikost písma (0x00 normál, 0x11 dvojnásobná). */
    fun size(n: Int) = raw(0x1D, 0x21, n)

    /** Text v ASCII (znaky mimo 0x20–0x7E se nahradí '?'). */
    fun textAscii(s: String) = raw(
        s.map {
            if (it.code in 0x20..0x7E ||
                it == '\n'
            ) {
                it.code.toByte()
            } else {
                '?'.code.toByte()
            }
        }.toByteArray(),
    )

    /** ESC t 18 (PC852 Latin-2 u Epson-kompatibilních tiskáren) + text v CP852. */
    fun textCp852(s: String) = raw(0x1B, 0x74, 18).raw(Cp852.encode(s))

    fun newline(n: Int = 1) = apply { repeat(n) { buf += 0x0A.toByte() } }

    /** ESC d n – posun papíru o n řádků. */
    fun feed(lines: Int) = raw(0x1B, 0x64, lines)

    /**
     * GS v 0 – rastrový obrázek. [pixels] je `widthDots × height`, true = černý bod.
     * Výška se posílá po pruzích max. 255 řádků (některé tiskárny delší pruh neumí).
     */
    fun raster(height: Int, pixel: (x: Int, y: Int) -> Boolean) = apply {
        val bytesPerRow = widthDots / 8
        var y0 = 0
        while (y0 < height) {
            val h = minOf(255, height - y0)
            raw(0x1D, 0x76, 0x30, 0x00, bytesPerRow and 0xFF, bytesPerRow shr 8, h and 0xFF, h shr 8)
            for (y in y0 until y0 + h) {
                for (bx in 0 until bytesPerRow) {
                    var b = 0
                    for (bit in 0 until 8) {
                        if (pixel(bx * 8 + bit, y)) b = b or (0x80 shr bit)
                    }
                    buf += b.toByte()
                }
            }
            y0 += h
        }
    }

    companion object {
        /** Testovací účtenka pro ověření tiskárny (text, CP852, rastr). */
        fun testReceipt(widthDots: Int = 384, platform: String): ByteArray = EscPos(widthDots)
            .init()
            .align(1).bold(true).size(0x11).textAscii("TEST TISKU").newline()
            .size(0x00).bold(false).textAscii("Stankova pokladna (spike)").newline()
            .textAscii(platform).newline(2)
            .align(0)
            .textAscii("1) ASCII: Prilis zlutoucky kun").newline()
            .textAscii("2) CP852: ").textCp852("Příliš žluťoučký kůň úpěl ďábelské ódy").newline(2)
            .textAscii("3) Rastr (ramecek, sachovnice, diagonala):").newline()
            .raster(96) { x, y ->
                val border = x < 4 || y < 4 || x >= widthDots - 4 || y >= 92
                val checker = ((x / 16) + (y / 16)) % 2 == 0 && x in 40 until widthDots - 40
                val diagonal = kotlin.math.abs(x * 96 / widthDots - y) < 2
                border || diagonal || (checker && y in 16 until 80)
            }
            .newline()
            .align(1).textAscii("--- konec testu ---").newline()
            .feed(4)
            .bytes()
    }
}

/** Kódová stránka 852 (Latin-2) – jen znaky potřebné pro češtinu a slovenštinu. */
object Cp852 {
    private val map = mapOf(
        'á' to 0xA0, 'č' to 0x9F, 'ď' to 0xD4, 'é' to 0x82, 'ě' to 0xD8, 'í' to 0xA1, 'ň' to 0xE5,
        'ó' to 0xA2, 'ř' to 0xFD, 'š' to 0xE7, 'ť' to 0x9C, 'ú' to 0xA3, 'ů' to 0x85, 'ý' to 0xEC, 'ž' to 0xA7,
        'Á' to 0xB5, 'Č' to 0xAC, 'Ď' to 0xD2, 'É' to 0x90, 'Ě' to 0xB7, 'Í' to 0xD6, 'Ň' to 0xD5,
        'Ó' to 0xE0, 'Ř' to 0xFC, 'Š' to 0xE6, 'Ť' to 0x9B, 'Ú' to 0xE9, 'Ů' to 0xDE, 'Ý' to 0xED, 'Ž' to 0xA6,
        'ä' to 0x84, 'ô' to 0x93, 'ľ' to 0x96, 'ĺ' to 0x92, 'ŕ' to 0xEA,
    )

    fun encode(s: String): ByteArray = s.map { c ->
        when {
            c.code in 0x20..0x7E || c == '\n' -> c.code.toByte()
            else -> (map[c] ?: '?'.code).toByte()
        }
    }.toByteArray()
}
