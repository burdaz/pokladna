@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.odesilani.Pripravky.EIC
import cz.ok3nko.eet.odesilani.Pripravky.zprava
import cz.ok3nko.eet.transport.SurovaOdpoved
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** Doplňky k 6.2 (tester, PR 3b): pořadí kontrol vůči jednorázovosti, `Error`, `popisSite`, kopie množiny ve factory. */
class OdesilacOkrajeTest {

    private val pg = EetEnvironment.PLAYGROUND

    private val potvrzeni = "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
        "<Odpoved><Hlavicka uuid_zpravy=\"u\" dat_prij=\"2027-01-09T04:25:29+01:00\"/>" +
        "<Potvrzeni pok=\"b3a09b52-7c87-4014-a496-4c7a53cf9125-ff\" test=\"true\"/></Odpoved></s:Body></s:Envelope>"

    private class Citac {
        @Volatile var volani = 0
    }

    private fun odesilac(
        citac: Citac = Citac(),
        cas: TimeSource.WithComparableMarks = TimeSource.Monotonic,
        vymena: suspend (ByteArray) -> SurovaOdpoved = { SurovaOdpoved.Telo(200, "tx", null, potvrzeni) },
    ) = KtorEetOdesilac(pg, mockKlient { error("MockEngine se nemá volat") }, cas) {
        citac.volani++
        vymena(it)
    }

    /**
     * docs/20 kap. 3.2: `compareAndSet` je až za kontrolami prostředí, mezní doby a stáří. Odmítnuté volání
     * (chyba programu před odesláním) zprávu nespotřebuje – jinak by `core` po opravě mezní doby nemohl odeslat.
     */
    @Test
    fun odmitnuteVolaniZpravuNespotrebuje() = runTest {
        val c = Citac()
        val o = odesilac(c)
        val z = zprava()
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 1_999) }
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 20_001) }
        assertFalse(z.odeslana.load(), "mez mezní doby nesmí spotřebovat zprávu")
        assertEquals(0, c.volani)
        assertIs<EetResult.Prijato>(o.odesli(z, 2_000).result)
        assertTrue(z.odeslana.load())
        assertEquals(1, c.volani)

        val jina = zprava(prostredi = EetEnvironment.PRODUKCE)
        assertFailsWith<IllegalArgumentException> { o.odesli(jina, 2_000) }
        assertFalse(jina.odeslana.load(), "jiné prostředí nesmí spotřebovat zprávu")
    }

    /** Zpráva se spotřebuje i při neúspěchu výměny (SIT): druhé odeslání téže zprávy je vždy chyba programu. */
    @Test
    fun zpravaSeSpotrebujeIPriChybeSite() = runTest {
        val c = Citac()
        val o = odesilac(c) { throw IOException("reset") }
        val z = zprava()
        assertEquals(DuvodNedoruceni.SIT, assertIs<EetResult.Nedoruceno>(o.odesli(z, 2_000).result).duvod)
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 2_000) }
        assertEquals(1, c.volani)
    }

    private class TestovaciError : Error("TAJNE")

    /** `Error` z výměny propadne (nemaskuje se jako `SIT`, docs/20 O-9). */
    @Test
    fun errorZVymenyPropadne() = runTest {
        val o = odesilac { throw TestovaciError() }
        assertFailsWith<TestovaciError> { o.odesli(zprava(), 2_000) }
    }

    /** B7: povolená zpráva se převezme jen z povoleného typu; text obalu (může nést požadavek) ne. */
    @Test
    fun popisSiteZpravaJenZPovolenehoTypu() = runTest {
        class ConnectException(m: String) : IOException(m)
        val o = odesilac { throw IOException("POST eic_popl=\"$EIC\"", ConnectException("Connection refused")) }
        val r = assertIs<EetResult.Nedoruceno>(o.odesli(zprava(), 2_000).result)
        assertEquals("IOException<ConnectException: Connection refused", r.popis)
    }

    /** Povolený typ hlouběji než 3 úrovně se nepoužije (řetěz max. 3, docs/20 kap. 3.2). */
    @Test
    fun popisSiteNejvyseTriUrovne() {
        class UnknownHostException(m: String) : IOException(m)
        val e = IOException("a", IOException("b", IOException("c", UnknownHostException("host.example"))))
        assertEquals("IOException<IOException<IOException", popisSite(e))
    }

    /** Dlouhá zpráva povoleného typu s řídicími znaky: popis ≤ 200 znaků, bez CR/LF. */
    @Test
    fun popisSiteOcistenyAOmezeny() {
        class SocketTimeoutException(m: String) : IOException(m)
        val p = popisSite(SocketTimeoutException("timeout\r\nX-Injected: 1 " + "a".repeat(500)))
        assertTrue(p.length <= 200, "${p.length}")
        assertFalse(p.contains('\r') || p.contains('\n'), p)
        assertTrue(p.startsWith("SocketTimeoutException: timeout X-Injected"), p)
    }

    @Test
    fun popisSiteBezZpravy() {
        class UnknownHostException : IOException()
        assertEquals("UnknownHostException", popisSite(UnknownHostException()))
        assertEquals("IllegalStateException", popisSite(IllegalStateException("closed: $EIC")))
    }

    /** Factory si množinu zkopíruje: pozdější změna množiny volajícího povolená prostředí nerozšíří ani nezúží. */
    @Test
    fun factoryKopirujeMnozinuPovolenych() {
        val rozsirovana = mutableSetOf<EetEnvironment>()
        val f1 = ktorEetOdesilacFactory(rozsirovana)
        rozsirovana += pg
        assertFailsWith<IllegalArgumentException> { f1.vytvor(pg) }

        val zuzovana = mutableSetOf(pg)
        val f2 = ktorEetOdesilacFactory(zuzovana)
        zuzovana.clear()
        assertEquals(pg, f2.vytvor(pg).prostredi)
    }

    /** `durationMillis` měří jen výměnu: čas mezi přípravou a odesláním (≤ 60 s) se nezapočítá. */
    @Test
    fun durationMeriJenVymenu() = runTest {
        val cas = testScheduler.timeSource
        val z = zprava(cas = cas)
        delay(30_000)
        val o = odesilac(cas = cas) {
            delay(700)
            SurovaOdpoved.Telo(200, "tx", null, potvrzeni)
        }
        val v = o.odesli(z, 2_000)
        assertIs<EetResult.Prijato>(v.result)
        assertEquals(700L, v.durationMillis)
    }
}
