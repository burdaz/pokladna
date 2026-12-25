# 14 – Nastavení repozitáře, gitu a Claude Code

Stav 13. 12. 2026. Repozitář `github.com/burdaz/pokladna` je veřejný. Rozhodnutí v `13`, body 13 a 15–19.

## 1. Claude Code – `.claude/settings.json` (vytvořit ručně)

Soubor se mi z Cowork nepodařilo zapsat: zápis do nastavení Claude Code je z bezpečnostních důvodů blokovaný. Vytvořte ho v kořeni repozitáře a commitněte, platí pro každého, kdo s repem pracuje v Claude Code:

```json
{
  "permissions": {
    "allow": [
      "Bash(./gradlew:*)",
      "Bash(tools/claude/gradle.sh:*)",
      "Bash(.venv/bin/python tools/eet-verify/*)",
      "Bash(.venv/bin/pip install -r tools/eet-verify/requirements.txt)",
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
      "Bash(git -* push*)",
      "Bash(gh pr create:*)",
      "Bash(gh pr edit:*)",
      "Bash(gh pr comment:*)",
      "Bash(gh pr close:*)",
      "Bash(gh api:*)",
      "Edit(//**/tools/git-hooks/**)",
      "Write(//**/tools/git-hooks/**)",
      "Bash(.venv/bin/python *..*)",
      "Edit(//**/tools/claude/**)",
      "Write(//**/tools/claude/**)"
    ],
    "deny": [
      "Bash(git *push* --force*)",
      "Bash(git *push* -f)",
      "Bash(git *push* -f *)",
      "Bash(git *push* +*)",
      "Bash(git *push* --delete*)",
      "Bash(git *push* -d)",
      "Bash(git *push* -d *)",
      "Bash(git *push* --mirror*)",
      "Bash(git *push* --all*)",
      "Bash(git *push* --prune*)",
      "Bash(git *push* --tags*)",
      "Bash(git *push* main)",
      "Bash(git *push* main *)",
      "Bash(git *push* *:main)",
      "Bash(git *push* *:main *)",
      "Bash(git *push* *refs/heads/main*)",
      "Bash(git *--no-verify*)",
      "Bash(git commit* -n*)",
      "Bash(git *hooksPath*)",
      "Bash(git *hookspath*)",
      "Bash(git config *alias*)",
      "Bash(git -c *alias*)",
      "Bash(git remote set-url:*)",
      "Bash(git remote add:*)",
      "Bash(gh api *-X*)",
      "Bash(gh api *--method*)",
      "Bash(gh api *-f*)",
      "Bash(gh api *-F*)",
      "Bash(gh api *--input*)",
      "Bash(gh alias:*)",
      "Bash(gh repo sync:*)",
      "Bash(gh repo delete:*)",
      "Bash(gh workflow run:*)",
      "Bash(gh secret:*)",
      "Bash(gh variable:*)",
      "Bash(gh auth token:*)",
      "Bash(gh pr review:*)",
      "Bash(gh repo rename:*)",
      "Bash(gh repo archive:*)",
      "Bash(gh repo create:*)",
      "Bash(gh repo fork:*)",
      "Bash(gh issue delete:*)",
      "Bash(gh issue transfer:*)",
      "Bash(gh run delete:*)",
      "Bash(gh run cancel:*)",
      "Bash(gh run rerun:*)",
      "Bash(gh workflow disable:*)",
      "Bash(gh workflow enable:*)",
      "Bash(gh cache delete:*)",
      "Bash(gh label delete:*)",
      "Bash(gh gist create:*)",
      "Bash(gh extension install:*)",
      "Bash(gh auth status*--show-token*)",
      "Bash(gh auth status* -t*)",
      "Bash(gh auth refresh:*)",
      "Bash(gh auth logout:*)",
      "Bash(gh auth setup-git:*)",
      "Bash(gh pr merge:*)",
      "Bash(gh repo edit:*)",
      "Bash(gh release:*)",
      "Bash(git reset --hard:*)",
      "Bash(git clean:*)",
      "Bash(git filter-branch:*)",
      "Read(//**/*.p12)",
      "Read(//**/*.pfx)",
      "Read(//**/*.jks)",
      "Read(//**/*.keystore)",
      "Read(//**/password*.txt)",
      "Read(//**/keystore.properties)",
      "Read(//**/local.properties)",
      "Read(//**/.env)",
      "Read(//**/*.p8)",
      "Read(~/.pokladna-signing/**)",
      "Read(//**/.gradle/configuration-cache/**)",
      "Read(~/.gradle/caches/*/cc-keystore/**)",
      "Bash(*.pokladna-signing*)",
      "Bash(*.gradle/configuration-cache*)",
      "Bash(*cc-keystore*)",
      "Read(~/Library/Keychains/**)",
      "Bash(*Library/Keychains*)",
      "Bash(*find-generic-password*)",
      "Bash(*find-internet-password*)",
      "Bash(*dump-keychain*)",
      "Bash(*security *export*)",
      "Bash(keytool*)",
      "Bash(*/keytool*)",
      "Bash(*build-release.sh*)",
      "Bash(script *)",
      "Bash(*/script *)",
      "Bash(expect*)",
      "Bash(unbuffer*)"
    ]
  }
}
```

- `deny` pro `Read` drží tajemství mimo konverzaci. Gradle testy soubory dál použijí. Tvar `//**/…` platí kdekoli v souborovém systému; `**/…` bez prefixu by se kotvil k pracovnímu adresáři session, takže session ve worktree by absolutní cestou přečetla `.p12`, hesla nebo `local.properties` hlavní kopie. Read deny blokuje i Grep/Glob, Edit/Write (i nový soubor) a v Bashi rozpoznané `cat`/`head`/`tail`/`sed`/`tee` (ověřeno sondou, viz níže); nečte-li příkaz soubor jménem (`grep -r`, skript), neplatí.
- `git clean` je zakázaný, protože `git clean -fdx` by smazal `docs/zdroje/` i `.venv`.
- Hvězdička `*` smí být v pravidle kdekoli (`Bash(git *push* --force*)` zachytí i `git -C x push --force`); `:*` jen na konci a znamená „cokoli za tím“ – uprostřed pravidla se nepoužívá. Pořadí vyhodnocení: `deny` → `ask` → `allow`.
- `ask` u pushe: `git push …` a `git -<volba> … push …` (`-C`, `-c`, `--git-dir`). Pravidlo `git * push*` by zachytilo i `git commit -m "… push …"`, proto `git -* push*`.
- `deny` je hrubé síto podle textu příkazu: zachytí i text zprávy commitu (`git commit -m "… --no-verify …"` se zamítne – zprávu přeformulovat nebo předat souborem `-F`). Tvar mazání `git push origin :větev` v `deny` není (`:*` uprostřed pravidla je nejednoznačné) – zachytí ho pre-push hook.
- **Pravidla nejsou bezpečnostní hranice:** obejde je `sh -c`, skript, jiný zápis volby (`git -c core.HooksPath=…`), alias nebo `gh api`. Hranicí je **pre-push hook** (kap. 2) a **ruleset na GitHubu bez obcházení přímým pushem** (kap. 3); pravidla v `CLAUDE.md` (sekce Git) zakazují obcházení výslovně.
- **Zkrácené a spojené volby** pravidla nechytí: `--no-verif` (git přijme jednoznačnou zkratku), `git commit -an`, `git push -uf …`. Zakázané soubory i force pak zachytí pre-push hook (kap. 2).
- **Známé omezení:** pravidla porovnávají text příkazu, takže `/usr/bin/git push …`, `env git …`, `sh -c "…"` nebo skript je nezachytí vůbec. Řeší to PreToolUse hook `bash-guard` (`23`), aktivovaný 13. 12. 2026 jako osobní nastavení autora v uživatelském nastavení Claude Code (vzor konfigurace `23` kap. 6, skript `tools/claude/hooks/bash-guard.py` v hlavní kopii). Kanonický push a PR z řídicí session v kořeni hlavní kopie na `main` pustí na `ask`, ostatní tvary zamítne. Není to bezpečnostní hranice (allow pravidla pustí libovolný kód), jen past na omyly a naivní prompt injection.
- `Edit`/`Write` kdekoli v `tools/git-hooks/` a `tools/claude/` (PreToolUse hook `docs/23` O13, `statusline.sh` spouštěná každých 30 s, `gradle.sh`) jsou `ask`, i v hlavní kopii ze session ve worktree. Zápis přes Bash (`sed -i`, přesměrování) tím chráněný není; hooky, které git skutečně spouští, jsou navíc v hlavní kopii na `main` (kap. 2), mimo worktree agentů.
- **Python a pip:** `allow` jen `.venv/bin/python tools/eet-verify/*` (ověřovací skripty) a přesně `.venv/bin/pip install -r tools/eet-verify/requirements.txt`; cesta s `..` je výslovně `ask`. Ostatní (`-c`, jiný skript, jiná instalace) nemá pravidlo – zeptá se, v režimu `auto` rozhodne klasifikátor. Neomezí nový soubor zapsaný do `tools/eet-verify/` (projde až review); libovolný kód stejně pustí `./gradlew` – jde o úklid, ne hranici.
- **Podpis release (`docs/21`):** `Read` deny na `~/.pokladna-signing/**`, `*.p8`, `.gradle/configuration-cache/**` (šifrované položky CC), `~/.gradle/caches/*/cc-keystore/**` (klíč CC) a `~/Library/Keychains/**`. Textová Bash pravidla `*.pokladna-signing*`, `*.gradle/configuration-cache*`, `*cc-keystore*`, `*Library/Keychains*`, `*find-generic-password*`, `*find-internet-password*`, `*dump-keychain*`, `*security *export*`, `keytool*`/`*/keytool*`, `*build-release.sh*` zachytí jakoukoli zmínku (i `$HOME/…`, `/usr/bin/security -q …`, `cd tools/release && ./build-release.sh`). `script`, `expect`, `unbuffer` (výroba TTY, obejde kontrolu terminálu v release skriptu) jsou zakázané.
- **Falešná zamítnutí textových pravidel** (záměrně): `git add`/`git diff --`/`git log -p --`/`bash -n`/`shellcheck` s cestou release skriptu, zpráva commitu s jeho názvem nebo s chráněnou cestou, `grep` v Bashi se slovem `cc-keystore` apod., `rm -rf .gradle/configuration-cache`. Postup: `git add tools/release/`, zprávu bez názvu (nebo `-F soubor`), hledat nástrojem Grep, soubor číst nástrojem Read, mazání CC udělá autor.
- Ověřeno 13. 12. 2026 (Claude Code 2.1.346) neinteraktivním `claude -p --permission-mode dontAsk` ve worktree (sondy s neškodnými soubory): zamítnuto `echo ~/.pokladna-signing/a`, `echo $HOME/…`, `keytool`, `/usr/bin/keytool`, `FOO=1 keytool`, `security find-generic-password`, `cd tools/release && echo ./build-release.sh`, `.venv/bin/python tools/eet-verify/../x.py`, `.venv/bin/python -c …` (s `--setting-sources project,local`), Read/`cat`/`head`/Edit/Write na chráněný soubor, `//**/…` i `~/**/…` mimo pracovní adresář (`**/…` mimo něj neplatí), `echo /usr/bin/security -q find-generic-password`, `script -q /dev/null true`, zmínka `~/Library/Keychains`, Read `local.properties` a `.p12` v hlavní kopii, Write do `…/tools/claude/`, `pip install -r` jiného souboru; povoleno `pip install -r tools/eet-verify/requirements.txt`, `verify_template.py`, `verify_fs_samples.py`, `tools/claude/gradle.sh`, `git status`, `git commit`.
- Uživatelské `~/.claude/settings.json` se slučuje s projektovým: **deny kdekoli vyhraje, ale `allow` z uživatelského souboru platí také** – široké `Bash(.venv/bin/python:*)` nebo `Bash(.venv/bin/pip install -r:*)` v uživatelském souboru zúžení v projektu obejde (13. 12. 2026 tam byly). Udržovat sladěné; deny na podpis patří i do uživatelského souboru (session spuštěná mimo repo projektové nastavení nenačte).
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
git config core.hooksPath "$PWD/tools/git-hooks"   # v hlavní kopii (~/git/eet); ABSOLUTNÍ cesta, viz níže
git config pull.rebase true
git config fetch.prune true

# volitelně: podepisování commitů SSH klíčem (na GitHubu „Verified“)
git config gpg.format ssh
git config user.signingkey ~/.ssh/id_ed25519.pub
git config commit.gpgsign true
#   + GitHub → Settings → SSH and GPG keys → New SSH key → typ „Signing key“
```

Identita: `burdaz@users.noreply.github.com` (stejná jako v prvním commitu).

**Hooky z hlavní kopie (`core.hooksPath` absolutní):** `core.hooksPath` je ve sdíleném `.git/config` a míří absolutní cestou na `tools/git-hooks` **hlavní kopie** (u autora `~/git/eet/tools/git-hooks`). Všechny worktree tedy spouští hooky hlavní kopie, ne svou vlastní, agentem upravitelnou verzi – změna hooku ve větvi se uplatní až po merge a `git pull` v hlavní kopii. Proto **řídicí session v hlavní kopii zůstává na `main`** (práce na větvích jen ve worktree); pushovat lze z hlavní kopie libovolnou lokální větev (`git push -u origin <větev>`). Relativní `tools/git-hooks` by se vyhodnocovalo vůči kořeni každého worktree (hook z větve, kterou může agent změnit, a ve větvích bez hooku žádný). Hooky: `pre-commit` (tajemství, ověření EetXml), `commit-msg` (Conventional Commits), `pre-push` (níže).

**Pre-push hook** (`tools/git-hooks/pre-push`, platí pro každý push z klonu i worktree, ať ho spustí kdokoli) odmítne:
- push do `main` a do jakékoli větve mimo `feat/`, `fix/`, `docs/`, `chore/`, `refactor/`, `test/` (i tagy);
- mazání vzdálené větve (`--delete`, `:větev`);
- push, který není fast-forward (force, `+větev`), i když vzdálený commit lokálně chybí (pak nejdřív `git fetch`);
- odesílané commity se zakázanými soubory nebo privátním klíčem – stejný seznam jako pre-commit (`tools/git-hooks/zakazane-cesty.sh`); zachytí i commit, který obešel pre-commit. Cesty se čtou oddělené NUL (`-z`), takže diakritiku (`docs/zdroje/Příručka.pdf`, `klíč.p12`) neschová escapování `core.quotePath`; cesta v uvozovkách se odmítne.

Omezení: u nové větve hook kontroluje commity, které nejsou v žádné `refs/remotes/origin/*`, a lokálním remote-tracking refům věří (jejich přepsáním se kontrola zúží). `main` na GitHubu nezávisle chrání ruleset (kap. 3).

Nouzový obchvat dělá **jen autor ručně v terminálu mimo Claude Code**:
- **tag** se pushuje samostatně, jen na commit, který už je v `origin/main` (ověřit `git merge-base --is-ancestor vX.Y.Z origin/main`): `git push --no-verify origin vX.Y.Z`;
- push do `main` mimo PR zastaví ruleset i s `--no-verify` (kap. 3).

## 3. GitHub – checklist (ručně ve webovém rozhraní; hotovo 12. 12. 2026, ověřeno přes `gh api`)

**Settings → General**
- [x] Popis + topics (výběr topics podle autora; návrh: `eet`, `eet2`, `kotlin-multiplatform`, `compose-multiplatform`, `pos`, `android`, `ios`)
- [x] Features: **Wiki ponechat** – bude v ní uživatelská dokumentace (rozhodnutí autora 12. 12. 2026); Projects podle potřeby
- [x] Pull Requests: povolit **jen „Allow squash merging“** (default message: PR title), zapnout **„Automatically delete head branches“**, zapnout „Allow auto-merge“ (pro Renovate) (od B9 je automerge v Renovate vypnutý, nastavení repa může zůstat)

**Settings → Rules → Rulesets → New branch ruleset** (cíl: `main`)
- [x] Enforcement: Active, bypass: Repository admin jen **„For pull requests only“** (admin může obejít jen při merge PR, ne přímým pushem; token v `gh` má práva admina) – hotovo 12. 12. 2026, ověřeno přes API
- [x] Restrict deletions, Block force pushes
- [x] Require a pull request before merging (0 approvals stačí – jediný vývojář)
- [x] Require status checks to pass: `jvm-android`, `ios` (objeví se po prvním běhu CI) – **platí jen do přenastavení** podle dalšího bodu
- [x] (14. 12. 2026, nastavil autor: ruleset `ci-ok` + `pr-title`) **Hned po merge PR s jobem `zmeny`:** povinné kontroly změnit na **`ci-ok`** a **`pr-title`** (místo `jvm-android` a `ios`; `ci-ok` se v nabídce objeví po prvním běhu). Podrobně kap. 5, „Job `zmeny` a souhrn `ci-ok` (PR jen s dokumentací)“:
  - do přenastavení jsou povinné `jvm-android`/`ios` a přeskočený job se počítá jako splněný – dokumentační PR projde bez kontroly souhrnu;
  - u `ci-ok` i `pr-title` zvolit zdroj kontroly **„GitHub Actions“** (jinak kontrolu splní i commit status se stejným jménem od jiné integrace);
  - otevřené PR založené před merge `ci-ok` nemají („Expected – waiting for status to be reported“) – pomůže rebase nebo merge `main` do větve.

**Settings → Code security**
- [x] Private vulnerability reporting: **Enable** (odkazuje na něj `SECURITY.md`)
- [x] Dependabot alerts: **Enable** (jen upozornění na zranitelnosti; aktualizace dělá Renovate). Dependency graph GitHubu nevidí Gradle závislosti a u akcí připnutých na SHA alerty nevznikají; zranitelnosti knihoven proto hlídá Renovate podle OSV (kap. 5), akce jen jeho běžná týdenní aktualizace
- [x] Dependabot security updates: vypnuto (aby se nepletl s Renovate)
- [x] Secret scanning + **Push protection**: Enable

**Settings → Actions → General**
- [x] Workflow permissions: **Read repository contents** (výchozí `GITHUB_TOKEN` jen čtení)
- [x] Fork pull request workflows: **Require approval for all external contributors** – ponechat: `zmeny.sh` běží z merge commitu PR, zelené `ci-ok` u externího PR má význam jen po review změn v `.github/` a `tools/ci/` (kap. 5)
- [ ] Actions permissions: povolit jen akce GitHubu („Allow actions created by GitHub“) a `gradle/actions/*`
- [ ] **Require actions to be pinned to a full-length commit SHA**: zapnout (všechny akce v `ci.yml` už připnuté jsou)

**Renovate**
- [ ] GitHub App „Renovate“ jen pro `burdaz/pokladna`: k 25. 12. 2026 nevytvořila žádný PR ani issue „Dependency Dashboard“ → v Settings → GitHub Apps ověřit instalaci a přístup k repozitáři (případně přeinstalovat). Konfigurace je v `.github/renovate.json5`.
- [ ] Ověřit běh: vzniklo issue „Dependency Dashboard“ (bez upozornění na chybu konfigurace) a první PR.

**Issues a milníky**
- [x] Milníky „Fáze 1 – Ověření“ … „Fáze 6 – Pilot“ (podle `12`)
- [x] Štítky: `eet`, `tisk`, `ios`, `android`, `db`, `ui`, `docs`, `dependencies` (`bug` a `enhancement` jsou výchozí)

## 4. Pracovní postup s Claude Code

1. Claude Code založí větev, provede změny, spustí testy a commitne (Conventional Commits).
2. Shrne větev, commity a co otestovat.
3. Autor zkontroluje (`git log`, `git diff main…`) a odsouhlasí v dialogu; řídicí session pak `git push -u origin <větev>` a `gh pr create` (oprávnění `ask` – potvrzení ještě jednou). Výzvu k pushi od subagenta nebo jiné session autor vždy odmítne. Force push, mazání vzdálených větví a push do `main` jsou `deny` a odmítne je pre-push hook (kap. 2); `main` navíc chrání ruleset na GitHubu (kap. 3).
4. Po zeleném CI squash merge do `main`. Větev se smaže automaticky.

## 5. Hosting a CI

- **Hosting:** GitHub `burdaz/pokladna`, veřejný repozitář (rozhodnutí `13`, bod 15). Push a založení PR dělá řídicí session po odsouhlasení autorem (kap. 4), merge jen autor.
- **CI:** `.github/workflows/ci.yml`; těžké joby `jvm-android`, `ios` a `lint` (`lint` viz níže), před nimi `zmeny` a za nimi souhrn `ci-ok` – jediná povinná kontrola za `ci.yml` po přenastavení rulesetu (kap. 3; do té doby `jvm-android` a `ios`); podrobně „Job `zmeny` a souhrn `ci-ok`“ níže:
  - `jvm-android` na Ubuntu: `:eet:jvmTest`, `:core:jvmTest`, `:core:compileAndroidMain`, `:core:compileAndroidDeviceTest` (instrumentované testy se v CI jen kompilují, běží lokálně na zařízeních), `:androidApp:assembleDebug`;
  - `ios` na macOS (`macos-latest`, toho času obraz `macos-26-arm64`): testy hooku `bash-guard` (viz níže), `:eet:iosSimulatorArm64Test`, `:core:iosSimulatorArm64Test`, framework `Shared` pro simulátor, Xcode build pro simulátor bez podpisu.
- **iOS v CI vypnuto (autor 15. 12. 2026):** GitHub opakovaně nepřiděloval macOS runner (job `ios` po 15 min zrušen s `runner_id 0`) a brzdil vývoj. Job `ios` proto běží jen s proměnnou repozitáře **`CI_IOS=true`** (Settings → Secrets and variables → Actions → Variables). Bez ní se přeskočí a `ci-ok` to bere jako v pořádku. **Náhrada:** před každým PR se na Macu pustí `tools/claude/gradle.sh :eet:iosSimulatorArm64Test --rerun :core:iosSimulatorArm64Test --rerun :shared:iosSimulatorArm64Test --rerun`, při změně `tools/claude/` i `tools/claude/hooks/test-bash-guard.sh`. Výsledek patří do popisu PR (šablona). Zapnutí zpět: nastavit `CI_IOS=true`, bez změny kódu. Doplňky (review bezpecaka 15. 12. 2026):
  - **změna `iosApp/`, `shared/build.gradle.kts` nebo `gradle/`:** lokálně navíc Xcode build pro simulátor bez podpisu, `tools/release/check-bundle-id.sh` a `tools/release/check-version.sh --ios` (kroky jobu `ios` v `ci.yml`) – hlídají oddělení prostředí (Debug `.debug` / Release);
  - **PR od Renovate** (Ktor Darwin, SQLDelight native driver, Kotlin, CMP …): před merge iOS lokálně nad větví aktualizovanou na `main`, nebo dočasně `CI_IOS=true` a re-run;
  - **PR z forků se lokálně nespouštějí** (cizí Gradle kód by běžel na Macu s `docs/zdroje/`, keystore a tokeny): po review `.github/`, `tools/` a Gradle souborů dočasně `CI_IOS=true` a re-run v CI;
  - **před každým vydáním a milníkem** zapnout `CI_IOS=true` a ověřit `main`;
  - `CI_IOS` je bezpečnostní nastavení: v osobním repozitáři ho smí měnit každý collaborator s právem zápisu – collaboratory nepřidávat bez revize.
- **Playground z CI nejde:** nepřijímá spojení z cloudových CI. `PlaygroundIT` se v CI přeskočí (chybí `EET_PLAYGROUND=1`), pouští se lokálně (`11`, Příkazy).
- **Renovate:** `.github/renovate.json5` (rozhodnutí `13`, bod 17), GitHub App jen pro tento repozitář (instalaci a běh ověřit podle kap. 3). `osvVulnerabilityAlerts: true` – zranitelnosti podle osv.dev; platí jen pro **přímé** závislosti (tranzitivní, např. Okio, nehlídá; `androidx.sqlite` má `enabled: false`, kontrolovat ručně při změně SQLDelight) a volba je v Renovate experimentální. Opravný PR („[SECURITY]“) nečeká na týdenní rozvrh ani `minimumReleaseAge` a jde mimo skupiny; automerge zůstává vypnutý, kontrola podle `11` („Renovate PR“).
- **Akce na SHA:** všechny `uses:` v `ci.yml` jsou připnuté na plnou SHA s komentářem verze (`# v4.4.0`); SHA aktualizuje Renovate (`helpers:pinGitHubActionDigests`, skupina „GitHub Actions“, bez automerge, `minimumReleaseAge` 7 dní). Po prvním běhu Renovate s `minimumReleaseAge` zkontrolovat v Dependency Dashboardu, že jsou navržené i AGP a pluginy z Gradle Plugin Portalu (výchozí `minimumReleaseAgeBehaviour: timestamp-required` u zdroje bez času vydání aktualizaci tiše odkládá).
- **Kontroly v `jvm-android` před testy:** `tools/ci/kontrola-sql.sh` (`16` kap. 4.2) a `tools/ci/kontrola-site.sh` (síť jen přes `eet` – bez Ktoru a API platformy jinde, bez logování Ktoru, interceptorů, cleartextu, vlastního TLS a výjimek ATS/NSC; `11`, „Kontrola sítě“), obě i se `--samotest`; blokující. Dále `tools/ci/kontrola-prostredi.sh` (pojistka prostředí P1–P7, `27` kap. 4.3; i se `--samotest`; blokující), `tools/ci/kontrola-bgtask.sh` (práce na pozadí iOS: id BGTask v kódu a v Info.plist, `UIBackgroundModes`, zápis `idleTimerDisabled`; `52` kap. 17; i se `--samotest`; blokující, běží na ubuntu nezávisle na `CI_IOS`) a po `assembleRelease` `tools/release/check-apk-prostredi.sh` (ID a `debuggable` debug/release APK podle `output-metadata.json`, `27` kap. 4.4; i se `--samotest`) a `tools/ci/kontrola-manifestu.sh` (manifest a `res/xml` v debug i release APK, pravidla M1–M10 – zálohy, NSC, oprávnění, exportované komponenty; `32` kap. 6.2; i se `--samotest`, `--aab` jen lokálně; blokující).
- **Testy hooku `bash-guard` v `ios`** (`23`, O15 A): hned po checkoutu `tools/claude/hooks/test-bash-guard.sh` systémovým `/usr/bin/python3 -I -S` (Pythonem z výchozího Xcode, stejně jako ostré nasazení na Macu autora); blokující, bez nové akce, bez sítě a secrets. `python3` v PATH runneru je jiný (Homebrew, na obrazu 20261207 verze 3.15) a nepoužívá se. **Verze:** obraz `macos-26-arm64` 20261207.0551 má výchozí Xcode 26.6 (17F113); jeho `/usr/bin/python3` je **3.9.6** (ověřeno prvním během CI 13. 12. 2026, #33; 394 případů, průměr ~160 ms na volání). Krok vždy vypíše verzi, cestu (`xcrun -f python3`) a verzi Xcode; jiná verze než 3.9.x **job shodí** (anotace `bash-guard`, rozhodnutí autora 13. 12. 2026). Krok má `timeout-minutes: 5` a spouští Python i testy bez `DEVELOPER_DIR`/`SDKROOT`/`TOOLCHAINS` (`unset`, jako ostré nasazení, `23` kap. 6). Při selhání kvůli verzi (typicky změna obrazu `macos-latest`) ověřit hook na nové verzi lokálně a rozhodnout o cílové verzi (`23`, O15 B = Ubuntu se `setup-python` 3.9). Změna obrazu `macos-latest` mění i Xcode, a tím Python.
- **Checkout bez tokenu:** všechny joby mají u `actions/checkout` `persist-credentials: false` (`GITHUB_TOKEN` nezůstane v `.git/config`).
- **Cache Gradlu jen z `main` a jen po úspěchu:** podrobně „Gradle cache“ níže.
- **Dependency verification:** `gradle/verification-metadata.xml` (sha256, strict i v CI); kdy a jak přegenerovat: `11`, „Ověření závislostí“. Mimo Gradle resolution zůstává zbytkové riziko (Konan LLVM/sysroot, JDK, Android SDK).
- **Odloženo** (samostatná PR): `FAIL_ON_PROJECT_REPOS`; odebrat nepoužívaný foojay plugin; `setup-gradle` v6 s `cache-provider: basic` (výchozí „Enhanced Caching“ je proprietární); PGP pro kritické skupiny závislostí před 1.0.

### Gradle cache

- **Pravidlo:** `setup-gradle` ve všech jobech `cache-read-only: ${{ github.ref != 'refs/heads/main' || job.status != 'success' }}` – Gradle User Home do cache zapisuje jen push do `main` a jen úspěšný job; PR (i z forků) cache jen čtou (ochrana proti otrávení cache, bezpecak u #28). Část `github.ref` odpovídá výchozímu chování akce, je explicitně kvůli čitelnosti a odolnosti proti změně výchozí hodnoty.
- **Proč `job.status`:** post krok `setup-gradle` (v4.4.3) běží i po neúspěšném jobu (`post-if: '!cancelled()'`) a cache uloží vždy (při pádu jen přeskočí úklid); volba „ukládat jen při úspěchu“ neexistuje. Post krok ale vstup `cache-read-only` čte znovu (`configuration.ts`, `caches.ts`: při read-only skončí před úklidem i uložením) a runner vstupy vyhodnocuje při každém spuštění kroku, tedy i v post fázi, s aktuálním `job.status` (`actions/runner`: `ActionRunner.RunAsync` → `EvaluateStepInputs` bez ohledu na fázi; `StepsRunner` aktualizuje `JobContext.Status` před post kroky). Ověřeno staticky ve zdrojích (bezpecak, 14. 12. 2026), ne během. Incident 14. 12. 2026: `lint` na `main` spadl na přechodném výpadku stahování pluginu, post krok uložil cache i s negativním záznamem o chybějícím modulu (výchozí doba cca 24 h) a každý další běh, který cache obnovil, padal na stejné chybě, dokud se cache ručně nesmazala.
- **Bez `continue-on-error` a `|| true` u Gradle kroků** v jobech se `setup-gradle`: kryly by pád, `job.status` by zůstal `success` a otrávená cache by se uložila.
- **Ověření během** (na PR nejde, cache je tam read-only vždy). Hlavní kritérium je Actions → Caches, log jen doplňkem:
  - *hned po merge* (pozitivní kontrola – podmínka nesmí blokovat i úspěšné běhy): první push do `main` musí u každého jobu (`jvm-android`, `ios`, `lint`) přidat záznam `gradle-home-v1|…` končící SHA toho commitu; v logu „Post …setup-gradle“ nesmí být „Cache is read-only“. Jinak by se cache tiše přestala ukládat (CI zelené, jen pomalé).
  - *při prvním selhání jobu na `main`*: pro daný job a SHA nesmí záznam přibýt; v logu post kroku „Cache is read-only: will not save state…“, bez „Saved cache entry with key …“. Pokud se cache uložila, podmínka nefunguje – řešit samostatnou PR (krok `if: failure()` mazající `~/.gradle/caches/modules-2`, nebo vlastní `actions/cache` s `if: success()`).
- **Postup při incidentu** (otrávená cache – job padá po re-runu na stejné chybě resolve): **nejdřív** smazat záznamy `gradle-home-v1|…` v Actions → Caches (případně `gh cache list` / `gh cache delete`, dělá autor), **pak** Re-run – re-run před smazáním obnoví otrávenou cache znovu. `--refresh-dependencies` v CI znamená dočasnou změnu workflow přes PR a zdravou cache uloží až úspěšný běh na `main`; obvykle stačí smazání. Bez zásahu se cache uzdraví sama po vypršení negativního záznamu (cca 24 h), protože neúspěšné běhy už nové otrávené záznamy neukládají.
- Upgrade na `gradle/actions` v6 tohle podle poznámek k vydání neřeší (neověřeno ve zdroji v6) a mění licenční model cache (viz Odloženo výše).

### Příprava Gradlu

Jobům `jvm-android`, `ios` a `lint` předchází krok „Příprava Gradlu“ (`tools/ci/gradle-priprava.sh`, `timeout-minutes: 10`): `./gradlew help --stacktrace` vyřeší pluginy a konfiguraci a při selhání se zopakuje (celkem 3 pokusy, odstup 15 s a 45 s); po posledním neúspěchu job padá s výstupem a exit kódem posledního pokusu, výpis všech pokusů zůstává v logu. Důvod (19. 12. 2026): krátký výpadek Maven Central nebo Plugin Portalu shodil konfiguraci (plugin „was not found“). **Opakování neřeší neshodu otisku:** když Maven Central vypadne jen na chvíli a Gradle vezme marker POM z Plugin Portalu, kde má jiný obsah, kontrola otisku správně selže a Gradle si ten soubor v témže jobu pamatuje. Pomůže jen ruční Re-run na čistém runneru (neúspěšný běh cache neukládá). Opakuje se **jen stažení**: testy a lint se neopakují, `verification-metadata.xml`, pořadí repozitářů (`google`, `mavenCentral`, `gradlePluginPortal`) ani `cache-read-only` se nemění a nikde není `continue-on-error` ani `|| true` (jinak by `job.status` nezabránil uložení otrávené cache, viz výše). Úspěch až po opakování vypíše anotaci `::warning title=Příprava Gradlu::` s pevným textem. Skript má `--samotest` (spouští se v kroku před ostrým během; bez Gradlu a bez čekání). Změna skriptu není v allowlistu `zmeny.sh`, tedy spouští plné CI; změna `ci.yml` způsobí upozornění `kontrola-otisku.sh` (očekávané).

### Job `zmeny` a souhrn `ci-ok` (PR jen s dokumentací)

- **`zmeny`** (první job, Ubuntu, 5 min, checkout s `fetch-depth: 0` a `persist-credentials: false`): `tools/ci/zmeny.sh --samotest` a pak `tools/ci/zmeny.sh "$UDALOST" "$BASE_REF" "$BASE" "$HEAD_SHA"` (událost, cílová větev a SHA PR jen přes `env`, žádná interpolace v `run`). Výstup `jen_dokumentace=true|false` jde do `outputs` jobu a do Job Summary. `jvm-android`, `ios` a `lint` mají `needs: zmeny` a `if: ${{ !cancelled() && needs.zmeny.outputs.jen_dokumentace != 'true' }}` – při `true` se přeskočí, cokoli jiného (i prázdný výstup) je spustí; `!cancelled()` zajistí, že při selhání `zmeny` (i na `main`) běží naplno, místo aby se přeskočily.
- **Fail-closed** – `true` jen když vše sedí: událost přesně `pull_request` (push do `main` vždy plné CI); cílová větev PR přesně `main` (PR nad jiným PR se po smazání jeho větve přesměruje na `main`, ale CI se znovu nespustí – `edited` není mezi typy událostí – a zelené `ci-ok` by zůstalo); base i head 40 hex znaků; `git diff --raw -z --no-renames <base>...<head>` uspěje a seznam není prázdný (`--no-renames`: přejmenování `eet/X.kt` → `docs/x.md` by jinak ukázalo jen novou cestu); každá položka je běžný soubor (symlink `120000` nebo submodul `160000` ve starém či novém stavu kdekoli = plné CI, hlídá je `kontrola-zdroju.sh` Z1); každá cesta je na allowlistu. Selhání gitu (neznámý SHA, chybí merge-base) = `false`; neočekávaná chyba skriptu = job selže a `ci-ok` také.
- **Allowlist cest** (vše ostatní = `false`; allowlist, ne denylist – kontroly CI čtou celé adresáře a APFS na macOS nerozlišuje velikost písmen a skládá Unicode, takže `shared/SRC/…`, `IOSAPP/…`, `ſrc/…`, `docs/ZDROJE/…` by denylist obešly):
  1. `*.md` v kořeni (přípona přesně `.md`), název jen tisknutelné ASCII, **kromě `CLAUDE.md`** (řídí agenty, bezpečnostní dopad) **a `PRIVACY.md`** (aplikace nese jeho kopii a shodu hlídá `PribaleneTextyTest`; autor 19. 12. 2026), obojí bez ohledu na velikost;
  2. `.github/*.md` a `.github/ISSUE_TEMPLATE/*.md` (prefix přesně malými), název jen tisknutelné ASCII; tedy ne `.github/workflows/**` (prochází ho `kontrola-prostredi.sh` P6);
  3. `docs/…` (prefix přesně malými): adresářová část jen tisknutelné ASCII (název souboru smí mít mezery, diakritiku i nový řádek); první komponenta pod `docs/` nesmí začínat `zdroje` bez ohledu na velikost (`docs/zdroje` čte `eet/build.gradle.kts` a `PlaygroundIT` – je v `.gitignore`, ale kdyby se dostal do PR, mění testy); žádný segment `src` bez ohledu na velikost (`kontrola-site.sh` S3 čte `**/src/**`); přípona bez ohledu na velikost jen `md`, `png`, `jpg`, `jpeg`, `svg`, `gif`, `pdf`, `txt` (kontroly CI čtou `*.kt`, `*.sq`, `*.sqm`, `**/*.kts`, `**/gradle.properties`, `**/AndroidManifest.xml` kdekoli v repu);
  4. `web/…` (prefix přesně malými; autor 25. 12. 2026): celá cesta jen tisknutelné ASCII; žádný segment `src` (`kontrola-site.sh` S3), `vyvoj` (`kontrola-prostredi.sh` P8), `buildSrc` ani `build-logic` (`kontrola-zdroju.sh` Z2) bez ohledu na velikost; žádný segment začínající tečkou ani `CLAUDE*.md` (řídí agenty); přípona bez ohledu na velikost jen `html`, `css`, `md`, `png`, `svg` (co ve `web/` skutečně je). `kontrola-site.sh` S2 ve `web/` vynechává právě tyto přípony, nová přípona patří na obě místa. Konfigurace serveru (`.htaccess` aj.) na allowlistu není; CSP nastavuje nginx podle `web/README.md`, CI ji neověřuje a hlídá ji review;
  5. cokoli jiného – mimo jiné `.md` v modulech (`eet/`, `core/`, `shared/`, `androidApp/`, `iosApp/`; `kontrola-site.sh` S1/S1b čte celé adresáře), `tools/`, `.claude/**` – je `false`.

  **Pravidlo:** každá nová kontrola CI, která čte `.md`, `docs/` nebo `web/`, musí upravit `povolena()` v `tools/ci/zmeny.sh` a samotest.
- **`ci-ok`** (poslední job, `needs: [zmeny, jvm-android, ios, lint]`, `if: always()`, `permissions: {}`, bez checkoutu): OK jen když `zmeny` = `success` a každý těžký job je `success`, nebo `skipped` při `jen_dokumentace == 'true'` (u `ios` navíc při `CI_IOS≠true`, s varováním v PR); `skipped` jindy, `failure`, `cancelled` i neznámý výsledek = FAIL. Tabulka výsledků v logu i v Job Summary. `always()`, ne `!cancelled()`: přeskočený souhrn by ruleset bral jako splněný.
- **Ruleset (pokyn pro autora):** přeskočený job se jako povinná kontrola počítá za splněný, proto povinné kontroly mají být **`ci-ok`** a **`pr-title`** (ne `jvm-android`/`ios`). (a) Přenastavit **hned po merge** – do té doby jsou povinné `jvm-android`/`ios` a přeskočení se počítá jako splněné. (b) U `ci-ok` i `pr-title` zvolit zdroj kontroly **„GitHub Actions“** (jinak by kontrolu splnil commit status se stejným jménem od jiné integrace). (c) Otevřené PR založené před merge `ci-ok` nemají („Expected – waiting for status to be reported“); pomůže rebase nebo merge `main`. (d) V Actions ponechat schvalování běhů pro externí přispěvatele (kap. 3): `zmeny.sh` běží z merge commitu PR, takže zelené `ci-ok` u externího PR má význam jen po review změn v `.github/` a `tools/ci/`.
- Lokálně: `tools/ci/zmeny.sh --samotest`, ručně `tools/ci/zmeny.sh pull_request main <base_sha> <head_sha>` (`11`, Příkazy).

### Kontroly `lint` a `pr-title`

- **`lint`** (job v `ci.yml`, Ubuntu): `ktlintCheck` a `detekt`, blokující – nález i pád nástroje job shodí (`lintStrictDefault = true`); souhrn v Job Summary, reporty v artefaktu `reports-lint`. SARIF se do code scanning nenahrává. Podrobnosti: `11`, „Lint: ktlint a detekt“.
- **`pr-title`** (`.github/workflows/pr-title.yml`): název PR podle Conventional Commits (název PR = zpráva squash commitu). Jen `pull_request`, `permissions: {}`, bez checkoutu a bez akcí; titulek se nevypisuje.
- **Povinné kontroly:** do přenastavení rulesetu `jvm-android` a `ios`; po merge PR s jobem `zmeny` je autor změní na `ci-ok` a `pr-title` (kap. 3). `lint` se zvlášť nepřidává – pokrývá ho `ci-ok` (lint je od PR „lint-strict“ blokující, `11`).
