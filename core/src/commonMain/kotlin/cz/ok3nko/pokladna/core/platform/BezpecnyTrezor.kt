package cz.ok3nko.pokladna.core.platform

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import kotlin.coroutines.cancellation.CancellationException

/**
 * Obranný obal [ZarizeniTrezor] (docs/24 kap. 2.2, nález 14): výjimka z trezoru → [Trezor.Nedostupny]
 * s [KOD_VYJIMKA_TREZORU], u zápisu `false`. Chytá každý `Throwable` kromě zrušení korutiny (i `Error`
 * z nativní vrstvy – fail-closed: detekce je pak neúplná a audit ji hlásí, docs/24 kap. 0.5). Loguje se
 * jen `simpleName` výjimky (bz N1) – zpráva může obsahovat cestu, alias nebo značku. Krok 1a otevření
 * i krok 7 volají trezor jen přes tento obal; podkladový trezor je soukromý (bz 4).
 */
internal class BezpecnyTrezor(private val t: ZarizeniTrezor, private val log: Logger?) {
    /** Výsledek zápisu: [ok], [kod] = 0 pro `false` z trezoru, [KOD_VYJIMKA_TREZORU] pro výjimku. */
    class Zapis(val ok: Boolean, val kod: Int)

    /** `null` = výjimka (bz 5: volající ji zaznamená jako nedostupné stavy, ne tiché „bez podpory“). */
    val podporujeStavRady: Boolean?
        get() = try {
            t.podporujeStavRady
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // cizí kód trezoru: i Error → null + audit (bz 5), ne tiché „bez podpory“
            if (e is CancellationException) throw e
            vyjimka("podporujeStavRady", e)
            null
        }

    val prechodneKody: Set<Int>
        get() = try {
            t.prechodneKody
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // cizí kód trezoru: i Error → nedostupné (fail-closed)
            if (e is CancellationException) throw e
            vyjimka("prechodneKody", e)
            emptySet()
        }

    /** [ZarizeniTrezor.produkcni]; výjimka = `false` (fail-closed: PRODUKCE se neotevře). */
    val produkcni: Boolean
        get() = try {
            t.produkcni
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // cizí kód trezoru: i Error → neprodukční
            if (e is CancellationException) throw e
            vyjimka("produkcni", e)
            false
        }

    /** [ZarizeniTrezor.muzeVratitStarsiStav]; výjimka = `true` (fail-closed: volba Z je neúplná). */
    val muzeVratitStarsiStav: Boolean
        get() = try {
            t.muzeVratitStarsiStav
        } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
            // cizí kód trezoru: i Error → volba Z jen s výslovným potvrzením
            if (e is CancellationException) throw e
            vyjimka("muzeVratitStarsiStav", e)
            true
        }

    /** Cesta opravy (docs/32 kap. 3.4): výjimka = `false`. */
    fun odlozVadnyStav(p: EetEnvironment): Boolean = try {
        t.odlozVadnyStav(p)
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        if (e is CancellationException) throw e
        vyjimka("odlozVadnyStav", e)
        false
    }

    fun znackaInstalace(p: EetEnvironment): Trezor<String> = cti("znackaInstalace") { t.znackaInstalace(p) }

    fun stavyRady(p: EetEnvironment): Trezor<List<StavRady>> = cti("stavyRady") { t.stavyRady(p) }

    fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> =
        cti("existujeAlias") { t.existujeAlias(alias, instalace) }

    fun ulozZnackuInstalace(p: EetEnvironment, uuid: String): Zapis = try {
        val ok = t.ulozZnackuInstalace(p, uuid)
        Zapis(ok, if (ok) 0 else KOD_ZAPIS_ODMITNUT)
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        // cizí kód trezoru: i Error → zápis se nepovažuje za provedený
        if (e is CancellationException) throw e
        vyjimka("ulozZnackuInstalace", e)
        Zapis(false, KOD_VYJIMKA_TREZORU)
    }

    fun casFs(p: EetEnvironment): Trezor<Long> = cti("casFs") { t.casFs(p) }

    /** Zápis stavu řady (docs/25 kap. 3.4): jen `rada/StavRadyTrezor.kt` (kontrola Z14c). */
    fun ulozStavRady(p: EetEnvironment, s: StavRady): Zapis = zapis("ulozStavRady") { t.ulozStavRady(p, s) }

    /** Zápis času FS (P1 A): volá PR 6 přes `rada/StavRadyTrezor.kt` (kontrola Z14c). */
    fun ulozCasFs(p: EetEnvironment, cas: Long): Zapis = zapis("ulozCasFs") { t.ulozCasFs(p, cas) }

    private inline fun zapis(op: String, blok: () -> Boolean): Zapis = try {
        val ok = blok()
        Zapis(ok, if (ok) 0 else KOD_ZAPIS_ODMITNUT)
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) { // obranný obal: i Error z nativní vrstvy
        if (e is CancellationException) throw e
        vyjimka(op, e)
        Zapis(false, KOD_VYJIMKA_TREZORU)
    }

    private inline fun <T> cti(op: String, blok: () -> Trezor<T>): Trezor<T> = try {
        blok()
    } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
        // cizí kód trezoru: i Error → Nedostupny + audit, blokace podle K5 (docs/24 kap. 0.5)
        if (e is CancellationException) throw e
        vyjimka(op, e)
        Trezor.Nedostupny(KOD_VYJIMKA_TREZORU)
    }

    private fun vyjimka(op: String, e: Throwable) {
        log?.w { "Trezor $op: výjimka ${e::class.simpleName}" }
    }

    companion object {
        /** `ulozZnackuInstalace` vrátil `false` (bez výjimky). */
        const val KOD_ZAPIS_ODMITNUT: Int = 0
    }
}
