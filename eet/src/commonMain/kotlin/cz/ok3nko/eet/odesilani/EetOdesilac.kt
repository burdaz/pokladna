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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// API odesílání EET (docs/20, PR 3b): příprava (kontrola + podpis) a jedna HTTP výměna s mezní dobou.

/** Limit celé obálky v bajtech UTF-8: „12 kB“ vykládáme konzervativně jako 12 000 B (docs/20 O9 B). */
internal const val LIMIT_ZPRAVY_B = 12_000

/**
 * Nejvyšší stáří připravené zprávy v [EetOdesilac.odesli] (B10, K8) – jen pojistka (`require`, chyba programu).
 * Platí pro monotónní i reálné hodiny ([PripravenaZprava.stariVMezich]). Musí být větší než
 * [MAX_STARI_CERSTVA], viz tam.
 */
internal val MAX_STARI = 60.seconds

/**
 * Hranice [PripravenaZprava.jeCerstva] (docs/20 kap. 4.2). Hystereze vůči [MAX_STARI]: `core` volá `jeCerstva()`
 * a hned potom `odesli`; mezi tím může systém proces uspat (Doze, iOS na pozadí). Rezerva
 * `MAX_STARI − MAX_STARI_CERSTVA` (10 s) zajistí, že zpráva, kterou `core` uznal za čerstvou, v `odesli`
 * nespadne na `IllegalArgumentException` (stáří není chyba programu, oponent k2-2). Delší uspání → IAE zůstává.
 */
internal val MAX_STARI_CERSTVA = 50.seconds

/**
 * Tolerance reálných hodin posunutých dozadu v [PripravenaZprava.jeCerstva]: `dat_odesl` smí být nejvýš o 5 s
 * „v budoucnosti“ vůči `epochSecondsNow()` (docs/20 kap. 0.0c, S1).
 *
 * Proč ne 0: `dat_odesl` i reálný čas jsou celé sekundy (kvantování ±1 s) a NTP/síť operátora může hodiny
 * mezi sestavením hlavičky a kontrolou krokově opravit o jednotky sekund – to není důvod zprávu zahodit.
 * Proč ne víc: větší posun dozadu znamená ruční změnu hodin nebo přepnutí zdroje času; tehdy reálnému měření
 * stáří nelze věřit a monotónní hodiny mohly během spánku stát – bezpečnější je zprávu sestavit znovu
 * (nové `uuid_zpravy`, `dat_odesl`), což je levné a nic neodešlo.
 */
internal val TOLERANCE_ZPET_CERSTVA = 5.seconds

/**
 * Tolerance posunu dozadu v pojistce [EetOdesilac.odesli]. Hystereze jako u [MAX_STARI] (+10 s): zpráva, kterou
 * `jeCerstva()` uznala, nespadne v `odesli` na IAE kvůli drobné korekci hodin (NTP) mezi oběma voláními.
 */
internal val TOLERANCE_ZPET = 15.seconds

/** Jeden odesílač = jedno prostředí. Endpoint výhradně z [prostredi]. Bezstavový, vláknově bezpečný. */
interface EetOdesilac {
    val prostredi: EetEnvironment

    /**
     * Zkontroluje vstup a podepíše zprávu (podpis až těsně před odesláním).
     *
     * BLOKUJÍCÍ (AndroidKeyStore = IPC): volat mimo Main, s limitem podle docs/20 kap. 3.4.
     * Nikdy nevyhodí výjimku (`Error` propadne). [dataElement] se vloží bajtově beze změny.
     * Výsledek odeslat ihned, neukládat (před odesláním [PripravenaZprava.jeCerstva], pojistka v `odesli` 60 s).
     */
    fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava

    /**
     * Jedna HTTP výměna, nikdy neopakuje. Mezní doba [timeoutMs] (2–20 s, § 19 ZoET) pokrývá celou výměnu
     * (DNS, TLS, odeslání, čtení těla), ne podpis ani parse.
     *
     * Vyhodí jen `CancellationException` (vnější zrušení) a `IllegalArgumentException` /
     * `IllegalStateException` (chyba programu) – ty výhradně z kontrol před I/O (prostředí, mezní doba, stáří,
     * brána B-2, jednorázovost), takže nikdy po zahájení odeslání a **toto volání** nic neodeslalo. Pozor:
     * u jednorázovosti mohla zpráva odejít dřívějším voláním. Cokoli z HTTP výměny (vč.
     * `IllegalArgumentException` / `IllegalStateException` z enginu) → `Nedoruceno(SIT)` (F10, docs/20
     * kap. 0.0d). `Error` propadne.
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
    /**
     * @throws IllegalArgumentException prostředí není povolené nebo je zavřená brána B-2 (produkce).
     *
     * Propadnout může i jiná výjimka: první volání líně vytváří sdílený HTTP klient (`eetHttpClient by lazy`,
     * konstrukce enginu OkHttp/Darwin) a jeho selhání se nepřevádí. `shared` proto chytá obecně (`Exception`),
     * ne jen IAE, a aplikace nesmí spadnout.
     */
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
    /** `dat_odesl` z hlavičky (s od epochy); referenční bod stáří podle reálných hodin. */
    val datOdesl: Long,
    val prvniZaslani: Boolean,
    val overeni: Boolean?,
    /** UTF-8 obálky = přesně to, co odejde. */
    internal val bytes: ByteArray,
    /** Monotónní značka konce přípravy (po podpisu). */
    internal val vytvoreno: ComparableTimeMark,
    /** Reálné hodiny (s od epochy); produkce `epochSecondsNow`, testy virtuální čas. */
    internal val realnyCas: () -> Long,
) {
    /** Nastaví první [EetOdesilac.odesli]; druhé odeslání téže zprávy je chyba programu. */
    internal val odeslana = AtomicBoolean(false)

    val velikostB: Int get() = bytes.size

    /**
     * Stáří ≤ 50 s ([MAX_STARI_CERSTVA]) podle monotónních i reálných hodin, posun reálných hodin dozadu nejvýš
     * 5 s ([TOLERANCE_ZPET_CERSTVA]); `core` kontroluje před `odesli` (zastaralou zprávu neodešle, docs/20
     * kap. 4.2). Pojistka v `odesli` je 60 s / 15 s ([MAX_STARI], [TOLERANCE_ZPET]) – rezerva na uspání
     * a korekci hodin mezi voláními.
     */
    fun jeCerstva(): Boolean = stariVMezich(MAX_STARI_CERSTVA, TOLERANCE_ZPET_CERSTVA)

    /**
     * Zpráva je zastaralá, pokud to řeknou monotónní hodiny NEBO reálné hodiny (docs/20 kap. 0.0c, S1):
     * - monotónní ([vytvoreno]) ve hlubokém spánku zařízení stojí (Android, iOS) → samy by spánek nepoznaly;
     * - reálné (`realnyCas() − datOdesl`) běží i ve spánku, ale dají se posunout; posun dopředu se projeví jako
     *   stáří, posun dozadu nad [zpet] jako zastaralost.
     *
     * Reálné stáří se měří od `dat_odesl` (vzniká před podpisem, docs/20 kap. 3.4), zahrnuje tedy i dobu podpisu.
     */
    internal fun stariVMezich(max: Duration, zpet: Duration): Boolean {
        if (vytvoreno.elapsedNow() > max) return false
        val realne = realnyCas() - datOdesl
        return realne >= -zpet.inWholeSeconds && realne <= max.inWholeSeconds
    }

    /** Bez Dat. */
    override fun toString() = "PripravenaZprava($prostredi, $uuidZpravy, prvni=$prvniZaslani, $velikostB B)"
}

/** [EetResult] + metadata pokusu (docs/18 kap. 8). */
data class OdeslaniVysledek(val result: EetResult, val durationMillis: Long, val requestBytes: Int)
