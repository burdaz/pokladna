package cz.ok3nko.pokladna.ui.components

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Kdy jsou části řádku vedle sebe a kdy pod sebou; px = dp (hustota 1). */
class VejdeSeVedleTest {
    @Test
    fun vedleSebeDokudSeNelomiSlovo() {
        // iPhone SE (343 dp), stav 179 dp: na číslo dokladu zbývá 152 dp
        assertTrue(vejdeSeVedle(sirka = 343, mezera = 12, prava = 179, nejdelsiSlovo = 120))
        assertTrue(vejdeSeVedle(sirka = 343, mezera = 12, prava = 179, nejdelsiSlovo = 152))
        assertFalse(vejdeSeVedle(sirka = 343, mezera = 12, prava = 179, nejdelsiSlovo = 153))
    }

    @Test
    fun podSebouKdyzPravaCastZabereCelouSirku() {
        assertFalse(vejdeSeVedle(sirka = 343, mezera = 12, prava = 343, nejdelsiSlovo = 1))
        assertFalse(vejdeSeVedle(sirka = 343, mezera = 12, prava = 335, nejdelsiSlovo = 0))
    }
}
