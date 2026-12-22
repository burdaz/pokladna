package cz.ok3nko.pokladna.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Připomenutí ročního exportu na Prodeji: nejstarší rok; [nepotvrzene] tržby brání úplnému exportu. */
data class PripominkaExportu(val rok: Int, val nepotvrzene: Int)

/**
 * Roční připomenutí exportu (docs/40 kap. 5). Nerozhoduje, komu a kdy připomínat (to dělá `core`: jen PRODUKCE,
 * skončené roky bez potvrzeného nebo ověřeného exportu, bez odložených). Chyba pruh skryje a jde jen do logu
 * (bez hodnot a textů výjimek). Po otevření (i obnově) jádra se načte samo, po návratu na Prodej volá UI [obnov].
 */
class PripominkaExportuViewModel(private val zdroj: ZdrojJadra, private val logger: Logger? = null) : ViewModel() {
    private val stav = MutableStateFlow<PripominkaExportu?>(null)
    val pripominka: StateFlow<PripominkaExportu?> = stav.asStateFlow()

    private var nacitani: Job? = null

    init {
        viewModelScope.launch {
            zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged().collect { obnov() }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Načte připomenutí znovu; rozpracované starší čtení se zahodí. */
    fun obnov() {
        nacitani?.cancel()
        val j = jadro()
        if (j == null) {
            stav.value = null
            return
        }
        nacitani = viewModelScope.launch { stav.value = nacti(j) }
    }

    /** „Za 14 dní“: zápis se neruší souběžným [obnov]; po úspěchu se načte znovu. */
    fun odloz(rok: Int) {
        val j = jadro() ?: return
        viewModelScope.launch {
            val v = bezpecne("odloz") { j.export.odloz(rok) }
            if (v is ExportVysledek.Ok) obnov() else logger?.w { "pripominka odloz ${v::class.simpleName}" }
        }
    }

    private suspend fun nacti(j: Jadro): PripominkaExportu? {
        val v = bezpecne("nacti") { j.export.pripominky() }
        if (v !is ExportVysledek.Ok) {
            logger?.w { "pripominka nacteni ${v::class.simpleName}" }
            return null
        }
        return v.hodnota.minByOrNull { it.rok }?.let { PripominkaExportu(it.rok, it.nepotvrzene) }
    }

    private suspend fun <T> bezpecne(operace: String, blok: suspend () -> ExportVysledek<T>): ExportVysledek<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        val typ = e::class.simpleName ?: "Exception"
        logger?.w { "pripominka $operace vyjimka=$typ" }
        ExportVysledek.Chyba(typ)
    }
}
