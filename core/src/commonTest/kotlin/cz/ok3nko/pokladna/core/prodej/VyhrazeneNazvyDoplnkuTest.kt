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
        val pravidlaStorna = ValidaceProdeje.PravidlaDoplnku(true, spropitne = false, maxSpropitne = null)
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

    /** Kódový bod jako text (i mimo BMP); zdroj bez neviditelných znaků. */
    private fun kb(cp: Int): String = if (cp < 0x10000) {
        Char(cp).toString()
    } else {
        val v = cp - 0x10000
        "" + Char(0xD800 + (v shr 10)) + Char(0xDC00 + (v and 0x3FF))
    }

    @Test
    fun zakazaneKodoveBodyPodleCisel() {
        val zakazane = listOf(
            0x2028, 0x2029, 0x200B, 0x200F, 0x202A, 0x202E, 0x2066, 0x2069, 0xFEFF, 0x00AD, 0x0000, 0x007F, 0x0085,
            0xD800, 0xDBFF, 0xDC00, 0xDFFF,
            0xE0001, 0xE0020, 0xE0041, 0xE007F, 0x1D173, 0x1D17A, 0x13430, 0x1343F, 0x1BCA0, 0x1BCA3, 0x110BD, 0x110CD,
        )
        for (cp in zakazane) {
            assertNull(ValidaceProdeje.ocistiPopis("Med " + kb(cp) + " x"), cp.toString(16))
            assertNull(ValidaceProdeje.ocistiPopis(kb(cp)), cp.toString(16))
        }
        // osamocený horní náhradní znak před běžným písmenem a na konci
        assertNull(ValidaceProdeje.ocistiPopis("Med " + kb(0xD83D) + "a"))
        assertNull(ValidaceProdeje.ocistiPopis("Med " + kb(0xD83D)))
        // sousední povolené body Cf okolí (U+1D172, U+1D17B jsou kategorie Mn, ne Cf) neblokují
        for (cp in listOf(0x1D172, 0x1D17B, 0xE0000, 0xE0080, 0x1F36F, 0x1F600, 0x10000, 0x10FFFF)) {
            assertEquals("Med " + kb(cp), ValidaceProdeje.ocistiPopis("Med " + kb(cp)), cp.toString(16))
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
