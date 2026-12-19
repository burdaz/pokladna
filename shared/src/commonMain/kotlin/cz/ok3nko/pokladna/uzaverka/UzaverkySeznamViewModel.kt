package cz.ok3nko.pokladna.uzaverka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Proč seznam nebo detail uzávěrek nejde ukázat. */
enum class ChybaUzaverek {
    /** DB zavřená nebo nedostupná: čeká se na znovuotevření. */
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
)

/** Seznam uzávěrek od nejnovější se stránkováním po 50 (`seznam(predId, 50)`, docs/40 kap. 3.5). */
class UzaverkySeznamViewModel(private val zdroj: ZdrojJadra) : ViewModel() {
    private val stav = MutableStateFlow(UzaverkySeznamUiState())
    val uiState: StateFlow<UzaverkySeznamUiState> = stav.asStateFlow()

    private var job: Job? = null

    init {
        nactiPrvni()
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** První stránka; předchozí načítání zruší. */
    private fun nactiPrvni() {
        job?.cancel()
        stav.value = UzaverkySeznamUiState()
        val j = jadro()
        if (j == null) {
            stav.value = UzaverkySeznamUiState(nacita = false, chyba = ChybaUzaverek.CEKA_NA_DB)
            return
        }
        job = viewModelScope.launch {
            stav.value = when (val v = j.uzaverky.seznam(null, STRANKA)) {
                is UzaverkaVysledek.Ok ->
                    UzaverkySeznamUiState(v.hodnota, nacita = false, maDalsi = v.hodnota.size >= STRANKA)

                else -> UzaverkySeznamUiState(nacita = false, chyba = naChybu(v))
            }
        }
    }

    fun zkusitZnovu() = nactiPrvni()

    /** Další stránka před nejstarší načtenou; jedno načítání najednou, chyba ponechá načtené řádky. */
    fun dalsiStranka() {
        val s = stav.value
        val j = jadro()
        val posledni = s.radky.lastOrNull()
        val nelzeDoplnit = !s.maDalsi || s.nacita || s.nacitaDalsi || job?.isActive == true
        if (j == null || posledni == null || nelzeDoplnit) return
        stav.update { it.copy(nacitaDalsi = true) }
        job = viewModelScope.launch {
            val v = j.uzaverky.seznam(posledni.id, STRANKA)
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

                    else -> akt.copy(nacitaDalsi = false)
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
