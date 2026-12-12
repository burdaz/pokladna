# 12 – Plán vývoje

Stav 11. 12. 2026. **Bez termínu:** do provozu se jde, až bude aplikace hotová a ověřená. Do té doby se neprodává. Kvalita a ověření mají přednost před rychlostí.

Postup po fázích. Fáze se nepřeskakují: další stavíme až na ověřeném základu. Hotové položky odškrtávat (`[x]`) a doplnit datum nebo odkaz na commit.

## Fáze 1 – Rozchodit a ověřit (obě platformy)

- [x] SECURITY.md, CONTRIBUTING.md, PRIVACY.md, šablony issue/PR, upozornění v README, pre-commit hook, Renovate, `permissions` v CI (11. 12. 2026)
- [x] `.claude/settings.json` vytvořit ručně podle `14`, `git config core.hooksPath tools/git-hooks` (11. 12. 2026)
- [x] Před prvním pushem: `git status` bez `docs/zdroje/` a `.p12` (11. 12. 2026, ověřen strom `chore/bootstrap`)
- [x] GitHub podle checklistu v `14` (repozitář už je veřejný): push protection, private vulnerability reporting, ruleset pro `main`, Actions, Renovate, milníky a štítky (12. 12. 2026; Wiki ponechána pro uživatelskou dokumentaci)
- [x] Gradle wrapper 9.6.1 v repu (`CLAUDE.md`, Příkazy) (11. 12. 2026, jar ověřen proti oficiálnímu SHA-256)
- [x] `./gradlew :eet:jvmTest` zelené (oprava chyb kompilace) (11. 12. 2026, kompilace bez chyb, 17 testů + 2 PlaygroundIT přeskočené bez `EET_PLAYGROUND=1`)
- [x] `./gradlew :eet:iosSimulatorArm64Test` zelené (12. 12. 2026, CI job `ios` na PR `fix/platformy`; lokálně čeká na runtime simulátoru)
- [x] `PlaygroundIT` z Macu: ostrý mód → POK `-ff`, opakování → POK, ověřovací mód → chyba 0 (11. 12. 2026 23:56: oba pokusy POK `…-ff`, opakování s novým UUID a `prvni_zaslani=false` dostalo nový POK; ověřovací mód `OverenoOk`; odezva 290 / 43 / 31 ms. Assertem test hlídá jen `-ff` a `test` u 1. pokusu, zbytek je z výpisu)
- [ ] `:androidApp:assembleDebug` + Xcode build, CI zelené – Android hotový (12. 12. 2026, `fix/platformy`: náhrada `Bluetooth.availability`, Kable 0.46.0, FileKit 0.15.0); Xcode build pro simulátor prošel lokálně (Xcode 27.2) po vynechání `x86_64` v `Config.xcconfig`; zbývá zelené CI na PR
- [ ] Ověřovací prototypy S1–S5 z `09` na **Androidu**: import `.p12`, golden podpis, playground, BLE tisk
- [ ] Totéž na **iPhonu**
- [ ] Výsledky zapsat do `09` a `10` (tabulka tiskáren)

**Brána:** pokud S1/S2 (legacy `.p12`) nebo S5 (BLE tisk z iPhonu) selže, nejdřív vyřešit, až pak fáze 2.

## Fáze 2 – Architektonické základy

Rozhodnutí jsou v `13-zakladni-rozhodnuti.md` (11. 12. 2026). Úkolem fáze je je zavést:

- [ ] Modul `core` (KMP, bez Compose) + SQLDelight 2.4.x (drivery `android-driver` / `native-driver`, JVM driver pro testy), první schéma `.sq`, `verifyMigrations` v CI
- [ ] `shared`: MVVM (lifecycle-viewmodel), Koin, Navigation Compose, Compose resources (cs), vlastní téma Material 3
- [ ] Kermit + rotační lokální log + export logu
- [ ] Oddělení prostředí: `debug` = playground, `release` = produkce, skrytý vývojářský režim, pruh „TEST“ v UI
- [ ] ktlint + detekt v CI, šablona PR, Conventional Commits

- [ ] Verzování: SemVer v jednom místě v Gradle → `versionCode` a iOS verze
- [ ] Podpis release: vlastní keystore mimo repo, dokumentace postupu (Play „Use existing app signing key“), CI secrets
- [ ] Testovací strategie: unit testy v `commonTest`, DB testy na JVM driveru, test upgradu DB, UI smoke testy, ruční testy na zařízeních – krátký dokument

## Fáze 3 – Doménové jádro (s testy)

- [ ] Datový model podle `06`, kap. 12.1 → schéma SQLDelight (tržba, položka, pokus o odeslání, vydaná účtenka, uzávěrka, číselná řada, nastavení)
- [ ] Číselná řada `RRZNNNNNNN` (= `porad_cis` = VS), přidělení při zobrazení QR, evidence propadlých čísel
- [ ] Tržba: vznik, uložení `<v4:Data>` (neměnné), storno jako záporná tržba s vazbou
- [ ] Fronta EET – stavový automat z `01`, kap. 6: první pokus, opakování (nové UUID, `prvni_zaslani=false`), klasifikace chyb, backoff, lhůta 48 h (upozornění od 24 h, posílat i po 48 h)
- [ ] Práce na pozadí: Android WorkManager + síťový callback; iOS při spuštění, v popředí a oportunisticky BGTaskScheduler
- [ ] Hlídání času zařízení proti `dat_prij`

## Fáze 4 – MVP (podle `06`, kap. 4.1 a 5)

- [ ] Název a ikona: ověřit kolize v obchodech a známky, návrhy k výběru (`13`, bod 25)

- [ ] Onboarding: potvrzení upozornění na odpovědnost, údaje prodávajícího, EIČ, evidenční jednotka, import `.p12`, test ověřovacím módem, bankovní účet pro QR
- [ ] Prodej: částka a položky, předvolby, Hotově (vrácení)
- [ ] QR platba (SPAYD, VS = číslo dokladu), Zaplaceno / Zrušit
- [ ] Potvrzovací obrazovka se živým stavem EET, indikátor fronty
- [ ] Historie, detail, storno (PIN)
- [ ] Účtenka na žádost: model, renderer rastr (tisk BLE) + PDF (sdílení/e-mail) + zobrazení na displeji, výchozí popis sortimentu, kopie
- [ ] Uzávěrka
- [ ] Roční připomenutí exportu, ruční mazání starých let jen po exportu
- [ ] Export CSV (UTF-8 BOM, `;`), záloha a obnova (nešifrovaná, verzovaný formát, bez klíče)
- [ ] Nastavení: mezní doba odezvy, tiskárna, texty účtenky, PIN, prostředí

## Fáze 5 – Zabezpečení a odolnost

- [ ] iOS: trvalé uložení klíče do Keychain (`WhenUnlockedThisDeviceOnly`)
- [ ] Ověření podpisu potvrzovacích zpráv FS (certifikát GFŘ / I.CA)
- [ ] Automatická obnova pokladního certifikátu přes API CA EET (`02`, kap. 3), upozornění na expiraci
- [ ] Čitelnost venku (kontrast, velikosti), ovládání jednou rukou
- [ ] Odolnost: pád aplikace, restart, vybitá baterie, výpadek sítě uprostřed odeslání (duplicitní doručení)
- [ ] Dotaz na FS k rozporům (`00`, Rozpory a nejasnosti)

## Fáze 6 – Pilot a provoz

- [ ] DIS+: oznámit evidenční jednotku, vygenerovat produkční certifikát (platí 366 dní – až teď)
- [ ] Produkce v **ověřovacím módu** z telefonu (nic se neeviduje)
- [ ] Zkušební den na stánku, kontrola výpisu tržeb v DIS+ proti exportu z aplikace
- [ ] Ostrý provoz

## v2 (po spuštění)

- Lokální katalog zboží, WooCommerce (`06`, kap. 13)
- Air Bank – párování QR plateb přes notifikace My Air (jen Android, `06`, kap. 14)
- Přímé odesílání e-mailu (SMTP), více zařízení na provozovnu
