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
 * Přehled pro kartu „Záloha“ a nabídku po uzávěrce (docs/41 kap. 6.1): `null` = nic nezobrazovat (iOS, `JEN_OVERENI`,
 * záloha nepodporovaná nebo chyba čtení; do logu jen typ).
 */
internal suspend fun nactiPrehledZalohy(j: Jadro, logger: Logger?): PrehledZalohy? {
    val v = if (exportDatDostupny()) cti(j, logger) else null
    if (v != null && v !is ZalohaVysledek.Ok) logger?.w { "zaloha prehled ${v::class.simpleName}" }
    return (v as? ZalohaVysledek.Ok)?.hodnota
}

private suspend fun cti(j: Jadro, logger: Logger?): ZalohaVysledek<PrehledZalohy>? = try {
    j.zaloha.posledni()
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    logger?.w { "zaloha prehled vyjimka=${e::class.simpleName}" }
    null
}
