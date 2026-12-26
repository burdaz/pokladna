# 54 – Návrh: ostrý provoz (PRODUKCE) na iPhonu (PR C)

Stav 25. 12. 2026: **v2.1 schválena autorem 25. 12. 2026** (všechny otázky varianta A, kap. 0.2a; 26. 12. 2026 doplněna rozhodnutí k ručním branám, kap. 0.2a a 8.1) po 2. (posledním) kole posudků (oponent, bezpecak, kontrolor-eet; vypořádání kap. 14). Navazuje na `52` (PR A #166, B #170, D) a `53` (iOS-B, #176, #187, #189). Produkční kód se tímto dokumentem nemění.

**Vazby:** `52` kap. 0.0, 2.4, 2.5, 3.3, 4, 6, 11, 12, 13 · `53` kap. 5, 9, 11 · `27` (P5, kap. 2.3, 2.5, 3, 4.3) · `24` kap. 2.2, 4, 5, 13 · `25` kap. 6.1, 6.2 · `43` kap. 2.3, 2.4 · `32` kap. 3.7 · `19` kap. 0b, `20`, `37` kap. 13 (B-2) · `16` R7, R15, R17, R22, kap. 6.6.1 · `17` kap. 6 · `26` · `04` kap. 3.5, 7.1 · `45` kap. 3.8 · `39` (první ostrý test) · `21` (vydání) · `09` · `12` fáze „iOS release“.

**Cesty:** jako `52`: `CC/` = `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/`, `CI/` = `core/src/iosMain/…/core/`, `EI/` = `eet/src/iosMain/kotlin/cz/ok3nko/eet/`, `SC/` = `shared/src/commonMain/kotlin/cz/ok3nko/pokladna/`, `SI/` = `shared/src/iosMain/kotlin/cz/ok3nko/pokladna/`, `A/` = `iosApp/`, `T/` = `tools/`.
**Značení:** **[neověřeno]** ověřit při realizaci (fakta F1–F12, kap. 12) · **[D]** drobnost · **[ODCHYLKA]** odchylka od schváleného dokumentu · **[MERGE]** podmínka merge · **[PT]** jen přechodné období s Personal Team · **[ADP]** s placeným týmem · **[v2]** změna proti v1 · **[v2.1]** změna proti v2.

## 0.0 Změna vstupu 25. 12. 2026

- Rozhodnutí `52` Q12 B (PRODUKCE už s Personal Team) a upravené Q13 (při `get-task-allow` neblokovat, jen pruh) vznikla 23. 12. za předpokladu, že autor nemá Apple Developer Program. **25. 12. večer má autor aktivní ADP (Individual).** Q12/Q13 se proto **znovu předkládají** jako Q1: nepřehodnocují se svévolně, změnil se jejich předpoklad. Kdyby autor zůstal u `52` Q12 B, platí kap. 4.4 a 5.3.
- `52` Q20 B (kontrakt trezoru na iPhonu) a Q22 A (§ 20 / 48 h se zmírněním) zůstávají a tento návrh je rozpracovává (kap. 3, 6).
- **Stav ADP [v2]:** explicitní App ID `cz.ok3nko.pokladna` je zaregistrované (bez capabilities) a v App Store Connect je aplikace „Stánková pokladna“ (iOS, čeština). Chybí placený tým v Xcode (`TEAM_ID` prázdný), App ID `….debug`, build, TestFlight, štítek soukromí a metadata. Kroky do prvního buildu: kap. 5.5.
- **Přechodné období [PT]** = do první instalace z TestFlightu: na iPhonu jen PLAYGROUND (Debug z Xcode), Release z Xcode jen „Evidence neběží“, `PRODUKCE_POVOLENA_IOS = false`.

## 0. Shrnutí

1. **Doporučeno (Q1 A): PRODUKCE na iPhonu jen z instalace z TestFlightu nebo z App Storu.** Pojistka zablokuje release binárku s produkčním ID na simulátoru, na Macu a v každé instalaci, která má `embedded.mobileprovision` (tedy z Xcode, ať s Personal Team, nebo s placeným týmem). Odpadá 7denní profil v ostrém provozu, ostrý provoz ve vývojovém buildu a hlavně přechod ostrých dat mezi týmy (kap. 5). [v2]
2. **Pojistka bez parseru [v2]:** rozhoduje jen existence souboru `embedded.mobileprovision` (chybí = povoleno, allowlist), simulátor (rozlišený při kompilaci) a `isiOSAppOnMac`. Nové kódy P9–P12 (P7, P8 už jsou obsazené). Čtení profilu (CMS, datum konce) se odkládá; doplní se, jen kdyby build z TestFlightu profil obsahoval (F1), nebo při Q1 B/C (kap. 4.4).
3. **Kontrakt trezoru na iPhonu:** testovací binárka K/N `core` a `eet` (`iosArm64`) v minimální aplikaci `cz.ok3nko.pokladna.kontrakt`, instalace a spuštění přes `devicectl`, výsledek z výpisu testů (Q2 A, záloha XCTest). Stráž: přesný allowlist entitlements, výčet položek Keychainu za běhu, úklid jen s výslovnou skupinou (kap. 3). [v2]
4. **Kontrakt ověřuje** smlouvu `ZarizeniTrezorKontrakt` (`24` kap. 2.2) nad skutečným Keychainem iPhonu, atributy položek, vazbu klíče na instalaci a přežití ukončení procesu **i restartu telefonu** (dva běhy, restart povinný). Chování za zamčené obrazovky zůstává ruční (`52` kap. 12 kroky 7, 9). [v2]
5. **Přechod na placený tým** změní prefix App ID a tím přístupovou skupinu Keychainu: klíč, metadata certifikátu i trezor řady jsou pro novou instalaci nedostupné a aktualizaci přes jiný tým iOS nejspíš odmítne (F4). Doporučeno (Q8 A): **se souhlasem autora smazat obě aplikace Personal Team z jeho osobního iPhonu** ještě před ostrými daty (PG data nemají právní hodnotu). Postup a návod: kap. 5.
6. **App ID** nepotřebuje žádnou capability; Background Modes jsou jen klíč v Info.plist (kap. 5.1). V App Store Connect vypnout dostupnost na Macu a ve visionOS. Štítek soukromí „Data Not Collected“ (Q14 A) v souladu s `PRIVACY.md`. [v2]
7. **Q22:** vrstvy z `52` kap. 4 jsou v `main`. PR C přidá kartu s potvrzením v onboardingu PRODUKCE (jen UI, nic se neukládá), odstavec do README a `PRIVACY.md`, bod `26` D12 a nejasnost do `04` kap. 7.1, se zněním § 20 („bezodkladně po pominutí příčiny, nejpozději do 48 hodin od uskutečnění tržby, i potom odeslat“). [v2]
8. **Návrat ke stavu ze zálohy iPhonu (Q4 A) [v2]:** na iOS je v PRODUKCI **každá volba Z neúplná** (první konfigurace, nová DB, obnova, klon, změna v nastavení): Z se nenavrhne, obsluha zadá poslední číslo účtenky (např. VS poslední QR platby z výpisu banky) nebo dříve použitá Z, nebo výslovně potvrdí. Jedno pravidlo pokryje starý i prázdný trezor ze zálohy. Odchylka od Androidu (`43` kap. 2.4) zapsaná. Cena: jedno potvrzení i při první instalaci.
9. **Ruční brány** B-iOS-1 až B-iOS-13 (kap. 8.1), všechny blokující jsou **[MERGE C4]**. Ochrana a vyloučení produkční DB ze zálohy se ověří na buildu z TestFlightu **z větve C4 před merge** (Q16 A), a to jen krokem Odpovědnost: bez certifikátu, bez volby Z a bez ostré tržby. Oznámení se v PRODUKCI ověřují jen jako naplánované požadavky, doručení v Debug PG. [v2, v2.1]
10. **Produkční odpověď FS na iPhonu (Q15 A) [v2]:** podepsaná produkční odpověď se dá získat jen ze skutečné tržby (ověřovací zprávu FS nepodepisuje). Brána je ověření podpisu PG odpovědí na iPhonu (stejné `overRsa`) a první ostrá tržba na iPhonu s postupem při `PODPIS_NEOVEREN` (kap. 8.3).
11. **Zapnutí v kódu (Q5 A):** `PRODUKCE_POVOLENA_IOS` zůstává konstanta v binárce, mění ji jen PR C4; CI hlídá jediné místo definice. Uživatel ji neobejde.
12. **Ruční postup** (`/tmp/pokladna/ios-overeni/postup.md`, zatím jen zadání): kap. 9 určuje odkazy na brány, build a tvar výsledku pro novou kapitolu `09`.
13. **PR:** C0 kontrakt (nástroj) ∥ C1 pojistka ∥ C2 volba Z → C3 TestFlight (podpis, `PrivacyInfo`, kontrola entitlements `.ipa`) → C4 zapnutí PRODUKCE, texty, dokumenty (TestFlight build z větve, brány, merge) → první ostrý test na iPhonu vedle Motoroly.

### 0.1 Personal Team × ADP

| Oblast | Personal Team [PT] | Placený tým, Xcode | Placený tým, TestFlight [ADP] |
|---|---|---|---|
| platnost instalace | profil 7 dní | profil 1 rok (F9) | build 90 dní od nahrání; bez předplatného ADP přestane fungovat |
| `get-task-allow` | ano, i v Release | ano | ne (F1) |
| `embedded.mobileprovision` | ano | ano | chybí (F1) |
| PRODUKCE (Q1 A) | ne (P11) | ne (P11) | **ano** |
| PRODUKCE (Q1 B, `52` Q12 B) | ano + pruh | ano + pruh | ano |
| debugger z Macu | ano | ano | ne |
| počet aplikací | nejvýš 3 | bez omezení | bez omezení |
| obnova instalace | Mac + Xcode | Mac + Xcode | aplikace TestFlight |
| přístupová skupina Keychainu | osobní Team ID | Team ID placeného týmu | totéž jako vlevo |

### 0.2 Otázky k rozhodnutí [v2]

**[D]** (hromadně): **Q3, Q6, Q9, Q12, Q13**. Samostatně: **Q1, Q2, Q4, Q5, Q8, Q11, Q14, Q15, Q16**. Nejdůležitější: Q1, Q4, Q8, Q15. **Q7 a Q10 zrušeny** (Q7 sloučena do Q6; `ITSAppUsesNonExemptEncryption = false` už v `A/iosApp/Info.plist` je, stačí potvrzení v kap. 5.5).

| # | Otázka jednou větou | Varianty (doporučená první) | [D] |
|---|---|---|---|
| Q1 | Z jaké instalace povolit PRODUKCI na iPhonu, když je ADP k dispozici? | **A jen TestFlight / App Store, instalace z Xcode blokuje pojistka** · B Personal Team s pruhem (`52` Q12 B) · C vývojový profil placeného týmu s pruhem | |
| Q2 | Jak spustit kontrakt trezoru na skutečném iPhonu? | **A testovací binárka K/N v obalu `.app` + `devicectl`** · B XCTest v pomocném projektu + `xcodebuild test` · C jen ruční kroky | |
| Q3 | Jak zajistit, že kontrakt nesáhne na produkční položky Keychainu? | **A přesný allowlist entitlements, výčet položek za běhu, úklid jen s výslovnou skupinou** · B navíc testovací prefix služby v produkčním adaptéru | D |
| Q4 | Jak zabránit duplicitnímu `porad_cis` po obnově iPhonu ze zálohy? | **A na iOS v PRODUKCI každá volba Z neúplná** · B neúplná jen po cizí nebo chybějící značce · C jen povinná otázka „Používali jste aplikaci dříve?“ | |
| Q5 | Jak se PRODUKCE na iPhonu zapne v kódu? | **A konstanta v binárce, mění ji jen PR C4 po branách** · B navíc CI kontrola checklistu v `docs` · C přepínač za běhu | |
| Q6 | Jak varovat před koncem platnosti buildu z TestFlightu (90 dní)? | **A čas sestavení v Info.plist, pruh 7 dní předem a oznámení 48/24/2 h** · B jen návod „nový build do 80 dní“ | D |
| Q8 | Jak přejít z Personal Team na placený tým na osobním iPhonu autora? | **A se souhlasem autora smazat obě aplikace PT ještě před ostrými daty, nainstalovat z placeného týmu, PG znovu** · B Debug nechat na PT · C přejít až s ostrými daty přes zálohu a obnovu | |
| Q9 | Kam zapsat Team ID placeného týmu? | **A `Config.local.xcconfig` mimo git, `#include?` na začátku, jen `TEAM_ID=`** · B do `Config.xcconfig` v repu | D |
| Q11 | Jak upozornit na riziko § 20 / 48 h v onboardingu PRODUKCE na iPhonu? | **A karta + povinné „Rozumím“ (jen UI, nic se neukládá)** · B jen dnešní karta | |
| Q12 | Které ruční brány blokují zapnutí PRODUKCE? | **A vše v kap. 8.1 kromě tisku, pádu a hodin** · B vše | D |
| Q13 | Ukazovat kartu „Aktualizace na pozadí“ a přepínač „Nezhasínat displej“, i když evidence neběží? | **A ne, jen při otevřené evidenci** · B ano, vždy | D |
| Q14 | Co uvést ve štítku soukromí v App Store Connect? | **A „Data Not Collected“** · B „Finanční údaje / Nákupy“ jako sbírané, nepropojené, ne ke sledování | |
| Q15 | Jak ověřit podpis produkční odpovědi FS na iPhonu před ostrým provozem? | **A podpis PG odpovědí na iPhonu + první ostrá tržba jako brána s postupem při `PODPIS_NEOVEREN`** · B nejdřív zachytit podepsanou produkční odpověď jako testovací vektor · C jen syntetické vektory | |
| Q16 | Kdy ověřit ochranu produkční DB, která vznikne až s otevřenou PRODUKCÍ? | **A na buildu z TestFlightu z větve C4 po review, před merge, jen krok Odpovědnost (bez certifikátu, volby Z a tržby), po merge build zneplatnit** · B po merge C4 na buildu z `main` | |

### 0.2a Rozhodnutí autora (25. 12. 2026)

- **Schváleno, všechny doporučené varianty:** Q1 A, Q2 A, Q3 A, Q4 A, Q5 A, Q6 A, Q8 A, Q9 A, Q11 A, Q12 A, Q13 A, Q14 A, Q15 A, Q16 A (Q7 a Q10 zrušeny).
- **Q1 A:** PRODUKCE na iPhonu jen z buildu z TestFlightu nebo App Storu. Nahrazuje `52` Q12 B a upravené Q13 (kap. 0.0, změna vstupu: ADP).
- **Q8 A:** autor souhlasí se smazáním obou aplikací Personal Team (Release i Debug) na svém iPhonu v okamžiku přechodu na placený tým, před ostrými daty. Provede se až po ohlášení autorovi; jinak na iPhonu autora dál platí jen nedestruktivní postupy.
- Pořadí PR podle kap. 10: C0, C1, C2 nezávisle → C3 → ruční brány na buildu z TestFlightu (Q16 A: build z větve C4 před merge) → C4.

**Doplněno 26. 12. 2026 (rozhodnutí autora po ručním ověření iPhonu, `09` kap. 13):**

- **`fullfsync` (`52` Q21 B):** zapnout bez měření, trvanlivost před rychlostí; zpomalení prodeje ověří autor běžným prodejem. Tím je B-iOS-8 splněná v kódu (`fix/ios-fullfsync`, `16` O4). Na iPhonu ji potvrdí první PG prodej s buildem z `main` po merge: DB se otevře bez `NeshodaPragmat` (zpětné čtení je fail-closed) a tržba je `Prijato`. Zapsat do `09` kap. 13.
- **B-iOS-10 → zúžená brána [MERGE C4]** (rozhodnutí autora 26. 12. 2026 po review): DB je vyloučená ze zálohy iPhonu, záloha z aplikace je tedy jediná kopie tržeb při ztrátě nebo výměně telefonu, a kap. 8.3 s ní počítá jako s náhradní cestou. Po sloučení `fix/ios-export-cloud` uložit zálohu z iPhonu (aspoň „Na mém iPhonu“ a iCloud Drive) a obnovit ji na Androidu. Obnova na samotném iPhonu zůstává přijaté riziko.
- **B-iOS-6, B-iOS-7 → přijaté riziko, neblokují.** Nejhorší výsledek je čekající tržba, srozumitelná chyba nebo u B-iOS-6 odložená DB s dosláním z ní (`16` kap. 5.9). Potvrzená data se neztratí. Čekající tržba ale znamená doslání později než „bezodkladně“ (§ 20 ZoET), bez otevření aplikace i po 48 h; odpovědnost a přestupek (§ 24) nese poplatník. Jde o rozšíření zbytkového rizika `52` Q22 A / `26` D12 (doslání v popředí, krátce po odchodu a s dalším prodejem), v C4 promítnout do `26` D12 a `04` kap. 7.1. Upozornění R7 (24 h) a oznámení 2 a 40 h jsou místní oznámení nezávislá na BGTask; B-iOS-7a zůstává [MERGE C4]. Co pokrylo ověření: Keychain po restartu kontrakt C0, návrat do aplikace kroky C1 a C2 ručního postupu, ochranu souborů krok A4 (`09` kap. 13). Chování před prvním odemčením (`NedostupnaDoOdemceni`, ne odložení DB) je ověřené jen na simulátoru. Zapsáno v registru rizik `16` kap. 11 a v kap. 11.
- **B-iOS-3 (proxy s vlastní CA) odloženo** spolu s Android R-8. Zůstává brána: **C4 je blokované do S10 / R-8** (`52` kap. 12 krok 1: S10 povinné před PR C).
- **Vynechané kroky ručního ověření** (duplicitní nebo neblokující): části E, G, H, I, J, K, N, L a z části F vše kromě kroku F7 (Sdílet PDF; neplést s faktem F7 v kap. 12). Převod kódů kroků na `52` kap. 12: `09` kap. 13.

### 0.3 Varianty podrobně

| # | Varianty a dopady |
|---|---|
| **Q1** | **A:** pojistka (kap. 4.3) pustí PRODUKCI jen bez `embedded.mobileprovision`, mimo simulátor a Mac. Personal Team ani Xcode nikdy nedrží ostrá data. Výhody: žádný 7denní profil v ostrém provozu, žádný ostrý provoz ve vývojovém buildu, žádný přechod ostrých dat mezi týmy, obnova instalace bez Macu. **Zbytkové riziko zůstává** [v2]: kdo má Mac s podpisovou identitou autora a odemčený spárovaný iPhone, může nainstalovat vlastní build se stejným ID a týmem, a tím i se stejnou skupinou Keychainu (export klíče, `31` C7). Přijato; opatření v návodu (kap. 4.5). Cena: App ID, `PrivacyInfo`, archivace (C3); build platí 90 dní (Q6). Android ostrý provoz běží, iPhone není pro 1. 1. 2027 podmínkou (`13`: kvalita před rychlostí). · **B:** `52` Q12 B beze změny: riziko 7denního profilu (aplikace se nespustí, § 20), debugger nad produkčními daty, přechod ostrých dat mezi týmy (kap. 5.3); potřebuje parser profilu (kap. 4.4). · **C:** vývojový profil placeného týmu (1 rok, F9): méně vypršení než B, ale `get-task-allow` a debugger zůstávají, obnova instalace jen z Macu. |
| **Q2** | **A:** `linkDebugTestIosArm64` (`core`, `eet`) se zabalí do `.app` s ID `cz.ok3nko.pokladna.kontrakt` a spustí přes `devicectl … --console` s filtrem `--ktest_filter`. Výsledek se čte z výpisu (`[  PASSED  ]` / `[  FAILED  ]` a počty), ne z návratového kódu [v2]. Nejisté (F7): proces bez `UIApplicationMain` systém neukončí, než doběhne; `--console` předá výstup a argumenty. Pokus nejvýš 2 h, jinak B. · **B:** XCTest v pomocném projektu `T/ios/kontrakt/`, Kotlin framework z nového modulu, kontrakt ve sdíleném adresáři zdrojů, `xcodebuild test -destination 'platform=iOS,id=<UDID>'`. Standardní cesta, výsledek `.xcresult`; cena: přesun kontraktu a zpřístupnění `internal` tříd. · **C:** jen ruční kroky; nesplní `32` kap. 3.7 ani `52` Q20 B. |
| **Q3** [D] | **A [v2]:** (1) skript podepíše jen s entitlements **přesně** `application-identifier = <TEAMID>.cz.ok3nko.pokladna.kontrakt`, `com.apple.developer.team-identifier`, `get-task-allow`; cokoli dalšího (`keychain-access-groups`, `application-groups`, `*`) → exit 2; kontrola `codesign -d --entitlements - --xml` porovná přesné hodnoty, ne podřetězce; (2) test na začátku zapíše pomocnou položku, přečte její `kSecAttrAccessGroup` a výčtem `SecItemCopyMatching` (`kSecClassGenericPassword` i `kSecClassKey`, `kSecMatchLimitAll`, jen atributy) ověří, že žádná viditelná položka nemá cizí skupinu; jinak chyba bez dalších operací; (3) úklid maže jen s výslovnou `kSecAttrAccessGroup` (bez ní nic) a pokrývá služby `cz.ok3nko.pokladna.trezor.*` i `cz.ok3nko.pokladna.eet.*`. · B: navíc prefix služby v `PolozkyKeychainu` (mění produkční API, které ho záměrně nemá). |
| **Q4** | **A [v2]:** na iOS v PRODUKCI přidá `nactiVolbuZ` vždy neúplnost `TrezorMuzeBytStary` (první konfigurace, nová DB, obnova, klon, restart řady, změna v nastavení). Platforma to řídí členem `ZarizeniTrezor.muzeVratitStarsiStav` (iOS `true`, Android `false`). Jedno pravidlo pokryje i prázdný nebo několik let starý trezor ze zálohy, který žádnou cizí značku neukáže. Cena: jedno potvrzení i při první instalaci a při každé volbě Z na iPhonu. **[v2.1] Navíc se na iPhonu u nové DB s nakonfigurovanou pokladnou stávající Z vždy spálí**, protože ponechání Z vyžaduje úplnou volbu (`25` kap. 6.1, podmínka c); Z se tak čerpají rychleji (zásoba 9 za rok). [ODCHYLKA `43` kap. 2.4, `25` kap. 6.1] obnova s dostupným trezorem a ponechání Z jsou na Androidu možné, na iPhonu ne. · B: neúplná jen po cizí nebo chybějící značce (v1); nezachytí zálohu z doby, kdy trezor ještě neexistoval. · C: jen dnešní povinná otázka (`25` kap. 6.2); odpověď „Ne“ po obnově iPhonu nic nezachytí. |
| **Q5** | **A:** `private const val PRODUKCE_POVOLENA_IOS` v `SI/di/PlatformaPozadi.ios.kt`. Změní ji jen PR C4 s tabulkou bran a odkazy na `09`; posoudí bezpecak a kontrolor-eet. CI: definice jen v tomto souboru, literál. · B: CI by četlo checklist v dokumentu (křehké, nic nepřidá k review). · C: přepínač za běhu nebo vzdálený příznak (odporuje `13` a jde obejít). |
| **Q6** [D] | **A [v2]:** fáze sestavení (jen Release) zapíše do Info.plist `PokladnaSestavenoS` (epoch s); konec = sestaveno + 90 dní (konzervativně). Jen u instalace z TestFlightu (F10): pruh od 7 dní před koncem, oznámení 48, 24 a 2 h před koncem s pevným termínem (doručí se i bez běžící aplikace); v PRODUKCI s čekajícími tržbami text připomene doslání. Pruh „platí do“ pro Debug se odkládá (potřeboval by parser profilu). · B: bez varování, v návodu „nahrát nový build nejpozději za 80 dní“. |
| **Q8** | **A [v2]:** smazání aplikací na **osobním iPhonu autora** je destruktivní krok proti `52` kap. 12 („aplikaci nemazat“) a proti zásadě ověřovat jen nedestruktivně, proto jen s jeho výslovným souhlasem. Ztratí se PG tržby, PG fronta a log (bez právní hodnoty, Z = 0, do PRODUKCE se nikdy neodešlou, R22); Release DB nemá. Ověření (kap. 9) pak běží na týmu, ve kterém poběží PRODUKCE. · B: Debug na PT, Release na placeném týmu: výsledky Debug neplatí pro skupinu Keychainu PRODUKCE a 7denní profil Debug zůstává. · C: jen při Q1 B (kap. 5.3). |
| **Q9** [D] | **A [v2]:** `#include? "Config.local.xcconfig"` **na začátku** `Config.xcconfig` (pozdější řádky repa mají přednost, lokální soubor tak nepřepíše ID ani verzi), řádek `TEAM_ID=` z `Config.xcconfig` odstranit (nedefinovaný = Personal Team pro forky); `Config.local.xcconfig` v `.gitignore`; kontrola jako allowlist řádků: jen `^TEAM_ID *= *[A-Z0-9]{10}$`, komentáře a prázdné řádky, žádné `#include` ani `[config=…]`; volá ji `check-bundle-id.sh` i skript archivace [v2.1]. · B: TEAM_ID do repa (fork by podepisoval cizím týmem). |
| **Q11** | **A [v2]:** v kroku Odpovědnost onboardingu PRODUKCE na iPhonu karta (kap. 6.2) a zaškrtnutí „Rozumím“ bez výchozí hodnoty; bez něj nejde pokračovat. **Nic se nezapisuje** do DB (detail událostí konfigurace čtou triggery a validátor obnovy, nemění se); test ViewModelu. · B: jen dnešní karta. |
| **Q12** [D] | **A:** blokuje vše v kap. 8.1 kromě tisku (ověřen 25. 12., #189), pádu a hodin (příznak spánku zůstává `false`, `52` Q15 C). · B: vše. |
| **Q13** [D] | **A:** karta i přepínač jen při otevřené PLNY DB; při blokaci pojistkou nebo „Evidence neběží“ se neukazují. · B: vždy. |
| **Q14** | **A:** Apple za „sběr“ považuje přenos dat ze zařízení, ke kterým má vývojář nebo jeho partneři přístup déle, než je nutné k obsloužení požadavku (F12). Aplikace autorovi nic neposílá (`PRIVACY.md`), tržby jdou jen FS ze zákona jménem uživatele, tisk, sdílení, export a záloha jen tam, kam je uživatel pošle. Pády, údaje o používání a zpětnou vazbu z TestFlightu předává Apple sám, aplikace nic nepřidává (do `PRIVACY.md`, kap. 6.4). · B: konzervativní deklarace, v rozporu s `PRIVACY.md`. |
| **Q15** | **A [v2]:** ověřovací zprávu (`overeni=true`) FS nepodepisuje (`37` kap. 13, `39`), produkční vektor ve zdrojích testů není. iOS liší jen `overRsa` (`EI/crypto/ZamekKlicu.ios.kt`); zbytek ověření (`OvereniOdpovediFs`, řetězec I.CA, shoda prostředí) je `commonMain`, v produkci ověřený na Androidu 19. 12. Brána: na iPhonu v PG každá odpověď `Overen` (log) + `iosSimulatorArm64Test` s vektory lokálně zelené; první ostrá tržba na iPhonu je poslední brána s postupem kap. 8.3. · B: zachytit podepsanou produkční odpověď. Jde jen ze skutečné tržby; mimo aplikaci by obešla číselnou řadu, v aplikaci by potřebovala ukládat surovou odpověď (dnes se neukládá) a odpověď nese údaje autora (do veřejného repa jen mimo git). · C: jen syntetické vektory (dnešní stav). |
| **Q16** | **A [v2.1]:** build z větve C4 až po review (oponent, bezpecak, kontrolor-eet), jen pro interní testování (autor). Na něm **jen krok Odpovědnost** onboardingu PRODUKCE: DB vznikne bez certifikátu a bez volby Z, takže jde ověřit ochranu a vyloučení ze zálohy (B-iOS-5). **Žádná volba Z, import certifikátu ani ostrá tržba** na buildu z větve. Archiv jen z čistého worktree na pushnutém commitu (`git status` čistý, `HEAD` = `origin/<větev>`; skript archivace to ověří), SHA do poznámky buildu a do `09`. Po merge se build z větve v App Store Connect zneplatní (Expire Build) a první ostrý test běží na novém buildu z `main`. Každý build z větve spotřebuje PATCH, tedy i číslo verze Androidu. [ODCHYLKA `21`] Android vyžaduje build z `origin/main`; výjimka jen pro tento ověřovací build. · B: merge C4 dřív, než se ochrana produkční DB ověří; `main` by obsahoval neověřenou PRODUKCI na iPhonu. |

## 1. Výchozí stav (main 25. 12. 2026)

| Oblast | V kódu | Pro PR C chybí |
|---|---|---|
| Zapnutí PRODUKCE | `SI/di/PlatformaPozadi.ios.kt:45` `PRODUKCE_POVOLENA_IOS = false`; `RelaceDb.kt:232`; plánovač jen povolená prostředí (`:59-62`); test `PlatformaPozadiIosTest` | brány, C4 |
| Pojistka | `SI/prostredi/VstupyPojistky.ios.kt:14-25` (typ binárky, ID, druh procesu); `DuvodBlokace` P1–P8 v `SC/prostredi/OvereneProstredi.kt:31-42` (P7 zkouška v ladicí binárce, P8 jiný proces) | vstup instalace, P9–P12 |
| Trezor | `IosZarizeniTrezor`, `PolozkyKeychainu` (služba `cz.ok3nko.pokladna.trezor.<P>`, `EI/crypto/PolozkyKeychainu.ios.kt:191`); kontrakt na simulátoru `core/src/iosTest/…/IosTrezorKontraktTest.kt`, úklid `TrezorKeychainTestPomoc` bez výslovné skupiny | kontrakt na iPhonu |
| Klíč a metadata certifikátu | služba `cz.ok3nko.pokladna.eet.<P>` (`EI/crypto/KlicoveUloziste.ios.kt:57-63`); import `SecPKCS12Import` produkčního `.p12` na iPhonu neověřený | první ostrý test |
| B-2 | `OVERENI_PODPISU_ODPOVEDI = true` v `eet/commonMain` (`EetTransport.kt:47`), tedy i iOS; vektory odpovědí jen PG a syntetické | Q15 |
| Oznámení | `SI/oznameni/Oznameni.ios.kt:30-32` jen při `produkcePovolena` | zapne C4 |
| Projekt | `A/Configuration/Config.xcconfig:1-2` prázdný `TEAM_ID`; `ITSAppUsesNonExemptEncryption = false` (`A/iosApp/Info.plist:29-30`); žádné `.entitlements`, žádný `PrivacyInfo.xcprivacy` | C3 |
| Odebrání certifikátu v aplikaci | neexistuje | jen texty (kap. 6.4) |
| Ruční postup | `/tmp/pokladna/ios-overeni/postup.md` zatím neexistuje | rozhraní kap. 9 |

## 2. Podpis a distribuce

### 2.1 Přechodné období [PT]

- Na iPhonu jen Debug (`cz.ok3nko.pokladna.debug`, PG); Release z Xcode ukazuje „Evidence neběží“.
- Ruční ověření (kap. 9) **přednostně až po přechodu na placený tým** (Q8 A). Výsledky z Personal Team, pokud už vzniknou, platí jen pro brány nezávislé na týmu (kap. 9 bod 2). [v2]
- Kontrakt (C0) může běžet s Personal Team (třetí aplikace z limitu 3) i s placeným týmem; brána platí jen s placeným.

### 2.2 S ADP [ADP]

- Debug z Xcode (vývojový profil placeného týmu) pro PG a ladění.
- Release jen archivem do TestFlightu (C3): `xcodebuild archive` + `-exportArchive` (App Store Connect), automatický podpis; **nahrání přednostně přes Xcode Organizer bez klíče API**. Pokud by byl klíč `.p8` potřeba: jen v `~/.pokladna-signing/`, s nejmenší rolí, po použití zneplatnit, nikdy do gitu ani ke čtení agenty. [v2]
- `*.xcarchive/`, `*.ipa`, `*.dSYM/` do `.gitignore`, nepřikládat k vydání na GitHubu ani k issues (obsahují cesty z Macu; volitelně `-fdebug-prefix-map`). [v2]
- **Na produkční iPhone z Xcode nikdy nic s ID `cz.ok3nko.pokladna`**: přepíše build z TestFlightu (data zůstanou) a pojistka pak PRODUKCI zablokuje (P11), takže tržby přestanou odcházet. Náprava: znovu nainstalovat z TestFlightu.

## 3. Kontrakt trezoru na iPhonu (`52` Q20 B, Q2, Q3)

### 3.1 Co ověřuje [v2]

| Oblast | Test | Zdroj |
|---|---|---|
| smlouva `ZarizeniTrezor` | celý `ZarizeniTrezorKontrakt` přes `IosTrezorKontraktTest` (žádná výjimka, `stavyRady` ≤ 27, nikdy nesnížit, vyklízení podle roku, `casFs` v rozsahu, odložení vadného stavu zachová obsah, oddělení PG/PROD, `produkcni`, přechodné kódy `{−25308}`) | `24` kap. 2.2, `25` kap. 2.2 |
| Keychain zařízení | `IosTrezorKeychainOkrajeTest`, `IosZarizeniTrezorOkrajeTest`; adaptér v `eet/iosTest` (atributy `AfterFirstUnlockThisDeviceOnly`, `synchronizable = false`, bez skupiny, 1000 kolizí); porovnání **přesných hodnot** atributů | `52` kap. 2.6 |
| vazba klíče na instalaci | `existujeAlias(alias, instalace)`: klíč jiné instalace → `false` (testy klíče bez souboru `.p12`) | `24` kap. 13 |
| přežití | **dva běhy, restart telefonu mezi nimi povinný**: běh 1 zapíše značku, stav řady a čas FS; běh 2 (po restartu a odemčení) přečte totéž bajt po bajtu a uklidí | `24` kap. 13 |
| zamčená obrazovka, před prvním odemčením | **ne v kontraktu** (`devicectl` potřebuje odemčený telefon); zůstává `52` kap. 12 kroky 7 a 9 | – |

Testovací třídy `KontraktZarizeniBeh1Test` / `Beh2Test` v `core/iosTest` běží jen při `bundleIdentifier == "cz.ok3nko.pokladna.kontrakt"` (přesná shoda), jinak se přeskočí s výpisem. **Do binárky kontraktu nesmí** testy s testovacím `.p12` (`*TestovacimP12*`), `ProdukcniCertifikatIT` ani žádný `.p12`, heslo nebo proměnná `EET_*`; skript to před podpisem ověří výpisem obsahu `.app` a symbolů. [v2]

### 3.2 Spuštění (Q2 A)

```text
T/ios/kontrakt-zarizeni.sh <UDID> beh1|beh2|uklid   # jen řídicí session na Macu, ne CI; uklid = po přerušeném běhu
 1  tools/claude/gradle.sh :core:linkDebugTestIosArm64 :eet:linkDebugTestIosArm64
 2  jednou: T/ios/kontrakt/KontraktHost.xcodeproj (prázdná aplikace, ID cz.ok3nko.pokladna.kontrakt,
    TEAM_ID z Config.local.xcconfig) → xcodebuild -allowProvisioningUpdates → profil a identita
 3  složit .app (CFBundleExecutable = test.kexe), embedded.mobileprovision z kroku 2
 4  stráž: obsah .app bez .p12 a hesel; entitlements přesně podle Q3 A; jinak exit 2
 5  devicectl device install app
 6  devicectl device process launch --console … -- --ktest_filter=<třídy>
    → výpis do build/ios-kontrakt/<čas>.log; výsledek = počty PASSED/FAILED z výpisu
 7  beh1 → autor restartuje a odemkne telefon → beh2 (úklid s výslovnou skupinou) → devicectl device uninstall app
```

- Do konverzace jen souhrn (počty, selhané třídy); plný log v `build/` (už v `.gitignore`).
- Realizace C0: každá testovací třída se spouští jako samostatný proces (kratší běh kvůli F7), nejdřív `eet`, potom `core`, které zůstane nainstalované pro `beh2`. Soubory `*TestovacimP12*` se pro `iosArm64` nepřekládají (`eet/build.gradle.kts`). Skript jde celý vyzkoušet bez iPhonu: `--simulator <UDID>` a `--samotest` (`11`).
- Nejisté (F7): proces bez `UIApplicationMain` doběhne dřív, než ho systém ukončí; ověří první spuštění. Limit 3 aplikací jen [PT].

### 3.3 Když kontrakt selže

| Příčina | Poznání | Postup |
|---|---|---|
| nástroj (podpis, instalace, −34018) | test se nespustí nebo hlásí entitlements | opravit C0; PRODUKCE stojí |
| zamčený telefon | −25308 | opakovat odemčený |
| chyba trezoru | konkrétní test selže | **B-iOS-1 neprošla**; `fix/ios-trezor-…` (koder opus, kontrolor-eet, bezpecak), pokud jde, s testem i na simulátoru; pak celý kontrakt znovu |
| rozdíl jen na zařízení | simulátor projde, iPhone ne | totéž + zápis do `52` kap. 13 |

## 4. Pojistka instalace (Q1)

### 4.1 Vstup [v2]

```kotlin
// SC/prostredi/OvereneProstredi.kt – nový vstup bez výchozí hodnoty (každá platforma ho předá výslovně)
enum class InstalaceIos { OBCHOD /* profil chybí */, VYVOJOVA /* profil existuje */, SIMULATOR, MAC, NEZJISTENO, NEPOUZIVA_SE /* Android */ }
internal class VstupyPojistky(…, val instalace: InstalaceIos)
// SI/prostredi/InstalaceIos.kt:
//   simulátor: expect/actual při kompilaci (iosSimulatorArm64Main = true, iosArm64Main = false), ne proměnná prostředí
//   Mac: NSProcessInfo.processInfo.isiOSAppOnMac
//   profil: NSBundle.mainBundle.pathForResource("embedded", "mobileprovision") → existuje (lstat, i odkaz) / neexistuje
//   chyba nebo nil cesta balíku → NEZJISTENO
```

Soubor se nečte ani neparsuje. Do logu jen hodnota `InstalaceIos`.

- **Pořadí vyhodnocení v adaptéru [v2.1]:** `SIMULATOR` → `MAC` → profil (`VYVOJOVA` / `OBCHOD`) → jinak `NEZJISTENO`. Aplikace pro iPhone na Macu profil nemá, proto se Mac musí poznat dřív, než by chybějící profil dal `OBCHOD`.
- **`NEPOUZIVA_SE` jen pro Android [v2.1]:** hodnota pustí release dál beze změny (Android), na iOS by byla fail-open. Ponechává se výčet (ne `InstalaceIos?`: `null` by byl stejně fail-open a hůř se hledá grepem). Pojistka: CI (`kontrola-prostredi.sh`) dovolí `NEPOUZIVA_SE` jen v `androidMain` a v testech; test na simulátoru `vstupyPojistky().instalace != NEPOUZIVA_SE`.
- **Rozsah C1 [v2.1]:** bez výchozí hodnoty se musí upravit všechna volání `VstupyPojistky(…)` v testech (řádově deset, např. `KoinVerifyTest`, `KoinModulyTest`, `StavStartuAndroidTest`).

### 4.2 Proč bez parseru [v2]

Pro rozhodnutí „vývojová instalace, nebo obchod“ stačí existence souboru: App Store a TestFlight ho nemají (F1), každá instalace z Xcode ho má. Parser CMS a plistu by přidal nedůvěryhodný vstup bez užitku pro blokaci. **Doplní se jen**, kdyby B-iOS-9 ukázala, že build z TestFlightu profil obsahuje (pak rozhoduje `get-task-allow`), nebo při Q1 B/C (datum konce pro pruh).

### 4.3 Pravidla (Q1 A)

Po stávajících P1–P8 (`27` kap. 3, `OvereneProstredi.kt`), jen pro release binárku s ID `cz.ok3nko.pokladna`:

| `InstalaceIos` | Výsledek |
|---|---|
| `OBCHOD` | `Povoleno(PRODUKCE)` |
| `NEPOUZIVA_SE` | `Povoleno(PRODUKCE)`, **jen Android** (na iOS hlídá CI a test, kap. 4.1) [v2.1] |
| `SIMULATOR` | `Zablokovano` **P9 `PRODUKCE_NA_SIMULATORU`** |
| `MAC` | `Zablokovano` **P10 `PRODUKCE_NA_MACU`** |
| `VYVOJOVA` | `Zablokovano` **P11 `VYVOJOVA_INSTALACE`** |
| `NEZJISTENO` | `Zablokovano` **P12 `INSTALACE_NEZJISTENA`** (fail-closed) |

- Debug (PG) beze změny, i na simulátoru a na Macu.
- Blokace = `ChybaProstrediScreen` (`27` kap. 2.5), DB ani Keychain se nedotkne; na obrazovce kód „PROSTŘEDÍ-P11“ a „Sdílet log“.
- Texty: P11 „Tato instalace je vývojová (z Xcode). Ostrá evidence v ní neběží. Nainstalujte Pokladnu znovu z aplikace TestFlight nebo z App Storu, data zůstanou.“ P12 „Nepodařilo se ověřit, odkud je aplikace nainstalovaná. Nainstalujte ji znovu z aplikace TestFlight nebo z App Storu.“ P9/P10 „Ostrá evidence běží jen na iPhonu.“ Stávající bod o běžící lhůtě (`27` kap. 2.5) zůstává, protože blokace může nastat i nad DB s čekajícími tržbami (kap. 2.2).
- **[ODCHYLKA] Texty změněné při realizaci C1 (rozhodnutí autora 25. 12. 2026):** „nainstalujte znovu“ vedle „neodinstalovávejte“ svádělo ke smazání aplikace i s neodeslanými tržbami. Platí:
  - P11 „Tato instalace je vývojová (z Xcode). Ostrá evidence v ní neběží. Nainstalujte Pokladnu z aplikace TestFlight nebo z App Storu přes stávající, tu předtím nemažte. Data zůstanou.“
  - P12 „Nepodařilo se ověřit, odkud je aplikace nainstalovaná. Zavřete ji a znovu otevřete. Když to nepomůže, nahlaste chybu tlačítkem níže a aplikaci nemažte.“
  - P9/P10 „Ostrá evidence běží jen na iPhonu. Otevřete Pokladnu na iPhonu.“
  - bod o datech u P9–P12 „Aplikaci neodinstalovávejte a nemažte její data. Neodeslané tržby jsou uložené jen v ní.“; bod o aktualizaci z obchodu se u nich nezobrazí.
- **Realizace C1:** profil se hledá přes `lstat` nad `bundlePath` (ne `pathForResource`), aby se „soubor chybí“ odlišilo od „nešlo zjistit“; `NEPOUZIVA_SE` smí být i v `OvereneProstredi.kt` (definice a rozhodnutí); tabulku testuje `PojistkaProstrediTest`. Povolené soubory pravidla P9 v `kontrola-prostredi.sh` schválil autor 25. 12. 2026.
- V App Store Connect vypnout dostupnost na Macu s Apple silicon a ve visionOS (kap. 5.5); u Macu je P10 druhá vrstva, u visionOS stačí vypnutí v App Store Connect [v2.1].
- Testy: `OvereneProstrediTest` (JVM, každý řádek, Android `NEPOUZIVA_SE` beze změny); na simulátoru release binárka → P9 (rozlišení při kompilaci).
- CI `kontrola-prostredi.sh`: zjišťování instalace jen v `SI/prostredi/InstalaceIos.kt` a adaptéru (vzor P5).

### 4.4 Varianta B / C (jen kdyby autor zůstal u `52` Q12 B)

- `VYVOJOVA` → `Povoleno(PRODUKCE)` + trvalý pruh „Vývojový podpis: platí do …“; k tomu parser profilu (striktní DER `ContentInfo` → `SignedData` → `eContent`, jen definitní délky, ≤ 512 KiB; plist přes `NSPropertyListSerialization`; do logu nikdy UDID ani Team ID; testy jen se syntetickými vzorky, skutečný profil jen dočasně v `/tmp`).
- Oznámení 48/24/2 h před koncem profilu (Q6 A obdobně). `NEZJISTENO` → pruh „konec platnosti nezjištěn, obnovte podpis do 7 dnů“.
- Konstanta `BLOKOVAT_VYVOJOVOU_INSTALACI_IOS` (jen v této variantě), s TestFlightem přepnout na `true`.

### 4.5 Zbytkové riziko vývojového podpisu [v2]

- Q1 A uzavírá **ostrý provoz ve vývojovém buildu**, ne možnost vývojového buildu vůbec existovat. Kdo má Mac s podpisovou identitou autora a odemčený spárovaný iPhone, nainstaluje vlastní build se stejným ID a týmem, tedy se stejnou skupinou Keychainu, a pojistku vynechá. Přijato (`31` C7), zapsat do `27`, `31` a `SECURITY.md`.
- Návod: na produkční iPhone z Xcode nic s `cz.ok3nko.pokladna` neinstalovat; kdo nepotřebuje Debug, vypne Vývojářský režim; dvoufázové ověření Apple ID; FileVault na Macu.

## 5. Přechod z Personal Team na placený tým

### 5.1 Fakta a capabilities

| Co | Důsledek | Jistota |
|---|---|---|
| prefix App ID = Team ID; výchozí skupina Keychainu `TEAMID.bundleID` | jiný tým = klíč, metadata certifikátu, značka a stav řady nedostupné | známé (`52` kap. 6.2) |
| instalace s jiným `application-identifier` přes existující aplikaci | iOS ji odmítne, aplikaci je nutné smazat i s DB | F4 |
| staré položky Keychainu | zůstanou nedostupné v telefonu, smaže je až „Smazat obsah a nastavení“ | F5 |
| `cz.ok3nko.pokladna` | **zaregistrované v placeném týmu** (autor 25. 12.) | hotovo |
| `cz.ok3nko.pokladna.debug` | založí automatický podpis Xcode; kdyby ho blokoval Personal Team, zastavit a rozhodnout s autorem, ID neměnit (`13`) | F6 |
| App Store Connect | „Stánková pokladna“; `CFBundleDisplayName` zůstává | hotovo |

**Capabilities App ID: žádné** (stav autora je správný):

| Capability | Potřeba | Proč |
|---|---|---|
| Keychain Sharing | ne | jen výchozí skupina; sdílená by spojila Debug a Release (`27` kap. 2.4, `52` kap. 2.2) |
| Background Modes | ne na úrovni App ID | jen `UIBackgroundModes` v Info.plist (`fetch`, `processing`, hlídá `kontrola-bgtask.sh`) (F11) |
| Push Notifications | ne | jen místní oznámení |
| Data Protection | ne | ochrana souborů kódem (`52` Q10 A) |
| App Groups, Associated Domains, iCloud | ne | nic se nesdílí ani nesynchronizuje |

V repu nesmí vzniknout `*.entitlements` ani `CODE_SIGN_ENTITLEMENTS` v `project.pbxproj` (statická kontrola v CI, C3). Výsledné entitlements se kontrolují na `Payload/*.app` exportovaného `.ipa` (kap. 10.3). [v2]

### 5.2 Q8 A – přechod před ostrými daty

| Aplikace | Data | Postup | Duplicitní `porad_cis` |
|---|---|---|---|
| Release PT | žádná DB | ověřit („Evidence neběží“, výpis kontejneru `devicectl`), **se souhlasem autora** smazat | nehrozí |
| Debug PT (PG) | PG tržby, fronta, log, PG certifikát | nic nedosílat; **se souhlasem autora** smazat | nehrozí (Z = 0, R22) |
| Debug placený tým | nová | Run z Xcode, PG onboarding, import PG `.p12` | – |
| Release placený tým | nová | jen z TestFlightu; onboarding PRODUKCE až s C4 | volba Z neúplná (Q4 A), trezor prázdný |

### 5.3 Varianta s ostrými daty (jen Q1 B, Q8 C)

1. Doslat vše (fronta bez `CEKA`, odmítnuté vyřešené podle `26`, náprava odmítnuté tržby). 2. Od teď na staré instalaci neprodávat. 3. Export CSV a záloha aplikace (`41`, `53`) mimo telefon. 4. Smazat aplikaci. 5. Instalace z placeného týmu, **obnova ze zálohy** (`43`): vynucené nové Z, vyloučení z DB zálohy a z manifestu; nový trezor je prázdný, záloha je jediný úplný zdroj. 6. Nový import `.p12`. 7. Bez zálohy: onboarding s „Používali jste dříve? Ano“ a posledním číslem účtenky.

### 5.4 Návod (do `11` / návodu pro autora) [v2]

> **Přechod na placený vývojářský účet Apple.** Aplikace podepsaná jiným týmem nevidí klíč certifikátu ani údaje o číselné řadě z předchozí instalace a iPhone ji přes starou instalaci nenainstaluje. (1) V Xcode přihlaste placený tým; ID aplikace `cz.ok3nko.pokladna` už existuje, `cz.ok3nko.pokladna.debug` založí Xcode. (2) Dokud nemáte ostrou evidenci na iPhonu, obě dosavadní aplikace smažte (testovací data playgroundu nemají význam). (3) Ladicí verzi nainstalujte z Xcode, ostrou jen z TestFlightu, a certifikát importujte znovu. Máte-li už ostré tržby: nejdřív vše odešlete, přestaňte prodávat, uložte zálohu mimo telefon, aplikaci smažte, nainstalujte novou a obnovte zálohu; aplikace zvolí nové číslo zařízení.
>
> **Provoz z TestFlightu.** Build platí 90 dní; nahrajte nový včas. Bez platného předplatného vývojářského účtu builty z TestFlightu přestanou fungovat. V Nastavení › App Store vypněte „Odstranit nepoužívané aplikace“ (odstraněná aplikace neodesílá). Na tento iPhone neinstalujte z Xcode nic s ID `cz.ok3nko.pokladna`.

### 5.5 Kroky do prvního buildu z TestFlightu [v2]

| # | Krok | Kdo | Stav |
|---|---|---|---|
| 1 | App ID `cz.ok3nko.pokladna`, záznam „Stánková pokladna“ | autor | hotovo |
| 2 | Xcode › Settings › Accounts: placený tým; Team ID do `Config.local.xcconfig` (Q9) | autor | čeká |
| 3 | Q8 A se souhlasem autora: smazat aplikace PT, Run Debug (založí `….debug`), PG znovu | autor + řídicí session | čeká |
| 4 | C1 v `main` (pojistka P9–P12) | koder | čeká |
| 5 | C3: `PrivacyInfo.xcprivacy` (`NSPrivacyTracking = false`, prázdné `NSPrivacyTrackingDomains` a `NSPrivacyCollectedDataTypes` [v2.1]; důvody API: časové značky souborů C617.1, čas startu systému 35F9.1; volné místo a `UserDefaults` jen podle symbolů binárky včetně knihoven), `PokladnaSestavenoS` (Q6), archivace a export (jen z čistého worktree na pushnutém commitu), kontroly entitlements | koder, bezpecak | čeká |
| 6 | číslo buildu: `CFBundleVersion = MARKETING_VERSION` (`Config.xcconfig:22-23`); každé nahrání = nový PATCH v `version.properties`, **posune i verzi Androidu**; zapsat do `21` | řídicí session | – |
| 7 | štítek soukromí „Data Not Collected“ (Q14 A); URL zásad = webová verze `PRIVACY.md` | autor | čeká |
| 8 | dostupnost: vypnout Mac s Apple silicon a visionOS | autor | čeká |
| 9 | potvrdit šifrování: `ITSAppUsesNonExemptEncryption = false` už v Info.plist (HTTPS systému a podpis zpráv = autentizace; posoudí autor) | autor | čeká |
| 10 | archiv, nahrání (Organizer), skupina interních testerů jen s autorem | řídicí session + autor | čeká |
| 11 | instalace z TestFlightu, PRODUKCE ještě zakázaná: B-iOS-9 (P11 u instalace z Xcode, `OBCHOD` u TestFlightu, F1) | autor | čeká |
| 12 | build z větve C4 (Q16 A): jen krok Odpovědnost a B-iOS-5; merge C4; build z větve zneplatnit (Expire Build); build z `main`; první ostrý test | všichni | čeká |

Metadata obchodu (popis, snímky, věkové hodnocení) pro interní TestFlight nejsou potřeba (F11). **Štítek a `PRIVACY.md` se mění vždy současně** (checklist vydání v `21`).

## 6. Q22 – odesílání při zamčeném telefonu

### 6.1 Vrstvy (v `main` z PR B, `52` kap. 4)

R27 (doslání po přijatém prodeji) · dávka při otevření a návratu · `beginBackgroundTask` při odchodu · `BGAppRefreshTask` 25 s · `BGProcessingTask` se sítí · znovunaplánování úlohy, která DB neotevřela · oznámení 2 h od odchodu z aplikace, 24 h od nejstarší neodeslané tržby (R7) a 40 h („lhůta končí“) · pruh „pozadí omezené“ a karta · hlídaný přepínač „Nezhasínat displej, dokud čekají tržby“ (`52` kap. 4.6a). PR C přidává texty a potvrzení (Q11) a zapne oznámení (C4).

### 6.2 Onboarding PRODUKCE na iPhonu (Q11 A) [v2]

> **Odesílání na iPhonu.** iPhone neumožňuje aplikacím spolehlivě pracovat na pozadí. Pokladna odešle čekající tržby při dalším prodeji, při otevření a krátce po opuštění aplikace. Zákon vyžaduje odeslat tržbu, kterou se nepodařilo odeslat hned, bezodkladně po obnovení spojení, nejpozději do 48 hodin od prodeje, a i potom ji odeslat. Po výpadku signálu proto Pokladnu otevřete. Povolte oznámení: Pokladna připomene neodeslané tržby 2 hodiny po odchodu z aplikace, 24 hodin po prodeji a před koncem lhůty.
>
> ☐ Rozumím. Po výpadku signálu Pokladnu otevřu, aby se tržby odeslaly.

Jen UI (stav ve ViewModelu, test ViewModelu); do DB se nic nezapisuje.

### 6.3 README (oddíl „iPhone“) [v2]

> **Omezení na iPhonu.** Verze pro iPhone je zatím jen v interním testování přes TestFlight. iOS aplikacím nezaručuje práci na pozadí. Pokladna odešle čekající tržby při dalším prodeji, při otevření a krátce po odchodu z aplikace; na pozadí to zkouší, ale systém to může odložit o hodiny. Zákon vyžaduje odeslat tržbu bezodkladně po obnovení spojení, nejpozději do 48 hodin od prodeje, a i potom ji odeslat. Po výpadku signálu proto Pokladnu otevřete, nezavírejte ji švihnutím, nechte zapnutou Aktualizaci na pozadí a povolte oznámení. Build z TestFlightu platí 90 dní.

### 6.4 `PRIVACY.md` (cs, en, web) [v2]

> Na iPhonu je soukromý klíč certifikátu, jeho veřejná část (s EIČ) a stav číselné řady uložen v Keychainu s ochranou „jen toto zařízení“. Mohou zůstat v telefonu i po odinstalaci aplikace a jsou součástí zálohy iPhonu (iCloud nebo počítač); do jiného telefonu se tyto položky z obnovené zálohy nepřenesou. Databáze tržeb se do zálohy iPhonu neukládá. Místní oznámení vytváří aplikace v telefonu, neobsahují částky ani čísla účtenek a nikam se neposílají. Při instalaci přes TestFlight předává Apple vývojáři podle svých pravidel zprávy o pádech, údaje o používání a zpětnou vazbu, kterou sami odešlete; aplikace k nim nic nepřidává.

> On iPhone, the certificate's private key, its public part (with your EET ID) and the receipt numbering state are stored in the Keychain with "this device only" protection. They may remain on the phone after the app is uninstalled and are included in an iPhone backup (iCloud or computer); these items are not transferred to a different phone from a restored backup. The sales database is not included in the iPhone backup. Local notifications are created on the phone, contain no amounts or receipt numbers and are not sent anywhere. If you install via TestFlight, Apple passes crash reports, usage data and any feedback you send to the developer under its own terms; the app adds nothing to them.

- Věta o TestFlightu patří do samostatného odstavce vedle odstavce o Google Play (instalace z obchodu) [v2.1].
- Dnešní věta „klíč nejde vyexportovat“ se týká jen Androidu (Android Keystore); pro iPhone ji neopakovat (softwarový RSA klíč v Keychainu exportovat jde, `52` kap. 3.3).
- Akce „odebrat certifikát“ v aplikaci není, text ji nedoporučuje [ODCHYLKA `52` checklist PR C].
- Chování zálohy (co se obnoví kam) je F2; text je formulovaný tak, aby platil v obou případech.

### 6.5 `26` D12 a `04` kap. 7.1 [v2]

- **`26` D12 – § 20 / 48 h na iPhonu.** Zdroj: § 19–20 ZoET (doslat bezodkladně po pominutí příčiny, nejpozději do 48 h od uskutečnění tržby, i poté odeslat); omezení iOS (`52` kap. 4.1). Rozhodnutí (autor 23. 12. 2026, `52` Q22 A): přijmout zbytkové riziko se zmírněním (kap. 6.1, potvrzení v onboardingu). Riziko: „bezodkladně“ a 48 h u dlouho zamčeného telefonu bez otevření aplikace; sankce dopadá na poplatníka. Dopad na kód: žádný nový. Kdy se vrátit: nové API iOS pro práci na pozadí, výklad FS, zkušenost z provozu. Doplnit i do přehledu `26` kap. 1, 3 a 4 bod 2.
- **`04` kap. 7.1 (nejasnost):** „**iPhone a § 20:** zákon nekvantifikuje ‚bezodkladně‘. Na iPhonu závisí doslání po obnovení spojení na otevření aplikace nebo dalším prodeji, protože iOS práci na pozadí nezaručuje → `26` D12 [náš výklad].“

## 7. Návrat ke stavu ze zálohy iPhonu (Q4)

### 7.1 Co iOS přenáší (F2, F3) [v2]

| Cesta | DB | Keychain `…ThisDeviceOnly` | Aplikace |
|---|---|---|---|
| záloha (iCloud, počítač šifrovaně i nešifrovaně) → **tentýž** iPhone | ne (vyloučená) | **ano, ve stavu ze zálohy** (Apple Platform Security) | z App Storu / TestFlightu znovu; z Xcode ne |
| záloha → **jiný** iPhone, Rychlý start | ne | ne | totéž |
| přímý přenos zařízení | ne (`24` kap. 14, otevřený bod) | ne | totéž |
| odinstalace a instalace | pryč | zůstává (F5) | – |

### 7.2 Kombinace DB × trezor

Sloupec „Krok 7“ odkazuje na řádky rozhodovací tabulky `24` kap. 4.

| # | DB | Trezor | Krok 7 (`24` kap. 4) | Duplicita bez pravidla | S Q4 A |
|---|---|---|---|---|---|
| 1 | aktuální | aktuální | ř. 6 | ne | – (volba Z neprobíhá) |
| 2 | nová | **starý** (obnova iPhonu) | ř. 4 `NOVA_DB` | ano: Z poprvé použité po záloze trezor nezná | neúplná volba |
| 3 | nová | aktuální (přeinstalace) | ř. 4 | ne | neúplná (jen potvrzení navíc) |
| 4 | nová | **prázdný nebo jen staré roky** (záloha z doby před prvním prodejem, nebo o ≥ 2 roky starší) | ř. 7 (bez značky) nebo ř. 4 | ano: trezor nic letošního nezná a nová DB nic nezjistí | neúplná volba |
| 5 | nová | chybí (nový iPhone, jiný tým) | ř. 7 | ano při odpovědi „Ne“ | neúplná volba |
| 6 | ze zálohy aplikace (`43`) | aktuální | `OBNOVA` | ne | neúplná [ODCHYLKA `43` kap. 2.4] |
| 7 | ze zálohy aplikace | starý nebo chybí | `OBNOVA` | ano jen pro Z poprvé použité po obou zálohách | neúplná volba |
| 8 | **stará DB ze zálohy iPhonu** | starý | ř. 6 (značka sedí) | **ano: řada pokračuje od zálohy** | nepomůže → R-Z2 |
| 9 | aktuální (přenos souborů) | chybí | ř. 10 `ZNACKA_CHYBI` | ne (nové Z) | neúplná |

### 7.3 Pravidla [v2]

- **R-Z1 (Q4 A):** `ZarizeniTrezor.muzeVratitStarsiStav` (aditivní člen; iOS `true`, Android a fake `false`). V PRODUKCI, je-li `true`, přidá `nactiVolbuZ` vždy `Neuplnost.TrezorMuzeBytStary`: Z se nenavrhne, `potvrzeniNeuplne` povinné, zápis události volby jako u každé neúplné volby (`neuplna=1`). **Žádný nový klíč ani hodnota `duvod`** [v2.1]: klíč `duvod` už nesou záznamy rozhodnutí o zařízení a klonu (`25` kap. 6.1) a čtou ho triggery Z, kód čtení dřívějších voleb a validátor obnovy. Příčina neúplnosti se ukáže jen v UI a v logu. Text: „iPhone může po obnově ze zálohy vrátit starší údaje o číslech zařízení. Zadejte poslední číslo účtenky z tohoto nebo předchozího telefonu (např. variabilní symbol poslední QR platby ve výpisu z banky) nebo dříve použitá čísla zařízení, nebo volbu výslovně potvrďte.“ („nebo předchozího“: rozhodnutí autora 25. 12. 2026, u nového iPhonu a po obnově zálohy aplikace rozhodují čísla předchozího telefonu.)
- **R-Z2:** DB nikdy do zálohy iPhonu (`OchranaSouboruIos.zajistiSoubory` po každém otevření, `52` kap. 5.2). Když vyloučení po opravě stále neplatí, v PRODUKCI kritické upozornění (ne blokace). Brána B-iOS-5. Do návodu: „Neobnovujte iPhone ze zálohy, dokud nejsou všechny tržby odeslané a nemáte uloženou zálohu Pokladny; databáze tržeb se do zálohy iPhonu neukládá.“ **Text upozornění v aplikaci je přísnější než tento návod** (C2): ukazuje se, jen když DB v záloze být může, a tehdy duplicitě (kap. 7.2 ř. 8) nezabrání ani odeslané tržby, ani záloha Pokladny; říká proto „Neobnovujte iPhone ze zálohy“ bez podmínek.
- **R-Z3:** obnova aplikační zálohy beze změny (`43`), na iPhonu navíc neúplná podle R-Z1.
- **R-Z4:** přechod mezi týmy jen podle kap. 5.
- **Android:** `allowBackup=false`, `dataExtractionRules` a trezor v `noBackupFilesDir` (`24` kap. 13): systém starý stav nevrátí, R-Z1 se ho netýká.
- **Testy (C2):** `VolbaZTest` (JVM): s příznakem každá cesta volby Z neúplná, bez návrhu Z, zápis události ve stávajícím tvaru; nová DB s nakonfigurovanou pokladnou na iPhonu stávající Z nepodrží; bez příznaku beze změny (regrese Androidu); **záznam volby z iPhonu projde validátorem obnovy** (záloha z iPhonu se obnoví i na Androidu) [v2.1]; `PrvniKonfiguraceTest` (text, povinné potvrzení); simulátor: `IosZarizeniTrezor.muzeVratitStarsiStav == true`.

## 8. Ruční brány a zapnutí PRODUKCE

### 8.1 Brány (Q12 A, Q16 A) [v2]

„Build“: D = Debug z Xcode (placený tým), TF = TestFlight z `main` bez PRODUKCE (po C3), TF-C4 = TestFlight z větve C4 před merge.

| ID | Co | Build | Jak se pozná | Blokuje |
|---|---|---|---|---|
| B-iOS-1 | kontrakt trezoru (kap. 3), běh 1, restart, běh 2 | kontrakt | výpis testů | **[MERGE C4]**; **splněno 26. 12. 2026** (`09` kap. 13) |
| B-iOS-2 | S2–S4, S9 (HTTP/1.1 z Darwin); z Macu bez POST `openssl s_client -alpn h2,http/1.1` a `curl --http2 -I` na produkční endpoint (ALPN, `Alt-Svc`, `19` kap. 0b) | D, Mac | Diagnostika, log, výpis příkazů | [MERGE C4]; z iPhonu S2–S4 a S9 (`Prijato` přes PG, který h2 nevyjednává) 26. 12. 2026 (`09` kap. 13); **zbývá** část z Macu (`openssl -alpn`, `curl --http2 -I`, `Alt-Svc` produkce; `16` O3) |
| B-iOS-3 | S10: profil s uživatelskou CA bez plné důvěry → TLS selže; s plnou důvěrou spojení projde (přijaté riziko, `12` fáze 2), podvrženou odpověď odmítne B-2 | D | log | [MERGE C4]; **odloženo** spolu s Android R-8, zůstává brána, C4 do té doby blokované (kap. 0.2a) |
| B-iOS-4 | B-2 na iPhonu: každá PG odpověď `Overen` (log), `:eet:iosSimulatorArm64Test` s vektory lokálně zelené (Q15 A) | D, simulátor | log, souhrn testů | [MERGE C4]; PG odpovědi na iPhonu ověřené podle hlášení 26. 12. 2026 (`09` kap. 13); **zbývá** zapsat `Overen` z logu (v PG `Prijato` samo ověřený podpis nedokazuje) |
| B-iOS-5 | ochrana souborů a vyloučení ze zálohy: v iCloud „Pokladna ≈ 0 kB“ s **produkční** DB (`52` kroky 3, 4); DB založí jen krok Odpovědnost, nic dalšího (Q16 A) [v2.1] | TF-C4 | Nastavení iCloud, log | [MERGE C4] |
| B-iOS-6 | Keychain: restart, před prvním odemčením (`52` kroky 2, 9) | D | log | ~~[MERGE C4]~~ **přijaté riziko, neblokuje** (kap. 0.2a; restart pokryl kontrakt C0) |
| B-iOS-7 | pozadí: BGTask, zamčený telefon, vypršení, síť, pozadí omezené, displej (`52` kroky 5–11, 15, 16) | D | log | ~~[MERGE C4]~~ **přijaté riziko, neblokuje** (kap. 0.2a; ověřené kroky C1, C2, D1–D3, D5–D8, `09` kap. 13) |
| B-iOS-7a | oznámení [v2.1]: termíny 2/24/40 h testy na simulátoru (stávající `PlanovacBgTaskTest`) a na TF-C4 jen jako **naplánované** požadavky (log); **doručení** v Debug PG (stejný kód plánování, PG jen s dočasnou ladicí volbou nebo z testu plánovače). 24 a 40 h se na živo v PRODUKCI neověřují: úmyslné zdržení ostré tržby by odporovalo „bezodkladně“ (§ 20); zbytkové riziko kap. 11 | simulátor, TF-C4, D | souhrn testů, log | [MERGE C4] jen plánování; doručení ne |
| B-iOS-8 | `fullfsync` rozhodnut bez měření (`52` Q21 B, `16` O4): bez `F_FULLFSYNC` může výpadek napájení vrátit potvrzený zápis a **tržba se ztratí** | ~~měřicí větev~~ | `16` O4 | [MERGE C4]; **splněno v kódu** zapnutím bez měření (kap. 0.2a, `fix/ios-fullfsync`); na iPhonu potvrdí první PG prodej s buildem z `main` |
| B-iOS-9 | pojistka: D → PG; Release z Xcode → blokace s kódem „PROSTŘEDÍ-P11“; TF → bez blokace (onboarding PRODUKCE zatím „Evidence neběží“, `PRODUKCE_POVOLENA_IOS = false`) a v logu `instalace=OBCHOD` (F1); `codesign` entitlements `.ipa` | D, Xcode Release, TF | obrazovka, „Sdílet log“ | [MERGE C4] |
| B-iOS-10 | záloha a obnova na iPhonu (`53` 11.3) | D | výsledek obnovy | **[MERGE C4] zúženě** (kap. 0.2a): po `fix/ios-export-cloud` uložit zálohu z iPhonu („Na mém iPhonu“, iCloud Drive) a obnovit na Androidu; obnova na iPhonu přijaté riziko. Uložení do iCloud Drive a Nextcloudu dnes selhává |
| B-iOS-11 | tisk BLE (ověřeno 25. 12., #189) | – | – | ne, zápis |
| B-iOS-12 | Q4 (C2) v `main`; Q11, Q13, texty a `26` D12, `04` kap. 7.1 jsou součástí C4 (posoudí kontrolor-eet) | review | – | [MERGE C4] |
| B-iOS-13 | pád a hodiny (`52` kroky 12, 13) | D | log | ne, zápis |

### 8.2 Zapnutí v kódu (Q5 A)

- `PRODUKCE_POVOLENA_IOS` zůstává `private const val`; mění se jen v C4, popis PR obsahuje tabulku bran s odkazy na `09`.
- Uživatel ji neobejde: literál v podepsané binárce, žádné nastavení ani vzdálený příznak. Obejít jde jen úpravou zdroje a vlastním podpisem (kap. 4.5).
- CI `kontrola-prostredi.sh` (samotest): konstanta definovaná právě jednou v určeném souboru, literál `true`/`false`; jinde jen čtení [D].
- Nezávislé vrstvy zůstávají: pojistka (P9–P12), `RelaceDb`, B-2 v `eet`, oddělené DB (R22).

### 8.3 První ostrý test na iPhonu (akceptace, Q15 A) [v2]

Na buildu z `main` po merge C4, podle `39`:

- **Vedle Motoroly v PRODUKCI:** v onboardingu „Používali jste aplikaci dříve? Ano“, zadat Z Motoroly jako použité (a poslední číslo účtenky z Motoroly); ověřit, že iPhone má jiné Z a jiné `id_pokl`.
- Import produkčního `.p12` (`SecPKCS12Import` na iPhonu poprvé s produkčním certifikátem), test spojení ověřovací zprávou, jedna malá skutečná tržba, POK, `podpis_overen = 1`, verze HTTP z logu, export.
- **Doručení oznámení 2 h** jde volitelně ověřit tady: tržba offline nejvýš 2 h, po doručení oznámení hned doslat [v2.1].
- **Při `PODPIS_NEOVEREN` [v2.1]:** FS tržbu nejspíš přijala (odpověď `Prijato` dorazila, jen se nepodařilo ověřit její podpis); v aplikaci tržba čeká (`37` kap. 8.3) a nic se neztratí. Další pokusy jsou opakování s novým UUID, která FS páruje jako duplicitu (`26`, opakované zaslání). Prodávat dál na Motorole. Oprava jako `fix/…` s novým buildem z TestFlightu. **Vypnutí PRODUKCE (`false`) nepomůže**, zastavilo by i doslání. Náhradní cesta, kdyby oprava nešla včas: záloha z iPhonu a doslání jejích neodeslaných tržeb na Motorole (`43`, doslání ze zálohy; tuto cestu ověřuje zúžená B-iOS-10). Výsledek a případnou pozdní tržbu zapsat do `09`.
- Výsledek do `09` (kap. 9).

## 9. Rozhraní s ručním postupem

`/tmp/pokladna/ios-overeni/postup.md` (připravuje jiná session; zatím jen zadání) musí:

1. U každého kroku uvést ID brány (`B-iOS-n`) a krok `52` kap. 12 / `53` kap. 11.
2. Uvést build: commit, D / TF / TF-C4, tým. **Brány se ověřují na placeném týmu** (Q8 A). Výsledky z Personal Team, které vzniknou dřív, se přijmou jen u B-iOS-2, 3, 4, 7 (část v D), 11 a 13; ostatní se opakují. [v2]
3. Kroky na TF a TF-C4 označit zvlášť (čekají na C3, resp. C4).
4. Destruktivní kroky (smazání aplikací, Q8 A) jen se souhlasem autora, výslovně označené.
5. Vracet výsledek ve tvaru řádku pro `09`.

**Zápis do `09`** (nová kap. „13. iPhone před PRODUKCÍ“):

```text
| Brána | Krok | Datum | Build (commit, D/TF/TF-C4, tým) | Výsledek | Poznámka (Diagnostika / log) |
| B-iOS-6 | 52/2 | 2026-12-27 | abc1234, D, placený | OK | klíč REF, značka nalezena po restartu |
```

Brána je odškrtnutá, když jsou všechny její řádky `OK` na správném buildu. Stav vede řídicí session v kap. 8.1 a v `12`.

## 10. Rozdělení na PR, testy, CI

### 10.1 PR [v2]

| PR | Větev | Obsah | Závisí na | Koder | Agenti |
|---|---|---|---|---|---|
| C0 | `test/ios-kontrakt-zarizeni` | `T/ios/kontrakt-zarizeni.sh`, `T/ios/kontrakt/`, testy běhu 1/2 se strážemi (Q3 A), úklid se skupinou | – | sonnet (skript), testy opus | bezpecak, tester |
| C1 | `feat/ios-pojistka-instalace` | `InstalaceIos`, vstup pojistky bez výchozí hodnoty (úprava volání v testech), P9–P12, texty, testy (JVM, simulátor), CI včetně `NEPOUZIVA_SE` jen v `androidMain` | – | sonnet | bezpecak, oponent, tester |
| C2 | `feat/ios-volba-z-zaloha` | R-Z1, R-Z2 upozornění, text volby | – | **opus** | kontrolor-eet, oponent, bezpecak, tester (opus) |
| C3 | `feat/ios-testflight` | `Config.local.xcconfig` (Q9), `PrivacyInfo.xcprivacy`, `PokladnaSestavenoS` a varování (Q6), archivace a export, kontroly entitlements a Info.plist, `.gitignore`, symboly pádu (dSYM, `52` kap. 18 bod 5) | C1, kap. 5.5 kroky 1–3 | sonnet | bezpecak (povinně), oponent |
| C4 | `feat/ios-produkce` | `PRODUKCE_POVOLENA_IOS = true`, Q11, Q13, README, `PRIVACY.md`, `SECURITY.md`, `27`, `31`, `26`, `04`, `12` | C0–C3; brány kap. 8.1 na TF-C4 | sonnet | bezpecak, kontrolor-eet, oponent |

C0, C1, C2 nezávislé (každé ve vlastním worktree). První TF build (z C3) má PRODUKCI zakázanou.

### 10.2 Testy

- **JVM:** `OvereneProstrediTest` (P9–P12, Android `NEPOUZIVA_SE`), `VolbaZTest` (R-Z1), ViewModel onboardingu (Q11: bez zaškrtnutí nejde dál), viditelnost karty a přepínače (Q13).
- **Simulátor:** release binárka → P9; `PlatformaPozadiIosTest` (C4: `true`); `muzeVratitStarsiStav`; `GrafTrasIosTest`.
- **Zařízení:** kontrakt (C0), brány kap. 8.1, první ostrý test.
- **Před každým PR:** `tools/claude/gradle.sh :core:jvmTest :shared:testAndroidHostTest :eet:jvmTest :core:iosSimulatorArm64Test :shared:iosSimulatorArm64Test :eet:iosSimulatorArm64Test --rerun` (iOS v CI vypnuté, výsledek do popisu PR), `:androidApp:assembleDebug`, Xcode build pro simulátor, všechny `tools/ci/kontrola-*.sh` včetně `--samotest`.

### 10.3 CI [v2]

| Skript | Změna | PR |
|---|---|---|
| `kontrola-prostredi.sh` | zjišťování instalace jen v adaptéru; `PRODUKCE_POVOLENA_IOS` jedno místo, literál | C1, C4 |
| `check-bundle-id.sh` | entitlements `Payload/*.app` exportovaného `.ipa` (`codesign -d --entitlements - --xml`): allowlist přesně `application-identifier`, `com.apple.developer.team-identifier`, `get-task-allow = false`, `beta-reports-active`, nic jiného; v repu žádné `*.entitlements` ani `CODE_SIGN_ENTITLEMENTS`; Info.plist bez `UIFileSharingEnabled` a `LSSupportsOpeningDocumentsInPlace`, s `ITSAppUsesNonExemptEncryption = false`; `Config.local.xcconfig` jen `TEAM_ID=` | C3 |
| `T/ios/kontrakt-zarizeni.sh` | jen lokálně | C0 |

Allowlisty CI mění jen autor; PR je předloží k souhlasu.

## 11. Rizika [v2]

| Riziko | Dopad | Opatření |
|---|---|---|
| `….debug` nejde v placeném týmu založit | Debug jen na PT | kap. 5.1, rozhodne autor |
| build z TestFlightu vyprší (90 dní) nebo propadne předplatné ADP | aplikace se nespustí, § 20 | Q6, návod kap. 5.4, `21` |
| iOS aplikaci odstraní jako nepoužívanou | neodesílá | návod kap. 5.4 |
| instalace z Xcode přes TestFlight na produkčním telefonu | P11 zastaví odesílání | text P11, kap. 2.2 |
| vývojový build s identitou autora | přístup ke Keychainu PRODUKCE | přijato, kap. 4.5 |
| TestFlight build přece obsahuje profil | PRODUKCE z TestFlightu blokovaná (fail-closed) | B-iOS-9 před C4; pak kap. 4.2 |
| kontrakt nejde spustit (Q2 A) | zdržení C0 | Q2 B |
| obnova iPhonu ze zálohy | duplicitní `porad_cis` | R-Z1 |
| DB v záloze iPhonu | duplicita (kap. 7.2 ř. 8) | R-Z2, B-iOS-5 |
| ztráta potvrzeného zápisu po výpadku napájení | ztracená tržba | B-iOS-8: `fullfsync` a `checkpoint_fullfsync` zapnuté (26. 12. 2026) |
| restart a první odemčení, BGTask a zamčený telefon ručně neověřené (B-iOS-6, 7) [26. 12.] | tržba čeká déle než „bezodkladně“, i po 48 h (§ 20, § 24 nese poplatník); u B-iOS-6 i odložená DB | přijato autorem 26. 12. 2026 (kap. 0.2a); R7 a oznámení nezávislá na BGTask (B-iOS-7a), `16` kap. 11 |
| záloha z iPhonu neověřená [26. 12.] | jediná kopie tržeb (DB mimo zálohu iPhonu); náhradní cesta kap. 8.3 | B-iOS-10 zúženě [MERGE C4]; obnova na iPhonu přijata |
| produkční odpověď FS na iPhonu neověřená | tržba čeká | kap. 8.3 |
| doručení oznámení 24 a 40 h v PRODUKCI na živo neověřené [v2.1] | oznámení nemusí přijít | plánování ověřené testy a logem, doručení v PG; přijato (ověřit by šlo jen zdržením ostré tržby) |
| build z větve C4 s otevřenou PRODUKCÍ [v2.1] | ostrá data z neslučeného kódu | jen krok Odpovědnost, po merge zneplatnit, archiv z čistého pushnutého commitu |
| `SecPKCS12Import` s produkčním `.p12` | onboarding PRODUKCE nejde dokončit | první ostrý test, prodej dál na Motorole |
| štítek soukromí neodpovídá `PRIVACY.md` | nepravdivé prohlášení | Q14, `21` |
| sirotčí položky Keychainu po změně týmu | EIČ a CN zůstanou v telefonu | `PRIVACY.md`, „Smazat obsah a nastavení“ |

## 12. Neověřená fakta [v2]

| # | Fakt | Jak ověřit |
|---|---|---|
| F1 | build z TestFlightu a App Storu nemá `embedded.mobileprovision` ani `get-task-allow` | B-iOS-9 |
| F2 | záloha (i nešifrovaná do téhož telefonu) vrací položky `ThisDeviceOnly` jen do téhož telefonu | Apple Platform Security; bez destruktivního testu |
| F3 | aplikace z Xcode se po obnově iPhonu znovu nenainstaluje, z TestFlightu ano | dokumentace |
| F4 | instalace s jiným `application-identifier` přes existující aplikaci selže | před smazáním při Q8 A zkusit |
| F5 | položky Keychainu přežijí odinstalaci i změnu týmu | `52` kap. 13 |
| F6 | Personal Team neblokuje registraci `….debug` v placeném týmu | kap. 5.5 krok 3 |
| F7 | testovací binárka K/N doběhne jako aplikace bez `UIApplicationMain`; `devicectl --console` předá výstup a argumenty | C0 |
| F8 | `isiOSAppOnMac` je pro naši binárku spolehlivé | C1, případně Mac s Apple silicon |
| F9 | vývojový profil placeného týmu platí 1 rok | C3 |
| F10 | instalaci z TestFlightu jde rozlišit od App Storu (jen pro varování Q6) | C3 |
| F11 | Background Modes nepotřebují capability App ID; interní TestFlight nevyžaduje metadata ani posouzení Apple | první build |
| F12 | výklad „Data Not Collected“ podle pravidel Apple | autor |

## 13. Dopady na dokumenty

### 13.1 Ostatní dokumenty

| Dokument | Změna | Kdy |
|---|---|---|
| `00` | řádek `54` | hotovo |
| `12` „iOS release“ | C0–C4, brány kap. 8.1, ADP (kap. 5.5) | po schválení |
| `27` kap. 2.3, 3, P5 | vstup instalace, P9–P12, ostrý provoz ve vývojovém buildu uzavřen (Q1 A), zbytkové riziko kap. 4.5 | C1 |
| `31` kap. 4.3 | zbytkové riziko exportu klíče (kap. 4.5) | C1 |
| `24` kap. 2.2 | `muzeVratitStarsiStav`, R-Z1 | C2 |
| `25` kap. 6.2 | `Neuplnost.TrezorMuzeBytStary` | C2 |
| `25` kap. 6.1 | odchylka iPhonu: u nové DB s nakonfigurovanou pokladnou se Z nepodrží (volba je vždy neúplná) [v2.1] | C2 |
| `43` kap. 2.4 | odchylka iPhonu (R-Z3) | C2 |
| `16` kap. 6.6.1 | volba Z na iPhonu vždy neúplná | C2 |
| `17` kap. 6 | totéž v taháku | C2 |
| `26` D12, kap. 1, 3, 4 bod 2 | kap. 6.5 | C4 |
| `04` kap. 7.1 | nejasnost „bezodkladně“ na iPhonu | C4 |
| `09` | kap. 13 „iPhone před PRODUKCÍ“, kontrakt, první ostrý test | po ověření |
| `11` | kontrakt, `Config.local.xcconfig`, návod kap. 5.4 a 2.2 | C0, C3 |
| `21` | iOS: archivace, TestFlight, 90 dní, PATCH pro každé nahrání (i Android), App ID bez capabilities, štítek a `PRIVACY.md` současně | C3 |
| `32` kap. 3.7 | kontrakt na iPhonu splněn (odkaz `09`) | po B-iOS-1 |
| `SECURITY.md` | PRODUKCE na iPhonu jen z TestFlightu / App Storu, P9–P12, kap. 4.5 | C4 |
| `PRIVACY.md` (cs, en, web) | kap. 6.4 | C4 |
| README | kap. 6.3; ř. 17 („verze pro iPhone zatím vydaná není“) a ř. 46 (Team) | C4 |

### 13.2 Místa k úpravě v `52` [v2]

| Místo | Dnes | Úprava |
|---|---|---|
| kap. 0.0, Q12 B, Q13 | PRODUKCE s Personal Team, pruh místo blokace | „25. 12.: autor má ADP, znovu předloženo v `54` Q1“ a výsledek |
| kap. 0 bod 6 | „PR C až s ADP a v něm blokace“ | odkaz na `54` kap. 4.3 |
| kap. 0 bod 9 | „C (PRODUKCE; jen po Q12 a Q22)“ | „C0–C4 podle `54` kap. 10.1“ |
| kap. 2.4, poslední řádek a řádek „změna týmu“ | „Ostrá data proto nezakládat na Personal Team“, „[neověřeno]“ | odkaz na `54` kap. 5 |
| kap. 2.5, druhá odrážka | „Před PR C rozhodne autor: (a)/(b)“ | „řeší `54` Q4 a kap. 7“ |
| kap. 3.3, druhá odrážka | „PR C ho uzavře blokací“ | podle `54` kap. 4.5 (uzavírá ostrý provoz ve vývojovém buildu, zbytkové riziko přijato) |
| kap. 6.3 | blokace při `get-task-allow` čtením profilu, pravidla detekce | odkaz na `54` kap. 4.1–4.3 (existence souboru, P9–P12) |
| kap. 11, řádek C a checklist PR C | jedno PR, závisí na „ADP, Q12, Q22“ | odkaz na `54` kap. 10.1; převzaté body označit „→ `54`“ |
| kap. 11 checklist PR C, `PRIVACY.md` | „doporučit odebrat certifikát (ověřit, že akce existuje)“ | akce neexistuje, text `54` kap. 6.4 |
| kap. 12 úvod | „aplikaci nemazat a nepřeinstalovávat s jiným týmem“ | výjimka `54` Q8 A se souhlasem autora |
| kap. 12 bod 10 | „doručení se ověří v PR C“ | B-iOS-7a: plánování testy a na TF-C4, doručení v PG [v2.1] |
| kap. 13, řádky změny týmu a buildů z TestFlightu | neověřeno, „s ADP“ / „PR C“ | odkaz na `54` kap. 12 (F1, F4, F5) |
| kap. 14, řádky `27` P5 a `SECURITY.md` | „PR C blokuje při `get-task-allow`“ | podle `54` kap. 4.3 |

## 14. Vypořádání posudků (kolo 1 → v2)

| Téma | Vypořádání | Kap. |
|---|---|---|
| pojistka s parserem CMS je zbytečně složitá a čte nedůvěryhodný vstup | zjednodušeno na existenci souboru, simulátor (při kompilaci) a Mac; parser jen při Q1 B/C nebo kdyby TestFlight profil měl | 4 |
| kódy P7, P8 jsou už obsazené (zkouška v ladicí binárce, jiný proces) | přečíslováno na P9–P12 | 4.3 |
| nový vstup pojistky s výchozí hodnotou by šel opomenout | bez výchozí hodnoty, Android `NEPOUZIVA_SE`, test na simulátoru | 4.1 |
| tvrzení, že Q1 A uzavírá vývojový podpis celý | přeformulováno: uzavírá ostrý provoz ve vývojovém buildu; zbytkové riziko a návod | 0.3, 4.5 |
| volba Z jen po cizí značce nepokryje prázdný či velmi starý trezor ze zálohy | Q4 A: na iPhonu v PRODUKCI každá volba Z neúplná; tabulka kombinací opravena; nápověda VS z výpisu; odchylka od `43` | 7 |
| tvrzení o nešifrované záloze | opraveno podle Apple Platform Security, ponecháno jako neověřené | 7.1, 12 |
| `fullfsync` riziko popsané jako duplicita | opraveno na ztrátu potvrzené tržby | 8.1 |
| brány zacyklené s C4 (bez PRODUKCE se nedají ověřit) | build z větve C4 před merge (Q16), sloupec „Build“, všechny blokující [MERGE C4] | 8.1 |
| potvrzení v onboardingu by měnilo detail zápisu konfigurace, který čtou triggery a obnova | jen UI a test ViewModelu | 6.2 |
| první ostrý test vedle Motoroly | onboarding „Ano“, Z Motoroly jako použité, jiné `id_pokl` | 8.3 |
| kontrakt: chování za zamčené obrazovky, výsledek z návratového kódu, restart, úklid | zamčení ručně podle `52`; výsledek z výpisu; restart povinný; úklid i služby certifikátu; přesné hodnoty | 3 |
| stráž kontraktu | přesný allowlist entitlements, výčet položek za běhu, úklid jen s výslovnou skupinou, binárka bez `.p12` a hesel | 0.3 Q3, 3.1 |
| smazání aplikací odporuje zásadě nedestruktivního ověřování | výslovně se souhlasem autora, zápis do `52` kap. 12 | 0.3 Q8, 5.2, 9 |
| rizika provozu z TestFlightu | propadlé předplatné, odstranění nepoužívaných aplikací, `SecPKCS12Import` s produkčním certifikátem | 5.4, 11 |
| slovo, které ve veřejném repu nechceme, a označení nálezů | odstraněno, odkazy obsahem | celý dokument |
| nesrozumitelná otázka ke kartě a přepínači | přeformulována (Q13) | 0.2 |
| entitlements kontrolovat na archivu | na `.ipa` (`Payload/*.app`), allowlist, statická kontrola projektu | 10.3 |
| texty o TestFlightu, exportu klíče a záloze v `PRIVACY.md` a README | doplněny (Apple předává pády a údaje, klíč na iPhonu exportovat jde, iCloud, jen interní testování), EIČ místo DIČ | 6.3, 6.4 |
| proxy s uživatelskou CA | přepsáno na chování bez plné a s plnou důvěrou | 8.1 |
| lokální xcconfig, klíč API, artefakty | `#include?` na začátku, jen `TEAM_ID=`; Organizer bez klíče; `.gitignore` artefaktů | 0.3 Q9, 2.2 |
| šifrování už v Info.plist | Q10 zrušena, jen potvrzení | 5.5 |
| `PrivacyInfo` důvody | upřesněno (časové značky, čas startu, ostatní podle symbolů) | 5.5 |
| znění § 20 a časy oznámení | opraveno („bezodkladně“, 48 h od tržby, i potom; 2 h od odchodu, 24 h od tržby; povolte oznámení) | 6 |
| produkční odpověď FS ve vektorech chybí | nová Q15 (doporučeno PG na iPhonu + první ostrá tržba s postupem) | 0.3, 8.3 |
| ALPN a `Alt-Svc` produkce | do B-iOS-2 | 8.1 |
| `04` jako nejasnost, `26` přehled, `17`, `16` | doplněno | 6.5, 13.1 |
| PATCH pro každé nahrání posune i Android | do `21` | 5.5, 13.1 |
| rozpor stavu App ID v úvodu | sjednoceno | 0.0 |

**Nevypořádáno (a proč):**
- **Parser profilu** se nestaví: podle rozhodnutí o zjednodušení; vrátí se jen při Q1 B/C nebo kdyby B-iOS-9 ukázala profil v TestFlightu.
- **Zachycení produkční odpovědi FS jako vektoru** (Q15 B): bez skutečné tržby nejde a ukládání surové odpovědi v aplikaci dnes není; rozhodne autor v Q15.
- **XCTest (Q2 B)** zůstává jen zálohou; obě cesty mají neověřené body (F7).
- **Akce „odebrat certifikát“** v aplikaci: mimo PR C (nový mazací tok do Keychainu); texty ji nedoporučují.
- **`-fdebug-prefix-map`** jen volitelně: artefakty se nezveřejňují.
- **Detekce připojeného ladicího nástroje** se nenavrhuje: zbytkové riziko je přijaté (kap. 4.5).

### Kolo 2 (v2 → v2.1, poslední)

| Téma | Vypořádání | Kap. |
|---|---|---|
| brána oznámení nešla splnit bez zdržení ostré tržby | doručení vyjmuto z podmínky merge: plánování testy a na TF-C4, doručení v PG, 2 h volitelně v prvním ostrém testu; 24/40 h zbytkové riziko | 8.1 (B-iOS-7a), 8.3, 11 |
| build z větve C4 by mohl nést ostrá data | jen krok Odpovědnost (bez certifikátu, volby Z a tržby), po merge zneplatnit, archiv z čistého pushnutého commitu se SHA v `09`, PATCH i pro Android | 0.3 Q16, 5.5, 8.1, 11 |
| hodnota pro Android v novém vstupu pojistky je na iOS fail-open | jen v `androidMain` (CI) + test na simulátoru; výčet místo `null` se zdůvodněním | 4.1, 4.3 |
| pořadí rozpoznání instalace | simulátor → Mac → profil → nezjištěno | 4.1 |
| rozsah odstranění výchozí hodnoty | úprava volání v testech uvedena v C1 | 4.1, 10.1 |
| nový důvod v zápisu volby Z by narazil na existující klíč čtený triggery a obnovou | žádný nový klíč; příčina jen v UI a logu; test, že záznam z iPhonu projde obnovou | 7.3 |
| cena pravidla neúplné volby | na iPhonu se u nové DB s nakonfigurovanou pokladnou Z vždy spálí; zapsáno do Q4 a do `25` kap. 6.1 | 0.3 Q4, 13.1 |
| nesrozumitelný postup při neověřeném podpisu produkční odpovědi | přepsáno: FS tržbu nejspíš přijala, opakování páruje, vypnutí PRODUKCE nepomůže, náhradní doslání ze zálohy na Motorole | 8.3 |
| kontrola lokálního xcconfig | allowlist řádků, bez `#include` a `[config=…]`, volá ji i skript archivace | 0.3 Q9 |
| `PrivacyInfo` bez sledování | `NSPrivacyTracking = false`, prázdné domény a sbírané typy | 5.5 |
| umístění textu o TestFlightu v `PRIVACY.md` | vedle odstavce o Google Play | 6.4 |
| visionOS | stačí vypnout v App Store Connect | 4.3 |

**Nevypořádáno v kole 2:** nic. Doručení oznámení 24 a 40 h v PRODUKCI zůstává vědomě neověřené (kap. 11).
