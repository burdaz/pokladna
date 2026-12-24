@file:OptIn(ExperimentalForeignApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGProcessingTaskRequest
import platform.BackgroundTasks.BGTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.dateWithTimeIntervalSinceNow
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/** `BGTaskScheduler.submit` (docs/52 kap. 4.2). Log jen druh úlohy a kód chyby. */
internal class PlanovacUlohIosSystem(private val logger: Logger?) : PlanovacUlohIos {
    override fun odesli(druh: DruhUlohy, zaS: Long): Boolean = memScoped {
        val pozadavek: BGTaskRequest = when (druh) {
            DruhUlohy.OBNOVA -> BGAppRefreshTaskRequest(identifier = druh.id)

            DruhUlohy.ZPRACOVANI -> BGProcessingTaskRequest(identifier = druh.id).also {
                it.requiresNetworkConnectivity = true
                it.requiresExternalPower = false
            }
        }
        pozadavek.earliestBeginDate = NSDate.dateWithTimeIntervalSinceNow(zaS.coerceAtLeast(0).toDouble())
        val chyba = alloc<ObjCObjectVar<NSError?>>()
        val ok = BGTaskScheduler.sharedScheduler.submitTaskRequest(pozadavek, chyba.ptr)
        if (!ok) logger?.w(tag = TAG_POZADI) { "bgtask.submit ${druh.name}: kod=${chyba.value?.code}" }
        ok
    }

    override fun zrusVse() {
        BGTaskScheduler.sharedScheduler.cancelAllTaskRequests()
    }
}

/** Registrace obslužných funkcí úloh (v testech náhrada za `BGTaskScheduler`). */
internal interface RegistratorUloh {
    /** `false` = systém registraci odmítl. Druhá registrace téhož identifikátoru by aplikaci ukončila. */
    fun registruj(druh: DruhUlohy, obsluha: (DokonceniUlohy) -> Unit): Boolean
}

internal object BgTaskRegistrator : RegistratorUloh {
    override fun registruj(druh: DruhUlohy, obsluha: (DokonceniUlohy) -> Unit): Boolean =
        BGTaskScheduler.sharedScheduler.registerForTaskWithIdentifier(druh.id, usingQueue = null) { task ->
            if (task != null) {
                val uloha = DokonceniUlohy { task.setTaskCompletedWithSuccess(it) }
                // vypršení: jen ohlásit konec, dávku ani HTTP neušetřit zrušením (invariant 3, docs/52 kap. 4.5, D1)
                task.expirationHandler = { uloha.dokonci(false) }
                obsluha(uloha)
            }
        }
}

/**
 * Registrace úloh jednou za proces (docs/52 kap. 4.4, Q9 A): první krok `startPokladnaDi()`, **vždy**, i při
 * `Zablokovano` (každý povolený identifikátor musí mít obsluhu a registrace musí skončit do konce
 * `didFinishLaunching`). Druhé volání nic nedělá.
 */
internal class RegistraceUloh(
    private val registrator: RegistratorUloh,
    private val obsluha: (DruhUlohy, DokonceniUlohy) -> Unit,
    private val logger: Logger?,
) {
    private val hotovo = AtomicBoolean(false)

    fun zaregistruj() {
        if (!hotovo.compareAndSet(expectedValue = false, newValue = true)) return
        for (druh in DruhUlohy.entries) {
            val ok = registrator.registruj(druh) { uloha -> obsluha(druh, uloha) }
            if (!ok) logger?.w(tag = TAG_POZADI) { "bgtask.registrace ${druh.name} odmítnuta" }
        }
    }
}
