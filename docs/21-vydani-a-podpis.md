# 21 – Verzování, podpis a vydání

Návrh schválen 12. 12. 2026 (O1–O9). Rozhodnutí projektu: `13` #1 (vlastní keystore, Play App Signing s existujícím klíčem, zálohy) a #14 (SemVer, `versionCode`, tag `vX.Y.Z`). Tento dokument je provozní postup; příkazy obecně v `11`.

## 1 Verze

Jediný zdroj pravdy je `version.properties` v kořeni repa: **jeden řádek** `MARKETING_VERSION=X.Y.Z`, LF (`.gitattributes`: `version.properties text eol=lf`), **bez komentářů**. Soubor je zároveň platný `.xcconfig`, proto ho načítá Gradle i Xcode (`#include` v `iosApp/Configuration/Config.xcconfig`).

| Pravidlo | Detail |
|---|---|
| Formát | `X.Y.Z`, SemVer 0.x do pilotu; bez přípon (`-beta` apod.: iOS je neumí, `versionCode` by je nerozlišil) |
| Rozsah | `MINOR` a `PATCH` ≤ 99, bez úvodních nul (`01.0.0`, `0.100.0`, `0.1` jsou chyba) |
| `versionCode` | `MAJOR*10000 + MINOR*100 + PATCH`, musí být ≥ 1 (`0.0.0` je chyba); jen rostoucí |
| Start | `0.1.0`; `1.0.0` = start pilotu |
| Tag | `vX.Y.Z` na commitu s touto verzí = release |
| iOS | `CFBundleShortVersionString` i `CFBundleVersion` = `MARKETING_VERSION`; **každý další upload do TestFlight = nový PATCH** |
| Android | `versionName`/`versionCode` z kořenového Gradle (`rootProject.extra`) |

- Validace (regex celého souboru, jinak `GradleException`) běží při každé konfiguraci Gradlu, tedy i při Xcode buildu (`embedAndSignAppleFrameworkForXcode`).
- **Nikdy nevyplňovat pole Version/Build v Xcode** (Target → General): zapíše `MARKETING_VERSION`/`CURRENT_PROJECT_VERSION` do `project.pbxproj` a ten přebije xcconfig.
- Při Xcode Organizer → Distribute App **vypnout „Manage Version and Build Number“** (v ExportOptions `manageAppVersionAndBuildNumber=false`), jinak Xcode verzi přepíše.
- Známé omezení: čtení verze přes `rootProject.extra` z podprojektů je v rozporu s budoucím Gradle Isolated Projects; při jeho zapnutí přepracovat (např. na convention plugin).

### check-version.sh

```bash
tools/release/check-version.sh            # jen version.properties a project.pbxproj
tools/release/check-version.sh \
  --android androidApp/build/outputs/apk/debug/output-metadata.json \
  --android androidApp/build/outputs/apk/release/output-metadata.json
tools/release/check-version.sh --ios build/xcode-dd/Build/Products/Debug-iphonesimulator/Pokladna.app
```

- Vždy: tvar `version.properties` (stejná pravidla jako Gradle) a že `project.pbxproj` neobsahuje `MARKETING_VERSION` ani `CURRENT_PROJECT_VERSION`.
- `--android <output-metadata.json>`: `versionCode`/`versionName` z `build/outputs/apk/<varianta>/output-metadata.json`; release přesně, debug porovná prefix `X.Y.Z` (budoucí `versionNameSuffix`).
- `--ios <.app>`: `plutil -extract` `CFBundleShortVersionString` a `CFBundleVersion` z `Info.plist` v `.app`. CI cestu k `.app` zjistí z `xcodebuild … -showBuildSettings -json` se stejnými argumenty jako Xcode build (target `iosApp`: `BUILT_PRODUCTS_DIR` + `FULL_PRODUCT_NAME`); lokálně stačí build s `-derivedDataPath build/xcode-dd` (příkaz v `11`, složka ve worktree, `15` Úklid) a cesta `build/xcode-dd/Build/Products/Debug-iphonesimulator/Pokladna.app`.
- Negativní případy ověřeny ručně jednou (`0.1`, `0.100.0`, `01.0.0`, `0.0.0`, CRLF, `-beta`) – chyba shodí konfiguraci Gradlu i skript.

### Postup zvýšení verze

1. V samostatném PR změnit jediný řádek v `version.properties`.
2. Po sloučení `main` zkontrolovat `check-version.sh`.
3. Označit commit tagem `vX.Y.Z` (zakládá autor), teprve pak release build (kap. 3).

## 2 Keystore (jednorázově)

```bash
mkdir -p ~/.pokladna-signing && chmod 700 ~/.pokladna-signing
keytool -genkeypair -storetype PKCS12 -keyalg RSA -keysize 4096 -validity 10000 \
  -alias pokladna -dname "CN=ok3nko.cz" -keystore ~/.pokladna-signing/pokladna-release.p12
chmod 600 ~/.pokladna-signing/pokladna-release.p12
```

- `keytool` z JDK ≥ 17. Hesla zadávat **interaktivně** (nikdy `-storepass`/`-keypass` na příkazové řádce – končí v historii a v seznamu procesů). Heslo ≥ 20 náhodných znaků ze správce hesel, **jen tisknutelné ASCII znaky** (bez diakritiky a emoji – `security … -w` by jinak vrátil heslo hexadecimálně a podpis selže); PKCS12 má heslo klíče shodné s úložištěm.
- Platnost 10000 dní (~2054, tj. po 22. 10. 2033, kdy Google Play vyžaduje platnost klíčů).
- Umístění `~/.pokladna-signing/` (adresář 700, soubor 600), **mimo git repo a worktrees, mimo iCloud/Dropbox/CloudStorage**, přípona `.p12` (nebo `.jks`).
- Zálohy (`13` #1): heslo i keystore ve správci hesel + **≥ 2 offline kopie** (např. šifrované USB na dvou místech), šifrovaný Time Machine. Ztráta = konec aktualizací mimo Play (kap. 8).
- Otisk certifikátu (SHA-256) zveřejnit ve druhém kanálu: `tools/release/cert-sha256.txt`, README a ok3nko.cz. **Otisk doplní autor po vytvoření klíče**; zde ani v repu žádná reálná hodnota před tím není.

```bash
keytool -list -v -keystore ~/.pokladna-signing/pokladna-release.p12 -alias pokladna | grep 'SHA256:'
```

## 3 Lokální release build

Release se sestavuje **jen lokálně** na autorově Macu, skriptem `tools/release/build-release.sh`. Skript spouští **pouze autor ve vlastním terminálu**, nikdy Claude Code ani `tools/claude/gradle.sh`. Nikdy `gradlew --stop` ani `pkill java` (zastavuje sdílené daemony ostatních sessions; stačí `--no-daemon`).

### Proměnné

| Proměnná (env) | Alternativa v `local.properties` | Význam |
|---|---|---|
| `POKLADNA_KEYSTORE_FILE` | `pokladna.signing.storeFile` | absolutní cesta ke keystore |
| `POKLADNA_KEY_ALIAS` | `pokladna.signing.keyAlias` | alias klíče (`pokladna`) |
| `POKLADNA_KEYSTORE_PASSWORD` | – | heslo úložiště, **jen env** |
| `POKLADNA_KEY_PASSWORD` | – | heslo klíče, volitelné (PKCS12 = shodné s úložištěm), **jen env** |

Env má přednost před `local.properties`. **Hesla nikdy do `local.properties`** (agenti ho čtou; klíč obsahující `password`/`passwd` nebo končící na `pw` shodí konfiguraci), **nikdy přes `-P`**, `android.injected.signing.*` ani `-storepass`; v shellu je neexportovat – předává je skript z Keychain jen do prostředí jednoho příkazu. Gradle hesla z prostředí čte **jen u release úloh** (název obsahuje `release`, nebo holé `assemble`/`bundle`/`build`); u ostatních (`assembleDebug`, `signingReport` …) je ignoruje a při nastaveném env vypíše varování – do položky configuration cache se tak nedostanou.

### Keychain (jednorázově)

```bash
security add-generic-password -s pokladna-keystore -a "$USER" -T "" -w     # heslo se zadá interaktivně
security add-generic-password -s pokladna-key -a "$USER" -T "" -w          # volitelně, jen pokud se liší
```

`-T ""` = žádná aplikace není předem důvěryhodná, **každý přístup vyvolá dialog**. V dialogu nikdy „Always Allow“. Účet je `$USER` (jiný lze nastavit proměnnou `POKLADNA_KEYCHAIN_ACCOUNT`). Heslo jen z tisknutelných ASCII znaků (viz kap. 2).

### Co skript dělá

1. Vyžaduje interaktivní terminál (odmítne i běh z Claude Code, `CLAUDECODE`); najde-li běžící proces s „claude“ v příkazu, vypíše ho a chce potvrzení „ano“.
2. Odmítne init skripty Gradlu (`$GRADLE_USER_HOME/init.d/*`, `init.gradle(.kts)`) a `javaagent`/`agentlib`/`-Xbootclasspath` v `$GRADLE_USER_HOME/gradle.properties` (výchozí `~/.gradle`).
3. Ověří čistý pracovní strom, `HEAD` = tag `v$MARKETING_VERSION`, že `HEAD` je v `origin/main` (čerstvý `git fetch`; bez sítě se nevydává) a že verze je vyšší než poslední tag `v*` (monotónnost). Odmítne výstup téže verze z dřívějšího běhu v `build/release/`. Ověří `tools/release/cert-sha256.txt`, keystore, `apksigner`, `keytool`, `jarsigner` a nástroje kontrol artefaktu: `aapt2`, `apkanalyzer` (Android SDK Command-line Tools), `python3`, `bundletool` a ladicí keystore `~/.android/debug.keystore` (kap. 8 bod 4). Chybějící nástroj skript odmítne ještě před buildem.
4. Načte hesla z Keychain a předá je jen do prostředí jednoho příkazu Gradlu (bez `JAVA_TOOL_OPTIONS`, `_JAVA_OPTIONS`, `GRADLE_OPTS`, `JAVA_OPTS`).
5. Spustí `bundleRelease` + `assembleRelease` s `--no-daemon --no-configuration-cache --no-build-cache -Pkotlin.compiler.execution.strategy=in-process` (bez Kotlin daemonu; bez `set -x`, `--debug`, `--scan`).
6. **Vždy, i když Gradle selhal**, prohledá na heslo `build/`, `.gradle/`, `androidApp/build/`, `$GRADLE_USER_HOME/caches/build-cache-1` a `$GRADLE_USER_HOME/daemon`; nález nebo chyba grepu (např. nečitelný soubor) = chyba. `$TMPDIR` se neprohledává.
7. Ověří podpis a otisk **APK** (`apksigner verify --print-certs`) i **AAB** (`keytool -printcert -jarfile` + `jarsigner -verify -strict`; exit 4 = neověřený řetězec u samopodepsaného klíče je přípustný) proti `tools/release/cert-sha256.txt`; chyba při neshodě, nepodepsaném výstupu, debug certifikátu nebo chybějícím otisku. Předtím ověří shodu verze v `output-metadata.json` (`check-version.sh --android`). Pak spustí kontroly artefaktu jako CI (kap. 8 bod 7): `check-apk-prostredi.sh --release`, `check-apk-vyvoj.sh` a `kontrola-manifestu.sh --release <APK> --aab <AAB>`. Nakonec ověří, že se během buildu nezměnil `HEAD` ani pracovní strom. Selhání = výstupy se do `build/release/` nezkopírují.
8. Zkopíruje výstupy do `build/release/pokladna-X.Y.Z.aab` (Google Play) a `build/release/pokladna-X.Y.Z.apk` (GitHub Releases) a vypíše jejich SHA-256.

### Proč takto

- Hesla předaná Gradlu by skončila v (šifrované) položce configuration cache v `rootDir/.gradle`, přičemž šifrovací klíč leží v `~/.gradle` – pro agenty se stejnými právy čitelné. Proto `--no-configuration-cache`; Gradle navíc čte hesla jen u release úloh a při načtených heslech je `checkReleaseSigning` `notCompatibleWithConfigurationCache` (položka CC se neuloží).
- Env předané běžícímu daemonu jinými procesy stejného uživatele je viditelné; jednorázový `--no-daemon` + Kotlin in-process to omezuje.
- **Claude Code má čtení klíče a hesel zakázané pravidly (hrubé síto):** `.claude/settings.json` má `deny` na čtení `~/.pokladna-signing/**`, `*.p8`, `.gradle/configuration-cache/**`, klíče CC v `~/.gradle/caches/*/cc-keystore/**` a `~/Library/Keychains/**`, na zmínky těchto cest v Bashi, čtení Keychain (`find-generic-password` aj.), `keytool`, `build-release.sh` a nástroje na výrobu TTY (`script`, `expect`, `unbuffer`) – podrobně `14`, kap. 1. Pravidla nejsou bezpečnostní hranice (obejde je skript nebo jiný zápis). Hranicí je dialog Keychain (`-T ""`, nikdy „Always Allow“), review Gradle kódu v tagu a release bez běžící session (ani procesů na pozadí z worktrees: `ps -axo pid,command | grep -F .claude/worktrees`); kontrola TTY a `CLAUDECODE` ve skriptu jen brání omylu (obejde je `script`/`env -u`).

### Chování (`checkReleaseSigning`, před `preReleaseBuild`)

| Stav | Výsledek |
|---|---|
| cesta + alias + heslo úložiště | podepsaný release |
| žádné údaje | **nepodepsaný** release + varování (tak běží i CI, kap. 7) |
| cesta + alias bez hesel (např. v `local.properties`) | **nepodepsaný** release + varování „hesla chybí – podepsaný release jen přes `tools/release/build-release.sh`“ |
| heslo bez cesty nebo aliasu; cesta bez aliasu nebo naopak; `POKLADNA_KEY_PASSWORD` bez `POKLADNA_KEYSTORE_PASSWORD` | chyba |
| neplatná cesta (ověřuje se, kdykoli je zadaná): neabsolutní (`~/` se rozvine), neexistuje, přípona jiná než `.p12`/`.jks`, uvnitř repa (kterýkoli předek obsahuje `.git`, i worktree), v cloudové složce (Mobile Documents, CloudStorage, Dropbox) | chyba |
| keystore v `~/Documents` nebo `~/Desktop` (iCloud „Plocha a Dokumenty“); práva ≠ 600/700 | varování |
| heslo v env u úlohy, která nesestavuje release (`assembleDebug` …) | heslo se nepoužije, varování |

Podpis: AGP v2 + v3 (minSdk 31, v1 vypnuto); schémata nenastavovat, jen ověřit.

### R8 (minifikace) vypnuté

Rozhodnutí autora 25. 12. 2026: release se sestavuje **bez R8** (`isMinifyEnabled = false` v `androidApp/build.gradle.kts`, žádná pravidla ProGuard). Kód je veřejný, takže minifikace bezpečnosti nepřidá nic. Zapnutí by naopak neslo riziko regresí (Ktor, SQLDelight, Compose resources, šablony c14n) a vyžadovalo keep pravidla a plný test na zařízení. Release APK proto nese i kód a data, které v ostrém provozu nepoužívá (např. veřejné vzorové zprávy a certifikáty playgroundu v `FsVzory`, `DebugProbesKt.bin`). Znovu otevřít jen s doloženým důvodem, např. kvůli velikosti APK nebo požadavku obchodu.

## 4 Google Play

- Play App Signing; při registraci aplikace **„Use existing app signing key“ → „Export and upload a key from Java keystore“** (`13` #1).
- Nástroj PEPK stáhnout **jen z Play Console** (nikdy z jiného zdroje); hesla zadávat interaktivně. Výstup vždy explicitně `--output="$HOME/.pokladna-signing/pepk-app-signing.zip"` (výchozí `output.zip` v aktuálním adresáři `.gitignore` nehlídá) a **po nahrání smazat**.
- Rozhodnutí U1: **upload klíč = app signing key** (jeden keystore). Později lze upload klíč v Play resetovat a oddělit (viz kap. 7, U2).
- **Údaje v obchodě:** jméno vývojáře **OK3NKO**, stejné jako v zásadách soukromí (`PRIVACY.md`, `web/soukromi.html`); e-mail vývojáře **`pokladna@ok3nko.cz`**. Adresa je veřejná a v zásadách slouží jen pro osobní údaje, chyby a dotazy přijímá GitHub. Při změně jména nebo adresy opravit obchod, zásady i aplikaci.
- Účet Google Play Console: passkey/2FA. Google drží kopii app signing key.
- Nahrává se AAB z `build-release.sh`.

## 5 GitHub Releases

- APK podepsané **stejným klíčem** jako v Play (shodný podpis = aktualizace přes obě cesty).
- V popisu Release: SHA-256 otisk certifikátu a SHA-256 souborů (výstup skriptu). Otisk certifikátu je i v README a na ok3nko.cz.
- Uživatel ověří:

```bash
apksigner verify --print-certs pokladna-X.Y.Z.apk      # SHA-256 digest musí odpovídat zveřejněnému otisku
shasum -a 256 pokladna-X.Y.Z.apk
```

## 6 iOS

- Automatic signing, `TEAM_ID` v `iosApp/Configuration/Config.xcconfig` (žádný tým v pbxproj). `TEAM_ID` je jen tým podpisu, do bundle ID se nepřidává.
- Bundle ID (`13` #3, #4): **Release `cz.ok3nko.pokladna`** (Archive používá Release), **Debug `cz.ok3nko.pokladna.debug`** (playground; vlastní kontejner, DB i Keychain). Nastavuje se jen v `Config.xcconfig` (`BUNDLE_ID`, `BUNDLE_ID_SUFFIX[config=Debug]`); pole Bundle Identifier v Xcode neměnit – zapsalo by se do `project.pbxproj`. Hlídá `tools/release/check-bundle-id.sh` (v CI): obě ID pro `iphoneos` i `iphonesimulator`, právě konfigurace Debug a Release (přípona i typ Kotlin binárky – playground/produkce – se řídí názvem konfigurace), bez `KOTLIN_FRAMEWORK_BUILD_TYPE` a bez týmu v pbxproj.
- Před Archive spustit `tools/release/check-bundle-id.sh`; po Archive ověřit ID archivu: `/usr/libexec/PlistBuddy -c "Print :ApplicationProperties:CFBundleIdentifier" <archiv>.xcarchive/Info.plist` = `cz.ok3nko.pokladna`.
- Budoucí entitlements (Keychain Sharing, App Groups) **nikdy s napevno zapsaným ID**: jen z `$(PRODUCT_BUNDLE_IDENTIFIER)` (nebo oddělené podle konfigurace) a `kSecAttrAccessGroup` v kódu nenastavovat napevno – jinak by se Debug znovu propojil s produkčním Keychain a daty.
- Product → Archive → Distribute App → TestFlight / App Store Connect; „Manage Version and Build Number“ vypnout (kap. 1). Verze bere z `version.properties`.
- **Pojistka prostředí (`27`, `54` kap. 4):** Release spuštěný z Xcode (Run se schématem Release) skončí na chybové obrazovce (P11 na iPhonu, P9 na simulátoru); ostrý provoz běží jen z TestFlightu nebo App Storu. Přijaté zbytkové riziko vlastního buildu s identitou autora: `54` kap. 4.5. TestFlight/App Store build ověřit ručně: otevře **Domů**, ne chybovou obrazovku pojistky.
- Pouze ruční postup na Macu autora; v CI nic (žádné Apple secrets).

## 7 CI

| Varianta | Stav | Obsah |
|---|---|---|
| **B** | **platí** | job `jvm-android`: `./gradlew :androidApp:assembleRelease` bez secrets (lintVital, release zdroje; bez R8, kap. 3) + `check-version.sh`; výstup je nepodepsaný a **NEnahrává se jako artefakt** |
| **C** | později (issue před pilotem) | podepsaný release při tagu `v*`, jen AAB |

Pravidla pro C (bezpečnostní nálezy; dodržet při zavedení):
- trigger jen `push` na tagy `v*`; **nikdy** `pull_request_target`, `workflow_run`; `permissions: {}` na úrovni workflow;
- build+sign job: `contents: read` + **Environment `release`** se schvalovatelem (secrets jen tam); publish job: `contents: write`, **bez secrets**;
- tag ruleset (tagy `v*` zakládá jen admin), kontrola `ref_name == v$MARKETING_VERSION`, merge-base kontrola (tagovaný commit je na `main`);
- `setup-gradle` s `cache-disabled`; keystore dekódovat do `RUNNER_TEMP` a smazat v kroku `always()`; všechny akce připnuté na SHA;
- CI dělá **jen AAB**; APK pro GitHub: universal APK z Play (U3) nebo lokálně.
- **Před zavedením C (U2):** oddělený upload klíč (v CI jen ten) + reset upload klíče v Play; app signing key zůstane jen u autora/Googlu. Dlouhodobě **U3:** APK pro GitHub = universal APK stažené z Play, app signing key offline.

## 8 Checklist vydání

1. `main` zelený; změnit `version.properties` (PR), sloučit; `check-version.sh` OK.
2. Aktualizovat `docs/12` (odškrtnout, datum, commit); v lokálním `main` čistý strom. Změnily-li se závislosti, porovnat `shared/src/commonMain/composeResources/files/licence-knihoven.md` s `./gradlew :androidApp:dependencies --configuration releaseRuntimeClasspath` (test hlídá jen přímé závislosti a jejich skupiny). Změnila-li se verze Compose MP (a tím skiko), zopakovat ověření knihoven, které jsou jen v iOS binárce, a jejich licencí v `licence-ios.txt` (`53` kap. 7). **Kotvy podpisu FS** (`37` kap. 6.6): vestavěné kotvy odpovídají aktuální verzi dokumentu PG-CZ/PR-CZ kap. 3.3 (číslo verze dokumentu zapsat do popisu release) a platí ještě ≥ 12 měsíců. Zveřejnila-li FS novou mezilehlou CA, přidat ji jako další kotvu a vydat dřív, než jí FS začne podepisovat. Jinak v PRODUKCI žádná tržba nedostane v aplikaci potvrzení (tržby čekají a opakují se, FS je eviduje) a obsluha uvidí výzvu k aktualizaci (`49` kap. 13).
3. Vytvořit tag `vX.Y.Z` (lokálně); push tagu dělá autor.
4. **Během release buildu neběží žádná session Claude Code** (ani agenti v pozadí). Do `~/.gradle/init.d` nic nepatří, `build-release.sh` to odmítne (`11`, Mezipaměť Gradle na disku). **Předpoklady skriptu:** Android SDK s `apksigner` a `aapt2` (Build-Tools) a `apkanalyzer` (Command-line Tools), JDK ≥ 17 (`keytool`, `jarsigner`, `java`), `python3`, ladicí keystore `~/.android/debug.keystore` (vznikne prvním ladicím sestavením) a **bundletool**: `BUNDLETOOL=<cesta ke spustitelnému bundletool nebo k .jar>`, nebo `bundletool` v `PATH`. Bundletool stáhnout jen z oficiálních vydání Googlu (`github.com/google/bundletool/releases`). Chybí-li některý nástroj, skript skončí chybou ještě před buildem.
5. V terminálu autora: `POKLADNA_KEYSTORE_FILE="$HOME/.pokladna-signing/pokladna-release.p12" POKLADNA_KEY_ALIAS=pokladna tools/release/build-release.sh` (nebo cesta a alias v `local.properties`); potvrdit dialogy Keychain (bez „Always Allow“). Po `BUILD SUCCESSFUL` skript bez výpisu prohledává build a cache na heslo (při cache 8,6 GB minuty) – nepřerušovat. Chyba „keystore password was incorrect“ = v Keychain je jiné heslo: položku `pokladna-keystore` smazat a založit znovu (kap. 3).
6. Zkontrolovat výstup skriptu: otisk shodný, SHA-256 souborů zapsat.
7. **Kontroly artefaktu volá `build-release.sh` sám** (kap. 3, krok 7) nad podepsaným APK i AAB, dřív než výstupy zkopíruje do `build/release/`; ve výstupu musí být „Kontroly artefaktu (ID, vývojové náhrady, manifest APK i AAB): OK“. Jde o **pojistku prostředí** (`27` kap. 4.4: `check-apk-prostredi.sh --release`, ID `cz.ok3nko.pokladna`, bez `application-debuggable`), kontrolu vývojových náhrad v dexu (`check-apk-vyvoj.sh`) a kontrolu manifestu a `res/xml` (`kontrola-manifestu.sh --release <APK> --aab <AAB>`, PR 7c). U AAB běží M1–M9 a kontrola ID nad universal APK z AAB, M10 je zdrojový grep. `bundletool build-apks` podepisuje **jen ladicím keystore** `~/.android/debug.keystore`, nikdy produkčním klíčem, a heslo nejde nikdy v argumentech příkazu. Selže-li kontrola, výstupy nepoužívat. Ručně je stačí spustit jen při hledání příčiny, stejnými příkazy nad soubory v `androidApp/build/outputs/`.
8. Google Play: nahrát `build/release/pokladna-X.Y.Z.aab` (interní test → **staged rollout**, ne rovnou 100 %). **Play App Signing s vlastním klíčem** (kap. 4, `13` #1): při registraci aplikace zvolit „Use existing app signing key“ a nahrát klíč přes PEPK; výchozí volbu Play Console (klíč vygenerovaný Googlem) nikdy nepotvrdit. Jinak by APK z Play a z GitHubu měla jiný podpis, navzájem by se neaktualizovala a otisk zveřejněný na webu by neplatil. Před rozšířením mimo interní test ověřit APK nainstalované z Play: `apksigner verify --print-certs` (APK stažené z App bundle explorer, nebo `adb shell pm path cz.ok3nko.pokladna` + `adb pull`) musí vypsat otisk z `tools/release/cert-sha256.txt`. Při neshodě nevydávat.
9. GitHub Release: `build/release/pokladna-X.Y.Z.apk` + SHA-256 + otisk certifikátu.
10. iOS: Archive → TestFlight (nový PATCH pro každý upload); **ručně ověřit TestFlight build: otevře Domů, ne chybovou obrazovku pojistky**; App Store **phased release**. Postupné vydávání je mitigace falešné blokace pojistkou (blokace = žádná evidence, `17` kap. 6).
11. **Minimální čas kódu (`core`):** aktualizovat konstantu `MIN_CAS_KODU_S`: nastavit na půlnoc (Praha) dne vzniku PR se změnou; nikdy později než sestavení release buildu – budoucí hodnota zablokuje prodej (`PRED_VERZI_APLIKACE`, nelze potvrdit; `25` kap. 4.2, 4.7). Konstanta nesmí klesnout pod hodnotu předchozí verze (z času buildu se negeneruje, kvůli reprodukovatelnosti). Změna jde přes PR před krokem 1.
12. **Žádný release s PR 5 bez PR 6:** prodej (PR 5) jen založí tržbu a první pokus o odeslání provádí fronta (PR 6); bez ní by tržba zůstala bez prvního pokusu a hrozilo porušení § 16 odst. 1 ZoET (přestupek § 24; `04` kap. 3.3; `25` kap. 0.3, `12`).
13. **Vydané schéma DB:** je-li verze schématu v tagu nová, PR s `OTISKY_VYDANE[v] := OTISKY[v]` z commitu tagu (`core/…/db/OtiskSchematuVydane.kt`, `32` kap. 5.6), review `bezpecak`. Sloučit **před pushem tagu** – jinak `tools/ci/kontrola-otisku.sh` shodí CI. **Výjimka – první tag `v*` v repu (`v0.1.0`):** nejdřív push tagu, hned potom tento PR; kontrola odmítá i neprázdné `OTISKY_VYDANE` bez jediného tagu. Mezi tím nic jiného neslučovat (CI je červené). Vydanou verzi schématu už neměnit, jen nová verze s migrací `.sqm`. **Schéma v2 (0.3.0):** poprvé migruje DB z vydané verze a zpět na starší aplikaci to nejde (`NovejsiSchemaException`). Vydat jen spolu s UI mazání (`48` kap. 14), předtím na zařízení vyzkoušet aktualizaci z v0.1.0 s daty a obnovu zálohy v1; migrace potřebuje volné místo zhruba 2× velikost DB.
14. Po vydání: smazat případné dočasné soubory (`pepk*.zip`), ověřit `git status` (nic z `~/.pokladna-signing`).

### 8.1 Kontrolní seznam vydání 0.3.0

Odškrtává autor. Postup sestavení je v bodech 1–14 výše, tady je jen to, co je u 0.3.0 navíc.

**Před sloučením release PR**

- [ ] **Den vydání v `MIN_CAS_KODU_S`** (0.3.0: 24. 12. 2026 0:00 = `1_798_066_800`, autor 24. 12. 2026). Build s datem v budoucnosti do toho dne **nic neprodá** a obsluha to nemůže potvrdit (bod 11). To platí i pro zkoušky kandidáta níže, pro každý debug build z `main` a pro testy na zařízení se skutečnými hodinami (`ZaokrouhleniHotoveAndroidTest`). Proto nastavit nejpozději den sloučení a **s datem v budoucnosti neslučovat**. Posunout hodiny telefonu dopředu není řešení, tržby by nesly nepravdivý čas. Změnit na třech místech: konstanta v `KontrolaHodin.kt` (s komentářem), `KontrolaHodinTest.konstantyOdpovidajiDatum` a tento řádek. S datem od 1. 1. 2027 je potřeba posunout i roky v `MazaniCiselnaRadaTest` (`y`).

**Kandidát na Motorole (podepsaný release, přes stávající instalaci, nikdy neodinstalovat)**

Každý prodej na kandidátovi je skutečná tržba v PRODUKCI: zadávat 1 Kč a hned stornovat.

- [ ] Před aktualizací uložit zálohu a export mimo telefon. Schéma v2 migruje data z vydané verze poprvé a zpět na starší aplikaci to nejde (bod 13).
- [ ] Aktualizace přes starší verzi s daty: obě testovací tržby jsou v Historii, pokladna prodává (`42` A1).
- [ ] R-8: proxy s uživatelskou CA, spojení se musí odmítnout (`09` kap. 8a).
- [ ] Zkušební režim v release: vstup nad založenou pokladnou i s čekající ostrou tržbou (`45` kap. 5), prodej, tisk „ZKUŠEBNÍ VÝTISK“, souběh tisku s pokladnou, konec a návrat (S5 krok 9, `47` kap. 12.1).
- [ ] Tisk: BLE (S5 krok 3), opakování SPP po #159, systémový tisk (S5 krok 10), vzhled účtenky s textem a logem (`09` kap. 11).
- [ ] QR v dalších bankách (dosud ověřena jedna): účet, částka, VS, okamžitá platba.
- [ ] Certifikát, kterým FS podepisuje odpovědi: aplikace zná jeho vydávající CA (`42` B10, `37` kap. 6.6).
- [ ] ALPN a `Alt-Svc` produkčního serveru znovu zkontrolovat (`09` S9, `26` D10).
- [ ] Ochranné známky názvu a názvy v obchodech (`13` bod 25).

**Testovací aplikace (debug, PLAYGROUND)**

- [ ] Restart telefonu s čekající tržbou: po startu se odešle.
- [ ] Odolnost: pád aplikace, vybitá baterie, výpadek sítě uprostřed odeslání (`12` fáze 5).
- [ ] Obnova zálohy ze starší verze (schéma v1) na telefonu nebo emulátoru bez tržeb.

Produkční první nastavení s klonem a K1 už branou vydání není (rozhodnutí autora 24. 12. 2026, `42` kap. 8). Klon a K1 se ověřují jen na playgroundu a v testech.

**Google Play** (podrobně `42` kap. 6)

- [ ] Play App Signing s vlastním klíčem (kap. 4); otisk APK z interního testu = `tools/release/cert-sha256.txt` (bod 8).
- [ ] Zjistit, zda pro účet platí povinný uzavřený test, a případně ho dokončit (14 dní).
- [ ] Bezpečnost dat vyplnit podle `PRIVACY.md`.
- [ ] Přístup do aplikace: návod pro recenzenta přes „Jen vyzkoušet“ (bez certifikátu).
- [ ] Prohlášení o finančních funkcích.
- [ ] Prohlášení o obchodníkovi (DSA; u obchodníka Google zveřejní adresu a telefon, `42` kap. 6).
- [ ] Před veřejným vydáním vlastní provoz a zkušební den s kontrolou proti DIS+ (po 1. 1. 2027, `42` B7, `12` fáze 6).
- [ ] Stránka v obchodě: texty, ikona, snímky, adresa zásad.

**Web** (`web/README.md`)

- [ ] Zbylé místo `K OVĚŘENÍ` v `web/navod.html` (tisk BLE a systémový) po S5 potvrdit nebo opravit.
- [ ] Snímky ve `web/obrazky/` porovnat s 0.3.0 a případně pořídit nové.
- [ ] Web nahrát nejpozději s vydáním: aplikace na něj odkazuje z Nastavení › Tiskárna a Google Play na zásady.

**Po lokálním tagu, před jeho pushem**

- [ ] Sloučit PR s `OTISKY_VYDANE` pro schéma v2 (bod 13), jinak CI po pushi tagu zčervená.

### Ztráta nebo kompromitace klíče

| Situace | Dopad / postup |
|---|---|
| Ztráta keystore **bez** zálohy | Při U1 (upload = app signing key) lze upload klíč resetovat v Play (žádost přes Play Console); app signing key drží Google, aktualizace v Play pokračují. **Mimo Play** (GitHub APK) konec aktualizací stejným podpisem: uživatelé musí přeinstalovat (ztráta lokálních dat – zálohovat). |
| Kompromitace upload klíče | Při U1 je upload klíč = app signing key, kompromitace tedy **vždy** znamená řádek níže (útočník může podepsat APK pro GitHub). Teprve po oddělení (U2) stačí reset upload klíče v Play Console. |
| Kompromitace app signing key (podepisuje i APK na GitHubu) | Rotace podpisu v3 (`apksigner rotate` → lineage) a v Play „upgrade key“; zveřejnit nový otisk (README, ok3nko.cz) a varovat před APK z jiných zdrojů. Instalace s původním podpisem přijmou aktualizaci díky lineage; **rotace nechrání zařízení, která ještě nemají aktualizaci s lineage** – ta dál přijmou APK podepsané kompromitovaným klíčem. |
| Podezření na únik hesla | Změnit heslo úložiště (`keytool -storepasswd`), smazat položky Keychain a vytvořit znovu, zkontrolovat zálohy. |

## 9 Doporučení mimo tento úkol

- ~~Deny pravidla v `.claude/settings.json`~~ – hotovo 13. 12. 2026 (`chore/claude-deny-podpis`, viz kap. 3 „Proč takto“ a `14` kap. 1); `printenv`/`env` záměrně ne (hesla nejsou v prostředí Claude Code). Zbývá připnutí akcí na SHA v `ci.yml`.
- GitHub secret scanning + push protection (`13` #15).
- `.gitignore` a hooky `pre-commit` a `pre-push` (sdílené kontroly v `tools/git-hooks/zakazane-cesty.sh`) hlídají `*.p8`, `*.mobileprovision`, `*.ks`, `*.pkcs12`, `*.pk8`, `*.der`, `*.key`, `*.bks`, `*.keychain(-db)`, `pepk*.zip`, `*signing*.properties`, `*.b64`/`*.base64` a obsah s hesly podpisu zapsanými natvrdo (`obsahuje_heslo_natvrdo`: Gradle, `POKLADNA_…PASSWORD` i v YAML, `android.injected.signing`, `keytool -storepass`, `apksigner --ks-pass` / `openssl -passin` s doslovnou hodnotou `pass:…`, `security … -P`); odkazy na proměnné (`"$PW"`, `${{ secrets.X }}`) projdou.
