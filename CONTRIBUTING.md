# Jak přispívat

Díky za zájem. Projekt je ve vývoji: postup je v [docs/12-plan-vyvoje.md](docs/12-plan-vyvoje.md), rozhodnutí v [docs/13-zakladni-rozhodnuti.md](docs/13-zakladni-rozhodnuti.md). Začněte dokumentem [docs/00-README.md](docs/00-README.md).

## Postup

1. Ke změně nejdřív **issue** (chyba / návrh). U větších změn domluva předem.
2. Práce ve **větvi** (`feat/…`, `fix/…`, `docs/…`), do `main` jen přes **pull request** se zeleným CI.
3. Zprávy commitů podle **Conventional Commits**: `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`.
4. Merge je squash, takže název PR = výsledná zpráva commitu.

## Kód

- Kotlin Multiplatform. V `eet/commonMain` a `core` nepoužívat JVM API (`java.*`, `javax.*`).
- Styl: ktlint + detekt (běží v CI). Texty UI jen v Compose resources.
- Testy: nová logika s unit testy v `commonTest`.
- **Pravidla EET** jsou v [CLAUDE.md](CLAUDE.md), sekce „EET – pravidla“. Změny kanonické serializace (`EetXml`) musí projít golden testy a `tools/eet-verify/verify_template.py`.

## Co nikdy necommitovat

`docs/zdroje/` (podklady FS, část TLP:AMBER), certifikáty `.p12`/`.pfx`, keystore, hesla, `local.properties`. Pre-commit hook to hlídá:

```bash
git config core.hooksPath tools/git-hooks
```

## Licence

Příspěvky jsou pod licencí [Apache-2.0](LICENSE).

---

*English:* contributions are welcome. Open an issue first, work in a branch, use Conventional Commits, and open a PR with green CI. Never commit certificates, keystores, passwords or `docs/zdroje/`. Code and docs are in Czech.
