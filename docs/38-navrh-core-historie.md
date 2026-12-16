# 38 – Návrh: historie, hromadné zařazení a transactionId v `core` (C2)

**Verze 1 – 16. 12. 2026.** Realizuje `36` [REQ 8], [REQ 17] a [REQ 19] (kap. 2.3, 4.3, 10.1). Vratka bez vazby
([REQ 23]) je další PR (C3). Schéma beze změny DDL: jen nové dotazy `.sq` (čtení a jeden `UPDATE`), bez migrace.

## 1. Rozsah

| REQ | Co | Kde |
|---|---|---|
| 17 | `PokladnaCore.historie`: `seznam(filtr, kurzor, limit)`, `detail(id)`, signál `zmeny` | nový balík `core/historie` |
| 19 | `EetFronta.znovuZaraditVse()` (R29) s jedním auditem | `fronta` |
| 8 | `transactionId` u `StavEetTrzby.Ceka` a `Odmitnuta` (poslední ukončený pokus) | `fronta` |

`PokladnaCore.kt` dostane jen vlastnost `historie` (detekt `LargeClass`); logika je v `HistorieDb`.

## 2. API

```kotlin
interface Historie {
    /**
     * Signál změny (první hodnota hned) tabulek `trzba`, `pokus_odeslani` a `udalost`: nová tržba/storno, každý
     * pokus a jeho výsledek, potvrzení, odmítnutí, `znovuZaradit`/`znovuZaraditVse` i `uvolnitBlokaci` (zapisuje
     * jen audit do `udalost`). UI po něm znovu načte seznam; hodnoty jsou sloučené (conflate).
     */
    val zmeny: Flow<Unit>
    suspend fun seznam(filtr: FiltrHistorie = FiltrHistorie(), kurzor: KurzorHistorie? = null,
                       limit: Int = VYCHOZI_LIMIT): HistorieVysledek<StrankaHistorie>
    suspend fun detail(id: TrzbaId): HistorieVysledek<DetailTrzby>
}
data class FiltrHistorie(val stav: FiltrStavu = FiltrStavu.VSE, val typ: TypTrzby? = null,
                         val od: Long? = null, val doExkl: Long? = null)        // období podle dat_trzby [od, doExkl)
enum class FiltrStavu { VSE, CEKA, ODMITNUTO, PRIJATO }
class KurzorHistorie internal constructor(internal val datTrzby: Long, internal val id: Long) // neprůhledný
data class StrankaHistorie(val polozky: List<RadekHistorie>, val dalsi: KurzorHistorie?)
data class RadekHistorie(val id: TrzbaId, val poradCis: String,
    val cas: Long,                              // = dat_trzby (s od epochy), ne čas vložení
    val celkem: Halere,                         // storno záporně
    val typ: TypTrzby, val hotove: Halere, val bezhotovostne: Halere, val zpusob: ZpusobPlatby,
    val stavEet: StavEet, val bezVazby: Boolean,
    val lhuta: Lhuta?,                          // R7 [F5] u CEKA a ODMITNUTA (tedRef jako fronta), u POTVRZENA null
    val vBudoucnosti: Boolean)                  // dat_trzby > tedRef + 300 s (jen nepotvrzené; i v lhuta = VAROVANI_24H)
enum class ZpusobPlatby { HOTOVE, BEZHOTOVOSTNE, KOMBINOVANA }   // u storna BEZHOTOVOSTNE = vráceno převodem
data class DetailTrzby(val radek: RadekHistorie, val prostredi: EetEnvironment,
    val polozky: List<PolozkaDetailu>,          // prázdné = prodej částkou
    val zbytekKStornu: Halere?,                 // jen PRODEJ: celkem + součet storen (jako trigger trzba_storno)
    val storna: List<RadekHistorie>,            // u prodeje: storna s vazbou i převedená podle N11
    val puvodni: RadekHistorie?,                // u storna s vazbou
    val duvodBezVazby: DuvodBezVazby?, val puvodniPoradCis: String?,
    val stavEet: StavEetTrzby,                  // snímek; živě dál `fronta.stavTrzby(id)`
    val pokusy: List<PokusDetailu>)
data class PolozkaDetailu(val nazev: String, val mnozstviTisicin: Long, val cenaJednotkova: Halere,
                          val cenaCelkem: Halere)
data class PokusDetailu(val id: Long, val datOdesl: Long, val ukonceno: Long?, val stav: StavPokusu,
    val duvod: DuvodPokusu?, val kod: Int?, val prvniZaslani: Boolean, val spoustec: Spoustec,
    val transactionId: String?, val zpravaFs: String?, val varovani: List<VarovaniFs>)
// Ok; NeniTrzba (detail neexistujícího id); DbNedostupna = zdraví DB ≠ OK (UI: „Zkusit znovu“);
// Zavreno = DB zavřená (`PokladnaCore.zavri`, výměna DB při obnově/klonu) – opakování nepomůže, UI čeká na nové
// otevření (nová instance core); Chyba = neočekávaná výjimka, jen simpleName (UI: „Zkusit znovu“).
sealed interface HistorieVysledek<out T> {
    data class Ok<T>(val hodnota: T); data object NeniTrzba; data class DbNedostupna(val zdravi: ZdraviDb)
    data object Zavreno; data class Chyba(val typ: String)
}

// EetFronta
suspend fun znovuZaraditVse(): HromadnyZasah
data class HromadnyZasah(val pocet: Int, val vysledek: ZasahVysledek)   // NeniCo ⇒ pocet = 0
```

## 3. Pravidla

- **Potvrzením je POK** (EET 2.0 nemá FIK ani BKP/PKP). POK je jen ve `StavEetTrzby.Potvrzena` (`toString` bez POK,
  bz 11); `PokusDetailu` ho nenese. `zpravaFs` (text FS, nedůvěryhodný – v UI jen prostý text, bz 7) jen u
  `ODMITNUTO` a `DOCASNA_CHYBA`; u ostatních stavů je `text` lokální (výjimka) a do API nejde.
- **Položky:** prázdné `polozky` u prodeje = „prodej částkou“ (bez položek); u storna = storno částkou.
- **Řazení** od nejnovější `(dat_trzby, id) DESC` (index `trzba_cas`), kurzor = poslední řádek stránky; `limit` 1–200.
  Filtr `CEKA`/`ODMITNUTO`/`PRIJATO` = `stav_eet` `CEKA`/`ODMITNUTA`/`POTVRZENA`; `typ` `PRODEJ`/`STORNO`.
- **Čtení** jako `UzaverkyDb.cti` (zápisový dispatcher, brána, hlídání); nic se nezapisuje. `JEN_OVERENI` čte
  (prázdná DB). Chyba čtení ≠ „žádné tržby“ (typovaný výsledek).
- **`znovuZaraditVse`** (R29, `36` kap. 4.3): v jedné zápisové transakci `do` = max `id` tržby `ODMITNUTA`
  (žádná → `NeniCo`, bez auditu), audit `ZASAH_ODMITNUTA "vse;do=<do>;pokus=<maxId pokusu>"`, pak
  `UPDATE … SET stav_eet = 'CEKA', dalsi_pokus_po = NULL WHERE stav_eet = 'ODMITNUTA' AND id <= :do` (trigger
  `trzba_znovu_audit` už formát `vse;do=` ověřuje). Pak `RUCNE`, nečeká na odeslání. Data (`data_xml`) se nemění;
  opakování = nové `uuid_zpravy`, `prvni_zaslani=false` (beze změny fronty). Opakovaný kód 2, 3, 7 nebo
  `FAULT_CLIENT` 2× po sobě → `SYSTEMOVA` (R29) – viditelná ve `stav.blokace`, uvolnitelná `uvolnitBlokaci`.
- **`transactionId`** = `X-Global-Transaction-Id` posledního ukončeného pokusu (B-3, pro podporu); `null`, není-li.

## 4. Testy

`HistorieTest` (řazení, stránkování, filtry, záporné storno, způsob platby, detail prodeje s položkami a stornem,
`zbytekKStornu`, `puvodni`, pokusy s kódem/varováním/`transactionId`/`zpravaFs`, `NeniTrzba`, `lhuta` 24/48 h
a `vBudoucnosti`, `zmeny` po prodeji, po pokusu (potvrzení i odmítnutí), po `znovuZaradit`/`znovuZaraditVse`
a po `uvolnitBlokaci`, `Zavreno` po zavření), `ZnovuZaraditVseTest` (`NeniCo`, audit a počet, data beze změny, opakovaný kód
→ `SYSTEMOVA` viditelná a uvolnitelná, `Zavreno`), `transactionId` v `Ceka`/`Odmitnuta`.

## 5. Dopady

- `shared` `FakeFronta` (commonTest) dostane `znovuZaraditVse` už v C2 (jinak by `:shared` testy nešly přeložit);
  UI session (U3) na to navazuje.
- UI filtr „Storna“ = `FiltrHistorie(typ = STORNO)`.
- `16` kap. 3 (přehled rozhraní: `znovuZaraditVse(): Int`) a `36` kap. 10.1 (REQ 8, 17, 19 hotovo) – mění řídicí
  session / dokumentarista.
