package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Ověření podpisu odpovědi FS nad skutečnými odpověďmi PG (docs/37 kap. 10.2): pozitivní případy, prostředí
 * a odvozené negativní případy (změna podepsaných bajtů, struktura mimo profil kroku 0).
 */
class OvereniOdpovediFsTest {

    private fun text(nazev: String): String =
        Base64.decode(C14nVektory.ODPOVEDI.single { it.nazev == nazev }.b64).decodeToString()

    private val podepsane = listOf("a_prijato", "b_varovani", "c_opakovani")

    private fun neoveren(xml: String, duvod: DuvodNeovereni, popis: String = duvod.name) {
        val p = OvereniOdpovediFs.over(xml, EetEnvironment.PLAYGROUND)
        val n = assertIs<PodpisOdpovedi.Neoveren>(p, "$popis: $p")
        assertEquals(duvod, n.duvod, "$popis: $n")
    }

    /** Text s jedinou náhradou [co] → [cim] (náhrada musí v textu být právě jednou). */
    private fun String.nahrad(co: String, cim: String): String {
        val i = indexOf(co)
        assertTrue(i >= 0 && indexOf(co, i + 1) < 0, "„$co“ není v textu právě jednou")
        return substring(0, i) + cim + substring(i + co.length)
    }

    // ------------------------------------------------------------------ pozitivní

    @Test
    fun skutecneOdpovediPgOverenyAShodneSPrijato() {
        for (nazev in podepsane) {
            val xml = text(nazev)
            val r = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, xml, "tx", EetEnvironment.PLAYGROUND))
            val p = assertIs<PodpisOdpovedi.Overen>(r.podpis, "$nazev: ${r.podpis}")
            assertEquals(r.pok, p.pok, nazev)
            assertEquals(r.uuidZpravy, p.uuidZpravy, nazev)
            assertEquals(r.datPrij, p.datPrij, nazev)
            assertEquals(r.test, p.test, nazev)
            assertTrue(p.cnZnamy, nazev)
            assertEquals("b810009edeaf22f6004fb5951e4a10a17ee71e41ab207f912c086ef4cafbf93b", p.otiskCertifikatu)
        }
    }

    @Test
    fun odpovedPgVProdukciJeJineProstredi() {
        for (nazev in podepsane) {
            val r = EetResponseParser.parse(200, text(nazev), null, EetEnvironment.PRODUKCE)
            val p = assertIs<PodpisOdpovedi.JineProstredi>(assertIs<EetResult.Prijato>(r).podpis, nazev)
            assertEquals(EetEnvironment.PLAYGROUND, p.prostrediCertifikatu)
            assertEquals(r.pok, p.pok)
            assertEquals(r.uuidZpravy, p.uuidZpravy)
            assertEquals(r.datPrij, p.datPrij)
            assertTrue(p.test)
        }
    }

    @Test
    fun parserBezProstrediNeoveruje() {
        val r = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, text("a_prijato"), null, null))
        assertEquals(PodpisOdpovedi.Neoveren(DuvodNeovereni.NEPROVEDENO, null), r.podpis)
    }

    @Test
    fun nepodepsaneChybySeNeoveruji() {
        // d, e1–e3: Chyba (0, 3, 4, 6) – FS nepodepisuje (P13); parser je nevrací jako Prijato, ověření nevzniká
        for (v in C14nVektory.ODPOVEDI.filter { it.body == null }) {
            val xml = Base64.decode(v.b64).decodeToString()
            val r = EetResponseParser.parse(200, xml, null, EetEnvironment.PLAYGROUND)
            assertTrue(r !is EetResult.Prijato, v.nazev)
            neoveren(xml, DuvodNeovereni.CHYBI, v.nazev)
        }
    }

    // ------------------------------------------------------------------ změna podepsaných bajtů

    @Test
    fun zmenaBodyNeboSignedInfo() {
        val a = text("a_prijato")
        val b = text("b_varovani")
        neoveren(a.nahrad("dat_prij=\"2026-12-16T15:18:09+01:00\"", "dat_prij=\"2026-12-16T15:18:10+01:00\""), DuvodNeovereni.DIGEST)
        neoveren(a.nahrad("pok=\"c05178b7", "pok=\"d05178b7"), DuvodNeovereni.DIGEST)
        val varovani = b.indexOf("<eet:Varovani")
        val zacatekTextu = b.indexOf('>', varovani) + 1
        neoveren(b.substring(0, zacatekTextu) + "X" + b.substring(zacatekTextu + 1), DuvodNeovereni.DIGEST, "text Varovani")
        // bílý uzel v SignedInfo je podepsaný (P10)
        val si = a.indexOf("<SignedInfo>") + "<SignedInfo>".length
        neoveren(a.substring(0, si) + " " + a.substring(si), DuvodNeovereni.PODPIS, "bílý uzel SignedInfo")
        // SignatureValue jiná (platný Base64)
        val sv = a.indexOf("<SignatureValue>") + "<SignatureValue>".length
        val zmeneny = if (a[sv] == 'A') 'B' else 'A'
        neoveren(a.substring(0, sv) + zmeneny + a.substring(sv + 1), DuvodNeovereni.PODPIS, "SignatureValue")
    }
}
