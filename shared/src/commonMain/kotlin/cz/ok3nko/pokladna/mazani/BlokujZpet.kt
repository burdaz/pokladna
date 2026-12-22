package cz.ok3nko.pokladna.mazani

import androidx.compose.runtime.Composable

/** Po dobu mazání zahodí systémové Zpět (iOS: mazání se tam nenabízí). */
@Composable
internal expect fun BlokujZpet(blokovat: Boolean)
