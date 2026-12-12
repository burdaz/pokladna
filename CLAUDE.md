# CLAUDE.md – Stánková pokladna

Open-source pokladna pro prodejce ve stánku (**Android + iPhone**) s evidencí tržeb EET 2.0 (ČR, ostrý provoz od 1. 1. 2027). Soukromý projekt autora (ok3nko.cz), licence Apache-2.0.

## Komunikace

- Výstupy a dokumentace **česky**, texty jako `.md` v `docs/`.
- Autor je senior: stručně a věcně.
- **Otázka není pokyn.** Na dotaz odpovědět, ne implementovat. Při nejistotě se na konci zeptat, zda realizovat.
- Pro rozhodnutí se ptát aktivně: nabídnout varianty a označit doporučenou.

## Kde co je

- `docs/00-README.md`: rozcestník a klíčová zjištění. **Číst jako první.**
- `docs/06-zadani-produktu.md`: zadání (MVP, scénáře, datový model, rozhodnutí, otevřené otázky).
- `docs/08-volba-technologie.md`: ADR – Kotlin Multiplatform + Compose Multiplatform, omezení iOS.
- `docs/09-overovaci-prototypy.md`: stav ověřovacích prototypů (p12 + podpis, playground, BLE tisk), postup testů.
- `docs/10-vyber-tiskarny.md`: testovací tiskárna (GOOJPRT PT-210), GATT UUID tiskáren, tabulka výsledků testů tisku.
- `docs/12-plan-vyvoje.md`: **plán vývoje po fázích s checklistem – postupovat podle něj a odškrtávat.**
- `docs/13-zakladni-rozhodnuti.md`: **ADR – 25 základních rozhodnutí** (podpis, distribuce, prostředí FS podle buildu, moduly eet/core/shared, MVVM, Koin, navigace, texty, téma, logy, migrace, kvalita kódu, verzování).
- `docs/14-nastaveni-repozitare.md`: nastavení GitHubu, gitu a Claude Code (checklist).
- `docs/15-rizeni-agentu.md`: řídicí session, agenti (`.claude/agents/`), worktree, postup úkolu.
- `docs/11-vyvojove-prostredi.md`: co nainstalovat na macOS (Android Studio, SDK 37, JDK, Gradle, telefon, Python venv).
- `docs/01`–`05`: rozhraní EET, certifikáty, metodika, zákon 180/2026 Sb., průzkum trhu. `07` je historie (JVM prototyp).
- `docs/zdroje/`: oficiální dokumenty FS a testovací `.p12` s heslem. **Je v `.gitignore` a nesmí do gitu** (část TLP:AMBER).
- `tools/eet-verify/`: Python skripty (lxml, cryptography), které nezávisle ověřují c14n, podpis, SHA-256 a čas proti referencím.

## Moduly

| Modul | Typ | Obsah |
|---|---|---|
| `eet` | KMP knihovna (android, iosArm64, iosSimulatorArm64, jvm) | model (haléře, epoch s), `PragueTime`, `EetFormat`, `EetXml` (kanonická serializace), `Sha256` (čistý Kotlin), `MiniXml` + `EetResponseParser`, `EetClient` (Ktor), `P12Loader` expect/actual, `FsVzory` (golden data) |
| `core` | (fáze 2) KMP knihovna bez Compose | doména a data: SQLDelight, fronta EET, číselná řada, model účtenky |
| `shared` | KMP + Compose MP, iOS framework `Shared` | `App()` – zatím diagnostická obrazovka (spike), `printing/EscPos`, `printing/BlePrinter` (Kable) |
| `androidApp` | Android app `cz.ok3nko.pokladna` | `MainActivity`, BLE oprávnění |
| `iosApp` | Xcode projekt (ze šablony JetBrains) | SwiftUI obal, `Info.plist` (Bluetooth), `Configuration/Config.xcconfig` (TEAM_ID) |

## Rozhodnutí (nepřehodnocovat bez důvodu)

- **Bez termínu:** do provozu až po dokončení a ověření; kvalita má přednost před rychlostí.
- **KMP + Compose Multiplatform**, Android 12+ (minSdk 31) a iOS 16+. Offline-first, **bez vlastního serveru**.
- **DB: SQLite přes SQLDelight 2.4.x** (schéma `.sq`, migrace `.sqm` od první verze, `verifyMigrations` v CI).
- **Základní rozhodnutí v `docs/13`** – stručně:
  - moduly `eet` (EET jádro) · `core` (doména + data, bez Compose, testy na JVM) · `shared` (Compose UI, ViewModely, tisk);
  - MVVM (ViewModel + `StateFlow`, jen Compose, jedna Activity); DI ručně v `eet`/`core`, Koin jen v `shared`; Navigation Compose;
  - texty jen v Compose resources (čeština); vlastní téma Material 3 (velká tlačítka, kontrast);
  - logy Kermit lokálně, **žádná telemetrie**, nelogovat hesla/klíče/e-maily;
  - **`debug` = playground, `release` = produkce** (playground v release jen ve skrytém vývojářském režimu); tržba se nikdy neodešle do jiného prostředí, než ve kterém vznikla;
  - ID `cz.ok3nko.pokladna` je konečné; vlastní podpisový keystore (nikdy do gitu);
  - ktlint + detekt v CI, větve + PR do `main`, Conventional Commits; SemVer 0.x, `versionCode = MAJOR*10000+MINOR*100+PATCH`;
  - veřejný repozitář, chráněný `main` (PR + zelené CI), Renovate, GitHub Issues + milník pro každou fázi;
  - SECURITY.md, CONTRIBUTING.md, PRIVACY.md (v repu), upozornění na odpovědnost v README i v aplikaci;
  - tržby uchovávat bez omezení + roční export; záloha nešifrovaná (bez klíče), verzovaný formát.
- Stack: Kotlin 2.4.10, Gradle 9.6.1, AGP 9.1.1, CMP 1.11.1, Ktor 3.5.1, Kable 0.46.0, FileKit 0.15.0 (viz `gradle/libs.versions.toml`).
- V `eet/commonMain` nepoužívat JVM API (`java.*`, `javax.*`) ani BigDecimal. Částky v haléřích (`Long`), čas v sekundách od epochy.
- Klíč certifikátu jen v zařízení: AndroidKeyStore / iOS Keychain (Secure Enclave RSA neumí). DB bez SQLCipher. `allowBackup=false`.
- Prodávající je **neplátce DPH**: žádné DPH v modelu. Účtenka jen na žádost (zákon o ochraně spotřebitele § 16).
- Číslo účtenky = `porad_cis` = VS v QR: 10 číslic `RRZNNNNNNN`, přidělí se při zobrazení QR.
- QR platba: tržba vzniká ručním „Zaplaceno“. Ověření v bance v1 není, později Air Bank přes notifikace (jen Android).
- Tisk: **BLE + ESC/POS**, účtenka rastrem (diakritika). iPhone neumí SPP bez MFi. BLE paket výchozí 20 B (větší jen po ověření tiskárny). E-mail v1 = sdílení PDF.

## EET – pravidla, která kód musí dodržet

- `<soap:Body>` a `<ds:SignedInfo>` se generují **přímo v kanonickém tvaru exc-c14n** (`EetXml`). Změna šablon musí projít `GoldenTest`, `SignatureJvmTest` a `tools/eet-verify/verify_template.py`.
- Podepisuje se jen Body. Žádný Timestamp ani WS-Addressing. Zpráva nejvýš 12 kB.
- `<v4:Data>` se serializuje jednou, uloží k tržbě a při opakování se **nemění**. Opakování = nové `uuid_zpravy`, nový `dat_odesl`, `prvni_zaslani=false`.
- Mezní doba odezvy ≥ 2 s (§ 19 ZoET). Doslat bezodkladně po obnovení spojení, nejpozději do 48 h, a pokračovat i po 48 h.
- Chyby −1 a 8 → opakovat později. 2, 3, 4, 6, 7 a SOAP Fault → odmítnuto, vyžaduje zásah. Varování nebrání přijetí.
- Podepisovat až při odeslání: certifikát musí být platný v okamžiku zpracování na serveru.

## Příkazy

```bash
# jednorázově v klonu: pre-commit hook
git config core.hooksPath tools/git-hooks

# jednorázově: wrapper (v prázdném adresáři – starší systémový Gradle neumí AGP 9), pak commitnout
mkdir /tmp/w && cd /tmp/w && gradle wrapper --gradle-version 9.6.1 && cp -R gradlew gradlew.bat gradle ~/git/eet/

./gradlew :eet:jvmTest                       # jádro EET na JVM (golden testy, podpis testovacím p12)
./gradlew :eet:iosSimulatorArm64Test         # totéž na iOS simulátoru
./gradlew :eet:allTests                      # všechny platformy
EET_PLAYGROUND=1 ./gradlew :eet:jvmTest --tests '*PlaygroundIT*'   # reálně na playground, jen z ČR
./gradlew :androidApp:installDebug
open iosApp/iosApp.xcodeproj                 # iOS: Team v Signing nebo TEAM_ID v Config.xcconfig

# Python – jednorázově venv a balíčky
python3 -m venv .venv
.venv/bin/pip install -r tools/eet-verify/requirements.txt

.venv/bin/python tools/eet-verify/verify_template.py docs/zdroje/oficialni eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetXml.kt
.venv/bin/python tools/eet-verify/verify_fs_samples.py docs/zdroje/oficialni
.venv/bin/python tools/eet-verify/verify_sha256.py eet/src/commonMain/kotlin/cz/ok3nko/eet/crypto/Sha256.kt
.venv/bin/python tools/eet-verify/verify_prague_time.py
```

**Python jen přes `.venv`** v kořeni repozitáře:
- nikdy `pip install` do systémového Pythonu ani `--break-system-packages`;
- skripty spouštět přímo `.venv/bin/python …` (bez `source activate`, každý příkaz běží ve vlastním shellu);
- nové balíčky přidávat do `tools/eet-verify/requirements.txt` a instalovat přes `.venv/bin/pip install -r …`;
- pokud `.venv` chybí, vytvořit ho podle příkazů výše. Adresář je v `.gitignore`.

Nastavení vývojového prostředí (Android Studio, SDK, JDK, telefon, Python): `docs/11-vyvojove-prostredi.md`.

Playground nepřijímá spojení z cloudových CI. Integrační testy pouštět lokálně.

## Stav a další kroky

Postupuje se podle `docs/12-plan-vyvoje.md` (fáze 1–6, checklist). Aktuálně **fáze 1**:
**KMP kód zatím nikdo nezkompiloval** (vznikl v sandboxu bez SDK, prošel statickým review). Nejdřív wrapper, `./gradlew :eet:jvmTest`, `PlaygroundIT`, `:eet:iosSimulatorArm64Test`, `:androidApp:assembleDebug`, Xcode build, pak ověřovací prototypy na zařízeních (`docs/09`).

## Řízení sessions a agentů

Podrobně `docs/15-rizeni-agentu.md`. Stručně:
- **Řídicí session** (hlavní kopie repa) plánuje podle `docs/12`, deleguje agentům, kontroluje výsledky, pouští testy před PR.
- **Agenti** v `.claude/agents/`: `architekt` (návrh/ADR, jen docs), `oponent` (kritický review, nic nemění), `koder` (implementace, **worktree**), `tester` (jen testy), `kontrolor-eet` (soulad s EET, nic nemění), `dokumentarista` (docs, CLAUDE.md, checklist), `badatel` (rešerše se zdroji, nic nemění), `designer` (UI, od fáze 4, **worktree**), `bezpecak` (model hrozeb nad návrhem + bezpečnostní review kódu, OWASP MASVS, nic nemění).
- **Autor vstupuje ve 3 bodech:** zadání → schválení návrhu (řídicí session na něj vždy počká) → push + PR. Rozsah postupu podle typu úkolu a příklady zadání: `docs/15`, „Pracovní postup autora“.
- **Postup úkolu:** architekt → oponent + bezpecak (model hrozeb) → schválení autorem → koder/designer → tester + kontrolor-eet → oponent + bezpecak (diff) → dokumentarista → autor push + PR.
- `bezpecak` je povinný u změn v `eet`, certifikátu a klíčích, ukládání dat a záloh, síti, oprávněních, nových závislostech a CI/Actions.
- Paralelní sessions jen pro nezávislé oblasti, každá ve vlastním worktree (`claude -w <oblast>`); do stejných souborů nikdy dva najednou.
- `.worktreeinclude` kopíruje do worktree `docs/zdroje/` a `local.properties`; `.venv` ve worktree vytvořit znovu. Před koncem session commitnout.

## Git

- **Claude Code smí commitovat, NIKDY pushovat.** Push, vytváření a merge PR dělá autor.
  - povoleno: `git status/diff/log/show/branch/switch/add/commit`;
  - zakázáno: `git push` (jakkoli, i `-C`, `--force`), `gh pr create/merge`, `gh release`, `gh repo edit`, `git reset --hard`, `git clean`, přepisování historie (`rebase`/`commit --amend` už pushnutých commitů, `filter-branch`).
- Práce ve větvích (`feat/…`, `fix/…`, `docs/…`), nikdy commit přímo do `main`. Conventional Commits (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`). Merge do `main` = squash přes PR se zeleným CI.
- Po dokončení práce shrnout: větev, commity, výsledky testů, co otestovat; autor pak `git push -u origin <větev>` a založí PR.
- **Shrnutí úkolu musí obsahovat sekci „Agenti“**: kteří agenti byli použiti, jejich hlavní závěry/nálezy a jak byly vyřešeny. U každého agenta, který měl být podle `docs/15` použit (zejména `oponent`, `bezpecak`, `kontrolor-eet`) a nebyl, uvést důvod vynechání. Bez této sekce není úkol hotový.
- **Nikdy necommitovat** `docs/zdroje/`, `*.p12`, keystore, hesla, `local.properties`. Hlídá to pre-commit hook (`tools/git-hooks/pre-commit`).
- Nečíst soubory s tajemstvími (`.p12`, `password*.txt`, keystore) – testy je používají přes Gradle, obsah nepatří do konverzace.
- Nastavení Claude Code pro projekt: `.claude/settings.json` (obsah v `docs/14-nastaveni-repozitare.md`); osobní `.claude/settings.local.json` je v `.gitignore`.
- Hosting: GitHub `burdaz/pokladna` (veřejné), CI v `.github/workflows/ci.yml` (JVM+Android na Ubuntu, iOS na macOS), Renovate (`.github/renovate.json5`).
