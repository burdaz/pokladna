@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_monitor_t
import platform.Network.nw_path_status_satisfied
import platform.darwin.dispatch_queue_create

/** Zdroj stavu sítě (v testech náhrada za `NWPathMonitor`). Zpětné volání může přijít z libovolného vlákna. */
internal interface ZdrojSite {
    /** Spustí sledování; [poZmene] dostane po startu aktuální stav a pak každou změnu (`true` = `satisfied`). */
    fun spust(poZmene: (dostupna: Boolean) -> Unit)

    fun zastav()
}

/** `NWPathMonitor` (C API `nw_path_monitor_*`) na vlastní sériové frontě. */
internal class NwZdrojSite : ZdrojSite {
    private val fronta = dispatch_queue_create("cz.ok3nko.pokladna.sit", null)
    private var monitor: nw_path_monitor_t = null

    override fun spust(poZmene: (dostupna: Boolean) -> Unit) {
        zastav()
        val m = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(m) { cesta ->
            poZmene(nw_path_get_status(cesta) == nw_path_status_satisfied)
        }
        nw_path_monitor_set_queue(m, fronta)
        nw_path_monitor_start(m)
        monitor = m
    }

    override fun zastav() {
        monitor?.let { nw_path_monitor_cancel(it) }
        monitor = null
    }
}

/** Nejméně 30 s mezi dvěma reakcemi na obnovení sítě (docs/52 kap. 4.2, E7). */
internal const val OKNO_SITE_IOS_MS = 30_000L

/**
 * Obnovení sítě v popředí (docs/52 kap. 4.2, E7). Monitor běží **jen v popředí** (start po `didBecomeActive`, konec po
 * odchodu na pozadí). Přechod na `satisfied` spustí `zpracujSit` pro prostředí s otevřenou DB, nejvýš 1× za 30 s
 * (obnovení uvnitř okna se odloží na konec okna). První stav po startu monitoru je jen základ: obnovení je až přechod
 * z `false` na `true`, i přes zastavení monitoru na pozadí.
 *
 * Přechod se navíc pamatuje ([zmenaSiteOdPokusu]) pro [PokracovaniNaPozadi]: `SIT` (ruší backoff) se při odchodu
 * z aplikace použije jen po změně sítě od posledního pokusu (docs/52 kap. 4.2, O-3).
 */
internal class SitIos(
    private val zdroj: ZdrojSite,
    private val scope: CoroutineScope,
    private val prostredi: Set<EetEnvironment>,
    private val vPopredi: () -> Boolean,
    private val maOtevrenou: (EetEnvironment) -> Boolean,
    private val zpracujSit: suspend (EetEnvironment) -> Unit,
    private val monoMs: () -> Long,
    private val logger: Logger?,
) : PosluchacAplikace {
    private val zamek = ZamekIos()
    private var bezi = false
    private var dostupna: Boolean? = null
    private var zmenaOdPokusu = false
    private var posledniAkceMs: Long? = null
    private var odlozena = false

    override fun poAktivaci(chranenaData: Boolean) {
        val spustit = zamek.pod { (!bezi).also { bezi = true } }
        if (spustit) zdroj.spust(::poZmene)
    }

    override fun poOdchoduNaPozadi() {
        val zastavit = zamek.pod { bezi.also { bezi = false } }
        if (zastavit) zdroj.zastav()
    }

    /** `true`, když se od posledního volání obnovila síť (a příznak se vynuluje). Volá odchod z aplikace. */
    fun spotrebujZmenuSite(): Boolean = zamek.pod { zmenaOdPokusu.also { zmenaOdPokusu = false } }

    /** Zpětné volání monitoru (libovolné vlákno). */
    internal fun poZmene(satisfied: Boolean) {
        val obnovena = zamek.pod {
            val predchozi = dostupna
            dostupna = satisfied
            predchozi == false && satisfied
        }
        if (obnovena) obnovenaSit()
    }

    private fun obnovenaSit() {
        zamek.pod { zmenaOdPokusu = true }
        val cekat = zamek.pod {
            val t = monoMs()
            val posledni = posledniAkceMs
            when {
                posledni == null || t < posledni || t - posledni >= OKNO_SITE_IOS_MS -> {
                    posledniAkceMs = t
                    0L
                }

                !odlozena -> {
                    odlozena = true
                    posledni + OKNO_SITE_IOS_MS - t
                }

                else -> -1L
            }
        }
        when {
            cekat == 0L -> akce()

            cekat > 0 -> scope.launch {
                delay(cekat)
                zamek.pod {
                    odlozena = false
                    posledniAkceMs = monoMs()
                }
                akce()
            }
        }
    }

    private fun akce() {
        try {
            if (!vPopredi()) return
            for (p in prostredi) {
                if (!maOtevrenou(p)) continue
                zamek.pod { zmenaOdPokusu = false }
                scope.launch {
                    try {
                        zpracujSit(p)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                        logger?.w(tag = TAG_POZADI) { "sit.zpracuj: ${e::class.simpleName}" }
                    }
                }
            }
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "sit.akce: ${e::class.simpleName}" }
        }
    }
}
