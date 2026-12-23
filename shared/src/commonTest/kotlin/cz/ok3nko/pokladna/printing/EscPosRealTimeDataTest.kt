package cz.ok3nko.pokladna.printing

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Rozbití real-time sekvencí v datech rastru s náhodnými daty a dekodérem (docs/47 kap. 13.4, O1): v proudu
 * nezůstane `10 04|05|14`, dekodér nehlásí chybu a výtisk přijde právě o jeden bod na každou rozbitou sekvenci
 * (jen černá → bílá).
 */
class EscPosRealTimeDataTest {
    private val druhySekvenci = setOf(0x04, 0x05, 0x14)

    private fun spoj(davky: Sequence<DavkaTisku>): ByteArray = davky.fold(ByteArray(0)) { a, d -> a + d.bajty }

    private fun obsahujeRealTime(b: ByteArray): Boolean =
        (0 until b.size - 1).any { b[it] == 0x10.toByte() && (b[it + 1].toInt() and 0xFF) in druhySekvenci }

    /** Kolik sekvencí je v [b] (v rámci jedné dávky); `10 10 04` je jedna. */
    private fun pocetSekvenci(b: ByteArray): Int =
        (0 until b.size - 1).count { b[it] == 0x10.toByte() && (b[it + 1].toInt() and 0xFF) in druhySekvenci }

    /** Bajt s vysokou pravděpodobností sekvence. */
    private fun Random.bajt(): Byte = when (nextInt(7)) {
        0, 1 -> 0x10
        2 -> 0x04
        3 -> 0x05
        4 -> 0x14
        5 -> 0x00
        else -> nextInt(256).toByte()
    }.toByte()

    private fun cerny(bitmapa: ByteArray, naRadek: Int, x: Int, y: Int) =
        bitmapa[y * naRadek + x / 8].toInt() and (0x80 shr (x % 8)) != 0

    /** Rozdíl dekódovaného výtisku proti bitmapě: počet ztracených bodů; přidaný bod = chyba testu. */
    private fun ztraceneBody(radky: List<BooleanArray>, bitmapa: ByteArray, sirka: Int, vyska: Int, co: String): Int {
        val naRadek = sirka / 8
        var ztraceno = 0
        for (y in 0 until vyska) {
            for (x in 0 until sirka) {
                val puvodne = cerny(bitmapa, naRadek, x, y)
                val ted = radky[y][x]
                assertFalse(ted && !puvodne, "přidaný bod $co x=$x y=$y")
                if (puvodne && !ted) ztraceno++
            }
        }
        return ztraceno
    }

    /** Bitmapa (po řádcích) z dat `ESC * 33`: pro každý pruh 24 řádků `sirka` sloupců po třech bajtech, MSB nahoře. */
    private fun zeSloupcu(sloupce: Array<ByteArray>, sirka: Int): ByteArray {
        val naRadek = sirka / 8
        val bitmapa = ByteArray(naRadek * 24 * sloupce.size)
        for (p in sloupce.indices) {
            for (j in sloupce[p].indices) {
                val x = j / 3
                val b = sloupce[p][j].toInt()
                for (bit in 0 until 8) {
                    if (b and (0x80 shr bit) == 0) continue
                    val i = (p * 24 + j % 3 * 8 + bit) * naRadek + x / 8
                    bitmapa[i] = (bitmapa[i].toInt() or (0x80 shr (x % 8))).toByte()
                }
            }
        }
        return bitmapa
    }

    @Test
    fun gsV0NahodnaDataVsechSirek() {
        val nahoda = Random(4701)
        val vyska = 2 * EscPos.PRUH_GS
        for (sirka in 256..832 step 8) {
            val naRadek = sirka / 8
            val bitmapa = ByteArray(naRadek * vyska) { nahoda.bajt() }
            val plan = PlanRastru(vyska) { od, h -> bitmapa.copyOfRange(od * naRadek, (od + h) * naRadek) }
            // sekvence v rámci pruhu (dávky); přes hranici pruhů jde hlavička, takže tam žádná nevznikne
            val ocekavano = (0 until vyska step EscPos.PRUH_GS).sumOf { od ->
                pocetSekvenci(bitmapa.copyOfRange(od * naRadek, (od + EscPos.PRUH_GS) * naRadek))
            }
            assertTrue(ocekavano > 0, "test musí obsahovat sekvence ($sirka)")
            val proud = spoj(sequenceOf(EscPos.init()) + EscPos.rastr(plan, sirka, PrikazRastru.GS_V_0, false))
            assertFalse(obsahujeRealTime(proud), "GS v 0 $sirka")
            val d = DekoderEscPos(sirka).dekoduj(proud)
            assertTrue(d.chyby.isEmpty() && !d.utrzeno, "$sirka ${d.chyby}")
            assertEquals(vyska, d.radky.size)
            assertEquals(ocekavano, ztraceneBody(d.radky, bitmapa, sirka, vyska, "GS $sirka"), "GS v 0 $sirka")
        }
    }

    @Test
    fun escHvezdicka24NahodnaSloupcovaDataVsechSirek() {
        val nahoda = Random(4702)
        val pruhu = 2
        val vyska = 24 * pruhu
        for (sirka in 256..832 step 8) {
            val naRadek = sirka / 8
            // sloupcová data: pro každý pruh `sirka` sloupců po třech bajtech (MSB nahoře)
            val sloupce = Array(pruhu) { ByteArray(sirka * 3) { nahoda.bajt() } }
            val bitmapa = zeSloupcu(sloupce, sirka)
            val plan = PlanRastru(vyska) { od, h -> bitmapa.copyOfRange(od * naRadek, (od + h) * naRadek) }
            val ocekavano = sloupce.sumOf { pocetSekvenci(it) }
            assertTrue(ocekavano > 0)
            val rastr = EscPos.rastr(plan, sirka, PrikazRastru.ESC_HVEZDICKA_24, false)
            val proud = spoj(sequenceOf(EscPos.init()) + rastr)
            assertFalse(obsahujeRealTime(proud), "ESC * 24 $sirka")
            val d = DekoderEscPos(sirka).dekoduj(proud)
            assertTrue(d.chyby.isEmpty() && !d.utrzeno, "$sirka ${d.chyby}")
            assertEquals(ocekavano, ztraceneBody(d.radky, bitmapa, sirka, vyska, "ESC* $sirka"), "ESC * 24 $sirka")
        }
    }

    /** Přeskakování prázdných řádků: `ESC J n` s libovolným `n` vedle dat se sekvencemi nic nevytvoří. */
    @Test
    fun sPreskakovanimAPosuvyVsechDelekProudJeBezSekvenci() {
        val nahoda = Random(4703)
        val sirka = 384
        val naRadek = sirka / 8
        for (prikaz in PrikazRastru.entries) {
            for (mezera in listOf(1, 3, 4, 5, 16, 20, 24, 48, 255, 256, 300)) {
                // pruh dat, mezera prázdných řádků, pruh dat
                val vyska = 24 + mezera + 24
                val bitmapa = ByteArray(naRadek * vyska) { i ->
                    val y = i / naRadek
                    if (y in 24 until 24 + mezera) 0 else nahoda.bajt()
                }
                val plan = PlanRastru(vyska) { od, h -> bitmapa.copyOfRange(od * naRadek, (od + h) * naRadek) }
                val proud = spoj(
                    sequenceOf(EscPos.vypln(), EscPos.init()) + EscPos.rastr(plan, sirka, prikaz, true) +
                        EscPos.konec(),
                )
                assertFalse(obsahujeRealTime(proud), "$prikaz mezera=$mezera")
                val d = DekoderEscPos(sirka).dekoduj(proud)
                assertTrue(d.chyby.isEmpty() && !d.utrzeno, "$prikaz $mezera ${d.chyby}")
            }
        }
    }

    /** Sekvence na první i poslední pozici dat pruhu (meze smyčky). */
    @Test
    fun sekvenceNaZacatkuANaKonciDatPruhuSeRozbije() {
        val sirka = 256
        val naRadek = sirka / 8
        val h = EscPos.PRUH_GS
        val bitmapa = ByteArray(naRadek * h)
        bitmapa[0] = 0x10
        bitmapa[1] = 0x04
        bitmapa[bitmapa.size - 2] = 0x10
        bitmapa[bitmapa.size - 1] = 0x14
        val plan = PlanRastru(h) { od, n -> bitmapa.copyOfRange(od * naRadek, (od + n) * naRadek) }
        val davka = EscPos.rastr(plan, sirka, PrikazRastru.GS_V_0, false).single()
        val data = davka.bajty.copyOfRange(davka.hlavicka, davka.bajty.size)
        val ocekavane = bitmapa.copyOf().also {
            it[0] = 0
            it[it.size - 2] = 0
        }
        assertContentEquals(ocekavane, data)
        // hlavička se nemění
        assertContentEquals(
            byteArrayOf(0x1D, 0x76, 0x30, 0, naRadek.toByte(), 0, h.toByte(), 0),
            davka.bajty.copyOfRange(0, davka.hlavicka),
        )
    }

    /** `ESC *`: sekvence v prvním sloupci a těsně před koncovým `LF`. */
    @Test
    fun hvezdickaSekvenceNaMezichDatSeRozbijeALfZustane() {
        val sirka = 256
        val naRadek = sirka / 8
        // sloupec 0: bajty 10 04 00, poslední sloupec: 00 10 05
        val bitmapa = ByteArray(naRadek * 24)
        fun nastav(x: Int, y: Int) {
            val i = y * naRadek + x / 8
            bitmapa[i] = (bitmapa[i].toInt() or (0x80 shr (x % 8))).toByte()
        }
        nastav(0, 3) // 0x10 v prvním bajtu sloupce 0
        nastav(0, 8 + 5) // 0x04 ve druhém bajtu sloupce 0
        nastav(sirka - 1, 8 + 3) // 0x10 ve druhém bajtu posledního sloupce
        nastav(sirka - 1, 16 + 5) // 0x04 …
        nastav(sirka - 1, 16 + 7) // … a 0x01 = 0x05 ve třetím bajtu
        val plan = PlanRastru(24) { od, n -> bitmapa.copyOfRange(od * naRadek, (od + n) * naRadek) }
        val davky = EscPos.rastr(plan, sirka, PrikazRastru.ESC_HVEZDICKA_24, false).toList()
        val data = davky.single { it.radku > 0 }
        val b = data.bajty
        val z = data.hlavicka
        assertEquals(0, b[z].toInt(), "0x10 před 0x04 v prvním sloupci")
        assertEquals(0x04, b[z + 1].toInt())
        assertEquals(0, b[b.size - 3].toInt(), "0x10 před 0x05 v posledním sloupci")
        assertEquals(0x05, b[b.size - 2].toInt())
        assertEquals(0x0A, b.last().toInt(), "koncový LF")
    }
}
