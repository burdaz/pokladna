# 45 – Návrh: zkušební režim ve vydané aplikaci

**Verze 3, schváleno autorem 19. 12. 2026** včetně odděleného procesu a přesné výjimky z M2 (kap. 7). Realizuje se **souběžně s obnovou ze zálohy**, protože aplikace jde do Google Play od začátku produkce (`42` kap. 1a). Proti verzi 2 jde zkoušku zapnout i na telefonu s ostrou pokladnou, ale jen dočasně.

**Zadání autora:** vydaná (release) aplikace má jít vyzkoušet bez produkčního certifikátu FS: recenzent Google Play, 12 povinných testerů, stánkaři na osahání. Autor tím souhlasí se změnou R22 a `13` bodu 3.

**Vazby:** `42` B1 · `27` (pojistka) · `16` kap. 7 · `17` kap. 6 · `32` kap. 7.7 (jeden proces) · `36` kap. 2.5 · `34` · `40` · `41`, `43` (záloha, obnova) · `44` (výměna certifikátu).
**Značení:** **[neověřeno]** ověřit při realizaci. Cesty ke kódu jsou zkrácené na název souboru.

## 0. Shrnutí

1. Zkouška se zapíná vždy ručně: na první obrazovce („Jen vyzkoušet“), nebo v Nastavení ostré pokladny. Má vlastní databázi s ukázkovými údaji.
2. Běží jako **oddělená část aplikace (samostatný proces)**. Ostrá evidence běží dál vedle ní a **čekající tržby odesílá na pozadí bez přerušení**.
3. Ve zkušební části není odesílač, klíč ani práce na pozadí. Nic se neodešle, kód FS se nepředstírá a QR nejde zaplatit.
4. Aplikace **po každém zapnutí začíná v ostrém provozu**: zkušební část se sama nespustí a skončí i po 30 minutách na pozadí. Po zkoušce se místo ostré pokladny ukáže obrazovka „Zkouška skončila, teď jste v OSTRÉM provozu“, a dokud ji obsluha nepotvrdí, nejde prodávat.
5. Schéma databáze se nemění a nepřibude závislost. Je nutná jedna přesná výjimka v kontrole manifestu ([Q 5]).

## 1. Varianty

**Kde zkoušku mít** (schváleno A): **A** režim ve stejné aplikaci · B samostatná aplikace „TEST“ (neřeší přístup recenzenta k hlavní aplikaci, dvojí vydávání) · C playground FS s testovacím certifikátem (je podle FS jen pro vývojáře, `.p12` by byl v aplikaci).

**Jak ji spustit vedle ostré pokladny** (nové ve v3):

| | **P: oddělený proces (doporučeno)** | R: restart s jednorázovou značkou |
|---|---|---|
| Ostré tržby během zkoušky | odesílají se dál, lhůta 48 h beze změny | práce na pozadí by se spustila ve zkušebním procesu a nic neodeslala; zkoušku by šlo pustit jen bez čekajících tržeb |
| Po vypnutí, pádu, aktualizaci | vždy ostrý provoz, protože nové spuštění otevírá jen ostrou část | záleží na tom, že se značka včas smaže |
| Přepnutí | otevření jiné obrazovky | ukončení a nové spuštění aplikace oběma směry |
| Cena | výjimka z pravidla M2; knihovny, které se samy inicializují jen v hlavním procesu | bez výjimky, ale víc stavů a okrajových případů |

## 2. Změna R22 a `13` bodu 3

| | Znění |
|---|---|
| **Původní** | `debug` = playground, `release` = produkce. Release umí playground jen v dočasném skrytém vývojářském režimu: DB `JEN_OVERENI`, ověřovací zprávy, žádný prodej. |
| **Nové** | `debug` = playground. `release` = produkce; vedle ní smí v **odděleném procesu** běžet zkušební režim. **Jeden proces = jedno prostředí = jedna databáze.** Zkouška má DB PLAYGROUND v režimu `PLNY`, smí prodávat a **nikdy nic neodesílá ani nepodepisuje, ani na playground**. Zapíná se jen ručně a po vypnutí aplikace se sama neobnoví. Vývojářský režim v release se ruší. |

Věta z v2 „release = buď produkce, nebo zkouška v jednom běhu“ tedy **platí pro proces, ne pro aplikaci**. Beze změny: tržba se neodešle do jiného prostředí, než ve kterém vznikla; `debug` nesmí do PRODUKCE; brána B-2.

## 3. Návrh

### 3.1 Dva procesy

Nová `ZkusebniActivity` (neexportovaná, `android:process=":zkouska"`). `PokladnaApplication` se už dnes rozhoduje podle názvu procesu a mimo hlavní nic nespouští (`PokladnaApplication.kt:20`).

| Proces | Binárka | `Provoz` | Jediná povolená DB | Odesílač | Práce na pozadí |
|---|---|---|---|---|---|
| hlavní | debug | `VYVOJ` | PG/`PLNY` | PG | ano |
| hlavní | release | `OSTRY` | PRODUKCE/`PLNY` | PRODUKCE | ano |
| `:zkouska` | release | `ZKUSEBNI` | PG/`PLNY` | **žádný** | **žádná** |
| `:zkouska` | debug | blokace P7 (PG by otevřely dva procesy) | – | – | – |
| jiný, neznámý | – | nic se nespustí (jako dnes), kód P8 | – | – | – |

- `Provoz` vzniká dál jen ve `vyhodnot`; `VstupyPojistky` přibude druh procesu. `MainActivity` při `ZKUSEBNI` a `ZkusebniActivity` při čemkoli jiném se hned ukončí.
- Dnešní pravidlo jednoho procesu chrání ostrou DB, trezor a frontu, které mají zámky v paměti (`32` kap. 7.7). Zkušební proces je **neotevírá**, pravidlo pro ně platí dál. Kontrola za běhu dnes chybí (jen `PokladnaApplication.kt:20`), T1 ji musí přidat: trezor a `workManagerConfiguration` mimo hlavní proces odmítnou, PRODUKCI otevře jen `OSTRY`.
- **Vlastní adresáře zkoušky:** DB v `noBackupFilesDir/zkouska` (ne v `pokladna` vedle ostré evidence), logy v `logs-zkouska`, úklid exportů logu se při startu nespouští (kopie starší 24 h ve společném `cacheDir` maže až otevření Exportu nebo sdílení logu v kterémkoli procesu, stejně jako v ostrém). Zkušební proces tak v adresáři ostré evidence nic nečte, nezakládá ani nemaže.
- `ZkusebniActivity` běží **ve stejné úloze** nad `MainActivity`, bez vlastní `taskAffinity`, `launchMode` a `NEW_TASK`. Na tom stojí návrat po pádu, restartu telefonu i z oznámení.

**Opravit jako první:** `jeLadici` dnes znamená „prostředí je PLAYGROUND“ (`OvereneProstredi.kt:40`). Zkouška by tak v release zapnula ladicí logy (`Start.kt:37`) a diagnostiku, která posílá na playground (`PokladnaNavHost.kt:283`). Nově `jeLadici = provoz == VYVOJ`, k tomu `jeZkusebni` a `jeTest` (= ne `OSTRY`).

### 3.2 Graf bez odesílání

`modulyGrafu` (`Start.kt`) vybere vyčerpávajícím `when` podle `Provoz`:

| Služba | `VYVOJ`, `OSTRY` (`modulOdesilani`) | `ZKUSEBNI` (`modulZkusebni`) |
|---|---|---|
| `ParametryEet` | `ktorEetOdesilacFactory(…)`, `UlozisteKlicu` | `ParametryEet.bezOdesilani(planovac, verze)` z `core`: vytvoření odesílače i podepisovače vyhodí `IllegalArgumentException` |
| `SpravaKlicu` | `SpravaKlicuPlatforma` | náhrada, každý import odmítne |
| trezor | AndroidKeyStore a soubor | `NepodporovanyTrezor` (přesun z `iosMain`); PG ho ignoruje (`KrokZarizeni.kt:239`), PRODUKCI nepustí |
| pozadí, síť, oznámení | WorkManager, `SitAndroid` | `PlanovacPozadiLog`; `spustPraciNaPozadi` se nevolá |
| stav popředí | `StavPoprediAndroid` | z `ZkusebniActivity` (`ProcessLifecycleOwner` běží jen v hlavním procesu) |
| obsah QR | `QrPlatba::sestav` | `QrPlatba::ukazka` (kap. 3.6) |

- `SpravaKlicu` a `UlozisteKlicu` se přesunou ze společných modulů do `modulOdesilani`. Plánovač, trezor a `produkcePovolena` (jen `OSTRY`) vybírá podle `Provoz` platformní část (`PokladnaDi.android.kt:55–66`).
- **Druhá, nezávislá vrstva:** v DB zkoušky není certifikát, takže fronta první pokus vůbec neprovede (`FrontaEet.kt:990`).
- **Inicializace knihoven (ověřeno 19. 12. 2026, emulátor, Android 17):** Compose resources a FileKit se samy inicializují jen v hlavním procesu. Zkušební proces musí při startu volat `setResourceReaderAndroidContext(app)` a `FileKit.manualFileKitCoreInitialization(app)`, od PT2a (`47` B2) i `AppInitializer…initializeComponent(KableInitializer)`; pak fungují texty, uložení i sdílení souboru. Bez toho proces spadne.
- **Úlohy Androidu (tamtéž, dočasná aplikace):** zabití na pozadí i v popředí, zabití obou procesů, zavření z přehledu, restart telefonu a spuštění s `CLEAR_TOP` končí vždy v ostré části; Domů → ikona zkoušku zachová. Spuštění bez `LAUNCHER` (Obchod) vytvoří druhou `MainActivity` nad živou zkouškou a Zpět ji odkryje, proto je kontrola značky v `onStart` a ukončení procesu z 3.5 nutné.

### 3.3 Co se zapisuje a co uživatel vidí

**Simulovaný výsledek se do DB nezapisuje.** `POTVRZENA` vyžaduje pokus `PRIJATO` a POK (`Trzba.sq:187`), pokus vyžaduje certifikát. Tržba zůstane `CEKA` bez pokusu. Prodej, storno i uzávěrka nad ní v PG fungují už dnes.

Uživatel nesmí nikde číst, že zkušební tržba **čeká** nebo se **odešle**: pro toho, kdo si režim splete, by to bylo falešné ujištění. Stav čte UI na víc místech, proto výčet:

| Místo | Dnes | Ve zkušebním režimu |
|---|---|---|
| chip a pruhy fronty | `Jadro.fronta` | náhrada `ZkusebniFronta` (nic nečeká, žádná blokace); text „Zkouška – neodesílá se“ |
| potvrzení (`radekEet`) | stav tržby | „ZKUŠEBNÍ PRODEJ – nic se neodeslalo finanční správě“, bez zelené barvy |
| Historie (`HistorieObsah.kt:300`) | „Čeká“, po 48 h červeně; filtry „Čeká“, „Přijato“ | chip „Zkouška“; filtry podle stavu EET skryté |
| pruh odložené DB (`ProdejPruhy.kt:187`, jde z `core.upozorneni`) | „může obsahovat neodeslané tržby“ | skrytý |
| Detail (karta EET) | stav z DB | stejná věta jako potvrzení |
| QR „Zaplaceno“, obnovený prodej (`strings_qr.xml`) | „odešle se do EET“ | „Zkušební platba. Nic se neplatí a nic se neodešle.“ / „Zkušební prodej je uložený. Finanční správě se neodesílá.“ |
| opakované „Zaplaceno“ (`strings_qr.xml`), dialog času (`strings_cas.xml`) | „platba už je zaevidovaná“, „tržba se zaeviduje až…“ | „Tento zkušební prodej už je uložený.“ / „Zkušební prodej se uloží až po vyřešení času.“ |
| uzávěrka, export | „čeká N“ | „Zkušební, neodesláno: N“ |
| Stav EET | fronta | odstavec, co v ostrém provozu znamená potvrzeno, čeká a odmítnuto; bez ukázkových kódů a falešných stavů |

**Test:** každé místo z tabulky ukáže ve zkoušce vlastní text (vyjmenované klíče, ne plošný zákaz slov).

**Účtenka a PDF** (až bude v aplikaci, `42` B2): nahoře i dole „ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ“, místo „EET: čeká na potvrzení“ (`SestaveniUctenky.kt:108`) „Tržba nebyla zaevidována“, „Zkouška č.“ místo „Doklad č.“, titul „Zkušební výtisk“, prodejce „UKÁZKA – zkušební stánek“ bez IČO, EIČ se nezobrazí.

**Trasy:** trasa `Onboarding` (údaje pokladny i certifikát), správa certifikátu, údaje prodejce, test spojení, záloha, obnova a diagnostika ve zkušebním grafu nejsou (`TRASY_BEZ_ZKOUSKY`); navigace na ně ve zkoušce nic neudělá (`naTrasu`, hlídá `TrasyZkouskyTest`), jinak by aplikace spadla. Bez údajů prodejce je na výtisku vždy „UKÁZKA“ a skutečné jméno, IČO ani účet se do zkoušky nezadají.

### 3.4 Aby si prodejce zkoušku nespletl (hlavní riziko)

Podmínka autora: musí to být **opravdu dobře vidět na displeji**.

| Kde | Odlišení |
|---|---|
| **všechny obrazovky** | **jiné barvy celé aplikace** (vlastní paleta tématu: stejné výrazné oranžové pozadí ve světlém i tmavém režimu) a velký pruh **„ZKUŠEBNÍ REŽIM – tržby se neevidují“** s tlačítkem [Ukončit]; nejde zavřít. Obojí je v kořeni `PokladnaApp`, nová obrazovka to nemůže vynechat |
| přehled aplikací | název okna „ZKOUŠKA – Pokladna“ |
| vstup | „Zkušební prodeje se neposílají finanční správě a nejsou zaevidované. Ze zkušebního režimu je nejde odeslat ani později. Nepoužívejte je pro skutečný prodej: za nezaslání tržby hrozí pokuta až 500 000 Kč (§ 24 zákona č. 180/2026 Sb.).“ a zaškrtnutí „Rozumím. V tomto režimu nebudu přijímat skutečné platby.“ |
| prodej | tlačítka „ZKOUŠKA – HOTOVĚ“ a „ZKOUŠKA – QR“, nadpis po prodeji „Zkušební prodej“ |
| **před uložením** prvního prodeje po spuštění zkoušky a každého dalšího dne | dialog „Tohle není ostrý provoz. Skutečnou tržbu takto nezaevidujete.“ → [Pokračovat ve zkoušce] / [Ukončit zkoušku]; pamatuje si ho jen paměť procesu |
| historie, uzávěrka | nadpisy „Zkušební historie“, „Zkušební uzávěrka“ |
| export, PDF | `TEST` v názvu souboru. V obsahu CSV zkoušku prozradí jen `prostredi=PLAYGROUND` ve sloupci `info`; stav `CEKA` a ukázkové EIČ vysvětlí dialog před uložením. Formát souboru se nemění |

**Opačný směr:** ostrá tržba se do zkušebních dat nedostane, protože každý proces smí otevřít jedinou DB (`RelaceDb.kt`; `db_info`, trigger `trzba_vznik`). Zkušební se nedostane k FS, protože odesílač neexistuje a prostředí tržby by nesouhlasilo (`FrontaEet.kt:659`). Čísla se nekříží: zkouška má Z = 0, ostrý provoz 1–9.

### 3.5 Vstup, konec a návrat do ostrého provozu

**Vstup** je vždy ruční, se zaškrtnutím z 3.4:

- **rozcestník** na první obrazovce, ještě před odpovědností a založením ostré DB: „Máte certifikát finanční správy (soubor .p12)?“ → [Ano, začít naostro] · [Mám zálohu] (přidá obnova) · [Jen vyzkoušet (bez certifikátu)] s textem „Tržby se neevidují. Pro skutečný prodej nepoužívejte.“;
- **krok Certifikát** v prvním nastavení: odkaz „Nemám certifikát, jen vyzkoušet“. Přeinstalování, se kterým počítala v2, odpadá;
- **Nastavení** ostré pokladny → „Zkušební režim“, navíc s větou „Během zkoušky na tomto telefonu neprodáváte. Přijde-li zákazník, nejdřív zkoušku ukončete.“

**Co se stane s ostrou evidencí při přepnutí:**

| Situace | Chování |
|---|---|
| čekající ostré tržby, odesílání není blokované | zkoušku pustit. Hlavní proces se chová jako aplikace na pozadí: plán odeslání založí nejvýš do 60 s a posílá přes WorkManager. Vstupní obrazovka ukáže „Čeká N ostrých tržeb, odesílají se dál na pozadí“ |
| ostré tržby se **neodesílají** (blokace, odmítnuté) | varovat: „Ostré tržby se teď neodesílají (N). Nejdřív to vyřešte, lhůta běží.“ → [Stav EET] jako hlavní / [Přesto vyzkoušet] |
| vypnutá oznámení a čekající ostré tržby | pruh v aplikaci není během zkoušky vidět, proto: „Oznámení jsou vypnutá. Během zkoušky se nedozvíte, že ostrá tržba zůstala neodeslaná.“ → [Povolit oznámení] / [Pokračovat]. Žádost o oprávnění přidá `44` PR B |
| právě probíhá odesílání | doběhne v hlavním procesu; ukončí-li ho systém, WorkManager odeslání zopakuje |
| **otevřená nebo nedořešená QR platba** | zkoušku **nepustit**: „Nejdřív dokončete nebo zrušte QR platbu“ → [Otevřít QR]. Zákazník může právě platit. Nejde-li stav přečíst, také nepustit |
| ukládá se prodej, nebo nejde ověřit, zda se uložil | nepustit: „Nejdřív ověřte poslední prodej.“ |
| ostrá evidence neběží (poškozená DB, nedostupný trezor) | zkouška se nenabízí, aby nenahrazovala nefunkční pokladnu |

**Značka „zkouška proběhla“** je soubor **mimo** adresář zkoušky i ostré evidence. Zapíše ji hlavní proces **před** otevřením zkoušky (zároveň si ji nastaví v paměti), smaže ji jen potvrzení návratu. Nejde-li zapsat, zkouška se neotevře. Neurčuje provoz, jen říká, že je nutné ukázat přechodovou obrazovku.

**Spuštění ručně, nikdy samo.** Hlavní proces předá `ZkusebniActivity` čas spuštění (`elapsedRealtime`) a výslovně „nová“, nebo „pokračovat“. Čerstvý zkušební proces přijme jen spuštění bez uloženého stavu a staré nejvýš 30 s, jinak otevře ostrou část a skončí. Chybí-li údaj „nová“, nic se nemaže. Při každém návratu do popředí zkouška ověří, že značka existuje a že nebyla na pozadí déle než 30 minut; jinak skončí.

**Zkušební proces nesmí přežít konec zkoušky:** ukončí se v `onDestroy` při `isFinishing` a hlavní proces ho navíc ukončí před zápisem i smazáním značky.

**Konec zkoušky.** Řádný ([Ukončit] v pruhu, Zpět na první obrazovce, dialog): ukáže počet, součet a období zkušebních prodejů a větu „Přijali jste během zkoušky skutečné peníze? Tyto tržby nejsou zaevidované. Uložte si jejich seznam, po návratu do ostrého provozu už nebude dostupný.“ → [Uložit seznam] / [Ukončit zkoušku] / [Zpět]. Pak uzavře jádro a ukončí proces. Seznam je dnešní neúplný roční export (`40`) za každý rok se zkušebními prodeji.

| Nečekaný konec | Co nastane |
|---|---|
| zabití procesu na pozadí, pád | Android vrátí ostrou `MainActivity`, nebo znovu vytvoří `ZkusebniActivity` v čerstvém procesu; ta podle pravidla výše hned otevře ostrou část (ověřeno 20. 12. 2026) |
| restart telefonu, aktualizace, zavření z přehledu | nové spuštění otevře `MainActivity` v hlavním procesu, tedy ostrý provoz |
| Domů a zpět přes ikonu | aplikace nebyla vypnutá: do 30 minut zkouška pokračuje, déle skončí |
| klepnutí na oznámení o ostrých tržbách | ukončí zkoušku a otevře ostrou část (`FLAG_ACTIVITY_CLEAR_TOP` a `SINGLE_TOP` v `NotifikaceEvidence.kt`, ověřeno 20. 12. 2026) |

**Návrat do ostrého provozu.** Opačné riziko: obsluha si myslí, že dál zkouší, a její další prodej je skutečný. Dokud značka existuje, kořen `PokladnaApp` **ostrou navigaci vůbec nesloží a místo ní ukáže přechodovou obrazovku** (překryv by nezakryl dialogy, ty mají vlastní okno). Vyhodnotí se při startu a synchronně v `onStart` Activity, ne přes `StavPopredi`, který má prodlevu 700 ms; do zjištění stavu se ukazuje „Načítám“:

> **ZKOUŠKA SKONČILA. TEĎ JSTE V OSTRÉM PROVOZU.**
> Každý další prodej je skutečný a odešle se finanční správě. Omylem zadaný prodej hned stornujte v Historii.
> Přijali jste během zkoušky skutečné peníze? Tyto tržby nejsou zaevidované. Vraťte se do zkoušky, uložte si jejich seznam a co nejdřív je zadejte v ostrém provozu jako nové prodeje. Budou zaevidované pozdě a s časem zadání, seznam si proto uschovejte. Po potvrzení se už ke zkušebním prodejům nevrátíte.
> [Rozumím, prodávám naostro] · [Zpět do zkoušky]

- Zavřít ji jde jen volbou, tlačítko Zpět nic neudělá. Tlačítka neleží na místě tlačítek prodeje, aby je netrefilo rozběhnuté ťukání. Po potvrzení aplikace začne od úvodní obrazovky.
- Chyba čtení značky = obrazovka se ukáže. Nejde-li značka smazat, potvrzení platí do konce procesu a obrazovka se příště ukáže znovu; ostrý prodej to nezablokuje.
- Není-li ostrá pokladna ještě **založená** (ani po kroku Certifikát), ukáže se místo ní rozcestník nebo první nastavení s volbou [Pokračovat ve zkoušce]; pokračování naostro nejdřív ukáže dotaz na skutečné peníze.

**Zkušební data:** zůstanou do potvrzení návratu, kvůli seznamu prodejů. Pak platí za ukončená a **další zkouška začne čistá**; nechávat je do příště by míchalo zaučení různých lidí. Soubory smaže zkušební proces před otevřením nové zkoušky, jen ve svém adresáři a jen pokud DB ještě neotevřel. **Ostrý proces nemaže nic kromě značky.** [Zpět do zkoušky] pokračuje se stejnými daty.

**Ukázková data** vzniknou uvnitř otevření DB (`otevriCore`, `ModulyProstredi.kt`) ještě před vrácením `Ok`, jinak by `StartViewModel.kt:56` odskočil do prvního nastavení: pokladna `UKAZKA` (EIČ `CZ00000019` jen jako technická hodnota, nikde se neukazuje), prodejce, ukázkový účet a tři předvolby. Pokladna se zapisuje poslední, předvolby jen do prázdné tabulky, takže přerušení se dokončí příště.

V ostrém prvním nastavení se u otázky „Používali jste aplikaci dříve?“ doplní „Zkušební režim se nepočítá.“

**Odchylky implementace T3 (20. 12. 2026):**

- **[Uložit seznam]** otevře obrazovku Export (neúplný roční export, `40`), ne přímé uložení; k dotazu se obsluha vrátí sama přes [Ukončit] v pruhu.
- **Ostrá pokladna není založená:** místo přechodové obrazovky „ZKOUŠKA SKONČILA“ se ukáže obrazovka s volbami [Pokračovat ve zkoušce] / [Ukončit zkoušku a nastavit ostrou pokladnu]; dotaz na skutečné peníze je v jejím textu.
- **ViewModely ostré části** se po zkoušce zahodí (`DrzakOstreCasti`), aby ostrá část po návratu nezačala se stavem z doby před zkouškou.
- **Oznámení evidence** otevírají ostrou část s `FLAG_ACTIVITY_CLEAR_TOP or FLAG_ACTIVITY_SINGLE_TOP` (`NotifikaceEvidence.kt`); ověřeno na emulátoru 20. 12. 2026. Vědomá změna i mimo zkoušku: klepnutí zavře Activity nad ostrou částí ve stejné úloze (výběr `.p12`, sdílení), jejich výsledek se zruší, data ne.
- **Vstup** posuzuje ostrou evidenci stejně jako karty a pruhy ostrého Prodeje (`pripravenostProdeje`): co zastaví prodej, zakáže zkoušku; zavřená nebo chybná fronta také; varuje se i před tržbami čekajícími přes 24 h, opakovaným kódem 8 a odloženou DB v PRODUKCI.

### 3.6 QR

Testovací QR obsahuje platný IBAN a `TEST` jen ve zprávě (`Spayd.kt:83–92`), takže **ho jde zaplatit**. Zkušební režim proto platební kód vůbec nesestaví:

- obsah je pevný text `ZKUSEBNI REZIM - NELZE ZAPLATIT`, bez `SPD*`, účtu, částky a VS; přes kód nápis „UKÁZKA – NELZE ZAPLATIT“, místo čísla účtu „účet: ukázka“;
- mění se jediné místo (`Jadro.kt`, `sestavQr`); sestavovač QR bude **povinný parametr bez výchozí hodnoty**, aby zapomenuté přepojení neprošlo překladem;
- „Zaplaceno“, zrušení i nedokončená platba fungují jako v ostrém provozu. `debug` si skutečný SPAYD nechá.

### 3.7 Záloha a obnova

Zkušební data se **nezálohují** a obnova je jen v ostrém procesu: zkušební graf dostane `ObnovaPristupNepodporovana` (i úklid obnovy při startu je prázdný), skrytý je pruh o klíči certifikátu, výzva k importu po obnově a karty zaplacených QR. PG zálohu produkce odmítá už podle `43` kap. 3.1. Zkouška se souborů `pokladna-produkce.*` nedotýká, rozdělaná obnova ji proto nijak neovlivní a naopak.

### 3.8 iOS (výhled)

Společný kód (provoz, graf, UI, přechodová obrazovka) je použitelný, ale iOS nemá druhý proces; způsob spuštění se navrhne ve fázi „iOS release“. Do té doby se volba na iOS neukazuje.

## 4. Pojistky a CI

Brána B-2, P2, P4–P8, `check-apk-prostredi.sh` a `check-apk-vyvoj.sh` beze změny. Mění se, vše i v `--samotest`:

- **M2** (`kontrola-manifestu.py:337`): dnes žádné `android:process`. Nově povolená **jediná přesná trojice**: `activity` `cz.ok3nko.pokladna.ZkusebniActivity` + `:zkouska` + výslovné `exported=false`, bez `intent-filter`, `taskAffinity` a `launchMode`. Porušením zůstává jiná komponenta nebo jiný proces a nově i `ZkusebniActivity` **bez** vlastního procesu a jakékoli `multiprocess=true` ([Q 5]).
- **P1:** druh procesu se z názvu odvozuje na jediném místě (adaptér pojistky); vznik `Provoz` dál jen ve `vyhodnot`.
- **P3:** `KlicoveUloziste(`, `SpravaKlicuPlatforma(` a `PlanovacWorkManager(` jen ve vyjmenovaných souborech (dnešní definice, `modulOdesilani`, `PokladnaDi.android.kt`, diagnostika).

| Co drží | Test |
|---|---|
| tabulka z 3.1; `ZKUSEBNI` → `jeLadici == false`; hlavní proces nikdy `ZKUSEBNI` | `PojistkaProstrediTest` |
| zkušební graf nemá klíče, továrnu ani WorkManager; ostrý je má | `KoinModulyTest`, `KoinVerifyTest` |
| prodej s uměle vloženým certifikátem: žádné volání, žádný řádek `pokus_odeslani` | `core` |
| úklid se nedotkne ostré evidence **ani značky**; bez údaje „nová“ nebo s otevřenou DB nemaže | `core`, `shared` (skutečný adresář) |
| trezor, PRODUKCE a WorkManager mimo hlavní proces odmítnou | `shared` |
| spuštění: uložený stav, staré nebo chybějící údaje, chybějící značka, 30 minut na pozadí → konec zkoušky | `shared` (čistá funkce) |
| zkušební graf + platný IBAN → nové i obnovené QR bez `SPD`, IBAN a VS | `shared` |
| vstup: otevřená QR a chyba čtení odmítnou, čekající tržby ne; nezapsaná značka = zkouška se neotevře | `shared` |
| existující nebo nečitelná značka → přechodová obrazovka na každé trase, prodej nejde spustit | `shared` |
| emulátor, release APK: průchod se záznamem sítě; **ostrá tržba čekající při vstupu se během zkoušky odešle** (proti náhradnímu serveru nebo s ověřením naplánované práce, ne do PRODUKCE); zabití obou procesů, pád i hned po startu, restart, aktualizace přes v0.1.0, zavření z přehledu, Domů → ikona, oznámení, druhé okno | ruční protokol; **Motorola s ostrou evidencí se nepoužije** |

## 5. Rozdělení na PR

Vstup do režimu se otevře až v posledním PR; vydání mezi nimi nic nezmění.

| PR | Rozsah | Závisí na | Agenti |
|---|---|---|---|
| **T1** základ (M) | nejdřív ověření druhého procesu na emulátoru; `core`: úklid, `bezOdesilani`, `QrPlatba.ukazka`; `shared`: `Provoz`, oprava `jeLadici`, dva grafy; `ZkusebniActivity`; CI M2, P1, P3 | nic; UZ1 (#121), QR (#117) a výměna certifikátu (#123) jsou v `main` | koder sonnet, **tester opus**, oponent, **bezpecak**, kontrolor-eet |
| **T2** vzhled a texty (M) | paleta, pruh, popisky, všechna místa z 3.3 včetně uzávěrky a exportu, QR, vypnuté trasy | T1, EX1a | designer, tester, oponent, **kontrolor-eet** |
| **T3** vstup, konec, návrat (M, hotovo 20. 12. 2026) | rozcestník, Nastavení, přechodová obrazovka, dialogy, ukázková data, průchod na emulátoru, návod, dokumenty | T2, obnova UI (`43` Z3c), oznámení (`44` PR B) | designer, **tester opus**, oponent, **bezpecak**, kontrolor-eet, dokumentarista |

- **Souběh (rozhodnutí 19. 12. 2026):** programuje se zároveň s obnovou a výměnou certifikátu. T1 je bez UI, střety jen v `core`, DI a CI. Prvního nastavení se dotkne až T3.
- Hotovo musí být před uzavřeným testem v Google Play (`42` kap. 9); vlastní provoz autora na režimu nezávisí.
- Zkoušku jde spustit jen v release APK na emulátoru; vzhled přes preview.
- **T1 ověřeno 19. 12. 2026** na emulátoru (Android 17, vydané sestavení s dočasným spouštěčem): prodej hotově i QR, historie, test spojení odmítnutý, konec po zabití a zavření z přehledu, nová zkouška čistá. Počítadla sítě aplikace od instalace **nula** (kontrolně u Chromu provoz vidí). `network capture` emulátoru provoz přes Wi-Fi nezachytí, jako důkaz ho nepoužívat.
- **Aktualizace z v0.1.0 ověřena tamtéž** (obě verze podepsané ladicím klíčem): ladicí sestavení – tržba uložená bez sítě ve v0.1.0 po aktualizaci zůstala a odeslala ji práce na pozadí; vydané sestavení – ostrá DB založená ve v0.1.0 se otevřela bez upozornění i s běžící zkouškou vedle.
- **Pro T2:** `UzaverkaSoucty.kt:185` má natvrdo `test = false`, ve zkoušce by ukázal ostrý text fronty. Ve zkoušce skrýt i kartu a nabídku zálohy (#128) a řádek a žádost o oznámení (#127); zkušební proces má jen vlastní DB, k ostré se nedostane ani přes ně.
- **T2 hotové 20. 12. 2026** (větev `feat/zkouska-t2`, nad `main` po #139): vzhled a texty, navíc zkušební výtisk místo účtenky, obnova a údaje prodejce nedostupné. Průchod na emulátoru včetně písma 200 % proběhl 19. 12. 2026 ještě bez účtenky, ta a obnova se projdou v T3 (dřív se do zkoušky nejde dostat). Název „ZKOUŠKA – Pokladna“ v přehledu aplikací je nastavený, ale spouštěč ho viditelně ukazovat nemusí; zkoušku pozná oranžový náhled.
- **Pro T3 (review T2):** ~~na vstupu doplnit „Ve zkoušce nezadávejte skutečné údaje.“ (předvolby a popisy zboží zůstanou v telefonu do další nové zkoušky), uvést v `PRIVACY.md`~~ **hotovo** (věta je na vstupu, `PRIVACY.md` doplněno). PDF výtisku se ukládá do společné cache `uctenky/` jako `uctenka-test-…`, maže ho úklid po 24 h; projít na emulátoru výtisk, PDF a sdílení.
- **Pro T3 (review T1) – hotovo** (`OperaceZkouskyAndroid.ukonciProces`, `PrepinacZkouskyOstry`; texty `zk_entry_err_*`, `zk_back_not_started`): `onDestroy` může přijít se zpožděním, hlavní proces proto musí před novým spuštěním **počkat na konec** starého zkušebního procesu; jeho hledání podle názvu patří do adaptéru pojistky (P1). Hláška při nepovedeném úklidu nesmí radit smazat data aplikace, přišlo by se o ostrou evidenci.
- **T3 hotové 20. 12. 2026** (větev `feat/zkouska-vstup`, bez merge): rozcestník, krok Certifikát, Nastavení, vstupní obrazovka s kontrolou ostré evidence, konec zkoušky, přechodová obrazovka a ukázková data, kritické testy (opus). **Průchod na emulátoru 20. 12. 2026** (Android 17, vydané sestavení podepsané ladicím klíčem, bez ostrého certifikátu):
  - rozcestník → vstup (bez zaškrtnutí nejde spustit) → zkouška ve vlastním procesu, připomínka před prvním prodejem, prodej hotově, zkušební výtisk a jeho PDF (`uctenka-test-…`) a sdílení, QR s nápisem „UKÁZKA – NELZE ZAPLATIT“ a „Zaplaceno“;
  - konec přes pruh i tlačítkem Zpět (dialog s počtem, součtem a obdobím; „Uložit seznam“ → Export) → zkušební proces skončí, ostrá část ukáže „ZKOUŠKA SKONČILA“ a Zpět ji neopustí; pokračování se stejnými daty, nová zkouška z kroku Certifikát s čistými daty;
  - Domů → ikona: zkouška pokračuje; zabití obou procesů, zabití na pozadí, aktualizace aplikace i intent oznámení (`CLEAR_TOP|SINGLE_TOP`) → vždy ostrá část s přechodovou obrazovkou, zkouška se sama neobnoví; spuštění bez kategorie LAUNCHER (druhá `MainActivity` nad zkouškou) → přechodová obrazovka;
  - počítadla sítě aplikace (`netstats`, oba procesy mají jedno UID) nulová.
  - **Neověřeno:** přechodová obrazovka nad **založenou** ostrou pokladnou, varování vstupu při čekajících a neodesílaných ostrých tržbách a řádek v Nastavení. Vyžadují ostrý certifikát, na emulátoru ho není jak získat a Motorola se nepoužije; pokrývají je testy (`BranaNavratuTest`, `VstupZkouskyTest`). Restart telefonu a zavření z přehledu ověřilo T1, chování je stejné jako po zabití procesů. Odchylky od návrhu v kap. 3.5. Nálezy cíleného ověření (odložená PRODUKČNÍ DB bez založené pokladny na vstupu nevarovala; napojení brány bez testu) jsou opravené a pokryté testy.
- **Stav T3 k 20. 12. 2026 večer (větev `feat/zkouska-vstup`, nepushnutá, přenesená na `main` 941d7a62 po #141):**
  - hotovo: kód, kritické testy (tester opus), průchod na emulátoru, dokumenty; recenze nad T3 (oponent, kontrolor-eet) a nad celým zkušebním režimem T1–T3 (bezpecak) proběhly a nálezy jsou opravené v posledním commitu (oponent [BLOKUJE]: přechod nad už založenou pokladnou ukazoval „pokladna není nastavená“ – teď se stav pokladny čte znovu při každém návratu; vstup posuzuje evidenci jako ostrý Prodej; texty podle kontrolora-eet; extra z cizího intentu v `try`);
  - **zbývá:** po přenosu na `main` pustit znovu všechny testy (JVM, Android host, iOS, obě sestavení, lint, `tools/ci`, kontroly APK a manifestu), jedno cílené ověření opravy [BLOKUJE] oponentem nad posledním commitem, případně krátký průchod opravené brány na emulátoru, pak text PR do `/tmp/pr-zkouska-t3-body.md` a ohlášení řídicí session;
  - vědomě ponecháno (drobné): `DrzakOstreCasti` bez výchozí továrny ViewModelů (komentář v kódu), stav ostré fronty se na přechodové obrazovce neukazuje, odesílání ostré tržby během zkoušky na skutečném telefonu neověřeno (jen počítadla sítě a teorie WorkManageru).
- **Dokumenty:** `13` bod 3, `16` kap. 7, `17` kap. 6 a poznámky v `12`, `27` a `32` jsou hotové v T1. V T3 hotové: `22` kap. 5, přepis `27` (jen místa o vývojářském režimu), `32` kap. 6.2 (M2) a 7.7, `06` F-12, `11`, `20` kap. 3.5, `25` kap. 9, `00`, `PRIVACY.md`.

## 6. Rizika

| Riziko | Opatření |
|---|---|
| Prodejce prodává naostro ve zkoušce (§ 24); u ostré pokladny pravděpodobnější než u v2 | kap. 3.4, dočasnost; seznam prodejů umožní tržby zaevidovat dodatečně, pozdní evidenci ani riziko podle § 24 neodstraní. `dat_trzby` = čas zadání, protože skutečný čas aplikace zadat neumí; jde o pozdní evidenci s nepřesným údajem e), seznam slouží jako doklad skutečného času (náš výklad; obdoba `26` D5 „platba dorazí po zrušení QR“, ne `25` kap. 0.9, kde se čas stisku zná) |
| Obsluha po návratu eviduje zkušební prodej naostro | přechodová obrazovka, bez které se ostrá navigace nesloží; omyl se opraví stornem bez zbytečného odkladu po zjištění (`03` kap. 2.3), odmítnutá tržba se nejdřív zařadí znovu |
| Zkouška zůstane v paměti telefonu otevřená | konec po 30 minutách na pozadí, barvy a pruh, dialog před prvním prodejem každého dne |
| Knihovny ve druhém procesu nepoběží | ověřit jako první krok T1; záloha varianta R |
| Recenzent návod nepochopí, aplikace je česky | příloha s přesnými popisky |

**Vynecháno:** přenos předvoleb do ostrého provozu, simulace výpadku, ukázkové stavy EET, anglické texty v aplikaci.

## 7. Rozhodnutí autora

| | Otázka | Rozhodnutí 19. 12. 2026 |
|---|---|---|
| Q 1 | Zrušit nikdy nenaprogramovaný vývojářský režim v release? | **A: ano** |
| Q 2 | Zkouška i na telefonu s ostrou pokladnou? | **Ano, jen dočasně:** „s podmínkou, že to je opravdu dobře vidět na displeji a při dalším zapnutí aplikace bude nutné znovu ručně zapnout. Prostě pokud existuje produkční databáze, tak testovací režim je jen dočasný do vypnutí aplikace. Samozřejmě lze ručně přepnout zpátky.“ |
| Q 3 | Kde zkoušku nabídnout? | **A: rozcestník na první obrazovce**; v3 přidává krok Certifikát a Nastavení |
| Q 4 | Jak důrazně připomínat? | **A: pruh, popisky a dialog před prvním prodejem po spuštění a každý den**; v3 přidává vlastní barvy |
| **Q 5** | **Povolit v kontrole manifestu jeden druhý proces (M2)?** | **A: ano, jen pro zkušební obrazovku** – ostré tržby se během zkoušky dál odesílají a po vypnutí je vždy ostrý provoz |

## Příloha: návod pro recenzenta (App access)

> **No login, certificate or bank account is required. The app UI is in Czech.**
> The app is a cash register for Czech market vendors. Live use needs a cash-register certificate that only Czech taxpayers can obtain through the Czech tax portal, so please use the built-in demo mode. In demo mode the app does not contact any server. Data stays on the device unless you export or share it. Demo sales are not real and are not reported to the tax authority.
>
> 1. Open the app. On the first screen tap **"Jen vyzkoušet (bez certifikátu)"** (Just try it, no certificate).
> 2. Tick the checkbox and confirm. Demo mode opens in orange colours.
> 3. The banner **"ZKUŠEBNÍ REŽIM"** (Demo mode) stays visible on every screen.
> 4. **Cash sale:** tap a preset item or enter an amount, then **"ZKOUŠKA – HOTOVĚ"**. A reminder appears before the first sale; tap **"Pokračovat ve zkoušce"** (Continue demo).
> 5. **QR sale:** enter an amount, tap **"ZKOUŠKA – QR"**, then **"Zaplaceno"** (Paid). The QR code is a sample and cannot be paid.
> 6. **History and cancellation:** open **"Historie"**, select a sale, tap **"Storno"** (cancels the sale by recording a negative amount).
> 7. **Daily closing and CSV export:** open the menu, then **"Uzávěrka"** and **"Export"**.
> 8. **Tax reporting states:** tap the status chip **"Zkouška – neodesílá se"** for an explanation.
> 9. **Leave demo mode:** tap **"Ukončit"** in the banner, then **"Ukončit zkoušku"** (End demo) in the dialog. The first screen opens again; tap **"Pokračovat ve zkoušce"** to continue the demo. Demo mode never starts by itself after the app is closed. Live use requires a real certificate.
>
> The app is not affiliated with the Czech Financial Administration.

Popisky se před odesláním porovnají s vydanou verzí.
