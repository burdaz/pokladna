package cz.ok3nko.pokladna.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Akce „Sdílet log“ (export a systémové sdílení); `null` logování = akce nedostupná. */
fun interface SdileniLoguAkce {
    suspend fun sdilej()
}

data class SdileniLoguUiState(val bezi: Boolean = false, val chyba: Boolean = false)

/** ViewModel tlačítka „Sdílet log“ použitého na kartách chyb (evidence neběží, blokace fronty, DB). */
class SdileniLoguViewModel(private val akce: SdileniLoguAkce) : ViewModel() {
    private val _stav = MutableStateFlow(SdileniLoguUiState())
    val stav: StateFlow<SdileniLoguUiState> = _stav.asStateFlow()

    fun sdilej() {
        if (_stav.value.bezi) return
        _stav.value = SdileniLoguUiState(bezi = true)
        viewModelScope.launch {
            var chyba = false
            try {
                akce.sdilej()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                chyba = true // I/O, FileKit, neinicializovaná platforma: karta chyby nesmí spadnout
            } finally {
                _stav.update { it.copy(bezi = false, chyba = chyba) }
            }
        }
    }
}
