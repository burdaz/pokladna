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
tools/release/check-version.sh            # porovná verzi v sestavených výstupech s version.properties
```

Android: `versionCode`/`versionName` z `build/outputs/apk/<variant>/output-metadata.json`; iOS: `plutil -extract` z `.app` (po `xcodebuild` s pevným `-derivedDataPath`); navíc kontroluje, že `project.pbxproj` neobsahuje `MARKETING_VERSION` ani `CURRENT_PROJECT_VERSION`. Negativní případy ověřeny ručně jednou (`0.1`, `0.100.0`, `01.0.0`) – chyba shodí konfiguraci.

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

- `keytool` z JDK ≥ 17. Hesla zadávat **interaktivně** (nikdy `-storepass`/`-keypass` na příkazové řádce – končí v historii a v seznamu procesů). Heslo ≥ 20 náhodných znaků ze správce hesel; PKCS12 má heslo klíče shodné s úložištěm.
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

Env má přednost před `local.properties`. **Hesla nikdy do `local.properties`** (agenti ho čtou), **nikdy přes `-P`**, `android.injected.signing.*` ani `-storepass`; v shellu je neexportovat – předává je skript z Keychain jen do prostředí jednoho příkazu.

### Keychain (jednorázově)

```bash
security add-generic-password -s pokladna-keystore -a "$USER" -T "" -w     # heslo se zadá interaktivně
security add-generic-password -s pokladna-key -a "$USER" -T "" -w          # volitelně, jen pokud se liší
```

`-T ""` = žádná aplikace není předem důvěryhodná, **každý přístup vyvolá dialog**. V dialogu nikdy „Always Allow“.

### Co skript dělá

1. Ověří čistý pracovní strom, `HEAD` = tag `v$MARKETING_VERSION` a že verze je vyšší než poslední tag `v*` (monotónnost).
2. Načte hesla z Keychain a předá je jen do prostředí jednoho příkazu Gradlu.
3. Spustí `bundleRelease` + `assembleRelease` s `--no-daemon --no-configuration-cache --no-build-cache -Pkotlin.compiler.execution.strategy=in-process` (bez Kotlin daemonu; bez `set -x`, `--debug`, `--scan`).
4. Ověří podpis a otisk **APK** (`apksigner verify --print-certs`) i **AAB** (`keytool -printcert -jarfile`) proti `tools/release/cert-sha256.txt`; chyba při neshodě, nepodepsaném výstupu, debug certifikátu nebo chybějícím otisku.
5. Prohledá `build/`, `.gradle/` a `~/.gradle/caches/build-cache-1` na heslo; nález = chyba.
6. Vypíše SHA-256 výstupních souborů (pro GitHub Release).

### Proč takto

- Hesla předaná Gradlu skončí v (šifrované) položce configuration cache v `rootDir/.gradle`, přičemž šifrovací klíč leží v `~/.gradle` – pro agenty se stejnými právy čitelné. Proto `--no-configuration-cache`; při úplných údajích je úloha podpisu navíc `notCompatibleWithConfigurationCache`.
- Env předané běžícímu daemonu jinými procesy stejného uživatele je viditelné; jednorázový `--no-daemon` + Kotlin in-process to omezuje.

### Chování bez údajů (`checkReleaseSigning`)

| Stav | Výsledek |
|---|---|
| všechny údaje | podepsaný release |
| žádné údaje | **nepodepsaný** release + varování (tak běží i CI, kap. 7) |
| neúplné údaje, neexistující soubor | chyba |
| keystore uvnitř repa (kterýkoli předek obsahuje `.git`, i worktree), v cloudové složce (Mobile Documents, CloudStorage, Dropbox), přípona jiná než `.p12`/`.jks` | chyba |
| práva ≠ 600/700 | varování |

Podpis: AGP v2 + v3 (minSdk 31, v1 vypnuto); schémata nenastavovat, jen ověřit.

## 4 Google Play

- Play App Signing; při registraci aplikace **„Use existing app signing key“ → „Export and upload a key from Java keystore“** (`13` #1).
- Nástroj PEPK stáhnout **jen z Play Console** (nikdy z jiného zdroje); hesla zadávat interaktivně. Výstupní zip uložit do `~/.pokladna-signing/` a **po nahrání smazat** (`pepk*.zip` je v `.gitignore`).
- Rozhodnutí U1: **upload klíč = app signing key** (jeden keystore). Později lze upload klíč v Play resetovat a oddělit (viz kap. 7, U2).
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

- Automatic signing, `TEAM_ID` v `iosApp/Configuration/Config.xcconfig` (žádný tým v pbxproj).
- Product → Archive → Distribute App → TestFlight / App Store Connect; „Manage Version and Build Number“ vypnout (kap. 1). Verze bere z `version.properties`.
- Pouze ruční postup na Macu autora; v CI nic (žádné Apple secrets).

## 7 CI

| Varianta | Stav | Obsah |
|---|---|---|
| **B** | **platí** | job `jvm-android`: `./gradlew :androidApp:assembleRelease` bez secrets (lintVital, release zdroje, později R8) + `check-version.sh`; výstup je nepodepsaný a **NEnahrává se jako artefakt** |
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
2. Aktualizovat `docs/12` (odškrtnout, datum, commit); v lokálním `main` čistý strom.
3. Vytvořit tag `vX.Y.Z` (lokálně); push tagu dělá autor.
4. V terminálu autora: `tools/release/build-release.sh`; potvrdit dialogy Keychain (bez „Always Allow“).
5. Zkontrolovat výstup skriptu: otisk shodný, SHA-256 souborů zapsat.
6. Google Play: nahrát AAB (interní test → produkce).
7. GitHub Release: APK + SHA-256 + otisk certifikátu.
8. iOS: Archive → TestFlight (nový PATCH pro každý upload).
9. Po vydání: smazat případné dočasné soubory (`pepk*.zip`), ověřit `git status` (nic z `~/.pokladna-signing`).

### Ztráta nebo kompromitace klíče

| Situace | Dopad / postup |
|---|---|
| Ztráta keystore **bez** zálohy | Při U1 (upload = app signing key) lze upload klíč resetovat v Play (žádost přes Play Console); app signing key drží Google, aktualizace v Play pokračují. **Mimo Play** (GitHub APK) konec aktualizací stejným podpisem: uživatelé musí přeinstalovat (ztráta lokálních dat – zálohovat). |
| Kompromitace upload klíče | Okamžitě reset upload klíče v Play Console; zvážit U2. Staré APK z GitHubu už nedoporučovat. |
| Kompromitace app signing key (podepisuje i APK na GitHubu) | Rotace podpisu v3 (`apksigner rotate` → lineage) a v Play „upgrade key“; zveřejnit nový otisk (README, ok3nko.cz). Instalace s původním podpisem zůstanou přijaty díky lineage. |
| Podezření na únik hesla | Změnit heslo úložiště (`keytool -storepasswd`), smazat položky Keychain a vytvořit znovu, zkontrolovat zálohy. |

## 9 Doporučení mimo tento úkol

- Deny pravidla v `.claude/settings.json` (`~/.pokladna-signing/**`, `*.p8`, `.gradle/configuration-cache/**`, `security find-generic-password`, `keytool`, `build-release.sh`, `printenv`/`env`) – předáno řídicí session jako samostatný úkol; stejně připnutí akcí na SHA v `ci.yml`.
- GitHub secret scanning + push protection (`13` #15).
- `.gitignore` a pre-commit hook (`tools/git-hooks/pre-commit`) hlídají `*.p8`, `*.mobileprovision`, `*.ks`, `*.pkcs12`, `pepk*.zip`, `*signing*.properties`, `*.b64`/`*.base64` a obsah s hesly podpisu (rozšíření v téže větvi).
