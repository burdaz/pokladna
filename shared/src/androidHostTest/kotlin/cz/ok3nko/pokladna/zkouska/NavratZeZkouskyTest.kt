package cz.ok3nko.pokladna.zkouska

import android.app.Application
import android.content.Intent
import cz.ok3nko.pokladna.di.platformaPozadi
import cz.ok3nko.pokladna.prostredi.Provoz
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/45 kap. 3.5: co `MainActivity` hlásí přepínači a na které platformě zkouška vůbec jde otevřít. */
class NavratZeZkouskyTest {
    private val operace = FakeOperaceZkousky()
    private val prepinac = PrepinacZkouskyOstry(operace)

    /** Intent ze `ZkusebniActivity` (metody `android.jar` na hostiteli házejí). */
    private class Vysledek(private val nezacala: Boolean) : Intent() {
        override fun getBooleanExtra(name: String?, defaultValue: Boolean): Boolean =
            if (name == ZkusebniProces.EXTRA_NEZACALA) nezacala else defaultValue
    }

    @BeforeTest
    fun predTestem() = stopKoin()

    @AfterTest
    fun poTestu() = stopKoin()

    private fun graf(p: PrepinacZkousky) {
        startKoin { modules(module { single<PrepinacZkousky> { p } }) }
    }

    @Test
    fun znackaSeOveriSynchronneAZapnePrechod() = runTest {
        graf(prepinac)
        operace.znackaNaDisku = true
        NavratZeZkousky.overZnacku()
        assertEquals(StavZnacky.JE, prepinac.znacka.value)
        assertTrue(NavratZeZkousky.jePrechod().first())

        prepinac.potvrdNavrat()
        assertFalse(NavratZeZkousky.jePrechod().first(), "Zpět musí v ostré navigaci zase fungovat")
    }

    /** Cizí intent (hlavní Activity je exportovaná) smí změnit jen text, nikdy otevřít ani zavřít ostrou část. */
    @Test
    fun vysledekZIntentuMeniJenText() {
        graf(prepinac)
        operace.znackaNaDisku = true
        NavratZeZkousky.overZnacku()

        NavratZeZkousky.prijmiVysledek(null)
        NavratZeZkousky.prijmiVysledek(Vysledek(nezacala = false))
        assertFalse(prepinac.nezacala.value)

        NavratZeZkousky.prijmiVysledek(Vysledek(nezacala = true))
        assertTrue(prepinac.nezacala.value)
        assertEquals(StavZnacky.JE, prepinac.znacka.value)
        assertEquals(emptyList(), operace.kroky)
    }

    /** Vývoj a zablokovaný start (bez přepínače v grafu): `MainActivity` volá totéž a nic se nesmí stát. */
    @Test
    fun mimoOstryProvozNicNedela() = runTest {
        NavratZeZkousky.overZnacku()
        assertFalse(NavratZeZkousky.jePrechod().first())
        graf(PrepinacNedostupny)
        NavratZeZkousky.overZnacku()
        NavratZeZkousky.prijmiVysledek(Vysledek(nezacala = true))
        assertFalse(NavratZeZkousky.jePrechod().first())
        assertFalse(PrepinacNedostupny.nezacala.value)
    }

    @Test
    fun zkusebniPlatformaPrepinacNema() {
        assertFalse(platformaPozadi(Application(), Provoz.ZKUSEBNI).prepinacZkousky.dostupny)
    }
}
