# 42 – Audit před zveřejněním

**Stav k 19. 12. 2026**, `main` na #116. Jen čtení kódu, konfigurace a webu; nic se neopravovalo ani nespouštělo na zařízení.

Audit počítá jako s hotovým: QR v PRODUKCI (`feat/qr-v-produkci`), uzávěrka a export CSV (`40`), vytvoření zálohy (návrh `41`). Obnova ze zálohy hotová není.

## 1. Verdikt

- **A) Vlastní ostrý provoz od 1. 1. 2027 (instalace APK přímo do telefonu, „sideload“): ANO.** Jádro je hotové a v produkci ověřené. Zbývá 5 drobných úkolů, hlavně na straně autora (kap. 3).
- **B) Zveřejnění pro cizí stánkaře: ZATÍM NE.** Bez certifikátu FS se do aplikace nedostane ani recenzent Googlu, ani většina testerů. Chybí také účtenka, kontakt na podporu a návod. Povinné čekání u Googlu trvá kolem 4 týdnů od chvíle, kdy testuje dvanáctý člověk (kap. 6).

**Obnova ze zálohy:** A i B bez ní obstojí, když aplikace u zálohy jasně řekne, že ji zatím neumí obnovit (kap. 2, řádek Ztracený telefon). Má být hned další prací po zveřejnění.

**Velikost práce:** S = jedno malé PR nebo úkol na jedno posezení · M = jedno větší PR s návrhem a testy · L = víc PR.

## 2. Spolehlivost: co se stane, když…

| Situace | Dnešní chování | Závěr |
|---|---|---|
| Celý den bez signálu | Tržba se uloží dřív, než se odešle. Po obnovení sítě se došle i po zavření aplikace (na Motorole do 1–1,5 min, `32` ruční ověření, scénáře 3–5) | v pořádku |
| Vybitý telefon, restart | Stejný mechanismus, plán přežije restart. Přímo restart s čekající tržbou **neověřen** (`32`, scénář 7; `12`:115) | A5 |
| Výrobce telefonu aplikaci „uspí“ nebo ji uživatel vynuceně ukončí | Nic se neodešle, dokud aplikaci někdo neotevře. Přijaté riziko (`32` Q8), uživateli ho ale nikde neříkáme | A2, B-D4 |
| Aktualizace s daty | Před migrací vzniká snímek DB, migrace se ověřují v CI. Schéma v1 je od #116 vydané, **skutečná migrace ale ještě žádná neproběhla** | A1; první migrace s B-D2 |
| Ztracený telefon | Potvrzené tržby má FS. **Neodeslané jsou ztracené**, dokud nejde obnovit záloha. Ztrátu je třeba bez zbytečného odkladu **oznámit správci daně a zneplatnit certifikát** v DIS+ (`06` kap. 5.7). Na novém telefonu: nové založení, nové číslo zařízení Z, nový certifikát | přijatelné, když fronta bývá večer prázdná |
| Výměna telefonu | Odeslat frontu, exportovat CSV, na novém telefonu založit znovu. Historie a předvolby se nepřenesou | popsat v návodu (B6) |
| Certifikát vypršel | Prodej běží dál, tržby čekají a po importu nového certifikátu se odešlou. Předem aplikace neupozorní a v Nastavení není výměna (kap. 4, B-D3) | u autora až v prosinci 2027 |
| FS tržbu odmítne (kódy 2, 3, 6, 7) | Výrazné upozornění a „Zařadit znovu“ se stejnými daty. Oprava dat **neexistuje** (`26` D1) | A4, B5 |
| Plné úložiště | Uložené tržby zůstanou, nový prodej skončí chybou, že tržba nevznikla. U QR mohl zákazník už zaplatit: uvolnit místo a stisknout „Zaplaceno“ znovu. Hláška neříká, že došlo místo | stačí návod (B6) |
| FS vymění certifikát, kterým podepisuje odpovědi | **Nejpozději 6/2027** a může přijít nový vydavatel (`37` kap. 6.6). Aplikace zná jen jednoho (`KotvyFs.kt:39`). Tržby by u FS evidované byly, aplikace by je ale vedla jako čekající až do aktualizace, u všech uživatelů i u autora | hlídat od ledna (kap. 3 DOBRÉ, B10) |

## 3. A) Vlastní provoz od 1. 1. 2027

### NUTNÉ

| # | Co | Proč | Kdo | Vel. | Stav a doklad |
|---|---|---|---|---|---|
| A1 | Vydat další verzi (QR, uzávěrka, export, záloha) a nainstalovat ji **přes** v0.1.0, **nikdy neodinstalovat**. Pak zkontrolovat, že obě testovací tržby jsou v Historii. Předtím posunout `MIN_CAS_KODU_S` (`21` kap. 8 bod 11). Nestihne-li se záloha, vydat bez ní | Odinstalace smaže databázi i klíč. Je to první aktualizace nad skutečnými daty | vývoj připraví, autor vydá a nainstaluje | S | v0.1.0 je na Motorole (`39` kap. 8), postup `21` kap. 8 |
| A2 | V nastavení telefonu ručně povolit aplikaci **oznámení** a zrušit **omezení baterie** | Aplikace o oznámení nikdy nepožádá, takže Android 13+ upozornění „tržby čekají přes 24 h“ neukáže | autor | S | jen manifest `androidApp/src/main/AndroidManifest.xml:10`, žádost v kódu není |
| A3 | Nachystat náhradní postup: `.p12` s heslem mimo telefon, **papírový blok na účtenky**, postup při ztrátě telefonu (oznámit správci daně, zneplatnit certifikát) | Tlačítko „Účtenka (brzy)“ nic nedělá, zákazník si ale o doklad říct může. Bez `.p12` nejde pokladnu založit jinde | autor | S | `PotvrzeniObsah.kt:152`, `06` kap. 5.7 |
| A4 | Rozhodnout nápravu odmítnuté tržby (`26` D1) | Odmítnutá tržba není zaevidovaná a podle našeho výkladu pro ni neplatí lhůta 48 h. Pro A stačí rozhodnutí a postup pod tabulkou, kód je až B-D2 | autor | S | `12`:142, otevřené |
| A5 | Zkušební den s testovací aplikací (PLAYGROUND) na Motorole: prodeje v letadlovém režimu, **restart telefonu s čekající tržbou**, uzávěrka, export, záloha | Jediný neověřený krok řetězu „tržba se neztratí“; celý den v kuse aplikaci ještě nikdo nepoužil | autor | S | `12`:115 a `12`:147 |

**Pořadí:** A5 → A1 → A2; A3 a A4 kdykoli do konce roku.

**Prozatímní postup u odmítnuté tržby** (návrh, potvrdit s daňovým poradcem): kódy 2, 3 a 7 znamenají v praxi chybu aplikace, tedy aktualizovat a „Zařadit znovu“. Když to nepomůže, a u kódu 6 po opravě EIČ, zaevidovat stejnou částku jako nový prodej a k původnímu číslu dokladu si poznamenat důvod.

### DOBRÉ

| Co | Proč | Kdo | Vel. |
|---|---|---|---|
| Po 1. 1. zkontrolovat v DIS+ (portál FS) obě testovací tržby, po prvním prodejním dnu porovnat DIS+ s exportem | Jediné nezávislé ověření, že evidence sedí; dřív to portál neumožní (`39` kap. 8) | autor | S |
| Každý večer: fronta prázdná, uzávěrka; export nebo záloha mimo telefon | Omezí ztrátu při krádeži na jeden den | autor | S |
| Zkusit QR ještě v jedné až dvou bankách | Zatím ověřeno v jedné (`34` na větvi `feat/qr-v-produkci`) | autor | S |
| Jednou měsíčně zkontrolovat, zda FS neoznámila nový podpisový certifikát | Výměna nejpozději 6/2027, bez aktualizace tržby zůstanou „čekat“ (kap. 2) | autor | S |
| Poznamenat si konec platnosti certifikátu (366 dní od vydání) | Aplikace upozorní jen při importu (`SpravaCertifikatuImpl.kt:215`) | autor | S |

### POČKÁ

Obnova ze zálohy, účtenka v aplikaci, PIN, tisk, kombinovaná platba, zmenšení kódu, vše z Google Play.

## 4. B) Zveřejnění pro cizí stánkaře

### NUTNÉ

| # | Co | Proč | Kdo | Vel. | Stav a doklad |
|---|---|---|---|---|---|
| B1 | **Zkušební režim v release**: vyzkoušet prodej bez certifikátu, vlastní databáze, trvalý pruh TEST, nic se neodesílá | Vydaná verze bez produkčního certifikátu nepustí dál než k importu. Google vyžaduje funkční přístup pro recenzenta odkudkoli a zakazuje dávat mu údaje skutečného uživatele ([15748846](https://support.google.com/googleplay/android-developer/answer/15748846)). Bez něj by 12 testerů muselo mít vlastní certifikát a každý test by byl skutečná evidence | rozhodnutí autor, vývoj | M–L, upřesní návrh | `strings_u10.xml:17–18`. **Naráží na `13` bod 3 a R22** (v release se v playgroundu neprodává, `OvereneProstredi.kt:42–60`) → otázka 1. Schéma se měnit nemusí, pokud použije databázi PLAYGROUND v plném režimu bez odesílání |
| B2 | **Účtenka v aplikaci** (U5): zobrazit a sdílet PDF | Na žádost ji prodejce musí vydat. Dvě nefunkční tlačítka „brzy“ působí nedodělaně na uživatele i recenzenta; zároveň odstranit texty „(další verze)“ (`strings.xml:58, 73`) | vývoj | M | model a PDF hotové (#73), v UI jen `PotvrzeniObsah.kt:152`, `DetailObsah.kt:542` |
| B3 | **Obrazovka O aplikaci**: verze, kontakt na podporu, sdílení logu, zásady ochrany soukromí, licence knihoven, „není produkt FS“ | Aplikace na mnoha místech radí „pošlete log podpoře“, ale **nikde neříká komu**. Odkaz na zásady musí být i uvnitř aplikace ([10144311](https://support.google.com/googleplay/android-developer/answer/10144311)). Licence použitých knihoven vyžadují přiložit jejich text | vývoj; e-mail podpory založí autor | S–M | Nastavení má jen předvolby, prodejce, limit a test (`NastaveniObsah.kt`); rozhodnuto už v `13` bod 21 |
| B4 | **Požádat o oznámení** při prvním spuštění a vysvětlit proč | Cizí uživatel si je sám nezapne a o neodeslaných tržbách se nedozví | vývoj | S | viz A2; plánováno v `32` Q7 |
| B5 | **Postup u odmítnuté tržby** rozhodnutý (A4) a popsaný v návodu | U cizího uživatele autor není po ruce a pokuta hrozí jemu (§ 24, `04` kap. 4.1). Oprava přímo v aplikaci je B-D2: odmítnutí je málo pravděpodobné, protože data kontroluje aplikace předem a EIČ se bere z certifikátu | autor | S | `26` D1 |
| B6 | **Texty pro veřejnost**: README, PRIVACY, návod (certifikát z DIS+, první nastavení, konec dne, plné úložiště, ztráta telefonu včetně oznámení správci daně, odmítnutá tržba) | README tvrdí „ověřovací prototypy“ a „není určeno k provozu“; PRIVACY slibuje tisk a obnovu certifikátu u CA EET, které ve vydané verzi nejsou. Zásady musí odpovídat skutečnosti | vývoj, autor schválí | M | `README.md:8, 11, 32`; `PRIVACY.md:21–22, 34`; `chyba.md:24` odkazuje na neexistující „Nastavení → Export logu“ |
| B7 | **Několik týdnů vlastního provozu** s kontrolou proti DIS+ | Až do 1. 1. 2027 nejde evidenci v DIS+ porovnat. Cizí lidé nemají být první, kdo najde rozdíl | autor | S | `12`:140, `12`:147 |
| B8 | **Účet Google Play, prohlášení o obchodníkovi, uzavřený test, formuláře, grafika** | Bez toho aplikace v obchodě nebude; nepravdivé prohlášení může vést k pozastavení účtu | autor, podklady vývoj | M | kap. 6 |
| B9 | **Název**: ověřit ochranné známky v databázích ÚPV a TMview a shodu v obchodech | Po zveřejnění se název mění těžko | autor | S | `12`:91; zatím jen hledání vyhledávačem |
| B10 | **Dvě kontroly před vydáním**: platný vydavatel podpisového certifikátu FS a jednorázový test podvrženého certifikátu v síti (R-8) | Výměna u FS do 6/2027 zastaví potvrzování všem najednou. Test R-8 je platná podmínka veřejného vydání (`37` kap. 13 bod 4) | vývoj, test autor | S | postup R-8 `09` kap. 8a, tabulka výsledků prázdná; kontrola certifikátu FS **chybí v checklistu `21`**, ač ji `37` kap. 6.6 předpokládá |

### DOBRÉ

| # | Co | Proč | Vel. |
|---|---|---|---|
| B-D1 | **Obnova ze zálohy** | Záloha bez obnovy je jen archiv. Do té doby to musí říkat dialog zálohy i návod. Formát zálohy musí nést verzi, aby dnešní soubory šly později obnovit | L |
| B-D2 | **Oprava odmítnuté tržby přímo v aplikaci** podle `26` D1 | Nahradí ruční postup. Schéma v1 je vydané, takže půjde o první skutečnou migraci: ověřit ji nad kopií reálných dat | L |
| B-D3 | Upozornění na **blížící se konec certifikátu** a výměna v Nastavení | Dnes jde nový certifikát nahrát až po vypršení, kdy už tržby čekají. Nejpozději do podzimu 2027 | S–M |
| B-D4 | Návod k úsporám baterie podle výrobce, upozornění po vynuceném ukončení | Agresivní správa baterie zastaví dosílání; slíbeno v `32` Q8 | S |
| B-D5 | **Zápis pádu do lokálního logu** | Dnes se pád nikam nezapíše (v kódu není žádný záchyt). Google ukáže pády jen u instalací z Play a jen od uživatelů, kteří sdílejí diagnostiku ([9859174](https://support.google.com/googleplay/android-developer/answer/9859174)). U APK z GitHubu se autor nedozví nic | S |
| B-D6 | Odebrat z vydané verze **oprávnění Bluetooth** | Tisk je odložený, oprávnění nemá využití a vyvolává otázky | S |
| B-D7 | **Nouzový postup** při změně u FS: odebírat novinky FS pro vývojáře, umět rychle vydat opravu | Schválení aktualizace u Googlu může trvat dny, proto je potřeba vědět o změně předem | S |
| B-D8 | Jednou se poradit s **právníkem** (kap. 7) | Odpovědnost, status obchodníka, GDPR u podpory | S |
| B-D9 | Vyzkoušet **tablet**, největší písmo a čitelnost na slunci | Na displeji od 600 dp Android u cílového API 37 zámek na výšku ignoruje ([Android 17](https://developer.android.com/blog/posts/prepare-your-app-for-the-resizability-and-orientation-changes-in-android-17)), rozložení na šířku nikdo neviděl | S |
| B-D10 | **Zmenšení kódu** (nástroj R8) | Vypnuté (`androidApp/build.gradle.kts:127`). APK má 38 MB, z toho 37 MB kód. Aplikaci to nebrání, ale zapnutí může rozbít části, které testy nepokryjí: samostatné PR a nové kolo zkoušek na release | M |
| B-D11 | Zkusit QR v dalších bankách | Ověřeno v jedné | S |

### POČKÁ

PIN (hotový na větvi), tisk, kombinovaná platba QR + hotovost, automatická obnova certifikátu, roční mazání, podepisování v CI (`21` varianta C), oddělený upload klíč (nutný až s variantou C), `RESTRICTED_TLS`, hodiny se spánkem, F-Droid, iPhone.

## 5. Technika: co je v pořádku

| Oblast | Zjištění |
|---|---|
| Verze SDK | Cílové API 37; Play dnes vyžaduje 36 ([11926878](https://support.google.com/googleplay/android-developer/answer/11926878)). Nejstarší Android 12 (API 31) |
| Nativní knihovny 16 KB | Jediná `.so` (`libandroidx.graphics.path`) je v 64bitové ARM verzi zarovnaná na 16 KB, ověřeno v APK 0.1.0 |
| Velikost | APK 38 MB, AAB pro obchod 13,6 MB |
| Oprávnění | Internet, stav sítě, oznámení, Bluetooth (viz B-D6) a běžná oprávnění plánovače úloh (WorkManager). Žádná poloha, úložiště ani kontakty |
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

1. **E-mail pro podporu a vývojáře** oddělený od soukromého; e-mail vývojáře je v obchodě veřejný ([10840893](https://support.google.com/googleplay/android-developer/answer/10840893)).
2. **Účet Play Console**: jednorázově 25 USD ([6112435](https://support.google.com/googleplay/android-developer/answer/6112435)), ověření totožnosti dokladem. Doporučený typ **osobní**. Firemní je povinný pro finanční produkty (banky, půjčky, krypto), pokladna v příkladech není ([13634885](https://support.google.com/googleplay/android-developer/answer/13634885)). Firemní vyžaduje číslo D-U-N-S (až 28 dní).
3. **Prohlášení, zda jste obchodník (trader)** podle evropského nařízení DSA: nové účty hned při založení. Obchodníkovi s osobním účtem se zveřejní **adresa a telefon** ([17594752](https://support.google.com/googleplay/android-developer/answer/17594752)). Viz kap. 7 bod 3.
4. **Sehnat aspoň 15 testerů** s Androidem 12+ a účtem Google. Požadavek je 12 přihlášených nepřetržitě 14 dní; kdo odejde, nepočítá se ([14151465](https://support.google.com/googleplay/android-developer/answer/14151465)).
5. **Název a ochranné známky** (B9).

### Až budou hotové B1–B4 a B6

6. Založit aplikaci: název (návrh „Stánková pokladna“), čeština, zdarma. Z placené na bezplatnou změnit jde, opačně ne *(z paměti, neověřeno)*.
7. **Podpis: zvolit nahrání vlastního klíče (PEPK)**, postup `21` kap. 4. Změnit ho jde jen před otevřeným testem nebo produkcí ([9842756](https://support.google.com/googleplay/android-developer/answer/9842756)). Když necháte Google vytvořit nový klíč, APK z GitHubu a verze z Play se vzájemně neaktualizují a přechod znamená **odinstalaci a ztrátu dat**.
8. Vyplnit část *App content*:

| Formulář | Návrh odpovědi |
|---|---|
| Zásady ochrany soukromí | veřejná webová stránka, ne PDF; povinné i bez sběru dat ([9859455](https://support.google.com/googleplay/android-developer/answer/9859455)) |
| Data safety | Opatrně **přiznat odesílání** (daňový identifikátor, údaje o tržbách) kvůli funkci aplikace, šifrovaně. „Collect“ je každý přenos mimo zařízení ([10787469](https://support.google.com/googleplay/android-developer/answer/10787469)). Zda předání FS spadá pod výjimku „zákonná povinnost“ u sdílení, Google výslovně neříká |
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
4. **GDPR**: aplikace autorovi nic neposílá. Jakmile ale někdo pošle **log nebo snímek na podporu**, zpracovává autor osobní údaje. Doplnit do PRIVACY: účel, doba uchování, smazání. Kontakt nesmí být jen veřejné issue (`PRIVACY.md:34`), lidé by tam vkládali své údaje.
5. **Zkratka EET**: v názvu ne (rozhodnuto, `12`:91), v popisu ano jako označení funkce.
6. **Podpora**: jeden e-mail a uvedená obvyklá doba odpovědi. Nic víc neslibovat; je to projekt jednoho člověka.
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

1. **Do 31. 12.:** A1–A5. Souběžně účet pro vývojáře, e-mail, známky a testeři (kap. 6, body 1–5).
2. **Od 1. 1.:** vlastní provoz a kontrola DIS+ (B7). Vývoj: B4 + B3 → B2 → B1 → B6. Přidat drobnosti B-D5 a B-D6.
3. **Uzavřený test** 14 dní; během něj B10, B-D3 a podle času B-D2.
4. **Žádost o produkci**, postupné vydání, APK na GitHubu ve stejné verzi.
5. **Hned potom** obnova ze zálohy (B-D1), pak B-D2, zmenšení kódu a tablet. iPhone nakonec.

## 10. Otázky pro autora

1. **Jak pustit do aplikace recenzenta Googlu a testery bez certifikátu FS?** Doporučeno: (a) zkušební režim v release s vlastní databází a pruhem TEST, nic neodesílá; mění R22 a `13` bod 3. (b) Jen testeři s vlastním certifikátem; hrozí zamítnutí a skutečné evidence. (c) Bez Google Play, jen APK na GitHubu.
2. **Kudy zveřejnit?** Doporučeno: (a) hlavně Google Play, APK na GitHubu až se stejnou produkční verzí. (b) Nejdřív GitHub pro pár známých stánkařů, Play potom; bez automatických aktualizací.
3. **Jak má jednou fungovat oprava odmítnuté tržby v aplikaci (`26` D1)?** Doporučeno: (a) stejné číslo dokladu, opravená data; do té doby ruční postup z kap. 3. (b) Nové číslo s vazbou na původní.
4. **Má být obnova ze zálohy podmínkou zveřejnění?** Doporučeno: (a) ne, ale jasně to napsat a udělat ji hned potom. (b) Ano, zveřejnění se posune o velkou práci.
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
