# 16 – Návrh modulu `core`: datový model, fronta EET, číselná řada

**Verze 2**, 12. 12. 2026. Zapracovává rozhodnutí autora z 12. 12. 2026, review oponenta (K1–K7, R-a až R-i, drobnosti) a bezpečnostní review (K-1, K-2, R-1 až R-7, D-1 až D-9). Verze 1 = commit `3b421f8`.

Ukázky SQL a Kotlinu jsou návrh, ne hotový kód: syntaxi ověří implementace proti dialektu SQLDelight. Ostatní dokumenty tento návrh nemění. Co je v nich potřeba upravit, je v kap. 14.

Závazný rámec: `CLAUDE.md` (Rozhodnutí, EET – pravidla), `13` (body 3, 6, 7, 11, 12, 23, 24). Zdroje: `06` kap. 5, 6, 10, 11, 12.1; `01` kap. 3, 5, 6; `03` kap. 1.3, 2.3, 3.3, 4.2, 6; `04` kap. 6.1; `02` kap. 1.3 a 2.

---

## 0. Změny oproti v1

- **Rozhodnutí autora:**
  - iOS Keychain `AfterFirstUnlockThisDeviceOnly` a výsledek „klíč dočasně nedostupný“ (R19);
  - SOAP Fault rozdělen na Server = dočasná chyba a Client = odmítnuto (R20);
  - ve fázi 2 jen jádro schématu, zbytek v1 s UI ve fázi 4 (R18);
  - fáze 2 začíná hned s výjimkou z brány fáze 1 (R21);
  - Z po obnově volí uživatel z nabídky (R9);
  - dočasný vývojářský režim a DB playgroundu v release jen pro ověření (R22);
  - záloha v1 nešifrovaná s rozšířeným upozorněním a integritou obnovy (R23);
  - ostatní otevřené otázky podle doporučení v1 (R7, R24, R25, kap. 15).
- **Automat (kap. 5):**
  - tržba se nejdřív zabere v transakci, pak se podepisuje a přibyl přechod `PROBIHA → LOKALNI_CHYBA` (K1);
  - výběr k odeslání vylučuje běžící pokusy (K2);
  - obnova po pádu proběhne synchronně při otevření, dokončení přes `finally` a POK se nikdy nezahodí (K3);
  - blokace jsou odvozené z DB s podmínkou uvolnění a přežijí restart; prodej neblokují (K4);
  - kód 4 nechává tržbu v `CEKA` a kód 6 vede na `ODMITNUTA` + blokaci (K5);
  - tolerance kódu 8 (K6);
  - `test` příznak neodpovídající prostředí okamžitě blokuje (R-b);
  - reset backoffu po změně sítě jen pro `NEDORUCENO` (R-h);
  - sjednocené slévání spouštěčů.
- **Schéma (kap. 4):**
  - `db_info.rezim` a ochrana proti `INSERT OR REPLACE` / DELETE (R-1);
  - trigger čísla dokladu u tržby;
  - potvrzení jen s přijatým pokusem, `udalost` append-only, certifikát neměnný (D-1);
  - QR rezervace s částkou a položkami (R-c);
  - `pokus_odeslani.duvod` místo volného textu (D-3, R-b);
  - mazání roků bez závislosti na hodinách a časové zóně;
  - index fronty `WHERE stav_eet = 'CEKA'`;
  - IBAN a zpráva pro QR (D-2);
  - rezerva `podpis_overen` (D-8).
- **Otevření DB (kap. 3.5):** zpětné čtení pragmat (R-g), `quick_check`, poškozený soubor se nikdy nemaže (K-1), novou produkční DB nezakládat potichu, detekce klonu a restartu řady (R-3, K-1).
- **Certifikát:** alias podle prostředí a otisku (E9 / K7), kontrola OID politiky a zkušební podpis (R-4), striktní parser DER (R-7).
- **Záloha a obnova:** obnova jako nedůvěryhodný vstup (R-2), manifest s časem (D-7).
- **Nové kapitoly:** model hrozeb v kap. 11, Dopady na ostatní dokumenty (kap. 14), Dotazy na FS (kap. 15).

---

## 1. Kontext a cíle

`core` je doména a data bez UI (`13` bod 6). Cíle seřazené podle priority:

1. **Žádná tržba se neztratí** (`06` kap. 3 bod 4, kap. 11): tržba je trvale zapsaná dřív, než odejde první bajt. Poškozená nebo chybějící DB se nikdy potichu nenahradí prázdnou.
2. **`<v4:Data>` je od vzniku tržby neměnné.** Opakování mění jen hlavičku (`01` kap. 3, `03` kap. 3.3).
3. **Tržba nikdy neodejde do jiného prostředí**, než ve kterém vznikla (`13` bod 3).
4. **Opakovat jen bez POK.** Potvrzená tržba se už nikdy neposílá a přijatý POK se nikdy nezahodí.
5. **Číselná řada** je unikátní a logická a mezery jsou dohledatelné (`03` kap. 1.3 `porad_cis`).
6. **Invarianty hlídá DB** (CHECK, UNIQUE, triggery), ne jen kód. Chrání to před chybou vlastního kódu, **ne před vlastníkem zařízení s root/jailbreak** (U7 v kap. 11).
7. **Prodej nikdy neblokuje EET:** tržba vzniká vždy, blokuje se jen odesílání a uživatel dostane výrazné varování (K4).

**Mimo rozsah:** UI, tisk, renderer účtenky, implementace zálohy a exportu (fáze 4; zde požadavky), implementace WorkManager a BGTaskScheduler (fáze 3, `shared`), ověření podpisu odpovědi FS (fáze 5, D-8).

---

## 2. Rozsah fází a pořadí PR

| Fáze | Obsah |
|---|---|
| **2 – hned** (R21; výjimka z brány fáze 1, kap. 14) | modul `core`, Gradle, drivery, otevření DB (kap. 3.5); **jádro schématu v1**: `db_info`, `prodejce`, `pokladna`, `nastaveni`, `certifikat`, `ciselna_rada`, `cislo_dokladu`, `rezervace_qr`, `rezervace_polozka`, `trzba`, `polozka`, `pokus_odeslani`, `varovani`, `udalost`; `1.db` + ověření migrací v CI; test upgradu se srovnáním `sqlite_master`; DB testy na JVM a smoke test na iOS simulátoru |
| **3 – až po S1–S5 na zařízeních** (`12` brána fáze 1) | změny v `eet` (kap. 10), číselná řada a `ProdejService`, fronta EET, práce na pozadí v `shared`, hlídání času |
| **4 – s UI** | do **stejné v1** (zatím nezmrazené, R12): `predvolba` (+ `polozka.predvolba_id`), `vydana_uctenka`, `uzaverka`, roční export a mazání; záloha a obnova podle kap. 6.6 a 8 |
| **5** | ověření podpisu odpovědi FS (`podpis_overen`, D-8), dotazy na FS (kap. 15) |

**Pořadí PR** (jeden úkol = jedna větev, `15`):

| # | Větev | Obsah | Fáze |
|---|---|---|---|
| 1 | `feat/core-modul` | modul, Gradle, drivery, otevření DB (pragmy se zpětným čtením, `quick_check`, poškozená DB se nemaže), `db_info`, CI (`:core:jvmTest`, `:core:iosSimulatorArm64Test`) | 2 |
| 2 | `feat/core-schema-jadro` | jádro schématu v1, triggery, `1.db`, ověření migrací, test `sqlite_master`, kontrola „žádné OR REPLACE“ v CI, testy invariantů | 2 |
| 3a | `fix/eet-odpoved` | E1–E4 (parser: UUID, POK, `dat_prij`, HTTP status, `faultcode`) | 3 |
| 3b | `refactor/eet-odesilani` | E5 (`priprav`/`odesli`, `withTimeoutOrNull`) | 3 |
| 3c | `fix/eet-transport` | E6 (bez retry a redirectů, HTTP/1.1, limity, timeouty enginu) | 3 |
| 4 | `feat/eet-certifikat` | E7 (striktní DER), E9 (alias), R-4 (OID politiky, zkušební podpis) | 3 |
| 5 | `feat/core-prodej` | číselná řada, QR rezervace, `ProdejService`, storno, audit, detekce restartu řady | 3 |
| 6 | `feat/core-fronta` | fronta EET (kap. 5), blokace, `StavFronty` | 3 |
| 7 | `feat/shared-pozadi` | `PlanovacOdesilani`, `Konektivita`, `ZarizeniTrezor`, iOS ochrana souborů | 3 |
| 8 | `feat/core-cas` | hlídání času, výjimka u prošlého certifikátu (R-6) | 3 |

PR 3a–4 mění `eet`, proto plný postup s `kontrolor-eet` a `bezpecak`.

---

## 3. Struktura modulu

### 3.1 Gradle

- Cíle jako `eet`: `androidLibrary` (namespace `cz.ok3nko.pokladna.core`), `iosArm64`, `iosSimulatorArm64`, `jvm`.
- Závislosti:
  - `commonMain`: `api(project(":eet"))`, SQLDelight `runtime` + `coroutines-extensions`, `kotlinx-coroutines-core`, Kermit;
  - drivery: `android-driver`, `native-driver`, `sqlite-driver` (JVM);
  - `commonTest`: `kotlin("test")`, `coroutines-test`, `ktor-client-mock`.
- Bez Compose a bez Koinu (`13` bod 7). Generuje se synchronní API a zápisy jdou přes jeden dispatcher (`Dispatchers.IO.limitedParallelism(1)`).

```kotlin
sqldelight {
    databases {
        create("PokladnaDb") {
            packageName.set("cz.ok3nko.pokladna.core.db")
            dialect("app.cash.sqldelight:sqlite-3-30-dialect:<verze>")   // Android 12 = SQLite 3.32; název ověřit v 2.4.x
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations.set(true)
            deriveSchemaFromMigrations.set(false)
        }
    }
}
```

Dialekt 3.30 zakáže už při kompilaci `RETURNING`, `STRICT` a `DROP COLUMN`. Funguje UPSERT, částečné indexy, `printf`, triggery, `VACUUM INTO` a `trusted_schema` (3.31).

### 3.2 Balíčky

| Balíček | Obsah |
|---|---|
| `core.db` | `PokladnaDb`, `DriverFactory` (expect/actual), `OtevreniDb` (kap. 3.5), adaptéry výčtů |
| `core.model` | `TrzbaId`, `Halere`, výčty stavů, `Spoustec`, `StavFronty`, `Blokace`, `DuvodPokusu` |
| `core.konfigurace` | prodejce (IBAN mod 97, D-2), pokladna (EIČ s kontrolním součtem, K5), nastavení, metadata certifikátů, import certifikátu (R-4) |
| `core.rada` | `CiselnaRada`, QR rezervace, obnova a detekce restartu řady |
| `core.prodej` | `ProdejService`, sestavení `TrzbaData`, validace oblasti Data |
| `core.fronta` | `EetFronta`, `Klasifikace`, `Blokace`, `BackoffPolitika`, `Lhuty`, `PolitikaProstredi` |
| `core.historie` | `HistorieRepository` |
| `core.audit` | `Udalosti` (typované události, `detail` z povoleného seznamu klíčů, D-3) |
| `core.platform` | rozhraní pro `shared` (kap. 3.4) |

**D-3:** datové třídy s `data_xml`, EIČ, IBAN nebo adresou mají vlastní `toString()` bez těchto hodnot. V logu je jen `trzba.id` a `porad_cis`. Do `nastaveni` nikdy nepatří tajemství.

### 3.3 Veřejné API pro `shared`

```kotlin
class PokladnaCore private constructor(/* … */) {
    companion object {
        /** Kap. 3.5: pragmy, kontrola integrity, migrace, prostředí, klon, obnova po pádu – vše před vrácením instance. */
        suspend fun otevri(parametry: OtevreniParametry): OtevreniVysledek
    }
    val prostredi: EetEnvironment
    val rezim: RezimDb                          // PLNY | JEN_OVERENI (R22)
    val prodej: ProdejService                   // v JEN_OVERENI vyhodí chybu (a DB trigger)
    val fronta: EetFronta
    val historie: HistorieRepository
    val konfigurace: KonfiguraceRepository
    val overeni: OvereniSpojeni                 // ověřovací zpráva (overeni=true), nevzniká tržba
}

sealed interface OtevreniVysledek {
    data class Ok(val core: PokladnaCore, val upozorneni: List<UpozorneniPriOtevreni>) : OtevreniVysledek
    data class Poskozena(val odlozenySoubor: String) : OtevreniVysledek      // K-1: nic se nesmazalo
    data object Chybi : OtevreniVysledek                                      // produkční DB se nezakládá potichu
    data class NovejsiSchema(val verze: Long) : OtevreniVysledek
    data class NesouladProstredi(val vDb: EetEnvironment) : OtevreniVysledek
}
// UpozorneniPriOtevreni: KlonInstalace, RestartRady(posledniVTrezoru), NedokoncenaQr(porad, castka)

interface ProdejService {
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): TrzbaId
    suspend fun rezervujQr(polozky: List<NovaPolozka>, celkem: Halere): RezervaceQr   // R-c
    suspend fun zaplacenoQr(porad: String, celkem: Halere, castHotove: Halere = Halere(0)): TrzbaId   // celkem musí sedět s rezervací
    suspend fun zrusQr(porad: String)
    suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni): TrzbaId
}

interface EetFronta {
    val stav: StateFlow<StavFronty>
    fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby>
    suspend fun zpracuj(spoustec: Spoustec, limit: Duration? = null): VysledekDavky
    suspend fun znovuZaradit(id: TrzbaId)            // ODMITNUTA → CEKA (zásah, audit)
    suspend fun uvolnitBlokaci(blokace: Blokace)     // zásah: udalost(ZASAH_BLOKACE)
}
```

### 3.4 Platformní rozhraní (implementuje `shared`)

```kotlin
interface Hodiny { fun ted(): Long; fun monotonicMs(): Long }

/** Alias bere z DB (tabulka certifikat), E9. */
interface CertifikatProvider { fun aktivni(): StavKlice }
sealed interface StavKlice {
    class Aktivni(val id: Long, val signer: EetSigner, val platnyDo: Long, val otiskSha256: String) : StavKlice
    data object KlicDocasneNedostupny : StavKlice   // iOS před prvním odemčením / prewarming (R19)
    data object Zadny : StavKlice
}

interface EetOdesilac {
    val prostredi: EetEnvironment                    // endpoint výhradně z EetEnvironment (R22)
    fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): SignedMessage
    suspend fun odesli(zprava: SignedMessage, timeoutMs: Long): OdeslaniVysledek
}
fun interface EetOdesilacFactory { fun vytvor(prostredi: EetEnvironment): EetOdesilac }

/** Keystore/Keychain ThisDeviceOnly, mimo DB a mimo zálohu (R-3, K-1). */
interface ZarizeniTrezor {
    fun znackaInstalace(prostredi: EetEnvironment): String?
    fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String)
    fun posledniStavRady(prostredi: EetEnvironment): StavRady?          // iOS: Keychain přežije přeinstalaci
    fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady)         // (rok, Z, posledni)
}

interface PlanovacOdesilani {                        // WorkManager / BGTaskScheduler, fáze 3
    fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration)   // jedinečné jméno práce pro každé prostředí
    fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long)  // pro PLAYGROUND potlačeno
    fun zrusUpozorneni(prostredi: EetEnvironment)
}
interface Konektivita { val dostupna: Flow<Boolean> }
data class PolitikaProstredi(val povolena: Set<EetEnvironment>)
```

### 3.5 Otevření DB (`PokladnaCore.otevri`)

Pořadí kroků. API je dostupné až po posledním z nich (K3):

1. **iOS:** volat až při `UIApplication.isProtectedDataAvailable` (jinak počkat na `protectedDataDidBecomeAvailable`). Soubory DB (`.db`, `-wal`, `-shm`) i adresář mají `NSFileProtectionCompleteUntilFirstUserAuthentication`, leží v Application Support a adresář má `isExcludedFromBackup` (R19, R-3). **Android:** aplikace není direct-boot aware, takže DB v úložišti chráněném heslem je dostupná po prvním odemčení.
2. **Driver bez mazání:** Android `SupportSQLiteOpenHelper.Callback.onCorruption` přepsat. Výchozí implementace soubor smaže. Místo toho soubor přejmenovat na `pokladna-<prostredi>.db.poskozena-<čas>` (včetně `-wal`/`-shm`) a vrátit `Poskozena`. Totéž platí pro iOS a JVM (K-1).
3. **Pragmy a jejich zpětné čtení:** `foreign_keys=1`, `journal_mode=wal`, `synchronous=2` (FULL), `recursive_triggers=1`. Při neshodě chyba.
   - Android: `SQLiteDatabase.OpenParams.Builder().setJournalMode("WAL").setSynchronousMode("FULL")` (API 28+), protože framework si `synchronous` u WAL nastavuje sám;
   - iOS: `DatabaseConfiguration.Extended(foreignKeyConstraints = true, synchronousFlag = FULL)` + PRAGMA, zvážit `fullfsync=1` (R15);
   - JVM: `Properties`.
   - Ruční nebo instrumentovaný kontrolní bod na Androidu 12 (R-g).
4. **`PRAGMA quick_check`** = `ok`, jinak krok 2 (odložit soubor, `Poskozena`).
5. **Verze:** `user_version` > verze kódu → `NovejsiSchema`. Nižší verze: snímek `VACUUM INTO pokladna-<prostredi>.db.pred-migraci-v<N>`, pak `Schema.migrate` v transakci (R-f).
6. **Prostředí:** chybí-li `db_info`, **nezakládat potichu** a vrátit `Chybi`. Onboarding se zeptá, zda se aplikace už dřív používala (obnova ze zálohy) a na Z. Výjimkou je debug a `JEN_OVERENI`, kde lze založit rovnou. `db_info.prostredi` ≠ očekávané → `NesouladProstredi`.
7. **Klon a restart řady:**
   - `db_info.instalace` ≠ `trezor.znackaInstalace` vede na upozornění `KlonInstalace` (DB z jiného zařízení nebo instalace) a postup R9;
   - `trezor.posledniStavRady` > stav v DB vede na `RestartRady` (iOS po přeinstalaci) a postup R9 (R-3, K-1).
8. **Obnova po pádu:** `prerusitBezici` (`PROBIHA → PRERUSENO`) + `udalost` za každý pokus. Nedokončená QR rezervace → upozornění `NedokoncenaQr`.
9. Vrátit `Ok`. `shared` pak spustí `fronta.zpracuj(START)`.

---

## 4. Datový model a schéma v1

### 4.1 Mapování `06` kap. 12.1 na tabulky

| Entita (12.1) | Tabulka | Fáze | Poznámka |
|---|---|---|---|
| – | `db_info` | 2 | prostředí a režim DB (neměnné), UUID instalace |
| `Prodejce` | `prodejce` | 2 | údaje pro účtenku, IBAN pro QR |
| `Pokladna` | `pokladna` | 2 | EIČ, EJ, `id_pokl`, Z, mezní doba |
| `Certifikat` | `certifikat` | 2 | alias, veřejný DER, OID politiky, platnost, otisk. **Klíč nikdy.** |
| `CiselnaRada` | `ciselna_rada`, `cislo_dokladu`, `rezervace_qr`, `rezervace_polozka` | 2 | každé přidělené číslo včetně propadlých; QR rezervace s částkou (R-c) |
| `Trzba` | `trzba` | 2 | VS = `porad_cis`; storno → původní |
| `Polozka` | `polozka` | 2 | `predvolba_id` až ve fázi 4, `ext_*` až v2 |
| `PokusOdeslani` | `pokus_odeslani`, `varovani` | 2 | |
| – | `udalost` | 2 | audit, append-only |
| – | `nastaveni` | 2 | jen UI preference |
| – | `predvolba` | 4 | F-01 |
| `VydanaUctenka` | `vydana_uctenka` | 4 | |
| `Uzaverka` | `uzaverka` | 4 | neměnný snímek (D-1) |

### 4.2 Konvence

- Částky jsou `INTEGER` v haléřích, časy `INTEGER` v sekundách od epochy. Výčty `TEXT` + CHECK, booleany 0/1.
- `AUTOINCREMENT` u tabulek, na které odkazuje export nebo záloha.
- **Žádné `INSERT OR REPLACE` ani `REPLACE` u evidence.** U konfigurace jen `INSERT … ON CONFLICT DO UPDATE`. `REPLACE` maže řádky a bez `recursive_triggers` obchází triggery mazání. Hlídá to CI (grep nad `core/src/**/sqldelight`) a test (R-1).
- „Aktuální rok“ pro mazání = `max(rok)` z `ciselna_rada`. Bez hodin a bez časové zóny v SQL (sjednoceno s `PragueTime`).

### 4.3 DDL – jádro (fáze 2)

**`DbInfo.sq`**

```sql
CREATE TABLE db_info (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  prostredi TEXT NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  rezim TEXT NOT NULL CHECK (rezim IN ('PLNY', 'JEN_OVERENI')),   -- R22: release + playground = JEN_OVERENI
  instalace TEXT NOT NULL,
  vytvoreno INTEGER NOT NULL,
  CHECK (rezim = 'PLNY' OR prostredi = 'PLAYGROUND')
);
CREATE TRIGGER db_info_nemenne BEFORE UPDATE OF id, prostredi, rezim, vytvoreno ON db_info
BEGIN SELECT RAISE(ABORT, 'db_info je nemenne'); END;
CREATE TRIGGER db_info_jediny BEFORE INSERT ON db_info WHEN EXISTS (SELECT 1 FROM db_info)
BEGIN SELECT RAISE(ABORT, 'db_info uz existuje'); END;                 -- chrání i před OR REPLACE
CREATE TRIGGER db_info_nemazat BEFORE DELETE ON db_info
BEGIN SELECT RAISE(ABORT, 'db_info nelze smazat'); END;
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
  vychozi_popis TEXT,
  iban TEXT CHECK (iban IS NULL OR length(iban) BETWEEN 15 AND 34),   -- mod 97 v aplikaci (D-2)
  qr_zprava TEXT CHECK (qr_zprava IS NULL OR (instr(qr_zprava, '*') = 0 AND length(qr_zprava) <= 60)),  -- SPAYD MSG
  zmeneno INTEGER NOT NULL
);

CREATE TABLE pokladna (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  eic_popl TEXT NOT NULL CHECK (substr(eic_popl, 1, 2) = 'CZ' AND length(eic_popl) BETWEEN 10 AND 12),
  id_jednotky INTEGER NOT NULL CHECK (id_jednotky BETWEEN 1 AND 999999999),
  id_pokl TEXT NOT NULL CHECK (length(id_pokl) BETWEEN 1 AND 20),
  cislo_zarizeni INTEGER NOT NULL CHECK (cislo_zarizeni BETWEEN 0 AND 9),
  mezni_doba_ms INTEGER NOT NULL CHECK (mezni_doba_ms >= 2000),
  zmeneno INTEGER NOT NULL
);
-- Z = 0 právě v playgroundu (R8); stejný trigger i BEFORE UPDATE OF cislo_zarizeni
CREATE TRIGGER pokladna_z_insert BEFORE INSERT ON pokladna
WHEN (NEW.cislo_zarizeni = 0) != ((SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND')
BEGIN SELECT RAISE(ABORT, 'cislo zarizeni neodpovida prostredi'); END;
CREATE TRIGGER pokladna_z_update BEFORE UPDATE OF cislo_zarizeni ON pokladna
WHEN (NEW.cislo_zarizeni = 0) != ((SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND')
BEGIN SELECT RAISE(ABORT, 'cislo zarizeni neodpovida prostredi'); END;

CREATE TABLE nastaveni (klic TEXT NOT NULL PRIMARY KEY, hodnota TEXT NOT NULL);   -- nikdy tajemství
```

Validace v aplikaci (`core.konfigurace`):

- **EIČ** podle `EetValidation.EIC` + kontrolní součet (K5):
  - 8 číslic = IČO, mod 11;
  - 10 číslic = RČ, mod 11;
  - 9 číslic = RČ před rokem 1954 nebo VČP, jen formát.
- **IBAN** mod 97. Změna IBAN vyžaduje ověřený PIN (`shared`) a zapíše `udalost(ZMENA_PRODEJCE)` (D-2).
- **PIN** se v DB neukládá (R14).

**`Certifikat.sq`**

```sql
CREATE TABLE certifikat (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  alias TEXT NOT NULL UNIQUE CHECK (alias GLOB 'eet-*'),     -- eet-{prostredi}-{otisk16} (E9)
  der BLOB NOT NULL CHECK (length(der) BETWEEN 300 AND 8192),
  otisk_sha256 TEXT NOT NULL UNIQUE CHECK (length(otisk_sha256) = 64),
  subjekt TEXT NOT NULL,
  eic TEXT,
  politika_oid TEXT NOT NULL,                                -- R-4
  platny_od INTEGER NOT NULL,
  platny_do INTEGER NOT NULL,
  importovan INTEGER NOT NULL,
  aktivni INTEGER NOT NULL DEFAULT 0 CHECK (aktivni IN (0, 1)),
  CHECK (platny_do > platny_od)
);
CREATE UNIQUE INDEX certifikat_jeden_aktivni ON certifikat (aktivni) WHERE aktivni = 1;
CREATE TRIGGER certifikat_nemenny
BEFORE UPDATE OF alias, der, otisk_sha256, subjekt, eic, politika_oid, platny_od, platny_do, importovan ON certifikat
BEGIN SELECT RAISE(ABORT, 'certifikat je nemenny'); END;
```

**`CiselnaRada.sq`**

```sql
CREATE TABLE ciselna_rada (
  rok INTEGER NOT NULL CHECK (rok BETWEEN 2026 AND 2099),
  zarizeni INTEGER NOT NULL CHECK (zarizeni BETWEEN 0 AND 9),
  posledni INTEGER NOT NULL CHECK (posledni BETWEEN 0 AND 9999999),
  PRIMARY KEY (rok, zarizeni)
);
CREATE TRIGGER rada_neklesa BEFORE UPDATE OF posledni ON ciselna_rada WHEN NEW.posledni < OLD.posledni
BEGIN SELECT RAISE(ABORT, 'ciselna rada nesmi klesnout'); END;
CREATE TRIGGER rada_nemazat BEFORE DELETE ON ciselna_rada
WHEN OLD.rok >= (SELECT max(rok) FROM ciselna_rada)
BEGIN SELECT RAISE(ABORT, 'radu aktualniho roku nelze smazat'); END;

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
  CHECK ((stav = 'PROPADLO') = (duvod_propadnuti IS NOT NULL)),
  CHECK (stav != 'REZERVOVANO' OR ucel = 'QR')
);
CREATE UNIQUE INDEX cislo_jedna_rezervace ON cislo_dokladu (stav) WHERE stav = 'REZERVOVANO';   -- R10
CREATE TRIGGER cislo_identita_nemenna
BEFORE UPDATE OF porad_cis, rok, zarizeni, poradi, ucel, pridelen ON cislo_dokladu
BEGIN SELECT RAISE(ABORT, 'identita cisla je nemenna'); END;
CREATE TRIGGER cislo_konecny_stav BEFORE UPDATE OF stav, uzavren, duvod_propadnuti ON cislo_dokladu
WHEN OLD.stav != 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'cislo dokladu je uzavrene'); END;
CREATE TRIGGER cislo_nemazat BEFORE DELETE ON cislo_dokladu
WHEN OLD.stav = 'REZERVOVANO' OR OLD.rok >= (SELECT max(rok) FROM ciselna_rada)
BEGIN SELECT RAISE(ABORT, 'cislo nelze smazat'); END;

-- R-c: QR rezervace nese částku (ta je v QR) a rozpracované položky
CREATE TABLE rezervace_qr (
  porad_cis TEXT NOT NULL PRIMARY KEY REFERENCES cislo_dokladu (porad_cis),
  castka INTEGER NOT NULL CHECK (castka > 0)
);
CREATE TABLE rezervace_polozka (
  porad_cis TEXT NOT NULL REFERENCES rezervace_qr (porad_cis) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL,
  mnozstvi_tisicin INTEGER NOT NULL,
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,
  PRIMARY KEY (porad_cis, poradi)
);
```

`rezervace_qr` zůstává i po uzavření rezervace (částka propadlého čísla patří do exportu mezer). `rezervace_polozka` se po uzavření smaže.

**`Trzba.sq`**

```sql
CREATE TABLE trzba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  prostredi TEXT NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  typ TEXT NOT NULL CHECK (typ IN ('PRODEJ', 'STORNO')),
  porad_cis TEXT NOT NULL UNIQUE REFERENCES cislo_dokladu (porad_cis),
  eic_popl TEXT NOT NULL,                  -- kopie z Data; autoritativní je data_xml
  id_jednotky INTEGER NOT NULL,
  id_pokl TEXT NOT NULL,
  dat_trzby INTEGER NOT NULL,
  celk_trzba INTEGER NOT NULL CHECK (abs(celk_trzba) < 10000000000),
  castka_hotove INTEGER NOT NULL,          -- lokální rozpad (06 kap. 5.2 bod 4), opravitelný s auditem
  castka_qr INTEGER NOT NULL,
  data_xml TEXT NOT NULL CHECK (substr(data_xml, 1, 9) = '<v4:Data ' AND length(data_xml) <= 2048),
  puvodni_trzba_id INTEGER REFERENCES trzba (id),
  stav_eet TEXT NOT NULL DEFAULT 'CEKA' CHECK (stav_eet IN ('CEKA', 'POTVRZENA', 'ODMITNUTA')),
  pok TEXT,
  dat_prij INTEGER,
  dalsi_pokus_po INTEGER,
  vytvoreno INTEGER NOT NULL,
  CHECK (castka_hotove + castka_qr = celk_trzba),
  CHECK (
    (typ = 'PRODEJ' AND celk_trzba > 0 AND castka_hotove >= 0 AND castka_qr >= 0 AND puvodni_trzba_id IS NULL)
    OR (typ = 'STORNO' AND celk_trzba < 0 AND castka_hotove <= 0 AND castka_qr <= 0 AND puvodni_trzba_id IS NOT NULL)
  ),
  CHECK ((stav_eet = 'POTVRZENA') = (pok IS NOT NULL)),
  CHECK (pok IS NULL OR (length(pok) = 39 AND dat_prij IS NOT NULL))
);
CREATE INDEX trzba_fronta ON trzba (dat_trzby, id) WHERE stav_eet = 'CEKA';
CREATE INDEX trzba_cas ON trzba (dat_trzby, id);
CREATE INDEX trzba_storna ON trzba (puvodni_trzba_id) WHERE puvodni_trzba_id IS NOT NULL;

-- vznik: vždy CEKA, prostředí a režim DB, číslo POUZITO se správným účelem
CREATE TRIGGER trzba_vznik BEFORE INSERT ON trzba
BEGIN
  SELECT RAISE(ABORT, 'trzba vznika jen jako CEKA') WHERE NEW.stav_eet != 'CEKA';
  SELECT RAISE(ABORT, 'prostredi trzby neodpovida databazi')
   WHERE NEW.prostredi IS NOT (SELECT prostredi FROM db_info WHERE id = 1);
  SELECT RAISE(ABORT, 'databaze jen pro overeni')
   WHERE (SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY';
  SELECT RAISE(ABORT, 'cislo dokladu neni pouzito nebo neodpovida typu')
   WHERE NOT EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = NEW.porad_cis AND c.stav = 'POUZITO'
                     AND ((NEW.typ = 'PRODEJ' AND c.ucel IN ('HOTOVE', 'QR')) OR (NEW.typ = 'STORNO' AND c.ucel = 'STORNO')));
END;

CREATE TRIGGER trzba_data_nemenna
BEFORE UPDATE OF prostredi, typ, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, celk_trzba,
                 data_xml, puvodni_trzba_id, vytvoreno ON trzba
BEGIN SELECT RAISE(ABORT, 'data trzby jsou nemenna'); END;

CREATE TRIGGER trzba_potvrzena_konecna BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN OLD.stav_eet = 'POTVRZENA'
BEGIN SELECT RAISE(ABORT, 'potvrzena trzba je konecna'); END;

-- D-1: POTVRZENA jen s pokusem PRIJATO se stejným POK
CREATE TRIGGER trzba_potvrzeni_s_pokusem BEFORE UPDATE OF stav_eet, pok ON trzba
WHEN NEW.stav_eet = 'POTVRZENA' AND NOT EXISTS (
  SELECT 1 FROM pokus_odeslani p WHERE p.trzba_id = NEW.id AND p.stav = 'PRIJATO' AND p.pok = NEW.pok)
BEGIN SELECT RAISE(ABORT, 'potvrzeni bez prijateho pokusu'); END;

-- 13 bod 23 a D-1: mazat jen potvrzené a jen roky před aktuálním (export řeší fáze 4)
CREATE TRIGGER trzba_mazani BEFORE DELETE ON trzba
WHEN OLD.stav_eet != 'POTVRZENA'
  OR (SELECT rok FROM cislo_dokladu WHERE porad_cis = OLD.porad_cis) >= (SELECT max(rok) FROM ciselna_rada)
BEGIN SELECT RAISE(ABORT, 'trzbu nelze smazat'); END;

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

**`Polozka.sq`**

```sql
CREATE TABLE polozka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100),
  mnozstvi_tisicin INTEGER NOT NULL CHECK (mnozstvi_tisicin != 0),
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,
  UNIQUE (trzba_id, poradi)
  -- fáze 4 (stále v1): predvolba_id INTEGER REFERENCES predvolba (id) ON DELETE SET NULL
);
CREATE TRIGGER polozka_nemenna BEFORE UPDATE ON polozka
BEGIN SELECT RAISE(ABORT, 'polozky jsou nemenne'); END;
```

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
  duvod TEXT CHECK (duvod IN (
     'KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST',               -- LOKALNI_CHYBA
     'POK_NEPLATNY', 'UUID_NESOUHLASI', 'TEST_PRIZNAK', 'OVERENI_V_OSTREM',       -- NEPLATNA_ODPOVED
     'FAULT_SERVER', 'FAULT_CLIENT',                                              -- SOAP Fault (R20)
     'TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML', 'TELO_PRILIS_VELKE')),     -- NEDORUCENO
  kod_chyby INTEGER,                       -- kód FS (−1, 2…8)
  text TEXT CHECK (text IS NULL OR length(text) <= 300),   -- text FS, nebo třída výjimky; surový neplatný POK zkrácený
  pok TEXT,
  dat_prij INTEGER,
  test INTEGER CHECK (test IN (0, 1)),
  http_status INTEGER,
  transaction_id TEXT CHECK (transaction_id IS NULL OR length(transaction_id) <= 64),
  trvani_ms INTEGER,
  velikost_b INTEGER,
  odchylka_casu_s INTEGER,
  podpis_overen INTEGER CHECK (podpis_overen IN (0, 1)),   -- D-8, fáze 5; NULL = neověřováno
  ukonceno INTEGER,
  CHECK ((stav = 'PROBIHA') = (ukonceno IS NULL)),
  CHECK ((stav = 'PRIJATO') = (pok IS NOT NULL)),
  CHECK (stav NOT IN ('LOKALNI_CHYBA', 'NEPLATNA_ODPOVED') OR duvod IS NOT NULL)
);
CREATE UNIQUE INDEX pokus_jeden_bezici ON pokus_odeslani (trzba_id) WHERE stav = 'PROBIHA';
CREATE UNIQUE INDEX pokus_jeden_prvni ON pokus_odeslani (trzba_id)
  WHERE prvni_zaslani = 1 AND stav != 'LOKALNI_CHYBA';
CREATE INDEX pokus_trzba ON pokus_odeslani (trzba_id, id);

-- ukončený pokus je nemenný; jediná výjimka: pozdní POK u přerušeného pokusu (K3)
CREATE TRIGGER pokus_konecny BEFORE UPDATE ON pokus_odeslani
WHEN OLD.stav != 'PROBIHA' AND NOT (OLD.stav = 'PRERUSENO' AND NEW.stav = 'PRIJATO')
BEGIN SELECT RAISE(ABORT, 'ukonceny pokus je nemenny'); END;

CREATE TABLE varovani (
  pokus_id INTEGER NOT NULL REFERENCES pokus_odeslani (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  kod INTEGER NOT NULL,
  text TEXT NOT NULL,
  PRIMARY KEY (pokus_id, poradi)
);
```

**`Udalost.sq`**

```sql
CREATE TABLE udalost (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  cas INTEGER NOT NULL,
  typ TEXT NOT NULL CHECK (typ IN (
    'ZMENA_POKLADNY', 'ZMENA_PRODEJCE', 'CERTIFIKAT_IMPORT', 'CERTIFIKAT_AKTIVACE',
    'OBNOVA_ZALOHY', 'KLON_INSTALACE', 'RESTART_RADY', 'CISLO_PROPADLO', 'OPRAVA_PLATBY',
    'PRERUSENY_POKUS', 'BLOKACE', 'ZASAH_BLOKACE', 'ZASAH_ODMITNUTA', 'PRVNI_POKUS_BLOKOVAN',
    'NEPLATNA_ODPOVED', 'ODCHYLKA_CASU', 'MIGRACE')),
  detail TEXT                              -- k=v;k=v z povoleného seznamu klíčů (D-3)
);
CREATE TRIGGER udalost_append_only_u BEFORE UPDATE ON udalost
BEGIN SELECT RAISE(ABORT, 'udalost je jen pro pripis'); END;
CREATE TRIGGER udalost_append_only_d BEFORE DELETE ON udalost
BEGIN SELECT RAISE(ABORT, 'udalost je jen pro pripis'); END;   -- fáze 4: výjimka pro roční mazání po exportu
```

### 4.4 DDL – fáze 4 (stále v1)

Tabulky `predvolba`, `vydana_uctenka` a `uzaverka` z verze 1 tohoto dokumentu beze změny, s doplněním:

- `uzaverka`: trigger BEFORE UPDATE/DELETE → RAISE (neměnný doklad, D-1);
- `polozka.predvolba_id`;
- trigger pro roční mazání navázaný na potvrzený export;
- výjimka v `udalost_append_only_d`.

Přijdou s UI, zatím úpravou v1 (R12). Kdyby už existoval distribuovaný build, přijdou jako migrace.

### 4.5 Dotazy (labely `.sq`)

| Soubor | Labely |
|---|---|
| `DbInfo` | `vlozit`, `nacist`, `novaInstalace` |
| `Konfigurace` | `prodejce`, `ulozitProdejce` / `ulozitPokladnu` (`ON CONFLICT(id) DO UPDATE`), `pokladna`, `nastaveni`, `ulozitNastaveni` |
| `Certifikat` | `vlozit`, `aktivni`, `deaktivovatVse`, `aktivovat`, `podleAliasu`, `podleOtisku`, `vsechny` |
| `CiselnaRada` | `zalozitRadu` (`INSERT OR IGNORE`, jen nová řada), `zvysitRadu`, `posledniVRade`, `stavRad`, `vlozitCislo`, `pouzitRezervaci`, `propadnout`, `otevrenaRezervace`, `vlozitRezervaci`, `vlozitRezervacniPolozku`, `smazatRezervacniPolozky`, `propadlaVObdobi` (s důvodem, časem a částkou), `pouzitaZarizeni` |
| `Trzba` | `vlozit`, `posledniId`, `podleId`, `podlePoradCis`, `dalsiKOdeslani`, `dalsiKOdeslaniBezBackoffu` (obě s `NOT EXISTS (… pokus_odeslani … stav = 'PROBIHA')`, K2), `potvrdit` (`WHERE id = ? AND stav_eet != 'POTVRZENA'`), `neuspech` / `odmitnout` (`… AND stav_eet = 'CEKA'`), `znovuZaradit` (`… = 'ODMITNUTA'`), `souhrnFronty`, `historie` (keyset), `stornaKTrzbe`, `opravitZpusobPlatby` |
| `Pokus` | `existujeOdeslany` (`stav != 'LOKALNI_CHYBA'`), `bezi`, `zahajit`, `naLokalniChybu` (`… WHERE id = ? AND stav = 'PROBIHA'`), `ukoncit` (`… AND stav = 'PROBIHA'`), `prijatoPozde` (`… AND stav = 'PRERUSENO'`), `prerusit` (jeden), `prerusitBezici` (všechny, při otevření), `vlozitVarovani`, `posledniUkoncene` (pro blokace, bez `PRERUSENO` a `KLIC_DOCASNE_NEDOSTUPNY`), `podleTrzby`, `pocetPokusu` |
| `Udalost` | `zapsat`, `posledniTypu`, `seznam`, `historieObnov` |

Podmíněné UPDATE musí změnit přesně jeden řádek (návratová hodnota mutátoru), jinak výjimka a rollback.

### 4.6 Zdůvodnění klíčových voleb

- **`data_xml` je autoritativní** (R2): řetězec z `EetXml.dataElement(...)` se při odeslání nikdy znovu neserializuje. Shodu se sloupci hlídá test a při obnově se kontroluje parsováním (kap. 6.6).
- **Stav tržby je souhrn, detail je v pokusech.** `pok`/`dat_prij` jsou na tržbě kvůli CHECK a zobrazení, konzistenci s pokusem vynucuje trigger (D-1).
- **Storno** odkazuje na původní tržbu jen lokálně (`03` kap. 2.3). Trigger hlídá vazbu na prodej a součet.
- **Neplatná odpověď** se ukládá jako `NEPLATNA_ODPOVED` s `duvod`. Surový POK jde zkrácený do `text`, protože CHECK `(stav = 'PRIJATO') = (pok IS NOT NULL)` brání uložit neplatný POK jako POK.

---

## 5. Stavový automat fronty EET

### 5.1 Stavy

Tržba (`trzba.stav_eet`):

```mermaid
stateDiagram-v2
  [*] --> CEKA: prodej / Zaplaceno / storno (tx: číslo POUZITO + tržba + položky)
  CEKA --> CEKA: −1/8, Fault Server, síť, timeout, 5xx, neplatná odpověď, kód 4, přerušeno, lokální chyba
  CEKA --> POTVRZENA: platný POK (UUID sedí, test odpovídá prostředí)
  CEKA --> ODMITNUTA: 2/3/6/7, jiný kladný kód, Fault Client
  ODMITNUTA --> POTVRZENA: pozdní POK dřívějšího pokusu (K3)
  ODMITNUTA --> CEKA: zásah uživatele (znovuZaradit, audit)
  POTVRZENA --> [*]
```

Pokus (`pokus_odeslani.stav`):

```mermaid
stateDiagram-v2
  [*] --> PROBIHA: tx zabrání (prvni, uuid, dat_odesl) – K1
  PROBIHA --> LOKALNI_CHYBA: podpis/sestavení selhalo, nic neodešlo
  PROBIHA --> PRIJATO
  PROBIHA --> DOCASNA_CHYBA
  PROBIHA --> NEDORUCENO
  PROBIHA --> NEPLATNA_ODPOVED
  PROBIHA --> ODMITNUTO
  PROBIHA --> PRERUSENO: finally po zrušení / otevření DB po pádu
  PRERUSENO --> PRIJATO: pozdní POK (K3)
```

### 5.2 Klasifikace výsledku

Předpokládá E1–E6 (kap. 10).

| Výsledek | Pokus (stav / `duvod`) | Tržba | Dávka a blokace |
|---|---|---|---|
| `Prijato`: POK podle `EetValidation.POK`, `uuid_zpravy` přítomné a shodné, `test` odpovídá prostředí (PG `true` + `-ff`, produkce bez `test`, ne `-ff`) | `PRIJATO` + `varovani` | `POTVRZENA` | pokračuje; reset globálního backoffu; zrušit upozornění 24 h, pokud nic nečeká |
| `Prijato`, POK prázdný nebo neplatný | `NEPLATNA_ODPOVED` / `POK_NEPLATNY` | `CEKA`, backoff tržby | pokračuje, `udalost` |
| `Prijato`, jiné nebo chybějící UUID | `NEPLATNA_ODPOVED` / `UUID_NESOUHLASI` | `CEKA`, backoff tržby | pokračuje, `udalost` |
| `test=true` v produkci, chybějící `test` v PG, `OverenoOk` u ostré zprávy | `NEPLATNA_ODPOVED` / `TEST_PRIZNAK`, `OVERENI_V_OSTREM` | `CEKA` | **okamžitý konec dávky + blokace `ODPOVED_PROSTREDI`** (R-b) |
| `DocasnaChyba` −1 (a −2…−999); UUID v `Chyba` je volitelné, pokud je a nesedí → `UUID_NESOUHLASI` | `DOCASNA_CHYBA` | `CEKA` | globální backoff (min. 1 min), konec dávky |
| `DocasnaChyba` 8 | `DOCASNA_CHYBA` | `CEKA` + **hned backoff tržby** | **zkusit ještě jednu další tržbu**; skončí-li i ta −1/8 → globální backoff a konec dávky (K6) |
| SOAP Fault `Server`/`Receiver` | `DOCASNA_CHYBA` / `FAULT_SERVER` | `CEKA` | jako −1 (R20); opakuje se se stejnými Daty |
| `Nedoruceno`: timeout, síť, 5xx bez Fault, 3xx, ne-XML, tělo > 64 kB | `NEDORUCENO` / `TIMEOUT`, `SIT`, `HTTP`, `REDIRECT`, `NENI_XML`, `TELO_PRILIS_VELKE` | `CEKA` | globální backoff, konec dávky |
| `Odmitnuto` 4 (podpis) | `ODMITNUTO`, kód 4 | **`CEKA`** (K5) | konec dávky, blokace `CERTIFIKAT_ODMITNUT` |
| `Odmitnuto` 6 (struktura EIČ) | `ODMITNUTO`, kód 6 | `ODMITNUTA` (EIČ je v neměnných Datech) | konec dávky, blokace `EIC` |
| `Odmitnuto` 2, 3, 7, jiný kladný kód, Fault `Client`/`Sender` nebo nerozpoznaný | `ODMITNUTO` (/ `FAULT_CLIENT`) | `ODMITNUTA` | konec dávky; 2× po sobě stejný kód → blokace `SYSTEMOVA` |
| klíč dočasně nedostupný (iOS −25308, prewarming; zjistí provider nebo podpis) | bez pokusu, nebo `LOKALNI_CHYBA` / `KLIC_DOCASNE_NEDOSTUPNY` | `CEKA` | **neblokuje**; konec dávky, přeplánovat za 1 min (R19) |
| klíč chybí, podpis selhal | `LOKALNI_CHYBA` / `KLIC_CHYBI`, `PODPIS` | `CEKA` | blokace `PODPIS` |
| zpráva > 12 kB | `LOKALNI_CHYBA` / `VELIKOST` | `CEKA` | blokace `SYSTEMOVA` (chyba kódu) |
| (bez pokusu) chybí aktivní certifikát nebo je prošlý | – | `CEKA` | blokace `CERT_NEPOUZITELNY` (výjimka R-6) |

**Varování nebrání přijetí** (`03` kap. 3.3, bod 5).

### 5.3 Blokace (K4)

Blokace se **odvozují z DB** (posledních ukončených pokusů, `udalost` a `certifikat`), takže přežijí restart. Neperzistentní je jen politika buildu.

| Blokace | Platí, když | Uvolní |
|---|---|---|
| `CERT_NEPOUZITELNY` | žádný aktivní certifikát, nebo `platny_do ≤ ted + 10 min` | import a aktivace certifikátu. **R-6:** naznačuje-li poslední `odchylka_casu_s`, že hodiny zařízení jdou napřed natolik, že na serveru certifikát ještě platí, pustí se jeden pokus za dávku. |
| `CERTIFIKAT_ODMITNUT` | poslední relevantní pokus = `ODMITNUTO` kód 4 a jeho `certifikat_id` = aktivní | změna aktivního certifikátu, nebo `udalost(ZASAH_BLOKACE)` novější než pokus |
| `PODPIS` | poslední relevantní pokus = `LOKALNI_CHYBA` (`KLIC_CHYBI`, `PODPIS`) se stejným certifikátem | změna certifikátu nebo zásah |
| `EIC` | poslední relevantní pokus = `ODMITNUTO` kód 6 a `eic_popl` jeho tržby = `pokladna.eic_popl` | změna EIČ v konfiguraci nebo zásah |
| `SYSTEMOVA` | poslední 2 relevantní pokusy `ODMITNUTO` se stejným kódem (2/3/7/`FAULT_CLIENT`), nebo `VELIKOST`, a verze aplikace v `udalost(BLOKACE)` = aktuální | aktualizace aplikace nebo zásah |
| `ODPOVED_PROSTREDI` | poslední relevantní pokus = `NEPLATNA_ODPOVED` (`TEST_PRIZNAK`, `OVERENI_V_OSTREM`) | zásah (po kontrole) nebo aktualizace |
| `PROSTREDI_NEPOVOLENO` | prostředí DB není v `PolitikaProstredi` | – |

„Relevantní pokus“ = ukončený, ne `PRERUSENO`, ne `KLIC_DOCASNE_NEDOSTUPNY`, novější než poslední `ZASAH_BLOKACE`. Pokus `PRIJATO` blokaci ruší.

**Při blokaci tržba vzniká vždy.** Neprovede se ani první pokus nové tržby: zapíše se `udalost(PRVNI_POKUS_BLOKOVAN)` a UI ukáže výrazné varování. Bez platného certifikátu by pokus stejně skončil chybou 4.

### 5.4 Přechody a transakce

| # | Událost | Zápis do DB (jedna transakce) | Po commitu |
|---|---|---|---|
| T1 | Prodej hotově | číslo `POUZITO` (kap. 6.2) → `TrzbaData` → validace oblasti Data (`EetValidation` jen atributy Data, ne hlavičky) → `data_xml` → INSERT `trzba` + `polozka` → `trezor.ulozStavRady` (po commitu, chyba trezoru prodej neruší) | T4 (`PRODEJ`), není-li blokace |
| T2 | QR zobrazen | číslo `REZERVOVANO` + `rezervace_qr` (částka) + `rezervace_polozka` | – |
| T2a | Zaplaceno | kontrola `celkem == rezervace_qr.castka` (jinak chyba, R-c) → `pouzitRezervaci` → INSERT `trzba` (`dat_trzby` = teď) + `polozka` (z rezervace) → smazat `rezervace_polozka` | T4 |
| T2b | Zrušit | `propadnout(ZRUSENO)` + smazat `rezervace_polozka` + `udalost(CISLO_PROPADLO)` | – |
| T3 | Storno | číslo `POUZITO` (účel `STORNO`) + INSERT `trzba` (`STORNO`) | T4 |
| T4 | **Zabrání** (K1) | tržba `CEKA` ∧ žádný `PROBIHA` → `prvni = !existujeOdeslany`, nové UUID, `dat_odesl` = teď → INSERT pokus `PROBIHA` (`certifikat_id`, `spoustec`). Porušení unikátního indexu → `UzBezi` (výjimka nesmí shodit dávku). | podpis mimo transakci |
| T4a | Podpis selhal | `naLokalniChybu` (`PROBIHA → LOKALNI_CHYBA`, `duvod`) | blokace podle 5.3 / přeplánování |
| T5 | `PRIJATO` | `ukoncit` (nebo `prijatoPozde` u `PRERUSENO`) + `varovani` → `potvrdit` (`stav_eet != 'POTVRZENA'`); případně `udalost(ODCHYLKA_CASU)` | emit stav, zrušit upozornění |
| T6 | dočasné / nedoručeno / neplatná odpověď | `ukoncit` + `neuspech` (`dalsi_pokus_po`) | backoff |
| T7 | `ODMITNUTO` | `ukoncit` + (`odmitnout`, ne u kódu 4) + `udalost(BLOKACE)` | konec dávky |
| T8 | Otevření DB | `prerusitBezici` + `udalost(PRERUSENY_POKUS)` | kap. 3.5 |
| T9 | Zrušení / výjimka během pokusu | `finally` v `NonCancellable`: `prerusit(id)` | – |
| T10 | Zásah | `znovuZaradit` nebo `udalost(ZASAH_BLOKACE)` | fronta `RUCNE` |

**Pravidlo `prvni_zaslani`** (R24): `true`, právě když neexistuje pokus, který mohl opustit zařízení (stav ≠ `LOKALNI_CHYBA`). Vynucuje ho i index `pokus_jeden_prvni`. Mezi T4 a podpisem `dat_odesl` stárne jen o milisekundy.

### 5.5 Algoritmus (pseudokód)

```kotlin
suspend fun zpracuj(spoustec: Spoustec, limit: Duration?): VysledekDavky {
    if (!davka.tryLock()) { znovu = true; return UZ_BEZI }          // slévání spouštěčů
    try {
        var v: VysledekDavky
        do { znovu = false; v = jednaDavka(spoustec, limit) } while (v == HOTOVO && znovu)
        return v
    } finally { davka.unlock() }
}

private suspend fun jednaDavka(spoustec: Spoustec, limit: Duration?): VysledekDavky {
    val konec = limit?.let { hodiny.monotonicMs() + it.inWholeMilliseconds }
    var posledniByla8 = false
    while (true) {
        if (konec != null && konec - hodiny.monotonicMs() < timeoutOpakovani + REZERVA_MS) return LIMIT
        blokace.vyhodnot()?.let { return BLOKOVANO(it) }
        val t = repo.dalsiKOdeslani(hodiny.ted(), bezBackoffu = spoustec == RUCNE) ?: return HOTOVO   // K2
        val v = odesliJednu(t, spoustec, timeoutOpakovani)
        when {
            v is Vysledek.Prijato || v is Vysledek.UzBezi -> posledniByla8 = false
            v is Vysledek.NeplatnaOdpoved && !v.kriticka -> posledniByla8 = false
            v is Vysledek.Docasna && v.kod == 8 && !posledniByla8 -> posledniByla8 = true        // K6
            v is Vysledek.Docasna || v is Vysledek.Nedoruceno ->
                { backoff.zvys(v); planovac.naplanuj(prostredi, backoff.dalsi()); return CEKA_NA_SIT }
            v is Vysledek.KlicDocasneNedostupny -> { planovac.naplanuj(prostredi, 1.minutes); return CEKA_NA_ODEMCENI }
            else -> return KONEC   // Odmitnuto, kritická NeplatnaOdpoved, Blokovano; blokace se odvodí z DB
        }
    }
}

suspend fun odesliJednu(t: TrzbaKOdeslani, spoustec: Spoustec, timeoutMs: Long): Vysledek {
    check(t.prostredi == prostrediDb && odesilac.prostredi == prostrediDb)        // invariant
    if (prostrediDb !in politika.povolena) return Blokovano(PROSTREDI_NEPOVOLENO)
    val cert = when (val k = certifikaty.aktivni()) {
        is StavKlice.Aktivni -> k
        StavKlice.KlicDocasneNedostupny -> return KlicDocasneNedostupny
        StavKlice.Zadny -> return Blokovano(CERT_NEPOUZITELNY)
    }
    if (!certPouzitelny(cert, hodiny.ted(), odchylkaCasu())) return Blokovano(CERT_NEPOUZITELNY)  // R-6
    val pokus = repo.zabrat(t.id, spoustec, cert.id, hodiny.ted()) ?: return UzBezi                // K1, T4
    var zapsano = false
    try {
        val zprava = try { odesilac.priprav(cert.signer, pokus.hlavicka, t.dataXml) }          // Data beze změny
        catch (e: Exception) {
            val d = DuvodPokusu.z(e)                                                            // KLIC_DOCASNE_NEDOSTUPNY / KLIC_CHYBI / PODPIS / VELIKOST
            withContext(NonCancellable) { repo.naLokalniChybu(pokus.id, d, e::class.simpleName) }; zapsano = true
            return if (d == KLIC_DOCASNE_NEDOSTUPNY) KlicDocasneNedostupny else LokalniChyba(d)
        }
        val r = odesilac.odesli(zprava, timeoutMs)                                              // withTimeoutOrNull uvnitř (E5)
        val v = Klasifikace.vyhodnot(r, pokus.hlavicka.uuidZpravy, prostrediDb)
        withContext(NonCancellable) { repo.zapsatVysledek(pokus.id, t.id, v, hodiny.ted()) }   // T5–T7
        zapsano = true
        return v
    } finally {
        if (!zapsano) withContext(NonCancellable) { repo.prerusit(pokus.id) }                // T9 (K3)
    }
}
```

První pokus nové tržby (T1–T3) volá `odesliJednu` přímo, mimo zámek dávky (§ 16, `04` kap. 6.1 bod 1). Při aktivní blokaci se nevolá (5.3).

### 5.6 Souběh

- **Na tržbu nejvýš jeden běžící pokus:** zabrání v transakci (T4) + index `pokus_jeden_bezici`. Prohra znamená `UzBezi`, ne výjimku dávky.
- **Výběr tržby** vylučuje tržby s `PROBIHA` (K2). Dávka tak nad běžícím pokusem nic nepošle a skončí `HOTOVO`.
- **Dávka běží nejvýš jedna** (`tryLock`). Ostatní spouštěče jen nastaví `znovu` a dávka po doběhnutí projde frontu ještě jednou.
- **Jeden proces:** WorkManager běží ve stejném procesu a iOS má jeden proces. `PokladnaCore` je singleton na každou DB.
- `limitedParallelism(1)` serializuje zápisy, ale ne logiku mezi suspend body. Proto je nárok v DB a souběh se testuje i přes tento dispatcher.

### 5.7 Obnova po pádu, možná duplicita, POK se nezahodí

- Pokus `PROBIHA` po pádu přepne na `PRERUSENO` synchronně krok 8 v kap. 3.5, dřív než je API dostupné (K3). Další pokus má nové UUID, nový `dat_odesl` a `prvni_zaslani=false`.
- Přijal-li FS přerušenou zprávu, jde o případ z PP str. 5. FS pozná tutéž tržbu podle `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` (`01` kap. 3).
- **Přijatý POK se nikdy nezahodí:**
  - výsledek se zapisuje v `NonCancellable`;
  - když pokus už není `PROBIHA` (`PRERUSENO`), zapíše se přes `prijatoPozde` a tržba přejde do `POTVRZENA` i z `ODMITNUTA`;
  - druhý POK téže tržby zůstane jen u pokusu, první se nepřepíše.
- Transport nesmí opakovat POST ani následovat přesměrování (E6).

### 5.8 Backoff a spouštěče

- **Spouštěče:** `PRODEJ`, `SIT`, `START`, `POPREDI`, `RUCNE` (ignoruje backoff, ne blokace ani zámek), `PLAN`, `POZADI`, `UZAVERKA`.
- **Globální backoff** (v paměti): 15 s → 30 s → 1 min → 2 min → 5 min → strop 10 min, jitter ±20 %.
  - Po `DOCASNA_CHYBA` (−1, 8, `FAULT_SERVER`) je minimum 1 min („nezahlcujte“, P s.53).
  - `PRIJATO` resetuje vše.
  - **Obnovení sítě resetuje jen backoff způsobený `NEDORUCENO`**; minimum 1 min po −1/8 zůstává (R-h).
  - Restart procesu = spouštěč `START`.
- **Backoff tržby** (`dalsi_pokus_po`): `NEPLATNA_ODPOVED` a kód 8, exponenciálně od 1 min, strop 1 h. Tržba s trvalým kódem 8 tak nezablokuje ostatní (K6).

### 5.9 Lhůty 24 / 48 h

- Lhůta se počítá od `dat_trzby`. `< 24 h` OK, `24–48 h` VAROVÁNÍ, `≥ 48 h` KRITICKÉ. Posílá se dál (R7). `ODMITNUTA` se počítá také.
- `StavFronty` se přepočítá při každé změně a **časovačem na nejbližší hranici 24/48 h** nejstarší tržby bez POK. Lokální notifikace se plánuje na hranici 24 h a ruší se, jakmile tržby bez POK zmizí. Pro playground je potlačená.

```kotlin
data class StavFronty(
    val cekajici: Int, val po24h: Int, val po48h: Int, val odmitnute: Int,
    val nejstarsiBezPok: Long?, val blokace: Blokace?, val posledniPrijeti: Long?, val odchylkaCasuS: Long?,
)
```

### 5.10 Certifikát a klíč (R19, E9, R-4)

- Podepisuje se až v `priprav` aktuálně aktivním certifikátem. Ve frontě se ukládají jen `data_xml` a metadata, nikdy podepsaná obálka (`02` kap. 2).
- **iOS:** klíč v Keychain s `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, takže podpis funguje i se zamčeným telefonem po prvním odemčení. Před prvním odemčením nebo při prewarmingu vrací Keychain `errSecInteractionNotAllowed` (−25308), což je `KlicDocasneNedostupny`: neblokuje, jen ukončí dávku a přeplánuje.
- **Android:** AndroidKeyStore **nikdy** s `setUnlockedDeviceRequired` ani `setUserAuthenticationRequired`.
- **Import:**
  1. parsovat certifikát (E7) a ověřit, že OID politiky odpovídá prostředí DB: produkce `1.2.203.19122063.10.1.102.*`, playground `1.2.203.19122063.10.2.102.*` (`02` ř. 100, 260);
  2. EIČ z CN porovnat s `pokladna.eic_popl` (jen varování, PP str. 6);
  3. alias `eet-{prostredi}-{otisk16}`. Existuje-li (`containsAlias`), nepřepisovat a použít;
  4. zkušební podpis + ověření veřejným klíčem z certifikátu;
  5. INSERT `certifikat` a v jedné transakci přepnout `aktivni`;
  6. po commitu smazat starý alias;
  7. zapsat `udalost(CERTIFIKAT_IMPORT/AKTIVACE)`.
- `platny_do > ted + 10 min` se kontroluje před každým pokusem (výjimka R-6). `pokus.certifikat_id` slouží k diagnostice a k blokaci kódu 4.

### 5.11 Mezní doba odezvy

První pokus používá `pokladna.mezni_doba_ms` (≥ 2000, výchozí 3000). Opakování používá `max(mezni_doba_ms, 10 000)` (R5). Timeout se předává při volání (E5) přes `withTimeoutOrNull`, takže vnější zrušení (BG task) se neplete s timeoutem.

### 5.12 Práce na pozadí (jen rozhraní)

- `core` nabízí `fronta.zpracuj(spoustec, limit)`. Pokus se dobrovolně nepřerušuje, vynucené zrušení řeší T9.
- **Android:** síťový callback → `SIT`. WorkManager s jedinečným jménem **pro každé prostředí** (`eet-fronta-produkce`, `eet-fronta-playground`), constraint `CONNECTED`, `setInitialDelay`.
- **iOS:** `START`/`POPREDI`, `NWPathMonitor` v popředí, `BGAppRefreshTask` (`limit` ≈ 25 s). V BG tasku jen výchozí (ne background) URLSession (E6).

### 5.13 Hlídání času

`odchylka = dat_prij − (dat_odesl + trvani/2)`. Při `|odchylka| > 120 s` se zapíše `udalost(ODCHYLKA_CASU)` a v `StavFronty` se zobrazí varování (`06` kap. 11). `dat_trzby` se nemění. Odchylku používá výjimka R-6.

---

## 6. Číselná řada `RRZNNNNNNN`

### 6.1 Formát (R8, SCHVÁLENO)

| Část | Význam |
|---|---|
| `RR` | rok **okamžiku přidělení** v `Europe/Prague` (`PragueTime.rok`, E8) |
| `Z` | **0 = playground** (beze změny i po obnově), 1–9 = produkční zařízení |
| `NNNNNNN` | pořadí v (rok, Z), 0000001–9999999 |

### 6.2 Atomické přidělení

```kotlin
fun prideleni(ucel: Ucel, stav: StavCisla, ted: Long): String = db.transactionWithResult {
    val rok = PragueTime.rok(ted); val z = konfigurace.pokladna().cisloZarizeni
    q.zalozitRadu(rok, z)
    check(q.zvysitRadu(rok, z).value == 1L)          // přetečení / chyba → rollback
    val n = q.posledniVRade(rok, z).executeAsOne()
    val porad = formatPoradCis(rok, z, n)
    q.vlozitCislo(porad, rok, z, n, ucel, stav, ted, uzavren = if (stav == POUZITO) ted else null)
    porad
}
```

U hotovosti a storna proběhne přidělení ve stejné transakci jako vznik tržby. Číslo bez tržby tak nevznikne. Po commitu se `(rok, Z, posledni)` zapíše do `ZarizeniTrezor`. Slouží k detekci restartu řady po přeinstalaci (iOS Keychain přežije odinstalaci, K-1).

### 6.3 QR a propadlá čísla

- Číslo vzniká při zobrazení QR (`06` kap. 6). Rezervace nese částku a položky (R-c) a `zaplacenoQr` kontroluje shodu částky (VS a částka v QR jsou svázané).
- Po pádu se rezervace automaticky nezneplatní. UI nabídne „Nedokončená QR platba č. X, Y Kč: Zaplaceno / Zrušit“. Zrušení se zapíše jako `PROPADLO` / `NEDOKONCENO`.
- **[náš výklad]** Propadlá čísla jsou mezery z neevidovaných tržeb. PP str. 10 připouští nespojitou řadu, „poplatník ji však musí umět správci daně prokázat“. Evidence `cislo_dokladu` + `rezervace_qr` + `udalost` a export mezer s důvodem, časem a částkou to mají pokrýt. Ověřit dotazem na FS (kap. 15).
- Pořadí čísel = pořadí přidělení, ne `dat_trzby`. Jedna otevřená rezervace omezuje překryv na jedno číslo.

### 6.4 Přechod roku

`RR` se bere z okamžiku přidělení, takže QR z 31. 12. zaplacený 1. 1. nese starý rok. Nová řada se založí líně. „Aktuální rok“ pro mazání je `max(rok)` v `ciselna_rada`.

### 6.5 Více zařízení

V1 je jedno zařízení na provozovnu (`06` kap. 2, 4.2; `12` v2). Každé zařízení má vlastní Z a `id_pokl` a nikdy nesdílí počítadlo (`03` kap. 1.3).

### 6.6 Obnova ze zálohy, klon, přeinstalace (R9, R23, R-2, D-7 – SCHVÁLENO; implementace fáze 4)

**Volba Z (R9):** po obnově, klonu (`KlonInstalace`) nebo restartu řady (`RestartRady`) aplikace:

1. nabídne **nejnižší nepoužité Z** (1–9, které se nevyskytuje v `ciselna_rada`);
2. ukáže **dříve použitá Z** z `udalost(OBNOVA_ZALOHY)` (čas obnovy, ID a čas zálohy, zvolené Z) s vysvětlením, proč se Z mění;
3. **upozorní na opakovanou obnovu stejné zálohy** (shoda `id_zalohy` v historii obnov): čísla po této záloze už mohla být jednou použita;
4. uživatel potvrdí.

V playgroundu zůstává Z = 0. `id_pokl` se nemění (PP str. 8, Příklad 2). UI upozorní: „původní telefon už nepoužívejte“.

**Obnova jako nedůvěryhodný vstup (R-2):**

1. Ověřit manifest (`formatZalohy`, `verzeSchematu`, `prostredi`, `id_zalohy`, `vytvoreno`). U staré zálohy výrazné varování s datem (D-7). Prostředí musí odpovídat cílové DB. Produkční zálohu do `debug` buildu nelze obnovit (R25).
2. Soubor ze zálohy otevřít **jen pro čtení** v dočasné kopii s `trusted_schema=OFF`, `cell_size_check=ON`, `mmap_size=0`, pak `PRAGMA integrity_check` a `foreign_key_check`. Starší verzi schématu nejdřív migrovat v dočasné kopii.
3. **Soubor nepřebírat.** Vytvořit novou DB ze schématu aplikace a data přenést přes `ATTACH` + `INSERT … SELECT`. Tržby se vkládají jako `CEKA`, pak pokusy a pak `UPDATE` na `POTVRZENA`, takže triggery D-1 ověří konzistenci. Triggery a schéma ze zálohy se nikdy nespouštějí.
4. Kontrola obsahu:
   - `data_xml` parsovat (`MiniXml`) a atributy porovnat se sloupci (ne bajtovou reserializací);
   - formát a vazby `porad_cis`;
   - `prostredi`;
   - shoda `ciselna_rada.posledni ≥ max(poradi)`.
5. Uživatel potvrdí IBAN, jméno a EIČ ze zálohy.
6. Má-li aktuální DB tržby `CEKA`/`ODMITNUTA` nebo tržby novější než záloha, obnovu **odmítnout**, nebo vyžadovat výslovné potvrzení se seznamem dotčených tržeb.
7. Nahrazovanou DB vždy ponechat jako snímek (`…db.pred-obnovou-<čas>`).
8. Po obnově:
   - `REZERVOVANO` → `PROPADLO` / `OBNOVA_ZALOHY`;
   - `PROBIHA` → `PRERUSENO`;
   - nové `instalace` + značka v trezoru;
   - volba Z;
   - u certifikátů ověřit alias, jinak import `.p12`;
   - zapsat `udalost(OBNOVA_ZALOHY)`.

Čekající tržby ze zálohy se pošlou normálně. FS duplicitu pozná díky neměnným Datům (PP str. 5). Snímek pro zálohu vzniká přes `VACUUM INTO`.

**Záloha v1 (R23):** nešifrovaná podle `13` bod 24, s rozšířeným upozorněním (EIČ může obsahovat rodné číslo, IBAN, adresa, tržby). Ukládá se jen přes systémový výběr umístění nebo sdílení. Volitelné heslo (AES-GCM) až ve v1.x.

---

## 7. Prostředí playground / produkce (R1, R22)

Samostatný soubor DB pro každé prostředí (`pokladna-produkce.db`, `pokladna-playground.db`) + `trzba.prostredi` + triggery.

| Build | DB a režim | Odesílání |
|---|---|---|
| `debug` (`.debug`) | jen playground, `rezim = PLNY` (prodej pro vývoj) | jen PG; produkční DB neexistuje, produkční zálohu nelze obnovit (R25) |
| `release` | produkce, `PLNY` | jen produkce |
| `release` + vývojářský režim | navíc playground, **`rezim = JEN_OVERENI`**: jen konfigurace, certifikát a ověřovací zprávy (`overeni=true`), **žádný prodej** (trigger `trzba_vznik`) | ověřovací zprávy na PG |

**Vývojářský režim v release je dočasný (R22):** neukládá se trvale a po startu, návratu z pozadí a nečinnosti se aplikace vrátí na produkci. Endpoint se bere výhradně z `EetEnvironment`. Test s `MockEngine` ověřuje, že host požadavku odpovídá prostředí odesílače.

Vrstvy ochrany:

1. neměnné `db_info` (prostředí, režim), ochrana proti INSERT/DELETE (R-1);
2. trigger `trzba_vznik`;
3. `PokladnaCore` a `EetOdesilac` vázané na prostředí DB + `check` před pokusem;
4. `PolitikaProstredi`;
5. kontrola `test` a `-ff` v odpovědi (R-b);
6. OID politiky certifikátu při importu (R-4);
7. záloha jen do DB téhož prostředí.

---

## 8. Migrace a verzování schématu

- Pravdou jsou `.sq`, migrace `.sqm`, `deriveSchemaFromMigrations = false`, `verifyMigrations = true`. `1.db` se commituje. CI výslovně spouští ověření migrací (běží jen v `check`):
  - `jvm-android`: `:core:jvmTest :core:verifySqlDelightMigration` (název ověřit) + grep „žádné OR REPLACE“;
  - `ios`: `:core:iosSimulatorArm64Test`.
- **Test upgradu (R-f):** ke každé vydané verzi schématu se commitne `core/src/jvmTest/resources/db/v<N>-vzorek.db` (realistická data ve všech stavech). Test:
  1. provede migraci kopie;
  2. **porovná normalizovaný `sqlite_master`** (typ, název, `sql` včetně triggerů a indexů, normalizované mezery) migrované DB s čerstvě vytvořenou. Na ověření migrací ze SQLDelight se u triggerů nespoléhá;
  3. ověří SHA-256 všech `data_xml` beze změny, počty řádků, `integrity_check` a `foreign_key_check`.
- **Na zařízení:** před `Schema.migrate` snímek `VACUUM INTO` (kap. 3.5 krok 5) a `udalost(MIGRACE)`.
- **Pravidla migrací:**
  - nikdy neměnit Data ani `data_xml`;
  - žádné destruktivní migrace;
  - přestavba tabulky (bez `DROP COLUMN`) v jedné transakci s `foreign_key_check` a znovu vytvořenými triggery.
- **Zmrazení v1 (R12, SCHVÁLENO):** při prvním buildu distribuovaném mimo vývoj. Do té doby se v1 rozšiřuje (fáze 4) a `1.db` se přegeneruje viditelně v PR.
- **Downgrade:** novější DB se neotevře. **Záloha** má vlastní verzi formátu (kap. 6.6).

---

## 9. Testovací strategie (JVM, `JdbcSqliteDriver`)

Hodiny, odesílač, trezor a poskytovatel certifikátu jsou fake. Korutiny `TestScope`. DB in-memory, pro souběh souborová.

| Oblast | Co testovat |
|---|---|
| Otevření DB | pragmy čtené zpět (včetně `recursive_triggers`), při neshodě chyba; **poškozený soubor se nesmaže** (odloží se, `Poskozena`); chybějící produkční DB → `Chybi`; novější `user_version` → odmítnuto; klon (`instalace` ≠ značka) a restart řady → upozornění; `PROBIHA` po „pádu“ → `PRERUSENO` dřív, než je API dostupné (K3) |
| Schéma a triggery | každé CHECK, UNIQUE a FK; neměnnost Dat, položek, certifikátu, identity čísla a `db_info`; `db_info` druhý INSERT, `INSERT OR REPLACE` i DELETE selžou (R-1); tržba jen jako `CEKA`, jen s číslem `POUZITO` a správným účelem; v `JEN_OVERENI` žádná tržba; `POTVRZENA` bez pokusu `PRIJATO` selže (D-1); `udalost` append-only; mazání jen potvrzených a starších roků; Z = 0 jen v PG (INSERT i UPDATE); storno ke stornu nebo nad částku selže |
| Migrace | ověření migrací; upgrade ze vzorku (`sqlite_master`, hash `data_xml`, integrita); snímek před migrací |
| Číselná řada | souvislé přidělení; přechod roku 31. 12. 23:59:59 SEČ; rollback tržby nenechá číslo; QR: částka nesouhlasí → chyba, zrušení → `PROPADLO` + export mezer s důvodem a časem; souběh 100 korutin (i přes `limitedParallelism(1)`) bez duplicit; obnova → nabídka nejnižšího nepoužitého Z, **opakovaná obnova téže zálohy → varování** |
| Data | `data_xml` == serializace sloupců při vzniku; všechny pokusy posílají bajtově shodné Data; UUID různé; `prvni_zaslani` true jen jednou, **po `LOKALNI_CHYBA` znovu true** |
| Automat | tabulkový test kap. 5.2 (každý řádek); **K1:** zabrání před podpisem, selhání podpisu → `LOKALNI_CHYBA`, porušení indexu → `UzBezi`; **K2:** dávka nad tržbou s běžícím pokusem neodešle nic a skončí; **K3:** zrušení během `odesli` → `PRERUSENO`, pozdní POK u `PRERUSENO` i u `ODMITNUTA` → `POTVRZENA`; **K6:** trvalý kód 8 u jedné tržby nezablokuje ostatní, dvě −1/8 po sobě ukončí dávku; **R-b:** `test=true` v produkci a chybějící `test` v PG → konec dávky + blokace; −1 bez `uuid_zpravy` → `DOCASNA_CHYBA`; Fault Server → dočasná, Fault Client → odmítnuto; potvrzená tržba se nikdy neodešle |
| Blokace | každá blokace z 5.3 vzniká a uvolňuje se podle tabulky a přežije restart (nová instance nad stejnou DB); při blokaci tržba vzniká a první pokus se neprovede (`udalost`); `KlicDocasneNedostupny` neblokuje a přeplánuje; R-6 jeden pokus při posunutých hodinách |
| Lhůty a backoff | hranice 23:59 h / 24 h / 48 h, časovač hranice, zrušení upozornění; po 48 h se posílá dál; obnovení sítě resetuje jen `NEDORUCENO`, minimum 1 min po −1/8 zůstává; `limit` dávky |
| Prostředí | odesílač jiného prostředí → výjimka; `MockEngine`: host požadavku = host `EetEnvironment` |
| Integrace | `EetClient` + `MockEngine` + RSA klíč generovaný v testu: `<v4:Data>` z těla požadavku = `data_xml`, hlavička při opakování nová, ≤ 12 kB, bez opakování a redirectů na úrovni transportu |
| Playground (lokálně) | prodej → POK `-ff`; ztracená odpověď → opakování → POK |
| `eet` (PR 4) | parser DER: diferenciální test na JVM proti `X509Certificate` + fuzzing (jen `ParseException`), BER a nadměrné délky odmítnuty (R-7) |

---

## 10. Závislosti na modulu `eet` (fáze 3)

| # | Nález | Místo | Návrh |
|---|---|---|---|
| E1 | parser nečte `uuid_zpravy` (ani `dat_odmit`) | `eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetResponseParser.kt:33-46`; `EetResult.kt:12-31` | `uuidZpravy: String?` ve všech výsledcích. U `Chyba` je UUID volitelné (příklad 3 rozhraní: kód −1 bez UUID). |
| E2 | prázdný POK se přijme jako `Prijato` | `EetResponseParser.kt:40` | `EetResult.NeplatnaOdpoved(duvod, surovyPok)` |
| E3 | `datPrij` je text | `EetResult.kt:14` | parser xsd:dateTime s offsetem → epoch s |
| E4 | chybí HTTP status a `faultcode` | `EetClient.kt:24-30`; `EetResponseParser.kt:25-29` | `httpStatus`; `Fault` → `faultcode` (`Server`/`Receiver` vs. `Client`/`Sender`, i s prefixem) pro R20 |
| E5 | podpis mimo `try`, nelze podepsat po zabrání, timeout pevný pro instanci, zachytává `TimeoutCancellationException` | `EetClient.kt:42`, `:52-69` | `priprav(signer, hlavicka, data)` + `odesli(zprava, timeoutMs)` s `withTimeoutOrNull`; výjimky podpisu typované (klíč dočasně nedostupný / chybí / podpis / velikost) |
| E6 | transport (D-4) | `eet/src/androidMain/kotlin/cz/ok3nko/eet/Platform.android.kt:6`, JVM, `Platform.ios.kt:8` | OkHttp: `retryOnConnectionFailure(false)`, `followRedirects(false)` (3xx → `NEDORUCENO`), `protocols(HTTP_1_1)`, timeouty connect/read vedle `withTimeout`; limit těla odpovědi ~64 kB před `MiniXml`; nikdy `HttpRequestRetry` ani Ktor `Logging` v release (v debug nejvýš HEADERS); Darwin: neopakovat POST, žádná background URLSession pro EET, HTTP/1.1 nejde vynutit (otázka O3) |
| E7 | iOS nevrací `notAfter` | `eet/src/iosMain/kotlin/cz/ok3nko/eet/crypto/P12Loader.ios.kt:95` | striktní parser DER v `commonMain` (R-7): jen TBSCertificate (validity, subject CN, certificatePolicies), otisk SHA-256 z celého DER; definitní délky a kontrola délek, limit hloubky a ~8 kB, BER odmítnout, UTCTime < 50 → 20YY; selhání = odmítnutý import, nikdy výchozí hodnota |
| E8 | `PragueTime` nemá veřejný rok | `PragueTime.kt:53` | `PragueTime.rok(epoch)` |
| E9 | pevný alias klíče | `eet/src/androidMain/kotlin/cz/ok3nko/eet/crypto/P12Loader.android.kt:22` (`KEY_ALIAS`), `:39-48`, `:58` | alias `eet-{prostredi}-{otisk16}` jako parametr; `containsAlias` a nikdy nepřepisovat; import do nového aliasu → přepnout aktivní → smazat starý; signer bere alias z DB. iOS obdobně (`kSecAttrLabel`/`ApplicationTag`) s `AfterFirstUnlockThisDeviceOnly` (`P12Loader.ios.kt:50` dnes uvádí WhenUnlocked) |

---

## 11. Model hrozeb a rizika

**Aktiva:**

| # | Aktivum |
|---|---|
| A1 | privátní klíč certifikátu |
| A2 | neodeslaná fronta a tržby (integrita, dostupnost) |
| A3 | neměnnost Dat |
| A4 | číselná řada |
| A5 | osobní a obchodní údaje (EIČ s možným RČ, IBAN, adresa, tržby, audit) |
| A6 | oddělení prostředí |
| A7 | záloha |

**Útočníci a příčiny:**

| # | Útočník / příčina |
|---|---|
| U1 | nálezce nebo zloděj zamčeného telefonu |
| U2 | síťový útočník (MITM, cizí důvěryhodná CA, např. iOS profil) |
| U3 | škodlivá aplikace na zařízení |
| U4 | podvržený nebo poškozený soubor zálohy |
| U5 | chyba vlastního kódu nebo budoucí verze (nejpravděpodobnější) |
| U6 | cloudová záloha nebo přenos zařízení (únik, klon DB) |
| U7 | vlastník s root/jailbreak – **mimo rozsah**, triggery a CHECK ho nezastaví |

| Hrozba | Aktiva | Opatření |
|---|---|---|
| U5 změní Data, smaže frontu, pošle do jiného prostředí, přepíše POK | A2, A3, A6 | triggery a CHECK (kap. 4), vrstvy z kap. 7, zákaz OR REPLACE + `recursive_triggers` (R-1), testy |
| Ztráta posledního commitu při vybití | A2 | `synchronous=FULL` se zpětným čtením, zvážit `fullfsync` na iOS (R15, R-g) |
| Poškozená DB smazána frameworkem, prázdná DB založena potichu | A2, A4 | kap. 3.5 kroky 2, 4, 6 (K-1) |
| U4 škodlivá nebo nekonzistentní záloha | A2–A5 | kap. 6.6 (R-2) |
| U6 klon DB přes cloud nebo přenos, kolize řady | A4, A5 | `dataExtractionRules`, `isExcludedFromBackup`, detekce klonu přes trezor (R-3), postup R9 |
| U1 telefon zamčený, klíč nedostupný → tržby neodcházejí | A2 | `AfterFirstUnlockThisDeviceOnly`, `KlicDocasneNedostupny` (R19); ochrana souborů DB `CompleteUntilFirstUserAuthentication` |
| U1/U3 únik klíče | A1 | klíč jen v AndroidKeyStore/Keychain `ThisDeviceOnly`, nevyexportovatelný; v DB jen alias a veřejný DER |
| U2 podvržená odpověď (falešný POK) | A2 | TLS bez výjimek (ATS, `network_security_config` bez uživatelských CA), kontrola POK/UUID/`test`; ověření podpisu odpovědi FS ve fázi 5 (D-8) |
| Transport zopakuje POST se stejným UUID | A2 | E6 |
| Vadný certifikát odmítne frontu, prošlý certifikát | A2 | blokace (5.3), kontrola OID a zkušební podpis při importu (R-4) |
| Opakovaná obnova staré zálohy → kolize čísel a VS | A4 | volba Z s historií obnov (R9) |
| Odmítnutí 2/3/6/7 nejde opravit bez změny Dat | A2 | validace Data a EIČ (kontrolní součet) před vznikem tržby; dotaz na FS (kap. 15) |
| Únik osobních údajů z logu, exportu, zálohy | A5 | D-3 (logy, `toString`, `udalost.detail`), upozornění u zálohy (R23), neutralizace vzorců v CSV (kap. 14) |
| Rozdíl SQLite JVM × Android 12 × iOS | A2 | dialekt 3.30, testy na iOS simulátoru, kontrolní bod na Androidu 12 |
| iOS práce na pozadí bez záruky | A2 | upozornění 24 h, odesílání při startu a v popředí |
| Max. 9 čísel zařízení | A4 | v1 stačí; později nový formát od nového roku (25 znaků) |

---

## 12. Rozhodnutí

| # | Otázka | Varianty | Doporučeno / schváleno | Stav |
|---|---|---|---|---|
| R1 | Oddělení prostředí | A: jedna DB + sloupec; **B: DB pro každé prostředí + `trzba.prostredi` + triggery** | B | k potvrzení (R22 s B počítá) |
| R2 | Uložení Data | **C: řetězec autoritativní + sloupce + trigger neměnnosti** | C | k potvrzení |
| R3 | Odesílání v běhu | **pokus `PROBIHA` + částečný unikátní index** | B | k potvrzení |
| R4 | Souběh | **zámek dávky + nárok v DB (K1, K2); první pokus mimo dávku** | B | k potvrzení |
| R5 | Timeout opakování | **`max(mezní doba, 10 s)`** | B | k potvrzení |
| R6 | Backoff | **exponenciální 15 s → 10 min, jitter; síť resetuje jen `NEDORUCENO` (R-h); backoff tržby u 8 a neplatné odpovědi** | B | k potvrzení |
| R7 | Upozornění bez POK | **24 h** (oprava `01`) | 24 h | **SCHVÁLENO autorem 12. 12. 2026** |
| R8 | Z pro playground | **Z = 0** | B | **SCHVÁLENO autorem 12. 12. 2026** |
| R9 | Z po obnově, klonu, přeinstalaci | **aplikace nabídne nejnižší nepoužité Z, ukáže historii obnov a varuje u opakované obnovy téže zálohy; uživatel potvrdí; PG Z = 0** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R10 | QR rezervace | **nejvýš jedna otevřená, s částkou a položkami (R-c), po pádu ji vyřeší uživatel** | B | k potvrzení |
| R11 | Zdroj pravdy schématu | **`.sq` + `.sqm` + ověření migrací + test `sqlite_master`** | A | k potvrzení |
| R12 | Zmrazení v1 | **při prvním distribuovaném buildu** | B | **SCHVÁLENO autorem 12. 12. 2026** |
| R13 | Konfigurace | **typované jednořádkové tabulky + klíč–hodnota jen pro UI** | B | k potvrzení |
| R14 | PIN | **mimo DB** | B | k potvrzení |
| R15 | Trvanlivost | **`synchronous=FULL` se zpětným čtením; iOS `fullfsync` po změření** | B | k potvrzení |
| R16 | Množství | **tisíciny; `ext_*` až v2** | ano | k potvrzení |
| R17 | Odmítnutá tržba (upraveno podle K5) | kód 4: tržba zůstává `CEKA` a po změně certifikátu se automaticky odešle; 2/3/6/7: `ODMITNUTA`, jen ruční „znovu zařadit“ se stejnými Daty; prevence validací Data a EIČ; náprava po odpovědi FS: **(a)** doslat opravená Data se stejným `porad_cis`, nebo **(b)** nová tržba s novým `porad_cis` a lokální vazbou na odmítnutou | do odpovědi FS jen ruční zařazení | k potvrzení |
| R18 | Rozsah schématu ve fázi 2 | **jádro ve fázi 2; `predvolba`, `vydana_uctenka`, `uzaverka` s UI ve fázi 4, stále v1** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R19 | iOS Keychain | **`AfterFirstUnlockThisDeviceOnly`**, `KlicDocasneNedostupny`, líné otevření DB, ochrana souborů `CompleteUntilFirstUserAuthentication`; Android bez `setUnlockedDeviceRequired`/`setUserAuthenticationRequired` | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R20 | SOAP Fault | **`Server`/`Receiver` → dočasná chyba (backoff, stejná Data); `Client`/`Sender` → odmítnuto** | – | **SCHVÁLENO autorem 12. 12. 2026** (mění `CLAUDE.md`) |
| R21 | Start fáze 2 | **hned** (PR 1–2), s výjimkou z brány fáze 1; fáze 3 až po S1–S5 | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R22 | Vývojářský režim v release | **dočasný; DB playgroundu `JEN_OVERENI`; endpoint jen z `EetEnvironment` + test hostu** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R23 | Záloha | **v1 nešifrovaná s rozšířeným upozorněním, jen systémový výběr nebo sdílení; heslo AES-GCM ve v1.x; obnova podle R-2** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R24 | `prvni_zaslani` po lokální chybě | **`true`** (nic neodešlo) | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R25 | Produkční záloha do `debug` | **zakázat** | – | **SCHVÁLENO autorem 12. 12. 2026** |

---

## 13. Otevřené otázky

1. **O1** Údaje prodávajícího na kopii účtenky: aktuální, nebo snímek z doby prodeje? (fáze 4)
2. **O2** Výchozí `id_pokl`: `MOBIL1` (`06` kap. 6), nebo `MOBIL{Z}`?
3. **O3** HTTP/1.1 na iOS: Darwin engine (NSURLSession) protokol vynutit neumí a rozhraní HTTP/1.1 vyžaduje [ROZH 2.3.2]. Ověřit skutečné chování (ALPN) proti playgroundu, případně dotaz na FS (kap. 15).
4. **O4** iOS `fullfsync`: změřit dopad a rozhodnout (R15).
5. **O5** OID politiky playgroundu: `02` (ř. 100, 260, ověřeno openssl) uvádí `…10.2.102.*`, `03` kap. 4.2 `…10.4.102.*` [P s.45]. Návrh se řídí `02`, `03` je potřeba opravit.
6. **O6** `06` kap. 6 uvádí „Z = číslo zařízení (1–9)“, ale playground má Z = 0 (R8). Upravit `06`.
7. **O7** `podpis_overen` už ve v1 (návrh), nebo až migrací s fází 5?

---

## 14. Dopady na ostatní dokumenty (pro dokumentaristu, provést až po schválení v2)

| Soubor | Co změnit |
|---|---|
| `CLAUDE.md` | **EET – pravidla:** „SOAP Fault → odmítnuto“ nahradit za „SOAP Fault `Server`/`Receiver` → opakovat později (jako −1), `Client`/`Sender` → odmítnuto“ (R20); doplnit „kód 4 → tržba čeká, blokace do změny certifikátu“, „přijatý POK se nikdy nezahodí“, „upozornění od 24 h“. **Rozhodnutí:** „iOS Keychain `AfterFirstUnlockThisDeviceOnly`“ (R19); „Android klíč bez `setUnlockedDeviceRequired`/`setUserAuthenticationRequired`“; „SQLite dialekt 3.30, `synchronous=FULL`, žádné `OR REPLACE` u evidence“. **Moduly:** popis `core` (doména + data, fronta, číselná řada; viz `16`). **Stav:** fáze 2 běží s výjimkou z brány (R21). **Kde co je:** řádek pro `docs/16`. **Příkazy:** `./gradlew :core:jvmTest`, ověření migrací. |
| `docs/00-README.md` | řádek `16-navrh-modulu-core.md` do tabulky obsahu |
| `docs/01` kap. 6 | „starší než 40 h“ → 24 h; SOAP Fault rozdělit; kód 4 → `CEKA` + blokace; „po opravě zpět do CEKA“ omezit na R17; poznámka, že `uuid_zpravy` v `Chyba` může chybět (příklad 3 rozhraní) |
| `docs/03` kap. 4.2 | OID playgroundu `…10.2.102.*` podle `02` (O5) |
| `docs/06` | kap. 5.2: QR rezervace nese částku, změna částky = nová rezervace. Kap. 5.7: obnova → volba Z (R9) a varování u staré zálohy; ztráta telefonu → **zneplatnit certifikát v DIS+** (D-9). Kap. 6: Z = 0 playground, 1–9 produkce; „[ověřit v metodice]“ → „[náš výklad] + dotaz na FS“. Kap. 10: CSV **neutralizovat vzorce** (buňky začínající `=`, `+`, `-`, `@` prefixovat `'`, D-9); záloha s rozšířeným upozorněním, jen systémový výběr nebo sdílení, heslo ve v1.x (R23). Kap. 12: DB a fronta v `core`. Kap. 12.1: doplnit `db_info`, `cislo_dokladu`, `rezervace_qr`, `udalost`, `varovani`. Kap. 17: kritérium obnovy „pokračuje číselná řada (s novým Z)“. F-12: prostředí jen přes dočasný vývojářský režim. |
| `docs/08` ř. 39 | `…WhenUnlockedThisDeviceOnly` → `…AfterFirstUnlockThisDeviceOnly` (R19); ř. 38: líné otevření DB po `isProtectedDataAvailable`; doplnit omezení HTTP/1.1 na Darwin (O3) a dialekt SQLite 3.30 |
| `docs/12` | Brána fáze 1: **výjimka** – PR 1–2 fáze 2 (modul `core`, SQLDelight, jádro schématu, testy na JVM) smí začít před S1–S5; fronta a změny `eet` až po nich (R21). Fáze 2 ř. 28: „jádro schématu v1 podle `16`“. Fáze 3 ř. 40: schéma přesunout (jen dotazy a logika) a doplnit E1–E9. Fáze 4: `predvolba`, `vydana_uctenka`, `uzaverka` do v1, obnova podle `16` kap. 6.6, neutralizace vzorců v CSV. Fáze 5 ř. 64: `WhenUnlockedThisDeviceOnly` → `AfterFirstUnlockThisDeviceOnly`; ověření podpisu odpovědi FS jako samostatné issue (D-8). |
| `docs/13` | Bod 3: vývojářský režim v release dočasný, DB playgroundu jen pro ověření (R22). Bod 12: test upgradu srovnáním `sqlite_master` a snímek před migrací. Bod 23: mazat jen potvrzené tržby z roků před aktuálním a po exportu. Bod 24: rozšířené upozornění (EIČ/RČ, IBAN, adresa), jen systémový výběr nebo sdílení, volitelné heslo AES-GCM ve v1.x, obnova jako nedůvěryhodný vstup. |
| `PRIVACY.md` | DB a záloha obsahují EIČ (u FO bez DIČ rodné číslo), IBAN, adresu provozovny, tržby a audit událostí; DB je vyloučená ze systémových a cloudových záloh; záloha je nešifrovaná a jde jen tam, kam ji uživatel uloží nebo nasdílí (D-9) |
| `androidApp/src/main/AndroidManifest.xml` | ponechat `allowBackup="false"`; doplnit `android:dataExtractionRules` (cloud-backup i device-transfer: vyloučit `database`, `sharedpref`, `file`) a `android:networkSecurityConfig` (bez cleartext, jen systémové CA, bez uživatelských CA) (R-3, D-4) |
| `iosApp/iosApp/Info.plist` + `shared` iOS | ATS bez výjimek; žádné `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace`; DB v Application Support, adresář `isExcludedFromBackup`, ochrana souborů `CompleteUntilFirstUserAuthentication` (R19, R-3) |
| `eet/.../P12Loader.ios.kt:50` (kód, koder) | komentář `WhenUnlocked…` → `AfterFirstUnlock…` (v rámci E9) |

---

## 15. Dotazy na FS (epodpora@fs.gov.cz; fáze 5, `12`)

1. **UUID při opakování:** P s.53 („se stejným UUID“) vs. P s.57 a PP str. 5, 33 (nové UUID). Postupujeme s novým UUID.
2. **Odmítnutí kritickou chybou 2, 3, 6, 7:** smí pokladna doslat tutéž tržbu s opravenými Daty (stejné `porad_cis`, `dat_trzby`, částka), nebo má vzniknout nová tržba s novým `porad_cis`? Platí pro takovou tržbu lhůta 48 h od původního `dat_trzby`? (R17)
3. **Propadlá čísla:** číslo přidělené při zobrazení QR, platba neproběhla. Je mezera přípustná a stačí lokální evidence (číslo, čas, důvod, částka) k prokázání řady (PP str. 10)?
4. **Opakované zaslání přijaté tržby:** vrací FS původní POK, nebo nový? Páruje podle klíče `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` [ROZH 4]?
5. **SOAP Fault `soapenv:Server`:** jde o dočasnou chybu, kterou lze opakovat? Za jakých podmínek server vrací Fault místo `Chyba`?
6. **HTTP/1.1:** je HTTP/2 vyjednané přes ALPN odmítnuto? Klienti na iOS ho nemohou spolehlivě vypnout (O3).
7. **`prvni_zaslani`** u tržby, jejíž první pokus selhal ještě v zařízení (zpráva neodešla): je správně `true`? (R24)
8. **Minimální datum tržby** v produkci (`00` rozpor 2) a **obnova certifikátu na testovacím prostředí** (`00` rozpor 5): převzato z `00`.

---

## Odkazy

- `CLAUDE.md`; `13` body 3, 6, 7, 11, 12, 23, 24
- `06` kap. 3, 5, 6, 9–12.1, 17
- `01` kap. 3, 5, 6; `02` kap. 1.3, 2; `03` kap. 1.3, 2.3, 3.3, 4.2, 6; `04` kap. 6.1
- Kód:
  - `eet/src/commonMain/kotlin/cz/ok3nko/eet/{EetClient.kt, api/EetResult.kt, model/Trzba.kt, xml/EetXml.kt, xml/EetResponseParser.kt, crypto/EetSigner.kt, format/*.kt}`
  - `eet/src/{androidMain,iosMain}/kotlin/cz/ok3nko/eet/{Platform.*.kt, crypto/P12Loader.*.kt}`
  - `androidApp/src/main/AndroidManifest.xml`
