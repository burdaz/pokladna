# 15 – Řízení sessions a agentů Claude Code

Stav 12. 12. 2026. Údaje o funkcích Claude Code pocházejí z oficiální dokumentace (code.claude.com) zprostředkovaně přes vyhledávání. Funkce označené *research preview* nebo *experimentální* ověřte přes `claude --help` na vlastní verzi.

## Model řízení

- **Řídicí session** běží v hlavní kopii repa (`~/git/eet`). Plánuje podle `12-plan-vyvoje.md`, deleguje práci agentům, kontroluje výsledky a pouští testy před PR. Sama kód nepíše, nanejvýš drobnosti.
- **Agenti** (subagenti v `.claude/agents/`) dělají vymezenou práci a vrací shrnutí. Agenti, kteří mění kód (`koder`, `designer`), pracují ve vlastním **git worktree a větvi** (`isolation: worktree`).
- **Paralelní samostatné sessions** spouštět jen pro nezávislé oblasti a dlouhé práce, každou ve vlastním worktree: `claude -w core-fronta`, `claude -w ui-prodej`. Do stejných souborů nikdy dvě sessions nebo agenti současně.
- **Hook `bash-guard`** (`23`, aktivní od 13. 12. 2026): push a PR pustí na `ask` jen řídicí session v kořeni hlavní kopie na `main`; subagentům, sessions ve worktree a samostatným sessions mimo proces (teammates) je zamítne.
- **Push a PR dělá řídicí session, jen po odsouhlasení autorem** (dialog; `git push` a `gh pr create` jsou v `.claude/settings.json` jako `ask`). Agenti i ostatní sessions jen commitují do své větve; jejich výzvu k pushi autor vždy odmítne. Merge dělá autor. Technickou hranici tvoří pre-push hook a ruleset na GitHubu (`14`, kap. 1–3).

## Agenti

| Agent | Role | Smí měnit | Worktree | Model |
|---|---|---|---|---|
| `architekt` | návrh řešení, ADR, rozhraní, datový model | jen `docs/` | ne | opus |
| `oponent` | kritický review návrhů a kódu | nic | ne | opus |
| `koder` | implementace + testy, commity | kód v rozsahu úkolu | **ano** | sonnet; `eet` a schéma/migrace DB opus (parametrem) |
| `tester` | testy, běhy testů a ověřovacích skriptů | jen testy | ne | sonnet; kritické testy opus (parametrem) |
| `kontrolor-eet` | soulad s EET (rozhraní, zákon, metodika) | nic | ne | opus |
| `dokumentarista` | `docs/`, `CLAUDE.md`, checklist plánu | jen dokumentace | ne | sonnet |
| `badatel` | webové rešerše s ověřením zdrojů | nic | ne | sonnet |
| `designer` | UX a UI v Compose (od fáze 4) | UI kód + resources | **ano** | sonnet |
| `bezpecak` | model hrozeb nad návrhem (STRIDE), bezpečnostní review kódu (OWASP MASVS), nové závislosti a CI/Actions | nic | ne | opus |

Definice jsou v `.claude/agents/<jméno>.md`: frontmatter `name`, `description`, `tools`, `model`, případně `isolation`. Všichni dodržují `CLAUDE.md`.

**Model** je ve frontmatteru (`model:`). Řídicí session ho může pro jedno volání změnit parametrem `model` nástroje Agent (jen alias: `sonnet`, `opus`, `haiku`); parametr má přednost před frontmatterem (ověřeno v https://code.claude.com/docs/en/sub-agents.md, 12. 12. 2026). Použití:
- `koder` výchozí sonnet (autor 14. 12. 2026: víc slabší model pro kodery, kvalitu hlídají opus recenzenti). S `model: opus` volat jen pro modul `eet` a schéma/migrace DB (`.sq`/`.sqm`, triggery, `1.db`), kde jsou chyby nevratné.
- `tester` výchozí sonnet; testy pro modul `eet` a kritické části `core` volat s `model: opus`.
- **Kritické části** (pro `tester` opus, model nesnižovat; pro `koder` platí opus jen u `eet` a schématu/migrací DB): modul `eet`; v `core` fronta EET, číselná řada, klíče a certifikáty, migrace `.sqm` a otevření/obnova DB, záloha a obnova, oddělení prostředí, storno. Agent spuštěný se sonnet na takovou změnu se zastaví a vrátí úkol řídicí session.

**Úpravy souborů** dělají agenti i sessions jen nástroji Edit/Write, nikdy přes `sed -i`, `perl -i` ani `python`/shell skripty. Zamítnutý příkaz se neobchází jiným tvarem (autor 15. 12. 2026, po noci 14.–15. 12.).

## Standardní postup úkolu

1. **architekt** → návrh nebo ADR (varianty, doporučení).
2. **oponent** → review návrhu, **bezpecak** → model hrozeb a bezpečnostní požadavky. Při nálezech [BLOKUJE] nebo [KRITICKÉ]/[VYSOKÉ] zpět k architektovi.
3. Autor návrh schválí (u rozhodnutí podle `CLAUDE.md`: varianty, doporučená).
4. **koder** (případně **designer**) → implementace ve worktree, testy, commity.
5. **tester** → doplnění testů a běhy. **kontrolor-eet** → u všeho, co se týká EET.
6. **oponent** → review diffu (`git diff main…<větev>`), **bezpecak** → bezpečnostní review. Povinný u změn v `eet`, certifikátu a klíčích, ukládání dat a záloh, síti, oprávněních, nových závislostech a CI/Actions.
7. **dokumentarista** → `docs/12` (odškrtnout), `docs/13`, `CLAUDE.md`.
8. Řídicí session shrne větev a commity, po odsouhlasení autorem pushne a založí PR. Autor po zeleném CI udělá squash merge.

`badatel` se volá kdykoli, když je potřeba ověřený fakt (verze, API, legislativa).

## Pracovní postup autora

Autor pracuje s **jednou řídicí session** a vstupuje jen ve **čtyřech bodech**: zadání, schválení návrhu, odsouhlasení pushe a PR, merge.

1. **Start:** `cd ~/git/eet && claude` (hlavní kopie = řídicí session). Status line ukazuje model, effort a čerpání limitů (`docs/14`, 1b).
2. **Zadání:** jeden úkol z `docs/12`, ideálně odpovídající jednomu issue. Například:
   > „Fáze 2: zaveď modul `core` se SQLDelight. Postupuj podle `docs/15`. Před implementací mi ukaž návrh.“
3. **Bod 1 – schválení návrhu:** řídicí session předloží návrh `architekta` s posudkem `oponenta` a `bezpecaka` (varianty, doporučení, nálezy) a **počká na rozhodnutí autora**. Nálezy [BLOKUJE] a [KRITICKÉ] musí být vyřešené před implementací.
4. **Realizace bez autora:** `koder` (worktree) → `tester` + `kontrolor-eet` → `oponent` + `bezpecak` nad diffem → `dokumentarista`. Autor sleduje `/tasks`. Řídicí session se ptá jen při rozporu s `docs/13` (varianty + doporučení), nikdy nerozhoduje sama.
5. **Bod 2 – převzetí:** řídicí session vrátí shrnutí: větev, commity, výsledky testů, co ověřit na zařízení a **sekci „Agenti“** (kdo byl použit, závěry a jejich řešení, u každého vynechaného agenta, který měl být podle tohoto postupu použit (zejm. `oponent`, `bezpecak`, `kontrolor-eet`), důvod). Když sekce chybí nebo vynechání není zdůvodněné, autor úkol vrátí. Autor projde `git log` a `git diff main...<větev>`, případně vyzkouší na telefonu.
6. **Bod 3 – push a PR:** autor odsouhlasí v dialogu, řídicí session provede `git push -u origin <větev>` a `gh pr create`; autor po zeleném CI udělá squash merge.

### Rozsah postupu podle typu úkolu

| Typ úkolu | Postup |
|---|---|
| nová funkce; změna v `eet`, datech, síti, klíčích, závislostech, CI | plný: architekt → oponent + bezpecak → schválení → koder → tester + kontrolor-eet → oponent + bezpecak → dokumentarista |
| oprava chyby | koder → tester (+ kontrolor-eet / bezpecak, pokud se jich týká) → oponent |
| dokumentace, drobnost | řídicí session sama, případně dokumentarista |
| otázka „jak / co je lepší“ | badatel nebo architekt, bez kódu |
| ověření na zařízení (tisk, certifikát, BLE) | autor na telefonu, výsledky zapíše dokumentarista do `docs/09` a `docs/10` |

### Zásady

- **Jeden úkol = jedna větev = jeden PR.** Další úkol až po pushi předchozího. Jinak roste kontext, náklady i míchání změn.
- **Spotřeba:** plný postup znamená až 6 agentů na úkol a každý čerpá vlastní tokeny (opus výrazně víc než sonnet). Při vysokém čerpání `5h` ve status line dělat menší úkoly, zkrácený postup podle tabulky výše a levnější model **jen u rutiny**. U `eet`, kritických částí `core` (viz Agenti) a u review (`oponent`, `bezpecak`, `kontrolor-eet`) model nesnižovat a kroky nevynechávat – raději počkat na reset limitu nebo úkol zmenšit (kvalita před rychlostí).
- **Review kódu jednou na konci:** `oponent`, `bezpecak` a `kontrolor-eet` reviewují kód jednou nad celým diffem úkolu (`git diff main…<větev>`), ne po jednotlivých commitech. Po opravě nálezů [BLOKUJE]/[KRITICKÉ] jen cílené ověření opravy. Návrh se dál reviewuje před implementací (krok 2).
- **Nejvýš 2 kola architekt ↔ oponent.** Pak rozhoduje autor; zbylé nálezy předložit jako varianty s doporučením.
- **Jeden úkol na session;** po pushi úkolu `/clear`, další úkol v čistém kontextu.
- **Neměnit `CLAUDE.md` ani `.claude/agents/` uprostřed jiného úkolu:** zneplatní cache promptu a mění chování běžících agentů. Úpravy pravidel jako samostatný úkol.
- **Formát a styl řeší nástroje** (ktlint, detekt – až budou v CI, fáze 2). `oponent` se soustředí na logiku a rizika.
- **Výstup buildů** podle `11`, Příkazy (log do souboru, do konverzace exit kód a filtr; plný log jen při ladění).
- **Paralelní sessions** (`claude -w <oblast>`) až od fáze 3–4 a jen pro nezávislé oblasti. Pushuje se po jedné větvi (řídicí session, po odsouhlasení).
- **Konec fáze:** dokumentarista odškrtne `docs/12` a autor uzavře milník na GitHubu.

### Příklad zadání pro fázi 1

> „Fáze 1: vygeneruj Gradle wrapper, rozchoď `./gradlew :eet:jvmTest` a oprav chyby kompilace. Pak ať `kontrolor-eet` ověří, že opravy neporušily pravidla EET. Commity do větve `fix/build`, na konci shrnutí.“

## Nástroje Claude Code (přehled)

| Potřeba | Příkaz / funkce |
|---|---|
| spustit agenta | v řídicí session: „použij agenta `oponent` na …“ (nástroj Agent) |
| přehled běžících úloh a agentů | `/tasks`, přesun na pozadí `Ctrl+B` |
| samostatná session ve worktree | `claude --worktree <název>` (`-w`), kopie v `.claude/worktrees/<název>/`, větev `worktree-<název>` |
| sessions na pozadí (research preview) | `claude --bg "úkol"`, `claude agents` (`--json`), `claude logs`, `claude stop` |
| zprávy mezi sessions | `/list-agents`, `@jméno` v promptu; příjem nastavuje `crossSessionInbound` |
| skriptované spuštění | `claude -p "…" --output-format json` |

## Pravidla a úskalí

- **Spolehlivost delegace:** agenti se volají podle svého `description`. `oponent`, `bezpecak` a `kontrolor-eet` mají v popisu „Použij PROAKTIVNĚ“. Model je přesto může vynechat, proto je povinná sekce „Agenti“ ve shrnutí. Pro jistotu je lze v zadání jmenovat přímo.

- **`.worktreeinclude`** kopíruje do nových worktree `docs/zdroje/` a `local.properties`, aby v nich fungovaly testy s testovacím `.p12`. Vše zůstává na tomto Macu.
- **`.venv` se nekopíruje.** Ve worktree ho vytvořit znovu (`python3 -m venv .venv && .venv/bin/pip install -r tools/eet-verify/requirements.txt`).
- **Úklid worktree:** před koncem session vždy commitnout. Worktree se po sloučení PR ani po skončení agenta nemažou samy a každý drží vlastní build (průměrně 0,4 GB; 19. 12. 2026 jich bylo 80 a 29 GB). Uklízí řídicí session skriptem `tools/claude/uklid-worktrees.sh`, který bez `--ano` jen vypisuje:
  - **po převzetí commitů agenta, který už skončil** (nejdřív hodinu po jeho posledním buildu, dřív ho skript vynechá) smazat jeho build: `tools/claude/uklid-worktrees.sh buildy --ano agent-<id>`. Běžícího agenta nejmenovat: u vyjmenovaných se nekontroluje, jestli se nedávno používaly;
  - **po každém sloučení PR** `git fetch --prune`, výpis `tools/claude/uklid-worktrees.sh worktrees` (k odsouhlasení autorem, viz níže), `tools/claude/uklid-worktrees.sh buildy --ano` (smaže buildy worktrees se smazanou vzdálenou větví nebo 3 dny beze změny) a `tools/claude/uklid-worktrees.sh tmp --ano` (soubory sessions v `/tmp`, viz **Úklid `/tmp`**);
  - **celé worktrees:** autor schvaluje výstup `tools/claude/uklid-worktrees.sh worktrees`, potom `worktrees --ano <název>…` jen s odsouhlasenými názvy (bez názvů skript odmítne); smaže i složku úkolu `/tmp/pokladna/<název>` (po hodině beze změny a se stejnými pojistkami jako `tmp`; jinak ji později smaže `tmp --ano`). Skript bere worktrees jen z klonu, ve kterém leží – spouštět ho z hlavní kopie. Větve a commity zůstanou;
  - skript vynechá zamčené worktrees, ty s běžícím procesem nebo buildem mladším než hodina a vše, co nejde zkontrolovat. Celý worktree neodebere s neuloženou prací, s odlišným `docs/zdroje` ani s jiným ignorovaným souborem navíc; `androidApp/local.properties` (kopíruje ho `.worktreeinclude`) nevadí, jen když je bajtově shodný s hlavní kopií. Nikdy místo něj nepoužívat `git clean` ani `git worktree remove --force`.
- **Složka úkolu v `/tmp`:** pomocné soubory úkolu patří do `/tmp/pokladna/<oblast>/`, kde `<oblast>` je název worktree `.claude/worktrees/<oblast>`: zadání (`zadani.md`), tělo PR (`pr-body.md`), postupy ručních testů, pomocné skripty a výstupy session. Řídicí session ji zakládá při psaní zadání (`mkdir -m 700`; `/tmp/pokladna` musí být vlastní složka, ne odkaz – jinak nepokračovat); vlastní pomocné soubory má v `/tmp/pokladna/rizeni/` (skript ji nemaže). Do kořene `/tmp` nic nového nepsat.
- **Xcode DerivedData do worktree:** `xcodebuild … -derivedDataPath build/xcode-dd` z kořene worktree (příkaz v `11`), nikdy do `/tmp` ani výchozí `~/Library/Developer/Xcode/DerivedData`. Složku pak smaže `buildy --ano` spolu s ostatním buildem (ochrana „build mladší než hodina“ platí i pro ni).
- **Úklid `/tmp`:** macOS tu `/tmp` sám nečistí (Mac běží týdny); 25. 12. 2026 v něm bylo 1,4 GB po sessions. `tools/claude/uklid-worktrees.sh tmp` bez `--ano` vypíše, co by smazal a proč (výchozí výpis bez argumentu ukáže souhrn), s `--ano` maže:
  - `/tmp/pokladna/<x>`, ke kterému neexistuje worktree `.claude/worktrees/<x>` (kromě `rizeni`), po `DNI_UKOL` (výchozí 14) dnech beze změny – složka k zadání, jehož session ještě nikdo nespustil, tak hned nezmizí (čtení stáří neposouvá; déle odložené zadání `touch`); existenci worktree ověří znovu těsně před smazáním;
  - v kořeni `/tmp` jen soubory `zadani-*.md`, `pr-*-body*.md`, `postup-*.md` a složky `*-dd` s `info.plist` a `Build/` (DerivedData ze starší konvence), po `DNI` dnech beze změny;
  - `/tmp/android-<uživatel>/emulator-*` (dočasné qcow2 a složky z běhů `-read-only`), jen když neběží žádný `qemu-system`, po hodině beze změny; `emu-crash-*.db` zůstávají;
  - vždy ponechá: cizího vlastníka (i jediný soubor uvnitř složky), symbolický odkaz (ani nadřazený; `/tmp` se bere jako `/private/tmp`), název mimo tisknutelné ASCII (`lsof` ho vypisuje jako `\xNN`), cokoli otevřeného procesem nebo s jeho pracovní složkou (`lsof`), cokoli, co nejde zkontrolovat. Těsně před smazáním kontroly zopakuje. Vypisuje jen názvy, ne obsah. `tmp --ano` ani `worktrees --ano` nespouští nikdo kromě řídicí session.
- **Náklady:** každý agent a každá session čerpá vlastní tokeny. Paralelně jen tam, kde to zkrátí práci; fáze 1–2 jsou převážně sekvenční.
- **Experimentální agent teams** (`CLAUDE_CODE_EXPERIMENTAL_AGENT_TEAMS`) zatím nepoužívat.
- Sessions na pozadí běží na Macu a skončí s jeho vypnutím.
