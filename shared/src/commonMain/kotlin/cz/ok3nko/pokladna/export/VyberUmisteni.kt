package cz.ok3nko.pokladna.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher

/**
 * Systémový výběr umístění pro tok [tok] ve stavu `VybratUmisteni`: spouští ho právě jednou, výsledek (i zrušení) vrací
 * do toku. Obnovený stav s `spusteno = true` se automaticky nespustí. URI se nikde neloguje ani neukládá.
 */
@Composable
internal fun VyberUmisteni(tok: TokUlozeni, stav: StavToku) {
    // chyba otevření systémového výběru = jako zrušení (nic se nezapsalo)
    val launcher = rememberFileSaverLauncher(
        dialogSettings = FileKitDialogSettings.createDefault(),
        onError = { tok.umisteniVybrano(null) },
        onResult = { soubor: PlatformFile? -> tok.umisteniVybrano(soubor?.let(::UmisteniFileKit)) },
    )
    LaunchedEffect(stav) {
        if (stav is StavToku.VybratUmisteni && !stav.spusteno) {
            tok.launcherSpusten()
            launcher.launch(suggestedName = nazevBezPripony(stav.nazev), extension = priponaNazvu(stav.nazev))
        }
    }
}
