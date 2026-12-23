package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.SestaveniUctenky
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.printing.PrvekVystupu
import cz.ok3nko.pokladna.printing.RozmeryVystupu
import cz.ok3nko.pokladna.printing.tucny
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Charakterizační snapshot prvků PDF účtenky (docs/47 kap. 6.1, D12): sestavení → rozvržení → `RozmeryPdf`.
 * Vznikl před zobecněním na `RozmeryVystupu`; očekávané hodnoty se refaktorem nesmí změnit.
 * Čísla jsou v setinách bodu (celá), aby výstup byl stejný na JVM i Native.
 */
class PrvkyPdfSnapshotTest {
    private val meridlo = { t: String, s: StylRadku ->
        t.length * when (s) {
            StylRadku.NORMAL -> 4.5f
            StylRadku.TUCNY -> 5.0f
            StylRadku.NADPIS -> 6.0f
            StylRadku.MALY -> 3.75f
            StylRadku.MALY_TUCNY -> 4.2f
            StylRadku.VELKY -> 5.5f
        }
    }

    private val texty = TextyUctenky(
        testovaciProstredi = "NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ",
        kopie = "KOPIE",
        ico = "IČO",
        neplatceDph = "Neplátce DPH",
        stornoDokladu = "STORNO dokladu č.",
        stornoVraceni = "STORNO – vrácení",
        doklad = "Doklad č.",
        celkem = "CELKEM",
        zaplacenoHotove = "Zaplaceno hotově",
        zaplacenoQr = "Zaplaceno převodem (QR)",
        vracenoHotove = "Vráceno hotově",
        vracenoQr = "Vráceno převodem (QR)",
        platbaQrVs = "Platba QR, VS",
        eetPok = "EET POK",
        eetCeka = "EET: čeká na potvrzení",
        ej = "EJ",
        pokladna = "pokladna",
        vraceniKDokladu = "Vrácení k dokladu č.",
        vraceni = "Vrácení",
        zbozi = "Zboží",
        mena = "Kč",
        pdfNazev = "Účtenka",
        pdfNazevTest = "Účtenka TEST",
    )

    private val zkusebniTexty = texty.copy(
        testovaciProstredi = "ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ",
        doklad = "Zkouška č.",
        eetCeka = "Tržba nebyla zaevidována",
        zaplacenoHotove = "UKÁZKA – hotově",
        pdfNazevTest = "Zkušební výtisk",
    )

    private fun vydani(
        prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
        jeKopie: Boolean = false,
        typ: TypTrzby = TypTrzby.PRODEJ,
        polozky: List<PolozkaUctenky> = listOf(
            PolozkaUctenky("Párek v rohlíku", 2_000, Halere(4_500), Halere(9_000)),
            PolozkaUctenky("Limonáda", 1_000, Halere(3_500), Halere(3_500)),
        ),
        popis: String? = null,
    ) = Vydani(
        poradi = 1,
        jeKopie = jeKopie,
        doklad = DokladUctenky(
            trzbaId = TrzbaId(1),
            typ = typ,
            prostredi = prostredi,
            poradCis = "2710000001",
            datTrzby = 1_800_000_000L,
            celkem = Halere(if (typ == TypTrzby.STORNO) -12_500 else 12_500),
            hotove = Halere(if (typ == TypTrzby.STORNO) -12_500 else 12_500),
            qr = Halere(0),
            eicPopl = "CZ1234567890",
            idJednotky = 1,
            idPokl = "MOBIL-ABCD",
            stavEet = StavEet.POTVRZENA,
            pok = "ab12-cd34-ef56-7890-ab12-cd34-ef56-7890",
            puvodniPoradCis = if (typ == TypTrzby.STORNO) "2700000009" else null,
            vsPlatby = null,
        ),
        polozky = polozky,
        prodejce = ProdejceUctenky("Stánek Novák", "12345678", "Hlavní 1, Praha", "Stánek u nádraží", null),
        popisSortimentu = popis,
        // dosavadní patička se na účtenku dostává jako text na konci (oddělovač před i za ním)
        vzhled = VzhledUctenky(listOf(OdstavecTextu("Děkujeme"))),
    )

    private fun snapshot(v: Vydani, t: TextyUctenky = texty): String {
        val u = SestaveniUctenky.sestav(v, t)
        val radky = Rozvrzeni.rozvrhni(u, RozmeryPdf.SIRKA_OBSAHU.toFloat()) { a, b -> meridlo(a, b) }
        val s = RozmeryPdf.sestav(radky, meridlo)
        fun setiny(f: Float) = (f * 100).roundToInt()
        return buildList {
            add("vyska ${s.vyska}")
            for (p in s.prvky) {
                when (p) {
                    is PrvekVystupu.Text -> add("T ${setiny(p.x)} ${setiny(p.y)} ${p.styl.name} ${p.text}")

                    is PrvekVystupu.Cara -> add("C ${setiny(p.y)} ${p.dvojita}")

                    is PrvekVystupu.Obrazek ->
                        add("O ${setiny(p.x)} ${setiny(p.y)} ${setiny(p.sirka)} ${setiny(p.vyska)}")
                }
            }
        }.joinToString("\n")
    }

    private fun over(ocekavano: String, skutecne: String) = assertEquals(ocekavano.trimIndent(), skutecne)

    @Test
    fun velikostiPismaVPdf() {
        assertEquals(7.5f, RozmeryPdf.pismo(StylRadku.MALY))
        assertEquals(7.5f, RozmeryPdf.pismo(StylRadku.MALY_TUCNY))
        assertEquals(9f, RozmeryPdf.pismo(StylRadku.NORMAL))
        assertEquals(9f, RozmeryPdf.pismo(StylRadku.TUCNY))
        assertEquals(12f, RozmeryPdf.pismo(StylRadku.VELKY))
        assertEquals(12f, RozmeryPdf.pismo(StylRadku.NADPIS))
    }

    @Test
    fun velikostiPismaVRastru() {
        for (sirka in listOf(384, 576)) {
            val r = RozmeryVystupu.rastr(sirka)
            assertEquals(18f, r.pismo(StylRadku.MALY))
            assertEquals(18f, r.pismo(StylRadku.MALY_TUCNY))
            assertEquals(22f, r.pismo(StylRadku.NORMAL))
            assertEquals(22f, r.pismo(StylRadku.TUCNY))
            assertEquals(30f, r.pismo(StylRadku.VELKY))
            assertEquals(30f, r.pismo(StylRadku.NADPIS))
        }
    }

    @Test
    fun tucneStyly() {
        val tucne = StylRadku.entries.filter { it.tucny }.toSet()
        assertEquals(setOf(StylRadku.MALY_TUCNY, StylRadku.TUCNY, StylRadku.NADPIS), tucne)
    }

    @Test
    fun vlastniTextVelikostiTucneZarovnani() {
        val odstavce = listOf(
            OdstavecTextu("SSSS", VelikostTextu.S, false, Zarovnani.VLEVO),
            OdstavecTextu("MMMM", VelikostTextu.M, true, Zarovnani.STRED),
            OdstavecTextu("LLLL", VelikostTextu.L, false, Zarovnani.VPRAVO),
            OdstavecTextu("BBBB", VelikostTextu.L, true, Zarovnani.STRED),
            OdstavecTextu("TTTT", VelikostTextu.S, true, Zarovnani.VPRAVO),
        )
        val v = vydani().copy(vzhled = VzhledUctenky(odstavce))
        val u = SestaveniUctenky.sestav(v, texty)
        val radky = Rozvrzeni.rozvrhni(u, RozmeryPdf.SIRKA_OBSAHU.toFloat()) { a, b -> meridlo(a, b) }
        val s = RozmeryPdf.sestav(radky, meridlo)
        val vlastni = s.prvky.filterIsInstance<PrvekVystupu.Text>()
            .filter { it.text.length == 4 && it.text.all { c -> c in "SMLBT" } }
            .associate { it.text to (it.styl to (it.x * 100).roundToInt()) }
        assertEquals(
            mapOf(
                "SSSS" to (StylRadku.MALY to 800),
                "MMMM" to (StylRadku.TUCNY to 10350),
                "LLLL" to (StylRadku.VELKY to 19700),
                "BBBB" to (StylRadku.NADPIS to 10150),
                "TTTT" to (StylRadku.MALY_TUCNY to 20220),
            ),
            vlastni,
        )
    }

    /** Logo 100 × 50 bodů (35,47 × 17,73 b): na střed, y = horní okraj, zbytek účtenky o výšku loga níž. */
    @Test
    fun sLogem() {
        val data = ByteArray(13 * 50) { if (it % 13 == 12) 0xF0.toByte() else 0xAA.toByte() }
        val logo = LogoUctenky.z(100, 50, data)!!
        val sLogem = vydani().copy(vzhled = VzhledUctenky(listOf(OdstavecTextu("Děkujeme")), logo = logo))
        val bez = snapshot(vydani()).lines()
        val s = snapshot(sLogem).lines()
        // vyska 220 → 238 (o 17,73 b výš, nahoru zaokrouhleno)
        assertEquals("vyska 220", bez[0])
        assertEquals("vyska 238", s[0])
        assertEquals("O 9500 800 3547 1773", s[1])
        // všechno ostatní je beze změny jen posunuté o výšku loga (17,73 b = 1773 setin)
        assertEquals(bez.size, s.size - 1)
        for (i in 1 until bez.size) {
            val a = bez[i].split(' ')
            val b = s[i + 1].split(' ')
            assertEquals(a.first(), b.first(), "druh prvku $i")
            when (a.first()) {
                "T" -> {
                    assertEquals(a[1], b[1], "x $i")
                    assertTrue(abs(a[2].toInt() + 1773 - b[2].toInt()) <= 1, "y $i: ${a[2]} → ${b[2]}")
                }

                "C" -> assertTrue(abs(a[1].toInt() + 1773 - b[1].toInt()) <= 1, "y čáry $i: ${a[1]} → ${b[1]}")
            }
        }
    }

    @Test
    fun original() = over(
        """
        vyska 220
        T 7750 800 NADPIS Stánek Novák
        T 5275 2360 NORMAL IČO 12345678 · Neplátce DPH
        T 7975 3530 NORMAL Hlavní 1, Praha
        T 7750 4700 NORMAL Stánek u nádraží
        C 6270 false
        T 800 6670 NORMAL Doklad č. 2710000001
        T 14250 6670 NORMAL 15. 1. 2027 09:00
        C 8240 false
        T 800 8640 NORMAL Párek v rohlíku
        T 14250 8640 NORMAL 2 × 45,00   90,00
        T 800 9810 NORMAL Limonáda
        T 19650 9810 NORMAL 35,00
        C 11380 false
        T 800 11780 TUCNY CELKEM
        T 17400 11780 TUCNY 125,00 Kč
        T 800 12950 NORMAL Zaplaceno hotově
        C 14520 false
        T 9775 14920 NORMAL EET POK
        T 1600 16090 TUCNY ab12-cd34-ef56-7890-ab12-cd34-ef56-7890
        T 5500 17260 NORMAL EJ 1 · pokladna MOBIL-ABCD
        C 18830 false
        T 9550 19230 NORMAL Děkujeme
        C 20800 false
        """,
        snapshot(vydani()),
    )

    @Test
    fun kopie() = over(
        """
        vyska 252
        C 1200 true
        T 10100 1800 TUCNY KOPIE
        C 3370 true
        T 7750 3970 NADPIS Stánek Novák
        T 5275 5530 NORMAL IČO 12345678 · Neplátce DPH
        T 7975 6700 NORMAL Hlavní 1, Praha
        T 7750 7870 NORMAL Stánek u nádraží
        C 9440 false
        T 800 9840 NORMAL Doklad č. 2710000001
        T 14250 9840 NORMAL 15. 1. 2027 09:00
        C 11410 false
        T 800 11810 NORMAL Párek v rohlíku
        T 14250 11810 NORMAL 2 × 45,00   90,00
        T 800 12980 NORMAL Limonáda
        T 19650 12980 NORMAL 35,00
        C 14550 false
        T 800 14950 TUCNY CELKEM
        T 17400 14950 TUCNY 125,00 Kč
        T 800 16120 NORMAL Zaplaceno hotově
        C 17690 false
        T 9775 18090 NORMAL EET POK
        T 1600 19260 TUCNY ab12-cd34-ef56-7890-ab12-cd34-ef56-7890
        T 5500 20430 NORMAL EJ 1 · pokladna MOBIL-ABCD
        C 22000 false
        T 9550 22400 NORMAL Děkujeme
        C 23970 false
        """,
        snapshot(vydani(jeKopie = true)),
    )

    @Test
    fun storno() = over(
        """
        vyska 232
        T 7750 800 NADPIS Stánek Novák
        T 5275 2360 NORMAL IČO 12345678 · Neplátce DPH
        T 7975 3530 NORMAL Hlavní 1, Praha
        T 7750 4700 NORMAL Stánek u nádraží
        C 6270 false
        T 800 6670 TUCNY STORNO dokladu č. 2700000009
        T 800 7840 NORMAL Doklad č. 2710000001
        T 14250 7840 NORMAL 15. 1. 2027 09:00
        C 9410 false
        T 800 9810 NORMAL Párek v rohlíku
        T 14250 9810 NORMAL 2 × 45,00   90,00
        T 800 10980 NORMAL Limonáda
        T 19650 10980 NORMAL 35,00
        C 12550 false
        T 800 12950 TUCNY CELKEM
        T 16900 12950 TUCNY -125,00 Kč
        T 800 14120 NORMAL Vráceno hotově
        C 15690 false
        T 9775 16090 NORMAL EET POK
        T 1600 17260 TUCNY ab12-cd34-ef56-7890-ab12-cd34-ef56-7890
        T 5500 18430 NORMAL EJ 1 · pokladna MOBIL-ABCD
        C 20000 false
        T 9550 20400 NORMAL Děkujeme
        C 21970 false
        """,
        snapshot(vydani(typ = TypTrzby.STORNO)),
    )

    @Test
    fun bezPolozek() = over(
        """
        vyska 209
        T 7750 800 NADPIS Stánek Novák
        T 5275 2360 NORMAL IČO 12345678 · Neplátce DPH
        T 7975 3530 NORMAL Hlavní 1, Praha
        T 7750 4700 NORMAL Stánek u nádraží
        C 6270 false
        T 800 6670 NORMAL Doklad č. 2710000001
        T 14250 6670 NORMAL 15. 1. 2027 09:00
        C 8240 false
        T 800 8640 NORMAL Občerstvení
        T 19200 8640 NORMAL 125,00
        C 10210 false
        T 800 10610 TUCNY CELKEM
        T 17400 10610 TUCNY 125,00 Kč
        T 800 11780 NORMAL Zaplaceno hotově
        C 13350 false
        T 9775 13750 NORMAL EET POK
        T 1600 14920 TUCNY ab12-cd34-ef56-7890-ab12-cd34-ef56-7890
        T 5500 16090 NORMAL EJ 1 · pokladna MOBIL-ABCD
        C 17660 false
        T 9550 18060 NORMAL Děkujeme
        C 19630 false
        """,
        snapshot(vydani(polozky = emptyList(), popis = "Občerstvení")),
    )

    @Test
    fun playground() = over(
        """
        vyska 284
        C 1200 true
        T 2100 1800 TUCNY NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ
        C 3370 true
        T 7750 3970 NADPIS Stánek Novák
        T 5275 5530 NORMAL IČO 12345678 · Neplátce DPH
        T 7975 6700 NORMAL Hlavní 1, Praha
        T 7750 7870 NORMAL Stánek u nádraží
        C 9440 false
        T 800 9840 NORMAL Doklad č. 2710000001
        T 14250 9840 NORMAL 15. 1. 2027 09:00
        C 11410 false
        T 800 11810 NORMAL Párek v rohlíku
        T 14250 11810 NORMAL 2 × 45,00   90,00
        T 800 12980 NORMAL Limonáda
        T 19650 12980 NORMAL 35,00
        C 14550 false
        T 800 14950 TUCNY CELKEM
        T 17400 14950 TUCNY 125,00 Kč
        T 800 16120 NORMAL Zaplaceno hotově
        C 17690 false
        T 9775 18090 NORMAL EET POK
        T 1600 19260 TUCNY ab12-cd34-ef56-7890-ab12-cd34-ef56-7890
        T 5500 20430 NORMAL EJ 1 · pokladna MOBIL-ABCD
        C 22000 false
        T 9550 22400 NORMAL Děkujeme
        C 23970 false
        C 24770 true
        T 2100 25370 TUCNY NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ
        C 26940 true
        """,
        snapshot(vydani(prostredi = EetEnvironment.PLAYGROUND)),
    )

    @Test
    fun zkouska() = over(
        """
        vyska 307
        C 1200 true
        T 1100 1800 TUCNY ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD
        T 9350 2970 TUCNY O PLATBĚ
        C 4540 true
        T 7750 5140 NADPIS Stánek Novák
        T 5275 6700 NORMAL IČO 12345678 · Neplátce DPH
        T 7975 7870 NORMAL Hlavní 1, Praha
        T 7750 9040 NORMAL Stánek u nádraží
        C 10610 false
        T 800 11010 NORMAL Zkouška č. 2710000001
        T 14250 11010 NORMAL 15. 1. 2027 09:00
        C 12580 false
        T 800 12980 NORMAL Párek v rohlíku
        T 14250 12980 NORMAL 2 × 45,00   90,00
        T 800 14150 NORMAL Limonáda
        T 19650 14150 NORMAL 35,00
        C 15720 false
        T 800 16120 TUCNY CELKEM
        T 17400 16120 TUCNY 125,00 Kč
        T 800 17290 NORMAL UKÁZKA – hotově
        C 18860 false
        T 9775 19260 NORMAL EET POK
        T 1600 20430 TUCNY ab12-cd34-ef56-7890-ab12-cd34-ef56-7890
        T 5500 21600 NORMAL EJ 1 · pokladna MOBIL-ABCD
        C 23170 false
        T 9550 23570 NORMAL Děkujeme
        C 25140 false
        C 25940 true
        T 1100 26540 TUCNY ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD
        T 9350 27710 TUCNY O PLATBĚ
        C 29280 true
        """,
        snapshot(vydani(prostredi = EetEnvironment.PLAYGROUND), zkusebniTexty),
    )

    @Test
    fun dlouhyNazev() = over(
        """
        vyska 256
        T 7750 800 NADPIS Stánek Novák
        T 5275 2360 NORMAL IČO 12345678 · Neplátce DPH
        T 7975 3530 NORMAL Hlavní 1, Praha
        T 7750 4700 NORMAL Stánek u nádraží
        C 6270 false
        T 800 6670 NORMAL Doklad č. 2710000001
        T 14250 6670 NORMAL 15. 1. 2027 09:00
        C 8240 false
        T 800 8640 NORMAL Domácí mandlový koláč s tvarohem, švestkami a
        T 800 9810 NORMAL mákovou posypkou z babiččiny zahrady
        T 800 10980 NORMAL Nejneobhospodařovávatelnějšímiprostředkyzaruče
        T 800 12150 NORMAL něnezalomitelnéslovoxxxxxxxxxxxx
        T 13800 13320 NORMAL 3 × 33,33   125,00
        C 14890 false
        T 800 15290 TUCNY CELKEM
        T 17400 15290 TUCNY 125,00 Kč
        T 800 16460 NORMAL Zaplaceno hotově
        C 18030 false
        T 9775 18430 NORMAL EET POK
        T 1600 19600 TUCNY ab12-cd34-ef56-7890-ab12-cd34-ef56-7890
        T 5500 20770 NORMAL EJ 1 · pokladna MOBIL-ABCD
        C 22340 false
        T 9550 22740 NORMAL Děkujeme
        C 24310 false
        """,
        snapshot(
            vydani(
                polozky = listOf(
                    PolozkaUctenky(
                        "Domácí mandlový koláč s tvarohem, švestkami a mákovou posypkou z babiččiny zahrady " +
                            "Nejneobhospodařovávatelnějšímiprostředkyzaručeněnezalomitelnéslovoxxxxxxxxxxxx",
                        3_000,
                        Halere(3_333),
                        Halere(12_500),
                    ),
                ),
            ),
        ),
    )
}
