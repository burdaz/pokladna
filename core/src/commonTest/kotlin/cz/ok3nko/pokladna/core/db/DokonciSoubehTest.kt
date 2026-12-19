package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.rada.StavRadyTrezor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * `dokonci()` při souběhu dvou zápisů do trezoru (docs/25 kap. 3.4, docs/28 kap. 13.4): počká i na zápis vyšší hodnoty,
 * který vznikl, zatímco se první zápis teprve spouštěl. Proložení je řízené ([Prolozeni]), nezávisí na náhodě.
 */
class DokonciSoubehTest {
    /** Trezor, kterému zápis hodnoty [pomala] trvá do uvolnění; pamatuje si poslední zapsanou hodnotu. */
    private class PomalyTrezor(private val pomala: Long) : ZarizeniTrezor by FakeTrezor(produkcni = true) {
        @Volatile
        var zapsano: Long? = null

        @Volatile
        var uvolneno = false

        private fun zapis(hodnota: Long): Boolean {
            if (hodnota == pomala) pockej { uvolneno }
            zapsano = hodnota
            return true
        }

        override fun ulozCasFs(prostredi: EetEnvironment, cas: Long) = zapis(cas)

        override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady) = zapis(stav.posledni)
    }

    /**
     * Dispečer scope: hned po odeslání první úlohy (uvnitř jejího spuštění) provede [mezitim], tedy druhý zápis
     * předběhne dokončení prvního volání.
     */
    private class Prolozeni : CoroutineDispatcher() {
        @Volatile
        var mezitim: (() -> Unit)? = null

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            // odebrat před odesláním: pokračování první úlohy jde sem také, z jiného vlákna
            val m = mezitim
            mezitim = null
            Dispatchers.Default.dispatch(context, block)
            m?.invoke()
        }
    }

    private fun soubeh(nizsi: Long, vyssi: Long, zapis: StavRadyTrezor.(Long) -> Unit) = sCore { a ->
        val c = Otevirac(a).prodejni(EetEnvironment.PRODUKCE)
        val trezor = PomalyTrezor(vyssi)
        val prolozeni = Prolozeni()
        val scope = CoroutineScope(Job() + prolozeni)
        try {
            val s = StavRadyTrezor(
                BezpecnyTrezor(trezor, null),
                EetEnvironment.PRODUKCE,
                scope,
                c.zapis,
                { FakeCas.TED },
                null,
            )
            prolozeni.mezitim = {
                pockej { trezor.zapsano == nizsi }
                s.zapis(vyssi)
            }
            realne {
                s.zapis(nizsi)
                assertEquals(nizsi, trezor.zapsano, "vyšší hodnota se ještě zapisuje")
                launchUvolneni(scope, trezor)
                s.dokonci()
                assertEquals(vyssi, trezor.zapsano, "dokonci() nepočkalo na zápis vyšší hodnoty")
            }
        } finally {
            trezor.uvolneno = true
            scope.cancel()
        }
    }

    private fun launchUvolneni(scope: CoroutineScope, trezor: PomalyTrezor) {
        scope.launch(Dispatchers.Default) {
            delay(UVOLNENI_MS)
            trezor.uvolneno = true
        }
    }

    @Test
    fun casFsPockaNaVyssiCas() = soubeh(FakeCas.TED, FakeCas.TED + 7) { poPrijeti(it, true) }

    @Test
    fun stavRadyPockaNaVyssiPoradi() = soubeh(1, 2) { poCommitu(StavRady(FakeCas.ROK, 1, it)) }

    private object FakeCas {
        /** 15. 1. 2027 (jako `FakeHodiny`). */
        const val TED = 1_800_000_000L
        const val ROK = 2027
    }

    private companion object {
        const val UVOLNENI_MS = 200L

        /** Aktivní čekání mimo korutinu (zápis do trezoru je blokující volání). */
        fun pockej(podminka: () -> Boolean) {
            val start = TimeSource.Monotonic.markNow()
            while (!podminka()) assertTrue(start.elapsedNow() < 5.seconds, "čekání v testu vypršelo")
        }
    }
}
