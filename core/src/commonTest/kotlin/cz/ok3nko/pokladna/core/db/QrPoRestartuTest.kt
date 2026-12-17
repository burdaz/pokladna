package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.TEXTY
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * QR zaplacená před restartem řady (docs/25 kap. 5.4, 0.9; rozhodnutí autora 14. 12. 2026, Q1, Q3–Q5 A; review 5b
 * bezpecak 1, oponent R3, kontrolor M3): záznam stisku Zaplaceno, propadnutí po restartu, zaevidování pod novým číslem
 * (`dat_trzby` = stisk) nebo odmítnutí, jen jednou, trvalé upozornění, trigger `qr_po_restartu`.
 */
class QrPoRestartuTest {

    private fun PokladnaCore.upozorneniPropadle() =
        upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.PropadlaQrPoRestartu>()

    /**
     * Rezervace 2026 (Z 1), trezor (2026, 1) = 3, prodej v 2027: Zaplaceno → `RestartRady` (záznam stisku), volba Z 2
     * → rezervace propadne po restartu, položky zůstanou. Vrací instanci, propadlé číslo a čas stisku.
     */
    private suspend fun Otevirac.restartSRezervaci(
        castkaQr: Long = 10_000,
        celkem: Long = castkaQr,
        sPredvolbou: Boolean = false,
    ): Triple<PokladnaCore, String, Long> {
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.certifikat(ALIAS_PROD, aktivni = true)
            val predvolba = if (sPredvolbou) t.predvolba() else null
            porad = t.rezervace(castkaQr, celkem, polozek = 2, rok = STARSI, predvolbaId = predvolba)
        }
        trezor.znacka = Trezor.Nalezeno(inst)
        trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = prod()
        hodiny.posun(600)
        val stisk = hodiny.cas
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(celkem), h(celkem - castkaQr)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        assertEquals(emptyList(), c.upozorneniPropadle(), "před volbou Z číslo ještě nepropadlo")
        hodiny.posun(600)
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals("PROPADLO/NEDOKONCENO", c.stavCisla(porad))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka WHERE porad_cis = '$porad'"))
        return Triple(c, porad, stisk)
    }

    /** Q1, Q3: zaevidování pod novým číslem s časem stisku, Data bajtově, invariant, jen jednou. */
    @Test
    fun zaevidovaniPodNovymCislem() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad, stisk) = o.restartSRezervaci(castkaQr = 6_000, celkem = 10_000)
        val pridelenPuvodni = c.driver.dotazLong("SELECT pridelen FROM cislo_dokladu WHERE porad_cis = '$porad'")!!
        assertEquals(
            listOf(UpozorneniPriOtevreni.PropadlaQrPoRestartu(porad, pridelenPuvodni, 6_000, 10_000)),
            c.upozorneniPropadle(),
        )
        val pred = c.udalosti()
        assertEquals(ProdejVysledek.NesouladCastky, c.prodej.zaevidujPropadlouQr(porad, h(9_000), h(3_000)))
        assertEquals(ProdejVysledek.NesouladCastky, c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(3_000)))
        assertEquals(pred, c.udalosti(), "odmítnutí nic nezapíše")
        o.hodiny.posun(7_200)
        val ted = o.hodiny.cas
        val t = c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)).ok()
        assertEquals("2720000001", t.poradCis)
        assertEquals(stisk, t.datTrzby, "dat_trzby = čas stisku Zaplaceno (Q3 A)")
        // REQ 6: celkem = celá tržba (hotově + QR), shodně v posledniTrzba()
        assertEquals(h(10_000), t.celkem)
        assertEquals(TypTrzby.PRODEJ, t.typ)
        val posledni = c.prodej.posledniTrzba().ok()!!
        assertEquals(listOf(t.id, t.celkem, t.typ), listOf(posledni.id, posledni.celkem, posledni.typ))
        assertTrue(t.varovani.none { it is VarovaniProdeje.DokoncenoPozde }, "stisk krátce po přidělení: ${t.varovani}")
        assertEquals(
            listOf("PRODEJ|CEKA|10000|4000|6000|MOBIL-AB23|$stisk"),
            c.driver.radky(
                "SELECT typ, stav_eet, celk_trzba, castka_hotove, castka_qr, id_pokl, dat_trzby FROM trzba " +
                    "WHERE id = ${t.id.hodnota}",
                7,
            ),
        )
        assertEquals(
            listOf("QR|POUZITO|$ted|$stisk|6000|10000"),
            c.driver.radky(
                "SELECT c.ucel, c.stav, c.pridelen, c.uzavren, r.castka_qr, r.celkem FROM cislo_dokladu c " +
                    "JOIN rezervace_qr r ON r.porad_cis = c.porad_cis WHERE c.porad_cis = '${t.poradCis}'",
                6,
            ),
        )
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM polozka WHERE trzba_id = ${t.id.hodnota}"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        assertEquals("QR_PO_RESTARTU|porad=${t.poradCis};puvodni=$porad", c.udalosti().last())
        val p = c.konfigurace.pokladna().ok()!!
        assertEquals(
            DataTrzby.sestav(p, t.poradCis, stisk, 10_000),
            c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = ${t.id.hodnota}"),
        )
        overInvariantRady(c.driver)
        assertEquals(emptyList(), c.upozorneniPropadle())
        // jen jednou (aplikace i trigger), odmítnutí po zaevidování také ne
        assertEquals(
            ProdejVysledek.UzVyrizeno(t.poradCis),
            c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)),
        )
        assertEquals(ProdejVysledek.UzVyrizeno(t.poradCis), c.prodej.odmitniPropadlouQr(porad))
        TestDb(c.driver, PROD).odmitneSql(
            NEPLATNY,
            "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'QR_PO_RESTARTU', 'porad=${t.poradCis};puvodni=$porad')",
            "udalost",
        )
        // dat_trzby v minulosti neposune kontrolu hodin ani nezablokuje další prodej
        assertEquals("2720000002", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        val propadle = c.prodej.propadlaCisla(0, Long.MAX_VALUE).ok().single { it.poradCis == porad }
        assertTrue(propadle.poRestartu)
        assertEquals(t.poradCis, propadle.zaevidovanoJako)
        overInvariantRady(c.driver)
    }

    /**
     * Celá cesta přes skutečné služby (review PR B): `predvolba_id` z rezervace přejde do tržby pod novým číslem,
     * účtenka (originál a kopie) nese nové číslo dokladu a VS platby = propadlé číslo.
     */
    @Test
    fun uctenkaPoRestartuNesePredvolbuNoveCisloAVsPlatby() = sCore { adresar ->
        val (c, porad, _) = Otevirac(adresar).restartSRezervaci(castkaQr = 6_000, celkem = 10_000, sPredvolbou = true)
        val ulozProdejce = c.db.konfiguraceQueries::ulozitProdejce
        ulozProdejce("Včelařství Novák", "12345678", "Medová 1", null, null, null, null, null, 1)
        val t = c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)).ok()
        assertEquals("2720000001", t.poradCis)
        val sql = "SELECT poradi, predvolba_id FROM polozka WHERE trzba_id = ${t.id.hodnota} ORDER BY poradi"
        assertEquals(listOf("1|1", "2|1"), c.driver.radky(sql, 2))
        val original = c.uctenky.vydej(t.id, KanalUctenky.PDF, null, TEXTY)
        val o = assertIs<VysledekUctenky.Ok<VydanaUctenka>>(original).hodnota
        assertEquals(1, o.poradi)
        assertTrue(o.zaznamenano)
        val v = assertIs<VysledekUctenky.Ok<Vydani>>(c.evidenceUctenek.nacti(t.id)).hodnota
        assertEquals(t.poradCis, v.doklad.poradCis)
        assertEquals(porad, v.doklad.vsPlatby, "VS platby = propadlé číslo")
        assertEquals(2, v.poradi)
        assertTrue(v.jeKopie, "po PDF je další vydání kopie")
        overInvariantRady(c.driver)
    }

    /** Q4: odmítnutí – audit, položky pryč, částky zůstanou, upozornění zmizí; podruhé ani pak zaevidovat nejde. */
    @Test
    fun odmitnuti() = sCore { adresar ->
        val (c, porad, _) = Otevirac(adresar).restartSRezervaci()
        assertEquals(1, c.upozorneniPropadle().size)
        c.prodej.odmitniPropadlouQr(porad).ok()
        assertEquals("QR_PO_RESTARTU|odmitnuto;puvodni=$porad", c.udalosti().last())
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        assertEquals(10_000L, c.driver.dotazLong("SELECT celkem FROM rezervace_qr WHERE porad_cis = '$porad'"))
        assertEquals(emptyList(), c.upozorneniPropadle())
        assertEquals(ProdejVysledek.UzVyrizeno(null), c.prodej.odmitniPropadlouQr(porad))
        assertEquals(ProdejVysledek.UzVyrizeno(null), c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)))
        val propadle = c.prodej.propadlaCisla(0, Long.MAX_VALUE).ok().single { it.poradCis == porad }
        assertTrue(propadle.poRestartu)
        assertEquals(null, propadle.zaevidovanoJako)
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /**
     * Vratka bez vazby s propadlým QR číslem (zákazník zná jen VS z výpisu; kontrolor-eet U4, docs/38 kap. 6.4):
     * zaevidovaná pod novým číslem → `PRODEJ_V_POKLADNE` s tržbou nového čísla (storno s vazbou a zbytkem), nic se
     * nezapíše; odmítnutá platba (bez tržby) → `CISLO_TETO_POKLADNY`.
     */
    @Test
    fun vratkaSPropadlymCislemVedeNaNovouTrzbu() = sCore { adresar ->
        val (c, porad, _) = Otevirac(adresar).restartSRezervaci()
        val t = c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)).ok()
        val pred = listOf(
            c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"),
            c.driver.dotazLong("SELECT count(*) FROM trzba"),
            c.driver.dotazLong("SELECT count(*) FROM udalost"),
        )
        for (duvod in DuvodBezVazby.entries) {
            assertEquals(
                ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, t.id),
                c.prodej.vratkaBezVazby(h(1_000), ZpusobVraceni.PREVOD, duvod, porad),
                "$duvod",
            )
        }
        // nové číslo samo: týž prodej
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, t.id),
            c.prodej.vratkaBezVazby(h(1_000), ZpusobVraceni.PREVOD, DuvodBezVazby.PRODEJ_NEDOSTUPNY, t.poradCis),
        )
        val po = listOf(
            c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"),
            c.driver.dotazLong("SELECT count(*) FROM trzba"),
            c.driver.dotazLong("SELECT count(*) FROM udalost"),
        )
        assertEquals(pred, po, "odmítnutí vratky nic nezapíše ani nespotřebuje číslo")
        // storno s vazbou k nové tržbě jde a hlídá zbytek celé tržby (10 000)
        c.prodej.storno(t.id, h(1_000), ZpusobVraceni.PREVOD).ok()
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            c.prodej.storno(t.id, h(9_001), ZpusobVraceni.PREVOD),
        )
        c.prodej.storno(t.id, h(9_000), ZpusobVraceni.PREVOD).ok()
        overInvariantRady(c.driver)
    }

    /** Odmítnutá i ještě nevyřízená QR po restartu (bez tržby) → `CISLO_TETO_POKLADNY` (kontrolor-eet). */
    @Test
    fun vratkaSPropadlymCislemBezTrzby() = sCore { adresar ->
        val (c, porad, _) = Otevirac(adresar).restartSRezervaci()
        val cislo = ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
        // nevyřízená: stisk Zaplaceno zapsaný, ani zaevidovaná, ani odmítnutá
        assertEquals(1, c.upozorneniPropadle().size)
        assertEquals(
            cislo,
            c.prodej.vratkaBezVazby(h(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, porad),
        )
        c.prodej.odmitniPropadlouQr(porad).ok()
        assertEquals(
            cislo,
            c.prodej.vratkaBezVazby(h(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, porad),
        )
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /** Q4: upozornění se odvozuje z DB – přežije restart aplikace (nová instance) a zmizí po zaevidování. */
    @Test
    fun upozorneniPrezijeRestart() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad, _) = o.restartSRezervaci()
        c.zavri()
        val c2 = o.prod()
        assertEquals(listOf(porad), c2.upozorneniPropadle().map { it.poradCis })
        assertTrue(c2.upozorneni.value.first { it is UpozorneniPriOtevreni.PropadlaQrPoRestartu }.trvale)
        c2.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)).ok()
        assertEquals(emptyList(), c2.upozorneniPropadle())
        c2.zavri()
        assertEquals(emptyList(), o.prod().upozorneniPropadle())
    }

    /** Pokladna Z 1 s tržbou a rezervací z minulého běhu, značka = instalace; [stavy] = stavy řady v trezoru. */
    private suspend fun Otevirac.sRezervaci(stavy: List<StavRady>): Pair<PokladnaCore, String> {
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            porad = t.rezervace(polozek = 2)
        }
        trezor.znacka = Trezor.Nalezeno(inst)
        trezor.stavy[PROD] = stavy.toMutableList()
        return prod() to porad
    }

    /**
     * Q7 A: Zaplaceno při trvajícím `RESTART_RADY` (z otevření, resp. z prodeje) → záznam stisku bez `predProdejem`
     * a `RestartRady`; druhý stisk nic nezdvojí; volba Z → upozornění → zaevidování s `dat_trzby` = stisk.
     */
    @Test
    fun stiskPriRestartuZOtevreni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.sRezervaci(listOf(StavRady(ROK, 1, 5)))
        val r = c.rozhodnutiZarizeni.value!!
        o.hodiny.posun(300)
        val stisk = o.hodiny.cas
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        assertTrue(r === c.rozhodnutiZarizeni.value, "rozhodnutí beze změny")
        o.hodiny.posun(60)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals(1, c.udalosti().count { it == "QR_PO_RESTARTU|zaplaceno;porad=$porad" }, "druhý stisk nezdvojí")
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zaplacenoQr("2719999999", h(10_000), h(0)))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka WHERE porad_cis = '$porad'"))
        assertEquals(listOf(porad), c.upozorneniPropadle().map { it.poradCis })
        val t = c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)).ok()
        assertEquals(stisk, t.datTrzby)
        assertEquals("QR_PO_RESTARTU|porad=${t.poradCis};puvodni=$porad", c.udalosti().last())
        overInvariantRady(c.driver)
    }

    /**
     * Q6 A (docs/32 kap. 3.10): při trvajícím `RESTART_RADY` a selhaném čtení trezoru v tomto běhu zapíše stisk
     * hned za sebe `NEVEROHODNY_CAS("qr;porad=…;hodiny=NEUPLNE")`; opakovaný stisk nic nepřidá, výsledek je
     * stejný a zaevidování pod novým číslem (trigger `qr_po_restartu`) dál projde.
     */
    @Test
    fun stiskSNenactenymTrezoremZapiseHodinyNeuplne() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.sRezervaci(listOf(StavRady(ROK, 1, 5)))
        val r = c.rozhodnutiZarizeni.value!!
        // trezor je nečitelný až v běhu (při otevření se restart zjistil)
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        o.hodiny.posun(300)
        val stisk = o.hodiny.cas
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        val u = c.udalosti()
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", u[u.size - 2])
        assertEquals("NEVEROHODNY_CAS|qr;porad=$porad;hodiny=NEUPLNE", u.last())
        assertEquals(
            listOf(stisk.toString(), stisk.toString()),
            c.driver.radky("SELECT cas FROM udalost WHERE id > (SELECT max(id) - 2 FROM udalost)", 1),
        )
        // opakovaný stisk (trezor dál nečitelný) nic nezdvojí
        o.hodiny.posun(60)
        val pocet = c.udalosti().size
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals(pocet, c.udalosti().size, "opakovaný stisk nic nezapsal")
        assertEquals(1, c.udalosti().count { it.endsWith("hodiny=NEUPLNE") })
        assertEquals(1, c.udalosti().count { it == "QR_PO_RESTARTU|zaplaceno;porad=$porad" })
        // příznak nic nepotvrzuje (čtení `potvrzeno;`, 2a ani K5 ho nepočítá)
        assertEquals(
            0L,
            c.driver.dotazLong(
                "SELECT count(*) FROM udalost WHERE typ = 'NEVEROHODNY_CAS' AND detail LIKE 'potvrzeno;%'",
            ),
        )
        // zotavení trezoru, volba Z, zaevidování pod novým číslem projde přes trigger
        o.trezor.stavyVysledek = null
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        val t = c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)).ok()
        assertEquals(stisk, t.datTrzby)
        assertEquals("QR_PO_RESTARTU|porad=${t.poradCis};puvodni=$porad", c.udalosti().last())
        overInvariantRady(c.driver)
    }

    /**
     * Q6 A, druhá cesta stisku (`zaplaceni` → `overRezervaciProtiTrezoru`): restart zjištěný až při Zaplaceno z maxima
     * přiděleného v tomto běhu, přitom čtení trezoru selhalo → stejný druhý audit hned za stiskem.
     */
    @Test
    fun stiskDruhouCestouSNenactenymTrezoremZapiseHodinyNeuplne() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.sRezervaci(emptyList())
        assertEquals(null, c.rozhodnutiZarizeni.value, "při otevření restart není")
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        c.stavRady.poCommitu(StavRady(ROK, 1, 99)) // maximum z běhu výrazně nad DB
        o.hodiny.posun(300)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        val u = c.udalosti()
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", u[u.size - 2])
        assertEquals("NEVEROHODNY_CAS|qr;porad=$porad;hodiny=NEUPLNE", u.last())
    }

    /** Q6 A: čitelný trezor (i „čas FS nikdy nezapsán“) = úplná kontrola → jen záznam stisku. */
    @Test
    fun stiskSNactenymTrezoremBezHodinNeuplne() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.sRezervaci(listOf(StavRady(ROK, 1, 5)))
        assertEquals(Trezor.Chybi, o.trezor.casFs(PROD), "čas FS v trezoru nikdy nezapsán")
        o.hodiny.posun(300)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        assertEquals(0, c.udalosti().count { it.contains("hodiny=NEUPLNE") })
    }

    /**
     * Q6 A, další druhy selhání čtení trezoru v běhu (KDoc `StavRadyTrezor.cteniSelhalo`): nedostupný jen čas FS,
     * výjimka trezoru a časový limit čtení – každý zapíše za stisk `hodiny=NEUPLNE`.
     */
    @OptIn(ExperimentalAtomicApi::class)
    @Test
    fun stiskPriRuznychSelhanichCteniZapiseHodinyNeuplne() = sCore { adresar ->
        val pust = AtomicBoolean(false)
        val pripravy: List<Pair<String, (Otevirac, PokladnaCore) -> Unit>> = listOf(
            "čas FS nedostupný" to { o, _ -> o.trezor.casFsVysledek = Trezor.Nedostupny(-8) },
            "výjimka trezoru" to { o, _ -> o.trezor.hazet = setOf("stavyRady") },
            "časový limit" to { o, c ->
                c.stavRady.limitCteni = 200.milliseconds
                o.trezor.priCteniStavu = {
                    @Suppress("ControlFlowWithEmptyBody")
                    while (!pust.load()) {
                        // zaseklé čtení trezoru
                    }
                }
            },
        )
        try {
            for ((i, p) in pripravy.withIndex()) {
                val (popis, priprav) = p
                val o = Otevirac(cesta(adresar, "s$i").also { platforma.mkdir(it) })
                val (c, porad) = o.sRezervaci(listOf(StavRady(ROK, 1, 5)))
                priprav(o, c)
                o.hodiny.posun(300)
                val v = realne(5.seconds) { c.prodej.zaplacenoQr(porad, h(10_000), h(0)) }
                assertEquals(ProdejVysledek.RestartRady, v, popis)
                val u = c.udalosti()
                assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", u[u.size - 2], popis)
                assertEquals("NEVEROHODNY_CAS|qr;porad=$porad;hodiny=NEUPLNE", u.last(), popis)
            }
        } finally {
            pust.store(true)
        }
    }

    /**
     * Q6 A: příznak platí pro **poslední** pokus o čtení – po selhání a následném úspěšném čtení (jiná transakce
     * v běhu) se stisk zapíše bez `hodiny=NEUPLNE`.
     */
    @Test
    fun stiskPoZotaveniTrezoruBezHodinNeuplne() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.sRezervaci(listOf(StavRady(ROK, 1, 5)))
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        // transakce bez zápisu (neexistující rezervace) – jen pokus o čtení trezoru, selže
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zaplacenoQr("2719999999", h(10_000), h(0)))
        assertTrue(c.stavRady.cteniSelhalo)
        o.trezor.stavyVysledek = null
        o.hodiny.posun(300)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals(false, c.stavRady.cteniSelhalo, "úspěšné čtení příznak shodí")
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        assertEquals(0, c.udalosti().count { it.contains("hodiny=NEUPLNE") })
    }

    /** Q7 A: restart zjištěný v `prodejHotove` (kontrola (b)), pak Zaplaceno → záznam stisku; odmítnutí. */
    @Test
    fun stiskPriRestartuZProdeje() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.sRezervaci(emptyList())
        assertEquals(null, c.rozhodnutiZarizeni.value)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 5)) // načte se až před prvním prodejem
        assertEquals(ProdejVysledek.RestartRady, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(1, c.upozorneniPropadle().size)
        c.prodej.odmitniPropadlouQr(porad).ok()
        assertEquals(emptyList(), c.upozorneniPropadle())
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
    }

    /** Q7 A: nevěrohodný čas → `NeverohodnyCas`, nic se nezapíše (ani audit `NEVEROHODNY_CAS`). */
    @Test
    fun stiskPriRestartuNeverohodnyCas() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.sRezervaci(listOf(StavRady(ROK, 1, 5)))
        val pred = c.udalosti()
        o.hodiny.cas -= 3_600
        val v = c.prodej.zaplacenoQr(porad, h(10_000), h(0))
        assertTrue(v is ProdejVysledek.NeverohodnyCas, "$v")
        assertEquals(pred, c.udalosti())
    }

    /** Q7 A: jiné rozhodnutí než `RESTART_RADY` (klon) → `ZarizeniNeovereno`, nic se nezapíše. */
    @Test
    fun stiskPriJinemRozhodnuti() = sCore { adresar ->
        var porad = ""
        pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            porad = t.rezervace()
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c.rozhodnutiZarizeni.value?.duvod)
        val pred = c.udalosti()
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI),
            c.prodej.zaplacenoQr(porad, h(10_000), h(0)),
        )
        assertEquals(pred, c.udalosti())
    }

    /** Otevřená rezervace → `RezervaceExistuje`; trvající rozhodnutí → `ZarizeniNeovereno` (přes `prideleni`). */
    @Test
    fun rezervaceARozhodnuti() = sCore { adresar ->
        val (c, porad, _) = Otevirac(adresar).restartSRezervaci()
        val otevrena = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok().poradCis
        assertEquals(
            ProdejVysledek.RezervaceExistuje(otevrena),
            c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)),
        )
        c.prodej.zrusQr(otevrena).ok()
        withContext(c.zapis.dispatcher) { c.vystavRestartRady(RozdilRady(ROK, 2, null, 9)) }
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI),
            c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)),
        )
        overInvariantRady(c.driver)
    }

    /** Čísla, která nepropadla po restartu (zrušená, po pádu, neexistující), ani jiný tvar nejdou. */
    @Test
    fun jenCisloPropadlePoRestartu() = sCore { adresar ->
        var poPadu = ""
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            poPadu = t.rezervace()
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        c.prodej.zrusQr(poPadu).ok()
        val zrusena = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok().poradCis
        c.prodej.zrusQr(zrusena).ok()
        for (porad in listOf(poPadu, zrusena, "2719999999", "27x0000001", "")) {
            assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)), porad)
            assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.odmitniPropadlouQr(porad), porad)
        }
        overInvariantRady(c.driver)
    }

    /** PLAYGROUND (restart řady neexistuje) → `RezervaceNeplatna`; `JEN_OVERENI` → `JenOvereni`. */
    @Test
    fun mimoProdukci() = sCore { adresar ->
        val pg = Otevirac(adresar).prodejni()
        val porad = pg.prodej.rezervujQr(listOf(pol()), h(4_500)).ok().poradCis
        pg.prodej.zrusQr(porad).ok()
        assertEquals(ProdejVysledek.RezervaceNeplatna, pg.prodej.zaevidujPropadlouQr(porad, h(4_500), h(0)))
        val a2 = cesta(adresar, "jo").also { platforma.mkdir(it) }
        val jo = Otevirac(a2).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ProdejVysledek.JenOvereni, jo.prodej.zaevidujPropadlouQr("2700000001", h(4_500), h(0)))
        assertEquals(ProdejVysledek.JenOvereni, jo.prodej.odmitniPropadlouQr("2700000001"))
    }

    /**
     * Trigger `qr_po_restartu` (bezpecak 1, oponent R3, kontrolor M3) nad čerstvým schématem: tvar, propadlé číslo QR
     * `PROPADLO/NEDOKONCENO`, propadnutí s `;restart=1` hned před vyřešením `RESTART_RADY`, stisk Zaplaceno před ním,
     * nové číslo QR `POUZITO` s tržbou a bez jiné vazby, jen jednou.
     */
    @Test
    fun trigger() = sDb(PROD) { t ->
        t.pokladna(1)
        val q = t.db.ciselnaRadaQueries
        fun audit(typ: TypUdalosti, detail: String) = t.auditZ(detail, typ)
        val restart = "situace=0123456789abcdef;duvod=RESTART_RADY;volba=NOVE_Z;z=1->2"
        fun vyreseni() = audit(TypUdalosti.RESTART_RADY, restart)
        fun propadni(p: String, duvod: DuvodPropadnuti = DuvodPropadnuti.NEDOKONCENO) = q.propadnout(t.cas, duvod, p)
        fun zapis(d: String?) = "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'QR_PO_RESTARTU', ${lit(d)})"
        fun odmitne(detail: String?) = t.odmitneSql(NEPLATNY, zapis(detail), "udalost")

        // zaplaceno jen k rezervovanému číslu QR
        val p = t.rezervace()
        odmitne("zaplaceno;porad=2719999999")
        t.sql(zapis("zaplaceno;porad=$p"))
        propadni(p)
        audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
        vyreseni()
        odmitne("zaplaceno;porad=$p") // už propadlé
        // nové číslo: rezervované (bez tržby) → ne; použité bez tržby → ne; HOTOVE s tržbou → ne
        val n = t.rezervace()
        odmitne("porad=$n;puvodni=$p")
        q.pouzitRezervaci(t.cas, n)
        odmitne("porad=$n;puvodni=$p")
        t.trzba(10_000, 0, 10_000, n)
        val hotove = t.cislo()
        t.trzba(porad = hotove)
        odmitne("porad=$hotove;puvodni=$p")
        // propadlé ZRUSENO, ne-QR, bez stisku, s jiným záznamem mezi propadnutím a vyřešením → ne
        val zrusena = t.rezervace()
        t.sql(zapis("zaplaceno;porad=$zrusena"))
        propadni(zrusena, DuvodPropadnuti.ZRUSENO)
        audit(TypUdalosti.CISLO_PROPADLO, "porad=$zrusena;duvod=NEDOKONCENO;restart=1")
        vyreseni()
        odmitne("porad=$n;puvodni=$zrusena")
        odmitne("odmitnuto;puvodni=$zrusena")
        audit(TypUdalosti.CISLO_PROPADLO, "porad=$hotove;duvod=NEDOKONCENO;restart=1")
        vyreseni()
        odmitne("porad=$n;puvodni=$hotove")
        val bezStisku = t.rezervace()
        propadni(bezStisku)
        audit(TypUdalosti.CISLO_PROPADLO, "porad=$bezStisku;duvod=NEDOKONCENO;restart=1")
        vyreseni()
        odmitne("odmitnuto;puvodni=$bezStisku")
        val mezera = t.rezervace()
        t.sql(zapis("zaplaceno;porad=$mezera"))
        propadni(mezera)
        audit(TypUdalosti.CISLO_PROPADLO, "porad=$mezera;duvod=NEDOKONCENO;restart=1")
        audit(TypUdalosti.MIGRACE, "x")
        vyreseni()
        odmitne("odmitnuto;puvodni=$mezera")
        // tvar
        val tvary = listOf(null, "", "x", "porad=$n;puvodni=$p;", "porad=$n;puvodni=${p.drop(1)}", "odmitnuto;porad=$p")
        for (d in tvary) {
            odmitne(d)
        }
        // bezpecak D1: n je QR POUZITO s tržbou, ale po něm vznikla další čísla → nevzniklo v téže transakci
        odmitne("porad=$n;puvodni=$p")
        // druhé způsobilé propadlé číslo připravené předem (izolovaný test „jiná vazba téhož nového čísla“)
        val p2 = t.rezervace()
        t.sql(zapis("zaplaceno;porad=$p2"))
        propadni(p2)
        audit(TypUdalosti.CISLO_PROPADLO, "porad=$p2;duvod=NEDOKONCENO;restart=1")
        vyreseni()
        // nové číslo jako poslední (rowid): platná vazba projde jednou; pak ani druhá, ani odmítnutí, ani vazba téhož
        // nového čísla na jiné propadlé číslo
        val n2 = t.rezervace()
        q.pouzitRezervaci(t.cas, n2)
        t.trzba(10_000, 0, 10_000, n2)
        t.sql(zapis("porad=$n2;puvodni=$p"))
        odmitne("porad=$n2;puvodni=$p")
        odmitne("odmitnuto;puvodni=$p")
        odmitne("porad=$n2;puvodni=$p2")
        t.sql(zapis("odmitnuto;puvodni=$p2"))
        odmitne("odmitnuto;puvodni=$p2")
    }

    private companion object {
        const val NEPLATNY = "qr po restartu: neplatny zaznam"
    }
}
