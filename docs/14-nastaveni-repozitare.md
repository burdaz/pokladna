# 14 – Nastavení repozitáře, gitu a Claude Code

Stav 11. 12. 2026. Repozitář `github.com/burdaz/pokladna` je veřejný. Rozhodnutí v `13`, body 13 a 15–19.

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
    "deny": [
      "Bash(git push:*)",
      "Bash(gh pr create:*)",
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

## 3. GitHub – checklist (ručně ve webovém rozhraní)

**Settings → General**
- [ ] Popis + topics: `eet`, `eet2`, `kotlin-multiplatform`, `compose-multiplatform`, `pos`, `android`, `ios`
- [ ] Features: vypnout Wiki (a Projects, pokud se nepoužijí)
- [ ] Pull Requests: povolit **jen „Allow squash merging“** (default message: PR title), zapnout **„Automatically delete head branches“**, zapnout „Allow auto-merge“ (pro Renovate)

**Settings → Rules → Rulesets → New branch ruleset** (cíl: `main`)
- [ ] Enforcement: Active, bypass: Repository admin
- [ ] Restrict deletions, Block force pushes
- [ ] Require a pull request before merging (0 approvals stačí – jediný vývojář)
- [ ] Require status checks to pass: `jvm-android`, `ios` (objeví se po prvním běhu CI)

**Settings → Code security**
- [ ] Private vulnerability reporting: **Enable** (odkazuje na něj `SECURITY.md`)
- [ ] Dependabot alerts: **Enable** (jen upozornění na zranitelnosti; aktualizace dělá Renovate)
- [ ] Dependabot security updates: vypnuto (aby se nepletl s Renovate)
- [ ] Secret scanning + **Push protection**: Enable

**Settings → Actions → General**
- [ ] Workflow permissions: **Read repository contents** (výchozí `GITHUB_TOKEN` jen čtení)
- [ ] Fork pull request workflows: **Require approval for all external contributors**

**Renovate**
- [ ] Nainstalovat GitHub App „Renovate“ jen pro `burdaz/pokladna`. Konfigurace je v `.github/renovate.json5`.

**Issues a milníky**
- [ ] Milníky „Fáze 1 – Ověření“ … „Fáze 6 – Pilot“ (podle `12`)
- [ ] Štítky: `eet`, `tisk`, `ios`, `android`, `db`, `ui`, `docs`, `dependencies` (`bug` a `enhancement` jsou výchozí)

## 4. Pracovní postup s Claude Code

1. Claude Code založí větev, provede změny, spustí testy a commitne (Conventional Commits).
2. Shrne větev, commity a co otestovat.
3. Autor zkontroluje (`git log`, `git diff main…`), pak `git push -u origin <větev>` a založí PR.
4. Po zeleném CI squash merge do `main`. Větev se smaže automaticky.
