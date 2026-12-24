package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.pozadi.ZaznamOznameni.Volani
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Doplněk k `ObsluhaUlohyTest` (docs/52 kap. 4.5): výjimky mimo otevření (Koin, plánovač, zrušení korutiny), limit
 * vyčerpaný otevřením, plán po chybě dávky, oznámení v PRODUKCI po dávce a vypršení během otevření.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ObsluhaUlohyDoplnekTest {
    private val ted = 1_000_000L

    private class Sestava(
        povolene: Set<EetEnvironment> = setOf(PG),
        db: PovolenaDb? = DB_PG,
        val ulohy: ZaznamUloh = ZaznamUloh(),
        var sonda: Boolean? = true,
        ted: Long,
        zdroj: ((KontextUlohy) -> KontextUlohy?)? = null,
        otevreni: suspend () -> OtevreniProUlohu = { OtevreniProUlohu.Trvale },
    ) {
        val oznameni = ZaznamOznameni()
        var mono = 0L
        val planovac = PlanovacBgTask(ulohy, oznameni, povolene, { ted }, { false }, null)
        val k = FakeKontext(planovac, db, otevreni)
        var sondaVolana = 0
        val obsluha = ObsluhaUlohy(
            zdroj = ZdrojKontextuUlohy { zdroj?.invoke(k) ?: k },
            ulohy = ulohy,
            sonda = {
                sondaVolana++
                sonda
            },
            monoMs = { mono },
            logger = null,
        )
        val dokonceni = FakeDokonceni()
    }

    /** K4: výjimka už při čtení grafu Koinu (před jakoukoli kontrolou) → právě jedno `setTaskCompleted`. */
    @Test
    fun vyjimkaZKoinuDokonciJednou() = runTest {
        val s = Sestava(ted = ted, zdroj = { error("koin") })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertEquals(0, s.sondaVolana, "po výjimce z grafu se dál nepokračuje")
        assertEquals(0, s.k.otevrena)
        assertTrue(s.ulohy.odeslano.isEmpty())
    }

    /** Zrušení korutiny uvnitř dávky se propaguje (nepohltí se), `finally` přesto ohlásí konec právě jednou. */
    @Test
    fun zruseniKorutinySePropagujeADokonciJednou() = runTest {
        val f = FakeFronta()
        f.vyjimka = CancellationException("zrušeno")
        val s = Sestava(ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        assertFailsWith<CancellationException> { s.obsluha.obsluz(DruhUlohy.ZPRACOVANI, s.dokonceni.uloha) }
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.ulohy.odeslano.isEmpty(), "po zrušení se nic neplánuje")
    }

    /** Selhání systémového plánovače (výjimka) ve větvi K1 úlohu neshodí: dokončí se právě jednou. */
    @Test
    fun vyjimkaPlanovaceUlohVeVetviK1DokonciJednou() = runTest {
        val hazi = object : PlanovacUlohIos by ZaznamUloh() {
            override fun odesli(druh: DruhUlohy, zaS: Long): Boolean = error("submit")
        }
        val s = Sestava(ted = ted, sonda = false)
        val o = ObsluhaUlohy(
            zdroj = ZdrojKontextuUlohy {
                FakeKontext(PlanovacBgTask(hazi, s.oznameni, setOf(PG), { ted }, { false }, null))
            },
            ulohy = hazi,
            sonda = { false },
            monoMs = { 0 },
            logger = null,
        )
        o.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
    }

    /**
     * Otevření DB vyčerpá celý rozpočet (25 s): dávka dostane **konečný** nekladný limit (nesmí to být `null` = bez
     * limitu), takže `core` žádnou výměnu nezačne.
     */
    @Test
    fun otevreniPresLimitPredaKonecnyNekladnyZbytek() = runTest {
        val f = FakeFronta()
        lateinit var s: Sestava
        s = Sestava(ted = ted, otevreni = {
            s.mono += 30_000
            OtevreniProUlohu.Ok(f)
        })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        val limit = assertNotNull(f.volani.single().second, "limit nesmí být null (bez limitu)")
        assertTrue(limit.isFinite() && limit <= Duration.ZERO, "limit $limit")
        assertEquals((-5).seconds, limit)
        assertEquals(listOf(true), s.dokonceni.konce)
    }

    /** Chyba dávky: další průchod za 1 min + rezerva popředí (2 min) – nad 60 s jen OBNOVA (bez ZPRACOVANI). */
    @Test
    fun chybaDavkyNaplanujeJenObnovuZaDveMinuty() = runTest {
        val f = FakeFronta()
        f.vysledek = VysledekDavky.Chyba("x")
        val s = Sestava(ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.ZPRACOVANI, s.dokonceni.uloha)
        assertEquals(listOf(DruhUlohy.OBNOVA to 120L), s.ulohy.odeslano)
        assertEquals(listOf(true), s.dokonceni.konce)
    }

    /** Ostatní výsledky dávky (backoff, odemčení, odmítnutí, neaktivní) plánuje jen `core`. */
    @Test
    fun ostatniVysledkyDavkyNeplanujiNic() = runTest {
        for (v in listOf(
            VysledekDavky.Backoff(60_000),
            VysledekDavky.CekaNaOdemceni,
            VysledekDavky.KonecPoOdmitnuti,
        )) {
            val f = FakeFronta()
            f.vysledek = v
            val s = Sestava(ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
            s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
            assertTrue(s.ulohy.odeslano.isEmpty(), "$v: ${s.ulohy.odeslano}")
            assertEquals(listOf(true), s.dokonceni.konce, "$v")
        }
    }

    /** PRODUKCE (až ji PR C povolí): po dávce se „lhůta končí“ přepočítá z `nejstarsiCeka` + 40 h. */
    @Test
    fun produkcePoDavcePrepocitaLhutu() = runTest {
        val f = FakeFronta(stavFronty(2, nejstarsi = ted - 3_600))
        val s = Sestava(povolene = setOf(PROD), db = DB_PROD, ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals<List<Volani>>(
            listOf(Volani.Naplanuj(PROD, DruhOznameni.LHUTA, 40L * 3_600 - 3_600)),
            s.oznameni.volani,
        )
        assertEquals(listOf(true), s.dokonceni.konce)
    }

    /** PRODUKCE: dávka frontu vyprázdnila → připomínka i „lhůta končí“ se zruší (P8), R7 zůstává na `core`. */
    @Test
    fun produkcePrazdnaFrontaPoDavceZrusiPripominky() = runTest {
        val f = FakeFronta(stavFronty(1))
        val s = Sestava(povolene = setOf(PROD), db = DB_PROD, ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        // dávka odešle vše: stav po dávce je prázdný
        val brana = CompletableDeferred<VysledekDavky>()
        f.brana = brana
        val job = launch { s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha) }
        runCurrent()
        f.stav.value = stavFronty(0)
        brana.complete(VysledekDavky.Hotovo)
        advanceUntilIdle()
        assertTrue(job.isCompleted)
        assertEquals(
            setOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA), Volani.Zrus(PROD, DruhOznameni.LHUTA)),
            s.oznameni.volani.toSet(),
        )
        assertTrue(s.oznameni.zrusene(DruhOznameni.R7).isEmpty(), "R7 ruší jen core (odložené DB, R7)")
    }

    /**
     * Vypršení během otevírání DB: `dokonci(false)` hned, otevření se nezruší, ale **dávka se už nespustí** (systém
     * čas vzal) – úloha se jen znovu naplánuje (O3, K1).
     */
    @Test
    fun vypreniBehemOtevreniDavkuNespustiAZnovuNaplanuje() = runTest {
        val f = FakeFronta()
        val otevreno = CompletableDeferred<Unit>()
        val s = Sestava(ted = ted, otevreni = {
            otevreno.await()
            OtevreniProUlohu.Ok(f)
        })
        val job = launch { s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha) }
        runCurrent()
        assertEquals(1, s.k.otevrena)
        s.dokonceni.uloha.dokonci(false) // expirationHandler
        assertEquals(listOf(false), s.dokonceni.konce)
        assertTrue(job.isActive)
        otevreno.complete(Unit)
        advanceUntilIdle()
        assertTrue(f.volani.isEmpty(), "dávka se po vypršení nespustí: ${f.volani}")
        assertEquals(listOf(DruhUlohy.OBNOVA to 900L, DruhUlohy.ZPRACOVANI to 900L), s.ulohy.odeslano)
        assertEquals(listOf(false), s.dokonceni.konce, "setTaskCompleted právě jednou")
        assertTrue(job.isCompleted)
    }

    /**
     * O1 (K-D1): po novém otevření DB nese `stav` ještě `POCATECNI` (`prepocteno = false`, `nejstarsiCeka = null`)
     * a přepočet doběhne až po návratu ze `zpracuj`. Obsluha rozhoduje podle čerstvého stavu (`aktualniStav`): lhůta
     * 40 h ani připomínka se nezruší, lhůta se naplánuje.
     */
    @Test
    fun poDavceRozhodujeCerstvyStavLhutaSeNezrusi() = runTest {
        val f = FakeFronta(StavFronty.POCATECNI)
        f.stavPoPrepoctu = stavFronty(1, nejstarsi = ted - 3_600)
        val s = Sestava(povolene = setOf(PROD), db = DB_PROD, ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(1, f.aktualnich)
        assertTrue(s.oznameni.volani.none { it is Volani.Zrus }, "${s.oznameni.volani}")
        assertEquals(
            listOf(Volani.Naplanuj(PROD, DruhOznameni.LHUTA, 40L * 3_600 - 3_600)),
            s.oznameni.naplanovano(DruhOznameni.LHUTA),
        )
        assertEquals(listOf(true), s.dokonceni.konce)
    }

    /** O1: přepočet po dávce neproběhl (`prepocteno = false`) → oznámení se neruší ani neplánují. */
    @Test
    fun bezPrepoctuPoDavceSeOznameniNemeni() = runTest {
        val f = FakeFronta(StavFronty.POCATECNI)
        val s = Sestava(povolene = setOf(PROD), db = DB_PROD, ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertTrue(s.oznameni.volani.isEmpty(), "${s.oznameni.volani}")
        assertEquals(listOf(true), s.dokonceni.konce)
    }

    /** O1: `setTaskCompleted` až po zadání oznámení (jinak by systém proces uspal dřív). */
    @Test
    fun dokonceniCekaNaZadaniOznameni() = runTest {
        val f = FakeFronta(stavFronty(1, nejstarsi = ted - 3_600))
        val s = Sestava(povolene = setOf(PROD), db = DB_PROD, ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        val brana = CompletableDeferred<Unit>()
        s.oznameni.brana = brana
        val job = launch { s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha) }
        runCurrent()
        assertTrue(s.dokonceni.konce.isEmpty(), "oznámení se ještě zadávají")
        brana.complete(Unit)
        runCurrent()
        assertEquals(listOf(true), s.dokonceni.konce)
        assertEquals(1, s.oznameni.pockano)
        assertTrue(job.isCompleted)
    }

    /** O1: systém oznámení neodpovídá → úloha se dokončí nejpozději po stropu. */
    @Test
    fun dokonceniNejpozdejiPoStropuOznameni() = runTest {
        val f = FakeFronta(stavFronty(1, nejstarsi = ted - 3_600))
        val s = Sestava(povolene = setOf(PROD), db = DB_PROD, ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        s.oznameni.brana = CompletableDeferred()
        val job = launch { s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha) }
        advanceTimeBy(STROP_OZNAMENI.inWholeMilliseconds - 1)
        runCurrent()
        assertTrue(s.dokonceni.konce.isEmpty())
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(job.isCompleted)
    }

    /** Pořadí kontrol: bez PLNY DB se úlohy zruší i při sondě `false` (ne znovu naplánují). */
    @Test
    fun bezPlneDbPredSondouFalse() = runTest {
        val s = Sestava(db = null, sonda = false, ted = ted)
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(1, s.ulohy.zruseno)
        assertTrue(s.ulohy.odeslano.isEmpty())
        assertEquals(0, s.sondaVolana)
        assertEquals(listOf(false), s.dokonceni.konce)
    }

    /** Sonda se ptá právě jednou a jen po kontrole grafu a DB. */
    @Test
    fun sondaSeVolaPraveJednou() = runTest {
        val f = FakeFronta()
        val s = Sestava(ted = ted, sonda = true, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(1, s.sondaVolana)
        assertEquals(1, s.k.otevrena)
    }

    /** K1 jen pro povolenou DB: sonda `false` u PRODUKCE mimo `povolene` se úloha zruší, nic se nenaplánuje. */
    @Test
    fun produkceMimoPovoleneSeZnovuNeplanujeIPriSondeFalse() = runTest {
        val s = Sestava(povolene = setOf(PG), db = DB_PROD, sonda = false, ted = ted)
        s.obsluha.obsluz(DruhUlohy.ZPRACOVANI, s.dokonceni.uloha)
        assertTrue(s.ulohy.odeslano.isEmpty())
        assertEquals(1, s.ulohy.zruseno)
        assertEquals(listOf(false), s.dokonceni.konce)
        assertTrue(s.oznameni.volani.isEmpty())
    }

    /** PRODUKCE: čeká se na oznámení (nejvýš `STROP_OZNAMENI`), rozpočet dávky je o něj kratší; PG ne. */
    @Test
    fun rozpocetDavkyVProdukciJeOStropOznameniKratsi() = runTest {
        for ((druh, limit) in listOf(DruhUlohy.OBNOVA to 25.seconds, DruhUlohy.ZPRACOVANI to 180.seconds)) {
            val fp = FakeFronta()
            val prod = Sestava(povolene = setOf(PROD), db = DB_PROD, ted = ted, otevreni = { OtevreniProUlohu.Ok(fp) })
            prod.obsluha.obsluz(druh, prod.dokonceni.uloha)
            assertEquals(limit - STROP_OZNAMENI, fp.volani.single().second, "PRODUKCE ${druh.name}")

            val fg = FakeFronta()
            val pg = Sestava(ted = ted, otevreni = { OtevreniProUlohu.Ok(fg) })
            pg.obsluha.obsluz(druh, pg.dokonceni.uloha)
            assertEquals(limit, fg.volani.single().second, "PG ${druh.name}")
        }
    }

    /** O4 + O9: výjimka po dávce nepřepíše kratší plán, který `core` zadal během dávky. */
    @Test
    fun vyjimkaPoDavceNeprepiseKratsiPlanJadra() = runTest {
        lateinit var s: Sestava
        val f = FakeFronta()
        f.vyjimka = IllegalStateException("x")
        f.priZpracuj = { s.planovac.naplanuj(PG, 5.seconds) }
        s = Sestava(ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertEquals(listOf(DruhUlohy.OBNOVA to 5L, DruhUlohy.ZPRACOVANI to 5L), s.ulohy.odeslano)
    }

    /** Bez kratšího plánu `core` zůstává O4: obě úlohy za 15 min. */
    @Test
    fun vyjimkaPoDavceBezPlanuJadraNaplanujeObeZa15Min() = runTest {
        val f = FakeFronta()
        f.vyjimka = IllegalStateException("x")
        val s = Sestava(ted = ted, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.ZPRACOVANI, s.dokonceni.uloha)
        assertEquals(listOf(DruhUlohy.OBNOVA to 900L, DruhUlohy.ZPRACOVANI to 900L), s.ulohy.odeslano)
    }
}
