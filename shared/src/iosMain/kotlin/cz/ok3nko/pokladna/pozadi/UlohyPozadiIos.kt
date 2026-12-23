@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.odesilani.EetOdesilac
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Druhy úloh na pozadí (docs/52 kap. 4.2, 4.3). Identifikátory musí být **totožné s
 * `BGTaskSchedulerPermittedIdentifiers` v `iosApp/iosApp/Info.plist`** (hlídá `tools/ci/kontrola-bgtask.sh`);
 * neznámý nebo neuvedený identifikátor shodí aplikaci při registraci.
 */
internal enum class DruhUlohy(val id: String, val spoustec: Spoustec, val limit: Duration) {
    /** `BGAppRefreshTask` (systém dá ≈ 30 s): rozpočet 25 s odpovídá KDoc `EetFronta.zpracuj`. */
    OBNOVA("cz.ok3nko.pokladna.doslani", Spoustec.PLAN, 25.seconds),

    /** `BGProcessingTask` s požadavkem na síť; ruší backoff jako `eet-sit` na Androidu (docs/16 kap. 5.8 R-h). */
    ZPRACOVANI("cz.ok3nko.pokladna.doslani-sit", Spoustec.SIT, 3.minutes),
    ;

    companion object {
        fun zId(id: String): DruhUlohy? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Rezerva dávky fronty (`FrontaEet.REZERVA_MS`, internal v `core`; shodu hlídá `StavFrontyTest`). Další výměna začne
 * jen při zbytku limitu > `timeout + rezerva`.
 */
internal const val REZERVA_DAVKY_MS = 2_000L

/** Nejmenší rozpočet, se kterým se vejde jedna výměna při nejdelší mezní době (docs/52 kap. 4.2, D2). */
internal val MIN_ROZPOCET_VYMENY: Duration = (EetOdesilac.MAX_TIMEOUT_MS + REZERVA_DAVKY_MS).milliseconds

/** Odstup znovu naplánované úlohy, která DB neotevřela (docs/52 kap. 4.5, K1). */
internal val ODSTUP_ZNOVU_PO_NEOTEVRENI: Duration = 15.minutes

/** Tenká vrstva nad `BGTaskScheduler` (v testech náhrada). */
internal interface PlanovacUlohIos {
    /** Zadá úlohu [druh] nejdřív za [zaS] sekund od teď (nahrazuje čekající požadavek); `false` = nepovedlo se. */
    fun odesli(druh: DruhUlohy, zaS: Long): Boolean

    /** Zruší všechny čekající požadavky. */
    fun zrusVse()
}

/**
 * Dokončení úlohy: `setTaskCompleted` se zavolá **právě jednou**, ať přijde první vypršení, normální konec,
 * nebo `finally` po výjimce (docs/52 kap. 4.5, K4). Bezpečné z libovolného vlákna.
 */
internal class DokonceniUlohy(private val konec: (uspech: Boolean) -> Unit) {
    private val hotovo = AtomicBoolean(false)

    /** Skutečně zavoláno `setTaskCompleted`? */
    val dokonceno: Boolean get() = hotovo.load()

    fun dokonci(uspech: Boolean) {
        if (hotovo.compareAndSet(expectedValue = false, newValue = true)) konec(uspech)
    }

    /** Pojistka ve `finally`: nedokončená úloha se ohlásí jako [uspech]. */
    fun dokonciPokudNe(uspech: Boolean) = dokonci(uspech)
}
