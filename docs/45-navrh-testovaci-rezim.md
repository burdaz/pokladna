# 45 – Návrh: zkušební režim ve vydané aplikaci

**Verze 2, 19. 12. 2026 – po review (oponent, bezpecak, kontrolor-eet), čeká na schválení autorem.** Jen návrh, žádný kód.

**Zadání autora (19. 12. 2026):** vydaná (release) aplikace má jít vyzkoušet bez produkčního certifikátu FS: recenzent Google Play, 12 povinných testerů, stánkaři na osahání. Autor tím souhlasí se změnou R22 a `13` bodu 3.

**Vazby:** `42` B1 · `27` (pojistka) · `16` kap. 7 · `17` kap. 6 · `36` kap. 2.5 · `34` · `40` · `41`, `43` (záloha, obnova) · `44` (výměna certifikátu).
**Značení:** **[Q n]** otázka autorovi (kap. 7) · **[neověřeno]** ověřit při realizaci. Cesty ke kódu jsou zkrácené na název souboru.

## 0. Shrnutí

1. První obrazovka na telefonu bez ostré evidence se zeptá, zda má uživatel certifikát. Kdo ho nemá, zvolí **„Jen vyzkoušet“**: aplikace se restartuje do zkušebního režimu s vlastní databází a ukázkovými údaji a jde hned prodávat.
2. Ve zkušebním režimu **není odesílač, klíč ani práce na pozadí**. Aplikace se při startu poskládá bez nich; není to podmínka, na kterou by šlo zapomenout.
3. Nic se nepředstírá: místo kódu FS stojí „Zkušební prodej, nic se neodeslalo“. QR kód neobsahuje účet, zaplatit nejde.
4. Režim nejde zapnout, jakmile v telefonu existuje jakákoli stopa ostré evidence. Odchod nabídne uložit seznam prodejů a zkušební data smaže.
5. **Schéma databáze se nemění a nepřibude závislost.** Tři PR, začnou až po obnově ze zálohy.

## 1. Varianty

| | Varianta | Pro | Proti |
|---|---|---|---|
| **A** | **Režim ve stejné aplikaci, DB PLAYGROUND v režimu `PLNY`, bez odesílání (doporučeno)** | recenzent zkouší přesně to, co se vydává; účtenka, PDF a export už PLAYGROUND označují jako TEST | nutné pohlídat záměnu se skutečným prodejem a přechod |
| B | Samostatná aplikace „TEST“ v obchodě | nejsilnější oddělení | neřeší přístup recenzenta k **hlavní** aplikaci; druhý záznam v obchodě, třetí ID v pojistce, dvojí vydávání |
| C | Playground FS s testovacím certifikátem | skutečné odpovědi FS | playground je podle FS **jen pro vývojáře, ne pro koncové uživatele**; mimo ČR nemusí odpovědět; `.p12` by byl v aplikaci |

## 2. Změna R22 a `13` bodu 3

| | Znění |
|---|---|
| **Původní** | `debug` = playground, `release` = produkce. Release umí playground jen v dočasném skrytém vývojářském režimu: DB `JEN_OVERENI`, ověřovací zprávy, žádný prodej. |
| **Nové** | `debug` = playground. `release` = **buď** produkce, **nebo** zkušební režim, nikdy obojí v jednom běhu. Zkušební režim má DB PLAYGROUND v režimu `PLNY`, smí prodávat a **nikdy nic neodesílá ani nepodepisuje, ani na playground**. Jde zapnout jen bez stopy ostré evidence. Vývojářský režim v release se ruší ([Q 1]). |

Beze změny: tržba se neodešle do jiného prostředí, než ve kterém vznikla; každé prostředí má vlastní DB; `debug` nesmí do PRODUKCE; brána B-2.

## 3. Návrh

### 3.1 Provoz jako vlastnost procesu

`OvereneProstredi` dostane `provoz: Provoz { VYVOJ, OSTRY, ZKUSEBNI }`; vzniká dál jen ve `vyhodnot`. `VstupyPojistky` přibude `zkusebniZnacka: Boolean = false`.

| Binárka a ID | Značka | `Provoz` | Jediná povolená DB | Odesílač |
|---|---|---|---|---|
| debug, `.debug` | ignoruje se | `VYVOJ` | PG/`PLNY` | PG |
| release, produkční | ne | `OSTRY` | PRODUKCE/`PLNY` | PRODUKCE |
| release, produkční | **ano** | `ZKUSEBNI` | PG/`PLNY` | **žádný** |
| ostatní | – | blokace P1–P6 beze změny | – | – |

**Opravit jako první:** `jeLadici` dnes znamená „prostředí je PLAYGROUND“ (`OvereneProstredi.kt:40`). Zkušební režim by tak v release zapnul ladicí logy (`Start.kt:37`) a diagnostiku, která posílá na playground (`PokladnaNavHost.kt:283`). Nově `jeLadici = provoz == VYVOJ`, k tomu `jeZkusebni` a `jeTest` (= ne `OSTRY`). Diagnostika, kontrola `.p12` a úroveň logu zůstanou u `jeLadici`; pruh a testovací texty přejdou na `jeTest`/`jeZkusebni`.

### 3.2 Graf bez odesílání

`modulyGrafu` (`Start.kt`) vybere vyčerpávajícím `when` podle `Provoz`:

| Služba | `VYVOJ`, `OSTRY` (`modulOdesilani`) | `ZKUSEBNI` (`modulZkusebni`) |
|---|---|---|
| `ParametryEet` | `ktorEetOdesilacFactory(…)`, `UlozisteKlicu` | `ParametryEet.bezOdesilani(planovac, verze)` z `core`: vytvoření odesílače i podepisovače vyhodí `IllegalArgumentException` |
| `SpravaKlicu` | `SpravaKlicuPlatforma` | náhrada, každý import odmítne |
| trezor | AndroidKeyStore a soubor | `NepodporovanyTrezor` (přesun z `iosMain`); PG ho ignoruje (`KrokZarizeni.kt:239`), PRODUKCI nepustí |
| pozadí, síť, oznámení | WorkManager, `SitAndroid` | `PlanovacPozadiLog`; `spustPraciNaPozadi` skončí hned |
| obsah QR | `QrPlatba::sestav` | `QrPlatba::ukazka` (kap. 3.6) |

- `SpravaKlicu` (`AppModule.kt:48`) a `UlozisteKlicu` (`ModulyProstredi.kt:127`) se přesunou ze společných modulů do `modulOdesilani`. Plánovač, trezor a `produkcePovolena` (jen `OSTRY`) vybírá podle `Provoz` platformní část (`PokladnaDi.android.kt:55–66`); dnes je dodává každému povolenému startu.
- **Druhá, nezávislá vrstva:** v DB není certifikát, takže fronta první pokus vůbec neprovede (`FrontaEet.kt:990`).
- Práce naplánovaná z ostrého procesu skončí bez účinku (`PokladnaWorkerFactory.kt:50`); po návratu ji `poStartu` založí znovu. Test.

### 3.3 Co se zapisuje a co uživatel vidí

**Simulovaný výsledek se do DB nezapisuje.** `POTVRZENA` vyžaduje pokus `PRIJATO` a POK (`Trzba.sq:187`), pokus vyžaduje certifikát. Tržba zůstane `CEKA` bez pokusu. Prodej, storno i uzávěrka nad ní v PG fungují už dnes.

Uživatel ale nesmí nikde číst, že tržba **čeká** nebo se **odešle**: pro toho, kdo si režim splete, by to bylo falešné ujištění. Stav čte UI na víc místech, proto výčet:

| Místo | Dnes | Ve zkušebním režimu |
|---|---|---|
| chip a pruhy fronty | `Jadro.fronta` | náhrada `ZkusebniFronta` (nic nečeká, žádná blokace); text „Zkouška – neodesílá se“ |
| potvrzení (`radekEet`) | stav tržby | „ZKUŠEBNÍ PRODEJ – nic se neodeslalo finanční správě“, bez zelené barvy |
| Historie (`HistorieObsah.kt:300`) | „Čeká“, po 48 h červeně; filtry „Čeká“, „Přijato“ | chip „Zkouška“; filtry podle stavu EET skryté |
| pruh odložené DB (`ProdejPruhy.kt:187`, jde z `core.upozorneni`) | „může obsahovat neodeslané tržby“ | skrytý |
| opakované „Zaplaceno“ (`strings_qr.xml:62`), dialog času (`strings_cas.xml:22`) | „platba už je zaevidovaná“, „tržba se zaeviduje až…“ | „Tento zkušební prodej už je uložený.“ / „Zkušební prodej se uloží až po vyřešení času.“ |
| Detail (karta EET) | stav z DB | stejná věta jako potvrzení |
| QR „Zaplaceno“, obnovený prodej (`strings_qr.xml:56, 69`) | „odešle se do EET“ | „Zkušební platba. Nic se neplatí a nic se neodešle.“ / „Zkušební prodej je uložený. Finanční správě se neodesílá.“ |
| uzávěrka, export | „čeká N“ | „Zkušební, neodesláno: N“ |
| Stav EET | fronta | odstavec, co v ostrém provozu znamená potvrzeno, čeká a odmítnuto; bez ukázkových kódů a falešných stavů |

**Test:** každé místo z tabulky ukáže ve zkoušce vlastní text (vyjmenované klíče, ne plošný zákaz slov).

**Účtenka a PDF** (až bude v aplikaci, `42` B2). Rozhoduje prostředí DB, model zůstává, mění se texty: nahoře i dole „ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ“, místo „EET: čeká na potvrzení“ (`SestaveniUctenky.kt:108`) „Tržba nebyla zaevidována“, „Zkouška č.“ místo „Doklad č.“, titul „Zkušební výtisk“, prodejce „UKÁZKA – zkušební stánek“ bez IČO, EIČ se nezobrazí.

**Trasy:** celá trasa `Onboarding` (údaje pokladny i certifikát), test spojení, záloha a diagnostika ve zkušebním grafu nejsou; jejich volání z Nastavení, Potvrzení a Stavu EET (`PokladnaNavHost.kt:251, 257, 270`) se musí vypnout také, jinak aplikace spadne.

### 3.4 Aby si prodejce zkoušku nespletl (hlavní riziko)

| Kde | Odlišení |
|---|---|
| všechny obrazovky | výrazný pruh **„ZKUŠEBNÍ REŽIM – tržby se neevidují“**, nejde zavřít; je v kořeni `PokladnaApp`, nová obrazovka ho nemůže vynechat |
| vstup | „Zkušební prodeje se neposílají finanční správě a nejsou zaevidované. Ze zkušebního režimu je nejde odeslat ani později. Nepoužívejte je pro skutečný prodej: za nezaslání tržby hrozí pokuta až 500 000 Kč (§ 24 zákona č. 180/2026 Sb.).“ a zaškrtnutí „Rozumím. V tomto režimu nebudu přijímat skutečné platby.“ |
| prodej | tlačítka „ZKOUŠKA – HOTOVĚ“ a „ZKOUŠKA – QR“, nadpis po prodeji „Zkušební prodej“ |
| **před uložením** prvního prodeje po spuštění a každého dalšího dne | dialog „Tohle není ostrý provoz. Skutečnou tržbu takto nezaevidujete.“ → [Pokračovat ve zkoušce] / [Přejít na ostrý provoz] ([Q 4]); pamatuje si ho jen paměť procesu |
| historie, uzávěrka | nadpisy „Zkušební historie“, „Zkušební uzávěrka“ |
| export, PDF | `TEST` v názvu souboru i v obsahu (už je) |

**Opačný směr:** ostrá tržba se do zkušebních dat nedostane, protože každý proces smí otevřít jedinou DB (`RelaceDb.kt:146`; `db_info`, trigger `trzba_vznik`). Zkušební se nedostane k FS, protože odesílač neexistuje a prostředí tržby by nesouhlasilo (`FrontaEet.kt:659`). Čísla se nekříží: zkouška má Z = 0, ostrý provoz 1–9.

### 3.5 Vstup, odchod a kde je volba uložená

**Rozhoduje výpis adresáře DB**, ne nastavení aplikace. Jedna čistá funkce v `core`:

```
existuje jakýkoli soubor „pokladna-produkce.*“   → OSTRY     (DB, odložená, příznak, snímek, rozdělaná obnova)
jinak existuje „pokladna-playground.zkusebni“    → ZKUSEBNI
jinak, i při chybě čtení                         → OSTRY     (nejistota nikdy nevede do zkoušky)
```

- Aktualizace přes v0.1.0 má `pokladna-produkce.db`, takže zůstane ostrá. Totéž poškozená DB, odložená DB i přerušená obnova.
- **Chyba čtení značky nesmí jít do `VstupyPojistky.chybaCteni`**: to je blokace P1 a zastavila by ostrý prodej. Jen se zaloguje. Neexistující adresář = „bez stopy“.

**Rozcestník** na první obrazovce, ještě před odpovědností a založením ostré DB ([Q 3]): „Máte certifikát finanční správy (soubor .p12)?“ → [Ano, začít naostro] · [Mám zálohu] (přidá obnova) · [Jen vyzkoušet (bez certifikátu)] s textem „Tržby se neevidují. Pro skutečný prodej nepoužívejte.“

**Vstup** (pod zámkem `RelaceDb`), všechny podmínky musí platit:

1. otevření PRODUKCE právě vrátilo `Chybi`, bez odložených, a nový úspěšný výpis nemá ostrou stopu;
2. trezor **výslovně** hlásí, že značka instalace PRODUKCE a záznam času FS chybí (`Chybi`); nedostupný trezor = nejde zapnout;
3. smazat zbytky PG, zapsat značku a `fsync` souboru i adresáře, zablokovat otevírání DB v tomto procesu, restartovat.

**Ukázková data** vzniknou uvnitř otevření DB (`otevriCore`, `ModulyProstredi.kt:85`) ještě před vrácením `Ok`, jinak by `StartViewModel.kt:56` odskočil do prvního nastavení: pokladna `UKAZKA` (EIČ `CZ00000019` jen jako technická hodnota, nikde se neukazuje), prodejce, ukázkový účet a tři předvolby. Pokladna se zapisuje poslední, předvolby jen do prázdné tabulky, takže přerušení se dokončí příště.

**Odchod** (Nastavení nebo dialog): ukáže počet, součet a období zkušebních prodejů a řekne: „Přijali jste během zkoušky skutečné peníze? Tyto tržby nejsou zaevidované. Uložte si jejich seznam a co nejdřív je zadejte v ostrém provozu jako nové prodeje. Budou zaevidované pozdě a s časem zadání, seznam si proto uschovejte. Zkušební data se smažou.“ → [Uložit seznam] / [Smazat a přejít] / [Zpět]. Seznam je dnešní neúplný roční export (`40`), za každý rok se zkušebními prodeji; po jeho uložení se dialog ukáže znovu. Po [Smazat a přejít] zavřít jádro → **smazat značku (jediný rozhodující krok)** → restart → první nastavení.

| Kdy skončí proces | Co nastane |
|---|---|
| před zápisem značky | nic se nezměnilo |
| po zápisu značky | příští start je zkušební |
| před smazáním značky při odchodu | zkouška trvá |
| po smazání značky | příští start je ostrý a zbylé soubory zkoušky smaže |

- **Úklid** jen v `OSTRY`, pod stejným zámkem jako vstup a po **novém úspěšném výpisu bez značky** (nebo s ostrou stopou). Maže soubory typem, jehož regex připouští jen `pokladna-playground.`; stávající regexy se nerozšiřují. Zkušební PDF a CSV v `cacheDir` nechá jejich vlastnímu úklidu: nesou TEST a jen ukázkové údaje.
- **Restart:** `makeRestartActivityTask` a ukončení procesu [neověřeno]. Nepovede-li se, zůstane obrazovka „Zavřete a znovu otevřete aplikaci“ bez návratu k prodeji.
- **Uložené obrazovky:** `MainActivity` uloží `Provoz` do `Bundle`; při neshodě předá `null` už do `super.onCreate`. Chybějící údaj = `OSTRY`.
- **U založené ostré pokladny režim zapnout nejde** ([Q 2]). Právě tam by záměna znamenala nezaevidovanou tržbu.
- V ostrém prvním nastavení se u otázky „Používali jste aplikaci dříve?“ doplní „Zkušební režim se nepočítá.“

### 3.6 QR

Dnešní testovací QR obsahuje platný IBAN a `TEST` jen ve zprávě (`Spayd.kt:83–92`), takže **ho jde zaplatit**. Zkušební režim proto platební kód vůbec nesestaví:

- obsah je pevný text `ZKUSEBNI REZIM - NELZE ZAPLATIT`, bez `SPD*`, účtu, částky a VS; přes kód nápis „UKÁZKA – NELZE ZAPLATIT“, místo čísla účtu „účet: ukázka“;
- mění se jediné místo (`Jadro.kt:213`); sestavovač QR bude **povinný parametr bez výchozí hodnoty**, aby zapomenuté přepojení neprošlo překladem;
- „Zaplaceno“, zrušení i nedokončená platba fungují jako v ostrém provozu. `debug` si skutečný SPAYD nechá.

QR ve zkoušce se má vydat až s QR v produkci (PR #117), jinak by ukazovala funkci, kterou ostrá verze nemá.

### 3.7 Záloha a obnova

Zkušební data se **nezálohují** (nabídka ani karta se neukáže) a obnova je jen v ostrém procesu. PG zálohu produkce odmítá už podle `43` kap. 3.1. Dočasné soubory obnovy začínají `pokladna-produkce.`, takže přerušená obnova zkoušku zablokuje bez dalšího kódu (test, aby to změna názvů neporušila).

### 3.8 iOS (výhled)

Společný kód je použitelný. Chybí čtení značky v iOS adaptéru a přechod: iOS neumí aplikaci restartovat, uživatel ji zavře ručně. Řeší fáze „iOS release“, do té doby se volba na iOS neukazuje.

## 4. Pojistky a CI

**Nic se neuvolňuje:** P1–P8, brána B-2, manifest, `check-apk-prostredi.sh` i `check-apk-vyvoj.sh` zůstávají. `kontrola-prostredi.sh` se jen rozšíří, obojí i v `--samotest`:

- **P1:** čtení značky (`ctiZkusebniZnacku(`) jen v adaptérech `VstupyPojistky.{android,ios}.kt`;
- **P3:** `KlicoveUloziste(`, `SpravaKlicuPlatforma(` a `PlanovacWorkManager(` jen ve vyjmenovaných souborech (dnešní definice, `modulOdesilani`, `PokladnaDi.android.kt`, diagnostika), aby je nikdo nevrátil do společného modulu.

| Co drží | Test |
|---|---|
| tabulka z 3.1; release + značka → `jeLadici == false`; chyba čtení značky → `OSTRY`, ne blokace | `PojistkaProstrediTest` |
| zkušební graf nemá klíče, továrnu ani WorkManager; ostrý je má | `KoinModulyTest`, `KoinVerifyTest` |
| prodej s uměle vloženým certifikátem: žádné volání, žádný řádek `pokus_odeslani` | `core` |
| výpis adresáře → provoz; úklid se nedotkne PRODUKCE ani živé zkoušky | `core` (skutečný adresář) |
| zkušební graf + platný IBAN → nové i obnovené QR bez `SPD`, IBAN a VS | `shared` |
| vstup odmítnut: odložená DB, rozdělaná obnova, značka v trezoru, nedostupný trezor | `shared` |
| emulátor, release APK: celý průchod se záznamem sítě (žádný dotaz na FS), zabití procesu v každém kroku, aktualizace přes v0.1.0 | ruční protokol; **Motorola s ostrou evidencí se nepoužije** |

## 5. Rozdělení na PR

Vstup do režimu se otevře až v posledním PR; vydání mezi nimi nic nezmění.

| PR | Rozsah | Závisí na | Agenti |
|---|---|---|---|
| **T1** základ (M) | `core`: značka, rozpoznání provozu, úklid, `bezOdesilani`, `QrPlatba.ukazka`; `shared`: `Provoz`, oprava `jeLadici`, dva grafy; CI P1 a P3. Bez UI | obnova `core` (`43` Z3a, Z3b), výměna certifikátu a PR A (`44`) | koder sonnet, **tester opus**, oponent, **bezpecak**, kontrolor-eet |
| **T2** vzhled a texty (M) | pruh, popisky, všechna místa z 3.3 včetně uzávěrky a exportu, QR, vypnuté trasy | T1, obnova UI (Z3c), UZ1, EX1a, `44` PR B, QR #117 | designer, tester, oponent, **kontrolor-eet** |
| **T3** vstup a odchod (M) | rozcestník, dialogy, restart, ukázková data, průchod na emulátoru, návod, dokumenty | T2 | designer, **tester opus**, oponent, **bezpecak**, kontrolor-eet, dokumentarista |

- **Kdy začít:** návrh lze schválit hned, kódovat až **po celé obnově (Z3c) a výměně certifikátu**. Mění stejné soubory (`Nastaveni*`, `PokladnaNavHost.kt`, `AppModule.kt`, první nastavení, názvy souborů DB) a obnova má přednost. Souběžně s nimi nespouštět nic.
- Hotovo musí být před uzavřeným testem v Google Play (`42` kap. 9); vlastní provoz autora na režimu nezávisí.
- `debug` značku ignoruje, zkoušku jde spustit jen v release APK na emulátoru; vzhled přes preview.
- **Dokumenty (T3):** `13` bod 3, `16` kap. 7 a R22, `17` kap. 6, `27`, `06` F-12, `11`, `20` kap. 3.5, `25` kap. 9, `12`, `00`, `PRIVACY.md` (místní log a uložené soubory odchod nesmaže), věta o R22 v `CLAUDE.md`.

## 6. Rizika

| Riziko | Opatření |
|---|---|
| Prodejce prodává naostro ve zkoušce (§ 24) | kap. 3.4; nepozornost jde jen omezit. Seznam prodejů při odchodu umožní tržby zaevidovat dodatečně; pozdní evidenci ani riziko podle § 24 neodstraní. `dat_trzby` = čas zadání (náš výklad, obdoba `25` kap. 0.9) |
| Nová mazací cesta v adresáři s evidencí | úzký typ, jen PG, jen v ostrém procesu, test nad skutečnými soubory, bezpecak |
| Změna pojistky zablokuje ostrý provoz | chyba značky není blokace, T1 samostatně, průchod release na emulátoru |
| Recenzent návod nepochopí, aplikace je česky | příloha s přesnými popisky |

**Vynecháno:** přenos předvoleb do ostrého provozu, simulace výpadku, ukázkové stavy EET, barevný rám, anglické texty v aplikaci.

## 7. Otázky pro autora (doporučená první)

1. **[Q 1] Zrušit nikdy nenaprogramovaný vývojářský režim v release?** **A: ano** – používal by tentýž soubor databáze a ověřovací zprávy na playground umí testovací aplikace. · B: ponechat – dva režimy by se musely vylučovat.
2. **[Q 2] Má jít zkouška zapnout i na telefonu s ostrou pokladnou?** **A: ne.** · B: ano, s návratem zpět – zaučení brigádníka na stejném telefonu, ale přímo hrozí nezaevidované tržby.
3. **[Q 3] Kde zkoušku nabídnout?** **A: rozcestník na první obrazovce** – nic se nemění na zakládání ostré evidence, které prošlo ostrým testem; kdo zvolí „naostro“ bez certifikátu, zkoušku už nezapne, dokud aplikaci nepřeinstaluje. · B: navíc i v kroku Certifikát – ostrá databáze by se musela zakládat později, větší zásah do prvního nastavení.
4. **[Q 4] Jak důrazně připomínat, že jde o zkoušku?** **A: pruh, popisky tlačítek a dialog před prvním prodejem po spuštění a každý den.** · B: navíc po 14 dnech prodej zastavit – jistější, ale obtěžuje testery. · C: jen pruh a popisky.

## Příloha: návod pro recenzenta (App access)

> **No login, certificate or bank account is required. The app UI is in Czech.**
> The app is a cash register for Czech market vendors. Live use needs a cash-register certificate that only Czech taxpayers can obtain through the Czech tax portal, so please use the built-in demo mode. In demo mode the app does not contact any server. Data stays on the device unless you export or share it. Demo sales are not real and are not reported to the tax authority.
>
> 1. Open the app. On the first screen tap **"Jen vyzkoušet (bez certifikátu)"** (Just try it, no certificate).
> 2. Tick the checkbox and confirm. The app restarts. If it does not reopen by itself, open it again.
> 3. The banner **"ZKUŠEBNÍ REŽIM"** (Demo mode) stays visible on every screen.
> 4. **Cash sale:** tap a preset item or enter an amount, then **"ZKOUŠKA – HOTOVĚ"**. A reminder appears before the first sale; tap **"Pokračovat ve zkoušce"** (Continue demo).
> 5. **QR sale:** enter an amount, tap **"ZKOUŠKA – QR"**, then **"Zaplaceno"** (Paid). The QR code is a sample and cannot be paid.
> 6. **History and cancellation:** open **"Historie"**, select a sale, tap **"Storno"** (cancels the sale by recording a negative amount).
> 7. **Daily closing and CSV export:** open the menu, then **"Uzávěrka"** and **"Export"**.
> 8. **Tax reporting states:** tap the status chip **"Zkouška – neodesílá se"** for an explanation.
> 9. **Leave demo mode:** **"Nastavení"** (Settings) → **"Přejít na ostrý provoz"**. Demo data is deleted and first-run setup opens. Going further requires a real certificate.
>
> The app is not affiliated with the Czech Financial Administration.

Popisky se před odesláním porovnají s vydanou verzí.
