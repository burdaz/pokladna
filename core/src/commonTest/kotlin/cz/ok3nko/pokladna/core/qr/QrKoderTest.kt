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
