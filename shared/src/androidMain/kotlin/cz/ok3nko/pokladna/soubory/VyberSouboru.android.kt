package cz.ok3nko.pokladna.soubory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher

@Composable
internal actual fun rememberVyberSouboru(
    onError: (Throwable) -> Unit,
    druh: DruhSouboru,
    onVysledek: (PlatformFile?) -> Unit,
): () -> Unit {
    val typ = when (druh) {
        DruhSouboru.LIBOVOLNY -> FileKitType.File()
        DruhSouboru.OBRAZEK_LOGA -> FileKitType.Image
    }
    val launcher = rememberFilePickerLauncher(type = typ, onError = onError, onResult = onVysledek)
    return remember(launcher) { { launcher.launch() } }
}

@Composable
internal actual fun rememberUlozeniSouboru(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): (nazev: String, pripona: String?) -> Unit {
    val launcher = rememberFileSaverLauncher(
        dialogSettings = FileKitDialogSettings.createDefault(),
        onError = onError,
        onResult = onVysledek,
    )
    return remember(launcher) { { nazev, pripona -> launcher.launch(suggestedName = nazev, extension = pripona) } }
}
