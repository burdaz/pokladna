# 48 – Návrh: roční mazání tržeb a připomenutí exportu (EX1b)

Stav: **v2.1, 22. 12. 2026, po posudcích (kap. 17), schváleno autorem 22. 12. 2026: Q1 B, Q2 A, Q3 A, Q4 A (kap. 18).** Navazuje na `35` (kap. 7.6, 8, 9, 11), `40` (kap. 4.8, 5), `43` a `25` kap. 4.5. Co platí odtamtud, se neopakuje; odchylky jsou v kap. 13.

Podklad je čtení kódu na `c512e44c`. **Nic se nespouštělo**, ani DDL; výkonové údaje jsou odhady. Zkratky cest: `SQ/` = `core/src/commonMain/sqldelight/cz/ok3nko/pokladna/core/db/`, `K/` = `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/`, `S/` = `shared/src/commonMain/kotlin/cz/ok3nko/pokladna/`.

## 0. Shrnutí

- Smaže se **vždy celý nejstarší rok** podle čísla dokladu, jedinou transakcí. Těsně před tím se uloží a zpětně přečte nová kopie exportu. Obsluha potvrdí opsáním roku.
- Podmínky ověří databáze **při zápisu auditu** `ROCNI_MAZANI`. Audit je oprávnění, řádkové stráže kontrolují shodu s ním a to nejdůležitější znovu.
- Schéma **v2 = výměna 4 triggerů a 2 nové**. Tabulky ani data se nemění. Migrace je samostatná a jde přečíslovat.
- Číslo smazaného roku nevznikne znovu: řadu nedovolí založit trigger a hodiny vrácené do smazaného roku nejde potvrdit.
- Obnova dnes odmítne každou zálohu se starším schématem. Řeší to samostatný PR 2 **dřív, než v2 vznikne**.
- EX1b na schématu nezávisí a jde první.

## 1. Co se smaže a co ne

| Data | Osud |
|---|---|
| `trzba` roku Y, vše `POTVRZENA` | smaže se; kaskádou `polozka`, `pokus_odeslani` → `varovani`, `vydana_uctenka` |
| `cislo_dokladu`, `rezervace_qr` (→ `rezervace_polozka`), `ciselna_rada` roku Y | smaže se, i propadlá čísla (v exportu jsou) |
| `udalost`, `export_dat`, `uzaverka`, `predvolba`, `certifikat`, `nastaveni` | zůstává vždy |
| trezor (stavy řady) | beze změny |

**Rok drží celý** (a s ním všechny pozdější) čekající nebo odmítnutá tržba, nevyřízená QR po restartu řady a QR zaplacená před obnovou (`obnova.zaplacene_qr`). Částečné mazání se nedělá, rozbilo by `count(cislo_dokladu) = posledni`.

**Známé omezení:** tržba trvale odmítnutá FS drží svůj rok **i všechny pozdější** navždy, dokud nevznikne náprava (`46`, odložená). Nic se kvůli tomu nestaví. UI to řekne vlastním textem (kap. 11) a autor to má v Q2.

**QR přes Silvestra:** číslo je z roku Y, ale `dat_trzby` už z roku následujícího. Taková tržba patří do daňového roku, který ještě běží. Doporučeno: rok Y počká, dokud neskončí i rok jejího `dat_trzby`, tedy o rok déle (Q3).

### 1.1 Storno

| Případ | Řešení |
|---|---|
| storno i prodej v Y | zmizí spolu **jedním `DELETE`**, protože cizí klíč se kontroluje na konci příkazu |
| storno z pozdějšího roku k prodeji v Y | před smazáním převod N11: `puvodni_trzba_id` → `NULL`, důvod `PRODEJ_NEDOSTUPNY`, číslo prodeje zůstane. Výjimku už v1 má (`SQ/Trzba.sq:156-173`). `data_xml` se nemění, storno může i dál čekat na odeslání |
| storno v Y k prodeji pozdějšího roku (hodiny se vracely) | mazání se odmítne |

Po smazání databáze nehlídá zbytek ke stornování: nová vratka bez vazby projde (`SQ/Trzba.sq:120-124`), i když už zboží vráceno bylo. Dialog to říká.

## 2. Podmínky mazání

`prehled(rok)` vrací překážky pro UI, `smaz` je zkontroluje znovu ve své transakci a trigger nezávisle potřetí.

| # | Podmínka | Kde |
|---|---|---|
| 1 | režim `PLNY`, Y < rok hodin, hodiny věrohodné (`hodinyBezAuditu`) | DB + Kotlin |
| 2 | Y je nejstarší rok v `ciselna_rada` a existuje pozdější | DB |
| 3 | FS přijala tržbu **pozdějšího roku** s `dat_prij` ≥ 1. 1. Y+1 (PRODUKCE: ověřený podpis) | DB |
| 4 | nejvyšší `trzba.id`, `pokus_odeslani.id` i `rowid` čísla patří pozdějšímu roku | DB |
| 5 | vše `POTVRZENA`, žádná nevyřízená QR po restartu | DB |
| 6 | **žádná otevřená rezervace QR, ani letošní** (zákazník právě platí) | DB |
| 7 | žádná QR v `obnova.zaplacene_qr` s číslem roku Y | Kotlin (`K/export/ExportDb.kt:373`) |
| 8 | žádná tržba Y nemá `dat_trzby` v běžícím roce; Kotlin bere běžící rok nejvýš z posledního `dat_prij` FS (PRODUKCE: ověřený podpis), aby hodiny napřed nepustily QR přes Silvestra. Překážka `TRZBA_V_BEZICIM_ROCE` proto trvá až do skončení nového roku **a** prvního přijatého prodeje po něm | DB + Kotlin |
| 9 | žádné storno v Y k prodeji pozdějšího roku | DB |
| 10 | **nejnovější** ověřený, nezastaralý úplný export roku a čerstvá kontrola souboru (kap. 5) | DB + Kotlin |
| 11 | mazání nezmění výsledek blokace fronty | Kotlin, před a po |
| 12 | volné místo ≥ velikost DB + 10 MiB (růst WAL) | Kotlin |

- **Bod 3 je přísnější než `35`:** doslaná prosincová tržba by podmínku splnila, ale zmizela by i s důkazem.
- **Bod 4** drží snímek `idT`/`idC`, řezy `pokus=` v auditech, navázání uzávěrek i validátor zálohy.
- Body 3, 4 a 11 vyřeší další potvrzený letošní prodej, UI je ukazuje jako jednu překážku. Pozor na pořadí: doručí-li se po novém prodeji staré tržby, je nejvyšší pokus znovu z roku Y a je potřeba **ještě jeden** prodej.

## 3. Schéma v2 (`1.sqm`)

### 3.1 Varianty vynucení

| Varianta | Hodnocení |
|---|---|
| **(A) audit jako oprávnění, plná kontrola v jeho triggeru (doporučeno)** | drahé kontroly jednou, stráže stojí na řádek pár dotazů přes klíč; vzor N11 v projektu už je |
| (B) všechny podmínky v každé stráži (`35` kap. 8.4) | desítky tisíc opakovaných dotazů, složitější DDL |
| (C) kontrola jen v Kotlinu, stráže zrušit | jediná chyba v kódu smaže neodeslané tržby |

Všech šest triggerů je **nevyměnitelných**, i `udalost_rocni_mazani`: po migraci se smějí jen zpřísnit novým triggerem.

### 3.2 DDL

`'rok=2027;trzba_max='` má 19 znaků, `'hotovo;rok=2027;'` 16. Tvar oprávnění zůstává, protože ho čte výjimka N11.

```sql
CREATE TRIGGER udalost_rocni_mazani BEFORE INSERT ON udalost
WHEN new.typ IS 'ROCNI_MAZANI' AND NOT coalesce(length(CAST(new.detail AS BLOB)) = length(new.detail) AND (
  -- 1. oprávnění: 'rok=<Y>;trzba_max=<n>'
  EXISTS (SELECT 1 FROM (SELECT CAST(substr(new.detail, 5, 4) AS INTEGER) AS y,
                                CAST(strftime('%Y', new.cas + 3600, 'unixepoch') AS INTEGER) AS ted) x
    WHERE new.detail = 'rok=' || x.y || ';trzba_max=' || (SELECT max(id) FROM trzba)
      AND (SELECT rezim FROM db_info WHERE id = 1) = 'PLNY'
      AND x.y < x.ted AND x.y = (SELECT min(rok) FROM ciselna_rada)
      -- bod 4
      AND (SELECT rok FROM cislo_dokladu WHERE rowid = (SELECT max(rowid) FROM cislo_dokladu)) > x.y
      AND (SELECT c.rok FROM trzba t JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis
           WHERE t.id = (SELECT max(id) FROM trzba)) > x.y
      AND (SELECT c.rok FROM pokus_odeslani p JOIN trzba t ON t.id = p.trzba_id
             JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis
           WHERE p.id = (SELECT max(id) FROM pokus_odeslani)) > x.y
      -- bod 3 (1. 1. je vždy zimní čas)
      AND EXISTS (SELECT 1 FROM pokus_odeslani p JOIN trzba t ON t.id = p.trzba_id
                    JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis
                  WHERE p.stav = 'PRIJATO' AND c.rok > x.y
                    AND p.dat_prij >= CAST(strftime('%s', (x.y + 1) || '-01-01') AS INTEGER) - 3600
                    AND (p.podpis_overen IS 1 OR (SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND'))
      -- body 6, 5, 8
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE stav = 'REZERVOVANO')
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                      WHERE c.rok = x.y AND (t.stav_eet IS NOT 'POTVRZENA'
                        OR t.dat_trzby >= CAST(strftime('%s', x.ted || '-01-01') AS INTEGER) - 3600))
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c
            JOIN udalost pr ON pr.typ = 'CISLO_PROPADLO' AND pr.detail = 'porad=' || c.porad_cis || ';duvod=NEDOKONCENO;restart=1'
            JOIN udalost v ON v.id = pr.id + 1 AND v.typ = 'RESTART_RADY' AND substr(v.detail, 1, 8) = 'situace='
            WHERE c.rok = x.y AND c.ucel = 'QR' AND c.stav = 'PROPADLO' AND c.duvod_propadnuti = 'NEDOKONCENO'
              AND EXISTS (SELECT 1 FROM udalost z WHERE z.typ = 'QR_PO_RESTARTU' AND z.detail = 'zaplaceno;porad=' || c.porad_cis)
              AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.typ = 'QR_PO_RESTARTU'
                              AND (u.detail = 'odmitnuto;puvodni=' || c.porad_cis
                                   OR (substr(u.detail, 1, 6) = 'porad=' AND substr(u.detail, -10) = c.porad_cis))))
      -- bod 9
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba s ON s.porad_cis = c.porad_cis
                        JOIN trzba p ON p.id = s.puvodni_trzba_id JOIN cislo_dokladu cp ON cp.porad_cis = p.porad_cis
                      WHERE c.rok = x.y AND cp.rok > x.y)
      -- bod 10
      AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = x.y AND e.overeno IS NOT NULL
            AND e.pocet_cisel = (SELECT count(*) FROM cislo_dokladu WHERE rok = x.y)
            AND e.pocet_trzeb = (SELECT count(*) FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                                 WHERE c.rok = x.y AND t.id <= e.trzba_max)
            AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id > e.udalost_max AND (u.typ = 'OBNOVA_ZALOHY'
                            OR (u.typ = 'ROCNI_MAZANI' AND substr(u.detail, 1, 6) = 'hotovo')))))
  -- 2. konec: 'hotovo;rok=<Y>;trzeb=<t>;cisel=<c>;rady=<Z>:<posledni>[,…]'; čísla už nejsou, řady ještě ano
  OR EXISTS (SELECT 1 FROM (SELECT e.rok, e.pocet_cisel, e.trzba_max, e.udalost_max,
                 'hotovo;rok=' || e.rok || ';trzeb=' || e.pocet_trzeb || ';cisel=' || e.pocet_cisel || ';rady=' AS p
               FROM export_dat e WHERE e.overeno IS NOT NULL) e
             JOIN udalost o ON o.id = (SELECT max(id) FROM udalost)
    WHERE o.typ = 'ROCNI_MAZANI' AND substr(o.detail, 1, 19) = 'rok=' || e.rok || ';trzba_max='
      AND e.trzba_max <= CAST(substr(o.detail, 20) AS INTEGER)
      AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id > e.udalost_max AND (u.typ = 'OBNOVA_ZALOHY'
                      OR (u.typ = 'ROCNI_MAZANI' AND substr(u.detail, 1, 6) = 'hotovo')))
      AND NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = e.rok)
      AND e.pocet_cisel = (SELECT sum(posledni) FROM ciselna_rada WHERE rok = e.rok)
      AND substr(new.detail, 1, length(e.p)) = e.p
      -- konce řad: každá řada je v seznamu a délky se rovnají, takže v něm není nic navíc
      AND NOT EXISTS (SELECT 1 FROM ciselna_rada r WHERE r.rok = e.rok
            AND instr(',' || substr(new.detail, length(e.p) + 1) || ',', ',' || r.zarizeni || ':' || r.posledni || ',') = 0)
      AND length(substr(new.detail, length(e.p) + 1)) + 1
          = (SELECT sum(length(r.zarizeni || ':' || r.posledni) + 1) FROM ciselna_rada r WHERE r.rok = e.rok))), 0)
BEGIN SELECT RAISE(ABORT, 'rocni mazani: neplatny audit'); END;

-- Maže se vzestupně, proto >= (starší rok nesmí vzniknout také)
CREATE TRIGGER rada_smazany_rok BEFORE INSERT ON ciselna_rada
WHEN EXISTS (SELECT 1 FROM udalost WHERE typ = 'ROCNI_MAZANI' AND substr(detail, 1, 11) = 'hotovo;rok='
             AND CAST(substr(detail, 12, 4) AS INTEGER) >= new.rok)
BEGIN SELECT RAISE(ABORT, 'rok byl smazan'); END;

-- Náhrady dnešních stráží (DROP TRIGGER + CREATE TRIGGER), hlášky beze změny
CREATE TRIGGER trzba_nemazat BEFORE DELETE ON trzba
WHEN NOT coalesce(old.stav_eet = 'POTVRZENA' AND EXISTS (
  SELECT 1 FROM cislo_dokladu c JOIN udalost u ON u.id = (SELECT max(id) FROM udalost)
  WHERE c.porad_cis = old.porad_cis AND u.typ = 'ROCNI_MAZANI'
    AND substr(u.detail, 1, 19) = 'rok=' || c.rok || ';trzba_max=' AND old.id <= CAST(substr(u.detail, 20) AS INTEGER)
    AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = c.rok AND e.overeno IS NOT NULL)), 0)
BEGIN SELECT RAISE(ABORT, 'trzbu nelze smazat'); END;

CREATE TRIGGER rezervace_qr_nemazat BEFORE DELETE ON rezervace_qr
WHEN NOT coalesce(EXISTS (
  SELECT 1 FROM cislo_dokladu c JOIN udalost u ON u.id = (SELECT max(id) FROM udalost)
  WHERE c.porad_cis = old.porad_cis AND c.stav IS NOT 'REZERVOVANO' AND u.typ = 'ROCNI_MAZANI'
    AND substr(u.detail, 1, 19) = 'rok=' || c.rok || ';trzba_max='), 0)
BEGIN SELECT RAISE(ABORT, 'rezervaci nelze smazat'); END;

CREATE TRIGGER cislo_nemazat BEFORE DELETE ON cislo_dokladu
WHEN NOT coalesce(old.stav IS NOT 'REZERVOVANO'
  AND old.porad_cis IS NOT (SELECT porad_cis FROM cislo_dokladu WHERE rowid = (SELECT max(rowid) FROM cislo_dokladu))
  AND EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'ROCNI_MAZANI'
              AND substr(u.detail, 1, 19) = 'rok=' || old.rok || ';trzba_max='), 0)
BEGIN SELECT RAISE(ABORT, 'cislo nelze smazat'); END;

-- Řada jen po auditu 'hotovo' téhož roku (konce řad jsou už zapsané)
CREATE TRIGGER rada_nemazat BEFORE DELETE ON ciselna_rada
WHEN NOT coalesce(
  EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'ROCNI_MAZANI'
          AND substr(u.detail, 1, 16) = 'hotovo;rok=' || old.rok || ';')
  AND EXISTS (SELECT 1 FROM export_dat e WHERE e.rok = old.rok AND e.overeno IS NOT NULL), 0)
BEGIN SELECT RAISE(ABORT, 'radu nelze smazat'); END;
```

- `cislo_nemazat` porovnává číslo, ne `old.rowid`. Odpadá tím závislost na podpoře `old.rowid` v parseru SQLDelight; `c.rowid = (SELECT max(rowid) …)` už v triggerech je (`SQ/Udalost.sq:154`).
- **`hotovo` se píše před smazáním řad**, jinak by konce řad nebylo s čím porovnat. Ukončuje mazání tržeb a čísel, dovolí už jen smazat prázdné řady.
- Detail `hotovo` má nejvýš zhruba 150 znaků. Sloupec délku neomezuje, `K/log/Redakce` pracuje jen s logem, obecný limit jsem nenašel ani ve validátoru.

- **Zbytkové riziko:** stráže pustí smazání po jakémkoli platném oprávnění `rok=…`. Vlastní SQL v aplikaci by proto mohlo oprávnění zapsat, část roku smazat a potvrdit transakci bez závěrečného `hotovo`; konec transakce trigger nevidí. Brání tomu jen jediná cesta v `RocniMazaniDb` a test z kap. 3.3. Zálohu takové DB validátor odmítne (`rok=…` bez `hotovo`).

### 3.3 Migrace a kontroly

- `1.sqm` musí být **znakově shodný** s `.sq`, jinak vzniknou dva otisky téhož objektu.
- **`verifyMigrations`** poprvé něco skutečně ověří. `1.db` se nemění, přibudou `databases/2.db` a `2.sql`.
- **Otisky:** `OTISKY[2]` vygeneruje `OtiskSchematuGenerator`. `OTISKY_VYDANE[2]` se doplní až při vydání (`21`), `[1]` se nesmí změnit. `kontrola-otisku.sh` chce otisky, `.sqm` a `2.db`/`2.sql` v jednom PR.
- **`kontrola-sql-povoleno.txt`:** čtyři stráže jsou dnes nevyměnitelné. Nahradit je jde jen s řádkem `vymenitelny` a s řádkem pro `1.sqm` (`tools/ci/kontrola-sql.pl:67-92`). Řádek `vymenitelny` v seznamu **zůstane**; každou další změnu ale kontrola zachytí a vyžádá si nový řádek pro její `.sqm` s review. Potřebuje souhlas autora (Q2).
- `ROCNI_MAZANI` a mazací labely smí použít jen `K/mazani/`. **Odchylka:** místo nového pravidla v `kontrola-sql.pl` to hlídá test `MazaniJenVBalikuJvmTest` nad produkčními zdroji `core` i `shared` (jsou vstupem úlohy `:core:jvmTest`, změna kteréhokoli ho spustí znovu; kap. 15).
- **Downgrade nejde:** starší aplikace nad v2 skončí na `NovejsiSchemaException`.
- **První ostrá migrace.** Potřebuje 2× velikost DB volného místa. Snímek `pred-migraci-v1` se nemaže, takže **trvale přidá zhruba velikost DB** a obsahuje i roky smazané později.

## 4. Dopad na zálohu a obnovu

### 4.1 Starší verze schématu (PR 2, beze změny schématu)

**Stav před PR 2:** `overSchema` vrátí pro starší schéma `StarsiSchema` (`K/zaloha/ObnovaZalohyDb.kt:292`), `SnimekZalohy.over` chce aktuální verzi (`K/db/SnimekZalohy.kt:109`) a migrace v `PripravaObnovy` by selhala (`K/db/PripravaObnovy.kt:56`). `43` kap. 7 s dluhem počítá.

```text
overSchema   verze = user_version, až po shodě s manifestem A otiskem OTISKY[verze]; starší známá projde
over(...)    parametr overenaVerze z předchozího kroku; otisk podle ní
validuj      nad PŮVODNÍ verzí (v1 a v2 mají stejné tabulky)
proved       po overKopii: otevřít .tmp → migrace bez snímku + audit MIGRACE → otisk aktuální verze
             → quick_check a foreign_key_check nad .tmp (neshoda = konec, .tmp se smaže)
             → teprve potom dnešní transakce uprav(); OBNOVA_ZALOHY zůstává poslední před změnou instalace
```

- `ZalozeniDb` dostane místo `null` výslovný typ `Snimek.ZeZalohy`. **Smí ho předat jen `PripravaObnovy`** (hlídá test nad zdrojovými soubory). Provozní DB bez snímkovače dál skončí chybou „Migrace bez snímku“ (`K/db/SpravaSchematu.kt:99, 112`).
- Bez otisku výchozí verze se kopie ze zálohy nemigruje (`MigraceException`), kontrola se nepřeskočí.
- Audit `MIGRACE` má v tomto případě `snimek=zaloha`, ne název souboru, který neexistuje.
- Značka `kontrola_po_migraci` v obnovené DB zůstane, první otevření tak udělá ještě jednou synchronní `quick_check` a značku vynuluje.
- Výsledek `ObnovaVysledek.StarsiSchema` i jeho text v UI zanikly. Verze, kterou `OTISKY` neznají, končí jako `KontrolaSelhala("schema")`.
- `CteniZarizeni` nepřečte odloženou DB jiné verze (`K/zarizeni/CteniZarizeni.kt:105`) a obsluha by použitá čísla zařízení zadávala ručně. Povolit verze s otiskem v `OTISKY` a schéma čtených tabulek porovnat s nimi.
- Porovnává se **otisk syrového** `sql` z `sqlite_master` (SHA-256 jako v `OtiskSchematu`), ne DDL s normalizovanými mezerami z vlastní DB. Soubor, který se liší jen bílými znaky, je `NEZNAME_SCHEMA`.
- Při každé nové verzi schématu přidat test čtení odložené DB všech vydaných verzí.
- Přidá-li pozdější migrace sloupec, musí validátor znát verzi zdroje.

### 4.2 Validátor (PR 3)

| Pravidlo (`K/zaloha/CteniZdroje.kt`) | Řešení |
|---|---|
| nové `ROCNI_MAZANI` | viz níže |
| `QR_RESTART_VAZBA` (`:537`) | u čísel s rokem ≤ poslední smazaný nevyžadovat existenci; tvar a jediný závěr ano |
| `NEVEROHODNY_CAS_ID` (`:476`), `UDALOST_CERT_REZ` (`:383`), `UZAVERKA_NAVAZNOST` (`:510`) | beze změny, drží bod 4 kap. 2 |
| `CISLO_BEZ_TRZBY` (`:354`), `RADA_BEZ_MEZER`, `STORNO_*`, `EXPORT_MAXIMA`, `SEKVENCE` | vyhovují |

**Pravidlo `ROCNI_MAZANI`.** Záloha je nedůvěryhodný vstup a podvržené `hotovo;rok=2099` by po obnově natrvalo zablokovalo prodej. Proto:

1. zdroj v1 nesmí obsahovat žádný záznam `ROCNI_MAZANI`;
2. zdroj v2 jen dva přesné tvary z kap. 3.2;
3. za každým `rok=Y;…` následuje hned záznam s id+1 `hotovo;rok=Y;…`, samotný jeden z dvojice se odmítne;
4. Y < rok času auditu, roky ostře vzestupně;
5. neexistuje řada ani číslo s rokem ≤ poslední smazaný, existuje řada s rokem vyšším;
6. existuje přijetí FS u tržby pozdějšího roku s `dat_prij` ≥ 1. 1. po posledním smazaném roce. Podmínka po každém mazání platí (bod 3 kap. 2) a váže rok na čas FS, ne jen na čas ze souboru.

`MapaTriggeru` doplnit; mezi testovací data přidat zlatou zálohu po mazání.

### 4.3 Obnova a doslání

- Obnova přebírá celý soubor: audit `hotovo` i čítače přejdou samy. Záloha **starší než mazání** smazaný rok vrátí; musí se znovu vyexportovat a smazat.
- **Dopad na `43` kap. 3.3 (doslání, Z2):** duplicitu pozná porovnáním s `trzba`. U tržby z roku ≤ poslední smazaný to **nejde**, řádek už neexistuje. Z2 ji nesmí tiše zařadit k odeslání: buď vynechat s vysvětlením (mazal se jen rok celý potvrzený), nebo se zeptat. Rozhodne návrh Z2.

## 5. Export jako podklad

**Dnes zaručeno:** `overUlozeny` porovná SHA-256 zpětně přečtených bajtů a zastaralost znovu v transakci zápisu `overeno` (`K/export/ExportDb.kt:189-207`). „Sdíleno: Ano“ pro mazání nestačí. **Nezaručeno:** že soubor existuje i dnes. `overeno` může být měsíce staré.

**V toku mazání se proto soubor ověří znovu:**

| Varianta | Hodnocení |
|---|---|
| **(A) uložit novou kopii a zpětně ji přečíst (doporučeno)** | `zapisRocni` se stejným id → `overUlozeny`; hotový tok ukládání, v ruce je čerstvý soubor. `zapisRocni` přitom rok znovu vygeneruje a porovná otisk (`:158-160`) |
| (B) vybrat dříve uložený soubor | dokáže, že existuje právě ten; nový výběr souboru a chybové stavy. Lze doplnit později |

`NavrhMazani` vydá `core` až po shodě a platí 30 minut. Dialog ukáže čas této kontroly a doporučí uložit i zálohu; ta se nevynucuje.

Dál:

1. `zastaraly()` (`:359`) vystavit jako `internal` a volat i v transakci mazání.
2. **Aktualizace aplikace:** `zapisRocni` generuje podle `Sloupec.VERZE`, ne podle `e.verze_formatu`, a `zastaraly()` verzi nekontroluje. Po změně formátu tedy otisk nesedí. Jiná verze → nový výsledek `JinaVerzeFormatu`, shodná verze a jiný otisk → dnešní `NekonzistentniExport`. **Oba nabídnou „Vytvořit nový export“** a mazání pokračuje s ním. Verzi nepřidávat do `zastaraly()`, jinak by se po aktualizaci znovu připomínaly roky, které už obsluha uložila.
3. Audit `hotovo` zneplatní exporty ostatních let (`SQ/Udalost.sq:314`). Je to záměr, N11 mění obsah pozdějšího roku. Postupuje se od nejstaršího.

## 6. Číselná řada

| Situace | Dnešní chování | Po návrhu |
|---|---|---|
| běžný provoz | rok je v čísle, kolize nenastane | beze změny |
| **hodiny vrácené do smazaného roku** | řada chybí → `n = 1` (`K/rada/PrideleniCisla.kt:148`); v PRODUKCI zachytí jen trezor. Kontrolu hodin lze potvrdit, plyne-li rok z vlastních čísel nebo po obnově (`K/rada/KontrolaHodin.kt:181-184`) | nepotvrditelné; pojistka `rada_smazany_rok` |
| start s hodinami ve smazaném roce | trezor řadu zná, DB ne → falešný `RESTART_RADY` (`K/zarizeni/DetekceZarizeni.kt:180-190`) | `kontrolaRady` se pro rok ≤ smazaný přeskočí, prodej stojí na hodinách |
| start se správnými hodinami | porovnávají se jen roky ≥ aktuální | beze změny |
| volba Z po mazání roku−1 | `radyOd(rok−1)` ho nevrátí | bez kolize, čísla mají jiné `RR` |
| obnova, výměna telefonu | v PRODUKCI vždy nové Z, použitá se vyloučí | beze změny; `hotovo` přejde v DB |
| detekce klonu | prázdná evidence mění rozhodnutí | po mazání nikdy prázdná není (bod 4) |

```kotlin
class VstupyHodin(…, val smazanyRok: Int? = null)          // staví jediné místo, PrideleniCisla.kt:324
// predOdchylkou: rok <= smazanyRok → Neverohodne(ROK_PRED_POTVRZENYM, smazanyRok + 1, potvrditLze = false)
```

**Omezení:** odložená DB po mazání nehlásí Z použitá ve smazaném roce, jejich řady v ní už nejsou (zůstanou jen v `rady=` auditu `hotovo`, volba Z ho nečte). Pozdější čísla mají jiné `RR`, kolidovat by mohla jen čísla vydaná v nové DB s hodinami vrácenými do smazaného roku. To zastaví rok z odložené DB (pozdější rok v ní po mazání vždy zůstává), **je-li její nejvyšší rok nejvýš o 1 vyšší než rok hodin**; po obnově ze zálohy ho obsluha smí potvrdit. Vyšší rok se ignoruje (`25` kap. 4.3) a riziko zůstává.

### 6.1 Snímek `idC` a `rowid`

- Mazání `rowid` zbylých řádků nemění a nejvyšší číslo zůstává, takže se uvolněný `rowid` nepřidělí. Potvrzení času se znovu nezapisuje.
- `VACUUM INTO` podle mé znalosti `rowid` zachovává, dokumentace SQLite to nezaručuje. Ověří to test s mezerami **na začátku PR 3** (kap. 14).
- **Náhradní plán, když řádky přečísluje:** záloha po mazání by měla nižší `max(rowid)` než uložená `idC` a `NEVEROHODNY_CAS_ID` by ji odmítlo. Pravidlo se pak změní na `idC ≤ max(rowid) + součet cisel z auditů hotovo`. Víc není třeba: potvrzení z doby před obnovou se po ní nepoužije (`SQ/Udalost.sq:223`) a ostatní dotazy používají jen pořadí `rowid`. Schéma se nemění.
- `db_info_instalace_audit` nemá u `OBNOVA_ZALOHY` vazbu na čas. **Teď neměnit**, změna je jednorázová díky `db_info_instalace_spotreba` a s mazáním nesouvisí.

## 7. Čtenáři po smazání

| Čtenář | Dopad |
|---|---|
| fronta, upozornění 24 h a 48 h | žádný, `CEKA` ani `ODMITNUTA` se nemažou |
| blokace | porovnává se výsledek `VyhodnoceniBlokaci` před a po, ne surové pokusy |
| hlídání času | `existujePrijato` zajišťuje bod 3. `datPrijOvereny` může klesnout, když starou tržbu FS přijala až opakováním; nevadí, rok hlídá `smazanyRok`, v PRODUKCI i trezor. Do porovnání nepatří |
| historie, detail, účtenka | rok zmizí. Otevřený detail smazané tržby musí skončit stavem „nenalezeno“ |
| storno a vratka | číslo ze smazaného roku nabídne vratku bez vazby |
| uzávěrky | neměnné snímky zůstanou. Návrh uzávěrky z doby před mazáním se neuzavře (`Neaktualni`, porovnávají se i počty a částky). Tržby Y mimo uzávěrku se už do žádné nedostanou → upozornění v dialogu |
| přehled za období ve smazaném roce | místo nul „Tržby roku %1$d už v aplikaci nejsou.“ |
| rozběhlý neúplný nebo průběžný export | mazání mezi stránkami čtení → `Zastaraly`, nic se neuloží |
| obrazovka Export | karta zmizí, zůstane řádek o smazaném roce s názvem souboru a otiskem (z `export_dat` a auditu) |

## 8. API a algoritmus (`K/mazani/`)

```kotlin
interface RocniMazani {
    suspend fun prehled(rok: Int): MazaniVysledek<PrehledMazani>             // překážky a čísla pro UI, nic neopravňuje
    /** [ulozenaKopie] = bajty zpětně přečtené z právě uloženého souboru. */
    suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray): MazaniVysledek<NavrhMazani>
    suspend fun smaz(navrh: NavrhMazani, opsanyRok: String): MazaniVysledek<SmazanyRok>
    suspend fun smazane(): MazaniVysledek<List<SmazanyRok>>
}
class PrehledMazani(val rok: Int, val prekazky: Set<PrekazkaMazani>, val odmitnute: Int, val pocetTrzeb: Int, val pocetCisel: Int,
    val prevedeStoren: Int, val mimoUzaverku: Int, val odlozeneDb: Int, val poObnove: Boolean, val castka: Halere)
class NavrhMazani internal constructor(val prehled: PrehledMazani, val kontrolovano: Long, val nazevSouboru: String, …)
class SmazanyRok(val rok: Int, val pocetTrzeb: Int, val pocetCisel: Int, val cas: Long, val nazevSouboru: String, val otisk8: String)

enum class PrekazkaMazani { ROK_NEUKONCEN, NENI_NEJSTARSI, STARSI_ROK_NEJDE, CEKA_NA_DALSI_PRODEJ, CEKAJICI_TRZBY, ODMITNUTE_TRZBY,
    OTEVRENA_REZERVACE, NEVYRIZENA_QR, TRZBA_V_BEZICIM_ROCE, BEZ_OVERENEHO_EXPORTU, STORNO_K_POZDEJSIMU_PRODEJI }
// MazaniVysledek: Ok · Odmitnuto(překážky) · RokNeopsan · NavrhVyprsel · SouborNesouhlasi · JinaVerzeFormatu ·
//   NeverohodnyCas · MaloMista(chybiBajtu) · JenOvereni · DbNedostupna · Chyba(typ)
```

```text
smaz:  opsanyRok == rok, návrh ≤ 30 min → volné místo →
zapisovaTransakce (NonCancellable, scope mimo obrazovku):
  hodiny, překážky znovu; b1 = blokace
  audit 'rok=Y;trzba_max=n'                       # trigger ověří vše
  prevestStorna(Y) → smazatRezervace(Y) → smazatTrzby(Y) → smazatCisla(Y)
  počty == počty exportu, jinak rollback a Chyba
  audit 'hotovo;…;rady=…'                         # trigger ověří počty a konce řad
  smazatRady(Y); počet řad sedí
  b2 != b1 → rollback, CEKA_NA_DALSI_PRODEJ
po commitu: signál historii, uzávěrkám a exportu; do logu jen rok a počty
```

Mezi oběma audity se nic jiného do `udalost` nezapíše (spoléhá na to stráž i validátor). Pád uprostřed = SQLite transakci zahodí.

## 9. Potvrzení obsluhou

| Varianta | Hodnocení |
|---|---|
| **(A) opsat rok (doporučeno)** | brání omylu, bez závislosti, stejné na iPhonu. Data má FS a export je čerstvě ověřený |
| (B) navíc systémový zámek telefonu | brání nepoctivé obsluze. `KeyguardManager` je jen Android; telefon bez zámku by nesmazal nic, nebo by se kontrola přeskočila |

Kdo má odemčený telefon, může aplikaci i odinstalovat a přijít o víc, (B) proto chrání málo.

## 10. Prostředí a zkušební režim

- **Zkušební režim:** mazání i připomenutí skrýt. Tržby se v něm nikdy nepotvrdí a data smaže další zkouška.
- **Debug / playground:** mazání povolit. **Průchod před 1. 1. 2027 nejde**, `dat_prij` pochází od FS a hodinami telefonu ho neposunu. Do té doby jen testy s podvrženou odpovědí.
- **Připomenutí jen v PRODUKCI** (`ExportDb.kt:261`), v debug se ověří testem a náhledem Compose. `JEN_OVERENI`: nic.

## 11. UI

### 11.1 Mazání na kartě roku

Tlačítko je jen u stavu `Overeno` (`S/export/ExportObsah.kt:334`), sekundární, pod uložením a sdílením.

1. Klepnutí → `prehled(rok)`. Překážka se ukáže na kartě s odkazem na řešení.
2. „Nejdřív uložte čerstvou kopii“ → výběr umístění → zápis a zpětné přečtení → `navrh`.
3. Dialog: co zmizí, čas kontroly souboru, varování, pole pro rok. „Smazat“ aktivní až po shodě, výchozí fokus „Zrušit“, obsah roluje.
4. Průběh přes celou obrazovku bez Zpět. Prodej v tu chvíli stejně čeká na zápisovou transakci.
5. Výsledek jako pruh; karta zmizí a přibude řádek o smazaném roce.

Po smrti procesu se nic neopakuje, návrh se zahodí. **Nikde se neříká „smazáno z telefonu“**: zbytky mohou být ve volných stránkách databáze, WAL, snímcích `pred-migraci-*` a `pred-obnovou-*`, v odložených databázích a v souborech obsluhy.

`strings_mazani.xml`:

| Klíč | Text |
|---|---|
| `delete_year_action` | Smazat tržby roku %1$d z aplikace… |
| `delete_year_copy_first` | Před smazáním uložte čerstvou kopii exportu, nejlépe mimo telefon. Aplikace ji hned zkontroluje. Doporučujeme uložit i zálohu. |
| `delete_year_title` | Smazat rok %1$d z aplikace? |
| `delete_year_body` | Z aplikace zmizí tržby (%1$d) a čísla dokladů (%2$d) roku %3$d. Vrátit to nejde. Uzávěrky zůstanou. |
| `delete_year_proof` | Jediným podrobným dokladem roku pak bude soubor %1$s, zkontrolovaný %2$s. Seznam vydaných účtenek ani jejich popisy zboží v něm nejsou. |
| `delete_year_refunds` | Zboží z roku %1$d pak půjde vrátit jen bez vazby na prodej a aplikace neohlídá, jestli už vráceno nebylo. |
| `delete_year_converted` | Storna z pozdějších let, která ztratí vazbu na prodej: %1$d. |
| `delete_year_law` | Jak dlouho doklady uchovávat, určují daňové předpisy. Nejste-li si jistí, nemažte. |
| `delete_year_no_closure` | Tržby, které nejsou v žádné uzávěrce: %1$d. Chcete-li je v ní mít, nejdřív uzavřete směnu. |
| `delete_year_deferred` | Na telefonu jsou odložené databáze (počet: %1$d). Rok nemusí být v exportu celý. |
| `delete_year_deferred_unknown` | Nepodařilo se zjistit, zda na telefonu nejsou odložené databáze. Rok nemusí být v exportu celý. |
| `delete_year_restored` | Pokladna byla obnovena ze zálohy. Prodeje uložené až po záloze v exportu být nemusí. |
| `delete_year_type` / `delete_year_confirm` | Pro potvrzení opište rok %1$d / Smazat |
| `delete_year_progress` | Mažu rok %1$d. Nezavírejte aplikaci, prodávat půjde za chvíli. |
| `delete_year_done` | Rok %1$d je smazaný z aplikace (tržeb: %2$d). |
| `delete_year_done_others` | Exporty dalších ukončených let vytvořte znovu. |
| `delete_year_history` | Rok %1$d smazán z aplikace %2$s, tržeb: %3$d. Soubor %4$s, otisk %5$s |
| `delete_block_oldest` | Nejdřív smažte rok %1$d. |
| `delete_block_oldest_stuck` | Smazat nejde, dokud v aplikaci zůstává rok %1$d. Obsahuje tržby, které Finanční správa odmítla. |
| `delete_block_new_sale` | Smazat půjde po dalším prodeji letošního roku, který potvrdí Finanční správa. |
| `delete_block_waiting` | Rok obsahuje tržby, které čekají na odeslání nebo na potvrzení. |
| `delete_block_rejected` | Finanční správa odmítla tržby tohoto roku (počet: %1$d). Dokud nejsou zaevidované, smazat rok nejde. Oprava jejich údajů v aplikaci zatím není. |
| `delete_block_open_qr` | Právě je otevřená QR platba. Nejdřív ji dokončete nebo zrušte. |
| `delete_block_new_year_qr` | Některé QR platby s číslem roku %1$d byly zaplacené až v roce %2$d. Smazat půjde, až rok %2$d skončí a Finanční správa pak potvrdí první další prodej. |
| `delete_block_older_export` | Rok %1$d má novější ověřený export. Použijte nejnovější soubor: %2$s |
| `delete_block_refund` | Rok obsahuje storno prodeje z pozdějšího roku, proto smazat nejde. |
| `delete_err_new_export` | Uložený export neodpovídá této verzi aplikace nebo obsahu roku. Nic se nesmazalo. Vytvořte nový export. |
| `delete_err_expired` | Od kontroly souboru uplynulo víc než 30 minut. Uložte kopii znovu. |
| `delete_err_space` | Málo místa v telefonu. Uvolněte alespoň %1$d MB. |
| `delete_err_failed` | Smazání se nepodařilo. Nic se nesmazalo. |

`STARSI_ROK_NEJDE` se ukáže, když starší rok drží odmítnutá tržba nebo storno pozdějšího prodeje, aby rada „nejdřív smažte starší“ nevedla do slepé uličky (u storna obdobný text bez zmínky o FS).

**Doplněno po review PR 3 (závazné pro PR 4):**

- **Starší ověřený export:** `navrh` pro něj vrací `BEZ_OVERENEHO_EXPORTU`. Existuje-li novější ověřený nezastaralý export roku, UI místo toho ukáže `delete_block_older_export` s jeho názvem.
- **Pořadí exportů:** `relevantniExport` (`S/export/StavRoku.kt:34`) řadí podle `vytvoreno`, `core` podle `id`. Sjednotit na `id`, jinak po posunu hodin nabídne UI export, který `core` odmítne.
- **`Zastaraly` u neúplného exportu** nabídne opakování téhož exportu, ne vytvoření nového úplného (dnes `export_err_outdated` „Vytvořte nový“).
- **`navrh` volat jen s bajty zpětně přečtenými z cílového umístění**, nikdy s bajty z paměti před zápisem.
- **Po smazání znovu načíst uzávěrky a exporty** (rozpracovaný návrh uzávěrky zahodit); otevřený detail smazané tržby skončí stavem „nenalezeno“ (kap. 7).
- Skrytí ve zkušebním režimu platí podle kap. 10. Text o zbytcích dat (kap. 16) patří do `PRIVACY.md` **i** do `shared/src/commonMain/composeResources/files/zasady.md`.

### 11.2 Připomenutí a export uzávěrek (EX1b)

`core` je hotové (`pripominky()`, `odloz()`, `zapisUzaverky()`) a `shared` má příkaz `PrikazExportu.Uzaverky`. **Chybí volající:** `pripominky()` nikdo z UI nevolá a uzávěrky nemají tlačítko.

- Platí `40` kap. 5: vlastní `PripominkaExportuViewModel`, načtení v ON_RESUME a po návratu z Exportu, jeden pruh pro nejstarší rok, jen není-li kritická karta. Odložená DB ho neskrývá, jinak by telefon po poškození databáze export už nikdy nepřipomněl (změna proti návrhu, autor 22. 12. 2026).
- Pruh nedávat do `PruhProdeje` ani `ProdejViewModel`, ale jako samostatný composable pod `ProdejPruhy` (menší střet s `feat/upozorneni-obsluze`).
- Týká se jen exportu, na mazání aplikace neupozorňuje. Tlačítko „Exportovat uzávěrky“ patří nahoru na obrazovku Export (`40` kap. 4.1, 4.4).

## 12. Velikost a výkon

- **Soubor se nezmenší, ale přestane růst:** uvolněné stránky se použijí znovu, strop je zhruba dva roky dat. Jednorázově přibude snímek před migrací (kap. 3.3). `auto_vacuum` ani `secure_delete` nepřidávat.
- **Záloha se zmenší hned.** Má strop 64 MiB ZIP a 512 MiB DB (`K/zaloha/ManifestZalohy.kt:10-11`), bez mazání by na něj velká pokladna mohla narazit.
- Kontrola cizího klíče čte částečný index `trzba_storna`, ne celou tabulku (`MazaniSchemaV2Test.ciziKlicStornaCteCastecnyIndex`). Mazání proto není kvadratické.
- **Naměřeno 22. 12. 2026** (`MereniMazaniTest`, surový tok mazání, cíl byl 15 s pro 50 000 tržeb):

| Prostředí | Tržeb | Migrace 1 → 2 | Smazání roku |
|---|---|---|---|
| JVM, Mac | 10 000 (DB 16,4 MB) | 87 ms | 187 ms |
| JVM, Mac | 50 000 (DB 82,8 MB) | 535 ms | 1,73 s, z toho tržby 1,29 s |
| simulátor iOS | 10 000 | 79 ms | 245 ms |
| simulátor iOS | 50 000 | 365 ms | 1,27 s |
| emulátor Android 12 (API 31) | 50 000 | neuvedeno | asi 2,4 s |

- Ověření oprávnění v triggeru trvalo při 50 000 tržbách 55 ms. Po smazání bylo volných 9 657 z 20 714 stránek (JVM). **Skutečný telefon změřený není**, emulátor a simulátor běží na procesoru Macu.
- iOS: `beginBackgroundTask`; při ukončení se transakce vrátí.

## 13. Odchylky od `35` kap. 8

| `35` | Zde | Důvod |
|---|---|---|
| PIN nebo zámek, `OvereniObsluhy` | opsání roku | rozhodnutí autora 22. 12. |
| tvar `obnova;…`, přenos `rowid` a čítačů | vypuštěno | obnova přebírá celý soubor |
| přijetí FS v novém roce | u tržby pozdějšího roku | jinak důkaz zmizí s tržbou |
| chráněný nejvyšší `rowid` čísla | i `trzba.id` a `pokus_odeslani.id` | validátor zálohy |
| `rada_smazany_rok` na rovnost | `>=` | maže se vzestupně |
| `hotovo` po smazání řad, jen počty | před smazáním řad, s jejich konci | doklad logické řady i v auditu |
| `udalost_rocni_mazani` vyměnitelný | nevyměnitelný | je to oprávnění mazat |
| stačí dřívější `overeno` | čerstvá kopie v toku mazání | soubor už nemusí existovat |
| porovnání fronty včetně pokusů a času FS | jen výsledek blokace | bez falešných překážek |
| – | tržba v běžícím roce, letošní rezervace, odložené DB, zálohy v1, `QR_RESTART_VAZBA` | v `35` chybí |

Výjimka N11 je v `trzba_vazba_nemenna`; `trzba_data_nemenna` žádnou nemá. Komentář `SQ/Udalost.sq:14` odkazuje na špatný trigger.

## 14. Rozdělení

| PR | Obsah | Kdy |
|---|---|---|
| **1 – EX1b** | připomenutí, export uzávěrek | hned, do 0.3.0 |
| **2 – starší schéma** | obnova záloh a čtení odložených DB starší verze, testy s falešnou verzí na `Schema.version + 1`; **schéma beze změny**, ověřeno proti falešné verzi | do 0.3.0 |
| **3 – v2 a `core`** | `1.sqm`, otisky, validátor, `RocniMazani`, kontrola hodin | do 0.3.0 |
| **4 – UI mazání** | karta, dialog, průběh, texty, `PRIVACY.md` | ve stejném vydání jako PR 3 |

- **Vše jde do 0.3.0** (rozhodnutí autora, Q1 B), po jednom PR v tomto pořadí. 0.3.0 vyjde až po PR 4: PR 2 musí být v `main` před v2 a v2 nesmí vyjít bez mazání.
- **Souběh s kombinovanou platbou:** schéma nemění, ale zavádí nový tvar auditu `OPRAVA_PLATBY` (`hotovost;zaevidovano=<nové>;puvodni=<staré>`). Triggery v2 ani pravidla validátoru ho nesmí odmítnout, po smazání roku ani kvůli neexistujícímu číslu. Test v PR 3.
- **v2 se nesmí vydat bez hotového a otestovaného mazání**, proto je s ním v jednom PR.
- PR 2 a 3: koder i tester opus, bezpecak, kontrolor-eet, oponent. PR 1 a 4: designer, tester, oponent.

**První kroky PR 3, než se píše cokoli dalšího:**

- **(a) DDL naostro** (Gradle, JVM): vydaná v1 s daty → `1.sqm` → celý tok surovým SQL, úspěch i každá překážka. Ověří se tím parser SQLDelight, kaskády přes `pokus_nemazat` a `varovani_nemazat` a smazání prodeje i jeho storna jedním příkazem.
- **(b) `rowid` po `VACUUM INTO` s mezerami** na JVM, iOS a Androidu API 31. Neprojde-li, platí náhradní plán z kap. 6.1.

## 15. Testy

Kritické (opus; JVM, iOS, Android API 31):

- **`RocniMazaniTest`:** storna všech tří typů, propadlá čísla, vydané účtenky; zbylá data bajtově shodná, `integrity_check`, `foreign_key_check`; každá překážka zvlášť. QR přes Silvestra: letos odmítnuto, o rok později projde. Pořadí nový prodej → doslání starých tržeb → čeká na další prodej.
- **`MazaniStrazeTest`** (surové SQL): bez auditu, starý audit, po `hotovo`, audit jiného roku, `REPLACE`, každá podmínka auditu porušená zvlášť, NUL a `NULL`, chybějící, přebytečný i prohozený konec řady (pořadí nevadí).
  - **Po `DROP TRIGGER udalost_rocni_mazani`** a s podvrženým `rok=…`: nepotvrzená tržba, tržba nad `trzba_max`, `REZERVOVANO`, nejvyšší `rowid` a tržba nebo řada roku bez ověřeného exportu **neprojdou**; řada nejde smazat, dokud má čísla (cizí klíč). Projde propadlé číslo bez tržby a rok se zastaralým exportem, to hlídá jen trigger auditu.
- **`MazaniPadyTest`:** chyba po každém příkazu, plný disk, zrušení korutiny.
- **`MazaniCiselnaRadaTest`:** hodiny zpět do smazaného i staršího roku s trezorem, bez něj, po obnově a při startu; prodej, QR, storno a volba Z po mazání.
- **Export:** zkrácený a cizí soubor, vypršelý návrh, **jiná verze generátoru** → nový export → smazání projde.
- **`ObnovaStarsiVerzeTest`** (PR 2): zlatá záloha v1 nad falešnou v2, čekající tržba, rozdělaná QR, změněný trigger, nesouhlas `user_version` s manifestem i otiskem; `Snimek.ZeZalohy` jen v `PripravaObnovy`; provozní DB bez snímku selže. V PR 3 znovu se skutečnou v2.
- **`MigraceV2Test`:** DB vydané v0.1.0 → v2, data shodná, pád, málo místa.
- **`ZalohaPoMazaniTest`:** smazat → záloha → obnova → prodej → odeslání; obnova zálohy starší než mazání.
- **Podvrhy ve validátoru:** `hotovo;rok=2099`; `rok=` bez `hotovo` a naopak; cizí záznam mezi nimi; `ROCNI_MAZANI` ve v1; sestupné a opakované roky; Y ≥ rok auditu; zbylá řada smazaného roku; chybějící pozdější řada nebo přijetí FS.
- **Fronta:** storno po N11 má bajtově shodné `data_xml`; při odeslání nové UUID a `dat_odesl`, `prvni_zaslani=false`, nebo `true`, pokud zařízení ještě neopustilo. Totéž pro storno čekající kvůli kódu 4.

Upravit stávající: `MigraceTest`, `MigraceDoplnekTest`, `OtevreniDbTest`, `OtevreniDoplnekTest`, `OtevreniPokladnyTest`, `PoruchyOtevreniTest`, `SchemaNeodpovidaTest`, `VypisyDoplnekTest`, `PriznakKontrolaTest`, `ZaznamNeshodyTest` (falešná verze 2); `SchemaV1DoplnekTest`, `StornoSchemaTest`, `StornoTest`, `HistorieTest`, `ExportDeterminismusTest` (vkládají `ROCNI_MAZANI` přímo); `Schema1DbJvmTest`, `MapaTriggeruTest`, `ZlatySeznam`, `KontrolaHodinTest`.

V návrhu chyběly a při implementaci se upravily také:

- `VycetCheckTest.kodyUdalostiProjdou`: vkládá každý typ události, `ROCNI_MAZANI` teď hlídá vlastní trigger;
- `ObnovaStarsiVerzeTest.chybaMigraceNezmeniProvozniDb`: podvržená migrace vynechávala skutečný krok 1 → 2;
- `ObnovaVstupJvmTest.platnyRucneSestavenyZipProjde` a tři testy `ZipPodvrhyTest`: manifest měl pevné `schema = 1`, ale DB fixtury je ve verzi kódu. Obnova neshodu odmítla správně, chyba byla v testech;
- `AndroidZarizeniTest`: porovnával schéma se zlatým seznamem v1.

Navíc proti seznamu: `MazaniFrontaTest`, `ValidatorMazaniTest`, `MazaniSchemaV2Test`, `MazaniJenVBalikuJvmTest` (mazací dotazy volá jen `RocniMazaniDb`; nahrazuje pravidlo kontroly SQL z kap. 3.3, které se nepřidalo).

Ručně na emulátoru API 31: aktualizace z v0.1.0 s daty, obnova zálohy v1; průchod mazáním v playgroundu **až po 1. 1. 2027**. Na Motorole jen aktualizace, předtím uložit zálohu.

## 16. Dopad na dokumenty

- `00` řádek; `12` řádky 102, 105, 121 a termín průchodu v playgroundu; `16` kap. 4.4 a 8; `17` kap. 7; `21`; `35` kap. 8 a `40` kap. 4.8 odkaz sem; `43` kap. 3.3 (duplicita) a kap. 7; `46` (odmítnutá tržba drží rok).
- Komentáře „D1: bez výjimky“ v `SQ/CiselnaRada.sq` a `SQ/Trzba.sq`, `SQ/Export.sq:26`.
- **`PRIVACY.md`, řádky 17 a 72, větu přepsat** (i web a kopie v aplikaci):
  - cs: „Aplikace sama od sebe prodeje nemaže. Ukončený rok z ní můžete po uložení exportu smazat vy; záznam událostí a uzávěrky zůstanou. Zbytky smazaných údajů a kopie databáze uložená před aktualizací mohou v úložišti aplikace zůstat, dokud ji neodinstalujete nebo nesmažete její data.“
  - en: „The app never deletes sales on its own. After saving an export you can delete a closed year from the app; the event log and daily closings remain. Traces of deleted data and a database copy made before an update may stay in the app's storage until you uninstall the app or clear its data.“

**Rozhodnuto v návrhu:** maže se jen nejstarší rok, víc let postupně · tržby mimo uzávěrku jen upozornění · záloha jen doporučená · snímky před migrací se nemažou · zastarání exportů ostatních let bez výjimky · návrh mazání platí 30 minut.

## 17. Vypořádání posudků

| Nález | Výsledek |
|---|---|
| 1–3 rozdělení, vydání, první kroky | přijato, kap. 14; termín rozhodl autor (Q1 B) |
| 4 stáří exportu | přijato, varianta s novou kopií, kap. 5 |
| 5 podvržený audit v záloze | přijato, navíc vazba na přijetí FS, kap. 4.2 |
| 6, 7 nevyměnitelný audit, export ve strážích, `hotovo` | přijato, kap. 3.2 |
| 8 migrace zálohy | přijato, kap. 4.1 |
| 9 QR přes Silvestra | přijato, Q3 |
| 10 text a pořadí doslání | přijato, kap. 2, 11, 15 |
| 11 konce řad | přijato **se změnou pořadí**: `hotovo` před smazáním řad |
| 12, 13, 14 odložené DB, odmítnutá tržba, otevřená QR | přijato, kap. 1, 2, 4.3, 11 |
| 15 verze formátu | přijato; verze záměrně není v `zastaraly()`, kap. 5 |
| 16 `datPrijOvereny` | přijato, kap. 7 |
| 17–19 testy, playground, DDL, texty, `PRIVACY.md` | přijato; `old.rowid` se nepoužívá |
| 20 formulace Q2 | přijato |

## 18. Otázky pro autora

**Rozhodnuto autorem 22. 12. 2026:** Q1 **(B)** vše do 0.3.0, vydání se tím zdrží · Q2 **(A)** · Q3 **(A)** · Q4 **(A)**. Znění otázek a doporučení zůstává pro záznam.

**Q1. Kdy vydat mazání tržeb?** Tržby roku 2027 půjde smazat nejdřív v lednu 2028, do té doby jen zkušební ostré tržby z prosince 2026. Mazání potřebuje změnu databáze, po které se nejde vrátit ke starší verzi aplikace.
- (A) Do 0.3.0 jen připomenutí exportu a export uzávěrek. Změna databáze a mazání (PR 3 a 4) se do `main` nemergují, dokud 0.3.0 nevyjde *(doporučeno)*
- (B) Vše už do 0.3.0: změna databáze se vyzkouší, dokud má aplikaci málo lidí, ale vydání se zdrží

**Q2. Smí se upravit databázová pojistka, která dnes zakazuje smazat jakoukoli tržbu nebo číslo dokladu?** Bez toho mazat nejde. Jediná tržba, kterou Finanční správa trvale odmítla, bude mazání svého roku i všech pozdějších blokovat, dokud v aplikaci nebude oprava odmítnutých tržeb.
- (A) Ano: smazat půjde jen celý ukončený rok, který FS potvrdila a který má čerstvě zkontrolovaný export. Každou další změnu pojistky zachytí kontrola v CI a vyžádá si nový záznam a review *(doporučeno)*
- (B) Ne, tržby se nikdy nemažou; databáze poroste a velká záloha může časem narazit na limit 64 MiB

**Q3. Co s rokem, ve kterém je QR platba vystavená před silvestrovskou půlnocí a zaplacená až po ní?** Číslo dokladu má ze starého roku, ale tržba patří do nového, který ještě běží.
- (A) Starý rok půjde smazat až po skončení toho nového, tedy o rok později *(doporučeno)*
- (B) Smazat půjde hned, aplikace jen upozorní na počet a částku takových plateb

**Q4. Jak má obsluha smazání roku potvrdit?**
- (A) Opsat rok do dialogu *(doporučeno)*
- (B) Opsat rok a navíc odemknout telefon otiskem nebo kódem; chrání před nepoctivou obsluhou, ale na telefonu bez zámku by mazat nešlo

## 19. Stav PR 4 (UI, 22. 12. 2026)

Hotovo ve `shared` (`S/mazani/`, `S/export/`); v `core` přibylo jen `PrehledMazani.castka`, schéma beze změny. Kroky podle kap. 11.1; texty v `strings_mazani.xml`. Kopie jde stávajícím `TokUlozeni` s příkazem `KopiePredMazanim`, do `navrh` jdou jen bajty přečtené z cíle.

**Odchylky od kap. 7 a 11.1:**

| Návrh | Implementace | Důvod |
|---|---|---|
| překážky na kartě roku, pruh s výsledkem | vlastní obrazovka `SmazatRok`; překážky, chyby i výsledek nahoře | musí být vidět na malém displeji bez posouvání |
| tlačítko u stavu `Overeno` | jen u nejstaršího ukončeného roku; jinde na kartě věta, co smazání brání (mladší rok: „Nejdřív smažte rok X“, případně proč starší uvázl) | jinak rok nejde smazat a důvod by nebyl vidět (autor 22. 12. 2026: u neověřeného roku jen věta) |
| „Tržby roku %1$d už v aplikaci nejsou.“ v přehledu za období | jen na obrazovce mazání | přehled za období UI nemá |
| texty kap. 11.1 | navíc texty pro běžící rok, nevyřízenou QR, uváznutí kvůli stornu, neshodu souboru, čas, ověřovací režim, špatný rok, přerušení, neznámý výsledek a zrušené uložení; upravené texty dialogu a překážek po review | každý výsledek `core` má vlastní text |
| zbytky dat | texty a zásady zmiňují i kopie před obnovou a databáze odložené po poškození; web se nahrává ručně až s vydáním 0.3.0 | snímky `pred-obnovou-*`, odložené DB |

iOS: Export dat se tam nenabízí (`SouboryExportuIos` je stub), mazání tedy také ne; platí až s implementací souborů na iOS. `BlokujZpet` je na iOS prázdný.

**Rozhodnutí autora 22. 12. 2026:** souhrn ukazuje přesnou částku mazaných tržeb. `core` ji vydává v `PrehledMazani.castka` (součet `celk_trzba` roku podle čísla dokladu, storna záporně; čtecí dotaz, schéma beze změny).

**Neznámý výsledek:** nejde-li po přerušeném nebo chybovém mazání přečíst `smazane()`, UI netvrdí „nic se nesmazalo“ a příznak „maže se“ drží do úspěšného čtení.

**Celý tok nad skutečným `PokladnaCore`** (`MazaniCelyTok`, `shared/src/commonTest`): prodeje, přijetí FS surovým SQL, export přes `TokUlozeni`, kontrola kopie a smazání přes `MazaniViewModel`. Běží na **iOS simulátoru lokálně** (`:shared:iosSimulatorArm64Test`, `MazaniCelyTokIosTest`; v CI jen s `CI_IOS`) a na **Androidu jen na zařízení** (`:shared:connectedAndroidDeviceTest`, `MazaniCelyTokAndroidTest`); hostitelský test Androidu driver SQLite nemá. Kvůli tomu má iOS testovací binárka `shared` `linkerOpts("-lsqlite3")`, framework aplikace se nemění.

**Zbývá:** spuštění `MazaniCelyTokAndroidTest` na zařízení, průchod mazáním v playgroundu po 1. 1. 2027 (kap. 10). PR 1–4 jsou v `main` (#144, #147, #153, #155).
