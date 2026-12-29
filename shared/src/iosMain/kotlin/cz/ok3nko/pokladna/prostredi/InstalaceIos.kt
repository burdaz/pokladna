@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.prostredi

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import platform.Foundation.NSBundle
import platform.Foundation.NSProcessInfo
import platform.Foundation.isiOSAppOnMac
import platform.posix.ENOENT
import platform.posix.errno
import platform.posix.lstat
import platform.posix.stat

// Zjištění, odkud je aplikace nainstalovaná (docs/54 kap. 4.1–4.3). Vývojový profil se nikdy nečte, rozhoduje
// jen jeho existence v balíku. Tokeny zjišťování hlídá tools/ci/kontrola-prostredi.sh (P9).

/** Binárka přeložená pro simulátor (rozlišení při kompilaci, ne proměnnou prostředí). */
internal expect fun jeSimulatorIos(): Boolean

private const val SOUBOR_PROFILU = "embedded.mobileprovision"

/** Skutečné zjištění. */
internal fun zjistiInstalaci(): InstalaceIos = urciInstalaci(
    simulator = ::jeSimulatorIos,
    mac = { NSProcessInfo.processInfo.isiOSAppOnMac() },
    profil = { instalaceZProfilu(NSBundle.mainBundle.bundlePath) },
)

/**
 * Pořadí: simulátor → Mac → profil; jakákoli výjimka = `NEZJISTENO`. Mac musí být před profilem: aplikace
 * pro iPhone na Macu profil nemá a vypadala by jako instalace z obchodu.
 */
internal fun urciInstalaci(simulator: () -> Boolean, mac: () -> Boolean, profil: () -> InstalaceIos): InstalaceIos =
    runCatching {
        when {
            simulator() -> InstalaceIos.SIMULATOR
            mac() -> InstalaceIos.MAC
            else -> profil()
        }
    }.getOrDefault(InstalaceIos.NEZJISTENO)

/**
 * Vývojový profil v balíku: existuje (i jako odkaz) → `VYVOJOVA`; chybí a balík sám existuje → `OBCHOD`;
 * prázdná nebo neexistující cesta balíku i jiná chyba → `NEZJISTENO`.
 */
internal fun instalaceZProfilu(cestaBaliku: String?): InstalaceIos {
    if (cestaBaliku.isNullOrEmpty()) return InstalaceIos.NEZJISTENO
    return when (chybaCesty("$cestaBaliku/$SOUBOR_PROFILU")) {
        null -> InstalaceIos.VYVOJOVA
        ENOENT -> if (chybaCesty(cestaBaliku) == null) InstalaceIos.OBCHOD else InstalaceIos.NEZJISTENO
        else -> InstalaceIos.NEZJISTENO
    }
}

/**
 * TestFlight (docs/54 kap. 0.3 Q6, F10): instalace z obchodu (`OBCHOD`) **a zároveň** poslední část cesty účtenky
 * obchodu je `sandboxReceipt`. Účtenka z App Storu (`receipt`) ani nic jiného neznamená TestFlight; build z obchodu
 * nevyprší. Soubor účtenky se nečte, rozhoduje jen název v cestě.
 */
internal fun jeTestFlight(instalace: InstalaceIos, posledniCastCesty: String?): Boolean =
    instalace == InstalaceIos.OBCHOD && posledniCastCesty == "sandboxReceipt"

/** `lstat` cesty: `null` = existuje, jinak `errno` (přečtené hned po volání). */
private fun chybaCesty(cesta: String): Int? = memScoped {
    val info = alloc<stat>()
    if (lstat(cesta, info.ptr) == 0) null else errno
}
