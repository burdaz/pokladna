package cz.ok3nko.pokladna.core.db

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Opakovatelnost otisků (docs/32 kap. 5.4): [OTISKY] musí jít zreprodukovat z `.sq` (čerstvá DB) a `databases/N.db`
 * (bez zápisu, stejným výpočtem jako generátor). Ručně podstrčený hash by v CI (`:core:jvmTest`) shodil tento test.
 * Výjimka: u vydaných verzí ([OTISKY_VYDANE]) smí [OTISKY] obsahovat navíc dosavadní varianty (generátor je jen
 * přidává) – tam se kontroluje, že vše zreprodukované v [OTISKY] je.
 */
class OtiskReprodukceTest {

    private fun spocti() = OtiskReprodukce.spocti(
        File(System.getProperty("pokladna.schemaDatabases") ?: error("chybí pokladna.schemaDatabases")),
        OTISKY_VYDANE,
        emptyMap(),
    )

    @Test
    fun otiskyJdouZreprodukovat() {
        val v = spocti().otisky
        assertEquals(OTISKY.keys, v.keys, "množina verzí")
        for ((verze, objekty) in v) {
            val skutecne = OTISKY.getValue(verze)
            if (verze in OTISKY_VYDANE) {
                assertEquals(objekty.keys, skutecne.keys, "v$verze (vydaná): množina objektů")
                for ((k, o) in objekty) {
                    assertTrue(skutecne.getValue(k).containsAll(o), "v$verze $k: chybí zreprodukovaný otisk")
                }
            } else {
                assertEquals(objekty.mapValues { it.value.toSet() }, skutecne.mapValues { it.value.toSet() }, "v$verze")
            }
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
