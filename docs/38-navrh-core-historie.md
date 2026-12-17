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
  Nedůvěryhodný text FS (jen délka ≤ 64) – v UI jen prostý text.
- **Výkon seznamu:** filtry a kurzor bez nullable podmínek (zarážky `Long.MIN_VALUE`/`MAX_VALUE`), `CEKA` a `ODMITNUTO`
  samostatnými dotazy s literálem stavu (částečné indexy `trzba_fronta`, `trzba_odmitnute`, S4) – čtení běží na
  zápisovém dispečeru po každém signálu `zmeny`, plný průchod tabulkou by brzdil prodej (oponent C2).
- **Zrušení volajícího:** po commitu zásahu (`znovuZaradit`, `znovuZaraditVse`) se `RUCNE` a přepočet stavu zařadí
  i při zrušení korutiny UI (`NonCancellable`); chyba až po commitu vrací `HromadnyZasah(pocet, Chyba)` se skutečným
  počtem.
- **Rozhodnutí C2-1 (TOCTOU hromadného zařazení, oponent 6, kontrolor N1) – přijato, A:** `do` a řez pokusů se berou
  v okamžiku potvrzení, ne ze snímku dialogu; tržba odmítnutá mezi zobrazením dialogu a potvrzením se zařadí také.
  Dopad na EET žádný (stejná Data, R29 chrání `SYSTEMOVA`); stejně funguje jednotlivý `znovuZaradit`. UI po zásahu
  zobrazí skutečný `HromadnyZasah.pocet`, ne počet z dialogu. Varianta B (parametr `doId` ze snímku) by vyžadovala
  i řez pokusů ze snímku a nový výsledek při nesouladu – nepřiměřené.
- **`zmeny` po zavření DB** skončí (sleduje `zdravi` = `ZAVRENA`); po výměně DB (obnova, klon) se UI přihlásí
  k nové instanci core.

## 4. Testy

`HistorieTest` (řazení, stránkování, filtry, záporné storno, způsob platby, detail prodeje s položkami a stornem,
`zbytekKStornu`, `puvodni`, pokusy s kódem/varováním/`transactionId`/`zpravaFs`, `NeniTrzba`, `lhuta` 24/48 h
a `vBudoucnosti`, `zmeny` po prodeji, po pokusu (potvrzení i odmítnutí), po `znovuZaradit`/`znovuZaraditVse`
a po `uvolnitBlokaci`, `zmeny` skončí po zavření, `Zavreno` po zavření, `DbNedostupna`, řazení při hodinách
posunutých zpět, filtr + kurzor), `ZnovuZaraditVseTest` (`NeniCo`, audit a počet, data beze změny, opakovaný kód
→ `SYSTEMOVA` viditelná a uvolnitelná, při blokaci `CERTIFIKAT_ODMITNUT` se nic neodešle a kód 4 zůstane `CEKA`,
`Zavreno`), `transactionId` v `Ceka`/`Odmitnuta` (i když poslední pokus `PROBIHA`).

## 5. Dopady

- `shared` `FakeFronta` (commonTest) dostane `znovuZaraditVse` už v C2 (jinak by `:shared` testy nešly přeložit);
  UI session (U3) na to navazuje.
- UI filtr „Storna“ = `FiltrHistorie(typ = STORNO)`.
- `16` kap. 3 (přehled rozhraní: `znovuZaraditVse(): Int` → `HromadnyZasah`) a `36` kap. 10.1 (REQ 8, 17, 19
  hotovo) – mění řídicí session / dokumentarista. `17` (oblast „2, 3, 6, 7“) může odkázat na hromadné zařazení (R29,
  kap. 3 zde).
- **K zapsání, mimo C2 (kontrolor-eet, starší stav):** párování N11 podle `puvodni_porad_cis` (`trzba_storno`,
  `sumaStoren`, `historieStorna`) nebere ohled na `duvod_bez_vazby`. Vratka `JINE_ZARIZENI` s cizím 10místným číslem,
  které se později shoduje s vlastním číslem prodeje, by se započetla do jeho zbytku (konzervativně – zbytek jen
  sníží, dvojí vratku nepovolí). Případná oprava (párovat jen `PRODEJ_NEDOSTUPNY`) mění trigger, `sumaStoren`
  i `historieStorna` najednou – posoudit v C3 (vratka bez vazby). **C3: ponecháno** (kap. 6.4).
- **C3 – pro dokumentaristu/řídicí session:** `16` kap. 13 O10 („nad limitem potvrzení / PIN a `udalost`“) doplnit
  o rozhodnutí autora 16. 12. 2026 (limit jen dialog v UI, nastavitelná částka, výchozí 1 000 Kč, core bez limitu
  a bez `udalost`); `16` ř. ~466 třída znaků `[0-9a-zA-Z.,:;/#-_ ]` → `[0-9a-zA-Z.,:;/#_ -]` (komentáře v `Trzba.sq`
  opraveny v C3); `25` kap. 5.5 a `17` kap. 7 – vratka bez vazby má API `ProdejService.vratkaBezVazby` (kap. 6).

## 6. C3 – vratka bez vazby ([REQ 23], samostatný PR nad C2)

Realizuje `36` [REQ 23] a [Q 8] A (podmínka ostrého provozu), `16` kap. 13 O10, `17` kap. 7. Schéma beze změny
(sloupce `duvod_bez_vazby`, `puvodni_porad_cis` a trigger `trzba_storno` už jsou). `PokladnaCore.kt` se nemění.

### 6.1 API (`ProdejService`)

Varianta **samostatná funkce** (jednodušší než `storno(puvodni: TrzbaId?, …)`: storno s vazbou zůstává beze změny,
žádný nullable parametr s větvením výsledků):

```kotlin
/**
 * Vratka bez vazby (O10): storno, jehož prodej v této DB není – prodej z jiného zařízení ([DuvodBezVazby.JINE_ZARIZENI])
 * nebo ze smazaného roku / jiné DB ([DuvodBezVazby.PRODEJ_NEDOSTUPNY]). Záporná tržba v téže číselné řadě (účel
 * STORNO), okamžitý první pokus. [puvodniPoradCis] nepovinné: u PRODEJ_NEDOSTUPNY 10 číslic, u JINE_ZARIZENI
 * porad_cis podle XSD (1–25 znaků [0-9a-zA-Z.,:;/#_ -]). Limit částky core nemá (jen měkké varování v UI).
 */
suspend fun vratkaBezVazby(
    castka: Halere,
    zpusob: ZpusobVraceni,
    duvod: DuvodBezVazby,
    puvodniPoradCis: String? = null,
    polozky: List<NovaPolozka> = emptyList(),
    doplnek: Doplnek? = null,
): ProdejVysledek<NovaTrzba>
```

### 6.2 Pravidla

- **Stejné kontroly jako prodej a storno** (sdílená cesta `transakce` → `prideleni(UcelCisla.STORNO, …)` →
  `poPrideleni`): čas (`NeverohodnyCas`), zařízení (`ZarizeniNeovereno`), brána B-2 (`ProstrediNepovoleno`), restart
  řady (`RestartRady`), `JenOvereni`, `RadaVycerpana`, `Nenakonfigurovano`, `NeplatnaData`, `DbNedostupna`/`Chyba`;
  po commitu `poVznikuTrzby` (okamžitý první pokus). Žádná vlastní kopie kontrol – jen jiná `kontrola` a `Castky`.
- **Vstup** (před transakcí, číslo se nespotřebuje): `castka` jako storno (`CastkaMimoRozsah`), položky a doplněk
  jako storno (doplněk jen `Zaokrouhleni` u `HOTOVE`); `puvodniPoradCis` formát podle důvodu jako trigger
  `trzba_storno` → nová `ChybaVstupu.PuvodniCislo` (prázdný řetězec = chyba, ne `null`).
- **V transakci** (`kontrola` po `predProdejem`): k číslu `puvodniPoradCis` je prodej (tržba `PRODEJ` s tímto číslem,
  nebo propadlé QR zaevidované po restartu řady pod novým číslem – audit `QR_PO_RESTARTU 'porad=<nové>;puvodni=<P>'`)
  → `StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, prodej = id tržby)` – UI otevře Detail a nabídne storno s vazbou
  a zbytkem; jiné číslo této DB (`trzba` nebo `cislo_dokladu`) → `CISLO_TETO_POKLADNY`. Trigger to hlídá taky
  (fail-closed), ale typovaný výsledek je pro UI.
- **Zápis:** `typ = STORNO`, `celk_trzba = −castka`, rozpad podle `zpusob` (HOTOVE → `castka_hotove`, PREVOD →
  `castka_qr`), `puvodni_trzba_id = NULL`, `duvod_bez_vazby = duvod`, `puvodni_porad_cis` dle vstupu. Data zprávy
  stejná jako u storna (bez vazby u FS, `17` kap. 7). Varování `PuvodniOdmitnuta` se neuplatní.
- **Limit** jen v UI (rozhodnutí autora 16. 12. 2026: dialog nad nastavitelnou částkou, výchozí 1 000 Kč); core limit
  ani audit `udalost` nemá – odchylka od `16` kap. 13 O10 („potvrzení / PIN a `udalost`“) podle tohoto rozhodnutí.
- Uzávěrka a export už vratky bez vazby počítají (`vratky_bez_vazby`); historie je ukáže (`bezVazby`, detail
  `duvodBezVazby`, `puvodniPoradCis`).

### 6.3 Testy (`VratkaBezVazbyTest`)

Ok pro oba důvody a oba způsoby (DB: typ, částky, `duvod_bez_vazby`, `puvodni_porad_cis`, číslo v téže řadě za
prodejem, `ucel = STORNO`, `data_xml` se záporným `celk_trzba`), okamžitý první pokus (fake FS: pokus `PRODEJ`,
`prvni_zaslani = 1`, potvrzení); `PuvodniCislo` (špatný formát pro každý důvod, číslo se nespotřebuje);
`PRODEJ_V_POKLADNE` (číslo vlastního prodeje i vlastního propadlého čísla); každá chybová větev kontrol
(`NeverohodnyCas`, `ZarizeniNeovereno`, B-2 `ProstrediNepovoleno` v PRODUKCI, `RestartRady`, `JenOvereni`) = nic se
nezměnilo (žádné číslo, tržba ani pokus); položky a doplněk (`Zaokrouhleni` u PREVOD odmítnut); historie: řádek
`bezVazby = true`, detail s důvodem a číslem; uzávěrka `vratky_bez_vazby`. `QrPoRestartuTest`: propadlé QR číslo
zaevidované pod novým → `PRODEJ_V_POKLADNE` s tržbou nového čísla, storno s vazbou a zbytkem; odmítnutá
i nevyřízená QR po restartu (bez tržby) → `CISLO_TETO_POKLADNY`.

### 6.4 Ponecháno

- Párování N11 bez ohledu na důvod (kap. 5): oprava = změna triggeru (migrace schématu) kvůli okrajovému a
  konzervativnímu jevu; nepřiměřené.
- `VRATNY_OBAL` (O10) až s UI pro vratné obaly.
- **Rozhodnutí C3-1 (po review, oponent [STŘEDNÍ], kontrolor-eet [NÍZKÉ]) – typované odmítnutí budoucího čísla:**
  10místné `puvodniPoradCis` s vlastním prefixem `RRZ` (aktuální rok a Z) a pořadím nad maximem řady (DB i trezor)
  není skutečný dřívější prodej → `NeplatnyVstup(PuvodniCislo)`, číslo se nespotřebuje. Jinak by se vratka překlepem
  spárovala (N11) s budoucím vlastním prodejem a jeho storno by skončilo `PREVYSUJE_ZBYTEK` (slepá ulička). Zahrnuje
  i číslo, které by vratka sama dostala (dříve `Chyba` z triggeru). Čísla do maxima trezoru projdou kontrolou vratky
  (ztracená DB), v téže řadě je pak zastaví `RestartRady` při přidělení; jiné Z a roky projdou. Vědomě ponecháno:
  vlastní Z s **budoucím rokem** (např. `28Z…` v roce 2027) – překlep o rok dopředu je nepravděpodobný a párování
  N11 je konzervativní; únikem je vratka bez čísla.
- `PRODEJ_V_POKLADNE` (s id tržby) jen pro prodej k číslu (→ Detail, storno z Historie): číslo prodeje této DB, nebo
  propadlé QR zaevidované po restartu řady pod novým číslem (oprava po kontrolor-eet U4, 17. 12. 2026: zákazník zná jen
  VS z výpisu; jinak by vratka bez čísla obešla storno s vazbou a zbytek). Jiné číslo této DB (storno, vratka,
  zrušené/odmítnuté/nevyřízené QR bez tržby) → `CISLO_TETO_POKLADNY` (vratku s ním nelze, UI nabídne vratku bez
  čísla; u nevyřízené QR po restartu UI může napovědět „nejdřív vyřiďte zaplacenou QR“ – U4).
- **Zadání pro U4 (kontrolor-eet):** dialog nad limitem připomene, že vratka musí odpovídat skutečně vráceným penězům
  (PP str. 25), a nabídne zadání čísla původního dokladu (prokazatelnost); `PRODEJ_V_POKLADNE` vede na storno
  z Historie; vratku bez čísla UI nenabízí automaticky jako cestu po `PREVYSUJE_ZBYTEK`.
- Mezery na začátku a konci `puvodniPoradCis` u `JINE_ZARIZENI` core neořezává (mezera je platný znak XSD) – ořízne
  UI dialog (U4).
- Implementace: `storno` a `vratkaBezVazby` sdílejí privátní `zapornaTrzba` (vstup → `prideleni(STORNO)` →
  `poPrideleni`), liší se jen kontrolou vazby v transakci.
