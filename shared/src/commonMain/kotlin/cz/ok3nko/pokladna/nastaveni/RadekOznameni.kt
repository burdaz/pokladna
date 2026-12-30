package cz.ok3nko.pokladna.nastaveni

import androidx.compose.runtime.Composable
import cz.ok3nko.pokladna.oznameni.OznameniDoplnek
import cz.ok3nko.pokladna.oznameni.OznameniStav
import cz.ok3nko.pokladna.oznameni.StavOznameni
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.notif_off
import cz.ok3nko.pokladna.resources.notif_on
import cz.ok3nko.pokladna.resources.notif_on_ios
import cz.ok3nko.pokladna.resources.notif_row_title
import org.jetbrains.compose.resources.stringResource

/** Nastavení › Oznámení (docs/44 kap. 8): stav; ťuknutí povolí, nebo otevře nastavení telefonu. */
@Composable
internal fun RadekOznameni(o: OznameniStav) {
    if (o.stav == StavOznameni.NEPODPOROVANO) return
    RadekNastaveni(
        titulek = stringResource(Res.string.notif_row_title),
        popis = stringResource(
            when {
                o.vypnuta -> Res.string.notif_off
                o.jenCekajiciTrzby -> Res.string.notif_on_ios
                else -> Res.string.notif_on
            },
        ),
        onClick = o::zmenit,
    )
    OznameniDoplnek(o)
}
