package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * První konfigurace a úprava pokladny – doplněk testera (docs/25 kap. 6.2, 6.5, 0.9; `PrvniKonfiguraceTest`):
 * `NEZJISTENO` → `ZnackaNezapsana`, Z mimo 1–9 v PRODUKCI, sloučení ručního vyloučení z volby a onboardingu,
 * generace po konfiguraci, `NOVA_DB` neplatná v transakci a se selhanou značkou, EIČ end-to-end (FS vzory, RČ,
 * výjimka 1954–1985), změna EIČ s `CEKA`/`ODMITNUTA` a souběžnými varováními, varování jen změněných polí,
 * první prodej po onboardingu.
 */
class PrvniKonfiguraceDoplnekTest {

    /** Odchylka 0.9: PRODUKCE bez rozhodnutí se stavem značky `NEZJISTENO` (trezor nečitelný) → `ZnackaNezapsana`. */
    @Test
    fun nezjistenoZnackaNezapsana() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.NEZJISTENO, c.krok7.znacka)
        val v = c.volba(null)
        val zapisy = o.trezor.zapisyZnacky
        assertEquals(ZmenaZVysledek.ZnackaNezapsana, c.konfigurace.zalozPokladnu(v, UDAJE, 2, ONB_NE, emptySet()))
        assertNull(c.zDb())
        assertNull(c.konfigurace.pokladna().ok())
        assertEquals(zapisy, o.trezor.zapisyZnacky, "při NEZJISTENO se značka nezapisuje")
    }

    /** PRODUKCE: Z mimo 1–9 → `NeplatneUdaje(["z"])` (odchylka 0.9), nic se nezapíše. */
    @Test
    fun zMimoRozsahVProdukci() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val v = c.volba(null)
        for (z in listOf(0, 10, -1)) {
            assertEquals(
                ZmenaZVysledek.NeplatneUdaje(listOf("z")),
                c.konfigurace.zalozPokladnu(v, UDAJE, z, ONB_NE, emptySet()),
                "z=$z",
            )
        }
        assertNull(c.zDb())
    }

    /**
     * Odchylka 0.9: ruční vyloučení z volby i z onboardingu se sloučí (audit `rucne=` i `posledni=` se dvěma čísly);
     * Z jen z onboardingu zvolit nejde (přepočet v transakci); další volba obojí čte zpět z auditu.
     */
    @Test
    fun rucneZVolbyIOnboardingu() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val v = c.volba(null, RucniVylouceni(setOf(2), "2741234567"))
        assertTrue(3 in v.volnaZ)
        val onb = OdpovediOnboardingu(true, RucniVylouceni(setOf(3), "2751234567"))
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.konfigurace.zalozPokladnu(v, UDAJE, 3, onb, emptySet()))
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.konfigurace.zalozPokladnu(v, UDAJE, 5, onb, emptySet()))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 6, onb, emptySet()))
        assertEquals(
            "ZMENA_POKLADNY|prvni;z=->6;drivePouzivano=1;rucne=2,3;posledni=2741234567,2751234567",
            c.udalosti().last(),
        )
        val dalsi = c.volba(null)
        assertEquals(
            setOf(2, 3, 4, 5),
            dalsi.vyloucena.filter { it.zdroj == ZdrojZ.OBSLUHA && it.tvrda }.map { it.z }.toSet(),
        )
        assertEquals(listOf(1, 7, 8, 9), dalsi.volnaZ)
    }

    /** Po první konfiguraci se zvýší generace: volba načtená před ní pro `zvolZ` neplatí. */
    @Test
    fun generacePoKonfiguraci() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val v1 = c.volba(null)
        val v2 = c.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v1, UDAJE, 2, ONB_NE, emptySet()))
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(v2, 3, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals(2L, c.zDb())
    }

    /** `NOVA_DB`: značka se mezi volbou a zápisem změnila na vlastní (situace zmizela) → `Neaktualni`. */
    @Test
    fun novaDbNeplatiVTransakci() = sCore { adresar ->
        val inst = pripravProdukci(adresar)
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.Neaktualni, c.konfigurace.zalozPokladnu(v, UDAJE, 3, ONB_NE, emptySet()))
        assertNull(c.zDb())
        assertEquals(pred, c.udalosti())
    }

    /**
     * `NOVA_DB` se selhaným zápisem značky po commitu: `Zmeneno(false)`, `CEKA_BLOKUJE`, prodej stojí
     * (`ZNACKA_NEZAPSANA`); po úspěšném `zkusZapsatZnacku` značka zapsaná.
     */
    @Test
    fun novaDbSelhanaZnacka() = sCore { adresar ->
        val inst = pripravProdukci(adresar)
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        o.trezor.zapisUspeje = false
        assertEquals(
            ZmenaZVysledek.Zmeneno(false),
            c.konfigurace.zalozPokladnu(c.volba(r), UDAJE, 3, ONB_NE, emptySet()),
        )
        assertEquals(3L, c.zDb())
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA),
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        )
        o.trezor.zapisUspeje = true
        assertTrue(c.zkusZapsatZnacku())
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(PROD to inst, o.trezor.zapisy.last())
    }

    /** Klon (pokladna existuje): první konfigurace s volbou klonu → `Neaktualni` (rozhodnutí jen `NOVA_DB`). */
    @Test
    fun zalozeniSKlonem() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c.rozhodnutiZarizeni.value?.duvod)
        assertEquals(ZmenaZVysledek.Neaktualni, c.konfigurace.zalozPokladnu(c.volba(), UDAJE, 3, ONB_NE, emptySet()))
        assertEquals(1L, c.zDb())
    }

    /**
     * Kontrolor 3: EIČ `CZ683555118` (9 číslic, RČ před 1954), `CZ8551015704` (RČ dělitelné 11), `CZ00000019`
     * (IČO) a výjimka RČ 1954–1985 (`CZ5401010110`) projdou; chybný součet je chyba pole `eicPopl` (docs/46 kap. 0),
     * potvrzení varování ji neobejde. Ověřeno end-to-end přes `zalozPokladnu` i `upravPokladnu`.
     */
    @Test
    fun eicKontrolniSoucet() = sCore { adresar ->
        val pg = Otevirac(adresar).ok()
        val nepl = ZmenaZVysledek.NeplatneUdaje(listOf("eicPopl"))
        for (eic in listOf("CZ25596642", "CZ8551015705", "CZ5401010111", "CZ00000018", "CZ1234567890")) {
            val u = UDAJE.copy(eicPopl = eic)
            assertEquals(nepl, pg.konfigurace.zalozPokladnu(null, u, 0, ONB_NE, emptySet()), eic)
            assertEquals(nepl, pg.konfigurace.zalozPokladnu(null, u, 0, ONB_NE, VarovaniUdaju.entries.toSet()), eic)
        }
        assertNull(pg.zDb())
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            pg.konfigurace.zalozPokladnu(null, UDAJE.copy(eicPopl = "CZ683555118"), 0, ONB_NE, emptySet()),
        )
        for (eic in listOf("CZ8551015704", "CZ00000019", "CZ5401010110", "CZ683555118")) {
            val u = UDAJE.copy(eicPopl = eic)
            assertEquals(ZmenaZVysledek.Zmeneno(true), pg.konfigurace.upravPokladnu(u, emptySet()))
            assertEquals(eic, pg.konfigurace.pokladna().ok()!!.eicPopl)
        }
        for (eic in listOf("CZ5401010111", "CZ00000018")) {
            val spatne = UDAJE.copy(eicPopl = eic)
            assertEquals(nepl, pg.konfigurace.upravPokladnu(spatne, emptySet()), eic)
            assertEquals(nepl, pg.konfigurace.upravPokladnu(spatne, VarovaniUdaju.entries.toSet()), eic)
        }
        assertEquals("CZ683555118", pg.konfigurace.pokladna().ok()!!.eicPopl)
        assertTrue(pg.udalosti().none { it.contains("CZ") }, "audit bez EIČ: ${pg.udalosti()}")
    }

    /**
     * Kontrolor N2: `CEKA` i `ODMITNUTA` se starým EIČ se počítají, `POTVRZENA` ne; `VyzadujePotvrzeniUdaju` nese
     * všechna nepotvrzená varování najednou (odchylka 0.9), počet jen dokud `EIC_NEODESLANE_TRZBY` nepotvrzeno; po
     * změně se počítají jen tržby s aktuálním (starým) EIČ.
     */
    @Test
    fun zmenaEicOdmitnutaAVarovaniNajednou() = sCore { adresar ->
        var odmitnuta = 0L
        val c = Otevirac(adresar).prodejni { t ->
            t.trzba()
            odmitnuta = t.trzba()
            t.potvrd(t.trzba())
        }
        c.zapis.zapis {
            c.driver.odmitniTrzbu(odmitnuta)
        }
        val nove = UdajePokladny("CZ25596641", 15, ID_POKL, 2000)
        val vse = setOf(
            VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA,
            VarovaniUdaju.EIC_NEODESLANE_TRZBY,
        )
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeniUdaju(vse, 2), c.konfigurace.upravPokladnu(nove, emptySet()))
        assertEquals(
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(
                setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA),
                0,
            ),
            c.konfigurace.upravPokladnu(nove, setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY)),
        )
        assertEquals(
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY), 2),
            c.konfigurace.upravPokladnu(nove, vse - VarovaniUdaju.EIC_NEODESLANE_TRZBY),
        )
        assertEquals(EIC, c.konfigurace.pokladna().ok()!!.eicPopl)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(nove, vse))
        assertEquals("ZMENA_POKLADNY|pole=eic_popl,id_jednotky", c.udalosti().last())
        // zpět na původní EIČ: tržby se starým EIČ teď nejsou (mají CZ00000019) → jen bez varování o tržbách
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(nove.copy(eicPopl = EIC), emptySet()))
        assertEquals(EIC, c.konfigurace.pokladna().ok()!!.eicPopl)
    }

    /**
     * Odchylka 0.9: varování jen pro změněná pole – potvrzená `id_jednotky` a už uložený EIČ s chybným součtem
     * (starší pokladna, docs/46 kap. 0) úpravu jiného pole nebrzdí; změna jiného EIČ s chybným součtem ano.
     */
    @Test
    fun varovaniJenZmenenychPoli() = sCore { adresar ->
        val pg = Otevirac(adresar).ok()
        val spatne = UdajePokladny("CZ00000018", 15, "MOBIL-AB23", 2000)
        val obe = setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA)
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            pg.konfigurace.zalozPokladnu(null, spatne.copy(eicPopl = "CZ00000019"), 0, ONB_NE, obe),
        )
        // starší pokladna s uloženým EIČ s chybným součtem (jen test, jiná cesta k tomu dnes není)
        pg.zapis.zapis { pg.driver.exec("UPDATE pokladna SET eic_popl = 'CZ00000018'") }
        assertEquals("CZ00000018", pg.konfigurace.pokladna().ok()!!.eicPopl)
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            pg.konfigurace.upravPokladnu(spatne.copy(idPokl = "MOBIL-CD67", mezniDobaMs = 4_000), emptySet()),
        )
        assertEquals("ZMENA_POKLADNY|pole=id_pokl,mezni_doba_ms", pg.udalosti().last())
        assertEquals(
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA)),
            pg.konfigurace.upravPokladnu(
                spatne.copy(idPokl = "MOBIL-CD67", mezniDobaMs = 4_000, idJednotky = 16),
                emptySet(),
            ),
        )
    }

    /** Onboarding PRODUKCE s časem FS: první prodej hned v řadě zvoleného Z s údaji z konfigurace. */
    @Test
    fun prvniProdejPoOnboardingu() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.casyFs[PROD] = o.hodiny.cas - 60
        val c = o.prod()
        val v = c.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 7, ONB_NE, emptySet()))
        val p = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals("2770000001", p.poradCis)
        assertEquals(
            "MOBIL-AB23|11|${UDAJE.eicPopl}",
            c.driver.radky("SELECT id_pokl, id_jednotky, eic_popl FROM trzba WHERE porad_cis = '${p.poradCis}'", 3)
                .single(),
        )
        overInvariantRady(c.driver)
    }

    private companion object {
        val UDAJE = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
        val ONB_NE = OdpovediOnboardingu(false, RucniVylouceni())
    }
}
