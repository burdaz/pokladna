package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.EvidenceUctenek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.RadekVystupu
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.UctenkyService
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Náhled má stejný obsah a pořadí jako PDF; EIČ se na účtenku nikdy netiskne (rozhodnutí autora 20. 12. 2026). */
class UctenkaNahledTest {
    private val eic = "CZ1234567890"

    private fun vydani(prostredi: EetEnvironment = EetEnvironment.PRODUKCE, jeKopie: Boolean = false) = Vydani(
        poradi = 1,
        jeKopie = jeKopie,
        doklad = DokladUctenky(
            trzbaId = TrzbaId(1),
            typ = TypTrzby.PRODEJ,
            prostredi = prostredi,
            poradCis = "2710000001",
            datTrzby = 1_800_000_000L,
            celkem = Halere(9_000),
            hotove = Halere(9_000),
            qr = Halere(0),
            eicPopl = eic,
            idJednotky = 1,
            idPokl = "MOBIL-ABCD",
            stavEet = StavEet.POTVRZENA,
            pok = "ab12-cd34-ef56",
            puvodniPoradCis = null,
            vsPlatby = null,
        ),
        polozky = listOf(PolozkaUctenky("Párek v rohlíku", 2_000, Halere(4_500), Halere(9_000))),
        prodejce = ProdejceUctenky("Stánek Novák", "12345678", "Hlavní 1, Praha", null, "Děkujeme"),
        popisSortimentu = null,
    )

    private class FakeEvidence(private val v: Vydani) : EvidenceUctenek {
        override suspend fun zaznamenejVydani(
            trzba: TrzbaId,
            kanal: KanalUctenky,
            cas: Long,
            popis: String?,
        ): VysledekUctenky<Vydani> = VysledekUctenky.Ok(v)

        override suspend fun nacti(trzba: TrzbaId): VysledekUctenky<Vydani> = VysledekUctenky.Ok(v)
    }

    private fun texty(radky: List<RadekVystupu>): List<String> = radky.flatMap {
        when (it) {
            is RadekVystupu.Text -> listOf(it.text)
            is RadekVystupu.Dvojice -> listOf(it.vlevo, it.vpravo)
            is RadekVystupu.Cara -> emptyList()
            is RadekVystupu.Obrazek -> emptyList()
        }
    }

    private suspend fun vydej(v: Vydani): Uctenka {
        val sluzba = UctenkyService.vytvor(FakeEvidence(v), { 1_800_000_000L })
        val r = sluzba.vydej(TrzbaId(1), KanalUctenky.DISPLEJ, null, testTextyUctenky())
        return assertIs<VysledekUctenky.Ok<VydanaUctenka>>(r).hodnota.uctenka
    }

    @Test
    fun naUctenceNeniEic() = runTest {
        val u = vydej(vydani())
        val vse = texty(radkyNahledu(u)).joinToString("\n")
        assertFalse(eic in vse, "EIČ se na účtenku netiskne")
        assertFalse("EIČ" in vse)
        assertTrue("Stánek Novák" in vse)
        // údaje EET, které na účtence být mají
        assertTrue("ab12-cd34-ef56" in vse)
        assertTrue("MOBIL-ABCD" in vse)
    }

    @Test
    fun testovaciProstrediMaUpozorneniNahoreIDole() = runTest {
        val u = vydej(vydani(prostredi = EetEnvironment.PLAYGROUND))
        val radky = texty(radkyNahledu(u))
        val upozorneni = "NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ"
        assertEquals(upozorneni, radky.first())
        assertEquals(upozorneni, radky.last())
        // v PRODUKCI upozornění není
        assertFalse(texty(radkyNahledu(vydej(vydani()))).contains(upozorneni))
    }

    @Test
    fun kopieNesePrislusneOznaceni() = runTest {
        assertTrue("KOPIE" in texty(radkyNahledu(vydej(vydani(jeKopie = true)))))
        assertFalse("KOPIE" in texty(radkyNahledu(vydej(vydani()))))
    }

    private fun bezMezer(radky: List<RadekVystupu>) = texty(radky).joinToString("").filterNot { it.isWhitespace() }

    @Test
    fun nahledMaStejnyObsahAPoradiJakoPdf() = runTest {
        for (u in listOf(vydej(vydani(prostredi = EetEnvironment.PLAYGROUND, jeKopie = true)), testUctenka())) {
            val pdf = Rozvrzeni.rozvrhni(u, RozmeryPdf.SIRKA_OBSAHU.toFloat()) { t, _ -> t.length * 4.5f }
            // PDF zalamuje do šířky 80 mm, náhled ne: shoduje se obsah i pořadí, jen ne dělení na řádky
            assertEquals(bezMezer(pdf), bezMezer(radkyNahledu(u)))
            // čáry (oddělovače a rámečky upozornění) jsou na stejných místech
            val caryPdf = pdf.filterIsInstance<RadekVystupu.Cara>().map { it.dvojita }
            val caryNahled = radkyNahledu(u).filterIsInstance<RadekVystupu.Cara>().map { it.dvojita }
            assertEquals(caryPdf, caryNahled)
        }
    }

    @Test
    fun nahledMaLogoNaZacatkuAStejneJakoPdf() = runTest {
        val logo = LogoUctenky.z(16, 8, ByteArray(16) { 0x5A })!!
        val v = vydani().copy(vzhled = VzhledUctenky(emptyList(), logo = logo))
        val u = vydej(v)
        val nahled = radkyNahledu(u)
        assertEquals(logo, assertIs<RadekVystupu.Obrazek>(nahled.first()).logo)
        assertEquals(1, nahled.count { it is RadekVystupu.Obrazek })
        val pdf = Rozvrzeni.rozvrhni(u, RozmeryPdf.SIRKA_OBSAHU.toFloat()) { t, _ -> t.length * 4.5f }
        assertEquals(logo, assertIs<RadekVystupu.Obrazek>(pdf.first()).logo)
        assertEquals(bezMezer(pdf), bezMezer(nahled))
    }

    @Test
    fun nahledNezalamujeAKazdyRadekRadkuUctenkyMaSvujVystup() = runTest {
        val u = testUctenka()
        val radky = radkyNahledu(u)
        // nadpis je tučný a zarovnaný na střed, položka je dvojice „název vlevo, částka vpravo“
        val nadpis = assertIs<RadekVystupu.Text>(radky.first())
        assertEquals(StylRadku.NADPIS, nadpis.styl)
        assertTrue(radky.any { it is RadekVystupu.Dvojice })
    }

    private fun logoNahled(sirka: Int, vyska: Int): LogoUctenky =
        LogoUctenky.z(sirka, vyska, ByteArray(LogoUctenky.bajtuNaRadek(sirka) * vyska))!!

    @Test
    fun logoVeVzoru58mmZabiraDilSirkyPapiruSPomeremStran() {
        // celé logo (384) = celá šířka papíru, menší logo jeho podíl, poměr stran se nemění
        val cele = rozmerLogaNahledu(logoNahled(384, 240), 300f, naSirkuPapiru = true, meritko = 0.5f)
        assertEquals(300f, cele.first, 0.001f)
        assertEquals(187.5f, cele.second, 0.001f)
        val pulka = rozmerLogaNahledu(logoNahled(192, 100), 300f, naSirkuPapiru = true, meritko = 0.5f)
        assertEquals(150f, pulka.first, 0.001f)
        assertEquals(78.125f, pulka.second, 0.001f)
        // úzký kontejner: logo se zmenší s papírem, ne ořízne ani nezdeformuje
        val uzke = rozmerLogaNahledu(logoNahled(384, 240), 120f, naSirkuPapiru = true, meritko = 0.5f)
        assertEquals(384f / 240f, uzke.first / uzke.second, 0.001f)
        assertTrue(uzke.first <= 120f)
    }

    @Test
    fun logoMimoVzorSeNaUzkemKontejneruZmensiSPomeremStran() {
        val siroke = rozmerLogaNahledu(logoNahled(384, 240), 500f, naSirkuPapiru = false, meritko = 0.5f)
        assertEquals(192f, siroke.first, 0.001f)
        assertEquals(120f, siroke.second, 0.001f)
        val uzke = rozmerLogaNahledu(logoNahled(384, 240), 100f, naSirkuPapiru = false, meritko = 0.5f)
        assertEquals(100f, uzke.first, 0.001f)
        assertEquals(62.5f, uzke.second, 0.001f)
        assertEquals(384f / 240f, uzke.first / uzke.second, 0.001f)
    }
}
