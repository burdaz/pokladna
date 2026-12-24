package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.pozadi.ZaznamOznameni.Volani
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Doplněk k `PokracovaniNaPozadiTest` (docs/52 kap. 4.2, 4.5): rozpočet pod rezervou, výjimka dávky, hodnota
 * `backgroundTimeRemaining` v popředí (`DBL_MAX`), oznámení po dávce, PG bez oznámení a blokovaná fronta.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PokracovaniNaPozadiDoplnekTest {
    private class SystemFake(var zbyva: Double = 30.0) : SystemovePozadi {
        val zahajeno = mutableListOf<ULong>()
        val skonceno = mutableListOf<ULong>()
        var vypr: () -> Unit = {}

        override fun zacni(priVypsreni: () -> Unit): ULong {
            vypr = priVypsreni
            return (zahajeno.size + 1).toULong().also { zahajeno += it }
        }

        override fun skonci(id: ULong) {
            skonceno += id
        }

        override fun zbyvaS(): Double = zbyva
    }

    private class S(
        scope: CoroutineScope,
        val fronta: FakeFronta = FakeFronta(stavFronty(1, nejstarsi = 999_000L)),
        p: EetEnvironment = PROD,
        val ted: Long = 1_000_000L,
    ) {
        val system = SystemFake()
        val oznameni = ZaznamOznameni()
        val planovac = PlanovacBgTask(ZaznamUloh(), oznameni, setOf(p), { ted }, { false }, null)
        var zmen = 0
        val pokracovani = PokracovaniNaPozadi(
            system = system,
            scope = scope,
            prostredi = setOf(p),
            fronta = { fronta },
            planovac = planovac,
            zmenaSite = {
                zmen++
                false
            },
            logger = null,
        )
    }

    /** Zbývá méně než rezerva 5 s: dávka se nespustí, oznámení se přepočítají a systémová úloha se ukončí. */
    @Test
    fun zbytekPodRezervouDavkuNespustiAleUkonciUlohu() = runTest {
        for (zbyva in listOf(5.0, 4.0, 0.0)) {
            val s = S(backgroundScope)
            s.system.zbyva = zbyva
            s.pokracovani.poOdchoduNaPozadi()
            runCurrent()
            assertTrue(s.fronta.volani.isEmpty(), "zbývá $zbyva s")
            assertEquals(listOf(1uL), s.system.skonceno, "zbývá $zbyva s")
            assertTrue(s.oznameni.naplanovano(DruhOznameni.LHUTA).isNotEmpty())
        }
    }

    /** V popředí vrací iOS `backgroundTimeRemaining = DBL_MAX`: limit nesmí přetéct, platí strop 25 s. */
    @Test
    fun dblMaxDavaStrop25s() = runTest {
        val s = S(backgroundScope)
        s.system.zbyva = Double.MAX_VALUE
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(25.seconds, s.fronta.volani.single().second)
    }

    /** Výjimka dávky: systémová úloha se ukončí právě jednou a nic nespadne. */
    @Test
    fun vyjimkaDavkyUkonciUlohuJednou() = runTest {
        val s = S(backgroundScope)
        s.fronta.vyjimka = IllegalStateException("x")
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(listOf(1uL), s.system.skonceno)
        s.system.vypr()
        assertEquals(listOf(1uL), s.system.skonceno, "pozdní vypršení už nic neukončí")
    }

    /** Po dávce se „lhůta končí“ přepočítá ze stavu **po** dávce: všechno odesláno → zrušeno. */
    @Test
    fun poDavceSeOznameniPrepocitajiZeStavuPoDavce() = runTest {
        val s = S(backgroundScope, FakeFronta(stavFronty(1, nejstarsi = 999_000L)))
        val brana = CompletableDeferred<VysledekDavky>()
        s.fronta.brana = brana
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        // při odchodu: připomínka 2 h a lhůta
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.PRIPOMINKA).size)
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.LHUTA).size)
        s.oznameni.volani.clear()
        s.fronta.stav.value = stavFronty(0)
        brana.complete(VysledekDavky.Hotovo)
        runCurrent()
        assertEquals(
            setOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA), Volani.Zrus(PROD, DruhOznameni.LHUTA)),
            s.oznameni.volani.toSet(),
        )
        assertEquals(listOf(1uL), s.system.skonceno)
    }

    /** Vypršení před koncem dávky: dávka doběhne a oznámení se po ní přesto přepočítají. */
    @Test
    fun vypreniNebraniPrepoctuOznameniPoDavce() = runTest {
        val s = S(backgroundScope)
        val brana = CompletableDeferred<VysledekDavky>()
        s.fronta.brana = brana
        // po dávce jiná nejstarší čekající (stejný termín by se znovu nezadal, O7)
        s.fronta.stavPoPrepoctu = stavFronty(1, nejstarsi = 999_500L)
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        s.system.vypr()
        s.oznameni.volani.clear()
        brana.complete(VysledekDavky.Limit)
        runCurrent()
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.LHUTA).size)
        assertEquals(listOf(1uL), s.system.skonceno)
    }

    /** PG: dávka po odchodu běží, oznámení žádná. */
    @Test
    fun playgroundBezOznameni() = runTest {
        val s = S(backgroundScope, p = PG)
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(1, s.fronta.volani.size)
        s.pokracovani.poAktivaci(true)
        assertTrue(s.oznameni.volani.isEmpty(), "${s.oznameni.volani}")
    }

    /**
     * Blokovaná fronta s čekajícími: dávka se pustí (o blokaci rozhodne `core`), připomínka se zruší při odchodu
     * i po dávce s blokací (K-D2); lhůta jednou (po dávce stejný termín, O7).
     */
    @Test
    fun blokovanaFrontaDavkaBeziPripominkaNe() = runTest {
        val blokovana = stavFronty(2, nejstarsi = 999_000L, blokace = setOf(Blokace.CERTIFIKAT_ODMITNUT))
        val s = S(backgroundScope, FakeFronta(blokovana))
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(listOf(Spoustec.PLAN), s.fronta.volani.map { it.first })
        assertTrue(s.oznameni.naplanovano(DruhOznameni.PRIPOMINKA).isEmpty())
        assertEquals(2, s.oznameni.zrusene(DruhOznameni.PRIPOMINKA).size, "při odchodu a po dávce s blokací")
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.LHUTA).size, "stejný termín se znovu nezadá")
    }

    /** Změna sítě se spotřebuje jen při skutečném pokračování (bez čekajících se na ni neptá). */
    @Test
    fun zmenaSiteSeBezCekajicichNespotrebuje() = runTest {
        val s = S(backgroundScope, FakeFronta(stavFronty(0)))
        s.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(0, s.zmen)
        val t = S(backgroundScope)
        t.pokracovani.poOdchoduNaPozadi()
        runCurrent()
        assertEquals(1, t.zmen)
    }
}
