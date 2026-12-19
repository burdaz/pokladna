package cz.ok3nko.pokladna.oznameni

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** iOS zatím notifikace neposílá (docs/32 kap. 7.8, [iOS release]): stav se v UI neukazuje. */
@Composable
internal actual fun rememberOznameni(): OznameniStav = remember { OznameniStav(NepodporovanaOznameni) }

private object NepodporovanaOznameni : OznameniPlatformy {
    override fun stav(): StavOznameni = StavOznameni.NEPODPOROVANO
    override fun zadej() = Unit
    override fun otevriNastaveni(): Boolean = false
}
