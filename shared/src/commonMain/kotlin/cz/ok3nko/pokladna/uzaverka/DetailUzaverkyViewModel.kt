package cz.ok3nko.pokladna.uzaverka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class DetailUzaverkyUiState(
    val uzaverka: Uzaverka? = null,
    val nacita: Boolean = true,
    val chyba: ChybaUzaverek? = null,
)

/**
 * Detail uzávěrky podle [id] z trasy (`podleId`, docs/40 REQ-UE 1): nová instance (např. po obnovení obrazovky) jen
 * načte stejné id znovu. `Ok(null)` = nenalezena. DB otevřená později se načte sama.
 */
class DetailUzaverkyViewModel(
    private val id: Long,
    private val zdroj: ZdrojJadra,
    private val logger: Logger? = null,
) : ViewModel() {
    private val stav = MutableStateFlow(DetailUzaverkyUiState())
    val uiState: StateFlow<DetailUzaverkyUiState> = stav.asStateFlow()

    private val jadroFlow: Flow<Jadro?> = zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged()

    init {
        viewModelScope.launch {
            jadroFlow.collectLatest { j ->
                if (j == null) {
                    val drive = stav.value.uzaverka
                    stav.value = DetailUzaverkyUiState(uzaverka = drive, nacita = false, chyba = chybaBezDb())
                } else {
                    nacti(j)
                }
            }
        }
    }

    private fun chybaBezDb(): ChybaUzaverek? = if (stav.value.uzaverka == null) ChybaUzaverek.CEKA_NA_DB else null

    fun zkusitZnovu() {
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return
        viewModelScope.launch { nacti(j) }
    }

    private suspend fun nacti(j: Jadro) {
        stav.value = DetailUzaverkyUiState()
        stav.value = when (val v = bezpecne(logger, "podleId") { j.uzaverky.podleId(id) }) {
            is UzaverkaVysledek.Ok -> v.hodnota?.let { DetailUzaverkyUiState(it, nacita = false) }
                ?: DetailUzaverkyUiState(nacita = false, chyba = ChybaUzaverek.NENALEZENO)

            else -> DetailUzaverkyUiState(nacita = false, chyba = naChybu(v))
        }
    }
}
