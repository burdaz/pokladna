@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.export

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSInputStream
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLFileSizeKey
import platform.Foundation.create
import platform.Foundation.inputStreamWithURL
import platform.Foundation.writeToURL
import platform.posix.free
import platform.posix.realpath
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Přístup k **cizímu** souboru z výběru (security-scoped URL) na iOS (docs/53 kap. 2.2): jediné místo, kde
 * `SouboryExportuIos` čte a píše mimo vlastní kontejner. Do výsledků a logu jde jen `domain:code` chyby
 * (`localizedDescription` nese cestu a název souboru).
 *
 * Pravidlo: v blocích Objective-C (koordinátor) se **nikdy** nevyhazuje Kotlin výjimka, ani `CancellationException`.
 * Zrušení se v bloku zjišťuje jen přes příznak; zrušení a vypršení limitu volajícího zavolá
 * `NSFileCoordinator.cancel()`.
 */
@Suppress("TooManyFunctions", "ReturnCount") // jedno místo přístupu k cizím URL; brzké návraty jsou čitelnější
internal object PristupUrlIos {
    private const val BLOK = 64 * 1024
    private const val POCATECNI_BUFFER = 64 * 1024

    /** `realpath(3)`; `null` = cesta neexistuje nebo ji nejde vyhodnotit. */
    fun kanonicky(cesta: String): String? {
        val p = realpath(cesta, null) ?: return null
        try {
            return p.toKString()
        } finally {
            free(p)
        }
    }

    /**
     * Kanonická cesta cíle: existující soubor přes `realpath`, neexistující (saver ho po výběru smaže) přes rodičovský
     * adresář + poslední složka. `null` = nejde určit.
     */
    fun kanonickyCil(cesta: String): String? {
        kanonicky(cesta)?.let { return it }
        val posledniLomitko = cesta.trimEnd('/').lastIndexOf('/')
        if (posledniLomitko < 0) return null
        val rodic = if (posledniLomitko == 0) "/" else cesta.substring(0, posledniLomitko)
        val nazev = cesta.trimEnd('/').substring(posledniLomitko + 1)
        if (nazev.isEmpty() || nazev == "." || nazev == "..") return null
        val rodicKanonicky = kanonicky(rodic) ?: return null
        return rodicKanonicky.trimEnd('/') + "/" + nazev
    }

    /** Kontejner aplikace po `realpath` (celé `NSHomeDirectory()`: Library, tmp, Documents); `null` = nejde určit. */
    fun kontejnerAplikace(): String? = kanonicky(platform.Foundation.NSHomeDirectory())

    /**
     * file URL mimo [kontejner] aplikace, jinak `null` (`NeplatnyCil`, bez I/O kromě `realpath`). Porovnání jde přes
     * `realpath` obou stran (`/var` × `/private/var`). Celý kontejner je zakázaný: výběr nikdy nesmí zapsat do DB,
     * trezoru ani vlastních dočasných souborů.
     */
    fun povolena(url: NSURL?, kontejner: String): NSURL? {
        if (url == null || !url.fileURL) return null
        val cesta = url.path ?: return null
        val cil = kanonickyCil(cesta) ?: return null
        val koren = kanonicky(kontejner) ?: kontejner
        val uvnitr = cil == koren || cil.startsWith(koren.trimEnd('/') + "/")
        return if (uvnitr) null else url
    }

    /** `start…`; `stop…` jen po úspěšném `start` (jako FileKit); `start == false` se toleruje (sandbox, simulátor). */
    inline fun <T> sPristupem(url: NSURL, blok: () -> T): T {
        val zahajeno = url.startAccessingSecurityScopedResource()
        try {
            return blok()
        } finally {
            if (zahajeno) url.stopAccessingSecurityScopedResource()
        }
    }

    /** Do výsledku a logu jen `domain:code`. */
    fun typ(chyba: NSError?): String = chyba?.let { "${it.domain}:${it.code}" } ?: "NSError:nil"

    /**
     * `coordinateReadingItemAtURL`: čte se z `newURL`. `NSURLFileSizeKey` > [limit] je jen rychlé odmítnutí, rozhoduje
     * počítadlo přečtených bajtů (nejvýš [limit] + 1 B).
     */
    suspend fun ctiKoordinovane(
        url: NSURL,
        limit: Int,
        koordinace: () -> Koordinator = ::SystemovyKoordinator,
    ): CteniSouboru = koordinuj(koordinace, url, zapis = false, chyba = { CteniSouboru.Chyba(it) }) { nova, zruseno ->
        ctiProud(nova, limit, zruseno)
    }

    /** `coordinateWritingItemAtURL(ForReplacing)` + `NSData.writeToURL(newURL)` (zkrácení, bez dočasného souboru). */
    suspend fun zapisKoordinovane(
        url: NSURL,
        bajty: ByteArray,
        koordinace: () -> Koordinator = ::SystemovyKoordinator,
    ): VysledekSouboru = koordinuj(koordinace, url, zapis = true, chyba = { VysledekSouboru.Chyba(it) }) { nova, _ ->
        zapisData(nova, bajty)
    }

    /**
     * Společná koordinace. [prace] běží v bloku koordinátoru na `Dispatchers.IO` a nesmí vyhodit výjimku (vše se
     * zachytí a převede přes [chyba]). Zrušení nebo vypršení časového limitu volajícího zavolá `cancel()`, tím se
     * uvolní i čekání na koordinaci nebo na stažení z iCloudu.
     */
    private suspend fun <T : Any> koordinuj(
        novyKoordinator: () -> Koordinator,
        url: NSURL,
        zapis: Boolean,
        chyba: (String) -> T,
        prace: (NSURL, () -> Boolean) -> T,
    ): T = coroutineScope {
        val koordinator = novyKoordinator()
        val zruseno = AtomicBoolean(false)
        val hotovo = AtomicBoolean(false)
        val hlidac = launch {
            try {
                awaitCancellation()
            } finally {
                if (!hotovo.load()) {
                    zruseno.store(true)
                    koordinator.cancel()
                }
            }
        }
        try {
            withContext(Dispatchers.IO) {
                var vysledek: T? = null
                val typChyby = koordinator.koordinuj(url, zapis) { nova ->
                    vysledek = try {
                        prace(nova) { zruseno.load() }
                    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                        // přes hranici Objective-C nesmí projít žádná výjimka
                        chyba(e::class.simpleName ?: "Throwable")
                    }
                }
                vysledek ?: chyba(if (zruseno.load()) "Zruseno" else typChyby ?: "Koordinace:bez-vysledku")
            }
        } finally {
            hotovo.store(true)
            hlidac.cancel()
        }
    }

    private fun velikostSouboru(url: NSURL): Long? = memScoped {
        val v = alloc<ObjCObjectVar<Any?>>()
        if (url.getResourceValue(v.ptr, forKey = NSURLFileSizeKey, error = null)) {
            (v.value as? NSNumber)?.longLongValue
        } else {
            null
        }
    }

    /** Čte po blocích 64 KiB do pole, které roste podle skutečně přečtených bajtů; víc než [limit] = `PrilisVelky`. */
    private fun ctiProud(url: NSURL, limit: Int, zruseno: () -> Boolean): CteniSouboru {
        val strop = limit.toLong() + 1
        val velikost = velikostSouboru(url)
        if (velikost != null && velikost > limit) return CteniSouboru.PrilisVelky
        val proud = NSInputStream.inputStreamWithURL(url) ?: return CteniSouboru.Chyba("NSInputStream:nil")
        proud.open()
        try {
            var buffer = ByteArray((velikost?.plus(1) ?: POCATECNI_BUFFER.toLong()).coerceIn(1, strop).toInt())
            var celkem = 0
            while (true) {
                if (zruseno()) return CteniSouboru.Chyba("Zruseno")
                if (celkem == buffer.size) buffer = buffer.copyOf((buffer.size * 2L).coerceAtMost(strop).toInt())
                val delka = minOf(BLOK, buffer.size - celkem)
                val precteno = buffer.usePinned { p ->
                    proud.read(p.addressOf(celkem).reinterpret<UByteVar>(), delka.toULong())
                }
                if (precteno < 0) return CteniSouboru.Chyba(typ(proud.streamError))
                if (precteno == 0L) break
                celkem += precteno.toInt()
                if (celkem > limit) return CteniSouboru.PrilisVelky
            }
            return CteniSouboru.Ok(if (celkem == buffer.size) buffer else buffer.copyOf(celkem))
        } finally {
            proud.close()
        }
    }

    private fun zapisData(url: NSURL, bajty: ByteArray): VysledekSouboru {
        val data = if (bajty.isEmpty()) {
            NSData()
        } else {
            bajty.usePinned { NSData.create(bytes = it.addressOf(0), length = bajty.size.toULong()) }
        }
        return memScoped {
            val nsChyba = alloc<ObjCObjectVar<NSError?>>()
            val ok = data.writeToURL(url, 0u, nsChyba.ptr)
            if (ok) VysledekSouboru.Ok() else VysledekSouboru.Chyba(typ(nsChyba.value))
        }
    }
}
