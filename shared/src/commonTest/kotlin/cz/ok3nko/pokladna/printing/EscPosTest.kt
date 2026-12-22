package cz.ok3nko.pokladna.printing

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EscPosTest {
    private fun bajty(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    private fun spoj(davky: Sequence<DavkaTisku>) = davky.fold(ByteArray(0)) { a, d -> a + d.bajty }

    /** 16 bodů široký plán: černé jen řádky [cerne]. */
    private fun plan(vyska: Int, cerne: Set<Int>) = PlanRastru(vyska) { od, h ->
        ByteArray(2 * h) { i -> if (od + i / 2 in cerne) 0xFF.toByte() else 0 }
    }

    @Test
    fun zakladniPrikazy() {
        assertContentEquals(bajty(0x1B, 0x40), EscPos.init().bajty)
        assertContentEquals(bajty(0x1B, 0x64, 4), EscPos.konec().bajty)
        assertContentEquals(bajty(0x1B, 0x4A, 255, 0x1B, 0x4A, 45), spoj(EscPos.posuv(300)))
        assertEquals(24 * 832 / 8 + 1, EscPos.vypln().bajty.size)
    }

    @Test
    fun gsPoPruzich() {
        val davky = EscPos.rastr(plan(30, emptySet()), 16, PrikazRastru.GS_V_0, preskakovat = false).toList()
        assertEquals(2, davky.size)
        assertContentEquals(bajty(0x1D, 0x76, 0x30, 0, 2, 0, 24, 0), davky[0].bajty.copyOfRange(0, 8))
        assertContentEquals(bajty(0x1D, 0x76, 0x30, 0, 2, 0, 6, 0), davky[1].bajty.copyOfRange(0, 8))
        assertEquals(8, davky[0].hlavicka)
        assertEquals(30, davky.sumOf { it.radku })
    }

    @Test
    fun preskakovaniPrazdnychRadku() {
        val davky = EscPos.rastr(plan(50, setOf(1, 40)), 16, PrikazRastru.GS_V_0, preskakovat = true).toList()
        assertContentEquals(
            bajty(0x1B, 0x4A, 1) +
                bajty(0x1D, 0x76, 0x30, 0, 2, 0, 1, 0, 0xFF, 0xFF) +
                bajty(0x1B, 0x4A, 38) +
                bajty(0x1D, 0x76, 0x30, 0, 2, 0, 1, 0, 0xFF, 0xFF) +
                bajty(0x1B, 0x4A, 9),
            spoj(davky.asSequence()),
        )
        assertEquals(50, davky.sumOf { it.radku })
    }

    @Test
    fun hvezdickaSloupcove() {
        // bod je vysoký 3 řádky: řádek 1 patří prvnímu bodu, řádek 23 poslednímu
        val data = spoj(EscPos.rastr(plan(24, setOf(1, 23)), 16, PrikazRastru.ESC_HVEZDICKA_8, preskakovat = false))
        val sloupce = ByteArray(16) { 0x81.toByte() }
        assertContentEquals(
            bajty(0x1B, 0x33, 24, 0x1B, 0x2A, 1, 16, 0) + sloupce + bajty(0x0A, 0x1B, 0x32),
            data,
        )
    }

    @Test
    fun hvezdicka24() {
        val davky = EscPos.rastr(plan(24, setOf(9)), 16, PrikazRastru.ESC_HVEZDICKA_24, preskakovat = false).toList()
        val pruh = davky[1].bajty
        assertContentEquals(bajty(0x1B, 0x2A, 33, 16, 0), pruh.copyOfRange(0, 5))
        assertEquals(5 + 16 * 3 + 1, pruh.size)
        // řádek 9 = druhý bajt sloupce, druhý bit shora
        assertContentEquals(bajty(0, 0x40, 0), pruh.copyOfRange(5, 8))
    }

    @Test
    fun textJenAsciiBezKodovychStranek() {
        val data = spoj(EscPos.text(listOf("abc č", "x")))
        assertContentEquals("abc ?\nx\n".encodeToByteArray(), data)
        assertTrue(data.none { it == 0x1B.toByte() })
    }
}
