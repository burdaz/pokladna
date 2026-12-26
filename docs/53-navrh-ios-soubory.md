# 53 – Návrh: soubory, sdílení a tisk na iPhonu (iOS-B)

Verze v2, 24. 12. 2026, architekt. Zapracované posudky kontrolora EET, oponenta a bezpecaka (kolo 1 ze 2, kap. 0.1). **Stav: schváleno autorem 24. 12. 2026, Q1–Q12 a Q14 varianta A; 26. 12. 2026 změna na Q14 B (kap. 4.1, oprava uložení do iCloud Drive a Nextcloudu).** U Q13 změna: opravu verze udělá iOS-B v B1b, protože iOS-A skončilo. Výjimka Z12/Z12b pro `SouboryExportuIos.kt` a `UlozisteTiskarnyIos.kt` je schválená na přesné cesty se samotestem. Stav PR:
- B0 sloučené (#169).
- B1a sloučené (#173).
- B1b hotové ve větvi `feat/ios-soubory` 25. 12. 2026.
- B2 (tisk BLE, kap. 6) hotové ve větvi `wip/ios-tisk-ble` 25. 12. 2026. Ověřeno na simulátoru; na iPhonu (11.3/7) zatím ne.

**Zadání (řídicí session, fáze „iOS release“ v `12`):** na iPhonu dotáhnout import `.p12` ze souboru, export CSV a zálohu, obnovu ze zálohy, sdílení PDF účtenky, tisk přes BLE a licence knihoven jen v iOS binárce. Souběžně běží iOS-A (`52`, větev `feat/ios-platforma`): trezor v Keychainu, klíč certifikátu, BGTaskScheduler, ochrana souborů DB, pojistka prostředí, pád do logu. Do jeho oblasti tento návrh nesahá, překryvy jsou v kap. 9.

**Vazby:** `31` (import certifikátu) · `35` kap. 7.7 · `40` kap. 6.3 (`SouboryExportu`, R2) · `41` (záloha, formát v1, kap. 2.3, 6.4) · `43` (obnova, kap. 2.3, 2.7) · `16` kap. 6.6.2 · `24` (klon, nové Z) · `34` kap. 8, U23 · `47` (tisk, kap. 3, 5.1, 5.4, U-A, řádek „později / iOS release“) · `51` (logo, UV2) · `08` (omezení iOS) · `21` (verze) · `12` ř. 142–150 · `13` · `15` · `30`.

**Verze z `gradle/libs.versions.toml` a `verification-metadata.xml`:** Compose MP 1.11.1, FileKit 0.15.0, Kable 0.46.0, skiko 0.144.6 (skia-pack `m144-22f58c9fd4`), Kotlin 2.4.21. **Žádná nová závislost** – vše stojí na FileKit, Kable a platformních knihovnách iOS (`platform.zlib`, `platform.CoreCrypto`, Foundation, UIKit, CoreBluetooth, CoreGraphics).

---

## 0. Shrnutí

| Oblast | Stav v kódu dnes | Doporučení (varianta A) | PR |
|---|---|---|---|
| 0 Verze aplikace na iOS | `VERZE_APLIKACE_IOS = 1` → **každá obnova zálohy z Androidu skončí `NovejsiVerze`**; blokace „po aktualizaci“ se na iOS nikdy neuvolní | `MAJOR*10000+MINOR*100+PATCH` z `CFBundleShortVersionString` (= `version.properties`), čistá funkce testovaná v CI; dělá iOS-A (Q13) | iOS-A (nebo mini-PR) |
| 1 Import `.p12` | výběr i čtení jsou ve `commonMain` přes FileKit a na iOS se už spouští. **FileKit 0.15 security-scoped přístup u `source`/`size` má.** Chybí jen koordinace souborů (iCloud) | beze změny kódu, ověřit na iPhonu; jen při prokázaném selhání doplnit koordinaci (Q4) | B1b (test) |
| 2 Export CSV a záloha | `SouboryExportuIos` = stub, `exportDatDostupny() = false`, `BaleniZalohy.Nepodporovano` | `SouboryExportuIos` nad NSURL (koordinovaný zápis a čtení, úloha na pozadí, kopie v `tmp/export-csv`); ZIP zálohy na iOS vlastní minimální implementací (`platform.zlib` + CommonCrypto) | B1a + B1b |
| 3 Obnova | výběr souboru je společný; `precti` na iOS vrací `Nepodporovano`, `UpravySouboruIos.zapisProudove` hází `UnsupportedOperationException`, balení chybí | stejné `SouboryExportuIos.precti` (limit 64 MiB, nedůvěryhodný vstup), proudový zápis `ObnovaTmp`, rozbalení ZIP na iOS, přenosový vektor z JVM | B1a + B1b |
| 4 PDF účtenky | **hotovo**: `PdfUctenkyIos` tvoří PDF (`tmp/uctenky`, `NSFileProtectionComplete`), sdílení přes společné `sdilejUctenku`, úklid 24 h | omezit cíle sdílení (`excludedActivityTypes`), ruční ověření | B1b |
| 5 Tisk BLE | `BluetoothUi.ios.kt` = `BezBluetooth`, `TiskPlatformy` v grafu iOS chybí, `SystemovyTisk.ios` = `null`; `NSBluetoothAlwaysUsageDescription` už v `Info.plist` je; Kable je v `commonMain` | adaptér `PlatformaBleIos` nad Kable, `KreslicRastruIos` (CoreGraphics), profil v Application Support, zámek v paměti; AirPrint nedělat | B2 |
| 5b Logo | **hotovo v B3** (`feat/ios-logo`, 25. 12. 2026): dekodér `CGImageSource` (`51` kap. 7.2, 18), výběr ze Souborů jen PNG a JPEG, oprava loga v PDF | zbývá ruční ověření na iPhonu | B3 |
| 6 Licence | `licence-knihoven.md` nemá knihovny ze skiko | oddíl „Jen v aplikaci pro iPhone“ s plnými texty, seznam ověřený nad hotovým frameworkem | B0 |

**Rozdělení PR (doporučeno, Q2 A):** B0 licence → B1a `core` (ZIP a proudový zápis obnovy na iOS) → B1b `shared` (soubory, sdílení, zapnutí exportu) → B2 tisk BLE → B3 logo (po UV2). Oprava verze (Q13) musí být v `main` dřív, než se obnova na iOS zapne. Odhad je v kap. 8.

### 0.1 Recenze kolo 1 → řešení

| Nález | Řešení v v2 | Kap. |
|---|---|---|
| ke + op [KRIT]: `VERZE_APLIKACE_IOS = 1` → obnova z Androidu vždy `NovejsiVerze` (`ObnovaZalohyDb.kt:376`) | nový bod 0: kód verze z `CFBundleShortVersionString` stejným schématem jako `versionCode`; nejmenší změna = čistá funkce `kodVerze` + jedno volání v `PokladnaDi.ios.kt`; dělá iOS-A (Q13); test obnovy s `aplikace` > 1 | 1.1, 5, 9, 11 |
| ke [DŮL]: přenosový vektor bez EET případů | vektor z JVM: tržba CEKA bez pokusu, rozpracovaná QR, storno; ověření `data_xml` bajt po bajtu a znovusestavení Dat validátorem (`dat_trzby` v `Europe/Prague`) na JVM i iOS | 5, 11.1 |
| ke [DROB]: „certifikát v záloze není“ | opraveno: DER, otisk a alias v záloze jsou, chybí jen klíč. Keychain přežije odinstalaci. **Oprava 25. 12.:** po obnově se klíč nepoužije, protože obnova mění instalaci (K2 A), a `.p12` se importuje znovu | 5, 11.2, 11.3 |
| ke [DROB]: obnova jen na telefonu bez tržeb je na iPhonu autora destruktivní | krok 11.3/6 jen s předchozím souhlasem autora, jinak na simulátoru | 11.3 |
| op [KRIT]: FileKit 0.15 scoped přístup má | **ověřeno ve zdroji tagu 0.15.0** (`jvmAndNativeMain/PlatformFile.jvmAndNative.kt`: `source`/`sink` přes `ScopedRawSource`/`ScopedRawSink`, `size`/`exists` přes `withScopedAccess`). Kap. 1, 3 a R1 opraveny, `nactiVybrany` vypuštěno, Q4 přeformulována | 1, 3, 10 |
| op [DŮL]: saver cíl po výběru smaže, po zrušení zůstane zástupný soubor v `tmp/` | **ověřeno ve zdroji** (`FileKit.ios.kt` ~ř. 160–175: `removeItemAtURL(nsUrl)` vybraného cíle, při zrušení jen `resume(null)`). Popsáno v R1, ruční test, úklid kořene `tmp/`, rozhodnutí A × B jako Q14 | 4.1, 10, 11.3 |
| op [DŮL]: `ensureActive()` v bloku koordinátoru | zrušení jen přes `zruseno()`; při zrušení nebo vypršení limitu `NSFileCoordinator.cancel()` | 2.2 |
| op [DŮL]: aplikace na pozadí se uspí | `UlohaNaPozadiIos` (`beginBackgroundTaskWithExpirationHandler`) kolem zápisu, ověření, kopie a obnovy; ruční test | 2.4, 11.3 |
| op [DŮL]: testy ZIP v `commonTest` nad produkčním zlib | sada v `core/commonTest` nad `expect fun kompreseProTest()`, fuzz s pevným seedem a časovým limitem; pozor na „dummy“ bajt `Inflater(nowrap)` | 4.2, 11.1 |
| op [DŮL]: statický framework a `-lz` | `OTHER_LDFLAGS = $(inherited) -lsqlite3 -lz` sladěné s iOS-A (`8a366b5b`), ověření Archive | 4.2, 9 |
| op + bz [DŮL/DROB]: pravidla parseru | kap. 4.2 přepsána: příznaky výčtem, jen metoda 8, deskriptor 16 B, EOCD, `extra` TLV, u32 jako `Long`, `prvniManifest` z offsetu 0 bez kontroly počtu, `rozbalDb` s `MAX_DB`, jedna průchodová funkce | 4.2 |
| op [DROB]: jetsam místo OOM | R11 opraveno, hlídání paměťové špičky | 10, 11.2 |
| op + bz [DROB]: `povolena`, `newURL`, `stop` jen po `start`, rychlé odmítnutí | celé `NSHomeDirectory()`, obě strany přes `realpath`; doplněno | 2.2 |
| op [DROB]: Kable `CentralManager` je singleton | 6.4: stav z Kable (`Bluetooth`/`CentralManager`), záložně vlastní jediný `CBCentralManager` jen pro stav; test hlídá jen obal | 6.3, 6.4 |
| bz [DŮL]: `ProudKomprese` a `usePinned` | `z_stream` a buffery v `nativeHeap` vlastní proud, jedno volání `zpracuj` v jednom `usePinned`, chybové kódy → `poskozeny`, ochrana proti smyčce | 4.2 |
| bz [DŮL]: heslo a klávesnice | ruční ověření je **podmínkou sloučení B1b**; výslovné `KeyboardOptions(Password, autoCorrectEnabled = false)` | 3 |
| bz [DROB]: sdílení | `excludedActivityTypes` přes `addOptionUIActivityViewController`, `completionWithItemsHandler` se nepřepisuje, upozornění obecné | 4.1, 4.3 |
| bz [DROB]: `asCopy`, nulování | Inbox kopie se maže hned po přečtení, buffer `.p12` alokovaný jednou a nulovaný | 3, 4.1 |
| bz [DROB]: výjimky přes Obj-C, pozorovatelé | pravidlo rozšířeno na `NSNotificationCenter` a lambdy `addOption…`, odebírání v `DisposableEffect` | 2.2, 6.2 |
| bz [DROB]: třída ochrany `ObnovaTmp`, vyloučení ze zálohy | test třídy po přejmenování; kap. 9 doplněna | 4.2, 9 |
| bz [DROB]: Bluetooth `restricted`, power alert | nový stav `OMEZENY`; `ShowPowerAlert = false`, pokud to Kable dovolí | 6.3 |

---

## 1. Současný stav na iOS (ověřeno v kódu, větev `feat/ios-soubory` z `098b7487`; FileKit ve zdroji tagu 0.15.0)

**Funguje:**

- `PdfUctenkyIos` (shared/iosMain): `UIGraphicsPDFRenderer`, `tmp/uctenky`, `NSFileProtectionComplete`, atomický zápis, úklid jen regulárních souborů s názvem účtenky starších 24 h (při startu a před zápisem). Má výjimku Z12/Z12b v `tools/ci/kontrola-sql.pl`.
- Sdílení PDF a logu: společné `sdilejUctenku` a `sdilejLog` → `FileKit.shareFile` → `UIActivityViewController` nad nejvyšším view controllerem aktivní scény. Na iPhonu (jen `TARGETED_DEVICE_FAMILY = 1`) popover neřešíme.
- Výběr souboru: `rememberVyberP12`, `ObnovaRoute` a `VyberUmisteni` jsou ve `commonMain` přes FileKit. Ověřeno ve zdroji 0.15.0:
  - **Otevření:** `UIDocumentPickerViewController(forOpeningContentTypes:)` bez `asCopy`. Soubor se otevírá na místě a URL je security-scoped.
  - **Čtení:** `PlatformFile.source()` a `sink()` v `jvmAndNativeMain` (`PlatformFile.jvmAndNative.kt`) volají `startAccessingSecurityScopedResource()` a `stop…` v `onClose` (`ScopedRawSource`/`ScopedRawSink`). `size()` a `exists()` běží přes `withScopedAccess`. Dnešní `readBytes()` tedy na iOS scoped přístup **má**. Chybí jen `NSFileCoordinator`, takže iCloud soubor, který ještě není v telefonu, nemusí jít přečíst.
  - **Uložení:** `forExportingURLs: [zástupný soubor]` bez `asCopy`. Prázdný zástupný soubor vzniká v **kořeni** `NSTemporaryDirectory()` pod navrženým názvem. **Po výběru FileKit vybraný cíl smaže** (`removeItemAtURL(nsUrl)`) a vrátí jeho URL. Při zrušení jen `resume(null)`, zástupný soubor v `tmp/` zůstane.
  - **Sdílení:** `FileKitShareSettings.addOptionUIActivityViewController(shareVC)` dovolí upravit `UIActivityViewController` (např. `excludedActivityTypes`).
  - **Zrušení:** `null`. Všechny tři toky ho už ošetřují (`SouborP12` nic, `TokUlozeni.zrusVyber`, `ObnovaViewModel.vybrano(null)` nic).
- Import `.p12` v `eet`: `P12Import.ios.kt` (`SecPKCS12Import`, `MAX_P12_B` před parsováním). Heslo jako `CharArray`, `SouborP12` drží bajty jen v `remember` a nuluje je.
- Nedůvěryhodné čtení DB: `CteciSpojeniIosNeduveryhodne` (READONLY/NOFOLLOW, `immutable`, DEFENSIVE, `TRUSTED_SCHEMA = 0`, limity, rozpočet času) i zápisová varianta pro `integrity_check` kopie obnovy. `UlozisteIos` je napojené.
- Snímek pro zálohu: `UpravySouboruIos.cestaProSqlite`/`ochranSnimek` (VACUUM INTO) existují.
- `Info.plist`: `NSBluetoothAlwaysUsageDescription` už je. Jiné klíče B1/B2 nepotřebují.

**Stub, chyba nebo chybí:**

| Místo | Stav |
|---|---|
| `shared/iosMain/di/PokladnaDi.ios.kt:29` | `VERZE_APLIKACE_IOS = 1` (kap. 1.1) |
| `shared/iosMain/export/SouboryExportuIos.kt` | všechny metody `Chyba("Nepodporovano")`, `uklid()` nic |
| `shared/iosMain/export/ExportDostupny.ios.kt` | `false` → skryté Export a záloha, připomenutí, otázka „Máte zálohu?“, roční mazání (`MazaniIosTest`) |
| `core/commonMain/UlozisteDb.kt` | iOS `baleni = BaleniZalohy.Nepodporovano`; `BaleniZip` jen v `jvmCommon` |
| `core/iosMain/db/UpravySouboruIos.zapisProudove` | `UnsupportedOperationException` |
| `core/iosMain/platform/ZarizeniTrezorIos.kt` | `NepodporovanyTrezor` (iOS-A) |
| `shared/iosMain/printing/BluetoothUi.ios.kt` | `BezBluetooth` (`NEDOSTUPNY`) |
| `shared/iosMain/uctenka/SystemovyTisk.ios.kt` | `null` |
| `TiskPlatformy` v Koinu na iOS | chybí → `PokladnaNavHost` řádek ani obrazovku Tiskárna nenabídne |
| `PrivacyInfo.xcprivacy` | v `iosApp` není (kap. 9, bod 9) |
| `strings_zaloha.xml` `backup_dialog_downloads` | „Soubor ve složce Stažené…“ – na iPhonu žádná složka Stažené není (kap. 4.3) |

### 1.1 Verze aplikace na iOS (kritické, překryv s iOS-A)

- **Dnes:** `platformaPozadi().verzeAplikace = { VERZE_APLIKACE_IOS }` = 1. Hodnota jde do:
  - obnovy (`ObnovaZalohyDb.novejsiAplikace`: `verzeAplikace > 0 && m.aplikace > verzeAplikace`). Záloha z Androidu 0.3.0 má `aplikace = 300` → **vždy `NovejsiVerze`**;
  - manifestu záloh vytvořených na iOS (`aplikace = 1`);
  - fronty EET (`ParametryEet.verzeAplikace`: aktualizace uvolní blokace `SYSTEMOVA` a `ODPOVED_PROSTREDI`). Ty se na iOS nikdy neuvolní.
- **Požadavek:** stejné schéma jako `versionCode` (`13`, `21`): `MAJOR*10000 + MINOR*100 + PATCH` z `CFBundleShortVersionString`. To je `MARKETING_VERSION` z `version.properties` přes `Config.xcconfig`, `CFBundleVersion` je totožné.
- **Nejmenší změna:**
  ```kotlin
  // shared/commonMain (čistá funkce, JVM test v CI)
  internal fun kodVerze(marketing: String): Int?     // "0.3.0" → 300; jen ^\d{1,2}\.\d{1,2}\.\d{1,2}$, jinak null
  // shared/iosMain/PokladnaDi.ios.kt
  verzeAplikace = { kodVerze(NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "") ?: 0 }
  ```
  `null` → 0 = „neznámá“ (obnova kontrolu přeskočí stejně jako dnes na JVM, do logu varování). Formát hlídá už `check-version.sh`. Konstantu i `TODO PR 7` nahradí.
- **Kdo (Q13):** doporučeno **iOS-A**, protože `TODO PR 7` u konstanty i soubor `PokladnaDi.ios.kt` jsou jeho. B1b na tom závisí: obnova se na iOS zapne až s opravou v `main`. Kdyby se iOS-A protáhlo, oprava půjde jako samostatné mini-PR `fix/ios-verze`, které iOS-A pak jen převezme.
- **Jednorázový dopad:** první spuštění s opravou vypadá jako aktualizace (1 → 300) a uvolní blokace `SYSTEMOVA`/`ODPOVED_PROSTREDI`. To je žádoucí, iOS je zatím jen PG.

---

## 2. Společný základ: přístup k vybranému souboru na iOS

### 2.1 Most Compose MP ↔ UIKit

- **Varianta A (doporučeno): FileKit, žádný vlastní most.** Výběr, uložení a sdílení prezentuje FileKit sám. Žádná nová závislost ani Swift kód, `iOSApp.swift` a `ContentView.swift` se nemění.
- B: vlastní `UIDocumentPickerViewController` přes `LocalUIViewController.current` (`androidx.compose.ui.uikit`) a delegát v iosMain. Plná kontrola (`asCopy`), ale duplikuje FileKit a společný kód by potřeboval `expect` launcher. Záloha pro Q14 B a pro R1.
- C: Swift most (`UIViewControllerRepresentable` + callback). Ne.

#### Vlastní výběr souboru na iOS (fix po pádu, 25. 12. 2026)

- **Příčina:** v FileKitu (0.15.0 i 0.17.1) `callPicker` převede delegáta `UIDocumentPickerViewController` na `suspendCancellableCoroutine` a bez jednorázového příznaku volá `continuation.resume`. UIKit volá delegáta z dokončení zavírací animace (`_callDelegateWithSelectedURLsAndDismiss`) a při dvojím výběru přijde druhé `resume`; `alreadyResumedError` projde přes hranici Objective-C a proces skončí SIGABRT. Stejný vzor má saver (`forExportingURLs`) a PHPicker.
- **Řešení (rozhodnutí autora, varianta A):** společné `expect` `rememberVyberSouboru` a `rememberUlozeniSouboru` (`shared/.../soubory/VyberSouboru.kt`). Android `actual` je dnešní launcher FileKitu beze změny. iOS `actual` (`DelegatVyberu`, `SpoustecVyberu`) má vlastní picker s jednorázovým (atomickým) příznakem v delegátu, výsledek přes `Channel.trySend`, bez výjimky z bloku Objective-C, silnou referencí na delegáta po dobu výběru, ignorováním druhého spuštění a zavřením gestem jako zrušením. Výsledek zůstává `PlatformFile?`, navazující kód se nemění.
- **Zobrazení je asynchronní (nález ručního průchodu 25. 12. 2026):** `UIDocumentPickerViewController` čeká na vzdálenou službu, naměřeno 4 s po čistém startu. Do té doby jsou `presentedViewController` i `presentingViewController` nil. První verze opravy se ptala hned po `presentViewController`, picker označila za nezobrazený, uvolnila delegáta a výběr se ztratil. Teď se předem ověří, že presenter nic nezobrazuje (jinak `onError`), a načítající se picker platí za viditelný (`OdkazNaPicker`, zastaralý až po 30 s bez `completion`).
- **Ověřeno skutečným UIKitem** (dočasný simulátor iOS 27.2, XCUITest mimo repo): při dvojklepnutí na soubor přijde `didPick` skutečně dvakrát, druhý se ignoruje.
- **Opuštění obrazovky** (pojistka; klepnutí na „Zpět“ během načítání se v průchodu neprovedlo, zavření pickeru proto ověřují jen unit testy): otevřený picker se zavře, načítající se hned po zobrazení; delegát do té doby žije, aby se uklidil cíl saveru. Picker jiné obrazovky, který se teprve načítá, nový výběr odmítne (`onError`).
- **Známá omezení:** načítání delší než 30 s s novým klepnutím zahodí výsledek starého pickeru; klepnutí během zavírací animace skončí `onError` (u `.p12` a obnovy bez hlášky, stačí klepnout znovu).
- **Log:** jen druh události a počet souborů, tag `Ui`; nikdy název ani cesta.
- **Saver** zachovává chování FileKitu (Q14 A, úklid v `SouboryExportuIos`, `export_err_write_ios`): prázdný zástupný soubor s navrženým názvem v kořeni `NSTemporaryDirectory()`, po výběru se vybraný cíl smaže, výsledek `PlatformFile(nsUrl)`.
- **Logo** je od B3 na vlastním výběru `rememberVyberSouboru(druh = OBRAZEK_LOGA)` (filtr jen PNG a JPEG, ze Souborů; logo jen ve Fotkách je nutné nejdřív uložit do Souborů). Na Androidu zůstává FileKit Photo Picker (`FileKitType.Image`). Dekodér i rizika viz `51` kap. 7 a 18.
- **Upstream** se nehlásí (rozhodnutí autora).

### 2.2 `PristupUrlIos` (shared/iosMain, nový interní helper)

Jediné místo, kde `SouboryExportuIos` čte a píše **cizí** URL (z výběru).

```kotlin
internal object PristupUrlIos {
    /** file URL mimo kontejner aplikace, jinak null (NeplatnyCil, bez I/O). */
    fun povolena(soubor: PlatformFile, kontejner: String = kanonicky(NSHomeDirectory())): NSURL?

    /** start…; stop… jen když start vrátil true (jako FileKit); `start == false` se toleruje (sandbox, simulátor). */
    inline fun <T> sPristupem(url: NSURL, blok: () -> T): T

    /**
     * NSFileCoordinator.coordinateReadingItemAtURL(options = 0) { newURL -> … } – čte se z `newURL`. Rychlé odmítnutí
     * podle NSURLFileSizeKey > limit (jen odmítnutí, přijetí rozhoduje počítadlo). NSInputStream po 64 KiB přímo do
     * předem alokovaného pole, nejvýš limit + 1 B. Zrušení jen přes [zruseno].
     */
    suspend fun ctiKoordinovane(url: NSURL, limit: Int): CteniSouboru

    /** coordinateWritingItemAtURL(options = ForReplacing) { newURL -> NSData.writeToURL(newURL, options = 0) }. */
    suspend fun zapisKoordinovane(url: NSURL, bajty: ByteArray): VysledekSouboru

    /** Do výsledku a logu jen `NSError.domain:code` (localizedDescription nese cestu a název). */
    fun typ(chyba: NSError?): String
}
```

Pravidla:

- **Kanonizace:**
  - `kontejner` i cíl přes `realpath(3)` (vzor `kanonicky()` v `UlozisteIos.kt`; `/var` × `/private/var`);
  - cíl, který po saveru už neexistuje, se kanonizuje přes rodičovský adresář + poslední složku;
  - odmítá se **celé** `NSHomeDirectory()` (Library, tmp, Documents) a jiné než `file://`;
  - kontejner se dá v testech podstrčit.
- **Zrušení bez výjimky přes Obj-C:** `ctiKoordinovane`/`zapisKoordinovane` běží na `Dispatchers.IO`. `invokeOnCancellation`/`invokeOnCompletion` úlohy nastaví atomický příznak `zruseno` a zavolá `NSFileCoordinator.cancel()`. Tím se uvolní i čekání na koordinaci nebo stahování z iCloudu.
  - Uvnitř bloku koordinátoru se kontroluje jen `zruseno()`, **nikdy `ensureActive()`** ani nic, co hází.
  - Výsledek se z bloku předá proměnnou (vzor `PdfUctenkyIos.vykresli`).
  - Časový limit drží volající (`SpravceObnovy` 60 s, `TokUlozeni`). Vypršení = zrušení = `cancel()`.
- **Pravidlo „žádná Kotlin výjimka přes hranici Objective-C“** platí pro všechny bloky a callbacky: koordinátor, `NSNotificationCenter`, delegáty CoreBluetooth, lambdy `addOptionUIActivityViewController`, expiration handler úlohy na pozadí, kreslení. Pozorovatelé `NSNotificationCenter` se odebírají v `DisposableEffect`.
- **Bookmarky se neukládají**, trvalý přístup k souborům uživatele aplikace nedrží.
- **Limit** se počítá z přečtených bajtů. `NSURLFileSizeKey` slouží jen k rychlému odmítnutí.
- **Chování offline (iCloud, soubor není v telefonu)** ověří ruční test 11.3/1. Očekává se chyba koordinátoru, nebo zrušení po limitu.

### 2.3 Zrušení a chyby (všechny toky)

| Situace | Chování |
|---|---|
| obsluha zavře výběr | FileKit vrátí `null` → beze změny stavu (dnešní společný kód); zástupný soubor saveru uklidí úklid (kap. 4.1) |
| FileKit hodí chybu otevření | `onError` = jako zrušení (dnešní kód) |
| soubor v iCloudu, telefon offline | koordinátor vrátí `NSError` nebo čtení zruší limit → `CteniSouboru.Chyba("NSCocoaErrorDomain:…")` → dnešní hláška „soubor nejde přečíst“ |
| odepřený přístup (`EPERM`) | `Chyba(typ)`, stejná hláška |
| soubor větší než limit | `PrilisVelky` |
| URL v kontejneru aplikace nebo ne-file | `NeplatnyCil` |
| aplikace jde na pozadí během operace | úloha na pozadí (kap. 2.4) dá ~30 s; po vypršení expiration handler zruší operaci → chyba, nic se nezapíše do DB |

### 2.4 `UlohaNaPozadiIos` (shared/iosMain)

```kotlin
internal object UlohaNaPozadiIos {
    /** beginBackgroundTaskWithName + expirationHandler (jen zruší úlohu, nehází) + endBackgroundTask ve finally. */
    suspend fun <T> pod(nazev: String, blok: suspend () -> T): T
}
```

- Interně ji používá `SouboryExportuIos` (`zapis`, `precti`, `kopieProSdileni`), takže `commonMain` se nemění.
- **Obnova** (výměna DB v `core`): `SpravceObnovy.obnov` se obalí přes nové společné rozhraní `DokonceniNaPozadi` (`commonMain`, Android = no-op, iOS = `UlohaNaPozadiIos`, Koin). Změna `commonMain` je malá a je potřeba, protože výměna je nejdelší a nejcitlivější krok. Ukončení procesu při výměně řeší stávající obnova po pádu (`43`).
- Vytvoření zálohy (VACUUM INTO, balení) při uspání jen počká. Po návratu pokračuje, nic se nepoškodí.

---

## 3. Import certifikátu `.p12` (bod 1)

**Rozsah iOS-B:** jen výběr souboru a předání bajtů do stávajícího `CertifikatViewModel.nacti(bajty, heslo)` → `core` → `eet` `P12Import.ios`. Uložení klíče do Keychainu je iOS-A.

**Postup (Q4):**

- **A (doporučeno): beze změny kódu, ověřit na iPhonu.** Dnešní `file.size()` a `file.readBytes()` mají ve FileKit 0.15 scoped přístup. Ruční testy 11.3/1: „Na mém iPhonu“, iCloud Drive stažený i nestažený, offline. Teprve když nestažený soubor prokazatelně selže, doplní se koordinace (B).
- B: doplnit koordinaci hned: `expect`/`actual` `nactiVybrany(soubor, limit)` (Android = dnešní chování, iOS = `PristupUrlIos`). Změní `commonMain` a `androidMain` kvůli chybě, která se zatím neprokázala.
- C: číst přes `SouboryExportu.precti` na obou platformách. Mění chování Androidu. Ne.

**Další body:**

- **Heslo a klávesnice (podmínka sloučení B1b, bz):** ručně ověřit na fyzickém iPhonu, že heslo `.p12` klávesnice nenabízí v QuickType, nepamatuje si ho a pole je zabezpečené (`secureTextEntry`: tečky, žádné kopírování, snímek obrazovky přepínače aplikací). V `FormularP12.kt` nastavit výslovně `KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)`. Na Androidu nic nezmění. Totéž v Diagnostice (`debug`). Heslo se nikdy neloguje.
- **Filtr typu:** bez filtru jako dnes (`UTTypeItem`).
- **„Otevřít v aplikaci“** (`CFBundleDocumentTypes`) se nedělá.
- **Kdyby se přešlo na `asCopy`** (2.1 B): kopii v `tmp/<bundle>-Inbox` smazat hned po přečtení. Buffer alokovat jednou (`MAX_P12_B + 1`) a pracovní buffer vynulovat (`SouborP12.zahod` nuluje už dnes).

---

## 4. Export CSV a záloha (bod 2)

### 4.1 `SouboryExportuIos` (shared/iosMain)

Smlouva `SouboryExportu` se nemění (`40` kap. 6.3). Od 26. 12. 2026 (Q14 B) má navíc `pripravUlozeni`/`uvolniUlozeni` s výchozí implementací (Android no-op). Tabulka níže popisuje původní stav B1b; platné chování uložení je v odstavci „Změna na Q14 B“ níže.

Výjimka kontroly SQL Z12/Z12b pro `SouboryExportuIos.kt` pokrývá i funkce výběru souboru (kap. 2.1): od Q14 B `kopieProVyber` (hotová kopie v `tmp/export-ulozeni`) a smazání kopie po výběru (`unlink` podle známé cesty); `vytvorZastupce` a `smazCil` zanikly.

```kotlin
class SouboryExportuIos(
    private val adresar: String = NSTemporaryDirectory().trimEnd('/') + "/export-csv",
    private val tmpKoren: String = NSTemporaryDirectory().trimEnd('/'),   // zástupné soubory saveru FileKitu
    private val logger: Logger? = null,
    private val kontejner: String = kanonicky(NSHomeDirectory()),
    private val ted: () -> Long = { NSDate().timeIntervalSince1970.toLong() },
) : SouboryExportu
```

| Metoda | iOS |
|---|---|
| `zapis(cil, bajty)` | `povolena` (jinak `NeplatnyCil`) → `UlohaNaPozadiIos.pod` → `sPristupem` → `zapisKoordinovane` (`ForReplacing`, neatomický zápis se zkrácením). Atomický zápis **ne** (u File Provideru vytváří dočasný soubor vedle cíle). Zbytek starého obsahu nebo neúplný zápis odhalí povinné zpětné ověření (`TokUlozeni`) |
| `precti(zdroj, limit)` | `povolena` → `pod` → `sPristupem` → `ctiKoordinovane(limit)` |
| `kopieProSdileni(nazev, bajty)` | `NazvyExportu.jePlatny` (jinak `NeplatnyNazev`), `Mutex` procesu, `uklid`, `nazev.tmp` přes `writeToFile(NSDataWritingFileProtectionComplete or WithoutOverwriting)`, `rename(2)`, `.tmp` se v `finally` smaže. Adresář s `NSFileProtectionComplete` (Q6) |
| `uklid()` | (1) `adresar`: bez rekurze, jen `NSFileTypeRegular`, platný název nebo `.tmp`, starší 24 h. (2) **kořen `tmp/`** (zástupné soubory saveru po zrušení): jen `NSFileTypeRegular`, název podle `NazvyExportu.jePlatny`, **velikost 0 B**, starší 24 h. Mladší se nemaže, aby se nesmazal zástupný soubor právě otevřeného výběru |

**Sdílení** zůstává společné (`sdilejExport`, `sdilejUctenku`, `sdilejLog`). Přibude malé `expect fun nastaveniSdileni(pdf: Boolean): FileKitShareSettings` ve `commonMain`. Android vrací výchozí nastavení, iOS přes `addOptionUIActivityViewController` nastaví:

- `excludedActivityTypes` = `CopyToPasteboard`, `AssignToContact`, `SaveToCameraRoll` (u PDF zůstává `Print`, ten nahrazuje AirPrint, Q8);
- `completionWithItemsHandler` se **nepřepisuje** (FileKit ho používá a podle `35` kap. 7.7 a `40` R2 se kopie po sdílení nemaže hned, smaže ji úklid po 24 h a při startu);
- lambda nehází (kap. 2.2).

Sdílení přes „Uložit do Souborů“ je sdílený export: jen vypne připomenutí. Za ověřené uložení se považuje jen výběr s přečtením zpět, stejně jako na Androidu.

**Úklid při startu:** v novém `di/ModulSouboruIos.kt` volání `soubory.uklidBezpecne(logger)` a `uklidZalohyPoOtevreni(zdroj, logger)` jako na Androidu, v `PokladnaDi.ios.kt` jen volání (kap. 9).

**Z12/Z12b:** `SouboryExportuIos.kt` maže a přejmenovává. Potřebuje výjimku na přesné cestě v `tools/ci/kontrola-sql.pl` a samotest v `kontrola-sql.sh`. Jde o změnu CI a allowlistu, **schvaluje ji autor** (Q5).

**Uložení a ztráta nahrazovaného souboru (Q14):** saver FileKitu vybraný cíl smaže hned po výběru. Při „Nahradit“ je tedy starý soubor (např. dřívější záloha) pryč dřív, než aplikace zapíše nový. Když pak zápis selže (iCloud, zrušení, uspání), na místě nezůstane nic. Evidence v aplikaci je nedotčená a roční mazání se bez ověřeného exportu nespustí. Ztratí se jen ta stará kopie.

- **A (doporučeno): přijmout a ošetřit.**
  - Hláška chyby zápisu zmíní, že nahrazovaný soubor už mohl být odstraněn („uložte znovu, nejlépe pod novým názvem“). Text v Compose resources, designer.
  - Výchozí název souboru je jedinečný (datum a čas už je v `NazvyExportu`), takže „Nahradit“ hrozí jen při ručním přepsání.
  - Ruční test 11.3/2.
- B: vlastní export `UIDocumentPickerViewController(forExportingURLs: [hotový soubor v tmp], asCopy = true)` (2.1 B).
  - Systém nahradí cíl až hotovou kopií a zástupný soubor ani zápis mimo sandbox nejsou potřeba.
  - Na iOS se ale změní pořadí toku: zápis před výběrem. To znamená `expect VyberUmisteni` ve `commonMain` a iOS větev v `TokUlozeni` (cíl = už zapsaná kopie, pak jen ověření čtením).
  - Odhad +1 d, oponent znovu nad `TokUlozeni`.
- C: na iOS jen sdílení, bez výběru umístění. Roční mazání by nemělo podklad. Ne.

**Změna na Q14 B (rozhodnutí autora 26. 12. 2026, `fix/ios-export-cloud`).** Ruční průchod na iPhonu (iOS 27.3) ukázal:

| Cíl | Export CSV | Záloha |
|---|---|---|
| Na mém iPhonu | OK | OK |
| Nextcloud | OK | ověřovací čtení `NSFileProviderErrorDomain:-1004` |
| iCloud Drive | `NeplatnyCil` | `NeplatnyCil` |

- **Příčiny:**
  - **Nextcloud** (klasický `NSFileProviderExtension`, ověřeno ve zdroji `nextcloud/ios`): přesun z pickeru je `importDocument` zástupce 0 B. Náš zápis mimo vědomí poskytovatele pak spustí `itemChanged` a ověřovací čtení `startProvidingItem`. Ten při rozpracovaném nahrání a neshodě `etag` stahuje ze serveru, a když stažení nejde spustit, vrátí `serverUnreachable` (−1004). Malé CSV se stihne nahrát, větší záloha ne. Stažení navíc může čerstvý lokální soubor přepsat starší verzí.
  - **iCloud Drive:** `povolena` volala `realpath(3)` mimo security scope. `realpath` čte metadata každé složky cesty a sandbox předky v `Mobile Documents` nepustí (u „Na mém iPhonu“ a Nextcloudu je cesta ve sdíleném `AppGroup`). Výsledek ověří diagnostika `export cil neplatny op=… duvod=…` v logu.
- **Řešení:**
  - Tok uložení na iOS:
    1. `TokUlozeni` po kontrole `JizBezi` zavolá `SouboryExportu.pripravUlozeni(nazev, bajty)`. Na iOS vznikne hotová kopie v `tmp/export-ulozeni` (`.tmp` → `rename`, `NSFileProtectionComplete`, úklid po 24 h). Android má výchozí no-op.
    2. Picker `forExportingURLs: [kopie], asCopy = true`. Soubor do cíle zapíše systém nebo poskytovatel svou vlastní cestou. Zástupný soubor ani `smazCil` už nejsou.
    3. Po výběru (i zrušeném) tok kopii smaže `uvolniUlozeni` podle známé cesty. Smazání musí uspět **před** ověřením, jinak `Chyba(Zapis)` a ověření se nespustí.
    4. `zapis` na iOS nic nezapisuje, jen ověří `file://`. Ověření dál čte vrácenou URL.
  - Aplikace mimo vlastní kontejner **nezapisuje**.
  - „Nahradit“ přepíše starý soubor až hotovou kopií, takže riziko ztráty staré zálohy (výše) odpadá.
- **R9 přes deskriptor:** `precti` otevře `newURL` z koordinovaného čtení (`O_RDONLY|O_NONBLOCK|O_CLOEXEC`) a přes `fstat` ověří, že jde o regulární soubor. `fcntl(F_GETPATH)` vrátí skutečnou cestu otevřeného souboru od jádra (bez metadat předků). Ta se porovná s kontejnerem po `realpath` a čte se z téhož deskriptoru. `povolena`/`kanonickyCil` zanikly. Vrácená URL vlastní kopie se odmítne a kopie je už smazaná.
- **Význam „ověřeno“:** celý obsah je u poskytovatele **v telefonu**, ne nutně na serveru. Nahrání může dál běžet nebo čekat na síť. Platí stejně jako Android SAF a iCloud offline a splňuje podmínku B1b „nikdy ověřeno u nedokončeného souboru“. Roční mazání tržeb na tom stojí, proto je to zapsané zde.
- **Zbytková rizika:**
  - Nextcloud může po dokončení nahrání položku přesunout pod serverové id. Ověření pak skončí chybou čtení, ne falešným „ověřeno“.
  - „Nahradit“ v Nextcloudu může podle poskytovatele vytvořit soubor s jiným názvem.
  - `JizBezi` po výběru nechá v cíli celý neověřený soubor (vzácné).
  - Kopii, kterou nejde smazat, hlásí tok jako chybu zápisu, i když ji systém do cíle už zkopíroval. Fail-closed je záměr, opakování pak vytvoří další soubor.
  - Nepoužitá kopie se smaže po zrušení výběru, při `JizBezi` a při zániku ViewModelu ve výběru. Po smrti procesu ji smaže úklid po 24 h; je to celá nešifrovaná záloha s `NSFileProtectionComplete` v `tmp/`.
  - Asynchronní smazání po zrušení se může teoreticky potkat s novou kopií téhož názvu. Výběr se pak neotevře a obsluha uvidí „Neuloženo“; falešné „ověřeno“ nevznikne.

### 4.2 ZIP zálohy na iOS (core, B1a)

Formát v1 (`41` kap. 6.4): `manifest.txt` a `pokladna.db`. Musí být **kompatibilní oběma směry s `BaleniZip`** (`java.util.zip`). Android zapisuje DEFLATE s datovým deskriptorem (bit 3).

**Varianty (Q1):**

- **A (doporučeno): minimální ZIP kontejner ve `core/commonMain` (čistý Kotlin, nové soubory), komprese a otisk jako platformní primitiva.** Android a JVM dál používají `BaleniZip` beze změny. Stejná sada testů běží v `core/commonTest` na JVM (v CI) i na simulátoru nad produkčním zlib. Důvod: iOS testy v CI neběží (`CI_IOS` vypnuté).
- B: celé v `core/iosMain`, testy jen na simulátoru. Parser by byl mimo CI.
- C: na iOS zápis bez komprese. Čtení stejně potřebuje inflate a dřív by se narazilo na `MAX_ZIP`. Ne.

**Rozhraní (A, pseudokód):**

```kotlin
// core/commonMain/zaloha/ZipZalohy.kt – kontejner; název položky se nikdy nepoužije jako cesta
internal interface KompreseZip {
    fun deflator(uroven: Int): ProudKomprese          // raw DEFLATE (windowBits −15)
    fun inflator(): ProudKomprese                      // raw inflate
    fun crc32(crc: Long, b: ByteArray, od: Int, delka: Int): Long
}
/** Vlastní z_stream i pracovní buffery v nativeHeap (iOS); close = inflateEnd/deflateEnd + free, idempotentní. */
internal interface ProudKomprese : AutoCloseable {
    /** Jedno volání zlib v jednom usePinned obou polí; next_in/next_out se po návratu nulují (žádný visící ukazatel). */
    fun zpracuj(vstup: ByteArray, od: Int, delka: Int, vystup: ByteArray, dokoncit: Boolean): Krok
}
internal class Krok(val spotrebovano: Int, val vyrobeno: Int, val konec: Boolean)
internal interface ProudovySha256 : AutoCloseable { fun update(b: ByteArray, od: Int, delka: Int); fun hex(): String }
internal interface CteniDbSouboru { fun <T> proudove(n: NazevSouboru, blok: (ctiBlok: (ByteArray) -> Int) -> T): T }

internal class BaleniZipKontejner(
    private val komprese: KompreseZip,
    private val sha: () -> ProudovySha256,
    private val soubory: CteniDbSouboru,
) : BaleniZalohy {
    override val podporovano = true
    // zkontroluj / rozbal / rozbalDb = jedna průchodová funkce `projdi(zip, cil: ProudovyZapis?, maxDb)` jako v BaleniZip
}

// core/iosMain
internal class KompreseZlibIos : KompreseZip           // platform.zlib: deflateInit2_/inflateInit2_ (ZLIB_VERSION, sizeOf<z_stream>), crc32
internal class Sha256CommonCrypto : ProudovySha256     // CC_SHA256_Init/Update/Final, kontext v nativeHeap
internal class CteniDbSouboruIos(adresar) : CteniDbSouboru  // open(O_RDONLY|O_NOFOLLOW) + fstat regulární + read
// UlozisteIos: baleni = BaleniZipKontejner(KompreseZlibIos(), ::Sha256CommonCrypto, CteniDbSouboruIos(adresar))

// core/commonTest: expect fun kompreseProTest(): KompreseZip; expect fun shaProTest(): ProudovySha256
//   jvmTest (a androidHostTest, pokud commonTest běží i tam): Deflater/Inflater(nowrap = true), MessageDigest
//     – Inflater(nowrap) potřebuje po konci vstupu jeden „dummy“ bajt, adaptér ho přidá, jinak falešné „useknutý“
//   iosTest: produkční KompreseZlibIos a Sha256CommonCrypto
```

**zlib (bz):**

- `Z_DATA_ERROR`, `Z_MEM_ERROR`, `Z_NEED_DICT`, `Z_STREAM_ERROR` → `ZalohaZipException("poskozeny")`.
- `Z_BUF_ERROR` nebo krok bez postupu (`spotrebovano == 0 && vyrobeno == 0`) při vyčerpaném vstupu → `poskozeny` (useknutý proud, ochrana proti nekonečné smyčce).
- `Z_STREAM_END` před koncem komprimovaných dat položky → `rozlozeni`.

**Zápis (`zabal`):**

- ZIP celý v paměti (≤ `MAX_ZIP`).
- Lokální hlavička se po kompresi položky doplní (CRC, velikosti), takže bez deskriptoru a bez ZIP64.
- Metoda 8, úroveň 6, „version needed“ 20, příznak jen bit 11 (UTF-8).
- Čas DOS z `cas` v **UTC**, nejdřív 1. 1. 1980.
- Žádné `extra`. CD má 2 záznamy, EOCD je bez komentáře.
- Překročení limitů = `ZalohaPrilisVelkaException`.

**Čtení – nedůvěryhodný vstup (`16` kap. 6.6.2, `43` kap. 2.3, 2.7):** všechna pole u32 se čtou jako `Long`.

1. **Velikost:** `zip.size ≤ MAX_ZIP`.
2. **EOCD:** přesně na konci (komentář 0 B); číslo disku 0, disk CD 0; záznamů na disku = záznamů celkem = 2; `cd_offset + cd_size == offset EOCD`; žádná hodnota `0xFFFF`/`0xFFFFFFFF` (ZIP64).
3. **Záznamy CD:**
   - 1 = `manifest.txt`, 2 = `pokladna.db` (přesné bajty, ne adresář);
   - **metoda jen 8** (metodu 0 `BaleniZip` nezapisuje);
   - příznaky jen z výčtu {bit 3, bit 11}, bit 3 jen s metodou 8, vše ostatní (šifrování, bit 6, 13…) se odmítne;
   - `extra` se parsuje jako TLV s kontrolou mezí; ID 0x0001 (ZIP64) a neznámá ID se odmítnou; povolené ID se odvodí z výstupu `BaleniZip` na JVM i na Androidu (test 11.1; očekává se žádné, případně 0x5455);
   - komentář položky 0 B.
4. **Rozložení** (proti rozdílnému výkladu JVM, který čte lokální hlavičky postupně, a iOS, který čte CD):
   - lokální hlavička 1 na offsetu 0;
   - lokální 2 hned za daty 1 (+ deskriptor);
   - CD hned za daty 2 (+ deskriptor);
   - název, metoda a příznaky lokální = CD;
   - **bez bitu 3:** CRC a obě velikosti lokální = CD;
   - **s bitem 3:** lokální CRC a velikosti 0, za daty deskriptor **přesně 16 B se signaturou** `0x08074b50`, hodnoty = CD;
   - mezery ani překryvy nejsou povolené.
5. **Inflate:**
   - po blocích 64 KiB;
   - limity ze **skutečně rozbalených bajtů**: manifest `MAX_MANIFEST + 1`, DB `MAX_DB` i v `rozbalDb`;
   - konec proudu DEFLATE musí sedět přesně na komprimovanou velikost z CD;
   - CRC a rozbalená velikost = CD.
6. **`rozbal`:** DB po blocích do `ProudovyZapis` a zároveň SHA-256. Vrací `ObsahZip` ze zapsaného.
7. **`prvniManifest`:**
   - jen z lokální hlavičky na offsetu 0;
   - **nevyžaduje právě 2 záznamy ani platné CD** (záloha z budoucí verze se tak dá rozpoznat);
   - limity `MAX_ZIP` a `MAX_MANIFEST + 1` platí;
   - název musí být `manifest.txt`, metoda 8; při bitu 3 se čte do konce proudu DEFLATE;
   - chyba → `null`.
8. **Chyby:**
   - porušení = `ZalohaZipException(duvod)` s pevným kódem (`polozky`, `nazev`, `poskozeny`, `zip64`, `metoda`, `priznaky`, `extra`, `rozlozeni`), do logu jen kód;
   - nedostatek paměti na iOS se výjimkou neprojeví (jetsam), proto se hlídá paměťová špička (R11).

**Proudový zápis obnovy (`UpravySouboruIos.zapisProudove`):** `open(O_CREAT | O_EXCL | O_WRONLY | O_NOFOLLOW, 0600)`, cyklus `write` (celý blok, `EINTR`), `F_FULLFSYNC` (záložně `fsync`), `close` ve `finally`. Třída ochrany `CompleteUntilFirstUserAuthentication` (`fcntl(F_SETPROTECTIONCLASS)` nebo `setAttributes` hned po vytvoření, sladit s iOS-A). Třída přežije přejmenování na DB, test ji ověří po výměně. Chyby → `ChybaSouboruException`. Soubor má výjimku Z12/Z12b už dnes.

**Driver kopie obnovy na iOS (doplněno při realizaci B1a, 24. 12. 2026):**

- **Proč vlastní driver:** `IosDriverFactory.otevriObnovu` v návrhu chyběl. Kopie se proto otevírá vlastním `DriverObnovyIos` nad C API SQLite s **jediným spojením**. Čtecí pool `NativeSqliteDriver` drží soubor otevřený a `vratZurnalDoZakladu` pak končí `SQLITE_BUSY`.
- **Nastavení:** stejné pragmy jako `otevri` (WAL kvůli `BranaDb`) a navíc `PRAGMY_NEDUVERYHODNE`. Otevírá se s `SQLITE_OPEN_NOFOLLOW` nad `kanonicky(adresar)`.
- **Žurnál:** během kopie platí `locking_mode=EXCLUSIVE`, aby nevznikl `-shm`. Po `journal_mode=DELETE` se nastaví `locking_mode=NORMAL` a zámek uvolní čtení, aby nezůstal `-journal`.
- **Rozhodnutí autora 24. 12. 2026 (varianta A):**
  - driver je ve stejném souboru `IosDriverFactory.kt`, takže Z9 platí beze změny;
  - pro Z16 je úzká dočasná výjimka jen na deklaraci `override fun newTransaction` v tomto souboru, stejně jako u Androidu, se samotestem (`11`);
  - zruší se spolu s výjimkou pro Android (`12`).

**Linkování (op, překryv s iOS-A):** framework `Shared` je statický (`shared/build.gradle.kts:25`), proto se `linkerOpts` platformní knihovny `zlib` do linkování aplikace v Xcode nepřenesou.

- iOS-A přidává do `iosApp/Configuration/Config.xcconfig` `OTHER_LDFLAGS = $(inherited) -lsqlite3` (commit `8a366b5b`). **B1a rozšíří týž řádek na `$(inherited) -lsqlite3 -lz`.** Kdo slučuje druhý, udělá rebase. Nikdy dva řádky `OTHER_LDFLAGS`.
- CommonCrypto je v `libSystem`, žádný příznak nepotřebuje.
- **Ověřit:** Debug na simulátoru, **Archive v Release** a `otool -L` nad binárkou aplikace (`/usr/lib/libz.1.dylib`). Testovací binárky `:core:`/`:shared:iosSimulatorArm64Test` linkuje Kotlin/Native sám. Kdyby nelinkovaly, doplní se `linkerOpts("-lz")` u testovací binárky (vzor `-lsqlite3`).

### 4.3 Upozornění a texty

Záloha je nešifrovaná. Upozornění, karta, dialogy a hlášky jsou společné (`41`, Compose resources).

- **iOS odchylka:** `backup_dialog_downloads` („Soubor ve složce Stažené zůstává v telefonu…“) na iPhonu neplatí. Přidat iOS variantu „Soubor uložený ‚Na mém iPhonu‘ zůstává v telefonu – při ztrátě telefonu přijdete i o zálohu.“ Vybírá ji malé `expect` ve `commonMain` (nebo kvalifikátor resource, pokud ho Compose MP 1.11 pro platformu umí; koder ověří). Navrhne designer.
- Ostatní znění je obecné (cloud, posílání). Při úpravě nezmiňovat konkrétní službu (Disk Google, iCloud), ale „úložiště v cloudu“.
- `backup_dialog_key` platí dál (klíč v záloze není).

---

## 5. Obnova ze zálohy (bod 3)

- **Výběr:** společný `ObnovaRoute`. `SpravceObnovy` čte přes `SouboryExportu.precti` (64 MiB, 60 s). Na iOS: `SouboryExportuIos.precti` (kap. 4.1).
- **Kopie do sandboxu:** zvláštní kopie vybraného souboru se nedělá. Bajty jsou jen v paměti (≤ 64 MiB) a `BaleniZalohy.rozbal` zapisuje DB proudově do `ObnovaTmp` v adresáři DB. Dál běží stávající tok `core` (zpevněné otevření, `integrity_check` kopie, kontroly, náhled, výměna v úloze na pozadí, kap. 2.4). Scoped přístup končí hned po přečtení.
- **Úklid:** zbytky `ObnovaTmp*` a snímku uklízí `core` při startu (`uklidPriStartu`, `uklidZalohyPoOtevreni`), na iOS zapojené v `ModulSouboruIos`.
- **Certifikát (opraveno):** záloha nese DER certifikátu, otisk a alias klíče. **Chybí jen soukromý klíč.** Klíč je v Keychainu (iOS-A, `AfterFirstUnlockThisDeviceOnly`) a odinstalaci aplikace přežije.
  - **Po obnově se ale nepoužije** (opraveno 25. 12. 2026 po ručním průchodu v simulátoru). Na iOS platí K2 A (`24` kap. 2.2, `31` C2): klíč „existuje“ jen tehdy, když metadata nesou v `kSecAttrGeneric` stejnou instalaci jako DB (`PokladnaCore.stavKliceCertifikatu`, `KlicoveUloziste.ios.existuje`).
  - Obnova instalaci v DB mění vždy (`MapaTriggeru`: „instalace se při obnově mění vždy“). Proto po přeinstalaci a obnově ukáže aplikace „Klíč certifikátu v tomto telefonu chybí“ a `.p12` se importuje znovu, stejně jako po obnově zálohy z Androidu nebo na jiném telefonu (`CertifikatPoObnove`, společné).
  - Je to záměr: ochrana proti přeinstalaci. Nový import zapíše aktuální instalaci k aliasu.
- **Obnova Android → iPhone a opačně (Q11):** formát je stejný. Podmínkou je oprava verze (kap. 1.1). Detekce klonu a nové Z (`24`) proběhnou jako mezi dvěma Androidy.
- **Přenosový vektor (kontrolor EET):** jedna záloha vytvořená na JVM (`BaleniZip`, pevné hodiny, PG, `aplikace = 300`) a commitnutá jako testovací data. Obsahuje:
  1. tržbu ve stavu CEKA **bez pokusu** (`prvni_zaslani` v ní ještě nebylo). Po obnově bude první odeslání z iPhonu podle `43` opakováním s `prvni_zaslani=false`, nové `uuid_zpravy` a nový `dat_odesl`;
  2. rozpracovanou QR rezervaci. Po obnově je číslo PROPADLO (`43`);
  3. storno s vazbou na původní tržbu;
  4. potvrzenou tržbu s `fik`/POK (kontrola, že se přenese beze změny).

  Test na JVM i na simulátoru po obnově ověří:
  - `data_xml` **bajt po bajtu** shodné se zdrojem;
  - validátor (`ValidatorEvidence`) Data sestaví znovu stejně, s `dat_trzby` formátovaným v `Europe/Prague` (`PragueTime`) a nezávisle na časové zóně simulátoru (test běží i s jinou TZ);
  - stavy CEKA, PROPADLO a vazbu storna;
  - že `aplikace = 300` s verzí aplikace 300 projde a s verzí 299 skončí `NovejsiVerze`.
- **Závislost na iOS-A:** s `NepodporovanyTrezor` má záloha `trezor_stav = NEDOSTUPNY` a obnova nemůže zapsat značku ani stav řady. Core to ošetří (`trezorNedostupny`), plný průchod ale až po sloučení iOS-A (Q3).
- **PRODUKCE:** na iOS se dnes neotevře (`produkcePovolena = false`). Vše se zatím týká jen PLAYGROUNDU.

---

## 6. Tisk na iPhonu (bod 5, PR B2)

### 6.1 Co se použije

Kable 0.46 je v `commonMain` modulu `shared`, na Apple jde přes CoreBluetooth. Společný `BleTransport` se nemění, Kable zůstává jen v platformních adaptérech (`47` kap. 13.6). Nová závislost není.

### 6.2 Nové soubory `shared/iosMain/printing`

| Soubor | Obsah |
|---|---|
| `PlatformaBleIos.kt` | `PlatformaBle` nad Kable. `inzeraty()`: `Scanner {}` bez filtru služby, `InzeratBle(identifier.toString(), name, rssi, uuids)`. `periferie(p)`: `adresa` musí být UUID, jinak `null`. **Nejdřív 5 s hledá** se stejným `identifier` (zapne centrál Kable), bez inzerátu `Peripheral(Uuid)` (`retrievePeripherals`); neznámé UUID selže až při připojení → „nedostupná“. `vysokaPriorita() = false`, `mtu = null`, `maxZapis` = `maximumWriteValueLengthForType` |
| `PeriferieIos.kt` | Jedna periferie nad `PeriferieKable` (seam pro testy). Limit Kable na místo pro zápis bez odezvy 10 s (delší než 5 s v `BleTransport`, takže rozhodne ten a zápis skončí chybou). Stav `Connected` se ověřuje před zápisem, po něm a na konci dotisku (`PripojeniTisku.spojeno`), protože Kable po odpojení spojení nenuluje a zápis bez odezvy se tiše zahodí |
| `BluetoothIos.kt` | `BluetoothPlatformy` + `PodminkyTisku` (kap. 6.3). `actual rememberBluetooth()` obnovuje stav při `UIApplicationDidBecomeActiveNotification`; pozorovatel se registruje a odebírá v `DisposableEffect`, blok nehází |
| `KreslicRastruIos.kt` | `podporovano = true`. Rozvržení jako PDF (`Rozvrzeni`, `RozmeryVystupu.rastr`, měřidlo `sizeWithAttributes`, systémové písmo). Pruh: `CGBitmapContextCreate` (RGBA 8 bit, bílé pozadí), převrácení osy a posun o `odY`, `UIGraphicsPushContext` + `drawAtPoint`, čáry přes `CGContext`. Pixely → ARGB `IntArray` → společné `Rastr.zArgb` (`commonMain` beze změny). Paměť nezávisí na délce účtenky |
| `UlozisteTiskarnyIos.kt` | `47` U-A (Q7): `Application Support/tiskarna.cfg`, `FormatProfilu`, `.tmp` → `rename(2)`, `NSURLIsExcludedFromBackupKey`, `CompleteUntilFirstUserAuthentication`. Poškozený obsah = `null`. Z12/Z12b výjimka (Q5) |
| `ZamekTiskuIos.kt` | `Mutex.tryLock` (jeden proces). Po dobu zámku se nezhasíná displej (`IdleTimerIos.tisk`, počítání držitelů; skládá se s volbou „Nezhasínat displej“ a QR obrazovkou), jinak by automatické zamčení tisk přerušilo |
| `di/ModulTiskuIos.kt` | `single { TiskPlatformy(…) }` jen v grafu `Povoleno`; `textyStranky` s verzí z `CFBundleShortVersionString` |

**`EngineKable` (Q10):** doporučeno přesunout z `PlatformaBleAndroid.kt` do `commonMain` (`printing/LogKable.kt`), aby obě platformy měly jednu redakci logu. Chování Androidu se nemění.

### 6.3 Oprávnění a stav Bluetooth na iOS

| `BluetoothPlatformy` | iOS |
|---|---|
| `stav()` | `CBManager.authorization` (třídní vlastnost, **dialog nevyvolá**): `notDetermined`/`denied` → `CHYBI_OPRAVNENI`; **`restricted` → nový stav `OMEZENY`** (rodičovská kontrola nebo správa zařízení, obsluha ho v aplikaci nezmění; text „Bluetooth je v tomto telefonu omezený správcem nebo rodičovskou kontrolou“); `allowedAlways` → poslední známý `CBManagerState` (kap. 6.4): `poweredOff` → `VYPNUTY`, `unsupported` → `NEDOSTUPNY`, jinak `ZAPNUTY` (přesně ověří `over`). Stav rádia `unauthorized` se při `allowedAlways` bere jako zastaralý (jinak by po povolení bliklo „zamítnuté“) |
| `zadejOpravneni()` | vytvoří vlastní centrál aplikace (`CentralBluetooth`, ne centrál Kable). iOS ukáže dialog s `NSBluetoothAlwaysUsageDescription`; po rozhodnutí (delegát nebo návrat do popředí) → `BluetoothStav.poZadosti`. Už zamítnuté oprávnění → `poZadosti` hned |
| `zapni()` | `false` → slovní návod (Ovládací centrum) |
| `otevriParovani()` | `false` → slovní návod (veřejná URL na Nastavení › Bluetooth neexistuje) |
| `otevriNastaveniAplikace()` | `UIApplication.openURL(UIApplicationOpenSettingsURLString)` |
| `smiHledat()` | `true` |
| `PodminkyTisku.over(BLE)` | bez oprávnění `CHYBI_OPRAVNENI`, `restricted` → nová `ChybaTisku.BT_OMEZENY`; jinak čeká na první stav (nejvýš 2 s): `poweredOff` → `BT_VYPNUTY`, `unsupported` → nedostupné. `SPP` se na iOS neregistruje |

- **`OMEZENY` / `BT_OMEZENY`** je malá změna `commonMain` (hodnota výčtu + 2 texty v Compose resources + větev v UI). Android ji nikdy nevrátí.
- **Systémové upozornění „Zapněte Bluetooth“** (`CBCentralManagerOptionShowPowerAlertKey`): `false`, pokud ho Kable dovolí nastavit (kap. 6.4). UI má vlastní návod. Jinak výchozí.
- **Centrál** vzniká **jen** po akci obsluhy (povolit, hledat, tisknout). `TiskPlatformy` se kvůli `getKoin().getOrNull<TiskPlatformy>()` v `PokladnaNavHost` vytvoří už při kompozici, proto konstruktory nesmí CoreBluetooth použít ani nepřímo.
- **Na pozadí:** `UIBackgroundModes` `bluetooth-central` se nepřidává. Watchdog ukončí úlohu jako `PRERUSENO` (K2).

### 6.4 Ověřit v Kable 0.46 na Apple (koder, než začne psát)

1. `Peripheral(identifier)`: chování, když `retrievePeripherals` vrátí prázdný seznam.
2. **`CentralManager` je v Kable singleton:** kdy vznikne `CBCentralManager` (konstrukce `Scanner`/`Peripheral` × sběr/připojení). Unit test na simulátoru ověří jen náš obal (podstrčená továrna). Že dialog při startu nevznikne, potvrdí ruční test 11.2/6.
3. **Jak číst `CBManagerState` bez druhého `CBCentralManager`:** přednostně veřejný stav ze sdíleného centrálu Kable (`Bluetooth.availability`/stav `CentralManager`, podle API 0.46). Až když ho Kable nezveřejňuje: jediný vlastní `CBCentralManager` jen pro stav, vytvořený až po `allowedAlways` a po akci obsluhy, s `ShowPowerAlert = false` a delegátem, který nehází. iOS více instancí dovolí a dialog se neopakuje.
4. Zda jde Kable předat `CBCentralManagerOptionShowPowerAlertKey`.
5. `writeWithoutResponse`: čeká Kable na `canSendWriteWithoutResponse`? Jinak dál brzdí `prodlevaMs`.
6. `maximumWriteValueLengthForType` na Apple.
7. Logování Kable na Apple: `Logging.Level.Warnings` a bez identifikátoru periferie.

**Zjištěno (25. 12. 2026, zdroje `kable-core` 0.46.0):**

1. `Peripheral(identifier)` při prázdném `retrievePeripheralsWithIdentifiers` vyhodí `NoSuchElementException`.
2. `CentralManager.Default` je `lazy` a `CBCentralManager` vzniká už při konstrukci `Scanner {}` (`ScannerBuilder.build`) nebo `Peripheral(…)`, ne až při sběru.
3. Stav centrálu Kable nezveřejňuje (`CentralManager.Default` i delegát jsou `internal`, `Bluetooth.availability` je zrušené). Aplikace má vlastní `CBCentralManager` jen pro stav (`CentralBluetooth`), který vzniká po akci obsluhy.
4. `CBCentralManagerOptionShowPowerAlertKey` není potřeba předávat: Kable ho má vždy `false`.
5. `writeWithoutResponse` čeká na `canSendWriteWithoutResponse`, ale po `writeWithoutResponseTimeout` (výchozí **30 ms**) zapíše i tak (iOS blok z plné fronty zahodí). iOS adaptér nastavuje 10 s, tedy víc než limit zápisu `BleTransport` (5 s). Když limit 5 s vyprší dřív, Kable zaloguje „proceeding with write attempt“, ale zápis už neproběhne (čekání je zrušené).
6. `maximumWriteValueLengthForType` vrací hodnotu `CBPeripheral` pro daný typ zápisu.
7. Vlastní `LogEngine` a `identifier` nahradí UUID ve všech hlášeních Kable. `Peripheral.toString` a text `NoSuchElementException` UUID obsahují, proto se loguje jen typ výjimky.
8. Navíc: `connect()` vyžaduje už zapnutý centrál (`checkBluetoothIsOn`) a veřejné čekání na zapnutí má jen hledání.
9. Po odpojení Kable nenuluje spojení ani služby a `writeValue` bez odezvy nehází; odpojení se pozná jen ze stavu `Peripheral.state`. Varování o hledání bez filtru služeb se do logu nepropouští.

**Meze:** rozpad spojení ohlásí CoreBluetooth až po chvíli (supervision timeout). Vypne-li se tiskárna těsně po posledním bloku a kratší dotisk tuto dobu nepokryje, může výsledek být „Hotovo“; ověří 11.3/7.

**Odchylky realizace:**

- `periferie` **nejdřív 5 s hledá** a teprve bez inzerátu použije `Peripheral(identifier)` (opačné pořadí než v 6.2, stejné jako na Androidu), kvůli bodu 8.
- Neznámá a neinzerující tiskárna není `null` (hlásilo by „nekompatibilní“), připojení selže a hlásí se „nedostupná“.
- Oprávnění se žádá vytvořením vlastního centrálu (ne centrálu Kable), aby přišla odpověď delegátu.
- Stav centrálu se sleduje delegátem, takže zapnutí a vypnutí Bluetooth v Ovládacím centru obrazovku obnoví.
- Texty s názvem oprávnění, párováním a krokem „Zapnout Bluetooth“ mají variantu pro iPhone.

### 6.5 Rozsah UI

Na iOS je jen oddíl „Hledat v okolí (Bluetooth LE)“, protože transport SPP chybí. Pokud UI kreslí oddíl SPP natvrdo, upraví se podmínka ve `commonMain`. `konecAdresy` ukazuje poslední 2 bajty UUID.

### 6.6 AirPrint (Q8)

- **A (doporučeno): nedělat.** Sdílení PDF nabízí „Tisk“ (`Print` se z `excludedActivityTypes` nevylučuje).
- B: `SystemovyTisk.ios` přes `UIPrintInteractionController` (asi 60 řádků, kanál `TISK`).

### 6.7 Logo (dekodér, `51` UV2)

**Hotovo v B3** (25. 12. 2026, `feat/ios-logo`; podrobnosti a zbytková rizika `51` kap. 7.2 a 18). **Q9 A:** samostatné PR **B3 po UV2**:

- allowlist magických bajtů PNG/JPEG;
- `CGImageSourceCreateWithData` bez hintu typu, `GetType` ∈ {`public.png`, `public.jpeg`} před čtením vlastností (MPO se odmítá);
- rozměry z vlastností **před** dekódováním;
- `CreateThumbnailAtIndex` s `ThumbnailMaxPixelSize` 2048 a `SubsampleFactor`;
- Mutex.

Bezpecak povinný.

---

## 7. Licence knihoven jen v iOS binárce (bod 6, PR B0)

**Soubor:** `shared/src/commonMain/composeResources/files/licence-knihoven.md`.

**Varianty (Q12):** **A** oddíl „Jen v aplikaci pro iPhone“ ve stejném souboru (bez změny kódu) · B samostatný soubor načítaný přes `expect`.

**Předběžný seznam** (skiko 0.144.6 → skia-pack `m144-22f58c9fd4` → Skia m144; `skia_use_system_*=false`, knihovny třetích stran tedy přibalené staticky; revize z `DEPS` větve `chrome/m144`):

| Knihovna | Licence | Revize (m144 `DEPS`) | Na iOS? |
|---|---|---|---|
| **Skiko** (JetBrains) | Apache-2.0 | 0.144.6 | ano (uvést jménem) |
| **Skia** (Google) | BSD-3-Clause | `22f58c9fd4` | ano |
| **ICU** | Unicode License v3 + licence dat v ICU `LICENSE` (celé znění) | `364118a1d9` | ano |
| **HarfBuzz** | „Old MIT“ | pin dohledat | ano |
| **libpng** | PNG Reference Library License v2 | `49363adcfa` | ano |
| **libjpeg-turbo** | IJG + BSD-3-Clause + zlib | `e14cbfaa85` | ověřit |
| **libwebp** | BSD-3-Clause + Additional IP Rights Grant | `845d5476a8` | ověřit |
| **zlib** (Chromium) | zlib License | `646b7f5697` | ano |
| **Expat** | MIT | `8e49998f00` | ověřit |
| **Wuffs** | Apache-2.0 (nebo MIT, ověřit) | `e3f919ccfe` | ověřit |
| **piex** | Apache-2.0 | `bb217acdca` | ověřit |
| **DNG SDK** (Adobe) | DNG SDK License | `dbe0a67645` | ověřit |
| FreeType, Brotli | FTL / MIT | – | asi ne (CoreText), ověřit |
| runtime Kotlin/Native | Apache-2.0 + `kotlin-native/licenses/third_party` | 2.4.21 | ověřit |

Systémové `libz` a `libsqlite3` (dynamicky z iOS) se neuvádějí.

**Postup ověření (B0, zapsat do PR):**

1. `DEPS` a `gn/skia.gni` na commitu `22f58c9fd4` (výchozí `skia_use_*` pro iOS), revize převést na verze.
2. `nm` a `strings` nad frameworkem z `:shared:linkReleaseFrameworkIosArm64` (`png_create_read_struct`, `ubrk_open*`, `hb_shape`, `jpeg_CreateDecompress`, `WebPDecode`, `XML_ParserCreate`, `wuffs_`, `dng_`, `piex`, `FT_Init_FreeType`, `BrotliDecoder`). Uvede se jen to, co v binárce je.
3. Plné texty z `LICENSE` u daného pinu.
4. Opakovat při každém povýšení Compose MP. Bod do checklistu vydání (`21`).

**Výsledek ověření (B0, 24. 12. 2026):**

- Revize jsou z `DEPS` forku `JetBrains/skia@22f58c9fd4`; commit v upstream Skia neexistuje.
- Klib `skiko-iosArm64Main-0.144.6` přibaluje statické knihovny `libskia` (+ `skottie`, `sksg`, `svg`, `skparagraph`, `skshaper`, `skunicode_*`, `skresources`, `jsonreader`), `libicu`, `libharfbuzz`, `libpng`, `libjpeg`, `libwebp`, `libzlib`, `libexpat`, `libpiex` a `libdng_sdk`. Wuffs je uvnitř `libskia`.
- `nm` nad `Shared.framework` z `:shared:linkReleaseFrameworkIosArm64` (statický framework, před `dead_strip` v Xcode) najde symboly všech těchto knihoven. FreeType ani Brotli v binárce nejsou. Uvádí se vše, co je v binárce frameworku; uvést navíc nevadí.
- Verze podle souborů u pinu: ICU 74.2, HarfBuzz 11.2.1, libpng 1.6.51, libjpeg-turbo 3.1.0, zlib 1.3.0.1 (Chromium). U ostatních knihoven verze bez jistoty, proto se neuvádí.
- Wuffs, piex a Skiko mají standardní Apache 2.0, jejíž text už v aplikaci je.
- Runtime Kotlin/Native:
  - Z `kotlin-native-prebuilt-2.4.21/licenses/README.md` je jen v nativní binárce Boost Software License 1.0 (`runtime/src/main/cpp/Utils.cpp`).
  - README neuvádí dvě další části, obě jsou v `licenses/third_party`:
    - BSD-2 fronty Dmitryho Vyukova (`BoundedQueue.hpp`, paralelní značkování GC);
    - Unicode (data standardní knihovny).
  - Obojí je doplněno z opatrnosti (oponent B0).
  - ThreeTenBP (BSD-3, `kotlin.time`) je ve stdlib všech platforem, tedy na iPhonu i na Androidu. Doplněno v B3 do obecné části (oddíl „BSD 3-Clause License“), plné znění v `files/licence-threetenbp.txt` z distribuce Kotlinu 2.4.21 (`licenses/third_party/threetenbp_license.txt`), hlídá `licenceThreeTenBpMaPlneZneni`.
- Zlib z Chromium obsahuje úpravy (SIMD, CRC32, `cpu_features`) pod BSD-3 „The Chromium Authors“. Text `chromium/src/LICENSE` je doplněný.
- NOTICE Skiko (Apache 2.0 § 4(d)), věta IJG o „Independent JPEG Group“ a poznámka o datech Microsoftu u HarfBuzzu jsou v přehledu.
- Plná znění se zobrazují doslova (`Blok.ProstyText`, bez výkladu Markdownu), aby `*…*` v textech ICU a libpng nezmizely.
- **Odchylka od Q12 A:** plná znění jsou v novém `files/licence-ios.txt` (prostý text, 54 kB) a přehled je v `licence-knihoven.md`. Markdown aplikace by text licencí rozbil: číslované body, `*` a `#` na začátku řádku zakazuje `PribaleneTextyTest`. Změna kódu je jeden řádek v `DokumentObsah.kt`: připojení `blokyProstehoTextu(licence-ios.txt)` na všech platformách. Nový test `licenceIosMajiPlnaZneni` hlídá, že každá knihovna z přehledu, která nemá Apache 2.0, má v souboru oddíl.

Odkazy na stránce jsou `https`. Ručně ověřit, že ťuknutí otevře Safari a URL je v textu čitelná (`12` ř. 149).

---

## 8. Rozdělení na PR, odhad a agenti

| PR | Obsah | Mimo iosMain | Odhad (vč. testů) | Agenti podle `15` |
|---|---|---|---|---|
| (iOS-A nebo `fix/ios-verze`) | `kodVerze` + volání (kap. 1.1) | `shared/commonMain` (čistá funkce + JVM test) | 0,25 d | podle iOS-A; kontrolor-eet (blokace fronty) |
| **B0** `docs/ios-licence` | licence (kap. 7) | jen resource | 0,5 d | koder sonnet, oponent |
| **B1a** `feat/ios-zaloha-core` | `BaleniZipKontejner`, zlib/CommonCrypto, `CteniDbSouboruIos`, `zapisProudove`, `UlozisteIos`, `-lz` v `Config.xcconfig`, testy v `commonTest` + přenosový vektor | `core/commonMain` (nové soubory), `core/commonTest`, `iosApp/Configuration/Config.xcconfig` (1 řádek) | 3 d, ~1100 ř. | **koder opus**, **tester opus**, oponent, **bezpecak**, **kontrolor-eet** (přenosový vektor, `data_xml`, stavy po obnově) |
| **B1b** `feat/ios-soubory` | `PristupUrlIos`, `UlohaNaPozadiIos`, `DokonceniNaPozadi`, `SouboryExportuIos`, `nastaveniSdileni`, `ModulSouboruIos`, `exportDatDostupny() = true`, `KeyboardOptions` u hesla, iOS text `backup_dialog_downloads`, `MazaniIosTest`, Z12/Z12b + samotest | `shared/commonMain` (`expect nastaveniSdileni`, `DokonceniNaPozadi`, `KeyboardOptions`, výběr textu), `shared/androidMain` (no-op `actual`), `tools/ci/kontrola-sql.*` | 2,5 d, ~800 ř. | koder sonnet, tester sonnet (kritické testy opus), oponent, **bezpecak**, designer (2 texty) |
| **B2** `feat/ios-tisk` | kap. 6 | `EngineKable` → `commonMain`, `OMEZENY`/`BT_OMEZENY` + texty | 2–3 d, ~850 ř., + S5 na iPhonu | koder sonnet, tester sonnet, oponent, **bezpecak**, designer |
| **B3** `feat/ios-logo` | kap. 6.7 | – | 0,5–1 d | koder sonnet, **tester opus**, **bezpecak** |

**Pořadí:**

- B0 kdykoli.
- B1a nezávisí na iOS-A, jen řádek `OTHER_LDFLAGS` sladí rebase.
- B1b po B1a. **Zapnutí** (`exportDatDostupny() = true`) až s opravou verze v `main` (Q13) a podle Q3.
- B2 nezávisí na B1.
- B3 po UV2.

Každé PR ve vlastním worktree, rebase na iOS-A po jeho sloučení.

---

## 9. Překryv s iOS-A

| # | Místo | Kdo co | Řešení |
|---|---|---|---|
| 0 | **verze aplikace** (`VERZE_APLIKACE_IOS`, `PokladnaDi.ios.kt:29`) | iOS-A (`TODO PR 7`) | kap. 1.1, Q13. B1b na tom závisí |
| 1 | `shared/iosMain/di/PokladnaDi.ios.kt` | iOS-A: BGTask, trezor, verze, popředí. iOS-B: úklid, moduly | iOS-B přidává nové soubory `ModulSouboruIos.kt` a `ModulTiskuIos.kt`, do `PokladnaDi.ios.kt` jen `includes(…)` a jedno volání |
| 2 | ochrana souborů v adresáři DB | iOS-A | `ObnovaTmp` a snímek použijí stejnou třídu (`CompleteUntilFirstUserAuthentication`) a stejný helper. B1a politiku nemění |
| 2b | **vyloučení adresáře DB ze zálohy iCloud/Finder** | iOS-A | když iOS-A vyloučí celý adresář `Application Support/pokladna` (`NSURLIsExcludedFromBackupKey`), pokryje tím i `ObnovaTmp` a snímek zálohy. iOS-B nic nepřidává, jen to test B1a ověří na souboru v adresáři |
| 3 | ochrana kopií exportu a zálohy (`tmp/export-csv`) | iOS-B (Q6) | `NSFileProtectionComplete`; iOS-A ji jen zapíše do přehledu ochrany (`PRIVACY.md`, `09`) |
| 4 | `ZarizeniTrezor` | iOS-A | záloha čte a obnova zapisuje trezor; plný průchod po iOS-A (Q3) |
| 5 | BGTaskScheduler | iOS-A | záloha a obnova jen v popředí (+ úloha na pozadí z kap. 2.4); souběh řeší zámky `core` |
| 6 | `Info.plist` | iOS-A | iOS-B ho nemění |
| 6b | **`iosApp/Configuration/Config.xcconfig` `OTHER_LDFLAGS`** | iOS-A přidává `-lsqlite3` (`8a366b5b`) | B1a rozšíří týž řádek o `-lz`; jeden řádek, rebase |
| 7 | `iOSApp.swift`, `ContentView.swift` | iOS-A | iOS-B je nemění |
| 8 | pád do logu | iOS-A | iOS-B dodrží pravidlo z kap. 2.2 |
| 9 | `PrivacyInfo.xcprivacy` | nikdo, fáze vydání | časové značky souborů (C617.1), volné místo (E174.1), případně `UserDefaults` (CA92.1). Samostatný úkol fáze „iOS release“ |
| 10 | verze pro zkušební stránku | – | B2 čte `CFBundleShortVersionString` přímo |
| 11 | klíč certifikátu, přežití odinstalace | iOS-A | iOS-B jen předá bajty `.p12`; chování „po přeinstalaci posílá hned“ (kap. 5) ověřuje iOS-A |

---

## 10. Rizika a model hrozeb v kostce

| # | Hrozba / riziko | Opatření |
|---|---|---|
| R1 | FileKit na zařízení: (a) **saver smaže vybraný cíl hned po výběru**, takže při „Nahradit“ a selhání zápisu zmizí i stará kopie; (b) zástupný soubor v `tmp/` po zrušení; (c) čtení nestaženého souboru z iCloudu bez koordinace (`.p12`) | (a) Q14 A: hláška a jedinečné názvy, ruční test; Q14 B jako záloha. (b) úklid kořene `tmp/` (jen 0 B, platný název, > 24 h). (c) ruční test, koordinace jen při selhání (Q4). Export a obnova jdou přes `PristupUrlIos` s koordinací |
| R2 | podvržená záloha (bomba, ZIP64, rozdílný výklad parserů, `extra`, cesta v názvu) | kap. 4.2; parser pod CI na JVM a stejné testy nad produkčním zlib na simulátoru (Q1 A); pak stávající zpevněné SQLite |
| R3 | chyba paměti v nativním adaptéru (visící ukazatel, únik `z_stream`) | stav v `nativeHeap` vlastní proud, `usePinned` jen po dobu jednoho volání, nulování `next_in/next_out`, idempotentní `close`; test useknutého proudu a opakovaného `close` |
| R4 | podvržený `.p12` | `MAX_P12_B` před parsováním; `SecPKCS12Import`; bajty se nulují |
| R5 | heslo `.p12` v klávesnici | `secureTextEntry`, `autoCorrectEnabled = false`; ruční ověření = podmínka sloučení B1b |
| R6 | únik cesty, názvu, účtu z URL a `NSError` | jen `domain:code`; URL se neukládá; bez bookmarků |
| R7 | sdílení do cizích aplikací | jen na pokyn; vyloučené Schránka, Kontakt, Fotky; obecné upozornění na nešifrovanou zálohu; kopie s `Complete` a úklidem 24 h |
| R8 | dočasné soubory, symbolické odkazy | názvy jen z `NazvyExportu`/`NazvyPdf`; `.tmp` → `rename`; úklid jen regulárních souborů bez rekurze; `O_NOFOLLOW`/`O_EXCL` |
| R9 | zápis a čtení vlastních souborů přes výběr | mimo kontejner se nezapisuje (Q14 B); čtení: skutečná cesta deskriptoru (`F_GETPATH`) mimo celé `NSHomeDirectory()` po `realpath` |
| R10 | uspání aplikace během zápisu nebo obnovy | `UlohaNaPozadiIos`/`DokonceniNaPozadi`; po vypršení zrušení bez zápisu do DB; obnova po pádu (`43`) |
| R11 | **paměť: na iOS při překročení zasáhne jetsam (ukončení procesu), ne výjimka** | limity jako Android; čtení přímo do předem alokovaného pole (žádná kopie `NSData` → `ByteArray` navíc); špička ≈ ZIP + buffery inflate, cíl < 200 MiB; změřit v Instruments a `os_proc_available_memory()` na simulátoru i na iPhonu s 64MiB zálohou; přerušená obnova = obnova po pádu |
| R12 | Bluetooth: dialog bez kontextu, cizí zařízení, sledovatelnost | centrál až po akci obsluhy; potvrzení u neznámého zařízení; identifikátor se neloguje; bez režimu na pozadí |
| R13 | ImageIO (logo) | B3: kontrola typu a mezí před dekódováním, `SubsampleFactor`, Mutex a timeout; kritické testy (fuzz, bomby 30 000²); zbytková rizika `51` kap. 18 |
| R14 | iOS testy nejsou v CI | parser a sada testů ZIP ve `commonMain`/`commonTest` (JVM v CI); před PR povinně `:core:` a `:shared:iosSimulatorArm64Test` lokálně, výsledek do popisu PR |
| R15 | linkování `-lz` jen v Debug | ověření Archive (Release) + `otool -L` je položka checklistu B1a |

Úměrnost: pokladna, ne banka. Šifrování ani podpis zálohy se nepřidávají (`13`, `41`).

**Poznámka k pragmatům kopie obnovy (B1b, 24. 12. 2026):** kontrola Z9 v `*DriverFactory.kt` povoluje i `foreign_keys=OFF` a `recursive_triggers=OFF` (tedy i pro driver kopie obnovy na iOS). Za běhu to hlídá `ZapisDb` zpětným čtením pragmat. Autor 24. 12. 2026 pravidlo Z9 nezpřísňuje.

---

## 11. Testy

### 11.1 Automatické

| Sada | Co |
|---|---|
| `:shared:` JVM/host (**v CI**) | `kodVerze` (`"0.3.0"` → 300, `"1.2.3"` → 10203, neplatné tvary → `null`) |
| `core/commonTest` → `:core:jvmTest` (**v CI**) i `:core:iosSimulatorArm64Test` (lokálně) nad `kompreseProTest()` | (a) ZIP z `BaleniZip` (commitnutý vektor, s deskriptorem) → kontejner přečte; (b) ZIP z kontejneru → na JVM ještě `ZipInputStream` a `BaleniZip.zkontroluj`/`rozbal`, stejný manifest i SHA-256; (c) negativní vektory: 1 a 3 položky, pořadí, adresář, jiný název lokální × CD, mezera a předřazená data, komentář EOCD i položky, disk ≠ 0, počet na disku ≠ celkem, `cd_offset + cd_size` ≠ EOCD, ZIP64 značky, `extra` 0x0001, neznámé a přetékající `extra`, metoda 0, 12, 14, šifrování, bit 3 u metody 0, nepovolené příznaky, deskriptor bez signatury nebo 12 B, deskriptor ≠ CD, bez bitu 3 lokální CRC ≠ CD, špatné CRC, useknutý soubor, **useknutý proud DEFLATE**, zbytek za koncem proudu, bomba (`MAX_DB` + 1), manifest `MAX_MANIFEST` + 1, `rozbalDb` nad `MAX_DB`, u32 > 2^31; (d) `prvniManifest` u zálohy budoucí verze (3 položky, jiné CD) i u poškozeného CD; (e) **fuzz s pevným seedem** (mutace platného ZIPu, náhodné bajty), časový limit sady, jen `ZalohaZipException`/`ZalohaPrilisVelkaException`; (f) opakovaný `close` proudu; (g) čas DOS v UTC a minimum 1980 |
| `core` přenosový vektor (JVM i iOS) | kap. 5: obnova vektoru s `aplikace = 300`, `data_xml` bajt po bajtu, znovusestavení Dat validátorem (`Europe/Prague`, test i s jinou TZ procesu), CEKA, PROPADLO, storno; verze 299 → `NovejsiVerze` |
| `:core:iosSimulatorArm64Test` (lokálně) | vektory RFC 1951 a NIST SHA-256 nad produkčními adaptéry; `zapisProudove`: `O_EXCL`, podstrčený symbolický odkaz, třída ochrany po vytvoření **i po přejmenování** na DB, fsync; celý tok záloha → obnova na iOS s fake trezorem (vzor `ObnovaCelyTokAndroidTest`, `-lsqlite3`) |
| `:shared:iosSimulatorArm64Test` (lokálně) | `SouboryExportuIos`: zápis a čtení (scoped `start == false`), limit + 1, rychlé odmítnutí podle velikosti, `NeplatnyCil` pro ne-file URL a cestu v kontejneru **po `realpath`** (`/private/var` × `/var`) i pro neexistující cíl, `kopieProSdileni` (neplatný název, `.tmp` po chybě, souběh), `uklid` (24 h s podstrčeným časem; v kořeni `tmp/` jen prázdný soubor s platným názvem, ne neprázdný, ne mladší, ne cizí název; adresář a odkaz ignoruje); zrušení čtení během koordinace (`cancel()` zavolán, žádná výjimka z bloku); `MazaniIosTest` obrácený; B2: `KreslicRastruIos`, `UlozisteTiskarnyIos`, konstrukce `TiskPlatformy`/`BluetoothIos.stav()` bez centrálu (jen obal), `restricted` → `OMEZENY` |
| `:shared:testAndroidHostTest` (v CI) | `nastaveniSdileni` a `DokonceniNaPozadi` na Androidu beze změny chování; `EngineKable` po přesunu |
| `tools/ci/kontrola-sql.sh` | samotest nových výjimek Z12/Z12b |

### 11.2 Ručně v simulátoru (iOS 16 a nejnovější)

**Sestavení pro ruční průchod (zjištěno 25. 12. 2026):** build bez podpisu (`CODE_SIGNING_ALLOWED=NO`, jen linker-signed) nemá simulované entitlements. Keychain pak vrací `-34018` („Client has neither application-identifier nor keychain-access-groups entitlements“) a import `.p12` hlásí „Certifikát se nepodařilo uložit“. Pro ruční průchod proto stavět s ad-hoc podpisem:

`xcodebuild … -sdk iphonesimulator CODE_SIGN_IDENTITY=- CODE_SIGN_STYLE=Manual DEVELOPMENT_TEAM= build`

Pro unit testy a kontrolu sestavení stačí build bez podpisu.

1. `.p12` z „Na mém iPhonu“: import, špatné heslo, opakování, zrušení, soubor > limit.
2. Export CSV: uložit, ověření, „Nahradit“ existující soubor, zrušit výběr (zástupný soubor v `tmp/` po 24 h zmizí), sdílet (v nabídce chybí Kopírovat, Přiřadit kontaktu, Uložit obrázek), připomenutí zmizí.
3. Záloha → smazání aplikace v simulátoru → nová instalace → „Máte zálohu?“ → obnova. Data sedí. Aplikace pak hlásí „Klíč certifikátu v tomto telefonu chybí“ a chce nový import `.p12`. To je očekávané, protože obnova mění instalaci (kap. 5).
4. Obnova zálohy z emulátoru Androidu (PG, 0.3.0) na simulátoru a opačně, po opravě verze (kap. 1.1).
5. PDF účtenky: sdílení (Tisk v nabídce zůstal), Soubory, úklid po 24 h.
6. Při startu se neukáže dialog Bluetooth (B2).
7. Paměťová špička obnovy 64MiB zálohy (Instruments).
8. **Vlastní výběr souboru (kap. 2.1, podmínka sloučení `fix/ios-vyber-souboru`, splněno 25. 12. 2026, výsledky `09` kap. 12a):**
   - dvojí rychlé klepnutí na soubor u `.p12`, obnovy i v Diagnostice: bez pádu, soubor se načte jednou;
   - zavření gestem dolů i tlačítkem „Zrušit“, hned potom znovu otevřít: picker se otevře;
   - export „Uložit“ i „Zrušit“, hned potom znovu „Uložit“;
   - druhý import `.p12` hned po prvním;
   - scénář původního pádu: obnova zálohy z Androidu, pak import `.p12`.

   Unit testy pokrývají jen logiku za seamem. Skutečný UIKit (prezentace, `presentedViewController`, zavírací animace) ověří jen tento průchod.

### 11.3 Na fyzickém iPhonu autora (iPhone 16 Pro, jen ladicí aplikace `cz.ok3nko.pokladna.debug`, PLAYGROUND)

Kroky 1–5 jsou nedestruktivní: soubory jdou do nové složky `Pokladna-test` v iCloud Drive, kterou autor po testu smaže sám.

1. `.p12` z iCloud Drive stažený, **nestažený** (stažení) a nestažený offline (hláška nebo zrušení po limitu, aplikace nezamrzne). Rozhoduje o Q4.
2. Export a záloha do iCloud Drive a do „Na mém iPhonu“: ověření, **„Nahradit“ existující zálohu a zápis přerušit** (režim Letadlo u iCloudu nebo přechod na pozadí). Hláška odpovídá kap. 4.1 a v aplikaci se nic neztratí. Volitelně File Provider (Disk Google).
3. **Přechod na pozadí** během uložení, ověření a sdílení zálohy (tlačítko Domů hned po potvrzení): po návratu je výsledek dokončený, nebo chyba, nikdy rozpracovaný soubor vydávaný za ověřený.
4. Sdílení PDF a zálohy do Mailu a Zpráv, zamčení telefonu během sdílení.
5. **Klávesnice u hesla `.p12`** (podmínka sloučení B1b): bez QuickType, bez učení, zabezpečené pole.
6. **Obnova na iPhonu – jen s předchozím souhlasem autora.** Obnova jde jen na telefonu bez tržeb, takže je nutné smazat ladicí aplikaci, a to je destruktivní pro data ladicí aplikace. Dialog se zeptá před krokem. **Alternativa bez souhlasu: jen simulátor (11.2/3, 4).** Po souhlasu: záloha ladicí aplikace → smazání ladicí aplikace → instalace → obnova → data sedí → aplikace chce nový import `.p12` (klíč z Keychainu se kvůli změně instalace nepoužije, kap. 5) → po importu fronta posílá.
7. B2: dialog Bluetooth až po „Povolit“, zamítnutí → Nastavení, Bluetooth vypnutý, hledání PT-210, zkušební tisk, účtenka, tisk po restartu aplikace (`retrievePeripherals`), přechod na pozadí během tisku → `PRERUSENO`. Výsledky do `09` S5 (iOS) a `10`.

**Podmínka sloučení B2** (hlavně pro zápis **bez odezvy**):
- během tisku: vypnutí tiskárny uprostřed, odchod z dosahu, tlačítko Domů na 10 s a zpět, zamčení telefonu; pokaždé `PRERUSENO` (nikdy „Hotovo“ u neúplného výtisku) a další výtisk vyjde čistý;
- dlouhý tisk bez dotyku: displej nezhasne;
- první tisk po startu aplikace s vypnutým Bluetooth;
- tisk po restartu aplikace s tiskárnou, která neinzeruje.

---

## 12. Otevřené otázky pro autora

Doporučená varianta je vždy první. Q1–Q12 jsou z v1 (Q4 přeformulována), Q13 a Q14 jsou nové.

- **Q1 – ZIP zálohy na iOS:** **A** minimální ZIP ve `core/commonMain` + zlib/CommonCrypto na iOS, jedna sada testů v `commonTest` (JVM v CI i produkční zlib na simulátoru) · B celé v `core/iosMain`, testy jen lokálně · C na iOS zápis bez komprese.
- **Q2 – Rozdělení PR:** **A** B0 licence, B1a `core`, B1b `shared`, B2 tisk, B3 logo po UV2 · B jedno B1 (soubory + ZIP + licence) a B2 · C vše v jednom PR.
- **Q3 – Kdy zapnout export, zálohu a obnovu na iOS:** **A** s B1b, jakmile je v `main` oprava verze (Q13); jen PG, záloha s `trezor_stav = NEDOSTUPNY`, plný průchod po trezoru iOS-A · B sloučit B1b až po trezoru iOS-A · C zapnout jen CSV, zálohu a obnovu až po trezoru (nová podmínka ve `commonMain`).
- **Q4 – Čtení `.p12` na iOS:** **A** nechat dnešní cestu (FileKit 0.15 scoped přístup má), ověřit na iPhonu (11.3/1); koordinaci doplnit jen při prokázaném selhání · B doplnit koordinaci hned (`expect`/`actual` `nactiVybrany`, změna `commonMain` a `androidMain`) · C číst přes `SouboryExportu.precti` na obou platformách.
- **Q5 – Allowlist Z12/Z12b** pro `SouboryExportuIos.kt` (B1b) a `UlozisteTiskarnyIos.kt` (B2): **A** ano, výjimka na přesné cestě + samotest · B profil tiskárny bez mazání a přejmenování (bez atomického zápisu) · C nepovolit a tisk bez uloženého profilu.
- **Q6 – Ochrana kopií exportu a zálohy v `tmp`:** **A** `NSFileProtectionComplete` (jako PDF) · B `CompleteUntilFirstUserAuthentication`.
- **Q7 – Profil tiskárny na iOS:** **A** soubor v Application Support vyloučený ze zálohy (`47` U-A) · B `NSUserDefaults` (zálohuje se, další required-reason API).
- **Q8 – AirPrint:** **A** nedělat (sdílení PDF nabízí Tisk) · B ano v B2 (`UIPrintInteractionController`, kanál `TISK`).
- **Q9 – Dekodér loga na iOS:** **A** samostatně po UV2 (B3, ImageIO s kontrolou hlavičky a stropem) · B nechat `podporovano = false` do 1.0.
- **Q10 – Redakce logu Kable:** **A** přesunout `EngineKable` do `commonMain` · B kopie v iosMain.
- **Q11 – Obnova zálohy z Androidu na iPhonu a opačně:** **A** povolit, s opravou verze (Q13) a přenosovým vektorem v testech · B zakázat podle platformy (změna manifestu → `41`).
- **Q12 – Licence pro iOS:** **A** oddíl „Jen v aplikaci pro iPhone“ ve stávajícím souboru · B samostatný soubor jen na iOS.
- **Q13 – Kdo opraví verzi aplikace na iOS** (`VERZE_APLIKACE_IOS = 1` → `kodVerze(CFBundleShortVersionString)`): **A** iOS-A ve své větvi (je to jeho `TODO PR 7` i soubor), B1b se zapne až po sloučení · B samostatné mini-PR `fix/ios-verze` hned, iOS-A ho převezme · C B1b samo.
- **Q14 – Uložení exportu a zálohy na iOS** (FileKit saver vybraný cíl smaže hned po výběru): **A** ponechat FileKit saver, ošetřit hláškou a jedinečným názvem a otestovat (11.3/2) · B vlastní export `asCopy = true` s hotovým souborem (`expect VyberUmisteni`, iOS větev `TokUlozeni`, +1 d) · C na iOS jen sdílení bez výběru umístění.

---

## 13. Dopady na ostatní dokumenty (po schválení, dokumentarista)

- `00`: řádek pro `53` (dělá řídicí session nebo dokumentarista).
- `12` fáze „iOS release“:
  - B0–B3 a oprava verze jako položky;
  - odškrtnout ř. 149 po B0 a ř. 100 (PDF v iOS Souborech) po ručním testu B1b;
  - nová položka `PrivacyInfo.xcprivacy`.
- `21`: verze na iOS = stejné schéma `versionCode` z `CFBundleShortVersionString`; checklist (licence skiko, Archive + `otool -L`).
- `40` kap. 6.3 a R2, `41` kap. 6.4, `43`: iOS už není stub; `43`: Keychain po přeinstalaci.
- `47` kap. 3, 5.1, 5.4, řádek „později / iOS release“; nový stav `OMEZENY`.
- `51` kap. 13: iOS dekodér = B3.
- `08` omezení iOS: tisk jen BLE, bez režimu na pozadí; saver FileKitu maže nahrazovaný cíl.
- `09` S5 (iOS), `10`, `30` (sady v `commonTest` pro ZIP).
- `PRIVACY.md` (cs, en, web), `zasady.md`: iOS – Bluetooth jen k tisku, soubory jen na pokyn obsluhy, dočasné kopie 24 h; koordinovat s iOS-A.
