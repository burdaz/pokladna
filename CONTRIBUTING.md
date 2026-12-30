# Jak přispívat

Díky za zájem. Projekt je ve vývoji, plán a vývojová dokumentace jsou interní, v repozitáři není. Než začnete na větší změně, domluvte se v issue.

## Postup

1. Ke změně nejdřív **issue** (chyba / návrh). U větších změn domluva předem.
2. Práce ve **větvi** (`feat/…`, `fix/…`, `docs/…`, `refactor/…`, `chore/…`), do `main` jen přes **pull request** se zeleným CI.
3. Zprávy commitů podle **Conventional Commits** (viz níže).
4. Merge je squash, takže název PR = výsledná zpráva commitu.

### Zprávy commitů

Formát prvního řádku: `typ(scope)?: popis`

- **Typy:** `feat` (nová funkce), `fix` (oprava), `docs`, `refactor`, `test`, `chore` (build, CI, závislosti, nástroje), `revert`.
- **Scope** je nepovinný, malými písmeny: `eet`, `core`, `shared`, `android`, `ios`, `db`, `build`, `ci`, `deps`.
- **Nekompatibilní změna:** `!` před dvojtečkou (`feat(core)!: …`) nebo patička `BREAKING CHANGE: …` v těle.
- **Popis** česky, v rozkazovacím nebo popisném tvaru, bez tečky na konci, první řádek do ~72 znaků.

```
feat(eet): doslání tržeb po obnovení spojení
fix(core): zachovat číselnou řadu po obnově zálohy
chore(ci): job lint
docs: návrh modulu core
refactor(shared)!: nové rozhraní tiskárny
```

Merge je squash, proto **název PR = zpráva commitu v `main`**. Kontroluje ho workflow `pr-title`. Lokálně totéž hlídá hook `commit-msg` (aktivuje ho stejný `git config core.hooksPath tools/git-hooks` jako pre-commit níže). Propouští zprávy, které tvoří git sám (`Merge …`, `Revert "…"`, `fixup!`/`squash!`/`amend!`).

## Kód

- Kotlin Multiplatform. V `eet/commonMain` a `core` nepoužívat JVM API (`java.*`, `javax.*`).
- Styl: ktlint + detekt běží v CI (job `lint`) a jsou **blokující** – nález shodí build. Lokálně `./gradlew ktlintCheck detekt` (reporty v `build/reports/`), formát vlastních změn opraví `./gradlew ktlintFormat` (výstup projít). Nové nálezy detektu řešit v kódu, do baseline se nepřidávají. Texty UI jen v Compose resources.
- Testy: nová logika s unit testy v `commonTest`.
- **Pravidla EET** hlídají testy modulu `eet` (mimo jiné `GoldenTest` a `SignatureJvmTest`). Změny kanonické serializace (`EetXml`) musí projít golden testy a `tools/eet-verify/verify_template.py`.

## Co nikdy necommitovat

`docs/` (interní dokumentace a podklady FS, část TLP:AMBER), certifikáty `.p12`/`.pfx`, keystore, hesla, `local.properties`. Pre-commit hook to hlídá:

```bash
git config core.hooksPath tools/git-hooks
```

## Licence

Příspěvky jsou pod licencí [Apache-2.0](LICENSE).

---

*English:* contributions are welcome. Open an issue first, work in a branch, use Conventional Commits (`type(scope)?: description`; types `feat`, `fix`, `docs`, `refactor`, `test`, `chore`, `revert`; the PR title becomes the squash commit and is checked by the `pr-title` workflow), and open a PR with green CI. ktlint and detekt run in CI and are blocking; fix the formatting of your changes with `./gradlew ktlintFormat` (review its output) and fix new detekt findings in code. Never commit certificates, keystores, passwords or `docs/`. Code and comments are in Czech.
