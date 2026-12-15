package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.uctenka.Radek
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Názvy souborů PDF a přepočet rozvržení na stránku (platformní renderery tuto logiku jen kreslí). */
class PdfUctenkyCommonTest {
    private val meridlo = { t: String, _: StylRadku -> t.length * 4.5f }

    private fun strana(u: Uctenka) =
        RozmeryPdf.sestav(Rozvrzeni.rozvrhni(u, RozmeryPdf.SIRKA_OBSAHU.toFloat()) { t, s -> meridlo(t, s) }, meridlo)

    @Test
    fun nazevSouboru() {
        assertEquals("uctenka-2710000123.pdf", NazvyPdf.nazev("2710000123", EetEnvironment.PRODUKCE, 1))
        assertEquals("uctenka-test-2700000001.pdf", NazvyPdf.nazev("2700000001", EetEnvironment.PLAYGROUND, 1))
        assertEquals("uctenka-2710000123-kopie-2.pdf", NazvyPdf.nazev("2710000123", EetEnvironment.PRODUKCE, 2))
        assertEquals(
            "uctenka-test-2710000123-kopie-9999.pdf",
            NazvyPdf.nazev("2710000123", EetEnvironment.PLAYGROUND, 9_999),
        )
    }

    @Test
    fun neplatnyVstupNazevNevytvori() {
        assertNull(NazvyPdf.nazev("271000012", EetEnvironment.PRODUKCE, 1))
        assertNull(NazvyPdf.nazev("27100001234", EetEnvironment.PRODUKCE, 1))
        assertNull(NazvyPdf.nazev("../../etc/passwd", EetEnvironment.PRODUKCE, 1))
        assertNull(NazvyPdf.nazev("27100001a3", EetEnvironment.PRODUKCE, 1))
        assertNull(NazvyPdf.nazev("2710000123", EetEnvironment.PRODUKCE, 0))
        assertNull(NazvyPdf.nazev("2710000123", EetEnvironment.PRODUKCE, 10_000))
        assertNull(NazvyPdf.nazev("2710000123", EetEnvironment.PRODUKCE, -1))
    }

    @Test
    fun regexRozpoznaJenNaseSoubory() {
        assertTrue(NazvyPdf.jeNazevUctenky("uctenka-test-2710000123-kopie-12.pdf"))
        assertFalse(NazvyPdf.jeNazevUctenky("uctenka-2710000123.pdf.tmp"))
        assertFalse(NazvyPdf.jeNazevUctenky("pokladna-log-2710000123.pdf"))
        assertFalse(NazvyPdf.jeNazevUctenky("../uctenka-2710000123.pdf"))
        assertFalse(NazvyPdf.jeNazevUctenky("uctenka-2710000123-kopie-12345.pdf"))
        assertTrue(NazvyPdf.jeRozepsany("uctenka-2710000123.pdf.tmp"))
        assertFalse(NazvyPdf.jeRozepsany("uctenka-2710000123.pdf"))
        assertFalse(NazvyPdf.jeRozepsany("neco.pdf.tmp"))
    }

    @Test
    fun titulekMetadatVPlaygroundu() {
        val t = texty()
        assertEquals("Účtenka TEST 2700000001", NazvyPdf.titulek("2700000001", EetEnvironment.PLAYGROUND, t))
        assertEquals("Účtenka 2710000123", NazvyPdf.titulek("2710000123", EetEnvironment.PRODUKCE, t))
    }

    @Test
    fun vyskaRosteSPoctemRadkuADrziOkraje() {
        val kratka = strana(Uctenka(listOf(Radek.Text("a"))))
        val delsi = strana(Uctenka(List(10) { Radek.Text("a") }))
        assertTrue(delsi.vyska > kratka.vyska)
        val prvek = kratka.prvky.single() as PrvekPdf.Text
        assertEquals(RozmeryPdf.OKRAJ.toFloat(), prvek.y)
        assertTrue(kratka.vyska >= RozmeryPdf.OKRAJ * 2 + RozmeryPdf.PISMO)
    }

    @Test
    fun dvouStoPolozekSeVejdeNaJednuStranku() {
        val radky = List(200) { Radek.Polozka("Položka číslo $it s delším názvem", "2 × 180,00", "360,00") }
        val s = strana(Uctenka(radky + Radek.Oddelovac))
        assertTrue(s.vyska < RozmeryPdf.MAX_VYSKA, "výška ${s.vyska}")
    }

    @Test
    fun obrovskaUctenkaPrekrociLimit() {
        val s = strana(Uctenka(List(2_000) { Radek.Text("Řádek $it") }))
        assertTrue(s.vyska > RozmeryPdf.MAX_VYSKA, "výška ${s.vyska}")
    }

    @Test
    fun textNaStredSeVycentruje() {
        val s = strana(Uctenka(listOf(Radek.Text("střed", Zarovnani.STRED))))
        val p = s.prvky.single() as PrvekPdf.Text
        val sirka = "střed".length * 4.5f
        assertEquals(RozmeryPdf.OKRAJ + (RozmeryPdf.SIRKA_OBSAHU - sirka) / 2, p.x)
    }

    private fun texty(): TextyUctenky {
        val prazdny = ""
        return TextyUctenky(
            testovaciProstredi = prazdny,
            kopie = prazdny,
            ico = prazdny,
            neplatceDph = prazdny,
            stornoDokladu = prazdny,
            stornoVraceni = prazdny,
            doklad = prazdny,
            celkem = prazdny,
            zaplacenoHotove = prazdny,
            zaplacenoQr = prazdny,
            vracenoHotove = prazdny,
            vracenoQr = prazdny,
            platbaQrVs = prazdny,
            eetPok = prazdny,
            eetCeka = prazdny,
            ej = prazdny,
            pokladna = prazdny,
            eic = prazdny,
            vraceniKDokladu = prazdny,
            vraceni = prazdny,
            zbozi = prazdny,
            mena = prazdny,
            pdfNazev = "Účtenka",
            pdfNazevTest = "Účtenka TEST",
        )
    }
}
