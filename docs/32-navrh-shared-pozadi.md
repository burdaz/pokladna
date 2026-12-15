# 32 – Návrh: práce na pozadí a platformní služby Androidu (PR 7 `feat/shared-pozadi`)

**Stav: návrh v1, 15. 12. 2026 – čeká na review (`oponent`, `bezpecak`, `kontrolor-eet`) a na rozhodnutí autora (kap. 14).** Zadání: `12` fáze 3 „Práce na pozadí (PR 7)“, „Ochrana dat v aplikaci“, „Ověřit tvrzení `PRIVACY.md`“; rozhodnutí autora 15. 12. 2026: **teď jen Android, iOS až ve fázi „iOS release“**. Výjimka z brány S1–S5 platí (autor 14. 12. 2026). Implementace začne až po merge PR 8 (#68).

**Vazby:**

- `CLAUDE.md` (EET – pravidla, rozhodnutí); `13`; `15` (postup, modely); `17` kap. 3–5.
- `16` kap. 3.4, 3.5, 5.8, 5.9, 5.12, 6.6.1, 11, 14 (D-g); `22` kap. 2.1, 15; `24` kap. 2.2, 4, 14 (K1–K6); `25` kap. 2.2, 3.4, 11, 15, 17; `27` kap. 2.2–2.5, 4.3, 4.4; `28` kap. 2.2, 7, 11, 16.4, 17, 21; `29` (z #68) kap. 2.3, 3.2, 11, 19; `31` kap. 4.2, 5.7; `19` kap. 5, 10; `30`; `PRIVACY.md`.
- Kód (`main` `d0a494c`): `core/…/platform/{Platforma,Fronta,BezpecnyTrezor,SpravaKlicu}.kt`, `rada/StavRadyTrezor.kt`, `db/OtevreniDb.kt`, `Otevreni.kt`, `PokladnaCore.kt`, `fronta/{EetFronta,FrontaEet,Backoff,Lhuty}.kt`, `core/src/androidMain/…/db/UlozisteAndroid.kt`, `commonTest/…/platform/ZarizeniTrezorKontrakt.kt`; `shared/…/prostredi/*`, `di/*`, `certifikat/SpravaKlicuPlatforma.kt`; `androidApp/src/main/*`; `tools/ci/kontrola-sql.pl` (Z12/Z12b), `tools/ci/kontrola-prostredi.sh` (P3).

**Značení:** **[D]** drobnost, zvolena doporučená varianta · **[P7-n]** rozhodnutí (kap. 13, otázky kap. 14) · **[MERGE]** podmínka merge · **[fáze 4]**, **[iOS release]** požadavek na pozdější fázi · **[#68]** závisí na PR 8 · **[ODCHYLKA]** odchylka od schváleného dokumentu.

Jen návrh: signatury, pseudokód, tabulky. Žádný produkční kód. Ostatní dokumenty se nemění, změny jsou v kap. 15.

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **Rozdělení na 4 PR** [P7-1]: **7c** ochrana dat (manifest, NSC, CI kontrola sloučeného manifestu) – nezávislý, může hned; po #68 **7a** platformní služby `core` (trezor Android, hodiny, iOS náhrady), **7b** otisk `sqlite_master` (souběžně se 7a), nakonec **7d** `shared` (DI, WorkManager, plánovač, síť, přijímače času, upozornění R7).
- **Trezor Android** [P7-5]: značka instalace = alias v AndroidKeyStore (beze změny smlouvy), stav řady a čas FS v **souboru** `noBackupFilesDir/trezor/` (K6 A) s kontrolním součtem SHA-256, atomický zápis, bez šifrování (hodnoty nejsou tajné). Nečitelné se nepřepisuje, vadný soubor má **cestu opravy s auditem** [P7-6]. Implementace v `core/androidMain` [P7-7], takže `ZarizeniTrezorKontrakt` běží na zařízení beze změny sady testů [MERGE].
- **Hodiny**: `elapsedRealtime()`, příznak `monotonicVcetneSpanku = true` až po ručním kontraktním testu spánku na Motorole [P7-10]. `StavCasu.monoNespolehlive` [#68].
- **Otisk schématu** [P7-8, P7-9]: per objekt `sqlite_master` (SHA-256 normalizovaného SQL), povolené varianty pro verzi generuje test z čerstvé DB i z migrovaných `N.db`. Neshoda → nový výsledek `OtevreniVysledek.SchemaNeodpovida`, **nic se nezapíše ani nepřesune**.
- **Plánování** [P7-2, P7-3]: společný časovač v popředí (`commonMain`, slouží i iOS) + WorkManager na pozadí vždy jako pojistka. Jeden slot na prostředí; o čase dalšího pokusu rozhoduje **jen `core`** (Backoff, blokace), WorkManager-backoff jen když DB nejde otevřít. D-f: spouštěč `POPREDI` jen z časovače v popředí a z návratu do popředí při odemčeném zařízení.
- **Síť** [P7-4]: `registerDefaultNetworkCallback` (validovaná, neblokovaná síť) → v popředí `zpracuj(SIT)`, na pozadí expedited work. Bez foreground service.
- **Jeden proces**: žádné `android:process`, žádný `work-multiprocess`; kontrola sloučeného manifestu v CI a `Application.getProcessName()` za běhu.
- **iOS** [P7-12]: kompiluje se a testy na simulátoru projdou; trezor „bez podpory“ (`podporujeStavRady = false` → produkční prodej stojí `TREZOR_BEZ_PODPORY`), PRODUKCE na iOS `shared` vůbec neotevře, hodiny s příznakem `false`, plánovač jen v popředí.

### 0.2 Rozsah

| Oblast | PR |
|---|---|
| `dataExtractionRules`, NSC, CI kontrola manifestu a XML v APK, ruční ověření `PRIVACY.md` (bmgr) | 7c |
| `ZarizeniTrezor` Android, iOS náhrada, KDoc `Platforma.kt`, kódy chyb, cesta opravy, `Hodiny` (Android, iOS náhrada), `StavCasu.monoNespolehlive`, `MereniProdejeTest` | 7a |
| otisk `sqlite_master` v otevření DB, `SchemaNeodpovida` | 7b |
| DI z `OvereneProstredi`/`PovolenaDb`, `RelaceDb`, `PlanovacOdesilani`, WorkManager, `WorkerFactory`, síťový callback, přijímače času → `prepocitejCas()`, stav popředí a D-f, upozornění R7, jeden proces za běhu | 7d |

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| BGTaskScheduler, trezor v Keychainu, ochrana souborů `CompleteUntilFirstUserAuthentication` + `isExcludedFromBackup`, ATS, `plutil` v CI, S8, hodiny iOS s příznakem `true` | **[iOS release]** (`12`), kontrakt kap. 4 |
| UI: „evidence neběží“, odložení DB obsluhou (`ChybaIo(cekaPriznak)`, `PoskozeniNepotvrzeno(true)`, `SchemaNeodpovida`), oprava trezoru, PIN u 2a, D8, nápověda k hodinám, žádost o oprávnění k notifikacím, návod k omezení baterie | **[fáze 4]** [P7-13] |
| H10 (obnova zálohy bez `odchylka_casu_s`), export | **[fáze 4]** |
| scope vývojářského režimu (PG/`JEN_OVERENI` v release) | **[fáze 4]** (`27` kap. 2.2) |
| tisk (BLE) | mimo (paměť: tisk odložen) |

### 0.4 Výchozí stav (zjištěno v kódu `d0a494c`)

| Položka | Stav |
|---|---|
| `allowBackup="false"` | hotovo (`androidApp/src/main/AndroidManifest.xml`) |
| `dataExtractionRules`, `networkSecurityConfig` | chybí |
| direct boot, `sharedUserId`, `android:process` | nic nedeklarováno (správně), CI to nehlídá |
| DB a logy | `noBackupFilesDir/pokladna`, `noBackupFilesDir/logs` – mimo zálohu i D2D vždy (Android to vylučuje i proti `<include>`) |
| `shared` a `PokladnaCore` | `shared` DB **vůbec neotevírá**; `OtevreniParametry(` smí jen `di/ModulyProstredi.kt` (`kontrola-prostredi.sh` P3) – soubor zatím neexistuje |
| `Hodiny`, `ZarizeniTrezor`, `PlanovacOdesilani` | jen fake v testech; rozhraní bez `monotonicVcetneSpanku` (přidá #68) |
| `ZarizeniTrezorKontrakt` | `core/commonTest`; `androidDeviceTest` je ve stromu `test` (`sourceSetTreeName = "test"`) → podtřída v `core/src/androidDeviceTest` běží na zařízení |
| Z12/Z12b (`kontrola-sql.pl`) | zápis, přejmenování a mazání souborů jen v `UpravySouboruFile.kt`/`UpravySouboruIos.kt` (+ `deleteEntry` v `AndroidKlice.kt`) → trezor potřebuje vlastní výjimku |
| WorkManager, `lifecycle-process` | nejsou v závislostech |
| `UlozisteKlicu` | `KlicoveUloziste.podepisovac` existuje (PR 4b), DI zapojí 7d |

### 0.5 Co závisí na #68

| Část | Závislost | Důsledek |
|---|---|---|
| 7c | žádná | může začít hned |
| 7a trezor | jen konflikt v `Platforma.kt` (KDoc, `Hodiny`) | po #68 |
| 7a hodiny, `monoNespolehlive` | `Hodiny.monotonicVcetneSpanku`, `StavCasu` | po #68 |
| 7b | žádná funkční (#68 nemění DDL); konstanta otisku se generuje z finálního schématu | po #68, souběžně se 7a |
| 7d | `PokladnaCore.prepocitejCas()`, `cas`; 7a (skutečný trezor a hodiny do DI) | po 7a; 7b jen pro mapování nového výsledku |

---

## 1. Rozdělení na PR [P7-1]

| PR | Větev | Obsah | Odhad | Závisí na |
|---|---|---|---|---|
| **7c** | `feat/android-ochrana-dat` | `res/xml/data_extraction_rules.xml`, `res/xml/network_security_config.xml`, manifest, `tools/ci/kontrola-manifestu.sh` + `--samotest`, job v CI, skripty bmgr do `tools/android/` (jen ruční) | S, ~300 ř. | – |
| **7a** | `feat/core-platforma-android` | `AndroidZarizeniTrezor`, `NepodporovanyTrezor` (iOS), `systemoveHodiny()`, kódy chyb a `opravTrezor`, KDoc, `monoNespolehlive`, kontraktní a doplňkové testy na zařízení, `SpanekHodinTest`, `MereniProdejeTest`, výjimka Z12 | M, ~1 000 ř. | #68 |
| **7b** | `feat/core-otisk-schematu` | `OtiskSchematu`, data otisků, krok v `OtevreniDb`, `SchemaNeodpovida`, testy | M, ~600 ř. | #68 |
| **7d** | `feat/shared-pozadi` | DI, `RelaceDb`, plánovač (popředí + WorkManager), worker a továrna, síť, přijímače času, stav popředí, upozornění R7, kontrola procesu, testy `:androidApp:connectedDebugAndroidTest` | L, ~2 000 ř. | 7a (+ 7b) |

**Pořadí:** 7c (hned) → merge #68 → 7a ∥ 7b (vlastní worktree, různé soubory; společný je jen `PokladnaCore.kt` – 7a přidá `opravTrezor`, 7b nic) → 7d. Přesáhne-li 7d ~2 000 ř., oddělit **7e** = upozornění R7 + notifikační kanál (bez vlivu na zbytek).

**Agenti (`15`):**

| PR | koder | tester | oponent | bezpecak | kontrolor-eet |
|---|---|---|---|---|---|
| 7c | sonnet | sonnet | ano | **povinný** (data, síť, CI) | ne – bez dopadu na EET |
| 7a | sonnet (klíče nejsou `eet` ani schéma) | **opus** (klíče, číselná řada; kontrakt = [MERGE]) | ano | **povinný** (klíče, ukládání dat) | ano (stav řady, `casFs`) |
| 7b | **opus** (otevření DB, konstanta odvozená ze schématu) | **opus** | ano | **povinný** (bz 5, podmínka F2) | ne – nemění evidenci, jen ji zastaví (zdůvodnit v sekci Agenti) |
| 7d | sonnet | **opus** (spouštěče fronty, prostředí ve workeru) | ano | **povinný** (síť, oprávnění, nové závislosti, komponenty) | **povinný** (lhůty 48 h / R7, spouštěče, R1) |

**Varianty P7-1:** A (doporučeno) 4 PR výše. B 2 PR: `core` (7a+7b) a `shared`+manifest (7c+7d) – méně režie, ale mísí opus a sonnet práci a ochrana dat čeká na #68. C jeden PR – diff ~4 000 ř., review jednou na konci by bylo nespolehlivé.

---

## 2. Moduly a umístění [P7-7]

| Soubor (nový/změna) | Modul, sada | Obsah |
|---|---|---|
| `core/…/platform/Platforma.kt` | `core/commonMain` | KDoc podle skutečného trezoru (kap. 3.9), kódy `KOD_TREZOR_*`, `odlozVadnyStav` (aditivně) |
| `core/…/platform/Hodiny.kt` | `core/commonMain` + `expect` | `SystemoveHodiny`, `expect fun systemoveHodiny()` |
| `core/…/platform/AndroidZarizeniTrezor.kt`, `SouborTrezoru.android.kt` | `core/androidMain` | trezor; jediný soubor se zápisem (výjimka Z12/Z12b) |
| `core/…/platform/NepodporovanyTrezor.kt` | `core/iosMain` | náhrada do [iOS release] |
| `core/…/db/OtiskSchematu.kt`, `OtiskSchematuData.kt` | `core/commonMain` | 7b |
| `core/src/androidDeviceTest/…/platform/*` | `core` | kontrakt a doplňky na zařízení |
| `shared/…/di/ModulyProstredi.kt` | `shared/commonMain` | jediné místo `OtevreniParametry(`, `ktorEetOdesilacFactory(` (P3) |
| `shared/…/pozadi/{RelaceDb,PlanovacOdesilaniImpl,PlanovacPopredi,StavPopredi}.kt` | `shared/commonMain` | logika testovatelná na hostu a iOS |
| `shared/…/pozadi/*.android.kt` | `shared/androidMain` | WorkManager, worker, továrna, síť, přijímače, notifikace, keyguard |
| `shared/…/pozadi/*.ios.kt` | `shared/iosMain` | no-op plánovač na pozadí |
| `androidApp/…/PokladnaApplication.kt` | `androidApp` | `Configuration.Provider`, kontrola procesu |
| `androidApp/src/androidTest/…` | `androidApp` | nové device testy (`:androidApp:connectedDebugAndroidTest`) |

**Proč trezor a hodiny v `core`, ne v `shared`** [P7-7 A]: kontrakt je `internal` v `core/commonTest` a na zařízení ho spustí stávající `:core:connectedAndroidDeviceTest`; implementace nepotřebuje Compose ani Koin; výjimka Z12 zůstane v `core` vedle `UpravySouboruFile` (stejné pomocníky pro `fsync`). Precedens: `ulozisteDb(context)` je také v `core/androidMain`. KDoc `Platforma.kt` „implementuje `shared`“ se upraví. B (vše v `shared`) by vyžadovala kopii kontraktu nebo test-fixtures KMP.

WorkManager, síť, přijímače, životní cyklus a DI jsou v `shared` (Android framework + Koin; Koin jen v `shared`).

---

## 3. Trezor Android (`ZarizeniTrezor`, PR 7a)

### 3.1 Rozhraní (aditivní změny `Platforma.kt`)

```kotlin
// core/commonMain platform/Platforma.kt – kódy Trezor.Nedostupny z platformy (záporné, mimo kódy SQLite a KeyStore)
const val KOD_TREZOR_IO: Int = -1001              // IOException při čtení/zápisu souboru
const val KOD_TREZOR_VADNY: Int = -1002           // soubor čitelný, ale formát/součet/položka neplatné (deterministické)
const val KOD_KEYSTORE_PRECHODNY: Int = -1003     // android.security.KeyStoreException.isTransientFailure (API 33+)
const val KOD_KEYSTORE: Int = -1004               // ostatní chyby KeyStore (API 31–32 vždy)
const val KOD_TREZOR_NEPODPOROVAN: Int = -1005    // iOS náhrada do iOS release

interface ZarizeniTrezor {
    /* …beze změny… */
    /** [P7-6]: odloží vadný soubor stavu prostředí (přejmenuje, nikdy nemaže); `false` = nic nebo selhalo. */
    fun odlozVadnyStav(prostredi: EetEnvironment): Boolean = false
}

// core/androidMain
fun zarizeniTrezor(context: Context): ZarizeniTrezor   // jedna instance na proces (lazy singleton), adresář odvozuje core
internal class AndroidZarizeniTrezor(
    private val adresar: File,                         // context.noBackupFilesDir/trezor
    private val klice: KlicoveUloziste,                // existujeAlias (eet, PR 4b)
    private val keyStore: () -> KeyStore,              // "AndroidKeyStore".load(null); testy injekce
    private val ted: () -> Long = ::epochSecondsNow,   // jen čas v názvu odloženého souboru
) : ZarizeniTrezor {
    override val podporujeStavRady = true
    override val prechodneKody = setOf(KOD_KEYSTORE_PRECHODNY)
}
```

`prechodneKody` jsou **vlastní** stabilní kódy, ne `numericErrorCode`: přechodnost určí `isTransientFailure` v okamžiku chyby; číselný kód KeyStore jde jen do logu (číslo, bez zprávy). API 31–32 přechodnost nerozliší → `KOD_KEYSTORE` (fail-closed, stejně jako `31` kap. 4.2).

### 3.2 Značka instalace (AndroidKeyStore)

- Alias `eet-instalace-{produkce|playground}-{uuid}` (malými písmeny, UUID ověřený regexem). Klíč AES-256 `KeyGenParameterSpec(PURPOSE_ENCRYPT)`, **bez autentizace uživatele, bez StrongBoxu** (`24` kap. 2.2, `31` kap. 4.2; moto g06 StrongBox nejspíš nemá a StrongBox je pomalý). Klíč se nikdy nepoužije, nese jen alias.
- `znackaInstalace`: projde `aliases()`, vezme jen přesný tvar; 0 → `Chybi`; 1 → `Nalezeno(uuid)`; více → nejnovější podle `getCreationDate`, při shodě nebo chybějícím datu `Chybi` (smlouva „nejnovější, nebo Chybi“).
- `ulozZnackuInstalace`: neplatné UUID → `false`. Nejdřív založí nový alias, **pak** smaže ostatní aliasy téhož prostředí (bez okna bez značky). Selhání mazání → `true` + log W (další `znackaInstalace` vrátí nejnovější).
- `existujeAlias(alias, instalace)`: tvar podle `AliasKlice` (jinak `Nalezeno(false)`), prostředí z prefixu, `KlicoveUloziste.existuje(prostredi, alias, null)` → `containsAlias` bez načtení klíče; `instalace` Android nepoužije.
- Výjimky KeyStore → `Nedostupny(KOD_KEYSTORE_PRECHODNY | KOD_KEYSTORE)`, log jen `simpleName` + číselný kód (vzor `PodpisChyby.android.kt`).

### 3.3 Stav řady a čas FS (soubor) [P7-5]

**Umístění:** `noBackupFilesDir/trezor/stav-{produkce|playground}.v1` (oddělený adresář od DB: úklid ani odkládání DB se ho nedotknou). Android ho vylučuje ze zálohy i z D2D vždy, `dataExtractionRules` jsou druhá vrstva.

**Formát** (ASCII, řádky `\n`, nejvýš 16 KiB, jinak `KOD_TREZOR_VADNY`):

```
POKLADNA-TREZOR 1
prostredi=PRODUKCE
r=<rok>;<z>;<posledni>;<poradi>        ← 0–27 řádků; poradi = pořadí prvního zápisu (vyklízení v rámci roku)
c=<casFs s>                             ← 0–1 řádek
sha256=<hex SHA-256 všech předchozích bajtů>
```

- **Čtení:** soubor chybí → stavy `Nalezeno(∅)`, `casFs` → `Chybi`. Hlavička, prostředí, součet, rozsahy (`StavRady.init`, rok `casFs` 2026–2099), duplicitní `(rok, Z)`, > 27 položek → `Nedostupny(KOD_TREZOR_VADNY)`. `IOException` → `Nedostupny(KOD_TREZOR_IO)`.
- **Zápis** (`ulozStavRady`, `ulozCasFs`): serializovaný read-modify-write pod zámkem procesu (`synchronized` na objektu podle cesty; fronta běží v jednom procesu, kap. 7.7). Čtení selže nebo je vadné → `false`, **nic se nepřepíše** (bezpecak S3). Jinak nový obsah → `stav-….v1.tmp` → `FileOutputStream` + `fd.sync()` → `rename` přes cíl → `fsync` adresáře (vzor `UpravySouboruFile`, `fsyncAdresareAndroid`). Pravidla smlouvy: přidat nebo zvýšit, nikdy nesnížit; vyklízení podle roku ([ODCHYLKA] `24` 2.2 / `25` 2.2); `casFs` = monotónní maximum, mimo 2026–2099 `false`.
- **Pozůstatek `.tmp`** po pádu se ignoruje a další zápis ho přepíše (nemaže se, Z12).
- **Integrita:** SHA-256 chrání proti poškození (přerušený zápis na vadném flash, chyba programu), **ne proti útočníkovi** – kdo soubor zapíše (root, `run-as` jen u debug), přepočte i součet. Proti úpravě chrání jen to, že release není `debuggable` a soubor nejde do zálohy ani D2D (kap. 10, H-T1).
- **Výjimka Z12/Z12b:** přesná cesta `core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/platform/SouborTrezoru.android.kt` (zápis `.tmp`, `rename`, odložení vadného) a `deleteEntry(` v `AndroidZarizeniTrezor.kt` (jen aliasy `eet-instalace-*`); samotest kontroly rozšířit.

### 3.4 Vadný soubor a cesta opravy [P7-6]

```kotlin
// core/commonMain PokladnaCore (veřejné, jen PRODUKCE)
suspend fun opravTrezor(): OpravaTrezoru
sealed interface OpravaTrezoru { data object Ok; data object NeniCo; data class Selhalo(val kod: Int) }
```

1. Podmínka: poslední čtení stavů v tomto běhu skončilo `KOD_TREZOR_VADNY` (jinak `NeniCo`; přechodnou nebo I/O chybu oprava neřeší).
2. Audit `TREZOR_NEDOSTUPNY("op=OPRAVA;kod=-1002")` v transakci (nový člen `OperaceTrezoru.OPRAVA`; prefix `op=OPRAVA;` se do K5 nepočítá), **pak** `trezor.odlozVadnyStav(PRODUKCE)` → přejmenování na `stav-produkce.v1.vadny-<epoch s>` (nikdy mazání).
3. `StavRadyTrezor` zapomene načtení (`nacteno = false`), další prodej načte prázdný stav; nové přidělení ho znovu zapíše. Stav se z DB **nedoplňuje** (DB může být vrácená kopie – legitimizovali bychom ji).
4. UI (obsluha, PIN) **[fáze 4]**; v 7a API, test a tlačítko v diagnostice debug buildu.

Do opravy: prodej běží (kód mimo `prechodneKody`, K5 zastaví prodej až po > 72 h), audit 1×/24 h, trvalé upozornění `TrezorNedostupny`. Varianty: A (doporučeno) výše; B automatická oprava při prvním zjištění (méně kroků, ale vadný soubor zmizí bez rozhodnutí obsluhy a prakticky jde o mazání historie); C jen K5 (porušuje požadavek review 2c „vadná položka nesmí zastavit prodej natrvalo“).

### 3.5 Chování v životním cyklu

| Situace | DB | Soubor trezoru | Značka (AKS) | Klíč certifikátu | Krok 7 (`24` kap. 4) |
|---|---|---|---|---|---|
| aktualizace aplikace | zůstává | zůstává | zůstává | zůstává | ř. 6 |
| smazání dat / odinstalace a instalace | pryč | pryč | pryč (Android maže klíče UID; ověřit, kap. 11.4) | pryč | ř. 7 → onboarding (otázka na dřívější používání, K3/K6) |
| cloud obnova, D2D, nový telefon | nepřenese se | nepřenese se | nepřenositelná | nepřenositelný | nová instalace |
| kopie `/data` rootem na jiný telefon (klon) | přenese | přenese | ne | ne | ř. 10 `ZNACKA_CHYBI` → nové Z; přenesený stav řady pomůže `prideleni` (kolize) |
| ztráta KeyStore na témže telefonu | zůstává | zůstává | pryč | pryč | ř. 10 (falešný klon, K1 A) |
| poškození DB | odložena | **zůstává** (účel K6) | zůstává | zůstává | ř. 3 `NOVA_DB`, stav řady ze souboru |
| vadný soubor trezoru | – | `Nedostupny(VADNY)` | – | – | prodej běží, K5, oprava (kap. 3.4) |

### 3.6 StrongBox, autentizace

Ne (rozhodnuto v `24` K-řadě a `31`). Na moto g06 nemusí StrongBox existovat; pro alias značky by nic nepřinesl. Test jen informativně vypíše `KeyInfo.securityLevel`.

### 3.7 iOS náhrada a kontrakt pro [iOS release] [P7-12]

```kotlin
// core/iosMain – do fáze „iOS release“
internal object NepodporovanyTrezor : ZarizeniTrezor {
    override val podporujeStavRady = false                                   // PRODUKCE: prodej stojí TREZOR_BEZ_PODPORY
    override fun znackaInstalace(p) = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)  // ≠ −25308 → otevření pokračuje
    override fun ulozZnackuInstalace(p, uuid) = false                         // PG: selhání se ignoruje (`24` kap. 9)
    override fun stavyRady(p) = Trezor.Nalezeno(emptyList())
    override fun ulozStavRady(p, s) = false
    override fun casFs(p) = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)
    override fun ulozCasFs(p, c) = false
    override fun existujeAlias(a, i) = Trezor.Nedostupny(KOD_TREZOR_NEPODPOROVAN)
}
fun zarizeniTrezor(): ZarizeniTrezor = NepodporovanyTrezor
```

- PG na simulátoru funguje (PG trezor nevyžaduje). PRODUKCE: `core` zastaví prodej (`TREZOR_BEZ_PODPORY`, testováno v `PrideleniTrezorTest`), druhá vrstva: iOS `RelaceDb` PRODUKCI neotevře (kap. 8.2). Paměťový trezor (splnil by kontrakt) se **nepoužije** – umožnil by produkční provoz bez perzistence.
- `NepodporovanyTrezor` kontrakt nesplňuje záměrně; test `NepodporovanyTrezorTest` (iosTest) ověří: nic nehází, `Nalezeno(∅)`, zápisy `false`, krok 1a nevrací `NedostupnaDoOdemceni`.
- **Kontrakt pro [iOS release]:** `IosZarizeniTrezor` podle `24` kap. 2.2 (Keychain `AfterFirstUnlockThisDeviceOnly`, `Synchronizable=false`, bez access group, `kSecAttrService` podle prostředí, stav řady a `casFs` v Keychainu, K2 A `kSecAttrGeneric`), podtřída `ZarizeniTrezorKontrakt` v `core/iosTest` + běh na iPhonu [MERGE], `prechodneKody ⊇ {−25308}`, `odlozVadnyStav`.

### 3.8 Chyby a logování trezoru

Žádná metoda nehází (každá má vlastní `try`, obal `BezpecnyTrezor` zůstává). Log: operace, náš kód, případně číselný kód KeyStore; nikdy alias, UUID, cesta ani zpráva výjimky.

### 3.9 KDoc `Platforma.kt` (`12` ř. 65)

Upravit podle skutečného stavu: Android úložiště (alias v AKS, soubor v `noBackupFilesDir/trezor`, bez StrongBoxu); `casFs` „±10 min“ → „≤ 300 s, jen první zaslání, PRODUKCE s ověřeným podpisem“ (`ulozCasFs` „±600 s“ totéž); `prechodneKody` = `{KOD_KEYSTORE_PRECHODNY}` (Android), iOS `{−25308, …}` [iOS release]; kódy `KOD_TREZOR_*`; `odlozVadnyStav`; „implementuje `core` (Android/iOS), `shared` předá instanci“. Pořadí vyklízení beze změny (už odpovídá).

---

## 4. Hodiny (PR 7a, [#68])

### 4.1 Implementace

```kotlin
// core/commonMain platform
class SystemoveHodiny internal constructor(
    private val mono: () -> Long,
    override val monotonicVcetneSpanku: Boolean,
) : Hodiny {
    override fun ted(): Long = epochSecondsNow()        // stejný zdroj jako dat_odesl (`28` DOH-8)
    override fun monotonicMs(): Long = mono()
}
expect fun systemoveHodiny(): Hodiny
// androidMain: SystemoveHodiny(SystemClock::elapsedRealtime, monotonicVcetneSpanku = SPANEK_OVEREN_ANDROID)
// iosMain:     SystemoveHodiny({ clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW) / 1_000_000 }, false)   // [iOS release]
// jvmMain:     SystemoveHodiny({ System.nanoTime() / 1_000_000 }, false)                             // jen testy
```

`SPANEK_OVEREN_ANDROID` je `private const val` v `androidMain`; přepne se samostatným commitem až po kap. 4.2 [P7-10]. Do té doby `StavCasu.zivy = false` a 2a ani O-C8 neplatí (`29` kap. 2.3, 19). Backoff a limit dávky používají `elapsedRealtime` hned (smlouva `28` DOH-8 – spánek počítá vždy, příznak hlídá jen extrapolaci kotvy).

### 4.2 Kontraktní test spánku a driftu

| Test | Kde | Co | Podmínka |
|---|---|---|---|
| `SystemoveHodinyAndroidTest` | `:core:connectedAndroidDeviceTest` (Motorola, API 31) | 10 000 čtení monotónně neklesá; `elapsedRealtime ≥ uptimeMillis`; drift proti `currentTimeMillis` za 30 s ≤ 20 ms (bez změny času) | [MERGE 7a] |
| `SpanekHodinTest` (opt-in, dvoufázový) | Motorola | fáze `spanek=zacatek` uloží `(wall ms, elapsedRealtime, uptimeMillis)` do `noBackupFilesDir` testovací aplikace; obsluha odpojí USB, zamkne, nechá ≥ 30 min (lépe přes noc); fáze `spanek=konec`: `Δuptime ≤ Δelapsed − 5 min` (důkaz, že telefon spal), `|Δelapsed − Δwall| ≤ 1 000 ms + 100 ppm·Δ` | podmínka pro `SPANEK_OVEREN_ANDROID = true`; výsledek do `09` |
| emulátor API 31 | – | spánek nesimuluje; jen automatická část | – |

Spánek nejde automatizovat: připojené USB a ADB drží zařízení vzhůru, `dumpsys deviceidle force-idle` mění plánování úloh, ne suspend CPU. Automatický AUTO_TIME musí být zapnutý a čas se během testu nesmí měnit (jinak test hlásí „neprůkazné“, ne „prošlo“).

**[P7-10]:** A (doporučeno) zapnout v 7a po `SpanekHodinTest` na Motorole: `elapsedRealtime` je dokumentovaná smlouva Androidu (včetně hlubokého spánku), test ji jen potvrdí na reálném OEM; kontrola za běhu (`29` kap. 2.3) zůstává. B nechat `false` do pilotu – 2a by v Android buildech do pilotu jen varovala (stav ze `29` kap. 4.1 „chová se jako C“).

### 4.3 `StavCasu.monoNespolehlive` [#68]

Aditivní pole `val monoNespolehlive: Boolean` v `StavCasu` (plní se ze `SnimekPameti`, `29` kap. 2.3), test v `StavCasuFlowTest`. UI vysvětlení **[fáze 4]**.

### 4.4 `prepocitejCas()` (PR 7d)

- Přijímač registrovaný dynamicky na `applicationContext` jen ve stavu `Povoleno`, pro celý život procesu: `ContextCompat.registerReceiver(app, r, IntentFilter(ACTION_TIME_CHANGED, ACTION_TIMEZONE_CHANGED, ACTION_DATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)`; v manifestu nic.
- `onReceive` → pro každou otevřenou `PokladnaCore` `prepocitejCas()` (levné, bez DB, `29` kap. 3.2). Totéž při návratu do popředí (kap. 7.3).
- Dokumentace Androidu: přijímač `NOT_EXPORTED` dostává „některé systémové broadcasty“, ne od privilegovaných aplikací mimo UID systému. `TIME_SET`/`TIMEZONE_CHANGED`/`DATE_CHANGED` posílá `system_server` → očekáváme doručení; **ověří ruční test** (kap. 11.4). Kdyby nedošly, zpozdí se jen `StavCasu` pro UI – kontrola v prodeji čte hodiny vždy znovu.

### 4.5 Co z `29` kap. 11 patří kam

| Požadavek | Kam |
|---|---|
| `Hodiny` Android, příznak po kontraktním testu | 7a |
| `monoNespolehlive` ve `StavCasu` | 7a |
| `prepocitejCas()` při změně času a návratu do popředí, `RECEIVER_NOT_EXPORTED` | 7d |
| PIN u potvrzení 2a vynucuje `shared`; text „hodiny telefonu jsou správné, čas FS ne“; PIN nenabízet bez tokenu | [fáze 4] |
| D8: varování FS 5 nevydávat za chybu hodin | [fáze 4] |
| H10: obnova zálohy nepřebírá `odchylka_casu_s` (bz 6), export | [fáze 4] |
| nápověda z `odchylkaS`, Android `AUTO_TIME` | [fáze 4] |
| iOS `mach_continuous_time`/`CLOCK_MONOTONIC_RAW` s příznakem `true`, `NSSystemClockDidChangeNotification` | [iOS release] |

---

## 5. Otisk `sqlite_master` (PR 7b)

### 5.1 Účel

Doplňuje vyměnitelné triggery O11 (Z11 po objektech): zachytí trvale odebraný, zeslabený nebo přidaný objekt schématu a chybu migrace. Neochrání před útočníkem s rootem, který objekt vrátí zpět ve stejném znění (kap. 10, H-S1).

### 5.2 Algoritmus

```kotlin
// core/commonMain db/OtiskSchematu.kt
internal object OtiskSchematu {
    /** sqlite_master bez `sqlite_%` a `android_metadata`; klíč "typ:název:tabulka", hodnota SHA-256 (eet Sha256) hex. */
    fun spocti(d: SqlDriver): Map<String, String>
    /** null = shoda s OTISKY[verze]; čte v transakci na primárním spojení (pravidlo `16` 3.5 krok 4) [D]. */
    fun over(d: SqlDriver, verze: Long): Neshoda?
    /** Jen bílé znaky → jedna mezera, ořez okrajů; velikost písmen a uvozovky beze změny. */
    internal fun normalizuj(sql: String?): String
}
internal class Neshoda(val chybi: List<String>, val navic: List<String>, val zmenene: List<String>) {
    val pocet: Int get() = chybi.size + navic.size + zmenene.size
}
// db/OtiskSchematuData.kt – GENERUJE test (kap. 5.4), ručně neupravovat
internal val OTISKY: Map<Long, Map<String, Set<String>>>   // verze → objekt → povolené otisky
```

- Shoda ⇔ množina klíčů je přesně rovna povolené a otisk každého objektu je v jeho povolené množině. Objekt navíc (např. trigger s `RAISE(IGNORE)`) je neshoda.
- SQLite ukládá do `sqlite_master` text `CREATE …` sám normalizovaný (např. bez `IF NOT EXISTS`); text pochází z kódu SQLDelight, proto by měl být stejný na JVM, Androidu 12 (SQLite 3.32) i iOS – **ověří `OtiskSchematuTest` na všech třech cílech** [MERGE 7b].
- `ALTER TABLE … ADD COLUMN` v budoucí migraci změní text tabulky jinak než čerstvé `CREATE` → proto množina povolených otisků na objekt, ne jedna hodnota [P7-9].

### 5.3 Místo v otevření (`OtevreniDb.poOtevreni`)

Nový krok **6c** hned po `sprava.overIdentitu(d)` (po migraci, před `quick_check` a před **jakýmkoli** zápisem v `poOtevreni` – `KONTROLA_PO_MIGRACI`, `POSKOZENI_NEPOTVRZENO`, krok 7, T8). Probíhá i u právě založené DB. U instance z registru se neopakuje [D].

```kotlin
OtiskSchematu.over(d, PokladnaDb.Schema.version)?.let { n ->
    log?.w { "Otevření DB $prostredi: schéma neodpovídá otisku (chybí ${n.chybi.size}, navíc ${n.navic.size}, " +
             "změněno ${n.zmenene.size}): ${(n.chybi + n.navic + n.zmenene).take(10)}" }   // jen názvy objektů, nikdy SQL
    zavirac.zavri()
    return OtevreniVysledek.SchemaNeodpovida(verze = PokladnaDb.Schema.version, rozdilu = n.pocet)
}
```

```kotlin
// core/commonMain Otevreni.kt (aditivně)
/** Objekty schématu neodpovídají otisku verze (pozměněná DB nebo chyba migrace). Nic se nezapsalo ani nepřesunulo. */
data class SchemaNeodpovida(val verze: Long, val rozdilu: Int) : OtevreniVysledek
```

Migrace (snímek, `migrate`, `MIGRACE`) proběhne před kontrolou – je to náš kód; pozměněné schéma před migrací se projeví neshodou po ní. Neshoda **neprovede** krok 7, T8 ani spuštění fronty.

### 5.4 Konstanta a vztah k migracím

- `OtiskSchematuTest` (`commonTest`: JVM, iOS simulátor, Android zařízení): otisk čerstvé DB = `OTISKY[aktuální verze]` (přesně). Při neshodě vypíše hotový obsah `OtiskSchematuData.kt` – změna schématu bez aktualizace otisku neprojde žádným během testů.
- `OtiskMigraceJvmTest` (`jvmTest`): každý `databases/N.db` zmigruje na aktuální verzi a jeho otisk musí být v povolené množině; vypíše chybějící varianty. `verifyMigrations` dál hlídá strukturní shodu, otisk navíc textovou.
- Změna `OtiskSchematuData.kt` = změna schématu → koder opus, review bezpecak (kap. 1).
- Do zmrazení v1 jen verze 1 (`1.db` se přegeneruje, otisk také).

### 5.5 Reakce na neshodu [P7-8]

A (doporučeno) `SchemaNeodpovida`: DB se neotevře, nic se nezapíše ani nepřejmenuje, fronta i prodej stojí. Chyba v naší migraci nebo konstantě se napraví aktualizací aplikace bez ztráty a bez zásahu. Audit do DB nejde zapsat (DB je nedůvěryhodná a zápis by porušil „neotevřít pro zápis“) → log W + trvalý stav v `shared`; **[fáze 4]** UI „evidence neběží“ a výslovné odložení obsluhou s auditem (stejná cesta jako `ChybaIo(cekaPriznak)`, `22` kap. 15).
B „jako poškození“: automaticky odložit a založit novou DB. Chyba v konstantě by po aktualizaci odložila DB **všem** uživatelům a tržby `CEKA` by do fáze 4 (doslání z odložené DB) nikdo neodeslal – nevhodné.
C otevřít jen pro čtení: fronta stejně zapisuje pokusy; přínos jen pro export (fáze 4 to umí přes `CteniZarizeni`).

---

## 6. Ochrana dat Android (PR 7c)

### 6.1 Manifest a XML

```xml
<application
    android:allowBackup="false"
    android:dataExtractionRules="@xml/data_extraction_rules"
    android:networkSecurityConfig="@xml/network_security_config" … >
```

```xml
<!-- res/xml/data_extraction_rules.xml – vše vyloučit (D-g); noBackupFilesDir a cache Android vylučuje vždy -->
<data-extraction-rules>
  <cloud-backup>
    <exclude domain="root" path="."/>       <exclude domain="file" path="."/>
    <exclude domain="database" path="."/>   <exclude domain="sharedpref" path="."/>
    <exclude domain="external" path="."/>   <exclude domain="device_root" path="."/>
    <exclude domain="device_file" path="."/> <exclude domain="device_database" path="."/>
    <exclude domain="device_sharedpref" path="."/>
  </cloud-backup>
  <device-transfer> …stejných 9 pravidel… </device-transfer>
</data-extraction-rules>
```

- Proč i při `allowBackup=false`: u aplikací s target ≥ 31 `allowBackup=false` na zařízeních některých výrobců nevypne D2D (dokumentace Androidu). Citlivá data jsou v `noBackupFilesDir` (vyloučeno vždy), pravidla kryjí ostatní (`databases/androidx.work.workdb` WorkManageru, případné `shared_prefs`).
- `fullBackupContent` není potřeba (minSdk 31).
- **`<cross-platform-transfer platform="ios">`** (Android 16 QPR2): chybějící sekce znamená podle dokumentace „režim povolen“. Koder ověří, zda lint/AAPT přijme sekci se stejnými `exclude` bez `<platform-specific-params>`; když ne, zdokumentovat, že přenos vyžaduje párovou iOS aplikaci s naším `bundleId`/`teamId` a `noBackupFilesDir` se nepřenáší nikdy (otevřená položka O-1).

```xml
<!-- res/xml/network_security_config.xml – jen systémové CA, bez cleartextu, BEZ debug-overrides (i v debug) -->
<network-security-config>
  <base-config cleartextTrafficPermitted="false">
    <trust-anchors><certificates src="system"/></trust-anchors>
  </base-config>
</network-security-config>
```

Výchozí hodnoty pro target ≥ 28 jsou stejné; soubor je výslovný a CI ho hlídá. Ladění přes proxy s vlastní CA tím nejde ani v debug (přijato, `19` kap. 5).

- **Direct boot:** žádné `android:directBootAware`/`defaultToDeviceProtectedStorage`; komponenty WorkManageru mají `directBootAware="false"`. Před prvním odemčením po restartu nic neběží (DB je v úložišti chráněném heslem).
- **`sharedUserId`** se nepoužije (CI M1).

### 6.2 CI kontrola sloučeného manifestu a XML v APK

Nový `tools/ci/kontrola-manifestu.sh` (+ `--samotest` nad falešným `aapt2`), job `jvm-android` nad debug i release APK z `output-metadata.json` (stejný mechanismus jako `check-apk-prostredi.sh`; varianta s `bundletool dump manifest` pro AAB zůstává otevřená, `27` kap. 4.4 b). Vstup `aapt2 dump xmltree --file AndroidManifest.xml` a `--file res/xml/…`:

| # | Pravidlo |
|---|---|
| M1 | `application`: `allowBackup=false`, `dataExtractionRules` a `networkSecurityConfig` nastavené; bez `usesCleartextTraffic=true`, bez `sharedUserId`, release bez `debuggable` a `testOnly` |
| M2 | žádné `android:process` u žádné komponenty (jeden proces, bz 13) |
| M3 | žádné `directBootAware="true"`, `defaultToDeviceProtectedStorage` |
| M4 | exportované komponenty jen z allowlistu (spouštěcí `MainActivity`; komponenty WorkManageru s oprávněním `BIND_JOB_SERVICE`/`DUMP`); každá jiná exportovaná = chyba |
| M5 | (od 7d) `InitializationProvider` bez `androidx.work.WorkManagerInitializer` |
| M6 | NSC: `base-config cleartextTrafficPermitted="false"`, kotvy jen `system`, žádné `debug-overrides`, `src="user"` ani `domain-config` s jinou kotvou |
| M7 | `data_extraction_rules`: obě sekce, 9 domén `exclude path="."`, žádné `include` |
| M8 | `uses-permission` jen z allowlistu; nové oprávnění = review bezpecaka (seznam vznikne z prvního sloučeného manifestu 7d) |

Zdrojový grep zůstává jen levná první vrstva; rozhoduje artefakt (`27` kap. 4.4).

### 6.3 Ověření `PRIVACY.md` (ručně, Motorola + emulátor API 31)

Skripty `tools/android/test-zaloha-cloud.sh`, `test-zaloha-d2d.sh` (převzaté z dokumentace „Test backup and restore“, upravené: **neodinstalovávat** s produkčními daty, jen debug balíček s testovacími tržbami PG):

| Test | Postup | Očekáváno |
|---|---|---|
| cloud | `adb shell bmgr enable true`; `bmgr transport com.android.localtransport/.LocalTransport`; `settings put secure backup_local_transport_parameters 'is_encrypted=true'`; `bmgr backupnow cz.ok3nko.pokladna.debug`; přeinstalace | žádná záloha / „doesn't have any backup data“; po instalaci prázdný stav (`Chybi`/onboarding) |
| D2D | `settings put secure backup_enable_d2d_test_mode 1`; `bmgr transport com.google.android.gms/.backup.migrate.service.D2dTransport`; `bmgr init …`; `bmgr backupnow …`; přeinstalace; úklid | totéž (jen zařízení s GMS – Motorola; emulátor jen s obrazem Google APIs) |
| druhá vrstva | dočasná **lokální** větev s `allowBackup="true"` (nikdy merge, jako P5/P6 v `27`), D2D test | „doesn't have any backup data“ – důkaz, že `dataExtractionRules` stačí samy |

Výsledky do `09` (nová kap. S11) a do `PRIVACY.md` datum ověření. `adb backup` je zastaralý a s `allowBackup=false` nic nezálohuje – nepoužívá se.

---

## 7. Plánování a práce na pozadí (PR 7d)

### 7.1 Architektura [P7-2]

```
core FrontaEet ──naplanuj(p, d) / naplanujUpozorneni / zrusUpozorneni──▶ PlanovacOdesilaniImpl (shared/commonMain)
                                                                         ├─ PlanovacPopredi  (commonMain: časovač, jen v popředí)
                                                                         └─ PlanovacPozadi   (Android: WorkManager; iOS: no-op → BGTask [iOS release])
PlanovacPopredi / workery ──zpracuj(spouštěč, limit)──▶ RelaceDb.otevrena(p)?.fronta
```

```kotlin
// shared/commonMain pozadi/
internal class PlanovacOdesilaniImpl(
    private val popredi: PlanovacPopredi,
    private val pozadi: PlanovacPozadi,
) : PlanovacOdesilani {
    override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) {     // neblokuje, nehází (vlastní catch + log)
        popredi.naplanuj(prostredi, nejdrive)                                    // slot v paměti; v popředí (re)start časovače
        pozadi.naplanuj(prostredi, nejdrive + if (popredi.aktivni) REZERVA_POPREDI else ZERO)  // pojistka; REZERVA 60 s [D]
    }
    override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) = pozadi.naplanujUpozorneni(prostredi, cas)
    override fun zrusUpozorneni(prostredi: EetEnvironment) = pozadi.zrusUpozorneni(prostredi)
}

internal interface PlanovacPozadi {
    fun naplanuj(p: EetEnvironment, nejdrive: Duration)        // jeden slot na prostředí, sémantika REPLACE (smlouva Fronta.kt)
    fun naplanujUpozorneni(p: EetEnvironment, casS: Long)
    fun zrusUpozorneni(p: EetEnvironment)
    fun poStartu(povolene: Set<PovolenaDb>)                     // každý start Povoleno: plán KEEP + periodická pojistka KEEP
    fun poObnoveSite(p: EetEnvironment)                         // Android: expedited SIT; iOS no-op
}

internal class PlanovacPopredi(
    private val scope: CoroutineScope,
    private val stav: StateFlow<Popredi>,                       // kap. 7.3
    private val hodiny: Hodiny,
    private val spust: suspend (EetEnvironment, Spoustec) -> Unit,   // RelaceDb.otevrena(p)?.fronta?.zpracuj(s)
    private val pozadi: PlanovacPozadi,
) {
    val aktivni: Boolean                                         // popředí
    fun naplanuj(p: EetEnvironment, nejdrive: Duration)         // slot = mono + nejdrive (nahradí); v popředí delay → spust(p, POPREDI|PLAN)
    // ON_START (po debounce 1 s): pro otevřená prostředí spust(p, POPREDI), core.prepocitejCas()
    // ON_STOP: zrušit časovače (sloty zůstávají) → pozadi.naplanuj(p, zbývá) bez rezervy
}
```

**Proč hybrid (A):** časovač v popředí je přesný a nezávisí na WorkManageru (jeho DB, inicializace), je to `commonMain` kód testovatelný s virtuálním časem a **na iOS je to hlavní mechanismus** (BGTask je oportunistický) – iOS release ho převezme beze změny. WorkManager je vždy zapsaný jako pojistka pro smrt procesu. Dvojí spuštění neškodí: `zpracuj` slučuje požadavky do jedné dávky (N4, F9).
B jen WorkManager se spouštěčem podle stavu v okamžiku běhu: v procesu ho obslouží `GreedyScheduler`, takže i v popředí je přesný; méně kódu, ale iOS by stejně potřeboval vlastní časovač a D-f by záviselo na WorkManageru. C vlastní smyčka a WorkManager až při přechodu na pozadí: pád procesu v popředí nechá frontu bez plánu do dalšího startu.

### 7.2 Kdo rozhoduje o čase dalšího pokusu

- **Jen `core`** (`BackoffGlobalni`, `BackoffTrzby`, blokace N14, plán na `platny_od`): každé `naplanuj(p, d)` je úplný pokyn „nejdřív za `d`“. Worker vrací `Result.success()` i po neúspěšných pokusech – nikdy `Result.retry()` kvůli EET, jinak by se backoff zdvojil.
- **WorkManager-backoff** (`EXPONENTIAL`, 60 s [D]) jen když `core` není k dispozici: DB nejde otevřít přechodnou chybou (`ChybaIo`) → `Result.retry()`.
- Lhůty 24/48 h počítá `core` (`Lhuty`); plánovač je nezná, jen doručí `naplanujUpozorneni`.

### 7.3 Stav popředí a D-f [P7-3]

```kotlin
// shared/commonMain
internal data class Popredi(val viditelne: Boolean, val odemceno: Boolean)
// zdroj: LifecycleStartEffect v kořenovém Composable App() (lifecycle-runtime-compose, už v závislostech),
// debounce 1 s (rekreace Activity); Android odemceno = !KeyguardManager.isDeviceLocked, iOS true [iOS release upřesní]
```

| Zdroj | Spouštěč | Backoff | D-f (`28` 4.2: 2× `KLIC_DOCASNE…` → `PODPIS`) |
|---|---|---|---|
| UI po `otevri` → `Ok` | `START` | respektuje | ne |
| návrat do popředí (ON_START) | `POPREDI` při odemčeno, jinak nic | respektuje | **ano** |
| časovač v popředí | `POPREDI` při odemčeno, jinak `PLAN` | respektuje | **ano** jen s `POPREDI` |
| WorkManager plán | `PLAN` | respektuje | ne |
| WorkManager pojistka (periodicky 6 h [D]) | `POZADI` | respektuje | ne |
| síť obnovena | `SIT` | ruší jen `NEDORUCENO` | ne |

`POPREDI` vzniká **jen** tam, kde obsluha drží odemčený telefon s viditelnou aplikací – to je přesný význam D-f (R10 v `28` kap. 17 se tím uzavírá).

**Proč ne `ProcessLifecycleOwner`:** nová závislost `androidx.lifecycle:lifecycle-process` jen pro Android, iOS by potřeboval jiný zdroj; jediná Activity a kořenový Composable dávají totéž na obou platformách. Varianta B (ProcessLifecycleOwner) je rovnocenná, pokud by se ukázalo, že stav z Compose nestačí (např. budoucí druhá Activity).

### 7.4 WorkManager (Android)

- **Verze** `androidx.work:work-runtime` **2.12.0** (stabilní 23. 9. 2026, minSdk 24; `CoroutineWorker` je v `work-runtime` od 2.9). Testy `androidx.work:work-testing` (jen `androidTest`). Bez `work-multiprocess`. Transitivně Room a `androidx.sqlite` – ověřit sjednocení s `androidx-sqlite` 2.7.1 (`:androidApp:dependencies`), doplnit `verification-metadata.xml`.
- **Inicializace na požádání:** v manifestu ponechat `androidx.startup.InitializationProvider` (potřebuje ho např. Compose/Lifecycle), odebrat jen meta-data `androidx.work.WorkManagerInitializer` (`tools:node="remove"`); `PokladnaApplication : Configuration.Provider`.

```kotlin
class PokladnaApplication : Application(), Configuration.Provider {
    override fun onCreate() {
        super.onCreate()
        if (Application.getProcessName() != packageName) return    // jen hlavní proces (`22` bz N-k, `28` bz 13)
        startPokladnaDi(this)                                       // pojistka → logy → Koin (docs/27)
        spustPraciNaPozadi(this)                                    // shared/androidMain: jen ve stavu Povoleno
    }
    override val workManagerConfiguration: Configuration
        get() = pokladnaWorkConfiguration(this)                     // shared/androidMain
}

// shared/androidMain pozadi/
fun pokladnaWorkConfiguration(app: Application): Configuration = Configuration.Builder()
    .setWorkerFactory(PokladnaWorkerFactory { getKoinOrNull() })
    .setMinimumLoggingLevel(Log.ERROR)          // bez logů WorkManageru o datech práce [D]
    .build()

internal class PokladnaWorkerFactory(private val graf: () -> Koin?) : WorkerFactory() {
    /** NIKDY null (null = reflexní výchozí továrna = obejití pojistky, `27` kap. 2.4). */
    override fun createWorker(ctx: Context, trida: String, params: WorkerParameters): ListenableWorker {
        val koin = graf()
        val stav = koin?.getOrNull<StavStartu>()
        return when {
            stav !is StavStartu.Povoleno -> NoOpWorker(ctx, params)               // Result.failure(), nic neotevírá
            trida == DoslaniWorker::class.java.name -> DoslaniWorker(ctx, params, koin.get(), koin.get())
            trida == UpozorneniWorker::class.java.name -> UpozorneniWorker(ctx, params, koin.get())
            else -> NoOpWorker(ctx, params)                                        // neznámá třída (stará verze)
        }
    }
}
```

- **Práce (unikátní jména podle prostředí):**

| Jméno | Typ | Politika | Constraints | Spouštěč, limit |
|---|---|---|---|---|
| `eet-doslani-<p>` | OneTime, `setInitialDelay(d)` | `REPLACE` (core `naplanuj`), `KEEP` (start) | `CONNECTED` | `PLAN`, 8 min |
| `eet-sit-<p>` | OneTime, `setExpedited(RUN_AS_NON_EXPEDITED_WORK_REQUEST)` | `KEEP` | `CONNECTED` | `SIT`, 2 min [D] |
| `eet-pojistka-<p>` | Periodic 6 h | `KEEP` | `CONNECTED` | `POZADI`, 8 min |
| `eet-upozorneni-<p>` | OneTime, zpoždění do `cas` | `REPLACE`; `zrusUpozorneni` = `cancelUniqueWork` | – | – |

  `<p>` a vstupní data nesou jen název prostředí; worker ho přijme **jen** když odpovídá `PovolenaDb` z `overene.povoleneDb(false)` s režimem `PLNY` (porovnání s instancí, žádné `EetEnvironment.valueOf`/`entries` – P3/P4), jinak `Result.failure()` bez otevření DB (R1). Limit 8 min = rezerva pod 10min limitem WorkManageru.
- **REPLACE a běžící worker:** `REPLACE` zruší i **běžící** práci téhož jména (dokumentace WorkManageru). `core` volá `naplanuj` během dávky, kterou worker právě spustil → worker by se sám zrušil. Proto `PlanovacWorkManager` drží v paměti `bezi: Set<EetEnvironment>` (nastavuje worker) a `odlozeny: Map<EetEnvironment, Long>` (mono deadline). Během běhu se `naplanuj` jen uloží; worker v `finally` zapíše poslední odložený plán s `REPLACE` (svůj dokončený běh tím označí za zrušený – výsledek už nic neřídí). Zmizí-li proces dřív, kryje to opakování zastaveného workeru WorkManagerem, pojistka a `START`.
- **Worker:**

```kotlin
internal class DoslaniWorker(ctx, params, private val relace: RelaceDb, private val planovac: PlanovacWorkManager)
    : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val db = relace.povolenaPlna(inputData.getString(K_PROSTREDI)) ?: return Result.failure()   // R1
        val spoustec = spoustecZVstupu(inputData) ?: return Result.failure()                       // jen PLAN | POZADI | SIT
        return planovac.behem(db.prostredi) {
            when (val v = relace.otevri(db, Zalozeni.NEZAKLADAT)) {      // pozadí NIKDY nezakládá DB
                is OtevreniVysledek.Ok -> { v.core.fronta.zpracuj(spoustec, limitPro(spoustec)); Result.success() }
                is OtevreniVysledek.ChybaIo -> Result.retry()
                else -> Result.success()                                   // Chybi, Poskozena, SchemaNeodpovida, …: log, nic
            }
        }
    }
}
```

  Výsledek `zpracuj` se jen loguje (typ). Stav tržby worker nikdy nemění (`27` kap. 2.4).
- **Start ve stavu Povoleno** (`spustPraciNaPozadi`): `poStartu(povolene)` → `eet-doslani-<p>` `KEEP` bez zpoždění + `eet-pojistka-<p>` `KEEP`, registrace síťového callbacku a přijímače času. Ve stavu `Zablokovano` se nic z toho nevolá (WorkManager se neinicializuje); naplánované úlohy z dřívějška narazí na `NoOpWorker`.

### 7.5 Síť [P7-4]

- `ConnectivityManager.registerDefaultNetworkCallback` jednou za proces (jen `Povoleno`). Událost „dostupná“ = přechod na `NET_CAPABILITY_INTERNET ∧ NET_CAPABILITY_VALIDATED` **a** `onBlockedStatusChanged(blocked = false)` (Doze, Data Saver); první callback po registraci se nebere jako obnovení; debounce 2 s [D].
- Akce: v popředí přímo `zpracuj(SIT)` pro otevřená prostředí; na pozadí `poObnoveSite(p)` → expedited `eet-sit-<p>` pro povolená prostředí `PLNY` (worker DB otevře sám). `SIT` ruší globální backoff z `NEDORUCENO` (§ 20 „bezodkladně po pominutí příčiny“).
- Mimo běžící proces nic z toho neplatí; tam nastoupí constraint `CONNECTED` plánu (doslání nejpozději po uplynutí backoffu, ≤ 10 min) – vyhovuje lhůtě 48 h i R7.
- Varianty: A (doporučeno) výše. B jen constraint plánu – po obnovení sítě se čeká na konec backoffu (až 10 min), jednodušší. C foreground service (`dataSync`) po dobu čekajících tržeb – zamítnuto: trvalá notifikace, zákaz startu z pozadí (Android 12+), limit `dataSync` 6 h/24 h (Android 15), deklarace v Play.
- Expedited: na API 31+ JobScheduler bez FGS; kvóta podle standby bucketu, při vyčerpání běží jako běžná práce. `getForegroundInfo` se na 12+ pro expedited nevolá – ověří `work-testing` (O-3); kdyby ano, vrátit minimální notifikaci kanálu z kap. 7.8.

### 7.6 Omezení Androidu a dopad na lhůty

| Situace | Chování | Dopad na 48 h / R7 | Opatření |
|---|---|---|---|
| Doze (obrazovka zhasnutá, klid) | práce jen v okně údržby; síť blokovaná mimo okno; expedited méně omezené | zpoždění v řádu hodin | pojistka 6 h, R7 upozornění |
| standby bucket `rare`/`restricted` | práce zhruba 1× denně; expedited omezené | R7 může nastat, 48 h zpravidla ne | [fáze 4] návod „neomezovat baterii“ (bez `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) |
| `am kill` / systém zabije proces | WorkManager plán zůstává | žádný | – |
| **vynucené zastavení (force-stop)** | zrušeny úlohy i upozornění, nic se nespustí do ručního otevření (Android 15 „stopped state“ i bez boot broadcastu) | **riziko 48 h**, R7 nepřijde | dokumentovat; [fáze 4] text v onboardingu a v nápovědě; po otevření `START` + `poStartu` |
| restart telefonu | persistované úlohy WorkManageru (deklaruje `RECEIVE_BOOT_COMPLETED`) po prvním odemčení; aplikace není direct-boot aware | do prvního odemčení nic | – |
| letadlový režim | constraint `CONNECTED` čeká; po vypnutí callback → `SIT` | žádný | ruční test |
| aktualizace aplikace | úlohy zůstávají; první start `poStartu` | žádný | – |

### 7.7 Jeden proces (bz 13)

- Manifest: žádné `android:process` (CI M2); WorkManager bez `work-multiprocess`, takže `SystemJobService` a přijímače WorkManageru běží v hlavním procesu.
- Za běhu: `PokladnaApplication.onCreate` mimo hlavní proces nic nespustí; `RelaceDb` a `zarizeniTrezor` navíc `check` (jen log + odmítnutí, fail-closed) [D].
- Proč: registr DB (`RegistrDb`), zámek souboru trezoru, single-flight trezoru a dávka fronty (F9) jsou v paměti procesu; druhý proces by je obešel.
- Test: `JedenProcesTest` (kap. 11.1).

### 7.8 Upozornění R7 [P7-11]

- `naplanujUpozorneni(p, cas)` → `eet-upozorneni-<p>` se zpožděním `cas − ted` (core plán obnovuje při každé změně hranice). `core` ho volá **jen v PRODUKCI** – před onboardingem (fáze 4) se tedy nespustí.
- `UpozorneniWorker`: otevře DB (`NEZAKLADAT`), počká na první přepočet `fronta.stav` (≤ 5 s); `po24h > 0 ∨ po48h > 0` → notifikace; DB nejde otevřít → obecná notifikace „Evidence tržeb potřebuje pozornost“ (fail-safe).
- Kanál `evidence` (výchozí důležitost), text z Compose resources (`getString` mimo kompozici), **bez částek, čísel účtenek a EIČ**; `PendingIntent` explicitně na `MainActivity`, `FLAG_IMMUTABLE` (MainActivity intent stejně přepíše na `ACTION_MAIN`).
- `POST_NOTIFICATIONS` v manifestu; **žádost o oprávnění [fáze 4]** (onboarding). Bez oprávnění se jen zaloguje I.
- Varianty: A (doporučeno) plánování a zobrazení v 7d; B celé do fáze 4 (7d jen log) – riziko, že se na R7 zapomene, a `PlanovacOdesilani` by zůstal neúplný.

---

## 8. DI a životní cyklus (PR 7d)

### 8.1 Graf

```kotlin
// shared/commonMain di/ModulyProstredi.kt – jediné místo OtevreniParametry( a ktorEetOdesilacFactory( (P3)
internal fun moduloveProstredi(overene: OvereneProstredi, platforma: PlatformaPozadi): Module = module {
    single { StavPopredi() }
    single { PlanovacPopredi(get(), get<StavPopredi>().stav, platforma.hodiny, spust = { p, s -> get<RelaceDb>().zpracuj(p, s) }, platforma.pozadi) }
    single<PlanovacOdesilani> { PlanovacOdesilaniImpl(get(), platforma.pozadi) }
    single {
        val povolene = overene.povoleneDb(vyvojarskyRezim = false)            // scope vývojářského režimu [fáze 4]
        val odesilace = ktorEetOdesilacFactory(povolene.map { it.prostredi }.toSet())
        RelaceDb(overene, povolene) { db, zalozeni ->
            OtevreniParametry(db.prostredi, db.rezim, platforma.uloziste, platforma.trezor, platforma.hodiny, zalozeni,
                ParametryEet(odesilace, platforma.klice, get(), platforma.verzeAplikace), logger = getOrNull())
        }
    }
}
// expect: PlatformaPozadi(uloziste: UlozisteDb, trezor: ZarizeniTrezor, hodiny: Hodiny, klice: UlozisteKlicu,
//                         pozadi: PlanovacPozadi, verzeAplikace: Int)   // Android: versionCode z PackageInfo
```

- `modulyGrafu(Povoleno)` přidá `moduloveProstredi`; `Zablokovano` beze změny (žádná DB, trezor, plánovač – `PojistkaProstrediTest` rozšířit o `getOrNull<RelaceDb>() == null`, `getOrNull<PlanovacOdesilani>() == null`).
- `RelaceDb`:

```kotlin
internal class RelaceDb(overene: OvereneProstredi, povolene: Set<PovolenaDb>, parametry: (PovolenaDb, Zalozeni) -> OtevreniParametry) {
    /** db ∉ povolene → NeocekavanaChyba("NepovolenaDb") bez I/O; iOS: PRODUKCE → totéž do [iOS release] (P7-12). */
    suspend fun otevri(db: PovolenaDb, zalozeni: Zalozeni): OtevreniVysledek
    fun povolenaPlna(nazev: String?): PovolenaDb?          // jen pro worker (R1)
    fun otevrena(p: EetEnvironment): PokladnaCore?          // poslední Ok se zdravím OK
    suspend fun zpracuj(p: EetEnvironment, s: Spoustec)     // otevrena(p)?.fronta?.zpracuj(s); jinak nic
    val stav: StateFlow<Map<PovolenaDb, StavRelace>>        // pro UI [fáze 4] („evidence neběží“)
}
```

- **Logování (review #64):** výsledek otevření jen `simpleName` + `kod` (`ChybaIo.kod` = primární kód SQLite) nebo `NeocekavanaChyba.typ`; výjimka mimo `core` jen `t::class.simpleName`. Nikdy `t.message`, cesta, alias. Tag `Pozadi` (lokální konstanta jako `TAG_PROSTREDI`) [D].
- `zalozeni`: worker vždy `NEZAKLADAT`; UI v 7d (diagnostika) PG `ZALOZIT`, PRODUKCE `NEZAKLADAT` až do onboardingu [fáze 4].

### 8.2 iOS v 7d

`PlatformaPozadi` iOS: `ulozisteDb()`, `NepodporovanyTrezor`, `systemoveHodiny()` (příznak `false`), `KlicoveUloziste` (PR 4b), `PlanovacPozadi` no-op. PG na simulátoru tak dosílá v popředí. `RelaceDb` na iOS PRODUKCI neotevře (`NepovolenaDb`) – druhá vrstva vedle `TREZOR_BEZ_PODPORY`. **[iOS release]:** BGTaskScheduler (registrace při každém startu, při blokaci `setTaskCompleted(false)` + `cancelAllTaskRequests()`, `27` kap. 2.4), `NWPathMonitor`, `UIApplication` notifikace změny času, trezor, ochrana souborů.

---

## 9. Chybové stavy

| Stav | Kde | Reakce | Viditelnost |
|---|---|---|---|
| soubor trezoru vadný | trezor | `Nedostupny(-1002)`, nic se nepřepíše | `TrezorNedostupny`, K5 po 72 h; oprava (kap. 3.4) |
| I/O trezoru | trezor | `Nedostupny(-1001)` / zápis `false` | audit 1×/24 h, K5 |
| KeyStore přechodně | trezor | `Nedostupny(-1003)` ∈ `prechodneKody` | K5 jen varuje |
| schéma neodpovídá otisku | `core` 7b | `SchemaNeodpovida`, nic nezapsáno | log W; [fáze 4] UI |
| worker: prostředí mimo povolená | 7d | `Result.failure()`, bez I/O | log W |
| worker: `Zablokovano` / neznámá třída | 7d | `NoOpWorker` → `failure()` | log W (pokud existuje logování) |
| worker: `ChybaIo` | 7d | `Result.retry()` (WorkManager-backoff) | log |
| worker: jiný výsledek ≠ `Ok` | 7d | `success()`, nic | log; [fáze 4] stav relace |
| `naplanuj` selže (výjimka WorkManageru) | 7d | spolknout + log; časovač v popředí běží dál | – |
| notifikace bez oprávnění | 7d | nic | log I |
| jiný než hlavní proces | 7d | nic se nespustí | log W |

---

## 10. Bezpečnost (vstupy pro `bezpecak`)

| # | Hrozba | Opatření | Zbytek |
|---|---|---|---|
| H-T1 | úprava souboru trezoru (snížení stavu řady) | soubor jen v `noBackupFilesDir`, release není `debuggable`, mimo zálohu a D2D; součet jen proti poškození | root (U7, mimo rozsah `16` kap. 11) |
| H-T2 | přepsání dobrých dat po přechodné chybě | nečitelné/vadné se nepřepisuje; oprava jen výslovně s auditem | – |
| H-S1 | pozměněné schéma (odebraný trigger) | otisk per objekt, fail-closed bez zápisu | root vrátí objekt ve stejném znění |
| H-W1 | podvržená práce WorkManageru (jiné prostředí ve vstupu) | vstup jen název, porovnání s `povoleneDb`; DB WorkManageru jen pro aplikaci | root |
| H-W2 | obejití továrny reflexí | továrna nikdy `null`, `NoOpWorker` | – |
| H-R1 | podvržený broadcast změny času | `RECEIVER_NOT_EXPORTED`; reakce je jen `prepocitejCas()` (idempotentní, bez dat) | – |
| H-N1 | únik údajů notifikací (zamčená obrazovka) | text bez částek, čísel a EIČ | – |
| H-P1 | druhý proces obejde registr a zámky | CI M2, kontrola za běhu | budoucí knihovna s `android:process` → CI |
| H-B1 | záloha/D2D vynese DB nebo frontu | `noBackupFilesDir`, `allowBackup=false`, `dataExtractionRules`, CI M1/M7, ruční bmgr testy | cross-platform transfer (O-1) |
| H-C1 | MITM s uživatelskou CA | NSC jen `system`, bez `debug-overrides`, ruční test s proxy musí selhat | – |
| H-D1 | nové závislosti (WorkManager, Room transitivně) | review bezpecaka, `verification-metadata.xml`, Renovate | – |

---

## 11. Testy

### 11.1 Na zařízení (Motorola moto g06 Android 15 + emulátor `Pokladna_API_31`)

| Sada a příkaz | Test | Ověřuje | Merge |
|---|---|---|---|
| `:core:connectedAndroidDeviceTest` (7a) | `AndroidTrezorKontraktTest : ZarizeniTrezorKontrakt` | celá smlouva `24` kap. 2.2 nad skutečným AKS a souborem (adresář testu v `noBackupFilesDir`, aliasy s prefixem testu a úklid) | **[MERGE 7a]** obě zařízení |
| | `AndroidTrezorDoplnekTest` | vadný soubor (součet, hlavička, > 27, duplicita, 16 KiB) → `Nedostupny(-1002)` a soubor **bajtově beze změny** po `ulozStavRady`/`ulozCasFs`; `.tmp` po přerušení ignorován; 8 vláken × 50 zápisů → nic neztraceno, maximum správně; nová instance čte totéž; prostředí oddělená; 2 aliasy značky → nejnovější; selhání mazání → `true`; `odlozVadnyStav` přejmenuje, nesmaže; `prechodneKody`; `podporujeStavRady`; žádná metoda nehází | **[MERGE 7a]** |
| | `SystemoveHodinyAndroidTest` | kap. 4.2 | **[MERGE 7a]** |
| | `SpanekHodinTest` (opt-in `spanek=zacatek\|konec`) | kap. 4.2 | podmínka `SPANEK_OVEREN_ANDROID` |
| | `OtiskSchematuTest` (`commonTest`) (7b) | textová shoda otisku na SQLite 3.32 a 3.4x | **[MERGE 7b]** obě zařízení |
| | `MereniProdejeTest` (opt-in `mereni=1`) | `25` kap. 11: roční a pětiletý vzorek (tržby `POTVRZENA` + pokusy `PRIJATO`, část `CEKA`), p50/p95/max `prodejHotove` (100×), první prodej v běhu včetně čtení skutečného trezoru (`TestPlatforma.trezor()` – Android skutečný, JVM/iOS fake), scénář „potvrzení času před rokem“; výpis bez assertu | výsledek do `09` |
| `:androidApp:connectedDebugAndroidTest` (7d, nové, `work-testing`) | `WorkerFactoryTest` | `Zablokovano` (fake graf) → pro každou třídu i neznámou `NoOpWorker`, `failure`, žádné otevření DB; `Povoleno` → správný worker; nikdy `null` | **[MERGE 7d]** |
| | `DoslaniWorkerTest` | prostředí mimo povolená → `failure` bez I/O; PRODUKCE v debug → `failure`; DB chybí → `success`, soubor nevznikne; PG s `CEKA` a fake odesílačem → `zpracuj(PLAN)`; `ChybaIo` → `retry` | **[MERGE 7d]** |
| | `PlanovacWorkManagerTest` | jeden slot (`REPLACE`), `KEEP` při startu, běžící worker se `naplanuj` nezruší a odložený plán se zapíše po doběhnutí, `initialDelay`, `CONNECTED`, jména podle prostředí (`TestDriver.setInitialDelayMet`/`setAllConstraintsMet`) | **[MERGE 7d]** |
| | `JedenProcesTest` | ve workeru `Application.getProcessName() == packageName`; `PackageManager`: žádná komponenta s jiným `processName` | **[MERGE 7d]** |
| | `SitCallbackTest` | logika přechodů (validovaná/blokovaná) přes fake `NetworkCapabilities` | – |

### 11.2 JVM, host, iOS simulátor

| Sada | Test | Ověřuje |
|---|---|---|
| `:core:jvmTest` + iOS (7a) | `OpravaTrezoruTest` | `KOD_TREZOR_VADNY` → `opravTrezor` → audit `op=OPRAVA` před odložením, další prodej s prázdným stavem; jiné kódy → `NeniCo`; PG → `NeniCo`; K5 se `op=OPRAVA` nepočítá |
| | `StavCasuFlowTest` (rozšíření) | `monoNespolehlive` |
| `iosSimulatorArm64Test` (7a) | `NepodporovanyTrezorTest` | kap. 3.7; PRODUKCE prodej `TREZOR_BEZ_PODPORY`, PG prodej projde |
| `:core:jvmTest` (7b) | `OtiskMigraceJvmTest` | každý `N.db` po migraci ∈ povolené |
| `commonTest` (7b) | `SchemaNeodpovidaTest` | `DROP TRIGGER`, trigger navíc, změněné `WHEN`, `DROP INDEX`, tabulka/pohled navíc → `SchemaNeodpovida`; hlavní soubor bajtově beze změny, žádný řádek `udalost`, driver zavřený, opakované otevření totéž; `android_metadata`, `sqlite_stat1` po `ANALYZE` ignorovány; výpis bez SQL (`VypisyTest`) |
| | `OtiskNormalizaceTest` | bílé znaky, `null` sql |
| `:shared:testAndroidHostTest` + iOS (7d) | `PlanovacPoprediTest` | virtuální čas: slot nahrazuje, časovač jen v popředí, ON_STOP zruší a předá zbytek na pozadí bez rezervy, ON_START → `POPREDI` jen odemčeno, debounce, výjimka `spust` neshodí smyčku |
| | `PlanovacOdesilaniImplTest` | rezerva 60 s jen v popředí; `naplanuj` nehází |
| | `ModulyProstrediTest`, `PojistkaProstrediTest`, `KoinVerifyTest` | `OtevreniParametry` jen z `povoleneDb`; `Zablokovano` bez `RelaceDb`/plánovače; `verify()` obou grafů |
| | `RelaceDbTest` | nepovolená DB bez I/O; iOS PRODUKCE odmítnuta; log bez `message` (Kermit test writer) |
| `tools/ci` (7c, 7a) | `kontrola-manifestu.sh --samotest`, `kontrola-sql.sh --samotest` | M1–M8 včetně obejití (process v knihovně, `debug-overrides`, `src="user"`, `include`); nové výjimky Z12/Z12b vázané na přesnou cestu |

### 11.3 CI

7c: `kontrola-manifestu.sh` v jobu `jvm-android` nad debug i release APK. 7a/7b: kompilace `androidDeviceTest` (jako dnes), `:core:jvmTest`. 7d: kompilace `:androidApp:compileDebugAndroidTestKotlin`; device testy jen lokálně (`30`).

### 11.4 Ruční scénáře (Motorola, část emulátor)

| # | Scénář | Příkazy | Očekáváno |
|---|---|---|---|
| R-1 | Doze | `adb shell dumpsys battery unplug`; `adb shell dumpsys deviceidle force-idle`; … `unforce`; `battery reset` | tržba `CEKA` se odešle nejpozději v okně údržby / po `unforce` |
| R-2 | standby bucket | `adb shell am set-standby-bucket cz.ok3nko.pokladna.debug rare` (pak `restricted`, `active`); `am get-standby-bucket` | doslání zpožděné, ne ztracené; zapsat zpoždění |
| R-3 | zabití procesu | aplikace na pozadí, `adb shell am kill cz.ok3nko.pokladna.debug` | plán WorkManageru proběhne |
| R-4 | force-stop | `adb shell am force-stop …`; čekat přes plán | **nic se nespustí** do otevření; po otevření `START` odešle; zapsat do `11`/`17` |
| R-5 | restart | `adb reboot`, odemknout | po prvním odemčení proběhne plán (`dumpsys jobscheduler \| grep pokladna`) |
| R-6 | letadlový režim | `adb shell cmd connectivity airplane-mode enable` → prodej → `disable` | do několika sekund `SIT` a doslání (v popředí přímo, na pozadí expedited) |
| R-7 | změna času a pásma | Nastavení → ruční čas ±15 min, jiné pásmo, datum (vypnout automatický čas) | přijímač → `prepocitejCas()` (log), `StavCasu` se změní bez prodeje |
| R-8 | proxy + uživatelská CA | mitmproxy CA jako uživatelská, Wi-Fi proxy, ověřovací zpráva PG | TLS selže (`Nedoruceno`), do `09` S10 |
| R-9 | záloha / D2D | kap. 6.3 | bez dat |
| R-10 | spánek hodin | `SpanekHodinTest` | kap. 4.2 |
| R-11 | upozornění R7 | `PlanovacWorkManagerTest` s krátkým časem + `adb shell pm grant … android.permission.POST_NOTIFICATIONS` | notifikace bez částek a EIČ |
| R-12 | smazání dat | Nastavení → Vymazat data; `UlozisteKlicu`/diagnostika | aliasy AKS zmizely (ověření kap. 3.5) |
| R-13 | diagnostika WorkManageru | `adb shell am broadcast -a androidx.work.diagnostics.REQUEST_DIAGNOSTICS -p cz.ok3nko.pokladna.debug` | stav prací v logcatu (jen ladění) |

Přesný tvar `cmd connectivity airplane-mode` a případných `cmd alarm` ověří tester na API 31 a 35; záložně ručně v Nastavení.

---

## 12. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | OEM/Doze/standby zpozdí doslání | pojistka 6 h, R7, `START`; [fáze 4] návod k baterii |
| R2 | force-stop zastaví vše do otevření (48 h) | dokumentace, [fáze 4] texty; nejde technicky obejít |
| R3 | `REPLACE` zruší běžící worker | odložený plán, `PlanovacWorkManagerTest` |
| R4 | chybná konstanta otisku po aktualizaci zastaví evidenci všem | test na 3 cílech + migrace ze všech `N.db`; A je vratné aktualizací |
| R5 | `NOT_EXPORTED` nedoručí změnu času | ON_START + kontrola v prodeji; R-7 |
| R6 | expedited kvóta | `RUN_AS_NON_EXPEDITED`; constraint plánu |
| R7 | `monotonicVcetneSpanku = true` na OEM neplatí | `SpanekHodinTest`, kontrola za běhu (`29` 2.3) |
| R8 | nové závislosti, konflikt `androidx.sqlite`/Room | bezpecak, `:androidApp:dependencies`, verification metadata |
| R9 | Android 16+: zálohovací režim instancuje naši `Application` (opt-out z restricted mode) | záloha nic neobsahuje; `onCreate` jen plánuje (`KEEP`), nic nemaže |
| R10 | iOS PRODUKCE z Xcode Release | `TREZOR_BEZ_PODPORY` + `RelaceDb` neotevře; B-2 |
| R11 | velikost 7d | volitelné oddělení 7e (kap. 1) |

---

## 13. Rozhodnutí (souhrn)

| ID | Otázka | Doporučeno | Autor |
|---|---|---|---|
| P7-1 | rozdělení | A: 7c → [#68] → 7a ∥ 7b → 7d | ano |
| P7-2 | plánování a D-f | A: časovač v popředí (`commonMain`) + WorkManager vždy | ano |
| P7-3 | zdroj popředí | A: lifecycle kořenového Composable + keyguard | [D] |
| P7-4 | síť na pozadí | A: expedited `SIT`, bez FGS | ano |
| P7-5 | úložiště stavu řady a `casFs` | A: soubor + SHA-256, bez šifrování | ano |
| P7-6 | vadný soubor | A: cesta opravy s auditem, UI fáze 4 | ano |
| P7-7 | umístění | A: trezor a hodiny v `core`, ostatní `shared` | [D] |
| P7-8 | reakce na neshodu otisku | A: `SchemaNeodpovida`, nic nezapsat | ano |
| P7-9 | forma otisku | A: per objekt, povolené varianty z migrací | [D] |
| P7-10 | příznak spánku | A: zapnout v 7a po testu na Motorole | ano |
| P7-11 | upozornění R7 | A: v 7d, žádost o oprávnění fáze 4 | ano |
| P7-12 | iOS mezitím | A: trezor bez podpory + PRODUKCE neotevřít | [D] |
| P7-13 | UI požadavky (evidence neběží, odložení, oprava trezoru, PIN 2a, D8, H10) | A: fáze 4 (produkční DB do onboardingu neexistuje) | [D] |

---

## 14. Otázky pro autora

Doporučená varianta je první. Každou otázku položí řídicí session dialogem.

**P7-1 – Na kolik PR rozdělit práci na pozadí a platformní služby Androidu?**
- **A (doporučeno): čtyři menší PR** – ochrana dat hned (nezávisí na PR 8), po merge PR 8 souběžně trezor + hodiny a otisk databáze, nakonec práce na pozadí. Menší diffy, review jednou na konci zůstane spolehlivé, ochrana dat nečeká.
- B: dva PR – jádro (`core`) a aplikace (`shared` + manifest). Méně režie, ale větší diffy a ochrana dat čeká na PR 8.
- C: jeden PR. Diff kolem 4 000 řádků, review by bylo nespolehlivé.

**P7-2 – Jak plánovat další pokusy o odeslání tržeb?**
- **A (doporučeno): vlastní časovač, dokud je aplikace na obrazovce, a WorkManager vždy jako pojistka pro pozadí.** Přesné v popředí, nezávislé na WorkManageru, stejný kód poslouží i iPhonu; zdvojené spuštění fronta sloučí.
- B: jen WorkManager, spouštěč podle stavu v okamžiku běhu. Méně kódu, iPhone ale bude stejně potřebovat vlastní časovač.
- C: vlastní časovač a WorkManager až při odchodu do pozadí. Pád aplikace v popředí nechá frontu bez plánu do dalšího spuštění.

**P7-4 – Co udělat, když se na pozadí obnoví připojení k internetu?**
- **A (doporučeno): hned krátkou prioritní úlohou (expedited work) doslat čekající tržby.** Bez trvalé notifikace; při vyčerpané systémové kvótě poběží jako běžná úloha.
- B: nic zvláštního – počkat na naplánovaný pokus (nejvýš 10 min po obnovení sítě). Jednodušší, lhůty to splní.
- C: službu v popředí s trvalou notifikací. Nedoporučeno: omezení Androidu 12–15, trvalá notifikace, deklarace v Google Play.

**P7-5 – Kam na Androidu ukládat stav číselné řady a čas ověřený Finanční správou?**
- **A (doporučeno): malý soubor v úložišti aplikace mimo zálohy, s kontrolním součtem, bez šifrování.** Hodnoty nejsou tajné (jsou i v čísle účtenky), soubor přežije poškození databáze; součet odhalí poškození, ne úmyslnou úpravu (tu by stejně provedl jen root).
- B: soubor podepsaný klíčem z AndroidKeyStore (HMAC). Odhalí přenos souboru jinam, ale přidá další způsob selhání (ztráta klíče = nečitelný stav, blokace po 72 h).
- C: soubor šifrovaný klíčem z AndroidKeyStore (AES-GCM). Důvěrnost nepotřebujeme, nevýhody jako B.

**P7-6 – Co dělat, když je soubor se stavem číselné řady poškozený?**
- **A (doporučeno): nepřepisovat ho; prodej běží, po 72 h se zastaví; obsluha ho může výslovně „opravit“ (soubor se odloží, nesmaže, zapíše se audit).** Tlačítko v aplikaci přijde ve fázi 4, API a test hned.
- B: opravit automaticky při prvním zjištění (odložit a začít znovu) s auditem. Méně kroků, ale bez rozhodnutí obsluhy.
- C: jen dnešní pravidlo – po 72 h prodej stojí bez cesty ven. Odporuje požadavku z review („vadná položka nesmí zastavit prodej natrvalo“).

**P7-8 – Co když databáze při otevření neodpovídá otisku schématu (chybí nebo přebývá trigger, index…)?**
- **A (doporučeno): databázi neotevřít, nic do ní nezapsat ani ji nepřesunout; evidence stojí, dokud to nevyřeší aktualizace nebo obsluha.** Chyba v aplikaci se opraví aktualizací bez ztráty dat.
- B: zacházet s ní jako s poškozenou – automaticky odložit a založit novou. Chyba v aplikaci by odložila databázi všem uživatelům a neodeslané tržby by čekaly na fázi 4.
- C: otevřít jen pro čtení. Fronta stejně musí zapisovat, takže přínos jen pro export.

**P7-10 – Kdy začít věřit, že monotónní hodiny Androidu počítají i spánek telefonu (zapnou se blokace podle času FS)?**
- **A (doporučeno): v PR 7a po ručním testu spánku na Motorole** (telefon zamčený ≥ 30 min, výsledek do `09`). Je to dokumentované chování Androidu, test ho jen potvrdí; za běhu ho hlídá i kontrola každým měřením.
- B: až po pilotu. Do té doby by odchylka hodin od FS jen varovala.

**P7-11 – Má PR 7 už zobrazovat upozornění „tržby čekají déle než 24 h“?**
- **A (doporučeno): ano – naplánování i notifikace hned, žádost o oprávnění k notifikacím až v onboardingu (fáze 4).** Plánovač bude úplný a otestovaný.
- B: celé až ve fázi 4. Méně práce teď, riziko, že se na to zapomene.

---

## 15. Dopady na ostatní dokumenty (pro dokumentaristu)

| Dokument | Co změnit | Kdy |
|---|---|---|
| `12` fáze 3 | řádek PR 7 rozdělit na 7c, 7a, 7b, 7d (odkaz `32`); po merge odškrtnout po částech; ř. 65 (KDoc, `MereniProdejeTest`) → 7a; ř. 71–72 → 7c (iOS část → „iOS release“) | po schválení / po merge |
| `12` fáze 4 | doplnit: žádost o `POST_NOTIFICATIONS`; UI „evidence neběží“ (`RelaceDb.stav`); odložení obsluhou pro `ChybaIo(cekaPriznak)`, `PoskozeniNepotvrzeno(true)`, `SchemaNeodpovida`; oprava trezoru za PINem; PIN 2a, D8, H10, nápověda k hodinám; texty o force-stop a omezení baterie; scope vývojářského režimu | po schválení |
| `12` „iOS release“ | `IosZarizeniTrezor` podle kap. 3.7 + kontrakt na iPhonu; hodiny iOS s příznakem po testu spánku; BGTask a `NWPathMonitor` nad `PlanovacPozadi`; `RelaceDb` povolí PRODUKCI | po schválení |
| `00` | řádek `32` | po schválení |
| `11` | příkazy `:androidApp:connectedDebugAndroidTest`, `SpanekHodinTest` (argumenty), `kontrola-manifestu.sh`, skripty bmgr, Doze/bucket/force-stop příkazy (kap. 11.4); Z12/Z12b nové výjimky; `MereniProdejeTest` už existuje | s PR |
| `16` | kap. 3.4: `Hodiny` (`SystemoveHodiny`, příznak), trezor Android (soubor `noBackupFilesDir/trezor`, kódy, `odlozVadnyStav`), „implementuje `core`/`shared`“, `Konektivita` zrušit (síť řeší `shared`); kap. 3.5: krok 6c otisk; kap. 5.12: skutečná práce na pozadí odkazem na `32`; kap. 11: hrozby H-T1–H-B1 | po merge 7a/7b/7d |
| `17` | kap. fronta: doslání po obnovení sítě (`SIT`), force-stop zastaví doslání do otevření (48 h) | po merge 7d |
| `22` | kap. 2.1/4: `SchemaNeodpovida`; kap. 15: řádky PR 7 → splněno / přesunuto do fáze 4 (UI) / iOS release | po merge 7b, 7d |
| `24` | kap. 2.2: Android úložiště a kódy; kap. 14: řádky PR 7 splněny (kontrakt na zařízení, přechodné kódy, soubor K6, vadná položka); K5 poznámka „nejstarší neukončená chyba“ – beze změny | po merge 7a |
| `25` | kap. 11: `MereniProdejeTest` hotov; kap. 15/17: řádky PR 7 | po merge 7a |
| `27` | kap. 2.4 PR 7 Android splněno (factory, `KEEP`, `sharedUserId`); kap. 4.4: kontrola manifestu (M1–M8), AAB dál otevřené | po merge 7c/7d |
| `28` | kap. 2.2 smlouva `Hodiny` splněna; 7.3/7.4 skutečné spouštěče (tabulka kap. 7.3); R10 uzavřeno | po merge 7d |
| `29` | kap. 11 splněno (7a, 7d), zbytek fáze 4; `monoNespolehlive` | po merge 7a |
| `30` | nové sady (`androidApp` device test, kontrola manifestu), ruční scénáře R-1–R-13 | po merge 7d |
| `19` | kap. 5: NSC hotovo; S10 Android výsledek | po 7c |
| `09` | S10 (proxy), S11 (záloha/D2D), spánek hodin, `MereniProdejeTest`, R-scénáře | po ručních testech |
| `08` | stack: WorkManager 2.12.0 (+ `work-testing`) | po merge 7d |
| `14` | CI job: `kontrola-manifestu.sh` | po merge 7c |
| `21` | checklist vydání: kontrola manifestu nad podepsaným APK (a AAB) | po merge 7c |
| `PRIVACY.md` | „ověřeno na zařízení (datum)“; zmínit notifikace bez osobních údajů; WorkManager neukládá osobní údaje | po 7c a 7d |
| `CLAUDE.md` | beze změny | – |

---

## 16. Otevřené položky (ověří koder/tester)

- **O-1** `<cross-platform-transfer>` bez `platform-specific-params` (kap. 6.1).
- **O-2** smazání dat aplikace maže aliasy AndroidKeyStore (R-12).
- **O-3** WorkManager na API 31+ u expedited nevolá `getForegroundInfo`; limit běhu expedited (zvoleno 2 min).
- **O-4** doručení `TIME_SET`/`TIMEZONE_CHANGED`/`DATE_CHANGED` přijímači `RECEIVER_NOT_EXPORTED` (R-7).
- **O-5** `aapt2 dump xmltree` u `res/xml` v APK (zkompilované XML) – cesty souborů po kompilaci zdrojů.
- **O-6** shoda textu `sqlite_master` mezi JVM, Androidem 12 a iOS (`OtiskSchematuTest`).

---

## Odkazy

- Interní: viz „Vazby“.
- Android (ověřeno 15. 12. 2026):
  - [WorkManager – releases](https://developer.android.com/jetpack/androidx/releases/work) (2.12.0, 23. 9. 2026; `work-runtime-ktx` prázdné od 2.9)
  - [WorkManager – custom configuration](https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration) (odebrání `WorkManagerInitializer`, `Configuration.Provider`)
  - [WorkManager – define work](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work) (expedited, kvóty, backoff)
  - [WorkManager – manage work](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work) (`REPLACE` ruší i běžící práci, limit 10 min)
  - [Broadcasts](https://developer.android.com/develop/background-work/background-tasks/broadcasts) (`ContextCompat.registerReceiver`, `RECEIVER_NOT_EXPORTED` a systémové broadcasty)
  - [Auto Backup](https://developer.android.com/identity/data/autobackup) (`data-extraction-rules`, `noBackupFilesDir` vždy vyloučen, D2D u `allowBackup=false`)
  - [Test backup and restore](https://developer.android.com/identity/data/testingbackup) (bmgr, D2D test mode)
