package cz.ok3nko.pokladna.core.platform

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import kotlin.coroutines.cancellation.CancellationException

/**
 * Obranný obal [ZarizeniTrezor] (docs/24 kap. 2.2, nález 14): výjimka z trezoru → [Trezor.Nedostupny]
 * s [KOD_VYJIMKA_TREZORU], u zápisu `false`. Loguje se jen `simpleName` výjimky (bz N1) – zpráva může
 * obsahovat cestu, alias nebo značku. Krok 1a otevření i krok 7 volají trezor jen přes tento obal.
 */
internal class BezpecnyTrezor(val t: ZarizeniTrezor, private val log: Logger?) {
    /** Výsledek zápisu: [ok], [kod] = 0 pro `false` z trezoru, [KOD_VYJIMKA_TREZORU] pro výjimku. */
    class Zapis(val ok: Boolean, val kod: Int)

    val podporujeStavRady: Boolean
        get() = try {
            t.podporujeStavRady
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            vyjimka("podporujeStavRady", e)
            false
        }

    val prechodneKody: Set<Int>
        get() = try {
            t.prechodneKody
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            vyjimka("prechodneKody", e)
            emptySet()
        }

    fun znackaInstalace(p: EetEnvironment): Trezor<String> = cti("znackaInstalace") { t.znackaInstalace(p) }

    fun stavyRady(p: EetEnvironment): Trezor<List<StavRady>> = cti("stavyRady") { t.stavyRady(p) }

    fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> =
        cti("existujeAlias") { t.existujeAlias(alias, instalace) }

    fun ulozZnackuInstalace(p: EetEnvironment, uuid: String): Zapis = try {
        val ok = t.ulozZnackuInstalace(p, uuid)
        Zapis(ok, if (ok) 0 else KOD_ZAPIS_ODMITNUT)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        vyjimka("ulozZnackuInstalace", e)
        Zapis(false, KOD_VYJIMKA_TREZORU)
    }

    private inline fun <T> cti(op: String, blok: () -> Trezor<T>): Trezor<T> = try {
        blok()
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        vyjimka(op, e)
        Trezor.Nedostupny(KOD_VYJIMKA_TREZORU)
    }

    private fun vyjimka(op: String, e: Exception) {
        log?.w { "Trezor $op: výjimka ${e::class.simpleName}" }
    }

    companion object {
        /** `ulozZnackuInstalace` vrátil `false` (bez výjimky). */
        const val KOD_ZAPIS_ODMITNUT: Int = 0
    }
}
