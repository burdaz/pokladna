package cz.ok3nko.pokladna.pozadi

import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSRecursiveLock
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationProtectedDataDidBecomeAvailable
import platform.UIKit.UIApplicationWillResignActiveNotification

/**
 * Události životního cyklu aplikace na iOS (docs/52 kap. 4.3). Všechny metody se volají na **hlavním vlákně**
 * a mají prázdnou výchozí implementaci, takže posluchač přepíše jen to, co potřebuje.
 */
internal interface PosluchacAplikace {
    /** `UIApplicationDidBecomeActive`; [chranenaData] = `UIApplication.protectedDataAvailable`. */
    fun poAktivaci(chranenaData: Boolean) = Unit

    /** `UIApplicationWillResignActive` (přepínač aplikací, Ovládací centrum, hovor): aplikace už není použitelná. */
    fun predDeaktivaci() = Unit

    /** `UIApplicationDidEnterBackground`. */
    fun poOdchoduNaPozadi() = Unit

    /** `UIApplicationProtectedDataDidBecomeAvailable`: po prvním odemčení se chráněná data zpřístupnila. */
    fun poZpristupneniChranenychDat() = Unit
}

/** Zdroj událostí aplikace (v testech náhrada, v aplikaci [UIKitStavAplikace]). */
internal interface ZdrojStavuAplikace {
    /** Přihlásí [posluchac]; vrací funkci pro odhlášení. */
    fun pripoj(posluchac: PosluchacAplikace): () -> Unit
}

/** Oznámení UIKit doručovaná na hlavní frontě. */
internal object UIKitStavAplikace : ZdrojStavuAplikace {
    override fun pripoj(posluchac: PosluchacAplikace): () -> Unit {
        val odhlaseni = listOf(
            pozorujOznameni(UIApplicationDidBecomeActiveNotification) {
                posluchac.poAktivaci(UIApplication.sharedApplication.protectedDataAvailable)
            },
            pozorujOznameni(UIApplicationWillResignActiveNotification) { posluchac.predDeaktivaci() },
            pozorujOznameni(UIApplicationDidEnterBackgroundNotification) { posluchac.poOdchoduNaPozadi() },
            pozorujOznameni(UIApplicationProtectedDataDidBecomeAvailable) {
                posluchac.poZpristupneniChranenychDat()
            },
        )
        return { odhlaseni.forEach { it() } }
    }
}

/**
 * Přihlásí [akce] k oznámení [jmeno] na hlavní frontě; vrací funkci pro odhlášení. Společné místo pro všechny
 * pozorovatele `NSNotificationCenter` v aplikaci (zdroj stavu aplikace, pozadí, hodin).
 */
internal fun pozorujOznameni(jmeno: String?, akce: () -> Unit): () -> Unit {
    val centrum = NSNotificationCenter.defaultCenter
    val pozorovatel = centrum.addObserverForName(
        name = jmeno,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
        usingBlock = { _ -> akce() },
    )
    return { centrum.removeObserver(pozorovatel) }
}

/** Zámek pro krátké kritické sekce (stav sdílený mezi hlavním vláknem a korutinami); rekurzivní. */
internal class ZamekIos {
    private val zamek = NSRecursiveLock()

    fun <T> pod(blok: () -> T): T {
        zamek.lock()
        try {
            return blok()
        } finally {
            zamek.unlock()
        }
    }
}
