@file:OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)

package cz.ok3nko.pokladna.soubory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import cz.ok3nko.pokladna.export.PristupUrlIos
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.channels.Channel
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsRegularFileKey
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
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.ref.WeakReference

@Composable
internal actual fun rememberVyberSouboru(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): () -> Unit {
    val kanal = rememberKanalVyberu(onError, onVysledek)
    val odkaz = remember { OdkazNaPicker() }
    val spoustec = remember(kanal) { SpoustecVyberu(doruc = { kanal.trySend(it) }, pickerVisi = odkaz::visi) }
    return remember(spoustec) {
        {
            spoustec.spust { predstavOtevreni(it, odkaz) }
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
    val odkaz = remember { OdkazNaPicker() }
    val spoustec = remember(kanal) {
        SpoustecVyberu(
            doruc = { kanal.trySend(it) },
            poVyberu = { urls -> urls.firstOrNull()?.let(::smazCil) },
            pickerVisi = odkaz::visi,
        )
    }
    return remember(spoustec) {
        { nazev, pripona ->
            spoustec.spust { predstavUlozeni(it, odkaz, nazev, pripona) }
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

/** Slabý odkaz na naposledy prezentovaný picker: pozná, že „probíhající“ výběr už nevisí (tichý neúspěch). */
internal class OdkazNaPicker {
    private var odkaz: WeakReference<UIViewController>? = null

    fun nastav(picker: UIViewController) {
        odkaz = WeakReference(picker)
    }

    fun visi(): Boolean {
        val picker = odkaz?.value ?: return false
        return picker.presentingViewController != null || picker.isBeingPresented()
    }
}

/**
 * `presentViewController` může potichu selhat (presenter už prezentuje nebo se zavírá) a žádný delegát se pak nezavolá;
 * proto se po prezentaci ověří, že picker skutečně visí, jinak `false` (doručí se chyba a uvolní příznak).
 */
private fun prezentuj(presenter: UIViewController, picker: UIViewController, odkaz: OdkazNaPicker): Boolean {
    presenter.presentViewController(picker, animated = true, completion = null)
    val ok = presenter.presentedViewController === picker
    if (ok) odkaz.nastav(picker)
    return ok
}

private fun predstavOtevreni(delegat: DelegatVyberu, odkaz: OdkazNaPicker): Boolean {
    val presenter = nejvyssiViewController() ?: return false
    val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOfNotNull(UTTypeItem))
    picker.allowsMultipleSelection = false
    picker.delegate = delegat
    picker.presentationController?.delegate = delegat
    return prezentuj(presenter, picker, odkaz)
}

/**
 * Stejně jako saver FileKitu: prázdný zástupný soubor s navrženým názvem v kořeni `NSTemporaryDirectory()`
 * (`UIDocumentPickerViewController(forExportingURLs)` ho nabídne k uložení; při uložení se **přesune** do cíle, po
 * zrušení zůstává a uklízí ho `SouboryExportuIos`). Vybraný cíl se po výběru smaže ([smazCil]).
 */
private fun predstavUlozeni(delegat: DelegatVyberu, odkaz: OdkazNaPicker, nazev: String, pripona: String?): Boolean {
    val presenter = nejvyssiViewController() ?: return false
    val zastupce = vytvorZastupce(nazev, pripona)
    val picker = zastupce?.let { UIDocumentPickerViewController(forExportingURLs = listOf(it)) }
    picker?.delegate = delegat
    picker?.presentationController?.delegate = delegat
    return picker != null && prezentuj(presenter, picker, odkaz)
}

internal fun vytvorZastupce(
    nazev: String,
    pripona: String?,
    adresar: NSURL = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true),
): NSURL? = adresar.URLByAppendingPathComponent(nazevZastupce(nazev, pripona))
    ?.takeIf { NSData().writeToURL(it, true) }

/**
 * UIDocumentPicker pro export vytvoří na vybraném místě prázdný soubor; mažeme ho (jako FileKit), ale jen když je
 * to **regulární soubor** (`removeItemAtURL` maže i adresáře rekurzivně). Kontrolu „mimo kontejner aplikace“
 * (`PristupUrlIos.povolena`) tady nedělá: cíl uvnitř kontejneru `SouboryExportuIos` stejně odmítne, než do něj zapíše.
 * `stop…` jen po úspěšném `start…`. Vrací `true`, když se smazalo.
 */
internal fun smazCil(url: NSURL): Boolean = PristupUrlIos.sPristupem(url) {
    if (jeRegularniSoubor(url)) NSFileManager.defaultManager.removeItemAtURL(url, null) else false
}

private fun jeRegularniSoubor(url: NSURL): Boolean = memScoped {
    val v = alloc<ObjCObjectVar<Any?>>()
    url.getResourceValue(v.ptr, forKey = NSURLIsRegularFileKey, error = null) &&
        (v.value as? NSNumber)?.boolValue == true
}

/**
 * Název zástupného souboru jako ve FileKitu: `/` se nahradí `:` (v Souborech se zobrazí jako `/`; i v příponě),
 * přípona se ořízne o mezery a úvodní tečky a prázdná se vynechá.
 */
internal fun nazevZastupce(nazev: String, pripona: String?): String {
    val bezLomitka = nazev.replace("/", ":")
    val p = pripona?.trim()?.trimStart('.')?.replace("/", ":")?.takeIf { it.isNotBlank() }
    return if (p == null) bezLomitka else "$bezLomitka.$p"
}

private fun nejvyssiViewController(): UIViewController? {
    val okno = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?.keyWindow
    var vrchol = okno?.rootViewController
    while (true) {
        val dalsi = vrchol?.presentedViewController?.takeUnless { it.isBeingDismissed() } ?: break
        vrchol = dalsi
    }
    return vrchol
}
