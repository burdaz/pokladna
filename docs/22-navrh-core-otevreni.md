# 22 – Návrh: otevření DB (PR 2b `feat/core-otevreni`)

**Verze 2.1, 13. 12. 2026 – SCHVÁLENO autorem 13. 12. 2026** (v2 = review `oponent`, `bezpecak` a `kontrolor-eet` nad v1; v2.1 = 2. kolo oponenta). Rozhodnutí autora: **Q1–Q10 vše varianta A** (kap. 14). Podle [Q4 A] tento PR 2b = kroky 1–6 a 8, D2 = B1, upozornění a zavírání; kap. 8 (klon a restart řady) je **PR 2c**. iOS bundle ID `.debug` řeší řídicí session samostatně (kap. 17).

Rozsah: `16` kap. 3.5 kroky 1–2 a 4–8 (krok 3 pragmy je hotový z PR 1, krok 9 = vrátit `Ok`). Dál body odložené z PR 1 a PR 2: mutex, `quick_check`, mapování výjimek, `android_metadata` a D2 = B1. Dál detekce klonu a restartu řady proti **fake** `ZarizeniTrezor` (`16` kap. 6.6.1; při [Q4 A] v navazujícím PR 2c) a obnova po pádu. Jen návrh: signatury a pseudokód, žádný produkční kód.

**Pozn. (13. 12. 2026, PR 2c):** kap. 8 (klon a restart řady) je **nahrazena `24-navrh-core-klon.md`** (v3, implementováno; odchylky kap. 0.5). Rozhodnutí K2 A mění kap. 8.3: detekce **zapisuje** `KLON_INSTALACE(zjisteno)` („zjištěno, nevyřešeno“), dřív „detekce sama nic nezapisuje“. Dále platí podle `24`: ř. 3 jen při značce ≠ `instalace`; potlačení jen u `CIZI_ZNACKA`; `ZnackaNezapsana` je trvalé upozornění; testy `KlonRestartTest` → `24` kap. 10; požadavky 2c v kap. 15 → `24` kap. 14. Kap. 8 níže zůstává jako historický výchozí bod.

**Stav 13. 12. 2026: PR 2b implementován** (větev `feat/core-otevreni`, kroky 1–6, 8, D2 = B1; odchylky kap. 0.5). Klon a restart řady (kap. 8, krok 7) = **PR 2c, zatím neimplementováno**.

Závazný rámec: `CLAUDE.md`, `13` (body 3, 6, 7, 12), `16` v3.5 (kap. 3.3–3.5, 5.9, 6.5, 6.6.1, 7, 8, 9, 11, 12, 13). `docs/16` se tímto PR nemění; navržené změny jsou v kap. 17.

**Značení:** **[R]** rozhodnuto v `16`/`13`, jen se implementuje · **[D]** implementační drobnost, zvolena doporučená varianta · **[Q n]** rozhodne autor (kap. 14) · **[rev X]** zdroj z review (kap. 16: `op` oponent, `bz` bezpecak, `ke` kontrolor-eet).

---

## 0. Shrnutí, rozsah a změny ve v2

### 0.1 Shrnutí

- **`PokladnaCore.otevri`** = orchestrace `OtevreniDb` nad stávajícím `otevriDb` (PR 1). Veřejné API je minimální: `prostredi`, `rezim`, `zdravi`, `upozorneni`, `zavri()`, při 2c navíc `rozhodnutiZarizeni`. Služby přidají PR 5–6 jako nové vlastnosti (aditivní změna).
- **Jeden driver na soubor v procesu:** registr se zámkem pro každý soubor. Zdravá instance se vrací znovu, pokud souhlasí režim. Nezdravá se pod zámkem zavře a soubor se otevře znovu. Předkontrola, otevření i odložení běží pod zámkem, takže TOCTOU z PR 1 je uzavřené.
- **Zavírání** běží ve scope registru, nikdy ve scope instance: brána → `cancelAndJoin` kontroly → zavření driveru na zápisovém dispečeru.
- **Fail-closed mapování výjimek** (kap. 4): `Poskozena` jen pro `SQLITE_CORRUPT`/`SQLITE_NOTADB`, `PoskozenaDbException` a selhanou kontrolu integrity. I/O, zamčení, plný disk a neznámé chyby nikdy.
- **Poškození:** příznak je atomický žurnál odložení. `.db` se přesouvá jako první, vše bez přepsání, nic se nemaže. Pád mezi kroky dokončí další otevření. Zápis souborů jde jen přes úzké typované rozhraní `UpravySouboruDb`.
- **Odložené soubory a nedokončená QR** se odvozují při každém otevření z disku a z DB a drží se v `upozorneni` (`StateFlow`), dokud trvají. Tržby `CEKA` v odložené DB jsou trvalé kritické varování.
- **Identita DB** (`db_info`) se ověřuje **před** migrací. Migrace: kontrola místa a `synchronous` → `VACUUM INTO` do `.tmp` → fsync → přejmenování → fsync adresáře → `migrate` + `udalost` v transakci → synchronní `quick_check`.
- **D2 = B1:** `ZapisDb.zapisovaTransakce { }` přečte pragmy v transakci. Při neshodě je obnoví přes `execPerConnectionSQL` (Android) nebo pragmy mimo transakci (iOS, JVM) a jednou zopakuje. Jinak výsledek `NevhodnaPlatforma`.
- **Klon a restart řady** (kap. 8): stavová tabulka proti fake trezoru, včetně nové DB po odložení nebo s cizí značkou (`NOVA_DB`). Výsledek je jen rozhodnutí a audit, data se nemění. Otevřená sémantika je v [Q5]–[Q7], proto doporučuji samostatné PR 2c ([Q4 A]).

### 0.2 Mimo rozsah

Skutečný trezor, ochrana souborů na iOS a `dataExtractionRules` (PR 7). Nabídka Z a volby řešení klonu (PR 5). Služby prodeje a fronty. Kermit. Bundle ID `.debug` na iOS (kap. 17, samostatné issue). Požadavky na tato PR jsou v kap. 15.

### 0.3 Změny ve v2.1 (2. kolo oponenta)

- `NOVA_DB` se v kap. 8.1 vyhodnocuje jako první, nezávisle na trezoru (S1).
- Trvalá chyba `CteciDb` u příznaku `ZJISTENO` vede na odložení, u snímku na nový `-n` (S2).
- Stav „vyřešeno“ pro odložené DB jako požadavek pro fázi 4 a PR 6/7, zmíněno i v Q8 (S3).
- Nízké nálezy N1–N9 zapracovány (kap. 16).
- Q5 doplněna o šestici párování FS.

### 0.5 Implementace: odchylky od návrhu (13. 12. 2026)

- **iOS `VACUUM INTO`:** cílový `.tmp` se nepředzakládá (`VACUUM INTO` vyžaduje neexistující cíl); ochrana dat se na hotový snímek nastaví až po vytvoření (`ochranSnimek`).
- **Android místo:** `File.usableSpace` (ne `StatFs`); JVM stejně, iOS `NSFileSystemFreeSize`.
- **`src/jvmCommon`:** společné zdroje JVM a Androidu (`UpravySouboruFile`, `CteciDb` přes `File`) jako `srcDir` v `jvmMain` i `androidMain`.
- **Výpis odložených souborů** rozpoznává i příslušenství odloženého souboru (`T-wal`, `T-shm`, `T-journal`), nejen `T`.
- **Invariant testů** („nic se nesmaže“) počítá bez `-shm` (SQLite ho zakládá a přepisuje při každém otevření).
- **`kotlinx-coroutines`** jako `implementation` (ne `api`): `shared` si `kotlinx-coroutines-core` deklaruje sám. Veřejné API `core` přesto vystavuje `StateFlow` a `suspend` – konzumenti ho tedy musejí mít na classpath (viz nekonzistence v hlášení, `16` kap. 3.1).
- **`MigraceNepodporovanaException` zrušena:** novější schéma řeší `NovejsiSchema`, chyba SQL v migraci jde na `MigraceSelhala`, `BUSY` na `ChybaIo` (oprava po testerovi, `601f83c`).
- **Trvalá chyba `CteciDb`** zúžena na `jeTrvalaChybaCteni` (kap. 2.1, N5).
- **Pomocník `PragmySchematu`** (pravidlo #26, kap. 3.4, `16` kap. 3.5 krok 4) je produkční; `quick_check`/`integrity_check` jsou z pravidla vyňaty (rozhodnutí autora 13. 12. 2026, oponent V1).
- **Commity 6–9 z kap. 12** (OtevreniDb, migrace + quick_check, zápisová transakce, obnova po pádu) sloučeny do jednoho commitu `4d85ac6`; samostatně zůstaly `3beb2a1` (pomocník pragmat) a `fix(ci)` pro Z12/Z12b.
- **Kontrola SQL:** přibyla Z12b (přepis obsahu, kopie a přesun souborů), výjimky Z12/Z12b jsou vázané na přesné cesty (`UpravySouboru*.kt`, `core/log`), viz `11`.

### 0.4 Změny ve v2 oproti v1

- **Zavírání a registr** (`op` V1, `bz` S1/S2, `ke` S1/S5): `zavri()` běží ve scope registru s `NonCancellable`, `cancelAndJoin` a zavřením na zápisovém dispečeru. Registr má zámek pro každý soubor, nezdravou instanci zavře a otevře znovu a porovná režim.
- **Android pragmy** (`op` V2): `execPerConnectionSQL` v `onConfigure` i v `obnovPragmy`.
- **Snímek** (`op` V3, S9; `bz` S3, N-g): fsync `.tmp` i adresáře (Android `Os.fsync`), ověření `synchronous`, kontrola volného místa a ověření existujícího snímku (`user_version`, `instalace`, otisk obsahu), jinak nový s pořadím.
- **Identita před migrací** (`op` V5): háček `overIdentitu` v `SpravaVerze` a v Android `onConfigure`.
- **Kontrola po příznaku** jen pro čtení bez správy schématu. Při nižší `user_version` se odkládá bez kontroly (`bz` S4, `op` S6; v rámci [Q1 A]).
- **Upozornění jako `StateFlow` do potvrzení**, `NedokoncenaQr` a odložené soubory se odvozují při každém otevření (všichni tři).
- **Mapování** (`op` S1, S7; `ke` N-d): holá `SQLiteException` bez kódu se v řetězci příčin přeskočí, `MigraceException` rozhoduje podle příčiny, `NeshodaPragmatZapisException` → `NevhodnaPlatforma`.
- **`povolitZalozeni`** v `ZalozeniDb` (`op` S3): `zalozeno` se odvozuje ze skutečného volání `zaloz()`.
- **Příznak** atomicky přes `.tmp` (`CREATE_NEW`) a přejmenování, přechod jen `ZJISTENO → ODKLADANI` (`op` S4, `bz` N-a).
- **Checkpoint WAL při zavření** přiznán (`op` S5).
- **Kap. 8:** nový důvod `NOVA_DB` (`op` V4, `bz` V1, `ke` V2, N-c) a smlouva trezoru se seznamem stavů řady ([Q5], `ke` V3).
- **Nové kapitoly:** 15 (Požadavky na další PR), 16 (Vypořádání review).
- **Otázky** sloučeny na 10 (kap. 14). Retence snímků (v1 Q6) se rozhoduje až s první skutečnou migrací, všichni recenzenti doporučili „nemazat“.
- **Zpřesnění** (`ke` N-a): FS páruje duplicity podle šestice `eic|jednotka|pokladna|porad_cis|dat_trzby|částka`. Duplicitní číslo s jinými Daty proto přijme. Škoda je jinde: logickou řadu nejde prokázat (PP str. 9–10) a vzniká duplicitní VS v QR i duplicitní číslo dokladu.

---

## 1. Výchozí stav (PR 1, PR 2)

| Hotovo | Kde |
|---|---|
| předkontrola bez zápisu (osiřelý `-wal`, 1–99 B, hlavička, `user_version`) | `PredkontrolaDb` |
| otevření, zpětné čtení pragmat, zavření při chybě (O6), hledání v řetězci příčin | `otevriDb`, `zavritPriChybe`, `najdi` |
| správa verze (`SpravaVerze` iOS/JVM, Android callback), háček `predMigraci` mimo transakci, kontrola prázdného schématu | `SpravaSchematu`, `ZalozeniDb`, `overPrazdneSchema` |
| typované výjimky `PoskozenaDbException` + `DuvodPoskozeni`, `NovejsiSchemaException`, `NeshodaPragmatException`, `MigraceNepodporovanaException` | `Vyjimky.kt` |
| Android: WAL před otevřením, `allowDataLossOnRecovery(false)`, prázdný `onCorruption` | `AndroidDriverFactory` |
| schéma v1 s triggery, labely PR 2 | `.sq`, `1.db` |

**Místa „PR 2b“ v kódu** (`grep -rn "2b" core/`):

| Místo | Změna v 2b |
|---|---|
| `AndroidDriverFactory.kt:35` (`android_metadata`) | zpřesnit komentář podle [Q3] (kap. 6.5) |
| `AndroidDriverFactory.kt:71` (`onCorruption`) | jen volá háček `priPoskozeni` (kap. 6.4) |
| `DriverFactory.kt:20–25` | `otevriDb` zůstává jádrem, nad ním `OtevreniDb` + registr (kap. 3, 5) |
| `ParametryDb.kt:44` | `SouborDb` dostane typované názvy (kap. 6.1) |
| `PredkontrolaDb.kt:25, 27, 49` | mutex v registru; `quick_check` do předkontroly **nepatří** (ta SQLite neotevírá), patří do `OtevreniDb` krok 4; `proved` vrací `StavSouboru` |
| `Vyjimky.kt:9, 38, 43` | mapování v kap. 4; `MigraceNepodporovanaException` zrušit (migrace generuje `Schema.migrate`) |
| `PoskozenaDbTest.kt:14` | rozšířit o odložení a příznak (kap. 11) |

**Nálezy v kódu a v `16`:**

1. **[chyba PR 1] `SouboryDbIos.velikost`** (`IosDriverFactory.kt:67`): `fileExistsAtPath == false` platí i pro nepřístupnou cestu (nepřístupný nadřazený adresář), takže by vzniklo `null` → `Chybi`. Oprava: jen `attributesOfItemAtPath`. `NSCocoaErrorDomain` 4 nebo 260 a `NSPOSIXErrorDomain` `ENOENT` = neexistuje, jinak výjimka (`op` N1, `bz` N-e). Totéž platí pro `existuje`.
2. **[chyba PR 1] Netypované chyby souborů** (`PredkontrolaDb.kt:46` `check` → `IllegalStateException`, iOS `IllegalStateException`, JVM `IOException`). Nová `ChybaSouboruException(kod, domena, pristup)` bez `cause` a bez cesty (`bz` N-d: `NoSuchFileException.message` obsahuje cestu).
3. **[test PR 1]** `OtevreniDbTest.kt:181`: idempotence „snímek existuje → konec“ by přijala neúplný nebo cizí snímek. Produkční postup je v kap. 7.
4. **[rozpor `16`]** kap. 3.5 krok 2 (příznak = jisté poškození) vs. krok 4 (po příznaku `quick_check`) → [Q1].
5. **[rozpor `16`]** kap. 6.6.1 nabízí „původní telefon (Z beze změny)“ i u `RestartRady` a u nové DB po ztrátě staré. To vede na opakované `porad_cis` ve stejném `(rok, Z)` (zdůvodnění kap. 0.4, poslední bod) → [Q5].
6. **[rozpor `16`]** kap. 6.6.1 řeší klon jen přes `cislo_zarizeni`, kap. 6.5 ale chce pro každé zařízení vlastní `id_pokl` → [Q6].
7. **[nepřesnost `16`]** kap. 3.5 krok 1 míchá kódy SQLite s errno (`EPERM`). Kap. 4 je odděluje.
8. **[`16` 3.1 vs. kód]** `core` nemá `kotlinx-coroutines-core` → nová závislost modulu. Bezpecak: bez námitek (verze 1.11.0 už je v `eet` i `shared`, Apache-2.0, bez CVE).
9. **[AOSP `SQLiteConnection`]** `android_metadata` se zapisuje v `open()` → `setLocaleFromConfiguration()`, tedy **před** `onConfigure`. Při změně locale proběhne `DELETE` + `INSERT` + `REINDEX LOCALIZED`. Vypne to jen `NO_LOCALIZED_COLLATORS`, který androidx helper nenastaví (kap. 6.5, [Q3]).
10. **[`16` 6.6.1, `ke` V3]** `ZarizeniTrezor` si pamatuje jen poslední `(rok, Z, posledni)`. Po dvou přeinstalacích tak znovu nabídne Z, které už bylo použité → [Q5].

---

## 2. API

### 2.1 Veřejné (`core`)

```kotlin
class PokladnaCore internal constructor(/* zaznam registru, driver, db, zapis, brana, … */) {
    companion object {
        /** Kroky 1–9 (kap. 3). Volatelné z libovolného vlákna; vnitřně Dispatchers.IO. */
        suspend fun otevri(p: OtevreniParametry): OtevreniVysledek
    }
    val prostredi: EetEnvironment
    val rezim: RezimDb                                          // z db_info (shoda s parametry, [Q2])
    val zdravi: StateFlow<ZdraviDb>
    /** Trvalá (odvozená) i jednorázová upozornění; jednorázová drží do potvrd() z UI ([rev] všichni tři). */
    val upozorneni: StateFlow<List<UpozorneniPriOtevreni>>
    fun potvrd(u: UpozorneniPriOtevreni)                        // trvalá (NedokoncenaQr, OdlozeneDb, PoskozeniNepotvrzeno(true)) potvrdit nejdou
    /** Zavře pro všechny držitele (kap. 5.3); idempotentní; instance je pak nepoužitelná. */
    suspend fun zavri()
    // 2c ([Q4 A]): val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>; suspend fun potvrdPuvodniTelefon(r)
    // PR 5+: val prodej, fronta, historie, konfigurace, overeni
    internal val db: PokladnaDb
    internal val zapis: ZapisDb
}

class OtevreniParametry(
    val prostredi: EetEnvironment,
    val rezim: RezimDb,
    val uloziste: UlozisteDb,
    val trezor: ZarizeniTrezor,
    val hodiny: Hodiny,
    val zalozeni: Zalozeni,                    // [R] krok 6: produkci nezakládat potichu
    val kontrola: KontrolaDb = KontrolaDb.PODLE_PRAVIDEL,
) { init { require(rezim == RezimDb.PLNY || prostredi == EetEnvironment.PLAYGROUND) } }

enum class Zalozeni { NEZAKLADAT, ZALOZIT }   // shared: PG a JEN_OVERENI → ZALOZIT; PRODUKCE → NEZAKLADAT, po onboardingu ZALOZIT
enum class KontrolaDb { PODLE_PRAVIDEL, VZDY_SYNCHRONNE }   // VZDY_SYNCHRONNE po měření < 100 ms (kap. 3.4)
enum class ZdraviDb { OK, POSKOZENA, ZAVRENA }
enum class RezimDb(val kod: String) { PLNY("PLNY"), JEN_OVERENI("JEN_OVERENI") }      // internal → public

sealed interface OtevreniVysledek {
    data class Ok(val core: PokladnaCore, val upozorneni: List<UpozorneniPriOtevreni>) : OtevreniVysledek  // = core.upozorneni.value
    data object NedostupnaDoOdemceni : OtevreniVysledek
    data class Poskozena(val odlozenySoubor: String, val odlozeniDokonceno: Boolean) : OtevreniVysledek
    data class ChybaIo(val kod: Int, val cekaPriznak: Boolean = false) : OtevreniVysledek  // kód SQLite (kap. 4); cekaPriznak = čeká příznak ZJISTENO (kap. 15, PR 7)
    data class Chybi(val odlozene: List<String>, val prazdnySouborExistoval: Boolean) : OtevreniVysledek   // [D] op N7
    data class NovejsiSchema(val verze: Long) : OtevreniVysledek
    data class MigraceSelhala(val z: Long, val na: Long) : OtevreniVysledek
    data class NesouladProstredi(val vDb: EetEnvironment) : OtevreniVysledek
    data class NesouladRezimu(val vDb: RezimDb) : OtevreniVysledek                  // [Q2 A]
    data class NevhodnaPlatforma(val neshody: List<NeshodaPragmy>) : OtevreniVysledek
    data class NeocekavanaChyba(val typ: String) : OtevreniVysledek                 // [Q10 A]; jen simpleName, bez zprávy
}

sealed interface UpozorneniPriOtevreni {
    // trvalá, odvozená při každém otevření (a v PR 5 po změně rezervace)
    data class NedokoncenaQr(val poradCis: String, val pridelen: Long, val castkaQr: Long?, val celkem: Long?) : UpozorneniPriOtevreni
    data class OdlozeneDb(val nazvy: List<String>) : UpozorneniPriOtevreni          // v PRODUKCI kritické (kap. 6.6)
    // jednorázová, do potvrd()
    data class PrerusenePokusy(val pocet: Int) : UpozorneniPriOtevreni
    data class Migrace(val z: Long, val na: Long, val snimek: String) : UpozorneniPriOtevreni
    // [Q1 A]: opakovane = false jednorázové; true = TRVALÉ, odvozené při každém otevření z udalost:
    // ≥ 2× POSKOZENI_NEPOTVRZENO za posledních 30 dní (čas v budoucnosti = v okně), zmizí samo, až zbude < 2
    data class PoskozeniNepotvrzeno(val opakovane: Boolean) : UpozorneniPriOtevreni
    data class TrezorNedostupny(val kod: Int) : UpozorneniPriOtevreni               // 2c
    data object ZnackaNezapsana : UpozorneniPriOtevreni                             // 2c
}
```

Kontrakt výpisů [D, `bz` N-d, pož. 5]: `toString()` výsledků, upozornění, `RozhodnutiZarizeni`, `Trezor.Nalezeno` (přepsat, je to `data class`), `ChybaSouboruException` a `MigraceException` neobsahuje cestu, instalaci, značku ani otisk situace. Hlídá to test.

**`UlozisteDb`** [D, `bz` N-l]: neprůhledný typ. Adresář si odvodí platforma v `core`, zvenku se nepřijímá.

```kotlin
abstract class UlozisteDb internal constructor() {
    internal abstract val klic: String               // kanonická cesta adresáře
    internal abstract val tovarna: DriverFactory
    internal abstract val soubory: SouboryDb         // čtení (PR 1)
    internal abstract val upravy: UpravySouboruDb    // zápis (kap. 6.2)
    internal abstract fun otevriJenProCteni(n: NazevSouboru): CteciDb   // kap. 6.3, 7
    internal abstract val jeIos: Boolean
}
// androidMain: fun ulozisteDb(context: Context): UlozisteDb      → context.noBackupFilesDir/pokladna
// iosMain:     fun ulozisteDb(): UlozisteDb                      → Application Support/pokladna
// testy a JVM: internal fun ulozisteDbVAdresari(…)              → jen testy a nástroje
internal interface CteciDb : AutoCloseable {   // otevření jen pro čtení BEZ správy schématu, bez locale zápisu
    fun userVersion(): Long; fun dbInfo(): DbInfoCteni?; fun otiskObsahu(): String; fun integrityCheck(): Boolean
}
```

`CteciDb` podle platformy:

- **Android:** `SQLiteDatabase.openDatabase(cesta, null, OPEN_READONLY or NO_LOCALIZED_COLLATORS)`.
- **iOS:** SQLiter jen pro čtení, nebo URI `file:…?mode=ro`. **Ověřit.**
- **JVM:** `SQLiteConfig.setReadOnly`.

U DB ve WAL je nutné **ověřit** čtení se stávajícím `-shm` (`bz` S4).

**Trvalá chyba `CteciDb`** (`op` S2 2. kola, zúžená opravou N5; `jeTrvalaChybaCteni` v `MapovaniVyjimek.kt`) = u **existujícího** souboru jen:

- `READONLY_CANTINIT`, `READONLY_DIRECTORY`, `READONLY_DBMOVED`;
- `CANTOPEN` se známým `errno` mimo `EPERM`, `EINTR`, `EIO`, `ENOMEM`, `EACCES`, `ENFILE`, `EMFILE`, `EAGAIN`. `errno` (`sqlite3_system_errno`) zná jen iOS, jinde je `CANTOPEN` vždy přechodné.

Ostatní kódy (prosté `READONLY`, `READONLY_RECOVERY`, `READONLY_CANTLOCK`, `CANTOPEN` bez `errno`, `IOERR`, `PERM`, `BUSY`) jsou `ChybaIo` a příznak zůstane. Na iOS bez dostupných chráněných dat ([Q9 A]) není chyba nikdy trvalá. **WAL bez `-shm` trvalou chybou není** a reálně nenastane: spojení jen pro čtení `-shm` založí (ověřeno JVM, iOS simulátor, Android API 31 i 35). Ověřený případ trvalé chyby: iOS, DB ve WAL bez souboru `-wal` (`CANTOPEN`, `errno` `ENOENT`). Trvalá chyba je „nelze potvrdit“, nikoli přechodná I/O chyba:

- u příznaku `ZJISTENO` → odložit (jinak trvalé `ChybaIo` a stojící produkce);
- u existujícího snímku → „nevyhovuje“, vznikne nový s dalším `-n`.

Ostatní I/O (`IOERR`, `PERM`, `BUSY`) se mapují podle kap. 4.

### 2.2 Platformní rozhraní (`core.platform`, implementuje PR 7; v 2b/2c jen fake)

`Hodiny`, `Trezor<T>` a `ZarizeniTrezor` podle `16` kap. 3.4 **[R]**, se smlouvou doplněnou pro PR 7:

- `ulozZnackuInstalace(prostredi, uuid)` **nahradí** předchozí značku prostředí. Android: založí `eet-instalace-{prostredi}-{uuid}`, ostatní `eet-instalace-{prostredi}-*` smaže. `false` = nezapsáno.
- `znackaInstalace` při více aliasech vrátí nejnovější, nebo `Chybi`, nikdy výjimku.
- `Nedostupny(−25308)` = `ERR_SEC_INTERACTION_NOT_ALLOWED` (konstanta v `core`).
- **Stav řady** ([Q5 A], `ke` V3): `stavyRady(prostredi): Trezor<List<StavRady>>` = všechna `(rok, Z, posledni)` za aktuální a předchozí rok, místo jediného posledního. `ulozStavRady` přidá nebo zvýší položku `(rok, Z)` a nikdy ji nesníží. Detekce (2b, 2c) do trezoru stav řady **nezapisuje** (`bz` N-h, test).

### 2.3 Interní

```kotlin
internal class OtevreniDb(p: OtevreniParametry) { fun proved(): OtevreniVysledek }               // kap. 3
internal object RegistrDb { val scope: CoroutineScope; fun zaznam(klic: String): Zaznam }      // kap. 5
internal class Zaznam { val mutex: Mutex; var instance: PokladnaCore? }
internal class BranaDb { fun overOk(); fun <T> hlidej(blok: () -> T): T; fun hlasPoskozeni(z: ZdrojPoskozeni) }   // kap. 6.4
internal class ZapisDb { val dispatcher: CoroutineDispatcher; suspend fun <T> zapis(blok: PokladnaDb.() -> T): T; fun <T> zapisovaTransakce(…): T }  // kap. 10
internal interface DriverFactory {
    val soubory: SouboryDb
    fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver
    fun obnovPragmy(driver: SqlDriver)                           // D2 = B1, jen v *DriverFactory.kt (kontrola SQL)
}
internal interface SpravaSchematu { /* PR 1 + */ fun overIdentitu(driver: SqlDriver) }   // před predMigraci/migruj, z ≥ 1
internal expect fun sqliteKod(t: Throwable): Int?                // kap. 4.2; null = bez kódu
internal class ChybaSouboruException(val kod: Int, val domena: String, val pristup: Boolean) : Exception("Chyba souboru DB: $domena $kod")
enum class DuvodPoskozeni { /* PR 1 */ …, DB_INFO_CHYBI, DB_INFO_NEPLATNE, KONTROLA, SQLITE_CORRUPT, PRIZNAK }
```

---

## 3. Algoritmus otevření

### 3.1 Pořadí

`Chybi` (krok 6a) se zjišťuje **před** otevřením, protože helper i SQLiter soubor založí. Identita (krok 6b) se ověřuje **před** migrací v háku správy schématu. `quick_check` (krok 4) běží až po migraci.

```kotlin
suspend fun otevri(p): OtevreniVysledek {
    val z = RegistrDb.zaznam(p.uloziste.klic + "/" + SouborDb(p.prostredi).nazev)
    return z.zamkni {                                             // kap. 5.1; čekání na zámek je zrušitelné
        withContext(Dispatchers.IO + NonCancellable) {           // otevírání a přesuny se nepřeruší v půli (op S10)
            z.instance?.let { c ->
                if (c.zdravi.value == OK) {
                    if (c.rezim != p.rezim) return@withContext NesouladRezimu(c.rezim)   // ke S1, op N3
                    c.obnovOdvozenaUpozorneni()                    // OdlozeneDb z disku, NedokoncenaQr z DB
                    return@withContext Ok(c, c.upozorneni.value)
                }
                c.zavriPodZamkem(); z.instance = null              // POSKOZENA/ZAVRENA → znovu od kroku 1 (op V1, bz N-f)
            }
            OtevreniDb(p).proved().also { if (it is Ok) z.instance = it.core }
        }
    }
}

fun OtevreniDb.proved(): OtevreniVysledek {
    // 1a dostupnost: trezor (Keychain AfterFirstUnlock)
    val znacka = p.trezor.znackaInstalace(p.prostredi)
    if (znacka is Nedostupny && znacka.kod == ERR_SEC_INTERACTION_NOT_ALLOWED) return NedostupnaDoOdemceni
    return try {
        // 1b adresář (lstat; symlink → ChybaIo, bz N-c)
        when (val a = u.upravy.stavAdresare()) {
            CITELNY -> Unit
            NEEXISTUJE -> u.upravy.zalozAdresar()                  // adresář odvozuje core (bz N-l); ochrana iOS kap. 6.2
            is NECITELNY -> throw ChybaSouboruException(a.kod, a.domena, pristup = true)
        }
        // 2a příznak (kap. 6.3)
        u.upravy.ctiPriznak(s.priznak)?.let { prz -> poPriznaku(Priznak.parse(prz))?.let { return it } }   // null = pokračovat
        // 1c předkontrola bez zápisu (PR 1) + 6a Chybi
        val stav = PredkontrolaDb.proved(u.soubory, s, verzeKodu)   // CHYBI | PRAZDNY | EXISTUJE(verze)
        if (stav != EXISTUJE && p.zalozeni == NEZAKLADAT) return Chybi(odlozene(), stav == PRAZDNY)
        // 3 + 5 otevření, pragmy, identita PŘED migrací, migrace se snímkem (kap. 7)
        val sprava = ZalozeniDb(parametryDb(), p.hodiny, povolitZalozeni = p.zalozeni == ZALOZIT,
                                ocekavane = p.prostredi to p.rezim, snimkovac = Snimkovac(u, s))
        val d = otevriDb(u.tovarna, s, sprava, priPoskozeni = brana::priPoskozeniPriOtevirani)
        if (brana.poskozeniPriOtevirani) { d.close(); return poPoskozeniPriOtevirani() }   // Android onCorruption + úspěšné znovuotevření (op S5) → příznak ZJISTENO, krok 2a
        poOtevreni(d, sprava)                                      // zavře d při každém výsledku kromě Ok
    } catch (t: Throwable) {
        mapuj(t, u.jeIos)                                          // kap. 4; Poskozena → odloz() (kap. 6.3)
    }
}

fun poOtevreni(d, sprava): OtevreniVysledek = d.zavritKromeOk {
    val db = pokladnaDb(d)
    // 6b identita: u nové DB a bez migrace se ověří zde, jinak už v háku (kap. 3.3)
    sprava.overIdentitu(d)
    // 4 quick_check
    val synchronne = sprava.provedena != null || kontrolaPoMigraciCeka(db) || p.kontrola == VZDY_SYNCHRONNE
    if (synchronne && !sprava.zalozeno) KontrolaIntegrity.quickCheck(d)   // ≠ ok → PoskozenaDbException(KONTROLA)
    val zapis = ZapisDb(d, db, u.tovarna::obnovPragmy, brana)
    if (synchronne) zapis.zapisovaTransakce { oznacKontroluPoMigraciHotovou() }   // R5, až po vzniku ZapisDb (op N5)
    val upozorneni = Upozorneni()
    sprava.provedena?.let { upozorneni += Migrace(it.z, it.na, it.snimek) }
    potvrzeniPoPriznaku?.let { zapis.zapisovaTransakce { udalost(POSKOZENI_NEPOTVRZENO) }; upozorneni += it }   // [Q1 A]
    // 7 klon a restart řady – 2c ([Q4 A]), kap. 8
    // 8 obnova po pádu (kap. 9)
    ObnovaPoPadu(db, zapis, p.hodiny).proved(upozorneni)
    // 9
    val core = PokladnaCore(z, d, db, zapis, brana, upozorneni, …)
    core.obnovOdvozenaUpozorneni()
    if (!synchronne && !sprava.zalozeno) core.spustKontroluNaPozadi()
    Ok(core, core.upozorneni.value)
}
```

### 3.2 Stavy souboru a výsledek kroku 1c/6a

| `.db` | `-wal` | `Zalozeni` | Výsledek |
|---|---|---|---|
| neexistuje (`ENOENT`, adresář čitelný) | chybí nebo 0 B | `NEZAKLADAT` | `Chybi(odlozene, false)`, nic nevznikne |
| 0 B | chybí nebo 0 B | `NEZAKLADAT` | `Chybi(odlozene, true)` (prázdný soubor nenese data) |
| platná hlavička, `user_version = 0`, prázdné schéma (pád při zakládání) | – | `NEZAKLADAT` | `zaloz()` hodí `ZalozeniZakazanoException` → `Chybi(…, true)` (`op` S3) |
| neexistuje / 0 B / `user_version = 0` | chybí nebo 0 B | `ZALOZIT` | založit; `zalozeno = true` jen ze skutečného volání `zaloz()` |
| neexistuje / 0 B | > 0 B | libovolné | `Poskozena` (`OSIRELY_ZURNAL`, PR 1) |
| nepřístupný | – | libovolné | iOS podle [Q9], jinde `ChybaIo`, **nikdy `Chybi`** |

### 3.3 Identita DB před migrací (`op` V5)

`SpravaSchematu.overIdentitu(driver)` je jen čtení: `SELECT prostredi, rezim, instalace FROM db_info WHERE id = 1`. Tabulka `db_info` se nepřestavuje (kap. 8 `16`), dotaz proto funguje v každé verzi ≥ 1. Volá se:

- iOS/JVM: `SpravaVerze.proved` pro `z ≥ 1` hned po `over(z)`, před `predMigraci`;
- Android: `onConfigure` pro `db.version ≥ 1`, **až po** výslovné kontrole `z > verze` → `sprava.novejsi()` → `NovejsiSchema` (jako iOS/JVM; helper by `onDowngrade` volal až po `onConfigure`, `op` N1 2. kola), před `predMigraci`;
- znovu v `poOtevreni`, kde to pokrývá DB právě založenou nebo bez migrace (levné).

| Stav | Výsledek |
|---|---|
| řádek chybí | `PoskozenaDbException(DB_INFO_CHYBI)` (trigger `db_info_nemazat` → cizí nebo poškozený soubor) |
| neznámý kód `prostredi`/`rezim` (CHECK porušen) | `PoskozenaDbException(DB_INFO_NEPLATNE)` |
| `prostredi` ≠ očekávané | `NesouladProstrediException` → `NesouladProstredi` |
| `rezim` ≠ očekávaný | `NesouladRezimuException` → `NesouladRezimu` ([Q2 A]) |

Před tímto krokem se nezapisuje nic, žádný snímek ani migrace. Jediná výjimka je Android `android_metadata` (kap. 6.5).

### 3.4 `quick_check` (krok 4)

- **Synchronně [R]:** po migraci; dokud v `nastaveni` je `kontrola_po_migraci ≠ 0` (R5); nebo `VZDY_SYNCHRONNE`. Nad právě založenou DB ne. Po příznaku běží `integrity_check` jen pro čtení **před** otevřením (kap. 6.3, [Q1 A]).
- **Na pozadí:** korutina ve scope instance (`SupervisorJob` + `Dispatchers.IO`) na **čtecím** spojení. Ve WAL čte snímek a zápisy neblokuje. Na iOS má SQLiter jedno čtecí spojení, čtení UI během kontroly počká. `PRAGMA quick_check(10)` ≠ jediný řádek `ok` → `hlasPoskozeni(KONTROLA)`. CORRUPT/NOTADB také. I/O, `BUSY` a zrušení ne: tiše skončit, při dalším startu znovu.
- **Timeout** žádný (`SqlDriver` neumí `sqlite3_interrupt`). `zavri()` na kontrolu počká (`cancelAndJoin`, kap. 5.3). Doba je omezená velikostí DB a změří ji měření (kap. 11).
- **Měření [R]:** `MereniKontrolyTest` na ročním **i pětiletém** vzorku (`bz` pož. 10). Bude-li výsledek < 100 ms na Androidu 12, výchozí hodnota se přepne na `VZDY_SYNCHRONNE` (rozhodne autor, zapsat do `16`).
- Během kontroly je `zdravi = OK` a prodej běží (`16` N9). Tržby vzniklé mezitím při selhání zůstanou v odloženém souboru a hlídá je `OdlozeneDb` (kap. 6.6).

---

## 4. Mapování výjimek na `OtevreniVysledek`

### 4.1 Tabulka (fail-closed)

**Průchod řetězcem příčin** (`najdi`, hloubka 16; `op` S1):

1. první typovaná výjimka shora (`PoskozenaDbException`, `NovejsiSchemaException`, `Nesoulad*Exception`, `NeshodaPragmat*Exception`, `ZalozeniZakazanoException`, `ChybaSouboruException`);
2. jinak první výjimka s **konkrétním** kódem SQLite. Holá `SQLiteException` bez kódu se přeskočí, např. Android „Failed to change locale…“, která obaluje `SQLiteDatabaseCorruptException`;
3. kód 1 (`SQLITE_ERROR`) až jako poslední záloha.

`MigraceException` se vyhodnotí podle kódu své příčiny: I/O nebo FULL → `ChybaIo`, CORRUPT → `Poskozena`, jinak `MigraceSelhala`. Rozhoduje primární kód (`kod and 0xFF`).

| Zdroj | Příklady | Výsledek | Soubory |
|---|---|---|---|
| trezor `Nedostupny(−25308)` | iOS před 1. odemčením | `NedostupnaDoOdemceni` | nic |
| `ChybaSouboruException(pristup = true)` | `EPERM`, `EACCES`, `NSFileReadNoPermissionError` 257 | iOS [Q9], jinde `ChybaIo(3)` | nic |
| `ChybaSouboruException` jiná, symlink | `EIO`, neúplné čtení hlavičky | iOS [Q9], jinde `ChybaIo(10)` | nic |
| `PoskozenaDbException` (`OSIRELY_ZURNAL`, `KRATKY_SOUBOR`, `HLAVICKA`, `ZAPORNA_VERZE`, `NEPRAZDNE_SCHEMA`, `DB_INFO_CHYBI`, `DB_INFO_NEPLATNE`, `KONTROLA`) | | `Poskozena` | odložit |
| SQLite **11 CORRUPT** (267, 523, 779), **26 NOTADB** | Android `SQLiteDatabaseCorruptException`; JVM, iOS kód | `Poskozena` | odložit |
| `ZalozeniZakazanoException` | `NEZAKLADAT` + `user_version = 0` | `Chybi(…, true)` | nic |
| `NovejsiSchemaException` | | `NovejsiSchema` | nic |
| `NesouladProstrediException`, `NesouladRezimuException` | | `NesouladProstredi`, `NesouladRezimu` | nic |
| `NeshodaPragmatException`, `NeshodaPragmatZapisException` (`ke` N-d) | | `NevhodnaPlatforma` | nic |
| `MigraceException` s jinou příčinou | CONSTRAINT, chyba migrace | `MigraceSelhala` | rollback, snímek zůstává |
| **10 IOERR** (vč. 8458 `CORRUPTFS`), **14 CANTOPEN**, **3 PERM**, **23 AUTH**, **8 READONLY** | `SQLiteDiskIOException`, `…CantOpen…`, `…AccessPerm…`, `…ReadOnly…` | iOS [Q9], jinde `ChybaIo(kod)` | nic |
| **13 FULL** | `SQLiteFullException`, `VACUUM INTO`, kontrola místa | `ChybaIo(13)` | smazat jen `.tmp` |
| **5 BUSY**, **6 LOCKED**, 7 NOMEM, 9 INTERRUPT, 15 PROTOCOL, jiný kód | | `ChybaIo(kod)` | nic |
| CONSTRAINT 19 mimo migraci, MISUSE 21, RANGE 25, `IllegalStateException`, jiné | chyba programu | [Q10 A] `NeocekavanaChyba(typ)` | nic |
| `CancellationException` | | propaguje | nic |

**Nikdy na `Poskozena` ani `Chybi`:** I/O (všechna `IOERR*`), `CANTOPEN`, `PERM`, `AUTH`, `READONLY`, `FULL`, `BUSY`/`LOCKED`, `NOMEM`, chyby souborů, chyby trezoru, `NovejsiSchema`, neshoda pragmat, neznámé výjimky.

### 4.2 Kód SQLite podle platformy (`expect fun sqliteKod(t): Int?`)

| Platforma | Zdroj kódu |
|---|---|
| Android | podle třídy: `SQLiteDatabaseCorruptException` → 11 (zahrnuje NOTADB), `SQLiteDiskIOException` → 10, `SQLiteCantOpenDatabaseException` → 14, `SQLiteAccessPermException` → 3, `SQLiteReadOnlyDatabaseException` → 8, `SQLiteFullException` → 13, `SQLiteDatabaseLockedException` → 5, `SQLiteTableLockedException` → 6, `SQLiteOutOfMemoryException` → 7, `SQLiteConstraintException` → 19, `SQLiteMisuseException` → 21, `SQLiteBindOrColumnIndexOutOfRangeException` → 25; jiná `SQLiteException` → kód ze zprávy `(code N …)`, jinak `null` (= přeskočit) |
| JVM | `java.sql.SQLException.errorCode` (xerial dává primární kód); **ověřit** |
| iOS | výjimka SQLiter s kódem chyby; **ověřit veřejné API**, záloha: kód ze zprávy |

Mapování je čistá funkce v `commonMain` s parametrem `jeIos`. Tabulkový test pokrývá obě větve na všech platformách.

---

## 5. Souběh, registr a zavírání

### 5.1 Registr [D]

`RegistrDb` má mapu `klic → Zaznam(mutex, instance)`. Krátký globální zámek chrání jen samotnou mapu (`op` S10: pod jedním globálním zámkem by čekání na `Pool.close` v SQLiteru zablokovalo všechna otevření). `klic` = kanonická cesta adresáře + název souboru z enumu. `RegistrDb.scope` = `SupervisorJob` + `Dispatchers.IO`, nezávislý na instancích.

- **Pod zámkem záznamu běží:** `OtevreniDb.proved` (příznak, předkontrola, otevření, migrace, synchronní kontrola, odložení), `zavriPodZamkem`, zavření po poškození. Přejmenovává se jen se zavřeným driverem a jen pod zámkem.
- **Druhé otevření** vrátí tutéž zdravou instanci, pokud souhlasí režim; jinak `NesouladRezimu`. Odvozená upozornění se přepočítají. Nezdravou instanci zavře a otevře znovu (kap. 3.1).
- **Zámek není reentrantní** (`op` N9; sjednoceno podle `op` N4 2. kola): `otevri` i `zavri` zamykají jen přes jeden pomocník `Zaznam.zamkni { }`. Ten přidá do kontextu korutiny prvek `DrzitelZamku(klic)` a před zamčením zkontroluje, že tentýž klíč v kontextu není. Jinak hodí `IllegalStateException`, v testech to selže. `Mutex.withLock(owner)` se nepoužívá: se společným vlastníkem by souběžný volající místo čekání spadl.
- **Zrušení volajícího:** čekání na zámek je zrušitelné. Samotné otevírání běží v `NonCancellable` (blokující I/O se přerušit nedá, přesuny se nesmí zastavit v půli). Instance registrovaná po zrušení volajícího zůstane v registru a další `otevri` ji dostane (test).
- **Mezi procesy** neřešeno, **předpoklad je jeden proces na adresář DB**: ostrou DB otevírá jen hlavní proces, zkušební proces (`:zkouska`, `45`) má vlastní adresář a vlastní registr. Kontrola hlavního procesu je hotová (`vyzadujHlavniProces`, `32` kap. 7.7).

### 5.2 Testy a registr

Testy schématu obcházejí registr přes interní `otevriDb` (`JvmOtevreniDbTest` zůstává). Registr se po každém testu čistí (`RegistrDb.vycistiProTesty()`).

### 5.3 Zavírání (`op` V1, `bz` S1/S2, `ke` S5)

```text
zavri():                         veřejné; idempotentní
  zaznam.zamkni { if (zaznam.instance === this) { zavriPodZamkem(); zaznam.instance = null } }

zavriPodZamkem():                withContext(NonCancellable)
  1. brana.zavri()               nové operace selžou (DbZavrenaException; zdravi = ZAVRENA, POSKOZENA zůstane)
  2. kontrola?.cancelAndJoin()   blokující quick_check nejde přerušit → počká se na jeho konec
  3. (PR 6) fronta.zastavAPockej()   pokus s běžícím HTTP doběhne a zapíše výsledek, než se zavře driver (ke S5)
  4. withContext(zapis.dispatcher) { driver.close() }   po rozběhnutém zápisu; nic nezavírá driver za běhu dotazu
  5. scope.cancel()              scope instance až nakonec

hlasPoskozeni(zdroj):            kap. 6.4
  if (!zdravi.compareAndSet(OK, POSKOZENA)) return       idempotence bez experimentálních atomik (op N4)
  zapiš příznak ZJISTENO (jen když žádný není)
  RegistrDb.scope.launch { zavri() }                       NIKDY ve scope instance (bz S1)
```

`close()` posledního spojení provede checkpoint WAL do `.db`. Platí i pro poškozenou DB: drivery neumí `SQLITE_DBCONFIG_NO_CKPT_ON_CLOSE` a riziko je přijaté (`op` S5). Odložené soubory proto u poškození zjištěného **po** otevření odpovídají stavu po zavření. Bajtová shoda s originálem platí jen pro důvody z předkontroly (kap. 11).

---

## 6. Poškození

### 6.1 Názvy (typované, jen ze `SouborDb`)

```kotlin
internal sealed class NazevSouboru(val nazev: String) {          // konstruktory internal, vstup zvenku nikdy
    class Db; class Pomocny /* -wal, -shm, -journal */; class Odlozeny(val cas: Long, val n: Int); class Snimek(val z: Long, val n: Int)
    sealed class Smazatelny : NazevSouboru { class Priznak; class PriznakTmp; class SnimekTmp }
}
// SouborDb(prostredi):
//   db               pokladna-<p>.db  (+ -wal, -shm, -journal)
//   priznak          pokladna-<p>.poskozena          (+ .tmp pro atomický zápis)
//   odlozeny(cas, n) pokladna-<p>.db.poskozena-<epoch s>[-n]   (+ -wal, -shm, -journal → párování pro ruční obnovu)
//   snimek(z, n)     pokladna-<p>.db.pred-migraci-v<z>[-n]     (+ .tmp)
// Výpis odložených: jen hlavní soubory, kotvený regex
//   ^pokladna-(playground|produkce)\.db\.poskozena-\d{1,12}(-\d{1,4})?$   (bz N-b, op N2) → typovaně (cas, n)
```

### 6.2 `UpravySouboruDb` (jen zápis; `SouboryDb` zůstává jen pro čtení)

```kotlin
internal interface UpravySouboruDb {
    fun stavAdresare(): StavAdresare                      // CITELNY | NEEXISTUJE | NECITELNY(kod, domena); symlink → NECITELNY
    fun zalozAdresar()                                    // iOS s ochranou CompleteUntilFirstUserAuthentication
    fun vypisOdlozene(s: SouborDb): List<NazevSouboru.Odlozeny>
    fun existuje(n: NazevSouboru): Boolean                // lstat / NOFOLLOW_LINKS; ENOENT = false; symlink → výjimka (bz N-c)
    fun ctiPriznak(n: Smazatelny.Priznak): String?        // čte ≤ 257 B, delší = neplatný
    fun zapisPriznak(obsah: String, jenZ: StavPriznaku?)  // kap. 6.3
    fun smaz(n: Smazatelny)                               // typově jen příznak, jeho .tmp a .tmp snímku
    fun presun(z: NazevSouboru, na: NazevSouboru): Boolean   // bez přepsání; false = zdroj neexistuje
    fun fsyncSouboru(n: NazevSouboru)                     // op V3
    fun fsyncAdresare()                                   // Android Os.open(dir, O_RDONLY) + Os.fsync (op S9); JVM FileChannel.force; iOS F_FULLFSYNC
    fun volneMisto(): Long                                // Android/JVM usableSpace, iOS NSFileSystemFreeSize (bz N-g)
    fun cestaProSqlite(n: Smazatelny.SnimekTmp): String   // absolutní, jen pro `VACUUM INTO ?`
}
```

- **Přesun bez přepsání:** Android/JVM `Files.move` **bez** `REPLACE_EXISTING` i `ATOMIC_MOVE` (`ATOMIC_MOVE` na Unixu cíl potichu přepíše), iOS `moveItemAtPath`. Kontrolu a přesun uvnitř procesu kryje zámek.
- **Statická kontrola** (`bz` pož. 2): v produkčním `core` žádné `delete`/`deleteDatabase`/`REPLACE_EXISTING`/`ATOMIC_MOVE` mimo `smaz` a zápis příznaku. Hlídá to grep v `tools/ci/kontrola-sql.sh` (nový vzor) nebo pravidlo detektu.
- **fsync** příznaku, snímku a adresáře je povinný. Selhání (sjednoceno, `op` N5 2. kola):
  - u snímku → `ChybaIo`, bez migrace;
  - při zápisu příznaku (krok 1 odložení) → nic nepřesouvat, `Poskozena(T, false)`;
  - v krocích 2–4 odložení → `Poskozena(T, false)`, příznak zůstane a další otevření pokračuje.
- **iOS ochrana souborů** (`bz` S6): příznak, jeho `.tmp` i `.tmp` snímku zapisuje `core` výslovně s `NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication`. Třída `Complete` by BG tasku vracela `EPERM` a vedla trvale na `NedostupnaDoOdemceni`. `isExcludedFromBackup` pro celý adresář a S-test třídy ochrany přidá PR 7 (kap. 15).

### 6.3 Příznak a odložení (krok 2; pod zámkem, driver zavřený)

**Příznak** je ASCII ≤ 256 B: `v1;stav=<ZJISTENO|ODKLADANI>;cil=<T>;duvod=<DuvodPoskozeni>;cas=<epoch>`.

- Parser je striktní: kotvený regex, `cas` 1–12 číslic, `n` ≤ 9999. `cil` se nepoužije jako cesta, `T` se vždy znovu sestaví ze `SouborDb.odlozeny(cas, n)` (`bz` N-a).
- Neplatný obsah = `stav=ZJISTENO`, nový `T`, `duvod=PRIZNAK`.
- Příznak nikdy neobsahuje data, instalaci ani cestu.

**Atomický zápis** (`op` S4, `bz` N-a):

1. `PriznakTmp` (zbylý se smaže, je `Smazatelny`) založit s `CREATE_NEW`;
2. zapsat, fsync;
3. přejmenovat na `Priznak`;
4. fsync adresáře.

Přejmenování smí cíl přepsat **jen** při přechodu `ZJISTENO → ODKLADANI`. `ODKLADANI` se nikdy nepřepíše a `ZJISTENO` se zapíše jen tam, kde příznak není. Pád uprostřed nechá buď starý platný příznak, nebo žádný. Nikdy nevznikne 0B příznak, kvůli kterému by se odložila zdravá DB.

```text
odloz(duvod):
  1. není-li příznak ODKLADANI: T = odlozeny(ted, n) s nejmenším n ≥ 1 bez T, T-wal, T-shm, T-journal;
     zapiš příznak ODKLADANI (cil=T).  Selhání → nic nepřesouvat, Poskozena(T, false)  (bz N-a)
  2. presun(.db → T)               ← první: nikdy nevznikne „starší DB bez svého WAL“
  3. presun(-wal → T-wal), presun(-shm → T-shm), presun(-journal → T-journal); fsync adresáře
  4. smaz(příznak), fsync adresáře
  5. Poskozena(T, true)            chyba v 2–4 → příznak zůstane, Poskozena(T, false); další otevření pokračuje
```

| Pád po kroku | Stav | Další otevření |
|---|---|---|
| 1 | příznak `ODKLADANI`, DB beze změny | dokončí 2–4 se stejným T |
| 2 | příznak, `T`, `-wal`/`-shm` u původního jména | dokončí 3–4, párování T/T-wal zůstane |
| 3 | příznak, vše v T* | smaže příznak |
| 1–3 a příznak se neuložil | `.db` chybí a `-wal` > 0 → `OSIRELY_ZURNAL` → druhé odložení; `-wal` 0 B → `Chybi` (produkce se potichu nezaloží) | bezpečné |

**`poPriznaku(prz)`:**

| Příznak | Podmínka | Postup |
|---|---|---|
| `ODKLADANI` | – | dokončit odložení → `Poskozena` |
| `ZJISTENO` | `.db` neexistuje | smazat příznak, standardní cesta (→ `Chybi` / založení) (`op` S6) |
| `ZJISTENO` | `user_version` z hlavičky < verze kódu | odložit bez kontroly (`op` S6): kombinace poškození a aktualizace je vzácná a migrace nad podezřelou DB by byla zápis |
| `ZJISTENO` | jinak, [Q1 A] | `otevriJenProCteni(.db)` → `integrity_check` **bez správy schématu a bez zápisu** (`bz` S4). `ok` → pokračovat standardní cestou; po otevření `udalost(POSKOZENI_NEPOTVRZENO)` a **až po jejím commitu** smazat příznak (`op` N2) + jednorázové upozornění `PoskozeniNepotvrzeno(false)`. ≥ 2 nepotvrzená poškození za posledních 30 dní (`pocetTypuOd`, čas v budoucnosti = v okně) → **trvalé** `PoskozeniNepotvrzeno(true)`, odvozené při každém otevření, nejde potvrdit a zmizí samo; nabídka odložení v UI je požadavek PR 5/7 (kap. 15). Selže, CORRUPT nebo trvalá chyba `CteciDb` (kap. 2.1) → odložit. Jiná I/O → mapovat (kap. 4), příznak zůstane |
| `ZJISTENO` | [Q1 B] | odložit |

### 6.4 Poškození za běhu [R]

`BranaDb` obaluje přístup k DB (zápisy `ZapisDb`, kontrolu na pozadí, dotazy PR 5+). Spouštěče:

- (a) výjimka s kódem 11/26;
- (b) selhaný `quick_check`;
- (c) Android `onCorruption` (háček `priPoskozeni`).

Postup je v kap. 5.3: příznak `ZJISTENO`, `zdravi = POSKOZENA`, zavření ve scope registru. Soubor se přejmenuje až při dalším otevření (`16` N-3). Další `otevri` (i hned po hlášení) najde nezdravou instanci, zavře ji a projde krokem 2a (test).

**Android `onCorruption`** volá framework i během otevírání (`SQLiteDatabase.open` → `onCorruption` → nový pokus). Před vznikem instance háček jen nastaví `brana.poskozeniPriOtevirani` a nikdy nic nemaže ani nezavírá (D5). Projeví se buď výjimka (→ mapování), nebo úspěšné znovuotevření (→ kap. 3.1, zavřít, příznak `ZJISTENO`, krok 2a).

- **Režim otevírání** (`op` N2 2. kola): dokud instance nevznikla, `BranaDb.hlasPoskozeni` nic nezavírá ani nespouští ve scope registru. Jen nastaví `poskozeniPriOtevirani` a výjimku nechá projít do `mapuj`.
- **Druhé `onCorruption` v témže `otevri`** (`op` N7 2. kola): například znovu při kontrole jen pro čtení po příznaku. Rovnou odložit bez další kontroly.

### 6.5 Android `android_metadata` – [Q3]

Fakta jsou v kap. 1, nález 9. Zápis po změně locale proběhne před jakoukoli naší kontrolou, a to i do souboru, který pak odmítneme (`bz` N-m). Testy „bez zápisu“ na Androidu tabulku tolerují. `REINDEX LOCALIZED` u nás nic nepřestaví. `checkDatabaseWiped` běží jen s `debug.sqlite.wipecheck`. Nezávisle na [Q3] se pragmy na Androidu nastavují přes `execPerConnectionSQL` (kap. 10). `CteciDb` (kap. 2.1) locale nezapisuje díky `NO_LOCALIZED_COLLATORS`, a proto je i základem varianty [Q3 B].

### 6.6 Odložené soubory a neodeslané tržby (`ke` V1, `bz` V1)

- `OdlozeneDb(nazvy)` se přepočítá při **každém** `otevri` (i při vrácení instance z registru) z `vypisOdlozene`. V 2b potvrdit nejde.
- **Ukončení varování** (`op` S3 2. kola): soubory se nikdy nemažou, varování proto potřebuje stav „vyřešeno“ pro každý odložený soubor. Ten vznikne buď po doslání jeho tržeb `CEKA` (fáze 4, [Q8 A]), nebo výslovným potvrzením uživatele s auditem (`udalost` s názvem souboru, například „vyřešeno mimo aplikaci, ověřeno v DIS+“). Vyřešené soubory se ve výpisu dál ukazují, ale bez kritického varování a bez blokace notifikace. Požadavek pro fázi 4 a PR 6/7 (kap. 15). 2b žádný stav „vyřešeno“ nemá.
- V produkci jde o **kritické** varování: odložená DB může obsahovat tržby `CEKA`, včetně tržeb vzniklých během kontroly na pozadí, které nikdo nedošle (§ 20, § 24).
- Požadavky na PR 6/7 (kap. 15): notifikaci 24 h nerušit, dokud existují nevyřešené odložené soubory; nová prázdná DB ji nesmí zrušit (`16` kap. 5.9). Doslání z odložené DB řeší [Q8].
- `Chybi(odlozene ≠ ∅)` a `OdlozeneDb` jsou pro onboarding i kap. 8 signál „DB se dříve používala“ (`ke` V2, [Q5]).

---

## 7. Migrace se snímkem (krok 5)

```kotlin
internal class ZalozeniDb(
    p: ParametryDb, hodiny: Hodiny, val povolitZalozeni: Boolean, ocekavane: Pair<EetEnvironment, RezimDb>,
    snimkovac: Snimkovac?,
    override val verze: Long = PokladnaDb.Schema.version,                                  // test: 2
    private val migrace: (SqlDriver, Long, Long) -> Unit = { d, z, na -> PokladnaDb.Schema.migrate(d, z, na) },
) : SpravaSchematu {
    var zalozeno = false; var provedena: ProvedenaMigrace? = null
    override fun overIdentitu(d) { /* kap. 3.3 */ }
    override fun zaloz(d) { if (!povolitZalozeni) throw ZalozeniZakazanoException(); /* PR 1 */; zalozeno = true }
    override fun predMigraci(d, z, na) { snimek = snimkovac!!.snimek(d, z) }      // mimo transakci, idempotentní (O5)
    override fun migruj(d, z, na) {                                                // v transakci
        try { migrace(d, z, na) } catch (t: Throwable) { throw MigraceException(z, na, t) }   // mapování podle příčiny
        udalost.zapsat(hodiny.ted(), MIGRACE, "z=$z;na=$na;snimek=${snimek.nazev}")
        nastaveni.ulozit("kontrola_po_migraci", "$na")                             // R5
        provedena = ProvedenaMigrace(z, na, snimek.nazev)
    }
}

Snimkovac.snimek(d, z): NazevSouboru.Snimek
    for (s in existujiciSnimky(z)) {                              // v<z>, v<z>-2, …  (bz S3)
        otevriJenProCteni(s).use { c ->
            if (c.userVersion() == z && c.dbInfo()?.instalace == instalaceZdroje(d) && c.otiskObsahu() == otiskZdroje(d)) return s
        }
    }                                                              // nevyhovuje nebo trvalá chyba CteciDb (kap. 2.1) → nový s dalším n
    check(PRAGMA synchronous na d == 2) else throw NeshodaPragmatException   // bz N-g: fsync VACUUM INTO jen při FULL/NORMAL
    if (u.volneMisto() < 2 * velikostDb + 10 MiB) throw ChybaMista            // → ChybaIo(13) (bz N-g)
    val tmp = SnimekTmp(z, n); u.smaz(tmp)                         // zbytek po pádu, není evidence
    d.execute("VACUUM INTO ?", u.cestaProSqlite(tmp))
    u.fsyncSouboru(tmp); u.presun(tmp, Snimek(z, n)); u.fsyncAdresare()       // op V3: existence = úplný a trvalý
    return Snimek(z, n)
```

- **Otisk obsahu** [D] = `max(id)` a `count(*)` tabulek `trzba`, `pokus_odeslani`, `udalost`, `cislo_dokladu`. Je levný a zachytí i snímek z doby před pozdějšími zápisy, například po selhané migraci a návratu ke starší verzi aplikace.
- **Pořadí:** identita (kap. 3.3) → snímek → migrace v transakci s `udalost(MIGRACE)` a značkou R5 → synchronní `quick_check` → značka R5 = 0.
  - Selhání snímku (místo, I/O, `synchronous`) → bez migrace, `ChybaIo` nebo `NevhodnaPlatforma`, DB zůstane ve staré verzi.
  - Selhání migrace → rollback, `user_version` i snímek zůstanou, `MigraceSelhala`.
- **Retence:** v 2b se snímky nemažou. Pravidlo se rozhodne s první skutečnou migrací po zmrazení v1 (shoda recenzentů). Mazat jde jen snímek, jehož migrovaná DB prošla `integrity_check` (`bz`).
- **Test bez skutečné v2:** `ZalozeniDb(verze = 2, migrace = testovací DDL)` na třech platformách (Android helper → `onUpgrade`).

---

## 8. Klon a restart řady (krok 7; při [Q4 A] v PR 2c)

> **Nahrazeno `24`** (PR 2c, implementováno 13. 12. 2026). Platí `24` kap. 4–7; K2 A mění kap. 8.3 (detekce zapisuje `KLON_INSTALACE(zjisteno)`). Text níže je historický.

### 8.1 Rozhodovací tabulka (PRODUKCE; v PG bez dialogu [D], jen zapsat chybějící značku)

Vstupy:

- značka z kroku 1a, `db_info.instalace`, `zalozeno`;
- `odlozene` (kap. 6.6);
- `pokladna` nakonfigurována?;
- evidence prázdná? (`ciselna_rada` i `trzba` bez řádků);
- aktivní certifikát a `existujeAlias`;
- `stavyRady` (kap. 2.2) vs. `posledniVRade`.

**Pořadí vyhodnocení** (`op` S1 2. kola): řádek 1 (krok 1). Pak **vždy řádek 3** (`NOVA_DB`): nezávisí na trezoru, odložené soubory jsou z disku a evidence z DB, a nedostupný trezor ho proto nesmí přebít. Teprve potom řádky 2 a 4–11. Při `NOVA_DB` a nedostupném trezoru platí oba závěry (`NOVA_DB` + `TrezorNedostupny`).

| # | Značka | Další podmínka | Závěr | Zápis (jen `udalost`, trezor) |
|---|---|---|---|---|
| 1 | `Nedostupny(−25308)` | – | krok 1: `NedostupnaDoOdemceni` | – |
| 2 | `Nedostupny(jiný)` | – | přeskočit zbytek detekce (ne řádek 3), `TrezorNedostupny`; trvá-li N dní → neblokující varování (`bz` N-h) | `TREZOR_NEDOSTUPNY` (1× za 24 h na kód a operaci podle `detail`, `op` N6) |
| 3 | libovolná (i `Nedostupny`) | `odlozene ≠ ∅` a evidence prázdná | **`NOVA_DB`** (`op` V4, `bz` V1, `ke` V2) | – (značka se nemění do vyřešení) |
| 4 | `Nalezeno` ≠ instalace | evidence prázdná (iOS přeinstalace, `ke` N-c, `bz` N-h) | **`NOVA_DB`** | – |
| 5 | `Nalezeno` ≠ instalace | evidence neprázdná | `JINA_INSTALACE` | – |
| 6 | `Nalezeno` = instalace | – | OK → restart (8.2) | – |
| 7 | `Chybi` | `zalozeno`, bez odložených | nová DB | zapsat značku; `false` → `ZnackaNezapsana` |
| 8 | `Chybi` | `pokladna` nenakonfigurována **a** evidence prázdná ([Q7 A]) | bez dialogu | zapsat značku, `TREZOR_ZNACKA_OBNOVENA(bezKonfigurace)` |
| 9 | `Chybi` | alias aktivního certifikátu `Nalezeno(true)` | úložiště neporušené **[R]** | zapsat značku, `TREZOR_ZNACKA_OBNOVENA(alias)` |
| 10 | `Chybi` | alias `Nalezeno(false)` nebo žádný aktivní certifikát | `ZNACKA_CHYBI` **[R]** | – |
| 11 | `Chybi` | `existujeAlias` → `Nedostupny` | přeskočit | `TREZOR_NEDOSTUPNY(alias)` |

### 8.2 Restart řady (jen `podporujeStavRady`, jen bez přeskočení v 8.1)

Pro každý `s` ze `stavyRady`, kde `s.z == pokladna.cislo_zarizeni`: DB `posledniVRade(s.rok, s.z)` chybí nebo `< s.posledni` → `RESTART_RADY`. Hlásit jen aktuální rok až s E8 v PR 5 (`ke` N-b). `Nedostupny` → přeskočit a audit. Detekce do trezoru nic nezapisuje (test `ulozStavRady` 0×).

### 8.3 Potlačení a volby

- `situace` = 16 hex `Sha256("v1|důvody|značka|instalace|rok|z|vTrezoru")`. Když poslední `udalost(ROZHODNUTI_ZARIZENI)` nebo audit volby „nové Z“ (PR 5, `op` N11) má stejnou `situace`, je rozhodnutí `null`.
- **Volby** podle [Q5] a [Q6]. Doporučení: „původní telefon“ jen u `JINA_INSTALACE` a `ZNACKA_CHYBI`, nikdy u `NOVA_DB` a `RESTART_RADY`, a nikdy bez nabídky „nové Z“ (`ke` S3). Volba platí za dvou podmínek, které jsou v KDoc i v `16` 6.6.1: (a) s touto DB se na jiném zařízení neprodává; (b) DB obsahuje všechna čísla, která původní zařízení přidělilo.
- `potvrdPuvodniTelefon(r)`: `check(r === rozhodnutiZarizeni.value)` a důvody se znovu ověří při zápisu (`op` N10, `bz` N-i); `zapis { udalost(ROZHODNUTI_ZARIZENI, "volba=PUVODNI;situace=…") }`, pak `ulozZnackuInstalace`. Zápis značky smí selhat, situace se znovu nehlásí. Data se nemění.
- Detekce sama `KLON_INSTALACE`/`RESTART_RADY` nezapisuje. Zapíše je volba „nové Z“ v PR 5.

---

## 9. Obnova po pádu (krok 8) [R]

Jedna `zapisovaTransakce` (T8):

```text
bezici = vsechnyBezici()
for (b in bezici) udalost.zapsat(ted, PRERUSENY_POKUS, "pokus=${b.id};trzba=${b.trzbaId}")
check(prerusitBezici(ted) == bezici.size)
if (bezici.isNotEmpty()) upozorneni += PrerusenePokusy(bezici.size)
```

`NedokoncenaQr` se odvozuje v `obnovOdvozenaUpozorneni()` (kap. 3.1) z `otevrenaRezervace`, nikoli jen jednou při otevření (`ke` V4). Při `zavri()` čeká T8 na doběhnutí fronty (kap. 5.3, `ke` S5), takže nepřeruší pokus, jehož HTTP ještě běží.

Nové labely, bez konfliktních klauzulí, částečné indexy s literálem (S4):

```sql
-- Pokus.sq – docs/16 kap. 3.5 krok 8, T8
vsechnyBezici:
SELECT id, trzba_id FROM pokus_odeslani WHERE stav = 'PROBIHA' ORDER BY id;

prerusitBezici:
UPDATE pokus_odeslani SET stav = 'PRERUSENO', ukonceno = :ukonceno WHERE stav = 'PROBIHA';

-- CiselnaRada.sq – nedokončená QR (LEFT JOIN: hlásí se i číslo bez rezervace)
otevrenaRezervace:
SELECT c.porad_cis, c.pridelen, r.castka_qr, r.celkem
FROM cislo_dokladu c LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.stav = 'REZERVOVANO';

-- Udalost.sq – eskalace Q1, potlačení situace, TREZOR_NEDOSTUPNY
posledniTypu:
SELECT id, cas, detail FROM udalost WHERE typ = :typ ORDER BY id DESC LIMIT 1;

posledniTypuSDetailem:
SELECT id, cas FROM udalost WHERE typ = :typ AND detail = :detail ORDER BY id DESC LIMIT 1;

-- Konfigurace.sq – značka kontroly po migraci (R5); zápis stávajícím upsertem ulozitNastaveni
nastaveni:
SELECT hodnota FROM nastaveni WHERE klic = :klic;

-- 2c: CiselnaRada.posledniVRade, Certifikat.aktivni, Konfigurace.pokladna, evidencePrazdna
posledniVRade:
SELECT posledni FROM ciselna_rada WHERE rok = :rok AND zarizeni = :zarizeni;

aktivni:
SELECT id, alias FROM certifikat WHERE aktivni = 1;

pokladna:
SELECT eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms, zmeneno FROM pokladna WHERE id = 1;

evidencePrazdna:
SELECT NOT EXISTS (SELECT 1 FROM ciselna_rada) AND NOT EXISTS (SELECT 1 FROM trzba);
```

`prerusitBezici` projde triggery: `pokus_konecny` se týká jen `old.stav ≠ PROBIHA` a CHECK `PRERUSENO` vyžaduje `duvod IS NULL`. DDL se mění jen o typ `POSKOZENI_NEPOTVRZENO` v `udalost.typ` při [Q1 A] (v1 není zmrazená, R12; přegenerovat `1.db`).

---

## 10. D2 = B1: kontrola pragmat v zápisové transakci [R]

```kotlin
internal class ZapisDb(
    private val d: SqlDriver, private val db: PokladnaDb,
    private val obnovPragmy: (SqlDriver) -> Unit, private val brana: BranaDb,
    private val neshody: (SqlDriver) -> List<NeshodaPragmy> = PragmyDb::porovnejNaSpojeni,   // bez vlastní transakce; test hák
) {
    val dispatcher = Dispatchers.IO.limitedParallelism(1)        // 16 kap. 3.1; na něm se i zavírá driver (kap. 5.3)
    private var obnoveno = false                                  // obnovPragmy nejvýš 1× (op N6 2. kola)
    suspend fun <T> zapis(blok: PokladnaDb.() -> T): T = withContext(dispatcher) { zapisovaTransakce(blok) }

    fun <T> zapisovaTransakce(blok: PokladnaDb.() -> T): T {
        brana.overOk()
        check(d.currentTransaction() == null) { "Vnořená zápisová transakce" }
        var posledni = emptyList<NeshodaPragmy>()
        repeat(2) { pokus ->
            val r = brana.hlidej { db.transactionWithResult {
                val n = neshody(d)                                  // na spojení, které zapisuje
                if (n.isEmpty()) Hotovo(db.blok()) else Neshoda(n)  // při neshodě se nic nezapsalo
            } }
            when (r) { is Hotovo -> return r.hodnota
                       is Neshoda -> { posledni = r.neshody
                                       if (pokus == 0 && !obnoveno) { obnoveno = true; obnovPragmy(d) } else throw NeshodaPragmatZapisException(posledni) } }
                                       // mimo transakci; nejvýš 1× za život instance (op N6 2. kola)
        }
        throw NeshodaPragmatZapisException(posledni)               // → NevhodnaPlatforma při otevření; za běhu blokující chyba
    }
}
```

- **Android** (`op` V2): v `onConfigure` `db.execPerConnectionSQL("PRAGMA synchronous=FULL", null)` a `("PRAGMA recursive_triggers=ON", null)` (androidx.sqlite ≥ 2.3, katalog 2.7.1, API ≥ 30; minSdk 31). `foreign_keys` dál `setForeignKeyConstraintsEnabled`. `obnovPragmy` = `execPerConnectionSQL` všech tří včetně `foreign_keys=ON`. Platí pro existující i budoucí spojení. Opravené tvrzení z v2 (`op` N6 2. kola):

- `setForeignKeyConstraintsEnabled(true)` neselže, ale při driftu nepomůže: konfigurace už `true` obsahuje, a framework proto spojení nepřenastaví.
- `execSQL` může skončit na jiném spojení.
- `execPerConnectionSQL` každým voláním **přidá** příkaz do seznamu, který framework spouští na každém novém spojení. `obnovPragmy` se proto volá nejvýš jednou za život instance. Další neshoda vede rovnou na `NeshodaPragmatZapisException`.

Ověřuje se device testem se skutečným driftem (kap. 11).
- **iOS:** `PRAGMA …` mimo transakci (zapisovací spojení SQLiteru). **JVM:** spojení vzniká z `Properties`, `obnovPragmy` provede pragmy.
- **V 2b přes `ZapisDb`:** krok 8, audit `POSKOZENI_NEPOTVRZENO`, značka R5. V 2c `potvrdPuvodniTelefon` a audit detekce. Založení a migrace běží v callbacku nebo ve `SpravaVerze`, pragmy se zpětně čtou hned po nich (krok 3). DDL a `udalost` na `foreign_keys` nezávisí. Přijato.
- **PR 5+:** zapisovat jen přes `core.zapis`. Mimo `ZapisDb` žádné `transaction {}` (review, případně pravidlo detektu).

---

## 11. Testy

Společné testy (`commonTest`) běží na JVM, iOS simulátoru i Android zařízení. Fake:

- `FakeTrezor` (programovatelný, počítá zápisy, vrací `false`);
- `FakeHodiny`;
- `PoruchoveUpravy`: porucha na **k-té** souborové operaci, k = 1..n, pro každou cestu (`bz` pož. 1);
- `PoruchovaTovarna`;
- `expect fun platformniSqliteVyjimka(kod)`.

**Invariant ve všech testech chybových cest** (`bz` pož. 1): multimnožina SHA-256 souborů adresáře před ⊆ po (kromě příznaku a `.tmp`). U poškození zjištěného po otevření se porovnává se stavem po zavření driveru (checkpoint, kap. 5.3).

| Třída | Co ověřuje |
|---|---|
| `OtevreniPokladnyTest` | PG založí; PROD `NEZAKLADAT` → `Chybi`, **žádný soubor nevznikl**; `user_version = 0` + `NEZAKLADAT` → `Chybi(…, true)` (`op` S3); `ZALOZIT` → `Ok`; registr vrací tutéž instanci, při jiném režimu `NesouladRezimu`; po `zavri()` nová instance, stará hází; `NesouladProstredi`/`NesouladRezimu` **před migrací bez snímku a bez zápisu** (PG soubor pod jménem PROD s nižší verzí, `op` V5); `db_info` smazané → `Poskozena` |
| `DostupnostTest` | trezor −25308 → `NedostupnaDoOdemceni`, výpis i bajty beze změny; `ChybaSouboruException(pristup)` → iOS podle [Q9], jinde `ChybaIo(3)`; symlink místo `.db` nebo adresáře → `ChybaIo`; iOS `velikost` s nepřístupným nadřazeným adresářem (chmod na simulátoru, `op` S10) → výjimka, ne `Chybi` |
| `MapovaniVyjimekTest` (čistý) | každý řádek kap. 4.1 pro `jeIos` true/false; rozšířené kódy (267, 523, 779, 8458); holá `SQLiteException("Failed to change locale")` obalující CORRUPT → `Poskozena` (`op` S1); `MigraceException(FULL)` → `ChybaIo(13)`; `NeshodaPragmatZapisException` → `NevhodnaPlatforma`; neznámá → `NeocekavanaChyba`; `CancellationException` propaguje |
| `PlatformniKodyTest` | skutečná poškozená stránka → 11; nesmysl přes továrnu bez předkontroly → 26/11; neexistující adresář → 14 |
| `PoskozeniTest` | každý `DuvodPoskozeni` → T* bajtově shodné (důvody z předkontroly), příznak pryč, další otevření → `Chybi([T])`; porucha na každé operaci odložení → další otevření dokončí se stejným T; kolize → `T-2`; vadný nebo dlouhý (> 256 B) příznak → nový T; pád při zápisu příznaku (`.tmp` zůstal) → zdravá DB se neodloží; `ODKLADANI` se nepřepíše na `ZJISTENO` |
| `PriznakKontrolaTest` ([Q1 A]) | `ZJISTENO` + zdravá DB → kontrola jen pro čtení, `user_version` i bajty `.db` beze změny před rozhodnutím, pak `Ok` + `PoskozeniNepotvrzeno`; 2× do 30 dní → `opakovane`; poškozená → odložení; nižší `user_version` → odložení bez kontroly; chybějící `.db` → `Chybi`; **trvalá chyba `CteciDb` (`jeTrvalaChybaCteni`: `READONLY_CANTINIT`/`DIRECTORY`/`DBMOVED`, iOS `CANTOPEN` se známým `errno` mimo přechodné) → odložení**, ne trvalé `ChybaIo`; ostatní chyby čtení (prosté `READONLY`, `CANTOPEN` bez `errno`, `IOERR`) → `ChybaIo`, příznak zůstane (`op` S2 2. kola, N5); WAL bez `-shm` se nezakládá do testu (SQLite `-shm` založí) |
| `PoskozeniZaBehuTest` | `hlasPoskozeni` → příznak, `zdravi = POSKOZENA`, **registr prázdný a driver zavřený** (`bz` S1); okamžité `otevri` → odložení/kontrola, ne `Ok` (`op` V1); 2× hlášení idempotentní; Android `onCorruption` (device) nic nemaže ani nezavírá; po `Poskozena` žádný otevřený popisovač DB (`/proc/self/fd`) před přesunem (`bz` pož. 9) |
| `ZavreniTest` (3 platformy, `bz` S2, `op` S10) | `zavri()` během zápisu → zápis doběhne, pak zavření; během `quick_check` na pozadí → počká; souběžné `zavri()` + `otevri` → bez use-after-close; zrušení volajícího `otevri` po registraci → instance v registru |
| `KontrolaIntegrityTest` | po migraci synchronně, jinak na pozadí (`StandardTestDispatcher`); ≠ `ok` → poškození za běhu; I/O → `zdravi = OK`; značka R5 zůstane, když kontrola po migraci neproběhla → další start synchronně |
| `MigraceTest` | snímek + `udalost(MIGRACE)` + upozornění; selhání → `MigraceSelhala`, `user_version = 1`, snímek zůstal; zbytek `.tmp`; existující **cizí** snímek (jiná instalace, jiný otisk) → nový `-2` (`bz` S3); snímek, který `CteciDb` neotevře (trvalá chyba čtení), → nový `-2`; `synchronous ≠ 2` → bez snímku a bez migrace; málo místa (fake `volneMisto`) → `ChybaIo(13)`; Android dvojí callback (O5) |
| `UpozorneniTest` | jednorázová upozornění drží do `potvrd`, i když první `Ok` dostala BG úloha (`bz` S5, `ke` V4); `NedokoncenaQr` a `OdlozeneDb` při každém `otevri` (i z registru), potvrdit nejdou |
| `ZapisovaTransakceTest` | neshoda napoprvé → `obnovPragmy` 1×, `blok` 1×; trvalá → výjimka, `blok` 0×, nic nezapsáno; vnořené → `IllegalStateException`; **device: skutečný drift** (`PRAGMA synchronous=NORMAL` přes `execPerConnectionSQL`) → obnova na primárním spojení (`op` V2, `bz` pož. 9) |
| `ObnovaPoPaduTest` | 2× `PROBIHA` → `PRERUSENO` + 2× audit, další pokus `prvni_zaslani = 0`; vše před `Ok` |
| `VypisyTest` (`bz` pož. 5) | `toString`/stack trace výsledků, upozornění, výjimek, `Trezor.Nalezeno` bez cesty, instalace, značky a situace |
| `AndroidLocaleTest` (device, [Q3 A]) | jiný `Locale.setDefault` → znovuotevření → `android_metadata` přepsaná, zlatý seznam beze změny, `quick_check = ok` |
| `MereniKontrolyTest` (opt-in) | roční (50 000 tržeb) a pětiletý vzorek → doba `quick_check`/`integrity_check`, velikost; výsledek do `09` |
| 2c: `KlonRestartTest` | všechny řádky 8.1/8.2; **odložené soubory + prázdná evidence + trezor `Nedostupny` → `NOVA_DB`** (pořadí, `op` S1 2. kola); PG bez dialogu; potlačení `situace`; `potvrdPuvodniTelefon` jen u povolených důvodů a jen s `r === value`; **SHA-256 tabulek evidence a `pokladna` před = po**; `ulozStavRady` 0×; kontraktní testy fake trezoru pro PR 7 |

iOS ochranu dat simulátor neumí. Pokrývají ji fake a S-test na zařízení s PR 7.

---

## 12. Commity a rozsah

| # | Commit | Obsah |
|---|---|---|
| 1 | `build(core): kotlinx-coroutines` | `commonMain` coroutines-core, `commonTest` coroutines-test |
| 2 | `fix(core): typované chyby souborů` | `ChybaSouboruException`, oprava iOS `velikost`/`existuje` (nález 1), lstat/symlink |
| 3 | `feat(core): API otevření a platformní rozhraní` | `PokladnaCore` (kostra), parametry, výsledky, upozornění, `ZdraviDb`, `Hodiny`, `Trezor`, `ZarizeniTrezor` (smlouva [Q5]), `UlozisteDb`, fake |
| 4 | `feat(core): mapování výjimek` | `sqliteKod` ×3, tabulka kap. 4, testy |
| 5 | `feat(core): soubory DB – příznak, odložení` | `NazevSouboru`, `UpravySouboruDb` ×3 (fsync, místo, ochrana iOS), `CteciDb` ×3, odložení, kontrola po příznaku, grep v kontrole SQL |
| 6 | `feat(core): OtevreniDb, registr a zavírání` | kroky 1, 2, 6, identita před migrací, `povolitZalozeni`, registr, `zavri`, upozornění |
| 7 | `feat(core): migrace se snímkem a quick_check` | `ZalozeniDb`, `Snimkovac`, `KontrolaIntegrity`, R5, `BranaDb`, Android `onCorruption`, `execPerConnectionSQL` |
| 8 | `feat(core): zápisová transakce (D2 = B1)` | `ZapisDb`, `obnovPragmy` ×3 |
| 9 | `feat(core): obnova po pádu` | labely kap. 9 |
| 10 | `test(core): zařízení a měření` | `AndroidLocaleTest`, device testy, `MereniKontrolyTest` |
| (2c) | `feat(core): klon a restart řady` | kap. 8, labely 2c, kontraktní testy trezoru |

**Odhad (v2):** 2b ≈ 1 300–1 700 řádků kódu + 2 000–2 500 řádků testů; 2c ≈ 350–450 + 600–800. Celkem kolem 3 000 řádků (`op` N12), proto [Q4].

**Agenti:** plný postup, `bezpecak` povinný. `kontrolor-eet` k [Q2], [Q5], [Q6], [Q8]. Na zařízení `:core:connectedAndroidDeviceTest` aspoň na API 31 a iOS simulátor.

---

## 13. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Velký rozsah, platformní chování | commity po vrstvách, 3 platformy, [Q4 A] |
| R2 | Neověřené API: kód chyby v SQLiter, `errorCode` v xerial, `execPerConnectionSQL` na primárním spojení, `CteciDb` nad WAL na iOS | `PlatformniKodyTest`, `ZapisovaTransakceTest` (device), `PriznakKontrolaTest` na 3 platformách; záložní kód ze zprávy |
| R3 | `quick_check` nenajde nesoulad indexů | runtime CORRUPT → příznak → `integrity_check` ([Q1 A]) |
| R4 | Kontrola na pozadí × prodej | `POSKOZENA` + zavření; tržby v odložené DB hlídá `OdlozeneDb` (kap. 6.6) |
| R5 | Synchronní kontrola po migraci přesáhne limit BG tasku iOS | značka `kontrola_po_migraci` v téže transakci jako migrace, nulová až po úspěšné kontrole |
| R6 | Falešný dialog klonu po selhání zápisu značky | volby, potlačení `situace`; jen při selhání Keychain/KeyStore |
| R7 | Vnější zásah do adresáře | předpoklad jednoho procesu, lstat/symlink → `ChybaIo`; kolize → `ChybaIo` + příznak |
| R8 | Smlouva fake ≠ skutečný trezor (PR 7) | smlouva kap. 2.2, kontraktní testy z 2c spustí PR 7 |
| R9 | Vývojové DB se starým tvarem v1 | pravidlo `16` kap. 8 (smazat); po zmrazení odpadá |
| R10 | Globální stav registru v testech | `vycistiProTesty()` |
| R11 | Disk: snímky a odložené soubory se nemažou | kontrola místa před snímkem, retence s první migrací, velikosti z měření |
| R12 | `zavri()` čeká na dlouhý `quick_check` | zámek jen pro záznam (jedno prostředí), doba podle měření |
| R13 | Checkpoint WAL při zavření poškozené DB | přijato (`op` S5), drivery to vypnout neumí |
| R14 | Jednorázová upozornění (`Migrace`, `PrerusenePokusy`, `PoskozeniNepotvrzeno(false)`) se ztratí, když proces skončí před potvrzením v UI, **nebo když po commitu jejich události selže pozdější krok otevření** (např. výpis adresáře → `ChybaIo`; tester 4) | přijato (`op` N8 2. kola): události jsou trvale v `udalost` (audit) a historie je ukáže; trvalá upozornění (`NedokoncenaQr`, `OdlozeneDb`, `PoskozeniNepotvrzeno(true)`) se odvozují znovu |
| R15 | Android helper po chybě callbacku zkusí otevření za 500 ms znovu (O5): jednorázová chyba v háčku snímku skončí při 2. pokusu migrací; po selhaném fsync adresáře 2. pokus použije přejmenovaný snímek bez nového fsync (tester 2) | přijato: data snímku jsou po fsync `.tmp` trvalá, nejistá je jen trvalost přejmenování; KDoc `AndroidDriverFactory`, `ZalozeniDb.predMigraci` |

---

## 14. Otázky pro autora

**Rozhodnuto autorem 13. 12. 2026 (dialog): Q1 A, Q2 A, Q3 A, Q4 A, Q5 A, Q6 A, Q7 A, Q8 A, Q9 A, Q10 A.** Níže původní znění otázek.

**Q1 – Příznak poškození zapsaný za běhu: ověřit, nebo rovnou odložit?** `16` kap. 3.5 si odporuje: krok 2 bere příznak jako jisté poškození, krok 4 po něm chce kontrolu. Falešné odložení zastaví produkci včetně doslání tržeb.

- **A (doporučeno, všichni tři):** `integrity_check` přes spojení jen pro čtení bez správy schématu.
  - Projde → smazat příznak, pokračovat, upozornění a `udalost(POSKOZENI_NEPOTVRZENO)` (nový typ).
  - Druhé nepotvrzené poškození do 30 dní → trvalé upozornění s nabídkou odložení.
  - Nižší `user_version` nebo selhání → odložit.
- B: příznak = vždy odložit bez kontroly.
- C: jako A, ale jen `quick_check` (rychlejší, nesoulad indexů nenajde).

**Q2 – Kontrola režimu DB (`PLNY`/`JEN_OVERENI`) při otevření?** Soubor playgroundu je v debug buildu `PLNY` (a ve zkušebním procesu release také `PLNY`; vývojářský režim `JEN_OVERENI` byl zrušen, `45`). Záměna by v release dovolila prodej na playgroundu (R22).

- **A (doporučeno, všichni tři):** plná shoda v obou směrech, ověřená před migrací i u instance z registru; jinak `NesouladRezimu` bez zápisu.
- B: odmítnout jen nebezpečný směr (v DB `PLNY`, čekáno `JEN_OVERENI`).
- C: bez kontroly, režim převzít z DB.
- D: samostatný soubor pro `JEN_OVERENI` (mění `16` kap. 7 a `13` bod 3).

**Q3 – Android zapisuje `android_metadata` po změně jazyka telefonu dřív, než DB zkontrolujeme. Co s tím?** U skrytě poškozené DB jde o zápis do poškozeného souboru. Je to vzácné a odložení data zachová.

- **A (doporučeno, všichni tři):** riziko výslovně přijmout, ověřit testem na zařízení a zapsat do `16` kap. 11.
- B: po změně locale nejdřív kontrola jen pro čtení (`CteciDb` s `NO_LOCALIZED_COLLATORS`), teprve pak běžné otevření.
- C: vlastní driver nad `SQLiteOpenHelper.setOpenParams(NO_LOCALIZED_COLLATORS)` místo ověřeného androidx helperu.

**Q4 – Rozdělit PR 2b?** Po review má návrh kolem 3 000 řádků. Sémantika klonu a restartu (kap. 8) závisí na Q5–Q7 a částečně na E8 z PR 5.

- **A (doporučeno, oponent):**
  - 2b = kroky 1–6 a 8, D2 = B1, upozornění a zavírání;
  - 2c = krok 7 (detekce, `potvrdPuvodniTelefon` jen u `JINA_INSTALACE`/`ZNACKA_CHYBI` s podmínkami z kap. 8.3), samostatně a ještě ve výjimce R21;
  - nabídka Z a volba „nové Z“ v PR 5.
- B: jedno PR 2b podle tohoto návrhu (kroky 1–8).
- C: krok 7 až v PR 5 (po S1–S5).

**Q5 – Jak pokračovat v číslování, když nová DB nenavazuje na čísla předchozí?** Týká se restartu řady, nové produkční DB vedle odložené a nové DB s cizí značkou (iOS přeinstalace). Pokračování od 1 ve stejném `(rok, Z)` opakuje čísla dokladů a VS v QR a logickou řadu nejde prokázat. FS takovou tržbu přijme, protože duplicity páruje podle šestice `eic|jednotka|pokladna|porad_cis|dat_trzby|částka` a tržba s jinými Daty se v ní liší.

- **A (doporučeno, kontrolor):** jen „nové Z“. Volba „původní telefon“ ani posun řady se nenabízí.
  - Vyloučená Z: z odložených DB (čtení jen pro čtení) a ze všech stavů řady v trezoru.
  - Smlouva trezoru: seznam `(rok, Z, posledni)` za aktuální a předchozí rok.
  - Proč ne posun řady (bezpecak ho připouštěl, kontrolor zamítá): čísla mezi DB a trezorem byla použita, takže nejsou „propadlá“. Trezor navíc smí být pozadu (zápis po commitu může selhat) a Android stav řady nemá. Bezpečný posun tedy nejde zaručit, nové Z ano. Cenou je spotřeba Z (9 na rok), přeinstalace jsou ale vzácné.
- B: „nové Z“ nebo posun řady na číslo z trezoru.
- C: jen upozornění, uživatel zvolí sám.

**Q6 – Má klon dostat i nové `id_pokl`?** `16` kap. 6.5 chce pro každé zařízení vlastní `id_pokl`, kap. 6.6.1 ale při klonu mění jen Z. Dvě zařízení prodávající současně ve stejné evidenční jednotce se mají lišit i v `id_pokl` (`03` kap. 1.3). Náhradní zařízení smí převzít původní `id_pokl`.

- **A (doporučeno, kontrolor):** dialog se zeptá „Prodává se na původním telefonu dál?“. Ano → nové Z i nové `id_pokl`. Ne → nové Z, `id_pokl` beze změny. Souvisí s O2. Implementace v PR 5.
- B: měnit jen Z, `id_pokl` vždy beze změny.

**Q7 – Chybějící značka instalace u DB bez konfigurace pokladny a bez evidence.** `16` 6.6.1 hlásí chybějící značku bez certifikátu jako klon. Po selhání zápisu značky u nové DB by to byl falešný dialog. Bez zvoleného Z a bez čísel ke kolizi dojít nemůže.

- **A (doporučeno, všichni tři):** `Chybi` + `pokladna` nenakonfigurována **a** prázdné `ciselna_rada` i `trzba` → značku zapsat bez dialogu. Nerozšiřovat na „Z nastavené, ale bez prodeje“.
- B: dialog podle `16`.

**Q8 – Co s neodeslanými tržbami v odložené (poškozené) DB?** Tržby `CEKA` v odloženém souboru nikdo nedošle (§ 20, § 24) a nová prázdná DB by zrušila notifikaci 24 h.

- **A (doporučeno, kontrolor + bezpecak):**
  - v 2b trvalé kritické `OdlozeneDb` a notifikace 24 h se nezruší, dokud odložené soubory existují;
  - doslání z odloženého souboru (jen pro čtení, Data beze změny, `prvni_zaslani = false`) ve fázi 4 jako podmínka ostrého provozu;
  - po doslání, nebo po výslovném potvrzení uživatele s auditem, se soubor označí „vyřešeno“ a varování skončí (soubor se nemaže);
  - nová O14 v `16` kap. 13.
- B: jen trvalé varování, ukončit ho jde výslovným potvrzením s auditem; obnova ručně (export, DIS+).
- C: doslání už v 2b.

**Q9 – iOS: má každá I/O chyba znamenat „nedostupné do odemčení“?** Podle `16` ano, trvale vadný disk pak ale vypadá jako zamčený telefon a uživatel nedostane chybu.

- **A (doporučeno, oponent + bezpecak):** `shared` předá `chranenaDataDostupna(): Boolean?` (jen upřesnění, ne sonda dostupnosti). `true` + I/O → `ChybaIo`, jinak `NedostupnaDoOdemceni`.
- B: ponechat podle `16`.

**Q10 – Neočekávaná chyba programu při otevírání.** Například CONSTRAINT z triggeru v kroku 8 nebo neznámá výjimka. Propagovaná výjimka znamená pád při každém startu a BG task zastaví doslání bez vysvětlení.

- **A (doporučeno, oponent):** výsledek `NeocekavanaChyba(typ)` (jen název třídy), soubory beze změny, UI nabídne export logu.
- B: výjimku propagovat.

---

## 15. Požadavky na další PR

**Stav splnění řádků „PR 5“ (PR 5a #48, PR 5b) vede `25` kap. 15.2;** tabulka níže je zdroj požadavků, ne jejich stav.

| PR | Požadavek | Zdroj |
|---|---|---|
| 2c / PR 5 | `ProdejService` v PRODUKCI odmítne prodej uvnitř `zapis {}`, dokud `rozhodnutiZarizeni != null`; **fronta (doslání `CEKA`) běží dál** | `bz` S7, `ke` S4 |
| PR 5 | „nové Z“ podle [Q5], `id_pokl` podle [Q6]; „původní telefon“ nikdy bez „nové Z“, výchozí „nové Z“, pokud DB obsahuje produkční čísla; volba zapíše audit s `situace` pro potlačení | `ke` S3, `op` N11 |
| PR 5 | `RESTART_RADY` jen pro aktuální rok (E8) | `ke` N-b |
| PR 5 | `NedokoncenaQr`: UI ukáže čas `pridelen` (`dat_trzby` při dokončení = teď, T2a); upozornění přepočítat po každé změně rezervace | `ke` N-e |
| PR 5 | dialog klonu upozorní na možné neodeslané tržby v předchozí instalaci (DIS+, obnova zálohy) | `ke` |
| PR 6 | `zavri()` počká na doběhnutí fronty (pokus s běžícím HTTP zapíše výsledek); fronta stojí při `zdravi ≠ OK` | `ke` S5 |
| PR 6/7 | notifikace 24 h se nezruší, dokud existují **nevyřešené** odložené DB (`16` kap. 5.9) | `ke` V1 |
| fáze 4, PR 6/7 | stav „vyřešeno“ pro odložený soubor: po doslání jeho `CEKA`, nebo výslovným potvrzením s auditem (kap. 6.6); pak bez kritického varování a bez blokace notifikace | `op` S3 2. kola |
| PR 5 | `BranaDb` počítá rozběhnuté operace **včetně čtení** (Flow dotazů) a `zavri()` na ně počká, nejen na zápisy | `op` N3 2. kola |
| PR 5 | počítadlo operací v `BranaDb` kryje i dobu `hlasPoskozeni` (zápis příznaku `ZJISTENO` bez zámku × odložení pod zámkem) | `bz` 6 (review kódu 2b) |
| PR 5/7 | u trvalého `PoskozeniNepotvrzeno(true)` nabídnout v UI odložení DB (výslovné rozhodnutí obsluhy, audit) | `ke` [Q1 A] (review kódu 2b) |
| PR 7 | při `ChybaIo(cekaPriznak = true)` (čeká příznak `ZJISTENO`, kontrola neproběhla nebo se nepotvrdila – např. trvalé `READONLY_ROLLBACK` u horkého žurnálu, `READONLY_RECOVERY`, `CANTLOCK`) nabídnout **výslovné odložení obsluhou s auditem**; žádné automatické odložení | `op` nový 1 (ověření oprav 2b) |
| PR 7 / `shared` | trvalý kritický stav „evidence neběží“ při každém výsledku ≠ `Ok` v PRODUKCI, notifikace nezávislá na otevřené DB | `ke` S6 |
| PR 7 | `dataExtractionRules` (`cloud-backup` i `device-transfer`, vše vyloučit); **brána: žádná produkční DB na zařízení před PR 7** | `bz` S6 |
| PR 7 | iOS: ochrana `CompleteUntilFirstUserAuthentication` a `isExcludedFromBackup` pro celý adresář a všechny názvy z `NazevSouboru`; S-test třídy ochrany | `bz` S6, `op` N8 |
| PR 7 | kontrola hlavního procesu (`Application.getProcessName()`) | `bz` N-k |
| PR 7 | skutečný trezor podle smlouvy kap. 2.2; kontraktní testy z 2c | `ke` V3 |
| fáze 4 | doslání z odložené DB ([Q8 A]); obnova zálohy otevírá snímky jen přes `CteciDb` | `ke` N2 |
| 1. migrace po zmrazení v1 | retence snímků; mazat jen snímek, jehož migrovaná DB prošla `integrity_check` | `bz`, v1 Q6 |
| všechna | bezpečnostní požadavky `bz` 1–11 (invariant „nic se nesmaže“, statický zákaz mazání, příznak, mapování, výpisy, zavírání, snímek, detekce, Android device testy, měření pětiletého vzorku, PR 7) – v 2b promítnuto v kap. 6, 7, 11 | `bz` |

---

## 16. Vypořádání review (v1 → v2)

| Nález | Vypořádání |
|---|---|
| `op` V1, `bz` S1, S2, `ke` S1, S5 – registr, `zavri()` | zapracováno: kap. 3.1, 5.1, 5.3; testy `ZavreniTest`, `PoskozeniZaBehuTest` |
| `op` V2 – pragmy na Androidu | zapracováno: kap. 10 (`execPerConnectionSQL`), device test |
| `op` V3, S9, `bz` N-g – fsync, místo, `synchronous` | zapracováno: kap. 6.2, 7 |
| `op` V4, `bz` V1, `ke` V2, N-c – nová DB po odložení / cizí značka | kap. 8.1 řádky 3–4 (`NOVA_DB`); rozhodnutí [Q5] |
| `op` V5 – identita po migraci | zapracováno: kap. 3.3 |
| `op` S1 – řetězec příčin | zapracováno: kap. 4.1 |
| `op` S2, `bz` S5, `ke` V4 – upozornění jen prvnímu | zapracováno: `StateFlow` + `potvrd`, odvozená při každém otevření (kap. 2.1, 3.1, 9) |
| `op` S3 – `NEZAKLADAT` se nevynucuje | zapracováno: `povolitZalozeni` (kap. 3.2, 7) |
| `op` S4, `bz` N-a – příznak | zapracováno a sjednoceno: `.tmp` s `CREATE_NEW` + přejmenování, přepis jen `ZJISTENO → ODKLADANI` (kap. 6.3) |
| `op` S5 – checkpoint, `onCorruption` + znovuotevření | zapracováno: kap. 5.3 (přiznáno), 3.1, 6.4 |
| `op` S6, `bz` S4 – kontrola po příznaku | zapracováno v rámci [Q1 A]: jen pro čtení, nižší verze → odložit (kap. 6.3) |
| `op` S7, `ke` N-d – chyba programu, neshoda v zápisu | `NeshodaPragmatZapisException` → `NevhodnaPlatforma` zapracováno; zbytek [Q10] |
| `op` S8, `bz` N-j – iOS I/O | [Q9] |
| `op` S10 – testy | zapracováno: kap. 11 (drift, registr, zrušení, `zavri` během práce, iOS chmod); zámek pro každý záznam (kap. 5.1) |
| `op` N1, `bz` N-e – iOS kódy neexistence | zapracováno: kap. 1 nález 1 |
| `op` N2, `bz` N-b – výpis odložených | zapracováno: kotvený regex, typovaně (kap. 6.1) |
| `op` N3 – režim u instance z registru | zapracováno: kap. 3.1 |
| `op` N4 – experimentální atomiky | zapracováno: `MutableStateFlow.compareAndSet` (kap. 5.3) |
| `op` N5 – značka R5 před `ZapisDb` | zapracováno: kap. 3.1 |
| `op` N6 – `TREZOR_NEDOSTUPNY` 1× za 24 h | zapracováno: label `posledniTypuSDetailem` (kap. 8.1, 9) |
| `op` N7 – 0 B `.db` | zapracováno: `Chybi.prazdnySouborExistoval` |
| `op` N8 – zálohy snímků | požadavek PR 7 (kap. 15) |
| `op` N9 – reentrance zámku | zapracováno: `Zaznam.zamkni` s prvkem kontextu, zákaz (kap. 5.1; v2.1 místo `withLock(owner)`) |
| `op` N10, `bz` N-i – `r === value` | zapracováno: kap. 8.3 |
| `op` N11 – potlačení po „nové Z“ | požadavek PR 5 (kap. 15) |
| `op` N12, Q11 – rozsah | [Q4] |
| `op` Q8, `bz` N1, `ke` N3 (číslování) | sloučeno do [Q5]; `ke` N3 (`id_pokl`) = [Q6] |
| `bz` S3, N2 – starý snímek | zapracováno varianta A: ověření `user_version`, `instalace`, otisk obsahu, jinak `-n` (kap. 7) |
| `bz` S6 – ochrana souborů, `dataExtractionRules` | příznak a `.tmp` s výslovnou třídou ochrany (kap. 6.2); zbytek PR 7 a brána (kap. 15) |
| `bz` S7, `ke` S4 – blokace prodeje v core | požadavek PR 5 (kap. 15) |
| `bz` N-c – symlinky | zapracováno: lstat, `NOFOLLOW_LINKS` (kap. 6.2) |
| `bz` N-d – únik v textech | zapracováno: kap. 2.1, test `VypisyTest` |
| `bz` N-f | = `op` V1 |
| `bz` N-h – podmínky detekce | zapracováno: kap. 8.1 (ř. 2 trvalé `Nedostupny`, ř. 4, ř. 8 s prázdnou evidencí), `ulozStavRady` 0× |
| `bz` N-k, N-l – jeden proces, adresář | N-l zapracováno (kap. 2.1); N-k požadavek PR 7 |
| `bz` N-m – `android_metadata` i do odmítnutého souboru | zapracováno: kap. 6.5 |
| `bz` pož. 1–11 | promítnuto do kap. 6, 7, 11, 15 |
| `bz` N3 (upozornění z BG) | zapracováno (= `op` S2) |
| `ke` V1, N2 – neodeslané tržby v odložené DB | `OdlozeneDb` trvalé (kap. 6.6); doslání [Q8] |
| `ke` V3, N4 – smlouva trezoru | součást [Q5 A], kap. 2.2 |
| `ke` V5 – `id_pokl` | [Q6] |
| `ke` S2, N1 – iOS bundle ID `.debug` | mimo rozsah 2b: samostatná otázka a issue (kap. 17) |
| `ke` S3 – podmínky „původní telefon“ | zapracováno: kap. 8.3, požadavek PR 5 |
| `ke` S6 – „evidence neběží“ | požadavek PR 7 (kap. 15) |
| `ke` S7 – posun řady | zapracováno v doporučení [Q5 A] (posun řady se nenabízí) |
| `ke` N-a – zdůvodnění duplicity | zapracováno: kap. 0.4, Q5 |
| `ke` N-b, N-e | požadavky PR 5 (kap. 15) |
| `op` Q1–Q7, `bz` a `ke` stanoviska | promítnuto do doporučení kap. 14; v1 Q6 (retence) se teď nerozhoduje (shoda na A) |

**2. kolo oponenta (nad v2): „schválit po drobných opravách“, všech 11 VYSOKÝCH vyřešeno, 3. kolo nebude.**

| Nález | Vypořádání (v2.1) |
|---|---|
| S1 – `Nedostupny` přebije `NOVA_DB` | zapracováno: kap. 8.1 pořadí (řádek 3 vždy první), test v `KlonRestartTest` |
| S2 – trvalá chyba `CteciDb` | zapracováno: kap. 2.1 (definice), 6.3 (`ZJISTENO` → odložit), 7 (snímek → nový `-n`), testy |
| S3 – `OdlozeneDb` nejde ukončit | zapracováno: kap. 6.6 stav „vyřešeno“, kap. 15 (fáze 4, PR 6/7), Q8 |
| N1 – Android identita před kontrolou novější verze | zapracováno: kap. 3.3 |
| N2 – `BranaDb` při otevírání | zapracováno: kap. 6.4 |
| N3 – brána počítá i čtení | požadavek PR 5 (kap. 15) |
| N4 – `owner` u zámku | zapracováno: `Zaznam.zamkni` s prvkem kontextu (kap. 5.1, 5.3, 3.1) |
| N5 – selhání fsync | sjednoceno: kap. 6.2 |
| N6 – `execPerConnectionSQL` se hromadí; `setForeignKeyConstraintsEnabled` | zapracováno: kap. 10 (nejvýš 1×, opravené tvrzení) |
| N7 – druhé `onCorruption` | zapracováno: kap. 6.4 (rovnou odložit) |
| N8 – ztráta jednorázových upozornění | přijato: riziko R14 (kap. 13) |
| N9 – iOS bundle ID | kap. 17: výslovně mimo 2b, samostatné issue |
| Q5 – šestice | doplněno |

**Spory mezi recenzenty:**

1. **Posun řady:** `bz` ho připouští („nové Z nebo posun řady“), `ke` ho zamítá. Doporučeno „jen nové Z“ ([Q5]).
2. **Kontrola po příznaku při nižší `user_version`:** `op` chce odložit bez kontroly, `bz` by šel kontrolou jen pro čtení, která funguje v každé verzi. Zvoleno odložení (jednodušší, vzácné).
3. **Rozdělení PR:** navrhl jen `op`, ostatní se nevyjádřili ([Q4]).

---

## 17. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

**Provedeno 13. 12. 2026** (dokumentarista, commit `docs:` na větvi `feat/core-otevreni`): `16`, `17`, `09`, `11`, `00`, `22`. Výjimky: `12` odškrtává řídicí session; části o klonu a restartu řady (kap. 8, `16` kap. 3.4 `stavyRady`, 6.5, 6.6.1) jsou zapsány jako **PR 2c, neimplementováno**.

| Soubor | Změna |
|---|---|
| `docs/16` kap. 0 | v3.6: PR 2b (odkaz na `22`), rozhodnutí Q1–Q10 |
| `docs/16` kap. 3.3 | minimální `PokladnaCore`, `upozorneni` jako `StateFlow` + `potvrd`, `zavri()`; `OtevreniParametry`, `Zalozeni`, `UlozisteDb` (adresář odvozuje core); výsledky `Chybi(odlozene, prazdnySouborExistoval)`, `Poskozena(…, odlozeniDokonceno)`, `MigraceSelhala`, `NesouladRezimu`, `NeocekavanaChyba`; `ZdraviDb.ZAVRENA`; veřejné `RezimDb`, `NeshodaPragmy` |
| `docs/16` kap. 3.4 | smlouva `ZarizeniTrezor`: nahrazení značky, více aliasů, −25308, `stavyRady` za aktuální a předchozí rok ([Q5 A]), detekce nezapisuje |
| `docs/16` kap. 3.5 | pořadí kroků (`22` kap. 3.1), identita před migrací, `povolitZalozeni`, příznak jako atomický žurnál a [Q1], tabulka mapování `22` kap. 4, iOS [Q9], krok 4 se značkou R5, krok 7 tabulka `22` kap. 8 |
| `docs/16` kap. 3.1, 5.6 | `kotlinx-coroutines-core` v `core`; registr instancí, předpoklad jednoho procesu, `zavri()` počká na frontu |
| `docs/16` kap. 3.5 krok 3 | Android pragmy přes `execPerConnectionSQL` |
| `docs/16` kap. 4.5 | labely `22` kap. 9; `TypUdalosti` + `POSKOZENI_NEPOTVRZENO` při [Q1 A] |
| `docs/16` kap. 5.9, `docs/17` (ř. 24/48 h) | notifikace 24 h se nezruší, dokud existují nevyřešené odložené DB ([Q8 A]); doslání z odložené DB = podmínka ostrého provozu (fáze 4); v `17` jednořádkový výtah s odkazem na `16` kap. 5.9 a 13 O14 |
| `docs/16` kap. 3.5 krok 4, 6.6.2 | pravidlo #26 upřesněno (rozhodnutí autora 13. 12. 2026, oponent V1): pomocník `PragmySchematu` povinný pro `table_info`, `index_list`, `foreign_key_list`, `foreign_key_check`; `quick_check`/`integrity_check` výjimka |
| `docs/16` kap. 3.5 krok 2 | příznak za běhu: [Q1 A] (`integrity_check` jen pro čtení, `POSKOZENI_NEPOTVRZENO`, ≥ 2× za 30 dní trvalé upozornění) |
| `docs/16` kap. 6.5, 6.6.1 | `NOVA_DB`, podmínky „původní telefon“, jen „nové Z“ ([Q5]), `id_pokl` ([Q6]), [Q7] |
| `docs/16` kap. 8 | snímek: místo, `synchronous`, `.tmp` + fsync + přejmenování, ověření existujícího, `N` = verze před migrací, retence až s první migrací |
| `docs/16` kap. 9, 11, 13 | testy (`22` kap. 11); hrozby `android_metadata` ([Q3]), checkpoint při zavření; O13 (číslování, [Q5]), O14 (doslání z odložené DB, [Q8]) |
| `docs/12` ř. 32 | odkaz na `22`; při [Q4 A] nový řádek PR 2c; po merge odškrtnout s výsledky (JVM, iOS, Android API 31 a 35) |
| `docs/12` fáze 3 (PR 7), fáze 6 | požadavky kap. 15: brána „žádná produkční DB před PR 7“, „evidence neběží“, doslání z odložené DB před ostrým provozem |
| `docs/09` | výsledky měření (roční a pětiletý vzorek), `AndroidLocaleTest`, drift pragmat |
| `docs/11` | příkaz měření (`MereniKontrolyTest`, opt-in), pravidla kontroly SQL Z12/Z12b |
| `docs/00`, `CLAUDE.md` | řádek `22` v seznamu dokumentů; jinak beze změny |
| `docs/13` | beze změny (kromě [Q2 D]) |
| **samostatně – NENÍ součástí PR 2b ani jeho otázek** (issue; řídicí session položí autorovi zvlášť, `op` N9 2. kola) | **iOS bundle ID pro Debug** (`ke` S2, N1): `Config.xcconfig` a `project.pbxproj` (ř. 322, 348) mají pro Debug i Release stejné ID. To porušuje `13` bod 3 (`.debug`): debug sdílí kontejner i Keychain s release, takže má přístup k produkční DB a klíčům a playground DB `PLNY` se potká s vývojářským režimem release. Otázka pro autora: A `.debug` podle `13` bod 3 (doporučeno); B ponechat a spolehnout se na [Q2 A]; C samostatný soubor pro `JEN_OVERENI` |
| kód (komentáře) | odkazy „PR 2b“ (kap. 1) nahradit skutečným stavem |

---

## Odkazy

- `CLAUDE.md`; `13` body 3, 6, 7, 12; `15`; `00` bod 4; `03` kap. 1.3; `04` kap. 6.1
- `16` kap. 0.0a (D2 = B1), 2, 3.1–3.5, 4.3, 4.5, 5.4 (T8), 5.6, 5.9, 6.2, 6.5, 6.6.1, 7, 8, 9, 11, 12, 13
- Review v1: oponent, bezpecak, kontrolor-eet (13. 12. 2026, nad commitem `7ce1f58`)
- Kód: `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/{DriverFactory,PredkontrolaDb,Vyjimky,ParametryDb,PragmyDb,SpravaSchematu,Adaptery}.kt`, `core/src/{androidMain,iosMain,jvmMain}/…/*DriverFactory.kt`, `.sq` (`DbInfo`, `Udalost`, `Pokus`, `CiselnaRada`, `Certifikat`, `Konfigurace`), testy `OtevreniDbTest`, `PoskozenaDbTest`, `PredkontrolaDbTest`, `FailClosedTest`, `JvmOtevreniDbTest`, `IosOtevreniDbTest`, `TestPlatforma*`; `iosApp/Configuration/Config.xcconfig`
- AOSP `SQLiteConnection.java` (`open`, `setLocaleFromConfiguration`, `checkDatabaseWiped`); Android `SQLiteDatabase.execPerConnectionSQL` (API 30)
- SQLite: result codes, `PRAGMA quick_check`/`integrity_check`, `VACUUM INTO`, WAL a čtení jen pro čtení
