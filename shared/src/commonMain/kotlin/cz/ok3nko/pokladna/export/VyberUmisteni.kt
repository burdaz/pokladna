package cz.ok3nko.pokladna.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import cz.ok3nko.pokladna.soubory.rememberUlozeniSouboru
import io.github.vinceglb.filekit.PlatformFile

/**
 * Systémový výběr umístění pro tok [tok] ve stavu `VybratUmisteni`: spouští ho právě jednou, výsledek (i zrušení) vrací
 * do toku. Obnovený stav s `spusteno = true` se automaticky nespustí. URI se nikde neloguje ani neukládá.
 */
@Composable
internal fun VyberUmisteni(tok: TokUlozeni, stav: StavToku) {
    // chyba otevření systémového výběru = jako zrušení (nic se nezapsalo)
    val launcher = rememberUlozeniSouboru(
        onError = { tok.umisteniVybrano(null) },
        onVysledek = { soubor: PlatformFile? -> tok.umisteniVybrano(soubor?.let(::UmisteniFileKit)) },
    )
    LaunchedEffect(stav) {
        if (stav is StavToku.VybratUmisteni && !stav.spusteno) {
            tok.launcherSpusten()
            launcher(nazevBezPripony(stav.nazev), priponaNazvu(stav.nazev))
        }
    }
}
