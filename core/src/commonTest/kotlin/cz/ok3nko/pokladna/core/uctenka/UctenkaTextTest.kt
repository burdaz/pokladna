package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import kotlin.test.Test
import kotlin.test.assertEquals

/** Snímky textové účtenky 32 a 48 znaků (docs/34 kap. 7, 10). Čas 7. 1. 2027 15:32 SEČ. */
class UctenkaTextTest {
    private fun text(v: Vydani, znaku: Int) = TextovaUctenka.vykresli(SestaveniUctenky.sestav(v, TEXTY), znaku)

    private val cara32 = "-".repeat(32)
    private val cara48 = "-".repeat(48)
    private val rovna32 = "=".repeat(32)
    private val rovna48 = "=".repeat(48)

    private val hlavicka32 = """
        |        Včelařství Novák
        |  IČO 12345678 · Neplátce DPH
        |     Medová 1, 602 00 Brno
        |$cara32
    """.trimMargin()

    private val hlavicka48 = """
        |                Včelařství Novák
        |          IČO 12345678 · Neplátce DPH
        |             Medová 1, 602 00 Brno
        |$cara48
    """.trimMargin()

    private val eet32 = """
        |     EET: čeká na potvrzení
        |  EJ 181 · pokladna MOBIL-K7M3
    """.trimMargin()

    private val eet48 = """
        |             EET: čeká na potvrzení
        |          EJ 181 · pokladna MOBIL-K7M3
    """.trimMargin()

    @Test
    fun hotove32() = assertEquals(
        """
        |        Včelařství Novák
        |  IČO 12345678 · Neplátce DPH
        |     Medová 1, 602 00 Brno
        |--------------------------------
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |--------------------------------
        |Med květový 500 g
        |             2 × 180,00   360,00
        |--------------------------------
        |CELKEM                 360,00 Kč
        |Zaplaceno hotově
        |--------------------------------
        |     EET: čeká na potvrzení
        |  EJ 181 · pokladna MOBIL-K7M3
        """.trimMargin(),
        text(vydani(), 32),
    )

    @Test
    fun hotove48() = assertEquals(
        """
        |                Včelařství Novák
        |          IČO 12345678 · Neplátce DPH
        |             Medová 1, 602 00 Brno
        |------------------------------------------------
        |Doklad č. 2710000123            7. 1. 2027 15:32
        |------------------------------------------------
        |Med květový 500 g            2 × 180,00   360,00
        |------------------------------------------------
        |CELKEM                                 360,00 Kč
        |Zaplaceno hotově
        |------------------------------------------------
        |             EET: čeká na potvrzení
        |          EJ 181 · pokladna MOBIL-K7M3
        """.trimMargin(),
        text(vydani(), 48),
    )

    @Test
    fun jenCastkaSPopisem() = assertEquals(
        """
        |$hlavicka32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Med a svíčky              360,00
        |$cara32
        |CELKEM                 360,00 Kč
        |Zaplaceno hotově
        |$cara32
        |$eet32
        """.trimMargin(),
        text(vydani(polozky = emptyList(), popis = "Med a svíčky"), 32),
    )

    @Test
    fun qr() = assertEquals(
        """
        |$hlavicka32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Káva                      360,00
        |$cara32
        |CELKEM                 360,00 Kč
        |Zaplaceno převodem (QR)
        |$cara32
        |$eet32
        """.trimMargin(),
        text(vydani(doklad(hotove = 0, qr = 36_000), listOf(polozka("Káva", 1000, 36_000, 36_000))), 32),
    )

    private val kombinace = vydani(
        doklad(celkem = 100_000, hotove = 40_000, qr = 60_000),
        listOf(polozka("Stan", 1000, 100_000, 100_000)),
    )

    @Test
    fun hotoveAQr32() = assertEquals(
        """
        |$hlavicka32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Stan                    1 000,00
        |$cara32
        |CELKEM               1 000,00 Kč
        |Zaplaceno hotově       400,00 Kč
        |Zaplaceno převodem (QR)
        |                       600,00 Kč
        |$cara32
        |$eet32
        """.trimMargin(),
        text(kombinace, 32),
    )

    @Test
    fun hotoveAQr48() = assertEquals(
        """
        |$hlavicka48
        |Doklad č. 2710000123            7. 1. 2027 15:32
        |$cara48
        |Stan                                    1 000,00
        |$cara48
        |CELKEM                               1 000,00 Kč
        |Zaplaceno hotově                       400,00 Kč
        |Zaplaceno převodem (QR)                600,00 Kč
        |$cara48
        |$eet48
        """.trimMargin(),
        text(kombinace, 48),
    )

    @Test
    fun zaokrouhleni() = assertEquals(
        """
        |$hlavicka32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Čaj            3 × 27,20   81,60
        |Zaokrouhlení                0,40
        |$cara32
        |CELKEM                  82,00 Kč
        |Zaplaceno hotově
        |$cara32
        |$eet32
        """.trimMargin(),
        text(
            vydani(doklad(celkem = 8_200), listOf(polozka("Čaj", 3000, 2_720, 8_160), doplnek(ZAOKROUHLENI, 40))),
            32,
        ),
    )

    @Test
    fun spropitne() = assertEquals(
        """
        |$hlavicka32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Káva           2 × 40,00   80,00
        |Spropitné                  10,00
        |$cara32
        |CELKEM                  90,00 Kč
        |Zaplaceno hotově
        |$cara32
        |$eet32
        """.trimMargin(),
        text(
            vydani(doklad(celkem = 9_000), listOf(polozka("Káva", 2000, 4_000, 8_000), doplnek(SPROPITNE, 1_000))),
            32,
        ),
    )

    @Test
    fun stornoSVazbou() = assertEquals(
        """
        |$hlavicka32
        |STORNO dokladu č. 2710000100
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Med květový 500 g
        |           -2 × 180,00   -360,00
        |$cara32
        |CELKEM                -360,00 Kč
        |Vráceno hotově
        |$cara32
        |$eet32
        """.trimMargin(),
        text(
            vydani(
                doklad(typ = TypTrzby.STORNO, celkem = -36_000, puvodni = "2710000100"),
                listOf(polozka("Med květový 500 g", -2000, 18_000, -36_000)),
            ),
            32,
        ),
    )

    @Test
    fun stornoBezVazby() = assertEquals(
        """
        |$hlavicka32
        |STORNO – vrácení
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Med        -1 × 360,00   -360,00
        |$cara32
        |CELKEM                -360,00 Kč
        |Vráceno hotově
        |$cara32
        |$eet32
        """.trimMargin(),
        text(
            vydani(
                doklad(typ = TypTrzby.STORNO, celkem = -36_000),
                listOf(polozka("Med", -1000, 36_000, -36_000)),
            ),
            32,
        ),
    )

    @Test
    fun stornoBezPolozekSVazbouMaVychoziPopis() = assertEquals(
        """
        |$hlavicka32
        |STORNO dokladu č. 2710000100
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Vrácení k dokladu č. 2710000100
        |                          -50,00
        |$cara32
        |CELKEM                 -50,00 Kč
        |Vráceno převodem (QR)
        |$cara32
        |$eet32
        """.trimMargin(),
        text(
            vydani(
                doklad(typ = TypTrzby.STORNO, celkem = -5_000, hotove = 0, qr = -5_000, puvodni = "2710000100"),
                emptyList(),
            ),
            32,
        ),
    )

    @Test
    fun stornoBezPolozekBezVazbyMaVychoziPopisVraceni() = assertEquals(
        """
        |$hlavicka32
        |STORNO – vrácení
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Vrácení                   -50,00
        |$cara32
        |CELKEM                 -50,00 Kč
        |Vráceno hotově
        |$cara32
        |$eet32
        """.trimMargin(),
        text(vydani(doklad(typ = TypTrzby.STORNO, celkem = -5_000), emptyList()), 32),
    )

    @Test
    fun zadanyPopisMaPrednostPredVychozim() {
        val v = vydani(doklad(typ = TypTrzby.STORNO, celkem = -5_000), emptyList(), popis = "Vrácení svíčky")
        val radek = text(v, 32).lines().single { it.startsWith("Vrácení svíčky") }
        assertEquals("Vrácení svíčky" + " ".repeat(12) + "-50,00", radek)
    }

    @Test
    fun kopie() = assertEquals(
        """
        |$rovna32
        |             KOPIE
        |$rovna32
        |$hlavicka32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Med květový 500 g
        |             2 × 180,00   360,00
        |$cara32
        |CELKEM                 360,00 Kč
        |Zaplaceno hotově
        |$cara32
        |$eet32
        """.trimMargin(),
        text(vydani(jeKopie = true, poradi = 2), 32),
    )

    @Test
    fun playgroundJeNahoreIDole32() = assertEquals(
        """
        |$rovna32
        |  NEPLATNÝ DOKLAD – TESTOVACÍ
        |           PROSTŘEDÍ
        |$rovna32
        |$hlavicka32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Med květový 500 g
        |             2 × 180,00   360,00
        |$cara32
        |CELKEM                 360,00 Kč
        |Zaplaceno hotově
        |$cara32
        |$eet32
        |$rovna32
        |  NEPLATNÝ DOKLAD – TESTOVACÍ
        |           PROSTŘEDÍ
        |$rovna32
        """.trimMargin(),
        text(vydani(doklad(prostredi = EetEnvironment.PLAYGROUND)), 32),
    )

    @Test
    fun playgroundAKopie48() = assertEquals(
        """
        |$rovna48
        |     NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ
        |$rovna48
        |$rovna48
        |                     KOPIE
        |$rovna48
        |$hlavicka48
        |Doklad č. 2710000123            7. 1. 2027 15:32
        |$cara48
        |Med květový 500 g            2 × 180,00   360,00
        |$cara48
        |CELKEM                                 360,00 Kč
        |Zaplaceno hotově
        |$cara48
        |$eet48
        |$rovna48
        |     NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ
        |$rovna48
        """.trimMargin(),
        text(vydani(doklad(prostredi = EetEnvironment.PLAYGROUND), jeKopie = true), 48),
    )

    @Test
    fun pokSeLameJenZaPomlckou() {
        val v = vydani(doklad(stavEet = StavEet.POTVRZENA, pok = POK_UKAZKA))
        assertEquals(
            """
            |$cara32
            |            EET POK
            |    987a6be5-6af5-44f3-b4fc-
            |        987654321000-02
            |  EJ 181 · pokladna MOBIL-K7M3
            """.trimMargin(),
            text(v, 32).substringAfter("Zaplaceno hotově\n"),
        )
        assertEquals(
            """
            |$cara48
            |                    EET POK
            |    987a6be5-6af5-44f3-b4fc-987654321000-02
            |          EJ 181 · pokladna MOBIL-K7M3
            """.trimMargin(),
            text(v, 48).substringAfter("Zaplaceno hotově\n"),
        )
    }

    @Test
    fun odmitnutaTrzbaMaStejnyTextJakoCekajici() {
        val ceka = text(vydani(doklad(stavEet = StavEet.CEKA)), 32)
        assertEquals(ceka, text(vydani(doklad(stavEet = StavEet.ODMITNUTA)), 32))
        assertEquals(true, ceka.contains("EET: čeká na potvrzení"))
        assertEquals(false, ceka.contains("evidováno"))
    }

    @Test
    fun eicSeNikdyNetiskne() {
        val v = vydani()
        assertEquals("CZ12345678", v.doklad.eicPopl)
        assertEquals(false, text(v, 32).contains("CZ12345678"))
        assertEquals(false, text(v, 32).contains("EIČ"))
    }

    @Test
    fun vsPlatbyJeVeSvemRadku() {
        val t = text(vydani(doklad(hotove = 0, qr = 36_000, vs = "2710000124")), 32)
        assertEquals(true, t.contains("Zaplaceno převodem (QR)\nPlatba QR, VS 2710000124\n"))
    }

    private val dlouhy = polozka(
        "Velmi dlouhý název výrobku s přívlastkem a Nejdelšíslovobezmezerynaresetřetíhorádku",
        1500,
        12_345,
        18_518,
    )
    private val dlouhe = vydani(
        doklad(celkem = 18_518),
        listOf(dlouhy),
        PRODEJCE.copy(provozovna = "Stánek č. 12, Vánoční trhy náměstí Svobody"),
        vzhled = VzhledUctenky(
            listOf(OdstavecTextu("Děkujeme za nákup a těšíme se na Vaši další návštěvu u našeho stánku")),
        ),
    )

    @Test
    fun dlouheNazvyAZalomeniNaKodovemBode32() = assertEquals(
        """
        |        Včelařství Novák
        |  IČO 12345678 · Neplátce DPH
        |     Medová 1, 602 00 Brno
        |   Stánek č. 12, Vánoční trhy
        |        náměstí Svobody
        |$cara32
        |Doklad č. 2710000123
        |                7. 1. 2027 15:32
        |$cara32
        |Velmi dlouhý název výrobku s
        |přívlastkem a
        |Nejdelšíslovobezmezerynaresetřet
        |íhorádku   1,5 × 123,45   185,18
        |$cara32
        |CELKEM                 185,18 Kč
        |Zaplaceno hotově
        |$cara32
        |$eet32
        |$cara32
        |Děkujeme za nákup a těšíme se na
        |  Vaši další návštěvu u našeho
        |             stánku
        |$cara32
        """.trimMargin(),
        text(dlouhe, 32),
    )

    @Test
    fun dlouheNazvy48() = assertEquals(
        """
        |                Včelařství Novák
        |          IČO 12345678 · Neplátce DPH
        |             Medová 1, 602 00 Brno
        |   Stánek č. 12, Vánoční trhy náměstí Svobody
        |$cara48
        |Doklad č. 2710000123            7. 1. 2027 15:32
        |$cara48
        |Velmi dlouhý název výrobku s přívlastkem a
        |Nejdelšíslovobezmezerynaresetřetíhorádku
        |                           1,5 × 123,45   185,18
        |$cara48
        |CELKEM                                 185,18 Kč
        |Zaplaceno hotově
        |$cara48
        |$eet48
        |$cara48
        |  Děkujeme za nákup a těšíme se na Vaši další
        |            návštěvu u našeho stánku
        |$cara48
        """.trimMargin(),
        text(dlouhe, 48),
    )

    @Test
    fun nejvetsiCastka() {
        val v = vydani(
            doklad(celkem = 9_999_999_999),
            listOf(polozka("Zlato", 1000, 9_999_999_999, 9_999_999_999)),
        )
        val t = text(v, 32)
        assertEquals(true, t.contains("Zlato              99 999 999,99\n"))
        assertEquals(true, t.contains("CELKEM          99 999 999,99 Kč\n"))
    }

    private val obri = vydani(
        doklad(celkem = 5_000_000_000),
        listOf(polozka("Zboží", 500, 9_999_999_999, 5_000_000_000)),
    )

    private val desetinne = vydani(
        doklad(celkem = 152_413_806),
        listOf(polozka("Zboží", 123_456, 1_234_567, 152_413_806)),
    )

    private val stornoObri = vydani(
        doklad(typ = TypTrzby.STORNO, celkem = -152_413_806, puvodni = "2710000100"),
        listOf(polozka("Vrácená zásilka velmi drahého zboží", -123_456, 1_234_567, -152_413_806)),
    )

    @Test
    fun zadnyRadekNepresahneSirku() {
        for (v in listOf(vydani(), dlouhe, kombinace, obri, desetinne, stornoObri)) {
            for (w in listOf(32, 48)) {
                text(v, w).lines().forEach { assertEquals(true, it.codePointLength() <= w, "$w: '$it'") }
            }
        }
    }

    @Test
    fun dlouhaPravaCastSeRozdeliNaRadkyVpravo() {
        val s = text(obri, 32).lines()
        val i = s.indexOf("Zboží")
        assertEquals("0,5 × 99 999 999,99".padStart(32), s[i + 1])
        assertEquals("50 000 000,00".padStart(32), s[i + 2])
    }

    @Test
    fun castkaDelsiNezRadekSeZalomiNatvrdo() {
        val v = vydani(doklad(celkem = 5_000_000_000), listOf(polozka("Z", 1000, 5_000_000_000, 5_000_000_000)))
        val radky = TextovaUctenka.vykresli(SestaveniUctenky.sestav(v, TEXTY), 8).lines()
        radky.forEach { assertEquals(true, it.codePointLength() <= 8, "'$it'") }
    }

    private fun String.codePointLength() = kodoveBody(this).size
}
