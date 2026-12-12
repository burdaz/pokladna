package cz.ok3nko.pokladna.ui.domu

/** Stav obrazovky Domů. Bez hotových textů – texty řeší UI z Compose resources. */
data class DomuUiState(
    val diagnostikaDostupna: Boolean = false,
)
