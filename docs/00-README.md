# EET 2.0 – podklady pro Android pokladnu do stánku

Pracovní složka projektu: open-source Android aplikace pro prodejce ve stánku (hotovost + okamžitá QR platba), s evidencí tržeb v EET 2.0 a s offline frontou, která se dosynchronizuje po obnovení připojení.

Stav podkladů: **28. 12. 2026** (MVP pro Android v `main` včetně ostrého provozu s ověřením podpisu, zálohy a obnovy; pro 0.3.0 přibyly mimo jiné roční mazání, kombinovaná platba a tisk účtenky, #145–#164; verze 0.3.0 zveřejněná 25. 12. 2026 jako GitHub Pre-release a APK na webu, Google Play zatím ne; 28. 12. 2026 release PR 0.4.0 (Android, změny #166–#202); plán a stav v `12`). Ostrý provoz EET 2.0 začíná **1. 1. 2027**.

## Obsah složky

| Soubor | Obsah |
|---|---|
| `00-README.md` | tento přehled, klíčová zjištění, varianty architektury, otevřené otázky |
| `01-rozhrani-soap-protokol.md` | protokol, struktura zprávy, podpis WS-Security, odpovědi, chybové kódy, stavový automat tržby |
| `02-certifikaty-a-prostredi.md` | playground vs. produkce, endpointy, SLA, pokladní certifikát, CA EET API pro obnovu, uložení klíče na Androidu |
| `03-polozky-zpravy-a-metodika.md` | věcný význam položek, co se eviduje, storna, zálohy, pověření, pravidla doposlání (metodika FS + seminář) |
| `04-legislativa-zakon-180-2026.md` | rozbor zákona č. 180/2026 Sb.: povinnosti, lhůty, sankce, EET OFF, požadavky na aplikaci |
| `05-pruzkum-reseni.md` | open-source knihovny a aplikace, QR platby (SPAYD, Fio API), komerční řešení jako inspirace |
| `06-zadani-produktu.md` | **zadání produktu**: vize, zásady, MVP a další verze, scénáře, účtenka, tisk, e-mail, export, datový model, rizika, akceptační kritéria |
| `07-prototyp-eet.md` | první prototyp EET (JVM, nahrazen): princip kanonické serializace a jeho ověření proti vzorům FS – stále platí |
| `08-volba-technologie.md` | **ADR: Kotlin Multiplatform + Compose Multiplatform** (Android + iOS), omezení iOS, stack a verze |
| `09-overovaci-prototypy.md` | ověřovací prototypy: legacy `.p12` + podpis na Androidu/iOS, playground, BLE tisk; postup testů na Macu |
| `10-vyber-tiskarny.md` | výběr testovací 58mm BLE ESC/POS tiskárny (doporučeno GOOJPRT PT-210), čemu se vyhnout, GATT UUID, tabulka výsledků |
| `11-vyvojove-prostredi.md` | vývojové prostředí na macOS: Android Studio, SDK 37, JDK, Gradle, telefon, iOS, Python venv; **všechny příkazy** (testy, výstup buildů, ověřovací skripty) |
| `12-plan-vyvoje.md` | **plán vývoje** po fázích (ověření → základy → doménové jádro → MVP → zabezpečení → pilot), checklist |
| `13-zakladni-rozhodnuti.md` | **ADR – 25 základních rozhodnutí** (podpis, distribuce, prostředí, moduly, architektura UI, DI, navigace, texty, vzhled, logy, migrace, kvalita kódu, verzování) |
| `14-nastaveni-repozitare.md` | nastavení Claude Code (`.claude/settings.json`), gitu a GitHubu – checklist, pracovní postup commit/push, hosting a CI |
| `15-rizeni-agentu.md` | řízení sessions a agentů Claude Code: role a modely agentů (architekt, oponent, bezpecak, koder, tester, kontrolor-eet, dokumentarista, badatel, designer), postup úkolu, worktree, zásady úspory |
| `16-navrh-modulu-core.md` | **návrh modulu `core`** (v3.11, schváleno 12. 12. 2026, aktualizováno o PR 5a, 6, 4b a 8; novější návrhy `32`–`37`): datový model a schéma v1, stavový automat fronty EET, blokace, číselná řada, oddělení prostředí, otevření a obnova DB, model hrozeb, rozhodnutí R1–R29, pořadí PR |
| `17-eet-tahak.md` | **tahák pravidel EET**: rejstřík (položky, podpis, fronta, chyby, prostředí, storno, QR) s odkazem na kapitolu v `01`–`04` u každého bodu |
| `18-navrh-eet-odpoved.md` | **návrh parseru odpovědi FS** (PR 3a, schváleno 12. 12. 2026, implementováno): typy `EetResult`, pravidla `EetResponseParser` a zpevněného `MiniXml`, Fault bez kódu, mapování na klasifikaci `16` kap. 5.2, odchylky implementace |
| `19-navrh-eet-transport.md` | **návrh transportu EET** (PR 3c, schváleno a implementováno 12. 12. 2026): konfigurace OkHttp a Darwin, jeden POST bez opakování, limit těla 64 KiB, brána ostrého provozu B-2, pinning (O1), HTTP/1.1 na iOS (O3), model hrozeb, odchylky implementace |
| `20-navrh-eet-odesilani.md` | **návrh odesílání EET** (PR 3b, v2.3, schváleno 12.–13. 12. 2026, implementováno): `EetOdesilac` `priprav`/`odesli`, typované chyby podpisu, stáří zprávy podle monotónních i reálných hodin, limit 12 000 B, brána B-2, úkoly pro PR 6 |
| `21-vydani-a-podpis.md` | **verzování, podpis a vydání**: `version.properties`, keystore a zálohy, lokální release build (`build-release.sh` včetně kontrol artefaktu), R8 vypnuté, Google Play (PEPK, ověření otisku), GitHub Releases, iOS, CI, checklist vydání, ztráta klíče |
| `22-navrh-core-otevreni.md` | **návrh otevření DB** (PR 2b, v2.1, schváleno 13. 12. 2026, implementováno; klon a restart řady = `24`, PR 2c): dostupnost, poškození (příznak, odložení, nikdy mazání), `quick_check`, migrace se snímkem, registr a zavírání, D2 = B1, obnova po pádu, rozhodnutí Q1–Q10, odchylky implementace |
| `23-navrh-pretool-hook.md` | **PreToolUse hook `bash-guard`** (v2.1, schváleno 13. 12. 2026): past na omyly a naivní prompt injection pro push a zápisové `gh` i ve tvaru `sh -c`/absolutní cesty; prototyp `tools/claude/hooks/`, aktivace v `~/.claude/settings.json` podle kap. 8 |
| `24-navrh-core-klon.md` | **návrh detekce klonu a restartu řady** (PR 2c, v3, schváleno 13. 12. 2026, implementováno): krok 7 otevření DB, `rozhodnutiZarizeni`, `nactiVolbuZ`, `ZarizeniTrezor` (smlouva pro PR 7), rozhodovací tabulka, potlačení, zpevněné čtení odložených DB, rozhodnutí K1–K6 (vše A), požadavky na PR 5 a 7, odchylky implementace |
| `25-navrh-core-prodej.md` | **návrh prodeje, číselné řady a kontroly hodin** (PR 5a, v3, schváleno 14. 12. 2026, 5a implementováno #48; 5b = volba Z a konfigurace pokladny): `ProdejService`, přidělení čísla, kontrola hodin a potvrzení času obsluhou, stav řady v trezoru, QR rezervace, storno, validace a zaokrouhlení, rozhodnutí P1–P8 (vše A), odchylky implementace (kap. 0.8), dopady na ostatní dokumenty (kap. 17) |
| `26-vyklad-nejasnosti.md` | **výklad nejasností EET – naše rozhodnutí** (14. 12. 2026, místo dotazu na FS): D1–D11 se zdrojem, rozhodnutím, rizikem při jiném výkladu FS a dopadem na kód; D1 náprava odmítnuté tržby = rozhodnutí autora (doporučeno (a)); kdy se k bodu vrátit |
| `27-navrh-pojistka-prostredi.md` | **runtime pojistka prostředí** (v2, schváleno 14. 12. 2026, P1–P5 A, implementováno #44): start jen při shodě typu binárky a ID aplikace, jinak minimální graf s chybovou obrazovkou; jediný zdroj `OvereneProstredi`/`PovolenaDb` (R22); CI kontrola míst vzniku prostředí a APK; požadavky pro PR 4–7 |
| `28-navrh-core-fronta.md` | **návrh PR 6 – fronta EET** (v3.2, schváleno 14. 12. 2026, F1–F11 A): klasifikace s předností UUID (F11), blokace odvozené z DB, backoff, lhůty 24/48 h, dávka jako úloha ve scope core (F9), 3. vrstva B-2 v `core` (F6), certifikát z DB (F7), rozdělení na schémový PR → `fix/eet-odesli-iae` (F10) → PR 6; rozhraní s PR 8 (kap. 13) |
| `29-navrh-core-cas.md` | **návrh PR 8 – hlídání času proti `dat_prij`** (v3, schváleno 14. 12. 2026, O-C1–O-C8 A): odchylka jen z prvního zaslání, pásma (> 2 min varování, > 10 min blokace potvrditelná PINem), kotva času v paměti, `StavCasu`, ověřený čas FS ≤ 300 s, automatické uznání času ověřeného FS; rozhraní s PR 6 (kap. 10) |
| `30-testovaci-strategie.md` | **testovací strategie** (v1, 14. 12. 2026): skutečný stav sad (eet/core/shared, JVM, iOS simulátor, Android host a zařízení, golden testy, `verify_*.py`, samotesty `tools/ci`), co pouští CI (`zmeny` + `ci-ok`), ruční testy na zařízeních (`09` S1–S10), pravidla spouštění; dopady O10/O12 (kap. 8) |
| `31-navrh-eet-certifikat.md` | **návrh certifikátu a klíče** (PR 4, v3.1, schváleno 15. 12. 2026, C1–C12 A; 4a implementováno #62): striktní parser DER, kontrola prostředí podle vydavatele (N-4), `ZnameCa`, klíč v AndroidKeyStore / iOS Keychain, import v `core` (N13), háček aktivace a řez certifikátu pro frontu |
| `32-navrh-shared-pozadi.md` | **návrh PR 7 – práce na pozadí a platformní služby Androidu** (v3.2, schváleno 15. 12. 2026, Q1–Q8): rozdělení 7c → 7a trezor a hodiny → 7b otisk schématu → 7d1 společný kód (`RelacePokladny`) → 7d2 WorkManager; implementováno #72, #82, #83, #92, #93 |
| `33-navrh-ui-mvp.md` | **návrh UI MVP 4c-1** (v2.1, schváleno 15. 12. 2026): onboarding PG, prodej Hotově jedním ťuknutím, potvrzení se živým stavem EET, blokace; požadavky REQ 1–14 (kap. 11, 14); implementováno #74 |
| `34-navrh-qr-uctenka.md` | **návrh QR platby a účtenky** (v2.2, 15. 12. 2026): SPAYD s vlastním kodérem QR, okamžitá platba `PT:IP`, model účtenky, PDF 80 mm; implementováno #73, #75; rozhodnutí U1–U24 |
| `35-navrh-uzaverka-export.md` | **návrh uzávěrky, exportu a schématu předvoleb a účtenek** (v1.2, schváleno 15. 12. 2026, Q1–Q7 A): PR A schéma #76, PR B předvolby a `EvidenceUctenek` #81, PR C uzávěrka, export CSV a roční připomenutí #89; PR D roční mazání hotové jako `48` (#153, #155) |
| `36-navrh-ui-4c2.md` | **návrh UI 4c-2** (v3, schváleno 16. 12. 2026): produkční onboarding, nastavení, QR, historie, storno, účtenka, potvrzení času; rozdělení na PR U1–U10, požadavky REQ 15+ na `core`; PIN odložen (U2a) |
| `37-navrh-overeni-podpisu-fs.md` | **návrh ověření podpisu odpovědi FS** (v2, schváleno 16. 12. 2026, Q1–Q3 A): podpis Body, řetězec I.CA, atributy certifikátu FS, shoda prostředí; PR 1a #101, 1b #105, 2 #107; brána B-2 ostrého provozu otevřená #111 |
| `38-navrh-core-historie.md` | **návrh historie, hromadného zařazení a `transactionId` v `core`** (C2; v `main` #104, UI #106) |
| `39-prvni-ostry-test.md` | **první ostrý test v PRODUKCI** (schváleno 17. 12. 2026, **proběhl 19. 12. 2026**, výsledek kap. 8): release build, postup na Motorole, řešení chyb, protokol |
| `40-navrh-ui-uzaverka-export.md` | **návrh UI uzávěrky a exportu** (schváleno 17. 12. 2026): UZ1 → EX1a → EX1b, vše v `main` (#121, #126, #144) |
| `41-navrh-zaloha.md` | **návrh zálohy do souboru a e-mailem** (Z1, schváleno 19. 12. 2026): formát v1, snímek, kontroly, UI |
| `43-navrh-obnova.md` | **návrh obnovy ze zálohy a doslání neodeslaných tržeb** (Z3 → Z2, schváleno 19. 12. 2026) |
| `42-audit-pred-zverejnenim.md` | **audit před zveřejněním** (19. 12. 2026): co je nutné a dobré pro vlastní ostrý provoz a pro zveřejnění cizím stánkařům, průvodce Google Play, rozhodnutí autora (kap. 1a), otevřené otázky |
| `44-navrh-vymena-certifikatu.md` | **výměna certifikátu, údaje pokladny a oznámení v Nastavení** (schváleno 19. 12. 2026): tři samostatná PR |
| `45-navrh-testovaci-rezim.md` | **zkušební režim ve vydané aplikaci** (v3, schváleno 19. 12. 2026): prodej bez certifikátu v odděleném procesu, vlastní DB, nic neodesílá; mění R22 a M2; T1 #132, T2 #141, T3 (vstup, konec, návrat) #142 včetně průchodu na emulátoru; v release čeká vstup a návrat nad založenou ostrou pokladnou a zkouška tisku (S5 krok 9) |
| `46-navrh-naprava-odmitnute.md` | **návrh opravy a odeslání odmítnuté tržby** (v1, 20. 12. 2026; **odloženo (autor 20. 12. 2026), kap. 0 = co FS skutečně odmítá**): stejné číslo, opravená Data v neměnném auditu, bez změny schématu; tři PR |
| `47-navrh-tisk.md` | **návrh tisku účtenky na Bluetooth tiskárnu** (v2, 22. 12. 2026, po posudku oponenta a bezpecaka, **schváleno autorem 22. 12. 2026 (Q1–Q10 varianta A), PT1–PT4 v `main`: #146, #150, #157, #158, #160, opravy SPP po S5 #159; S5 jen zčásti, `09` kap. 11**): obecný ESC/POS rastr, Android BLE + SPP, iOS BLE, systémový tisk jako doplněk, profil, zkušební tisk a průvodce v Nastavení, zápis vydání po připojení, oprávnění a M8/M8b/M8c, znění `PRIVACY.md`, PR PT1–PT4, otázky Q1–Q10 |
| `48-navrh-rocni-mazani.md` | **návrh ročního mazání tržeb a připomenutí exportu** (v2.1, **schváleno autorem 22. 12. 2026**, Q1 B, Q2–Q4 A, vše do 0.3.0): celý nejstarší rok po ověřeném exportu, schéma v2 (první migrace vydané DB), stráže v DB, audit `ROCNI_MAZANI` jako oprávnění, služba `RocniMazani`, pravidlo validátoru zálohy, obnova záloh se starším schématem, naměřené časy (kap. 12); čtyři PR v `main`: #144, #147, #153 (`core`), #155 (UI) |
| `49-navrh-upozorneni-obsluze.md` | **upozornění obsluze na opakovanou chybu 8 a konec platnosti certifikátu** (v2, schváleno 22. 12. 2026): v `main` (#145), odchylky v kap. 12; automatická obnova certifikátu se nedělá; kap. 13: výzva k aktualizaci, když aplikace neumí ověřit podpis FS |
| `50-navrh-kombinovana-platba.md` | **návrh kombinované platby hotově + QR** (REQ 22, schváleno 22. 12. 2026, všude A): jedna tržba na celek, zrušení QR s prodejem převzaté hotovosti, přijaté riziko času tržby; v `main` (#149), průchod na emulátoru hotov |
| `51-navrh-uctenka-vzhled.md` | **návrh vzhledu účtenky** (v2, 22. 12. 2026, **schváleno autorem 22. 12. 2026, Q1–Q11 doporučené varianty**): povinné údaje prodejce (citace ZOS § 16 a OZ § 435, IČO povinné ve formuláři), logo v 1 bitu (PNG/JPEG, bezpečné dekódování, uložení v `nastaveni` bez změny schématu), vlastní text na konci (odstavce S/M/L, tučné, zarovnání, limit výstupních řádků, allowlist znaků), náhled, PDF, rastr a rychlý tisk, zkouška, záloha; UV0 hned, UV1a → UV1b → UV2 po PT3; v `main`: UV0 #151, UV1a #161, UV1b #162, UV2 #163; ověření na tiskárně čeká |
| `52-navrh-ios-platforma.md` | **návrh platformy iOS pro fázi „iOS release“** (v3 schválena autorem 23. 12. 2026; PR A #166, PR B #170, PR D #177; `fullfsync` zapnutý 26. 12. 2026): trezor v Keychainu (rozhraní v `core/iosMain`, pravidla řady sdílená s Androidem), klíč před prvním odemčením a C7, práce na pozadí (R27, `beginBackgroundTask`, BGTaskScheduler, místní oznámení; riziko § 20 / 48 h), ochrana souborů, vyloučení ze zálohy a `fullfsync`, pojistka a bezplatný podpis (P5), zápis pádu, hodiny a verze, varianty zkušebního režimu; otázky Q1–Q22, PR A → B → D (→ C PRODUKCE); bez oblasti iOS-B (`53`) |
| `53-navrh-ios-soubory.md` | **návrh souborů, sdílení a tisku na iPhonu** (iOS-B, v2, 24. 12. 2026, **schváleno autorem 24. 12. 2026, varianty A; Q13: opravu verze dělá B1b**): import `.p12` přes FileKit, export CSV a záloha přes `SouboryExportuIos`, vlastní minimální ZIP nad `platform.zlib` (testy v `commonTest` na JVM i simulátoru), obnova jako nedůvěryhodný vstup, kód verze z `CFBundleShortVersionString`, sdílení PDF, tisk BLE nad Kable, licence knihoven jen v iOS binárce; PR B0 licence → B1a ZIP a obnova → B1b soubory → B2 tisk → B3 logo |
| `54-navrh-ios-produkce.md` | **návrh ostrého provozu (PRODUKCE) na iPhonu** (PR C, v2.1, **schváleno autorem 25. 12. 2026, všechny otázky varianta A**): po získání ADP znovu předložená `52` Q12/Q13 (doporučeno PRODUKCE jen z TestFlightu / App Storu; pojistka P9–P12 blokuje simulátor, Mac a instalaci s `embedded.mobileprovision`), kontrakt trezoru na iPhonu (testovací binárka K/N v obalu `.app`, `devicectl`), přechod z Personal Team na placený tým (Keychain, smazání aplikací se souhlasem autora, návod), Q22 texty (onboarding, README, `PRIVACY.md`, `26` D12), návrat ke stavu ze zálohy iPhonu (volba Z na iPhonu v PRODUKCI vždy neúplná), ruční brány B-iOS-1–13 (doručení oznámení mimo podmínku merge, build z větve C4 jen pro ochranu produkční DB) a zápis do `09`, kroky do prvního buildu z TestFlightu (App ID bez capabilities, štítek soukromí „Data Not Collected“), první ostrý test vedle Motoroly; PR C0–C4, otázky Q1–Q16 |
| `zdroje/oficialni/eet.gov.cz/` | originály z eet.gov.cz (PDF, XSD, WSDL, vzorové zprávy, CA certifikáty, testovací .p12) |
| `zdroje/oficialni/txt/` | textové převody PDF (pdftotext), vhodné pro grep |
| `zdroje/oficialni/rozbalene/` | rozbalené `caeetapi_jwt.yml` (OpenAPI CA EET) a testovací certifikáty pro playground |
| `zdroje/legislativa/` | text zákona 180/2026 Sb. (zakonyprolidi.cz, včetně balastu webu) |

## Klíčová zjištění

1. **Hotová open-source Android aplikace ani Kotlin knihovna pro EET 2.0 neexistuje.** Psát se bude od nuly. Předlohy jsou k dispozici: `openeet-lite` (podpis bez závislostí), `finitoapp/eet-client`, `landsman/eet-client`, offline fronta podle `hospodskej-cz` a UI/DB ve stylu `openPOS` (Flutter). Viz 05.
2. **Protokol je jednoduchý.** Jedna SOAP operace `OdeslaniTrzby`. Zpráva má 2 elementy jen s atributy (UUID, časy, EIČ, id_jednotky, id_pokl, pořadové číslo, částka). Celé `<soap:Body>` se podepisuje přes WS-Security (exc-c14n, SHA-256, RSA-SHA256). Limit zprávy je 12 kB. Viz 01.
3. **Na rozdíl od EET 1.0 neexistuje PKP/BKP ani zjednodušený režim.** Offline znamená jen pozdější doslání. FS vrací **POK**. Zákon **nevyžaduje účtenku**, POK na dokladu ani informační oznámení. Viz 01, 04.
4. **Offline pravidla (zákon § 19–20 + metodika):**
   - při každé tržbě se musí okamžitě pokusit o odeslání; mezní doba odezvy je **≥ 2 s** a nastavuje ji poplatník;
   - při selhání doslat **bezodkladně po pominutí příčiny, nejpozději do 48 h**, a odesílat i po uplynutí 48 h;
   - při opakování se `Data` nemění; hlavička je **nová**: nové UUID, nový `dat_odesl`, `prvni_zaslani=false`;
   - FS páruje duplicity podle `eic|jednotka|pokladna|porad_cis|dat_trzby|částka`;
   - kontrola stáří tržby je jen **propustná** (varování), takže pozdní doslání server neodmítne.
5. **QR platba na místě se eviduje** a okamžikem tržby je **vydání platebního příkazu** zákazníkem (§ 16 odst. 2). Prakticky se eviduje v okamžiku, kdy prodejce potvrdí „zaplaceno“. Automatické párování přes banku (Fio API, polling ≥ 30 s) je možné, ale je to jen doplněk. Viz 04, 05.
6. **Certifikát** je vázaný jen na EIČ (ne na pokladnu ani jednotku). RSA 2048, platnost 366 dní, počet neomezený. Vydává ho CA EET přes MOJE daně / DIS+ jako `.p12` (legacy šifrování, 8znakové heslo). Obnova jde automatizovat přes REST API CA EET (JWT RS256 podepsaný starým klíčem, bez CSR); automatickou obnovu neděláme (autor 22. 12. 2026, `49`). Podepisovat až při odeslání, protože certifikát musí být platný v okamžiku zpracování na serveru. Viz 02.
7. **Konkurence: MOJE eet** (FS, zdarma, webová aplikace pro malé podnikatele, max. 2 jednotky). Oficiálně běží „s připojením k internetu“. Prostor pro nás je v **offline robustnosti, rychlosti, nativním UX a otevřenosti**. Nejbližší komerční vzor je eÚčtenka. Viz 05.
8. **Sankce:** pokuta až **500 000 Kč** (§ 23, 24), mimo jiné za nezaslání údajů. Ztráta telefonu s neodeslanou frontou je reálné riziko, proto je potřeba záloha nebo export fronty.
9. **Transport:** Zpráva se nesmí odeslat podruhé bez vědomí aplikace (opakování = nové UUID). HTTP klienti ale POST tiše opakují (OkHttp po 503 + `Retry-After: 0`, 408, 401, 407; Darwin po 401), proto je transport zvláštní konfigurace s jednorázovým tělem a bez follow-up. Do PRODUKCE se odesílá jen s ověřením podpisu odpovědi FS (brána B-2, v `main` od #111, jen Android). Viz 19, 37.

## Rozpory a nejasnosti ve zdrojích (rozhodnuto v `26`)

Autor 14. 12. 2026: FS se neptáme, pokud umíme rozhodnout sami. Rozhodnutí, rizika a spouštěče k přehodnocení jsou v `26-vyklad-nejasnosti.md`.

| # | Rozpor | Kde | Rozhodnutí |
|---|---|---|---|
| 1 | Opakované zaslání: stejné, nebo nové UUID? | seminář s. 53 vs. s. 57, 58 + metodika s. 5, 33 + rozhraní 3.3.3.1 | **nové UUID** (rozhraní i metodika jsou výslovné) → `26` D4 |
| 2 | Min. datum tržby: produkce „1. 1. 2027 20:00“ vs. „1. 1. 2027 0:00“, playground „1. 7. 2026 20:00“ vs. „1. 7. 2026 00:00“ | seminář s. 43 vs. rozhraní 2.2.4 (bez času) a přístupové informace (kap. 4.1) | 1. 1. 2027 0:00 místního času; kontrola je jen propustná (varování 5) → `26` D8 |
| 3 | Co s tržbou odmítnutou kritickou chybou (2, 3, 4, 6, 7; kód 2 podle ROZH 3.5.4, místo něj může přijít i SOAP Fault nebo žádná odpověď): platí pro ni 48 h? | zákon to neřeší | Kód 4: tržba čeká, blokace do změny certifikátu (`26` D2). Fault a chyba 8: `26` D3. 2/3/6/7: ruční zařazení se stejnými Daty; náprava s opravenými Daty = **rozhodnutí autora** (a)/(b) před zmrazením schématu v1, doporučeno (a) (R17, `26` D1, `12` fáze 6). Do té doby tržba není zaevidovaná a hrozí § 24 (`04` kap. 7 bod 9) |
| 4 | JWT payload pro obnovu certifikátu: YAML vs. PDF | `caeetapi_jwt.yml` vs. `CAEET_postupy_zadost_certifikat_v2.pdf` | `exp` a `iat` ≤ 5 min (přísnější varianta); neověřuje se, automatická obnova se nedělá (autor 22. 12. 2026) → `26` D9, `02` kap. 6 |
| 5 | Jak testovat obnovu certifikátu (CA na playgroundu neběží; `ca.test` a `ca.zkus` bez popisu) | 02 | netestujeme, automatická obnova se nedělá (autor 22. 12. 2026) → `26` D9 |
| 6 | Otevře Android legacy `.p12` (RC2-40 / 3DES)? | 02 | ověřit prototypem na API 26+ |
| 7 | Tvrzení třetích stran o „BKP při výpadku“ | eet-2-0.cz | **neplatí** pro rozhraní v4.1 |

## Technologie (rozhodnuto)

**Kotlin Multiplatform + Compose Multiplatform, Android i iOS** – viz `08-volba-technologie.md`. Původní srovnání variant (nativní Kotlin / Flutter / PWA / tenký klient + server) je překonané; z něj platí, že řešení je **offline-first, bez vlastního serveru, klíč v zařízení**.

## Další kroky

Viz `12-plan-vyvoje.md`. Bez termínu – do provozu až po dokončení a ověření.

## Upozornění k obsahu složky

- Dokumenty „Přístupové a provozní informace“ (playground i produkce) jsou označené **TLP:AMBER** (omezené sdílení). Testovací `.p12` a jejich heslo jsou v `zdroje/oficialni/rozbalene/`. Celé `docs/zdroje/` je proto v `.gitignore` a do veřejného repozitáře se nedostane.

## Hlavní zdroje

- [eet.gov.cz – Pro vývojáře](https://eet.gov.cz/cs/pro-vyvojare), [Dokumenty ke stažení](https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni), [Harmonogram](https://eet.gov.cz/cs/o-eet/jaky-je-harmonogram-eet-2-0)
- [Zákon č. 180/2026 Sb.](https://www.zakonyprolidi.cz/cs/2026-180)
- [Tisková zpráva: prezident podepsal zákon o EET 2.0](https://eet.gov.cz/cs/pro-media/tiskove-zpravy/2026/prezident-podepsal-zakon-o-eet-2-0-evidence-trzeb-1315)
- Repozitáře a komerční řešení: viz `05-pruzkum-reseni.md`
