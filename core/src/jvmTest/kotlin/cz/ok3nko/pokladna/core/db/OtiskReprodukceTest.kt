package cz.ok3nko.pokladna.core.db

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Opakovatelnost otisků (docs/32 kap. 5.4): [OTISKY] musí jít zreprodukovat z `.sq` (čerstvá DB) a `databases/N.db`
 * (bez zápisu, stejným výpočtem jako generátor). Ručně podstrčený hash by v CI (`:core:jvmTest`) shodil tento test.
 * Rovnost je přesná pro všechny verze včetně vydaných (`reprodukce ∪ OTISKY_VYDANE`); nic navíc se nelegalizuje.
 */
class OtiskReprodukceTest {

    private fun spocti() = OtiskReprodukce.spocti(
        File(System.getProperty("pokladna.schemaDatabases") ?: error("chybí pokladna.schemaDatabases")),
        OTISKY_VYDANE,
    )

    @Test
    fun otiskyJdouZreprodukovat() {
        val v = spocti().otisky
        assertEquals(OTISKY.keys, v.keys, "množina verzí")
        for ((verze, objekty) in v) {
            val skutecne = OTISKY.getValue(verze)
            assertEquals(objekty.mapValues { it.value.toSet() }, skutecne.mapValues { it.value.toSet() }, "v$verze")
        }
    }

    @Test
    fun klicePouzivajiPresneDveDvojtecky() {
        for ((verze, objekty) in OTISKY) {
            for (k in objekty.keys) assertEquals(2, k.count { it == ':' }, "v$verze: klíč $k")
        }
    }

    @Test
    fun otiskyMajiTvarSha256() {
        val hex = Regex("^[0-9a-f]{64}$")
        for ((verze, objekty) in OTISKY) {
            for ((k, o) in objekty) {
                assertTrue(o.isNotEmpty(), "v$verze $k: prázdná množina")
                assertTrue(o.all { hex.matches(it) }, "v$verze $k: neplatný otisk")
            }
        }
    }
}
