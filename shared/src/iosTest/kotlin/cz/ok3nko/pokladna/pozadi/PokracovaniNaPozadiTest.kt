package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.pozadi.ZaznamOznameni.Volani
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** `PokracovaniNaPozadi`, `OtevreniPoOdemceni` (docs/52 kap. 3.2, 4.2; O-3, P6, K3). */
@OptIn(ExperimentalCoroutinesApi::class)
class PokracovaniNaPozadiTest {
    private class FakeSystem(var zbyva: Double = 30.0, var povoleno: Boolean = true) : SystemovePozadi {
        val zahajeno = mutableListOf<ULong>()
        val skonceno = mutableListOf<ULong>()
        var vypr: () -> Unit = {}

        override fun zacni(priVypsreni: () -> Unit): ULong? {
            if (!povoleno) return null
            vypr = priVypsreni
            val id = (zahajeno.size + 1).toULong()
            zahajeno += id
            return id
        }

        override fun skonci(id: ULong) {
            skonceno += id
        }

        override fun zbyvaS(): Double = zbyva
    }

    private class S(scope: kotlinx.coroutines.CoroutineScope, val fronta: FakeFronta? = FakeFronta()) {
        val system = FakeSystem()
        val oznameni = ZaznamOznameni()
        val ulohy = ZaznamUloh()
        var zmenaSite = false
        val planovac = PlanovacBgTask(ulohy, oznameni, setOf(PROD), { 1_000_000L }, { false }, null)
        val pokracovani = PokracovaniNaPozadi(
            system = system,
            scope = scope,
            prostredi = setOf(PROD),
            fronta = { fronta },
            planovac = planovac,
            zmenaSite = { zmenaSite.also { zmenaSite = false } },
            logger = null,
        )
    }

    @Test
    fun odchodSCekajicimiPustiDavkuPlanSLimitem25s() = runTest {
        val s = S(backgroundScope)
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(listOf<Pair<Spoustec, Duration?>>(Spoustec.PLAN to 25.seconds), s.fronta!!.volani)
        assertEquals(listOf(1uL), s.system.zahajeno)
        assertEquals(listOf(1uL), s.system.skonceno, "systémová úloha se po dávce ukončí")
        // oznámení: připomínka za 2 h, lhůta 40 h
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.PRIPOMINKA).size)
        assertTrue(s.oznameni.naplanovano(DruhOznameni.LHUTA).isNotEmpty())
    }

    @Test
    fun limitJeZbytekMinusRezervaNejvys25s() = runTest {
        val s = S(backgroundScope)
        s.system.zbyva = 20.0
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(15.seconds, s.fronta!!.volani.single().second)
        val t = S(backgroundScope)
        t.system.zbyva = 1_000_000.0
        t.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(25.seconds, t.fronta!!.volani.single().second)
    }

    /** O-3: `SIT` ruší backoff, proto jen po změně sítě od posledního pokusu; jinak `PLAN`. */
    @Test
    fun sitJenPoZmeneSite() = runTest {
        val s = S(backgroundScope)
        s.zmenaSite = true
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(Spoustec.SIT, s.fronta!!.volani.single().first)
        s.fronta.volani.clear()
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(Spoustec.PLAN, s.fronta.volani.single().first, "změna se spotřebuje")
    }

    @Test
    fun bezCekajicichNiBezOtevreneDbSeNicNespusti() = runTest {
        val prazdna = S(backgroundScope, FakeFronta(stavFronty(0)))
        prazdna.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertTrue(prazdna.system.zahajeno.isEmpty())
        assertTrue(prazdna.fronta!!.volani.isEmpty())
        val zavrena = S(backgroundScope, fronta = null)
        zavrena.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertTrue(zavrena.system.zahajeno.isEmpty())
        assertTrue(zavrena.oznameni.volani.isEmpty())
    }

    @Test
    fun bezDokoncenePrvnihoPrepoctuSeNicNespusti() = runTest {
        val s = S(backgroundScope, FakeFronta(stavFronty(1).copy(prepocteno = false)))
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertTrue(s.system.zahajeno.isEmpty())
    }

    @Test
    fun bezbeznehoBehuFrontyStaciAktivitaBezi() = runTest {
        val s = S(backgroundScope, FakeFronta(stavFronty(0).copy(aktivni = AktivitaFronty.Bezi)))
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(1, s.fronta!!.volani.size)
    }

    @Test
    fun nepovedeneZahajeniSystemoveUlohyDavkuNepousti() = runTest {
        val s = S(backgroundScope)
        s.system.povoleno = false
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertTrue(s.fronta!!.volani.isEmpty())
    }

    /** Vypršení času ukončí jen systémovou úlohu, dávka (HTTP) běží dál (invariant 3). */
    @Test
    fun vypreniUkonciSystemovouUlohuADavkuNerusi() = runTest {
        val s = S(backgroundScope)
        val brana = CompletableDeferred<VysledekDavky>()
        s.fronta!!.brana = brana
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertTrue(s.fronta.bezi)
        s.system.vypr()
        assertEquals(listOf(1uL), s.system.skonceno)
        assertTrue(s.fronta.bezi)
        assertFalse(s.fronta.zrusenaDavka)
        brana.complete(VysledekDavky.Hotovo)
        runCurrent()
        assertEquals(listOf(1uL), s.system.skonceno, "endBackgroundTask právě jednou")
        assertFalse(s.fronta.zrusenaDavka)
    }

    @Test
    fun navratDoPopredZrusiPripominku() = runTest {
        val s = S(backgroundScope)
        s.pokracovani.poAktivaci(true)
        assertEquals<List<Volani>>(listOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA)), s.oznameni.volani)
    }

    @Test
    fun poZpristupneniDatOtevreJenVPoprediBezJadra() = runTest {
        val volani = mutableListOf<Boolean>()
        var popredi = true
        var otevrene = false
        val o = OtevreniPoOdemceni({ popredi }, { otevrene }, { volani += it }, backgroundScope, null)
        o.poZpristupneniChranenychDat()
        runCurrent()
        assertEquals(listOf(true), volani)
        otevrene = true
        o.poZpristupneniChranenychDat()
        runCurrent()
        assertEquals(1, volani.size, "jádro už je otevřené")
        otevrene = false
        popredi = false
        o.poZpristupneniChranenychDat()
        runCurrent()
        assertEquals(1, volani.size, "na pozadí nic: otevření by v PG zakládalo DB (K3)")
    }

    @Test
    fun poZpristupneniDatVyjimkaNehazi() = runTest {
        val o = OtevreniPoOdemceni({ true }, { false }, { error("x") }, backgroundScope, null)
        o.poZpristupneniChranenychDat()
        runCurrent()
    }
}
