# 24 – Návrh: detekce klonu a restartu řady (PR 2c `feat/core-klon`)

**Verze 3, 13. 12. 2026 – SCHVÁLENO autorem 13. 12. 2026** (v1 = architekt; v2 = 1. kolo review `oponent`, `bezpecak`, `kontrolor-eet` a rozhodnutí řídicí session, commit `db0ee1d`; v2.1 = 2. kolo review, kap. 0.4 a 15; v3 = schválení). Rozhodnutí autora: **K1–K6 vše varianta A** (kap. 13). K2 A výslovně mění `22` kap. 8.3: první zjištění klonu se zapíše do auditu jako „zjištěno, nevyřešeno“ (`KLON_INSTALACE`, bez změny schématu). K5 A: po > 72 h prodej stojí, odesílání a doslání běží. K6 A: stav řady na Androidu v souboru mimo DB, implementace PR 7.

**Vazby:**

- `22` v2.1 (schváleno 13. 12. 2026): kap. 8 je výchozí bod, `22` Q4–Q7 A jsou závazné.
- `16` v3.6: kap. 3.4, 3.5 krok 7, 6.2, 6.5, 6.6.1, 9, 11, 13 O13.

**Výchozí kód:** `main` `6765a4b` (PR 2b #32, kód `core` = `2183636`). Kde se kód liší od `22`, platí kód (kap. 1.2).

Rozsah: krok 7 otevření DB (`16` kap. 3.5) proti **fake** `ZarizeniTrezor`:

- detekce a `rozhodnutiZarizeni`;
- načtení vyloučených Z pro volbu v PR 5;
- potvrzení „tentýž telefon“ (podle K1);
- audit.

Jen návrh: signatury, pseudokód, tabulky a testy, žádný produkční kód. `docs/16` se tímto PR nemění, navržené změny jsou v kap. 16.

**Značení:** **[R]** rozhodnuto v `16`/`22`/`13`, jen se implementuje · **[D]** drobnost, zvolena doporučená varianta · **[K n]** rozhodne autor (kap. 13; „K“ kvůli kolizi s `22` Q1–Q10) · **[rev X]** nález review (kap. 15: `op` oponent, `bz` bezpecak, `ke` kontrolor-eet) · **[ŘS]** rozhodnutí řídicí session k spornému bodu.

---

## 0. Shrnutí, rozsah a změny

### 0.1 Shrnutí

- **Krok 7 v `otevri` zjistí jen důvod a `situace`.** Potřebuje k tomu značku z kroku 1a, výpis disku (odložené soubory), vlastní DB a trezor (alias, stavy řady). Rozhoduje čistá funkce `DetekceZarizeni.vyhodnot` (kap. 4), tabulkově testovaná.
- **Vyloučená Z načítá zvlášť suspend funkce `nactiVolbuZ(r)`**, kterou volá UI/PR 5 při zobrazení volby (kap. 5). Odložené (poškozené) DB se otevírají jen tam: zpevněné spojení jen pro čtení, limit velikosti, časový rozpočet. `otevri` je nikdy neotevírá (`bz` S3).
- **Potlačení opakovaného dotazu jen s hodnotou vázanou na zařízení** [ŘS 1]. Potlačit jde jen situaci „cizí značka“ (ř. 4, 5), jejíž podklad obsahuje značku z trezoru. `ZNACKA_CHYBI`, `NOVA_DB` z odložených souborů ani `RESTART_RADY` se nepotlačují nikdy. Po vyřešení se zapíše značka (→ ř. 6), a když zápis selže, otázka přijde znovu (fail-closed).
- **„Tentýž telefon“ (Z beze změny)** nejvýš u `ZNACKA_CHYBI` na Androidu, nikdy výchozí ([K1], [ŘS 3]).
- **Import certifikátu nesmí „vyprat“ klon** ([K2], `op` V1). Zjištěný a nevyřešený klon se zapíše do `udalost` a ř. 9 se pak nepoužije.
- **Detekce nikdy nemění data evidence, `pokladna`, `db_info` ani stav řady v trezoru** (`ulozStavRady` 0×). Do `udalost` přibývají jen typy `TREZOR_*`, `ROZHODNUTI_ZARIZENI` a (při [K2 A]) `KLON_INSTALACE` se záznamem zjištění.
- **Restart řady** (jen `podporujeStavRady`) se porovnává podle `(rok, Z)` pro aktuální Z a blokuje jen aktuální a budoucí rok. E8 `PragueTime.rok` vznikne v 2c [D].
- **Playground a `JEN_OVERENI`:** bez rozhodnutí a bez zápisu do DB, jen se doplní značka (kap. 9).

### 0.2 Mimo rozsah

Do PR 5 patří:

- výběr a zápis Z a `id_pokl`;
- dialogy;
- onboardingová otázka na dřívější používání;
- blokace v místě přidělení čísla;
- kontrola hodin D-d.

Do PR 7 patří skutečný trezor. Do fáze 4 patří snímky `pred-migraci-*` jako zdroj Z, historie obnov a doslání z odložené DB (O14). Požadavky jsou v kap. 14.

### 0.3 Změny ve v2 (1. kolo review)

1. Potlačení jen pro podklad se značkou. `ZNACKA_CHYBI`, `NOVA_DB` (ř. 3) a `RESTART_RADY` se nepotlačují nikdy. Ř. 3 platí jen při značce ≠ `instalace` (kap. 4, 7.3; `ke` B1, `bz` V1, `op` V2, S1).
2. Ř. 4 a 5 mají společný podklad `CIZI_ZNACKA` (`ke` S1, `op` S1).
3. „Tentýž telefon“ jen u `ZNACKA_CHYBI` na Androidu ([K1]; `ke` V1, `bz` S1, `op` S8).
4. Záznam „zjištěno, nevyřešeno“ zabrání vyprání klonu importem certifikátu ([K2]; `op` V1, `bz` N7, `ke` N1).
5. Čtení odložených DB přesunuto z `otevri` do `nactiVolbuZ`: zpevněné spojení, limity, rozpočet, iOS bez `-wal` (kap. 5; `bz` S2, S3, N4–N6, `op` V3, N8).
6. Snímky `pred-migraci-*` z 2c vypuštěny (`op` S5, `ke` V2).
7. Pravidla vylučování Z: Z aktuální DB vždy tvrdě, nastavené Z odložené DB podle jejích řad ([K4]; `op` S3, S4).
8. Trvale nedostupný trezor jako otázka [K5] (`bz` S4). Obal výjimky trezoru sjednocen i v kroku 1a [D].
9. Android bez zdroje Z mimo DB jako otázka [K6] (`ke` V3).
10. E8 jako [D] (bývalá Q3), ověření v `verify_prague_time.py` (`op` N9, `ke` N3).
11. Potvrzení vyhodnotí detekci znovu s čerstvými vstupy, nový výsledek `Chyba` (`op` S7).
12. Rate-limit: čas v budoucnosti = mimo okno (`bz` N2, `op` N1).
13. Retence stavů v trezoru odolná proti skoku hodin (`bz` N3, `op` N3, `ke` N2).
14. Invariant se měří jen kolem kroku 7 (`op` N4).
15. Požadavky PR 5/PR 7 doplněny (kap. 14).
16. Otázky přečíslovány na K1–K6 a přepsány pro autora (`op` N7).

### 0.4 Změny ve v2.1 (2. kolo review)

Verdikty: `bezpecak` ano, `kontrolor-eet` ano, `oponent` ne do opravy N-V1 a N-V2 (obě opraveny).

1. **`zkusZapsatZnacku` odmítne zápis, dokud trvá rozhodnutí.** U rozhodnutí platí vždy pořadí: transakce (nové Z ∈ `volnaZ`, audit `situace=…`, u klonu nová `instalace`) → teprve potom značka. Kap. 2.3, 7.1, 14 (`op` N-V1, `ke` V-a).
2. **`nactiVolbuZ` čte pod zámkem záznamu registru** a přeskočí odložený soubor, ke kterému existuje příznak. Kap. 5.1, 8 (`op` N-V2, `bz` S-a).
3. **Retence stavů v trezoru:** žádné mazání podle roku, jen strop 27 podle pořadí zápisu. Osamělý odlehlý rok neblokuje (kap. 2.2, 6.2, 14; `bz` S-b).
4. **`znackaCeka` blokuje jen ř. 7/8 (první konfiguraci) a cesty vyřešení.** U ř. 9 se zápis jen opakuje (kap. 7.1; `op` N-S1).
5. **K5 přeformulováno** (varianta `bezpecaka` jako doporučená), včetně trvalého selhání zápisu značky.
6. **Nová `instalace` při „novém Z“ po klonu je povinná** (PR 5). Podklad `CIZI_ZNACKA` se počítá z nové instalace (kap. 7.3, 14; `ke` S-a).
7. **Z odložené DB bez letošních a loňských řad se vylučuje měkce** (K4 A; `ke` S-b).
8. **Z v PRODUKCI jde změnit jen přes volbu** (`nactiVolbuZ`, audit) (kap. 14; `ke` S-c).
9. **K2 poctivě uvádí změnu pravidla `22` 8.3 a meze iOS vazby** (`op` N-S2, `bz` N-d).
10. **Nízké nálezy** (`op` N-N1–N-N6, `bz` N-a–N-c, `ke` N-a, N-b) zapracovány podle kap. 15.

### 0.5 Implementace: odchylky od návrhu (13. 12. 2026)

Sémantika K1–K6 a `22` se nemění; jde o upřesnění a nutné technické úpravy.

**Rozhraní a typy**

- `existujeAlias(alias, instalace)` (kap. 2.2 to nechávala na K2; při K2 A s instalací). Android `instalace` nepoužije.
- `ZarizeniTrezor.prechodneKody: Set<Int>` (výchozí ∅, dodá PR 7) pro K5 A. Dokud je prázdná, je každý kód „neočekávaný“ (fail-closed). Strop `MAX_STAVU_RADY = 27` v `companion`.
- Obal trezoru je třída `BezpecnyTrezor` (místo `bezpecne {}`), podkladový trezor je soukromý. Chytá **každý `Throwable` kromě zrušení korutiny** (i `Error` z nativní vrstvy; fail-closed: detekce neúplná a hlášená). Zápis značky `false` bez výjimky → `TREZOR_NEDOSTUPNY("op=ZAPIS;kod=0")`, výjimka → `kod=KOD_VYJIMKA_TREZORU`. Výjimka z `podporujeStavRady` → `TREZOR_NEDOSTUPNY("op=STAVY;kod=KOD_VYJIMKA_TREZORU")` a neúplný běh (ne tiché „bez podpory“). `ulozStavRady` obal nemá (core ji nevolá, Z14c).
- Smlouva trezoru navíc (`bz` 6): `ulozZnackuInstalace` s hodnotou, která není UUID → `false`; `existujeAlias` mimo vzor `eet-<prostředí>-<16 hex>` → `Nalezeno(false)` (kontraktní test).
- `StavZnacky.NEZJISTENO` navíc: detekce přeskočena (ř. 2, 11) nebo trvá rozhodnutí. Značka se v tomto stavu **nezapisuje** (ani `zkusZapsatZnacku`, ani registr) – zápis by obešel detekci klonu; sám prodej neblokuje (rozhodnutí ano, K5 po > 72 h).
- `VysledekKroku7` nese navíc `auditZnacky` (audit pro opakovaný zápis: ř. 8 `BEZ_KONFIGURACE`, ř. 9 `ALIAS`, potlačení `PO_ROZHODNUTI`, po potvrzení bez auditu), `dlouhodobe`, `k5BlokujeCteni`, `znackaDlouhodobe`.
- Upozornění K5 A: `TrezorNedostupny(kod, dlouhodobe = false, blokuje = false)` (rozšířeno), `ZnackaNezapsana(blokuje)` je `true` i při trvale nezapsané značce (> 72 h). Obě jsou trvalá.
- Interní typy v balíčku `core.zarizeni`. `ZdrojDetekce` jen čte; audit se zapisuje přímo `udalostQueries` v `zapisovaTransakce` (rate-limit: kontrola i zápis v jedné transakci).
- `RozhodnutiZarizeni.stejne()` (důvod, situace, rozdíly, `trezorNedostupny`) pro stabilní instanci; `rok` a `aktualniZ` se do porovnání nepočítají.
- Formát podkladů: `NOVA_DB|O|<instalace>|<názvy seřazené, oddělené čárkou>`, `RESTART_RADY|<instalace>|<z>|<rok:z:vDb|-:vTrezoru,…>`.

**K5 A**

- Další label `pocetTypuSDetailemOd` (bez změny DDL). „Trvá > 72 h“ = ≥ 4 záznamy **téhož detailu** (`op` + `kod`) za 96 h; budoucí čas se počítá do okna.
- „Jsou-li v DB tržby“ = evidence neprázdná (řada nebo tržba) – fail-closed.
- Blokace prodeje v `overZarizeniProProdej` (rozhodnutí ≠ `null`, `CEKA_BLOKUJE`, K5). Výjimka `ZarizeniNeovereneException`; že se volá uvnitř `zapis {}`, hlídá až PR 5.

**Zpevněné čtení (kap. 5.3)**

- `otevriNeduveryhodnou(n, immutable, rozpocetMs)`: o `immutable=1` rozhoduje společný kód (`CteniZarizeni`), platforma ho jen použije (Android ho ignoruje).
- `SQLITE_OPEN_NOFOLLOW` odmítá symbolický odkaz v **kterékoli** části cesty (macOS `/var` → `/private/var`; na iPhonu je kontejner pod `/var` také). Adresář se proto kanonizuje (JVM `canonicalFile`, iOS `realpath`); koncový odkaz zachytí `lstat` i NOFOLLOW. Android NOFOLLOW nemá (jen `lstat` pod zámkem).
- `velikostRegularniho` vrací `null` (neexistuje) nebo `NENI_REGULARNI = -1` (odkaz, adresář, jiný typ). Kontroluje se `T`, `T-wal`, `T-shm` i `T-journal`.
- Allowlist DDL = otisky syrového `sql` z `OTISKY[user_version]` (`48` kap. 4.1; dřív normalizované DDL vlastní DB). Čte se odložená DB každé verze, která má otisk; jiná `user_version` → `NEZNAME_SCHEMA`. Vadí jen neznámý objekt; chybějící (např. smazaný trigger) ne – čtení nic nespouští.
- `db_info` bez řádku → `JINE_PROSTREDI`.
- Limity paměti (`bz` 2): iOS `sqlite3_limit` a JVM xerial `limit_length`/`limit_sql_length` hned po otevření (`SQLITE_LIMIT_LENGTH` 1 MiB, `SQLITE_LIMIT_SQL_LENGTH` 64 KiB); dotazy čtou jen ohraničené hodnoty (`substr`, `CASE WHEN typeof(…)`), `sql` schématu delší než 8192 znaků → `NEZNAME_SCHEMA`. Android limity nevystavuje (K18r). iOS zpětně čte `DEFENSIVE = 1` a `TRUSTED_SCHEMA = 0` (`sqlite3_db_config(db, op, -1, &v)`, `bz` 3).
- Rok volby Z (`op` 1): `nactiVolbuZ` bere rok podle hodin **teď**; liší-li se od roku detekce (`r.rok`), základ je menší z obou (řady od min − 1, tvrdě od min) a volba je neúplná (`HodinyNeverohodne`). Po `zavri()` nebo poškození vrací `Neaktualni`.
- Časový rozpočet: termín od otevření spojení; JVM `Statement.cancel()` z časovače (`org.sqlite` není v compile classpath), Android `CancellationSignal` + časovač, iOS `sqlite3_progress_handler`. Dotaz po termínu → `CASOVY_LIMIT` bez spuštění; otevření a pragmy přerušit nejde. Celkový rozpočet měří `TimeSource.Monotonic`.
- `CteniZarizeni.precti` není `suspend` (blokující, volá se na `Dispatchers.IO` pod zámkem).
- `ODLOZENA_POKLADNA` je tvrdě i při nevěrohodných řadách odložené DB.
- Chyba výpisu adresáře v `nactiVolbuZ` se propaguje jako výjimka (žádná volba, fail-closed). Při `rok == null` se `DB_RADA` čtou od 2026.

**Potvrzení a registr**

- `potvrdPuvodniTelefon`: trezor (značka, alias **aktivního certifikátu přečteného předem**) se čte před transakcí; změní-li se mezitím aktivní certifikát, výsledek je `Neaktualni`. `require` je uvnitř `try` → `Chyba("IllegalArgumentException")` (jako pseudokód). Zavře-li se DB po commitu auditu, značka se zapíše přímo do trezoru (bez auditu selhání; kap. 8).
- Opakování kroku 7 u instance z registru běží celé na `zapis.dispatcher` **včetně čtení trezoru** (kap. 8 předpokládala čtení předem) – přijato řídicí session jako [D] (vzácná cesta, krátká volání Keychain/KeyStore). Před prvním odemčením (iOS −25308) se neopakuje. Stav se čte až na `zapis.dispatcher`; **samotný zápis čekající značky** (bez rozhodnutí) jen **po vyřešení** (potvrzení, potlačení `CIZI_ZNACKA`) nebo po úplném běhu – po vyřešení v běžícím procesu se celá detekce nepřepočítává (`op` 2, tester 3). Po neúplném běhu se opakuje celý krok 7, i u ř. 7–9 s čekající značkou: jinak by se při trvale selhávajícím zápisu a nedostupných stavech řady kontrola restartu v běžícím procesu nikdy nezopakovala (ověření oprav, `op`).
- Opakovaný zápis značky (`poZapisu`) převezme příznaky čtení trezoru z předchozího běhu (`uplny`, `trezorNedostupny`, `dlouhodobe`, `k5BlokujeCteni`) a přepočítá jen část zápisu (`ke` N1); vyřešené rozhodnutí se nikdy nevrátí (zápis značky jen bez rozhodnutí).
- `potvrdPuvodniTelefon`: po commitu auditu vede jakákoli chyba zápisu značky na `Potvrzeno(false)` (prodej stojí, `op` 3).
- Playground nehlásí `TrezorNedostupny` ani `ZnackaNezapsana` (kap. 9, `op` 8).

**CI a testy**

- Pravidlo kap. 11 „Z13“ má číslo **Z14a–d** (Z13 už používá 2b pro `zeSouboruDb`): Z14a `dotaz(` jen s literálem v `CteniZarizeni.kt`; Z14b zakázaná slova a PRAGMA mimo allowlist v literálech souborů zpevněného čtení (`CteniZarizeni.kt`, `UpravySouboruDb.kt`, `CteciSpojeniIos*.kt`, `CteciSpojeniJdbc.kt`, `CteciSpojeniAndroid.kt`); Z14c `ulozStavRady(` v `core/src` jen deklarace; Z14d `otevriNeduveryhodnou` jen v `CteniZarizeni.kt` a `UlozisteDb.kt`. Samotest rozšířen. Po review (`bz` 1, `op` 6) bez obcházení: Z14a jen celý literál bez `$` (nebo spojení literálů `+`) a hned `,`/`)`, zakázáno `::dotaz`; Z14b navíc `load_extension`, `sqlite_dbpage`, `fts3_tokenizer`, `readfile`, `writefile`; Z14c každá zmínka `ulozStavRady` v `core/src` kromě deklarace (i `::ulozStavRady`); Z14d i konstruktory `CteciSpojeni*Neduveryhodne` jen v `Uloziste*.kt`.
- Rozpočty volby Z (`rozpocetSouboruMs`, `rozpocetCelkemMs`) jsou interní proměnné `PokladnaCore` s výchozími 2 s / 5 s, aby test celkového rozpočtu nečekal sekundy.
- Testy 2b prošly beze změny kromě `VypisyDoplnekTest` (výjimka trezoru v kroku 1a už není `NeocekavanaChyba`; `NeocekavanaChyba` se zprávou s cestou se ověřuje přes továrnu driveru). Režim `FakeTrezor.znackaJakoDb` je připraven, testy 2b ho nepotřebovaly.
- Názvy testů podle kap. 10 jsou sloučené: `KlonOtevreniTest` (+ restart, K5), `PotlaceniTest` (+ import certifikátu, playground), `RozhodnutiZarizeniTest` (zápis značky, potvrzení, souběh, upozornění), `CteniZarizeniTest`, `VolbaZSoubehTest`, `VypisyZarizeniTest`, `DetekceZarizeniTest`, `VyloucenaZTest`, `ZarizeniTrezorKontrakt`, `PragueTimeRokTest`, opt-in `MereniCteniOdlozenychTest`.
- Měření JVM (MacBook, SSD): roční odložená DB (19 MiB) 9 ms, pětiletá (94 MiB) 17 ms (koder); tester: JVM 13,6 / 17,1 ms, Android API 35 (moto g06 power) 60,6 / 118,8 ms (`09` kap. 6a). Android 12 a iPhone neměřeny.

---

## 1. Výchozí stav (2b v `main`)

### 1.1 Co 2c použije

| Hotovo v 2b | Kde | Použití v 2c |
|---|---|---|
| krok 1a čte `znackaInstalace` (`−25308` → `NedostupnaDoOdemceni`) | `OtevreniDb.kroky` | hodnota se předá do kroku 7 (dnes se zahazuje); obal výjimky [D] (kap. 2.2) |
| `poOtevreni` s místem `// 7 klon a restart řady: PR 2c` | `OtevreniDb.kt` | krok 7 mezi auditem `POSKOZENI_NEPOTVRZENO` a krokem 8 |
| `sprava.zalozeno`, `ParametryDb.instalace` | `ZalozeniDb`, `OtevreniDb` | vstupy |
| `odkladani.odlozene()`, `SouborDb.odlozeneZVypisu` (kotvený regex, typované `Odlozeny`) | `Priznak.kt`, `ParametryDb.kt` | vstup `odlozene`, seznam ke čtení |
| platformní `CteciSpojeni.dotaz(sql)` + společné `CteciDb` | `UpravySouboruDb.kt`, `CteciSpojeni*.kt` | nový zpevněný konstruktor pro nedůvěryhodný soubor (kap. 5.3) |
| `ZapisDb.zapisovaTransakce` / `zapis` (paralelismus 1) | `BranaDb.kt` | audit, potvrzení, změny `_rozhodnutiZarizeni` |
| `Trezor.Nalezeno.toString() = "Nalezeno(***)"` | `Platforma.kt` | kontrakt výpisů |
| `TypUdalosti`: `KLON_INSTALACE`, `RESTART_RADY`, `ROZHODNUTI_ZARIZENI`, `TREZOR_NEDOSTUPNY`, `TREZOR_ZNACKA_OBNOVENA` | `Vycty.kt`, `Udalost.sq` | **beze změny schématu**, žádný nový typ (ověřeno i pro [K2 A]) |
| `FakeTrezor`, `Otevirac`, `sCore`, `HakyOtevreni` | `commonTest` | rozšíření (kap. 10) |

### 1.2 Nálezy: kód 2b × `22`/`16`

1. **[`22` 2.1 × kód] `CteciDb`:** v `22` je to rozhraní, v kódu platformní `CteciSpojeni.dotaz(sql)` + společná třída `CteciDb`. 2c přidá jen zpevněnou továrnu spojení (platformní) a společnou logiku čtení Z.
2. **[`22` kap. 9 × kód] Chybějící labely:** labely „2c“ v `.sq` nejsou, `DbInfo.novaInstalace` z `16` 4.5 také ne. 2c je přidá (kap. 2.4) bez změny DDL.
3. **[`22` 2.1 × kód] Upozornění:** `TrezorNedostupny` a `ZnackaNezapsana` v kódu nejsou. Ve v2 jsou obě trvalá (kap. 2.1), `22` uvádí `ZnackaNezapsana` jako jednorázové.
4. **[`16` 10 E8] `PragueTime.rok` neexistuje** → 2c [D] (kap. 6.1).
5. **[`16` 3.4] Nekonzistence uvnitř `16`:** blok kódu uvádí `posledniStavRady`, komentář pod ním `stavyRady`.
6. **[`16` 6.6.1] „Po vyřešení se přepíše značka i stav řady“** odporuje smlouvě `ulozStavRady` (nikdy nesníží).
7. **[`16` 6.6.1 × `22` Q5 A] Starší roky Z:** `16` je nevylučuje, `22` Q5 A je vylučuje „ze všech stavů řady“ → [K4].
8. **[`22` Q6 A × `22` 8.3] Volba „původní telefon“** → [K1].
9. **[`22` 8.3] Potlačení podle `situace`:** s podkladem bez hodnoty vázané na zařízení se kopíruje s DB, takže se klon další kopie potichu potlačí. Proto ve v2 potlačení jen s podkladem se značkou (kap. 7.3).
10. **[`22` 8.1 ř. 3] „Značka libovolná“:** po vyřešení `NOVA_DB` by ř. 3 platil dál až do prvního prodeje. Ve v2 je podmínkou ř. 3 značka ≠ `instalace` (`Nedostupny` = nelze vyloučit → platí).
11. **[`22` 8.3 × v2] „Detekce sama `KLON_INSTALACE` nezapisuje“:** při [K2 A] detekce zapíše `KLON_INSTALACE` se záznamem `zjisteno;…` (jiný prefix než vyřešení).
12. **[`16` 9] Řádek „Klon a restart (PR 2c)“** obsahuje i věci PR 5 a fáze 4.
13. **[testy 2b] `FakeTrezor` má výchozí `Chybi`:** otevření existující nenakonfigurované produkční DB po 2c zapíše `TREZOR_ZNACKA_OBNOVENA`. PG testy se nemění (kap. 9), PRODUKCE dostane režim „značka = instalace“.
14. **[2b kód] Výjimka ze `znackaInstalace` v kroku 1a** vede dnes přes `mapuj` na `NeocekavanaChyba`: otevření selže a zastaví i doslání. Ve v2 se sjednocuje na `Nedostupny(KOD_VYJIMKA_TREZORU)` [D] (kap. 2.2). Jde o malou změnu chování 2b.
15. **[`MapovaniVyjimek.kt` KDoc] iOS: spojení jen pro čtení nad WAL DB bez `-wal`** skončí `CANTOPEN`/`ENOENT`. JVM a Android `-wal` i `-shm` založí → kap. 5.3 (`op` V3).

---

## 2. API

### 2.1 Veřejné (`core`)

```kotlin
class PokladnaCore {
    // … 2b …
    /**
     * Krok 7 (16 kap. 3.5, 6.6.1; 24): null = bez rozhodnutí. V PRODUKCI blokuje prodej (PR 5), frontu
     * (doslání CEKA) nikdy. Mění se jen na zapis.dispatcher; nová instance jen při změně
     * (duvod, situace, rozdily, trezorNedostupny) – stabilní pro === (op N-N1). V PLAYGROUNDU vždy null.
     */
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>

    /**
     * Vyloučená a volná Z pro volbu (PR 5). Čte vlastní DB, trezor a odložené DB (zpevněně, kap. 5.3)
     * na Dispatchers.IO s časovým rozpočtem, **pod zámkem záznamu registru** (op N-V2; nereentrantní –
     * nesmí se volat zevnitř otevri/zavri). Neplatí-li r === rozhodnutiZarizeni.value, vrátí Neaktualni.
     */
    suspend fun nactiVolbuZ(r: RozhodnutiZarizeni): VolbaZVysledek

    /**
     * [K1 A]: „Tentýž telefon, data nebyla přenesena“ – Z beze změny. Jen r.puvodniTelefonPovolen
     * (ZNACKA_CHYBI, Android). Podmínky v KDoc (22 8.3): (a) s DB se jinde neprodává; (b) DB obsahuje všechna
     * čísla tohoto zařízení. Detekce se v transakci zopakuje s čerstvými vstupy (op S7).
     */
    suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni
}

sealed interface PotvrzeniZarizeni {
    data class Potvrzeno(val znackaZapsana: Boolean) : PotvrzeniZarizeni   // false → CEKA_BLOKUJE: prodej stojí, opakovat
    data object Neaktualni : PotvrzeniZarizeni       // r !== value nebo se změnil důvod/situace
    data object Zavreno : PotvrzeniZarizeni          // DbZavrenaException; nic se nezapsalo
    data class Chyba(val typ: String) : PotvrzeniZarizeni   // jiná výjimka; jen simpleName (jako 22 Q10 A)
}

enum class DuvodRozhodnuti { NOVA_DB, JINA_INSTALACE, ZNACKA_CHYBI, RESTART_RADY }

/** Záměrně ne data class: identita (===) je součást kontraktu. */
class RozhodnutiZarizeni internal constructor(
    val duvod: DuvodRozhodnuti,
    val rok: Int?,                        // aktuální rok podle hodin; null = nevěrohodné
    val aktualniZ: Int?,                  // pokladna.cislo_zarizeni; null = nenakonfigurováno
    val rozdily: List<RozdilRady>,        // jen RESTART_RADY
    val trezorNedostupny: Boolean,        // NOVA_DB při Nedostupny (22 op S1)
    val puvodniTelefonPovolen: Boolean,   // [K1 A]: duvod == ZNACKA_CHYBI && !jeIos
    internal val situace: String,         // 16 hex (kap. 7.3); nikdy do výpisu
) {
    override fun toString() = "RozhodnutiZarizeni($duvod, rok=$rok, z=$aktualniZ, rozdily=${rozdily.size}, trezor=${!trezorNedostupny})"
}

sealed interface VolbaZVysledek {
    class Volba(val vyloucena: List<VyloucenaZ>, val neuplnost: List<Neuplnost>) : VolbaZVysledek {
        val uplne: Boolean get() = neuplnost.isEmpty()
        val volnaZ: List<Int>             // 1..9 bez tvrdých a měkkých; prázdné → bez tvrdých ([K4 A])
    }
    data object Neaktualni : VolbaZVysledek
}
enum class ZdrojZ { DB_POKLADNA, DB_RADA, TREZOR, ODLOZENA_POKLADNA, ODLOZENA_RADA }
data class VyloucenaZ(val z: Int, val rok: Int?, val zdroj: ZdrojZ, val tvrda: Boolean)
sealed interface Neuplnost {
    data class OdlozenaNecitelna(val nazev: String, val duvod: DuvodNecitelnosti) : Neuplnost   // název, ne cesta
    data class TrezorNedostupny(val kod: Int) : Neuplnost
    data object HodinyNeverohodne : Neuplnost
    data class Limit(val neprectenych: Int) : Neuplnost
}
enum class DuvodNecitelnosti {
    CHYBI_HLAVNI_SOUBOR, NENI_SOUBOR, PRILIS_VELKY, CASOVY_LIMIT, CHYBA_CTENI,
    NEZNAME_SCHEMA, JINE_PROSTREDI, NEVEROHODNA_DATA,
    ODKLADANI_NEDOKONCENO,    // k souboru existuje příznak (op N-V2)
}
data class RozdilRady(val rok: Int, val z: Int, val vDb: Long?, val vTrezoru: Long)

sealed interface UpozorneniPriOtevreni {
    // … 2b …
    /** TRVALÉ (z posledního běhu kroku 7): trezor nedostupný, detekce neúplná. */
    data class TrezorNedostupny(val kod: Int) : UpozorneniPriOtevreni
    /**
     * TRVALÉ: značka instalace není zapsaná (kap. 7.1). [blokuje] = true u ř. 7/8 (první konfigurace pokladny
     * stojí) a po vyřešení rozhodnutí (prodej stojí); false u ř. 9 (jen opakovat). Opakuje se při každém otevri.
     */
    data class ZnackaNezapsana(val blokuje: Boolean) : UpozorneniPriOtevreni
    // trvale: + TrezorNedostupny, ZnackaNezapsana
}
```

[D] Rozhodnutí má jeden důvod. Při `JINA_INSTALACE` a `ZNACKA_CHYBI` se restart nekontroluje (`22` 8.2), `NOVA_DB` se vyhodnocuje jako první.

### 2.2 Platformní (`core.platform`, aditivně k `Platforma.kt`)

```kotlin
/** (rok, Z, poslední přidělené pořadí) – jen PRODUKCE (op N2: Z 1..9 sjednoceno). */
data class StavRady(val rok: Int, val z: Int, val posledni: Long) {
    init { require(rok in 2026..2099 && z in 1..9 && posledni in 1..9_999_999) }
}

interface ZarizeniTrezor {
    fun znackaInstalace(prostredi: EetEnvironment): Trezor<String>                 // 2b
    fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean      // 2b
    val podporujeStavRady: Boolean
    fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>>
    fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean
    /** Nalezeno(true/false) | Nedostupny(kod); bez načtení klíče. */
    fun existujeAlias(alias: String): Trezor<Boolean>
}
const val KOD_VYJIMKA_TREZORU: Int = Int.MIN_VALUE
```

**Smlouva (pro PR 7; doplňuje `22` 2.2)**

Chování metod:

- **Žádná metoda nehází výjimku.** Pro PR 7 je to podmínka merge (kontraktní test, `op` N10).
- Obranně `core` obalí každé volání trezoru, **i v kroku 1a** (nález 14, [D]): výjimka → `Nedostupny(KOD_VYJIMKA_TREZORU)`, u zápisu `false`. Loguje se jen `simpleName` (`bz` N1).
- `stavyRady`:
  - vrací **všechny uložené položky** (nejvýš 27);
  - neplatná uložená položka → `Nedostupny`, ne výjimka (`bz` S6);
  - bez podpory (`podporujeStavRady = false`) → `Nalezeno(∅)` a `ulozStavRady` vrátí `false` bez účinku.
- `ulozStavRady`:
  - serializovaný read-modify-write (`bz` S6), přidá nebo zvýší `(rok, Z)`, nikdy nesníží;
  - **retence (v2.1, `bz` S-b):** nic se nemaže podle roku. Platí jen strop 27 položek podle **pořadí prvního zápisu**: při překročení odpadne nejdříve založená položka. Posunuté hodiny tak nemohou smazat historii. Kontraktní test: zápis roku 2099, pak 2027 → položky 2027 i dřívější 2026 zůstanou;
  - **[ODCHYLKA podle `25` kap. 2.2, PR 5a, 14. 12. 2026] pořadí vyklízení při stropu 27 je podle roku:** (1) roky < rok zapisované položky − 1, nejstarší první; (2) budoucí roky > rok položky, nejvzdálenější první (osamělý rok 2099 nezůstane navždy); (3) rok − 1. Rok zapisované položky se nevyklízí nikdy; v rámci roku odpadne dříve založená položka. Platí místo předchozího bodu „podle pořadí prvního zápisu“. KDoc `Platforma.kt`, `FakeTrezor` a `ZarizeniTrezorKontrakt` už odpovídají; skutečný trezor (PR 7) to musí dodržet. Smlouva se v 5a rozšířila i o `casFs`/`ulozCasFs` (`25` kap. 2.2);
  - volá ji jen PR 5 a **jen v PRODUKCI** (`StavRady.z ∈ 1..9`, v PG by `require` selhal; `ke` N-b);
  - **krok 7 ji nikdy nevolá** (statická kontrola, kap. 11).
- Spotřebitelé stavů (krok 7, `kontrolaHodin` v PR 5) musí počítat s osamělým odlehlým rokem (kap. 6.2, 14).
- `existujeAlias`: Android `containsAlias`, iOS `SecItemCopyMatching` bez `kSecReturnData` (`bz` S6). Při [K2 A] na iOS `true` jen tehdy, když položka certifikátu nese aktuální `instalace` v `kSecAttrGeneric` (`bz` N7). Rozhraní se kvůli tomu mění na `existujeAlias(alias, instalace)` (rozhodne se s K2).
- `muzeVratitStarsiStav` (`54` kap. 7.3 R-Z1): stálá vlastnost platformy bez I/O; iOS `true` (záloha iPhonu vrací položky Keychainu do téhož telefonu ve starém stavu), Android a výchozí `false`. Při `true` je každá volba Z v PRODUKCI neúplná; výjimka se počítá jako `true` (fail-closed).

Úložiště (`bz` S6):

- **iOS:**
  - `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, `kSecAttrSynchronizable = false`;
  - bez sdílené access group;
  - `kSecAttrService` podle prostředí.
- **Android:**
  - značka = alias bez autentizace uživatele a bez StrongBox;
  - stav řady podle [K6].

**Implementováno v PR 7a (`32` kap. 3, 4; stav 15. 12. 2026):**

- Android: značka = alias v AndroidKeyStore (klíč HMAC-SHA256 `PURPOSE_SIGN`, nepoužívá se; `32` kap. 3.2) (`eet-instalace-{prostredi}-{uuid}`); `ulozZnackuInstalace` založí nový alias a smaže **jen** staré aliasy téhož prostředí, které projdou regexem značky (nikdy `eet-prod-*`/`eet-pg-*`). Stav řady a čas FS = soubor `noBackupFilesDir/trezor/stav-{produkce|playground}.v1` (ASCII, ≤ 16 KiB, ≤ 27 řádků, SHA-256), zámek na kanonickou cestu, `.tmp` + `fsync` + přejmenování.
- Kódy: `KOD_TREZOR_IO` −1001, `KOD_TREZOR_VADNY` −1002, `KOD_KEYSTORE_PRECHODNY` −1003 (`isTransientFailure`, API 33+), `KOD_KEYSTORE` −1004, `KOD_TREZOR_NEPODPOROVAN` −1005; `prechodneKody` Android = `{−1003}`.
- Čtení souboru bez `readNBytes`, `readAttributes(NOFOLLOW_LINKS)`; čas FS jen v rozsahu 1 767 222 000 ≤ c < 4 102 441 200 s (čtení i zápis).
- Nové členy `ZarizeniTrezor`: `odlozVadnyStav` (přejmenuje na `…vadny-<epoch s>`, nikdy nemaže) a `produkcni` (PRODUKCE se neprodukčním trezorem se neotevře). Cesta opravy `PokladnaCore.opravTrezor()` (audit `TREZOR_NEDOSTUPNY("op=OPRAVA;kod=-1002;vysledek=…")`, `OperaceTrezoru.OPRAVA`; po `Ok` se přepočítá krok 7; maxima z běhu, nikdy z DB – `32` kap. 3.4).

### 2.3 Interní

```kotlin
/** Ne data class; toString bez značky a instalace (bz N1). */
internal class VstupyZarizeni(
    val znacka: Trezor<String>, val instalace: String, val zalozeno: Boolean,
    val odlozene: List<String>, val evidencePrazdna: Boolean, val nakonfigurovano: Boolean,
    val alias: Trezor<Boolean>?, val maAktivniCertifikat: Boolean,
    val nevyresenyKlon: Boolean,          // [K2 A]
    val jeIos: Boolean,
)
internal sealed interface ZaverZarizeni {
    data class Rozhodnuti(val duvod: DuvodRozhodnuti, val podklad: Podklad, val zapsatZjisteni: Boolean) : ZaverZarizeni
    data class ZapsatZnacku(val audit: DuvodObnovy?, val kontrolaRady: Boolean) : ZaverZarizeni
    data class Preskoceno(val operace: OperaceTrezoru, val kod: Int) : ZaverZarizeni
    data object Ok : ZaverZarizeni
}
internal sealed interface Podklad { val potlacitelny: Boolean }   // jen CiziZnacka = true (kap. 7.3)
internal enum class DuvodObnovy { BEZ_KONFIGURACE, ALIAS, PO_ROZHODNUTI }
internal enum class OperaceTrezoru { ZNACKA, ALIAS, STAVY }

internal object DetekceZarizeni {
    fun vyhodnot(v: VstupyZarizeni): ZaverZarizeni                                    // kap. 4, čistá
    fun porovnejRadu(stavy: List<StavRady>, radyDb: Map<Pair<Int, Int>, Long>, z: Int, rok: Int): List<RozdilRady>
    fun vyloucena(nalezy: List<NalezZ>, rok: Int?): List<VyloucenaZ>                  // kap. 5.2
}
/** Úzká fasáda místo celého PokladnaDb (bz N6): jen dotazy kap. 2.4 a tři zápisy udalost. */
internal interface ZdrojDetekce {
    fun instalace(): String; fun evidencePrazdna(): Boolean; fun cisloZarizeni(): Int?
    fun aktivniAlias(): String?; fun radyOd(rok: Int): List<Triple<Int, Int, Long>>
    fun nevyresenyKlon(): Boolean; fun potlaceno(situace: String): Boolean
    fun posledniNedostupny(detail: String): Long?
    fun zapisAudit(typ: TypUdalosti, detail: String, ted: Long)     // jen v zapisovaTransakce
}
internal class KrokZarizeni(p: OtevreniParametry, s: SouborDb, u: UlozisteDb, zdroj: ZdrojDetekce, zapis: ZapisDb) {
    fun proved(znacka: Trezor<String>, zalozeno: Boolean): VysledekKroku7            // kap. 3
}
internal class VysledekKroku7(val rozhodnuti: RozhodnutiZarizeni?, val trezorNedostupny: Int?, val znacka: StavZnacky, val uplny: Boolean)
internal enum class StavZnacky { ZAPSANA, CEKA_NEBLOKUJE /* ř. 9 */, CEKA_BLOKUJE /* ř. 7/8, po vyřešení, potlačení */ }
internal object Situace { fun spocti(p: Podklad): String }                            // 16 hex SHA-256 (eet Sha256)
internal class CteniZarizeni(u: UlozisteDb, s: SouborDb) {                             // kap. 5.3
    suspend fun precti(n: NazevSouboru.Odlozeny, prostredi: EetEnvironment, rozpocetMs: Long): CteniZ
}
internal fun PokladnaCore.overZarizeniProProdej()   // PR 5: v zapis {}; PRODUKCE && (rozhodnutí ≠ null || znacka == CEKA_BLOKUJE) → výjimka
/**
 * Opakovaný zápis značky (PR 5 první konfigurace – op S2; potvrzení; „nové Z“; opakované otevri).
 * ODMÍTNE (false bez volání trezoru), dokud rozhodnutiZarizeni ≠ null (op N-V1): zápis značky by u NOVA_DB
 * (ř. 3) nebo CIZI_ZNACKA rozhodnutí zrušil bez volby Z. „Značka napřed“ jen při rozhodnutí == null.
 */
internal suspend fun PokladnaCore.zkusZapsatZnacku(): Boolean
```

Konstruktor `PokladnaCore` (`op` N6) navíc dostane `trezor`, `instalace`, `jeIos`, `s`/`u` (pro `nactiVolbuZ`) a `krok7: VysledekKroku7`.

### 2.4 Labely (`.sq`, bez změny DDL)

```sql
-- CiselnaRada.sq
radyOd:
SELECT rok, zarizeni, posledni FROM ciselna_rada WHERE rok >= :od ORDER BY rok, zarizeni;

evidencePrazdna:
SELECT NOT EXISTS (SELECT 1 FROM ciselna_rada) AND NOT EXISTS (SELECT 1 FROM trzba);

-- Konfigurace.sq
cisloZarizeni:
SELECT cislo_zarizeni FROM pokladna WHERE id = 1;

-- Certifikat.sq
aktivniAlias:
SELECT alias FROM certifikat WHERE aktivni = 1;

-- Udalost.sq – rate-limit TREZOR_NEDOSTUPNY
posledniTypuSDetailem:
SELECT cas FROM udalost WHERE typ = :typ AND detail = :detail ORDER BY id DESC LIMIT 1;

-- Udalost.sq – potlačení (kap. 7.3); prefix = 'situace=<16 hex>;' (25 znaků)
rozhodnutiSituace:
SELECT count(*) FROM udalost
WHERE typ IN ('ROZHODNUTI_ZARIZENI', 'KLON_INSTALACE', 'RESTART_RADY') AND substr(detail, 1, 25) = :prefix;

-- Udalost.sq – [K2 A] zjištěný a nevyřešený klon
nevyresenyKlon:
SELECT EXISTS (
  SELECT 1 FROM udalost z WHERE z.typ = 'KLON_INSTALACE' AND substr(z.detail, 1, 9) = 'zjisteno;'
  AND NOT EXISTS (SELECT 1 FROM udalost v WHERE v.id > z.id
                  AND v.typ IN ('ROZHODNUTI_ZARIZENI', 'KLON_INSTALACE', 'RESTART_RADY')
                  AND substr(v.detail, 1, 8) = 'situace='));
```

Syntaxi literálů u sloupce s adaptérem ověří implementace. Záloha jsou parametry.

---

## 3. Algoritmus kroku 7 (v `otevri`)

### 3.1 Místo v otevření

```kotlin
// OtevreniDb.kroky(): val znacka = bezpecne { p.trezor.znackaInstalace(p.prostredi) }   – obal [D], předá se dál
// poOtevreni(d, sprava, brana, znacka):
//   4 quick_check … audit POSKOZENI_NEPOTVRZENO (2b)
//   haky.predKrokem7?.invoke(d)                                                        // invariant (op N4)
//   7: val k7 = KrokZarizeni(p, s, u, ZdrojDetekceDb(db), zapis).proved(znacka, sprava.zalozeno)
//   haky.poKroku7?.invoke(d)
//   8 obnova po pádu (2b)
//   9 PokladnaCore(…, krok7 = k7)
```

Krok 7 běží pod zámkem záznamu, v režimu otevírání brány (CORRUPT vlastní DB → výjimka → odložení) a před vznikem instance. Zapisuje proto přímo přes `zapisovaTransakce`.

### 3.2 Pseudokód

```kotlin
fun KrokZarizeni.proved(znacka, zalozeno): VysledekKroku7 {
    if (p.prostredi == PLAYGROUND) return playground(znacka)                    // kap. 9
    val inst = zdroj.instalace(); val ted = p.hodiny.ted()
    val rok = PragueTime.rok(ted).takeIf { it in 2026..2099 }
    val odl = odkladani.odlozene()                                              // jen výpis disku, nic se neotevírá
    val ev = zdroj.evidencePrazdna(); val z = zdroj.cisloZarizeni()
    val aktivni = zdroj.aktivniAlias(); val klon = zdroj.nevyresenyKlon()
    val alias = if (znacka is Chybi && !zalozeno && !(z == null && ev) && !klon && aktivni != null)
                    bezpecne { p.trezor.existujeAlias(aktivni /*, inst – K2 A iOS */) } else null
    val v = VstupyZarizeni(znacka, inst, zalozeno, odl, ev, z != null, alias, aktivni != null, klon, u.jeIos)
    return when (val zaver = DetekceZarizeni.vyhodnot(v)) {
        is Rozhodnuti   -> rozhodnuti(zaver, z, rok, ted)                          // kap. 3.3
        is ZapsatZnacku -> zapisZnacku(inst, zaver.audit, ted)                    // kap. 7.1; false → ř. 7/8 CEKA_BLOKUJE, ř. 9 CEKA_NEBLOKUJE
                               .plus(if (zaver.kontrolaRady) kontrolaRady(inst, z, rok, ted) else Bez)
        is Preskoceno   -> { auditNedostupny(zaver.operace, zaver.kod, ted); neuplny(zaver.kod) }
        Ok              -> kontrolaRady(inst, z, rok, ted)                         // kap. 6; může dát RESTART_RADY
    }
}

fun rozhodnuti(zaver, z, rok, ted): VysledekKroku7 {
    val situace = Situace.spocti(zaver.podklad)
    if (zaver.podklad.potlacitelny && zdroj.potlaceno(situace)) {                 // jen CIZI_ZNACKA
        val ok = zapisZnacku(inst, PO_ROZHODNUTI, ted)                           // opakovaný pokus
        return VysledekKroku7(null, …, if (ok) ZAPSANA else CEKA_BLOKUJE, …)    // dál se nevyhodnocuje
    }
    if (zaver.zapsatZjisteni && !klon)                                            // [K2 A], jednou za epizodu
        zapis.zapisovaTransakce { zdroj.zapisAudit(KLON_INSTALACE, "zjisteno;duvod=${zaver.duvod}", ted) }
    if (znacka is Nedostupny) auditNedostupny(ZNACKA, znacka.kod, ted)             // NOVA_DB + Nedostupny
    return VysledekKroku7(RozhodnutiZarizeni(zaver.duvod, rok, z, rozdily = …, znacka is Nedostupny,
                          zaver.duvod == ZNACKA_CHYBI && !u.jeIos, situace), …)
}
```

### 3.3 Pravidla

- **Potlačená situace ukončí vyhodnocení.** Zbývá jen opakovaný zápis značky. Když selže, nastane `CEKA_BLOKUJE` (cesta vyřešení: prodej stojí, kap. 7.1).
- **V `otevri` se neotevírá žádný cizí soubor.** Odložené DB čte jen `nactiVolbuZ` (`bz` S3).
- **Výjimky:**
  - čtení vlastní DB a audit se mapují podle `22` kap. 4 (I/O → `ChybaIo`, CORRUPT → odložení);
  - zápisy auditu se nespolykají (jako 2b);
  - volání trezoru jsou obalená (kap. 2.2).
- **Logy** (`bz` N1): jen důvod, kód a `simpleName` výjimky, nikdy značka, instalace, alias, podklad ani `situace`.

---

## 4. Rozhodovací tabulka (PRODUKCE)

Číslování podle `22` 8.1. **Pořadí:** P → 1 (krok 1a) → **3** → 2 → 4/5 → 6 → 7 → 8 → 9/10/11.

| # | Podmínka | Typicky Android | Typicky iOS | Závěr | Podklad (kap. 7.3) | Zápis |
|---|---|---|---|---|---|---|
| P | prostředí PLAYGROUND (`PLNY` i `JEN_OVERENI`) | debug | debug, vývojářský režim | bez rozhodnutí | – | kap. 9 |
| 1 | značka `Nedostupny(−25308)` | – | před 1. odemčením | krok 1a: `NedostupnaDoOdemceni` | – | – |
| 3 | `odlozene ≠ ∅` ∧ evidence prázdná ∧ značka ≠ `Nalezeno(instalace)` (i `Nedostupny`) | nová DB po odložení | totéž | **`NOVA_DB`** | `NOVA_DB_ODLOZENE` – **nepotlačitelný** | při `Nedostupny` audit ř. 2 |
| 2 | značka `Nedostupny(jiný)` nebo výjimka | chyba KeyStore | chyba Keychain | přeskočit; trvalé `TrezorNedostupny` | – | `TREZOR_NEDOSTUPNY(op=ZNACKA)` 1×/24 h |
| 4 | `Nalezeno ≠ instalace` ∧ evidence prázdná | prakticky ne (alias zmizí s aplikací) | přeinstalace (Keychain přežije) | **`NOVA_DB`** | `CIZI_ZNACKA` – potlačitelný | – |
| 5 | `Nalezeno ≠ instalace` ∧ evidence neprázdná | cizí soubor DB | DB přenesená na zařízení s vlastní instalací | **`JINA_INSTALACE`** | `CIZI_ZNACKA` – potlačitelný | [K2 A] `KLON_INSTALACE(zjisteno)` |
| 6 | `Nalezeno = instalace` | běžný start | běžný start | OK → restart (kap. 6) | – | – |
| 7 | `Chybi` ∧ `zalozeno` | 1. instalace, přeinstalace | 1. instalace | OK | – | značka; `false` → `CEKA_BLOKUJE` (první konfigurace stojí) |
| 8 | `Chybi` ∧ ¬nakonfigurováno ∧ evidence prázdná (`22` Q7 A) | pád mezi založením a zápisem značky | totéž | OK | – | značka → `TREZOR_ZNACKA_OBNOVENA(BEZ_KONFIGURACE)`; `false` → `CEKA_BLOKUJE` |
| 9 | `Chybi` ∧ ¬nevyřešený klon ([K2 A]) ∧ alias aktivního `Nalezeno(true)` | značka ztracena, klíč ne | totéž (při [K2 A] jen s `instalace` v položce) | OK → restart | – | značka → `TREZOR_ZNACKA_OBNOVENA(ALIAS)`; `false` → jen opakovat (`CEKA_NEBLOKUJE`) |
| 10 | `Chybi` ∧ (nevyřešený klon ∨ alias `Nalezeno(false)` ∨ bez aktivního certifikátu) | ztráta KeyStore na **témže** telefonu (falešný klon) | přenos dat na nový telefon | **`ZNACKA_CHYBI`** | `ZNACKA_CHYBI` – **nepotlačitelný** | [K2 A] `KLON_INSTALACE(zjisteno)` |
| 11 | `Chybi` ∧ ¬nevyřešený klon ∧ alias `Nedostupny` | | | přeskočit; trvalé `TrezorNedostupny` | – | `TREZOR_NEDOSTUPNY(op=ALIAS)` 1×/24 h |

Poznámky:

- **Proč ř. 3 jen při značce ≠ `instalace`** (nález 10): po vyřešení PR 5 zapíše značku → ř. 6. Když zápis selže, přijde otázka znovu (fail-closed). Potlačení tu není potřeba. Klon nové DB s auditem vyřešení na jiné zařízení skončí na ř. 3 (jsou-li tam odložené soubory), nebo na ř. 8–10.
- **Restart řady** (ř. 6, 9 → kap. 6): podklad je bez hodnoty vázané na zařízení, proto se nepotlačuje. Po „novém Z“ se staré Z už nesrovnává a rozhodnutí zmizí samo.
- `zalozeno ⇒ evidence prázdná`.
- **Android přeinstalace** skončí na ř. 7 a nic nezjistí. Řeší ji onboarding (PR 5) a [K6].
- **iOS přeinstalace:** po onboardingu `ZALOZIT` vede cizí značka na ř. 4. Rozhodnutí `NOVA_DB` je **krok onboardingu** (volba Z), ne samostatný dialog (kap. 14). Po prvním prodeji by ř. 4 přešel na ř. 5 se **stejným podkladem**, takže zůstane potlačený (`op` S1).
- Prodej blokuje (PR 5) rozhodnutí ≠ `null` a `CEKA_BLOKUJE`. Ř. 2 a 11 ho neblokují (`22` bz N-h), dlouhodobou nedostupnost řeší [K5].

---

## 5. Vyloučená Z (`nactiVolbuZ`)

### 5.1 Průběh

```kotlin
suspend fun nactiVolbuZ(r): VolbaZVysledek = zaznam.zamkni { withContext(Dispatchers.IO) {   // op N-V2
    if (r !== rozhodnutiZarizeni.value) return Neaktualni
    brana.overOk()
    val priznak = runCatching { odkladani.nactiPriznak() }.getOrNull()          // jakýkoli stav
    val rok = r.rok; val nalezy = mutableListOf<NalezZ>(); val neuplnost = mutableListOf<Neuplnost>()
    nalezy += vlastniDb(rok)                                            // DB_POKLADNA, DB_RADA (čtecí dotazy přes bránu)
    when (val t = bezpecne { trezor.stavyRady(prostredi) }) {           // TREZOR
        is Nalezeno -> nalezy += t.hodnota.map { TREZOR(it) }
        is Nedostupny -> neuplnost += Neuplnost.TrezorNedostupny(t.kod)
    }
    val odl = s.odlozeneZVypisu(u.upravy.vypis()).sortedByDescending { it.cas }
    for ((i, n) in odl.withIndex()) {
        if (i >= MAX_ODLOZENYCH) { neuplnost += Limit(odl.size - i); break }
        if (priznak != null && priznak.cilCas == n.cas && priznak.cilN == n.n) {   // nedokončené odložení
            neuplnost += OdlozenaNecitelna(n.nazev, ODKLADANI_NEDOKONCENO); continue
        }
        when (val c = cteni.precti(n, prostredi, ROZPOCET_SOUBORU_MS)) {   // kap. 5.3
            is Precteno -> { nalezy += c.nalezy(n); if (c.neverohodne) neuplnost += OdlozenaNecitelna(n.nazev, NEVEROHODNA_DATA) }
            is Necitelne -> neuplnost += OdlozenaNecitelna(n.nazev, c.duvod)
        }
    }
    if (rok == null) neuplnost += HodinyNeverohodne
    Volba(DetekceZarizeni.vyloucena(nalezy, rok), neuplnost)
} }
```

[D] `MAX_ODLOZENYCH = 8`, `ROZPOCET_SOUBORU_MS = 2 000`, celkový rozpočet 5 s (nevyčerpané soubory → `Limit`). Hodnoty potvrdí měření na zařízení (Android 12, iPhone; opt-in test jako `MereniKontrolyTest`).

**Zámek záznamu** (v2.1, `op` N-V2, `bz` S-a):

- **Co platí:** nepřejmenovávají se jen **hotová** odložení. Nedokončené odložení (příznak `ODKLADANI`, pád mezi přesunem `.db` a `-wal`) dokončí až další otevření, takže by se jinak četlo `T` bez svého `-wal`.
- **Jak se to řeší:**
  - čtení běží pod zámkem záznamu, takže odložení (také pod zámkem) nemůže běžet souběžně;
  - soubor `T`, na který ukazuje existující příznak, se přeskočí jako nečitelný (`ODKLADANI_NEDOKONCENO`).
- **Bez reentrance:** `nactiVolbuZ` se volá jen nad hotovou instancí z UI, nikdy zevnitř `otevri`/`zavri`. Kontrolu dělá `Zaznam.zamkni`.
- **Cena:** `otevri`/`zavri` téhož prostředí počká až 5 s (rozpočet). Přijato: volba Z je vzácná.

**Snímky `pred-migraci-*` se v 2c nečtou** [D] (`op` S5, `ke` V2): k odloženým DB nic nepřidají. Patří do obnovy (fáze 4).

### 5.2 Pravidla vylučování

| Zdroj | Data | Tvrdost |
|---|---|---|
| `DB_POKLADNA` | `pokladna.cislo_zarizeni` aktuální DB, je-li nastaveno | **vždy tvrdě, u všech důvodů včetně `NOVA_DB`** (`op` S3) |
| `DB_RADA` | `ciselna_rada` aktuální DB, `rok ≥ rok − 1` | rok ≥ aktuální tvrdě, předchozí měkce ([K4 A]) |
| `TREZOR` | `stavyRady` | stejně |
| `ODLOZENA_RADA` | `ciselna_rada`, `cislo_dokladu (rok, zarizeni)` a `substr(trzba.porad_cis, 1, 3)` odložené DB (`op` N8, `bz`) | stejně |
| `ODLOZENA_POKLADNA` | nastavené Z odložené DB | **tvrdě, pokud řady odložené DB nejdou přečíst nebo obsahují rok ≥ aktuální − 1**; jinak (jen starší roky, nebo žádné řady) **měkce** ([K4 A], `op` S4, `ke` S-b) |

- `rok == null` → vše tvrdě + `HodinyNeverohodne`.
- Starší roky než předchozí se ignorují (`RR` je jiné).
- Položky trezoru s rokem > aktuální (osamělý odlehlý rok, kap. 6.2) vylučují svá Z tvrdě (fail-closed, Z je 9). Kontrolu hodin neblokují.
- Z z historie obnov a ze zálohy přidá fáze 4 (aditivní `ZdrojZ`).

### 5.3 Čtení nedůvěryhodné DB (`CteniZarizeni.precti`)

Odložená DB je z definice poškozená a může být i podvržená (vnější zásah do adresáře, `22` R7). Před otevřením:

1. `lstat`: jen regulární soubor (symlink, adresář nebo jiný typ → `NENI_SOUBOR`). Nová metoda `UpravySouboruDb.velikostRegularniho(n): Long?`.
2. `.db` chybí (záznam jen s `T-wal`) → `CHYBI_HLAVNI_SOUBOR`.
3. Velikost `.db` + `-wal` > 512 MiB [D] → `PRILIS_VELKY`. Otevření, tedy obnovu WAL indexu, nejde přerušit.

**Zpevněné spojení** (nová platformní továrna `UlozisteDb.otevriNeduveryhodnou(n, rozpocetMs): CteciSpojeni`):

| | Android | iOS | JVM |
|---|---|---|---|
| otevření | `OPEN_READONLY \| NO_LOCALIZED_COLLATORS`, prázdný `DatabaseErrorHandler` (2b) | `sqlite3_open_v2(READONLY \| NOFOLLOW)`; **bez obsahu WAL a bez `T-journal`: URI `file:…?immutable=1` + `SQLITE_OPEN_URI`** | xerial `READONLY`; za stejné podmínky URI `immutable=1` |
| konfigurace spojení (**před prvním dotazem, který čte schéma**; `bz` N-b) | `PRAGMA trusted_schema=OFF`, `cell_size_check=ON`, `mmap_size=0` + zpětné čtení (`trusted_schema = 0`, jinak `CHYBA_CTENI`) | `sqlite3_db_config(DEFENSIVE=1, TRUSTED_SCHEMA=0)` + stejné pragmy | stejné pragmy + zpětné čtení |
| časový rozpočet | `rawQuery(…, CancellationSignal)` + časovač | `sqlite3_progress_handler` s termínem | `Statement.setQueryTimeout` nebo `ProgressHandler` |

**Podmínka `immutable=1`** (`op` N-N6, `bz` N-c): `T-wal` neexistuje **nebo má 0 B** (žádné rámce) **a** `T-journal` neexistuje. `immutable=1` by obsah WAL i horký žurnál potichu ignoroval a četla by se nekonzistentní data. Jinak běžné `READONLY`: s `T-wal` s daty platí 2b, s `T-journal` dá chyba `READONLY_ROLLBACK` → `CHYBA_CTENI`. Kontrola i otevření běží pod zámkem záznamu, takže se soubory mezitím nezmění.

U všech položek s „ověřit“ v implementaci platí: dostupnost v cinteropu SQLiteru (`NOFOLLOW`, `db_config`, `progress_handler`), URI na JVM, rozlišení časovače, **iOS `immutable=1` bez `-wal` na simulátoru i zařízení** (`op` V3). Fallback: když `immutable=1` nefunguje, iOS bez `-wal` → `Necitelne(CHYBA_CTENI)`, tedy neúplnost a [K3]. Android `DEFENSIVE` nemá (framework `sqlite3_db_config` nevystavuje), stačí pragmy se zpětným čtením (device test API 31 i 35: `trusted_schema = 0`).

**Soubory, které vznikají:**

- **Android a JVM:** čtení bez `-wal` založí `T-wal` a `T-shm` (0 B), čtení s `-wal` založí `T-shm` (2b ověřeno). Výpis 2b je přiřadí k témuž záznamu.
- **Invariant testů** (`op` V3): bajty `.db` a existujícího `-wal` se nemění. Vyjímají se jen `-wal`/`-shm` nově založené během čtení (0 B, resp. `-shm`).

**Dotazy** (jen literály, každý s `LIMIT`, hodnoty přes `toIntOrNull`/`toLongOrNull`; `bz` N4, N5):

```kotlin
//  0. PRAGMA user_version                 → bez otisku v OTISKY → NEZNAME_SCHEMA
//  1. SELECT type, name, tbl_name, sql FROM sqlite_master
//       WHERE tbl_name IN ('db_info','pokladna','ciselna_rada','cislo_dokladu','trzba') LIMIT 64
//       → pro jméno tabulky type = 'table'; KAŽDÝ řádek (table, index, trigger s tbl_name čtených tabulek; bz N-b)
//         s otiskem syrového sql ∈ OTISKY[user_version] (48 kap. 4.1); neznámý index/trigger, view, virtuální tabulka, generovaný sloupec → NEZNAME_SCHEMA
//  2. SELECT prostredi FROM db_info WHERE id = 1 LIMIT 2       → ≠ kodDb prostředí → JINE_PROSTREDI
//  3. SELECT cislo_zarizeni FROM pokladna LIMIT 2               → 2 řádky nebo Z ∉ 1..9 → neverohodne
//  4. SELECT DISTINCT rok, zarizeni FROM ciselna_rada LIMIT 200
//  5. SELECT DISTINCT rok, zarizeni FROM cislo_dokladu LIMIT 200
//  6. SELECT DISTINCT substr(porad_cis, 1, 3) FROM trzba LIMIT 200   → RR + Z (rok = 2000 + RR)
//     řádky mimo 2026..2099 × 1..9 → neverohodne; dosažený LIMIT → neverohodne
```

- **Bez `BranaDb`:** CORRUPT z odloženého souboru nesmí přepnout zdraví aktuální DB. Každá výjimka kromě `CancellationException` → `Necitelne(CHYBA_CTENI)` (u přerušení `CASOVY_LIMIT`), zavřít, další soubor.
- `neverohodne` → věrohodná Z se přidají a navíc `OdlozenaNecitelna(NEVEROHODNA_DATA)`.
- **Neúplná volba** se řeší podle [K3]: doporučeno, aby PR 5 nenabídl Z automaticky.

---

## 6. Restart řady (jen `podporujeStavRady`)

### 6.1 Rok (E8) [D]

`PragueTime.rok(epochSeconds): Int` v `eet` je samostatný commit (`op` N9: blokace jen aktuálního roku je rozhodnutá v `22` kap. 15).

- Počítá se **stejnou cestou jako `format`**: `civilFromDays(floorDiv(t + offsetSeconds(t), 86 400))[0]`.
- Testy:
  - `rok(t) == format(t).take(4).toInt()` na vzorku;
  - hranice 31. 12. 22:59:59 a 23:00:00 UTC (CET);
  - letní čas;
  - záporný epoch.
- `tools/eet-verify/verify_prague_time.py` se rozšíří o rok (`ke` N3).
- Spustit `:eet:jvmTest --rerun` včetně `GoldenTest`.

### 6.2 Tabulka

Restart se kontroluje po ř. 6 a 9, jen když `z != null`.

| Stav | Výsledek |
|---|---|
| `podporujeStavRady == false` | nic (`cteniStavu == 0`) |
| `rok == null` | přeskočit; prodej v PR 5 zastaví kontrola hodin D-d |
| `stavyRady` → `Nedostupny(k)` | přeskočit, `TREZOR_NEDOSTUPNY(op=STAVY;kod=k)` 1×/24 h, trvalé `TrezorNedostupny` |
| `s.z == z`, `s.rok ≥ rok`, `(vDb ?: 0) < s.posledni` (`op` N2) | **`RESTART_RADY`**, `rozdily += …` |
| `s.z == z`, `s.rok == rok − 1`, nesoulad | nehlásí se (po ročním mazání ve fázi 4 by šlo o falešný poplach; `22` kap. 15) |
| `vDb ≥ s.posledni` | OK (trezor smí být pozadu) |
| jiné Z | nesrovnává se (staré Z po přeinstalaci), slouží jen k vyloučení |

`s.rok > rok` (hodiny vrácené) [D] (v2.1, `bz` S-b): trezor už podle roku nemaže, takže by **osamělý odlehlý rok** (např. 2099 z jednoho prodeje se špatnými hodinami v nové DB) vedl na trvalý `RESTART_RADY`. Proto:

- porovnává se jako aktuální rok jen tehdy, když je **potvrzený**: má ho i řada v DB, nebo ho mají ≥ 2 položky trezoru s různým Z;
- jinak se ignoruje (Z se jen tvrdě vyloučí, kap. 5.2).

Stejné pravidlo potvrzení platí pro `kontrolaHodin` v PR 5 (kap. 14).

---

## 7. Zápisy, audit a potlačení

### 7.1 Co a v jakém pořadí

| Zápis | Kdy | Pořadí | Selhání |
|---|---|---|---|
| `ulozZnackuInstalace(prostredi, instalace)` | ř. 7, 8, 9; potlačená situace `CIZI_ZNACKA`; po vyřešení (potvrzení, „nové Z“); `zkusZapsatZnacku` | ř. 7–9: první (před auditem). **U rozhodnutí vždy až po transakci vyřešení**; `zkusZapsatZnacku` při `rozhodnutí ≠ null` odmítne (`op` N-V1) | ř. 7/8 → `CEKA_BLOKUJE` (první konfigurace pokladny stojí, jinak by se ř. 7 po onboardingu stal falešným `ZNACKA_CHYBI`, `op` S2); po vyřešení a u potlačení → `CEKA_BLOKUJE` (prodej stojí); ř. 9 → `CEKA_NEBLOKUJE` (jen opakovat, `op` N-S1). Nový pokus při každém `otevri` (i vrácení instance) a v `zkusZapsatZnacku`. Každé selhání → `TREZOR_NEDOSTUPNY(op=ZAPIS;kod=…)` s rate-limitem; trvalé selhání řeší [K5] |
| `TREZOR_ZNACKA_OBNOVENA("duvod=…")` | ř. 8, 9, potlačení | po úspěšném zápisu značky | výjimka → mapování `22` kap. 4; značka je zapsaná správně, audit chybí (přijato) |
| `TREZOR_NEDOSTUPNY("op=<ZNACKA\|ALIAS\|STAVY\|ZAPIS>;kod=…")` | ř. 2, ř. 3 s `Nedostupny`, ř. 11, stavy, selhání zápisu značky | jen když poslední stejný `detail` chybí, nebo jeho `cas ≤ ted − 86 400` **nebo `cas > ted`** (budoucí = mimo okno → zapsat; `bz` N2, `op` N1) | jako výše |
| `KLON_INSTALACE("zjisteno;duvod=<D>")` | [K2 A]: ř. 5, 10, jen bez nevyřešeného záznamu | před nastavením rozhodnutí | jako výše |
| `ROZHODNUTI_ZARIZENI("situace=<16hex>;duvod=ZNACKA_CHYBI;volba=PUVODNI")` | `potvrdPuvodniTelefon` | **před** zápisem značky | `Zavreno`/`Chyba`, trezor se nezapisuje |

**Nikdy:** `pokladna`, `db_info`, `ciselna_rada`, `cislo_dokladu`, `trzba` a ostatní evidence, `nastaveni`, `ulozStavRady`. Žádný nový `TypUdalosti`, žádná změna DDL. Detail nikdy neobsahuje značku, instalaci, alias ani cestu.

**Formát vyřešení** (2c i PR 5): `situace=<16hex>;duvod=<D>;volba=<PUVODNI|NOVE_Z>[;z=<a>-><b>]`. Prefix `situace=` znamená „vyřešeno“ (pro [K2 A]); potlačení ho používá jen u podkladu `CIZI_ZNACKA`.

**Pořadí u rozhodnutí** (`op` N-V1, `ke` V-a): jedna transakce (nové Z ∈ aktuální `volnaZ`, u klonu nová `instalace`, audit `situace=…`) → `_rozhodnutiZarizeni = null`, `CEKA_BLOKUJE` → teprve potom `ulozZnackuInstalace`. Kdyby se značka zapsala dřív a před auditem nastal pád, `NOVA_DB` (ř. 3) by při dalším otevření zmizel bez volby Z. „Značka napřed“ platí jen při `rozhodnutí == null` (ř. 7–9).

**Opakovaný zápis po vyřešení** (`op` N-N2) [D]: opakuje se jen **v běžícím procesu** (`zkusZapsatZnacku`, vrácení instance z registru). Po restartu se u `ZNACKA_CHYBI` a ř. 3 stav vyhodnotí znovu a otázka přijde znovu (fail-closed). Stav „vyřešeno, čeká značka“ by se jinak zkopíroval s DB a klon by si značku zapsal sám. Výjimka je `CIZI_ZNACKA`: podklad nese značku zařízení, takže potlačení se zápisem je bezpečné.

### 7.2 Potvrzení „tentýž telefon“ ([K1 A])

```kotlin
suspend fun potvrdPuvodniTelefon(r): PotvrzeniZarizeni = try {
    require(r.puvodniTelefonPovolen)
    val t = withContext(Dispatchers.IO) { ctiTrezor(prostredi) }          // značka, alias – čerstvě (op N5)
    val v = withContext(zapis.dispatcher) {
        if (r !== _rozhodnutiZarizeni.value) return@withContext Neaktualni
        zapis.zapisovaTransakce {
            val zaver = DetekceZarizeni.vyhodnot(vstupyZDb(this) + t)        // op S7: čerstvé vstupy
            if (zaver !is Rozhodnuti || zaver.duvod != r.duvod || Situace.spocti(zaver.podklad) != r.situace)
                return@zapisovaTransakce Neaktualni
            zapisAudit(ROZHODNUTI_ZARIZENI, "situace=${r.situace};duvod=${r.duvod};volba=PUVODNI", ted)
            Potvrzeno(false)
        }.also { if (it is Potvrzeno) { _rozhodnutiZarizeni.value = null; znacka = CEKA_BLOKUJE } }
    }
    if (v !is Potvrzeno) v
    else Potvrzeno(zkusZapsatZnacku())          // až po transakci (rozhodnutí už null); IO; úspěch → ZAPSANA
} catch (e: CancellationException) { throw e
} catch (e: DbZavrenaException) { Zavreno
} catch (e: Exception) { Chyba(e::class.simpleName ?: "?") }
```

`ZNACKA_CHYBI` se nepotlačuje. Když zápis značky selže, další otevření se zeptá znovu (fail-closed). V aktuálním běhu prodej stojí na `CEKA_BLOKUJE` a zápis se opakuje. `instalace` se u volby PUVODNI nemění.

### 7.3 `situace` a potlačení

`situace` = prvních 16 hex `Sha256("v1|" + podklad)`.

| Podklad | Text | Potlačitelný |
|---|---|---|
| `CIZI_ZNACKA` (ř. 4, 5) | `CIZI_ZNACKA\|<instalace>\|<značka>`; u auditu vyřešení s **novou** `instalace` (PR 5, kap. 14), aby po selhaném zápisu značky odpovídal stavu při dalším otevření | **ano**: značka je vázaná na trezor zařízení, klon na jiném zařízení má jinou nebo žádnou (meze K14r) |
| `NOVA_DB_ODLOZENE` (ř. 3) | `NOVA_DB\|O\|<instalace>\|<názvy odložených>` | ne (ř. 3 se ukončí zápisem značky) |
| `ZNACKA_CHYBI` (ř. 10) | `ZNACKA_CHYBI\|<instalace>` | **nikdy** [ŘS 1]: podklad se kopíruje s DB a klon další kopie by se potichu potlačil (duplicitní `porad_cis`) |
| `RESTART_RADY` | `RESTART_RADY\|<instalace>\|<z>\|<rozdíly>` | ne (po „novém Z“ zmizí samo) |

- **Obecné pravidlo:** potlačit smí jen podklad s hodnotou vázanou na zařízení. `situace` se počítá u všech důvodů (vazba auditu vyřešení na rozhodnutí).
- **Rozhodnutí zmizí:** po vyřešení (2c potvrzení, PR 5 „nové Z“) v běžící instanci, po zápisu značky (→ ř. 6), po potlačení `CIZI_ZNACKA`, nebo když podmínka pomine (restart po novém Z).

---

## 8. Souběh

- **Otevření:** krok 7 běží pod zámkem záznamu před vznikem instance.
- **Instance z registru** [D] (`op` S6): krok 7 se zopakuje jen tehdy, když minulý běh měl `Nedostupny` (trezor, alias, stavy), nebo když značka čeká (jen nový pokus o zápis, a jen při `rozhodnutí == null`). Běží uvnitř drženého zámku. Trezor se čte předem, DB část (vstupy, potlačení, audit, nastavení `_rozhodnutiZarizeni`) běží na `zapis.dispatcher`. **Nová instance `RozhodnutiZarizeni` vznikne jen při změně `(duvod, situace, rozdily, trezorNedostupny)`** (`op` N-N1), jinak zůstane stejná (stabilní pro `===`).
- **`_rozhodnutiZarizeni` a stav značky se mění jen na `zapis.dispatcher`** (paralelismus 1). PR 5 volá `overZarizeniProProdej()` uvnitř `zapis {}`, takže TOCTOU nevzniká.
- **`zavri()` × potvrzení:** nová transakce → `DbZavrenaException` → `Zavreno`. Rozběhnutá transakce doběhne a zápis značky proběhne i po zavření (trezor na DB nezávisí).
- **`nactiVolbuZ` × `otevri`/`zavri()`/odložení:** běží pod zámkem záznamu (v2.1, kap. 5.1), takže se s nimi serializuje. `zavri()` počká nejvýš na rozpočet (5 s).
- Zámek registru není reentrantní: `potvrd…` ho nebere. `nactiVolbuZ` ho bere a nesmí se volat zevnitř `otevri`/`zavri` (kontrola `DrzitelZamku` z 2b).

---

## 9. Playground a `JEN_OVERENI`

[D] Pro obě (Z = 0, R8):

- rozhodnutí je vždy `null`, restart ani `nactiVolbuZ` se neprovádí;
- značka `Chybi` nebo `≠ instalace` → `ulozZnackuInstalace(PLAYGROUND, instalace)`, selhání se ignoruje;
- stav značky v PG nic neblokuje;
- **do DB se nic nezapisuje**, testy 2b nad PG proto zůstanou beze změny.

Debug `PLNY` a release `JEN_OVERENI` se při stejném bundle ID (iOS, `22` kap. 17) hlídají přes `22` Q2 A.

---

## 10. Testy

Společné testy (`commonTest`) běží na JVM, iOS simulátoru a Android zařízení.

**Fake a háky:**

- **`FakeTrezor`:**
  - `stavy`, `aliasy`, `podporujeStavRady`;
  - počítadla `cteniZnacky`, `zapisyZnacky`, `cteniStavu`, `zapisyStavu`, `dotazyAlias`;
  - `zapisUspeje`, výjimka pro každou metodu;
  - režim „značka = instalace DB“ pro testy 2b.
- **`HakyOtevreni.predKrokem7` / `poKroku7`** pro invariant (`op` N4).

**Invariant** (`bz`, měřený jen kolem kroku 7):

- SHA-256 obsahu všech tabulek kromě `udalost` se nemění;
- `udalost` jen přibývá, a to jen typy `TREZOR_*`, `ROZHODNUTI_ZARIZENI`, `KLON_INSTALACE(zjisteno)`;
- `zapisyStavu == 0`;
- u `nactiVolbuZ` se nemění bajty odložených `.db` a existujících `-wal` (kromě nově založených `-wal`/`-shm`, kap. 5.3).

| Třída | Co ověřuje |
|---|---|
| `DetekceZarizeniTest` (čistá) | každý řádek kap. 4 a pořadí; ř. 3 jen při značce ≠ `instalace` (`Nedostupny` → `NOVA_DB`); ř. 8 jen bez konfigurace **a** s prázdnou evidencí; nevyřešený klon vypne ř. 9 ([K2 A]); alias se zjišťuje jen u `Chybi` ∧ ¬`zalozeno` ∧ ¬ř. 8 ∧ ¬klon; `puvodniTelefonPovolen` jen `ZNACKA_CHYBI` ∧ Android |
| `PotlaceniTest` | **klon DB s auditem `PUVODNI` i `NOVE_Z` → `ZNACKA_CHYBI` znovu** (`op` V2, `ke` B1); ř. 4 → vyřešení → prodej → ř. 5 se stejným podkladem potlačen (`op` S1); potlačení `CIZI_ZNACKA` ukončí vyhodnocení a zkusí zapsat značku; ř. 3 po zápisu značky zmizí, po selhání se ptá znovu; jiná značka = jiná situace |
| `ImportCertifikatuTest` ([K2 A], `op` V1) | `ZNACKA_CHYBI` → simulovaný import (alias `Nalezeno(true)`) → znovu `ZNACKA_CHYBI`; po auditu vyřešení ř. 9 znovu platí; záznam zjištění se nezdvojí |
| `ZapisZnackyTest` (v2.1, `op` N-V1, N-S1) | **`NOVA_DB` → `zkusZapsatZnacku` → odmítnuto** (trezor 0×, rozhodnutí trvá); **`NOVA_DB`, zápis značky, pád před auditem** (hák) → při dalším otevření `NOVA_DB` trvá; ř. 7/8 `false` → první konfigurace blokovaná; ř. 9 `false` → prodej povolen, další `otevri` zkusí znovu; po vyřešení `false` → prodej stojí, po restartu `ZNACKA_CHYBI` znovu |
| `RestartRadyTest` | `(rok, Z)`; `(vDb ?: 0)`; předchozí rok se nehlásí; budoucí rok jen potvrzený (≥ 2 položky nebo řada v DB), osamělý 2099 se ignoruje; Android `cteniStavu == 0`; `Nedostupny` → audit + `TrezorNedostupny`; `rok == null` → přeskočit |
| `VyloucenaZTest` (čistá) | `DB_POKLADNA` tvrdě i u `NOVA_DB`; měkký předchozí rok, `volnaZ` při vyčerpání; Z odložené DB bez letošních a loňských řad měkce, s nimi nebo nečitelné tvrdě ([K4 A]); budoucí rok z trezoru tvrdě; `rok == null` → vše tvrdě |
| `VolbaZSoubehTest` (v2.1, `op` N-V2) | `nactiVolbuZ` × souběžné `otevri`/odložení (s `-wal`) → serializováno, odložení doběhne; příznak `ODKLADANI` s cílem T → T přeskočen jako `ODKLADANI_NEDOKONCENO`, ostatní se čtou; volání zevnitř zámku → `IllegalStateException` |
| `CteniZarizeniTest` (3 platformy) | čitelná odložená DB → Z z `pokladna`, `ciselna_rada`, `cislo_dokladu`, `trzba`; **odložená bez `-wal`** (`op` V3): iOS `immutable=1` přečte, jinak `CHYBA_CTENI` + neúplnost; Android/JVM nové `-wal`/`-shm` 0 B, `.db` beze změny; **hranice `immutable=1`** (`op` N-N6, `bz` N-c): `T-wal` 0 B → `immutable`, `T-wal` s rámcem → běžné čtení vidí data z WAL, `T-journal` → bez `immutable` (`CHYBA_CTENI`); zpevňující pragmy před dotazem na schéma, zpětné čtení `trusted_schema = 0` (device API 31, 35); neznámý index nebo trigger na čtené tabulce → `NEZNAME_SCHEMA`; náhodné bajty, zkrácený soubor, jen `T-wal`, symlink, adresář, > 512 MiB (fake velikost), PG `db_info`, view/trigger/virtuální tabulka místo tabulky, cizí DDL, `user_version` 0 a 99, 2 řádky `pokladna`, Z = 0/12, rok 2100, dosažený `LIMIT` → správný `DuvodNecitelnosti`; časový limit (fake progress) → `CASOVY_LIMIT`; **CORRUPT neovlivní `zdravi`**; limit 8 souborů → `Limit` |
| `KlonOtevreniTest` (integrační, PRODUKCE) | každý řádek end-to-end; invariant; **`otevri` neotevře žádný odložený soubor** (obal `cteni` počítá 0×); rate-limit `TREZOR_NEDOSTUPNY` (86 399 s / 86 400 s / čas v budoucnosti → zápis); `TREZOR_ZNACKA_OBNOVENA` jen po úspěchu; `zapisUspeje = false` → `ZnackaNezapsana(blokuje)` podle řádku, `TREZOR_NEDOSTUPNY(op=ZAPIS)`, další `otevri` zkusí znovu; K5 (podle volby): ≥ 4 záznamy během 96 h + neprázdná evidence → upozornění/blokace prodeje, fronta běží; výjimka trezoru v kroku 1a i v kroku 7 → `Nedostupny`, ne `NeocekavanaChyba`; iOS přeinstalace → `NOVA_DB`; Android přeinstalace → ř. 7 |
| `PotvrzeniZarizeniTest` ([K1 A], `op` S7) | jen `ZNACKA_CHYBI` na Androidu (`require`); `r !==` → `Neaktualni`; **změna aliasu nebo značky mezi detekcí a potvrzením → `Neaktualni`**; pořadí audit → `null` → trezor; zápis značky až po commitu auditu; trezor `false` → `Potvrzeno(false)`, `CEKA_BLOKUJE`, další otevření → `ZNACKA_CHYBI` znovu; `instalace` beze změny; `zavri()` → `Zavreno`; jiná výjimka → `Chyba` |
| `RozhodnutiSoubehTest` (`op` S6) | vrácení z registru: úplný běh se nepřepočítá (`cteniZnacky` beze změny), běh s `Nedostupny` ano; beze změny situace **tatáž instance** (`===`), změna jen `trezorNedostupny` → nová instance (`op` N-N1); souběh `potvrd` + `otevri` + `zavri` bez dvojího auditu; `nactiVolbuZ` s neaktuálním `r` → `Neaktualni` |
| `PlaygroundZarizeniTest` | PG `PLNY` a `JEN_OVERENI`: rozhodnutí `null`, značka doplněna, žádný nový řádek `udalost`, `cteniStavu == 0` |
| `ZarizeniTrezorKontrakt` (abstraktní) + `FakeTrezorKontraktTest` | nahrazení značky; oddělená prostředí; `ulozStavRady` přidá, zvýší, nesníží; **žádné mazání podle roku: zápis 2099, pak 2027 → 2027 i 2026 zůstanou**; strop 27 podle pořadí prvního zápisu; `stavyRady` vrací vše; Android `Nalezeno(∅)`/`false`; `existujeAlias` neznámého → `Nalezeno(false)`; **žádná metoda nehází** (podmínka merge PR 7) |
| `VypisyTest` + log (`bz` N1) | `RozhodnutiZarizeni`, `VolbaZVysledek`, `VyloucenaZ`, `Neuplnost`, `StavRady`, `VstupyZarizeni`, `PotvrzeniZarizeni`, nová upozornění, **zachycený výstup loggeru** při každém řádku: bez instalace, značky, aliasu, podkladu, situace a cest |
| `PragueTimeRokTest` (`eet`) | kap. 6.1 |
| `MereniCteniOdlozenychTest` (opt-in) | doba otevření a čtení roční a pětileté odložené DB (Android 12, iPhone) → `09` |

Na zařízení: `:core:connectedAndroidDeviceTest` (API 31 a 35) a iOS simulátor. Před merge ještě iPhone kvůli `immutable=1` a `DEFENSIVE` (kap. 5.3).

---

## 11. Commity a rozsah

| # | Commit | Obsah |
|---|---|---|
| 1 | `feat(eet): PragueTime.rok (E8)` | funkce, test, `verify_prague_time.py` |
| 2 | `feat(core): ZarizeniTrezor – stav řady a aliasy` | `StavRady`, rozhraní, obal výjimek (i krok 1a), `FakeTrezor`, `ZarizeniTrezorKontrakt`, úprava testů 2b |
| 3 | `feat(core): detekce klonu a restartu řady (krok 7)` | `DetekceZarizeni`, `KrokZarizeni`, `ZdrojDetekce`, `Situace`, labely kap. 2.4, audit, rate-limit, PG, háky |
| 4 | `feat(core): zpevněné čtení odložených DB a volba Z` | `otevriNeduveryhodnou` ×3, `CteniZarizeni`, `nactiVolbuZ`, `velikostRegularniho` |
| 5 | `feat(core): rozhodnutí zařízení v API` | `rozhodnutiZarizeni`, `potvrdPuvodniTelefon` (dle [K1]), `StavZnacky`, `zkusZapsatZnacku` (odmítnutí při rozhodnutí), K5, upozornění, opakování z registru, `overZarizeniProProdej` |
| 6 | `chore(ci): kontrola čtení nedůvěryhodné DB` | `tools/ci/kontrola-sql.sh`, nové pravidlo Z13 (viz níže; implementováno jako **Z14a–d**, kap. 0.5) |

**Pravidlo Z13** (`bz` N6; implementováno jako **Z14a–d**, kap. 0.5):

- `dotaz(` jen s řetězcovými literály;
- v těch literálech zakázáno `VACUUM`, `ATTACH`, `INSERT`, `UPDATE`, `DELETE`, `REPLACE`, `CREATE`, `DROP`, `ALTER` a `PRAGMA` mimo allowlist (`user_version`, `integrity_check`, `trusted_schema=OFF`, `cell_size_check=ON`, `mmap_size=0`);
- `ulozStavRady(` se v produkčním `core` nevolá;
- `otevriNeduveryhodnou` jen z `CteniZarizeni`.

**Odhad:** ≈ 600–800 řádků kódu + 1 000–1 300 řádků testů. Zpevněné čtení a [K2] znamenají víc kódu, snímky ubyly. Při [K1 B] zhruba −60 kódu a −120 testů.

**Agenti:**

- plný postup; `bezpecak` povinný (trezor, nedůvěryhodný soubor, CI);
- `kontrolor-eet` (číselná řada, E8, K2–K4);
- `oponent`.

---

## 12. Rizika

| # | Riziko | Opatření |
|---|---|---|
| K1r | Klon DB → duplicitní `porad_cis` a VS v QR. FS přijme duplicitu s jinými Daty (šestice `22` 0.4), škodou je neprokazatelná logická řada | detekce kap. 4, jen „nové Z“, blokace prodeje do vyřešení (PR 5) |
| K2r | Potlačení vyřešení se kopíruje s DB. **Stačí jedno dřívější vyřešení** (i úspěšné) a klon další kopie by se potichu potlačil, pokud podklad nenese hodnotu vázanou na zařízení | [ŘS 1]: potlačitelný jen `CIZI_ZNACKA` (obsahuje značku z trezoru); `ZNACKA_CHYBI`, ř. 3 a restart nikdy; test `PotlaceniTest` |
| K3r | Import certifikátu „vypere“ nevyřešený klon (ř. 9; alias je deterministický `eet-prod-{otisk16}`, na iOS položka certifikátu přežije přeinstalaci). **Zbytek** (`op` N-N3): na 1. startu klonu vrátí alias `Nedostupny` (ř. 11, přeskočit), „zjištěno“ se nezapíše a import certifikátu před dalším startem pak klon vypere | [K2 A]; zbytek: přechodná chyba přesně na 1. startu klonu + import před dalším startem; trvalou nedostupnost řeší [K5]; jinak přijato |
| K4r | Stejný `.p12` na více zařízeních → stejný alias všude (`ke` N1, `bz` N7). Na Androidu ř. 9 nemá vazbu na instalaci (`ke` N-a) | ř. 9 jen bez nevyřešeného klonu ([K2 A]); iOS vazba na `instalace` řeší jen přeinstalaci; Android přijato |
| K5r | Falešný klon na Androidu (ztráta KeyStore na témže telefonu) | [K1 A]; certifikát se stejně musí importovat znovu |
| K6r | Nečitelná odložená DB (poškozená, iOS bez `-wal`, limit, čas) → neznámé Z | [K3 A] výslovné potvrzení obsluhou |
| K7r | Smlouva fake ≠ skutečný trezor; výjimka ze skutečného trezoru | `ZarizeniTrezorKontrakt` (včetně „žádná metoda nehází“) je **podmínka merge PR 7**; obal výjimek v `core` |
| K8r | Trvale nedostupný trezor nebo výjimka z trezoru (po změně kroku 1a, nález 14) → detekce stále přeskočena, prodej běží (tichý fail-open); trvalé selhání zápisu značky | [K5] |
| K9r | Vyčerpání Z (9 za rok) | měkký předchozí rok ([K4 A]); úplné vyčerpání → PR 5, O15 |
| K10r | Podvržený nebo poškozený soubor v adresáři DB (cílená chyba SQLite parseru, nekonečné čtení) | `lstat`, limit velikosti, `DEFENSIVE`/`trusted_schema=OFF`/`cell_size_check`, allowlist DDL, rozpočet, jen literální `SELECT` s `LIMIT`, mimo `otevri` |
| K11r | iOS přímý přenos zařízení přenese DB i s `isExcludedFromBackup` (neověřeno) | ř. 10 (Keychain `ThisDeviceOnly` se nepřenáší); ověřit v PR 7 |
| K12r | Android bez zdroje Z mimo DB → po přeinstalaci restart řady nezjistitelný | onboarding PR 5 (povinná otázka); [K6] |
| K13r | Úprava testů 2b, změna chování kroku 1a (nález 14) | režim `FakeTrezor`; test výjimky v 1a |
| K14r | Podklad `CIZI_ZNACKA` není plně vázaný na zařízení: s rootem (Android) nebo zásahem do Keychainu jde zkopírovat i značku (`bz` N-a) | přijato [D]: bez vlastního `idZarizeni` (byl by to identifikátor zařízení navíc), root/jailbreak je mimo rozsah (`16` U7) |
| K15r | Osamělý odlehlý rok v trezoru (nemaže se podle roku) | vylučuje jen svá Z; kontrolu hodin ani restart neblokuje bez potvrzení (kap. 6.2, 14) |
| K16r | `nactiVolbuZ` drží zámek záznamu až 5 s | volba Z je vzácná; měření (kap. 10) |
| K17r | Android: `CancellationSignal` nepokrývá přípravu dotazu (`prepare`, včetně načtení schématu); podvržené schéma může čtení zdržet nad rozpočet (`bz` 7) | jen literální dotazy, limit velikosti souboru, allowlist schématu až po prvním dotazu; přijato, měření na zařízení (kap. 10) |
| K18r | Android framework nevystavuje `sqlite3_limit` → obří hodnota v podvrženém souboru (`bz` 2) | dotazy čtou jen ohraničené hodnoty (`substr`, `typeof`), okno kurzoru (2 MiB) omezí řádek; iOS a JVM `SQLITE_LIMIT_LENGTH` 1 MiB |

---

## 13. Otázky pro autora

**Rozhodnuto autorem 13. 12. 2026 (dialog v řídicí session): K1 A, K2 A, K3 A, K4 A, K5 A, K6 A.** Níže původní znění otázek.

**K1 – Má jít potvrdit „je to pořád tentýž telefon“ a ponechat číslo zařízení?** Aplikace pozná, že databáze možná pochází z jiného telefonu (klon). Pak nabídne nové číslo zařízení (Z, jedna číslice v čísle účtenky). Na Androidu ale může stejný stav nastat i bez přenosu: systém občas ztratí uložené klíče na tomtéž telefonu. Chybná odpověď „tentýž telefon“ vede na duplicitní čísla účtenek. Zbytečně nové Z jen spotřebuje jedno z devíti Z na rok.

- **A (doporučeno):** nabídnout jen na Androidu a jen tehdy, když zmizely klíče (ne když je v telefonu značka jiné instalace). Nikdy jako výchozí volbu, nikdy na iPhonu (tam stejný stav znamená přenos na nový telefon).
- B: nenabízet vůbec. Při každém podezření na klon nové Z.

**K2 – Může nový import certifikátu „smazat“ podezření na klon?**

Pojmy:

- **Značka instalace** je náhodný identifikátor, který si aplikace uloží do trezoru telefonu (KeyStore, Keychain). Do zálohy ani na jiný telefon se nepřenáší, a proto prozradí, že databáze přišla odjinud.
- **Z** je číslo zařízení 1–9, jedna číslice v čísle účtenky.

Když databáze přijde na jiný telefon, chybí tam značka i klíč certifikátu a aplikace ohlásí možný klon. Kdyby uživatel před vyřešením znovu importoval tentýž certifikát (`.p12`), klíč by se objevil a aplikace by klon přestala hlásit, bez volby a bez záznamu.

- **A (doporučeno):** první zjištění klonu se zapíše do auditu jako „zjištěno, nevyřešeno“ (stávající typ události `KLON_INSTALACE`, bez změny schématu). Dokud nepřijde vyřešení, přítomnost klíče se jako důkaz „tentýž telefon“ nebere.
  - **Mění to dříve schválené pravidlo** (`22` 8.3: detekce sama nic nezapisuje).
  - Záznam se s databází kopíruje, což je tady žádoucí (fail-closed: zkopírovaný nevyřešený klon zůstane podezřelý).
  - Na iPhonu ponese klíč certifikátu i značku instalace (PR 7). To ale řeší jen přeinstalaci, ne klon (klon nese stejnou instalaci). **Ochranu dává jen záznam „zjištěno“**, PR 7 se na vazbu nespoléhá (`op` N-S2, `bz` N-d).
- B: brát klíč jako důkaz jen tehdy, když je starší než poslední import certifikátu v DB.
- C: zakázat import certifikátu, dokud se podezření nevyřeší.

**K3 – Co když nejde zjistit, která čísla zařízení už byla použita?** Z je číslo zařízení 1–9, jedna číslice v čísle účtenky. Dvě zařízení se stejným Z by vydala stejná čísla účtenek. Při volbě nového Z se čtou i staré poškozené (odložené) databáze. Některá nemusí jít přečíst: je poškozená, na iPhonu chybí její pomocný soubor, nebo je příliš velká či pomalá. Nabídnuté Z pak může kolidovat s čísly, která stará databáze už vydala.

- **A (doporučeno):** aplikace Z automaticky nenabídne. Prodejce musí výslovně potvrdit volbu, případně zadat dříve používaná Z nebo poslední číslo účtenky. Uloží se do auditu.
- B: nabídnout podle toho, co je známo, a jen varovat.
- C: volbu Z zablokovat, dokud se stará databáze nevyřeší (doslání ve fázi 4).

**K4 – Která dřívější čísla zařízení vyloučit?** Číslo zařízení (Z, číslice 1–9) je součástí čísla účtenky, stejně jako rok, takže se Z z minulých let s letošními čísly nesrazí. Výjimkou jsou hodiny telefonu nastavené zpět do loňska. Každé vyloučené Z ale zmenšuje zásobu (9 na rok).

- **A (doporučeno):**
  - letošní Z vyloučit vždy;
  - loňská Z jen tehdy, když ještě zbývá volné Z;
  - Z nastavené ve staré databázi vyloučit vždy, pokud z ní nejde přečíst řady nebo vydávala čísla letos či loni; jinak jen tehdy, když ještě zbývá volné Z (`ke` S-b);
  - Z aktuální databáze vyloučit vždy.
- B: vylučovat letošní i loňská Z vždy.
- C: vylučovat jen letošní Z.

**K5 – Co když trezor telefonu (KeyStore, Keychain) dlouhodobě nejde přečíst nebo do něj nejde zapsat?** Kontext:

- Bez trezoru aplikace klon nepozná. Dnes (přijaté riziko z PR 2b) jen upozorní a prodej běží dál.
- **Nově se chyba (výjimka) trezoru při spuštění neprojeví pádem otevření, ale jen přeskočením kontroly klonu** (aby nestálo odesílání tržeb). Bez dalšího pravidla by tedy taková chyba kontrolu klonu potichu vypnula (argument `bezpecaka`).
- Totéž platí pro trvale nezapisovatelnou značku instalace.
- „Trvá přes 72 h“ = aspoň 4 záznamy téže chyby v auditu za posledních 96 h (záznam nejvýš 1× za 24 h).

- **A (doporučeno, `bezpecak`):** jsou-li v databázi tržby a chyba trvá přes 72 h:
  - u **neočekávané chyby** (výjimka trezoru, kód mimo seznam známých přechodných chyb, který dodá PR 7) a u trvale nezapsané značky **prodej stojí**, odesílání a doslání tržeb běží dál;
  - u **známých přechodných kódů** jen kritické upozornění.
- B: jen kritické, neblokující upozornění (`kontrolor-eet` to z pohledu EET považuje za přijatelné).
- C: ponechat jako dnes (jen běžné upozornění, přijaté riziko 2b).

**K6 – Má si Android pamatovat čísla zařízení i mimo databázi?** Číslo zařízení (Z, číslice 1–9) je součástí čísla účtenky a nové Z se volí tak, aby se čísla neopakovala. iPhone si ukládá stav číselné řady do Keychainu, který přežije i přeinstalaci. Android to neumí. Když se databáze poškodí a stará kopie nejde přečíst, Android neví, která Z už byla použita.

- **A (doporučeno):** na Androidu ukládat stav řady do malého samostatného souboru aplikace mimo databázi (stejné rozhraní jako Keychain, PR 7). Přežije poškození databáze, ne odinstalaci. 2c se tím nemění.
- B: ne. Spolehnout se na povinnou otázku v onboardingu (PR 5).

Ve všech variantách platí: onboarding v PRODUKCI se povinně zeptá na dřívější používání (bez výchozího „ne“) a umožní zadat poslední číslo účtenky nebo dříve použitá Z. Totéž platí u neúplné volby ([K3 A]).

---

## 14. Požadavky na další PR

**Stav splnění řádků „PR 5“ (PR 5a #48, PR 5b) vede `25` kap. 15.1;** tabulka níže je zdroj požadavků, ne jejich stav.

| PR | Požadavek | Zdroj |
|---|---|---|
| PR 5 | **jediné místo přidělení čísla** (hotově, rezervace QR, storno) volá `overZarizeniProProdej()` uvnitř `zapis {}`; totéž `zaplacenoQr` u rezervace přišlé s klonem; test každé cesty + statická kontrola labelů přidělení (`zalozitRadu`, `vlozitCislo` jen z jednoho souboru); fronta běží dál | `ke` S3, `bz` S5, `22` kap. 15 |
| PR 5 | rezervace QR z klonu: po „novém Z“ s odpovědí „originál prodává dál“ rezervaci propadnout, při „ne“ smí klon dokončit | `ke` S3 |
| PR 5 | `prideleni` odmítne `(rok, Z, n)`, je-li `n ≤ posledni` v trezoru (všechny roky) | `ke` S2 |
| PR 5 | `kontrolaHodin` [D] (`bz` S-b): `rok(ted) < R` → `NeverohodnyCas`, kde R = nejvyšší **potvrzený** rok, tj. rok z řad vlastní DB nebo odložených DB, nebo rok, který mají v trezoru ≥ 2 položky s různým Z. Osamělý odlehlý rok v trezoru → jen varování (audit `ODCHYLKA_CASU`), prodej neblokuje | `ke` S2, `bz` S-b |
| PR 5 | Potvrzený budoucí rok na jednom zařízení prakticky nevznikne, proto pravidlo výše nezachytí hodiny vrácené o rok po ztrátě DB (kolize `porad_cis` nehrozí, `RR` je jiné). Při návrhu PR 5 rozhodnout doplňkový zdroj (např. `dat_prij` posledních odpovědí FS, čas sítě) | `op` 2. kolo (ověření v2.1), STŘEDNÍ |
| PR 5 | „nové Z“: **jedna transakce** = Z (+ `id_pokl`) + audit `situace=…;volba=NOVE_Z;z=a->b` + **po `ZNACKA_CHYBI`/`JINA_INSTALACE` nová `db_info.instalace`** (`UPDATE … SET instalace`; trigger `db_info_nemenne` kryje jen `id`, `prostredi`, `rezim`, `vytvoreno`, ověřeno v `DbInfo.sq`; `ke` S-a). U `CIZI_ZNACKA` se `situace` v auditu počítá z nové `instalace` (kap. 7.3). Podmínky: Z ∈ `volnaZ` aktuální `nactiVolbuZ(r)` a `r === value`. **Až potom** `zkusZapsatZnacku` (značka nové instalace; před vyřešením odmítne, `op` N-V1); dokud značka není zapsaná, prodej stojí (`CEKA_BLOKUJE`, opakovaný pokus). U PUVODNI se `instalace` nemění | [ŘS 2], `22` op N11, `ke` S-a, `op` N-V1 |
| PR 5 | **Z v PRODUKCI jde změnit jen přes volbu** (onboarding, nastavení, obnova): jen Z z aktuálního `nactiVolbuZ` s auditem `volba=NOVE_Z`, nikdy na Z použité letos v DB nebo v trezoru; test každé cesty | `ke` S-c |
| PR 5 | K5 (podle volby): trvalá nedostupnost nebo výjimka trezoru, trvale nezapsaná značka → upozornění nebo blokace prodeje (fronta běží); PR 7 dodá seznam známých přechodných kódů | [K5], `bz` S4 |
| PR 5 | „Prodává se na původním dál?“ ano → nové `id_pokl` ≠ původní; ne → upozornit, že na originálu se už prodávat nesmí; zvážit výchozí `id_pokl` odvozené od Z (O2); onboarding umí zadat hodnoty používané jinde | `ke` S4, `22` Q6 A |
| PR 5 | dialog klonu: „opravy odmítnutých tržeb řešit jen na jednom zařízení“; varování na možné neodeslané tržby předchozí instalace (DIS+, obnova zálohy) | `ke` N4, `22` kap. 15 |
| PR 5 | `NOVA_DB` u nenakonfigurované pokladny = krok onboardingu: volba Z a konfigurace v transakci vyřešení, **pak** značka (`zkusZapsatZnacku` před vyřešením odmítne). **Bez rozhodnutí** (ř. 7/8, `CEKA_BLOKUJE`) první konfigurace pokladny nejdřív zopakuje zápis značky a bez úspěchu nepokračuje | `op` S2, `op` N-V1 |
| PR 5 | neúplná volba ([K3 A]) a povinná otázka onboardingu PRODUKCE (dřívější používání, poslední číslo účtenky/VS, dříve použitá Z → vyloučit; bez výchozího „ne“) | [K3], [K6], `ke` V3 |
| PR 5 | vyčerpání Z (`volnaZ` prázdné): srozumitelný stav, prodej stojí; úniková cesta → O15 | K9r |
| PR 5 | po zápisu čísla `ulozStavRady` (po commitu, chyba prodej neruší, `16` 6.2), **jen v PRODUKCI** (`StavRady.z ∈ 1..9`); nikdy rok > `rok(ted)` | `bz` N3, `ke` N-b |
| PR 5 | `BranaDb` počítá i `nactiVolbuZ` (čtení vlastní DB) | `22` kap. 15 |
| PR 7 | **Android splněno v PR 7a** (řádky „PR 7“ níže: skutečný trezor, `prechodneKody`, soubor stavu řady, vadná položka a cesta opravy, K5 měření nezměněno); **iOS: trezor v Keychainu v `main` (#166, PR A `52`, 23. 12. 2026, nesloučeno)**; zbývá K11r a ruční ověření na iPhonu. Původní zadání: skutečný `ZarizeniTrezor` podle kap. 2.2 (iOS `AfterFirstUnlockThisDeviceOnly`, `Synchronizable=false`, bez access group, `service` podle prostředí; Android bez autentizace a StrongBox; `existujeAlias` bez načtení klíče; serializovaný `ulozStavRady`; neplatná položka → `Nedostupny`); podtřída `ZarizeniTrezorKontrakt` na zařízení – **podmínka merge** | `bz` S6, `op` N10 |
| PR 7 | seznam známých přechodných kódů trezoru (Android `isTransientFailure`, iOS −25308 a další) pro [K5] | [K5] |
| PR 7 | při [K2 A] iOS: položka certifikátu s `kSecAttrGeneric = instalace` (jen proti přeinstalaci, ochranu před klonem nenese); při [K6 A] Android: soubor stavu řady (atomický zápis, `noBackupFilesDir`, `dataExtractionRules`) | [K2], [K6], `bz` N7 |
| PR 7 | ověřit iOS přímý přenos zařízení × `isExcludedFromBackup` | K11r |
| fáze 4 | doslání z odložené DB kontroluje `db_info.prostredi` odloženého souboru; čtení zpevněnou továrnou kap. 5.3; snímky a historie obnov jako zdroje Z | `ke`, `op` S5 |
| PR 5 | **volba Z i bez rozhodnutí**: první konfigurace po ř. 7/8 a změna Z v nastavení používají stejné čtení vyloučených Z pod zámkem (jako `nactiVolbuZ`); nebo ř. 7/8 s neprázdnými `stavyRady` v trezoru → `NOVA_DB` (rozhodne návrh PR 5) | review kódu 2c, `ke` S1 |
| PR 5 | po potlačení `CIZI_ZNACKA` a po `potvrdPuvodniTelefon` se restart řady v témže běhu nekontroluje → `prideleni` odmítne `(rok, Z, n)` s `n ≤ posledni` v trezoru (řádek výše) je **podmínka merge PR 5** s testy obou cest | review kódu 2c, `ke` S2 |
| PR 5 | identitu `r` (`r === rozhodnutiZarizeni.value`) a `volnaZ` ověřit znovu **v transakci** zápisu nového Z | review kódu 2c, tester 2 |
| PR 5 | Z vybírat náhodně z `volnaZ` (ne nejnižší – dvě kopie by si vybraly stejné); `id_pokl` po klonu neodvozovat ze Z | review kódu 2c, `ke` N3 |
| PR 7 | vadná (neplatná) položka trezoru nesmí zastavit prodej natrvalo: vlastní kód `Nedostupny` mimo `prechodneKody` a cesta opravy (smazání položky) s auditem | review kódu 2c, `op` 5 |
| PR 7 | poznámka: K5 by šlo měřit robustněji jako „nejstarší neukončená chyba > 72 h“ (dnes ≥ 4 záznamy za 96 h, kap. 15.2 bod 3); rozhodnout s kódy trezoru | review kódu 2c, `ke` N2 |

---

## 15. Vypořádání review

### 15.1 1. kolo (v1 → v2)

| Nález | Vypořádání |
|---|---|
| `ke` B1, `bz` V1, `op` V2 – potlačení `ZNACKA_CHYBI` kopírované s DB | [ŘS 1]: nikdy se nepotlačuje, obecné pravidlo potlačení (kap. 7.3), K2r, `PotlaceniTest` |
| `ke` S1, `op` S1 – ř. 4 → ř. 5 po prvním prodeji | [ŘS 2]: společný podklad `CIZI_ZNACKA` (kap. 4, 7.3), PR 5 prodej až po zápisu značky (kap. 14) |
| `ke` V1, `bz` S1, `op` S8 – „původní telefon“ | [ŘS 3]: jen `ZNACKA_CHYBI` na Androidu, [K1] |
| `op` V1, `bz` N7, `ke` N1 – vyprání klonu importem, společný alias | [ŘS 4]: [K2], ř. 9/10, label `nevyresenyKlon` (bez nového `TypUdalosti`), K3r, K4r, `ImportCertifikatuTest` |
| `op` S5, `ke` V2, `op` (rozsah) – snímky | [ŘS 5]: vypuštěny z 2c (kap. 5.1), fáze 4 |
| `op` V3 – iOS bez `-wal` | [ŘS 6]: kap. 5.3 (`immutable=1`, ověřit, fallback), invariant, test na 3 platformách, [K3] |
| `bz` S3 – čtení v `otevri` | [ŘS 7]: `nactiVolbuZ` mimo `otevri`, limity, rozpočet, měření (kap. 5.1, 5.3) |
| `bz` S2, N4, N5, N6, `op` N8 – zpevnění | [ŘS 8]: kap. 5.3, `ZdrojDetekce` (kap. 2.3), Z13 (kap. 11), Z i z `porad_cis` |
| `op` S3, S4 – vylučování | [ŘS 9]: kap. 5.2, [K4] |
| `bz` S4 – trvale nedostupný trezor | [ŘS 10]: [K5]; obal výjimky i v kroku 1a [D] (nález 14) |
| `ke` V3 – Android bez zdroje Z | [ŘS 11]: [K6], požadavek PR 5 |
| `op` N9, `ke` N3 – rok restartu | [ŘS 12]: [D] E8 v 2c (kap. 6.1) |
| `op` N7 – číslování otázek | [ŘS 13]: K1–K6 |
| `op` S6 – opakované čtení u instance z registru | kap. 8: jen při `Nedostupny`/`znackaCeka`, stabilní instance |
| `op` S7 – potvrzení s čerstvými vstupy, jiné výjimky | kap. 7.2, `Chyba`, test |
| `op` S2 – text 7.1, první konfigurace | kap. 7.1 (`znackaCeka`), kap. 14 |
| `ke` S2, S3, S4, N4, `bz` S5 | kap. 14 (PR 5) |
| `ke` (fáze 4 `db_info.prostredi`) | kap. 14 |
| `bz` S6 – smlouva PR 7 | kap. 2.2, 14 |
| `bz` N1 – logy a výpisy | kap. 2.3, 3.3, `VypisyTest` + test logu |
| `bz` N2, `op` N1 – rate-limit a budoucí čas | kap. 7.1: budoucí = mimo okno, zapsat |
| `bz` N3, `op` N3, `ke` N2 – retence stavů | kap. 2.2: skok → nic nemazat, ≤ 27; PR 5 nikdy rok > `rok(ted)` |
| `op` N2 – `(vDb ?: 0)`, `StavRady` Z | kap. 6.2; `StavRady.z ∈ 1..9`, `posledni ≥ 1` |
| `op` N4 – invariant | háky `predKrokem7`/`poKroku7` (kap. 3.1, 10) |
| `op` N5 – trezor na IO, prostředí | kap. 7.2 |
| `op` N6 – konstruktor `PokladnaCore` | kap. 2.3 |
| `op` N10 – kontrakt PR 7 | K7r, kap. 14 |
| `op` – chybějící testy (V1, V2, V3, S1, S6, S7) | kap. 10 |

**Nepřijato nebo upraveno:**

1. **Retence stavů „≤ 18“ → ≤ 27** (ve v2.1 navíc bez mazání podle roku, viz 2. kolo).
2. **Android `DEFENSIVE`:** framework `sqlite3_db_config` nevystavuje, na Androidu proto jen pragmy.
3. **`immutable=1` na Androidu** neověřeno (URI ve frameworku); přijímá se založení `-wal`/`-shm` a invariant ho vyjímá.
4. **Nad rámec [ŘS 1]:** ř. 3 (`NOVA_DB` z odložených) se nepotlačuje, ale **platí jen při značce ≠ `instalace`** (nález 10). Jinak by po vyřešení platil až do prvního prodeje.

### 15.2 2. kolo (v2 → v2.1)

Verdikty: `bezpecak` ano, `kontrolor-eet` ano, `oponent` ne do opravy N-V1 a N-V2. Rozhodnutí řídicí session k povinným opravám jsou body 1–9.

| Nález | Vypořádání |
|---|---|
| `op` N-V1, `ke` V-a – zápis značky před vyřešením smaže `NOVA_DB` | `zkusZapsatZnacku` při rozhodnutí odmítne; pořadí transakce vyřešení → značka (kap. 2.3, 7.1, 14); `ZapisZnackyTest` |
| `op` N-V2, `bz` S-a – `nactiVolbuZ` × probíhající odložení | pod zámkem záznamu, přeskočení T s příznakem (`ODKLADANI_NEDOKONCENO`), opraveno tvrzení o přejmenování (kap. 5.1, 8); `VolbaZSoubehTest` |
| `bz` S-b – retence podle roku | žádné mazání podle roku, strop 27 podle pořadí zápisu, `stavyRady` vrací vše (kap. 2.2); osamělý odlehlý rok neblokuje restart (kap. 6.2) ani `kontrolaHodin` [D] (kap. 14); kontraktní test 2099 → 2027 |
| `op` N-S1 – `znackaCeka` přehnané | `StavZnacky`: blokuje jen ř. 7/8 a cesty vyřešení, ř. 9 jen opakuje (kap. 2.3, 4, 7.1) |
| `bz` S4 / K5 | K5 přeformulováno, A = varianta `bezpecaka` včetně trvale nezapsané značky; audit `op=ZAPIS` (kap. 7.1, 13) |
| `ke` S-a – nová `instalace` | povinný požadavek PR 5 (kap. 14), trigger ověřen v `DbInfo.sq`; podklad `CIZI_ZNACKA` s novou instalací (kap. 7.3) |
| `op` N-N2 – opakovat zápis před novým dotazem | [D] jen v běžícím procesu; po restartu fail-closed (kap. 7.1) – viz „Nepřijato“ |
| `ke` S-b – měkké vyloučení Z odložené DB | kap. 5.2, K4 A |
| `ke` S-c – Z jen přes volbu | kap. 14 |
| `op` N-S2, `bz` N-d – K2 poctivě | K2 A: změna `22` 8.3, meze iOS vazby (kap. 13, 14) |
| `op` N-N1 – stabilita instance | `trezorNedostupny` součástí porovnání (kap. 2.1, 8, test) |
| `op` N-N3 – alias `Nedostupny` na 1. startu klonu | K3r (pod K5) |
| `op` N-N4, `bz`, `ke` – srozumitelnost K2, K3 | vysvětlení „značka instalace“ a „Z“ v K2, K3, K4, K6 |
| `op` N-N6, `bz` N-c – hranice `immutable=1` | jen bez rámců ve WAL (neexistuje nebo 0 B) a bez `T-journal` (kap. 5.3, test) |
| `bz` N-a – `CIZI_ZNACKA` není plně vázaný na zařízení | K14r přijato [D], bez `idZarizeni` |
| `ke` N-a – ř. 9 na Androidu bez vazby na instalaci | K4r přijato |
| `bz` N-b – pořadí pragmat, zpětné čtení, index/trigger | kap. 5.3 (pragmy před dotazem na schéma, zpětné čtení na API 31/35, allowlist všech řádků `sqlite_master` s `tbl_name` čtených tabulek), test |
| `ke` N-b – `ulozStavRady` jen v PRODUKCI | kap. 2.2, 14 |

**Nepřijato nebo upraveno (2. kolo):**

1. **`op` N-N2 jen částečně.** Opakovaný zápis značky po vyřešení se zkouší jen v běžícím procesu. Po restartu se u `ZNACKA_CHYBI` a ř. 3 neopakuje automaticky, ale zeptá se znovu. Stav „vyřešeno, čeká značka“ je v DB a kopíruje se s ní: klon pořízený mezi vyřešením a zápisem značky by si značku zapsal sám a klon by zmizel. To odporuje [ŘS 1]. Výjimka je `CIZI_ZNACKA`, kde potlačení nese značku zařízení.
2. **„≥ 2 Z“ jako potvrzení roku** (bod 3 řídicí session) upřesněno na „≥ 2 položky trezoru s různým Z, nebo řada v DB/odložené DB“. Totéž pravidlo platí pro restart (kap. 6.2), jinak by osamělý odlehlý rok vedl na trvalý `RESTART_RADY`. Kap. 6.2 tím mění dřívější „budoucí rok = aktuální (fail-closed)“.
3. **„Trvání > 72 h“** (K5) se měří jako ≥ 4 záznamy téže chyby za 96 h. Historie „nepřerušené epizody“ bez záznamu úspěchu nejde z auditu zjistit. Když se aplikace otevírá zřídka, blokace přijde později (přijato).

---

## 16. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

Návrhy textu, nic se teď nemění.

| Soubor | Změna |
|---|---|
| `docs/16` kap. 0 | nové 0.0d „Verze 3.7 (PR 2c, `24`)“: K1–K6, krok 7 |
| `docs/16` kap. 3.3 | `rozhodnutiZarizeni`, `nactiVolbuZ`, `potvrdPuvodniTelefon` (dle K1), typy z `24` 2.1; `TrezorNedostupny` a `ZnackaNezapsana` jako trvalá upozornění |
| `docs/16` kap. 3.4 | `posledniStavRady` → `stavyRady` + `StavRady` (Z 1–9); smlouva `24` 2.2 (žádná výjimka, bez mazání podle roku, strop 27 podle pořadí zápisu, jen PRODUKCE, Android, `existujeAlias`, iOS/Android atributy) (nález 5) |
| `docs/16` kap. 3.5 krok 1, 7 | krok 1a: výjimka trezoru = `Nedostupny` (nález 14); krok 7 „PR 2c (`24`)“: pořadí, potlačení jen s hodnotou vázanou na zařízení, odložené DB jen v `nactiVolbuZ`, PG bez zápisu |
| `docs/16` kap. 4.5 | labely `24` 2.4; `DbInfo.novaInstalace` = fáze 4 |
| `docs/16` kap. 6.5, 6.6.1 | odkaz na `24`; tabulku nahradit souhrnem a odkazem na `24` kap. 4; „Po vyřešení se přepíše značka i stav řady“ → „zapíše se značka; stav řady se jen přidává/zvyšuje“ (nález 6); „situace se znovu nehlásí“ → „jen u cizí značky“ (`24` 7.3); nabídka Z → `24` kap. 5.2 a K4; volba „původní telefon“ dle K1 |
| `docs/16` kap. 6.6.2 | obnova a doslání čtou odložené/zálohové DB zpevněnou továrnou (`24` 5.3) |
| `docs/16` kap. 9 | řádek „Klon a restart“ → `24` kap. 10; výběr Z, historie obnov, opakovaná obnova → PR 5/fáze 4 (nález 12) |
| `docs/16` kap. 10 E8 | HOTOVO v PR 2c |
| `docs/16` kap. 11 | nové hrozby K2r, K3r, K4r, K6r, K8r, K10r, K11r, K14r, K15r; „Falešný poplach…“ dle K1 |
| `docs/16` kap. 6.2 | `kontrolaHodin`: potvrzený rok (`24` kap. 14), `prideleni` proti stavu v trezoru; „stav řady v trezoru jen iOS“ → podle K6 A i Android (soubor mimo DB, PR 7) |
| `docs/16` kap. 12 R9, 13 | R9 „zpřesněno v `24`“; O13 „implementováno v PR 2c“; nová **O15** (vyčerpání Z) |
| `docs/22` | kap. 0.1 a 8: „podrobně a s odchylkami v `24`“ (ř. 3 jen při značce ≠ instalace; potlačení jen `CIZI_ZNACKA`; `KLON_INSTALACE(zjisteno)` při K2 A; `ZnackaNezapsana` trvalé); kap. 11 `KlonRestartTest` → `24` kap. 10; kap. 15 řádek 2c → `24` kap. 14 |
| `docs/17` | k ř. 13 (`porad_cis`): „klon, restart, nová DB vedle odložené → jen nové Z, prodej stojí do rozhodnutí → `16` 6.6.1, `24`“ |
| `docs/12` | ř. 32: vypustit detekci klonu z 2b; nový řádek PR 2c `feat/core-klon` (`24`); po merge odškrtnout s výsledky (JVM, iOS, Android API 31/35, iPhone) |
| `docs/11` | pravidlo kontroly SQL Z14a–d; opt-in `MereniCteniOdlozenychTest` |
| `docs/09` | výsledky měření čtení odložených DB; iOS `immutable=1` |
| `docs/00`, `CLAUDE.md` | řádek `24` v seznamu dokumentů (CLAUDE.md jen dokumentarista po dokončení úkolu) |
| `docs/13` | beze změny |

---

## Odkazy

- `CLAUDE.md` (číslo účtenky `RRZNNNNNNN`, EET pravidla); `13` body 3, 6, 7, 12; `15`
- `22` v2.1: kap. 0, 1, 2.1–2.3, 3.1, 6.6, 8, 14 (Q4–Q7), 15, 16, 17
- `16` v3.6: kap. 3.3, 3.4, 3.5, 4.3, 4.5, 6.2, 6.5, 6.6, 7, 9, 10 (E8), 11, 12 (R9), 13
- Kód `main` `6765a4b` (core `2183636`): `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/{Otevreni,PokladnaCore,UlozisteDb}.kt`, `platform/Platforma.kt`, `db/{OtevreniDb,UpravySouboruDb,ParametryDb,Priznak,BranaDb,MapovaniVyjimek}.kt`, `model/Vycty.kt`, `.sq` (`DbInfo`, `Konfigurace`, `CiselnaRada`, `Certifikat`, `Udalost`), `{androidMain,iosMain,jvmMain}/…/CteciSpojeni*`/`UpravySouboruIos.kt`, `commonTest/…/platform/Fake.kt`, `commonTest/…/db/CoreTestPomoc.kt`
- `eet/src/commonMain/kotlin/cz/ok3nko/eet/{format/PragueTime,crypto/Sha256}.kt`; `tools/eet-verify/verify_prague_time.py`; `tools/ci/kontrola-sql.sh`
- SQLite: URI `immutable=1`, `SQLITE_OPEN_NOFOLLOW`, `SQLITE_DBCONFIG_DEFENSIVE`/`TRUSTED_SCHEMA`, `sqlite3_progress_handler`, `cell_size_check`; Android `CancellationSignal`
- `03` kap. 1.3 (`id_pokl`, logická řada); `01` kap. 3 (párování duplicit)
