@file:OptIn(ExperimentalForeignApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.printing

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCentralManagerOptionShowPowerAlertKey
import platform.CoreBluetooth.CBManager
import platform.CoreBluetooth.CBManagerAuthorizationAllowedAlways
import platform.CoreBluetooth.CBManagerAuthorizationNotDetermined
import platform.CoreBluetooth.CBManagerAuthorizationRestricted
import platform.CoreBluetooth.CBManagerState
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.darwin.NSObject
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/** Oprávnění Bluetooth aplikace (`CBManager.authorization`); čtení dialog nevyvolá. */
internal enum class OpravneniBt { NEURCENO, ZAKAZANO, OMEZENO, POVOLENO }

/** Stav rádia z centrálu (`CBManagerState`); [NEZNAMY] = `unknown` nebo `resetting`. */
internal enum class StavRadia { NEZNAMY, ZAPNUTO, VYPNUTO, NEPODPOROVANO, NEPOVOLENO }

/**
 * Jediný vlastní `CBCentralManager`, jen pro stav rádia (docs/53 kap. 6.4: Kable stav svého centrálu nezveřejňuje).
 * Vzniká **jen po akci obsluhy** ([zajisti]); konstruktor CoreBluetooth nepoužije. Systémové upozornění „Zapněte
 * Bluetooth“ je vypnuté, UI má vlastní návod.
 *
 * @param tovarna vytvoří centrál a hlásí mu změny stavu; vrácený objekt se drží po celou dobu (delegát je slabý)
 */
internal class CentralBluetooth(
    private val opravneniSystemu: () -> OpravneniBt = ::opravneniCoreBluetooth,
    private val tovarna: ((StavRadia) -> Unit) -> Any = ::CentralCoreBluetooth,
) {
    private val mStav = MutableStateFlow<StavRadia?>(null)
    private val posluchaci = MutableStateFlow<List<() -> Unit>>(emptyList())

    // `lazy` je i na Native synchronizovaný: centrál vznikne nejvýš jednou
    private val central: Any by lazy { tovarna(::prijmi) }

    fun opravneni(): OpravneniBt = opravneniSystemu()

    /** Poslední známý stav rádia; `null` = centrál ještě není nebo nic neohlásil. */
    fun posledni(): StavRadia? = mStav.value

    /** Vytvoří centrál. S [OpravneniBt.NEURCENO] tím iOS ukáže systémový dotaz na oprávnění. */
    fun zajisti() {
        central
    }

    /**
     * Počká nejvýš [limitMs] na ustálený stav; `null` = nepřišel. `unauthorized` se nebere (po povolení je zastaralý,
     * o oprávnění rozhoduje [opravneni]).
     */
    suspend fun cekej(limitMs: Long): StavRadia? = withTimeoutOrNull(limitMs) {
        mStav.first { it != null && it != StavRadia.NEZNAMY && it != StavRadia.NEPOVOLENO }
    }

    fun pridej(posluchac: () -> Unit) = posluchaci.update { it + posluchac }

    fun odeber(posluchac: () -> Unit) = posluchaci.update { seznam -> seznam.filter { it != posluchac } }

    /** Volá se z delegáta v bloku Objective-C: nesmí vyhodit výjimku. */
    private fun prijmi(stav: StavRadia) {
        mStav.value = stav
        posluchaci.value.forEach { runCatching(it) }
    }
}

/** Jeden centrál na proces; konstrukce CoreBluetooth nepoužije. */
internal val centralProcesu = CentralBluetooth()

internal fun opravneniCoreBluetooth(): OpravneniBt = when (CBManager.authorization) {
    CBManagerAuthorizationAllowedAlways -> OpravneniBt.POVOLENO
    CBManagerAuthorizationNotDetermined -> OpravneniBt.NEURCENO
    CBManagerAuthorizationRestricted -> OpravneniBt.OMEZENO
    else -> OpravneniBt.ZAKAZANO
}

internal fun stavRadia(stav: CBManagerState): StavRadia = when (stav) {
    CBManagerStatePoweredOn -> StavRadia.ZAPNUTO
    CBManagerStatePoweredOff -> StavRadia.VYPNUTO
    CBManagerStateUnsupported -> StavRadia.NEPODPOROVANO
    CBManagerStateUnauthorized -> StavRadia.NEPOVOLENO
    else -> StavRadia.NEZNAMY
}

/** Centrál jen pro stav; drží svého delegáta (CoreBluetooth ho drží slabě). */
private class CentralCoreBluetooth(onStav: (StavRadia) -> Unit) {
    private val delegat = DelegatStavu(onStav)

    @Suppress("unused") // drží se kvůli životnosti, volá jen delegáta
    private val manager = CBCentralManager(
        delegate = delegat,
        queue = null, // hlavní fronta
        options = mapOf<Any?, Any?>(CBCentralManagerOptionShowPowerAlertKey to false),
    )
}

private class DelegatStavu(private val onStav: (StavRadia) -> Unit) :
    NSObject(),
    CBCentralManagerDelegateProtocol {
    override fun centralManagerDidUpdateState(central: CBCentralManager) {
        runCatching { onStav(stavRadia(central.state)) }
    }
}
