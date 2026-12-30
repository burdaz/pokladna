package cz.ok3nko.pokladna.qr

import cz.ok3nko.pokladna.core.qr.QrKoder
import cz.ok3nko.pokladna.core.qr.Spayd
import cz.ok3nko.pokladna.core.qr.VysledekQr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Velikost QR kódu na QR obrazovce; px = dp (hustota 1). */
class QrRozlozeniTest {
    private fun strana(sirka: Int, vyrez: Int, ostatni: Int = OSTATNI, modulu: Int = MODULU_NEJDELSI) =
        stranaQr(sirka, vyrez, ostatni, modulu, MIN_MODUL.value)

    @Test
    fun naVysokemDisplejiSeNemeni() {
        // 411×914 a hranice, kdy se vše právě vejde
        assertEquals(379, strana(379, 600))
        assertEquals(379, strana(379, 379 + OSTATNI))
    }

    @Test
    fun naNizkemDisplejiSeZmensiJenOPotrebne() {
        assertEquals(378, strana(379, 378 + OSTATNI))
        // výřez asi jako iPhone SE a 360×640
        listOf(343 to 402, 328 to 360).forEach { (sirka, vyrez) ->
            val s = strana(sirka, vyrez)
            assertEquals(vyrez, s + OSTATNI, "kód, pruh a částka přesně vyplní výřez")
            assertTrue(s < sirka)
        }
    }

    /** Pod nejmenší modul se nejde: částka by se nevešla ani tak, kód proto zůstane celý a obsah se posouvá. */
    @Test
    fun podNejmensiModulSeNezmensuje() {
        val nejmensi = 128 // 2,6 × (41 + 8) = 127,4
        assertEquals(nejmensi, strana(343, nejmensi + OSTATNI))
        assertEquals(343, strana(343, nejmensi - 1 + OSTATNI))
        assertEquals(343, strana(343, 100, ostatni = 300))
        // menší matice snese menší kód
        assertEquals(nejmensi - 1, strana(343, nejmensi - 1 + OSTATNI, modulu = 25))
    }

    /** Nejdelší obsah platby (největší částka, okamžitá, zpráva 60 znaků) má 41 modulů. */
    @Test
    fun nejdelsiPlatba() {
        val text = "SPD*1.0*ACC:CZ6508000000192000145399*AM:9999999.99*CC:CZK*PT:IP*MSG:" +
            "A".repeat(Spayd.MAX_ZPRAVA) + "*X-VS:2612345678"
        assertEquals(MODULU_NEJDELSI, assertIs<VysledekQr.Ok>(QrKoder.koduj(text)).matice.velikost)
    }

    private companion object {
        /** Pruh 48, dvě mezery po 12 a částka 44. */
        const val OSTATNI = 116
        const val MODULU_NEJDELSI = 41
    }
}
