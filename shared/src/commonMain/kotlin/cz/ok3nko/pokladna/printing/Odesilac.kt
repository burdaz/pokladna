package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeSource

/** Zápis bloku se 10 s nepohnul (watchdog). */
class WatchdogTisku : Exception()

/** Jak skončilo posílání. */
sealed interface VysledekOdeslani {
    /** Vše odesláno; [bajtu] a [dobaMs] slouží k měření propustnosti, [blokB] = skutečný blok. */
    class Odeslano(val bajtu: Int, val dobaMs: Long, val blokB: Int) : VysledekOdeslani

    /** Zrušeno obsluhou; [dopsano] = rozepsaný příkaz se dokončil a šel `ESC @` (tiskárna je v čistém stavu). */
    class Zruseno(val dopsano: Boolean) : VysledekOdeslani
}

/**
 * Posílá dávky po blocích (docs/47 kap. 6.3): dávky se neslučují, mezi bloky prodleva a kontrola zrušení. Po zrušení
 * uprostřed příkazu se dopíše jeho zbytek (hlavička skutečná, data nulami) a `ESC @`, v `NonCancellable`; každý
 * zápis má stále watchdog.
 *
 * @param blokB `min(paketB, maxZapisB)`, nejméně 20
 */
class Odesilac(
    private val spojeni: PripojeniTisku,
    private val blokB: Int,
    private val prodlevaMs: Int,
    private val cas: TimeSource = TimeSource.Monotonic,
    private val zruseno: () -> Boolean = { false },
) {
    private var odeslanoB = 0

    /** Chyby zápisu (a [WatchdogTisku]) probublávají volajícímu. */
    @Suppress("ReturnCount") // zrušení mezi dávkami, uvnitř dávky a konec
    suspend fun posli(davky: Sequence<DavkaTisku>, prubeh: (radku: Int) -> Unit = {}): VysledekOdeslani {
        val zacatek = cas.markNow()
        odeslanoB = 0
        var radku = 0
        for (davka in davky) {
            if (zruseno()) return dokonci(davka, davka.bajty.size)
            var od = 0
            while (od < davka.bajty.size) {
                if (od > 0 && zruseno()) return dokonci(davka, od)
                val konec = minOf(od + blokB, davka.bajty.size)
                zapis(davka.bajty.copyOfRange(od, konec))
                od = konec
            }
            radku += davka.radku
            prubeh(radku)
        }
        return VysledekOdeslani.Odeslano(odeslanoB, zacatek.elapsedNow().inWholeMilliseconds, blokB)
    }

    /** Dopíše zbytek rozepsané dávky od [od] a pošle `ESC @`; `od = size` znamená, že rozepsané nic není. */
    private suspend fun dokonci(davka: DavkaTisku, od: Int): VysledekOdeslani = withContext(NonCancellable) {
        try {
            if (od < davka.bajty.size) {
                val zbytek = ByteArray(davka.bajty.size - od)
                for (i in od until davka.hlavicka) zbytek[i - od] = davka.bajty[i]
                posliBloky(zbytek)
            }
            posliBloky(EscPos.init().bajty)
            VysledekOdeslani.Zruseno(dopsano = true)
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // spojení už není: tiskárna mohla zůstat uprostřed pruhu, volající si to poznamená; v `NonCancellable`
            // sem patří i `CancellationException` od BLE knihovny, zrušení úlohy tudy nejde
            VysledekOdeslani.Zruseno(dopsano = false)
        }
    }

    private suspend fun posliBloky(data: ByteArray) {
        var od = 0
        while (od < data.size) {
            val konec = minOf(od + blokB, data.size)
            zapis(data.copyOfRange(od, konec))
            od = konec
        }
    }

    private suspend fun zapis(blok: ByteArray) {
        withTimeoutOrNull(WATCHDOG_MS) { spojeni.zapis(blok) } ?: throw WatchdogTisku()
        odeslanoB += blok.size
        if (prodlevaMs > 0) delay(prodlevaMs.toLong())
    }

    companion object {
        const val WATCHDOG_MS = 10_000L
        const val BLOK_MIN = 20

        fun blok(paketB: Int, maxZapisB: Int): Int = maxOf(BLOK_MIN, minOf(paketB, maxZapisB))
    }
}
