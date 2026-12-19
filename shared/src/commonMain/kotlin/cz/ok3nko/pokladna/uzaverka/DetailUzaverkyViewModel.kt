package cz.ok3nko.pokladna.uzaverka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailUzaverkyUiState(
    val uzaverka: Uzaverka? = null,
    val nacita: Boolean = true,
    val chyba: ChybaUzaverek? = null,
)

/**
 * Detail uzávěrky podle [id] z trasy (`podleId`, docs/40 REQ-UE 1): po smrti procesu se jen načte znovu, žádný stav
 * mimo id. `Ok(null)` = nenalezena.
 */
class DetailUzaverkyViewModel(private val id: Long, private val zdroj: ZdrojJadra) : ViewModel() {
    private val stav = MutableStateFlow(DetailUzaverkyUiState())
    val uiState: StateFlow<DetailUzaverkyUiState> = stav.asStateFlow()

    init {
        nacti()
    }

    fun zkusitZnovu() = nacti()

    private fun nacti() {
        stav.value = DetailUzaverkyUiState()
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro
        if (j == null) {
            stav.value = DetailUzaverkyUiState(nacita = false, chyba = ChybaUzaverek.CEKA_NA_DB)
            return
        }
        viewModelScope.launch {
            stav.value = when (val v = j.uzaverky.podleId(id)) {
                is UzaverkaVysledek.Ok -> v.hodnota?.let { DetailUzaverkyUiState(it, nacita = false) }
                    ?: DetailUzaverkyUiState(nacita = false, chyba = ChybaUzaverek.NENALEZENO)

                else -> DetailUzaverkyUiState(nacita = false, chyba = naChybu(v))
            }
        }
    }
}
