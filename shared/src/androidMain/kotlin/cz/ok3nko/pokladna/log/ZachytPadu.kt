package cz.ok3nko.pokladna.log

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.crypto.PuvodChyby
import cz.ok3nko.pokladna.core.log.ZaznamPadu
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Instant

/** Tag logu záznamu o pádu (lokální konstanta `shared`). */
internal const val TAG_PAD = "Pad"

private const val MAX_RAMCU = 20
private const val MAX_DELKA_RAMCE = 160
private const val MAX_RADKU = 1 + PuvodChyby.MAX_UROVNI
private const val MAX_DELKA_RADKU = 4 * 1024

/**
 * Zápis pádu do lokálního logu (docs/42 B-D5), nic se nikam neposílá.
 *
 * Log zapisuje asynchronně, jeho fronta se při pádu ztratí. Pád se proto hned a synchronně zapíše do [ZaznamPadu]
 * a do logu ho přepíše [prevezmiPad] při dalším startu. Zapisuje se jen čas, verze, druhy výjimek a místa v kódu,
 * **nikdy text výjimky** (mohl by nést data). Pád vždy dokončí [puvodni] obsluha (systémový dialog, ukončení procesu).
 *
 * Nezachytí pád před inicializací logu, pád nativního kódu ani zamrznutí (ANR).
 */
internal class ZachytPadu(
    private val zaznam: ZaznamPadu,
    private val puvodni: Thread.UncaughtExceptionHandler?,
    private val verze: String,
    private val tedMs: () -> Long = System::currentTimeMillis,
) : Thread.UncaughtExceptionHandler {
    private val zapsano = AtomicBoolean(false)

    override fun uncaughtException(vlakno: Thread, vyjimka: Throwable) {
        try {
            // pád ve více vláknech naráz: platí první, další by rozepsaný záznam přepsal
            if (zapsano.compareAndSet(false, true)) zaznam.zapis(popisPadu(vyjimka, tedMs(), verze))
        } catch (
            // záměrně Throwable (i nedostatek paměti): chyba zápisu nesmí zakrýt původní pád
            @Suppress("TooGenericExceptionCaught", "SwallowedException") _: Throwable,
        ) {
            // není kam logovat, proces končí
        } finally {
            puvodni?.uncaughtException(vlakno, vyjimka)
        }
    }
}

/** První řádek čas a verze, pak řádek na výjimku a její příčiny: druh a místa v kódu od nejvnitřnějšího. */
internal fun popisPadu(vyjimka: Throwable, casMs: Long, verze: String): String = buildString {
    append("cas=").append(Instant.fromEpochMilliseconds(casMs)).append(" verze=").append(verze)
    PuvodChyby.retez(vyjimka).forEachIndexed { i, e ->
        append('\n').append(if (i == 0) "vyjimka=" else "pricina=")
        append(PuvodChyby.maska(e::class.java.name))
        e.stackTrace.take(MAX_RAMCU).forEach { append(" < ").append(ramec(it)) }
    }
}

private fun ramec(r: StackTraceElement): String = "${r.className}.${r.methodName}:${r.lineNumber}"
    .filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "_$<>.:-" }
    .take(MAX_DELKA_RAMCE)

/**
 * Přepíše záznam pádu z minulého běhu do logu. Chyba ani poškozený soubor start neshodí. Log je best-effort:
 * skončí-li proces dřív, než se jeho fronta zapíše, záznam se ztratí.
 */
internal fun prevezmiPad(zaznam: ZaznamPadu, logger: Logger) {
    try {
        zaznam.prevezmi()?.lineSequence()?.take(MAX_RADKU)?.forEach { radek ->
            logger.e(tag = TAG_PAD) { "předchozí běh skončil pádem: ${radek.take(MAX_DELKA_RADKU)}" }
        }
    } catch (
        // záměrně obecně (i SecurityException): evidence tržeb musí naběhnout i bez záznamu pádu
        @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
        logger.w(tag = TAG_PAD) { "záznam pádu nejde převzít: ${PuvodChyby.z(e)}" }
    }
}

/** Převezme minulý pád a zapne záchyt; volá se jednou na proces z `inicializujLogovani`. */
internal fun zapniZachytPadu(adresarLogu: String, logger: Logger, verze: String) {
    val zaznam = ZaznamPadu(adresarLogu)
    prevezmiPad(zaznam, logger)
    Thread.setDefaultUncaughtExceptionHandler(
        ZachytPadu(zaznam, Thread.getDefaultUncaughtExceptionHandler(), verze),
    )
}
