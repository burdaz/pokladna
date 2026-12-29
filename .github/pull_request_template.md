## Co a proč

<!-- Název PR = výsledná zpráva commitu (Conventional Commits, např. "feat: fronta EET s dosláním") -->

Souvisí s: #

## Kontrola

- [ ] Název PR podle Conventional Commits `typ(scope)?: popis` ([CONTRIBUTING.md](../CONTRIBUTING.md), kontroluje `pr-title`)
- [ ] Větev `feat/`, `fix/`, `docs/`, `chore/` nebo `refactor/`
- [ ] CI zelené: `ci-ok` (JVM + Android, lint; iOS jen při `CI_IOS=true`) a `pr-title`
- [ ] Lint (job `lint`): detekt 0 nálezů (baseline), ktlint bez nových nálezů na změněných řádcích
- [ ] Testy k nové logice (`commonTest`)
- [ ] iOS lokálně na Macu (dokud je iOS v CI vypnuté, `CI_IOS`): `:eet`, `:core`, `:shared` `iosSimulatorArm64Test --rerun` – výsledek; při změně `iosApp/`, `shared/build.gradle.kts` nebo `gradle/` i Xcode build + `check-bundle-id.sh` + `check-version.sh --ios`
- [ ] Lokálně spuštěné testy, které CI neumí (podpis s testovacím `.p12`, playground FS) – které:
- [ ] Změna `EetXml` → golden testy + `tools/eet-verify/verify_template.py`
- [ ] Změna schématu DB → migrace `.sqm` + `verifyMigrations`
- [ ] Nová závislost → `gradle/verification-metadata.xml` (od jeho zavedení) + review `bezpecak`
- [ ] Texty UI v Compose resources
- [ ] Interní dokumentace (lokálně, mimo repo) aktualizována
- [ ] Žádná tajemství ani interní dokumentace (`.p12`, hesla, keystore, `docs/`)
- [ ] Ověřeno na zařízení (pokud jde o tisk, certifikát, BLE, síť)

## Agenti

<!-- Bez této sekce není úkol hotový. -->

| Agent | Závěr | Řešení |
|---|---|---|
| architekt | | |
| oponent | | |
| bezpecak | | |
| kontrolor-eet | | |
| koder | | |
| tester | | |
| dokumentarista | | |

Vynechaní agenti a důvod (zejm. `oponent`, `bezpecak`, `kontrolor-eet`):
