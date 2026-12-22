# 36 – Návrh: UI 4c-2 (produkční onboarding, nastavení, PIN, QR, historie, storno, účtenka)

**Verze 3, 16. 12. 2026 – schváleno autorem 16. 12. 2026** (v2.1 po 2 kolech review `oponent`, `kontrolor-eet`, `bezpecak`; v3 rozhodnutí autora Q1–Q8, kap. 9). Jen návrh (obrazovky, toky, rozhraní, rozdělení do PR); žádný kód. Modul `shared` (Compose MP); iOS se jen kompiluje. **[D]** = drobnost zvolená doporučenou variantou, k potvrzení autorem; bezpečnostní a EET rozhodnutí jsou otázky v kap. 9. Vypořádání review: kap. 11.

**Vazby:** `33` v2.1 (kap. 10, 11, 12, 14) · `34` (QR, účtenka; U13, U24) · `35` (schéma, PR A–D) · `25` kap. 5, 17 · `26` D1 · `28` · `17` kap. 7 · `32` kap. 8, 8a (7d1) · `31` · `06` kap. 3–7 · `12` fáze 4.

**Značení:** **[REQ n]** požadavek na jinou oblast (kap. 10; 1–14 z `33`, od 15 nové) · **[Q n]** otázka autorovi (kap. 9) · **TODO-F** dočasné rozhraní v `shared`. Typy `core` ověřeny v kódu `main` (9e3b149); #75 (`NastaveniQr`) a #76 (`35`, PR A) jsou nemergnuté.

---

## 0. Shrnutí a doporučení

1. **Samostatný `docs/36`, ne kapitola v `33`.** `33` je schválený a odpovídá implementaci 4c-1; 4c-2 má vlastní pořadí, otázky a [REQ]. V `33` kap. 12 jen odkaz.
2. **11 UI PR (U1–U9, U10a, U10b) a 5 PR `core` (C0–C4)**, REQ 18 patří do PR B schématu (`35`). Pořadí a závislosti: kap. 1.
3. **Jeden automat operací s tržbou** (kap. 2.7): `StavProdeje` nese typ operace a původ; prodej, QR i storno sdílejí `Mutex`, ale žádná operace se tiše nezahodí a obrazovka reaguje jen na svou operaci.
4. **PIN je jen vrstva UI**, ne hranice bezpečnosti (`core` ho nevynucuje). PIN lze zapnout jen se zámkem zařízení; data se nikdy nemažou (kap. 3, [Q 2]).
5. **Nastavení v tabulce `nastaveni` a `prodejce` (DB) přes typované API `core`** ([REQ 15], [REQ 16]); žádný obecný zápis, allowlist klíčů; úložiště mimo DB (B) zamítnuto bezpečákem. PIN se do DB neukládá.
6. **QR se zapne až s U8**, který vyžaduje U2 (PIN/dialog), U7 (prodejce, audit `ZMENA_PRODEJCE`), #75 a **[REQ 22]** (atomické „zrušit QR + prodat hotově“). Do U10a byl QR jen v PLAYGROUNDU; od 19. 12. 2026 je zapnutý i v PRODUKCI. **Atomické `zrusQrProdejHotove` (REQ 22) v kódu není** a zůstává podmínkou kombinované platby (QR + hotovost); QR na celou částku ho nepotřebuje. **Stav 22. 12. 2026:** REQ 22 implementováno ve větvi `feat/kombinovana-platba` (průchod na emulátoru hotov, bez PR; `50`).
7. **Odmítnuté tržby:** primárně „Zařadit znovu“ (REQ 7, podmínka ostrého provozu); storno jen sekundárně s varováním. Hromadné zařazení může spustit blokaci `SYSTEMOVA` – dialog to říká (kap. 4.3).
8. **Haléře a doplněk (U9)** po REQ 2 a REQ 6; u storna a prodeje částkou bez položek jen celé Kč (kap. 4.2).
9. **Produkční onboarding poslední** (U10a, U10b): 7d1, REQ 3, REQ 11; v PRODUKCI před fází 5 zůstává prodej zakázán (B-2, `PROSTREDI_NEPOVOLENO`).
10. **Ověření U10 nejde ručně** (debug = jen PG, volba Z jen v PRODUKCI): testy VM s fake + integrační JVM testy `core` nad produkční DB; zbytek je riziko R13.
11. **Otázky pro autora: 8** (kap. 9), z toho `bezpecak` Q 2–Q 4, `kontrolor-eet` Q 5, Q 7, Q 8.
12. **Odhad celku** ~18–22 dnů práce agentů; kritická cesta vede přes nemergnuté #76 → PR B → C1 → U6/U7 → C3 → U8 (kap. 1.1).

---

## 1. Rozdělení do PR

**Změna plánu (autor, 16. 12. 2026):** priorita je funkčnost pro stánkaře – předvolba nebo částka → Hotově, nebo QR → Zaplaceno → EET.
- **PIN (U2a) odložen**; rozpracovaná větev `feat/ui-u2a-pin` (hotová a zrevidovaná) čeká. Citlivé akce do té doby bez PINu (jen potvrzovací dialog tam, kde je uveden).
- **Zámek orientace na výšku** (Android `screenOrientation`, iOS `Info.plist`) – #86.
- **QR platba bez PINu a bez auditu `ZMENA_PRODEJCE`** – ruší se podmínka `34` U13 / bezpecak V1 a [REQ 20] (`UcetPoZmene`). Účet pro QR (IBAN nebo číslo účtu) se zadává v onboardingu i v Nastavení spolu se jménem a adresou prodejce (NOT NULL), obyčejné uložení se stávajícími CHECKy. Core API: `prodejce()`/`ulozProdejce()`, `qrOkamzita`/`nastavQrOkamzita`, volitelně [REQ 6] (core session „C-QR“). **První QR PR jen na celou částku**, kombinovaná platba ([REQ 22]) ve druhém kroku.
- **Pořadí:** na výšku → úprava předvoleb (`core.predvolby`, #81) → QR (celá částka) → QR kombinovaná (REQ 22) → U2b potvrzení času (po C0; scénář kap. 2.1). Kombinovaná: 22. 12. 2026 implementována ve větvi (`50`).
- **`bezpecak`** jen u odesílání do EET a klíče certifikátu (pravidlo úměrnosti autora).

### 1.1 Doporučená varianta (A)

| PR | Obsah | Závisí na | Agenti (`15`) | Odhad |
|---|---|---|---|---|
| **C0** `core` | [REQ 1] `overCas`, [REQ 2] zaokrouhlení veřejně, [REQ 6] `celkem`+`typ` v `NovaTrzba`, [REQ 9] hodnoty v `NeverohodnyCas`, [REQ 13] testovací továrny, [REQ 14] `prepocteno` | – | koder sonnet, tester, oponent, **kontrolor-eet** | 2 d |
| **C1** `core` | [REQ 4] záznam potvrzení odpovědnosti, [REQ 15] nastavení, [REQ 16] prodejce + audit, [REQ 20] `UcetPoZmene`, **audit obnovy PINu a 72h vypnutí PINu (změna schématu)** | #76 (PR A schéma), #75; po 7b a PR B (`PokladnaCore.kt`) | koder **opus**, tester opus, oponent, **bezpecak**, kontrolor-eet | 3 d |
| **C2** `core` | [REQ 8] `transactionId`, [REQ 17] historie a detail (vč. detailu pokusů), [REQ 19] `znovuZaraditVse` | – (čte stávající tabulky) | koder, tester, oponent, **kontrolor-eet** | 2,5 d |
| **C3** `core` | [REQ 22] atomické `zrusQrProdejHotove`, [REQ 23] vratka bez vazby (`17` kap. 7, O10) | C0 | koder **opus** (prodej), tester opus, oponent, **kontrolor-eet** | 3 d |
| **C4** `core`/`eet` | [REQ 3] test ověřovacím módem | – | koder opus (`eet`), tester, oponent, **bezpecak** (síť), **kontrolor-eet** | 2 d |
| PR B (`35`) | `Predvolby`, `EvidenceUctenekDb`, **[REQ 18]** `PokladnaCore.uctenky` | #76 | podle `35` + `kontrolor-eet` | `35` |
| **U1** drobnosti | „Nastavit čas“, předvolby (max. 2 řady), chip `POCATECNI`, továrny | C0 | designer, tester | 1 d |
| **U2** PIN a potvrzení akcí | `OvereniObsluhy`, `PotvrzeniAkceHost`, PIN úložiště (Android; iOS PIN nenabízí), `ProdejPristup` rozšíření [REQ 21] | C0 (REQ 1, 9), `potvrdCasTelefonu` | designer, **bezpecak** (návrh i diff), tester opus | 3 d |
| **U3** historie, detail, zařazení zpět | Historie, Detail, `znovuZaradit`, hromadně | C2 | designer, **kontrolor-eet**, tester | 2 d |
| **U4** storno | storno z Detailu, vratka bez vazby, `ProdejRelace` operace | U2, U3, C0, C3 (REQ 23) | designer, **kontrolor-eet**, **bezpecak**, tester **opus** (mění `ProdejRelace`) | 2,5 d |
| **U5** účtenka | náhled, popis, PDF, sdílení | PR B (REQ 18), U3 | designer, **bezpecak** (PDF s osobními údaji), tester | 1,5 d |
| **U6** nastavení a předvolby | Nastavení, předvolby, pomůcka, PT:IP, EIČ, mezní doba | C1, PR B, #75, U2 | designer, **bezpecak** (nastavení, mezní doba), tester | 2,5 d |
| **U7** prodejce a účet | formulář, IBAN, audit, `UcetPoZmene` | C1, U2 | designer, **bezpecak**, tester | 2 d |
| **7c** (PR 7) | ochrana dat Android (manifest, pravidla zálohy) | – (hned) | PR 7 (`32`) | dle `32` |
| **7a** (PR 7) | platforma Android (trezor, hodiny); mění `PokladnaCore.kt` | – | PR 7 (`32`) | dle `32` |
| **7b** (PR 7) | otisk schématu; mění `PokladnaCore.kt` | 7a, #76 (PR A) | PR 7 (`32`) | dle `32` |
| **7d1** (PR 7) | `RelaceDb`, skutečné služby, REQ 10, REQ 11; **jediný vlastník** `ModulyProstredi.kt`, `RelacePokladny.kt` | **7a** (`32` kap. 0.5); běží souběžně s U-PR (ty jeho soubory nemění) | PR 7 (`32`) | dle `32` |
| **7d2** (PR 7) | pozadí Android | 7d1, 7c, 7b | PR 7 (`32`) | dle `32` |
| **U8** QR | QR, kombinovaná, nedokončená a propadlá rezervace | U7, U2, C3, #75, REQ 21 | designer, **kontrolor-eet**, **bezpecak**, tester opus | 3,5 d |
| **U9** haléře | haléřová částka, `Doplnek.Zaokrouhleni`. **Zaokrouhlení hotovosti hotovo ve větvi** `fix/zaokrouhleni-hotove` (schváleno 22. 12. 2026): `JadroCore` předává doplněk vždy, tlačítko Hotově a „Přijato → Vrátit“ počítají se zaokrouhlenou částkou, součet a QR zůstávají přesné; součet do 0,49 Kč jen QR. Zadávání haléřů v číselníku a předvolbách není | C0 (REQ 2, 6) | designer, **kontrolor-eet**, tester | 1,5 d |
| **U10a** onboarding – zařízení | volba Z, klon, `RESTART_RADY` + QR | **7a, 7c, 7d2** (U10a zakládá produkční DB; `22` kap. 15, `32` kap. 0.5), 7d1 (REQ 11), U2, U8, C1 (REQ 4) | designer, **kontrolor-eet**, **bezpecak**, tester opus | 3 d |
| **U10b** onboarding – ověření | test ověřovacím módem, účet, prodejce, datum | U10a, C4, U7 | designer, **kontrolor-eet**, bezpecak (diff), tester | 2 d |

**Pořadí:** `PokladnaCore.kt` mění C0–C4, 7a, 7b i PR B, proto **striktně po sobě** (nikdy souběžně): **C0 → C2 → C3 → 7a → 7b → PR B → C1 → C4**. UI větve se na to napojují: C0 → U1 ∥ U2; C2 → U3; C3 → U4; 7c hned; 7a → 7d1 (souběžně s U-PR, jiné soubory; UI PR `ModulyProstredi.kt` a `RelacePokladny.kt` nemění, registrují jen v `AppModule.kt`); PR B → U5; C1 (po #75) → U6 → U7 → U8 → U9; 7d2 (po 7d1, 7c, 7b) → C4 → U10a → U10b.

**Kritická cesta:** #76 (PR A) → 7a → 7b → PR B → C1 → (U6 → U7 → U8) ∥ (7d1 → 7d2) → C4 → U10a → U10b; produkční onboarding čeká na nejpozdější z obou větví. Nezávislé větve: C0/U1/U2, C2/U3, C3/U4 (před 7a).

**Přechodné chování před U10a (K1 kontrolora, R17):** `RestartRady` u `zaplacenoQr` je v PRODUKCI nepřípustné bez dialogu klonu; proto QR v PRODUKCI do U10a skryté (PG volbu Z nemá, `RestartRady` nenastane).

**Podmínky zapnutí QR v PRODUKCI (U10a) – splněné (#96, #98, #99), QR v PRODUKCI zapnuto 19. 12. 2026 (`QR_V_PRODUKCI = true`, `qrZapnuto` v DI `true`):**
- **Skrytí „Zrušit“ odvozené z DB**, ne jen z výsledku `RestartRady` v paměti: buď `zaplacenoPredRestartem` (zapsaný stisk Zaplaceno) skryje Zrušit na kartě „Nedokončená QR“ i na QR obrazovce po restartu, nebo stráž v `core.zrusQr` ([REQ 22]). Do té doby by po restartu šlo zrušit rezervaci se zaplacenou platbou.
- **Potvrzení času u `NeverohodnyCas` s tokenem (U2b):** UI zatím jen hlásí „pozdní evidence, opravte hodiny“; v PRODUKCI musí jít `potvrdCasTelefonu(token)`.

### 1.2 Alternativy

- **B – 5 větších PR** (U1+U2, U3–U5, U6+U7, U8+U9, U10): méně režie, ale diffy nad 1500 řádků a PIN s QR v jednom PR; nedoporučeno.
- **C – produkční onboarding dřív** (po U2): dává smysl jen pro ruční zkoušku klonu; ostrý provoz stejně blokuje fáze 5 a REQ 7.
- **D – historie a storno společně:** storno je citlivé (kontrolor, PIN), historie jen čtení.

---

## 2. Obrazovky a toky po PR

### 2.0 Navigační graf

```
Prodej ──► Historie ──► Detail(trzbaId) ──► Storno(trzbaId) | Ucenka(trzbaId)
Prodej ──► QrPlatba(poradCis)        [U8]       (Zpět → dialog Zaplaceno / Zrušit)
Prodej ──► Nastaveni ──► Predvolby | Prodejce | Pin | Mezni doba | Diagnostika (debug)
Start  ──► Onboarding(PRODUKCE: ODPOVEDNOST → ZARIZENI → CERTIFIKAT → PRODEJCE → OVERENI)   [U10]
```

### 2.1 U1 – drobnosti

| Položka | Řešení |
|---|---|
| „Nastavit čas“ | Android: `Settings.ACTION_DATE_SETTINGS` přes rozhraní `SpousteciNastaveni` v Koinu (drží `Context`), ne `expect fun`; **iOS jen textový návod** („Nastavení › Obecné › Datum a čas“); po návratu `prepocitejCas()` |
| předvolby | blok hned pod částkou i při prázdném košíku, **max. 2 řady**, zbytek „Další“ (po U6 správa) [D] |
| chip `POCATECNI` | po [REQ 14] `prepocteno=false` → „Zjišťuji stav…“, jinak zelená „Nic nečeká“ |
| `Jadro` továrny | po [REQ 13] bez adaptérů; `JadroCore` mapování dostane test |

### 2.2 U6 – Nastavení

| Řádek | Typ | Výchozí | Úložiště | Pozn. |
|---|---|---|---|---|
| Pomůcka „přijato → vrátit“ | přepínač | vypnuto | `nastaveni` (allowlist) | bez PINu [D] |
| Okamžitá platba (PT:IP) | přepínač | zapnuto | `qr.okamzita` (`NastaveniQr`) | bez PINu [D] |
| EIČ na účtence | přepínač | vypnuto | `uctenka.eic` | text: „U fyzické osoby může být EIČ rodné číslo.“ |
| Výchozí popis zboží | text | „Zboží“ | **jediný zdroj `prodejce.vychozi_popis`** | klíč `prodej.vychozi_popis` se nezavádí; `NastaveniProdeje.vychoziPopis` čte z prodejce |
| Limit vratky bez dokladu | celé Kč | 1 000 Kč | `nastaveni` klíč `vratka.limit_bez_dokladu` | bez PINu; 1 Kč – 1 000 000 Kč |
| Údaje prodejce a účet | podobrazovka | – | `prodejce` | U7 |
| Předvolby | seznam | – | `predvolba` (PR B) | bez PINu [D] |
| Mezní doba odezvy (2–20 s) | výběr | z `UdajePokladny` | `upravPokladnu` | `CitlivaAkce.NASTAVENI_PROVOZU` |
| PIN | podobrazovka | vypnut | trezor | kap. 3 |
| Diagnostika | jen `jeLadici` | – | – | beze změny |

`NastaveniViewModel` čte `Flow` z [REQ 15]; zápisy jsou typované funkce `core` (`Ok | JenOvereni | DbNedostupna | Chyba`). Při chybě čtení platí **bezpečné výchozí hodnoty** (R10); v `nastaveni` není žádný bezpečnostní příznak (PIN stav je v trezoru).

### 2.3 Historie a Detail (U3)

- **Historie:** od nejnovější, kurzor, filtr „Vše | Čeká | Odmítnuto | Storna“. Řádek: čas, číslo, částka (storno záporně), chip **vlastního** stavu EET řádku (storno má svůj). Prázdný stav „Zatím žádné tržby.“; chyba čtení → Zkusit znovu.
- **Detail:** číslo, datum s rokem, rozpad platby, položky nebo „Prodej částkou“, stav EET živě, varování FS, `zbytekKStornu`, vazby na storna. Akce: Účtenka, Storno, u `Odmitnuta` Zařadit znovu.
- **Detail odmítnuté tržby:** kód FS (`kod = null` → „FS odpověď bez kódu“), `X-Global-Transaction-Id` (B-3, pro podporu; [REQ 8], [REQ 17] detail pokusů), „Tržba NENÍ zaevidovaná“; lhůty 24/48 h jen jako upozornění, **ne ochrana** (u odmítnuté neplatí).

### 2.4 Účtenka (U5)

`UctenkyService.pripravit(trzba, texty)` → `potrebaPopisu` → dialog „Popis zboží“ (předvyplněno `navrhPopisu`/`prodejce.vychozi_popis`) → náhled (`UctenkaNahled`) → **Sdílet PDF** (`vydej(…, KanalUctenky.PDF, …)`, `PdfUctenky.vytvor`, FileKit; ověřit `FLAG_GRANT_READ_URI_PERMISSION`) | Zavřít. Zobrazení jen na displeji = `KanalUctenky.DISPLEJ` (nezakládá „KOPII“). Chybové výsledky: `ProdejceNenastaven` (odkaz do Nastavení), `NeplatnyPopis`, `LimitVydani`, `Soubeh`; `zaznamenano=false` → „Vydání se nepodařilo zaznamenat“. **EET řádek:** POK celý (zalomit za `-`), jinak „EET: čeká na potvrzení“. `bezpecak`: PDF s osobními údaji v cache `uctenky/` (úklid 24 h, bez zálohy, `34` kap. 8).

### 2.5 Zařízení a onboarding v PRODUKCI (U10a/U10b)

- **Volba Z:** `nactiVolbuZ(rucne)` → `VolbaZVysledek.Volba` (`navrhZ()`, `neuplnost` → „Z nejde navrhnout, ověřte ručně“); `RucniVylouceni(drivePouzitaZ, posledniCislo)` z odpovědi „používali jste dříve“; uložení `zalozPokladnu(volba, udaje, z, odpovedi, potvrzena)`. Texty z `25` kap. 17: „**Ruční vyloučení Z platí 2 roky**“, varování o `id_pokl` po klonu (musí být nové), změna EIČ jen u téhož poplatníka.
- **`ZmenaZVysledek`:** `Zmeneno(znackaZapsana)` (`false` → „Zkusit zapsat značku“), `Neaktualni` (znovu načíst volbu), `VyzadujePotvrzeni` (dialog), `VyzadujePotvrzeniUdaju(varovani)`, `ZNeniVolne`, `ZVycerpano`, `IdPoklMusiBytNove`, `NeverohodnyCas`, `NeplatneUdaje(pole)`, `ZnackaNezapsana`, `Nepovoleno`, `Zavreno`, `Chyba`.
- **Dialog klonu** (`rozhodnutiZarizeni` ≠ null: `NOVA_DB`, `JINA_INSTALACE`, `ZNACKA_CHYBI`, `RESTART_RADY`): modální, prodej zakázán, výchozí odpověď vždy „Jiný telefon“; `potvrdPuvodniTelefon` jen při `puvodniTelefonPovolen`.
- **K1 – `RESTART_RADY` s otevřenou rezervací:** před `zvolZ` dialog **„Přišla platba za QR č. X (Y Kč)?“** (číslo, čas `pridelen`). **Ano i Nevím:** nejprve `zaplacenoQr(poradCis, celkem, castHotove)` (zapíše stisk; `25` kap. 17, R-c, 0.9 Q7 A), pak `zvolZ`, pak karta `PropadlaQrPoRestartu` (kap. 5.4): **Platba přišla** → `zaevidujPropadlouQr`, **Nepřišla** → `odmitniPropadlouQr`. Karta i `zaevidujPropadlouQr` vyžadují zapsaný stisk (`Otevreni.kt`, `ProdejServiceImpl`, `CiselnaRada.sq`, `25`); bez stisku se položky smažou a platba by zmizela, proto **bez karty končí jen jednoznačné „Ne“** u čistě QR rezervace (`castkaQr = celkem`). Vrátí-li `zaplacenoQr` `NeverohodnyCas` (stisk se nezapsal), dialog na `zvolZ` **nepokračuje** (opravit hodiny, zopakovat). U **kombinované platby** (`castkaQr < celkem`) ani „Ne“ nesmí rezervaci jen propadnout: vždy přes stisk a karta pak nabídne `odmitniPropadlouQrProdejHotove` ([REQ 22]), jinak by hotovostní část zůstala bez evidence. `zvolZ` a `potvrdPuvodniTelefon` jdou **mimo `vykonej`**; QR obrazovka reaguje na `rozhodnutiZarizeni` (zablokuje Zaplaceno/Zrušit a ukáže dialog).
- **U10b – test ověřovacím módem (C4, řídicí session 16. 12. 2026):**
  - `Ok` s **varováním kódu 1** (EIČ ≠ certifikát) nebo **6** (`id_jednotky`) je přesně ta chyba nastavení, kterou má test najít → UI ji ukáže jako výsledek k opravě (s odkazem na Údaje pokladny / certifikát), ne jen „OK“.
  - `Odmitnuto(4)` → hláška o certifikátu a klíči (neplatný podpis zprávy, ověřit certifikát; jako u kódu 4 v kap. 4.1).
  - Tlačítko **Otestovat** je během běhu zakázané (jeden test najednou).
  - Úspěch = text „**spojení navázáno**“, ne „ověřeno FS“ – podpis odpovědi FS se do fáze 5 neověřuje (B-2/B-3).
  - Stav **`Zavreno`** (jen B-2 v PRODUKCI, odesílání do FS zatím zavřené) má vlastní text, odlišný od `Nepovoleno` (prostředí) a `OdesilacNedostupny` (síť/odesílač).
  - Varování 4/5 (čas tržby) = varování k hodinám (žlutě), ne úspěch; `Odmitnuto(6)` (struktura EIČ) s odkazem na Údaje a Certifikát.
- **Stav po U10 (16. 12. 2026, review oponent + kontrolor-eet + bezpecak):**
  - Prostředí se v UI bere z otevřené DB (`RelacePokladny.prostredi`), ne z typu sestavení; v PRODUKCI prodej zakázán i **před prvním přepočtem fronty** (fail-closed, `prepocteno = false` → `PROSTREDI_NEPOVOLENO`). Nepovolená DB (iOS release) = trvalá karta „Ostrý provoz zatím není dostupný“.
  - **QR v PRODUKCI bylo po REQ-U10-2 vypnuté** (stráž `zrusQr` je v `core` od #98; UI ji zobrazuje jako `ZAPLACENO_PRED_RESTARTEM`); **zapnuto 19. 12. 2026** (`QR_V_PRODUKCI = true`, konstanta zůstává jako vypínač), podmínky z kap. 1.1 jsou splněné.
  - **`core` #98 (hotovo):** REQ-U10-1 (`ProstrediNepovoleno`: B-2 odmítá tržbu i rezervaci, `zaevidujPropadlouQr` vrací totéž, `odmitniPropadlouQr` projde), REQ-U10-2 (`ZaplacenoPredRestartem`), REQ-U10-3 (`zkusZapsatZnacku()`), REQ-U10-4 (`TestovaciTovarny.volbaZ`). UI: `ChybaProdeje.PROSTREDI_NEPOVOLENO` / `ZAPLACENO_PRED_RESTARTEM`, `HlaskaZaplaceno` (Zrušit se skryje, Zaplaceno zůstává), karta Nedokončená QR ukáže text chyby, karta `KartaProdeje.ZNACKA` s „Zkusit zapsat značku“ (`TrezorNedostupny` zůstává `TREZOR`).
  - Krok „Potvrďte dnešní datum“ na konci onboardingu **vypuštěn** (řídicí session 16. 12., Q1 A): hodiny při prvním prodeji hlídá karta času z U2b (opsání data).
  - `Zmeneno(false)` / `ZnackaNezapsana`: onboarding má tlačítko „Zkusit zapsat značku“ (`true` → pokračovat, resp. znovu Založit; `false` → hláška, zápis se zopakuje i při dalším otevření); totéž na kartě Prodeje.
  - **Zbývá v `core`:** REQ-U10-5 `RezervaceQr` nese příznak zapsaného stisku (K1 se po vlastním „Zaplaceno“ na QR obrazovce nemá ptát znovu). REQ-U10-1 až 4 jsou hotové (#98).
  - **Odloženo:** K1 u kombinované platby (titulek `castkaQr`, `odmitniPropadlouQrProdejHotove`, REQ 22) – až s kombinovanou platbou; varování při návratu `id_pokl` originálu v Nastavení po klonu (`25` kap. 17); `NOVA_DB` s prázdnou evidencí navrhne nové Z místo stávajícího (`25` kap. 6.1). **22. 12. 2026:** K1 u kombinované platby vyřešeno ve větvi `feat/kombinovana-platba` (`50` kap. 4.4).
  - **Nález (nízký, stávající, certifikát / U6):** pole hesla `.p12` (`BasicSecureTextField`) je na displeji maskované, ale v accessibility stromu (uiautomator dump) je heslo čitelné → služba přístupnosti ho přečte. U produkčního certifikátu řešit (sémantika hesla / `password()`), ověřit na zařízení.
  - **Ruční test U10b proti PG FS čeká na opravu importu `.p12` na Androidu 12** (`UlozeniSelhalo(typKlice)`, samostatná oprava v `eet`).

### 2.6 Prodej s QR (U8) – krátce

Dvě velká tlačítka **Hotově** a **QR** (+ „Část hotově“). QR tlačítko jen při platném `prodejce.iban`, hotových U2/U7/C3 a mimo PRODUKCI před U10a.

### 2.7 Automat operací s tržbou (DŮL 5)

Dnes jediný `StavProdeje` (`Volny/Probiha/Hotovo/Selhal/Nejasny`) při `Hotovo` vyprázdní košík a naviguje na Potvrzení (`ProdejViewModel`) a `zahaj()` při `Hotovo/Nejasny` operaci tiše zahodí. Návrh:

- Stav nese **typ a původ**: `StavOperace(idOperace, typ: PRODEJ_HOTOVE | QR_REZERVACE | QR_ZAPLACENO | QR_ZRUSENO | QR_ZRUSENO_PRODEJ_HOTOVE | STORNO | PROPADLA_QR, stav: Probiha | Hotovo | Selhal | Nejasny)`. Jeden automat a jeden `Mutex` (invariant „jedna operace naráz“ zůstává).
- **`Hotovo` je konečný stav a neblokuje**: výsledek se drží podle `idOperace` pro svého odběratele (nepřevzatý `Hotovo` nová operace nepřepíše ani nezahodí). `zahaj(typ)` vrací `Zahajeno(id)` nebo **`Obsazeno(aktualni)`** jen pro `Probiha` a `Nejasny` – UI ukáže „Dokončete předchozí operaci“ (Ověřit znovu); nic se nezahazuje potichu.
- Odběr podle původu: košík vyprázdní a naviguje jen `PRODEJ_HOTOVE`/`QR_ZAPLACENO` z Prodeje; Storno VM reaguje jen na `idOperace` svého storna a naviguje na Potvrzení stornované tržby; `Hotovo` se **potvrdí** (`prevzato(id)`) až po navigaci, `novy()` smí jen vlastník.
- Invariant „přes `vykonej` s jedním `Mutex`“ platí pro **všechny** operace s `ProdejService`: `prodejHotove`, `rezervujQr`, `zaplacenoQr`, `zrusQr`, `odmitniPropadlouQr`, `zaevidujPropadlouQr`, `storno`, `zrusQrProdejHotove`.
- **Testy:** dvě různé operace souběžně (druhá dostane `Obsazeno`, ne zahození); storno při `Hotovo` prodeje se neztratí; Storno VM nevyprázdní košík; QR `Hotovo` nenaviguje Storno obrazovku; `Nejasny` jednoho typu nepustí jiný typ; **storno `Hotovo` nepřevzaté → prodej projde** a výsledek storna zůstane pro Storno VM.

---

## 3. PIN a potvrzení akcí

### 3.1 Rozhraní (`shared`, balíček `bezpecnost`)

```kotlin
enum class CitlivaAkce { STORNO, UDAJE_PRODEJCE, UCET_QR, EXPORT, ZALOHA, OBNOVA_ZALOHY, ROCNI_MAZANI, NASTAVENI_PROVOZU,
    POTVRZENI_CASU, OVERIT_DATUM, ZVOL_Z, POTVRDIT_PUVODNI_TELEFON, CERTIFIKAT_ZMENA, OPRAVA_TREZORU,
    VYVOJARSKY_REZIM, ZARADIT_VSE, ZAPNUTI_PINU, ZMENA_PINU, VYPNUTI_PINU }
class PotvrzeniAkce(val akce: CitlivaAkce, val prikaz: PrikazAkce)      // zmrazený příkaz: jedno ověření = jedna konkrétní akce
sealed interface PrikazAkce { Storno(trzbaId, castka, zpusob); UlozProdejce(udaje); PotvrdCas(token); ZvolZ(…); /* … */ }
sealed interface VysledekOvereni { Povoleno; Zamitnuto; Zruseno; ZamcenoDo(monoMs); PinPoskozen; ChybaTrezoru }
interface OvereniObsluhy {
    val pinZapnut: StateFlow<Boolean>
    suspend fun over(akce: PotvrzeniAkce, pin: CharArray): VysledekOvereni   // pole se po použití vynuluje
    suspend fun zapni(pin: CharArray): VysledekZapnuti                        // vyžaduje zámek zařízení
    // zmen / vypni / obnovZamkem analogicky
}
```

**Pravidla:** (a) **žádné okno odemčení** – každá citlivá akce se ověřuje zvlášť; (b) PIN nikdy v `SavedStateHandle`, ve stavu VM ani v logu (jen `akce` a výsledek; test); (c) vlastní číselník (ne systémová klávesnice), 4–6 číslic, **triviální PIN (0000, 1234, opakované, posloupnosti) se nepřijme**; (d) PIN dialog je Compose `Dialog` s `DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)`.

**Místa volání** (jen akce z obrazovky, nikdy vedlejší efekt VM): storno (U4), údaje prodejce a účet QR (U7), `potvrdCasTelefonu` a `OVERIT_DATUM` (karta času), `zvolZ`/`potvrdPuvodniTelefon` (U10a), mezní doba a `upravPokladnu` (U6), certifikát (import, výměna, smazání), `ZARADIT_VSE`, export, záloha, obnova zálohy a roční mazání (až PR C/D), oprava trezoru, vývojářský režim PG v release, správa PINu. **Prodej a Zaplaceno PIN nevyžadují.**

**Zmrazený příkaz:** `PotvrzeniAkce` nese typovaný `PrikazAkce` (ne text); `potvrzeno` provede přesně tento zmrazený příkaz a **nečte stav VM**, i u dialogu bez PINu. Test: po zobrazení dialogu změnit pole (částka, údaje prodejce); po potvrzení se provede původní hodnota.

**Vzor v UI:** VM drží `cekaNaPotvrzeni: PotvrzeniAkce?`; `PotvrzeniAkceHost` podle `pinZapnut` ukáže PIN nebo potvrzovací dialog a po `Povoleno` zavolá `potvrzeno(akce)`, která se provede v aplikačním scope přes `vykonej` (zrušení dialogu po `Povoleno` operaci nezdvojí).

### 3.2 Bez PINu a rozpor `35`

Bez PINu potvrzovací dialog s větou specifickou pro akci, výchozí fokus „Zrušit“, potvrzení jiným tlačítkem v jiné poloze; storno dialog má větu „Nelze vzít zpět“. **[Q 3] B (autor):** bez PINu **vždy jen potvrzovací dialog**, systémový zámek zařízení se nepoužije ani u účtu QR, obnovy zálohy a ročního mazání (dopad: `35` Z-4 upravit, kap. 10.2).

### 3.3 Uložení, pokusy a zapomenutý PIN (návrh pro `bezpecak`, [Q 2])

- **Android:** HMAC-SHA256 klíč v AndroidKeyStore; ověřovač = `HMAC_K(PBKDF2(pin, sůl 16 B))`, iterace změřit na Motorole na ~250 ms; soubor `noBackupFilesDir/trezor/pin.v1` zapisovat vzorem `SouborTrezoru`, porovnání v konstantním čase. **`EncryptedFile` se nepoužije** (zastaralé). **iOS:** Keychain `AfterFirstUnlockThisDeviceOnly`, nesynchronizovat; **do té doby na iOS PIN nenabízet** (fáze „iOS release“).
- **Stav:** „PIN zapnut“ = existence aliasu v Keystore; alias bez souboru = „PIN poškozen“ → jen obnova zámkem, nikdy tiše vypnuto; přechodná chyba Keystore → „Zkusit znovu“, nikdy `Povoleno`; obnova zálohy na témže telefonu PIN nevypíná.
- **Pokusy:** počítadlo se zvýší a zapíše **před** ověřením; zámek v monotónním čase, po restartu zařízení začíná celý znovu; 5 chyb zdarma, pak pauzy 30 s → 1 → 5 → 15 min; po 5. chybě vždy 1 pokus na pauzu. Žádné mazání dat.
- **Zapomenutý PIN:** PIN lze **zapnout jen se zámkem zařízení** (`isDeviceSecure` / `canEvaluatePolicy`); obnova = ověření zámkem (Android systémový `BiometricPrompt`, API 30+, `DEVICE_CREDENTIAL`, ne `androidx.biometric`; potřebuje `USE_BIOMETRIC` → **rozšířit allowlist M8 v `kontrola-manifestu`**; iOS `NSFaceIDUsageDescription`). Zmizí-li zámek zařízení, PIN se **vypne se zpožděním 72 h** (trvalý banner, lze zrušit správným PINem, audit). Audit obnovy PINu = změna schématu (koder opus, součást C1). Žádná cesta nemaže data.
- **Hranice:** PIN chrání před náhodným ťuknutím a půjčeným odemčeným telefonem; root nebo kopie souborů ho obejde. Věta v Nastavení a `PRIVACY.md`.

---

## 4. Storno a odmítnuté tržby

### 4.1 Stavy EET a nabídka

| `StavEetTrzby` | Detail | Akce |
|---|---|---|
| `Potvrzena(pok, …)` | „Potvrzeno FS (POK …)“, varování FS | Storno, Účtenka |
| `Ceka(…, lhuta)` | „Čeká ve frontě“, barva jen nad `OK` | Storno (jde jako nová tržba), Účtenka |
| `Odmitnuta(kod, duvod, lhuta)` | „NENÍ zaevidovaná. Storno ji nenapraví.“ + kód | primárně Zařadit znovu; Storno sekundárně s varováním ([Q 5]); Pošlete log podpoře |

### 4.2 Storno tok (U4)

1. Detail → **Storno** (jen `typ=PRODEJ`; u storna `StornoNelze(NENI_PRODEJ)`). `zbytekKStornu=0` → „Plně vráceno“.
2. Částka (výchozí zbytek), **způsob vrácení** `HOTOVE | PREVOD` (výchozí podle původní platby). **Kombinovaná platba = dvě storna** (hotová a QR část zvlášť) – UI to vysvětlí a vede druhým krokem. Text u `PREVOD`: „**Potvrďte až po odeslání převodu**“ (`dat_trzby` storna = okamžik vrácení peněz, `17` kap. 7).
3. **Haléře (D3):** storno **bez položek** s `Doplnek.Zaokrouhleni` core odmítne (`ValidaceProdeje`); storno HOTOVE tržby zaplacené QR 24,50 by se zaokrouhlilo na 25,00 a skončilo `PREVYSUJE_ZBYTEK`. Proto u storna bez položek zadá UI **skutečně vrácenou částku v celých Kč bez doplňku**, haléřový zbytek jen `PREVOD`; „haléře nepovoleny“ platí jen pro `HOTOVE`. Totéž u U9 „prodej částkou“: bez položek není doplněk, `celkem` v celých Kč.
4. Potvrzení (kap. 3): dialog/PIN; do logu jen id a výsledek. `ProdejRelace.vykonej { storno(puvodni, castka, zpusob) }`; `Ok` → Potvrzení (nadpis „Storno“).
5. Výsledky: `StornoNelze(PUVODNI_NEEXISTUJE | NENI_PRODEJ | PREVYSUJE_ZBYTEK)`; `NeplatnyVstup(CastkaMimoRozsah | Doplnek | SoucetPolozek)`; `NeplatnaData` („Zkontrolujte údaje pokladny“); `NeverohodnyCas`, `ZarizeniNeovereno`, `RestartRady`, `RadaVycerpana`, `Nenakonfigurovano`, `JenOvereni` jako u prodeje; `DbNedostupna`/`Chyba` → `posledniTrzba()` (po REQ 6 porovnat `typ`, `celkem`) → `Nejasny`/`Ok`.
6. **`PuvodniOdmitnuta`** na Potvrzení: „Původní tržba nebyla zaevidovaná. Zařaďte ji do fronty.“ s odkazem do Detailu.
7. **Vratka bez vazby** (`JINE_ZARIZENI`, `PRODEJ_NEDOSTUPNY`; `17` kap. 7, O10): zákazník vrací zboží z jiné kopie/zařízení → [REQ 23], tlačítko „Vratka bez dokladu“ v Historii, jen měkký limit; [Q 8]. **Rozhodnutí autora (16. 12. 2026):** bez tvrdého limitu; nad nastavitelnou částkou (výchozí **1 000 Kč**) dialog „Opravdu vrátit X Kč bez dokladu?“, limit jen pro dialog v UI, hodnota v `nastaveni`. Není součástí U4 – přijde s C3-REQ23.
8. **Stav po U4 (16. 12. 2026, odchylky schválené řídicí session):**
   - storno **jen částkou** (bez položek a bez doplňku); haléřový zbytek jen `PREVOD`, `HOTOVE` jen celé Kč;
   - kombinovaná platba: druhé storno se spouští znovu z Detailu (výchozí způsob a částka se přepočtou ze zbývajících částí), z Potvrzení přímé tlačítko není; **UI hlídá i zbytek zvolené části** (rozhodnutí podle doporučení oponenta, 16. 12. 2026): `HOTOVE` ≤ zbývající hotová část, `PREVOD` ≤ zbývající QR část (`ChybaZadani.PREVYSUJE_CAST`), vedle celkového zbytku; `core` hlídá jen celkový zbytek;
   - Storno obrazovka převezme operaci `STORNO`, kterou nespustila (`Probiha`/`Nejasny`: „Ověřit znovu“ funguje; cizí `Hotovo`: karta „Storno uloženo – Otevřít potvrzení“); během ukládání je Zpět a Zrušit zakázáno;
   - automat operací (kap. 2.7) beze změny: storno blokuje jen běžící, nejasná nebo nepřevzatá operace (`Obsazeno`); otevřená QR rezervace storno neblokuje (není to běžící operace);
   - obrazovka Storna nemá vlastní „Zařadit znovu“ (wireframe 6.4) – je v Detailu a ve varovném dialogu u odmítnuté tržby;
   - po `NeverohodnyCas` karta času z U2b; storno se po potvrzení času samo nezopakuje, obsluha ho potvrdí znovu.
9. **Další krok po U3+U4 (odloženo z review 16. 12. 2026, drobné):**
   - nepřevzaté `Hotovo` z Potvrzení v zásobníku (Potvrzení → Stav EET → Detail → storno) blokuje storno `Obsazeno` – Potvrzení má výsledek převzít při odchodu, nebo Storno vysvětlit, co dokončit;
   - `ProdejRelace.zahaj` povolí start z cizího `Selhal` (storno přepíše chybovou kartu prodeje; košík zůstane);
   - proces zabitý během storna: po obnovení obrazovky příznak „storno odesláno“ v `SavedStateHandle` a dohledání přes `posledniTrzba()`;
   - dohledané storno (po `Chyba`) nemá varování `PuvodniOdmitnuta` ani odkaz na původní tržbu (`HotovaTrzba` nenese vazbu; zpřísnění dohledání i u vratky bez vazby až s vazbou v `HotovaTrzba` – požadavek na core);
   - karta opakované chyby 8 (`Ceka.opakovana8`) v Detailu (dnes jen souhrnný pruh v Prodeji) – řeší `49`;
   - sjednotit text odmítnutí bez kódu („FS odpověď bez kódu“ v Detailu vs. „FS zprávu odmítla (SOAP Fault)“ na Potvrzení);
   - odkaz z karty blokace `EIC` v Historii rovnou na Údaje pokladny;
   - Historie s více než 200 načtenými řádky: tichá obnova po `zmeny` zkrátí seznam na 200 (data se neztrácí, posuv skočí) – ponechat konec seznamu za novým kurzorem, nebo obnovovat po stránkách;
   - storno `Nejasny` ověřené z Prodeje („Ověřit znovu“) s výsledkem `Selhal(STORNO)`: karta zmizí bez hlášky, že se storno neuložilo (stávající chování) – v Prodeji krátká karta „Storno se neuložilo“; **platí obdobně pro vratku** (`Nejasny` → `Selhal` z Prodeje bez hlášky).
10. **Stav po C3-REQ23 (vratka bez dokladu, 17. 12. 2026):**
    - **Odchylka: limit nastavitelný v Nastavení** (klíč `vratka.limit_bez_dokladu` v `nastaveni`, rozhodnutí autora 17. 12. 2026, výjimka core v PR vratky): výchozí **1 000 Kč**, celé Kč 1 – 1 000 000, bez PINu; `NastaveniProdeje.limitVratkyBezDokladu` je tok nad `core.nastaveni`, při chybě čtení platí výchozí (R10); výchozí hodnota (1 000 Kč) platí i při chybě čtení, není to minimum.
    - `PRODEJ_V_POKLADNE` s `prodej != null` otevře Detail té tržby („Otevřít prodej“), jinak vede do Historie;
    - vratka jen částkou (bez položek a doplňku), HOTOVE celé Kč, haléře jen PREVOD; přepnutí na HOTOVE částku nepřepisuje, ukáže chybu;
    - Potvrzení odvozuje nadpis „Vratka bez dokladu“ a důvod z tržby (`historie.detail`: `bezVazby`, `duvodBezVazby`), ne z trasy; kdyby detail nešel načíst, zůstane nadpis „Storno“ bez věty o důvodu;
    - zadání je zamčené (zmrazený příkaz) při otevřeném dialogu i po celou dobu `Probiha`/`Nejasny`; důvod pro událost se bere ze zmrazeného příkazu;
    - výsledek (karta, pruh) se staví nad formulář a formulář se k němu odroluje (výsledek pod polem čísla zůstal mimo obrazovku); nezměněná hodnota pole výsledek nesmaže;
    - `CISLO_TETO_POKLADNY`: text bez tvrzení „není to prodej“, dvě akce „Otevřít Historii“ a „Vratka bez čísla“; výsledky storna s vazbou (`PREVYSUJE_ZBYTEK`, `PUVODNI_NEEXISTUJE`, `NENI_PRODEJ`) jsou u vratky chyba programu a nenabízí se z nich vratka bez čísla.

### 4.3 Zařazení odmítnutých zpět (REQ 7, podmínka ostrého provozu)

- **Jedna tržba:** `fronta.znovuZaradit(id)` už sám zařadí a spustí `RUCNE` zpracování; **bez** `RucniOdeslani` a cooldownu v UI. `Ok` → „Čeká ve frontě“ (stav živě ze `stavTrzby`); `NeniCo` → obnovit; `Zavreno`, `Chyba`.
- **Hromadně** ([REQ 19]): dialog s počtem a textem: „Odešlou se stejná data. **Pokud FS opakovaně odmítne (kód 2, 3, 7), odesílání se zablokuje (`SYSTEMOVA`) i pro ostatní tržby**, dokud blokaci neuvolníte nebo neaktualizujete aplikaci.“ **U kódu 6 se odesílání zablokuje (EIČ), dokud neopravíte EIČ nebo blokaci neuvolníte** (`Blokace.EIC`; kontrolor-eet, review U3). Postup uvolnění: Stav EET → karta blokace → `uvolnitBlokaci(SYSTEMOVA)`; karta blokace je i v Historii a platí stejně pro `SYSTEMOVA` i `EIC`. Dialog jednotlivého „Zařadit znovu“ varuje stejně: „Opakované odmítnutí může zablokovat odesílání i ostatních tržeb (blokaci uvolníte ve Stavu EET).“ Zpráva po zařazení při aktivní blokaci dodá „Odesílání je zablokované – viz Stav EET.“ Test: `znovuZaraditVse` + opakovaný kód → blokace viditelná a uvolnitelná; `kontrolor-eet` v C2.
- Kódy 3 a 6: stejná data neprojdou (D1). Náprava s opravenými daty je [Q 7]; v 4c-2 ne.
- Opakovaná chyba 8 (`Ceka.opakovana8`): karta „FS tržbu opakovaně nezpracovala“ s postupem pro obsluhu (`49` kap. 3).

---

## 5. QR tok (U8)

### 5.1 Předpoklady

`QrPlatba.overPredRezervaci(ibanText, castkaQr)`: `UcetNenastaven` → „Nastavte účet“, `UcetNeplatny` → „Opravte účet“. Pořadí: ověřit → `rezervujQr` → `QrPlatba.sestav`; selže-li `sestav`, `zrusQr`.

### 5.2 Stavy rezervace

```
(žádná) ─ rezervujQr ─► OTEVRENA ─ zaplacenoQr ─► tržba
                          │ ─ zrusQr / zrusQrProdejHotove ─► propadlé číslo
                          └ restart procesu ─► NedokoncenaQr (dokončit / zrušit)
OTEVRENA + RestartRady ─► PropadlaQrPoRestartu ─► zaevidujPropadlouQr | odmitniPropadlouQr
```

### 5.3 Obrazovka QR

QR černé na bílém, tichá zóna 4 moduly, maximální velikost; pod ním z téže `Iban`/`RezervaceQr` částka, VS, **plný účet**; v PG pruh „neplaťte“; displej svítí (Android `FLAG_KEEP_SCREEN_ON`, iOS `isIdleTimerDisabled`) a jas max. [D]; na QR obrazovce **7 dní po změně účtu** pruh „Účet změněn <datum>“ ([REQ 20]). **Zpět** nezahodí rezervaci, ale ukáže dialog „Zaplaceno / Zrušit / Zůstat“ (KRIT 2). **Zaplaceno** (64 dp) vyžaduje potvrzení „Zákazník zaplatil X Kč?“ [D] a **musí se stisknout bezodkladně** po přijetí platby (R17).

| Výsledek `zaplacenoQr` | UI |
|---|---|
| `Ok` | Potvrzení; `DokoncenoPozde(pridelen)` → „Doklad dokončen po více než hodině“ |
| `NeverohodnyCas` | „**Pozdní evidence, opravte hodiny ihned.**“ rezervace zůstává |
| `NesouladCastky` / `RezervaceNeplatna` | věta, návrat; `UzVyrizeno(jako)` → odkaz na Potvrzení |
| `RestartRady` | blokující karta: „Platba potvrzena – nejdřív zvolte Z a zaevidujte“ (**Zrušit skryto**, D2: `zrusQr` neodmítne rezervaci se zapsaným stiskem Zaplaceno); po U10a dialog klonu K1 |
| `ZarizeniNeovereno`, `JenOvereni`, `NeplatnaData` | jako u prodeje; rezervace zůstává |
| `DbNedostupna`, `Chyba` | `otevrenaRezervace()` + `posledniTrzba()` (kap. 5.5) |

**Zrušit – kombinovaná platba (`castHotove>0`)** a obdobně `castkaQr<celkem` u karet po restartu: dialog **„Hotovost X Kč už mohla být převzata“** → **[Prodat hotově za X]** = `zrusQrProdejHotove(poradCis)` ([REQ 22]: atomicky, kontrola před prodejem, pak v jedné transakci propadnutí čísla i tržba hotově; selhání = nic se nezměnilo, rezervace zůstává) | **[Vrátit hotovost]** (`zrusQr`, obsluha potvrdí „Vráceno“) | Zpět. **Alternativa kontrolora** (nedoporučeno, jen pokud se REQ 22 nezavede): pořadí `prodejHotove` → `zrusQr`, protože chybějící evidence je horší než dvojí; selže-li `zrusQr`, karta zakáže „Dokončit“ a ukáže „Zrušte QR ručně“. **Stav 19. 12. 2026:** `zrusQrProdejHotove` (REQ 22) v kódu není; je podmínkou **kombinované** platby (`castHotove>0`), QR na celou částku ho nepotřebuje a je zapnuté. **Stav 22. 12. 2026:** implementováno ve větvi `feat/kombinovana-platba` (bez PR); skutečné dialogy a jejich volby popisuje `50` kap. 4.

### 5.4 Restart a karty (odvozené z `otevrenaRezervace()`)

- **Karta „Nedokončená QR“ se odvozuje z `otevrenaRezervace()`** (a stavu `ProdejRelace`), ne jen z `NedokoncenaQr`, který hlásí jen minulý běh (KRIT 2). Obsah: č. X, částka, **čas `pridelen`**; `castkaQr`/`celkem` mohou být `null` → text „Částka nezjištěna“. **Dokončit** (QR obrazovka nad rezervací; `castHotove = celkem − castkaQr`) | **Zrušit** (dialog výše). Dokud karta existuje, nový QR neprobíhá (`RezervaceExistuje`).
- **Nejasný `rezervujQr`** (`DbNedostupna`/`Chyba`/zrušení): neznámo, zda vznikla → po něm `otevrenaRezervace()`; existuje-li, rovnou karta + QR obrazovka; čtení selhalo → `Nejasny` (Ověřit znovu). Test „rezervace vznikla, QR se nezobrazilo“.
- **`PropadlaQrPoRestartu`:** „Platba QR č. X (Y Kč) – zkontrolujte banku.“ **Povinné varování před `zaevidujPropadlouQr`** (KDoc `ProdejService`): čas `pridelen` + „**Pokud jste platbu zaevidovali v jiné kopii nebo na jiném zařízení, nepokračujte.**“ → **Platba přišla** → `zaevidujPropadlouQr`; **Nepřišla** → `odmitniPropadlouQr` (při `castkaQr<celkem` s nabídkou prodat hotovost: `odmitniPropadlouQr` + prodej hotově atomicky, [REQ 22]).

### 5.5 Nejasný výsledek `zaplacenoQr`

`otevrenaRezervace()` stále otevřená → `Selhal` (zopakovat); `posledniTrzba()` nová s číslem rezervace → `Hotovo`; čtení selhalo → `Nejasny`.

---

## 6. Textové wireframy

### 6.1 Nastavení

```
←  Nastavení
PRODEJ     Pomůcka „přijato → vrátit“ [ ○ ] · Výchozí popis: Zboží › · Předvolby ›
QR PLATBA  Účet pro QR  CZ65 … 5399 › · Okamžitá platba (PT:IP) [ ● ]
ÚČTENKA    Údaje prodejce › · EIČ na účtence [ ○ ]  (u FO může být rodné číslo)
ZABEZPEČENÍ PIN vypnut › · Mezní doba odezvy 6 s ›
Diagnostika (jen testovací build) ›
```

### 6.2 QR

```
▓ TESTOVACÍ PROSTŘEDÍ – NEPLAŤTE ▓   (PG)   ·   Účet změněn 12. 12. (7 dní)
        ┌──── QR (max. šířka) ────┐
        250,00 Kč · VS 2610000123 · 19-2000145399/0800
        QR 150 Kč · hotově 100 Kč
[        Zaplaceno        ] 64 dp      [ Zrušit ]      (Zpět → Zaplaceno / Zrušit / Zůstat)
```

### 6.3 Historie a Detail

```
Historie [Vše][Čeká][Odmítnuto][Storna]      Detail č. 2610000123
14:32 2610000123  250 Kč ✓ POK               15. 12. 2026 14:32 · hotově 100 + QR 150
14:10 2610000122  -80 Kč ✓ storno (vl. stav)  ✓ Potvrzeno FS (POK …)  Zbývá vrátit 250 Kč
13:40 2610000120   50 Kč ✕ odmítnuto          [ Účtenka ] [ Storno ]   (odmítnutá: [ Zařadit znovu ])
[ Zařadit všechny znovu (1) ]
```

### 6.4 Storno

```
Storno dokladu č. 2610000123          Nelze vzít zpět
Vrátit [ 250 ] Kč (celé)   Peníze:(●) z pokladny ( ) převodem — „Potvrďte až po odeslání převodu“
Kombinovaná platba = dvě storna (hotově 100 + QR 150)
[ Zrušit ] [ Vrátit 250 Kč ]     (PIN: ● ● ○ ○ + blok číslic)
Odmítnutá tržba: „NENÍ zaevidovaná. Storno ji nenapraví.“ [ Zařadit znovu ] [ Přesto vrátit ]
```

### 6.5 Účtenka

```
KOPIE · Jan Novák · IČO … · Neplátce DPH · adresa
Doklad č. 2610000123   15. 12. 2026 14:32
Zboží 250,00 · CELKEM 250,00 · Zaplaceno hotově 100 · QR 150
EET POK  xxxxxxxx-xxxx-…(zalomeno za „-“)  ·  EJ 1 · pokladna MOBIL-AB2C
[ Sdílet PDF ] [ Zavřít ]
```

### 6.6 Produkční onboarding

```
Krok 1/5 Odpovědnost: potvrzení → teprve pak se založí DB (otevri(ZALOZIT)); odložená DB → karta „Předchozí evidence byla odložena…“
Krok 2/5 Certifikát: povinný (bez „Přeskočit“), Shoda(PRODUKCE)
Krok 3/5 Údaje pokladny (EIČ z certifikátu) → Zařízení: Používali jste aplikaci dříve? ( ) Ne ( ) Ano  ← bez výchozí odpovědi
   Ano → dříve použitá Z / poslední číslo (RucniVylouceni) · „Ruční vyloučení Z platí 2 roky“
   Navržené Z: 4 [Změnit] · neúplná volba nebo Ano bez údajů → Z se nenavrhne, [✓] ruční potvrzení · id_pokl po klonu nové
Krok 4/5 Prodejce a účet: jméno · adresa · IČO · IBAN/číslo účtu (lze přeskočit)
Krok 5/5 Ověření: test ověřovacím módem ●/✓/✕ [Zkusit znovu] · „Odesílání zatím zavřené (B-2)“ (PRODUKCE před fází 5)
   [ Dokončit ] → Prodej; prodej zůstane zakázán do ostrého provozu (krok „Potvrďte dnešní datum“ vypuštěn, kap. 2.5)
```

---

## 7. Testy

VM v `commonTest` s fake `Jadro` ([REQ 13]); preview světlý/tmavý, velké písmo; texty v resources.

| PR | Testy |
|---|---|
| U1 | chip `POCATECNI`/klid; layout předvoleb; `SpousteciNastaveni` fake |
| U2 | pokusy zapsané před ověřením, zámek po restartu, `PinPoskozen`, `ChybaTrezoru` ≠ `Povoleno`; **jedno ověření = jedna akce** (snímek, žádné okno odemčení); PIN není v `SavedStateHandle`/logu/`toString`; triviální PIN odmítnut; `CharArray` vynulováno |
| U3 | seznam, filtry, stránkování, prázdný/chyba; `znovuZaradit` větve; **hromadně → blokace `SYSTEMOVA` a uvolnění** |
| U4 | `StornoNelze` všechny; `NeplatnaData`; dvojitý stisk; po `Chyba` `posledniTrzba()`; haléřová hranice (QR 24,50 → storno HOTOVE odmítnuto, vede na PREVOD); kombinovaná = dvě storna; **automat operací** (kap. 2.7) |
| U5 | `potrebaPopisu`, `NeplatnyPopis`, `ProdejceNenastaven`, nouzové vydání, sdílení fake |
| U6/U7 | allowlist klíčů, chyba čtení → výchozí hodnoty; `Iban.parsuj` věty; audit `ZMENA_PRODEJCE` s kódem banky + 4 číslice (starý i nový); **změna účtu odmítnuta při otevřené rezervaci**; `toString` `UdajeProdejce` a stavů VM maskuje IBAN/adresu (test) |
| U8 | všechny výsledky tab. 5.3; Zpět → dialog; **rezervace vznikla, QR se nezobrazilo**; nejasný `rezervujQr`; karta z `otevrenaRezervace()` v témž běhu; `zrusQrProdejHotove` **každá chybová větev** (`NeverohodnyCas`, `ZarizeniNeovereno`, `RestartRady`, `JenOvereni`, `RadaVycerpana`, `DbNedostupna`) = nic se nezměnilo a **pád mezi kroky** (core, C3); `RestartRady` skryje Zrušit; varování před `zaevidujPropadlouQr` |
| U9 | `celkem` = Σ položek + doplněk; bez položek jen celé Kč |
| U10 | **VM s fake**: `volnaZ` prázdná, `neuplnost`, 4 důvody klonu, `ZmenaZVysledek` všechny, K1 (Ano i Nevím → `zaplacenoQr` před `zvolZ` a pak karta; `NeverohodnyCas` → `zvolZ` se nevolá; čisté „Ne“ bez karty jen u `castkaQr = celkem`; kombinovaná → vždy karta s `odmitniPropadlouQrProdejHotove`); test ověřovacím módem 3 výsledky a B-2 zavřeno; **integrační JVM testy `core` nad produkční DB** (volba Z, klon, `RESTART_RADY`) |

**Ruční (Motorola, PG, po každém PR):** U2 špatný PIN 6×, restart (zámek trvá), obnova zámkem, zmizelý zámek (banner 72 h); U3/U4 tři tržby, částečné storno; U8 QR ve dvou bankovních aplikacích (`PT:IP`), kombinovaná, Zrušit všemi cestami, zabít aplikaci na QR obrazovce; U5 PDF do Gmailu; tmavý režim, 130 % písmo.

---

## 8. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | PIN působí jako ochrana dat | věta v UI a `PRIVACY.md`; [Q 2], [Q 3] |
| R2 | Zapomenutý PIN / zmizelý zámek | zpožděné vypnutí 72 h, nikdy mazání |
| R3 | Storno „opraví“ odmítnutou tržbu | banner, sekundární storno, `PuvodniOdmitnuta`, [Q 5] |
| R4 | Dvojí tržba z QR/storna | jeden automat a `Mutex`, `posledniTrzba()` s `celkem`+`typ` |
| R5 | Neevidovaná platba po restartu řady | K1 dialog, karta propadlé, varování před `zaevidujPropadlouQr` |
| R6 | Podvržení účtu QR | PIN/zámek, audit, 7denní pruh, potvrzení `UcetPoZmene` až po restartu a za 24 h, změna odmítnuta při otevřené rezervaci |
| R7 | Banka nepřijme `PT:IP` | ruční test, přepínač |
| R8 | Více ťuknutí v prodeji | Hotově 1–2 ťuky, ostatní mimo hlavní tok |
| R9 | Onboarding ukáže „ostrý“ před B-2 | „Odesílání zatím zavřené“, prodej zakázán |
| R10 | Nastavení nečitelné (`JEN_OVERENI`, poškozená DB) | přepínače neaktivní, bezpečné výchozí hodnoty |
| R11 | Rozsah protáhne fázi 4 | U9, U10 lze za pilot (autor) |
| R12 | Jas/`KEEP_SCREEN_ON` vybíjí baterii | jen na QR obrazovce |
| R13 | **U10 nelze ručně ověřit** (debug jen PG) | testy VM + integrační JVM testy `core`; zbylé riziko přijmout nebo ověřit na release buildu až po 7d1 a fázi 5 |
| R14 | `znovuZaraditVse` zablokuje zdravé tržby | text dialogu, uvolnění blokace, test |

---

## 9. Otázky pro autora (doporučená první)

**Rozhodnutí autora (16. 12. 2026):**
- **Q1 A** – 11 UI PR + 5 PR `core` (kap. 1.1).
- **Q2 A** – PIN jen se zámkem zařízení; zmizí-li zámek, vypnutí po 72 h; data se nikdy nemažou.
- **Q3 B** – bez PINu u citlivých akcí **vždy jen potvrzovací dialog**; systémový zámek se nepoužije ani u účtu QR, obnovy zálohy a ročního mazání (kap. 3.2; dopad `35` Z-4, kap. 10.2).
- **Q4 A** – audit změny účtu QR: starý i nový účet jako kód banky + poslední 4 číslice.
- **Q5 A** – u odmítnuté tržby primárně Zařadit znovu, storno sekundárně s varováním.
- **Q6 A** – spropitné ne v 4c-2.
- **Q7 A** – v 4c-2 jen odeslání stejných dat; způsob nápravy (`26` D1) rozhodne autor zvlášť před ostrým provozem.
- **Q8 A** – vratka bez vazby je podmínkou ostrého provozu ([REQ 23] v C3, tlačítko v U4).
- **Drobnosti [D]** platí podle doporučení.

Původní znění otázek:

**[Q 1] Rozdělení 4c-2.** **A (Recommended):** 11 UI PR + 5 PR `core` (kap. 1.1) · B 5 větších PR · C produkční onboarding dřív.

**[Q 2] Zapomenutý PIN (`bezpecak`).** **A (Recommended):** PIN lze zapnout jen se zámkem zařízení; zmizí-li zámek, PIN se vypne se zpožděním 72 h (banner, zrušitelné správným PINem, audit); obnova zámkem; nikdy mazání dat · B zpožděné vypnutí vždy jako druhá cesta (i se zámkem) · C jen vymazání dat aplikace (ztráta evidence).

**[Q 3] Citlivé akce bez PINu (`bezpecak`).** **A (Recommended):** potvrzovací dialog; u účtu QR, obnovy zálohy a ročního mazání systémový zámek zařízení, je-li nastaven · B všude jen dialog · C zámek u všech citlivých akcí.

**[Q 4] Audit změny účtu QR (`bezpecak`).** **A (Recommended):** starý i nový účet jako kód banky + poslední 4 číslice · B plný IBAN · C jen 4 číslice nového.

**[Q 5] Storno odmítnuté tržby (`kontrolor-eet`).** **A (Recommended):** primárně Zařadit znovu, storno sekundárně s varováním · B storno nenabízet · C stejně jako u ostatních.

**[Q 6] Spropitné.** **A (Recommended):** ne v 4c-2 (jen zaokrouhlení v U9) · B ano v U9.

**[Q 7] Náprava odmítnuté tržby (`26` D1).** **A (Recommended):** v 4c-2 jen stejná data, varianta (a)/(b) před ostrým provozem zvlášť · B rozhodnout teď a zahrnout.

**[Q 8] Vratka bez vazby (`17` kap. 7, O10).** **A (Recommended):** podmínka ostrého provozu, [REQ 23] v C3 a tlačítko v U4 · B po pilotu (do té doby vratka jen mimo pokladnu; dialog musí říct, že je to přípustné **jen bez ostrého provozu** – vrácení hotovosti za evidovanou tržbu bez storna porušuje § 8, `03` kap. 2.3, `17` kap. 7).

**Drobnosti [D] k potvrzení:** Zaplaceno s potvrzením; kurzor v Historii; max. 2 řady předvoleb; EIČ/PT:IP/pomůcka bez PINu; PIN 4–6 číslic; max. jas a `KEEP_SCREEN_ON` na QR; storno bez položek; popis zboží jen z `prodejce`; multiplatform-settings zamítnut (bezpecak).

---

## 10. Dopady a požadavky

### 10.1 [REQ] (přehled a přiřazení k PR)

| # | Komu / PR | Požadavek |
|---|---|---|
| 1 | C0 | `overCas()` (potvrzení času bez prodeje, U2) |
| 2 | C0 | zaokrouhlení hotovosti veřejně (dnes `ValidaceProdeje` `internal`) |
| 3 | C4 | `overSpojeni()`: ověřovací zpráva **nepřidělí číslo, nevytvoří tržbu ani pokus**; v PRODUKCI do fáze 5 se `eet` nevolá vůbec (B-2 platí i pro ověřovací mód), vrací `Zavreno`; úspěch = kód 0 při `overeni=true` a `test` odpovídá prostředí |
| 4 | C1 | záznam potvrzení odpovědnosti (verze textu, čas) |
| 6 | C0 | `celkem` a `typ` v `NovaTrzba`/`posledniTrzba()` |
| 7 | C2 + U3 | seznam odmítnutých a zařazení zpět (jednotlivě hotovo, hromadně REQ 19) – podmínka ostrého provozu |
| 8 | C2 | `transactionId` u `Odmitnuta`/`Ceka` (B-3) |
| 9 | C0 | `NeverohodnyCas` nese hodnoty (čas posledního záznamu, rok), ne jen množinu důvodů |
| 10 | PR 7 | `StavCasu.monoNespolehlive` (v 7d1) |
| 11 | 7d1 | znovu otevřít relaci (`Poskozena`, `ChybaIo`) |
| 12 | C1 | údaje prodávajícího = REQ 16 |
| 13, 14 | C0 | testovací továrny; `StavFronty.prepocteno` |
| **15** | C1 | `PokladnaCore.nastaveni`: `Flow` + **jen typované zápisy z allowlistu klíčů** (`pomucka_vraceni`, `qr.okamzita`, `uctenka.eic`); žádný obecný zápis; interní klíče core se nevystavují; validace i při obnově; popis zboží jen `prodejce.vychozi_popis` |
| **16** | C1 | `PokladnaCore.prodejce`: `nacti`, `uloz(UdajeProdejce, potvrzeniUctu)` s limity `34` kap. 3.2, `Iban.parsuj`, audit `ZMENA_PRODEJCE` (starý i nový účet: kód banky + 4 číslice, [Q 4]); odmítne při otevřené rezervaci; `toString` maskuje |
| **17** | C2 | `historie.seznam(filtr, kurzor)`, `detail(id)` (položky, rozpad, `zbytekKStornu`, vazby, detail pokusů) |
| **18** | PR B | `PokladnaCore.uctenky: UctenkyService` nad `EvidenceUctenekDb` |
| **19** | C2 | `znovuZaraditVse()` (R29) s auditem; text o `SYSTEMOVA` (kap. 4.3) |
| **20** | C1 (+ PR D) | `UpozorneniPriOtevreni.UcetPoZmene(datum)`: potvrdit lze až po restartu a za 24 h; část „po obnově zálohy s jiným IBAN“ patří do PR D |
| **21** | `shared` (U2) | `ProdejPristup`/`Jadro` rozšířit o QR, storno, `potvrdCasTelefonu`, `otevrenaRezervace`, `propadlaCisla`; `HotovaTrzba` + `celkem`, `typ` |
| **22** | C3 | `zrusQrProdejHotove(poradCis)` a `odmitniPropadlouQrProdejHotove`: kontrola před prodejem, pak v jedné transakci propadnutí a tržba hotově; číslo se přidělí jen přes `prideleni` (Z15); po commitu `poVznikuTrzby` (okamžitý první pokus); **stráž v `core` (i pro existující `zrusQr`):** ani jedna funkce nezruší rezervaci se zapsaným stiskem (`zaplacenoPredRestartem`) |
| **23** | C3 | vratka bez vazby (`JINE_ZARIZENI`, `PRODEJ_NEDOSTUPNY`), limit jen měkký, jen pro dialog v UI, hodnota v `nastaveni` |

### 10.2 Dopady na dokumenty

| Soubor | Změna |
|---|---|
| `00` | řádek `36` |
| `33` kap. 12 | odkaz na `36` |
| `12` fáze 4 | rozepsat na C0–C4, U1–U10b; **vratka bez vazby** jako podmínka ostrého provozu ([Q 8]); odškrtávat po merge |
| `34` kap. 14, `35` | U13 → U7/U8; PR B napojí `Predvolby` a `EvidenceUctenekDb` do `PokladnaCore`; **rozpor `06` kap. 7 × `34` U7** (text „čeká na potvrzení“) sjednotit; **`35` Z-4 upravit:** roční mazání bez PINu = jen potvrzovací dialog, bez systémového zámku ([Q 3] B, autor 16. 12. 2026) |
| `28` | REQ 19 |
| `32` kap. 8a | 7d1 vlastní `ModulyProstredi`/`RelacePokladny`, pevné místo v pořadí |
| `kontrola-manifestu` (M8) | allowlist `USE_BIOMETRIC` (U2) |
| `26` D1 | odkaz na [Q 7] |
| `11` | ruční checklist U2–U10 |
| `CLAUDE.md` | beze změny |

---

## 11. Vypořádání review

| Nález | Řešení |
|---|---|
| op KRIT 1, ke K2 – T2b ztráta hotovosti | [REQ 22] atomické `zrusQrProdejHotove`; QR až s ním; i karty po restartu; pořadí kontrolora jako alternativa; testy větví a pádu (5.3, kap. 7) |
| op KRIT 2 – rezervace z téhož běhu | Zpět → dialog; karta z `otevrenaRezervace()`; nejasný `rezervujQr`; test (5.3, 5.4) |
| op DŮL 3 – REQ bez PR | řádky C0–C4, PR B; kritická cesta s #75, #76 (1.1) |
| op DŮL 4 – závislosti | U2: C0+REQ 9+21; U5: PR B; `RestartRady` před U10a – QR v PRODUKCI skryté; 7d1 pevné místo (1.1) |
| op DŮL 5 – jeden `StavProdeje` | automat operací s typem a původem, `Obsazeno`, testy (2.7) |
| op DŮL 6 – chybějící REQ 4, 8, 9, 10, 12 | doplněno v 10.1 |
| op DŮL 7, bz K1 – zapomenutý PIN | zámek zařízení, zpožděné vypnutí 72 h, nikdy mazání; [Q 2] (3.3) |
| op DŮL 8, ke D1 – `zaevidujPropadlouQr` | povinné varování a čas `pridelen` (5.4) |
| op DŮL 9, bz D9 – REQ 15 | jeden zdroj popisu; typovaný allowlist, bez obecného zápisu (2.2, REQ 15) |
| op DŮL 10 – U10 neověřitelné | testy VM + JVM integrační; R13 (kap. 7, 8) |
| op DŮL 11 – agenti | bezpecak U5, U6; tester opus U4; agenti u každého core PR (1.1) |
| op DŮL 12 – `znovuZaraditVse` a SYSTEMOVA | text dialogu, uvolnění, test, kontrolor (4.3) |
| op drobné – číslování, `znovuZaradit` bez cooldownu, `ZmenaZVysledek`, `NeplatnaData`, `null` částky, intent/iOS, SecureOn, invariant, REQ 20, dvě storna | opraveno v 0, 2.1, 2.5, 4.2, 5.4, 2.7, 3.1, 10.1 |
| ke K1 – klon s otevřenou rezervací | dialog „Přišla platba?“, `zaplacenoQr` před `zvolZ`, testy (2.5, kap. 7) |
| ke D2 – `zrusQr` po stisku Zaplaceno | Zrušit skryto po `RestartRady`, „bezodkladně“, QR do U10a jen PG (5.3, 1.1) |
| ke D3 – haléře ve stornu | celé Kč bez doplňku, zbytek `PREVOD` (4.2) |
| ke D4 – REQ 3 | upřesněno; prodej zakázán po onboardingu (10.1, 6.6) |
| ke D5 – vratka bez vazby | [REQ 23], [Q 8] |
| ke drobné – detail odmítnuté, wireframy, převod, POK, `NeverohodnyCas`, texty `25` kap. 17 | 2.3, 6.3–6.6, 4.2, 5.3, 2.5 |
| bz D1–D3 – úložiště, stav, pokusy | HMAC+PBKDF2 v Keystore, soubor v `noBackupFilesDir`, iOS později; alias=stav; počítadlo před ověřením, monotónní čas (3.3) |
| bz D4–D5 – akce, ověření | rozšířené `CitlivaAkce`, snímek akce, `CharArray`, SecureOn (3.1) |
| bz D6 – podvržení účtu | `UcetPoZmene` po restartu a 24 h, pruh 7 dní, odmítnout při rezervaci, audit [Q 4] (5.3, REQ 16, 20) |
| bz D7 – `toString` | maskování, test (kap. 7) |
| bz D8 – obnova zámkem | `BiometricPrompt`, M8, `NSFaceIDUsageDescription`, schéma v C1 (3.3) |
| bz D9 – nastavení | allowlist, bez bezp. příznaku, výchozí hodnoty, B zamítnuto (2.2, REQ 15) |
| bz drobné – triviální PIN, EIČ, storno dialog, share flag | 3.1, 2.2, 3.2, 2.4 |
| bz otázky B, C | [Q 3], [Q 4] |
| 2. kolo – op + ke KRIT: klon s QR | „Ano“ i „Nevím“ → `zaplacenoQr` → `zvolZ` → karta; bez karty jen jednoznačné „Ne“ u čisté QR; `NeverohodnyCas` zastaví; kombinovaná vždy přes stisk + `odmitniPropadlouQrProdejHotove`; test U10 opraven (2.5, kap. 7) |
| 2. kolo – ke DŮL: REQ 22 | `prideleni` (Z15), `poVznikuTrzby`, stráž proti zrušení rezervace se zapsaným stiskem i pro `zrusQr` (10.1) |
| 2. kolo – ke DŮL: Q8 B | dialog: vratka mimo pokladnu jen bez ostrého provozu (§ 8) (kap. 9) |
| 2. kolo – op DŮL: automat | `Hotovo` konečný a neblokuje, `Obsazeno` jen pro `Probiha`/`Nejasny`, typy `QR_REZERVACE`, `QR_ZRUSENO_PRODEJ_HOTOVE`, test storno → prodej (2.7) |
| 2. kolo – op DŮL: PR 7 | uzly 7c, 7a, 7b, 7d1, 7d2; U10a závisí na 7a, 7c, 7d2; `PokladnaCore.kt` striktně sériově; kritická cesta přepočtena (1.1) |
| 2. kolo – bz N1 | `PrikazAkce` zmrazený příkaz + test; C1 o audit obnovy PINu a 72h vypnutí (3.1, 1.1) |

---

## Odkazy

`06` · `12` · `17` kap. 7 · `25` kap. 5, 17 · `26` D1 · `28` · `32` kap. 8, 8a · `33` · `34` · `35` · kód: `core/…/prodej/ProdejService.kt`, `ProdejVysledek.kt`, `fronta/EetFronta.kt`, `qr/QrPlatba.kt`, `uctenka/UctenkyService.kt`, `Zarizeni.kt`, `Konfigurace.kt`, `Otevreni.kt`, `shared/…/jadro/ProdejRelace.kt`, `prodej/ProdejViewModel.kt`.
