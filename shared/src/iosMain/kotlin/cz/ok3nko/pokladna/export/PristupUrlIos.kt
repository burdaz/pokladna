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
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.Foundation.NSInputStream
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLFileSizeKey
import platform.Foundation.inputStreamWithURL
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
    inline fun <T> sPristupem(
        url: NSURL,
        start: (NSURL) -> Boolean = { it.startAccessingSecurityScopedResource() },
        stop: (NSURL) -> Unit = { it.stopAccessingSecurityScopedResource() },
        blok: () -> T,
    ): T {
        val zahajeno = start(url)
        try {
            return blok()
        } finally {
            if (zahajeno) stop(url)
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

    /**
     * `coordinateWritingItemAtURL(ForReplacing)`: [zapis] dostane `newURL` a zapíše bajty (zkrácení, bez dočasného
     * souboru). Samotný zápis je v `SouboryExportuIos` (jediný soubor s výjimkou Z12b), nesmí vyhodit výjimku.
     */
    suspend fun zapisKoordinovane(
        url: NSURL,
        koordinace: () -> Koordinator = ::SystemovyKoordinator,
        zapis: (NSURL) -> VysledekSouboru,
    ): VysledekSouboru = koordinuj(koordinace, url, true, { VysledekSouboru.Chyba(it) }) { nova, zruseno ->
        // zrušení během čekání na koordinaci: nezačínat zápis (zkrácení cíle)
        if (zruseno()) VysledekSouboru.Chyba("Zruseno") else zapis(nova)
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
        // UNDISPATCHED: hlídač je zaregistrovaný dřív, než se zruší volající
        val hlidac = launch(start = CoroutineStart.UNDISPATCHED) {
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

    private fun ctiDoPole(proud: NSInputStream, pole: ByteArray, od: Int, delka: Int): Long =
        pole.usePinned { p -> proud.read(p.addressOf(od).reinterpret<UByteVar>(), delka.toULong()) }

    /**
     * Čte po blocích 64 KiB. Při známé velikosti se pole alokuje přesně ([velikost], paměťová špička = soubor, R11);
     * po zaplnění se zkusí přečíst 1 B: 0 = konec bez `copyOf`, jinak růst nejvýš do [limit] + 1. Víc než [limit] =
     * `PrilisVelky`.
     */
    private fun ctiProud(url: NSURL, limit: Int, zruseno: () -> Boolean): CteniSouboru {
        val velikost = velikostSouboru(url)
        if (velikost != null && velikost > limit) return CteniSouboru.PrilisVelky
        val proud = NSInputStream.inputStreamWithURL(url) ?: return CteniSouboru.Chyba("NSInputStream:nil")
        proud.open()
        try {
            val s = StavCteni(ByteArray(velikost?.toInt() ?: POCATECNI_BUFFER))
            while (!s.konec) {
                val chyba = if (zruseno()) CteniSouboru.Chyba("Zruseno") else dalsiKrok(proud, s, limit)
                if (chyba != null) return chyba
            }
            return CteniSouboru.Ok(if (s.celkem == s.buffer.size) s.buffer else s.buffer.copyOf(s.celkem))
        } finally {
            proud.close()
        }
    }

    private class StavCteni(var buffer: ByteArray) {
        var celkem = 0
        var konec = false
    }

    /** Jedno čtení; `null` = pokračovat (nebo [StavCteni.konec]), jinak výsledek se selháním. */
    private fun dalsiKrok(proud: NSInputStream, s: StavCteni, limit: Int): CteniSouboru? {
        if (s.celkem == s.buffer.size) return rozsir(proud, s, limit)
        val precteno = ctiDoPole(proud, s.buffer, s.celkem, minOf(BLOK, s.buffer.size - s.celkem))
        return when {
            precteno < 0 -> CteniSouboru.Chyba(typ(proud.streamError))

            precteno == 0L -> null.also { s.konec = true }

            else -> {
                s.celkem += precteno.toInt()
                if (s.celkem > limit) CteniSouboru.PrilisVelky else null
            }
        }
    }

    /** Pole je plné: 1 B navíc. 0 = konec (bez `copyOf`), jinak růst nejvýš do [limit] + 1. */
    private fun rozsir(proud: NSInputStream, s: StavCteni, limit: Int): CteniSouboru? {
        val sonda = ByteArray(1)
        val r = ctiDoPole(proud, sonda, 0, 1)
        return when {
            r < 0 -> CteniSouboru.Chyba(typ(proud.streamError))

            r == 0L -> null.also { s.konec = true }

            s.celkem + 1L > limit -> CteniSouboru.PrilisVelky

            else -> {
                s.buffer = s.buffer.copyOf((s.buffer.size * 2L).coerceIn(s.celkem + 1L, limit + 1L).toInt())
                s.buffer[s.celkem++] = sonda[0]
                null
            }
        }
    }
}
