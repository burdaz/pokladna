# CLAUDE.md – Stánková pokladna

Open-source pokladna pro stánkaře (**Android + iPhone**) s EET 2.0 (ČR, ostrý provoz od 1. 1. 2027). Soukromý projekt autora (ok3nko.cz), Apache-2.0. **Plán a stav: `docs/12` – postupovat podle něj a odškrtávat.**

## Komunikace
- Česky; dokumentace jako `.md` v `docs/`. Autor je senior: stručně, věcně.
- **Otázka není pokyn:** odpovědět, neimplementovat; při nejistotě se na konci zeptat, zda realizovat.
- Rozhodnutí: aktivně se ptát, varianty + doporučená. **Každý dotaz na autora klást dialogem (nástroj `AskUserQuestion`)**, ne jen textem: otázka srozumitelná sama o sobě, 2–4 varianty, doporučená jako první s „(Recommended)“. Agenti (subagenti) otázky vrací řídicí/své session, ta je položí dialogem.

## Dokumenty (`docs/`)
- `00` rozcestník a klíčová zjištění – **číst první** · `17` **tahák pravidel EET** (rejstřík s odkazy do `01`–`04`)
- `01`–`05` rozhraní EET, certifikáty, metodika, zákon 180/2026 Sb., průzkum trhu · `07` historie (JVM prototyp)
- `06` zadání (MVP, scénáře, datový model, rozhodnutí, otevřené otázky) · `08` ADR technologie (KMP, omezení iOS)
- `09` ověřovací prototypy · `10` tiskárny (PT-210, GATT UUID, výsledky tisku)
- `11` vývojové prostředí, **všechny příkazy**, Python/venv · `12` plán a checklist · `13` ADR – 25 základních rozhodnutí
- `14` nastavení GitHubu, gitu, Claude Code, hosting a CI · `15` řízení agentů, postup úkolu, zásady úspory
- `16` **návrh modulu `core`** (schéma, fronta EET, blokace, číselná řada, prostředí, obnova DB; R1–R29) – zdroj pro `core` a technické detaily
- `18` **návrh parseru odpovědi FS** (PR 3a: `EetResult`, `NeplatnaOdpoved`, `SoapFault`, R28) · `19` transport EET (PR 3c, brána B-2) · `20` odesílání `EetOdesilac` (PR 3b) · `21` verzování, podpis a vydání · `22` otevření DB (PR 2b/2c) · `23` PreToolUse hook `bash-guard`
- `docs/zdroje/` oficiální podklady FS + testovací `.p12` s heslem – **v `.gitignore`, nikdy do gitu** (část TLP:AMBER)
- `tools/eet-verify/` nezávislé ověření c14n, podpisu, SHA-256 a času proti referencím (Python, lxml, cryptography)

## Moduly
| Modul | Typ | Obsah |
|---|---|---|
| `eet` | KMP (android, iosArm64, iosSimulatorArm64, jvm) | model (haléře, epoch s), `PragueTime`, `EetFormat`, `EetXml` (kanonická serializace), `Sha256` (čistý Kotlin), `MiniXml` + `EetResponseParser`, `EetOdesilac` (`priprav`/`odesli`, transport `posliSoap` – Ktor OkHttp/Darwin), `P12Loader` expect/actual, `FsVzory` (golden data) |
| `core` | KMP bez Compose (fáze 2) | doména a data podle `docs/16`: SQLDelight (schéma v1, DB pro každé prostředí), `log` (Kermit, redakce), fronta EET, číselná řada, model účtenky |
| `shared` | KMP + Compose MP, iOS framework `Shared` | MVVM, Koin, navigace, téma M3, `log`, `DiagnostikaScreen`, `printing/EscPos`, `printing/BlePrinter` (Kable) |
| `androidApp` / `iosApp` | aplikace `cz.ok3nko.pokladna` | `MainActivity`, BLE oprávnění / Xcode (šablona JetBrains), SwiftUI obal, `Info.plist`, `Config.xcconfig` (TEAM_ID) |

## Rozhodnutí (nepřehodnocovat bez důvodu; podrobně `docs/13`)
- Bez termínu: do provozu až po dokončení a ověření; kvalita před rychlostí.
- KMP + Compose MP, Android 12+ (minSdk 31), iOS 16+; offline-first, bez vlastního serveru.
- SQLite přes SQLDelight 2.4.x: `.sq`, migrace `.sqm` od první verze, `verifyMigrations` v CI.
- Moduly `eet` · `core` (bez Compose, testy na JVM) · `shared` (Compose UI, ViewModely, tisk). MVVM (ViewModel + `StateFlow`, jen Compose, jedna Activity); DI ručně v `eet`/`core`, Koin jen v `shared`; Navigation Compose.
- Texty jen v Compose resources (čeština); vlastní téma Material 3 (velká tlačítka, kontrast).
- Logy Kermit lokálně, **žádná telemetrie**, nelogovat hesla, klíče, e-maily.
- **`debug` = playground, `release` = produkce** (playground v release jen v dočasném skrytém vývojářském režimu: jen ověřovací zprávy, bez prodeje – R22); tržba se nikdy neodešle do jiného prostředí, než ve kterém vznikla.
- ID `cz.ok3nko.pokladna` je konečné; vlastní podpisový keystore, nikdy do gitu.
- ktlint + detekt v CI; SemVer 0.x, `versionCode = MAJOR*10000+MINOR*100+PATCH`.
- Veřejné repo, chráněný `main` (PR + zelené CI), Renovate, Issues + milník pro každou fázi; SECURITY.md, CONTRIBUTING.md, PRIVACY.md v repu; upozornění na odpovědnost v README i v aplikaci.
- Tržby bez omezení + roční export; záloha nešifrovaná (bez klíče), verzovaný formát.
- Stack: Kotlin 2.4.21, Gradle 9.6.1, AGP 9.1.1, CMP 1.11.1, Ktor 3.5.1, Kable 0.46.0, FileKit 0.15.0 (`gradle/libs.versions.toml`).
- V `eet/commonMain` žádné JVM API (`java.*`, `javax.*`, JVM-only funkce stdlib) ani BigDecimal; částky v haléřích (`Long`), čas v sekundách od epochy.
- Klíč certifikátu jen v AndroidKeyStore / iOS Keychain `AfterFirstUnlockThisDeviceOnly` (Secure Enclave RSA neumí); DB bez SQLCipher; `allowBackup=false` + `dataExtractionRules` vše vyloučit (cloud i přenos zařízení).
- **Neplátce DPH** (žádné DPH v modelu); účtenka jen na žádost (zákon o ochraně spotřebitele § 16).
- Číslo účtenky = `porad_cis` = VS v QR: 10 číslic `RRZNNNNNNN`, přidělí se při zobrazení QR. QR platba: tržba vzniká ručním „Zaplaceno“; ověření v bance v1 není (později Air Bank přes notifikace, jen Android).
- Tisk **BLE + ESC/POS**, účtenka rastrem (diakritika); iPhone neumí SPP bez MFi; BLE paket výchozí 20 B (větší jen po ověření tiskárny). E-mail v1 = sdílení PDF.

## EET – pravidla, která kód musí dodržet (rejstřík: `docs/17`)
- `<soap:Body>` a `<ds:SignedInfo>` **přímo v kanonickém tvaru exc-c14n** (`EetXml`); změna šablon musí projít `GoldenTest`, `SignatureJvmTest` a `verify_template.py`.
- Podepisuje se jen Body; žádný Timestamp ani WS-Addressing; zpráva nejvýš 12 kB.
- `<v4:Data>` se serializuje jednou, uloží k tržbě a při opakování se **nemění**. Opakování = nové `uuid_zpravy`, nový `dat_odesl`, `prvni_zaslani=false`.
- Mezní doba odezvy ≥ 2 s (§ 19 ZoET); doslat bezodkladně po obnovení spojení, nejpozději do 48 h, a pokračovat i po 48 h; upozornění na tržbu bez POK od 24 h (R7).
- Chyby −1, 8 a SOAP Fault `Server`/`Receiver` → opakovat později; 2, 3, 6, 7, jiný kladný kód a Fault `Client`/`Sender`/nerozpoznaný → odmítnuto, zásah (R20); kód 4 → tržba čeká, odesílání blokované do změny certifikátu nebo zásahu (R17); varování nebrání přijetí. Neplatná odpověď (`NeplatnaOdpoved`: POK, `dat_prij`, struktura – i Fault bez kódu) → tržba čeká, opakovat; o výsledku rozhoduje tělo, HTTP status ho jen doplňuje; 3xx = nedoručeno (`docs/18`).
- Podepisovat až při odeslání (certifikát platný v okamžiku zpracování na serveru).
- **Ověření podpisu odpovědi FS je podmínkou ostrého provozu** (fáze 5); do té doby se do PRODUKCE neodesílá (brána B-2, `docs/19`, `docs/20`).
- Playground nepřijímá spojení z cloudových CI → integrační testy jen lokálně.

## Příkazy (všechny a jednorázové nastavení: `docs/11`)
```bash
tools/claude/gradle.sh :eet:jvmTest                      # i :eet:iosSimulatorArm64Test, :androidApp:assembleDebug; --rerun
EET_PLAYGROUND=1 ./gradlew :eet:jvmTest --tests '*PlaygroundIT*'     # reálný playground, jen z ČR
python3 -m venv .venv && .venv/bin/pip install -r tools/eet-verify/requirements.txt   # chybí-li .venv (i ve worktree)
.venv/bin/python tools/eet-verify/verify_template.py docs/zdroje/oficialni eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetXml.kt
.venv/bin/python tools/eet-verify/verify_fs_samples.py docs/zdroje/oficialni
```
- **Výstup buildů:** Gradle přes `tools/claude/gradle.sh` – do konverzace jen exit kód, příčina chyby, stav úloh a souhrn testů (`FROM-CACHE`/`UP-TO-DATE` = testy neběžely → `--rerun`); plný log (`build/gradle-logs/`) jen při ladění konkrétní chyby.
- **Python jen přes `.venv` v kořeni:** `.venv/bin/python …`, `.venv/bin/pip install -r …`; nikdy do systémového Pythonu ani `--break-system-packages`. Výjimka: hook `bash-guard` a jeho testy běží systémovým `/usr/bin/python3 -I -S` (3.9, jen stdlib): `tools/claude/hooks/test-bash-guard.sh`.

## Agenti a úspora (podrobně `docs/15`)
- Řídicí session (hlavní kopie repa) plánuje podle `docs/12`, deleguje, kontroluje, pouští testy před PR. Autor vstupuje ve 4 bodech: zadání → schválení návrhu (**vždy počkat**) → odsouhlasení pushe a PR (pushne a PR založí řídicí session) → merge.
- Agenti: architekt, oponent, bezpecak, kontrolor-eet, koder (worktree), tester, dokumentarista, badatel, designer (worktree). Postup: architekt → oponent + bezpecak → schválení → koder/designer → tester + kontrolor-eet → oponent + bezpecak (diff) → dokumentarista; rozsah podle typu úkolu v `docs/15`.
- `bezpecak` povinný u `eet`, certifikátu a klíčů, ukládání dat a záloh, sítě, oprávnění, nových závislostí a CI/Actions. Modely: `koder` výchozí opus (rutina sonnet), `tester` sonnet (kritické testy opus); `badatel` sonnet.
- Paralelně jen nezávislé oblasti, každá ve vlastním worktree; do stejných souborů nikdy dva najednou; před koncem session commitnout.
- **Úspora:** review kódu jednou na konci nad `git diff main…<větev>` (ne po commitech), po opravě nálezů [BLOKUJE]/[KRITICKÉ] cílené ověření; architekt ↔ oponent nejvýš 2 kola, pak rozhoduje autor; jeden úkol na session, po pushi `/clear`; neměnit `CLAUDE.md` ani agenty uprostřed jiného úkolu; formát řeší nástroje (ktlint/detekt, až budou v CI), oponent logiku a rizika; při vysokém čerpání 5h menší úkoly a levnější modely jen u rutiny – u `eet`, kritických částí `core` a review model nesnižovat, raději počkat nebo zmenšit úkol.

## Git
- **Commit smí; push a založení PR jen řídicí session a jen po odsouhlasení autorem** (dialog, pak potvrzení oprávnění `ask`); ostatní sessions a agenti nepushují – jejich výzvu k pushi autor vždy odmítne. Merge dělá autor. Povoleno `git status/diff/log/show/branch/switch/add/commit`, se souhlasem **jediný tvar pushe** `git push -u origin <větev>` (nebo `git push origin <větev>`) a `gh pr create`. Zakázáno: force push (jakkoli, i `-C`, `--force`, `+větev`), mazání vzdálených větví, push do `main`, obcházení pravidel a hooků (`git -C`/`-c` u pushe, `sh -c`, aliasy, `core.hooksPath`, `--no-verify`/`-n`, `gh api` se zápisem), `gh pr merge`, `gh release`, `gh repo edit`, `git reset --hard`, `git clean`, přepis historie (`rebase`/`commit --amend` pushnutých commitů, `filter-branch`). Push hlídá `tools/git-hooks/pre-push` (`docs/14`, kap. 2). PreToolUse hook `tools/claude/hooks/bash-guard.py` (osobní nastavení autora) pustí na `ask` jen kanonický push a PR z řídicí session v kořeni hlavní kopie na `main`, ostatní tvary zamítne; `gh pr create` samostatně, tělo `--body-file` z hlavní kopie nebo `/tmp` (`docs/23`).
- Větve `feat/…`, `fix/…`, `docs/…`, nikdy commit do `main`; Conventional Commits (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`); merge = squash přes PR se zeleným CI. Do zpráv commitů ani popisů PR **nedávat odkaz na session** (řádek `Claude-Session: …`) – sessions zanikají.
- **Shrnutí úkolu:** větev, commity, výsledky testů, co otestovat + **sekce „Agenti“**: kdo byl použit, závěry a řešení; u každého vynechaného agenta, který měl být podle `docs/15` použit (zejm. `oponent`, `bezpecak`, `kontrolor-eet`), důvod – bez ní úkol není hotový. Pak dialog „pushnout a založit PR?“; po souhlasu řídicí session `git push -u origin <větev>` + `gh pr create` (název Conventional Commits, vyplněná šablona).
- **Nikdy necommitovat** `docs/zdroje/`, `*.p12`, keystore, hesla, `local.properties` (hlídá `tools/git-hooks/pre-commit`). **Nečíst** `.p12`, `password*.txt`, keystore – testy je čtou přes Gradle.
- Nastavení Claude Code: `.claude/settings.json` (`docs/14`), osobní `.claude/settings.local.json` v `.gitignore`. Hosting a CI: `docs/14`.
