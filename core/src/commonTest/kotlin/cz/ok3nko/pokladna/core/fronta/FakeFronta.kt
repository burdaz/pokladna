@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.EetOdesilac
import cz.ok3nko.eet.odesilani.EetOdesilacFactory
import cz.ok3nko.eet.odesilani.EetPriprava
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.fetchAndIncrement
import kotlin.concurrent.atomics.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

// Fake fronty EET (docs/28 kap. 15): odesílač podle skriptu, úložiště klíčů, plánovač. Vše bez sítě.

/** POK odpovídající prostředí (39 znaků; PG `-ff`). */
internal fun pokPro(uuid: String, p: EetEnvironment) = if (p == EetEnvironment.PLAYGROUND) "$uuid-ff" else "$uuid-01"

/** Blokující čekání bez korutin (zaseklý podpis): nejvýš [max]. */
internal fun zablokuj(uvolnit: AtomicBoolean, max: Duration = 30.seconds) {
    val z = TimeSource.Monotonic.markNow()
    @Suppress("ControlFlowWithEmptyBody")
    while (!uvolnit.load() && z.elapsedNow() < max) {
        // aktivní čekání: zaseklý podpis (commonTest bez blokujícího API)
    }
}

internal class FakeSigner(override val certificateDer: ByteArray, private val pri: () -> Unit) : EetSigner {
    override fun sign(data: ByteArray): ByteArray {
        pri()
        return ByteArray(256) { 1 }
    }
}

/** Úložiště klíčů: počítá podepisovače a podpisy; [priPodpisu] = chování `sign` (výjimka, blokování). */
internal class FakeKlice : UlozisteKlicu {
    val podepisovacu = AtomicInt(0)
    val podpisu = AtomicInt(0)
    var vyjimkaPodepisovace: Throwable? = null
    var priPodpisu: () -> Unit = {}
    val aliasy = AtomicReference<List<String>>(emptyList())

    override fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner {
        podepisovacu.fetchAndIncrement()
        aliasy.update { it + alias }
        vyjimkaPodepisovace?.let { throw it }
        return FakeSigner(certifikatDer) {
            podpisu.fetchAndIncrement()
            priPodpisu()
        }
    }
}

/** Odesílač podle skriptu; `priprav` = skutečná [EetPriprava.priprav] (reálné hodiny, docs/28 nález 8). */
internal class FakeOdesilac(override val prostredi: EetEnvironment) : EetOdesilac {
    val odeslane = AtomicReference<List<PripravenaZprava>>(emptyList())
    val pocet: Int get() = odeslane.load().size

    /** Odpověď na odeslání; výchozí `Prijato` se shodným UUID a příznakem prostředí. */
    var odpoved: suspend (PripravenaZprava, Long) -> OdeslaniVysledek = { z, _ -> prijato(z) }

    /** Vstupy přípravy (hlavička, `<v4:Data>` přesně tak, jak je fronta předala – kontrolor 3). */
    val pripravene = AtomicReference<List<Pair<TrzbaHlavicka, String>>>(emptyList())

    override fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava {
        pripravene.update { it + (hlavicka to dataElement) }
        return EetPriprava.priprav(prostredi, signer, hlavicka, dataElement)
    }

    override suspend fun odesli(zprava: PripravenaZprava, timeoutMs: Long): OdeslaniVysledek {
        require(zprava.prostredi == prostredi)
        odeslane.update { it + zprava }
        return odpoved(zprava, timeoutMs)
    }

    fun prijato(
        z: PripravenaZprava,
        datPrij: Long = z.datOdesl,
        varovani: List<cz.ok3nko.eet.api.Varovani> = emptyList(),
    ) = vysledek(
        EetResult.Prijato(
            pokPro(z.uuidZpravy, prostredi),
            z.uuidZpravy,
            datPrij,
            prostredi == EetEnvironment.PLAYGROUND,
            varovani,
            false,
            200,
            "tx-1",
        ),
        z,
    )

    fun vysledek(r: EetResult, z: PripravenaZprava) = OdeslaniVysledek(r, 40, z.velikostB)
}

internal class FakeOdesilacFactory(val odesilace: Map<EetEnvironment, EetOdesilac>, var vyjimka: Throwable? = null) :
    EetOdesilacFactory {
    val vytvoreni = AtomicInt(0)

    override fun vytvor(prostredi: EetEnvironment): EetOdesilac {
        vytvoreni.fetchAndIncrement()
        vyjimka?.let { throw it }
        return odesilace[prostredi] ?: throw IllegalArgumentException("nepovolené prostředí")
    }
}

internal class FakePlanovac : PlanovacOdesilani {
    val plany = AtomicReference<List<Duration>>(emptyList())
    val upozorneni = AtomicReference<List<Long>>(emptyList())
    val zruseni = AtomicInt(0)
    val vyzvy = AtomicReference<List<Boolean>>(emptyList())

    /** Výjimka z [naplanuj] (platformní chyba plánovače); plán se pak nezaznamená. */
    var vyjimka: Throwable? = null

    override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) {
        vyjimka?.let { throw it }
        plany.update { it + nejdrive }
    }

    override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) = upozorneni.update { it + cas }

    override fun vyzvaAktualizace(prostredi: EetEnvironment, plati: Boolean) = vyzvy.update { it + plati }

    override fun zrusUpozorneni(prostredi: EetEnvironment) {
        zruseni.fetchAndIncrement()
    }
}

/** Sada fake pro jedno prostředí. */
internal class FakeEet(prostredi: EetEnvironment = EetEnvironment.PLAYGROUND, verze: Int = 7) {
    val odesilac = FakeOdesilac(prostredi)
    val tovarna = FakeOdesilacFactory(mapOf(prostredi to odesilac))
    val klice = FakeKlice()
    val planovac = FakePlanovac()
    val parametry = ParametryEet(tovarna, klice, planovac, verze)
}
