package cz.ok3nko.pokladna.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.build_banner_after
import cz.ok3nko.pokladna.resources.build_banner_before
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Pruh o konci platnosti buildu z TestFlightu (docs/54 kap. 5.4), nejde zavřít. Před koncem ([poKonci] = `false`)
 * ukazuje datum konce [konecS], po konci jen výzvu k aktualizaci. Stavový řádek si odsadí sám, jen je-li pruh
 * nahoře ([odsadStavovyRadek]); pod jiným pruhem prostředí se neodsazuje podruhé.
 */
@Composable
fun PlatnostBuilduPruh(
    konecS: Long,
    poKonci: Boolean,
    modifier: Modifier = Modifier,
    odsadStavovyRadek: Boolean = true,
) {
    val s = PokladnaTheme.stavy
    val text = if (poKonci) {
        stringResource(Res.string.build_banner_after)
    } else {
        stringResource(Res.string.build_banner_before, formatDatum(konecS))
    }
    val okraj = if (odsadStavovyRadek) Modifier.statusBarsPadding() else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(s.varovani)
            .then(okraj)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "⚠ $text",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = s.naVarovani,
        )
    }
}
