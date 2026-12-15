package cz.ok3nko.pokladna.nastaveni

/** Stav obrazovky Nastavení. Bez hotových textů – texty řeší UI z Compose resources. */
data class NastaveniUiState(val diagnostikaDostupna: Boolean = false)
