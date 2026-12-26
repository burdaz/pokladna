package cz.ok3nko.pokladna.ui.prostredi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.log.sdilejLog
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.TAG_PROSTREDI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Stav chybové obrazovky pojistky prostředí. [kod] = kód důvodu (`P5`); prefix `PROSTŘEDÍ-` doplní UI.
 * Bez hotových textů – texty z Compose resources vybírá UI podle [duvod].
 */
data class ChybaProstrediUiState(
    val duvod: DuvodBlokace,
    val sdileniDostupne: Boolean,
    val sdileniBezi: Boolean = false,
    val chybaSdileni: Boolean = false,
) {
    val kod: String get() = duvod.kod
}

/**
 * ViewModel chybové obrazovky (docs/27 kap. 2.5). Jediná akce je sdílení logu – nic jiného (DB, trezor,
 * odesílač, navigace, obejití blokace) tu záměrně není. Bez logování je sdílení nedostupné.
 */
class ChybaProstrediViewModel internal constructor(
    duvod: DuvodBlokace,
    private val logger: Logger?,
    private val sdileni: (suspend () -> Unit)?,
) : ViewModel() {

    constructor(duvod: DuvodBlokace, logovani: Logovani?) : this(
        duvod = duvod,
        logger = logovani?.logger,
        sdileni = logovani?.let { l -> suspend { l.sdilejLog() } },
    )

    private val _uiState = MutableStateFlow(ChybaProstrediUiState(duvod = duvod, sdileniDostupne = sdileni != null))
    val uiState: StateFlow<ChybaProstrediUiState> = _uiState.asStateFlow()

    /** Spustí export a systémové sdílení logu; chyba se jen promítne do stavu (a do logu bez zprávy). */
    fun sdilejLog() {
        val akce = sdileni ?: return
        if (_uiState.value.sdileniBezi) return
        _uiState.update { it.copy(sdileniBezi = true, chybaSdileni = false) }
        viewModelScope.launch {
            var chyba = false
            try {
                akce()
            } catch (e: CancellationException) {
                throw e
            } catch (
                // Záměrně obecně: sdílení (I/O, FileKit, neinicializovaná platforma) nesmí shodit chybovou obrazovku.
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                chyba = true
                logger?.w(tag = TAG_PROSTREDI) { "sdileni logu selhalo: ${e::class.simpleName}" }
            } finally {
                _uiState.update { it.copy(sdileniBezi = false, chybaSdileni = chyba) }
            }
        }
    }
}
