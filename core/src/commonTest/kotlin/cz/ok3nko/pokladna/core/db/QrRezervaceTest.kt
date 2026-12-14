package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.PropadleCislo
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** QR (T2, T2a, T2b; N3) a propadlá čísla (docs/25 kap. 5.3, 5.4, 7; `QrRezervaceTest`, `RezervacePoPaduTest`). */
class QrRezervaceTest {

    /** N3: kombinovaná platba – QR jen na část převodem; Zaplaceno přenese položky a rozpad. */
    @Test
    fun rezervaceAZaplaceno() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.prodej.rezervujQr(
            listOf(pol(cena = 7_000), pol("Čaj", cena = 2_000)),
            h(10_000),
            h(3_000),
            Doplnek.Spropitne(h(1_000)),
        ).ok()
        assertEquals("2700000001", r.poradCis)
        assertEquals(7_000L, r.castkaQr.hodnota)
        assertEquals(10_000L, r.celkem.hodnota)
        assertEquals(r.poradCis, c.prodej.otevrenaRezervace().ok()!!.poradCis)
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr }, "rezervace tohoto běhu")
        assertEquals(3L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        // druhá rezervace nevznikne
        assertEquals(
            ProdejVysledek.RezervaceExistuje(r.poradCis),
            c.prodej.rezervujQr(listOf(pol()), h(4_500)),
        )
        assertEquals(1L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"))
        // nesoulad částky: rezervace zůstává
        assertEquals(ProdejVysledek.NesouladCastky, c.prodej.zaplacenoQr(r.poradCis, h(10_000), h(2_000)))
        assertEquals(ProdejVysledek.NesouladCastky, c.prodej.zaplacenoQr(r.poradCis, h(9_000), h(3_000)))
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zaplacenoQr("2700000099", h(10_000), h(3_000)))
        o.hodiny.posun(60)
        val t = c.prodej.zaplacenoQr(r.poradCis, h(10_000), h(3_000)).ok()
        assertEquals(o.hodiny.cas, t.datTrzby)
        assertEquals(emptyList(), t.varovani)
        assertEquals(
            listOf("10000|3000|7000|${o.hodiny.cas}"),
            c.driver.radky("SELECT celk_trzba, castka_hotove, castka_qr, dat_trzby FROM trzba", 4),
        )
        assertEquals(
            listOf("Káva|7000", "Čaj|2000", "Spropitné|1000"),
            c.driver.radky("SELECT nazev, cena_celkem FROM polozka ORDER BY poradi", 2),
        )
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        assertNull(c.prodej.otevrenaRezervace().ok())
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zaplacenoQr(r.poradCis, h(10_000), h(3_000)))
        overInvariantRady(c.driver)
    }

    @Test
    fun validaceQr() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        fun chyba(v: ProdejVysledek<*>) = (v as ProdejVysledek.NeplatnyVstup).chyba
        assertEquals(ChybaVstupu.CastHotoveNeplatna, chyba(c.prodej.rezervujQr(listOf(pol()), h(4_500), h(4_500))))
        assertEquals(ChybaVstupu.CastHotoveNeplatna, chyba(c.prodej.rezervujQr(listOf(pol()), h(4_500), h(-1))))
        // spropitné jen do hotovostní části
        assertEquals(
            ChybaVstupu.Doplnek,
            chyba(c.prodej.rezervujQr(listOf(pol()), h(6_500), h(1_000), Doplnek.Spropitne(h(2_000)))),
        )
        assertEquals(ChybaVstupu.CastHotoveNeplatna, chyba(c.prodej.zaplacenoQr("2700000001", h(100), h(100))))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }

    /** Kontrolor 5: dokončení víc než 1 h po přidělení → varování `DokoncenoPozde`. */
    @Test
    fun dokoncenoPozde() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        o.hodiny.posun(3_601)
        val t = c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)).ok()
        assertEquals(listOf(VarovaniProdeje.DokoncenoPozde(r.pridelen)), t.varovani)
        overInvariantRady(c.driver)
    }

    /** T2b v tomto běhu: `ZRUSENO`, položky smazané, audit; číslo je v propadlých. */
    @Test
    fun zruseniVTomtoBehu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500), h(500)).ok()
        o.hodiny.posun(30)
        c.prodej.zrusQr(r.poradCis).ok()
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zrusQr(r.poradCis))
        assertEquals(listOf("PROPADLO|ZRUSENO"), c.driver.radky("SELECT stav, duvod_propadnuti FROM cislo_dokladu", 2))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        assertTrue(c.udalosti().contains("CISLO_PROPADLO|porad=${r.poradCis};duvod=ZRUSENO"))
        assertEquals(
            listOf(PropadleCislo(r.poradCis, DuvodPropadnuti.ZRUSENO, r.pridelen, o.hodiny.cas, h(4_000), h(4_500))),
            c.prodej.propadlaCisla(o.hodiny.cas, o.hodiny.cas + 1).ok(),
        )
        assertEquals(emptyList(), c.prodej.propadlaCisla(o.hodiny.cas + 1, o.hodiny.cas + 100).ok())
        // další prodej pokračuje v řadě; mezera je jen propadlé číslo
        assertEquals("2700000002", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        overInvariantRady(c.driver)
    }

    /** `NedokoncenaQr` jen z minulých běhů (i přes `otevri` z registru); zrušení po pádu = `NEDOKONCENO`. */
    @Test
    fun rezervacePoPadu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        val c1 = o.ok() // instance z registru: stále tento běh
        assertTrue(c1.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr })
        c.zavri()
        val c2 = o.ok()
        val u = c2.upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.NedokoncenaQr>()
        assertEquals(listOf(UpozorneniPriOtevreni.NedokoncenaQr(r.poradCis, r.pridelen, 4_500, 4_500)), u)
        c2.prodej.zrusQr(r.poradCis).ok()
        assertTrue(c2.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr })
        assertEquals(listOf("NEDOKONCENO"), c2.driver.radky("SELECT duvod_propadnuti FROM cislo_dokladu", 1))
        overInvariantRady(c2.driver)
    }

    /** Rezervace z minulého běhu jde dokončit; upozornění zmizí. */
    @Test
    fun dokonceniPoPadu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.zavri()
        o.hodiny.posun(7_200)
        val c2 = o.ok()
        assertTrue(c2.upozorneni.value.any { it is UpozorneniPriOtevreni.NedokoncenaQr })
        val t = c2.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)).ok()
        assertIs<VarovaniProdeje.DokoncenoPozde>(t.varovani.single())
        assertTrue(c2.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr })
        overInvariantRady(c2.driver)
    }

    /** Invariant mezer: `count = posledni` i s propadlými čísly; dotaz podle okna `uzavren`. */
    @Test
    fun propadlaCislaVObdobi() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val zacatek = o.hodiny.cas
        repeat(3) {
            val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
            o.hodiny.posun(100)
            c.prodej.zrusQr(r.poradCis).ok()
            c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        }
        assertEquals(3, c.prodej.propadlaCisla(zacatek, o.hodiny.cas + 1).ok().size)
        assertEquals(1, c.prodej.propadlaCisla(zacatek, zacatek + 101).ok().size)
        assertEquals(
            listOf("6|6"),
            c.driver.radky("SELECT posledni, (SELECT count(*) FROM cislo_dokladu) FROM ciselna_rada", 2),
        )
        overInvariantRady(c.driver)
    }
}
