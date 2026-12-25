package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.zaloha.PrehledZalohy
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException

/**
 * Úklid zbytku dočasného snímku zálohy po pádu (docs/41 kap. 3.3): počká na otevření DB (úklid běží pod zámkem zálohy
 * v jádru) a uklidí; chyba jde jen do logu jako `simpleName`. Volá se při startu na pozadí vedle úklidu exportu.
 */
suspend fun uklidZalohyPoOtevreni(zdroj: ZdrojJadra, logger: Logger?) {
    val j = (zdroj.stav.first { it is StavJadra.Otevreno } as StavJadra.Otevreno).jadro
    try {
        j.zaloha.uklid()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "zaloha uklid vyjimka=${e::class.simpleName}" }
    }
}

/**
 * Přehled pro kartu „Záloha“ a nabídku po uzávěrce (docs/41 kap. 6.1): [Skryto] (`JEN_OVERENI`, záloha
 * nepodporovaná na platformě; iOS ji od B1b podporuje) × [Nezjisteno] (DB nedostupná, chyba nebo výjimka při čtení:
 * karta zůstane s funkčními tlačítky) × [Zname].
 */
sealed interface PrehledZalohyUi {
    data object Skryto : PrehledZalohyUi

    data object Nezjisteno : PrehledZalohyUi

    class Zname(val prehled: PrehledZalohy) : PrehledZalohyUi

    /** Počet odložených DB pro dialog a texty (`0` když přehled není znám). */
    val odlozeneDb: Int get() = (this as? Zname)?.prehled?.odlozeneDb ?: 0
}

/** Načte přehled; do logu jen typ výsledku nebo `simpleName` výjimky. */
internal suspend fun nactiPrehledZalohy(j: Jadro, logger: Logger?): PrehledZalohyUi {
    val v = if (exportDatDostupny()) cti(j, logger) else ZalohaVysledek.Nepodporovano
    val bezne = v is ZalohaVysledek.Ok || v == ZalohaVysledek.Nepodporovano
    if (!bezne) logger?.w { "zaloha prehled ${v::class.simpleName}" }
    return when (v) {
        is ZalohaVysledek.Ok -> PrehledZalohyUi.Zname(v.hodnota)
        ZalohaVysledek.JenOvereni, ZalohaVysledek.Nepodporovano -> PrehledZalohyUi.Skryto
        else -> PrehledZalohyUi.Nezjisteno
    }
}

/** Výjimka z jádra je „nezjištěno“ (`Chyba`), ne pád; do logu jen `simpleName`. */
private suspend fun cti(j: Jadro, logger: Logger?): ZalohaVysledek<PrehledZalohy> = try {
    j.zaloha.posledni()
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    logger?.w { "zaloha prehled vyjimka=${e::class.simpleName}" }
    ZalohaVysledek.Chyba(e::class.simpleName ?: "Exception")
}
