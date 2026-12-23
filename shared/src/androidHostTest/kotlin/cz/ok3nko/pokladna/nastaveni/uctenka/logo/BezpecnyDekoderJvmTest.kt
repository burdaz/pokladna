package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

/** JVM chyby, které z `ImageDecoder` nebo `Bitmap` reálně přijdou (docs/51 kap. 7.2): `Poskozeny`, zámek volný. */
@OptIn(ExperimentalCoroutinesApi::class)
class BezpecnyDekoderJvmTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    @Test
    fun outOfMemoryAStackOverflowJsouPoskozeny() = runTest {
        var chyba: Throwable? = null
        val platforma = object : PlatformniDekoder {
            override val podporovano = true

            override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani {
                chyba?.let { throw it }
                return VysledekDekodovani.Ok(1, 1, byteArrayOf(0))
            }
        }
        val d = BezpecnyDekoder(platforma, limit = 10.seconds, dispatcher = StandardTestDispatcher(testScheduler))
        for (c in listOf(
            OutOfMemoryError("Failed to allocate a 160000012 byte allocation"),
            StackOverflowError(),
            java.io.IOException("unexpected end of stream"),
            IllegalArgumentException("width and height must be > 0"),
            NullPointerException("bitmap"),
            UnsupportedOperationException("hardware bitmap"),
        )) {
            chyba = c
            assertEquals(VysledekDekodovani.Poskozeny, d.dekoduj(png), c::class.java.simpleName)
            chyba = null
            assertIs<VysledekDekodovani.Ok>(d.dekoduj(png), "zámek po ${c::class.java.simpleName}")
        }
    }
}
