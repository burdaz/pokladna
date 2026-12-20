# 39 – První ostrý test v produkci (Motorola)

**Test proběhl 19. 12. 2026 a prošel – výsledek v kap. 8.** Kap. 1–7 zůstávají jako postup; stav v nich je k 17. 12. 2026.

**Verze 2 – 17. 12. 2026, SCHVÁLENO autorem 17. 12. 2026 (O1–O11 rozhodnuty, kap. 7).** v2: stav po #105–#110 a PR otevření
B-2 (`feat/b2-otevreni`), kap. 1.1, 1.3, 3, 7. **Verze 1 – 16. 12. 2026.** Postup prvního skutečného zaevidování tržby do produkčního
prostředí FS z release buildu na Motorole (moto g06, Android 15): jedna hotovostní tržba 1 Kč a její storno.
Vychází z `12` (brána prvního releasu, fáze 5–6), `21` (vydání a podpis), `37` (ověření podpisu, přepnutí B-2),
`17` (pravidla EET), `02` (certifikáty, DIS+), `36` (UI U3, U4, U10) a `38` (historie, storno). Kód se tímto
dokumentem nemění. Otevřené otázky jsou v kap. 7.

**Proč:** první podepsaná produkční odpověď je první test produkčního certifikátu i ověření podpisu odpovědi FS
(`37` kap. 13 bod 5; chyba 0 ověřovací zprávy je nepodepsaná). Playground to neověří (jiný vydavatel, POK `-ff`).

**Upozornění:** tržba v produkci je **skutečná evidence** poplatníka (autora) – zůstává u FS i v DB pokladny, nejde
smazat (`16` D1) a patří do účetnictví/daňové evidence. Storno ji nesmaže, jen vyrovná (záporná tržba, `17` kap. 7).

---

## 1. Předpoklady (vše splněné před dnem testu)

### 1.1 Kód a brány

| # | Předpoklad | Zdroj | Stav 17. 12. 2026 |
|---|---|---|---|
| K1 | Ověření podpisu odpovědi FS: PR 1a, 1b, 2 v `main`; `PlaygroundIT` s `Overen`, Android test na Motorole, iOS simulátor | `37` kap. 12, 13 bod 1 | **v `main`**: 1a #101, 1b #105 (`PlaygroundIT` 5× `Overen`, iOS lokálně), 2 #107 (iOS lokálně); **Android test ověření na Motorole nezapsán** |
| K2 | **Přepnutí brány B-2** jedním PR: `OVERENI_PODPISU_ODPOVEDI` (`eet`) a `OSTRY_PROVOZ_CORE` (`core`) = `true`, skutečný `ZdrojOvereniPodpisu` (tripwire `BranaB2VazbaTest`) – **samostatné rozhodnutí autora** | `37` kap. 13 bod 6, `28` F6, `12` fáze 5 | **PR připraven** (větev `feat/b2-otevreni`, kap. 1.3); čeká na push, CI a merge |
| K3 | Ověřovací zprávy do PRODUKCE (test spojení v onboardingu) s přepnutím B-2 [Q2 A] | `37` [Q2], `36` REQ 3 | **součást K2**: `overeniPovoleno(PRODUKCE)` = `true`, test spojení volá `eet` (test `produkceSOtevrenouBranouVolaEet`); `Zavreno` v PRODUKCI nevznikne |
| K4 | UI: U3 historie a detail, U4 storno z Detailu | `36` kap. 2.3, 4.2 | **hotovo**: C2 #104, U3/U4 #106, vratka bez vazby #109 (`core`) a #110 (UI) |
| K5 | Brána prvního releasu (`12`): R-8 proxy + user CA na telefonu (`09` kap. 8a), restart s čekající tržbou, PRODUKCE onboarding (klon, K1) s produkčním certifikátem, diagnostika jen v `debug` | `12` brána prvního releasu | otevřené (oponent: `37` kap. 13 bod 4 je podmínkou přepnutí – O1) |
| K6 | `MIN_CAS_KODU_S` ≤ den testu (jinak `PRED_VERZI_APLIKACE` zablokuje prodej) | `21` kap. 8 bod 11 | dnes 1. 12. 2026 – **prosincovému testu nebrání**; release PR ho posune na půlnoc dne PR (kap. 3.3 bod 2) |
| K7 | QR v PRODUKCI vypnuté (autor 16. 12. 2026) – test jen **Hotově** (od 19. 12. 2026 zapnuto, první ostrý test proběhl jen Hotově) | `12` stav 16. 12. | **v kódu**: K2 přidává `PolitikaProstredi.QR_V_PRODUKCI = false` (`rezervujQr` → `ProstrediNepovoleno`, nic se nezapíše); UI QR v PRODUKCI skrývá (`qrZapnuto` jen PG) |
| K8 | Test jen z **release** buildu: debug build do PRODUKCE nesmí ani s otevřenou B-2 (R22, `OvereneProstredi.povoleneDb` v debug jen PG) | `13` R22 | platí (test `branaB2OtevrenaPropustiProdukci`) |

**Varianta „test před fází 5“ není možná:** bez přepnutí B-2 prodej v PRODUKCI vrací `ProstrediNepovoleno`
(`PrideleniCisla`, brána v prodeji #98) a nic se neodešle. První ostrý test je tedy zároveň první release s B-2
zapnutým – viz otázka O1.

**Co PR otevření B-2 (K2) odemyká** (report kodera, review `kontrolor-eet`, `bezpecak`, `oponent` 17. 12. 2026):
prodej Hotově, storno a vratka v PRODUKCI (`prodejZakazan` = `false` pro `PLNY`); fronta `vytvor(PRODUKCE)`, podpis
a odeslání, ruční odeslání a `znovuZaradit`; ověřovací zprávy do PRODUKCE. Tržba v PRODUKCI se potvrdí jen
s `Overen` od `Z_EET` (shoda 4 hodnot s `Prijato`), jinak `PODPIS_NEOVEREN` a čeká (Q1 A); trigger
`trzba_potvrzeni_podpis` zůstává. Zůstává zavřené: QR v PRODUKCI (K7; od 19. 12. 2026 zapnuto, první ostrý test proběhl jen Hotově), `JEN_OVERENI` v PRODUKCI, debug → PRODUKCE
(K8), iOS PRODUKCE (`produkcePovolena = false` v `PokladnaDi.ios.kt`). **Důsledek (oponent):** po merge do `main` je
každý Android release z `main` ostrý – brána B-2 už nejistí proti předčasnému releasu, jistí jen postup vydání
(`21`) a rozhodnutí autora (O1, O3, O11).

### 1.2 Údaje a certifikát (autor, mimo aplikaci)

1. **Evidenční jednotka** v DIS+ (MOJE daně → EVIDENCE TRŽEB): číslo EJ pro `id_jednotky` (`[1-9][0-9]{0,8}`, aspoň
   2 cifry a poslední cifra 1–4, jinak varování 6; `17` kap. 1).
2. **Produkční pokladní certifikát** `.p12` + heslo z Obslužného portálu EET („Správa pokladních certifikátů EET“).
   Stáhnout do 30 dní od vydání a potvrdit převzetí (`02` kap. 2.4). Soubor jen na Mac autora mimo repo
   a mimo cloud; heslo nikdy do gitu, logu ani konverzace s agentem (CLAUDE.md, `02` kap. 2.6).
3. EIČ poplatníka (`CZ…`) – musí odpovídat CN certifikátu (jinak varování 1).
4. `id_pokl` – výchozí `MOBIL-` + 4 znaky, nebo vlastní (string20 z XSD).

### 1.3 Build

Podepsaný release build s B-2 = `true` jen pro Motorolu: postup v kap. 3. Distribuce pro test **jen sideload**
(`adb install`), ne Google Play ani GitHub Release – viz O3.

**PR otevření B-2 (K2), větev `feat/b2-otevreni`, 17. 12. 2026:** obě konstanty `true`; sdílený predikát
`branaB2Otevrena` ve všech třech vrstvách (transport, odesílač, `core`), aby šla brána případně zavřít jen změnou
konstant; hlídací testy a `kontrola-sql` Z18 hlídají nový stav (jediná `const` deklarace, `*Pro` funkce jen
v `PolitikaProstredi`/`EetTransport`); pojistka `QR_V_PRODUKCI = false` (od 19. 12. 2026 zapnuto, první ostrý test proběhl jen Hotově); texty onboardingu a testu spojení PRODUKCE
bez „prodej zůstane zakázán“; `17` a `19` kap. 3.7 aktualizované. Review: `kontrolor-eet` bez nálezu BLOKUJE/KRITICKÉ;
`bezpecak` 0/0 (4 doporučení k CI pravidlům a testu OkHttp); `oponent` 0 BLOKUJE, 2 KRITICKÉ – texty UI (opraveno)
a podmínky `37` kap. 13 bod 4 (O1). Zapsaná doporučení pro pozdější PR: integrační test zavřené brány (háček
opačného smyslu), test pořadí `check` v `odesli`, samostatný háček pro QR v PRODUKCI, karta „Neprodávejte“ před
prvním přepočtem fronty v PRODUKCI, pravidla Z18 pro backticky a testovací háčky prodeje.

---

## 2. Postup na Motorole

Před začátkem: telefon s aktuálním časem (automatický čas), mobilní data i Wi-Fi funkční, baterie > 50 %.
Zapisovat čas každého kroku (protokol, kap. 6).

| Krok | Akce | Očekávaný výsledek | Při odchylce |
|---|---|---|---|
| 1 | Odinstalovat případnou starší produkční instalaci (`cz.ok3nko.pokladna`, ne `.debug`) – jen pokud v ní **není** evidence (viz O4) | čistá instalace | stop, kap. 4.5 |
| 2 | `adb install build/release/pokladna-X.Y.Z.apk`, spustit | obrazovka pojistky prostředí **neukáže** blokaci; onboarding PRODUKCE; v UI žádný pruh „TEST“ | blokace pojistky = stop (`27`) |
| 3 | Onboarding: potvrzení odpovědnosti, otázka na dřívější používání („ne“), volba Z (návrh `navrhZ`, Z ≠ 0) | `zalozPokladnu` OK; Z uložené, značka v trezoru zapsaná | `ZnackaNezapsana` → „Zkusit zapsat značku“ |
| 4 | Údaje pokladny: EIČ, `id_jednotky` (EJ z DIS+), `id_pokl`, mezní doba odezvy (výchozí) | uloženo | `NeplatneUdaje(pole)` → opravit |
| 5 | Import `.p12` přes výběr souboru (SAF), zadat heslo | certifikát aktivní; vydavatel produkční CA EET; platnost; případné varování neznámého OID (O6) výslovně potvrdit | `JineProstredi`/odmítnutí = stop |
| 6 | Hned po importu smazat `.p12` z úložiště telefonu (Stažené soubory) | kopie jen u autora mimo telefon | – |
| 7 | **Test spojení** (ověřovací zpráva, `overSpojeni`, U10b) | `Ok`, kód 0, `test` = produkce; **bez varování 1 a 6** (EIČ ≠ certifikát, formát EJ); žádné číslo, tržba ani pokus nevznikne | varování 1/6 → opravit údaje, opakovat; `Zavreno` = B-2 nezapnutá (stop); síť → kap. 4.4 |
| 8 | Potvrzení času (karta času, opsání dnešního data, U2b), je-li vyžádáno | prodej povolen | `NeverohodnyCas` → opravit hodiny |
| 9 | **Prodej Hotově 1 Kč** (jedno ťuknutí) | Potvrzení: číslo `RRZ0000001`, stav EET během ≤ mezní doby **POK** (39 znaků, nekončí `-ff`); v prosinci 2026 **varování 5** (datum před 1. 1. 2027, O2) a v aplikaci varování `PredMinimalnimDatem` – obojí očekávané, prodej nezastaví | „Čeká ve frontě“ → kap. 4.1; „NENÍ zaevidovaná“ → kap. 4.2 |
| 10 | Historie → detail tržby | stav `Potvrzena` s POK, 1 pokus `PRIJATO`, `prvni_zaslani`, `transactionId` vyplněné, varování FS žádná (nebo zapsat) | varování → zapsat kód a text |
| 11 | **Kontrola ověřeného podpisu:** stav `POTVRZENA` v PRODUKCI implikuje `podpis_overen = 1` (trigger `trzba_potvrzeni_podpis` jinak potvrzení nedovolí; `37` kap. 8.3) | tržba potvrzená = podpis odpovědi ověřen | `PODPIS_NEOVEREN` (tržba čeká) → kap. 4.3 |
| 12 | Detail prodeje → **Storno**, částka 1 Kč (výchozí zbytek), způsob HOTOVE, potvrdit | Potvrzení „Storno“: nové číslo `RRZ0000002`, celkem −1 Kč, POK | jako krok 9 |
| 13 | Historie: oba řádky; detail prodeje `zbytekKStornu = 0` („Plně vráceno“), vazba na storno; detail storna s vazbou na prodej, vlastní POK | vazby a stavy sedí | rozdíl → zapsat, kap. 4 |
| 14 | Stav EET (karta fronty): nic nečeká, žádná blokace, žádné odmítnuté | čisto | blokace → kap. 4.3 |
| 15 | Volitelně: kontrola na straně FS – zda Obslužný portál EET v DIS+ ukazuje přijaté zprávy (O5) | 2 zprávy, součet 0 Kč | – |

---

## 3. Podepsaný release build s B-2 = `true` pro Motorolu (autor)

Podklad: `21` kap. 1, 3 a 8. **Skript `tools/release/build-release.sh` agent nespouští, číst ho smí** (`21` kap. 3,
pravidla `.claude/settings.json`; autor 19. 12. 2026). Kroky níže souhlasí s obsahem skriptu (O10, kap. 8).

### 3.1 Výchozí stav (17. 12. 2026)

- `version.properties`: `MARKETING_VERSION=0.1.0`; v repu **žádný tag `v*`** – první tag bude první release.
- Konstanty B-2: v `main` ještě `false`; PR otevření (`feat/b2-otevreni`, K2) je přepíná na `true`
  (`eet/…/transport/EetTransport.kt`, `core/…/fronta/PolitikaProstredi.kt`) včetně testů a Z18. Po jeho merge
  platí varianta A kap. 3.2.
- `MIN_CAS_KODU_S` (`core/…/rada/KontrolaHodin.kt`) = 1. 12. 2026 – prosincovému testu nebrání; release PR ho posune
  (`21` kap. 8 bod 11).

### 3.2 Odkud build (podle O1)

| Varianta | Postup | Dopad |
|---|---|---|
| **A (doporučeno): B-2 přepnutá v `main`** – fáze 5 hotová (K1 + PR přepnutí K2 sloučené) | release PR (verze + `MIN_CAS_KODU_S`) → `main` → tag | běžný postup `21` kap. 8; každý další release už má B-2 `true` – pak nesmí jít do obchodu dřív, než autor rozhodne o ostrém provozu (Play/GitHub až po testu) |
| B: testovací větev `release/b2-test` s přepnutím jen pro tento build, `main` dál B-2 `false` | commit přepnutí na větvi, tag na tomto commitu | skript podle `21` kontroluje jen „HEAD = tag“ a monotónnost verze, ne větev (ověřit, O10); tag spotřebuje číslo verze – další veřejný release musí mít vyšší; riziko záměny buildů → APK nikdy do obchodu ani na GitHub |

### 3.3 Kroky

1. **PR přepnutí B-2** (K2, varianta A do `main`): obě konstanty `true` jedním PR, skutečný `ZdrojOvereniPodpisu`,
   upravené testy B-2; plný postup `eet` (kontrolor-eet, bezpecak, oponent), zelené CI, iOS lokálně. **Stav
   17. 12. 2026:** připraveno na větvi `feat/b2-otevreni` (kap. 1.3), čeká na push a merge.
2. **Release PR:** `version.properties` → `0.1.0` (první release; jinak další `MINOR`/`PATCH`), `MIN_CAS_KODU_S` na
   půlnoc (Praha) dne PR, odškrtnutí `12`; zelené CI, merge (`21` kap. 8 body 1–2, kap. 1 „Postup zvýšení verze“).
3. Lokální `main`: `git pull`, čistý strom (`git status`), `tools/release/check-version.sh` OK.
4. **Tag** `v0.1.0` lokálně na sloučeném commitu (`git tag v0.1.0`). Push tagu až po úspěšném testu, nebo vůbec
   (interní build) – rozhodne autor.
5. **Ukončit všechny sessions Claude Code** včetně agentů na pozadí a worktrees: `ps -axo pid,command | grep -F
   .claude/worktrees` nesmí nic vypsat (`21` kap. 3 a kap. 8 bod 4; skript sám hledá proces s „claude“ a chce „ano“).
6. Ve vlastním terminálu autora (ne z Claude Code): `tools/release/build-release.sh`. Skript (`21` kap. 3):
   - odmítne neinteraktivní běh a `CLAUDECODE`, init skripty Gradlu a agenty JVM v `gradle.properties`;
   - ověří čistý strom, `HEAD` = tag `v$MARKETING_VERSION`, monotónnost verze, `tools/release/cert-sha256.txt`,
     keystore a nástroje;
   - načte hesla z Keychain – **dialogy potvrdit jen „Povolit“, nikdy „Vždy povolit“**;
   - sestaví `bundleRelease` + `assembleRelease` bez daemonu a cache, prohledá výstupy na heslo, ověří podpis
     a otisk APK i AAB a zkopíruje `build/release/pokladna-0.1.0.apk` a `.aab` se SHA-256.
7. Zapsat otisk a SHA-256 z výstupu do protokolu (kap. 6).
8. **Pojistka prostředí nad podepsaným APK:** `tools/release/check-apk-prostredi.sh --release build/release/pokladna-0.1.0.apk`
   (ID `cz.ok3nko.pokladna`, bez `application-debuggable`; `21` kap. 8 bod 7). AAB kontrola (`kontrola-manifestu.sh
   --aab`) jen pro obchod – pro sideload není potřeba.
9. **Instalace na Motorolu:** `adb devices` (při více zařízeních `ANDROID_SERIAL`), `adb install
   build/release/pokladna-0.1.0.apk`. Debug instalace `cz.ok3nko.pokladna.debug` je jiná aplikace s vlastní DB a
   zůstává. Případný `INSTALL_FAILED_UPDATE_INCOMPATIBLE` = na telefonu je release podepsaný jiným klíčem → stop,
   neodinstalovávat bez kontroly evidence (O4).
10. **Důkaz, že build má B-2 zapnutou:** krok 7 kap. 2 – test spojení v PRODUKCI vrátí výsledek FS (ne `Zavreno`).
    `Zavreno` = build bez přepnutí → stop, nic neprodávat.
11. Po buildu: `git status` čistý, nic z `~/.pokladna-signing` v repu; dočasné soubory smazat (`21` kap. 8 bod 13).

### 3.4 Co při buildu nedělat

- Nespouštět build z Claude Code, přes `tools/claude/gradle.sh` ani `./gradlew assembleRelease` s hesly v prostředí;
  hesla nikdy přes `-P`, `local.properties` ani `export` (`21` kap. 3).
- Nenahrávat APK/AAB s B-2 `true` do Google Play ani GitHub Releases před rozhodnutím o ostrém provozu.
- Neměnit `build-release.sh` kvůli testu (změny skriptu jen autor, `21`).

---

## 4. Když něco selže

### 4.1 Tržba „Čeká ve frontě“ (bez POK)

- Příčina: síť, timeout (mezní doba odezvy ≥ 2 s, § 19), kód −1/8 nebo neplatná odpověď. Tržba **je** evidovaná
  včas, pokud první pokus proběhl (§ 20: doslat bezodkladně, nejpozději do 48 h; `17` kap. 4).
- Postup: nechat aplikaci v popředí s funkční sítí – fronta doslání plánuje sama (backoff); nic neodesílat ručně
  znovu jako novou tržbu (vznikl by duplikát). Po obnovení sítě do minut POK. Opakování = stejná Data, nové UUID,
  `prvni_zaslani=false` (`17` kap. 4).
- Opakovaný kód 8 (`Ceka.opakovana8`) → karta „FS tržbu opakovaně nezpracoval“ → kontakt FS (`36` kap. 4.3).
- Od 24 h upozornění R7, po 48 h se posílá dál.

### 4.2 Tržba „NENÍ zaevidovaná“ (odmítnutá, kód 2, 3, 6, 7)

- Detail ukáže kód FS a `transactionId` (pro podporu FS). Chyba 6 = EIČ (kontrola integrity včetně kontrolní číslice; varování 6 = jednotka, `46` kap. 0.1) → blokace `EIC`; 2× po sobě
  stejný kód 2, 3, 7 → blokace `SYSTEMOVA` (R29).
- Postup: opravit příčinu (údaje pokladny), pak **Zařadit znovu** v detailu (`znovuZaradit`, audit) – odešlou se
  **stejná Data**. Kódy 3 a 6 se stejnými Daty neprojdou (D1): náprava s opravenými Daty je [Q 7] / R17
  a v této verzi není → zapsat, nestornovat (storno odmítnutou tržbu nenapraví, `36` kap. 4.1), řešit s autorem.
- Hromadně (`znovuZaraditVse`) jen při více odmítnutých; uvolnění blokace: Stav EET → karta blokace →
  `uvolnitBlokaci`.

### 4.3 Kód 4, `PODPIS_NEOVEREN`, blokace certifikátu

- **Kód 4** (certifikát/podpis odmítnut FS): tržba čeká, blokace `CERTIFIKAT_ODMITNUT` do nového certifikátu nebo
  zásahu (R17). Ověřit, že `.p12` je produkční a platný (portál), případně vydat nový.
- **`PODPIS_NEOVEREN`** (odpověď FS bez ověřeného podpisu): tržba čeká, backoff, bez blokace (`37` kap. 8.3).
  Diagnóza z `pokus.text` (důvod + vydavatel/otisk); nestačí-li, jednorázově `ZachyceniOdpovediFsIT` proti produkci
  z Macu (`37` kap. 13 bod 5). Pravděpodobné příčiny: jiná mezilehlá CA než přibalená kotva (`37` kap. 6.1, 6.6),
  OID politiky. Oprava = nový release s kotvou; tržba se pak doposílá (stejná Data).
- `ODPOVED_PROSTREDI` (odpověď s příznakem `test`) = chybné prostředí → stop, nic dalšího neprodávat.

### 4.4 Test spojení neprojde (krok 7)

Síť: zkusit Wi-Fi i data; `Zavreno` = B-2 v buildu vypnutá (špatný build); varování 1/6 = údaje. Dokud test spojení
neprojde, neprodávat.

### 4.5 Stop podmínky (test ukončit, nic dalšího neprodávat)

Pojistka prostředí blokuje; vydavatel certifikátu není produkční; `ODPOVED_PROSTREDI`; tržba v neočekávaném
prostředí; jakákoli chyba DB (`ZdraviDb ≠ OK`). Telefon nechat bez odinstalace (evidence je v DB), zapsat stav.

---

## 5. Po testu

- **Tržby zůstávají v evidenci** (prodej +1 Kč a storno −1 Kč) – u FS i v DB pokladny; nemazat aplikaci ani data
  (`allowBackup=false`: odinstalace = ztráta lokální evidence, `16` D1). Produkční instalace na Motorole zůstává
  jako pokladna s řadou Z – další ostrý provoz na tomto telefonu pokračuje v téže řadě.
- **Uzávěrka:** provést uzávěrku (počet prodejů 1, storen 1, součet 0 Kč, EET potvrzeno 2) a **roční export**
  podle `35` až na konci roku; průběžný export CSV pro účetnictví autora.
- Certifikát: `.p12` uložit mimo telefon (podle `02` kap. 2.6); na telefonu jen klíč v AndroidKeyStore.
- Zapsat výsledek do `09` (anonymizovaně) a odškrtnout v `12` (řídicí session).
- Případné nálezy → issue / úkol do `12`.

---

## 6. Protokol (šablona)

Zapisuje se: čas kroků, verze a SHA-256 APK, Z, `id_pokl`, čísla dokladů, **POK jen zkráceně** (prvních 8 znaků),
`transactionId` obou pokusů, přibližná doba do zobrazení POK (stopky), případná varování FS. Nezapisovat heslo
`.p12`, celé POK ani EIČ do veřejného repa (protokol mimo repo, nebo do `09` jen anonymizovaně).

| Pole | Hodnota |
|---|---|
| Datum, čas začátku | |
| Verze, SHA-256 APK, commit tagu | |
| Telefon, Android, síť | |
| Z, `id_pokl`, EJ (jen zda varování 6) | |
| Test spojení: výsledek, kód, varování | |
| Prodej: číslo, čas, POK (8 znaků), `transactionId`, odezva | |
| Storno: číslo, čas, POK (8 znaků), `transactionId`, odezva | |
| Uzávěrka | |
| Odchylky a nálezy | |

---

## 7. Otázky (rozhodnuto 17. 12. 2026)

**Rozhodnutí autora 17. 12. 2026:**
- **O1 A:** PR otevření B-2 se merguje do `main` s výslovnou výjimkou z `37` kap. 13 (bod 4 a Android test z bodu 1;
  zapsáno v `37` kap. 13); první build s B-2 **jen interní sideload** na Motorolu (varianta A kap. 3.2).
- **O3–O11 podle doporučení:** O3 sideload; O4 existující produkční instalaci s evidencí neodinstalovat, test v ní;
  O5 kontrola v portálu DIS+, je-li dostupná – pak krok 15 povinný; O6 OID zapsat do `02` po prvním importu; O7 1 Kč;
  O8 nepřímý důkaz (`POTVRZENA` ⇒ `podpis_overen = 1`) stačí; O9 test se stornem (U4 v `main`); O10 kontroly
  `build-release.sh` ověří autor; O11 tag `v0.1.0` pushnout až po úspěšném testu.

Původní znění otázek s doporučeními:

1. **O1 – Pořadí vůči fázi 5:** první ostrý test = první build s přepnutou B-2. Má to být (a) **interní release jen
   pro Motorolu (sideload), bez obchodu** (doporučeno), nebo (b) přímo první veřejný release? Při (a) zůstává pravidlo
   „každý release před fází 5 má B-2 `false`“ (`12`) – testovací build ho výslovně porušuje, potřebuje výjimku autora.
   **Doplněno 17. 12. 2026:** PR otevření B-2 je připravený pro `main` (varianta A kap. 3.2). Oponent upozorňuje, že
   `37` kap. 13 bod 4 (R-8, iPhone, release checklist s kontrolou kotev) a bod 1 (Android test na Motorole) splněné
   nejsou a po merge je každý Android release z `main` ostrý. Doporučeno: **merge PR do `main` s výslovnou výjimkou
   autora z bodu 4** (brána releasu `12` a postup `21` zůstávají samostatně; zapsat do `37` kap. 13 a `12`), první
   build jen interní sideload (a); alternativa: PR nemergovat a build z větve (varianta B kap. 3.2).
2. **O2 – Datum: ROZHODNUTO autorem 17. 12. 2026 – ostrý test (1 Kč + storno do PRODUKCE) už v prosinci 2026.**
   Vědomé rozhodnutí s rizikem: badatel oficiální potvrzení nenašel. FS uvádí „přechodný režim od 01.11.2026“
   a minimální datum přijetí tržby 01.01.2027; starší tržba dostane **varování 5**, status takové zprávy (zda je
   evidencí) FS nevysvětluje. Postup: před ostrou zprávou vždy nejdřív **ověřovací zpráva** (`overeni=true`, krok 7);
   u prodeje i storna z prosince se **čeká varování 5** – nebrání přijetí (POK se uloží, `17` kap. 5), zapsat ho do
   protokolu, nejde o chybu. Riziko: nejasný status prosincových tržeb u FS; obě tržby (+1 Kč a −1 Kč) zůstávají
   v evidenci pokladny.
3. **O3 – Distribuce:** sideload podepsaného APK vs. interní test Google Play. Doporučeno sideload (bez obchodu, rychlé;
   Play až pro veřejný release).
4. **O4 – Existující produkční instalace:** je na Motorole už produkční instalace (např. z testu onboardingu K1)?
   Pokud obsahuje evidenci, neodinstalovat a test provést v ní.
5. **O5 – Kontrola u FS:** ukazuje Obslužný portál EET v DIS+ přijaté zprávy poplatníka? Pokud ano, přidat krok 15
   jako povinný.
6. **O6 – OID produkčního certifikátu** (`02` kap. 2.2, O8): neověřené; při importu varování a potvrzení. Zapsat skutečné
   OID do `02` po prvním importu.
7. **O7 – Částka:** 1 Kč hotově, nebo raději realistická částka (např. 10 Kč) kvůli kontrole zaokrouhlení? Doporučeno
   1 Kč (celé Kč, bez zaokrouhlení).
8. **O8 – Kontrola ověřeného podpisu v UI:** dnes jen nepřímo (`POTVRZENA` v PRODUKCI ⇒ `podpis_overen = 1`, trigger
   `trzba_potvrzeni_podpis`). Diagnostika je jen v `debug` a release DB přes `adb` číst nejde (`allowBackup=false`,
   není debuggable). Doporučeno: nepřímý důkaz stačí; přímý údaj v detailu pokusu jen pokud ho autor chce i pro provoz.
9. **O9 – Storno v UI:** test počítá se stornem z Detailu (U4). Pokud U4 v době testu nebude hotové, test omezit na
   prodej (storno později) – prodej 1 Kč bez storna zůstane v evidenci jako skutečná tržba. **Doplněno 17. 12. 2026:**
   U4 je v `main` (#106, vratka #109/#110) – doporučeno test se stornem podle kap. 2; otázka zůstává jen pro případ
   chyby storna v PRODUKCI.
10. **O10 – Kontroly skriptu `build-release.sh`:** kap. 3 vychází jen z popisu v `21` (agent skript nečte). Autor ověří,
    zda skript kontroluje jen „HEAD = tag“ (varianta B kap. 3.2 projde) a zda má volat `check-apk-prostredi.sh` sám
    (`12` fáze 2 bod (c), `21` kap. 8 bod 7).
11. **O11 – Push tagu `v0.1.0`:** tag prvního interního buildu pushnout (pak je to „release 0.1.0“ bez obchodu), nebo
    nechat lokálně a první veřejný release označit až vyšší verzí? Doporučeno pushnout až po úspěšném testu.

**Přijatá zbytková rizika:** O2 (prosincová tržba, výše); **Q-B2-1 A (autor 17. 12. 2026):** zpětné datování
`dat_prij` v podepsané odpovědi FS je zbytkové riziko (`37`).

---

## 8. Výsledek testu (19. 12. 2026)

Anonymizovaně; EIČ, číslo evidenční jednotky ani POK se do repa nezapisují. Průběh v aplikaci hlásil autor z telefonu.

| Pole | Hodnota |
|---|---|
| Build | `v0.1.0`, commit `f3bd256f`, sideload; nové založení pokladny (produkční instalace na telefonu nebyla) |
| SHA-256 APK | `71f721c777b567a2e9c4b97290068070c9c64d8c6038b940d71be0fdc9944f30` (soubor na Macu i v telefonu shodný) |
| Telefon | Motorola moto g06 power, automatický čas |
| Import certifikátu | bez varování, tedy i bez neznámého OID (O6: prefix `…10.1.102.` sedí, přesné x.y nezapsané) |
| Test spojení | „Spojení navázáno“, bez varování |
| Prodej 1 Kč Hotově | „Potvrzeno FS“, POK, 1 pokus |
| Storno 1 Kč | „Potvrzeno FS“, vlastní POK, na první zaslání; v Historii oba doklady |
| Ověření podpisu odpovědi FS | nepřímo: potvrzená tržba v PRODUKCI ⇒ `podpis_overen = 1` (O8) |

**Nezapsané nebo otevřené:**
- Varování 5 u prodeje a storna: autor žádné nehlásil, výslovně ověřené to není. Test spojení ho nevrátil.
- `transactionId`, čas odezvy a Z nejsou zapsané.
- **Krok 15 (DIS+):** zobrazení evidence je podle portálu dostupné až od 1. 1. 2027; zkontrolovat potom (`12`).
- Uzávěrka a export (kap. 5): UI zatím není (`40`).

**O10 – obsah `build-release.sh` (přečteno 19. 12. 2026):** kontroluje čistý strom, tag `v$MARKETING_VERSION` na `HEAD`
a monotónnost verze, **ne větev**; `check-apk-prostredi.sh` nevolá (spustit ručně); otisk v `cert-sha256.txt` bere
s dvojtečkami i bez; cestu ke keystore a alias chce z prostředí nebo z `local.properties`.

**Odchylky od postupu:**
- Chyběl `tools/release/cert-sha256.txt` (doplněno #113) – kap. 3 ho jako přípravu neuváděla.
- `MIN_CAS_KODU_S` se neposouval (kap. 3.3 bod 2), zůstal 1. 12. 2026.
- První build selhal na podpisu: v Keychain bylo jiné heslo než ke klíči; pomohlo položku smazat a založit znovu.
- Při buildu běžela řídicí session Claude Code (jen čtecí diagnostika), kap. 3.3 bod 5 tedy nebyl dodržen.
