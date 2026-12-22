# 50 – Návrh: kombinovaná platba hotově + QR (REQ 22)

Stav: **implementováno ve větvi `feat/kombinovana-platba` (automatické testy a průchod na emulátoru hotové, kap. 6), čeká na PR.** Schváleno autorem 22. 12. 2026, všude varianta A včetně rizika z kap. 2.5 (návrh nad `main` c512e44c; kap. 1 popisuje stav před realizací). Navazuje na `06` kap. 5.1–5.2, `25` kap. 5.1–5.4, `36` kap. 2.6, 5.3, 5.4 a 10.1, `43` kap. 2.4.

## 0. Shrnutí

- Část se zaplatí hotově (celé Kč), zbytek QR; vznikne **jedna tržba na celou částku** a jedna datová zpráva.
- **Core kombinaci už umí.** Chybí jen případ „hotovost jsem převzal, QR nepřišlo“.
- **Chybí UI:** zadání hotové části, rozpad na QR obrazovce a kartách, dialogy s hotovostí.
- **Schéma DB se nemění**, nová závislost žádná.
- Autor schválením přijal i **riziko pozdějšího času tržby** (kap. 2.5). Rozhodnutí jsou v kap. 9.

## 1. Audit

Cesty: `core` = `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core`, `shared` = `shared/src/commonMain/kotlin/cz/ok3nko/pokladna`.

### 1.1 Hotové, neměnit

| Oblast | Kde |
|---|---|
| Rezervace s hotovou částí a limity | `core/prodej/ProdejServiceImpl.kt:92–133` |
| Zaplaceno: kontrola částek, jedna tržba s rozpadem | `ProdejServiceImpl.kt:135`, `:635–689` |
| QR po restartu řady a po obnově, včetně rozpadu | `ProdejServiceImpl.kt:170–232` |
| QR kód zní jen na QR část | `core/qr/QrPlatba.kt:57, 66, 97` |
| K1 u kombinace zapíše stisk i při „Ne“, po volbě Z se ukáže karta propadlé QR | `shared/zarizeni/RozhodnutiZarizeniViewModel.kt:227–259` |
| Storno, historie, detail | `shared/storno/StornoViewModel.kt:475–494`, `shared/historie/DetailObsah.kt:281` |
| Účtenka: dva řádky s částkami | `core/uctenka/SestaveniUctenky.kt:80–98` |
| Uzávěrka a export: hotově a QR zvlášť | `Trzba.sq:408–435`, `core/export/ExportGenerator.kt:151–162` |
| Zkušební režim: týž tok, místo platného QR pevná ukázka | `shared/di/ModulyProstredi.kt:150`, `core/qr/QrPlatba.kt:87` |

**Požadavek na `feat/tisk-jadro`: žádný.** Stačí zachovat testy `kombinace` v `UctenkaTextTest.kt`.

### 1.2 Chybí nebo je pro kombinaci špatně

| Co | Kde |
|---|---|
| Prodej převzaté hotovosti při zrušení QR neexistuje | `core/prodej/ProdejService.kt` |
| Relace posílá `castHotove = 0`; po nejasném výsledku kombinaci nepozná | `shared/jadro/ProdejRelace.kt:247, 267` |
| Účet a limit QR se ověřují na celkovou částku | `shared/prodej/ProdejViewModel.kt:539` |
| Hotovou část nejde zadat | `shared/prodej/ProdejObsah.kt:553–607` |
| QR obrazovka, karty a dialogy rozpad neukazují | `shared/qr/QrObsah.kt:319–363`, `shared/prodej/ProdejQrObsah.kt:81, 101, 145–194` |
| K1 se ptá na celkovou částku, v bance je jen QR část | `shared/zarizeni/RozhodnutiZarizeniObsah.kt:195, 220` |

## 2. Core: zrušit QR a prodat převzatou hotovost

### 2.1 Varianty

| | Popis | Hodnocení |
|---|---|---|
| **A (doporučeno)** | Jedna atomická operace: číslo QR propadne a vznikne tržba na převzatou část | Pád nenechá zrušení bez tržby ani dvojí tržbu. Odpovídá `36` kap. 5.3. |
| B | UI zavolá `zrusQr` a pak `prodejHotove` | Pád mezi kroky ztratí hotovost, částku musí zadat UI. |
| C | Evidovat hotovost hned při převzetí | Změna schématu a dvě tržby na jeden nákup. Odporuje zadání. |

### 2.2 API

```kotlin
// ProdejService
suspend fun zrusQrProdejHotove(poradCis: String): ProdejVysledek<NovaTrzba>
suspend fun odmitniPropadlouQrProdejHotove(poradCis: String): ProdejVysledek<NovaTrzba>
```

Částku bere core z rezervace (`celkem − castka_qr`), UI ji neposílá. `zrusQr` a `odmitniPropadlouQr` zůstávají pro prosté zrušení. Pro QR **po obnově** nová operace nevzniká, stačí text (kap. 4.5).

### 2.3 Průběh (jedna transakce)

```
transakce(poCommitu = poRezervaci / prepocitejPropadleQr) {
  prideleni(HOTOVE, kontrola, sestavData = Data na hotovou část)
    kontrola: rezervace existuje / je způsobilá  → jinak RezervaceNeplatna, UzVyrizeno
              není zapsaný stisk Zaplaceno       → jinak ZaplacenoPredRestartem (jen zrusQr…)
              hotová část > 0                    → jinak NeplatnyVstup(CastHotoveNeplatna)
  staré číslo:
    zrusQr…   propadnout (důvod jako zrusQr), smazat položky, audit CISLO_PROPADLO
    propadlá  smazat položky, audit qrPoRestartuOdmitnuta
  vlozTrzbu(hotove = X, qr = 0), bez položek
  audit OPRAVA_PLATBY "hotovost;zaevidovano=<nové>;puvodni=<staré>"
  Interni.Ok(nova, ok.stav, TrzbaId(id))
}
```

- **`Interni.Ok` musí nést `stav` i id tržby.** Bez nich se nezapíše trezor řady a nespustí první pokus EET (`ProdejServiceImpl.kt:534–536`).
- **Číslo:** nové, účel `HOTOVE`, rok podle okamžiku prodeje. Staré propadne, protože jako VS už bylo na QR kódu.
- **Data EET:** `celk_trzba` = hotová část, serializace jednou.
- **Položky:** žádné, jejich součet by neseděl s částkou (`ValidaceProdeje.kt:35`). Bylo-li v rezervaci spropitné, nepřenáší se jen jeho položka; hotová částka ho obsahuje.
- **Vazba na staré číslo** je jen v auditu. Prefix `hotovost;` neodpovídá tvaru `obnova;zaevidovano=`, dotazy tedy QR nepovažují za zaevidovanou.
- **CI:** zápisy zůstávají v povolených souborech, allowlisty se nemění.

### 2.4 Selhání a souběh

| Situace | Výsledek |
|---|---|
| Odmítnutí nebo chyba | Čísla, rezervace a tržby beze změny. Audit přibýt může (nevěrohodný čas, `RESTART_RADY`) |
| Restart řady zjištěný touto operací | Commitne se audit `RESTART_RADY` a vystaví se rozhodnutí o zařízení. Stisk Zaplaceno se nezapíše. Výsledek `RestartRady` |
| Rozhodnutí o zařízení už čeká | `ZarizeniNeovereno`, nic se nezapíše |
| Dvojí stisk | Relace pustí jednu operaci; core podruhé vrátí `RezervaceNeplatna` / `UzVyrizeno` |
| Pád před commitem / po commitu | Karta Nedokončená QR / karta poslední tržby |
| Nejasný výsledek | Dohledat poslední tržbu: nové id, typ `PRODEJ`, `celkem` = hotová část. Rozpad `HotovaTrzba` nenese, API se nerozšiřuje |

### 2.5 Čas tržby: přijaté riziko

- **`dat_trzby` = okamžik potvrzení prodeje**, ne převzetí hotovosti. Dřívější čas nedovolí `trzba_shoda_cisla` (`Trzba.sq:130`).
- Na QR obrazovce jde o minuty. U Nedokončené QR po restartu aplikace a u propadlé QR mohou jít hodiny i dny.
- **Nejednotnost:** pozdě zaevidovaná QR po restartu řady nese čas stisku Zaplaceno, hotovost ne. U hotovosti žádný okamžik převzetí zapsaný není; sjednocení by znamenalo změnu schématu.
- Dialog na kartách proto ukáže čas přidělení čísla a větu „Tržba se zapíše s dnešním časem“.
- **Autor toto riziko 22. 12. 2026 výslovně přijal** s tím, že aplikace na pozdní evidenci upozorní.

**Jedna zpráva u kombinace** platí pro platbu provedenou současně (PP str. 11); postupné platby jsou samostatné tržby (PP str. 10, `03` kap. 1.3). Nedokončenou QR po hodinách necháváme dokončit jako jednu tržbu a karta jen vyzve k okamžitému vyřešení [náš výklad].

## 3. Zadání rozpadu

| | Kde | Hodnocení |
|---|---|---|
| **A (doporučeno)** | Textové „Část hotově“ na řádku částky → sheet s číselníkem | Běžný prodej se nezpomalí (`36` kap. 2.6). |
| B | Volba až na QR obrazovce | Číslo je už přidělené, změna částky znamená novou rezervaci. |
| C | Dotaz při každém stisku QR | Krok navíc u každé QR platby. |

```
Celkem 250 Kč
Hotově   [ 100 ] Kč
Zbytek QR  150 Kč
[ číselník ]
[ Zobrazit QR na 150 Kč ]      Zpět
```

- Jen celé Kč, `0 < hotově < celkem`; haléře nese QR. QR část nejvýš 9 999 999,99 Kč.
- Při neplatném vstupu je tlačítko neaktivní a důvod je pod polem.
- „Část hotově“ je vidět, je-li QR zapnutá, a aktivní za podmínek tlačítka QR při celku nad 1 Kč (číselník při psaní neposkakuje). Ustoupí, dokud je vidět karta QR nebo připomínka hotovosti. Stojí na řádku částky (vlastní řádek pod tlačítky by vzal místo pruhům a košíku); částka se kvůli němu zmenší jen tehdy, když by se nevešla na jeden řádek.
- Připomínka převzaté hotovosti dočasně schová předvolby a číselník (jako karta času), aby byla vidět celá; vrátí se po „Rozumím“. Číselník ustoupí i kartě nejasného výsledku. Karta QR je nad pruhy fronty a certifikátu.
- Dál stejná cesta jako QR: ověření účtu na QR část, `rezervujQr(…, castHotove)`. `qrOkamzita` se nemění.
- Zpět rozpad zahodí, košík zůstane. Spropitné UI dnes nemá, je mimo rozsah.

**Celé Kč hlídá jen UI, core ne.** Kontrola v core by rozbila `QrLimitCastkyTest.kt:22`, který limit QR ověřuje hotovou částí 5 000 000,01 Kč. Částku zadává jediný číselník, přínos je malý.

## 4. Obrazovky a dialogy

Změny platí jen pro kombinaci; čistá QR zůstává beze změny. Texty o penězích dostanou zkušební variantu přes `MistoZkousky`.

### 4.1 Převzetí a Zaplaceno

**Pořadí:** vidím odeslanou QR → převezmu hotovost → Zaplaceno.

- **QR obrazovka:** velká částka = QR část. Pod ní „Po zaplacení QR převezměte hotově 100 Kč · celkem 250 Kč“.
- **Dialog Zaplaceno:** „Vidíte odeslanou platbu 150 Kč a máte hotově 100 Kč?“ Vznikne tržba na 250 Kč.
- **QR přišla, ale zákazník hotovost nemá:** nerušit. Potvrdit Zaplaceno a hned stornovat 100 Kč hotově v detailu tržby (Historie). Tuto radu nese dialog Zaplaceno i dialog zrušení.
- **Dialog Zpět** doplní k `qr_leave_text`: „Převzatých 100 Kč zatím není zaevidováno.“

### 4.2 Zrušení na QR obrazovce a u karty Nedokončená QR

```
Zrušit QR platbu 150 Kč?
Nejdřív ověřte, že platba nepřišla. Pokud přišla, nerušte a dejte Zaplaceno.

QR přišla, ale zákazník hotovost nemá: nerušte. …          (rada z kap. 4.1)

[ Jen zrušit QR ]
  Hotovost vraťte, nebo prodejte celý nákup (250 Kč) hotově. Není-li v košíku, zadejte ho znovu.
[ Prodat jen za 100 Kč hotově ]
  Zbytek 150 Kč zákazník nezaplatí, zaeviduje se jen hotovost.
[ Zpět ]
```

- **Jen zrušit QR** = `zrusQr`, košík zůstane. V Prodeji se ukáže připomínka „Převzatá hotovost“: „Převzali jste 100 Kč? Vraťte je, nebo prodejte celý nákup za 250 Kč tlačítkem Hotově a doberte 150 Kč. Není-li nákup v košíku, zadejte ho znovu.“
- **Částky v připomínce i u „Jen zrušit QR“ jsou stejné jako na tlačítku Hotově** (U9, `36`): celý nákup = `zaokrouhlenaHotovost(celkem)`, doplatek = `zaokrouhlenaHotovost(celkem) − hotově`. Z 250,50 Kč se 100 Kč převzatými je to „celý nákup za 251 Kč“ a „doberte 151 Kč“. Je-li doplatek 0 (převzato 250 z 250,49 Kč), věta o dobrání se vynechá. QR část a „celkem“ na kartách zůstávají přesné.
- **Karta Nedokončená QR:** „Doklad č. X: QR 150 Kč · hotově 100 Kč (celkem 250 Kč), číslo přiděleno: …. Vyřešte hned: pokud zákazník platbu odeslal, zvolte Dokončit a Zaplaceno.“ Dialog z karty má první větu zakončenou „nerušte, zvolte Dokončit a Zaplaceno.“ a navíc „Číslo QR č. X přiděleno: ….“ a „Tržba se zapíše s dnešním časem.“ (kap. 2.5).
- **Neznámé částky** (karta jen z upozornění, `ProdejViewModel.kt:389`): pouze „Jen zrušit QR“ s obecnou větou „Pokud jste převzali hotovost, vraťte ji, nebo zadejte celý nákup znovu a prodejte ho Hotově.“

### 4.3 Propadlá QR po restartu řady

Vlastní texty, protože se nic neruší:

- **Karta** a **Platba přišla:** rozpad a otázka „Přišlo 150 Kč a máte hotově 100 Kč?“
- **Platba nepřišla:** „Odmítnout platbu, hotovost vracím“ (`odmitniPropadlouQr`) | „Prodat jen za 100 Kč hotově“ | Zpět.
- **Dialog Platba nepřišla** nese varování „Pokud jste platbu zaevidovali v jiné kopii nebo na jiném zařízení, nepokračujte.“, čas přidělení a větu „Tržba se zapíše s dnešním časem.“

### 4.4 Rozhodnutí o zařízení

- **K1:** otázka i potvrzení uvádějí QR část. Potvrzení „Ne“ u kombinace nesmí tvrdit, že číslo propadne bez náhrady: „Po volbě čísla zařízení se ukáže karta této platby. Hotovost 100 Kč vyřešte na ní, neprodávejte ji zvlášť.“
- **Klon „originál prodává dál“:** rezervace propadne bez karty (`VolbaZ.kt:143–145, 479–490`). Je-li otevřená kombinovaná, ukáže se u volby věta: „Otevřená QR platba zde propadne. Převzatých 100 Kč vraťte, nebo zaevidujte jen na jednom telefonu.“ Dialog dnes rezervaci čte jen u `RESTART_RADY` (`RozhodnutiZarizeniViewModel.kt:182`), u klonu ji musí načíst také.

### 4.5 Obnova ze zálohy

- **Karta po obnově** zná jen celkovou částku. Zaevidovat funguje. Dialog Neevidovat doplní: „Jen pokud jste část převzali hotově a není zaevidovaná, ani na starém telefonu, zaevidujte ji prodejem Hotově.“
- **`restore_warning_qr`** rozliší tři případy: QR přišla (co starý telefon nezaevidoval: QR část novým QR prodejem, převzatá hotovost Hotově) / nepřišla (hotovost vrátit nebo prodat Hotově) / nabídne-li se karta, použít jen ji.

### 4.6 QR peníze dorazí po zrušení

Nový QR prodej, kód neukazovat, hned Zaplaceno. **Částka je jen QR část**, je-li hotovost už zaevidovaná nebo vrácená. Jinak by součet tržeb převýšil přijaté peníze.

## 5. Relace a vlastník výsledku

Prodej i QR obrazovka sledují stejný stav relace. Nová operace jde spustit z obou, proto musí být jasné, komu výsledek patří.

- **Jeden nový typ** `TypOperace.QR_PRODEJ_HOTOVE` (`vytvariTrzbu` i `meniRezervaci`). Operace nese **původní číslo** a **vlastníka** (`QR` / `PRODEJ`); obojí zůstává v `Probiha`, `Hotovo`, `Selhal` i `Nejasny`, tedy i po Ověřit znovu.

| Stav | Vlastník QR obrazovka | Vlastník Prodej |
|---|---|---|
| `Hotovo` | Potvrzení otevře QR obrazovka | Potvrzení otevře Prodej |
| `Selhal` | Prodej ho nepřevezme, nezaloguje ani neuvolní (`prevezmiSelhani`, `patriJinemu`); uvolní ho `zavriHlasku` | Hláška nebo karta času v Prodeji, QR obrazovka ho ignoruje |
| `Nejasny` | Ověřit znovu na QR obrazovce, po odchodu z ní karta v Prodeji | Karta „Nejde ověřit“ v Prodeji |

- **Vlastník rozhoduje jen o automatické navigaci a o převzetí `Selhal`.** Karty `Nejasny` a `Hotovo` v Prodeji zůstávají pro každého vlastníka jako dnes (`ProdejObsah.kt:301–316`), aby šel stav vyřešit i po opuštění QR obrazovky. Jinak by `Nejasny` blokoval prodej až do restartu aplikace.
- **Košík** vyprázdní vždy Prodej, porovnáním původního čísla s vazbou (`ProdejViewModel.kt:320`).
- **Potvrzení času** na QR obrazovce dnes vždy opakuje Zaplaceno (`QrPlatbaViewModel.kt:252–259`). Musí si pamatovat a zopakovat **tutéž** operaci, jinak se místo 100 Kč zaeviduje 250 Kč. Operaci držet odděleně od `hlaska`, kterou sběrač v `init` může zavřít dřív, než opakování proběhne; zavření hlášky nebo jiná volba (Zaplaceno, potvrzené zrušení) ji zahodí. Pouhé otevření dialogu zrušení ne, protože karta času zůstává. Zavření samotného dialogu času ji nezahodí: karta času zůstává a říká, co se po potvrzení zopakuje. V Prodeji se po potvrzení času nic samo neopakuje, obsluha akci spustí znovu.
- **Hlášky nové operace** mají vlastní nadpis a text. `RestartRady` nesmí ukázat „Platba je potvrzená“ (`qr_res_restart`) ani skrýt Zrušit (`zrusitSkryto`): „Prodej se neuložil. Nejdřív zvolte číslo zařízení, pak platbu vyřešte na kartě.“
- **Plné úložiště:** tržba nevznikla, QR platba zůstává otevřená a zákazník nemá znovu platit převodem ani hotově. Text vede ke stejné volbě: u „Zaplaceno“ znovu Zaplaceno, u prodeje hotovosti znovu Zrušit a prodej jen za hotové, ne „Jen zrušit QR“ (QR obrazovka a karta Nedokončená QR), nebo Platba nepřišla a prodej jen za hotové (propadlá QR), u přijaté propadlé QR znovu Platba přišla. Prodej se po neúspěchu posune nahoru ke kartě s výsledkem. Tyto texty nemají zkušební variantu: ve zkušebním režimu se nic neplatí ani neodesílá.

## 6. Testy

Compose UI testy projekt nemá: testují se ViewModely, dialogy ručně.

| Vrstva | Co ověřit |
|---|---|
| core | Obě operace: tržba = hotová část, `celk_trzba` v Datech, nové číslo, osud starého čísla, položky, audity |
| core | Po `Ok` je zapsaný stav řady v trezoru a spustí se `poVznikuTrzby` |
| core | Každé odmítnutí **beze změny čísel, rezervace a tržeb**; restart zapíše audit, ne stisk |
| core | Chyba uprostřed transakce (dočasný trigger v testovací DB) → úplný rollback |
| core | K1 „Ne“ → volba Z → karta → prodej hotovosti = **právě jedna tržba**, podruhé `UzVyrizeno` |
| core | Přelom roku: rezervace ve starém roce, nové číslo má `RR` aktuálního roku |
| core | Zrušení s prodejem hotovosti a pozdní QR: součet tržeb = přijaté peníze |
| core | Doplacení hotově u celku s haléři s `Doplnek.Zaokrouhleni`: 250,50 → 251 |
| core | Uzávěrka, export, záloha a obnova nad DB s novým auditem |
| shared | **Nevěrohodný čas při prodeji hotovosti → potvrzení času → zopakuje se prodej za 100, ne Zaplaceno** |
| shared | Vlastník: `Hotovo`, `Selhal` a `Nejasny` z obou míst, právě jedna navigace, košík; `Nejasny` jde vyřešit i po opuštění QR obrazovky |
| shared | Rozpad: 0, celkem, celkem − 1 Kč, haléře, limit QR; dohledání rezervace podle rozpadu |
| shared | Volba správné operace, neznámé částky, připomínka po zrušení |
| ručně (emulátor) | Všechny dialogy; Zaplaceno → účtenka a storno hotové části; zabití aplikace na QR; zkušební režim |

Kritické testy core píše `tester` (opus). Před PR iOS testy lokálně.

### 6.1 Průchod na emulátoru (22. 12. 2026, Android API 37)

- **PLAYGROUND (debug):** zadání s hranicemi (prázdné, hotově = celek), QR, dialogy Zaplaceno, Zpět a Zrušit; Zaplaceno 40 + 100 Kč = jedna tržba na 140 Kč s jedním POK, účtenka s rozpadem; storno hotové části (−40 Kč) z Detailu; „Jen zrušit QR“ s připomínkou; „Prodat jen za 40 Kč hotově“; zabití aplikace na QR → karta Nedokončená QR a její dialog. Tržby i storno FS (test) přijala.
- **Písmo 130 % a 200 %:** zadání a dialog zrušení jdou celé projít posunem.
- **Zkušební režim (release podepsaný ladicím klíčem):** upozornění „Tohle není ostrý provoz“, ukázkový QR, zkušební texty obou dialogů, prodej hotové části.
- **Nálezy opravené při průchodu:** uříznuté karty a košík bez místa kvůli tlačítku „Část hotově“ (kap. 3), nevystředěný dvouřádkový popisek, červená výzva v prázdném zadání.
- **Po sloučení s pruhy z #144 a #145 (360 dp, PLAYGROUND, hodiny posunuté na 10. 5. 2027):** při písmu 100 % je červený pruh certifikátu vedle „Část hotově“ vidět celý; karta Nedokončená QR je nad ním; připomínka hotovosti je celá i při 130 %, pod ní pruh. Částka 123 596 Kč se při 200 % zmenší, ale vejde se. Při 130 % je z pruhu i z karty QR bez posunutí vidět jen začátek, jako u `49` kap. 12.
- **V novém rozložení neprohlédnuto:** zkušební režim, karta nejasného výsledku a připomenutí ročního exportu (v PLAYGROUNDu se nezobrazuje).
- **Jen automatické testy:** propadlá QR po restartu řady, dialog klonu, obnova ze zálohy, nevěrohodný čas, chyby DB; tmavý režim a iOS UI neprocházeny.

## 7. Rozdělení, rozsah, dokumentace

Jeden PR, tři commity; `koder` sonnet (schéma se nemění).

| Commit | Soubory | Řádků přibližně |
|---|---|---|
| 1 `core` | `ProdejService.kt`, `ProdejServiceImpl.kt`, `AuditProdeje.kt` | 110 + testy 330 |
| 2 zadání a relace | `Jadro.kt` (i zastaralý KDoc ř. 63), `ProdejRelace.kt`, `ProdejViewModel.kt`, `ProdejObsah.kt`, nový `CastHotoveSheet.kt`, `Fakes.kt` | 310 + testy 260 |
| 3 obrazovky a texty | `QrObsah.kt`, `QrPlatbaViewModel.kt`, `ProdejQrObsah.kt`, `RozhodnutiZarizeni*.kt`, `ZaplaceneQrKarta.kt`, `ZkusebniUi.kt`, `strings_*.xml` | 330 + testy 210 |

Celkem asi 750 řádků kódu a 800 řádků testů. `Otevreni.kt`, `PokladnaCore.kt` a `.sq` se nemění.

**Texty k úpravě:** `qr_leave_text`, `qr_paid_confirm_*`, `qr_cancel_confirm_text`, `qr_card_text`, `qr_card_cancel_confirm_text`, `qr_lost_text`, `qr_lost_decline_text`, `qr_lost_warning_*`, `dev_qr_title`, `dev_qr_no_confirm_text`, `restore_warning_qr`, `restore_qr_declined_body` a zkušební varianty.

**Dokumentace ve stejném PR** (`dokumentarista`):

- `17` kap. 8 a `26` D5: pozdní QR u kombinace jen na QR část (kap. 4.6).
- `03` kap. 1.3: jedna zpráva platí pro současnou platbu; výklad pro Nedokončenou (kap. 2.5).
- `00`, `12`, `36`: odkazy a stav.

**Překryv větví:** `feat/upozorneni-obsluze` sdílí `ProdejViewModel.kt` a `ProdejObsah.kt`, domluvit pořadí merge. `feat/rocni-mazani` nesmí odmítnout nový tvar `OPRAVA_PLATBY`.

## 8. Vědomá omezení

- **Export** neobsahuje vazbu hotovostní tržby na propadlé číslo, je jen v auditu. Mimo tento PR.
- **Storno celé kombinace vrácené hotově** UI nedovolí (`PREVYSUJE_CAST`, `StornoViewModel.kt:494`): každá část se vrací svým způsobem.
- **Rezervace ze starší kopie DB přes přelom roku:** Zaplaceno porovná s trezorem i řadu rezervace a vrátí `RestartRady`, `zrusQrProdejHotove` kontroluje jen řadu nového čísla a projde. Hotovost tak mohla být zaevidovaná už v ztracené kopii. Velmi vzácné, neřeší se.
- **Zaokrouhlení hotovosti** v prodeji (U9) je hotové ve větvi `fix/zaokrouhleni-hotove`. Dnes se týká jen předvoleb se starší haléřovou cenou, jinak UI haléře zadat nedovolí.

## 9. Rozhodnutí autora (22. 12. 2026: všude A)

1. **Zákazník místo QR doplatí zbytek hotově. Jak to má jít?**
   - **A (doporučeno):** „Jen zrušit QR“, košík zůstane, běžné Hotově na celou částku. Bez další funkce v core, s položkami.
   - B: tlačítko „Vše hotově za 250 Kč“ přímo v dialogu, atomicky. **Protiargument kontrolora:** u A je mezi zrušením a stiskem Hotově okno, kdy převzatá hotovost není nikde zapsaná; pád nebo zapomenutí ji ztratí. B toto okno nemá. Cena: další operace v core a čtvrtá volba v dialogu. A okno zmírňuje jen připomínkou.
2. **Jak má vypadat tržba jen za převzatou hotovost?**
   - **A (doporučeno):** prodej částkou bez položek; účtenka si popis vyžádá.
   - B: jedna souhrnná položka s pevným názvem. Účtenka bez dotazu, ale název neříká, co se prodalo.
3. **Co s košíkem po „Prodat jen za 100 Kč hotově“?**
   - **A (doporučeno):** vyprázdnit jako po každém prodeji.
   - B: ponechat k úpravě. Hrozí, že se zboží prodá podruhé.

## 10. Vypořádání 1. kola

| Nález | Vypořádání |
|---|---|
| 1 K1 a dvojí evidence | Opraveno, 4.4 a test |
| 2 Pořadí převzetí, chybějící hotovost | Opraveno, 4.1 |
| 3 Popisky a připomínka | Opraveno, 4.2; doplatek 151 platí od U9 (`fix/zaokrouhleni-hotove`) |
| 4 Pozdní QR | Opraveno, 4.5, 4.6, 7 |
| 5 Přesnost u `RESTART_RADY` | Opraveno, 2.4, 5 |
| 6 Vlastník výsledku, potvrzení času | Opraveno, 5 a povinný test |
| 7 Dohledání | Opraveno, 2.4 |
| 8 Klon | Opraveno, 4.4 |
| 9 Propadlá karta | Opraveno, 4.3 |
| 10 Čas tržby, současná platba | Opraveno, 2.5 |
| 11 Export | Zapsáno, 8 |
| Zjednodušení | Bez operace po obnově; jeden `TypOperace` |
| Celé Kč v core | **Nezavedeno**, koliduje s `QrLimitCastkyTest.kt:22` (3) |
| Ostatní drobné | Zapracováno |
| 2. kolo: `Nejasny` jen na QR obrazovce by zablokoval prodej | Opraveno, 5 a test |
