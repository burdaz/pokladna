package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Obsluha úlohy `BGTaskScheduler` (docs/52 kap. 4.5, 4.9): pořadí kontrol, sonda `false`/`null`, znovu naplánování bez
 * DB (K1), blokace a nepovolená DB (E8), `try/finally` (K4) a vypršení, které dávku neruší (D1).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ObsluhaUlohyTest {
    private class Sestava(
        val db: cz.ok3nko.pokladna.prostredi.PovolenaDb? = DB_PG,
        var sonda: Boolean? = true,
        kontext: Boolean = true,
        otevreni: suspend () -> OtevreniProUlohu = { OtevreniProUlohu.Trvale },
    ) {
        val ulohy = ZaznamUloh()
        val oznameni = ZaznamOznameni()
        var mono = 0L
        val planovac = PlanovacBgTask(ulohy, oznameni, setOf(PG), { 1_000_000L }, { false }, null)
        val k = FakeKontext(planovac, db, otevreni)
        val sondaVolana = mutableListOf<Boolean?>()
        val obsluha = ObsluhaUlohy(
            zdroj = ZdrojKontextuUlohy { if (kontext) k else null },
            ulohy = ulohy,
            sonda = { sonda.also { sondaVolana += it } },
            monoMs = { mono },
            logger = null,
        )
        val dokonceni = FakeDokonceni()

        /** Naplánováno po neotevření DB: OBNOVA i ZPRACOVANI za 15 min (K1). */
        fun znovuNaplanovano() = ulohy.odeslano ==
            listOf(DruhUlohy.OBNOVA to 900L, DruhUlohy.ZPRACOVANI to 900L)
    }

    @Test
    fun bezGrafuKoinNeboPoBlokaciSeUlohyRusi() = runTest {
        val s = Sestava(kontext = false)
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(1, s.ulohy.zruseno)
        assertEquals(listOf(false), s.dokonceni.konce)
        assertTrue(s.ulohy.odeslano.isEmpty(), "nic se neplánuje")
        assertEquals(0, s.k.otevrena)
        assertTrue(s.sondaVolana.isEmpty(), "sonda až po kontrole grafu a DB (bez I/O)")
    }

    @Test
    fun zadnaPlnaDbZrusiUlohy() = runTest {
        val s = Sestava(db = null)
        s.obsluha.obsluz(DruhUlohy.ZPRACOVANI, s.dokonceni.uloha)
        assertEquals(1, s.ulohy.zruseno)
        assertEquals(listOf(false), s.dokonceni.konce)
        assertTrue(s.ulohy.odeslano.isEmpty())
    }

    /** E8: PRODUKCE v release s `produkcePovolena = false` není v `povolene`: zrusVse, nic neplánovat. */
    @Test
    fun nepovolenaDbZrusiUlohyBezSondyABezOtevreni() = runTest {
        val s = Sestava(db = DB_PROD, sonda = false)
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(1, s.ulohy.zruseno)
        assertEquals(listOf(false), s.dokonceni.konce)
        assertTrue(s.ulohy.odeslano.isEmpty(), "ani znovuPoNeotevreni")
        assertEquals(0, s.k.otevrena)
        assertTrue(s.sondaVolana.isEmpty(), "pořadí: povolená DB před sondou")
    }

    @Test
    fun sondaFalseKonciBezOtevreniAZnovuNaplanuje() = runTest {
        val s = Sestava(sonda = false)
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertEquals(0, s.k.otevrena, "DB se neotevírá")
        assertTrue(s.znovuNaplanovano(), "K1: OBNOVA i ZPRACOVANI za 15 min: ${s.ulohy.odeslano}")
        assertEquals(0, s.ulohy.zruseno)
    }

    /** O-2: sonda `null` neznamená „zamčeno“, obsluha pokračuje do otevření. */
    @Test
    fun sondaNullPokracujeDoOtevreni() = runTest {
        val f = FakeFronta()
        val s = Sestava(sonda = null, otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(1, s.k.otevrena)
        assertEquals(1, f.volani.size)
        assertEquals(listOf(true), s.dokonceni.konce)
    }

    @Test
    fun nedostupnaDoOdemceniZnovuNaplanuje() = runTest {
        val s = Sestava(otevreni = { OtevreniProUlohu.NedostupnaDoOdemceni })
        s.obsluha.obsluz(DruhUlohy.ZPRACOVANI, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.znovuNaplanovano(), "${s.ulohy.odeslano}")
    }

    @Test
    fun chybaIoZnovuNaplanuje() = runTest {
        val s = Sestava(otevreni = { OtevreniProUlohu.ChybaIo })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.znovuNaplanovano(), "${s.ulohy.odeslano}")
    }

    @Test
    fun trvaleStavyNeplanujiZnovu() = runTest {
        val s = Sestava(otevreni = { OtevreniProUlohu.Trvale })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.ulohy.odeslano.isEmpty(), "poškozenou DB řeší UI v popředí")
        assertEquals(0, s.ulohy.zruseno)
    }

    @Test
    fun davkaSDruhemSpoustecAZbyvajicimLimitem() = runTest {
        for ((druh, spoustec, limit) in listOf(
            Triple(DruhUlohy.OBNOVA, Spoustec.PLAN, 25.seconds),
            Triple(DruhUlohy.ZPRACOVANI, Spoustec.SIT, 3.minutes),
        )) {
            val f = FakeFronta()
            val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
            s.obsluha.obsluz(druh, s.dokonceni.uloha)
            assertEquals<List<Pair<Spoustec, Duration?>>>(listOf(spoustec to limit), f.volani, druh.name)
            assertEquals(listOf(true), s.dokonceni.konce)
        }
    }

    /** Otevření DB se do limitu počítá (docs/52 kap. 4.2). */
    @Test
    fun limitDavkyJeZbytekPoOtevreni() = runTest {
        val f = FakeFronta()
        lateinit var s: Sestava
        s = Sestava(otevreni = {
            s.mono += 2_500
            OtevreniProUlohu.Ok(f)
        })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf<Pair<Spoustec, Duration?>>(Spoustec.PLAN to 22_500.milliseconds), f.volani)
    }

    @Test
    fun poLimituSeDalsiPruchodNaplanujeAPripominkyPrepocitaji() = runTest {
        val f = FakeFronta()
        f.vysledek = VysledekDavky.Limit
        val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        // PLAN_PO_LIMITU 30 s: OBNOVA i ZPRACOVANI (≤ 60 s)
        assertEquals(listOf(DruhUlohy.OBNOVA to 30L, DruhUlohy.ZPRACOVANI to 30L), s.ulohy.odeslano)
        assertEquals(listOf(true), s.dokonceni.konce)
        // PG: oznámení se neplánují
        assertTrue(s.oznameni.volani.isEmpty())
    }

    @Test
    fun uspesnaDavkaBezPlanuNeplanujeNic() = runTest {
        val f = FakeFronta()
        val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertTrue(s.ulohy.odeslano.isEmpty(), "plánuje jen core")
    }

    /** K4: výjimka kdekoli uvnitř → `setTaskCompleted` právě jednou; O4: a úloha se znovu naplánuje. */
    @Test
    fun vyjimkaPriOtevreniDokonciJednouAZnovuNaplanuje() = runTest {
        val s = Sestava(otevreni = { throw IllegalStateException("x") })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.znovuNaplanovano(), "O4: ${s.ulohy.odeslano}")
    }

    @Test
    fun vyjimkaVDavceDokonciJednouAZnovuNaplanuje() = runTest {
        val f = FakeFronta()
        f.vyjimka = IllegalStateException("x")
        val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.ZPRACOVANI, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.znovuNaplanovano(), "O4: ${s.ulohy.odeslano}")
    }

    @Test
    fun vyjimkaVSondeDokonciJednouAZnovuNaplanuje() = runTest {
        val s = Sestava()
        val o = ObsluhaUlohy(
            zdroj = ZdrojKontextuUlohy { s.k },
            ulohy = s.ulohy,
            sonda = { error("sonda") },
            monoMs = { 0 },
            logger = null,
        )
        o.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.znovuNaplanovano(), "O4: ${s.ulohy.odeslano}")
    }

    /** Výjimka před určením prostředí (graf Koinu) se znovu neplánuje: nevíme pro které prostředí. */
    @Test
    fun vyjimkaPredUrcenimProstrediNeplanuje() = runTest {
        val s = Sestava()
        val o = ObsluhaUlohy(
            zdroj = ZdrojKontextuUlohy { error("koin") },
            ulohy = s.ulohy,
            sonda = { true },
            monoMs = { 0 },
            logger = null,
        )
        o.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertTrue(s.ulohy.odeslano.isEmpty())
    }

    /**
     * D1, invariant 3: vypršení úlohy dávku ani HTTP neruší. `expirationHandler` jen ohlásí `dokonci(false)`; dávka
     * běží dál, po jejím konci se `setTaskCompleted` podruhé nevolá a plánování po dávce proběhne.
     *
     * Co se stane s rozběhnutým pokusem (`PRERUSENO`, další pokus s novým `uuid_zpravy` a `prvni_zaslani = false`,
     * stejná Data), ověřuje nad skutečnou `FrontaEet` test v `core`:
     * `cz.ok3nko.pokladna.core.fronta.FrontaObnovaZavreniTest.preruseniBehemHttpDalsiPokusNoveUuidAPrvniZaslaniFalse`
     * (O10).
     */
    @Test
    fun vypreniDokonciFalseJednouADavkuNerusi() = runTest {
        val f = FakeFronta()
        val brana = CompletableDeferred<VysledekDavky>()
        f.brana = brana
        val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        val job = launch { s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha) }
        runCurrent()
        assertTrue(f.bezi, "dávka běží")
        // systém volá expirationHandler
        s.dokonceni.uloha.dokonci(false)
        runCurrent()
        assertEquals(listOf(false), s.dokonceni.konce)
        assertTrue(job.isActive, "obsluha čeká na dávku, nic nezrušila")
        assertTrue(f.bezi)
        assertFalse(f.zrusenaDavka)
        // dávka doběhne (po probuzení): žádné další setTaskCompleted, plán po dávce se přesto provede
        brana.complete(VysledekDavky.Limit)
        advanceUntilIdle()
        assertEquals(listOf(false), s.dokonceni.konce, "setTaskCompleted právě jednou")
        assertFalse(f.zrusenaDavka)
        assertEquals(listOf(DruhUlohy.OBNOVA to 30L, DruhUlohy.ZPRACOVANI to 30L), s.ulohy.odeslano)
        assertTrue(job.isCompleted)
    }

    /** O3: vypršení ještě před začátkem obsluhy → DB se neotevře, dávka nezačne, úloha se jen znovu naplánuje. */
    @Test
    fun vypreniPredStartemDavkyNicNespustiJenZnovuNaplanuje() = runTest {
        val f = FakeFronta()
        val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        s.dokonceni.uloha.dokonci(false)
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(false), s.dokonceni.konce)
        assertEquals(0, s.k.otevrena, "DB se neotevírá")
        assertTrue(f.volani.isEmpty(), "dávka nezačne")
        assertTrue(s.sondaVolana.isEmpty())
        assertTrue(s.znovuNaplanovano(), "${s.ulohy.odeslano}")
    }

    @Test
    fun dokonceniUlohyJePravePoJednou() {
        val konce = mutableListOf<Boolean>()
        val u = DokonceniUlohy { konce += it }
        assertFalse(u.dokonceno)
        u.dokonci(false)
        u.dokonci(true)
        u.dokonciPokudNe(true)
        assertEquals(listOf(false), konce)
        assertTrue(u.dokonceno)
        val v = DokonceniUlohy { konce += it }
        v.dokonciPokudNe(true)
        v.dokonci(false)
        assertEquals(listOf(false, true), konce)
    }

    /**
     * O2: blokace `PODPIS` po dávce – automatický pokus N14 hlídá `core` jen časovačem v procesu, takže se úloha
     * naplánuje na `podpisAutomatPo` (15 min → jen OBNOVA).
     */
    @Test
    fun blokacePodpisNaplanujeUlohuNaN14() = runTest {
        val f = FakeFronta(stavFronty(blokace = setOf(Blokace.PODPIS)).copy(podpisAutomatPo = TED + 900))
        f.vysledek = VysledekDavky.Blokovano(Blokace.PODPIS)
        val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(true), s.dokonceni.konce)
        assertEquals(listOf(DruhUlohy.OBNOVA to 900L), s.ulohy.odeslano)
    }

    /** O2: konec backoffu tržby (bez blokace) se naplánuje; do 60 s i se zpracováním se sítí. */
    @Test
    fun konecBackoffuTrzbyNaplanujeUlohu() = runTest {
        val f = FakeFronta(stavFronty().copy(konecBackoffuTrzeb = TED + 45))
        val s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(DruhUlohy.OBNOVA to 45L, DruhUlohy.ZPRACOVANI to 45L), s.ulohy.odeslano)
    }

    /** Jiná blokace než samotná `PODPIS` (N14 se nevyhodnotí) ani prošlý termín se neplánuje. */
    @Test
    fun casovacJadraJenProBudouciTerminy() {
        val n14 = stavFronty(blokace = setOf(Blokace.PODPIS)).copy(podpisAutomatPo = TED + 10)
        assertEquals(10.seconds, casovacJadra(n14, TED))
        assertEquals(null, casovacJadra(n14.copy(blokace = setOf(Blokace.PODPIS, Blokace.EIC)), TED))
        assertEquals(null, casovacJadra(n14, TED + 10), "prošlý termín řeší dávka sama")
        val backoff = stavFronty().copy(konecBackoffuTrzeb = TED + 100)
        assertEquals(100.seconds, casovacJadra(backoff, TED))
        assertEquals(null, casovacJadra(backoff.copy(blokace = setOf(Blokace.EIC)), TED))
        assertEquals(null, casovacJadra(backoff.copy(prepocteno = false), TED), "bez přepočtu se nic neví")
        assertEquals(5.seconds, casovacJadra(n14.copy(podpisAutomatPo = TED + 5, konecBackoffuTrzeb = TED + 9), TED))
    }

    /** O9: kratší plán, který `core` zadal během dávky, plán po dávce (Limit → 30 s) nepřepíše. */
    @Test
    fun planPoDavceNeprepiseKratsiPlanJadra() = runTest {
        lateinit var s: Sestava
        val f = FakeFronta()
        f.vysledek = VysledekDavky.Limit
        f.priZpracuj = { s.planovac.naplanuj(PG, 5.seconds) } // core během dávky (např. backoff)
        s = Sestava(otevreni = { OtevreniProUlohu.Ok(f) })
        s.obsluha.obsluz(DruhUlohy.OBNOVA, s.dokonceni.uloha)
        assertEquals(listOf(DruhUlohy.OBNOVA to 5L, DruhUlohy.ZPRACOVANI to 5L), s.ulohy.odeslano)
    }

    private companion object {
        const val TED = 1_000_000L
    }
}
