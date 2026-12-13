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
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * Brána B-2 v `odesli` (docs/20 kap. 3.2, v2.2, 3c-1; test 6.2/15). Konstruktor `PRODUKCE` odmítne, kontrola
 * v `odesli` je proto běžnou cestou nedosažitelná a návrh ji svěřil review. Tady se odesílač `PRODUKCE`
 * vytvoří na JVM BEZ `init` (`Unsafe.allocateInstance`, pole reflexí) – produkční kód nemá žádný přepínač brány.
 *
 * Ověřuje: `IllegalStateException` propadne (není `SIT`, tj. `check` je mimo `try`), výměna se nezavolá
 * a zpráva se nespotřebuje (`check` je před `compareAndSet`).
 */
class BranaB2OdesliJvmTest {

    private fun produkcniBezInit(vymena: suspend (ByteArray) -> SurovaOdpoved): KtorEetOdesilac {
        val unsafeTrida = Class.forName("sun.misc.Unsafe")
        val unsafe = unsafeTrida.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        val o = unsafeTrida.getMethod("allocateInstance", Class::class.java)
            .invoke(unsafe, KtorEetOdesilac::class.java) as KtorEetOdesilac
        fun nastav(jmeno: String, hodnota: Any) {
            KtorEetOdesilac::class.java.getDeclaredField(jmeno).apply { isAccessible = true }.set(o, hodnota)
        }
        nastav("prostredi", EetEnvironment.PRODUKCE)
        nastav("http", mockKlient { error("nevolat") })
        nastav("cas", TimeSource.Monotonic)
        nastav("realnyCas", { Pripravky.NOW })
        nastav("vymena", vymena)
        return o
    }

    @Test
    fun odesliProdukceSZavrenouBranouVyhodiIse() = runTest {
        assertFalse(OVERENI_PODPISU_ODPOVEDI, "test platí, dokud je brána B-2 zavřená")
        val volani = AtomicInteger()
        val o = produkcniBezInit {
            volani.incrementAndGet()
            error("výměna se nesmí zavolat")
        }
        assertEquals(EetEnvironment.PRODUKCE, o.prostredi)
        val z = zprava(prostredi = EetEnvironment.PRODUKCE)

        val e = assertFailsWith<IllegalStateException> { o.odesli(z, 2_000) }
        assertTrue(e.message!!.contains("Brána B-2"), e.message)
        assertEquals(0, volani.get(), "posliSoap(PRODUKCE) se nesmí zavolat")
        assertFalse(z.odeslana.load(), "kontrola brány je před compareAndSet")
    }
}
