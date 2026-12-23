package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.RadekVystupu
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.uctenka.RozmeryPdf
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Logo ve výstupu účtenky (docs/51 kap. 6.1): umístění na střed v celých jednotkách, výška podle měřítka (rastr 1,
 * PDF 72/203), bit na bit převod na pixely. Kreslení do bitmapy platformy ověřují testy na zařízení
 * (`KreslicRastruAndroidTest`), tady se ověřuje, co dostane kreslič (`PrvekVystupu.Obrazek`).
 */
class LogoVystupuTest {
    private val meridlo = { t: String, _: StylRadku -> t.length * 10f }

    private fun logo(sirka: Int, vyska: Int, bajt: Int = 0xA5): LogoUctenky {
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val maska = 0xFF shl (naRadek * 8 - sirka)
        val d = ByteArray(naRadek * vyska) { i ->
            val posledni = i % naRadek == naRadek - 1
            (if (posledni) bajt and maska else bajt).toByte()
        }
        return LogoUctenky.z(sirka, vyska, d)!!
    }

    private fun strana(r: RozmeryVystupu, vararg radky: RadekVystupu) = r.sestav(radky.toList(), meridlo)

    private fun StranaVystupu.obrazky() = prvky.filterIsInstance<PrvekVystupu.Obrazek>()

    // ---- rastr: bod na bod

    @Test
    fun rastrLogoNejvetsiNaStredBodNaBod() {
        val l = logo(384, 240)
        val s = strana(RozmeryVystupu.rastr(384), RadekVystupu.Obrazek(l))
        val o = s.obrazky().single()
        assertSame(l, o.logo)
        assertEquals(0f, o.x, "384 bodů na papíře 384: od kraje do kraje")
        assertEquals(4f, o.y, "pod horním okrajem")
        assertEquals(1f, o.meritko)
        assertEquals(384f, o.sirka)
        assertEquals(240f, o.vyska)
        assertEquals(4 + 240 + 4, s.vyska)
    }

    @Test
    fun rastr576LogoVeStreduPapiru() {
        val o = strana(RozmeryVystupu.rastr(576), RadekVystupu.Obrazek(logo(384, 240))).obrazky().single()
        assertEquals(96f, o.x, "(576 − 384) / 2")
    }

    @Test
    fun rastrLogoVzdyNaCelychBodechAVeStredu() {
        val r = RozmeryVystupu.rastr(384)
        for (sirka in listOf(8, 9, 100, 201, 255, 383, 384)) {
            val o = strana(r, RadekVystupu.Obrazek(logo(sirka, 8))).obrazky().single()
            assertEquals(o.x.toInt().toFloat(), o.x, "x je celé číslo ($sirka)")
            assertEquals(o.y.toInt().toFloat(), o.y, "y je celé číslo ($sirka)")
            assertTrue(o.x >= 0 && o.x + sirka <= 384, "logo se vejde na papír ($sirka)")
            // vlevo a vpravo nejvýš o bod rozdílný okraj (zaokrouhlení dolů)
            val vlevo = o.x
            val vpravo = 384 - o.x - sirka
            assertTrue(vpravo - vlevo in 0f..1f, "vycentrováno ($sirka): $vlevo / $vpravo")
        }
    }

    /**
     * Profil užší než logo (`ProfilTiskarny.SIRKA_MIN` 256 až 383 bodů): logo se zmenší na šířku papíru se zachováním
     * poměru stran (kreslič ho pak kreslí bez filtrace) a zůstane celé na papíře; logo, které se vejde, se nemění.
     */
    @Test
    fun rastrUzkyProfilLogoSeZmensiNaSirkuPapiru() {
        val pripady = listOf(
            // sirkaBodu, šířka loga, zmenšuje se?
            Triple(ProfilTiskarny.SIRKA_MIN, 384, true),
            Triple(320, 384, true),
            Triple(376, 384, true),
            Triple(ProfilTiskarny.SIRKA_MIN, 300, true),
            Triple(ProfilTiskarny.SIRKA_MIN, 257, true),
            Triple(ProfilTiskarny.SIRKA_MIN, 256, false),
            Triple(ProfilTiskarny.SIRKA_MIN, 249, false),
            Triple(ProfilTiskarny.SIRKA_MIN, 100, false),
        )
        for ((papir, sirka, zmensit) in pripady) {
            val r = RozmeryVystupu.rastr(papir)
            val o = strana(r, RadekVystupu.Obrazek(logo(sirka, 8))).obrazky().single()
            val kde = "papír $papir, logo $sirka"
            assertTrue(o.x >= 0f && o.x + o.sirka <= papir + 0.001f, "celé na papíře: $kde, x=${o.x}")
            assertEquals(o.x.toInt().toFloat(), o.x, "x je celé číslo: $kde")
            if (zmensit) {
                assertEquals(papir.toFloat(), o.sirka, 0.01f, "na šířku papíru: $kde")
                assertEquals(0f, o.x, kde)
                assertEquals(papir.toFloat() / sirka, o.meritko, 0.0001f, kde)
                assertEquals(8f * papir / sirka, o.vyska, 0.01f, "poměr stran: $kde")
            } else {
                assertEquals(1f, o.meritko, kde)
            }
        }
    }

    @Test
    fun rastrYSeZaokrouhliNahoruAVyskaNavazuje() {
        val r = RozmeryVystupu.rastr(384)
        val text = RadekVystupu.Text("a", StylRadku.NORMAL, Zarovnani.VLEVO)
        // text nad logem: 22 × 1,15 = 25,3, logo začne na 4 + 25,3 = 29,3 → nahoru na 30 (nepřekryje řádek nad sebou)
        val s = strana(r, text, RadekVystupu.Obrazek(logo(100, 50)), text)
        val o = s.obrazky().single()
        assertEquals(30f, o.y)
        val texty = s.prvky.filterIsInstance<PrvekVystupu.Text>()
        assertEquals(4f, texty[0].y)
        assertEquals(30f + 50f, texty[1].y, "další řádek těsně pod logem")
    }

    // ---- PDF: 72 / 203 b na bod

    @Test
    fun pdfMeritkoAVyskaPodleBoduTiskarny() {
        assertEquals(72f / 203f, RozmeryPdf.MERITKO_LOGA)
        val l = logo(384, 240)
        val s = RozmeryPdf.sestav(listOf(RadekVystupu.Obrazek(l)), meridlo)
        val o = s.obrazky().single()
        assertEquals(72f / 203f, o.meritko)
        // 384 bodů = 48 mm = 136,2 b
        assertEquals(136.20f, o.sirka, 0.01f)
        assertEquals(85.12f, o.vyska, 0.01f)
        assertEquals(8f, o.y)
        assertEquals(ceil(8f + o.vyska + 8f).toInt(), s.vyska)
    }

    @Test
    fun pdfLogoNaStredVCelychBodech() {
        val o = RozmeryPdf.sestav(listOf(RadekVystupu.Obrazek(logo(384, 240))), meridlo).obrazky().single()
        // obsah 8..219 (211 b), logo 136,20 b: (211 − 136,20) / 2 = 37,40 → 8 + 37 = 45
        assertEquals(45f, o.x)
        val m = RozmeryPdf.sestav(listOf(RadekVystupu.Obrazek(logo(100, 50))), meridlo).obrazky().single()
        // 35,47 b: 8 + (211 − 35,47) / 2 = 95,77 → 95
        assertEquals(95f, m.x)
        assertTrue(o.x + o.sirka <= RozmeryPdf.SIRKA - RozmeryPdf.OKRAJ)
    }

    @Test
    fun pdfLogoSeVejdeDoObsahuVzdyIKdyzJeNejvetsi() {
        for (sirka in listOf(8, 9, 200, 383, 384)) {
            val o = RozmeryPdf.sestav(listOf(RadekVystupu.Obrazek(logo(sirka, 8))), meridlo).obrazky().single()
            assertTrue(o.x >= RozmeryPdf.OKRAJ, "$sirka")
            assertTrue(o.x + o.sirka <= RozmeryPdf.SIRKA - RozmeryPdf.OKRAJ, "$sirka")
        }
    }

    // ---- pixely

    @Test
    fun pixelyOdpovidajiBitumLoga() {
        val l = logo(10, 8)
        val pixely = LogoPixely.argb(l)
        assertEquals(10 * 8, pixely.size)
        for (y in 0 until 8) {
            for (x in 0 until 10) {
                val ocekavano = if (l.cerny(x, y)) LogoPixely.CERNA else LogoPixely.BILA
                assertEquals(ocekavano, pixely[y * 10 + x], "($x,$y)")
            }
        }
        assertEquals(0xFF000000.toInt(), LogoPixely.CERNA)
        assertEquals(-1, LogoPixely.BILA)
    }

    @Test
    fun pixelyRoundTripPresRastrJeBezeZtraty() {
        // 1 bit → ARGB → práh `Rastr.zArgb` dá zpět přesně data loga: stejná cesta jako 1 : 1 v kresliči
        val l = logo(384, 240, 0x39)
        val pixely = LogoPixely.argb(l)
        val zpet = Rastr.zArgb(pixely, 384, 240)
        assertTrue(l.data().contentEquals(zpet))
    }
}
