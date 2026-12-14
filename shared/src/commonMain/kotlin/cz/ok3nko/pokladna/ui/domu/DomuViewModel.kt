package cz.ok3nko.pokladna.ui.domu

import androidx.lifecycle.ViewModel
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DomuViewModel(sestaveni: SestaveniInfo) : ViewModel() {

    private val _uiState = MutableStateFlow(DomuUiState(diagnostikaDostupna = sestaveni.jeLadici))
    val uiState: StateFlow<DomuUiState> = _uiState.asStateFlow()
}
