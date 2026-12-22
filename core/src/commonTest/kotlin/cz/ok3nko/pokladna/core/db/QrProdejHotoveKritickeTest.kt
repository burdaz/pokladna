package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.pokusy
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.PoVznikuTrzby
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.core.zaloha.dataTrzeb
import cz.ok3nko.pokladna.core.zaloha.novyTelefonProdukce
import cz.ok3nko.pokladna.core.zaloha.obnovAOtevri
import cz.ok3nko.pokladna.core.zaloha.prodejPoPotvrzeni
import cz.ok3nko.pokladna.core.zaloha.vlozCertifikat
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import cz.ok3nko.pokladna.core.zaloha.zvolPoObnove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Kritické případy prodeje převzaté hotovosti (docs/50 kap. 2.3, 2.4, 6): převzaté peníze se nesmí ztratit ani
 * zaevidovat dvakrát. Nákup je všude 100 Kč = 40 Kč hotově + 60 Kč QR. Základní tok testuje [QrProdejHotoveTest].
 */
@OptIn(ExperimentalAtomicApi::class)
class QrProdejHotoveKritickeTest {

    private fun PokladnaCore.evidence(): List<List<String>> = listOf(
        driver.radky("SELECT rok, zarizeni, posledni FROM ciselna_rada ORDER BY rok, zarizeni", 3),
        driver.radky("SELECT porad_cis, stav, coalesce(duvod_propadnuti, '-') FROM cislo_dokladu ORDER BY rowid", 3),
        driver.radky("SELECT porad_cis, castka_qr, celkem FROM rezervace_qr ORDER BY porad_cis", 3),
        driver.radky("SELECT porad_cis, poradi, nazev FROM rezervace_polozka ORDER BY porad_cis, poradi", 3),
        driver.radky("SELECT porad_cis, celk_trzba, castka_hotove, castka_qr FROM trzba ORDER BY id", 4),
    )

    private fun PokladnaCore.trzby() =
        driver.radky("SELECT typ, celk_trzba, castka_hotove, castka_qr FROM trzba ORDER BY id", 4)

    private fun PokladnaCore.karty() =
        upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.PropadlaQrPoRestartu>().map { it.poradCis }

    /** Kombinovaná rezervace z dřívějška v PRODUKCI (Z 1, číslo 2710000002); trezor bez záznamu řady. */
    private suspend fun Otevirac.produkceSRezervaci(castkaQr: Long = 6_000): Pair<PokladnaCore, String> {
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            vlozCertifikat(t)
            t.trzba(porad = t.cislo(z = 1))
            porad = t.rezervace(castkaQr, 10_000, polozek = 2)
        }
        trezor.znacka = Trezor.Nalezeno(inst)
        trezor.casyFs[PROD] = hodiny.cas - 60
        return prod() to porad
    }

    /** Restart řady, stisk zapsaný (K1 „Ne“ u kombinace), volba Z 2 → karta propadlé QR. */
    private suspend fun Otevirac.propadla(castkaQr: Long = 6_000): Pair<PokladnaCore, String> {
        val (c, porad) = produkceSRezervaci(castkaQr)
        c.stavRady.poCommitu(StavRady(ROK, 1, 99))
        val hotove = 10_000 - castkaQr
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(hotove)))
        c.zvolDva()
        assertEquals(listOf(porad), c.karty())
        return c to porad
    }

    private suspend fun PokladnaCore.zvolDva() {
        val v = volba(assertNotNull(rozhodnutiZarizeni.value))
        assertEquals(ZmenaZVysledek.Zmeneno(true), zvolZ(v, 2, "MOBIL-AB23", OdpovediVolby(null, false)))
    }

    private fun pad(kdy: String, podminka: String = "1") =
        "CREATE TRIGGER test_pad $kdy WHEN $podminka BEGIN SELECT RAISE(ABORT, 'pad'); END"

    // --- atomicita ---

    /** Každý [triggery] shodí jiný krok; po něm je vše jako dřív a tatáž operace pak projde pod nejbližším číslem. */
    private suspend fun rollback(
        c: PokladnaCore,
        o: Otevirac,
        triggery: Map<String, String>,
        ocekavaneCislo: String,
        operace: suspend () -> ProdejVysledek<NovaTrzba>,
    ) {
        val vzniklo = mutableListOf<TrzbaId>()
        c.poVznikuTrzby = PoVznikuTrzby { vzniklo += it }
        realne { c.stavRady.dokonci() }
        val pred = c.evidence()
        val udalosti = c.udalosti()
        val upozorneni = c.upozorneni.value
        val trezor = o.trezor.stavy[PROD].orEmpty().toList()
        for ((krok, sql) in triggery) {
            c.driver.execute(null, sql, 0)
            assertIs<ProdejVysledek.Chyba>(operace(), krok)
            c.driver.execute(null, "DROP TRIGGER test_pad", 0)
            assertEquals(pred, c.evidence(), "rollback: $krok")
            assertEquals(udalosti, c.udalosti(), "audit: $krok")
            assertEquals(upozorneni, c.upozorneni.value, "karta: $krok")
        }
        // neplatná Data a výjimka při jejich sestavení
        val sestav = c.sestavData
        c.sestavData = { _, _, _, _ -> null }
        assertEquals(ProdejVysledek.NeplatnaData, operace())
        c.sestavData = { _, _, _, _ -> error("pad") }
        assertIs<ProdejVysledek.Chyba>(operace())
        c.sestavData = sestav
        assertEquals(pred, c.evidence())
        assertEquals(udalosti, c.udalosti())
        realne { c.stavRady.dokonci() }
        assertEquals(trezor, o.trezor.stavy[PROD].orEmpty().toList(), "trezor bez zápisu")
        assertEquals(emptyList(), vzniklo, "bez prvního pokusu EET")

        val t = operace().ok()
        assertEquals(ocekavaneCislo, t.poradCis, "číslo se dřív nespotřebovalo")
        assertEquals(listOf(t.id), vzniklo)
        overInvariantRady(c.driver)
    }

    private val spolecneKroky = mapOf(
        "řada" to pad("BEFORE UPDATE ON ciselna_rada"),
        "nové číslo" to pad("BEFORE INSERT ON cislo_dokladu"),
        "položky" to pad("BEFORE DELETE ON rezervace_polozka", "old.poradi = 2"),
        "tržba" to pad("BEFORE INSERT ON trzba"),
        "po tržbě" to pad("AFTER INSERT ON trzba"),
        "audit vazby" to pad("AFTER INSERT ON udalost", "new.typ = 'OPRAVA_PLATBY'"),
    )

    @Test
    fun zruseniSProdejemJeAtomickeVKazdemKroku() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.produkceSRezervaci()
        val kroky = spolecneKroky + mapOf(
            "propadnutí" to pad("BEFORE UPDATE ON cislo_dokladu", "new.stav = 'PROPADLO'"),
            "audit propadnutí" to pad("BEFORE INSERT ON udalost", "new.typ = 'CISLO_PROPADLO'"),
        )
        rollback(c, o, kroky, "2710000003") { c.prodej.zrusQrProdejHotove(porad) }
        assertEquals(listOf("PRODEJ|4000|4000|0"), c.trzby().drop(1))
    }

    @Test
    fun odmitnutiPropadleSProdejemJeAtomickeVKazdemKroku() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.propadla()
        val kroky = spolecneKroky +
            ("audit odmítnutí" to pad("BEFORE INSERT ON udalost", "new.typ = 'QR_PO_RESTARTU'"))
        rollback(c, o, kroky, "2720000001") { c.prodej.odmitniPropadlouQrProdejHotove(porad) }
        assertEquals(emptyList(), c.karty())
    }

    // --- souběh ---

    /** `sestavData` zdrží první operaci uvnitř transakce, [druha] se spustí mezitím; pak obě doběhnou. */
    private suspend fun PokladnaCore.soubeh(
        prvni: suspend () -> ProdejVysledek<*>,
        druha: suspend () -> ProdejVysledek<*>,
    ): Pair<ProdejVysledek<*>, ProdejVysledek<*>> {
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        sestavData = { p, porad, t, celk ->
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // transakce první operace stojí, dokud se nespustí druhá
            }
            DataTrzby.sestav(p, porad, t, celk)
        }
        return withContext(Dispatchers.Default) {
            val a = async { prvni() }
            cekejNa { uvnitr.load() }
            val spustena = AtomicBoolean(false)
            val b = async {
                spustena.store(true)
                druha()
            }
            cekejNa { spustena.load() }
            pust.store(true)
            realne { a.await() to b.await() }
        }
    }

    @Test
    fun soubehZruseniSProdejemAZaplacenoVyhrajeJedno() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val hotove: suspend (String) -> ProdejVysledek<*> = { c.prodej.zrusQrProdejHotove(it) }
        val zaplaceno: suspend (String) -> ProdejVysledek<*> = { c.prodej.zaplacenoQr(it, h(10_000), h(4_000)) }
        val zrus: suspend (String) -> ProdejVysledek<*> = { c.prodej.zrusQr(it) }
        val pripady = listOf(
            Triple(hotove, zaplaceno, "PRODEJ|4000|4000|0"),
            Triple(zaplaceno, hotove, "PRODEJ|10000|4000|6000"),
            Triple(hotove, hotove, "PRODEJ|4000|4000|0"),
            Triple(hotove, zrus, "PRODEJ|4000|4000|0"),
        )
        for ((i, p) in pripady.withIndex()) {
            val porad = c.prodej.rezervujQr(listOf(pol(cena = 10_000)), h(10_000), h(4_000)).ok().poradCis
            val pred = c.trzby().size
            val (a, b) = c.soubeh({ p.first(porad) }, { p.second(porad) })
            assertIs<ProdejVysledek.Ok<*>>(a, "případ $i")
            assertEquals(ProdejVysledek.RezervaceNeplatna, b, "případ $i")
            assertEquals(listOf(p.third), c.trzby().drop(pred), "případ $i: právě jedna tržba")
            assertNull(c.prodej.otevrenaRezervace().ok())
            overInvariantRady(c.driver)
        }
    }

    /** Karta propadlé QR: „Prodat jen hotově“ proti „Platba přišla“ i proti druhému stisku, v obou pořadích. */
    @Test
    fun soubehUPropadleVyhrajeJedno() = sCore { adresar ->
        val (c, porad) = Otevirac(adresar).propadla()
        val pred = c.trzby().size
        val (a, b) = c.soubeh(
            { c.prodej.odmitniPropadlouQrProdejHotove(porad) },
            { c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)) },
        )
        assertIs<ProdejVysledek.Ok<*>>(a)
        assertEquals(ProdejVysledek.UzVyrizeno(null), b)
        assertEquals(ProdejVysledek.UzVyrizeno(null), c.prodej.odmitniPropadlouQrProdejHotove(porad))
        assertEquals(listOf("PRODEJ|4000|4000|0"), c.trzby().drop(pred))
        overInvariantRady(c.driver)
    }

    @Test
    fun soubehUPropadleKdyzVyhrajeZaevidovani() = sCore { adresar ->
        val (c, porad) = Otevirac(adresar).propadla()
        val pred = c.trzby().size
        val (a, b) = c.soubeh(
            { c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)) },
            { c.prodej.odmitniPropadlouQrProdejHotove(porad) },
        )
        val t = assertIs<ProdejVysledek.Ok<*>>(a).hodnota as NovaTrzba
        assertEquals(ProdejVysledek.UzVyrizeno(t.poradCis), b)
        assertEquals(listOf("PRODEJ|10000|4000|6000"), c.trzby().drop(pred))
        overInvariantRady(c.driver)
    }

    /**
     * Volající zanikne uprostřed transakce: tržba přesto vznikne, trezor i háček proběhnou, výsledek je dohledatelný
     * (`posledniTrzba`) a opakovaný pokus už nic nezaeviduje.
     */
    @Test
    fun zruseniVolajicihoNeztratiHotovost() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.produkceSRezervaci()
        val vzniklo = mutableListOf<TrzbaId>()
        c.poVznikuTrzby = PoVznikuTrzby { vzniklo += it }
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        c.sestavData = { p, cislo, t, celk ->
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // transakce stojí, dokud test volajícího nezruší
            }
            DataTrzby.sestav(p, cislo, t, celk)
        }
        val job = launch(Dispatchers.Default) { c.prodej.zrusQrProdejHotove(porad) }
        cekejNa { uvnitr.load() }
        job.cancel()
        pust.store(true)
        realne { job.join() }
        assertTrue(job.isCancelled)
        val t = assertNotNull(c.prodej.posledniTrzba().ok())
        assertEquals(listOf<Any>("2710000003", h(4_000), TypTrzby.PRODEJ), listOf(t.poradCis, t.celkem, t.typ))
        assertEquals(listOf(t.id), vzniklo)
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr }, "karta zmizí")
        realne { c.stavRady.dokonci() }
        assertEquals(listOf(StavRady(ROK, 1, 3)), o.trezor.stavy[PROD].orEmpty().toList())
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zrusQrProdejHotove(porad))
        // po restartu aplikace: karta se nevrátí, řada pokračuje
        c.zavri()
        val c2 = o.prod()
        assertTrue(c2.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr })
        assertEquals("2710000004", c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        overInvariantRady(c2.driver)
    }

    // --- odmítnutí ---

    /** Zapsaný stisk Zaplaceno a restart, který už netrvá: hotovost samostatně prodat nejde, Zaplaceno ano. */
    @Test
    fun zapsanyStiskZaplacenoZakazeProdejHotovosti() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.produkceSRezervaci()
        TestDb(c.driver, PROD).auditZ("zaplaceno;porad=$porad", TypUdalosti.QR_PO_RESTARTU)
        val pred = c.evidence()
        val udalosti = c.udalosti()
        assertEquals(ProdejVysledek.ZaplacenoPredRestartem, c.prodej.zrusQrProdejHotove(porad))
        assertEquals(pred, c.evidence())
        assertEquals(udalosti, c.udalosti())
        c.prodej.zaplacenoQr(porad, h(10_000), h(4_000)).ok()
        assertEquals(listOf("PRODEJ|10000|4000|6000"), c.trzby().drop(1))
    }

    /** Propadlá QR: nevěrohodný čas, další restart řady, čekající rozhodnutí → karta zůstává a jde vyřešit později. */
    @Test
    fun odmitnuteUPropadleNechajiKartu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.propadla()
        val pred = c.evidence()
        val cas = o.hodiny.cas
        o.hodiny.cas -= 400L * 86_400
        assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.odmitniPropadlouQrProdejHotove(porad))
        o.hodiny.cas = cas
        assertEquals(pred, c.evidence())

        c.stavRady.poCommitu(StavRady(ROK, 2, 9))
        assertEquals(ProdejVysledek.RestartRady, c.prodej.odmitniPropadlouQrProdejHotove(porad))
        assertTrue(c.udalosti().last().startsWith("RESTART_RADY|zjisteno"), c.udalosti().last())
        val udalosti = c.udalosti()
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI),
            c.prodej.odmitniPropadlouQrProdejHotove(porad),
        )
        assertEquals(udalosti, c.udalosti())
        assertEquals(pred, c.evidence())
        assertEquals(listOf(porad), c.karty(), "převzatá hotovost je pořád na kartě")

        val v = c.volba(assertNotNull(c.rozhodnutiZarizeni.value))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 3, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals("2730000001", c.prodej.odmitniPropadlouQrProdejHotove(porad).ok().poradCis)
        assertEquals(listOf("PRODEJ|4000|4000|0"), c.trzby().drop(1))
        overInvariantRady(c.driver)
    }

    @Test
    fun cistaPropadlaQrNemaCoProdatHotove() = sCore { adresar ->
        val (c, porad) = Otevirac(adresar).propadla(castkaQr = 10_000)
        val pred = c.evidence()
        val udalosti = c.udalosti()
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastHotoveNeplatna),
            c.prodej.odmitniPropadlouQrProdejHotove(porad),
        )
        assertEquals(pred, c.evidence())
        assertEquals(udalosti, c.udalosti())
        assertEquals(listOf(porad), c.karty())
    }

    @Test
    fun jenOvereniNicNezapise() = sCore { adresar ->
        val c = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ProdejVysledek.JenOvereni, c.prodej.zrusQrProdejHotove("2700000001"))
        assertEquals(ProdejVysledek.JenOvereni, c.prodej.odmitniPropadlouQrProdejHotove("2700000001"))
    }

    // --- celá cesta přes restart řady (docs/50 kap. 4.4) ---

    /**
     * Restart řady zjistí až prodej hotovosti → K1 „Ne“ (u kombinace zapíše stisk) → volba Z → karta → prodej
     * hotovosti. Vznikne právě jedna tržba na 40 Kč, i po restartu aplikace.
     */
    @Test
    fun restartPriProdejiHotovostiVedeNaKartuAJednuTrzbu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.produkceSRezervaci()
        c.stavRady.poCommitu(StavRady(ROK, 1, 99))
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zrusQrProdejHotove(porad))
        assertEquals(porad, c.prodej.otevrenaRezervace().ok()?.poradCis, "rezervace zůstává pro K1")
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(4_000)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        c.zvolDva()
        assertEquals(listOf(porad), c.karty())
        assertEquals(ProdejVysledek.RezervaceNeplatna, c.prodej.zrusQrProdejHotove(porad), "stará cesta už nejde")

        val t = c.prodej.odmitniPropadlouQrProdejHotove(porad).ok()
        assertEquals("2720000001", t.poradCis)
        assertEquals(emptyList(), c.karty())
        realne { c.stavRady.dokonci() }
        assertTrue(StavRady(ROK, 2, 1) in o.trezor.stavy[PROD].orEmpty(), "${o.trezor.stavy[PROD]}")
        c.zavri()
        val c2 = o.prod()
        assertEquals(emptyList(), c2.karty())
        assertEquals(ProdejVysledek.UzVyrizeno(null), c2.prodej.odmitniPropadlouQrProdejHotove(porad))
        assertEquals(ProdejVysledek.UzVyrizeno(null), c2.prodej.odmitniPropadlouQr(porad))
        assertEquals(listOf("PRODEJ|4000|4000|0"), c2.trzby().drop(1))
        overInvariantRady(c2.driver)
    }

    // --- první pokus EET ---

    /** Skutečná fronta: odejde jedna zpráva s Daty tržby na hotovou část a novým číslem, `prvni_zaslani` = 1. */
    @Test
    fun prvniPokusEetNeseHotovouCast() = sCore { adresar ->
        val f = FrontaTest(adresar)
        val c = f.otevri(trzeb = 0)
        val r = c.prodej.rezervujQr(listOf(pol(cena = 10_050)), h(10_050), h(4_000)).ok()
        val t = realne { c.prodej.zrusQrProdejHotove(r.poradCis).ok() }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        val data = f.odesilac.pripravene.load().single().second
        assertEquals(c.driver.dotazString("SELECT data_xml FROM trzba"), data)
        assertTrue(data.contains("celk_trzba=\"40.00\"") && data.contains("porad_cis=\"${t.poradCis}\""), data)
        assertEquals(1, f.odesilac.pocet)
    }

    // --- přelom roku ---

    /** Rezervace 31. 12. 23:59:30 SEČ, prodej hotovosti po půlnoci: nová řada 2028, propadlé číslo zůstane. */
    @Test
    fun prelomRokuPresPulnoc() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = EetFormat.parseDateTime("2027-12-31T23:59:30+01:00")!!
        val c = o.prodejni(PROD)
        val r = c.prodej.rezervujQr(listOf(pol(cena = 10_000)), h(10_000), h(4_000)).ok()
        o.hodiny.posun(60)
        val t = c.prodej.zrusQrProdejHotove(r.poradCis).ok()
        assertEquals("2810000001", t.poradCis)
        val data = c.driver.dotazString("SELECT data_xml FROM trzba")!!
        assertTrue(data.contains("dat_trzby=\"2028-01-01T00:00:30+01:00\""), data)
        assertEquals("PROPADLO/ZRUSENO", c.stavCisla(r.poradCis))
        realne { c.stavRady.dokonci() }
        assertEquals(
            setOf(StavRady(2027, 1, 1), StavRady(2028, 1, 1)),
            o.trezor.stavy[PROD].orEmpty().toSet(),
        )
        assertEquals("2810000002", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        overInvariantRady(c.driver)
    }

    // --- peníze: pozdní QR, storno, uzávěrka, záloha a obnova ---

    /** Propadlá QR odmítnutá s prodejem hotovosti, peníze QR dorazí později: součet tržeb = přijaté peníze. */
    @Test
    fun pozdniQrUPropadleAUzaverka() = sCore { adresar ->
        val (c, porad) = Otevirac(adresar).propadla()
        val fixtura = c.driver.dotazLong("SELECT sum(celk_trzba) FROM trzba")!!
        val hot = c.prodej.odmitniPropadlouQrProdejHotove(porad).ok()
        assertIs<UzaverkaVysledek.Ok<Uzaverka>>(c.uzavri(), "propadlá QR uzávěrku neblokuje")
        val nova = c.prodej.rezervujQr(emptyList(), h(6_000)).ok()
        c.prodej.zaplacenoQr(nova.poradCis, h(6_000), h(0)).ok()
        assertEquals(10_000L, c.driver.dotazLong("SELECT sum(celk_trzba) FROM trzba")!! - fixtura)

        // hotovost nejde vrátit dvakrát; staré číslo nevede na hotovostní tržbu
        c.prodej.storno(hot.id, h(4_000), ZpusobVraceni.HOTOVE).ok()
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            c.prodej.storno(hot.id, h(1), ZpusobVraceni.HOTOVE),
        )
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY),
            c.prodej.vratkaBezVazby(h(100), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, porad),
        )
        val u = assertIs<UzaverkaVysledek.Ok<Uzaverka>>(c.uzavri()).hodnota.souhrn
        assertEquals(listOf(0L, 6_000L, -4_000L), listOf(u.prodejHotove, u.prodejQr, u.stornoHotove).map { it.hodnota })
        overInvariantRady(c.driver)
    }

    private suspend fun PokladnaCore.uzavri(): UzaverkaVysledek<Uzaverka> {
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(uzaverky.navrh(0.seconds)).hodnota
        return uzaverky.uzavri(n, null, null)
    }

    /**
     * Záloha s oběma variantami auditu a skutečná obnova na nový telefon: vyřízená QR se nenabídne znovu (ani jako
     * propadlá, ani jako „zaplacená před obnovou“), Data tržeb jsou beze změny a prodává se dál.
     */
    @Test
    fun poObnoveSeHotovostNenabidneZnovu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val (c, porad) = o.propadla()
        c.prodej.odmitniPropadlouQrProdejHotove(porad).ok()
        val r = c.prodej.rezervujQr(listOf(pol(cena = 10_000)), h(10_000), h(4_000)).ok()
        c.prodej.zrusQrProdejHotove(r.poradCis).ok()
        val data = c.dataTrzeb()
        assertEquals(3, data.size)
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore // iOS zálohu nemá
        val t2 = novyTelefonProdukce(o.hodiny.cas)
        try {
            val c2 = t2.obnovAOtevri(zip)
            assertEquals(emptyList(), c2.zaplaceneQrPoObnove().map { it.poradCis })
            assertEquals(emptyList(), c2.karty())
            c2.zvolPoObnove("po obnově")
            assertEquals(data, c2.dataTrzeb())
            assertEquals(ProdejVysledek.UzVyrizeno(null), c2.prodej.odmitniPropadlouQrProdejHotove(porad))
            assertEquals(ProdejVysledek.RezervaceNeplatna, c2.prodej.zrusQrProdejHotove(r.poradCis))
            assertEquals(ProdejVysledek.RezervaceNeplatna, c2.prodej.zaevidujQrPoObnove(porad))
            c2.prodejPoPotvrzeni("po obnově")
            assertEquals(4, c2.dataTrzeb().size)
            overInvariantRady(c2.driver)
            c2.zavri()
        } finally {
            platforma.smaz(t2.adresar)
        }
    }
}
