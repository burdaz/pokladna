# 54 – Návrh: ostrý provoz (PRODUKCE) na iPhonu (PR C)

Stav 25. 12. 2026: **v1, návrh architekta, čeká na posudek** (oponent, bezpecak, kontrolor-eet) a na rozhodnutí autora (kap. 0.2). Navazuje na `52` (PR A #166, B #170, D) a `53` (iOS-B, #176, #187, #189). Produkční kód se tímto dokumentem nemění.

**Vazby:** `52` kap. 0.0, 2.4, 2.5, 3.3, 4, 6, 11, 12, 13 · `53` kap. 5, 9, 11 · `27` (P5, kap. 2.3, 3, 4.3) · `24` kap. 2.2, 4, 5, K1–K6 · `25` kap. 6.1, 6.2 · `43` kap. 2.3, 2.4 · `32` kap. 3.7 · `19`, `20`, `37` (B-2) · `16` R7, R15, R17, R22, O4 · `26` · `04` kap. 3.5, 7.1 · `45` kap. 3.8 · `39` (první ostrý test) · `21` (vydání) · `09` · `12` fáze „iOS release“.

**Cesty:** jako `52`: `CC/` = `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/`, `CI/` = `core/src/iosMain/…/core/`, `EI/` = `eet/src/iosMain/kotlin/cz/ok3nko/eet/`, `SC/` = `shared/src/commonMain/kotlin/cz/ok3nko/pokladna/`, `SI/` = `shared/src/iosMain/kotlin/cz/ok3nko/pokladna/`, `A/` = `iosApp/`, `T/` = `tools/`.
**Značení:** **[neověřeno]** ověřit při realizaci (kap. 12) · **[D]** drobnost · **[ODCHYLKA]** odchylka od schváleného dokumentu · **[MERGE]** podmínka merge · **[PT]** platí jen v přechodném období s Personal Team · **[ADP]** platí s placeným týmem.

## 0.0 Změna vstupu 25. 12. 2026

Rozhodnutí `52` Q12 B (PRODUKCE už s Personal Team) a upravené Q13 (při `get-task-allow` neblokovat, jen pruh) vznikla 23. 12. za předpokladu, že autor nemá Apple Developer Program. **25. 12. večer má autor aktivní ADP (Individual) a App Store Connect.** Team ID placeného týmu zatím v Xcode není, App ID ani TestFlight nejsou založené. Proto:

- Q12/Q13 se tu **znovu předkládají** jako Q1 (kap. 0.2). Původní rozhodnutí se nepřehodnocuje svévolně: změnil se jeho předpoklad. Kdyby autor zůstal u `52` Q12 B, platí varianta B v kap. 4.4 a kap. 5.3 beze změny.
- Q20 B (kontrakt na iPhonu) a Q22 A (§ 20 / 48 h se zmírněním) zůstávají a tento návrh je rozpracovává (kap. 3, 6).
- **Stav ADP (25. 12. večer):** explicitní App ID `cz.ok3nko.pokladna` je zaregistrované (bez capabilities). V App Store Connect je založená aplikace „Stánková pokladna“ (iOS, čeština, bundle ID `cz.ok3nko.pokladna`). Chybí: placený tým v Xcode (`TEAM_ID` prázdný), App ID `….debug`, build, TestFlight, štítek soukromí (App Privacy) a metadata. Kroky do prvního buildu jsou v kap. 5.5.
- **Přechodné období [PT]** = od dneška do první instalace z TestFlightu. V něm platí: na iPhonu jen PLAYGROUND (Debug z Xcode), Release z Xcode jen „Evidence neběží“, PRODUKCE zakázaná (`PRODUKCE_POVOLENA_IOS = false`), ruční ověření (kap. 9) běží v Debug.

## 0. Shrnutí

1. **Doporučeno (Q1 A): PRODUKCE na iPhonu jen z buildu z TestFlightu** (později z App Storu). Instalace z Xcode, ať s Personal Team nebo s placeným týmem, má `get-task-allow` a PRODUKCI zablokuje pojistka (nový kód P7). Tím odpadá 7denní profil v ostrém provozu, debugger nad produkčním Keychainem (P5, C7) a hlavně **přechod ostrých dat mezi týmy** (kap. 5).
2. **Profil podpisu** (`embedded.mobileprovision`) čte malý striktní parser CMS v `shared/commonMain` a plist v `iosMain`. Výsledek je `ProfilPodpisu` (chybí / načtený: konec platnosti, `get-task-allow`, druh / nečitelný). Pojistka `27` dostane nový vstup a pravidla (kap. 4.3). Při variantě B se místo blokace ukáže pruh „vývojový podpis: platí do …“ (kap. 4.4).
3. **Kontrakt trezoru na iPhonu (Q20 B):** testovací binárka K/N `core` (`iosArm64`) se zabalí do minimální aplikace s vlastním ID `cz.ok3nko.pokladna.kontrakt`, podepíše se, nainstaluje a spustí přes `devicectl` (Q2 A, záloha XCTest). Produkční položky chrání vlastní přístupová skupina Keychainu, kontrola skupiny za běhu a kontrola entitlements skriptem (kap. 3).
4. **Kontrakt ověřuje** celou smlouvu `ZarizeniTrezorKontrakt` (`24` kap. 2.2) nad skutečným Keychainem iPhonu, atributy položek, K2 (vazba klíče na instalaci), K5 (přechodné kódy) a K6 (přežití ukončení procesu a restartu telefonu ve dvou bězích).
5. **Přechod z Personal Team na placený tým** mění prefix App ID a tím přístupovou skupinu Keychainu: klíč certifikátu, trezor řady i metadata certifikátu se stanou nedostupnými. Aktualizace přes jiný tým iOS nejspíš odmítne [neověřeno], takže aplikaci je nutné smazat i s DB. Doporučeno (Q8 A): obě aplikace Personal Team smazat ještě **před** ostrými daty; PG data nemají právní hodnotu. Postup do návodu je v kap. 5.4.
6. **App ID `cz.ok3nko.pokladna` je v placeném týmu zaregistrované** (autor 25. 12.) a záznam „Stánková pokladna“ v App Store Connect existuje. Žádnou capability App ID nepotřebuje (kap. 5.1). Zbývá `….debug` (založí ho automatický podpis Xcode), načtení týmu v Xcode a kroky kap. 5.5. Štítek soukromí: doporučeno „Data Not Collected“ v souladu s `PRIVACY.md` (Q14).
7. **Q22:** vrstvy z `52` kap. 4 jsou v `main`. PR C přidá povinné potvrzení v onboardingu PRODUKCE na iPhonu, odstavec do README, text do `PRIVACY.md` a bod `26` D12 a `04` kap. 7.1 (kap. 6, navržená znění).
8. **Návrat ke stavu ze zálohy iPhonu (52 kap. 2.5):** rozebrány všechny kombinace DB × trezor (kap. 7.2). Nebezpečná je jediná: starý trezor ze šifrované zálohy a nová DB. Doporučeno (Q4 (b)): na iOS je volba Z po cizí značce vždy **neúplná** (Z se nenavrhne, obsluha zadá poslední číslo účtenky nebo výslovně potvrdí). Nový příznak trezoru `muzeVratitStarsiStav` (iOS `true`, Android `false`), změna jen v `core`.
9. **Ruční brány** B-iOS-1 až B-iOS-13 (kap. 8.1): kontrakt na zařízení, S2–S4, S9, S10, B-2 na iPhonu, Keychain, ochrana souborů a vyloučení ze zálohy, pozadí a oznámení, `fullfsync`, pojistka a N17 na buildu z TestFlightu, záloha a obnova. Tisk, pád a hodiny jsou jen zápis (Q12).
10. **Zapnutí v kódu (Q5 A):** `PRODUKCE_POVOLENA_IOS` zůstává konstanta v binárce. Změní ji jen samostatné PR C4 po odškrtnutí bran v `09` a v kap. 8.1. Uživatel ji nijak neobejde, CI hlídá jediné místo definice.
11. **Rozhraní s ručním postupem:** `/tmp/pokladna/ios-overeni/postup.md` zatím neexistuje. Kap. 9 určuje, co musí obsahovat (odkazy na brány, výsledek ve tvaru pro `09`) a jak se výsledek zapíše (nová kap. `09` „iPhone před PRODUKCÍ“).
12. **PR:** C0 kontrakt na zařízení (nástroj) ∥ C1 profil a pojistka ∥ C2 volba Z po záloze (`core`) → C3 TestFlight (ADP: TEAM_ID lokálně, `PrivacyInfo`, šifrování, archiv, kontrola entitlements) → ruční brány na buildu z TestFlightu → C4 zapnutí PRODUKCE a dokumenty → první ostrý test na iPhonu (vzor `39`).
13. **Opravy `52`:** text, který počítá s PRODUKCÍ na Personal Team nebo s ADP jako s nedostupným, se upraví podle kap. 13.2.

### 0.1 Personal Team × ADP

| Oblast | Personal Team [PT] | Placený tým, Xcode (vývojový profil) | Placený tým, TestFlight [ADP] |
|---|---|---|---|
| platnost instalace | profil 7 dní, pak se aplikace nespustí | profil 1 rok [neověřeno] | build 90 dní od nahrání, pak se nespustí |
| `get-task-allow` | ano, i v Release | ano | ne (N17 [neověřeno]) |
| `embedded.mobileprovision` | ano | ano | chybí [neověřeno] |
| debugger z Macu (P5, C7) | ano | ano | ne |
| počet aplikací na zařízení | nejvýš 3 | bez omezení | bez omezení |
| obnova instalace | jen Mac + Xcode | jen Mac + Xcode | z aplikace TestFlight, bez Macu |
| prefix App ID = přístupová skupina Keychainu | osobní Team ID | Team ID placeného týmu | totéž jako vlevo |
| PRODUKCE (Q1 A) | ne (P7) | ne (P7) | **ano** |
| PRODUKCE (Q1 B, `52` Q12 B) | ano + pruh | ano + pruh | ano |

### 0.2 Otázky k rozhodnutí

**[D]** = drobnost ke schválení hromadně: **Q3, Q6, Q7, Q9, Q10, Q12, Q13**. Samostatně: **Q1, Q2, Q4, Q5, Q8, Q11, Q14**. Nejdůležitější jsou Q1, Q4 a Q8.

| # | Otázka jednou větou | Varianty (doporučená první) | [D] |
|---|---|---|---|
| Q1 | Z jakého buildu povolit PRODUKCI na iPhonu, když je ADP k dispozici? | **A jen TestFlight / App Store, Xcode blokuje (P7)** · B Personal Team s pruhem (`52` Q12 B) · C vývojový profil placeného týmu s pruhem | |
| Q2 | Jak spustit kontrakt trezoru na skutečném iPhonu? | **A testovací binárka K/N v obalu `.app` + `devicectl`** · B XCTest v pomocném projektu + `xcodebuild test` · C jen ruční kroky | |
| Q3 | Jak zajistit, že kontrakt nesáhne na produkční položky? | **A vlastní ID a skupina, kontrola za běhu i skriptem** · B navíc testovací prefix služby v adaptéru | D |
| Q4 | Jak zabránit duplicitnímu `porad_cis` po obnově iPhonu ze zálohy (`52` kap. 2.5)? | **(b) na iOS po cizí značce vždy neúplná volba Z** · (a) jen povinná otázka onboardingu a text · (c) (b) + povinné poslední číslo účtenky | |
| Q5 | Jak se PRODUKCE na iPhonu zapne v kódu? | **A konstanta v binárce, mění ji jen PR C4 po branách** · B konstanta + CI kontrola checklistu v `docs` · C přepínač za běhu | |
| Q6 | Jak varovat před koncem platnosti instalace (profil, TestFlight)? | **A trvalý pruh, od 48 h zvýrazněný, oznámení 48/24/2 h** · B jen pruh | D |
| Q7 | Odkud znát konec platnosti buildu z TestFlightu? | **A čas sestavení v Info.plist + 90 dní** · B bez varování, jen návod | D |
| Q8 | Jak přejít z Personal Team na placený tým? | **A smazat obě aplikace PT před ostrými daty, znovu nainstalovat a založit PG** · B Debug nechat na PT, nový tým jen Release · C přejít až po ostrých datech přes zálohu a obnovu | |
| Q9 | Kam zapsat Team ID placeného týmu? | **A lokální `Config.local.xcconfig` mimo git** · B do `Config.xcconfig` v repu | D |
| Q10 | Jak odpovídat na dotaz na šifrování při nahrání buildu? | **A `ITSAppUsesNonExemptEncryption = false` v Info.plist** · B ručně u každého buildu | D |
| Q11 | Jak upozornit na riziko § 20 / 48 h v onboardingu PRODUKCE na iPhonu? | **A karta + povinné potvrzení „Rozumím“** · B jen karta (dnešní stav z PR B) | |
| Q12 | Které ruční brány blokují zapnutí PRODUKCE? | **A vše v kap. 8.1 kromě tisku, pádu a hodin (jen zápis)** · B vše včetně tisku, pádu a hodin | D |
| Q13 | Co s kartou „Aktualizace na pozadí“ a přepínačem displeje, když DB není otevřená (`52` O13)? | **A skrýt, dokud není otevřená PLNY DB** · B ukazovat vždy | D |
| Q14 | Co uvést ve štítku soukromí (App Privacy) v App Store Connect? | **A „Data Not Collected“** · B konzervativně „Finanční údaje / Nákupy“ jako sbírané, nepropojené, ne ke sledování | |

### 0.3 Varianty podrobně

| # | Varianty a dopady |
|---|---|
| **Q1** | **A: PRODUKCE jen z buildu z TestFlightu (a později z App Storu).** Pojistka zablokuje PRODUKCI při `get-task-allow = true` (P7) a při nečitelném profilu (P8). Personal Team ani Xcode nikdy nedrží ostrá data. Výhody: žádný 7denní profil v ostrém provozu (`52` kap. 0.0 riziko), C7 a P5 uzavřené (`52` kap. 3.3), žádný přechod ostrých dat mezi týmy (kap. 5), obnova instalace bez Macu. Cena: App ID, záznam v App Store Connect, `PrivacyInfo.xcprivacy`, odpověď na šifrování a archivace (PR C3), build platí 90 dní (Q7, nahrát nový). Interní testování TestFlightu nepotřebuje posouzení Apple [neověřeno]. Android ostrý provoz běží, iPhone není pro 1. 1. 2027 podmínkou (`13`: kvalita před rychlostí). · **B: `52` Q12 B beze změny** (Personal Team, pruh, varování, blokace až s TestFlightem). Nese riziko 7denního profilu (§ 20, prodej stojí), P5/C7 a přechod ostrých dat při změně týmu (kap. 5.3: záloha → smazání → obnova → nové Z). · **C: vývojový profil placeného týmu z Xcode** (profil 1 rok [neověřeno]), pruh, TestFlight později. Menší riziko vypršení než B, ale `get-task-allow` a debugger (P5, C7) zůstávají a obnova instalace potřebuje Mac. Pozdější přechod na TestFlight je ve stejném týmu, takže data zůstanou [neověřeno]. |
| **Q2** | **A: testovací binárka `core` a `eet` pro `iosArm64`** (`linkDebugTestIosArm64`, vzniká už dnes) se zabalí do `.app` s ID `cz.ok3nko.pokladna.kontrakt`, profilem z pomocného projektu a entitlements bez `keychain-access-groups`. `devicectl` ji nainstaluje a spustí s filtrem `--ktest_filter`; výsledek je výstup konzole a návratový kód. Testy zůstávají beze změny ve stávajících `iosTest`. [neověřeno]: binárka bez `UIApplicationMain` doběhne, než ji systém ukončí; `devicectl … --console` předá výstup. Časově omezený pokus (2 h), při neúspěchu B. · **B: XCTest** v pomocném projektu `T/ios/kontrakt/` (hostitelská aplikace + balíček testů), Kotlin framework z nového modulu, kontrakt ve sdíleném adresáři zdrojů, `xcodebuild test -destination 'platform=iOS,id=<UDID>' -allowProvisioningUpdates`. Standardní cesta Apple, výsledek `.xcresult`. Cena: přesun kontraktu do sdíleného adresáře a zpřístupnění `internal` tříd (`IosZarizeniTrezor`) jinému modulu. · **C: jen ruční kroky** v aplikaci (`52` kap. 12 kroky 2, 9). Nesplní `32` kap. 3.7 ani Q20 B. |
| **Q3** [D] | **A:** oddělení dělá iOS: aplikace s jiným ID má jinou výchozí přístupovou skupinu (`TEAMID.cz.ok3nko.pokladna.kontrakt`) a k položkám `cz.ok3nko.pokladna` ani `.debug` se nedostane. Navíc: (1) skript odmítne podepsat, pokud entitlements obsahují `*` nebo skupinu produkční či ladicí aplikace; (2) test na začátku zapíše pomocnou položku, přečte její `kSecAttrAccessGroup` a bez shody s `….cz.ok3nko.pokladna.kontrakt` skončí chybou bez dalších operací; (3) úklid jen přes `TrezorKeychainTestPomoc` v testovacím kódu. · B: navíc parametr prefixu služby v `PolozkyKeychainu` (např. `…trezor.TEST.`). Mění produkční API, které `52` Q20 záměrně nemá. |
| **Q4** | **(b): na iOS nese trezor příznak `muzeVratitStarsiStav = true`.** Po cizí značce (`24` ř. 3, 4) a při obnově aplikační zálohy s cizí značkou je volba Z neúplná (`Neuplnost.TrezorMuzeBytStary`): Z se nenavrhne, obsluha zadá poslední číslo účtenky nebo dříve použitá Z, nebo výslovně potvrdí. Android beze změny. Cena: jedno potvrzení při každé přeinstalaci na iPhonu. · (a): spolehnout se na dnešní povinnou otázku „Používali jste aplikaci dříve?“ (`25` kap. 6.2) a doplnit text o záloze iPhonu. Odpověď „Ne“ po obnově iPhonu nic nezachytí. · (c): jako (b), ale bez zadání posledního čísla účtenky nebo dříve použitého Z nejde pokračovat. Nejbezpečnější, ale obsluha číslo nemusí znát a onboarding by stál. |
| **Q5** | **A: konstanta `PRODUKCE_POVOLENA_IOS`** v `SI/di/PlatformaPozadi.ios.kt` (dnes `false`). Na `true` ji změní jen PR C4, jehož popis odkazuje na výsledky všech bran v `09`; posoudí bezpecak a kontrolor-eet. CI: definice jen v tomto souboru, `const val` s literálem (kap. 10.3). · B: navíc CI, které odmítne `true`, dokud v `54` kap. 8.1 nejsou všechny brány `[x]`. Křehké (text dokumentu jako vstup CI), nic nepřidává k review. · C: přepínač za běhu nebo vzdálený příznak. Odporuje `13` (bez serveru) a uživatel by ho mohl obejít. |
| **Q6** [D] | **A:** trvalý pruh s datem konce; od 48 h před koncem výrazný s výzvou; místní oznámení 48 h, 24 h a 2 h před koncem (doručí se i bez běžící aplikace). V PRODUKCI s čekajícími tržbami text navíc připomene doslání. · B: jen pruh. Po vypršení se aplikace nespustí, pruh už nikdo neuvidí. |
| **Q7** [D] | **A:** fáze sestavení zapíše do Info.plist klíč `PokladnaSestavenoS` (epoch s, jen Release). Konec = sestaveno + 90 dní (konzervativně, nahrání je později). Varování podle Q6 jen u buildu z TestFlightu (`ProfilPodpisu.Chybi` + účtenka sandbox [neověřeno]). Mění `project.pbxproj` (fáze skriptu), hlídá CI. · B: bez varování, v návodu „nahrát nový build nejpozději za 80 dní“. |
| **Q8** | **A:** ještě v přechodném období (bez ostrých dat): (1) založit App ID v placeném týmu, (2) v PG Debug nic neřešit, (3) smazat obě aplikace Personal Team, (4) nainstalovat Debug z placeného týmu, znovu PG onboarding a import PG `.p12`. Ztratí se jen PG tržby a log (bez právní hodnoty, Z = 0). Ruční ověření (kap. 9) pak běží už na placeném týmu a platí pro něj. · B: Debug ponechat na Personal Team, placený tým jen pro Release. Ověření v Debug by pak neplatilo pro tým, ve kterém běží PRODUKCE (jiná skupina Keychainu, jiný profil), a 7denní profil Debug zůstává. · C: přejít až po ostrých datech (jen při Q1 B): postup záloha → smazání → obnova → nové Z (kap. 5.3). |
| **Q9** [D] | **A:** `Config.xcconfig` dostane volitelný `#include? "Config.local.xcconfig"` (soubor v `.gitignore`) s `TEAM_ID=…`. Výchozí prázdný TEAM_ID zůstává pro forky (Personal Team). · B: TEAM_ID do repa. Team ID není tajný, ale fork by podepisoval cizím týmem. |
| **Q10** [D] | **A:** `ITSAppUsesNonExemptEncryption = false`: aplikace používá jen HTTPS systému a podpis zpráv, tedy autentizaci (výjimka) [neověřeno, posoudí autor]. · B: odpovídat v App Store Connect u každého buildu. |
| **Q11** | **A:** v kroku Odpovědnost onboardingu PRODUKCE na iPhonu stávající karta + zaškrtnutí „Rozumím“ bez výchozí hodnoty; bez něj nejde pokračovat. Znění kap. 6.2. · B: jen dnešní karta (PR B). Riziko je zákonné (§ 20), proto doporučuji výslovné potvrzení jako u odpovědnosti. |
| **Q12** [D] | **A:** blokují brány B-iOS-1 až B-iOS-10 a B-iOS-12 (kap. 8.1). Tisk (ověřen 25. 12., #189), pád a hodiny (`SPANEK` zůstává `false`, `52` Q15 C) se jen zapíšou. · B: blokuje vše. |
| **Q13** [D] | **A:** karta i přepínač se ukážou jen při otevřené PLNY DB (při blokaci pojistkou nebo „Evidence neběží“ nic). · B: vždy. |
| **Q14** | **A: „Data Not Collected“.** Apple za „sběr“ považuje přenos dat ze zařízení, ke kterým má vývojář nebo jeho partneři přístup déle, než je nutné k obsloužení požadavku [neověřeno, znění Apple posoudí autor]. Aplikace autorovi nic neposílá (žádná telemetrie, analytika ani hlášení pádů, `PRIVACY.md`); data jsou jen v telefonu. Tržby odcházejí jen Finanční správě ze zákona (§ 16 ZoET), na pokyn a jménem uživatele; FS není partner autora a autor k nim přístup nemá. Tisk (BLE), sdílení PDF, export a záloha jdou jen tam, kam je uživatel pošle. Zprávy o pádech sdílí iOS sám podle nastavení uživatele („Sdílet s vývojáři“), aplikace je nesbírá. Štítek tak odpovídá `PRIVACY.md`. · B: uvést „Finanční údaje“ nebo „Nákupy“ jako sbírané, nepropojené s identitou a nepoužívané ke sledování. Konzervativní, ale v rozporu s `PRIVACY.md` („jen v telefonu“) a matoucí pro uživatele. |

## 1. Výchozí stav (main 25. 12. 2026)

| Oblast | V kódu | Pro PR C chybí |
|---|---|---|
| Zapnutí PRODUKCE | `SI/di/PlatformaPozadi.ios.kt:45` `PRODUKCE_POVOLENA_IOS = false`; `RelaceDb.kt:232`; plánovač bere jen povolené (`:59-62`); test `PlatformaPozadiIosTest` | brány, PR C4 |
| Pojistka | `SI/prostredi/VstupyPojistky.ios.kt:14-25` (typ binárky, ID); `27` P5 A přijato | vstup profilu, P7/P8 |
| Trezor | `IosZarizeniTrezor` + `PolozkyKeychainu` (služba `cz.ok3nko.pokladna.trezor.<P>`, `EI/crypto/PolozkyKeychainu.ios.kt:191`); kontrakt na simulátoru `core/src/iosTest/…/IosTrezorKontraktTest.kt` s úklidem `TrezorKeychainTestPomoc` (bez `kSecAttrAccessGroup`, odděluje přístupová skupina testovací binárky) | kontrakt na iPhonu |
| Klíč a metadata certifikátu | služba `cz.ok3nko.pokladna.eet.<P>` (`EI/crypto/KlicoveUloziste.ios.kt:57-63`) | – |
| B-2 | `OVERENI_PODPISU_ODPOVEDI = true` v `eet/commonMain` (`EetTransport.kt:47`), tedy i iOS; ověření přes `overRsa` (`EI/crypto/ZamekKlicu.ios.kt`); vektory v `commonTest` běží i v `iosSimulatorArm64Test` | výsledek na iPhonu |
| Oznámení | `SI/oznameni/Oznameni.ios.kt:30-32`: `rememberOznameni` posílá jen při `produkcePovolena` | zapne se samo s C4 |
| Projekt | `A/Configuration/Config.xcconfig:1-2` prázdný `TEAM_ID`; žádné `.entitlements`, žádný `PrivacyInfo.xcprivacy`, žádné testovací cíle v Xcode | C3 |
| Odebrání certifikátu | akce v aplikaci **neexistuje** (`52` checklist C, B10 „ověřit“) | jen text (kap. 6.4) |
| Ruční postup | `/tmp/pokladna/ios-overeni/postup.md` zatím neexistuje (jen zadání) | rozhraní kap. 9 |

## 2. Podpis a distribuce

### 2.1 Přechodné období [PT]

- Na iPhonu jen Debug (`cz.ok3nko.pokladna.debug`, PG). Release z Xcode ukazuje „Evidence neběží“ a nezaloží DB.
- Ruční ověření (kap. 9) běží v Debug. S Q8 A až po přechodu na placený tým, aby výsledky platily pro tým PRODUKCE.
- Kontrakt na zařízení (C0) může běžet s Personal Team (třetí aplikace z limitu 3) i s placeným týmem.

### 2.2 S ADP [ADP]

- Debug z Xcode (vývojový profil placeného týmu) pro PG a ladění.
- Release jen archivem do TestFlightu (PR C3: `xcodebuild archive` + `-exportArchive` s metodou App Store Connect, automatický podpis, `-allowProvisioningUpdates`; nahrání přes Xcode Organizer nebo Transporter). Klíč API App Store Connect (`.p8`), pokud se použije, nikdy do gitu ani do čtení agenty (pravidla už `.p8` zakazují).
- Release z Xcode na produkčním telefonu **nikdy**: přepíše build z TestFlightu (stejné ID i tým, data zůstanou) a při Q1 A pojistka PRODUKCI zablokuje (P7), takže tržby přestanou odcházet. Obnova: znovu nainstalovat z TestFlightu. Zapsat do návodu.

## 3. Kontrakt trezoru na iPhonu (Q20 B, Q2, Q3)

### 3.1 Co ověřuje

| Oblast | Test | Zdroj |
|---|---|---|
| smlouva `ZarizeniTrezor` | celý `ZarizeniTrezorKontrakt` přes `IosTrezorKontraktTest`: žádná výjimka, `stavyRady` ≤ 27, nikdy nesnížit, vyklízení podle roku, `casFs` v rozsahu, `odlozVadnyStav` zachová obsah, oddělení PG/PROD, `produkcni`, `prechodneKody = {−25308}` | `24` kap. 2.2, `25` kap. 2.2 |
| Keychain na skutečném zařízení | okrajové testy `IosTrezorKeychainOkrajeTest`, `IosZarizeniTrezorOkrajeTest`; adaptér `PolozkyKeychainu` v `eet/iosTest` (atributy `AfterFirstUnlockThisDeviceOnly`, `synchronizable = false`, bez access group, 1000 kolizí) | `52` kap. 2.6 |
| K2 | `existujeAlias(alias, instalace)`: klíč založený pro jinou instalaci → `false` (testy klíče v `eet/iosTest`, které nepotřebují soubor `.p12` z Gradlu) | `24` K2 |
| K5 | čtení i zápis za zamčené obrazovky po prvním odemčení projde (ruční krok: spustit, zamknout, výsledek); −25308 jen před prvním odemčením (to automaticky nejde, zůstává `52` krok 9) | `24` K5 |
| K6 | **dva běhy**: běh 1 zapíše značku, stav řady a čas FS a skončí; běh 2 (po ukončení procesu, volitelně po restartu telefonu) přečte totéž bajt po bajtu, pak uklidí | `24` K6 |

Nové testovací třídy `KontraktZarizeniBeh1Test` / `Beh2Test` v `core/iosTest`: běží jen tehdy, když `NSBundle.mainBundle.bundleIdentifier == "cz.ok3nko.pokladna.kontrakt"`, jinak se přeskočí s výpisem (na simulátoru tedy nic nemění).

### 3.2 Spuštění (Q2 A)

```text
T/ios/kontrakt-zarizeni.sh <UDID> [beh1|beh2|vse]        # pouští řídicí session na Macu, ne CI
 1  tools/claude/gradle.sh :core:linkDebugTestIosArm64 :eet:linkDebugTestIosArm64
 2  jednou: T/ios/kontrakt/KontraktHost.xcodeproj (prázdná aplikace, ID cz.ok3nko.pokladna.kontrakt,
    TEAM_ID z Config.local.xcconfig) → xcodebuild -allowProvisioningUpdates → profil a podpisová identita
 3  složit Kontrakt-<modul>.app: Info.plist (CFBundleExecutable = test.kexe), embedded.mobileprovision
    z kroku 2, entitlements jen application-identifier, team-identifier, get-task-allow
 4  stráž Q3: codesign -d --entitlements - → žádné "*", žádné cz.ok3nko.pokladna / .debug; jinak exit 2
 5  xcrun devicectl device install app --device <UDID> …
 6  xcrun devicectl device process launch --console --device <UDID> cz.ok3nko.pokladna.kontrakt \
        -- --ktest_filter=<seznam tříd>           # výstup do build/ios-kontrakt/<čas>.log, exit kód testů
 7  úklid: poslední běh zavolá TrezorKeychainTestPomoc.uklid() (Keychain přežije odinstalaci, N8),
    pak devicectl device uninstall app
```

- Do konverzace jen souhrn (počet testů, selhané třídy), plný log v `build/ios-kontrakt/` (vzor `tools/claude/gradle.sh`).
- Telefon musí být po celou dobu odemčený (kromě kroku K5).
- Limit Personal Team 3 aplikací: Debug + Release + kontrakt = 3 [PT]; s ADP bez omezení.
- [neověřeno] body: proces bez `UIApplicationMain` doběhne (kontrakt trvá sekundy), `--console` předá stdout, argumenty za `--` dojdou do `main` K/N. Pokus je časově omezený na 2 h; při neúspěchu varianta B (XCTest, kap. 0.3).

### 3.3 Když kontrakt na zařízení selže

| Příčina | Poznání | Postup |
|---|---|---|
| nástroj (podpis, instalace, spuštění, −34018) | test se nespustí nebo hlásí chybu entitlements | opravit nástroj (C0), PRODUKCE stojí |
| zamčený telefon | −25308 mimo krok K5 | opakovat odemčený, zapsat |
| chyba trezoru (selhaný kontrakt) | konkrétní test selže | **brána B-iOS-1 neprošla**; samostatné `fix/ios-trezor-…` (koder opus, kontrolor-eet, bezpecak), pokud jde, s testem, který chybu ukáže i na simulátoru; pak znovu celý kontrakt |
| rozdíl jen na zařízení (např. atributy, chování po restartu) | simulátor projde, iPhone ne | totéž + zápis do `52` kap. 13 jako ověřený fakt |

## 4. Profil podpisu, `get-task-allow` a pruh (Q1, `52` Q13, P5)

### 4.1 Čtení `embedded.mobileprovision`

- Soubor `NSBundle.mainBundle.pathForResource("embedded", "mobileprovision")`. Je to CMS SignedData (DER) s plistem uvnitř [neověřeno: XML plist, definitní délky].
- **Parser CMS v `SC/prostredi/ObsahCms.kt`** (čistý Kotlin, testy na JVM): `ContentInfo` (OID `1.2.840.113549.1.7.2`) → `SignedData` → `encapContentInfo` (OID `…7.1`) → `[0] OCTET STRING` (primitivní i složený). Jen definitní délky, hloubka ≤ 8, délka ≤ zbytek, soubor ≤ 512 KiB [D]; cokoli jiného → `null`. Podpis CMS se neověřuje (soubor je uvnitř podepsaného balíku a hodnota slouží k blokaci jen směrem fail-closed).
- **Plist v `SI/prostredi/ProfilPodpisuIos.kt`:** `NSPropertyListSerialization`; čte `ExpirationDate`, `Entitlements.get-task-allow`, `TeamIdentifier[0]`, přítomnost `ProvisionedDevices` / `ProvisionsAllDevices`. Do logu jen druh, datum konce, `get-task-allow` a druh chyby; **nikdy UDID zařízení, Team ID ani certifikáty**.

```kotlin
// SC/prostredi/ProfilPodpisu.kt
sealed interface ProfilPodpisu {
    data object Chybi : ProfilPodpisu                                   // App Store / TestFlight (N17)
    data class Nacteny(val konecS: Long?, val getTaskAllow: Boolean?, val druh: DruhProfilu) : ProfilPodpisu
    data class Necitelny(val duvod: DuvodNecitelnosti) : ProfilPodpisu  // CMS, plist, I/O, velikost
}
enum class DruhProfilu { VYVOJOVY, AD_HOC, ENTERPRISE, NEZNAMY }
// VstupyPojistky(…, profil: ProfilPodpisu? = null)   – Android null; iOS čte vstupyPojistky()
```

Testy: syntetické vzorky CMS (vytvořené jednorázově `openssl cms -sign -nodetach -outform DER` s jednorázovým klíčem, commitnuté jako bajty v testu; **žádný skutečný profil do repa**, nese UDID a Team ID), složený OCTET STRING, BER s neurčitou délkou → `null`, oříznutý soubor, 512 KiB + 1, plist bez `Entitlements` → `getTaskAllow = null`.

### 4.2 Typ instalace a TestFlight

- `Chybi` + účtenka `sandboxReceipt` = TestFlight [neověřeno]; `Chybi` jinak = App Store. Slouží jen k varování Q7, ne k bezpečnosti.
- Konec platnosti: vývojový profil `ExpirationDate`; TestFlight `PokladnaSestavenoS + 90 dní` (Q7 A); App Store žádný.

### 4.3 Pravidla pojistky (Q1 A)

| # | Binárka | ID | Profil | Výsledek |
|---|---|---|---|---|
| 1 | debug | `….debug` | cokoli | `Povoleno(PLAYGROUND)` (pruh konce profilu, Q6) |
| 2 | release | `cz.ok3nko.pokladna` | `Chybi` | `Povoleno(PRODUKCE)` |
| 3 | release | `cz.ok3nko.pokladna` | `Nacteny(getTaskAllow = false)` | `Povoleno(PRODUKCE)` (Ad Hoc; nepoužíváme, ale neblokujeme) |
| 4 | release | `cz.ok3nko.pokladna` | `Nacteny(getTaskAllow = true)` | **`Zablokovano` P7 `VYVOJOVY_PODPIS`** |
| 5 | release | `cz.ok3nko.pokladna` | `Necitelny`, nebo `getTaskAllow == null` | **`Zablokovano` P8 `PROFIL_NECITELNY`** (fail-closed, `52` N5) |
| – | ostatní | | | beze změny `27` kap. 3 |

- Pořadí: po stávajících P1–P6 (`27` kap. 3), tedy jen v řádku 2 dnešní tabulky.
- Blokace = stávající `ChybaProstrediScreen` (`27` kap. 2.5), DB ani Keychain se nedotkne. Text u P7: „Tato instalace je vývojová (spuštěná z Xcode). Ostrá evidence v ní neběží, aby ji nešlo ladit. Nainstalujte Pokladnu znovu z aplikace TestFlight, data zůstanou.“ U P8: „Nepodařilo se ověřit, odkud je aplikace nainstalovaná. Nainstalujte ji znovu z aplikace TestFlight.“
- **Pozor:** blokace nastane i nad existující produkční DB s čekajícími tržbami (Release z Xcode přes TestFlight, kap. 2.2). Text proto připomíná, že se tržby neodesílají a lhůta běží (stávající bod `27` kap. 2.5).
- CI: `kontrola-prostredi.sh` rozšířit o čtení profilu jen v adaptéru `VstupyPojistky.ios.kt` / `ProfilPodpisuIos.kt` (vzor P5) [D].

### 4.4 Varianta B / C (pokud autor zůstane u `52` Q12 B)

- Řádky 4 a 5 → `Povoleno(PRODUKCE)` + `UpozorneniPodpisu(konecS | null)`.
- Pruh nad pruhy EET v Prodeji (trvale): „Vývojový podpis: platí do 2. 1. 2027 14:32“; při `null` „Vývojový podpis: konec platnosti nezjištěn, obnovte podpis do 7 dnů od instalace“.
- Od 48 h (Q6 A): výrazná barva a text „Podpis brzy vyprší. Připojte iPhone k Macu a nainstalujte Pokladnu znovu z Xcode, jinak se aplikace nespustí a tržby se nebudou odesílat.“ Oznámení `eet-podpis-48/24/2` s pevným termínem (`UNCalendarNotificationTrigger`), zadávají se při každém startu (stejný termín → nic, vzor `52` kap. 4.6).
- **Kód s ADP:** jedna konstanta `BLOKOVAT_VYVOJOVY_PODPIS_IOS` (`SI/prostredi/`), dnes podle Q1; při B `false`, při přechodu na TestFlight PR ji přepne na `true`. Hlídá ji stejná CI kontrola jako `PRODUKCE_POVOLENA_IOS`.
- Pruh a oznámení konce platnosti se při Q1 A použijí jen pro Debug a pro TestFlight (90 dní). V Debug jen pruh, bez oznámení [D].

### 4.5 P5 a C7

- Q1 A: P5 (`27`) a C7 (`52` kap. 3.3) se pro PRODUKCI **uzavřou** blokací P7. Zbývá Debug (PG), přijato jako dnes. Do `27` P5 a `SECURITY.md` (kap. 13.1).
- Q1 B/C: zbytkové riziko C7 a P5 přijaté autorem 23. 12. (`52` kap. 0.0) platí dál. Detekce připojeného debuggeru (`P_TRACED`) se nenavrhuje: autor riziko přijal a Run z Xcode debugger připojuje vždy.

## 5. Přechod z Personal Team na placený tým

### 5.1 Fakta a rizika

| Co | Důsledek | Jistota |
|---|---|---|
| prefix App ID = Team ID; výchozí přístupová skupina Keychainu `TEAMID.bundleID` | jiný tým = jiná skupina: **klíč certifikátu, metadata certifikátu (`…eet.<P>`), značka a stav řady (`…trezor.<P>`) jsou pro novou instalaci neviditelné** | známé (`52` kap. 6.2) |
| instalace přes aplikaci s jiným `application-identifier` | iOS ji odmítne, aplikaci je nutné nejdřív smazat → **DB, logy, profil tiskárny zmizí** | [neověřeno] |
| staré položky Keychainu | zůstanou v telefonu nedostupné (sirotci); smaže je až „Smazat obsah a nastavení“ | [neověřeno] (N8) |
| ID `cz.ok3nko.pokladna` | **zaregistrované v placeném týmu** (autor 25. 12. 2026, explicitní, bez capabilities) | ověřeno autorem |
| ID `cz.ok3nko.pokladna.debug` | zatím nezaregistrované; založí ho automatický podpis Xcode po načtení týmu, případně ručně. Kdyby ho blokoval Personal Team („není dostupné“), zastavit a rozhodnout s autorem, ID neměnit (`13`) | [neověřeno] (N21) |
| název v App Store Connect | „Stánková pokladna“ (založeno); `CFBundleDisplayName` zůstává „Pokladna“ / „TEST Pokladna“ | hotovo |

**Capabilities App ID: žádné nejsou potřeba** (stav autora je správný):

| Capability | Potřeba | Proč |
|---|---|---|
| Keychain Sharing | **ne** | jen výchozí skupina `TEAMID.bundleID`; sdílená skupina by spojila Debug a Release (`27` kap. 2.4, `52` kap. 2.2); `check-bundle-id.sh` ji v C3 zakáže |
| Background Modes | **ne na úrovni App ID** | je to jen klíč `UIBackgroundModes` v Info.plist (`fetch`, `processing`, už v `main`, hlídá `kontrola-bgtask.sh`); v portálu se nezapíná [neověřeno, ověří první build] |
| Push Notifications | ne | jen místní oznámení (`UNUserNotificationCenter`), bez entitlementu |
| Data Protection | ne | ochrana souborů kódem (`52` Q10 A) |
| App Groups, Associated Domains, iCloud | ne | nic se nesdílí ani nesynchronizuje |

Kdyby Xcode při automatickém podpisu capability přidal (vznikl by soubor `.entitlements` nebo změna `project.pbxproj`), je to chyba; C3 to zachytí kontrolou entitlements archivu.

### 5.2 Q8 A – přechod před ostrými daty (doporučeno)

| Aplikace | Data | Postup | Duplicitní `porad_cis` |
|---|---|---|---|
| Release PT | žádná DB (PRODUKCE zakázaná, „Evidence neběží“) | ověřit v Diagnostice ladicí aplikace nebo `devicectl` výpisem kontejneru, že DB není; smazat | nehrozí (žádné ostré číslo) |
| Debug PT (PG) | PG tržby, fronta PG, log, PG certifikát | nic nedosílat (PG nemá právní hodnotu); smazat | nehrozí (Z = 0, PG se do PRODUKCE nikdy neodesílá, R22) |
| Debug placený tým | nová | instalace z Xcode, onboarding PG, import PG `.p12` | – |
| Release placený tým | nová | jen z TestFlightu (C3), produkční onboarding až s C4 | první Z čisté (trezor prázdný, otázka onboardingu) |

### 5.3 Varianta s ostrými daty (jen při Q1 B, Q8 C)

1. Doslat vše: fronta bez `CEKA`, `ODMITNUTA` vyřešené podle `26` D1.
2. Od teď na starém telefonu (staré instalaci) **neprodávat**.
3. Export CSV roku a aplikační záloha (`41`, `53`), uložit mimo telefon (Soubory, Mac).
4. Smazat aplikaci.
5. Nainstalovat z placeného týmu (TestFlight), **obnova ze zálohy** (`43`): `obnova.ceka_volba` vynutí nové Z, vyloučená Z z DB zálohy a z `trezor=` manifestu. Nový trezor je prázdný (staré položky jsou nedostupné), proto je záloha jediný úplný zdroj.
6. Import `.p12` znovu (klíč ze staré skupiny je nedostupný; `53` kap. 0.1: po obnově se klíč stejně nepoužije).
7. Bez zálohy: onboarding PRODUKCE, „Používali jste aplikaci dříve? Ano“ + poslední číslo účtenky a použitá Z (`25` kap. 6.2). Duplicitu tak hlídá jen obsluha.

### 5.4 Návod (znění do `11`/návodu pro autora)

> **Přechod na placený vývojářský účet Apple.** Aplikace podepsaná jiným týmem nevidí klíč certifikátu ani údaje o číselné řadě z předchozí instalace a iPhone ji přes starou instalaci nenainstaluje. Postup: (1) v placeném účtu musí existovat ID aplikace `cz.ok3nko.pokladna` (bez dalších schopností) a `cz.ok3nko.pokladna.debug` (založí ho Xcode); v Xcode přihlaste placený tým; (2) dokud nemáte ostrou evidenci na iPhonu, obě aplikace smažte (testovací data playgroundu nemají význam); (3) nainstalujte znovu a znovu importujte certifikát. Máte-li už na iPhonu ostré tržby: nejdřív vše odešlete, přestaňte prodávat, uložte zálohu mimo telefon, aplikaci smažte, nainstalujte novou a **obnovte zálohu**. Aplikace pak zvolí nové číslo zařízení, aby se čísla účtenek neopakovala.

### 5.5 Kroky do prvního buildu z TestFlightu

| # | Krok | Kdo | Stav |
|---|---|---|---|
| 1 | App ID `cz.ok3nko.pokladna`, záznam „Stánková pokladna“ v App Store Connect | autor | **hotovo** |
| 2 | Xcode › Settings › Accounts: přihlásit Apple ID, načíst placený tým; Team ID do `Config.local.xcconfig` (Q9), **ne** do `Config.xcconfig` ani do `project.pbxproj` | autor | čeká |
| 3 | přechod Debug na placený tým podle Q8 A (kap. 5.2): smazat obě aplikace PT, Run Debug → automatický podpis založí `….debug` a vývojový profil; PG onboarding, import PG `.p12` | autor + řídicí session | čeká |
| 4 | C1 v `main` (pojistka P7/P8), aby první build z TestFlightu blokoval Release z Xcode | koder | čeká |
| 5 | C3: `PrivacyInfo.xcprivacy` (důvody API: časové značky souborů, volné místo, případně další podle symbolů binárky včetně knihoven), `ITSAppUsesNonExemptEncryption` (Q10), `PokladnaSestavenoS` (Q7), skript archivace a exportu, kontrola entitlements archivu | koder, bezpecak | čeká |
| 6 | číslo buildu: `CFBundleVersion = MARKETING_VERSION` (`Config.xcconfig:22-23`), každé nahrání = nový PATCH v `version.properties` (`21`) | řídicí session | – |
| 7 | **štítek soukromí** v App Store Connect (App Privacy): „Data Not Collected“ (Q14 A); URL zásad soukromí = webová verze `PRIVACY.md`. Vyplnit už teď, i když interní TestFlight ho nevyžaduje [neověřeno] | autor | čeká |
| 8 | archiv, nahrání, odpověď na šifrování (pokud nevyřeší Q10), skupina interních testerů (jen autor) | řídicí session + autor | čeká |
| 9 | instalace z TestFlightu na iPhone; **PRODUKCE ještě zakázaná** (`PRODUKCE_POVOLENA_IOS = false`); brány B-iOS-5 a B-iOS-9 (N17: profil chybí, `get-task-allow` ne, Xcode Release → P7) | autor | čeká |
| 10 | ostatní brány kap. 8.1, pak C4 a druhý build z TestFlightu s PRODUKCÍ; první ostrý test (`39`) | všichni | čeká |

Metadata obchodu (popis, snímky, kategorie, věkové hodnocení) pro interní TestFlight potřeba nejsou [neověřeno]; patří k vydání do App Storu (`21`). **Soulad štítku s `PRIVACY.md`:** každá změna, která by poslala data mimo telefon jinam než k FS nebo tam, kam je pošle uživatel, musí změnit oba texty zároveň. Přidat do checklistu vydání v `21`.

## 6. Q22 – odesílání při zamčeném telefonu

### 6.1 Vrstvy (v `main` z PR B, `52` kap. 4)

R27 (doslání po přijatém prodeji) · dávka při otevření a návratu · `beginBackgroundTask` při odchodu · `BGAppRefreshTask` 25 s · `BGProcessingTask` se sítí · znovunaplánování bez DB (K1) · oznámení 2 h, R7 24 h, „lhůta končí“ 40 h · pruh „pozadí omezené“ a karta · přepínač „Nezhasínat displej, dokud čekají tržby“ (hlídaný, 60 min, výchozí vypnuto, `52` kap. 4.6a). PR C přidává jen texty a potvrzení (Q11) a zapne oznámení (C4).

### 6.2 Onboarding PRODUKCE na iPhonu (Q11 A)

V kroku Odpovědnost pod stávající kartou (`strings_pozadi.xml`):

> **Odesílání na iPhonu.** iPhone neumožňuje aplikacím spolehlivě pracovat na pozadí. Pokladna odešle čekající tržby při dalším prodeji, při otevření a krátce po opuštění aplikace. Zákon vyžaduje doslat tržbu bez zbytečného odkladu po obnovení spojení, nejpozději do 48 hodin. Po výpadku signálu proto Pokladnu otevřete. Upozorní vás po 2 a 24 hodinách a před koncem lhůty.
>
> ☐ Rozumím. Po výpadku signálu Pokladnu otevřu, aby se tržby odeslaly.

Bez zaškrtnutí nejde pokračovat; zaškrtnutí se zapíše do auditu onboardingu jako ostatní potvrzení (bez změny schématu, `ZMENA_POKLADNY` detail `;ios_pozadi=1`) [D, rozhodne koder s kontrolorem-eet].

### 6.3 README (oddíl „iPhone“)

> **Omezení na iPhonu.** iOS aplikacím nezaručuje práci na pozadí. Pokladna odešle čekající tržby hned při dalším prodeji, při otevření a krátce po odchodu z aplikace; na pozadí to zkouší, ale systém to může odložit o hodiny. Zákon vyžaduje doslat tržbu bez zbytečného odkladu po obnovení spojení, nejpozději do 48 hodin. Po výpadku signálu proto Pokladnu otevřete, nezavírejte ji švihnutím a nechte zapnutou Aktualizaci na pozadí. Aplikace upozorní po 2 a 24 hodinách a před koncem lhůty. Verze pro iPhone se instaluje přes TestFlight; build platí 90 dní, aktualizujte ho včas.

### 6.4 `PRIVACY.md` (cs a en, oddíl o uložení dat)

> Na iPhonu je soukromý klíč certifikátu, jeho veřejná část (s DIČ) a stav číselné řady uložen v Keychainu jen pro toto zařízení. Tyto položky mohou zůstat v telefonu i po odinstalaci aplikace a jsou součástí šifrované zálohy iPhonu, kterou lze obnovit jen do téhož telefonu. Databáze tržeb se do zálohy iPhonu neukládá. Místní oznámení vytváří aplikace v telefonu, neobsahují částky ani čísla účtenek a nikam se neposílají.

> On iPhone, the certificate's private key, its public part (with your tax ID) and the receipt numbering state are stored in the Keychain for this device only. They may remain on the phone after the app is uninstalled and are included in an encrypted iPhone backup, which can only be restored to the same phone. The sales database is not included in the iPhone backup. Local notifications are created on the phone, contain no amounts or receipt numbers and are not sent anywhere.

Akce „odebrat certifikát“ v aplikaci není (kap. 1), text ji proto nedoporučuje [ODCHYLKA `52` checklist C, B10]. Zda ji přidat, je mimo PR C (přidal by se mazací tok do Keychainu).

### 6.5 `26` D12 a `04` kap. 7.1

- **`26` D12 – § 20 / 48 h na iPhonu.** Zdroj: § 19–20 ZoET; omezení iOS (`52` kap. 4.1). Rozhodnutí (autor 23. 12. 2026, Q22 A): přijmout zbytkové riziko se zmírněním (vrstvy kap. 6.1, povinné potvrzení v onboardingu). Riziko při jiném výkladu FS: doslání po 48 h u dlouho zamčeného telefonu bez otevření aplikace; sankce § 23/§ 24 dopadá na poplatníka. Dopad na kód: žádný nový. Kdy se vrátit: nové API iOS pro práci na pozadí, výklad FS, stížnost uživatele.
- **`04` kap. 7.1:** „**iPhone a § 20:** iOS nedovoluje spolehlivé odesílání na pozadí; ‚bezodkladně‘ splní aplikace jen při otevření, dalším prodeji a krátce po odchodu. Zbytkové riziko přijato se zmírněním (`26` D12, `52` Q22).“

## 7. Návrat ke stavu ze zálohy iPhonu (`52` kap. 2.5, Q4)

### 7.1 Co iOS přenáší [neověřeno, N18–N21]

| Cesta | DB (vyloučená ze zálohy) | Keychain `…ThisDeviceOnly` | Aplikace |
|---|---|---|---|
| šifrovaná záloha (iCloud, Mac šifrovaně) → **tentýž** iPhone | ne | **ano, ve stavu ze zálohy** | z App Storu / TestFlightu znovu; z Xcode ne |
| nešifrovaná záloha Mac → tentýž iPhone | ne | ne | totéž |
| záloha → **jiný** iPhone, Rychlý start | ne | ne | totéž |
| přímý přenos zařízení | ne (`24` K11r) | ne | totéž |
| odinstalace a instalace | pryč | zůstává (N8) | – |

### 7.2 Kombinace DB × trezor

| # | DB | Trezor | Krok 7 (`24` kap. 4) | Duplicita? | Pravidlo |
|---|---|---|---|---|---|
| 1 | aktuální | aktuální | ř. 6 | ne | – |
| 2 | **nová** | **starý** (obnova iPhonu, tentýž telefon) | ř. 4 `NOVA_DB` (cizí značka) | **ano**: Z poprvé použité po záloze trezor nezná a `nactiVolbuZ` ho může nabídnout | **R-Z1** |
| 3 | nová | aktuální (přeinstalace bez obnovy) | ř. 4 | ne (trezor zná vše) | R-Z1 jen potvrzení navíc |
| 4 | nová | chybí (nový iPhone, nešifrovaná záloha, jiný tým) | ř. 7 | ano, pokud obsluha odpoví „Ne“ | povinná otázka (`25` kap. 6.2), jako Android |
| 5 | ze zálohy aplikace (`43`) | aktuální | `OBNOVA` | ne (nové Z, vyloučení z DB, manifestu a trezoru) | beze změny |
| 6 | ze zálohy aplikace | starý | `OBNOVA` | ano jen pro Z poprvé použité po obou zálohách | **R-Z1** (cizí značka) |
| 7 | ze zálohy aplikace | chybí (nový iPhone, jiný tým) | `OBNOVA` | totéž | **R-Z1** (chybějící značka; dnešní neúplnost platí jen pro nedostupný trezor, ne prázdný); návod: zálohu dělat těsně před přechodem (kap. 5.3) |
| 8 | **stará DB ze zálohy iPhonu** | starý | ř. 6 (značka sedí) | **ano**: řada pokračuje od stavu zálohy | **R-Z2**: nesmí nastat (DB vždy vyloučena) |
| 9 | aktuální (přenos souborů) | chybí | ř. 10 `ZNACKA_CHYBI` | ne (nové Z) | beze změny |

### 7.3 Pravidla

- **R-Z1 (Q4 (b)):** `ZarizeniTrezor.muzeVratitStarsiStav: Boolean` (aditivní člen, výchozí `false`; iOS `true`). Při `NOVA_DB` s `CIZI_ZNACKA` (ř. 3, 4) a při `OBNOVA` s cizí nebo chybějící značkou v PRODUKCI přidá `nactiVolbuZ` `Neuplnost.TrezorMuzeBytStary`. Neúplná volba: Z se nenavrhne, `potvrzeniNeuplne` povinné, audit `;neuplna=1;duvod=TREZOR_ZE_ZALOHY`. Text: „Telefon mohl být obnoven ze zálohy, takže aplikace nemusí znát všechna dříve použitá čísla zařízení. Zadejte poslední číslo účtenky z tohoto telefonu nebo dříve použitá čísla zařízení, nebo výslovně potvrďte volbu.“ Pozn.: `zalozeno` → ř. 4 je i běžná přeinstalace (ř. 3 tabulky), proto se potvrzení objeví i tam; přijatelné, je to vzácné.
- **R-Z2:** DB nikdy do zálohy iPhonu. Dnes `OchranaSouboruIos.zajistiSoubory` po každém otevření (`52` kap. 5.2). Nově [D]: když vyloučení ze zálohy po opravě stále neplatí, v PRODUKCI kritické upozornění (ne blokace) místo jen Diagnostiky. Brána B-iOS-5 (iCloud „Pokladna ≈ 0 kB“ na buildu z TestFlightu).
- **R-Z3:** obnova aplikační zálohy beze změny (`43`).
- **R-Z4:** přechod mezi týmy jen podle kap. 5.
- **Srovnání s Androidem:** `allowBackup=false` a `dataExtractionRules` vylučují vše a trezor je soubor v `noBackupFilesDir` (`24` K6), systém tedy starý stav nikdy nevrátí. Android má jen případy 1, 4, 5, 9; R-Z1 se ho netýká (`muzeVratitStarsiStav = false`).
- **Testy (C2):** `VolbaZTest` (JVM, fake trezor s příznakem): ř. 3/4 → neúplná, bez návrhu Z; `OBNOVA` s cizí značkou → neúplná; Android fake (`false`) → beze změny; audit `duvod=TREZOR_ZE_ZALOHY`. Na simulátoru `IosZarizeniTrezor.muzeVratitStarsiStav == true`. UI text v `PrvniKonfiguraceTest`.

## 8. Ruční brány a zapnutí PRODUKCE

### 8.1 Brány (Q12 A)

| ID | Co | Jak / kde | Blokuje |
|---|---|---|---|
| B-iOS-1 | kontrakt trezoru na iPhonu (kap. 3), běh 1 + 2 | `T/ios/kontrakt-zarizeni.sh`, řídicí session | **ano** [MERGE C4] |
| B-iOS-2 | S2–S4 (import, podpis, POK), S9 (HTTP/1.1) | postup kap. 9, Debug PG | ano |
| B-iOS-3 | S10: skutečné TLS, proxy s uživatelskou CA odmítnuta (R-8) | postup, dočasný profil s návodem na odebrání | ano |
| B-iOS-4 | B-2 na iPhonu: v PG log „podpis odpovědi ověřen“ u každého POK; `iosSimulatorArm64Test` s vektory `OdpovediFsVektoryTest` lokálně zelené; vektory obsahují produkční odpověď (`39`) [neověřeno] | postup + lokální testy | ano |
| B-iOS-5 | ochrana souborů a vyloučení ze zálohy (`52` kroky 3, 4) **na buildu z TestFlightu** | postup | ano |
| B-iOS-6 | Keychain: restart, před prvním odemčením (`52` kroky 2, 9) | postup | ano |
| B-iOS-7 | pozadí: BGTask, S8, vypršení, síť, pozadí omezené, displej (`52` kroky 5–11, 15, 16) | postup | ano |
| B-iOS-8 | `fullfsync` změřen a rozhodnut (`52` Q21, `16` O4): ztráta potvrzeného zápisu po výpadku napájení by vrátila řadu a vedla na duplicitní `porad_cis` | měřicí větev, řídicí session | ano |
| B-iOS-9 | pojistka: Debug PG, Xcode Release → P7, TestFlight → `Povoleno(PRODUKCE)` + N17 (profil chybí), `codesign` entitlements (`52` kap. 6.4) | build C3 | ano |
| B-iOS-10 | záloha a obnova na iPhonu (`53` 11.3), mimo jiné kvůli kap. 5.3 a 7 | postup | ano |
| B-iOS-11 | tisk BLE (ověřeno 25. 12., #189) | – | ne, zápis |
| B-iOS-12 | Q4 (C2) a Q11 v `main`; zápis `26` D12, `04` kap. 7.1 | review | ano |
| B-iOS-13 | pád a hodiny (`52` kroky 12, 13) | postup | ne, zápis |

Po C4: **první ostrý test na iPhonu** podle `39` (jedna tržba, POK, ověřený podpis, export) – akceptace, ne brána merge. Výsledek do `09`.

### 8.2 Promítnutí do kódu (Q5 A)

- `PRODUKCE_POVOLENA_IOS` (`SI/di/PlatformaPozadi.ios.kt`) zůstává `private const val`. Mění se jen v PR C4; popis PR obsahuje tabulku bran s odkazy na řádky `09`.
- Uživatel ji neobejde: je to literál v podepsané binárce, žádné nastavení, soubor ani vzdálený příznak. Obejít ji jde jen úpravou zdroje a vlastním podpisem, tedy jiným týmem, jinou skupinou Keychainu a bez certifikátu (stejně jako `27` kap. 2.2 bod 1).
- CI (`kontrola-prostredi.sh`, samotest): `PRODUKCE_POVOLENA_IOS` a `BLOKOVAT_VYVOJOVY_PODPIS_IOS` definované právě jednou, jen v určeném souboru, jako `const val` s literálem `true`/`false`; jinde jen čtení [D].
- Nezávislé vrstvy zůstávají: pojistka (P7/P8), `RelaceDb` (`produkcePovolena`), B-2 v `eet`, oddělené DB (R22).

## 9. Rozhraní s ručním postupem

`/tmp/pokladna/ios-overeni/postup.md` připravuje jiná session; zatím je jen zadání. Pro PR C musí postup:

1. U každého kroku uvést **ID brány** z kap. 8.1 (`B-iOS-n`) a krok `52` kap. 12 / `53` kap. 11, který pokrývá.
2. Uvést **build**: commit, konfigurace (Debug / TestFlight), tým (Personal / placený). Výsledky Personal Team platí jen pro brány, které na týmu nezávisí (B-iOS-2, 3, 4, 7, 11, 13); B-iOS-1, 5, 6, 9, 10 se opakují na placeném týmu (Q8 A).
3. Kroky na buildu z TestFlightu (B-iOS-5, 9) označit zvlášť, protože čekají na C3.
4. Výsledek vracet ve tvaru řádku pro `09`.

**Zápis do `09`** (nová kapitola „13. iPhone před PRODUKCÍ“):

```text
| Brána | Krok | Datum | Build (commit, konfigurace, tým) | Výsledek | Poznámka (řádek Diagnostiky / logu) |
| B-iOS-6 | 52/2 | 2026-12-27 | abc1234, Debug, placený | OK | klíč REF, značka nalezena po restartu |
```

Brána je odškrtnutá, když jsou všechny její řádky `OK` na správném buildu. Stav vede řídicí session v kap. 8.1 tohoto dokumentu a v `12`.

## 10. Rozdělení na PR, testy, CI

### 10.1 PR

| PR | Větev | Obsah | Závisí na | Koder | Agenti |
|---|---|---|---|---|---|
| C0 | `test/ios-kontrakt-zarizeni` | `T/ios/kontrakt-zarizeni.sh`, `T/ios/kontrakt/` (pomocný projekt), testy běhu 1/2 se strážemi, `.gitignore` `build/ios-kontrakt/` | – | sonnet (skript), testy opus | bezpecak (podpis, Keychain), tester |
| C1 | `feat/ios-profil-podpisu` | `ObsahCms`, `ProfilPodpisu`, vstup pojistky, P7/P8, pruh a oznámení konce (Q6, Q7 jen kód Debug a TestFlight), CI | – | sonnet | bezpecak, oponent, tester |
| C2 | `feat/ios-volba-z-zaloha` | R-Z1 (`muzeVratitStarsiStav`, `Neuplnost.TrezorMuzeBytStary`, text), R-Z2 upozornění | – | **opus** (číselná řada) | kontrolor-eet, oponent, bezpecak, tester (opus) |
| C3 | `feat/ios-testflight` | `Config.local.xcconfig` (Q9), `PrivacyInfo.xcprivacy` (`52` kap. 10.1 ř. 9), `ITSAppUsesNonExemptEncryption` (Q10), `PokladnaSestavenoS` (Q7), archivace a export, `check-bundle-id.sh` entitlements, kontrola `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace` (`52` B7), symboly pádu (dSYM, `52` kap. 18 bod 5) | C1, ADP, App ID (kap. 5.1) | sonnet | bezpecak (povinně: CI, podpis), oponent |
| C4 | `feat/ios-produkce` | `PRODUKCE_POVOLENA_IOS = true`, Q11, Q13, `README`, `PRIVACY.md`, `SECURITY.md`, `27`, `26`, `04`, `12` | C0–C3, brány kap. 8.1 | sonnet | bezpecak, kontrolor-eet, oponent |

C0, C1 a C2 jsou nezávislé (každé ve vlastním worktree). C3 až po C1 (pojistka musí v prvním TestFlight buildu blokovat Xcode). První TestFlight build z C3 má PRODUKCI ještě zakázanou; slouží pro B-iOS-5 a B-iOS-9 (N17).

### 10.2 Testy

- **JVM:** `ObsahCmsTest` (kap. 4.1), pravidla pojistky v `OvereneProstrediTest` (řádky kap. 4.3, obě hodnoty `BLOKOVAT_…`), `VolbaZTest` (R-Z1).
- **Simulátor:** `ProfilPodpisuIosTest` (plist ze syntetického CMS; simulátor profil nemá → `Chybi`), `PlatformaPozadiIosTest` (C4: `true`, PRODUKCE v `povolene`), `IosZarizeniTrezor.muzeVratitStarsiStav`, `GrafTrasIosTest`.
- **Zařízení:** kontrakt (C0), brány kap. 8.1, první ostrý test.
- **Před každým PR:** `tools/claude/gradle.sh :core:jvmTest :shared:testAndroidHostTest :eet:jvmTest :core:iosSimulatorArm64Test :shared:iosSimulatorArm64Test :eet:iosSimulatorArm64Test --rerun` (iOS v CI vypnuté, výsledek do popisu PR), `:androidApp:assembleDebug`, Xcode build pro simulátor, všechny `tools/ci/kontrola-*.sh` včetně `--samotest`.

### 10.3 CI

| Skript | Změna | PR |
|---|---|---|
| `kontrola-prostredi.sh` | čtení profilu jen v adaptéru; konstanty `PRODUKCE_POVOLENA_IOS`, `BLOKOVAT_VYVOJOVY_PODPIS_IOS` jedno místo, literál | C1, C4 |
| `check-bundle-id.sh` | entitlements archivu: žádné `get-task-allow = true`, žádný `*` v `keychain-access-groups`, bez App Group; `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace` chybí | C3 |
| `kontrola-klice.sh` | beze změny (kontrakt používá jen testovací pomoc, která je mimo produkční zdroje) | – |
| nové `T/ios/kontrakt-zarizeni.sh` | jen lokálně (iPhone), ne CI | C0 |

Allowlisty CI mění jen autor; změny výše předloží PR k jeho souhlasu.

## 11. Rizika

| Riziko | Dopad | Opatření |
|---|---|---|
| App ID `cz.ok3nko.pokladna.debug` nejde v placeném týmu založit (Release už založené) | Debug na placeném týmu nejde, ověření kap. 9 jen na PT | kap. 5.1, rozhodne autor |
| štítek soukromí neodpovídá `PRIVACY.md` | nepravdivé prohlášení v obchodě | Q14, kap. 5.5 krok 7, checklist `21` |
| TestFlight build vyprší (90 dní) | aplikace se nespustí, § 20 | Q6, Q7, návod |
| Release z Xcode přes TestFlight na produkčním telefonu | P7 zablokuje odesílání | text P7, návod kap. 2.2 |
| kontrakt na zařízení nejde spustit (Q2 A) | zdržení C0 | záloha Q2 B |
| obnova iPhonu ze zálohy | duplicitní `porad_cis` | R-Z1, R-Z2 |
| DB se přesto dostane do zálohy | duplicita (kap. 7.2 ř. 8) | R-Z2, B-iOS-5 |
| `embedded.mobileprovision` v TestFlightu přece je s `get-task-allow` | PRODUKCE z TestFlightu blokovaná (fail-closed) | B-iOS-9 na buildu z C3 před C4 |
| sirotčí položky Keychainu po změně týmu | DIČ a CN zůstanou v telefonu | `PRIVACY.md` kap. 6.4, „Smazat obsah a nastavení“ |
| přechod s ostrými daty bez zálohy (Q1 B) | duplicita hlídá jen obsluha | kap. 5.3, doporučeno Q1 A |

## 12. Neověřená fakta

Navazuje na `52` kap. 13 (N1–N17).

| # | Fakt | Jak ověřit |
|---|---|---|
| N17 | TestFlight a App Store build nemají `embedded.mobileprovision` ani `get-task-allow` | B-iOS-9 na buildu z C3 |
| N18 | šifrovaná záloha vrací položky `ThisDeviceOnly` jen do téhož telefonu, nešifrovaná je neobsahuje | dokumentace Apple (Platform Security); bez destruktivního testu |
| N19 | aplikace z Xcode se po obnově iPhonu znovu nenainstaluje, z TestFlightu ano | dokumentace / zkušenost, nedestruktivně neověřitelné |
| N20 | instalace s jiným `application-identifier` přes existující aplikaci selže | při přechodu (kap. 5.2), před smazáním zkusit |
| N21 | Personal Team blokuje registraci stejného ID v placeném týmu | pro `cz.ok3nko.pokladna` ne (zaregistrováno 25. 12.); `….debug` při kroku 5.5/3 |
| N27 | Background Modes nevyžadují capability App ID, stačí Info.plist; interní TestFlight nevyžaduje štítek soukromí ani metadata | první build (kap. 5.5) |
| N22 | `embedded.mobileprovision` má XML plist a definitní délky DER | C1, vzorek z vlastní instalace jen lokálně (necommitovat) |
| N23 | testovací binárka K/N běží jako aplikace bez `UIApplicationMain`; `devicectl --console` předá stdout a argumenty | C0, pokus 2 h |
| N24 | vývojový profil placeného týmu platí 1 rok | C3 |
| N25 | interní testování TestFlightu nepotřebuje posouzení Apple | C3 |
| N26 | účtenka `sandboxReceipt` rozliší TestFlight | C1 (jen pro varování, Q7) |

## 13. Dopady na dokumenty

### 13.1 Ostatní dokumenty

| Dokument | Změna | Kdy |
|---|---|---|
| `00` | řádek `54` | hotovo |
| `12` „iOS release“ | PR C0–C4 s odkazem na `54`; ř. 165 (ADP) rozepsat podle kap. 5.1; brány kap. 8.1 | po schválení |
| `27` P5, kap. 2.3, 3 | P7/P8, vstup profilu, Q1; P5 pro PRODUKCI uzavřeno (Q1 A) | C1 |
| `24` kap. 2.2 | `muzeVratitStarsiStav`, R-Z1 | C2 |
| `25` kap. 6.2 | `Neuplnost.TrezorMuzeBytStary` | C2 |
| `26` | D12 (kap. 6.5) | C4 |
| `04` kap. 7.1 | bod iPhone a § 20 | C4 |
| `09` | kap. 13 „iPhone před PRODUKCÍ“ (kap. 9), kontrakt, první ostrý test | po ověření |
| `11` | kontrakt na zařízení, `Config.local.xcconfig`, návod kap. 5.4 a 2.2 | C0, C3 |
| `21` | iOS: archivace, TestFlight, 90 dní, App ID bez capabilities, záznam „Stánková pokladna“, štítek soukromí „Data Not Collected“ a jeho soulad s `PRIVACY.md` v checklistu vydání | C3 |
| `31` kap. 4.3 | C7 pro PRODUKCI uzavřeno (Q1 A) | C1 |
| `32` kap. 3.7 | kontrakt na iPhonu splněn (odkaz `09`) | po B-iOS-1 |
| `SECURITY.md` | PRODUKCE na iPhonu jen z TestFlightu / App Storu, P7/P8, Keychain podle týmu | C4 |
| `PRIVACY.md` (cs, en, web) | kap. 6.4 | C4 |
| README | kap. 6.3, ř. 17 („verze pro iPhone zatím vydaná není“) a ř. 46 (Team) | C4 |

### 13.2 Místa k úpravě v `52`

| Místo | Dnes | Úprava |
|---|---|---|
| kap. 0.0, Q12 B, Q13 | PRODUKCE s Personal Team, pruh místo blokace | doplnit „25. 12.: autor má ADP, znovu předloženo v `54` Q1“ a po rozhodnutí výsledek |
| kap. 0 bod 6 | „PR C až s ADP a v něm blokace“ | odkaz na `54` kap. 4.3 podle Q1 |
| kap. 0 bod 9 | „C (PRODUKCE; jen po Q12 a Q22)“ | „C0–C4 podle `54` kap. 10.1“ |
| kap. 2.4, poslední řádek a ř. „změna týmu“ | „Ostrá data proto nezakládat na Personal Team (Q12 A)“, „[neověřeno]“ | odkaz na `54` kap. 5 |
| kap. 2.5, druhá odrážka | „Před PR C rozhodne autor: (a)/(b)“ | „rozhodnuto v `54` Q4“ + kap. 7 |
| kap. 3.3, druhá odrážka | „PR C ho uzavře blokací“ | podle `54` Q1 (A: uzavře P7; B: přijato) |
| kap. 6.3 | „(Q12 A, Q13 A)“, `get-task-allow` → blokace s ADP | nahradit odkazem na `54` kap. 4.3–4.5 |
| kap. 11, řádek C a „Checklist PR C“ | jedno PR, závisí na „ADP, Q12, Q22“ | odkaz na `54` kap. 10.1; body checklistu převzaté do C0–C4 označit „→ `54`“ |
| kap. 11 checklist C, B10 | „doporučit odebrat certifikát (ověřit, že akce existuje)“ | akce neexistuje, text `54` kap. 6.4 |
| kap. 12 bod 10 | „doručení se ověří v PR C“ | brána B-iOS-7 po C4 (oznámení jen PRODUKCE) |
| kap. 13 N12, N17 | neověřeno, „s ADP“ / „PR C“ | odkaz na `54` kap. 12 (N17, N20, N21) |
| kap. 14, řádky `27` P5 a `SECURITY.md` | „PR C blokuje při `get-task-allow`“ | podle `54` Q1 |
