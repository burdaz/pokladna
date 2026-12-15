package cz.ok3nko.pokladna.nastaveni

import androidx.lifecycle.ViewModel
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NastaveniViewModel(sestaveni: SestaveniInfo) : ViewModel() {

    private val _uiState = MutableStateFlow(NastaveniUiState(diagnostikaDostupna = sestaveni.jeLadici))
    val uiState: StateFlow<NastaveniUiState> = _uiState.asStateFlow()
}
