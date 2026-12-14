package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import io.ktor.client.engine.darwin.DarwinHttpRequestException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLErrorDomain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Test 6.2/8 (iOS): zrušená HTTP výzva 401 (3c `handleChallenge`) končí `DarwinHttpRequestException`
 * s `NSURLErrorCancelled` (−999) – výjimka enginu → `SIT`, ne zrušení korutiny; popis jen doména a kód.
 */
class OdesilacDarwinTest {

    @Test
    fun darwinZrusenaVyzvaJeSit() = runTest {
        val chyba =
            DarwinHttpRequestException(NSError(domain = NSURLErrorDomain, code = NSURLErrorCancelled, userInfo = null))
        val o = KtorEetOdesilac(
            EetEnvironment.PLAYGROUND,
            mockKlient { error("nevolat") },
            testScheduler.timeSource,
        ) { throw chyba }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(zprava(cas = testScheduler.timeSource), 2_000).result)
        assertEquals(DuvodNedoruceni.SIT, r.duvod)
        assertEquals("DarwinHttpRequestException: NSURLErrorDomain -999", r.popis)
        assertTrue(currentCoroutineContext().isActive, "volající scope zůstane aktivní")
    }

    @Test
    fun popisPlatformniChybyJenDarwin() {
        assertEquals(null, popisPlatformniChyby(IllegalStateException("x")))
        val e = DarwinHttpRequestException(NSError(domain = "NSOSStatusErrorDomain", code = -9806, userInfo = null))
        assertEquals("NSOSStatusErrorDomain -9806", popisPlatformniChyby(e))
    }
}
