# 12 – Plán vývoje

Stav 14. 12. 2026. **Bez termínu:** do provozu se jde, až bude aplikace hotová a ověřená. Do té doby se neprodává. Kvalita a ověření mají přednost před rychlostí.

Postup po fázích. Fáze se nepřeskakují: další stavíme až na ověřeném základu. Hotové položky odškrtávat (`[x]`) a doplnit datum nebo odkaz na commit.

**Aktuálně:** fáze 1 čeká na S1–S5 na zařízeních. **Fáze 2 běží souběžně s výjimkou z brány fáze 1** (R21, R26 varianta B, schváleno 12. 12. 2026): PR 1, 2, 2b (`core`) a 3a–3c (`eet`: parser, API odesílání, transport) smí vzniknout před S1–S5. Ostatní PR z `16` kap. 2 až po S1–S5. Návrh modulu `core`: `16-navrh-modulu-core.md` (v3.8, schváleno 12. 12. 2026, doplněno o PR 5a). Výjimku z brány dostaly navíc (autor 12. 12. 2026) ktlint + detekt, Kermit, verzování + podpis a základ `shared`. PR 1, 2, 2b, 2c, 3a, 3b, 3c hotové (13. 12. 2026). **Výjimku z brány S1–S5 dostal (autor 14. 12. 2026) i PR 5 `feat/core-prodej`** (čistý `core`, testy na JVM); **5a hotovo (#48, 14. 12. 2026)**, 5b zbývá. PR 4 a 7 dál čekají na S1–S5, stejně jako ostatní PR fáze 2–3.

## Fáze 1 – Rozchodit a ověřit (obě platformy)

- [x] SECURITY.md, CONTRIBUTING.md, PRIVACY.md, šablony issue/PR, upozornění v README, pre-commit hook, Renovate, `permissions` v CI (11. 12. 2026)
- [x] `.claude/settings.json` vytvořit ručně podle `14`, `git config core.hooksPath tools/git-hooks` (11. 12. 2026)
- [x] Před prvním pushem: `git status` bez `docs/zdroje/` a `.p12` (11. 12. 2026, ověřen strom `chore/bootstrap`)
- [x] GitHub podle checklistu v `14` (repozitář už je veřejný): push protection, private vulnerability reporting, ruleset pro `main`, Actions, Renovate, milníky a štítky (12. 12. 2026; Wiki ponechána pro uživatelskou dokumentaci)
- [x] Gradle wrapper 9.6.1 v repu (`11`, Příkazy) (11. 12. 2026, jar ověřen proti oficiálnímu SHA-256)
- [x] `./gradlew :eet:jvmTest` zelené (oprava chyb kompilace) (11. 12. 2026, kompilace bez chyb, 17 testů + 2 PlaygroundIT přeskočené bez `EET_PLAYGROUND=1`)
- [x] `./gradlew :eet:iosSimulatorArm64Test` zelené (12. 12. 2026, CI job `ios` na PR `fix/platformy`; lokálně čeká na runtime simulátoru)
- [x] `PlaygroundIT` z Macu: ostrý mód → POK `-ff`, opakování → POK, ověřovací mód → chyba 0 (11. 12. 2026 23:56: oba pokusy POK `…-ff`, opakování s novým UUID a `prvni_zaslani=false` dostalo nový POK; ověřovací mód `OverenoOk`; odezva 290 / 43 / 31 ms. Assertem test hlídá jen `-ff` a `test` u 1. pokusu, zbytek je z výpisu)
- [x] `:androidApp:assembleDebug` + Xcode build, CI zelené (12. 12. 2026, PR #3 `fix/platformy`: náhrada `Bluetooth.availability`, Kable 0.46.0, FileKit 0.15.0, bez `x86_64` pro simulátor; CI `jvm-android` i `ios` zelené)
- [ ] Ověřovací prototypy S1–S5 z `09` na **Androidu**: import `.p12`, golden podpis, playground, BLE tisk
- [ ] Totéž na **iPhonu**, se S4 i S9 (HTTP/1.1 z Darwin, O3)
- [ ] Výsledky zapsat do `09` a `10` (tabulka tiskáren)

**Brána:** pokud S1/S2 (legacy `.p12`) nebo S5 (BLE tisk z iPhonu) selže, nejdřív vyřešit, až pak fáze 2. Výjimka: PR 1, 2, 2b a 3a–3c (R21, R26 B, viz výše).

## Fáze 2 – Architektonické základy

Rozhodnutí jsou v `13-zakladni-rozhodnuti.md` (11. 12. 2026). Úkolem fáze je je zavést:

- [x] (12. 12. 2026, S7 ověřeno na emulátoru API 31 a moto g06 API 35, viz `09`) Modul `core` (KMP, bez Compose) + SQLDelight 2.4.x (drivery `android-driver` / `native-driver`, JVM driver pro testy), pragmy se zpětným čtením, `db_info`, CI `:core:jvmTest` + `:core:iosSimulatorArm64Test` – PR 1 `feat/core-modul` (`16` kap. 2, 3); na telefonu s Androidem 12 ověřit `09` S7 (pragmy, dialekt)
- [x] (12. 12. 2026, `16` v3.5; `:core:jvmTest` 159/159, `:core:iosSimulatorArm64Test` 153/153, `:core:connectedAndroidDeviceTest` na moto g06 API 35 152/152, `verifyCommonMainPokladnaDbMigration` včetně negativní kontroly, `tools/ci/kontrola-sql.sh` + `--samotest`; review oponent, bezpecak, kontrolor-eet bez BLOKUJE/KRITICKÉ/VYSOKÉ; **neověřeno na Androidu 12 (API 31, SQLite 3.32)** – spustit `:core:connectedAndroidDeviceTest`; otevřené otázky O9–O12 v `16` kap. 13 rozhodnout před zmrazením v1) Jádro schématu v1 a otevření DB podle `16`: tabulky, triggery, `1.db`, `verifyMigrations` v CI, test `sqlite_master`, grep „žádné OR REPLACE“, testy invariantů – PR 2 `feat/core-schema-jadro` (`16` kap. 4)
- [x] (13. 12. 2026, #32, návrh `22` v2.1) Otevření DB: dostupnost, poškození (odložit, nikdy nemazat; příznak → `integrity_check`), `quick_check` (po migraci v transakci, na pozadí na čtecím spojení), migrace se snímkem, `Chybi`, kontrola prostředí a režimu, registr otevřených DB, obnova po pádu – PR 2b `feat/core-otevreni`. Testy JVM 368, iOS 361, Android 15 364, Android 12 359. Zbývá: měření `quick_check`/`integrity_check` na zařízení (N8)
- [x] (13. 12. 2026, #39, návrh `24` v3, K1–K6 A) Detekce klonu instalace a restartu číselné řady proti fake `ZarizeniTrezor` (`16` kap. 3.5 krok 7, 6.6.1): jen nové Z, prodej stojí do rozhodnutí, fronta EET běží; zpevněné čtení odložených DB; E8 `PragueTime.rok` – PR 2c `feat/core-klon`. Testy JVM 764, iOS 996, Android 15 509. Zbývá: Android 12 a iPhone (čtení odložené DB), skutečný trezor v PR 7 (`ZarizeniTrezorKontrakt` = podmínka merge PR 7), požadavky pro PR 5 (`24` kap. 14)
- [x] (13. 12. 2026) Změny `eet` E1–E6 (výjimka R26 B): PR 3a #12 (E1–E4 parser odpovědi, návrh `18`), 3c #18 (E6 transport: bez opakování POST, HTTP/1.1, limit těla 64 KiB, brána B-2, návrh `19`), 3b #21 (E5 `EetOdesilac` `priprav`/`odesli`, typované chyby podpisu, stáří zprávy podle monotónních i reálných hodin, limit 12 000 B, návrh `20` v2.3) (`16` kap. 10). Na zařízení zbývá `09` S10 (iPhone: skutečné TLS, proxy/user CA)
- [x] (12. 12. 2026, #15) `shared`: MVVM (lifecycle-viewmodel), Koin, Navigation Compose, Compose resources (cs), vlastní téma Material 3 (kontrast AAA), diagnostika v `DiagnostikaScreen.kt`
- [x] (13. 12. 2026, #19) Kermit + rotační lokální log + export logu (redakce citlivých hodnot, `docs/11` Logování, `PRIVACY.md`); na zařízení ověřit export a umístění logů
- [ ] Oddělení prostředí: `debug` = playground, `release` = produkce, skrytý dočasný vývojářský režim (playground jen pro ověřovací zprávy, R22), pruh „TEST“ v UI; v datech samostatná DB pro každé prostředí (`16` kap. 7)
  - [x] (13. 12. 2026, #23) iOS Debug bundle ID `cz.ok3nko.pokladna.debug` + kontrola v CI – PR `fix/ios-debug-bundle-id`
  - [ ] V týmu registrovat obě App ID (`cz.ok3nko.pokladna` a `cz.ok3nko.pokladna.debug`)
  - [x] (14. 12. 2026, #44, návrh `27` v2, P1–P5 A) Runtime pojistka (fail-closed): typ Kotlin binárky (`Platform.isDebugBinary` / `FLAG_DEBUGGABLE`) musí souhlasit s bundle ID / packageName, jinak neotevřít DB ani neodesílat EET (rozhodnutí autora 13. 12. 2026, z PR #23). Jediný zdroj prostředí `OvereneProstredi` / `PovolenaDb`, CI `tools/ci/kontrola-prostredi.sh` a kontrola APK. Zbývá: ruční checklist na zařízeních (`docs/11` „Pojistka prostředí“)
  - [ ] Otevřené z `27` kap. 4.4: (a) iOS release testovací binárka v CI; (b) kontrola AAB (`bundletool dump manifest`); (c) volání `tools/release/check-apk-prostredi.sh` nad podepsaným APK v `tools/release/build-release.sh` (jen autor)
- [x] (12. 12. 2026, #14) ktlint + detekt v CI (zatím neblokující), šablona PR, kontrola názvu PR, Conventional Commits (hook `commit-msg`)
- [ ] Lint blokující (`docs/11`): [x] (14. 12. 2026, #41) PR `ktlintFormat` · [x] (14. 12. 2026, #43) PR lint-strict: `.git-blame-ignore-revs`, `lintStrictDefault=true`, baseline detektu přegenerovaná, `@Suppress` u záměrných `catch` v `eet` · zbývá: `lint` a `pr-title` do rulesetu (autor)
  - [ ] PR „chore(core): @Suppress u záměrných catch“ – hned po PR lint-strict, **před PR 6**: pravidlo „Baseline a eet“ (`docs/11`) rozšířit na `core/src/*Main`; ~15 záměrných `catch (Exception/Throwable)` v `core` (PokladnaCore, OtevreniDb, BranaDb, BezpecnyTrezor, Priznak, CteciSpojeni*, Snimkovac, SpravaSchematu, CteniZarizeni) dostane `@Suppress` na parametru s komentářem a jejich hrubé signatury zmizí z baseline detektu (jinak by pohltily i nový `catch` ve frontě EET); review oponent + bezpecak
  - [ ] Malý PR po 5a (z review `chore/core-suppress`): (1) detekt `allowedExceptionNameRegex` u `TooGenericExceptionCaught`/`SwallowedException` nastavit tak, aby nic nepovolil (dnes `_`/`ignored` projde bez `@Suppress`), existující `catch (_: …)` v `eet`/`core` opatřit `@Suppress`; (2) `@Suppress` na úrovni funkce v `core/log` (`ExportLogu`, `Logovani`, `NeblokujiciLogWriter`, `RedakceLogWriter`) přesunout na parametr; (3) `Logovani.kt` – do `problemy` (hlavička exportu) jen `simpleName`, ne `e.message`
- [x] (13. 12. 2026, #30) CI pojistky z PR 3b/3c (`20` kap. 8): zakázat `io.ktor` v build souborech `shared`/`core` a import `io.ktor.*` v jejich zdrojích (detekt `ForbiddenImport` nebo grep), grep na `addInterceptor`/`CLEARTEXT` v `*Main`, pojistka proti `ktor-client-logging`; volitelně detekt `ForbiddenMethodCall` na `posliSoapNa`
- [x] (13. 12. 2026) Údržba: B9 Actions na SHA + `verification-metadata.xml` (#27), Kotlin 2.4.21 kvůli CVE-2026-53914 (#28), pročištění metadat od Kotlinu 2.4.10 (#29), `.claude/settings.json` deny pro podpis release a zúžení `.venv/bin/python` (#25), PreToolUse hook `bash-guard` jako neaktivní prototyp (#22), CI kontrola sítě `tools/ci/kontrola-site.sh` + `cache-read-only` (#30), testy schématu na Androidu 12 + pravidlo pragmat v transakci (#26)
- [x] (13. 12. 2026) Aktivace `bash-guard` v uživatelském nastavení Claude Code (zkoušky `23` kap. 8), testy hooku v CI (#33, #36), GitHub „Allow auto-merge“ vypnuto, nestabilní `DarwinDratTest` = chyba čtení těla v `eet`, opraveno (#37)
- [ ] Údržba – zbývá: pre-push kontrola URL cíle a `local_ref = remote_ref` (`23` O14); fine-grained token `gh` jen pro tento repozitář (`23` O11); zbylé zkoušky hooku (`23` kap. 8: subagent, `claude -w`, jiný projekt, fail-closed, `-p`/`dontAsk`); odolnost runneru testů hooku (prázdný `.tsv` = chyba, výpis přes `%r`); detekt na Kotlinu ≥ 2.4.20 → povýšit a `--prune` zbylých 8 komponent 2.4.10; doporučení bezpecaka k podpisu: ask `pbpaste`/`osascript`, komentář `build-release.sh:34`, deny `openssl … pkcs12`

- [x] (13. 12. 2026, #20) Verzování: `version.properties` → Android `versionCode`/`versionName` a iOS verze, `check-version.sh` v CI
- [x] (13. 12. 2026, #20) Podpis release: keystore mimo repo (`~/.pokladna-signing`), `tools/release/build-release.sh` (jen autor v terminálu), hooky na podpisové soubory a hesla, postup Play a iOS v `21`; podepsaný release v CI při tagu (varianta C, `21` kap. 7) zatím jen popsán
- [ ] Testovací strategie: unit testy v `commonTest`, DB testy na JVM driveru, test upgradu DB, UI smoke testy, ruční testy na zařízeních – krátký dokument

## Fáze 3 – Doménové jádro (s testy)

- [ ] Certifikát v `eet`: E7 (striktní parser DER, otisky řetězce), E9 (alias jako parametr, opakovaný import, iOS `AfterFirstUnlockThisDeviceOnly`, přechodné chyby AndroidKeyStore), kontrola prostředí podle vydavatele (N-4), opakovaný import (N13) – PR 4 `feat/eet-certifikat` (`16` kap. 5.10, 10). Navíc: kontrola vydavatele `.p12` vůči `OvereneProstredi` (`27` kap. 2.4); `e.message` v `P12Loader.android` sjednotit na `PuvodChyby.z` (bezpecak, #43). Z `25` kap. 5.6, 17: limit DER certifikátu tak, aby obálka s Daty 512 B nepřesáhla 12 000 B (test s fake signerem přes `EetPriprava`); `upravPokladnu` (5b) porovná EIČ s certifikátem (varování)
- [x] (13. 12. 2026, #39) `PragueTime.rok` (E8) – hotové už v PR 2c
- [x] (14. 12. 2026, #48, návrh `25` v3, P1–P8 A) **PR 5a `feat/core-prodej`:** číselná řada `RRZNNNNNNN` (= `porad_cis` = VS; přidělení jen zvýšením řady, 10 nových triggerů a 3 indexy), kontrola věrohodnosti hodin (ověřený čas FS, potvrzený rok, `MIN_CAS_KODU_S`, potvrzení času obsluhou za PINem, jednorázové potvrzení data u nové produkční DB; pravidlo „rok > rok(`dat_prij`) + 1“ vypuštěno), stav řady v trezoru (`casFs`, single-flight čtení s limitem 3 s, `TREZOR_BEZ_PODPORY`), QR rezervace a propadlá čísla (`ZRUSENO`/`NEDOKONCENO`), `ProdejService` (hotově, QR, storno s P3 A, zaokrouhlení hotovosti polovinou od nuly, spropitné), audit, `eet`: `EetPriprava.kontrolaDat` (P6 A), CI kontrola SQL (Z14c, Z15, Z15b–d, Z16, Z17). Podrobně `16` v3.8 (kap. 0.0e), `25` kap. 0.8. **Zbývá:** ruční testy a `MereniProdejeTest` na zařízeních (Android 12, iPhone; `25` kap. 11)
- [ ] **PR 5b** (`25` kap. 6, P4 A, P5 A): volba Z (`nactiVolbuZ`, `zvolZ`, `navrhZ`), `zalozPokladnu`/`upravPokladnu` (změna EIČ s varováním), ruční vyloučení Z, výchozí `id_pokl` `MOBIL-` + 4 znaky, onboardingová otázka na dřívější používání, přechod na nové Z s posledním číslem staré a prvním číslem nové řady v auditu (`26` D6). Požadavky z review 5a: zaplacená QR + `RESTART_RADY` → nové číslo nového Z; `RucniVylouceni.posledniCislo` do auditu jen ověřené regexem; u T2a přes přelom roku počítat s `rozdil.rok ≠ r.rok` (`25` kap. 0.8, 17). **Žádný release s PR 5 bez PR 6** (tržba bez prvního pokusu, § 16 odst. 1 ZoET; kontrolor-eet)
- [ ] **Dokumentace po 5a – zbývá** (`25` kap. 17; dluh, nezapsáno v příslušných dokumentech): **`17` tahák kap. 1, 7, 8** (přidělení jen zvýšením řady, kontrola hodin bez pravidla „rok > rok(`dat_prij`) + 1“, storno podle P3; jako první); `20` kap. 8 (`LIMIT_ZPRAVY_B` pro core nepotřebný, P6 A `kontrolaDat`, KDoc `EetPriprava`); `24` kap. 2.2 a 14 (pořadí vyklízení trezoru [ODCHYLKA], odkazy na `25` kap. 15); `22` kap. 15 (odkazy na `25` kap. 15); `11` (kontroly Z14c, Z15–Z15d, Z16, Z17; `MereniProdejeTest`); KDoc `Platforma.kt` (s PR 7)
- [x] (14. 12. 2026, #48) Tržba: vznik, uložení `<v4:Data>` (neměnné), storno jako záporná tržba s vazbou – součást PR 5a (tržba vzniká `CEKA`, první pokus a odeslání = PR 6)
- [ ] Fronta EET – stavový automat z `16` kap. 5 (zjednodušeně `01` kap. 6): první pokus, opakování (nové UUID, `prvni_zaslani=false`), klasifikace chyb, blokace, backoff, lhůta 48 h (upozornění od 24 h, posílat i po 48 h), `StavFronty` – PR 6 `feat/core-fronta`. Z `26`: aktivace certifikátu jako spouštěč dávky (D2); detekce opakované chyby 8 u téže tržby (např. ≥ 5 pokusů a > 24 h) → zvláštní stav pro upozornění (D3). **Z `25` kap. 17 (dopady PR 5a):** po `PRIJATO` zapsat `ulozCasFs(dat_prij)` jen při \|`dat_prij` − `ted`\| ≤ 600 s a aktualizovat `StavRadyTrezor.casFs` v paměti (zápis jen přes `StavRadyTrezor`, kontrola Z14c); první `PRIJATO` po potvrzení času porovnat `dat_prij` s `ted` (|Δ| > 600 s → `ODCHYLKA_CASU("zdroj=POTVRZENI")` + trvalé upozornění); lhůty 24/48 h pro tržby s `dat_trzby > teď`; Flow přes `brana.operace`; háček `poVzniku` (kap. 5.4 `16`) se nikdy neblokuje
- [ ] Práce na pozadí: Android WorkManager + síťový callback; iOS při spuštění, v popředí a oportunisticky BGTaskScheduler; skutečný `ZarizeniTrezor` (Keychain / AndroidKeyStore), iOS ochrana souborů, sonda dostupnosti – PR 7 `feat/shared-pozadi`. Z `27` kap. 2.2/2.4: DB a EET v DI jen z `OvereneProstredi`/`PovolenaDb`; vypnout výchozí inicializaci WorkManageru, `WorkerFactory` nikdy `null` (při blokaci no-op worker s `Result.failure()`); každý start Povoleno znovu naplánuje doslání; iOS BGTask při blokaci hned ukončit; žádná sdílená keychain group, App Group ani `sharedUserId`. **Z `25` kap. 17:** smlouva trezoru podle `24` kap. 2.2 včetně `casFs`/`ulozCasFs`, nepřepisování nečitelného úložiště, vyklízení stavů řady podle roku (`24` 2.2 [ODCHYLKA], `Platforma.kt` KDoc), vadná položka bez trvalé blokace; zákaz produkční DB bez trezoru (`podporujeStavRady`, `TREZOR_BEZ_PODPORY`); podmínka merge = `ZarizeniTrezorKontrakt` na zařízení
- [ ] Ochrana dat v aplikaci (`16` kap. 14): Android `dataExtractionRules` (vše vyloučit v `cloud-backup` i `device-transfer`), `networkSecurityConfig` bez cleartext a jen systémové CA, `allowBackup=false`, aplikace není direct-boot aware; iOS ATS bez výjimek, bez `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace`, DB v Application Support s `isExcludedFromBackup` a `CompleteUntilFirstUserAuthentication` pro `.db`, `-wal`, `-shm` i adresář; totéž pro snímky (`…pred-migraci-*`, `…poskozena-*`, `…pred-obnovou-*`) a příznak poškození – s PR 7; navíc z PR 3c (`19` kap. 10): NSC bez `debug-overrides`, ATS bez výjimek, ruční test s proxy/user CA (Android selže, iOS projde = přijaté riziko), CI kontrola `plutil` a NSC
- [ ] Ověřit tvrzení `PRIVACY.md` (vyloučení DB ze záloh a přenosu) proti implementaci a na zařízení (Android cloud i přenos zařízení, iOS) – s PR 7
- [ ] Hlídání času zařízení proti `dat_prij` – PR 8 `feat/core-cas`

## Fáze 4 – MVP (podle `06`, kap. 4.1 a 5)

- [ ] Název a ikona: ověřit kolize v obchodech a známky, návrhy k výběru (`13`, bod 25)

- [ ] Onboarding: potvrzení upozornění na odpovědnost, údaje prodávajícího, EIČ, evidenční jednotka, import `.p12`, test ověřovacím módem, bankovní účet pro QR
- [ ] Prodej: částka a položky, předvolby, Hotově (vrácení). **Požadavky z `25` kap. 17:** UI volá prodej ve scope nezávislém na obrazovce a po zrušeném nebo nejasném výsledku načte `posledniTrzba()` (jinak hrozí dvojí prodej); dialog klonu; potvrzení času za PINem (zobrazit čas posledního záznamu, obsluha opíše dnešní datum); export propadlých čísel
- [ ] QR platba (SPAYD, VS = číslo dokladu), Zaplaceno / Zrušit; zrušení kombinované platby po převzetí hotovosti: upozornit a nabídnout prodej hotově na hotovostní část nebo vrácení hotovosti (`25` kap. 5.3 T2b)
- [ ] Potvrzovací obrazovka se živým stavem EET, indikátor fronty
- [ ] Historie, detail, storno (PIN); ruční i hromadné zařazení odmítnutých tržeb zpět do fronty (`znovuZaraditVse`, R29, `16` kap. 5.3); upozornění „FS tržbu opakovaně nezpracoval“ u opakované chyby 8 s nabídkou postupu podle `26` D1 (D3)
- [ ] Účtenka na žádost: model, renderer rastr (tisk BLE) + PDF (sdílení/e-mail) + zobrazení na displeji, výchozí popis sortimentu, kopie
- [ ] Uzávěrka
- [ ] Schéma v1 doplnit o `predvolba`, `vydana_uctenka`, `uzaverka` (v1 zatím nezmrazená, R12; `16` kap. 4.4)
- [ ] Roční připomenutí exportu, ruční mazání jen potvrzených tržeb z let před aktuálním, po exportu a potvrzení v UI. Snímek `idC = max(rowid)` u potvrzení času (`25` kap. 4.5) předpokládá stabilní `rowid` `cislo_dokladu`: roční mazání, obnova ze zálohy ani `VACUUM`/`VACUUM INTO` ho nesmí rozbít (po takové operaci zapsat nové potvrzení se snímkem, nebo přejít na stabilní pořadový sloupec); `db_info_instalace_audit` u `OBNOVA_ZALOHY` svázat s časem obnovy
- [ ] Export CSV (UTF-8 BOM, `;`, neutralizace vzorců `=`, `+`, `-`, `@`; včetně propadlých čísel a přechodů Z jako doklad logické řady, `26` D6), záloha a obnova (nešifrovaná s rozšířeným upozorněním, verzovaný formát, bez klíče; obnova jako nedůvěryhodný vstup podle `16` kap. 6.6.2)
- [ ] Nastavení: mezní doba odezvy, tiskárna, texty účtenky, PIN, skrytý vývojářský režim (R22; prostředí určuje build); mezní doba 2–20 s (`19`, `20`), UX zásahu podle B-3 (`19`)
- [ ] Brána prvního releasu (`20` kap. 8): diagnostika jen v `debug` (v release jen `overeni=true`), heslo `.p12` nikdy do logu; žádný release s PR 5 bez PR 6

## Fáze 5 – Zabezpečení a odolnost

- [ ] iOS: trvalé uložení klíče do Keychain (`AfterFirstUnlockThisDeviceOnly`; kód v PR 4, E9) – ověřit na zařízení (`09` S8)
- [ ] Ověření podpisu potvrzovacích zpráv FS (certifikát GFŘ / I.CA), `podpis_overen` (`16` kap. 13 O7) = **brána ostrého provozu** (přepne `OVERENI_PODPISU_ODPOVEDI`, B-2, `19`, `20`). Požadavky (B-4, `19` kap. 4): 1) kotva = vložený kořen I.CA (Public CA/RSA 06/2022) se `SecTrustSetAnchorCertificatesOnly(true)`, případně vlastní ověření řetězce, ne systémové úložiště; 2) subjekt `O=GFŘ` a CN podle prostředí: PG `NEOSTRE - playground prostredi EET`, produkce `Spolecne technicke zarizeni spravce dane EET` (`02` kap. 1.1); 3) keyUsage podpisu, platnost certifikátu k `dat_prij`; 4) ochrana proti XML Signature Wrapping (podepsaný prvek = ten, ze kterého se čte); 5) podpis kryje `uuid_zpravy`, `pok` a `test`. Ověření první produkční odpovědi a testu spojení v onboardingu je možné až po přepnutí brány
- [ ] Automatická obnova pokladního certifikátu přes API CA EET (`02`, kap. 3), upozornění na expiraci
- [ ] Čitelnost venku (kontrast, velikosti), ovládání jednou rukou
- [ ] Odolnost: pád aplikace, restart, vybitá baterie, výpadek sítě uprostřed odeslání (duplicitní doručení)
- [x] (14. 12. 2026, větev `docs/dotaz-fs`) Výklad nejasností EET – naše rozhodnutí místo dotazu na FS (`26`; autor 14. 12. 2026: FS se neptáme, pokud umíme rozhodnout sami)
- [ ] Ověřit obnovu certifikátu na testovacím serveru CA EET (`26` D9) – s automatickou obnovou
- [ ] V návrhu ověření podpisu odpovědi rozhodnout kontrolu CN a reakci na neověřený podpis (neplatná odpověď, tržba `CEKA`; `26` D11)

## Fáze 6 – Pilot a provoz

- [ ] DIS+: oznámit evidenční jednotku, vygenerovat produkční certifikát (platí 366 dní – až teď); ověřit `09` S6 (OID a řetězec produkčního `.p12`, O8)
- [ ] Náprava odmítnuté tržby 2/3/6/7 (R17): rozhodnutí autora o variantě (a)/(b) podle `26` D1 (doporučeno (a)) – před zmrazením schématu v1 (R12, O11), nejpozději před ostrým provozem
- [ ] **Brána ostrého provozu: ověření podpisu odpovědi FS** – viz fáze 5 (B-4); do té doby se do PRODUKCE neodesílá (B-2 ve 3 vrstvách: 3c, 3b, `core` PR 6). Android `network_security_config` bez `user` CA a bez `debug-overrides` v release. Pinning: rozhodnuto nepinovat (3c O1 A, 12. 12. 2026)
- [ ] Před ostrým provozem zopakovat kontrolu ALPN a `Alt-Svc` produkce (`09` S9, `26` D10); volitelně `RESTRICTED_TLS` po ověření sad s FS (testssl); ruční S10 na zařízeních (`19` kap. 10)
- [ ] Produkce v **ověřovacím módu** z telefonu (nic se neeviduje)
- [ ] Před pilotem znovu posoudit přijaté riziko iOS Release spuštěného z Xcode (ladění nad produkčním kontejnerem a Keychainem, `27` P5)
- [ ] Zkušební den na stánku, kontrola výpisu tržeb v DIS+ proti exportu z aplikace
- [ ] Ostrý provoz

## v2 (po spuštění)

- Lokální katalog zboží, WooCommerce (`06`, kap. 13)
- Air Bank – párování QR plateb přes notifikace My Air (jen Android, `06`, kap. 14)
- Přímé odesílání e-mailu (SMTP), více zařízení na provozovnu
