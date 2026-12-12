# 16 – Návrh modulu `core`: datový model, fronta EET, číselná řada

Stav 12. 12. 2026. **Návrh (architekt) k posouzení** (oponent, bezpecak, kontrolor-eet) a ke schválení autorem. Ukázky SQL a Kotlinu jsou návrh, ne hotový kód: syntaxi ověří implementace proti zvolenému dialektu SQLDelight.

Závazný rámec: `CLAUDE.md` (Rozhodnutí, EET – pravidla), `13` (body 3, 6, 7, 11, 12, 23, 24). Zdroje: `06` kap. 5, 6, 10, 11, 12.1; `01` kap. 3, 5, 6; `03` kap. 1.3, 2.3, 3.3, 6; `04` kap. 6.1; `02` kap. 1.3 a 2.

---

## 1. Kontext a cíle

`core` je doména a data bez UI (`13`, bod 6). Cíle seřazené podle priority:

1. **Žádná tržba se neztratí** (`06` kap. 3 bod 4, kap. 11): tržba je trvale zapsaná v DB dřív, než odejde první bajt.
2. **`<v4:Data>` je od vzniku tržby neměnné.** Opakování mění jen hlavičku (`01` kap. 3, `03` kap. 3.3).
3. **Tržba nikdy neodejde do jiného prostředí**, než ve kterém vznikla (`13` bod 3).
4. **Opakovat jen bez POK.** Potvrzená tržba se už nikdy neposílá (`03` kap. 1.3 `prvni_zaslani`, PP str. 5).
5. **Číselná řada** je unikátní a logická a mezery jsou dohledatelné (`03` kap. 1.3 `porad_cis`, PP str. 10).
6. **Invarianty hlídá DB** (CHECK, UNIQUE, triggery), ne jen kód. Dají se tak testovat na JVM a chrání i před chybou v budoucí verzi aplikace.

**Mimo rozsah:** UI a ViewModely, tisk, renderer účtenky, formát zálohy a exportu (fáze 4; zde jen dopady na schéma), implementace WorkManager a BGTaskScheduler (fáze 3, v `shared`).

---

## 2. Rozsah fáze 2 a 3, pořadí PR

| Fáze | Obsah |
|---|---|
| **2** (`12` ř. 28) | modul `core`, Gradle, SQLDelight, drivery, `DriverFactory` s pragmami; **celé schéma v1** podle kap. 4 (tabulky, CHECK, triggery, indexy, základní dotazy); `1.db` + `verifyMigrations` v CI; harness testu upgradu; DB testy invariantů na JVM; smoke test driveru na iOS simulátoru |
| **3** (`12` ř. 38–45) | opravy v `eet` (kap. 10); číselná řada a `ProdejService` (hotově, QR, storno); fronta EET (automat, klasifikace, backoff, lhůty, souběh, obnova po pádu); rozhraní práce na pozadí + implementace v `shared`; hlídání času; `StavFronty`; dotazy uzávěrky |

`12` má schéma SQLDelight ve fázi 3 (ř. 40) a zároveň „první schéma `.sq`“ ve fázi 2 (ř. 28). Návrh: **celé schéma v1 už ve fázi 2** (R12), ve fázi 3 jen logika a dotazy. Úpravu `12` provede po schválení dokumentarista.

**Pořadí PR** (jeden úkol = jedna větev, `15`):

| # | Větev | Obsah | Fáze |
|---|---|---|---|
| 1 | `feat/core-modul` | modul, Gradle, drivery, pragmy, `db_info` + `PRAGMA` testy, CI (`:core:jvmTest`, `:core:iosSimulatorArm64Test`) | 2 |
| 2 | `feat/core-schema-v1` | schéma v1, triggery, `1.db`, `verifyMigrations` v CI, testy invariantů, harness upgradu | 2 |
| 3 | `fix/eet-odpoved` | E1–E6 z kap. 10 (párování `uuid_zpravy`, neplatný POK, `dat_prij`, HTTP status, rozdělení `priprav`/`odesli`, transport bez retry a HTTP/1.1) | 3 |
| 4 | `feat/eet-x509` | E7: parsování DER certifikátu v `commonMain` (`notAfter`, otisk, CN) | 3 |
| 5 | `feat/core-prodej` | číselná řada, `ProdejService` (hotově, QR rezervace, storno), audit | 3 |
| 6 | `feat/core-fronta` | fronta EET (kap. 5), `StavFronty`, testy automatu | 3 |
| 7 | `feat/shared-pozadi` | `PlanovacOdesilani` a `Konektivita` pro Android (WorkManager + síťový callback) a iOS (popředí, start, BGTaskScheduler) | 3 |
| 8 | `feat/core-uzaverka-cas` | dotazy uzávěrky, hlídání času proti `dat_prij` | 3 |

PR 3 a 4 jsou změny v `eet`, proto plný postup včetně `kontrolor-eet` a `bezpecak`.

---

## 3. Struktura modulu

### 3.1 Gradle

- Cíle jako `eet`: `androidLibrary` (namespace `cz.ok3nko.pokladna.core`), `iosArm64`, `iosSimulatorArm64`, `jvm`.
- Závislosti:
  - `commonMain`: `api(project(":eet"))`, `app.cash.sqldelight:runtime`, `coroutines-extensions`, `kotlinx-coroutines-core`, Kermit;
  - `androidMain`: `android-driver`; `iosMain`: `native-driver`; `jvmMain`/`jvmTest`: `sqlite-driver`;
  - `commonTest`: `kotlin("test")`, `kotlinx-coroutines-test`, `ktor-client-mock`.
- **Bez Compose a bez Koinu** (`13` bod 7): skládání ručně přes konstruktory, Koin obalí `PokladnaCore` až v `shared`.
- Generuje se **synchronní** API. Drivery na Androidu i iOS jsou synchronní, přístup k DB jde přes jeden zapisovací dispatcher (`Dispatchers.IO.limitedParallelism(1)`).

```kotlin
sqldelight {
    databases {
        create("PokladnaDb") {
            packageName.set("cz.ok3nko.pokladna.core.db")
            // Android 12 (minSdk 31) má systémové SQLite 3.32 → dialekt nejvýš 3.30 (ověřit název artefaktu v 2.4.x)
            dialect("app.cash.sqldelight:sqlite-3-30-dialect:<verze>")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations.set(true)
            deriveSchemaFromMigrations.set(false)   // pravdou jsou .sq, viz R11
        }
    }
}
```

**Dialekt:** JVM driver (sqlite-jdbc) má novější SQLite než Android 12. Dialekt 3.30 zakáže už při kompilaci konstrukce, které na zařízení nefungují: `RETURNING` (3.35), `STRICT` (3.37) a `DROP COLUMN` (3.35). Funguje UPSERT (3.24), částečné indexy, `printf`, triggery a `VACUUM INTO` (3.27).

### 3.2 Balíčky

| Balíček | Obsah |
|---|---|
| `core.db` | generovaná `PokladnaDb`, `DriverFactory` (expect/actual), pragmy, kontrola verze a prostředí při otevření, adaptéry výčtů |
| `core.model` | `TrzbaId`, `Halere` (value class), `TypTrzby`, `StavEet`, `StavPokusu`, `StavCisla`, `Spoustec`, `StavFronty`, `Blokace` |
| `core.konfigurace` | `KonfiguraceRepository` (prodejce, pokladna, nastavení, certifikáty – metadata) |
| `core.rada` | `CiselnaRada` (přidělení, rezervace, propadnutí, obnova) |
| `core.prodej` | `ProdejService` (hotově, QR, storno), sestavení `TrzbaData` a serializace `Data` |
| `core.fronta` | `EetFronta`, `Klasifikace`, `BackoffPolitika`, `Lhuty`, `PolitikaProstredi` |
| `core.historie` | `HistorieRepository` (stránkování, detail, pokusy, varování) |
| `core.uzaverka` | `UzaverkaService` |
| `core.uctenka` | model účtenky (data pro renderer v `shared`), evidence `vydana_uctenka` |
| `core.audit` | `Udalosti` (zápis do `udalost`, bez citlivých dat) |
| `core.platform` | rozhraní, která implementuje `shared` (kap. 3.4) |

### 3.3 Veřejné API pro `shared`

```kotlin
/** Kompozice jedné databáze = jednoho prostředí. Instance je vázaná na prostředí z db_info. */
class PokladnaCore(
    driver: SqlDriver,
    ocekavaneProstredi: EetEnvironment,      // při nesouladu s db_info.prostredi výjimka
    hodiny: Hodiny,
    certifikaty: CertifikatProvider,
    odesilacFactory: EetOdesilacFactory,
    planovac: PlanovacOdesilani,
    politika: PolitikaProstredi,
    log: co.touchlab.kermit.Logger,
    scope: CoroutineScope,                   // aplikační scope (shared)
) {
    val prostredi: EetEnvironment
    val prodej: ProdejService
    val fronta: EetFronta
    val historie: HistorieRepository
    val konfigurace: KonfiguraceRepository
    val uzaverky: UzaverkaService
    val uctenky: UctenkaService
    suspend fun poStartu()                   // obnova po pádu (kap. 5.6), pak fronta.zpracuj(START)
}

interface ProdejService {
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): TrzbaId
    suspend fun rezervujQr(): RezervaceQr                          // porad_cis = VS (kap. 6)
    suspend fun zaplacenoQr(porad: String, polozky: List<NovaPolozka>, celkem: Halere, castHotove: Halere = Halere(0)): TrzbaId
    suspend fun zrusQr(porad: String)
    suspend fun storno(puvodni: TrzbaId, castka: Halere /* kladná, uloží se záporně */, zpusob: ZpusobVraceni): TrzbaId
}

interface EetFronta {
    val stav: StateFlow<StavFronty>
    fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby>
    suspend fun zpracuj(spoustec: Spoustec, limit: Duration? = null): VysledekDavky
    suspend fun znovuZaradit(id: TrzbaId)     // ODMITNUTA → CEKA po zásahu uživatele (audit)
}
```

`ProdejService` po commitu tržby sám spustí první pokus v `scope`. UI nečeká (`06` kap. 3 bod 3) a stav sleduje přes `stavTrzby`.

### 3.4 Platformní rozhraní (implementuje `shared`)

```kotlin
interface Hodiny { fun ted(): Long /* epoch s */; fun monotonicMs(): Long }

/** Klíč je v AndroidKeyStore / Keychain; core vidí jen signer a metadata. */
interface CertifikatProvider { fun aktivni(): AktivniCertifikat? }
class AktivniCertifikat(val id: Long, val signer: EetSigner, val platnyDo: Long, val otiskSha256: String)

/** Obal nad EetClient; ve testech fake. Rozdělení priprav/odesli viz E5. */
interface EetOdesilac {
    val prostredi: EetEnvironment
    fun priprav(hlavicka: TrzbaHlavicka, dataElement: String): SignedMessage   // podpis, bez sítě
    suspend fun odesli(zprava: SignedMessage, timeoutMs: Long): OdeslaniVysledek
}
fun interface EetOdesilacFactory { fun vytvor(prostredi: EetEnvironment, signer: EetSigner): EetOdesilac }

/** Fáze 3: Android WorkManager (constraint NETWORK) + síťový callback; iOS BGTaskScheduler (bez záruky). */
interface PlanovacOdesilani {
    fun naplanuj(nejdrive: Duration)          // jednorázový běh fronta.zpracuj(PLAN/POZADI)
    fun naplanujUpozorneni(cas: Long)         // lokální notifikace „24 h bez POK“
}
interface Konektivita { val dostupna: Flow<Boolean> }   // přechod false→true = spouštěč SIT

data class PolitikaProstredi(val povolena: Set<EetEnvironment>)   // z typu buildu, kap. 7
```

---

## 4. Datový model a schéma v1

### 4.1 Mapování `06` kap. 12.1 na tabulky

| Entita (12.1) | Tabulka | Poznámka |
|---|---|---|
| `Prodejce` | `prodejce` (1 řádek) | údaje pro účtenku, IBAN pro QR. EIČ je v `pokladna`. |
| `Pokladna` | `pokladna` (1 řádek) | `eic_popl`, `id_jednotky`, `id_pokl`, číslo zařízení Z, mezní doba odezvy. Prostředí je v `db_info` (R1). |
| `Certifikat` | `certifikat` | alias v úložišti klíčů, subject, platnost, otisk, veřejný DER. **Klíč nikdy.** |
| `Trzba` | `trzba` | VS = `porad_cis` (bez samostatného sloupce). Varování jsou u pokusu. Odkaz na storno vede směrem storno → původní. |
| `Polozka` | `polozka` | `ext_*` až v2 migrací (R16) |
| `PokusOdeslani` | `pokus_odeslani` + `varovani` | |
| `VydanaUctenka` | `vydana_uctenka` | e-mail zákazníka se neukládá (`06` kap. 9) |
| `Uzaverka` | `uzaverka` | snímek součtů (neměnný doklad) |
| `CiselnaRada` | `ciselna_rada` + `cislo_dokladu` | `cislo_dokladu` eviduje každé přidělené číslo včetně propadlých (`06` kap. 6) |
| – (nastavení) | `nastaveni` | klíč–hodnota jen pro UI preference |
| – (vyplývá z F-01) | `predvolba` | rychlé předvolby položek |
| – (vyplývá z PP str. 10) | `udalost` | audit pro prokázání řady a zásahů (obnova, změna EJ, propadlá čísla, odchylka času) |
| – (R1) | `db_info` | prostředí DB (neměnné), UUID instalace |

### 4.2 Konvence

- Částky jsou `INTEGER` v haléřích, časy `INTEGER` v sekundách od epochy (UTC). Text pro EET vzniká jen v `eet` (`EetFormat`, `PragueTime`).
- Výčty jsou `TEXT` s `CHECK (x IN (…))` a v Kotlinu se mapují přes `EnumColumnAdapter`. Je to čitelné v záloze i při ladění.
- Booleany jsou `INTEGER` 0/1 s CHECK.
- `INTEGER PRIMARY KEY AUTOINCREMENT` u tabulek, na které se odkazuje z exportu nebo zálohy: id se po ručním smazání starého roku nesmí znovu použít.
- Názvy jsou česky bez diakritiky a odpovídají `12.1`. `do` je klíčové slovo SQLite, proto `cas_od`/`cas_do`.
- Pragmy při každém otevření: `foreign_keys=ON`, `journal_mode=WAL`, **`synchronous=FULL`** (R15). Při otevření se ověří `PRAGMA foreign_keys = 1` a `user_version` ≤ verze schématu v kódu. Novější DB (záloha z novější verze aplikace) se odmítne.
  - Android: `AndroidSqliteDriver.Callback.onConfigure/onOpen`;
  - iOS: `NativeSqliteDriver(onConfiguration = { it.copy(extendedConfig = Extended(foreignKeyConstraints = true, synchronousFlag = FULL)) })`;
  - JVM: `Properties` (`foreign_keys`, `synchronous`).

### 4.3 DDL (soubory `core/src/commonMain/sqldelight/cz/ok3nko/pokladna/core/db/*.sq`)

**`DbInfo.sq`**

```sql
CREATE TABLE db_info (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  prostredi TEXT NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  instalace TEXT NOT NULL,                 -- UUID instalace; po obnově zálohy nové
  vytvoreno INTEGER NOT NULL
);

CREATE TRIGGER db_info_prostredi_nemenne BEFORE UPDATE OF prostredi ON db_info
BEGIN SELECT RAISE(ABORT, 'prostredi databaze je nemenne'); END;
```

**`Konfigurace.sq`**

```sql
CREATE TABLE prodejce (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  jmeno TEXT NOT NULL,
  ico TEXT CHECK (ico IS NULL OR (length(ico) = 8 AND ico NOT GLOB '*[^0-9]*')),
  adresa TEXT NOT NULL,
  provozovna TEXT,
  text_paticka TEXT,
  vychozi_popis TEXT,                      -- výchozí popis sortimentu (06 kap. 5.3)
  iban TEXT,
  qr_zprava TEXT,
  zmeneno INTEGER NOT NULL
);

CREATE TABLE pokladna (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  eic_popl TEXT NOT NULL CHECK (substr(eic_popl, 1, 2) = 'CZ' AND length(eic_popl) BETWEEN 10 AND 12),
  id_jednotky INTEGER NOT NULL CHECK (id_jednotky BETWEEN 1 AND 999999999),
  id_pokl TEXT NOT NULL CHECK (length(id_pokl) BETWEEN 1 AND 20),
  cislo_zarizeni INTEGER NOT NULL CHECK (cislo_zarizeni BETWEEN 0 AND 9),
  mezni_doba_ms INTEGER NOT NULL CHECK (mezni_doba_ms >= 2000),     -- § 19 ZoET
  zmeneno INTEGER NOT NULL
);

-- Z = 0 jen v DB playgroundu, 1–9 jen v produkci (R8). Totéž jako BEFORE UPDATE OF cislo_zarizeni.
CREATE TRIGGER pokladna_z_prostredi BEFORE INSERT ON pokladna
WHEN (NEW.cislo_zarizeni = 0) != ((SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND')
BEGIN SELECT RAISE(ABORT, 'cislo zarizeni neodpovida prostredi'); END;

CREATE TABLE nastaveni (
  klic TEXT NOT NULL PRIMARY KEY,
  hodnota TEXT NOT NULL
);
```

Přesnou validaci EIČ a `id_pokl` dělá `EetValidation` (regexy z XSD). CHECK v DB je jen hrubá pojistka. **PIN se v DB neukládá** (R14).

**`Certifikat.sq`**

```sql
CREATE TABLE certifikat (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  alias TEXT NOT NULL UNIQUE,              -- AndroidKeyStore / Keychain
  der BLOB NOT NULL,                       -- veřejný certifikát (pro BinarySecurityToken a parsování)
  subjekt TEXT NOT NULL,
  eic TEXT,
  platny_od INTEGER NOT NULL,
  platny_do INTEGER NOT NULL,
  otisk_sha256 TEXT NOT NULL UNIQUE,
  importovan INTEGER NOT NULL,
  aktivni INTEGER NOT NULL DEFAULT 0 CHECK (aktivni IN (0, 1)),
  CHECK (platny_do > platny_od)
);
CREATE UNIQUE INDEX certifikat_jeden_aktivni ON certifikat (aktivni) WHERE aktivni = 1;
```

**`CiselnaRada.sq`**

```sql
CREATE TABLE ciselna_rada (
  rok INTEGER NOT NULL CHECK (rok BETWEEN 2026 AND 2099),
  zarizeni INTEGER NOT NULL CHECK (zarizeni BETWEEN 0 AND 9),
  posledni INTEGER NOT NULL CHECK (posledni BETWEEN 0 AND 9999999),
  PRIMARY KEY (rok, zarizeni)
);

CREATE TABLE cislo_dokladu (
  porad_cis TEXT NOT NULL PRIMARY KEY,
  rok INTEGER NOT NULL,
  zarizeni INTEGER NOT NULL,
  poradi INTEGER NOT NULL CHECK (poradi >= 1),
  ucel TEXT NOT NULL CHECK (ucel IN ('HOTOVE', 'QR', 'STORNO')),
  stav TEXT NOT NULL CHECK (stav IN ('REZERVOVANO', 'POUZITO', 'PROPADLO')),
  pridelen INTEGER NOT NULL,
  uzavren INTEGER,
  duvod_propadnuti TEXT CHECK (duvod_propadnuti IN ('ZRUSENO', 'NEDOKONCENO', 'OBNOVA_ZALOHY')),
  UNIQUE (rok, zarizeni, poradi),
  FOREIGN KEY (rok, zarizeni) REFERENCES ciselna_rada (rok, zarizeni),
  CHECK (porad_cis = printf('%02d%d%07d', rok % 100, zarizeni, poradi)),
  CHECK ((stav = 'REZERVOVANO') = (uzavren IS NULL)),
  CHECK ((stav = 'PROPADLO') = (duvod_propadnuti IS NOT NULL))
);
-- nejvýš jedna otevřená QR rezervace (R10)
CREATE UNIQUE INDEX cislo_jedna_rezervace ON cislo_dokladu (stav) WHERE stav = 'REZERVOVANO';

CREATE TRIGGER cislo_konecny_stav BEFORE UPDATE ON cislo_dokladu
WHEN OLD.stav != 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'cislo dokladu je uzavrene'); END;

CREATE TRIGGER cislo_nemazat BEFORE DELETE ON cislo_dokladu
WHEN OLD.rok >= CAST(strftime('%Y', 'now') AS INTEGER)
BEGIN SELECT RAISE(ABORT, 'cisla aktualniho roku nelze mazat'); END;
```

**`Trzba.sq`**

```sql
CREATE TABLE trzba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  prostredi TEXT NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  typ TEXT NOT NULL CHECK (typ IN ('PRODEJ', 'STORNO')),
  porad_cis TEXT NOT NULL UNIQUE REFERENCES cislo_dokladu (porad_cis),
  -- kopie hodnot z <v4:Data> pro dotazy; autoritativní je data_xml
  eic_popl TEXT NOT NULL,
  id_jednotky INTEGER NOT NULL,
  id_pokl TEXT NOT NULL,
  dat_trzby INTEGER NOT NULL,
  celk_trzba INTEGER NOT NULL CHECK (abs(celk_trzba) < 10000000000),
  -- lokální rozpad způsobu platby (FS ho nedostává, 06 kap. 5.2 bod 4)
  castka_hotove INTEGER NOT NULL,
  castka_qr INTEGER NOT NULL,
  data_xml TEXT NOT NULL CHECK (substr(data_xml, 1, 9) = '<v4:Data ' AND length(data_xml) <= 2048),
  puvodni_trzba_id INTEGER REFERENCES trzba (id),
  stav_eet TEXT NOT NULL DEFAULT 'CEKA' CHECK (stav_eet IN ('CEKA', 'POTVRZENA', 'ODMITNUTA')),
  pok TEXT,
  dat_prij INTEGER,
  dalsi_pokus_po INTEGER,                  -- backoff konkrétní tržby (kap. 5.7)
  vytvoreno INTEGER NOT NULL,
  CHECK (castka_hotove + castka_qr = celk_trzba),
  CHECK (
    (typ = 'PRODEJ' AND celk_trzba > 0 AND castka_hotove >= 0 AND castka_qr >= 0 AND puvodni_trzba_id IS NULL)
    OR (typ = 'STORNO' AND celk_trzba < 0 AND castka_hotove <= 0 AND castka_qr <= 0 AND puvodni_trzba_id IS NOT NULL)
  ),
  CHECK ((stav_eet = 'POTVRZENA') = (pok IS NOT NULL)),
  CHECK (pok IS NULL OR (length(pok) = 39 AND dat_prij IS NOT NULL))
);

CREATE INDEX trzba_fronta ON trzba (dat_trzby, id) WHERE stav_eet != 'POTVRZENA';
CREATE INDEX trzba_cas ON trzba (dat_trzby, id);
CREATE INDEX trzba_storna ON trzba (puvodni_trzba_id) WHERE puvodni_trzba_id IS NOT NULL;

-- R1: tržba patří prostředí své DB
CREATE TRIGGER trzba_prostredi BEFORE INSERT ON trzba
WHEN NEW.prostredi IS NOT (SELECT prostredi FROM db_info WHERE id = 1)
BEGIN SELECT RAISE(ABORT, 'prostredi trzby neodpovida databazi'); END;

-- Data a identita tržby jsou neměnné (CLAUDE.md, EET – pravidla). castka_hotove/qr jdou opravit (lokální údaj, audit).
CREATE TRIGGER trzba_data_nemenna
BEFORE UPDATE OF prostredi, typ, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, celk_trzba,
                 data_xml, puvodni_trzba_id, vytvoreno ON trzba
BEGIN SELECT RAISE(ABORT, 'data trzby jsou nemenna'); END;

-- Potvrzená tržba je konečná: už se neposílá a POK se nepřepisuje.
CREATE TRIGGER trzba_potvrzena_konecna BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN OLD.stav_eet = 'POTVRZENA'
BEGIN SELECT RAISE(ABORT, 'potvrzena trzba je konecna'); END;

-- 13 bod 23: nepotvrzené tržby se nikdy nemažou.
CREATE TRIGGER trzba_mazani BEFORE DELETE ON trzba WHEN OLD.stav_eet != 'POTVRZENA'
BEGIN SELECT RAISE(ABORT, 'nepotvrzenou trzbu nelze smazat'); END;

-- Storno jen k prodeji a v součtu nejvýš do výše prodeje (částečná storna povolena).
CREATE TRIGGER trzba_storno BEFORE INSERT ON trzba WHEN NEW.typ = 'STORNO'
BEGIN
  SELECT RAISE(ABORT, 'storno musi odkazovat na prodej')
  WHERE (SELECT typ FROM trzba WHERE id = NEW.puvodni_trzba_id) IS NOT 'PRODEJ';
  SELECT RAISE(ABORT, 'storno prevysuje puvodni trzbu')
  WHERE (SELECT celk_trzba FROM trzba WHERE id = NEW.puvodni_trzba_id)
      + (SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id = NEW.puvodni_trzba_id)
      + NEW.celk_trzba < 0;
END;
```

**`Polozka.sq`, `Predvolba.sq`**

```sql
CREATE TABLE predvolba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100),
  cena INTEGER NOT NULL CHECK (cena > 0),
  poradi INTEGER NOT NULL,
  aktivni INTEGER NOT NULL DEFAULT 1 CHECK (aktivni IN (0, 1))
);

CREATE TABLE polozka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100),
  mnozstvi_tisicin INTEGER NOT NULL CHECK (mnozstvi_tisicin != 0),   -- 1 ks = 1000 (R16)
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,            -- uloženo, ne dopočítáváno (zaokrouhlení při prodeji)
  predvolba_id INTEGER REFERENCES predvolba (id) ON DELETE SET NULL,
  UNIQUE (trzba_id, poradi)
);
CREATE TRIGGER polozka_nemenna BEFORE UPDATE OF trzba_id, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem ON polozka
BEGIN SELECT RAISE(ABORT, 'polozky jsou nemenne'); END;
```

Součet položek se může lišit od `celk_trzba` (zaokrouhlení hotovosti, „nechte si drobné“, `03` kap. 1.3 `celk_trzba`). Rozdíl se dopočítává a na účtence se ukáže jako zaokrouhlení.

**`Pokus.sq`**

```sql
CREATE TABLE pokus_odeslani (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  uuid_zpravy TEXT NOT NULL UNIQUE CHECK (length(uuid_zpravy) = 36),
  prvni_zaslani INTEGER NOT NULL CHECK (prvni_zaslani IN (0, 1)),
  dat_odesl INTEGER NOT NULL,
  spoustec TEXT NOT NULL CHECK (spoustec IN ('PRODEJ', 'SIT', 'START', 'POPREDI', 'RUCNE', 'PLAN', 'POZADI', 'UZAVERKA')),
  certifikat_id INTEGER REFERENCES certifikat (id),
  stav TEXT NOT NULL CHECK (stav IN ('PROBIHA', 'PRIJATO', 'DOCASNA_CHYBA', 'NEDORUCENO',
                                     'NEPLATNA_ODPOVED', 'ODMITNUTO', 'PRERUSENO', 'LOKALNI_CHYBA')),
  kod_chyby INTEGER,
  text TEXT CHECK (text IS NULL OR length(text) <= 500),   -- text FS nebo důvod; bez citlivých dat
  pok TEXT,
  dat_prij INTEGER,
  test INTEGER CHECK (test IN (0, 1)),
  http_status INTEGER,
  transaction_id TEXT CHECK (transaction_id IS NULL OR length(transaction_id) <= 64),
  trvani_ms INTEGER,
  velikost_b INTEGER,
  odchylka_casu_s INTEGER,                 -- dat_prij − odhad času odeslání (kap. 5.12)
  ukonceno INTEGER,
  CHECK ((stav = 'PROBIHA') = (ukonceno IS NULL)),
  CHECK ((stav = 'PRIJATO') = (pok IS NOT NULL))
);

-- souběh: nejvýš jeden běžící pokus na tržbu (kap. 5.5)
CREATE UNIQUE INDEX pokus_jeden_bezici ON pokus_odeslani (trzba_id) WHERE stav = 'PROBIHA';
-- prvni_zaslani=true nejvýš jednou na tržbu; LOKALNI_CHYBA nic neodeslala, nepočítá se
CREATE UNIQUE INDEX pokus_jeden_prvni ON pokus_odeslani (trzba_id)
  WHERE prvni_zaslani = 1 AND stav != 'LOKALNI_CHYBA';
CREATE INDEX pokus_trzba ON pokus_odeslani (trzba_id, id);

CREATE TRIGGER pokus_konecny BEFORE UPDATE ON pokus_odeslani WHEN OLD.stav != 'PROBIHA'
BEGIN SELECT RAISE(ABORT, 'ukonceny pokus je nemenny'); END;

CREATE TABLE varovani (
  pokus_id INTEGER NOT NULL REFERENCES pokus_odeslani (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  kod INTEGER NOT NULL,
  text TEXT NOT NULL,
  PRIMARY KEY (pokus_id, poradi)
);
```

**`Uctenka.sq`, `Uzaverka.sq`, `Udalost.sq`**

```sql
CREATE TABLE vydana_uctenka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  kanal TEXT NOT NULL CHECK (kanal IN ('TISK', 'SDILENI_PDF', 'DISPLEJ', 'EMAIL')),
  cas INTEGER NOT NULL,
  kopie INTEGER NOT NULL CHECK (kopie IN (0, 1)),
  popis_sortimentu TEXT,                   -- použitý výchozí popis (06 kap. 5.3); kopie ho převezme
  s_pok INTEGER NOT NULL CHECK (s_pok IN (0, 1))
);
CREATE INDEX vydana_uctenka_trzba ON vydana_uctenka (trzba_id);

CREATE TABLE uzaverka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  cas_od INTEGER NOT NULL UNIQUE,
  cas_do INTEGER NOT NULL,
  vytvoreno INTEGER NOT NULL,
  pocet_prodeju INTEGER NOT NULL,
  pocet_storen INTEGER NOT NULL,
  prodej_hotove INTEGER NOT NULL,
  prodej_qr INTEGER NOT NULL,
  storno_hotove INTEGER NOT NULL,          -- ≤ 0
  storno_qr INTEGER NOT NULL,              -- ≤ 0
  pocet_nepotvrzenych INTEGER NOT NULL,
  hotovost_pocatecni INTEGER,
  hotovost_koncova INTEGER,
  CHECK (cas_do > cas_od)
);

CREATE TABLE udalost (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  cas INTEGER NOT NULL,
  typ TEXT NOT NULL,                       -- ZMENA_POKLADNY, CERTIFIKAT, OBNOVA_ZALOHY, CISLO_PROPADLO,
                                           -- PRERUSENY_POKUS, ZASAH_ODMITNUTA, ODCHYLKA_CASU, NEPLATNA_ODPOVED
  detail TEXT                              -- bez hesel, klíčů, e-mailů, celého EIČ (kap. 11)
);
```

### 4.4 Dotazy (labely `.sq`)

| Soubor | Labely |
|---|---|
| `DbInfo` | `vlozit`, `nacist`, `novaInstalace` |
| `Konfigurace` | `prodejce`, `ulozitProdejce` (UPSERT), `pokladna`, `ulozitPokladnu`, `nastaveni`, `ulozitNastaveni`, `vsechnaNastaveni` |
| `Certifikat` | `vlozit`, `aktivni`, `deaktivovatVse`, `aktivovat`, `vsechny`, `podleOtisku` |
| `CiselnaRada` | `zalozitRadu` (`INSERT OR IGNORE … posledni = 0`), `zvysitRadu` (`UPDATE … SET posledni = posledni + 1 WHERE … AND posledni < 9999999`), `posledniVRade`, `vlozitCislo`, `pouzitRezervaci`, `propadnout` (obě `… WHERE stav = 'REZERVOVANO'`), `otevrenaRezervace`, `propadlaVObdobi`, `pouzitaZarizeni` |
| `Trzba` | `vlozit`, `posledniId` (`last_insert_rowid()`), `podleId`, `podlePoradCis`, `dalsiKOdeslani` (`stav_eet = 'CEKA' AND (dalsi_pokus_po IS NULL OR dalsi_pokus_po <= :ted) ORDER BY dat_trzby, id LIMIT 1`), `dalsiKOdeslaniBezBackoffu`, `potvrdit` / `neuspech` / `odmitnout` (vše `… WHERE id = ? AND stav_eet = 'CEKA'`), `znovuZaradit` (`… WHERE stav_eet = 'ODMITNUTA'`), `souhrnFronty`, `historie` (keyset `dat_trzby < :d OR (dat_trzby = :d AND id < :id)`), `stornaKTrzbe`, `opravitZpusobPlatby` |
| `Pokus` | `existujeOdeslany` (`stav != 'LOKALNI_CHYBA'`), `bezi`, `zahajit`, `vlozitLokalniChybu`, `ukoncit` (`… WHERE id = ? AND stav = 'PROBIHA'`), `prerusitBezici` (`PROBIHA → PRERUSENO`), `podleTrzby`, `vlozitVarovani`, `varovaniTrzby`, `pocetPokusu`, `posledniNeuspechy` |
| `Polozka`, `Predvolba` | `vlozit`, `podleTrzby`; `aktivni`, `ulozit`, `skryt`, `preradit` |
| `Uctenka` | `vlozit`, `pocetVydanych`, `podleTrzby` |
| `Uzaverka` | `souhrnObdobi` (SUM přes CASE, ne `FILTER`), `vlozit`, `posledni`, `seznam` |
| `Udalost` | `zapsat`, `seznam` |

Mutátory v SQLDelight 2 vracejí počet změněných řádků. Podmíněné UPDATE (`… AND stav_eet = 'CEKA'`) musí změnit přesně jeden řádek, jinak transakce skončí výjimkou. Tak se v DB vynucuje „opakovat jen bez POK“ a „nepřepsat výsledek“.

### 4.5 Zdůvodnění klíčových voleb

- **`data_xml` je autoritativní, sloupce jsou kopie** (R2). Uloží se přesně řetězec z `EetXml.dataElement(EetXml.dataAttributes(data))`. Při odeslání se nikdy nepřeserializovává: kdyby se v nové verzi aplikace změnil serializer, Data čekajících tržeb zůstanou bajtově stejná, takže FS duplicitu pozná (`01` kap. 3, jednoznačnost tržby). Shodu sloupců s `data_xml` hlídá test, za běhu se nekontroluje.
- **Stav tržby je souhrn, detail je v pokusech.** Počet pokusů a poslední chyba se dopočítávají z `pokus_odeslani`, takže nevzniká redundance, která by se mohla rozejít. `pok` a `dat_prij` jsou na tržbě kvůli CHECK a častému zobrazení.
- **Storno odkazuje na původní tržbu** (`puvodni_trzba_id`). Vazba je jen lokální, FS ji nevyžaduje (`03` kap. 2.3). Trigger hlídá, že se storno váže k prodeji a že součet storen nepřekročí původní částku. Storno nepotvrzeného prodeje je povolené: obě tržby se evidují samostatně.
- **Varování jsou u pokusu**, kde přišla. U tržby se zobrazí varování z pokusu `PRIJATO`.
- **Prostředí je v `db_info` i v `trzba.prostredi`** (R1). Trigger vynucuje shodu, takže tržba je soběstačná i v exportu a záloze.

---

## 5. Stavový automat fronty EET

### 5.1 Stavy

Tržba (`trzba.stav_eet`): stav NOVA z `01` kap. 6 se neukládá. Tržba vzniká rovnou jako `CEKA` v transakci se serializací `Data` a přidělením čísla.

```mermaid
stateDiagram-v2
  [*] --> CEKA: prodej / Zaplaceno / storno (tx: číslo POUZITO + tržba + položky)
  CEKA --> CEKA: pokus → −1/8, síť, timeout, 5xx, neplatná odpověď, přerušeno (backoff)
  CEKA --> POTVRZENA: pokus → platný POK, uuid_zpravy sedí
  CEKA --> ODMITNUTA: pokus → 2/3/4/6/7, jiný kladný kód, SOAP Fault
  ODMITNUTA --> CEKA: zásah uživatele (znovuZaradit, audit)
  POTVRZENA --> [*]
```

Pokus (`pokus_odeslani.stav`):

```mermaid
stateDiagram-v2
  [*] --> LOKALNI_CHYBA: sestavení/podpis selhal, nic neodešlo
  [*] --> PROBIHA: tx zahájení (uuid, dat_odesl, prvni_zaslani) těsně před HTTP
  PROBIHA --> PRIJATO
  PROBIHA --> DOCASNA_CHYBA
  PROBIHA --> NEDORUCENO
  PROBIHA --> NEPLATNA_ODPOVED
  PROBIHA --> ODMITNUTO
  PROBIHA --> PRERUSENO: start procesu / zrušení korutiny
```

### 5.2 Klasifikace výsledku (`01` kap. 5–6, `CLAUDE.md`)

Předpokládá opravy E1–E6 v `eet` (kap. 10).

| Výsledek | Podmínka | Pokus | Tržba | Fronta |
|---|---|---|---|---|
| `Prijato` | POK odpovídá `EetValidation.POK`, `uuid_zpravy` v odpovědi = odeslané, `test` odpovídá prostředí (PG: `true`/`-ff`; PRODUKCE: bez `test`, ne `-ff`) | `PRIJATO` + varování | `POTVRZENA` (`pok`, `dat_prij`) | reset globálního backoffu, kontrola času |
| `Prijato` nevalidní | prázdný nebo neplatný POK, jiné `uuid_zpravy`, `test=true` v produkci | `NEPLATNA_ODPOVED` | `CEKA`, backoff tržby | audit; `test=true` v produkci = kritická blokace (špatný endpoint) |
| `OverenoOk` (kód 0) u ostré zprávy | fronta nikdy neposílá `overeni` | `NEPLATNA_ODPOVED` | `CEKA` | audit, blokace (chyba v kódu) |
| `DocasnaChyba` −1, −2…−999 | | `DOCASNA_CHYBA` | `CEKA` | globální backoff (min. 1 min), **konec dávky** |
| `DocasnaChyba` 8 | | `DOCASNA_CHYBA` | `CEKA` | globální backoff, konec dávky; po 5 kódech 8 u téže tržby upozornění v UI (podezření na chybu dat), posílá se dál |
| `Nedoruceno` | timeout, síť, 5xx, tělo není XML | `NEDORUCENO` | `CEKA` | globální backoff, **konec dávky** |
| `Odmitnuto` | 2, 3, 4, 6, 7, jiný kladný kód, SOAP Fault | `ODMITNUTO` | `ODMITNUTA` | konec dávky. **4 a 6 → blokace hned** (certifikát / EIČ v konfiguraci platí pro všechny tržby). 2, 3, 7 → blokace po 2 odmítnutích stejným kódem po sobě. |
| výjimka v `priprav` | klíč nedostupný, podpis selhal, zpráva > 12 kB | `LOKALNI_CHYBA` | `CEKA` | blokace `PODPIS`, konec dávky |
| (bez pokusu) | chybí aktivní certifikát, `platny_do ≤ ted + 10 min`, prostředí nepovolené | – | `CEKA` | blokace `CERTIFIKAT` / `PROSTREDI` |

**Varování nebrání přijetí.** Uloží se a zobrazí (`03` kap. 3.3, výklad bod 5).

**Proč blokace u 4 a 6:** bez ní by jeden vadný certifikát během jedné dávky postupně „odmítl“ celou frontu. Blokované tržby zůstávají v `CEKA`, nic se neodeslalo a po zásahu (nový certifikát nebo oprava) fronta pokračuje sama.

### 5.3 Přechody a transakce

| # | Událost | Předpoklad | Zápis do DB (jedna transakce) | Po commitu |
|---|---|---|---|---|
| T1 | Prodej hotově | konfigurace kompletní, aktivní certifikát existuje (onboarding, `04` kap. 6.1 bod 8) | přidělení čísla `POUZITO` (kap. 6) → `TrzbaData` → `EetValidation.validate` → `data_xml` → INSERT `trzba` (`CEKA`) + `polozka` | spustit T4 (spouštěč `PRODEJ`) |
| T2 | QR zobrazen | žádná otevřená rezervace | přidělení čísla `REZERVOVANO` | – |
| T2a | Zaplaceno | rezervace `REZERVOVANO` | `pouzitRezervaci` (1 řádek) + INSERT `trzba` (`dat_trzby` = teď) + `polozka` | T4 |
| T2b | Zrušit | rezervace `REZERVOVANO` | `propadnout(ZRUSENO)` + `udalost` | – |
| T3 | Storno | původní je `PRODEJ`, limit součtu (trigger) | číslo `POUZITO` (účel `STORNO`) + INSERT `trzba` (`STORNO`, záporná částka, `dat_trzby` = teď, `03` kap. 2.3) | T4 |
| T4 | Zahájení pokusu | tržba `CEKA`, žádný `PROBIHA`, prostředí povolené, certifikát platný | (mimo tx: `priprav` = podpis) → tx: `prvni = !existujeOdeslany`, INSERT pokus `PROBIHA` (`uuid`, `dat_odesl`, `prvni_zaslani`, `certifikat_id`, `spoustec`) | HTTP |
| T4e | Selhání `priprav` | | INSERT pokus `LOKALNI_CHYBA` (UUID se nikdy neodeslalo) | blokace |
| T5 | Výsledek `PRIJATO` | pokus `PROBIHA` | `ukoncit` + `varovani` + `potvrdit` (`… AND stav_eet = 'CEKA'`) + případně `udalost(ODCHYLKA_CASU)` | emit `StavFronty` |
| T6 | Výsledek dočasný / nedoručeno / neplatná odpověď | | `ukoncit` + `neuspech` (`dalsi_pokus_po`) | backoff, `planovac.naplanuj` |
| T7 | Výsledek `ODMITNUTO` | | `ukoncit` + `odmitnout` | blokace podle 5.2 |
| T8 | Start procesu | | `prerusitBezici` (`PROBIHA → PRERUSENO`) + `udalost` za každý | fronta `START` |
| T9 | Zrušení korutiny během HTTP | | v `NonCancellable`: `ukoncit(PRERUSENO)` | – |
| T10 | Zásah | tržba `ODMITNUTA`, příčina odstraněna | `znovuZaradit` + `udalost(ZASAH_ODMITNUTA)` | fronta `RUCNE` |

**Pořadí T4:** podpis proběhne před zápisem `PROBIHA` (rozdělení `priprav`/`odesli`, E5). Řádek `PROBIHA` je tak „write-ahead“ záznam těsně před odesláním prvního bajtu a `LOKALNI_CHYBA` jasně znamená, že nic neodešlo.

**Pravidlo `prvni_zaslani`:** `true`, právě když pro tržbu neexistuje pokus, který mohl opustit zařízení (stav ≠ `LOKALNI_CHYBA`). `PRERUSENO` se počítá jako odeslaný. Vynucuje to i index `pokus_jeden_prvni`.

### 5.4 Algoritmus (pseudokód)

```kotlin
suspend fun zpracuj(spoustec: Spoustec, limit: Duration?): VysledekDavky = davka.withLock {
    val konec = limit?.let { hodiny.monotonicMs() + it.inWholeMilliseconds }
    while (true) {
        if (konec != null && konec - hodiny.monotonicMs() < timeoutOpakovani + REZERVA_MS) return LIMIT
        val t = (if (spoustec == RUCNE) repo.dalsiBezBackoffu() else repo.dalsiKOdeslani(hodiny.ted()))
            ?: return HOTOVO
        when (val v = odesliJednu(t, spoustec, timeoutOpakovani)) {
            is Vysledek.Prijato -> continue
            is Vysledek.NeplatnaOdpoved -> continue           // backoff jen této tržby
            is Vysledek.Odmitnuto -> return blokaceNeboKonec(v)
            is Vysledek.Docasna, is Vysledek.Nedoruceno -> { backoff.zvys(v); planovac.naplanuj(backoff.dalsi()); return CEKA_NA_SIT }
            is Vysledek.Blokovano -> return BLOKOVANO
            Vysledek.UzBezi -> continue
        }
    }
}

suspend fun odesliJednu(t: TrzbaKOdeslani, spoustec: Spoustec, timeoutMs: Long): Vysledek {
    check(t.prostredi == prostrediDb && odesilac.prostredi == prostrediDb)   // invariant, jinak výjimka + audit
    if (prostrediDb !in politika.povolena) return Blokovano(PROSTREDI)
    val cert = certifikaty.aktivni() ?: return Blokovano(BEZ_CERTIFIKATU)
    if (cert.platnyDo <= hodiny.ted() + REZERVA_PLATNOSTI_S) return Blokovano(CERT_VYPRSEL)
    val hlavicka = TrzbaHlavicka(EetFormat.newUuid(), hodiny.ted(), prvniZaslani = !repo.existujeOdeslany(t.id))
    val zprava = try { odesilac.priprav(hlavicka, t.dataXml) }                // Data beze změny
                 catch (e: Exception) { repo.lokalniChyba(t.id, hlavicka, e); return Blokovano(PODPIS) }
    val pokusId = repo.zahajit(t.id, hlavicka, cert.id, spoustec) ?: return UzBezi
    val r = try { odesilac.odesli(zprava, timeoutMs) }
            catch (e: CancellationException) { withContext(NonCancellable) { repo.prerusit(pokusId) }; throw e }
    val v = Klasifikace.vyhodnot(r, ocekavaneUuid = hlavicka.uuidZpravy, prostredi = prostrediDb)
    repo.zapsatVysledek(pokusId, t.id, v, hodiny.ted(), backoffTrzby(t))     // jedna transakce
    return v
}
```

První pokus nové tržby (T1–T3) volá `odesliJednu` přímo, bez zámku dávky. Nesmí čekat za dávkou desítek tržeb, protože zákon chce pokus „nejpozději při uskutečnění“ (`04` kap. 6.1 bod 1).

### 5.5 Souběh

- **Na tržbu nejvýš jeden běžící pokus.** Zajišťuje to kontrola `bezi` a INSERT v jedné transakci a jako pojistka unikátní částečný index `pokus_jeden_bezici`. Kdo prohraje, dostane `UzBezi` a nic neposílá.
- **Dávka běží nejvýš jedna** (`Mutex` v `EetFronta`). Spouštěče (síť, start, popředí, plán, ruční, pozadí) se slévají: běží-li dávka, další spouštěč jen nastaví příznak „po skončení projít znovu“.
- **První pokus nové tržby** běží souběžně s dávkou, ale nad jinou tržbou. Když dávka novou tržbu chytí dřív, odešle ji s `prvni_zaslani=true` (je to opravdu první pokus) a pokus z prodeje dostane `UzBezi`.
- **Procesy:** Android WorkManager běží ve stejném procesu jako aplikace (bez `RemoteWorker`). iOS má jeden proces. Stačí proto jedna instance `PokladnaCore` na DB (singleton v Koinu) a zámky v paměti. DB indexy jsou pojistka.
- **Zápisy** jdou přes jeden zapisovací dispatcher. SQLite zápisy stejně serializuje a krátké transakce zabrání `SQLITE_BUSY`.

### 5.6 Obnova po pádu a možná duplicita

- Pád mezi T4 a T5–T7 zanechá pokus `PROBIHA`. Při startu (T8) se změní na `PRERUSENO`, tržba zůstane `CEKA` a další pokus má nové UUID, nový `dat_odesl` a `prvni_zaslani=false`.
- Pokud FS přerušenou zprávu přijal, je to **přesně případ z PP str. 5** („přijal a POK odeslal, ale pokladna ho nedostala“): postup je stejný a FS pozná tutéž tržbu podle `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` (`01` kap. 3, [ROZH 4]). Lokálně duplicita vzniknout nemůže, tržba je jeden řádek. Uloží se první POK, který dorazí. Případný další už `potvrdit` nezapíše (podmínka `stav_eet = 'CEKA'` a trigger).
- Opožděná odpověď po timeoutu se zahodí (`withTimeout` zruší požadavek). Řeší ji další pokus stejně jako výše.
- **Transport nesmí sám opakovat POST** (OkHttp `retryOnConnectionFailure` je ve výchozím stavu zapnuté). Jedno UUID by se tak mohlo odeslat dvakrát (`03` kap. 1.3: UUID nesmí být použito opakovaně). Viz E6.
- Pojistky v DB: `uuid_zpravy UNIQUE`, `pokus_jeden_prvni` a trigger `trzba_potvrzena_konecna`.

### 5.7 Backoff a spouštěče

- **Spouštěče:** `PRODEJ` (první pokus), `SIT` (konektivita false → true), `START`, `POPREDI`, `RUCNE` („Odeslat nyní“, ignoruje backoff, ne zámek), `PLAN` (časovač backoffu), `POZADI` (WorkManager, BGTask), `UZAVERKA`.
- **Globální backoff** (v paměti, platí pro síť a server): 15 s → 30 s → 1 min → 2 min → 5 min → strop 10 min, jitter ±20 %. Pro −1/8 je minimum 1 min („nezahlcujte“, P s.53). **Reset** při `PRIJATO` a při obnovení konektivity („bezodkladně po pominutí příčiny“, `03` kap. 3.3). Po restartu procesu začíná znovu od nuly, protože start je spouštěč.
- **Backoff tržby** (`trzba.dalsi_pokus_po`, perzistentní) jen pro chyby, které se týkají konkrétní tržby (`NEPLATNA_ODPOVED`, opakovaný kód 8): exponenciálně od 1 min, strop 1 h. Lhůta 48 h se tím neohrozí, tržba se dál posílá.
- **Dávka končí** u prvního `NEDORUCENO`/`DOCASNA_CHYBA`. Při výpadku sítě se tak nespálí N × timeout. Pořadí je nejstarší `dat_trzby` první.

### 5.8 Lhůty 24 / 48 h

- Lhůta se počítá od `dat_trzby` (`03` kap. 3.3: „nejpozději do 48 hodin od uskutečnění tržby“).
- Stav tržby bez POK: `< 24 h` OK, `24–48 h` **VAROVÁNÍ** (výrazné upozornění, lokální notifikace přes `naplanujUpozorneni`), `≥ 48 h` **KRITICKÉ**. Posílá se dál a backoff se nemění (`06` kap. 5.5, `04` kap. 6.1 bod 3).
- `ODMITNUTA` se do lhůt počítá také. Nemá POK, takže povinnost trvá (`00` rozpor 3).
- `StavFronty` (z `souhrnFronty` + blokace + poslední úspěch + odchylka času):

```kotlin
data class StavFronty(
    val cekajici: Int, val po24h: Int, val po48h: Int, val odmitnute: Int,
    val nejstarsiBezPok: Long?, val blokace: Blokace?, val posledniPrijeti: Long?, val odchylkaCasuS: Long?,
)
```

Rozpor: `01` kap. 6 (ř. 157) říká upozornění od 40 h, `06` kap. 5.5, `12` a `04` kap. 6.1 od 24 h. Návrh: 24 h (R7) a `01` opravit.

### 5.9 Certifikát a podpis až při odeslání

- Podepisuje se v `priprav` až v T4 aktuálně aktivním certifikátem (`02` kap. 2 ř. 243, `01` kap. 4). Ve frontě se ukládají jen `data_xml` a metadata, **nikdy podepsaná obálka**.
- Před podpisem se kontroluje `platny_do > ted + 10 min` (rezerva na zpracování na serveru). Prošlý certifikát vede na blokaci `CERT_VYPRSEL`, ne na pokus s chybou 4.
- Potřebuje `notAfter` na všech platformách. iOS `P12Loader` vrací `notAfter = null` (`eet/src/iosMain/kotlin/cz/ok3nko/eet/crypto/P12Loader.ios.kt:95`), proto vznikne E7: minimální parser DER v `eet/commonMain` (validity, CN, otisk SHA-256 přes `Sha256`). Hodnoty se uloží do `certifikat` při importu.
- Pokus si pamatuje `certifikat_id`, což pomáhá při diagnostice chyby 4.
- Neshoda EIČ v Data a v certifikátu znamená jen varování 1 a nic se neblokuje (PP str. 6: povolené výjimky po změně EIČ).

### 5.10 Mezní doba odezvy

- **První pokus:** `pokladna.mezni_doba_ms` (≥ 2000, CHECK v DB i `require` v `EetClient.kt:44-46`), výchozí 3000.
- **Opakování:** `max(mezni_doba_ms, 10 000)` (R5). Mezní doba odezvy (§ 19) určuje, kdy smí pokladna přejít do náhradního režimu, a týká se prvního pokusu. U doslání nikdo nečeká a delší timeout snižuje počet „nejistých“ výsledků na slabém signálu. Vyžaduje parametr timeoutu u volání (E5). Dnes je timeout pevný pro instanci, `EetClient.kt:42`.

### 5.11 Práce na pozadí (jen rozhraní, implementace fáze 3 v `shared`)

- `core` nabízí `fronta.zpracuj(spoustec, limit)`. Respektuje `limit`, mezi tržbami ho kontroluje a nikdy nepřeruší rozběhnutý pokus dobrovolně. Při vynuceném zrušení použije T9.
- **Android:** síťový callback → `SIT`. WorkManager `OneTimeWorkRequest` s constraint `CONNECTED` a `setInitialDelay(backoff)` → `POZADI`. Jedinečné jméno práce (`REPLACE`/`KEEP`), aby se běhy nehromadily.
- **iOS:** `START`/`POPREDI` (aplikace na stánku běží), `NWPathMonitor` v popředí → `SIT`, `BGAppRefreshTask` oportunisticky (`limit` ≈ 25 s). Bez záruky, proto upozornění v UI (`08` ř. 38).

### 5.12 Hlídání času

Po `PRIJATO` se počítá `odchylka = dat_prij − (dat_odesl + trvani/2)`. Při `|odchylka| > 120 s` se zapíše `udalost(ODCHYLKA_CASU)` a v `StavFronty` se zobrazí varování (`06` kap. 11). `dat_trzby` už uložených tržeb se **nemění**. `dat_prij` je dnes v `EetResult` text (`EetResult.kt:14`), proto E3.

---

## 6. Číselná řada `RRZNNNNNNN`

### 6.1 Formát

| Část | Význam |
|---|---|
| `RR` | poslední dvě číslice roku **okamžiku přidělení** v čase `Europe/Prague` (`PragueTime`, potřebuje veřejné `rok(epoch)`, E8) |
| `Z` | číslo zařízení: **0 = playground**, 1–9 = produkční zařízení (R8) |
| `NNNNNNN` | pořadí v rámci (rok, Z), od 0000001, strop 9 999 999 (CHECK) |

10 číslic splňuje `STRING25` a hodí se přímo jako VS ve SPAYD (`06` kap. 6). Konzistenci `porad_cis` s (rok, Z, pořadí) vynucuje CHECK s `printf`.

### 6.2 Atomické přidělení

```kotlin
fun prideleni(ucel: Ucel, stav: StavCisla, ted: Long): String = db.transactionWithResult {
    val rok = PragueTime.rok(ted); val z = konfigurace.pokladna().cisloZarizeni
    q.zalozitRadu(rok, z)                                 // INSERT OR IGNORE (posledni = 0)
    check(q.zvysitRadu(rok, z).value == 1L)               // přetečení → výjimka
    val n = q.posledniVRade(rok, z).executeAsOne()
    val porad = formatPoradCis(rok, z, n)
    q.vlozitCislo(porad, rok, z, n, ucel, stav, ted, uzavren = if (stav == POUZITO) ted else null)
    porad
}
```

Hotově a storno: přidělení se stavem `POUZITO` proběhne **ve stejné transakci** jako INSERT tržby (T1, T3), takže když se tržba nezapíše, číslo nevznikne. UNIQUE na `porad_cis` a `(rok, zarizeni, poradi)` je konečná pojistka. `RETURNING` na Androidu 12 není, proto UPDATE + SELECT v jedné transakci.

### 6.3 QR a propadlá čísla

- Číslo se přidělí při zobrazení QR (`06` kap. 6, rozhodnuto 7. 12. 2026). Pak vede na Zaplaceno (`POUZITO` + tržba) nebo Zrušit (`PROPADLO`, `ZRUSENO`).
- **Po pádu nebo ukončení** aplikace s otevřenou rezervací se číslo automaticky **nezneplatní** (R10). Zákazník mohl zaplatit s tímto VS. UI po startu nabídne „Nedokončená QR platba č. X: Zaplaceno / Zrušit“. Zrušení se zapíše jako `PROPADLO` s důvodem `NEDOKONCENO`.
- Propadlá čísla zůstávají v `cislo_dokladu` a export je vypíše jako mezery v řadě. Tím je splněno „poplatník ji musí umět správci daně prokázat“ (`03` kap. 1.3, PP str. 10). Značka **[ověřit v metodice]** v `06` kap. 6 ř. 135 je tímto zodpovězená: nespojitá řada je přípustná.
- Pořadí čísel odpovídá pořadí přidělení, ne `dat_trzby`. Číslo z QR zobrazeného před hotovostním prodejem tak může mít `dat_trzby` pozdější. Řada je přesto logická (předchůdce i následník jsou dohledatelní). Nejvýš jedna otevřená rezervace to omezuje na jeden překryv.

### 6.4 Přechod roku

`RR` se bere z okamžiku přidělení. QR zobrazený 31. 12. ve 23:59 a zaplacený 1. 1. ponese `RR` starého roku a `dat_trzby` nového. Je to přípustné, protože číslo vzniklo ve starém roce. Nová řada (rok, Z) se založí líně při prvním přidělení v novém roce (`INSERT OR IGNORE`). Řádky `ciselna_rada` starých let se nemažou (jsou malé a chrání před omylem).

### 6.5 Více zařízení

- **v1 = jedno zařízení na provozovnu** (`06` kap. 2: „1 telefon“, kap. 4.2: „později více zařízení na provozovnu“, `12` v2).
- Schéma je připravené: každé zařízení má vlastní Z a vlastní `id_pokl` (výchozí `MOBIL{Z}`, `06` kap. 6 má `MOBIL1`). **Nikdy sdílené počítadlo bez prefixu** (`03` kap. 1.3, typické chyby). Sdílení číselníku mezi telefony není potřeba, protože Z řady odděluje.

### 6.6 Obnova ze zálohy (dopad na řadu, R9)

- **Riziko:** záloha není nejnovější a původní telefon po jejím vytvoření přidělil další čísla. Obnovený telefon by se stejným Z čísla zopakoval. Pro FS by šlo o jinou tržbu (liší se `dat_trzby` a částka), ale řada by nebyla unikátní a VS by kolidoval.
- **Doporučení:** po obnově zařízení dostane **nové Z** (nejnižší volné 1–9, které se v `ciselna_rada` dosud nevyskytuje), případně potvrzené uživatelem. `id_pokl` zůstává, protože náhradní zařízení smí převzít označení (`03` kap. 1.3, PP str. 8, Příklad 2). UI upozorní: „původní telefon už nepoužívejte“.
- Další kroky obnovy:
  - `REZERVOVANO` → `PROPADLO` (`OBNOVA_ZALOHY`);
  - `PROBIHA` → `PRERUSENO`;
  - nové `db_info.instalace`;
  - u certifikátů ověřit, že klíč pod aliasem existuje, jinak vyžádat import `.p12`;
  - zapsat `udalost(OBNOVA_ZALOHY)`.
- Čekající tržby ze zálohy se posílají normálně. Pokud je původní telefon už odeslal, FS je pozná jako tutéž tržbu díky neměnným Data. Je to správně podle PP str. 5, pokladna POK neobdržela.
- Konzistentní snímek pro zálohu dává `VACUUM INTO` (SQLite 3.27+), ne kopie souboru za běhu ve WAL. To je úkol fáze 4.

---

## 7. Prostředí playground / produkce

**Doporučeno (R1): samostatný soubor DB pro každé prostředí** (`pokladna-produkce.db`, `pokladna-playground.db`) a k tomu `trzba.prostredi` + trigger.

| Build | Nové tržby | Odesílání |
|---|---|---|
| `debug` (`.debug`, vlastní sandbox) | jen DB playgroundu | jen PG endpoint; produkční DB v debugu neexistuje a obnova produkční zálohy se odmítne |
| `release` | DB produkce | jen produkce |
| `release` + skrytý vývojářský režim | aktivní DB podle volby (pruh „TEST – PLAYGROUND“) | každá DB svým odesílačem; DB playgroundu jen při zapnutém režimu |

Vrstvy ochrany (defense in depth):

1. `db_info.prostredi` se zapíše při vytvoření DB a trigger brání jeho změně.
2. `trzba.prostredi` se musí shodovat s `db_info` (trigger).
3. `PokladnaCore` je vázaný na prostředí DB (při nesouladu s očekávaným prostředím výjimka). `EetOdesilac` vzniká pro prostředí z `db_info` a před každým pokusem platí `check(trzba.prostredi == odesilac.prostredi == db_info.prostredi)`.
4. `PolitikaProstredi` z typu buildu (`13` bod 3).
5. Kontrola odpovědi: v produkci znamená `test=true` nebo POK `-ff` neplatnou odpověď a kritickou blokaci. Zachytí to i chybně nasměrovaný endpoint.
6. Záloha nese prostředí a obnovit ji lze jen do DB téhož prostředí.

Proč ne jedna DB se sloupcem: každý dotaz (fronta, uzávěrka, export, číselná řada) by musel filtrovat `prostredi`. Jedno zapomenuté `WHERE` smíchá testovací tržby s ostrými v uzávěrce nebo v exportu pro DIS+. Oddělené soubory takovou chybu strukturálně vylučují. Navíc záloha produkce neobsahuje testovací data a playground může mít vlastní testovací EIČ a certifikát.

---

## 8. Migrace a verzování schématu

- **Pravdou jsou `.sq`** (aktuální schéma a dotazy pohromadě). Migrace jsou `.sqm` (`1.sqm` = v1 → v2). `deriveSchemaFromMigrations = false`, `verifyMigrations = true` (R11, `13` bod 12).
- `src/commonMain/sqldelight/databases/1.db` se generuje úlohou `generate…Schema` a **commituje**. CI spouští ověření migrací (agregovaná úloha `verifySqlDelightMigration`; přesný název per-DB úlohy v 2.4.x ověřit). Pozor: ověření je jen v `check`, ne v `assemble`, proto musí být v CI výslovně.
  - CI `jvm-android`: `./gradlew :core:jvmTest :core:verifySqlDelightMigration`;
  - CI `ios`: `./gradlew :core:iosSimulatorArm64Test` (driver, pragmy, triggery na nativním SQLite).
- **Test upgradu se vzorovou DB** (`13` bod 12): ke každé vydané verzi schématu se commitne `core/src/jvmTest/resources/db/v<N>-vzorek.db` s realistickými daty (tržby ve všech stavech, storna, propadlá čísla, pokusy, varování). Vzorek generuje test-generátor a pak se nemění. Test otevře kopii, provede `Schema.migrate(N → aktuální)` a ověří:
  - počty řádků;
  - **SHA-256 všech `data_xml` beze změny**;
  - invarianty (FK, CHECK, `PRAGMA foreign_key_check`, `PRAGMA integrity_check`).
- Pravidla pro migrace:
  - nikdy neměnit Data sloupce ani `data_xml`;
  - žádné destruktivní migrace;
  - `DROP COLUMN` na SQLite 3.32 není: přestavba tabulky (`CREATE new` → `INSERT SELECT` → `DROP` → `RENAME`) s vypnutými FK a znovu vytvořenými triggery a indexy, celé v jedné transakci a s `foreign_key_check` na konci.
- **Zmrazení v1** (R12): v1 se smí měnit (a `1.db` přegenerovat jako viditelná změna v PR), dokud neexistuje build distribuovaný mimo vývoj (TestFlight nebo release APK). Od té chvíle jen migrace.
- **Downgrade:** DB s `user_version` vyšší než kód se neotevře, aplikace ohlásí chybu a nic nepřepisuje.
- **Formát zálohy** (fáze 4) má vlastní verzi v manifestu (`formatZalohy`, `verzeSchematu`, `prostredi`, `vytvoreno`). Obnova staré zálohy = převzetí DB + `Schema.migrate`.

---

## 9. Testovací strategie (JVM, `JdbcSqliteDriver`)

Hodiny a odesílač jsou fake, korutiny `TestScope` s virtuálním časem. DB in-memory, pro souběh souborová v `build/tmp`.

| Oblast | Co testovat |
|---|---|
| Schéma a triggery | každé CHECK, UNIQUE a FK (neplatný INSERT vyhodí výjimku); neměnnost Data (UPDATE `data_xml`, `dat_trzby`, `celk_trzba` selže); potvrzená tržba je konečná; nepotvrzenou nelze smazat; prostředí tržby ≠ `db_info` vede na ABORT; Z = 0 jen v PG; storno ke stornu nebo nad částku vede na ABORT; ukončený pokus je nemenný; `PRAGMA foreign_keys = 1` po otevření na všech driverech (i iOS) |
| Migrace | ověření migrací; upgrade ze vzorku (hash `data_xml`, invarianty); odmítnutí novější DB |
| Číselná řada | souvislé přidělení; formát a CHECK; přechod roku s hodinami 31. 12. 23:59:59 SEČ → 1. 1.; QR rezervace → použití / propadnutí; jedna otevřená rezervace; rollback transakce tržby nezanechá číslo; souběh (100 korutin na `Dispatchers.Default`, souborová DB) → unikátní a bez děr; obnova → nové Z |
| Data | `data_xml` == `EetXml.dataElement(dataAttributes(sloupce))` při vzniku; fake odesílač zachytí `dataElement` u všech pokusů → **bajtově shodné**; UUID různé; `prvni_zaslani` true jen jednou; `dat_odesl` z hodin pokusu |
| Automat | tabulkový test 5.2: každý `EetResult` (po E1–E6) → stav pokusu, stav tržby, blokace, backoff; varování → `POTVRZENA` + uložená varování; prázdný POK / jiné UUID / `test=true` v produkci → `CEKA`; **`POTVRZENA` se už nikdy neodešle** (ani `RUCNE`) |
| Obnova a souběh | `PROBIHA` + restart → `PRERUSENO`, další pokus `prvni=false`; zrušení korutiny uprostřed `odesli` → `PRERUSENO`; první pokus a dávka nad stejnou tržbou → jediné odeslání; dvě dávky → jedna čeká |
| Certifikát a prostředí | prošlý nebo chybějící certifikát → žádný pokus, blokace; výjimka v `priprav` → `LOKALNI_CHYBA`, další pokus stále `prvni=true`; odesílač jiného prostředí → výjimka |
| Lhůty a backoff | 23:59 h / 24 h / 48 h hranice; po 48 h se posílá dál; reset backoffu při `SIT`; dávka končí u prvního `NEDORUCENO`; `limit` dávky dodržen |
| Uzávěrka | součty hotově / QR / storna proti ručně spočítanému vzorku; kombinovaná platba |
| Integrace (jvmTest) | skutečný `EetClient` + Ktor `MockEngine` + RSA klíč vygenerovaný v testu: z těla požadavku vyjmout `<v4:Data>` a porovnat s `data_xml`; hlavička při opakování nová; velikost ≤ 12 kB |
| Playground (lokálně, `EET_PLAYGROUND=1`) | prodej → POK `-ff`; simulace ztracené odpovědi (zrušení po odeslání) → opakování s novým UUID → POK |

---

## 10. Závislosti na modulu `eet` (předpoklad fáze 3)

| # | Nález | Místo | Návrh |
|---|---|---|---|
| E1 | parser nečte `uuid_zpravy` z hlavičky odpovědi (ani `dat_odmit`), takže odpověď nelze spárovat s pokusem | `eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetResponseParser.kt:33-46`; `EetResult.kt:12-31` | přidat `uuidZpravy: String?` do `Prijato`, `DocasnaChyba`, `Odmitnuto`, `OverenoOk`; párování provede `Klasifikace` (u `Chyba` bez UUID, např. kód 2, akceptovat) |
| E2 | prázdný POK se přijme jako `Prijato` (`p.attr("pok").orEmpty()`) | `EetResponseParser.kt:40` | `Potvrzeni` bez POK nebo s POK neodpovídajícím `EetValidation.POK` → nový `EetResult.NeplatnaOdpoved(reason)` |
| E3 | `datPrij` je text | `EetResult.kt:14` | `PragueTime.parse` / obecný parser xsd:dateTime s offsetem → epoch s |
| E4 | výsledek nenese HTTP status (`12.1` ho chce u pokusu) | `EetClient.kt:24-30`, `EetResult.kt` | `httpStatus` do `Pokus` / výsledku |
| E5 | sestavení a podpis jsou mimo `try` a výjimka uteče jako pád; nelze podepsat před zápisem `PROBIHA`; timeout je pevný pro instanci | `EetClient.kt:52-54`, `:42` | rozdělit na `priprav(signer, hlavicka, data): SignedMessage` a `odesli(zprava, timeoutMs)` |
| E6 | OkHttp ve výchozím stavu opakuje požadavek při selhání spojení (`retryOnConnectionFailure`) a může vyjednat HTTP/2, rozhraní přitom vyžaduje HTTP/1.1 [ROZH 2.3.2] | `eet/src/androidMain/kotlin/cz/ok3nko/eet/Platform.android.kt:6` (a JVM) | `retryOnConnectionFailure(false)`, `protocols(listOf(HTTP_1_1))`; u Darwin ověřit, že NSURLSession POST neopakuje; nikdy neinstalovat `HttpRequestRetry` |
| E7 | iOS `P12Loader` nevrací `notAfter` | `P12Loader.ios.kt:95`; `EetSigner.kt:26-27` (text) | minimální parser X.509 DER v `commonMain` (validity → epoch s, CN, otisk SHA-256) pro všechny platformy; `LoadedCertificate.notAfter: Long` |
| E8 | `PragueTime` nemá veřejný rok / kalendář | `PragueTime.kt:53` (`internal`) | `PragueTime.rok(epoch): Int` |

E1–E6 jsou změny klasifikace odpovědí, proto je ověří `kontrolor-eet` a `ResponseParserTest` se rozšíří o případy z této tabulky.

---

## 11. Rizika

| Riziko | Dopad | Opatření |
|---|---|---|
| Ztráta posledního commitu při vybití baterie (WAL + `synchronous=NORMAL`) | ztracená tržba, porušení cíle 1 | `synchronous=FULL` (R15); test pragmy na všech driverech |
| Rozdíl SQLite JVM × Android 12 × iOS 16 | testy projdou, na zařízení selže | dialekt 3.30; `:core:iosSimulatorArm64Test` v CI; smoke test na Android zařízení ve fázi 3 |
| Transport zopakuje POST se stejným UUID | porušení „UUID nesmí být použito opakovaně“ | E6 |
| Vadný certifikát „odmítne“ celou frontu | hromadný zásah, riziko 48 h | blokace u 4/6 (5.2), kontrola `notAfter` před podpisem |
| Obnova staré zálohy → kolize čísel / VS | nelogická řada, záměna plateb | nové Z po obnově (R9) |
| Odmítnutí 2/3/6/7 nejde opravit bez změny Data | tržba bez POK | validace `EetValidation` před vznikem tržby; postup otevřený (O2) |
| Chybný čas telefonu | sporné `dat_trzby` (neměnné) | kontrola proti `dat_prij` (5.12), varování |
| iOS práce na pozadí bez záruky | doslání až po otevření aplikace | upozornění 24 h, notifikace, odesílání při startu a v popředí |
| EIČ může obsahovat rodné číslo (`CZ`+RČ, `03` kap. 1.3) | osobní údaj v logu | v logu jen `trzba.id` a `porad_cis`, nikdy `data_xml` ani EIČ; záloha (nešifrovaná) ho obsahuje, jak bylo rozhodnuto (`13` bod 24) |
| Ověření migrací je pomalé nebo jen v `check` | nehlídaná změna schématu | výslovná úloha v CI (kap. 8) |
| Max. 9 čísel zařízení | po 9 obnovách nebo zařízeních nejde pokračovat | v1 stačí; později rozšířit formát (25 znaků k dispozici) migrací a novým formátem pro nový rok |

---

## 12. Rozhodnutí k potvrzení autorem

| # | Otázka | Varianty | Doporučeno | Dopad |
|---|---|---|---|---|
| R1 | Oddělení prostředí | A: jedna DB + sloupec `prostredi` a filtry; **B: DB pro každé prostředí + `trzba.prostredi` + triggery** | **B** | mísení strukturálně vyloučené; přepnutí prostředí = jiná instance `PokladnaCore`; ve vývojářském režimu dvojí konfigurace (tiskárna apod.) |
| R2 | Uložení `<v4:Data>` | A: jen řetězec; B: jen sloupce a serializace při odeslání; **C: řetězec autoritativní + sloupce pro dotazy + trigger neměnnosti** | **C** | B porušuje pravidlo EET (změna serializeru = jiná Data) |
| R3 | Stav „odesílá se“ | A: stav tržby `ODESILA`; **B: pokus `PROBIHA` + částečný unikátní index** | **B** | stav tržby zůstává jednoduchý; obnova po pádu jedním UPDATE |
| R4 | Souběh | A: jeden globální zámek pro vše; **B: zámek dávky + nárok na tržbu v DB; první pokus nové tržby mimo dávku** | **B** | první pokus nečeká za dávkou (§ 16) |
| R5 | Timeout opakování | A: stejný jako mezní doba; **B: `max(mezní doba, 10 s)`** | **B** | méně nejistých výsledků; vyžaduje E5 |
| R6 | Backoff | A: pevný interval; **B: exponenciální 15 s → 10 min, jitter, reset při obnovení sítě; perzistentní backoff tržby jen pro chyby jedné tržby** | **B** | „bezodkladně po pominutí příčiny“ i „nezahlcujte“ |
| R7 | Upozornění bez POK | 24 h (`06`, `12`, `04`) / 40 h (`01` kap. 6) | **24 h**, `01` opravit | – |
| R8 | Z pro playground | A: stejné Z jako produkce; **B: Z = 0 vyhrazeno pro playground** | **B** | VS z testů nikdy nekoliduje s ostrými platbami na stejném účtu |
| R9 | Číselná řada po obnově zálohy | A: pokračovat se stejným Z; **B: nové Z (nejnižší nepoužité), `id_pokl` beze změny**; C: skok čítače o rezervu + evidence mezery | **B** | rozpor s `06` kap. 5.7 a kap. 17 („pokračuje číselná řada“): řada pokračuje, ale s jiným Z; limit 9 zařízení |
| R10 | QR rezervace | A: libovolně otevřených, po pádu automaticky propadnout; **B: nejvýš jedna otevřená, po pádu ji vyřeší uživatel** | **B** | nepřijde se o zaplacenou platbu s VS; jednodušší UI |
| R11 | Zdroj pravdy schématu | **A: `.sq` + `.sqm` + `verifyMigrations`**; B: `deriveSchemaFromMigrations` | **A** (`13` bod 12) | aktuální schéma čitelné na jednom místě |
| R12 | Kdy zmrazit v1 | A: hned po PR 2; **B: při prvním buildu distribuovaném mimo vývoj** | **B** | méně migrací během vývoje; CI přesto hlídá shodu `.sq` × `1.db` |
| R13 | Konfigurace | A: vše klíč–hodnota; **B: typované jednořádkové tabulky (`prodejce`, `pokladna`) + klíč–hodnota jen pro UI** | **B** | CHECK na EIČ, EJ, mezní dobu přímo v DB |
| R14 | PIN | A: hash v DB; **B: mimo DB (Keystore / Keychain)** | **B** | krátký PIN by šel ze zálohy snadno uhodnout hrubou silou |
| R15 | Trvanlivost zápisu | A: `synchronous=NORMAL`; **B: `FULL`** | **B** | zanedbatelná cena při desítkách zápisů za den |
| R16 | Množství a pole v2 | **množství v tisícinách (`INTEGER`)**, `ext_*` až migrací v2 | ano | váhové zboží bez migrace; migrace v2 zároveň prověří mechanismus |
| R17 | Odmítnutá tržba (2/3/6/7) | **v1: jen ruční „znovu zařadit“ se stejnými Data a zakázat tvorbu tržby s neplatnými daty předem**; přeserializace jen po rozhodnutí (O2) | ano | žádná výjimka z pravidla neměnných Data bez souhlasu |
| R18 | Fáze 2 | A: minimální schéma, zbytek ve fázi 3; **B: celé schéma v1 ve fázi 2** | **B** | invarianty testované dřív; úprava `12` |

---

## 13. Otevřené otázky a rozpory ve zdrojích

1. **40 h vs. 24 h:** `01` kap. 6 (ř. 157) proti `06` kap. 5.5 (ř. 102), `12` (ř. 43), `04` kap. 6.1 bod 3. Návrh R7.
2. **Oprava odmítnuté tržby:** `01` kap. 6 (ř. 156) „po opravě zpět do CEKA“. U chyb 2/3/6/7 ale oprava znamená změnit `Data`, což `CLAUDE.md` (EET – pravidla) zakazuje. Pravidlo míří na opakování přijaté nebo nejisté zprávy, zatímco odmítnutou zprávu FS neuložil. Smí se po aktualizaci aplikace Data odmítnuté tržby přeserializovat (stejné `porad_cis`, `dat_trzby`, částka)? Zdroje to neřeší (`03` kap. 6 bod 9, `00` rozpor 3). Návrh: dotaz na FS, do té doby R17.
3. **`prvni_zaslani` po lokální chybě:** pokud první pokus selže ještě před odesláním (podpis), návrh posílá další pokus s `true`. Souvisí s `03` kap. 6 bod 3. Potvrdit.
4. **SOAP Fault s `faultcode` Server:** `CLAUDE.md` řadí každý Fault do „odmítnuto“. Serverový Fault může být dočasný. Návrh: ponechat pravidlo, sledovat `udalost` během pilotu, případně změnit.
5. **Pořadí `fáze 2/3` u schématu:** `12` ř. 28 vs. ř. 40 (R18).
6. **`06` kap. 5.7 a kap. 17** („pokračuje číselná řada“) vs. nové Z po obnově (R9). Upravit znění akceptačního kritéria.
7. **`06` kap. 6 ř. 135 [ověřit v metodice]:** zodpovězeno v `03` kap. 1.3 (PP str. 10), nespojitá řada je přípustná a musí být prokazatelná. Značku lze odstranit.
8. **`06` kap. 12 ř. 213** uvádí frontu a DB v `shared`. Platí `13` bod 6 (`core`). Upravit `06`.
9. **Údaje prodávajícího na kopii účtenky:** aktuální (návrh v1), nebo snímek z doby prodeje? Po změně adresy by kopie staré tržby nesla novou adresu.
10. **Výchozí `id_pokl`:** `MOBIL1` (`06` kap. 6) vs. `MOBIL{Z}` (návrh). Po obnově s novým Z zůstává `id_pokl` beze změny.
11. **Obnova produkční zálohy do `debug` buildu:** návrh ji odmítá. Potvrdit.
12. **Fronta playgroundu v `release`:** posílat jen při zapnutém vývojářském režimu (návrh), nebo vždy?
13. **Duplicitní POK:** FS při opakování téže tržby vrací původní, nebo nový POK? Ukládá se první přijatý. Ověřit na playgroundu (`PlaygroundIT` ukázal nový POK při opakování).
14. **Rozpor UUID při opakování** (`00` rozpor 1, `03` kap. 6 bod 1): návrh se drží nového UUID. Dotaz na FS zůstává ve fázi 5.

---

## Odkazy

- `CLAUDE.md` – Rozhodnutí, EET – pravidla
- `13` body 3, 6, 7, 11, 12, 23, 24
- `06` kap. 3, 5, 6, 9–12.1, 17
- `01` kap. 3, 5, 6; `03` kap. 1.3, 2.3, 3.3, 6; `04` kap. 6.1; `02` kap. 1.3, 2
- Kód: `eet/src/commonMain/kotlin/cz/ok3nko/eet/{EetClient.kt, api/EetResult.kt, model/Trzba.kt, xml/EetXml.kt, xml/EetMessageBuilder.kt, xml/EetResponseParser.kt, crypto/EetSigner.kt, format/*.kt}`, `eet/src/iosMain/.../crypto/P12Loader.ios.kt`, `eet/src/androidMain/.../Platform.android.kt`
