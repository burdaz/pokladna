@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.transport.MAX_MEZNI_DOBA_MS
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.seconds

// API odesílání EET (docs/20, PR 3b): příprava (kontrola + podpis) a jedna HTTP výměna s mezní dobou.

/** Limit celé obálky v bajtech UTF-8: „12 kB“ vykládáme konzervativně jako 12 000 B (docs/20 O9 B). */
internal const val LIMIT_ZPRAVY_B = 12_000

/** Nejvyšší stáří připravené zprávy před odesláním (B10, K8). */
internal val MAX_STARI = 60.seconds

/** Jeden odesílač = jedno prostředí. Endpoint výhradně z [prostredi]. Bezstavový, vláknově bezpečný. */
interface EetOdesilac {
    val prostredi: EetEnvironment

    /**
     * Zkontroluje vstup a podepíše zprávu (podpis až těsně před odesláním).
     *
     * BLOKUJÍCÍ (AndroidKeyStore = IPC): volat mimo Main, s limitem podle docs/20 kap. 3.4.
     * Nikdy nevyhodí výjimku (`Error` propadne). [dataElement] se vloží bajtově beze změny.
     * Výsledek odeslat ihned, neukládat (max. 60 s, [PripravenaZprava.jeCerstva]).
     */
    fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava

    /**
     * Jedna HTTP výměna, nikdy neopakuje. Mezní doba [timeoutMs] (2–20 s, § 19 ZoET) pokrývá celou výměnu
     * (DNS, TLS, odeslání, čtení těla), ne podpis ani parse.
     *
     * Vyhodí jen `CancellationException` (vnější zrušení) a `IllegalArgumentException` /
     * `IllegalStateException` (chyba programu, vč. brány B-2; nikdy po odeslání).
     */
    suspend fun odesli(zprava: PripravenaZprava, timeoutMs: Long): OdeslaniVysledek

    companion object {
        /** § 19 ZoET. */
        const val MIN_TIMEOUT_MS = 2_000L
        const val MAX_TIMEOUT_MS = MAX_MEZNI_DOBA_MS
    }
}

/** Továrna odesílačů; `shared` ji dodá přes Koin (docs/20 kap. 3.5). */
fun interface EetOdesilacFactory {
    /** @throws IllegalArgumentException prostředí není povolené nebo je zavřená brána B-2 (produkce). */
    fun vytvor(prostredi: EetEnvironment): EetOdesilac
}

/** Výsledek [EetOdesilac.priprav]. */
sealed interface Priprava {
    class Ok(val zprava: PripravenaZprava) : Priprava {
        override fun toString() = "Ok($zprava)"
    }

    /** [popis] bez hodnot (EIČ, částky, `porad_cis`), max. 200 znaků. */
    class Chyba(val druh: DruhChybyPripravy, val popis: String) : Priprava {
        override fun toString() = "Chyba($druh, $popis)"
    }
}

/** Druh chyby přípravy; mapování na pokus a blokace docs/20 kap. 4.1. */
enum class DruhChybyPripravy {
    KLIC_DOCASNE_NEDOSTUPNY,
    KLIC_CHYBI,
    PODPIS,

    /** Zpráva (nebo už samotná Data) nad limitem [LIMIT_ZPRAVY_B]. */
    VELIKOST,

    /** Vadný vstup (Data, hlavička) nebo chyba vlastního kódu; opakování nepomůže → blokace `SYSTEMOVA`. */
    SESTAVENI,
}

/** Podepsaná, zkontrolovaná zpráva vázaná na odesílač daného prostředí. Jednorázová. */
class PripravenaZprava internal constructor(
    val prostredi: EetEnvironment,
    val uuidZpravy: String,
    val datOdesl: Long,
    val prvniZaslani: Boolean,
    val overeni: Boolean?,
    /** UTF-8 obálky = přesně to, co odejde. */
    internal val bytes: ByteArray,
    internal val vytvoreno: ComparableTimeMark,
) {
    /** Nastaví první [EetOdesilac.odesli]; druhé odeslání téže zprávy je chyba programu. */
    internal val odeslana = AtomicBoolean(false)

    val velikostB: Int get() = bytes.size

    /** Stáří ≤ 60 s; `core` kontroluje před `odesli` (zastaralou zprávu neodešle, docs/20 kap. 4.2). */
    fun jeCerstva(): Boolean = vytvoreno.elapsedNow() <= MAX_STARI

    /** Bez Dat. */
    override fun toString() = "PripravenaZprava($prostredi, $uuidZpravy, prvni=$prvniZaslani, $velikostB B)"
}

/** [EetResult] + metadata pokusu (docs/18 kap. 8). */
data class OdeslaniVysledek(val result: EetResult, val durationMillis: Long, val requestBytes: Int)
