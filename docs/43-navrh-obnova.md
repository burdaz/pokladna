# 43 – Návrh: celá obnova ze zálohy (Z3) a doslání neodeslaných tržeb (Z2)

**Verze 2, 19. 12. 2026 – po review `oponent`, `bezpecak`, `kontrolor-eet`, schváleno autorem 19. 12. 2026** (předala řídicí session; rozhodnutí v kap. 8).

**Vazby:** `41` (formát zálohy v1) · `16` kap. 6.6.1, 6.6.2, 13 (O14) · `22` kap. 6.3, Q8 · `24` kap. 5.3, 7 · `25` kap. 6 · `28` kap. 4–6 · `35` kap. 7.3, 11 · `17`, `26` D1, D4, D7 · kód: `fronta/FrontaEet.kt`, `fronta/RepozitarFronty.kt`, `zarizeni/KrokZarizeni.kt`, `rada/VolbaZ.kt`, `db/SnimekZalohy.kt` (Z1), `databases/1.sql`.

**Rozhodl autor 19. 12. 2026:** pořadí **Z3 → Z2**; **ostrý provoz začne po Z3** (celá obnova), doslání Z2 včetně O14 přijde hned potom (mění dřívější podmínku v `16` kap. 13 a `22` Q8).

**Značení:** **[D]** drobnost zvolená doporučenou variantou · **[Q n]** rozhodnutá otázka (kap. 8) · **[ke]** posoudil nebo posoudí `kontrolor-eet`.

## Zapracované nálezy (v2)

| Nález | Řešení | Kap. |
|---|---|---|
| [BLOKUJE] Na témže telefonu by obnova nechala staré Z | trvalý příznak `obnova.ceka_volba` má přednost před značkou a trezorem; nová instalace už v kroku 5 | 2.3, 2.4 |
| [BLOKUJE] Otevřená QR rezervace ze zálohy | propadne v kroku 5 s auditem | 2.4 |
| [BLOKUJE] Doslání ignorovalo rozpracované doslání ve zdroji | čtou se i záznamy `doslani.*` | 3.2 |
| [BLOKUJE] Rozpracované doslání v telefonu bránilo obnově | neblokuje, krok 5 ho přenese | 2.2, 2.4 |
| Změny rozeseté po otevření | vše v `.tmp` před výměnou | 2.3, 2.4 |
| Umělé pokusy a zastavování fronty | rovnou v kroku 5, fronta se nezastavuje | 2.5 |
| Výměna souborů | opakovaná kontrola, společný odsun, pád v každém kroku | 2.6 |
| Nedostatečná kontrola obsahu | společný validátor, tabulka triggerů s testem | 2.7 |
| Převzetí doslání bez souhlasu, jiné EIČ | povinný náhled, kontrola před každým odesláním | 3.3 |
| Záznam doslání šel přepsat | dva klíče, podmíněná změna | 3.4 |
| Neúplné výsledky odeslání | úplná tabulka, trvalý stop, plánování | 3.5 |
| Poškozená DB, odmítnuté, kolize čísla | čtení po rozsazích, jedno pravidlo uzavření | 3.2, 3.6 |
| Onboarding, texty, POK | povinná otázka, opravené formulace | 2.2, 2.8, 4 |
| Testy, zlatá záloha, allowlisty, zbytková rizika | doplněno | 5, 6.2, 7 |

## 0. Shrnutí

1. **Migrace schématu není potřeba. Formát zálohy v1 stačí.** `41` kap. 2–4 a 6.4 se nemění.
2. **Z3 obnova** je pro telefon bez tržeb. Ověřený soubor se převezme celý ([Q 1]); neodeslané tržby z něj pak pošle **vlastní fronta**. Sama tak vyřeší hlavní scénář, ztrátu telefonu.
3. **Z2 doslání** je pro telefon, na kterém už tržby jsou, a pro odloženou poškozenou DB. Neodeslané tržby se převezmou do `nastaveni` a fronta je pošle, když nemá nic vlastního k odeslání.
4. **Pořadí Z3 → Z2.** Po zničení DB se nejdřív obnoví poslední záloha, potom se z odložené DB došlou tržby vzniklé po ní.

## 1. Migrace schématu: NE

| Potřeba | Kam bez změny DDL |
|---|---|
| Doslaná tržba, její stav a POK, stav zdroje | `nastaveni` (klíč–hodnota, bez triggerů) |
| Příznak `obnova.ceka_volba` | `nastaveni` |
| Audit obnovy a propadlého QR čísla | typ `OBNOVA_ZALOHY`, `CISLO_PROPADLO` a důvod `OBNOVA_ZALOHY` ve výčtech už jsou (`1.sql:403, 967`) |
| Nová instalace | trigger `db_info_instalace_audit` ji po `OBNOVA_ZALOHY` povolí (`1.sql:422`) |
| Umělý pokus | projde `pokus_vznik` i `pokus_vysledek_*`, označení nese audit `PRERUSENY_POKUS` |

Nové jsou jen dotazy (labely) v `.sq`, `1.db` se nemění. Cena: POK doslané tržby nechrání trigger, jen kód; varianta s tabulkou je v [Q 4].

## 2. Z3 – celá obnova

### 2.1 Převzít soubor, nebo přehrát data

`16` kap. 6.6.2 předepisuje přenos po řádcích do nové DB. Vzniklo to dřív než otisk schématu (`32` kap. 5).

| | **A: převzít ověřený soubor (doporučeno)** | B: přehrát po řádcích |
|---|---|---|
| Cizí triggery a pohledy | vyloučí je otisk, schéma je do znaku naše | nikdy se nespustí |
| Vadná nebo podvržená data | validátor kap. 2.7; důsledně upravenou zálohu nepozná | navíc přechody v triggerech; důsledně upravenou také nepozná |
| Věrnost | úplná: `id`, `rowid`, audit, řezy certifikátu, uzávěrky | pořadí a audit se musí uměle vytvořit znovu |
| Práce | kontroly, úprava a výměna souboru | řádově víc, nový kód pro všech 18 tabulek |
| Hlavní riziko | mezera ve validátoru | tichá chyba v přenosu evidence |

### 2.2 Kdy jde spustit

- **Jen na telefonu bez tržeb** ([Q 3]): DB neexistuje, nebo v ní platí `evidencePrazdna` (žádná `ciselna_rada` a žádná `trzba`, `CiselnaRada.sq:199`). Záznamy `doslani.*` ani odložené DB obnově nebrání.
- **Odmítne se**, když existuje příznak poškození nebo odkládání: nejdřív se musí dokončit běžné otevření.
- **Onboarding se povinně zeptá před založením pokladny:** „Máte zálohu z předchozího telefonu? Obnovit ji jde jen teď. **Po prvním prodeji už to nepůjde.**“ [Obnovit ze zálohy] · [Začít znovu].
- Druhý vstup je karta Záloha. S tržbami v telefonu: „Na tomto telefonu už jsou tržby, obnova by je nahradila. Ze zálohy jde doslat neodeslané tržby.“ → Z2.

### 2.3 Postup

```
1  vybrat soubor, přečíst přes SouboryExportu.precti (64 MiB + 1 B), rozbalit do pokladna-<p>.db.obnova.tmp
2  kontroly vstupu a obsahu (2.7); nic se nemění
3  NÁHLED a potvrzení (2.8)
4  pod zámkem registru: zavřít instanci; nad zavřeným souborem znovu ověřit evidencePrazdna a příznaky
5  PŘÍPRAVA .tmp (2.4): migrace starší verze, otisk cílové verze, jedna transakce změn, zavřít, fsync
6  VÝMĚNA (2.6)
7  běžné PokladnaCore.otevri → krok 7 najde obnova.ceka_volba → prodej stojí, fronta ne
8  volba nového čísla zařízení; v téže transakci se příznak smaže, pak se zapíše značka
9  import .p12; vlastní fronta pošle neodeslané tržby
```

Kroky 8 a 9 na sobě nezávisí. Zůstal-li v telefonu klíč certifikátu ze zálohy, fronta posílá hned.

### 2.4 Příprava `.tmp` (krok 5)

Soubor se otevře vlastním driverem až po kontrole otisku. Starší schéma se nejdřív zmigruje stávající `SpravaSchematu` (bez snímku, originál je záloha) a ověří se otisk cílové verze. Potom **jedna transakce** v tomto pořadí:

| # | Změna | Poznámka |
|---|---|---|
| 1 | vyčistit `nastaveni` | smazat `obnova.*` a `zaloha.posledni`; neznámé klíče zahodit a spočítat; `doslani.*` ponechat jen po kontrole validátorem |
| 2 | přenést `doslani.*` z telefonu | jen čtení ze zavřené DB; vynechat tržbu, která už je v `trzba`; při shodě klíče má přednost potvrzený stav |
| 3 | pokus `PROBIHA` → `PRERUSENO` | s auditem |
| 4 | QR rezervace `REZERVOVANO` → `PROPADLO`, důvod `OBNOVA_ZALOHY` | s auditem `CISLO_PROPADLO`; náhled na ni upozorní |
| 5 | umělé pokusy (2.5) | |
| 6 | `obnova.ceka_volba` = id zálohy a Z vyloučená podle `trezor=` manifestu | |
| 7 | audit `OBNOVA_ZALOHY(id;čas zálohy;počty)` | **poslední**, je oprávněním pro řádek 8 |
| 8 | nová `db_info.instalace` | |

**`obnova.ceka_volba` vyhodnotí krok 7 jako první, před značkou i trezorem.** Nový důvod rozhodnutí `OBNOVA`: vždy nové Z, nikdy „původní telefon“. Nezáleží na tom, jestli se značka shoduje, chybí a alias existuje, nebo je trezor nedostupný, prázdný či pozadu. Příznak se smaže **ve stejné transakci jako volba Z** (`rada/VolbaZ.kt`), takže ho nezruší pád ani nové otevření. Při nedostupném trezoru je volba neúplná a žádá potvrzení jako dnes.

**iPhone v PRODUKCI [ODCHYLKA, `54` kap. 7.3 R-Z3]:** volba Z po obnově je neúplná vždy, i s dostupným trezorem (ten může pocházet ze starší zálohy iPhonu). Z se nenavrhne a obsluha ho výslovně potvrdí. Na Androidu platí dál předchozí odstavec.

V PLAYGROUNDu (Z = 0) se nevolí a příznak se smaže při otevření.

**Volba displeje** (`52` kap. 4.6a, 17): klíč `displej.nezhasinat` (iOS) je mezi známými klíči (`ZnameKliceNastaveni`, `PRESNE`) a jde zálohou; po obnově se tedy přenese na jiný telefon (přijato, varování pod přepínačem je trvale vidět).

**Vzhled účtenky** (`51` kap. 10, 16): klíče a hodnoty ověřuje `ZnameKliceNastaveni.znamyKlic` / `platnaHodnota`. Neplatný `uctenka.text.konec` se při obnově **přepíše na `T1`** (výslovně prázdný konec; smazáním by se vrátila záložní `text_paticka`), jiný neplatný klíč vzhledu se smaže. Počet jde do `VysledekObnovy.zahozenyVzhled`; hlášku ukáže výsledek obnovy (UV1b), ne náhled.

### 2.5 Umělé pokusy a `prvni_zaslani`

Každá `CEKA` bez pokusu kromě `LOKALNI_CHYBA` dostane jeden pokus rovnou ukončený jako `PRERUSENO`: `dat_odesl` a `ukonceno` = čas zálohy, audit `PRERUSENY_POKUS` se `zdroj=OBNOVA`. Skutečné odeslání pak má `prvni_zaslani=false`, protože starý telefon ji po záloze odeslat mohl.

- **Historie:** „Doplněno při obnově, neodesláno.“
- **Export CSV:** nezapočítá se do `pocet_pokusu`, `prvni_pokus_odesl` zůstane prázdný a `prvni_pokus_vysledek` = `DOPLNENO_OBNOVOU`. Sloupce se nemění; doplní se popis v `35` kap. 7.3 a `verify_export.py`.
- **Přijaté riziko [ke]:** trigger vyžaduje certifikát platný v čase zálohy. Když v záloze není, umělý pokus nevznikne a tržba odejde s `prvni_zaslani=true`. FS páruje podle šestice údajů a příznak nekontroluje (`26` D7).

### 2.6 Výměna (krok 6)

```
a  .tmp je zavřený a nemá -wal, -shm ani -journal
b  existuje-li prázdná DB: odsunout -journal, -wal, -shm a nakonec .db → pokladna-<p>.db.pred-obnovou-<čas>*, fsync adresáře
c  znovu ověřit, že neexistuje cílová .db, -wal, -shm ani -journal; jinak stop
d  přejmenovat .tmp na pokladna-<p>.db bez přepsání, fsync adresáře
e  po úspěšném otevření smazat pred-obnovou
```

| Pád | Stav a pokračování |
|---|---|
| před b | telefon beze změny, `.tmp` se smaže při startu nebo další obnově |
| uvnitř b | po čistém zavření jsou pomocné soubory prázdné; `.db` odchází poslední, zbylá DB se tedy otevře jako prázdná |
| mezi b a d | žádná DB, aplikace nabídne onboarding a tím i obnovu |
| po d | obnova hotová; `pred-obnovou` smaže další start |

- Nic se nemaže dřív než v e, a jen DB, u které se dvakrát ověřilo, že je bez tržeb.
- Obsluha poškození (`onCorruption`) u `.tmp` nic nemaže ani nezakládá příznak; chyba znamená jen neúspěšnou obnovu.
- Selže-li otevření po d, platí stávající „Evidence neběží“. Soubor zálohy má uživatel dál.

### 2.7 Kontroly vstupu a společný validátor

**Vstup:** limity a názvy podle `41` kap. 2.3, skutečné bajty se počítají při rozbalování; SHA-256 a velikost podle manifestu; volné místo 2 × velikost + 10 MiB. Zpevněné spojení (`24` kap. 5.3), rozpočet 60 s [D]. **Otisk celého schématu = `OTISKY[user_version]` před jakýmkoli zápisem.** Otisk se počítá nad čtecím spojením s omezeným počtem a délkou řádků `sqlite_master`; tabulky, které otisk vynechává (`android_metadata`, `sqlite_stat*`), smí mít u cizího souboru jen přesně známé DDL, jinak odmítnout. Pak `SnimekZalohy.over` (integrita včetně CHECK, cizí klíče, prostředí, režim). Novější schéma **nebo novější `aplikace` v manifestu** → „Záloha je z novější verze aplikace, nejdřív ji aktualizujte.“

**Validátor** (`zaloha/ValidatorEvidence.kt`) používá obnova na celou DB a doslání na převáděné tržby:

- **Data se znovu sestaví ze sloupců** (`DataTrzby.sestav` → `EetXml`) a musí být **bajtově stejná** jako `data_xml`.
- Prostředí každé tržby a číslice Z v `porad_cis` (0 = playground, 1–9 = produkce).
- Čísla se berou jen s `typeof = 'integer'`.
- **Časy neodmítají, jen varují (rozhodl autor 19. 12. 2026).** Aplikace dovoluje prodej i s chybnými hodinami, taková evidence je platná a musí jít obnovit. Odmítne se jen rok mimo **2026–2099**. Čas vzniku, odeslání nebo auditu po `vytvoreno` (+ 5 min) a `dat_prij` víc než 24 h po pokusu → **varování v náhledu** s počtem a nejpozdějším časem.
- **`integrity_check` běží na spojení pro zápis privátní kopie `.tmp`.** SQLite u databáze otevřené jen pro čtení omezení CHECK vůbec nenačte, takže `integrity_check` porušený CHECK (např. IBAN o 27 znacích) na takovém spojení nehlásí (ověřeno, SQLite 3.53.4). Po shodě otisku schématu je schéma i triggery naše a triggery se při `PRAGMA` nespouštějí; spojení je zpevněné (`trusted_schema=OFF`, `cell_size_check`, `mmap_size=0`, Android prázdný `DatabaseErrorHandler`, který nic nemaže), nic nezapisuje; Android ho otevírá přes `OpenParams` s `journal_mode=TRUNCATE` (výchozí WAL by přepsal hlavičku souboru bez WAL), JVM a iOS žurnál nemění; má vlastní rozpočet. Po rozbalení se navíc ověří, že bajty 18 a 19 hlavičky jsou 1 (soubor není ve WAL), jinak `KontrolaSelhala("wal")`. Po kontrole se smažou `-journal`, `-wal`, `-shm` a znovu se ověří SHA-256 a velikost podle manifestu. U vytváření zálohy to netřeba, běžící DB CHECK vynucuje.
- **Hodiny nového telefonu (Q1 A):** čas telefonu před `vytvoreno` (o víc než 5 min) obnovu **neodmítne**. `nacti()` vrátí `Ok`, náhled nese oba časy (`vytvoreno`, `casTelefonu`) a příznak `casTelefonuDoUvahy`; UI zobrazí povinnou otázku „Je čas tohoto telefonu správný?“. Odpověď je stav tokenu (`potvrdCasTelefonu`), ne text: bez ní `overitKopii` vrátí `NeplatnyFormat("cas")` a Z3b nepokračuje. Čas telefonu do kontrol obsahu nevstupuje.
- **Rok mimo 2026–2099 (Q2 A)** odmítá jen podle `trzba.dat_trzby`, `trzba.vytvoreno`, `cislo_dokladu.pridelen` a `pokus.dat_odesl`. `udalost.cas`, `pokus.ukonceno` a `cislo_dokladu.uzavren` jen varují (audit z roku 1970 zálohu neznemožní).
- **Stejný validátor běží i při vytváření zálohy** (nad snímkem, jen varování, zálohu nezastaví): neobnovitelná záloha se pozná, dokud má uživatel starý telefon (`41` kap. 3.1).
- Stavy a vazby podle tabulky. Nese ji i kód; **`MapaTriggeruTest` selže u triggeru bez řádku** (dnes 87 triggerů).

| Triggery | Kontrola při obnově, nebo důvod vynechání |
|---|---|
| `*_nemazat`, `*_nemenn*`, `*_id_nemenne`, `*_konecn*`, `udalost_append_only_*`, `rada_neklesa`, `trzba_platba_oprava`, varianty `*_u` | vynecháno: hlídají změnu řádku, ne stav; v převzaté DB platí dál |
| `trzba_vznik`, `trzba_shoda_cisla`, `trzba_storno` | číslo `POUZITO` se správným účelem, shoda času a částky, vazba storna a součet do výše prodeje |
| `trzba_potvrzeni`, `trzba_potvrzeni_podpis`, `trzba_odmitnuti` | `POTVRZENA` má přijatý pokus se stejným POK, časem a `test`, v PRODUKCI s ověřeným podpisem; `ODMITNUTA` končí odmítnutým pokusem |
| `trzba_znovu_audit` | vynecháno: hlídá přechod, výsledný stav pokrývá řádek výše |
| `pokus_vznik`, `pokus_vysledek_i`, `pokus_spoustec_i` | výčty a kombinace stavu, důvodu a kódu; `prvni_zaslani` podle pořadí; certifikát platil v `dat_odesl` |
| `rada_*`, `cislo_*` | čísla 1 až `posledni` bez mezer, Z podle prostředí, režim `PLNY`, důvod propadnutí z výčtu |
| `rezervace_*` | rezervace jen k číslu QR, platné položky |
| `certifikat_*` | DER jde přečíst, otisk a alias souhlasí, prostředí; aktivní nejvýš jeden |
| `udalost_*_i`, `udalost_certifikat_*`, `udalost_overeni_spojeni`, `qr_po_restartu` | typ z výčtu; tvar detailu jen u záznamů, které něco povolují |
| `db_info_*`, `pokladna_z_*` | jeden řádek, Z podle prostředí; audit změn vynechán, Z i instalace se mění vždy |
| `export_dat_*` | vynecháno: po obnově jsou všechny exporty zastaralé |
| `uzaverka_navaznost`, `vydana_uctenka_*` | navazující rozsahy, souvislé pořadí, popis u prvního vydání |

### 2.8 Náhled (krok 3)

- **Ze zálohy:** datum a stáří; jméno, IČO, adresa, EIČ, jednotka, pokladna, **celý IBAN**; počet tržeb, poslední číslo a čas; čekající a odmítnuté; u čekajících součet kladných a součet záporných částek a období (první a poslední den tržby); otevřená QR platba.
- **Nahradí se v tomto telefonu:** výčet toho, co v něm je – údaje prodejce a pokladny, předvolby (počet), nastavení, záznam certifikátu. Rozpracované doslání se přenese.
- **Varování:**
  - Jsou-li čekající tržby (R11): „Čekající tržby ze zálohy se odešlou finanční správě pod vaším certifikátem a nejde to vzít zpět. Zkontrolujte jejich částky a období. Obnovujte jen vlastní zálohu.“ Bez dalšího zaškrtávacího potvrzení (kap. 8).
  - „Prodeje po {datum a čas zálohy} v záloze nejsou. **Pokud je starý telefon nestihl odeslat, aplikace je už neodešle.**“
  - „Na starém telefonu přestaňte prodávat.“
  - QR: „Číslo {číslo} propadne. Pokud zákazník zaplatil a starý telefon platbu nezaevidoval, zaevidujte ji po obnově novým QR prodejem na stejnou částku. Nabídne-li ji karta na obrazovce Prodej, použijte jen kartu.“ (Z3c; dřívější znění „běžným prodejem“ vedlo ke dvojímu zaevidování.)
  - Časy: „{n} záznamů má čas pozdější než záloha (nejpozději {datum a čas}). Starý telefon měl nejspíš špatně nastavené hodiny.“
- **Čas telefonu (Q1 A):** je-li `casTelefonuDoUvahy`, náhled ukáže čas zálohy i čas tohoto telefonu a povinnou otázku „Je čas tohoto telefonu správný?“. Kladná odpověď = `potvrdCasTelefonu(token)`; bez ní [Obnovit] nejde.
- Obsluha zaškrtne „Údaje a číslo účtu jsou správné“; teprve pak jde [Obnovit].
- **Volba Z:** „Zvolte číslo, které **letos nepoužíval** žádný jiný telefon.“ Tutéž zálohu obnovenou na dvou telefonech aplikace nepozná.

## 3. Z2 – doslání

### 3.1 Dva zdroje, jeden mechanismus

| | Soubor zálohy | Odložená poškozená DB |
|---|---|---|
| Kde je | vybere obsluha | `pokladna-<p>.db.poskozena-<čas>` v telefonu |
| Identita | `id` z manifestu | název souboru |
| Kontroly | jako 2.7, chyba = odmítnout | otisk schématu povinný; nečitelné části = `NEUPLNY` |

Zdroj se otevírá jen pro čtení a nikdy se nemění.

### 3.2 Co se čte

- **Tržby `CEKA` a `ODMITNUTA`** z `trzba`. Odmítnuté se převezmou jako `ODMITNUTA` a samy se neposílají.
- **Rozpracované doslání ve zdroji** (`doslani.*`): `CEKA` se převezme, `ODMITNUTA` započítá, potvrzené ne. Nečitelná tabulka `nastaveni` → zdroj `NEUPLNY`.
- **Poškozená DB:** `SELECT … FROM trzba NOT INDEXED WHERE id BETWEEN ? AND ?`; chybný rozsah se půlí až na jednotlivá id. Výsledek se porovná s `cislo_dokladu` a `ciselna_rada`; číslo `POUZITO` bez přečtené tržby se počítá jako nečitelná tržba.
- Každá tržba projde validátorem 2.7.

### 3.3 Náhled, potvrzení, převzetí

**Náhled je povinný:** počet, součet kladných a záporných zvlášť, období, jednotky a pokladny, datum zálohy, vynechané a nečitelné. Varuje, když se jednotka nebo pokladna liší od tohoto telefonu.

| Případ | Chování |
|---|---|
| Tatáž Data už v `trzba` nebo `doslani.*` | vynechat, náhled ukáže počet |
| **Tržba z roku ≤ poslední smazaný** (`48` kap. 4.3) | duplicitu nejde poznat, řádek už neexistuje. Nikdy tiše nezařadit k odeslání; zda vynechat s vysvětlením, nebo se zeptat, rozhodne návrh Z2 |
| **Stejné `porad_cis`, jiná Data** | **nepřevzít**, ukázat jako kolizi k ručnímu řešení |
| Jiné prostředí | odmítnout celý zdroj |
| **Jiné EIČ** | výchozí odmítnout; převzít jen po výslovném „Změnilo se mi EIČ, jde o téhož poplatníka“. FS může vrátit varování 1 |

Převezme se **přesně potvrzená množina**: v transakci se znovu spočítá její otisk a při rozdílu se náhled ukáže znovu. Nejvýš 5 000 tržeb na zdroj [D].

**Před každým odesláním** se znovu ověří prostředí, EIČ (shodné s pokladnou, nebo výslovně potvrzené pro tento zdroj) a otisk Dat.

### 3.4 Záznam

```
doslani.d.<h> = 1;<prostředí>;<zdroj>;<čas převzetí>;<data_xml>              jen INSERT, nikdy se nemění
doslani.s.<h> = 1;<stav>;<pokusů>;<další po>;<uuid>;<dat_odesl>;<certifikát>;<kód>;<důvod>;<varování>;
                  <podpis ověřen>;<test>;<transaction_id>;<čas výsledku>;<pok>;<dat_prij>
doslani.z.<zdroj> = 1;<druh>;<stav>;<počty>;<potvrzené EIČ>;<čas>            PREVZATO | NEUPLNY | VYRESENO
doslani.stop = 1;<důvod>;<certifikát>;<čas>
h = SHA-256 Dat (šestice údajů je v nich celá)
```

- Přístup má jediný soubor `fronta/DoslaniDb.kt`. Stav se mění jen podmíněně (`UPDATE … WHERE klic = ? AND hodnota = ?`), takže souběžná změna neprojde potichu. **Z `POTVRZENA` nevede žádný přechod.**
- Před odesláním se zapíše uuid, `dat_odesl` a počet pokusů, po odpovědi výsledek. Po pádu kdykoli zůstane `CEKA` a pošle se znovu.
- Záloha nového telefonu záznamy obsahuje.

### 3.5 Odesílání

Běží v téže korutině dávky, **když vlastní fronta nemá tržbu splatnou teď**; před každou doslanou se vlastní fronta zkontroluje znovu. Zpráva: uložená Data, nové uuid a `dat_odesl`, vždy `prvni_zaslani=false`. Certifikát je aktivní certifikát telefonu. Při jakékoli blokaci vlastní fronty doslání stojí. Čas se z odpovědi neměří.

| Výsledek | Doslaná tržba | Další postup |
|---|---|---|
| POK, v PRODUKCI s ověřeným podpisem | `POTVRZENA` | další |
| −1, 8, Fault `Server` | `CEKA`, vlastní odklad 1 min → 1 h | sdílený globální backoff; jedna 8 nezastaví ostatní |
| síť, timeout, přerušení | `CEKA` | globální backoff |
| neplatná odpověď, neověřený podpis, jiné uuid | `CEKA`, odklad | dvakrát po sobě → globální backoff |
| nesoulad `test` nebo kód 0 | `CEKA` | **stop** |
| 4 | `CEKA` | **stop** do změny certifikátu nebo zásahu |
| 2, 3, 6, 7, jiný kladný kód, Fault `Client` | `ODMITNUTA` | dvakrát po sobě stejný → **stop** |
| klíč dočasně nedostupný | `CEKA` | za 1 min |
| klíč chybí, podpis selhal nebo se zasekl | `CEKA` | **stop** |
| zpráva příliš velká, chyba sestavení, jiná výjimka programu | `CEKA` | **stop** |
| zpráva zastaralá před odesláním | `CEKA` | hned znovu, nejvýš 3×, pak za 1 min |
| selhání zápisu výsledku | `CEKA` | přechodné za 1 min, jinak **stop** |
| zavření aplikace před odesláním | `CEKA` | při dalším běhu |

- **Stop** je trvalý (`doslani.stop`), přežije restart a týká se jen doslání. Uvolní ho obsluha, u kódu 4 a klíče i nový certifikát.
- **Plánování:** nejbližší odklad doslání vstupuje do výpočtu dalšího spuštění i do `StavFronty`; upozornění 24 h a 48 h počítají i doslané.
- **Společná funkce** (podpis, odeslání, klasifikace) se vyčlení z `odesliJednu` **samostatným commitem beze změny chování**, všechny dosavadní testy fronty musí projít beze změny. `koder` opus.

### 3.6 Uzavření zdroje a odmítnuté tržby

- **Stejné pravidlo pro oba zdroje.** Automaticky jen když žádná převzatá tržba není `CEKA` ani `ODMITNUTA`, nic nebylo nečitelné ani v kolizi a `integrity_check` byl čistý. Jinak až výslovným potvrzením obsluhy s počty.
- Kritické upozornění `OdlozeneDb`, notifikace 24 h a zákaz úklidu klíčů se řídí **nevyřešenými** zdroji. Soubor se nemaže.
- Potvrzení se zapíše do `nastaveni`, ne do `udalost` jako v O14: vhodný typ ve výčtu není.
- **Odmítnutá:** [Zkusit znovu (stejná Data)]. Náprava s novými Daty čeká na `26` D1, tento návrh ji nepředjímá.

### 3.7 Obrazovka „Doslání“

- Zdroje, stav, seznam tržeb s číslem, časem, částkou a POK; zásahy „Zkusit znovu“ a „Uzavřít“.
- U tržby starší 48 h: „Lhůta 48 hodin uplynula. **Tržbu je přesto nutné odeslat.**“
- **CSV „Doslané tržby“:** EIČ, jednotka, pokladna, číslo, čas, částka, UUID, POK, `dat_prij`, varování, zdroj. Stejná neutralizace jako `35` kap. 7.5.
- **„Uložit odloženou databázi“:** ZIP `pokladna_<PROD|TEST>_odlozena_<čas>.zip` s `.db` a pomocnými soubory, stejné upozornění jako záloha, limit 64 MiB. Není to záloha, obnova ji odmítne.
- V Historii, uzávěrce a ročním exportu doslané tržby **nejsou**; export to uvede počtem. Soubor zálohy si obsluha musí uschovat jako doklad řady starého telefonu.

## 4. Duplicity

| Zjištění | Zdroj |
|---|---|
| Zpráva se stejnou šesticí (`eic_popl`, `id_jednotky`, `id_pokl`, `porad_cis`, `dat_trzby`, `celk_trzba`) je táž tržba | ROZH 4 → `01` kap. 3, `26` D4 |
| Postup opakování je stejný, ať server původní zprávu nepřijal, nebo ji přijal a POK nedorazil | PP str. 5 → `03` kap. 1.3 |
| `prvni_zaslani` není mezi kontrolami FS | ROZH 2.2.3, 2.2.4 → `26` D7 |
| Táž Data podruhé s `false`: přijato, nový `dat_prij` | playground 15. 12. 2026 → `26` D4 |
| **POK je unikátní pro každou potvrzovanou zprávu** | ROZH 3.4.2.3 → `03` kap. 3.1 |

- Odešle-li tutéž tržbu starý i nový telefon, v jakémkoli pořadí, FS ji eviduje jednou. **Každá potvrzená zpráva má vlastní POK**, oba telefony tedy mohou mít různý a oba jsou z přijatých zpráv.
- Originál nikdy nedorazil a přijde až zpráva s `false`: podle PP str. 5 běžné opakování. Vyzkoušené to není, proto lokální `PlaygroundIT`: nová tržba rovnou s `false` → POK; pak táž Data s `true` → POK; porovnat oba. Výsledek do `26` D4 a D7.

## 5. Bezpečnost a CI

**Výjimky v `tools/ci/kontrola-sql.pl` (schvaluje autor), vždy přesná cesta a samotest, že jinde neprojdou:**

| Pravidlo | Změna |
|---|---|
| **Z14d** | `otevriNeduveryhodnou` smí volat i `zaloha/CteniZdroje.kt` |
| **Z14a** | kontrola „jen literál v `dotaz(…)`“ se rozšíří i na `zaloha/CteniZdroje.kt` (zpřísnění). Rozsahy id jdou jako parametry: nové `CteciSpojeni.dotaz(sql, od, do)`, žádné skládání SQL |
| **Z14b** | `CteniZdroje.kt` se přidá mezi hlídané soubory (zpřísnění). Nové PRAGMA se nepovoluje, cizí klíče kontroluje hotový `SnimekZalohy.over` |
| **Z15b** | **bez výjimky:** propadnutí rezervace a nová instalace zůstanou funkcí v `rada/VolbaZ.kt` |
| **Z18** | **bez výjimky:** umělý pokus a přerušení v `RepozitarFronty.kt`, odeslání a klasifikace ve `FrontaEet.kt` |
| Z12, Z16, Z17, Z21, M9 | beze změny; příprava `.tmp` je v `db/PripravaObnovy.kt` a transakce jde přes `ZapisDb` |

- Typy souborů navíc: `….db.obnova.tmp` a `….db.pred-obnovou-<čas>`, mazatelné jen přes `UpravySouboruDb`.
- `.gitignore` a `zakazane-cesty.sh`: přidat `pokladna_*_odlozena_*.zip`.
- Výběr souboru přes `rememberFilePickerLauncher` (už se používá pro `.p12`), čtení jen přes `SouboryExportu` s limitem.
- **Log:** název kontroly, počty, `simpleName`. Nikdy URI, název zálohy, údaje z náhledu, Data ani POK.
- `PRIVACY.md`: obnova a doslání čtou jen soubor, který uživatel vybere; dočasnou kopii smažou.

## 6. Realizace

### 6.1 PR v doporučeném pořadí

Odhad je hrubý, v jednotkách `40` (EX1a = 3 d). Kalendář určí hlavně review, testy na zařízeních a schvalování.

| # | PR | Obsah | Odhad | Agenti |
|---|---|---|---|---|
| 1 | **Z3a** `core` | rozbalení do souboru, zpevněné čtení, validátor, mapa triggerů, data náhledu, CI; nic nezapisuje | 3 d | koder sonnet, **tester opus**, oponent, **bezpecak**, kontrolor-eet |
| 2 | **Z3b** `core` | příprava `.tmp`, výměna, `obnova.ceka_volba`, umělé pokusy, označení v historii a exportu, potvrzení času | 3,5 d | koder sonnet, **tester opus**, oponent, **bezpecak**, **kontrolor-eet** |
| 3 | **Z3c** `shared` | onboarding, výběr souboru, náhled, volba Z, texty | 2 d | designer, tester, oponent, bezpecak, kontrolor-eet (texty) |
| 4 | **Z2a** `core` | čtení obou zdrojů, náhled, převzetí, `DoslaniDb`, uzavření, přenos `doslani.*` při obnově | 3 d | jako Z3a |
| 5 | **Z2b** `core` | 1. commit vyčlenění společné funkce (**koder opus**), pak odesílání, stop, plánování, `StavFronty`, `PlaygroundIT` | 3 d | koder opus a sonnet, **tester opus**, oponent, bezpecak, **kontrolor-eet** |
| 6 | **Z2c** `shared` | obrazovka Doslání, CSV, uložení odložené DB | 2,5 d | designer, tester, oponent, bezpecak, kontrolor-eet (texty) |

**Z3 asi 8,5 d, Z2 asi 8,5 d, celkem 17 d** (v1 uváděla 10; přibyl validátor, výsledky odeslání, náhledy a výstupy). Do 1. 1. 2027 to reálně nevyjde. Po PR 3 je pokrytá ztráta telefonu. Text „Obnova zatím není v aplikaci“ odstraní Z3c.

### 6.2 Testy

- **Vstup testů obnovy je skutečný výstup `Zaloha.vytvor()`** nad běžící DB s řádky ve všech tabulkách (fixtura z `ZalohaObsahTest`).
- **Zlatá záloha formátu v1 v repu** se smyšlenými daty, aby šly staré zálohy obnovit i za rok. `.zip` a `.db` v gitu být nesmí, proto Base64 v Kotlin zdroji testu `ZlataZalohaV1.kt`, rozdělené do řetězců pod 64 kB. Žádné pravidlo se nemění.
- **Nová instalace a Z vždy:** prostředí PRODUKCE a falešný trezor; značka shodná, cizí, chybí bez aliasu i s ním, nedostupná; stavy řad shodné, prázdné, pozadu, nedostupné. Pokaždé prodej stojí do volby, i po restartu.
- **Výměna:** pád před každým přesunem a mezi nimi, zbylý `-wal`, existující příznak, tržba vzniklá mezi náhledem a zavřením.
- **Vstup:** třetí položka, limity, změněný trigger, porušený CHECK a klíč, změněná Data, cizí prostředí, novější verze, starší schéma (falešnou migrací). **Nesmí se odmítnout** záloha z telefonu s hodinami napřed i pozadu (potvrzený `PRED_POSLEDNIM_ZAZNAMEM` i `ODCHYLKA_OD_FS`); po její obnově prodej, fronta ani číselná řada nezůstanou stát (Z3b).
- **Z2:** před Z3 i po něm; dva zdroje s toutéž tržbou; rozpracované doslání ve zdroji; poškozená stránka a index; kolize čísla; jiné EIČ; každý řádek tabulky 3.5; pád kolem odeslání; zdroj se nezmění ani o bajt.
- **Zařízení:** emulátor API 31 a aktuální; pak skutečná obnova z Motoroly na jiné zařízení, nejdřív v playgroundu. **Podmínka ostrého provozu.**

### 6.3 Co z první verze bezpečně vynechat

| Vynecháno | Proč je to bezpečné |
|---|---|
| Obnova na telefon s tržbami, slučování evidencí | neodeslané řeší Z2, historie zůstává v souboru |
| „Původní telefon“ po obnově | nové Z je vždy správně, stojí jedno číslo z devíti |
| Doslané tržby v Historii, uzávěrce a ročním exportu | vlastní obrazovka a CSV |
| Náprava odmítnuté s novými Daty | `26` D1 |
| Historie všech pokusů doslání | stačí poslední a počet |
| Rozpoznání zálohy obnovené jinde, prohlížení bez obnovy | bez serveru nejde; varování, `41` kap. 4.2 |
| iOS, šifrování, zálohy nad 64 MiB | mimo rozsah Z1 |
| Obnova ze zálohy starší verze schématu a příprava migrace v kroku 5 | v Z1 byla v1 jediná verze; **doplněno** podle `48` kap. 4.1, výsledek `StarsiSchema` zanikl |

**Podmínka Z3c:** `RelaceDb` musí po **každém** výsledku obnovy (i po zrušení a chybě, `ObnovaVysledek.NelzeObnovit.instanceZavrena`) zahodit jádro (`PokladnaCore`) a otevřít ho znovu, protože obnova od kroku 4 instanci zavírá. Zaplacené QR po obnově (`obnova.zaplacene_qr`) se vyřizují `ProdejService.zaevidujQrPoObnove` / `odmitniQrPoObnove` (jedna transakce: nové číslo, `dat_trzby` = čas stisku, částky a položky, audit `OPRAVA_PLATBY` s prefixem `obnova;`, rozhodnuto autorem 19. 12. 2026, kap. 8; `QR_PO_RESTARTU` trigger dovoluje jen `NEDOKONCENO`, prefix není oprávnění ke změně platby).

Stav po Z3b: `obnova.vylouceno` (jen PRODUKCE; `rok:Z` ze zálohy a Z pokladny zálohy v roce obnovy, slučuje se) a `obnova.neuplna` (rok obnovy; platí v roce obnovy a v roce po něm) řídí volbu Z i založení řady (`RESTART_RADY`); `obnova.zaplacene_qr` nese zaplacené QR před restartem řady (`číslo|částka|čas`), `PokladnaCore.zaplaceneQrPoObnove` (čtení), upozornění `UpozorneniPriOtevreni.ZaplacenaQrPoObnove` a překážka ročního exportu `NEVYRIZENA_QR`; vyřízení `ProdejService.zaevidujQrPoObnove` / `odmitniQrPoObnove`. Potvrzení odlehlého roku po obnově nese `mez=<rok>` a platí jen do něj.

**Známé omezení Z3c (rozhodnuto 19. 12. 2026):** karta „Nastavit pokladnu“ na Prodeji (telefon bez pokladny, ale s DB) vede přímo na onboarding a **přeskočí otázku „Máte zálohu z předchozího telefonu?“**. Obnova je v tom případě dostupná z karty Záloha (Export a záloha), dokud v telefonu nejsou tržby.

**Průchod Z3c na emulátoru (20. 12. 2026, API 31, PLAYGROUND, po sloučení s 0.2.0): hotovo.** Vadné soubory, náhled, obnova, zabití aplikace v náhledu, hned po [Obnovit] i na výsledku, rozdělaná QR v záloze (číslo propadlo, v exportu `OBNOVA_ZALOHY`), obnova bez klíče certifikátu (pruh na Prodeji a ve Stavu EET, řádek v Nastavení), prodej bez klíče a jeho odeslání po importu `.p12`, navazující řada, export po obnově (`verify_export.py` OK), uzávěrka a záloha.

**Jen testy, ručně ne:** PRODUKCE (nové číslo zařízení), karta zaplacené QR po obnově, změna IBAN v náhledu, pád přesně mezi kroky výměny (`ObnovaPadyTest`, i na zařízení).

**Zkouška mezi dvěma emulátory (20. 12. 2026): prošla.** Android 12 → Android 17 (API 37), PLAYGROUND, čekající prodej i storno, rozdělaná QR, export ověřený. Autor rozhodl, že nahrazuje zkoušku na dvou telefonech, protože druhý telefon nemá. Ručně neověřená zůstává PRODUKCE (volba nového Z) a skutečný telefon.

**Zkouška na dvou telefonech (postup; kdyby se druhý telefon objevil, v TEST Pokladně):**

1. Starý telefon (A): aspoň jeden prodej Hotově, jedno storno a jedna rozdělaná QR platba. Pak letadlový režim a ještě jeden prodej, aby v záloze byla neodeslaná tržba.
2. A: Export a záloha → Uložit nebo poslat zálohu mimo telefon (A zůstává offline). Poznamenat poslední číslo dokladu.
3. Nový telefon (B): stejná verze TEST Pokladny, první spuštění → [Obnovit ze zálohy]. Zkontrolovat údaje v náhledu a počet čekajících tržeb.
4. B: po obnově pruh o chybějícím klíči; importovat testovací `.p12`. Čekající tržba se má odeslat sama a být v Historii přijatá.
5. B: nový prodej má číslo hned za posledním číslem ze zálohy a je přijatý; uzávěrka a nová záloha projdou.
6. A po zkoušce nepřipojovat a data TEST Pokladny smazat: tutéž tržbu by odeslal podruhé.

## 7. Rizika

| # | Riziko | Opatření nebo přijetí |
|---|---|---|
| R1 | Mezera ve validátoru pustí vadnou DB | mapa triggerů s testem; originál zůstává; tester opus, bezpecak |
| R2 | **Důsledně upravenou zálohu aplikace nepozná**, není podepsaná. Historické podpisy FS zpětně ověřit nejde | přijato: jde o vlastní data uživatele; náhled s celým IBAN a EIČ brání hlavnímu zneužití, podvrženému účtu |
| R3 | Android neumí `DEFENSIVE` ani `immutable`; chyba v SQLite při čtení cizího souboru | přijato: otisk schématu, limity, zpevněné spojení, aktualizace systému |
| R4 | Záloha i dočasná kopie jsou nešifrované | přijato (`13` č. 24); `.tmp` jen v privátním úložišti, maže se i po pádu |
| R5 | POK doslaných tržeb nechrání trigger | jediný soubor s přístupem, podmíněná změna, testy; [Q 4] |
| R6 | Táž záloha na dvou telefonech se stejným novým Z | přijato: varování; řada by nebyla prokazatelná |
| R7 | Tržba bez umělého pokusu odejde s `prvni_zaslani=true` | přijato [ke], 2.5 |
| R8 | Potvrzené jiné EIČ, které patří jinému poplatníkovi | výslovné potvrzení, výchozí odmítnutí, varování 1 od FS |
| R9 | Poškozená DB nejde přečíst vůbec | stav `NEUPLNY`, poslední záloha, uložení souboru k ruční analýze |
| R10 | FS by zprávu s `false` bez předchozí odmítl | `PlaygroundIT` před Z2b; zdroje to nenaznačují |
| R11 | Podstrčený soubor se smyšlenými tržbami pod vlastním EIČ: obsluha je může potvrdit i po náhledu a odeslání do FS je nevratné | přijato po opatření, **platí pro doslání (Z2) i celou obnovu (Z3)**: povinný náhled s počtem, součtem kladných a záporných částek a obdobím čekajících tržeb. Z2 navíc varuje při jiné jednotce nebo pokladně (3.3); Z3 upozorní, že se čekající tržby odešlou pod certifikátem obsluhy a obnovovat se má jen vlastní záloha (2.8) |
| R13 | Pravidla `cislo_bez_trzby` a `neverohodny_cas_id` (max id) by po ročním mazání tržeb odmítla legitimní zálohy | **vyřešeno `48`:** čísla se mažou s tržbami, nejvyšší `rowid` čísla zůstává a `VACUUM INTO` ho zachová, pravidla se proto neměnila; uvolnilo se jen `qr_restart_vazba` pro smazané roky a přibylo `rocni_mazani` (`ZalohaPoMazaniTest`, `ValidatorMazaniTest`) |
| R12 | Zahlcení velkým nebo složitým souborem (do 64 MiB a 60 s) | přijato: jen nepohodlí, data se nemění |

## 8. Rozhodnutí autora (19. 12. 2026)

| Otázka | Rozhodnutí | Nezvolená varianta |
|---|---|---|
| **[Q 1]** Jak obnovit data | **A: převzít celý ověřený soubor** (mění postup `16` kap. 6.6.2) | B přehrát po řádcích |
| **[Q 2]** Pořadí | **A: obnova (Z3), pak doslání (Z2)** | B doslání, pak obnova |
| **[Q 3]** Kam obnovit | **A: jen na telefon bez tržeb**, povinná otázka při nastavení | B i na telefon s tržbami |
| **[Q 4]** Kam s doslanými tržbami a POK | **A: existující tabulka `nastaveni`, bez migrace** | B nová tabulka |
| **Ostrý provoz** | **po Z3**; Z2 (včetně O14) hned potom | čekat i na Z2 |
| **Časy v záloze** (kap. 2.7, po review kódu Z3a) | **A: neodmítat, varovat v náhledu**; stejné kontroly jako varování i při vytváření zálohy | B větší tolerance; C odmítat |
| **Čas nového telefonu před zálohou** (kap. 2.7, Q1) | **A: povinná otázka v náhledu, ne odmítnutí** (rozhodla řídicí session 19. 12. 2026 podle rozhodnutí autora „neodmítat“) | B odmítnout; C jen varování |
| **Rok mimo 2026–2099** (kap. 2.7, Q2) | **A: odmítá jen `dat_trzby`, `trzba.vytvoreno`, `pridelen`, `dat_odesl`; ostatní časy varují** (řídicí session 19. 12. 2026) | B všechny časy |
| **ROK_PRED_POTVRZENYM po obnově** (Z3b, Q3) | **A: obsluha smí potvrdit opsáním data, jen na pokladně obnovené ze zálohy** (autor) | B nepotvrditelný |
| **Vazba QR zaplacené před restartem řady po obnově** (Z3b) | **A: `OPRAVA_PLATBY` s prefixem `obnova;`** (autor 19. 12. 2026): trigger `QR_PO_RESTARTU` pustí jen `NEDOKONCENO`, schéma se nemění; prefix není oprávnění ke změně platby (`25` Q5) | B změna DDL triggeru |
| **Čekající tržby v náhledu celé obnovy** (kap. 2.8, R11; autor 25. 12. 2026) | **A: součty kladných a záporných částek, období a varovný text** | B navíc samostatné zaškrtnutí; C jen počet |
| **`tools/ci`** | schválena výjimka Z14d a zpřísnění Z14a a Z14b podle kap. 5 | – |

**Riziko do vydání Z2:** tržby vzniklé po poslední záloze, které zůstaly neodeslané v poškozené DB, aplikace do té doby nedošle, jen na ně trvale upozorňuje.
