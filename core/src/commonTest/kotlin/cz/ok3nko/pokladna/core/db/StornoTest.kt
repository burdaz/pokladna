package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlin.test.Test
import kotlin.test.assertEquals

/** T3 storno (docs/25 kap. 5.5; test `StornoTest`). */
class StornoTest {

    @Test
    fun stornoHotoveAPrevodem() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val p = c.prodej.prodejHotove(listOf(pol(cena = 10_000)), h(10_000)).ok()
        o.hodiny.posun(60)
        val s = c.prodej.storno(p.id, h(3_000), ZpusobVraceni.HOTOVE).ok()
        c.prodej.storno(p.id, h(2_000), ZpusobVraceni.PREVOD, listOf(pol("Vratka", m = -1000, cena = 2_000))).ok()
        assertEquals(o.hodiny.cas, s.datTrzby)
        assertEquals(
            listOf("STORNO|-3000|-3000|0|${p.id.hodnota}", "STORNO|-2000|0|-2000|${p.id.hodnota}"),
            c.driver.radky(
                "SELECT typ, celk_trzba, castka_hotove, castka_qr, puvodni_trzba_id FROM trzba WHERE typ = 'STORNO'",
                5,
            ),
        )
        assertEquals(listOf("STORNO", "STORNO"), c.driver.radky("SELECT ucel FROM cislo_dokladu WHERE poradi > 1", 1))
        assertEquals(
            listOf("Vratka|-1000|-2000"),
            c.driver.radky("SELECT nazev, mnozstvi_tisicin, cena_celkem FROM polozka WHERE nazev = 'Vratka'", 3),
        )
        // zbytek 5 000: víc nejde
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            c.prodej.storno(p.id, h(5_001), ZpusobVraceni.HOTOVE),
        )
        c.prodej.storno(p.id, h(5_000), ZpusobVraceni.HOTOVE).ok()
        overInvariantRady(c.driver)
    }

    @Test
    fun nelze() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PUVODNI_NEEXISTUJE),
            c.prodej.storno(TrzbaId(999), h(100), ZpusobVraceni.HOTOVE),
        )
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val s = c.prodej.storno(p.id, h(100), ZpusobVraceni.HOTOVE).ok()
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.NENI_PRODEJ),
            c.prodej.storno(s.id, h(50), ZpusobVraceni.HOTOVE),
            "storno storna",
        )
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah),
            c.prodej.storno(p.id, h(0), ZpusobVraceni.HOTOVE),
        )
        // odmítnutí storna číslo nespotřebuje
        assertEquals(2L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"))
    }

    /** Aktuální `id_pokl` (03 2.3) a storno přes rok (N11). */
    @Test
    fun aktualniKonfiguraceAPresRok() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        c.zapis.zapis { konfiguraceQueries.upravitPokladnu(EIC, 1, "pokl-2", 2000, 1) }
        o.hodiny.cas = EetFormat.parseDateTime("2028-01-02T10:00:00+01:00")!!
        val s = c.prodej.storno(p.id, h(1_000), ZpusobVraceni.HOTOVE).ok()
        assertEquals("2800000001", s.poradCis)
        assertEquals(listOf("pokl-2"), c.driver.radky("SELECT id_pokl FROM trzba WHERE id = ${s.id.hodnota}", 1))
        overInvariantRady(c.driver)
    }

    /** P3 A: storno odmítnuté tržby jde, s varováním. */
    @Test
    fun stornoOdmitnuteTrzby() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        c.zapis.zapis {
            c.driver.odmitniTrzbu(p.id.hodnota)
        }
        val s = c.prodej.storno(p.id, h(1_000), ZpusobVraceni.HOTOVE).ok()
        assertEquals(listOf(VarovaniProdeje.PuvodniOdmitnuta), s.varovani)
    }

    /** Oponent N7: zbytek zahrnuje spropitné. */
    @Test
    fun stornoProdejeSeSpropitnym() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val p = c.prodej.prodejHotove(listOf(pol(cena = 10_000)), h(12_000), Doplnek.Spropitne(h(2_000))).ok()
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            c.prodej.storno(p.id, h(12_001), ZpusobVraceni.HOTOVE),
        )
        c.prodej.storno(p.id, h(12_000), ZpusobVraceni.HOTOVE).ok()
        // spropitné u storna není
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek),
            c.prodej.storno(
                p.id,
                h(100),
                ZpusobVraceni.HOTOVE,
                listOf(pol(cena = -50, celkem = -50)),
                Doplnek.Spropitne(h(50)),
            ),
        )
    }

    /** Kontrolor N5: zaokrouhlení storna −24,40 → −24,00 jen při vrácení hotově. */
    @Test
    fun zaokrouhleniStorna() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val p = c.prodej.prodejHotove(listOf(pol(cena = 2_440)), h(2_400), Doplnek.Zaokrouhleni).ok()
        val vratka = listOf(pol(m = -1000, cena = 2_440, celkem = -2_440))
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek),
            c.prodej.storno(p.id, h(2_400), ZpusobVraceni.PREVOD, vratka, Doplnek.Zaokrouhleni),
        )
        c.prodej.storno(p.id, h(2_400), ZpusobVraceni.HOTOVE, vratka, Doplnek.Zaokrouhleni).ok()
        assertEquals(
            listOf("Zaokrouhlení|40"),
            c.driver.radky(
                "SELECT nazev, cena_celkem FROM polozka WHERE nazev = 'Zaokrouhlení' AND cena_celkem > 0",
                2,
            ),
        )
        overInvariantRady(c.driver)
    }

    /**
     * Review schémového PR (op 1, bz 2, bz 6): storno přes ProdejService nese číslo prodeje (puvodni_porad_cis), takže
     * jde převést podle N11; po převodu počítá převedené storno do zbytku aplikace (sumaStoren → StornoNelze)
     * i trigger.
     */
    @Test
    fun stornoNeseCisloProdejeAPrevodN11() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        o.hodiny.posun(366L * 86_400)
        val s = c.prodej.storno(p.id, h(600), ZpusobVraceni.HOTOVE).ok()
        assertEquals(
            listOf("${p.id.hodnota}|∅|${p.poradCis}"),
            c.driver.radky(
                "SELECT puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis FROM trzba WHERE id = ${s.id.hodnota}",
                3,
            ),
        )
        val rokProdeje = c.driver.dotazString("SELECT rok FROM cislo_dokladu WHERE porad_cis = '${p.poradCis}'")
        val rokStorna = c.driver.dotazString("SELECT rok FROM cislo_dokladu WHERE porad_cis = '${s.poradCis}'")
        assertEquals(rokProdeje!!.toInt() + 1, rokStorna!!.toInt())
        c.zapis.zapis {
            c.driver.exec(
                "INSERT INTO udalost (cas, typ, detail) " +
                    "VALUES (1, 'ROCNI_MAZANI', 'rok=$rokProdeje;trzba_max=${s.id.hodnota}')",
            )
            c.driver.exec(
                "UPDATE trzba SET puvodni_trzba_id = NULL, duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY' " +
                    "WHERE id = ${s.id.hodnota}",
            )
        }
        assertEquals(
            listOf("∅|PRODEJ_NEDOSTUPNY|${p.poradCis}"),
            c.driver.radky(
                "SELECT puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis FROM trzba WHERE id = ${s.id.hodnota}",
                3,
            ),
        )
        // zbytek prodeje 400: převedené storno se počítá (výsledek StornoNelze, ne výjimka triggeru)
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            c.prodej.storno(p.id, h(401), ZpusobVraceni.HOTOVE),
        )
        c.prodej.storno(p.id, h(400), ZpusobVraceni.HOTOVE).ok()
        overInvariantRady(c.driver)
    }
}
