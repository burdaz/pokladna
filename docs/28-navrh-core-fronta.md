# 28 – Návrh: fronta EET (PR 6 `feat/core-fronta`)

**Stav: v3.3 – SCHVÁLENO autorem 14. 12. 2026** (rozhodnutí F1–F11 vše A; opravy z cíleného ověření v2, v3 a v3.1; dodatek v3.3 a rozhodnutí z implementace 15. 12. 2026, kap. 0.5–0.6, 18.1). Ověření souběhu kap. 6.1 se přesouvá do testů souběhu (podmínka merge PR 6) a do review diffu oponentem (kap. 16.3). Implementace PR 6: `koder` i `tester` model opus (výjimka autora). Pořadí: schémový PR → PR `eet` (F10) → PR 6 → PR 7.

- v1 = architekt;
- v2 = zapracováno review `oponent` (20 nálezů), `bezpecak` (13) a `kontrolor-eet` (10) a změny rozhraní s PR 8 z 2. kola;
- v2.1 = opravy z cíleného ověření v2 (kap. 20.5);
- v3 = rozhodnutí autora F1–F11, vše doporučenou variantou (kap. 18), a O-C6 z `29` v3 (`StavFronty` bez `odchylkaCasuS`);
- v3.1 = opravy z cíleného ověření v3 (kap. 20.6): kap. 6.1 zjednodušena na jedinou dlouhodobou korutinu dávky, registr `bezici` jen na zápisovém dispečeru;
- v3.2 = opravy z cíleného ověření kap. 6.1 v3.1 (kap. 20.7): zánik smyčky, id pod zámkem, vlastní limit volajícího, `davkovac` bez `sledovane`;
- v3.3 = dodatek kap. 0.6 (řez certifikátu z DB, `31` kap. 5.7) a rozhodnutí autora z 15. 12. 2026 z implementace PR 6 (kap. 0.5, 18.1, 20.8).

Review proběhlo ve 2 kolech (`15`) a cílené ověření v2. Opravy v2.1 nové ověření neprošly. Změny shrnuje kap. 0.5, vypořádání kap. 20.

**Výjimka z brány S1–S5:** udělil ji autor 14. 12. 2026. Rozsah: čistý `core`, testy na JVM (`JdbcSqliteDriver`, fake `EetOdesilac`, hodiny, certifikát a klíč, trezor). Skutečný import certifikátu je PR 4, skutečný trezor a práce na pozadí PR 7. Tento návrh na ně **nestaví**, definuje jen rozhraní a fake. Změna v `eet` (IAE z výměny, kap. 4.3) jde podle F10 do samostatného malého PR s výjimkou z brány jako u R26.

**Vazby:**

- `16` v3.8 kap. 3.3, 3.4, 4.3, 4.5, 5 (zdroj automatu), 7, 8, 9, 12 (R1–R29 se nemění), 13 (O9–O12);
- `18` kap. 2, 4; `19` kap. 3.7 (B-2); `20` kap. 2, 3.4, 4, 6.2, 7.4, 8;
- `22` kap. 5.3, 15; `25` kap. 0.4, 3.2, 3.4, 4, 10, 17; `26` D1–D7, D11; `27` kap. 2.2, 2.4; `29` kap. 10.2 (PR 8); `17`; `11`.

**Výchozí kód:** `main` `880ae68` (PR 5b). Kde se kód liší od `16`, platí kód (kap. 1.2).

Jen návrh: signatury, pseudokód, SQL, tabulky a testy, žádný produkční kód. Ostatní dokumenty se nemění, navržené změny jsou v kap. 21.

**Značení:** **[R]** rozhodnuto jinde · **[D]** drobnost, zvolena doporučená varianta · **[F n]** rozhodnuto autorem 14. 12. 2026 (kap. 18) · **[ODCHYLKA]** odchylka od schváleného `16`/`20`/`22` s důvodem · **[DOH-8]** dohodnuto s PR 8 · **[rev]** nález review (`op` oponent, `bz` bezpecak, `ke` kontrolor-eet).

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **Automat podle `16` kap. 5, R1–R29 beze změny.** Stav tržby i pokusu je jen v DB. V paměti zůstává globální backoff, stav úlohy dávky a čekající požadavky.
- **Jeden pokus = `odesliJednu`:**
  1. T4 zabrání v `NonCancellable`; `prvni_zaslani` počítá jen SQL;
  2. podpis přes `EetOdesilac.priprav` v procesním `PodpisProcesu`: souběžné podpisy čekají ve frontě, limit 10 s od začátku podpisu, zaseknutí se pozná až po limitu;
  3. `jeCerstva()`;
  4. `odesli` s mezní dobou;
  5. `Klasifikace.vyhodnot`;
  6. zápis T5–T7 v `NonCancellable`.

  Dávka i první pokus vyhodnocují výsledek společným `poVysledku` (N1).
- **Dávka je jediná dlouhodobá korutina ve scope core** [F9, v3.1]. Volající `zpracuj` čeká na svůj `Deferred`; jeho zrušení neruší dávku ani HTTP. Dávka skončí mezi tržbami, když nikdo nečeká. `zavri()` na ni počká a po limitu ji zruší, ještě než se zavře brána.
- **Klasifikace je čistá funkce nad skutečnými typy `EetResult`.** Pořadí kontrol [F11]: UUID (je-li uvedené a jiné) → prostředí → kód. V PRODUKCI vyžaduje ověřený podpis odpovědi (`26` D11) z injektovaného `ZdrojOvereniPodpisu`; do fáze 5 je to nedosažitelné kvůli B-2.
- **Blokace se odvozují z DB.** Podklady: relevantní pokusy, řez `ZASAH_BLOKACE`, `BLOKACE` s verzí, aktivní certifikát, EIČ pokladny. `PROSTREDI_NEPOVOLENO` plyne z politiky prostředí.
- **Brána B-2 jako 3. vrstva v `core`:**
  - `PolitikaProstredi` s vlastní konstantou [F6], fail-closed, vyhodnocená před T4;
  - `core` nikdy nezavolá `vytvor(PRODUKCE)` ani podepisovač;
  - tripwire testy svazují přepnutí brány s ověřením podpisu (kap. 10).
- **O9:** zrušení před odesláním → `LOKALNI_CHYBA`/`PRED_ODESLANIM` [F1]. Výjimka z `odesli` po zahájení → `PRERUSENO` (konzervativně) [F10].
- **Hlídání času** (`core.cas`, kap. 13) je DOHODNUTÉ s PR 8. PR 6 implementuje `casFs` (mez 300 s, jen první zaslání a ověřený podpis) a `zdroj=POTVRZENI`.
- **`StavFronty` a `stavTrzby`** jsou Flow nad notifikacemi SQLDelight. Čtení jde přes `brana.operace` + `hlidej`. Časovač hlídá hranice 24/48 h, rezervu certifikátu i N14.
- **Rozdělení [F8, F10]:** schémový PR (O9–O12, N11 a potřeby fronty) → malý PR v `eet` (IAE z výměny) → PR 6 (jen labely, žádné DDL) → PR 7 (kap. 16).

### 0.2 Rozsah

- **Fronta (`core.fronta`):**
  - `EetFronta`: `stav`, `stavTrzby`, `zpracuj`, `znovuZaradit`, `uvolnitBlokaci`;
  - první pokus přes háček `PoVznikuTrzby`;
  - opakování, klasifikace, blokace, backoff, lhůty, D3, spouštěč `CERTIFIKAT` (D2);
  - zavírání, obnova po pádu (navazuje na T8).
- **Čas (`core.cas`):** `HlidaniCasu`, `PrijetiFs`, `KontextCasu`, `ZaverCasu`, `HlidaniCasuZaklad`; `ZapisCasuFs` v `StavRadyTrezor`; trvalé upozornění po potvrzení času.
- **Platformní rozhraní (jen rozhraní a fake):** `UlozisteKlicu`, `PlanovacOdesilani`, `ParametryEet`.
- **Labely `.sq`** (včetně zúžení `datPrijOvereny` z 5a), **CI** (Z14c, Z17, Z18), testy.

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| změny DDL (kap. 3.2, 3.3) | schémový PR před PR 6 [F8] (kap. 16) |
| IAE zevnitř výměny v `KtorEetOdesilac.odesli` → `Nedoruceno(SIT)` | malý PR v `eet` před PR 6 [F10] (kap. 16) |
| skutečný `UlozisteKlicu`, import a aktivace certifikátu | PR 4 (volá `zpracuj(CERTIFIKAT)`) |
| skutečný `PlanovacOdesilani`, `Hodiny`, trezor, WorkManager/BGTask, jeden proces | PR 7 |
| měření odchylky, kotva času, `StavCasu`, varování 4 | PR 8 (`29`) |
| `znovuZaraditVse`, UI zásahu (B-3), notifikace, zobrazení textů FS | fáze 4 |
| ověření podpisu odpovědi (`podpis_overen`, zdroj `podpisOveren`) | fáze 5 |
| náprava odmítnuté tržby (R17, `26` D1) | po rozhodnutí autora; fronta nebrání (kap. 5.5) |
| ověřovací zprávy `JEN_OVERENI` (O12) | schémový PR + fáze 4; fronta je v `JEN_OVERENI` neaktivní |

### 0.4 Hranice PR 5 × PR 6 × PR 7 × PR 8

| | PR 5 (hotovo) | PR 6 | PR 7 | PR 8 |
|---|---|---|---|---|
| tržba | vznik `CEKA`, Data jednou | přechody, `dalsi_pokus_po` | – | – |
| po commitu prodeje | háček no-op | `odesliPrvni` ve scope core | – | – |
| čas | kontrola hodin | `casFs` (300 s), `zdroj=POTVRZENI`, zúžení `datPrijOvereny` | `Hodiny`, trezor | měření s nejistotou, `StavCasu` |
| spouštěče | – | `zpracuj`, koalescence | síť, plán, popředí, BG | – |
| klíč | – | `UlozisteKlicu` + fake | (PR 4) skutečný | – |


### 0.5 Změny v1 → v2

| Oblast | v2 | Nález |
|---|---|---|
| T4 a zrušení | T4 a zápisy lokální chyby v `NonCancellable`, pak `ensureActive()` uvnitř `try` → T9 | op 1 [KRITICKÉ] |
| podpis | `PodpisProcesu` (procesní): souběžné podpisy čekají ve frontě, `zaseknuty` až po limitu; podpisový `Deferred` mimo sledované úlohy | op 2, ke 1, bz 4 |
| dávka | úloha ve scope core, sledovaná a zrušitelná při `zavri()`; požadavky nesou limit, po zrušení se nezpracovaný požadavek vrátí do fronty | op 3 → [F9], op 14 |
| první pokus | `ZASTARALA` až 3×; po `PRIJATO` doslat frontu; při zavírání audit | ke 2, ke 4, op 7, ke 5 |
| IAE z `odesli` | `eet`: IAE zevnitř výměny → `SIT` [F10]; `core`: chyba z `odesli` po `faze = ODESLANO` → `PRERUSENO` + `SYSTEMOVA`, kromě zastaralé zprávy | ke 3, bz 2, op 18 |
| B-2 | vazba na ověření podpisu (`podpisOveren`, `PODPIS_NEOVEREN`, tripwire), test všech vstupů, produkční přetížení bez parametrů brány | bz 1 [VYSOKÉ], bz 8 |
| výjimky | `zpracuj` nehází; `ZapisSelhal`, deterministické T4/T6/T7 → `SYSTEMOVA` | op 4, op 13, ke 7, bz 12 |
| blokace | řez i pro D-f a `ZASTARALA`; `SYSTEMOVA(zdroj=…)` ruší pozdější `PRIJATO`; N14 i při hodinách zpět; po automatickém `PRIJATO` pokračovat | op 6, 8, 9, bz 9 |
| výběr | kurzor `(dat_trzby, id)` místo `NOT IN`; `:ignorujBackoff` pro `RUCNE` | op 5, 12, ke 6 |
| schéma | `trzba_odmitnuti` s `IS NOT 4`; `trzba_znovu_audit` s `trzba=<id>`; triggery O11 i pro INSERT; `PODPIS_NEOVEREN` | op 10, 11, bz 5, 10 |
| čas | rozhraní s PR 8 z 2. kola: `fsNemohlVidet`, `datTrzbyS`, `podpisOveren`, `ZapisCasuFs`, mez 300 s | PR 8, bz 3 |
| certifikát | rezerva proti `tedRef`; `podepisovac(prostredi, alias, der)`, kontrola prefixu, požadavky PR 4/7 | ke 8, bz 6 |
| časovač | i `platny_do − 600` a N14; plán upozornění jen při změně hranice | op 19 |
| testy | injektovaný dispečer a zdroj času podpisu | op 15 |
| logy | `toString` bez POK, CI zákaz `e.message`/`throwable =` ve frontě a čase | bz 11 |
| commity | hlídání času před frontou, CI s repozitářem | op 20 |
| **v2.1** | `withContext(NonCancellable)` bez dispečeru u T4 a lokálních zápisů; injektovaný `ZdrojOvereniPodpisu` + tripwire proti `{ true }`; `ZASTARALA` z `odesli` jen bez čekání na I/O; vlastní požadavek zrušeného volajícího se nevrací, úloha se ruší až bez čekajících; přechodné selhání zápisu → `prerusitTicho` + úklid osiřelých `PROBIHA`; `PodpisProcesu` drží zámek do konce podpisu nebo po limitu `zaseknuty`; `ZapisSelhal` nese fázi | cílené ověření (kap. 20.5) |
| **v3** | rozhodnutí F1–F11 (kap. 18) promítnutá do textu, alternativy jen jako zamítnuté; kap. 16 rozdělena na schémový PR → PR `eet` → PR 6; `StavFronty.odchylkaCasuS` odebráno (`29` O-C6) | autor 14. 12. 2026 |
| **v3.1** | kap. 6.1: jediná dlouhodobá korutina dávky, požadavky s vlastním `Deferred` pod jedním `Mutex`, zrušení volajícího neruší dávku ani HTTP, efektivní limit před každou tržbou, konec mezi tržbami + `naplanuj`, CE nepatří nezrušenému volajícímu; `bezici` jen na zápisovém dispečeru, snímek uvnitř zápisové operace, úklid před backoffem; `Vysledek.Prerusen`; F11 doplněno; drobnosti bz a ke | cílené ověření v3 (kap. 20.6) |
| **v3.2** | kap. 6.1: `finally` smyčky dokončí čekající a nastaví `ukonceno`; `zpracuj`/`zaradit` kontrolují stav pod zámkem; CE bez zrušení = `Chyba`; id pod zámkem; vlastní limit volajícího přes `withTimeoutOrNull`; `davkovac` bez `sledovane`, `zastavAPockej` přes `zastaveno` + `probud.close()` + `join`; závazné KDoc `ZapisDb.zapis`/`poCommitu`; testy souběhu a review 6.1 jako podmínka PR 6 | cílené ověření v3.1 (kap. 20.7) |
| **v3.3** | dodatek kap. 0.6 (řez certifikátu z DB); rozhodnutí z implementace PR 6 (autor 15. 12. 2026, kap. 18.1) | `31` kap. 5.7, implementace |

**Rozhodnutí z implementace PR 6 (autor potvrdil 15. 12. 2026; souhrn kap. 18.1):**

- opakovaný `Nedoruceno(SIT)` s IAE/ISE z `odesli`: práh 3 → log E a `StavFronty.opakovanaChybaSite`;
- po N10 (`PRIJATO`) nový průchod dávky;
- plán dávky = `min(dalsi_pokus_po)`;
- `Throwable` nezastaví smyčku dávky → `Neaktivni(CHYBA)`;
- D3 (opakovaná chyba 8) nejvýš jednou za hodinu;
- událost času odmítnutá hlídáním (PR 8) → T5 se zapíše bez času;
- `HakyOtevreni` a `NastaveniFronty` jsou `internal`, použití hlídá Z18.

### 0.6 Dodatek v3.3 – řez certifikátu z DB (požadavek `31` kap. 5.7, C5 A; autor schválil PR 4 15. 12. 2026)

Doplňuje kap. 5.1 (blokace), 6.x (spouštěče) a 9 (certifikát). Nahrazuje otázku Q-c (obnovený klíč se stejným `certifikat.id`).

- **Audit s řezem (zapisuje PR 4, `31` kap. 5.2, 5.5):** `CERTIFIKAT_AKTIVACE` `id=<id>;predchozi=<id>|-;zmena=NOVY|ZNOVU;pokus=<max id pokusu>`; opakovaný `CERTIFIKAT_IMPORT` `id=<id>;otisk=<16 hex>;opakovany=1;klic=OBNOVEN|EXISTOVAL;pokus=<max id pokusu>`. Aktivace a audit v jedné transakci, audit poslední před `aktivovat` (schéma: trigger `certifikat_aktivace_audit`, formát detailu strážním triggerem).
- **Odvození blokací (fronta):**
  1. `rezAktivace` = `pokus` z posledního `CERTIFIKAT_AKTIVACE` s `id=<aktivní certifikát>;`, jinak 0;
  2. `rezKlice` = `max(rezAktivace, pokus` z posledního `CERTIFIKAT_IMPORT` s `opakovany=1` aktivního certifikátu`)`;
  3. `CERTIFIKAT_ODMITNUT` jen z `r1` s `id > rezAktivace` (nová aktivace = změna certifikátu podle R17; po A→B→A kód 4 od A neplatí, první nový kód 4 blokaci obnoví – nejvýš jeden pokus);
  4. `PODPIS` (všechny zdroje: `KLIC_CHYBI`/`PODPIS`, D-f, 6× `ZASTARALA`) jen z pokusů s `id > rezKlice`;
  5. `EIC`, `SYSTEMOVA`, `ODPOVED_PROSTREDI` řez neovlivní (dál `ZASAH_BLOKACE`, verze …);
  6. neplatný detail = řez 0 (fail-closed). Odvození je izolované v `VyhodnoceniBlokaci` (jedna funkce řezu).
- **`Spoustec.CERTIFIKAT`** [F3] = obyčejný spouštěč ignorující globální backoff, **bez paměťové větve**; nepoužívá `ZASAH_BLOKACE`, `uvolnitBlokaci` ani `RUCNE`. N14 zůstává jen pro situaci bez importu.
- **Háček `PoAktivaciCertifikatu.po(zmena)`** (`PokladnaCore`, výchozí no-op): `NOVY`, `ZNOVU_AKTIVOVAN`, `KLIC_OBNOVEN` → `zpracuj(CERTIFIKAT)`; `BEZ_ZMENY` → `zpracuj(PLAN)` (respektuje backoff). **[MERGE]** zapojí ten z PR 4b a PR 6, který se mergne druhý, s `HakAktivaceFrontaTest` (případy `31` kap. 14 a–e). Release s PR 4b bez zapojení není možný.
- **Zapojeno v PR 4b (a53cc35, `31` v3.3 kap. 5.7):** `PokladnaCore.init` volá `frontaImpl.poAktivaciCertifikatu(zmena = z != ZmenaCertifikatu.BEZ_ZMENY)`. Pasivní fronta háček ignoruje (`if (pasivni) return`; pasivní jen v testech, Z18; O-50). `PolitikaProstredi.aliasOdpovida` volá `AliasKlice.platny` (přesný tvar prefix + otisk16) místo literálů prefixu (kontrola-klice K6; O-51).
- Řez je v DB, přežije pád mezi commitem a háčkem: po restartu dávka `START` a uvolnění platí.
- **Q-4b-2 A (autor 15. 12. 2026):** blokace `CERT_NEPOUZITELNY` kvůli `platny_od > teď` (dávka, první pokus po R27 i kontrola T4) naplánuje pokus na `platny_od` + 60 s: `naplanuj(platny_od + 60 − teď)`, nejméně 1 s, „teď“ z téhož zdroje jako porovnání (hodiny telefonu; T4 `dat_odesl` jako trigger `pokus_vznik`); podmínky blokace rezervu nemají. Plán se obnovuje při každém blokovaném průchodu (smlouva `PlanovacOdesilani`: jeden slot, nový plán nahrazuje starý) a je jeho poslední plánovací akcí (se zbytkem N14 při souběžné `PODPIS` přes `min`, dávka i R27). Časovač `PrepocetStavu` má `platny_od` jen jako hranici přepočtu stavu (jako `platny_do − 600`), nic nezařazuje. Import (PR 4b) dál s rezervou 600 s (C11 A).
- Dopady: `16` kap. 5.3 (blokace `CERTIFIKAT_ODMITNUT`/`PODPIS` s řezem), kap. 5.8 (`CERTIFIKAT`); `17` (R17 změna certifikátu = nová aktivace).

---

## 1. Výchozí stav

### 1.1 Co PR 6 použije

| Hotovo | Kde | Použití |
|---|---|---|
| `EetOdesilac.priprav`/`odesli`, `Priprava`, `DruhChybyPripravy`, `PripravenaZprava.jeCerstva()`, `EetOdesilacFactory` | `eet/…/odesilani/EetOdesilac.kt:55-118` | pokus |
| `EetResult` (7 variant) | `eet/…/api/EetResult.kt` | klasifikace |
| `EetPriprava.priprav` (veřejná, reálné hodiny) | `EetPriprava.kt:34-35` | fake odesílač |
| `TrzbaHlavicka`, `EetFormat.newUuid()`, `epochSecondsNow()` | `model/Trzba.kt:34`, `EetFormat.kt:75`, `Platform.kt:12` | hlavička z T4 |
| `OVERENI_PODPISU_ODPOVEDI`, `MAX_MEZNI_DOBA_MS` | `transport/EetTransport.kt:46` | B-2, mezní doba |
| `ZapisDb.zapis {}`, `BranaDb.operace/hlidej/pockejNaOperace` | `db/BranaDb.kt` | zápisy a čtení |
| T8 `prerusitBezici` + `PRERUSENY_POKUS` | `db/OtevreniDb.kt:325-337` | obnova po pádu |
| háček `PoVznikuTrzby` (no-op, volaný po commitu v `NonCancellable` a `brana.operace`) | `PokladnaCore.kt:427`, `prodej/ProdejServiceImpl.kt:351` | první pokus |
| `StavRadyTrezor.casFs`, `BezpecnyTrezor.ulozCasFs` | `rada/StavRadyTrezor.kt:78-81`, `platform/BezpecnyTrezor.kt:62` | čas FS |
| `sqliteKod`, `KodSqlite.PROGRAM`, `BUSY`, `IO` | `db/MapovaniVyjimek.kt:12, 21-46` | T5r |
| `Spoustec`, `StavPokusu`, `DuvodPokusu`, `TypUdalosti` | `model/Vycty.kt` | |

### 1.2 Nálezy: kód × dokumenty

1. **[`16` 3.3/3.4]** `OtevreniParametry` nemá odesílač, klíč ani plánovač (`PokladnaCore.kt:84-100`). → `ParametryEet` (kap. 2.2).
2. **[`16` 3.4]** `CertifikatProvider`/`StavKlice` v kódu nejsou. `Certifikat.sq:53` má jen `aktivniAlias`. → certifikát z DB, z platformy jen podepisovač [ODCHYLKA, F7].
3. **[`16` 4.5]** Labely fronty chybí (`Pokus.sq:119-159`, `Trzba.sq:121-146`). → kap. 3.4.
4. **[`22` 5.3, `PokladnaCore.kt:632-642`]** Fronta se zastavuje až po `brana.zavri()`, takže výsledek už nejde zapsat. → zastavit před bránou [ODCHYLKA] (kap. 11.3).
5. **[`StavRadyTrezor.kt:173`]** `pouzij()` přepíše `casFs` načtenou hodnotou. → `max` pod zámkem (kap. 13.4).
6. **[Z14c, `kontrola-sql.pl:125-126`]** Typ `StavRadyTrezor` smí být jen v `rada/` a `PokladnaCore.kt`. → `ZapisCasuFs` jako `fun interface` (kap. 13.2).
7. **[Z17, `kontrola-sql.pl:167-170`]** Zápis `udalost` i literál `"potvrzeno;` jsou povolené jen na vyjmenovaných místech. → `fronta/AuditFronty.kt` do Z17; prefix potvrzení jako konstanta z `AuditProdeje` (kap. 14.3).
8. **[testy × `eet`]** Veřejná `EetPriprava.priprav` měří stáří reálnými hodinami, `FakeHodiny` začínají na `1_800_000_000` (`Fake.kt:7`). → `dat_odesl` z `realnyCas` (výchozí `::epochSecondsNow`), parametr konstruktoru; odpovídá `20` kap. 8.
9. **[`16` 5.5]** Pseudokód chytá výjimku z `priprav`, ta ale vrací `Priprava.Chyba`. → přepsáno (kap. 6).
10. **[`Pokus.sq:72-79`]** `pokus_vznik` nehlídá aktivní certifikát (`16` 5.4 bod 4). → stráž (kap. 3.2).
11. **[`Trzba.sq:50`]** Pro `ODMITNUTA` chybí částečný index. → `trzba_odmitnute`.
12. **[`EetOdesilac.kt:84-93`]** `vytvor` může vyhodit i jinou výjimku než IAE. → obecný `catch` (kap. 10.2).
13. **[`EetResult.Prijato`]** `toString()` obsahuje POK. → výsledky se nelogují jako objekt (kap. 14.1).
14. **[`Pokus.sq:124-129`]** `ukoncit` už má sloupce `odchylka_casu_s` a `podpis_overen`. → `ZaverCasu.odchylkaPokusuS` (PR 6 `null`) a `podpisOveren` (PR 6 `null`).
15. **[`KtorEetOdesilac.kt`, stav před F10]** `catch (e: IllegalArgumentException) { throw e }` uvnitř výměny propouštěl IAE i po zahájení POST. Kontrakt „nikdy po odeslání“ (`20` kap. 2) tím neplatil. → [F10] (kap. 4.3); **opraveno v `main` (#59):** IAE z výměny = `Nedoruceno(SIT)`, IAE/ISE jen z kontrol před I/O (`KtorEetOdesilac.kt` ř. 84–91).
16. **[`Pokus.sq:153-155` label `datPrijOvereny` z 5a]** Tolerance 600 s × pravidlo 4 `KontrolaHodin` 300 s: telefon pozadu o 301–600 s by po každém `PRIJATO` blokoval prodej (bz 3). → zúžit na 300 s a jen ověřený podpis v PRODUKCI (kap. 13.4).

---

## 2. API

### 2.1 Veřejné (`core.fronta`, `core.model`)

```kotlin
interface EetFronta {
    /** Souhrn pro UI a plánování; Eagerly ve scope core; po zavření poslední hodnota s aktivni = NEAKTIVNI. */
    val stav: StateFlow<StavFronty>
    /** Živý stav tržby; po zavření DB Flow skončí. */
    fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby>
    /** Požadavek na dávku (N4, F9): čeká na výsledek úlohy; zrušení volajícího odebere jeho požadavek a úlohu zruší,
     *  jen pokud na ni nikdo jiný nečeká (kap. 6.1). Nikdy nehází kromě zrušení volajícího. limit = rozpočet BG tasku. */
    suspend fun zpracuj(spoustec: Spoustec, limit: Duration? = null): VysledekDavky
    /** ODMITNUTA → CEKA se stejnými Daty + ZASAH_ODMITNUTA("trzba=<id>"), pak zpracuj(RUCNE). */
    suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek
    /** Zásah u blokací z pokusů: ZASAH_BLOKACE("blokace=<B>;pokus=<maxId>"), pak zpracuj(RUCNE). */
    suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek
}

// [aditivní, 52 kap. 17] EetFronta.aktualniStav(): čerstvý přepočtený StavFronty (po zpracuj; stav.value se přepočítává asynchronně); REZERVA_DAVKY_MS je veřejná konstanta.
enum class Blokace(val priorita: Int) {
    PROSTREDI_NEPOVOLENO(0), CERT_NEPOUZITELNY(1), PODPIS(2), CERTIFIKAT_ODMITNUT(3),
    ODPOVED_PROSTREDI(4), SYSTEMOVA(5), EIC(6),
}

data class StavFronty(
    val aktivni: AktivitaFronty,                    // BEZI | NECINNA | NEAKTIVNI(JEN_OVERENI | ZAVRENO | POSKOZENA)
    val cekajici: Int, val odmitnute: Int,
    val po24h: Int, val po48h: Int,                 // CEKA + ODMITNUTA (R7)
    val odmitnutePo24h: Int, val odmitnutePo48h: Int, // z toho ODMITNUTA (samy se neodesílají; texty UI je odečítají)
    val vBudoucnosti: Int,                          // dat_trzby > tedRef + 300 s [F5]
    val opakovana8: Int,                            // D3 [F4]
    val nejstarsiBezPok: Long?,
    val blokace: Set<Blokace>,                      // hlavní = minBy { priorita }
    val podpisAutomatPo: Long?,                     // N14
    val posledniPrijeti: Long?,
    val backoffDoMs: Long?,                         // informace pro UI
    val nejstarsiCeka: Long?,                       // [aditivní, 52 kap. 17] dat_trzby nejstarší CEKA (včetně blokovaných, bez ODMITNUTA); termín lhůty 40 h na iOS
    val konecBackoffuTrzeb: Long?,                  // [aditivní, 52 kap. 17] nejdřívější konec backoffu tržby (jen bez blokace); plán na pozadí
)                                                   // odchylka času: jen PokladnaCore.cas (StavCasu, PR 8; `29` O-C6)

sealed interface StavEetTrzby {
    data object Neexistuje : StavEetTrzby
    data class Ceka(val pokusu: Int, val posledni: StavPokusu?, val duvod: DuvodPokusu?, val kod: Int?,
                    val odesilaSe: Boolean, val dalsiPokusPo: Long?, val lhuta: Lhuta, val opakovana8: Boolean) : StavEetTrzby
    /** toString bez POK (bz 11). */
    class Potvrzena(val pok: String, val datPrij: Long, val varovani: List<VarovaniFs>) : StavEetTrzby
    data class Odmitnuta(val kod: Int?, val duvod: DuvodPokusu?, val lhuta: Lhuta) : StavEetTrzby
}
enum class Lhuta { OK, VAROVANI_24H, KRITICKE_48H }

sealed interface VysledekDavky {
    data object Hotovo; data class Backoff(val zbyvaMs: Long); data object CekaNaOdemceni   // UzBezi zrušeno (F9, v2.1)
    data class Blokovano(val blokace: Blokace); data object KonecPoOdmitnuti; data object Limit
    data class Neaktivni(val duvod: DuvodNeaktivity); data class Chyba(val typ: String)   // jen simpleName (op 4)
}
sealed interface ZasahVysledek { data object Ok; data object NeniCo; data object NelzeUvolnit; data object Zavreno; data class Chyba(val typ: String) }
```

**`Spoustec`:** přibude `CERTIFIKAT` [F3].

- `respektujeBackoff` (globální backoff) platí pro `PLAN`, `POZADI`, `POPREDI`, `START`, `UZAVERKA`. `SIT` předtím zruší jen backoff z `NEDORUCENO`.
- `RUCNE`, `PRODEJ` a `CERTIFIKAT` globální backoff ignorují. **`RUCNE` navíc ignoruje i backoff tržby** (`16` 5.5; op 5, ke 6).
- Síla (N4): `RUCNE` > `CERTIFIKAT` > `SIT` > `PRODEJ` > `POPREDI` = `START` > `PLAN` = `POZADI` = `UZAVERKA`.

`PokladnaCore` dostane `val fronta: EetFronta`.

### 2.2 Platformní (`core.platform`) – implementuje `shared` (PR 4, PR 7), v PR 6 jen fake

```kotlin
/** [F7] Jen klíč; certifikát (id, alias, DER, platny_do) čte core z DB. Bez I/O při vytvoření; chyby klíče
 *  se projeví v sign() a klasifikuje je eet. Core před voláním ověří přesný tvar aliasu (AliasKlice: prefix + otisk16) podle prostředí DB
 *  (eet-prod-/eet-pg-, D12) a podepisovač vytvoří pro každý pokus znovu (bz 6). */
fun interface UlozisteKlicu { fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner }

interface PlanovacOdesilani {                                      // 16 3.4
    fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration)
    fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long)   // core volá jen při změně hranice; v PG nevolá [D]
    fun zrusUpozorneni(prostredi: EetEnvironment)                  // nevolá se, dokud existují odložené DB (Q8 A)
}

/** Povinný parametr OtevreniParametry (bez výchozí hodnoty: zapomenutá fronta = tichý release bez odesílání). */
class ParametryEet(
    val odesilace: EetOdesilacFactory,      // z 27 povoleneDb; vytvor jen při otevřené politice
    val klice: UlozisteKlicu,
    val planovac: PlanovacOdesilani,
    val verzeAplikace: Int,                 // versionCode; uvolnění SYSTEMOVA a ODPOVED_PROSTREDI aktualizací
)
```

- **`OtevreniParametry(…, eet: ParametryEet)`** je povinný parametr [D]. `shared` dnes `otevri` nevolá. V testech jsou jen 2 místa (`CoreTestPomoc.kt`, `VypisyDoplnekTest.kt`).
- **Smlouva `Hodiny` (skutečné dodá PR 7) [DOH-8]:**
  - `ted()` = `epochSecondsNow()`;
  - `monotonicMs()` zahrnuje hluboký spánek (Android `elapsedRealtime`, iOS `CLOCK_MONOTONIC_RAW`, `52` Q15); platí pro hlídání času, globální backoff i limit dávky;
  - KDoc `Platforma.kt` a `FakeHodiny` to popíšou: fake posouvá monotónní čas ručně, spánek = posun obou hodnot.
- **Požadavky na PR 4/7 (bz 6):**
  - (a) veřejný klíč pod aliasem musí odpovídat DER z DB, jinak `KLIC_CHYBI`;
  - (b) iOS `kSecAttrService` podle prostředí;
  - (c) klíč neexportovatelný; podepisovač bez kešování přes změnu certifikátu.

### 2.3 Interní

```kotlin
internal class FrontaEet(
    core: PokladnaCore, p: ParametryEet, hodiny: Hodiny, hlidani: HlidaniCasu, scope: CoroutineScope, log: Logger?,
    private val realnyCas: () -> Long = ::epochSecondsNow,      // dat_odesl (nález 8); parametry konstruktoru (bz 12)
    private val uuid: () -> String = EetFormat::newUuid,
    private val nahoda: Random = Random.Default,
    private val zdrojOvereni: ZdrojOvereniPodpisu,              // v2.1, bz 1: jediný zdroj podpisOveren (Z18); v3.1: bez výchozí
                                                                // hodnoty, PokladnaCore předá zdrojOvereniPro(prostredi)
    private val podpis: PodpisProcesu = PodpisProcesu.VYCHOZI,  // testy: vlastní dispečer a zdroj času (op 15)
) : EetFronta {
    fun odesliPrvni(id: TrzbaId)                                // z PoVznikuTrzby: jen scope.launch, nikdy neblokuje
    suspend fun zastavAPockej(limit: Duration = LIMIT_ZAVRENI)  // zavri(), kap. 11.3
}
internal object Klasifikace { fun vyhodnot(o: OdeslaniVysledek, uuid: String, prostredi: EetEnvironment, podpisOveren: Boolean?): Vysledek }
internal sealed interface Vysledek {
    // ze serveru: Prijato, Docasna(kod|FAULT_SERVER), Odmitnuto(kod|FAULT_CLIENT), Neplatna(duvod, kriticka), Nedoruceno(duvod)
    // lokální s pokusem: LokalniChyba(duvod), KlicDocasne, Zastarala, PredOdeslanim, ChybaOdesli (PRERUSENO + SYSTEMOVA),
    //   Prerusen (PRERUSENO bez SYSTEMOVA: zastaralá zpráva po I/O, v3.1)
    // bez pokusu: Blokovano(b), UzBezi, UzOdeslano, PodpisZaseknuty, Zastaveno
    // zápis: ZapisSelhal(deterministicka, faze: ZapisFaze)    (v2.1: fáze rozliší nicNeodeslo)
    //   ZapisFaze = PRED_T4 (T4 se nezapsal) | PO_T4_NEODESLANO (T4a: lokální chyba se nezapsala) | PO_ODESLANI (T5–T7)
    fun nicNeodeslo(): Boolean   // Blokovano, KlicDocasne, LokalniChyba, Zastarala, PredOdeslanim, PodpisZaseknuty, Zastaveno,
                                 // ZapisSelhal(PRED_T4 | PO_T4_NEODESLANO); ZapisSelhal(PO_ODESLANI) → false
}
internal class RepozitarFronty(zapis: ZapisDb, brana: BranaDb, db: PokladnaDb)   // jediný soubor se zápisovými labely fronty (Z18)
internal object VyhodnoceniBlokaci { fun vyhodnot(s: SnimekBlokaci, tedRef: Long, verze: Int): StavBlokaci }   // čistá
internal class BackoffGlobalni(hodiny: Hodiny, nahoda: Random)
internal object BackoffTrzby { fun dalsiPokusPo(ted: Long, n: Int, nahoda: Random): Long }
internal object Lhuty
internal object PolitikaProstredi                     // kap. 10
/** Zdroj ověření podpisu odpovědi (kap. 10.3). PR 6: VYCHOZI vrací vždy null (fail-closed); fáze 5 dodá skutečný. */
internal fun interface ZdrojOvereniPodpisu { fun overeno(o: OdeslaniVysledek): Boolean?
    companion object { val VYCHOZI = ZdrojOvereniPodpisu { null }
        /** v3.1 (bz): jediné místo výběru zdroje; PokladnaCore ho volá povinně. PR 6: vždy VYCHOZI. */
        internal fun zdrojOvereniPro(prostredi: EetEnvironment): ZdrojOvereniPodpisu = VYCHOZI } }
internal class PodpisProcesu(dispecer: CoroutineDispatcher, casovac: CoroutineDispatcher, limit: Duration)   // kap. 9; v produkci jen VYCHOZI
internal object AuditFronty                          // jediné místo zápisu udalost z fronty, včetně ODCHYLKA_CASU z T5 (Z17)
// core.cas: HlidaniCasu, PrijetiFs, KontextCasu, ZaverCasu, ZapisCasuFs, HlidaniCasuZaklad – kap. 13 [DOH-8]
```

`PokladnaCore.kt:427`: `poVznikuTrzby = PoVznikuTrzby { id -> fronta.odesliPrvni(id) }`. Uvnitř je jen `scope.launch`, výsledek prodeje se nemění.

---

## 3. Schéma a labely

### 3.1 Kde se schéma mění

Schéma v1 zatím **není zmrazené** (R12). Mění se `.sq` přímo a `1.db` se přegeneruje (`16` kap. 8), `.sqm` se nepíše.

**[F8]** Všechny změny DDL z kap. 3.2–3.3 jdou do **samostatného schémového PR před PR 6** (rozsah a pořadí kap. 16). V něm budou spolu s rozhodnutými O10, O12, N11 (`16` v3.9 kap. 13), O9 [F1], O11 [F2] a nálezy op 10, 11. PR 6 mění jen labely, které `1.db` neovlivní.

### 3.2 Změny DDL potřebné pro frontu (do schémového PR)

| Objekt | Změna | Důvod |
|---|---|---|
| `pokus_odeslani.duvod` | + `'PRED_ODESLANIM'` (skupina `LOKALNI_CHYBA`); + `'PODPIS_NEOVEREN'` (skupina `NEPLATNA_ODPOVED`) | O9 [F1]; `26` D11 / bz 1 (do fáze 5 nedosažitelné) |
| `pokus_odeslani.spoustec` | + `'CERTIFIKAT'` | D2 [F3] |
| trigger `pokus_vznik` | + stráž „certifikát aktivní a `platny_do > new.dat_odesl + 600`“, fail-closed | `16` 5.4 bod 4 |
| index `trzba_odmitnute ON trzba (dat_trzby, id) WHERE stav_eet = 'ODMITNUTA'` | nový | souhrn lhůt |
| trigger `trzba_odmitnuti` (BEFORE UPDATE OF `stav_eet`) | `CEKA → ODMITNUTA` jen s posledním ukončeným pokusem tržby `ODMITNUTO` ∧ `kod_chyby IS NOT 4` (`FAULT_CLIENT` má `NULL`) | invariant U5 (op 10) |
| trigger `trzba_znovu_audit` (BEFORE UPDATE OF `stav_eet`) | `ODMITNUTA → CEKA` jen tehdy, když posledním záznamem `udalost` (`max(id)`) je `ZASAH_ODMITNUTA` s `detail = 'trzba=' ‖ new.id`, nebo `vse;do=<maxId>` s `new.id ≤ maxId` (fáze 4) | audit funguje jako oprávnění (vzor `pokladna_z_audit`, `Konfigurace.sq:43-49`; op 11, bz 10) |

Nové `TypUdalosti` nejsou potřeba.

**O9 [F1]** (zamítnuto: sloupec `odeslani_zahajeno` se zápisem před každým `odesli`; `PRERUSENO` s důvodem):

- `pokus_vznik` i index `pokus_jeden_prvni` už `LOKALNI_CHYBA` vyřazují, R24 tedy platí doslova.
- Příznak `faze = ODESLANO` (jen v paměti) se nastaví těsně před `odesli`. Zrušení před tímto bodem → `PRED_ODESLANIM`, po něm → `PRERUSENO`.
- Pád procesu → vždy `PRERUSENO` (T8, konzervativně).

### 3.3 O11 – výčty a konzistence (rozsah a rozhodnutí, [F2])

| Často se mění | Stabilní (zůstává v CHECK) |
|---|---|
| `udalost.typ` (24 + O12 `OVERENI_SPOJENI`) | `db_info.prostredi`, `rezim` |
| `pokus_odeslani.spoustec`, `duvod` + 5 skupinových CHECK (výsledek pokusu) | `trzba.typ`, `stav_eet`, `pokus_odeslani.stav`, booleany, rozsahy, formáty, shoda `data_xml` |
| `cislo_dokladu.duvod_propadnuti` | `cislo_dokladu.ucel`, `stav` |
| O10: vazba storna (CHECK hlídá jen zápornou částku, vazbu `trzba_storno` + `duvod_bez_vazby`) | |
| N11: `trzba_data_nemenna` s výjimkou pro auditované mazání | |

- **Rozhodnuto [F2]: hybrid.** Do vyměnitelných triggerů (fail-closed `NOT IN`, výměna `DROP TRIGGER` + `CREATE TRIGGER` v `.sqm` se záznamem Z11) se přesune jen to, co se mění: `udalost_typ`, `pokus_spoustec`, `pokus_vysledek`, `cislo_propadnuti`.
  - **Každý přesunutý CHECK má trigger pro INSERT i UPDATE** (bz 5): CHECK hlídal obojí, např. `PROBIHA` s `duvod` by `pokus_vznik` nezachytil.
  - `trzba_storno` (O10) a `trzba_data_nemenna` (N11) jsou triggery už dnes. O11 jejich výměnu zapíše jako povolenou cestu (Z11 + `kontrola-sql-povoleno.txt`).
- **Zamítnuto:**
  - všechno do triggerů (≈ 15): zbytečně přepisuje i stabilní invarianty a hrozí regrese;
  - ponechat CHECK a měnit přestavbou tabulky: odporuje Q3 A (FK kaskády, `foreign_keys` v transakci);
  - číselníky + FK: konzistenci stav × kód × důvod tím vyjádřit nejde.

**Dopad:**

- −≈ 9 klauzulí CHECK, +≈ 8 triggerů (INSERT a UPDATE);
- `VycetCheckTest` čte literály z triggerů; zlatý seznam `SchemaSnimekTest` se rozšíří;
- `verifyMigrations` se nemění; `kontrola-sql.pl` se nemění (Z11 platí);
- **požadavky na schémový PR (bz 5):**
  - diferenciální test „staré schéma (CHECK) × nové (triggery)“ na náhodných řádcích INSERT i UPDATE;
  - zvážit otisk `sqlite_master` tabulek evidence při otevření.

### 3.4 Labely (PR 6)

```sql
-- Certifikat.sq
aktivni:            SELECT id, alias, der, platny_do FROM certifikat WHERE aktivni = 1;

-- Trzba.sq (S4: podmínky částečných indexů literálem)
kOdeslani:          SELECT id, prostredi, porad_cis, data_xml, dat_trzby FROM trzba WHERE id = :id AND stav_eet = 'CEKA';
dalsiKOdeslani:     -- kurzor (dat_trzby, id) místo NOT IN (op 12); RUCNE ignoruje backoff tržby (op 5)
                    SELECT t.id, t.prostredi, t.porad_cis, t.data_xml, t.dat_trzby FROM trzba t
                    WHERE t.stav_eet = 'CEKA'
                      AND (t.dat_trzby > :d OR (t.dat_trzby = :d AND t.id > :i))
                      AND (:ignorujBackoff OR t.dalsi_pokus_po IS NULL OR t.dalsi_pokus_po <= :ted OR t.dalsi_pokus_po > :ted + 3600)
                      AND NOT EXISTS (SELECT 1 FROM pokus_odeslani p WHERE p.trzba_id = t.id AND p.stav = 'PROBIHA')
                    ORDER BY t.dat_trzby, t.id LIMIT 1;
neuspech:           UPDATE trzba SET dalsi_pokus_po = :po WHERE id = :id AND stav_eet = 'CEKA';
odmitnout:          UPDATE trzba SET stav_eet = 'ODMITNUTA', dalsi_pokus_po = NULL WHERE id = :id AND stav_eet = 'CEKA';
znovuZaradit:       UPDATE trzba SET stav_eet = 'CEKA', dalsi_pokus_po = NULL WHERE id = :id AND stav_eet = 'ODMITNUTA';
zrusitBackoffKodu8: -- 16 kap. 4.5 beze změny (N10)
souhrnCeka:         SELECT count(*), min(dat_trzby),
                      coalesce(sum(:tedRef - dat_trzby >= 86400 OR dat_trzby > :tedRef + 300), 0),
                      coalesce(sum(:tedRef - dat_trzby >= 172800), 0),
                      coalesce(sum(dat_trzby > :tedRef + 300), 0)
                    FROM trzba WHERE stav_eet = 'CEKA';
souhrnOdmitnute:    -- totéž s WHERE stav_eet = 'ODMITNUTA' (index trzba_odmitnute)
nejblizsiHraniceCeka / …Odmitnute:
                    SELECT min(h) FROM (SELECT dat_trzby + 86400 AS h FROM trzba WHERE stav_eet = 'CEKA'
                                        UNION ALL SELECT dat_trzby + 172800 FROM trzba WHERE stav_eet = 'CEKA') WHERE h > :tedRef;
opakovana8:         SELECT t.id FROM trzba t WHERE t.stav_eet = 'CEKA'
                      AND (SELECT count(*) FROM pokus_odeslani p WHERE p.trzba_id = t.id
                             AND p.stav = 'DOCASNA_CHYBA' AND p.kod_chyby = 8) >= :minPocet
                      AND (SELECT min(p.ukonceno) FROM pokus_odeslani p WHERE p.trzba_id = t.id
                             AND p.stav = 'DOCASNA_CHYBA' AND p.kod_chyby = 8) <= :ted - :minStariS;
stavTrzby:          SELECT stav_eet, pok, dat_prij, dalsi_pokus_po, dat_trzby FROM trzba WHERE id = :id;
eicTrzby:           SELECT eic_popl FROM trzba WHERE id = :id;

-- Pokus.sq
prvniZaslani:       -- STEJNÁ logika jako trigger pokus_vznik; v Kotlinu se nepočítá (náprava R17 změní obojí)
                    SELECT NOT EXISTS (SELECT 1 FROM pokus_odeslani WHERE trzba_id = :id AND stav != 'LOKALNI_CHYBA');
bezi:               SELECT EXISTS (SELECT 1 FROM pokus_odeslani WHERE trzba_id = :id AND stav = 'PROBIHA');
vlozenoId:          SELECT last_insert_rowid();
posledniRelevantni: SELECT id, stav, duvod, kod_chyby, certifikat_id, trzba_id, ukonceno FROM pokus_odeslani
                    WHERE id > :rez AND stav != 'PROBIHA' AND (pri_blokaci = 0 OR stav = 'PRIJATO')
                      AND (stav IN ('PRIJATO', 'ODMITNUTO')
                        OR (stav = 'NEPLATNA_ODPOVED' AND duvod IN ('TEST_PRIZNAK', 'OVERENI_V_OSTREM'))
                        OR (stav = 'LOKALNI_CHYBA' AND duvod IN ('KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI')))
                    ORDER BY id DESC LIMIT 2;
poslednichN:        -- D-f a smyčka ZASTARALA; řez zásahu (op 8)
                    SELECT id, stav, duvod, spoustec, ukonceno FROM pokus_odeslani
                    WHERE id > :rez AND stav != 'PROBIHA' ORDER BY id DESC LIMIT :n;
prijatoPoId:        SELECT EXISTS (SELECT 1 FROM pokus_odeslani WHERE stav = 'PRIJATO' AND id > :id);   -- SYSTEMOVA(zdroj) ruší PRIJATO (op 9)
maxId:              SELECT coalesce(max(id), 0) FROM pokus_odeslani;
pocetNeuspechuTrzby:SELECT count(*) FROM pokus_odeslani WHERE trzba_id = :id
                      AND ((stav = 'DOCASNA_CHYBA' AND kod_chyby = 8) OR stav = 'NEPLATNA_ODPOVED');
posledniPokusTrzby: SELECT stav, duvod, kod_chyby, (SELECT count(*) FROM pokus_odeslani WHERE trzba_id = :id)
                    FROM pokus_odeslani WHERE trzba_id = :id ORDER BY id DESC LIMIT 1;
varovaniPokusu:     SELECT kod, text FROM varovani WHERE pokus_id = :id ORDER BY poradi;
posledniPrijeti:    -- přes index pokus_prijato (op 19)
                    SELECT ukonceno FROM pokus_odeslani WHERE stav = 'PRIJATO' ORDER BY dat_prij DESC LIMIT 1;
prvniPrijatoPo:     -- zdroj=POTVRZENI (kap. 13.4): jen první zaslání (fsNemohlVidet) [DOH-8]
                    SELECT EXISTS (SELECT 1 FROM pokus_odeslani WHERE stav = 'PRIJATO' AND prvni_zaslani = 1
                                     AND ukonceno >= :cas AND id != :krome);
prijatoShodnePo:    SELECT EXISTS (SELECT 1 FROM pokus_odeslani WHERE stav = 'PRIJATO' AND prvni_zaslani = 1
                                     AND ukonceno >= :cas AND abs(dat_prij - ukonceno) <= 300);
datPrijOvereny:     -- ZMĚNA labelu z 5a (nález 16, bz 3, bz 1) [DOH-8]: 600 → 300 s; v PRODUKCI jen ověřený podpis
                    -- [PR 8] nahrazeno: odchylka_casu_s IS NOT NULL AND abs(odchylka_casu_s) <= :mezDb (287 s) + podpis (`29` kap. 1.4)
                    SELECT dat_prij FROM pokus_odeslani WHERE stav = 'PRIJATO' AND abs(dat_prij - dat_odesl) <= 300
                      AND (podpis_overen IS 1 OR (SELECT prostredi FROM db_info WHERE id = 1) IS 'PLAYGROUND')
                    ORDER BY dat_prij DESC LIMIT 1;
-- zahajit, ukoncit (+ odchylka_casu_s, podpis_overen), naLokalniChybu, prerusit, vlozitVarovani: beze změny

-- Udalost.sq
blokacePo:          SELECT id, detail FROM udalost WHERE typ = 'BLOKACE' AND id > :idZasahu ORDER BY id DESC LIMIT 20;
```

`dalsi_pokus_po > :ted + 3600` je pojistka proti hodinám posunutým zpět (strop backoffu tržby je 1 h).

---

## 4. Stavový automat a klasifikace

### 4.1 Přechody

| # | Událost | Zápis (jedna transakce) | Po commitu |
|---|---|---|---|
| T4 | zabrání | v `NonCancellable` (op 1): tržba `CEKA` ∧ ¬`bezi` → `prvni = prvniZaslani` → `priBlokaci ∧ ¬prvni` ⇒ nic (`UzOdeslano`) → aktivní certifikát = `cert.id` ∧ `platny_do > dat_odesl + 600`, jinak nic (`Blokovano(CERT_NEPOUZITELNY)`) → `zahajit` → `vlozenoId` | `ensureActive()` uvnitř `try` → podpis |
| T4a | příprava selhala, zastaralá, zrušení před odesláním | `naLokalniChybu(duvod, text)` v `NonCancellable` | `poVysledku` |
| T4b | chyba programu z `odesli` (kap. 4.3) | `prerusit` + `BLOKACE(blokace=SYSTEMOVA;zdroj=ODESLI;pokus=;verze=)` | `poVysledku` |
| T5 | `PRIJATO` | [`hlidani.kontext` → `vyhodnot`] → `ukoncit` (+ `odchylka_casu_s`, `podpis_overen`) + `vlozitVarovani` + `potvrdit` + `zrusitBackoffKodu8` + události času | `hlidani.poZapisu`, `poVysledku` |
| T5r | zápis T5 selhal | kap. 6.4 | |
| T6 | dočasné / nedoručeno / neplatná | `ukoncit` + (`neuspech` u 8 a nekritické neplatné) + (`BLOKACE` u kritické) | `poVysledku` |
| T7 | `ODMITNUTO` | `ukoncit` + (`odmitnout`, ne u kódu 4) + `BLOKACE`, vznikne-li blokace | `poVysledku` |
| T8 | otevření DB | beze změny (PR 2b) | |
| T9 | zrušení / výjimka | `finally`: `faze == PRIPRAVA` → T4a `PRED_ODESLANIM`, jinak `prerusit` | |
| T10 | zásah | `znovuZaradit` + `ZASAH_ODMITNUTA("trzba=<id>")` / `ZASAH_BLOKACE` | `zpracuj(RUCNE)` |

- `ukonceno` = `hodiny.ted()`.
- Každé `ukoncit`/`potvrdit`/`odmitnout` se kontroluje počtem řádků (`check(… == 1L)`). Nula je deterministická chyba (kap. 6.4).
- **Selhání zápisu T4, T4a, T6 a T7 (op 4, op 13).** `ZapisSelhal` nese fázi `PRED_T4` / `PO_T4_NEODESLANO` / `PO_ODESLANI` (kap. 2.3, v2.1); `nicNeodeslo()` je `true` jen u prvních dvou:
  - deterministické (`KodSqlite.PROGRAM`, `check`) → `ZapisSelhal(true)`: `prerusit` (je-li pokus) + `BLOKACE(blokace=SYSTEMOVA;zdroj=ZAPIS;pokus=<id|maxId>;verze=)` + log E;
  - přechodné → `ZapisSelhal(false)`: konec dávky, naplánovat 1 min. **Pokus nesmí zůstat `PROBIHA` do restartu (v2.1):**
    - hned se zkusí `prerusitTicho` v `withContext(NonCancellable)` (u T4a před odesláním `lokalniTicho(PRED_ODESLANIM)`), stejně jako u T5r;
    - selže-li i to, **úklid osiřelých `PROBIHA`** na začátku každého průchodu dávky (před kontrolou backoffu): pokus `PROBIHA`, jehož `id` není v registru běžících pokusů, se převede na `PRERUSENO` + `udalost(PRERUSENY_POKUS, "pokus=;trzba=;zdroj=BEH")`, stejně jako T8;
    - **registr `bezici` (v3.1, bz v3 4, op v3):** obyčejná `MutableSet<Long>`, přístupná **jen na `zapis.dispatcher`**:
      - `zabrat` registruje `id` v **témže úseku** na dispečeru jako commit T4 (`ZapisDb.zapis(blok, poCommitu = { bezici += id })`, `poCommitu` běží na dispečeru hned po commitu, před uvolněním dispečeru) – závazně v KDoc;
      - úklid předá snímek lambdou `uklidOsirelych { bezici.toSet() }` a vyhodnotí ho **uvnitř téže zápisové operace** jako čtení `vsechnyBezici` a zápis `prerusit`. Čerstvě zabraný pokus tak nikdy nevyhodnotí jako osiřelý;
      - odebrání ve `finally` `odesliJednu` jde přes `withContext(NonCancellable + zapis.dispatcher) { bezici -= id }` (zde není návratová hodnota, CE při návratu nevadí; kód za ním už nic nezapisuje);
    - **přijatá odchylka:** úklid převede na `PRERUSENO` i pokus, u kterého selhal jen lokální zápis T4a (nic neodešlo). Další pokus má pak `prvni_zaslani = false`, což je konzervativní (ke v3 3);
    - čte se existující label `Pokus.vsechnyBezici` (`Pokus.sq:145`), zapisuje `prerusit` v `RepozitarFronty`;
    - testy `ZapisPokTest.osirelyProbiha` a `FrontaSoubehTest.prvniPokusXUklid` (souběh: první pokus commitne T4 během úklidu → pokus zůstane `PROBIHA`, HTTP doběhne, `PRIJATO` zapsáno);
  - `SQLITE_CONSTRAINT` z T4 už **není** `UzBezi`. `bezi` se kontroluje v téže serializované transakci, takže porušení je chyba programu.

### 4.2 Klasifikace (`Klasifikace.vyhodnot`, čistá; podle `EetResult.kt`)

**Pořadí kontrol [F11, rozhodnuto]:**

1. UUID – je-li uvedené a ≠ odeslanému → `UUID_NESOUHLASI`, nekritická (`16` 5.2: „odpověď jiné zprávy nesmí vést na `ODMITNUTA` ani blokaci“);
2. prostředí (`test`, `-ff`, kód 0) → kritická;
3. `Prijato` bez UUID → `UUID_NESOUHLASI`;
4. PRODUKCE bez ověřeného podpisu → `PODPIS_NEOVEREN`;
5. kód.

UUID se porovnává `equals(ignoreCase = true)`. Fronta posílá jen ostrý mód. **Chybějící UUID (`Prijato` i Chyba) + nesoulad prostředí → kritická** (krok 2 před krokem 3; ke v3 1). **Zamítnuto:** prostředí → UUID → kód podle `18` kap. 4, kde by cizí odpověď s `test=true` zablokovala frontu. `18` kap. 4 se mění (kap. 21).

| `EetResult` | Podmínka | `Vysledek` | Pokus (stav / `duvod` / `kod_chyby` / `text`) | Tržba | Dávka, blokace |
|---|---|---|---|---|---|
| kterýkoli s `uuidZpravy ≠ null` ∧ ≠ | [F11] | `Neplatna(UUID_NESOUHLASI)` | `NEPLATNA_ODPOVED`/`UUID_NESOUHLASI`, `text = "pok=" + pok` je-li | `CEKA` + backoff tržby | pokračuje (O4 B) |
| `Prijato` | PRODUKCE ∧ `test`, PG ∧ ¬`test`, nebo `-ff` neodpovídá | `Neplatna(TEST_PRIZNAK, kriticka)` | `TEST_PRIZNAK`, `text = "pok=" + pok` | `CEKA` | konec, `ODPOVED_PROSTREDI` |
| `Prijato` | `uuidZpravy == null` | `Neplatna(UUID_NESOUHLASI)` | `UUID_NESOUHLASI`, `text = "pok=" + pok` | `CEKA` + backoff tržby | pokračuje |
| `Prijato` | PRODUKCE ∧ `podpisOveren != true` (`26` D11, bz 1) | `Neplatna(PODPIS_NEOVEREN)` | `NEPLATNA_ODPOVED`/`PODPIS_NEOVEREN` | `CEKA` + backoff tržby | pokračuje; do fáze 5 nedosažitelné (B-2) |
| `Prijato` | jinak | `Prijato` | `PRIJATO`, `pok`, `dat_prij`, `test`, `podpis_overen`, varování (≤ 10; zkrácená → `text = "varovani zkracena"`) | `POTVRZENA` | pokračuje; reset backoffu; N10 |
| `OverenoOk` | (fronta posílá jen ostrý mód) | `Neplatna(OVERENI_V_OSTREM, kriticka)` | `OVERENI_V_OSTREM` | `CEKA` | konec, `ODPOVED_PROSTREDI` |
| `DocasnaChyba`, `Odmitnuto` | `test` ∧ PRODUKCE | `Neplatna(TEST_PRIZNAK, kriticka)` | `TEST_PRIZNAK`, `text = "kod=<k>"` | `CEKA` | konec, `ODPOVED_PROSTREDI` |
| `DocasnaChyba` | 8 | `Docasna(8)` | `DOCASNA_CHYBA`, 8 | `CEKA` + backoff tržby | K6 |
| `DocasnaChyba` | −1…−999 | `Docasna(k)` | `DOCASNA_CHYBA`, k | `CEKA` | globální backoff (≥ 1 min), konec |
| `Odmitnuto` | 4 | `Odmitnuto(4)` | `ODMITNUTO`, 4 | **`CEKA`** | konec, `CERTIFIKAT_ODMITNUT` (R17) |
| `Odmitnuto` | 6 | `Odmitnuto(6)` | `ODMITNUTO`, 6 | `ODMITNUTA` | konec, `EIC` |
| `Odmitnuto` | 2, 3, 7, jiný | `Odmitnuto(k)` | `ODMITNUTO`, k | `ODMITNUTA` | konec; `SYSTEMOVA` jen 2× po sobě 2/3/7 (R29) |
| `SoapFault(SERVER)` | | `Docasna(FAULT_SERVER)` | `DOCASNA_CHYBA`/`FAULT_SERVER`, `text = faultcode + ": " + faultstring` (ořez 300 po spojení) | `CEKA` | jako −1 (R20) |
| `SoapFault(CLIENT, NEROZPOZNANY)` | | `Odmitnuto(FAULT_CLIENT)` | `ODMITNUTO`/`FAULT_CLIENT`, text jako výše | `ODMITNUTA` | konec; 2× po sobě → `SYSTEMOVA` |
| `NeplatnaOdpoved(d)` | | `Neplatna(d)` | `d` 1:1, `text = surovyPok?.let { "pok=$it" } ?: popis` | `CEKA` + backoff tržby | pokračuje; 2× po sobě → globální backoff (O4 B) |
| `Nedoruceno(d)` | | `Nedoruceno(d)` | `NEDORUCENO`/`d` 1:1 (`TIMEOUT` ≡ `SIT`) | `CEKA` | globální backoff, konec |

Ke každému výsledku se zapíše `http_status`, `transaction_id`, `trvani_ms`, `velikost_b`.

**Lokální výsledky:**

| Situace | Pokus | Dávka |
|---|---|---|
| `Priprava.Chyba(KLIC_DOCASNE_NEDOSTUPNY)` | `LOKALNI_CHYBA`/`KLIC_DOCASNE_NEDOSTUPNY` | konec, plán 1 min. 2 po sobě (`poslednichN` od řezu) se `spoustec ∈ {PRODEJ, RUCNE, POPREDI}` → `PODPIS` (D-f) [D] |
| `KLIC_CHYBI`, `PODPIS`, limit podpisu 10 s, výjimka z `klice.podepisovac` | `LOKALNI_CHYBA`/`KLIC_CHYBI` \| `PODPIS` | `PODPIS`, N14 |
| `VELIKOST`, `SESTAVENI` | `LOKALNI_CHYBA`/… | `SYSTEMOVA` |
| `!jeCerstva()` | `ZASTARALA` | další pokus hned (nové UUID, `dat_odesl`); 3× po sobě → konec + plán 1 min; 6 posledních pokusů (od řezu) `ZASTARALA` → `PODPIS` [D] |
| zrušení před `odesli` | `PRED_ODESLANIM` | – (O9) |
| `PodpisProcesu.zaseknuty` (předchozí podpis přesáhl limit a dosud neskončil) – **Q-b, rozhodnuto 15. 12. 2026** | `LOKALNI_CHYBA`/`PRED_ODESLANIM` (pokus čekal na zámek zaseknutého podpisu, nic neodešlo) | výsledek `PodpisZaseknuty`: konec, plán 15 min; u prvního pokusu audit. Zdroj `PODPIS` („podpis: zaseknuty“) zapíše jen pokus, který **sám přesáhl limit**, nebo **jeden** pokus, když `PODPIS` neplatí a podpis je dál zaseknutý (i po zásahu). Při `pri_blokaci` se nezapisuje |
| bez certifikátu, `platny_do ≤ tedRef + 600` (ke 8) | bez pokusu | `CERT_NEPOUZITELNY` |

### 4.3 Výjimka z `odesli` (ke 3, bz 2, op 18) [F10]

**Stav před F10:** `KtorEetOdesilac.kt` propouštěl IAE i zevnitř výměny, tedy po zahájení POST; z `core` nešlo poznat, jestli zpráva odešla. **Stav po F10 (#59, `main`):** IAE zevnitř výměny je `Nedoruceno(SIT)`; IAE/ISE vznikají jen v kontrolách před I/O (`KtorEetOdesilac.kt` ř. 84–91: prostředí, mezní doba, stáří, brána B-2, jednorázovost).

**Rozhodnuto [F10] – oprava v `eet` (samostatný malý PR před PR 6, kap. 16):**

- IAE zevnitř `vymena` → `Vymena.Vyjimka` → `Nedoruceno(SIT)`, stejně jako ostatní výjimky enginu;
- IAE se propouští jen z kontrol **před I/O**: prostředí, mezní doba, stáří, jednorázovost (`KtorEetOdesilac.kt` ř. 84–91), ISE z brány B-2;
- obrací se tím rozhodnutí B12 z `20` (test 6.2/8 „IAE z `vymena` propadne“) → plný postup s `kontrolor-eet` a `bezpecak`.

**Pojistka v `core` (v2.1, upřesněno v3.1):** výjimka z `odesli` (IAE/ISE kromě zrušení), `trvani = hodiny.monotonicMs() − monoOdesl`:

- `trvani < 1 s` ∧ `!zprava.jeCerstva()` → T4a `ZASTARALA`. Rozhodnuto 13. 12. (`20` kap. 8).
  - Výjimka přišla bez čekání na I/O, takže jde o kontrolu stáří před odesláním a nic neodešlo.
  - **Předpokládá opravu F10:** po ní IAE z výměny nevzniká. Bez F10 by zpráva stará 49–50 s mohla po rychlé chybě výměny projít jako `ZASTARALA`, protože `jeCerstva` (50 s) a pojistka `require` v `odesli` (60 s / −15 s, `stariVMezich` je `internal` v `eet`) se liší. Tvrzení „platí i bez F10“ z v2.1 je proto odstraněné (ke v3 2).
  - PR `eet` (F10) je podmínkou PR 6 (kap. 16). Mez 1 s je konstanta `MEZ_BEZ_IO_MS` a zahrnuje rezervu na plánovač.
- `!zprava.jeCerstva()` ∧ `trvani ≥ 1 s` → **T4b `PRERUSENO` bez `SYSTEMOVA`**, výsledek `Vysledek.Prerusen` (v3.1, ke v3 2): zpráva zestárla během výměny a mohla odejít. Další pokus má `prvni_zaslani = 0`; `nicNeodeslo() = false`; v `poVysledku` jako `Nedoruceno` (globální backoff, konec dávky);
- jinak (zpráva čerstvá) → **T4b `PRERUSENO` + `BLOKACE(SYSTEMOVA;zdroj=ODESLI)`** + log E bez zprávy. Jde o chybu programu; nezjistíme, jestli něco odešlo, proto konzervativně. Chyba programu se tak neopakuje dokola (`20` 7.4).

**Upřesnění z implementace – rozhodnutí autora 15. 12. 2026 (Q-a, kap. 18.1):** po F10 se IAE/ISE z `odesli` rozlišuje podle toho, co se stalo:

- **chyba programu u čerstvé zprávy** (kontroly prostředí, mezní doby a stáří prošly, výjimka přesto vznikla; nic neodešlo) → `LOKALNI_CHYBA`/`SESTAVENI` + `BLOKACE(SYSTEMOVA)`; další pokus má `prvni_zaslani = 1`;
- **jednorázovost** (IAE po úspěšných kontrolách prostředí, mezní doby a stáří – zpráva už mohla odejít dřívějším voláním) → `PRERUSENO` + `BLOKACE(SYSTEMOVA;zdroj=ODESLI)`; další pokus má `prvni_zaslani = 0`.

---

## 5. Blokace (odvozené z DB)

### 5.1 Snímek a pravidla

`SnimekBlokaci` se čte v jedné operaci (`brana.operace` na `zapis.dispatcher`):

- **řez:** `rez` = `pokus=<n>` z posledního `ZASAH_BLOKACE` (jinak 0), `idZasahu` = jeho `udalost.id`;
- `r1, r2` = `posledniRelevantni(rez)`; `poslednichN(rez, 6)`;
- `blokacePo(idZasahu)` (verze, zdroje ZAPIS/ODESLI); `prijatoPoId`;
- aktivní certifikát, `pokladna.eic_popl`, `eicTrzby(r1.trzba_id)`, politika, `tedRef`, `verzeAplikace`.

| Blokace | Platí, když | Uvolní |
|---|---|---|
| `PROSTREDI_NEPOVOLENO` | `PolitikaProstredi ≠ null` (kap. 10) | jen změna kódu (fáze 5) |
| `CERT_NEPOUZITELNY` | žádný aktivní, nebo `platny_do ≤ tedRef + 600` | aktivace platného certifikátu |
| `PODPIS` | `r1` = `LOKALNI_CHYBA` (`KLIC_CHYBI`/`PODPIS`) s `certifikat_id` = aktivní; nebo D-f; nebo 6× `ZASTARALA` (vše od řezu) | změna certifikátu, zásah; **N14:** jeden automatický pokus při `ted ≥ t + 15 min`, kde `t` = `ukonceno` pokusu, který blokaci založil; je-li `ted < t` (hodiny zpět), bere se lhůta jako uplynulá (bz 9) |
| `CERTIFIKAT_ODMITNUT` | `r1` = `ODMITNUTO` 4 s `certifikat_id` = aktivní | změna certifikátu, zásah |
| `ODPOVED_PROSTREDI` | `r1` = kritická `NEPLATNA_ODPOVED` ∧ `BLOKACE(…;pokus=r1;verze=v)` s `v` = aktuální | zásah, aktualizace |
| `SYSTEMOVA` | (`r1`, `r2`) = stejný kód 2/3/7 nebo oba `FAULT_CLIENT`; nebo `r1` = `VELIKOST`/`SESTAVENI`; nebo `BLOKACE(blokace=SYSTEMOVA;zdroj=ZAPIS\|ODESLI;pokus=p;verze=v)` po `idZasahu`, s `v` = aktuální **a bez `PRIJATO` s id > p** (op 9, R27) | zásah, aktualizace, pozdější `PRIJATO` |
| `EIC` | `r1` = `ODMITNUTO` 6 ∧ `eic_popl` tržby = `pokladna.eic_popl` | změna EIČ, zásah |

- **Verze:** `udalost(BLOKACE)` se zapíše v transakci výsledku, který blokaci založil. `SYSTEMOVA` a `ODPOVED_PROSTREDI` platí jen s aktuální verzí. `EIC` a `CERTIFIKAT_ODMITNUT` se aktualizací neuvolňují.
- **Zásah:** řez platí pro všechny blokace odvozené z pokusů včetně D-f a `ZASTARALA` (op 8). `CERT_NEPOUZITELNY` a `PROSTREDI_NEPOVOLENO` → `NelzeUvolnit`.
- Porovnává se jen podle `id`, nikdy podle času.

### 5.2 Dávka a první pokus při blokaci (R27)

- **Dávka** stojí při blokaci. Výjimka: N14 – odejde jedna tržba. Je-li výsledek `PRIJATO`, blokace se znovu vyhodnotí a dávka pokračuje (op 6).
- **První pokus:** při `PROSTREDI_NEPOVOLENO`, `CERT_NEPOUZITELNY` a `PODPIS` se vynechá → `PRVNI_POKUS_BLOKOVAN("trzba=<id>;blokace=<B>")`. Jinak proběhne s `pri_blokaci = 1`. `PRIJATO` → `zaradit(PRODEJ)`.
- Audit se odvozuje i z výsledku (`nicNeodeslo()`), aby zachytil souběh.
- **T4 při blokaci** (`16` 5.4 bod 1): má-li tržba odeslaný pokus → `UzOdeslano`, doslá ji dávka.

### 5.3 D3 – opakovaná chyba 8

Odvozeno bez auditu: tržba `CEKA` s ≥ 5 pokusy `DOCASNA_CHYBA`/8, z nichž první je starší než 24 h [F4]. Backoff tržby se nemění. UI ukáže postup pro obsluhu podle `49` kap. 3 (původně zamýšlený postup podle `26` D1 se u chyby 8 nenabízí).

`StavFronty` má od `49` navíc pole `konecCertifikatu: KonecCertifikatu?` (pásmo konce platnosti aktivního certifikátu z přepočtu fronty, prahy `PrahyCertifikatu`; `49` kap. 6).

### 5.4 D1 – fronta nebrání žádné variantě

| | (a) stejné `porad_cis` | (b) nové `porad_cis` |
|---|---|---|
| výběr | nápravný řádek `CEKA` | totéž |
| `prvni_zaslani` | label `prvniZaslani` i trigger zohlední nahrazenou tržbu (logika je jen v SQL) | jen při volbě `false` |
| lhůty | původní `dat_trzby` | totéž (mění se `trzba_shoda_cisla`) |
| `znovuZaradit` | nahrazenou odmítne (stráž ve schématu) | totéž |
| `EIC`, `odmitnute` | nahrazené nepočítat | totéž |

---

## 6. Algoritmus (pseudokód podle skutečného API)

### 6.1 Požadavky a úloha dávky (N4) [F9]

**Model v3.1 (zjednodušeno po cíleném ověření v3; nahrazuje pseudokód v2.1):** dávka je **jediná dlouhodobá korutina** (`davkovac`) ve scope core. Vzniká jednou s frontou, nikdy podruhé. Probouzí ji `Channel(CONFLATED)`. Sdílený stav čekajících požadavků je pod **jedním** `Mutex`. Úlohy se nezakládají, nespojují ani neruší podle `isActive`, takže závody op v3 1–4 a bz v3 4 (STŘEDNÍ) konstrukcí nevzniknou.

```kotlin
private class Pozadavek(
    val id: Long, val spoustec: Spoustec,
    val konecMs: Long?,                                   // absolutní monotónní konec (založení + limit); null = bez limitu
    val vysledek: CompletableDeferred<VysledekDavky>?,    // null = interní (zaradit), nikdo nečeká
)
private val stavZamek = Mutex()
private val cekajici = LinkedHashMap<Long, Pozadavek>()   // JEN pod stavZamek
private var posledniId = 0L                               // JEN pod stavZamek (v3.2 N2)
private var zastaveno = false                             // JEN pod stavZamek (zapisuje zastavAPockej)
private var ukonceno = false                              // JEN pod stavZamek (zapisuje finally smycky, v3.2 N1)
private val probud = Channel<Unit>(Channel.CONFLATED)     // ztracené probuzení nehrozí: pravdou je `cekajici`
private val davkovac: Job = scope.launch { smycka() }     // v3.2 N4: BEZ `sledovane`; zavri ji ukončí přes zastaveno + probud.close()

override suspend fun zpracuj(s: Spoustec, limit: Duration?): VysledekDavky {
    neaktivni()?.let { return Neaktivni(it) }             // JEN_OVERENI, zdravi ≠ OK
    if (s == SIT) backoff.zrusPoNedoruceni()
    val konecMs = limit?.let { hodiny.monotonicMs() + it.inWholeMilliseconds }
    val p = stavZamek.withLock {                          // v3.2 N1, N2: kontrola stavu i přidělení id pod týmž zámkem
        if (zastaveno || ukonceno) return Neaktivni(DuvodNeaktivity.ZAVRENO)
        Pozadavek(++posledniId, s, konecMs, CompletableDeferred()).also { cekajici[it.id] = it }
    }
    probud.trySend(Unit)
    return try {
        // v3.2 N3: vlastní limit volajícího platí, i když souběžně čeká někdo bez limitu (UI, interní zaradit)
        val cekat = konecMs?.let { it - hodiny.monotonicMs() - REZERVA_VOLAJICIHO_MS }
        val v = if (cekat == null) p.vysledek!!.await() else withTimeoutOrNull(cekat.coerceAtLeast(0)) { p.vysledek!!.await() }
        v ?: run {
            // vypršel vlastní limit: odebrat jen svůj požadavek; průchod pro ostatní běží dál
            // (dokončil-li ho průchod mezi timeoutem a zámkem, platí jeho výsledek)
            stavZamek.withLock { cekajici.remove(p.id) }
            p.vysledek!!.takeIf { it.isCompleted }?.getCompleted() ?: Limit
        }
    } catch (e: CancellationException) {
        // Zrušení volajícího NIKDY neruší dávku ani běžící HTTP: jen odebere vlastní požadavek (týž zámek)
        withContext(NonCancellable) { stavZamek.withLock { cekajici.remove(p.id) } }
        if (currentCoroutineContext().isActive) Neaktivni(DuvodNeaktivity.ZAVRENO) else throw e   // op v3 5: CE nepatří volajícímu
    }
}

/** Interní požadavek bez čekání (první pokus po PRIJATO, časovač N14): žádný Deferred, do efektivního limitu jako „bez limitu“. */
internal fun zaradit(s: Spoustec) = scope.launch(sledovane) {
    stavZamek.withLock {
        if (zastaveno || ukonceno) return@launch                 // v3.2 N4: po zastavení nic nevkládá
        val id = ++posledniId; cekajici[id] = Pozadavek(id, s, null, null)
    }
    probud.trySend(Unit)
}

private suspend fun smycka() {
    try {
        for (x in probud) while (true) {                 // probud.close() v zastavAPockej → for skončí po průchodu
            // začátek průchodu: zastaveno? spouštěč = nejsilnější mezi čekajícími; průchod obslouží ty, kdo teď čekají
            val prujezd = stavZamek.withLock {
                if (zastaveno || cekajici.isEmpty()) null
                else Prujezd(cekajici.values.maxOf { it.spoustec.sila }, cekajici.keys.toSet())
            } ?: break
            val v = try { jednaDavka(prujezd.spoustec) }
                    catch (e: CancellationException) {
                        // v3.2 N1: CE zevnitř bez zrušení této korutiny (např. TimeoutCancellationException) = Chyba, ne konec
                        if (!currentCoroutineContext().isActive) throw e  // skutečné zrušení: zavri() po limitu (T9)
                        log.e { "Dávka: ${e::class.simpleName}" }; Chyba(e::class.simpleName ?: "?")
                    }
                    catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // dávka nikdy nespadne (op 4); jen simpleName
                        log.e { "Dávka: ${e::class.simpleName}" }; Chyba(e::class.simpleName ?: "?") }
            stavZamek.withLock { for (id in prujezd.ids) cekajici.remove(id)?.vysledek?.complete(v) }
            // požadavky přidané během průchodu zůstaly v `cekajici` → další obrátka (N4: RUCNE/SIT během dávky = další průchod)
        }
    } finally {
        // v3.2 N1: zánik smyčky z JAKÉKOLI příčiny (zavri, Error, chyba programu) → nikdo nevisí
        withContext(NonCancellable) {
            stavZamek.withLock {
                ukonceno = true
                cekajici.values.forEach { it.vysledek?.complete(Neaktivni(DuvodNeaktivity.ZAVRENO)) }
                cekajici.clear()
            }
        }
    }
}

/** zavri(), kap. 11.3 (v3.2 N4): bez prujezdBezi; smyčka skončí po aktuálním průchodu. */
internal suspend fun zastavAPockej(limit: Duration = LIMIT_ZAVRENI) {
    stavZamek.withLock { zastaveno = true }
    probud.close()
    if (withTimeoutOrNull(limit) { davkovac.join(); sledovane.pockej() } == null) {
        davkovac.cancelAndJoin(); sledovane.zrusAPockej()         // T9 v odesliJednu ještě přes otevřenou bránu
    }
    // Deferred dokončil finally smyčky (Neaktivni(ZAVRENO)); zbylé první pokusy skončily nebo byly zrušeny
}

/** Efektivní limit před KAŽDOU tržbou (op v3 1): z těch, kdo teď čekají; bez limitu (i interní) má přednost, jinak nejpozdější konec. */
private suspend fun efektivniLimit(): Efektivni = stavZamek.withLock {
    when {
        cekajici.isEmpty() -> Efektivni.NikdoNeceka
        cekajici.values.any { it.konecMs == null } -> Efektivni.BezLimitu
        else -> Efektivni.Do(cekajici.values.maxOf { it.konecMs!! })
    }
}
```

**Pravidla (v3.1) [F9]:**

- **Čekání:** každý volající `zpracuj` čeká na svůj `Deferred`. Připojený volající nedostává `UzBezi` [ODCHYLKA `16` 5.5, drobná]. Interní požadavky (`zaradit`) nikdo nečeká a počítají se jako „bez limitu“.
- **Zrušení volajícího** pod tímtéž zámkem odebere jen jeho požadavek a **nikdy neruší dávku ani běžící HTTP**. Dva souběžně zrušení volající se nemohou přetahovat o počítadlo, protože žádné není.
- **Konec bez čekajících:** dávka před každou tržbou volá `efektivniLimit()`. Při `NikdoNeceka` skončí **mezi tržbami** s interním výsledkem `NikdoNeceka`, který se nikomu nedoručí (rozběhnutý pokus doběhne, je omezený mezní dobou ≤ 20 s). Zbývají-li tržby `CEKA`, zavolá `planovac.naplanuj(prostredi, max(backoff.zbyva(), 1 min))` (ke v3 3).
- **Limit** se čte před každou tržbou ze sdíleného stavu: zrušení BG volajícího při čekajícím UI → UI bez limitu; zrušení UI při čekajícím BG → limit BG (op v3 1).
- **Vlastní limit volajícího (v3.2 N3):** čeká-li souběžně někdo bez limitu (UI, interní `zaradit(PRODEJ)` – běžný stav), průchod limit nemá. Volající s limitem proto čeká `withTimeoutOrNull(konecMs − ted − REZERVA_VOLAJICIHO_MS)`. Po vypršení pod zámkem odebere svůj požadavek a vrátí `Limit`, průchod pro ostatní běží dál.
- **Zánik smyčky (v3.2 N1):** `finally` smyčky pod zámkem nastaví `ukonceno` a dokončí všechny `Deferred` výsledkem `Neaktivni(ZAVRENO)`. `zpracuj` i `zaradit` kontrolují `zastaveno`/`ukonceno` pod týmž zámkem při vkládání. CE zevnitř bez zrušení korutiny (`TimeoutCancellationException`) je `Chyba` a smyčku neukončí.
- **Pokus a HTTP ruší jen `zavri()` po limitu** (`zastavAPockej`: `zastaveno` pod zámkem → `probud.close()` → smyčka skončí po aktuálním průchodu → `join` s limitem → po limitu `cancelAndJoin` → T9). Čekající dokončí `finally` smyčky výsledkem `Neaktivni(ZAVRENO)`. Volající, který sám zrušený není, nikdy nedostane CE: ověřuje se `currentCoroutineContext().isActive` (op v3 5). `davkovac` se nespouští se `sledovane` (v3.2 N4): `zavri()` bez rozběhnutého průchodu nečeká 35 s.
- **iOS BG (přijaté chování):** limit BG úlohy (≈ 25 s) hlídá kontrola `konecMs − ted < timeoutOpakovani() + REZERVA_MS` před každou tržbou. Když systém BG úlohu ukončí (zruší volajícího) uprostřed HTTP, odebere se jen požadavek a pokus doběhne, dokud proces žije. Jinak:
  - uspání procesu → po probuzení dojde k chybě sítě nebo timeoutu a výsledek se zapíše;
  - ukončení procesu → T8 při dalším otevření;
  - pokus, který žádná korutina nedrží (selhal zápis) → úklid osiřelých jako `PRERUSENO` (4.1).
- **UI:** volat `zpracuj` ve scope nezávislém na obrazovce (`25` 3.2) zůstává požadavkem fáze 4. Zrušení obrazovky už ale pokus nepřeruší.
- **Testy (`FrontaSoubehTest`):**
  - dva souběžně zrušení volající → dávka běží dál, oba požadavky odebrané, dávka skončí mezi tržbami, `naplanuj` zavolán;
  - nový volající během doběhu posledního pokusu (po zrušení všech) → týž `davkovac` ho obslouží, druhá korutina nevznikne (počet aktivních dávek = 1);
  - `zavri()` s čekajícím volajícím → volající dostane `Neaktivni(ZAVRENO)`, ne CE; výsledek HTTP je zapsaný (nebo T9 po limitu);
  - BG (limit) + UI (bez limitu), zrušen BG → průchod pokračuje bez limitu, UI dostane výsledek;
  - UI + BG, zrušen UI → průchod skončí `Limit` podle konce BG;
  - zrušení volajícího během HTTP → pokus doběhne, `PRIJATO` zapsáno;
  - **v3.2:**
    - `davkovac` mrtvý (vyhozený `Error` v průchodu, nebo `cancel`) → čekající dostanou `Neaktivni(ZAVRENO)` a nový `zpracuj` nevisí, vrátí `Neaktivni` hned (N1);
    - `TimeoutCancellationException` z průchodu → `Chyba`, smyčka žije (N1);
    - 100 souběžných `zpracuj` → id jedinečná (N2);
    - BG (limit 5 s) + interní `zaradit(PRODEJ)` s pomalým HTTP → BG dostane `Limit` do `konec − rezerva`, průchod pokračuje a interní požadavek se dokončí (N3);
    - `zavri()` bez rozběhnutého průchodu skončí okamžitě, ne za 35 s (N4);
    - `zaradit` po `zastaveno` nic nevloží (N4).
- **Závazné pro PR 6 (v3.2):** souběh této kapitoly se ověří testy souběhu z tohoto seznamu (včetně v3.2). Pseudokód je **normativní v invariantech**, ne v detailech:
  1. jediná korutina dávky;
  2. stav požadavků jen pod jedním zámkem;
  3. zrušení volajícího neruší dávku ani HTTP;
  4. nikdo nečeká navždy;
  5. vlastní limit volajícího se dodrží;
  6. `zavri()` ruší pokus jen po limitu.

### 6.2 Dávka

```kotlin
private suspend fun jednaDavka(s: Spoustec): VysledekDavky {
    repo.uklidOsirelych { bezici.toSet() }                       // v3.1: PŘED backoffem (ke v3 3); snímek uvnitř zápisové operace (bz v3 4)
    if (s.respektujeBackoff) backoff.zbyva()?.let { return Backoff(it).also { planovac.naplanuj(prostredi, it.ms) } }
    var kurzor = Kurzor.ZACATEK; val st = StavDavky()           // předchozí −1/8, počty neplatných a zastaralých
    while (true) {
        when (val e = efektivniLimit()) {                        // v3.1: před každou tržbou (6.1)
            Efektivni.NikdoNeceka -> return NikdoNeceka.also { if (repo.cekajici() > 0) planovac.naplanuj(prostredi, maxOf(backoff.zbyva(), 1.minutes)) }
            is Efektivni.Do -> if (e.konecMs - hodiny.monotonicMs() < timeoutOpakovani() + REZERVA_MS) return Limit
            Efektivni.BezLimitu -> Unit
        }
        val b = blokace.vyhodnot()
        val automat = b.blokace == setOf(PODPIS) && b.automatickyPokusPovolen
        if (b.blokace.isNotEmpty() && !automat) return Blokovano(b.hlavni)
        val t = repo.dalsiKOdeslani(hodiny.ted(), kurzor, ignorujBackoff = s == RUCNE)
            ?: return Hotovo.also { uklidUpozorneni() }         // 7.4
        val v = odesliJednu(t, s, timeoutOpakovani(), priBlokaci = false)
        if (v !is Vysledek.Zastarala) kurzor = Kurzor(t.datTrzby, t.id)   // u ZASTARALA hned znovu tatáž
        when (val a = poVysledku(v, st)) {
            Akce.Pokracovat -> if (automat && v !is Vysledek.Prijato) return Blokovano(PODPIS)   // op 6
            is Akce.Konec -> return a.vysledek
        }
    }
}
```

Mezní doby: `timeoutOpakovani()` = `max(mezni_doba_ms, 10_000).coerceIn(2000, 20000)` (R5). První pokus: `mezni_doba_ms.coerceIn(…)`.

### 6.3 `odesliJednu`

```kotlin
private suspend fun odesliJednu(t: TrzbaKOdeslani, s: Spoustec, timeoutMs: Long, priBlokaci: Boolean): Vysledek {
    if (t.prostredi != core.prostredi) { trvaleNepovoleno("prostredi trzby"); return Blokovano(PROSTREDI_NEPOVOLENO) }  // ke 7, bz 12
    politika?.let { return Blokovano(it) }                                       // B-2 před T4, bez I/O
    if (zastaveno) return Zastaveno
    val odesilac = odesilac() ?: return Blokovano(PROSTREDI_NEPOVOLENO)          // kap. 10.2
    if (podpis.zaseknuty) return PodpisZaseknuty                                  // jen po vypršení limitu (op 2, ke 1)
    val cert = repo.aktivniCertifikat() ?: return Blokovano(CERT_NEPOUZITELNY)
    if (cert.platnyDo <= tedRef() + REZERVA_PLATNOSTI_S) return Blokovano(CERT_NEPOUZITELNY)   // ke 8
    if (!cert.alias.odpovidaProstredi(core.prostredi)) { trvaleNepovoleno("alias"); return Blokovano(PROSTREDI_NEPOVOLENO) } // bz 6
    val datOdesl = realnyCas()
    // T4 (op 1, v2.1): PŘESNĚ withContext(NonCancellable) – bez dispečeru. zabrat sám přepne na zapis.dispatcher;
    // NonCancellable + dispatcher by při návratu (změna dispečera) vyhodil CancellationException a díra by se vrátila
    val z = withContext(NonCancellable) { repo.zabrat(t.id, s, cert.id, datOdesl, priBlokaci, uuid()) }
    val pokus = when (z) { is Zabrani.Ok -> z.pokus /* bezici += id v zabrat: týž úsek na dispečeru jako commit T4 */; Zabrani.UzBezi -> return UzBezi
                           Zabrani.UzOdeslano -> return UzOdeslano; Zabrani.Certifikat -> return Blokovano(CERT_NEPOUZITELNY)
                           is Zabrani.Selhalo -> return ZapisSelhal(z.det, ZapisFaze.PRED_T4) }
    var faze = Faze.PRIPRAVA; var zapsano = false
    try {
        currentCoroutineContext().ensureActive()                                  // zrušení po T4 → finally → PRED_ODESLANIM
        val h = TrzbaHlavicka(pokus.uuid, datOdesl, pokus.prvni, overeni = null)
        val p = podpis.priprav { odesilac.priprav(klice.podepisovac(core.prostredi, cert.alias, cert.der), h, t.dataXml) }
        val zprava = when (p) {
            PodpisVysledek.Limit -> return lokalni(pokus, PODPIS, "podpis: limit").also { zapsano = true }
            PodpisVysledek.Zaseknuty -> return lokalni(pokus, PODPIS, "podpis: zaseknuty").also { zapsano = true }
            is PodpisVysledek.Vyjimka -> return lokalni(pokus, PODPIS, "podepisovac: " + p.typ).also { zapsano = true }
            is PodpisVysledek.Ok -> when (val r = p.priprava) {
                is Priprava.Chyba -> return lokalni(pokus, DuvodPokusu.z(r.druh), r.popis).also { zapsano = true }
                is Priprava.Ok -> r.zprava } }
        if (!zprava.jeCerstva()) return lokalni(pokus, ZASTARALA, null).also { zapsano = true }
        val tedOdesl = hodiny.ted(); val monoOdesl = hodiny.monotonicMs()        // [DOH-8]
        faze = Faze.ODESLANO                                                     // O9
        val o = try { odesilac.odesli(zprava, timeoutMs) }
        catch (e: CancellationException) { throw e }                             // CE je podtřída ISE – první
        catch (e: IllegalArgumentException) { return chybaOdesli(pokus, zprava, e).also { zapsano = true } }   // kap. 4.3
        catch (e: IllegalStateException) { return chybaOdesli(pokus, zprava, e).also { zapsano = true } }
        val podpisOveren: Boolean? = zdrojOvereni.overeno(o)                      // injektovaný ZdrojOvereniPodpisu (v2.1, bz 1);
                                                                                  // PR 6: VYCHOZI vrací null; Z18 jiný zdroj nepustí
        val v = Klasifikace.vyhodnot(o, zprava.uuidZpravy, core.prostredi, podpisOveren)
        val prijeti = (v as? Vysledek.Prijato)?.let { PrijetiFs(core.prostredi, pokus.id, t.id, datOdesl, it.datPrij,
            t.datTrzby, tedOdesl, monoOdesl, hodiny.ted(), hodiny.monotonicMs(), it.varovani.map { w -> w.kod }.toSet(),
            fsNemohlVidet = pokus.prvni, podpisOveren = podpisOveren) }
        val w = repo.zapisVysledek(pokus, t, v, o, prijeti)                      // T5–T7, NonCancellable, kap. 6.4
        zapsano = true
        return w                                                                 // v, nebo ZapisSelhal
    } finally {
        if (!zapsano) withContext(NonCancellable) {
            if (faze == Faze.PRIPRAVA) repo.lokalniTicho(pokus, PRED_ODESLANIM) else repo.prerusitTicho(pokus)   // T9
        }
        withContext(NonCancellable + zapis.dispatcher) { bezici -= pokus.id }    // registr jen na dispečeru (4.1, v3.1)
    }
}
// Q-b (15. 12. 2026): pokus čekající na zámek zaseknutého podpisu → LOKALNI_CHYBA/PRED_ODESLANIM + PodpisZaseknuty;
//   zdroj PODPIS („podpis: zaseknuty“) jen pokus, který přesáhl limit, nebo jeden pokus při neplatném PODPIS a dál zaseknutém podpisu; při pri_blokaci se nezapisuje
// Q-a (15. 12. 2026): chybaOdesli rozlišuje chybu programu u čerstvé zprávy (LOKALNI_CHYBA/SESTAVENI + SYSTEMOVA, prvni_zaslani=1)
//   od jednorázovosti (PRERUSENO + SYSTEMOVA(zdroj=ODESLI), prvni_zaslani=0)
// lokalni(...) = withContext(NonCancellable) { repo.naLokalniChybu(...) } – PŘESNĚ NonCancellable bez dispečeru (jako T4);
//   přechodná chyba zápisu → lokalniTicho, pak ZapisSelhal(false, PO_T4_NEODESLANO) (4.1)
// chybaOdesli (v2.1, kap. 4.3): trvani = hodiny.monotonicMs() − monoOdesl
//   trvani < MEZ_BEZ_IO_MS (1 s) ∧ !zprava.jeCerstva() → T4a ZASTARALA
//   !zprava.jeCerstva()                                 → T4b PRERUSENO bez SYSTEMOVA → Vysledek.Prerusen
//   jinak                                               → T4b PRERUSENO + SYSTEMOVA(zdroj=ODESLI) → Vysledek.ChybaOdesli
```

**Závazné pro kodera a KDoc `RepozitarFronty.zabrat`/`lokalni` (v2.1, op 1):**

- Volají se **přesně** `withContext(NonCancellable) { … }`, bez dispečeru v kontextu. Na `zapis.dispatcher` přepíná až `ZapisDb.zapis` uvnitř.
- `withContext(NonCancellable + zapis.dispatcher)` by při návratu (změna dispečera) vyhodil `CancellationException` už po commitu T4. Díra z op 1 by se tím vrátila.
- Test `FrontaObnovaTest.zruseniNaNavratuZT4` zůstává.
- **`podpisOveren`** smí pocházet jen z `zdrojOvereni.overeno(o)` (Z18, kap. 14.3). Literál ani jiný výraz jako argument `Klasifikace.vyhodnot(…, podpisOveren)` ani `PrijetiFs(…, podpisOveren = …)` se nepřipouští.

### 6.4 Zápis výsledku, T5 s hlídáním času a T5r

```kotlin
suspend fun zapisVysledek(pokus, t, v, o, prijeti): Vysledek = withContext(NonCancellable) {
    if (v !is Vysledek.Prijato) return@withContext zapisJinak(pokus, t, v, o)    // T6/T7; selhání → kap. 4.1 (op 4)
    var bezCasu = false; var opakovani = 0
    while (true) {
        var faze = FazeT5.ZAPIS; var zaver: ZaverCasu? = null
        try {
            zapis.zapis {
                if (!bezCasu && prijeti != null && hlidaniAktivni) {             // [DOH-8] kontext → vyhodnot → ukoncit …
                    faze = FazeT5.HLIDANI
                    zaver = hlidani.vyhodnot(prijeti, hlidani.kontext(this))
                    faze = FazeT5.ZAPIS
                }
                t5(pokus, t, v, o, odchylka = zaver?.odchylkaPokusuS, podpisOveren = prijeti?.podpisOveren)
                zaver?.udalosti?.forEach { AuditFronty.cas(this, hodiny.ted(), it) }
            }
            zaver?.let { z -> bezpecne { hlidani.poZapisu(prijeti!!, z) } }       // suspend, v téže korutině hned po commitu (ne launch); obranný catch
            return@withContext v
        } catch (e: CancellationException) { throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {          // klasifikace selhání T5 (16 5.4)
            if (faze == FazeT5.HLIDANI && !bezCasu) { bezCasu = true; log.w { "Hlidani casu: ${e::class.simpleName}" }; continue }
            val det = sqliteKod(e) in KodSqlite.PROGRAM || e is IllegalStateException
            if (det || ++opakovani >= 3 || core.zdravi.value != ZdraviDb.OK) {
                bezpecne { zapis.zapis { prerusit(pokus.id); AuditFronty.zapisPokSelhal(this, pokus.id, t.id)
                                         if (det) AuditFronty.systemova(this, "ZAPIS", pokus.id, verze) } }
                return@withContext ZapisSelhal(det, ZapisFaze.PO_ODESLANI)       // tržba CEKA; POK znovu deduplikací FS
            }
        }
    }
}
```

- `ZAPIS_POK_SELHAL` nenese POK, EIČ ani Data.
- `hlidaniAktivni` platí jen v režimu `PLNY`.
- Výjimka z hlídání času se uvnitř T5 nechytá. Rozhoduje lokální `faze`, opakování bez času se do T5r nepočítá [DOH-8].

### 6.5 `poVysledku` (společné pro dávku i první pokus, N1)

| `Vysledek` | Akce |
|---|---|
| `Prijato` | `backoff.reset()`; pokračovat |
| `UzBezi`, `UzOdeslano` | pokračovat |
| `Neplatna` nekritická | 2× po sobě → globální backoff, `naplanuj`, konec + `NEPLATNA_ODPOVED` 1×/24 h (zapsat i při `posledni > ted`, bz 9); jinak pokračovat |
| `Docasna(8)` a předchozí nebyla −1/8 | pokračovat (K6) |
| `Docasna`, `Nedoruceno`, `Prerusen` (v3.1) | backoff, `naplanuj`, `Konec(Backoff)` |
| `KlicDocasne` | `naplanuj(1 min)`, `Konec(CekaNaOdemceni)` |
| `Zastarala` | 3× po sobě → `naplanuj(1 min)`, konec; jinak pokračovat |
| `LokalniChyba(PODPIS, KLIC_CHYBI)`, `PodpisZaseknuty` | `naplanuj(15 min)`, `Konec(Blokovano(PODPIS))` |
| `LokalniChyba(VELIKOST, SESTAVENI)`, `ChybaOdesli`, `ZapisSelhal(true)` | `Konec(Blokovano(SYSTEMOVA))` |
| `ZapisSelhal(false)` | `naplanuj(1 min)`, konec |
| `Odmitnuto`, kritická `Neplatna`, `Blokovano` | `Konec(Blokovano(b))` / `KonecPoOdmitnuti` (R29) |
| `PredOdeslanim`, `Zastaveno` | konec (`Neaktivni(ZAVRENO)`) |

### 6.6 První pokus (T1–T3 → `odesliPrvni`)

```kotlin
fun odesliPrvni(id: TrzbaId) {
    if (zastaveno) { scope.launch(sledovane) { bezpecne { audit.prvniPokusBlokovan(id, duvod = "ZAVRENO") } }; return }   // ke 5
    scope.launch(sledovane) { bezpecne { prvni(id) } }                                    // nikdy neblokuje
}
private suspend fun prvni(id: TrzbaId) {
    val b = blokace.vyhodnot()
    if (b.blokace.any { it in R27_VYNECHAT }) { audit.prvniPokusBlokovan(id, b.hlavni); planujPodle(b); return }
    var v: Vysledek
    var n = 0
    do {                                                                                  // ke 2: ZASTARALA až 3×
        val t = repo.kOdeslani(id) ?: return
        v = odesliJednu(t, PRODEJ, mezniDoba(), priBlokaci = b.blokace.isNotEmpty())
    } while (v is Vysledek.Zastarala && ++n < 3)
    if (v.nicNeodeslo()) { audit.prvniPokusBlokovan(id, v); planovac.naplanuj(prostredi, 1.minutes) }
    poVysledku(v, StavDavky())
    if (v is Vysledek.Prijato && (b.blokace.isNotEmpty() || backoff.aktivni() || repo.cekajici() > 0))
        zaradit(PRODEJ)                                                                   // R27; op 7, ke 4 (§ 20 bezodkladně)
}
```

`zaradit(PRODEJ)` jen zařadí interní požadavek bez čekání (6.1). Běží-li dávka, požadavek vyzvedne.

---

## 7. Backoff a spouštěče (R6)

### 7.1 Globální (paměť)

- Kroky 15 s → 30 s → 1 min → 2 min → 5 min, strop 10 min, jitter ±20 % z `nahoda`.
- Po dočasné chybě (−1, 8, `FAULT_SERVER`) je minimum 1 min.
- Měří se `hodiny.monotonicMs()` (smlouva: včetně spánku).
- `PRIJATO` resetuje; `SIT` ruší jen `NEDORUCENO`.
- Po restartu je prázdný [D].

### 7.2 Tržby (DB `dalsi_pokus_po`)

- Kód 8 a nekritická `NEPLATNA_ODPOVED`: `min(1 h, 1 min × 2^(n−1))` ± 20 %, `n = pocetNeuspechuTrzby`.
- `PRIJATO` ruší backoff z kódu 8 (N10).
- `znovuZaradit` ho nuluje, `RUCNE` ho ignoruje.

### 7.3 Spouštěče

| Spouštěč | Kdo | Backoff |
|---|---|---|
| `PRODEJ` | první pokus; po `PRIJATO` doslání (6.6) | ignoruje globální |
| `START` | `shared` po `otevri` → `Ok` | respektuje |
| `SIT`, `POPREDI`, `PLAN`, `POZADI` | PR 7 | `SIT` ruší jen `NEDORUCENO` |
| `RUCNE` | UI, zásahy | ignoruje globální i tržby |
| `CERTIFIKAT` | PR 4 po commitu aktivace (D2) [F3] | ignoruje globální |
| `UZAVERKA` | fáze 4 | respektuje |

### 7.4 Plánování

- `naplanuj` z `poVysledku`; u prvního pokusu i při `nicNeodeslo()`.
- **Časovač ve scope core (op 19)** se probudí v okamžiku nejbližší z těchto událostí:
  - hranice 24/48 h;
  - `platny_do − 600` (vznik `CERT_NEPOUZITELNY`);
  - čas automatického pokusu N14.

  Při N14 se zavolá `zaradit(PLAN)` (interní požadavek bez čekání, 6.1).
- `naplanujUpozorneni(hranice24h)` jen tehdy, když se nejbližší hranice změnila. `zrusUpozorneni` jen tehdy, když nic nečeká a neexistují odložené DB (Q8 A). V PG se nevolá [D].

---

## 8. Lhůty, `StavFronty`, Flow

### 8.1 Lhůty (R7, `25` kap. 17) [F5]

- `tedRef = max(hodiny.ted(), casFs, datPrijOvereny)`;
- `věk = max(0, tedRef − dat_trzby)`;
- `CEKA` i `ODMITNUTA` se počítají;
- `dat_trzby > tedRef + 300` se počítá do `po24h` i do `vBudoucnosti`.

### 8.2 Přepočet

- **Spouštěče přepočtu** (`conflate`):
  - notifikace SQLDelight (`trzba`, `pokus_odeslani`, `udalost`, `certifikat`, `pokladna`);
  - změna paměti;
  - časovač (7.4).
- **Čtení:** jedna `brana.operace { brana.hlidej { … } }` na `zapis.dispatcher`.
- **`stav`:** `stateIn(scope, Eagerly)` [D]. Při `DbZavrenaException` → `NEAKTIVNI`, další čtení už neproběhne.
- **`stavTrzby(id)`:** stejná brána; po zavření Flow skončí (`takeWhile`).

---

## 9. Certifikát a podpis

- **Certifikát** z DB (`Certifikat.aktivni`).
- **Kontroly před T4:**
  - `platny_do > tedRef + 600` (N15, ke 8); stráž v `pokus_vznik`;
  - přesný tvar aliasu `AliasKlice` (prefix + otisk16) podle prostředí DB (bz 6, `31` O-51).
- **Podepisovač** vznikne pro každý pokus. Výjimka z `podepisovac` → `PODPIS`.
- **`PodpisProcesu` (op 2, ke 1, bz 4, op 15)** – jedna instance na proces (`VYCHOZI`). Testy si vytvoří vlastní s `StandardTestDispatcher` a virtuálním zdrojem času.

  ```kotlin
  internal class PodpisProcesu(dispecer: CoroutineDispatcher, casovac: CoroutineDispatcher, private val limit: Duration) {
      private val scope = CoroutineScope(SupervisorJob() + dispecer)   // NENÍ potomkem scope core ani úlohy pokusu
      private val straz = CoroutineScope(SupervisorJob() + casovac)    // strážce zámku; NE na dispečeru podpisu (ten blokuje d)
      private val zamek = Mutex()                                       // souběžné podpisy čekají (zrušitelně), neselžou
      @Volatile var zaseknuty = false; private set                       // pro celý proces (přežije zavri/otevri)
      suspend fun priprav(blok: () -> Priprava): PodpisVysledek {
          if (zaseknuty) return Zaseknuty
          zamek.lock()                                                  // čekání ve frontě je zrušitelné
          if (zaseknuty) { zamek.unlock(); return Zaseknuty }
          val d = scope.async { blok() }                                // limit běží od začátku podpisu, ne od čekání
          // mezi lock() a straz.launch není bod zrušení (žádné suspend volání) → zámek vždy převezme strážce
          straz.launch {                                                // v2.1: zámek drží strážce, ne volající
              try {
                  if (withTimeoutOrNull(limit) { d.join() } == null) {  // po limitu: zaseknutý, dokud d neskončí
                      zaseknuty = true; d.invokeOnCompletion { zaseknuty = false }
                  }
              } finally { zamek.unlock() }                              // v3.1 (bz): vždy ve finally
          }
          return withTimeoutOrNull(limit) { d.await() }?.let { Ok(it) } ?: Limit   // zrušení volajícího zámek NEuvolní
      }
  }
  ```

  - Výjimku z `blok` (podepisovač) převede `PodpisVysledek.Vyjimka(simpleName)`.
  - `cancelAndJoin` úlohy pokusu na blokující podpis nečeká (bz 4).
  - Pozdní výsledek se zahodí.
  - Čekání ve frontě zámku trvá nejvýš limit předchozího podpisu.
  - **Zrušení volajícího během podpisu (v2.1):** zámek dál drží strážce. Další podpis se tedy nespustí, dokud blokující `d` neskončí, nebo dokud po limitu neplatí `zaseknuty` (pak další podpis hned vrátí `Zaseknuty`). Test `PodpisProcesuTest.zruseniVolajicihoBehemPodpisu`: zrušit volajícího, druhý `priprav` nezačne dřív, než `d` skončí; po limitu dostane `Zaseknuty`.
  - `casovac` = `Dispatchers.Default` v produkci, v testech testovací dispečer (op 15).
  - **V produkci jen `PodpisProcesu.VYCHOZI`** (v3.1, bz): vlastní instance by obešla procesní `zaseknuty` i serializaci. Konstruktor je `internal` a KDoc to uvádí; Z18 povoluje `PodpisProcesu(` jen v `fronta/PodpisProcesu.kt` (`VYCHOZI`) a testech.
- **Q-b (rozhodnutí autora 15. 12. 2026):** pokus, který jen čekal na zámek zaseknutého podpisu, je `LOKALNI_CHYBA`/`PRED_ODESLANIM` s výsledkem `PodpisZaseknuty`; zdroj blokace `PODPIS` zapíše jen pokus přesahující limit, nebo jeden pokus při neplatném `PODPIS` a dál zaseknutém podpisu (i po zásahu); při `pri_blokaci` se nezapisuje (kap. 4.2).
- **Q-d (rozhodnutí autora 15. 12. 2026):** v PRODUKCI je trigger `trzba_potvrzeni_podpis` **nevyměnitelný** (nesmí být mezi vyměnitelnými objekty v `kontrola-sql-povoleno.txt`, `11`).
- **Fake:** `FakeKlice` (OK, výjimka `EetPodpisException(druh)`, zaseknutí, cizí výjimka) a `FakeOdesilac` (`priprav` = `EetPriprava.priprav`, `odesli` podle skriptu).

---

## 10. Prostředí a brána B-2 (3. vrstva) [F6]

### 10.1 Vrstvy

| # | Vrstva | Kde |
|---|---|---|
| 1 | `posliSoap` `check` | `eet/transport/EetTransport.kt:107` |
| 2 | továrna, konstruktor, `odesli` | `eet/odesilani/KtorEetOdesilac.kt:37-51, 73, 87` |
| **3** | **`PolitikaProstredi`** | `core/fronta/PolitikaProstredi.kt` – před T4; **nikdy nevolá `vytvor(PRODUKCE)` ani podepisovač** |

```kotlin
internal object PolitikaProstredi {
    /** [F6] Vlastní konstanta core; fáze 5 přepíná spolu s eet. */
    internal const val OSTRY_PROVOZ_CORE = false
    /** Produkční volání – bez parametrů brány (bz 8; Z18 hlídá, že vyhodnotPro volají jen testy). */
    fun vyhodnot(prostredi: EetEnvironment, rezim: RezimDb): Blokace? =
        vyhodnotPro(prostredi, rezim, OVERENI_PODPISU_ODPOVEDI, OSTRY_PROVOZ_CORE)
    internal fun vyhodnotPro(prostredi: EetEnvironment, rezim: RezimDb, branaEet: Boolean, branaCore: Boolean): Blokace? = when {
        rezim != RezimDb.PLNY -> PROSTREDI_NEPOVOLENO
        prostredi == PRODUKCE && !(branaEet && branaCore) -> PROSTREDI_NEPOVOLENO
        else -> null
    }
}
```

### 10.2 Chování

- Politika se vyhodnotí jednou při vzniku fronty. Projeví se ve `StavFronty`, v `zpracuj` i v prvním pokusu.
- **`odesilac()`:** `vytvor` jen při otevřené politice, výsledek se uloží do paměti.
  - IAE → `PROSTREDI_NEPOVOLENO` (paměť, log E);
  - jiná výjimka → log W, plán 15 min;
  - `odesilac.prostredi ≠ prostrediDb` → trvale `PROSTREDI_NEPOVOLENO` v paměti.
- **Tržba nikdy do jiného prostředí (R1):** `t.prostredi`, odesílač, `PovolenaDb`, přesný tvar aliasu (`AliasKlice`) a `PripravenaZprava.prostredi`.

### 10.3 Vazba brány na ověření podpisu (bz 1)

- **Kód:**
  - `Klasifikace` v PRODUKCI vyžaduje `podpisOveren == true`, jinak `PODPIS_NEOVEREN` (tržba `CEKA`, `26` D11);
  - `podpis_overen` se zapisuje do pokusu;
  - `datPrijOvereny` a zápis `casFs` v PRODUKCI vyžadují ověřený podpis (kap. 13.4).
- **Zdroj `podpisOveren` (v2.1):**
  - injektovaný `ZdrojOvereniPodpisu` (parametr konstruktoru `FrontaEet`, kap. 2.3);
  - v PR 6 `VYCHOZI` vrací vždy `null` (fail-closed); fáze 5 dodá skutečný zdroj;
  - `odesliJednu` předává jen hodnotu ze zdroje, nikdy literál; Z18 jiný zdroj argumentu `podpisOveren` nepustí (kap. 14.3).
- **Testy:**
  - `PolitikaProstrediTest`: tabulka prostředí × režim × `branaEet` × `branaCore`;
  - `BranaB2CoreTest`, **parametrizovaný přes `Spoustec.entries`** (v2.1):
    - tripwire `assertFalse(OVERENI_PODPISU_ODPOVEDI)`, `assertFalse(OSTRY_PROVOZ_CORE)`;
    - produkční DB s fake továrnou, **která pro PRODUKCI odesílač vrátí** (bz 1). Pro každý spouštěč z `Spoustec.entries` platí: `vytvor`, `podepisovac` ani `sign` se nezavolají, pokus nevznikne, tržba zůstane `CEKA` a `StavFronty.blokace = {PROSTREDI_NEPOVOLENO}`;
    - navíc vstupy `znovuZaradit` + dávka, `uvolnitBlokaci(PROSTREDI_NEPOVOLENO)` (→ `NelzeUvolnit`), automatický pokus N14, první pokus (→ `PRVNI_POKUS_BLOKOVAN`);
  - `ZdrojOvereniTest` (v2.1): fake zdroj vrací `true`, `false` a `null`. Hodnota dojde beze změny do `Klasifikace.vyhodnot` (PG: `Prijato`; PRODUKCE s otevřenou bránou přes `vyhodnotPro` v testu: `true` → `Prijato`, jinak `PODPIS_NEOVEREN`) i do `pokus_odeslani.podpis_overen`;
  - `BranaB2VazbaTest`:
    - `Klasifikace` v PRODUKCI s `podpisOveren ∈ {null, false}` → `PODPIS_NEOVEREN`, v PG → `Prijato`;
    - **tripwire (v2.1, odolný proti `VYCHOZI = { true }`):**
      - (a) výchozí zdroj je fail-closed, dokud je brána zavřená: pro libovolný `OdeslaniVysledek` (i platný `Prijato`) vrací `VYCHOZI.overeno(o)` hodnotu ≠ `true` (`null` nebo `false`). Nahrazení natvrdo `{ true }` test hned shodí;
      - (b) je-li `OSTRY_PROVOZ_CORE == true`, test vyžaduje, aby `FrontaEet` v PRODUKCI **nedostala výchozí zdroj**. Produkční sestavení (`PokladnaCore`) bere zdroj povinně z `internal fun ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi)` (v3.1, bz). Test volá právě tuto funkci: pro PRODUKCI musí vrátit jiný zdroj než `VYCHOZI` (porovnání identity `!==`) a ten musí pro podvržený `Prijato` bez platného podpisu vrátit `false`.
    - Přepnutí brány bez skutečného ověření podpisu tak test vždy shodí. Fáze 5 musí doplnit ověření, `podpis_overen = 1` a `casFs` jen z ověřených.

---

## 11. Souběh a zavírání (`16` 5.6, N1, N4, K1–K6)

### 11.1 Invarianty

- **Na tržbu nejvýš jeden běžící pokus:** T4 + `pokus_jeden_bezici` (K1). Výběr vylučuje `PROBIHA` (K2).
- Pozdní POK neexistuje (K3). Výsledek se zapisuje jen do `PROBIHA`.
- **Nejvýš jedna úloha dávky** (F9), bez ztráty probuzení (N4, 6.1).
- **První pokusy běží mimo dávku.** Duplicitu hlídá DB. Podpisy jsou serializované a souběžný podpis čeká, neselže (ke 1).
- Počet souběžných HTTP = 1 dávka + rozběhnuté první pokusy, bez limitu [D].
- Detekce zařízení frontu nikdy neblokuje; fronta nevolá `overZarizeniProProdej` (Z15).

### 11.2 Čtení a zápisy

- **Zápisy:** `zapis.zapis {}`.
- **Čtení:** `withContext(zapis.dispatcher) { brana.operace { brana.hlidej { … } } }`.
- HTTP a podpis neběží uvnitř `brana.operace`. Doběhnutí hlídá počítadlo fronty `sledovane`: první pokusy, interní zařazení a audity, ne podpisové `Deferred`. Dlouhodobá korutina `davkovac` se se `sledovane` **nespouští** (v3.2 N4). `zastavAPockej` ji ukončí: `zastaveno` pod `stavZamek` → `probud.close()` → smyčka skončí po aktuálním průchodu → `join` s limitem (kap. 6.1). `prujezdBezi` odpadá.
- **Závazné pro kodera a KDoc (v3.2):**
  - `ZapisDb.zapis` serializuje transakce (`zapis.dispatcher` = `limitedParallelism(1)`, kap. 3.1 `16`); invarianty fronty (T4 × úklid, registr `bezici`) na tom stojí;
  - `poCommitu` v `ZapisDb.zapis(blok, poCommitu)` běží **bez suspenze** hned po commitu, na témže dispečeru a před uvolněním dispečeru. Na tom stojí registr `bezici` (4.1); suspendující `poCommitu` je chyba.

### 11.3 `zavri()` [ODCHYLKA `22` 5.3 krok 3]

```text
zavriPodZamkem():
  0. fronta.zastavAPockej(LIMIT_ZAVRENI = MAX_TIMEOUT_MS + LIMIT_PODPISU + 5 s = 35 s)   ← před bránou
       zastaveno = true (nové T4 se nespustí; odesliPrvni zapíše PRVNI_POKUS_BLOKOVAN(duvod=ZAVRENO); zpracuj → Neaktivni);
       zastaveno pod stavZamek, probud.close() → smyčka dávky skončí po aktuálním průchodu; join s limitem, první pokusy doběhnou;
       po limitu cancelAndJoin sledovaných vč. davkovac (T9 ještě přes otevřenou bránu; na blokující podpis se nečeká – bz 4);
       čekající Deferred dokončí finally smyčky výsledkem Neaktivni(ZAVRENO) (v3.2 N1; nezrušený volající nedostane CE)
  1. brana.zavri() … (beze změny)
```

`zdravi ≠ OK`: zápisy selžou, dávka skončí `Neaktivni(POSKOZENA)`, pokus v běhu → T8.

---

## 12. Obnova po pádu (`16` 5.7)

- **T8:** `PROBIHA` → `PRERUSENO`, další pokus `prvni_zaslani=false`.
- **Zrušení v běhu:**
  - před `odesli` (včetně okamžiku těsně po T4, op 1) → `PRED_ODESLANIM`;
  - po zahájení → `PRERUSENO`;
  - chyba z `odesli` → `PRERUSENO` (kap. 4.3).
- **Přijetí u FS:** deduplikace podle šestice (`26` D4). Selhání T5r → tržba `CEKA`, POK se získá znovu.

---

## 13. Rozhraní s PR 8 (hlídání času) – DOHODNUTÉ s PR 8, 14. 12. 2026 (2. kolo: `29` kap. 10.2)

### 13.1 Zásady

1. Fronta volá hlídání času, nikdy naopak.
2. Vstupem je jen ověřený `Prijato` (POK, UUID, prostředí, `test`/`-ff`), z PRODUKCE i PLAYGROUNDU. `casFs` se zapisuje jen v PRODUKCI. `JEN_OVERENI` hlídání nevolá.
3. Selhání hlídání času nikdy nemění výsledek pokusu ani tržby.

### 13.2 Typy (balíček `cz.ok3nko.pokladna.core.cas`)

```kotlin
internal class PrijetiFs(
    val prostredi: EetEnvironment, val pokusId: Long, val trzbaId: Long,
    val datOdeslS: Long,          // dat_odesl (realnyCas)
    val datPrijS: Long,
    val datTrzbyS: Long,          // PR 8: dat_trzby > dat_prij + 120 s
    val tedOdeslaniS: Long,       // hodiny.ted() až po priprav a jeCerstva, těsně před odesli
    val odeslaniMonoMs: Long,
    val tedOdpovediS: Long, val odpovedMonoMs: Long,
    val varovaniKody: Set<Int>,   // varování 4 zobrazí StavCasu (PR 8)
    val fsNemohlVidet: Boolean,   // = prvni_zaslani pokusu (R24/D7); false: duplicita, FS mohl vrátit původní dat_prij
    val podpisOveren: Boolean?,   // PR 6 vždy null (fáze 5)
)
internal interface HlidaniCasu {
    fun kontext(db: PokladnaDb): KontextCasu            // v T5, jen čtení
    fun vyhodnot(p: PrijetiFs, k: KontextCasu): ZaverCasu   // čistá
    suspend fun poZapisu(p: PrijetiFs, z: ZaverCasu)    // po commitu T5, v téže korutině (bez launch), NonCancellable, nikdy nehází
}
internal class KontextCasu(val potvrzeni: Potvrzeni?, val uzVyhodnoceno: Boolean)   // PR 8 rozšíří (poslední ODCHYLKA_CASU zdroj=FS)
internal class ZaverCasu(val udalosti: List<UdalostCasu>, val ulozitCasFs: Boolean,
                         val odchylkaPokusuS: Long?)    // → odchylka_casu_s v T5; PR 6 null; PR 8 rozšíří (interní `mereni`)
internal class UdalostCasu(val typ: TypUdalosti, val detail: String)   // ODCHYLKA_CASU; detail jen čísla a enumy
/** Implementuje StavRadyTrezor (sestaví PokladnaCore; core.cas typ StavRadyTrezor nezná – Z14c). */
fun interface ZapisCasuFs { fun poPrijeti(datPrijS: Long) }
```

- Do odchylky se počítá `tedOdeslaniS`, ne `datOdeslS` (zpráva může čekat).
- `core.cas` neimportuje `core.fronta` ani `eet.transport` (CI přidá PR 8).
- **Smlouva `Hodiny.monotonicMs`** zahrnuje hluboký spánek (kap. 2.2) a platí i pro backoff a limit dávky.

### 13.3 Tok v T5 (kap. 6.4)

- **Pořadí:** `kontext` → `vyhodnot` → `ukoncit` (+ `odchylka_casu_s` = `z.odchylkaPokusuS`, `podpis_overen`) + `vlozitVarovani` + `potvrdit` + `zrusitBackoffKodu8` + `z.udalosti`. Ukončený pokus je neměnný, proto vše v T5.
- Při T5r se `kontext` i `vyhodnot` opakují v každé transakci.
- **Výjimka z `kontext`/`vyhodnot` se uvnitř T5 nechytá.** Následuje rollback a opakování s `bezCasu = true`:
  - žádné události, `poZapisu` se nevolá, `casFs` se nezapíše;
  - log s tagem a třídou výjimky;
  - do T5r se nezapočítá.
- `poZapisu` je `suspend` a fronta ho volá **v téže korutině hned po commitu T5** (`NonCancellable`, bez `launch`), aby T5 dalšího pokusu nepředběhla `poZapisu` předchozího (kontext by počítal hysterezi a audit pásma proti starému stavu; dohodnuto s PR 8 po jeho 2. kole review). Je rychlý: paměť + `ZapisCasuFs.poPrijeti` (jen `max` pod `Mutex`, zápis do trezoru asynchronně). Fronta ho přesto obalí obranným `catch`.

### 13.4 Implementace PR 6 (`cas/HlidaniCasuZaklad.kt`; PR 8 ji rozšíří)

- **`odchylkaPokusuS`:** v PR 6 vždy `null`.
- **(a) Čas FS** (`25` kap. 4.4, 17):
  - `ulozitCasFs = PRODUKCE ∧ fsNemohlVidet ∧ podpisOveren == true ∧ |datPrijS − tedOdpovediS| ≤ 300`;
  - **mez 300 s** je sjednocená s pravidlem 4 `KontrolaHodin` (`PRED_CASEM_FS`, 300 s, bz 3). Daň: při hodinách pozadu o 300–600 s se `casFs` nezapíše; P1 drží pravidlo 6 a pásmo VAROVÁNÍ v PR 8;
  - **důsledek:** v PR 6 se `casFs` v PRODUKCI fakticky nezapíše (`podpisOveren` je `null` a B-2 je zavřená). Mechanismus je hotový a otestovaný s `podpisOveren = true`;
  - `poZapisu` → `ZapisCasuFs.poPrijeti(datPrijS)`. `StavRadyTrezor` sám ověří PRODUKCI, `|cas − ted| ≤ 300 s` + rezervu, rok 2026–2099, paměť `max` pod `Mutex` a `pouzij()` s `max`. Asynchronní `ulozCasFs`, chyba → `TREZOR_NEDOSTUPNY(op=ZAPIS_CASU;kod)` 1×/24 h; `dokonci()` počká;
  - PR 8 podmínku nahradí `|odchylka| + nejistota ≤ 300 s` z měření.
- **Label `datPrijOvereny` (z 5a) se v PR 6 zužuje** na `|dat_prij − dat_odesl| ≤ 300` a v PRODUKCI jen `podpis_overen = 1` (kap. 3.4). PR 8 ho nahradí měřením.
- **(b) `zdroj=POTVRZENI`** (`25` kap. 4.5 bod 6):
  - `kontext`: `pot` = poslední `NEVEROHODNY_CAS` s prefixem `AuditProdeje.PREFIX_POTVRZENO` (konstanta, ne literál – Z17, op 16);
  - **[DOH-8] allowlist:** platí jen tehdy, když `duvod ∈ {PRED_POSLEDNIM_ZAZNAMEM, ROK_PRED_POTVRZENYM, OVERIT_DATUM}` (`DuvodNeverohodnehoCasu`, `ProdejVysledek.kt:136-139`) a záznam nemá `;zdroj=FS`. Jiné potvrzení (PR 8: `duvod=ODCHYLKA_OD_FS`, automatická `…;zdroj=FS`) se nebere, jinak by po něm kontrola pokaždé zapsala `ODCHYLKA_CASU` a trvalé upozornění. Nejnovější potvrzení mimo allowlist předchozí potvrzení z allowlistu nezneplatní. Nový label `posledniPotvrzeniCasu(:p1, :p2, :p3)` vrátí poslední `NEVEROHODNY_CAS` s prefixem `PREFIX_POTVRZENO + "duvod=<D>;"` pro jedno z `D` a bez `instr(detail, ';zdroj=FS') > 0`; prefixy skládá Kotlin z konstanty a výčtu;
  - `uzVyhodnoceno = prvniPrijatoPo(pot.cas, krome = pokusId) ∨ existuje ODCHYLKA_CASU(zdroj=POTVRZENI) s id > pot.id`;
  - `vyhodnot`: jen při `fsNemohlVidet`. Při `pot ≠ null ∧ ¬uzVyhodnoceno ∧ |datPrijS − tedOdpovediS| > 600` → `ODCHYLKA_CASU("zdroj=POTVRZENI;odchylka=<s>")`;
  - při `¬fsNemohlVidet` se kontrola nespotřebuje a čeká na další první zaslání;
  - **dopad PR 8:** label → „první `PRIJATO` s vyplněným `odchylka_casu_s`“;
  - **PR 8 implementováno (`29` kap. 19):** `zdroj=POTVRZENI` je v PRODUKCI do fáze 5 neaktivní, protože měření bez ověřeného podpisu se zahodí a `odchylka_casu_s` zůstane `NULL`; aktivní je v playgroundu.
- **Trvalé upozornění** `OdchylkaPoPotvrzeniCasu` [D]: odvozené při `otevri` a po T5, zmizí po `prijatoShodnePo(cas)`.

### 13.5 Odchylka času v UI

`StavFronty` odchylku času nenese. UI ji bere jen z `PokladnaCore.cas` (`StavCasu`, PR 8), viz rozhodnutí autora O-C6 v `29` v3.

---

## 14. Logování, lint, CI

### 14.1 Logování (`Tagy.FRONTA`)

- **Info:**
  - dávka: spouštěč, výsledek, počet, trvání;
  - pokus: `trzba.id`, `porad_cis`, `pokus.id`, `prvni`, stav, `duvod`, kód, `http_status`, `transaction_id`, `trvani_ms`.
- **Warn/Error:** blokace, selhání zápisu (`simpleName`, SQLite kód), hlídání času, `vytvor`, chyba z `odesli`.
- **Nikdy:**
  - `data_xml`, EIČ, částky, POK;
  - texty FS, `e.message`, `throwable =`;
  - objekty `EetResult`/`OdeslaniVysledek`/`Priprava`/`StavEetTrzby.Potvrzena` (`toString` bez POK, bz 11).
- **Test logu:** zachycený výstup nesmí obsahovat POK, EIČ fixture, `<v4:Data` ani „TAJNE“.

### 14.2 Lint

Záměrné obecné `catch` v `core/src/*Main` mají `@Suppress` na parametru a komentář. Do baseline nic. Místa:

- `zpracuj` (6.1);
- selhání T5 (6.4) a zápisů T4/T6/T7;
- `poZapisu`;
- `odesliPrvni` (`bezpecne`);
- `vytvor`;
- `PodpisProcesu` (výjimka z bloku);
- `lokalniTicho`/`prerusitTicho`;
- přepočet `StavFronty`.

`CancellationException` je vždy první větev.

### 14.3 Kontrola SQL a logů (`tools/ci/kontrola-sql.pl`, samotest)

- **Z17:**
  - + `fronta/AuditFronty.kt` (audit fronty včetně `ODCHYLKA_CASU` z T5);
  - literál `zdroj=POTVRZENI` jen `cas/HlidaniCasuZaklad.kt`;
  - prefix potvrzení jen jako konstanta `AuditProdeje.PREFIX_POTVRZENO`.
- **Z18 (nové):**
  - `pokusQueries.(zahajit|ukoncit|naLokalniChybu|prerusit)\b` a `trzbaQueries.(potvrdit|odmitnout|neuspech|znovuZaradit|zrusitBackoffKodu8)\b` jen `fronta/RepozitarFronty.kt`;
  - `OVERENI_PODPISU_ODPOVEDI`, `OSTRY_PROVOZ_CORE` v `core` jen `fronta/PolitikaProstredi.kt`; `vyhodnotPro` jen testy;
  - `odesilace.vytvor` jen `fronta/FrontaEet.kt`;
  - `podpisOveren` jako argument (`podpisOveren =` a poziční argument `Klasifikace.vyhodnot`) jen z výrazu `zdrojOvereni.overeno(` nebo z proměnné, která z něj vznikla v `fronta/FrontaEet.kt`; `ZdrojOvereniPodpisu {`, `ZdrojOvereniPodpisu(` a `: ZdrojOvereniPodpisu` (nová implementace: lambda, `object :`, třída, `fun interface` konstruktor) jen v `fronta/ZdrojOvereniPodpisu.kt` a testech (v2.1, bz 1; v3.1 bz); `PokladnaCore` předává zdroj povinně přes `ZdrojOvereniPodpisu.zdrojOvereniPro(prostredi)` (jediné místo výběru, test 10.3 (b));
  - `PodpisProcesu(` jen `fronta/PodpisProcesu.kt` a testy (v3.1);
  - ve `fronta/` a `cas/` zakázat `.message` a `throwable =` (bz 11).
- **Z14c:** + `ZapisCasuFs`/`poPrijeti` jen `rada/StavRadyTrezor.kt` (implementace) a `PokladnaCore.kt` (předání).

---

## 15. Testy (`commonTest`: JVM, iOS a Android v CI)

**Fake:** `FakeHodiny` (monotónní čas ručně, spánek = posun obou), `FakeTrezor` (+ `casFs`), `FakeOdesilac`, `FakeKlice`, `FakePlanovac`, `Random(seed)`, `realnyCas`, `PodpisProcesu` s `StandardTestDispatcher` a virtuálním zdrojem času (op 15).

| Oblast | Třída | Co |
|---|---|---|
| Klasifikace | `KlasifikaceTest` | každý řádek 4.2; PRODUKCE × PG; UUID null, jiné, jiná velikost písmen; `-FF`; `test` chybí; [F11] TEST_PRIZNAK/`OverenoOk` s cizím UUID; `PODPIS_NEOVEREN`; Fault 402 → 300 |
| T4 | `ZabraniTest` | `UzBezi`, `UzOdeslano`, certifikát změněn, porušení CONSTRAINT → `ZapisSelhal(true)` + `SYSTEMOVA` (op 13) |
| Data | `DataPokusuTest` | Data bajtově shodná; UUID různé; `prvni_zaslani` podle R24 a O9 |
| Automat | `AutomatTest` | T5–T10; N1; K6; N10; O4 B; potvrzená tržba se neodešle; `ZASTARALA` 3× a 6×; chyba z `odesli` (v2.1: < 1 s a zastaralá → `ZASTARALA`; ≥ 1 s a zastaralá → `PRERUSENO` bez `SYSTEMOVA`; čerstvá → `PRERUSENO` + `SYSTEMOVA`; hranice 999/1000 ms virtuálním časem); `nicNeodeslo` podle fáze `ZapisSelhal`; `zpracuj` nikdy nehází (výjimka v T6/T7, `podepisovac`, `check`) (op 4) |
| T5r | `ZapisPokTest` | přechodná 1× a 3×; deterministická → `SYSTEMOVA`; audit bez POK; v2.1: přechodné selhání T4a/T6/T7 → `prerusitTicho`; `osirelyProbiha` (selhal i `prerusitTicho` → další průchod dávky převede na `PRERUSENO`; čerstvě zabraný pokus se nedotkne) |
| Blokace | `BlokaceTest` | každá vzniká, uvolňuje se, přežije restart; N6; N14 (i hodiny zpět, PRIJATO → pokračuje); D-f a `ZASTARALA` uvolní zásah (op 8); `SYSTEMOVA(zdroj)` zruší pozdější `PRIJATO` (op 9); R27; R29; verze; EIČ, certifikát |
| Backoff | `BackoffTest` | kroky, strop, jitter, min. 1 min; `SIT`; tržba 1 min → 1 h; hodiny zpět; `RUCNE` ignoruje backoff tržby |
| Výběr | `VyberTest` | kurzor (dat_trzby, id), tisíce tržeb s backoffem bez růstu parametrů (op 12); u `ZASTARALA` stejná tržba |
| Lhůty | `LhutyTest`, `StavFrontyTest` | hranice ± 1 s; `ODMITNUTA`; budoucí tržby; `tedRef`; časovač pro 24/48 h, `platny_do − 600` a N14 (op 19); `opakovana8` |
| Flow | `StavFrontyFlowTest` | změna → nový stav; zavření → `NEAKTIVNI` bez čtení; `stavTrzby` skončí |
| B-2 | `PolitikaProstrediTest`, `BranaB2CoreTest` (přes `Spoustec.entries`), `ZdrojOvereniTest`, `BranaB2VazbaTest` | kap. 10.3 |
| Prostředí | `ProstrediFrontyTest` | jiné prostředí odesílače nebo tržby, alias s cizím prefixem → `PROSTREDI_NEPOVOLENO`; `JEN_OVERENI`; IAE z `vytvor` |
| Podpis | `PodpisProcesuTest` | **prodej během podpisu dávky → první pokus proběhne** (ke 1); zaseknutý signer → `Limit`, další `Zaseknuty`, po doběhnutí zase OK; pozdní výsledek se zahodí; přes zavri/otevri; v2.1 `zruseniVolajicihoBehemPodpisu` (další podpis až po skončení `d`, po limitu `Zaseknuty`) |
| Souběh | `FrontaSoubehTest` | 50 prodejů + 3 `zpracuj` → každá tržba jeden `PRIJATO`; N4; spouštěč s limitem a bez limitu (op 14); v3.1 podle kap. 6.1: dva souběžně zrušení volající, nový volající během doběhu (jediná korutina), `zavri()` s čekajícím volajícím (`Neaktivni`, ne CE), BG zrušen a UI čeká (bez limitu), UI zrušen a BG čeká (limit BG), zrušení během HTTP nepřeruší pokus; `prvniPokusXUklid`; v3.2: mrtvý `davkovac` → nikdo nevisí, `TimeoutCancellationException` = `Chyba`, jedinečná id, BG + interní → BG `Limit` včas, `zavri()` bez průchodu okamžitě, `zaradit` po zastavení nic. **Závazné (v3.2): celý seznam z kap. 6.1 je podmínkou merge PR 6** |
| Obnova | `FrontaObnovaTest` | **zrušení přesně na návratu z T4 → `PRED_ODESLANIM`** (op 1); zrušení během podpisu a HTTP; „pád“ → T8 |
| Zavření | `FrontaZavreniTest` | `zavri` během HTTP dávky (op 3) i prvního pokusu → výsledek zapsán; **zaseknutý signer → `zavri` skončí do limitu, `PRED_ODESLANIM`, nic se neodešle** (bz 4); prodej po `zastav` → `PRVNI_POKUS_BLOKOVAN(ZAVRENO)` (ke 5) |
| První pokus | `PrvniPokusTest` | nikdy neblokuje; `ZASTARALA` 3× → audit + plán (ke 2); po `PRIJATO` doslání ostatních (op 7, ke 4) |
| Hlídání času | `HlidaniCasuTest` | (a) 300/301 s, jen PRODUKCE, `fsNemohlVidet`, `podpisOveren`; `pouzij` nesníží; **hodiny −590 s → po PRIJATO prodej neblokován** (PG; bz 3); (b) jen první zaslání, 600/601 s, jen jednou, upozornění; allowlist důvodů (potvrzení `ODCHYLKA_OD_FS` a `;zdroj=FS` se nebere); výjimka z `kontext`/`vyhodnot` → bez času; `odchylka_casu_s` null |
| Log | `LogFrontyTest` | kap. 14.1 |
| CI | `kontrola-sql.sh --samotest` | Z14c, Z17, Z18 |

---

## 16. Rozdělení na PR, commity, agenti [F8, F10]

**Pořadí:** (1) schémový PR → (2) malý PR v `eet` → (3) PR 6 `feat/core-fronta` → (4) PR 7 `feat/shared-pozadi`. PR 1 a 2 na sobě nezávisí a smí vznikat souběžně. Merge 1 a 2 je ale podmínkou začátku implementace PR 6. Zmrazení v1 dál podle R12 (první distribuovaný build); tabulky fáze 4 (`predvolba`, `vydana_uctenka`, `uzaverka`) ještě přibudou.

### 16.1 Schémový PR (`feat/core-schema-v1`, název určí řídicí session)

- **Rozsah (jen `core` `.sq`, `1.db`, testy schématu, případně `kontrola-sql-povoleno.txt`):**
  - O11 [F2]: vyměnitelné triggery INSERT i UPDATE pro `udalost.typ`, `pokus_odeslani.spoustec`, `duvod` + konzistence výsledku pokusu, `cislo_dokladu.duvod_propadnuti`; výměna `trzba_storno` a `trzba_data_nemenna` jako povolená cesta; diferenciální test CHECK × triggery;
  - O9 [F1]: `PRED_ODESLANIM`;
  - O10 (`16` v3.9): `duvod_bez_vazby`, `puvodni_porad_cis`, CHECK storna jen záporná částka, vazba v `trzba_storno`;
  - O12: `udalost.typ` `OVERENI_SPOJENI` + strážní trigger detailu;
  - N11: výjimka v `trzba_data_nemenna` jen při auditovaném mazání;
  - pro frontu (kap. 3.2): `CERTIFIKAT` [F3], `PODPIS_NEOVEREN`, stráž certifikátu v `pokus_vznik`, index `trzba_odmitnute`, triggery `trzba_odmitnuti` (`IS NOT 4`) a `trzba_znovu_audit`.
- **Agenti:** `oponent`, `bezpecak` (ukládání dat), `kontrolor-eet` (výčty a konzistence EET). Doporučení bz 5: otisk `sqlite_master` při otevření zvážit.

### 16.2 Malý PR v `eet` (`fix/eet-odesli-iae`) [F10]

- **Rozsah:**
  - `KtorEetOdesilac.odesli`: IAE zevnitř `vymena` → `Nedoruceno(SIT)` (odstranit `catch (e: IllegalArgumentException) { throw e }`, `KtorEetOdesilac.kt:100-101`). IAE se propouští jen z kontrol před I/O (`:82-88`), ISE jen z brány B-2;
  - test `20` 6.2/8 obrátit (IAE z `vymena` → `SIT`, volající scope aktivní) a doplnit test „IAE z kontroly před I/O propadne“;
  - KDoc `EetOdesilac.odesli` („nikdy po odeslání“ nyní platí doslova);
  - **v3.1 (ke v3 4):** kontroly uvnitř `posliSoapNa` (`require(maxBajtu …)`, `Url`, hlavičky) běží až ve výměně. Po F10 by jejich selhání skončilo jako `SIT` (opakování bez `SYSTEMOVA`). Vstupy jsou konstanty, proto test konstant (`MAX_TELO_BAJTU`, URL endpointů obou prostředí jsou platné `Url`, hlavička `SOAPAction`) a KDoc „vstupy `posliSoapNa` jsou jen konstanty“.
- **Výjimka z brány S1–S5** jako u R26 (autor 14. 12. 2026). **Agenti:** plný postup `eet` – `kontrolor-eet`, `bezpecak`, `oponent`.

### 16.3 PR 6 `feat/core-fronta`

**Rozsah:** kap. 2–15 bez DDL (jen labely, `1.db` beze změny).

**Commity:**

1. `feat(core): model fronty a klasifikace výsledku`
2. `feat(core): labely, repozitář a audit fronty` + `ci: kontrola SQL Z17, Z18, Z14c` (op 20)
3. `feat(core): blokace, backoff, lhůty, politika prostředí (B-2), zdroj ověření podpisu`
4. `feat(core): hlídání času po přijetí, čas FS v trezoru` (`core.cas`, `ZapisCasuFs`, zúžení `datPrijOvereny`, KDoc `Hodiny`) – před frontou, aby T5 přeložila (op 20)
5. `feat(core): fronta EET – pokus, podpis, dávka, první pokus, zavírání`
6. `feat(core): StavFronty a stav tržby jako Flow, časovač`

Velikost ≈ 3 000–4 000 řádků s testy.

**Agenti:** `koder` opus, `tester` opus, `kontrolor-eet` a `bezpecak` povinně, `oponent`.

**Závazné pro PR 6 (v3.2):**

- Souběh kap. 6.1 se ověří testy souběhu (seznam v kap. 6.1 včetně v3.2, `FrontaSoubehTest`); bez nich se nemerguje.
- Závěrečné review diffu dělá `oponent` se zaměřením na kap. 6.1 (invarianty 1–6 tam uvedené, závody, zrušení, `zavri()`).
- Pseudokód kap. 6.1 je normativní v invariantech, ne v detailech. Odchylku v detailu koder popíše v PR.

### 16.4 PR 7 (navazuje)

Skutečné `Hodiny` (smlouva kap. 2.2), `PlanovacOdesilani`, trezor, jeden proces, D-f podle popředí. Požadavky z kap. 21 (`12` fáze 3).

---

## 17. Rizika a vstupy pro model hrozeb

### 17.1 Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Chybné odvození blokace | čisté funkce, tabulkové testy, viditelný `StavFronty`, upozornění 24/48 h nezávislé |
| R2 | `zavri` čeká až 35 s (zámek registru) | jen s běžícím HTTP; po limitu T9 |
| R3 | Tržba vzniklá při zavírání nemá první pokus | audit `PRVNI_POKUS_BLOKOVAN(ZAVRENO)` (ke 5); `START` ji pošle |
| R4 | `Hodiny` bez spánku nebo ≠ `epochSecondsNow` | smlouva, PR 7 |
| R5 | Trvalá 8 | backoff 1 h, D3, fáze 4 |
| R6 | Nový kladný kód FS → `ODMITNUTA` (R29) | hromadné zařazení ve fázi 4 |
| R7 | Podvržená záporná odpověď (B-3) | zásah řezem, UX fáze 4 |
| R8 | Podvržený `Prijato` | B-2; v PRODUKCI `PODPIS_NEOVEREN` bez ověření; tripwire |
| R9 | Souběžné první pokusy | podpis serializovaný; v praxi jednotky |
| R10 | D-f aproximuje popředí spouštěčem | N14; PR 7 upřesní |
| R11 | `casFs` se do fáze 5 nezapíše | P1 drží pravidlo 6 (`25` 4.2) |
| R12 | Zaseknutý podpis drží vlákno dispečeru do konce procesu | `zaseknuty`, `PODPIS` + N14; vlákno se uvolní, až volání skončí |

### 17.2 Vstupy pro `bezpecak`

- **Aktiva:** klíč (podepisovač), fronta, Data, oddělení prostředí (B-2 + vazba na ověření podpisu), čas FS.
- **Nedůvěryhodné vstupy:**
  - odpověď FS (`text`, varování, `transaction_id`, `surovyPok`) – v UI jen prostý text, export neutralizuje (bz 7, fáze 4);
  - `dat_prij` → `casFs` (300 s, první zaslání, ověřený podpis).
- **Oprávnění přes audit:** `ZASAH_ODMITNUTA("trzba=<id>")`, `ZASAH_BLOKACE`; značka `zdroj=POTVRZENI`.
- **Hranice:** `UlozisteKlicu` (PR 4/7, požadavky 2.2), `ParametryEet` (`27`), konstanty B-2, jeden proces (PR 7, bz 13).

---

## 18. Rozhodnutí autora (F1–F11)

Všechny otázky autor rozhodl **14. 12. 2026 doporučenou variantou**. Ta je zde vždy označená **A** (ve v2 měly F1 a F2 doporučenou variantu pod písmenem C a F6 pod B, písmena jsou přeznačená). Postoje recenzentů: `op` = oponent, `bz` = bezpecak, `ke` = kontrolor-eet.

| # | Otázka | Rozhodnuto: A (autor 14. 12. 2026) | Zamítnuto | Recenzenti | Dopad |
|---|---|---|---|---|---|
| **F1** (O9) | Jak zaznamenat pokus přerušený před odesláním? | `LOKALNI_CHYBA` s `duvod` `PRED_ODESLANIM` | B: sloupec `odeslani_zahajeno` + zápis před `odesli`; C: `PRERUSENO` s důvodem | op, ke souhlas | jedna hodnota výčtu; pád mezi T4 a `odesli` se dál počítá jako odeslání; `26` D7 přepsat |
| **F2** (O11) | Výčty a konzistence v evidenci před zmrazením v1? | hybrid: vyměnitelné triggery (INSERT i UPDATE) jen pro často měněné výčty a konzistenci pokusu + výměna `trzba_storno` (O10) a `trzba_data_nemenna` (N11); diferenciální test CHECK × trigger | B: vše do triggerů; C: CHECK + přestavba | op, bz (s podmínkami bz 5) | +≈ 8 triggerů, −9 CHECK |
| **F3** | Spouštěč po aktivaci certifikátu (D2)? | `Spoustec.CERTIFIKAT` | B: `RUCNE`; C: interně, do DB jako `RUCNE` | op | hodnota výčtu |
| **F4** | Kdy hlásit opakovanou 8 (D3)? | ≥ 5 pokusů s kódem 8, první z nich starší než 24 h | B: ≥ 5 po sobě; C: ≥ 10 a > 48 h | op | jen upozornění |
| **F5** | Lhůty, když `dat_trzby > teď` | od `max(teď, ověřený čas FS)`; tržba v budoucnosti do varování 24 h (fail-safe) | B: jen `max(0, ted − dat_trzby)`; C: jen příznak | op | možné falešné varování po změně hodin |
| **F6** | 3. vrstva B-2 v `core` | vlastní konstanta `OSTRY_PROVOZ_CORE` (obě konstanty `true`) + vazba na `podpisOveren` (injektovaný zdroj) + tripwire testy | B: jen konstanta z `eet`; C: jen `PovolenaDb` | op, bz | fáze 5 přepíná dvě konstanty a dodá zdroj `podpisOveren` |
| **F7** | Certifikát a klíč | certifikát z DB, z platformy jen `UlozisteKlicu.podepisovac(prostredi, alias, der)` [ODCHYLKA `16` 3.4] | B: `CertifikatProvider.aktivni()` | op, bz (+ požadavky PR 4/7) | jediný zdroj pravdy (DB); `16` 3.4 se mění |
| **F8** | Schémový PR (O9–O12, N11, kap. 3.2–3.3) | samostatný schémový PR před PR 6; pořadí schéma → malý PR `eet` (F10) → PR 6 → PR 7 (kap. 16) | B: součást PR 6; C: po PR 6 | op, bz | v1 dostane konečné výčty a vazby; zmrazení dál podle R12 |
| **F9** (op 3) | Kde běží dávka? | úloha ve scope core sledovaná `zavri()`. Upřesnění v3.1 (rozhodnutá varianta, ne nová): jediná dlouhodobá korutina dávky; volající čeká na svůj `Deferred`, jeho zrušení odebere jen jeho požadavek a nikdy neruší dávku ani HTTP; dávka skončí mezi tržbami, když nikdo nečeká; pokus a HTTP ruší jen `zavri()` po limitu (kap. 6.1) | B: v korutině volajícího + počítadlo; C: ve scope core nezávisle na volajícím | op | výsledek HTTP se zapíše před zavřením brány; drobná [ODCHYLKA `16` 5.5] (připojený volající čeká místo `UzBezi`) |
| **F10** (ke 3, bz 2, op 18) | IAE zevnitř výměny v `odesli` | malý PR v `eet` před PR 6: IAE z výměny → `Nedoruceno(SIT)`, IAE jen z kontrol před I/O; výjimka z brány S1–S5 jako u R26 (kap. 16.2) | B: totéž v PR 6; C: jen pojistka v `core` | ke, bz, op | obrací `20` B12 a test 6.2/8; pojistka v `core` (kap. 4.3) platí i tak |
| **F11** (ke 9, op 17) | Kritická odpověď s cizím UUID | přednost UUID: uvedené jiné UUID → `UUID_NESOUHLASI` bez blokace; kritická blokace se shodným nebo chybějícím UUID (`Prijato` i Chyba) a nesouladem prostředí (kap. 4.2) | B: prostředí první podle `18` kap. 4 | ke, op | mění pořadí v `18` kap. 4 |

**Bez otázky [D]:**

- `ParametryEet` povinně;
- `StavFronty` Eagerly;
- triggery `trzba_odmitnuti`, `trzba_znovu_audit`;
- stráž certifikátu v `pokus_vznik`;
- `ZASTARALA` 6× → `PODPIS`;
- `PODPIS_NEOVEREN` podle `26` D11;
- POK do logu ne;
- upozornění po potvrzení času;
- v PG se upozornění neplánuje;
- bez limitu souběžných prvních pokusů.

### 18.1 Rozhodnutí autora 15. 12. 2026 (z implementace PR 6)

| # | Rozhodnutí | Kap. |
|---|---|---|
| **Q-a** | Chyba programu z `odesli` u čerstvé zprávy → `LOKALNI_CHYBA`/`SESTAVENI` + `SYSTEMOVA`, další pokus `prvni_zaslani=true`. Jednorázovost (IAE po úspěšných kontrolách prostředí, mezní doby a stáří) → `PRERUSENO` + `SYSTEMOVA(zdroj=ODESLI)` | 4.3, 6.3 |
| **Q-b** | Pokus čekající na zámek zaseknutého podpisu → `LOKALNI_CHYBA`/`PRED_ODESLANIM`, výsledek `PodpisZaseknuty`. `PODPIS` („podpis: zaseknuty“) zapíše jen pokus, který přesáhl limit, nebo jeden pokus, když `PODPIS` neplatí a podpis je dál zaseknutý (i po zásahu); při `pri_blokaci` se nezapisuje | 4.2, 6.3, 9 |
| **Q-c** | Obnovený klíč se stejným `certifikat.id`: vyřešeno řezem z DB (dodatek v3.3) | 0.6 |
| **Q-d** | V PRODUKCI nevyměnitelný trigger `trzba_potvrzeni_podpis` | 9 |
| **Noční** | Rozhodnutí z implementace (kap. 0.5): práh 3 pro opakovaný SIT s IAE/ISE; nový průchod po N10; plán `min(dalsi_pokus_po)`; `Throwable` → `Neaktivni(CHYBA)`; D3 jednou za hodinu; odmítnutá událost času → T5 bez času; `HakyOtevreni`/`NastaveniFronty` `internal` (Z18) | 0.5 |

---

## 19. Sledování požadavků

| Zdroj | Požadavek | Kap. | Test |
|---|---|---|---|
| `12` F3 „Fronta EET“ | první pokus, opakování (nové UUID, `dat_odesl`, `prvni_zaslani=false`, Data beze změny) | 6.3, 6.6, 12 | `DataPokusuTest`, `PrvniPokusTest` |
| | klasifikace, blokace, backoff, lhůty, `StavFronty` | 4, 5, 7, 8 | |
| | `26` D2 spouštěč certifikátu | 7.3 [F3] | `BlokaceTest` |
| | `26` D3 opakovaná 8 | 5.3 [F4] | `StavFrontyTest` |
| | `25` 17 `ulozCasFs` (dnes 300 s), `casFs` v paměti, jen přes `StavRadyTrezor` | 13.4, 14.3 | `HlidaniCasuTest` |
| | `25` 17 `zdroj=POTVRZENI` + trvalé upozornění | 13.4 | `HlidaniCasuTest` |
| | lhůty pro `dat_trzby > teď` | 8.1 [F5] | `LhutyTest` |
| | Flow přes `brana.operace` | 8.2, 11.2 | `StavFrontyFlowTest` |
| | `poVzniku` nikdy neblokuje | 2.3, 6.6 | `PrvniPokusTest` |
| `12` PR 7 | `zpracuj(spoustec, limit)`, `PlanovacOdesilani`, smlouva `Hodiny`, jeden proces | 2.1, 2.2, 6.1, 7 | – |
| `12` brána prvního releasu | žádný release s PR 5 bez PR 6 | 6.6 | `PrvniPokusTest` |
| `12` brána ostrého provozu | B-2 ve 3 vrstvách + vazba na ověření podpisu | 10 [F6] | `BranaB2CoreTest`, `BranaB2VazbaTest` |
| `22` 15 | `zavri()` počká na frontu; fronta stojí při `zdravi ≠ OK` | 11.3, F9 | `FrontaZavreniTest` |
| `22` 15 / `16` 5.9 | upozornění 24 h se nezruší při odložených DB | 7.4 | `StavFrontyTest` |
| `16` 5.4 | T4 při blokaci; T5r; surový POK do `text`; aktivní certifikát | 4.1, 6.4, 4.2, 3.2, 9 | `ZabraniTest`, `ZapisPokTest`, `KlasifikaceTest` |
| `16` 5.5–5.11 | N1, N4, K1–K6, N6, N10, N14, D-f, R5–R7, R20, R24, R27–R29 | 4–8, 11 | kap. 15 |
| `16` 13 O9, O11 (+ O10, O12, N11) | | 3.2, 3.3 [F1, F2, F8] | schémový PR |
| `20` 3.4 | dispečer podpisu, limit 10 s, zaseknutý podpis | 9 | `PodpisProcesuTest` |
| `20` 4.2, 7.4, 8 | `jeCerstva`, IAE, `dat_odesl`, smyčka `ZASTARALA`, chyba programu bez smyčky, „IAE z enginu po odeslání (N4)“ | 4.2, 4.3 [F10] | `AutomatTest` |
| `19` 3.7 | 3. vrstva B-2 | 10 | `BranaB2CoreTest` |
| `27` | prostředí jen z `OvereneProstredi`/`PovolenaDb` | 2.2, 10.2 | `ProstrediFrontyTest` |
| `26` D1, D4, D7, D11 | | 5.4, 6.3, 3.2, 10.3 | |
| `11` lint | `@Suppress` na parametru, nic do baseline | 14.2 | detekt |
| PR 8 (`29` 10.2) | rozhraní kap. 13 | 13 [DOH-8] | `HlidaniCasuTest` |

---

## 20. Vypořádání review

### 20.1 Oponent

| # | Nález | Řešení | Kap. |
|---|---|---|---|
| 1 [KRITICKÉ] | zrušení po commitu T4 nechá `PROBIHA` | T4 a lokální zápisy v `NonCancellable`, `ensureActive()` v `try` → `PRED_ODESLANIM`; test | 4.1, 6.3, 15 |
| 2 [VYSOKÉ] | `podpis.bezi` vyřadí běžný souběžný podpis | `PodpisProcesu`: fronta čekajících, `zaseknuty` až po limitu, pro celý proces; `PodpisZaseknuty` ve `Vysledek`/`poVysledku`/`nicNeodeslo` | 9, 2.3, 6.5 |
| 3 [VYSOKÉ] | `zavri` nesleduje dávku | dávka jako sledovaná úloha ve scope core; **F9** rozhodnuto, opraveno v2.1 (20.5) | 6.1, 11.3, 18 |
| 4 | výjimky utečou ze `zpracuj`; deterministické T6/T7 | `zpracuj` chytá vše kromě zrušení; `ZapisSelhal(det)`; deterministické → `SYSTEMOVA` | 6.1, 4.1, 6.5 |
| 5 | `RUCNE` × backoff tržby | `:ignorujBackoff` | 3.4, 7.3 |
| 6 | N14 po `PRIJATO` stojí | pokračovat a znovu vyhodnotit | 6.2, 5.2 |
| 7 | po `PRIJATO` prvního pokusu bez blokace se fronta nedoslá | `zaradit(PRODEJ)`, existují-li další `CEKA` nebo backoff | 6.6 |
| 8 | `poslednichN` bez řezu; čas N14 | `id > :rez`; `t` = pokus, který blokaci založil | 3.4, 5.1 |
| 9 | `SYSTEMOVA(zdroj=ZAPIS)` neruší `PRIJATO` | `prijatoPoId` | 5.1 |
| 10 | `trzba_odmitnuti` × `FAULT_CLIENT` | `kod_chyby IS NOT 4` + test (schémový PR) | 3.2 |
| 11 | `trzba_znovu_audit` slabý | `max(id)` + `trzba=<id>` / `vse;do=` (schémový PR) | 3.2 |
| 12 | `NOT IN :vynechane` roste | kurzor (dat_trzby, id) | 3.4, 6.2 |
| 13 | CONSTRAINT z T4 jako `UzBezi` | chyba programu → `SYSTEMOVA` | 4.1 |
| 14 | limit sloučeného spouštěče | požadavek nese limit (null má přednost); po zrušení se vrací jen požadavky nezrušených volajících a interní (v2.1, 20.5) | 6.1 |
| 15 | virtuální čas × reálný dispečer | `PodpisProcesu` s injektovaným dispečerem a zdrojem času | 9, 15 |
| 16 | literál `"potvrzeno;` × Z17 | konstanta `AuditProdeje.PREFIX_POTVRZENO`; allowlist důvodů potvrzení [DOH-8] | 13.4, 14.3 |
| 17 | `uklid()` chybí; `KodySqlite`; `OverenoOk` + cizí UUID | `uklidUpozorneni` = 7.4; `KodSqlite`; **F11** rozhodnuto (přednost UUID) | 6.2, 6.4, 18 |
| 18 | IAE z `odesli` | kap. 4.3, **F10** rozhodnuto (PR `eet`) + pojistka v `core` (v2.1) | 4.3, 16.2 |
| 19 | časovač, plán upozornění, `posledniPrijeti` | `platny_do − 600` a N14; plán jen při změně; index | 7.4, 3.4 |
| 20 | pořadí commitů | hlídání času před frontou; CI v commitu 2 | 16 |

### 20.2 Bezpecak

| # | Nález | Řešení | Kap. |
|---|---|---|---|
| 1 [VYSOKÉ] | B-2 nesvázaná s ověřením podpisu | `podpisOveren`, `PODPIS_NEOVEREN` (D11), `podpis_overen`, `datPrijOvereny` a `casFs` jen z ověřených; `BranaB2CoreTest` všechny vstupy s továrnou vracející odesílač; tripwire `BranaB2VazbaTest` | 10.3, 13.4, 3.4 |
| 2 | IAE z výměny | **F10** (PR `eet`) + pojistka v `core` | 4.3, 16.2 |
| 3 | 600 × 300 s | mez 300 s pro `casFs` i `datPrijOvereny`; test −590 s | 13.4, 3.4 |
| 4 | `cancelAndJoin` × blokující podpis | podpisový scope mimo sledované úlohy; test | 9, 11.3 |
| 5 | O11 triggery jen UPDATE | INSERT i UPDATE; diferenciální test; otisk `sqlite_master` jako doporučení schémového PR | 3.3 |
| 6 | požadavky na klíč | `podepisovac(prostredi, …)`, kontrola prefixu, (a)–(c) pro PR 4/7 | 2.2, 9 |
| 7 | texty FS v UI a exportu | požadavek fáze 4 | 17.2, 21 |
| 8 | parametry brány v produkčním volání | `vyhodnot` bez parametrů, `vyhodnotPro` jen testy (Z18) | 10.1, 14.3 |
| 9 | U8 hodiny: N14 a „1×/24 h“ | `ted < t` = uplynulo; zapsat i při `posledni > ted` | 5.1, 6.5 |
| 10 | `trzba_znovu_audit` | viz op 11 | 3.2 |
| 11 | logy | `Potvrzena` bez POK v `toString`; Z18 zákaz `.message`/`throwable =` | 2.1, 14 |
| 12 | `check` prostředí; `internal var` | trvale `PROSTREDI_NEPOVOLENO`; parametry konstruktoru | 6.3, 2.3 |
| 13 | jeden proces | požadavek PR 7 | 17.2, 21 |

### 20.3 Kontrolor-eet

| # | Nález | Řešení | Kap. |
|---|---|---|---|
| 1 [VYSOKÉ] | souběžný podpis vynechá první pokus | viz op 2; test „prodej během podpisu dávky“ | 9, 15 |
| 2 [VYSOKÉ] | `ZASTARALA` u prvního pokusu | až 3×, pak audit a plán | 6.6 |
| 3 | IAE po odeslání → špatně `prvni_zaslani` | **F10** + `PRERUSENO` + `SYSTEMOVA(zdroj=ODESLI)` | 4.3 |
| 4 | po `PRIJATO` prvního pokusu doslat | viz op 7 | 6.6 |
| 5 | tržba během zavírání | `PRVNI_POKUS_BLOKOVAN(duvod=ZAVRENO)` | 6.6, 11.3 |
| 6 | `RUCNE` × backoff tržby | viz op 5 | 3.4 |
| 7 | `check(t.prostredi)` probublá | `Blokovano(PROSTREDI_NEPOVOLENO)` + log | 6.3 |
| 8 | rezerva proti `hodiny.ted()` | `tedRef` | 6.3, 9 |
| 9 | kritická blokace s cizím UUID | **F11** rozhodnuto: přednost UUID | 4.2, 18 |
| 10 | dokumentace `26` D7, `17` kap. 1, `16` 5.2 (60 → 50 s) | kap. 21 | 21 |

### 20.4 PR 8 (2. kolo, `29` kap. 10.2)

| # | Změna | Kap. |
|---|---|---|
| 1 | `fsNemohlVidet` = `prvni_zaslani` | 13.2, 13.4 |
| 2 | `datTrzbyS` | 13.2 |
| 3 | `ZapisCasuFs` implementuje `StavRadyTrezor` (mez podle bodu 5: 300 s) | 13.2, 13.4 |
| 4 | `podpisOveren` (PR 6 `null`); v PRODUKCI podmínka zápisu `casFs`; tripwire | 13.2, 10.3 |
| 5 | mez 300 s, zúžení `datPrijOvereny`; test −590 s | 13.4, 3.4, 15 |
| 6 | `zdroj=POTVRZENI` jen pro potvrzení s `duvod` z allowlistu (`PRED_POSLEDNIM_ZAZNAMEM`, `ROK_PRED_POTVRZENYM`, `OVERIT_DATUM`), bez `;zdroj=FS` | 13.4, 15 |

### 20.5 Cílené ověření v2 (oponent) → v2.1

Oponent ověřil opravy v2: op 1, op 2/ke 1, op 3 a ke 2 jsou VYŘEŠENO. Zbylé body:

| # | Nález | Oprava (v2.1) | Kap. |
|---|---|---|---|
| 1 | op 1 upřesnění: `NonCancellable + dispatcher` vyhodí CE při návratu | `zabrat` i `lokalni` přesně `withContext(NonCancellable)` bez dispečeru; závazné pro kodera a KDoc; test `zruseniNaNavratuZT4` zůstává | 6.3 |
| 2 | bz 1 ČÁSTEČNĚ: literál `null` v 6.3, tripwire obejitelný `{ true }` | injektovaný `ZdrojOvereniPodpisu` (konstruktor `FrontaEet`); 6.3 předává hodnotu ze zdroje; Z18 jiný zdroj nepustí; `ZdrojOvereniTest` (hodnota → `Klasifikace` i `podpis_overen`); tripwire (a) výchozí zdroj fail-closed při zavřené bráně, (b) při `OSTRY_PROVOZ_CORE = true` produkce vyžaduje jiný než výchozí zdroj; `BranaB2CoreTest` přes `Spoustec.entries` | 2.3, 6.3, 10.3, 14.3, 15 |
| 3 | ke 3 / bz 2 / op 18 ČÁSTEČNĚ: `ZASTARALA` i po I/O | `ZASTARALA` jen při `trvani < 1 s` (`MEZ_BEZ_IO_MS`) ∧ `!jeCerstva()`; zastaralá po I/O → `PRERUSENO` bez `SYSTEMOVA`; čerstvá → `PRERUSENO` + `SYSTEMOVA`; zdůvodnění platí s F10 i bez | 4.3, 6.3, 15 |
| 4 [VYSOKÉ] | F9 × op 14: zrušený volající vrací vlastní požadavek, BG zrušení dávku neukončí | vlastní požadavek zrušeného volajícího se nevrací (ani rozpracovaný); vrací se jen požadavky nezrušených volajících a interní; počítadlo `cekajicichVolajicich`, úloha se ruší až bez čekajících; testy osamocený BG, BG + UI, zrušený UI; popis F9 v kap. 18 upraven (**v3.1 nahrazeno modelem jediné korutiny, kap. 20.6**) | 6.1, 18, 15 |
| 5 [STŘEDNÍ] | přechodné selhání T4a/T6/T7 nechá `PROBIHA` do restartu | `prerusitTicho`/`lokalniTicho` v `NonCancellable`; při selhání úklid osiřelých `PROBIHA` na začátku průchodu dávky (registr `bezici` plněný v `zabrat` na dispečeru); test `osirelyProbiha` | 4.1, 6.2, 6.3, 15 |
| 6 [STŘEDNÍ] | `PodpisProcesu`: zrušení volajícího uvolní zámek, i když `d` běží | zámek drží strážce (mimo dispečer podpisu) do konce `d`, nebo po limitu nastaví `zaseknuty`; test `zruseniVolajicihoBehemPodpisu` | 9, 15 |
| 7 | `ZapisSelhal` bez fáze | `ZapisFaze` = `PRED_T4` / `PO_T4_NEODESLANO` / `PO_ODESLANI`; `nicNeodeslo` true jen u prvních dvou | 2.3, 4.1, 6.3, 6.4 |

### 20.6 Cílené ověření v3 (oponent, bezpecak, kontrolor-eet) → v3.1

Ověřeno jako VYŘEŠENO: prerusitTicho a osiřelé, `PodpisProcesu`, bz 1, `ZASTARALA`/IAE, fáze `ZapisSelhal` (op); B-2, F10, `PodpisProcesu`/`zavri` (bz); F11, § 16, 16.2 (ke).

| # | Nález | Oprava (v3.1) | Kap. |
|---|---|---|---|
| op 1 [VYSOKÉ] | `konec` spočítaný jednou, zrušení vlastníka limit nemění | požadavek nese absolutní `konecMs`; `efektivniLimit()` před každou tržbou ze sdíleného stavu (bez limitu má přednost) | 6.1, 6.2 |
| op 2 [VYSOKÉ] | počítadlo ve dvou kritických sekcích; zrušení BG přeruší HTTP interního požadavku | počítadlo zrušeno; zrušení volajícího jen odebere požadavek a dávku ani HTTP neruší | 6.1 |
| op 3 [VYSOKÉ] | `exchange`/`vracetPoZruseni` bez zámku | jediný stav `cekajici` pod jedním `Mutex`; průchod si pod zámkem vezme množinu `id` a pod zámkem je dokončí | 6.1 |
| op 4 [VYSOKÉ], bz 4 [STŘEDNÍ] | dvě/tři úlohy dávky (`isActive`, `poDokonceni`) | jediná dlouhodobá korutina `davkovac`, nic se nezakládá podle `isActive`; test „nový volající během doběhu“ | 6.1 |
| op 5 [VYSOKÉ] | CE z `zavri()` nezrušenému volajícímu | `zastavAPockej` dokončí `Deferred` výsledkem `Neaktivni(ZAVRENO)`; v `catch` rozlišení `currentCoroutineContext().isActive` | 6.1, 11.3 |
| op (pozn.) | atomicita `bezici` | `bezici` jen na zápisovém dispečeru (registrace i odebrání) | 4.1, 6.3 |
| bz 4 [VYSOKÉ] | snímek `bezici` mimo dispečer → závod s prvním pokusem | registrace v témže úseku jako commit T4 (`poCommitu` na dispečeru); `uklidOsirelych { bezici.toSet() }` vyhodnocené uvnitř zápisové operace; test `prvniPokusXUklid` | 4.1, 6.2, 15 |
| bz (N) | Z18 obejitelný `object :`/třídou/`(::f)`; test (b) bez místa | Z18 i `: ZdrojOvereniPodpisu`, `ZdrojOvereniPodpisu(`; `zdrojOvereniPro(prostredi)` povinně v `PokladnaCore`, parametr bez výchozí hodnoty | 2.3, 10.3, 14.3 |
| bz (N), ke (N) | signatura `PodpisProcesu` 2.3 × 9; `unlock` bez `finally`; vlastní instance v produkci | sjednoceno (`casovac: CoroutineDispatcher`); `unlock` ve `finally`; jen `VYCHOZI`, Z18 | 2.3, 9, 14.3 |
| ke 1 (N) | F11: chybějící UUID + nesoulad prostředí; `17` ř. 58, `01` kap. 6 | 4.2 a F11 doplněny; řádek v kap. 21 | 4.2, 18, 21 |
| ke 2 (N) | `PRERUSENO` bez `SYSTEMOVA` nemá `Vysledek`; „platí i bez F10“ | `Vysledek.Prerusen` (v `poVysledku` jako `Nedoruceno`, `nicNeodeslo = false`); tvrzení odstraněno, F10 je podmínkou PR 6 | 2.3, 4.3, 6.3, 6.5 |
| ke 3 (N) | úklid u T4a → `prvni_zaslani=false`; úklid až po backoffu; konec bez čekajících bez plánu | přijatá odchylka v 4.1; úklid před backoffem; `naplanuj` při `NikdoNeceka` | 4.1, 6.1, 6.2 |
| ke 4 (N) | kontroly v `posliSoapNa` po F10 = `SIT` | 16.2: test konstant + KDoc | 16.2 |

### 20.7 Cílené ověření kap. 6.1 v3.1 (oponent) → v3.2

Ověřeno jako VYŘEŠENO: počítadlo, `exchange`, dvě úlohy, snímek `bezici`.

| # | Nález | Oprava (v3.2) | Kap. |
|---|---|---|---|
| N1 [VYSOKÉ] | zánik `davkovac` nikdo nezjistí, čekající visí | `try/finally` smyčky: pod zámkem `ukonceno = true` a dokončení všech `Deferred` výsledkem `Neaktivni(ZAVRENO)`; `zpracuj`/`zaradit` kontrolují `zastaveno`/`ukonceno` pod zámkem při vkládání; CE bez zrušení korutiny (`TimeoutCancellationException`) = `Chyba`; test „mrtvý `davkovac` → `zpracuj` nevisí“ | 6.1 |
| N2 [VYSOKÉ] | `dalsiId()` mimo zámek | `++posledniId` uvnitř `stavZamek.withLock`; test jedinečnosti | 6.1 |
| N3 [VYSOKÉ] | limit volajícího se nedodrží při souběžném požadavku bez limitu | volající čeká `withTimeoutOrNull(konecMs − ted − rezerva)`, po vypršení pod zámkem odebere svůj požadavek a vrátí `Limit`, průchod běží dál; test „BG + interní → BG `Limit` včas“ | 6.1 |
| N4 [VYSOKÉ] | `davkovac` se `sledovane` → `zavri()` čeká 35 s; `prujezdBezi` chybí a není atomické | `davkovac` bez `sledovane`; `zastavAPockej`: `zastaveno` pod zámkem → `probud.close()` → `join` s limitem → po limitu `cancelAndJoin`; kontrola `zastaveno` na začátku průchodu; `zaradit` po zastavení nic; `prujezdBezi` odpadá | 6.1, 11.2, 11.3 |
| (navíc) | invarianty stojí na serializaci zápisů a `poCommitu` | závazné KDoc: `ZapisDb.zapis` serializuje, `poCommitu` bez suspenze hned po commitu | 11.2 |
| (navíc) | kap. 6.1 se měnila čtyřikrát | závazně: testy souběhu jako podmínka merge, závěrečné review `oponent` na 6.1, pseudokód normativní v invariantech | 6.1, 15, 16.3 |

**Mimo návrh PR 6 (stav v3.2):**

- bz 7 je požadavek fáze 4;
- bz 5 (otisk `sqlite_master`) je doporučení pro schémový PR;
- opravy v3.2 neprošly novým ověřením. Jsou pokryté závazným review `oponent` diffu PR 6 (kap. 16.3).

### 20.8 Rozhodnutí z implementace PR 6 (autor 15. 12. 2026)

Q-a, Q-b, Q-d a noční rozhodnutí jsou v kap. 18.1; Q-c vyřešil řez z DB (kap. 0.6). Novým ověřením návrhu neprošla, pokrývá je review diffu PR 6 (kap. 16.3).

---

## 21. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Soubor | Změna |
|---|---|
| `16` 0, 3.3, 3.4 | 0.0f v3.10 (PR 6, `28`); `EetFronta`, typy; **kap. 3.4 podle F7:** `CertifikatProvider`/`StavKlice` nahradit `UlozisteKlicu.podepisovac(prostredi, alias, der)`, certifikát z DB; `ParametryEet`, `ZdrojOvereniPodpisu`; smlouva `Hodiny` (spánek, `epochSecondsNow`); **kap. 3.3 a 5.9: `StavFronty` bez `odchylkaCasuS`** (`29` O-C6, dopad zapisuje PR 8, zde jen odkaz) |
| `16` 4.3, 4.5 | schéma podle schémového PR; labely kap. 3.4; zúžení `datPrijOvereny` (300 s, ověřený podpis) |
| `16` 5.1–5.12 | `PRED_ODESLANIM`, `PODPIS_NEOVEREN`, T4b; klasifikace 4.2 a pořadí [F11]; blokace (řez, verze, zdroje, N14 při hodinách zpět); pseudokód 6.x; `CERTIFIKAT`; D3; lhůty [F5]; podpis 9; dávka jako úloha [F9]; `zavri` před bránou; **5.2 „starší 60 s“ → `jeCerstva` 50 s, pojistka 60 s** (ke 10c) |
| `16` 7 | 3. vrstva B-2 (`PolitikaProstredi`, `OSTRY_PROVOZ_CORE`, vazba na ověření podpisu) |
| `16` 9, 12, 13 | testy kap. 15; O9, O11 uzavřít podle F1, F2 (rozhodnuto 14. 12. 2026); 5.5 drobná odchylka F9 (připojený volající čeká místo `UzBezi`) |
| `18` kap. 4 | **podle F11:** pořadí kontrol UUID (je-li uvedené a jiné) → prostředí → kód; cizí odpověď s `test=true` nebo kódem 0 je `UUID_NESOUHLASI` bez blokace; chybějící UUID (`Prijato` i Chyba) + nesoulad prostředí → kritická; tabulka mapování a poznámka „Pořadí kontrol“ |
| `17` ř. 58, `01` kap. 6 | „`test` neodpovídá prostředí → blokace“ doplnit „jen při shodném nebo chybějícím UUID“ (F11, ke v3 1) |
| `20` 2, 6.2/8, 7.4, 8 | **podle F10 (B12 překonáno):** IAE zevnitř výměny → `Nedoruceno(SIT)`, IAE jen z kontrol před I/O (kap. 2, O-9, 7.2); test 6.2/8 obrácen; úkol „IAE z enginu po odeslání (N4)“ splněn; `dat_odesl` z `realnyCas` v `core` |
| `19` 3.7 | vrstva 3 v `core`; `Prijato` bez ověřeného podpisu v PRODUKCI → neplatná odpověď podle `26` D11 (věta „nepoužije se“ je překonaná) |
| `22` 5.3, 15 | krok 3 → krok 0 před bránou [ODCHYLKA]; řádek PR 6 splněn |
| `25` 4.1, 4.4, 17 | tolerance ověřeného času FS 300 s (`datPrijOvereny`, `casFs`); řádky PR 6 splněné |
| `26` D2, D3, D7, D11 | realizováno PR 6; **D7 přepsat podle F1:** „zbývá O9 … sloupcem `odeslani_zahajeno`“ nahradit „O9 rozhodnuto (F1): zrušení před odesláním = `LOKALNI_CHYBA`/`PRED_ODESLANIM`, další pokus `prvni_zaslani=true`; pád procesu mezi T4 a `odesli` se dál počítá jako odeslání (konzervativně)“ (ke 10a) |
| `17` | kap. 1: ověřený čas FS = `\|dat_prij − dat_odesl\|` ≤ 300 s i `\|dat_prij − teď\|` ≤ 300 s (ke 10b, PR 8); D3, `PRED_ODESLANIM`, B-2 v `core`, zásah řezem; texty FS jen jako prostý text (bz 7) |
| `11` | Z17 (`fronta/AuditFronty.kt` – audit fronty a `ODCHYLKA_CASU` z T5; `zdroj=POTVRZENI` jen `cas/HlidaniCasuZaklad.kt`; `PREFIX_POTVRZENO`); Z18 (zápisové labely, konstanty B-2, `vyhodnotPro`, `vytvor`, zákaz `.message`/`throwable =`); Z14c (`ZapisCasuFs`); smlouva `Hodiny` |
| `12` fáze 3 | **pořadí PR podle F8/F10 (kap. 16):** schémový PR (O9–O12, N11 + potřeby fronty) → malý PR `eet` (IAE z výměny, výjimka z brány jako R26) → PR 6 → PR 7; nové řádky pro schémový PR a PR `eet`, PR 6 odškrtnout po merge; PR 7: `Hodiny`, `PlanovacOdesilani`, D-f podle popředí, **fronta jen v jednom procesu** (bz 13); PR 4: `UlozisteKlicu` + požadavky (a)–(c) (bz 6), `zpracuj(CERTIFIKAT)` |
| `12` fáze 4 | UI: texty FS jen prostý text, vlastní hláška podle kódu; export neutralizuje `= + - @ \t \r` (bz 7); upozornění D3; `OdchylkaPoPotvrzeniCasu` |
| `12` fáze 5 | přepnout obě konstanty B-2 (F6) a dodat jiný než výchozí `ZdrojOvereniPodpisu` (tripwire `BranaB2VazbaTest`) |
| `12` fáze 6 | „Náprava odmítnuté tržby“ a O11: O11 hotové ve schémovém PR (F2) |
| `21` checklist | B-2: obě konstanty `false` v každém releasu před fází 5; texty FS (bz 7) |
| `CLAUDE.md` | řádek B-2: „… (a `OSTRY_PROVOZ_CORE` v `core`)“ – rozhodne řídicí session |
| `00` | řádek `28` |
| `29` (PR 8) | rozhraní kap. 13 (DOHODNUTÉ, 2. kolo). **Dopady PR 8:** label `prvniPrijatoPo` → „první `PRIJATO` s vyplněným `odchylka_casu_s`“; `ulozitCasFs` a `datPrijOvereny` z měření s nejistotou (mez 300 s); `KontextCasu` (`ODCHYLKA_CASU` `zdroj=FS`), `ZaverCasu.mereni`; CI „`core.cas` neimportuje frontu ani transport“; O-C6: odchylka jen v `PokladnaCore.cas` (dopad zapisuje PR 8 do `29`) |

---

## Odkazy

- `CLAUDE.md` (EET – pravidla); `13`; `15`
- `16` v3.8 kap. 3.3–3.5, 4.3, 4.5, 5, 7, 8, 9, 12, 13; `17`; `18` kap. 2, 4; `19` kap. 3.2, 3.7; `20` kap. 2–4, 6.2, 7.4, 8; `22` kap. 5.3, 15; `25` kap. 0.4, 3.2, 3.4, 4, 10, 17; `26` D1–D7, D11; `27` kap. 2.2, 2.4; `29` kap. 10.2
- Kód `main` `880ae68`:
  - `core/…/{PokladnaCore,Otevreni}.kt`, `db/{BranaDb,OtevreniDb,MapovaniVyjimek}.kt`, `platform/{Platforma,BezpecnyTrezor}.kt`, `rada/StavRadyTrezor.kt`, `prodej/{PoVznikuTrzby,ProdejServiceImpl,AuditProdeje}.kt`, `model/Vycty.kt`;
  - `.sq` (`Pokus`, `Trzba`, `Udalost`, `Certifikat`, `Konfigurace`), `commonTest/…/platform/Fake.kt`;
  - `eet/…/odesilani/{EetOdesilac,EetPriprava,KtorEetOdesilac}.kt`, `api/EetResult.kt`, `model/Trzba.kt`, `transport/EetTransport.kt`;
  - `tools/ci/kontrola-sql.pl`
