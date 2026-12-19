package cz.ok3nko.pokladna.uzaverka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Proč seznam nebo detail uzávěrek nejde ukázat. */
enum class ChybaUzaverek {
    /** DB zavřená nebo nedostupná: platí jen do otevření DB. */
    CEKA_NA_DB,

    /** Chyba čtení: Zkusit znovu. */
    CHYBA,

    /** Detail: uzávěrka neexistuje. */
    NENALEZENO,
}

data class UzaverkySeznamUiState(
    val radky: List<Uzaverka> = emptyList(),
    /** První načtení bez dat. */
    val nacita: Boolean = true,
    val nacitaDalsi: Boolean = false,
    val maDalsi: Boolean = false,
    val chyba: ChybaUzaverek? = null,
    /** Doplnění další stránky selhalo: načtené řádky zůstávají, u „Načíst další“ je text chyby. */
    val chybaDalsi: Boolean = false,
)

/** Seznam uzávěrek od nejnovější se stránkováním po 50 (`seznam(predId, 50)`, docs/40 kap. 3.5). */
class UzaverkySeznamViewModel(private val zdroj: ZdrojJadra, private val logger: Logger? = null) : ViewModel() {
    private val stav = MutableStateFlow(UzaverkySeznamUiState())
    val uiState: StateFlow<UzaverkySeznamUiState> = stav.asStateFlow()

    private var job: Job? = null

    private val jadroFlow: Flow<Jadro?> = zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged()

    init {
        // DB otevřená později se načte sama; CEKA_NA_DB platí jen do otevření
        viewModelScope.launch {
            jadroFlow.collectLatest { j ->
                if (j == null) {
                    stav.value = UzaverkySeznamUiState(nacita = false, chyba = ChybaUzaverek.CEKA_NA_DB)
                } else {
                    nactiPrvni(j)
                }
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    private suspend fun nactiPrvni(j: Jadro) {
        stav.value = UzaverkySeznamUiState()
        stav.value = when (val v = bezpecne(logger, "seznam") { j.uzaverky.seznam(null, STRANKA) }) {
            is UzaverkaVysledek.Ok ->
                UzaverkySeznamUiState(v.hodnota, nacita = false, maDalsi = v.hodnota.size >= STRANKA)

            else -> UzaverkySeznamUiState(nacita = false, chyba = naChybu(v))
        }
    }

    fun zkusitZnovu() {
        val j = jadro() ?: return
        job?.cancel()
        job = viewModelScope.launch { nactiPrvni(j) }
    }

    /** Další stránka před nejstarší načtenou; jedno načítání najednou, chyba ponechá načtené řádky. */
    fun dalsiStranka() {
        val s = stav.value
        val j = jadro()
        val posledni = s.radky.lastOrNull()
        val nelzeDoplnit = !s.maDalsi || s.nacita || s.nacitaDalsi || job?.isActive == true
        if (j == null || posledni == null || nelzeDoplnit) return
        stav.update { it.copy(nacitaDalsi = true, chybaDalsi = false) }
        job = viewModelScope.launch {
            val v = bezpecne(logger, "seznam") { j.uzaverky.seznam(posledni.id, STRANKA) }
            stav.update { akt ->
                when (v) {
                    is UzaverkaVysledek.Ok -> {
                        val znama = akt.radky.mapTo(HashSet()) { it.id }
                        akt.copy(
                            radky = akt.radky + v.hodnota.filter { it.id !in znama },
                            nacitaDalsi = false,
                            maDalsi = v.hodnota.size >= STRANKA,
                        )
                    }

                    else -> akt.copy(nacitaDalsi = false, chybaDalsi = true)
                }
            }
        }
    }

    private companion object {
        const val STRANKA = 50
    }
}

internal fun naChybu(v: UzaverkaVysledek<*>): ChybaUzaverek = when (v) {
    is UzaverkaVysledek.DbNedostupna -> ChybaUzaverek.CEKA_NA_DB
    else -> ChybaUzaverek.CHYBA
}
