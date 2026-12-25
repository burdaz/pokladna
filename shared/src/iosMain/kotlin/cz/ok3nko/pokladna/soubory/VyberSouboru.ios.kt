@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.soubory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import cz.ok3nko.pokladna.export.smazCil
import cz.ok3nko.pokladna.export.vytvorZastupce
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.Channel
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindowScene
import platform.UIKit.presentationController
import platform.UniformTypeIdentifiers.UTTypeItem
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

@Composable
internal actual fun rememberVyberSouboru(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): () -> Unit {
    val kanal = rememberKanalVyberu(onError, onVysledek)
    val odkaz = remember { OdkazNaPicker() }
    val spoustec = remember(kanal) { SpoustecVyberu(doruc = { odkaz.predej(kanal, it) }, pickerVisi = odkaz::visi) }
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
            doruc = { odkaz.predej(kanal, it) },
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

/**
 * Naposledy spuštěný picker: pozná, že „probíhající“ výběr už nevisí a příznak je zastaralý.
 *
 * `UIDocumentPickerViewController` se zobrazuje **asynchronně** (čeká na vzdálenou službu; naměřeno 4 s po čistém
 * startu, docs/53 kap. 2.1): do dokončení prezentace jsou `presentedViewController` i `presentingViewController` nil.
 * Picker, který se načítá, proto platí za viditelný; až po [NACITANI_NEJVYS] se bere jako tichý neúspěch.
 */
internal class OdkazNaPicker(
    private val cas: TimeSource = TimeSource.Monotonic,
    private val jeVidet: (UIViewController) -> Boolean = ::jeVidet,
) {
    private var picker: UIViewController? = null
    private var spusten: TimeMark? = null
    private var zobrazen = false

    fun nastav(novy: UIViewController) {
        picker = novy
        spusten = cas.markNow()
        zobrazen = false
    }

    /** Z `completion` prezentace; pozdní volání staršího pickeru se ignoruje. */
    fun zobrazen(ktery: UIViewController) {
        if (picker == ktery) zobrazen = true
    }

    fun uvolni() {
        picker = null
    }

    fun visi(): Boolean {
        val p = picker ?: return false
        val nacitaSe = !zobrazen && spusten?.let { it.elapsedNow() < NACITANI_NEJVYS } == true
        return nacitaSe || jeVidet(p)
    }

    companion object {
        val NACITANI_NEJVYS = 30.seconds
    }
}

/** Konec výběru: uvolní picker a předá výsledek do Compose (`trySend` nehází). */
private fun OdkazNaPicker.predej(kanal: Channel<VysledekVyberu>, vysledek: VysledekVyberu) {
    uvolni()
    kanal.trySend(vysledek)
}

/** I zavírající se picker je vidět: klepnutí během animace nesmí přepsat příznak (pozdní výsledek se doručí). */
private fun jeVidet(picker: UIViewController): Boolean =
    picker.presentingViewController != null || picker.isBeingPresented() || picker.isBeingDismissed()

/**
 * Zobrazí picker. `false` (doručí se chyba), když [presenter] už něco zobrazuje: UIKit by žádost potichu zahodil a
 * delegáta nezavolal. Ověřuje se **předem**; kontrola hned po `presentViewController` by selhala i u pickeru, který se
 * teprve načítá, delegát by se uvolnil a výběr by se ztratil (nález ručního průchodu 25. 12. 2026).
 */
private fun prezentuj(presenter: UIViewController, picker: UIViewController, odkaz: OdkazNaPicker): Boolean {
    if (presenter.presentedViewController != null) return false
    odkaz.nastav(picker)
    presenter.presentViewController(picker, animated = true) {
        odkaz.zobrazen(picker)
        zalogujVyber("zobrazen")
    }
    return true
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
