package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.compose.runtime.Composable

/**
 * Systémové Zpět (Android) při neuložených změnách místo odchodu zavolá [onZpet] (dialog „Zahodit změny?“).
 * iOS: gesto zpět od okraje se nedá zachytit bez dalších závislostí, hlídá se jen tlačítko ← v hlavičce.
 */
@Composable
internal expect fun ZachytZpet(aktivni: Boolean, onZpet: () -> Unit)
