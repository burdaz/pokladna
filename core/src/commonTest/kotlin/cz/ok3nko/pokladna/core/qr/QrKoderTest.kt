package cz.ok3nko.pokladna.core.qr

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Kodér QR (docs/34 kap. 5): zlaté vektory ze segno, Reed–Solomon, bity formátu a verze, hranice kapacity. */
class QrKoderTest {
    private fun hex(m: QrMatice): String {
        val sb = StringBuilder()
        var b = 0
        var n = 0
        for (y in 0 until m.velikost) {
            for (x in 0 until m.velikost) {
                b = (b shl 1) or (if (m[x, y]) 1 else 0)
                if (++n == 8) {
                    sb.append(b.toString(16).padStart(2, '0'))
                    b = 0
                    n = 0
                }
            }
        }
        if (n > 0) sb.append((b shl (8 - n)).toString(16).padStart(2, '0'))
        return sb.toString()
    }

    private fun ok(v: VysledekQr): QrMatice = assertIs<VysledekQr.Ok>(v).matice

    @Test
    fun zlateVektory() {
        assertTrue(ZLATE_VEKTORY.size >= 80, "vektory chybí")
        for (z in ZLATE_VEKTORY) {
            val popis = "v${z.verze} maska ${z.maska} text ${z.text.take(30)}"
            val m = ok(QrKoder.koduj(z.text, UrovenKorekce.M, z.pevnaVerze, z.pevnaMaska))
            assertEquals(z.verze, m.verze, popis)
            assertEquals(z.maska, m.maska, popis)
            assertEquals(z.velikost, m.velikost, popis)
            assertEquals(z.hex, hex(m), popis)
        }
    }

    @Test
    fun vektoryPokryvajiMrizkuMaskAVsechny45Znaku() {
        for (verze in listOf(1, 7, 40)) {
            val masky = ZLATE_VEKTORY.filter { it.pevnaVerze == verze && it.pevnaMaska != null }
                .map { it.pevnaMaska }.toSet()
            assertEquals((0..7).toSet(), masky, "verze $verze")
        }
        val znaky = ZLATE_VEKTORY.flatMap { it.text.toList() }.toSet()
        assertEquals(QrKoder.ALFANUMERICKE_ZNAKY.toSet(), znaky)
        for (verze in listOf(2, 3, 4, 5, 6, 10, 27)) {
            assertTrue(ZLATE_VEKTORY.any { it.pevnaVerze == verze }, "verze $verze")
        }
    }

    @Test
    fun verejnyKoduj() {
        val m = ok(QrKoder.koduj("SPD*1.0*ACC:CZ6508000000192000145399*AM:45.00*CC:CZK*X-VS:2700000001"))
        assertEquals(4, m.verze)
        assertEquals(33, m.velikost)
    }

    /** ISO/IEC 18004, příklad 1-M „01234567“: 16 datových slov a 10 korekčních. */
    @Test
    fun reedSolomonPrikladZNormy() {
        val data = intArrayOf(
            0x10, 0x20, 0x0C, 0x56, 0x61, 0x80, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11,
        )
        val ecc = ReedSolomon.zbytek(data, ReedSolomon.delitel(10))
        assertContentEquals(intArrayOf(0xA5, 0x24, 0xD4, 0xC1, 0xED, 0x36, 0xC7, 0x87, 0x2C, 0x55), ecc)
    }

    @Test
    fun bityFormatuAVerze() {
        assertEquals(0x5412, QrKoder.bityFormatu(0)) // M, maska 0 (ISO/IEC 18004)
        assertEquals(0x5125, QrKoder.bityFormatu(1))
        assertEquals(0x07C94, QrKoder.bityVerze(7))
        assertEquals(0x28C69, QrKoder.bityVerze(40))
    }

    @Test
    fun kapacitaDatovychSlovM() {
        val ocekavano = intArrayOf(
            16, 28, 44, 64, 86, 108, 124, 154, 182, 216, 254, 290, 334, 365, 415, 453, 507, 563, 627, 669,
            714, 782, 860, 914, 1000, 1062, 1128, 1193, 1267, 1373, 1455, 1541, 1631, 1725, 1812, 1914, 1992,
            2102, 2216, 2334,
        )
        for (v in 1..40) assertEquals(ocekavano[v - 1], QrKoder.pocetDatovychSlov(v), "verze $v")
    }

    /**
     * Proud bitů po ukončovači končí přesně na hranici bajtu (ISO/IEC 18004 kap. 7.4.10): žádné vyrovnávací nuly
     * a datové bajty pokračují pad slovy EC 11, nikoli bajtem 00 (chyba segno 1.6.6, kvůli níž se vektory vynechávaly).
     */
    @Test
    fun proudKonciNaHraniciBajtuPokracujePadSlovyEc11() {
        // 10 znaků ve verzi 1: 4 + 9 + 5 · 11 = 68 b, s ukončovačem 72 b = 9 bajtů
        val hodnoty = IntArray(10) { 10 } // „AAAAAAAAAA“
        val data = QrKoder.datoveBajty(hodnoty, 1)
        assertEquals(16, data.size)
        assertContentEquals(
            intArrayOf(0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC),
            data.copyOfRange(9, 16),
        )
        // obecně: kdykoli data po ukončovači končí na hranici bajtu a nezaplní kapacitu, následuje EC
        for (verze in 1..40) {
            val bityPoctu = when {
                verze <= 9 -> 9
                verze <= 26 -> 11
                else -> 13
            }
            val kapacita = QrKoder.pocetDatovychSlov(verze)
            for (znaku in 0..(kapacita * 8 / 11 * 2 + 2)) {
                val bity = 4 + bityPoctu + (znaku / 2) * 11 + (znaku % 2) * 6
                val sUkoncovacem = bity + minOf(4, kapacita * 8 - bity)
                val bajtu = sUkoncovacem / 8
                val platne = bity <= kapacita * 8 && sUkoncovacem % 8 == 0 && bajtu < kapacita
                if (platne) {
                    val d = QrKoder.datoveBajty(IntArray(znaku) { 10 }, verze)
                    assertEquals(0xEC, d[bajtu], "v$verze, $znaku znaků")
                    if (bajtu + 1 < kapacita) assertEquals(0x11, d[bajtu + 1], "v$verze, $znaku znaků")
                }
            }
        }
    }

    @Test
    fun hraniceKapacity() {
        val cyklus = QrKoder.ALFANUMERICKE_ZNAKY.repeat(80)
        assertEquals(1, ok(QrKoder.koduj(cyklus.take(20))).verze)
        assertEquals(2, ok(QrKoder.koduj(cyklus.take(21))).verze)
        assertEquals(40, ok(QrKoder.koduj(cyklus.take(3391))).verze)
        assertEquals(VysledekQr.PrilisDlouhe, QrKoder.koduj(cyklus.take(3392)))
        // pevná verze se nezvětšuje
        assertEquals(VysledekQr.PrilisDlouhe, QrKoder.koduj(cyklus.take(21), UrovenKorekce.M, 1, null))
    }

    @Test
    fun nepodporovanyZnak() {
        for (t in listOf("abc", "ČESKY", "A#B", "A\nB", "A_B", "😀")) {
            assertEquals(VysledekQr.NepodporovanyZnak, QrKoder.koduj(t), t)
        }
    }

    @Test
    fun prazdnyTextAMatice() {
        val m = ok(QrKoder.koduj(""))
        assertEquals(1, m.verze)
        assertEquals("QrMatice(v1)", m.toString())
        assertFailsWith<IllegalArgumentException> { m[21, 0] }
        assertFailsWith<IllegalArgumentException> { m[0, -1] }
        assertFailsWith<IllegalArgumentException> { QrKoder.koduj("A", UrovenKorekce.M, 41, null) }
        assertFailsWith<IllegalArgumentException> { QrKoder.koduj("A", UrovenKorekce.M, null, 8) }
    }
}
