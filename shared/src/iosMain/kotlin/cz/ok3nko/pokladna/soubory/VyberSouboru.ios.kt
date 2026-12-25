@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.soubory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.Channel
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.URLByAppendingPathComponent
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindowScene
import platform.UIKit.presentationController
import platform.UniformTypeIdentifiers.UTTypeItem

@Composable
internal actual fun rememberVyberSouboru(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): () -> Unit {
    val kanal = rememberKanalVyberu(onError, onVysledek)
    val spoustec = remember(kanal) { SpoustecVyberu(doruc = { kanal.trySend(it) }) }
    return remember(spoustec) {
        {
            spoustec.spust(::predstavOtevreni)
            Unit
        }
    }
}

@Composable
internal actual fun rememberUlozeniSouboru(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): (nazev: String, pripona: String?) -> Unit {
    val kanal = rememberKanalVyberu(onError, onVysledek)
    val spoustec = remember(kanal) {
        SpoustecVyberu(doruc = { kanal.trySend(it) }, poVyberu = { urls -> urls.firstOrNull()?.let(::smazCil) })
    }
    return remember(spoustec) {
        { nazev, pripona ->
            spoustec.spust { predstavUlozeni(it, nazev, pripona) }
            Unit
        }
    }
}

/**
 * Výsledky z delegáta se předávají přes kanál (`trySend` nehází), volající je dostane v Compose, ne uvnitř bloku
 * Objective-C. Zahozený výsledek po opuštění obrazovky je stejné chování jako u launcheru FileKitu.
 */
@Composable
private fun rememberKanalVyberu(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): Channel<VysledekVyberu> {
    val kanal = remember { Channel<VysledekVyberu>(Channel.UNLIMITED) }
    val chyba: State<(Throwable) -> Unit> = rememberUpdatedState(onError)
    val vysledek: State<(PlatformFile?) -> Unit> = rememberUpdatedState(onVysledek)
    LaunchedEffect(kanal) {
        for (v in kanal) {
            val e = v.chyba
            if (e != null) chyba.value(e) else vysledek.value(v.urls?.firstOrNull()?.let(::PlatformFile))
        }
    }
    return kanal
}

private fun predstavOtevreni(delegat: DelegatVyberu): Boolean {
    val presenter = nejvyssiViewController() ?: return false
    val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOfNotNull(UTTypeItem))
    picker.allowsMultipleSelection = false
    picker.delegate = delegat
    picker.presentationController?.delegate = delegat
    presenter.presentViewController(picker, animated = true, completion = null)
    return true
}

/**
 * Stejně jako saver FileKitu: prázdný zástupný soubor s navrženým názvem v kořeni `NSTemporaryDirectory()`
 * (`UIDocumentPickerViewController(forExportingURLs)` ho nabídne k uložení); vybraný cíl se po výběru smaže
 * ([smazCil]), zástupce po zrušení uklízí `SouboryExportuIos`.
 */
private fun predstavUlozeni(delegat: DelegatVyberu, nazev: String, pripona: String?): Boolean {
    val presenter = nejvyssiViewController()
    val zastupce = vytvorZastupce(nazev, pripona)
    if (presenter == null || zastupce == null) return false
    val picker = UIDocumentPickerViewController(forExportingURLs = listOf(zastupce))
    picker.delegate = delegat
    picker.presentationController?.delegate = delegat
    presenter.presentViewController(picker, animated = true, completion = null)
    return true
}

private fun vytvorZastupce(nazev: String, pripona: String?): NSURL? {
    val adresar = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true)
    return adresar.URLByAppendingPathComponent(nazevZastupce(nazev, pripona))
        ?.takeIf { NSData().writeToURL(it, true) }
}

/** UIDocumentPicker pro export vytvoří na vybraném místě prázdný soubor; mažeme ho (jako FileKit). */
internal fun smazCil(url: NSURL) {
    url.startAccessingSecurityScopedResource()
    NSFileManager.defaultManager.removeItemAtURL(url, null)
    url.stopAccessingSecurityScopedResource()
}

/**
 * Název zástupného souboru jako ve FileKitu: `/` se nahradí `:` (v Souborech se zobrazí jako `/`), přípona se
 * ořízne o mezery a úvodní tečky a prázdná se vynechá.
 */
internal fun nazevZastupce(nazev: String, pripona: String?): String {
    val bezLomitka = nazev.replace("/", ":")
    val p = pripona?.trim()?.trimStart('.')?.takeIf { it.isNotBlank() }
    return if (p == null) bezLomitka else "$bezLomitka.$p"
}

private fun nejvyssiViewController(): UIViewController? {
    val okno = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?.keyWindow
    var vrchol = okno?.rootViewController
    while (vrchol?.presentedViewController != null) vrchol = vrchol.presentedViewController
    return vrchol
}
