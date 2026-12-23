package cz.ok3nko.pokladna.nastaveni.uctenka

import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.uctenka.MistoTextu
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.ValidaceVzhledu
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Čistá funkce `VzorUctenky.sestav` (docs/51 kap. 8.2): rámec VZOR, číslo „VZOR“, prodejce, vlastní text. */
class VzorUctenkyTest {
    private val vzor = TextyVzoru(
        texty = testTextyUctenky().copy(testovaciProstredi = "VZOR – NENÍ DOKLAD", eetCeka = "EET: VZOR"),
        prodejce = "Název prodejce",
        adresa = "Adresa prodejce",
        polozka1 = "Ukázková položka A",
        polozka2 = "Ukázková položka B",
        cislo = "VZOR",
    )

    private val prodejce = UdajeProdejce(
        jmeno = "Jan Novák",
        ico = "12345679",
        adresa = "Medová 1",
        provozovna = "Stánek u nádraží",
        textPaticka = "Stará záložní patička",
        vychoziPopis = null,
        iban = null,
        qrZprava = null,
    )

    private fun sestav(konec: List<OdstavecTextu>, p: UdajeProdejce? = prodejce): Uctenka =
        VzorUctenky.sestav(p, konec, vzor, CAS)

    private fun Uctenka.texty(): List<String> = radky.mapNotNull {
        when (it) {
            is Radek.Text -> it.text
            is Radek.Upozorneni -> it.text
            is Radek.Nadpis -> it.text
            is Radek.Hodnota -> it.popis + " " + it.hodnota
            is Radek.Polozka -> it.nazev
            else -> null
        }
    }

    /** Nejvyšší povolený text: 5 × 100 znaků velikosti S (500 znaků, v rámci 16 řádků). */
    private fun maximum(): List<OdstavecTextu> {
        val o = List(5) { i -> OdstavecTextu(('a' + i).toString().repeat(100), VelikostTextu.S) }
        assertNotNull(ValidaceVzhledu.odstavce(o, MistoTextu.KONEC).odstavce, "předpoklad: maximum je platný text")
        return o
    }

    @Test
    fun prvniAPosledniRadekJeVzorBezTextuISMaximemTextu() {
        for (konec in listOf(emptyList(), listOf(OdstavecTextu("Děkujeme")), maximum())) {
            val u = sestav(konec)
            assertEquals("VZOR – NENÍ DOKLAD", (u.radky.first() as Radek.Upozorneni).text)
            assertEquals("VZOR – NENÍ DOKLAD", (u.radky.last() as Radek.Upozorneni).text)
            assertEquals(2, u.radky.count { it is Radek.Upozorneni })
        }
    }

    @Test
    fun cisloDokladuJeVzorAEetJeVzor() {
        val t = sestav(maximum()).texty()
        assertTrue(t.any { it.startsWith("Doklad č. VZOR") }, "číslo dokladu je VZOR: $t")
        assertFalse(t.any { Regex("""\d{10}""").containsMatchIn(it) }, "žádné číslo ve tvaru RRZNNNNNNN")
        assertTrue("EET: VZOR" in t)
        assertEquals("VZOR", vzor.cislo)
    }

    @Test
    fun vlastniTextLeziMeziOddelovaciAMaximumSeVejde() {
        val konec = maximum()
        val radky = sestav(konec).radky
        val prvni = radky.indexOfFirst { it is Radek.Text && it.text == konec.first().text }
        val posledni = radky.indexOfFirst { it is Radek.Text && it.text == konec.last().text }
        assertTrue(prvni > 0 && posledni > prvni)
        assertTrue(radky[prvni - 1] === Radek.Oddelovac, "oddělovač před textem")
        assertTrue(radky[posledni + 1] === Radek.Oddelovac, "oddělovač za textem")
        val blok = radky.subList(prvni, posledni + 1)
        assertEquals(konec.map { it.text }, blok.map { (it as Radek.Text).text })
        assertEquals(konec.map { it.velikost }, blok.map { (it as Radek.Text).velikost })
    }

    @Test
    fun textPridaOddelovace() {
        val bez = sestav(emptyList()).radky.count { it === Radek.Oddelovac }
        val s = sestav(listOf(OdstavecTextu("Text"))).radky.count { it === Radek.Oddelovac }
        assertTrue(s > bez, "bez textu $bez oddělovačů, s textem $s")
    }

    @Test
    fun zaloznaPatickaProdejceSeDoVzoruNedava() {
        val t = sestav(emptyList()).texty()
        assertTrue(t.none { "Stará záložní patička" in it }, "vzor ukazuje jen text z editoru")
        assertTrue("Jan Novák" in t)
    }

    @Test
    fun bezProdejceNeboSPrazdnymiUdajiMaNahradniUdaje() {
        assertTrue("Název prodejce" in sestav(emptyList(), null).texty())
        val t = sestav(emptyList(), prodejce.copy(jmeno = "  ", adresa = "")).texty()
        assertTrue("Název prodejce" in t)
        assertTrue(t.any { "Adresa prodejce" in it })
    }

    @Test
    fun sestaveniJeCistaFunkceBezVedlejsichEfektu() {
        val konec = listOf(OdstavecTextu("A"), OdstavecTextu("B"))
        val kopie = konec.toList()
        val a = sestav(konec).texty()
        assertEquals(a, sestav(konec).texty())
        assertEquals(kopie, konec)
        assertEquals(2, a.count { it == "VZOR – NENÍ DOKLAD" })
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
