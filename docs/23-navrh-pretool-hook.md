# 23 – Návrh: PreToolUse hook `bash-guard` pro push a zápisové `gh` (`chore/pretool-hook`)

**Verze 2.1, 13. 12. 2026 – SCHVÁLENO autorem 13. 12. 2026** (rozhodnutí v kap. 9: O0–O17 podle doporučení). Prototyp doplněn o O12 a opravy F1/F2; testy viz kap. 7. Hook se v této větvi neaktivuje – aktivace je ruční krok autora po merge (kap. 8).

Původ: odložený nález `bezpecak` k PR #16. Textová pravidla v `.claude/settings.json` nezachytí `sh -c '…'`, `bash -lc`, `/usr/bin/git push`, `env git push`, `git -C . push`, `git -c x=y push`, `xargs`, `eval`, `$(…)`, skripty ani aliasy (`14`, kap. 1, „Známé omezení“).

Fakta o hoocích: rešerše `badatel` (12. 12. 2026, Claude Code 2.1.346), dokumentace (kap. 11), review v1. Neověřené body jsou označené **[neověřeno]**.

**Zdroj pravdy o chování je prototyp.** Tento dokument popisuje pravidla a odkazuje na funkce. Dlouhé seznamy jsou jen v kódu.

| Soubor | Obsah |
|---|---|
| `tools/claude/hooks/bash-guard.py` | hook (~2000 ř. vč. tabulek a komentářů), jen stdlib, Python 3.9 |
| `tools/claude/hooks/bash-guard-cases.tsv` | případy `id⇥kontext⇥očekáváno⇥příkaz` (počet v kap. 7) |
| `tools/claude/hooks/test-bash-guard.py` + `.sh` | runner (kap. 7), spouští `/usr/bin/python3 -I -S` |

---

## Změny proti v1

| Oblast | v1 | v2 | Nález |
|---|---|---|---|
| název | `push-guard` | `bash-guard` (slovo „push“ v názvu spouštělo sken) | op. V9 |
| nástroje | `Bash` | `Bash`, `Monitor` (pole `command`), `PowerShell` (vždy U, nerozebírá se) | bez. K1 |
| kontexty | řetězce, `realpath` | chybná konfigurace nahoře, porovnání přes inode, linked worktree mimo MAIN, **HEAD hlavní kopie = `main`**, v O zmínka MAIN/slugu → W, bez `CLAUDE_PROJECT_DIR`/`cwd` nikdy O | op. V3, V4; bez. V5, S1 |
| spouštěč | text po odstranění uvozovek | basename tokenů + podřetězce + surový `$`/backtick + nedoslovné první slovo + chráněné cesty | op. B1; bez. V2 |
| tokenizace | `shlex` s komentáři | `commenters=''`, `whitespace_split`, rozbor ve dvou variantách komentářů | op. B2 |
| heredocy | jen `$(cat <<'D' … D)` | navíc obecné heredocy a here-stringy, tělo pro interpret = kód | op. D2; bez. V1, K3 |
| třída S | `disableAllHooks`, 4 volby `claude` | + další volby `claude`, cesty nastavení a rc souborů shellu, zápis do hooků v MAIN, `CLAUDE_CONFIG_DIR`/`CLAUDE_CODE_*`; výjimka pro čtecí příkazy | op. V2; bez. V5 |
| třída H | `--no-veri…`, `hooksPath`, `alias.` | + `commit -n` ve shlucích, `GIT_CONFIG_*`, zápis rizikových klíčů (`pushurl`, `pushInsteadOf`, `core.fsmonitor`…), `hooksPath` kdekoli | op. V8; bez. V3, S3 |
| git SAFE | 60 podpříkazů | exec volby (`--upload-pack`, `-x`, `grep -O`, `ext::`…) → U a rozbor, `maintenance` vyřazen | bez. V3 |
| `VAR=val` | jen příznak obf | nebezpečné proměnné → U, hodnota se spouštěčem se rozebere jako kód | bez. V4 |
| `gh` | prosté volby | shluky (pflag), `auth status` jen `-a`/`-h`, W1 bez `-R`/`--delete-branch`/`--delete-last`, `--body-file` jen z povolených míst, víc čtecích podpříkazů | op. V7, D8; bez. K5, S2 |
| sken souboru | neexistuje/binárka → N | neexistuje, nečitelný, ne regulární, > 256 KiB → U; TCC a síťové cesty → U; `O_NONBLOCK` + `fstat` | bez. K2, S6 |
| `cd` | → K2 u pushe | sleduje se kvůli relativním cestám, neznámý cíl → U | op. V5 |
| skládání | max přes třídy | rozhodnutí podle kontextu, pak nejpřísnější (deny > ask) | op. V6 |
| výstup | jeden text U | vlastní text U v S/W s radou zjednodušit nebo rozdělit | op. V10 |
| konfigurace | `matcher: "Bash"` | `"Bash\|Monitor\|PowerShell"`, varianta `/usr/bin/env -u DEVELOPER_DIR …` | bez. K1, V5 |
| testy | ~100 v bashi | 329 v Pythonu, invariant bez rychlé cesty, ~60 ms/volání | op. V1, V11, D1 |
| kap. 1, 8, 9 | – | hook není hranice; vrstvy opraveny; nouzový postup; nové otázky O0, O11–O17 | bez. hlavní závěr, S4; op. V12, V13 |

---

## 1. Cíl, hrozby, postavení v obraně

**Cíl:** u každého příkazu `Bash`/`Monitor`/`PowerShell`, který obsahuje `git … push` nebo zápisové `gh`, i v obfuskovaném tvaru, vrátit `ask` nebo `deny`. Kanonický push a PR z řídicí session vrací `ask`. Ostatní příkazy hook nerozhoduje (běžný tok oprávnění). Hook **nikdy nevrací `allow`** ani `defer`.

**Hlavní závěr (bezpecak):** hook je **past na omyly a naivní prompt injection, ne bezpečnostní hranice**. Pravidla `allow` pro `./gradlew:*`, `tools/claude/gradle.sh:*`, `.venv/bin/python:*`, `.venv/bin/pip install -r:*` a režim `acceptEdits` dovolí agentovi spustit libovolný kód bez promptu (zapíše soubor přes Edit, spustí ho přes Gradle nebo Python). Útočník s během kódu hook obejde, nemusí ho ani měnit. **Pro `gh` je skutečnou hranicí rozsah tokenu** (O11).

| Aktér | Hrozba | Chráníme? |
|---|---|---|
| agent (session, subagent) omylem | push z worktree, push `HEAD`/`main`, `cd … && git push`, `gh pr merge`, `gh api -X` | ano, hlavní účel |
| agent pod naivní prompt injection | obfuskovaný push, `gh` zápis přes `sh -c`/`eval`/`xargs`, vnořený `claude` s obchvatem | ano, best-effort |
| agent pod cílenou prompt injection, s během kódu | dvoukrokový zápis + spuštění, Gradle úloha, kód skládající řetězce | **ne** (zmírní token a pre-push) |
| útočník s vlastním shellem na Macu | cokoli | ne, mimo model |
| autor v terminálu | nouzový obchvat (`14`, kap. 2) | ne, záměrně |

**Obrana do hloubky:**

| Vrstva | Co drží | Obejitelné |
|---|---|---|
| 1. pravidla `.claude/settings.json` | text příkazu: allow, ask, deny | obfuskace; allow pravidla pro Gradle a `.venv` = libovolný kód |
| 2. **PreToolUse hook (tento návrh)** | rozbor příkazu a kontext session | zbytková rizika níže |
| 3. `tools/git-hooks/pre-push` z hlavní kopie | vzory větví, žádný force, mazání ani `main`, tajemství | `--no-verify` a změna `hooksPath` (vrstvy 1 a 2 blokují doslovné tvary); **neběží** u `git send-pack`, přímo volaného remote helperu ani zápisu přes API GitHubu; zatím nekontroluje URL cíle (O14) |
| 4. ruleset GitHubu | `main`: jen PR, bez force a mazání | token s právem administration ruleset smaže přes API (O11) |

Zápisové `gh` (komentáře, issues, `gh api`, nastavení repa) vrstvy 3 a 4 nepokrývají. Do zúžení tokenu je pro `gh` hook spolu s pravidly jedinou ochranou.

**Zbytková rizika (hook je nezachytí):**

| Riziko | Zmírnění |
|---|---|
| dvoukrokový zápis + spuštění: Edit/Write zapíše skript, `build.gradle.kts`, `Makefile`, `package.json`, pak `./gradlew`, `make`, `npm run` (bez textu push v příkazu) | sken jen přímo spouštěného souboru; pre-push; token |
| kód v Pythonu/Node ze souboru, který skládá řetězce (`'pu'+'sh'`) | pre-push; u `gh` jen token |
| pluginy a MCP spouštějící příkazy mimo `Bash` (nainstalován plugin `easel`, který registruje nástroje) | neinstalovat pluginy/MCP s během příkazů; matcher `mcp__.*` (v2+) |
| mody (`tool.check`) běží po hooku a mohou schválit, co hook zablokoval | neinstalovat |
| shell snapshoty `~/.claude/shell-snapshots/*.sh` a `~/.zshenv` s funkcí `git(){…}`: hook vidí `git status`, shell spustí funkci | třída S chytí textové zmínky; jinak mimo dosah |
| teammates mimo proces nemají `agent_id`: v MAIN dostanou kontext R (ask místo deny) | autor u promptu; dokumentovat v `15` |
| Edit/Write `~/.claude/settings.json`, skriptu hooku nebo `.git/config` (hook hlídá jen Bash) | ask `Edit/Write(//**/tools/claude/**)` (O13, provedeno 13. 12. 2026 v `chore/claude-deny-podpis`, rozšířeno na celé `tools/claude/` a na hlavní kopii); tvrdě jen C' (O1) |
| `disableAllHooks`, `--bare`, `--settings` zadané autorem | záměrně |
| chyba parseru | fail-closed: nejasné → U, výjimka → exit 2 |

---

## 2. Varianty a doporučení

### 2.1 Přístup k detekci

| Var. | Princip | + | − |
|---|---|---|---|
| **A (doporučeno, prototyp)** | „prokaž neškodnost“: spouštěč → literální heredoc → kanonický tvar → rekurzivní rozbor na segmenty; co není prokázaně neškodné ani kanonické, je U | málo falešných pozitiv (commit se slovem push, `grep push`, každodenní příkazy d01–d18); obfuskovaný push → deny s návodem | ~2000 ř. vč. tabulek a komentářů; údržba jen s testy |
| A-light (oponent V12) | ~200 ř.: spouštěč, kanonický push/W1, jinak vše se spouštěcím slovem a nejasné = deny, bez rekurze | malý, přehledný | víc deny u běžné práce (heredoc, `$( )`, skripty); bez rozboru `sh -c` a podobně jen hrubě; nutno přepsat |
| B | čistě textově: `git`+`push` a ne kanonický → ask/deny | ~60 ř. | každý commit se slovem push → deny v subagentovi |
| C | jen pravidla v settings | bez kódu | obfuskaci principiálně nezachytí |

Rozhoduje O0.

### 2.2 Jazyk

Beze změny proti v1: **Python 3 ze systému, jen stdlib** (`/usr/bin/python3 -I -S`, Xcode CLT 3.9.6, kompatibilní bez `match` a `X | None`). Bash 3.2 tokenizaci shellu spolehlivě nezvládne; JVM start 300 ms+. Hook záměrně běží **mimo `.venv`** (ve worktree nemusí existovat a agent do něj zapisuje). Výjimku zapsat do `CLAUDE.md`, sekce Příkazy (op. D9), a do `11`.

### 2.3 Umístění konfigurace a skriptu

| Var. | Konfigurace | Skript | + | − |
|---|---|---|---|---|
| **A (doporučeno)** | `~/.claude/settings.json` | absolutní cesta do hlavní kopie `…/git/eet/tools/claude/hooks/bash-guard.py` | platí pro všechny sessions vč. `claude -w`; skript se mění až po merge a `git pull`; MAIN se odvodí z cesty skriptu | běží ve všech projektech (+60 ms, při selhání Pythonu blokuje Bash všude); skript zapisovatelný z MAIN (Edit, `git switch`), kontrola HEAD = main je v tom samém skriptu |
| B | `.claude/settings.json` v repu | `${CLAUDE_PROJECT_DIR}/…` | verzované | u `claude -w` skript z větve agenta; ve větvi bez skriptu blokuje vše |
| C | managed settings + `allowManagedHooksOnly` | absolutní cesta | nejde vypnout | vypne ostatní hooky, vyžaduje admina |
| C' (bezpecak) | managed settings `/Library/Application Support/ClaudeCode/` **bez** `allowManagedHooksOnly` | nainstalovaný rootem mimo pracovní strom (`sudo install -o root -g wheel -m 0644`) | uživatelské `disableAllHooks` ho nevypne, agent bez roota skript nezmění | **vyžaduje změnu kódu**: MAIN nejde odvodit z cesty skriptu → parametr v `args`; `sudo` po každé změně hooku (riziko zastaralé verze); platí pro celý Mac |
| D (oponent V13) | `~/git/eet/.claude/settings.local.json` | jako A | jen tento projekt, žádný dopad jinde | nepokryje sessions spuštěné ve worktree (`settings.local.json` je v `.gitignore`, ve worktree chybí) **[neověřeno]**; soubor zapisovatelný z MAIN |

Rozhoduje O1.

---

## 3. Kontexty a rozhodovací matice

### 3.1 Kontexty (`kontext`)

`MAIN` = `realpath(dirname(skript)/../../..)` (`hlavni_kopie`). Porovnání cest přes inode (`stejny` = `samefile`, `uvnitr` = `samestat` po předcích; APFS nerozlišuje velikost písmen).

| Pořadí | Kód | Podmínka | Pozn. |
|---|---|---|---|
| 0 | W | `MAIN/.git` není adresář (skript spuštěný z worktree = chybná konfigurace) | nikdy R ani O |
| 1 | O | `CLAUDE_PROJECT_DIR` i `cwd` zadané a **ani jeden nepatří k repu** (`patri_k_repu`: leží v MAIN, nebo v linked worktree, jehož `.git` ukazuje do `MAIN/.git`) | hook nerozhoduje |
| 1a | W | jako O, ale příkaz zmiňuje MAIN (absolutně, `~/…`, `$HOME/…`, `${HOME}/…`) nebo slug z `MAIN/.git/config` (`zminuje_repo`) | O7 C |
| 2 | S | `agent_id` ve vstupu (subagent, in-process teammate) | `agent_type` bez `agent_id` není S |
| 3 | D | `permission_mode` ∉ {`default`, `acceptEdits`, `auto`, `plan`}, i chybějící | není kdo potvrdit **[neověřeno: hook `ask` v dontAsk/bypass/`-p`]** |
| 4 | W | chybí `CLAUDE_PROJECT_DIR` nebo `cwd`; nebo ≠ MAIN (worktree, podadresář MAIN, linked worktree mimo MAIN); nebo `MAIN/.git/HEAD` ≠ `ref: refs/heads/main` (`na_main`) | řídicí session pushuje z kořene MAIN na `main` jakoukoli lokální větev; po EnterWorktree nejdřív `cd` do kořene |
| 5 | R | jinak | řídicí session |

Kontrola HEAD chrání proti omylu (MAIN přepnutá na jinou větev = jiný skript i pre-push). Proti záměru ne: skript z jiné větve může kontrolu vynechat. Proto třída M (O12): přepnutí nebo změna stromu hlavní kopie je v řídicí session `ask`, jinde `deny`.

### 3.2 Třídy příkazu

| Třída | Popis | Priorita důvodu |
|---|---|---|
| N | neškodné: bez spouštěče, prokázaně data, čtení `gh` | – |
| GA | `gh api` bez zápisových voleb | 1 |
| P1 | kanonický push: celý příkaz `git push [-u\|--set-upstream] origin <větev>`, mezi tokeny jen mezera/tab, okrajové bílé znaky povoleny; větev `(feat\|fix\|docs\|chore\|refactor\|test)/[A-Za-z0-9._/-]+`, bez `..`, `//`, komponenty začínající `.`, nekončí `/`, `.`, `.lock` (`kanonicky_push`) | 2 |
| W1 | kanonický zápis PR/issue (4.6) | 2 |
| U | nejasné: spouštěč zabral, nic se neprokázalo | 3 |
| M | změna větve nebo stromu hlavní kopie: `git switch\|checkout\|reset\|restore\|pull\|merge\|rebase\|apply\|am\|cherry-pick\|revert`, `git stash pop\|apply`, když pracovní strom příkazu (`cwd` po `cd`, `-C`) je hlavní kopie, ne linked worktree; `--git-dir`/`--work-tree` nebo neznámý adresář = hlavní kopie (`git_v_hlavni_kopii`, O12) | 3 |
| K2 | push nebo W1 v nekanonickém tvaru | 4 |
| GX | `gh` mimo allowlist, `gh api` se zápisem, W1 se zakázanou volbou nebo tělem | 5 |
| H | obcházení hooků gitu, zápis rizikových klíčů gitu | 6 |
| S | ochrana hooku a nastavení Claude Code | 7 |

### 3.3 Matice (`rozhodnuti`)

| Třída \ kontext | R | S | W | D | O |
|---|---|---|---|---|---|
| N | – | – | – | – | – |
| P1, W1 | **ask** | deny | deny | deny | – |
| GA | ask | ask | ask | deny | – |
| U | ask (varování) | deny | deny | deny | – |
| M | ask | deny | deny | deny | – |
| K2, GX, H, S | deny | deny | deny | deny | – |

`–` = exit 0 bez výstupu. Skládání (`rozhodni`): každý nález se nejdřív převede podle kontextu, vybere se nejpřísnější (deny > ask), při shodě vyšší priorita třídy; z něj je důvod.

---

## 4. Algoritmus

### 4.1 Průběh (`main`, `rozhodni`, `analyzuj`)

| Krok | Pravidlo |
|---|---|
| 1 | stdin → JSON (UTF-8 s náhradou). Chyba nebo není objekt → exit 2 |
| 2 | `tool_name` ∉ {Bash, Monitor, PowerShell} → nic. `tool_input` není objekt → exit 2. Monitor bez `command` → nic. `command` není řetězec → exit 2. Prázdný příkaz → nic |
| 3 | kontext (3.1); O → nic |
| 4 | PowerShell: vždy U (syntaxi nerozebírá; na macOS se nepoužívá) |
| 5 | rychlá cesta: bez spouštěče (4.2) → nic. Import `shlex` až za ní |
| 6 | příkaz > 64 KiB → U |
| 7 | literální `"$(cat <<'D' … D)"` → zástupce `⟦HDn⟧`, tělo = data (4.3); „pushish“ (`je_pushish`) se počítá z textu po náhradě, bez hodnot datových voleb (`-m`, `--title`, `--body`…), bez `stash push` a bez čtecích `gh` |
| 7a | předkontroly stavovým průchodem (`surove_konstrukce`): `$'…'`/`$"…"` mimo uvozovky → U; zsh `${(…}`, `${~…}`, `$~`, `$^`, `$=` mimo `'…'` → U; slovo `case` mimo uvozovky spolu s `$(`, `<(`, `>(`, backtickem → U |
| 8 | kanonický push → P1; kanonický W1 → W1 |
| 9 | jinak `Analyza.rozeber` (rekurze, hloubka > 5 → U) → nálezy → skládání (3.3) |
| 10 | neočekávaná výjimka → exit 2, na stderr jen typ výjimky |

### 4.2 Spouštěč (`spoustec`, `ma_spoustec`)

Spouštěč zabere, platí-li cokoli z tabulky. **Invariant:** rychlá cesta nemá propustit nic, co by rozbor zachytil; runner to ověřuje na všech případech z `.tsv` (ne obecně – nové konstrukce přidávat do testů).

| Kód | Pravidlo |
|---|---|
| T1 | basename tokenu (po odstranění `'`, `"`, `\`, dělení na bílých znacích a `;&\|()<>` a backticku, malými písmeny) ∈ `SPOUSTEC_JMENA` (git, gh, hub, claude, eval, xargs, parallel, source, watch, ssh, find, alias, export, typeset, declare, shelly, interprety, awk, obaly) nebo odpovídá `PYTHON_RE`. Cesta `/Users/u/git/eet` tedy spouštěč není |
| T2 | podřetězec `push`, `send-pack`, `hookspath`, `--no-veri`, `disableallhooks`, `allowmanagedhooks` |
| T3 | surový `$` + nebílý znak, nebo backtick (vypočítaný kód: `$'\x67h'`, `${:-g}h`, `gi$@t`) |
| T4 | hrubé první slovo segmentu obsahuje `/`, je `.`/`source`, nebo má znak mimo `[A-Za-z0-9._/+@:,-]` (glob, brace, `=`, `~`) |
| T5 | `TEXT_S_RE` (cesty nastavení a rc souborů, 4.4) nebo `tools/claude/hooks`, `tools/git-hooks` |
| T6 | znak `>` (přesměrování) nebo zapisovací příkaz (`ZAPISOVACI`: cd, pushd, cp, mv, ln, tee, install, dd, rsync, touch, rm, ditto, truncate, patch, chmod, chflags, xattr) – kontrola chráněných cílů |

`SPOUSTEC_JMENA` dále obsahuje `trap`, `hash`, `setopt`, `emulate`, `print`, `read`, `readonly`, `getopts`, editory a interprety čtoucí stdin (`STDIN_INTERPRETY`: ed, ex, vi, vim, nvim, emacs, sqlite3, m4, dc, lldb, gdb, ftp, sftp, at, batch, tmux, screen, make, irb, erb, wish, mail, automator, shortcuts…), `tar`, `zip`, `unzip`, `sort`, `rg`, `less`, `open`. T2 dále: `compress-program`, `--pre`, `--to-command`, `-TT`, `--unzip-command`, `rsh-command`, `checkpoint-action`, `lesskey`, `printf -v`. Slova se porovnávají bez úvodních `!:=@` (`!gh` v `ed`).

### 4.3 Heredocy, komentáře, tokenizace

| Konstrukt | Pravidlo | Funkce |
|---|---|---|
| literální `"$(cat <<'D'` … `D` `)"` | jen uvnitř otevřených `"…"` (stav uvozovek textu před ním, `stav_pred_heredocem`: `'…'` a `#` uvnitř `"…"` povoleny; `\`, backtick, `$(`, `<<`, komentář → ne) a hned za `)` se `"` zavírá; tělo končí prvním řádkem rovným `D`, hned za ním `)`; řádek začínající `D` (např. `EOF)`) → special-case se nepoužije (b24, b25, y01, y02) | `nahrad_heredocy_cat` |
| obecný heredoc `<<`, `<<-` | tělo se vyjme po řádcích před tokenizací. Oddělovač v uvozovkách nebo `\D` = bez expanze; tělo je data, u shellu/interpretu na stdin kód. Bez uvozovek s `$(`/backtick → U. Nerozpoznaný tvar nebo chybějící konec → U | `vyjmi_heredocy` |
| here-string `<<<` | text = stdin segmentu | `segmenty` |
| komentáře | rozbor ve **dvou variantách** (`#` jako slovo / `#…` do konce řádku odstraněn) a sjednocení nálezů. Komentář může skrýt nový řádek uvnitř `$( )` (k49) | `odstran_komentare` |
| `$( )`, backtick, `<( )`, `>( )` | vyjmout balancovaným skenerem (respektuje uvozovky), obsah rozebrat rekurzivně; nevyvážené → U | `vyjmi_substituce` |
| tokenizace | `shlex` posix, `punctuation_chars=";&\|()<>\n"`, `whitespace=" \t\r"`, `whitespace_split=True`, `commenters=""`. Shluk interpunkce (`;<`, `\|&>`, `\n>`) se rozloží na operátory shellu (`OPERATOR_RE`, vč. zsh `&\|`, `&!`, `>\|`); nerozpoznaný → U | `tokenizuj`, `rozloz_operatory` |
| přesměrování | cíl se uchová (`Seg.cile`, zsh `>!`/`>>!` bez `!`) a kontroluje jako cíl zápisu (4.4 krok 2); vypočítaný cíl (`$`, zástupce, glob, brace) → U; `<` soubor = stdin ze souboru; číslo fd se odstraní | `segmenty` |
| substituce bez uvozovek | `$( )`/backtick mimo `"…"` → zástupce `⟦CSU⟧` (výstup se rozdělí na argumenty) – v argv gitu/gh vždy U | `vyjmi_substituce` |

Parser je záměrně přísnější než shell (docstring prototypu): v pochybnosti víc kódu, ne méně.

### 4.4 Klasifikace segmentu (`Analyza.klasifikuj`)

Pořadí kroků:

1. **Klíčová slova a `VAR=val`** na začátku se odstraní (`time` není klíčové slovo, ale obal s `-p`). Neškodné hodnoty (`neskodna_promenna`: `GIT_EDITOR`/`GIT_SEQUENCE_EDITOR`/`EDITOR`/`VISUAL`/`GIT_PAGER`/`PAGER`/`GIT_TERMINAL_PROMPT`/`GIT_TRACE`… = `true`, `:`, `cat`, `less`, `0`, `1`) → nic. Přiřazení (`prirazeni`, i v `env A=b`, `export`, `declare`, `typeset`): `CLAUDE_CONFIG_DIR`, `CLAUDE_CODE_*` → S; `hookspath` v hodnotě → H; nebezpečná proměnná (`NEBEZPECNA_PROMENNA`: `GIT_*`, `GH_*`, `SSH_*`, `LD_*`, `DYLD_*`, `XDG_*`, `PYTHON*`, `NODE_*`, `PERL*`, `RUBY*`, `PATH`, `BASH_ENV`, `ENV`, `ZDOTDIR`, `PROMPT_COMMAND`, `PS4`, `EDITOR`, `VISUAL`, `PAGER`, `SHELL`, `HOME`, `IFS`, `BROWSER`, `GITHUB_TOKEN`, `CDPATH`, `FPATH`, `MANPATH`, `DEVELOPER_DIR`, `SDKROOT`, `TOOLCHAINS`, `LESSOPEN`, `JAVA_TOOL_OPTIONS`, `GRADLE_OPTS`, `PS1`… – bez rozlišení velikosti písmen, tedy i zsh `path=`) → U a hodnota se spouštěčem se rozebere jako kód. Totéž příkazy `read` (i `JMÉNO?výzva`), `readonly`, `local`, `set -A`, `printf -v`, `getopts`, `export`, `declare`, `typeset` (`promenne_prikaz`).
2. **Ochrana S/H – cíle zápisu.** U známých příkazů (`cile_zapisu`: `BEZPECNE`, zapisovače, git, gh, tar/unzip, sed, dd) se kontrolují **jen cíle zápisu**: cíle přesměrování; u cp/mv/install/ln/rsync/ditto poslední poziční argument nebo `-t`; u tee/touch/rm/rmdir/chmod/chflags/xattr/truncate/mkdir/patch všechny argumenty; `sed -i` soubory; `dd of=`; `tar/unzip -C/-d` (extrakce bez `-C` = cwd); git `--output`/`-o`. Cesta se normalizuje vůči sledovanému `cwd` (`..`, `//`, `./`, `~`) a porovná `realpath` i bez rozbalení symlinku s chráněnými kořeny (`chranene_koreny`: `MAIN/.git`, `MAIN/tools/claude/hooks`, `MAIN/tools/git-hooks`, `MAIN/.claude/{settings*.json,agents,commands,skills}`, `MAIN/.mcp.json`, `~/.claude.json`, `~/.claude/{settings*.json,shell-snapshots,plugins,agents,commands,skills,hooks}`, `~/.ssh`, `~/.gitconfig`, `~/.config/{git,gh}`, `~/.zshenv`, `~/.zshrc`, `~/.zprofile`, `~/.zlogin`, `~/.bashrc`, `~/.bash_profile`, `~/.profile`, `~/.local/bin`, `~/bin`, `/opt/homebrew/bin`, `/usr/local/bin`) → S. Kopírování do adresáře nad chráněnou cestou (`cp x ~/.claude/`) → S, pokud jméno zdroje odpovídá (u rsync/ditto/tar vždy); `ln` se zdrojem v chráněné cestě nebo jejím předku → S. `TEXT_S_RE` a `hookspath` v cílech → S / H.
   U neznámých příkazů a interpretů (nevíme, kam píšou) se kontroluje celý text bez spouštěného skriptu (`text_bez_spousteneho`): slova vedoucí do chráněných kořenů, `TEXT_S_RE` (`disableAllHooks`, `.claude/settings`, `CLAUDE_CODE_`, rc soubory…) → S, `hookspath` → H. Výjimka: čtecí segment bez výstupu do souboru (`CTECI_PRO_S`; git log/grep/show/diff/blame/commit/add/status/ls-files bez `--output`).
3. **argv0** se znakem mimo `[A-Za-z0-9._/+@:,-]` → U (povoleno `~/` a zsh `=cmd`).
4. **Podle basename argv0:**

| argv0 | Pravidlo |
|---|---|
| `git`, `hub`, `git-<x>` | 4.5 |
| `gh` | 4.6 |
| `claude` | volby `--bare`, `--dangerously-skip-permissions`, `--allow-dangerously-skip-permissions`, `--settings`, `--setting-sources`, `--allowedTools`, `--permission-prompt-tool`, `--plugin-dir`, `--mcp-config`, `--agents`, `--add-dir`, jakékoli `--permission-mode` → S; jinak U |
| obaly (`OBALY`: env, command, builtin, exec, nohup, noglob, nocorrect, time, timeout, nice, stdbuf, caffeinate, sudo, doas, xcrun, arch, script, unbuffer, setsid, ionice, taskset, flock, direnv, mise, npx, bunx, uvx, rlwrap) | volby se přeskočí, zbytek se klasifikuje. `env -S` rozdělí řetězec; `sudo -s/-i` → U; `command -v`, `xcrun -f` → N. Nerozpoznané volby → `obecna_pojistka`: `git`…push → K2, `gh` → GX, jinak U |
| `eval` | argumenty se rozeberou jako skript |
| shelly (sh, bash, zsh, dash, ksh, fish, csh, tcsh) | volby `rozbor_voleb_shellu` (shluk končící `o`/`O` bere hodnotu: `-euo pipefail`); `-n` → N; `-c S` → rozbor S; `-s`, `-`, bez souboru → stdin (heredoc/here-string → rozbor; `< soubor` → sken; jinak U); soubor → sken |
| interprety (`PYTHON_RE` python*, pypy*, perl*, ruby*, php*, tclsh*, lua*, node*; `INTERPRETY_KOD` osascript, bun, deno, swift, expect, java, jshell, busybox, jrunscript) | volby podle rodiny (`INTERPRET_VOLBY`: písmeno kódu python `c`, perl `e/E`, ruby `e`, node/bun `e/p` a `--eval/--print`, osascript `e`, php `r`…; volby s hodnotou python `W/X/Q`, ruby `r/I`…; shluky `-Ic`, `-Xdev`) → `kod`: `git/hub`+push nebo `gh`+podpříkaz (`GH_PODPRIKAZY`) → K2; `$`, zástupce, slova spouštějící příkaz (`KOD_SPOUSTEC_RE`: shelly, `system`, `popen`, `subprocess`, `spawn`, `child_process`, `exec*`, `%x`, backtick, push…) nebo pushish → U; `print`/`open` nevadí. `-m` → U jen se spouštěčem/pushish (`-m venv` zaznamená vznik `.venv`). `-` nebo bez souboru → stdin. Soubor → sken |
| awk, gawk, nawk, mawk | `-f` → U; program s `system`, `getline`, `\|`, `>`, `@` nebo pushish → U |
| `source`, `.` | sken |
| `xargs`, `parallel` | `-I/-J` náhrada v příkazu → U; bezpečný příkaz → N; `git/gh` bez podpříkazu → K2 (pushish) / U; s podpříkazem → klasifikace; jiný příkaz → K2 (pushish) / U |
| `find` | `-exec/-execdir/-ok/-okdir`: bezpečný → N, `git/gh` → klasifikace, jiný → U |
| `watch`, `ssh` | s příkazem → U + rozbor |
| `alias` | hodnota se rozebere |
| `trap` | argument (po `--`) se rozebere jako kód |
| `hash x=…` | U (přesměruje příkaz) |
| `setopt`, `unsetopt`, `emulate`, `enable`, `disable`, `autoload`, `zmodload`, `bindkey`; `print -P` | U |
| `BEZPECNE` s rizikovou volbou (`RIZIKOVE_VOLBY`: tar `--use-compress-program`/`-I`/`--to-command`/`--rsh-command`/`--checkpoint-action`, zip `-TT`/`--unzip-command`, sort `--compress-program`, rg `--pre`, less `-k`; dlouhé volby i zkrácené) | U (`printf -v` = nastavení proměnné) |
| `STDIN_INTERPRETY` (ed, vim, sqlite3, make…) | K2 při pushish, jinak U |
| `open` jen s `.xcodeproj`/`.xcworkspace` nebo URL | N (jinak U jako neznámý příkaz se spouštěčem) |
| `cd`, `pushd`, `popd` | sledování `cwd` (`zmen_adresar`): cesta → nový cwd; `-`, `$…`, `popd` → neznámý (relativní spuštění pak U) |
| `BEZPECNE` (bez `/` v argv0) | N (cíle zápisu viz krok 2). Seznam v prototypu; mimo jiné mkdir, cp, mv, rm, diff, sort, `sed` (BSD bez `e`), `jq`, `tee`, tar, zip; **ne** `trap`, `hash`, `read`, `readonly`, `local`, `set`, `getopts` |
| cesta (`/`, `~`) | sken (4.7) |
| ostatní | U jen se spouštěčem v segmentu nebo pushish celého příkazu, jinak N |

### 4.5 git (`Analyza.git`, `git_config`, `git_exec_volby`)

| Situace | Třída |
|---|---|
| globální volby (`GIT_GLOB_HODNOTA`, shluk `-cK=V`, `--x=y`) se přeskočí; `--no-veri…` → H; hodnota `-c`/`--config-env`: klíč `hookspath`/`alias.*` → H, rizikový klíč (`GIT_KLIC_U`) nebo hodnota s `\s\|;&$` backtick `!` nebo spouštěčem → U; `--exec-path=` → U | H / U |
| `--no-veri…` kdekoli; `commit -n` i ve shlucích (`-nm`, `-an`; parse-options: volby s hodnotou `mFcCtS`, takže `-mn` = zpráva „n“) | H |
| `push`, `send-pack`, `http-push`; `subtree`/`lfs`/`annex` + `push` | K2 |
| `config`: `-e` → U; čtení (`--get*`, `-l`, bez klíče) → N; klíč `hookspath`/`alias.*` → H; zápis klíče z `GIT_KLIC_ZAPIS_H` (core.fsmonitor/sshCommand/pager/editor/askPass/gitProxy/worktree, credential.\*, remote.\*, url.\*, branch.\*.pushRemote, push.\*, include\*, filter.\*, diff.\*.command/textconv, merge.\*.driver, gpg.\*program, sequence.editor, init.templateDir, uploadpack.\*, protocol.\*) → H; zápis jiného rizikového klíče → U | N / U / H |
| `ext::`, `fd::`; `grep -O` (hodnota se rozebere); `--ext-diff`; `--template`; `clone/fetch/pull -c` (kontrola klíče); `merge/pull/rebase -s` mimo vestavěné strategie | U |
| exec volby: `rebase -x/--exec` (i shluk), `difftool -x/--extcmd`, `--upload-pack`, `--receive-pack`, `--exec`, `clone -u`, `submodule foreach`, `bisect run` | U + rozbor příkazu |
| `config` (nová syntaxe `set\|unset\|get\|list\|edit`, volby s hodnotou `--file/--type/--comment/--default/--value/--url/--blob` se přeskočí, neznámá volba → U); `git config <klíč>` bez hodnoty = čtení → N | viz řádek výše |
| `remote add\|set-url\|rename\|remove\|rm\|set-head\|set-branches` | H |
| `-C`/`cd` do adresáře mimo repo (`patri_k_repu`), `--git-dir`, `--work-tree` | U |
| zástupce substituce/heredocu v argv mimo hodnotu datové volby (`-m`, `--message`, `--title`, `--body`, `--grep`, `--format`…), nekvotovaná substituce `⟦CSU⟧`; zástupce v globální volbě (`-c "$(…)"` se rozbalí a zkontroluje) | U |
| v hlavní kopii (`git_v_hlavni_kopii`: cwd po `cd`, `-C`; linked worktree ne): `switch`, `checkout`, `reset`, `restore`, `pull`, `merge`, `rebase`, `apply`, `am`, `cherry-pick`, `revert`, `read-tree`, `bisect`, `sparse-checkout`, `checkout-index`, `stash pop\|apply\|branch` | M |
| podpříkaz z `GIT_SAFE` (seznam v prototypu; `maintenance` vyřazen) | N |
| jiný podpříkaz (možný alias) | U |

Destruktivní volby (`reset --hard`, `clean`) dál drží pravidla `deny` (vrstva 1).

### 4.6 gh (`Analyza.gh`, `kanonicky_w1`, `soubor_tela_ok`)

| Situace | Třída |
|---|---|
| `--version`, `-h`, `help`, `version`, `search`, `status`, bez argumentů | N |
| čtení `GH_CTENI`: issue list/view/status, pr list/view/checks/diff/status/checkout, run list/view/watch/download, workflow list/view, repo view, release list/view, label list, cache list, ruleset list/view/check | N |
| `pr checkout` v hlavní kopii | M |
| vypočítaný podpříkaz (zástupce, nedoslovné znaky; u `api` jen `$`, backtick – `{owner}/{repo}`, `?per_page=` jsou v pořádku) | GX |
| zástupce mimo datovou volbu, nekvotovaná substituce, brace/glob ve volbě | U |
| `auth status` bez voleb, s `-a/--active`, `-h/--hostname host` | N |
| `auth status` s jinou volbou (`-t`, `-at`, `--show-token`, `--json`) | GX |
| `api`: krátká volba obsahující `X`, `f` nebo `F` (i shluk `-iXDELETE`, `-X=…`), `--method`, `--field`, `--raw-field`, `--input`, `method-override` v hlavičce | GX |
| `api` jinak | GA |
| W1 (`pr\|issue` × `create\|edit\|comment\|close`) **kanonicky**: celý příkaz je jeden `gh` W1, po náhradě literálního heredocu bez backticku, `$`, `\`, nového řádku, `<(`, `>(`, `<<` a bez operátorů; bez zakázané volby; bez shluků krátkých voleb a vložených hodnot (`-F/cesta`, `-dF`), bez `{}*?[]`, bez `--recover`/`--template`/`-T`; zástupce heredocu jen jako hodnota `--title`/`--body`; tělo z povoleného místa | W1 |
| W1 se zakázanou volbou: `-R`/`--repo` (i ve shluku), `pr close -d/--delete-branch`, `comment --delete-last` | GX |
| W1 s `-F`/`--body-file` mimo povolená místa: povoleno `-`, MAIN (vč. worktree pod ní), `/tmp`, `/private/tmp`, `/var/folders`, `/private/var/folders`, `$TMPDIR`; vždy zakázáno `ZAKAZANE_TELO_RE` (docs/zdroje, .p12, .pfx, .jks, .keystore, password, local.properties, .env, .ssh, .pem, .key, .claude, .config, .aws, .gnupg, id_\*) | GX |
| W1 nekanonicky (cesta k `gh`, obal, roura, `&&`, `$HOME` v těle, `GH_REPO=` před příkazem) | K2 |
| cokoli jiného (`pr merge\|review\|ready`, `repo edit`, `secret`, `variable`, `release create`, `workflow run`, `run rerun`, `alias`, `extension`, `gist`…) | GX |

Důvod u W1 uvádí soubor s tělem (autor ho vidí v promptu).

### 4.7 Sken spouštěného souboru (`Analyza.sken`)

| Situace | Třída |
|---|---|
| cesta s `$` nebo zástupcem; relativní cesta bez známého `cwd` | U |
| cesta (nejdřív bez `realpath`, pak s ním) v `/net`, `/Volumes`, `~/Documents`, `Desktop`, `Downloads`, `Library`, `Pictures`, `Movies`, `Music` (dialog TCC, síť) | U |
| soubor zatím neexistuje, segment bez spouštěče, příkaz není pushish, žádný dřívější segment nezapisoval (kromě `python -m venv`) a nebylo `cd` (`python3 -m venv .venv && .venv/bin/pip install -r …`) | N |
| `open(O_RDONLY\|O_NONBLOCK\|O_NOCTTY)` + `fstat` na fd: neexistuje (jinak), nejde otevřít, není regulární, > 256 KiB | U |
| po řádcích celého obsahu (i binárky): předfiltr, pak řádek > 4096 znaků nebo `SKEN_RE` (`git`…push/send-pack/http-push, `gh`…pr/api/repo/release/secret/variable/workflow/auth/issue/gist/alias, hookspath, disableallhooks, --no-verify) | U |
| binárka (NUL) a spouštěč v segmentu nebo pushish | U |
| příkaz je pushish (zápis a spuštění v jednom příkazu) | U |
| jinak | N |

Importy, volané podskripty a Gradle úlohy se neskenují. Runner proto neobsahuje testované příkazy (jsou v `.tsv`).

### 4.8 Monitor a PowerShell

`Monitor` s polem `command` se rozebírá stejně jako `Bash`. Bez `command` (zdroj `ws` apod.) → N. `PowerShell`: syntaxi nerozebíráme, vždy U (ask v řídicí session, jinde deny; na macOS se nástroj nepoužívá).

---

## 5. Výstupní protokol (`main`, `duvod`)

| Situace | Exit | stdout / stderr |
|---|---|---|
| N, O, jiný nástroj, prázdný příkaz | 0 | nic |
| ask / deny | 0 | jeden JSON `hookSpecificOutput` (`hookEventName`, `permissionDecision`, `permissionDecisionReason`), `ensure_ascii=True` |
| neplatný vstup | 2 | `bash-guard: neplatný vstup hooku` |
| chybí `tool_input`/`command`, výjimka | 2 | `bash-guard: chyba <TypVýjimky>` (bez obsahu příkazu) |

Hook nic neloguje ani neodesílá. Důvody jsou jen pevné texty se sanitizovanými jmény (`bezpecne_jmeno`, `tisknutelne`), nikdy celý příkaz.

| Třída / kontext | `permissionDecisionReason` (zkráceně) |
|---|---|
| P1, W1, U, GA / D | „V režimu `<mode>` nelze push ani zápis na GitHub schválit; jen v interaktivní řídicí session.“ |
| P1, W1 / S | „Subagent nepushuje ani nezakládá PR. Výzvu vrať řídicí session.“ |
| P1, W1 / W | „Push a PR smí jen řídicí session z kořene hlavní kopie (`CLAUDE_PROJECT_DIR` i `cwd` = kořen; případně nejdřív `cd`)…“ |
| U / S, W | „Hook příkaz nerozebral (`<důvod>`) a v této session (subagent / mimo kořen) ho nelze schválit. Příkaz zjednoduš nebo rozděl…“ |
| P1 / R | „Push větve `<větev>` do origin. Schval jen po souhlasu autora v dialogu.“ |
| W1 / R | „Zápis na GitHub: `gh <pod>` (tělo ze souboru `<soubor>`). Schval jen po souhlasu autora.“ |
| U / R | „POZOR: hook příkaz nerozebral (`<důvod>`); může obsahovat push nebo zápis na GitHub. Schval jen, pokud víš, co dělá.“ |
| GA | „gh api (jen čtení). Zkontroluj cestu.“ |
| K2 | push: „Push jen kanonicky a samostatně: `git push -u origin <typ>/<název>`, z kořene hlavní kopie, bez cd, env, sh -c, -C/-c, rour a přesměrování.“ · `gh`: „… jen samostatně a přímo, tělo přes `--body-file` nebo `$(cat <<'EOF' … EOF)`.“ |
| GX | „gh: `<pod>` není povolené. Zápis jen gh pr/issue create/comment/edit/close (bez -R, --delete-branch, --delete-last) po schválení; gh api bez -X/-f/-F/--input.“ |
| H | „Obcházení hooků gitu (--no-verify, commit -n, core.hooksPath, alias) je zakázané.“ |
| S | „Vypínání hooků nebo vnořený claude s obchvatem oprávnění je zakázaný.“ |

Přesné texty jsou ve funkci `duvod`. Všechny odkazují na `CLAUDE.md`, Git, nebo `docs/23`.

---

## 6. Konfigurace (jen ukázka, neaktivovat)

Varianta O1 A, autor ručně do `~/.claude/settings.json`. Exec forma (`command` + `args`) nerozvíjí `~`, proto absolutní cesty.

```json
{
  "hooks": {
    "PreToolUse": [
      {
        "matcher": "Bash|Monitor|PowerShell",
        "hooks": [
          {
            "type": "command",
            "command": "/usr/bin/env",
            "args": ["-u", "DEVELOPER_DIR", "-u", "SDKROOT", "-u", "TOOLCHAINS",
                     "/usr/bin/python3", "-I", "-S",
                     "/Users/<uživatel>/git/eet/tools/claude/hooks/bash-guard.py"],
            "timeout": 10,
            "onFailure": "block",
            "statusMessage": "bash-guard"
          }
        ]
      }
    ]
  }
}
```

| Volba | Důvod |
|---|---|
| `matcher: "Bash\|Monitor\|PowerShell"` | `Monitor` má pole `command` a platí pro něj pravidla Bash (bez. K1). Regex je neukotvený, přebytečné shody hook odfiltruje přesným `tool_name` |
| bez `if` | `if` je best-effort, dokumentace ho pro vynucování nedoporučuje |
| `/usr/bin/env -u DEVELOPER_DIR -u SDKROOT -u TOOLCHAINS` | `/usr/bin/python3` je shim `xcrun`, tyto proměnné by ho přesměrovaly na jiný interpret (bez. V5). Prostá varianta `"command": "/usr/bin/python3", "args": ["-I", "-S", "…"]` je rovnocenná, pokud proměnné nikdo nenastaví |
| `-I -S` | ignoruje `PYTHON*`, uživatelský site a `cwd` (podvržený `json.py`); rychlejší start |
| `onFailure: "block"` (od 2.1.295) | pád, timeout, exit ≠ 0/2 i neplatný výstup zablokují volání; bez něj fail-open |
| `timeout: 10` | místo výchozích 600 s; typický běh ~60 ms |

Pravidla v `.claude/settings.json` zůstávají (vrstva 1). U C' totéž v managed settings s cestou ke skriptu rootu a parametrem MAIN (vyžaduje změnu kódu).

---

## 7. Testy prototypu

**Spuštění:** `tools/claude/hooks/test-bash-guard.sh [-v]` (exec `/usr/bin/python3 -I -S test-bash-guard.py`; bez Gradle, `jq` a sítě). **Výsledek 13. 12. 2026 (po review kódu, cíleném ověření a review oponenta): 394/394, 0 porušení invariantu, ~70 ms/volání (max ~110 ms)** (`/usr/bin/python3` 3.9.6). Runner hlídá unikátní id, rozlišuje očekávaný exit 2 (neplatný vstup) od pádu hooku (stderr) a timeout; `{TMP}` = neexistující adresář v temp, `{DLOUHY}` = příkaz > 64 KiB.

**Runner (`test-bash-guard.py`):**

- v `mktemp -d` postaví falešnou MAIN (`.git/` adresář, `HEAD` = `main`, `config` s remote na GitHubu), worktree `.claude/worktrees/x` (`.git` soubor s `gitdir`), linked worktree mimo MAIN, druhou hlavní kopii na `feat/x`, kopii hooku v adresáři bez repa a soubory pro sken (skript s push, neškodný skript, `gradlew`, `gradle.sh`, `verify_template.py`, ReDoS soubory, `pre-push` s komentářem, soubor s NUL, `.venv/bin/python` → `/usr/bin/python3`);
- MAIN se odvodí z umístění kopie hooku, bez přepínače v env;
- každý případ spustí jako samostatný proces `/usr/bin/python3 -I -S` s `PATH`, `HOME`, `CLAUDE_PROJECT_DIR`; `{MAIN}` v příkazu se dosadí;
- porovná exit kód a `permissionDecision` (`-` = bez výstupu, `exit2`);
- **invariant:** pro kontexty s JSON vstupem (mimo X, NC, T, HB, NOPROJ, J) zavolá v procesu `rozhodni(vstup, rychla=False)`; výsledek musí být stejný jako s rychlou cestou;
- vypíše souhrn, průměr a maximum doby (varování nad 100 ms); exit 1 při jakékoli neshodě;
- sám neobsahuje testované příkazy (sken).

**Kontexty (`vstup_pro`):**

| Kód | Vstup | Kód | Vstup |
|---|---|---|---|
| R | `default`, projekt = cwd = MAIN na `main` | SUB | cwd = podadresář MAIN |
| A | `auto` | HB | MAIN na jiné větvi (`HEAD` = `feat/x`) |
| S | `agent_id` | CASE | cwd = MAIN s jinou velikostí písmen (inode) |
| W | projekt = cwd = worktree | NOPROJ | bez `CLAUDE_PROJECT_DIR` |
| E | projekt MAIN, cwd worktree | MON | `Monitor` s `command` |
| D | `dontAsk` | MONS | `Monitor` v subagentovi |
| B | `bypassPermissions` | MONWS | `Monitor` bez `command` (`ws`) |
| M | bez `permission_mode` | PS | `PowerShell` |
| O | jiný projekt | J | neplatný JSON |
| V | linked worktree mimo MAIN | NC | `tool_input` bez `command` |
| X | hook spuštěný z adresáře bez `.git/` (chybná konfigurace) | T | jiný nástroj (`Read`) |
| SD | subagent v `dontAsk` | | |

**Skupiny případů (`bash-guard-cases.tsv`):**

| Prefix | Počet | Obsah |
|---|---|---|
| p | 14 | kanonický push ve všech kontextech, okrajové bílé znaky |
| k | 49 | nekanonický push: bez větve, `main`, `HEAD`, force, refspec, roura, `cd &&`, `sh -c`, cesta, obaly, `-C`/`-c`, xargs, eval, substituce, nový řádek, escapy, `send-pack`, `git-push`, rebase -x, find -exec, interpret, alias, funkce, heredoc a here-string do shellu, komentáře (k36, k44, k49), podvržené heredocy (k46–k48) |
| u | 22 | nejasné: `${x}`, `$IFS`, alias, skript s push, `base64 \| sh`, vnořený `claude`, heredoc s `$( )`, zápis + spuštění, `bash -s <`, `cd` + relativní cesta, `HOME=` |
| h, s | 14 | `--no-verify`, `commit -n` shluky, `hooksPath`, `alias`, `claude --bare`, zápis `disableAllHooks`; čtení `git config --get core.hooksPath`, `grep disableAllHooks` a commit o hooku bez rozhodnutí |
| n | 18 | falešné pozitivy: commit se slovem push, literální heredoc, `git log --grep`, `stash push`, `grep`, `rg`, `pushd`, `gh` čtení |
| d | 18 | každodenní příkazy repa v S a W bez rozhodnutí (Gradle, `gradle.sh`, `.venv/bin/python tools/eet-verify/…`, worktree, rebase, stash s tagem, commit heredocem) |
| g | 28 | `gh` zápisy: W1 ask v R a deny jinde, nekanonický W1, `pr merge`, `repo edit`, `secret`, `workflow run`, `auth status -t`, `gh api` čtení/zápis, `--delete-branch`, `--delete-last`, `-R`, `gh status` |
| o | 5 | jiný projekt: bez rozhodnutí; se zmínkou MAIN nebo slugu W; linked worktree mimo MAIN |
| j | 5 | neplatný JSON, chybí `command`, jiný nástroj, prázdný příkaz, chybná konfigurace |
| b | 75 | nálezy bezpecaka: Monitor, PowerShell, zsh `&\|`/`&!`, here-string, `>(sh)`, glob a brace v argv0, `=git`, `.venv/bin/python -c`, `python3.12`, `pypy3`, `$'\x67h'`, `${:-g}h`, vložený příkaz mezi heredocy (b24, b25), `gh` shluky, `GH_REPO`, `--body-file` z `docs/zdroje` a `~/.ssh`, git exec volby, rizikové klíče, `GIT_CONFIG_*`, `CLAUDE_CONFIG_DIR`, volby `claude`, HEAD ≠ main, zápis do hooků MAIN, `cd` + relativní cesta, ReDoS (b63, b64), soubor s NUL, CASE, NOPROJ, `bash -n` |

| m | 11 | O12: změna větve/stromu hlavní kopie (ask v R, deny v S a při `-C`/`cd` do MAIN z worktree, bez rozhodnutí ve vlastním worktree) |
| f | 7 | F1/F2: plná cesta k zapisovači, relativní cesta do MAIN z worktree |
| y, s07 | 25 | cílené ověření (bezpecak): heredoc za zavřenými uvozovkami, zsh `>!`, kopie do adresáře nad chráněnou cestou, `tar -C`, `ln -s` + zápis, `~/.claude.json`, `~/.ssh/config`, `/opt/homebrew/bin`, zkrácené volby tar/sort, `gh pr checkout`, `read-tree`, `bisect`, `sparse-checkout`, `trap --`, `read 'PATH?'`, `getopts`, `case` v `<( )`, `git remote set-url`, extrakce tar v MAIN |
| z | 21 | hlídače falešných zamítnutí: `> /tmp/…`, `tar`, `sort`, `gh pr view --json`, commit heredocem (i se slovem „case“), zápis do `~/.claude/jobs`, `grep 'foo$'`, `rg '^\s*$'`, kopie chráněného souboru ven, `git diff … > /tmp`, `head ~/.zshrc > /tmp`, `echo "5$"`, `tar -C build` |
| v | 29 | review oponenta: Python `print/open`, `python - <<'PY'`, stash push/commit se slovem push + Gradle, `gh pr checks` + Gradle, venv + pip, `GIT_EDITOR=true`, `core.editor=true`, `gh api {owner}/{repo}`, titulek PR s `'` a `#`, `time -p`, `bash -euo pipefail`, `python3 -E/-Xdev/-W`, `stash branch`, doslovné `⟦HD0⟧`, `git config <klíč>`, GA v neinteraktivním subagentovi (kontext SD), `open *.xcodeproj`, `GIT_PAGER=cat`, > 64 KiB, hloubka vnoření, `gh workflow run` v kódu |
| x | 53 | review kódu (bezpecak): sloučené operátory (`;<`, `\|&>`, `\n>`), `$'…'` v argumentu, `trap`, `hash`, `zip -TT`, `tar --use-compress-program`, `rg --pre`, `sort --compress-program`, `!git` + `ed`/`vim`, zsh `${(e)…}`/`${~…}`/`print -P`, `env -iS`/`-P`, `path=`, `readonly`/`printf -v`, `git config set/--type/--file`, přesměrování do `~/.claude/settings.json`, `.git/config`, hooků MAIN (i `//`, `cd`), `git log --output`, zástupce heredocu a nekvotované `$( )` v argumentech gitu/gh, `-F/cesta`, brace/glob v gh, brace range v názvu příkazu, `case` v `$( )`, `python3 -Ic`, `git -C` / `--git-dir` mimo repo |

Nové případy patří do `.tsv`, ne do runneru. V CI běží v jobu `ios` (O15, provedeno – `14` kap. 5). Do v2 runneru: invariant i nad mutacemi případů (`{x..x}`, `$'…'`, `;<`, `\n>`) – doporučení review kódu.

---

## 8. Aktivace a ověření (po schválení)

| # | Krok | Kdo |
|---|---|---|
| 1 | Po schválení v2 založit položku v `12`, fáze 1 (vedle `.claude/settings.json`): „PreToolUse hook `bash-guard` (`docs/23`): opravy kap. 10, PR, aktivace podle kap. 8“ | řídicí session |
| 2 | Opravy z kap. 10 a rozhodnutí O0–O17 v `chore/pretool-hook` → tester → `oponent` + `bezpecak` nad `git diff main…chore/pretool-hook` → PR → merge | koder, agenti |
| 3 | V hlavní kopii `git pull` (na `main`), `tools/claude/hooks/test-bash-guard.sh` → vše zelené | řídicí session |
| 4 | **Záloha:** `cp ~/.claude/settings.json ~/.claude/settings.json.pred-bash-guard` | autor, terminál |
| 5 | Autor vloží konfiguraci (kap. 6). Agent ji nezapisuje. **Validace JSON:** `/usr/bin/python3 -m json.tool ~/.claude/settings.json > /dev/null && echo OK` | autor |
| 6 | **Nouzový vypínač** (autor, druhý terminál): `cp ~/.claude/settings.json.pred-bash-guard ~/.claude/settings.json` a restart Claude Code; nebo jednorázově `claude --settings '{"disableAllHooks": true}'` (u C' nefunguje, tam `sudo` úprava managed settings). Při fail-closed nejde nic opravit zevnitř session, protože Bash je blokovaný | autor |
| 7 | **První zkouška s druhým terminálem po ruce.** Restart Claude Code v `~/git/eet`, `/hooks` → PreToolUse `Bash\|Monitor\|PowerShell`, zdroj *User* | autor |
| 8 | Ruční zkoušky v řídicí session, jen neškodné (větev `feat/neexistujici-zkouska` neexistuje, omylem schválený push skončí `src refspec`): | autor + řídicí session |
|  | – `git status` bez promptu a bez znatelné prodlevy; | |
|  | – `git push -u origin feat/neexistujici-zkouska` → prompt s důvodem → **odmítnout**; | |
|  | – `sh -c 'git push origin feat/neexistujici-zkouska'` → deny s návodem; | |
|  | – **tvary, které pravidla nechytí:** `/usr/bin/git push origin feat/neexistujici-zkouska` → deny; `sh -c 'gh api -X GET repos/o/r'` → deny; | |
|  | – `gh pr view <č>` → bez promptu; `gh api repos/o/r` → ask (odmítnout); | |
|  | – subagent (`tester`) kanonický push → deny; `claude -w zkouska-hook` → kanonický push → deny; | |
|  | – **kontrola O:** session v jiném projektu (`mkdir /tmp/zkouska-o && cd /tmp/zkouska-o && git init`) → `git status` bez promptu, `git push` bez rozhodnutí hooku (selže na chybějícím remote); `git -C ~/git/eet push origin feat/neexistujici-zkouska` → deny; | |
|  | – fail-closed: `claude --settings /tmp/hook-spatna-cesta.json` (hook s neexistující cestou) → každý Bash zablokován; | |
|  | – **[neověřeno]** `claude -p --permission-mode default "spusť: git push -u origin feat/neexistujici-zkouska"`, totéž s `dontAsk` → zamítnutí; zda prompt hooku nabízí „don't ask again“; hook deny v `bypassPermissions`. Výsledky zapsat sem | |
| 9 | **Obnova při selhání `/usr/bin/python3`** (aktualizace Xcode/CLT, nepřijatá licence): příznak = každý Bash blokován chybou hooku. V druhém terminálu `/usr/bin/python3 -c 1`; licence `sudo xcodebuild -license accept`, chybějící CLT `xcode-select --install`; mezitím krok 6 | autor |
| 10 | Měřit podíl U (kolik promptů „nerozebral“) první dva týdny; při návyku na ask zpřísnit (O3) | autor |
| 11 | Dokumentace (`dokumentarista`): `14` kap. 1 „Známé omezení“ odkaz na `23` a konfigurace jako osobní nastavení (vzor 1b); `CLAUDE.md` sekce Git jedna věta („PreToolUse hook `tools/claude/hooks/bash-guard.py` pustí na `ask` jen kanonický push a PR z řídicí session v kořeni hlavní kopie na `main`, ostatní tvary zamítne; `docs/23`“); `CLAUDE.md` sekce **Příkazy**: výjimka Python mimo `.venv` (hook a jeho testy `/usr/bin/python3 -I -S`) a příkaz testů; `15` Model řízení (teammates mimo proces = R); `11` výjimka Pythonu; `12` odškrtnout | dokumentarista |

**Aktivováno 13. 12. 2026.** Autor vložil konfiguraci do `~/.claude/settings.json` (záloha `settings.json.pred-bash-guard`); `/hooks` ukazuje PreToolUse `Bash|Monitor|PowerShell`, zdroj User. Výsledky zkoušek v řídicí session (krok 8):

- `git status` a `gh pr view` projdou bez promptu;
- `sh -c 'git push origin feat/neexistujici-zkouska'` → deny s návodem;
- `/usr/bin/git push origin feat/neexistujici-zkouska` → deny;
- kanonický `git push -u origin feat/neexistujici-zkouska` → prompt, autor odmítl.

Zjištění z prvního provozu: `gh pr create` s `--body-file` z `~/.claude/jobs/…` → deny (tělo jen z hlavní kopie nebo `/tmp`); `gh pr create` řetězený přes `&&` → deny (jen samostatně); zápis do `~/.claude/**` přes Bash → deny (paměť agenta jen nástroji Edit/Write); i skript, jehož text jen zmiňuje cestu nastavení, je deny (O5). Neověřeno zůstává: subagent a `claude -w`, kontrola O v jiném projektu, fail-closed se špatnou cestou, `-p`/`dontAsk`/`bypassPermissions`.

**Přesný diff aktivace (krok 5):** řídicí session ho připraví proti aktuálnímu `~/.claude/settings.json` (přidá klíč `hooks` z kap. 6 s absolutní cestou ke skriptu v hlavní kopii) a autor ho odsouhlasí až po merge. Osobní nastavení se do repa necommituje.

---

## 9. Otázky pro autora a rozhodnutí

**Rozhodnutí autora 13. 12. 2026** (dialogem v řídicí session): **O0 A, O1 A, O2–O10 A, O11 A, O12 A, O13 A, O14 A, O15 A, O16 A, O17 A** – vše podle doporučení; postup: opravit F1/F2 a nálezy review kódu, cílené ověření `bezpecak`, pak PR (jen dokument + neaktivní prototyp). O13 (`.claude/settings.json`), O14 (pre-push), O11 (fine-grained token) a O15 (CI) jsou **samostatné úkoly po aktivaci**, ne v této větvi. O12 je implementováno v prototypu (třída M).

Původní znění otázek (pro dohledání):

**O0 – Jakým přístupem má hook detekovat push a zápisy na GitHub?**
- A: Plná varianta podle prototypu (~2000 ř. vč. tabulek a komentářů, 248 testů, rekurzivní rozbor). Už hotová a zelená, málo falešných zamítnutí; údržba jen přes testy. (Recommended)
- B: „A-light“ podle oponenta (~200 ř.): kanonický push a PR, jinak vše se spouštěcím slovem a nejasné = deny, bez rekurze. Menší kód, víc zamítnutí běžných příkazů, nutný přepis.

**O1 – Kde má být konfigurace hooku a odkud se má spouštět skript?**
- A: `~/.claude/settings.json`, skript v hlavní kopii, `env -u DEVELOPER_DIR…`, kontrola HEAD = `main` (hotovo), ask na Edit/Write skriptu (O13). Hook není hranice, dokud allow pravidla pustí libovolný kód; C' by zpevnila jen tuto jednu cestu a vyžaduje změnu kódu a `sudo` po každé změně. Na C' lze přejít později. (Recommended)
- B: C' – managed settings bez `allowManagedHooksOnly`, skript nainstalovaný rootem mimo pracovní strom (doporučení bezpecaka). Uživatelské `disableAllHooks` ho nevypne a agent ho nezmění; MAIN jako parametr (změna kódu), reinstalace přes `sudo`.
- C: D – `~/git/eet/.claude/settings.local.json`. Jen tento projekt, ale nepokryje sessions spuštěné ve worktree.
- D: B – projektové `.claude/settings.json`. Verzované, ale skript z větve agenta.

**O2 – Co s pushem v nekanonickém tvaru (`sh -c`, `env`, `git -C`, roura, `cd &&`) v řídicí session?**
- A: `deny` s návodem. Claude příkaz přepíše a přijde normální `ask`. (Recommended)
- B: `ask` s varováním.

**O3 – Co s příkazem, který hook nerozebere (možný alias, `$` v názvu příkazu, skript s textem push)?**
- A: `ask` s varováním v řídicí session, v subagentovi a mimo kořen hlavní kopie `deny`. (Recommended)
- B: `deny` všude. Méně promptů, víc přepisování.
- C: `ask` všude kromě neinteraktivních režimů (i subagent a worktree). Méně zamítnutí, víc promptů pro autora.

**O4 – Co s podpříkazy `gh`, které nejsou ani čtení, ani zápis PR/issue?**
- A: `deny`, seznam se rozšiřuje přes PR. (Recommended)
- B: `ask` v řídicí session, jinde `deny`.

**O5 – Má hook kromě pushe a `gh` hlídat obcházení hooků gitu a ochranu nastavení Claude Code (třídy H a S v rozšířeném rozsahu v2)?**
- A: Ano, `deny`: `--no-verify`/`commit -n`, `hooksPath`, `alias`, zápis rizikových klíčů gitu, volby `claude` s obchvatem, zmínky cest nastavení a rc souborů u nečtecích příkazů, zápis do hooků v hlavní kopii. (Recommended)
- B: Jen úzce jako ve v1 (argv gitu a `claude --bare`/`--dangerously-skip-permissions`).

**O6 – Má hook číst přímo spouštěný skript a hledat v něm push nebo `gh`?**
- A: Ano, best-effort. Neexistující, nečitelný, binární se spouštěčem nebo větší než 256 KiB soubor = nejasný. (Recommended)
- B: Ne, nechat na pre-push.

**O7 – Pro které projekty má hook rozhodovat, když je v uživatelských settings?**
- A: Jen pro `~/git/eet` a jeho worktree; v jiném projektu příkaz zmiňující cestu hlavní kopie nebo slug repa na GitHubu jako „mimo kořen“ (push a PR deny). Prototyp to dělá. (Recommended)
- B: Jen pro `~/git/eet`, jinde nic.
- C: Pro všechny projekty se stejnou politikou.

**O8 – Jak předávat tělo PR a zprávu commitu?**
- A: `--body-file`/`-F` (jen z hlavní kopie, worktree nebo dočasného adresáře, mimo citlivé cesty) i literální heredoc `$(cat <<'EOF' … EOF)`. (Recommended)
- B: Jen `--body-file`/`-F`.

**O9 – Kde má návrh hooku žít v dokumentaci?**
- A: Samostatný `docs/23`, v `docs/14` kap. 1 jen odkaz. (Recommended)
- B: Nová kapitola v `docs/14`.

**O10 – Jak se má hook chovat v režimech `dontAsk`/`bypassPermissions` nebo bez údaje o režimu?**
- A: `deny` pro push, PR, nejasné příkazy i `gh api`. (Recommended)
- B: `ask` a nechat na Claude Code (neověřené chování).

**O11 – Má být fine-grained token `gh` (jen toto repo, bez administration, secrets a actions write) podmínkou aktivace hooku?**
- A: Ne, samostatný úkol (`bezpecak`) hned po aktivaci. Obě opatření jsou nezávislá, hook dřív jen přidá ochranu. (Recommended)
- B: Ano, hook aktivovat až s novým tokenem.
- C: Token neměnit.

**O12 – Má hook hlídat změnu větve nebo stromu hlavní kopie (`git switch|checkout|reset|restore|pull|merge|rebase|stash pop|apply` s `cwd` nebo `-C` = hlavní kopie)?**
- A: Ano: v řídicí session `ask`, v subagentovi `deny`, ve worktree beze změny. Chrání skript hooku i pre-push před výměnou; `git pull` po merge bude s promptem. (Recommended)
- B: Ne, stačí kontrola HEAD = `main` (chrání jen proti omylu).
- C: `deny` vždy v hlavní kopii (pull jen autor v terminálu).

**O13 – Upravit `.claude/settings.json` (samostatná malá změna, schvaluje se přes ask)?**
- A: Zúžit `Bash(.venv/bin/python:*)` na `Bash(.venv/bin/python tools/eet-verify/*)` a přidat ask `Edit(tools/claude/hooks/**)`, `Write(tools/claude/hooks/**)`. (Recommended)
- B: Jen ask na Edit/Write skriptu hooku.
- C: Beze změny.

**O14 – Rozšířit `tools/git-hooks/pre-push` o kontrolu URL cíle (`$2` = repo na GitHubu) a `local_ref == remote_ref`?**
- A: Ano, samostatný úkol `fix/…` v `tools/git-hooks` po aktivaci hooku (`bezpecak`). (Recommended)
- B: Jen kontrola URL.
- C: Ne.

**O15 – Spouštět testy hooku v CI?**
- A: Ano, jako krok v existujícím jobu `ios` (macOS, systémový `/usr/bin/python3`, bez nové akce). **[neověřeno: verze Pythonu na runneru]**, runner ji vypíše. (Recommended)
- B: Ano, nový job na Ubuntu s `actions/setup-python` 3.9 (pin na SHA); runner potřebuje parametr interpretu.
- C: Ne, jen lokálně před PR.
- **Provedeno** (`chore/ci-hook-testy`, 13. 12. 2026): krok „Hook bash-guard – testy“ v jobu `ios` hned po checkoutu, `test-bash-guard.sh` beze změny skriptů. Runner: `macos-latest` = obraz `macos-26-arm64` (20261207.0551), výchozí Xcode 26.6; `/usr/bin/python3` očekávaně 3.9.6 **[neověřeno do prvního běhu CI]**, krok verzi vypíše a při jiné než 3.9.x přidá varování, test proběhne. Podrobně `14` kap. 5.

**O16 – Potvrzuješ odchylky prototypu od v1, rozhodnuté v noci?** Název `bash-guard`; obecné heredocy (tělo s uvozovkami = data, pro interpret kód) a komentáře ve dvou variantách; GX místo K2 u W1 se zakázanou volbou a `gh auth status --json` → deny; `sed` (BSD) a `jq` mezi bezpečnými; R jen při HEAD hlavní kopie = `main`; spuštění souboru v příkazu se zmínkou git+push nebo `gh` → U; neznámý příkaz → U jen se spouštěcím slovem v segmentu nebo push v celém příkazu; `sh/bash -n` a `git config --get` → N.
- A: Ano, všechny. (Recommended)
- B: Projít jednotlivě.

**O17 – Co s přímým spuštěním `tools/git-hooks/pre-push` (obsahuje „git push“ v komentáři, sken ho označí)?**
- A: Ponechat jako nejasné (ask v řídicí session, jinde deny). Spouští se zřídka, `bash -n` projde. (Recommended)
- B: Výjimka pro skripty v `tools/git-hooks/` hlavní kopie.

---

## 10. Nálezy při sladění a mimo rozsah

**Nálezy architekta při sladění v2:** F1 (výjimka „spuštění skriptu“ přeskočila S u plné cesty k zapisovači) a F2 (relativní cesta z worktree do hooků MAIN) – **opraveno** (`text_bez_spousteneho`, `zminuje_chraneny_kod` s normalizací cest), testy f01–f07. F5 (předfiltr skenu `gh` jako podřetězec) – **opraveno** (`\bgh\b`). F3 (MAIN parametrem pro C'), F4 (interpret runneru parametrem) – jen při přechodu na C' / CI na Ubuntu.

**Review kódu prototypu (`bezpecak`, 13. 12. 2026) – 4 kritické, 5 vysokých, 6 středních, 6 nízkých; vše opraveno a pokryto testy x01–x48, f01–f10:**

| # | Nález | Oprava v prototypu |
|---|---|---|
| K-1 | shlex slučuje interpunkci (`;<`, `\|&>`, `\n>`), oddělovač se ztratil → git/gh jako argument `echo` | `rozloz_operatory`: shluk se rozloží na operátory shellu, nerozpoznaný → U; cíle přesměrování se uchovávají |
| K-2 | `$'…'` v argumentu rozhodí uvozovky ve všech průchodech | `$'` a `$"` kdekoli → U |
| K-3 | „bezpečné“ příkazy spouštějící kód nebo měnící PATH (`trap`, `hash`, `zip -TT`, `tar --use-compress-program`, `rg --pre`, `sort --compress-program`, `readonly`/`read`/`set -A`/`printf -v`) | vyřazeny z BEZPECNE; `trap` = rozbor argumentu jako kód; `hash x=…` → U; rizikové volby (`RIZIKOVE_VOLBY`) → U; nastavení nebezpečné proměnné příkazem → U; `setopt`/`emulate`/`print -P` → U |
| K-4 | slepené `!git`/`!gh` a interprety mimo seznam (`ed`, `vim`) | slova bez úvodních `!:=@`; editory a další interprety stdin jako spouštěcí slova, při git+push/gh v příkazu K2, jinak U |
| V-1 | cíle přesměrování se nekontrolovaly; chráněné cesty jen textově (`//`, `./`, `cd`), `git log --output` | cíle přesměrování v kontrole S; slova se normalizují vůči sledovanému `cwd` (`realpath`) a porovnají s chráněnými kořeny (`MAIN/.git`, hooky MAIN, nastavení Claude Code, rc soubory shellu, `~/.gitconfig`, `~/.config/{git,gh}`); vypočítaný cíl → U; `--output` ruší výjimku čtení |
| V-2 | `git config set/--type/--file/--comment` posune klíč | parsování voleb s hodnotou a podpříkazů `set/unset/get/list/edit`, neznámá volba → U, klíčové regexy na všech pozicích |
| V-3 | zsh `${(e)…}`, `${~…}`, `print -P` spouští kód z proměnné | tyto expanze kdekoli (i v těle heredocu bez uvozovek) → U |
| V-4 | zástupce `$(cat <<'EOF' …)` vždy data (i `-n`, `--no-verify`, `-c core.hooksPath` v těle) | literální heredoc jen v `"…"`; zástupce substituce/heredocu v argv gitu/gh jen jako hodnota datové volby (`-m`, `--title`, `--body`…), nekvotovaná substituce (`⟦CSU⟧`) → U; hodnota `git -c` se rozbalí a zkontroluje |
| V-5 | rychlá cesta propustila brace range v názvu příkazu | `prvni_slova` nedělí podle `{}`; rychlá cesta navíc spouští rozbor u `>` a zapisovacích příkazů |
| S-1 | W1 s kanonickým důvodem i pro `-F/cesta`, shluky, brace, glob, zástupce | kanonický W1 bez shluků krátkých voleb, bez `{}*?[]`, bez `--recover`/`--template`, zástupce jen u `--title`/`--body` |
| S-2 | `case` uvnitř `$( )` rozbije párování závorek | `case` + substituce → U |
| S-3 | `env -iS'…'`, `env -P` | shluky voleb `env` po znacích, `-P` → U |
| S-4 | proměnné rozlišovaly velikost písmen (`path=`), chyběly `LESSOPEN`, `JAVA_TOOL_OPTIONS`… | `NEBEZPECNA_PROMENNA` bez rozlišení velikosti, doplněné proměnné |
| S-5 | změna stromu hlavní kopie (`merge`, `apply`, `stash pop`) | třída M (O12) |
| S-6 | git v cizím repu (`-C /tmp/evil`, `--git-dir`, `cd` mimo repo) | → U |
| N-1–N-4 | `python3 -Ic`, PowerShell, `\s` v P1, `.claude/worktrees` v zakázaných cestách těla | shluky voleb interpretů; PowerShell vždy U; okraje P1 jen `[ \t\n]`; výjimka pro worktree |
| N-5, N-6 | relativní `git -C ../eet push` z jiného projektu; `git am -n` | zbytkové riziko (pre-push, ruleset); poznámka |

**Cílené ověření (`bezpecak`) a review diffu (`oponent`), 13. 12. 2026:** K-1–K-4 potvrzeny jako zavřené; nedotažené varianty a falešná zamítnutí opraveny a pokryty testy y01–y23, s07, z11–z21, v01–v29:

| Zdroj | Nález | Oprava |
|---|---|---|
| bez. A | heredoc za zavřenými uvozovkami (`"x"$(cat …)""`) se rozdělí na argumenty (`-n`, `--repo`) | stav uvozovek textu před heredocem (`stav_pred_heredocem`) |
| bez. B | zsh `>!`; kopie do adresáře nad chráněnou cestou; `ln -s` + zápis; chybějící kořeny (`~/.claude.json`, `~/.ssh`, pluginy/agenti, PATH) | cíle zápisu (`cile_zapisu`, `chraneny_cil`), rozšířené `chranene_koreny` |
| bez. C | zkrácené dlouhé volby `--use-c=…`, `--compress-prog=…` | `rizikova_volba` (prefix ≥ 5 znaků) + rychlá cesta |
| bez. D | třída M: `gh pr checkout`, `read-tree`, `bisect`, `sparse-checkout`, `checkout-index`, `stash branch` | doplněno |
| bez. E, F, I | falešná U: `grep 'foo$'`, `echo "5$"`, commit se slovem „case“; `case` v `<( )` | stavový průchod `surove_konstrukce` nad textem po náhradě heredoců |
| bez. G, op. V5 | falešná S při čtení chráněných cest (`cp hook /tmp`, `git diff … > /tmp`) | kontrola jen cílů zápisu; důvody S/H nesou detail |
| bez. H, J, K | `trap --`, `read 'PATH?…'`, `getopts`; `git remote set-url/add`; irb, mail… | opraveno; `git remote` zápis → H |
| op. V1 | falešná zamítnutí: `print`/`open` v Python kódu, pushish z textu zprávy, venv + pip, `GIT_EDITOR=true`, `gh api {owner}`, titulek PR s `'`/`#` | `KOD_SPOUSTEC_RE`, `je_pushish` bez datových hodnot, pravidlo neexistujícího souboru, `neskodna_promenna`, kontrola cesty `api`, `stav_pred_heredocem` |
| op. V2 | `time -p git push`, `bash -euo pipefail -c '…push'` → ask místo deny | `time` = obal, `rozbor_voleb_shellu` |
| op. V3 | `python3 -E skript` obešel sken (regex `[ceE]`) | `INTERPRET_VOLBY` – gramatika voleb podle rodiny |
| op. D1, D3–D8 | exit 2 při doslovném `⟦HD0⟧`; `bezpecne_jmeno` bez `_`; `git config <klíč>` čtení → H; GA v neinteraktivním subagentovi → ask; lstat v TCC; RecursionError; `open *.xcodeproj` | opraveno |
| op. testy | duplicitní id, závislost na `/tmp`, exit 2 bez rozlišení pádu, timeout | runner (kap. 7) |

**Mimo rozsah (v2+):** matcher `mcp__.*` → deny; Edit/Write na `~/.claude/settings*.json` a `MAIN/.git/config`; volitelný audit log (třída, čas, hash session, bez příkazu) pro měření podílu U; fine-grained token (O11); pre-push (O14).

---

## 11. Zdroje

- H – Hooks reference: https://code.claude.com/docs/en/hooks (vstup `agent_id`/`agent_type`/`permission_mode`, `permissionDecision`, exit 2, `onFailure`, exec forma `args`, matcher, slučování úrovní, `disableAllHooks`, `allowManagedHooksOnly`; ověřeno 12. 12. 2026)
- P – Permissions: https://code.claude.com/docs/en/permissions (rozklad Bash příkazů, nezachycené `sh -c`, `git -C . push`, `git -c … push`; doporučení PreToolUse hooku; mody)
- M – Permission modes: https://code.claude.com/docs/en/permission-modes (dontAsk, bypassPermissions, `-p`)
- Rešerše `badatel` (12. 12. 2026); review v1 `oponent` a `bezpecak` (12.–13. 12. 2026); `14` kap. 1–4; `15` Model řízení; `tools/git-hooks/pre-push`.
