## Co a proč

<!-- Název PR = výsledná zpráva commitu (Conventional Commits, např. "feat: fronta EET s dosláním") -->

Souvisí s: #

## Kontrola

- [ ] CI zelené (JVM + Android, iOS)
- [ ] Testy k nové logice (`commonTest`)
- [ ] Změna `EetXml` → golden testy + `tools/eet-verify/verify_template.py`
- [ ] Změna schématu DB → migrace `.sqm` + `verifyMigrations`
- [ ] Texty UI v Compose resources
- [ ] Dokumentace (`docs/`, `CLAUDE.md`, checklist v `docs/12`) aktualizována
- [ ] Žádná tajemství (`.p12`, hesla, keystore, `docs/zdroje/`)
- [ ] Ověřeno na zařízení (pokud jde o tisk, certifikát, BLE, síť)
