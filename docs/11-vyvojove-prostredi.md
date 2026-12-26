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
- Apple ID v Xcode → Settings → Accounts. Team **jen** do `iosApp/Configuration/Config.xcconfig` (`TEAM_ID`); výběr týmu v Signing & Capabilities by ho zapsal do `project.pbxproj` (hlídá `tools/release/check-bundle-id.sh`).
- Bez placeného účtu platí podpis na zařízení 7 dní.
- Debug (Run z Xcode) má bundle ID `cz.ok3nko.pokladna.debug`, Release/Archive `cz.ok3nko.pokladna` – instalují se vedle sebe, každá s vlastními daty a Keychain. Bundle Identifier v Xcode neměnit (jen `Config.xcconfig`; `tools/release/check-bundle-id.sh`).
- App ID je unikátní napříč všemi týmy Apple: obě ID (`cz.ok3nko.pokladna`, `cz.ok3nko.pokladna.debug`) zaregistrovat v placeném týmu autora; Release na zařízení spouštět jen z něj (ne z osobního týmu).
- Do 13. 12. 2026 se Debug instaloval jako `cz.ok3nko.pokladna` – takovou aplikaci před první instalací Release/TestFlight **smazat** (kontejner s daty playgroundu a ladicími logy by převzal Release). Položky Keychain smazání aplikace přežijí.

## Python (ověřovací skripty `tools/eet-verify`)

Jen ve **venv v kořeni repozitáře**. Do systémového Pythonu nic neinstalovat; Homebrew Python to stejně odmítne (PEP 668).

**Výjimka:** PreToolUse hook `bash-guard` (`23`) a jeho testy běží systémovým `/usr/bin/python3 -I -S` (Python 3.9 z Xcode CLT, jen standardní knihovna, nic se neinstaluje): `tools/claude/hooks/test-bash-guard.sh`. CI ho testuje v jobu `ios`; jiná verze než 3.9 job shodí (`14` kap. 5).

**Výjimka (CI skripty):** `tools/release/check-apk-prostredi.sh` a `tools/ci/kontrola-manifestu.sh` (logika v `kontrola-manifestu.py`) běží přes `python3 -I` (CI runner nemá `.venv`), jen standardní knihovna, nic neinstalují; kompatibilní s Pythonem 3.9.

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
git config core.hooksPath "$PWD/tools/git-hooks"   # v hlavní kopii, ABSOLUTNÍ cesta: worktree pak spouští hooky hlavní kopie (na main), ne svou upravitelnou verzi; 14, kap. 2
git config blame.ignoreRevsFile .git-blame-ignore-revs   # git blame přeskočí čistě formátovací commity (Lint: ktlint a detekt); GitHub soubor čte sám

# Gradle wrapper je commitnutý (9.9.4). Jen pokud v repu chybí: generovat v prázdném adresáři
# (starší systémový Gradle neumí AGP 9, v kořeni repa by build selhal), pak commitnout.
# <sha> = obsah https://services.gradle.org/distributions/gradle-9.9.4-bin.zip.sha256
w=$(mktemp -d) && cd "$w" && gradle wrapper --gradle-version 9.9.4 --gradle-distribution-sha256-sum <sha> \
  && cp -R gradlew gradlew.bat gradle ~/git/eet/

# Aktualizace wrapperu v repu na verzi <v> (<sha> jako výše):
./gradlew wrapper --gradle-version <v> --gradle-distribution-sha256-sum <sha>   # 1. běh starou verzí: jen properties
tools/verification-metadata.sh                                                  # nový Gradle mění classpath buildu
./gradlew wrapper --gradle-version <v> --gradle-distribution-sha256-sum <sha>   # 2. běh novou verzí: zapíše jar
grep distributionSha256Sum gradle/wrapper/gradle-wrapper.properties             # musí být <sha>
shasum -a 256 gradle/wrapper/gradle-wrapper.jar   # = …/distributions/gradle-<v>-wrapper.jar.sha256

# Python venv (i v každém novém worktree)
python3 -m venv .venv
.venv/bin/pip install -r tools/eet-verify/requirements.txt
```

### Mezipaměť Gradle na disku

`~/.gradle/caches/build-cache-1` roste i o několik GB denně a Gradle z ní ve výchozím stavu maže až položky 7 dní nepoužité. `tools/claude/gradle.sh` proto načítá `tools/claude/uklid-cache.init.gradle.kts` (`--init-script`), který lhůtu pro build cache i logy démonů zkracuje na 2 dny. Složka `~/.gradle` je společná, úklid při takovém buildu tedy platí i pro cache ostatních projektů. Ruční `./gradlew`, CI ani release build soubor nenačítají.

Do `~/.gradle/init.d` (ani `~/.gradle/init.gradle(.kts)`) nic nepatří: `tools/release/build-release.sh` to odmítne, protože init skript by mohl přečíst hesla ke keystore z prostředí.

### Gradle

```bash
./gradlew :eet:jvmTest                       # jádro EET na JVM (golden testy, podpis testovacím p12)
./gradlew :eet:iosSimulatorArm64Test         # totéž na iOS simulátoru
./gradlew :eet:allTests                      # všechny platformy
EET_PLAYGROUND=1 ./gradlew :eet:jvmTest --tests '*PlaygroundIT*'   # reálně na playground, jen z ČR
# modul core (podle 16 kap. 2 a 8)
./gradlew :core:jvmTest                      # doména a DB testy na JVM (JdbcSqliteDriver)
./gradlew :core:iosSimulatorArm64Test        # smoke test DB na iOS simulátoru
# kontrakt trezoru na skutečném iPhonu (docs/54 kap. 3); jen řídicí session s autorem, TEAM_ID v iosApp/Configuration/Config.local.xcconfig (mimo git)
tools/ios/kontrakt-zarizeni.sh <UDID> beh1                # sestaví, podepíše, nainstaluje cz.ok3nko.pokladna.kontrakt a spustí testy; pak RESTART telefonu
tools/ios/kontrakt-zarizeni.sh <UDID> beh2                # ověří přežití restartu, uklidí vlastní položky a odinstaluje (uklid = po přerušeném běhu)
tools/ios/kontrakt-zarizeni.sh --simulator <UDID> beh1    # totéž na simulátoru, bez iPhonu a podpisu; --samotest = jen stráže
./gradlew :core:connectedAndroidDeviceTest   # instrumentované testy DB na všech připojených zařízeních (emulátor i telefon)
./gradlew :core:verifySqlDelightMigration    # ověření schématu a migrací .sqm proti 1.db (= :core:verifyCommonMainPokladnaDbMigration)
rm core/src/commonMain/sqldelight/databases/1.db && ./gradlew :core:generateCommonMainPokladnaDbSchema   # přegenerovat 1.db po změně DDL v .sq (samostatný běh Gradlu)
# generátor otisku schématu (docs/32 kap. 5.4, 5.6): po přegenerování N.db přepíše OtiskSchematuData.kt, DumpySchematuData.kt (commonTest) a dump N.sql
POKLADNA_OTISK_ZAPIS=1 tools/claude/gradle.sh :core:jvmTest --tests '*OtiskSchematuGenerator*' --rerun
# pravidla: spouští každý PR měnící .sq/.sqm/verzi SQLDelight (po přegenerování N.db); nikdy v CI (při CI/GITHUB_ACTIONS selže);
#   nemění množinu objektů; zapisuje i dump N.sql vedle N.db; OtiskReprodukceTest ověří, že data jdou zreprodukovat;
#   vazba změn a tagů v CI: tools/ci/kontrola-otisku.sh (job zmeny)
# POZOR: dokud v1 není zmrazená, změna DDL v1 skončí na vývojovém zařízení v PG odložením DB, v PRODUKCI SchemaNeodpovida (pomůže vymazání dat aplikace)
tools/ci/kontrola-sql.sh --samotest && tools/ci/kontrola-sql.sh   # kontrola SQL (Z1–Z19, docs/16 kap. 4.2, docs/22 kap. 6.2, docs/25 kap. 2.6) jako v CI; bash 3.2 i Linux
tools/ci/kontrola-site.sh --samotest && tools/ci/kontrola-site.sh # kontrola sítě (S1–S4, docs/20 kap. 8) jako v CI
tools/ci/kontrola-prostredi.sh --samotest && tools/ci/kontrola-prostredi.sh   # kontrola míst vzniku prostředí (P1–P7, docs/27 kap. 4.3) jako v CI
tools/ci/kontrola-zdroju.sh --samotest && tools/ci/kontrola-zdroju.sh   # symlinky, změny zdrojových sad, binárky (Z1–Z3) jako v CI
tools/ci/kontrola-bgtask.sh --samotest && tools/ci/kontrola-bgtask.sh   # iOS pozadí (docs/52 kap. 17): id BGTask × Info.plist, UIBackgroundModes, zápis idleTimerDisabled jen v DrzakDispleje.kt jako v CI
# manifest a XML pravidla Androidu (M1–M10, docs/32 kap. 6.2); potřebuje aapt2 (AAPT2 nebo $ANDROID_HOME/build-tools) a python3
tools/ci/kontrola-manifestu.sh --samotest                         # pravidla nad falešným aapt2 a bundletool
tools/ci/kontrola-manifestu.sh                                    # debug i release APK podle androidApp/build/outputs/apk/*/output-metadata.json (jako v CI)
tools/ci/kontrola-manifestu.sh --jen-zdroje                       # jen M10 (zdrojový grep)
BUNDLETOOL=<cesta k bundletool nebo .jar> tools/ci/kontrola-manifestu.sh --aab build/release/pokladna-X.Y.Z.aab   # jen autor/lokálně: universal APK podepsané výhradně ladicím keystore (~/.android/debug.keystore, heslo jen přes soubor), stejná pravidla; CI AAB nesestavuje
# ruční testy záloh (R-9, docs/32 kap. 6.3, docs/09 S11): jen ladicí balíček cz.ok3nko.pokladna.debug, zařízení přes ANDROID_SERIAL, spouští autor
ANDROID_SERIAL=<adb devices> tools/android/test-zaloha-cloud.sh   # LocalTransport (is_encrypted=true): záloha musí být odmítnuta; nic nemaže
ANDROID_SERIAL=<adb devices> tools/android/test-zaloha-d2d.sh     # D2dTransport, JEN emulátory: ODINSTALUJE a znovu nainstaluje ladicí aplikaci (smaže data a klíč .p12), výslovné potvrzení; neprůkazný test = exit 2
tools/ci/zmeny.sh --samotest                                       # job zmeny: rozpoznání PR jen s dokumentací nebo web/ (docs/14 kap. 5)
tools/ci/zmeny.sh pull_request main "$(git rev-parse origin/main)" "$(git rev-parse HEAD)"   # ručně: přeskočilo by CI těžké joby? (jen_dokumentace=true|false)
POKLADNA_MERENI=1 tools/claude/gradle.sh :core:jvmTest --tests '*MereniKontrolyTest*' --rerun   # opt-in měření quick_check/integrity_check na ročním a pětiletém vzorku (výsledky v 09 kap. 6); bez proměnné se přeskočí
POKLADNA_MERENI=1 tools/claude/gradle.sh :core:jvmTest --tests '*MereniCteniOdlozenychTest*' --rerun   # opt-in měření zpevněného čtení odložených DB (výsledky v 09 kap. 6a)
./gradlew :androidApp:assembleDebug          # sestavení Android aplikace (jako CI)
./gradlew :androidApp:installDebug           # instalace na připojený telefon / emulátor
open iosApp/iosApp.xcodeproj                 # iOS: tým jen přes TEAM_ID v iosApp/Configuration/Config.xcconfig
# iOS build z příkazové řádky jako CI; DerivedData vždy do build/xcode-dd ve worktree (smaže ho uklid-worktrees.sh buildy, docs/15)
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath build/xcode-dd CODE_SIGNING_ALLOWED=NO build
# CODE_SIGNING_ALLOWED=NO stačí pro build a kontroly; ke spuštění v simulátoru (Keychain, import .p12) místo něj
# ad-hoc podpis CODE_SIGN_IDENTITY=- CODE_SIGN_STYLE=Manual DEVELOPMENT_TEAM=, jinak Keychain vrací -34018
tools/release/check-bundle-id.sh             # iOS: bundle ID (Release cz.ok3nko.pokladna, Debug …pokladna.debug), konfigurace, tým (jako CI)
```

- **Měření kontroly integrity** (`MereniKontrolyTest`): JVM a iOS simulátor čtou proměnnou `POKLADNA_MERENI=1`, Android argument instrumentace `mereni=1`. Test generuje roční (50 000 tržeb) a pětiletý vzorek a vypíše dobu `quick_check` a `integrity_check`; bez příznaku se přeskočí, v CI neběží.
- **Měření čtení odložených DB** (`MereniCteniOdlozenychTest`, PR 2c): opt-in stejně jako `MereniKontrolyTest` (JVM/iOS `POKLADNA_MERENI=1`, Android argument `mereni=1`); změří zpevněné čtení roční a pětileté odložené DB proti rozpočtu 2 s/soubor a 5 s celkem; výsledky `09` kap. 6a; v CI neběží.
- **Opt-in měření `Mereni*Test`** (`core/src/commonTest/…/db/`): na JVM a iOS simulátoru je zapíná `POKLADNA_MERENI=1` (JVM: `tools/claude/gradle.sh :core:jvmTest --tests '*Mereni…Test*' --rerun`), na Androidu argument instrumentace `-Pandroid.testInstrumentationRunnerArguments.mereni=1` u `:core:connectedAndroidDeviceTest`; bez příznaku se test přeskočí a v CI neběží. Dnes existují `MereniKontrolyTest` a `MereniCteniOdlozenychTest` (výše). `MereniProdejeTest` (latence prodeje, `25` kap. 11, R10: vzorek s tržbami `POTVRZENA` a pokusy `PRIJATO`, scénář „potvrzení času před rokem“) v 5a **není**, zatím jen plán měření na Androidu 12 a iPhonu (`12`).
- **Kontrola SQL** (`tools/ci/kontrola-sql.sh`; vzory Z1–Z19 v `tools/ci/kontrola-sql.pl`; Z13 = tovární `zeSouboruDb` jen v `core/…/db/ParametryDb.kt`; Z14a–d = zpevněné čtení nedůvěryhodné DB, viz níže): exit 0 = v pořádku, 1 = porušení, 2 = chyba (mimo git, nečitelný soubor, žádné soubory). V `.kt` odstraňuje jen komentáře (řetězce zachová, okraj `trimMargin` s `|` a SQL komentáře uvnitř řetězců odstraní). **Známé zbytkové riziko:** řetězcové šablony `${…}` s uvozovkami uvnitř (`"${f("x")} OR REPLACE"`) tokenizér nerozliší, stejně jako vlastní prefix `trimMargin` nebo SQL složené z proměnných; zakázané SQL proto psát jen jako souvislý literál.
  - **Z12** (jen produkční `.kt`, celé repo): mazání a přesun souborů (`delete*`, `REPLACE_EXISTING`, `ATOMIC_MOVE`, `removeItemAt*`, `renameTo`, posix `rename`/`unlink`/`rmdir`, `Os.remove`, `deleteDatabase` …). **Z12b:** přepis obsahu, zkrácení, kopie a přesun (`writeBytes`, `FileOutputStream`, `RandomAccessFile`, `setLength`, `truncate*`, `copyTo`, `Files.write/copy/move`, `sqlite3_backup_*` …). Důvod: poškozená DB se nikdy nemaže ani nepřepisuje (`22` kap. 6.2, `bz` pož. 2).
  - **Z14a–d** (PR 2c, `24` kap. 11 a 0.5; zpevněné čtení odložených DB): **Z14a** `dotaz(` jen s celým literálem bez `$` (nebo spojením literálů `+`), hned `,`/`)`, zakázáno `::dotaz` (v `CteniZarizeni.kt`); **Z14b** zakázaná slova a `PRAGMA` mimo allowlist v literálech souborů zpevněného čtení (`CteniZarizeni.kt`, `UpravySouboruDb.kt`, `CteciSpojeniIos*.kt`, `CteciSpojeniJdbc.kt`, `CteciSpojeniAndroid.kt`), navíc `load_extension`, `sqlite_dbpage`, `fts3_tokenizer`, `readfile`, `writefile`; **Z14c** zápis stavu řady a času FS jen přes obal trezoru (krok 7 stav řady nezapisuje; od PR 5a rozšířeno, viz níže); **Z14d** `otevriNeduveryhodnou` a konstruktory `CteciSpojeni*Neduveryhodne` jen v `CteniZarizeni.kt` a `Uloziste*.kt`. Samotest (`--samotest`) je rozšířen.
  - **Z14c, Z15–Z17** (PR 5a, `25` kap. 2.6 a 0.8; jen produkční `.kt` celého repa, `src/*Test` se nekontroluje; povolené soubory vázané na přesné cesty pod `core/src/commonMain/…`):
    - **Z14c** `ulozStavRady`/`ulozCasFs` (volání, ne deklarace `fun …`) jen `platform/BezpecnyTrezor.kt` a `rada/StavRadyTrezor.kt`; typ `StavRadyTrezor` jen `rada/StavRadyTrezor.kt`, `rada/PrideleniCisla.kt`, `PokladnaCore.kt` (nikdy `zarizeni/` ani mimo `core`); `stavRady.poCommitu`/`::poCommitu` jen `prodej/` (obecný identifikátor `poCommitu` je volný).
    - **Z15** [MERGE] `zalozitRadu`/`zvysitRadu`/`vlozitCislo` a volání `overZarizeniProProdej(` (i reference) jen `rada/PrideleniCisla.kt` – jediné místo přidělení čísla; `predProdejem(`/`overRezervaciProtiTrezoru(` i `prodej/ProdejServiceImpl.kt`.
    - **Z15b** `ulozitPokladnu` nikde (jen testy); `trzbaQueries.vlozit`/`pouzitRezervaci` jen `prodej/`; `propadnout` jen `prodej/` a `rada/VolbaZ.kt`; `zmenitZarizeni`/`novaInstalace` jen `rada/VolbaZ.kt`; `PokladnaDb(`, `PokladnaDb.Schema`, `*Queries` mimo `core/src` nikde.
    - **Z15c** literál s DML nad `ciselna_rada`, `cislo_dokladu`, `rezervace_*`, `trzba`, `polozka`, `pokladna`, `db_info`, `udalost` nebo s řízením transakce (`BEGIN`, `COMMIT;`, `ROLLBACK [TO]`, `SAVEPOINT`, `RELEASE`, bez ohledu na velikost písmen) mimo `db/`; literály spojené `+` se nejdřív slijí.
    - **Z15d** `driver.execute`/`executeQuery`, `.execute(null|číslo, …)`, `execute(null, …)`, `::execute` jen `db/` a `zarizeni/CteniZarizeni.kt`; identifikátor `driver`/`SqlDriver` navíc v `PokladnaCore.kt` (jen ho drží) a `rada/PrideleniCisla.kt` (`currentTransaction()`).
    - **Z16** `transaction {`/`transactionWithResult<T> {`, `newTransaction`, `::transaction` jen `db/BranaDb.kt` (`ZapisDb`) a `db/SpravaSchematu.kt` (migrace). **Dočasná výjimka** (autor 22. 12. 2026): v `core/src/androidMain/…/db/AndroidDriverFactory.kt` smí být deklarace `override fun newTransaction`; volání `newTransaction()`, `transaction {` a `::transaction` jsou i tam zakázaná. Výjimka zmizí spolu s vlastní správou transakce po vydání SQLDelight s #6387 a #6406 (`12`, údržba). **Stejná dočasná výjimka** (autor 24. 12. 2026, `53` kap. 4.2) platí pro `core/src/iosMain/…/db/IosDriverFactory.kt`. Deklaraci `override fun newTransaction` tam má driver kopie obnovy `DriverObnovyIos` (jediné spojení přes C API SQLite). Ve stejném souboru je i kvůli Z9, které zápis `foreign_keys` a `recursive_triggers` povoluje jen v `*DriverFactory.kt`. Zruší se spolu s výjimkou pro Android. Z16 nehlídá transakce otevřené přímo přes framework (`beginTransaction*`), ty kontroluje jen review.
    - **Z17** `udalostQueries.zapsat` jen `db/`, `prodej/AuditProdeje.kt`, `rada/StavRadyTrezor.kt`, `rada/VolbaZ.kt`, `zarizeni/KrokZarizeni.kt`, `PokladnaCore.kt`; literál `"potvrzeno;` jen `prodej/AuditProdeje.kt` (audit funguje jako oprávnění: potvrzení času, audit změny Z). **PR 6 (Z17):** navíc `fronta/AuditFronty.kt` (audit fronty i `ODCHYLKA_CASU` z T5); literál `zdroj=POTVRZENI` jen `cas/HlidaniCasuZaklad.kt`; prefix potvrzení jen konstantou `AuditProdeje.PREFIX_POTVRZENO`.
    - **Z14c (PR 6):** `ZapisCasuFs` a `poPrijeti` jen v `cas/*.kt`, `rada/StavRadyTrezor.kt` (implementace) a `PokladnaCore.kt` (předání).
    - **Z18** (PR 6, fronta EET, `28` kap. 14.3; jen produkční `.kt`, `src/*Test` se nekontroluje; cesty pod `core/src/commonMain/…`):
      - zápisové labely pokusu (`zahajit`, `ukoncit`, `naLokalniChybu`, `prerusit`) a tržby (`potvrdit`, `odmitnout`, `neuspech`, `znovuZaradit`, `zrusitBackoffKodu8`), i jako reference `::`, jen `fronta/RepozitarFronty.kt`;
      - `OVERENI_PODPISU_ODPOVEDI`, `OSTRY_PROVOZ_CORE` a `vyhodnotPro` (brána B-2 v `core`) jen `fronta/PolitikaProstredi.kt` (mimo `core/src` i testy);
      - `odesilace.vytvor` jen `fronta/FrontaEet.kt`; `Klasifikace.vyhodnot(…)` jen `fronta/FrontaEet.kt` s posledním argumentem proměnnou `podpisOveren`;
      - `podpisOveren` vzniká jen jako `zdrojOvereni.overeno(x)` (`FrontaEet.kt`); pojmenovaný argument `podpisOveren =` jen z té proměnné nebo ve `RepozitarFronty.kt` z `overeno?.cislo()`; literál ani jiný výraz neprojde;
      - implementace `ZdrojOvereniPodpisu` (lambda, `object :`, třída, konstruktor `fun interface`) jen `fronta/ZdrojOvereniPodpisu.kt`;
      - `zdrojOvereni =` jen v `PokladnaCore.kt` ve tvaru `ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi)`; `NastaveniFronty(` s argumenty, `pasivni =`, `hakPoZabrani =` a `.hak =` nikde v produkčním kódu (testovací háčky fronty jen v testech); `HakyOtevreni` a `NastaveniFronty` jsou `internal`;
      - **`FrontaEet(`:** volání jen v `PokladnaCore.kt` a musí předat `zdrojOvereni = nastaveniFronty.zdrojOvereni ?: ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi)` pojmenovaným argumentem; zákaz lambdy, pozičního argumentu i reference `::FrontaEet`; deklarace jen `fronta/FrontaEet.kt`;
      - zákaz aliasů importu (`import … as …`) pro `FrontaEet`, `NastaveniFronty`, `ZdrojOvereniPodpisu`, `PodpisProcesu`, `PolitikaProstredi`, `Klasifikace` (obešly by vzory podle jména);
      - `PodpisProcesu(` a `::PodpisProcesu` jen `fronta/PodpisProcesu.kt` (`VYCHOZI`);
      - ve `fronta/` a `cas/` zákaz `.message` a `throwable =` (výjimky se nelogují s textem).
    - **Z11** (`DROP TABLE/TRIGGER/INDEX`, `ALTER TABLE … RENAME/DROP` jen v `.sqm`; povolení **po objektech**, ne po souborech) – seznam `tools/ci/kontrola-sql-povoleno.txt`, pole oddělená tabulátorem:
      - `vymenitelny<TAB>objekt<TAB>důvod` – objekt, který smí migrace vyměnit (jinak DROP nikdy);
      - `soubor.sqm<TAB>objekt<TAB>důvod<TAB>review` – v tomto `.sqm` smí být DROP objektu; **výměna = DROP i CREATE téhož typu a názvu v témže `.sqm`**, jinak porušení; `ALTER TABLE … RENAME/DROP` jen s řádkem pro tabulku; evidence se nepřestavuje (jen `ADD COLUMN`);
      - objekt, který není uvedený jako `vymenitelny`, nejde povolit nikdy (chybný seznam = exit 2): zejména nevyměnitelné stráže evidence `trzba_data_nemenna`, `trzba_potvrzeni`, `trzba_potvrzeni_podpis` (pojistka B-2, Q-d, `28` kap. 18.1), `trzba_vznik`, `trzba_nemazat`;
      - dnes vyměnitelné: `udalost_typ_i/_u`, `udalost_overeni_spojeni`, `pokus_spoustec_i/_u`, `pokus_vysledek_i/_u`, `cislo_propadnuti_i/_u` (dvojice `_i`/`_u` se vyměňují spolu), `trzba_storno`, `trzba_vazba_nemenna`, `trzba_porad_cis`, `udalost_certifikat_detail`.
    - **Připravuje se** (schválené návrhy, v kódu zatím nejsou; platí až po merge příslušného PR, pak sem doplnit přesný stav):
      - **PR 6** (`28` kap. 14.3) – **v kódu** (`tools/ci/kontrola-sql.pl`, popis níže jako Z17 a Z18).
      - **PR 8** (`29` kap. 12.2, 19) – **v kódu** (`tools/ci/kontrola-sql.pl`, se samotestem):
        - **Z17:** detail `ODCHYLKA_CASU` jen `cas/AuditCasu.kt` (+ `AuditProdeje.kt`); literál `zdroj=FS` jen `AuditCasu.kt` a `AuditProdeje.kt`, `zdroj=TRZBA` jen `AuditCasu.kt`, `zdroj=TREZOR`/`ZAPLACENO` jen `AuditProdeje.kt`; `PREFIX_POTVRZENO` jen `AuditProdeje.kt`, `rada/PrideleniCisla.kt`, `cas/HlidaniCasuZaklad.kt`; `AuditProdeje.pasmoFs` a `potvrzeniKotvou` jen `rada/PrideleniCisla.kt`;
        - **Z19:** `core/**/cas/*.kt` nesmí obsahovat `core.fronta`, `EetOdesilac`, `StavRadyTrezor`, `poCommitu` ani `io.ktor` (hranice balíčku `cas`).
    - **Samotest** (`--samotest`) obsahuje pozitivní i negativní vzorky každého pravidla a seznam **známých mezí** (`znamaChyba`): kontrola je záměrně hrubá, hlavní ochranou zůstávají triggery DB. Mez, kterou někdo opraví, samotest shodí a musí se přepsat na očekávané porušení. Dnes nechytá: pojmenované argumenty `execute(identifier = null, …)`, identifikátor v proměnné `d.execute(id, …)` přes jiný objekt než `driver`, šablonu `"${"tabulka"}"`, `.plus()`, `buildString`/`append`, tabulku v proměnné, Z14c `with(core.stavRady) { poCommitu(s) }`; naopak falešně hlásí český log „Update pokladna …“ a `.execute(1, …)` jiného API.
  - Výjimky jsou **vázané na přesné cesty** (ne na název souboru): `core/src/jvmCommon/…/UpravySouboruFile.kt`, `core/src/iosMain/…/UpravySouboruIos.kt` (implementace `UpravySouboruDb`) a `core/src/commonMain/…/log/ExportLogu.kt` (rotace a export logu mimo adresář DB) a `shared/src/androidMain/…/uctenka/PdfUctenkyAndroid.kt` a `shared/src/iosMain/…/uctenka/PdfUctenkyIos.kt` (PDF účtenky v `cache/uctenky` a úklid po 24 h, `34`; autor 15. 12. 2026) a `shared/src/androidMain/…/export/SouboryExportuAndroid.kt` (export CSV: zápis do systémového výběru, kopie v `cache/export-csv`, úklid po 24 h, `40` kap. 6.5; autor 17. 12. 2026; jen Android; od 19. 12. 2026 tudy prochází i ZIP zálohy s celou DB (`41` kap. 7, souhlas autora schválením návrhu), pravidla Z12/Z12b a M9 ani jejich samotesty se nemění; `openOutputStream`/`"wt"` Z12b nehlídá, zapsáno). Jen na přesné tvary volání je navíc vyjmut profil tiskárny `shared/src/androidMain/…/printing/UlozisteTiskarnySoubor.kt`: `FileOutputStream(tmp)`, `tmp.renameTo(soubor)`, `soubor.delete()` (`47` kap. 7.3; autor 22. 12. 2026), a systémový tisk `shared/src/androidMain/…/uctenka/SystemovyTisk.android.kt`: jen Z12b `FileOutputStream(fd)` bez importu, zápis PDF do deskriptoru tiskové fronty v `PrintDocumentAdapter.onWrite` (`47` kap. 13.5; autor 23. 12. 2026; `fd` musí být `destination.fileDescriptor`, typ kontrola nehlídá, ověří review), a sonda chráněných dat iOS `core/src/iosMain/…/db/SondaOchranyIos.kt`: jen Z12b token `writeToFile` (volání i import `platform.Foundation.writeToFile`), založení 1B souboru `Application Support/sonda-ochrany` mimo adresář DB s `NSDataWritingWithoutOverwriting` (volbu kontrola nehlídá, ověří review; `52` kap. 3.4; autor 23. 12. 2026; jiné tokeny Z12/Z12b v souboru neprojdou). Stejně pojmenovaný soubor jinde (a ostatní soubory, např. `AndroidDriverFactory.kt`) Z12/Z12b neprojde.
- **Kontrola manifestu** (`tools/ci/kontrola-manifestu.sh`, blokující krok CI v jobu `jvm-android` po sestavení debug a release APK; `aapt2 dump xmltree` a `dump resources`, tedy kontrola artefaktu, ne zdroje; PR 7c, `32` kap. 6.2): M1 `application` (zálohy, NSC, vlastnost omezeného zálohování, zakázané atributy), M2 `android:process` jen na `ZkusebniActivity` (`:zkouska`, `45` kap. 4), M3 žádný direct boot, M4 exportované komponenty jen přesné dvojice (FQCN, oprávnění), M4b `MainActivity` jen s filtrem launcheru (MAIN + LAUNCHER, žádné odkazy ani soubory zvenku), M5 bez komponent WorkManageru (foreground služba, diagnostika, auto-inicializace) a bez inicializace EmojiCompat, M6 NSC bez cleartextu a jen s kotvou `system`, M7 `data_extraction_rules` (tři sekce × 9 domén, bez `include`, `platform-specific-params`), M8 allowlist a denylist `uses-permission`, M9 FileKit provider jen s `cache-path` `export-logu/`, `uctenky/` a `export-csv/` (každá nejvýš jednou; `uctenky/` pro PDF účtenky, `34`, autor 15. 12. 2026; `export-csv/` pro kopie exportu CSV ke sdílení, `40` kap. 6.5, autor 17. 12. 2026), M10 zdrojový grep `setForeground(`/`getForegroundInfo`. `--aab` (jen lokálně): universal APK z AAB podepsané výhradně ladicím keystore. Exit 0/1/2 jako ostatní kontroly. Logika je v `kontrola-manifestu.py` (python3 -I, jen standardní knihovna).
- **Kontrola sítě** (`tools/ci/kontrola-site.sh`, blokující krok CI v jobu `jvm-android`; `git grep` nad sledovanými soubory, komentáře se nevynechávají): **S1** v `shared/`, `core/` a `androidApp/` (build soubory i zdroje vč. testů) žádné `io.ktor`, `libs.ktor…`, `libs.bundles.ktor…`, `ktor-client…` – síť jen přes `eet` (`EetOdesilac`, rozhodnutí 13. 12. 2026, bezpecak N1b); **S1b** v `shared/`, `core/`, `androidApp/` a `iosApp/` žádná síť přes API platformy (`java.net.`, `javax.net.`, `okhttp3`, `NSURLSession`, `NSURLConnection`, `URLSession`; rozhodnutí autora 13. 12. 2026); **S2** kdekoli mimo `docs/`, `*.md` a statické soubory webu (`web/**` jen `html`, `css`, `md`, `png`, `svg`, shodně s `povolena()` v `tools/ci/zmeny.sh`) žádný `ktor-client-logging` (katalog, build, `verification-metadata.xml`, import `io.ktor.client.plugins.logging`; B4); **S3** v produkčních zdrojích (`src/**` kromě `src/*Test` a `src/test`, tedy i `src/debug`/`src/release`) a v `iosApp` (`*.plist`, `*.swift`) žádné interceptory (`addInterceptor`, `addNetworkInterceptor`, `interceptors()`, `networkInterceptors()`), cleartext (`CLEARTEXT`, `usesCleartextTraffic`, `cleartextTrafficPermitted`), vlastní TLS (`sslSocketFactory`, `hostnameVerifier`, `certificatePinner`, `X509TrustManager`, `credentialForTrust`, `URLCredential(trust:`), uživatelské CA a výjimky NSC (`src="user"`, `debug-overrides`, `overridePins`) ani klíč `NSAppTransportSecurity` (ATS bez výjimek; B14); **S3b** jediný NSC aplikace `androidApp/src/main/res/xml/network_security_config.xml` je z S3 vyňat kvůli povinnému `cleartextTrafficPermitted="false"` (jinak by S3 padla na vlastní zákaz): u něj platí ostatní vzory S3 a atribut smí mít jen hodnotu `false`; podrobná pravidla NSC (M6) hlídá `kontrola-manifestu.sh` nad APK; **S4** plisty v `iosApp` jen jako XML v UTF-8 (binární nebo UTF-16 plist by grep neviděl). `git grep` běží bez `-I`, takže ho nevypne ani `.gitattributes` (`binary`, `-diff`). Exit 0 = v pořádku, 1 = porušení, 2 = chyba (git, prázdný rozsah pravidla, např. přejmenovaný modul). Detekt `ForbiddenImport` se nepoužívá (grep pokrývá i build soubory a plně kvalifikovaná jména; od blokujícího lintu ho lze doplnit jako druhou pojistku). **Zbytkové riziko:** Ktor v `shared`/`core` přes alias katalogu bez „ktor“ v názvu (např. bundle `libs.bundles.sit`) S1 nezachytí – import v kódu ale ano. Kontrolu může vypnout PR, který zároveň mění `tools/ci/**`, `.github/**` nebo `.gitattributes` – při review takové změny hlídat.
- **Kontrola zdrojů** (`tools/ci/kontrola-zdroju.sh`, blokující krok CI v jobu `jvm-android`): doplňuje kontroly podle cesty (K*, S*, P*, M10), které vyjímají testové sady podle názvu adresáře `<modul>/src/*Test`, `src/test`. **Z1** žádný sledovaný symlink ani gitlink/submodul (obsah symlinku `git grep` neprochází, Gradle ho zkompiluje; submodul `actions/checkout` nestahuje). **Z2** volání měnící zdrojové sady (`srcDir`, `srcDirs`, `setSrcDirs`, `srcFile`, `projectDir`, `setProjectDir`, `sourceSets.create/register/add/named/replace`, `maybeCreate`) ve všech `*.kts`, `*.gradle`, `buildSrc/`, `build-logic/` jen z allowlistu ve skriptu (soubor + celý řádek; dnes jen `jvmCommon` a `jvmCommonTest` v `core`/`eet`, autor 16. 12. 2026). **Z3** žádná sledovaná binárka (`.jar`, `.aar`, `.class`, `.dex`, `.so`, `.klib`, `.zip`, `.apk`, `.aab`) kromě `gradle/wrapper/gradle-wrapper.jar`. Exit 0/1/2 jako ostatní kontroly.
  - **Známé meze (bezpecak 16. 12. 2026, NÍZKÉ – vyžadují vědomou úpravu build skriptu, kterou hlídá review; neřeší se, rozhodnutí autora):** Z2 je textový vzor, takže ho obejde jiné API přidávající zdroje do produkční kompilace – nová sada uvnitř bloku `sourceSets { create(…)/by creating }` + `dependsOn`, `kotlin.source(…)`, `tasks.withType<KotlinCompile> { source(…) }`, `androidComponents { onVariants { sources…addStaticSourceDirectory } }`, `apply(from = "x.txt")` (Groovy s jinou příponou), plugin v `includeBuild`, vnořený modul `include(":a:b")` (M10 a P1 vidí jen `<modul>/src/`), reflexe. Z3 zná jen vyjmenované přípony. Robustní náhrada Z2 = úloha Gradle v CI, která vypíše skutečné zdrojové adresáře produkčních kompilací a porovná je se seznamem (samostatný úkol před releasem, `12`). Parser výpisu aapt2 (`kontrola-manifestu.py`) je ověřený jen na tvarech z vlastních debug/release APK; jiný tvar řádku nebo hodnoty skončí exit 2 (fail-closed) a gramatika se rozšíří.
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
- **Skutečně plné úložiště (`AndroidPlneUlozisteTest`), jen na emulátoru, nikdy na telefonu:** test opravdu zaplní `/data` výplňovým souborem, takže po dobu běhu nemají místo ani ostatní aplikace; výplň na konci smaže. Bez argumentu se přeskočí. `ANDROID_SERIAL` omezí běh na emulátor, jinak úloha běží na všech připojených zařízeních:
  ```bash
  ANDROID_SERIAL=emulator-5554 tools/claude/gradle.sh :core:connectedAndroidDeviceTest --rerun \
    -Pandroid.testInstrumentationRunnerArguments.plneUloziste=1 \
    -Pandroid.testInstrumentationRunnerArguments.class=cz.ok3nko.pokladna.core.db.AndroidPlneUlozisteTest
  ```
  Kdyby běh spadl (zabitý proces) a výplň zůstala, smaže ji odinstalace testovacího balíčku nebo vymazání dat emulátoru.

Skript (`tools/claude/gradle.sh`):
- pouští Gradle **bez `-q`** (s `-q` Gradle u selhaného testu nevypíše název ani assert) a plný log ukládá do vlastního souboru `build/gradle-logs/g-XXXXXX` – souběžné běhy agentů si ho nepřepisují;
- vrací a vypíše exit kód Gradlu (roura přes `tail` by ho zamaskovala);
- vypíše příčinu chyby (`* What went wrong` s kontextem), chyby kompilace a selhané testy;
- vypíše stav testovacích úloh – **`FROM-CACHE` nebo `UP-TO-DATE` znamená, že testy tímto během neběžely**; pro nový běh `--rerun`;
- sečte výsledky z JUnit XML vzniklých tímto během (testy, přeskočeno, selhalo, chyby), vypíše testy, které se samy přeskočily výpisem „PŘESKOČENO“ (projdou, ale nic neověří), a řádky „OVĚŘENO …“;
- při volném místě pod 20 GB na začátku vypíše varování (build nezastaví); úklid worktrees: `15`, Pravidla a úskalí.

Plný log a HTML reporty (`*/build/reports/tests/`) otevírat jen při ladění konkrétní chyby. Bez skriptu (ručně) stačí `./gradlew <úloha>`.

### Ověřovací skripty (Python)

```bash
.venv/bin/python tools/eet-verify/verify_template.py docs/zdroje/oficialni eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetXml.kt
.venv/bin/python tools/eet-verify/verify_fs_samples.py docs/zdroje/oficialni
.venv/bin/python tools/eet-verify/verify_sha256.py eet/src/commonMain/kotlin/cz/ok3nko/eet/crypto/Sha256.kt
.venv/bin/python tools/eet-verify/verify_prague_time.py
.venv/bin/python tools/eet-verify/verify_envelope.py eet/build/eet-verify/obalka.xml   # obálku vytvoří :eet:jvmTest (test příprava s .p12); návratový kód 0 = OK, 1 = ověření selhalo, 2 = vadná struktura/vstup
```

Změna šablon v `EetXml` musí projít `verify_template.py` (a `GoldenTest`, `SignatureJvmTest`).

### Ikony iOS

```bash
.venv/bin/python tools/ikony/generuj_ikony_ios.py              # přepíše PNG v Assets.xcassets
.venv/bin/python tools/ikony/generuj_ikony_ios.py --kontrola   # jen porovná PNG s vektory Androidu
```

- Zdrojem jsou vektory adaptivní ikony Androidu (`ic_launcher_background`, `ic_launcher_foreground`); PNG se ručně neupravují. Po změně vektorů skript spustit a výsledek commitnout. Jen standardní knihovna, CI ho nespouští.
- Release = `AppIcon` (z `main`), Debug = `AppIconTest` (z `debug`, červené pozadí); sadu vybírá `ASSETCATALOG_COMPILER_APPICON_NAME` podle konfigurace.
- Výřez je středových 72 dp ze 108 dp, tedy totéž, co ukazuje launcher Androidu. PNG nemají alfa kanál (vyžaduje App Store).
- Vlastní tmavá a tónovaná varianta (iOS 18+) zatím není, odvozuje ji systém.

### Ověření závislostí (verification-metadata)

Soubor `gradle/verification-metadata.xml` (v repu) obsahuje sha256 všech závislostí a pluginů. Platí **lokálně i v CI, strict**: neznámý nebo změněný artefakt shodí build. Konfigurace: jen `sha256` (`verify-signatures=false`, bez PGP; pro kritické skupiny přehodnotit před 1.0), `verify-metadata=true`, `trusted-artifacts` jen `-sources`/`-javadoc` (kvůli IDE). Důvěra = stav artefaktu při prvním zápisu; pozdější změna obsahu stejné verze se odhalí. Verifikace nepokrývá, co jde mimo Gradle resolution: Konan LLVM/sysroot (download.jetbrains.com), JDK, Android SDK.

**Kdy přegenerovat:**
- nová nebo změněná závislost či plugin (`gradle/libs.versions.toml`, build skripty), **i změna typu závislosti bez nové knihovny** (`api` → `implementation`, přesun mezi source sety): změní se rozlišení verzí v jiných modulech (příklad: Ktor v `eet` jako `implementation` → `core` resolvuje kotlinx-io 0.8.0 místo 0.9.0);
- nová Gradle úloha v CI: přidat ji do polí `ULOHY_*` v `tools/verification-metadata.sh` (udržovat shodně s `ci.yml`), jednorázově lze předat jako argument (jen úlohy běžící i na Linuxu – argument jde do obou kroků; úlohy jen pro macOS/iOS patří do `ULOHY_IOS`);
- rebase na `main`, kde se metadata změnila (viz níže);
- Renovate PR s červeným CI (Renovate přegeneruje jen úlohou `dependencies` kořenového projektu na Linuxu s `--dependency-verification lenient`, a to jen když má hostovaná App povolené spouštění wrapperu; závislosti modulů, iOS a aapt2 proto obvykle chybí).

```bash
tools/verification-metadata.sh               # výchozí: macOS + Docker linux/amd64
tools/verification-metadata.sh --jen-docker  # jen Docker + kontrola (první krok u Renovate PR)
tools/verification-metadata.sh --no-docker   # jen nouzově
tools/verification-metadata.sh --prune       # úklid starých verzí, zřídka
tools/verification-metadata.sh :modul:uloha  # další úlohy (jen názvy úloh, přepínače Gradlu skript odmítne)
tools/verification-metadata.sh --help
```

- **Výchozí běh:** (1) macOS: `--write-verification-metadata sha256` nad úlohami všech jobů CI (jvm-android, ios, lint) a lokálními úlohami mimo CI (`ULOHY_LOKALNI`: `:androidApp:lintDebug`, `:core:assembleAndroidDeviceTest` – Android lint a APK instrumentovaných testů resolvují vlastní artefakty; do kontejneru se neposílají), vždy `--rerun-tasks`; (2) Linux amd64 v Dockeru nad čistou kopií `git ls-files` (bez bind mountů, `docker cp` tam i zpět, ven jen metadata; kopie se kontroluje stejným seznamem zakázaných cest jako hooky – `tools/git-hooks/zakazane-cesty.sh`): úlohy jobů jvm-android a lint; (3) kontrola: blok `<configuration>` musí být přesně povolená konfigurace (`KONFIGURACE` ve skriptu), žádný existující sha256 se nesmí změnit ani zmizet, žádné `also-trust`/`trusted-key`/`ignored-key`/`pgp`, počet extrahovaných checksumů musí sedět (změna formátu souboru kontrolu nevyřadí); vypíše nové komponenty; (4) ověřovací běh strict bez zápisu – **jen macOS**, Linux ověří až CI. Při porušení nebo jakémkoli selhání skript vrátí původní soubor. Zápis je přírůstkový. Docker se ověří (a image stáhne) před krokem 1. Pod emulací trvá krok 2 cca 20–40 min; **jen jeden Docker běh naráz** (souběžné emulace amd64 se navzájem zpomalují na dvojnásobek a víc).
- Linux potřebuje navíc `aapt2-…-linux.jar` a `kotlin-native-prebuilt-…-linux-x86_64.tar.gz`; iOS build z Xcode (`:shared:embedAndSignAppleFrameworkForXcode`) potřebuje úlohy `…ResolveResourcesFromDependencies` (jsou ve skriptu).
- **`--no-docker`:** Linuxové artefakty se nedoplní; checksum z výpisu selhaného CI = přijetí bez ověření, uvést v PR.
- **`--prune`:** vyprázdní `<components>` a vygeneruje znovu (znovu-TOFU všeho); zbylé checksumy se porovnají s původním souborem.
- **Režim zápisu** (krok 1 i 2) sám na nesouhlas checksumu nepadá: artefakt z poškozené cache se spustí dřív, než ho krok 3 odhalí (zbytkové riziko TOFU).
- **Docker image** skriptu je připnutý na digest (`IMAGE` ve skriptu), Renovate ho neaktualizuje: obnovovat ručně (`docker buildx imagetools inspect eclipse-temurin:17-jdk`).

**Konflikt v metadatech při rebase na `main`:** při `git rebase main` je `--ours` = `main` (`--theirs` = přenášený commit; při `git merge main` je to obráceně). Během rebase skript nespouštět (soubor je nesloučený a konflikt se může opakovat u každého commitu):

```bash
git checkout --ours gradle/verification-metadata.xml   # verze z main (u každého konfliktního commitu)
git add gradle/verification-metadata.xml && git rebase --continue
# po dokončení rebase, jen když větev přidává nebo mění závislosti či úlohy CI:
tools/verification-metadata.sh                         # přírůstkově doplní jen nové artefakty větve
git diff gradle/verification-metadata.xml              # jen očekávané přírůstky
git commit -m "chore(build): přegenerovat verification-metadata" gradle/verification-metadata.xml
```

**Renovate PR:** (1) projít diff PR (jen očekávané skupiny a verze, žádné nečekané změny v `ci.yml`, build skriptech nebo `renovate.json5`); (2) `git switch <větev Renovate>` → `tools/verification-metadata.sh --jen-docker` – nový kód poběží jen v kontejneru, skript vypíše nové komponenty; smí přibýt jen nové verze aktualizované skupiny, nečekaná skupina nebo tranzitivní závislost = zastavit a prověřit; (3) teprve pak plný běh `tools/verification-metadata.sh` (macOS doplní iOS a lokální úlohy; nový kód tím poběží na stroji s tajemstvími); (4) kontrola diffu → commit → push (dělá řídicí session po souhlasu autora). Automerge je vypnutý, každý PR se kontroluje ručně.

**Experiment bez metadat:** `./gradlew … --dependency-verification lenient` jen lokálně; nikdy do CI, skriptů ani `gradle.properties`.

### Lint: ktlint a detekt

```bash
./gradlew ktlintCheck              # formát Kotlinu (ktlint 1.8.0, styl intellij_idea z .editorconfig); nálezy shodí build
./gradlew detekt                   # statická analýza (detekt 2.0.0-alpha.6, light mode, baseline); nové nálezy shodí build
./gradlew ktlintCheck detekt -Plint.strict=false  # jen lokálně: nálezy jako varování (např. rozpracovaná větev)
./gradlew detektBaseline           # přegenerovat config/detekt/baseline.xml (jen po aktualizaci detektu; pak viz „Baseline a eet“)
./gradlew ktlintFormat             # oprava formátu ve vlastních změněných souborech; výstup projít (viz „Známé chyby ktlintFormat“)
```

- **Reporty:** `build/reports/ktlint/` (`ktlint.txt`, `ktlint-summary.txt` – počty podle pravidel, `ktlint.sarif`), `build/reports/detekt/` (`detekt.html`, `.md`, `.sarif`, `.xml`). V CI job `lint`: souhrn v Job Summary, reporty jako artefakt `reports-lint` (7 dní).
- **Rozsah:** ktlint `*/src/**/*.kt` a skripty `*.gradle.kts` (bez `build/`, `EetXml.kt` – kanonické šablony exc-c14n – a `vzory/` – golden data FS); detekt `eet/src`, `core/src`, `shared/src`, `androidApp/src`. Konfigurace: `.editorconfig` (sekce `[*.{kt,kts}]`), `config/detekt/detekt.yml` (jen odchylky od výchozí konfigurace).
- **Blokující režim** (`lintStrictDefault = true` v kořenovém `build.gradle.kts`, od PR „lint-strict“ po #41): nálezy ktlintu a nové nálezy detektu (mimo baseline) build i job `lint` v CI shodí; pád nástroje také (detekt exit 1 nebo 3 = chyba nebo neplatná konfigurace; ktlint exit 1 bez nálezů v reportu, nečitelný soubor nebo interní chyba pravidla; nevyřešená závislost). `-Plint.strict=false` nálezy jen vypíše jako varování s počtem a odkazem na report – jen lokálně, nikdy v CI ani skriptech. CI předává `-Plint.strict=true` explicitně, takže blokování nevypne ani změna výchozí hodnoty nebo `gradle.properties` v PR. Dřívější fáze A (neblokující) skončila.
- **Nový nález detektu** se řeší v kódu; jinak `@Suppress("Pravidlo")` co nejúžeji (parametr `catch`, výraz nebo deklarace, ne celá třída či soubor) s komentářem proč. Do baseline se nové nálezy nepřidávají (`detektBaseline` jen po aktualizaci detektu, kdy se mění signatury). Výjimka: přegenerování při přechodu do blokujícího režimu (PR „lint-strict“, 242 → 303 položek) jednorázově převzalo i nálezy kódu přidaného od minulé baseline (`core` PR 2a–2c, `eet` PR 3b/3c), mimo zakázané položky z `eet` (viz níže). Diff `config/detekt/baseline.xml` se v review hlídá stejně přísně jako kód.
- **Známé chyby `ktlintFormat` (1.8.0)** – výstup vždy projít: (1) maže první doslovný znak U+FEFF (BOM) v souboru, i uvnitř řetězce → v literálech psát escape `﻿`; (2) koncový komentář větve `when` přesune za vloženou prázdnou řádku, takže visí u následující větve → komentář psát na samostatný řádek nad podmínku větve; (3) u dlouhého řádku zalamuje i výrazy uvnitř `${…}` a podmínky `if (…)`, které by se po doplnění `{}` vešly na jeden řádek → vrátit ručně.
- **Proč CLI přes `JavaExec`, ne Gradle pluginy:** detekt 2.0 je zatím alpha; jeho plugin (i ktlint pluginy třetích stran) by na classpath buildscriptu přinesl vlastní Kotlin a závislosti vedle KGP a AGP. CLI běží v samostatném JVM s vlastní konfigurací (`ktlintCli`, `detektCli`), classpath buildscriptu se nemění (`./gradlew buildEnvironment`). ktlint-cli publikuje i fat jar (varianta `shadowed`) – konfigurace proto vyžaduje `Bundling.EXTERNAL`.
- **Verze:** detekt `2.0.0-alpha.6` (tabulka kompatibility Gradle 9.6.1 / Kotlin 2.4.10; `kotlin-compiler` má „strictly“ 2.4.10 – běží v samostatném JVM přes `detektCli`, na Kotlin projektu (2.4.21) nemá vliv) → po vydání stabilní 2.0.0 přejít. ktlint `1.8.0` (2.0.0 má novou group, zatím příliš čerstvá). Aktualizace jen ručně (Renovate skupina „Lint (detekt, ktlint)“, bez automerge, 14 dní); po aktualizaci přegenerovat `gradle/verification-metadata.xml` (Renovate ho pro tyto úlohy nepřegeneruje; viz „Ověření závislostí“ výše) a ověřit `./gradlew detekt` (neznámé klíče konfigurace detekt odmítne).
- **Baseline:** detekt páruje nálezy podle signatury (pravidlo, soubor, deklarace; u některých pravidel i text výrazu, např. `ComplexCondition`), ne podle řádků – posun kódu baseline nerozbije, úprava výrazu nález znovu vyvolá. ktlint baseline nemá; jeho nálezy odstraní jednorázový `ktlintFormat`.
- **Baseline a `eet`/`core`:** v baseline nesmí být nálezy `TooGenericExceptionCaught`, `SwallowedException` a `ForbiddenComment` z `eet/` ani z `core/src/*Main`. Signatura je hrubá (`třída$e: Exception`), takže by potichu potlačila i nový `catch` ve stejné třídě, který spolkne `CancellationException`, chybu podpisu (klasifikace R20) nebo chybu DB či trezoru (fronta EET v `PokladnaCore`). Záměrné obecné `catch` mají `@Suppress` přímo na parametru – `catch (@Suppress("TooGenericExceptionCaught") e: Exception)` – s komentářem proč, pokud ho kód kolem ještě nemá; detekt tak potlačí jen ten jeden `catch`. `eet`: P12Loader ×3 platformy, `EetPriprava`, `ChranenySigner`, `KtorEetOdesilac`, `EetResponseParser` (review `kontrolor-eet` a `bezpecak`, PR „lint-strict“). `core`: `PokladnaCore`, `BranaDb`, `DriverFactory`, `OtevreniDb`, `Priznak`, `Snimkovac`, `SpravaSchematu`, `BezpecnyTrezor`, `CteniZarizeni`, `CteciSpojeni*` (review `oponent` a `bezpecak`, PR „core-suppress“), `log/*` (PR „lint-uklid“). `@Suppress` na funkci nebo třídě se pro tato pravidla nepoužívá (skryl by i další `catch` v ní). Jméno proměnné výjimku nedává: `allowedExceptionNameRegex` je v `config/detekt/detekt.yml` vypnutý, takže i `catch (_: Exception)` nebo `catch (ignored: …)` potřebuje `@Suppress` na parametru (platí v celém repu, i v testech). Nový záměrný `catch` v těchto modulech dostane `@Suppress` stejně, v review se posoudí. Po každém `detektBaseline` z baseline odstranit případné nové položky těchto pravidel z `eet/` a `core/src/*Main` a vyřešit je stejně nebo v kódu (u `eet` po review `kontrolor-eet`). Zákaz položek v baseline neplatí pro testy a `shared`.
- **Nečitelný soubor** (chyba syntaxe) hlásí jen ktlint jako pád; detekt v light mode ho tiše přeskočí (zachytí ho i kompilace v ostatních jobech).
- **`EetXml.kt` a `vzory/` jsou z formátování vyloučené trvale** – platí i pro přeformátování v IDE.
- **Přechod do blokujícího režimu** (body 1–4 hotové 14. 12. 2026):
  1. ✅ samostatný PR s jednorázovým `./gradlew ktlintFormat` a ručními opravami (#41);
  2. ✅ `kontrolor-eet` ověřil, že v `eet` jde jen o formátování a že se nezměnil žádný řetězcový literál; prošly `GoldenTest`, `SignatureJvmTest` a `verify_template.py` (#41);
  3. ✅ SHA squash commitu #41 v `.git-blame-ignore-revs` (lokálně `git config blame.ignoreRevsFile`, oddíl „Jednorázově v klonu“);
  4. ✅ `lintStrictDefault = true`, baseline detektu přegenerovaná (PR „lint-strict“);
  5. autor přidá kontroly `lint` a `pr-title` mezi povinné v rulesetu `main` (`14`, kap. 3 a 5).
- **Další čistě formátovací commit** (např. po změně `.editorconfig` nebo aktualizaci ktlintu): samostatný PR jako #41, po squash merge přidat jeho SHA do `.git-blame-ignore-revs`.
- **Zprávy commitů:** hook `tools/git-hooks/commit-msg` kontroluje Conventional Commits (stejný regex jako workflow `pr-title`, pravidla v `CONTRIBUTING.md`). Aktivuje ho stejný `core.hooksPath` jako ostatní hooky (sdílený `.git/config`, absolutní cesta na `tools/git-hooks` hlavní kopie, oddíl „Jednorázově v klonu“ výše), takže platí ve všech worktree v podobě, kterou má hlavní kopie na `main`.

### Modul `shared` (UI základ)

```bash
tools/claude/gradle.sh :shared:testAndroidHostTest :shared:iosSimulatorArm64Test --rerun   # commonTest na JVM hostu i iOS simulátoru
tools/claude/gradle.sh :shared:linkDebugFrameworkIosSimulatorArm64                          # iOS framework
tools/claude/gradle.sh :shared:connectedAndroidDeviceTest                                    # zařízení: i celý tok ročního mazání
# Celý tok ročního mazání nad skutečným core (docs/48 kap. 19): iOS simulátor lokálně, Android jen na zařízení.
tools/claude/gradle.sh :androidApp:dependencies --configuration debugRuntimeClasspath      # graf závislostí Androidu
```

- Bez `jvm()` targetu: testy `commonTest` běží v `androidHostTest` (`withHostTest {}`) a na iOS simulátoru; bez UI testů na hostu (vyžadovaly by Robolectric).
- Compose resources: `shared/src/commonMain/composeResources/values/` = čeština (výchozí sada), třída `cz.ok3nko.pokladna.resources.Res` (internal). V `android {}` musí zůstat `androidResources { enable = true }`, jinak texty v APK chybí.
- Koin startuje jednou za proces: Android `PokladnaApplication.onCreate` → `startPokladnaDi(app)`, iOS `iOSApp.init()` → `PokladnaDi_iosKt.startPokladnaDi()`. V testech jen `koinApplication {}`.
- Na Androidu `koin-compose-viewmodel` tranzitivně táhne `koin-android` (+ appcompat, fragment-ktx, androidx lifecycle 2.10.x); na iOS je lifecycle 2.9.6. Přijato (12. 12. 2026), verze hlídá Renovate ve skupině Kotlin + CMP bez automerge.
- Diagnostika (spike) je v navigaci jen v ladicím sestavení (Android `FLAG_DEBUGGABLE`, iOS `Platform.isDebugBinary`), v release trasa v grafu neexistuje (R22). Ruční ověření release: tlačítko chybí a `adb shell am start -n cz.ok3nko.pokladna/cz.ok3nko.pokladna.MainActivity --eia android-support-nav:controller:deepLinkIds 0,-749578250` zůstane na Domů.

### Logování

Kermit, rotační lokální log, žádná telemetrie. Kód: `core/…/core/log/` (logika, bez globálního stavu), `shared/…/pokladna/log/` (inicializace a sdílení).

- **Inicializace:** `inicializujLogovani(kontext)` (Android) / `inicializujLogovani()` (iOS) v `shared` vrátí jedinou `Logovani` (idempotentní; s jinými parametry `IllegalStateException`). Volá ji jako první krok `startPokladnaDi` (Android `PokladnaApplication.onCreate`, iOS `iOSApp.init()`), tedy před startem Koinu; `Logovani` a `Logger` jsou v platformním modulu Koinu. Globální Kermit dostane stejné writery jen jako pojistku.
- **Kde jsou soubory:** Android `noBackupFilesDir/logs` (mimo zálohu i přenos), iOS `Application Support/logs` (vyloučeno ze zálohy při každém startu, ochrana `CompleteUntilFirstUserAuthentication`). Soubory `pokladna.log`, `pokladna-1.log`, …
- **Rotace:** 5 souborů × 512 kB (≤ 2,5 MB).
- **Úrovně:** debug od Verbose + Logcat/OSLog; release od Info, **jen soubor**, žádný platformní writer. Debug se pozná podle `FLAG_DEBUGGABLE` / `Platform.isDebugBinary`.
- **Zobrazení na Androidu** (debug má `applicationIdSuffix = ".debug"`; `run-as` jen u debuggable):
  ```bash
  adb shell run-as cz.ok3nko.pokladna.debug ls -l no_backup/logs
  adb shell run-as cz.ok3nko.pokladna.debug cat no_backup/logs/pokladna.log
  ```
- **Redakce** (`RedakceLogWriter`, před zápisem i při exportu): skrývá XML do konce řádku (`<xml odstraněno>`), PEM, base64 ≥ 64 znaků, e-mail, IBAN, číslo účtu, EIČ/DIČ, rodné číslo s lomítkem, hodnoty za `heslo`/`password`/`pin`/`token`/`secret`/`klíč`; escapuje řídicí a bidi znaky, ořezává zprávu (8 kB) a stacktrace (16 kB, řádky s předponou `\t| `). **Ponechává** `porad_cis`, `trzba.id`, UUID, BKP, FIK/POK, `X-Global-Transaction-Id`, hex otisky, kódy chyb, HTTP status, částky a časy. Log tedy obsahuje čísla účtenek, částky a časy.
- **Export:** `Logovani.pripravExport` zapíše `pokladna-log-<UTC čas>.txt` do `cacheDir/export-logu` (Android) / `NSTemporaryDirectory()/export-logu` (iOS), s hlavičkou (verze, OS, model, prostředí, pásmo), každý řádek znovu redigovaný (nová pravidla platí i pro staré logy). Zápis přes `.tmp` + atomické přejmenování. Úklid maže jen `pokladna-log-*.txt` starší 24 h (nejnovější zůstane), při startu a před exportem. Sdílení: `FileKit.shareFile`; `filekit_file_paths.xml` zpřístupňuje jen `cache/export-logu/`.
- **Best-effort:** zápis je neblokující (fronta 256 zpráv, při přetečení se zprávy zahazují a počítají – počet je v hlavičce exportu); při ukončení procesu se poslední zprávy mohou ztratit. `kermit-io` při `IOException` jen vypíše `println` na standardní výstup (v release tedy i do Logcatu, bez obsahu zprávy). Pravdou je DB, ne log. Selhání souborů aplikaci neshodí (`Logovani.problemy`; bez souboru se v release neloguje nic).
- **Pravidla pro kód:** nelogovat citlivé (hesla, klíče, PIN, e-maily zákazníků, celé XML/PEM) – redakce je pojistka, ne omluva. Používat **předanou instanci `Logger`** (konstruktorem), ne globální `Logger`/`Logger.Companion`. Výjimky logovat přes `logger.w/e(throwable)`; `CancellationException` není chyba (kromě `TimeoutCancellationException`).

### Pojistka prostředí (`27`)

Skripty: `tools/ci/kontrola-prostredi.sh [--samotest]` (zdroje, P1–P7) a `tools/release/check-apk-prostredi.sh` (APK; viz příkazy níže).

- **iOS testovací binárka:** `iosSimulatorArm64Test` běží jako testovací `.kexe`, ne jako aplikace: `isDebugBinary=true`, `bundleIdentifier=null` → pojistka vyhodnotí **P3** (`Zablokovano`); `VstupyPojistkyIosTest` tvrdí jen `ladiciBinarka == true` a blokaci. Release testovací binárka: `isDebugBinary=false`, s `-g` `true` (v CI není, `27` kap. 4.4 a).
- **Ruční checklist** (`27` kap. 4.5). Release se ručně testuje **jen na zařízení bez produkčního onboardingu a jen dokud platí B-2**.
  - Android: debug APK → Domů s diagnostikou; release APK → Domů bez diagnostiky.
  - **P5** (dočasná lokální větev, nikdy merge): Android release s `isDebuggable = true` / iOS release s `-g` ve `freeCompilerArgs` a Run v Release → chybová obrazovka. Ověřit: sdílení logu na zařízení funguje a log obsahuje řádek pojistky, **nežádá se BLE oprávnění**, **nevznikne DB** (Android `adb shell run-as <id> ls no_backup`/`files`, iOS Xcode → Download Container).
  - **P6** (dočasně): Android natvrdo přepsaný vstup adaptéru (`ladiciBinarka = false` v debug); iOS `kotlin.envOverride.CONFIGURATION=Release` při Debug nebo přepsaný vstup adaptéru → chybová obrazovka, bez DB.
  - iOS: Run (Debug) → Domů; Run se schématem Release → chybová obrazovka P11 na iPhonu, P9 na simulátoru, bez DB (`54` kap. 4.3); TestFlight build → Domů, v logu `instalace=OBCHOD`.
- **Kontrola zálohy na počítači** (`41` kap. 4.2; záloha je nešifrovaný ZIP, dočasný adresář obsahuje data, proto ho nakonec smazat):

  ```bash
  d=$(mktemp -d) && unzip -q ZALOHA.zip -d "$d" && cat "$d/manifest.txt"
  shasum -a 256 "$d/pokladna.db"                    # = db_sha256 v manifestu
  sqlite3 -readonly "$d/pokladna.db" "PRAGMA integrity_check; SELECT count(*) FROM trzba; SELECT porad_cis FROM trzba ORDER BY id DESC LIMIT 1;"
  rm -r "$d"                                        # dočasný adresář obsahuje nezašifrovaná data
  ```

  Počet tržeb a poslední číslo účtenky porovnat s Historií v aplikaci (výstup z `sqlite3` si poznamenat před smazáním adresáře). Ruční checklist zálohy (emulátor, PLAYGROUND): uložení do Stažených a na Disk, sdílení e-mailem a karta „Dorazila záloha…?“, zrušení výběru, „Neuchovávat aktivity“ během výběru i zápisu, nabídka „Zálohovat teď?“ po uzávěrce (Uložit, Poslat, Teď ne), tmavý režim a písmo 130 %. Instrumentační test celého toku nad MediaStore: `./gradlew :shared:connectedAndroidDeviceTest` (třída `ZalohaTokAndroidTest`).
- **Ruční checklist EX1** (`40` kap. 8, emulátor, PLAYGROUND; připomenutí jen PRODUKCE se ručně ověřit nedá): uložení do Stažených a na Disk (je-li účet); zrušení výběru; přepsání existujícího souboru kratším; „Neuchovávat aktivity“ během výběru a během ověření (→ „Uložení se nedokončilo“); sdílení do Gmailu a Disku a karta „Uložili jste soubor mimo telefon?“; úklid kopie po 24 h; otevření CSV v Excelu, LibreOffice a Numbers; tmavý režim a písmo 130 %. Instrumentační testy: `./gradlew :shared:connectedAndroidDeviceTest` (AVD API 31, třída `SouboryExportuAndroidTest`). Export na iOS se nenabízí (stub).

### Release build a kontrola verze

Podrobný postup, Keychain a pravidla: `21`. Release skript spouští **jen autor ve vlastním terminálu**, nikdy Claude Code ani `tools/claude/gradle.sh`; hesla se neexportují (skript je bere z Keychain).

```bash
tools/release/check-version.sh               # jen version.properties a project.pbxproj
tools/release/check-version.sh --android androidApp/build/outputs/apk/release/output-metadata.json
tools/release/check-version.sh --ios build/xcode-dd/Build/Products/Debug-iphonesimulator/Pokladna.app   # po xcodebuild výše
tools/release/check-apk-prostredi.sh --samotest        # logika nad falešným aapt2
tools/release/check-apk-prostredi.sh --debug-metadata androidApp/build/outputs/apk/debug/output-metadata.json --release-metadata androidApp/build/outputs/apk/release/output-metadata.json   # ID + debuggable (docs/27 kap. 4.4); i cesta k APK; potřebuje aapt2
tools/release/build-release.sh               # jen autor: build/release/pokladna-X.Y.Z.aab/.apk, tag vX.Y.Z na HEAD
./gradlew :androidApp:assembleRelease        # nepodepsaný release (bez hesel; cesta a alias nevadí; tak i v CI)
```

### Zkušební režim (`45`)

Zkoušku nabízí jen release sestavení (v ladicím sestavení se nespustí, pojistka P7). Na emulátoru se proto release APK podepíše ladicím klíčem `~/.android/debug.keystore` (alias `androiddebugkey`, veřejné výchozí heslo), ne klíčem autora: `:androidApp:assembleRelease` s vlastnostmi Gradle `android.injected.signing.*` (soubor, alias a obě hesla). Hesla se do dokumentů ani skriptů nezapisují (hlídá `pre-commit`).

Vstup: rozcestník na první obrazovce nebo Nastavení → Zkušební režim; průchod a výsledky `45` kap. 5. Na zařízení s ostrou evidencí (Motorola) zkoušku nespouštět při čekajících ostrých tržbách.

## Ostatní

- Git: `brew install git` nebo Command Line Tools.
- Claude Code: podle aktuálního návodu na docs.claude.com.
