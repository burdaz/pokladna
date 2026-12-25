package cz.ok3nko.pokladna.ui.navigation

import androidx.savedstate.SavedState

@Suppress("DEPRECATION") // varianta s třídou je až od API 33
internal actual fun nazevZeStarsiVerze(stav: SavedState, klic: String): String? =
    (stav.getSerializable(klic) as? Enum<*>)?.name
