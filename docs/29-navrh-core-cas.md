# 29 – Návrh: hlídání času zařízení proti `dat_prij` (PR 8 `feat/core-cas`)

**Stav: implementováno (PR 8, větev `feat/core-cas-impl`); odchylky od návrhu v kap. 19.** **Verze 3, 14. 12. 2026 – SCHVÁLENO autorem 14. 12. 2026 (návrh v3; O-C1–O-C8 vše varianta A, kap. 0.7, 16); implementace až po PR 6** (v1 architekt; v2 po 1. kole a v2.1 po 2., posledním kole `oponent`, `kontrolor-eet`, `bezpecak` – nic [BLOKUJE]; kap. 0.5, 0.6, 18). Zadání: `12` fáze 3 „Hlídání času zařízení proti `dat_prij`“, `16` kap. 2 (PR 8), 5.13. **Výjimku z brány S1–S5 udělil autor 14. 12. 2026** (čistý `core`, testy na JVM).

**Vazby:**

- `16` v3.8: kap. 1 (princip 7), 3.3, 3.4, 4.3 (`pokus_odeslani.odchylka_casu_s`), 5.2, 5.4 (T5, T5r), 5.9, 5.13, 6.2, 11 (U2, U8), 12 (R24), 15 (dotaz 4).
- `25` v3: kap. 0.4, 0.7, 4 (pravidla 1–6, P1 A, P2 A, 4.5, 4.6), 13 (R1, R2, R9, R14), 17.
- `18` kap. 3.3, 5 (D7); `19` kap. 3, 10; `20` kap. 0.0c (S1), 4.2; `26` D4, D5.
- `01` kap. 5.1; `03` kap. 1.3; `04` kap. 3.3, 3.5; `06` kap. 11; `17` kap. 1, 4, 5.
- Rozhraní s PR 6 dohodnuté se session PR 6 (kap. 10).

**Značení:**

- **[R]** rozhodnuto jinde;
- **[D]** drobnost, zvolena doporučená varianta;
- **[O-C n]** rozhodne autor (kap. 16);
- **[PR 6]**, **[PR 7]** požadavek na jiné PR;
- **[ODCHYLKA]** odchylka od schváleného `16`/`25`;
- **[rev]** nález review: `op` oponent, `ke` kontrolor-eet, `bz` bezpecak.

Jen návrh: signatury, pseudokód, tabulky a testy, žádný produkční kód. `16`, `25`, `12`, `00` a `CLAUDE.md` se nemění; navržené změny jsou v kap. 17.

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **Měření jen z prvního zaslání.** Měří se jen z ověřeného `Prijato` s `PrijetiFs.fsNemohlVidet = true` (= `prvni_zaslani` pokusu, R24/D7). U opakování mohl FS tutéž tržbu vidět dřív a vrátit původní `dat_prij`, což by dalo falešné „napřed“.
  - `odchylka = čas zařízení − čas FS` v celých ms, kladná znamená hodiny napřed; střed požadavku z monotónních hodin těsně kolem HTTP volání.
  - nejistota = `trvání/2 + 1 s`, při trvání nejvýš 22 s tedy nejvýš 12 s;
  - výsledek se uloží do existujícího `pokus_odeslani.odchylka_casu_s`.
- **Kotva** = poslední platné měření v paměti. Odhad času FS = kotva + uplynulý monotónní čas. Smí se extrapolovat jen u monotónních hodin, které počítají spánek: statický příznak PR 7 a navíc kontrola každým dalším měřením.
- **Pásma podle dolní meze `|o| − n`:**
  - `OK` ≤ 120 s;
  - `VAROVANI` nad 120 s, zpět pod 90 s;
  - `KRITICKE` nad 600 s;
  - jeden stav hystereze, v paměti.
- **Blokace (O-C1 A):** pravidlo **2a `ODCHYLKA_OD_FS`** v `KontrolaHodin` blokuje při živé kotvě nad 600 s.
  - **Potvrditelné za PINem.** Potvrzení zanechá audit a platí jen pro potvrzenou odchylku ±120 s a nejvýš 24 h podle `ted`. **Spotřebuje se**, jakmile hodiny jdou zase správně.
  - Zmizí samo po opravě hodin.
  - Platí i na Zaplaceno (T2a), kde obsluha potvrdí PINem (O-C7 A).
- **Po opravě hodin** splní živá kotva v pásmu `OK` pravidla 3 a 5 (jen z vlastních čísel) automaticky, s auditem potvrzení se zdrojem FS. Použije se jen kotva z tržby tohoto běhu (O-C8 A).
- **Signály z každého ověřeného `Prijato`, i opakovaného:**
  - `dat_trzby > dat_prij + 120 s` → hodiny byly při prodeji napřed (audit `zdroj=TRZBA`);
  - varování FS 4 a 5 do `StavCasu`.
- **`StavCasu`** jako `StateFlow` v `PokladnaCore.cas` + `prepocitejCas()`. Stav vlastní zápisový dispečer, takže změny jsou serializované. Nápověda (celé hodiny, AM/PM, datum) se přesouvá do `shared`.
- **Jedna definice ověřeného času FS:** platné měření s `|o| + n ≤ 300 s`. Platí pro zápis `casFs` i pro label `datPrijOvereny` (pravidlo 4); mez 300 s dohodnutá s PR 6, kap. 1.4.
- **Schéma bez změny DDL.** PR 8 upraví dva labely: `datPrijOvereny` a „první `PRIJATO` po potvrzení“ z PR 6.

### 0.2 Rozsah

- `core.cas`:
  - měření, kotva, pásma, `StavCasu`;
  - implementace `HlidaniCasu` (rozšíření implementace PR 6);
  - `AuditCasu`, jediné místo tvorby detailu `ODCHYLKA_CASU` mimo `zdroj=TREZOR`.
- `KontrolaHodin`:
  - pravidlo 2a;
  - automatické splnění pravidel 3 a 5 živou kotvou;
  - vstup `odhadFs`;
  - `DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS`, `VarovaniProdeje.OdchylkaCasu`.
- `ZapisCasuFs` (rozhraní a implementace ve `StavRadyTrezor`). Smlouva `Hodiny.monotonicMs` včetně spánku a příznak `monotonicVcetneSpanku`.
- Testy na JVM, kontroly CI (hranice `core.cas`, Z14c, Z17), lokální test duplicity na playgroundu (kap. 13).

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| fronta, T5, `zdroj=POTVRZENI`, lhůty 24/48 h | PR 6 |
| skutečné `Hodiny`, kontraktní test spánku, odběr systémových událostí změny času | PR 7 / `shared` |
| nápověda (celé hodiny, ±12 h, datum), UI pruhu, texty, Android `AUTO_TIME` | `shared`, fáze 4 (kap. 11) |
| měření z ověřovacího módu (`dat_odmit`, nepodepsané, změna parseru) | mimo v1 |
| jednostranný důkaz „hodiny pozadu“ z opakování (`dat_prij` > čas zařízení) | vypuštěno kvůli jednoduchosti (kap. 1.3) |
| ověření podpisu odpovědi (podpis kryje `Hlavicka/@dat_prij`, čtení z podepsaného uzlu) | fáze 5 (kap. 17) |

### 0.4 Co je hotové, co dělá PR 6 a co přidává PR 8

| Oblast | PR 5a (hotovo) | PR 6 | **PR 8** |
|---|---|---|---|
| kontrola hodin před prodejem | pravidla 1–6, potvrzení za PINem | – | **2a** (potvrditelné), automatické splnění 3 a 5 kotvou |
| `casFs` | čtení | zápis přes `ZapisCasuFs` (jen `fsNemohlVidet`, \|`dat_prij` − `ted`\| ≤ 300 s, PRODUKCE jen s `podpisOveren == true`) | podmínka z měření: \|o\| + n ≤ 300 s (kap. 1.4) |
| ověřený čas FS pro pravidlo 4 | label `datPrijOvereny` (\|`dat_prij` − `dat_odesl`\| ≤ 600 s) | zúží na ≤ 300 s | `odchylka_casu_s IS NOT NULL ∧ \|odchylka_casu_s\| ≤ 287` (kap. 1.4) |
| po potvrzení času | audit `potvrzeno;…` | první `PRIJATO` po potvrzení (první zaslání) → `zdroj=POTVRZENI` | label „…s vyplněným `odchylka_casu_s`“ |
| odchylka | – | `odchylka_casu_s` vždy `NULL`, `StavFronty.odchylkaCasuS` se ruší (O-C6 A; PR 6 pole nepřidá – dohodnuto, `28` v3 kap. 13.5) | měření, kotva, pásma, `StavCasu`, audit `zdroj=FS` |
| varování FS 4, 5 | – | uloží do `varovani` | `zdroj=TRZBA`, `StavCasu.varovaniFs` |
| lhůty 24/48 h | – | od `dat_trzby` podle `ted`, R14 | beze změny (kap. 7.2) |

### 0.5 Změny ve v2 (1. kolo review)

1. **Duplicita** (op 1, ke 1, bz 1): měření, kotva, pásmo, 2a, audit `zdroj=FS`, `casFs` i kontrola po potvrzení jen z prvního zaslání. `PrijetiFs.fsNemohlVidet`, nový `DuvodZahozeni.OPAKOVANI`, `odchylka_casu_s = NULL`. Lokální test na playgroundu, nová hrozba H9, dopad na `16` kap. 15 a `26` D4.
2. **O-C1 přepracována** (op 4, bz 2):
   - nová doporučená **A = 2a potvrditelné za PINem**, vázané na potvrzenou odchylku;
   - značení variant: v1 A → v2 B, v1 B → v2 C, v1 C → v2 D;
   - O-C7 bezpecaka (chybné hodiny FS) je sloučena do O-C1 A.
3. **T2a a právní posouzení** (ke 2): kap. 4.3, nová O-C7 (Zaplaceno při 2a), požadavek fáze 4 „blokace viditelná a bránící zahájení prodeje i zobrazení QR“.
4. **Průběh po opravě hodin a pravidlo 3** (ke 3): kap. 4.4, nová O-C8 (automatické splnění kotvou).
5. **`dat_trzby` × `dat_prij`** z každého ověřeného `Prijato` (bz 3), `varovaniKody` 4 a 5 (ke 5).
6. **`ZapisCasuFs`** (bz 4): `core.cas` nezná `StavRadyTrezor`.
7. **`podpisOveren: Boolean?`** (bz 5, dohodnuto s PR 6): v PRODUKCI musí být `true` pro kotvu, 2a i `casFs` (fail-closed), v PG ne.
8. **Souběh** (bz 7, op 2): stav vlastní zápisový dispečer, kotva se nikdy nemaže při `mono < kotva`, emise ze stejného snímku.
9. **Ověření spánku za běhu** (op 3): nesoulad predikce a nového měření → `zivy = false` do restartu.
10. **Přesnost** (op 6, 12): celé ms, zaokrouhlení polovinou od nuly, `MAX_TRVANI_MS = 22 000`, nejistota nejvýš 12 s. **Jedna definice ověřeného času FS** (op 11) s mezí 300 s (dohoda s PR 6) a nejistá zóna mezi `casFs` a 2a.
11. **Zjednodušení:**
    - vypuštěna detekce skoku `offsetMs` (op 8);
    - vypuštěno `StavCasu.stariS` (op 9);
    - nápověda přesunuta do `shared` (op 10);
    - hystereze jen v paměti s úplnou tabulkou přechodů (op 7).
12. **Rate-limit auditů času v paměti podle monotónních hodin** (bz 6). Opakované zahození měření jde do auditu (bz 3). Detail `ODCHYLKA_CASU` vzniká jen v `AuditCasu.kt` (+ `zdroj=TREZOR` v `AuditProdeje.kt`, bz 9).
13. **Robustnost prodeje** (op 13, 14): výjimka v odhadu → `null` + log; `ted` a mono se čtou jednou; `VarovaniProdeje.OdchylkaCasu` jen při živé kotvě.
14. **Opravy textu:** zbytkové riziko po restartu a offline (op 5, ke 4); playground blokuje podle hodin testovacího serveru (op 15); oddělené instance podle prostředí (ke 7); `dat_prij` se `Z` a zlomky (ke 6); dopad `17` kap. 4 (ke 8); Android přijímače a iOS hodiny (bz 8).
15. **Testy** rozšířeny (op 16, ke 6, ke 7, bz 3, bz 7).
16. **Dohody s PR 6** (kap. 10.1):
    - `fsNemohlVidet`, `datTrzbyS`, `ZapisCasuFs`, `podpisOveren: Boolean?`;
    - mez `casFs` a `datPrijOvereny` 300 s místo 600 s. Důvod: hodiny pozadu o 301–600 s by zapsaly `casFs` > `ted` + 300 s a pravidlo 4 by po každém `PRIJATO` blokovalo prodej.

### 0.6 Změny ve v2.1 (2. kolo review)

1. **Potvrzení 2a vyprší** (op 1, ke N1, bz 1):
   - platí jen pro `t_P ≤ ted ≤ t_P + 24 h`;
   - **spotřebuje se** prvním pásmem `OK`/`VAROVANI` živé kotvy (perzistentní značka = vynucený audit pásma) nebo `mono=NESPOLEHLIVE`;
   - text u PINu „hodiny telefonu jsou správné, čas FS ne“;
   - stopa v exportu (kap. 4.2).
2. **Potvrzení 2a výslovně kryje pravidla 3 a 5** (`kryje=`, UI ukáže jejich údaje). PIN se nenabídne, když by pak blokovalo nepotvrditelné pravidlo 4 (bz 3).
3. **O-C7 přehodnocena** (op 3, ke N2, bz 5): doporučená **A = blokovat i na T2a, obsluha potvrdí PINem**. Výjimka pro T2a je zúžená varianta B. Odložená evidence je C se třemi podmínkami kontrolora. Pravidlo 4 na T2a je zbytkové riziko R3.
4. **O-C8:** samostatné `AuditProdeje.potvrzeniKotvou` volané jen z `PrideleniCisla.kt` (Z17, bz 2), jen kotva z tržby tohoto běhu (bz 4), v `hodinyBezAuditu` bez zápisu (op 5).
5. **Kontrola `zdroj=POTVRZENI` jen pro allowlist důvodů** bez `zdroj=FS` (op 2). PR 6 ji převzal (kap. 10.1 bod 15).
6. **Spánek:** kontrola za běhu chrání až po prvním obejití, primární je statický příznak; `NESPOLEHLIVE` zneplatní potvrzení (op 4).
7. **Paměť:** `poZapisu` aktualizuje paměť ve stejné korutině bez `launch` (op 6). Potvrzení 2a je v `SnimekPameti` (op 7).
8. **Mez labelu 287** odvozená z konstant (op 8).
9. **2a neblokuje volbu Z** (op 9).
10. **Fáze 4:** obnova zálohy nepřebírá `odchylka_casu_s`; export počítá `dat_trzby − dat_prij` u každé tržby (bz 6).
11. **Dopady** na `26` D11 a `19` B-4 (bz 1. kolo 5). Dopady s mezí 300 s jsou označené k provedení hned po schválení (ke).

### 0.7 Rozhodnutí autora (v3, 14. 12. 2026)

Autor odpověděl na O-C1–O-C8 (kap. 16) přes řídicí session a návrh **schválil**. Všude varianta **A**:

| Otázka | Rozhodnutí |
|---|---|
| O-C1 | při odchylce nad mezí blokovat prodej (pravidlo 2a); obsluha smí odchylku potvrdit PINem – platnost nejvýš 24 h, jen pro tutéž odchylku (±2 min), zaniká po návratu hodin k OK/VAROVANI, audit |
| O-C2 | mez blokace 10 min (600 s) |
| O-C3 | k blokaci stačí jedno platné měření (první zaslání, ověřená odpověď) |
| O-C4 | kotva jen v paměti |
| O-C5 | `Hodiny.monotonicMs` včetně spánku: smlouva + statický příznak `monotonicVcetneSpanku` (kontraktní test na zařízení v PR 7) + kontrola každým měřením za běhu; do PR 7 jen varovat |
| O-C6 | odchylku čte UI jen z `PokladnaCore.cas` (`StavCasu`); `StavFronty.odchylkaCasuS` zrušit |
| O-C7 | i „Zaplaceno“ (T2a) při 2a blokovat, obsluha potvrdí PINem |
| O-C8 | živá kotva (\|o\| + n ≤ 120 s, měření z tržby tohoto běhu) sama splní pravidla 3 a 5 (jen `jenVlastni`) s auditem `potvrzeno;…;zdroj=FS` |

**Návrh v3 schválil autor 14. 12. 2026.** Implementace začne až po PR 6. Dopady s mezí 300 s (kap. 17: `17` kap. 1, `16` 6.2, `25` 4.1/4.4, `06` kap. 11) zařadí řídicí session do schémového PR nebo dokumentace s PR 6; v této větvi se nemění.

---

## 1. Měření odchylky

### 1.1 Vstup a vzorec

Vstupem je `PrijetiFs` z fronty (kap. 10): `ted*` v s (useknuto), `*MonoMs` monotónní ms, `datPrijS` z parseru v s (zlomky zahozeny, `18` D7). **Vše v celých ms (`Long`); dělení zaokrouhluje polovinou od nuly** (`divZ`).

```
trvaniMs    = odpovedMonoMs − odeslaniMonoMs
odchylkaMs  = (tedOdeslaniS − datPrijS) · 1000 + divZ(trvaniMs, 2)      // > 0 = hodiny zařízení napřed
nejistotaMs = divZ(trvaniMs, 2) + 1000                                   // FS přijal kdykoli během požadavku; 2× useknutí na s
odchylkaS   = divZ(odchylkaMs, 1000)                                     // jen pro pokus_odeslani.odchylka_casu_s a audit
```

**[ODCHYLKA `16` 5.13]**, s důvodem:

- **Znaménko:** kladná odchylka = hodiny napřed (pro UI a audit srozumitelnější).
- **Výchozí bod `tedOdeslaniS`, ne `dat_odesl`:** zpráva po `priprav` může čekat až 50 s.

Všechna porovnání s mezemi (2a, pásma, `casFs`) probíhají v ms nad `odchylkaMs` a `nejistotaMs`, nikdy nad zaokrouhlenými sekundami.

### 1.2 Zahození měření (`DuvodZahozeni`)

| Podmínka | Důvod | Proč |
|---|---|---|
| `!fsNemohlVidet` | `OPAKOVANI` | FS mohl tržbu vidět dřív a vrátit původní `dat_prij` (kap. 1.3) |
| PRODUKCE ∧ `podpisOveren != true` | `PODPIS` | kap. 1.5 (fail-closed, i `null`) |
| `ted*`, `datPrijS` mimo [1. 1. 2020, 1. 1. 2100) nebo `*MonoMs < 0` | `ROZSAH` | totální funkce bez přetečení (bz 3) |
| `trvaniMs < 0` | `MONO_ZPET` | vadné monotónní hodiny |
| `trvaniMs > 22 000` | `TRVANI` | mezní doba prvního pokusu ≤ 20 s (`19`, `20`) + rezerva 2 s; nejistota tím ≤ 12 s (op 12) |
| \|`(tedOdpovediS − tedOdeslaniS)·1000 − trvaniMs`\| > 2 000 | `SKOK_BEHEM_POZADAVKU` | skok reálných hodin nebo spánek během požadavku |
| `p.prostredi ≠ prostředí instance` | `PROSTREDI` | obrana (ke 7) |

Zahozené měření:

- `odchylka_casu_s = NULL`, kotva beze změny, `casFs` se nezapíše;
- do logu jde důvod (tag `Cas`);
- **≥ 3 zahození po sobě** se stejným důvodem (kromě `OPAKOVANI`, které je běžné) → audit `ODCHYLKA_CASU("zdroj=FS;zahozeno=<D>;pocet=<n>")`, nejvýš 1× za 24 h podle monotónních hodin v paměti (bz 3, 6).

### 1.3 Duplicita a opakování

- **Problém** (op 1, ke 1, bz 1): pokus doručen, odpověď ztracena (timeout, `NEDORUCENO`), opakování s novým UUID. FS páruje tržbu podle Dat (`01` kap. 3, ROZH 4) a **může vrátit původní `dat_prij`**. Chování FS neznáme (`26` D4 a dotaz 4 v `16` kap. 15 řeší POK, ne `dat_prij`). Měření by pak ukázalo falešné „napřed“ o dobu od prvního doručení, tedy `KRITICKE`, blokaci, falešný audit, falešný `casFs` a falešnou kontrolu `zdroj=POTVRZENI`.
- **Řešení:** měří se jen při `PrijetiFs.fsNemohlVidet = true`, tj. `prvni_zaslani` pokusu s `PRIJATO`. Podle R24/D7 to znamená, že žádný dřívější pokus nemohl opustit zařízení, takže FS tržbu dřív neviděl. Opakování → `OPAKOVANI`. Online prodej dává měření svým prvním pokusem; doslání fronty měření nedává.
- **Do rozhodnutí O9 (F1)** počítá PR 6 `PRERUSENO` před odesláním jako zaslání. `fsNemohlVidet` je proto někdy `false` i tam, kde by mohlo být `true`: měření se zahodí zbytečně, nikdy falešně (bezpečný směr).
- **Jednostranný důkaz z opakování** (op): `dat_prij` z opakování je ≤ skutečnému času, takže z něj jde dokázat jen „hodiny pozadu“. **Vypuštěno** [D]: hodiny pozadu už chytají pravidla 3 a 4, varianta by přidala další cestu výpočtu i testů a falešný výsledek by stejně potřebovala vyloučit.
- **Signál `dat_trzby` × `dat_prij`** (kap. 7.1) platí naopak i pro opakování: původní `dat_prij` ≥ skutečný okamžik tržby, takže `dat_trzby > dat_prij + 120 s` dokazuje hodiny napřed při prodeji.
- **Ověření na playgroundu** (lokálně, kap. 13): tatáž Data 2× s novým UUID a odstupem ≥ 10 s porovnat `dat_prij`. Výsledek doplní `26` D4. Návrh na něm nezávisí. **Výsledek (15. 12. 2026, playground):** FS vrací při opakování **nový** `dat_prij` (o 13 s pozdější při odstupu 12 s), ne původní; pro produkci předpokládáme totéž (neověřeno). Měření jen z prvního zaslání zůstává (bezpečný směr).
- **Zbytkové riziko H9:** obnova zálohy nebo klon s tržbami `CEKA`, které ztracená kopie už odeslala. První zaslání z této kopie FS „zná“, měření bude falešně napřed. Kryje to O-C1 A (potvrzení PINem) a kontrola spánku za běhu (kap. 2.3) to nemaskuje.

### 1.4 Ověřený čas FS (jedna definice) a nejistá zóna

**Ověřený čas FS** = `dat_prij` platného měření (tedy `fsNemohlVidet`, v PRODUKCI s podpisem) s `|odchylkaMs| + nejistotaMs ≤ 300 000` (`jisteDo300`). Používá se na dvou místech, sjednoceno (op 11):

- **`casFs`:** `ZaverCasu.ulozitCasFs` = PRODUKCE ∧ `jisteDo300`. `StavRadyTrezor.poPrijeti` to znovu ověří proti `ted` (≤ 300 s + rezerva 15 s).
- **Label `datPrijOvereny` (pravidlo 4):** `stav = 'PRIJATO' AND odchylka_casu_s IS NOT NULL AND abs(odchylka_casu_s) <= :mezDb`.
  - `odchylka_casu_s` se plní jen u platného měření, takže podmínka zahrnuje `fsNemohlVidet` i podpis;
  - `mezDb` se odvozuje z konstant (op 8): `MAX_NEJISTOTA_MS = MAX_TRVANI_MS/2 + 1 000 = 12 000`; `MEZ_DB_S = floor((MEZ_OVERENI_MS − MAX_NEJISTOTA_MS − 500) / 1 000) = 287` (−500 ms za zaokrouhlení na s). Nejistota se neukládá, proto konzervativně. Vazbu hlídá `DatPrijOverenyTest`;
  - opakování (`NULL`) ani pokusy před PR 8 se nepočítají; pravidlo 4 jen ztratí zdroj (bezpečný směr, `casFs` a pravidlo 3 zůstávají).

**Proč 300 s, ne 600 s** (dohoda s PR 6): pravidlo 4 blokuje při `ted < casFs − 300`.

- Kdyby se zapsal `casFs` z měření s hodinami pozadu o 301–600 s, platilo by po každém `PRIJATO` `casFs > ted + 300` a prodej by stál, dokud `ted` nedožene.
- S mezí 300 s hodiny pozadu o 300–600 s `casFs` nezapíšou vůbec. P1 pak drží pravidlo 6 a pásmo `VAROVANI`.
- Test: hodiny −590 s → po `PRIJATO` prodej neblokován.

**Nejistá zóna:**

- `casFs` a pravidlo 4 se plní jen při jistotě ≤ 300 s, 2a blokuje jen při jistotě > 600 s (`|o| − n > 600 000`);
- mezi tím se nezapisuje ani neblokuje, platí jen `VAROVANI`;
- obě podmínky leží v `VypocetCasu` a testují se na hranách 299 999/300 000/300 001 a 599 999/600 000/600 001 ms (op 6).

### 1.5 Podpis odpovědi (dohodnuto s PR 6)

- `PrijetiFs.podpisOveren: Boolean?` (v PR 6 `null`, do fáze 5 nikdy `true`).
- **PRODUKCE:** zápis `casFs`, kotva i blokace 2a vyžadují `== true`. Jinak měření `PODPIS` (fail-closed).
- **PLAYGROUND:** podpis se nevyžaduje (přijaté riziko, PG nemá ostrá data).
- Do fáze 5 se do PRODUKCE neodesílá (B-2), takže to nic nestojí; při selhání B-2 je to druhá vrstva. PR 6 přidá tripwire test pro přepnutí ostrého provozu.
- **Požadavek fáze 5:** podpis musí krýt `Hlavicka/@dat_prij` a hodnota se musí číst z podepsaného uzlu (XSW).

---

## 2. Kotva a hodiny

### 2.1 Co se čím měří

| Veličina | Hodiny |
|---|---|
| trvání, střed požadavku | monotónní |
| odhad času FS = kotva + Δmono | monotónní (se spánkem, kap. 2.3) |
| stáří kotvy | **jen monotónní** (posun `ted` ji nesmí „vypršet“) |
| `dat_trzby`, audit, lhůty | `ted`, beze změny, žádná korekce |

### 2.2 Kotva a odhad

```
Kotva(casFsMs = datPrijS·1000 + 500, monoMs = odeslaniMonoMs + divZ(trvaniMs, 2), nejistotaMs, pokusId, trzbaId)

odhad(k, tedS, monoMs, zivy):                       // čistá, totální
  if (!zivy || monoMs < k.monoMs || monoMs − k.monoMs > 24 h) → null   // kotvu NEMAZAT (souběh, op 2/bz 7)
  stariMs     = monoMs − k.monoMs
  odchylkaMs  = tedS·1000 + 500 − (k.casFsMs + stariMs)
  nejistotaMs = k.nejistotaMs + 500 + divZ(stariMs, 10 000)          // useknutí ted + drift 100 ppm (24 h → 8,6 s)
```

- Kotvu nahradí jen měření s pozdějším `monoMs` (souběh prvního pokusu z prodeje a dávky).
- Kotva se nikdy nemaže. Prošlá nebo „budoucí“ (`mono < kotva`, souběh čtení) jen nedává odhad. Restart procesu ji zruší sám.

### 2.3 Spánek: statický příznak a kontrola za běhu

- **Statický příznak:** `Hodiny.monotonicVcetneSpanku` je pevná hodnota implementace, výchozí `false`. PR 7 ho zapne až po kontraktním testu na zařízení.
  - Android: `SystemClock.elapsedRealtime()`.
  - iOS: `clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)` nebo `mach_continuous_time()`, které spánek počítají; `CLOCK_UPTIME_RAW` a `systemUptime` ne (bz 8).
  - Bez příznaku se neextrapoluje: `StavCasu` nese pásmo posledního měření (`zivy = false`) a 2a ani automatické splnění pravidel 3 a 5 neplatí.
- **Kontrola za běhu** (op 3), čistá funkce ve `vyhodnot`:
  - každé nové platné měření porovná predikci kotvy `k.casFsMs + (novaKotva.monoMs − k.monoMs)` s naměřeným `novaKotva.casFsMs`;
  - `ted` se v rozdílu neobjeví, takže změna hodin obsluhou kontrolu neovlivní;
  - nesoulad > `n1 + n2 + drift + 5 000 ms` (5 s = rozdíl uzlů FS) → `monoNespolehlive = true` až do restartu procesu: `zivy = false`, jednorázový audit `ODCHYLKA_CASU("zdroj=FS;mono=NESPOLEHLIVE;rozdil=<ms>")`. Audit zároveň **zneplatní dřívější potvrzení 2a** (kap. 4.2);
  - **mez kontroly** (op 4): falešnou blokaci po spánku neprolomí. Nové měření vyžaduje první zaslání a nová tržba vznikne až po obejití 2a (PIN) nebo z fronty. **Primární ochranou je statický příznak**, kontrola za běhu chrání až po prvním obejití.
- **Restart systému:** proces ho nepřežije, kotva zanikne sama.

### 2.4 Perzistence kotvy (O-C4)

**Jen v paměti** (doporučeno).

- Spojitost monotónních hodin po restartu procesu nejde bez identity bootu ověřit.
- Perzistentně chrání `casFs` (pravidlo 4, PRODUKCE) a pravidlo 3, a to hodiny posunuté **dozadu**.
- Potvrzení odchylky (O-C1 A) je v DB a restart přežije jen do své spotřeby nebo vypršení (kap. 4.2).

### 2.5 Zbytkové riziko (opraveno; op 5, ke 4)

- **Po restartu aplikace** (bez kotvy) nic nezachytí hodiny posunuté **dopředu** o méně než 2 h. Trvá to do prvního platného měření, tedy do prvního **online** prodeje, jehož první pokus projde. Měření je asynchronní, takže mezitím může vzniknout víc tržeb.
- **Offline** (ani jeden první pokus neprojde) to platí neomezeně. Dodatečně to odhalí jen signál `zdroj=TRZBA` (kap. 7.1) při `dat_trzby > dat_prij + 120 s` a varování FS 4 (> 2 h).
- **Po opravě hodin** se upozornění 24/48 h tržeb vzniklých s hodinami napřed podhodnotí o odchylku (`dat_trzby` v budoucnosti). Vazba na R14: PR 6 počítá tržby s `dat_trzby > ted` jako nejstarší.

---

## 3. Pásma a `StavCasu`

### 3.1 Pásma (jeden stav hystereze, v paměti; op 7)

`m` = dolní mez `max(0, |odchylkaMs| − nejistotaMs)` v ms.

| Z \ na | `OK` | `VAROVANI` | `KRITICKE` |
|---|---|---|---|
| `NEOVERENO` | `m ≤ 120 000` | `120 000 < m ≤ 600 000` | `m > 600 000` |
| `OK` | `m ≤ 120 000` | `120 000 < m ≤ 600 000` | `m > 600 000` |
| `VAROVANI` | `m ≤ 90 000` | `90 000 < m ≤ 600 000` | `m > 600 000` |
| `KRITICKE` | `m ≤ 90 000` | `90 000 < m ≤ 600 000` | `m > 600 000` |

- Do `NEOVERENO` se přejde, když není kotva ani poslední měření (nový běh).
- `KRITICKE` je bez hystereze: pásmo a 2a se nesmí rozcházet.
- Konstanty `MEZ_VAROVANI_MS = 120 000` (`06` 11), `NAVRAT_VAROVANI_MS = 90 000`, `MEZ_BLOKACE_MS = 600 000` (O-C2).
- Pásmo pro audit `zdroj=FS` se bere z tohoto jediného stavu, který `kontext` předá z paměti. DB slouží jen k detekci změny proti poslednímu auditovanému pásmu po restartu (kap. 5.2).

### 3.2 `StavCasu`

```kotlin
enum class PasmoCasu { NEOVERENO, OK, VAROVANI, KRITICKE }

/** Stav hodin proti FS (docs/29). Bez citlivých údajů. Nápovědu odvozuje shared z odchylkaS (kap. 11). */
data class StavCasu(
    val pasmo: PasmoCasu,
    val odchylkaS: Long?,        // čas zařízení − čas FS; > 0 = napřed
    val nejistotaS: Long?,
    val zivy: Boolean,           // true = přepočet z kotvy; false = jen poslední měření
    val blokujeProdej: Boolean,  // = verdikt 2a (zivy ∧ KRITICKE ∧ odchylka nepotvrzena)
    val potvrzeno: Boolean,      // KRITICKE, ale odchylka potvrzena obsluhou (O-C1 A)
    val trzbaNapredS: Long?,     // poslední zjištěné dat_trzby − dat_prij > 120 s v tomto běhu (kap. 7.1)
    val varovaniFs: Set<Int>,    // kódy 4, 5 z odpovědí v tomto běhu
)
```

- **Vlastník stavu = zápisový dispečer** (`limitedParallelism(1)`, vzor `StavRadyTrezor.poCommitu`; op 2, bz 7):
  - `odhadProKontrolu` běží v prodejní transakci na něm;
  - `kontext`/`vyhodnot` v T5 také;
  - `prepocitejCas()` na něj přepne přes `scope.launch`;
  - **`poZapisu` je `suspend`** a paměť aktualizuje jako první krok přes `withContext(zapis.dispatcher)` ve stejné korutině hned po commitu T5, bez `launch` (op 6).
  - Výběr kotvy podle `monoMs` nezávisí na pořadí. Souběžná T5 jiného pokusu může vidět paměť nejvýš o jedno měření starší (hystereze, anti-flap); to je přijatelné a pokrývá to `SoubehCasuTest`.
- **`SnimekPameti`** (op 7):
  - kotva a `maxTrzbaIdPriStartu` (O-C8);
  - pásmo, `monoNespolehlive`, limity podle mono, počet zahození;
  - **poslední potvrzení 2a** (`id`, `t_P`, `o_P`, `spotrebovano`): načte se z DB při otevření `PokladnaCore` a aktualizuje v `potvrdCasTelefonu` a při spotřebě (kap. 4.2).
- Výpočet i emise probíhají ze stejného snímku a mono se čte až uvnitř, takže se nepotřebuje zámek ani nová závislost. Log je mimo výpočet.
- **Emise:** po měření, po `prepocitejCas()` a při kontrole hodin v prodeji (`distinctUntilChanged`). Jiný časovač core nemá: `odchylkaS` se mění jen se změnou hodin nebo novou kotvou.
- **Instance:** `HlidaniCasu` a `StavCasu` patří instanci `PokladnaCore` (jedna DB a jedno prostředí). V Koinu nesmí být singleton sdílený mezi prostředími (ke 7).

---

## 4. Kdy blokovat

### 4.1 Varianty (O-C1)

| | Popis | Plus | Minus |
|---|---|---|---|
| **A (doporučeno)** | kotva + 2a, **potvrditelné za PINem**; potvrzení platí pro potvrzenou odchylku ±120 s a nejvýš 24 h, spotřebuje se návratem hodin k `OK`, audit | chyba nastavení hodin se zachytí dřív, než vznikne další tržba; únik z falešné kotvy (chyba FS, H5; duplicita po obnově, H9) bez restartu; každé obejití zanechá audit | obsluha může vědomě prodávat se špatnými hodinami (U8), nejvýš 24 h na jedno potvrzení, s auditem a pruhem `KRITICKE` |
| B | 2a nepotvrditelné (v1 A) | nejpřísnější | insider ho obejde restartem aplikace **bez stopy** (op 4); chybné hodiny FS zastaví prodej všem až do restartu (bz 2) |
| C | jen varování (v1 B) | nejjednodušší | chybné `dat_trzby` se nevratně zapíše |
| D | korigovat `dat_trzby` (v1 C) | – | **zamítnout**: dva zdroje času, nespojitost po restartu, účtenka nesouhlasí s hodinami, skrytá chyba (v1 kap. 4.3) |

Rozsah ochrany (op 4): A i B chrání až **další** tržby v témže běhu, a jen online po odpovědi. Dokud PR 7 nezapne `monotonicVcetneSpanku`, chovají se A i B jako C (jen varování).

### 4.2 Pravidlo 2a a potvrzení

| # | Podmínka | Důvod | Potvrdit lze |
|---|---|---|---|
| 1, 2 | beze změny (`25` 4.2) | | ne |
| **2a** | `odhadFs.zivy ∧ \|o\| − n > 600 000 ms` ∧ odchylka nepotvrzena | **`ODCHYLKA_OD_FS`** | **ano** (O-C1 A) |
| 3–6 | beze změny; 3 a 5 lze splnit kotvou (kap. 4.4) | | |

- **Verdikt 2a** (bz 3):
  - když 2a zasáhne, `KontrolaHodin` vyhodnotí i pravidla 3–6, jako by 2a bylo potvrzené;
  - zasáhne-li pak **nepotvrditelné pravidlo 4**, vrátí se verdikt pravidla 4 (bez tokenu). PIN se nenabídne, protože by prodej stejně neprošel;
  - jinak verdikt 2a nese `kryje` = potvrditelná pravidla 3 a 5, která by také zasáhla. `NeverohodnyCas.kryje` dostane UI a ukáže i jejich údaje (čas posledního záznamu, rok).
- **Potvrzení 2a:** běží přes `potvrdCasTelefonu(token)`.
  - Token nese `odchylkaMs` a `kryje`. Přepočet v transakci přijme jen stejný důvod, stejné `kryje` a \|o − o_token\| ≤ 120 s; okno 10 min platí beze změny.
  - Audit `NEVEROHODNY_CAS("potvrzeno;duvod=ODCHYLKA_OD_FS;ted=…;idT=…;idC=…;odchylka=<ms>;pokus=<kotva>;kryje=<D+D|->")` jde existující cestou `AuditProdeje.potvrzeniCasu` (Z17).
  - Snímek `idT`/`idC` pokryje pravidla 3 a 5, protože platí poslední potvrzení (`25` 4.5).
- **Odchylka je potvrzená** (op 1, ke N1, bz 1), když pro poslední potvrzení 2a `P` platí vše:
  1. `t_P ≤ ted ≤ t_P + 86 400`: posun hodin dozadu za `t_P` potvrzení zneplatní, posun dopředu ho jen zkrátí;
  2. \|o_teď − o_P\| ≤ 120 000 + n ms;
  3. **není spotřebované:** po `P` není audit `ODCHYLKA_CASU` `zdroj=FS;pasmo=OK|VAROVANI` ani `zdroj=FS;mono=NESPOLEHLIVE` (tři dotazy přes `posledniTypuSPrefixem`, porovnání `id`) a paměť nemá `spotrebovano`.
- **Spotřeba:** jakmile živá kotva ukáže `OK` nebo `VAROVANI` po potvrzení:
  - v paměti se nastaví `spotrebovano`;
  - při nejbližší transakci (T5 nebo prodej) se **vždy, bez anti-flapu** zapíše audit pásma `zdroj=FS;pasmo=…`. Detail tvoří `AuditCasu`, v prodeji ho zapíše `AuditProdeje`;
  - insider přepínající hodiny mezi správným časem a +15 min tak potřebuje nové potvrzení po každém prodeji se správným časem;
  - restart potvrzení přežije jen do návratu k `OK`.
- **Pořadí:** 2a před 3, aby jedno potvrzení pokrylo všechna potvrditelná pravidla.
- **Volba Z:** `hodinyVolby` rozhoduje jen podle nepotvrditelných pravidel, takže **2a volbu Z neblokuje** (op 9; test). Volba nese čas jen do auditu a první prodej po ní 2a vyhodnotí.
- **UI (fáze 4):**
  - text u PINu: „**Hodiny telefonu jsou správné, čas FS ne**“, ne „prodávat dál“;
  - tržby vzniklé pod potvrzenou odchylkou musí být v exportu dohledatelné (časové okno potvrzení + `odchylka_casu_s` jejich prvního pokusu; ke N1/N3).
- **Audit blokace:** `NEVEROHODNY_CAS("duvod=ODCHYLKA_OD_FS;ted=…;mez=<odhad FS>")`. Rate-limit 1× za 10 min **v paměti podle monotónních hodin**, aby ho nešlo zahltit posunem hodin (bz 6).
- **UI:** vede k zapnutí automatického času, **ne k opsání času FS** (op 15). Očekávaný čas nese `NeverohodnyCas.ocekavanyCas` jen pro informaci.
- **Robustnost** (op 13):
  - výjimka v `odhadProKontrolu` → `null` (pravidlo se nepoužije) + log s tagem a třídou výjimky;
  - `ted` a mono se v `predProdejem` čtou jednou a stejné `ted` jde do `dat_trzby`.
- `VarovaniProdeje.OdchylkaCasu(odchylkaS)` u `VAROVANI` jen při `zivy` (op 14).

### 4.3 Blokace po přijetí platby (ke 2, právní posouzení)

- Okamžik evidence je okamžik uskutečnění tržby (§ 16 odst. 1; `04` kap. 3.3).
- Blokace **po přijetí platby** evidenci posune: tržba nevznikne, nemá pokus, takže nevznikne ani překročení mezní doby. **§ 20 (48 h) se nepoužije a hrozí § 24** (`04` kap. 3.5).
- Precedens `26` D5: QR tržba vzniká stiskem Zaplaceno.
- **Hotově:** UI fáze 4 musí ukázat `StavCasu.blokujeProdej` dřív, než obsluha převezme hotovost, a **nedovolit zahájit prodej ani zobrazit QR** [fáze 4]. Při tomto UI 2a v `prodejHotove` zasáhne jen výjimečně: měření dorazí mezi otevřením obrazovky a potvrzením.
- **2a platí i u `zaevidujPropadlouQr` (Q3, `25`):** zaevidování propadlého QR čísla po restartu řady běží přes `prideleni`/`predProdejem` stejně jako T2a, takže 2a blokuje i ji a potvrzuje se PINem stejným tokenem (review PR 8, kontrolor-eet bod 5).
- **Zaplaceno (T2a):** měření z dávky fronty může přijít mezi zobrazením QR a stiskem. Platba už přišla. **O-C7** (přehodnoceno; op 3, ke N2, bz 5):
  - **A (doporučeno): 2a platí i na T2a, obsluha potvrdí PINem** (O-C1 A). Konzistentní, bez nové cesty kódu a auditu, zdržení desítky sekund. Pravidla 3 a 4 blokují T2a po platbě stejně, výjimka jen pro 2a by problém nevyřešila celý.
  - B: 2a se na T2a neuplatní, **zúženě** (bz 5): jen rezervace z **tohoto běhu**, vzniklá **před** prvním `KRITICKE` v běhu; audit `ODCHYLKA_CASU("zdroj=ZAPLACENO;porad=<P>;odchylka=<ms>;hotove=<hal>")`. Nová cesta a audit; bez zúžení zneužitelná (stará rezervace, `castHotove = celkem − 1 hal.`).
  - C: zapsat stisk a zaevidovat po opravě hodin s `dat_trzby = ted_po_oprave − Δmono`. Platí jen se třemi podmínkami (kontrolor): stisk trvale v DB, definovaný postup po restartu procesu (bez kotvy nejde dopočítat, pak `dat_trzby` = čas stisku jako u Q7), dopočet jen při živé kotvě v pásmu `OK`. Nejvíc kódu, evidence odložená.
- **Zbytkové riziko R3** (nepotvrditelné pravidlo 4 na T2a po platbě): hodiny pozadu za ověřeným časem FS zablokují Zaplaceno bez PINu. Řešení je oprava hodin (rychlá) a jde o chování z 5a.
  - Varianta „pravidlo 4 na T2a jen varuje s auditem“ by byla změnou 5a s novou cestou. **Nenavrhuji ji**; zvážit, pokud se problém v pilotu ukáže.
  - UI fáze 4 blokaci ukáže před zobrazením QR.

### 4.4 Průběh po opravě hodin (ke 3)

1. Hodiny byly napřed (např. +1 h). Vzniklé tržby a čísla mají čas v budoucnosti.
2. Obsluha hodiny opraví: 2a hned zmizí (kotva + Δmono), bez nové odpovědi.
3. Další prodej narazí na **pravidlo 3** `PRED_POSLEDNIM_ZAZNAMEM` (`ted` < poslední záznam − 300 s).
4. **O-C8:**
   - **A (doporučeno):** živá kotva splní potvrditelná pravidla 3 a 5 (`jenVlastni`) **automaticky**. Podmínky jsou ve stejné transakci, se stejným `ted` a snímkem jako přidělení (bz 2):
     - `zivy`;
     - `|o| + n ≤ 120 000 ms`;
     - kotva z tržby vzniklé **v tomto běhu** (`kotva.trzbaId > maxTrzbaIdPriStartu`; obnovená kopie, H9; bz 4);
     - zasahuje pravidlo 3 nebo 5 s `jenVlastni`.

     Zápis `NEVEROHODNY_CAS("potvrzeno;duvod=<D>;ted=…;idT=…;idC=…;zdroj=FS;pokus=<kotva>")` jde přes **samostatnou** `AuditProdeje.potvrzeniKotvou(…)`, volanou jen z `rada/PrideleniCisla.kt` (Z17, vzor `cisloPropadloPoRestartu`). Literál `zdroj=FS` v detailu `potvrzeno;` je povolen jen v `AuditProdeje.kt`. Stejný snímek jako PIN, takže chrání i po restartu;
   - B: PIN jako dnes (P2 A).
5. **`hodinyBezAuditu` (Q7)** automatické splnění jen vyhodnotí, **nic nezapíše** (op 5). Zápis proběhne až v `prideleni` při zaevidování.
6. Automatické splnění se netýká pravidla 6 (`OVERIT_DATUM` splní už existující `PRIJATO`) ani nepotvrditelných pravidel 1, 2, 4.
7. Automatické potvrzení (`zdroj=FS`) ani potvrzení 2a nespouští kontrolu `zdroj=POTVRZENI` v PR 6 (allowlist, kap. 10.1 bod 15).

---

## 5. Audit a evidence

### 5.1 Tvary

| Záznam | Detail | Kdy | Rate-limit |
|---|---|---|---|
| `pokus_odeslani.odchylka_casu_s` | odchylka v s (> 0 = napřed) | `PRIJATO` s platným měřením | – |
| `ODCHYLKA_CASU` | `zdroj=FS;pasmo=<P>;odchylka=<ms>;nejistota=<ms>;pokus=<id>` | změna pásma (kap. 5.2) | paměť, mono |
| `ODCHYLKA_CASU` | `zdroj=FS;zahozeno=<D>;pocet=<n>` | ≥ 3 zahození po sobě | 1× / 24 h, paměť |
| `ODCHYLKA_CASU` | `zdroj=FS;mono=NESPOLEHLIVE;rozdil=<ms>` | kap. 2.3 | 1× za běh |
| `ODCHYLKA_CASU` | `zdroj=TRZBA;pokus=<id>;napred=<s>` | kap. 7.1 | 1× / h, paměť |
| `ODCHYLKA_CASU` | `zdroj=FS;pasmo=OK\|VAROVANI;…` po potvrzení 2a | spotřeba potvrzení (kap. 4.2) | žádný (vynuceně) |
| `ODCHYLKA_CASU` | `zdroj=ZAPLACENO;porad=<P>;odchylka=<ms>;hotove=<hal>` | jen při O-C7 B | – |
| `NEVEROHODNY_CAS` | `duvod=ODCHYLKA_OD_FS;ted=…;mez=<odhad FS>` | blokovaný prodej | 1× / 10 min, paměť |
| `NEVEROHODNY_CAS` | `potvrzeno;duvod=ODCHYLKA_OD_FS;…;odchylka=…;pokus=…;kryje=…` | potvrzení 2a (kap. 4.2) | – |
| `NEVEROHODNY_CAS` | `potvrzeno;duvod=<3\|5>;…;zdroj=FS;pokus=…` | automatické splnění (kap. 4.4) | – |

- **Kdo detail tvoří a zapisuje (bz 2, bz 9, Z17):**
  - detail `ODCHYLKA_CASU` s `zdroj=FS`, `zdroj=TRZBA` a `zdroj=POTVRZENI` (PR 6) tvoří jen `cas/AuditCasu.kt` (čisté funkce, nic nezapisuje). Zapisuje ho soubor fronty v T5 (PR 6), nebo v prodejní transakci `AuditProdeje` (spotřeba potvrzení);
  - `zdroj=TREZOR` a `zdroj=ZAPLACENO` tvoří jen `prodej/AuditProdeje.kt`;
  - literál `"zdroj=FS` je povolen v `AuditCasu.kt` (`ODCHYLKA_CASU`) a v `AuditProdeje.kt` jen v `potvrzeniKotvou` (`potvrzeno;`). `"zdroj=TRZBA` jen v `AuditCasu.kt`;
  - `AuditProdeje.potvrzeniKotvou` volá jen `rada/PrideleniCisla.kt`.
- Detail tvoří jen enumy a čísla (ASCII, ≤ 200 znaků).
- **Rate-limity v paměti podle monotónních hodin** (bz 6): první výskyt v běhu se zapíše vždy, posun `ted` limit neobejde.

### 5.2 Kdy zapsat `zdroj=FS` (čistá funkce nad `KontextCasu`)

`P` = nové pásmo (kap. 3.1), `A` = pásmo posledního auditu `zdroj=FS;pasmo=` z DB.

- `A` neexistuje: zapsat, je-li `P ≠ OK`.
- `P ≠ A`:
  - `P = KRITICKE` → vždy;
  - jinak jen bez auditu pásma `P` v tomto běhu za poslední hodinu (anti-flap, mono).
- `P = A ≠ OK`: připomínka, uplynulo-li od posledního auditu v tomto běhu 24 h (mono); první měření po startu se připomínkou nezapisuje.
- **Výjimka:** existuje nespotřebované potvrzení 2a a `P ∈ {OK, VAROVANI}` → zapsat vždy (značka spotřeby, kap. 4.2).

---

## 6. Přechod letního času a formát `dat_prij`

- Vše se počítá v epoch s/ms. Offset `dat_prij` převede parser, takže přechod času výpočet neovlivní.
- **`CasDstTest`:**
  - 28. 3. 2027: `01:59:59+01:00` a `03:00:00+02:00` (rozdíl 1 s) → `OK`;
  - 31. 10. 2027: `02:30:00+02:00` a `02:30:00+01:00` (rozdíl 3 600 s): správné hodiny → `OK`, ručně ±3 600 s → `KRITICKE`;
  - kotva přes přechod → beze změny;
  - **`dat_prij` se zlomky sekund, se `Z` a s jiným offsetem** (ke 6): podle chování `EetFormat.parseDateTime` buď správný epoch, nebo `NeplatnaOdpoved` (pak se nic neměří). Test chování zafixuje.
- `CasNezavislyNaPasmuJvmTest` (`jvmTest`): tři `TimeZone.setDefault` v `try/finally`, třída se nespouští paralelně (op 16).

---

## 7. Signály z tržeb a lhůty

### 7.1 `dat_trzby` × `dat_prij`, varování 4 a 5 (bz 3, ke 5)

- Pro **každé** ověřené `Prijato` (i opakování): `datTrzbyS − datPrijS > 120` → hodiny byly při prodeji napřed.
  - Důkaz: původní `dat_prij` je ≥ skutečný okamžik tržby, useknutí ≤ 1 s.
  - Důsledek: audit `zdroj=TRZBA` (1× za h) a `StavCasu.trzbaNapredS`. Neblokuje, jde o minulou tržbu.
- `varovaniKody` 4 a 5 → `StavCasu.varovaniFs`. Bez auditu, varování jsou uložená v `varovani`.

### 7.2 Lhůty 24/48 h

Zůstávají v PR 6 (od `dat_trzby` podle `ted`, R14). Korekce odhadem FS by přinesla druhý zdroj času do fronty (D v O-C1). Zbytkové riziko podhodnocení po opravě hodin je v kap. 2.5.

---

## 8. Prostředí

| | PRODUKCE | PLAYGROUND | `JEN_OVERENI` |
|---|---|---|---|
| měření, kotva, `StavCasu` | ano, jen s `podpisOveren == true` (do fáze 5 neodesílá, B-2) | ano, bez podpisu | nic |
| 2a, automatické splnění 3 a 5 | ano | ano [D] | – |
| `casFs` | ano (`ZapisCasuFs`, ≤ 300 s) | ne | ne |

PLAYGROUND blokuje podle hodin **testovacího serveru FS**. Kdyby šly špatně, `debug` build zablokuje prodej a pomůže potvrzení PINem (op 15).

---

## 9. API

### 9.1 Balíček `core.cas`

| Soubor | Obsah |
|---|---|
| `HlidaniCasu.kt` | `internal interface HlidaniCasu`, `PrijetiFs`, `KontextCasu`, `ZaverCasu`, `UdalostCasu`, `fun interface ZapisCasuFs` (PR 6 definuje, kap. 10) |
| `HlidaniCasuImpl.kt` | část PR 6 (`casFs`, `POTVRZENI`) + PR 8 (měření, kotva, pásma, `StavCasu`) |
| `VypocetCasu.kt` | čisté a totální funkce: `zmer`, `odhad`, `pasmo`, `kontrolaSpanku`, `jisteDo300`, `jisteNad600` |
| `AuditCasu.kt` | tvary detailu a rozhodnutí o zápisu (kap. 5) |
| `StavCasu.kt` | veřejné `StavCasu`, `PasmoCasu` |

### 9.2 Signatury

```kotlin
// core.cas (rozhraní definuje PR 6; pole PR 8 vyznačena)
internal data class PrijetiFs(
    val prostredi: EetEnvironment, val pokusId: Long, val trzbaId: Long,
    val datOdeslS: Long, val datPrijS: Long,
    val tedOdeslaniS: Long, val odeslaniMonoMs: Long, val tedOdpovediS: Long, val odpovedMonoMs: Long,
    val varovaniKody: Set<Int>,          // dohodnuto
    val fsNemohlVidet: Boolean,          // dohodnuto: prvni_zaslani pokusu s PRIJATO (R24/D7)
    val datTrzbyS: Long,                 // dohodnuto: každé ověřené Prijato
    val podpisOveren: Boolean?,          // dohodnuto: v PR 6 null; PRODUKCE vyžaduje true
)
internal class KontextCasu(/* PR 6: rate-limit, potvrzení, první PRIJATO po něm */
    val posledniAuditFsPasmo: PasmoCasu?,  // DB
    val pamet: SnimekPameti,              // kotva, pásmo, monoNespolehlive, anti-flap a limity (mono), počet zahození
    val monoTed: Long,
)
internal class ZaverCasu(
    val udalosti: List<UdalostCasu>, val ulozitCasFs: Boolean,
    val mereni: Mereni, val odchylkaPokusuS: Long?,  // → ukoncit(odchylkaCasuS)
    val monoNespolehlive: Boolean,
)
internal fun interface ZapisCasuFs { fun poPrijeti(datPrijS: Long) }   // dohodnuto; implementuje StavRadyTrezor, sestaví PokladnaCore (bz 4)

internal sealed interface Mereni {
    class Platne(val odchylkaMs: Long, val nejistotaMs: Long, val kotva: Kotva) : Mereni
    class Zahozene(val duvod: DuvodZahozeni) : Mereni
}
internal enum class DuvodZahozeni { OPAKOVANI, PODPIS, ROZSAH, MONO_ZPET, TRVANI, SKOK_BEHEM_POZADAVKU, PROSTREDI }
internal class Kotva(val casFsMs: Long, val monoMs: Long, val nejistotaMs: Long, val pokusId: Long, val trzbaId: Long)
internal class OdhadFs(val odchylkaMs: Long, val nejistotaMs: Long, val zivy: Boolean,
                       val kotvaPokusId: Long, val kotvaZTohotoBehu: Boolean)   // O-C8: trzbaId > maxTrzbaIdPriStartu
internal class PotvrzeniOdchylky(val id: Long, val tS: Long, val odchylkaMs: Long, val spotrebovano: Boolean)

// HlidaniCasuImpl navíc (volá jen core): na zápisovém dispečeru
internal fun odhadProKontrolu(tedS: Long, monoMs: Long): OdhadFs?   // nikdy nehází (výjimka → null + log)
internal fun potvrzeni(): PotvrzeniOdchylky?                         // paměť (op 7); KontrolaHodin ověří i DB (kap. 4.2)
internal fun poPotvrzeni(p: PotvrzeniOdchylky)                        // z potvrdCasTelefonu po zápisu auditu
internal val stav: StateFlow<StavCasu>

// core.platform
interface Hodiny {
    fun ted(): Long
    /** Monotónní ms včetně hlubokého spánku (Android elapsedRealtime, iOS CLOCK_MONOTONIC_RAW / mach_continuous_time). */
    fun monotonicMs(): Long
    /** Pevná hodnota implementace; true jen po kontraktním testu spánku (PR 7). */
    val monotonicVcetneSpanku: Boolean get() = false
}

// PokladnaCore (veřejné)
val cas: StateFlow<StavCasu>
fun prepocitejCas()                               // shared; levné, bez DB, přepne na zápisový dispečer

// rada / prodej
internal class VstupyHodin(…, val odhadFs: OdhadFs? = null, val potvrzeni: PotvrzeniOdchylky? = null)   // platnost kap. 4.2
enum class DuvodNeverohodnehoCasu { …, ODCHYLKA_OD_FS }
class TokenPotvrzeni internal constructor(…, internal val odchylkaMs: Long? = null,
                                          internal val kryje: Set<DuvodNeverohodnehoCasu> = emptySet())
sealed interface VarovaniProdeje { …; data class OdchylkaCasu(val odchylkaS: Long) : VarovaniProdeje }
class NeverohodnyCas(val duvod, val potvrzeni, val ocekavanyCas: Long? = null,
                     val kryje: Set<DuvodNeverohodnehoCasu> = emptySet())    // bz 3: UI ukáže i údaje 3 a 5
// AuditProdeje: potvrzeniKotvou(db, duvod, ted, idT, idC, pokusId) – volá jen rada/PrideleniCisla.kt (Z17)
```

### 9.3 Pseudokód (část PR 8)

```kotlin
override fun vyhodnot(p: PrijetiFs, k: KontextCasu): ZaverCasu {             // čistá, totální (bez require/!!)
    val m = VypocetCasu.zmer(p, prostredi)
    val platne = m as? Mereni.Platne
    val nespolehlive = k.pamet.monoNespolehlive ||
        (platne != null && k.pamet.kotva?.let { VypocetCasu.kontrolaSpanku(it, platne.kotva) } == false)
    val pasmo = platne?.let { VypocetCasu.pasmo(it, k.pamet.pasmo) }
    val udalosti = buildList {
        AuditCasu.fs(pasmo, platne, p, k)?.let(::add)                         // kap. 5.2
        AuditCasu.zahozeni(m, k)?.let(::add)
        if (nespolehlive && !k.pamet.monoNespolehlive) add(AuditCasu.monoNespolehlive(…))
        AuditCasu.trzba(p, k)?.let(::add)                                     // kap. 7.1, i opakování
        addAll(castPr6(p, k, platne))                                          // POTVRZENI (kap. 10)
    }
    return ZaverCasu(udalosti, ulozitCasFs = prostredi == PRODUKCE && platne != null && VypocetCasu.jisteDo300(platne),
                     mereni = m, odchylkaPokusuS = platne?.let { divZ(it.odchylkaMs, 1000) }, monoNespolehlive = nespolehlive)
}

override suspend fun poZapisu(p: PrijetiFs, z: ZaverCasu) {                    // hned po commitu T5, NonCancellable, nikdy nehází
    try {
        withContext(zapis.dispatcher) {                                           // paměť první, ve stejné korutině, bez launch (op 6)
            pamet = pamet.po(z, p, hodiny.monotonicMs())                         // kotva (novější vyhrává), pásmo, limity, spotřeba
            emituj()
        }
        if (z.ulozitCasFs) zapisCasuFs.poPrijeti(p.datPrijS)                     // StavRadyTrezor znovu ověří (bz 4)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { log?.w { "Cas: poZapisu selhal: ${e::class.simpleName}" } }
}
```

---

## 10. Rozhraní s PR 6

### 10.1 Dohodnuto

1. **Směr volání:** fronta volá hlídání času, nikdy naopak. Hlídání času nezná frontu, transport ani `StavRadyTrezor`.
2. **Vstup jen z ověřeného `Prijato`** (UUID, prostředí, `test`/`-ff`). PRODUKCE i PG, `casFs` jen PRODUKCE, `JEN_OVERENI` nic.
3. **`PrijetiFs`:** `tedOdeslaniS`/`odeslaniMonoMs` těsně před `odesli` (po `priprav`/`jeCerstva`), `tedOdpovediS`/`odpovedMonoMs` hned po návratu, před klasifikací a T5. **`varovaniKody: Set<Int>`** (bod 1 v1).
4. **`HlidaniCasu`:**
   - `kontext(db)` (jen čtení, v T5) → `vyhodnot(p, k): ZaverCasu` (čistá) → fronta zapíše události v T5 (při T5r celé znovu);
   - `poZapisu(p, z)` po commitu v `NonCancellable`, nikdy nehází;
   - **pořadí v T5: `kontext` → `vyhodnot` → `ukoncit(odchylkaCasuS = z.odchylkaPokusuS)` + `varovani` + `potvrdit` + události** (bod 2 v1).
5. **Typy v `core.cas`** (bod 5 v1). **Zápis událostí času z T5 je v souboru fronty**, který PR 6 uvede v Z17 (bod 9 v1).
6. **Dělba:**
   - PR 6: `casFs` (≤ 300 s, bod 10), `zdroj=POTVRZENI`, `odchylka_casu_s` vždy `NULL`, `StavFronty.odchylkaCasuS` se ruší (O-C6 A; PR 6 pole nepřidá – dohodnuto, `28` v3 kap. 13.5);
   - PR 6 zapíše smlouvu `Hodiny` včetně spánku i pro backoff a limit dávky (bod 8 v1);
   - PR 8: měření, kotva, pásma, `StavCasu`, 2a, automatické splnění 3 a 5, signály tržeb.
7. **Selhání hlídání času nikdy nemění výsledek pokusu ani tržby.**
8. **Výjimka z `kontext`/`vyhodnot` v T5:**
   - rollback;
   - fronta T5 zopakuje **bez části času**: žádné události, `odchylka_casu_s = NULL`, `poZapisu` se nevolá, `casFs` se nezapíše;
   - log pevným tagem `Cas` + `T5 bez casu: <simpleName>`, bez zprávy (bz 3);
   - do T5r se nepočítá.
9. **Dopad PR 8 na label PR 6** (bod 4 v1): „první `PRIJATO` po potvrzení“ → „první `PRIJATO` po potvrzení s `odchylka_casu_s IS NOT NULL`“. Porovnání se bere z měření (\|o\| + n > 600 000 ms → `POTVRZENI`). Zahozené měření, včetně opakování, tak kontrolu nespotřebuje.
10. **`fsNemohlVidet: Boolean`** = `prvni_zaslani` pokusu s `PRIJATO` (R24/D7). Při `false`:
    - PR 6 nezapíše `casFs` a nezapočte kontrolu `zdroj=POTVRZENI` (počká na další první zaslání);
    - PR 8 měření zahodí (`OPAKOVANI`).

    Do rozhodnutí O9 (F1) se `PRERUSENO` před odesláním počítá jako zaslání (bezpečný směr, kap. 1.3).
11. **`datTrzbyS: Long`** pro každé ověřené `Prijato` (kap. 7.1).
12. **`ZapisCasuFs`:** `casFs` jde přes `fun interface ZapisCasuFs { fun poPrijeti(datPrijS: Long) }`.
    - Implementuje ho `StavRadyTrezor` a sestaví ho `PokladnaCore`; `core.cas` `StavRadyTrezor` nezná.
    - `StavRadyTrezor` znovu ověří PRODUKCE, \|`datPrijS` − `ted`\| ≤ 300 s + rezerva 15 s a rok 2026–2099; v paměti drží `max()` pod `Mutex`.
    - Z14c doplní jen název metody `poPrijeti` (bz 4).
13. **`podpisOveren: Boolean?`** (v PR 6 `null`): v PRODUKCI vyžaduje `true` zápis `casFs`, kotva i 2a (fail-closed), v PG ne (přijaté riziko). PR 6 přidá tripwire test pro přepnutí ostrého provozu (bz 5, kap. 1.5).
14. **Mez 300 s:**
    - PR 6 zúží zápis `casFs` i label `datPrijOvereny` na ≤ 300 s;
    - PR 8 obojí nahradí podmínkou `|o| + n ≤ 300 s` z platného měření (`fsNemohlVidet`, `odchylka_casu_s`; kap. 1.4);
    - pravidlo 4 se nemění;
    - test „hodiny −590 s → po `PRIJATO` prodej neblokován“.
15. **Allowlist kontroly `zdroj=POTVRZENI`** (op 2, převzato do PR 6):
    - PR 6 bere jen potvrzení s `duvod ∈ {PRED_POSLEDNIM_ZAZNAMEM, ROK_PRED_POTVRZENYM, OVERIT_DATUM}` a bez `zdroj=FS`;
    - allowlist vychází z `DuvodNeverohodnehoCasu` a `AuditProdeje.PREFIX_POTVRZENO`;
    - nový důvod (i `ODCHYLKA_OD_FS`) kontrolu nespustí, dokud se výslovně nepřidá.

    Potvrzení 2a ani automatické potvrzení kotvou (O-C8) tedy kontrolu nespouštějí.

### 10.2 Otevřené body

| # | Bod | Stav |
|---|---|---|
| 1 | `KontextCasu.pamet`: `kontext` čte i paměťový snímek (kotva, pásmo, limity podle mono, potvrzení 2a); běží na zápisovém dispečeru (T5) | interní PR 8, informativně |
| 2 | **`poZapisu` je `suspend`** a PR 6 ho volá ve stejné korutině hned po návratu T5 (bez `launch`); PR 8 v něm nejdřív aktualizuje paměť přes `withContext(zapis.dispatcher)` (op 6) | **dohodnuto s PR 6** (14. 12. 2026): fronta volá `poZapisu` v téže korutině hned po commitu T5, v `NonCancellable`, bez `launch`, obalené obranným catch; zápis do trezoru zůstává asynchronní uvnitř `ZapisCasuFs` (`28` kap. 13.2, 13.3, pseudokód 6.4) |
| 3 | `ZaverCasu` navíc `mereni` a `monoNespolehlive` (interní pole, PR 6 je jen předá do `poZapisu`) | aditivní, PR 8 doplní sám |

---

## 11. Požadavky na PR 7, `shared` a fázi 4

- **[PR 7] `Hodiny`:**
  - Android `ted = currentTimeMillis()/1000`, `monotonicMs = elapsedRealtime()`;
  - iOS `clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)` / `mach_continuous_time()`;
  - `monotonicVcetneSpanku` je pevná hodnota, `true` až po kontraktním testu na zařízení (uspat ≥ 5 min, Δmono ≈ Δreal ± 1 s).
- **[`shared`] `prepocitejCas()`:**
  - Android: dynamicky registrovaný přijímač s `RECEIVER_NOT_EXPORTED` (bz 8) pro `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`, `ACTION_DATE_CHANGED`;
  - iOS: `NSSystemClockDidChangeNotification`, `UIApplication.significantTimeChangeNotification`;
  - na obou při návratu do popředí.
- **[`shared`] nápověda z `odchylkaS`** (op 10):
  - `a = |odchylkaS|`, `r = a mod 3 600` kruhově (`min(r, 3 600 − r)`), `tol = 30 + nejistotaS`;
  - `r ≤ tol ∧ a ≥ 3 600 − tol` → „celé hodiny“: pokrývá ±1 h (pásmo, letní čas), ±12 h (AM/PM) i den + hodiny;
  - `a ≥ 23 h` → navíc „zkontrolujte datum“;
  - text vede k zapnutí automatického času. Android `AUTO_TIME == 0` je volitelný doplněk, iOS ho nezjistí.
- **[fáze 4] UI:**
  - **`StavCasu.blokujeProdej` viditelné a bránící zahájení prodeje i zobrazení QR už před platbou** (ke 2);
  - pruh `KRITICKE`/`potvrzeno`;
  - potvrzení 2a za PINem s textem „hodiny telefonu jsou správné, čas FS ne“ a s údaji pravidel z `kryje`;
  - export: tržby vzniklé pod potvrzenou odchylkou dohledatelné (okno potvrzení, `odchylka_casu_s`); u každé tržby `dat_trzby − dat_prij` (bz 6);
  - **obnova zálohy:** `odchylka_casu_s` nepřebírat (`NULL`), aby podvržená záloha (např. `dat_prij` 2099 s odchylkou 0) nepotvrditelně neblokovala pravidlem 4 (bz 6);
  - `trzbaNapredS`, `varovaniFs`;
  - export: `odchylka_casu_s` k tržbě;
  - **PIN 2a nenabízet**, když verdikt nemá token (pravidlo 4 by stejně blokovalo, kap. 4.2).
- **Doplněno při implementaci PR 8 (kap. 19, review):**
  - `StavCasu` potřebuje příznak `monoNespolehlive` (kontrola spánku, kap. 2.3), aby UI mohlo vysvětlit blokaci po `NESPOLEHLIVE`;
  - UI nesmí varování FS 5 (`dat_trzby` > 2 roky nebo před minimálním datem) vydávat za chybu hodin: může jít o D8 (minimální datum) nebo doslání starší tržby (kontrolor-eet, bod 4);
  - PIN u 2a **vynucuje `shared`**; `core` ho nevyžaduje, autoritou o platnosti potvrzení je DB (kap. 19);
  - **H10:** obnova zálohy nepřebírá `odchylka_casu_s` (`NULL`), jinak by podvržená záloha mohla nepotvrditelně blokovat pravidlem 4.

---

## 12. Schéma a CI

- **DDL beze změny.** `pokus_odeslani.odchylka_casu_s` existuje. [D] Komentář v `Pokus.sq`: znaménko a „jen `PRIJATO` prvního zaslání s platným měřením“ (`1.db` beze změny).
- **PR 8 upraví dva labely:**
  - PR 6 pro kontrolu po potvrzení (kap. 10.1 bod 9);
  - `Pokus.datPrijOvereny` na `stav = 'PRIJATO' AND odchylka_casu_s IS NOT NULL AND abs(odchylka_casu_s) <= :mezDb` (`MEZ_DB_S = 287`, kap. 1.4). Index `pokus_prijato` zůstává.
- Nové tvary detailu `udalost` (kap. 5.1) jsou bez triggeru. Potvrzení 2a i `zdroj=FS` používají existující tvar `potvrzeno;…`, který čte `SnimekPotvrzeni` (extra klíče `odchylka`, `pokus`, `kryje`, `zdroj` se ignorují; test).
- **Kontroly CI:**
  - **Z14c:** v allowlistu nově `poPrijeti` (jen `StavRadyTrezor` a obal); `core.cas` nevolá `ulozCasFs`, `ulozStavRady`, `poCommitu` ani nezná typ `StavRadyTrezor`.
  - **Z17:**
    - tvorba detailu `ODCHYLKA_CASU` jen `cas/AuditCasu.kt` (+ `TREZOR`/`ZAPLACENO` v `AuditProdeje.kt`);
    - literál `"zdroj=FS` jen `AuditCasu.kt` a `AuditProdeje.kt` (`potvrzeniKotvou`), `"zdroj=TRZBA` jen `AuditCasu.kt`;
    - volání `AuditProdeje.potvrzeniKotvou` jen `rada/PrideleniCisla.kt` (bz 2);
    - se samotestem.
  - **Zx** (číslo podle stavu po PR 6): `core/**/cas/*.kt` bez `core.fronta`, `EetOdesilac`, `io.ktor`, `udalostQueries.zapsat`, `StavRadyTrezor`. Se samotestem.
  - Lint bez nových výjimek; záměrné `catch` dostanou `@Suppress` na parametru.

---

## 13. Testy (JVM, `commonTest`; DB `JdbcSqliteDriver`)

**Pomůcky:** `FakeHodiny` rozšířit o `skok(s)` (jen `ted`), `spanek(s, monoPocita)`, `restartSystemu()` a nastavitelné `monotonicVcetneSpanku`. `PrijetiFs` z řetězce `dat_prij` přes `EetFormat.parseDateTime`.

| Třída | Případy |
|---|---|
| `VypocetMereniTest` | vzorec, znaménko, `divZ` (±0,5 s); každý `DuvodZahozeni` na hraně (22 000/22 001 ms, 2 000/2 001 ms); `dat_odesl` o 45 s starší → beze změny |
| `VypocetTotalniTest` | property test přes celý rozsah `Long` všech polí `PrijetiFs` a `Kotva`: nikdy výjimka ani přetečení, mimo rozsah `ROZSAH` |
| `NejistaZonaTest` | `jisteDo300` na 299 999/300 000/300 001 ms, `jisteNad600` na 599 999/600 000/600 001 ms (včetně nejistoty); `casFs` × 2a se nepřekrývají; **hodiny −590 s → po `PRIJATO` `casFs` nezapsán, prodej neblokován** (pravidlo 4) |
| `DatPrijOverenyTest` | label pravidla 4: `odchylka_casu_s` 287/288, `NULL` (opakování, před PR 8) se nepočítá; `MEZ_DB_S` odpovídá vzorci z `MAX_TRVANI_MS` a `MEZ_OVERENI_MS` (vazba konstant) |
| `PasmaCasuTest` | celá tabulka kap. 3.1, včetně přechodů z `KRITICKE` a `NEOVERENO` |
| `KotvaCasuTest` | odhad, drift, expirace 24 h podle mono (skok `ted` +25 h kotvu nezruší); novější měření vyhrává podle `monoMs`; `mono < kotva` → `null`, kotva zůstává; bez příznaku `zivy = false` |
| `KontrolaSpankuTest` | soulad → živá; spánek se stojícími hodinami (příznak `true`, ale chyba) → `monoNespolehlive`, audit 1×, 2a vypnuto do restartu; změna `ted` mezi měřeními kontrolu neovlivní |
| `DuplicitaTest` | `fsNemohlVidet = false` s původním `dat_prij` (o 30 min starším) → `OPAKOVANI`, `odchylka_casu_s` `NULL`, žádná kotva, `casFs`, 2a ani `POTVRZENI`; `zdroj=TRZBA` z opakování funguje |
| `SkokHodinTest` | skok +15 min → `KRITICKE` po `prepocitejCas()` i v prodeji; oprava → `OK` hned |
| `SpanekTest`, `RestartTest` | spánek 8 h s počítajícími hodinami → beze změny; restart → `NEOVERENO` |
| `SoubehCasuTest` | paralelně `poZapisu` (2 měření), `prepocitejCas` a prodej: výsledná kotva je novější, `StavCasu` odpovídá jednomu snímku, žádná ztráta; **pořadí: T5 dvou pokusů těsně po sobě – paměť po prvním `poZapisu` je aktualizovaná dřív, než se vrátí, druhá T5 vidí nejvýš o jedno měření starší stav** (op 6) |
| `KontrolaHodinKotvaTest` | 2a: pořadí, výjimka v odhadu → prodej pokračuje bez 2a + log; `ted` jednou; PG blokuje; `JEN_OVERENI` ne; **2a neblokuje volbu Z** (op 9); Q7 |
| `PotvrzeniOdchylkyTest` | token s odchylkou a `kryje`; platí ±120 s i po nové kotvě a restartu; **potvrdit → opravit hodiny → znovu posunout → znovu blokuje** (spotřeba); **po 24 h neplatí**; **hodiny dozadu za `t_P` → neplatí**; posun dopředu jen zkrátí; `mono=NESPOLEHLIVE` po potvrzení → neplatí; přepínání správně ↔ +15 min s prodejem mezi → nové potvrzení nutné; značka spotřeby zapsána bez anti-flapu (T5 i prodej) |
| `KryjePravidlaTest` | 2a + pravidlo 3 → verdikt 2a s `kryje = {3}`, jedno potvrzení pokryje obě; 2a + pravidlo 4 → verdikt pravidla 4 bez tokenu (PIN se nenabídne) (bz 3) |
| `PoOpraveHodinTest` | hodiny +1 h → prodeje → oprava → 2a zmizí → pravidlo 3: A automaticky splněno s auditem `potvrzeno;…;zdroj=FS` (O-C8 A), po restartu bez kotvy dál splněno snímkem; kotva z tržby před startem (obnovená kopie) → nesplní (bz 4); `hodinyBezAuditu` → splněno bez zápisu (op 5); B PIN |
| `ZaplacenoPriOdchylceTest` | O-C7 A: T2a při 2a → `NeverohodnyCas` s tokenem, po PINu tržba vznikne; hotově blokováno; (při O-C7 B zúžení: jen rezervace z tohoto běhu před `KRITICKE`) |
| `HlidaniCasuT5Test` | `odchylka_casu_s`; audit `zdroj=FS` (změna, anti-flap, KRITICKE vždy, připomínka 24 h podle mono, posun `ted` limit neobejde); zahození 3× → audit; výjimka v `kontext`/`vyhodnot` → POK zapsán, bez času, log s tagem; výjimka v `poZapisu` → beze změny |
| `ZapisCasuFsTest` | `StavRadyTrezor.poPrijeti` odmítne PG, mimo ±315 s, rok mimo rozsah; paměť nikdy neklesne; souběh dvou zápisů |
| `PodpisOverenTest` | PRODUKCE s `null`/`false` → `PODPIS` (bez kotvy, 2a i `casFs`), s `true` → měření; PG s `null` → měření |
| `SignalyTrzebTest` | `dat_trzby − dat_prij` = 120/121 s; varování 4 a 5 → `varovaniFs` |
| `InstanceProstrediTest` | dvě instance (PRODUKCE + PG): PG `PrijetiFs` v produkční instanci → `PROSTREDI`, stavy oddělené |
| `CasDstTest`, `CasNezavislyNaPasmuJvmTest` | kap. 6 |
| `StavCasuFlowTest` | emise; `blokujeProdej` = verdikt 2a (property test s vypnutými pravidly 1 a 3–6, jen 2a) |
| samotesty Z14c, Z17, Zx | porušení a povolené tvary |

**Lokálně proti playgroundu** (`EET_PLAYGROUND=1`, rozšíření `PlaygroundIT` v `eet`): tatáž Data 2× s novým UUID a odstupem ≥ 10 s, zapsat oba `dat_prij` do výpisu (bez assertu). Výsledek doplní `26` D4 (kap. 1.3).

---

## 14. Hrozby a rizika (pro `bezpecak`)

| # | Hrozba / riziko | Opatření | Zbytek |
|---|---|---|---|
| H1 | U8 posune hodiny za běhu | 2a; potvrzení jen PINem, nejvýš 24 h, spotřebuje se návratem k `OK`; audit, pruh | vědomé potvrzení: tržby nejvýš 24 h, dohledatelné v exportu |
| H1b | U8 přepíná hodiny správně ↔ +15 min, aby jedním PINem umlčel 2a (op 1, ke N1, bz 1) | spotřeba potvrzení prvním `OK`/`VAROVANI` (vynucená značka) | každé přepnutí = nový PIN a audit |
| H2 | U8 posune hodiny a restartuje aplikaci | potvrzení v DB přežije jen do spotřeby nebo 24 h a musí odpovídat odchylce; bez kotvy chrání až první platné měření | tržby do prvního online měření (kap. 2.5) |
| H3 | U8 offline | pravidla 3, 4; `zdroj=TRZBA` a varování 4 po doslání | posun dopředu < 2 min neodhalitelný, 2 min – 2 h jen dodatečně |
| H4 | U2 podvržená odpověď → falešná kotva | ověřené `Prijato`, TLS, `podpisOveren` v PRODUKCI; únik PINem nebo restartem | PG do fáze 5 bez podpisu |
| H5 | chybné hodiny uzlu FS → hromadná blokace (bz 2) | potvrzení PINem (O-C1 A), kontrola spánku za běhu nesoulad s jiným uzlem odhalí | – |
| H6 | `monotonicMs` nepočítá spánek | **primárně statický příznak** (kontraktní test PR 7); kontrola za běhu (op 3) chrání až po prvním obejití (PIN nebo měření z fronty), pak zneplatní potvrzení; stáří ≤ 24 h | falešná blokace po spánku do PINu (op 4) |
| H7 | zahlcení auditu | rate-limity v paměti podle mono, skok se neaudituje | `NEVEROHODNY_CAS` z 5a dál podle `ted` (jen spam, každý zápis = akce obsluhy) |
| H8 | únik údajů | detail jen enumy a čísla | – |
| **H9** | **duplicita: FS vrátí původní `dat_prij`** (op 1, ke 1, bz 1) | měření jen z prvního zaslání; `zdroj=TRZBA` bezpečné i pro opakování; O-C8 jen z kotvy tohoto běhu | obnova nebo klon s odeslanými `CEKA` → únik PINem (kap. 1.3) |
| H10 | podvržená záloha s `dat_prij` 2099 → nepotvrditelná blokace pravidlem 4 (bz 6) | fáze 4: obnova nepřebírá `odchylka_casu_s` | – |
| H11 | automatická cesta k zápisu oprávnění `potvrzeno;` (O-C8; bz 2) | samostatná `potvrzeniKotvou`, jediný volající, podmínky v transakci, Z17 se samotestem | – |
| R1 | blokace po přijetí platby (§ 16, § 20, § 24; ke 2) | UI blokuje před platbou; T2a podle O-C7 (A: PIN) | hotově i T2a jen výjimečně (kap. 4.3) |
| R2 | po opravě hodin podhodnocené lhůty 24/48 h (ke 4) | R14 v PR 6 | přijato |
| R3 | nepotvrditelné pravidlo 4 blokuje Zaplaceno po platbě (op 3, ke N2) | oprava hodin; UI ukáže blokaci před QR | přijato (chování 5a); varianta „na T2a jen varuje“ zvážit po pilotu |

---

## 15. Commity, závislosti, agenti

- **Závislosti:** PR 6 ve `main`; čisté části (kap. 13, výpočty) lze dělat dřív. PR 7 není podmínkou: bez příznaku se neblokuje ani nesplňuje automaticky.
- **Commity:**
  1. `feat(core): výpočet odchylky času a pásma`;
  2. `feat(core): kotva času, kontrola spánku a StavCasu`;
  3. `feat(core): odchylka v T5, audit a signály tržeb`;
  4. `feat(core): ZapisCasuFs ve StavRadyTrezor`;
  5. `feat(core): pravidlo hodin ODCHYLKA_OD_FS a potvrzení`;
  6. `chore(ci): Z14c, Z17 a hranice balíčku cas`;
  7. `test(eet): PlaygroundIT dat_prij u opakování`.
- **Agenti:**
  - review návrhu hotové (2 kola), čeká se na rozhodnutí autora;
  - pak `koder` (opus), `tester`;
  - review diffu všemi třemi;
  - nakonec `dokumentarista`.

---

## 16. Otázky pro autora

**Rozhodnuto 14. 12. 2026: všechny otázky varianta A (kap. 0.7).**

Finální znění po 2. kole review. Každá otázka je srozumitelná sama o sobě; doporučená varianta je první.

**O-C1 – Co má pokladna udělat, když se hodiny telefonu liší od času serveru FS o víc než mez (O-C2)?**

- **A (doporučeno): zablokovat další prodej, obsluha smí odchylku potvrdit PINem.**
  - Potvrzení platí nejvýš 24 h a jen pro tutéž odchylku (±2 min).
  - Zanikne, jakmile hodiny jdou zase správně.
  - Zapíše se do auditu.

  Chybný čas se nezapíše do neměnných Dat, chyba serveru FS nezastaví prodej a každé obejití je dohledatelné.
- B: zablokovat bez možnosti potvrzení. Insider blokaci obejde restartem aplikace bez stopy a chybné hodiny FS zastaví prodej všem.
- C: jen varovat. Chybný čas tržby se nevratně zapíše.
- D: opravit čas tržby odhadem z času FS. Nedoporučeno: dva zdroje času, nespojitost po restartu, účtenka nesouhlasí s hodinami.

**O-C2 – Od jaké odchylky hodin od času FS se má prodej blokovat?**

- **A (doporučeno): 10 min (600 s).** Ručně nastavené hodiny se trefí na minuty, víc než 10 min je skoro vždy chyba nastavení (pásmo, datum, AM/PM).
- B: 5 min. Přísnější, víc zásahů u ručně nastavených hodin.
- C: 1 h. Jen hrubé chyby, menší posuny jen varují.

**O-C3 – Stačí k blokaci jedno měření času z odpovědi FS?**

- **A (doporučeno): ano.** Jde o ověřenou odpověď na první zaslání tržby. Při chybném měření pomůže potvrzení PINem (O-C1 A).
- B: ne, vyžadovat dvě nezávislá měření. Při blokaci nové tržby nevznikají, takže by se blokovalo jen s neprázdnou frontou.

**O-C4 – Má si pokladna pamatovat referenční čas FS (kotvu) i po restartu aplikace?**

- **A (doporučeno): ne, jen v paměti.** Po restartu nejde bezpečně ověřit, že monotónní hodiny běží dál. Potvrzení odchylky je v DB a ochranu před hodinami pozadu drží pravidla 3 a 4.
- B: ano, uložit s identitou spuštění systému. Chrání i po restartu, ale stojí víc kódu a nese riziko falešné blokace.

**O-C5 – Jak zajistit, že referenční čas nezkreslí uspání telefonu?**

- **A (doporučeno):** platforma deklaruje hodiny počítající spánek. Blokace platí až po kontraktním testu na zařízení (PR 7), každé další měření to navíc ověří a při nesouladu se blokace vypne.
- B: jen deklarace a test na zařízení, bez kontroly za běhu.
- C: zahodit referenční čas při každém uspání. Na stánku telefon spí mezi prodeji, takže by blokace prakticky neplatila.

**O-C6 – Kde má UI číst odchylku hodin?**

- **A (doporučeno): jen ze stavu času (`PokladnaCore.cas`), pole `StavFronty.odchylkaCasuS` zrušit.** Jeden zdroj pravdy.
- B: ponechat i ve stavu fronty a plnit ho ze stavu času. Dvě místa pravdy.

**O-C7 – Co když zákazník QR platbu už zaplatil a při stisku „Zaplaceno“ zjistí pokladna velkou odchylku hodin?**

- **A (doporučeno): blokovat jako jinde, obsluha odchylku potvrdí PINem (O-C1 A).** Konzistentní, bez nové cesty v kódu, zdržení desítky sekund. Výjimka by problém stejně nevyřešila celý, protože jiná pravidla hodin blokují Zaplaceno také.
- B: na Zaplaceno blokaci neuplatnit, ale jen pro QR zobrazenou v tomto běhu aplikace dřív, než odchylka vznikla; tržbu zaevidovat s varováním a auditem. Nová cesta v kódu a riziko zneužití.
- C: zapsat stisk a zaevidovat až po opravě hodin s časem dopočteným z monotónních hodin. Přesnější čas, ale odložená evidence a nejvíc kódu (stisk trvale v DB, postup po restartu, dopočet jen při ověřeném čase).

**O-C8 – Má pokladna po opravě hodin sama uznat čas za věrohodný, když ho právě ověřil server FS?**

Jde o pravidla „čas před posledním záznamem“ a „rok pod vlastními čísly“.

- **A (doporučeno): ano**, jen když se hodiny od času FS liší nejvýš o 2 min a měření pochází z tržby tohoto běhu aplikace. Zapíše se audit. Obsluha po opravě hodin nepotřebuje PIN a čas je ověřený serverem, ne tvrzením obsluhy.
- B: ne, obsluha potvrdí PINem jako dnes.

---

## 17. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

**Hned po schválení** (ke, 2. kolo) provést dopady s mezí 300 s: `17` kap. 1, `16` 3.4 a 6.2, `25` 4.1 a 4.4, `06` 11. PR 6 je implementuje už teď, takže dokumenty by jinak odporovaly kódu.

| Soubor | Změna |
|---|---|
| `16` 0, 2 | 0.0f „v3.9 (PR 8, `29`)“; řádek PR 8 → `29` |
| `16` 1 | princip 7: výjimka „nevěrohodné hodiny“ zahrnuje odchylku od FS (2a, potvrditelné) |
| `16` 3.3 | `PokladnaCore.cas`, `prepocitejCas()`; `StavFronty` bez `odchylkaCasuS` (O-C6) |
| `16` 3.4 | `Hodiny.monotonicMs` včetně spánku, `monotonicVcetneSpanku`; `ZapisCasuFs`; KDoc `ulozCasFs`: zapisuje se jen při \|`dat_prij` − `ted`\| ≤ 300 s (ne 600), jen první zaslání, v PRODUKCI s ověřeným podpisem |
| `16` 4.3 | komentář `odchylka_casu_s` (znaménko, jen první zaslání) |
| `16` 5.4 | T5: pořadí a T5 bez času (kap. 10.1) |
| `16` 5.13 | nahradit odkazem na `29` (vzorec, první zaslání, pásma, kotva) [ODCHYLKA] |
| `16` 6.2 | pravidlo 2a, automatické splnění 3 a 5 (O-C8) |
| `16` 11 | hrozby H1–H9 |
| `16` 15 dotaz 4 | rozšířit o `dat_prij` u opakovaného zaslání (původní, nebo nový?) |
| `26` D4 | totéž + výsledek lokálního testu na playgroundu |
| `25` 4.1, 4.2, 4.5, 4.6 | `datPrijOvereny` = platné měření s \|o\| + n ≤ 300 s (místo \|`dat_prij` − `dat_odesl`\| ≤ 600 s); 2a, potvrzení 2a s odchylkou, automatické potvrzení `zdroj=FS`, audity |
| `25` 4.4 | čas FS v trezoru se zapisuje jen při \|o\| + n ≤ 300 s (ne ±600 s), jen první zaslání; hodiny pozadu o 300–600 s `casFs` nezapíšou, P1 drží pravidlo 6 a pásmo `VAROVANI` |
| `17` 1 | kontrola hodin: ověřený čas FS ≤ 300 s (ne 600 s); 2a (> 600 s, potvrditelné, zmizí po opravě), > 120 s varování, jen první zaslání |
| `16` 6.2, `06` 11 | „ověřený čas FS“: ≤ 300 s z měření prvního zaslání |
| `17` 4 (ke 8) | „Kontrola času tržby je jen propustná (4 = > 2 h v budoucnosti, 5 = > 2 roky nebo před minimálním datem)“ |
| `17` 5 | odchylka k pokusu `PRIJATO` prvního zaslání |
| `06` 11 | čas: > 2 min varování, > 10 min blokace s potvrzením za PINem |
| `12` fáze 3 | PR 8 → `29`; PR 7: `Hodiny`, příznak, přijímače `RECEIVER_NOT_EXPORTED` |
| `12` fáze 4 | blokace viditelná a bránící zahájení prodeje i QR; nápověda v `shared`; export `odchylka_casu_s` |
| `12` fáze 5 | podpis kryje `Hlavicka/@dat_prij`, čtení z podepsaného uzlu (XSW) |
| `26` D11 | ověření podpisu odpovědi: podpis musí krýt i `Hlavicka/@dat_prij`, hodnota z podepsaného uzlu (bz, 1. kolo 5) |
| `19` kap. 4 (B-4) | požadavek 5 „podpis kryje `uuid_zpravy`, `pok` a `test`“ rozšířit o `dat_prij` |
| `25` 4.5, `16` 6.2 | potvrzení 2a: platnost 24 h podle `ted`, spotřeba, `kryje`; kontrola `zdroj=POTVRZENI` jen pro allowlist (PR 6) |
| `12` fáze 4 | text PINu 2a, stopa tržeb pod potvrzenou odchylkou v exportu, `dat_trzby − dat_prij` u každé tržby, obnova zálohy bez `odchylka_casu_s` |
| `11` | Z14c (`poPrijeti`), Z17 (literály času), Zx |
| `Platforma.kt` KDoc (kód, PR 6/8) | `casFs`/`ulozCasFs`: „±10 min“ → ≤ 300 s, jen první zaslání; smlouva `Hodiny` (spánek, příznak) |
| `00` | řádek `29` |
| `CLAUDE.md` | beze změny |

**Stav provedení (15. 12. 2026, větev `docs/dopady-pr8`):**

- **Provedeno:**
  - `16` 0 (nová kap. 0.0g, v3.11), 1, 2, 3.3, 3.4, 4.3, 5.4, 5.13, 6.2, 11, 15 dotaz 4;
  - `26` D4 (včetně výsledku ověření na playgroundu 15. 12. 2026: FS vrací u opakování nový `dat_prij`) a D11;
  - `25` 4.1, 4.2, 4.4, 4.5, 4.6;
  - `17` 1, 4 a 5; `19` B-4 (kap. 4, požadavek 5);
  - `06` 11; `11` (Z14c, Z17, kontrola SQL); `Platforma.kt` KDoc (PR 6/8); `00` (řádek `29`); `CLAUDE.md` beze změny.
- **Neprovedeno (mimo rozsah této větve, řídicí session):** `12` fáze 3, 4 a 5 (položky PR 8/PR 7, blokace a nápověda v `shared`, export `odchylka_casu_s`, text PINu 2a, podpis kryje `Hlavicka/@dat_prij`).
- **Odchylky zapsané ve `16` jako skutečný stav:** kap. 19 (znaménko, `monotonicVcetneSpanku` výchozí `false`, autorita DB pro 2a, fail-closed start); `StavFronty` bez `odchylkaCasuS`.

---

## 18. Vypořádání review

### 18.1 1. kolo

| Nález | Řešení |
|---|---|
| op 1, ke 1, bz 1 [BLOKUJE]: duplicita, původní `dat_prij` | přijato: jen první zaslání, `OPAKOVANI`, test PG, H9, dopady `16` 15, `26` D4 (kap. 1.3) |
| op (k 1): jednostranný důkaz z opakování | posouzeno a **vypuštěno** (jednoduchost, pravidla 3 a 4 hodiny pozadu chytají) |
| op 2, bz 7 [VYSOKÁ]: souběh | přijato: vlastník stavu = zápisový dispečer, kotva se nemaže, emise ze snímku, `SoubehCasuTest` (kap. 3.2) |
| op 3: ověření spánku za běhu | přijato (kap. 2.3) |
| op 4: O-C1 nevyvážená, chybí potvrzení | přijato: nová doporučená A (potvrditelné), rozsah ochrany popsán (kap. 4.1) |
| op 5, ke 4: „nejvýš první tržba“ neplatí; lhůty | opraveno (kap. 2.5, R2) |
| op 6: celé ms, zaokrouhlení, hranice | přijato (kap. 1.1, 1.4) |
| op 7: hystereze | přijato: úplná tabulka, jeden stav v paměti (kap. 3.1) |
| op 8: detekce skoku | přijato, vypuštěno |
| op 9: `stariS` | přijato, vypuštěno |
| op 10: nápověda (±12 h, kruhově) | přijato a přesunuto do `shared` (kap. 11) |
| op 11: dvě definice ověřeného času | přijato: jedna definice \|o\| + n ≤ 300 s pro `casFs` i pravidlo 4 (dohoda s PR 6, kap. 1.4) |
| op 12: nejistota × 30 s | přijato: 22 s → nejistota ≤ 12 s |
| op 13: robustnost 2a | přijato (kap. 4.2) |
| op 14: `OdchylkaCasu` jen živě | přijato |
| op 15: UI nesvádět; PG podle serveru | přijato (kap. 4.2, 8) |
| op 16: testy | přijato (kap. 13) |
| ke 2 [STŘEDNÍ]: blokace po platbě | přijato: právní posouzení, požadavek fáze 4, O-C7 (kap. 4.3) |
| ke 3: pravidlo 3 po opravě | přijato: průběh, O-C8, test (kap. 4.4) |
| ke 5: `varovaniKody`, varování 5 | přijato |
| ke 6: `Z`, offset, zlomky | přijato (kap. 6) |
| ke 7: instance podle prostředí | přijato (kap. 3.2, test) |
| ke 8: `17` kap. 4 | přijato (kap. 17) |
| bz 2: chybné hodiny FS, O-C7 | sloučeno do O-C1 A (potvrzení PINem) |
| bz 3: `dat_trzby` × `dat_prij`, totalita, zahození, log | přijato (kap. 1.2, 7.1, 10.1 bod 8, testy) |
| bz 4: `ZapisCasuFs` | přijato, dohodnuto s PR 6 (kap. 10.1 bod 12, Z14c) |
| bz 5: `podpisOveren` | přijato, dohodnuto s PR 6: `Boolean?`, v PRODUKCI vyžaduje `true`, v PG ne, tripwire test v PR 6 (kap. 1.5, 10.1 bod 13) |
| bz 6: rate-limit podle mono | přijato pro audity času; `NEVEROHODNY_CAS` z 5a pro ostatní důvody beze změny (H7) |
| bz 8: přijímače, iOS hodiny, pevný příznak | přijato (kap. 2.3, 11) |
| bz 9: Z17 literály | přijato (kap. 5.1, 12) |

### 18.2 2. kolo (poslední; nic [BLOKUJE])

| Nález | Řešení |
|---|---|
| op 1, ke N1, bz 1 [STŘEDNÍ]: potvrzení 2a bez vypršení | přijato: platnost `t_P ≤ ted ≤ t_P + 24 h`, spotřeba prvním `OK`/`VAROVANI` (vynucená značka), text PINu, stopa v exportu, testy (kap. 4.2, `PotvrzeniOdchylkyTest`) |
| op 2: potvrzení 2a a `zdroj=FS` spouští `POTVRZENI` | přijato, převzato do PR 6: allowlist důvodů (kap. 10.1 bod 15) |
| op 3, ke N2, bz 5: O-C7 A přidává výjimku a je zneužitelná | přijato: doporučená nově A = PIN (dříve C); výjimka zúžená jako B; odložená evidence C se třemi podmínkami (ke); pravidlo 4 jako R3 |
| op 4: kontrola spánku neprolomí falešnou blokaci | přijato: v kap. 2.3 a H6 uvedeno, primární je statický příznak; `NESPOLEHLIVE` zneplatní potvrzení |
| op 5: O-C8 × Q7 | přijato: `hodinyBezAuditu` vyhodnotí bez zápisu (kap. 4.4, test) |
| op 6: pořadí `poZapisu` | přijato: `suspend`, paměť první přes `withContext`, bez `launch`; test pořadí (kap. 3.2, 10.2 bod 2) |
| op 7: potvrzená odchylka v paměti | přijato: `SnimekPameti`, načtení při otevření (kap. 3.2) |
| op 8: mez 288 | přijato: 287 odvozeno z konstant, test vazby (kap. 1.4) |
| op 9: 2a a volba Z | přijato: 2a volbu Z neblokuje (kap. 4.2, test) |
| bz 2: automatická cesta k `potvrzeno;` | přijato: `potvrzeniKotvou`, jediný volající, Z17 se samotestem, H11 |
| bz 3: 2a tiše kryje 3 a 5; PIN při pravidle 4 | přijato: `kryje`, verdikt pravidla 4 bez tokenu (kap. 4.2, `KryjePravidlaTest`) |
| bz 4: O-C8 jen kotva z tohoto běhu | přijato (kap. 4.4, `Kotva.trzbaId`) |
| bz 6: obnova zálohy a pravidlo 4; export | přijato jako požadavek fáze 4 (kap. 11, H10) |
| bz (1. kolo 5): dopady `26`, `19` | přijato (kap. 17) |
| ke: dopady 300 s hned po schválení | přijato (kap. 17, úvod) |
| ke: podmínky O-C7 B (nyní C) | přijato (kap. 4.3) |

---

## 19. Odchylky implementace

Odchylky PR 8 (`feat/core-cas-impl`) od návrhu v3 a od `16`/`25`. Dopady z kap. 17 jsou promítnuty do `16` (5.13, 6.2), `17` (kap. 1), `28` (13.4), `11` (kontrola SQL) a `25`, `06` (odkazy).

- **Znaménko:** sjednoceno, kladná odchylka = hodiny zařízení napřed (kap. 1.1); vzorec v `16` 5.13 s opačným znaménkem je nahrazen.
- **Kontrola po potvrzení 2a** (`zdroj=POTVRZENI`, `28` 13.4) vyžaduje `odchylka_casu_s IS NOT NULL`. Měření se v PRODUKCI ukládá jen s ověřeným podpisem, takže **do fáze 5 je kontrola v PRODUKCI neaktivní**; aktivní je v playgroundu.
- **Autoritou pro 2a je DB** (poslední potvrzení v `udalost`, odchylka a pokus z DB, spotřeba z auditu), paměť (`SnimekPameti`) slouží jen jako zrychlení; PIN vynucuje `shared`.
- **`monotonicVcetneSpanku`** má výchozí hodnotu `false` (konzervativně, dokud kontraktní test na zařízení neprojde).
- **`hodinyVolby`** (volba Z) počítá bez kotvy, rozhoduje jen podle nepotvrditelných pravidel.
- **Z19:** hranice balíčku `cas` (bez `core.fronta`, `EetOdesilac`, `StavRadyTrezor`, `poCommitu`, `io.ktor`), se samotestem (`11`). Z17 rozšířeno o `zdroj=FS|TRZBA|TREZOR|ZAPLACENO`, `PREFIX_POTVRZENO`, `potvrzeniKotvou`, `pasmoFs`.
- **Název `HlidaniCasuZaklad`:** implementace (třída z PR 6, rozšířená v PR 8) rozhraní `HlidaniCasu` (`cas/`).
- **`ZapisCasuFs`** přebírá podpis z PR 6 (`28` kap. 13.2, `fun interface`), PR 8 mění jen podmínku zápisu (|o| + n ≤ 300 s).
- **Paměť (`SnimekPameti`, spotřeba, rate-limity) se mění až po commitu** transakce; rollback prodeje neztratí audit spotřeby (review kontrolor-eet bod 3).
- **Spotřeba potvrzení 2a se zapisuje idempotentně** (vynucený audit pásma bez anti-flapu, zápis jen když DB spotřebu ještě nemá; paměť se při zápisu nemění, po rollbacku se zapíše znovu).
- **Start je fail-closed:** selhání `nactiPriOtevreni` nastaví `maxTrzbaIdPriStartu` na `Long.MAX_VALUE`, takže O-C8 nepovažuje žádnou kotvu za „z tohoto běhu“ (kontrolor-eet bod 2, H9).
- **Label `datPrijOvereny`** zachovává podmínku `(podpis_overen IS 1 OR PLAYGROUND)` jako druhou vrstvu vedle `odchylka_casu_s IS NOT NULL` (kap. 1.4; kontrolor-eet bod 1).

---

## Odkazy

- `CLAUDE.md` (EET – pravidla); `13` body 3, 6, 7
- `16` v3.8 kap. 1, 3.3, 3.4, 4.3, 5.2, 5.4, 5.9, 5.13, 6.2, 11, 12, 15; `25` v3 kap. 0.4, 0.7, 0.8, 4, 13, 17
- `18` kap. 3.3, 5; `19` kap. 3, 10; `20` kap. 0.0c, 4.2; `26` D4, D5
- `01` kap. 3, 5.1; `03` kap. 1.3; `04` kap. 3.3, 3.5; `06` kap. 11; `17` kap. 1, 4, 5
- Kód (`main` `880ae68`): `core/…/rada/{KontrolaHodin,StavRadyTrezor,PrideleniCisla}.kt`, `prodej/{AuditProdeje,ProdejVysledek}.kt`, `platform/Platforma.kt`, `commonTest/…/platform/Fake.kt`, `Pokus.sq`, `Udalost.sq`; `tools/ci/kontrola-sql.pl` (Z14c); `eet/…/api/EetResult.kt`
