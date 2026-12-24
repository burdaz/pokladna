# 30 – Testovací strategie

**Verze 1, 14. 12. 2026** (stav `main` 880ae68). Popisuje **skutečný stav**; co neexistuje, je označeno „zatím neexistuje“ s odkazem na plán. Zadání: `12` fáze 2 „Testovací strategie“. Příkazy a postup spouštění: `11` (nic se zde neopisuje). Návrhy testů jednotlivých PR: `16` kap. 9, `22` kap. 11, `24` kap. 10, `25` kap. 11, `27` kap. 4.

## 1. Sady testů, které existují

| Modul | Cíle testů (adresář) | Obsah |
|---|---|---|
| `eet` | `commonTest` (22 souborů), `jvmTest` (9), `iosTest` (6); `androidMain` bez vlastních testů | formát, `MiniXml`, parser odpovědi, odesílač (`EetOdesilac`, brána B-2), příprava a klasifikace podpisu, `GoldenTest`; JVM: `SignatureJvmTest`, OkHttp transport (`LokalniServer`), `PlaygroundIT`; iOS: `SignatureIosTest`, Darwin transport (`PosixServer`) |
| `core` | `commonTest` (cca 110 souborů), `jvmTest` (6), `iosTest` (5), `androidDeviceTest` (4) | schéma, triggery, invarianty, otevření DB, poškození, migrace, klon a restart řady, prodej, číselná řada, log (redakce, rotace, export) |
| `shared` | `commonTest` (7), `androidHostTest` (2), `iosTest` (1) | Koin (`KoinVerifyTest`, `KoinModulyTest`), pojistka prostředí, start, `DomuViewModelTest`, `ChybaProstrediViewModelTest`, `KontrastTest` |
| `androidApp`, `iosApp` | žádné testy | jen sestavení v CI; kontroly artefaktu níže |

- **`commonTest` běží na všech cílech.** `core`: JVM (`JdbcSqliteDriver`), iOS simulátor (`native-driver`) i Android zařízení (`connectedAndroidDeviceTest`, instrumentace sdílí `commonTest`; `core/build.gradle.kts`). `shared` nemá cíl `jvm()`: `commonTest` běží v `androidHostTest` (`withHostTest`) a na iOS simulátoru; UI testy na hostu by vyžadovaly Robolectric (`11`).
- **Platformní testy** `core`: `JvmOtevreniDbTest`, `Schema1DbJvmTest` (jen JVM: SQL v `1.db` = čerstvá DB = zlatý seznam, žádná data, `freelist_count = 0`), `IosZpevneneCteniTest`, `AndroidZarizeniTest` a `AndroidPopisovaceTest` (jen na zařízení; `AndroidLocaleTest` z `22` kap. 11 v kódu pod tímto názvem není).
- **Schéma:** `SchemaSnimekTest` (zlatý seznam objektů `sqlite_master`), `verifySqlDelightMigration` (`./gradlew :core:verifySqlDelightMigration`, v CI, proti `1.db`), `tools/ci/kontrola-sql.sh` (pravidla Z1–Z17, `11`) s `--samotest`.
- **Golden a podpis (`eet`):** `GoldenTest` + `FsVzory` (vzory FS vložené do kódu) běží na JVM a iOS simulátoru (v CI obojí). `eet` nemá Android host test: Android podpis (`P12Loader`, AndroidKeyStore) ověří jen S1 na zařízení. `SignatureJvmTest`/`SignatureIosTest.podpisVzoruSediNaNasSignedInfo` běží všude včetně CI (podpis vzoru FS sedí na náš kanonický `SignedInfo`). Metody `*podpisTestovacimP12*` (bajtová shoda podpisu testovacím `.p12` na JVM a iOS, `EetPripravaJvmTest` včetně zápisu `obalka.xml`) potřebují `docs/zdroje/` (není v gitu): **bez nich je `eet/build.gradle.kts` vyřadí filtrem, takže CI neověří import `.p12` ani bajtovou shodu podpisu** (jen hláška v logu, `09` kap. 4a). Spolehlivě běží jen lokálně.
- **Python (`.venv`):** `tools/eet-verify/verify_template.py` (šablony `EetXml` proti vzorům FS; spouští ho i `pre-commit` při změně `EetXml.kt`, jinak ručně), `verify_fs_samples.py`, `verify_envelope.py` (obálka z `:eet:jvmTest`, jen s `.p12` – `EetPripravaJvmTest`), `verify_prague_time.py`, `verify_sha256.py`. Vyžadují `docs/zdroje/`, **v CI neběží**.
- **Opt-in měření** `Mereni*Test` (`core/src/commonTest/…/db/`): `MereniKontrolyTest`, `MereniCteniOdlozenychTest`. Zapíná `POKLADNA_MERENI=1` (JVM, iOS), na Androidu argument instrumentace `mereni=1`; bez příznaku se přeskočí (Gradle je ohlásí jako „PŘESKOČENO“). `MereniProdejeTest` (`25` kap. 11) **zatím neexistuje**.
- **`PlaygroundIT`** (`eet/src/jvmTest`): `EET_PLAYGROUND=1`, jen z ČR, reálný playground; bez proměnné se přeskočí.
- **Samotesty kontrolních skriptů:** `tools/ci/kontrola-sql.sh`, `kontrola-site.sh`, `kontrola-prostredi.sh`, `zmeny.sh`, `tools/release/check-apk-prostredi.sh` (všechny `--samotest`, pozitivní i negativní vzorky, u SQL i seznam známých mezí).
- **Hooky:** `tools/claude/hooks/test-bash-guard.sh` (`bash-guard-cases.tsv` ~410 řádků, `test-bash-guard.py`; systémový `/usr/bin/python3 -I -S`). Testy samotných git hooků (`tools/git-hooks/`) **zatím neexistují** (pravidla hooků: `14` kap. 2).

## 2. Co pouští CI (`.github/workflows/ci.yml`, `pr-title.yml`; `14` kap. 5)

| Job | Co |
|---|---|
| `zmeny` | `tools/ci/zmeny.sh` (+ `--samotest`): PR jen s dokumentací nebo `web/` (allowlist, fail-closed) přeskočí těžké joby |
| `jvm-android` (ubuntu) | samotesty a kontroly SQL, sítě, prostředí; `:eet:jvmTest`; `:core:jvmTest`, `:core:compileAndroidMain`, `:core:compileAndroidDeviceTest`; `:androidApp:assembleDebug`; `:shared:testAndroidHostTest`; `:core:verifySqlDelightMigration`; `assembleRelease` bez podpisu, kontrola verze a APK (`check-apk-prostredi.sh`, ID a typ sestavení) |
| `ios` (macOS) | testy `bash-guard`; `:eet:iosSimulatorArm64Test`, `:core:iosSimulatorArm64Test`, `:shared:iosSimulatorArm64Test`; framework `Shared`, Xcode build bez podpisu, kontrola verze a bundle ID |
| `lint` | `ktlintCheck` a `detekt` s `-Plint.strict=true` (blokující; nové nálezy shodí build) |
| `ci-ok` | souhrn všech jobů; přeskočení těžkých jobů přijme jen při `jen_dokumentace=true`; povinná kontrola rulesetu |
| `pr-title` | název PR podle Conventional Commits (povinná kontrola) |

**CI nepouští:** žádné testy na zařízení (kompiluje se jen `androidDeviceTest`), `PlaygroundIT` (playground nepřijímá cloudové IP), `Mereni*Test`, Python `eet-verify`, podpisové testy s `.p12` (viz výše), Android podpis a import `.p12` (žádný test `eet` na Androidu), iOS release testovací binárku (`27` kap. 4.4 a), UI testy, testy git hooků. Lokální běhy před PR pouští řídicí session (`15`).

## 3. Ruční testy na zařízeních

| ID | Ověřuje | Stav (`09`, `12`) |
|---|---|---|
| S1 | legacy `.p12` na Androidu 12+, klíč do AndroidKeyStore | na zařízení čeká (`12` fáze 1) |
| S2, S3 | `SecPKCS12Import` + podpis shodný se vzorem FS | na iOS simulátoru ověřeno (12. 12. 2026), na iPhonu čeká |
| S4 | odeslání na playground z telefonu | JVM ověřeno (`PlaygroundIT`), z telefonu čeká |
| S5 | BLE tisk ESC/POS | odloženo do pořízení tiskárny |
| S6 | OID a řetězec produkčního `.p12` | fáze 6 |
| S7 | Android 12: pragmy SQLite | hotovo (emulátor API 31, moto g06 power API 35) |
| S8 | iOS: DB a Keychain po prvním odemčení | PR 7 (fáze 3) |
| S9, S10 | HTTP/1.1 a transport z iOS, proxy/user CA | před ostrým provozem, S10 nejpozději PR 7 |

- **`connectedAndroidDeviceTest`** (`tools/claude/gradle.sh :core:connectedAndroidDeviceTest`): běží na všech připojených zařízeních. Ověřeno na moto g06 power (Android 15, API 35) a na emulátoru `Pokladna_API_31` (Android 12, SQLite 3.32; poslední výsledek 359 testů po PR 2b, `09` kap. 6). **Fyzický telefon s Androidem 12 není**; po PR 2c a 5a není v `09`/`12` zapsán běh na API 31 (2c: Android 15 509; `09` kap. 6a „neověřeno API 31“) – před zmrazením v1 zopakovat.
- **N8 – měření `quick_check`/`integrity_check`** (`MereniKontrolyTest`, `09` kap. 6): JVM a Android API 35 změřeno, **iOS a API 31 neměřeno**, nejpozději s PR 7. Totéž `MereniCteniOdlozenychTest` (`09` kap. 6a).
- **Pojistka prostředí** (`11`, `27` kap. 4.5): ruční checklist Android debug/release APK, iOS Debug/Release/TestFlight; P5 a P6 jen na dočasné lokální větvi, nikdy merge; Release jen na zařízení bez produkčního onboardingu, dokud platí B-2.
- **Ruční testy prodeje a `MereniProdejeTest`** na Androidu 12 a iPhonu: zbývají po 5a (`25` kap. 11, `12`).
- **Diagnostická obrazovka** (`shared`, `DiagnostikaScreen`) je nástroj pro S1–S4 (`09` kap. 3), ne automatizovaný test.

## 4. Pravidla

- Testy kritických částí (`eet`, kritické části `core`) píše a kontroluje `tester` na modelu **opus**, rutinní na sonnet (`15`, `CLAUDE.md`). Změna `eet` navíc `kontrolor-eet`.
- Gradle jen přes `tools/claude/gradle.sh`; **`FROM-CACHE`/`UP-TO-DATE` = testy neběžely** → `--rerun` (za každou testovací úlohu zvlášť). Výsledek bez skutečného běhu a bez uvedení počtu testů nestačí; počet přeskočených testů (`PŘESKOČENO`, chybějící `.p12`) se hlásí.
- Změna `EetXml`, šablon, podpisu nebo `P12Loader`: `:eet:jvmTest --rerun` a `:eet:iosSimulatorArm64Test --rerun` (`GoldenTest`, `SignatureJvmTest`, `SignatureIosTest`, `EetPripravaJvmTest`), pak `verify_template.py`, `verify_fs_samples.py` a `verify_envelope.py eet/build/eet-verify/obalka.xml` (`11`). Testy s `.p12` nesmí být přeskočené: v logu nesmí být „S2/S3 (podpis testovacími .p12) přeskočeny“ a musí tam být „OVĚŘENO: … bajtově shodné“ (JVM i iOS) – v čerstvém worktree bez `docs/zdroje/` je výsledek zelený, ale podpis neověřený. Změna `Sha256.kt` → navíc `verify_sha256.py`, změna `PragueTime` → `verify_prague_time.py`. Provádí `tester`, ověřuje `kontrolor-eet` (`CLAUDE.md` EET – pravidla a Příkazy).
- Integrační testy proti playgroundu jen lokálně z ČR, nikdy v CI.
- Lint blokující: nové nálezy ktlintu a detektu shodí build. Existuje `config/detekt/baseline.xml` (starší nálezy), nové nálezy se do ní nepřidávají; v `eet` a `core/src/*Main` je zakázána pro vybraná pravidla (`11`).
- **Nikdy** `./gradlew --stop`, `pkill java` ani nic, co zastaví sdílené daemony.
- Testy čtou `.p12` přes Gradle; agent je nečte (`CLAUDE.md`).

## 5. Test upgradu DB – zatím neexistuje

Schéma v1 není zmrazené (R12, `16` kap. 8, otevřené O9 a O11, rozhodnuté a nerealizované O10 a O12 v `16` kap. 13), proto se `1.db` přegenerovává a upgrade nemá co testovat. Existuje jen `verifySqlDelightMigration` (schéma proti `1.db`) a `MigraceTest` (mechanika snímku a selhání migrace, ne reálná data). Po zmrazení v1 (`16` kap. 8, 9): vzorek `v<N>-vzorek.db` s daty, migrace na aktuální schéma, srovnání normalizovaného `sqlite_master` s čerstvou DB, počty řádků a SHA-256 tabulek evidence před/po, `integrity_check`, běh na JVM, iOS i Androidu.

## 6. UI smoke testy – zatím neexistují

`shared` obsahuje dnes jen `DiagnostikaScreen`, pojistku prostředí a obrazovku chyby prostředí. Testovány jsou ViewModely, Koin a kontrast, žádná Compose UI. Závislosti pro UI testy (`compose.uiTest`, Robolectric) nejsou v `gradle/libs.versions.toml`. Plán: fáze 4 (UI prodeje, `12`); zatím se obrazovky ověřují ručně na zařízení (kap. 3).

## 7. Mezery

- Podpisové testy s testovacím `.p12` a skripty `eet-verify` neběží v CI (zdroje FS nejsou v gitu) – jen lokálně před PR.
- Žádné testy na zařízení v CI; Android 12 na fyzickém telefonu a iPhone (S1–S4, S8, S10) neověřeny.
- iOS: neměřeno `quick_check`, čtení odložených DB, ochrana souborů a `F_FULLFSYNC` na zařízení (PR 7).
- Zatím neexistuje: test upgradu DB (kap. 5, po zmrazení v1), UI smoke testy (kap. 6, fáze 4), `MereniProdejeTest`, testy git hooků, iOS release testovací binárka v CI.
- `androidApp` a `iosApp` nemají testy; `P12Loader` (Android/iOS) je pokryt jen na zařízení a simulátoru, certifikát v `eet` (PR 4) čeká na S1–S5.

### 7.1 Nestabilní testy (zatím neopravovat, při dalším selhání doplnit)

| Test | Kdy | Projev | Další běhy |
|---|---|---|---|
| `HlidaniCasuRecenzeTest.spotrebaZPrepocitejSeVT5ZapiseDoDb` (`core`, JVM) | 19. 12. 2026, 1× | `SQLITE_BUSY` při zápisu `udalost` v pomocné transakci `prijmiT5` | třída samostatně i celá sada `core` prošly |
| `OpravaTrezoruTest.opravaLimitZamku` (`core`, iOS simulátor) | 19. 12. 2026, 1× | selhání, příčina nezkoumána | třída samostatně i celá sada `core` prošly |

## 8. Dopady na ostatní dokumenty a PR (provede řídicí session, schémový PR)

- `12` fáze 2: odškrtnout „Testovací strategie“ s odkazem na `30`.
- `00`: nový řádek tabulky pro `30`; `CLAUDE.md` bez změny (rozcestník `docs/` ho jen zmiňuje v `00`).
- `12` řádek 31 (PR 2) a `09` kap. 6a obsahují „neověřeno na API 31“, zatímco řádek 30 a `09` kap. 1a uvádějí S7 na API 31 ověřeno. Nejde o spor: ověřena byla pragma (S7) a testy PR 2b, ne běh po 2c/5a – případně sjednotit formulaci.
- `16` kap. 9 a `25` kap. 11 uvádějí `MereniProdejeTest`; v kódu není (`11` to uvádí správně). Názvy tříd v `22` kap. 11 (`PoskozeniTest`, `DostupnostTest`, `KontrolaIntegrityTest`), `24` (`KlonRestartTest`) a `25` (`TransakceNonCancellableTest`) neodpovídají souborům v `core/src/commonTest` (např. `PoskozenaDbTest`, `PoskozeniOtevreniTest`, `KlonOtevreniTest`, `TransakceProdejeTest`) – při příští úpravě návrhů sjednotit.
- `11` (opt-in měření, CI kontroly) a `14` (CI) stavu odpovídají.

**Rozhodnutí O10 a O12 (14. 12. 2026, zapsáno v `16` kap. 13, v3.9):**

- **Schémový PR před zmrazením v1 spolu s O11** (pro session PR 6 / `28`, která O11 navrhuje): O10 = CHECK `trzba` u `STORNO` jen záporné částky, vazba ve vyměnitelném triggeru `trzba_storno` (`puvodni_trzba_id` xor `duvod_bez_vazby`, výčet jen v triggeru), nový sloupec `puvodni_porad_cis`; O12 = literál `OVERENI_SPOJENI` ve výčtu `udalost.typ` a strážní trigger formátu `detail`. Výměnu `trzba_storno` a `trzba_data_nemenna` (výjimka pro roční mazání, fáze 4) musí umožnit pravidla O11. Stráž `puvodni_porad_cis` sladit s nápravou R17/D1 (`nahrazuje_trzba_id`, `26` D1).
- **Testy** (schémový PR): `TrzbaSchemaTest`/`StornoSchemaTest` – storno s vazbou, bez vazby s každým důvodem, cizí důvod, obojí, ani jedno, bez vazby k prodeji v DB → odmítnuto; `VycetCheckTest` a zlatý seznam `SchemaSnimekTest` (nový typ, trigger, sloupec), `1.db` přegenerovat; `UdalostSchemaTest` – platný `detail` `OVERENI_SPOJENI` projde, cizí znaky, `@`, chybějící klíč, příliš dlouhý, neexistující certifikát selžou; test, že ověřovací zpráva nezmění počty řady, čísel, tržeb a pokusů.
- `06` kap. 5.4: cesta „vratka bez vazby“ (mimo historii, důvod, PIN nad měkkým limitem); `06` F-10 krok 6: záznam `OVERENI_SPOJENI`.
- `17` kap. 7: vratka bez vazby (O10), vratné obaly (evidují se, je-li záloha příjmem; vrácení = záporná tržba, PP str. 30–31) a kauce (neeviduje se, P s.64) – `03` kap. 2.2 je má.
- `25` kap. 5.5: storno bez vazby nemá varování `PuvodniOdmitnuta`; je-li prodej v DB, musí se použít vazba.
- Fáze 4 (záloha, export, roční mazání): DB `JEN_OVERENI` se nezálohuje ani neexportuje, obnova do ní zakázána, `rezim` v manifestu zálohy, smazání souboru po konci vývojářského režimu; roční mazání podle N11 „storno ponechat“; uzávěrka a export s řádkem „vratky bez vazby“.
