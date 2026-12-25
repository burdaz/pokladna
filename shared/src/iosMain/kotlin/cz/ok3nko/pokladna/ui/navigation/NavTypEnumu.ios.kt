package cz.ok3nko.pokladna.ui.navigation

import androidx.savedstate.SavedState

/** Na iOS žádná starší verze s jiným tvarem není (aplikace se s enumem v trase nespustila). */
internal actual fun nazevZeStarsiVerze(stav: SavedState, klic: String): String? = null
