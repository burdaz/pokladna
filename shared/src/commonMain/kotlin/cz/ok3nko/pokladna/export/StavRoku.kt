package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.export.RokEvidence

/** Stav karty roku (docs/40 kap. 4.1); čistá funkce [stavRoku]. */
sealed interface StavRoku {
    /** `ROK_NEUKONCEN` mezi překážkami. */
    data object Probiha : StavRoku

    /** Jiné překážky než neukončený rok. */
    data class Blokovano(val prekazky: Set<PrekazkaUplnosti>) : StavRoku

    data object BezExportu : StavRoku

    /** Relevantní export bez `potvrzeno` i `overeno` (i `otisk = null`). */
    data class Zapsano(val exportId: Long) : StavRoku

    data class Potvrzeno(val exportId: Long, val cas: Long) : StavRoku

    data class Overeno(val exportId: Long, val cas: Long, val otisk8: String) : StavRoku

    /** Jen zastaralé exporty. */
    data object Zastaraly : StavRoku
}

private const val OTISK_ZNAKU = 8

/**
 * Relevantní export roku: z nezastaralých první podle pořadí `overeno` > `potvrzeno` > nejnovější; zastaralé se
 * nepočítají.
 */
fun relevantniExport(r: RokEvidence): ExportInfo? {
    val ziva = r.exporty.filter { !it.zastaraly }
    val nejnovejsi = { e: ExportInfo -> e.vytvoreno * 1_000_000 + e.id }
    return ziva.filter { it.overeno != null }.maxByOrNull(nejnovejsi)
        ?: ziva.filter { it.potvrzeno != null }.maxByOrNull(nejnovejsi)
        ?: ziva.maxByOrNull(nejnovejsi)
}

fun stavRoku(r: RokEvidence): StavRoku {
    val prekazky = r.prekazkyUplnosti
    val relevantni = relevantniExport(r)
    return when {
        PrekazkaUplnosti.ROK_NEUKONCEN in prekazky -> StavRoku.Probiha

        prekazky.isNotEmpty() -> StavRoku.Blokovano(prekazky)

        relevantni == null -> if (r.exporty.isEmpty()) StavRoku.BezExportu else StavRoku.Zastaraly

        relevantni.overeno != null ->
            StavRoku.Overeno(relevantni.id, relevantni.overeno ?: 0L, relevantni.otisk.orEmpty().take(OTISK_ZNAKU))

        relevantni.potvrzeno != null -> StavRoku.Potvrzeno(relevantni.id, relevantni.potvrzeno ?: 0L)

        else -> StavRoku.Zapsano(relevantni.id)
    }
}
