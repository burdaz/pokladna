@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.platform.Hodiny
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.update
import kotlin.math.min
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Druh chyby, po které běží globální backoff (`SIT` ruší jen [NEDORUCENO], R-h). */
internal enum class DruhBackoffu { NEDORUCENO, DOCASNA, NEPLATNA }

/**
 * Globální backoff v paměti (docs/28 kap. 7.1, R6): 15 s → 30 s → 1 min → 2 min → 5 min → strop 10 min, jitter
 * ±20 % z [nahoda]; po dočasné chybě (−1, 8, `FAULT_SERVER`) nejméně 1 min. Měří se [Hodiny.monotonicMs] (smlouva:
 * včetně hlubokého spánku). `PRIJATO` resetuje; po restartu je prázdný [D]. Bezpečný pro souběh (atomický stav).
 */
internal class BackoffGlobalni(private val hodiny: Hodiny, private val nahoda: Random) {
    private class Stav(val krok: Int, val doMs: Long, val druh: DruhBackoffu?)

    private val stav = AtomicReference(Stav(0, 0, null))

    /** Po chybě: další krok a konec backoffu; vrací délku. */
    fun poChybe(druh: DruhBackoffu): Duration {
        var delka = 0L
        stav.update { s ->
            val zaklad = KROKY_MS[min(s.krok, KROKY_MS.size - 1)]
            var d = jitter(zaklad, nahoda)
            if (druh == DruhBackoffu.DOCASNA) d = maxOf(d, MIN_DOCASNA_MS)
            delka = d
            Stav(s.krok + 1, hodiny.monotonicMs() + d, druh)
        }
        return delka.milliseconds
    }

    fun reset() {
        stav.store(Stav(0, 0, null))
    }

    /** `SIT`: zruší jen backoff z `NEDORUCENO` (kroky zůstanou). */
    fun zrusPoNedoruceni() {
        stav.update { s -> if (s.druh == DruhBackoffu.NEDORUCENO) Stav(s.krok, 0, null) else s }
    }

    /** Zbývá-li backoff, jeho délka; jinak `null`. */
    fun zbyva(): Duration? {
        val z = stav.load().doMs - hodiny.monotonicMs()
        return if (z > 0) z.milliseconds else null
    }

    fun aktivni(): Boolean = zbyva() != null

    companion object {
        val KROKY_MS = longArrayOf(15_000, 30_000, 60_000, 120_000, 300_000, 600_000)
        const val MIN_DOCASNA_MS = 60_000L
        private const val JITTER = 0.2

        fun jitter(ms: Long, nahoda: Random): Long = (ms * (1 - JITTER + 2 * JITTER * nahoda.nextDouble())).toLong()
    }
}

/** Backoff tržby v DB (`dalsi_pokus_po`, docs/28 kap. 7.2): kód 8 a nekritická neplatná odpověď. */
internal object BackoffTrzby {
    const val STROP_S = 3_600L
    private const val ZAKLAD_S = 60L
    private const val MAX_EXP = 6

    /** `ted + min(1 h, 1 min × 2^(n−1)) ± 20 %`, nejvýš 1 h (pojistka výběru `> ted + 3600`). */
    fun dalsiPokusPo(ted: Long, n: Long, nahoda: Random): Long {
        val exp = (n - 1).coerceIn(0, MAX_EXP.toLong()).toInt()
        val s = min(STROP_S, ZAKLAD_S shl exp)
        val j = BackoffGlobalni.jitter(s * MS_V_S, nahoda) / MS_V_S
        return ted + j.coerceIn(1, STROP_S)
    }

    private const val MS_V_S = 1000L
}
