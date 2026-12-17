@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.overInvariantRady
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.export.parsujCsv
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.fronta.docasna
import cz.ok3nko.pokladna.core.fronta.odmitnuto
import cz.ok3nko.pokladna.core.fronta.pocet
import cz.ok3nko.pokladna.core.fronta.pokusy
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.fronta.udalostiTypu
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.StavRady
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Doplněk testů vratky bez vazby (docs/38 kap. 6, tester C3): opakování po dočasné chybě a odmítnutí FS (Data beze
 * změny, nové UUID, `prvni_zaslani = 0`), PRODUKCE (B-2 ve frontě, stav řady v trezoru, zrušení volajícího), hranice
 * budoucího čísla v PLAYGROUNDu (trezor se nepoužije), přelom roku v pražském čase, souběh s prodejem, hranice částek,
 * `posledniTrzba` a průběžný export.
 */
class VratkaBezVazbyDoplnekTest {

    private suspend fun PokladnaCore.vratka(
        castka: Long = 1_000,
        zpusob: ZpusobVraceni = ZpusobVraceni.HOTOVE,
        duvod: DuvodBezVazby = DuvodBezVazby.PRODEJ_NEDOSTUPNY,
        puvodni: String? = null,
    ) = prodej.vratkaBezVazby(h(castka), zpusob, duvod, puvodni)

    private fun PokladnaCore.dataXml(id: Long): String =
        assertNotNull(driver.dotazString("SELECT data_xml FROM trzba WHERE id = $id"))

    // --- opakování a odmítnutí FS (CLAUDE.md: Data jednou, opakování = nové UUID, prvni_zaslani = false) ---

    /**
     * Kód −1 v prvním pokusu, kód 8 v opakování, pak přijetí: tři zprávy se stejnými Daty (bajtově jako v DB, se
     * záporným `celk_trzba`), tři různá UUID, `prvni_zaslani` jen u prvního; Data v DB se nezměnila.
     */
    @Test
    fun opakovaniPoDocasneChybe() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.skript(docasna(-1), docasna(8), prijatoPg())
        val v = realne { c.vratka(1_234, duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "Cizi-7").ok() }
        cekejNa { c.pokusy() == listOf("DOCASNA_CHYBA||-1|1") }
        val data = c.dataXml(v.id.hodnota)
        assertTrue(data.contains(" celk_trzba=\"-12.34\""), data)
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(listOf("DOCASNA_CHYBA||-1|1", "DOCASNA_CHYBA||8|0"), c.pokusy())
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(listOf("DOCASNA_CHYBA||-1|1", "DOCASNA_CHYBA||8|0", "PRIJATO|||0"), c.pokusy())
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        val z = f.odesilac.odeslane.load()
        assertEquals(listOf(true, false, false), z.map { it.prvniZaslani })
        assertEquals(3, z.map { it.uuidZpravy }.toSet().size, "každé odeslání má nové UUID")
        assertEquals(
            z.map { it.uuidZpravy },
            c.driver.radky("SELECT uuid_zpravy FROM pokus_odeslani ORDER BY id", 1),
        )
        assertEquals(List(3) { data }, f.odesilac.pripravene.load().map { it.second }, "Data se při opakování nemění")
        assertEquals(data, c.dataXml(v.id.hodnota))
        overInvariantRady(c.driver)
    }

    /** Kód 2 v prvním pokusu → `ODMITNUTA`; `znovuZaradit` (zásah) odešle stejná Data s novým UUID a `prvni = 0`. */
    @Test
    fun odmitnutiAZnovuzarazeni() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.skript(odmitnuto(2), prijatoPg())
        val v = realne { c.vratka(500, ZpusobVraceni.PREVOD, puvodni = "2610000123").ok() }
        cekejNa { c.stavyTrzeb() == listOf("ODMITNUTA") }
        assertEquals(listOf("ODMITNUTO||2|1"), c.pokusy())
        val data = c.dataXml(v.id.hodnota)
        assertEquals(ZasahVysledek.Ok, realne { c.fronta.znovuZaradit(v.id) })
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals(listOf("ODMITNUTO||2|1", "PRIJATO|||0"), c.pokusy())
        assertTrue(c.udalostiTypu("ZASAH_ODMITNUTA").single().startsWith("trzba=${v.id.hodnota};pokus="))
        val z = f.odesilac.odeslane.load()
        assertEquals(listOf(true, false), z.map { it.prvniZaslani })
        assertTrue(z[0].uuidZpravy != z[1].uuidZpravy)
        assertEquals(listOf(data, data), f.odesilac.pripravene.load().map { it.second })
        // sloupce vazby zásah nemění
        assertEquals(
            listOf("STORNO|-500|0|-500|∅|PRODEJ_NEDOSTUPNY|2610000123"),
            c.driver.radky(
                "SELECT typ, celk_trzba, castka_hotove, castka_qr, puvodni_trzba_id, duvod_bez_vazby, " +
                    "puvodni_porad_cis FROM trzba",
                7,
            ),
        )
    }

    // --- PRODUKCE ---

    /**
     * PRODUKCE (Z = 1) po otevření brány B-2 (fáze 5): vratka vznikne v řadě `271…`, stav řady se zapíše do trezoru
     * a první pokus ji odešle. Fake odpověď nemá ověřený podpis FS → `PODPIS_NEOVEREN`, tržba čeká (fail-closed).
     */
    @Test
    fun produkceVznikneAOdesleSe() = sCore { a ->
        val f = FrontaTest(a, EetEnvironment.PRODUKCE)
        val c = f.otevri(trzeb = 0)
        val p = realne { c.prodej.prodejHotove(emptyList(), h(2_000)).ok() }
        val v = realne { c.vratka(700, duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "A-1").ok() }
        assertEquals(listOf("2710000001", "2710000002"), listOf(p.poradCis, v.poradCis))
        val pokusVratky = "SELECT count(*) FROM pokus_odeslani WHERE trzba_id = ${v.id.hodnota} " +
            "AND stav = 'NEPLATNA_ODPOVED' AND duvod = 'PODPIS_NEOVEREN'"
        cekejNa { c.pocet(pokusVratky) >= 1L }
        assertTrue(f.odesilac.pripravene.load().any { it.second.contains(" celk_trzba=\"-7.00\"") })
        assertTrue(c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isEmpty())
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
        realne { c.stavRady.dokonci() }
        cekejNa { f.o.trezor.stavy[PROD]?.toList()?.contains(StavRady(2027, 1, 2)) == true }
        assertTrue(c.dataXml(v.id.hodnota).contains(" celk_trzba=\"-7.00\""))
        overInvariantRady(c.driver)
    }

    /**
     * Zrušení volajícího během vratky v PRODUKCI (kap. 3.2): vratka existuje, `posledniTrzba` ji vrátí (typ STORNO,
     * záporné celkem) – UI na tom staví obnovu po ztraceném výsledku; stav řady se po commitu zapíše do trezoru.
     */
    @Test
    fun zruseniBehemVratkyVProdukci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val pred = c.prodej.prodejHotove(emptyList(), h(4_500)).ok()
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        c.sestavData = { p, porad, t, celk ->
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // transakce stojí, dokud test volajícího nezruší
            }
            DataTrzby.sestav(p, porad, t, celk)
        }
        var vysledek: ProdejVysledek<*>? = null
        val job = launch(Dispatchers.Default) {
            vysledek = c.prodej.vratkaBezVazby(h(4_500), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, "X")
        }
        cekejNa { uvnitr.load() }
        job.cancel()
        pust.store(true)
        realne { job.join() }
        assertTrue(job.isCancelled)
        assertNull(vysledek, "výsledek se ztratí, vratka ne")
        val s = assertNotNull(c.prodej.posledniTrzba().ok())
        assertTrue(s.id != pred.id)
        assertEquals("2710000002", s.poradCis)
        assertEquals(TypTrzby.STORNO, s.typ)
        assertEquals(-4_500L, s.celkem.hodnota)
        assertEquals(
            listOf("∅|JINE_ZARIZENI|X"),
            c.driver.radky(
                "SELECT puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis FROM trzba WHERE id = ${s.id.hodnota}",
                3,
            ),
        )
        realne { c.stavRady.dokonci() }
        cekejNa { o.trezor.stavy[PROD]?.toList()?.contains(StavRady(2027, 1, 2)) == true }
        overInvariantRady(c.driver)
    }

    // --- budoucí číslo vlastní řady ---

    /**
     * PLAYGROUND (Z = 0; stav řady v trezoru pro Z = 0 neexistuje – `StavRady` jen Z 1–9): hranice se posouvá s DB.
     * max řady (prodej) → `PRODEJ_V_POKLADNE`, max + 1 a vzdálené pořadí → `PuvodniCislo`; vratka s číslem jiného Z
     * max posune: její vlastní číslo → `CISLO_TETO_POKLADNY`, další → `PuvodniCislo`. Odmítnutí číslo nespotřebuje.
     */
    @Test
    fun playgroundHraniceMaxima() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val p2 = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val chyba = ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
        for (porad in listOf("2700000003", "2700000050", "2709999999")) {
            assertEquals(chyba, c.vratka(puvodni = porad), porad)
        }
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, p2.id),
            c.vratka(puvodni = "2700000002"),
            "max řady je prodej",
        )
        val v = c.vratka(puvodni = "2710000003").ok()
        assertEquals("2700000003", v.poradCis, "odmítnutí číslo nespotřebovala")
        assertEquals(ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY), c.vratka(puvodni = "2700000003"))
        assertEquals(chyba, c.vratka(puvodni = "2700000004"))
        assertEquals(3L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"))
        overInvariantRady(c.driver)
    }

    /**
     * PRODUKCE (Z = 1), trezor drží krok s DB (stav zapisovaný během běhu): max řady → `PRODEJ_V_POKLADNE` nebo
     * `CISLO_TETO_POKLADNY`, max + 1 → `PuvodniCislo` (i po vratce, která max posune); jiné Z téhož roku projde.
     */
    @Test
    fun produkceHraniceSeStavemZBehu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        assertEquals("2710000001", p.poradCis)
        val chyba = ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
        assertEquals(chyba, c.vratka(puvodni = "2710000002"))
        assertEquals(ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, p.id), c.vratka(puvodni = "2710000001"))
        val v = c.vratka(puvodni = "2700000009").ok()
        assertEquals("2710000002", v.poradCis)
        assertEquals(ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY), c.vratka(puvodni = "2710000002"))
        assertEquals(chyba, c.vratka(puvodni = "2710000003"))
        overInvariantRady(c.driver)
    }

    // --- časová pásma: rok řady podle Prahy ---

    /**
     * Přelom roku v SEČ: 1. 1. 2028 00:30 v Praze je v UTC ještě 2027. Rok řady (a tím „budoucí vlastní číslo“) se
     * bere podle Prahy jako přidělení: `2800000001` je budoucí (vratka by ho sama dostala), `2700000002` z loňské řady
     * budoucí není (loňská řada už nic nevydá) a projde; loňský prodej této DB → `PRODEJ_V_POKLADNE`.
     */
    @Test
    fun prelomRokuPodlePrahy() = sCore { adresar ->
        val o = Otevirac(adresar, FakeHodiny(EetFormat.parseDateTime("2027-12-31T23:59:00+01:00")!!))
        val c = o.prodejni()
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        assertEquals("2700000001", p.poradCis)
        o.hodiny.cas = EetFormat.parseDateTime("2028-01-01T00:30:00+01:00")!!
        assertEquals(1_830_295_800L, o.hodiny.cas, "2027-12-31T23:30:00Z")
        assertEquals(ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo), c.vratka(puvodni = "2800000001"))
        assertEquals(ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, p.id), c.vratka(puvodni = "2700000001"))
        val v = c.vratka(puvodni = "2700000002").ok()
        assertEquals("2800000001", v.poradCis)
        val data = c.dataXml(v.id.hodnota)
        assertTrue(data.contains(" dat_trzby=\"2028-01-01T00:30:00+01:00\""), data)
        assertTrue(data.contains(" porad_cis=\"2800000001\""), data)
        overInvariantRady(c.driver)
    }

    // --- souběh ---

    /** Souběh 20 prodejů a 20 vratek: všechna čísla jedinečná a souvislá (1–40), účel podle druhu, invariant řady. */
    @Test
    fun soubehSProdejem() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val v = realne(timeout = kotlin.time.Duration.parse("60s")) {
            coroutineScope {
                (1..40).map { i ->
                    async(Dispatchers.Default) {
                        if (i % 2 == 0) {
                            c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
                        } else {
                            c.vratka(100L + i, duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "C-$i").ok()
                        }
                    }
                }.awaitAll()
            }
        }
        assertEquals((1..40L).map { "270" + it.toString().padStart(7, '0') }.toSet(), v.map { it.poradCis }.toSet())
        assertEquals(20, v.count { it.typ == TypTrzby.STORNO })
        assertEquals(
            listOf("HOTOVE|20", "STORNO|20"),
            c.driver.radky("SELECT ucel, count(*) FROM cislo_dokladu GROUP BY ucel ORDER BY ucel", 2),
        )
        assertEquals(20L, c.driver.dotazLong("SELECT count(*) FROM trzba WHERE duvod_bez_vazby = 'JINE_ZARIZENI'"))
        overInvariantRady(c.driver)
    }

    /**
     * Souběh vratky s budoucím vlastním číslem a prodejů, které to číslo vydají: kontrola běží v zápisové transakci,
     * výsledek je buď `PuvodniCislo` (číslo ještě nevydané), nebo `PRODEJ_V_POKLADNE` (už ho má prodej) – nikdy Ok.
     */
    @Test
    fun soubehBudoucihoCislaSProdeji() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val ocekavane = setOf<ProdejVysledek<*>>(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo),
            ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE),
        )
        for (kolo in 0 until 5) {
            val cil = "270" + (kolo * 8L + 4).toString().padStart(7, '0')
            val vysledky = realne(timeout = kotlin.time.Duration.parse("60s")) {
                coroutineScope {
                    val prodeje = (1..8).map {
                        async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
                    }
                    val vratky = (1..3).map { async(Dispatchers.Default) { c.vratka(puvodni = cil) } }
                    prodeje.awaitAll()
                    vratky.awaitAll()
                }
            }
            // PRODEJ_V_POKLADNE nese id prodeje, které se v souběhu předem nezná – porovnává se důvod
            val bezId = vysledky.map { if (it is ProdejVysledek.StornoNelze) it.copy(prodej = null) else it }
            assertTrue(bezId.all { it in ocekavane }, "$cil: $vysledky")
        }
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba WHERE typ = 'STORNO'"))
        assertEquals(40L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"))
        overInvariantRady(c.driver)
    }

    // --- částky, vazba, poslední tržba ---

    /** Hranice částky: 1 haléř a maximum → `celk_trzba` v Datech `-0.01` a `-99999999.99` (bez zaokrouhlení). */
    @Test
    fun hraniceCastky() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val v1 = c.vratka(1, ZpusobVraceni.HOTOVE).ok()
        val vMax = c.vratka(ValidaceProdeje.MAX_CASTKA, ZpusobVraceni.PREVOD).ok()
        assertEquals(-1L, v1.celkem.hodnota)
        assertEquals(-ValidaceProdeje.MAX_CASTKA, vMax.celkem.hodnota)
        assertTrue(c.dataXml(v1.id.hodnota).contains(" celk_trzba=\"-0.01\""))
        assertTrue(c.dataXml(vMax.id.hodnota).contains(" celk_trzba=\"-99999999.99\""))
        assertEquals(
            listOf("-1|-1|0", "-9999999999|0|-9999999999"),
            c.driver.radky("SELECT celk_trzba, castka_hotove, castka_qr FROM trzba ORDER BY id", 3),
        )
        overInvariantRady(c.driver)
    }

    /**
     * Vratka bez vazby je STORNO: stornovat ji nelze (`NENI_PRODEJ`), `posledniTrzba` ji vrací s typem a záporným
     * celkem; dvě vratky ke stejnému cizímu číslu (částečné vrácení) projdou – číslo cizí pokladny se nehlídá.
     */
    @Test
    fun stornoVratkyPosledniTrzbaADvojiCislo() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(emptyList(), h(5_000)).ok()
        val v1 = c.vratka(300, duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "P2-15").ok()
        val posledni = assertNotNull(c.prodej.posledniTrzba().ok())
        assertEquals(v1.id, posledni.id)
        assertEquals(v1.poradCis, posledni.poradCis)
        assertEquals(TypTrzby.STORNO, posledni.typ)
        assertEquals(-300L, posledni.celkem.hodnota)
        assertEquals(v1.datTrzby, posledni.datTrzby)
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.NENI_PRODEJ),
            c.prodej.storno(v1.id, h(100), ZpusobVraceni.HOTOVE),
        )
        val v2 = c.vratka(200, duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "P2-15").ok()
        assertEquals(v2.id, assertNotNull(c.prodej.posledniTrzba().ok()).id)
        assertEquals(
            2L,
            c.driver.dotazLong("SELECT count(*) FROM trzba WHERE puvodni_porad_cis = 'P2-15' AND typ = 'STORNO'"),
        )
        overInvariantRady(c.driver)
    }

    // --- export ---

    /**
     * Průběžný export: vratky vzniklé službou mají v CSV `typ_trzby = STORNO`, `ucel = STORNO`, zápornou částku
     * v hotovosti nebo převodu, důvod a číslo původního dokladu; číslo s `;` (platný znak XSD) je jedno pole.
     */
    @Test
    fun prubeznyExport() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val od = o.hodiny.cas
        c.prodej.prodejHotove(emptyList(), h(5_000)).ok()
        o.hodiny.posun(60)
        c.vratka(1_234, ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, "A;B,C 1").ok()
        c.vratka(500, ZpusobVraceni.PREVOD, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123").ok()
        c.vratka(7, ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY).ok()
        val s = SbirkaCile()
        assertTrue(c.export.zapisObdobi(od, o.hodiny.cas + 1, s) is ExportVysledek.Ok<Unit>)
        val r = parsujCsv(s.bajty).typ("CISLO")
        assertEquals(listOf("2700000001", "2700000002", "2700000003", "2700000004"), r.map { it["porad_cis"] })
        assertEquals(listOf("PRODEJ", "STORNO", "STORNO", "STORNO"), r.map { it["typ_trzby"] })
        assertEquals(listOf("HOTOVE", "STORNO", "STORNO", "STORNO"), r.map { it["ucel"] })
        assertEquals(listOf("50,00", "-12,34", "-5,00", "-0,07"), r.map { it["celk_trzba_kc"] })
        assertEquals(listOf("50,00", "-12,34", "0,00", "-0,07"), r.map { it["hotove_kc"] })
        assertEquals(listOf("0,00", "0,00", "-5,00", "0,00"), r.map { it["prevod_kc"] })
        assertEquals(listOf(null, "A;B,C 1", "2610000123", null), r.map { it["puvodni_porad_cis"] })
        assertEquals(
            listOf(null, "JINE_ZARIZENI", "PRODEJ_NEDOSTUPNY", "PRODEJ_NEDOSTUPNY"),
            r.map { it["duvod_bez_vazby"] },
        )
    }
}
