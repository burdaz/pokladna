package cz.ok3nko.pokladna.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RocniExport
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Připomenutí ročního exportu na Prodeji: nejstarší rok; [nepotvrzene] tržby brání úplnému exportu. [odklada] =
 * „Za 14 dní“ se zapisuje (akce vypnuté), [chybaOdlozeni] = poslední zápis neuspěl.
 */
data class PripominkaExportu(
    val rok: Int,
    val nepotvrzene: Int,
    val odklada: Boolean = false,
    val chybaOdlozeni: Boolean = false,
)

/**
 * Roční připomenutí exportu (docs/40 kap. 5). Nerozhoduje, komu a kdy připomínat (to dělá `core`: jen PRODUKCE,
 * skončené roky bez potvrzeného nebo ověřeného exportu, bez odložených). Chyba čtení pruh skryje a jde jen do logu
 * (bez hodnot a textů výjimek).
 *
 * Načítá se po otevření (i výměně) jádra, po návratu na Prodej ([priNavratu]), při změně počtů fronty (mění se
 * nepotvrzené tržby) a po dokončení zápisu nebo potvrzení exportu ([BeziciExporty.zmeny]). Po úspěšném odložení se
 * až do dalšího návratu neukáže nic, ani další rok.
 */
class PripominkaExportuViewModel(
    private val zdroj: ZdrojJadra,
    private val bezici: BeziciExporty,
    private val logger: Logger? = null,
) : ViewModel() {
    private val stav = MutableStateFlow<PripominkaExportu?>(null)
    val pripominka: StateFlow<PripominkaExportu?> = stav.asStateFlow()

    private var nacitani: Job? = null
    private var nactena: RocniExport? = null
    private var odklada = false
    private var odlozeno = false
    private var chybaRoku: Int? = null

    init {
        viewModelScope.launch {
            zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged().collectLatest { j ->
                zapomen()
                // přepočty fronty, které nepotvrzené tržby nemění (backoff, aktivita), nic nenačítají
                j?.fronta?.stav
                    ?.map { Triple(it.cekajici, it.odmitnute, it.posledniPrijeti) }
                    ?.distinctUntilChanged()
                    ?.collect { nacist() }
            }
        }
        viewModelScope.launch { bezici.zmeny.drop(1).collect { nacist() } }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Návrat na Prodej: po odložení se smí ukázat další rok. */
    fun priNavratu() {
        odlozeno = false
        chybaRoku = null
        nacist()
    }

    /** „Za 14 dní“. Během zápisu se další volání zahodí; zápis neruší souběžné načítání. */
    fun odloz(rok: Int) {
        val j = jadro() ?: return
        if (odklada) return
        odklada = true
        chybaRoku = null
        publikuj()
        viewModelScope.launch {
            val v = bezpecne("odloz") { j.export.odloz(rok) }
            odklada = false
            // mezitím vyměněné jádro: výsledek patří staré databázi
            if (jadro() === j) {
                if (v is ExportVysledek.Ok) {
                    // rozběhnuté starší čtení by odložený rok vrátilo
                    nacitani?.cancel()
                    nactena = null
                    odlozeno = true
                } else {
                    logger?.w { "pripominka odloz ${v::class.simpleName}" }
                    chybaRoku = rok
                }
            }
            publikuj()
        }
    }

    private fun zapomen() {
        nacitani?.cancel()
        nactena = null
        odlozeno = false
        chybaRoku = null
        publikuj()
    }

    /** Načte připomenutí znovu; rozpracované starší čtení se zahodí. */
    private fun nacist() {
        if (odlozeno) return
        nacitani?.cancel()
        val j = jadro() ?: return
        nacitani = viewModelScope.launch {
            nactena = nejstarsi(j)
            publikuj()
        }
    }

    private fun publikuj() {
        stav.value = nactena?.let {
            PripominkaExportu(it.rok, it.nepotvrzene, odklada = odklada, chybaOdlozeni = chybaRoku == it.rok)
        }
    }

    private suspend fun nejstarsi(j: Jadro): RocniExport? {
        val v = bezpecne("nacti") { j.export.pripominky() }
        if (v !is ExportVysledek.Ok) {
            logger?.w { "pripominka nacteni ${v::class.simpleName}" }
            return null
        }
        return v.hodnota.minByOrNull { it.rok }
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
