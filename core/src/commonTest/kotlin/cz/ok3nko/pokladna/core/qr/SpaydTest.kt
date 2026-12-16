package cz.ok3nko.pokladna.core.qr

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.konfigurace.Iban
import cz.ok3nko.pokladna.core.konfigurace.VysledekUctu
import cz.ok3nko.pokladna.core.model.Halere
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SPAYD (docs/34 kap. 4.1–4.3). */
class SpaydTest {
    private val iban = assertIs<VysledekUctu.Ok>(Iban.parsuj("19-2000145399/0800")).iban

    private fun platba(
        castka: Long = 4_500,
        vs: String = "2700000001",
        zprava: String? = null,
        prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
        okamzita: Boolean = false,
    ) = PlatbaQr(iban, Halere(castka), vs, zprava, prostredi, okamzita)

    @Test
    fun okamzitaPlatbaPtIp() {
        assertEquals(
            "SPD*1.0*ACC:CZ6508000000192000145399*AM:45.00*CC:CZK*PT:IP*X-VS:2700000001",
            text(platba(okamzita = true)),
        )
        assertEquals(
            "SPD*1.0*ACC:CZ6508000000192000145399*AM:480.50*CC:CZK*PT:IP*MSG:PLATBA ZA ZBOZI*X-VS:1234567890",
            text(platba(48_050, "1234567890", "Platba za zboží", okamzita = true)),
        )
        assertFalse(text(platba(okamzita = false)).contains("PT:"))
        // výchozí hodnota parametru konstruktoru je zapnuto
        val vychozi = PlatbaQr(iban, Halere(100), "2700000001", null, EetEnvironment.PRODUKCE)
        assertTrue(text(vychozi).contains("*CC:CZK*PT:IP*X-VS:"))
    }

    @Test
    fun okamzitaPlatbaAlfanumerickaSadaADelka() {
        val sada = QrKoder.ALFANUMERICKE_ZNAKY.toSet()
        val zprava = "Y".repeat(100)
        for (p in EetEnvironment.entries) {
            val s = text(platba(zprava = zprava, prostredi = p, okamzita = true))
            val bez = text(platba(zprava = zprava, prostredi = p, okamzita = false))
            assertTrue(s.all { it in sada })
            assertEquals(bez.length + "PT:IP*".length, s.length)
            assertEquals(7, s.count { it == '*' })
            assertIs<VysledekQr.Ok>(QrKoder.koduj(s))
        }
    }

    private fun text(p: PlatbaQr): String = assertIs<VysledekSpayd.Ok>(Spayd.sestav(p)).text

    private fun chyba(p: PlatbaQr): ChybaSpayd = assertIs<VysledekSpayd.Chyba>(Spayd.sestav(p)).chyba

    private fun norm(vstup: String?) = Spayd.normalizujZpravu(vstup)

    @Test
    fun referencniRetezec() {
        assertEquals(
            "SPD*1.0*ACC:CZ6508000000192000145399*AM:480.50*CC:CZK*MSG:PLATBA ZA ZBOZI*X-VS:1234567890",
            text(platba(48_050, "1234567890", "Platba za zboží")),
        )
        assertEquals(
            "SPD*1.0*ACC:CZ6508000000192000145399*AM:45.00*CC:CZK*X-VS:2700000001",
            text(platba()),
        )
    }

    @Test
    fun castkaNaHranicich() {
        assertTrue(text(platba(1)).contains("*AM:0.01*"))
        assertTrue(text(platba(9)).contains("*AM:0.09*"))
        assertTrue(text(platba(99)).contains("*AM:0.99*"))
        assertTrue(text(platba(100)).contains("*AM:1.00*"))
        assertTrue(text(platba(101)).contains("*AM:1.01*"))
        assertTrue(text(platba(Spayd.MAX_CASTKA_HAL)).contains("*AM:9999999.99*"))
        assertEquals(ChybaSpayd.CASTKA_NEKLADNA, chyba(platba(0)))
        assertEquals(ChybaSpayd.CASTKA_NEKLADNA, chyba(platba(-100)))
        assertEquals(ChybaSpayd.CASTKA_NAD_LIMIT, chyba(platba(Spayd.MAX_CASTKA_HAL + 1)))
        assertEquals(ChybaSpayd.CASTKA_NAD_LIMIT, chyba(platba(Long.MAX_VALUE)))
    }

    @Test
    fun variabilniSymbol() {
        val plnaSirka = "２７０００００００１"
        for (vs in listOf("", "123", "27000000011", "27000000a1", "270000000 ", plnaSirka)) {
            assertEquals(ChybaSpayd.VS_FORMAT, chyba(platba(vs = vs)), vs)
        }
    }

    @Test
    fun diakritikaCzSk() {
        val pangram = "PRILIS ZLUTOUCKY KUN UPEL DABELSKE ODY"
        assertEquals(pangram, norm("Příliš žluťoučký kůň úpěl ďábelské ódy"))
        assertEquals(pangram, norm("PŘÍLIŠ ŽLUŤOUČKÝ KŮŇ ÚPĚL ĎÁBELSKÉ ÓDY"))
        assertEquals("LSCTZYAIEOOANULR", norm("ľščťžýáíéóôäňúĺŕ"))
        assertEquals("LSCTZYAIEOOANULR", norm("ĽŠČŤŽÝÁÍÉÓÔÄŇÚĹŔ"))
        assertEquals("OU", norm("öü"))
        assertEquals("CESKY", norm("C${Char(0x030C)}esky")) // rozložený tvar (NFD)
    }

    @Test
    fun nepovoleneZnakyNaMezeru() {
        assertEquals("A B C D", norm("A*B%C:D"))
        assertEquals("A B C", norm("A\$B€C"))
        assertEquals("A B", norm("A\n\tB"))
        assertEquals("A B", norm("A😀B"))
        assertEquals("A+B-C.D/E 0123456789", norm("a+b-c.d/e 0123456789"))
        assertNull(norm(null))
        assertNull(norm(""))
        assertNull(norm("  *:% € "))
    }

    @Test
    fun orezAIdempotence() {
        val dlouha = "A".repeat(59) + " B" // ořez na 60 nechá koncovou mezeru → ořezat okraje
        assertEquals("A".repeat(59), norm(dlouha))
        assertEquals(60, norm("B".repeat(100))!!.length)
        val vstupy = listOf(dlouha, "  Příliš   žluťoučký  ", "A*B%C:D", "x".repeat(200), "ČČČ " + "Ž".repeat(70), "")
        for (vstup in vstupy) {
            val jednou = norm(vstup)
            assertEquals(jednou, norm(jednou), vstup)
        }
    }

    @Test
    fun predponaTestJenVPlaygroundu() {
        assertTrue(text(platba(zprava = "Med", prostredi = EetEnvironment.PRODUKCE)).contains("*MSG:MED*"))
        assertTrue(text(platba(zprava = "Med", prostredi = EetEnvironment.PLAYGROUND)).contains("*MSG:TEST MED*"))
        assertTrue(text(platba(zprava = null, prostredi = EetEnvironment.PLAYGROUND)).contains("*MSG:TEST*"))
        assertTrue(text(platba(zprava = "  ", prostredi = EetEnvironment.PLAYGROUND)).contains("*MSG:TEST*"))
        assertFalse(text(platba(zprava = null, prostredi = EetEnvironment.PRODUKCE)).contains("MSG"))
    }

    /** N1: předpona se přidává před ořezem, takže ji dlouhá zpráva nevytlačí. */
    @Test
    fun predponaPredOrezem() {
        val s = text(platba(zprava = "Y".repeat(100), prostredi = EetEnvironment.PLAYGROUND))
        val msg = s.substringAfter("*MSG:").substringBefore("*")
        assertEquals("TEST " + "Y".repeat(55), msg)
        assertEquals(60, msg.length)
    }

    @Test
    fun vystupJenVAlfanumerickeSade() {
        val sada = QrKoder.ALFANUMERICKE_ZNAKY.toSet()
        val vstupy = listOf(
            "Příliš žluťoučký kůň",
            "a*b%c:d",
            "€\$£",
            "😀",
            "\u0000\u001F",
            "x".repeat(300),
            "ǅ ǆ ǈ",
            "ß",
            "İ ı",
        )
        for (z in vstupy) {
            for (p in EetEnvironment.entries) {
                for (ok in listOf(false, true)) {
                    val s = text(platba(zprava = z, prostredi = p, okamzita = ok))
                    assertTrue(s.all { it in sada }, z)
                    val oddelovacu = 5 + (if (s.contains("*MSG:")) 1 else 0) + (if (ok) 1 else 0)
                    assertEquals(oddelovacu, s.count { it == '*' }, z) // pevný počet oddělovačů
                    assertEquals(if (ok) 1 else 0, s.split("*").count { it == "PT:IP" }, z)
                    assertEquals(1, s.split("*").count { it.startsWith("X-VS:") }, z)
                    assertTrue(s.endsWith("*X-VS:2700000001"), z)
                    assertIs<VysledekQr.Ok>(QrKoder.koduj(s), z) // text projde kodérem
                }
            }
        }
    }

    @Test
    fun vypisyBezIbanuASpaydu() {
        // chyby se vracejí hodnotou; výsledky ani platba neprozradí IBAN ani SPAYD
        val p = platba(zprava = "*%:", castka = 0)
        val r = Spayd.sestav(p)
        val ok = Spayd.sestav(platba())
        for (s in listOf(p.toString(), r.toString(), ok.toString())) {
            assertFalse(s.contains("CZ65"), s)
            assertFalse(s.contains("2000145399"), s)
            assertFalse(s.contains("SPD"), s)
        }
    }
}
