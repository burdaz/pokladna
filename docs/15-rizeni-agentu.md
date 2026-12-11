# 15 – Řízení sessions a agentů Claude Code

Stav 11. 12. 2026. Údaje o funkcích Claude Code pocházejí z oficiální dokumentace (code.claude.com) zprostředkovaně přes vyhledávání. Funkce označené *research preview* nebo *experimentální* ověřte přes `claude --help` na vlastní verzi.

## Model řízení

- **Řídicí session** běží v hlavní kopii repa (`~/git/eet`). Plánuje podle `12-plan-vyvoje.md`, deleguje práci agentům, kontroluje výsledky a pouští testy před PR. Sama kód nepíše, nanejvýš drobnosti.
- **Agenti** (subagenti v `.claude/agents/`) dělají vymezenou práci a vrací shrnutí. Agenti, kteří mění kód (`koder`, `designer`), pracují ve vlastním **git worktree a větvi** (`isolation: worktree`).
- **Paralelní samostatné sessions** spouštět jen pro nezávislé oblasti a dlouhé práce, každou ve vlastním worktree: `claude -w core-fronta`, `claude -w ui-prodej`. Do stejných souborů nikdy dvě sessions nebo agenti současně.
- **Push a PR dělá jen autor.** Agenti i sessions commitují do své větve.

## Agenti

| Agent | Role | Smí měnit | Worktree |
|---|---|---|---|
| `architekt` | návrh řešení, ADR, rozhraní, datový model | jen `docs/` | ne |
| `oponent` | kritický review návrhů a kódu | nic | ne |
| `koder` | implementace + testy, commity | kód v rozsahu úkolu | **ano** |
| `tester` | testy, běhy testů a ověřovacích skriptů | jen testy | ne |
| `kontrolor-eet` | soulad s EET (rozhraní, zákon, metodika) | nic | ne |
| `dokumentarista` | `docs/`, `CLAUDE.md`, checklist plánu | jen dokumentace | ne |
| `badatel` | webové rešerše s ověřením zdrojů | nic | ne |
| `designer` | UX a UI v Compose (od fáze 4) | UI kód + resources | **ano** |
| `bezpecak` | model hrozeb nad návrhem (STRIDE), bezpečnostní review kódu (OWASP MASVS), závislosti a CI | nic | ne |

Definice jsou v `.claude/agents/<jméno>.md`: frontmatter `name`, `description`, `tools`, `model`, případně `isolation`. Všichni dodržují `CLAUDE.md`.

## Standardní postup úkolu

1. **architekt** → návrh nebo ADR (varianty, doporučení).
2. **oponent** → review návrhu, **bezpecak** → model hrozeb a bezpečnostní požadavky. Při nálezech [BLOKUJE] nebo [KRITICKÉ]/[VYSOKÉ] zpět k architektovi.
3. Autor návrh schválí (u rozhodnutí podle `CLAUDE.md`: varianty, doporučená).
4. **koder** (případně **designer**) → implementace ve worktree, testy, commity.
5. **tester** → doplnění testů a běhy. **kontrolor-eet** → u všeho, co se týká EET.
6. **oponent** → review diffu (`git diff main…<větev>`), **bezpecak** → bezpečnostní review. Povinný u změn v `eet`, certifikátu a klíčích, ukládání dat a záloh, síti, oprávněních, závislostech a CI.
7. **dokumentarista** → `docs/12` (odškrtnout), `docs/13`, `CLAUDE.md`.
8. Řídicí session shrne větev a commity, autor pushne a založí PR. Po zeleném CI squash merge.

`badatel` se volá kdykoli, když je potřeba ověřený fakt (verze, API, legislativa).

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

- **`.worktreeinclude`** kopíruje do nových worktree `docs/zdroje/` a `local.properties`, aby v nich fungovaly testy s testovacím `.p12`. Vše zůstává na tomto Macu.
- **`.venv` se nekopíruje.** Ve worktree ho vytvořit znovu (`python3 -m venv .venv && .venv/bin/pip install -r tools/eet-verify/requirements.txt`).
- **Úklid worktree:** před koncem session vždy commitnout. Worktree vytvořené přes `claude -p --worktree` se nemažou samy (`git worktree list`, `git worktree remove <cesta>`).
- **Náklady:** každý agent a každá session čerpá vlastní tokeny. Paralelně jen tam, kde to zkrátí práci; fáze 1–2 jsou převážně sekvenční.
- **Experimentální agent teams** (`CLAUDE_CODE_EXPERIMENTAL_AGENT_TEAMS`) zatím nepoužívat.
- Sessions na pozadí běží na Macu a skončí s jeho vypnutím.
