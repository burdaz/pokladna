package cz.ok3nko.pokladna.obnova

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.restore_ask_body
import cz.ok3nko.pokladna.resources.restore_ask_no
import cz.ok3nko.pokladna.resources.restore_ask_title
import cz.ok3nko.pokladna.resources.restore_ask_yes
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Povinná otázka před založením pokladny (docs/43 kap. 2.2): po prvním prodeji už obnovit ze zálohy nejde, proto se
 * ptáme dřív než onboarding. Nerozhoduje nic sama, jen vede na obnovu nebo na onboarding.
 */
@Composable
fun ObnovaOtazkaObsah(onObnovit: () -> Unit, onZacitZnovu: () -> Unit, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Text(
            stringResource(Res.string.restore_ask_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(stringResource(Res.string.restore_ask_body), style = MaterialTheme.typography.bodyLarge)
        PlnaAkce(stringResource(Res.string.restore_ask_yes), onObnovit)
        SekundarniAkce(stringResource(Res.string.restore_ask_no), onZacitZnovu)
    }
}
