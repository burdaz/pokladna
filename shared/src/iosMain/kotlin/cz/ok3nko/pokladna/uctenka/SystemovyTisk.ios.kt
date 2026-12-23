package cz.ok3nko.pokladna.uctenka

import androidx.compose.runtime.Composable

/** AirPrint až ve fázi „iOS release“ (docs/47 kap. 5.4): volba se nezobrazuje. */
@Composable
internal actual fun rememberSystemovyTisk(): SystemovyTisk? = null
