# 11 – Vývojové prostředí (macOS)

Stav 11. 12. 2026. Verze nástrojů v projektu: `gradle/libs.versions.toml` a `docs/08`.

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

6. **Gradle** jen kvůli vygenerování wrapperu: `brew install gradle`, pak postup v `CLAUDE.md` (sekce Příkazy). Dál se používá `./gradlew`.
7. **Fyzický telefon** s Androidem 12+ a zapnutým ladicím režimem:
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

- `.venv/` je v `.gitignore`.
- Nové balíčky přidávat do `tools/eet-verify/requirements.txt`.
- V nastavení Claude Code lze trvale povolit příkazy `.venv/bin/python` a `.venv/bin/pip`, aby se neptal na každé spuštění.

## Ostatní

- Git: `brew install git` nebo Command Line Tools.
- Claude Code: podle aktuálního návodu na docs.claude.com.
