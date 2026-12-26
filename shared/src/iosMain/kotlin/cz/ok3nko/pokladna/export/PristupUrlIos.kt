@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.export

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.posix.EINTR
import platform.posix.F_GETPATH
import platform.posix.MAXPATHLEN
import platform.posix.O_CLOEXEC
import platform.posix.O_NONBLOCK
import platform.posix.O_RDONLY
import platform.posix.S_IFMT
import platform.posix.S_IFREG
import platform.posix.close
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.free
import platform.posix.fstat
import platform.posix.open
import platform.posix.read
import platform.posix.realpath
import platform.posix.stat
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Čtení **cizího** souboru z výběru (security-scoped URL) na iOS (docs/53 kap. 2.2, oprava 26. 12. 2026): jediné
 * místo, kde `SouboryExportuIos` sahá mimo vlastní kontejner. Aplikace mimo kontejner **nezapisuje** (uložení dělá
 * systém z hotové kopie, `asCopy`). Do výsledků a logu jde jen `domain:code`, `POSIX:errno` nebo pevný důvod.
 *
 * Kontrola „mimo kontejner“ (R9) se dělá nad **otevřeným deskriptorem**: `fcntl(F_GETPATH)` vrátí skutečnou cestu
 * otevřeného souboru od jádra (bez čtení metadat předků, které sandbox u cizích složek, např. iCloud Drive, nepustí)
 * a čte se z téhož deskriptoru (bez TOCTOU).
 *
 * Pravidlo: v blocích Objective-C (koordinátor) se **nikdy** nevyhazuje Kotlin výjimka, ani `CancellationException`.
 * Zrušení se v bloku zjišťuje jen přes příznak; zrušení a vypršení limitu volajícího zavolá
 * `NSFileCoordinator.cancel()`.
 */
@Suppress("TooManyFunctions", "ReturnCount") // jedno místo přístupu k cizím URL; brzké návraty jsou čitelnější
internal object PristupUrlIos {
    private const val BLOK = 64 * 1024
    private const val POCATECNI_BUFFER = 64 * 1024

    /** Důvody odmítnutí cíle (do logu, bez cesty). */
    const val DUVOD_NENI_FILE = "neni-file"
    const val DUVOD_NENI_SOUBOR = "neni-soubor"
    const val DUVOD_V_KONTEJNERU = "v-kontejneru"
    const val DUVOD_GETPATH = "getpath"

    /** `realpath(3)`; `null` = cesta neexistuje nebo ji nejde vyhodnotit. Jen pro vlastní kontejner. */
    fun kanonicky(cesta: String): String? {
        val p = realpath(cesta, null) ?: return null
        try {
            return p.toKString()
        } finally {
            free(p)
        }
    }

    /** Kontejner aplikace po `realpath` (celé `NSHomeDirectory()`: Library, tmp, Documents); `null` = nejde určit. */
    fun kontejnerAplikace(): String? = kanonicky(platform.Foundation.NSHomeDirectory())

    /** `file://` URL s cestou, jinak `null` (`NeplatnyCil` bez I/O). O kontejneru rozhoduje až [ctiKoordinovane]. */
    fun souborova(url: NSURL?): NSURL? = url?.takeIf { it.fileURL && it.path != null }

    /**
     * Je [cesta] (od jádra) uvnitř [kontejner]? Kontejner se kanonizuje přes `realpath`; obě strany se navíc srovnají
     * na tvar bez `/private` (`/var` × `/private/var`), kdyby jádro a `realpath` vrátily jiný zápis.
     */
    fun uvnitr(cesta: String, kontejner: String): Boolean {
        val c = bezPrivate(cesta)
        return listOfNotNull(kanonicky(kontejner), kontejner).map(::bezPrivate).any { koren ->
            koren == "/" || c == koren.trimEnd('/') || c.startsWith(koren.trimEnd('/') + "/")
        }
    }

    private fun bezPrivate(cesta: String): String =
        if (cesta.startsWith("/private/var/") || cesta == "/private/var") cesta.removePrefix("/private") else cesta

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
     * `coordinateReadingItemAtURL`: čte se z `newURL` přes deskriptor. Mimo [kontejner], jen regulární soubor;
     * jinak `NeplatnyCil` a [odmitnuto] dostane důvod (bez cesty). Velikost z `fstat` > [limit] je rychlé odmítnutí,
     * rozhoduje počítadlo přečtených bajtů (nejvýš [limit] + 1 B).
     */
    suspend fun ctiKoordinovane(
        url: NSURL,
        limit: Int,
        kontejner: String,
        koordinace: () -> Koordinator = ::SystemovyKoordinator,
        odmitnuto: (String) -> Unit = {},
    ): CteniSouboru = koordinuj(koordinace, url, chyba = { CteniSouboru.Chyba(it) }) { nova, zruseno ->
        ctiSoubor(nova, limit, kontejner, zruseno, odmitnuto)
    }

    /**
     * Koordinace čtení. [prace] běží v bloku koordinátoru na `Dispatchers.IO` a nesmí vyhodit výjimku (vše se
     * zachytí a převede přes [chyba]). Zrušení nebo vypršení časového limitu volajícího zavolá `cancel()`, tím se
     * uvolní i čekání na koordinaci nebo na stažení od poskytovatele.
     */
    private suspend fun <T : Any> koordinuj(
        novyKoordinator: () -> Koordinator,
        url: NSURL,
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
                val typChyby = koordinator.koordinuj(url) { nova ->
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

    private fun posix(chyba: Int) = "POSIX:$chyba"

    /** Skutečná cesta otevřeného souboru (`F_GETPATH`), nebo `null` a [errnoVen] dostane `errno`. */
    fun cestaDeskriptoru(fd: Int, errnoVen: (Int) -> Unit = {}): String? = memScoped {
        val buf = allocArray<ByteVar>(MAXPATHLEN)
        if (fcntl(fd, F_GETPATH, buf) == -1) {
            errnoVen(errno)
            null
        } else {
            buf.toKString()
        }
    }

    /**
     * Otevře `newURL` (`O_NONBLOCK`: FIFO by jinak zablokoval `open`), ověří typ a umístění na deskriptoru a čte
     * z něj. Deskriptor se zavře vždy.
     */
    private fun ctiSoubor(
        url: NSURL,
        limit: Int,
        kontejner: String,
        zruseno: () -> Boolean,
        odmitnuto: (String) -> Unit,
    ): CteniSouboru {
        val cesta = url.path ?: return CteniSouboru.NeplatnyCil.also { odmitnuto(DUVOD_NENI_FILE) }
        var fd: Int
        do {
            fd = open(cesta, O_RDONLY or O_NONBLOCK or O_CLOEXEC)
        } while (fd < 0 && errno == EINTR)
        if (fd < 0) return CteniSouboru.Chyba(posix(errno))
        try {
            val velikost = memScoped {
                val st = alloc<stat>()
                if (fstat(fd, st.ptr) != 0) return CteniSouboru.Chyba(posix(errno))
                if ((st.st_mode.toInt() and S_IFMT) != S_IFREG) {
                    odmitnuto(DUVOD_NENI_SOUBOR)
                    return CteniSouboru.NeplatnyCil
                }
                st.st_size
            }
            var chybaGetpath = 0
            val skutecna = cestaDeskriptoru(fd) { chybaGetpath = it }
            if (skutecna == null) {
                odmitnuto("$DUVOD_GETPATH errno=$chybaGetpath")
                return CteniSouboru.NeplatnyCil
            }
            if (uvnitr(skutecna, kontejner)) {
                odmitnuto(DUVOD_V_KONTEJNERU)
                return CteniSouboru.NeplatnyCil
            }
            if (velikost > limit) return CteniSouboru.PrilisVelky
            return ctiDeskriptor(fd, velikost.toInt(), limit, zruseno)
        } finally {
            close(fd)
        }
    }

    private fun ctiDoPole(fd: Int, pole: ByteArray, od: Int, delka: Int): Long {
        while (true) {
            val r = pole.usePinned { p -> read(fd, p.addressOf(od), delka.toULong()) }
            if (r >= 0 || errno != EINTR) return r
        }
    }

    /**
     * Čte po blocích 64 KiB. Pole se alokuje přesně podle `fstat` ([velikost], paměťová špička = soubor, R11); po
     * zaplnění se zkusí přečíst 1 B: 0 = konec bez `copyOf`, jinak růst nejvýš do [limit] + 1. Víc než [limit] =
     * `PrilisVelky`.
     */
    private fun ctiDeskriptor(fd: Int, velikost: Int, limit: Int, zruseno: () -> Boolean): CteniSouboru {
        val s = StavCteni(ByteArray(if (velikost > 0) velikost else POCATECNI_BUFFER))
        while (!s.konec) {
            val chyba = if (zruseno()) CteniSouboru.Chyba("Zruseno") else dalsiKrok(fd, s, limit)
            if (chyba != null) return chyba
        }
        return CteniSouboru.Ok(if (s.celkem == s.buffer.size) s.buffer else s.buffer.copyOf(s.celkem))
    }

    private class StavCteni(var buffer: ByteArray) {
        var celkem = 0
        var konec = false
    }

    /** Jedno čtení; `null` = pokračovat (nebo [StavCteni.konec]), jinak výsledek se selháním. */
    private fun dalsiKrok(fd: Int, s: StavCteni, limit: Int): CteniSouboru? {
        if (s.celkem == s.buffer.size) return rozsir(fd, s, limit)
        val precteno = ctiDoPole(fd, s.buffer, s.celkem, minOf(BLOK, s.buffer.size - s.celkem))
        return when {
            precteno < 0 -> CteniSouboru.Chyba(posix(errno))

            precteno == 0L -> null.also { s.konec = true }

            else -> {
                s.celkem += precteno.toInt()
                if (s.celkem > limit) CteniSouboru.PrilisVelky else null
            }
        }
    }

    /** Pole je plné: 1 B navíc. 0 = konec (bez `copyOf`), jinak růst nejvýš do [limit] + 1. */
    private fun rozsir(fd: Int, s: StavCteni, limit: Int): CteniSouboru? {
        val sonda = ByteArray(1)
        val r = ctiDoPole(fd, sonda, 0, 1)
        return when {
            r < 0 -> CteniSouboru.Chyba(posix(errno))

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
