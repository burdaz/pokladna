@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.soubory

import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.presentationController
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Naposledy spuštěný picker jedné obrazovky: pozná, že „probíhající“ výběr už nevisí a příznak je zastaralý.
 *
 * `UIDocumentPickerViewController` se zobrazuje **asynchronně** (čeká na vzdálenou službu; naměřeno 4 s po čistém
 * startu, docs/53 kap. 2.1): do dokončení prezentace jsou `presentedViewController` i `presentingViewController` nil.
 * Picker, který se načítá, proto platí za viditelný; až po [NACITANI_NEJVYS] se bere jako tichý neúspěch.
 *
 * Po opuštění obrazovky ([opust]) se picker zavře, načítající se hned po zobrazení. Do té doby drží odkaz i delegáta
 * (UIKit ho drží slabě), aby případný výběr aspoň uklidil cíl saveru.
 */
internal class OdkazNaPicker(
    private val cas: TimeSource = TimeSource.Monotonic,
    private val jeVidet: (UIViewController) -> Boolean = ::jeVidet,
    private val zavri: (UIViewController, () -> Unit) -> Unit = ::zavriPicker,
) {
    private var picker: UIViewController? = null
    private var delegat: DelegatVyberu? = null
    private var spusten: TimeMark? = null
    private var zobrazen = false
    private var opusten = false

    fun nastav(novy: UIViewController, delegat: DelegatVyberu? = null) {
        picker = novy
        this.delegat = delegat
        spusten = cas.markNow()
        zobrazen = false
    }

    /** Z `completion` prezentace; pozdní volání staršího pickeru se ignoruje. */
    fun zobrazen(ktery: UIViewController) {
        if (picker != ktery) return
        zobrazen = true
        if (opusten) zavri(ktery, ::uvolni)
    }

    fun opust() {
        opusten = true
        if (picker !=
            null
        ) {
            zalogujVyber("obrazovka opuštěna, ${if (zobrazen) "zavírá se" else "zavře se po zobrazení"}")
        }
        if (zobrazen) picker?.let { zavri(it, ::uvolni) }
    }

    fun uvolni() {
        picker = null
        delegat = null
    }

    fun nacitaSe(): Boolean = picker != null && !zobrazen && spusten?.let { it.elapsedNow() < NACITANI_NEJVYS } == true

    fun visi(): Boolean = nacitaSe() || picker?.let(jeVidet) == true

    companion object {
        val NACITANI_NEJVYS = 30.seconds
    }
}

/** I zavírající se picker je vidět: klepnutí během animace nesmí přepsat příznak (pozdní výsledek se doručí). */
private fun jeVidet(picker: UIViewController): Boolean =
    picker.presentingViewController != null || picker.isBeingPresented() || picker.isBeingDismissed()

private fun zavriPicker(picker: UIViewController, hotovo: () -> Unit) =
    picker.dismissViewControllerAnimated(true) { hotovo() }

/** Poslední spuštěný picker v procesu; jen hlavní vlákno. Načítající se picker jiné obrazovky jinak nejde poznat. */
private var posledniPicker: OdkazNaPicker? = null

/**
 * Jde teď zobrazit picker? Když [presenter] už něco zobrazuje (nebo se picker jiné obrazovky načítá), UIKit by žádost
 * potichu zahodil a delegáta nezavolal.
 */
internal fun jeVolny(presenter: UIViewController): Boolean =
    presenter.presentedViewController == null && posledniPicker?.nacitaSe() != true

/**
 * Zobrazí picker; [volny] se ověřuje **předem** (`false` = doručí se chyba). Po [zobraz] se výsledek neověřuje: picker
 * se teprve načítá, synchronní kontrola by ho prohlásila za nezobrazený, delegát by se uvolnil a výběr by se ztratil
 * (nález ručního průchodu 25. 12. 2026).
 */
internal fun prezentuj(
    volny: () -> Boolean,
    zobraz: (dokonceno: () -> Unit) -> Unit,
    picker: UIViewController,
    odkaz: OdkazNaPicker,
    delegat: DelegatVyberu,
): Boolean {
    if (!volny()) return false
    odkaz.nastav(picker, delegat)
    zobraz {
        zalogujVyber("zobrazen")
        odkaz.zobrazen(picker)
    }
    return true
}

internal fun prezentuj(
    presenter: UIViewController,
    picker: UIDocumentPickerViewController,
    odkaz: OdkazNaPicker,
    delegat: DelegatVyberu,
): Boolean {
    picker.delegate = delegat
    picker.presentationController?.delegate = delegat
    return prezentuj(
        volny = { jeVolny(presenter) },
        zobraz = { dokonceno ->
            posledniPicker = odkaz
            presenter.presentViewController(picker, animated = true) { dokonceno() }
        },
        picker = picker,
        odkaz = odkaz,
        delegat = delegat,
    )
}
