package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Vydané verze (docs/32 kap. 5.4): `OTISKY[v] ⊇ OTISKY_VYDANE[v]` pro každou vydanou verzi – generátor k vydané verzi
 * jen přidává varianty. Vazbu verze každého tagu `v*` na [OTISKY_VYDANE] hlídá CI (`tools/ci/kontrola-otisku.sh`).
 */
class OtiskVydaneTest {

    @Test
    fun povoleneOtiskyObsahujiVsechnyVydane() {
        for ((verze, vydane) in OTISKY_VYDANE) {
            val povolene = OTISKY[verze] ?: error("OTISKY neobsahuje vydanou verzi $verze")
            for ((klic, otisky) in vydane) {
                assertTrue(
                    povolene[klic].orEmpty().containsAll(otisky),
                    "vydaná verze $verze: z objektu $klic zmizel vydaný otisk",
                )
            }
            assertEquals(vydane.keys - povolene.keys, emptySet(), "vydaná verze $verze: zmizel objekt")
        }
    }

    @Test
    fun vydaneJsouNeprazdne() {
        for ((verze, vydane) in OTISKY_VYDANE) {
            assertTrue(vydane.isNotEmpty(), "vydaná verze $verze: prázdná mapa objektů")
            for ((klic, otisky) in vydane) assertTrue(otisky.isNotEmpty(), "vydaná verze $verze $klic: prázdná množina")
        }
    }

    @Test
    fun vydaneVerzeJsouNejvyseAktualni() {
        assertTrue(OTISKY_VYDANE.keys.all { it in 1..PokladnaDb.Schema.version })
    }
}
