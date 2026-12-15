package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** U10 (docs/34): název doplňku je vyhrazený, položku s ním obsluha zadat nesmí. */
class VyhrazeneNazvyDoplnkuTest {
    private val pravidla = ValidaceProdeje.PravidlaDoplnku(zaokrouhleni = true, spropitne = true, maxSpropitne = null)

    private fun polozka(nazev: String) = NovaPolozka(nazev, 1000, Halere(1000), Halere(1000))

    private fun vysledek(nazev: String) = ValidaceProdeje.polozky(listOf(polozka(nazev)), 1000, null, pravidla)

    @Test
    fun obsluhaNesmiZadatVyhrazenyNazev() {
        for (nazev in listOf(NazvyDoplnku.ZAOKROUHLENI, NazvyDoplnku.SPROPITNE, "  Spropitné ")) {
            val v = vysledek(nazev)
            assertIs<ValidaceProdeje.Vysledek.Chyba>(v, nazev)
            assertEquals(ChybaVstupu.Polozka(0), v.chyba, nazev)
        }
    }

    @Test
    fun podobnyNazevProjde() {
        assertIs<ValidaceProdeje.Vysledek.Ok>(vysledek("Spropitné pro kuchaře"))
        assertIs<ValidaceProdeje.Vysledek.Ok>(vysledek("zaokrouhlení"))
    }

    @Test
    fun syntetickaPolozkaDoplnkuVznikaDal() {
        val v = ValidaceProdeje.polozky(listOf(polozka("Káva")), 1050, Doplnek.Spropitne(Halere(50)), pravidla)
        assertIs<ValidaceProdeje.Vysledek.Ok>(v)
        assertEquals(listOf("Káva", NazvyDoplnku.SPROPITNE), v.polozky.map { it.nazev })
    }

    @Test
    fun stornoPolozkaSVyhrazenymNazvemJeOdmitnuta() {
        val pravidlaStorna = ValidaceProdeje.PravidlaDoplnku(zaokrouhleni = true, spropitne = false, maxSpropitne = null)
        for (nazev in listOf(NazvyDoplnku.ZAOKROUHLENI, NazvyDoplnku.SPROPITNE)) {
            val zaporna = NovaPolozka(nazev, 1000, Halere(-1000), Halere(-1000))
            val v = ValidaceProdeje.polozky(listOf(zaporna), -1000, null, pravidlaStorna)
            assertIs<ValidaceProdeje.Vysledek.Chyba>(v, nazev)
            assertEquals(ChybaVstupu.Polozka(0), v.chyba, nazev)
        }
    }

    @Test
    fun zakazaneZnakyMimoBmpAOsamoceneNahradni() {
        val zakazane = listOf(
            "Med󠀁", // U+E0001 LANGUAGE TAG
            "Med󠀠", // U+E0020 TAG SPACE
            "Med󠁿", // U+E007F CANCEL TAG
            "Med𝅳", // U+1D173 MUSICAL SYMBOL BEGIN BEAM
            "Med𝅺", // U+1D17A
            "Med𓐰", // U+13430 EGYPTIAN HIEROGLYPH VERTICAL JOINER
            "Med\uD800", // osamocený horní náhradní znak
            "Med\uDC00x", // osamocený dolní náhradní znak
            "Med\uD83D", // horní náhradní znak na konci
            "Med x",
            "Med x",
            "Med​x",
            "Med\u0007x",
        )
        for (z in zakazane) {
            assertNull(ValidaceProdeje.ocistiPopis(z), z.map { it.code.toString(16) }.toString())
            assertIs<ValidaceProdeje.Vysledek.Chyba>(vysledek(z), z.map { it.code.toString(16) }.toString())
        }
    }

    @Test
    fun emojiAPlatneParyMimoBmpProjdou() {
        assertEquals("Med 🍯", ValidaceProdeje.ocistiPopis("Med 🍯"))
        assertEquals("😀", ValidaceProdeje.ocistiPopis("😀"))
        assertIs<ValidaceProdeje.Vysledek.Ok>(vysledek("Med 🍯"))
        assertEquals("𝄞 klíč", ValidaceProdeje.ocistiPopis("𝄞 klíč")) // U+1D11E, kategorie So
    }

    @Test
    fun ocistiPopis() {
        assertEquals("Med", ValidaceProdeje.ocistiPopis("  Med "))
        assertNull(ValidaceProdeje.ocistiPopis(""))
        assertNull(ValidaceProdeje.ocistiPopis("   "))
        assertNull(ValidaceProdeje.ocistiPopis("a".repeat(101)))
        assertEquals("a".repeat(100), ValidaceProdeje.ocistiPopis("a".repeat(100)))
        assertNull(ValidaceProdeje.ocistiPopis("Med​ový"))
        assertNull(ValidaceProdeje.ocistiPopis("Med\nový"))
    }
}
