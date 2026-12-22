package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.export.parsujCsv
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.PoVznikuTrzby
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.core.zaloha.NahledObnovy
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.core.zaloha.nactiDoNovehoTelefonu
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Kombinovaná platba: QR nepřišla a převzatá hotovost se zaeviduje (docs/50 kap. 2, 6). */
class QrProdejHotoveTest {

    private fun PokladnaCore.evidence(): List<List<String>> = listOf(
        driver.radky("SELECT porad_cis, stav, coalesce(duvod_propadnuti, '-') FROM cislo_dokladu ORDER BY rowid", 3),
        driver.radky("SELECT porad_cis, castka_qr, celkem FROM rezervace_qr ORDER BY porad_cis", 3),
        driver.radky("SELECT porad_cis, poradi, nazev FROM rezervace_polozka ORDER BY porad_cis, poradi", 3),
        driver.radky("SELECT porad_cis, celk_trzba FROM trzba ORDER BY id", 2),
    )

    private fun PokladnaCore.trzbaSloupce(id: TrzbaId) = driver.radky(
        "SELECT typ, celk_trzba, castka_hotove, castka_qr, dat_trzby FROM trzba WHERE id = ${id.hodnota}",
        5,
    )

    /** Nákup 250 Kč (spropitné 10 Kč v hotové části), hotově 100 Kč, QR 150 Kč. */
    private suspend fun PokladnaCore.rezervujKombinaci() = prodej.rezervujQr(
        listOf(pol(cena = 24_000)),
        h(25_000),
        h(10_000),
        Doplnek.Spropitne(h(1_000)),
    ).ok()

    @Test
    fun zruseniSProdejemHotovosti() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val vzniklo = mutableListOf<TrzbaId>()
        c.poVznikuTrzby = PoVznikuTrzby { vzniklo += it }
        val r = c.rezervujKombinaci()
        o.hodiny.posun(90)
        val t = c.prodej.zrusQrProdejHotove(r.poradCis).ok()
        assertEquals("2700000002", t.poradCis)
        assertEquals(10_000L, t.celkem.hodnota)
        assertEquals(o.hodiny.cas, t.datTrzby)
        assertEquals(listOf(t.id), vzniklo, "háček prvního pokusu")
        assertEquals(listOf("PRODEJ|10000|10000|0|${o.hodiny.cas}"), c.trzbaSloupce(t.id))
        assertEquals(
            listOf("${r.poradCis}|PROPADLO|ZRUSENO", "${t.poradCis}|POUZITO|-"),
            c.driver.radky("SELECT porad_cis, stav, coalesce(duvod_propadnuti, '-') FROM cislo_dokladu", 3),
        )
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM polozka"), "tržba je bez položek")
        assertNull(c.prodej.otevrenaRezervace().ok())
        val u = c.udalosti()
        assertTrue(u.contains("CISLO_PROPADLO|porad=${r.poradCis};duvod=ZRUSENO"), "$u")
        assertEquals("OPRAVA_PLATBY|hotovost;zaevidovano=${t.poradCis};puvodni=${r.poradCis}", u.last())
        val p = c.konfigurace.pokladna().ok()!!
        assertEquals(
            DataTrzby.sestav(p, t.poradCis, t.datTrzby, 10_000),
            c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = ${t.id.hodnota}"),
        )
        // propadlá QR se nehlásí jako zaevidovaná
        val propadle = c.prodej.propadlaCisla(0, Long.MAX_VALUE).ok().single()
        assertNull(propadle.zaevidovanoJako)
        // podruhé už rezervace není
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zrusQrProdejHotove(r.poradCis))
        overInvariantRady(c.driver)
    }

    /** Po restartu aplikace jako [PokladnaCore.prodej] `zrusQr`: důvod `NEDOKONCENO`. */
    @Test
    fun poRestartuAplikaceJeNedokonceno() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.rezervujKombinaci()
        c.zavri()
        o.hodiny.posun(3_600)
        val c2 = o.ok()
        val t = c2.prodej.zrusQrProdejHotove(r.poradCis).ok()
        assertEquals(10_000L, t.celkem.hodnota)
        assertEquals("PROPADLO/NEDOKONCENO", c2.stavCisla(r.poradCis))
        overInvariantRady(c2.driver)
    }

    @Test
    fun odmitnutiBezeZmeny() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val cista = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        val pred = c.evidence()
        val udalosti = c.udalosti()
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastHotoveNeplatna),
            c.prodej.zrusQrProdejHotove(cista.poradCis),
        )
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zrusQrProdejHotove("2700000099"))
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zrusQrProdejHotove("x"))
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.odmitniPropadlouQrProdejHotove(cista.poradCis))
        assertEquals(pred, c.evidence())
        assertEquals(udalosti, c.udalosti())
        // nevěrohodný čas: čísla, rezervace a tržby beze změny (audit přibýt může)
        o.hodiny.cas -= 400L * 86_400
        assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.zrusQrProdejHotove(cista.poradCis))
        assertEquals(pred, c.evidence())
    }

    @Test
    fun chybaUprostredTransakceVseVrati() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.rezervujKombinaci()
        c.driver.execute(
            null,
            "CREATE TRIGGER test_pad BEFORE INSERT ON udalost WHEN new.typ = 'OPRAVA_PLATBY' " +
                "BEGIN SELECT RAISE(ABORT, 'pad'); END",
            0,
        )
        val pred = c.evidence()
        val udalosti = c.udalosti()
        assertIs<ProdejVysledek.Chyba>(c.prodej.zrusQrProdejHotove(r.poradCis))
        assertEquals(pred, c.evidence(), "úplný rollback")
        assertEquals(udalosti, c.udalosti())
        assertEquals(1L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"))
        c.driver.execute(null, "DROP TRIGGER test_pad", 0)
    }

    /** Pozdní QR po zaevidování hotovosti: nová QR tržba jen na QR část → součet = přijaté peníze. */
    @Test
    fun pozdniQrJenNaQrCast() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.rezervujKombinaci()
        c.prodej.zrusQrProdejHotove(r.poradCis).ok()
        val nova = c.prodej.rezervujQr(emptyList(), r.castkaQr).ok()
        c.prodej.zaplacenoQr(nova.poradCis, r.castkaQr, h(0)).ok()
        assertEquals(r.celkem.hodnota, c.driver.dotazLong("SELECT sum(celk_trzba) FROM trzba"))
        overInvariantRady(c.driver)
    }

    /** Uzávěrka, export, záloha a obnova nad DB s novým auditem; propadlé číslo zůstává nezaevidované. */
    @Test
    fun uzaverkaExportZalohaAObnova() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.rezervujKombinaci()
        val t = c.prodej.zrusQrProdejHotove(r.poradCis).ok()
        val navrh = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(c.uzaverky.navrh(0.seconds)).hodnota
        assertEquals(10_000L, navrh.souhrn.ocekavanaHotovost(h(0))?.hodnota)
        val cil = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisObdobi(0, o.hodiny.cas + 1, cil))
        val cisla = parsujCsv(cil.bajty).typ("CISLO")
        assertEquals(listOf(r.poradCis, t.poradCis), cisla.map { it["porad_cis"] })
        assertEquals(listOf(null, null), cisla.map { it["qr_puvodni_porad"]?.ifEmpty { null } })
        val zaloha = c.vytvorNeboNull() ?: return@sCore
        c.zavri()
        val (nacteni, novy) = nactiDoNovehoTelefonu(zaloha.bajty, cas = o.hodiny.cas)
        try {
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(nacteni, "záloha projde validací")
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Celek s haléři: doplatek hotově se zaokrouhlením 250,50 → 251. */
    @Test
    fun doplacenoHotoveSeZaokrouhlenim() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol(cena = 25_050)), h(25_050), h(10_000)).ok()
        c.prodej.zrusQr(r.poradCis).ok()
        val t = c.prodej.prodejHotove(listOf(pol(cena = 25_050)), h(25_100), Doplnek.Zaokrouhleni).ok()
        assertEquals(25_100L, t.celkem.hodnota)
        overInvariantRady(c.driver)
    }

    /** Přelom roku: rezervace v 2026, nové číslo nese rok potvrzení. */
    @Test
    fun prelomRoku() = sCore { adresar ->
        val o = Otevirac(adresar)
        var porad = ""
        val c = o.prodejni { t -> porad = t.rezervace(castkaQr = 6_000, celkem = 10_000, rok = STARSI) }
        val t = c.prodej.zrusQrProdejHotove(porad).ok()
        assertTrue(porad.startsWith("26"), porad)
        assertEquals("2700000001", t.poradCis)
        assertEquals(4_000L, t.celkem.hodnota)
        overInvariantRady(c.driver)
    }

    /** PRODUKCE: stav řady v trezoru a háček; nové číslo pod restartem řady → `RestartRady` bez stisku. */
    @Test
    fun produkceTrezorARestartRady() = sCore { adresar ->
        val o = Otevirac(adresar)
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            porad = t.rezervace(castkaQr = 6_000, celkem = 10_000)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.casyFs[PROD] = o.hodiny.cas - 60
        val c = o.prod()
        val t = c.prodej.zrusQrProdejHotove(porad).ok()
        realne { c.stavRady.dokonci() } // zápis do trezoru běží po commitu asynchronně
        assertEquals(listOf(StavRady(ROK, 1, 3)), o.trezor.stavy[PROD].orEmpty().toList())
        assertEquals("2710000003", t.poradCis)
        // druhá rezervace; trezor zná vyšší pořadí → restart řady zjištěný až touto operací
        val r = c.prodej.rezervujQr(listOf(pol(cena = 10_000)), h(10_000), h(4_000)).ok()
        c.stavRady.poCommitu(StavRady(ROK, 1, 99))
        val pred = c.evidence()
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zrusQrProdejHotove(r.poradCis))
        assertEquals(pred, c.evidence())
        assertTrue(c.udalosti().last().startsWith("RESTART_RADY|zjisteno"), c.udalosti().last())
        assertEquals(0, c.udalosti().count { it.startsWith("QR_PO_RESTARTU") }, "stisk se nezapíše")
        // rozhodnutí čeká: nic se nezapíše
        val udalosti = c.udalosti()
        assertIs<ProdejVysledek.ZarizeniNeovereno>(c.prodej.zrusQrProdejHotove(r.poradCis))
        assertEquals(udalosti, c.udalosti())
    }

    /**
     * Restart řady → Zaplaceno „Ne“ (core zapsal stisk) → volba Z → karta → prodej hotovosti = právě jedna tržba;
     * podruhé `UzVyrizeno`. Zrušení s hotovostí při zapsaném stisku nejde.
     */
    @Test
    fun propadlaPoRestartu() = sCore { adresar ->
        val o = Otevirac(adresar)
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(castkaQr = 6_000, celkem = 10_000, polozek = 2, rok = STARSI)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(4_000)))
        assertEquals(ProdejVysledek.ZaplacenoPredRestartem, c.prodej.zrusQr(porad))
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, "MOBIL-AB23", OdpovediVolby(null, false)))
        o.hodiny.posun(600)
        val t = c.prodej.odmitniPropadlouQrProdejHotove(porad).ok()
        assertEquals(o.hodiny.cas, t.datTrzby, "čas potvrzení, ne stisku")
        assertEquals(4_000L, t.celkem.hodnota)
        assertEquals(listOf("PRODEJ|4000|4000|0|${o.hodiny.cas}"), c.trzbaSloupce(t.id))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        val u = c.udalosti()
        assertTrue(u.contains("QR_PO_RESTARTU|odmitnuto;puvodni=$porad"), "$u")
        assertEquals("OPRAVA_PLATBY|hotovost;zaevidovano=${t.poradCis};puvodni=$porad", u.last())
        assertEquals(ProdejVysledek.UzVyrizeno(null), c.prodej.odmitniPropadlouQrProdejHotove(porad))
        assertEquals(ProdejVysledek.UzVyrizeno(null), c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)))
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        overInvariantRady(c.driver)
    }
}
