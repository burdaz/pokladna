package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment

// Platformní rozhraní (docs/16 kap. 3.4, docs/22 kap. 2.2, docs/24 kap. 2.2). Trezor a hodiny implementuje `core`
// (Android/iOS), `shared` předá instanci; ostatní rozhraní implementuje `shared`.

/**
 * Hodiny: [ted] = epoch sekundy (čas tržeb, auditu), [monotonicMs] = monotónní milisekundy (měření).
 *
 * Smlouva pro PR 7 (docs/28 kap. 2.2, [DOH-8]): [ted] = `epochSecondsNow()` (stejný zdroj jako `dat_odesl` v `eet`);
 * [monotonicMs] **zahrnuje hluboký spánek** (Android `elapsedRealtime`, iOS `CLOCK_MONOTONIC_RAW`) – platí pro
 * hlídání času, globální backoff fronty i limit dávky. Testy (`FakeHodiny`) posouvají monotónní čas ručně; spánek
 * = posun obou hodnot.
 */
interface Hodiny {
    fun ted(): Long
    fun monotonicMs(): Long

    /**
     * Pevná hodnota implementace (docs/29 kap. 2.3, O-C5): `true` jen po kontraktním testu na zařízení (uspat ≥ 5 min,
     * Δmono ≈ Δreal ± 1 s; `SpanekHodinTest`, PR 7a). Android zůstává `false` až do pilotu (docs/32 Q5 B). Bez ní
     * `core` z kotvy neextrapoluje: `StavCasu.zivy = false`, pravidlo 2a ani
     * automatické splnění pravidel 3 a 5 neplatí. Android `SystemClock.elapsedRealtime()`, iOS `CLOCK_MONOTONIC_RAW`
     * (ne `CLOCK_UPTIME_RAW`, ne `systemUptime`).
     */
    val monotonicVcetneSpanku: Boolean get() = false
}

/** iOS `errSecInteractionNotAllowed`: Keychain před prvním odemčením (docs/16 kap. 3.5 krok 1, N-1). */
const val ERR_SEC_INTERACTION_NOT_ALLOWED: Int = -25308

/** Výsledek čtení z Keystore/Keychain (ThisDeviceOnly, mimo DB a zálohu, N-2). */
sealed interface Trezor<out T> {
    /** `toString` bez hodnoty: značka instalace ani alias nepatří do logu (docs/22 kap. 2.1, bz N-d). */
    data class Nalezeno<T>(val hodnota: T) : Trezor<T> {
        override fun toString(): String = "Nalezeno(***)"
    }

    data object Chybi : Trezor<Nothing>

    data class Nedostupny(val kod: Int) : Trezor<Nothing>
}

/** Kód [Trezor.Nedostupny] pro výjimku z trezoru (obal v `core`, docs/24 kap. 2.2); jen `simpleName` do logu. */
const val KOD_VYJIMKA_TREZORU: Int = Int.MIN_VALUE

// Kódy [Trezor.Nedostupny] z platformy (záporné, mimo kódy SQLite a KeyStore; docs/32 kap. 3.1)

/** `IOException` při čtení nebo zápisu souboru trezoru. */
const val KOD_TREZOR_IO: Int = -1001

/** Soubor trezoru je čitelný, ale formát, součet nebo položka jsou neplatné (cesta opravy: `odlozVadnyStav`). */
const val KOD_TREZOR_VADNY: Int = -1002

/** `android.security.KeyStoreException.isTransientFailure` (API 33+); patří do `prechodneKody`. */
const val KOD_KEYSTORE_PRECHODNY: Int = -1003

/** Ostatní chyby KeyStore (API 31–32 vždy, fail-closed). */
const val KOD_KEYSTORE: Int = -1004

/** Náhrada trezoru bez trvalého úložiště ([NepodporovanyTrezor]: zkušební proces Androidu). */
const val KOD_TREZOR_NEPODPOROVAN: Int = -1005

/**
 * Stav číselné řady v trezoru: (rok, Z, poslední přidělené pořadí) – **jen PRODUKCE** (Z 1–9,
 * docs/24 kap. 2.2, op N2). Hodnoty nejsou citlivé (jsou i v čísle účtenky).
 */
data class StavRady(val rok: Int, val z: Int, val posledni: Long) {
    init {
        require(rok in 2026..2099 && z in 1..9 && posledni in 1..9_999_999) { "Neplatný stav řady" }
    }
}

/**
 * Trezor zařízení (Keystore/Keychain, ThisDeviceOnly; docs/16 kap. 6.6.1, docs/22 kap. 2.2, docs/24 kap. 2.2).
 *
 * Smlouva pro PR 7 (**podmínka merge: kontraktní test `ZarizeniTrezorKontrakt` na zařízení**):
 * - **žádná metoda nehází výjimku**; `core` přesto každé volání obalí (výjimka → [Trezor.Nedostupny]
 *   s [KOD_VYJIMKA_TREZORU], u zápisu `false`);
 * - [znackaInstalace] při více aliasech vrátí nejnovější, nebo [Trezor.Chybi]; iOS před prvním odemčením
 *   [Trezor.Nedostupny] s kódem [ERR_SEC_INTERACTION_NOT_ALLOWED];
 * - [ulozZnackuInstalace] **nahradí** předchozí značku prostředí (Android: založí
 *   `eet-instalace-{prostredi}-{uuid}`, ostatní `eet-instalace-{prostredi}-*` smaže); `false` = nezapsáno;
 * - [stavyRady] vrací **všechny** uložené položky (nejvýš [MAX_STAVU_RADY]); neplatná uložená položka →
 *   [Trezor.Nedostupny]; bez podpory ([podporujeStavRady] = `false`) `Nalezeno(∅)`;
 * - [ulozStavRady] serializovaný read-modify-write: přidá nebo zvýší `(rok, Z)`, **nikdy nesníží**; jinak
 *   se nic nemaže, jen při překročení stropu [MAX_STAVU_RADY] se vyklízí **podle roku** (docs/25 kap. 2.2):
 *   (1) roky < rok zapisované položky − 1, nejstarší první; (2) budoucí roky > rok položky, nejvzdálenější
 *   první; (3) rok − 1. Rok zapisované položky se nevyklízí nikdy. V rámci roku odpadne dříve založená
 *   položka. Bez podpory `false` bez účinku. Volá ji jen PR 5 a jen v PRODUKCI; detekce (krok 7) **nikdy**;
 * - [ulozStavRady] a [ulozCasFs] nad nečitelným nebo neplatným úložištěm vrátí `false` a nic nepřepíší
 *   (bezpecak S3); vadná položka nesmí zastavit prodej natrvalo (kód mimo [prechodneKody], cesta opravy
 *   s auditem – `PokladnaCore.opravTrezor`, docs/32 kap. 3.4);
 * - [casFs] = nejvyšší čas potvrzený FS (`dat_prij` jen z prvního zaslání, v PRODUKCI s ověřeným podpisem, při
 *   |odchylka| + nejistota ≤ 300 s; P1 A, docs/29 kap. 1.4); [Trezor.Chybi] = nikdy nezapsán. [ulozCasFs] =
 *   monotónní maximum, mimo rozsah 1 767 222 000 ≤ čas < 4 102 441 200 s (SEČ 2026–2099) `false` – platí při čtení
 *   i zápisu (zapisuje PR 6);
 * - [existujeAlias] bez načtení klíče (Android `containsAlias`, iOS `SecItemCopyMatching` bez
 *   `kSecReturnData`); iOS `true` jen s aktuální [instalace] v `kSecAttrGeneric` položky certifikátu
 *   (K2 A, chrání jen před přeinstalací), Android [instalace] nepoužije;
 * - [prechodneKody] = známé přechodné kódy [Trezor.Nedostupny] (K5 A): trvalá nedostupnost s takovým kódem jen
 *   varuje, jinak po > 72 h zastaví prodej. Android `{KOD_KEYSTORE_PRECHODNY}` (podle
 *   `KeyStoreException.isTransientFailure`), iOS `{ERR_SEC_INTERACTION_NOT_ALLOWED}` (docs/52 kap. 2.1);
 * - [odlozVadnyStav] = cesta opravy vadného souboru stavu (`KOD_TREZOR_VADNY`), viz metoda;
 * - [produkcni] = jen trvalý trezor zařízení; `core` jiný pro PRODUKCI neotevře.
 *
 * Úložiště: iOS (docs/52 kap. 2) položky Keychainu `kSecClassGenericPassword` se službou
 * `cz.ok3nko.pokladna.trezor.<prostředí>` – účet `znacka` (UUID) a `stav` (stav řady a čas FS ve formátu
 * `FormatTrezoru`, stejném jako soubor Androidu), `AfterFirstUnlockThisDeviceOnly`, `Synchronizable = false`, bez
 * sdílené access group (atributy nastavuje jen adaptér `PolozkyKeychainu` v `eet`). Android (implementuje `core`,
 * `shared` předá instanci): značka instalace = alias v AndroidKeyStore (`eet-instalace-{prostredi}-{uuid}`, HMAC, bez
 * autentizace uživatele a bez StrongBox), stav řady a čas FS v souboru `noBackupFilesDir/trezor` (K6 A) se
 * součtem SHA-256; zápis jednoho souboru serializuje zámek na kanonickou cestu.
 *
 * Kódy [Trezor.Nedostupny] z platformy: [KOD_TREZOR_IO], [KOD_TREZOR_VADNY], [KOD_KEYSTORE_PRECHODNY],
 * [KOD_KEYSTORE], [KOD_TREZOR_NEPODPOROVAN].
 */
interface ZarizeniTrezor {
    fun znackaInstalace(prostredi: EetEnvironment): Trezor<String>
    fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean
    val podporujeStavRady: Boolean
    fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>>
    fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean

    /** Čas FS v s od epochy (P1 A, docs/25 kap. 2.2); `Chybi` = nikdy nezapsán. */
    fun casFs(prostredi: EetEnvironment): Trezor<Long>

    /**
     * Monotónní maximum; mimo 1 767 222 000 ≤ cas < 4 102 441 200 (SEČ 2026–2099) → `false` (po `PRIJATO`
     * prvního zaslání, jen při shodě s hodinami ≤ 300 s).
     */
    fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean

    /** `Nalezeno(true/false)` | `Nedostupny(kod)`; bez načtení klíče. */
    fun existujeAlias(alias: String, instalace: String): Trezor<Boolean>

    val prechodneKody: Set<Int> get() = emptySet()

    /**
     * Cesta opravy [P7-6]: pod zámkem úložiště znovu přečte stav a **jen je-li stále vadný**
     * ([KOD_TREZOR_VADNY]) ho přejmenuje stranou (`…vadny-<epoch s>`, při kolizi s příponou `-1` … `-1000`);
     * **nikdy nemaže**. Jinak (platný, chybějící, nečitelný, bez podpory, všechna jména obsazena) `false`.
     *
     * Volá se uvnitř zápisové DB transakce na jediném zápisovém vlákně (přejmenování a audit s výsledkem jsou jedna
     * operace): implementace musí být **rychlá a bez čekání** (bez sítě, UI a autentizace). Android: jen lokální
     * přejmenování souboru, bez KeyStore. iOS [ODCHYLKA docs/32 kap. 3.4, docs/52 Q4 A]: stav je položka Keychainu,
     * takže se přejmenuje účet `stav` → `stav.vadny-<s>[-n]` (čtení, dotazy na volné jméno a jedno `SecItemUpdate`
     * – lokální volání bez interakce; před prvním odemčením selže s −25308 a vrátí `false`).
     */
    fun odlozVadnyStav(prostredi: EetEnvironment): Boolean = false

    /**
     * Jistič proti náhradě trezoru v PRODUKCI [O-8a-2]: `true` mají jen skutečné trvalé trezory zařízení
     * (Android, iOS). `core` při otevření PRODUKCE trezor s `false` odmítne bez I/O.
     */
    val produkcni: Boolean get() = false

    /**
     * Systém může trezor vrátit do staršího stavu (docs/54 kap. 7, Q4 A): iOS `true` – obnova iPhonu ze zálohy vrátí
     * položky Keychainu do téhož telefonu ve stavu ze zálohy (starém i prázdném) a nic to neprozradí. V PRODUKCI je
     * pak každá volba Z neúplná (`Neuplnost.TrezorMuzeBytStary`). Android `false`: trezor leží mimo zálohu. Stálá
     * vlastnost platformy, bez I/O.
     */
    val muzeVratitStarsiStav: Boolean get() = false

    companion object {
        /** Strop počtu stavů řady v trezoru (3 roky × 9 Z; docs/24 kap. 2.2). */
        const val MAX_STAVU_RADY = 27
    }
}
