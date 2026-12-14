package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.rada.KontrolaHodin
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Zápis nového Z – doplněk testera (docs/25 kap. 6.3, 6.6, 0.9; `VolbaZZapisTest` [MERGE 5b]): volná Z a neúplnost
 * znovu v transakci (trezor, vlastní řady, odložené DB z tokenu), rozhodnutí vzniklé po volbě, `RESTART_RADY`,
 * který už neplatí, rok tokenu přes přelom roku v Praze (SEČ), klon `ZNACKA_CHYBI`, `Zmeneno(false)` bez zápisu
 * značky při `CEKA_BLOKUJE`, prodej po volbě v nové řadě s novým `id_pokl`, kontrola hodin volby (jen
 * nepotvrditelné důvody blokují).
 */
class VolbaZZapisDoplnekTest {

    /** Nakonfigurovaná pokladna Z 1 bez rozhodnutí (značka = instalace) – nastavení. */
    private suspend fun Otevirac.nastaveni(priprava: (TestDb) -> Unit = {}): PokladnaCore {
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            priprava(t)
        }
        trezor.znacka = Trezor.Nalezeno(inst)
        val c = prod()
        assertNull(c.rozhodnutiZarizeni.value)
        return c
    }

    /** Volba úplná, mezi volbou a zápisem trezor nedostupný → v transakci neúplná → `VyzadujePotvrzeni`. */
    @Test
    fun neuplnostAzVTransakci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.nastaveni()
        val v = c.volba(null)
        assertTrue(v.uplne, "${v.neuplnost}")
        o.trezor.stavyVysledek = Trezor.Nedostupny(-5)
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1L, c.zDb())
        assertEquals(pred, c.udalosti().filterNot { it.startsWith("TREZOR_NEDOSTUPNY|") })
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, true)))
        assertTrue(c.udalosti().last().contains(";neuplna=1"), c.udalosti().last())
    }

    /** Volné jen Z 2; po volbě ho obsadí trezor (aktuální rok, tvrdě) → `ZVycerpano` až v transakci. */
    @Test
    fun vycerpaniAzVTransakci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.nastaveni()
        val v = c.volba(null, RucniVylouceni((3..9).toSet()))
        assertEquals(listOf(2), v.volnaZ)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 2, 1))
        assertEquals(ZmenaZVysledek.ZVycerpano, c.zvolZ(v, 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1L, c.zDb())
    }

    /**
     * Odložené DB jdou do transakce z tokenu: Z z čitelné odložené DB (řada aktuálního roku) zvolit nejde, i když se
     * vlastní DB a trezor nezměnily (přepočet v transakci by bez tokenu Z pustil).
     */
    @Test
    fun odlozeneZTokenu() = sCore { adresar ->
        val o = Otevirac(adresar)
        odlozCitelnou(adresar, 1_700_000_000) { t ->
            t.pokladna(5)
            t.trzba(porad = t.cislo(z = 5))
        }
        val c = o.nastaveni()
        val v = c.volba(null)
        assertTrue(v.uplne, "${v.neuplnost}")
        assertTrue(v.vyloucena.any { it.z == 5 && it.zdroj == ZdrojZ.ODLOZENA_RADA && it.tvrda }, "${v.vyloucena}")
        assertFalse(5 in v.volnaZ)
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 5, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1L, c.zDb())
        // rok řad odložených DB jde do auditu (kap. 4.3, `rokOdl`)
        assertEquals(ROK, v.token?.rokOdl)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(
            "ZMENA_POKLADNY|zmena;z=1->3;idPokl=BEZE_ZMENY;rokOdl=$ROK;konec=2710000001",
            c.udalosti().last(),
        )
    }

    /**
     * Rozhodnutí vzniklé po volbě bez rozhodnutí (T2a → `RESTART_RADY` při Zaplaceno): starý token (`r = null`)
     * neplatí (`r !==`), nová volba s rozhodnutím ano.
     */
    @Test
    fun rozhodnutiVznikloPoVolbe() = sCore { adresar ->
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(rok = STARSI)
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value)
        val stara = c.volba(null)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(stara, 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(pred, c.udalosti())
        assertEquals("REZERVOVANO", c.stavCisla(porad))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(2L, c.zDb())
    }

    /** `RESTART_RADY`: DB mezi volbou a zápisem dohnala trezor (`posledni` = `vTrezoru`) → `Neaktualni`. */
    @Test
    fun restartUzNeplati() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 5))
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r.duvod)
        val v = c.volba(r)
        val t = TestDb(c.driver, PROD)
        repeat(4) { t.cislo(z = 1) }
        assertEquals(5L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada WHERE rok = $ROK AND zarizeni = 1"))
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(v, 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1L, c.zDb())
        assertEquals(pred, c.udalosti())
    }

    /**
     * Rok tokenu podle pražského času (SEČ): volba 31. 12. 2027 23:30 Praha, zápis 1. 1. 2028 0:30 Praha (UTC ještě
     * 31. 12. 23:30) → `Neaktualni`; nová volba v roce 2028 projde a prodej začne řadu 28<Z>.
     */
    @Test
    fun rokTokenuPresPrelomVPraze() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = SILVESTR_2330
        val c = o.nastaveni()
        assertEquals(2027, PragueTime.rok(SILVESTR_2330))
        assertEquals(2028, PragueTime.rok(NOVY_ROK_0030))
        assertTrue(NOVY_ROK_0030 < UTC_2028, "v UTC je ještě rok 2027")
        val v = c.volba(null)
        o.hodiny.cas = NOVY_ROK_0030
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1L, c.zDb())
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals("2830000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        overInvariantRady(c.driver)
    }

    /**
     * Klon `ZNACKA_CHYBI` (ř. 6): nová instalace, audit `KLON_INSTALACE` se `situace` rozhodnutí (ne z nové
     * instalace), poslední záznam před změnou se stejným časem jako `pokladna.zmeneno`; značka nové instalace.
     */
    @Test
    fun klonZnackaChybi() = sCore { adresar ->
        val stara = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, r.duvod)
        assertEquals(
            ZmenaZVysledek.NeplatneUdaje(listOf("puvodniProdava")),
            c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)),
        )
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(false, false)))
        val nova = c.instalaceDb()
        assertNotEquals(stara, nova)
        assertEquals(PROD to nova, o.trezor.zapisy.last())
        // audit vyřešení, po něm značka spotřebování změny instalace (trigger db_info_instalace_spotreba, Q2 A)
        val posledni = c.driver.radky("SELECT cas, typ, detail FROM udalost ORDER BY id DESC LIMIT 2", 3)
        val zmeneno = c.driver.dotazLong("SELECT zmeneno FROM pokladna WHERE id = 1")
        assertEquals(
            listOf(
                "$zmeneno|KLON_INSTALACE|spotrebovano;instalace",
                "$zmeneno|KLON_INSTALACE|situace=${r.situace};duvod=ZNACKA_CHYBI;volba=NOVE_Z;z=1->2;" +
                    "puvodniProdava=0;idPokl=BEZE_ZMENY;konec=2710000001",
            ),
            posledni,
        )
        assertEquals("2720000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
    }

    /**
     * Kap. 6.3: `ZNACKA_CHYBI` se selhaným zápisem značky → po restartu se otázka položí znovu (nová instalace,
     * jiná situace); druhé vyřešení s vlastním auditem novou instalaci znovu změní (trigger to dovolí).
     */
    @Test
    fun znackaChybiSelhanaZnackaOtazkaZnovu() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        val r1 = assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, r1.duvod)
        assertEquals(ZmenaZVysledek.Zmeneno(false), c.zvolZ(c.volba(r1), 2, ID_POKL, OdpovediVolby(false, false)))
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        val inst1 = c.instalaceDb()
        c.zavri()
        o.trezor.zapisUspeje = true
        val c2 = o.prod()
        val r2 = assertNotNull(c2.rozhodnutiZarizeni.value, "otázka se položí znovu")
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, r2.duvod)
        assertNotEquals(r1.situace, r2.situace)
        val v = c2.volba(r2)
        assertFalse(1 in v.volnaZ || 2 in v.volnaZ, "${v.vyloucena}")
        assertEquals(ZmenaZVysledek.Zmeneno(true), c2.zvolZ(v, 3, ID_POKL, OdpovediVolby(false, false)))
        assertNotEquals(inst1, c2.instalaceDb())
        assertEquals(StavZnacky.ZAPSANA, c2.krok7.znacka)
        assertEquals("2730000001", c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
    }

    /**
     * Odchylka 0.9: výsledek bez zápisu značky (nastavení) = `krok7.znacka ≠ CEKA_BLOKUJE`. Po klonu se selhanou
     * značkou (`CEKA_BLOKUJE`) vrátí změna Z v nastavení `Zmeneno(false)` a značku nezapisuje; prodej stojí do
     * `zkusZapsatZnacku`, pak jde v řadě nového Z.
     */
    @Test
    fun nastaveniPriCekaBlokuje() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        o.trezor.zapisUspeje = false
        assertEquals(ZmenaZVysledek.Zmeneno(false), c.zvolZ(c.volba(), 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        val zapisy = o.trezor.zapisyZnacky
        assertEquals(ZmenaZVysledek.Zmeneno(false), c.zvolZ(c.volba(null), 4, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals(zapisy, o.trezor.zapisyZnacky, "nastavení značku nezapisuje")
        assertEquals(4L, c.zDb())
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA),
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        )
        o.trezor.zapisUspeje = true
        assertTrue(c.zkusZapsatZnacku())
        assertEquals("2740000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
    }

    /**
     * Prodej po změně Z v nastavení: nová řada `RR<Z>NNNNNNN` od 1, tržba s novým `id_pokl` (Data i sloupec), stará
     * řada beze změny; značka se nezapisuje (`Zmeneno(true)` bez zápisu).
     */
    @Test
    fun prodejPoNastaveni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.nastaveni()
        val zapisy = o.trezor.zapisyZnacky
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 3, "MOBIL-NEW1", OdpovediVolby(null, false)))
        assertEquals(zapisy, o.trezor.zapisyZnacky)
        val p = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals("2730000001", p.poradCis)
        assertEquals(
            "MOBIL-NEW1|1",
            c.driver.radky(
                "SELECT id_pokl, instr(data_xml, 'id_pokl=\"MOBIL-NEW1\"') > 0 FROM trzba " +
                    "WHERE porad_cis = '2730000001'",
                2,
            ).single(),
        )
        assertEquals(1L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada WHERE rok = $ROK AND zarizeni = 1"))
        overInvariantRady(c.driver)
    }

    /**
     * Kontrola hodin volby (odchylka 0.9): potvrditelný důvod (`PRED_POSLEDNIM_ZAZNAMEM`) volbu neblokuje – ověří ho
     * první prodej (`NeverohodnyCas` s možností potvrzení).
     */
    @Test
    fun hodinyPotvrditelneNeblokuji() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = 1_800_000_000L - 3_600 // hodinu před poslední tržbou, stejný rok
        val c = o.nastaveni()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(3L, c.zDb())
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, n.duvod)
        assertNotNull(n.potvrzeni)
    }

    /** Nepotvrditelný důvod (čas před časem FS v trezoru) → `NeverohodnyCas(PRED_CASEM_FS)`, nic se nezapíše. */
    @Test
    fun hodinyPredCasemFs() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.casyFs[PROD] = o.hodiny.cas + 3_600
        val c = o.nastaveni()
        val v = c.volba(null)
        val pred = c.udalosti()
        assertEquals(
            ZmenaZVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_CASEM_FS),
            c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, false)),
        )
        assertEquals(1L, c.zDb())
        assertEquals(pred, c.udalosti())
    }

    /** Nepotvrditelný důvod: hodiny před minimálním časem kódu (rok 2026) → `PRED_VERZI_APLIKACE`. */
    @Test
    fun hodinyPredVerziAplikace() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = KontrolaHodin.MIN_CAS_KODU_S - 86_400
        val c = o.nastaveni()
        val v = c.volba(null)
        assertEquals(
            ZmenaZVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE),
            c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, true)),
        )
        assertEquals(1L, c.zDb())
    }

    /**
     * Rok mimo 2026–2099: volba neúplná (`HodinyNeverohodne`, vše tvrdě), bez potvrzení `VyzadujePotvrzeni`,
     * s potvrzením `NeverohodnyCas(ROK_MIMO_ROZSAH)`.
     */
    @Test
    fun hodinyRokMimoRozsah() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = CERVEN_2025
        val c = o.nastaveni()
        val v = c.volba(null)
        assertFalse(v.uplne)
        assertNull(v.navrhZ())
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(
            ZmenaZVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH),
            c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, true)),
        )
        assertEquals(1L, c.zDb())
    }

    private companion object {
        /** 31. 12. 2027 23:30 Praha (SEČ) = 22:30 UTC. */
        const val SILVESTR_2330 = 1_830_292_200L

        /** 1. 1. 2028 0:30 Praha (SEČ) = 31. 12. 2027 23:30 UTC. */
        const val NOVY_ROK_0030 = 1_830_295_800L

        /** 1. 1. 2028 0:00 UTC. */
        const val UTC_2028 = 1_830_297_600L

        /** 15. 6. 2025. */
        const val CERVEN_2025 = 1_749_988_800L
    }
}
