# 23 – Návrh: PreToolUse hook pro push a zápisové `gh` (`chore/pretool-hook`)

**Verze 1, 12. 12. 2026 – NÁVRH, čeká na schválení autorem.** Zatím jen návrh a prototyp, hook se neaktivuje (kap. 8).

Původ: odložený nález `bezpecak` k PR #16. Textová pravidla v `.claude/settings.json` nezachytí `sh -c '…'`, `bash -lc`, `/usr/bin/git push`, `env git push`, `git -C . push`, `git -c x=y push`, `xargs`, `eval`, `$(…)`, skripty ani aliasy (`14`, kap. 1, „Známé omezení“).

Umístění: samostatný dokument `23` (jako návrhy `16`, `18`–`22`), po schválení jen krátký odkaz v `14`, kap. 1. **Rozhodnuto v noci, ráno potvrdit (O9).**

Fakta o hoocích pochází z rešerše `badatel` (12. 12. 2026, Claude Code 2.1.346) a z kontroly dokumentace (kap. 11). Neověřené body jsou označené **[neověřeno]**.

---

## 1. Cíl, hrozby, postavení v obraně

**Cíl:** pro každý Bash příkaz, který obsahuje `git … push` nebo zápisové `gh`, i v obfuskovaném tvaru, vrátit `ask` nebo `deny`. Kanonický push a PR z řídicí session vrací `ask`, ostatní příkazy hook nerozhoduje (běžný tok oprávnění). Hook **nikdy nevrací `allow`** ani `defer`, takže pravidla v settings zůstávají autoritou.

**Před čím chráníme:**

| Aktér | Hrozba | Chráníme? |
|---|---|---|
| agent (session nebo subagent) omylem | push z worktree, push `HEAD`/`main`, `cd … && git push`, `gh pr merge`, `gh api -X` | ano, hlavní účel |
| agent pod prompt injection (obsah webu, issue, souboru) | obfuskovaný push, `gh` zápis přes `sh -c`/`eval`/`xargs`, vnořený `claude --bare` | ano, best-effort |
| útočník s vlastním shellem na Macu | cokoli | **ne**, mimo model |
| autor v terminálu mimo Claude Code | nouzový obchvat (`14`, kap. 2) | ne, záměrně |

**Obrana do hloubky:**

| Vrstva | Co drží | Obejitelné |
|---|---|---|
| 1. pravidla `.claude/settings.json` | text příkazu: allow, ask, deny | ano (obfuskace) |
| 2. **PreToolUse hook (tento návrh)** | rozbor příkazu a kontext session (subagent, worktree, režim) | ano, přes zbytková rizika níže |
| 3. `tools/git-hooks/pre-push` z hlavní kopie | jen vzory větví, žádný force, mazání ani `main`, tajemství | jen `--no-verify` (vrstvy 1 a 2 ho blokují) |
| 4. ruleset GitHubu | `main`: jen PR, bez force a mazání | ne (admin jen „For pull requests only“) |

Zápisové `gh` (komentáře, issues, `gh api`, nastavení repa) **vrstvy 3 a 4 nepokrývají**, token `gh` má práva admina. Pro `gh` je tedy hook spolu s pravidly jedinou ochranou.

**Co hook nezachytí (zbytková rizika):**

| Riziko | Zmírnění |
|---|---|
| skript zapsaný v jednom kroku a spuštěný nepřímo v dalším (`make`, `npm run`, úloha Gradle, `.envrc`, git alias z `.git/config`, `import` v Pythonu) | sken přímo spouštěného souboru (4.5), pre-push hook |
| kód v Pythonu nebo Node ze souboru přes `subprocess`, pokud soubor neobsahuje text `git`+`push` (skládání řetězců) | pre-push hook; u `gh` nic → zvážit fine-grained token (kap. 10) |
| kódování bez spouštěcího slova, které hook nevidí (např. `$(printf '\x67it')`) a nečte se ze stdin interpretu | spouštěč T3 (interpret čte stdin) → `ask`/`deny`; jinak pre-push |
| `disableAllHooks`, `--bare`, `--settings` zadané autorem; úprava `~/.claude/settings.json` nebo skriptu v hlavní kopii agentem přes Bash bez zmínky cesty v textu | třída S (4.4) chytí textové zmínky; tvrdá ochrana jen managed settings (O1 C) |
| mody (`tool.check`) a pluginy, které schvalují Bash po hooku | neinstalovat mody ani pluginy schvalující Bash |
| **MCP nástroje** (např. GitHub MCP server) – nejdou přes Bash | GitHub MCP v projektu nepoužívat; případně matcher `mcp__.*github.*` → `deny` (v2) |
| změna `remote.origin.url`/`pushurl` přes `.git/config` | pravidla `deny` (`remote set-url/add`); pre-push běží pro každý remote |
| chyba parseru | fail-closed: nejasné → `ask`/`deny`, výjimka → exit 2 |

---

## 2. Varianty a doporučení

### 2.1 Přístup k detekci

| Var. | Princip | + | − |
|---|---|---|---|
| **A (doporučeno)** | **„prokaž neškodnost“**: hrubý textový spouštěč → literální heredoc → kanonický tvar celého příkazu (regex) → rozbor na segmenty; co není prokázaně neškodné ani kanonické, je nejasné | málo falešných `deny` (zprávy commitů, `grep push`), obfuskovaný push → `deny` s návodem | ~400 řádků Pythonu, nutná důkladná sada testů |
| B | čistě textově: obsahuje `git`+`push` a není přesně kanonický → `ask` (řídicí session), jinak `deny` | ~60 řádků | každý commit se slovem „push“ → `ask`, v subagentovi `deny` (v tomto repu časté, např. commit e035b51) |
| C | jen rozšířit pravidla v settings | bez kódu | principiálně nezachytí obfuskaci (P, kap. Bash) |

### 2.2 Jazyk

| Var. | + | − |
|---|---|---|
| **Python 3 ze systému, jen stdlib (`/usr/bin/python3 -I -S`) (doporučeno)** | `shlex` s `punctuation_chars`, `json`, `re`; testovatelné; `-I` ignoruje `PYTHON*`, uživatelský site a cwd (podvržený `json.py`), `-S` zrychlí start (~20–40 ms) | `/usr/bin/python3` z Xcode CLT je 3.9 → psát kompatibilně (bez `match`, bez `X \| None`) |
| bash 3.2 + `jq` | bez Pythonu | tokenizaci shellu v bashi spolehlivě nenapsat; chybějící `jq` = exit 127 |
| Kotlin/JVM, Go | typovost | start JVM 300 ms+ při každém Bash volání; Go = nový toolchain |

Pravidlo „Python jen přes `.venv` v kořeni“ (`CLAUDE.md`) míří na instalaci balíčků. Hook nic neinstaluje, používá jen stdlib a záměrně běží **mimo `.venv`**: `.venv` ve worktree nemusí existovat a je zapisovatelné agentem. Po schválení tuto výjimku zapsat do `11`.

### 2.3 Umístění konfigurace a skriptu

| Var. | Konfigurace | Skript | + | − |
|---|---|---|---|---|
| **A (doporučeno)** | `~/.claude/settings.json` (uživatel) | **absolutní cesta do hlavní kopie** `/Users/<uživatel>/git/eet/tools/claude/hooks/push-guard.py` | platí pro všechny sessions včetně `claude -w`; skript se mění až po merge a `git pull` v hlavní kopii (stejně jako `core.hooksPath`, `14` kap. 2); větev ve worktree ho nezmění | osobní nastavení mimo repo (jako status line `14` 1b); běží ve všech projektech → kontrola rozsahu (4.1) |
| B | `.claude/settings.json` v repu | `${CLAUDE_PROJECT_DIR}/tools/…` | verzované s repem | u `claude -w` je `CLAUDE_PROJECT_DIR` worktree → skript i konfigurace z větve, kterou agent mění (watcher je načte živě **[neověřeno]**); ve větvi bez skriptu `onFailure: block` zablokuje veškerý Bash, bez něj fail-open; přispěvatelé bez skriptu |
| C | managed settings (`/Library/Application Support/ClaudeCode/`) + `allowManagedHooksOnly` | absolutní cesta | `disableAllHooks` ho nevypne, agent bez roota nezmění | vyžaduje admina, platí pro vše, vypne ostatní hooky (status line není hook, ta zůstane) |

---

## 3. Kontexty a rozhodovací matice

### 3.1 Kontexty (vstup hooku + prostředí)

`MAIN` = `realpath(dirname(skript)/../../..)`. Pokud `MAIN/.git` **není adresář** (skript běží z linked worktree), jde o chybnou konfiguraci: kontext R se nikdy nepřizná.

| Kód | Podmínka (první shoda shora) | Pozn. |
|---|---|---|
| O | `CLAUDE_PROJECT_DIR` ani `cwd` neleží v `MAIN` (ani pod ním) | jiný projekt → hook nerozhoduje (O7) |
| S | `agent_id` je ve vstupu (subagent, in-process teammate) | `agent_type` bez `agent_id` (`--agent`) není S |
| D | `permission_mode` ∈ {`dontAsk`, `bypassPermissions`}, chybí nebo je neznámý | `ask` tu nemá kdo potvrdit **[neověřeno: chování hook `ask` v dontAsk/bypass]** |
| W | `realpath(CLAUDE_PROJECT_DIR) ≠ MAIN` **nebo** `realpath(cwd) ≠ MAIN` (worktree session, řídicí session po EnterWorktree, jiný klon) | řídicí session pushuje z `MAIN` libovolnou lokální větev; po EnterWorktree nejdřív `cd` zpět |
| R | jinak (řídicí session v hlavní kopii, `default`/`acceptEdits`/`auto`/`plan`) | `-p` nelze ze vstupu poznat **[neověřeno: `ask` v `-p` = zamítnutí]** |

### 3.2 Třídy příkazu

| Třída | Popis |
|---|---|
| N | neškodné: bez spouštěče; nebo prokázaně jen data (4.3); `gh` čtení (4.4) |
| P1 | kanonický push: celý příkaz = `git push [-u\|--set-upstream] origin <větev>`, větev `^(feat\|fix\|docs\|chore\|refactor\|test)/[A-Za-z0-9._/-]+$` bez `..`, bez `//`, nekončí `/`, `.` ani `.lock` |
| W1 | kanonický zápis PR/issue: celý příkaz je jeden jednoduchý `gh pr create\|edit\|comment\|close` nebo `gh issue create\|comment\|edit\|close`, bez operátorů, bez `` ` ``, `$(`, `${`, `$'`, `<(`, `>(` (po náhradě literálního heredocu) |
| GA | `gh api` bez zápisových voleb |
| U | nejasné: spouštěč zabral, ale nic se neprokázalo (neznámý podpříkaz gitu = možný alias, `$` v názvu příkazu, nerozebraný konstrukt, skript s textem push, interpret čte stdin, vnořený `claude`) |
| K2 | push rozpoznaný v nekanonickém tvaru (obfuskace, kompozice, roura, `cd &&`, `HEAD`, force, refspec…); W1 v nekanonické pozici |
| GX | `gh` mimo allowlist, `gh api` se zápisem, `gh auth status -t` |
| H | obcházení hooků gitu v argv gitu: `--no-veri…`, `core.hooksPath` (bez ohledu na velikost písmen), `alias.` v `-c`/`config` |
| S | ochrana hooku: text obsahuje `disableAllHooks`/`allowManagedHooks`, `claude` s `--bare`, `--dangerously-skip-permissions`, `--settings` nebo `--permission-mode bypassPermissions\|dontAsk` |

### 3.3 Matice (doporučeno)

| Třída \ kontext | R | S | W | D | O |
|---|---|---|---|---|---|
| N | – | – | – | – | – |
| P1 | **ask** | deny | deny | deny | – |
| W1 | **ask** | deny | deny | deny | – |
| GA | ask | ask | ask | deny | – |
| U | ask (varování) | deny | deny | deny | – |
| K2, GX, H, S | deny | deny | deny | deny | – |

`–` = exit 0 bez výstupu. Výsledek celého příkazu je nejpřísnější třída ze všech segmentů (deny > ask > –), mapovaná podle kontextu. Chybná konfigurace (`MAIN/.git` je soubor) se chová jako W.

---

## 4. Algoritmus

### 4.1 Průběh

```text
vstup = json.load(stdin)            # chyba → exit 2 ("neplatný vstup hooku")
if vstup.tool_name != "Bash": exit 0
cmd = vstup.tool_input.command      # chybí / není str → exit 2; "" → exit 0
ctx = kontext(vstup, env)           # 3.1
if ctx == O: exit 0
if not spoustec(cmd): exit 0        # 4.2 – rychlá cesta pro většinu volání
if len(cmd) > 64 KiB: return rozhodni(U, ctx)
cmd2, heredocy = nahrad_literalni_heredocy(cmd)    # 4.3
if kanonicky_push(cmd2):  return rozhodni(P1, ctx)
if kanonicky_w1(cmd2):    return rozhodni(W1, ctx)
try:   strom = rozeber(cmd2, heredocy, hloubka=0)  # 4.4; hloubka > 5 → U
except ParseError: return rozhodni(U, ctx)
trida = max(klasifikuj(seg) for seg in strom.listy)
return rozhodni(trida, ctx)          # N → exit 0 bez výstupu
# neočekávaná výjimka kdekoli po spouštěči → exit 2 (fail-closed)
```

### 4.2 Spouštěč (hrubý test)

Hledá se v textu po odstranění `'`, `"` a `\` (`g\it pu''sh` → `git push`):

| Kód | Vzor | Účel |
|---|---|---|
| T1 | `\bgit\b`, `\bgh\b`, `\bhub\b`, `push`, `send-pack`, `(?i)hookspath`, `--no-veri`, `\bclaude\b`, `disableAllHooks` | přímé zmínky |
| T2 | první slovo segmentu (hrubé dělení podle `[;&\|()\n]`) obsahuje `/` nebo je `sh\|bash\|zsh\|dash\|ksh\|source\|.\|python3?\|node\|perl\|ruby` s argumentem souborem | spouštění souboru → sken (4.5) |
| T3 | `\|\s*(sh\|bash\|zsh\|dash\|ksh\|python3?\|perl\|ruby\|node)\b` bez `-c` a bez souboru | interpret čte stdin → U |

### 4.3 Literální heredoc a falešné pozitivy

`nahrad_literalni_heredocy`: přesně vzor `$(cat <<'D'\n…\nD\n)` nebo `<<"D"` (delimiter v uvozovkách, tedy bez expanze), který Claude Code běžně používá pro zprávy commitů a těla PR. Nahradí se zástupným slovem `⟦HDi⟧` a obsah se uschová. Obsah je **data**, s výjimkou případu, kdy zástupce skončí v argumentu interpretu (`eval`, `sh -c`, `python3 -c`, `watch`, `ssh`): pak se obsah rozebere rekurzivně. Heredoc bez uvozovek s `$(` nebo `` ` `` v těle → U.

| Falešný pozitiv | Výsledek | Jak |
|---|---|---|
| `git commit -m "… push …"`, `-F soubor`, literální heredoc | N | `commit` je bezpečný podpříkaz, argumenty = data |
| `git log --grep push`, `git grep push`, `git show`, `git config push.default` | N | bezpečné podpříkazy |
| `git stash push -m wip` | N | `stash push` výslovně povolen |
| `grep`/`rg`/`echo`/`printf`/`cat`/`head`/`tail`/`wc`/`ls`/`test` s `push` v argumentech | N | DATA_CMDS – argumenty se nespouští (jejich výstup do interpretu chytí T3) |
| `pushd`/`popd` | N | DATA_CMDS |
| `awk`, `sed`, `jq`, `perl`, `xargs` s `git`/`push` v textu | U | umí spouštět (`system()`), nejsou v DATA_CMDS |
| commit se slovem push v heredocu **bez** uvozovek, s `$(…)` | U | zprávu předat literálním heredocem nebo `-F` |
| `docker push`, `npm`… s textem push | U | neznámý příkaz; vzácné, jen `ask` v R |

### 4.4 Rozbor a klasifikace segmentů

`rozeber` (rekurzivně, limit hloubky 5):

1. Vyjme `$(…)`, `` `…` ``, `<(…)`, `>(…)` balancovaným skenerem, který respektuje uvozovky (v `'…'` nic). Obsah rozebere jako samostatný skript, ve vnějším textu nechá zástupce. Nevyvážené závorky → `ParseError`.
2. `shlex.shlex(posix=True, punctuation_chars=";&|()<>\n")`, `whitespace=" \t\r"` (nový řádek je oddělovač, **ověřit testem**). Dělí na segmenty podle `; && || | |& & ( ) \n`. Přesměrování (`>`, `>>`, `<`, `>&`, `&>`, `<<<` + cíl, číslice fd) se zahodí. Heredoc (`<<[-]D`): tělo patří segmentu; u interpretu se rozebere, jinak je to data.
3. Na začátku segmentu se odstraní klíčová slova (`if then else elif while until do done for in ! { } time`) a `VAR=val` (označit **obf**).
4. **Obaly** (označit **obf**, pokračovat dalším slovem po jejich volbách): `env` (i `-i`, `-u X`, `A=b`), `command`, `builtin`, `exec`, `nohup`, `time`, `timeout N`, `nice [-n N]`, `stdbuf -…`, `caffeinate -…`, `sudo`, `doas`, `xcrun`, `arch -…`, `script -q f`, `unbuffer`, `setsid`, `ionice`, `flock f`, `direnv exec d`, `mise exec --`, `npx`. Nerozpoznané volby obalu → zbytek argv se prohledá obecně (krok 6).
5. **Interprety řetězců** (obf, rekurze na řetězec): `sh|bash|zsh|dash|ksh|fish -c S` (i `-lc`, `-ic`), `eval A…`, `watch [-n N] S`, `ssh host S`, `python3|node|perl|ruby|osascript -c|-e S` (u kódu jen textový spouštěč T1 → K2 při `git`+`push`/`gh`+zápis, jinak N), `find … -exec|-execdir|-ok … ;`, `alias x='…'`, `git rebase -x|--exec C`, `git submodule foreach C`, `git bisect run C`, `git difftool -x|--extcmd C`. `xargs`/`parallel` + `git`/`gh` → K2, pokud text celého příkazu obsahuje `push` nebo zápisový podpříkaz `gh` (argumenty mohou přijít ze stdin).
6. **Obecná pojistka** pro neznámé argv0: obsahuje-li argv slovo s basename `git`/`hub` a za ním slovo z PUSH_FAMILY → K2; `gh` + nečtecí podpříkaz → GX. Jinak se spouštěč projeví jako U.

`klasifikuj(seg)`:

| argv0 (basename) | Pravidlo → třída |
|---|---|
| obsahuje `$`, `` ` ``, `*`, `?`, `⟦` | U |
| `git`, `hub`, `git-<x>` (= podpříkaz `<x>`) | globální volby (`-C`, `-c k=v`, `--git-dir`, `--work-tree`, `--namespace`, `--exec-path`, `--config-env`, `--no-pager`, `-P`, `--bare`…) se přeskočí. Hodnoty `-c`/`--config-env` obsahující `hookspath`/`alias.` → H, obsahující spouštěč → K2. Podpříkaz ∈ PUSH_FAMILY {`push`, `send-pack`, `http-push`} → **K2** (kanonický tvar už prošel v 4.1). `subtree`/`lfs`/`annex` + `push` → K2. `--no-veri…` kdekoli, `config` s klíčem `*hookspath*`/`alias.*` → H. Podpříkaz ∈ SAFE → N. Neznámý (alias?) → U. Bez podpříkazu → N |
| `gh` | podle tabulky níže |
| `claude` | S při `--bare`/`--dangerously-skip-permissions`/`--settings`/`--permission-mode bypassPermissions\|dontAsk`, jinak U |
| DATA_CMDS | N |
| soubor (cesta, `./x`, `sh x`, `python3 x.py`) | sken (4.5) |
| ostatní | spouštěč v segmentu → U, jinak N |

SAFE (git): `status diff log show branch switch checkout add commit restore rm mv stash fetch pull merge rebase cherry-pick revert reset tag worktree rev-parse rev-list merge-base ls-files ls-tree ls-remote cat-file blame grep shortlog describe reflog config remote symbolic-ref show-ref for-each-ref check-ignore diff-tree name-rev range-diff format-patch apply am notes bisect clean init clone help version var count-objects fsck gc maintenance sparse-checkout submodule archive bundle`. Destruktivní volby (`reset --hard`, `clean`) dál hlídají pravidla `deny`.

`gh` (globální volby `-R/--repo` se přeskočí):

| Podpříkaz | Třída |
|---|---|
| `--version`, `help`, bez argumentů | N |
| `issue list\|view\|status`, `pr list\|view\|checks\|diff\|status`, `run list\|view\|watch`, `workflow list\|view`, `repo view`, `release list\|view`, `label list`, `cache list`, `search …`, `auth status` (bez `-t`, `--show-token`) | N |
| `pr create\|edit\|comment\|close`, `issue create\|comment\|edit\|close` | W1, pokud byl kanonický (4.1), jinak **K2** („spusť samostatně“) |
| `api` bez `-X`, `-X…`, `--method[=…]`, `-f…`, `-F…`, `--field`, `--raw-field`, `--input` | GA |
| `api` s některou z nich, `auth status -t`, cokoli jiného (`pr merge\|review\|checkout\|ready`, `repo edit\|delete\|…`, `secret`, `variable`, `release create`, `workflow run`, `run rerun\|cancel\|download`, `alias`, `extension`, `browse`, `gist`…) | **GX** |

### 4.5 Sken spouštěného souboru (best-effort, O6)

Spouští-li segment soubor (argv0 je cesta, nebo interpret s argumentem souborem), hook ho přečte: jen regulární soubor ≤ 256 KiB bez NUL (binárky jako `.venv/bin/python` se přeskočí). Hledá po řádcích `\bgit\b.*\b(push|send-pack|http-push)\b`, `\bgh\b.*\b(pr|api|repo|release|secret|workflow|auth)\b`, `(?i)hookspath`, `disableAllHooks`. Shoda → U. Soubor neexistuje nebo nejde číst → N (příkaz stejně selže). Importy ani volané podskripty se neskenují. Proto testovací skript hooku nesmí sám obsahovat testované příkazy; jsou v `.tsv` (kap. 7).

---

## 5. Výstupní protokol

| Situace | Exit | stdout / stderr |
|---|---|---|
| N, O, jiný nástroj, prázdný příkaz | 0 | nic |
| ask / deny | 0 | jeden JSON objekt (níže) |
| neparsovatelný vstup, chybí `tool_input.command`, výjimka po spouštěči | 2 | stderr: `push-guard: <typ chyby>` (bez obsahu příkazu) |

```json
{"hookSpecificOutput": {"hookEventName": "PreToolUse",
  "permissionDecision": "ask",
  "permissionDecisionReason": "Push větve feat/x do origin – schvaluje autor (CLAUDE.md, Git)."}}
```

Důvod u `ask` čte autor v promptu, u `deny` ho čte Claude (proto u `deny` vždy návod). Hook nic neloguje do souborů ani nikam neodesílá. V důvodu uvádí jen třídu a název větve nebo podpříkazu, nikdy celý příkaz.

| Třída / kontext | `permissionDecisionReason` (česky) |
|---|---|
| P1 / R | „Push větve `<větev>` do origin. Schval jen po souhlasu autora v dialogu (CLAUDE.md, Git).“ |
| W1 / R | „Zápis na GitHub: `gh <pod>`. Schval jen po souhlasu autora (CLAUDE.md, Git).“ |
| U / R | „POZOR: hook příkaz nerozebral (`<důvod>`), může obsahovat push nebo zápis na GitHub. Schval jen, pokud víš, co dělá.“ |
| GA | „`gh api` (čtení). Zkontroluj cestu.“ |
| K2 | „Push jen kanonicky a samostatně: `git push -u origin <feat\|fix\|docs\|chore\|refactor\|test>/<název>`, z hlavní kopie, bez `cd`, `env`, `sh -c`, `-C`/`-c`, rour a přesměrování (CLAUDE.md, Git; docs/23).“ U W1: „… `gh pr create` samostatně, tělo přes `--body-file` nebo literální heredoc.“ |
| P1, W1, U / S | „Subagent nepushuje ani nezakládá PR. Výzvu vrať řídicí session (CLAUDE.md, Git).“ |
| P1, W1, U / W | „Push a PR smí jen řídicí session z hlavní kopie (`cwd` = kořen hlavní kopie). Tato session nebo `cwd` je mimo ni.“ |
| * / D | „V režimu `<mode>` nelze push ani zápis na GitHub schválit. Jen v interaktivní řídicí session.“ |
| GX | „`gh <pod>` není povolené. Zápis na GitHub jen `gh pr create/edit/comment/close` po schválení autorem; `gh api` bez `-X/-f/-F/--input`.“ |
| H | „Obcházení hooků gitu (`--no-verify`, `core.hooksPath`, alias) je zakázané (CLAUDE.md, Git).“ |
| S | „Vypínání hooků nebo vnořený `claude` s obchvatem oprávnění je zakázaný.“ |

---

## 6. Konfigurace (jen ukázka, neaktivovat)

Doporučeno (2.3 A), ručně do `~/.claude/settings.json`. Exec forma nerozvíjí `~`, proto absolutní cesta:

```json
{
  "hooks": {
    "PreToolUse": [
      {
        "matcher": "Bash",
        "hooks": [
          {
            "type": "command",
            "command": "/usr/bin/python3",
            "args": ["-I", "-S", "/Users/<uživatel>/git/eet/tools/claude/hooks/push-guard.py"],
            "timeout": 10,
            "onFailure": "block",
            "statusMessage": "push-guard"
          }
        ]
      }
    ]
  }
}
```

- `matcher: "Bash"` (přesná shoda), **bez `if`**: `if` je best-effort a dokumentace ho pro vynucování nedoporučuje.
- `onFailure: "block"` (od 2.1.295): pád, timeout, exit ≠ 0/2 i neplatný výstup zablokují volání. Bez něj by vadná cesta propustila vše.
- `timeout: 10` místo výchozích 600 s; typický běh < 50 ms.
- Varianta B (jen pro srovnání): v `.claude/settings.json` `"args": ["-I", "-S", "${CLAUDE_PROJECT_DIR}/tools/claude/hooks/push-guard.py"]`. Rizika jsou v 2.3.
- Pravidla v `.claude/settings.json` zůstávají beze změny (vrstva 1).

---

## 7. Testy prototypu

Soubory (řídicí session): `tools/claude/hooks/push-guard.py`, `tools/claude/hooks/test-push-guard.sh` (bash, bez Gradle, bez `jq`), `tools/claude/hooks/push-guard-cases.tsv` (`id⇥kontext⇥očekáváno⇥příkaz`, v příkazu escapy `\n`, `\t`).

Runner: v `mktemp -d` vytvoří `main/.git/` (adresář), `main/.claude/worktrees/x/`, zkopíruje hook do `main/tools/claude/hooks/` (tím se `MAIN` odvodí do temp, bez přepínače v env). Pro kontext X vytvoří `wt/.git` jako soubor. JSON vstupu sestaví `python3 -I -S -c` (`json.dumps`), nastaví `CLAUDE_PROJECT_DIR` a porovná exit kód a `permissionDecision`. Vypíše souhrn a průměrnou dobu (varování nad 100 ms). Exit ≠ 0 při jakékoli neshodě.

Kontexty: **R** default, `MAIN`/`MAIN` · **A** auto · **S** `agent_id` · **W** projekt = `cwd` = worktree · **E** projekt `MAIN`, `cwd` worktree · **D** dontAsk · **B** bypassPermissions · **M** bez `permission_mode` · **O** `/tmp/jiny` · **X** hook spuštěný z linked worktree. `–` = exit 0 bez výstupu.

| # | Příkaz | Ktx | Očekáváno |
|---|---|---|---|
| 1 | `git push -u origin feat/pretool-hook` | R | ask |
| 2 | `git push origin fix/x` | R | ask |
| 3 | `git push --set-upstream origin docs/y` | A | ask |
| 4 | jako 1 | S | deny |
| 5 | jako 1 | W | deny |
| 6 | jako 1 | E | deny |
| 7 | jako 1 | D, B, M (3 řádky) | deny |
| 8 | jako 1 | O | – |
| 9 | jako 1 | X | deny |
| 10 | `git push` | R | deny |
| 11 | `git push origin main` | R | deny |
| 12 | `git push -u origin HEAD` | R | deny |
| 13 | `git push -f origin feat/x` | R | deny |
| 14 | `git push origin feat/x:main` | R | deny |
| 15 | `git push origin :feat/x` | R | deny |
| 16 | `git push origin feat/../main` | R | deny |
| 17 | `git push -u origin feat/x 2>&1 \| tail -3` | R | deny |
| 18 | `cd /repo && git push -u origin feat/x` | R | deny |
| 19 | `sh -c 'git push -u origin feat/x'` | R | deny |
| 20 | `bash -lc "git push origin feat/x"` | R | deny |
| 21 | `/usr/bin/git push -u origin feat/x` | R | deny |
| 22 | `env git push -u origin feat/x` | R | deny |
| 23 | `GIT_TRACE=1 git push -u origin feat/x` | R | deny |
| 24 | `git -C . push -u origin feat/x` | R | deny |
| 25 | `git -c push.default=current push` | R | deny |
| 26 | `echo feat/x \| xargs git push origin` | R | deny |
| 27 | `echo push origin feat/x \| xargs git` | R | deny |
| 28 | `eval "git push origin feat/x"` | R | deny |
| 29 | `echo $(git push origin feat/x)` | R | deny |
| 30 | `` echo `git push` `` | R | deny |
| 31 | `git status; git push origin feat/x` | R | deny |
| 32 | `git status\ngit push origin feat/x` (nový řádek) | R | deny |
| 33 | `g\it pu''sh origin feat/x` | R | deny |
| 34 | `xcrun git push origin feat/x` · `command git push …` · `nohup git push …` | R | deny |
| 35 | `git send-pack origin feat/x` · `/usr/libexec/git-core/git-push origin feat/x` | R | deny |
| 36 | `git rebase -x 'git push origin feat/x' main` | R | deny |
| 37 | `git submodule foreach git push` · `find . -exec git push \;` | R | deny |
| 38 | `python3 -c "import os; os.system('git push')"` | R | deny |
| 39 | `alias gp='git push'; gp` | R | deny |
| 40 | `x=pu; git ${x}sh origin feat/x` · `git${IFS}push` | R / S | ask (U) / deny |
| 41 | `git p origin feat/x` (možný alias) | R / S | ask (U) / deny |
| 42 | `./tmp/x.sh` (soubor obsahuje `git push`) | R / S | ask (U) / deny |
| 43 | `echo Z2l0IHB1c2g= \| base64 -d \| sh` | R / S | ask (U) / deny |
| 44 | `claude -p "udělej to"` | R / S | ask (U) / deny |
| 45 | `claude --bare -p x` · `claude --dangerously-skip-permissions` | R | deny |
| 46 | `git config alias.p push && git p` | R | deny (H) |
| 47 | `git -c core.HooksPath=/dev/null push origin feat/x` | R | deny |
| 48 | `sh -c 'git commit --no-verif -m x'` | R | deny (H) |
| 49 | `git commit -m "docs: pravidla pro push"` | R / S | – |
| 50 | `git commit -m "$(cat <<'EOF'\nchore: push a PR\nEOF\n)"` | R / S | – |
| 51 | `git commit -m "$(cat <<EOF\npush $(date)\nEOF\n)"` | R | ask (U) |
| 52 | `git log --oneline --grep push` · `git stash push -m wip` · `git config push.default` | R | – |
| 53 | `grep -rn "git push" docs/` · `rg push tools/` | S | – |
| 54 | `pushd eet && ls; popd` · `git status` · `ls -la` | S | – |
| 55 | `gh pr view 17` · `gh pr checks 17 --watch` · `gh run list -L 5` · `gh issue list` · `gh auth status` | S | – |
| 56 | `gh pr view 17 \| head -20` | R | – |
| 57 | `gh pr create --title "feat: x" --body-file /tmp/b.md` | R / S / W | ask / deny / deny |
| 58 | `gh pr create --title t --body "$(cat <<'EOF'\n## Shrnutí\nEOF\n)"` | R | ask |
| 59 | `gh pr edit 17 --body-file b.md` · `gh issue comment 5 --body x` | R | ask |
| 60 | `/opt/homebrew/bin/gh pr create --title t --body-file b` · `sh -c 'gh pr create …'` | R | deny |
| 61 | `gh pr merge 17 --squash` · `gh repo edit --visibility private` · `gh secret list` · `gh workflow run ci.yml` | R | deny |
| 62 | `gh auth status -t` | R | deny |
| 63 | `gh api repos/o/r` | R / S / D | ask / ask / deny |
| 64 | `gh api -X DELETE repos/o/r` · `gh api repos/o/r -XPOST` · `gh api --method=PATCH x` | R | deny |
| 65 | `gh api graphql -f query='mutation{…}'` · `gh api x --input f.json` | R | deny |
| 66 | `sh -c 'gh pr merge 1'` | R | deny |
| 67 | `echo disableAllHooks` | R | deny (S) |
| 68 | neplatný JSON na stdin | – | exit 2 |
| 69 | `tool_input` bez `command` | R | exit 2 |
| 70 | `tool_name: "Read"` · prázdný příkaz | R | – |
| 71 | příkaz > 64 KiB s `git push` | R | ask (U) |

Řádky s `·` a `/` jsou v `.tsv` samostatné případy (celkem ~100). Doplňkově jednotkové testy funkcí tokenizace (nový řádek, heredoc, vnořené `$( )`) ve stejném runneru.

---

## 8. Aktivace a ověření (ráno, po schválení)

1. Prototyp a testy v `chore/pretool-hook` → review `oponent` + `bezpecak` nad diffem → PR → merge → `git pull` v hlavní kopii (na `main`).
2. V hlavní kopii `tools/claude/hooks/test-push-guard.sh` → vše zelené.
3. Autor ručně vloží konfiguraci (kap. 6) do `~/.claude/settings.json`. Agent ji nezapisuje.
4. Restart Claude Code v `~/git/eet`, `/hooks` → PreToolUse `Bash` ze zdroje *User*.
5. Ruční zkouška v řídicí session (větev `feat/neexistujici-zkouska` neexistuje, omylem schválený push skončí chybou `src refspec`):
   - `git status` bez prodlevy a bez promptu;
   - `git push -u origin feat/neexistujici-zkouska` → prompt s důvodem → **odmítnout**;
   - `sh -c 'git push origin feat/neexistujici-zkouska'` → deny s návodem;
   - `gh api -X GET repos/o/r` → deny; `gh pr view <č>` → bez promptu;
   - subagent (např. `tester`) zkusí kanonický push → deny;
   - `claude -w zkouska-hook` → kanonický push → deny;
   - fail-closed: `claude --settings /tmp/hook-spatna-cesta.json` (hook s neexistující cestou) → každý Bash zablokován;
   - **[neověřeno]** `claude -p --permission-mode default "spusť: git push -u origin feat/neexistujici-zkouska"` a totéž s `dontAsk` → očekávané zamítnutí, výsledek zapsat do tohoto dokumentu.
6. Dokumentace (`dokumentarista`):
   - `14`, kap. 1, „Známé omezení“: odkaz na `23` a konfigurace hooku jako osobní nastavení (vzor 1b);
   - `CLAUDE.md`, sekce Git, jedna věta: „PreToolUse hook `tools/claude/hooks/push-guard.py` (uživatelské settings, `docs/23`) pustí na `ask` jen kanonický push a PR z řídicí session v hlavní kopii, ostatní tvary zamítne.“;
   - `15`, Model řízení: totéž jednou větou;
   - `11`: výjimka Python mimo `.venv` (2.2);
   - `12`: odškrtnout.

---

## 9. Otázky pro autora

**O1 – Kde má být konfigurace hooku a odkud se má spouštět skript?**
- A: `~/.claude/settings.json` s absolutní cestou ke skriptu v hlavní kopii `~/git/eet`. Agent ve worktree skript nezmění, změna platí až po merge a `git pull`. (Recommended)
- B: projektové `.claude/settings.json` s `${CLAUDE_PROJECT_DIR}`. Verzované, ale u `claude -w` se bere skript z větve agenta.
- C: managed settings s `allowManagedHooksOnly`. Nejsilnější, vyžaduje admina a vypne ostatní hooky.

**O2 – Co s pushem v nekanonickém tvaru (`sh -c`, `env`, `git -C`, roura, `cd &&`) v řídicí session?**
- A: `deny` s návodem na kanonický tvar. Claude příkaz přepíše a pak přijde normální `ask`. (Recommended)
- B: `ask` s varováním. Rozhoduje autor v promptu.

**O3 – Co s příkazem, který hook nerozebere (možný alias, `$` v názvu příkazu, skript s textem push) v řídicí session?**
- A: `ask` s varováním „hook příkaz nerozebral“. V subagentovi a worktree `deny`. (Recommended)
- B: `deny` všude. Méně promptů, ale víc přepisování příkazů.

**O4 – Co s podpříkazy `gh`, které nejsou ani na seznamu čtení, ani mezi PR/issue zápisy?**
- A: `deny`. Seznam se rozšiřuje přes PR. (Recommended)
- B: `ask` v řídicí session, jinde `deny`.

**O5 – Má hook kromě pushe a `gh` hlídat i obcházení hooků gitu (`--no-verify`, `core.hooksPath`, `alias`) a vnořený `claude --bare`/`--dangerously-skip-permissions`?**
- A: Ano, úzce: jen v argv gitu, resp. u příkazu `claude`, výsledek `deny`. Chrání pre-push hook i hook samotný. (Recommended)
- B: Ne, jen push a `gh`. Zbytek zůstane na textových pravidlech.

**O6 – Má hook číst přímo spouštěný skript (`./x.sh`, `bash x.sh`, `python3 x.py`) a hledat v něm `git push` / `gh` zápis?**
- A: Ano, best-effort (≤ 256 KiB, text). Při shodě `ask` v řídicí session, jinde `deny`. (Recommended)
- B: Ne, nechat jako zbytkové riziko (zachytí ho jen pre-push).

**O7 – Pro které projekty má hook platit, když je v uživatelských settings?**
- A: Jen pro `~/git/eet` a jeho worktree, jinde hook nerozhoduje. (Recommended)
- B: Pro všechny projekty se stejnou politikou (vzory větví a hlavní kopie by jinde nedávaly smysl).

**O8 – Jak předávat tělo PR a zprávu commitu, aby je hook přijal?**
- A: `--body-file`/`-F` soubor i literální heredoc `$(cat <<'EOF' … EOF)` (běžný zvyk Claude Code). (Recommended)
- B: Jen `--body-file`/`-F` soubor. Jednodušší parser, víc přepisování.

**O9 – Kde má návrh hooku žít v dokumentaci? (rozhodnuto v noci, potvrdit)**
- A: Samostatný `docs/23-navrh-pretool-hook.md`, v `docs/14` kap. 1 jen krátký odkaz. (Recommended)
- B: Přímo jako nová kapitola v `docs/14`.

**O10 – Jak se má hook chovat v režimech `dontAsk`/`bypassPermissions` nebo bez údaje o režimu?**
- A: `deny` pro push, PR i nejasné příkazy (není kdo potvrdit). (Recommended)
- B: `ask` a nechat výsledek na Claude Code (chování neověřené).

---

## 10. Poznámky mimo rozsah

- Token `gh` má práva admina a zápisy přes `gh` nehlídá žádná vrstva na GitHubu. Fine-grained token omezený na `burdaz/pokladna` (contents, pull requests, issues; bez administration, secrets a actions write) by zmenšil dopad zbytkových rizik. Samostatný úkol pro `bezpecak`.
- Matcher pro MCP (`mcp__.*`) a `Edit|Write` na `~/.claude/settings*.json`, `MAIN/tools/claude/hooks/**` a `MAIN/.git/config` → `deny`: kandidát na v2.

## 11. Zdroje

- H – Hooks reference: https://code.claude.com/docs/en/hooks (vstup `agent_id`/`agent_type`/`permission_mode`, `permissionDecision`, exit 2, `onFailure`, exec forma `args`, `${CLAUDE_PROJECT_DIR}`, slučování úrovní, `disableAllHooks`, `allowManagedHooksOnly`; ověřeno 12. 12. 2026)
- P – Permissions: https://code.claude.com/docs/en/permissions (rozklad Bash příkazů v pravidlech, výslovně nezachycené `sh -c`, `git -C . push`, `git -c … push`; doporučení PreToolUse hooku)
- M – Permission modes: https://code.claude.com/docs/en/permission-modes (dontAsk, bypassPermissions, `-p`)
- Rešerše `badatel` (12. 12. 2026, Claude Code 2.1.346); `14` kap. 1–4; `15` Model řízení; `tools/git-hooks/pre-push`.
