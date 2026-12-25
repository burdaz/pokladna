@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Systémové „dokončení po odchodu z aplikace“ (`beginBackgroundTask`; v testech náhrada). */
internal interface SystemovePozadi {
    /** Zahájí úlohu; [priVypršení] volá systém těsně před koncem času. `null` = nepovedlo se. */
    fun zacni(priVypsreni: () -> Unit): ULong?

    fun skonci(id: ULong)

    /** Zbývající čas na pozadí v sekundách. */
    fun zbyvaS(): Double
}

/** [nazev] úlohy je vidět v diagnostice systému (doslání tržeb × soubory exportu). */
internal class UIKitSystemovePozadi(private val nazev: String = NAZEV_DOSLANI) : SystemovePozadi {
    override fun zacni(priVypsreni: () -> Unit): ULong? {
        val id = UIApplication.sharedApplication.beginBackgroundTaskWithName(nazev) {
            priVypsreni()
        }
        return id.takeIf { it != UIBackgroundTaskInvalid }
    }

    override fun skonci(id: ULong) = UIApplication.sharedApplication.endBackgroundTask(id)

    override fun zbyvaS(): Double = UIApplication.sharedApplication.backgroundTimeRemaining

    companion object {
        const val NAZEV_DOSLANI = "cz.ok3nko.pokladna.doslani"
        const val NAZEV_SOUBORY = "cz.ok3nko.pokladna.soubory"
    }
}

/**
 * Jedna systémová úloha na pozadí s právě jedním ukončením (stav v jednom atomickém poli): když expiration handler
 * doběhne dřív, než `zacni` vrátí `id`, ukončí se úloha hned po přiřazení.
 */
internal class JednaUloha(private val system: SystemovePozadi) {
    private val stav = AtomicLong(NEZACATO)

    /** `false` = systém úlohu nedal. [priVypsreni] se volá z handleru; úloha se ukončí sama po něm. */
    fun zacni(priVypsreni: () -> Unit): Boolean {
        val id = system.zacni {
            priVypsreni()
            skonci()
        } ?: return false
        // handler mohl doběhnout před přiřazením id: pak je stav SKONCENO a ukončí se tady
        if (!stav.compareAndSet(NEZACATO, id.toLong())) system.skonci(id)
        return true
    }

    /** Idempotentní. */
    fun skonci() {
        while (true) {
            val s = stav.load()
            if (s == SKONCENO) return
            if (stav.compareAndSet(s, SKONCENO)) {
                if (s != NEZACATO) system.skonci(s.toULong())
                return
            }
        }
    }

    private companion object {
        const val NEZACATO = -1L
        const val SKONCENO = -2L
    }
}

private val REZERVA_SYSTEMU: Duration = 5.seconds
private val MAX_PO_ODCHODU: Duration = 25.seconds

/**
 * Dokončení doslání po odchodu z aplikace (docs/52 kap. 4.2, Q6 A): při `didEnterBackground` s otevřenou DB a
 * čekajícími tržbami zahájí `beginBackgroundTask` a pustí dávku s rozpočtem `min(zbývá − 5 s, 25 s)`. Spouštěč je
 * `SIT` (ruší backoff) **jen po změně sítě od posledního pokusu**, jinak `PLAN` (O-3): `SIT` při každém odchodu by
 * rušil backoff, který chrání FS. Vypršení času dávku ani HTTP neruší (invariant 3): jen ukončí systémovou úlohu.
 * Při odchodu se přepočítají oznámení (připomínka 2 h, „lhůta končí“), při návratu se připomínka zruší. Po dávce
 * rozhoduje čerstvý stav fronty a systémová úloha skončí až po zadání oznámení (nejvýš [STROP_OZNAMENI]).
 */
internal class PokracovaniNaPozadi(
    private val system: SystemovePozadi,
    private val scope: CoroutineScope,
    private val prostredi: Set<EetEnvironment>,
    private val fronta: (EetEnvironment) -> EetFronta?,
    private val planovac: PlanovacBgTask,
    private val zmenaSite: () -> Boolean,
    private val logger: Logger?,
) : PosluchacAplikace {
    override fun poAktivaci(chranenaData: Boolean) {
        for (p in prostredi) planovac.priNavratu(p)
    }

    override fun poOdchoduNaPozadi() {
        for (p in prostredi) {
            try {
                odchod(p)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w(tag = TAG_POZADI) { "odchod: ${e::class.simpleName}" }
            }
        }
    }

    private fun odchod(p: EetEnvironment) {
        val f = fronta(p)
        val stav = f?.stav?.value
        // bez otevřené DB nebo před prvním přepočtem se o tržbách nic neví
        if (f == null || stav == null || !stav.prepocteno) return
        planovac.priOdchodu(p, stav)
        val davka = stav.cekajici > 0 || stav.aktivni == AktivitaFronty.Bezi
        // i bez dávky: systémová úloha jen na dokončení zadaných oznámení (O1), jinak by je uspání procesu předběhlo
        if (davka || planovac.oznamuje(p)) pokracuj(p, f, davka)
    }

    private fun pokracuj(p: EetEnvironment, f: EetFronta, davka: Boolean) {
        val uloha = JednaUloha(system)
        val skonci = uloha::skonci
        if (!uloha.zacni {}) return
        val limit = minOf((system.zbyvaS() - REZERVA_SYSTEMU.inWholeSeconds).seconds, MAX_PO_ODCHODU)
        // změna sítě se spotřebuje jen při skutečné dávce
        val spoustec = when {
            !davka -> null
            zmenaSite() -> Spoustec.SIT
            else -> Spoustec.PLAN
        }
        val zacatekS = planovac.ted()
        scope.launch {
            try {
                if (spoustec != null) {
                    if (limit.isPositive()) f.zpracuj(spoustec, limit)
                    // čerstvý stav po dávce (O1); N14 a konec backoffu tržby se naplánují i na pozadí (O2)
                    planovac.poDavceNaPozadi(p, null, f.aktualniStav(), zacatekS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w(tag = TAG_POZADI) { "odchod.davka: ${e::class.simpleName}" }
            } finally {
                withContext(NonCancellable) { planovac.pockejNaOznameni() }
                skonci()
            }
        }
    }
}

/**
 * Po zpřístupnění chráněných dat (`UIApplicationProtectedDataDidBecomeAvailable`) se **jen v popředí** a bez otevřeného
 * jádra zavolá `RelaceDb.poNavratu` (znovu otevře DB, docs/52 kap. 3.2, P6, K3). Na pozadí nic: `znovuOtevrit()` by
 * v PG zakládalo DB a pustilo `START` bez limitu; doslání na pozadí zajistí znovu naplánované úlohy (K1).
 */
internal class OtevreniPoOdemceni(
    private val vPopredi: () -> Boolean,
    private val jadroOtevrene: () -> Boolean,
    private val poNavratu: suspend (odemceno: Boolean) -> Unit,
    private val scope: CoroutineScope,
    private val logger: Logger?,
) : PosluchacAplikace {
    override fun poZpristupneniChranenychDat() {
        if (!vPopredi() || jadroOtevrene()) return
        scope.launch {
            try {
                poNavratu(true)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w(tag = TAG_POZADI) { "odemceni: ${e::class.simpleName}" }
            }
        }
    }
}
