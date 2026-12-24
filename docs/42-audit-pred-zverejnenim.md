# 42 – Audit před zveřejněním

**Stav k 19. 12. 2026**, `main` na #116. Jen čtení kódu, konfigurace a webu; nic se neopravovalo ani nespouštělo na zařízení.

Audit počítá jako s hotovým: QR v PRODUKCI (#117), uzávěrka a export CSV (`40`), vytvoření zálohy (návrh `41`). Obnova ze zálohy k datu auditu hotová nebyla, v `main` je od 20. 12. 2026 (#133, #137, #138).

## 1. Verdikt

- **A) Vlastní ostrý provoz (instalace APK přímo do telefonu, „sideload“): ANO, ale až po obnově ze zálohy** (rozhodnutí autora, kap. 1a), i kdyby se tím posunul termín 1. 1. 2027. Jádro je hotové a v produkci ověřené. Kromě obnovy zbývá 5 drobných úkolů, hlavně na straně autora (kap. 3).
- **B) Zveřejnění pro cizí stánkaře: ZATÍM NE.** Bez certifikátu FS se do aplikace nedostane ani recenzent Googlu, ani většina testerů. Chybí také účtenka, kontakt na podporu a návod. Povinné čekání u Googlu trvá kolem 4 týdnů od chvíle, kdy testuje dvanáctý člověk (kap. 6).

**Obnova ze zálohy:** audit ji za podmínku nepovažoval, pokud aplikace jasně řekne, že obnovu zatím neumí. Autor ji pro A podmínkou udělal; pro B zůstává otázka 4 otevřená.

**Velikost práce:** S = jedno malé PR nebo úkol na jedno posezení · M = jedno větší PR s návrhem a testy · L = víc PR.

## 1a. Rozhodnutí autora (19. 12. 2026)

1. **Vlastní provoz začne až s celou obnovou ze zálohy**, včetně doslání neodeslaných tržeb ze zálohy i z odložené databáze (poškozená DB, kterou aplikace uložila stranou). Platí i za cenu termínu 1. 1. 2027. Po každé uzávěrce aplikace nabídne zálohu. → A6
2. **Zkušební režim (otázka 1): realizuje se** v samostatné session „Testovací režim“ (autor své dřívější odložení téhož dne změnil). **Google Play (otázka 2): ANO, od začátku produkce.** Cílem je aplikace pro lidi, ne jen pro autora. Účet Play Console existuje, zbývá dokončit jeho nastavení. Příprava B proto běží souběžně s A, ne až po ní (kap. 9).
3. **Odmítnutá tržba (`26` D1, otázka 3): stejné číslo dokladu, opravená data.** Udělá se po obnově, do té doby platí ruční postup z kap. 3.
4. **Účtenka v aplikaci (B2) přijde po obnově.** Vlastní provoz začne s papírovým blokem. Tisk účtenky se vrací (autor 22. 12. 2026, `47`).
5. **Podpora jen přes GitHub.** E-mail pro Google Play autor založil (19. 12. 2026): `pokladna@ok3nko.cz`. V zásadách soukromí a v aplikaci je uvedený jen pro osobní údaje, podpora na něm není. Texty musí varovat, ať nikdo nevkládá do veřejného issue EIČ, log ani doklady (B3, kap. 7).
6. **Probíhá** (session „Výměna certifikátu“): výměna certifikátu kdykoli, oprava evidenční jednotky a ID pokladny v Nastavení, žádost o oznámení.

Otevřené zůstávají otázky 4 (jen pro B), 5 a 6.

## 2. Spolehlivost: co se stane, když…

| Situace | Dnešní chování | Závěr |
|---|---|---|
| Celý den bez signálu | Tržba se uloží dřív, než se odešle. Po obnovení sítě se došle i po zavření aplikace (na Motorole do 1–1,5 min, `32` ruční ověření, scénáře 3–5) | v pořádku |
| Vybitý telefon, restart | Stejný mechanismus, plán přežije restart. Přímo restart s čekající tržbou **neověřen** (`32`, scénář 7; `12`:115) | A5 |
| Výrobce telefonu aplikaci „uspí“ nebo ji uživatel vynuceně ukončí | Nic se neodešle, dokud aplikaci někdo neotevře. Přijaté riziko (`32` Q8), uživateli ho ale nikde neříkáme | A2, B-D4 |
| Aktualizace s daty | Před migrací vzniká snímek DB, migrace se ověřují v CI. Schéma v1 je od #116 vydané, **skutečná migrace ale ještě žádná neproběhla** | A1; první migrace s B-D2 |
| Ztracený telefon | Potvrzené tržby má FS. **Neodeslané jsou ztracené**, dokud nejde obnovit záloha. Ztrátu je třeba bez zbytečného odkladu **oznámit správci daně a zneplatnit certifikát** v DIS+ (`06` kap. 5.7). Na novém telefonu: nové založení, nové číslo zařízení Z, nový certifikát | A6; tržby od poslední zálohy chrání jen včasné odeslání |
| Výměna telefonu | Odeslat frontu, exportovat CSV, na novém telefonu založit znovu. Historie a předvolby se nepřenesou | vyřeší A6, popsat v návodu (B6) |
| Certifikát vypršel | Prodej běží dál, tržby čekají a po importu nového certifikátu se odešlou. Předem aplikace neupozorní a v Nastavení není výměna (kap. 4, B-D3). Od `49` (22. 12. 2026, #145) upozorní 30 a 7 dní předem | výměna v Nastavení hotová (#123); u autora až v prosinci 2027 |
| FS tržbu odmítne (kódy 2, 3, 6, 7) | Výrazné upozornění a „Zařadit znovu“ se stejnými daty. Oprava dat **neexistuje** (`26` D1) | A4, B5 |
| Plné úložiště | Uložené tržby zůstanou, nový prodej skončí chybou, že tržba nevznikla. U QR mohl zákazník už zaplatit: uvolnit místo a stisknout „Zaplaceno“ znovu. Hláška neříká, že došlo místo | stačí návod (B6) |
| FS vymění certifikát, kterým podepisuje odpovědi (dnešní končí 8. 6. 2027) | **Od stejné vydávající CA: nic se nestane**, aplikace věří CA a údajům GFŘ, ne konkrétnímu certifikátu (`KontrolaCertifikatuFs.kt`). **Od jiné vydávající CA:** aplikace zná jen `I.CA Public CA/RSA 06/2022` (`KotvyFs.kt:39`), takže tržby u FS evidované budou, ale povede je jako čekající až do aktualizace (`37` kap. 6.6) | riziko nízké: dnešní CA platí do 17. 6. 2032 a I.CA k 19. 12. 2026 [žádnou novější toho druhu](https://www.ica.cz/korenove-certifikaty) neuvádí; hlídat jen změnu CA (kap. 3 DOBRÉ, B10) |

## 3. A) Vlastní provoz

### NUTNÉ

| # | Co | Proč | Kdo | Vel. | Stav a doklad |
|---|---|---|---|---|---|
| A1 | Vydat další verzi (QR, uzávěrka, export, záloha **a obnova**) a nainstalovat ji **přes** v0.1.0, **nikdy neodinstalovat**. Pak zkontrolovat, že obě testovací tržby jsou v Historii. Předtím posunout `MIN_CAS_KODU_S` (`21` kap. 8 bod 11) | Odinstalace smaže databázi i klíč. Je to první aktualizace nad skutečnými daty | vývoj připraví, autor vydá a nainstaluje | S | v0.1.0 je na Motorole (`39` kap. 8), postup `21` kap. 8 |
| A2 | V nastavení telefonu ručně povolit aplikaci **oznámení** a zrušit **omezení baterie** | Aplikace o oznámení nikdy nepožádá, takže Android 13+ upozornění „tržby čekají přes 24 h“ neukáže | autor | S | jen manifest `androidApp/src/main/AndroidManifest.xml:10`; žádost v aplikaci probíhá (kap. 1a bod 6), pak zbude jen baterie |
| A3 | Nachystat náhradní postup: `.p12` s heslem mimo telefon, **papírový blok na účtenky**, postup při ztrátě telefonu (oznámit správci daně, zneplatnit certifikát) | Tlačítko „Účtenka (brzy)“ nic nedělá, zákazník si ale o doklad říct může. Bez `.p12` nejde pokladnu založit jinde | autor | S | `PotvrzeniObsah.kt:152`, `06` kap. 5.7 |
| A4 | Náprava odmítnuté tržby (`26` D1): mít po ruce ruční postup pod tabulkou | Odmítnutá tržba není zaevidovaná a podle našeho výkladu pro ni neplatí lhůta 48 h. Pro A postup stačí, kód je až B-D2 | autor | S | **rozhodnuto 19. 12. 2026**: stejné číslo, opravená data; zbývá potvrdit ruční postup s daňovým poradcem |
| A5 | Zkušební den s testovací aplikací (PLAYGROUND) na Motorole: prodeje v letadlovém režimu, **restart telefonu s čekající tržbou**, uzávěrka, export, záloha | Jediný neověřený krok řetězu „tržba se neztratí“; celý den v kuse aplikaci ještě nikdo nepoužil | autor | S | `12`:115 a `12`:147 |
| A6 | **Celá obnova ze zálohy**: převzetí dat, doslání neodeslaných tržeb ze zálohy i z odložené databáze, nabídka zálohy po každé uzávěrce | Rozhodnutí autora (kap. 1a bod 1): bez obnovy by tržby neodeslané ze ztraceného telefonu nešlo doslat | vývoj | L | návrh `41` vzniká; požadavky `16` kap. 6.6.2, `06` kap. 5.7 |

**Pořadí:** A6 → A5 (včetně zkoušky obnovy) → A1 → A2; A3 a A4 kdykoli předtím. Kdyby autor prodával dřív, než bude A6 hotová, musí tržby od 1. 1. 2027 evidovat jinak, například v MOJE eet (aplikace FS).

**Prozatímní postup u odmítnuté tržby** (návrh, potvrdit s daňovým poradcem): kódy 2, 3 a 7 znamenají v praxi chybu aplikace, tedy aktualizovat a „Zařadit znovu“. Když to nepomůže, a u kódu 6 po opravě EIČ, zaevidovat stejnou částku jako nový prodej a k původnímu číslu dokladu si poznamenat důvod. Postup zůstává platný, dokud oprava není (`46`, odloženo); EIČ s chybným součtem se už uložit nedá, kód 6 tedy hrozí jen u starší pokladny.

### DOBRÉ

| Co | Proč | Kdo | Vel. |
|---|---|---|---|
| Po 1. 1. zkontrolovat v DIS+ (portál FS) obě testovací tržby, po prvním prodejním dnu porovnat DIS+ s exportem | Jediné nezávislé ověření, že evidence sedí; dřív to portál neumožní (`39` kap. 8) | autor | S |
| Každý večer: fronta prázdná, uzávěrka; export nebo záloha mimo telefon | Omezí ztrátu při krádeži na jeden den | autor | S |
| Zkusit QR ještě v jedné až dvou bankách | Zatím ověřeno v jedné (`34`, #117) | autor | S |
| Na jaře 2027 zkontrolovat, zda FS nepřechází na jinou vydávající CA | Dnešní certifikát FS končí 8. 6. 2027. Obnova od stejné CA nevadí, při jiné CA je potřeba aktualizace (kap. 2) | autor | S |
| Poznamenat si konec platnosti certifikátu (366 dní od vydání) | Aplikace upozorní jen při importu (`SpravaCertifikatuImpl.kt:215`); od `49` (#145) i v Prodeji, Stavu EET a Nastavení | autor | S |

### POČKÁ

Účtenka v aplikaci (po obnově, do té doby papírový blok), PIN, tisk, kombinovaná platba, zmenšení kódu. Google Play vlastní provoz nepodmiňuje, připravuje se ale souběžně (kap. 9).

## 4. B) Zveřejnění pro cizí stánkaře

### NUTNÉ

| # | Co | Proč | Kdo | Vel. | Stav a doklad |
|---|---|---|---|---|---|
| B1 | **Zkušební režim v release**: vyzkoušet prodej bez certifikátu, vlastní databáze, trvalý pruh TEST, nic se neodesílá | Vydaná verze bez produkčního certifikátu nepustí dál než k importu. Google vyžaduje funkční přístup pro recenzenta odkudkoli a zakazuje dávat mu údaje skutečného uživatele ([15748846](https://support.google.com/googleplay/android-developer/answer/15748846)). Bez něj by 12 testerů muselo mít vlastní certifikát a každý test by byl skutečná evidence | rozhodnutí autor, vývoj | M–L, upřesní návrh | `strings_u10.xml:17–18`. **Naráží na `13` bod 3 a R22** (v release se v playgroundu neprodává, `OvereneProstredi.kt:42–60`) → otázka 1, **rozhodnuto, probíhá** (kap. 1a bod 2); `13` a R22 je třeba upravit zároveň s ním. Schéma se měnit nemusí, pokud použije databázi PLAYGROUND v plném režimu bez odesílání |
| B2 | **Účtenka v aplikaci** (U5): zobrazit a sdílet PDF | Na žádost ji prodejce musí vydat. Dvě nefunkční tlačítka „brzy“ působí nedodělaně na uživatele i recenzenta; zároveň odstranit texty „(další verze)“ (`strings.xml:58, 73`) | vývoj | M | **po obnově ze zálohy** (kap. 1a bod 4), bez tisku; model a PDF hotové (#73), v UI jen `PotvrzeniObsah.kt:152`, `DetailObsah.kt:542` |
| B3 | **Obrazovka O aplikaci**: verze, odkaz na podporu na GitHubu **s varováním „do veřejného issue nevkládejte EIČ, log ani doklady“**, zásady ochrany soukromí, licence knihoven, „není produkt FS“ | Aplikace na mnoha místech radí „pošlete log podpoře“, ale **nikde neříká komu**. S podporou jen na GitHubu by ho lidé vložili veřejně, proto je třeba tyto texty i šablonu issue (`chyba.md:24`, dnes si o log říká) přepsat. Odkaz na zásady musí být i uvnitř aplikace ([10144311](https://support.google.com/googleplay/android-developer/answer/10144311)). Licence použitých knihoven vyžadují přiložit jejich text | vývoj | S–M | Nastavení má jen předvolby, prodejce, limit a test (`NastaveniObsah.kt`); rozhodnuto už v `13` bod 21 |
| B4 | **Požádat o oznámení** při prvním spuštění a vysvětlit proč | Cizí uživatel si je sám nezapne a o neodeslaných tržbách se nedozví | vývoj | S | **probíhá** (kap. 1a bod 6); viz A2 |
| B5 | **Postup u odmítnuté tržby** popsaný v návodu | U cizího uživatele autor není po ruce a pokuta hrozí jemu (§ 24, `04` kap. 4.1). Oprava přímo v aplikaci je B-D2: odmítnutí je málo pravděpodobné, protože data kontroluje aplikace předem a EIČ se bere z certifikátu | autor | S | `26` D1 |
| B6 | **Texty pro veřejnost**: README, PRIVACY, návod (certifikát z DIS+, první nastavení, konec dne, plné úložiště, ztráta telefonu včetně oznámení správci daně, odmítnutá tržba) | README tvrdí „ověřovací prototypy“ a „není určeno k provozu“; PRIVACY slibuje tisk a obnovu certifikátu u CA EET, které ve vydané verzi nejsou. Zásady musí odpovídat skutečnosti, Google je čte | vývoj, autor schválí | S–M | návod a stránka zásad **hotové na webu** (#119); zbývá `README.md:8, 11, 32`, `PRIVACY.md:21–22, 34` a její přepis `web/soukromi.html`, `chyba.md:24` (odkazuje na neexistující „Nastavení → Export logu“) |
| B7 | **Několik týdnů vlastního provozu** s kontrolou proti DIS+ | Až do 1. 1. 2027 nejde evidenci v DIS+ porovnat. Cizí lidé nemají být první, kdo najde rozdíl | autor | S | `12`:140, `12`:147 |
| B8 | **Účet Google Play, prohlášení o obchodníkovi, uzavřený test, formuláře, grafika** | Bez toho aplikace v obchodě nebude; nepravdivé prohlášení může vést k pozastavení účtu | autor, podklady vývoj | M | kap. 6 |
| B9 | **Název**: ověřit ochranné známky v databázích ÚPV a TMview a shodu v obchodech | Po zveřejnění se název mění těžko | autor | S | `12`:91; zatím jen hledání vyhledávačem |
| B10 | **Dvě kontroly před vydáním**: zda aplikace zná vydávající CA certifikátu FS a jednorázový test podvrženého certifikátu v síti (R-8) | Přechod FS na **jinou CA** by zastavil potvrzování všem najednou; obnova od stejné CA nevadí. Test R-8 je platná podmínka veřejného vydání (`37` kap. 13 bod 4) | vývoj, test autor | S | postup R-8 `09` kap. 8a, tabulka výsledků prázdná; kontrola certifikátu FS **chybí v checklistu `21`**, ač ji `37` kap. 6.6 předpokládá |

### DOBRÉ

| # | Co | Proč | Vel. |
|---|---|---|---|
| B-D1 | **Obnova ze zálohy** | Vznikne už kvůli A6; jestli je podmínkou i pro B, je otázka 4 | viz A6 |
| B-D2 | **Oprava odmítnuté tržby přímo v aplikaci** podle `26` D1 | Rozhodnuto: stejné číslo, opravená data, hned po obnově. Nahradí ruční postup. Schéma v1 je vydané, takže půjde o první skutečnou migraci: ověřit ji nad kopií reálných dat | L |
| B-D3 | Upozornění na **blížící se konec certifikátu** a výměna v Nastavení | Dnes jde nový certifikát nahrát až po vypršení, kdy už tržby čekají. Výměna kdykoli **hotová** (#123), upozornění předem nejpozději do podzimu 2027. **Upozornění hotové v #145, `feat/upozorneni-obsluze` (22. 12. 2026, `49`)** | S–M |
| B-D4 | Návod k úsporám baterie podle výrobce, upozornění po vynuceném ukončení | Agresivní správa baterie zastaví dosílání; slíbeno v `32` Q8 | S |
| B-D5 | **Zápis pádu do lokálního logu** – **hotovo v kódu 19. 12. 2026 pro Android** (`shared/…/log/ZachytPadu.kt`: čas, verze, druhy výjimek a místa v kódu, nikdy text výjimky; nezachytí nativní pád ani zamrznutí); **iPhone: PR D** (`ZachytPaduIos.kt`, `52` kap. 7 a 18) | Dřív se pád nikam nezapsal (v kódu nebyl žádný záchyt). Google ukáže pády jen u instalací z Play a jen od uživatelů, kteří sdílejí diagnostiku ([9859174](https://support.google.com/googleplay/android-developer/answer/9859174)). U APK z GitHubu se autor nedozví nic | S |
| B-D6 | Odebrat z vydané verze **oprávnění Bluetooth** | Tisk je odložený, oprávnění nemá využití a vyvolává otázky. **Hotovo v kódu 19. 12. 2026** (i z ladicí verze; kontrola M8 ho odmítne). **Vráceno s tiskem 22. 12. 2026** (`47`, PT2a; kontrola M8/M8b/M8c) | S |
| B-D7 | **Nouzový postup** při změně u FS: odebírat novinky FS pro vývojáře, umět rychle vydat opravu | Schválení aktualizace u Googlu může trvat dny, proto je potřeba vědět o změně předem | S |
| B-D8 | Jednou se poradit s **právníkem** (kap. 7) | Odpovědnost, status obchodníka, GDPR u podpory | S |
| B-D9 | Vyzkoušet **tablet**, největší písmo a čitelnost na slunci | Na displeji od 600 dp Android u cílového API 37 zámek na výšku ignoruje ([Android 17](https://developer.android.com/blog/posts/prepare-your-app-for-the-resizability-and-orientation-changes-in-android-17)), rozložení na šířku nikdo neviděl | S |
| B-D10 | **Zmenšení kódu** (nástroj R8) | Vypnuté (`androidApp/build.gradle.kts:127`). APK má 38 MB, z toho 37 MB kód. Aplikaci to nebrání, ale zapnutí může rozbít části, které testy nepokryjí: samostatné PR a nové kolo zkoušek na release | M |
| B-D11 | Zkusit QR v dalších bankách | Ověřeno v jedné | S |

### POČKÁ

PIN (hotový na větvi), tisk, kombinovaná platba QR + hotovost, ~~automatická obnova certifikátu~~ (nedělá se, autor 22. 12. 2026), roční mazání, podepisování v CI (`21` varianta C), oddělený upload klíč (nutný až s variantou C), `RESTRICTED_TLS`, hodiny se spánkem, F-Droid, iPhone.

## 5. Technika: co je v pořádku

| Oblast | Zjištění |
|---|---|
| Verze SDK | Cílové API 37; Play dnes vyžaduje 36 ([11926878](https://support.google.com/googleplay/android-developer/answer/11926878)). Nejstarší Android 12 (API 31) |
| Nativní knihovny 16 KB | Jediná `.so` (`libandroidx.graphics.path`) je v 64bitové ARM verzi zarovnaná na 16 KB, ověřeno v APK 0.1.0 |
| Velikost | APK 38 MB, AAB pro obchod 13,6 MB |
| Oprávnění | Internet, stav sítě, oznámení a běžná oprávnění plánovače úloh (WorkManager). Žádná poloha, úložiště ani kontakty. Zařízení v okolí (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` s `neverForLocation`) jen pro tisk účtenky (`47`) |
| Zabití procesu | Ověřeno na Motorole: `am kill`, zavření z přehledu, vynucené ukončení (`32`) |
| Databáze | Migrace ověřuje CI, snímek před migrací (`Snimkovac.kt:36`), otisk schématu v1 uložený jako vydaný (#116) |
| Přístupnost | Téma počítá s velkými tlačítky a kontrastem; čtečka obrazovky neprověřena. Play po nahrání nabízí automatický průchod s nálezy (pre-launch report; z paměti, neověřeno), stačí je projít |

## 6. Google Play krok za krokem

Ověřeno v oficiální nápovědě 19. 12. 2026, výjimky jsou v kap. 11. Číslo v odkazu je číslo článku nápovědy.

| Pojem | Co to je a proč ho potřebujete |
|---|---|
| **Play Console** | Webová správa vývojáře; tady se aplikace nahrává a vydává |
| **AAB** | Balíček pro obchod, ze kterého Google vyrobí APK na míru telefonu. `build-release.sh` ho už vytváří |
| **Play App Signing** | Aplikaci pro uživatele podepisuje Google vaším klíčem. Nahrajete **vlastní** klíč, aby šly aktualizace z Play i z GitHubu přes sebe |
| **PEPK** | Nástroj Googlu, který váš klíč pro nahrání zašifruje |
| **Uzavřený test** | Vydání jen pro pozvané lidi; u nového osobního účtu povinné |
| **Data safety** | Formulář, ze kterého obchod ukáže, jaká data aplikace posílá |
| **Postupné vydání** | Aktualizaci dostane nejdřív část lidí a jde zastavit. Vydanou verzi nejde vrátit, jen opravit vyšší |
| **Android vitals** | Přehled pádů v Play Console bez telemetrie v aplikaci |

### Začít hned (trvá dny až týdny a nečeká na vývoj)

Rozhodnuto (kap. 1a bod 2), body 1–5 jsou teď na autorovi.

1. **E-mail vývojáře** oddělený od soukromého: **založený**, `pokladna@ok3nko.cz` (jméno vývojáře a údaje pro obchod `21` kap. 4); v obchodě je veřejný ([10840893](https://support.google.com/googleplay/android-developer/answer/10840893)).
2. **Účet Play Console** – **existuje, dokončit nastavení** a zjistit, zda je osobní a založený po 13. 11. 2023 (jen pak platí povinný test v bodě 4): jednorázově 25 USD ([6112435](https://support.google.com/googleplay/android-developer/answer/6112435)), ověření totožnosti dokladem. Doporučený typ **osobní**. Firemní je povinný pro finanční produkty (banky, půjčky, krypto), pokladna v příkladech není ([13634885](https://support.google.com/googleplay/android-developer/answer/13634885)). Firemní vyžaduje číslo D-U-N-S (až 28 dní).
3. **Prohlášení, zda jste obchodník (trader)** podle evropského nařízení DSA: nové účty hned při založení. Obchodníkovi s osobním účtem se zveřejní **adresa a telefon** ([17594752](https://support.google.com/googleplay/android-developer/answer/17594752)). Viz kap. 7 bod 3.
4. **Sehnat aspoň 15 testerů** s Androidem 12+ a účtem Google. Požadavek je 12 přihlášených nepřetržitě 14 dní; kdo odejde, nepočítá se ([14151465](https://support.google.com/googleplay/android-developer/answer/14151465)).
5. **Název a ochranné známky** (B9).

### Až budou hotové B1, B3, B4 a B6

Na obnovu (A6) ani účtenku (B2) uzavřený test čekat nemusí: testeři pracují jen ve zkušebním režimu a obojí jim přijde aktualizací. Musí být hotové před žádostí o produkci.

6. Založit aplikaci: název (návrh „Stánková pokladna“), čeština, zdarma. Z placené na bezplatnou změnit jde, opačně ne *(z paměti, neověřeno)*.
7. **Podpis: zvolit nahrání vlastního klíče (PEPK)**, postup `21` kap. 4. Změnit ho jde jen před otevřeným testem nebo produkcí ([9842756](https://support.google.com/googleplay/android-developer/answer/9842756)). Když necháte Google vytvořit nový klíč, APK z GitHubu a verze z Play se vzájemně neaktualizují a přechod znamená **odinstalaci a ztrátu dat**.
8. Vyplnit část *App content*:

| Formulář | Návrh odpovědi |
|---|---|
| Zásady ochrany soukromí | veřejná webová stránka, ne PDF; povinné i bez sběru dat ([9859455](https://support.google.com/googleplay/android-developer/answer/9859455)) |
| Data safety | Opatrně **přiznat odesílání** (daňový identifikátor, údaje o tržbách) kvůli funkci aplikace, šifrovaně. „Collect“ je každý přenos mimo zařízení ([10787469](https://support.google.com/googleplay/android-developer/answer/10787469)). Zda předání FS spadá pod výjimku „zákonná povinnost“ u sdílení, Google výslovně neříká. **Tisk:** přenos do tiskárny, kterou si obsluha sama zvolí, jde na její pokyn a bez účasti vývojáře i třetí strany, podle našeho výkladu tedy nejde o „collection“ ani „sharing“; před vyplněním ověřit v nápovědě Play Console, při nejistotě uvést konzervativně (`47` kap. 10.7) |
| Finanční funkce | Povinné pro všechny; návrh „aplikace neposkytuje finanční funkce“: QR jen zobrazí, peníze nepřevádí ([13849271](https://support.google.com/googleplay/android-developer/answer/13849271)) |
| Vládní aplikace | ne |
| Přístup pro recenzenta | anglický návod ke zkušebnímu režimu (B1) |
| Reklamy, cílová skupina, hodnocení obsahu | bez reklam, dospělí, dotazník vyplnit podle pravdy |

9. **Stránka v obchodě**: krátký popis do 80 znaků, ikona 512 × 512, úvodní obrázek 1024 × 500, aspoň 4 snímky z telefonu s kratší stranou od 1080 px ([9866151](https://support.google.com/googleplay/android-developer/answer/9866151)). V popisu hned nahoře: **neoficiální aplikace, nezastupuje Finanční správu**, odkaz na eet.gov.cz ([9888077](https://support.google.com/googleplay/android-developer/answer/9888077)). Bez loga FS a státních symbolů.
10. **Interní test** (pár lidí, odkazem), pak **uzavřený test** 14 dní. Testeři musí aplikaci opravdu používat; Google se ptá na jejich zapojení a zpětnou vazbu. Průběžně si je zapisujte.
11. **Žádost o přístup k produkci**: obvykle do 7 dnů ([14151465](https://support.google.com/googleplay/android-developer/answer/14151465)), Google může test prodloužit.
12. **Produkce**: schválení až 7 dní, výjimečně déle ([6334282](https://support.google.com/googleplay/android-developer/answer/6334282)). Jen pro Českou republiku. Další verze postupně, např. 20 → 50 → 100 % ([6346149](https://support.google.com/googleplay/android-developer/answer/6346149)).

**Součet čekání:** 14 + 7 + 7 dní = asi 4 týdny od chvíle, kdy testuje dvanáctý člověk, bez vývoje a ověření účtu.

**Vydání na GitHubu:** přiložit APK ke stejné verzi se SHA-256 a otiskem klíče (`21` kap. 5). Nemá automatické aktualizace ani hlášení pádů, proto je vhodné jen jako doplněk. Google plánuje v roce 2027 celosvětově vyžadovat **ověření vývojáře i pro instalace mimo Play**; termín pro ČR zatím není. Klíč registrovaný přes Play App Signing se zaregistruje sám. Instalace přes ADB zůstává volná ([ověření vývojářů](https://developer.android.com/developer-verification)), provoz A tedy neohrozí.

**iPhone (výhled):** 99 USD ročně, testování přes TestFlight, stejná otázka obchodníka podle DSA ([Apple](https://developer.apple.com/programs/)). V kódu zbývá celá fáze „iOS release“ (`12`); produkce je na iOS vypnutá.

## 7. Právo a provoz

1. **Povinnost a pokuty podle zákona o evidenci tržeb míří na poplatníka** (§ 23, 24; `04` kap. 4.1). Zvláštní povinnost pro autora pokladního softwaru jsme v našem rozboru nenašli. **Potvrdit s právníkem.**
2. **Vyloučení záruky** je v licenci, README i při prvním nastavení. Jak daleko platí podle českého práva, zejména při hrubé nedbalosti, **má říct právník**. Stejně tak, zda a jak se na bezplatný open source jednotlivce vztahuje směrnice o odpovědnosti za výrobky (2024/2853) a nařízení o kybernetické odolnosti (CRA).
3. **Obchodník (DSA)**: rozhoduje, zda vývojář vydává aplikaci v rámci podnikání; Google jako znaky uvádí hlavně výdělečný účel a příjmy z aplikace. Posouzení patří **právníkovi**, dokument ho nepředjímá.
4. **GDPR**: aplikace autorovi nic neposílá. Jakmile ale někdo pošle **log nebo snímek na podporu**, zpracovává autor osobní údaje. Doplnit do PRIVACY: účel, doba uchování, smazání. Dnešní kontakt je veřejné issue (`PRIVACY.md:34`), proto musí PRIVACY, šablona issue, návod i aplikace **varovat: nevkládejte EIČ, log ani doklady**. Co tam někdo přesto vloží, hned skrýt nebo smazat.
5. **Zkratka EET**: v názvu ne (rozhodnuto, `12`:91), v popisu ano jako označení funkce.
6. **Podpora**: jen GitHub (kap. 1a bod 5) a uvedená obvyklá doba odpovědi. Nic víc neslibovat; je to projekt jednoho člověka. **Zbývá určit**, kudy má uživatel log poslat soukromě, když ho bude potřeba; veřejné issue to být nesmí.
7. **Chyba v evidenci u uživatele**: návod má říct pořadí: neprodávat znovu, podívat se do Historie, zařadit znovu nebo stornovat, zkontrolovat DIS+, pak podpora. Chyba ve vydané verzi: zastavit postupné vydání a vydat opravu s vyšším číslem.

**SECURITY.md** je v pořádku (soukromé hlášení, 7 dní). CONTRIBUTING.md také.

## 8. Otevřené položky, které už neplatí

| Položka | Proč ji vyřadit |
|---|---|
| `12`:33 S1–S5 jako brána pro Android | S1, S3, S4 hotové; S5 je tisk, odložený |
| `12`:97, `12`:102 historie, storno, vratka | v `main` (#104, #106, #109, #110) |
| `12`:116 konstanty B-2 `false` v každém vydání | nahrazeno otevřením brány (#111) a ostrým testem |
| `12`:116 a `37` kap. 13 bod 4: fyzický iPhone jako podmínka vydání | **navrženo vyřadit, zatím platí**: patří k vydání pro iOS, pro Android nemá význam → otázka 5 |
| `12`:115 produkční onboarding na skutečném telefonu | proběhl 19. 12.; klon a K1 kryjí testy, schválně je vyvolávat v produkci nedoporučuji |
| `12`:111 doplnění schématu v1 | hotové a od #116 vydané |
| `21` kap. 8 bod 12 (PR 5 bez PR 6) | obojí v `main` |
| Otevřená issues | žádná nejsou |

Z `21` kap. 8 dál platí hlavně: ruční kontrola APK a AAB skripty (bod 7) a posun `MIN_CAS_KODU_S` (bod 11; u v0.1.0 vynechán). Doplnit tam kontrolu certifikátu FS (B10).

## 9. Doporučené pořadí

Čekání u Googlu (asi 4 týdny) běží souběžně s vývojem, proto má uzavřený test začít co nejdřív.

| Krok | Vývoj | Autor |
|---|---|---|
| **1. Teď** | uzávěrka, export, záloha a **obnova (A6)**; zkušební režim (B1), výměna certifikátu a oznámení (B4); hned po nich **O aplikaci (B3) a texty (B6)**, s nimi drobnosti B-D5 a B-D6 | dokončit účet Play, prohlášení o obchodníkovi, testeři, známky (B9) |
| **2. Uzavřený test** (po B1, B3, B4, B6) | podklady pro obchod a formuláře; dál A6, potom účtenka (B2) a oprava odmítnuté tržby (B-D2) | nahrát verzi s **vlastním klíčem**, pozvat testery, 14 dní sbírat ohlasy |
| **3. Vlastní provoz** (po A6) | opravy z testu | A5 → A1 → A2, kontrola proti DIS+ (B7) |
| **4. Žádost o produkci** (po 14 dnech testu, A6, B2, B5, B10) | – | vyplnit žádost, čekat obvykle do 7 dnů |
| **5. Veřejné vydání** (když několik týdnů provozu sedí s DIS+, B7) | APK na GitHubu ve stejné verzi | postupně 20 → 50 → 100 % |

Potom zmenšení kódu a tablet, iPhone nakonec. Testery výslovně požádat, ať zůstanou ve zkušebním režimu: verze z obchodu umí i ostrý provoz a tržba zadaná s vlastním certifikátem je skutečná.

## 10. Otázky pro autora

Stav 19. 12. 2026: **1 rozhodnutá (zkušební režim vzniká), 2 rozhodnutá (a), 3 rozhodnutá (a), 4 otevřená jen pro B, 5 a 6 otevřené** (kap. 1a).

1. **Jak pustit do aplikace recenzenta Googlu a testery bez certifikátu FS?** Doporučeno: (a) zkušební režim v release s vlastní databází a pruhem TEST, nic neodesílá; mění R22 a `13` bod 3. (b) Jen testeři s vlastním certifikátem; hrozí zamítnutí a skutečné evidence. (c) Bez Google Play, jen APK na GitHubu.
2. **Kudy zveřejnit?** Doporučeno: (a) hlavně Google Play, APK na GitHubu až se stejnou produkční verzí. (b) Nejdřív GitHub pro pár známých stánkařů, Play potom; bez automatických aktualizací.
3. **Jak má jednou fungovat oprava odmítnuté tržby v aplikaci (`26` D1)?** Doporučeno: (a) stejné číslo dokladu, opravená data; do té doby ruční postup z kap. 3. (b) Nové číslo s vazbou na původní.
4. **Má být obnova ze zálohy podmínkou zveřejnění (B)?** Pro A rozhodnuto ano, takže při pořadí z kap. 9 bude hotová dřív. Doporučeno: (a) ne, kdyby se pořadí změnilo, stačí to jasně napsat. (b) Ano.
5. **Zmírnit podmínky z `37` kap. 13 bodu 4 pro Android?** Doporučeno: (a) iPhone vyřadit, test podvrženého certifikátu (R-8) udělat jednou před produkcí. (b) Vyřadit obojí. (c) Nechat obojí.
6. **Zůstane aplikace trvale zdarma, bez reklam a placené podpory?** Ovlivní prohlášení o obchodníkovi. Doporučeno: (a) ano, osobní účet. (b) Ne nebo nevím: počítat se zveřejněním adresy a telefonu.

## 11. Co nebylo ověřeno

- Nic se nespouštělo: testy, emulátor ani Motorola. Závěry o chování vycházejí z kódu a zapsaných výsledků.
- QR v produkci, uzávěrka, export a záloha byly brány jako hotové; návrh `41` v době auditu neexistoval.
- Seznam vydání na GitHubu (příkaz je v této session zakázaný); ověřený je jen tag `v0.1.0`.
- Google Play: délka ověření totožnosti, případné ověření telefonu vývojáře, přesné dotazníky obsahu, limity délky názvu a dlouhého popisu. Články 14151465, 15748846, 10144311, 6112435, 6346149 a 9859174 jsou částečně ověřené jen z výpisů vyhledávání nad nápovědou Google.
- Právní body v kap. 7: výklad CRA, směrnice 2024/2853 a její česká transpozice, platnost vyloučení záruky, status obchodníka.
- Ochranné známky a kolize názvu v obchodech.
- Čtečka obrazovky, tablet, telefony jiných výrobců než Motorola.
