package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZkusebniStrankaTest {
    private fun data(o: ObsahTisku) = o.davky.fold(ByteArray(0)) { a, d -> a + d.bajty }

    @Test
    fun kazdyTextMaSvujKlic() = runTest {
        val pozadane = mutableListOf<String>()
        val t = nactiTextyZkusebniStranky("1.2.3") {
            pozadane += it.key
            "t:" + it.key
        }
        assertEquals(15, pozadane.toSet().size)
        assertTrue(pozadane.all { it.startsWith("print_test_") })
        assertEquals("1.2.3", t.verze)
    }

    @Test
    fun rastrovaStrankaZacinaTextemAMaZnacky() {
        val kreslic = FakeKreslic()
        val obsah = ZkusebniStranka.vytvor(testProfil(), testTextyStranky(), kreslic)
        val davky = obsah.davky.toList()
        assertContentEquals("ESC/POS TEXT OK\n".encodeToByteArray(), davky.first().bajty)
        // mezi horním párem značek je ESC J 48
        assertTrue(davky.any { it.bajty.contentEquals(byteArrayOf(0x1B, 0x4A, 48)) })
        assertContentEquals(EscPos.konec().bajty, davky.last().bajty)
        assertEquals(obsah.radku, davky.sumOf { it.radku })
        // napisy (nadpis, pangram, parametry) jdou přes kreslič
        assertEquals(2, kreslic.plany.size)
    }

    @Test
    fun textovaStrankaJeJenAscii() {
        val p = testProfil().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)
        val obsah = ZkusebniStranka.vytvor(p, testTextyStranky(), FakeKreslic(podporovano = false))
        val bajty = data(obsah).dropLast(EscPos.konec().bajty.size)
        assertTrue(bajty.all { it == '\n'.code.toByte() || it in 0x20..0x7E })
        val text = bajty.toByteArray().decodeToString()
        assertTrue("Prilis zlutoucky kun" in text, text)
        assertTrue("12345678901234567890123456789012\n" in text, text)
        assertTrue(text.split('\n').all { it.length <= p.znakuNaRadek })
        assertEquals(obsah.radku, obsah.davky.sumOf { it.radku })
    }
}
