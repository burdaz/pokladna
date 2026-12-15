# 36 – Návrh: UI 4c-2 (produkční onboarding, nastavení, PIN, QR, historie, storno, účtenka)

**Verze 1, 15. 12. 2026 – návrh `designer`, čeká na schválení autorem.** Jen návrh (obrazovky, toky, rozhraní, rozdělení do PR); žádný kód. Modul `shared` (Compose MP); iOS se jen kompiluje. Noční rozhodnutí drobností jsou označena **[D]** (doporučená varianta, k potvrzení autorem); návrhová, bezpečnostní a EET rozhodnutí jsou otázky v kap. 9.

**Vazby:** `33` v2.1 (kap. 10, 11 [REQ 1–14], 12, 14) · `34` (QR, účtenka; U13, U24) · `35` (schéma, PR A–D) · `25` kap. 5 (QR, storno, `ProdejService`) · `28` (fronta, `znovuZaradit`) · `26` D1 · `17` kap. 7 · `32` kap. 8, 8a (7d1) · `31` · `06` kap. 4–7 · `12` fáze 4.

**Značení:** **[REQ n]** požadavek na jinou oblast (kap. 10; 1–14 z `33`, od 15 nové) · **[Q n]** otázka autorovi (kap. 9) · **[D]** drobnost zvolená doporučenou variantou · **TODO-F** dočasné rozhraní v `shared`. Typy a funkce `core` jsou ověřené v kódu `main` (9e3b149), u #75 a `feat/core-uzaverka-export` podle jejich dokumentů.

---

## 0. Shrnutí a doporučení

1. **Samostatný `docs/36`, ne kapitola v `33`.** `33` je schválený a odpovídá implementaci 4c-1 (kap. 14); 4c-2 je 8–10 PR s vlastním pořadím, otázkami a [REQ], a kdyby se zapsalo do `33`, dokument by přesáhl 1000 řádků a míchal hotové s plánovaným. V `33` kap. 12 jen odkaz na `36` (dopad v kap. 11).
2. **4c-2 není jeden PR.** Doporučené rozdělení je 10 UI PR (U1–U10, kap. 1) + 6 požadavků na `core` (REQ 15–20). Pořadí vychází z toho, co už v `core` je: nejdřív věci bez závislostí (drobnosti, PIN, historie, storno), pak nastavení a prodejce, **QR až po PINu a prodejci s auditem** (U13 z `34`), produkční onboarding až s 7d1.
3. **Prodej se mění jen jedním způsobem:** každá operace vytvářející tržbu (hotově, `zaplacenoQr`, `zaevidujPropadlouQr`, `storno`) jde přes `ProdejRelace.vykonej` s jedním `Mutex` (invariant z `33` kap. 3.3); UI nikdy nevolá `ProdejService` přímo.
4. **PIN je jen vrstva UI** (`OvereniObsluhy`), ne bezpečnostní hranice: `core` PIN nevynucuje (`33` Q3). Bez PINu stejné místo ukáže potvrzovací dialog. Uložení hashe, omezení pokusů a postup při zapomenutí jsou otázky pro `bezpecaka` a autora (kap. 3, [Q 2]).
5. **Nastavení se ukládá do tabulky `nastaveni` a `prodejce` v DB** (schéma existuje, `Konfigurace.sq`), přes nové veřejné API `core` ([REQ 15], [REQ 16]); důsledek: nastavení je v záloze a po obnově platí. PIN hash v DB nebude [D] (kap. 3.4).
6. **QR v UI se zapne až s U9**, který závisí na U3 (PIN/dialog), U4 (prodejce, účet, audit `ZMENA_PRODEJCE` maskovaně) a #75 (`NastaveniQr`, `PT:IP`). Do té doby tlačítko QR v prodeji není (ani vypnuté).
7. **Odmítnuté tržby:** UI storno nenabízí jako opravu. Odmítnutá tržba vede na „Zařadit znovu do fronty“ (REQ 7 – **podmínka ostrého provozu**) a na podporu; storno je u ní jen sekundární akce s varováním ([Q 5], kap. 4).
8. **Haléře a spropitné až s U10** po [REQ 2] (veřejné zaokrouhlení) a [REQ 6] (`celkem` a `typ` v `NovaTrzba`); do té doby zůstává prodej v celých Kč. Storno hotově na Kč používá `Doplnek.Zaokrouhleni` (také po REQ 2).
9. **Produkční onboarding je poslední** (U7a, U7b): závisí na 7d1 (`RelaceDb`, skutečné služby), [REQ 3] (test ověřovacím módem), [REQ 11] (znovu otevřít) a na PINu a prodejci. V PRODUKCI do fáze 5 platí B-2: test ukáže „odesílání zatím zavřené“, ne úspěch.
10. **Nové [REQ 15–20]** (kap. 10): API nastavení, prodejce s auditem, historie (čtení), `UctenkyService` v `PokladnaCore`, hromadné `znovuZaraditVse`, upozornění „účet pro QR změněn“.
11. **Otázky pro autora** (kap. 9): 7 otázek; s `bezpecakem` Q 2 a Q 4, s `kontrolorem-eet` Q 5 a Q 7.
12. **Odhad celku:** ~14–18 dnů práce agentů v pořadí kap. 1 (bez čekání na `core`); kritická cesta vede přes `core` (REQ 15–17) a 7d1.

---

## 1. Rozdělení do PR

### 1.1 Doporučená varianta (A)

| PR | Obsah | Závisí na | Agenti (`15`) | Odhad |
|---|---|---|---|---|
| **C0** (`core`, ne UI) | [REQ 1] `overCas`, [REQ 2] zaokrouhlení veřejně, [REQ 6] `celkem`+`typ` v `NovaTrzba`/`posledniTrzba`, [REQ 13] testovací továrny, [REQ 14] `StavFronty.prepocteno` | – | koder sonnet (opus jen `eet`/schéma), tester, oponent, **kontrolor-eet** (REQ 6) | 1,5 d |
| **U1** `feat(ui): drobnosti 4c-1` | „Nastavit čas“ (intent), volné místo a max. 2 řady předvoleb, chip `POCATECNI`, `Jadro` testovací továrny, přechod VM testů na [REQ 13] | C0 (REQ 13, 14) | designer, tester | 1 d |
| **U2** `feat(ui): PIN a potvrzení akcí` | `OvereniObsluhy`, dialog PIN / potvrzovací dialog, nastavení PINu, uzamčení, `PinUloziste` (expect/actual); napojení na potvrzení času 2a (dnes bez dialogu) | – (nezávisí na schématu, [Q 2]) | designer, **bezpecak** (návrh i diff), tester | 2 d |
| **U3** `feat(ui): historie a detail tržby` | Historie, Detail, zařazení odmítnuté zpět do fronty (jedna i hromadně), texty stavů EET | [REQ 17], [REQ 19] (`znovuZaraditVse`) | designer, **kontrolor-eet** (stavy, texty), tester | 2 d |
| **U4** `feat(ui): storno` | storno z Detailu (celé/částečné, způsob vrácení), potvrzení dialogem / PINem, `ProdejRelace.storno`, texty `StornoNelze` | U2, U3, REQ 6 | designer, **kontrolor-eet**, **bezpecak** (PIN), tester | 2 d |
| **U5** `feat(ui): účtenka na žádost` | Účtenka z Detailu a Potvrzení: náhled, popis sortimentu, PDF + sdílení; „KOPIE“; vydání vždy před výstupem | [REQ 18] (`PokladnaCore.uctenky`), PR B schématu (`vydana_uctenka`), U3 | designer, tester, (bezpecak jen za sdílení a cache – bylo v `34`) | 1,5 d |
| **U6** `feat(ui): nastavení a předvolby` | obrazovka Nastavení (kap. 2.2), pomůcka „přijato → vrátit“, `qr.okamzita` (PT:IP), `uctenka.eic`, mezní doba (`upravPokladnu`), správa předvoleb (`Predvolby` z PR B) | [REQ 15], PR B (`Predvolby`), #75, U2 | designer, tester | 2,5 d |
| **U7** `feat(ui): údaje prodejce a účet pro QR` | formulář prodejce + IBAN (`Iban.parsuj`), za PINem / dialogem, audit `ZMENA_PRODEJCE`, upozornění „účet změněn“ | [REQ 16], [REQ 20], U2 | designer, **bezpecak** (povinný), tester | 1,5 d |
| **U8** `feat(ui): QR platba` | tlačítko QR, kombinovaná platba, obrazovka QR, Zaplaceno / Zrušit, nedokončená a propadlá rezervace | U7, U2, #75, PR B (prodejce čtení), REQ 16 | designer, **kontrolor-eet**, **bezpecak**, tester (opus pro `ProdejRelace`) | 3 d |
| **U9** `feat(ui): haléře a doplněk` | haléřová částka, `Doplnek.Zaokrouhleni`, spropitné (pokud autor, [Q 6]), zaokrouhlení v storně | REQ 2, REQ 6 | designer, **kontrolor-eet**, tester | 1,5 d |
| **U10a** `feat(ui): produkční onboarding – zařízení` | volba Z (`nactiVolbuZ`), dialog klonu (`rozhodnutiZarizeni`, `RestartRady`), „používali jste dříve“, `zalozPokladnu(volba, …)` v PRODUKCI | 7d1, REQ 11, U2 | designer, **kontrolor-eet**, **bezpecak**, tester | 3 d |
| **U10b** `feat(ui): produkční onboarding – ověření` | krok „Test ověřovacím módem“ ([REQ 3]), krok účet + prodejce (komponenty U7), potvrzení data, shrnutí | U10a, REQ 3, U7 | designer, **kontrolor-eet**, bezpecak (diff), tester | 2 d |

**Pořadí:** C0 → U1 ∥ U2 ∥ (core REQ 15–19) → U3 → U4 → U5 → U6 → U7 → U8 → U9 → U10a → U10b. Paralelně lze (různé soubory, jiný worktree): U1 a U2; U3 a U6 (až bude REQ 15); U9 a U10a. U4 čeká na U2 a U3.

**Proč takto:** (a) U1–U5 nepotřebují schéma PR B/C (historie čte stávající tabulky přes [REQ 17]); (b) QR a údaje prodejce jsou vázané `34` U13, proto až po U2 a U7; (c) produkční onboarding je nejrizikovější (klon, řada čísel) a nejvíc závislý na 7d1, proto poslední, ale PG onboarding zůstává funkční po celou dobu; (d) U9 (haléře) je až po QR, protože kombinovaná platba v celých Kč stačí pro ověření toku.

### 1.2 Alternativy

- **B – menší počet větších PR** (U1+U2, U3+U4+U5, U6+U7, U8+U9, U10): méně režie, ale review diffu nad 1500 řádků a PIN s QR v jednom PR (`bezpecak` by nad tím strávil víc než nad třemi malými). Nedoporučeno.
- **C – produkční onboarding dřív** (po U2, bez U3–U9): rychlejší cesta k ostrému provozu, ale ten stejně blokuje fáze 5 (B-2) a REQ 7 (zařazení odmítnutých zpět do fronty) je podmínkou ostrého provozu. Dává smysl jen pro ruční zkoušku klonu na zařízení. Doporučuji ponechat poslední; bude-li třeba dřív, U10a lze předsunout před U3.
- **D – historie a storno společně (U3+U4):** úspora jednoho dialogu, ale storno je citlivé (kontrolor-eet, PIN) a historie je jen čtení; oddělení zkracuje review.

### 1.3 Rozdělení mezi sessions

Každý U-PR = jedna session `designer` (worktree), koder jen u `core`. Před U2, U7, U8, U10a návrh dílčí kapitoly `bezpecak` ještě před kódem (kap. 3, 5). Review diffu jednou na konci (úspora, `15`).

---

## 2. Obrazovky a toky po PR

### 2.0 Navigační graf (rozšíření `33` kap. 1.1)

```
Prodej ──► Historie ──► Detail(trzbaId) ──► Storno(trzbaId)   [dialog / obrazovka]
                                      └──► Ucenka(trzbaId)    [náhled + sdílení]
Prodej ──► QrPlatba(poradCis)                                  [U8]
Prodej ──► Nastaveni ──► Predvolby | Prodejce | Pin | Mezni doba | Diagnostika (debug)
Start  ──► Onboarding(PRODUKCE: ZARIZENI → CERTIFIKAT → PRODEJCE → OVERENI → HOTOVO)   [U10]
```

`Historie` se otevírá z lišty `Prodej` (ikona, ne záložka – jednou rukou, zásada `06` kap. 3). `Potvrzeni` dostane akci „Účtenka“ (jen na žádost, 1 ťuk).

### 2.1 U1 – drobnosti z ručního průchodu

| Položka | Řešení |
|---|---|
| „Nastavit čas“ | tlačítko v kartě `StavCasu` (`ProdejPruhy`): Android `Settings.ACTION_DATE_SETTINGS`, iOS `UIApplication.openSettingsURLString` (`expect fun otevriNastaveniCasu()`); po návratu `prepocitejCas()` [D] |
| volné místo nad předvolbami | při prázdném košíku se předvolby neodsazují dolů: blok předvoleb hned pod částkou; **max. 2 řady** (6 tlačítek na řadu při běžné šířce, zbytek za „Další“ → Nastavení → Předvolby po U6) [D] |
| chip `POCATECNI` | po [REQ 14] `StavFronty.prepocteno = false` → „Zjišťuji stav…“ (neutrální); `true` + klid → zelená „Nic nečeká“; dosavadní náhrada „posledniPrijeti != null“ se odstraní |
| `Jadro` továrny | po [REQ 13] testy VM staví `HotovaTrzba`/`CtenaPokladna` bez adaptérů; `JadroCore` mapování dostane test |

### 2.2 U6 – Nastavení

Seznam (každá řádka ≥ 56 dp), změny citlivých položek přes `OvereniObsluhy` (kap. 3):

| Řádek | Typ | Výchozí | Úložiště | Pozn. |
|---|---|---|---|---|
| Pomůcka „přijato → vrátit“ | přepínač | vypnuto | `nastaveni` `prodej.pomucka_vraceni` | `NastaveniProdeje.pomuckaVraceni`; mění se hned, bez PINu [D] |
| Okamžitá platba (PT:IP) | přepínač | zapnuto | `qr.okamzita` (`NastaveniQr`, #75) | text „Banka může nabídnout okamžitou platbu“; změna bez PINu [D] |
| EIČ na účtence | přepínač | vypnuto | `uctenka.eic` (`0`/`1`) | bez PINu [D] |
| Údaje prodejce a účet pro QR | podobrazovka | – | `prodejce` | PIN/dialog při uložení (U7) |
| Předvolby | seznam | – | `predvolba` (PR B) | přidat, upravit, archivovat, pořadí; bez PINu [D] |
| Mezní doba odezvy | výběr 2–20 s | dle `UdajePokladny.mezniDobaMs` | `upravPokladnu` | `ZmenaZVysledek.VyzadujePotvrzeniUdaju` → dialog |
| PIN | podobrazovka | vypnut | viz kap. 3 | zapnout, změnit, vypnout (vždy starý PIN / zámek zařízení) |
| Diagnostika, test | jen `jeLadici` | – | – | beze změny |

Stav `NastaveniViewModel` čte `Flow` z [REQ 15] (`NastaveniPokladny`), zápisy jdou přes `suspend` funkce s výsledkem `Ok | JenOvereni | DbNedostupna | Chyba`. Při `DbNedostupna`/`JenOvereni` jsou přepínače neaktivní s vysvětlením.

### 2.3 Prodej s QR (U8) – krátce, detail kap. 5

Pod částkou dvě velká tlačítka: **Hotově** (primární) a **QR**; u QR volitelně „Část hotově“ (kombinovaná platba). QR tlačítko není vidět, dokud `prodejce.iban` není platný a U7 nehotovo.

### 2.4 Historie a Detail (U3)

- **Historie:** seznam od nejnovější (`datTrzby`), stránkování kurzorem, přepínač „Vše | Čeká | Odmítnuto | Storna“ (`SegmentedButton`). Řádek: čas, číslo dokladu, částka (storno záporně, zvýrazněno), chip stavu EET (stejné texty jako `Potvrzeni`: „potvrzeno FS (POK)“, „čeká ve frontě“, „odmítnuto“). Prázdný stav: „Zatím žádné tržby.“ Chyba čtení: „Historii nelze načíst“ + Zkusit znovu.
- **Detail:** číslo, čas, způsob platby (hotově / QR / kombinovaně s částkami), položky nebo „Prodej částkou“, stav EET živě (`fronta.stavTrzby`), varování FS (`Potvrzena.varovani`), vazba na storna (zbývá ke stornu X Kč). Akce: **Účtenka** (U5), **Storno** (U4), u `Odmitnuta` **Zařadit znovu do fronty**.
- **Hromadně:** v Historii u filtru „Odmitnuto“ tlačítko „Zařadit všechny znovu“ (`znovuZaraditVse`, [REQ 19]); potvrzovací dialog s počtem a textem „Odešlou se stejná data tržeb; pokud FS znovu odmítne, tržba zůstane odmítnutá.“

### 2.5 Účtenka (U5)

Z Detailu/Potvrzení: **Účtenka** → `pripravit(trzba, texty)`. `potrebaPopisu` → malý dialog „Popis zboží na účtence“ (předvyplněný `navrhPopisu` nebo `NastaveniProdeje.vychoziPopis`), jinak rovnou náhled. Náhled `UctenkaNahled` vykreslí řádky v Compose (stejný obsah jako PDF, `34` kap. 8). Tlačítka: **Sdílet PDF** (`vydej(…, KanalUctenky.PDF, …)` → `PdfUctenky.vytvor` → sdílení), **Zavřít**. Prosté zobrazení na displeji = `KanalUctenky.DISPLEJ` (nezakládá „KOPII“). `jeKopie` → štítek „KOPIE“. `VysledekUctenky.ProdejceNenastaven` → „Doplňte údaje prodejce“ (odkaz do Nastavení). `NeplatnyPopis`, `LimitVydani`, `Soubeh` mají své věty; `VydanaUctenka.zaznamenano = false` → varování „Vydání se nepodařilo zaznamenat“ (U17). PLAYGROUND: „NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ“ je už v modelu.

### 2.6 Zařízení a onboarding v PRODUKCI (U10a/U10b)

Kroky (nahoře „Krok N z 5“, dole jedna hlavní akce): **1 Odpovědnost** → **2 Zařízení** (volba Z, „používali jste tuto pokladnu dříve?“, klon) → **3 Certifikát** (beze změny `CertifikatViewModel`) → **4 Prodejce a účet pro QR** (volitelný účet, lze přeskočit) → **5 Ověření** (test ověřovacím módem, shrnutí, potvrzení data). Podrobně wireframy kap. 6.6.

- **Volba Z:** `PokladnaCore.nactiVolbuZ(rucne)` → `VolbaZVysledek.Volba` (`navrhZ()` = náhodné z `volnaZ`; `neuplnost` → vysvětlení „Z nejde navrhnout, ověřte ručně“); obsluha vybírá z `volnaZ`, `RucniVylouceni(drivePouzitaZ, posledniCislo)` se vyplní z odpovědi „používali jste dříve“ (`OdpovediOnboardingu.drivePouzivano`). Uložení `konfigurace.zalozPokladnu(volba, udaje, z, odpovedi, potvrzena)`.
- **Dialog klonu:** `core.rozhodnutiZarizeni` ≠ null (`NOVA_DB`, `JINA_INSTALACE`, `ZNACKA_CHYBI`, `RESTART_RADY`): modální přes celý prodej, prodej zakázán. Akce: `potvrdPuvodniTelefon` (jen `puvodniTelefonPovolen`, výchozí vždy „Jiný telefon“), `zvolZ(volba, z, idPokl, OdpovediVolby(puvodniProdava, potvrzeniNeuplne))`. `RESTART_RADY` s `rozdily: List<RozdilRady>` ukáže tabulku roku/Z/čísel.
- **Výsledky:** `ZmenaZVysledek` → věty (`ZNeniVolne`, `ZVycerpano`, `IdPoklMusiBytNove`, `VyzadujePotvrzeniUdaju(varovani)` dialog `EIC_*`, `NeverohodnyCas` odkaz na čas, `NeplatneUdaje(pole)`, `ZnackaNezapsana` → „Zkusit znovu“, `Nepovoleno`, `Zavreno`, `Chyba`).

---

## 3. PIN a potvrzení akcí

### 3.1 Rozhraní (`shared`, balíček `bezpecnost`; TODO-F do U2)

```kotlin
enum class CitlivaAkce { STORNO, UDAJE_PRODEJCE, UCET_QR, EXPORT, ZALOHA, NASTAVENI_PROVOZU, POTVRZENI_CASU,
                         ZAPNUTI_PINU, ZMENA_PINU, VYPNUTI_PINU, ZARADIT_VSE }

sealed interface VysledekOvereni { data object Povoleno; data object Zamitnuto; data object Zruseno
                                   data class ZamcenoDo(val dokudMs: Long) }

interface OvereniObsluhy {
    val pinZapnut: StateFlow<Boolean>
    /** Čistá logika bez UI: ověří zadaný PIN, počítá pokusy. */
    suspend fun over(pin: String): VysledekOvereni
    suspend fun zapni(pin: String): Boolean
    suspend fun zmen(stary: String, novy: String): VysledekOvereni
    suspend fun vypni(pin: String): VysledekOvereni
}
```

**Kde se volá (jen akce uživatele z obrazovky, nikdy z VM jako vedlejší efekt):**

| Akce | Místo | Bez PINu | S PINem |
|---|---|---|---|
| `STORNO` | Detail → Storno → Potvrdit | dialog „Vrátit X Kč?“ | PIN dialog |
| `UDAJE_PRODEJCE`, `UCET_QR` | U7 Uložit | dialog s maskovaným účtem | PIN |
| `EXPORT`, `ZALOHA` | po PR C/D | dialog + upozornění na osobní údaje | PIN |
| `NASTAVENI_PROVOZU` | mezní doba, `upravPokladnu` | dialog | PIN |
| `POTVRZENI_CASU` | karta času 2a/pravidlo 3 (`potvrdCasTelefonu`) | dialog + opsání data | PIN + opsání data |
| `ZARADIT_VSE` | hromadné zařazení | dialog s počtem | PIN |
| `ZAPNUTI_PINU` / `ZMENA_PINU` / `VYPNUTI_PINU` | Nastavení → PIN | nové zadání 2× / starý PIN | starý PIN |

**Vzor v UI:** VM drží `cekaNaPotvrzeni: CitlivaAkce?` a `fun potvrzeno(akce)`; `PotvrzeniAkceHost` (Composable) podle `pinZapnut` ukáže PIN dialog nebo potvrzovací dialog a po `Povoleno` zavolá `potvrzeno`. Akce se vykoná v aplikačním scope přes `ProdejRelace.vykonej`, takže zrušení dialogu po `Povoleno` tržbu nezruší ani nezdvojí. Dialog se před `Povoleno` neobnovuje po otočení displeje s hodnotou PINu (`SavedStateHandle` PIN nikdy).

**Vzhled PIN dialogu:** numerický blok 3×4, tlačítka ≥ 64 dp, 4–6 číslic [D 4 až 6], tečky místo číslic, chyba „Špatný PIN, zbývá N pokusů“, `FLAG_SECURE` na obrazovce zadání na Androidu [D].

### 3.2 Omezení pokusů (návrh)

5 chybných pokusů → pauza 30 s, dále 1 min, 5 min, 15 min (strop); počítadlo a čas přetrvají restart; doba z monotonních hodin + zápis „zamčeno do“ v trvalém čase (hodiny mohou lhát, ne ve prospěch útočníka: při `ted < zamcenoDo - 1 h` platí zámek plně) [D, k posouzení `bezpecak`]. Žádné mazání dat po neúspěších (hrozilo by smazání tržeb).

### 3.3 Chování bez PINu (rozhodnutí autora Q3)

Potvrzovací dialog s větou specifickou pro akci (např. „Vrátit zákazníkovi 150 Kč? Vznikne záporná tržba k dokladu č. …“); výchozí fokus na „Zrušit“, potvrzení je druhé tlačítko (ne stejná poloha jako akce, aby se nepotvrdilo nechtěně dvojitým ťuknutím). **Prodej samotný PIN nikdy nevyžaduje** (`06` princip 1).

### 3.4 Uložení – nevyřešeno, otázky pro `bezpecak` ([Q 2])

- **Hash:** PBKDF2-HMAC-SHA256 (platformní implementace: Android `SecretKeyFactory`, iOS CommonCrypto `CCKeyDerivationPBKDF`), sůl 16 B, ≥ 100 000 iterací [D]; hash do **platformního trezoru** (Android: `EncryptedFile`/Keystore-wrapped, iOS Keychain `AfterFirstUnlockThisDeviceOnly`), **ne do DB** (DB je v záloze a v exportu; PIN by se tím přenášel mezi zařízeními, `dataExtractionRules` vše vylučují, ale záloha je nešifrovaná). Po obnově ze zálohy je PIN vypnut a aplikace to řekne.
- **Zapomenutý PIN:** bez serveru není obnova. Návrh: „Zapomněl jsem PIN“ → ověření **zámkem zařízení** (Android `BiometricPrompt` s `DEVICE_CREDENTIAL`, iOS `LAContext.deviceOwnerAuthentication`) → lze PIN vypnout nebo nastavit nový; bez zámku zařízení tato cesta není (pak jen vymazání dat aplikace = ztráta evidence – **ostře varovat**).
- **Hranice:** PIN chrání před náhodným ťuknutím a půjčeným telefonem; útočník s rootem nebo s kopií souborů aplikace ho obejde (`core` PIN nevynucuje). Dokumentovat v `PRIVACY.md`/Nastavení jednou větou.

---

## 4. Storno a odmítnuté tržby

### 4.1 Stavy EET a co UI nabídne

| `StavEetTrzby` | Detail ukáže | Akce |
|---|---|---|
| `Potvrzena(pok, datPrij, varovani)` | „Potvrzeno FS (POK …)“, varování FS (text z `TextFs`) | Storno, Účtenka |
| `Ceka(…, lhuta)` | „Čeká ve frontě“, `lhuta` OK / 24 h / 48 h (barva jen nad OK) | Storno (smí, jde jako nová tržba do fronty), Účtenka |
| `Odmitnuta(kod, duvod, lhuta)` | **výrazné** „Tržba NENÍ zaevidovaná. Storno ji nenapraví.“ + kód | primární **Zařadit znovu do fronty**; sekundární Storno za varováním ([Q 5]); „Pošlete log podpoře“ |
| `Neexistuje` | „Tržba nenalezena“ | – |

### 4.2 Storno tok (U4)

1. Detail → **Storno** (jen pro `typ = PRODEJ`; u storna tlačítko není – `StornoNelze(NENI_PRODEJ)`). Po [REQ 17] Detail nese `zbytekKStornu`; při 0 je tlačítko neaktivní „Plně vráceno“.
2. Obrazovka Storno: částka (výchozí = zbytek; „Celé“ / „Jiná částka“), **způsob vrácení** `ZpusobVraceni.HOTOVE | PREVOD` (výchozí podle původní platby: hotově → `HOTOVE`, QR → `PREVOD`; u kombinované výběr), poznámka „Peníze vracíte: z pokladny / převodem“. Položky storna se v 4c-2 **neposílají** (jen částka; účtenka dostane „Vrácení k dokladu č. X“, `34` U9) [D].
3. Potvrzení (kap. 3): dialog/PIN. Hlavní tlačítko „Vrátit X Kč“ (64 dp, červeně odlišené od Hotově).
4. `ProdejRelace.storno(puvodni, castka, zpusob)` → `vykonej` → `ProdejService.storno(puvodni, castka, zpusob)`; `Ok(NovaTrzba)` → `Potvrzeni` s nadpisem „Storno“, záporná částka.
5. Výsledky: `StornoNelze(PUVODNI_NEEXISTUJE | NENI_PRODEJ | PREVYSUJE_ZBYTEK)` → věta + návrat s načteným zbytkem; `NeverohodnyCas` a `ZarizeniNeovereno` jako u prodeje (`ChybaProdeje`); `NeplatnyVstup(CastkaMimoRozsah | Doplnek)`; `RadaVycerpana`, `RestartRady`, `Nenakonfigurovano`, `JenOvereni` jako u prodeje; `DbNedostupna`/`Chyba` → konzervativní `posledniTrzba()` (po [REQ 6] porovnat `typ` a `celkem`) → `Nejasny`/`Ok`.
6. **Varování `VarovaniProdeje.PuvodniOdmitnuta`** na Potvrzení stornované odmítnuté tržby: „Původní tržba nebyla zaevidovaná. Dodatečně ji zařaďte do fronty.“ s tlačítkem do Detailu původní.
7. Zaokrouhlení u `HOTOVE` na celé Kč (po U9: `Doplnek.Zaokrouhleni`; do té doby jen celé Kč, jinak storno haléřové částky není povoleno).

### 4.3 Zařazení odmítnutých zpět (REQ 7, podmínka ostrého provozu)

- **Jedna tržba:** Detail → **Zařadit znovu** → `fronta.znovuZaradit(id)` → `ZasahVysledek.Ok` → živý stav „Čeká ve frontě“ + `zpracuj(RUCNE)` přes `RucniOdeslani` (cooldown jako ve Stavu EET). `NeniCo` (už není odmítnutá) → obnovit; `Zavreno`, `Chyba(typ)`.
- **Hromadně:** [REQ 19] `znovuZaraditVse()` (R29) + dialog (kap. 2.4).
- **Co UI neslibuje:** u kódů 3 a 6 stejná data neprojdou (D1) – před zařazením text „Zkusí se stejná data. Pokud je chyba v údajích (kód 3, 6), uspět nemusí; kontaktujte podporu.“ Náprava s opravenými daty (`26` D1 (a)/(b)) je rozhodnutí autora ([Q 7]) a v 4c-2 se neimplementuje.
- **Banner „opakovaně nezpracováno“ (D3):** opakovaná chyba 8 (`StavEetTrzby.Ceka.opakovana8`) → karta ve Stavu EET „FS tržbu opakovaně nezpracoval“ s odkazem na podporu; text až po rozhodnutí D1.

---

## 5. QR tok (U8)

### 5.1 Předpoklady a zapnutí

QR tlačítko se ukáže, jen když (a) `prodejce.iban` je nastaven a `Iban.parsuj` = `Ok` (U7), (b) U2 hotovo (PIN/dialog na změnu účtu), (c) `StavProdeje` neblokuje. Jinak v prodeji nic; v Nastavení řádek „Účet pro QR: nenastaven“. `QrPlatba.overPredRezervaci(ibanText, castkaQr)` před rezervací; `UcetNenastaven` → dialog „Nastavte účet“, `UcetNeplatny` → „Uložený účet je neplatný, opravte“.

### 5.2 Stavy rezervace a přechody (`core`)

```
(žádná) ─ rezervujQr ─► OTEVRENA ─ zaplacenoQr ─► tržba (Hotovo)
                          │ ─ zrusQr ─► propadlé číslo (ZRUSENO / NEDOKONCENO)
                          └ restart procesu ─► NedokoncenaQr (dokončit / zrušit)
OTEVRENA + RestartRady(Z změněno) ─► PropadlaQrPoRestartu ─► zaevidujPropadlouQr | odmitniPropadlouQr
```

### 5.3 Obrazovka QR (`QrPlatba(poradCis)`)

Volání: `QrPlatba.overPredRezervaci` → `ProdejRelace.rezervujQr(polozky, celkem, castHotove)` → `QrPlatba.sestav(ibanText, rezervace, zprava, prostredi, okamzitaPlatba)`; selže-li `sestav` (`Spayd(chyba)`, `Kodovani`), následuje `zrusQr` a chyba. Zobrazení: QR černé na bílém, tichá zóna 4 moduly, **velikost co nejvyšší** (šířka displeje − okraje), text pod ním z téže `Iban` a `RezervaceQr` (částka, VS = číslo dokladu, `ceskeCislo()`); v PLAYGROUNDU pruh „Testovací prostředí – neplaťte“; displej zůstane svítit (`expect fun udrzSvitit(boolean)`; Android `FLAG_KEEP_SCREEN_ON`, iOS `isIdleTimerDisabled`) a jas na maximum (Android `screenBrightness`, vrací se při odchodu) [D].

Tlačítka (dole): **Zaplaceno** (64 dp, primární) a **Zrušit** (sekundární, 56 dp). **Zaplaceno:** potvrzovací dialog „Zákazník zaplatil X Kč převodem?“ (bez PINu, chrání před omylem) [D] → `zaplacenoQr(poradCis, celkem, castHotove)`.

| Výsledek `zaplacenoQr` | UI |
|---|---|
| `Ok(NovaTrzba)` | `Hotovo` → Potvrzení; varování `DokoncenoPozde(pridelen)` větou „Doklad byl dokončen po více než hodině“ |
| `NesouladCastky` | „Částka se nezhoduje s rezervací“; návrat na QR (nelze pokračovat bez nové rezervace) |
| `RezervaceNeplatna` | „Platba už není otevřená“; návrat do Prodeje |
| `UzVyrizeno(zaevidovanoJako)` | „Už zaevidováno jako č. X“ + odkaz na Potvrzení |
| `RestartRady` | „Číslo dokladu už nelze použít (řada čísel se změnila). Platbu zaevidujte jako novou tržbu.“ → dialog klonu (`rozhodnutiZarizeni`, U10a) a po `zvolZ` `zaevidujPropadlouQr` |
| `NeverohodnyCas`, `ZarizeniNeovereno`, `JenOvereni` | jako u prodeje; rezervace zůstává, obsluha opraví čas a zkusí znovu |
| `NeplatnaData` | rezervace zůstává, „Zkontrolujte údaje pokladny“ |
| `DbNedostupna`, `Chyba` | konzervativně `otevrenaRezervace()` + `posledniTrzba()` (viz kap. 5.5) |

**Zrušit:** pro `castHotove = 0` dialog „Zrušit platbu QR?“ → `zrusQr(poradCis)` → Prodej s košíkem zachovaným. Pro **kombinovanou** platbu (`castHotove > 0`) dialog (T2b, `25` kap. 5.3; požadavek UI z kontrolora N1):

> Hotovost 100 Kč už mohla být převzata. Co s ní?
> [Prodat hotově za 100 Kč] [Vrátit hotovost zákazníkovi] [Zpět k QR]

„Prodat hotově“: `zrusQr` pak `prodejHotove(bez položek, castHotove)` (prodej částkou; popis `vychoziPopis`); „Vrátit“: pouze `zrusQr` a obsluha potvrdí „Hotovost vrácena“. Pořadí ošetřit `vykonej` (jedna posloupnost pod jedním zámkem) a po pádu mezi kroky stav „QR zrušeno, hotovost neevidována“ ukáže karta v Prodeji (v kódu jako `StavProdeje.Selhal` s příznakem; přesný tvar upřesní implementace).

### 5.4 Restart a nedokončené QR

- **`UpozorneniPriOtevreni.NedokoncenaQr(poradCis, pridelen, castkaQr, celkem)`** → karta v Prodeji „Nedokončená platba QR č. X (Y Kč)“ s **Dokončit** (otevře QR obrazovku nad `otevrenaRezervace()`; `castHotove = celkem − castkaQr`) a **Zrušit** (`zrusQr` → `NEDOKONCENO`). Dokud je karta, nový QR prodej neprobíhá (`RezervaceExistuje(poradCis)` → nabídne tutéž kartu). Karta nezaniká potvrzením (`UpozorneniPriOtevreni` s `blokuje`), ale vyřízením.
- **`PropadlaQrPoRestartu(poradCis, pridelen, castkaQr, celkem)`:** číslo bylo po restartu řady propadlé, platba mohla přijít. Karta: „Platba QR č. X (Y Kč): zkontrolujte, zda je v bance.“ → **Platba přišla** → `zaevidujPropadlouQr(poradCis, celkem, castHotove)` → nová tržba pod novým číslem (na účtence „Platba QR, VS …“, `34` U22); **Nepřišla** → `odmitniPropadlouQr(poradCis)`. Obsluha ověřuje v bance sama (ověření v banku v1 není).
- **Export propadlých čísel:** `propadlaCisla(od, doExkl)` pro doklad logické řady – v PR C (CSV), UI jen odkaz.

### 5.5 Nejasný výsledek

`ProdejRelace` (kap. 3.3 z `33`) po `DbNedostupna`/`Chyba` u `zaplacenoQr`: `otevrenaRezervace()` (stále otevřená → `Selhal`, lze zopakovat) a `posledniTrzba()` (vznikla nová tržba s číslem rezervace → `Hotovo`). Čtení selhalo → `Nejasny` („Nejde ověřit, zda se platba uložila“, Ověřit znovu).

### 5.6 Kombinovaná platba – zadání

Na Prodeji tlačítko **QR** (celá částka) a odkaz „Část hotově“ → pole „Hotově“ (výchozí 0, ≤ celkem − 1 Kč); zbytek jde QR. Při `castHotove = celkem` je to Hotově. Text na QR obrazovce: „QR: Y Kč · hotově: X Kč“.

---

## 6. Textové wireframy

### 6.1 Nastavení (U6)

```
┌──────────────────────────────────────┐
│ ←  Nastavení                         │
├──────────────────────────────────────┤
│ PRODEJ                               │
│ Pomůcka „přijato → vrátit“      [ ○ ]│
│ Předvolby                          › │
├──────────────────────────────────────┤
│ QR PLATBA                            │
│ Účet pro QR       CZ65 … 5399 (…99)› │
│ Okamžitá platba (PT:IP)         [ ● ]│
├──────────────────────────────────────┤
│ ÚČTENKA                              │
│ Údaje prodejce                     › │
│ EIČ na účtence                  [ ○ ]│
├──────────────────────────────────────┤
│ ZABEZPEČENÍ                          │
│ PIN                      vypnut    › │
│ Mezní doba odezvy FS          6 s  › │
├──────────────────────────────────────┤
│ Diagnostika (jen testovací build)  › │
└──────────────────────────────────────┘
```

### 6.2 QR platba (U8)

```
┌──────────────────────────────────────┐
│ ▓ TESTOVACÍ PROSTŘEDÍ – NEPLAŤTE ▓  │  (jen PG)
│          ┌────────────────┐          │
│          │   ▄▄▄ QR ▄▄▄   │          │
│          │   (max. šířka) │          │
│          └────────────────┘          │
│        250,00 Kč                     │
│        VS 2610000123                 │
│        účet 19-2000145399/0800       │
│  QR 150 Kč · hotově 100 Kč           │
│                                      │
│ [          Zaplaceno          ] 64dp │
│ [ Zrušit ]                           │
└──────────────────────────────────────┘
```

### 6.3 Historie a Detail (U3)

```
Historie                                   Detail  č. 2610000123
[Vše] [Čeká] [Odmítnuto] [Storna]          15. 12. 2026 14:32
14:32  2610000123   250 Kč  ✓ POK         Hotově 100 Kč · QR 150 Kč
14:10  2610000122   -80 Kč  ✓ storno      Prodej částkou: Zboží  250 Kč
13:55  2610000121   120 Kč  ◔ čeká        ✓ Potvrzeno FS (POK …)
13:40  2610000120    50 Kč  ✕ odmítnuto   Zbývá vrátit: 250 Kč
                                           [ Účtenka ]  [ Storno ]
[ Zařadit všechny znovu (1) ]              (u odmítnuté: [ Zařadit znovu ])
```

### 6.4 Storno dialog (U4)

```
Storno dokladu č. 2610000123
Vrátit částku:   [ 250 ] Kč   (Celé)
Peníze vrací:    (●) z pokladny  ( ) převodem
Zbývá po stornu: 0 Kč
                         [ Zrušit ] [ Vrátit 250 Kč ]
──── s PINem:  Zadejte PIN  ● ● ○ ○   [blok číslic]
──── odmítnutá tržba (červený rámeček):
Tržba č. … NENÍ zaevidovaná. Storno ji nenapraví.
[ Zařadit znovu do fronty ]   (sekundárně) [ Přesto vrátit ]
```

### 6.5 Účtenka (U5)

```
┌─ Účtenka ────────────────────────────┐
│ KOPIE                                │
│ Jan Novák · IČO 12345678             │
│ Neplátce DPH · adresa …              │
│ Doklad č. 2610000123  15. 12. 14:32  │
│ Zboží                       250,00   │
│ CELKEM                      250,00   │
│ Zaplaceno hotově 100 · QR 150        │
│ EET POK  xxxx-…                      │
│ EJ 1 · pokladna MOBIL-AB2C           │
│ [ Sdílet PDF ]        [ Zavřít ]     │
└──────────────────────────────────────┘
```

### 6.6 Produkční onboarding (U10)

```
Krok 2 z 5 – Zařízení        Krok 4 z 5 – Prodejce a účet
Používali jste tuto pokladnu  Jméno [__________] Adresa [______]
na jiném telefonu?            IČO [ ] Provozovna [ ] Patička [ ]
(●) Ne, poprvé ( ) Ano → posl. Účet pro QR [ IBAN / číslo účtu ]
    číslo dokladu [_________]   Lze přeskočit (QR pak nebude)
Navržené Z: 4 [Změnit]       [ Pokračovat ] (PIN/dialog při ulož.)

Krok 5 z 5 – Ověření
Test ověřovacím módem: ● probíhá / ✓ spojení s FS funguje /
✕ neproběhl (síť) [Zkusit znovu] [Pokračovat bez testu]
PRODUKCE před fází 5: „Odesílání zatím zavřené (ověření podpisu)“
Potvrďte dnešní datum: [__ . __ . ____]      [ Dokončit ]
```

---

## 7. Testy

**Obecně:** VM v `commonTest` s fake `Jadro` (po [REQ 13]); žádný test nesmí potřebovat DB. Preview pro každou obrazovku v světlém a tmavém režimu, velké písmo; `KontrastTest` platí. Texty jen v resources (klíče anglicky, česky).

| PR | Testy |
|---|---|
| U1 | VM: chip `POCATECNI`/klid; layout předvoleb (max 2 řady, prázdný košík); intent jen volaný přes `expect` (fake) |
| U2 | `OvereniObsluhy` fake: pokusy, zámek, restart čítače; `PotvrzeniAkceHost`: bez PINu dialog, s PINem PIN; PIN nikdy v `SavedStateHandle`; ruční: zapnout, změnit, zapomenout |
| U3 | seznam/filtry/stránkování, prázdný, chyba čtení; `znovuZaradit` výsledky (`Ok`, `NeniCo`, `Zavreno`, `Chyba`); hromadně počty |
| U4 | stornu zbytek, `StornoNelze` všechny větve, `NeverohodnyCas`, dvojitý stisk (`vykonej` serializuje), po `Chyba` `posledniTrzba()`, `PuvodniOdmitnuta` karta, PIN a dialog |
| U5 | `potrebaPopisu`, `NeplatnyPopis`, `ProdejceNenastaven`, nouzové vydání, `KanalUctenky` mapování, sdílení fake |
| U6/U7 | přepínače zapisují klíč, `DbNedostupna`/`JenOvereni` zablokují, `Iban.parsuj` všechny `ChybaUctu` → věty, **audit `ZMENA_PRODEJCE` volán s maskovaným účtem** (fake `Prodejce`), upozornění „účet změněn“ |
| U8 | `vykonej` Mutex: `zaplacenoQr` souběžně s `prodejHotove`; všechny výsledky tabulky 5.3; kombinovaná platba Zrušit tři cesty; `NedokoncenaQr`/`PropadlaQrPoRestartu` karty a akce; `RestartRady` → dialog klonu; po restartu (`otevrenaRezervace`) |
| U9 | haléře: `celkem` = Σ položek + doplněk; zaokrouhlení v storně |
| U10 | volba Z (`neuplnost`, `volnaZ` prázdná), klon dialog 4 důvody, `ZmenaZVysledek` všechny větve, test ověřovacím módem 3 výsledky, PRODUKCE zavřeno B-2 |

**Ruční průchod (Motorola, PG, po každém PR):** U2 PIN zapnout, zadat špatně 6×, restart aplikace (zámek trvá), zapomenutý PIN; U3/U4 prodat 3 tržby, jednu stornovat částečně, offline odmítnutou nasimulovat nelze → test s fake `Jadro`; U8 QR naskenovat ve dvou bankovních aplikacích (částka, VS, `PT:IP`), kombinovaná platba, Zrušit v každé větvi, **zabít aplikaci na QR obrazovce** → `NedokoncenaQr`; U5 PDF do Gmailu; U10 jen na simulaci klonu (kopie DB). Tmavý režim, 130 % písmo, jedna ruka.

---

## 8. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | PIN působí jako ochrana dat, ale `core` ho nevynucuje | jasná věta v UI/PRIVACY; `bezpecak` U2 [Q 2] |
| R2 | Zapomenutý PIN = zamčená citlivá akce | zámek zařízení jako obnova; nikdy mazání dat |
| R3 | Stornem „opravená“ odmítnutá tržba (uživatel věří, že je vyřízeno) | `Odmitnuta` banner, storno sekundární, `PuvodniOdmitnuta` karta, [Q 5] |
| R4 | Dvojí tržba z QR nebo storna (zrušení po commitu) | vše přes `vykonej`; `posledniTrzba()` po nejasném (REQ 6: `celkem`, `typ`) |
| R5 | Přijatá QR platba po restartu řady zůstane neevidovaná | karta `PropadlaQrPoRestartu`; ruční ověření v bance; `zaevidujPropadlouQr` |
| R6 | Změna účtu pro QR podvržena (útočník s odemčeným telefonem) | U13: PIN/dialog, audit maskovaně, upozornění „účet změněn“ (REQ 20); po obnově ze zálohy potvrzení účtu |
| R7 | Banka nepřijme `PT:IP` | ruční test před ostrým provozem (`34` 4.5), přepínač v Nastavení |
| R8 | Příliš mnoho obrazovek zvedne počet ťuknutí v prodeji | Hotově zůstává 1–2 ťuky; Historie/Nastavení mimo hlavní tok |
| R9 | Produkční onboarding ukáže „ostrý provoz“, ač odesílání je zavřené (B-2) | text „Odesílání zatím zavřené“, žádný zelený stav; release s `OSTRY_PROVOZ_CORE=false` |
| R10 | Úložiště `nastaveni` v DB: nastavení ztratí `JEN_OVERENI`/poškozená DB | přepínače neaktivní s vysvětlením; výchozí hodnoty při chybě čtení |
| R11 | Rozsah 10 PR protáhne fázi 4 | pořadí kap. 1; U9 a U10 lze odsunout za pilot (autor) |
| R12 | Jas a `KEEP_SCREEN_ON` vybijí baterii | jen na obrazovce QR, vrací se při odchodu |

---

## 9. Otázky pro autora

**[Q 1] Rozdělení 4c-2.** Doporučeno **A**.
- **A (Recommended):** 10 menších PR podle kap. 1.1 (U1–U10b), `core` požadavky samostatně.
- B: 5 větších PR (kap. 1.2 B).
- C: nejdřív produkční onboarding (U10a/b předsunout po U2), zbytek později.

**[Q 2] PIN – úložiště a zapomenutý PIN** (rozhodnutí pro `bezpecaka`, autor schvaluje). Doporučeno **A**.
- **A (Recommended):** PBKDF2 hash v platformním trezoru (Keystore/Keychain), ne v DB; zapomenutý PIN se obnoví zámkem zařízení; po obnově zálohy je PIN vypnut.
- B: hash v tabulce `nastaveni` (jednodušší, jde do zálohy; po obnovené záloze PIN platí dál, ale hash je v nešifrované záloze).
- C: místo vlastního PINu jen zámek zařízení (biometrie/`DEVICE_CREDENTIAL`); žádný vlastní PIN (autor `33` Q3 ho chtěl vlastní, volitelný).

**[Q 3] Zaplaceno u QR – potvrzení.** Doporučeno **A** ([D] v kap. 5.3).
- **A (Recommended):** potvrzovací dialog „Zákazník zaplatil X Kč?“ (bez PINu).
- B: bez dialogu (rychlejší, hrozí tržba bez platby při nechtěném ťuknutí).
- C: dialog jen u částek nad limit (např. 1 000 Kč).

**[Q 4] Kde se ukládají přepínače nastavení.** Doporučeno **A**.
- **A (Recommended):** tabulka `nastaveni` v DB přes veřejné API `core` ([REQ 15]); jde do zálohy.
- B: platformní úložiště `multiplatform-settings` (nová závislost, mimo zálohu, `bezpecak`).
- C: do doby schématu PR B/C pouze v paměti (ztratí se po restartu; jen pro vývoj).

**[Q 5] Storno odmítnuté tržby – co nabídnout** (`kontrolor-eet`; `25` P3 A: core storno odmítnuté povolí s varováním). Doporučeno **A**.
- **A (Recommended):** primárně „Zařadit znovu“; storno jen sekundárně s varovným dialogem a po dokončení kartou `PuvodniOdmitnuta`.
- B: u `Odmitnuta` storno vůbec nenabízet (UI přísnější než core; vrácení peněz pak jen mimo pokladnu).
- C: storno nabízet stejně jako u ostatních, jen s varováním na Potvrzení.

**[Q 6] Spropitné v 4c-2.** Doporučeno **A**.
- **A (Recommended):** ne (jen zaokrouhlení hotovosti na Kč v U9); spropitné po pilotu.
- B: ano, v U9 (`Doplnek.Spropitne`; `06` neříká).

**[Q 7] Náprava odmítnuté tržby s opravenými daty (`26` D1).** Doporučeno **A**.
- **A (Recommended):** v 4c-2 jen „Zařadit znovu (stejná Data)“; rozhodnutí varianty (a)/(b) před ostrým provozem zvlášť, UI pak doplní.
- B: rozhodnout teď (a) stejné číslo / (b) nové číslo a zahrnout do U3 (vyžaduje `core` PR: `nahrazuje_trzba_id`, stráže).

**Drobnosti k potvrzení autorem [D]:** stránkování Historie kurzorem; max. 2 řady předvolek; EIČ a PT:IP bez PINu; PIN 4–6 číslic; `FLAG_SECURE` na PIN dialogu; storno bez položek; max jas a `KEEP_SCREEN_ON` na QR; pomůcka vrácení bez PINu.

---

## 10. Dopady a požadavky

### 10.1 Nové a upřesněné [REQ]

| # | Komu | Požadavek |
|---|---|---|
| [REQ 1] | `core` | `overCas()` – beze změny z `33`; U2 (potvrzení času bez prodeje) |
| [REQ 2] | `core` | veřejné zaokrouhlení hotovosti (`ValidaceProdeje.zaokrouhleni` je `internal`); pro U9 i storno |
| [REQ 3] | `core`/`eet` | test ověřovacím módem: `suspend fun overSpojeni(): VysledekTestu` (`Ok`, `SitNedostupna`, `Odmitnuto(kod)`, `Zavreno` = B-2); v PRODUKCI vrací `Zavreno` do fáze 5 |
| [REQ 6] | `core` | **upřesnění:** `NovaTrzba`/`posledniTrzba()` nese `celkem` (`Halere`) a `typ` (`PRODEJ`/`STORNO`); pro dohledání po nejasném výsledku storna a QR |
| [REQ 7] | `core` | **upřesnění:** zařazení odmítnutých zpět, jednotlivě (`znovuZaradit`, hotovo) i hromadně (viz REQ 19); podmínka ostrého provozu |
| [REQ 11] | PR 7 | znovu otevřít relaci (`Poskozena`, `ChybaIo`); U10a |
| [REQ 13], [REQ 14] | `core` | beze změny (U1) |
| **[REQ 15]** | `core` | `PokladnaCore.nastaveni: NastaveniPokladny`: `Flow<Nastaveni>` (`pomuckaVraceni`, `okamzitaPlatba` (`NastaveniQr`), `eicNaUctence`, `prodej.vychozi_popis`) a typované zápisy (`ProdejVysledek`-like výsledek: `Ok | JenOvereni | DbNedostupna | Chyba`); klíče v tabulce `nastaveni` (`Konfigurace.sq`), PIN hash se **neukládá** |
| **[REQ 16]** | `core` | `PokladnaCore.prodejce: Prodejce`: `nacti(): UdajeProdejce?`, `uloz(UdajeProdejce, potvrzeniUctu): VysledekProdejce` s validací limitů `34` kap. 3.2, `Iban.parsuj` a **auditem `ZMENA_PRODEJCE`** (účet maskovaně, poslední 4 číslice); výsledek `NeplatnyVstup(pole)`, `JenOvereni`, `DbNedostupna`; podmínka U13 |
| **[REQ 17]** | `core` | `PokladnaCore.historie`: `seznam(filtr, kurzor, limit): Stranka<RadekHistorie>` (id, `poradCis`, `datTrzby`, `typ`, `celkem`, `hotove`, `qr`, `stavEet`), `detail(id): DetailTrzby` (položky/prodej částkou, rozpad platby, `zbytekKStornu`, vazba na storna a původní tržbu) + `Flow` změn; čtení nad stávajícími tabulkami; **podmínka REQ 7 UI** |
| **[REQ 18]** | `core` | `PokladnaCore.uctenky: UctenkyService` (`UctenkyService.vytvor(evidence, …)` je v `core`, chybí napojení na `PokladnaCore` a implementace `EvidenceUctenek` nad DB = PR B schématu `35`); `Jadro.uctenky` |
| **[REQ 19]** | `core` | `EetFronta.znovuZaraditVse(): ZasahVysledekHromadny(pocet)` (R29, `16` kap. 5.3) s auditem jako `ZASAH_ODMITNUTA` |
| **[REQ 20]** | `core` | `UpozorneniPriOtevreni.UcetPoZmene(datum)` (maskovaný účet změněn, `34` kap. 14) trvalé do potvrzení obsluhou; po obnově ze zálohy s jiným IBAN potvrzení účtu |
| **[REQ 21]** | `shared` (ne `core`) | `ProdejPristup` (`Jadro`) rozšířit o `rezervujQr`, `zaplacenoQr`, `zrusQr`, `zaevidujPropadlouQr`, `odmitniPropadlouQr`, `storno`, `otevrenaRezervace`, `propadlaCisla`, `potvrdCasTelefonu`; `HotovaTrzba` dostane `celkem`, `typ` |

### 10.2 Dopady na dokumenty (provede dokumentarista po schválení)

| Soubor | Změna |
|---|---|
| `00` | řádek `36` |
| `33` kap. 12 | odkaz na `36` (pořadí U1–U10) |
| `12` fáze 4 | rozepsat 4c-2 na U1–U10b a C0; odškrtnout po merge |
| `34` kap. 14 | U13: konkrétní PR (U7), U8; `qr.okamzita` v Nastavení (U6) |
| `35` | PR B: napojení `Predvolby` a `EvidenceUctenekDb` do `PokladnaCore`; [REQ 15], [REQ 16], [REQ 17] jako rozšíření schématu/čtení |
| `28` | [REQ 19] `znovuZaraditVse` |
| `32` kap. 8a | [REQ 11] beze změny; `RelaceDb` v U10a |
| `26` D1 | odkaz na [Q 7] |
| `06` kap. 5 | PIN: seznam citlivých akcí (kap. 3.1) |
| `11` | ruční checklist U2–U10 |
| `CLAUDE.md` | beze změny |

---

## Odkazy

`06` kap. 3–7 · `12` fáze 4 · `17` kap. 7 · `25` kap. 5.3–5.5 · `26` D1 · `28` kap. 2, 5, 8 · `31` · `32` kap. 8, 8a · `33` · `34` kap. 3–4, 8–9, 14 · `35` PR A–D · kód: `core/…/prodej/ProdejService.kt`, `ProdejVysledek.kt`, `fronta/EetFronta.kt`, `qr/QrPlatba.kt`, `uctenka/UctenkyService.kt`, `EvidenceUctenek.kt`, `Zarizeni.kt`, `Konfigurace.kt`, `Otevreni.kt`, `konfigurace/Iban.kt`, `shared/…/jadro/*`, `prodej/NastaveniProdeje.kt`.
