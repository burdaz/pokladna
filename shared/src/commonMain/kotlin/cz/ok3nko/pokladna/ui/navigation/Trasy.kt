package cz.ok3nko.pokladna.ui.navigation

import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import kotlinx.serialization.Serializable

// Typové trasy Navigation Compose. Do argumentů tras nikdy tajemství (hesla, klíče, .p12) – ukládají se do stavu.

/** Rozcestník podle stavu evidence (docs/33 kap. 1.2). */
@Serializable
data object Start

@Serializable
data class Onboarding(val krok: KrokOnboardingu)

@Serializable
data object Prodej

@Serializable
data class Potvrzeni(val trzbaId: Long)

@Serializable
data object StavEet

@Serializable
data object Nastaveni

/** Nastavení › Předvolby (docs/36 kap. 2.2). */
@Serializable
data object Predvolby

/** Jen v ladicím buildu – v release se trasa do grafu vůbec nepřidá (R22). */
@Serializable
data object Diagnostika
