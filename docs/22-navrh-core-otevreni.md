# 22 – Návrh: otevření DB (PR 2b `feat/core-otevreni`)

**Verze 1, 12. 12. 2026 – NÁVRH** (čeká na review `oponent` + `bezpecak` a schválení autorem; otázky v kap. 14).

Rozsah: `16` kap. 3.5 kroky 1–2 a 4–8 (krok 3 pragmy je hotový z PR 1, krok 9 = vrátit `Ok`), body odložené z PR 1 a PR 2 (mutex, `quick_check`, mapování výjimek, `android_metadata`, D2 = B1), detekce klonu a restartu řady proti **fake** `ZarizeniTrezor` (`16` kap. 6.6.1) a obnova po pádu. Jen návrh: signatury a pseudokód, žádný produkční kód.

Závazný rámec: `CLAUDE.md`, `13` (body 3, 6, 7, 12), `16` v3.5 (kap. 3.3–3.5, 6.6.1, 7, 8, 9, 11, 12, 13). `docs/16` se tímto PR nemění; navržené změny jsou v kap. 15.

**Značení:** **[R]** rozhodnuto v `16`/`13`, jen se implementuje · **[D]** implementační drobnost, zvolena doporučená varianta · **[Q n]** rozhodne autor (kap. 14).

---

## 0. Shrnutí a rozsah

- **`PokladnaCore.otevri`** = orchestrace `OtevreniDb` nad stávajícím `otevriDb` (PR 1). Veřejné API je minimální: `prostredi`, `rezim`, `zdravi`, `rozhodnutiZarizeni`, `zavri()`. `prodej`, `fronta`, `historie`, `konfigurace` a `overeni` přidají PR 5–6 jako nové vlastnosti (aditivní změna, API se neláme).
- **Jediný driver na soubor v procesu:** globální registr pod `Mutex`. Druhé `otevri` téhož prostředí vrátí tutéž instanci. Předkontrola, otevření i odložení poškozeného souboru běží pod zámkem, takže TOCTOU z PR 1 je uzavřené.
- **Fail-closed mapování výjimek** (kap. 4): `Poskozena` jen pro `SQLITE_CORRUPT`/`SQLITE_NOTADB`, `PoskozenaDbException` a selhaný `quick_check`. I/O, zamčení, plný disk a neznámé chyby nikdy.
- **Poškození:** příznak slouží jako žurnál odložení (obsahuje cílový název). `.db` se přesouvá jako první, pak `-wal`, `-shm`, `-journal`. Přesun bez přepsání, nikdy mazání. Pád mezi kroky dokončí další otevření.
- **Zápis souborů** jde přes nové úzké rozhraní `UpravySouboruDb` (příznak, přesun, snímek). Názvy jsou typované (`NazevSouboru`) a vznikají jen ze `SouborDb`. Smazat jde typově jen příznak a dočasný snímek.
- **Migrace:** `VACUUM INTO` do `.tmp`, pak přejmenování na `….pred-migraci-v<N>`, `Schema.migrate` a `udalost(MIGRACE)` v transakci, potom synchronní `quick_check`. Testuje se testovacím schématem v2 přes parametrizovanou `ZalozeniDb`.
- **`quick_check`:** synchronně po migraci (a po příznaku, [Q1]), jinak na pozadí ve scope `PokladnaCore`. Selhání se řeší jako poškození za běhu.
- **D2 = B1:** `ZapisDb.zapisovaTransakce { }` přečte pragmy v transakci. Při neshodě je jednou obnoví (platformní `obnovPragmy` v `*DriverFactory.kt`) a zopakuje. Jinak zápis odmítne. V 2b ho používají zápisy kroků 7 a 8.
- **Klon a restart řady:** stavová tabulka (kap. 8) proti fake trezoru. Výsledkem je jen `rozhodnutiZarizeni` a audit, data se nemění. Opakované hlášení potlačí otisk situace v `udalost`.
- **Mimo rozsah:** skutečný trezor a ochrana souborů na iOS (PR 7), nabídka Z a volba „nové Z“ (PR 5, [Q4]), služby prodeje a fronty, Kermit.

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

**Místa „PR 2b“ v kódu** (`grep -rn "2b" core/`), co s nimi:

| Místo | Změna v 2b |
|---|---|
| `AndroidDriverFactory.kt:35` (`android_metadata` před `quick_check`) | podle [Q3]; komentář zpřesnit (kap. 6.5) |
| `AndroidDriverFactory.kt:71` (`onCorruption`) | volá háček `priPoskozeni` (kap. 6.4) |
| `DriverFactory.kt:20–25` (`OtevreniDb`, `Chybi`, prostředí, TOCTOU) | `otevriDb` zůstává jádrem, nad ním `OtevreniDb` + registr (kap. 3, 5) |
| `ParametryDb.kt:44` (snímky, odložené soubory, příznak) | `SouborDb` dostane typované názvy (kap. 6.1) |
| `PredkontrolaDb.kt:25, 27, 49` | mutex v registru; `quick_check` **nepatří** do předkontroly (ta SQLite neotevírá), patří do `OtevreniDb` krok 4; `proved` vrací `StavSouboru` |
| `Vyjimky.kt:9, 38, 43` | mapování v kap. 4; `MigraceNepodporovanaException` zrušit (migrace generuje `Schema.migrate`) |
| `PoskozenaDbTest.kt:14` | rozšířit o odložení a příznak (kap. 11) |

**Nálezy v kódu a v `16` (k opravě v 2b, nebo do kap. 15):**

1. **[chyba PR 1] `SouboryDbIos.velikost`** vrací `null`, když `fileExistsAtPath` vrátí `false`. Apple to ale dělá i u nepřístupné cesty, například když je nepřístupný nadřazený adresář. „Nepřístupné“ by se tak vyložilo jako „neexistuje“, tedy `Chybi`, a v debug buildu by se potichu založila nová DB. Oprava: jen `attributesOfItemAtPath` a rozlišit kód `NSError` (`NSFileReadNoSuchFileError` 260 nebo POSIX `ENOENT` = `null`, jinak výjimka). Krok 1(b) (čitelnost adresáře) riziko zmírní, ale neodstraní.
2. **[chyba PR 1] Netypované chyby souborů:** `SouboryDb` hází `IllegalStateException` (iOS) nebo `IOException` (JVM, Android). Mapování potřebuje typ a kód: nová `ChybaSouboruException(kod, pristup: Boolean)`.
3. **[test PR 1]** `OtevreniDbTest.predMigraciVytvoriSnimek` je idempotentní přes „snímek existuje → konec“. Produkční kód by tak přijal i neúplný snímek po pádu. Produkční snímek proto vzniká přes `.tmp` a přejmenování (kap. 7).
4. **[rozpor `16`]** kap. 3.5 krok 2 bere příznak jako jistou příčinu `Poskozena`, krok 4 ale chce „po příznaku `quick_check` synchronně“ → [Q1].
5. **[rozpor `16`]** kap. 6.6.1 nabízí u `RestartRady` volbu „toto je původní telefon (Z beze změny)“. Ta by ale znovu použila čísla `posledni(DB)+1 … posledni(trezor)`, která už FS mohl dostat (duplicitní `porad_cis` s jinými Daty) → [Q7].
6. **[nepřesnost `16`]** kap. 3.5 krok 1 míchá kódy SQLite s errno (`EPERM`). Kap. 4 je odděluje.
7. **[`16` kap. 3.1 vs. kód]** `core` nemá `kotlinx-coroutines-core`, i když `16` kap. 3.1 ho počítá. `StateFlow`, `Mutex` i práce na pozadí ho potřebují. Je v katalogu (1.11.0), jde o novou závislost modulu → `bezpecak`.
8. **[zpřesnění, ověřeno v AOSP `SQLiteConnection`]** `android_metadata` se zapisuje v `SQLiteConnection.open()` → `setLocaleFromConfiguration()`. To je **před** `onConfigure`, tedy před našimi pragmami a před jakoukoli naší kontrolou. Zapisuje se jen na zapisovatelném spojení a jen při změně `Locale.getDefault()` proti uloženému locale: `DELETE` + `INSERT` + `REINDEX LOCALIZED` v transakci. Vypne to jen příznak `NO_LOCALIZED_COLLATORS`, který androidx helper nenastaví (kap. 6.5, [Q3]).

---

## 2. API

### 2.1 Veřejné (`core`)

```kotlin
class PokladnaCore internal constructor(/* driver, db, zapis, brana, scope, … */) {
    companion object {
        /** Kroky 1–9 (kap. 3). Volat mimo hlavní vlákno; vnitřně Dispatchers.IO. */
        suspend fun otevri(p: OtevreniParametry): OtevreniVysledek
    }
    val prostredi: EetEnvironment
    val rezim: RezimDb                                         // z db_info (po kontrole [Q2])
    val zdravi: StateFlow<ZdraviDb>
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>
    /** [Q4 A]: jen klon (JINA_INSTALACE, ZNACKA_CHYBI), ne RESTART_RADY ([Q7]). Data nemění. */
    suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni)
    /** Zavře driver pro všechny držitele; instance je pak nepoužitelná (zdravi = ZAVRENA). */
    suspend fun zavri()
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
    val zalozeni: Zalozeni,                   // [R] krok 6: produkci nezakládat potichu
    val kontrola: KontrolaDb = KontrolaDb.PODLE_PRAVIDEL,   // [D] testy a měření
) { init { require(rezim == RezimDb.PLNY || prostredi == EetEnvironment.PLAYGROUND) } }

enum class Zalozeni { NEZAKLADAT, ZALOZIT }     // shared: PG/JEN_OVERENI → ZALOZIT; PRODUKCE → NEZAKLADAT, po onboardingu ZALOZIT
enum class KontrolaDb { PODLE_PRAVIDEL, VZDY_SYNCHRONNE }   // VZDY_SYNCHRONNE po měření < 100 ms (kap. 3.4)
enum class ZdraviDb { OK, POSKOZENA, ZAVRENA }  // [D] ZAVRENA navíc: UI pozná zavřenou instanci
enum class RezimDb(val kod: String) { PLNY("PLNY"), JEN_OVERENI("JEN_OVERENI") }   // dnes internal → public

sealed interface OtevreniVysledek {
    data class Ok(val core: PokladnaCore, val upozorneni: List<UpozorneniPriOtevreni>) : OtevreniVysledek
    data object NedostupnaDoOdemceni : OtevreniVysledek
    data class Poskozena(val odlozenySoubor: String, val odlozeniDokonceno: Boolean) : OtevreniVysledek  // [D] + dokončeno
    data class ChybaIo(val kod: Int) : OtevreniVysledek                       // kód SQLite (kap. 4)
    data class Chybi(val odlozene: List<String>) : OtevreniVysledek           // [D] místo data object: onboarding upozorní na odložené DB
    data class NovejsiSchema(val verze: Long) : OtevreniVysledek
    data class MigraceSelhala(val z: Long, val na: Long) : OtevreniVysledek   // [D] nové: bez něj by start padal ve smyčce
    data class NesouladProstredi(val vDb: EetEnvironment) : OtevreniVysledek
    data class NesouladRezimu(val vDb: RezimDb) : OtevreniVysledek            // [Q2 A]
    data class NevhodnaPlatforma(val neshody: List<NeshodaPragmy>) : OtevreniVysledek   // NeshodaPragmy → public
}

sealed interface UpozorneniPriOtevreni {
    data class NedokoncenaQr(val poradCis: String, val pridelen: Long, val castkaQr: Long?, val celkem: Long?) : UpozorneniPriOtevreni
    data class PrerusenePokusy(val pocet: Int) : UpozorneniPriOtevreni
    data class Migrace(val z: Long, val na: Long, val snimek: String) : UpozorneniPriOtevreni
    data class TrezorNedostupny(val kod: Int) : UpozorneniPriOtevreni         // detekce klonu přeskočena
    data object ZnackaNezapsana : UpozorneniPriOtevreni                       // nová DB, zápis značky selhal
    data class ZalozenaVedleOdlozenych(val odlozene: List<String>) : UpozorneniPriOtevreni
    data object PoskozeniNepotvrzeno : UpozorneniPriOtevreni                  // [Q1 A]
}

enum class DuvodRozhodnuti { JINA_INSTALACE, ZNACKA_CHYBI, RESTART_RADY }
class RozhodnutiZarizeni internal constructor(
    val duvody: Set<DuvodRozhodnuti>,
    val cisloZarizeni: Int?,                  // pokladna.cislo_zarizeni, null = nenakonfigurováno
    val restart: RestartRady?,                // (rok, z, vTrezoru, vDb)
    internal val situace: String,             // otisk situace (kap. 8.3), toString() bez něj
)
```

**UlozisteDb** [D]: veřejný neprůhledný typ, který skládá platformní části. `shared` ho jen vytvoří, cesty se mimo platformní kód nesestavují (B3, B5).

```kotlin
abstract class UlozisteDb internal constructor() {
    internal abstract val klic: String                 // kanonická cesta adresáře (registr, kap. 5)
    internal abstract val tovarna: DriverFactory
    internal abstract val soubory: SouboryDb           // čtení (PR 1)
    internal abstract val upravy: UpravySouboruDb      // zápis (kap. 6.2)
    internal abstract val jeIos: Boolean               // mapování I/O → NedostupnaDoOdemceni (kap. 4)
}
// androidMain: fun ulozisteDb(context: Context, adresar: File): UlozisteDb      (adresar = noBackupFilesDir, PR 7)
// iosMain:     fun ulozisteDb(adresar: String): UlozisteDb                      (Application Support, PR 7)
// jvmMain:     fun ulozisteDb(adresar: File, pragmy: Map<String, String> = VYCHOZI): UlozisteDb
```

### 2.2 Platformní rozhraní (`core.platform`, implementuje `shared` v PR 7; v 2b jen fake)

`Hodiny`, `Trezor<T>`, `ZarizeniTrezor`, `StavRady(rok: Int, zarizeni: Int, posledni: Long)` podle `16` kap. 3.4 **[R]**, se smlouvou doplněnou pro PR 7 **[D]**:

- `ulozZnackuInstalace(prostredi, uuid)` **nahradí** předchozí značku prostředí. Android: založí alias `eet-instalace-{prostredi}-{uuid}` a smaže ostatní `eet-instalace-{prostredi}-*`. `false` = nezapsáno, nic nevyhazuje.
- `znackaInstalace` při více aliasech téhož prostředí (pád mezi založením a smazáním) vrátí `Nalezeno` s **nejnovějším**, nebo `Chybi`, nikdy výjimku. Fake modeluje obojí.
- Kód `Nedostupny(−25308)` (iOS `errSecInteractionNotAllowed`) má v `core` konstantu `ERR_SEC_INTERACTION_NOT_ALLOWED`.

### 2.3 Interní

```kotlin
internal class OtevreniDb(p: OtevreniParametry) { fun proved(): OtevreniVysledek }      // kap. 3
internal object RegistrDb { val mutex: Mutex; val otevrene: MutableMap<String, PokladnaCore> }   // kap. 5
internal class BranaDb { fun overOk(); fun <T> hlidej(blok: () -> T): T; fun hlasPoskozeni(zdroj: ZdrojPoskozeni) }  // kap. 6.4
internal class ZapisDb { suspend fun <T> zapis(blok: PokladnaDb.() -> T): T; fun <T> zapisovaTransakce(blok: PokladnaDb.() -> T): T }  // kap. 10
internal interface DriverFactory {
    val soubory: SouboryDb
    fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit): SqlDriver   // + háček (Android onCorruption)
    fun obnovPragmy(driver: SqlDriver)                                                          // D2 = B1, jen zde (kontrola SQL Z-pravidla)
}
internal expect fun sqliteKod(t: Throwable): Int?            // kap. 4.2
internal class ChybaSouboruException(val kod: Int, val pristup: Boolean) : Exception("Chyba souboru DB: $kod")  // bez cesty (B7)
enum class DuvodPoskozeni { …, DB_INFO_CHYBI, QUICK_CHECK, SQLITE_CORRUPT, PRIZNAK }   // rozšíření
```

---

## 3. Algoritmus otevření

### 3.1 Pořadí

Pořadí kroků se liší od číslování v `16` kap. 3.5: `Chybi` (krok 6a) se musí zjistit **před** otevřením, protože helper i SQLiter soubor založí. Verze (krok 5) se řeší uvnitř otevření a `quick_check` (krok 4) až po migraci.

```kotlin
suspend fun otevri(p): OtevreniVysledek = withContext(Dispatchers.IO) {
    RegistrDb.mutex.withLock {
        val klic = p.uloziste.klic + "/" + SouborDb(p.prostredi).nazev
        RegistrDb.otevrene[klic]?.let { return@withLock Ok(it, emptyList()) }   // [D] tatáž instance (kap. 5)
        OtevreniDb(p).proved().also { if (it is Ok) RegistrDb.otevrene[klic] = it.core }
    }
}

fun OtevreniDb.proved(): OtevreniVysledek {
    // 1a dostupnost: trezor (Keychain AfterFirstUnlock)
    val znacka = p.trezor.znackaInstalace(p.prostredi)
    if (znacka is Nedostupny && znacka.kod == ERR_SEC_INTERACTION_NOT_ALLOWED) return NedostupnaDoOdemceni
    return try {
        // 1b adresář
        when (val a = u.upravy.stavAdresare()) {
            CITELNY -> Unit
            NEEXISTUJE -> return ChybaIo(SQLITE_CANTOPEN)          // [D] adresář zakládá shared (PR 7), core ne
            is NECITELNY -> throw ChybaSouboruException(a.kod, pristup = true)
        }
        // 2a příznak = rozpracované nebo zjištěné poškození
        u.upravy.ctiPriznak(s.priznak)?.let { return poPriznaku(Priznak.parse(it)) }   // kap. 6.3, [Q1]
        // 1c předkontrola bez zápisu (PR 1) + 6a Chybi
        val stav = PredkontrolaDb.proved(u.soubory, s, verzeKodu)      // CHYBI | PRAZDNY (0 B bez dat ve -wal) | EXISTUJE
        val zalozit = stav != EXISTUJE
        if (zalozit && p.zalozeni == NEZAKLADAT) return Chybi(odlozene())
        // 3 + 5 otevření, pragmy, verze; migrace se snímkem (kap. 7)
        val sprava = ZalozeniDb(parametryDb(), p.hodiny, snimkovac = Snimkovac(u.upravy, s))
        val d = otevriDb(u.tovarna, s, sprava, priPoskozeni = brana::priPoskozeniPriOtevreni)
        poOtevreni(d, sprava, zalozit, znacka)                         // zavře d při každém výsledku kromě Ok
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        mapuj(t, u.jeIos)                                              // kap. 4; Poskozena → odloz() (kap. 6.3)
    }
}

fun poOtevreni(d, sprava, zalozeno, znacka): OtevreniVysledek = d.zavritKromeOk {
    val db = pokladnaDb(d)
    // 6b identita DB
    val info = db.dbInfoQueries.nacist().executeAsOneOrNull() ?: throw PoskozenaDbException(DB_INFO_CHYBI)  // [D]
    if (info.prostredi != p.prostredi.kodDb) return NesouladProstredi(prostrediZKodu(info.prostredi))
    if (info.rezim != p.rezim.kod) return NesouladRezimu(rezimZKodu(info.rezim))                 // [Q2 A]
    // 4 quick_check
    val synchronne = sprava.provedena != null || kontrolaPoMigraciCeka(db) || p.kontrola == VZDY_SYNCHRONNE
    if (synchronne && !zalozeno) KontrolaIntegrity.quickCheck(d)      // != "ok" → PoskozenaDbException(QUICK_CHECK); ok → smazat značku R5
    val zapis = ZapisDb(d, db, u.tovarna::obnovPragmy, brana)
    val upozorneni = mutableListOf<UpozorneniPriOtevreni>()
    sprava.provedena?.let { upozorneni += Migrace(it.z, it.na, it.snimek) }
    if (zalozeno && odlozene().isNotEmpty()) upozorneni += ZalozenaVedleOdlozenych(odlozene())
    // 7 klon a restart řady (kap. 8) – jen rozhodnutí + audit
    val rozhodnuti = DetekceZarizeni(p, db, zapis, info.instalace, znacka, zalozeno).vyhodnot(upozorneni)
    // 8 obnova po pádu (kap. 9)
    ObnovaPoPadu(db, zapis, p.hodiny).proved(upozorneni)
    // 9
    val core = PokladnaCore(d, db, zapis, brana, rozhodnuti, …)
    if (!synchronne && !zalozeno) core.spustKontroluNaPozadi()
    Ok(core, upozorneni)
}
```

### 3.2 Stavy souboru a výsledek kroku 1c/6a

| `.db` | `-wal` | `Zalozeni` | Výsledek |
|---|---|---|---|
| neexistuje (`ENOENT`, adresář čitelný) | chybí nebo 0 B | `NEZAKLADAT` | `Chybi(odlozene)` – nic nevznikne |
| 0 B | chybí nebo 0 B | `NEZAKLADAT` | `Chybi` **[D]** (prázdný soubor nenese data) |
| neexistuje / 0 B | chybí nebo 0 B | `ZALOZIT` | založit, značka (kap. 8) |
| neexistuje / 0 B | > 0 B | libovolné | `Poskozena` (`OSIRELY_ZURNAL`, PR 1) |
| nepřístupný | – | libovolné | iOS `NedostupnaDoOdemceni`, jinde `ChybaIo` – **nikdy `Chybi`** |

### 3.3 Proč `db_info` chybějící = `Poskozena` [D]

Řádek chrání trigger `db_info_nemazat`. Chybějící řádek při `user_version ≥ 1` proto znamená cizí nebo poškozený soubor, stejně jako `NEPRAZDNE_SCHEMA`. Odložení soubor nesmaže a fail-closed stráže by stejně odmítly každý zápis (`FailClosedTest`).

### 3.4 `quick_check` (krok 4) [R + D]

- **Synchronně:** po migraci (**[R]**), po příznaku (**[Q1]**, tam `integrity_check`), nebo když `KontrolaDb.VZDY_SYNCHRONNE`. Nad právě založenou DB se nekontroluje.
- **Na pozadí** (ostatní starty): korutina ve scope `PokladnaCore` (`SupervisorJob` + `Dispatchers.IO`, zrušená v `zavri()`) běží na **čtecím** spojení. Ve WAL čte snímek a zápisy neblokuje. Na iOS má SQLiter jedno čtecí spojení (`maxReaderConnections = 1`), čtení UI během kontroly proto počká. To je přijatelné. `PRAGMA quick_check(10)`: výsledek ≠ jediný řádek `ok` → `brana.hlasPoskozeni(QUICK_CHECK)`. Výjimka s kódem CORRUPT/NOTADB vede také na poškození. I/O, `BUSY` a zrušení **ne**: kontrola se tiše vzdá a zopakuje při dalším startu.
- **Timeout:** žádný tvrdý (`SqlDriver` neumí `sqlite3_interrupt`). Na pozadí nevadí. Synchronní kontrola po migraci může v BG tasku iOS (≈ 25 s) narazit na limit a task skončí. Aby se kontrola při dalším startu zopakovala synchronně, i když migrace už proběhla, zapíše migrace značku `kontrola_po_migraci` (riziko R5, kap. 13).
- **Měření [R]:** test `MereniKontrolyTest` (opt-in, JVM a zařízení) na ročním vzorku (kap. 11) změří `quick_check`. Je-li < 100 ms na Androidu 12, výchozí hodnota se přepne na `VZDY_SYNCHRONNE` (rozhodne autor po měření, zapsat do `16`). Doba poslední kontroly je v `PokladnaCore` interně pro testy, nikam se neloguje.
- Během kontroly na pozadí je `zdravi = OK` a prodej běží (`16` N9). Při selhání platí poškození za běhu (kap. 6.4). Tržby vzniklé mezitím zůstanou v odloženém souboru.

---

## 4. Mapování výjimek na `OtevreniVysledek`

### 4.1 Tabulka (fail-closed)

Řetězec příčin se prochází (`najdi`, hloubka 16, kvůli androidx `CallbackException`). Rozhoduje **první** typovaná výjimka shora, pak první výjimka s kódem SQLite. `kod` = rozšířený kód, rozhoduje primární (`kod and 0xFF`).

| Zdroj | Příklady | Výsledek | Soubory |
|---|---|---|---|
| trezor `Nedostupny(−25308)` | iOS před 1. odemčením | `NedostupnaDoOdemceni` | nic |
| `ChybaSouboruException(pristup = true)` | `EPERM`, `EACCES`, `NSFileReadNoPermissionError` 257, nečitelný adresář | iOS `NedostupnaDoOdemceni`, jinde `ChybaIo(3)` | nic |
| `ChybaSouboruException` jiná | `EIO`, neúplné čtení hlavičky | iOS `NedostupnaDoOdemceni`, jinde `ChybaIo(10)` | nic |
| `PoskozenaDbException` (`OSIRELY_ZURNAL`, `KRATKY_SOUBOR`, `HLAVICKA`, `ZAPORNA_VERZE`, `NEPRAZDNE_SCHEMA`, `DB_INFO_CHYBI`, `QUICK_CHECK`) | | `Poskozena` | odložit (kap. 6.3) |
| SQLite **11 CORRUPT** (vč. 267, 523, 779), **26 NOTADB** | Android `SQLiteDatabaseCorruptException`; JVM `SQLiteException`; iOS SQLiter | `Poskozena` | odložit |
| `NovejsiSchemaException` | | `NovejsiSchema` | nic |
| `NeshodaPragmatException` | | `NevhodnaPlatforma` | nic |
| výjimka uvnitř `migruj` (kromě I/O a CORRUPT) | CONSTRAINT, chyba migrace | `MigraceSelhala` | rollback, snímek zůstává |
| **10 IOERR** (vč. 8458 `IOERR_CORRUPTFS`), **14 CANTOPEN**, **3 PERM**, **23 AUTH**, **8 READONLY** | `SQLiteDiskIOException`, `SQLiteCantOpenDatabaseException`, `SQLiteAccessPermException`, `SQLiteReadOnlyDatabaseException` | iOS `NedostupnaDoOdemceni` **[R]**, jinde `ChybaIo(kod)` | nic |
| **13 FULL** | `SQLiteFullException`, `VACUUM INTO` | `ChybaIo(13)` | smazat jen `.tmp` snímku |
| **5 BUSY**, **6 LOCKED** | `SQLiteDatabaseLockedException` | `ChybaIo(kod)` | nic |
| 7 NOMEM, 9 INTERRUPT, 15 PROTOCOL, jiný kód, `SQLiteException` bez kódu (= 1) | | `ChybaIo(kod)` | nic |
| CONSTRAINT 19 mimo migraci, MISUSE 21, RANGE 25, `IllegalStateException`, `IllegalArgumentException`, ostatní | chyba programu | **výjimka propaguje** **[D]** | nic |
| `CancellationException` | | propaguje | nic |

**Nikdy na `Poskozena`:** I/O (všechna `IOERR*` včetně `CORRUPTFS`), `CANTOPEN`, `PERM`, `AUTH`, `READONLY`, `FULL`, `BUSY`/`LOCKED`, `NOMEM`, chyby souborů, chyby trezoru, `NovejsiSchema`, neshoda pragmat, neznámé výjimky. Vědomá volba: neznámý kód = `ChybaIo` (zkusit později), ne `Poskozena`. Falešně pozitivní poškození zastaví prodej a odloží DB (`16` N-1).

**Chyba programu propaguje** [D]: nic se nemění na disku a výjimka je viditelná. Výjimkou je migrace (`MigraceSelhala`), protože jinak by start padal ve smyčce.

### 4.2 Kód SQLite podle platformy (`expect fun sqliteKod(t): Int?`)

| Platforma | Zdroj kódu |
|---|---|
| Android | podle třídy: `SQLiteDatabaseCorruptException` → 11 (Android pod ni mapuje i NOTADB), `SQLiteDiskIOException` → 10, `SQLiteCantOpenDatabaseException` → 14, `SQLiteAccessPermException` → 3, `SQLiteReadOnlyDatabaseException` → 8, `SQLiteFullException` → 13, `SQLiteDatabaseLockedException` → 5, `SQLiteTableLockedException` → 6, `SQLiteOutOfMemoryException` → 7, `SQLiteConstraintException` → 19, `SQLiteMisuseException` → 21, `SQLiteBindOrColumnIndexOutOfRangeException` → 25; jiná `SQLiteException` → kód ze zprávy `(code N …)`, jinak 1 |
| JVM | `java.sql.SQLException.errorCode` (xerial do něj dává primární kód; bez nové závislosti na `org.xerial`); **ověřit** |
| iOS | výjimka SQLiter s kódem chyby (`co.touchlab.sqliter.interop`); **ověřit veřejné API** (vlastnost s kódem), záloha: kód ze zprávy |

Mapování kód → výsledek je čistá funkce v `commonMain` s parametrem `jeIos`. Testuje se tabulkou pro obě větve na všech platformách.

---

## 5. Souběh a mutex

- **Registr [D]:** `object RegistrDb` s jedním `Mutex` pro všechna otevření (otevírá se zřídka, jednoduchost má přednost) a mapou `klic → PokladnaCore`. `klic` = kanonická cesta adresáře z platformy (`File.canonicalPath`, iOS `stringByResolvingSymlinksInPath`) + název souboru z enumu.
- **Pod zámkem běží:** celé `OtevreniDb.proved` (příznak, předkontrola, otevření, migrace, `quick_check` synchronně, odložení), `zavri()` a zavření po poškození za běhu. Okno TOCTOU mezi předkontrolou a otevřením v rámci procesu tím zmizí. Přejmenovává se jen se zavřeným driverem a jen pod zámkem.
- **Druhé otevření téhož prostředí [D]:** vrátí tutéž instanci (`Ok(core, emptyList())`), kroky se neopakují. UI a práce na pozadí (`WorkManager`, BG task) tak sdílí jeden driver (`16` kap. 5.6). Upozornění dostane jen první volající. `shared` je drží ve stavu aplikace.
- **Obě prostředí současně** (release + vývojářský režim): různé klíče, každé vlastní instance.
- **`zavri()`:** pod zámkem zruší scope (kontrolu na pozadí), zavře driver, odebere instanci z registru a nastaví `zdravi = ZAVRENA`. Další volání na instanci → `IllegalStateException`. Nové `otevri` vytvoří novou instanci. Zavírat jen při obnově (fáze 4), poškození nebo ukončení procesu, ne při každém odchodu z obrazovky.
- **Platformy:** společný kód. Android otevírá přes helper, který si drží vlastní pool (jeden helper = jeden driver). Na iOS drží SQLiter jedno zapisovací a jedno čtecí spojení. Na JVM je spojení pro každé vlákno (jen testy).
- **Mezi procesy:** neřešeno, **předpoklad jeden proces** (Android bez `android:process`, iOS bez rozšíření). Zapsat do `16` kap. 5.6 jako podmínku. Při zavedení widgetu nebo rozšíření doplnit souborový zámek.
- **Testy** obcházejí registr přes interní `otevriDb` (stávající `JvmOtevreniDbTest.soubezneOtevreni…` zůstává). Registr se mezi testy čistí (`RegistrDb.vycistiProTesty()`, `internal`).

---

## 6. Poškození

### 6.1 Názvy (typované, jen ze `SouborDb`) [D]

```kotlin
internal sealed class NazevSouboru(val nazev: String) {          // konstruktory internal, vstup zvenku nikdy
    class Db; class Pomocny /* -wal, -shm, -journal */; class Odlozeny; class Snimek
    sealed class Smazatelny : NazevSouboru { class Priznak; class SnimekTmp }
}
// SouborDb(prostredi):
//   db               pokladna-<p>.db  (+ -wal, -shm, -journal)
//   priznak          pokladna-<p>.poskozena                      ([R] název z 16 kap. 3.5)
//   odlozeny(cas, n) pokladna-<p>.db.poskozena-<epoch s>[-n]  (+ -wal, -shm, -journal → párování pro ruční obnovu)
//   snimek(v)        pokladna-<p>.db.pred-migraci-v<v>
//   snimekTmp(v)     pokladna-<p>.db.pred-migraci-v<v>.tmp
```

Čas je v epoch sekundách z `Hodiny` **[D]**: v `commonMain` není formátování data, epoch je řaditelný a bez časového pásma.

### 6.2 `UpravySouboruDb` (nové rozhraní, jen zápis; `SouboryDb` zůstává jen pro čtení) [D]

```kotlin
internal interface UpravySouboruDb {
    fun stavAdresare(): StavAdresare                        // CITELNY | NEEXISTUJE | NECITELNY(kod)
    fun vypisOdlozene(s: SouborDb): List<String>            // jen názvy s předponou `<db>.poskozena-`
    fun existuje(n: NazevSouboru): Boolean                  // ENOENT = false, jiná chyba = ChybaSouboruException
    fun ctiPriznak(n: Smazatelny.Priznak): String?          // max 256 B
    fun zapisPriznak(n: Smazatelny.Priznak, obsah: String)  // nový soubor, fsync souboru i adresáře
    fun smaz(n: Smazatelny)                                 // typově jen příznak a .tmp snímku – DB smazat nejde
    fun presun(z: NazevSouboru, na: NazevSouboru): Boolean  // bez přepsání; false = zdroj neexistuje; fsync adresáře
    fun cestaProSqlite(n: Smazatelny.SnimekTmp): String     // absolutní cesta jen pro `VACUUM INTO ?` (relativní by šla k CWD)
}
```

- **Přesun bez přepsání:** Android/JVM `Files.move(z, na)` **bez** `REPLACE_EXISTING` a **bez** `ATOMIC_MOVE`. Se `ATOMIC_MOVE` je podle Javadocu přepsání existujícího cíle „implementation specific“ a na Unixu ho `rename(2)` potichu přepíše. iOS `moveItemAtPath:toPath:error:` cíl nepřepíše. Kontrola cíle a přesun nejsou atomické, uvnitř procesu to ale kryje mutex.
- **fsync adresáře** po přesunu a po zápisu nebo smazání příznaku: Android/JVM `FileChannel.open(adresar, READ).force(true)` (na Linuxu funguje), iOS `fcntl(F_FULLFSYNC)` na deskriptoru adresáře. Selhání fsync adresáře se toleruje (best effort), selhání fsync příznaku ne.
- Ochranu souborů na iOS (`CompleteUntilFirstUserAuthentication`, `isExcludedFromBackup`) pro odložené soubory, snímky a příznak doplní PR 7 (`12` fáze 3). V 2b se jen zapisuje do stejného adresáře, který ochranu zdědí.

### 6.3 Odložení (krok 2, pod zámkem, driver zavřený)

Příznak slouží jako žurnál. Obsah je ASCII ≤ 256 B: `v1;stav=<ODKLADANI|ZJISTENO>;cil=<T>;duvod=<DuvodPoskozeni>;cas=<epoch>`. Parsuje se striktně (regex celého řádku, `cil` musí přesně odpovídat `SouborDb.odlozeny(…)`). Nevyhovující obsah = nový `T`, `duvod=PRIZNAK`. Nikdy neobsahuje data, instalaci ani cestu.

```text
odloz(duvod):
  1. není-li příznak se stav=ODKLADANI: zvol T = odlozeny(ted, n) s nejmenším n ≥ 1, pro které
     neexistuje T, T-wal, T-shm ani T-journal; zapiš příznak (stav=ODKLADANI, cil=T), fsync
  2. presun(.db → T)                  ← první: bez .db nikdy nevznikne „starší DB bez svého WAL“
  3. presun(-wal → T-wal), presun(-shm → T-shm), presun(-journal → T-journal)
  4. smaz(příznak), fsync adresáře
  5. Poskozena(T, odlozeniDokonceno = true)
  chyba v 2–4 → příznak zůstane, Poskozena(T, false); příští otevření pokračuje od kroku 2
```

| Pád po kroku | Stav na disku | Další otevření |
|---|---|---|
| 1 | příznak (`ODKLADANI`, T), DB beze změny | dokončí 2–4 se stejným T |
| 2 | příznak, `T`, `-wal`/`-shm` u původního jména | dokončí 3–4, párování T/T-wal zůstane |
| 3 | příznak, vše v T* | smaže příznak |
| 1–3 a **příznak se ztratil** (zápis nebyl trvalý) | `.db` chybí a `-wal` > 0 → `OSIRELY_ZURNAL` → druhé odložení (WAL pod jiným T, data zůstanou); `-wal` 0 B → `Chybi` (produkce se potichu nezaloží) | bezpečné, jen horší párování |

**Kolize jmen:** při výběru `T` se zvýší `n`. Pokud cíl mezi výběrem a přesunem vznikne (jen vnější zásah), přesun vrátí chybu → `ChybaIo`, příznak zůstane a obsluha musí zasáhnout ručně (riziko R7).

**`poPriznaku`:** `stav=ODKLADANI` → dokončit odložení. `stav=ZJISTENO` (zapsaný za běhu, kap. 6.4) → podle [Q1]:

- A: synchronní `integrity_check`. Projde → smazat příznak, pokračovat, upozornění `PoskozeniNepotvrzeno` a audit. Neprojde → odložit.
- B: odložit vždy.

### 6.4 Poškození za běhu [R]

`BranaDb` obaluje přístup k DB z `ZapisDb`, kontroly na pozadí a dotazů PR 5+. Spouštěče:

- (a) výjimka s kódem 11/26;
- (b) selhaný `quick_check` na pozadí;
- (c) Android `onCorruption` (háček `priPoskozeni`).

```text
hlasPoskozeni(zdroj):              idempotentní (AtomicBoolean, kotlin.concurrent.atomics)
  1. zapiš příznak stav=ZJISTENO, cil=T(ted), duvod=zdroj   (chyba zápisu: ignorovat, zdraví stejně POSKOZENA)
  2. zdravi.value = POSKOZENA; BranaDb.overOk() od teď hází DbPoskozenaException
  3. scope.launch { zavri() }      (neblokovat vlákno callbacku; Android onCorruption běží uvnitř frameworku)
  soubor se NEPŘEJMENOVÁVÁ – až při dalším otevření (16 N-3)
```

**Android `onCorruption`** volá framework i během otevírání (`SQLiteDatabase.open` → `onCorruption` → nový pokus). Háček proto před vznikem instance jen nastaví příznak v `OtevreniDb` a výjimka pak projde mapováním (`Poskozena` → odložení). Nikdy nic nemaže ani nezavírá (D5).

### 6.5 Android `android_metadata` (zbytkové riziko) – [Q3]

Fakta (AOSP `SQLiteConnection`): na zapisovatelném spojení se při **každém** otevření provede `CREATE TABLE IF NOT EXISTS android_metadata`. Při změně `Locale.getDefault()` proti uloženému locale navíc proběhne transakce `DELETE` + `INSERT` + `REINDEX LOCALIZED`, a to ještě před `onConfigure`, tedy před našimi pragmami i předkontrolou integrity. `REINDEX LOCALIZED` u nás nic nepřestaví, schéma kolaci `LOCALIZED` nepoužívá. U zdravé DB je to neškodné. U DB s poškozením, které hlavička a `user_version` neodhalí, jde o zápis do poškozeného souboru před `quick_check`. Pravděpodobnost je nízká (změna jazyka × skryté poškození), dopad může být zhoršení poškození. Odložení i tak data zachová. `checkDatabaseWiped` (soubor `-wipecheck`) běží jen se systémovou vlastností `debug.sqlite.wipecheck`, v produkci ne.

Doporučení [Q3 A]: riziko výslovně přijmout, zpřesnit komentář v `AndroidDriverFactory` a doplnit test na zařízení (změna `Locale.setDefault` → znovuotevření → schéma beze změny, `quick_check` = `ok`).

---

## 7. Migrace se snímkem (krok 5)

```kotlin
internal class ZalozeniDb(
    p: ParametryDb, hodiny: Hodiny, snimkovac: Snimkovac?,
    override val verze: Long = PokladnaDb.Schema.version,                       // test: 2
    private val migrace: (SqlDriver, Long, Long) -> Unit = { d, z, na -> PokladnaDb.Schema.migrate(d, z, na) },
) : SpravaSchematu {
    var provedena: ProvedenaMigrace? = null        // pro upozornění a synchronní quick_check
    override fun predMigraci(d, z, na) = snimkovac!!.snimek(d, z)     // mimo transakci, idempotentní (O5)
    override fun migruj(d, z, na) {                                   // v transakci (Android onUpgrade, iOS/JVM SpravaVerze)
        try { migrace(d, z, na) } catch (t: Throwable) { throw MigraceException(z, na, t) }   // → MigraceSelhala (kromě I/O/CORRUPT v příčině)
        pokladnaDb(d).udalostQueries.zapsat(hodiny.ted(), MIGRACE, "z=$z;na=$na;snimek=${snimek(z)}")
        nastaveni(KONTROLA_PO_MIGRACI = na)                           // R5: smaže se až po úspěšné kontrole
        provedena = ProvedenaMigrace(z, na, snimek(z))
    }
}

Snimkovac.snimek(d, z):
    if (u.existuje(s.snimek(z))) return                      // platný snímek vzniká jen přejmenováním → existence = hotový
    u.smaz(s.snimekTmp(z))                                   // zbytek po pádu, není evidence
    d.execute("VACUUM INTO ?", cestaProSqlite(s.snimekTmp(z)))   // FULL/IOERR → výjimka → ChybaIo, bez migrace
    u.presun(s.snimekTmp(z), s.snimek(z))
```

- **Pořadí [R]:** nejdřív snímek, pak migrace v transakci s `udalost(MIGRACE)`, pak synchronní `quick_check` (kap. 3.4). Selhání snímku znamená, že se nemigruje (`ChybaIo`), DB zůstane ve staré verzi a další start to zkusí znovu. Selhání migrace vrátí transakci zpět, `user_version` zůstane, snímek zůstane, výsledek je `MigraceSelhala`.
- **`N` v názvu** = verze **před** migrací (`z`), jak to dělá test 18 z PR 1.
- **Místo na disku:** `VACUUM INTO` potřebuje zhruba velikost DB. Dopředu se volné místo nezjišťuje (multiplatformně to nejde spolehlivě), rozhoduje `SQLITE_FULL` → `ChybaIo(13)` a smazání `.tmp`.
- **Retence snímků:** [Q6].
- **Test bez skutečné v2:** `ZalozeniDb(verze = 2, migrace = { d, _, _ -> d.exec("CREATE TABLE test_v2 (x INTEGER)") })` na všech platformách (Android helper dostane verzi 2 → `onUpgrade`). Selhávající migrace → rollback. Zbytek `.tmp` → snímek vznikne znovu. Existující snímek se nepřepíše. Nečitelné umístění snímku (fake `cestaProSqlite` do neexistujícího adresáře) → `ChybaIo`, bez migrace. Snímek jde otevřít jako v1 se stejnou `instalace`.
- **Do zmrazení v1 (R12)** `.sqm` nevznikají a migrační cesta na zařízení zatím neběží. Ověřuje ji jen test.

---

## 8. Klon a restart řady (krok 7, fake `ZarizeniTrezor`)

### 8.1 Rozhodovací tabulka

Vstupy:

- značka z kroku 1a;
- `db_info.instalace`;
- `zalozeno` (DB vznikla v tomto otevření);
- `pokladna` (label `Konfigurace.pokladna`, nakonfigurováno ano/ne);
- aktivní certifikát (label `Certifikat.aktivni`) a `trezor.existujeAlias(alias)`;
- `trezor.podporujeStavRady`, `posledniStavRady`, `CiselnaRada.posledniVRade(rok, z)`.

| # | Prostředí | Značka | Další podmínka | Závěr | Zápis (jen `udalost` a trezor) |
|---|---|---|---|---|---|
| 1 | obě | `Nedostupny(−25308)` | – | krok 1: `NedostupnaDoOdemceni` | – |
| 2 | PG | cokoli jiného | – | bez dialogu **[D]** (Z = 0 beze změny, kolize řady v PG nevadí) | `Chybi` → zapsat značku |
| 3 | PROD | `Nedostupny(jiný)` | – | detekci přeskočit, upozornění `TrezorNedostupny` | `TREZOR_NEDOSTUPNY(kod, operace=znacka)` |
| 4 | PROD | `Nalezeno` = instalace | – | OK → restart (8.2) | – |
| 5 | PROD | `Nalezeno` ≠ instalace | – | `JINA_INSTALACE` | – |
| 6 | PROD | `Chybi` | `zalozeno` | nová DB | zapsat značku; `false` → `ZnackaNezapsana` |
| 7 | PROD | `Chybi` | `pokladna` nenakonfigurována | bez dialogu [Q5 A] | zapsat značku, `TREZOR_ZNACKA_OBNOVENA(duvod=bezKonfigurace)` |
| 8 | PROD | `Chybi` | alias aktivního certifikátu `Nalezeno(true)` | úložiště klíčů neporušené **[R]** | zapsat značku, `TREZOR_ZNACKA_OBNOVENA(duvod=alias)` |
| 9 | PROD | `Chybi` | alias `Nalezeno(false)` nebo žádný aktivní certifikát | `ZNACKA_CHYBI` **[R]** | – |
| 10 | PROD | `Chybi` | `existujeAlias` → `Nedostupny` | přeskočit | `TREZOR_NEDOSTUPNY(operace=alias)` |

Zápis značky, který vrátí `false`, nemění závěr. Další otevření skončí znovu v řádku 7, 8 nebo 9. U řádku 6 se tomu zabrání pravidlem 7 (do konfigurace pokladny), po ní je falešný dialog možný. Ten řeší volba „původní telefon“ (riziko R6).

### 8.2 Restart řady (jen PROD a `podporujeStavRady`, jen pokud krok 8.1 neskončil v řádku 3 nebo 10) [R]

| `posledniStavRady` | DB `posledniVRade(s.rok, s.z)` | Závěr |
|---|---|---|
| `Nalezeno(s)` | chybí, nebo `< s.posledni` | `RESTART_RADY` (rok, z, vTrezoru, vDb) |
| `Nalezeno(s)` | `≥ s.posledni` | OK (DB je napřed, zápis do trezoru po prodeji selhal: neopravuje se, zapíše PR 5) |
| `Chybi` | – | OK |
| `Nedostupny(k)` | – | přeskočit, `TREZOR_NEDOSTUPNY(operace=stavRady)` |

Android (`podporujeStavRady = false`): restart se nedetekuje, řeší ho onboarding **[R]**. `rozhodnutiZarizeni` = sjednocení důvodů z 8.1 a 8.2, nebo `null`.

### 8.3 Potlačení opakovaného hlášení [R + D]

`situace` = prvních 16 hex `Sha256("v1|<důvody seřazeně>|<značka|CHYBI>|<instalace>|<rok>|<z>|<vTrezoru>")` (`eet` `Sha256`, bez UUID v auditu). Když poslední `udalost(ROZHODNUTI_ZARIZENI)` (label `posledniTypu`) má `situace=<stejná>`, je `rozhodnutiZarizeni = null`.

`potvrdPuvodniTelefon(r)` [Q4 A]:

1. `require(RESTART_RADY !in r.duvody)` ([Q7]);
2. `zapis { udalost(ROZHODNUTI_ZARIZENI, "volba=PUVODNI;situace=…") }`;
3. `trezor.ulozZnackuInstalace(prostredi, instalace)`;
4. `rozhodnutiZarizeni = null`.

Selhání kroku 3 nevadí, stejná situace se znovu nehlásí. Data (`pokladna`, řada) se nemění.

**Audit [D]:** detekce sama `KLON_INSTALACE` ani `RESTART_RADY` nezapisuje. Tyto typy zapíše až volba „nové Z“ (PR 5). `TREZOR_NEDOSTUPNY` se zapíše nejvýš jednou za 24 h na kombinaci (kód, operace) (`posledniTypu`), aby BG tasky nezahltily audit, který je jen pro připis.

---

## 9. Obnova po pádu (krok 8) [R]

Jedna `zapisovaTransakce` (T8):

```text
bezici = vsechnyBezici()                                   // (id, trzba_id)
for (b in bezici) udalost.zapsat(ted, PRERUSENY_POKUS, "pokus=${b.id};trzba=${b.trzbaId}")
check(prerusitBezici(ted) == bezici.size)                  // v téže transakci
if (bezici.isNotEmpty()) upozorneni += PrerusenePokusy(bezici.size)
otevrenaRezervace()?.let { upozorneni += NedokoncenaQr(…) } // nejvýš jedna (cislo_jedna_rezervace)
```

Nové labely přesně podle `16` kap. 4.3 a 4.5, bez konfliktních klauzulí, částečné indexy s literálem (S4):

```sql
-- Pokus.sq – docs/16 kap. 3.5 krok 8, T8
vsechnyBezici:
SELECT id, trzba_id FROM pokus_odeslani WHERE stav = 'PROBIHA' ORDER BY id;

prerusitBezici:
UPDATE pokus_odeslani SET stav = 'PRERUSENO', ukonceno = :ukonceno WHERE stav = 'PROBIHA';

-- CiselnaRada.sq – nedokončená QR (LEFT JOIN: číslo bez rezervace se nahlásí také, i když T2 je jedna transakce)
otevrenaRezervace:
SELECT c.porad_cis, c.pridelen, r.castka_qr, r.celkem
FROM cislo_dokladu c LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.stav = 'REZERVOVANO';

-- CiselnaRada.sq – restart řady (stejný label použije PR 5 při přidělení)
posledniVRade:
SELECT posledni FROM ciselna_rada WHERE rok = :rok AND zarizeni = :zarizeni;

-- Udalost.sq
posledniTypu:
SELECT id, cas, detail FROM udalost WHERE typ = :typ ORDER BY id DESC LIMIT 1;

-- Certifikat.sq
aktivni:
SELECT id, alias FROM certifikat WHERE aktivni = 1;

-- Konfigurace.sq
pokladna:
SELECT eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms, zmeneno FROM pokladna WHERE id = 1;

-- Konfigurace.sq – značka kontroly po migraci (R5, kap. 13); zápis stávajícím upsertem ulozitNastaveni
nastaveni:
SELECT hodnota FROM nastaveni WHERE klic = :klic;
```

- `prerusitBezici` projde triggery: `pokus_konecny` se týká jen `old.stav ≠ PROBIHA`, hlavička se nemění, CHECK `PRERUSENO` → `duvod IS NULL`.
- `vsechnyBezici` [D] místo `bezi` z `16` kap. 4.5: `bezi` patří frontě (PR 6, „běží pokus pro tržbu?“).
- Schéma (DDL) se v 2b **nemění**. `1.db` zůstává, `TypUdalosti` beze změny, kromě [Q1 A], kde přibude typ `POSKOZENI_NEPOTVRZENO` (v1 není zmrazená, R12; přegenerovat `1.db`).

---

## 10. D2 = B1: kontrola pragmat v zápisové transakci [R]

```kotlin
internal class ZapisDb(
    private val d: SqlDriver, private val db: PokladnaDb,
    private val obnovPragmy: (SqlDriver) -> Unit,              // DriverFactory.obnovPragmy
    private val brana: BranaDb,
    private val neshody: (SqlDriver) -> List<NeshodaPragmy> = PragmyDb::porovnejNaSpojeni,   // bez vlastní transakce; test hák
) {
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)        // 16 kap. 3.1
    suspend fun <T> zapis(blok: PokladnaDb.() -> T): T = withContext(dispatcher) { zapisovaTransakce(blok) }

    fun <T> zapisovaTransakce(blok: PokladnaDb.() -> T): T {
        brana.overOk()
        check(d.currentTransaction() == null) { "Vnořená zápisová transakce" }
        var posledni: List<NeshodaPragmy> = emptyList()
        repeat(2) { pokus ->
            val r = brana.hlidej {
                db.transactionWithResult {
                    val n = neshody(d)                           // na spojení, které zapisuje
                    if (n.isEmpty()) Hotovo(db.blok()) else Neshoda(n)   // při neshodě se nic nezapsalo
                }
            }
            when (r) {
                is Hotovo -> return r.hodnota
                is Neshoda -> { posledni = r.neshody; if (pokus == 0) obnovPragmy(d) }   // mimo transakci
            }
        }
        throw NeshodaPragmatZapisException(posledni)             // blokující chyba, zápis odmítnut
    }
}
```

- **Obnova pragmat mimo transakci:** `PRAGMA foreign_keys` uvnitř transakce nemá účinek. `obnovPragmy` je v `*DriverFactory.kt` (kontrola SQL nepovoluje `foreign_keys=`/`recursive_triggers=` jinde). Android: `writableDatabase.setForeignKeyConstraintsEnabled(true)` + `execSQL` pragmat (zápisová transakce i příkazy mimo ni jdou přes primární spojení, **ověřit na zařízení**). iOS: `PRAGMA …` mimo transakci (zapisovací spojení SQLiteru). JVM: spojení vzniká z `Properties`, obnova = provést pragmy (pro úplnost).
- **Co patří do 2b:** `ZapisDb`, `obnovPragmy` na třech platformách a testy. Přes `ZapisDb` jdou všechny zápisy 2b: kroky 7, 8 a `potvrdPuvodniTelefon`. Založení a migrace přes `ZapisDb` nejdou, běží v callbacku helperu nebo ve `SpravaVerze`. Pragmy se zpětně čtou hned po nich v `otevriDb` (krok 3). Neshoda tam vede na `NevhodnaPlatforma`, ale založení nebo migrace už mezitím proběhly. Přijato: DDL a `udalost` na `foreign_keys` nezávisí.
- **PR 5+:** každá služba zapisuje jen přes `core.zapis`. Mimo `ZapisDb` nesmí nikdo volat `transaction {}` nad `PokladnaDb` (review a případně detekt pravidlo).
- `NeshodaPragmatZapisException` nemění `zdravi`. Volající (PR 5) ji ukáže jako blokující chybu. `udalost` se nezapisuje (byl by to zápis při neshodě).

---

## 11. Testy

Společné testy (`commonTest`) běží na JVM, iOS simulátoru i Android zařízení (`:core:connectedAndroidDeviceTest`). Fake: `FakeTrezor` (programovatelné odpovědi, počítá zápisy, umí vracet `false`), `FakeHodiny`, `PoruchoveUpravy` (obal skutečných `UpravySouboruDb`, vyhodí výjimku při k-tém přesunu nebo zápisu příznaku), `PoruchovaTovarna` (vyhodí zadanou výjimku z `otevri`), `expect fun platformniSqliteVyjimka(kod)` v `TestPlatforma` (skutečné třídy: Android `SQLiteDatabaseCorruptException` …, JVM `org.sqlite.SQLiteException`, iOS SQLiter).

| Třída | Co ověřuje |
|---|---|
| `OtevreniPokladnyTest` | PG založí, značka zapsána; PROD `NEZAKLADAT` → `Chybi`, **žádný soubor nevznikl**; `ZALOZIT` → `Ok`; 0 B `.db` → `Chybi`; `Chybi.odlozene`; znovuotevření → tatáž instance; po `zavri()` nová instance a stará hází; `NesouladProstredi` (soubor PG zkopírovaný pod jméno PROD); `NesouladRezimu` ([Q2]); `db_info` smazané (trigger zrušen v testu) → `Poskozena`; adresář neexistuje → `ChybaIo`, nic nevzniklo |
| `DostupnostTest` | trezor −25308 → `NedostupnaDoOdemceni`, výpis adresáře i bajty beze změny, trezor nezapsán; `ChybaSouboruException(pristup)` při čtení hlavičky → iOS `NedostupnaDoOdemceni`, jinde `ChybaIo(3)`; nečitelný adresář; nikdy `Chybi` ani přejmenování |
| `MapovaniVyjimekTest` (čistý) | každý řádek kap. 4.1 pro `jeIos` true/false; žádný I/O kód → `Poskozena`; rozšířené kódy (267, 8458); obal příčiny (jako `CallbackException`); neznámá výjimka propaguje; `CancellationException` propaguje |
| `PlatformniKodyTest` | skutečná chyba: soubor s poškozenou stránkou → `sqliteKod` = 11; nesmysl s platnou délkou přes továrnu bez předkontroly → 26 nebo 11; DB v neexistujícím adresáři → 14 |
| `PoskozeniTest` (rozšíření `PoskozenaDbTest`) | každý `DuvodPoskozeni` a SQLITE_CORRUPT → `T`, `T-wal`, `T-shm` bajtově shodné s originály, příznak pryč, `.db` neexistuje, další otevření → `Chybi([T])`; **pád po 1., 2., 3. přesunu a po zápisu příznaku** → další otevření dokončí se stejným T; kolize (předem vytvořený T) → `T-2`; vadný obsah příznaku → nový T; **invariant „nic se nesmaže“**: multimnožina SHA-256 všech souborů adresáře před ⊆ po (kromě příznaku a `.tmp`) |
| `PoskozeniZaBehuTest` | `hlasPoskozeni` → příznak `ZJISTENO`, `zdravi = POSKOZENA`, driver zavřený, `zapis` hází, soubor nepřejmenovaný; idempotence (2× hlášení); další `otevri` podle [Q1]; Android: `onCorruption` → stejné (device test) |
| `KontrolaIntegrityTest` | po migraci synchronně (počítadlo), jinak na pozadí (`StandardTestDispatcher`); kontrola s výsledkem ≠ `ok` (test hák) → poškození za běhu; I/O při kontrole → `zdravi = OK`, bez příznaku; `zavri()` zruší kontrolu |
| `MigraceTest` | kap. 7: snímek + `udalost(MIGRACE)` + `Migrace` upozornění; selhání → `MigraceSelhala`, `user_version = 1`, snímek zůstal; zbytek `.tmp`; existující snímek nepřepsán; `VACUUM INTO` selže → `ChybaIo`, bez migrace; Android dvojí callback (O5) |
| `SoubehOtevreniTest` (JVM + common) | 2–8 souběžných `otevri` téhož prostředí → tatáž instance, továrna volána 1× (počítadlo); PG + PROD současně; `otevri` během `zavri()`; poškození za běhu × `otevri` |
| `KlonRestartTest` | všechny řádky 8.1 a 8.2 (fake trezor, `podporujeStavRady` true/false); PG bez dialogu; potlačení podle `situace`; `potvrdPuvodniTelefon` → audit + zápis trezoru; zápis trezoru `false` → stejná situace se znovu nehlásí; u `RESTART_RADY` odmítnuto; `TREZOR_NEDOSTUPNY` nejvýš 1× za 24 h; **žádná změna dat**: SHA-256 obsahu tabulek evidence a `pokladna` před = po (kromě `udalost`) |
| `ObnovaPoPaduTest` | 2 tržby s `PROBIHA` → `PRERUSENO`, 2× `PRERUSENY_POKUS`, další pokus má `prvni_zaslani = 0` (trigger); rezervace → `NedokoncenaQr`; bez běžících nic; vše proběhne před vrácením `Ok` |
| `ZapisovaTransakceTest` | neshoda jen napoprvé (hák) → `obnovPragmy` 1×, `blok` 1×; trvalá neshoda → výjimka, `blok` 0×, žádný řádek; vnořené volání → `IllegalStateException`; CORRUPT uvnitř → `hlasPoskozeni` |
| `AndroidLocaleTest` (`androidDeviceTest`) | [Q3 A]: `Locale.setDefault` jiný → znovuotevření → `android_metadata` přepsaná, zlatý seznam objektů beze změny, `quick_check = ok`; locale vrátit |
| `MereniKontrolyTest` (opt-in: JVM `-Dpokladna.mereni=1`, zařízení instrumentační argument) | roční vzorek (50 000 tržeb, 2 položky, 1,2 pokusu, varování; vkládání přes labely PR 2 v souladu s triggery) → doba `quick_check` a `integrity_check`, velikost DB; výsledek do `09` |

iOS ochranu dat (zamčený telefon) simulátor neumí. Pokrývají ji fake (`DostupnostTest`) a S-test na zařízení s PR 7 (`09`).

---

## 12. Commity, rozsah

| # | Commit | Obsah |
|---|---|---|
| 1 | `build(core): kotlinx-coroutines` | `commonMain` coroutines-core, `commonTest` coroutines-test (`bezpecak`) |
| 2 | `fix(core): typované chyby souborů` | `ChybaSouboruException`, oprava `SouboryDbIos.velikost` (nález 1), testy |
| 3 | `feat(core): API otevření a platformní rozhraní` | `PokladnaCore` (kostra), `OtevreniParametry`, výsledky, upozornění, `ZdraviDb`, `RozhodnutiZarizeni`, `Hodiny`, `Trezor`, `ZarizeniTrezor`, `UlozisteDb`, fake |
| 4 | `feat(core): mapování výjimek` | `sqliteKod` expect/actual, tabulka kap. 4, `MapovaniVyjimekTest`, `PlatformniKodyTest` |
| 5 | `feat(core): soubory DB – příznak, odložení, snímek` | `NazevSouboru`, `UpravySouboruDb` ×3 platformy, odložení s žurnálem, `PoskozeniTest` |
| 6 | `feat(core): OtevreniDb a registr` | kroky 1, 2, 6, mutex, `Chybi`, `Nesoulad*`, `SoubehOtevreniTest` |
| 7 | `feat(core): migrace se snímkem a quick_check` | `ZalozeniDb` parametrizovaná, `Snimkovac`, `KontrolaIntegrity`, značka R5 (label `Konfigurace.nastaveni`), `BranaDb`, Android `onCorruption`, zrušení `MigraceNepodporovanaException` |
| 8 | `feat(core): zápisová transakce (D2 = B1)` | `ZapisDb`, `obnovPragmy` ×3 |
| 9 | `feat(core): klon a restart řady proti fake trezoru` | labely `aktivni`, `pokladna`, `posledniVRade`, `posledniTypu`; `DetekceZarizeni`; `potvrdPuvodniTelefon` |
| 10 | `feat(core): obnova po pádu` | labely `vsechnyBezici`, `prerusitBezici`, `otevrenaRezervace` |
| 11 | `test(core): zařízení a měření` | `AndroidLocaleTest`, `MereniKontrolyTest` |

**Odhad:** produkční kód ≈ 1 100–1 500 řádků (z toho platformní ≈ 300), testy ≈ 1 600–2 000 řádků. Je to víc než PR 1. Commity jdou postupně, review jednou nad celým diffem (`15`). Dělení na dvě PR nedoporučuji: kroky 7–8 jsou malé a stojí na API z kroků 3–6.

**Agenti (`15`):** plný postup. `bezpecak` je povinný (ukládání dat, nová závislost), `kontrolor-eet` kvůli R22 ([Q2]) a duplicitě `porad_cis` ([Q7]). Na zařízení spustit `:core:connectedAndroidDeviceTest` aspoň na API 31 (SQLite 3.32) a na iOS simulátoru.

---

## 13. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Velký PR, hodně platformního chování | commity po vrstvách, testy na 3 platformách, review jednou na konci |
| R2 | Neověřené API: kód chyby v SQLiter, `SQLException.errorCode` v xerial, Android `obnovPragmy` na primárním spojení | `PlatformniKodyTest` a `ZapisovaTransakceTest` na všech platformách; záložní kód ze zprávy |
| R3 | `quick_check` nenajde vše (nesoulad indexu s tabulkou najde jen `integrity_check`) | runtime CORRUPT → příznak; [Q1 A] `integrity_check` po příznaku |
| R4 | Kontrola na pozadí × prodej | při selhání `zdravi = POSKOZENA` a zavření; tržby zůstanou v odloženém souboru (`16` N9) |
| R5 | Synchronní `quick_check` po migraci v BG tasku iOS přesáhne limit | bez opatření by migrace byla hotová a kontrola by se už nezopakovala. **[D]:** migrace v téže transakci zapíše do `nastaveni` klíč `kontrola_po_migraci = <na>` (`ulozitNastaveni`, upsert povolený v `Konfigurace.sq`). Po úspěšné kontrole se hodnota přepíše na `0`. Dokud není `0`, kontroluje se synchronně (čtení labelem `Konfigurace.nastaveni`, kap. 9) |
| R6 | Falešný dialog klonu po selhání zápisu značky (řádek 6 → 9 po konfiguraci) | volba „původní telefon“, potlačení `situace`; jen při selhání Keychain/KeyStore |
| R7 | Vnější zásah do adresáře (jiný proces, ruční kopie) | předpoklad jednoho procesu; kolize = `ChybaIo` + příznak, ruční zásah |
| R8 | Smlouva fake trezoru ≠ skutečný (PR 7) | smlouva v kap. 2.2; PR 7 spustí stejné testy `KlonRestartTest` proti skutečné implementaci (kontraktní testy) |
| R9 | Vývojové DB se starým tvarem v1 (před zmrazením) se otevřou bez chyby | pravidlo `16` kap. 8 (vývojové DB smazat); po zmrazení odpadá |
| R10 | Globální stav registru v testech | `vycistiProTesty()` v `@AfterTest`, testy registru jen v izolovaných třídách |
| R11 | Disk: snímky a odložené soubory se nemažou | [Q6]; velikosti v `MereniKontrolyTest` |

---

## 14. Otázky pro autora

**Q1 – Příznak poškození: kontrolovat, nebo rovnou odložit?** `16` kap. 3.5 krok 2 bere příznak jako jistou příčinu `Poskozena`, krok 4 ale chce po příznaku synchronní `quick_check` (rozpor). Falešně pozitivní odložení zastaví produkci a vyžádá ruční obnovu.

- **A (doporučeno):** příznak zapsaný za běhu (`stav=ZJISTENO`) → synchronní `integrity_check`. Projde → smazat příznak, `Ok` + `PoskozeniNepotvrzeno` + `udalost(POSKOZENI_NEPOTVRZENO)` (nový typ, v1 není zmrazená). Neprojde → odložit. Příznak odkládání (`ODKLADANI`) se jen dokončí.
- B: jakýkoli příznak → odložit bez kontroly (doslovně krok 2).
- C: jako A, ale jen `quick_check` (rychlejší, nenajde nesoulad indexů).

**Q2 – Kontrola `db_info.rezim` při otevření** (návrh `kontrolor-eet` doplnit do `16` kap. 3.5 krok 6). Soubor je pojmenovaný jen podle prostředí: `pokladna-playground.db` je v debug buildu `PLNY` a v release ve vývojářském režimu `JEN_OVERENI`. DB `PLNY` otevřená jako `JEN_OVERENI` by v release dovolila prodej na playgroundu (porušení R22).

- **A (doporučeno):** plná shoda, jinak `NesouladRezimu(vDb)` bez zápisu, fail-closed v obou směrech.
- B: odmítnout jen nebezpečný směr (v DB `PLNY`, čekáno `JEN_OVERENI`), opačný směr `Ok` s `rezim` z DB.
- C: bez kontroly, `PokladnaCore.rezim` = hodnota z DB a UI se jí přizpůsobí.
- D: samostatný soubor pro `JEN_OVERENI` (`pokladna-playground-overeni.db`), takže se režimy nemůžou potkat (mění `16` kap. 7 a `13` bod 3).

**Q3 – Android `android_metadata` při změně jazyka.** Framework při otevření po změně locale zapíše do DB (`DELETE` + `INSERT` + `REINDEX LOCALIZED`) dřív, než proběhne jakákoli naše kontrola (kap. 6.5). U skrytě poškozené DB je to zápis do poškozeného souboru.

- **A (doporučeno):** riziko výslovně přijmout (vzácné, odložení i tak data zachová), test na zařízení, zapsat do `16` kap. 11.
- B: když se locale změnilo (poslední locale v souboru vedle DB), nejdřív čtecí `quick_check` přes framework API `OPEN_READONLY | NO_LOCALIZED_COLLATORS` a teprve pak helper.
- C: vlastní `SqlDriver` nad framework `SQLiteOpenHelper.setOpenParams(NO_LOCALIZED_COLLATORS)` (API 28+) místo androidx helperu. Velký zásah do ověřeného Android driveru (`09` S7).

**Q4 – Kolik z řešení klonu a restartu patří do 2b?** Nabídka Z potřebuje `PragueTime.rok` (E8, plánováno s PR 5).

- **A (doporučeno):** 2b = detekce + `potvrdPuvodniTelefon()` (jen audit a trezor, bez změny dat). „Nové číslo zařízení“ a nabídka Z přijdou v PR 5.
- B: 2b jen detekce, obě volby v PR 5.
- C: vše v 2b včetně E8 a `zmenitZarizeni` (2b se zvětší o změnu `eet`).

**Q5 – Chybějící značka u DB bez konfigurace pokladny.** `16` kap. 6.6.1 hlásí `Chybi` + žádný certifikát jako klon. Po selhání zápisu značky u nové DB by to byl falešný dialog. Bez `pokladna` ale není zvolené Z, takže ke kolizi řady dojít nemůže.

- **A (doporučeno):** `Chybi` + `pokladna` nenakonfigurována → značku zapsat bez dialogu, `TREZOR_ZNACKA_OBNOVENA(duvod=bezKonfigurace)`.
- B: dialog podle `16` beze změny.

**Q6 – Retence snímků před migrací.** Snímek = plná kopie DB při každé změně schématu. Smazání snímku není ztráta evidence (data jsou v migrované DB), ale zmenší možnosti návratu.

- **A (doporučeno):** v 2b nemazat nikdy, retenci rozhodnout s první skutečnou migrací po zmrazení v1.
- B: ponechat 2 poslední, starší smazat po úspěšné migraci a kontrole.
- C: mazat snímky starší než 90 dní po úspěšné kontrole.

**Q7 – „Toto je původní telefon“ u restartu řady.** Pokračovat od `posledni` z DB, když trezor zná vyšší číslo pro stejné `(rok, Z)`, znamená znovu použít čísla, která už FS mohl dostat. Vznikla by duplicitní `porad_cis` s jinými Daty, a FS páruje duplicity podle `porad_cis` (`00` bod 4).

- **A (doporučeno):** u `RESTART_RADY` volbu „původní telefon“ nenabízet. Řešení rozhodne PR 5: „nové Z“, nebo posun řady na `posledni(trezor)` s mezerou evidovanou jako propadlá čísla. Do `16` kap. 13 přidat O13.
- B: ponechat podle `16` kap. 6.6.1 (riziko duplicity nese uživatel).

---

## 15. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Soubor | Změna |
|---|---|
| `docs/16` kap. 0 | nová položka v3.6: PR 2b (odkaz na `22`), rozhodnutí Q1–Q7 |
| `docs/16` kap. 3.3 | minimální `PokladnaCore` (vlastnosti PR 5+ aditivně), `zavri()`, `potvrdPuvodniTelefon` ([Q4]); `OtevreniParametry`, `Zalozeni`, `UlozisteDb`; `Chybi(odlozene)`, `Poskozena(…, odlozeniDokonceno)`, `MigraceSelhala`, `NesouladRezimu` ([Q2]); `ZdraviDb.ZAVRENA`; `UpozorneniPriOtevreni`; `RezimDb` a `NeshodaPragmy` veřejné |
| `docs/16` kap. 3.4 | smlouva `ZarizeniTrezor` (nahrazení značky, více aliasů, konstanta −25308) |
| `docs/16` kap. 3.5 | skutečné pořadí kroků (kap. 3.1); krok 1 odkaz na tabulku `22` kap. 4 (bez errno mezi kódy SQLite); krok 2 příznak jako žurnál a [Q1]; `db_info` chybí = `Poskozena`; 0 B = `Chybi`; krok 4 synchronně po migraci, ochrana R5; krok 6 kontrola režimu ([Q2]); krok 7 tabulka `22` kap. 8 |
| `docs/16` kap. 3.1, 5.6 | `kotlinx-coroutines-core` v `core` od 2b; předpoklad jednoho procesu, registr instancí |
| `docs/16` kap. 4.5 | labely 2b: `vsechnyBezici`, `prerusitBezici`, `otevrenaRezervace`, `posledniVRade`, `posledniTypu`, `Certifikat.aktivni`, `Konfigurace.pokladna`, `Konfigurace.nastaveni` (klíč `kontrola_po_migraci`); `TypUdalosti` + `POSKOZENI_NEPOTVRZENO` při [Q1 A] |
| `docs/16` kap. 6.6.1 | řádky PG bez dialogu, `Chybi` + bez konfigurace ([Q5]), `situace` jako otisk, audit při detekci jen `TREZOR_*`, u restartu bez volby „původní telefon“ ([Q7]); nové O13 v kap. 13 |
| `docs/16` kap. 8 | snímek přes `.tmp` + přejmenování, `N` = verze před migrací, retence ([Q6]), `MigraceSelhala` |
| `docs/16` kap. 9 | řádky „Otevření DB“ a „Klon a restart“ doplnit odkazem na `22` kap. 11 |
| `docs/16` kap. 11 | hrozba: zápis `android_metadata` před kontrolou ([Q3]); zbytková rizika R5–R7 |
| `docs/12` ř. 32 | odkaz na návrh `22`; po merge odškrtnout s výsledky testů (JVM, iOS, Android API 31 a 35) |
| `docs/09` | výsledky `MereniKontrolyTest` (doba `quick_check`/`integrity_check`, velikost ročního vzorku), `AndroidLocaleTest` |
| `docs/11` | příkaz měření: `tools/claude/gradle.sh :core:jvmTest --tests '*MereniKontroly*' -Dpokladna.mereni=1` (přesný tvar podle implementace) |
| `docs/00` | řádek `22-navrh-core-otevreni.md` |
| `CLAUDE.md` | sekce Dokumenty: `22` návrh otevření DB (PR 2b). Jiné změny ne (pravidla EET ani rozhodnutí se nemění; [Q2 D] by měnil `13` bod 3) |
| `docs/13` | beze změny (kromě [Q2 D]) |
| `docs/17` | beze změny |
| kód (komentáře) | odkazy „PR 2b“ v `AndroidDriverFactory`, `DriverFactory`, `ParametryDb`, `PredkontrolaDb`, `Vyjimky`, `PoskozenaDbTest` nahradit skutečným stavem (kap. 1) |

---

## Odkazy

- `CLAUDE.md`; `13` body 3, 6, 7, 12; `15` (postup, agenti)
- `16` kap. 0.0a (D2 = B1), 2, 3.1–3.5, 4.3, 4.5, 5.4 (T8), 5.6, 6.6.1, 7, 8, 9, 11, 12, 13 (O9–O12)
- Kód: `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/db/{DriverFactory,PredkontrolaDb,Vyjimky,ParametryDb,PragmyDb,SpravaSchematu,Adaptery}.kt`, `core/src/{androidMain,iosMain,jvmMain}/…/*DriverFactory.kt`, `core/src/commonMain/sqldelight/…/{DbInfo,Udalost,Pokus,CiselnaRada,Certifikat,Konfigurace}.sq`, testy `OtevreniDbTest`, `PoskozenaDbTest`, `PredkontrolaDbTest`, `FailClosedTest`, `JvmOtevreniDbTest`, `IosOtevreniDbTest`, `TestPlatforma*`
- AOSP `frameworks/base/core/java/android/database/sqlite/SQLiteConnection.java` (`open`, `setLocaleFromConfiguration`, `checkDatabaseWiped`)
- SQLite: result codes (`rescode.html`), `PRAGMA quick_check`/`integrity_check`, `VACUUM INTO`
