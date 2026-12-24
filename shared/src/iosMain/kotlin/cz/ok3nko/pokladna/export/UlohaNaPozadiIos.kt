@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.obnova.DokonceniNaPozadi
import cz.ok3nko.pokladna.pozadi.SystemovePozadi
import cz.ok3nko.pokladna.pozadi.UIKitSystemovePozadi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Dokončení práce se soubory po odchodu aplikace na pozadí (docs/53 kap. 2.4): kolem [blok] se drží systémová úloha
 * (`beginBackgroundTask`, ~30 s) – znovupoužitý [SystemovePozadi] z `pozadi/PokracovaniNaPozadi`. Systémová úloha
 * skončí vždy ve `finally` a nejvýš jednou.
 *
 * Při vypršení času systém zavolá handler, který **nehází**: úloha se ukončí a podle [priVypsreni]
 * - `null`: práce běží dál (výměna DB při obnově se neruší; kdyby proces skončil, navazuje obnova po pádu, docs/43);
 * - jinak se [blok] zruší a výsledek vrátí `priVypsreni()` (zápis a čtení souboru: chyba, do DB se nic nezapíše).
 */
internal suspend fun <T> podUlohouNaPozadi(
    system: SystemovePozadi = UIKitSystemovePozadi,
    priVypsreni: (() -> T)? = null,
    blok: suspend () -> T,
): T {
    val skoncilo = AtomicBoolean(false)
    val vyprselo = AtomicBoolean(false)
    var id: ULong? = null
    val skonci = {
        if (skoncilo.compareAndSet(expectedValue = false, newValue = true)) id?.let(system::skonci)
    }
    return coroutineScope {
        val prace = async(start = CoroutineStart.LAZY) { blok() }
        id = system.zacni {
            if (priVypsreni != null) {
                vyprselo.store(true)
                prace.cancel()
            }
            skonci()
        }
        try {
            prace.await()
        } catch (e: CancellationException) {
            // zrušení vyvolané vypršením času není zrušení volajícího: volající dostane výsledek [priVypsreni]
            if (vyprselo.load() && currentCoroutineContext().isActive && priVypsreni != null) priVypsreni() else throw e
        } finally {
            skonci()
        }
    }
}

/** Obnova (výměna DB) pod systémovou úlohou; vypršení času ji neruší. */
internal object DokonceniNaPozadiIos : DokonceniNaPozadi {
    override suspend fun <T> pod(blok: suspend () -> T): T = podUlohouNaPozadi(priVypsreni = null, blok = blok)
}
