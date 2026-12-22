package cz.ok3nko.pokladna.pozadi

import androidx.work.WorkInfo
import androidx.work.WorkManager
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PlanovacWorkManagerTest {
    private val p = EetEnvironment.PLAYGROUND
    private lateinit var wm: WorkManager
    private lateinit var planovac: PlanovacWorkManager

    @BeforeTest
    fun priprava() {
        wm = testWorkManager()
        planovac = testPlanovac(wm)
    }

    @AfterTest
    fun uklid() {
        wm.cancelAllWork().result.get()
    }

    private fun infa(jmeno: String) = wm.getWorkInfosForUniqueWork(jmeno).get()

    private fun cekajici(jmeno: String) = infa(jmeno).filter { it.state == WorkInfo.State.ENQUEUED }

    private val doslani get() = PREFIX_DOSLANI + p.name

    @Test
    fun naplanujNahradiSlot() {
        planovac.naplanuj(p, 5.minutes)
        val prvni = cekajici(doslani).single().id
        planovac.naplanuj(p, 10.minutes)
        val druhy = cekajici(doslani).single().id
        assertNotEquals(prvni, druhy)
        // REPLACE starou práci zruší a smaže (WorkInfo podle ID je null nebo CANCELLED) – podstatné je, že nečeká
        assertNotEquals(WorkInfo.State.ENQUEUED, wm.getWorkInfoById(prvni).get()?.state)
    }

    @Test
    fun poStartuNechaExistujiciPlanAZalozPojistku() {
        planovac.naplanuj(p, 5.minutes)
        val plan = cekajici(doslani).single().id
        planovac.poStartu(setOf(PovolenaDb(p, RezimDb.PLNY)))
        assertEquals(plan, cekajici(doslani).single().id)
        assertEquals(1, cekajici(PREFIX_POJISTKA + p.name).size)
    }

    @Test
    fun poStartuBezPlanuZalozDoslaniBezZpozdeni() {
        planovac.poStartu(setOf(PovolenaDb(p, RezimDb.PLNY)))
        assertEquals(1, cekajici(doslani).size)
    }

    @Test
    fun beziciDoslaniSeNezrusiAOdlozenyPlanSeZapisePoDobehnuti() {
        planovac.naplanuj(p, 5.minutes)
        val puvodni = cekajici(doslani).single().id
        runBlocking {
            planovac.behem(p, slot = true) {
                planovac.naplanuj(p, 1.minutes)
                planovac.naplanuj(p, 2.minutes)
                assertEquals(puvodni, cekajici(doslani).single().id, "běžící slot se nepřepisuje")
            }
        }
        val nove = cekajici(doslani).single().id
        assertNotEquals(puvodni, nove, "po doběhnutí se zapíše poslední odložený plán")
    }

    @Test
    fun behBezSlotuNechraniPlan() {
        planovac.naplanuj(p, 5.minutes)
        val puvodni = cekajici(doslani).single().id
        runBlocking {
            planovac.behem(p, slot = false) { planovac.naplanuj(p, 1.minutes) }
        }
        assertNotEquals(puvodni, cekajici(doslani).single().id)
    }

    @Test
    fun obnoveniSiteZalozeniSitNeovlivniDoslani() {
        planovac.naplanuj(p, 5.minutes)
        val plan = cekajici(doslani).single().id
        planovac.poObnoveSite(p)
        val sit = cekajici(PREFIX_SIT + p.name).single().id
        planovac.poObnoveSite(p)
        assertEquals(sit, cekajici(PREFIX_SIT + p.name).single().id, "KEEP")
        assertEquals(plan, cekajici(doslani).single().id)
    }

    @Test
    fun naplanujNejvyseNepreplaniKratsiPlanZCore() {
        var mono = 0L
        val pl = testPlanovac(wm) { mono }
        mono = 1_000
        pl.naplanuj(p, 5.seconds) // core během dávky: deadline 6 000
        val core = cekajici(doslani).single().id
        pl.naplanujNejvyse(p, 30.seconds, zacatekDavky = 500)
        assertEquals(core, cekajici(doslani).single().id)
        pl.naplanujNejvyse(p, 30.seconds, zacatekDavky = 7_000) // core plánoval před dávkou
        assertNotEquals(core, cekajici(doslani).single().id)
    }

    /**
     * `core` po chybě plánuje nejpozději za 1 min, v popředí o rezervu 60 s později; worker jeho plán nesmí zkrátit,
     * jen doplnit chybějící.
     */
    @Test
    fun poChybeDavkyZustanePlanZCore() {
        var mono = 1_000L
        val pl = testPlanovac(wm) { mono }
        for (zCore in listOf(1.minutes + REZERVA_POPREDI, 1.minutes, 20.seconds)) {
            val zacatek = mono
            pl.naplanuj(p, zCore)
            val core = cekajici(doslani).single().id
            mono += 50
            pl.naplanujNejvyse(p, PLAN_PO_CHYBE, zacatek)
            assertEquals(core, cekajici(doslani).single().id, "$zCore")
        }
        val stary = cekajici(doslani).single().id
        mono += 10_000
        pl.naplanujNejvyse(p, PLAN_PO_CHYBE, mono) // `core` během dávky neplánoval
        val novy = cekajici(doslani).single()
        assertNotEquals(stary, novy.id)
        assertEquals(PLAN_PO_CHYBE.inWholeMilliseconds, novy.initialDelayMillis)
    }

    private fun pockej(podminka: () -> Boolean) {
        val konec = System.currentTimeMillis() + 5_000
        while (!podminka() && System.currentTimeMillis() < konec) Thread.sleep(20)
        assertTrue(podminka())
    }

    @Test
    fun upozorneniSeStejnymCasemSeNepreplanuje() {
        val jmeno = PREFIX_UPOZORNENI + p.name
        planovac.naplanujUpozorneni(p, 2_000_000L)
        pockej { cekajici(jmeno).size == 1 }
        val id = cekajici(jmeno).single().id
        planovac.naplanujUpozorneni(p, 2_000_000L)
        Thread.sleep(300)
        assertEquals(listOf(id), infa(jmeno).map { it.id })
        planovac.naplanujUpozorneni(p, 2_100_000L)
        pockej { cekajici(jmeno).singleOrNull()?.id.let { it != null && it != id } }
    }
}
