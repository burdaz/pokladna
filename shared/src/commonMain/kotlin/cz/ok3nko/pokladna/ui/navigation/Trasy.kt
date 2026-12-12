package cz.ok3nko.pokladna.ui.navigation

import kotlinx.serialization.Serializable

// Typové trasy Navigation Compose. Do argumentů tras nikdy tajemství (hesla, klíče) – ukládají se do stavu.

@Serializable
data object Domu

/** Jen v ladicím buildu – v release se trasa do grafu vůbec nepřidá (R22). */
@Serializable
data object Diagnostika
