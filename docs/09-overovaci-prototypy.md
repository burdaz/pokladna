# 09 – Ověřovací prototypy (spike): podpis certifikátem a BLE tisk

Stav 7. 12. 2026: **kód je napsaný, ale zatím nebyl zkompilován ani spuštěn** (v Cowork sandboxu není Android SDK, Xcode ani přístup k Mavenu). Logiku ověřitelnou mimo zařízení jsem ověřil v Pythonu (viz kap. 4).

## 1. Co se ověřuje

| # | Riziko | Kde v kódu | Úspěch = |
|---|---|---|---|
| S1 | Android 12+ otevře **legacy `.p12`** od CA EET (RC2-40/3DES) a klíč jde do AndroidKeyStore | `eet/src/androidMain/.../P12Loader.android.kt` | import OK, úložiště „AndroidKeyStore, hardware: ano/ne“ |
| S2 | iOS `SecPKCS12Import` otevře legacy `.p12`, `SecKeyCreateSignature` podepíše PKCS#1 v1.5 SHA-256 | `eet/src/iosMain/.../P12Loader.ios.kt` | import OK |
| S3 | Podpis na zařízení je **bajtově shodný** se vzorem FS | diagnostika, sekce 3 | „SHODA se vzorem FS“ |
| S4 | Odeslání na **playground** z telefonu (Ktor OkHttp/Darwin, TLS) | diagnostika, sekce 3 | `Prijato`, POK končí `-ff`; ověřovací mód → `OverenoOk` |
| S5 | **Bluetooth tisk** ESC/POS na levnou 58mm tiskárnu: Android SPP i BLE, iPhone BLE (`47`) | `shared/.../printing/` (`SppTransport`, `BleTransport`) | vytiskne se zkušební stránka a účtenka rastrem (kap. 11) |

### 1a. Doplňková ověření pro modul `core` (návrh `16`)

Nejsou součástí brány fáze 1 (S1–S5). Ověřují se na zařízeních, až bude příslušný kód (sloupec Kdy).

| # | Riziko | Kdy | Úspěch = |
|---|---|---|---|
| S6 | **OID politiky a řetězec v produkčním `.p12`**: skutečný produkční pokladní certifikát má OID `1.2.203.19122063.10.1.102.x.y` a `.p12` obsahuje SubCA a root s otisky z `02` kap. 2.1 (`16` kap. 5.10, O8) | fáze 6 (první produkční certifikát z DIS+), dříve jen pokud bude k dispozici | OID a otisky zapsané do `02` kap. 2.2; import do produkční DB bez varování |
| S7 | **Android 12: pragmy SQLite** se nastaví v `onConfigure`/`onOpen` a zpětné čtení vrátí `foreign_keys=1`, `journal_mode=wal`, `synchronous=2`, `recursive_triggers=1`; SQLite 3.32 zvládne dialekt 3.30 (`16` kap. 3.1, 3.5) | PR 1–2b (fáze 2), smoke test na telefonu s Androidem 12 | zpětné čtení pragmat bez neshody, schéma a triggery se vytvoří |
| S8 | **iOS se zamčeným telefonem po prvním odemčení**: BG task otevře DB (ochrana `CompleteUntilFirstUserAuthentication`) a podepíše klíčem z Keychain (`AfterFirstUnlockThisDeviceOnly`); před prvním odemčením po restartu `NedostupnaDoOdemceni` bez přejmenování či založení DB (`16` kap. 3.5, 5.12, R19, N-1) | PR 7 (fáze 3); na iPhonu vynecháno 26. 12. 2026, přijaté riziko (`54` B-iOS-6, B-iOS-7; kap. 13) | zamčeno po odemčení: dávka proběhne a tržba dostane POK; před odemčením: task skončí bez chyby, DB beze změny |
| S9 | **HTTP/1.1 z iOS**: Darwin engine může vyjednat HTTP/2 přes ALPN; ověřit, že to playground přijímá (`16` kap. 13 O3, E6) | se S4 na iPhonu | protokol z logu / `X-Global-Transaction-Id`, POK `-ff` |
| S10 | **Transport EET na iOS a OkHttp – ruční ověření** (`19` kap. 0b, 7): iOS proti skutečnému TLS (`posliSoap(PLAYGROUND)` → `Telo` 200; badssl expired/self-signed → −1201/−1202); znovupoužití spojení na iOS (CFNetwork neopakuje POST na zastaralém spojení – na simulátoru ověřeno, na zařízení ne); 307/308; ruční test s proxy/user CA (Android selže, iOS projde = přijaté riziko A); na testovacím iPhonu žádný CA profil ani proxy; `CFNETWORK_DIAGNOSTICS` jen lokálně, `.xcscheme` nikdy necommitovat | před ostrým provozem (fáze 6), nejpozději PR 7 | viz `19` kap. 7; výsledky níže |

**Výsledek S9 (O3, 12. 12. 2026, kontrolor EET, z ČR, bez POST):** `openssl s_client -alpn h2,http/1.1` a `curl --http2` – PG i produkce TLSv1.3, „No ALPN negotiated“; curl na PG HTTP/1.1; PG bez `Alt-Svc`; server `CertificateRequest` neposílá (`openssl -msg`). Produkce na GET neodpověděla, `Alt-Svc` produkce **neověřeno**. Závěr: O3 uzavřít variantou A (`19` kap. 5), kontrolu ALPN/`Alt-Svc` zopakovat před ostrým provozem. Na zařízení s `CFNETWORK_DIAGNOSTICS` neověřeno (není nutné, ALPN h2 se nevyjednává).

**Výsledek transportu proti PG (PR 3c, 12. 12. 2026):** `PlaygroundIT` (JVM) 3/3, včetně `transportPosliSoapNaPlayground` (`posliSoap(PLAYGROUND)` → `Telo` 200, `verze` HTTP/1.1, `Prijato` s POK `-ff`). S10 zatím neprovedeno; na iOS simulátoru v tomto prostředí končil i `https://example.com` chybou −1202 (prostředí, ne kód), proto TLS na iOS ověřit na zařízení.

**Výsledek S7 (12. 12. 2026, PR 1 `feat/core-modul`):** `tools/claude/gradle.sh :core:connectedAndroidDeviceTest`, 31/31 testů na obou zařízeních.

| Zařízení | Android | SQLite | Výsledek |
|---|---|---|---|
| emulátor `Pokladna_API_31` | 12 (API 31) | 3.32.2 | 31/31 |
| Motorola moto g06 power | 15 (API 35) | 3.44.3 | 31/31 |

- Pragmy zpětným čtením OK: `foreign_keys=1`, `journal_mode=wal`, `synchronous=2`, `recursive_triggers=1`. Dialekt 3.30 se na SQLite 3.32.2 vytvoří.
- Zjištění (a): framework bez `NO_LOCALIZED_COLLATORS` zakládá tabulku `android_metadata`. Tolerováno, testy ji vylučují přes `objektySchematu`. Zbytkové riziko: framework může zapsat locale při změně jazyka telefonu.
- Zjištění (b): bez `setWriteAheadLoggingEnabled(true)` před otevřením framework při každém otevření 2× přepíná žurnál truncate↔WAL a zapisuje hlavičku i do poškozené nebo novější DB. Opraveno (WAL se zapíná před otevřením).
- O9: DB z PR 1 mají `user_version = 1` jen s `db_info`; po PR 2 se zakládají znovu (v1 se rozšiřuje bez migrace).
- Fyzický telefon s Androidem 12 zatím není; S7 ověřeno na emulátoru API 31 (rozhodnutí autora). Po PR 2b zopakováno na API 31 i 35, viz kap. 6.

## 2. Postup na Macu

```bash
# jednorázově: Gradle wrapper (v prázdném adresáři, starší systémový Gradle neumí AGP 9)
mkdir /tmp/w && cd /tmp/w && gradle wrapper --gradle-version 9.6.1
cp -R gradlew gradlew.bat gradle ~/git/eet/ && cd ~/git/eet && chmod +x gradlew

# testy jádra
./gradlew :eet:jvmTest                     # JVM (golden testy, podpis testovacím p12)
./gradlew :eet:iosSimulatorArm64Test       # stejné common testy na iOS simulátoru
EET_PLAYGROUND=1 ./gradlew :eet:jvmTest --tests '*PlaygroundIT*'   # reálný playground (z ČR)

# Android
./gradlew :androidApp:installDebug         # na připojený telefon

# iOS
open iosApp/iosApp.xcodeproj               # tým jen přes TEAM_ID v Configuration/Config.xcconfig (ne Signing → Team), Run na iPhone
```

Testovací `.p12` (`docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1/`) je potřeba dostat do telefonu, např. přes AirDrop, Soubory nebo Disk. Heslo je ve stejné složce.

## 3. Diagnostická obrazovka (Android i iOS)

1. **Pokladní certifikát:**
   - vybrat `.p12`, zadat heslo, **Importovat**;
   - zobrazí subjekt, EIČ a úložiště klíče (S1/S2).
2. **Golden test podpisu:** podepíše vzorovou zprávu FS a porovná DigestValue a SignatureValue (S3). Funguje jen s testovacími certifikáty CZ00000019, CZ683555118 a CZ8551015704.
3. **Playground FS:** ostrý mód a ověřovací mód, tržba 1,00 Kč (S4).
4. **Tiskárna** – sekce je z diagnostiky odebraná 19. 12. 2026 (`42` B-D6). Zkušební tisk je od #150 v Nastavení › Tiskárna (BLE od #160); postup S5 je v `47` kap. 12.1, výsledky v kap. 11 níže.

## 4. Co je ověřeno bez zařízení (sandbox, Python)

| Kontrola | Skript | Výsledek |
|---|---|---|
| Kanonický Body a SignedInfo z `EetXml.kt` = lxml exc-c14n; podpis sedí; XSD | `tools/eet-verify/verify_template.py` | ✅ |
| Vzory FS: digest, podpis, nový podpis testovacím p12 | `tools/eet-verify/verify_fs_samples.py` | ✅ 3/3 |
| `Sha256.kt`: konstanty z FIPS 180-4, přepis algoritmu vs. hashlib | `tools/eet-verify/verify_sha256.py` | ✅ |
| `PragueTime.kt` (SEČ/SELČ bez knihovny) vs. IANA `Europe/Prague`, 200 000 časů 2000–2050 + hrany přechodů | `tools/eet-verify/verify_prague_time.py` | ✅ 0 rozdílů |
| Mapování CP852 v `EscPos.kt` | jednorázově (Python codec cp852) | ✅ 35/35 |
| `FsVzory.kt` = hodnoty z originálních vzorů | jednorázově | ✅ |
| `PlaygroundIT` proti reálnému playgroundu po PR 3a (kontrolor-eet, 12. 12. 2026, z ČR) | `EET_PLAYGROUND=1 ./gradlew :eet:jvmTest --tests '*PlaygroundIT*'` | ✅ 2/2: podepsaná odpověď FS projde zpevněným `MiniXml`, POK `-ff`, shoda UUID, `test=true`, opakování s novým UUID a `prvni_zaslani=false`, ověřovací mód `OverenoOk`. První pokus 1851 ms (blízko mezní doby 2 s, výchozí timeout 3 s) – podklad pro R5 a nastavení mezní doby v `core` |

### 4a. S2/S3 na iOS simulátoru (`SignatureIosTest`, od PR C0 `SignatureTestovacimP12IosTest`)

Stav 12. 12. 2026: ✅ `./gradlew :eet:iosSimulatorArm64Test` (Xcode 27.2, simulátor iOS 27.2). Test `podpisTestovacimP12JeShodnySeVzorem` vypsal „OVĚŘENO: SecPKCS12Import + SecKeyCreateSignature, 3 vzory FS bajtově shodné“ (`eet/build/test-results/iosSimulatorArm64Test/…SignatureIosTest.xml`).

- `SecPKCS12Import` otevře všechny tři legacy `.p12` od CA EET (CZ00000019, CZ683555118, CZ8551015704) a EIČ z CN odpovídá názvu souboru (S2).
- `SecKeyCreateSignature` podepíše kanonický SignedInfo každého vzoru FS **bajtově shodně** se `SignatureValue` vzoru, DigestValue sedí a certifikát = `BinarySecurityToken` vzoru (S3).
- Podpisy vzorů se ověří veřejným klíčem ze vzoru (`SecKeyVerifySignature`) proti našemu SignedInfo.
- Kontrola je společná s JVM testem (`commonTest/…/PodpisTestovacimP12.kt`), ten vypisuje „OVĚŘENO: JVM PKCS12 + SHA256withRSA, …“.

Testovací `.p12` nejsou v gitu. Gradle (`eet/build.gradle.kts`) postupuje takto:

- **adresář `docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1/` existuje:** předá jeho absolutní cestu v `EET_P12_DIR` (iOS přes `SIMCTL_CHILD_EET_P12_DIR`) a všechny soubory jsou povinné, chybějící soubor = selhání;
- **adresář chybí (CI):** `jvmTest` i `iosSimulatorArm64Test` test s `.p12` vynechají (v reportu není) a v logu buildu je hláška „S2/S3 (podpis testovacími .p12) přeskočeny: chybí docs/zdroje/…“ (viditelná i s `-q`). Je-li úloha UP-TO-DATE nebo z cache, hláška se nevypíše.

Výsledek se tedy ověřuje podle výpisu „OVĚŘENO …“ v XML reportu, ne podle počtu prošlých testů.

Na **fyzickém iPhonu** zůstává potvrzení S2/S3 přes diagnostickou obrazovku (sekce 3), protože Security.framework se na zařízení může chovat jinak než v simulátoru.

Statický review KMP kódu proti zdrojům Kable 0.46.1, FileKit 0.17.1, Ktor a šablony JetBrains provedl nezávislý agent. Nalezené problémy jsou opravené:

- test s virtuálním časem;
- pád při čtení souboru;
- sdílený HTTP klient;
- velikost BLE bloku;
- čekání na dostupnost Bluetooth na iOS (od `fix/platformy` vlastní implementace `awaitBluetooth`, ne Kable `Bluetooth.availability`; kvůli iOS je Kable 0.46.0 a FileKit 0.15.0);
- filtr přípon;
- oprávnění po rotaci.

## 5. Známá omezení prototypu

- iOS klíč je jen v paměti, uložení do Keychain (`AfterFirstUnlockThisDeviceOnly`, `16` kap. 5.10, E9) přijde po ověření S2.
- Ověření podpisu potvrzovací zprávy FS (I.CA) zatím chybí.
- Ikona aplikace chybí; pro TestFlight je potřeba 1024×1024.
- `iosApp` je převzatý z oficiální šablony JetBrains (Apache-2.0) a upravený: bundle `cz.ok3nko.pokladna`, Bluetooth oprávnění, bez Preview Content.

## 6. Otevření DB v modulu `core` (PR 2b `feat/core-otevreni`, 13. 12. 2026)

Návrh a rozhodnutí: `22`. Výsledky po opravách z review (poslední commit `c6f5082`):

| Platforma | Příkaz | Testů | Selhání |
|---|---|---|---|
| JVM | `:core:jvmTest` | 363 | 0 |
| iOS simulátor | `:core:iosSimulatorArm64Test` | 356 | 0 |
| Android Motorola moto g06 power (Android 15, API 35) | `:core:connectedAndroidDeviceTest` | 359 | 0 |
| Android AVD `Pokladna_API_31` (Android 12, SQLite 3.32) | `:core:connectedAndroidDeviceTest` | 359 | 0 |

Rozdíl v počtech je dán testy jen pro danou platformu (`jvmTest`, `iosTest`, `androidDeviceTest`). S7 (pragmy na Androidu 12) je po PR 2b zopakován a prošel, včetně pomocníka `PragmySchematu` (`table_info`, `index_list`, `foreign_key_list`, `foreign_key_check` v transakci; `16` kap. 3.5 krok 4).

**Měření `quick_check` / `integrity_check`** (JVM, Mac s procesorem řady M, opt-in `MereniKontrolyTest`, příkaz v `11`; syntetický vzorek 50 000 tržeb za rok):

| Vzorek | Velikost DB | `quick_check` | `integrity_check` |
|---|---|---|---|
| roční | 33 MB | 300 ms | 409 ms |
| pětiletý | 169 MB | 1,43 s | 2,0 s |

- **Na zařízení neměřeno (otevřené).** Hodnoty z Macu jsou dolní odhad; na telefonu budou násobně vyšší. Týká se hlavně `integrity_check` po příznaku poškození ([Q1 A], běží před otevřením) a limitu času BG tasku na iOS. Změřit na telefonu a iPhonu (nejpozději s PR 7).
- Ani roční vzorek nesplňuje cíl `< 100 ms` z `22` kap. 3.4, proto zůstává výchozí `KontrolaDb.PODLE_PRAVIDEL` (synchronně jen po migraci a po příznaku, jinak na pozadí na čtecím spojení). `VZDY_SYNCHRONNE` se nepřepíná.

**`AndroidLocaleTest` ([Q3 A], zařízení):** po změně `Locale.setDefault` a znovuotevření framework přepíše `android_metadata`, ale zlatý seznam objektů schématu zůstane beze změny a `quick_check = ok`. Riziko zápisu do DB při změně jazyka telefonu je tedy přijaté (`16` kap. 11) a ověřené na API 31 i 35.

**Drift pragmat (zařízení):** po `PRAGMA synchronous = NORMAL`, `foreign_keys = OFF` a `recursive_triggers = OFF` na jednom spojení zápisová transakce (D2 = B1) neshodu zjistí a pragmy obnoví přes `execPerConnectionSQL`; další zápisy běží se správnými hodnotami. Ověřeno na API 31 i 35.

**Zjištění z testů na zařízení a simulátoru:**
- WAL bez souboru `-shm` trvalou chybou čtení není: spojení jen pro čtení `-shm` založí (JVM, iOS simulátor, Android API 31 i 35). Trvalá chyba byla ověřena jen na iOS simulátoru: DB ve WAL bez `-wal` → `CANTOPEN` s `errno` `ENOENT`. `errno` (`sqlite3_system_errno`) zná jen iOS (`22` kap. 2.1).
- Neověřeno (zbývá): iOS ochrana souborů a `F_FULLFSYNC` adresáře na zařízení (PR 7, S8), Android 12 na fyzickém telefonu. Ochranu souborů DB na iPhonu potvrdil log 26. 12. 2026 (kap. 13).

## 6a. Klon a restart řady, zpevněné čtení odložených DB (PR 2c `feat/core-klon`, 13. 12. 2026)

Návrh a rozhodnutí: `24` (K1–K6 vše A). Zpevněné čtení nedůvěryhodné (odložené) DB: `immutable=1`, `NOFOLLOW`, `DEFENSIVE`, `trusted_schema=0`, `cell_size_check=1`, `mmap_size=0`, limity a časový rozpočet (`24` kap. 5.3).

**Měření `MereniCteniOdlozenychTest`** (opt-in, příkaz v `11`; tester 13. 12. 2026; rozpočty 2 s na soubor a 5 s celkem):

| Platforma | Vzorek | Velikost | Doba čtení |
|---|---|---|---|
| JVM (MacBook) | roční | 19 124 KiB | 13,6 ms |
| JVM (MacBook) | pětiletý | 95 944 KiB | 17,1 ms |
| Android API 35 (Motorola moto g06 power) | roční | 19 152 KiB | 60,6 ms |
| Android API 35 (Motorola moto g06 power) | pětiletý | 96 068 KiB | 118,8 ms |

- Rozpočty 2 s/soubor a 5 s celkem mají velkou rezervu (nejhorší změřené 118,8 ms). Dřívější hrubé JVM měření v `24` kap. 0.5 (9 ms / 17 ms) je touto tabulkou nahrazeno.
- **iOS neměřeno** (simulátor ani iPhone); změřit nejpozději s PR 7. Android API 31 neměřeno.

**Ověření na zařízení:** Android API 35 (moto g06 power) `:core:connectedAndroidDeviceTest` **498/498**. Zpevňující pragmy `trusted_schema=0`, `cell_size_check=1`, `mmap_size=0` zpětně přečteny. `CancellationSignal` přeruší dotaz po ~300 ms. **Neověřeno:** Android API 31 (emulátor) a fyzický iPhone (iOS: `immutable=1` nad WAL DB bez `-wal`, `sqlite3_progress_handler`, `realpath` kontejneru; `24` nález 15, kap. 5.3).

## 7. S1, S3, S4 na Androidu – Motorola moto g06 power (14. 12. 2026)

Zařízení: Motorola moto g06 power, Android 15 (API 35). Build: debug `cz.ok3nko.pokladna.debug` z `main` 880ae68 (po PR 5b #54). Diagnostická obrazovka (kap. 3), testovací `.p12` z `CAEET_Playground_2026_v1` nahrané do `Download/pokladna-test/` přes `adb push`.

| | Certifikát | Výsledek |
|---|---|---|
| Pojistka prostředí (`27`) | – | debug build s ID `….debug` se spustil bez blokace |
| **S1** import legacy `.p12` | CZ00000019, CZ683555118, CZ8551015704 | ✅ všechny tři: Import OK, platnost do 14. 5. 2027, **úložiště AndroidKeyStore, hardware: ano** |
| **S3** golden test podpisu | všechny tři | ✅ **SHODA se vzorem FS** (digest OK, podpis OK), 46–68 ms |
| **S4** playground, ostrý mód | CZ00000019 | ✅ `Prijato`, POK `…-ff`, `test=true`, HTTP 200, 376 ms |
| **S4** playground, ověřovací mód | CZ00000019 | ✅ `OverenoOk`, HTTP 200, 141 ms |

Poznámky:
- Soubory nahrané přes `adb push` systémový výběr souborů neukáže, dokud nejsou zaindexované (`am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/…`).
- Výsledky diagnostiky se vypisují do sekce **Log** na konci obrazovky, ne u tlačítka. Chybné heslo hlásí `PKCS12 key store mac invalid` (rozlišitelné od problému s legacy šifrou).
- Telefon byl v režimu Letadlo s Wi-Fi (ČR, bez VPN).

**Automatické testy `core` na stejném zařízení** (`:core:connectedAndroidDeviceTest`, `main` 880ae68 včetně PR 2c, 5a, 5b): **766/766**, 0 selhání.

### 7a. Emulátor Android 12 a iOS simulátor (14. 12. 2026, stejný build)

| Prostředí | S1/S2 import | S3 golden test | S4 ostrý mód | S4 ověřovací mód |
|---|---|---|---|---|
| Emulátor `Pokladna_API_31` (Android 12, API 31), CZ00000019 | ✅ Import OK, AndroidKeyStore, **hardware: ne** (emulátor, očekávané) | ✅ SHODA | ✅ `Prijato`, POK `…-ff`, HTTP 200, 660 ms | ✅ `OverenoOk`, HTTP 200 |
| iOS simulátor iPhone 17 (iOS 27.2), CZ00000019 | ✅ `SecPKCS12Import` OK, úložiště „iOS Security.framework (paměť, spike)“ | ✅ SHODA | ✅ `Prijato`, POK `…-ff`, HTTP 200, 3,5 s (první spojení) | ✅ `OverenoOk`, HTTP 200, 31 ms |

Poznámky:
- **iOS: „platnost do: ?“**: datum konce platnosti certifikátu se na iOS v diagnostice nenačte (na Androidu ano). Klíč se zatím neukládá do Keychain (spike). Obojí je požadavek pro PR 4 (E7, E9).
- **S9 nezjištěno:** diagnostika nevypisuje verzi HTTP. Na iPhonu je potřeba protokol zjistit (log nebo doplnit výpis `verze` do diagnostiky).
- Xcode 27.2 nemá samostatnou aplikaci Simulator, simulátory se zobrazují v aplikaci **DeviceHub** (`Xcode.app/Contents/Applications/DeviceHub.app`). Soubory do simulátoru: složka „File Provider Storage“ ve skupině `LocalStorage` aplikace Soubory (`xcrun simctl get_app_container booted com.apple.DocumentsApp groups`).
- Simulátor nenahrazuje fyzický iPhone (Security.framework, Keychain, ochrana dat). Brána S2–S4 pro iOS zůstává otevřená.

**Zbývá pro bránu fáze 1:** fyzický iPhone (S2, S3, S4 se S9 a S10) a S5 (BLE tisk) na obou platformách. Doplněno 26. 12. 2026: S2–S4 se S9 na iPhonu ověřené (kap. 13), S10 s proxy odloženo spolu s Android R-8.

## 8. S11 – ochrana dat Android (PR 7c)

Návrh: `32` kap. 6 a 11.4 (R-8, R-9). Automatická část (CI, `tools/ci/kontrola-manifestu.sh` nad debug i release APK: pravidla M1–M10) neověřuje chování systému – zálohu, D2D ani důvěru v uživatelskou CA. To se ověřuje ručně na zařízeních, výsledky se doplní do tabulek níže. **Data v testu jsou jen testovací tržby PG, nikdy ostrá.** Ladicí aplikace `cz.ok3nko.pokladna.debug`, skripty mají balíček napevno.

### 8a. R-8 – proxy s uživatelskou CA (síť, NSC bez `user` kotev a bez `debug-overrides`) [BZ-14]

Cíl: aplikace (debug i release, NSC platí v obou stejně) nesmí důvěřovat uživatelské CA, takže zprostředkovaný (MITM) provoz k PG musí selhat.

Provádí autor později, na Motorole (Android 15), Mac a telefon na stejné Wi-Fi (ČR, bez VPN). Texty menu a hlášek mitmproxy jsou podle dokumentace z paměti, u každého označeného „ověřit“ zkontrolovat při běhu a případně opravit zde.

1. **Instalace mitmproxy na macOS:** `brew install mitmproxy`; verzi poznamenat (`mitmweb --version`) do tabulky.
2. **Spuštění:** `mitmweb --listen-host 0.0.0.0 --listen-port 8080` (proxy naslouchá v LAN; webové rozhraní běží na `http://127.0.0.1:8081`, otevřít v prohlížeči na Macu). Alternativně `mitmdump --listen-host 0.0.0.0 --listen-port 8080` (jen konzolový výpis). IP Macu v LAN: `ipconfig getifaddr en0`. Při dotazu macOS na příchozí spojení povolit; firewall Macu nesmí port 8080 blokovat.
3. **Proxy na telefonu:** Nastavení → Síť a internet → Wi-Fi → (ozubené kolo u připojené sítě) → Upravit / Proxy → „Ručně“ → Název hostitele proxy = IP Macu, Port = `8080` → Uložit (názvy podle výrobce a verze; ověřit).
4. **Uživatelská CA:** na telefonu v prohlížeči (přes proxy) otevřít `http://mitm.it`, zvolit Android a stáhnout certifikát (soubor `mitmproxy-ca-cert.cer`). Pak Nastavení → Zabezpečení a soukromí → Další zabezpečení → Šifrování a pověření → Instalovat certifikát → Certifikát CA → „Přesto instalovat“ → vybrat stažený soubor (ve Stažených). Telefon může vyžadovat zámek displeje; v řádku „Pověření uživatele“ musí být CA vidět (názvy menu ověřit).
5. **Pozitivní kontrola (povinná, jinak je výsledek bez hodnoty):** v Chrome na telefonu otevřít `https://example.org`; v mitmweb se musí objevit tok `GET https://example.org/` se stavem 200 a **čitelným** (dešifrovaným) obsahem. Pokud tok chybí nebo v něm vidíš chybu TLS, proxy nebo CA nejsou správně a v testu dál nepokračovat.
6. **Test aplikace:** v ladicí aplikaci (`cz.ok3nko.pokladna.debug`) Diagnostika → odeslání ověřovací zprávy na playground (S4, „ověřovací mód“). Log aplikace si zobrazit v sekci Log diagnostiky nebo `adb logcat` (Kermit).
7. **Očekáváno:** v mitmweb/mitmdump událost `CONNECT pg.trzbyeet.gov.cz:443` a chyba TLS od klienta, v logu ve tvaru „Client TLS handshake failed. The client does not trust the proxy's certificate for pg.trzbyeet.gov.cz“ (přesné znění podle verze mitmproxy – ověřit; ekvivalent = klient handshake odmítl, žádný dešifrovaný tok k pg.trzbyeet.gov.cz). V aplikaci výsledek `Nedoruceno` a v logu aplikace `SSLHandshakeException`; obsah zprávy proxy nesmí vidět. Tržba v řadě (pokud byla) zůstane čekat.
8. **Úklid:** v telefonu odebrat CA (Nastavení → Zabezpečení a soukromí → Další zabezpečení → Šifrování a pověření → Důvěryhodná pověření → záložka Uživatel → mitmproxy → Odebrat), vypnout proxy ve Wi-Fi („Žádná“), ukončit mitmweb a na Macu smazat jeho CA a klíč (`rm -r ~/.mitmproxy`), případně `brew uninstall mitmproxy`.

| Datum | Zařízení (Android) | Verze mitmproxy | Pozitivní kontrola (Chrome vidí dešifrovaný provoz) | Log mitmproxy (`CONNECT`, „does not trust“) | Aplikace `Nedoruceno` / `SSLHandshakeException` | Výsledek |
|---|---|---|---|---|---|---|
| | Motorola moto g06 power (15) | | | | | |

### 8b. R-9 – záloha a D2D (`allowBackup=false`, `dataExtractionRules`, `noBackupFilesDir`) [BZ-4]

Skripty (jen ladicí balíček, žádný parametr, zařízení přes `ANDROID_SERIAL`, stav správce záloh se vrací; příkazy v `11`):

- `tools/android/test-zaloha-cloud.sh` – cloud přes `LocalTransport` s `is_encrypted=true`: aplikace nesmí být ve stavu stopped (skript ji spustí, jinak exit 2, protože „Backup is not allowed“ vrací systém i pro stopped); `bmgr backupnow` musí odmítnout („Backup is not allowed“ nebo ekvivalent); na emulátoru s Google APIs (po `adb root`) je adresář LocalTransportu bez položek balíčku. Nic nemaže ani neodinstalovává. Běží na emulátorech i na Motorole.
- `tools/android/test-zaloha-d2d.sh` – `D2dTransport` v test mode, **jen na emulátorech** (`Pokladna_API_31`, `Medium_Phone_API_37.0`; Motorolu D2D nikdy, rozhodnutí autora): seznam souborů „před“ (musí být neprázdný), záloha (musí skončit `Success`), vypnutí automatické obnovy, **odinstalace a nová instalace** `cz.ok3nko.pokladna.debug`, obnova (musí skončit `restoreFinished: 0`). Prošlo = po obnově není žádný soubor ze seznamu „před“ (mimo čistou instalaci) a nic z `no_backup/`, žádná DB WorkManageru. **Neprůkazný test (exit 2, nikdy „prošlo“):** záloha odmítnuta, žádná sada k obnově, obnova bez `restoreFinished: 0`, prázdný seznam „před“. **Skript smaže data aplikace (testovací tržby PG) a klíč `.p12` v AndroidKeyStore**, před tím se výslovně zeptá a při selhání instalace nechá stažené APK v dočasném adresáři (cesta se vypíše). Produkční `cz.ok3nko.pokladna` se nikdy neodinstalovává.
- **Pozitivní kontrola obou testů (povinná, jinak je výsledek bez hodnoty):** test, který nikdy neselže, nic neprokazuje. Postup (jen lokálně, **nikdy commit ani merge**): v pracovní kopii `androidApp/src/main/AndroidManifest.xml` dočasně nastavit `android:allowBackup="true"` a odstranit atribut `android:dataExtractionRules` (případně ponechat soubor s `<include domain="file" path="."/>` v `cloud-backup` i `device-transfer`), sestavit a nainstalovat `:androidApp:installDebug`, vytvořit testovací tržby PG. Očekáváno: **cloud** test záloze nebrání (`bmgr backupnow` → `Success`, tedy skript skončí NEPROŠLO, resp. exit 1) a **D2D** test skončí **NEPROŠLO** (po obnově přibyly soubory ze seznamu „před“). Skončí-li některý „prošlo“ nebo neprůkazně, je skript nebo postup vadný; opravit a nepoužít výsledek. Poté změny v pracovní kopii vrátit (`git checkout -- androidApp/src/main`) a sestavení znovu nainstalovat. Výsledek pozitivní kontroly zapsat do tabulky.
- **Finální XML** ověřit na emulátorech API 31 a 37 (sekce `cross-platform-transfer` na API 37; AVD s API 36.1 není, samostatně neověřeno); na API 31 parser sekci `cross-platform-transfer` a `<property>` ignoruje, na 37 (Android 16+ s parserem QPR2) ji čte (v logcatu nesmí být chyba parsování `data_extraction_rules`). Opakovat po merge 7d2 (WorkManager, jeho DB v `no_backup/`).

**Zjištění z prvních běhů (15. 12. 2026, emulátor API 37), opraveno ve skriptech:**

- `bmgr backupnow` vypisuje souhrn `Backup finished with result: Success` i tehdy, když transport balíček odmítl; rozhoduje řádek `Package <balíček> with result: …` (dřívější kontrola souhrnu by dala falešný úspěch zálohy).
- Na čisté instalaci bez tržeb jsou v datech jen `files/profileInstalled` a `no_backup/logs/…`; D2D skript proto před zálohou vytvoří kontrolní soubory `files/r9-kontrola.txt`, `databases/r9-kontrola.db`, `shared_prefs/r9-kontrola.xml`, aby test prověřil pravidla domén.
- Návrat do `bmgr enable false` spustí v systému **smazání úložiště všech transportů záloh** (logcat: „Initializing (wiping) backup transport storage“). Skripty proto na telefonu s vypnutou zálohou odmítnou běžet (jen emulátor); na telefonu se zapnutou zálohou se stav nemění.
- D2D obnova na emulátoru (Google APIs, test mode) končí `restoreFinished: -1000` i u pozitivní kontroly → krok obnovy D2D na emulátoru neověřitelný. Z D2D testu na emulátoru je průkazný jen krok zálohy (náš build: transport balíček odmítne; pozitivní kontrola: `Success`).
- Na API 31 `monkey` aplikaci nespustí (exit 251) a `am start` jen přenese do popředí starou úlohu (dialog oprávnění), aplikace zůstane `stopped=true`; skript proto spouští launcher aktivitu přes `am start -W --activity-clear-task`.
- **Souhrn R-9:** cloud záloha je odmítnutá na API 31 i 37 a test to prokazuje (pozitivní kontrola rozliší). U D2D je na emulátorech průkazný jen krok zálohy (náš build transport odmítne, kontrolní build se zazálohuje); obnova D2D na emulátoru nefunguje (`-1000`), takže „po obnově nic nepřibude“ ověřit nelze. Na Motorole je záloha v systému vypnutá, cloud test tam nelze bezpečně provést. Ochranu dat v D2D tedy nese hlavně umístění v `noBackupFilesDir` a pravidla `device-transfer` (M7 v CI).
- Neinteraktivní potvrzení (`ZALOHA_POTVRZENI_EMULATOR=<slovo>`) jen na emulátoru (`ro.kernel.qemu`/`ro.boot.qemu`); na telefonu vždy interaktivně.

Skripty vznikly bez zařízení; přesné názvy transportů, nastavení `backup_enable_d2d_test_mode` a `backup_auto_restore` a tvar výpisů `bmgr` (výsledek `Success`, `restoreFinished: 0` podle zdrojů AOSP `Bmgr.java`) je třeba při prvním běhu ověřit (případné opravy skriptů zapsat sem).

| Test | Zařízení (API) | Datum | Výsledek | Poznámka |
|---|---|---|---|---|
| cloud (`test-zaloha-cloud.sh`) | emulátor `Pokladna_API_31` | 15. 12. 2026 | ✅ PROŠLO | `Package cz.ok3nko.pokladna.debug with result: Backup is not allowed`; LocalTransport bez root nečitelný (`adb root` nepoužit – emulátor sdílený s jinými testy) |
| cloud (`test-zaloha-cloud.sh`) | emulátor `Medium_Phone_API_37.0` | 15. 12. 2026 | ✅ PROŠLO | `Package cz.ok3nko.pokladna.debug with result: Backup is not allowed` (2 běhy); LocalTransport bez root nečitelný |
| cloud (`test-zaloha-cloud.sh`) | Motorola moto g06 power (35) | 15. 12. 2026 | — neprovedeno | záloha v systému vypnutá – test nelze bezpečně provést (skript skončil bez změn: návrat do „vypnuto“ by smazal úložiště transportů záloh); spustil autor |
| D2D (`test-zaloha-d2d.sh`) | emulátor `Pokladna_API_31` | 15. 12. 2026 | ⚠ neprůkazné (exit 2) | záloha: `Transport rejected package because it wasn't able to process it at the time` – data se nepředala (stejně jako API 37) |
| D2D (`test-zaloha-d2d.sh`) | emulátor `Medium_Phone_API_37.0` | 15. 12. 2026 | ⚠ neprůkazné (exit 2) | záloha: `Transport rejected package because it wasn't able to process it at the time` (D2dTransport, test mode) – data se nepředala; obnova na emulátoru neověřitelná (viz pozitivní kontrola) |
| pozitivní kontrola cloud (`allowBackup="true"`, bez pravidel) → záloha proběhne | emulátory API 31 a 37 | 15. 12. 2026 | ✅ test NEPROŠLO (exit 1), jak má | `Package … with result: Success` – test rozliší povolenou zálohu |
| pozitivní kontrola D2D (`allowBackup="true"`, bez pravidel) → NEPROŠLO | emulátory API 31 a 37 | 15. 12. 2026 | ⚠ neprůkazné (exit 2) | záloha `Success` (na rozdíl od našeho buildu, kde transport balíček odmítl), ale `bmgr restore` → `restoreStarting: 1 packages`, `restoreFinished: -1000` → obnova D2D na emulátoru nefunguje; krok obnovy D2D tedy na emulátoru ověřit nelze |
| parser XML, `cross-platform-transfer` | emulátor API 37 | 15. 12. 2026 | ✅ bez chyby | logcat (`BackupManagerService` a další tagy záloh) bez chyby parsování pravidel; záloha odmítnuta podle `allowBackup=false` |
| parser XML, sekce ignorována | emulátor API 31 | 15. 12. 2026 | ✅ bez chyby | logcat bez chyby parsování pravidel (`data_extraction`, `XmlPullParser`); záloha odmítnuta podle `allowBackup=false` |
| opakování po merge 7d2 | | | | |

### 8c. Poznámky z implementace PR 7c

- **`teamId` v `cross-platform-transfer`:** návrh (`32` kap. 6.1) uvádí `0000000000`. AAPT2 čistě číselný řetězec přeloží na celé číslo (`teamId=0` v APK, původní text se ztratí – ověřeno `aapt2 dump xmltree`), takže by pravidlo M7 nemohlo ověřit hodnotu a parser Androidu by dostal `0`. Zástupná hodnota je proto `ZZZZZZZZZZ` (10 znaků `[A-Z0-9]`, dokud se nedoplní skutečné Team ID ve fázi „iOS release“).
- Release APK má i bez zmenšování zkrácené názvy zdrojů (`res/4j.xml`); skript soubor hledá přes `aapt2 dump resources`.
- Odebrání komponent WorkManageru (`tools:node="remove"`) je v `shared/src/androidMain/AndroidManifest.xml` už teď; slučovač manifestu u chybějících cílů jen varuje („tagged … to remove other declarations but no other declaration present“), chyba ani nález Android lintu nevzniká.

## 9. Trezor zařízení a hodiny na Androidu (PR 7a `feat/core-trezor`, 15./16. 12. 2026)

Návrh `32` kap. 3, 4, 11.1. Podmínka merge 7a: `ZarizeniTrezorKontrakt` (skutečný `AndroidZarizeniTrezor`) na Motorole i na emulátoru API 31. Spouštěno `ANDROID_SERIAL=<zařízení> tools/claude/gradle.sh :core:connectedAndroidDeviceTest` (instaluje a odinstaluje jen testovací balíček `cz.ok3nko.pokladna.core.test`).

| Zařízení | Stav kódu | `:core:connectedAndroidDeviceTest` | Trezor a hodiny |
|---|---|---|---|
| Emulátor `Pokladna_API_31` (Android 12) | po opravě `readNBytes` | 1228, 0 selhání | kontrakt 11, doplňky 13, `SystemoveHodinyAndroidTest` 5 |
| Motorola moto g06 power (Android 15, API 35) | po opravách review, klíč AES | 1265, 0 selhání | kontrakt 13, doplňky 25 |
| Motorola moto g06 power | **konečný (klíč značky HMAC)**, 16. 12. | **1267, 0 selhání** | kontrakt 13, doplňky 25 (vadné soubory, symlink, souběh 8 × 50, aliasy, `odlozVadnyStav`, `Error` z KeyStore), `SystemoveHodinyAndroidTest` 5, `SystemoveHodinyTest` 3; klíč značky `KeyInfo.securityLevel = 1` (TEE) |
| Emulátor `Pokladna_API_31` | **konečný (klíč značky HMAC)**, 16. 12. | 1267, 1 selhání mimo 7a | kontrakt 13, doplňky 25, hodiny – vše prošlo |
| Emulátor `Pokladna_API_31` | **konečný po rebase na `main` 7a7f83b**, 16. 12. | **1472, 0 selhání** | vše prošlo |

- **API 31 odhalil chybu:** `InputStream.readNBytes(int)` je na Androidu až od API 33 → na Androidu 12 byl každý existující soubor trezoru nečitelný (`NoSuchMethodError`); opraveno (`ctiNejvys`). Testy na API 31 jsou proto pro každou změnu `androidMain` nutné.
- **Existující chyba mimo 7a:** `StavFrontyTest.opakovana8D3` (fronta, PR 6) na API 31 v plné sadě selhává (`pokusu` 6 místo 5); **selhává stejně i nad čistým `main` 7a7f83b**, samostatně projde (12/12). Na API 31 se plná sada od PR 6 nepouštěla (`30`). K opravě samostatně.
- `SystemoveHodiny`: `ted()` = `epochSecondsNow()`, `monotonicMs()` = `elapsedRealtime()`; `monotonicVcetneSpanku` zůstává `false` do pilotu (Q5 B).

**Test spánku `SpanekHodinTest` (Motorola, jen pro záznam – příznak se nemění, Q5 B):**

| Fáze | Čas | Hodnoty |
|---|---|---|
| 1 | 15. 12. 2026 22:43:00 | `spanek_zacatek=1797370980060,88936221,10579877,1` (automatický čas zapnutý) |
| – | 22:48 → 16. 12. 8:05 | telefon odpojen z USB, zamčený, bez nabíjení a bez používání |
| 2 | 16. 12. 2026 8:04:26 | **PROŠLO**: Δwall = 33 686 562 ms (9 h 21 min), Δelapsed = 33 686 562 ms, Δuptime = 1 891 708 ms, spánek ≈ 31 794 854 ms (8 h 50 min), **Δelapsed − Δwall = 0 ms** (kritérium ≤ 1 s) |

Závěr: na Motorole `elapsedRealtime` počítá hluboký spánek přesně. Podklad pro zapnutí `SPANEK_OVEREN_ANDROID` po pilotu (`32` kap. 4.1, `12`); emulátor spánek nesimuluje.

## 10. První ostrý test v PRODUKCI (Motorola, 19. 12. 2026)

Podepsaný release `v0.1.0` (sideload) proti produkci FS: test spojení, prodej 1 Kč Hotově a jeho storno – **prošlo**, obě tržby potvrzené na první zaslání. Postup, výsledky a otevřené body: `39` kap. 8. S6: import produkčního `.p12` bez varování (OID nepřímo, `02` kap. 2.2); otisky SubCA a rootu samostatně nezapsané.

## 11. S5 – tisk na referenční tiskárně Cashino PTP-II (23. 12. 2026)

Motorola, autor, postup `47` kap. 12.1. **Build před opravou #159**, takže chyby níže popisují tehdejší stav. Parametry tiskárny jsou v `10`.

| Krok | Výsledek |
|---|---|
| 0 (PT3: originál, průběh, KOPIE, PDF → tisk = KOPIE, odchod během tisku) | ✅ |
| 1 nRF Connect | ✅ duální (Classic i LE), BLE adresa shodná s klasickou; služba a charakteristika v `10` |
| 2 SPP | ✅ spárovaná tiskárna bez dotazu B1; zkušební stránka čitelná, čeština, měřítko, šachovnice i diagonála v pořádku; ≈ 4,5 s od ťuknutí po dotištění včetně spojení |
| 3 BLE | ☐ **čeká** (PT2b #160) |
| 4 zálohy a režimy (SPP) | `GS v 0` rastr v pořádku, jednou useknutý konec (níže; oprava #159 na tiskárně neověřena); `ESC * 24` i `8` při výchozím přenosu rozsypané, s pomalým (20 B / 25 ms) ✅; rychlý tisk bez diakritiky ✅ (≈ 1,5 s); „Zrušit“ uprostřed ✅ a další tisk čistý |
| 5 pomalý přenos (D6) | nebylo potřeba (výchozí rastr se nerozpadl) |
| 6 přerušení účtenky, zrušení, vypnutá tiskárna nebo Bluetooth → zůstává originál | ✅ |
| 7 chyby | vypnutý Bluetooth ✅ hláška hned; vypnutá tiskárna a vypnutí uprostřed ✅, po zapnutí „Zkusit znovu“ vytiskne čistě |
| 8 prodej během tisku | ručně neověřeno (tisk ≈ 5 s, souběh nevznikne); kryto testy `TiskovaSluzba` |
| 9 zkušební režim | ☐ **čeká**: přepínač do zkoušky je jen v release, ověřit na kandidátu 0.3.0 |
| 10 systémový tisk | ☐ **čeká** (PT4 #158) |

**Nálezy a opravy (#159, `47` kap. 13.4; na tiskárně zatím neopakováno):**

- useknutý konec zkušební stránky u výchozího profilu a tiskárna uvízlá uprostřed `GS v 0` (pravděpodobně zavření spojení dřív, než data odešla) → potvrzení konce `DLE EOT 1` a výplň před každou úlohou SPP;
- „Zrychlit tisk“ zúžil mezery (jednotka `ESC J`, `10`) → otázka na značky;
- `ESC *` potřebuje pomalý přenos → při přepnutí se u SPP nastaví sám;
- v prvním tisku slabší tah („ďábelskć“ místo „ďábelské“) a jedna bílá čára přes řádek; v dalším se neopakovaly, sledovat;
- po zapnutí Bluetooth ze systémového dotazu zůstala chyba „Bluetooth je vypnutý“ → chyba po zapnutí pomine.

**Čeká:**

- krok 3 BLE;
- opakování SPP po #159;
- krok 9 zkušební režim v release;
- krok 10 systémový tisk;
- vzhled účtenky (`51`: velikosti písma, vlastní text, logo).

Na iPhonu ve fázi „iOS release“.

## 12. Soubory a obnova na iOS simulátoru (iOS-B, B1b #176, 25. 12. 2026)

Simulátor iPhone 17 (iOS 27.2), ladicí sestavení s ad-hoc podpisem (`docs/53` 11.2: bez podpisu Keychain vrací `-34018`), PLAYGROUND, provedl autor podle `docs/53` 11.2.

- **`.p12`:**
  - špatné heslo vrátí správnou hlášku, správné heslo certifikát načte;
  - zrušení výběru neověřeno;
  - při dalším importu (po obnově zálohy z Androidu) aplikace spadla v pickeru FileKitu: druhé obnovení continuation (`alreadyResumedError`). Řeší `fix/ios-vyber-souboru` (vlastní výběr souboru na iOS).
- **Export CSV** do „Na mém iPhonu“: OK. „Nahradit“, zrušení a sdílení zatím neověřeno.
- **Záloha** do „Na mém iPhonu“: OK. Po smazání a nové instalaci aplikace obnova z vlastní zálohy proběhla a data sedí.
  - Potom aplikace hlásí „Klíč certifikátu v tomto telefonu chybí“.
  - To je očekávané: obnova mění instalaci a na iOS se klíč uzná jen se shodnou instalací (K2 A, `docs/53` kap. 5).
- **Obnova zálohy z emulátoru Androidu** (PG 0.3.0, 9 tržeb): OK, data sedí, bez hlášky „novější verze“ (`kodVerze`).

### 12a. Vlastní výběr souboru na iOS (`fix/ios-vyber-souboru`, 25. 12. 2026)

Stejný simulátor, build `4585673c`, provedl autor podle `docs/53` 11.2 bod 8. Vše OK:

- **`.p12`:** výběr, heslo, načtení a výměna certifikátu.
- **Záloha:** „Uložit“ (zkontrolováno); „Zrušit“ těsně před uložením → „Neuloženo“ a výběr jde hned znovu otevřít.
- **Neúplný export** s „Nahradit“ existujícího souboru.
- **Scénář původního pádu:** čistá instalace → obnova zálohy z Androidu → hned import `.p12`: bez pádu, certifikát načten.

Automaticky (XCUITest mimo repo, dočasný simulátor iOS 27.2) prošel i dvojklik na soubor a na tlačítko, zavření gestem dolů a nové otevření a „Zpět“ během načítání pickeru. Log potvrdil, že při dvojkliku na soubor iOS volá `didPick` dvakrát.

Neověřeno: druhý import `.p12` hned po prvním, sdílení exportu, fyzický iPhone.

## 13. iPhone autora: kontrakt trezoru a ruční ověření (26. 12. 2026)

**Zařízení:** iPhone 16 Pro, iOS 27.3. Placený tým (Individual) se stejným Team ID jako dřívější Personal Team: Keychain zůstal zachovaný a certifikát po přeinstalaci zůstal v telefonu. Mazání aplikací Personal Team (`54` Q8) proto nebylo potřeba.

**Kontrakt trezoru C0** (`tools/ios/kontrakt-zarizeni.sh`, `54` kap. 3), `main` 0cc3f6d8:

- běh 1: 72/72 (6 tříd), restart telefonu, běh 2: 1/1, pak úklid a odinstalace OK;
- `54` F7 (proces bez `UIApplicationMain` doběhne): OK.
- → **B-iOS-1 splněno.**

**Ruční ověření** (ladicí aplikace Debug z `main`, placený tým, PLAYGROUND; kódy kroků z ručního postupu podle `52` kap. 12; B7 a D1–D3 znovu s buildem s opravou #200). Přesné commity buildů a záznam z logu (verze HTTP, `podpis=Overen`) tu nejsou zapsané:

| Část | Výsledek | Brána `54` kap. 8.1 |
|---|---|---|
| A1–A10 | OK: PG ověřovací mód `OverenoOk` a ostrý mód `Prijato` (S4, skutečné TLS z iPhonu; S9 podle postupu: PG h2 nevyjednává), golden test SHODA (S3), certifikát a uložený klíč (S2), Keychain přežije ukončení aplikace. Log: „Ochrana souborů DB: v pořádku“ (3 soubory), záloha vyloučena, registrace BGTask nebyla odmítnuta | B-iOS-2 (část z iPhonu: S2–S4, S9), B-iOS-4 částečně (bez záznamu `Overen` z logu) |
| B1–B6 | OK: záloha iCloud na telefonu vypnutá, v iCloud u Pokladny nic; O aplikaci (zdrojový kód, zásady, nahlášení chyby, dotaz k osobním údajům, licence knihoven) | – |
| B7 | chyba: falešné upozornění na omezené pozadí. Opraveno v #200 a ověřeno na iPhonu spolu s D1–D3 | – |
| C1, C2 | OK: po návratu do aplikace tržba odejde; dvě offline tržby a třetí po obnovení sítě, všechny `Prijato` (R27) | B-iOS-7 (přijaté riziko) |
| D1–D3 | OK (po #200): omezené pozadí a úsporný režim zobrazí a skryjí pruh | B-iOS-7 |
| D5–D8 | OK: přepínač „Nezhasínat displej“ drží displej s čekající tržbou, po odeslání a mimo aplikaci platí systémový zámek | B-iOS-7 |
| F7 (krok postupu) | OK: Sdílet PDF účtenky | – |

**Převod kódů kroků** (ruční postup s písmeny vznikl mimo repo, údaje o zařízení se do repa nedávají) na `52` kap. 12: A ↔ 1–4 · B ↔ 4 (záloha iCloud) a O aplikaci (`53` kap. 7) · C ↔ 5 · D ↔ 15, 16 · E ↔ výběr `.p12` z iCloud Drive (`53` 11.3) · F ↔ export, záloha, sdílení (`53` 11.3) · G ↔ tisk BLE (`53` 6) · H ↔ 6 · I ↔ 7, 8, 11 · J ↔ 2 [B8], 12, 13, 17 · K ↔ 9 · N ↔ skutečná úloha na pozadí přes noc · L ↔ S10 (R-8).

- **Záloha do iCloud Drive a Nextcloudu selhávala.** Opraveno v #202 (`fix/ios-export-cloud`); uložení do Nextcloudu a obnova na Androidu ověřeny 27.–28. 12. 2026, viz „Doplnění 27.–28. 12. 2026“ níže.
- **Vynechané části** (rozhodnutí autora 26. 12. 2026, duplicitní nebo neblokující): E, G, H, I, J, K, N, L a z části F vše kromě kroku F7. Neověřené proto zůstávají S8 a skutečné BGTask (I, K, N), pád a hodiny (J, B-iOS-13), S10 s proxy (L, B-iOS-3 odloženo spolu s Android R-8).
- **`fullfsync`** se neměřil (část J vynechána): autor 26. 12. 2026 rozhodl zapnout bez měření (`52` Q21 B, `16` O4) → B-iOS-8 splněno v kódu (`fix/ios-fullfsync`). Potvrzeno na iPhonu 28. 12. 2026, viz „Doplnění 27.–28. 12. 2026“ níže. `F_FULLFSYNC` adresáře (kap. 6) pragma nepokrývá.

### Doplnění 27.–28. 12. 2026

- **B-iOS-10 (zúžená brána) splněna.** Záloha z iPhonu (ladicí build Debug z větve `fix/ios-export-cloud`, PLAYGROUND) uložená do Nextcloudu a obnovená na emulátoru Android API 37 s `main` 992d9fe4: náhled správný, „Obnoveno“, 12 tržeb „Přijato (test)“, čeká 0. Klíč certifikátu chybí, což je očekávané (K2 A: klíč se do zálohy nedává a na jiném zařízení se certifikát načte znovu).
- **B-iOS-8 potvrzena na iPhonu.** `main` 2aac0819 dne 28. 12. 2026: otevření DB v PLAYGROUND bez upozornění (bez `NeshodaPragmat`), ochrana souborů v pořádku, prodej `Prijato` za 317 ms.
