@file:OptIn(ExperimentalAtomicApi::class, ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.soubory

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIPresentationController
import platform.darwin.NSObject
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/** Výsledek výběru: [urls] (`null` = zrušeno), nebo [chyba], když se výběr nepodařilo otevřít. */
internal class VysledekVyberu(val urls: List<NSURL>?, val chyba: Throwable? = null)

/**
 * Delegát `UIDocumentPickerViewController` s **jednorázovým příznakem**: výsledek se doručí nejvýš jednou, další
 * volání (UIKit je volá z dokončení zavírací animace, někdy opakovaně) se ignorují. Z bloku Objective-C nikdy
 * nevyletí Kotlin výjimka (shodila by proces, SIGABRT). Prázdný seznam URL = zrušení; zavření gestem
 * (`presentationControllerDidDismiss`) = zrušení.
 */
internal class DelegatVyberu(private val doruc: (List<NSURL>?) -> Unit) :
    NSObject(),
    UIDocumentPickerDelegateProtocol,
    UIAdaptivePresentationControllerDelegateProtocol {
    private val hotovo = AtomicBoolean(false)

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun dokonci(udalost: String, urls: List<NSURL>?) {
        val prvni = hotovo.compareAndSet(expectedValue = false, newValue = true)
        zalogujVyber("$udalost, počet ${urls?.size ?: 0}${if (prvni) "" else ", ignorováno"}")
        if (!prvni) return
        try {
            doruc(urls?.takeIf { it.isNotEmpty() })
        } catch (e: Throwable) {
            // výjimka nesmí projít přes hranici Objective-C
        }
    }

    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) =
        dokonci("didPick", didPickDocumentsAtURLs.filterIsInstance<NSURL>())

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = dokonci("wasCancelled", null)

    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) =
        dokonci("didDismiss", null)
}

/** Jen druh události a počet; nikdy název, cesta ani obsah souboru. Nehází (volá se z bloků Objective-C). */
internal fun zalogujVyber(zprava: String) {
    runCatching { Logger.i(tag = Tagy.UI) { "Výběr souboru: $zprava" } }
}

/**
 * Hlídá, že běží nejvýš jeden výběr, drží silnou referenci na delegáta (UIKit ho drží slabě) a po výsledku vše
 * uvolní. Prezentaci obstarává [spust] (v testech podstrčená). [poVyberu] běží v delegátu před doručením (aplikace
 * ho od Q14 B nepoužívá); [doruc] nesmí házet (v aplikaci `trySend`).
 */
internal class SpoustecVyberu(
    private val doruc: (VysledekVyberu) -> Unit,
    private val poVyberu: (List<NSURL>) -> Unit = {},
    private val pickerVisi: () -> Boolean = { true },
) {
    private val probiha = AtomicBoolean(false)
    private var drzak: DelegatVyberu? = null

    /**
     * `false` = výběr už běží (ignorováno), nebo se nepodařilo prezentovat (doručena [VysledekVyberu.chyba]).
     * Příznak „probíhá“ bez viditelného pickeru ([pickerVisi] = `false`, delegát se nezavolal) je zastaralý a
     * přepíše se;
     * případný pozdní výsledek starého delegáta se jen uklidí ([poVyberu]) a nedoručí.
     */
    @Suppress("TooGenericExceptionCaught")
    fun spust(predstav: (DelegatVyberu) -> Boolean): Boolean {
        if (probiha.load() && !pickerVisi()) {
            drzak = null
            probiha.store(false)
        }
        if (!probiha.compareAndSet(expectedValue = false, newValue = true)) {
            zalogujVyber("klepnutí ignorováno, výběr už běží")
            return false
        }
        lateinit var delegat: DelegatVyberu
        delegat = DelegatVyberu { urls ->
            runCatching { urls?.let(poVyberu) }
            if (drzak === delegat) {
                drzak = null
                probiha.store(false)
                doruc(VysledekVyberu(urls))
            }
        }
        drzak = delegat
        var chyba: Throwable? = null
        val predstaveno = try {
            predstav(delegat)
        } catch (e: Throwable) {
            chyba = e
            false
        }
        val duvod = chyba?.let { it::class.simpleName } ?: "obsazeno, chybí okno nebo kopie souboru"
        zalogujVyber(if (predstaveno) "otevírá se" else "nejde otevřít, $duvod")
        if (!predstaveno && drzak === delegat) {
            drzak = null
            probiha.store(false)
            doruc(VysledekVyberu(null, chyba ?: IllegalStateException("Výběr souboru nelze zobrazit")))
        }
        return predstaveno
    }
}
