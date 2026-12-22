# 06 – Zadání produktu: pokladna do stánku s EET 2.0

Verze 0.2, 12. 12. 2026 (0.1 ze 7. 12. 2026; 0.2 promítá schválený návrh modulu `core`, `16`). Shrnutí požadavků z diskuse a závěrů z podkladů 01–05. **[ověřit]** = tvrzení, které je ještě potřeba ověřit.

---

## 1. Vize

Jednoduchá, rychlá, open-source Android pokladna pro prodejce ve stánku. Umí prodej, ukládání transakcí, evidenci do EET 2.0, účtenku na vyžádání (tisk nebo e-mail) a export.

**Proč ne MOJE eet:** webová aplikace FS vyžaduje přihlášení s druhým faktorem a uživatele odhlašuje. U stánku zákazník odejde dřív, než se prodejce přihlásí. Naše aplikace musí být **připravená k prodeji okamžitě po odemčení telefonu**.

## 2. Kontext provozu (první uživatel)

| Parametr | Hodnota |
|---|---|
| Místo | stánek, venku, mobilní data s výpadky |
| Zařízení | 1 telefon **Android nebo iPhone**, volitelně Bluetooth termotiskárna 58/80 mm (Android BLE nebo klasický Bluetooth, iPhone BLE) |
| Platby | hotovost, okamžitá platba přes QR (SPAYD) |
| Banka | Air Bank |
| DPH | **neplátce, natrvalo** |
| Účtenka | jen na žádost zákazníka |
| Budoucnost | WooCommerce (výběr zboží z e-shopu), automatické ověření platby (Air Bank) |

## 3. Zásady návrhu

1. **Žádné online přihlášení k prodeji.** Aplikace se otevře rovnou na obrazovce prodeje. PIN nebo biometrie jen volitelně pro storno, export, zálohu a nastavení.
2. **Prodej na 2–3 ťuknutí:** částka nebo položky → Hotově / QR → hotovo.
3. **UI nikdy nečeká na EET.** Prodej se dokončí okamžitě, odeslání běží na pozadí a POK se doplní, jakmile dorazí.
4. **Žádná tržba se neztratí.** Tržba se zapíše do lokální DB transakčně ještě před prvním pokusem o odeslání. Fronta přežije pád aplikace, restart i vybitou baterii.
5. **Offline-first, bez vlastního serveru.** Vše běží v telefonu, server se nepředpokládá.
6. **Ovladatelnost venku:** velká tlačítka, vysoký kontrast (slunce), použitelné jednou rukou.
7. **Open-source:** licence **Apache-2.0** (rozhodnuto 7. 12. 2026). Závislosti jen s permisivní licencí (MIT, Apache-2.0, BSD).

## 4. Rozsah

### 4.1 MVP (v1.0) – nutné k ostrému provozu

| ID | Funkce |
|---|---|
| F-01 | Rychlý prodej: zadání částky a/nebo volných položek (název, množství, cena), rychlé předvolby položek |
| F-02 | Platba hotově |
| F-03 | Platba QR (SPAYD) s ručním potvrzením „Zaplaceno“ / „Zrušit“ |
| F-04 | Evidence EET 2.0: okamžité odeslání, offline fronta, doslání, hlídání 48 h |
| F-05 | Storno (vratka) jako záporná tržba |
| F-06 | Historie transakcí se stavem EET a POK |
| F-07 | Účtenka na žádost: tisk na Bluetooth tiskárnu, PDF e-mailem nebo sdílením, zobrazení na displeji. I zpětně z historie. |
| F-08 | Denní uzávěrka (hotově / QR / storna / počet) |
| F-09 | Export transakcí (CSV) a záloha celé DB včetně fronty (nešifrovaná, bez klíče), obnova zálohy |
| F-10 | Onboarding: údaje prodávajícího → evidenční jednotka → certifikát → test ověřovacím módem → ostrý režim |
| F-11 | Stavový indikátor EET (vše odesláno / N čeká / blíží se 48 h / chyba) a ruční „Odeslat nyní“ |
| F-12 | Nastavení: mezní doba odezvy, tiskárna, texty účtenky, PIN. Prostředí určuje build (`debug` = playground, `release` = produkce); release má navíc **zkušební režim** v odděleném procesu (prodej bez certifikátu, vlastní DB, nic se neodesílá; vstup z rozcestníku a z Nastavení, `45`, `13` bod 3, `16` kap. 7, R22) |

### 4.2 Další verze

| Verze | Funkce |
|---|---|
| v1.x | lokální katalog zboží (kategorie, oblíbené); přímé odeslání e-mailu přes SMTP (vlastní účet prodejce); obnova certifikátu přes API CA EET |
| v2 | WooCommerce: synchronizace katalogu, prodej zboží z e-shopu, zápis prodeje zpět (sklad) |
| v2 | Air Bank: automatické párování QR plateb, primárně čtením notifikací aplikace My Air na stejném telefonu |
| později | více zařízení na provozovnu, karetní platby (SoftPOS), podpora plátců DPH |

### 4.3 Mimo rozsah v1

- Ověřování, že QR platba dorazila. Prodejce si to hlídá sám v aplikaci banky.
- DPH, daňové doklady.
- Server, uživatelské účty, cloud.
- Karty a platební terminály.

---

## 5. Hlavní scénáře

### 5.1 Prodej hotově
1. Prodejce zadá částku (nebo ťuká předvolby položek) → **Hotově**.
2. Volitelně zadá přijatou částku a aplikace ukáže, kolik vrátit. **Hotovost se zaokrouhluje na celé Kč, polovina od nuly** (24,50 → 25,00); zaokrouhlení spočítá `core` (UI částku nezadává) a uloží se jako položka „Zaokrouhlení“, `celk_trzba` je skutečně přijatá částka (rozhodnuto 14. 12. 2026; `25` kap. 5.1). Volitelné **spropitné** (jen hotovostní část) se eviduje jako položka „Spropitné“ a je součástí `celk_trzba` (`03` kap. 1.3, 2.4). V QR ani kombinované platbě se zaokrouhlení nepoužije (QR část je přesná; hotovostní část zadávat v celých Kč, haléře nese QR část; `25` kap. 5.1).
3. Vznikne tržba (`dat_trzby` = teď, nové `porad_cis`), uloží se a odešle do EET na pozadí.
4. Potvrzovací obrazovka: částka, číslo dokladu, stav EET (POK se doplní živě), tlačítka **Účtenka** a **Nový prodej**. Obrazovka se sama zavře do nového prodeje (nastavitelné, výchozí cca 10 s) nebo po ťuknutí.

### 5.2 Prodej QR
1. Částka → **QR**. Aplikace zobrazí velký QR kód (SPAYD: IBAN, částka, VS, zpráva) a pod ním částku a VS čitelně.
2. Zákazník zaplatí a ukáže potvrzení.
3. **Zaplaceno** → vznikne tržba (`dat_trzby` = okamžik potvrzení) a pokračuje se jako v 5.1. **Zrušit** → tržba nevznikne; přidělené číslo propadne a eviduje se jako propadlé (`ZRUSENO` při zrušení v témže běhu, `NEDOKONCENO` po pádu aplikace, zjištěném klonu nebo restartu řady; `25` kap. 5.3).
4. Varianta: zákazník platí část hotově a část QR. Výsledkem je **jedna tržba s celkovou částkou** (metodika FS); způsob platby se ukládá jen lokálně. QR nese **jen část placenou převodem** (celkem − hotově); při „Zaplaceno“ se kontroluje, že rozpad sedí (`16` kap. 6.3).
5. Číslo (VS) se přidělí při zobrazení QR a QR rezervace je neměnná. **Změna částky = zrušit a nová rezervace** (nové číslo i částka v QR). Po pádu aplikace se rezervace nezneplatní, aplikace nabídne „Nedokončená QR platba č. X, Y Kč“ k dokončení nebo zrušení (jen rezervace z dřívějšího spuštění; rezervace z aktuálního běhu se jako nedokončená nehlásí). **Zrušení kombinované platby** po převzetí hotovosti by nechalo hotovost neevidovanou: aplikace na to upozorní a nabídne prodej hotově na hotovostní část (nová tržba), nebo vrácení hotovosti zákazníkovi (`25` kap. 5.3 T2b).

**Právní poznámka:** okamžikem tržby je vydání platebního příkazu zákazníkem (§ 16 odst. 2 ZoET). Potvrzení „Zaplaceno“ po předložení odeslané platby to prakticky splňuje. Ověření připsání na účet je čistě kontrola prodejce.

### 5.3 Účtenka na žádost
- Z potvrzovací obrazovky nebo kdykoli později z historie: **Tisk** / **E-mail** / **Sdílet PDF** / **Zobrazit** (velký náhled pro vyfocení).
- Pokud tržba nemá popis položek (prodej jen částkou), aplikace před vystavením nabídne výchozí popis (nastavitelný, např. „Med a včelí produkty“) s možností úpravy.
- Účtenku lze vystavit opakovaně (kopie). Druhý a další výtisk se označí jako „Kopie“.

### 5.4 Storno / vratka
- V historii u tržby → **Storno** (chráněno PINem, pokud je nastaven).
- Vznikne nová tržba se zápornou částkou a vlastním `porad_cis`. Lokálně se odkáže na původní tržbu (FS vazbu nevyžaduje).
- Částečná vratka: storno zadané částky.
- Storno lze vystavit i k tržbě, kterou FS **odmítla** (`ODMITNUTA`): odešle se hned, aplikace varuje a vede k nápravě originálu (rozhodnuto 14. 12. 2026, P3 A; `25` kap. 5.5). Zbývající částka ke stornu = `celk_trzba` původní tržby včetně spropitného + součet dosavadních storen. Zaokrouhlení na celé Kč (polovina od nuly, záporná částka symetricky) jen u vratky hotově s položkami; UI vrací bez položek, proto hotově předvyplní zbytek dolů na celé Kč a haléře nabídne převodem (`36` kap. 4.2 bod 3).
- Neuskutečněný prodej (QR nezaplaceno) se neeviduje jako tržba; číslo propadne, viz 5.2.

### 5.5 Výpadek sítě
- První pokus o odeslání proběhne vždy, i bez signálu, s mezní dobou odezvy (výchozí 3 s, minimum 2 s podle § 19 ZoET). **Výjimka:** když nejde podepsat ani odeslat (chybí nebo prošel certifikát, chyba klíče, nepovolené prostředí; `16` kap. 5.3, R27), tržba vznikne, ale první pokus se neprovede a aplikace výrazně varuje, že tržba není evidovaná včas (riziko podle ZoET, `04` kap. 3.5 a 6.1 bod 1).
- Při neúspěchu jde tržba do fronty. Doslání se spustí **při obnovení konektivity** (Android: síťový callback + WorkManager; iOS: při běhu aplikace, při spuštění a oportunisticky BGTaskScheduler – iOS práci na pozadí nezaručuje) a dále s backoffem.
- Indikátor stavu na hlavní obrazovce. Od 24 h bez POK výrazné upozornění, po 48 h kritické (odesílá se dál).
- Pravidla opakování: data tržby se nemění; nové UUID, nový `dat_odesl`, `prvni_zaslani=false` (viz 01, kap. 6).

### 5.6 Konec dne
- **Uzávěrka:** součty hotově / QR / storna, počet tržeb, nepotvrzené tržby. Volitelně tisk, export a zadání počátečního a koncového stavu hotovosti.
- Připomínka „X tržeb čeká na odeslání“, pokud existují.

### 5.7 Nový telefon / ztráta telefonu
- **Záloha** (`16` kap. 6.6.2, R23): ručně jako soubor (nešifrovaný – rozhodnuto 11. 12. 2026), uložený jen přes systémový výběr umístění nebo sdílení (Disk, e-mail, USB). Rozšířené upozornění, že soubor obsahuje EIČ (u fyzické osoby obvykle s rodným číslem), IBAN, adresu a tržby. Obsahuje DB včetně fronty a číselných řad, **neobsahuje privátní klíč**. Heslo (AES-GCM) až ve v1.x. **Otevřené pro fázi 4:** automatická záloha po uzávěrce jen do umístění jednou zvoleného systémovým výběrem (trvalé oprávnění), nikdy do úložiště aplikace.
- **Obnova:** import zálohy, znovu import `.p12` (nebo nový certifikát z DIS+, jejich počet není omezen). Obnova je nedůvěryhodný vstup: záloha se před převzetím kontroluje a nahrazovaná DB zůstane jako snímek. U staré zálohy aplikace varuje (s datem zálohy), u opakované obnovy téže zálohy výrazně. Produkční zálohu nelze obnovit do `debug` buildu (R25).
- **Číslo zařízení po obnově (R9):** aplikace před prvním prodejem nabídne volbu „Toto je původní telefon“ (Z beze změny), nebo **nové Z** (nepoužité v aktuálním roce, jiné než Z ze zálohy a z historie obnov, `16` kap. 6.6.1). S novým Z začíná nová řada (NNNNNNN od 1), přechod se eviduje v auditu, aby šla logická řada prokázat (`26` D6: audit s posledním číslem staré a prvním číslem nové řady). Dosílá se fronta. Totéž při zjištěném klonu nebo přeinstalaci (`16` kap. 6.6.1).
- **Ztráta telefonu:** oznámit správci daně bez zbytečného odkladu (§ 14 odst. 4 písm. b, `04` kap. 6.1 bod 7), zneplatnit certifikát v DIS+ (Obslužný portál EET) a v novém telefonu použít nový. Neodeslaná fronta je ztracená, pokud neexistuje záloha (kap. 15).

### 5.8 Onboarding
1. Údaje prodávajícího pro účtenku: jméno, IČO, adresa / sídlo, provozovna, text „Neplátce DPH“.
2. EIČ (DIČ) a číslo **evidenční jednotky** z DIS+ (MOJE daně). Tvrdě se kontroluje formát EIČ (`CZ[0-9]{8,10}`) a `id_jednotky` (`[1-9][0-9]{0,8}`). Kontrolní součet EIČ (mod 11) a poslední cifra `id_jednotky` 1–4 (jinak varování FS 6) jen varují s potvrzením. **Změna EIČ** v nastavení je dovolená jen s varováním a potvrzením; čekají-li tržby (`CEKA`/`ODMITNUTA`) se starým EIČ, aplikace ukáže jejich počet (neměnná Data se odešlou i po výměně certifikátu; `25` kap. 6.5).
3. `id_pokl`: předvyplněno náhodně `MOBIL-` + 4 znaky bez 0/O a 1/I (např. `MOBIL-K7M3`, rozhodnuto 14. 12. 2026, P4 A), lze změnit. **Povinná otázka „Používali jste aplikaci dříve?“** (bez výchozí odpovědi; odpověď ano → údaje o dříve použitém Z nebo posledním čísle, jinak je volba Z neúplná) a volba čísla zařízení Z (`16` kap. 3.5, 6.6.1; `25` kap. 6).
4. Import certifikátu `.p12` + heslo (8 znaků). Klíč se uloží do Android Keystore jako nevyexportovatelný. Zobrazí se platnost.
5. Bankovní účet pro QR (IBAN nebo číslo účtu Air Bank) a volitelný text zprávy.
6. **Test spojení** ověřovacím módem (očekává se chyba 0).
7. Přepnutí do ostrého režimu. Před 1. 1. 2027 aplikace upozorní na minimální datum.
8. Volitelně spárování tiskárny a nastavení PINu.
9. Info: co je EET OFF (pro budoucí uživatele s paušální daní v 1. pásmu).

---

## 6. Číslování a identifikátory

| Údaj | Návrh | Důvod |
|---|---|---|
| `porad_cis` (= číslo účtenky) | 10 číslic `RRZNNNNNNN`: RR = rok, Z = číslo zařízení (**0 = playground, 1–9 = produkce**, R8), NNNNNNN = pořadí v roce | povolené znaky splněny, unikátní pro zařízení, **použitelné přímo jako VS** |
| VS v QR | = `porad_cis` | platbu dohledáte v My Air podle čísla účtenky |
| `id_pokl` | konfigurovatelné, výchozí `MOBIL-` + 4 náhodné znaky bez 0/O, 1/I (P4 A, 14. 12. 2026) | náhodné, nikdy odvozené ze Z; po klonu s prodejem na originálu nové |
| Storno | vlastní `porad_cis` z téže řady | – |

**Rozhodnuto (7. 12. 2026):** `porad_cis` (= VS) se přiděluje **už při zobrazení QR**. Pokud zákazník nezaplatí, číslo propadne a v řadě vznikne mezera. Mezery jsou podle všeho přípustné, protože FS vyžaduje unikátnost a logickou řadu, kterou poplatník umí prokázat, ne souvislost (PP str. 10) **[náš výklad]**, rozhodnuto v `26` D6. Propadlá čísla se lokálně evidují s důvodem, časem a částkou, aby byla mezera dohledatelná a šla exportovat.

---

## 7. Účtenka (neplátce DPH)

Zákon o ochraně spotřebitele § 16 odst. 1: na žádost spotřebitele vydat doklad s datem prodeje, označením výrobku nebo služby, cenou a údaji o prodávajícím ([podnikatel.cz](https://businesscenter.podnikatel.cz/pravo/zakony/spotrebitel/f1469673/)). **[ověřit]** Přesný výčet údajů o prodávajícím je potřeba ověřit v aktuálním konsolidovaném znění.

**Obsah (návrh):**

```
        JMÉNO PRODÁVAJÍCÍHO
      IČO 12345678 · Neplátce DPH
   Sídlo / provozovna (adresa, stánek)
---------------------------------------
Doklad č. 2710000123     7.1.2027 14:32
---------------------------------------
Med květový 500 g    2 × 180,00  360,00
Propolis kapky       1 ×  90,00   90,00
---------------------------------------
CELKEM                       450,00 Kč
Zaplaceno: hotově
---------------------------------------
EET: POK 987a6be5-…-02
EJ 181 · pokladna MOBIL-K7M3
        Děkujeme za nákup
```

- Pokud POK ještě není, místo něj se vytiskne „EET: evidováno, potvrzení bude doplněno“. POK na účtence zákon nevyžaduje (04).
- Volitelně QR kód na účtence (např. pro e-mailovou kopii nebo reklamní odkaz), v1 ne.
- Účtenka a PDF vznikají z jednoho rozvržení (model účtenky) se dvěma renderery: bitmapa pro termotiskárnu, PDF pro e-mail a sdílení.

---

## 8. Tisk (Bluetooth termotiskárna)

- **Cíl:** levné 58/80mm ESC/POS tiskárny; Android přes BLE i klasický Bluetooth (SPP), iPhone jen BLE (SPP bez MFi neumí); doplňkově systémový tisk Androidu (`47`). Volitelně MFi tiskárny Epson/Star s jejich SDK. „Cat printery“ (BLE, ale proprietární protokol místo ESC/POS) se nepodporují.
- **Způsob tisku:** **rastr**. Účtenka se vykreslí do bitmapy o šířce tiskové hlavy (58 mm ≈ 384 px, 80 mm ≈ 576 px) a pošle příkazem `GS v 0`. Diakritika tak funguje všude, nezávisle na kódových stránkách tiskárny. Pomalé tiskárny: volitelně text bez diakritiky (ASCII), nikdy kódové stránky.
- **Knihovna:** [Kable](https://github.com/JuulLabs/kable) (KMP BLE, Apache-2.0) + vlastní generátor ESC/POS (`shared/.../printing/EscPos.kt`). Prototyp viz `09-overovaci-prototypy.md`.
- **Android 12+:** oprávnění `BLUETOOTH_CONNECT` (a `BLUETOOTH_SCAN` pro vyhledání). Zapamatovaná tiskárna, automatické připojení, srozumitelná chyba („tiskárna vypnutá / mimo dosah“) a možnost tisk zopakovat.
- **Testovací HW:** TBD. Doporučení: koupit 1–2 běžné 58mm BT tiskárny (Xprinter, Goojprt apod.) **[ověřit kompatibilitu]**.

## 9. E-mail

| Verze | Řešení |
|---|---|
| v1 | **Sdílet PDF** přes Android (e-mailová aplikace prodejce). Funguje offline (frontu drží e-mailová aplikace), bez hesel v naší aplikaci. |
| v1.x | **Přímé SMTP** z vlastního účtu prodejce (např. heslo aplikace u Gmailu / Seznamu), jedno ťuknutí, vlastní fronta při offline. Heslo šifrovaně v Keystore. |

- **GDPR:** e-mail zákazníka slouží jen k odeslání. Neukládat ho trvale a nevytvářet databázi zákazníků. V historii se uloží jen příznak „odesláno e-mailem“.

## 10. Export a záloha

- **CSV** (UTF-8 s BOM, oddělovač `;`, aby se otevřelo v českém Excelu): datum a čas, `porad_cis`, částka, způsob platby, VS, stav EET, POK, `dat_prij`, počet pokusů, storno odkaz, položky (zřetězené).
- **Doklad logické řady (`26` D6):** export obsahuje i propadlá čísla (číslo, čas, částka, důvod) a přechody na nové Z (čas, důvod, poslední číslo staré a první číslo nové řady).
- **Neutralizace vzorců v CSV:** textová pole začínající `=`, `+`, `-` nebo `@` dostanou prefix `'` (ochrana před CSV injection v tabulkovém procesoru).
- Volitelně XLSX (v1.x).
- Filtr období. Export uzávěrky.
- **Záloha:** nešifrovaný archiv s verzovaným formátem (DB + nastavení, bez klíče certifikátu), s rozšířeným upozorněním, jen přes systémový výběr umístění nebo sdílení; heslo ve v1.x. Viz 5.7.

---

## 11. Nefunkční požadavky

| Oblast | Požadavek |
|---|---|
| Rychlost | start aplikace do prodejní obrazovky < 2 s; dokončení prodeje bez čekání na síť |
| Spolehlivost | tržba je v DB dřív, než odejde první požadavek; idempotentní doslání; žádný ztracený záznam ani při pádu; poškozená nebo nedostupná DB se nikdy potichu nenahradí prázdnou ani nesmaže (`16` kap. 3.5) |
| Bezpečnost | privátní klíč v Android Keystore, nevyexportovatelný; DB **bez vlastního šifrování**, spoléhá na šifrování zařízení (povinné od Androidu 10, tedy vždy) a izolaci aplikace (rozhodnuto); záloha nešifrovaná (bez klíče), s upozorněním; PIN na citlivé akce; nic citlivého v logu |
| Čas | kontrola odchylky hodin proti `dat_prij` z odpovědi FS na první zaslání; při rozdílu > 2 min varování, při > 10 min prodej stojí, dokud obsluha hodiny neopraví nebo odchylku nepotvrdí za PINem (platí nejvýš 24 h; `29` O-C1, O-C2). **Prodej odmítne nevěrohodné hodiny** (před minimálním časem kódu, víc než 5 min před poslední tržbou nebo záznamem, před ověřeným časem FS – jen odpověď s odchylkou do 5 min, `28` kap. 13.4, `29` kap. 1.4 –, rok pod potvrzeným rokem; pauza delší než rok prodej neblokuje) s výzvou „Zkontrolujte datum a čas telefonu“. Obsluha může čas telefonu **potvrdit za PINem** (ne u hodin před minimálním časem kódu, před ověřeným časem FS ani u roku mimo 2026–2099; opíše dnešní datum; u nové produkční DB jednorázové potvrzení data, P1 A, P2 A); potvrzení se auditují a po prvním přijetí FS se čas znovu porovná (`16` kap. 6.2, `25` kap. 4; hlídání odchylky od FS je implementováno v PR 8, pravidlo 2a včetně „Zaplaceno“ a automatické splnění kotvou → `29` kap. 4, 19) |
| Platforma | **Android 12+ (minSdk 31) a iOS 16+** (rozhodnuto, viz `08-volba-technologie.md`); ověřit import legacy .p12 na obou |
| Jazyk | čeština (v1), architektura připravená na další jazyky |
| Diagnostika | log komunikace s EET (bez klíče), `X-Global-Transaction-Id`, export logu pro podporu |
| Testy | golden testy podpisu proti vzorovým zprávám FS; integrační testy proti playgroundu z české sítě |

## 12. Architektura

**Kotlin Multiplatform + Compose Multiplatform** (Android i iOS z jednoho kódu) – rozhodnutí a zdůvodnění v `08-volba-technologie.md`.

- `eet/` – KMP knihovna EET: model, formáty, kanonická serializace, SHA-256, Ktor klient, parser odpovědí; platformně import `.p12` a podpis (AndroidKeyStore / iOS Security.framework / JVM pro testy). **Kandidát na samostatnou open-source knihovnu.**
- `core/` – doména a data bez Compose: DB (SQLite přes SQLDelight), fronta EET, číselná řada, model účtenky; testy na JVM. Návrh v `16-navrh-modulu-core.md`.
- `shared/` – sdílená aplikace: Compose UI, ViewModely, tisk (BLE ESC/POS přes Kable), výběr souborů (FileKit), platformní integrace (práce na pozadí, úložiště klíčů a trezor zařízení), renderer účtenky (bitmapa a PDF), QR platba (SPAYD).
- `androidApp/`, `iosApp/` – tenké platformní obaly (oprávnění, start aplikace).
- Platformně odlišné: úložiště klíče (AndroidKeyStore vs. Keychain), práce na pozadí (WorkManager vs. BGTaskScheduler), sdílení PDF/e-mailu, později čtení notifikací Air Bank (jen Android).

### 12.1 Datový model (v1)

| Entita | Klíčové atributy |
|---|---|
| `Prodejce` | jméno, IČO, adresa, text účtenky, IBAN pro QR |
| `Pokladna` | EIČ, `id_jednotky`, `id_pokl`, číslo zařízení, mezní doba odezvy (prostředí je v `DbInfo`) |
| `Certifikat` | alias v Keystore, subject, vydavatel, OID politiky, platnost od–do, otisk (klíč nikdy) |
| `Trzba` | id, `porad_cis`, `dat_trzby`, `celk_trzba`, způsob platby (lokálně), VS, serializovaná `Data` (neměnná), stav EET, POK, `dat_prij`, varování, odkaz na storno |
| `Polozka` | trzba_id, název, množství, jednotková cena, (později `ext_product_id`, `ext_variant_id`, zdroj) |
| `PokusOdeslani` | trzba_id, UUID, `dat_odesl`, `prvni_zaslani`, výsledek (POK / kód chyby / timeout / síť), HTTP status, `X-Global-Transaction-Id`, trvání |
| `VydanaUctenka` | trzba_id, kanál (tisk / e-mail / PDF / displej), čas, kopie |
| `Uzaverka` | od–do, součty, hotovost počáteční / koncová |
| `CiselnaRada` | rok, zařízení, poslední číslo |
| `CisloDokladu` | `porad_cis`, rok, Z, pořadí, účel (prodej / QR / storno), stav (rezervováno / použito / propadlo + důvod), čas |
| `RezervaceQr` | `porad_cis`, `castka_qr`, celkem, čas; neměnná, nejvýš jedna otevřená (+ položky rezervace) |
| `Varovani` | pokus_id, kód a text varování z potvrzení |
| `Udalost` | audit (append-only): blokace, zásahy, propadlá čísla, obnovy, odchylka času, změna Z |
| `DbInfo` | prostředí a režim DB (neměnné), UUID instalace |

Mapování na tabulky, DDL a fáze zavedení: `16` kap. 4. Každé prostředí má vlastní DB (R1).

---

## 13. Výhled: WooCommerce (v2)

- **REST API v3** (consumer key + secret, HTTPS): stažení produktů, variant, cen a skladu do lokální cache, aby prodej z katalogu fungoval offline.
- Prodej z katalogu vytvoří položky s `ext_product_id`. Po synchronizaci se do e-shopu zapíše objednávka (zdroj „stánek“, stav „dokončeno“) a sníží se sklad. Offline se zápis zařadí do fronty. Konflikty skladu s e-shopem je nutné řešit (záporný sklad, upozornění).
- **EET eviduje jen aplikace.** Online platby e-shopu se neevidují. Hlídat, aby tutéž tržbu neevidoval i nějaký EET plugin ve WooCommerce.

## 14. Výhled: Air Bank (v2)

- Air Bank nedává klientský API token. Oficiální API (AISP) je jen pro subjekty s licencí ČNB.
- Cesta: **čtení notifikací aplikace My Air** (NotificationListenerService) na prodejním telefonu a párování podle částky, času a případně VS. Záloha: e-mailová upozornění Air Bank přes IMAP.
- Podmínka: zjistit obsah notifikace o příchozí platbě (screenshot) **[čeká na uživatele]**.
- Párování je jen kontrola. Evidence vzniká potvrzením „Zaplaceno“ (§ 16 odst. 2 ZoET).

---

## 15. Rizika

| Riziko | Dopad | Opatření |
|---|---|---|
| Android neotevře legacy `.p12` (RC2-40) | nelze importovat certifikát | prototyp jako první úkol; fallback Bouncy Castle pro parsování |
| Chyba c14n nebo podpisu | chyba 4, žádný POK | golden testy proti vzorům FS, playground |
| Ztráta telefonu s neodeslanou frontou | přestupek § 24 (až 500 000 Kč) | upozornění, záloha (kap. 5.7; automatická otevřená pro fázi 4) |
| Špatný čas v telefonu | varování 4/5, sporné `dat_trzby` | síťový čas, kontrola proti `dat_prij` |
| Nekompatibilní tiskárna | nelze tisknout | rastrový tisk, seznam ověřených modelů, PDF / displej jako záloha |
| Změna rozhraní FS (4.x → 5) | nefunkční odesílání | sledovat eet.gov.cz (odběr notifikací pro vývojáře), verzovaný klient |
| Playground nedostupný z CI v cloudu | omezené automatické testy | self-hosted runner v ČR |

## 16. Otevřené otázky

Rozhodnuto 7. 12. 2026:

- licence Apache-2.0;
- minSdk 31 (Android 12; původně 29, zvýšeno 11. 12. 2026 – jednodušší BLE oprávnění, méně verzí k testování);
- DB bez SQLCipher;
- `porad_cis` (= VS) se přiděluje při zobrazení QR;
- testovací tiskárna: 58mm ESC/POS **s BLE** (kvůli iPhonu) – doporučeno GOOJPRT PT-210, viz `10-vyber-tiskarny.md`;
- platformy: **Android + iOS, Kotlin Multiplatform + Compose Multiplatform** (`08-volba-technologie.md`);
- databáze: **SQLite přes SQLDelight** (11. 12. 2026);
- **bez termínu** – do provozu po dokončení a ověření, postup `12-plan-vyvoje.md`;
- prodej jen částkou → na účtence **nastavitelný výchozí popis sortimentu**, editovatelný před vystavením.

Zbývá:

6. Obsah předvoleb položek (pro konkrétní stánek).
7. Obsah notifikace My Air (pro v2).
8. ~~Dotazy na FS z `00-README.md`~~ – rozhodnuto v `26` (výklad nejasností, 14. 12. 2026); obnovu certifikátu na testu ověříme sami ve fázi 5 (`26` D9).

## 17. Akceptační kritéria MVP (výběr)

- [ ] Prodej hotově od odemčení telefonu do „Nový prodej“ ≤ 5 s bez ohledu na signál.
- [ ] Při vypnutých datech se tržba uloží, po zapnutí se do 1 minuty sama odešle a doplní se POK.
- [ ] Opakované odeslání má nové UUID, `prvni_zaslani=false` a identická `Data`.
- [ ] Zpráva podepsaná naším kódem s testovacím certifikátem projde na playgroundu (POK `-ff`).
- [ ] Účtenku lze vystavit zpětně z historie, vytisknout na BT tiskárnu s diakritikou a poslat jako PDF.
- [ ] Storno vytvoří zápornou tržbu, která se zaeviduje.
- [ ] Uzávěrka sedí se součtem tržeb.
- [ ] Export CSV se správně otevře v českém Excelu.
- [ ] Záloha → obnova na jiném telefonu → nová řada s novým Z (přechod v auditu) a doslání fronty.
- [ ] Aplikace upozorní na tržby starší 24 h bez POK.
