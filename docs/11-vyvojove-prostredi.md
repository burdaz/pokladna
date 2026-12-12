# 11 – Vývojové prostředí (macOS)

Stav 12. 12. 2026. Verze nástrojů v projektu: `gradle/libs.versions.toml` a `docs/08`.

## Android

1. **Android Studio:** `brew install --cask android-studio`. Obsahuje JDK (JetBrains Runtime), SDK Manager a emulátor.
2. V **Settings → Languages & Frameworks → Android SDK** nainstalovat:
   - **Android SDK Platform 37** (`compileSdk 37`);
   - **SDK Platform-Tools** (adb), **Build-Tools**, **Command-line Tools**;
   - volitelně **Emulator** a systémový image ARM64.
3. Licence: `~/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager --licenses`
4. **Plugin Kotlin Multiplatform** v Android Studiu (Settings → Plugins).
5. Proměnné v `~/.zshrc`. Gradle 9 potřebuje JDK 17+; použije se JDK z Android Studia, alternativně `brew install --cask temurin`:

   ```bash
   export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
   export ANDROID_HOME="$HOME/Library/Android/sdk"
   export PATH="$PATH:$ANDROID_HOME/platform-tools"
   ```

6. **SDK cmdline-tools a emulátor** (pro `connectedAndroidDeviceTest`): cmdline-tools v `~/Library/Android/sdk/cmdline-tools/latest`, `JAVA_HOME` z JBR Android Studia (viz níže). AVD `Pokladna_API_31` (Android 12, ověření S7):

   ```bash
   sdkmanager "system-images;android-31;google_apis;arm64-v8a"
   avdmanager create avd -n Pokladna_API_31 -k "system-images;android-31;google_apis;arm64-v8a"
   ```

7. **Gradle** jen kvůli vygenerování wrapperu: `brew install gradle`, pak postup v sekci [Příkazy](#příkazy) (wrapper v prázdném adresáři). Dál se používá `./gradlew`.
8. **Fyzický telefon** s Androidem 12+ a zapnutým ladicím režimem:
   - Nastavení → O telefonu → 7× klepnout na číslo sestavení;
   - Možnosti pro vývojáře → Ladění přes USB.

   **Emulátor nemá Bluetooth**, takže BLE tisk jde ověřit jen na skutečném telefonu. Na EET a UI emulátor stačí.

## iOS (až bude potřeba)

- **Xcode** z App Store a `xcode-select --install`.
- Apple ID v Xcode → Settings → Accounts. Team doplnit v projektu (Signing) nebo do `iosApp/Configuration/Config.xcconfig` (`TEAM_ID`).
- Bez placeného účtu platí podpis na zařízení 7 dní.

## Python (ověřovací skripty `tools/eet-verify`)

Jen ve **venv v kořeni repozitáře**. Do systémového Pythonu nic neinstalovat; Homebrew Python to stejně odmítne (PEP 668).

```bash
python3 -m venv .venv                                    # Python 3.9+ (kvůli zoneinfo)
.venv/bin/pip install -r tools/eet-verify/requirements.txt
.venv/bin/python tools/eet-verify/verify_prague_time.py  # kontrola, že vše funguje
```

- Nikdy `pip install` do systémového Pythonu ani `--break-system-packages`.
- Skripty spouštět přímo `.venv/bin/python …`, **bez `source .venv/bin/activate`**: v Claude Code běží každý příkaz ve vlastním shellu, aktivace se nepřenese.
- Nové balíčky přidávat do `tools/eet-verify/requirements.txt` a instalovat přes `.venv/bin/pip install -r tools/eet-verify/requirements.txt`.
- Když `.venv` chybí, vytvořit ho podle bloku výše. Platí i pro každý nový worktree – `.venv` se do worktree nekopíruje (`15`, Pravidla a úskalí).
- `.venv/` je v `.gitignore`.
- V nastavení Claude Code lze trvale povolit příkazy `.venv/bin/python` a `.venv/bin/pip`, aby se neptal na každé spuštění.

## Příkazy

Jediný úplný seznam příkazů projektu. `CLAUDE.md` obsahuje jen nejčastější.

### Jednorázově v klonu

```bash
git config core.hooksPath tools/git-hooks     # pre-commit hook (tajemství, ověření EetXml); další nastavení gitu v 14, kap. 2

# Gradle wrapper – jen pokud v repu chybí (je commitnutý, 9.6.1). Generovat v prázdném adresáři:
# starší systémový Gradle neumí AGP 9, v kořeni repa by build selhal. Pak commitnout.
mkdir /tmp/w && cd /tmp/w && gradle wrapper --gradle-version 9.6.1 && cp -R gradlew gradlew.bat gradle ~/git/eet/

# Python venv (i v každém novém worktree)
python3 -m venv .venv
.venv/bin/pip install -r tools/eet-verify/requirements.txt
```

### Gradle

```bash
./gradlew :eet:jvmTest                       # jádro EET na JVM (golden testy, podpis testovacím p12)
./gradlew :eet:iosSimulatorArm64Test         # totéž na iOS simulátoru
./gradlew :eet:allTests                      # všechny platformy
EET_PLAYGROUND=1 ./gradlew :eet:jvmTest --tests '*PlaygroundIT*'   # reálně na playground, jen z ČR
# modul core (podle 16 kap. 2 a 8)
./gradlew :core:jvmTest                      # doména a DB testy na JVM (JdbcSqliteDriver)
./gradlew :core:iosSimulatorArm64Test        # smoke test DB na iOS simulátoru
./gradlew :core:connectedAndroidDeviceTest   # instrumentované testy DB na všech připojených zařízeních (emulátor i telefon)
./gradlew :core:verifySqlDelightMigration    # ověření migrací .sqm proti 1.db (název úlohy ověřit)
./gradlew :androidApp:assembleDebug          # sestavení Android aplikace (jako CI)
./gradlew :androidApp:installDebug           # instalace na připojený telefon / emulátor
open iosApp/iosApp.xcodeproj                 # iOS: Team v Signing nebo TEAM_ID v iosApp/Configuration/Config.xcconfig
```

- **Playground jen lokálně.** Playground nepřijímá spojení z cloudových CI, `PlaygroundIT` se pouští jen z Macu v ČR. Bez `EET_PLAYGROUND=1` se testy přeskočí.

### Výstup buildů (Claude Code a agenti)

Do konverzace jen exit kód, příčina chyby, stav úloh a souhrn testů. Gradle se spouští přes skript:

```bash
tools/claude/gradle.sh :eet:jvmTest                       # jedna nebo více úloh
tools/claude/gradle.sh :eet:jvmTest :eet:iosSimulatorArm64Test --rerun
tools/claude/gradle.sh :androidApp:assembleDebug
tools/claude/gradle.sh :core:jvmTest :core:iosSimulatorArm64Test --rerun
tools/claude/gradle.sh :core:connectedAndroidDeviceTest   # běží na všech připojených zařízeních
```

- `--rerun` se píše **za každou testovací úlohu zvlášť** (platí jen pro úlohu před ním): `:core:jvmTest --rerun :core:iosSimulatorArm64Test --rerun`.
- Výsledky instrumentovaných testů: `core/build/outputs/androidTest-results/connected/`.

Skript (`tools/claude/gradle.sh`):
- pouští Gradle **bez `-q`** (s `-q` Gradle u selhaného testu nevypíše název ani assert) a plný log ukládá do vlastního souboru `build/gradle-logs/g-XXXXXX` – souběžné běhy agentů si ho nepřepisují;
- vrací a vypíše exit kód Gradlu (roura přes `tail` by ho zamaskovala);
- vypíše příčinu chyby (`* What went wrong` s kontextem), chyby kompilace a selhané testy;
- vypíše stav testovacích úloh – **`FROM-CACHE` nebo `UP-TO-DATE` znamená, že testy tímto během neběžely**; pro nový běh `--rerun`;
- sečte výsledky z JUnit XML vzniklých tímto během (testy, přeskočeno, selhalo, chyby), vypíše testy, které se samy přeskočily výpisem „PŘESKOČENO“ (projdou, ale nic neověří), a řádky „OVĚŘENO …“.

Plný log a HTML reporty (`*/build/reports/tests/`) otevírat jen při ladění konkrétní chyby. Bez skriptu (ručně) stačí `./gradlew <úloha>`.

### Ověřovací skripty (Python)

```bash
.venv/bin/python tools/eet-verify/verify_template.py docs/zdroje/oficialni eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetXml.kt
.venv/bin/python tools/eet-verify/verify_fs_samples.py docs/zdroje/oficialni
.venv/bin/python tools/eet-verify/verify_sha256.py eet/src/commonMain/kotlin/cz/ok3nko/eet/crypto/Sha256.kt
.venv/bin/python tools/eet-verify/verify_prague_time.py
```

Změna šablon v `EetXml` musí projít `verify_template.py` (a `GoldenTest`, `SignatureJvmTest`).

## Ostatní

- Git: `brew install git` nebo Command Line Tools.
- Claude Code: podle aktuálního návodu na docs.claude.com.
