package cz.ok3nko.pokladna.printing

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Real-time příkazy (`DLE EOT`, `DLE ENQ`, `DLE DC4`) v datech rastru a stavový dotaz (docs/47 kap. 13.4, O1).
 * Na úlohu smí být právě jeden `DLE EOT`: ten, který zapíše `CekaniNaKonec`.
 */
class EscPosRealTimeTest {
    private val druhySekvenci = listOf(0x04, 0x05, 0x14)

    private fun spoj(davky: Sequence<DavkaTisku>): ByteArray = davky.fold(ByteArray(0)) { a, d -> a + d.bajty }

    /** Plán daný černými body; `ESC *` a `GS v 0` z něj poskládají bajty samy. */
    private fun plan(sirka: Int, vyska: Int, cerna: (x: Int, y: Int) -> Boolean) = PlanRastru(vyska) { od, h ->
        val bity = ByteArray(sirka / 8 * h)
        for (y in 0 until h) {
            for (x in 0 until sirka) {
                if (cerna(x, od + y)) {
                    val i = y * sirka / 8 + x / 8
                    bity[i] = (bity[i].toInt() or (0x80 shr (x % 8))).toByte()
                }
            }
        }
        bity
    }

    /** Řádky rastru: bajty 0x10 a [druhy] se střídají (`GS v 0` je pošle beze změny, nejhorší případ). */
    private fun planGs(sirka: Int, vyska: Int, druhy: Int) = PlanRastru(vyska) { _, h ->
        ByteArray(sirka / 8 * h) { i -> if (i % 2 == 0) 0x10 else druhy.toByte() }
    }

    /** `ESC *` 24: sloupec = tři bajty, `10 druhy 00` (řádek 3 a řádky druhého bajtu). */
    private fun planSloupce24(sirka: Int, vyska: Int, druhy: Int) = plan(sirka, vyska) { _, y ->
        val v = y % 24
        v == 3 || bitDruhehoBajtu(v, druhy)
    }

    /** Řádek [v] (8–15) patří do druhého bajtu sloupce a odpovídající bit [druhy] je nastavený (MSB nahoře). */
    private fun bitDruhehoBajtu(v: Int, druhy: Int) = v in 8..15 && (druhy and (0x80 shr (v - 8))) != 0

    /** `ESC *` 8: sloupce se střídají `0x10` (sudé x) a [druhy] (liché x); bod = 3 řádky. */
    private fun planSloupce8(sirka: Int, vyska: Int, druhy: Int) = plan(sirka, vyska) { x, y ->
        val bod = y % 24 / 3
        val bajt = if (x % 2 == 0) 0x10 else druhy
        bajt and (0x80 shr bod) != 0
    }

    private fun obsahujeRealTime(b: ByteArray): Boolean =
        (0 until b.size - 1).any { b[it] == 0x10.toByte() && (b[it + 1].toInt() and 0xFF) in druhySekvenci }

    @Test
    fun dotazStavuJeDleEot1() {
        assertContentEquals(byteArrayOf(0x10, 0x04, 0x01), EscPos.dotazStavu())
    }

    @Test
    fun dotazJeJedinaRealTimeSekvenceVUloze() {
        // účtenka v textovém režimu i zkušební příkazy neobsahují DLE
        val text = spoj(EscPos.text(listOf("a b c ~", "0123456789")) + EscPos.konec())
        assertTrue(text.none { it == 0x10.toByte() })
        assertTrue(EscPos.init().bajty.none { it == 0x10.toByte() })
        assertTrue(EscPos.vypln().bajty.none { it == 0x10.toByte() })
        assertTrue(EscPos.konec().bajty.none { it == 0x10.toByte() })
    }

    @Test
    fun bajtyRastruNeobsahujiRealTimeVeVsechSirkachAPrikazech() {
        var proudu = 0
        for (sirka in 256..832 step 8) {
            for (druhy in druhySekvenci) {
                val plany = mapOf(
                    PrikazRastru.GS_V_0 to planGs(sirka, 40, druhy),
                    PrikazRastru.ESC_HVEZDICKA_24 to planSloupce24(sirka, 40, druhy),
                    PrikazRastru.ESC_HVEZDICKA_8 to planSloupce8(sirka, 40, druhy),
                )
                for ((prikaz, p) in plany) {
                    for (preskakovat in listOf(false, true)) {
                        val proud = spoj(
                            sequenceOf(EscPos.init(), EscPos.vypln()) +
                                EscPos.rastr(p, sirka, prikaz, preskakovat) + EscPos.konec(),
                        )
                        assertTrue(!obsahujeRealTime(proud), "$sirka $prikaz $preskakovat ${druhy.toString(16)}")
                        proudu++
                    }
                }
            }
        }
        assertEquals(((832 - 256) / 8 + 1) * 3 * 3 * 2, proudu)
    }

    @Test
    fun kontrolaDetektoruRealTime() {
        assertTrue(obsahujeRealTime(byteArrayOf(0x01, 0x10, 0x04)))
        assertTrue(obsahujeRealTime(byteArrayOf(0x10, 0x05)))
        assertTrue(obsahujeRealTime(byteArrayOf(0x10, 0x14, 0x00)))
        assertTrue(!obsahujeRealTime(byteArrayOf(0x10, 0x00, 0x04)))
        assertTrue(!obsahujeRealTime(byteArrayOf(0x04, 0x10)))
    }

    @Test
    fun rozbitiSekvenceZmeniVytiskNejvysJedenBodNaSekvenci() {
        val sirka = 256
        val vyska = 48
        // každý řádek začíná bajty 10 05: pixel x = 3 prvního bajtu zmizí, ostatní zůstane
        val p = PlanRastru(vyska) { _, h ->
            ByteArray(sirka / 8 * h) { i ->
                when (i % (sirka / 8)) {
                    0 -> 0x10
                    1 -> 0x05
                    else -> 0
                }
            }
        }
        val dekoder = DekoderEscPos(sirka).dekoduj(spoj(EscPos.rastr(p, sirka, PrikazRastru.GS_V_0, false)))
        assertTrue(dekoder.chyby.isEmpty(), dekoder.chyby.toString())
        assertEquals(vyska, dekoder.radky.size)
        var rozdilu = 0
        for (r in dekoder.radky) {
            for (x in 0 until sirka) {
                // původní bitmapa: 0x10 = pixel 3, 0x05 = pixely 5 a 7 druhého bajtu
                val puvodne = x == 3 || x == 8 + 5 || x == 8 + 7
                if (r[x] != puvodne) rozdilu++
            }
        }
        assertEquals(vyska, rozdilu, "jeden bod na sekvenci (řádek)")
    }
}
