package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.PoVznikuTrzby
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T1 prodej hotově (docs/25 kap. 5.1, 5.2, 5.6; test `ProdejHotoveTest`). */
class ProdejHotoveTest {

    @Test
    fun trzbaDataARozpad() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val volani = mutableListOf<TrzbaId>()
        c.poVznikuTrzby = PoVznikuTrzby { volani += it }
        val t = c.prodej.prodejHotove(listOf(pol(m = 2000, cena = 4_500), pol("Čaj", cena = 3_000)), h(12_000)).ok()
        assertEquals("2700000001", t.poradCis)
        assertEquals(o.hodiny.cas, t.datTrzby)
        assertEquals(emptyList(), t.varovani)
        assertEquals(listOf(t.id), volani, "háček PR 6 právě jednou")
        val ocekavana = EetXml.dataElement(
            mapOf(
                "eic_popl" to EIC,
                "id_jednotky" to "1",
                "id_pokl" to ID_POKL,
                "porad_cis" to "2700000001",
                "dat_trzby" to EetFormat.dateTime(o.hodiny.cas),
                "celk_trzba" to "120.00",
            ),
        )
        assertEquals(
            listOf("PRODEJ|CEKA|12000|12000|0|${o.hodiny.cas}|$ocekavana"),
            c.driver.radky(
                "SELECT typ, stav_eet, celk_trzba, castka_hotove, castka_qr, dat_trzby, data_xml FROM trzba",
                7,
            ),
        )
        assertEquals(
            listOf("1|Káva|2000|4500|9000", "2|Čaj|1000|3000|3000"),
            c.driver.radky("SELECT poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem FROM polozka", 5),
        )
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM pokus_odeslani"), "pokus vzniká až v PR 6")
        overInvariantRady(c.driver)
    }

    /** Bez položek: jen částka (rychlý prodej). */
    @Test
    fun bezPolozek() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(emptyList(), h(5_000)).ok()
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM polozka"))
    }

    @Test
    fun validaceVstupu() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        fun chyba(v: ProdejVysledek<*>) = (v as ProdejVysledek.NeplatnyVstup).chyba
        val p = c.prodej
        assertEquals(ChybaVstupu.CastkaMimoRozsah, chyba(p.prodejHotove(emptyList(), h(0))))
        assertEquals(ChybaVstupu.CastkaMimoRozsah, chyba(p.prodejHotove(emptyList(), h(10_000_000_000))))
        assertEquals(ChybaVstupu.SoucetPolozek, chyba(p.prodejHotove(listOf(pol()), h(4_501))))
        assertEquals(ChybaVstupu.PrilisPolozek, chyba(p.prodejHotove(List(201) { pol(cena = 1) }, h(201))))
        val vadne = listOf(
            pol(nazev = "  "),
            pol(nazev = "x".repeat(101)),
            pol(nazev = "Ká​va"),
            pol(nazev = "Ká‮va"),
            pol(nazev = "Ká\nva"),
            pol(m = 0),
            pol(m = 99_999_001),
            pol(m = Long.MIN_VALUE, cena = 1, celkem = 1),
            pol(cena = 10_000_000_000, celkem = 1),
            pol(celkem = 4_499), // ≠ m × cena / 1000
        )
        for ((i, v) in vadne.withIndex()) {
            assertEquals(ChybaVstupu.Polozka(1), chyba(p.prodejHotove(listOf(pol(), v), h(9_000))), "případ $i")
        }
        // polovina od nuly: 1,5 ks × 0,01 Kč = 0,015 → 0,02
        c.prodej.prodejHotove(listOf(pol(m = 1_500, cena = 1, celkem = 2)), h(2)).ok()
        c.prodej.prodejHotove(listOf(pol(nazev = "  Ořez  ")), h(4_500)).ok()
        assertTrue(c.driver.radky("SELECT nazev FROM polozka", 1).contains("Ořez"))
        assertEquals(2L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"), "neplatný vstup číslo nespotřebuje")
    }

    /** Zaokrouhlení spočítá core (kontrolor 2, bezpecak): 81,60 → 82,00; 81,50 → 82,00; 81,49 → 81,00. */
    @Test
    fun zaokrouhleniDeterministicky() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        for ((suma, celkem) in listOf(8_160L to 8_200L, 8_150L to 8_200L, 8_149L to 8_100L, 8_100L to 8_100L)) {
            c.prodej.prodejHotove(listOf(pol(cena = suma)), h(celkem), Doplnek.Zaokrouhleni).ok()
        }
        assertEquals(
            listOf("Zaokrouhlení|40", "Zaokrouhlení|50", "Zaokrouhlení|-49"),
            c.driver.radky("SELECT nazev, cena_celkem FROM polozka WHERE nazev = 'Zaokrouhlení' ORDER BY id", 2),
        )
        // do EET jde skutečně přijatá (zaokrouhlená) částka
        assertEquals(
            listOf("8200|8200|1", "8200|8200|1", "8100|8100|1", "8100|8100|1"),
            c.driver.radky(
                "SELECT celk_trzba, castka_hotove, data_xml LIKE '%celk_trzba=\"' || (celk_trzba / 100) || '.00\"%' " +
                    "FROM trzba ORDER BY id",
                3,
            ),
        )
        // volající jen ověří celkem = Σ + x
        val v = c.prodej.prodejHotove(listOf(pol(cena = 8_160)), h(8_100), Doplnek.Zaokrouhleni)
        assertEquals(ProdejVysledek.NeplatnyVstup(ChybaVstupu.SoucetPolozek), v)
        // v QR zaokrouhlení není
        val qr = c.prodej.rezervujQr(listOf(pol(cena = 8_160)), h(8_200), h(0), Doplnek.Zaokrouhleni)
        assertEquals(ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek), qr)
        // doplněk bez položek nedává smysl
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek),
            c.prodej.prodejHotove(emptyList(), h(100), Doplnek.Spropitne(h(100))),
        )
        overInvariantRady(c.driver)
    }

    @Test
    fun spropitne() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(listOf(pol()), h(6_500), Doplnek.Spropitne(h(2_000))).ok()
        assertEquals(listOf("6500"), c.driver.radky("SELECT celk_trzba FROM trzba", 1), "Data = přijatá částka")
        assertEquals(
            listOf("Spropitné|1000|2000"),
            c.driver.radky("SELECT nazev, mnozstvi_tisicin, cena_celkem FROM polozka WHERE poradi = 2", 3),
        )
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek),
            c.prodej.prodejHotove(listOf(pol()), h(4_500), Doplnek.Spropitne(h(0))),
        )
    }

    /** Oponent 24: Data neprojdou (injekce) → `NeplatnaData`, číslo ani řada nevznikne. */
    @Test
    fun neplatnaDataCisloNespotrebuje() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.sestavData = { _, _, _, _ -> null }
        assertEquals(ProdejVysledek.NeplatnaData, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(
            listOf("0|0"),
            c.driver.radky("SELECT (SELECT count(*) FROM ciselna_rada), (SELECT count(*) FROM cislo_dokladu)", 2),
        )
        c.sestavData = cz.ok3nko.pokladna.core.prodej.DataTrzby::sestav
        assertEquals("2700000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
    }

    /** Kontrolor 6: před minimálním datem prostředí jen varování (PRODUKCE 1. 1. 2027). */
    @Test
    fun predMinimalnimDatem() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = EetFormat.parseDateTime("2026-12-31T10:00:00+01:00")!!
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val t = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(listOf(VarovaniProdeje.PredMinimalnimDatem), t.varovani)
        assertEquals("2610000001", t.poradCis)
    }
}
