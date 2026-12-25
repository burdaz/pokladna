@file:OptIn(ExperimentalNativeApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.log

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.crypto.PuvodChyby
import cz.ok3nko.pokladna.core.log.ZaznamPadu
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.experimental.ExperimentalNativeApi
import kotlin.time.Instant

/** Tag logu záznamu o pádu. */
internal const val TAG_PAD = "Pad"

private const val MS_ZA_SEKUNDU = 1000
private const val MAX_RAMCU = 20
private const val MAX_DELKA_RAMCE = 160
private const val MAX_RADKU = 1 + PuvodChyby.MAX_UROVNI
private const val MAX_DELKA_RADKU = 4 * 1024
private const val ZACATEK_SYMBOLU = "kfun:"

/** Konstruktory výjimek stdlib na začátku zásobníku (`Throwable`, `Exception`, …): místo pádu neříkají. */
private val KONSTRUKTOR_VYJIMKY = Regex("^kfun:kotlin\\.[A-Za-z.]*#<init>")

/** Znaky symbolu Kotlin/Native; schválně bez `/` a mezery, aby se za symbol nedostala cesta ke zdroji. */
private const val INTERPUNKCE_SYMBOLU = "_$<>.:-#(){};,?"

/**
 * Zápis pádu na iOS (docs/52 kap. 7), obdoba `ZachytPadu` na Androidu (docs/42 B-D5). Zapíše se jen čas, verze,
 * druhy výjimek a symboly Kotlinu, **nikdy text výjimky**. Zapíše se nejvýš jednou za proces a chyba zápisu se
 * nešíří. Nezachytí pády Objective-C, nativního kódu ani `fatalError`.
 */
internal class ZachytPaduIos(
    private val zaznam: ZaznamPadu,
    private val verze: String,
    private val tedMs: () -> Long = ::epochMs,
) {
    private val zapsano = AtomicBoolean(false)

    fun zapis(vyjimka: Throwable) {
        try {
            // pád ve více vláknech naráz: platí první, další by rozepsaný záznam přepsal; ukončení procesu z druhého
            // vlákna může první zápis přerušit (přijato, start neúplný soubor zvládne)
            if (zapsano.compareAndSet(expectedValue = false, newValue = true)) {
                zaznam.zapis(popisPaduIos(vyjimka, tedMs(), verze))
            }
        } catch (
            // záměrně Throwable (i nedostatek paměti): chyba zápisu nesmí zakrýt původní pád
            @Suppress("TooGenericExceptionCaught", "SwallowedException") _: Throwable,
        ) {
            // není kam logovat, proces končí
        }
    }
}

private fun epochMs(): Long = (NSDate().timeIntervalSince1970 * MS_ZA_SEKUNDU).toLong()

/** První řádek čas a verze, pak řádek na výjimku a její příčiny: druh a symboly od nejvnitřnějšího. */
internal fun popisPaduIos(vyjimka: Throwable, casMs: Long, verze: String): String = buildString {
    append("cas=").append(Instant.fromEpochMilliseconds(casMs)).append(" verze=").append(verze)
    PuvodChyby.retez(vyjimka).forEachIndexed { i, e ->
        append('\n').append(if (i == 0) "vyjimka=" else "pricina=")
        append(PuvodChyby.maska(e::class.qualifiedName ?: e::class.simpleName ?: "Anonymni"))
        e.getStackTrace().asSequence()
            .mapNotNull(::ramecIos)
            .dropWhile { KONSTRUKTOR_VYJIMKY.containsMatchIn(it) }
            .take(MAX_RAMCU)
            .forEach { append(" < ").append(it) }
    }
}

/**
 * Symbol `kfun:…` z řádku `getStackTrace()`; `null`, když na řádku není. Bere se jen souvislý úsek povolených znaků
 * (ne filtr celého řádku – z cesty `/Users/<jméno>/…` by zůstalo jméno), takže bez adres, cest a názvu binárky.
 */
internal fun ramecIos(radek: String): String? {
    val od = radek.indexOf(ZACATEK_SYMBOLU)
    if (od < 0) return null
    return radek.substring(od).takeWhile(::jeZnakSymbolu).take(MAX_DELKA_RAMCE)
}

private fun jeZnakSymbolu(c: Char): Boolean =
    c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in INTERPUNKCE_SYMBOLU

/**
 * Přepíše záznam pádu z minulého běhu do logu (kopie `prevezmiPad` z Androidu). Chyba ani poškozený soubor start
 * neshodí. Log je best-effort: soubor se smaže dřív, než asynchronní fronta logu řádky zapíše. Před prvním odemčením
 * soubor přečíst nejde a zůstane na další start.
 */
internal fun prevezmiPadIos(zaznam: ZaznamPadu, logger: Logger) {
    try {
        zaznam.prevezmi()?.lineSequence()?.take(MAX_RADKU)?.forEach { radek ->
            logger.e(tag = TAG_PAD) { "předchozí běh skončil pádem: ${radek.take(MAX_DELKA_RADKU)}" }
        }
    } catch (
        // záměrně obecně: evidence tržeb musí naběhnout i bez záznamu pádu
        @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
        logger.w(tag = TAG_PAD) { "záznam pádu nejde převzít: ${PuvodChyby.z(e)}" }
    }
}

/**
 * Převezme minulý pád a nastaví háček neošetřených výjimek; volá se jednou na proces z `inicializujLogovani`.
 * Po zápisu se zavolá předchozí háček a proces se vždy ukončí jako při neošetřené výjimce.
 */
internal fun zapniZachytPaduIos(adresarLogu: String, logger: Logger, verze: String) {
    val zaznam = ZaznamPadu(adresarLogu)
    prevezmiPadIos(zaznam, logger)
    val zachyt = ZachytPaduIos(zaznam, verze)
    var predchozi: ReportUnhandledExceptionHook? = null
    predchozi = setUnhandledExceptionHook { e ->
        poPadu(e, zachyt, predchozi) { terminateWithUnhandledException(it) }
    }
}

/** Tělo háčku: zápis → předchozí háček → [ukonci]; ukončení se zavolá vždy, i když předchozí háček vyhodí výjimku. */
internal fun poPadu(
    e: Throwable,
    zachyt: ZachytPaduIos,
    predchozi: ((Throwable) -> Unit)?,
    ukonci: (Throwable) -> Unit,
) {
    try {
        zachyt.zapis(e)
        predchozi?.invoke(e)
    } finally {
        ukonci(e)
    }
}
