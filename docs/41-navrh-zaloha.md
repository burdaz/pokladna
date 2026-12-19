# 41 – Návrh: záloha dat pokladny (Z1)

**Verze 3, 19. 12. 2026 – schváleno autorem 19. 12. 2026** (předala řídicí session; rozhodnutí v kap. 9). Zadání autora: uložit data a nastavení z aplikace do souboru nebo poslat e-mailem. Doslání (Z2) a obnova (Z3) jsou v `43`.

**Názvy částí od v3:** Z1 = vytvoření zálohy, **Z2 = doslání neodeslaných tržeb** (ze zálohy i z odložené DB), **Z3 = celá obnova**. Kap. 2–4 a 6.4 se kvůli rozpracovanému kódu Z1 neměnily; „Z2“ v nich znamená obnovu, tedy dnešní Z3.

**Vazby:** `06` kap. 5.7, 10 · `13` č. 24 · `16` kap. 3.5, 6.6, 13 (O14) · `22` Q8 · `35` kap. 11 · `40` kap. 4, 6.3, 6.5.

**Rozhodnuto (nepřehodnocuje se):**

- nešifrovaná, verzovaný formát s manifestem, bez klíče certifikátu, snímek `VACUUM INTO`, jen systémový výběr nebo sdílení, upozornění na osobní údaje, žádná nová závislost;
- DDL v1 je vydané a **Z1 ho nemění**;
- **pořadí UZ1 → EX1a → Z1 → Z3 → Z2** (autor 19. 12. 2026, `43` kap. 8): verze 0.2.0 vyjde s UZ1, EX1a **i se zálohou** (upřesněno 19. 12. 2026);
- **ostrý provoz až s celou obnovou (Z3)**, i za cenu termínu 1. 1. 2027; doslání Z2 včetně O14 hned potom;
- **nabídka zálohy po každé uzávěrce** už v Z1 (kap. 6.1).

**Značení:** **[D]** drobnost zvolená doporučenou variantou · **[Q n]** rozhodnutá otázka (kap. 9).

## Zapracované nálezy (v2)

| Nález | Řešení | Kap. |
|---|---|---|
| [BLOKUJE] Obnova nahrazuje DB, `CEKA` ze zálohy by na novém telefonu neměly jak odejít | samostatná část Z2 (doslání ze souboru bez nahrazení DB), R1 přepsáno, O14 mezi blokujícími body | 5, 8.4, 9, `43` |
| Umělý pokus: nepřesná podmínka a pořadí | „žádný pokus kromě `LOKALNI_CHYBA`“, s auditem; podrobně a s přijatým rizikem v `43` kap. 2.5 | `43` |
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

1. **Před ostrým provozem musí být hotové Z1 a Z3** ([Q 1]), Z2 přijde hned potom. Do vydání Z3 jsou data v záloze zachráněná, ale aplikace z nich neumí nic odeslat ani je načíst.
2. **Formát:** ZIP, `manifest.txt` + `pokladna.db` (úplný snímek DB), balí `java.util.zip` v `core/src/jvmCommon`.
3. **Mimo DB neleží žádné uživatelské nastavení** (kap. 1). Vědomě chybí klíč certifikátu, značka instalace a odložené poškozené DB.
4. **`VACUUM INTO` už projekt používá** před migrací (`Snimkovac.kt:40`), ale nikdy nad běžící DB s více spojeními. To musí prokázat test a měření.
5. **`shared` jen malé rozšíření EX1a**, pokud EX1a splní požadavky kap. 8.1. UI je karta na obrazovce Export dat a nabídka po uzávěrce.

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
vytvoreno=1798730530             epoch s; okamžik snímku (těsně před VACUUM INTO)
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

**Kontrola obnovitelnosti (rozhodl autor 19. 12. 2026, doplní Z3a):** nad snímkem proběhne i validátor obnovy (`43` kap. 2.7). Nález zálohu **nezastaví**, jen se ukáže jako varování „Záloha se vytvořila, ale při obnově by mohla být odmítnuta. Pošlete log podpoře.“ První vydání Z1 na to nečeká.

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

**Výsledek (autor, 19. 12. 2026):** testovací záloha z emulátoru (Android 12, PLAYGROUND, `aplikace=100`, `schema=1`) otevřená na počítači: `db_sha256` souhlasí, `integrity_check` ok, 39 tržeb, poslední číslo 2600000039, vše podle očekávání. Stejná kontrola ostré zálohy z telefonu zbývá po vydání 0.2.0.

### 4.3 Zpětná kontrola v aplikaci

| Cesta | Co aplikace udělá | Text |
|---|---|---|
| **Uložit** | přečte soubor zpět a porovná SHA-256 | „Soubor zkontrolován: úložiště vrátilo shodný obsah. Jestli se nahrál do cloudu, aplikace nepozná.“ |
| **Sdílet / e-mail** | o cíli nic neví | „Záloha předána ke sdílení. Aplikace neví, jestli dorazila.“ Pak karta „Dorazila záloha tam, kam jste ji poslali?“ [Ano] / [Ne] |

**Poslední záloha** se zapíše do existující tabulky `nastaveni`, klíč `zaloha.posledni` = `1;<čas snímku>;<otisk>;<max id tržby>;<zkontrolovano|sdileno>`. Neplatná hodnota = žádná. Z2 klíč nepřenáší.

## 5. Navazující části Z2 a Z3 (návrh `43`)

| Část | Co řeší |
|---|---|
| **Z2 doslání** | neodeslané tržby (`CEKA`) ze souboru zálohy **i z odložené poškozené DB** (O14) jedním mechanismem, aktuální DB se nenahrazuje. Pro telefon, na kterém se už prodává |
| **Z3 celá obnova** | záloha se stane evidencí na telefonu **bez tržeb**: historie, nastavení, předvolby i fronta; nové Z a nový import certifikátu |

Záloha frontu nezastavuje a obsahuje i `CEKA` a případný běžící pokus. Samotné vytvoření nic neriskuje. Opakované odeslání, `prvni_zaslani`, běžící pokusy a nové číslo zařízení řeší `43`. **Formát v1 (kap. 2) pro obě části stačí.**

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

Text „Obnova zatím není v aplikaci“ zůstává, dokud nevyjde **Z3** (i po vydání Z2).

**Nabídka po uzávěrce:** na Detailu právě uložené uzávěrky (`DetailUzaverky(nova = true)`, `uzaverka/DetailUzaverkyObsah.kt`) karta pod pruhem „Uzávěrka uložena“:

```
│ Zálohovat teď?  Poslední záloha: 12. 12., od té doby 214 tržeb. │
│ [ Uložit ]   [ Poslat ]   [ Teď ne ]                            │
```

- Stejný příkaz `Zaloha`, upozornění i výsledky jako na kartě Export dat; ViewModel detailu má vlastní instanci `TokUlozeni`.
- **Nic neblokuje:** uzávěrka je už uložená, chyba zálohy ji nemění. „Teď ne“ kartu zavře jen na této obrazovce.
- V dřívějších uzávěrkách (`nova = false`), v `JEN_OVERENI` a na iOS se nezobrazí.

### 6.2 Upozornění (před každým uložením i sdílením, fokus „Zrušit“)

> **Záloha není šifrovaná.** Obsahuje EIČ (u fyzické osoby často rodné číslo), jméno, adresu, číslo účtu a tržby s položkami. Kdo soubor získá, přečte ho. Ukládejte a posílejte ho jen tam, kam nemají přístup cizí lidé.
> **Klíč certifikátu v záloze není.** Na novém telefonu budete potřebovat `.p12` s heslem, nebo nový certifikát.
> **Soubor ve složce Stažené zůstává v telefonu** – při ztrátě telefonu přijdete i o zálohu.
> [Zrušit] [Pokračovat]

### 6.3 Stavy a chyby

- Smrt procesu při výběru umístění → vytvoří se nová záloha; při zápisu nebo kontrole → `PRERUSENO` (`40` kap. 4.2).
- Do `SavedStateHandle` jen čas, otisk a max id, nikdy URI ani bajty.
- Funguje i při zastavené frontě, neplatném certifikátu nebo nevěrohodném čase.
- **PLAYGROUND:** pruh prostředí a `TEST` v názvu. Kromě nabídky po uzávěrce ([Q 2]) aplikace na zálohu neupozorňuje.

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
| **Allowlisty proti `40` [Q 4]** | Pravidla Z12/Z12b, M9 ani jejich samotesty se nemění: stejný soubor `SouboryExportuAndroid.kt`, stejná cesta `export-csv/`. **Mění se, co povolenou cestou prochází.** Souhlas platil pro CSV; teď tudy půjde i ZIP s celou DB (navíc IBAN, jméno, adresa, audit). **Schválením tohoto návrhu 19. 12. 2026 autor souhlas rozšířil.** Upraví se jen popis: komentář ve `filekit_file_paths.xml`, hlavička `kontrola-sql.pl`, `docs/11` |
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
2. **Commit `shared` (po sloučení EX1a):** příkaz `Zaloha`, vzor názvu, karta, nabídka po uzávěrce, texty, úklid při startu, `PRIVACY.md`, `docs/11`, `.gitignore`, hook.

### 8.3 Testy (navíc ke kap. 4.1)

- **JVM / common:** manifest (neznámá verze a klíč, všechny `trezor_stav`); limity a přesné dvě položky; souběh s prodejem a frontou; neshoda `otiskObsahu`; selhání v každém kroku → snímek smazaný; zavření DB během zálohy; `uklid()` nesmaže rozdělaný snímek; log bez citlivých hodnot.
- **Android (emulátor, API 31 a aktuální):** snímek nad běžící instancí; žádné `-wal`/`-shm`; porušený cizí klíč; doba a paměť; uložení a čtení přes testovací provider; sdílení (MIME, oprávnění); úklid `.zip` a `.tmp`.
- **VM:** všechny větve výsledku, smrt procesu, karta po sdílení, odložené DB; nabídka jen u nové uzávěrky, „Teď ne“, chyba zálohy nemění uzávěrku.
- **Přejímka (autor):** aktualizace bez odinstalace, záloha na Disk nebo e-mailem, kontrola na počítači podle kap. 4.2.

### 8.4 Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | **Ztráta telefonu před Z2 a Z3:** data jsou jen v souboru a aplikace z nich nic neodešle ani nenačte | ostrý provoz začne až po Z3 ([Q 1]); riziko tak zbývá jen pro zkušební tržby |
| R2 | Tržby vzniklé po poslední záloze jsou při ztrátě telefonu ztracené vždy | nabídka po každé uzávěrce ([Q 2]), počet tržeb od poslední zálohy |
| R3 | Uživatel nechá zálohu v telefonu | texty kap. 6.2 a 4.3 |
| R4 | `VACUUM INTO` zdrží prodej | měření, „Připravuji zálohu…“ |
| R5 | Formát v1 je po vydání závazný | verze, limity, golden vzorek manifestu |

### 8.5 Agenti

`koder` sonnet · `designer` (karta, texty) · **`tester` opus** · `oponent` · **`bezpecak` povinně** · `kontrolor-eet` u Z1 jen texty · `dokumentarista`.

## 9. Rozhodnutí autora (19. 12. 2026)

| Otázka | Rozhodnutí | Nezvolené varianty |
|---|---|---|
| **[Q 1]** Co musí být hotové před ostrým provozem | **C: celá obnova (Z3)**, i za cenu termínu 1. 1. 2027 | A jen vytvoření zálohy (doporučené); B záloha a doslání |
| **[Q 2]** Připomínat zálohu | **B: nabídka po každé uzávěrce už v Z1** | A jen údaj o poslední záloze (doporučené); C nepřipomínat |
| **O14** a doslání ze zálohy | **společným mechanismem (Z2), hned po Z3**; ostrý provoz na ně nečeká | před ostrým provozem |

### Co blokuje ostrý provoz

1. UZ1, EX1a a Z1 (verze 0.2.0).
2. Jedna ostrá záloha z telefonu zkontrolovaná na počítači (kap. 4.2; testovací prošla 19. 12. 2026).
3. Z3: celá obnova, vyzkoušená na jiném zařízení ze skutečné zálohy (`43`).

Neblokuje: Z2 (doslání ze zálohy i z odložené DB, O14; přijde hned po Z3), iOS, šifrování, EX1b.
