# 32 – Návrh: práce na pozadí a platformní služby Androidu (PR 7 `feat/shared-pozadi`)

**Stav: návrh v3.2 – implementace 7a (kap. 17.6) a 7b (kap. 5.6) hotová; návrh v3 schválen autorem 15. 12. 2026** (Q1–Q8 rozhodnuty, kap. 14; [ODCHYLKA] P7-8 schválena autorem). Po 2 kolech review a cíleném ověření kap. 8a a 5.4 (kap. 17.5). Zadání: `12` fáze 3 „Práce na pozadí (PR 7)“, „Ochrana dat v aplikaci“, „Ověřit tvrzení `PRIVACY.md`“; rozhodnutí autora 15. 12. 2026: **teď jen Android, iOS až ve fázi „iOS release“**. Výjimka z brány S1–S5 platí (autor 14. 12. 2026). Základ: `main` `c3296e2` (PR 8 #68 a #69 mergnuté).

**Změna 19. 12. 2026 (`45`):** CI M2 (kap. 6.2) povoluje jediný druhý proces, `ZkusebniActivity` v `:zkouska`. Pravidlo jednoho procesu (kap. 7.7) platí dál pro ostrou DB, trezor, frontu a WorkManager; `jeHlavniProces` nahradil `vyzadujHlavniProces`.

**Historie:**

| Verze | Datum | Změna |
|---|---|---|
| v1 | 15. 12. 2026 | první návrh (architekt) |
| v2 | 15. 12. 2026 | 1. kolo review (OP-1–18, BZ-1–16, EET-1–8; kap. 17): rozdělení 7d na 7d1/7d2, testy `shared` na zařízení místo `androidApp`, ochrana běžícího workeru jen pro `eet-doslani`, upozornění R7 bez opakování a i z odložených DB, plán po `Limit` a při odchodu do pozadí, otevření DB při startu, otisk ze syrového textu s kontrolou před migrací a [ODCHYLKA] od „jako poškození“, `ProcessLifecycleOwner`, allowlisty M4/M8, kontrola AAB, `cross-platform-transfer`, otázka Q7-1, otázky autorovi sloučené na 8 |
| v2.1 | 15. 12. 2026 | 2. kolo review (BZ-17–23, D1–D7, R2-1–5; kap. 17.4) a požadavky řídicí session: správný název `android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE`, platná zástupná `teamId`, záznam neshody jako vlastní typ souboru, `ZALOZIT` až z prvního ON_START, trvalé omezení notifikací 1×/24 h, 7b až po 7a a po PR schématu z `35`, generátor otisku (kap. 5.4), nová kap. 8a „Rozhraní pro UI (fáze 4)“, upřesnění Q1, Q2, Q3, Q4, Q5, Q6 |
| v3 | 15. 12. 2026 | **schváleno autorem**: Q1–Q4 A, **Q5 B** (příznak spánku `false` až do pilotu, test spánku se v 7a provede jen pro záznam), Q6–Q8 A; 7b koder sonnet; cílené ověření kap. 8a a 5.4 (kap. 17.5): `vyvojoveModuly()` ve zdrojových sadách debug/release, náhrady v balíčku `cz.ok3nko.pokladna.vyvoj` s kontrolou dexu v CI, `ZarizeniTrezor.produkcni` (7a), generátor otisku nemění množinu objektů a neběží v CI, vazba otisku na tagy a změny schématu; souběh s UI rozhodnut A (změny kap. 8a značené [v3]); PIN volitelný → „potvrzení obsluhou (PIN, je-li zapnutý)“ |
| v3.1 | 15. 12. 2026 | implementace 7a (trezor Android, hodiny, oprava trezoru, `produkcni`, Q6 A): upřesnění kap. 3.3, 3.4, 3.10, 4.2, 11.1 podle skutečné implementace a rozhodnutí autora (oprava A, Q6 A); review implementace (kap. 17.6) |
| v3.2 | 16. 12. 2026 | implementace 7b: nová kap. 5.6 (odchylky a upřesnění), oprava 5.1/5.2 (vynechané objekty), doplněné dopady (kap. 15) z review 7b pro 7d2 a fázi 4, O-6/O-7/O-9 |

**Vazby:**

- `CLAUDE.md` (EET – pravidla, rozhodnutí); `13`; `15`; `17` kap. 3–5.
- `16` kap. 3.4, 3.5, 5.8, 5.9, 5.12, 6.6.1, 11, 14 (D-g); `22` kap. 2.1, 15; `24` kap. 2.2, 4, 14; `25` kap. 2.2, 3.4, 11, 17 (Q7-1); `27` kap. 2.2–2.5, 4.3, 4.4; `28` kap. 2.2, 6.1, 7, 8, 11, 17, 21; `29` kap. 2.3, 3.2, 11, 19; `31` kap. 4.2, 5.7; `19` kap. 5, 10; `30`; `PRIVACY.md`.
- Kód (`c3296e2`): `core/…/platform/{Platforma,Fronta,BezpecnyTrezor}.kt`, `rada/StavRadyTrezor.kt`, `cas/{StavCasu,HlidaniCasuZaklad,SnimekPameti}.kt`, `db/OtevreniDb.kt`, `Otevreni.kt`, `PokladnaCore.kt` (`cas`, `prepocitejCas()`), `fronta/{EetFronta,FrontaEet,PrepocetStavu,Backoff,Lhuty}.kt`, `core/src/androidMain/…/db/UlozisteAndroid.kt`, `commonTest/…/platform/ZarizeniTrezorKontrakt.kt`; `shared/…/prostredi/*`, `di/*`; `androidApp/src/main/*`; `tools/ci/{kontrola-sql.pl,kontrola-prostredi.sh}`, `tools/release/check-apk-prostredi.sh`.

**Značení:** **[D]** drobnost, zvolena doporučená varianta · **[P7-n]** rozhodnutí (kap. 13, otázky kap. 14) · **[MERGE]** podmínka merge · **[fáze 4]**, **[iOS release]** požadavek na pozdější fázi · **[ODCHYLKA]** odchylka od zadání nebo schváleného dokumentu · **[OP-n]/[BZ-n]/[EET-n]** nález review (kap. 17).

Jen návrh: signatury, pseudokód, tabulky. Ostatní dokumenty se nemění, změny jsou v kap. 15. **PR 7 nemění konstanty B-2 (`OVERENI_PODPISU_ODPOVEDI`, `OSTRY_PROVOZ_CORE`) ani `BranaB2VazbaTest`** [EET-8].

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **Pět PR** [P7-1]: **7c** ochrana dat (může hned) → **7a** platformní služby `core` → **7b** otisk schématu (po 7a a po PR schématu uzávěrky a exportu z `35`) → **7d1** `shared` společný kód (DI, `RelaceDb`, časovač v popředí; host + iOS) → **7d2** `shared` Android (WorkManager, síť, přijímače času, notifikace; testy na zařízení).
- **Trezor Android** [P7-5]: značka = alias v AndroidKeyStore; stav řady a čas FS v souboru `noBackupFilesDir/trezor/` (K6 A) se součtem SHA-256, atomický zápis, bez šifrování. Nečitelné se nepřepisuje; vadný soubor má cestu opravy s auditem (API v 7a, UI ve fázi 4). Implementace v `core/androidMain` → `ZarizeniTrezorKontrakt` na zařízení beze změny sady [MERGE].
- **Hodiny:** `elapsedRealtime()`; příznak `monotonicVcetneSpanku` **zůstává `false` až do pilotu** (Q5 B): odchylka hodin od FS jen varuje, 2a ani O-C8 neblokují. Ruční test spánku na Motorole se v 7a provede jen pro záznam do `09` [P7-10]; `StavCasu.monoNespolehlive`.
- **Otisk schématu** [P7-8]: SHA-256 syrového SQL každého objektu `sqlite_master`, povolené varianty pro verzi (jen přibývají), kontrola po migraci i před ní. Neshoda v PRODUKCI → `quick_check`; selže → cesta poškození, projde → `SchemaNeodpovida` bez zápisu, záznam mimo DB a notifikace. **[ODCHYLKA]** od „jako poškození“ (`12` ř. 70).
- **Plánování** [P7-2]: časovač v popředí (`commonMain`) + WorkManager vždy jako pojistka; o čase rozhoduje `core`; po `Limit` a při odchodu do pozadí s čekajícími tržbami plán ≤ 60 s. DB povolených prostředí otevře `shared` při prvním návratu do popředí (`START`); start procesu na pozadí DB nezakládá. UI fáze 4 se napojí přes `RelacePokladny` (kap. 8a). Síť: v popředí `zpracuj(SIT)`, na pozadí expedited, nejvýš 1× za 30 s.
- **Upozornění R7** ve 7d2 (bez žádosti o oprávnění – fáze 4), bez opakování a i při odložených DB.
- **Jeden proces:** CI (sloučený manifest), kontrola za běhu.
- **iOS** [P7-12]: kompiluje se, testy na simulátoru projdou; trezor „bez podpory“ + platformní konstanta „PRODUKCE neotevírat“; hodiny s příznakem `false`; plánovač jen v popředí.

### 0.2 Rozsah

| Oblast | PR |
|---|---|
| `dataExtractionRules` (3 sekce), NSC, `PROPERTY_USE_RESTRICTED_BACKUP_MODE`, CI `kontrola-manifestu.sh` (APK i AAB, M1–M9), skripty bmgr a ruční ověření `PRIVACY.md` | 7c |
| `AndroidZarizeniTrezor`, `NepodporovanyTrezor` (iOS), kódy chyb, `opravTrezor`, **`ZarizeniTrezor.produkcni`** a odmítnutí neprodukčního trezoru pro PRODUKCI (kap. 3.1) [O-8a-2], KDoc `Platforma.kt`, `systemoveHodiny()` (příznak spánku `false`, Q5 B), `StavCasu.monoNespolehlive`, testy na zařízení, `SpanekHodinTest`, `MereniProdejeTest`, výjimka Z12; podle Q6 A změna `zaplacenoQr` (příznak neúplné kontroly hodin v detailu záznamu stisku, kap. 3.10) | 7a |
| otisk `sqlite_master`, krok 6c, `SchemaNeodpovida`, záznam neshody mimo DB | 7b |
| `ModulyProstredi`, `RelaceDb` (otevření při startu, `START`), `PlanovacOdesilaniImpl`, `PlanovacPopredi`, rozhraní `StavPopredi` a `PlanovacPozadi`, iOS náhrady | 7d1 |
| WorkManager (konfigurace, továrna, workery, ochrana běžícího workeru), síťový callback, přijímač času, `ProcessLifecycleOwner`, keyguard, notifikace (R7, „evidence neběží“), kontrola procesu, device testy `:shared:connectedAndroidDeviceTest` | 7d2 |

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| BGTaskScheduler, `NWPathMonitor`, trezor v Keychainu, ochrana souborů (`CompleteUntilFirstUserAuthentication`, `isExcludedFromBackup`) pro DB, snímky a příznak poškození, `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace`, ATS a `plutil` v CI, kontrola entitlements v `check-bundle-id.sh`, `chranenaDataDostupna` (sonda dostupnosti), S8, hodiny iOS (`CLOCK_MONOTONIC_RAW`, příznak `false` do pilotu; odchylka `52` Q15), ověření `PRIVACY.md` na iPhonu | **[iOS release]**, kontrakt kap. 3.7 [OP-16, BZ-16] |
| UI: „evidence neběží“, odložení DB obsluhou (`ChybaIo(cekaPriznak)`, `PoskozeniNepotvrzeno(true)`, `SchemaNeodpovida`), oprava trezoru a potvrzení 2a potvrzením obsluhou (PIN, je-li zapnutý), D8, nápověda k hodinám, žádost o `POST_NOTIFICATIONS`, ukazatel R7, texty o force-stop a baterii, banner po vynuceném ukončení | **[fáze 4]** – rozhodne autor [P7-13] |
| H10, export, doslání z odložené DB (O14) | **[fáze 4]** |
| zkušební provoz (PG/`PLNY` v druhém procesu release, bez odesílače) | hotovo, `45` kap. 3.1–3.2 (původní scope vývojářského režimu zrušen) |

### 0.4 Výchozí stav (`c3296e2`)

| Položka | Stav |
|---|---|
| `allowBackup="false"` | hotovo |
| `dataExtractionRules`, `networkSecurityConfig` | chybí |
| direct boot, `sharedUserId`, `android:process` | nic nedeklarováno, CI nehlídá |
| sloučený manifest už dnes | `androidx.profileinstaller.ProfileInstallReceiver` (exportovaný, `DUMP`), `<appId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx.core), `InitializationProvider` [OP-12] |
| DB a logy | `noBackupFilesDir/pokladna`, `…/logs` – mimo zálohu i D2D vždy |
| `shared` a `PokladnaCore` | `shared` DB **neotevírá**; `OtevreniParametry(` smí jen `di/ModulyProstredi.kt` (P3) |
| `Hodiny` | `monotonicVcetneSpanku` (výchozí `false`) a KDoc testu spánku (≥ 5 min, ±1 s) už v `Platforma.kt` [OP-10] |
| `ZarizeniTrezor` KDoc | `casFs` ≤ 300 s, jen první zaslání – už upraveno #68 [OP-10] |
| `PokladnaCore.cas`, `prepocitejCas()` | hotovo (#68) |
| `StavCasu.monoNespolehlive` | **chybí** (příznak je v `ZaverCasu`/`SnimekPameti`) |
| `PrepocetStavu.upozorneni` | `hraniceUpozorneni` začíná `null` → v každém novém procesu `naplanujUpozorneni` se stejnou hranicí; při 0 čekajících a odložených DB nic nenaplánuje |
| `FrontaEet.jednaDavka` | větev `Limit` nevolá `naplanuj` [OP-2] |
| Z12/Z12b | zápis/přejmenování souborů jen ve 2 povolených souborech (+ `deleteEntry` v `AndroidKlice.kt`) |
| `lifecycle-process` | už tranzitivně (emoji2), v `verification-metadata.xml` [OP-13] |
| WorkManager | není |

### 0.5 Závislosti mezi PR

| PR | Závisí na | Poznámka |
|---|---|---|
| 7c | – | hned |
| 7a | – | #68 je v `main` |
| 7b | 7a, PR schématu z `35` (nové tabulky `predvolba`, `vydana_uctenka`, `uzaverka`) | 7a i 7b mění `tools/ci/kontrola-sql.pl` a jeho samotest (Z12 × Z13) a `PokladnaCore.kt` → nikdy souběžně [D7]; otisk se generuje z finálního schématu po `35` |
| 7d1 | 7a | DI potřebuje `zarizeniTrezor`, `systemoveHodiny`; přebírá smlouvu kap. 8a (případně už vytvořenou sessionou UI) |
| 7d2 | 7d1, 7c (manifest), 7b (mapování `SchemaNeodpovida` v notifikaci) | – |

**Brána `22` kap. 15 „žádná produkční DB na zařízení před PR 7“ padá až po merge 7a, 7c i 7d2** [OP-16].

---

## 1. Rozdělení na PR [P7-1]

| PR | Větev | Obsah | Odhad |
|---|---|---|---|
| **7c** | `feat/android-ochrana-dat` | XML pravidla, NSC, manifest, `tools/ci/kontrola-manifestu.sh` (+ `--samotest`, `--aab`), CI job, `tools/android/test-zaloha-{cloud,d2d}.sh` | S, ~400 ř. |
| **7a** | `feat/core-platforma-android` | kap. 3, 4 | M, ~1 000 ř. |
| **7b** | `feat/core-otisk-schematu` | kap. 5 | M, ~700 ř. |
| **7d1** | `feat/shared-pozadi-spolecne` | kap. 7.1–7.3, 8 (commonMain, iOS náhrady) | M, ~900 ř. |
| **7d2** | `feat/shared-pozadi` | kap. 7.4–7.9 (Android) | L, ~1 300 ř. |

**Pořadí:** 7c (hned) → 7a → 7b (po 7a a po merge PR schématu z `35`) → 7d1 → 7d2; 7d1 smí běžet souběžně se 7b (jiné moduly, jiné soubory).

**Agenti (`15`):**

| PR | koder | tester | oponent | bezpecak | kontrolor-eet |
|---|---|---|---|---|---|
| 7c | sonnet | sonnet | ano | **povinný** (data, síť, CI) | ne – bez vlivu na EET |
| 7a | sonnet | **opus** (klíče, číselná řada; kontrakt [MERGE]) | ano | **povinný** | ano (stav řady, `casFs`) |
| 7b | **sonnet** (`15`: opus jen `eet` a `.sq/.sqm`; 7b nemění `.sq`) [OP-17] | **opus** (otevření DB) | ano | **povinný** (bz 5) | **krátké review** (neshoda zastaví evidenci – lhůta 48 h) |
| 7d1 | sonnet | **opus** (oddělení prostředí, spouštěče) | ano | ano | **povinný** (spouštěče, START) |
| 7d2 | sonnet | **opus** | ano | **povinný** (síť, oprávnění, komponenty, závislosti) | **povinný** (48 h / R7, SIT, odložené DB) |

**Rozhodnuto autorem 15. 12. 2026:** 7b koder sonnet, tester opus; opus pro kodera jen tehdy, kdyby se měnil trigger nebo DDL (to platí i pro Q6 A ve 7a, kap. 3.10).

---

## 2. Moduly a umístění [P7-7]

| Soubor | Modul, sada | Obsah |
|---|---|---|
| `core/…/platform/Platforma.kt` | `core/commonMain` | kódy `KOD_TREZOR_*`, `odlozVadnyStav`, KDoc (kap. 3.9) |
| `core/…/platform/SystemoveHodiny.kt` | `core/commonMain` + `expect` | kap. 4 |
| `core/…/platform/AndroidZarizeniTrezor.kt`, `SouborTrezoru.android.kt` | `core/androidMain` | trezor; jediné soubory s výjimkou Z12/Z12b |
| `core/…/platform/NepodporovanyTrezor.kt` | `core/iosMain` | do [iOS release] |
| `core/…/db/OtiskSchematu.kt`, `OtiskSchematuData.kt` | `core/commonMain` | 7b |
| `core/src/androidDeviceTest/…` | `core` | kontrakt, doplňky, hodiny (testovací balíček `cz.ok3nko.pokladna.core.test`) |
| `shared/…/di/ModulyProstredi.kt` | `shared/commonMain` | jediné `OtevreniParametry(`, `ktorEetOdesilacFactory(` (P3) |
| `shared/…/pozadi/{RelaceDb,PlanovacOdesilaniImpl,PlanovacPopredi,StavPopredi,PlanovacPozadi}.kt` | `shared/commonMain` | 7d1 |
| `shared/…/pozadi/*.android.kt` | `shared/androidMain` | 7d2 |
| `shared/…/pozadi/*.ios.kt` | `shared/iosMain` | no-op pozadí, konstanta „PRODUKCE neotevírat“ |
| `shared/src/androidDeviceTest/…` | `shared` (nové, `withDeviceTestBuilder { sourceSetTreeName = "test" }`) | testy 7d2 na zařízení [OP-4] |
| `androidApp/…/PokladnaApplication.kt`, `AndroidManifest.xml` | `androidApp` | `Configuration.Provider`, kontrola procesu, manifest |

Trezor a hodiny v `core` [P7-7 A, D]: kontrakt je `internal` v `core/commonTest` a běží přes `:core:connectedAndroidDeviceTest`; bez Compose a Koinu; výjimka Z12 vedle `UpravySouboruFile`; precedens `ulozisteDb(context)`. WorkManager, síť, životní cyklus a DI v `shared` (Koin jen v `shared`).

**Testy na zařízení jen v knihovnách** [OP-4]: `:core:` a `:shared:connectedAndroidDeviceTest` mají vlastní testovací balíček (`….core.test`, `….shared.test`), výchozí `Application` a přístup k `internal`. `androidApp` instrumentované testy **nemá**: `connectedDebugAndroidTest` by po běhu odinstaloval `cz.ok3nko.pokladna.debug` (autorovi by zmizela PG DB i klíč `.p12`) a `PokladnaApplication` by spustila Koin a WorkManager. V testovacím balíčku `shared` vyhodnotí pojistka `Zablokovano` (P4) – testy si sestaví vlastní graf.

---

## 3. Trezor Android (`ZarizeniTrezor`, PR 7a)

### 3.1 Rozhraní (aditivně k `Platforma.kt`)

```kotlin
// core/commonMain platform/Platforma.kt – kódy Trezor.Nedostupny z platformy (záporné, mimo kódy SQLite a KeyStore)
const val KOD_TREZOR_IO: Int = -1001              // IOException při čtení/zápisu souboru
const val KOD_TREZOR_VADNY: Int = -1002           // soubor čitelný, ale formát/součet/položka neplatné
const val KOD_KEYSTORE_PRECHODNY: Int = -1003     // android.security.KeyStoreException.isTransientFailure (API 33+)
const val KOD_KEYSTORE: Int = -1004               // ostatní chyby KeyStore (API 31–32 vždy)
const val KOD_TREZOR_NEPODPOROVAN: Int = -1005    // iOS náhrada do iOS release

interface ZarizeniTrezor {
    /* …beze změny… */
    /** [P7-6]: pod zámkem znovu přečte, a jen je-li soubor stále vadný, ho přejmenuje (nikdy nemaže); jinak `false`. */
    fun odlozVadnyStav(prostredi: EetEnvironment): Boolean = false
    /** [O-8a-2]: `true` jen trvalý trezor zařízení (AndroidZarizeniTrezor, budoucí IosZarizeniTrezor). */
    val produkcni: Boolean get() = false
}
// PokladnaCore.otevri / OtevreniDb krok 0: prostredi == PRODUKCE && !trezor.produkcni
//   → NeocekavanaChyba("NeprodukcniTrezor") bez I/O (obal BezpecnyTrezor: výjimka čtení = false)

// core/androidMain
fun zarizeniTrezor(context: Context): ZarizeniTrezor   // jedna instance na proces; adresář odvozuje core
internal class AndroidZarizeniTrezor(
    private val adresar: File,                         // context.noBackupFilesDir/trezor
    private val klice: KlicoveUloziste,                // existujeAlias (eet, PR 4b)
    private val keyStore: () -> KeyStore,              // "AndroidKeyStore".load(null)
    private val ted: () -> Long = ::epochSecondsNow,   // jen čas v názvu odloženého souboru
) : ZarizeniTrezor {
    override val podporujeStavRady = true
    override val prechodneKody = setOf(KOD_KEYSTORE_PRECHODNY)
    override val produkcni = true
}
```

**Typová pojistka „žádná náhrada trezoru v PRODUKCI“** [O-8a-2]: vlastnost `produkcni` (výchozí `false`) mají `true` jen skutečné trezory; `FakeTrezor`, `NepodporovanyTrezor`, vývojové náhrady (kap. 8a) `false`. `core` při otevření PRODUKCE trezor bez příznaku odmítne (`NeocekavanaChyba("NeprodukcniTrezor")`, bez I/O, před krokem 1a) – i paměťová náhrada s `podporujeStavRady = true` tak PRODUKCI neotevře. Testy: `ZarizeniTrezorKontrakt` doplní kontrolu `produkcni` podle druhu (Android `true`), `OtevreniNeprodukcniTrezorTest` (PRODUKCE + fake → odmítnuto, žádný soubor nevznikne; PG + fake → projde). Stávající testy PRODUKCE s `FakeTrezor` dostanou `FakeTrezor(produkcni = true)`.

`prechodneKody` jsou vlastní stabilní kódy; přechodnost určí `isTransientFailure` v okamžiku chyby, číselný kód KeyStore jde jen do logu. API 31–32 → `KOD_KEYSTORE` (fail-closed, jako `31` kap. 4.2).

### 3.2 Značka instalace (AndroidKeyStore)

- Alias `eet-instalace-{produkce|playground}-{uuid}`; klíč **HMAC-SHA256 `PURPOSE_SIGN`**, **bez autentizace a bez StrongBoxu** (`24` kap. 2.2, `31` kap. 4.2). Klíč se nepoužívá, nese jen alias. **[ODCHYLKA] k potvrzení autorem (7a, 16. 12. 2026):** návrh předepisoval AES-256 `PURPOSE_ENCRYPT`, ale CI kontrola klíčů K1 (`tools/ci/kontrola-klice.sh`, `31` kap. 8.6) v produkčním kódu zakazuje jiný účel než podpis i volání `setUserAuthenticationRequired`. Bezpecak: HMAC je pro značku rovnocenný (mazání s daty aplikace, nepřenositelnost, žádná používaná schopnost) a lepší než výjimka v K1. Rozpoznání značky závisí jen na aliasu, ne na typu klíče.
- `znackaInstalace`: jen aliasy přesně odpovídající `^eet-instalace-(produkce|playground)-[0-9a-f-]{36}$` pro dané prostředí; 0 → `Chybi`; 1 → `Nalezeno`; více → nejnovější podle `getCreationDate`, při shodě či chybějícím datu `Chybi`.
- `ulozZnackuInstalace`: neplatné UUID → `false`; nejdřív založit nový alias, pak smazat ostatní aliasy **téhož prostředí, které projdou regexem výše** – `deleteEntry` se nikdy nezavolá na `eet-prod-*`/`eet-pg-*` ani jiný tvar [BZ-6]. Selhání mazání → `true` + log W.
- `existujeAlias(alias, instalace)`: tvar podle `AliasKlice` (jinak `Nalezeno(false)`), `KlicoveUloziste.existuje(prostredi z prefixu, alias, null)` → `containsAlias`.
- Výjimky KeyStore → `Nedostupny(-1003 | -1004)`, log jen `simpleName` + číselný kód.

### 3.3 Stav řady a čas FS (soubor) [P7-5]

**Umístění:** `noBackupFilesDir/trezor/stav-{produkce|playground}.v1` (mimo adresář DB). Android ho vylučuje ze zálohy i D2D vždy.

**Formát** (ASCII, `\n`, nejvýš 16 KiB):

```
POKLADNA-TREZOR 1
prostredi=PRODUKCE
r=<rok>;<z>;<posledni>;<poradi>        ← 0–27 řádků; poradi = pořadí prvního zápisu
c=<casFs s>                             ← 0–1 řádek
sha256=<hex SHA-256 všech předchozích bajtů>
```

- **Čtení:** soubor chybí → stavy `Nalezeno(∅)`, `casFs` `Chybi`. Hlavička, prostředí, součet, rozsahy, duplicita `(rok, Z)`, > 27 položek, > 16 KiB → `Nedostupny(KOD_TREZOR_VADNY)`. `IOException` → `Nedostupny(KOD_TREZOR_IO)`.
- **Zápis:** read-modify-write pod zámkem **jednoho objektu na kanonickou cestu** (statická mapa cesta → zámek, ne `synchronized(File)`) [BZ-7]. Nečitelné/vadné → `false`, nic se nepřepíše. Jinak `.tmp` → `FileOutputStream` + `fd.sync()` → `rename` → `fsync` adresáře (vzor `UpravySouboruFile`). Pravidla smlouvy beze změny (nikdy nesnížit, vyklízení podle roku, `casFs` monotónní maximum, 2026–2099).
- Pozůstatek `.tmp` se ignoruje a přepíše dalším zápisem.
- **Integrita:** SHA-256 chrání proti poškození, ne proti útočníkovi (kap. 10, H-T1).
- **Čtení (implementace 7a):** soubor se čte přes `Files.readAttributes(NOFOLLOW_LINKS)`; jako „chybí“ platí jen `NoSuchFileException`, symlink nebo neregulární soubor → `Nedostupny(KOD_TREZOR_IO)`. Bez `readNBytes` (API 33+; min. 31). Hex součtu bez `Locale`. Čas FS: mez na `Long` `1 767 222 000 ≤ c < 4 102 441 200` (SEČ 2026–2099) při čtení **i zápisu** (bez přetečení roku při převodu).
- **Výjimka Z12/Z12b** vázaná na přesnou cestu a přesný tvar volání: `ks.deleteEntry(a)` v `AndroidZarizeniTrezor.kt`; `tmp.renameTo(soubor)`, `soubor.renameTo(cil)` a `java.io.FileOutputStream(tmp)` v `SouborTrezoru.android.kt`; samotest hotov. Že `a` prošlo regexem značky (kap. 3.2), hlídá kód a test `ulozZnackuSmazeJenStareZnackyTehozProstredi` – skript tok dat nevidí.
- **Varianta pro autora** (bezpecak, P7-5 B): soubor založit už se zápisem značky; „soubor chybí ∧ značka existuje“ → `Nedostupny(KOD_TREZOR_CHYBI)` (smazání souboru se projeví K5). Přidává falešný poplach po pádu mezi zápisem značky a souboru.

### 3.4 Vadný soubor a cesta opravy [P7-6]

```kotlin
// core/commonMain PokladnaCore (veřejné, jen PRODUKCE; v release dosažitelné až z UI fáze 4 po potvrzení obsluhou – PIN, je-li zapnutý)
suspend fun opravTrezor(): OpravaTrezoru
sealed interface OpravaTrezoru { data object Ok; data object NeniCo; data class Selhalo(val kod: Int) }
```

1. Pod zámkem trezoru **znovu přečíst** stav (ne „poslední čtení v běhu“) [OP-14b]; není `KOD_TREZOR_VADNY` → `NeniCo`.
2. `trezor.odlozVadnyStav(PRODUKCE)`: pod týmž zámkem znovu ověří `KOD_TREZOR_VADNY` těsně před `rename` na `stav-produkce.v1.vadny-<epoch s>`; cíl existuje → přípona `-1`, `-2`…, jinak `false` [BZ-7]. Nikdy mazání.
3. Audit **s výsledkem** `TREZOR_NEDOSTUPNY("op=OPRAVA;kod=-1002;vysledek=OK|SELHALO")` (nový člen `OperaceTrezoru.OPRAVA`; do K5 se nepočítá) – zapíše se i při selhání [OP-14c].
4. `StavRadyTrezor` zapomene načtení; další prodej načte prázdný stav a nové přidělení ho zapíše. Z DB se stav nedoplňuje (vrácená kopie DB by se legitimizovala).
5. UI [fáze 4]. **Žádné tlačítko v debug diagnostice** – debug je jen PG, stav řady jen PRODUKCE [OP-14a]; testuje se testy (kap. 11).

**Rozhodnutí autora (A, 15. 12. 2026) a implementace 7a:**

- Po úspěšné opravě se do nového souboru zapíšou **maxima z paměti běhu** = max(hodnoty načtené z trezoru v tomto běhu, hodnoty přidělené v tomto běhu); nikdy z DB (vrácená kopie DB by se legitimizovala).
- Oprava běží `NonCancellable` v `brana.operace`; zavřená DB → `Selhalo` bez přejmenování. Zavření driveru počká na běžící operaci.
- **Jedna zápisová operace:** přejmenování (`odlozVadnyStav`) a audit `op=OPRAVA;…;vysledek=` běží v jedné `zapis.zapis`; brána se ověří těsně před přejmenováním.
- **Limity:** zámky a opětovné čtení mají společný termín `limitCteni` (3 s < `LIMIT_CEKANI` 5 s); překročení → `Selhalo(KOD_CASOVY_LIMIT)`. Výjimka trezoru při opětovném čtení → `Selhalo` (dříve `NeniCo`). Samotné přejmenování je bez limitu.
- **Selže-li INSERT/COMMIT po přejmenování:** `log.e` „odloženo bez auditu“, best-effort audit samostatnou operací, stav načtení se zapomene (jako po `Ok`) a vrací se `Selhalo`. Zbytkové riziko: odložený soubor bez auditu jen při chybě DB; stopou je soubor `.vadny-*` a log.
- `cteniSelhalo` (Q6 A) oprava nenuluje; vynuluje ho až úspěšné čtení.
- **Přepočet kroku 7 po `Ok`** (`opakujKrok7`) běží asynchronně ve scope core uvnitř `brana.operace`, se snímkem kroku 7 z doby před opravou. Příznaky čtení zahodí jen u snímku s `KOD_TREZOR_VADNY` a ponechá `uplny` (K5 jiného původu, např. čtení značky z KeyStore, opravu přežije). `Ok` ≠ přepočet hotov. `brana.operace` obaluje každé `opakujKrok7`, i cestu přes registr. Známé omezení: přepočet čte trezor (KeyStore) na zápisovém dispečeru bez limitu, stejně jako přepočet při návratu instance z registru.
- **KDoc `odlozVadnyStav`:** běží v zápisové transakci na jediném zápisovém vlákně, proto musí být rychlá, bez Keychain/KeyStore a bez čekání (požadavek i pro iOS). **iOS (PR A `52`) ho porušuje:** Keychain se volá v zápisové transakci DB (odchylka Q4).

Do opravy prodej běží, K5 ho zastaví po > 72 h, trvalé `TrezorNedostupny`.

### 3.5 Chování v životním cyklu

| Situace | DB | Soubor trezoru | Značka (AKS) | Klíč certifikátu | Krok 7 (`24` kap. 4) |
|---|---|---|---|---|---|
| aktualizace | zůstává | zůstává | zůstává | zůstává | ř. 6 |
| vymazání dat / odinstalace | pryč | pryč | pryč (bezpecak ověřil; R-12) | pryč | ř. 7 → onboarding |
| archivace (Android 15, `pm archive`) | zůstává | zůstává | zůstává (ověří R-14) | zůstává | ř. 6 po obnovení |
| cloud obnova, D2D | nepřenese se | nepřenese se | nepřenositelná | nepřenositelný | nová instalace |
| kopie `/data` rootem (klon) | přenese | přenese | ne | ne | ř. 10 → nové Z |
| ztráta KeyStore na témže telefonu | zůstává | zůstává | pryč | pryč | ř. 10 (K1 A) |
| poškození DB | odložena | zůstává (účel K6) | zůstává | zůstává | ř. 3 `NOVA_DB` |
| vadný soubor trezoru | – | `Nedostupny(-1002)` | – | – | prodej běží, K5, oprava |

### 3.6 StrongBox, autentizace

Ne (`24`, `31`). Test informativně vypíše `KeyInfo.securityLevel`.

### 3.7 iOS náhrada a kontrakt pro [iOS release] [P7-12]

```kotlin
// core/iosMain – do fáze „iOS release“
internal object NepodporovanyTrezor : ZarizeniTrezor {
    override val podporujeStavRady = false                                        // PRODUKCE: prodej TREZOR_BEZ_PODPORY
    override fun znackaInstalace(p) = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)  // ≠ −25308 → otevření pokračuje
    override fun ulozZnackuInstalace(p, uuid) = false                             // PG: ignoruje se (`24` kap. 9)
    override fun stavyRady(p) = Trezor.Nalezeno(emptyList())
    override fun ulozStavRady(p, s) = false
    override fun casFs(p) = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)
    override fun ulozCasFs(p, c) = false
    override fun existujeAlias(a, i) = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)
}
// shared: expect val PRODUKCE_POVOLENA_NA_PLATFORME: Boolean   // Android true, iOS false do [iOS release] [BZ-16]
```

- Paměťový trezor (splnil by kontrakt) se nepoužije – umožnil by produkci bez perzistence.
- **Kontrakt [iOS release]:** `IosZarizeniTrezor` podle `24` kap. 2.2 (Keychain `AfterFirstUnlockThisDeviceOnly`, `Synchronizable=false`, bez access group, `kSecAttrService` podle prostředí, K2 A), kontrakt v `core/iosTest` + na iPhonu [MERGE], `prechodneKody ⊇ {−25308}`, `odlozVadnyStav`, `produkcni = true`; přepnutí `PRODUKCE_POVOLENA_NA_PLATFORME` = změna k posouzení bezpecakem (zapsat do `12` a `SECURITY.md` kontrolního seznamu).

### 3.8 Logování trezoru

Žádná metoda nehází; log: operace, náš kód, číselný kód KeyStore. Nikdy alias, UUID, cesta, zpráva výjimky.

### 3.9 KDoc `Platforma.kt`

`casFs`/`ulozCasFs` (≤ 300 s) a test spánku už odpovídají (#68). Doplnit: Android úložiště (alias v AKS, soubor `noBackupFilesDir/trezor`, bez StrongBoxu, zámek na cestu); `prechodneKody` Android `{KOD_KEYSTORE_PRECHODNY}`, iOS [iOS release]; kódy `KOD_TREZOR_*`; `odlozVadnyStav`; „implementuje `core` (Android/iOS), `shared` předá instanci“ (místo „implementuje `shared`“). `Fronta.kt` KDoc `naplanuj`: „spustit `zpracuj(PLAN)`“ → „spouštěč určí platforma (`PLAN`, v popředí `POPREDI`)“ [EET-7].

### 3.10 Q7 při nečitelném trezoru (P7-15, podle rozhodnutí Q6)

Při Q6 A: `ProdejService.zaplacenoQr` při trvajícím `RESTART_RADY` (cesta Q7, `hodinyBezAuditu`) s nenačteným časem FS (`StavRadyTrezor.casFs == null` po neúspěšném čtení) zapíše do detailu záznamu stisku a do auditu příznak `hodiny=NEUPLNE` [D6]. Patří do **7a** (skutečný trezor, `core/prodej`).

**Upřesnění autora k Q6 A (implementace 7a):** detail stisku `QR_PO_RESTARTU("zaplaceno;porad=<P>")` zůstává beze změny (trigger `qr_po_restartu` jiný tvar nepřijme). Ve **stejné transakci hned za ním** se zapíše `NEVEROHODNY_CAS("qr;porad=<P>;hodiny=NEUPLNE")`. Podmínka = čtení trezoru v tomto běhu **selhalo** (chyba, výjimka, časový limit), ne „čas FS nikdy nezapsán“. Platí pro obě cesty stisku (Q7 i T2a/Q3 A). Zápis jen v `AuditProdeje.kt` (Z17), bez změny DDL. Testy v `QrPoRestartuTest`. Koder ověří, že triggery `qr_po_restartu`, vazba stisku a kontrola Z17 přijmou rozšířený detail **bez změny DDL**; vyžádá-li si změnu triggeru, jde o změnu schématu (koder opus, nový otisk – musí být hotová před 7b). Při Q6 B: `zaplacenoQr` vrátí `NeverohodnyCas` bez tokenu (blokace); při Q6 C beze změny.

---

## 4. Hodiny (PR 7a)

### 4.1 Implementace

```kotlin
// core/commonMain platform/SystemoveHodiny.kt
class SystemoveHodiny internal constructor(
    private val mono: () -> Long,
    override val monotonicVcetneSpanku: Boolean,
) : Hodiny {
    override fun ted(): Long = epochSecondsNow()        // = dat_odesl (`28` DOH-8)
    override fun monotonicMs(): Long = mono()
}
expect fun systemoveHodiny(): Hodiny
// androidMain: SystemoveHodiny(SystemClock::elapsedRealtime, SPANEK_OVEREN_ANDROID)
// iosMain:     SystemoveHodiny({ clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW) / 1_000_000 }, false)   // [iOS release], `52` Q15
// jvmMain:     SystemoveHodiny({ System.nanoTime() / 1_000_000 }, false)                             // jen testy
```

`SPANEK_OVEREN_ANDROID` (`private const val`, `androidMain`) **zůstává v PR 7 `false`** [P7-10, Q5 B]: do pilotu odchylka hodin od FS jen varuje, 2a ani automatické splnění pravidel 3 a 5 (O-C8) neblokují (`29` kap. 2.3, 4.1 – chová se jako C). Přepnutí na `true` je samostatná malá změna **po pilotu** (Dopad `12`), opřená o výsledek testu kap. 4.2. Backoff a limit dávky používají `elapsedRealtime` hned (spánek počítá vždy; příznak hlídá jen extrapolaci kotvy).

### 4.2 Kontraktní test spánku a driftu

Kritérium = KDoc `Platforma.kt` a `29` kap. 11: **telefon prokazatelně spal ≥ 5 min a |Δmono − Δreal| ≤ 1 s** [EET-8].

| Test | Kde | Co | Podmínka |
|---|---|---|---|
| `SystemoveHodinyAndroidTest` | `:core:connectedAndroidDeviceTest`, Motorola (Android 15, API 35) + emulátor API 31 | 10 000 čtení neklesá; `elapsedRealtime ≥ uptimeMillis`; drift proti `currentTimeMillis` za 30 s ≤ 20 ms | [MERGE 7a] |
| `SpanekHodinTest` (opt-in, dvoufázový) | Motorola | fáze 1 (`spanek=zacatek`) vypíše `(wall ms, elapsedRealtime, uptimeMillis)` do výstupu instrumentace; obsluha odpojí USB, zamkne, ≥ 30 min; fáze 2 dostane hodnoty argumentem `-Pandroid.testInstrumentationRunnerArguments.spanek_zacatek=<wall>,<elapsed>,<uptime>` a ověří `Δelapsed − Δuptime ≥ 5 min` a `|Δelapsed − Δwall| ≤ 1 000 ms` | provede se v 7a, výsledek do `09`; příznak se **nemění** (podklad pro změnu po pilotu, Q5 B) |

Hodnoty jdou argumentem, protože `connectedAndroidDeviceTest` testovací balíček po běhu odinstaluje [OP-5]. Změna času během testu (AUTO_TIME) → „neprůkazné“, ne „prošlo“.

**Implementace 7a:** argument fáze 2 má 4 hodnoty `spanek_zacatek=<wall>,<elapsed>,<uptime>,<auto>` (`auto` = AUTO_TIME při začátku). Spánek < 5 min, nebo odchylka > 1 s při zapnutém AUTO_TIME = **neprůkazné** (přeskočeno); odchylka > 1 s bez AUTO_TIME = selhání. Emulátor spánek nesimuluje.

**Vyhodnocení (po opravě):** při vypnutém AUTO_TIME se spánek měří `Δwall − Δuptime`, při zapnutém `Δelapsed − Δuptime`. Restart mezi fázemi (záporné/nekonzistentní Δ) → NEPRŮKAZNÉ. Při zapnutém AUTO_TIME a spánku podle wall ≥ 5 min, ale `Δelapsed − Δuptime` < 5 min, vypíše „elapsedRealtime spánek nepočítá?“ (NEPRŮKAZNÉ). Výstup PROŠLO/SELHALO/NEPRŮKAZNÉ jde do instrumentace i logcatu (tag `SpanekHodin`).

### 4.3 `StavCasu.monoNespolehlive`

Aditivní pole ve `StavCasu` z `SnimekPameti`, test v `StavCasuFlowTest`. UI [fáze 4].

### 4.4 `prepocitejCas()` (7d2)

- Přijímač na `applicationContext` jen ve stavu `Povoleno`, po celý život procesu: `ContextCompat.registerReceiver(app, r, IntentFilter(ACTION_TIME_CHANGED, ACTION_TIMEZONE_CHANGED, ACTION_DATE_CHANGED), RECEIVER_NOT_EXPORTED)`; `onReceive` nečte extras.
- `onReceive` → `prepocitejCas()` u otevřených `PokladnaCore` a přeplánování upozornění R7 z uloženého `cas` (zpoždění se počítá z reálného času) [EET-5]. Totéž při návratu do popředí.
- Chráněné systémové broadcasty se `NOT_EXPORTED` doručí (bezpecak ověřil); kdyby ne, zpozdí se jen `StavCasu` pro UI.

### 4.5 Kam patří požadavky z `29` kap. 11

| Požadavek | Kam |
|---|---|
| `Hodiny` Android (příznak `false`), test spánku pro záznam | 7a |
| zapnutí `monotonicVcetneSpanku` (2a a O-C8 začnou blokovat) | **po pilotu** (Q5 B), samostatná malá změna |
| `monoNespolehlive` | 7a |
| `prepocitejCas()` (přijímač, popředí) | 7d2 (popředí 7d1) |
| potvrzení 2a a pravidla 3 obsluhou (dialog; PIN, je-li zapnutý – ve výchozím stavu vypnutý), D8, nápověda, `AUTO_TIME` | [fáze 4] – P7-13 |
| H10 | [fáze 4] |
| iOS hodiny s příznakem, notifikace změny času | [iOS release] |

---

## 5. Otisk `sqlite_master` (PR 7b)

### 5.1 Účel

Doplňuje vyměnitelné triggery O11: zachytí trvale odebraný, zeslabený nebo přidaný objekt a chybu migrace. Neochrání před rootem, který objekt vrátí ve stejném znění (H-S1).

**Rozsah:** **všechny** objekty schématu (`table`, `index`, `trigger`, `view`) platné v okamžiku implementace 7b – tedy i tabulky z PR schématu `35` (`predvolba`, `vydana_uctenka`, `uzaverka`) a jejich triggery a indexy. Nic se nevyjímá podle tabulky; vynechány jsou jen `sqlite_stat1–4` a `android_metadata`; `sqlite_sequence` a autoindexy jsou v otisku (viz 5.6). Proto 7b až po merge PR z `35` (kap. 0.5).

### 5.2 Algoritmus

```kotlin
// core/commonMain db/OtiskSchematu.kt
internal object OtiskSchematu {
    /** sqlite_master bez `sqlite_stat1–4` a `android_metadata` (jiný objekt s prefixem `sqlite_` = neshoda, 5.6); klíč "typ:název:tabulka", hodnota SHA-256 (eet Sha256) hex
     *  ze SYROVÉHO sql (jen \r\n → \n) [BZ-10]. Čte v transakci na primárním spojení [D]. */
    fun spocti(d: SqlDriver): Map<String, String>
    /** null = shoda s OTISKY[verze]; výjimka → mapování podle sqliteKod (MapovaniVyjimek), nikdy t.message. */
    fun over(d: SqlDriver, verze: Long): Neshoda?
}
internal class Neshoda(val chybi: List<String>, val navic: List<String>, val zmenene: List<String>) {
    val pocet: Int get() = chybi.size + navic.size + zmenene.size
}
// db/OtiskSchematuData.kt
internal val OTISKY: Map<Long, Map<String, Set<String>>>   // verze → objekt → povolené otisky (po vydání jen přibývají)
```

- **Shoda** ⇔ množina klíčů je rovna povolené ∧ otisk každého objektu ∈ jeho povolené množině [OP-8c]. Objekt navíc = neshoda.
- **Syrový text** místo normalizace bílých znaků: normalizace by šla obejít změnou uvnitř komentářů a řetězců; `SchemaSnimekTest` (S2) už hlídá, že DDL neobsahuje `--` ani `/*` [BZ-10].
- `ALTER TABLE … ADD COLUMN` v budoucí migraci → více povolených variant na objekt [P7-9 D].

### 5.3 Místo v otevření (`OtevreniDb`)

1. **Před migrací** (v háku správy schématu, jen když `user_version < aktuální` a `OTISKY[user_version]` existuje, tj. zmrazená vydaná verze): neshoda → stejná reakce jako níže, migrace neproběhne [BZ-10].
2. **Krok 6c** po `sprava.overIdentitu(d)`, před `quick_check` a **před jakýmkoli zápisem** v `poOtevreni` (`KONTROLA_PO_MIGRACI`, `POSKOZENI_NEPOTVRZENO`, krok 7, T8, fronta). I u právě založené DB. U instance z registru se neopakuje [D].

```kotlin
OtiskSchematu.over(d, PokladnaDb.Schema.version)?.let { n ->
    log?.w { "Otevření DB $prostredi: schéma neodpovídá (chybí ${n.chybi.size}, navíc ${n.navic.size}, " +
             "změněno ${n.zmenene.size}): ${(n.chybi + n.navic + n.zmenene).take(10).map(::sanitujNazev)}" }
    // sanitujNazev: [A-Za-z0-9_:] max 64 znaků, jinak "<jiný>" [BZ-9]
    if (!KontrolaIntegrity.quickCheckOk(d)) { zavirac.zavri(); return odloz(DuvodPoskozeni.KONTROLA, null) } // [OP-7]
    if (prostredi == PLAYGROUND) { zavirac.zavri(); return odloz(DuvodPoskozeni.SCHEMA, null) }          // [D] vývoj v1
    odkladani.zapisNeshoduSchematu(ted, n.pocet)          // záznam mimo DB (UpravySouboruDb, atomicky) [OP-7]
    zavirac.zavri()
    return OtevreniVysledek.SchemaNeodpovida(verze = PokladnaDb.Schema.version, rozdilu = n.pocet)
}
```

```kotlin
// core/commonMain Otevreni.kt (aditivně)
/** Objekty schématu neodpovídají otisku (pozměněná DB nebo chyba aplikace); quick_check prošel. Nic se nezapsalo
 *  ani nepřesunulo; trvalý záznam neshody je mimo DB. */
data class SchemaNeodpovida(val verze: Long, val rozdilu: Int) : OtevreniVysledek
```

- **`quick_check` při neshodě** [OP-7]: poškozená stránka `sqlite_master` by jinak skončila trvalým `SchemaNeodpovida` bez cesty ven → selže-li, jde DB cestou poškození (odložení, `Poskozena`).
- **PLAYGROUND** [D]: dokud v1 není zmrazená, každá změna DDL v1 skončí na vývojových zařízeních neshodou → v PG cesta poškození (odložení, nová DB; PG nemá ostrá data). V PRODUKCI vždy `SchemaNeodpovida`. Zapsat do `11`.
- **Záznam neshody mimo DB** `pokladna-<p>.neshoda-schematu` (čas, počet; bez SQL a názvů) přes `UpravySouboruDb` (stávající výjimka Z12) – trvalá stopa i bez zápisu do DB. Po nápravě (aktualizace, odložení obsluhou) se při dalším úspěšném otevření zapíše audit do DB a záznam se smaže (viz 5.6; tvar auditu určil 7b, přednostně existující typ bez změny DDL). „Nic do DB“ znamená: DB beze změny, vedle vznikne právě tento jeden soubor.
- **Záznam jako vlastní typ souboru** [BZ-19]: nový podtyp `NazevSouboru.NeshodaSchematu` (projde kontrolou tvaru v `ParametryDb.kt`, Z13). Test: výpis odložených a snímků (krok 7, `nactiVolbuZ`, úklid, `odlozeneZVypisu`, `PredkontrolaDb`) ho nevezme za DB ani za neznámý soubor. Obsah se čte jako nedůvěryhodný (limit 256 B, čte se 257 B, parsování bez výjimek; viz 5.6). Existence záznamu **nikdy** neotevře DB ani nepřeskočí kontrolu otisku – řídí jen audit po nápravě.
- Notifikace „evidence neběží“ nezávislá na otevřené DB: 7d2 (kap. 7.8).

### 5.4 Konstanta a vztah k migracím

- `OtiskSchematuTest` (`commonTest`: JVM, iOS, Android API 31 a 35): otisk čerstvé DB ∈ `OTISKY[aktuální]`. Při neshodě vypíše **jen chybějící varianty k doplnění** – nikdy celou novou množinu (např. po upgradu SQLDelight se varianty přidají, staré nezmizí) [OP-8b].
- **Generátor (nikdy ručně):** `OtiskSchematuGenerator` v `jvmTest`, spouštěný jen s proměnnou: `POKLADNA_OTISK_ZAPIS=1 tools/claude/gradle.sh :core:jvmTest --tests '*OtiskSchematuGenerator*' --rerun`. Z čerstvé DB a ze všech `databases/N.db` po migraci spočte otisky a přepíše `core/src/commonMain/…/db/OtiskSchematuData.kt` (hlavička „generováno, neupravovat“, deterministické řazení). Pravidla zápisu: verze, které už jsou v `OtiskSchematuVydane.kt` (vydané), **jen doplní** chybějící varianty, nic neodebere; aktuální nevydaná verze (dnes v1 do zmrazení) se přepíše celá. Bez proměnné se test přeskočí; **při `CI=true` s proměnnou selže** (generátor nikdy v CI) [O-5.4-5].
- **Generátor nikdy nemění množinu objektů** [O-5.4-1]: klíče (`typ:název:tabulka`) bere jen z čerstvé DB; migrovaná `N.db` s chybějícím nebo přebytečným objektem = chyba generátoru (nic nezapíše). Variantu otisku z migrované `N.db` přidá jen u objektu, který projde **strukturním porovnáním** s čerstvou DB (`verifyMigrations` + test normalizovaného `sqlite_master` podle `13` bod 12); jinak chyba – chybná migrace se tak „doplněním variant“ nelegalizuje.
- **Kdo a kdy:** koder každého PR, který mění `.sq`/`.sqm` (nebo verzi SQLDelight): po přegenerování `1.db` spustí generátor a commitne `OtiskSchematuData.kt` spolu se změnou schématu. CI (`:core:jvmTest`, iOS, device testy lokálně) pak `OtiskSchematuTest`/`OtiskMigraceTest` ověří; zapomenutý generátor = červený test s výpisem chybějících variant. `OtiskSchematuVydane.kt` se mění jen při vydání (checklist `21`). Příkaz a pravidla do `11` vedle `generateCommonMainPokladnaDbSchema`.
- `OtiskMigraceTest` (`commonTest`, všechny cíle): každý `databases/N.db` (Android: přibalit jako asset `androidDeviceTest`; iOS: zdroj testu; mechanismus ověří koder) zmigrovat a otisk ∈ povolené [OP-8a, EET-3].
- `OtiskVydaneTest` (JVM): `OTISKY[v] ⊇ OTISKY_VYDANE[v]` pro každou vydanou verzi [OP-8b]. **Vazba na tagy** [O-5.4-2]: CI (a release skript) ověří, že verze schématu každého tagu `v*` je v `OtiskSchematuVydane.kt` – ne ruční checklist.
- **Binární `N.db`** [O-5.4-3]: mění se jen přes `generateCommonMainPokladnaDbSchema`; vedle se commituje textový dump `N.sql` (`sqlite_master` seřazené) a CI ověří, že dump odpovídá souboru – změna je pak čitelná v review.
- **Vazba změn v CI** (`tools/ci/zmeny.sh` nebo samostatná kontrola) [O-5.4-4]: změna `OtiskSchematuData.kt` ⇔ ve stejném PR skutečná změna schématu: `.sqm`/`N.db`/`N.sql`/verze SQLDelight (samotná změna `.sq` – dotazy, labely – schéma nemění; změnu DDL v `.sq` bez přegenerované `N.db` odmítne `verifySqlDelightMigration`; oprava 16. 12. 2026 po PR C). Přidání varianty k **vydané** verzi = povinné zdůvodnění v popisu PR a review bezpecaka.
- **Podmínka merge každého PR, který mění schéma:** `OtiskSchematuTest` + `OtiskMigraceTest` na emulátoru API 31 (SQLite 3.32) [EET-3] – do `15`/`30`.
- Změna `OtiskSchematuData.kt` = změna schématu → review bezpecak.

### 5.5 Reakce na neshodu [P7-8] – [ODCHYLKA]

Zadání (`12` ř. 70) zní „fail-closed, jako poškození, audit a upozornění“, `22` kap. 15 „notifikace nezávislá na otevřené DB“. **[ODCHYLKA]** v PRODUKCI: ne automatické odložení, ale `SchemaNeodpovida` bez zápisu – **schválena autorem 15. 12. 2026 (Q4 A)**.

- A (doporučeno): PRODUKCE → `quick_check`; selže → poškození; projde → `SchemaNeodpovida`, záznam mimo DB, notifikace (7d2), PG → odložení. Chyba v aplikaci nebo v konstantě se napraví aktualizací bez ztráty dat; pozměněná DB zůstane na místě pro posouzení. **Cesta ven [fáze 4, podmínka ostrého provozu]** [EET-3]: výslovné odložení obsluhou s auditem → odložená DB → doslání z odložené DB (O14) a upozornění podle Q8 A.
- B (doslova zadání): i v PRODUKCI jako poškození – automaticky odložit, založit novou DB. Chybná konstanta by po aktualizaci odložila DB všem a tržby `CEKA` by čekaly na fázi 4.
- C: otevřít jen pro čtení – fronta stejně zapisuje.

### 5.6 Implementace 7b – odchylky a upřesnění

- **Vynechané objekty:** jen tabulky `sqlite_stat1–4` a `android_metadata`. `sqlite_sequence` a autoindexy jsou v otisku. Objekt s prefixem `sqlite_` mimo tento seznam = neshoda (nález review: podstrčení objektu přes `writable_schema`).
- **Záznam neshody:** obsah `v1;cas=…;rozdilu=…`, nejvýš 256 B (čte se 257 B, ne 1 KiB), jen regulární soubor; existující záznam se nepřepisuje. Po auditu se **maže** (ne „odkládá“).
- **Audit po nápravě:** `udalost` typu `NESHODA_SCHEMATU` (rozhodnutí autora 16. 12. 2026, varianta A; nový literál v triggerech `udalost_typ_i/_u` v1), detail `rozdilu=<n>;zjisteno=<cas>`, při neplatném záznamu `NULL`; do opakovaného poškození se nepočítá. Chyba čtení záznamu otevření nezastaví (log typu chyby, audit se přeskočí).
- **Testy:** `OtiskMigraceTest` staví starou DB z `N.sql`; generátor zapisuje commitnutý `DumpySchematuData.kt` do commonTest, `DumpSchematuJvmTest` hlídá shodu – bez změny zdrojových sad, kontrola-zdroju Z2 – řeší O-7. O-9 řešeno (audit výše). O-6 ověří test na API 31 (dosud neběžel – chybí emulátor).
- **Generátor:** `OTISKY[n]` = `N.db` ∪ zmigrované `M.db` ∪ `OTISKY_VYDANE[n]`; `OtiskReprodukceTest` vyžaduje přesnou rovnost `OTISKY == reprodukce` u všech verzí včetně vydaných (ručně přidaný otisk = červený test). U vydané verze se klíče `N.db` musí rovnat klíčům `OTISKY_VYDANE[v]`; varianta, která by z vydané verze zmizela, = chyba „doplňte do `OTISKY_VYDANE`“. CI (job `zmeny`, `tools/ci/kontrola-otisku.sh`): trojice (verze, klíč, otisk) z každého tagu `v*` jsou v HEAD, `N.db`/`N.sql` verze tagu jsou v HEAD beze změny, klon není mělký, neprázdné `OTISKY_VYDANE` bez tagu = chyba; změna `OtiskSchematu.kt` změnu dat jen povoluje, změny generátoru, testů otisku, skriptu a `ci.yml` vyvolají upozornění (`::warning::`). Release skript (`build-release.sh`) kontrolu zatím nevolá – doplní autor. **Checklist vydání (`21`, Dopad):** `OTISKY_VYDANE[v] := OTISKY[v]` z commitu tagu, pak spustit kontrolu otisků. Upozornění na změnu skriptu, `ci.yml` a generátoru je jen informativní (PR je může změnit) – skutečnou kontrolou je review diffu. **Otevřené [NÍZKÉ] (bezpecak, před prvním tagem):** N-1 porovnávat s HEAD všechny `databases/*.db`/`*.sql` z tagů (dnes jen nejvyšší verzi tagu); N-2 bez tagu vyžadovat přesně `OTISKY_VYDANE = emptyMap()`; N-3 upozornění i na `core/build.gradle.kts` a `DumpSchematu.kt`.
- **Vydané verze:** v1 = tag `v0.1.0`, v2 = tag `v0.3.0` (24. 12. 2026). Kontrola čte `git tag`, vidí tedy i lokální nepushnuté tagy; CI vidí jen pushnuté. Verze mezi vydanými, jejíž tag ještě není pushnutý, kontrole nevadí (stačí jeden jiný tag `v*`), proto je CI při pořadí „sloučit PR, pak pushnout tag“ stále zelené. Push tagu sám CI nespouští. Po něm nespouštět znovu (re-run) běhy z doby před sloučením: jejich strom novou verzi mezi vydanými nemá a spadnou.
- **Android:** při neshodě v `onConfigure` proběhne kontrola 2× (opakování helperu, O5).

---

## 6. Ochrana dat Android (PR 7c)

### 6.1 Manifest a XML

```xml
<application
    android:allowBackup="false"
    android:dataExtractionRules="@xml/data_extraction_rules"
    android:networkSecurityConfig="@xml/network_security_config" … >
    <!-- Android 16+: zálohovací agent v omezeném režimu (bez naší Application) [BZ-13, BZ-17] -->
    <property android:name="android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE" android:value="true"/>
```

```xml
<!-- res/xml/data_extraction_rules.xml – vše vyloučit (D-g); noBackupFilesDir a cache Android vylučuje vždy -->
<data-extraction-rules>
  <cloud-backup>
    <exclude domain="root" path="."/>        <exclude domain="file" path="."/>
    <exclude domain="database" path="."/>    <exclude domain="sharedpref" path="."/>
    <exclude domain="external" path="."/>    <exclude domain="device_root" path="."/>
    <exclude domain="device_file" path="."/> <exclude domain="device_database" path="."/>
    <exclude domain="device_sharedpref" path="."/>
  </cloud-backup>
  <device-transfer> …stejných 9 pravidel… </device-transfer>
  <!-- Android 16 QPR2: chybějící sekce = režim plně povolený (bezpecak ověřil) [BZ-5] -->
  <cross-platform-transfer platform="ios">
    …stejných 9 pravidel…
    <platform-specific-params bundleId="cz.ok3nko.pokladna" teamId="ZZZZZZZZZZ" contentVersion="0"/>  <!-- [ODCHYLKA 7c] ne 0000000000 (AAPT2 → int), viz teamId níže -->
  </cross-platform-transfer>
</data-extraction-rules>
```

- I při `allowBackup=false`: u target ≥ 31 to u některých výrobců nevypne D2D. Citlivá data jsou v `noBackupFilesDir` (vyloučeno vždy; tam je od WorkManageru 2.1 i jeho DB) – pravidla jsou druhá vrstva a blokují i **obnovu** podvržených souborů [OP-12, BZ-4].
- **Vlastnost zálohovacího režimu** [BZ-17]: přesný název podle reference `PackageManager` je `android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE` (jiný by systém tiše ignoroval). Pro target ≥ BAKLAVA (náš 37) bez vlastnosti rozhoduje systém dynamicky; nastavenou hodnotu podle dokumentace zatím respektuje a `true` „nedoporučuje, pokud to není nezbytné“ – může být zrušena. Důvod `true`: naše `Application.onCreate` spouští pojistku, Koin a WorkManager, které při zálohování nemají co dělat. **Není to jediná ochrana** – data vylučují pravidla výše a `noBackupFilesDir` (H-B1, R9). M1 kontroluje přesný název i hodnotu.
- **`teamId`** [BZ-18] **[ODCHYLKA 7c]**: zástupná hodnota je `ZZZZZZZZZZ` (10 znaků `[A-Z0-9]`), ne `0000000000` – AAPT2 čistě číselný řetězec přeloží na celé číslo (`teamId=0` v APK, původní text se ztratí), takže by M7 hodnotu neověřila a parser by dostal `0`. Hodnota je konstanta kontrolovaná M7; sekce `<platform-specific-params>` se nevynechává (vadná sekce by na Androidu 16 QPR2 mohla zneplatnit celý soubor včetně `device-transfer`). **Skutečné Team ID se do Androidu nedává**, dokud se výslovně nerozhodne cross-platform přenos podporovat: nesouhlasná hodnota je druhá vrstva proti obnově z iOS. Podle AOSP (Bug 432673356) se cross-platform zálohují jen aplikace, které se přihlásí pravidly; co přesně platí, ověří R-9 na API 37 (Android 16+ obsahuje parser QPR2; AVD s API 36.1 není, samostatně neověřeno) a že parser API 31 sekci ignoruje.
- `fullBackupContent` není potřeba (minSdk 31).

```xml
<!-- res/xml/network_security_config.xml – jen systémové CA, bez cleartextu, BEZ debug-overrides (i v debug) -->
<network-security-config>
  <base-config cleartextTrafficPermitted="false">
    <trust-anchors><certificates src="system"/></trust-anchors>
  </base-config>
</network-security-config>
```

- **Direct boot:** žádné `directBootAware`/`defaultToDeviceProtectedStorage`.
- **Odebrané komponenty a oprávnění** (7d2, `tools:node="remove"` v manifestu `shared/androidMain` – platí pro aplikaci i testovací APK `shared`; M5 dál kontroluje APK aplikace) [BZ-1, BZ-2, D4]: `androidx.work.impl.foreground.SystemForegroundService`, `android.permission.FOREGROUND_SERVICE` (minSdk 31: expedited jde přes JobScheduler, `setForeground` se nepoužije), `androidx.work.impl.diagnostics.DiagnosticsReceiver` (v obou buildech; R-13 z v1 odpadá). Odebrání `SystemForegroundService` je na API 31+ bezpečné (WorkManager na SDK ≥ 31 FGS nepoužije a chybu povolení komponenty polyká) [BZ-21]; pojistkou je zdrojová kontrola M10.

### 6.2 CI kontrola manifestu (`tools/ci/kontrola-manifestu.sh`)

Vstup: debug i release APK z `output-metadata.json` (`aapt2 dump xmltree --file AndroidManifest.xml` a `--file res/xml/…`); přepínač `--aab <soubor>`: `bundletool dump manifest` + `bundletool build-apks --mode=universal` a nad výsledkem stejná pravidla [BZ-3]. `build-apks` podepisuje **jen ladicím keystore nebo testovacím klíčem, nikdy produkčním**, a nikdy s heslem v argumentech příkazu [BZ-22]. `--samotest` nad falešným `aapt2`/`bundletool`. Job `jvm-android`.

| # | Pravidlo |
|---|---|
| M1 | `application`: `allowBackup=false`, `dataExtractionRules`, `networkSecurityConfig`; zakázáno `usesCleartextTraffic=true`, `sharedUserId`, `backupAgent`, `fullBackupOnly`, `backupInForeground`, `testOnly`; release bez `debuggable`; `property` `android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE` = `true` (přesný název i hodnota) [BZ-13, BZ-17] |
| M2 | `android:process` jen na `ZkusebniActivity` v `:zkouska` (právě jeden element, bez `multiprocess`; `45` kap. 4, `kontrola-manifestu.py`); jinak žádné |
| M3 | žádné `directBootAware="true"`, `defaultToDeviceProtectedStorage` |
| M4 | exportované komponenty jen jako **přesné dvojice (FQCN, `android:permission`)** včetně `enabled`: `cz.ok3nko.pokladna.MainActivity` (launcher, bez oprávnění), `androidx.profileinstaller.ProfileInstallReceiver` (`android.permission.DUMP`), od 7d2 `androidx.work.impl.background.systemjob.SystemJobService` (`android.permission.BIND_JOB_SERVICE`); cokoli jiného = chyba [BZ-2, OP-12] |
| M4b | (25. 12. 2026) `MainActivity` má právě jeden `intent-filter` jen s `action MAIN` a `category LAUNCHER`, bez `<data>` a atributů (žádné odkazy ani soubory zvenku) |
| M5 | (od 7d2) `InitializationProvider` bez `androidx.work.WorkManagerInitializer`; `SystemForegroundService` a `DiagnosticsReceiver` chybí; od 25. 12. 2026 i bez `androidx.emoji2.text.EmojiCompatInitializer` (hledal by písmo ve službách Google Play) |
| M6 | NSC: `cleartextTrafficPermitted="false"`, kotvy jen `system`, žádné `debug-overrides`, `src="user"`, `domain-config` s jinou kotvou |
| M7 | `data_extraction_rules`: **tři sekce**, v každé 9 domén `exclude path="."`, žádné `include`; `platform-specific-params` přítomné, `teamId` = konstanta skriptu `ZZZZZZZZZZ` **[ODCHYLKA 7c]** (AAPT2 převede číselný řetězec na int; skutečné Team ID se do Androidu nedává) [BZ-5, BZ-18] |
| M8 | **allowlist** `uses-permission`: `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `<appId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (deklarace s `protectionLevel="signature"`); **denylist** `FOREGROUND_SERVICE*`, `*LOCATION*`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`, `QUERY_ALL_PACKAGES`, `SYSTEM_ALERT_WINDOW` [BZ-1]; v 7c už s hodnotami, které přinese 7d2. `BLUETOOTH_*` odebrané 19. 12. 2026 (`42` B-D6), vrátí se s tiskem (`BLUETOOTH_SCAN` jen s `neverForLocation`) |
| M9 | `FILE_PROVIDER_PATHS` provideru FileKitu → `@xml/filekit_file_paths` jen s `cache-path export-logu/` [BZ-13] |
| M10 | (zdrojová část skriptu, `*Main` všech modulů) žádné `setForeground(`, `setForegroundAsync(` ani přepsání `getForegroundInfo` [BZ-21] |

Zdrojový grep je jen levná první vrstva; rozhoduje artefakt (`27` kap. 4.4). Volání `--aab` nad podepsaným AAB je v `build-release.sh` od 25. 12. 2026, checklist `21` (Dopad) se upraví samostatně.

### 6.3 Ověření `PRIVACY.md` (ručně) [BZ-4]

Skripty `tools/android/test-zaloha-cloud.sh` a `test-zaloha-d2d.sh`: balíček **napevno** `cz.ok3nko.pokladna.debug`, žádný parametr, `set -euo pipefail`; před krokem `pm path`; `bmgr enabled` a `backup_enable_d2d_test_mode` zjistit předem a `trap` vrátí transport i nastavení. Data jen testovací tržby PG.

| Test | Kritérium |
|---|---|
| cloud (LocalTransport, `is_encrypted=true`) | `bmgr backupnow` → „Backup is not allowed“ nebo ekvivalent; na emulátoru (Google APIs) prázdný adresář LocalTransportu |
| D2D (`D2dTransport`, test mode; Motorola s GMS) | po obnově `run-as cz.ok3nko.pokladna.debug find . -type f` shodné s čistou instalací – nesmí přibýt nic z `no_backup/` ani DB WorkManageru |
| druhá vrstva | dočasná **lokální** větev s `allowBackup="true"` (nikdy merge), D2D → žádná data |

Finální XML na API 31 a 37 (emulátory; `cross-platform-transfer` na API 37, 36.1 samostatně neověřeno) [BZ-18]; D2D jen na emulátorech, cloud i na Motorole; opakovat po merge 7d2 [OP-9, D3]. Výsledky do `09` (S11) a datum do `PRIVACY.md`.

---

## 7. Plánování a práce na pozadí (PR 7d1, 7d2)

### 7.1 Architektura [P7-2]

```
core FrontaEet ──naplanuj / naplanujUpozorneni / zrusUpozorneni──▶ PlanovacOdesilaniImpl (commonMain, 7d1)
                                                                   ├─ PlanovacPopredi (commonMain: časovač v popředí)
                                                                   └─ PlanovacPozadi  (Android: WorkManager 7d2; iOS: no-op)
PlanovacPopredi / workery / síť ──zpracuj(spouštěč, limit)──▶ RelaceDb ─▶ PokladnaCore.fronta
```

```kotlin
// shared/commonMain pozadi/ (7d1)
internal class PlanovacOdesilaniImpl(private val popredi: PlanovacPopredi, private val pozadi: PlanovacPozadi)
    : PlanovacOdesilani {
    override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) {      // neblokuje, nehází (catch + log)
        popredi.naplanuj(prostredi, nejdrive)
        pozadi.naplanuj(prostredi, nejdrive + if (popredi.aktivni) REZERVA_POPREDI else ZERO)   // 60 s [D]
    }
    override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) = pozadi.naplanujUpozorneni(prostredi, cas)
    override fun zrusUpozorneni(prostredi: EetEnvironment) = pozadi.zrusUpozorneni(prostredi)
}

internal interface PlanovacPozadi {
    fun naplanuj(p: EetEnvironment, nejdrive: Duration)    // jeden slot, sémantika REPLACE (Fronta.kt)
    fun naplanujUpozorneni(p: EetEnvironment, casS: Long)  // stejný cas → nic (kap. 7.8)
    fun zrusUpozorneni(p: EetEnvironment)                   // zruší plán i zobrazenou notifikaci
    fun poStartu(povolene: Set<PovolenaDb>)                 // plán KEEP + periodická pojistka KEEP
    fun poObnoveSite(p: EetEnvironment)                     // Android expedited SIT; iOS no-op
}

internal class PlanovacPopredi(scope, stav: StateFlow<Popredi>, hodiny: Hodiny,
                               spust: suspend (EetEnvironment, Spoustec) -> Unit,
                               cekajici: (EetEnvironment) -> Boolean,     // RelaceDb: stav.cekajici > 0 nebo běží dávka
                               pozadi: PlanovacPozadi) {
    val aktivni: Boolean
    fun naplanuj(p: EetEnvironment, nejdrive: Duration)   // slot = mono + nejdrive; v popředí delay → spust(p, POPREDI|PLAN)
    // ON_START: spust(p, POPREDI) pro otevřená prostředí (odemčeno), prepocitejCas()
    // ON_STOP: zrušit časovače; pro každé prostředí pozadi.naplanuj(p, min(zbývá slot, 60 s)) když slot existuje
    //          nebo cekajici(p) [EET-1, OP-2]
}
```

Hybrid (A): časovač v popředí je přesný, nezávislý na WorkManageru, testovatelný s virtuálním časem a **na iOS bude hlavním mechanismem**; WorkManager je pojistka pro smrt procesu. Dvojí spuštění sloučí `zpracuj` (N4, F9).

### 7.2 Kdo rozhoduje o čase dalšího pokusu

- **`core`** (backoff globální i tržby, blokace N14, `platny_od`): `naplanuj(p, d)` = úplný pokyn. Worker kvůli EET nevrací `Result.retry()`.
- **Výjimky v `shared`** (`core` je nenaplánuje):
  - `VysledekDavky.Limit` (rozpočet workeru nestačil) a `Chyba` → plán **`min(odložený plán od core, 30 s)`** přes odložený plán (kap. 7.4) – kratší plán, který `core` zadal během dávky, se nepřepíše [OP-2, EET-1, R2-3];
  - odchod do pozadí uprostřed dávky nebo s čekajícími tržbami → plán ≤ 60 s (kap. 7.1).
  Doplnit `naplanuj` přímo do `FrontaEet` při `Limit` je čistší, ale mění `core` – navrženo jako Dopad do `28` (kap. 15), `shared` to kryje i tak.
- **WorkManager-backoff** (`EXPONENTIAL`, 60 s) jen při `ChybaIo` (DB nejde otevřít).
- Lhůty 24/48 h počítá `core`.

### 7.3 Stav popředí, D-f a spouštěče [P7-3]

```kotlin
// shared/commonMain (7d1)
internal data class Popredi(val viditelne: Boolean, val odemceno: Boolean)
internal interface StavPopredi { val stav: StateFlow<Popredi> }
// Android (7d2): ProcessLifecycleOwner (ON_START/ON_STOP, vestavěný debounce 700 ms) + KeyguardManager.isDeviceLocked
// iOS (7d1, do iOS release): lifecycle kořenového Composable; odemceno = true
```

[P7-3 D, přehodnoceno OP-13]: `lifecycle-process` je už tranzitivně v závislostech (a ve `verification-metadata.xml`), nezávisí na UI (worker bez UI = pozadí), má vestavěný debounce. Do `libs.versions.toml` se uvede výslovně (stejná verze jako v grafu).

| Zdroj | Spouštěč | Backoff | D-f |
|---|---|---|---|
| start ve stavu `Povoleno` (kap. 8.1) → `Ok` | `START` | respektuje | ne |
| návrat do popředí | `POPREDI` jen odemčeno | respektuje | **ano** |
| časovač v popředí | `POPREDI` odemčeno, jinak `PLAN` | respektuje | **ano** s `POPREDI` |
| WorkManager plán | `PLAN` | respektuje | ne |
| WorkManager pojistka (6 h) | `POZADI` | respektuje | ne |
| síť obnovena | `SIT` (nejvýš 1× za 30 s na prostředí) | ruší jen `NEDORUCENO` | ne |

`POPREDI` jen tam, kde obsluha drží odemčený telefon s viditelnou aplikací – uzavírá R10 v `28` kap. 17. `28` kap. 7.3 upravit (Dopad) [EET-7].

### 7.4 WorkManager (7d2)

- **Závislosti** [BZ-12]: `androidx.work:work-runtime` 2.12.0 (tranzitivně `room-runtime` 2.7.0, `lifecycle-service` 2.6.2, `tracing-ktx`, `concurrent-futures-ktx`); bez `work-multiprocess`; test `work-testing`. `verification-metadata.xml` je TOFU (`verify-signatures=false`) → nové položky ručně zkontrolovat. `androidx.sqlite` musí zůstat 2.7.1: `strictly` constraint nebo CI kontrola `:androidApp:dependencies`. Renovate skupina `androidx.work` bez automerge.
- **Inicializace na požádání:** v manifestu `shared/androidMain` [D4] jen meta-data `androidx.work.WorkManagerInitializer` `tools:node="remove"` (`InitializationProvider` zůstává – potřebuje ho `ProcessLifecycleInitializer`).

```kotlin
class PokladnaApplication : Application(), Configuration.Provider {
    override fun onCreate() {
        super.onCreate()
        if (!jeHlavniProces(Application.getProcessName(), packageName)) return   // `22` bz N-k, `28` bz 13
        startPokladnaDi(this)                                                     // pojistka → logy → Koin
        spustPraciNaPozadi(this)                                                  // jen ve stavu Povoleno
    }
    override val workManagerConfiguration: Configuration get() = pokladnaWorkConfiguration(this)
}

// shared/androidMain
fun pokladnaWorkConfiguration(app: Application): Configuration = Configuration.Builder()
    .setWorkerFactory(PokladnaWorkerFactory { getKoinOrNull() })
    .setMinimumLoggingLevel(Log.ERROR)
    .build()

internal class PokladnaWorkerFactory(private val graf: () -> Koin?) : WorkerFactory() {
    /** NIKDY null (null = reflexní výchozí továrna = obejití pojistky). Celé v try → NoOpWorker [BZ-8]. */
    override fun createWorker(ctx: Context, trida: String, params: WorkerParameters): ListenableWorker = try {
        val koin = graf(); val stav = koin?.getOrNull<StavStartu>()
        when {
            stav !is StavStartu.Povoleno -> NoOpWorker(ctx, params)              // Result.failure(), nic neotevírá
            trida == DoslaniWorker::class.java.name -> DoslaniWorker(ctx, params, koin.get(), koin.get())
            trida == UpozorneniWorker::class.java.name -> UpozorneniWorker(ctx, params, koin.get())
            else -> NoOpWorker(ctx, params)                                       // i interní workery knihovny
        }
    } catch (t: Throwable) { if (t is CancellationException) throw t; NoOpWorker(ctx, params) }
}
```

- **Stav `Zablokovano`:** `spustPraciNaPozadi` nic nevolá, ale WorkManager se **přesto inicializuje**, pokud existují persistované úlohy (spustí je `SystemJobService`, `ForceStopRunnable`/`RescheduleReceiver` zavolají `getInstance`) – ochranu nese jen továrna (`NoOpWorker`) [BZ-8].
- **Práce:**

| Jméno | Typ | Politika | Constraints | Spouštěč, limit |
|---|---|---|---|---|
| `eet-doslani-<p>` | OneTime, `setInitialDelay(d)` | `REPLACE` (přes ochranu běžícího), `KEEP` při startu | `CONNECTED` | `PLAN`, 8 min |
| `eet-sit-<p>` | OneTime, `setExpedited(RUN_AS_NON_EXPEDITED_WORK_REQUEST)` | `KEEP` | `CONNECTED` | `SIT`, 2 min |
| `eet-pojistka-<p>` | Periodic 6 h | `KEEP` | `CONNECTED` | `POZADI`, 8 min |
| `eet-upozorneni-<p>` | OneTime, zpoždění do `cas`, `cas` ve vstupu | kap. 7.8 | – | – |

- **Prostředí workeru** [BZ-8]: ve stavu `Povoleno` je v `povoleneDb(false)` právě jedna položka `PLNY`; worker vezme ji a vstup (název prostředí) **jen porovná** – neshoda → `Result.failure()` bez otevření DB (R1). Spouštěč z vstupu explicitním `when` (`"PLAN"`, `"POZADI"`, `"SIT"`), ne `valueOf`.
- **Ochrana běžícího `eet-doslani-<p>`** [OP-1a]: `REPLACE` ruší i běžící práci. `PlanovacWorkManager` drží pod jedním zámkem `doslaniBezi: Set<EetEnvironment>` a `odlozeny: Map<EetEnvironment, Long>` (mono deadline). Příznak nastavuje a ruší **jen `DoslaniWorker` běžící jako `eet-doslani-<p>`** (ne `eet-sit`, ne `eet-pojistka` – ty mají jiná jména a `REPLACE` slotu je neruší). `naplanuj` při běžícím slotu jen uloží odložený plán; worker v `finally` pod zámkem zruší příznak a zapíše poslední odložený plán s `REPLACE` (svůj dokončený běh tím WorkManager označí za zrušený – výsledek nic neřídí). Přechod je atomický pod zámkem.
- **Worker:**

```kotlin
internal class DoslaniWorker(…, private val relace: RelaceDb, private val planovac: PlanovacWorkManager)
    : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {                                  // žádná výjimka ven [BZ-9]
        logovaniProcesu()                                                          // `27` kap. 2.4 [OP-16]
        val db = relace.jedinaPlna()?.takeIf { it.prostredi.name == inputData.getString(K_P) } ?: return Result.failure()
        val s = spoustecZVstupu(inputData) ?: return Result.failure()
        planovac.behem(db.prostredi, slot = jeSlotDoslani(tags)) {
            when (val v = relace.otevri(db, Zalozeni.NEZAKLADAT)) {                 // pozadí NIKDY nezakládá DB
                is OtevreniVysledek.Ok -> {
                    notifikaceEvidence.zkontroluj(v)                              // i Ok: upozornění OdlozeneDb [R2-2]
                    when (v.core.fronta.zpracuj(s, limitPro(s))) {
                        VysledekDavky.Limit, is VysledekDavky.Chyba -> planovac.naplanujNejvyse(db.prostredi, 30.seconds) // min [R2-3]
                        else -> Unit
                    }
                    Result.success()
                }
                is OtevreniVysledek.ChybaIo -> { notifikaceEvidence.zkontroluj(v); Result.retry() }
                else -> { notifikaceEvidence.zkontroluj(v); Result.success() }    // SchemaNeodpovida, Poskozena, Chybi(odlozene)…
            }
        }
    } catch (t: Throwable) { if (t is CancellationException) throw t; log.w { "Pozadi: ${t::class.simpleName}" }; Result.success() }
}
```

- **Start ve stavu `Povoleno`:** `poStartu(povolene)` → `eet-doslani-<p>` `KEEP` bez zpoždění + `eet-pojistka-<p>` `KEEP`; registrace síťového callbacku a přijímače času.

### 7.5 Síť [P7-2]

- `registerDefaultNetworkCallback` jednou za proces (jen `Povoleno`). „Dostupná“ = `INTERNET ∧ VALIDATED` a `onBlockedStatusChanged(blocked = false)`. **První callback po registraci se ignoruje jen tehdy, když síť byla validovaná už při registraci** (start offline → první validace = obnovení) [OP-11].
- Akce: v popředí `zpracuj(SIT)` u otevřených DB, na pozadí `poObnoveSite(p)` → expedited `eet-sit-<p>`. **Nejvýš 1× za 30 s na prostředí** (rozkmitaná síť) [BZ-11, EET-7]; 30 s, protože první krok globálního backoffu je 15 s a „bezodkladně“ (§ 20) nesnese minuty. Obnovení uvnitř okna se **nezahodí, ale odloží na konec okna** (jedno čekající `SIT` na prostředí) [R2-1].
- Mimo běžící proces platí constraint `CONNECTED` plánu – doslání nejpozději po uplynutí plánu (globální backoff ≤ 10 min, backoff tržby až 1 h, plán na `platny_od` i později) [EET-7].
- Log jen booleany; nikdy `toString()` `NetworkCapabilities`/`LinkProperties` [BZ-9].
- Expedited na API 31+ přes JobScheduler bez FGS; při vyčerpané kvótě běžná práce. `getForegroundInfo` na 12+ nepotřebuje (O-3 uzavřeno, hlídá M10).
- Foreground service zamítnuta (trvalá notifikace, zákaz startu z pozadí, limit `dataSync` 6 h/24 h na Androidu 15, deklarace v Play).

### 7.6 Omezení Androidu a dopad na lhůty

| Situace | Chování | Dopad na 48 h / R7 | Opatření |
|---|---|---|---|
| Doze | práce jen v oknech údržby | zpoždění v hodinách; R7 notifikace také [EET-5] | pojistka 6 h |
| standby `rare`/`restricted` | zhruba 1× denně | R7 může nastat | [fáze 4] návod k baterii |
| `am kill` / systém zabije proces | plán zůstává | žádný | – |
| **force-stop** | úlohy i upozornění zrušeny, nic do ručního otevření (Android 15 „stopped state“) | **riziko 48 h**, R7 nepřijde | přijmout [P7-14]; [fáze 4] texty, banner po startu (`ActivityManager.getHistoricalProcessExitReasons`) [EET-4] |
| **hibernace** (Android 12+, měsíce bez použití) | práce i oprávnění odebrány | jako force-stop | [fáze 4] totéž [EET-4] |
| vymazání dat | zahodí i tržby `CEKA` | ztráta evidence | [fáze 4] úvaha `android:manageSpaceActivity` s varováním (dopad M4) [EET-4] |
| restart | persistované úlohy po prvním odemčení | do odemčení nic | – |
| letadlový režim | `CONNECTED` čeká; callback → `SIT` | žádný | R-6 |
| aktualizace | úlohy zůstávají | žádný | – |

### 7.7 Jeden proces (bz 13)

- Manifest bez `android:process` mimo `ZkusebniActivity` v `:zkouska` (CI M2, `45`), bez `work-multiprocess`.
- Za běhu `vyzadujHlavniProces` (dříve `jeHlavniProces()`; zkušební proces trezor ani WorkManager nevytvoří); `RelaceDb` a `zarizeniTrezor` ho navíc ověří (fail-closed: odmítnutí + log) [D]. Hlavní proces před spuštěním zkoušky počká na konec starého zkušebního procesu (`45` kap. 5).
- Proč: `RegistrDb`, zámek souboru trezoru, single-flight trezoru, dávka fronty (F9) jsou v paměti procesu.

### 7.8 Notifikace (R7 a „evidence neběží“) [P7-11]

**Upozornění R7** (`eet-upozorneni-<p>`):

- `naplanujUpozorneni(p, cas)` neblokuje: na sériovém executoru přečte `getWorkInfosForUniqueWork`; existuje práce se **stejným `cas`** (vstup/tag) ve stavu `ENQUEUED`, `RUNNING` nebo `SUCCEEDED` → nic [OP-1b]. Jinak `REPLACE` se zpožděním `cas − ted`; běží-li právě `UpozorneniWorker`, platí stejná ochrana jako u doslání (odložit do jeho konce). Důvod: `PrepocetStavu` začíná v každém novém procesu s `hraniceUpozorneni = null` a stejnou hranici naplánuje znovu – bez pravidla by `UpozorneniWorker` sám sebe zrušil a notifikace by se opakovala.
- Opakování: **1× za hranici**; po vyčištění historie WorkManageru (~1 den) nejvýš 1×/24 h. Pevné ID notifikace na prostředí, `setOnlyAlertOnce(true)`. `zrusUpozorneni` zruší plán i zobrazenou notifikaci [EET-5]. Při změně času (kap. 4.4) se přeplánuje z uloženého `cas`.
- `UpozorneniWorker`: prostředí jako `DoslaniWorker` (mimo povolená → `failure` bez DB a bez notifikace) [BZ-8]; otevře DB (`NEZAKLADAT`), počká na první přepočet `fronta.stav` (≤ 5 s); notifikuje při `po24h > 0 ∨ po48h > 0` **nebo** při odložených DB (`UpozorneniPriOtevreni.OdlozeneDb`) [EET-2]; DB nejde otevřít → obecná notifikace (fail-safe). Text při `po48h > 0` silnější; samostatná druhá notifikace na 48 h [fáze 4].
- **Odložené DB bez čekajících tržeb:** `PrepocetStavu` dnes plán nevytvoří (`hraniceUpozorneni` zůstane bez hodnoty). 7d2 to kryje pojistkou (6 h): v PRODUKCI při `OdlozeneDb` zobrazí notifikaci (stejné ID, `setOnlyAlertOnce`). Plán upozornění z odložených DB přímo v `core` → Dopad `28` a `12` fáze 4 [EET-2].
- Doze notifikaci zpozdí stejně jako doslání; `AlarmManager.setAndAllowWhileIdle` (nepřesný, bez oprávnění k přesným alarmům) je varianta pro fázi 4, pokud se zpoždění ukáže [EET-5].

**„Evidence neběží“** (`22` kap. 15 ke S6, nezávislé na otevřené DB) [OP-7]: `DoslaniWorker`/pojistka při `SchemaNeodpovida`, `ChybaIo(cekaPriznak = true)`, `Poskozena` nebo `NeocekavanaChyba` v PRODUKCI (v PG jen log) → notifikace „Evidence tržeb neběží – otevřete aplikaci“.

**Odložené DB** [R2-2]: v PRODUKCI `Ok` s `UpozorneniPriOtevreni.OdlozeneDb` **i** `Chybi(odlozene ≠ ∅)` → notifikace „Starší databáze může obsahovat neodeslané tržby“.

**Výzva k aktualizaci aplikace** (aplikace neumí ověřit podpis FS): `49` kap. 13. ID notifikace má každý důvod pevné (`DuvodNotifikace.posun`), stávající se nemění.

**Opakování přímých notifikací** (evidence neběží, odložené DB) [D1]: tyto notifikace nemají historii `eet-upozorneni`, proto **trvalé omezení 1×/24 h pro každý důvod** uložené mimo DB v `noBackupFilesDir/pozadi/notifikace.v1` (důvod → čas posledního zobrazení podle reálného času, budoucí čas = zobrazit). Zápis atomicky (`.tmp` + `rename`) v jediném souboru `shared/…/pozadi/OmezeniNotifikaci.android.kt` s výjimkou Z12/Z12b vázanou na přesnou cestu; obsah se čte jako nedůvěryhodný (limit, bez výjimek). Bez omezení by `ChybaIo` notifikovala s každým `retry` a odložené DB každých 6 h.

**Společné:** kanál `evidence`, text z Compose resources (`getString` mimo kompozici), **bez částek, čísel účtenek a EIČ**; `PendingIntent` explicitně na `MainActivity`, `FLAG_IMMUTABLE`. `POST_NOTIFICATIONS` v manifestu, **žádost o oprávnění [fáze 4]**; bez oprávnění jen log I. Ověření na zařízení: `UpozorneniWorkerTest` s fake stavem (kap. 11.1) a v debug diagnostice akce „testovací upozornění“ (zobrazí notifikaci přes stejnou cestu); end-to-end z `core` až s PRODUKCÍ ve fázi 4 [OP-9].

### 7.9 Logování na pozadí

Workery volají `logovaniProcesu()` (`27` kap. 2.4); žádná výjimka neopustí `doWork` (WorkManager by logoval zprávu); jen `simpleName` a kódy [BZ-9].

---

## 8. DI a životní cyklus (PR 7d1)

### 8.1 Graf a otevření DB při startu

```kotlin
// shared/commonMain di/ModulyProstredi.kt – jediné místo OtevreniParametry( a ktorEetOdesilacFactory( (P3)
internal fun moduloveProstredi(overene: OvereneProstredi, platforma: PlatformaPozadi): Module = module {
    single<StavPopredi> { platforma.stavPopredi }
    single { PlanovacPopredi(…, spust = { p, s -> get<RelaceDb>().zpracuj(p, s) }, cekajici = { get<RelaceDb>().ceka(it) }, platforma.pozadi) }
    single<PlanovacOdesilani> { PlanovacOdesilaniImpl(get(), platforma.pozadi) }
    single {
        val povolene = overene.povoleneDb()                                          // vývojářský režim zrušen (`45`)
        val odesilace = ktorEetOdesilacFactory(povolene.map { it.prostredi }.toSet())
        RelaceDb(overene, povolene, PRODUKCE_POVOLENA_NA_PLATFORME) { db, zalozeni ->
            OtevreniParametry(db.prostredi, db.rezim, platforma.uloziste, platforma.trezor, platforma.hodiny, zalozeni,
                ParametryEet(odesilace, platforma.klice, get(), platforma.verzeAplikace), logger = getOrNull())
        }
    }
}
// expect PlatformaPozadi(uloziste, trezor, hodiny, klice: UlozisteKlicu, pozadi: PlanovacPozadi,
//                        stavPopredi: StavPopredi, verzeAplikace: Int)   // Android versionCode z PackageInfo

internal class RelaceDb(…) : RelacePokladny {                // veřejná smlouva pro UI – kap. 8a
    /** db ∉ povolene, nebo PRODUKCE na platformě bez povolení → NeocekavanaChyba("NepovolenaDb") bez I/O. */
    suspend fun otevri(db: PovolenaDb, zalozeni: Zalozeni): OtevreniVysledek
    fun jedinaPlna(): PovolenaDb?                           // pro worker (R1)
    fun otevrena(p: EetEnvironment): PokladnaCore?          // poslední Ok se zdravím OK
    fun ceka(p: EetEnvironment): Boolean                    // stav.cekajici > 0 nebo aktivni = Bezi
    suspend fun zpracuj(p: EetEnvironment, s: Spoustec)
    override val stav: StateFlow<StavRelace>                // aktivní PLNY DB (kap. 8a); JEN_OVERENI zrušeno (`45`)
    suspend fun poPrvnimPopredi()                           // viz níže
}
```

- **Otevření DB** [OP-3, BZ-20]: start procesu (i když ho spustil worker, JobScheduler nebo zálohovací agent na Androidu 16+) DB **nezakládá ani neotevírá** – doslání na pozadí obstará worker (`NEZAKLADAT`). Až **první ON_START** (`ProcessLifecycleOwner`, tj. obsluha aplikaci skutečně otevřela) zavolá `poPrvnimPopredi()`: otevře povolené DB `PLNY` – **PG `ZALOZIT`** (debug, žádná ostrá data) [D], **PRODUKCE `NEZAKLADAT`** (založí onboarding ve fázi 4) – a při `Ok` zavolá `zpracuj(START)`. Tím platí pravidlo „pozadí nikdy nezakládá DB“ i v debug a mají smysl časovač, `POPREDI`, D-f i `SIT` v popředí (R-4, R-6). Test: start procesu bez UI (worker) nezaloží DB ani v PG.
- Worker a UI dostanou **stejnou instanci** `PokladnaCore` (registr podle klíče `RegistrDb`) – test [EET-6].
- `aktivni = Neaktivni(CHYBA)` (smyčka dávky skončila chybou programu) → `RelaceDb` instanci zavře a při dalším `otevri` otevře znovu, nejvýš 1× za 10 min, log W [D, EET-6].
- **Logování (review #64):** výsledek otevření jen `simpleName` + kód (`ChybaIo.kod`) / `NeocekavanaChyba.typ`; výjimka jen `simpleName`. Nikdy `t.message`, cesta, alias. Tag `Pozadi` [D].
- `modulyGrafu(Zablokovano)` beze změny; `PojistkaProstrediTest`: `getOrNull<RelaceDb>()` a `getOrNull<PlanovacOdesilani>()` jsou `null`.

### 8.2 iOS v 7d1

`PlatformaPozadi` iOS: `ulozisteDb()`, `NepodporovanyTrezor`, `systemoveHodiny()` (`false`), `KlicoveUloziste`, `PlanovacPozadi` no-op, `StavPopredi` z kořenového Composable, `PRODUKCE_POVOLENA_NA_PLATFORME = false` (test na simulátoru) [BZ-16]. PG na simulátoru dosílá v popředí. [iOS release]: BGTaskScheduler (registrace při startu, při blokaci `setTaskCompleted(false)` + `cancelAllTaskRequests()`), `NWPathMonitor`, notifikace změny času, trezor, ochrana souborů, entitlements, ATS.

---

## 8a. Rozhraní pro UI (fáze 4)

Session „UI fáze 4“ (`33`, větev `feat/shared-ui-mvp`) staví obrazovky dřív, než 7a a 7d1 dodají skutečný trezor, hodiny a plánovač. Cíl: ViewModely závisí jen na rozhraní níže a přechod „vývojové náhrady → skutečné služby“ je **jen výměna Koin modulu** bez změny ViewModelů.

### 8a.1 Smlouva (`shared/commonMain`, balíček `cz.ok3nko.pokladna.pozadi`)

```kotlin
/** Jediný vstup UI k evidenci. Implementace: RelaceDb (7d1). V Koinu jen v grafu Povoleno (docs/27). */
interface RelacePokladny {
    /** Stav DB aktivního prostředí buildu (jediná PovolenaDb s režimem PLNY). */
    val stav: StateFlow<StavRelace>
    /** Onboarding PRODUKCE (fáze 4): jediné místo, kde UI smí zadat ZALOZIT. */
    suspend fun otevri(zalozeni: Zalozeni): OtevreniVysledek
}

sealed interface StavRelace {
    data object Neotevreno : StavRelace                    // před prvním ON_START (Start ukazuje „Načítám…“)
    data class ZadnaDb(val odlozene: Boolean) : StavRelace // U10: PRODUKCE s Chybi → onboarding; odlozene = dřívější DB odložena
                                                           // (PG: ZadnaDb nevzniká; nepovolená DB → Chyba, nikdy onboarding)
    data object Otevira : StavRelace
    class Otevreno(val core: PokladnaCore) : StavRelace     // vše další čte UI přímo z core
    /** Evidence neběží: SchemaNeodpovida, ChybaIo, Poskozena, NesouladProstredi, NeocekavanaChyba… */
    class Chyba(val vysledek: OtevreniVysledek) : StavRelace
}
```

Z `StavRelace.Otevreno.core` čte UI existující API `core` (nic nového v `shared`):

| Potřeba UI | Zdroj | Od |
|---|---|---|
| stav fronty, ukazatel R7 (`po24h`, `po48h`), blokace | `core.fronta.stav` (`StavFronty`) | PR 6 (hotovo) |
| stav tržby | `core.fronta.stavTrzby(id)` | PR 6 |
| hodiny proti FS, 2a, `monoNespolehlive` | `core.cas` (`StavCasu`) | #68; `monoNespolehlive` 7a |
| upozornění (odložené DB, trezor, QR, `OdchylkaPoPotvrzeniCasu`…) | `core.upozorneni` | hotovo |
| rozhodnutí o zařízení (klon) | `core.rozhodnutiZarizeni` | hotovo |
| prodej, potvrzení času / 2a obsluhou | `core.prodej` (`potvrdCasTelefonu(token)`) – potvrzení obsluhou (dialog; PIN, je-li zapnutý) řeší UI, `core` PIN nikdy nevyžadoval [v3] | hotovo |
| konfigurace, volba Z, certifikát | `core.konfigurace`, `core.spravaCertifikatu(…)` | hotovo |
| oprava trezoru po potvrzení obsluhou (PIN, je-li zapnutý) [v3] | `core.opravTrezor()` | 7a |
| evidence neběží, `SchemaNeodpovida`, `ChybaIo(cekaPriznak)` | `StavRelace.Chyba(vysledek)` | 7d1 |
| odložení DB obsluhou s auditem | **nové API `core`** (DB není otevřená → statická funkce nad `OtevreniParametry`) – navrhne `33`/fáze 4; `RelacePokladny` ho zpřístupní metodou | fáze 4 |
| zásahy fronty | `core.fronta.znovuZaradit`, `uvolnitBlokaci` | hotovo |

### 8a.2 Co dodá 7d1 a co si UI do té doby nahradí

- **7d1:** `RelaceDb : RelacePokladny` v `di/ModulyProstredi.kt`; platformní služby (`ZarizeniTrezor`, `Hodiny`, `PlanovacOdesilani`/`PlanovacPozadi`, `StavPopredi`) z platformního modulu `PlatformaPozadi`.
- **[v3] Souběh s UI session – rozhodnuto autorem 15. 12. 2026, varianta A:** UI session (`33`) založí doslova podle této kapitoly (1) `shared/commonMain/…/pozadi/RelacePokladny.kt` (8a.1), (2) dočasný `di/ModulyProstredi.kt`, (3) `androidApp/src/{debug,release}/…/vyvoj/VyvojovaPlatforma.kt` a (4) pravidlo P8 v `tools/ci/kontrola-prostredi.sh` (+ samotest) a kontrolu dexu. 7d1 je převezme a rozšíří. **Kdo soubor založí dřív, druhý ho jen rozšíří; nikdy souběžně** (v jednu chvíli soubor mění jediná větev; druhá začne až po merge první).
- **[v3] Dočasný `di/ModulyProstredi.kt`:** bere `ZarizeniTrezor`, `Hodiny` a `PlanovacOdesilani` z Koinu; `OtevreniParametry(` zůstává jen tam (P3). Vytvoření služeb je v `try` – chybějící definice i výjimka z konstruktoru (Koin ji obalí `InstanceCreationException`, ne `null`) → `stav = Chyba(NeocekavanaChyba("BezPlatformy"))` bez I/O (fail-closed) [O-8a-3]. **7d1 nahradí `getOrNull()` povinným `get()`** a `ModulyProstrediTest`/`KoinVerifyTest` ověří, že graf `Povoleno` má v debug i release všechny služby – zapomenutá registrace pak neprojde testem místo tichého vypnutí evidence v release [O-8a-4].
- **[v3] Vývojové náhrady jen v debug, v balíčku `cz.ok3nko.pokladna.vyvoj`** [O-8a-1, O-8a-2]:
  - funkce `vyvojoveModuly(): List<Module>` ve **dvou** zdrojových sadách `androidApp`: `src/debug/kotlin/cz/ok3nko/pokladna/vyvoj/VyvojovaPlatforma.kt` vrací modul s `VyvojovyTrezor` (`podporujeStavRady = false`, `produkcni = false` – vlastnost přidá 7a s výchozí hodnotou `false`, do té doby ji náhrada nepřepisuje; značka v paměti; prostředí z `OvereneProstredi`, `require(PLAYGROUND)`), `Hodiny` nad `elapsedRealtime` s příznakem `false` a plánovačem no-op (+ log); `src/release/kotlin/…/vyvoj/VyvojovaPlatforma.kt` vrací `emptyList()`. Hlavní sada (`PokladnaApplication`) volá jen `vyvojoveModuly()`, takže release se zkompiluje a náhradu neobsahuje;
  - `startPokladnaDi` (úprava `PokladnaDi.android.kt`, povolená podle P1) přidá `vyvojoveModuly()` **jen ve větvi `Povoleno`**, nikdy do grafu `Zablokovano` (`27`); `PojistkaProstrediTest`: v `Zablokovano` `getOrNull<ZarizeniTrezor>() == null`;
  - nový build type odvozený `initWith(debug)` zdrojovou sadu `debug` nezdědí → potřebuje vlastní volbu; kontrola dexu platí pro **každou ne-debug variantu**.
- **[v3] Vynucení „žádná náhrada mimo debug“** (vázané na typ, ne na názvy) [O-8a-2]:
  1. všechny náhrady jen v balíčku `cz.ok3nko.pokladna.vyvoj`; `kontrola-prostredi.sh` P8: balíček `…vyvoj` (deklarace i import) jen v `androidApp/src/debug/**` a `androidApp/src/release/**` (tam jen `emptyList()`);
  2. **kontrola dexu v CI** nad release APK (a každou ne-debug variantou): balíček `cz.ok3nko.pokladna.vyvoj` nesmí obsahovat třídy kromě `VyvojovaPlatformaKt` z release sady (`apkanalyzer dex packages`, ověří koder);
  3. **za běhu, typově** (7a, kap. 3.1): `core` pro PRODUKCI odmítne každý trezor s `produkcni = false` – jakákoli paměťová náhrada (i s `podporujeStavRady = true`) produkční DB neotevře;
  4. `require(PLAYGROUND)` a `podporujeStavRady = false` u `VyvojovyTrezor`.
- **[v3] Potvrzení obsluhou:** PIN je volitelný a ve výchozím stavu vypnutý (rozhodnutí UI fáze 4). Potvrzení 2a, pravidla 3 a oprava trezoru proto fungují i bez PINu – obsluha potvrdí dialogem, s PINem jen je-li zapnutý. `core` se nemění: `potvrdCasTelefonu(token)`, `TokenPotvrzeni` (okno 10 min) i `opravTrezor()` PIN nikdy nevyžadovaly; ochranu před omylem nese token a audit.
- **[v3] Přechod:** 7d1 nahradí registraci platformních služeb skutečnými (`zarizeniTrezor(context)`, `systemoveHodiny()`, plánovač), z `vyvojoveModuly()` odebere trezor a hodiny (v debug smí zůstat jen to, co skutečné nemá – jinak `emptyList()`) a P8 i kontrola dexu zůstávají. ViewModely ani `RelacePokladny` se nemění. iOS: náhrady nepotřebuje (7a dodá `NepodporovanyTrezor`, PG trezor nevyžaduje).

---

## 9. Chybové stavy

| Stav | Kde | Reakce | Viditelnost |
|---|---|---|---|
| soubor trezoru vadný | trezor | `Nedostupny(-1002)`, nepřepsat | `TrezorNedostupny`, K5; oprava [fáze 4] |
| I/O trezoru | trezor | `Nedostupny(-1001)` / zápis `false` | audit 1×/24 h, K5 |
| KeyStore přechodně | trezor | `Nedostupny(-1003)` ∈ `prechodneKody` | K5 jen varuje |
| neshoda otisku, `quick_check` selže | 7b | cesta poškození | `Poskozena` |
| neshoda otisku, PG | 7b | odložení | `Poskozena` |
| neshoda otisku, PRODUKCE | 7b | `SchemaNeodpovida`, záznam mimo DB | notifikace (7d2), UI [fáze 4] |
| worker: prostředí nesedí / `Zablokovano` / neznámá třída / výjimka v továrně | 7d2 | `NoOpWorker` nebo `failure()` bez I/O | log W |
| worker: `ChybaIo` | 7d2 | `retry()`; v PRODUKCI s `cekaPriznak` notifikace | log |
| worker: `Limit`, `Chyba` | 7d2 | plán 30 s | log |
| `naplanuj` selže | 7d1/7d2 | catch + log; časovač běží dál | – |
| notifikace bez oprávnění | 7d2 | nic | log I |
| jiný než hlavní proces | 7d2 | nic se nespustí | log W |
| PRODUKCE na iOS | 7d1 | `NepovolenaDb` | log |

---

## 10. Bezpečnost (vstupy pro `bezpecak`)

| # | Hrozba | Opatření | Zbytek |
|---|---|---|---|
| H-T1 | úprava souboru trezoru | `noBackupFilesDir`, release není `debuggable`, mimo zálohu a D2D; součet jen proti poškození | root (U7) |
| H-T2 | přepsání dobrých dat po přechodné chybě | nečitelné se nepřepisuje; oprava jen výslovně, opětovné ověření pod zámkem, audit s výsledkem | – |
| H-T3 | `deleteEntry` smaže klíč certifikátu | jen aliasy podle regexu značky; test, že alias certifikátu přežije | – |
| H-S1 | pozměněné schéma | otisk ze syrového textu, i před migrací; fail-closed bez zápisu | root vrátí objekt ve stejném znění |
| H-W1 | podvržená práce (jiné prostředí) | prostředí z `povoleneDb`, vstup jen porovnán | root |
| H-W2 | obejití továrny | nikdy `null`, celé v `try`, `NoOpWorker` i v `Zablokovano` s persistovanými úlohami | – |
| H-R1 | podvržený broadcast změny času | `RECEIVER_NOT_EXPORTED`, chráněné broadcasty, extras se nečtou | – |
| H-N1 | únik údajů notifikací | bez částek, čísel, EIČ | – |
| H-P1 | druhý proces | CI M2, kontrola za běhu | – |
| H-B1 | záloha/D2D/cross-platform vynese nebo **obnoví** data | `noBackupFilesDir`, 3 sekce pravidel, restricted backup mode, CI M1/M7, R-9 | – |
| H-C1 | MITM s uživatelskou CA | NSC, R-8 s pozitivní kontrolou | – |
| H-E1 | exportované komponenty | M4 přesné dvojice; odebrán `DiagnosticsReceiver`, `SystemForegroundService` | – |
| H-D1 | nové závislosti | review, ruční kontrola metadat (TOFU), `strictly` `androidx.sqlite`, Renovate bez automerge | – |
| H-L1 | únik v logu | `simpleName`, sanitované názvy objektů, booleany sítě | – |

---

## 11. Testy

### 11.1 Na zařízení (Motorola moto g06 Android 15 / API 35, emulátor `Pokladna_API_31`)

| Sada | Test | Ověřuje | Merge |
|---|---|---|---|
| `:core:connectedAndroidDeviceTest` (7a) | `AndroidTrezorKontraktTest : ZarizeniTrezorKontrakt` | smlouva `24` kap. 2.2; `novy()` smaže všechny `eet-instalace-*` testovacího balíčku i adresář trezoru [OP-15] | **[MERGE 7a]** oba |
| | `AndroidTrezorDoplnekTest` | vadný soubor (součet, hlavička, > 27, duplicita, 16 KiB) → `-1002` a soubor **bajtově beze změny** po zápisech; `.tmp`; 8 vláken × 50 zápisů; nová instance čte totéž; prostředí oddělená; 2 aliasy → nejnovější; **alias certifikátu `eet-pg-…` přežije `ulozZnackuInstalace`** [BZ-6]; `odlozVadnyStav`: přejmenuje, nesmaže, existující cíl → přípona, platný soubor → `false` [BZ-7]; žádná metoda nehází | **[MERGE 7a]** oba |
| | `SystemoveHodinyAndroidTest` | kap. 4.2 | **[MERGE 7a]** oba |
| | `SpanekHodinTest` (opt-in) | kap. 4.2 | Motorola; výsledek do `09`, příznak zůstává `false` (Q5 B) |
| | `OtiskSchematuTest`, `OtiskMigraceTest` (`commonTest`) (7b) | otisk na SQLite 3.32 a 3.4x | **[MERGE 7b]** oba |
| | `MereniProdejeTest` (opt-in `mereni=1`) | `25` kap. 11: roční a pětiletý vzorek, p50/p95/max `prodejHotove`, první prodej se skutečným trezorem (`TestPlatforma.trezor()`), „potvrzení času před rokem“. **Stav 7a: zatím kostra** (první prodej, p50/p95/max na prázdné PRODUKČNÍ DB); roční/pětiletý vzorek a „potvrzení času před rokem“ zbývají (otevřená položka) | výsledek do `09` |
| `:shared:connectedAndroidDeviceTest` (7d2, nové) | `WorkerFactoryTest` | `Zablokovano` → `NoOpWorker` pro každou třídu (i interní knihovny), `failure`, **soubor DB nevznikne**; výjimka v grafu → `NoOpWorker`; nikdy `null` | **[MERGE 7d2]** |
| | `ZablokovanoPersistovanaPraceTest` | persistovaná `eet-doslani` + graf `Zablokovano` → `NoOpWorker`, DB nevznikne [BZ-8] | **[MERGE 7d2]** |
| | `DoslaniWorkerTest` | prostředí nesedí → `failure` bez I/O; DB chybí → `success`, nevznikne; PG s `CEKA` a **fake odesílačem** (nikdy skutečná síť) → `zpracuj(PLAN)`; `Limit` → plán 30 s; `ChybaIo` → `retry` | **[MERGE 7d2]** |
| | `PlanovacWorkManagerTest` | slot `REPLACE`, `KEEP` při startu, **souběh `eet-doslani` + `eet-sit` + `eet-pojistka`: doběhnutí SIT/pojistky nezruší běžící doslání** [OP-1a], odložený plán se zapíše po doběhnutí slotu, `ON_STOP` s čekajícími → plán ≤ 60 s [EET-1] | **[MERGE 7d2]** |
| | `UpozorneniWorkerTest` | stejný `cas` → nepřeplánuje ani nezruší běžícího; nový proces s `hraniceUpozorneni = null` → bez opakování; `OdlozeneDb` → notifikace; prostředí nesedí → `failure` bez DB i notifikace; text bez částek a EIČ; `zrusUpozorneni` zruší zobrazenou | **[MERGE 7d2]** |
| | `RelaceDbZarizeniTest` | worker a UI dostanou stejnou instanci `PokladnaCore` [EET-6] | – |
| | `SitCallbackTest` | přechody validovaná/blokovaná, první callback, limit 30 s | – |

Testy 7d2 používají `WorkManagerTestInitHelper` – v testovacím balíčku `shared` neběží `PokladnaApplication` ani skutečný WorkManager.

### 11.2 JVM, host, iOS simulátor

| Sada | Test | Ověřuje |
|---|---|---|
| `:core:jvmTest` + iOS (7a) | `OpravaTrezoruTest` | opětovné čtení, `NeniCo` pro jiné kódy a PG, audit s výsledkem i při selhání, K5 bez `op=OPRAVA` |
| | `StavCasuFlowTest` | `monoNespolehlive` |
| | `OtevreniNeprodukcniTrezorTest` | PRODUKCE + trezor s `produkcni = false` → odmítnuto bez I/O, žádný soubor; PG → projde [O-8a-2] |
| iOS (7a, 7d1) | `NepodporovanyTrezorTest`, `ProdukceNaPlatformeTest` | kap. 3.7; PRODUKCE prodej `TREZOR_BEZ_PODPORY`, `RelaceDb` PRODUKCI neotevře |
| `:core:jvmTest` (7b) | `OtiskVydaneTest`, `OtiskReprodukceTest` | `OTISKY ⊇ OTISKY_VYDANE`, vydané neprázdné; `OTISKY == reprodukce` (kap. 5.6) |
| `commonTest` (7b) | `SchemaNeodpovidaTest` | `DROP TRIGGER`, trigger navíc, změněné `WHEN`, změna jen v bílých znacích, `DROP INDEX`, tabulka/pohled navíc → PRODUKCE `SchemaNeodpovida` (soubor bajtově beze změny, žádná `udalost`, driver zavřen, záznam neshody), PG → odložení; poškozená stránka `sqlite_master` → `Poskozena`; kontrola před migrací; `android_metadata`, `sqlite_stat1` ignorovány; log bez SQL, sanitované názvy; záznam neshody: výpis odložených, snímků, `nactiVolbuZ`, úklid a `PredkontrolaDb` ho neberou za DB ani neznámý soubor, vadný/obří obsah bez výjimky, jeho existence neotevře DB ani nepřeskočí kontrolu [BZ-19] |
| `:shared:testAndroidHostTest` + iOS (7d1) | `PlanovacPoprediTest` | virtuální čas: slot, jen v popředí, ON_STOP předá zbytek (≤ 60 s při čekajících), ON_START → `POPREDI` jen odemčeno, výjimka `spust` neshodí smyčku |
| | `PlanovacOdesilaniImplTest`, `RelaceDbTest` | rezerva 60 s; nepovolená DB bez I/O; start procesu bez UI nezaloží DB ani v PG [BZ-20]; `poPrvnimPopredi` (PG `ZALOZIT`, PRODUKCE `NEZAKLADAT`, `START`); `RelacePokladny` bez platformních služeb → `Chyba(BezPlatformy)` bez I/O (kap. 8a); `Neaktivni(CHYBA)` → znovuotevření s limitem; log bez `message` |
| | `ModulyProstrediTest`, `PojistkaProstrediTest`, `KoinVerifyTest` | `OtevreniParametry` jen z `povoleneDb`; `Zablokovano` bez `RelaceDb`/plánovače/`ZarizeniTrezor`; graf `Povoleno` má v debug i release všechny služby (`get()`) [O-8a-1, O-8a-4] |
| `:shared:testAndroidHostTest` (7d2) | `JeHlavniProcesTest`, `SpoustecZVstupuTest` | čisté funkce |
| `tools/ci` | `kontrola-manifestu.sh --samotest` (7c), `kontrola-sql.sh --samotest` (7a) | M1–M9 včetně obejití; Z12 výjimky vázané na cestu a regex |

### 11.3 CI

7c: `kontrola-manifestu.sh` nad debug a release APK (`--aab` lokálně/autor). 7a/7b: `:core:jvmTest`, kompilace `androidDeviceTest`. 7d1: `:shared:testAndroidHostTest`. 7d2: `:shared:compileAndroidDeviceTest`. Testy na zařízení lokálně (`30`).

### 11.4 Ruční scénáře

| # | Scénář | Postup | Očekáváno | Zařízení, merge |
|---|---|---|---|---|
| R-1 | Doze | `dumpsys battery unplug`; `dumpsys deviceidle force-idle`; `unforce`; `battery reset` | doslání v okně údržby / po `unforce` | Motorola, informativní |
| R-2 | standby bucket | `am set-standby-bucket … rare`, `restricted`, `active` | zpožděné, ne ztracené | Motorola, informativní |
| R-3 | zabití procesu | na pozadí `am kill cz.ok3nko.pokladna.debug` | plán proběhne | Motorola, **[MERGE 7d2]** |
| R-4 | force-stop | `am force-stop …`, čekat přes plán, otevřít | nic do otevření; po otevření `START` odešle | Motorola, **[MERGE 7d2]** |
| R-5 | restart | `adb reboot`, odemknout | plán po prvním odemčení | Motorola, **[MERGE 7d2]** |
| R-6 | letadlový režim | `cmd connectivity airplane-mode enable` → prodej → `disable` (v popředí i na pozadí) | `SIT` a doslání do několika s | Motorola + API 31, **[MERGE 7d2]** |
| R-7 | změna času, pásma, data | Nastavení (vypnout automatický čas) | log `prepocitejCas`, `StavCasu` se změní | Motorola + API 31, **[MERGE 7d2]** |
| R-8 | proxy + uživatelská CA | mitmproxy CA jako uživatelská, Wi-Fi proxy; **pozitivní kontrola**: Chrome přes proxy vidí dešifrovaný provoz; aplikace (debug) ověřovací zpráva PG | log mitmproxy `CONNECT pg.trzbyeet.gov.cz:443` + „client does not trust the proxy's certificate“, aplikace `Nedoruceno` se `SSLHandshakeException` [BZ-14] | Motorola, **[MERGE 7c]** |
| R-9 | záloha / D2D | kap. 6.3 | bez dat | API 31 a 37 emulátory (cloud, D2D, `cross-platform-transfer` na 37), cloud i na Motorole; D2D jen emulátory (rozhodnutí autora), **[MERGE 7c]**, opakovat po 7d2 [D3, BZ-18]. **Provedeno 15. 12. 2026 (`09` kap. 8b):** cloud ✅ na API 31 i 37 s pozitivní kontrolou; D2D na emulátorech průkazný jen krok zálohy (obnova `-1000`); Motorola – záloha v systému vypnutá, cloud test nelze bezpečně provést |
| R-10 | spánek hodin | `SpanekHodinTest` | kap. 4.2 | Motorola, provést v 7a a zapsat do `09` (příznak až po pilotu, Q5 B) |
| R-11 | testovací upozornění | akce v debug diagnostice | notifikace bez citlivých údajů, pevné ID | Motorola, informativní |
| R-12 | vymazání dat | Nastavení → Vymazat data | aliasy AKS pryč, `Chybi`/onboarding | Motorola, **[MERGE 7d2]** (aplikace trezor používá až s DI) [D3] |
| R-14 | archivace (Android 15) | `pm archive cz.ok3nko.pokladna.debug`, obnovit | značka, klíč a plán zachovány | Motorola, informativní [BZ-15] |

Přesný tvar `cmd connectivity` a `pm archive` ověří tester; záložně ručně v Nastavení. Jeden proces ručně: `adb shell ps -A | grep cz.ok3nko` (jeden řádek).

---

## 12. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Doze/standby/OEM zpozdí doslání i R7 | pojistka 6 h, `START`; [fáze 4] návod k baterii, případně `setAndAllowWhileIdle` |
| R2 | force-stop, hibernace | přijmout [P7-14], [fáze 4] texty a banner |
| R3 | `REPLACE` zruší běžící worker | ochrana jen slotu `eet-doslani`, souběhový test |
| R4 | chybná konstanta otisku zastaví evidenci | test na 3 cílech + migrace ze všech `N.db` + `OTISKY ⊇ vydané`; A vratné aktualizací; cesta ven ve fázi 4 |
| R5 | `Limit`/odchod do pozadí uprostřed dávky | plán ≤ 60 s (shared), návrh doplnit do `core` |
| R6 | expedited kvóta | `RUN_AS_NON_EXPEDITED` |
| R7 | do pilotu 2a a O-C8 neblokují (Q5 B) – špatně nastavené hodiny jen varují | pravidla 1, 3–6 z 5a dál platí; varování; `SpanekHodinTest` jako podklad pro zapnutí po pilotu; kontrola za běhu |
| R8 | závislosti, `androidx.sqlite` | `strictly`, ruční kontrola metadat |
| R9 | Android 16+ zálohovací režim s naší `Application` | `PROPERTY_USE_RESTRICTED_BACKUP_MODE=true`, záloha prázdná |
| R10 | iOS PRODUKCE z Xcode | platformní konstanta + `TREZOR_BEZ_PODPORY` + B-2 |
| R11 | `Q7` bez `casFs` (P7-15) | rozhodne autor |

---

## 13. Rozhodnutí (souhrn)

**Autor rozhodl 15. 12. 2026:** Q1–Q4 A, **Q5 B**, Q6–Q8 A (kap. 14); 7b koder sonnet, tester opus.

| ID | Otázka | Doporučeno | Kdo |
|---|---|---|---|
| P7-1 | rozdělení | A: 7c → 7a → 7b (po `35`) → 7d1 → 7d2 | autor (Q1) |
| P7-2 | plánování a síť (sloučeno s P7-4 z v1) | A: časovač v popředí + WorkManager + expedited `SIT` | autor (Q2) |
| P7-3 | zdroj popředí | `ProcessLifecycleOwner` (Android) + keyguard; iOS kořenový Composable | [D] (přehodnoceno OP-13) |
| P7-5/6 | úložiště stavu řady, vadný soubor | A: soubor + SHA-256, oprava obsluhou s auditem | autor (Q3) |
| P7-7 | umístění | trezor a hodiny v `core` | [D] |
| P7-8 | neshoda otisku [ODCHYLKA] | A: PRODUKCE `SchemaNeodpovida` (+ `quick_check`, záznam, notifikace), PG odložení | autor (Q4) |
| P7-9 | forma otisku | per objekt, syrový text, varianty jen přibývají | [D] |
| P7-10 | příznak spánku | **rozhodnuto B**: `false` do pilotu; test v 7a jen pro záznam | autor (Q5) |
| P7-11 | notifikace v 7d2 | součást Q7 | autor (Q7) |
| P7-12 | iOS mezitím | stub + platformní konstanta | [D] |
| P7-13 | UI požadavky → fáze 4 | součást Q7 | autor (Q7) |
| P7-14 | zbytkové riziko force-stop / hibernace | A: přijmout + opatření fáze 4 | autor (Q8) |
| P7-15 (Q7-1) | Q7 bez načteného času FS | A: zapsat neúplnost a pokračovat | autor (Q6) |

---

## 14. Otázky pro autora

Doporučená varianta je první. **Autor rozhodl 15. 12. 2026** (u každé otázky „Rozhodnuto“); všude A kromě **Q5 = B**.

**Q1 (P7-1) – Na kolik PR rozdělit práci na pozadí a platformní služby Androidu?** – **Rozhodnuto: A** (5 PR v pořadí 7c → 7a → 7b → 7d1 → 7d2).
- **A (doporučeno): pět menších PR** – ochrana dat hned; pak trezor a hodiny; potom otisk databáze (až po PR se schématem uzávěrky a exportu); nakonec práce na pozadí ve dvou krocích (společný kód, pak Android). Malé diffy, spolehlivé review.
- B: tři PR – ochrana dat, jádro (`core`), aplikace (`shared`). Méně režie, větší diffy (aplikace ~2 200 řádků).
- C: jeden PR (~4 000 řádků). Review by nebylo spolehlivé.

**Q2 (P7-2) – Jak plánovat další pokusy o odeslání tržeb a co dělat po obnovení internetu?** – **Rozhodnuto: A** (časovač + WorkManager + expedited).
- **A (doporučeno): vlastní časovač, dokud je aplikace na obrazovce, WorkManager vždy jako pojistka; po obnovení sítě na pozadí krátká prioritní úloha (expedited).** Přesné, nezávislé na WorkManageru, stejný časovač poslouží iPhonu; bez trvalé notifikace.
- B: totéž, ale po obnovení sítě na pozadí nic zvláštního – počkat na naplánovaný pokus, tj. na konec globálního čekání po výpadku (nejvýš 10 min; delší čekání jednotlivých tržeb, až 1 h, platí v A i B stejně). Jednodušší.
- C: jen WorkManager (bez vlastního časovače). Méně kódu, iPhone bude stejně potřebovat vlastní časovač.

**Q3 (P7-5, P7-6) – Kam na Androidu ukládat stav číselné řady a co dělat, když je ten soubor poškozený?** – **Rozhodnuto: A** (soubor + oprava obsluhou).
- **A (doporučeno): malý soubor mimo zálohy s kontrolním součtem, bez šifrování; poškozený se nepřepisuje, prodej běží (po 72 h se zastaví) a obsluha ho může výslovně „opravit“ – soubor se odloží, nesmaže, zapíše se audit.** Tlačítko ve fázi 4.
- B: jako A, navíc hlídat zmizení souboru (soubor se založí se značkou instalace; chybí-li později → stejný postup jako u poškození). Odhalí smazání, ale přidá falešný poplach po pádu.
- C: HMAC klíčem z AndroidKeyStore – proti rootu nepomůže, klon odhalí už značka; ztráta klíče = nečitelný stav a blokace po 72 h.
- D: jako A, ale poškozený soubor opravit automaticky bez obsluhy (s auditem).

**Q4 (P7-8) – Co když produkční databáze při otevření neodpovídá otisku schématu (chybí nebo přebývá trigger, index…)? Zadání říká „jako poškození“; návrh se od něj odchyluje.** – **Rozhodnuto: A** (neotevřít, upozornit; [ODCHYLKA] schválena autorem).
- **A (doporučeno): nejdřív kontrola integrity – selže-li, jako poškození; jinak databázi neotevřít ani nepřesunout, zapsat záznam mimo databázi a ukázat notifikaci „evidence neběží“; v playgroundu odložit jako poškozenou.** Chyba v aplikaci se opraví aktualizací bez ztráty dat. Do té doby tato databáze nedosílá (riziko lhůty 48 h, § 20); cesta ven (odložení obsluhou a doslání z odložené databáze) je proto ve fázi 4 podmínkou ostrého provozu.
- B: doslova podle zadání – vždy jako poškození (automaticky odložit, založit novou). Chyba v aplikaci by odložila databázi všem a neodeslané tržby by čekaly na fázi 4.
- C: otevřít jen pro čtení. Fronta stejně musí zapisovat, přínos jen pro export.

**Q5 (P7-10) – Kdy začít věřit, že hodiny Androidu počítají i spánek telefonu (zapnou se blokace prodeje podle času Finanční správy)?** – **Rozhodnuto: B** – příznak zůstane `false` až do pilotu; do té doby odchylka jen varuje, 2a ani O-C8 neblokují. Test spánku na Motorole se v 7a provede a zapíše do `09`; zapnutí je samostatná malá změna po pilotu (`12`).
- **A (doporučeno): hned v PR 7a po ručním testu na Motorole (telefon zamčený ≥ 30 min, odchylka ≤ 1 s).** Dokumentované chování Androidu, za běhu ho hlídá i kontrola každým měřením. V produkci se odchylka měří jen z odpovědí s ověřeným podpisem, takže do fáze 5 se blokace projeví jen v playgroundu (debug).
- B: až po pilotu. Do té doby odchylka hodin od FS jen varuje.

**Q6 (P7-15, Q7-1 z `25`) – Smí se zapsat stisk „Zaplaceno“ po restartu číselné řady, když nejde přečíst trezor (není známý čas ověřený FS, takže se vynechá kontrola, že hodiny telefonu nejsou za posledním časem potvrzeným FS)?** – **Rozhodnuto: A** („neúplná kontrola hodin“ v auditu; 7a, bez změny DDL).
- **A (doporučeno): ano, ale do záznamu stisku a auditu zapsat „neúplná kontrola hodin“ (změna `core` v PR 7a, bez změny schématu – jinak opus a před otiskem).** Platba už proběhla a blokace by evidenci jen posunula (§ 16); v PRODUKCI se čas FS do fáze 5 stejně nezapisuje, takže tato kontrola dnes nic nekontroluje.
- B: zablokovat, dokud trezor nejde přečíst. Přísnější, ale zastaví evidenci už zaplacené tržby.
- C: ponechat beze změny a vrátit se k tomu ve fázi 5 (s ověřeným podpisem odpovědi).

**Q7 (P7-11, P7-13) – Které uživatelské části patří do PR 7 a které až do fáze 4 (MVP)?** – **Rozhodnuto: A** (v PR 7 jen notifikace).
- **A (doporučeno): v PR 7 jen notifikace (tržby čekají déle než 24 h, evidence neběží) bez žádosti o oprávnění; obrazovky a dialogy (potvrzení odchylky hodin obsluhou, texty k varování FS 5, odložení databáze obsluhou, oprava trezoru, žádost o oprávnění) ve fázi 4.** Produkční databáze do onboardingu (fáze 4) stejně nevznikne, takže bez UI nic nechybí.
- B: všechno včetně notifikací až ve fázi 4. Méně práce teď, plánovač upozornění zůstane neověřený.
- C: do PR 7 i minimální UI pro odložení databáze a opravu trezoru. PR 7 se zvětší o UI a designéra.

**Q8 (P7-14) – Přijímáte zbytkové riziko, že po vynuceném ukončení aplikace (nebo po jejím uspání systémem po měsících nepoužívání) Android nespustí doslání ani upozornění, dokud aplikaci někdo neotevře?** – **Rozhodnuto: A** (přijmout, vysvětlit ve fázi 4).
- **A (doporučeno): přijmout; ve fázi 4 přidat vysvětlení v onboardingu a po spuštění upozornit, pokud byla aplikace naposledy ukončena vynuceně a čekají tržby.** Technicky to obejít nejde.
- B: přijmout bez dalších opatření.
- C: nepřijmout – před ostrým provozem hledat jiné řešení (žádné spolehlivé není známé; ani služba v popředí po vynuceném ukončení neběží).

---

## 15. Dopady na ostatní dokumenty (pro dokumentaristu)

| Dokument | Co změnit | Kdy |
|---|---|---|
| `12` fáze 3 | řádek PR 7 rozdělit na 7c, 7a, 7b, 7d1, 7d2 (odkaz `32`, rozhodnutí Q1–Q8); ř. 65 → 7a; ř. 71–72 → 7c (iOS → „iOS release“); Q7-1 (P7-15) = A; u PR 8 (ř. 73) a 7a: „`monotonicVcetneSpanku` zůstává `false` (Q5 B), test spánku jen pro záznam“ | po schválení |
| `12` fáze 6 / „po pilotu“ | **nová položka:** zapnout `monotonicVcetneSpanku` na Androidu (`SPANEK_OVEREN_ANDROID = true`) podle výsledku `SpanekHodinTest` v `09`; tím začnou blokovat 2a a O-C8 (`29`); malá samostatná změna s kontrolor-eet | po schválení |
| `12` fáze 4 | `POST_NOTIFICATIONS`, ukazatel R7 (podmínka fáze 4); UI „evidence neběží“; odložení obsluhou (`ChybaIo(cekaPriznak)`, `PoskozeniNepotvrzeno(true)`, `SchemaNeodpovida`) → doslání z odložené DB (O14) – **podmínka ostrého provozu** [EET-3]; oprava trezoru a potvrzení 2a/pravidla 3 potvrzením obsluhou (dialog; PIN, je-li zapnutý – ve výchozím stavu vypnutý), D8, H10, nápověda; texty o force-stop/hibernaci a baterii, banner z `getHistoricalProcessExitReasons`; úvaha `manageSpaceActivity`; plán upozornění i z odložených DB; druhá notifikace 48 h; `setAndAllowWhileIdle` při zpoždění R7 | po schválení |
| `12` „iOS release“ | kap. 3.7, 8.2 a 0.3: trezor + kontrakt na iPhonu, hodiny s příznakem, BGTask, `NWPathMonitor`, ochrana souborů DB, snímků a příznaku, `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace`, ATS/`plutil`, entitlements v `check-bundle-id.sh`, `chranenaDataDostupna`, `PRIVACY.md` na iPhonu, `teamId` v `data_extraction_rules`, přepnutí `PRODUKCE_POVOLENA_NA_PLATFORME` s bezpecakem | po schválení |
| `00` | řádek `32` | po schválení |
| `11` | `:shared:connectedAndroidDeviceTest`, `SpanekHodinTest` (argumenty), `kontrola-manifestu.sh` (`--aab`), skripty bmgr, příkazy R-1–R-14; Z12 výjimky (trezor, `OmezeniNotifikaci`); **generátor otisku** (`POKLADNA_OTISK_ZAPIS=1 … --tests '*OtiskSchematuGenerator*'`) vedle `generateCommonMainPokladnaDbSchema` s pravidly kap. 5.4 (každý PR měnící `.sq`/`.sqm`; nikdy v CI; nemění množinu objektů; dump `N.sql` k `N.db`; vazba změn a tagů v CI); `SpanekHodinTest` jen pro záznam (Q5 B); **„dokud v1 není zmrazená, změna DDL v1 skončí v PG odložením DB, v PRODUKCI `SchemaNeodpovida` (pomůže vymazání dat)“** [OP-7] | s PR |
| `33` (UI fáze 4) | UI používá jen `RelacePokladny`/`StavRelace` a API `core` podle kap. 8a; vývojové náhrady jen v `androidApp/src/debug` v balíčku `cz.ok3nko.pokladna.vyvoj` přes `vyvojoveModuly()` (release `emptyList()`), jen v grafu `Povoleno`; případné založení `RelacePokladny.kt`/dočasného `ModulyProstredi.kt` doslova podle 8a.1/8a.2 (kdo dřív, druhý jen rozšíří); nové API „odložení DB obsluhou“ navrhne `33`; potvrzení 2a, pravidla 3 a opravy trezoru = potvrzení obsluhou (dialog; PIN, je-li zapnutý – výchozí vypnutý), `core` PIN nevyžaduje; zvážit, zda audit `potvrzeno;…` má nést, zda byl PIN použit (změna jen v `AuditProdeje`, bez DDL) | při psaní `33` |
| `35` (schéma, uzávěrka, export) | 7b až po merge PR z `35`; otisk zahrne jeho tabulky; PR z `35` (a každý další měnící schéma) spustí generátor otisku, jakmile 7b existuje | při psaní `35` |
| `15`, `30` | podmínka merge PR měnících schéma: `OtiskSchematuTest` + `OtiskMigraceTest` na API 31 [EET-3]; testy na zařízení jen v knihovnách (`androidApp` by smazal debug data) [OP-4] | po merge 7b, 7d2 |
| `16` | 3.4: `SystemoveHodiny` (Android příznak `false` do pilotu), trezor Android, kódy, `odlozVadnyStav`, `produkcni`, `Konektivita` zrušit; 3.5: odmítnutí neprodukčního trezoru pro PRODUKCI; 3.5: kroky otisku (před migrací, 6c); 5.12 → `32`; 11: hrozby kap. 10 | po merge |
| `17` | doslání po obnovení sítě (`SIT`, 30 s), force-stop/hibernace zastaví doslání do otevření; kap. 1 (hodiny): odchylka od FS do pilotu jen varuje (Q5 B) | po merge 7a, 7d2 |
| `21` | checklist: `kontrola-manifestu.sh --aab` nad podepsaným AAB, volání v `build-release.sh` (doplněno 25. 12. 2026) [BZ-3]; `build-apks` jen ladicím/testovacím klíčem, nikdy produkčním, heslo nikdy v argumentech [BZ-22]; při vydání `OTISKY_VYDANE[v] := OTISKY[v]` z commitu tagu (`OtiskSchematuVydane.kt`) a volání `tools/ci/kontrola-otisku.sh` v release skriptu (7b, kap. 5.6) | po merge 7c |
| `22` | 2.1/4: `SchemaNeodpovida`, záznam neshody (vedle DB vznikne jeden soubor `NeshodaSchematu`, DB beze změny) [BZ-19]; 15: řádky PR 7 → splněno / fáze 4 / iOS release; brána „žádná produkční DB před PR 7“ padá po merge 7a, 7c, 7d2 [OP-16] | po merge 7b, 7d2 |
| `24` | 2.2: Android úložiště, kódy, regex mazání, vlastnost `produkcni` (PRODUKCE jen s produkčním trezorem); 14: řádky PR 7 splněny | po merge 7a |
| `25` | 11: `MereniProdejeTest` (7a: kostra, vzorky zbývají); 17: řádek „PR 7 (Q7-1)“ podle Q6 (kap. 3.10) | po merge 7a |
| `27` | 2.4: továrna, `KEEP`, `logovaniProcesu`; 2.4: `vyvojoveModuly()` jen ve větvi `Povoleno`; 4.3: pravidlo P8 (balíček `cz.ok3nko.pokladna.vyvoj` jen v `androidApp/src/{debug,release}`); 4.4: M1–M10, AAB přes `--aab`, kontrola dexu každé ne-debug varianty (balíček `…vyvoj` bez náhrad) v CI | po merge 7c, 7d1, 7d2 |
| `28` | 2.2 `Hodiny` splněno; 7.3 tabulka spouštěčů (kap. 7.3), KDoc `naplanuj` (`Fronta.kt`); 7.4/8.2 plán upozornění i při odložených DB [EET-2]; návrh `naplanuj` při `Limit` v `FrontaEet` [OP-2]; R10 uzavřeno | po merge 7d2 |
| `29` | 11 splněno (7a, 7d2), zbytek fáze 4; kap. 11/19: „PIN u 2a vynucuje `shared`“ → „potvrzení obsluhou (dialog; PIN, je-li zapnutý – výchozí vypnutý)“; `core` beze změny (`TokenPotvrzeni`, `potvrdCasTelefonu(token)`, okno 10 min, audit `potvrzeno;…` PIN nikdy nevyžadovaly); text „hodiny telefonu jsou správné, čas FS ne“ platí pro dialog i PIN; kap. 2.3/4.1/11: příznak spánku na Androidu zůstává `false` až do pilotu (Q5 B), 2a a O-C8 do té doby jen varují; test spánku proveden (odkaz `09`) | po merge 7a |
| `19` | 5: NSC hotovo; S10 Android (R-8) | po 7c |
| `09` | S10, S11, spánek hodin, `MereniProdejeTest`, R-scénáře | po ručních testech |
| `08` | stack: WorkManager 2.12.0, `lifecycle-process` výslovně | po merge 7d2 |
| `14` | CI job `kontrola-manifestu.sh` | po merge 7c |
| `PRIVACY.md` | datum ověření; notifikace bez osobních údajů; WorkManager neukládá osobní údaje | po 7c a 7d2 |
| `SECURITY.md` | kontrolní bod: povolení PRODUKCE na iOS jen s bezpecakem [BZ-16] | s 7d1 |
| 7d2 (z review 7b) | notifikace „evidence neběží“ při `SchemaNeodpovida` (PRODUKCE) z workeru i pojistky, 1×/24 h; při neotevřitelné DB odhad stáří R7 z `cas` záznamu neshody; notifikovat i dlouhotrvající `ChybaIo` bez `cekaPriznak` | s 7d2 |
| fáze 4 (z review 7b, podmínka ostrého provozu) | odložení obsluhou + doslání z odložené DB (O14); pravidlo „notifikace 24 h se nezruší, dokud jsou odložené DB s `CEKA`“ rozšířit i na `SchemaNeodpovida`; doslání z DB s neshodou schématu odesílá přesně uložená `Data` bez reserializace a ověří konzistenci s PKP/BKP, jinak zásah; odložené DB otevírané jen pro čtení (O14, export) před čtením ověří otisk; vlastní text UI pro `SchemaNeodpovida` (dnes `OBECNA`) | při fázi 4 |
| před první `.sqm` | `OtiskMigraceTest` na API 31/35 a iOS; v pravidlech migrací (`16`/`13`) doplnit „bez `ALTER TABLE … RENAME`“ (přepis `sql` se liší mezi verzemi SQLite) | před první `.sqm` |
| `12`, `16`, `22`, `21`, `15`/`30` | promítne řídicí session/dokumentarista po merge 7b (zde neměněno): `12` odškrtnutí 7b, `16` kroky otisku a kap. 5.6, `22` `SchemaNeodpovida`, `21` aktualizace `OtiskSchematuVydane.kt` a volání `kontrola-otisku.sh` v release skriptu, `15`/`30` podmínka merge | po merge 7b |
| `CLAUDE.md` | beze změny | – |

---

## 16. Otevřené položky (ověří koder/tester)

- **O-1** (vyřešeno BZ-5): `cross-platform-transfer` přidán; zbývá ověřit, že parser API 31 sekci ignoruje (R-9).
- **O-2** (ověřeno bezpecakem): vymazání dat maže namespace AKS; potvrdí R-12.
- **O-3** (uzavřeno BZ-21): na API 31+ WorkManager FGS ani `getForegroundInfo` nepoužije; hlídá M10. Limit běhu expedited zvolen 2 min.
- **O-4** (ověřeno bezpecakem): chráněné broadcasty času s `NOT_EXPORTED`; potvrdí R-7.
- **O-5** `aapt2 dump xmltree` u zkompilovaných `res/xml` a `bundletool build-apks --mode=universal` s testovacím klíčem.
- **O-6** textová shoda `sqlite_master` na JVM, API 31, iOS (`OtiskSchematuTest`); JVM a iOS ověřeno, API 31 zbývá (emulátor dosud neběžel, 5.6).
- **O-7** (vyřešeno v 7b): `OtiskMigraceTest` staví starou DB z `N.sql` (5.6).
- **O-8** (uzavřeno BZ-17): `android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE`, kap. 6.1.
- **O-9** (vyřešeno v 7b, rozhodnutí autora 16. 12. 2026, varianta A): audit po nápravě = vlastní typ `NESHODA_SCHEMATU` s detailem `rozdilu=<n>;zjisteno=<cas>` (5.6).

---

## 17. Vypořádání review (kolo 1)

### 17.1 Oponent

| Nález | Řešení / kam |
|---|---|
| OP-1a souběžné workery a ochrana `REPLACE` | ochrana jen slotu `eet-doslani-<p>`, atomicky pod zámkem, souběhový test (7.4, 11.1) |
| OP-1b `eet-upozorneni` ruší sám sebe, opakuje se | stejný `cas` → nic, ochrana běžícího, pevné ID, 1× za hranici / 24 h, test (7.8, 11.1) |
| OP-2 `Limit` nikdo nepřeplánuje | worker při `Limit`/`Chyba` plán 30 s; návrh do `core` jako Dopad `28` (7.2, 7.4, 15) |
| OP-3 DB při startu nikdo neotevírá | `RelaceDb.poStartu`: PG `ZALOZIT`, PRODUKCE `NEZAKLADAT`, `START` (8.1) |
| OP-4 testy v `androidApp` neproveditelné, smazaly by data | testy v `:shared:connectedAndroidDeviceTest`; `androidApp` bez instrumentace; jeden proces CI + čistá funkce + ruční kontrola (2, 11) |
| OP-5 `SpanekHodinTest` ztratí data fáze 1; API | hodnoty argumentem; Motorola API 35, emulátor API 31 (4.2) |
| OP-6 Q7-1 z `25` kap. 17 | otázka Q6 (P7-15), Dopady `12`, `25` |
| OP-7 neoznačená odchylka od „jako poškození“ | [ODCHYLKA] v 5.5 a Q4; `quick_check` při neshodě; záznam mimo DB; notifikace z workeru (7.8); PG odložení; poznámka do `11` |
| OP-8 otisk migrací jen na JVM, množina, „přesně“ | `OtiskMigraceTest` na všech cílech, `OtiskVydaneTest`, výpis jen chybějících variant, definice shody (5.2, 5.4) |
| OP-9 ruční scénáře bez podmínek merge; R-11 | sloupec zařízení/merge (11.4); R-9 opakovat; R-11 → `UpozorneniWorkerTest` + akce v diagnostice; „otestovaný“ zmírněno (7.8) |
| OP-10 zastaralý základ | 0.4, 0.5, 3.9 podle `c3296e2` |
| OP-11 první callback offline | ignorovat jen při validaci už při registraci (7.5) |
| OP-12 obsah sloučeného manifestu, DB WorkManageru | 0.4, M4/M8, 6.1 |
| OP-13 `lifecycle-process` už v grafu | P7-3 přehodnoceno na `ProcessLifecycleOwner` (7.3) |
| OP-14 `opravTrezor` | bez tlačítka v debug, opětovné čtení pod zámkem, audit s výsledkem (3.4) |
| OP-15 aliasy s prefixem testu | `novy()` maže vše testovacího balíčku (11.1) |
| OP-16 iOS release položky, `logovaniProcesu`, brána `22` | 0.3, 0.5, 7.9, Dopady |
| OP-17 opus pro 7b, kontrolor-eet, rozdělení 7d | 7b sonnet + tester opus (výjimka autorem), krátké review kontrolor-eet; 7d1/7d2 (1) |
| OP-18 otázky autorovi | P7-13 a force-stop autorovi (Q7, Q8), Q6 nová, P7-8 s [ODCHYLKA]; otázky sloučeny na 8 (14) |

### 17.2 Bezpecak

| Nález | Řešení / kam |
|---|---|
| BZ-1 oprávnění WorkManageru, allowlist/denylist | `tools:node="remove"` `FOREGROUND_SERVICE`, `SystemForegroundService`; M8 výslovně v 7c (6.1, 6.2) |
| BZ-2 M4 přesné dvojice, `DiagnosticsReceiver` | M4/M5; receiver odebrán v obou buildech; R-13 zrušen (6.1, 6.2) |
| BZ-3 AAB | `--aab` (bundletool); Dopad `21`, `build-release.sh` (6.2, 15) |
| BZ-4 skripty bmgr, kritéria | 6.3 |
| BZ-5 `cross-platform-transfer` | třetí sekce s `platform-specific-params`, M7, ověření na API 31 (6.1) |
| BZ-6 `deleteEntry` jen regex značky | 3.2, test 11.1, výjimka Z12 s regexem |
| BZ-7 `odlozVadnyStav` pod zámkem, cíl, zámek na cestu, release UI | 3.3, 3.4 |
| BZ-8 WorkManager se v `Zablokovano` inicializuje; továrna v `try`; testy; `valueOf` | 7.4, 11.1 |
| BZ-9 logy | 5.3, 7.4, 7.5, 7.9 |
| BZ-10 syrový text, kontrola před migrací, `sqliteKod` | 5.2, 5.3 |
| BZ-11 rozkmitaná síť | 1× za 30 s, sjednoceno s EET-7 (7.5) |
| BZ-12 závislosti | 7.4 |
| BZ-13 M1 rozšířit, restricted backup mode, M9 | 6.1, 6.2 |
| BZ-14 R-8 pozitivní kontrola | 11.4 |
| BZ-15 archivace | R-14, 3.5 |
| BZ-16 iOS konstanta, SECURITY, iOS release | 3.7, 8.2, Dopady |
| Stanoviska (P7-5 A, volitelná `KOD_TREZOR_CHYBI`, P7-6 A s BZ-7) | Q3 varianty A a B |

### 17.3 Kontrolor-eet

| Nález | Řešení / kam |
|---|---|
| EET-1 `Limit` a `ON_STOP` uprostřed dávky | plán ≤ 60 s, test (7.1, 7.2, 11.1); sloučeno s OP-2 |
| EET-2 upozornění při odložených DB | worker i pojistka notifikují při `OdlozeneDb`; plán v `core` jako Dopad `28`, `12` (7.8, 15) |
| EET-3 migrační otisk na API 31; cesta ven | podmínka merge PR se změnou schématu (5.4, Dopady `15`/`30`); cesta ven ve fázi 4 jako podmínka ostrého provozu (5.5, Dopady `12`) |
| EET-4 force-stop, hibernace, vymazání dat | 7.6; otázka Q8; fáze 4 (banner, `manageSpaceActivity`) |
| EET-5 R7 v Doze, změna času, zrušení, 48 h | 7.8, 4.4; fáze 4 |
| EET-6 stejná instance, `Neaktivni(CHYBA)` | 8.1, test 11.1 |
| EET-7 KDoc `naplanuj`, „≤ 10 min“, limit SIT | 3.9, 7.3, 7.5, Dopad `28` |
| EET-8 = OP-10; kritérium spánku; B-2 | 4.2 sjednoceno s KDoc a `29`; věta o B-2 v hlavičce |
| Stanoviska (P7-2 A, P7-4 A, P7-8 A, P7-10 A, P7-11 A) | promítnuto do doporučení Q2, Q4, Q5, Q7 |

### 17.4 Vypořádání review (kolo 2)

Verdikty: oponent „schválit“, kontrolor-eet „schválit“, bezpecak „schválit po BZ-17“.

| Nález | Řešení / kam |
|---|---|
| BZ-17 název vlastnosti zálohovacího režimu | `android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE` = `true` s odůvodněním, ne jediná ochrana; M1 přesný název a hodnota; O-8 uzavřeno (6.1, 6.2, 16) |
| BZ-18 `teamId` | zástupná `ZZZZZZZZZZ` [ODCHYLKA 7c, AAPT2 převádí číselný řetězec na int] jako konstanta M7, `platform-specific-params` nevynechávat, R-9 na API 37 (36.1 samostatně neověřeno) (6.1, 6.2, 11.4) |
| BZ-19, oponent D5 záznam neshody | vlastní `NazevSouboru.NeshodaSchematu`, testy výpisů, nedůvěryhodné čtení, existence nic nepovoluje; „nic do DB“ upřesněno; Dopad `22` (5.3, 11.2, 15) |
| BZ-20, oponent D2, kontrolor R2-4 zakládání na pozadí | start procesu DB nezakládá ani neotevírá; `ZALOZIT` (PG) až z prvního ON_START; test (8.1, 11.2) |
| BZ-21 odebrání `SystemForegroundService` | bezpečné na API 31+; zdrojová kontrola M10; O-3 uzavřeno (6.1, 6.2, 16) |
| BZ-22 podpis `build-apks` | jen ladicí/testovací klíč, heslo nikdy v argumentech; Dopad `21` (6.2, 15) |
| BZ-23 Q3 C | přeformulováno (14) |
| D1, R2-2 opakování přímých notifikací, `Ok`/`Chybi` s odloženými | trvalé omezení 1×/24 h pro každý důvod v `noBackupFilesDir/pozadi/notifikace.v1` (výjimka Z12 na přesnou cestu); `zkontroluj` i u `Ok`; `Chybi(odlozene ≠ ∅)` v PRODUKCI notifikuje (7.4, 7.8) |
| D3 R-12, R-9 | R-12 → [MERGE 7d2]; R-9 opakovat po 7d2 (11.4, 6.3) |
| D4 umístění `tools:node="remove"` | manifest `shared/androidMain`; M5 dál nad APK aplikace (6.1, 7.4) |
| D6 Q6 A mění `core` | kap. 3.10 (7a, ověřit triggery a Z17 bez DDL, jinak opus a před 7b); rozsah 0.2; Q6 srozumitelněji (14) |
| D7 souběh na `kontrola-sql.pl` | 7b až po 7a (0.5, 1) |
| R2-1 SIT v okně | odložit na konec okna, nezahazovat (7.5) |
| R2-3 plán po `Limit` | `min(plán core, 30 s)` (7.2, 7.4) |
| R2-5 otázky | Q2 B upřesněno (globální čekání ≤ 10 min, backoff tržeb platí v A i B), Q4 A riziko 48 h a cesta ven jako podmínka ostrého provozu, Q5 A blokace do fáze 5 jen v PG (14) |
| Řídicí session (a) otisk a `35` | rozsah otisku = všechny objekty včetně tabulek z `35`; 7b po merge PR z `35` (5.1, 0.5, 1, Dopad `35`) |
| Řídicí session (b) generátor otisku | `OtiskSchematuGenerator` (jvmTest, `POKLADNA_OTISK_ZAPIS=1`), pravidla zápisu, kdo a kdy, Dopad `11`, `21` (5.4, 15) |
| Řídicí session (c) rozhraní pro UI | nová kap. 8a: `RelacePokladny`/`StavRelace`, zdroje stavů a akcí z `core`, vývojové náhrady jen v `androidApp/src/debug` s P8 a kontrolou dexu, přechod výměnou Koin modulu; Dopady `33`, `27` |

### 17.5 Cílené ověření kap. 8a a 5.4 (oponent, bezpecak) a rozhodnutí autora (v3)

| Nález | Řešení / kam |
|---|---|
| O-8a-1 [DŮL] modul z `src/debug` potřebuje symbol i v release | `vyvojoveModuly()` ve `src/debug` (modul) i `src/release` (`emptyList()`); přidává se jen ve větvi `Povoleno`; test `getOrNull<ZarizeniTrezor>() == null` v `Zablokovano`; build type `initWith(debug)` sadu nezdědí, kontrola dexu nad každou ne-debug variantou (8a.2) |
| O-8a-2 [DŮL] P8 jen na názvy | balíček `cz.ok3nko.pokladna.vyvoj`, kontrola dexu v CI, **typová pojistka `ZarizeniTrezor.produkcni`** – PRODUKCE s neprodukčním trezorem se neotevře (7a; 0.2, 3.1, 8a.2, testy, Dopady `16`, `24`, `27`) |
| O-8a-3 [DROB] `require` v konstruktoru × `getOrNull` | vytvoření služeb v `try` → `Chyba(BezPlatformy)`; prostředí z `OvereneProstredi` (8a.2) |
| O-8a-4 [DROB] tiché vypnutí v release | 7d1 přejde na `get()` + test úplnosti grafu `Povoleno` v obou buildech (8a.2) |
| O-5.4-1 [DŮL] legalizace chybné migrace | generátor nemění množinu objektů; variantu z migrované `N.db` jen po strukturní shodě, jinak chyba (5.4) |
| O-5.4-2 [DROB] vydané verze ručně | vazba na tagy `v*` v CI a release skriptu (5.4) |
| O-5.4-3 [DROB] binární `N.db` | jen přes `generateCommonMainPokladnaDbSchema` + commitnutý dump `N.sql` ověřovaný v CI (5.4) |
| O-5.4-4 [DROB] vazba změn | CI: otisk ⇔ `.sq`/`.sqm`/`N.db`/SQLDelight; varianta k vydané verzi = zdůvodnění + bezpecak (5.4) |
| O-5.4-5 [DROB] generátor v CI | při `CI=true` selže (5.4) |
| Autor Q1–Q4, Q6–Q8 A | kap. 13, 14; [ODCHYLKA] Q4 schválena (5.5) |
| Autor **Q5 B** | příznak spánku `false` do pilotu, test spánku v 7a jen pro záznam; promítnuto v 0.1, 0.2, 4.1, 4.2, 4.5, 11.1, 11.4, 12 (R7), 13, 14, Dopady `12` (nová položka po pilotu), `16`, `17`, `29`, `11` |
| Autor: model 7b | koder sonnet, tester opus; opus jen při změně triggeru/DDL (1) |
| Autor: souběh s UI – **rozhodnuto A** | 8a.2 [v3]: UI session založí `RelacePokladny.kt`, dočasný `ModulyProstredi.kt`, `VyvojovaPlatforma` (debug/release) a pravidlo P8 s kontrolou dexu; 7d1 převezme a rozšíří; nikdy souběžně; Dopad `33` |
| Autor (UI fáze 4): PIN volitelný, výchozí vypnutý | „za PINem“ → „potvrzení obsluhou (PIN, je-li zapnutý)“ v 0.3, 3.4, 4.5, 8a.1, 8a.2, 14 (Q7), Dopady `12`, `29`, `33`; `core` beze změny (token, okno, audit PIN nevyžadují) |

### 17.6 Review implementace 7a

**Testy na zařízení ([MERGE] splněno, podrobně `09` kap. 9):** `:core:connectedAndroidDeviceTest` s konečným kódem (klíč značky HMAC) Motorola 1267/0, emulátor API 31 po rebase na `main` 7a7f83b 1472/0 (kontrakt 13, doplňky 25, hodiny). `SpanekHodinTest` na Motorole PROŠLO (spánek ≈ 8 h 50 min, Δelapsed − Δwall = 0 ms), příznak spánku zůstává `false` (Q5 B). `StavFrontyTest.opakovana8D3` je na API 31 nestabilní i nad čistým `main` (chyba PR 6, mimo 7a).

**Odchylka po review – klíč značky (k potvrzení autorem):** kontrola klíčů K1 zakazuje AES `PURPOSE_ENCRYPT`, proto HMAC-SHA256 `PURPOSE_SIGN` (kap. 3.2); bezpecak doporučil před výjimkou v K1.

| Zdroj | Nález | Řešení |
|---|---|---|
| oponent | `readNBytes` (API 33+) [BLOKUJE] | čtení bez `readNBytes`; odhaleno během testu na emulátoru API 31 |
| oponent | `NonCancellable` / brána | oprava v `NonCancellable` v `brana.operace`; zavřená DB → `Selhalo` |
| oponent | zápis z běhu po opravě | rozhodnutí autora A: maxima z běhu, nikdy z DB (kap. 3.4) |
| oponent | chybějící iOS test | doplněn |
| oponent | `isKeyEntry` | kontrola `isKeyEntry` u značky |
| oponent | limity zámků | `limitCteni` u čtení, přejmenování bez limitu |
| oponent | `bezici.cancel` | ošetřeno |
| oponent | Q6 A druhá cesta | `NEVEROHODNY_CAS` na obou cestách stisku (kap. 3.10) |
| oponent | Z12 | výjimky na přesnou cestu a tvar volání (kap. 3.3) |
| oponent | `SpanekHodinTest` | 4 hodnoty argumentu, neprůkazné případy (kap. 4.2) |
| bezpecak | B-1 `readNBytes` | viz výše (odhaleno během testu na emulátoru API 31) |
| bezpecak | D-1 `exists` → lstat | `readAttributes(NOFOLLOW_LINKS)` |
| bezpecak | D-2 `Throwable` | zachycen, `Nedostupny` |
| bezpecak | D-3 Z12 | viz výše |
| bezpecak | D-4 audit při zavřené DB | oprava při zavřené DB neproběhne; audit vždy po přejmenování |
| bezpecak | D-5 `isKeyEntry` | viz výše |
| bezpecak | D-6 hex bez Locale | opraveno |
| kontrolor-eet | verdikt souhlas | drobnosti: dokumentace Q6 A (kap. 3.10), tahák `17` po Q5 B (řídicí session), test nedoplnění z DB – doplněn |
| tester | K5 z kroku 7 po opravě neuvolněn | `opakujKrok7` |
| tester | přetečení roku času FS | mez na `Long` (kap. 3.3) |
| tester | `Throwable` | viz bezpecak D-2 |
| tester | Z12 | samotest |

Cílené ověření oprav (2 kola):

| Zdroj | Nález | Řešení |
|---|---|---|
| oponent N1, bezpecak N-1 | souběh opravy se zavřením: přejmenování bez auditu | přejmenování i audit v jedné zápisové operaci (kap. 3.4) |
| oponent N2, bezpecak N-2 | přepočet kroku 7 blokoval | běží asynchronně |
| bezpecak N-3, oponent D4 | chybějící testy: symlink, limity, zastaralé čtení | doplněny |
| oponent D1–D3 | `SpanekHodinTest`, `NonCancellable` zámky, K5 po opravě | opraveno |

3. ověření oponentem:

| Zdroj | Nález | Řešení |
|---|---|---|
| oponent R1 | zahození K5 jiného původu | zahazuje se jen `KOD_TREZOR_VADNY`, `uplny` zůstává |
| oponent R2 | snímek, brána | opraveno |
| oponent R3 | přepočet čte KeyStore na zápisovém dispečeru bez limitu | přijato jako známé omezení (kap. 3.4) |
| oponent D1–D5 | drobnosti | opraveny |

### 17.7 Implementace 7d1 (16. 12. 2026)

Zaměření autora 16. 12. 2026: co nejdřív funkční aplikace pro stánkaře, bez teoretických pojistek navíc. Review: oponent a kontrolor-eet nad diffem 7d1 – nic [BLOKUJE] ani [KRITICKÉ]; kontrolor-eet: v souladu s EET (R1, spouštěče, B-2 beze změny, `PokladnaCore.kt` beze změny).

**Odchylky od návrhu (rozhodnuto doporučenou variantou, bez změny chování EET):**

| # | Odchylka | Důvod / dopad |
|---|---|---|
| I-1 | `StavPopredi` Androidu (`ProcessLifecycleOwner` + `KeyguardManager`) už v 7d1, ne v 7d2 | časovač v popředí a první ON_START ho potřebují; 7d1 je tak samostatně funkční (pozadí v 7d1 jen loguje) |
| I-2 | iOS `StavPopredi` = konstanta `Popredi(true, true)` místo kořenového Composable (kap. 8.2) | do [iOS release]; jen PG, klíč `AfterFirstUnlock` nevrací `KLIC_DOCASNE_NEDOSTUPNY` (kontrolor-eet NÍZKÉ) |
| I-3 | vývojové náhrady (`VyvojovyTrezor`, `VyvojoveHodiny`, `VyvojovyPlanovac`) smazány; debug `vyvojoveModuly()` = `emptyList()` | skutečný `AndroidZarizeniTrezor` funguje i pro PG (PG stav řady neřeší); P8 a kontrola dexu zůstávají |
| I-4 | test úplnosti grafu jen v `shared` (`ModulyProstrediTest`), ne v `androidApp` | `:androidApp:testReleaseUnitTest` neexistuje; debug i release přidávají stejně nic (`emptyList()`) |
| I-5 | znovuotevření po `Neaktivni(CHYBA)` (kap. 8.1) neimplementováno | MVP; chyba programu – obnoví se restartem procesu (oponent, kontrolor-eet NÍZKÉ) |
| I-6 | `androidx.startup:startup-runtime` 1.2.0 výslovně v `shared` | `lifecycle-process` v knihovně by jinak vzal 1.1.1 (graf aplikace má 1.2.0); verification-metadata beze změny |
| I-7 | `fun zarizeniTrezor()` v `core/iosMain` (jediná změna `core`) | `NepodporovanyTrezor` je `internal`, `shared` potřebuje veřejnou továrnu |

**REQ 11 (řídicí session, 16. 12. 2026):** `RelacePokladny.znovuOtevrit()` pro tlačítko „Znovu otevřít“ na kartě „Evidence neběží“ (bez restartu aplikace; PG `ZALOZIT`, PRODUKCE `NEZAKLADAT`). V PLAYGROUND po `Poskozena` s dokončeným odložením (neshoda otisku nezmrazené v1, 7b) `RelaceDb` hned založí novou DB a nastaví `StavRelace.Otevreno.novaVyvojovaDb = true` → UI text „vývojová verze schématu – založena nová DB“. Tlačítko a text doplní UI session (soubory obrazovek).

**Doplněno z review:** nezdařené první otevření (přechodná `ChybaIo`, nedostupný trezor) se zopakuje při dalším návratu do popředí; test zapojení `spustPlanovani` → první popředí → otevření; test úplnosti grafu i pro služby brané až při otevření (`UlozisteKlicu`, `StavPopredi`, `PlanovacPozadi`, `PlatformaPozadi`).

**Zapsané nálezy NÍZKÉ (neřešit teď):**

- Souběh rezervy 60 s s odchodem do pozadí může plán pozadí oddálit až o 60 s, tržba se neztratí (oponent N2).
- `odemceno` se čte jen při ON_START; po odemčení otiskem ověřit na Motorole spouštěč v logu (oponent N4).
- Chybí test, že `poNavratu(odemceno = false)` nespustí `POPREDI` (kontrolor-eet).

**Dopady:** `28` kap. 7.3 – `POPREDI` jen při odemčeném telefonu a viditelné aplikaci (EET-7).

### 17.8 Implementace 7d2 (16. 12. 2026)

Review: oponent, kontrolor-eet (odesílání), bezpecak (WorkManager, manifest, závislosti) nad diffem 7d2 – nic [BLOKUJE] ani [KRITICKÉ]. Device testy `:shared:connectedAndroidDeviceTest` na emulátoru API 31: 252 testů, 0 selhání.

**Odchylky od návrhu:**

| # | Odchylka | Důvod / dopad |
|---|---|---|
| I-8 | přijímač změny času (kap. 4.4, 7.4) neimplementován | MVP; `prepocitejCas()` volá každý návrat do popředí |
| I-9 | omezení přímých notifikací 1×/24 h souborem (`OmezeniNotifikaci`, výjimka Z12) vynecháno | pevné ID + `setOnlyAlertOnce` + nezobrazovat znovu aktivní notifikaci; po zavření uživatelem se může zobrazit znovu s dalším během workeru |
| I-10 | navíc odebrána `androidx.room.MultiInstanceInvalidationService` (tranzitivně z `work-runtime`, `directBootAware` – M3) | WorkManager více instancí DB nepoužívá |
| I-11 | odebrání meta-data `WorkManagerInitializer` i v manifestu `androidApp` | lint `RemoveWorkManagerInitializer` čte jen manifest aplikace |
| I-12 | „evidence neběží“ bez výčtu důvodů | notifikace v PRODUKCI platí pro každý výsledek otevření kromě `Ok`, `Chybi` a `NedostupnaDoOdemceni` – tedy i `SchemaNeodpovida` (7b) bez zvláštní větve |
| I-13 | `UpozorneniWorkerTest`, `ZablokovanoPersistovanaPraceTest`, `RelaceDbZarizeniTest`, `SitCallbackTest` (kap. 11.1) nenapsány; cesta `Ok` workeru bez testu | zablokovaný graf kryje `WorkerFactoryTest`; cestu `Ok` a doslání ověřují ruční scénáře R-3, R-4, R-6 |
| I-14 | `androidx.sqlite` bez `strictly` | v grafu zůstává 2.7.1 (Room 2.7.0 chce 2.5.0, vyřeší se výš) |

**Doplněno z review:**

- **Pojistný plán pro tržbu v letu** (oponent STŘEDNÍ): `core` plánuje až po výsledku prvního pokusu – prodej a okamžité zavření aplikace by nechaly tržbu bez plánu ve WorkManageru do pojistky 6 h. `RelaceDb` při nárůstu `cekajici` naplánuje pozadí za 60 s; plán z `core` ho po výsledku nahradí. Čistší je `naplanuj` na začátku prvního pokusu ve `FrontaEet` → Dopad `28`.
- **R7 se neztratí** (kontrolor-eet STŘEDNÍ): `UpozorneniWorker` vrací `retry` při vypršení čekání na přepočet stavu, `ChybaIo`, `NedostupnaDoOdemceni` a výjimce (jinak by úloha skončila SUCCEEDED a stejnou hranici by už nikdo nenaplánoval); „evidence neběží“ v PRODUKCI pro každé neotevření kromě výše uvedených (`22` kap. 15).
- `naplanujNejvyse` porovnává čas zadání plánu, ne jeho termín (oponent NÍZKÉ).
- **Smyčka `eet-sit` na pozadí** (oponent NÍZKÉ, na Motorole potvrzeno): Android 15 aplikaci na pozadí blokuje síť mimo běh úlohy a každá úloha ji odblokuje; `onBlockedStatusChanged(false)` se bral jako obnovení sítě → dávka `SIT` každých 30 s, dokud proces žil. Odblokování je obnovením jen v popředí; na pozadí kryje obnovení constraint `CONNECTED`.

**Ruční ověření na Motorole moto g06 (Android 15), 16. 12. 2026** (debug, PG; výpadek sítě = vypnutí Wi-Fi při zapnutém letadlovém režimu):

| # | Scénář | Výsledek |
|---|---|---|
| 0 | start po aktualizaci nad existující PG DB se skutečným trezorem | ✅ `otevreni: Ok`, START; prodej ale selhal na staré PG DB bez `polozka.predvolba_id` (schéma v1 změněné v PR B bez migrace, mimo 7d) → se souhlasem autora DB přesunuta do `files/zaloha-pg-20261216/`, nová DB, nový import PG `.p12` |
| 1 | online prodej Hotově | ✅ přijato za 0,3 s |
| 2 | výpadek a obnovení sítě v popředí | ✅ dávka `SIT` po validaci Wi-Fi, přijato |
| 3 | prodej offline, Domů, obnovení sítě | ✅ přijato ~1 min po obnovení (WorkManager `PLAN` i `SIT`) |
| 4 | prodej offline, okamžitě zavřít z přehledu (proces ukončen), obnovení sítě | ✅ WorkManager spustil proces sám, přijato ~1,5 min po obnovení, bez otevření aplikace |
| 5 | `am kill` s čekající tržbou | ✅ přijato ~25 s po obnovení sítě |
| 6 | `am force-stop` s čekající tržbou | ✅ nic do otevření (Q8); po otevření dávka START přijala |
| 7 | restart telefonu | neprovedeno (vyžaduje odemčení autorem; volitelné) |
| 8 | jeden proces | ✅ `ps` jeden řádek |
| 9 | spouštěč po odemčení otiskem | neprovedeno (vyžaduje autora); smyčka `SIT` na pozadí nalezena a opravena (výše) |

**Zapsané nálezy NÍZKÉ (neřešit teď):**

- `eet-sit` s `KEEP` zahodí nové obnovení, dokud předchozí čeká nebo běží; uplatní se plán z `core` (≤ 10 min) (kontrolor-eet).
- Odebrání komponent WorkManageru jen v manifestu `shared`, `androidApp` závisí na `work-runtime` i přímo – regresi chytí M3/M4/M5/M8 v CI (bezpecak).
- `NoOpWorker` po přechodné výjimce v továrně ukončí jednorázovou práci `failure` – doslání převezme pojistka nebo popředí (bezpecak).
- Bez žádosti o `POST_NOTIFICATIONS` (fáze 4, Q7 A) se na Androidu 13+ upozornění R7 a „evidence neběží“ nezobrazí, jen zalogují (bezpecak, kontrolor-eet).
- Smíšené verze `lifecycle-livedata` ve verification-metadata (bezpecak).
- Negativní kontrola `Thread.sleep(300)` v `PlanovacWorkManagerTest` (oponent).

**Dopady:** `28` – `naplanuj` na začátku prvního pokusu (nahradí pojistný plán v `RelaceDb`); `12` fáze 4 – žádost o `POST_NOTIFICATIONS` je podmínkou funkčního R7 na Androidu 13+.

---

## Odkazy

- Interní: viz „Vazby“.
- Android (ověřeno 15. 12. 2026):
  - [WorkManager – releases](https://developer.android.com/jetpack/androidx/releases/work) (2.12.0, 23. 9. 2026)
  - [WorkManager – custom configuration](https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration)
  - [WorkManager – define work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)
  - [WorkManager – manage work](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work) (`REPLACE` ruší i běžící práci, limit 10 min)
  - [Broadcasts](https://developer.android.com/develop/background-work/background-tasks/broadcasts)
  - [Auto Backup](https://developer.android.com/identity/data/autobackup) (`data-extraction-rules`, `cross-platform-transfer`, `noBackupFilesDir`)
  - [Test backup and restore](https://developer.android.com/identity/data/testingbackup)
