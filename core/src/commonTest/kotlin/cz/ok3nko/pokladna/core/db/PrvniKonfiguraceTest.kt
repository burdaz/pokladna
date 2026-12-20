package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * První konfigurace a úprava pokladny (docs/25 kap. 6.1, 6.2, 6.5, 9; `PrvniKonfiguraceTest`, 15.1 ř. 11, 12,
 * 16): onboarding PRODUKCE bez rozhodnutí (ř. 7/8 nejdřív značka), `NOVA_DB` (ř. 3, 4), `NOVA_DB` se stávajícím Z
 * a podmínky (a)–(c), povinná otázka onboardingu, varování k údajům, změna EIČ s neodeslanými tržbami, PLAYGROUND.
 */
class PrvniKonfiguraceTest {

    /** Onboarding PRODUKCE (ř. 7): audit `prvni;z=-><b>;drivePouzivano=0`, pak první prodej chce potvrdit datum. */
    @Test
    fun onboardingBezRozhodnuti() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        assertNull(c.konfigurace.pokladna().ok())
        val v = c.volba(null)
        val z = v.navrhZ(Random(5))!!
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, z, ONB_NE, emptySet()))
        assertEquals(z.toLong(), c.zDb())
        assertEquals("ZMENA_POKLADNY|prvni;z=->$z;drivePouzivano=0", c.udalosti().last())
        val p = c.konfigurace.pokladna().ok()!!
        assertEquals(
            listOf<Any>(UDAJE.eicPopl, 11, "MOBIL-AB23", z, 2000L),
            listOf(p.eicPopl, p.idJednotky, p.idPokl, p.z, p.mezniDobaMs),
        )
        assertFalse(p.toString().contains(UDAJE.eicPopl), "toString bez EIČ")
        // pokladna už existuje → Nepovoleno (i s čerstvou volbou)
        assertEquals(
            ZmenaZVysledek.Nepovoleno,
            c.konfigurace.zalozPokladnu(c.volba(null), UDAJE, z, ONB_NE, emptySet()),
        )
        // nová produkční DB: první prodej chce potvrzení data (pravidlo 6, P1 A)
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.OVERIT_DATUM, n.duvod)
    }

    /** Ř. 7 se selhaným zápisem značky (`CEKA_BLOKUJE`): první konfigurace nejdřív zapíše značku, bez ní nic. */
    @Test
    fun cekaBlokujeZnackaNapred() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        val v = c.volba(null)
        assertEquals(ZmenaZVysledek.ZnackaNezapsana, c.konfigurace.zalozPokladnu(v, UDAJE, 2, ONB_NE, emptySet()))
        assertNull(c.zDb())
        o.trezor.zapisUspeje = true
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 2, ONB_NE, emptySet()))
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(PROD to c.instalaceDb(), o.trezor.zapisy.last())
        assertEquals(2L, c.zDb())
    }

    /** `NOVA_DB` ř. 4 u nenakonfigurované pokladny: konfigurace v transakci vyřešení, pak značka (docs/24 kap. 14). */
    @Test
    fun novaDbRadek4() = sCore { adresar ->
        val inst = pripravProdukci(adresar)
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(CIZI)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        // bez pokladny nové Z jen přes zalozPokladnu
        assertEquals(ZmenaZVysledek.Nepovoleno, c.zvolZ(v, 3, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 3, ONB_NE, emptySet()))
        assertEquals(
            "ROZHODNUTI_ZARIZENI|situace=${r.situace};duvod=NOVA_DB;volba=NOVE_Z;z=->3;drivePouzivano=0",
            c.udalosti().last(),
        )
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(inst, c.instalaceDb(), "NOVA_DB instalaci nemění")
        assertEquals(PROD to inst, o.trezor.zapisy.last())
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
    }

    /** `NOVA_DB` ř. 3 s nečitelnou odloženou DB: neúplná volba jen s potvrzením obsluhou ([K3 A]). */
    @Test
    fun novaDbRadek3Neuplna() = sCore { adresar ->
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        assertFalse(v.uplne)
        assertNull(v.navrhZ())
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.konfigurace.zalozPokladnu(v, UDAJE, 4, ONB_NE, emptySet()))
        val potvrzeno = OdpovediOnboardingu(false, RucniVylouceni(), potvrzeniNeuplne = true)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 4, potvrzeno, emptySet()))
        assertTrue(c.udalosti().last().endsWith(";z=->4;drivePouzivano=0;neuplna=1"), c.udalosti().last())
    }

    /**
     * Oponent 8, kontrolor N3: `NOVA_DB` u nakonfigurované pokladny s prázdnou evidencí smí potvrdit stávající Z
     * (audit `z=1->1`), (a)–(c) splněny.
     */
    @Test
    fun novaDbStavajiciZ() = sCore { adresar ->
        pripravProdukci(adresar) { it.pokladna(1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(CIZI)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        assertTrue(v.uplne)
        assertTrue(1 in v.volnaZ, "${v.vyloucena}")
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 1, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1L, c.zDb())
        assertEquals(
            "ROZHODNUTI_ZARIZENI|situace=${r.situace};duvod=NOVA_DB;volba=NOVE_Z;z=1->1;idPokl=BEZE_ZMENY",
            c.udalosti().last(),
        )
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
    }

    /** (a) čitelná odložená DB se stejným Z v aktuálním roce → stávající Z není volné (`ZNeniVolne`). */
    @Test
    fun novaDbStavajiciZOdlozenaCitelna() = sCore { adresar ->
        pripravProdukci(adresar) { it.pokladna(1) }
        odlozCitelnou(adresar, 1_700_000_000) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        assertTrue(v.uplne, "${v.neuplnost}")
        assertFalse(1 in v.volnaZ)
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 1, ID_POKL, OdpovediVolby(null, false)))
    }

    /** (c) nečitelná odložená DB → neúplná volba, `DB_POKLADNA` tvrdě: stávající Z se nenabídne ani po potvrzení. */
    @Test
    fun novaDbStavajiciZOdlozenaNecitelna() = sCore { adresar ->
        pripravProdukci(adresar) { it.pokladna(1) }
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        val v = c.volba()
        assertFalse(v.uplne)
        assertFalse(1 in v.volnaZ)
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 1, ID_POKL, OdpovediVolby(null, true)))
    }

    /** (b) evidence přestala být prázdná (v transakci): situace neplatí, stávající Z se nepotvrdí. */
    @Test
    fun novaDbStavajiciZEvidenceNeprazdna() = sCore { adresar ->
        pripravProdukci(adresar) { it.pokladna(1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(CIZI)
        val c = o.prod()
        val v = c.volba()
        assertTrue(1 in v.volnaZ)
        TestDb(c.driver, PROD).rada(ROK, 5)
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(v, 1, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(pred, c.udalosti())
    }

    /** Povinná otázka „dříve používáno“: ano bez údajů = neúplná (potvrzení); s údaji úplná (audit `rucne`). */
    @Test
    fun drivePouzivano() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        val v = c.volba(null)
        val bezUdaju = OdpovediOnboardingu(true, RucniVylouceni())
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.konfigurace.zalozPokladnu(v, UDAJE, 3, bezUdaju, emptySet()))
        val sUdaji = OdpovediOnboardingu(true, RucniVylouceni(setOf(2), "2741234567"))
        // ručně vyloučené Z nejde zvolit ani přes údaje onboardingu (přepočet v transakci)
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.konfigurace.zalozPokladnu(v, UDAJE, 2, sUdaji, emptySet()))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 3, sUdaji, emptySet()))
        assertEquals(
            "ZMENA_POKLADNY|prvni;z=->3;drivePouzivano=1;rucne=2;posledni=2741234567",
            c.udalosti().last(),
        )
    }

    /** Potvrzení neúplné volby u „dříve používáno“ bez údajů: audit `neuplna=1`. */
    @Test
    fun drivePouzivanoBezUdajuPotvrzeno() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val onb = OdpovediOnboardingu(true, RucniVylouceni(), potvrzeniNeuplne = true)
        val v = c.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 6, onb, emptySet()))
        assertEquals("ZMENA_POKLADNY|prvni;z=->6;drivePouzivano=1;neuplna=1", c.udalosti().last())
    }

    /** Cifra `id_jednotky` jen varování s potvrzením; formát a chybný součet EIČ tvrdě (docs/46 kap. 0). */
    @Test
    fun varovaniUdaju() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val v = c.volba(null)
        val spatne = UdajePokladny("CZ00000019", 5, "MOBIL-AB23", 2000)
        assertEquals(
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA)),
            c.konfigurace.zalozPokladnu(v, spatne, 2, ONB_NE, emptySet()),
        )
        assertEquals(
            ZmenaZVysledek.NeplatneUdaje(listOf("eicPopl", "idJednotky", "idPokl", "mezniDobaMs", "z")),
            c.konfigurace.zalozPokladnu(v, UdajePokladny("CZ12", 0, "MOBIL-ř", 1_000), 0, ONB_NE, emptySet()),
        )
        assertNull(c.zDb())
        val vse = setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, spatne, 2, ONB_NE, vse))
    }

    /** Chybný součet EIČ (8 i 10 číslic) odmítnut v PRODUKCI, ani potvrzení všech varování ho neobejde. */
    @Test
    fun chybnySoucetEicProdukce() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val v = c.volba(null)
        for (eic in listOf("CZ00000018", "CZ1234567890")) {
            val u = UDAJE.copy(eicPopl = eic)
            val nepl = ZmenaZVysledek.NeplatneUdaje(listOf("eicPopl"))
            assertEquals(nepl, c.konfigurace.zalozPokladnu(v, u, 2, ONB_NE, emptySet()), eic)
            assertEquals(nepl, c.konfigurace.zalozPokladnu(v, u, 2, ONB_NE, VarovaniUdaju.entries.toSet()), eic)
        }
        assertNull(c.zDb())
    }

    /** PRODUKCE bez volby → `Nepovoleno` (bezpecak N4); PLAYGROUND s volbou → `Nepovoleno`. */
    @Test
    fun volbaPovinnaJenVProdukci() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        assertEquals(ZmenaZVysledek.Nepovoleno, c.konfigurace.zalozPokladnu(null, UDAJE, 2, ONB_NE, emptySet()))
        val a2 = cesta(adresar, "pg")
        platforma.mkdir(a2)
        val pg = Otevirac(a2).ok()
        val v = VolbaZVysledek.Volba(emptyList(), emptyList())
        assertEquals(ZmenaZVysledek.Nepovoleno, pg.konfigurace.zalozPokladnu(v, UDAJE, 0, ONB_NE, emptySet()))
    }

    /** PLAYGROUND (kap. 9): `zalozPokladnu(null, …, z = 0)`, audit `prvni;z=->0`; jiné Z tvrdě neplatné. */
    @Test
    fun playground() = sCore { adresar ->
        val pg = Otevirac(adresar).ok()
        assertEquals(
            ZmenaZVysledek.NeplatneUdaje(listOf("z")),
            pg.konfigurace.zalozPokladnu(null, UDAJE, 1, ONB_NE, emptySet()),
        )
        assertEquals(ZmenaZVysledek.Zmeneno(true), pg.konfigurace.zalozPokladnu(null, UDAJE, 0, ONB_NE, emptySet()))
        assertEquals(0L, pg.zDb())
        assertEquals("ZMENA_POKLADNY|prvni;z=->0", pg.udalosti().last())
        assertEquals(ZmenaZVysledek.Nepovoleno, pg.konfigurace.zalozPokladnu(null, UDAJE, 0, ONB_NE, emptySet()))
        assertEquals("2700000001", pg.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
    }

    /** `JEN_OVERENI` (R22): konfigurace jde, prodej ne. */
    @Test
    fun jenOvereniJenKonfigurace() = sCore { adresar ->
        val jo = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ZmenaZVysledek.Zmeneno(true), jo.konfigurace.zalozPokladnu(null, UDAJE, 0, ONB_NE, emptySet()))
        val zmena = UDAJE.copy(idPokl = "OVERENI-1")
        assertEquals(ZmenaZVysledek.Zmeneno(true), jo.konfigurace.upravPokladnu(zmena, emptySet()))
        assertEquals("OVERENI-1", jo.idPoklDb())
        assertEquals(ProdejVysledek.JenOvereni, jo.prodej.prodejHotove(listOf(pol()), h(4_500)))
    }

    /**
     * Změna EIČ při neodeslaných tržbách se starým EIČ (`CEKA`/`ODMITNUTA`) jen po potvrzení s počtem (kontrolor
     * N2); potvrzená tržba se nepočítá; audit jen názvy polí; Z se nemění.
     */
    @Test
    fun zmenaEicSNeodeslanymi() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni { t ->
            t.trzba()
            t.potvrd(t.trzba())
        }
        val nove = UdajePokladny("CZ00000027", 1, ID_POKL, 2000)
        assertEquals(
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY), neodeslanych = 1),
            c.konfigurace.upravPokladnu(nove, emptySet()),
        )
        assertEquals(EIC, c.konfigurace.pokladna().ok()!!.eicPopl)
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.konfigurace.upravPokladnu(nove, setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY)),
        )
        assertEquals("CZ00000027", c.konfigurace.pokladna().ok()!!.eicPopl)
        assertEquals("ZMENA_POKLADNY|pole=eic_popl", c.udalosti().last())
        assertEquals(0L, c.zDb())
    }

    /** `upravPokladnu`: bez Z, bez změny nic nezapíše; víc polí v auditu; nenakonfigurovaná → `Nepovoleno`. */
    @Test
    fun upravaPokladny() = sCore { adresar ->
        val o = Otevirac(adresar)
        val pg = o.ok()
        assertEquals(ZmenaZVysledek.Nepovoleno, pg.konfigurace.upravPokladnu(UDAJE, emptySet()))
        pg.konfigurace.zalozPokladnu(null, UDAJE, 0, ONB_NE, emptySet())
        val pred = pg.udalosti()
        assertEquals(ZmenaZVysledek.Zmeneno(true), pg.konfigurace.upravPokladnu(UDAJE, emptySet()))
        assertEquals(pred, pg.udalosti(), "bez změny se nic nezapíše")
        val zmena = UDAJE.copy(idPokl = "MOBIL-XY45", mezniDobaMs = 5_000, idJednotky = 21)
        assertEquals(ZmenaZVysledek.Zmeneno(true), pg.konfigurace.upravPokladnu(zmena, emptySet()))
        assertEquals("ZMENA_POKLADNY|pole=id_jednotky,id_pokl,mezni_doba_ms", pg.udalosti().last())
        assertEquals(
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA)),
            pg.konfigurace.upravPokladnu(zmena.copy(idJednotky = 25), emptySet()),
        )
        assertEquals(
            ZmenaZVysledek.NeplatneUdaje(listOf("mezniDobaMs")),
            pg.konfigurace.upravPokladnu(zmena.copy(mezniDobaMs = 1_999), emptySet()),
        )
        assertEquals(0L, pg.zDb())
    }

    /** Review 5b (kontrolor M4): po dvou změnách EIČ za sebou se počítají neodeslané tržby se všemi jinými EIČ. */
    @Test
    fun dveZmenyEic() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni { it.trzba() }
        val potvrzeni = setOf(VarovaniUdaju.EIC_NEODESLANE_TRZBY)
        val prvni = UdajePokladny("CZ00000027", 1, ID_POKL, 2000)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(prvni, potvrzeni))
        val druha = prvni.copy(eicPopl = "CZ00000035")
        assertEquals(
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(potvrzeni, neodeslanych = 1),
            c.konfigurace.upravPokladnu(druha, emptySet()),
        )
        // návrat na EIČ neodeslané tržby: nic k varování
        val zpet = prvni.copy(eicPopl = EIC)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(zpet, emptySet()))
    }

    /**
     * Review 5b (oponent R2): volba bez rozhodnutí, když rozhodnutí mezitím vzniklo → `Neaktualni` dřív, než se
     * zkusí zapsat čekající značka.
     */
    @Test
    fun rozhodnutiPredZnackouNapred() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        val v = c.volba(null)
        withContext(c.zapis.dispatcher) {
            c.vystavRestartRady(RozdilRady(ROK, 1, null, 3))
        }
        assertTrue(c.rozhodnutiZarizeni.value != null)
        val zapisy = o.trezor.zapisyZnacky
        assertEquals(ZmenaZVysledek.Neaktualni, c.konfigurace.zalozPokladnu(v, UDAJE, 2, ONB_NE, emptySet()))
        assertEquals(zapisy, o.trezor.zapisyZnacky)
    }

    private companion object {
        const val CIZI = "cizi-znacka"
        val UDAJE = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
        val ONB_NE = OdpovediOnboardingu(false, RucniVylouceni())
    }
}
