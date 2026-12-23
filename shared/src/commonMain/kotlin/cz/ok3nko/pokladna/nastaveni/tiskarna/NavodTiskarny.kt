package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import cz.ok3nko.pokladna.oaplikaci.ChybaOdkazu
import cz.ok3nko.pokladna.oaplikaci.rememberOdkazy
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.printer_guide
import cz.ok3nko.pokladna.resources.printer_system_print_hint
import cz.ok3nko.pokladna.uctenka.rememberSystemovyTisk
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import org.jetbrains.compose.resources.stringResource

/** Návod „Půjde vaše tiskárna?“ (docs/47 kap. 12.2) na webu pokladny. */
internal const val URL_NAVODU_TISKARNY = "https://pokladna.ok3nko.cz/navod.html#tiskarna"

/** Odkaz na návod „Půjde vaše tiskárna?“ dole v Nastavení › Tiskárna. */
@Composable
internal fun OdkazNavoduTiskarny() {
    val odkazy = rememberOdkazy()
    SekundarniAkce(stringResource(Res.string.printer_guide), { odkazy.otevri(URL_NAVODU_TISKARNY) })
    ChybaOdkazu(odkazy)
}

/** Po „nic nepomůže“ v průvodci (docs/47 kap. 7.1): cesta přes systémový tisk Androidu, jen kde ho platforma nabízí. */
@Composable
internal fun NapovedaSystemovehoTisku() {
    if (rememberSystemovyTisk() == null) return
    Text(stringResource(Res.string.printer_system_print_hint), style = MaterialTheme.typography.bodyLarge)
}
