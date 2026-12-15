package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/28 kap. 4.2: každý řádek tabulky klasifikace, PRODUKCE × PG, pořadí kontrol [F11]. */
class KlasifikaceTest {
    private val uuid = "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b"
    private val pokPg = "aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-ff"
    private val pokProd = "aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-01"

    private fun o(r: EetResult) = OdeslaniVysledek(r, 120, 4000)

    private fun prijato(
        pok: String = pokPg,
        u: String? = uuid,
        test: Boolean = true,
        var10: Int = 0,
        zkr: Boolean = false,
    ) = EetResult.Prijato(pok, u, 1_800_000_000, test, List(var10) { Varovani(it + 1, "v") }, zkr, 200, "t")

    private fun v(r: EetResult, p: EetEnvironment = PLAYGROUND, overeno: Boolean? = null) =
        Klasifikace.vyhodnot(o(r), uuid, p, overeno)

    private fun neplatna(x: Vysledek, d: DuvodPokusu, kriticka: Boolean): Vysledek.Neplatna {
        val n = assertIs<Vysledek.Neplatna>(x)
        assertEquals(d, n.duvod)
        assertEquals(kriticka, n.kriticka)
        return n
    }

    @Test
    fun prijatoPg() {
        val p = assertIs<Vysledek.Prijato>(v(prijato()))
        assertEquals(pokPg, p.pok)
        assertTrue(p.test)
    }

    @Test
    fun prijatoProdukceJenSOverenymPodpisem() {
        val r = prijato(pokProd, test = false)
        neplatna(v(r, PRODUKCE, null), DuvodPokusu.PODPIS_NEOVEREN, false)
        neplatna(v(r, PRODUKCE, false), DuvodPokusu.PODPIS_NEOVEREN, false)
        assertIs<Vysledek.Prijato>(v(r, PRODUKCE, true))
        // PG podpis nevyžaduje
        assertIs<Vysledek.Prijato>(v(prijato(), PLAYGROUND, null))
        assertIs<Vysledek.Prijato>(v(prijato(), PLAYGROUND, false))
    }

    @Test
    fun prijatoNesouladProstredi() {
        // PRODUKCE: test=true nebo -ff
        neplatna(v(prijato(pokProd, test = true), PRODUKCE, true), DuvodPokusu.TEST_PRIZNAK, true)
        neplatna(v(prijato(pokPg, test = false), PRODUKCE, true), DuvodPokusu.TEST_PRIZNAK, true)
        neplatna(
            v(prijato("aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-FF", test = false), PRODUKCE, true),
            DuvodPokusu.TEST_PRIZNAK,
            true,
        )
        // PG: test chybí (=false) nebo POK bez -ff
        neplatna(v(prijato(pokPg, test = false)), DuvodPokusu.TEST_PRIZNAK, true)
        neplatna(v(prijato(pokProd, test = true)), DuvodPokusu.TEST_PRIZNAK, true)
        // -FF velkými v PG projde
        assertIs<Vysledek.Prijato>(v(prijato("aaaaaaaa-bbbbbbbb-cccccccc-dddddddd-FF")))
        // text nese POK pro audit
        assertEquals("pok=$pokPg", neplatna(v(prijato(pokPg, test = false)), DuvodPokusu.TEST_PRIZNAK, true).text)
    }

    @Test
    fun uuidChybiNeboJine() {
        neplatna(v(prijato(u = null)), DuvodPokusu.UUID_NESOUHLASI, false)
        neplatna(v(prijato(u = "00000000-0000-0000-0000-000000000000")), DuvodPokusu.UUID_NESOUHLASI, false)
        // jiná velikost písmen = shoda
        assertIs<Vysledek.Prijato>(v(prijato(u = uuid.uppercase())))
    }

    @Test
    fun f11CizeUuidMaPrednostPredProstredim() {
        val cizi = "00000000-0000-0000-0000-000000000000"
        // cizí odpověď s test=true v PRODUKCI nesmí zablokovat frontu
        neplatna(v(prijato(pokPg, u = cizi, test = true), PRODUKCE, true), DuvodPokusu.UUID_NESOUHLASI, false)
        neplatna(
            v(EetResult.OverenoOk(true, cizi, emptyList(), false, 200, null), PRODUKCE),
            DuvodPokusu.UUID_NESOUHLASI,
            false,
        )
        neplatna(
            v(EetResult.Odmitnuto(6, "x", cizi, true, 200, null), PRODUKCE),
            DuvodPokusu.UUID_NESOUHLASI,
            false,
        )
        // chybějící UUID + nesoulad prostředí → kritická (ke v3 1)
        neplatna(v(prijato(pokPg, u = null, test = true), PRODUKCE, true), DuvodPokusu.TEST_PRIZNAK, true)
        neplatna(v(EetResult.DocasnaChyba(-1, "x", null, true, 200, null), PRODUKCE), DuvodPokusu.TEST_PRIZNAK, true)
    }

    @Test
    fun overenoOkJeVzdyKriticke() {
        neplatna(v(EetResult.OverenoOk(true, uuid, emptyList(), false, 200, null)), DuvodPokusu.OVERENI_V_OSTREM, true)
        neplatna(
            v(EetResult.OverenoOk(false, null, emptyList(), false, 200, null), PRODUKCE),
            DuvodPokusu.OVERENI_V_OSTREM,
            true,
        )
    }

    @Test
    fun docasna() {
        val d8 = assertIs<Vysledek.Docasna>(v(EetResult.DocasnaChyba(8, "osm", uuid, true, 200, null)))
        assertEquals(8, d8.kod)
        assertEquals("osm", d8.text)
        assertEquals(-1, assertIs<Vysledek.Docasna>(v(EetResult.DocasnaChyba(-1, "x", null, false, 200, null))).kod)
        assertEquals(-999, assertIs<Vysledek.Docasna>(v(EetResult.DocasnaChyba(-999, "x", null, false, 200, null))).kod)
        // test=true v PRODUKCI → kritická
        val t =
            neplatna(
                v(EetResult.DocasnaChyba(-1, "x", uuid, true, 200, null), PRODUKCE),
                DuvodPokusu.TEST_PRIZNAK,
                true,
            )
        assertEquals("kod=-1", t.text)
        // test=false v PG kritické není (O3 A)
        assertIs<Vysledek.Docasna>(v(EetResult.DocasnaChyba(-1, "x", null, false, 200, null), PLAYGROUND))
        // neplatný kód (parser ho nepustí) → fail-safe nekritická
        neplatna(v(EetResult.DocasnaChyba(5, "x", null, false, 200, null)), DuvodPokusu.STRUKTURA, false)
    }

    @Test
    fun odmitnuto() {
        for (k in listOf(2, 3, 4, 6, 7, 99)) {
            val x = assertIs<Vysledek.Odmitnuto>(v(EetResult.Odmitnuto(k, "t", uuid, false, 200, null)))
            assertEquals(k, x.kod)
        }
        neplatna(v(EetResult.Odmitnuto(4, "t", null, true, 200, null), PRODUKCE), DuvodPokusu.TEST_PRIZNAK, true)
        neplatna(v(EetResult.Odmitnuto(8, "t", null, false, 200, null)), DuvodPokusu.STRUKTURA, false)
    }

    @Test
    fun faulty() {
        val s = assertIs<Vysledek.Docasna>(v(EetResult.SoapFault(DruhFaultu.SERVER, "soap:Server", "chyba", 500, null)))
        assertNull(s.kod)
        assertEquals("soap:Server: chyba", s.text)
        assertNull(assertIs<Vysledek.Odmitnuto>(v(EetResult.SoapFault(DruhFaultu.CLIENT, "c", "x", 500, null))).kod)
        assertNull(
            assertIs<Vysledek.Odmitnuto>(v(EetResult.SoapFault(DruhFaultu.NEROZPOZNANY, "q", "x", 500, null))).kod,
        )
        // Fault 100 + 2 + 300 znaků → ořez na 300 po spojení
        val dlouhy = v(EetResult.SoapFault(DruhFaultu.SERVER, "f".repeat(100), "s".repeat(300), 500, null))
        assertEquals(300, assertIs<Vysledek.Docasna>(dlouhy).text!!.length)
    }

    @Test
    fun neplatnaANedoruceno() {
        val n = neplatna(
            v(EetResult.NeplatnaOdpoved(DuvodNeplatnosti.POK_NEPLATNY, "SUROVY", uuid, "popis", 200, null)),
            DuvodPokusu.POK_NEPLATNY,
            false,
        )
        assertEquals("pok=SUROVY", n.text)
        val s = neplatna(
            v(EetResult.NeplatnaOdpoved(DuvodNeplatnosti.STRUKTURA, null, null, "popis", 200, null)),
            DuvodPokusu.STRUKTURA,
            false,
        )
        assertEquals("popis", s.text)
        neplatna(
            v(EetResult.NeplatnaOdpoved(DuvodNeplatnosti.DAT_PRIJ_NEPLATNY, null, null, "p", 200, null)),
            DuvodPokusu.DAT_PRIJ_NEPLATNY,
            false,
        )
        for (d in DuvodNedoruceni.entries) {
            val x = assertIs<Vysledek.Nedoruceno>(v(EetResult.Nedoruceno(d, "popis", null, null)))
            assertEquals(d.name, x.duvod.kod) // TIMEOUT ≡ SIT ve frontě, v DB 1:1
        }
    }

    @Test
    fun varovaniNejvys10AZkracena() {
        val p = assertIs<Vysledek.Prijato>(v(prijato(var10 = 10, zkr = true)))
        assertEquals(10, p.varovani.size)
        assertTrue(p.zkracena)
    }

    @Test
    fun nicNeodeslo() {
        val ano = listOf(
            Vysledek.Blokovano(Blokace.PODPIS), Vysledek.KlicDocasne, Vysledek.LokalniChyba(DuvodPokusu.PODPIS),
            Vysledek.Zastarala, Vysledek.PredOdeslanim, Vysledek.PodpisZaseknuty, Vysledek.Zastaveno,
            Vysledek.ZapisSelhal(true, ZapisFaze.PRED_T4), Vysledek.ZapisSelhal(false, ZapisFaze.PO_T4_NEODESLANO),
        )
        val ne = listOf(
            Vysledek.ZapisSelhal(false, ZapisFaze.PO_ODESLANI),
            Vysledek.ChybaOdesli,
            Vysledek.Prerusen,
            Vysledek.UzBezi,
            Vysledek.UzOdeslano,
            Vysledek.Docasna(8, null),
            Vysledek.Nedoruceno(DuvodPokusu.SIT, null),
        )
        ano.forEach { assertTrue(it.nicNeodeslo(), "$it") }
        ne.forEach { assertTrue(!it.nicNeodeslo(), "$it") }
    }
}
