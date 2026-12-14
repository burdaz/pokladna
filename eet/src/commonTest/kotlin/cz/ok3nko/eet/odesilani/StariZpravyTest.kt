@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.Pripravky.NOW
import cz.ok3nko.eet.odesilani.Pripravky.dataEl
import cz.ok3nko.eet.odesilani.Pripravky.hlavicka
import cz.ok3nko.eet.transport.SurovaOdpoved
import kotlinx.coroutines.test.runTest
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/**
 * Stáří připravené zprávy podle monotónních I reálných hodin (docs/20 kap. 0.0c, S1).
 * Monotónní hodiny ve spánku zařízení stojí, reálné se dají posunout – zastaralá je zpráva, kterou za
 * zastaralou označí kterékoli z nich. Hranice: `jeCerstva` 50 s / −5 s, pojistka v `odesli` 60 s / −15 s.
 */
class StariZpravyTest {

    private val pg = EetEnvironment.PLAYGROUND

    private val potvrzeni = "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body>" +
        "<Odpoved><Hlavicka uuid_zpravy=\"u\" dat_prij=\"2027-01-09T04:25:29+01:00\"/>" +
        "<Potvrzeni pok=\"b3a09b52-7c87-4014-a496-4c7a53cf9125-ff\" test=\"true\"/></Odpoved></s:Body></s:Envelope>"

    /** Virtuální hodiny: monotónní ([mono]) a reálné ([realne], s od epochy), na začátku `dat_odesl` = [NOW]. */
    private class Hodiny {
        val mono = TestTimeSource()

        @Volatile var realne = NOW
    }

    private class Citac {
        @Volatile var volani = 0
    }

    private fun odesilac(h: Hodiny, c: Citac) =
        KtorEetOdesilac(pg, mockKlient { error("MockEngine se nemá volat") }, h.mono, { h.realne }) {
            c.volani++
            SurovaOdpoved.Telo(200, "tx", null, potvrzeni)
        }

    private fun zprava(h: Hodiny) = Pripravky.zprava(cas = h.mono, realnyCas = { h.realne })

    /** `odesli` zprávu odmítne (IAE), výměnu nezavolá a zprávu nespotřebuje. */
    private suspend fun odmitne(o: KtorEetOdesilac, z: PripravenaZprava, c: Citac) {
        val pred = c.volani
        assertFailsWith<IllegalArgumentException> { o.odesli(z, 2_000) }
        assertEquals(pred, c.volani, "výměna se nesmí zavolat")
        assertFalse(z.odeslana.load(), "odmítnutá zpráva se nespotřebuje")
    }

    private suspend fun projde(o: KtorEetOdesilac, z: PripravenaZprava) {
        assertIs<EetResult.Prijato>(o.odesli(z, 2_000).result)
    }

    // (a) spánek: monotónní hodiny stojí, reálný čas běží
    @Test
    fun spanekZarizeniMonotonniStojiRealnyBezi() = runTest {
        val h = Hodiny()
        val c = Citac()
        val o = odesilac(h, c)
        val z = zprava(h)
        assertTrue(z.jeCerstva())
        h.realne += 2.hours.inWholeSeconds
        assertFalse(z.jeCerstva(), "po 2 h spánku je zpráva zastaralá, i když monotónní hodiny stojí")
        odmitne(o, z, c)
    }

    // (b) hodiny posunuté dopředu po přípravě
    @Test
    fun hodinyPosunuteDopredu() = runTest {
        val h = Hodiny()
        val c = Citac()
        val o = odesilac(h, c)
        val z = zprava(h)
        h.mono += 1.seconds
        h.realne += 61
        assertFalse(z.jeCerstva())
        odmitne(o, z, c)
    }

    // (c) hodiny posunuté dozadu: tolerance −5 s v jeCerstva, −15 s v pojistce odesli
    @Test
    fun hodinyPosunuteDozadu() = runTest {
        val h = Hodiny()
        val c = Citac()
        val o = odesilac(h, c)
        val z = zprava(h)
        h.realne = NOW - 4
        assertTrue(z.jeCerstva(), "−4 s")
        h.realne = NOW - 5
        assertTrue(z.jeCerstva(), "−5 s = hranice")
        h.realne = NOW - 6
        assertFalse(z.jeCerstva(), "−6 s")
        h.realne = NOW - 10
        assertFalse(z.jeCerstva(), "−10 s")

        // pojistka: hystereze −15 s (korekce hodin mezi jeCerstva a odesli zprávu neshodí)
        h.realne = NOW - 16
        odmitne(o, z, c)
        h.realne = NOW - 15
        projde(o, z)
        assertEquals(1, c.volani)
    }

    // (d) hranice 50/60 s pro reálný čas (monotónní hodiny stojí)
    @Test
    fun hraniceRealnehoCasu() = runTest {
        val h = Hodiny()
        val c = Citac()
        val o = odesilac(h, c)
        val z = zprava(h)
        h.realne = NOW + 50
        assertTrue(z.jeCerstva(), "50 s")
        h.realne = NOW + 51
        assertFalse(z.jeCerstva(), "51 s – core neodešle")
        h.realne = NOW + 61
        odmitne(o, z, c)
        h.realne = NOW + 60
        projde(o, z) // hystereze: pojistka až nad 60 s
        assertEquals(1, c.volani)
    }

    // (e) monotónní hranice beze změny (reálné hodiny stojí na dat_odesl)
    @Test
    fun hraniceMonotonnihoCasu() = runTest {
        val h = Hodiny()
        val c = Citac()
        val o = odesilac(h, c)
        val z = zprava(h)
        h.mono += 50.seconds
        assertTrue(z.jeCerstva())
        h.mono += 1.milliseconds
        assertFalse(z.jeCerstva())
        h.mono += 10.seconds
        odmitne(o, z, c) // 60 s + 1 ms
        val z2 = zprava(h)
        h.mono += 60.seconds
        projde(o, z2)
    }

    // Odesílač předá své reálné hodiny do přípravy (interní konstruktor → PripravenaZprava).
    @Test
    fun odesilacPredaRealneHodinyPriprave() {
        val h = Hodiny()
        val z = assertIs<Priprava.Ok>(odesilac(h, Citac()).priprav(FakeSigner(), hlavicka(), dataEl)).zprava
        assertTrue(z.jeCerstva())
        h.realne += 2.hours.inWholeSeconds
        assertFalse(z.jeCerstva())
    }

    // Produkce: veřejná příprava měří reálné stáří od dat_odesl podle epochSecondsNow.
    @Test
    fun produkcniPripravaPouzivaEpochSecondsNow() {
        fun z(datOdesl: Long) = assertIs<Priprava.Ok>(
            EetPriprava.priprav(pg, FakeSigner(), TrzbaHlavicka.prvni(datOdesl, null), dataEl),
        ).zprava
        assertTrue(z(epochSecondsNow()).jeCerstva())
        assertFalse(z(epochSecondsNow() - 2.hours.inWholeSeconds).jeCerstva(), "dat_odesl před 2 h")
        assertFalse(z(epochSecondsNow() + 60).jeCerstva(), "dat_odesl v budoucnosti")
    }
}
