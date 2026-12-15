package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** docs/28 kap. 4.2 – doplněk: hranice kódů, pořadí kroků 2–4 [F11], cizí UUID u všech variant s UUID, ořez textů. */
class KlasifikaceDoplnekTest {
    private val uuid = "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b"
    private val cizi = "00000000-0000-4000-8000-000000000000"
    private val pokPg = "aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-ff"
    private val pokProd = "aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-01"

    private fun v(r: EetResult, p: EetEnvironment = PLAYGROUND, overeno: Boolean? = null) =
        Klasifikace.vyhodnot(OdeslaniVysledek(r, 1, 1), uuid, p, overeno)

    private fun neplatna(x: Vysledek, d: DuvodPokusu, kriticka: Boolean): Vysledek.Neplatna {
        val n = assertIs<Vysledek.Neplatna>(x)
        assertEquals(d, n.duvod)
        assertEquals(kriticka, n.kriticka)
        return n
    }

    private fun docasna(kod: Int, u: String? = uuid, test: Boolean = false, text: String = "t") =
        EetResult.DocasnaChyba(kod, text, u, test, 200, null)

    private fun odmitnuto(kod: Int, u: String? = uuid, test: Boolean = false) =
        EetResult.Odmitnuto(kod, "t", u, test, 200, null)

    private fun prijato(pok: String, u: String?, test: Boolean) =
        EetResult.Prijato(pok, u, 1_800_000_000, test, emptyList(), false, 200, null)

    @Test
    fun hraniceKoduDocasneChyby() {
        assertEquals(-1, assertIs<Vysledek.Docasna>(v(docasna(-1))).kod)
        assertEquals(-999, assertIs<Vysledek.Docasna>(v(docasna(-999))).kod)
        assertEquals(8, assertIs<Vysledek.Docasna>(v(docasna(8))).kod)
        // mimo −1…−999 a 8 → fail-safe nekritická (tržba čeká), nikdy odmítnutí
        for (k in listOf(-1000, 0, 1, 7, 9)) neplatna(v(docasna(k)), DuvodPokusu.STRUKTURA, false)
    }

    @Test
    fun hraniceKoduOdmitnuti() {
        assertEquals(1, assertIs<Vysledek.Odmitnuto>(v(odmitnuto(1))).kod)
        assertEquals(Int.MAX_VALUE, assertIs<Vysledek.Odmitnuto>(v(odmitnuto(Int.MAX_VALUE))).kod)
        // kód 0, záporný a 8 nejsou odmítnutí → fail-safe nekritická
        for (k in listOf(0, -1, -999, 8)) neplatna(v(odmitnuto(k)), DuvodPokusu.STRUKTURA, false)
    }

    @Test
    fun poradiKroku3Pred4VProdukci() {
        // chybějící UUID (krok 3) má přednost před neověřeným podpisem (krok 4)
        neplatna(v(prijato(pokProd, null, false), PRODUKCE, null), DuvodPokusu.UUID_NESOUHLASI, false)
        neplatna(v(prijato(pokProd, null, false), PRODUKCE, true), DuvodPokusu.UUID_NESOUHLASI, false)
        // nesoulad prostředí (krok 2) má přednost před neověřeným podpisem (krok 4)
        neplatna(v(prijato(pokProd, uuid, true), PRODUKCE, null), DuvodPokusu.TEST_PRIZNAK, true)
        neplatna(v(prijato(pokPg, uuid, false), PRODUKCE, false), DuvodPokusu.TEST_PRIZNAK, true)
    }

    @Test
    fun ciziUuidUVsechVariantSUuid() {
        val varianty = listOf(
            prijato(pokPg, cizi, true) to "pok=$pokPg",
            EetResult.OverenoOk(true, cizi, emptyList(), false, 200, null) to null,
            docasna(8, cizi) to "kod=8",
            docasna(-1, cizi) to "kod=-1",
            odmitnuto(4, cizi) to "kod=4",
            odmitnuto(6, cizi) to "kod=6",
            EetResult.NeplatnaOdpoved(DuvodNeplatnosti.POK_NEPLATNY, "SUROVY", cizi, "p", 200, null) to "pok=SUROVY",
        )
        for (p in listOf(PLAYGROUND, PRODUKCE)) {
            for ((r, text) in varianty) {
                // F11: nikdy kritická, nikdy odmítnutí ani blokace; text bez textů FS
                assertEquals(text, neplatna(v(r, p, true), DuvodPokusu.UUID_NESOUHLASI, false).text, "$p $r")
            }
        }
        // shoda bez ohledu na velikost písmen u chybové odpovědi
        assertIs<Vysledek.Odmitnuto>(v(odmitnuto(3, uuid.uppercase())))
        // chybová odpověď bez UUID se klasifikuje podle kódu
        assertIs<Vysledek.Odmitnuto>(v(odmitnuto(3, null)))
        assertIs<Vysledek.Docasna>(v(docasna(-1, null)))
    }

    @Test
    fun chybaSTestemVPlaygrounduNeniKriticka() {
        // test=true je v PG správně; kritický je jen v PRODUKCI
        assertIs<Vysledek.Docasna>(v(docasna(-1, test = true)))
        assertIs<Vysledek.Odmitnuto>(v(odmitnuto(3, test = true)))
        neplatna(v(odmitnuto(3, test = true), PRODUKCE), DuvodPokusu.TEST_PRIZNAK, true)
    }

    @Test
    fun faultANedorucenoBezKontrolyUuid() {
        assertNull(assertIs<Vysledek.Docasna>(v(EetResult.SoapFault(DruhFaultu.SERVER, "s", "x", 500, null))).kod)
        val n = assertIs<Vysledek.Nedoruceno>(v(EetResult.Nedoruceno(DuvodNedoruceni.TIMEOUT, "popis", null, null)))
        assertEquals(DuvodPokusu.TIMEOUT, n.duvod)
        assertEquals("popis", n.text)
    }

    @Test
    fun orezTextuNa300() {
        val d = assertIs<Vysledek.Docasna>(v(docasna(-1, text = "x".repeat(301))))
        assertEquals(300, d.text!!.length)
        val o = assertIs<Vysledek.Docasna>(v(docasna(-1, text = "y".repeat(300))))
        assertEquals("y".repeat(300), o.text)
        val r = EetResult.NeplatnaOdpoved(DuvodNeplatnosti.STRUKTURA, null, null, "z".repeat(400), 1, null)
        assertEquals(300, assertIs<Vysledek.Neplatna>(v(r)).text!!.length)
    }
}
