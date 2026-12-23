package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

private val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2)
private val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

private class FakePlatforma(
    override val podporovano: Boolean = true,
    var chovani: suspend (FormatObrazku) -> VysledekDekodovani = { VysledekDekodovani.Ok(1, 1, byteArrayOf(0)) },
) : PlatformniDekoder {
    var volani = 0

    override suspend fun dekoduj(bajty: ByteArray, format: FormatObrazku): VysledekDekodovani {
        volani++
        return chovani(format)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BezpecnyDekoderTest {
    private fun TestScope.dekoder(p: PlatformniDekoder) =
        BezpecnyDekoder(p, limit = 10.seconds, dispatcher = StandardTestDispatcher(testScheduler))

    @Test
    fun rozpoznaniFormatu() {
        assertEquals(FormatObrazku.PNG, rozpoznejFormat(PNG))
        assertEquals(FormatObrazku.JPEG, rozpoznejFormat(JPEG))
        assertNull(rozpoznejFormat(byteArrayOf()))
        assertNull(rozpoznejFormat("GIF89a".encodeToByteArray()))
        assertNull(rozpoznejFormat(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)))
        assertNull(rozpoznejFormat(byteArrayOf(0xFF.toByte(), 0xD8.toByte())))
        assertNull(rozpoznejFormat("RIFFxxxxWEBP".encodeToByteArray()))
    }

    @Test
    fun neznamyFormatSeNedostaneKPlatforme() = runTest {
        val p = FakePlatforma()
        assertEquals(VysledekDekodovani.NepodporovanyFormat, dekoder(p).dekoduj("GIF89a".encodeToByteArray()))
        assertEquals(0, p.volani)
    }

    @Test
    fun nepodporovanaPlatformaVraciNepodporovanyFormat() = runTest {
        val p = FakePlatforma(podporovano = false)
        val d = dekoder(p)
        assertEquals(false, d.podporovano)
        assertEquals(VysledekDekodovani.NepodporovanyFormat, d.dekoduj(PNG))
        assertEquals(0, p.volani)
    }

    @Test
    fun uspesneDekodovaniPredaFormat() = runTest {
        var videny: FormatObrazku? = null
        val p = FakePlatforma(chovani = {
            videny = it
            VysledekDekodovani.Ok(2, 3, ByteArray(6))
        })
        val vysledek = dekoder(p).dekoduj(JPEG)
        assertIs<VysledekDekodovani.Ok>(vysledek)
        assertEquals(FormatObrazku.JPEG, videny)
    }

    @Test
    fun vyjimkaSeZmeniNaPoskozeny() = runTest {
        val p = FakePlatforma(chovani = { error("tajná cesta /data/x") })
        val d = dekoder(p)
        assertEquals(VysledekDekodovani.Poskozeny, d.dekoduj(PNG))
        // zámek se po chybě uvolnil
        p.chovani = { VysledekDekodovani.Ok(1, 1, byteArrayOf(0)) }
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(PNG))
    }

    @Test
    fun priliVelkeRozmeryVyjimka() = runTest {
        val p = FakePlatforma(chovani = { throw PrilisVelkeRozmeryVyjimka() })
        assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder(p).dekoduj(PNG))
    }

    @Test
    fun soubehDruheVolaniZaneprazdneno() = runTest {
        val brana = CompletableDeferred<Unit>()
        val p = FakePlatforma(chovani = {
            brana.await()
            VysledekDekodovani.Ok(1, 1, byteArrayOf(0))
        })
        val d = dekoder(p)
        val prvni = async { d.dekoduj(PNG) }
        runCurrent()
        assertEquals(VysledekDekodovani.Zaneprazdneno, d.dekoduj(PNG))
        brana.complete(Unit)
        assertIs<VysledekDekodovani.Ok>(prvni.await())
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(PNG))
    }

    @Test
    fun casovyLimitDrziZamekDokudNativniVolaniNeskonci() = runTest {
        val brana = CompletableDeferred<Unit>()
        val p = FakePlatforma(chovani = {
            brana.await()
            VysledekDekodovani.Ok(1, 1, byteArrayOf(0))
        })
        val d = dekoder(p)
        val prvni = async { d.dekoduj(PNG) }
        runCurrent()
        advanceTimeBy(10_001)
        assertEquals(VysledekDekodovani.CasVyprsel, prvni.await())
        // nativní volání běží dál → zámek drží
        assertEquals(VysledekDekodovani.Zaneprazdneno, d.dekoduj(PNG))
        brana.complete(Unit)
        runCurrent()
        assertIs<VysledekDekodovani.Ok>(d.dekoduj(PNG))
    }
}
