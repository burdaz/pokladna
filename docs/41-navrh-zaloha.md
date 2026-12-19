# 41 – Návrh: záloha dat pokladny (Z1) a požadavky na obnovu (Z2)

**Verze 2, 19. 12. 2026 – po review `oponent` + `bezpecak`, čeká na schválení autorem.** Jen návrh, žádný kód. Zadání autora: uložit data a nastavení z aplikace do souboru nebo poslat e-mailem; podmínka ostrého provozu od 1. 1. 2027.

**Vazby:** `06` kap. 5.7, 10 · `13` č. 24 · `16` kap. 3.5, 6.6, 13 (O14) · `22` Q8 · `35` kap. 11 · `40` kap. 4, 6.3, 6.5.

**Rozhodnuto (nepřehodnocuje se):**

- nešifrovaná, verzovaný formát s manifestem, bez klíče certifikátu, snímek `VACUUM INTO`, jen systémový výběr nebo sdílení, upozornění na osobní údaje, žádná nová závislost;
- DDL v1 je vydané a **Z1 ho nemění**;
- **pořadí UZ1 → EX1a → Z1** (autor 19. 12. 2026): verze 0.2.0 vyjde s UZ1 a EX1a, záloha až v další verzi.

**Značení:** **[D]** drobnost zvolená doporučenou variantou · **[Q n]** otázka autorovi (kap. 9).

## Zapracované nálezy (v2)

| Nález | Řešení | Kap. |
|---|---|---|
| [BLOKUJE] Obnova nahrazuje DB, `CEKA` ze zálohy by na novém telefonu neměly jak odejít | nový požadavek Z2-1 (doslání ze souboru bez nahrazení DB), Q1 a R1 přepsány, O14 mezi blokujícími body | 5.1, 8.4, 9 |
| Umělý pokus: nepřesná podmínka a pořadí | „žádný pokus kromě `LOKALNI_CHYBA`“, až po certifikátu a přehrání historie, s auditem | 5.2 |
| Rozsah Z1 a allowlisty | Z1 navazuje na hotové EX1a; požadavky na obecnost EX1a; souhlas `40` [Q 4] se rozšiřuje na ZIP | 7, 8.1, 8.2 |
| Manifest: nedostupný trezor | `trezor_stav`, zálohu nezastaví, Z2 podle něj Z jen vylučuje | 2.2 |
| Zbytečná složitost | pryč počty tabulek, `ZalohaTabulkyTest`, součet manifestu, `fronta=`, Python skript, řádek v Nastavení | 2.2, 4.2, 6.1 |
| Úplnost snímku | porovnání `otiskObsahu` před `VACUUM INTO` a ve snímku | 3.1 |
| Testy obsahu i na API 31, mírnější nadpis | společný test obsahu všech tabulek | 4.1 |
| Přehnaná tvrzení v textech | „soubor zkontrolován“, „Obnova zatím není v aplikaci“ | 4.3, 6 |
| Limity formátu | součást v1, Z1 je vynucuje | 2.3 |
| Záloha v gitu | vzory v `.gitignore` a hooku | 7 |
| Úklid, `foreign_key_check`, blokace prodeje, logy, `PRIVACY.md` | upřesněno | 3.2, 3.3, 7 |

## 0. Shrnutí

1. **Z1 (vytvoření zálohy) před provozem, Z2 (obnova a doslání) samostatně potom.** Do vydání Z2 jsou data zachráněná, ale aplikace je neumí načíst ani z nich nic odeslat ([Q 1]).
2. **Formát:** ZIP, `manifest.txt` + `pokladna.db` (úplný snímek DB), balí `java.util.zip` v `core/src/jvmCommon`.
3. **Mimo DB neleží žádné uživatelské nastavení** (kap. 1). Vědomě chybí klíč certifikátu, značka instalace a odložené poškozené DB.
4. **`VACUUM INTO` už projekt používá** před migrací (`Snimkovac.kt:40`), ale nikdy nad běžící DB s více spojeními. To musí prokázat test a měření.
5. **`shared` jen malé rozšíření EX1a**, pokud EX1a splní požadavky kap. 8.1. UI je karta na obrazovce Export dat.

## 1. Co je kde uložené (ověřeno v kódu)

| Data | Kde | V záloze | Dopad na obnovu |
|---|---|---|---|
| Tržby, položky, čísla, rezervace, pokusy, varování, fronta | DB, 18 tabulek (`databases/1.sql:2–292`) v `noBackupFilesDir/pokladna` (`db/UlozisteAndroid.kt:9`) | **ano** | fronta = `trzba.stav_eet = 'CEKA'`, nemá vlastní tabulku |
| Uzávěrky, vydané účtenky, historie exportů, audit | `uzaverka`, `vydana_uctenka`, `export_dat`, `udalost` | **ano** | `35` kap. 11 |
| Předvolby, prodejce (vč. IBAN), pokladna (EIČ, Z) | `predvolba`, `prodejce`, `pokladna` (`1.sql:79–165`) | **ano** | IBAN, jméno a EIČ obsluha potvrdí |
| Nastavení: `qr.okamzita`, `vratka.limit_bez_dokladu`, `uctenka.eic`, `pripominka_exportu.<rok>`, značka kontroly po migraci | `nastaveni` (`1.sql:76`; `qr/NastaveniQr.kt:6`, `nastaveni/NastaveniPokladny.kt:53`, `vydani/EvidenceUctenekDb.kt:179`, `export/ExportDb.kt:379`) | **ano** | všechno nastavení aplikace je tady |
| Nastavení mimo DB | **neexistuje**: v produkčních zdrojích není `SharedPreferences`, DataStore ani `NSUserDefaults` | – | – |
| Veřejný certifikát (DER, subjekt, alias) | `certifikat` (`1.sql:2`) | **ano** | historie pokusů na něj odkazuje |
| **Privátní klíč** | AndroidKeyStore, nevyexportovatelný | **ne** | nový import `.p12` nebo nový certifikát z DIS+ |
| Identifikátor instalace | `db_info.instalace` (`1.sql:49`) | ano (v DB) | obnova zapíše nový |
| Značka instalace | alias v AndroidKeyStore (`platform/AndroidZarizeniTrezor.kt:40–43`) | **ne** | nepřenosná, odhalí kopii na jiném telefonu |
| Stavy číselných řad, čas FS | `noBackupFilesDir/trezor/stav-<p>.v1` (`platform/SouborTrezoru.android.kt:16–23`) | stavy řad v manifestu, čas FS ne | řada je i v DB; trezor navíc zná Z z dřívějších DB |
| Odložený vadný soubor trezoru | `stav-<p>.v1.vadny-<čas>` (`SouborTrezoru.android.kt:116–136`) | ne | nečitelný podklad, jen pro ruční šetření |
| **Odložené poškozené DB** | `pokladna-<p>.db.poskozena-<čas>` (`db/ParametryDb.kt:74`) | **ne**, jen počet a varování | mohou obsahovat neodeslané tržby (O14) |
| Snímky před migrací, příznaky | `ParametryDb.kt:63–82` | ne | odvozené z DB |
| Naplánované práce, kanál notifikací, oprávnění | WorkManager, systém | ne | založí se znovu |
| Logy | `noBackupFilesDir/logs` (`log/Logovani.android.kt:35`) | ne | vlastní sdílení |
| PDF účtenek, export logu, CSV | `cacheDir/…` | ne | kopie, vytvoří se znovu |
| Rozepsaný prodej, formuláře | paměť, `SavedStateHandle` | ne | není evidence; otevřená QR rezervace v DB je |

## 2. Formát v1

### 2.1 Kontejner

| | Varianta | Posouzení |
|---|---|---|
| **A** | **ZIP: `manifest.txt` + `pokladna.db` (doporučeno)** [D] | otevře ho každý počítač, komprimuje, manifest jde přečíst před otevřením DB; balení je platformní (iOS zatím stub, později `platform.zlib`, formát stejný) |
| B | jen `.db` s manifestem v tabulce navíc | bez komprese; mění otisk schématu; nedůvěryhodnou DB by bylo nutné otevřít dřív, než je známá verze |
| C | vlastní kontejner v `commonMain` | stejný kód na iOS, ale bez aplikace ho nikdo neotevře |

### 2.2 Manifest

ASCII, `\n`, parser v `core/commonMain`:

```
POKLADNA-ZALOHA 1                verze formátu
id=<uuid>                        rozpozná opakovanou obnovu
vytvoreno=1798730530             epoch s
prostredi=PRODUKCE
rezim=PLNY
aplikace=200                     versionCode
schema=1                         user_version snímku
db_bajtu=18432000
db_sha256=<hex>
odlozene_db=0                    -1 = nezjištěno
trezor_stav=ok                   ok | chybi | nedostupny
trezor=<rok>;<z>;<posledni>      0–27 řádků, jen při ok
```

- Neobsahuje EIČ, IBAN, jméno ani `instalace`.
- **Nedostupný nebo vadný trezor zálohu nezastaví** (`trezor_stav=nedostupny`). V PLAYGROUNDu a bez zapsaného stavu `chybi`.
- **Z2 smí podle manifestu čísla zařízení (Z) jen vylučovat**, nikdy povolovat ani podle něj volit „původní telefon“.
- Poškození přenosem zachytí CRC v ZIPu a `db_sha256`. Proti úmyslné úpravě záloha chráněná není.
- Neznámá verze nebo klíč = odmítnout [D].

### 2.3 Limity a název (součást formátu, Z1 je vynucuje)

- **Právě dvě položky s přesnými názvy, manifest první.** Manifest nejvýš 8 KiB, `pokladna.db` nejvýš 512 MiB.
- Celý ZIP nejvýš 64 MiB (limit `SouboryExportu.precti`). Překročení kteréhokoli limitu → `PrilisVelka`.
- **Název:** `pokladna_<PROD|TEST>_zaloha_<RRRRMMDD>_<HHMM>_v1.zip` (pražský čas).
- **Velikost je odhad, Z1 ji změří:** 1,5–2 kB na tržbu, ZIP asi čtvrtina; 10 000 tržeb ≈ 5 MB ZIP.
- **Paměť:** DB se čte po 64 KiB, v paměti je jen hotový ZIP. Otisky počítá `MessageDigest` v `jvmCommon`, ne `Sha256` z `eet` (kopíruje vstup).
- **E-mail:** UI ukáže velikost a nad 15 MiB varuje, že ho služba nemusí přijmout.

## 3. Vytvoření snímku

### 3.1 Postup (`Zaloha.vytvor()`)

```
pod zámkem zálohy (jedna naráz), v aplikačním scope:
1  JEN_OVERENI → JenOvereni; iOS → Nepodporovano
2  smaž zbytek snímku; volné místo < 2 × (db + wal) + 10 MiB → MaloMista
3  na zapis.dispatcher, jedna operace brány, MIMO transakci, bez přerušení mezi oběma příkazy:
       otiskA = otiskObsahu(běžící DB)            (existující, max(rowid) a count 4 tabulek evidence)
       VACUUM INTO …/pokladna-<p>.db.zaloha.tmp
4  na Dispatchers.IO, čerstvé čtecí spojení jen nad snímkem:
       integrity_check · foreign_key_check · user_version · prostředí a režim
       otisk schématu = OTISKY[verze] · otiskObsahu(snímek) = otiskA
5  SHA-256 snímku → manifest → ZIP do paměti (limity)
6  znovu projdi ZIP: dvě položky, manifest, SHA-256 rozbalené DB
7  finally (NonCancellable): smaž snímek
```

Zápisy do DB běží jen na `zapis.dispatcher`, mezi otiskem a snímkem se tedy DB nezmění a neshoda v kroku 4 znamená neúplný snímek.

### 3.2 Souběh a chyby

- **WAL:** snímek obsahuje i data, která jsou zatím jen ve `-wal`. Běžící DB se nemění.
- **Prodej a fronta po dobu kroku 3 čekají**, neselžou. Dobu **změřit** na zařízení (10 000 a 50 000 tržeb). UI po celou dobu ukazuje **„Připravuji zálohu…“**. Kdyby čekání rušilo prodej, navrhne se řešení podle naměřených hodnot; samostatné čtecí spojení je jen neověřený nápad.
- **Zavření instance:** krok 3 je operace brány, `zavri()` na ni čeká (nejvýš 5 s).
- **Poškozená běžící DB:** `SQLITE_CORRUPT` z kroku 3 jde stávající cestou (`BranaDb.hlidej`). Chyba nad snímkem běžící DB za poškozenou neprohlásí.
- **`integrity_check` dokládá stav snímku**, ne indexů běžící DB (`VACUUM INTO` je staví znovu).
- **`foreign_key_check` nad čtecím spojením je výjimka** z pravidla `16` kap. 3.5 krok 4 (`PragmySchematu`: jen v transakci). Důvod pravidla, zastaralé schéma po DDL na jiném spojení, tu nenastává: spojení je čerstvé a snímek už nikdo nemění. Výjimka se zapíše do `16` a KDoc `PragmySchematu` a **ověří testem na API 31 se souborem, který má porušený klíč** (musí ho najít).

### 3.3 Dočasné soubory

- Snímek jen v privátním `noBackupFilesDir/pokladna`, nový typ `NazevSouboru.Smazatelny.SnimekZalohy` s pevným názvem (i `-journal`, `-wal`, `-shm`). Neplete se s odloženými DB ani snímky migrace.
- **Zbytek po pádu se maže jen pod zámkem zálohy:** v dalším `vytvor()` a při startu aplikace na pozadí (`Zaloha.uklid()`). `OtevreniDb` se nemění.
- Kopie pro sdílení v `cacheDir/export-csv/`. `SouboryExportu.uklid()` musí po 24 h smazat i `.zip` a `.zip.tmp` (test).

## 4. Záloha je úplná a funkční DB

### 4.1 Testy (podmínka merge)

1. **`ZalohaObsahTest` (společný, JVM i instrumentačně na API 31):** zdrojová DB má řádky ve všech 18 tabulkách (`CEKA`, `POTVRZENA`, `ODMITNUTA`, propadlé číslo, otevřená rezervace, storno, běžící pokus). Porovná se obsah **všech tabulek ze `sqlite_master`** včetně `rowid` a `sqlite_sequence`, normalizované schéma a `user_version`. Nová tabulka je tak pokrytá automaticky; test selže i při tabulce bez řádků.
2. **`ZalohaJakoDbTest`:** rozbalená DB v prázdném adresáři s prázdným trezorem jde otevřít přes `PokladnaCore.otevri` a aplikace žádá rozhodnutí o zařízení.

Testy **nedokazují, že obnova funguje**. Dokládají, že v souboru nic nechybí a že jde otevřít.

### 4.2 Kontrola na počítači (do `docs/11`)

```bash
d=$(mktemp -d) && unzip -q ZALOHA.zip -d "$d" && cat "$d/manifest.txt"
shasum -a 256 "$d/pokladna.db"                    # = db_sha256 v manifestu
sqlite3 -readonly "$d/pokladna.db" "PRAGMA integrity_check; SELECT count(*) FROM trzba; SELECT porad_cis FROM trzba ORDER BY id DESC LIMIT 1;"
```

Počet tržeb a poslední číslo účtenky porovnat s Historií v aplikaci. **Dočasný adresář pak smazat** (`rm -r "$d"`), obsahuje nezašifrovaná data.

### 4.3 Zpětná kontrola v aplikaci

| Cesta | Co aplikace udělá | Text |
|---|---|---|
| **Uložit** | přečte soubor zpět a porovná SHA-256 | „Soubor zkontrolován: úložiště vrátilo shodný obsah. Jestli se nahrál do cloudu, aplikace nepozná.“ |
| **Sdílet / e-mail** | o cíli nic neví | „Záloha předána ke sdílení. Aplikace neví, jestli dorazila.“ Pak karta „Dorazila záloha tam, kam jste ji poslali?“ [Ano] / [Ne] |

**Poslední záloha** se zapíše do existující tabulky `nastaveni`, klíč `zaloha.posledni` = `1;<čas snímku>;<otisk>;<max id tržby>;<zkontrolovano|sdileno>`. Neplatná hodnota = žádná. Z2 klíč nepřenáší.

## 5. Požadavky na Z2 (samostatný návrh a PR)

### 5.1 Části

| # | Požadavek |
|---|---|
| **Z2-1** | **Doslání `CEKA` ze souboru zálohy bez nahrazení aktuální DB.** Obnova podle `16` 6.6.2 DB **nahrazuje**. Kdo mezitím prodává na novém telefonu, ji použít nemůže a tržby ze zálohy by nikdy neodešly. Soubor se otevře jen pro čtení, `Data` beze změny, `prvni_zaslani=false`, nové `uuid_zpravy` a `dat_odesl`. **Stejný mechanismus jako O14** (doslání z odložené DB, `16` kap. 13), navrhnout a naprogramovat jednou pro oba zdroje. Vyřešit: kam zapsat POK a výsledek, certifikát téhož poplatníka, opakování a evidenci „vyřešeno“ |
| **Z2-2** | **Úplná obnova** podle `16` 6.6.2 a `35` kap. 11 (nahrazení DB, nové Z, nový import certifikátu) |
| **Z2-3** | **Nedůvěryhodný vstup:** limity kap. 2.3 před rozbalením, pak **před každou migrací** zpevněné spojení (`24` kap. 5.3) a otisk schématu = `OTISKY[user_version]` |
| **Z2-4** | `rowid` tabulky `cislo_dokladu` SQLite po `VACUUM` nezaručuje. Z1 shodu testuje, Z2 se na ni nespoléhá (po obnově nové potvrzení času) |

### 5.2 Tržby čekající na odeslání

Záloha frontu nezastavuje a obsahuje i `CEKA` a případný běžící pokus. Samotné vytvoření nic neriskuje, riziko vzniká až v Z2:

| Situace | Předpoklad pro Z2 |
|---|---|
| Tržba odeslaná až po vytvoření zálohy je v ní `CEKA` | odešle se znovu se stejnými `Data`; FS ji spáruje podle klíče (`17`) a nezapočítá dvakrát |
| `CEKA`, která **nemá žádný pokus kromě `LOKALNI_CHYBA`** | trigger `pokus_vznik` by vynutil `prvni_zaslani = 1`, i když tržba už mohla být odeslaná. Při úplné obnově proto založit umělý pokus ukončený jako `PRERUSENO`, **až po přehrání historie a aktivaci použitelného certifikátu**, rozlišitelně označený a s auditem. **Do té doby neodesílat.** Způsob označení (výčty `spoustec` a `duvod` hlídají triggery) a správnost posoudí `kontrolor-eet` až v Z2 |
| Pokus `PROBIHA` | přenést jako `PRERUSENO` |
| Prodeje po vytvoření zálohy v ní chybí | jejich čísla se nesmí přidělit znovu → nové Z, „původní telefon“ jen při shodě s trezorem |
| Starý telefon dál prodává | nová `instalace`, volba Z, varování |

## 6. UI

### 6.1 Karta „Záloha“ na obrazovce Export dat

**Karta, ne samostatná obrazovka:** je jednodušší, protože znovu použije trasu, ViewModel, instanci `TokUlozeni`, spouštění systémového výběru i dialogy z EX1a. Bude nahoře nad roky a položka menu se přejmenuje na „Export a záloha“ [D]. Na iOS a v `JEN_OVERENI` se nezobrazí.

```
┌ Záloha ───────────────────────────────────────┐
│ Tržby, předvolby a nastavení v jednom souboru.│
│ Obnova zatím není v aplikaci.                 │
│ [odložené DB] V záloze chybí tržby z {n}      │
│   odložených poškozených databází.            │
│ Poslední záloha: 19. 12. 2026 18:05,          │
│   soubor zkontrolován. Od té doby 37 tržeb.   │
│ [ Uložit zálohu ]        [ Poslat / sdílet ]  │
└───────────────────────────────────────────────┘
bez zálohy: „Zatím žádná záloha. Při ztrátě telefonu přijdete o tržby i nastavení.“
```

### 6.2 Upozornění (před každým uložením i sdílením, fokus „Zrušit“)

> **Záloha není šifrovaná.** Obsahuje EIČ (u fyzické osoby často rodné číslo), jméno, adresu, číslo účtu a tržby s položkami. Kdo soubor získá, přečte ho. Ukládejte a posílejte ho jen tam, kam nemají přístup cizí lidé.
> **Klíč certifikátu v záloze není.** Na novém telefonu budete potřebovat `.p12` s heslem, nebo nový certifikát.
> **Soubor ve složce Stažené zůstává v telefonu** – při ztrátě telefonu přijdete i o zálohu.
> [Zrušit] [Pokračovat]

### 6.3 Stavy a chyby

- Smrt procesu při výběru umístění → vytvoří se nová záloha; při zápisu nebo kontrole → `PRERUSENO` (`40` kap. 4.2).
- Do `SavedStateHandle` jen čas, otisk a max id, nikdy URI ani bajty.
- Funguje i při zastavené frontě, neplatném certifikátu nebo nevěrohodném čase.
- **PLAYGROUND:** pruh prostředí a `TEST` v názvu. Aktivní připomenutí v Z1 není ([Q 2]).

| `ZalohaVysledek` | Text |
|---|---|
| `MaloMista` | „V telefonu je málo volného místa. Uvolněte alespoň {n} MB a zkuste to znovu.“ |
| `PrilisVelka` | „Záloha je příliš velká, nejde vytvořit. Pošlete log podpoře.“ |
| `KontrolaSelhala` | „Záloha neprošla kontrolou a nevytvořila se. Pošlete log podpoře.“ |
| `Neshoda` | „Úložiště vrátilo jiný obsah. Uložte zálohu znovu, nejlépe jinam.“ |
| ostatní | jako `40` kap. 4.2 a 4.7 |

### 6.4 Rozhraní

```kotlin
interface Zaloha {                                                   // core/commonMain, zaloha/
    suspend fun posledni(): ZalohaVysledek<PrehledZalohy>            // poslední, tržeb od ní, odložené DB
    suspend fun vytvor(): ZalohaVysledek<VytvorenaZaloha>            // InfoZalohy + bajty ZIPu
    suspend fun zkontrolujUlozenou(info: InfoZalohy, bajty: ByteArray): ZalohaVysledek<Unit>
    suspend fun potvrdSdilenou(info: InfoZalohy): ZalohaVysledek<Unit>
    suspend fun uklid()                                              // pod zámkem zálohy, při startu
}
class InfoZalohy(val nazevSouboru: String, val vytvoreno: Long, val otisk: String, val trzbaMax: Long)
// ZalohaVysledek: Ok | JenOvereni | Nepodporovano | MaloMista | PrilisVelka | KontrolaSelhala | Neshoda | DbNedostupna | Chyba(typ)
// interní BaleniZalohy (zabal, zkontroluj, otisk) poskytuje UlozisteDb: jvmCommon java.util.zip, iOS stub
```

## 7. Bezpečnost a CI

| Téma | Opatření |
|---|---|
| **Obsah** | EIČ (může obsahovat rodné číslo), jméno, IČO, adresa, IBAN, položky, tržby, záznamy účtenek, audit, veřejný certifikát, UUID zpráv, `transaction_id`. Privátní klíč, heslo k `.p12` ani tokeny ne |
| **Odcizení** | únik údajů, ale nejde s ním odesílat do EET |
| **Log** | jen název selhané kontroly (`integrity`, `fk`, `otisk`, `obsah`, `zip`) a `simpleName` výjimky. Nikdy URI, cesta, název cíle, otisk ani manifest |
| **Allowlisty proti `40` [Q 4]** | Pravidla Z12/Z12b, M9 ani jejich samotesty se nemění: stejný soubor `SouboryExportuAndroid.kt`, stejná cesta `export-csv/`. **Mění se, co povolenou cestou prochází.** Souhlas platil pro CSV; teď tudy půjde i ZIP s celou DB (navíc IBAN, jméno, adresa, audit). **Schválením tohoto návrhu autor souhlas rozšiřuje.** Upraví se jen popis: komentář ve `filekit_file_paths.xml`, hlavička `kontrola-sql.pl`, `docs/11` |
| **Z21, Z14b** | beze změny: `VACUUM INTO` zůstane v `db/Snimkovac.kt`, `foreign_key_check` jde do nového `db/SnimekZalohy.kt` |
| **Git** | `.gitignore` a `tools/git-hooks/zakazane-cesty.sh` dnes tyto soubory nezachytí. `pokladna_*.csv` doplní **EX1a**, `pokladna_*_zaloha_*.zip` **Z1**; ověřit oběma hooky |

**`PRIVACY.md` (cs i en):** doplnit, že záloha obsahuje i položky prodejů, záznamy vydaných účtenek, záznam událostí, předvolby, veřejný certifikát, UUID zpráv a `transaction_id`; že ZIP otevře každý, kdo ho získá; že kopie pro sdílení zůstává v úložišti aplikace a smaže se při dalším spuštění nebo exportu, je-li starší než 24 h; že uložené a odeslané soubory aplikace smazat nemůže.

## 8. Realizace

### 8.1 Co musí EX1a udělat obecně (jinak se kvůli Z1 přepisuje)

| # | Místo | Požadavek na EX1a | Z1 pak jen přidá |
|---|---|---|---|
| E1 | regex názvů | jedna funkce `NazvyExportu.jePlatny(nazev)` nad seznamem vzorů; používá ji `kopieProSdileni` i `uklid()` | vzor zálohy |
| E2 | přípony | nikde natvrdo `csv`: přípona pro systémový výběr i MIME pro sdílení z názvu souboru; `uklid()` maže každý platný název i s `.tmp` | testy `.zip`, `application/zip` |
| E3 | limit čtení | `precti(zdroj, limit)` (v `40` už je); limit určuje příkaz, ne `TokUlozeni` | 64 MiB pro ZIP |
| E4 | `TokUlozeni` | nezná přímo `Export`. Operace dostane podle příkazu: `priprav() → (nazev, bajty)`, `zkontroluj(bajty)`, volitelně `potvrdSdileni()`, limit | implementaci pro `Zaloha` |
| E5 | výsledky a texty | upozornění, text po uložení, karta po sdílení i chyby vybírá příkaz, ne obecný dialog | vlastní texty (kap. 4.3, 6) |
| E6 | `SavedStateHandle` | příkaz uložený jako druh + parametry a krátký textový stav příkazu (u zálohy čas, otisk, max id) | nový druh |
| E7 | smrt procesu | opakovaná příprava smí dát **jiný obsah**; porovnává se s otiskem poslední přípravy | nic |

Doplnit do zadání EX1a **před začátkem implementace**; schválený `40` jinak beze změny.

### 8.2 Rozsah Z1

1. **Commit `core`:** snímek, kontroly, manifest, balení, `Zaloha`, iOS stub, testy kap. 4.1. Na EX1a nezávisí, jde dělat souběžně ve vlastním worktree (společný jen `PokladnaCore.kt`).
2. **Commit `shared` (po sloučení EX1a):** příkaz `Zaloha`, vzor názvu, karta, texty, úklid při startu, `PRIVACY.md`, `docs/11`, `.gitignore`, hook.

### 8.3 Testy (navíc ke kap. 4.1)

- **JVM / common:** manifest (neznámá verze a klíč, všechny `trezor_stav`); limity a přesné dvě položky; souběh s prodejem a frontou; neshoda `otiskObsahu`; selhání v každém kroku → snímek smazaný; zavření DB během zálohy; `uklid()` nesmaže rozdělaný snímek; log bez citlivých hodnot.
- **Android (emulátor, API 31 a aktuální):** snímek nad běžící instancí; žádné `-wal`/`-shm`; porušený cizí klíč; doba a paměť; uložení a čtení přes testovací provider; sdílení (MIME, oprávnění); úklid `.zip` a `.tmp`.
- **VM:** všechny větve výsledku, smrt procesu, karta po sdílení, odložené DB.
- **Přejímka (autor):** aktualizace bez odinstalace, záloha na Disk nebo e-mailem, kontrola na počítači podle kap. 4.2.

### 8.4 Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | **Ztráta telefonu před Z2:** data jsou jen v souboru. Neodeslané tržby z něj **nejdou odeslat vůbec, dokud nevyjde Z2-1**; lhůta 48 h uplyne. Nepomohla by ani úplná obnova, pokud se už prodává na novém telefonu. Tržby po poslední záloze jsou ztracené vždy | [Q 1]; Z2-1 jako první část Z2; text na kartě. Týká se jen tržeb, které v okamžiku ztráty nebyly odeslané |
| R2 | Z1 čeká na EX1a, zdržení ohrozí 1. 1. | commit `core` předem; E1–E7 hned |
| R3 | Uživatel nezálohuje nebo nechá zálohu v telefonu | údaj o poslední záloze, texty, [Q 2] |
| R4 | `VACUUM INTO` zdrží prodej | měření, „Připravuji zálohu…“ |
| R5 | Formát v1 je po vydání závazný | verze, limity, golden vzorek manifestu |

### 8.5 Agenti

`koder` sonnet · `designer` (karta, texty) · **`tester` opus** · `oponent` · **`bezpecak` povinně** · `kontrolor-eet` u Z1 jen texty, kap. 5 až v Z2 · `dokumentarista`.

## 9. Otázky pro autora (doporučená varianta první)

**[Q 1] Stačí pro ostrý provoz od 1. 1. 2027 vytvoření zálohy, když ji aplikace zatím neumí použít?**
- **A (doporučeno): ano.** Z1 před provozem, hned potom Z2 a v něm nejdřív doslání neodeslaných tržeb ze zálohy (Z2-1). Když mezitím přijdete o telefon, prodáváte dál na novém s novým číslem zařízení. Historii máte jen v souboru a tržby neodeslané v okamžiku ztráty nejdou z aplikace zaevidovat, dokud Z2-1 nevyjde.
- B: ne, před provozem i Z2-1 (doslání ze zálohy i z odložené DB, tedy i O14). Toto okno zmizí, úplná obnova může počkat. Přibude návrh, práce a review kritické části EET; 1. 1. je ohrožené.
- C: ne, čekat na celé Z2. Nejbezpečnější, termín 1. 1. je nejvíc ohrožený.

**[Q 2] Připomínat zálohu?**
- **A (doporučeno): zatím jen údaj o poslední záloze a počtu tržeb od ní.** Aktivní připomenutí po uzávěrce později s EX1b. Do té doby na zálohu musíte myslet sám.
- B: nabídnout zálohu po každé uzávěrce už v Z1. Spolehlivější, ale zvětší Z1 a zasáhne do hotové uzávěrky.
- C: nepřipomínat vůbec, ani později.

### Co blokuje ostrý provoz

1. Rozhodnutí [Q 1] a schválení návrhu, včetně rozšíření souhlasu `40` [Q 4] na ZIP (kap. 7).
2. UZ1 a EX1a (verze 0.2.0), pak Z1 v další vydané verzi.
3. Jedna skutečná záloha zkontrolovaná na počítači (kap. 4.2).
4. **O14, doslání tržeb z odložené poškozené DB.** `16` kap. 13 a `22` Q8 A ho vedou jako **podmínku ostrého provozu** a hotové není (aplikace jen trvale varuje). **Autor ho buď potvrdí jako podmínku, nebo výslovně odloží**; při [Q 1] A se doporučuje odložit a udělat spolu se Z2-1.

Neblokuje: úplná obnova (při [Q 1] A nebo B), připomenutí, iOS, šifrování.
