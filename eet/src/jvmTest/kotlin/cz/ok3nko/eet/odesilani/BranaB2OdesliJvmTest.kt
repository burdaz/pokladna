@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.eet.transport.SurovaOdpoved
import kotlinx.coroutines.test.runTest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * Brána B-2 v `odesli` (docs/20 kap. 3.2, v2.2, 3c-1; test 6.2/15) po otevření fází 5 (docs/37 kap. 13):
 * odesílač `PRODUKCE` vznikne běžným konstruktorem a `odesli` projde kontrolou brány až do výměny – zpráva se
 * spotřebuje, výsledek je `EetResult` (ne výjimka). Logiku zavřené brány hlídá `TransportTest.predikatBranyB2`.
 */
class BranaB2OdesliJvmTest {

    @Test
    fun odesliProdukceSOtevrenouBranouDojdeDoVymeny() = runTest {
        assertTrue(OVERENI_PODPISU_ODPOVEDI, "fáze 5: brána B-2 otevřená")
        val volani = AtomicInteger()
        val o = KtorEetOdesilac(
            EetEnvironment.PRODUKCE,
            mockKlient { error("MockEngine se nemá volat") },
            TimeSource.Monotonic,
            { Pripravky.NOW },
        ) {
            volani.incrementAndGet()
            SurovaOdpoved.Telo(200, null, null, "<a/>")
        }
        assertEquals(EetEnvironment.PRODUKCE, o.prostredi)
        val z = zprava(prostredi = EetEnvironment.PRODUKCE)

        val v = o.odesli(z, 2_000) // výsledek, ne výjimka z kontroly brány
        assertEquals(1, volani.get(), "posliSoap(PRODUKCE) se zavolá právě jednou")
        assertEquals(z.velikostB, v.requestBytes)
        assertTrue(z.odeslana.load(), "zpráva je spotřebovaná")
        // jednorázovost platí i v produkci: druhé odesli výměnu nezavolá
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 2_000) }
        assertEquals(1, volani.get())
    }
}
