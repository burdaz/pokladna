@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.export

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSError
import platform.Foundation.NSFileCoordinator
import platform.Foundation.NSFileCoordinatorWritingForReplacing
import platform.Foundation.NSURL

/**
 * Koordinace přístupu k souboru (docs/53 kap. 2.2). Jedna instance = jedna operace. V testech se nahrazuje, protože
 * `filecoordinationd` v samostatné testovací binárce simulátoru nedostupný (každá koordinace končí 256/512).
 */
internal interface Koordinator {
    /**
     * Zavolá [blok] s `newURL` (smí běžet jen jednou; nesmí vyhodit výjimku) a vrátí `null`. Když blok nespustí
     * (chyba koordinátoru, zrušení), vrátí typ chyby (`domain:code`). Blokuje volající vlákno.
     */
    fun koordinuj(url: NSURL, zapis: Boolean, blok: (NSURL) -> Unit): String?

    /** Uvolní čekání na koordinaci nebo na stažení z iCloudu; voláno z jiného vlákna. */
    fun cancel()
}

/** Produkční koordinace přes `NSFileCoordinator` (čtení `options = 0`, zápis `ForReplacing`). */
internal class SystemovyKoordinator : Koordinator {
    private val koordinator = NSFileCoordinator(filePresenter = null)

    override fun koordinuj(url: NSURL, zapis: Boolean, blok: (NSURL) -> Unit): String? = memScoped {
        val nsChyba = alloc<ObjCObjectVar<NSError?>>()
        var spusteno = false
        val akce: (NSURL?) -> Unit = { nova ->
            if (nova != null) {
                spusteno = true
                blok(nova)
            }
        }
        if (zapis) {
            koordinator.coordinateWritingItemAtURL(url, NSFileCoordinatorWritingForReplacing, nsChyba.ptr, akce)
        } else {
            koordinator.coordinateReadingItemAtURL(url, 0u, nsChyba.ptr, akce)
        }
        if (spusteno) null else PristupUrlIos.typ(nsChyba.value)
    }

    override fun cancel() = koordinator.cancel()
}
