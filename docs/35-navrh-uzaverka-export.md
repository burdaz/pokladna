# 35 – Návrh: schéma fáze 4, předvolby, vydané účtenky, uzávěrka, export CSV a roční mazání

**Stav: v1.1 – návrh architekta, 15. 12. 2026. Čeká na review (`oponent`, `bezpecak`, `kontrolor-eet`) a schválení autorem (Q1–Q7, kap. 15).** Větev `feat/core-uzaverka-export`. Zadání: `12` fáze 4 (předvolby, účtenka – jen evidence vydání, uzávěrka, schéma v1, roční připomenutí a mazání, export CSV), `16` kap. 4.4.

**Vazby:**

- `16` v3.10: kap. 3.3, 4.2–4.6, 6.3, 6.6.2, 8, 11, 13 (O1, O10/N11, O12, O16).
- `25` v3: kap. 2.4–2.5, 4.5 (snímek `idT`/`idC`), 5.1 (zaokrouhlení), 5.5 (storno), 7 (propadlá čísla), 8 (audit), 0.9 (5b: `QR_PO_RESTARTU`, `konce;rady=`).
- `26` D1, D5, D6; `28` kap. 2.1, 3.2, 5.8 (`Spoustec.UZAVERKA`); `29` kap. 11 (export `odchylka_casu_s`, H10); `31` kap. 14 (alias při obnově).
- `06` kap. 4.1 (F-01, F-07–F-09), 5.3, 5.6, 7, 9, 10, 12.1; `13` body 23, 24; `17` kap. 1, 7, 8.
- Souběžné návrhy: `docs/32`–`34` v `main` nejsou. `34` „QR SPAYD a účtenka“ v2 (15. 12. 2026, commit `057f003`, větev `feat/qr-uctenka`) definuje tabulku `vydana_uctenka`, port `EvidenceUctenek` a limity prodejce (`34` kap. 3.2, 9.2). **Tento návrh je přebírá jako výchozí.** Připomínky jsou v kap. 10. `33` = UI.

**Značení:** **[R]** rozhodnuto jinde; **[D]** drobnost, zvolena doporučená varianta (kap. 14); **[Q n]** rozhodne autor (kap. 15); **[U n]** rozhodnutí z `34` (čeká na potvrzení autorem tam); **[MERGE]** podmínka merge; **[ODCHYLKA]** odchylka od schváleného dokumentu s důvodem.

Jen návrh: DDL, signatury, pseudokód a testy, žádný produkční kód. SQL je normativní v DDL a triggerech; syntaxi ověří implementace proti dialektu SQLDelight (sql-psi) a SQLite 3.32. `16`, `12`, `00` ani `CLAUDE.md` se nemění, dopady jsou v kap. 16.

---

## 0. Změny

- **v1 (15. 12. 2026):** první verze.
- **v1.1 (15. 12. 2026):** převzat tvar `vydana_uctenka` a port `EvidenceUctenek` z `34` kap. 9.2. Kopie bere aktuální údaje [U2], „KOPIE“ určují jen PDF, TISK a EMAIL [U3]. Snímek modelu odpadá, otázky Q6 a Q7 v1 tím zanikly (rozhoduje `34`). Do schémového PR přibyly CHECKy prodejce (`34` kap. 3.2). Připomínky k `34` jsou v kap. 10. Dřívější Q8 a Q9 jsou nyní Q6 a Q7.

---

## 1. Kontext a rozsah

### 1.1 Kontext

- Schéma v1 není zmrazené (R12): mění se bez `.sqm`, `1.db` se přegeneruje.
- **PR 7 zavede otisk `sqlite_master`** (podmínka F2, `12` fáze 3). Doplnění schématu z tohoto návrhu proto musí do `main` před PR 7 a po něm by se už nemělo měnit. Návrh je záměrně **uzavřený**: zahrnuje i stráže, které by jinak přibyly až s obnovou zálohy (kap. 3.8) a s opravou způsobu platby (kap. 3.5).
- Evidence se dnes nemaže vůbec (D1). Roční mazání je jediná cesta, jak evidence ubývá. Musí ho hlídat triggery, ne jen aplikace (`13` bod 23).

### 1.2 Rozsah – ano

| Oblast | Obsah |
|---|---|
| Schéma | `predvolba`, `vydana_uctenka` (tvar `34`), `uzaverka`, `export_dat`; `polozka.predvolba_id` a `rezervace_polozka.predvolba_id`; CHECKy prodejce (`34` kap. 3.2); stráže ročního mazání; zámek rozpadu platby; zpřísnění pro obnovu [Q6] |
| `core/predvolby` | CRUD, archivace, pořadí |
| `core/vydani` | implementace portu `EvidenceUctenek` (`34` kap. 9.2) nad DB, kontrakt `EvidenceUctenekKontrakt` nad ní |
| `core/uzaverka` | přehled období (čtení), uzávěrka (zápis), stav hotovosti |
| `core/export` | CSV řady dokladů (roční a průběžný), CSV uzávěrek, záznam a potvrzení exportu, roční mazání, připomenutí |

### 1.3 Mimo rozsah

| Co | Kam |
|---|---|
| model účtenky, renderer (rastr, PDF), SPAYD | session `34` (`core/uctenka`, `core/qr`, `shared`) |
| UI všech obrazovek, PIN, sdílení a uložení souboru | `33` / `shared` |
| záloha a obnova (jen požadavky, kap. 11) | samostatný návrh fáze 4 |
| oprava způsobu platby – UI a služba (schéma je tu, kap. 3.5) | fáze 4, po [Q1] |
| náprava odmítnuté tržby R17/D1 | rozhodnutí autora (`26` D1) |
| XLSX, přímý e-mail (SMTP) | v1.x |

---

## 2. Shrnutí voleb

- **Schéma:** 4 nové tabulky, 18 nových triggerů, 2 pojmenované indexy (+ autoindex `UNIQUE (trzba_id, poradi)`); 4 stráže mazání evidence nahrazeny podmíněnými; CHECKy prodejce podle `34`; žádný nový typ `udalost` (stačí `ROCNI_MAZANI` a `OPRAVA_PLATBY`). Bez `RETURNING`, bez `CASE` v tělech triggerů.
- **Předvolby:** konfigurace, ne evidence. Nemažou se, jen archivují [Q7]. Položka tržby nese snímek názvu a ceny, `predvolba_id` je jen vazba pro přehledy.
- **Vydaná účtenka:** tvar `34` kap. 9.2. Neměnný záznam s pořadím, kanálem, časem a popisem sortimentu (jen u prvního vydání), bez snímku. Kopie z aktuálních údajů [U2], „KOPIE“ podle dřívějšího PDF, TISK nebo EMAIL [U3]. Implementace portu `EvidenceUctenek` je v `core/vydani`.
- **Uzávěrka:** **směnová**, od poslední uzávěrky do teď podle `trzba.id` [Q2]. Neměnná, navazující, ukládá snímek souhrnu. **Nezamyká** storno ani EET. Zamyká jen rozpad platby uzavřených tržeb, ten jde měnit jen auditovanou opravou před uzávěrkou [Q1].
- **Export:** **jeden CSV soubor, řádek na každé číslo dokladu** v pořadí logické řady, s řádky přechodů Z, konců řad a potvrzení času [Q3]. UTF-8 s BOM, `;`, CRLF, částky s desetinnou čárkou, čas `Europe/Prague`. Textová pole se neutralizují. Bez `data_xml`, klíčů, certifikátu, IBAN a textů FS.
- **Roční export** je záznam v `export_dat`. Úplný je, když je rok ukončený, všechny jeho tržby `POTVRZENA` a nemá otevřenou rezervaci. Obsah úplného exportu je deterministický (otisk SHA-256 jde ověřit opakovaným vygenerováním). Potvrzuje ho obsluha po uložení [Q4].
- **Roční mazání:** jen **celý rok**, **vzestupně** (nejstarší rok v DB), jen když **existuje pozdější rok**, s potvrzeným úplným exportem, v jedné transakci. Audit `ROCNI_MAZANI` jde první a trigger ho ověří proti exportu (počty čísel i tržeb, `trzba_max`). Nepotvrzená nebo odmítnutá tržba drží svůj rok i všechny pozdější. `udalost` se nemaže [Q5].
- **`rowid` čísel:** mazání nesmí smazat řádek s `max(rowid)`, `VACUUM` nad živou DB se zakazuje v CI a obnova zachová `rowid`. Nové tabulky na `rowid` nestaví (váže je počet čísel a `trzba.id`).
- **Připomenutí:** trvalé odvozené upozornění `RocniExport(rok)` od 1. 1., odložitelné o 14 dní, jen v PRODUKCI.

---

## 3. Schéma v1 – doplnění

### 3.1 Přehled objektů

| Objekt | Druh | Soubor | Výměna (Z11) |
|---|---|---|---|
| `predvolba` + `predvolba_poradi`, `predvolba_id_nemenne`, `predvolba_nemazat` | tabulka, index, 2 triggery | `Predvolba.sq` (nový) | ne |
| `polozka.predvolba_id`, `polozka_nemenna` bez výčtu sloupců | sloupec, trigger změněn | `Polozka.sq` | ne |
| `rezervace_polozka.predvolba_id` | sloupec | `CiselnaRada.sq` | – |
| `vydana_uctenka` + `vydana_uctenka_poradi`, `_popis_prvni`, `_popis_povinny`, `_nemenna`, `_nemazat` | tabulka, 5 triggerů | `VydanaUctenka.sq` (nový) | `_popis_*` ano |
| CHECKy `prodejce` (`34` kap. 3.2) | tabulka změněna | `Konfigurace.sq` | – (konfigurace) |
| `uzaverka` + `uzaverka_navaznost`, `_nemenna`, `_nemazat` | tabulka, 3 triggery | `Uzaverka.sq` (nový) | `_navaznost` ano |
| `trzba_platba_oprava` | trigger | `Trzba.sq` | ano |
| `export_dat` + `export_dat_rok`, `_vznik`, `_nemenny`, `_id_nemenne`, `_doplneni`, `_nemazat` | tabulka, index, 5 triggerů | `Export.sq` (nový) | `_vznik` ano |
| `udalost_rocni_mazani` | trigger | `Udalost.sq` | ano |
| `trzba_nemazat`, `cislo_nemazat`, `rada_nemazat`, `rezervace_qr_nemazat` | triggery nahrazeny | `Trzba.sq`, `CiselnaRada.sq` | ne |
| `certifikat_alias_presny` [Q6] | trigger | `Certifikat.sq` | ne |
| `db_info_instalace_audit` zpřísněn [Q6] | trigger změněn | `DbInfo.sq` | ne |

`udalost_append_only_d` se **nemění** [Q5 A, ODCHYLKA `16` 4.4]. `udalost_typ_i/_u` beze změny, nové typy nejsou potřeba.

### 3.2 `Predvolba.sq`

```sql
-- Předvolby položek (docs/35 kap. 3.2, 4). Konfigurace, ne evidence: položka tržby nese snímek názvu a ceny,
-- predvolba_id je jen vazba pro přehledy. Nemaže se, jen archivuje (aktivni = 0) [Q7 A].

CREATE TABLE predvolba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100),
  cena_jednotkova INTEGER NOT NULL CHECK (cena_jednotkova BETWEEN 1 AND 9999999999),
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 0 AND 9999),
  aktivni INTEGER NOT NULL DEFAULT 1 CHECK (aktivni IN (0, 1)),
  vytvoreno INTEGER NOT NULL,
  zmeneno INTEGER NOT NULL
);

CREATE INDEX predvolba_poradi ON predvolba (aktivni, poradi, id);

-- D5
CREATE TRIGGER predvolba_id_nemenne BEFORE UPDATE ON predvolba WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id predvolby je nemenne'); END;

-- Q7 A: jen archivace; na předvolbu odkazují položky tržeb a rezervací (FK bez akce)
CREATE TRIGGER predvolba_nemazat BEFORE DELETE ON predvolba
BEGIN SELECT RAISE(ABORT, 'predvolbu nelze smazat'); END;
```

### 3.3 `predvolba_id` v položkách

```sql
-- Polozka.sq (celá tabulka, nový je jen sloupec predvolba_id)
CREATE TABLE polozka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100),
  mnozstvi_tisicin INTEGER NOT NULL CHECK (mnozstvi_tisicin != 0),
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,
  predvolba_id INTEGER REFERENCES predvolba (id),
  UNIQUE (trzba_id, poradi)
);

-- Dřívější výčet sloupců (kvůli ON DELETE SET NULL, N11) odpadá: předvolba se nemaže [Q7 A].
-- Bez výčtu jsou neměnné i sloupce přidané později (ext_* ve v2).
CREATE TRIGGER polozka_nemenna BEFORE UPDATE ON polozka
BEGIN SELECT RAISE(ABORT, 'polozky jsou nemenne'); END;
```

- `rezervace_polozka` dostane stejný sloupec `predvolba_id INTEGER REFERENCES predvolba (id)` (jinak by se vazba ztratila u QR, protože T2a kopíruje položky z rezervace). `rezervace_polozka_nemenna` už bez podmínky je.
- FK bez akce stačí, protože předvolba se nemaže. Index na `polozka.predvolba_id` proto není potřeba [D].
- `polozka_id_nemenne` zůstává (je nadbytečné, ale neškodí).

### 3.4 `VydanaUctenka.sq` (tvar `34` kap. 9.2)

```sql
-- Vydané účtenky (docs/34 kap. 9.2, docs/35 kap. 5, 10): append-only. Kopie se sestavuje z aktuálních údajů (U2);
-- ukládá se jen pořadí, kanál, čas a popis sortimentu zadaný při prvním vydání. „KOPIE“ odvozuje port z dřívějších
-- PDF/TISK/EMAIL (U3), neukládá se. U řetězce nápravy (26 D1) je trzba_id kořen. E-mail zákazníka se neukládá (06 kap. 9).

CREATE TABLE vydana_uctenka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999),
  kanal TEXT AS KanalUctenky NOT NULL CHECK (kanal IN ('DISPLEJ', 'PDF', 'TISK', 'EMAIL')),
  cas INTEGER NOT NULL,
  popis_sortimentu TEXT CHECK (popis_sortimentu IS NULL OR (length(popis_sortimentu) BETWEEN 1 AND 100
                               AND instr(CAST(popis_sortimentu AS BLOB), x'00') = 0)),
  UNIQUE (trzba_id, poradi)
);

-- Souvislé pořadí vydání tržby (fail-closed i pro NULL). Nevyměnitelný.
CREATE TRIGGER vydana_uctenka_poradi BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS NOT (SELECT coalesce(max(poradi), 0) + 1 FROM vydana_uctenka WHERE trzba_id = new.trzba_id)
BEGIN SELECT RAISE(ABORT, 'poradi vydani neni souvisle'); END;

-- Popis sortimentu jen u prvního vydání (neměnný pro kopie). Vyměnitelný (Z11).
CREATE TRIGGER vydana_uctenka_popis_prvni BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS NOT 1 AND new.popis_sortimentu IS NOT NULL
BEGIN SELECT RAISE(ABORT, 'popis sortimentu jen u prvniho vydani'); END;

-- Tržba bez položek má u prvního vydání popis povinný (pojistka totálního sestavení, 34 kap. 6.1). Vyměnitelný.
CREATE TRIGGER vydana_uctenka_popis_povinny BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS 1 AND new.popis_sortimentu IS NULL
 AND NOT EXISTS (SELECT 1 FROM polozka WHERE trzba_id = new.trzba_id)
BEGIN SELECT RAISE(ABORT, 'trzba bez polozek vyzaduje popis sortimentu'); END;

CREATE TRIGGER vydana_uctenka_nemenna BEFORE UPDATE ON vydana_uctenka
BEGIN SELECT RAISE(ABORT, 'vydana uctenka je nemenna'); END;

-- Jen kaskádou se smazáním tržby (roční mazání), vzor polozka_nemazat. Nevyměnitelný.
CREATE TRIGGER vydana_uctenka_nemazat BEFORE DELETE ON vydana_uctenka
WHEN EXISTS (SELECT 1 FROM trzba WHERE id = old.trzba_id)
BEGIN SELECT RAISE(ABORT, 'vydanou uctenku nelze smazat'); END;
```

- **Proti `34` jen doplněno** (připomínky kap. 10): kontrola NUL v `popis_sortimentu` (`length` v SQLite končí na NUL); určení, které triggery jsou vyměnitelné.
- `UNIQUE (trzba_id, poradi)` je zároveň index pro `max(poradi)` a pro FK kaskádu. Samostatný index není potřeba.
- `EMAIL` je ve výčtu už teď (v1.x SMTP), CHECK se tedy po zmrazení měnit nemusí. Výčet zůstává v CHECK (F2: v triggerech jen často měněné výčty).

### 3.4a `prodejce` – limity (`34` kap. 3.2, [U12]) a nastavení účtenky

Tabulka `prodejce` je konfigurace (`Konfigurace.sq`). CHECKy jdou do tohoto schémového PR, aby bylo schéma před PR 7 uzavřené:

```sql
-- Limity podle docs/34 kap. 3.2 [U12]. iban: jen CZ IBAN, za 'CZ' jen číslice ([35] zpřísnění proti 34, kap. 10).
-- qr_zprava: uložená už normalizovaná (34 kap. 4.3); přesnou množinu znaků doplní 34. Komentáře jen nad příkazem (S2).
CREATE TABLE prodejce (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  jmeno TEXT NOT NULL CHECK (length(jmeno) BETWEEN 1 AND 100),
  ico TEXT CHECK (ico IS NULL OR (length(ico) = 8 AND ico NOT GLOB '*[^0-9]*')),
  adresa TEXT NOT NULL CHECK (length(adresa) BETWEEN 1 AND 200),
  provozovna TEXT CHECK (provozovna IS NULL OR length(provozovna) BETWEEN 1 AND 100),
  text_paticka TEXT CHECK (text_paticka IS NULL OR length(text_paticka) BETWEEN 1 AND 200),
  vychozi_popis TEXT CHECK (vychozi_popis IS NULL OR length(vychozi_popis) BETWEEN 1 AND 100),
  iban TEXT CHECK (iban IS NULL OR (length(iban) = 24 AND substr(iban, 1, 2) = 'CZ' AND substr(iban, 3) NOT GLOB '*[^0-9]*')),
  qr_zprava TEXT CHECK (qr_zprava IS NULL OR (length(qr_zprava) BETWEEN 1 AND 60 AND instr(qr_zprava, '*') = 0)),
  zmeneno INTEGER NOT NULL
);
```

- Ořez, řídicí znaky a Unicode Cf hlídá API (validace jako `ValidaceProdeje`). CHECK drží jen délky a tvar.
- **`uctenka.eic`** (EIČ na účtence, výchozí 0, [U18]) je klíč v `nastaveni`. DDL se nemění, chybějící klíč = 0, hodnotu ověřuje `core` (jen `0`/`1`).
- Tržby se nemění. Starší vývojové DB se smažou (R12, bez `.sqm`).

### 3.5 `Uzaverka.sq` a zámek rozpadu platby

```sql
-- Uzávěrka (docs/35 kap. 6): směnová (Q2 A), od poslední uzávěrky (trzba_po, vyloučeno) do trzba_do (včetně).
-- Neměnný snímek; součty a pokrytí počítá core v téže zápisové transakci (kap. 6.2). Trigger hlídá jen navázání:
-- přepočet součtů v triggeru by znemožnil obnovu uzávěrek z let, která už byla smazána (kap. 11).
-- Částky v haléřích: prodej ≥ 0, storno ≤ 0; storno_prevod = vratky převodem (castka_qr storna).

CREATE TABLE uzaverka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  vytvoreno INTEGER NOT NULL,
  trzba_po INTEGER NOT NULL CHECK (trzba_po >= 0),
  trzba_do INTEGER NOT NULL,
  cas_od INTEGER,
  cas_do INTEGER,
  pocet_prodeju INTEGER NOT NULL CHECK (pocet_prodeju >= 0),
  pocet_storen INTEGER NOT NULL CHECK (pocet_storen >= 0),
  prodej_hotove INTEGER NOT NULL CHECK (prodej_hotove >= 0),
  prodej_qr INTEGER NOT NULL CHECK (prodej_qr >= 0),
  storno_hotove INTEGER NOT NULL CHECK (storno_hotove <= 0),
  storno_prevod INTEGER NOT NULL CHECK (storno_prevod <= 0),
  vratky_bez_vazby INTEGER NOT NULL CHECK (vratky_bez_vazby <= 0),
  pocet_propadlych INTEGER NOT NULL CHECK (pocet_propadlych >= 0),
  eet_potvrzeno INTEGER NOT NULL CHECK (eet_potvrzeno >= 0),
  eet_ceka INTEGER NOT NULL CHECK (eet_ceka >= 0),
  eet_odmitnuto INTEGER NOT NULL CHECK (eet_odmitnuto >= 0),
  fronta_ceka INTEGER NOT NULL CHECK (fronta_ceka >= 0),
  fronta_odmitnuto INTEGER NOT NULL CHECK (fronta_odmitnuto >= 0),
  fronta_blokace TEXT CHECK (fronta_blokace IS NULL
                             OR (length(fronta_blokace) BETWEEN 1 AND 200 AND fronta_blokace NOT GLOB '*[^A-Z_,]*')),
  hotovost_pocatek INTEGER CHECK (hotovost_pocatek IS NULL OR hotovost_pocatek BETWEEN 0 AND 9999999999),
  hotovost_konec INTEGER CHECK (hotovost_konec IS NULL OR hotovost_konec BETWEEN 0 AND 9999999999),
  verze INTEGER NOT NULL CHECK (verze BETWEEN 1 AND 99),
  CHECK (trzba_do >= trzba_po),
  CHECK ((cas_od IS NULL) = (cas_do IS NULL) AND (cas_od IS NULL OR cas_od <= cas_do)),
  CHECK ((cas_od IS NULL) = (pocet_prodeju + pocet_storen = 0)),
  CHECK (eet_potvrzeno + eet_ceka + eet_odmitnuto = pocet_prodeju + pocet_storen),
  CHECK (eet_ceka <= fronta_ceka AND eet_odmitnuto <= fronta_odmitnuto),
  CHECK (vratky_bez_vazby >= storno_hotove + storno_prevod)
);

-- Navázání: trzba_po = trzba_do poslední uzávěrky (první uzávěrka 0). Vyměnitelný (Z11).
CREATE TRIGGER uzaverka_navaznost BEFORE INSERT ON uzaverka
WHEN NOT coalesce(new.trzba_po = coalesce((SELECT trzba_do FROM uzaverka WHERE id = (SELECT max(id) FROM uzaverka)), 0), 0)
BEGIN SELECT RAISE(ABORT, 'uzaverka nenavazuje'); END;

CREATE TRIGGER uzaverka_nemenna BEFORE UPDATE ON uzaverka
BEGIN SELECT RAISE(ABORT, 'uzaverka je nemenna'); END;

CREATE TRIGGER uzaverka_nemazat BEFORE DELETE ON uzaverka
BEGIN SELECT RAISE(ABORT, 'uzaverku nelze smazat'); END;
```

**Zámek rozpadu platby** (`Trzba.sq`, [Q1 A]). `castka_hotove`/`castka_qr` dnes chrání jen CHECK součtu (`opravitZpusobPlatby` je plánovaná, label zatím není). Nově jsou měnitelné jen auditovanou opravou, jen u tržby, kterou ještě nepokrývá uzávěrka ani úplný roční export:

```sql
-- Q1 A (docs/35 kap. 3.5, 6.3): oprava způsobu platby jen s auditem OPRAVA_PLATBY jako oprávněním (vzor
-- pokladna_z_audit), posledním záznamem udalost s detailem 'trzba=<id>;hotove=<h>;qr=<q>' (nové hodnoty), a jen
-- u tržby mimo uzávěrku a mimo roční export. Data, EET ani storno se tím nemění. Vyměnitelný (Z11): varianta Q1 B
-- je týž trigger s WHEN 1 (zakáže vše).
CREATE TRIGGER trzba_platba_oprava BEFORE UPDATE OF castka_hotove, castka_qr ON trzba
WHEN NOT coalesce(
  old.id > (SELECT coalesce(max(trzba_do), 0) FROM uzaverka)
  AND NOT EXISTS (SELECT 1 FROM export_dat e WHERE e.trzba_max >= old.id
                  AND e.rok = (SELECT rok FROM cislo_dokladu WHERE porad_cis = old.porad_cis))
  AND EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'OPRAVA_PLATBY'
              AND u.detail = 'trzba=' || old.id || ';hotove=' || new.castka_hotove || ';qr=' || new.castka_qr),
  0)
BEGIN SELECT RAISE(ABORT, 'zpusob platby nelze zmenit'); END;
```

### 3.6 `Export.sq`

```sql
-- Záznam ročního exportu (docs/35 kap. 7.6, 8). Úplný export (uplny = 1) je podmínkou ročního mazání: rok skončil,
-- všechna jeho čísla jsou uzavřená a všechny tržby POTVRZENA. Vazba na stav DB přes počty a trzba.id (AUTOINCREMENT),
-- ne přes rowid. Životní cyklus: vznik (bez otisku) → otisk (jednou) → potvrzení obsluhou (jednou). Nemaže se.

CREATE TABLE export_dat (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  rok INTEGER NOT NULL CHECK (rok BETWEEN 2026 AND 2099),
  verze_formatu INTEGER NOT NULL CHECK (verze_formatu BETWEEN 1 AND 99),
  trzba_max INTEGER NOT NULL CHECK (trzba_max >= 0),
  udalost_max INTEGER NOT NULL CHECK (udalost_max >= 0),
  pocet_trzeb INTEGER NOT NULL CHECK (pocet_trzeb >= 0),
  pocet_cisel INTEGER NOT NULL CHECK (pocet_cisel >= 0),
  uplny INTEGER NOT NULL CHECK (uplny IN (0, 1)),
  vytvoreno INTEGER NOT NULL,
  otisk_sha256 TEXT CHECK (otisk_sha256 IS NULL OR (length(otisk_sha256) = 64 AND otisk_sha256 NOT GLOB '*[^0-9a-f]*')),
  potvrzeno INTEGER,
  CHECK (potvrzeno IS NULL OR otisk_sha256 IS NOT NULL)
);

CREATE INDEX export_dat_rok ON export_dat (rok, id);

-- Vznik bez otisku a potvrzení. Úplný jen pro rok, který skončil (rok(vytvoreno) v Praze; 1. 1. je vždy v zimním čase,
-- proto rok = UTC rok z vytvoreno + 3600), a jen když rok buď nemá čísla (obnova smazaného roku), nebo počty sedí,
-- nic není REZERVOVANO a všechny tržby roku jsou POTVRZENA s id ≤ trzba_max. Vyměnitelný (Z11).
CREATE TRIGGER export_dat_vznik BEFORE INSERT ON export_dat
WHEN NOT coalesce(
  new.otisk_sha256 IS NULL AND new.potvrzeno IS NULL
  AND (new.uplny = 0 OR (
    new.rok < CAST(strftime('%Y', new.vytvoreno + 3600, 'unixepoch') AS INTEGER)
    AND (NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = new.rok)
      OR (new.pocet_cisel = (SELECT count(*) FROM cislo_dokladu WHERE rok = new.rok)
          AND new.pocet_trzeb = (SELECT count(*) FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                                 WHERE c.rok = new.rok)
          AND NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = new.rok AND stav = 'REZERVOVANO')
          AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                          WHERE c.rok = new.rok AND (t.stav_eet IS NOT 'POTVRZENA' OR t.id > new.trzba_max)))))),
  0)
BEGIN SELECT RAISE(ABORT, 'export neodpovida stavu databaze'); END;

CREATE TRIGGER export_dat_nemenny
BEFORE UPDATE OF rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, uplny, vytvoreno ON export_dat
BEGIN SELECT RAISE(ABORT, 'export je nemenny'); END;

-- D5
CREATE TRIGGER export_dat_id_nemenne BEFORE UPDATE ON export_dat WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id exportu je nemenne'); END;

-- Jen dva přechody: doplnění otisku (jednou, bez potvrzení) a potvrzení (jednou, otisk beze změny)
CREATE TRIGGER export_dat_doplneni BEFORE UPDATE OF otisk_sha256, potvrzeno ON export_dat
WHEN NOT coalesce(
  (old.otisk_sha256 IS NULL AND new.otisk_sha256 IS NOT NULL AND old.potvrzeno IS NULL AND new.potvrzeno IS NULL)
  OR (old.otisk_sha256 IS NOT NULL AND new.otisk_sha256 IS old.otisk_sha256
      AND old.potvrzeno IS NULL AND new.potvrzeno IS NOT NULL),
  0)
BEGIN SELECT RAISE(ABORT, 'export: neplatna zmena'); END;

CREATE TRIGGER export_dat_nemazat BEFORE DELETE ON export_dat
BEGIN SELECT RAISE(ABORT, 'export nelze smazat'); END;
```

### 3.7 Roční mazání – audit a stráže

**Audit jako oprávnění** (`Udalost.sq`). Tvar `rok=<Y>;trzba_max=<n>` zůstává (čte ho `trzba_vazba_nemenna`, N11). Nový trigger ověří tvar i způsobilost roku (`16` O16 „Otevřené: validace formátu a způsobilosti roku“):

```sql
-- docs/35 kap. 8: ROCNI_MAZANI jen pro nejstarší rok v DB, po kterém existuje pozdější rok, který skončil
-- (rok(cas) v Praze), bez REZERVOVANO, se všemi tržbami POTVRZENA a s id ≤ n, s potvrzeným úplným exportem,
-- jehož trzba_max = n a počty čísel i tržeb sedí se stavem DB, a bez nevyřízené QR zaplacené před restartem řady
-- (25 kap. 0.9). Tvar 'rok=<YYYY>;trzba_max=<n>' (n kanonicky, 1–18 číslic), jen ASCII. Vyměnitelný (Z11).
CREATE TRIGGER udalost_rocni_mazani BEFORE INSERT ON udalost
WHEN new.typ IS 'ROCNI_MAZANI' AND NOT coalesce((
  SELECT x.d GLOB 'rok=20[2-9][0-9];trzba_max=[0-9]*'
     AND length(CAST(x.d AS BLOB)) = length(x.d) AND length(x.d) BETWEEN 20 AND 37
     AND substr(x.d, 20) NOT GLOB '*[^0-9]*' AND substr(x.d, 20) = CAST(x.n AS TEXT)
     AND x.y = (SELECT min(rok) FROM ciselna_rada)
     AND EXISTS (SELECT 1 FROM ciselna_rada WHERE rok > x.y)
     AND x.y < CAST(strftime('%Y', new.cas + 3600, 'unixepoch') AS INTEGER)
     AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.rok = x.y AND c.stav = 'REZERVOVANO')
     AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                     WHERE c.rok = x.y AND (t.stav_eet IS NOT 'POTVRZENA' OR t.id > x.n))
     AND EXISTS (SELECT 1 FROM export_dat e
                 WHERE e.rok = x.y AND e.uplny = 1 AND e.potvrzeno IS NOT NULL AND e.trzba_max = x.n
                   AND e.pocet_cisel = (SELECT count(*) FROM cislo_dokladu c WHERE c.rok = x.y)
                   AND e.pocet_trzeb = (SELECT count(*) FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                                        WHERE c.rok = x.y))
     AND NOT EXISTS (SELECT 1 FROM udalost z WHERE z.typ = 'QR_PO_RESTARTU' AND substr(z.detail, 1, 16) = 'zaplaceno;porad='
                       AND substr(z.detail, 17, 2) = substr(x.d, 7, 2)
                       AND NOT EXISTS (SELECT 1 FROM udalost v WHERE v.typ = 'QR_PO_RESTARTU' AND v.id > z.id
                                       AND (v.detail = 'odmitnuto;puvodni=' || substr(z.detail, 17)
                                            OR (substr(v.detail, 1, 6) = 'porad=' AND substr(v.detail, -10) = substr(z.detail, 17)))))
  FROM (SELECT new.detail AS d, CAST(substr(new.detail, 5, 4) AS INTEGER) AS y,
               CAST(substr(new.detail, 20) AS INTEGER) AS n) x), 0)
BEGIN SELECT RAISE(ABORT, 'rocni mazani: neplatny audit'); END;
```

**Stráže mazání** (nahrazují nepodmíněné stráže D1; **nevyměnitelné**). Každá je fail-closed: bez posledního auditu `ROCNI_MAZANI` se podmínka vyhodnotí jako NULL → `RAISE`. Ověřují i to, co už ověřil audit, protože `udalost_rocni_mazani` je vyměnitelný.

```sql
-- Trzba.sq: jen POTVRZENA tržba roku Y z auditu, s id ≤ n a s potvrzeným úplným exportem. Storno s vazbou jen
-- k prodeji téhož roku (porovnání RR v puvodni_porad_cis – nezávisí na pořadí řádků v jednom DELETE); vazbu z
-- pozdějšího roku převede předem N11, vazba na pozdější prodej (posunuté hodiny) mazání roku zastaví.
CREATE TRIGGER trzba_nemazat BEFORE DELETE ON trzba
WHEN NOT coalesce((
  SELECT a.typ = 'ROCNI_MAZANI' AND old.stav_eet = 'POTVRZENA'
     AND old.id <= CAST(substr(a.detail, 20) AS INTEGER)
     AND c.rok = CAST(substr(a.detail, 5, 4) AS INTEGER)
     AND (old.puvodni_trzba_id IS NULL OR substr(old.puvodni_porad_cis, 1, 2) = substr(old.porad_cis, 1, 2))
     AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = c.rok AND e.uplny = 1 AND e.potvrzeno IS NOT NULL
                 AND e.trzba_max = CAST(substr(a.detail, 20) AS INTEGER))
  FROM udalost a JOIN cislo_dokladu c ON c.porad_cis = old.porad_cis
  WHERE a.id = (SELECT max(id) FROM udalost)), 0)
BEGIN SELECT RAISE(ABORT, 'trzbu nelze smazat'); END;

-- CiselnaRada.sq: číslo nejstaršího roku z auditu, uzavřené, s exportem; nikdy řádek s max(rowid) – jinak by
-- SQLite rowid znovu použil a rozbil snímek idC potvrzení času (25 kap. 4.5). Tržba k číslu brání přes FK.
CREATE TRIGGER cislo_nemazat BEFORE DELETE ON cislo_dokladu
WHEN NOT coalesce((
  SELECT a.typ = 'ROCNI_MAZANI' AND old.rok = CAST(substr(a.detail, 5, 4) AS INTEGER)
     AND old.rok = (SELECT min(rok) FROM ciselna_rada)
     AND old.stav IS NOT 'REZERVOVANO'
     AND (SELECT rowid FROM cislo_dokladu WHERE porad_cis = old.porad_cis) < (SELECT max(rowid) FROM cislo_dokladu)
     AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = old.rok AND e.uplny = 1 AND e.potvrzeno IS NOT NULL
                 AND e.trzba_max = CAST(substr(a.detail, 20) AS INTEGER))
  FROM udalost a WHERE a.id = (SELECT max(id) FROM udalost)), 0)
BEGIN SELECT RAISE(ABORT, 'cislo nelze smazat'); END;

-- Rezervace (a kaskádou její položky) jen k uzavřenému číslu roku z auditu; maže se před čísly
CREATE TRIGGER rezervace_qr_nemazat BEFORE DELETE ON rezervace_qr
WHEN NOT coalesce((
  SELECT a.typ = 'ROCNI_MAZANI' AND c.rok = CAST(substr(a.detail, 5, 4) AS INTEGER) AND c.stav IS NOT 'REZERVOVANO'
  FROM udalost a JOIN cislo_dokladu c ON c.porad_cis = old.porad_cis
  WHERE a.id = (SELECT max(id) FROM udalost)), 0)
BEGIN SELECT RAISE(ABORT, 'rezervaci nelze smazat'); END;

-- Řada nejstaršího roku z auditu, jen když existuje pozdější rok; čísla řady brání přes FK
CREATE TRIGGER rada_nemazat BEFORE DELETE ON ciselna_rada
WHEN NOT coalesce((
  SELECT a.typ = 'ROCNI_MAZANI' AND old.rok = CAST(substr(a.detail, 5, 4) AS INTEGER)
     AND old.rok = (SELECT min(rok) FROM ciselna_rada)
     AND EXISTS (SELECT 1 FROM ciselna_rada r WHERE r.rok > old.rok)
  FROM udalost a WHERE a.id = (SELECT max(id) FROM udalost)), 0)
BEGIN SELECT RAISE(ABORT, 'radu nelze smazat'); END;
```

- `polozka_nemazat`, `pokus_nemazat`, `varovani_nemazat` a nový `vydana_uctenka_nemazat` beze změny: povolují jen kaskádu.
- `trzba_vazba_nemenna` (N11) beze změny. Převod storen z pozdějšího roku proběhne pod týmž auditem.
- **Ověřit v implementaci:** `strftime(…, 'unixepoch')` a `x'00'` v sql-psi; `JOIN` v těle triggeru už používá `trzba_vazba_nemenna`; `rowid` přes poddotaz (vzor `qr_po_restartu`).

### 3.8 Zpřísnění pro obnovu [Q6]

Obojí je **nevyměnitelné**. Až po PR 7 by šlo jen přidat další trigger, proto se navrhuje teď.

```sql
-- Certifikat.sq – docs/31 kap. 14: alias v přesném tvaru AliasKlice (prefix + prvních 16 znaků otisku), ne jen
-- prefix (certifikat_prostredi). Řádek s jiným tvarem by fronta trvale odmítla (PROSTREDI_NEPOVOLENO). Fail-closed.
CREATE TRIGGER certifikat_alias_presny BEFORE INSERT ON certifikat
WHEN new.alias IS NOT ('eet-pg-' || substr(new.otisk_sha256, 1, 16))
 AND new.alias IS NOT ('eet-prod-' || substr(new.otisk_sha256, 1, 16))
BEGIN SELECT RAISE(ABORT, 'alias certifikatu neodpovida otisku'); END;
```

```sql
-- DbInfo.sq – db_info_instalace_audit, větev OBNOVA_ZALOHY svázaná s časem (12 fáze 4): audit musí vzniknout v této DB
-- (cas ≥ db_info.vytvoreno), ne přehráním historie ze zálohy (přehrané záznamy mají starší cas). Větev KLON beze změny.
   … OR (u.typ = 'OBNOVA_ZALOHY' AND u.cas >= (SELECT vytvoreno FROM db_info WHERE id = 1)) …
```

Dotčené fixture: testy, které vkládají certifikát s libovolným aliasem (`CertifikatSchemaTest`, `TestDb`), musí alias odvodit z otisku.

### 3.9 Vyměnitelnost, evidence, CI

- **`tools/ci/kontrola-sql-povoleno.txt`** – nové řádky `vymenitelny`: `udalost_rocni_mazani`, `trzba_platba_oprava`, `uzaverka_navaznost`, `export_dat_vznik`, `vydana_uctenka_popis_prvni`, `vydana_uctenka_popis_povinny`. Nevyměnitelné jsou ostatní nové triggery (mj. `vydana_uctenka_poradi`, `_nemenna`, `_nemazat`), čtyři stráže mazání, `certifikat_alias_presny` a `db_info_instalace_audit`.
- **Tabulky evidence** (`16` kap. 8, nepřestavují se, jen `ADD COLUMN`): přibývají `vydana_uctenka`, `uzaverka`, `export_dat`. `predvolba` je konfigurace. Prakticky se ale také nepřestaví: `DROP TABLE` rodiče s FK by provedl implicitní `DELETE`.
- **Kontrola SQL** (`tools/ci/kontrola-sql.pl`, samotest; review `bezpecak`):
  - **Z15c:** seznam tabulek rozšířit o `predvolba`, `vydana_uctenka`, `uzaverka`, `export_dat`.
  - **Z20 (nové, cesty pod `core/src/commonMain/…`):**
    - zápisové labely `Predvolba.*` jen `predvolby/`;
    - `vydanaUctenkaQueries.vlozit` jen `vydani/EvidenceUctenekDb.kt` (implementace portu `34`);
    - zápis `prodejce` (`ulozitProdejce`) jen PR onboardingu za PINem s auditem `ZMENA_PRODEJCE` ([U13]; cestu určí ten PR);
    - `uzaverkaQueries.vlozit` jen `uzaverka/`;
    - `exportQueries.vlozit`/`doplnitOtisk`/`potvrdit` jen `export/`;
    - `zapsatRocniMazani`, `prevestStornaRoku`, `smazat*Roku` jen `export/RocniMazani.kt`;
    - `zapsatOpravuPlatby` a `opravitZpusobPlatby` jen `prodej/`.
  - **Z21 (nové):** `VACUUM` bez `INTO` nikde v produkčním kódu ani v `.sq`/`.sqm`; `VACUUM INTO` jen stávající snímkovač (`db/Snimkovac.kt`) a budoucí záloha (přesná cesta).
  - **Z12b:** výjimka pro zápis souboru exportu v `shared` jen na přesné cestě (vzor `log/ExportLogu.kt`), kap. 7.7.

### 3.10 Labely `.sq`

| Soubor | Labely |
|---|---|
| `Predvolba` | `vlozit`, `vlozenoId`, `upravit` (`WHERE id = ? AND aktivni = 1`), `archivovat`, `obnovit`, `nastavitPoradi`, `aktivni` (podle `predvolba_poradi`), `vsechny`, `podleId`, `pocetAktivnich`, `maxPoradi` |
| `Polozka` | `vlozit` (+ `predvolba_id`), `podleTrzby` (`25` 2.4, dosud neimplementováno) |
| `CiselnaRada` | `vlozitRezervacniPolozku` (+ `predvolba_id`); `roky` (`SELECT rok, count(*), …` podle roku), `minRok`, `existujePozdejsiRok`, `rezervovanoVRoce`, `cislaRokuProExport` (stránka po `(zarizeni, poradi)`), `smazatRezervaceRoku`, `smazatCislaRoku`, `smazatRadyRoku`, `pocetCiselRoku`, `propadlaOd` (pro uzávěrku) |
| `Trzba` | `souhrnRozsahu` (kap. 6.2), `souhrnObdobi` (podle `dat_trzby`, index `trzba_cas`), `maxId`, `nepotvrzeneVRozsahu`, `stavRoku` (počty podle `stav_eet`), `pocetTrzebRoku`, `prevestStornaRoku` (N11), `smazatTrzbyRoku`, `opravitZpusobPlatby` |
| `Pokus` | `souhrnProExport` (počet pokusů bez `LOKALNI_CHYBA`, poslední výsledek, `odchylka_casu_s` prvního zaslání) |
| `Udalost` | `zapsatRocniMazani` (typ pevně v SQL), `zapsatOpravuPlatby` (typ pevně), `udalostiProExport` (`id <= :udalostMax`, jen typy přechodů Z a `NEVEROHODNY_CAS` s `potvrzeno;`), `maxId` |
| `VydanaUctenka` | `vlozit`, `podleTrzby` (`poradi`, `kanal`, `cas`, `popis_sortimentu`), `dalsiPoradi` (`coalesce(max(poradi), 0) + 1`), `existujeVydaniKopie` (`kanal IN ('PDF', 'TISK', 'EMAIL')`, [U3]), `popisPrvniho` |
| `Konfigurace` | `nastaveni` / `ulozitNastaveni` pro `uctenka.eic` (beze změny labelů) |
| `Uzaverka` | `vlozit`, `posledni`, `seznam` (stránkování podle `id`), `podleId` |
| `Export` | `vlozit`, `vlozenoId`, `doplnitOtisk` (`WHERE id = ? AND otisk_sha256 IS NULL`), `potvrdit` (`WHERE id = ? AND potvrzeno IS NULL AND otisk_sha256 IS NOT NULL`), `podleId`, `rocni` (všechny záznamy roku), `posledniPotvrzenyUplny` |

Ukázka (normativní je chování, ne přesný text):

```sql
-- Uzávěrka: součty v rozsahu id (PK), v téže zápisové transakci jako vlozit
souhrnRozsahu:
SELECT count(CASE WHEN typ = 'PRODEJ' THEN 1 END) AS pocet_prodeju,
       count(CASE WHEN typ = 'STORNO' THEN 1 END) AS pocet_storen,
       coalesce(sum(CASE WHEN typ = 'PRODEJ' THEN castka_hotove END), 0) AS prodej_hotove,
       coalesce(sum(CASE WHEN typ = 'PRODEJ' THEN castka_qr END), 0) AS prodej_qr,
       coalesce(sum(CASE WHEN typ = 'STORNO' THEN castka_hotove END), 0) AS storno_hotove,
       coalesce(sum(CASE WHEN typ = 'STORNO' THEN castka_qr END), 0) AS storno_prevod,
       coalesce(sum(CASE WHEN typ = 'STORNO' AND duvod_bez_vazby IS NOT NULL THEN celk_trzba END), 0) AS vratky_bez_vazby,
       count(CASE WHEN stav_eet = 'POTVRZENA' THEN 1 END) AS eet_potvrzeno,
       count(CASE WHEN stav_eet = 'CEKA' THEN 1 END) AS eet_ceka,
       count(CASE WHEN stav_eet = 'ODMITNUTA' THEN 1 END) AS eet_odmitnuto,
       min(dat_trzby) AS cas_od, max(dat_trzby) AS cas_do
FROM trzba WHERE id > :po AND id <= :do;

-- Roční mazání, N11: storna z pozdějšího roku k prodejům roku :rok (trzba_vazba_nemenna ověří audit a id ≤ n)
prevestStornaRoku:
UPDATE trzba SET puvodni_trzba_id = NULL, duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY'
WHERE typ = 'STORNO'
  AND puvodni_trzba_id IN (SELECT t.id FROM trzba t JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis WHERE c.rok = :rok)
  AND porad_cis NOT IN (SELECT porad_cis FROM cislo_dokladu WHERE rok = :rok);

smazatTrzbyRoku:
DELETE FROM trzba WHERE porad_cis IN (SELECT porad_cis FROM cislo_dokladu WHERE rok = :rok);
```

### 3.11 Postup změny schématu

1. Upravit `.sq` (komentáře jen nad příkazy, S2; `new.`/`old.` malými písmeny).
2. Smazat `core/src/commonMain/sqldelight/databases/1.db` a samostatně spustit `:core:generateCommonMainPokladnaDbSchema` (`16` kap. 8).
3. `:core:verifySqlDelightMigration`, `tools/ci/kontrola-sql.sh --samotest && tools/ci/kontrola-sql.sh`.
4. Zlatý seznam `SchemaSnimekTest`: +4 tabulky, +2 indexy (`predvolba_poradi`, `export_dat_rok`) a autoindex `UNIQUE (trzba_id, poradi)` ve `vydana_uctenka`, +18 triggerů; změněné `prodejce` (CHECK), `polozka`, `rezervace_polozka`, `polozka_nemenna`, `db_info_instalace_audit` a čtyři stráže mazání. Všechny nové triggery jsou `BEFORE` a jen `SELECT RAISE` (výjimka `db_info_instalace_spotreba` beze změny).
5. Fixture a testy, které dnes spoléhají na nepodmíněné stráže nebo volný `ROCNI_MAZANI` (`StornoSchemaTest` N11, `KaskadyTest`, `CiziKliceTest`, `CiselnaRadaSchemaTest` „nemazat v každém stavu“), přepsat na skutečnou cestu: export + audit. Fixture prodejce (`KonfiguraceSchemaTest`, IBAN dřív 15–34 znaků) upravit na limity kap. 3.4a.
6. Testy na JVM, iOS simulátoru a Androidu 12 (API 31, SQLite 3.32) – kvůli `strftime`, `x'00'` a poddotazům s `JOIN` v triggerech.

---

## 4. `core/predvolby`

```kotlin
@JvmInline value class PredvolbaId(val hodnota: Long)
class Predvolba internal constructor(val id: PredvolbaId, val nazev: String, val cena: Halere, val poradi: Int, val aktivni: Boolean)
data class NovaPredvolba(val nazev: String, val cena: Halere)

sealed interface PredvolbyVysledek<out T> {
    data class Ok<T>(val hodnota: T) : PredvolbyVysledek<T>
    data class NeplatnyVstup(val pole: List<String>) : PredvolbyVysledek<Nothing>   // "nazev", "cena"
    data object PrilisMnoho : PredvolbyVysledek<Nothing>                            // > 200 aktivních [D]
    data object Neexistuje : PredvolbyVysledek<Nothing>
    data object JenOvereni : PredvolbyVysledek<Nothing>                             // zápis v JEN_OVERENI
    data class DbNedostupna(val zdravi: ZdraviDb) : PredvolbyVysledek<Nothing>
    data class Chyba(val typ: String) : PredvolbyVysledek<Nothing>                  // jen simpleName
}

interface Predvolby {
    val aktivni: Flow<List<Predvolba>>                       // prodejní obrazovka; NotifikaceDb
    suspend fun vsechny(): PredvolbyVysledek<List<Predvolba>> // vč. archivovaných
    suspend fun pridej(p: NovaPredvolba): PredvolbyVysledek<Predvolba>
    suspend fun uprav(id: PredvolbaId, p: NovaPredvolba): PredvolbyVysledek<Predvolba>   // jen aktivní
    suspend fun archivuj(id: PredvolbaId): PredvolbyVysledek<Unit>   // UI „Odebrat“
    suspend fun obnov(id: PredvolbaId): PredvolbyVysledek<Unit>
    suspend fun serad(poradi: List<PredvolbaId>): PredvolbyVysledek<Unit>   // jedna transakce
}

// Změna v prodeji (5a): NovaPolozka dostane nepovinnou vazbu, výchozí null (zpětně kompatibilní)
data class NovaPolozka(val nazev: String, val mnozstviTisicin: Long, val cenaJednotkova: Halere, val cenaCelkem: Halere,
                       val predvolba: PredvolbaId? = null)
```

- **Validace** názvu sdílí `ValidaceProdeje` (ořez, 1–100 znaků, bez řídicích znaků a Unicode Cf). Cena 1…9 999 999 999 hal.
- **Úprava ceny** nemění historii, položka nese snímek. Archivovaná předvolba zmizí z prodeje. Košík, který ji už obsahuje, prodej dokončí (FK trvá).
- **`PokladnaCore.predvolby`** je nová aditivní vlastnost (`16` 3.3).
- **Záloha:** ano (kap. 11).

---

## 5. `core/vydani` – evidence vydané účtenky

Převzato z `34` kap. 9.2. Port `EvidenceUctenek` a `UctenkyService` definuje `34` v `core/uctenka`, `35` dodá **implementaci nad DB** `core/vydani/EvidenceUctenekDb.kt` a spustí nad ní abstraktní `EvidenceUctenekKontrakt` (`core/commonTest`).

- **Co se ukládá:** tržba (kořen řetězce nápravy), pořadí, kanál, čas a popis sortimentu jen u prvního vydání. Žádný snímek prodejce, stavu EET, PDF, IBAN ani e-mailu [U2].
- **Kopie [U3]:** „KOPIE“ = existuje dřívější vydání PDF, TISK nebo EMAIL. DISPLEJ se zaznamená, ale kopii nezakládá. Neukládá se, odvozuje se v transakci.
- **`zaznamenejVydani`** = jedna zápisová transakce (`ZapisDb.zapis`, `brana.operace`) podle `34` 9.2 body 1–7. Porušení `UNIQUE`/`vydana_uctenka_poradi` → `Soubeh`; selhání `vydana_uctenka_popis_*` → `ChybiPopis` (pojistka, port to ověří dřív). Kdy volat (před výstupem, nebo po něm) určuje `UctenkyService` v `34` – viz připomínka P4, kap. 10.
- **`nacti`** jen čte (náhled, nouzové vydání [U17]).
- **Údaje EET z tržby** (EIČ, EJ, `id_pokl`, stav, POK) – nikdy z aktuální konfigurace. `vsPlatby` z auditu `QR_PO_RESTARTU` (`udalost` se nemaže, [Q5 A], takže VS zůstane dohledatelný i po smazání roku propadlého čísla).
- **E-mail zákazníka se nikdy neukládá** (`06` 9). `EMAIL` je jen kanál (v1.x).
- Připomínky k tvaru a portu: kap. 10.

---

## 6. Uzávěrka (`core/uzaverka`)

### 6.1 Pojmy

- **Přehled** (`prehled(od, doExkl)`): čtení součtů za libovolné období podle `dat_trzby`, nic nezapisuje. Dnešek, včerejšek, měsíc. Hranice dne `Europe/Prague` počítá core (`uzaverka/DenPraha`, z `PragueTime`).
- **Uzávěrka** (`uzavri`): neměnný záznam směny **od poslední uzávěrky do teď** podle `trzba.id` [Q2 A]. Rozsah se nepřekrývá a nemá mezery bez ohledu na hodiny telefonu. Zapomenutá uzávěrka pokryje více dní (UI ukáže `cas_od`–`cas_do`).

### 6.2 Výpočet

| Údaj | Výpočet |
|---|---|
| rozsah | `trzba_po` = `trzba_do` poslední uzávěrky (0), `trzba_do` = `max(trzba.id)` v transakci (nebo `trzba_po`, když tržby po smazání roku chybí) |
| prodeje / storna | počty podle `typ` v rozsahu |
| hotovost | `prodej_hotove` + `storno_hotove` = Σ `castka_hotove`. Zaokrouhlení i spropitné už jsou v `castka_hotove` (`celk_trzba` = skutečně přijatá částka, `25` 5.1); hotovostní část kombinované platby je v celých Kč |
| QR / převod | `prodej_qr` = Σ `castka_qr` prodejů; `storno_prevod` = Σ `castka_qr` storen (`ZpusobVraceni.PREVOD`) |
| vratky bez vazby | Σ `celk_trzba` storen s `duvod_bez_vazby` (`16` O10: samostatný řádek) |
| propadlá čísla | `PROPADLO` s `uzavren` ≥ `vytvoreno` předchozí uzávěrky [D] (informativní) |
| EET v rozsahu | počty `POTVRZENA` / `CEKA` / `ODMITNUTA` v okamžiku uzávěrky (snímek) |
| fronta | `fronta_ceka`, `fronta_odmitnuto` v celé DB; `fronta_blokace` = kódy `StavFronty.blokace` |
| hotovost v pokladně | `hotovost_pocatek` (výchozí návrh = `hotovost_konec` předchozí uzávěrky) a `hotovost_konec` zadá obsluha, obojí nepovinné. Očekávaný stav = počátek + hotovost, rozdíl = konec − očekávaný (počítá se, neukládá) |

Karty v1 nejsou (`06` 4.3). Spropitné a zaokrouhlení se v uzávěrce neukládají zvlášť [D]. Syntetické položky se poznají podle názvu (`ValidaceProdeje.SPROPITNE`/`ZAOKROUHLENI`). Spolehlivé to je až s `34` U10 (obsluha tyto názvy nesmí použít), pak je smí UI dopočítat živě. Jinak `polozka.druh` (`ADD COLUMN`).

### 6.3 Co uzávěrka uzamyká [Q1]

| Co | Varianta A (doporučeno) | B | C |
|---|---|---|---|
| storno tržby z uzavřené směny | **povoleno** (nová tržba s dnešním `dat_trzby` patří do další směny; EET a vratku nesmí nic blokovat) | povoleno | povoleno |
| stav EET, doslání, znovuzařazení | **nikdy nezamčeno** | nezamčeno | nezamčeno |
| oprava způsobu platby | jen s auditem `OPRAVA_PLATBY`, jen před uzávěrkou a před ročním exportem (`trzba_platba_oprava`) | ve v1 vůbec (týž vyměnitelný trigger s `WHEN 1`) | kdykoli s auditem, UI ukáže „změněno po uzávěrce“ |
| uzávěrka samotná | neměnná, nesmazatelná, navazující | totéž | totéž |

**Důvod A:** opravit omyl obsluhy („Hotově“ místo QR) bez dvou zbytečných zpráv EET (storno a nový prodej). Uzavřená směna přitom zůstane konzistentní se svým snímkem. Rozpad platby není v Datech, EET se nemění.

### 6.4 Stavy, přechody a chyby

- **Navrh → uzavri:** `navrh()` spustí `fronta.zpracuj(UZAVERKA, limit = 10 s)` (`respektujeBackoff`, `28` 2.1), pak vrátí souhrn, seznam nepotvrzených tržeb rozsahu (nejvýš 50) a `StavFronty`.
- `uzavri(navrh, …)` v **jedné zápisové transakci** přepočítá rozsah a součty z DB. Je-li `trzba_do` jiné než v návrhu (mezitím prodej), vrátí `Neaktualni` a UI načte návrh znovu. Zapsaný řádek je tak vždy spočítaný z DB v téže transakci („Uzávěrka sedí se součtem tržeb“, `06` 17).
- **Otevřená QR rezervace** → `OtevrenaRezervace(porad)`: UI vyzve dokončit nebo zrušit. Číslo by jinak propadlo mimo každou uzávěrku.
- Prázdná uzávěrka (žádná tržba od minulé) je povolená [D], slouží k uzavření hotovosti.
- PLAYGROUND ano, `JEN_OVERENI` → `JenOvereni`. PIN se nevyžaduje [D].

```kotlin
class SouhrnTrzeb internal constructor(
    val pocetProdeju: Int, val pocetStoren: Int,
    val prodejHotove: Halere, val prodejQr: Halere, val stornoHotove: Halere, val stornoPrevod: Halere,
    val vratkyBezVazby: Halere, val pocetPropadlych: Int,
    val eetPotvrzeno: Int, val eetCeka: Int, val eetOdmitnuto: Int, val casOd: Long?, val casDo: Long?,
) { val hotoveCelkem: Halere; val prevodCelkem: Halere; val celkem: Halere }

class TrzbaKratce internal constructor(val id: TrzbaId, val poradCis: String, val datTrzby: Long, val celkem: Halere, val stav: StavEet)
class NavrhUzaverky internal constructor(internal val trzbaPo: Long, internal val trzbaDo: Long, val souhrn: SouhrnTrzeb,
    val nepotvrzene: List<TrzbaKratce>, val fronta: StavFronty, val navrhPocatku: Halere?)
class Uzaverka internal constructor(val id: Long, val vytvoreno: Long, val souhrn: SouhrnTrzeb, val frontaCeka: Int,
    val frontaOdmitnuto: Int, val blokace: Set<Blokace>, val hotovostPocatek: Halere?, val hotovostKonec: Halere?) {
    val rozdilHotovosti: Halere?   // konec − (počátek + hotoveCelkem), null bez obou zadání
}

sealed interface UzaverkaVysledek<out T> {
    data class Ok<T>(val hodnota: T) : UzaverkaVysledek<T>
    data class OtevrenaRezervace(val poradCis: String) : UzaverkaVysledek<Nothing>
    data object Neaktualni : UzaverkaVysledek<Nothing>
    data class NeplatnyVstup(val pole: List<String>) : UzaverkaVysledek<Nothing>
    data object JenOvereni : UzaverkaVysledek<Nothing>
    data class DbNedostupna(val zdravi: ZdraviDb) : UzaverkaVysledek<Nothing>
    data class Chyba(val typ: String) : UzaverkaVysledek<Nothing>
}

interface Uzaverky {
    suspend fun prehled(od: Long, doExkl: Long): UzaverkaVysledek<SouhrnTrzeb>
    suspend fun prehledDne(ted: Long): UzaverkaVysledek<SouhrnTrzeb>          // den v Europe/Prague
    suspend fun navrh(limitDoslani: Duration = 10.seconds): UzaverkaVysledek<NavrhUzaverky>
    suspend fun uzavri(navrh: NavrhUzaverky, hotovostPocatek: Halere?, hotovostKonec: Halere?): UzaverkaVysledek<Uzaverka>
    suspend fun seznam(predId: Long? = null, limit: Int = 50): UzaverkaVysledek<List<Uzaverka>>
}

// [Q1 A] oprava způsobu platby (prodej/, Z20): audit OPRAVA_PLATBY a UPDATE v jedné transakci, audit první
// ProdejService.opravZpusobPlatby(id: TrzbaId, castHotove: Halere): ProdejVysledek<Unit>
//   → StornoNelze-like výsledky: Uzavreno (uzávěrka/export), NeplatnyVstup (rozpad), Neexistuje
```

Oprava platby: jen `0 ≤ castHotove ≤ celk_trzba` u prodeje a symetricky u storna. Zaokrouhlení se neopravuje: položka „Zaokrouhlení“ zůstane a UI na to upozorní [D].

---

## 7. Export CSV (`core/export`)

### 7.1 Druhy

| Export | Rozsah | Záznam v DB |
|---|---|---|
| **roční** | všechna čísla dokladů roku Y (podle `cislo_dokladu.rok`) + události roku | `export_dat` (úplný/neúplný, otisk, potvrzení) |
| průběžný (filtr období) | čísla s `pridelen` v `[od, doExkl)` | ne |
| uzávěrky | záznamy `uzaverka` v období | ne |

### 7.2 Formát [Q3 A]

- **Jeden soubor, jeden řádek na číslo dokladu** v pořadí logické řady (`rok`, `z`, `poradi`). Řádky přechodů Z, konců řad a potvrzení času jsou vložené na své místo. Sloupec `typ_radku` umožní filtr v Excelu.
- UTF-8 s BOM (`EF BB BF`), oddělovač `;`, konec řádku CRLF, první řádek = názvy sloupců (ASCII, `snake_case`).
- **Textová pole vždy v uvozovkách**, vnitřní `"` zdvojené. Číselná a časová pole bez uvozovek.
- **Částky:** haléře → `-?[0-9]+,[0-9]{2}` (desetinná čárka, bez oddělovače tisíců), formátovač jediný a pole kontroluje regex.
- **Čas:** `yyyy-MM-dd HH:mm:ss` v `Europe/Prague` (Excel ho čte jako datum a čas). Sloupec `dat_trzby_eet` nese **přesně** hodnotu atributu `dat_trzby` z uložených Dat (ISO s offsetem), kvůli porovnání s DIS+ (`12` fáze 6).
- **Výčty** jako text. Seznamy kódů oddělené `|`, ne čárkou (Excel by „1,6“ četl jako číslo).
- **Verze formátu** `1`: v metadatech (řádek `EXPORT`) a v názvu souboru. Nové sloupce jen na konec se zvýšením verze. Čtenář se řídí názvy sloupců.
- **Název souboru:** `pokladna_<PROD|TEST>_<rok>_e<id>_v1.csv`, průběžný `pokladna_<PROD|TEST>_<od>_<do>_v1.csv`. Bez EIČ a jména.

### 7.3 Sloupce (verze 1)

| # | Sloupec | Typ | `CISLO` | Ostatní řádky |
|---|---|---|---|---|
| 1 | `typ_radku` | text | `CISLO` | `EXPORT`, `PRECHOD_Z`, `KONCE_RAD`, `POTVRZENI_CASU` |
| 2–5 | `porad_cis`, `rok`, `z`, `poradi` | text, čísla | číslo dokladu (= VS) | `PRECHOD_Z`: `rok`, `z` = nové Z |
| 6–7 | `stav_cisla`, `ucel` | text | `POUZITO`/`PROPADLO`/`REZERVOVANO`; `HOTOVE`/`QR`/`STORNO` | – |
| 8–9 | `pridelen`, `uzavren` | čas | | – |
| 10–12 | `duvod_propadnuti`, `qr_po_restartu`, `zaevidovano_jako` | text, 0/1, text | jen `PROPADLO` (`25` 0.9) | – |
| 13–14 | `rezervace_qr_kc`, `rezervace_celkem_kc` | částka | jen QR (i propadlé) | – |
| 15–17 | `typ_trzby`, `dat_trzby`, `dat_trzby_eet` | text, čas, text | jen s tržbou | – |
| 18–20 | `celk_trzba_kc`, `hotove_kc`, `prevod_kc` | částka | | – |
| 21–23 | `eic_popl`, `id_jednotky`, `id_pokl` | text, číslo, text | z tržby (šestice párování FS) | – |
| 24–27 | `stav_eet`, `pok`, `dat_prij`, `prijeti_po_s` | text, text, čas, číslo | `prijeti_po_s` = `dat_prij − dat_trzby` (`29` kap. 11, bz 6) | – |
| 28–31 | `odchylka_casu_s`, `pocet_pokusu`, `posledni_vysledek`, `varovani_fs` | číslo, číslo, text, text | odchylka z prvního zaslání; pokusy bez `LOKALNI_CHYBA`; např. `ODMITNUTO:6`, `NEDORUCENO:TIMEOUT`; kódy varování `1|6` | – |
| 32–33 | `puvodni_porad_cis`, `duvod_bez_vazby` | text | storno | – |
| 34 | `polozky` | text | `Med 500 g 2 × 180,00 = 360,00 \| Propolis 1 × 90,00 = 90,00` | – |
| 35–40 | `cas_udalosti`, `z_puvodni`, `konec_stare_rady`, `prvni_nove_rady`, `duvod_udalosti`, `neuplne` | čas, číslo, text, text, text, 0/1 | – | `PRECHOD_Z`, `KONCE_RAD`, `POTVRZENI_CASU` |
| 41 | `info` | text | – | `EXPORT`: metadata `klic=hodnota;…`; `KONCE_RAD`: `rady=…`; `POTVRZENI_CASU`: `duvod=…` |

**Doklad logické řady** (`26` D6, `25` 7, 8, 0.9):

- **Každé číslo roku přesně jednou**, včetně propadlých (čas, částka rezervace, důvod, vazba na zaevidování po restartu). Mezera v `poradi` mimo `PROPADLO` nevzniká (invariant `count = posledni`); export to při generování ověří (jinak chyba `NekonzistentniRada`, fail-closed).
- **`PRECHOD_Z`** z auditů `ROZHODNUTI_ZARIZENI`/`KLON_INSTALACE`/`RESTART_RADY`/`ZMENA_POKLADNY` s `;z=<a>-><b>` (a ≠ b) nebo `prvni;z=-><b>`:
  - `cas_udalosti`, `z_puvodni` = a, `z` = b;
  - `konec_stare_rady` = `;konec=`;
  - `prvni_nove_rady` se dopočte z `cislo_dokladu`: nejnižší číslo Z = b s `pridelen` ≥ čas přechodu (prázdné, pokud vznikne až v dalším roce);
  - `duvod_udalosti` = `<typ>/<duvod|volba>`.

  Řádek se řadí před první číslo nové řady.
- **`KONCE_RAD`** ze `ZMENA_POKLADNY konce;rady=…[;neuplna=1]` (`25` kap. 0.9, rozhodnutí 5b Q8 A): `info` = seznam, `neuplne`.
- **`POTVRZENI_CASU`** z `NEVEROHODNY_CAS potvrzeno;…` (`29` kap. 11: tržby pod potvrzenou odchylkou dohledatelné): `cas_udalosti`, `duvod_udalosti`.
- Detaily auditu se **nikdy nevypisují surově**: parser čte jen klíče z allowlistu (čísla, výčty, ověřený `porad`).

### 7.4 Ukázka (výřez sloupců; soubor začíná BOM, řádky končí CRLF)

```
typ_radku;porad_cis;rok;z;poradi;stav_cisla;ucel;…;typ_trzby;dat_trzby;dat_trzby_eet;celk_trzba_kc;hotove_kc;prevod_kc;…;stav_eet;pok;…;z_puvodni;konec_stare_rady;prvni_nove_rady;duvod_udalosti;…;info
"EXPORT";;;;;;;…;;;;;;;…;;;…;;;;;…;"format=pokladna-export;verze=1;export=7;prostredi=PRODUKCE;rok=2027;uplny=1;vytvoreno=2028-01-05 10:12:00;trzba_max=5321;udalost_max=880"
"CISLO";"2710000001";2027;1;1;"POUZITO";"HOTOVE";…;"PRODEJ";2027-01-02 09:14:03;"2027-01-02T09:14:03+01:00";450,00;450,00;0,00;…;"POTVRZENA";"987a6be5-…-02";…;;;;;…;
"CISLO";"2710000002";2027;1;2;"PROPADLO";"QR";…;;;;;;;…;;;…;;;;;…;
"PRECHOD_Z";;2027;3;;;;…;;;;;;;…;;;…;1;"2710004711";"2730000001";"KLON_INSTALACE/NOVE_Z";…;
"CISLO";"2730000001";2027;3;1;"POUZITO";"STORNO";…;"STORNO";2027-03-02 08:05:11;"2027-03-02T08:05:11+01:00";-24,00;-24,00;0,00;…;"CEKA";;…;;;;;…;
```

### 7.5 Neutralizace a kódování (CSV injection)

- **Každé textové pole** projde `CsvPole.Text`:
  - je-li prvním znakem (i po úvodních mezerách) `=`, `+`, `-`, `@`, TAB, CR nebo LF, dostane prefix `'`;
  - řídicí znaky U+0000–U+001F a U+007F se nahradí mezerou;
  - Unicode Cf (bidi U+202A–E, U+2066–9, U+200B–F) se odstraní;
  - pak uvozovky a zdvojení `"`.
- **Číselná a časová pole** vznikají jen ve formátovačích (`CsvPole.Castka`, `Cislo`, `Cas`) s kontrolou regexem. Záporná částka `-24,00` je číslo, ne vzorec, a neutralizaci nepodléhá. Pole jiného druhu se do řádku vložit nedá (typ v API).
- **Nedůvěryhodný text v exportu** jsou jen názvy položek a `id_pokl`/`puvodni_porad_cis` (znaky XSD, mohou začínat `-`). Text chyb a varování FS se nevypisuje, jen kódy.

### 7.6 Úplnost, determinismus, otisk

- **Úplný roční export** (`uplny = 1`, trigger `export_dat_vznik`):
  - rok skončil (`rok < rok(vytvoreno)` v Praze);
  - žádné `REZERVOVANO`;
  - všechny tržby roku `POTVRZENA` s `id ≤ trzba_max`;
  - počty čísel a tržeb sedí.

  Jinak vznikne **neúplný** (informativní, nelze podle něj mazat).
- **Postup** (bez dlouhé zápisové transakce):
  1. `zalozRocni(rok)`: zápisová transakce přečte maxima a počty a vloží `export_dat` (bez otisku). Trigger ověří úplnost.
  2. `zapisRocni(id, cil)`: čtení po stránkách (500 čísel, klíč `(zarizeni, poradi)`), jen `trzba.id ≤ trzba_max` a `udalost.id ≤ udalost_max`. U úplného exportu jsou všechny čtené řádky konečné (`POTVRZENA` je konečná, ukončené pokusy a uzavřená čísla neměnné, rozpad platby zamčený `trzba_platba_oprava`), takže obsah = stav v kroku 1 bez čtecí transakce. Metadata nesou uložené `vytvoreno` a `id`.
  3. Otisk SHA-256 bajtů souboru se doplní při prvním zápisu. Každý další zápis (ztracený soubor) musí dát **týž otisk**, jinak `NekonzistentniExport` (chyba programu nebo poškozená DB).
- **Neúplný a průběžný export** není snímek: stav EET odpovídá okamžiku čtení stránky [D].
- **Paměť:** soubor vzniká v paměti a hashuje se jednorázově (`eet` `Sha256`, bez změny `eet`). Roční vzorek 50 000 tržeb ≈ 15 MB. Nad 64 MiB → `PrilisVelky` [D]. Měřit (`MereniExportuTest`).
- **Potvrzení [Q4 A]:** po uložení nebo sdílení UI zobrazí název, počet řádků a otisk a obsluha výslovně potvrdí „Soubor je uložen mimo telefon“ → `potvrd(id)`. Až potom se export počítá pro připomenutí i mazání.

### 7.7 API

```kotlin
/** Cíl zápisu; implementuje shared (FileKit, systémový výběr umístění nebo sdílení). core soubory nepíše (Z12/Z12b). */
fun interface CilExportu { fun zapis(bajty: ByteArray, od: Int, delka: Int) }

enum class PrekazkaMazani { ROK_NEUKONCEN, NEJDE_O_NEJSTARSI_ROK, CHYBI_POZDEJSI_ROK, NEPOTVRZENE_TRZBY,
    OTEVRENA_REZERVACE, QR_PO_RESTARTU, BEZ_UPLNEHO_EXPORTU, EXPORT_NEPOTVRZEN, EXPORT_NEAKTUALNI,
    STORNO_K_POZDEJSIMU_PRODEJI, POSLEDNI_CISLO_DB }
class ExportInfo internal constructor(val id: Long, val rok: Int, val uplny: Boolean, val vytvoreno: Long,
    val potvrzeno: Long?, val otisk: String?, val nazevSouboru: String, val pocetTrzeb: Int, val pocetCisel: Int)
class RokEvidence internal constructor(val rok: Int, val pocetCisel: Int, val pocetTrzeb: Int, val nepotvrzene: Int,
    val exporty: List<ExportInfo>, val prekazky: Set<PrekazkaMazani>) { val lzeSmazat: Boolean get() = prekazky.isEmpty() }

sealed interface ExportVysledek<out T> {
    data class Ok<T>(val hodnota: T) : ExportVysledek<T>
    data object Neexistuje : ExportVysledek<Nothing>
    data object NeplatneObdobi : ExportVysledek<Nothing>
    data object PrilisVelky : ExportVysledek<Nothing>
    data object NekonzistentniExport : ExportVysledek<Nothing>      // jiný otisk u úplného exportu
    data class NekonzistentniRada(val rok: Int, val z: Int) : ExportVysledek<Nothing>
    data object ChybaZapisu : ExportVysledek<Nothing>               // výjimka z CilExportu (jen simpleName do logu)
    data object JenOvereni : ExportVysledek<Nothing>
    data class DbNedostupna(val zdravi: ZdraviDb) : ExportVysledek<Nothing>
    data class Chyba(val typ: String) : ExportVysledek<Nothing>
}

interface Export {
    suspend fun roky(): ExportVysledek<List<RokEvidence>>
    suspend fun zalozRocni(rok: Int): ExportVysledek<ExportInfo>
    suspend fun zapisRocni(id: Long, cil: CilExportu): ExportVysledek<ExportInfo>
    suspend fun potvrd(id: Long): ExportVysledek<ExportInfo>
    suspend fun zapisObdobi(od: Long, doExkl: Long, cil: CilExportu): ExportVysledek<Unit>
    suspend fun zapisUzaverky(od: Long?, doExkl: Long?, cil: CilExportu): ExportVysledek<Unit>
}
```

- **CSV uzávěrek:** řádek na uzávěrku, sloupce podle tabulky `uzaverka` + `hotove_celkem_kc`, `prevod_celkem_kc`, `celkem_kc`, `rozdil_hotovosti_kc`. Stejná pravidla formátu.
- **`shared`:** zápis souboru jen v jednom souboru na přesné cestě (výjimka Z12b, vzor `ExportLogu.kt`). Dočasnou kopii pro sdílení po sdílení smaže. Bez `UIFileSharingEnabled`, jen systémový výběr nebo sdílení (`13` bod 24 obdobně).
- **Prostředí:** PLAYGROUND exportuje s `prostredi=PLAYGROUND` a `TEST` v názvu souboru; `JEN_OVERENI` nikdy (`16` O12).

---

## 8. Roční mazání (`core/export/RocniMazani.kt`)

### 8.1 Podmínky (aplikace i triggery)

Rok Y se smaže **celý** (`16` O10/N11: řada a čísla celá), jen když:

1. Y < `rok(ted)` (aplikace) a Y < rok(čas auditu) (trigger);
2. Y je **nejstarší rok** v `ciselna_rada` (mazání vzestupně: smazání pozdějšího roku by odebralo storna k prodejům staršího roku a uvolnilo limit storen);
3. existuje **pozdější rok** v `ciselna_rada`. Tím `max(rowid)` čísel patří pozdějšímu roku, detekce restartu řady (jen roky ≥ aktuální, `DetekceZarizeni.porovnejRadu`) mazání nevidí a „aktuální rok“ potvrzuje i DB, nejen hodiny (`16` N12);
4. všechny tržby Y `POTVRZENA`, žádné `REZERVOVANO`, žádná nevyřízená QR zaplacená před restartem řady (`25` 0.9);
5. existuje **potvrzený úplný export** Y, jehož `trzba_max`, počet čísel a počet tržeb odpovídají stavu DB (jinak nový export);
6. obsluha výslovně potvrdí v UI (rok, počty, datum a otisk exportu, upozornění na daňové lhůty uchování dokladů) za PINem (vynucuje `shared`).

**Nepotvrzené a odmítnuté tržby se nemažou nikdy** a drží svůj rok i všechny pozdější. Kódy 3 a 6 se stejnými Daty neprojdou, proto rok s takovou tržbou čeká na nápravu R17/D1 (rozhodnutí autora).

### 8.2 Algoritmus (jedna zápisová transakce, `NonCancellable`)

```kotlin
suspend fun smaz(navrh: NavrhMazani): MazaniVysledek<SmazanyRok> = transakce {   // ZapisDb.zapis, brana.operace
    val p = prekazky(navrh.rok)                                   // kap. 8.1 znovu v transakci
    if (p.isNotEmpty()) return Odmitnuto(p)
    val e = exportQueries.posledniPotvrzenyUplny(navrh.rok) ?: return Odmitnuto(setOf(BEZ_UPLNEHO_EXPORTU))
    if (e.id != navrh.exportId) return Neaktualni
    udalostQueries.zapsatRocniMazani(cas = ted, detail = "rok=${navrh.rok};trzba_max=${e.trzbaMax}")  // 0) audit PRVNÍ
    val prevedeno = trzbaQueries.prevestStornaRoku(navrh.rok)     // 1) N11, trzba_vazba_nemenna
    ciselnaRadaQueries.smazatRezervaceRoku(navrh.rok)             // 2) rezervace_qr (+ kaskádou rezervace_polozka)
    val t = trzbaQueries.smazatTrzbyRoku(navrh.rok)               // 3) tržby (+ polozka, pokus → varovani, vydana_uctenka)
    val c = ciselnaRadaQueries.smazatCislaRoku(navrh.rok)         // 4) čísla
    ciselnaRadaQueries.smazatRadyRoku(navrh.rok)                  // 5) řady
    check(t == e.pocetTrzeb && c == e.pocetCisel)                 // 6) kontrolní počty, jinak rollback
    check(pocetCiselRoku(navrh.rok) == 0L && !existujeRadaRoku(navrh.rok))
    Interni.Ok(SmazanyRok(navrh.rok, t, c, prevedeno))
}
```

- **Pořadí** podle `16` 4.3 (rezervace → tržby → čísla → řady). Potomci jen kaskádou. FK `trzba.puvodni_trzba_id` (NO ACTION) se kontroluje na konci příkazu, takže prodej se stornem téhož roku jde smazat jedním `DELETE` (ověřeno `KaskadyTest`).
- **Selhání kterékoli stráže** = `SQLITE_CONSTRAINT` → rollback celé transakce → `MazaniVysledek.Odmitnuto(…)` (deterministické, bez opakování).
- **Délka transakce:** prodej a fronta po dobu mazání čekají. Je to vzácná ruční akce mimo prodej, UI během ní prodej vypne. Cíl ≤ 15 s pro 50 000 tržeb na Androidu 12 (`MereniMazaniTest`). Při překročení se rozhodne o dávkách (kap. 13, riziko M2).
- **Po commitu:** přepočet `upozorneni` (připomenutí zmizí), notifikace Flow. Soubor DB se nezmenší (volné stránky se znovu použijí). **`VACUUM` se nespouští** (Z21).
- **Zůstává:** `udalost` celá [Q5 A], `export_dat` (doklad, že rok byl vyvezen a smazán, otisk dál umožní ověřit soubor), `uzaverka` (souhrny přežijí), stavy řady v trezoru (nikdy nemažou podle roku, `24` 2.2).

### 8.3 Invarianty a `rowid`

| Invariant | Zajištění |
|---|---|
| id tržeb, položek, pokusů, událostí se nikdy znovu nepoužije | `AUTOINCREMENT` (`sqlite_sequence`); obnova přenese `sqlite_sequence` (kap. 11) |
| `rowid` čísel se znovu nepoužije (snímek `idC`, `25` 4.5; `qr_po_restartu`) | `cislo_nemazat` nesmaže `max(rowid)` + podmínka 3; `VACUUM` zakázán (Z21; dokumentace SQLite změnu `rowid` tabulek bez `INTEGER PRIMARY KEY` při `VACUUM` připouští); obnova vkládá s explicitním `rowid` |
| `count(cislo_dokladu) = posledni` pro každou zbylou řadu | maže se celá řada i se všemi čísly |
| logická řada smazaného roku je doložitelná | jen s potvrzeným úplným exportem (řádky `CISLO`, `PRECHOD_Z`, `KONCE_RAD`) |
| FS má vše, co se maže | jen `POTVRZENA` |
| storno nepřečerpá prodej | vzestupně; převod N11 počítá do limitu dál (`trzba_bez_vazby`); storno k pozdějšímu prodeji rok zastaví |

**Varianta zvážená a nedoporučená:** stabilní pořadový sloupec `cislo_dokladu.poradi_vlozeni` místo `rowid`. Byl by odolný i proti `VACUUM`, ale mění evidenční tabulku, labely a triggery 5a/5b (`snimekId`, `…CiselPo`, `qr_po_restartu`). Nové tabulky na `rowid` nestaví, takže stačí tři pojistky výše.

```kotlin
class NavrhMazani internal constructor(val rok: Int, internal val exportId: Long, val export: ExportInfo,
    val pocetTrzeb: Int, val pocetCisel: Int, val prevedeStoren: Int)
class SmazanyRok internal constructor(val rok: Int, val trzeb: Int, val cisel: Int, val prevedenoStoren: Int)
sealed interface MazaniVysledek<out T> {
    data class Ok<T>(val hodnota: T) : MazaniVysledek<T>
    data class Odmitnuto(val prekazky: Set<PrekazkaMazani>) : MazaniVysledek<Nothing>   // i ABORT stráže → podle stavu
    data object Neaktualni : MazaniVysledek<Nothing>
    data object JenOvereni : MazaniVysledek<Nothing>
    data class DbNedostupna(val zdravi: ZdraviDb) : MazaniVysledek<Nothing>
    data class Chyba(val typ: String) : MazaniVysledek<Nothing>
}
interface RocniMazani {
    suspend fun navrh(rok: Int): MazaniVysledek<NavrhMazani>
    suspend fun smaz(navrh: NavrhMazani): MazaniVysledek<SmazanyRok>
}
```

---

## 9. Roční připomenutí

- **Trvalé odvozené upozornění** `UpozorneniPriOtevreni.RocniExport(rok, nepotvrzene)` (`16` 3.3). Počítá se při `otevri`, po potvrzení exportu a po mazání, když:
  - PRODUKCE (PLAYGROUND bez připomenutí [D]);
  - existuje rok Y < `rok(ted)` s čísly v DB;
  - pro Y není potvrzený export, který pokrývá všechny jeho tržby (`trzba_max ≥ max(id)` tržeb Y a počty sedí).
- `nepotvrzene` > 0: text „rok 2027 – N tržeb nemá potvrzení FS“. Export jde (neúplný), mazání ne.
- **Odložení:** `potvrd(u)` zapíše do `nastaveni` klíč `pripominka_exportu.<rok>` = čas. Upozornění se znovu ukáže po 14 dnech [D]. Neblokuje nic.
- Mazání se nepřipomíná. Je volitelné, data se smí uchovávat bez omezení (`13` bod 23).

---

## 10. Rozhraní `vydana_uctenka` – převzato z `34`, připomínky k dohodě

**Výchozí stav (přijato):** tabulka, triggery a port podle `34` kap. 9.2 (v2, commit `057f003`); DDL v kap. 3.4, limity prodejce v kap. 3.4a. Port `EvidenceUctenek`, typy `Vydani`, `DokladUctenky`, `VysledekUctenky`, `KanalUctenky` a kontrakt `EvidenceUctenekKontrakt` vlastní `34` (`core/uctenka`, `core/commonTest`). `35` dodá:

```kotlin
// core/vydani/EvidenceUctenekDb.kt (35) – jediné místo vydanaUctenkaQueries.vlozit (Z20)
internal class EvidenceUctenekDb(private val zapis: ZapisDb, private val brana: BranaDb,
                                 private val hodiny: Hodiny) : EvidenceUctenek {
    override suspend fun zaznamenejVydani(trzba: TrzbaId, kanal: KanalUctenky, cas: Long, popis: String?): VysledekUctenky<Vydani>
    override suspend fun nacti(trzba: TrzbaId): VysledekUctenky<Vydani>
}
// core/commonTest: class EvidenceUctenekDbTest : EvidenceUctenekKontrakt() { override fun evidence(): EvidenceUctenek = … TestDb }
// PokladnaCore: val uctenky: UctenkyService (34) nad EvidenceUctenekDb – aditivní vlastnost (16 kap. 3.3)
```

Závislost jen `vydani → uctenka`, `uctenka` nezná `PokladnaDb`.

**Připomínky `35` k dohodě:**

| # | Téma | Připomínka | Návrh |
|---|---|---|---|
| P1 | Roční mazání × kaskáda | `ON DELETE CASCADE` + „DELETE jen kaskádou“ je s kap. 8 **v souladu**: vydání se maže jen se svou tržbou v rámci celého roku. Bod kontraktu „kaskáda při mazání tržby“ ale nad DB nejde vyvolat přímým `DELETE FROM trzba` (odmítne `trzba_nemazat`). | Kaskádu nad DB testuje `35` v `RocniMazaniTest` (export + audit). V kontraktu ji ponechat jen pro fake, nebo přes abstraktní háček `smazRok(…)`, který implementace DB realizuje skutečným ročním mazáním. Doporučeno první. |
| P2 | Řetězec nápravy (`26` D1) × mazání | `trzba_id` = kořen. Kořen zůstane `ODMITNUTA`, takže podle kap. 8.1 by jeho rok **nešel smazat nikdy**. U varianty (b) může kořen ležet v roce Y a článek v Y+1: FK `nahrazuje_trzba_id` (NO ACTION) pak smazání Y zablokuje. | Neřešit teď (`nahrazuje_trzba_id` zatím neexistuje). Požadavek na PR nápravy: nahrazená tržba s `POTVRZENA` posledním článkem se pro mazání počítá jako vyřízená; převod vazby obdobně jako N11; úprava `udalost_rocni_mazani` a `trzba_nemazat`; vydání zůstanou u kořene (kaskáda smaže kořen i vydání, článek zůstane). |
| P3 | O11 / výčty | `kanal` v CHECK tabulky evidence: po zmrazení jde nový kanál přidat jen přestavbou (zakázáno). `EMAIL` už ve výčtu je, nový kanál se nečeká. | Přijmout CHECK. Pravidla popisu (`_popis_prvni`, `_popis_povinny`) jsou vyměnitelná (Z11), pořadí, neměnnost a mazání ne. |
| P4 | Okamžik zápisu | `34` zapisuje **před** sestavením a výstupem (záznam vznikne, jen když jde účtenku sestavit; U17 nouzově bez záznamu). Nepovedený tisk nebo zrušené sdílení PDF tak „spotřebuje“ originál a další výtisk ponese „KOPIE“. | Přijmout tvar `34`. UI po chybě tisku nabídne opakování s upozorněním, že ponese „KOPIE“. Alternativu „zápis po úspěšném výstupu“ zvážit v `34` (jen změna pořadí ve `vydej`, schéma stejné). |
| P5 | NUL a znaky v popisu | `length()` v SQLite končí na NUL. CHECK jen s délkou pustí text s NUL. | V DDL přidána kontrola `instr(CAST(… AS BLOB), x'00') = 0` (kap. 3.4). Ořez, řídicí znaky a Cf hlídá `vydej` (`34` 9.1 bod 1). |
| P6 | IBAN CHECK | `34`: `GLOB 'CZ[0-9]*' AND NOT GLOB '*[^0-9A-Z]*'` pustí písmena za kontrolními číslicemi. CZ IBAN má za `CZ` jen číslice. | `substr(iban, 3) NOT GLOB '*[^0-9]*'` (kap. 3.4a). `Iban.parsuj` beze změny. |
| P7 | Hranice `poradi` | 10 000. vydání neprojde CHECK `poradi BETWEEN 1 AND 9999` → port by vrátil obecnou `Chyba`. | `zaznamenejVydani` ověří `dalsiPoradi ≤ 9999` předem a vrátí `Chyba("PrilisMnohoVydani")`, nebo nový typ v `VysledekUctenky` (rozhodne `34`). |
| P8 | Export CSV | `34` připouští počet vydání v CSV. Vydání přibývají i po ročním exportu, takže by rozbila determinismus a otisk úplného exportu (kap. 7.6). | V úplném ročním exportu počet vydání **ne**; v průběžném exportu nepovinně. |
| P9 | Záloha a obnova | `vydana_uctenka` patří do zálohy (popis sortimentu jinde není). Obnova přehrává po tržbách v pořadí `trzba_id`, `poradi` (projde `vydana_uctenka_poradi`). | Kap. 11 Z1, Z8. |
| P10 | Kontrakt nad DB | Body s řetězcem nápravy nejdou bez `nahrazuje_trzba_id` splnit. Kontrakt potřebuje fixture prodejce, tržeb a nastavení `uctenka.eic` nad skutečnou DB. | Tyto body v `EvidenceUctenekDbTest` vypnout s odkazem na D1. Kontrakt dostane abstraktní fixture (`vlozTrzbu`, `nastavProdejce`, `nastavEic`, `propadlaQrPoRestartu`), aby šel spustit nad fake i DB. |
| P11 | Pořadí PR | Schéma `vydana_uctenka` a CHECKy prodejce jsou v PR A (`35`, před PR 7). Port, fake a kontrakt v PR `34`. Implementace DB v PR B (`35`) po obou. | Shoda s kap. 17. Kdyby PR `34` šel první, DDL v něm být nesmí (jediný schémový PR před PR 7). |
| P12 | `uctenka.eic` | Klíč v `nastaveni`, výchozí 0. `nastaveni` nemá CHECK. | Hodnotu `0`/`1` ověřuje `core` při čtení (jiná hodnota = 0, fail-closed: EIČ se netiskne). |

---

## 11. Požadavky pro zálohu a obnovu

Záloha a obnova se v tomto návrhu **nedělají**. Závazné požadavky pro jejich návrh (`16` 6.6.2, `13` bod 24, R23, R25):

| # | Požadavek |
|---|---|
| Z1 | **Nové tabulky v záloze:** `predvolba` ano; `vydana_uctenka` ano (pořadí, kanál, čas a popis sortimentu, který jinde není); `uzaverka` ano; `export_dat` ano; nastavení `uctenka.eic` s ostatním `nastaveni`. Pořadí přehrání: předvolby před položkami (FK); vydání po tržbách, v pořadí `trzba_id`, `poradi` (`vydana_uctenka_poradi`); uzávěrky v pořadí `id` (trigger hlídá jen navázání, součty se neověřují, proto jdou obnovit i uzávěrky smazaných let); exporty na konci |
| Z2 | **`export_dat` se obnoví s `potvrzeno = NULL`** (INSERT bez otisku → `doplnitOtisk`; potvrzení ne). Podvržená záloha tak nemůže povolit mazání; po obnově je pro mazání nutný nový export |
| Z3 | **Id a `rowid` se zachovají:** explicitní `id` u všech tabulek s `AUTOINCREMENT` a `sqlite_sequence` = max(hodnota zálohy, max id) – smazané id se nesmí znovu použít (`udalost` `trzba=<id>`, `uzaverka.trzba_*`, `export_dat.trzba_max`); `cislo_dokladu` s explicitním `rowid` (snímek `idC`, `25` 4.5) |
| Z4 | **Potvrzení času** (`NEVEROHODNY_CAS potvrzeno;…`) starší než poslední `OBNOVA_ZALOHY` kontrola hodin nebere (pojistka k Z3; po obnově případně nové potvrzení). Změna v `rada/` v PR obnovy |
| Z5 | **H10 (`29` kap. 11):** `pokus_odeslani.odchylka_casu_s` se nepřebírá (`NULL`), jinak by podvržená záloha mohla nepotvrditelně blokovat pravidlem 4. `podpis_overen` se přenáší (`16` 6.6.2, jinak selže `trzba_potvrzeni_podpis`) |
| Z6 | **Alias certifikátu v přesném tvaru** `AliasKlice.pro(prostředí, otisk)` = `eet-pg-`/`eet-prod-` + prvních 16 znaků `otisk_sha256` (`31` kap. 14). Při [Q6 A] to vynutí `certifikat_alias_presny`; obnova navíc znovu parsuje DER a ověří N-4 a shodu otisku s DER. Jinak (Q6 B) kontrola přesného tvaru v kódu obnovy, ne jen prefix `certifikat_prostredi` |
| Z7 | **Instalace:** nová DB vzniká `db_info.vlozit` s novou `instalace`. Kdyby obnova měnila `instalace` UPDATEm, audit `OBNOVA_ZALOHY` musí vzniknout v cílové DB (`cas ≥ db_info.vytvoreno`; při [Q6 A] vynucuje trigger) |
| Z8 | `vydana_uctenka.popis_sortimentu` a údaje `prodejce` ze zálohy jsou nedůvěryhodné: projdou CHECKy (délka, NUL, tvar IBAN) a validací API (řídicí znaky, Cf). IBAN jen přes `Iban.parsuj`, po obnově s jiným IBAN potvrzení účtu obsluhou (`34` kap. 14) |
| Z9 | `uzaverka` a `export_dat` ze zálohy jen přes jejich triggery (žádné obejití); `predvolba` přes CHECK |
| Z10 | DB `JEN_OVERENI` se nezálohuje ani neexportuje, obnova do ní zakázána (`16` O12); manifest nese `rezim` |
| Z11 | Záloha nesmí obsahovat soubory exportu ani dočasné kopie ze sdílení (jsou mimo adresář DB) |
| Z12 | Snímek přes `VACUUM INTO` (`16` 6.6.2): po obnově z něj platí Z3 a Z4 (snímek může mít jiná `rowid`) |

---

## 12. Testovací strategie

Testy v `commonTest` (JVM, iOS simulátor, Android instrumentovaně podle `30`). **Kritické = `tester` opus.**

| Sada | Obsah | Kritické |
|---|---|---|
| `RocniMazaniSchemaTest` | každá podmínka `udalost_rocni_mazani` zvlášť (tvar, kanonické n, ASCII, min rok, chybí pozdější rok, rok neskončil podle `cas`, `REZERVOVANO`, `CEKA`/`ODMITNUTA`, `id > n`, export neúplný / nepotvrzený / jiné `trzba_max` / jiné počty, nevyřízená QR po restartu); stráže `trzba/cislo/rezervace/rada_nemazat` bez auditu, s auditem jiného roku, s auditem, který není poslední, `max(rowid)`, `REZERVOVANO`, storno k pozdějšímu prodeji; `DELETE OR …`/REPLACE stále odmítnuto | **ano** |
| `RocniMazaniTest` | celý tok: export → potvrzení → mazání; kontrolní počty; N11 převod a limit storen po něm (`sumaStoren`); rollback při selhání v kterémkoli kroku (fault injection přes háček po kroku k); vzestupné pořadí; zbylé roky beze změny (SHA-256 obsahu tabulek evidence před a po pro ostatní roky); `udalost` beze změny kromě auditu; připomenutí zmizí | **ano** |
| `ExportRadaTest` | každé číslo roku právě jednou, mezery jen `PROPADLO`; `PRECHOD_Z` (klon, restart, nastavení, první konfigurace) s `konec` a dopočteným `prvni_nove_rady` a umístěním; `KONCE_RAD` s `neuplna`; `POTVRZENI_CASU`; `NekonzistentniRada` při porušeném invariantu; `dat_trzby_eet` = atribut z Dat | **ano** |
| `ExportDeterminismusTest` | úplný export dvakrát → týž otisk i po nových tržbách v dalším roce, nových pokusech jiných tržeb, nových vydáních účtenek; jiný otisk → `NekonzistentniExport`; golden soubor `v1` (bajty včetně BOM a CRLF) | **ano** |
| `CsvTest` | neutralizace (`=`, `+`, `-`, `@`, TAB, CR, LF, úvodní mezery, Cf, řídicí znaky); uvozovky; property test: žádné textové pole po parsování nezačíná znakem vzorce; číselná pole jen podle regexu; nezávislé čtení referenčním parserem (Python `csv`, viz níže) | ano |
| `ExportDatSchemaTest` | vznik jen bez otisku a potvrzení; úplnost; přechody otisk → potvrzení, ne zpět a ne dvakrát; neměnnost; `SET rowid`; nemazat | ano |
| `UzaverkaTest` | navázání; součty proti nezávislému výpočtu z položek tržeb; kombinovaná platba, storno hotově / převodem, vratka bez vazby, zaokrouhlení, spropitné; `Neaktualni` při prodeji mezi návrhem a uzávěrkou; `OtevrenaRezervace`; prázdná; neměnnost a nemazat; `trzba_platba_oprava` (bez auditu, audit jiných hodnot, po uzávěrce, po exportu, storno a EET po uzávěrce projdou) | ano |
| `PredvolbyTest` | CRUD, archivace, obnova, pořadí, limit, `predvolba_nemazat`, FK z položky i rezervace, QR zachová `predvolba_id` | ne |
| `EvidenceUctenekDbTest` | `EvidenceUctenekKontrakt` (`34`) nad skutečnou DB, bez bodů řetězce nápravy (P10); navíc `VydanaUctenkaSchemaTest`: souvislé pořadí, popis jen u prvního vydání, povinný popis u tržby bez položek, NUL, `UPDATE`, `DELETE` mimo kaskádu, `INSERT OR REPLACE`; kaskáda při ročním mazání v `RocniMazaniTest` (P1) | ne |
| Schéma | `SchemaSnimekTest` (zlatý seznam), `Schema1DbJvmTest`, `VycetCheckTest` (`KanalUctenky`), `ZadneReplaceTest` (nové tabulky), `KonfiguraceSchemaTest` (limity prodejce, IBAN `CZ` + 22 číslic), `CertifikatSchemaTest` (alias přesně, Q6), `SchemaDbInfoTest` (OBNOVA_ZALOHY s časem), `kontrola-sql.sh --samotest` (Z15c, Z20, Z21, Z12b) | ano (schéma) |
| Měření (opt-in) | `MereniMazaniTest` a `MereniExportuTest` na ročním (50 000) a pětiletém vzorku: JVM, iOS simulátor, **Android 12 (API 31)** – cíle kap. 8.2 a 7.6 | – |
| Ruční | CSV v českém Excelu (Windows, macOS), LibreOffice, Numbers: diakritika, datum, čísla, záporné částky, neutralizovaná pole (`06` 17) | – |

**Nezávislé ověření [D]:** `tools/export-verify/verify_export.py` (stdlib `csv`, `.venv`). Přečte soubor, ověří BOM, hlavičku `v1`, úplnost řady (čísla bez mezer kromě `PROPADLO`), formát částek a časů a to, že žádné textové pole nezačíná znakem vzorce. Vzor `tools/eet-verify`.

---

## 13. Model hrozeb

| # | Hrozba | Aktiva (`16` 11) | Opatření | Zbytkové riziko |
|---|---|---|---|---|
| H1 | CSV injection v tabulkovém procesoru | A5 | neutralizace všech textových polí, typová pole, property test, ruční test | nový vektor mimo OWASP sadu (např. plnošířkové `＝`) – Excel ho dnes nevyhodnocuje |
| H2 | Únik osobních údajů exportem (EIČ = často RČ, položky) | A5 | minimalizace (bez IBAN, adresy, prodejce, `data_xml`, UUID, textů FS, surového auditu, `instalace`), upozornění jako u zálohy, jen systémový výběr nebo sdílení, dočasná kopie se maže, `PRIVACY.md` | uživatel soubor sdílí dál (jeho odpovědnost) |
| H3 | Chyba kódu (U5) smaže nepotvrzené nebo nevyvezené tržby, část roku, nebo rok mimo pořadí | A2, A4 | stráže nevyměnitelné a fail-closed; audit ověřený proti exportu (počty, `trzba_max`); jen `POTVRZENA`; celý rok v jedné transakci s kontrolními počty | – |
| H4 | Insider (U8) maže, aby skryl prodeje | A2, A4 | mazat jde jen to, co FS už má (`POTVRZENA`) a co je v potvrzeném exportu; propadlá čísla zmizí jen s exportem; `export_dat` s otiskem a audit zůstávají | smazání souboru exportu mimo aplikaci; doklad řady pak chybí (odpovědnost poplatníka) |
| H5 | Podvržená záloha povolí mazání (`export_dat.potvrzeno`) | A2 | Z2: obnova bez potvrzení | – |
| H6 | Úprava souboru exportu po vývozu | A4 | otisk v `export_dat` (i po smazání roku), úplný export jde znovu vygenerovat a porovnat | otisk chrání integritu, ne autenticitu (bez podpisu) |
| H7 | Znovupoužití `rowid` čísel nebo id po mazání či obnově | A4 | `max(rowid)` se nemaže, pozdější rok musí existovat, Z21, Z3, Z4 | `VACUUM INTO` snímek (Z12) |
| H8 | Změna uzávěrky nebo rozpadu platby zpětně | A2 | `uzaverka` neměnná a navazující; oprava platby jen s auditem, před uzávěrkou a exportem | oprava před uzávěrkou je auditovaná, ne zakázaná |
| H9 | Škodlivý popis sortimentu nebo údaje prodejce ze zálohy (podvržený IBAN pro QR) | A5 | Z8; IBAN jen přes `Iban.parsuj`, potvrzení účtu po obnově (`34`) | – |
| H10 | Obří DB → export vyčerpá paměť | A2 | stránkování čtení, limit 64 MiB, měření | – |
| H11 | Export z playgroundu zaměněn za produkční | A6 | `prostredi` v metadatech, `TEST` v názvu, PG bez připomenutí | – |
| H12 | Mazání při posunutých hodinách | A4 | podmínky 1 a 3 (DB musí znát pozdější rok), kontrola hodin pro přidělení čísel | hodiny napřed + prodej v „budoucím“ roce + export + potvrzení (insider; data jsou v exportu) |

---

## 14. Rozhodnutí [D] (drobnosti, zvolena doporučená varianta)

- Mazání v **jedné transakci** (alternativa: dávky s obnovitelným stavem; jen když měření překročí cíl).
- Před mazáním **žádný snímek DB**: kopie je export. Snímek by držel smazaná data dál v zařízení.
- `rowid` čísel zůstává; pojistky kap. 8.3 místo nového sloupce.
- EIČ v každém řádku exportu (šestice párování FS, kontrola v DIS+).
- Časy v exportu `Europe/Prague` bez offsetu + `dat_trzby_eet` z Dat; částky s desetinnou čárkou.
- Seznamy kódů v CSV oddělené `|`.
- Export a mazání v PLAYGROUNDU ano (testy v `debug`), připomenutí ne.
- Uzávěrka: prázdná povolená, bez PINu, propadlá čísla podle času `uzavren`, výchozí počáteční hotovost = konečná z předchozí.
- Spropitné a zaokrouhlení v uzávěrce zvlášť neukládat. Po `34` U10 (vyhrazené názvy doplňku) je identifikace podle názvu spolehlivá, UI je smí dopočítat živě z položek.
- Počet vydaných účtenek v úplném ročním exportu ne (determinismus, P8).
- Index na `polozka.predvolba_id` ne (předvolba se nemaže).
- Limit 200 aktivních předvoleb.
- Připomenutí odložitelné o 14 dní přes `nastaveni`.
- Pokusy v exportu bez `LOKALNI_CHYBA`.
- Bez změny `eet` (jednorázový `Sha256` nad souborem v paměti).
- `tools/export-verify` jako nezávislé ověření exportu.

---

## 15. Otevřené otázky pro autora

| # | Otázka | Varianty |
|---|---|---|
| **Q1** | Co uzávěrka uzamyká a jak opravit způsob platby? | **(A) (doporučeno)** uzávěrka = neměnný snímek; oprava způsobu platby jen s auditem `OPRAVA_PLATBY`, jen před uzávěrkou a ročním exportem; storno a EET nikdy zamčené · (B) oprava ve v1 vůbec (rozpad platby neměnný vyměnitelným triggerem), uzávěrka jen snímek · (C) bez zámku, oprava kdykoli s auditem, UI ukáže „změněno po uzávěrce“ |
| **Q2** | Rozsah uzávěrky? | **(A) (doporučeno)** směnová: od poslední uzávěrky do teď podle `trzba.id` (bez mezer a překryvů, nezávislá na hodinách); denní přehled zvlášť bez zápisu · (B) kalendářní den podle `dat_trzby` |
| **Q3** | Formát exportu? | **(A) (doporučeno)** jeden CSV, řádek na číslo dokladu v pořadí řady + řádky přechodů Z, konců řad a potvrzení času · (B) ZIP s více CSV (tržby, položky, řada, události) – vlastní zápis ZIP v KMP · (C) dva samostatné soubory (tržby, řada) |
| **Q4** | Co je „potvrzený export“ pro mazání? | **(A) (doporučeno)** výslovné potvrzení obsluhy po uložení + otisk v DB (úplný export jde kdykoli znovu vygenerovat a ověřit) · (B) navíc před mazáním ověření souboru zpětným výběrem a porovnáním otisku |
| **Q5** | Mazat při ročním mazání i `udalost`? | **(A) (doporučeno)** nikdy; výjimku v `udalost_append_only_d` nezavádět (mění `16` 4.4) – audit je malý, bez osobních údajů a triggery z něj čtou historii (řez certifikátu, klon, K5, `rokOdl`, QR po restartu) · (B) mazat vybrané typy svázané s rokem (`CISLO_PROPADLO`, `QR_PO_RESTARTU`, `ZASAH_ODMITNUTA` smazaných tržeb) |
| **Q6** | Zpřísnit pro obnovu už v tomto schématu? | **(A) (doporučeno)** ano: nevyměnitelný `certifikat_alias_presny` (přesný alias, `31` kap. 14) a větev `OBNOVA_ZALOHY` v `db_info_instalace_audit` vázaná na čas DB · (B) ne, jen kontrola v kódu obnovy (po PR 7 by šlo trigger už jen přidat) |
| **Q7** | Mazání předvolby použité v položkách? | **(A) (doporučeno)** jen archivace (skrytí z prodeje, obnovitelná), DELETE zakázán triggerem · (B) nepoužitou smazat, použitou archivovat (FK + index `polozka.predvolba_id`) |

Otázky k účtence (snímek vs. aktuální údaje, kanály pro „KOPIE“) rozhoduje `34` (U2/Q7, U3/Q6 tam). `35` je přebírá bez vlastní otázky. Připomínky P1–P12 (kap. 10) jsou technické a k dohodě mezi sessions. Autorovi se předkládá jen P4 (okamžik zápisu), pokud se sessions neshodnou.

---

## 16. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Soubor | Změna |
|---|---|
| `16` kap. 4.1, 4.4 | 4.4 nahradit odkazem na `35` kap. 3; tabulky `predvolba`, `vydana_uctenka`, `uzaverka` + nová `export_dat`; **výjimka v `udalost_append_only_d` se nezavádí** [Q5 A] |
| `16` kap. 4.2, 4.3 | N12: aktuální rok = rok auditu (Praha) + existence pozdějšího roku v DB; stráže mazání podmíněné (D1 platí mimo roční mazání); komentáře `Polozka.sq` a `CiselnaRada.sq` (SET NULL odpadá) |
| `16` kap. 4.5 | labely kap. 3.10 |
| `16` kap. 8 | evidence + `vydana_uctenka`, `uzaverka`, `export_dat`; nové vyměnitelné a nevyměnitelné objekty (kap. 3.9) |
| `16` kap. 3.2, 4.3 (prodejce) | CHECKy prodejce podle `34` kap. 3.2 (kap. 3.4a), klíč `uctenka.eic` v `nastaveni` |
| `16` kap. 9, 11, 13 | testy kap. 12; hrozby H1–H12; O1 uzavírá `34` U2 (aktuální údaje); O16 „validace `ROCNI_MAZANI`“ uzavřít (`udalost_rocni_mazani`) |
| `16` kap. 15 | dotaz 3 (propadlá čísla): doklad = export řady (`35` kap. 7.3); dotaz se neposílá (`26`) |
| `12` fáze 4 | odškrtnout po implementaci; řádek „Snímek `idC`…“ vyřešen kap. 8.3 a 11 (Z3, Z4); schémový PR před PR 7 |
| `00` | řádek `35` v tabulce dokumentů |
| `06` kap. 5.6, 10, 12.1 | uzávěrka směnová a co uzamyká; formát CSV (kap. 7); `VydanaUctenka` podle `34` kap. 9.2, `ExportDat` |
| `13` bod 23 | mazání jen celého roku, vzestupně, s pozdějším rokem v DB, s potvrzeným úplným exportem |
| `17` kap. 7 | roční mazání: storno z pozdějšího roku převedeno (N11), storno k pozdějšímu prodeji rok zastaví |
| `26` D6 | export: řádky `CISLO`, `PRECHOD_Z` (s `prvni_nove_rady`), `KONCE_RAD` |
| `29` kap. 11 | export `odchylka_casu_s`, `prijeti_po_s`, `POTVRZENI_CASU` – splněno návrhem; H10 = `35` Z5 |
| `31` kap. 14 | alias při obnově: trigger `certifikat_alias_presny` [Q6 A] |
| `34` | připomínky P1–P12 (kap. 10): zejména IBAN CHECK (P6), kontrakt bez kaskády nad DB (P1, P10), okamžik zápisu (P4), požadavky na PR nápravy D1 (P2) |
| `30` | sady kap. 12, `tools/export-verify` |
| `11` | kontroly Z15c, Z20, Z21, výjimka Z12b; `MereniMazaniTest`, `MereniExportuTest` |
| `PRIVACY.md` | export CSV obsahuje EIČ (u FO často RČ), položky a stavy EET; uložení jen přes systémový výběr nebo sdílení; e-mail zákazníka se neukládá |

---

## 17. PR, commity, agenti

| PR | Obsah | Agenti | Podmínka |
|---|---|---|---|
| **A `feat/core-schema-v1-faze4`** | kap. 3 včetně `vydana_uctenka` a CHECKů prodejce z `34` (DDL, `1.db`, fixture, zlatý seznam, `kontrola-sql-povoleno.txt`, Z15c/Z20/Z21/Z12b + samotest), schémové testy kap. 12 | `koder` opus (schéma), `tester` opus; `oponent`, `bezpecak`, `kontrolor-eet` (stráže mazání evidence, N11, řada) | **[MERGE] před PR 7** (otisk `sqlite_master`) |
| B `feat/core-predvolby-vydani` | kap. 4; `EvidenceUctenekDb` + `EvidenceUctenekDbTest` nad kontraktem `34` (kap. 5, 10) | `koder` sonnet, `tester` sonnet; `oponent`, `bezpecak` (ukládání dat) | po A a po PR `34` (port, fake, kontrakt) |
| C `feat/core-uzaverka-export` | kap. 6, 7, 8, 9, `tools/export-verify` | `koder` opus (mazání, export řady), `tester` opus (kritické sady); `oponent`, `bezpecak`, `kontrolor-eet` | po A; měření na Androidu 12 |

Commity v A: `feat(core): schéma v1 fáze 4 – předvolby, vydané účtenky, uzávěrka, export` · `feat(core): stráže ročního mazání a audit ROCNI_MAZANI` · `test(core): schéma fáze 4` · `chore(ci): kontrola SQL Z20, Z21`.

---

## Odkazy

- `CLAUDE.md`; `13` body 23, 24; `16` kap. 3.3, 4, 6.3, 6.6.2, 8, 9, 11–13; `25` kap. 2.4, 2.5, 4.5, 5.1, 5.5, 7, 8, 0.9; `26` D1, D5, D6; `28` kap. 2.1, 3.2; `29` kap. 11; `31` kap. 14; `06` kap. 4.1, 5.3, 5.6, 7, 9, 10, 12.1, 17.
- Kód: `core/src/commonMain/sqldelight/cz/ok3nko/pokladna/core/db/{Trzba,Polozka,CiselnaRada,Udalost,Certifikat,DbInfo}.sq`; `core/…/zarizeni/DetekceZarizeni.kt` (`porovnejRadu`); `core/…/prodej/ValidaceProdeje.kt`; `core/…/fronta/EetFronta.kt` (`StavFronty`, `Blokace`); `core/…/db/BranaDb.kt` (`ZapisDb.zapis`); `eet/…/certifikat/AliasKlice.kt`; `eet/…/crypto/Sha256.kt`; `tools/ci/kontrola-sql-povoleno.txt`.
- OWASP: CSV Injection (neutralizace `=`, `+`, `-`, `@`, TAB, CR).
