package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.EetPriprava
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Pokladna
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.PoVznikuTrzby
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kostra transakce (docs/25 kap. 3.2; `TransakceNonCancellableTest`), Data (kap. 5.6; `DataTrzbyTest`)
 * a souběh (kap. 10; `ProdejSoubehTest`).
 */
@OptIn(ExperimentalAtomicApi::class)
class TransakceProdejeTest {

    /** Oponent 1: zrušení volajícího během transakce → tržba vznikne, háček proběhne, `posledniTrzba` ji vrátí. */
    @Test
    fun zruseniBehemTransakce() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        val hacek = AtomicInt(0)
        c.poVznikuTrzby = PoVznikuTrzby { hacek.incrementAndFetch() }
        c.sestavData = { p, porad, t, celk ->
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // transakce stojí, dokud test volajícího nezruší
            }
            DataTrzby.sestav(p, porad, t, celk)
        }
        var vysledek: ProdejVysledek<*>? = null
        val job = launch(Dispatchers.Default) { vysledek = c.prodej.prodejHotove(listOf(pol()), h(4_500)) }
        cekejNa { uvnitr.load() }
        job.cancel()
        pust.store(true)
        realne { job.join() }
        assertTrue(job.isCancelled)
        assertNull(vysledek, "výsledek se ztratí, tržba ne")
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertEquals(1, hacek.load())
        assertEquals("2700000001", c.prodej.posledniTrzba().ok()!!.poradCis)
        overInvariantRady(c.driver)
    }

    /** Výjimka z háčku po commitu → stále `Ok` (oponent 1). */
    @Test
    fun vyjimkaZHackuJeOk() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.poVznikuTrzby = PoVznikuTrzby { error("háček") }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /** Výjimka uvnitř transakce → rollback (nic), `Chyba` jen s typem. */
    @Test
    fun vyjimkaVTransakciRollback() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.sestavData = { _, _, _, _ -> throw IllegalStateException("TAJNE $EIC") }
        assertEquals(ProdejVysledek.Chyba("IllegalStateException"), c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }

    /** Zavřená DB → `DbNedostupna(ZAVRENA)` i u čtení (ne `null` ani prázdný seznam). */
    @Test
    fun zavrenaDb() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.zavri()
        assertEquals(ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA), c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        val zavrena = ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        assertEquals(zavrena, c.prodej.posledniTrzba(), "chyba čtení ≠ žádná tržba (oponent S2)")
        assertEquals(zavrena, c.prodej.otevrenaRezervace())
        assertEquals(zavrena, c.prodej.propadlaCisla(0, Long.MAX_VALUE))
    }

    /** Invariant serializace (docs/20 8): uložená Data projdou `priprav` s fake signerem bajtově beze změny. */
    @Test
    fun dataProjdouPriprav() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val data = c.driver.dotazString("SELECT data_xml FROM trzba")!!
        val signer = object : EetSigner {
            override val certificateDer = ByteArray(10)
            override fun sign(data: ByteArray) = ByteArray(256)
        }
        assertIs<Priprava.Ok>(
            EetPriprava.priprav(EetEnvironment.PLAYGROUND, signer, TrzbaHlavicka.prvni(c.ted(), null), data),
        )
    }

    /** `DataTrzby`: neplatné hodnoty → `null`; nejdelší platná Data pod limitem 512 B. */
    @Test
    fun dataTrzbyKontrola() {
        val p = Pokladna("CZ1234567890", 999_999_999, "A".repeat(20), 9, 20_000)
        val max = DataTrzby.sestav(p, "2799999999", 1_800_000_000, -9_999_999_999)!!
        assertTrue(max.encodeToByteArray().size < DataTrzby.LIMIT_B, "${max.length}")
        assertNull(DataTrzby.sestav(Pokladna("CZ00000019", 1, "pokl+1", 0, 2000), "2700000001", 1_800_000_000, 100))
        assertNull(
            DataTrzby.sestav(Pokladna("CZ00000019", 1, "p", 0, 2000), "2700000001", 1_800_000_000, 10_000_000_000),
        )
        assertNull(DataTrzby.sestav(Pokladna("SK00000019", 1, "p", 0, 2000), "2700000001", 1_800_000_000, 100))
    }

    /** Souběh: 100 korutin → jedinečná souvislá čísla. */
    @Test
    fun soubehJedinecnaCisla() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val v = realne(timeout = kotlin.time.Duration.parse("60s")) {
            (1..100).map { async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis } }
                .awaitAll()
        }
        assertEquals((1..100L).map { "27" + "0" + it.toString().padStart(7, '0') }.toSet(), v.toSet())
        overInvariantRady(c.driver)
    }

    /** Prodej × zavri: každý výsledek je Ok nebo DbNedostupna; po znovuotevření sedí počty a invariant. */
    @Test
    fun soubehSeZavrenim() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val prodeje = (1..30).map { async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) } }
        realne { c.zavri() }
        val v = realne { prodeje.awaitAll() }
        assertTrue(v.all { it is ProdejVysledek.Ok || it is ProdejVysledek.DbNedostupna }, "$v")
        assertEquals(0, c.brana.operaci)
        val c2 = o.ok()
        assertEquals(v.count { it is ProdejVysledek.Ok }.toLong(), c2.driver.dotazLong("SELECT count(*) FROM trzba"))
        overInvariantRady(c2.driver)
    }
}
