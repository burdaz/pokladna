# 14 – Nastavení repozitáře, gitu a Claude Code

Stav 12. 12. 2026. Repozitář `github.com/burdaz/pokladna` je veřejný. Rozhodnutí v `13`, body 13 a 15–19.

## 1. Claude Code – `.claude/settings.json` (vytvořit ručně)

Soubor se mi z Cowork nepodařilo zapsat: zápis do nastavení Claude Code je z bezpečnostních důvodů blokovaný. Vytvořte ho v kořeni repozitáře a commitněte, platí pro každého, kdo s repem pracuje v Claude Code:

```json
{
  "permissions": {
    "allow": [
      "Bash(./gradlew:*)",
      "Bash(.venv/bin/python:*)",
      "Bash(.venv/bin/pip install -r:*)",
      "Bash(python3 -m venv .venv)",
      "Bash(git status:*)",
      "Bash(git diff:*)",
      "Bash(git log:*)",
      "Bash(git show:*)",
      "Bash(git branch:*)",
      "Bash(git switch:*)",
      "Bash(git add:*)",
      "Bash(git commit:*)",
      "Bash(gh issue list:*)",
      "Bash(gh issue view:*)",
      "Bash(gh pr view:*)",
      "Bash(gh pr checks:*)",
      "Bash(gh run list:*)",
      "Bash(gh run view:*)"
    ],
    "ask": [
      "Bash(git push:*)",
      "Bash(gh pr create:*)"
    ],
    "deny": [
      "Bash(git push --force:*)",
      "Bash(git push -f:*)",
      "Bash(git push --force-with-lease:*)",
      "Bash(git push --delete:*)",
      "Bash(git push --mirror:*)",
      "Bash(git push origin --force:*)",
      "Bash(git push origin -f:*)",
      "Bash(git push origin --force-with-lease:*)",
      "Bash(git push origin --delete:*)",
      "Bash(git push origin main:*)",
      "Bash(git push origin HEAD:main:*)",
      "Bash(gh pr merge:*)",
      "Bash(gh repo edit:*)",
      "Bash(gh release:*)",
      "Bash(git reset --hard:*)",
      "Bash(git clean:*)",
      "Bash(git filter-branch:*)",
      "Read(**/*.p12)",
      "Read(**/*.pfx)",
      "Read(**/*.jks)",
      "Read(**/*.keystore)",
      "Read(**/password*.txt)",
      "Read(**/keystore.properties)",
      "Read(**/local.properties)",
      "Read(**/.env)"
    ]
  }
}
```

- `deny` pro `Read` drží tajemství mimo konverzaci. Gradle testy soubory dál použijí.
- `git clean` je zakázaný, protože `git clean -fdx` by smazal `docs/zdroje/` i `.venv`.
- Deny pravidla porovnávají začátek příkazu a dají se obejít, proto platí i pravidla v `CLAUDE.md` (sekce Git) a ochrana `main` na GitHubu.
- Osobní úpravy patří do `.claude/settings.local.json` (je v `.gitignore`).

## 1b. Status line Claude Code (spotřeba, model, effort)

Skript `tools/claude/statusline.sh` (vyžaduje `jq`) zobrazuje v jednom řádku:

`🤖 model · effort high +think · ctx 42% (68k/200k) · 5h 63% ↻19:26 · 7d 81% ↻17.12. 10:33 · $1.23 · 1h15m · agent koder · wt core-fronta`

- **ctx**: zaplnění kontextu vůči hranici auto-compactu, v závorce tokeny vůči celému oknu;
- **5h / 7d**: čerpání limitů předplatného a čas resetu (jen Pro/Max/Ultra, po první odpovědi v session);
- **$**: odhad ceny session podle ceníku API (u předplatného jen orientační), pak doba běhu session;
- barvy: < 50 % zelená, < 80 % žlutá, jinak červená; agent a worktree jen pokud běží.

Je to osobní nastavení, proto patří do **uživatelských** settings (`~/.claude/settings.json`), ne do repa:

```json
{
  "statusLine": {
    "type": "command",
    "command": "~/git/eet/tools/claude/statusline.sh",
    "refreshInterval": 30
  }
}
```

Nejjednodušší je napsat v Claude Code: `/statusline použij skript ~/git/eet/tools/claude/statusline.sh a refreshInterval 30`. Nastavení se zapíše samo. `refreshInterval` obnovuje řádek každých 30 s i během nečinnosti, například když řídicí session čeká na agenty.

## 2. Git lokálně (jednorázově v klonu)

```bash
git config core.hooksPath tools/git-hooks     # pre-commit: tajemství, ověření EetXml
git config pull.rebase true
git config fetch.prune true

# volitelně: podepisování commitů SSH klíčem (na GitHubu „Verified“)
git config gpg.format ssh
git config user.signingkey ~/.ssh/id_ed25519.pub
git config commit.gpgsign true
#   + GitHub → Settings → SSH and GPG keys → New SSH key → typ „Signing key“
```

Identita: `burdaz@users.noreply.github.com` (stejná jako v prvním commitu).

## 3. GitHub – checklist (ručně ve webovém rozhraní; hotovo 12. 12. 2026, ověřeno přes `gh api`)

**Settings → General**
- [x] Popis + topics (výběr topics podle autora; návrh: `eet`, `eet2`, `kotlin-multiplatform`, `compose-multiplatform`, `pos`, `android`, `ios`)
- [x] Features: **Wiki ponechat** – bude v ní uživatelská dokumentace (rozhodnutí autora 12. 12. 2026); Projects podle potřeby
- [x] Pull Requests: povolit **jen „Allow squash merging“** (default message: PR title), zapnout **„Automatically delete head branches“**, zapnout „Allow auto-merge“ (pro Renovate)

**Settings → Rules → Rulesets → New branch ruleset** (cíl: `main`)
- [x] Enforcement: Active, bypass: Repository admin
- [x] Restrict deletions, Block force pushes
- [x] Require a pull request before merging (0 approvals stačí – jediný vývojář)
- [x] Require status checks to pass: `jvm-android`, `ios` (objeví se po prvním běhu CI)

**Settings → Code security**
- [x] Private vulnerability reporting: **Enable** (odkazuje na něj `SECURITY.md`)
- [x] Dependabot alerts: **Enable** (jen upozornění na zranitelnosti; aktualizace dělá Renovate)
- [x] Dependabot security updates: vypnuto (aby se nepletl s Renovate)
- [x] Secret scanning + **Push protection**: Enable

**Settings → Actions → General**
- [x] Workflow permissions: **Read repository contents** (výchozí `GITHUB_TOKEN` jen čtení)
- [x] Fork pull request workflows: **Require approval for all external contributors**

**Renovate**
- [x] Nainstalovat GitHub App „Renovate“ jen pro `burdaz/pokladna`. Konfigurace je v `.github/renovate.json5`.

**Issues a milníky**
- [x] Milníky „Fáze 1 – Ověření“ … „Fáze 6 – Pilot“ (podle `12`)
- [x] Štítky: `eet`, `tisk`, `ios`, `android`, `db`, `ui`, `docs`, `dependencies` (`bug` a `enhancement` jsou výchozí)

## 4. Pracovní postup s Claude Code

1. Claude Code založí větev, provede změny, spustí testy a commitne (Conventional Commits).
2. Shrne větev, commity a co otestovat.
3. Autor zkontroluje (`git log`, `git diff main…`) a odsouhlasí v dialogu; řídicí session pak `git push -u origin <větev>` a `gh pr create` (oprávnění `ask` – potvrzení ještě jednou). Force push, mazání vzdálených větví a push do `main` jsou `deny`; `main` navíc chrání ruleset na GitHubu.
4. Po zeleném CI squash merge do `main`. Větev se smaže automaticky.

## 5. Hosting a CI

- **Hosting:** GitHub `burdaz/pokladna`, veřejný repozitář (rozhodnutí `13`, bod 15). Push, PR a merge dělá jen autor.
- **CI:** `.github/workflows/ci.yml`, dva joby (jejich názvy jsou povinné status checks v rulesetu, kap. 3):
  - `jvm-android` na Ubuntu: `:eet:jvmTest`, `:core:jvmTest`, `:core:compileAndroidMain`, `:core:compileAndroidDeviceTest` (instrumentované testy se v CI jen kompilují, běží lokálně na zařízeních), `:androidApp:assembleDebug`;
  - `ios` na macOS: `:eet:iosSimulatorArm64Test`, `:core:iosSimulatorArm64Test`, framework `Shared` pro simulátor, Xcode build pro simulátor bez podpisu.
- **Playground z CI nejde:** nepřijímá spojení z cloudových CI. `PlaygroundIT` se v CI přeskočí (chybí `EET_PLAYGROUND=1`), pouští se lokálně (`11`, Příkazy).
- **Renovate:** `.github/renovate.json5` (rozhodnutí `13`, bod 17), GitHub App nainstalovaná jen pro tento repozitář (kap. 3).

### Kontroly `lint` a `pr-title` (zatím nepovinné)

- **`lint`** (job v `ci.yml`, Ubuntu): `ktlintCheck` a `detekt`. Fáze A – nálezy job neshodí (souhrn v Job Summary, reporty v artefaktu `reports-lint`), pád nástroje ano. SARIF se do code scanning nenahrává. Podrobnosti a přechod do blokujícího režimu: `11`, „Lint: ktlint a detekt“.
- **`pr-title`** (`.github/workflows/pr-title.yml`): název PR podle Conventional Commits (název PR = zpráva squash commitu). Jen `pull_request`, `permissions: {}`, bez checkoutu a bez akcí; titulek se nevypisuje.
- **Povinné kontroly:** zatím jen `jvm-android` a `ios`. `pr-title` a `lint` přidá autor do rulesetu `main` (kap. 3) až po jednorázovém přeformátování a přepnutí lintu do blokujícího režimu (`11`); `pr-title` lze přidat dřív, jakmile projde na několika PR včetně Renovate (`semanticCommits`).
