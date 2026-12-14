# 25 – Návrh: prodej, číselná řada a volba Z (PR 5 `feat/core-prodej`)

**Stav: návrh v1, 14. 12. 2026** (architekt). Větev `feat/core-prodej`. Čeká na review (`oponent`, `bezpecak`, `kontrolor-eet`) a rozhodnutí autora P1–P7 (kap. 14).

**Vazby:**

- `16` v3.7: kap. 3.3, 3.4, 4.3, 4.5, 5.4, 6 (zdroj), 7, 9, 13 (O2, O15).
- `24` v3: kap. 14 – **všechny řádky „PR 5“ jsou závazné**, sledování v kap. 15 tohoto návrhu; K1–K6 A.
- `22` v2.1: `zapis {}`, pravidlo pragmat v transakci (kap. 10), kap. 15 (požadavky PR 5).
- `20` v2.3: `priprav`, `<v4:Data>` beze změny, limit 12 000 B. `17` kap. 1, 6, 7, 8. `03` kap. 1.3, 2.3. `06` kap. 5, 6, 11, 12.1.

**Výchozí kód:** `main` `6bbb153` (PR 2, 2b, 2c, 3a–3c). Kde se kód liší od `16`/`24`, platí kód; rozdíly jsou v kap. 1.2.

Jen návrh: signatury, pseudokód, SQL, tabulky a testy. Žádný produkční kód. `docs/16` se tímto návrhem nemění, navržené změny jsou v kap. 17.

**Značení:** **[R]** rozhodnuto v `16`/`22`/`24`/`13`, jen se implementuje · **[D]** drobnost, zvolena doporučená varianta · **[P n]** rozhodne autor (kap. 14; „P“ kvůli kolizi s Q, K, O) · **[MERGE]** podmínka merge PR 5 (bez ní PR nejde do `main`).

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **Jediné místo přidělení čísla** je `PrideleniCisla.prideleni` (hotově, QR rezervace, storno). Volá se uvnitř `ZapisDb.zapisovaTransakce` na `zapis.dispatcher`. Před ním vždy proběhne `predProdejem` = `overZarizeniProProdej()` + kontrola hodin. Totéž volá `zaplacenoQr`, které číslo nepřiděluje [MERGE] (kap. 3).
- **Přidělení odmítne `(rok, Z, n)`, je-li `n ≤ posledni` v trezoru** pro stejné `(rok, Z)`. Pak vystaví rozhodnutí `RESTART_RADY` a UI nabídne nové Z [MERGE] (kap. 3.4). Kryje i cesty po potlačení `CIZI_ZNACKA` a po `potvrdPuvodniTelefon`, kde krok 7 restart v témže běhu nekontroluje.
- **Kontrola hodin** je čistá funkce `KontrolaHodin.vyhodnot` nad vstupy čtenými v téže transakci (kap. 4). Pravidla `16` 6.2 doplňuje potvrzený rok R (`24` kap. 14) a osamělý odlehlý rok v trezoru (jen `ODCHYLKA_CASU`). **Audit `NEVEROHODNY_CAS` se zapíše a commitne**: pseudokód `16` ho psal před `throw`, takže by ho rollback smazal.
- **Doplňkový zdroj proti hodinám vráceným o rok po ztrátě DB** [P1]: doporučen nejvyšší potvrzený čas FS (`dat_prij` ve shodě s hodinami) v trezoru. PR 5 přidá rozhraní, fake a kontrolu, PR 6 zápis, PR 7 skutečné úložiště.
- **Úniková cesta pro hodiny, které byly napřed** [P2]: dnes by jediná tržba s hodinami napřed zastavila prodej až do dosažení toho času. Doporučeno ruční potvrzení s auditem (kap. 4.5).
- **`ProdejService` vrací typované výsledky** (`ProdejVysledek`), ne výjimky (kap. 2.1). Tržba vzniká jako `CEKA` s `data_xml` serializovaným jednou. První pokus o odeslání je PR 6 (háček `PoVznikuTrzby`, v PR 5 prázdný).
- **Data** sestaví `EetXml.dataElement(EetXml.dataAttributes(…))` z aktuální konfigurace pokladny. Kontrolují se **stejnou funkcí jako v `priprav`** (doporučeno: nová veřejná `EetPriprava.kontrolaDat`, [P6]). Nic z certifikátu se nepotřebuje.
- **QR (N3):** rezervace nese jen část převodem (`castka_qr = celkem − castHotove`). Při `zaplacenoQr` se kontroluje rozpad. Rezervace z minulého běhu → `NedokoncenaQr`; zrušení → `PROPADLO/NEDOKONCENO`. Rezervace přišlá s klonem nebo s restartem řady propadne při „novém Z“, kromě klonu s odpovědí „originál už neprodává“ (kap. 5.4).
- **Volba Z** jde i bez rozhodnutí (onboarding, nastavení) přes `nactiVolbuZ()` se stejným čtením pod zámkem. Zápis nového Z je jedna transakce: identita `r` a `volnaZ` se ověří znovu, při klonu nová `instalace`, audit `situace=…;volba=NOVE_Z`. **Teprve potom** značka. Z se navrhuje náhodně z `volnaZ` (kap. 6).
- **Schéma:** žádná změna tabulek. 4 nové triggery: režim `PLNY` pro řadu a čísla, číslo = právě zvýšené `posledni`, kontrola položek rezervace. Nové labely. Výčty `TypUdalosti` beze změny (kap. 2.5).
- **Statická kontrola v CI:** labely přidělení jen v jednom souboru (Z15), `ulozStavRady` jen v obalu trezoru a v zapisovači stavu řady (úprava Z14c), `transaction {` jen v `BranaDb.kt` (Z16) (kap. 2.6).
- **Doporučeno rozdělit** na PR 5a (řada, hodiny, prodej, QR, storno) a PR 5b (volba Z, konfigurace pokladny) [P7].

### 0.2 Rozsah

- číselná řada `RRZNNNNNNN`, přidělení, stav řady v trezoru (čtení, kontrola, zápis po commitu);
- kontrola hodin (D-d) včetně potvrzeného roku, osamělého roku, doplňkového zdroje a únikové cesty;
- `ProdejService`: hotově, QR rezervace, kombinovaná platba, Zaplaceno, Zrušit, rezervace po pádu, storno;
- vznik tržby `CEKA` se serializovanými a zkontrolovanými Daty;
- evidence propadlých čísel a dotaz `propadlaCisla` (export je fáze 4);
- volba Z a `id_pokl` (onboarding, nastavení, nové Z po rozhodnutí), konfigurace pokladny (bez prodejce);
- audit `udalost` pro výše uvedené, nové triggery a labely, pravidla CI.

### 0.3 Mimo rozsah

| Co | Kam | Poznámka |
|---|---|---|
| první pokus, fronta, blokace, `StavFronty`, `poVysledku` | PR 6 | PR 5 jen zavolá háček `PoVznikuTrzby.poVzniku(id)` (no-op) |
| zápis času FS do trezoru po `PRIJATO` [P1 A] | PR 6 | PR 5 definuje rozhraní a kontrolu |
| certifikát (import, alias, prostředí, velikost DER) | PR 4 | Data certifikát nepotřebují; požadavek na velikost DER kap. 5.6 |
| skutečný trezor (Keychain, soubor stavu řady na Androidu), `prechodneKody` | PR 7 | PR 5 jen přes rozhraní a `FakeTrezor` |
| UI dialogů a texty (klon, neodeslané tržby, opravy odmítnutých tržeb jen na jednom zařízení) | fáze 4 | core dodá důvody a příznaky |
| prodejce (IBAN, texty účtenky), SPAYD | fáze 4 / `shared` | rezervace QR IBAN nepotřebuje |
| CSV export propadlých čísel, roční mazání, obnova zálohy | fáze 4 | kap. 7, 17 |
| ověřovací zprávy v `JEN_OVERENI` (O12) | před zmrazením v1 | PR 5 v `JEN_OVERENI` jen odmítá |

### 0.4 Hranice PR 5 × PR 6

| | PR 5 | PR 6 |
|---|---|---|
| Tržba | vznik `CEKA`, `data_xml`, položky, `castka_hotove`/`castka_qr`, `puvodni_trzba_id` | přechody `CEKA → POTVRZENA/ODMITNUTA`, `dalsi_pokus_po` |
| Pokus | nevzniká | T4–T10 |
| Po commitu | stav řady do trezoru; `PoVznikuTrzby.poVzniku(id)` = no-op | implementace háčku: `odesliPrvni(id)` mimo zámek dávky ve scope core (UI nečeká, `06` kap. 3 bod 3) |
| Kontrola hodin | pravidla kap. 4 (čtení `trzba.dat_prij`, času FS v trezoru) | zápis času FS do trezoru po `PRIJATO` [P1 A], `ODCHYLKA_CASU` z odpovědi (`16` 5.13, PR 8) |
| `overZarizeniProProdej` | jen v prodejních cestách | **nikdy** ve frontě (doslání běží i při rozhodnutí) |
| Data | serializace a kontrola jednou při vzniku | `priprav` s Daty bajtově beze změny |

Tržba z PR 5 je pro frontu úplná: `stav_eet = 'CEKA'`, `dalsi_pokus_po IS NULL`, žádný pokus. Index `trzba_fronta` ji vybere.

---

## 1. Výchozí stav

### 1.1 Co PR 5 použije

| Hotovo | Kde | Použití v PR 5 |
|---|---|---|
| `ZapisDb.zapis {}` / `zapisovaTransakce` (pragmy v transakci, D2 = B1) | `BranaDb.kt` | každý zápis prodeje a volby Z |
| `overZarizeniProProdej()` (rozhodnutí, `CEKA_BLOKUJE`, K5) → `ZarizeniNeovereneException` | `PokladnaCore.kt` | `predProdejem` (kap. 3.2); doplnit důvod (nález 12) |
| `rozhodnutiZarizeni`, `nactiVolbuZ(r)`, `potvrdPuvodniTelefon`, `zkusZapsatZnacku`, `krok7` | `PokladnaCore.kt` | volba Z, vyřešení, zápis značky |
| `KrokZarizeni.znovu`, `DetekceZarizeni.porovnejRadu`, `vyloucena`, `Situace`, `Podklad` | `zarizeni/` | ověření rozhodnutí v transakci, `RESTART_RADY` z přidělení |
| `BezpecnyTrezor` (čtení, značka) | `platform/` | `stavyRady`; doplnit `ulozStavRady` (nález 11) |
| `PragueTime.rok` (E8), `format` | `eet/format` | `RR`, `dat_trzby` |
| `EetXml.dataAttributes`, `dataElement`, `EetValidation`, `EetFormat.amount` | `eet` | Data a jejich kontrola |
| labely `zalozitRadu`, `vlozitCislo`, `pouzitRezervaci`, `propadnout`, `vlozitRezervaci`, `vlozitRezervacniPolozku`, `smazatRezervacniPolozky`, `otevrenaRezervace`, `radyOd`, `Trzba.vlozit`, `Polozka.vlozit`, `Udalost.*` | `.sq` | kap. 2.4 doplní zbytek |
| `UpozorneniPriOtevreni.NedokoncenaQr` (odvozené při `otevri`) | `Otevreni.kt` | rezervace z minulého běhu (kap. 5.4) |
| `FakeTrezor` (počítadla `zapisyStavu`, `cteniStavu`) | `commonTest/…/platform/Fake.kt` | testy kap. 11 |

### 1.2 Nálezy: kód × dokumenty

1. **[`12` ř. 54 × kód] `PragueTime.rok` (E8) „s PR 5“** – hotovo v PR 2c (`PragueTime.kt:48`, `KrokZarizeni.rokZ`). V `12` odškrtnout.
2. **[`16` 6.2] Pseudokód `prideleni`/`kontrolaHodin`:**
   - `audit.neverohodnyCas(ted); throw NeverohodnyCas(…)` uvnitř `transactionWithResult` → rollback audit smaže;
   - `db.transactionWithResult` mimo `ZapisDb` porušuje `22` kap. 10 („mimo `ZapisDb` žádné `transaction {}`“).

   Opraveno v kap. 3.2: verdikt bez výjimky, audit se commitne.
3. **[`16` 6.2] `BUILD_EPOCH_S` v kódu neexistuje.** `commonMain` nemá build konstantu. Řeší kap. 4.7 [D].
4. **[`16` 6.2, 4.5] `posledniDatPrij` je v `16` label `Pokus`**, v kódu není. PR 5 čte `max(trzba.dat_prij)` (potvrzené tržby, UUID a prostředí ověřené triggerem D11).
5. **[`16` 4.5 × kód] Chybějící labely** (`zvysitRadu`, `posledniVRade`, `propadlaVObdobi`, `posledniDatTrzby`, `Trzba.podleId`, …, `Konfigurace.pokladna`, `zmenitZarizeni`, `DbInfo.novaInstalace`). Doplní kap. 2.4; některé se jmenují jinak.
6. **[`16` 3.3] `ProdejService`** vrací `TrzbaId` a chyby hází. `RezervaceQr`, `NovaPolozka`, `Halere`, `TrzbaId` nejsou definované. Kap. 2.1 je mění na typované výsledky.
7. **[`Konfigurace.sq` × `24` 14 (ke S-c)] `ulozitPokladnu` (upsert) mění i `cislo_zarizeni`.** Tím obchází pravidlo „Z v PRODUKCI jen přes volbu“; triggery hlídají jen Z × prostředí. Kap. 2.4: produkční kód používá nové labely bez Z, upsert zůstane jen testům (Z15).
8. **[`CiselnaRada.sq` × R22] Režim `JEN_OVERENI` hlídá jen `trzba_vznik`.** `ciselna_rada`, `cislo_dokladu` a `rezervace_qr` by v `JEN_OVERENI` vznikly (QR rezervace projde). Nové triggery v kap. 2.5.
9. **[`CiselnaRada.sq` × `Polozka.sq`] `rezervace_polozka` nemá omezení položky** (`nazev` 1–100, `mnozstvi_tisicin != 0`). T2a by tak mohl selhat na CHECK `polozka` až **po zaplacení** zákazníkem. Kap. 2.5.
10. **[`CiselnaRada.sq`] DB nevynucuje `cislo_dokladu.poradi = ciselna_rada.posledni`.** Přidělení přeskočeného nebo starého čísla chytí jen UNIQUE, mezeru nic. Kap. 2.5 (trigger `cislo_z_rady`).
11. **[CI Z14c × `24` 14] Z14c zakazuje v `core/src` každou zmínku `ulozStavRady`** kromě deklarace. `BezpecnyTrezor` obal pro zápis stavu nemá. PR 5 musí pravidlo zúžit (kap. 2.6).
12. **[`ZarizeniNeovereneException`] Nenese důvod** (rozhodnutí, nezapsaná značka, K5 čtení, K5 značka). UI je nerozliší. Kap. 2.3.
13. **[`VolbaZVysledek.Volba`] Veřejný konstruktor:** UI může „volbu“ podvrhnout. Pro zápis nového Z je potřeba interní token (generace, `r`, snímek odložených DB). Kap. 2.1.
14. **[`24` 14 × kód] `nactiVolbuZ` jen s `r`.** Volba bez rozhodnutí (první konfigurace po ř. 7/8, změna Z v nastavení) chybí. Kap. 6.2.
15. **[`20` kap. 8 × kód] `LIMIT_ZPRAVY_B` je `internal`** (`20` píše „veřejný pro `core`“). PR 5 ho nepotřebuje, protože Data omezuje CHECK `length(data_xml) <= 2048`. **`certifikat.der` ale připouští až 8 192 B**, s nejdelšími Daty by obálka mohla přesáhnout 12 000 B. Požadavek na PR 4 v kap. 5.6.
16. **[`eet` × `20`] Kontrola Dat v `priprav` (`EetPriprava.kontrolaVstupu`) je `private`.** Core nemá jak Data ověřit **stejnou** kontrolou bez signeru. Tržba s Daty, která `priprav` odmítne, skončí po vzniku na `SESTAVENI` → `SYSTEMOVA` a Data už nejdou změnit. [P6]
17. **[`22` 15 × kód] `BranaDb` nemá počítadlo operací.** Zavírání dnes spoléhá na zámek záznamu (volba Z) a zápisový dispečer (zápisy). PR 5 nepřidává čtení mimo tyto dvě cesty. Kap. 15.2.
18. **[`16` 6.2, `06` kap. 11 – mezera v D-d] Hodiny napřed:** pravidla „před poslední tržbou o víc než 5 min“ a „rok < potvrzený rok z vlastních řad“ zastaví po jediné tržbě s hodinami napřed prodej až do doby, kdy reálný čas ten okamžik dožene. Úniková cesta chybí [P2].
19. **[`22` 15 (ke N-e) × `16` 3.5 krok 8] `NedokoncenaQr` se má přepočítat po každé změně rezervace.** Přepočet by ale jako „nedokončenou“ ohlásil i živou rezervaci, jejíž QR je právě na displeji. Kap. 5.4 [D]: hlásit jen rezervace z minulých běhů.
20. **[`CiselnaRada.sq`] Význam `NEDOKONCENO` nikde není definovaný** (vedle `ZRUSENO`, `OBNOVA_ZALOHY`). Kap. 7 [D].
21. **[`16` 6.2 × KMP] `formatPoradCis` přes `printf`/`String.format`** v `commonMain` nejde (JVM API). Kap. 3.1.
22. **[`06` 5.8 bod 3 × `24` 14 (ke N3)] Výchozí `id_pokl` `MOBIL1`.** U dvou zařízení ve stejné EJ to vede na „typickou chybu“ (`03` kap. 1.3). Po klonu se `id_pokl` nemá odvozovat ze Z. [P4]

---

## 2. API

### 2.1 Veřejné (`core`)

```kotlin
// core.model
@JvmInline value class TrzbaId(val hodnota: Long)                     // kotlin.jvm.JvmInline je společná anotace stdlib
@JvmInline value class Halere(val hodnota: Long)                       // |h| < 10^10 (EetFormat); kladnost řeší volající

/** Položka prodeje/storna; toString bez změny (název není citlivý). */
data class NovaPolozka(val nazev: String, val mnozstviTisicin: Long, val cenaJednotkova: Halere, val cenaCelkem: Halere)
enum class ZpusobVraceni { HOTOVE, PREVOD }

/** Rezervace QR: porad = VS. Ne data class (vzniká jen v core). */
class RezervaceQr internal constructor(val poradCis: String, val castkaQr: Halere, val celkem: Halere, val pridelen: Long)
class NovaTrzba internal constructor(val id: TrzbaId, val poradCis: String, val datTrzby: Long, val varovani: List<VarovaniProdeje>)
sealed interface VarovaniProdeje { data class OdlehlyRokVTrezoru(val rok: Int) : VarovaniProdeje }   // ODCHYLKA_CASU (kap. 4.3)
data class PropadleCislo(val poradCis: String, val duvod: DuvodPropadnuti, val pridelen: Long, val uzavren: Long,
                         val castkaQr: Halere?, val celkem: Halere?)

sealed interface ProdejVysledek<out T> {
    data class Ok<T>(val hodnota: T) : ProdejVysledek<T>
    data class ZarizeniNeovereno(val duvod: DuvodBlokaceProdeje) : ProdejVysledek<Nothing>   // PRODUKCE (24)
    data class NeverohodnyCas(val duvod: DuvodNeverohodnehoCasu, val potvrditLze: Boolean) : ProdejVysledek<Nothing>
    data object RestartRady : ProdejVysledek<Nothing>        // n ≤ trezor; rozhodnutiZarizeni = RESTART_RADY (kap. 3.4)
    data object Nenakonfigurovano : ProdejVysledek<Nothing>
    data object JenOvereni : ProdejVysledek<Nothing>         // R22
    data class NeplatnyVstup(val chyba: ChybaVstupu) : ProdejVysledek<Nothing>
    data class RezervaceExistuje(val poradCis: String) : ProdejVysledek<Nothing>
    data object RezervaceNeplatna : ProdejVysledek<Nothing>  // není REZERVOVANO (zaplaceno, propadlo, neexistuje)
    data object NesouladCastky : ProdejVysledek<Nothing>     // N3
    data class StornoNelze(val duvod: DuvodStorna) : ProdejVysledek<Nothing>
    data object RadaVycerpana : ProdejVysledek<Nothing>      // n > 9 999 999
    data object NeplatnaData : ProdejVysledek<Nothing>       // Data neprošla kontrolou priprav (chyba konfigurace)
    data class DbNedostupna(val zdravi: ZdraviDb) : ProdejVysledek<Nothing>
    data class Chyba(val typ: String) : ProdejVysledek<Nothing>   // jen simpleName (jako 22 Q10 A)
}
enum class DuvodBlokaceProdeje { ROZHODNUTI_ZARIZENI, ZNACKA_NEZAPSANA, TREZOR_DLOUHODOBE, ZNACKA_DLOUHODOBE }
enum class DuvodNeverohodnehoCasu { ROK_MIMO_ROZSAH, PRED_VERZI_APLIKACE, PRED_POSLEDNIM_ZAZNAMEM,
                                    ROK_ZA_CASEM_FS, PRED_CASEM_FS, ROK_PRED_POTVRZENYM }
sealed interface ChybaVstupu { /* CASTKA_MIMO_ROZSAH, CAST_HOTOVE_NEPLATNA, SOUCET_POLOZEK, POLOZKA(index), PRILIS_POLOZEK */ }
enum class DuvodStorna { PUVODNI_NEEXISTUJE, NENI_PRODEJ, PREVYSUJE_ZBYTEK /*, ODMITNUTA – podle P3 */ }

interface ProdejService {
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): ProdejVysledek<NovaTrzba>
    /** N3: QR nese jen část převodem, castkaQr = celkem − castHotove > 0. */
    suspend fun rezervujQr(polozky: List<NovaPolozka>, celkem: Halere, castHotove: Halere = Halere(0)): ProdejVysledek<RezervaceQr>
    suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<NovaTrzba>
    suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit>
    suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni,
                       polozky: List<NovaPolozka> = emptyList()): ProdejVysledek<NovaTrzba>
    suspend fun otevrenaRezervace(): RezervaceQr?
    suspend fun propadlaCisla(od: Long, doExkl: Long): List<PropadleCislo>          // podklad exportu (fáze 4)
    /** [P2 A]: obsluha potvrdí, že čas telefonu je správný (UI za PINem); jen po PRED_POSLEDNIM_ZAZNAMEM / ROK_PRED_POTVRZENYM. */
    suspend fun potvrdCasTelefonu(): ProdejVysledek<Unit>
}

// 5b: konfigurace pokladny a volba Z
data class UdajePokladny(val eicPopl: String, val idJednotky: Int, val idPokl: String, val mezniDobaMs: Long)   // toString bez EIČ
class Pokladna internal constructor(val eicPopl: String, val idJednotky: Int, val idPokl: String, val z: Int, val mezniDobaMs: Long)
/** Ruční vyloučení Z z onboardingu nebo neúplné volby ([K3 A], [K6]): dříve použitá Z a poslední číslo účtenky. */
data class RucniVylouceni(val drivePouzitaZ: Set<Int> = emptySet(), val posledniCislo: String? = null)
data class OdpovediVolby(val puvodniProdava: Boolean?,        // jen JINA_INSTALACE / ZNACKA_CHYBI: „Prodává se na původním dál?“
                         val potvrzeniNeuplne: Boolean)       // [K3 A]
sealed interface ZmenaZVysledek {
    data class Zmeneno(val znackaZapsana: Boolean) : ZmenaZVysledek   // false → prodej stojí (CEKA_BLOKUJE), opakovat
    data object Neaktualni : ZmenaZVysledek; data object ZNeniVolne : ZmenaZVysledek
    data object VyzadujePotvrzeni : ZmenaZVysledek; data object ZVycerpano : ZmenaZVysledek
    data object IdPoklMusiBytNove : ZmenaZVysledek; data object ZnackaNezapsana : ZmenaZVysledek
    data class NeverohodnyCas(val duvod: DuvodNeverohodnehoCasu) : ZmenaZVysledek
    data class NeplatneUdaje(val pole: List<String>) : ZmenaZVysledek
    data object Nepovoleno : ZmenaZVysledek   // PG (Z = 0), JEN_OVERENI, pokladna už existuje
    data object Zavreno : ZmenaZVysledek; data class Chyba(val typ: String) : ZmenaZVysledek
}
interface KonfiguracePokladny {
    suspend fun pokladna(): Pokladna?
    /** První konfigurace. PRODUKCE: volba z nactiVolbuZ(rucne), z ∈ volnaZ; PG: volba = null, z = 0. */
    suspend fun zalozPokladnu(volba: VolbaZVysledek.Volba?, udaje: UdajePokladny, z: Int, odpovedi: OdpovediVolby): ZmenaZVysledek
    /** Bez Z; audit ZMENA_POKLADNY (jen názvy změněných polí). */
    suspend fun upravPokladnu(udaje: UdajePokladny): ZmenaZVysledek
}

class PokladnaCore {
    // … 2b, 2c …
    val prodej: ProdejService                 // aditivní
    val konfigurace: KonfiguracePokladny      // aditivní (5b)
    suspend fun nactiVolbuZ(r: RozhodnutiZarizeni, rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek   // rozšířeno
    suspend fun nactiVolbuZ(rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek                          // nové: bez rozhodnutí
    /** Nové Z: s rozhodnutím (volba.r) i bez (nastavení). Kap. 6.3. */
    suspend fun zvolZ(volba: VolbaZVysledek.Volba, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek
}

// VolbaZVysledek.Volba (změna 2c): konstruktor internal + interní token; veřejně navíc:
//   fun navrhZ(nahoda: Random = Random.Default): Int?   // náhodně z volnaZ (ke N3), null = vyčerpáno
```

[D] Výjimky z `ProdejService` propadají jen pro `CancellationException`. Vše ostatní je výsledek, aby UI nespadlo a nic nečekalo (`06` kap. 3). `Chyba(typ)` loguje jen `simpleName`.

### 2.2 Platformní (`core.platform`)

Beze změny podpisů 2c. **Jen pokud autor zvolí [P1 A]** přibudou do `ZarizeniTrezor` dvě metody (smlouva pro PR 7, fake v PR 5):

```kotlin
/** [P1 A] Nejvyšší potvrzený čas FS (s od epochy) pro prostředí; Chybi = nikdy nezapsán. */
fun casFs(prostredi: EetEnvironment): Trezor<Long>
/** Monotónní maximum: menší hodnotu ignoruje (true); mimo 2026–2099 → false. Volá jen PR 6 po PRIJATO. */
fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean
```

Smlouva: žádná výjimka, serializovaný read-modify-write, iOS Keychain se stejnými atributy jako značka (`AfterFirstUnlockThisDeviceOnly`, bez synchronizace), Android soubor stavu řady ([K6 A]). Kontraktní test v `ZarizeniTrezorKontrakt` (podmínka merge PR 7). Bez [P1 A] se rozhraní nemění.

### 2.3 Interní

```kotlin
/** Kontext jedné prodejní transakce: čas a konfigurace přečtené uvnitř transakce. */
internal class KontextProdeje(val ted: Long, val rok: Int, val pokladna: Pokladna, val varovani: List<VarovaniProdeje>)

/** Soubor rada/PrideleniCisla.kt – JEDINÝ soubor s labely přidělení (Z15). */
internal class PrideleniCisla(private val core: PokladnaCore, private val stavRady: StavRadyTrezor, private val hodiny: Hodiny) {
    /** overZarizeniProProdej() + kontrola hodin; jen uvnitř zapisovaTransakce (check currentTransaction != null). */
    fun PokladnaDb.predProdejem(): Predprodej                      // Ok(KontextProdeje) | Odmitnuto(ProdejVysledek)
    /** JEDINÉ místo přidělení čísla [MERGE]. Volá predProdejem jako první krok. */
    fun PokladnaDb.prideleni(ucel: UcelCisla): Prideleni            // Ok(porad, KontextProdeje, StavRady?) | Odmitnuto(…)
}

/** Čistá funkce, tabulkově testovaná (kap. 4). */
internal object KontrolaHodin {
    fun vyhodnot(ted: Long, v: VstupyHodin): VerdiktHodin            // Ok(odlehleRoky) | Neverohodne(duvod, mez, potvrditLze)
}
internal class VstupyHodin(val minCasKodu: Long, val posledniCasDb: Long?, val posledniDatPrij: Long?,
                           val rokyRadDb: Set<Int>, val rokyOdlozenych: Set<Int>, val stavyTrezoru: List<StavRady>,
                           val casFs: Long?, val potvrzeni: PotvrzeniCasu?)

/** Stav řady v trezoru (jen PRODUKCE): líné načtení mimo dispečer, maximum v paměti, zápis po commitu. */
internal class StavRadyTrezor(private val trezor: BezpecnyTrezor, private val prostredi: EetEnvironment, scope: CoroutineScope) {
    suspend fun nactiJednou()                       // Dispatchers.IO; Nedostupny → nenačteno (další prodej zkusí znovu)
    fun maximum(rok: Int, z: Int): Long?            // max(načteno, zapsáno v tomto běhu); null = bez podpory/nenačteno
    fun poCommitu(s: StavRady)                      // paměť hned, trezor asynchronně a sloučeně (kap. 3.4)
    suspend fun dokonci()                           // zavri(): počká na rozběhnutý zápis (s limitem)
}

/** Sestavení a kontrola Dat (kap. 5.6). */
internal object DataTrzby {
    fun sestav(p: Pokladna, poradCis: String, datTrzby: Long, celkem: Long): String?   // null = NeplatnaData
}

/** Typované detaily auditu (kap. 8); jediné místo skládání `detail` v PR 5. */
internal object AuditProdeje { /* neverohodnyCas, odlehlyRok, cisloPropadlo, restartZjisten, noveZ, zmenaPokladny, potvrzeniCasu */ }

/** Háček pro PR 6 (první pokus); v PR 5 no-op. Volá se po commitu, mimo zápisový dispečer, nikdy nečeká UI. */
internal fun interface PoVznikuTrzby { fun poVzniku(id: TrzbaId) }

// Změny 2c:
//  - overZarizeniProProdej() vyhodí ZarizeniNeovereneException(duvod: DuvodBlokaceProdeje) (nález 12)
//  - BezpecnyTrezor.ulozStavRady(p, s): Zapis (obal jako ulozZnackuInstalace; nález 11)
//  - VolbaZVysledek.Volba: internal constructor + internal val token: TokenVolby(r: RozhodnutiZarizeni?, generace: Long,
//    rok: Int?, odlozeneNalezy: List<NalezZ>, rucne: RucniVylouceni) (nález 13)
//  - PokladnaCore: internal fun vystavRestartRady(rozdil: RozdilRady) – jen na zapis.dispatcher
//  - PokladnaCore: internal var rokyOdlozenych: Set<Int> (z poslední nactiVolbuZ, kap. 4.3)
//  - PokladnaCore: internal val rezervaceTohotoBehu: MutableSet<String> (jen na zapis.dispatcher, kap. 5.4)
```

### 2.4 Labely `.sq`

Nové labely. Literály u částečných indexů podle S4.

```sql
-- CiselnaRada.sq ------------------------------------------------------------
posledniVRade:
SELECT posledni FROM ciselna_rada WHERE rok = :rok AND zarizeni = :zarizeni;

zvysitRadu:
UPDATE ciselna_rada SET posledni = posledni + 1 WHERE rok = :rok AND zarizeni = :zarizeni;

-- kontrola hodin: roky řad vlastní DB (všechna Z)
rokyRad:
SELECT DISTINCT rok FROM ciselna_rada ORDER BY rok;

-- kontrola hodin: nejpozdější čas v DB mimo potvrzený interval (P2 A): :do = čas potvrzení + 300, :nad = maxDo potvrzení
posledniCasDb:
SELECT max(t) FROM (
  SELECT max(dat_trzby) AS t FROM trzba WHERE dat_trzby <= :do OR dat_trzby > :nad
  UNION ALL
  SELECT max(pridelen) AS t FROM cislo_dokladu WHERE pridelen <= :do OR pridelen > :nad);

rezervace:
SELECT c.porad_cis, c.rok, c.zarizeni, c.poradi, c.pridelen, r.castka_qr, r.celkem
FROM cislo_dokladu c JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.porad_cis = :poradCis AND c.stav = 'REZERVOVANO' AND c.ucel = 'QR';

rezervacniPolozky:
SELECT poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem
FROM rezervace_polozka WHERE porad_cis = :poradCis ORDER BY poradi;

propadlaVObdobi:
SELECT c.porad_cis, c.duvod_propadnuti, c.pridelen, c.uzavren, r.castka_qr, r.celkem
FROM cislo_dokladu c LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.stav = 'PROPADLO' AND c.uzavren >= :od AND c.uzavren < :doExkl
ORDER BY c.rok, c.zarizeni, c.poradi;

-- Trzba.sq -------------------------------------------------------------------
vlozenoId:
SELECT last_insert_rowid();

podleId:
SELECT id, typ, stav_eet, celk_trzba FROM trzba WHERE id = :id;

sumaStoren:
SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id = :id;

posledniDatPrij:
SELECT max(dat_prij) FROM trzba;

-- Konfigurace.sq (bez ON CONFLICT; upsert ulozitPokladnu zůstává jen testům – Z15) ---------
pokladna:
SELECT eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms FROM pokladna WHERE id = 1;

zalozitPokladnu:
INSERT INTO pokladna (id, eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms, zmeneno)
VALUES (1, :eicPopl, :idJednotky, :idPokl, :cisloZarizeni, :mezniDobaMs, :zmeneno);

upravitPokladnu:
UPDATE pokladna SET eic_popl = :eicPopl, id_jednotky = :idJednotky, id_pokl = :idPokl,
                    mezni_doba_ms = :mezniDobaMs, zmeneno = :zmeneno WHERE id = 1;

zmenitZarizeni:
UPDATE pokladna SET cislo_zarizeni = :cisloZarizeni, id_pokl = :idPokl, zmeneno = :zmeneno WHERE id = 1;

-- DbInfo.sq (instalace není v db_info_nemenne; ověřeno 2c, ke S-a) ---------------
novaInstalace:
UPDATE db_info SET instalace = :instalace WHERE id = 1;

-- Udalost.sq -----------------------------------------------------------------
-- rate-limit podle typu a prefixu detailu; potvrzení času (P2 A); ruční vyloučení Z
posledniTypuSPrefixem:
SELECT id, cas, detail FROM udalost WHERE typ = :typ AND substr(detail, 1, length(:prefix)) = :prefix
ORDER BY id DESC LIMIT 1;

rucneVyloucenaZ:
SELECT cas, detail FROM udalost
WHERE typ IN ('ROZHODNUTI_ZARIZENI', 'KLON_INSTALACE', 'RESTART_RADY', 'ZMENA_POKLADNY')
  AND instr(detail, ';rucne=') > 0 AND cas >= :od;

-- Polozka.sq -----------------------------------------------------------------
podleTrzby:
SELECT poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem FROM polozka WHERE trzba_id = :id ORDER BY poradi;
```

Syntaxi (`length(:prefix)`, `last_insert_rowid()` přes SQLDelight) ověří implementace. Alternativa k `vlozenoId` je `RETURNING` (SQLite 3.35 – na Androidu 12 je 3.32, **nejde**).

### 2.5 Změny DDL (jen nové objekty, bez přestavby; `16` kap. 8, Q3 A)

| Objekt | SQL | Důvod |
|---|---|---|
| `rada_jen_plny` | `CREATE TRIGGER rada_jen_plny BEFORE INSERT ON ciselna_rada WHEN (SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY' BEGIN SELECT RAISE(ABORT, 'databaze jen pro overeni'); END;` | nález 8: R22 vrstva 2 i pro řadu; `evidencePrazdna` v `JEN_OVERENI` zůstane pravdivé; fail-closed bez `db_info` |
| `cislo_jen_plny` | totéž `ON cislo_dokladu` | nález 8: QR rezervace v `JEN_OVERENI`; `rezervace_qr` vyžaduje číslo (D4), takže stačí stráž na čísle |
| `cislo_z_rady` | `CREATE TRIGGER cislo_z_rady BEFORE INSERT ON cislo_dokladu WHEN new.poradi IS NOT (SELECT posledni FROM ciselna_rada WHERE rok = new.rok AND zarizeni = new.zarizeni) BEGIN SELECT RAISE(ABORT, 'cislo neodpovida rade'); END;` | nález 10: číslo = právě zvýšené `posledni`. Chyba kódu nemůže přidělit staré ani přeskočené číslo; s transakcí platí invariant „pro každou řadu `count(cislo_dokladu) = posledni`“ (mezery jen `PROPADLO`). Fail-closed (NULL → `IS NOT`). **Dopad na fázi 4:** obnova přehrává řadu po jednom (`zvysitRadu` před každým `vlozitCislo`), kap. 17 |
| `rezervace_polozka_kontrola` | `CREATE TRIGGER rezervace_polozka_kontrola BEFORE INSERT ON rezervace_polozka WHEN coalesce(length(new.nazev) BETWEEN 1 AND 100 AND new.mnozstvi_tisicin != 0, 0) = 0 BEGIN SELECT RAISE(ABORT, 'neplatna polozka rezervace'); END;` | nález 9: T2a po zaplacení nesmí selhat na CHECK `polozka`. Trigger místo CHECK, protože přestavba tabulky evidence je zakázaná a nový objekt je povolený |

- Bez nových sloupců, tabulek a hodnot výčtů. `TypUdalosti` stačí (kap. 8), O11 se tím nezhoršuje.
- `1.db` se přegeneruje (smazat, pak `:core:generateCommonMainPokladnaDbSchema`, samostatně), zlatý seznam `SchemaSnimekTest` +4 triggery.
- [D] Index `cislo_dokladu (pridelen)` se nepřidává. `max(pridelen)` na řádově 10⁴–10⁵ řádcích stačí. Měření v `MereniProdejeTest` (opt-in); při > 5 ms na Androidu 12 přidat index (nový objekt, povolený).

### 2.6 Statická kontrola (`tools/ci/kontrola-sql.pl`)

| Pravidlo | Obsah | Povoleno |
|---|---|---|
| **Z14c (úprava)** | `ulozStavRady` v `core/src` | deklarace v `Platforma.kt`; obal v `platform/BezpecnyTrezor.kt`; volání jen v `rada/StavRadyTrezor.kt`. **Nikdy v `zarizeni/`** (krok 7, smysl Z14c zůstává) |
| **Z15 (nové) [MERGE]** | `zalozitRadu`, `zvysitRadu`, `vlozitCislo`, `overZarizeniProProdej(`, `predProdejem(` v `*Main/**/*.kt` | jen `rada/PrideleniCisla.kt`; `predProdejem(` navíc v `prodej/ProdejServiceImpl.kt` (`zaplacenoQr`); deklarace `overZarizeniProProdej` v `PokladnaCore.kt` |
| **Z15b (nové)** | `ulozitPokladnu`, `trzbaQueries.vlozit`, `pouzitRezervaci`, `propadnout`, `zmenitZarizeni`, `novaInstalace` v `*Main` | `ulozitPokladnu` nikde (jen testy); `trzbaQueries.vlozit` a `pouzitRezervaci` jen `prodej/`; `propadnout` jen `prodej/` a `rada/VolbaZ.kt`; `zmenitZarizeni`, `novaInstalace` jen `rada/VolbaZ.kt` |
| **Z16 (nové)** | `transaction {`, `transactionWithResult`, `transaction(` v `core/src/*Main` | jen `db/BranaDb.kt` (`22` kap. 10 „mimo `ZapisDb` žádné `transaction {}`“) |

Samotest (`--samotest`) dostane pozitivní i negativní vzorky pro každé pravidlo (vzor 2c). Z15 kontroluje jen produkční zdroje; testy labely na fixture smějí.

---

## 3. Číselná řada a přidělení

### 3.1 Formát (R8)

`RR` = `PragueTime.rok(ted) % 100`, `Z` = `pokladna.cislo_zarizeni` (0 PG, 1–9 PRODUKCE), `NNNNNNN` = pořadí 1–9 999 999. Formátování bez `String.format` (JVM API):

```kotlin
fun formatPoradCis(rok: Int, z: Int, n: Long): String =
    (rok % 100).toString().padStart(2, '0') + z.toString() + n.toString().padStart(7, '0')
// shodu s CHECK printf('%02d%d%07d', …) ověří test na vzorku (rok 2026–2099, Z 0–9, n 1 a 9 999 999)
```

### 3.2 Společná kostra prodejní transakce

```kotlin
private suspend fun <T> transakce(blok: PokladnaDb.() -> ProdejVysledek<T>, poCommitu: (T) -> Unit): ProdejVysledek<T> {
    if (core.rezim == RezimDb.JEN_OVERENI) return JenOvereni                        // R22, bez dotyku DB
    if (core.prostredi == PRODUKCE) stavRady.nactiJednou()                          // IO mimo dispečer (trezor); lock order: nic
    return try {
        val v = withContext(zapis.dispatcher) {
            val r = zapis.zapisovaTransakce(blok)                                     // pragmy v transakci (D2 = B1)
            if (r is RestartRadyInterni) core.vystavRestartRady(r.rozdil)            // _rozhodnuti jen na dispečeru (24 kap. 8)
            r.verejny()
        }
        if (v is Ok) poCommitu(v.hodnota)                                            // trezor, háček PR 6 – mimo dispečer
        v
    } catch (e: CancellationException) { throw e
    } catch (e: ZarizeniNeovereneException) { ZarizeniNeovereno(e.duvod)            // nic se nezapsalo
    } catch (e: DbZavrenaException) { DbNedostupna(core.zdravi.value)
    } catch (e: Exception) { log.w { "Prodej: ${e::class.simpleName}" }; if (core.zdravi.value != OK) DbNedostupna(core.zdravi.value) else Chyba(e::class.simpleName ?: "?") }
}
```

- **Odmítnutí bez výjimky** (`NeverohodnyCas`, `RestartRady`, `NesouladCastky` …) vrací blok normálně. Commitne se tak jen to, co se před odmítnutím zapsalo, a to je vždy jen audit (kap. 3.5). Výjimka (rollback) jen pro `ZarizeniNeovereneException` (před ní se nic nezapisuje) a chyby DB.
- CORRUPT hlásí brána (`hlidej` v `zapisovaTransakce`) → `zdravi = POSKOZENA` → `DbNedostupna`.

### 3.3 `predProdejem` a `prideleni`

```kotlin
fun PokladnaDb.predProdejem(): Predprodej {
    check(driver.currentTransaction() != null)                                       // jen v zapisovaTransakce
    core.overZarizeniProProdej()                                                      // [MERGE] (c): první krok, hází
    val ted = hodiny.ted()                                                            // čas až uvnitř transakce (pořadí = pořadí čísel)
    val p = pokladna() ?: return Odmitnuto(Nenakonfigurovano)
    val v = KontrolaHodin.vyhodnot(ted, vstupyHodin(ted))                             // kap. 4; čtení v téže transakci
    if (v is Neverohodne) { AuditProdeje.neverohodnyCas(this, v, ted); return Odmitnuto(NeverohodnyCas(v.duvod, v.potvrditLze)) }
    val varovani = (v as VerdiktHodin.Ok).odlehleRoky.map { AuditProdeje.odlehlyRok(this, it, ted); OdlehlyRokVTrezoru(it) }
    return Ok(KontextProdeje(ted, PragueTime.rok(ted), p, varovani))
}

/** JEDINÉ místo přidělení [MERGE]. sestavData: Data z kontextu a čísla; null → NeplatnaData (číslo se nespotřebuje). */
fun PokladnaDb.prideleni(ucel: UcelCisla, sestavData: ((KontextProdeje, String) -> String?)? = null): Prideleni {
    val k = when (val pp = predProdejem()) { is Odmitnuto -> return Prideleni.Odmitnuto(pp.v); is Ok -> pp.k }
    val z = k.pokladna.z
    val n = (ciselnaRadaQueries.posledniVRade(k.rok, z).executeAsOneOrNull() ?: 0) + 1   // nic nezapsáno
    if (n > 9_999_999) return Prideleni.Odmitnuto(RadaVycerpana)
    val vTrezoru = if (core.prostredi == PRODUKCE) stavRady.maximum(k.rok, z) else null
    if (vTrezoru != null && n <= vTrezoru) {                                          // [MERGE] (b)
        AuditProdeje.restartZjisten(this, k.rok, z, vDb = n - 1, vTrezoru, k.ted)     // RESTART_RADY("zjisteno;…")
        return Prideleni.RestartRady(RozdilRady(k.rok, z, (n - 1).takeIf { it > 0 }, vTrezoru))
    }
    val porad = formatPoradCis(k.rok, z, n)
    val data = sestavData?.let { it(k, porad) ?: return Prideleni.Odmitnuto(NeplatnaData) }   // před zápisem čísla
    ciselnaRadaQueries.zalozitRadu(k.rok, z)                                          // až po kontrolách: prázdná řada by změnila evidencePrazdna
    check(ciselnaRadaQueries.zvysitRadu(k.rok, z).value == 1L)
    val rezervace = ucel == UcelCisla.QR
    ciselnaRadaQueries.vlozitCislo(porad, k.rok, z, n, ucel, if (rezervace) REZERVOVANO else POUZITO, k.ted, if (rezervace) null else k.ted)
    return Prideleni.Ok(porad, k, data, if (core.prostredi == PRODUKCE) StavRady(k.rok, z, n) else null)
}
```

- **Proč kontrola trezoru před `zalozitRadu`:** založená prázdná řada (rok, Z, 0) by se commitla s auditem a změnila `evidencePrazdna`. Tím by se posunuly řádky 3/4/8 rozhodovací tabulky `24`.
- **(b) porovnává položku trezoru se stejným `(rok, Z)` jako přidělované číslo**, bez ohledu na to, zda je rok potvrzený. Krok 7 naopak předchozí rok ignoruje a budoucí bere jen potvrzený (`24` 6.2). „Všechny roky“ z `24` 14 tu znamená, že se nefiltruje podle „aktuálního roku“ detekce; relevantní je rok přidělení.
- **`RESTART_RADY` z přidělení** vytvoří `RozhodnutiZarizeni(RESTART_RADY, rok, z, [rozdil], trezorNedostupny = false, puvodniTelefonPovolen = false, situace = Situace.spocti(Podklad.RestartRady(instalace, z, [rozdil])))`. Nová instance vznikne jen při změně (`stejne`). Další prodej pak zastaví `overZarizeniProProdej` dřív, než dojde na přidělení, takže audit se neopakuje.
- Platí i po potlačení `CIZI_ZNACKA` a po `potvrdPuvodniTelefon` (`24` 14): stav trezoru se načte při prvním prodeji v běhu, nezávisle na kroku 7.

### 3.4 Stav řady v trezoru

| Krok | Kde | Chování |
|---|---|---|
| načtení | `StavRadyTrezor.nactiJednou()` před 1. prodejem v běhu (a po neúspěchu před každým dalším), `Dispatchers.IO`, mimo zápisový dispečer | `Nalezeno` → maxima `(rok, Z) → posledni` v paměti; `Chybi`/bez podpory → prázdné; `Nedostupny`/výjimka → nenačteno, prodej **pokračuje** (jako ř. 2 a 11 v `24`, K5 řeší krok 7) + `TREZOR_NEDOSTUPNY(op=STAVY;kod=…)` s rate-limitem 24 h (stávající detail). [D] |
| kontrola (b) | `prideleni` v transakci | `maximum(rok, Z)` = max(načteno, zapsáno v tomto běhu) |
| zápis | `poCommitu(StavRady(rok, Z, n))` po commitu, **jen PRODUKCE**, nikdy rok > `rok(ted)` (rok je z téhož `ted`, `require`) | paměť ihned; trezor asynchronně ve scope core: sloučený zapisovač (drží jen nejvyšší čekající `n` pro každé `(rok, Z)`), jeden zápis naráz, `ulozStavRady` přes obal. Chyba prodej neruší (`16` 6.2): `TREZOR_NEDOSTUPNY(op=ZAPIS_RADY;kod=…)` 1×/24 h, **bez blokace** (trezor smí být pozadu) [D] |
| zavření | `zavri()` → `stavRady.dokonci()` před zavřením driveru, limit 2 s | rozběhnutý zápis doběhne, čekající se zapíše; po limitu ztráta = trezor pozadu (přijato) |

- **Proč ne synchronně na dispečeru:** zápis do Keychainu nebo souboru s fsync trvá jednotky až desítky ms a blokoval by další prodej. Pořadí zápisů nevadí, protože trezor nikdy nesnižuje.
- `OperaceTrezoru` dostane hodnotu `ZAPIS_RADY` (interní enum, ne výčet DB). [K5 A] se na selhání zápisu stavu řady **nerozšiřuje**: zápis značky blokuje, zápis stavu ne. Odůvodnění: restart se detekuje i s trezorem pozadu, jen později (riziko R3).

### 3.5 Pořadí kroků a co se commitne

| Krok | Selhání → výsledek | Commit |
|---|---|---|
| 1 `overZarizeniProProdej()` | `ZarizeniNeovereno(duvod)` | nic (výjimka, rollback) |
| 2 `ted`, pokladna | `Nenakonfigurovano` | nic |
| 3 kontrola hodin | `NeverohodnyCas` | jen audit `NEVEROHODNY_CAS` (rate-limit) |
| 3b odlehlý rok v trezoru | – (varování) | audit `ODCHYLKA_CASU` (rate-limit), pokračuje |
| 4 `n`, `RadaVycerpana` | `RadaVycerpana` | audit z 3b |
| 5 (b) trezor | `RestartRady` + rozhodnutí | audit `RESTART_RADY(zjisteno;…)` |
| 6 řada, číslo | – | … |
| 7 Data (kap. 5.6) | `NeplatnaData` | **nic**: Data se sestaví **před** krokem 6 (pseudokód hotově, kap. 5.2), takže chyba konfigurace číslo nespotřebuje |
| 8 tržba, položky / rezervace | výjimka (chyba programu, CHECK) → rollback | vše, nebo nic |

### 3.6 Přechod roku a hranice

- `RR` z okamžiku přidělení, řada se zakládá líně (`16` 6.4). První číslo roku je `RRZ0000001`.
- QR rezervace z 31. 12. zaplacená 1. 1. má `RR` starého roku a `dat_trzby` nového. Je to přípustné: řada je logická a prokazatelná (rezervace má `pridelen`).
- `n > 9 999 999` → `RadaVycerpana`, prodej stojí do nového roku nebo nového Z (prakticky nenastane).

---

## 4. Kontrola hodin (D-d)

### 4.1 Vstupy (čtené v téže transakci jako přidělení)

| Vstup | Zdroj | Poznámka |
|---|---|---|
| `minCasKodu` | konstanta `MIN_CAS_KODU_S` v `core` (kap. 4.7) | místo `BUILD_EPOCH_S` |
| `posledniCasDb` | `posledniCasDb` (max `trzba.dat_trzby`, `cislo_dokladu.pridelen`) s výjimkou intervalu potvrzení [P2] | QR rezervace má čas, tržbu ještě ne |
| `posledniDatPrij` | `Trzba.posledniDatPrij` (jen `POTVRZENA`) | v PR 5 vždy `null`, plní PR 6 |
| `rokyRadDb` | `rokyRad` (všechna Z) s výjimkou intervalu potvrzení | potvrzený rok z vlastní DB |
| `rokyOdlozenych` | `PokladnaCore.rokyOdlozenych` = roky `ODLOZENA_RADA` z poslední `nactiVolbuZ` v tomto běhu | při prodeji se odložené DB **nečtou** (`24` bz S3, výkon); kap. 4.3 |
| `stavyTrezoru` | `StavRadyTrezor` (načteno) | jen PRODUKCE |
| `casFs` | [P1 A] `trezor.casFs` (načteno spolu se stavy) | jen při P1 A |
| `potvrzeni` | `posledniTypuSPrefixem(NEVEROHODNY_CAS, 'potvrzeno;')` | [P2 A] |

### 4.2 Pravidla (pořadí; první zásah rozhoduje)

| # | Podmínka | Výsledek | `potvrditLze` |
|---|---|---|---|
| 1 | `rok(ted) ∉ 2026..2099` | `ROK_MIMO_ROZSAH` | ne |
| 2 | `ted < minCasKodu` | `PRED_VERZI_APLIKACE` | ne |
| 3 | `ted < posledniCasDb − 300` | `PRED_POSLEDNIM_ZAZNAMEM` | **ano** [P2] |
| 4 | `posledniDatPrij ≠ null ∧ rok(ted) > rok(posledniDatPrij) + 1` | `ROK_ZA_CASEM_FS` (hodiny napřed) | ne |
| 5 | `ted < max(posledniDatPrij, casFs) − 300` | `PRED_CASEM_FS` (hodiny zpět proti času FS; [P1]) | ne |
| 6 | `rok(ted) < R` (kap. 4.3) | `ROK_PRED_POTVRZENYM` | **ano**, jen když R pochází jen z vlastních řad |
| – | odlehlé roky (kap. 4.3) | `Ok(odlehleRoky)` → `ODCHYLKA_CASU`, prodej pokračuje | – |

- Tolerance 300 s (`16` 6.2, korekce NTP). Pro čas FS stejná: odchylka > 120 s se hlásí zvlášť (`16` 5.13, PR 6/8), neblokuje.
- **PLAYGROUND:** stejná pravidla bez trezoru (stavy, čas FS). `JEN_OVERENI` kontrolu nespouští (prodej se odmítne dřív).

### 4.3 Potvrzený rok R a osamělý odlehlý rok (`24` 6.2, 14)

```
potvrzeneTrezor = { r : položky trezoru s rokem r mají ≥ 2 různá Z }
R = max(rokyRadDb ∪ rokyOdlozenych ∪ potvrzeneTrezor)
odlehleRoky = { s.rok : s ∈ stavyTrezoru, s.rok > rok(ted), s.rok ∉ potvrzene }
```

- **Osamělý odlehlý rok** (např. 2099 z jedné tržby se špatnými hodinami v dřívější DB) jen varuje: `ODCHYLKA_CASU("zdroj=TREZOR;rok=<r>")` nejvýš 1× za 24 h pro daný rok a `VarovaniProdeje.OdlehlyRokVTrezoru`. Prodej pokračuje (K15r). Ve volbě Z dál vylučuje své Z tvrdě (`24` 5.2, beze změny).
- **Odložené DB:** jejich roky se do R započítají, pokud byly v tomto běhu přečteny ve volbě Z. Pokrývá to nebezpečný případ: nová DB vedle odložené (`NOVA_DB`, ř. 3) vyžaduje volbu Z před prvním prodejem. **Navíc `zvolZ` odmítne volbu, je-li `rok(ted) < max(roky odložených DB z té volby)`** (`ZmenaZVysledek.NeverohodnyCas`). Volba Z tak nemůže proběhnout s hodinami vrácenými pod rok odložené DB. Restart procesu mezi volbou a prvním prodejem roky odložených zapomene; zbytkové riziko R2.

### 4.4 Doplňkový zdroj proti hodinám vráceným o rok po ztrátě DB [P1]

Problém (`24` 14, `op` 2. kolo): na jednom zařízení je v trezoru pro rok obvykle jen jedno Z. Potvrzený budoucí rok tak prakticky nevznikne, a po ztrátě DB s hodinami vrácenými o rok pravidla 1–6 nic nezachytí. Kolize `porad_cis` nehrozí (`RR` je jiné), škodou je **chybné `dat_trzby` v neměnných Datech**: o rok zpět je pod hranicí varování 5 (2 roky), FS ho tedy ani neoznačí. Varianty jsou v kap. 14 P1. Doporučeno **A**: nejvyšší čas FS v trezoru.

- PR 6 po `PRIJATO` zapíše `ulozCasFs(dat_prij)`, **jen když `|dat_prij − ted| ≤ 600 s`**. Dva nezávislé zdroje se tak shodují a jediná vadná odpověď (nebo hodiny mimo) nezablokuje prodej natrvalo.
- PR 5 čte `casFs` spolu se stavy řady a uplatní pravidlo 5.
- PR 7 implementuje úložiště. Do té doby (fake) je pravidlo na zařízení neaktivní, stejně jako ostatní funkce trezoru.
- Přežije poškození DB (Android i iOS) a přeinstalaci na iOS. Nepřežije odinstalaci na Androidu: tam zůstává onboarding (povinná otázka na dřívější používání).

### 4.5 Hodiny byly napřed a prodávalo se [P2]

Nález 18. Doporučeno **A**: `ProdejService.potvrdCasTelefonu()` (v UI za PINem, s textem „Zkontrolujte datum a čas; potvrzení se zapíše“).

- Povoleno jen po verdiktu `PRED_POSLEDNIM_ZAZNAMEM` nebo `ROK_PRED_POTVRZENYM` z vlastních řad (`potvrditLze`). Nikdy proti času FS, trezoru ani minimu kódu.
- Zapíše `NEVEROHODNY_CAS("potvrzeno;ted=<t>;maxDo=<m>")`, kde `m` = aktuální `posledniCasDb` (bez výjimek).
- Kontrola pak bere časy a roky z DB jen mimo interval `(t + 300, m]`, resp. roky `(rok(t), rok(m)]`. Do kontroly tedy nevstupují tržby vzniklé s hodinami napřed před potvrzením; pozdější záznamy ano (labely `posledniCasDb`, `rokyRad` s parametry).
- Číslování je bezpečné: řada budoucího roku zůstane a v tom roce bude pokračovat od svého `posledni`.
- **Chybné `dat_trzby` už vzniklých tržeb se nemění** (Data neměnná). Náprava (storno a nová tržba) je věc obsluhy; UI na to upozorní (fáze 4).

### 4.6 Audit a rate-limit

- `NEVEROHODNY_CAS("duvod=<D>;ted=<t>;mez=<m>")` nejvýš 1× za 10 min (`posledniTypuSPrefixem(…, 'duvod=<D>;')`). Opakované ťukání jinak zahltí audit.
- `ODCHYLKA_CASU("zdroj=TREZOR;rok=<r>")` 1× za 24 h pro rok.
- Čas v budoucnosti u posledního záznamu = mimo okno → zapsat (vzor `24` 7.1).

### 4.7 Minimální čas kódu [D]

`MIN_CAS_KODU_S` = 1. 12. 2026 00:00 Europe/Prague, konstanta v `core` (`commonMain`). Aktualizuje se při vydání: položka checklistu v `21`, test hlídá, že konstanta není starší než 400 dní od data v `version.properties` (nebo jen ruční krok – rozhodne koder s `21`). Generování z času buildu se nepoužije (reprodukovatelnost). Zastaralá konstanta jen oslabí pravidlo 2, nic nerozbije.

---

## 5. Prodej

### 5.1 Validace vstupu (čistá, mimo transakci) [D]

| Pravidlo | Chyba |
|---|---|
| `celkem` 1 … 9 999 999 999 hal. (prodej), storno `castka` 1 … stejně | `CASTKA_MIMO_ROZSAH` |
| QR: `0 ≤ castHotove < celkem` (část převodem > 0, CHECK `castka_qr > 0`) | `CAST_HOTOVE_NEPLATNA` |
| položky ≤ 200 | `PRILIS_POLOZEK` |
| položka: `nazev` po ořezu 1–100 znaků bez řídicích znaků; `mnozstviTisicin ≠ 0`, \|m\| ≤ 99 999 000; `cenaCelkem` = zaokrouhlení `m × cena / 1000` (polovina od nuly) | `POLOZKA(i)` |
| položky neprázdné → `Σ cenaCelkem == celkem` (slevová položka se zápornou cenou je povolená) | `SOUCET_POLOZEK` |
| prodej jen částkou → položky prázdné (výchozí popis řeší účtenka, `06` 5.3) | – |

Stejný validátor platí pro položky rezervace (trigger `rezervace_polozka_kontrola` je jen pojistka).

### 5.2 Hotově (T1)

```kotlin
suspend fun prodejHotove(polozky, celkem) = validace(polozky, celkem) ?: transakce({
    // predProdejem (overZarizeniProProdej + hodiny) volá prideleni jako první krok.
    // Data se sestaví z konfigurace a ČASU přidělení PŘED zápisem čísla, aby chyba konfigurace číslo nespotřebovala:
    // prideleni proto dostane lambdu `sestavData(k, porad)` volanou mezi krokem 5 a 6 (kap. 3.5)
    when (val p = prideleni(HOTOVE) { k, porad -> DataTrzby.sestav(k.pokladna, porad, k.ted, celkem.hodnota) }) {
        is Prideleni.Ok -> {
            trzbaQueries.vlozit(prostredi, PRODEJ, p.porad, p.k.pokladna…, datTrzby = p.k.ted, celkem, castkaHotove = celkem,
                                castkaQr = 0, dataXml = p.data, puvodni = null, vytvoreno = p.k.ted)
            val id = trzbaQueries.vlozenoId().executeAsOne()
            polozky.forEachIndexed { i, x -> polozkaQueries.vlozit(id, i + 1L, x…) }
            Ok(NovaTrzba(TrzbaId(id), p.porad, p.k.ted, p.k.varovani)).sPoCommitu(p.stavRady)
        }
        is Prideleni.Odmitnuto -> p.vysledek
        is Prideleni.RestartRady -> RestartRadyInterni(p.rozdil)
    }
}, poCommitu = { stavRady.poCommitu(it.stav); poVznikuTrzby.poVzniku(it.id) })
```

`prideleni` tedy přijímá volitelnou funkci `sestavData`. Když vrátí `null`, `prideleni` vrátí `NeplatnaData` ještě před `zalozitRadu`. Číslo se sestaví „na zkoušku“ z `n`, které se teprve zapíše; pořadí v kap. 3.5.

### 5.3 QR: rezervace, Zaplaceno, Zrušit (T2, T2a, T2b; N3)

**T2 `rezervujQr(polozky, celkem, castHotove)`:**

1. validace (kap. 5.1);
2. v transakci: existuje-li otevřená rezervace (`otevrenaRezervace`) → `RezervaceExistuje(porad)` (index `cislo_jedna_rezervace` je pojistka);
3. `prideleni(QR)` (bez Dat, číslo `REZERVOVANO`);
4. `vlozitRezervaci(porad, castka_qr = celkem − castHotove, celkem)`, položky `vlozitRezervacniPolozku`;
5. po commitu: `stavRady.poCommitu` (číslo bylo vydáno v QR, i když může propadnout) a `rezervaceTohotoBehu += porad`.

**T2a `zaplacenoQr(porad, celkem, castHotove)`:**

1. v transakci `predProdejem()` [MERGE] – kryje i rezervaci přišlou s klonem (prodej stojí do vyřešení, `24` 14);
2. `rezervace(porad)`, jinak `RezervaceNeplatna`;
3. `celkem == r.celkem ∧ celkem − castHotove == r.castka_qr`, jinak `NesouladCastky` (nic se nemění);
4. Data z **aktuální** konfigurace a `ted` (= okamžik potvrzení, `06` 5.2 bod 3), `porad` z rezervace; `NeplatnaData` → rezervace zůstává;
5. `pouzitRezervaci(porad, uzavren = ted)` (počet řádků 1), `trzba.vlozit(castka_hotove = castHotove, castka_qr = r.castka_qr, dat_trzby = ted)`, položky z `rezervacniPolozky` → `polozka`, `smazatRezervacniPolozky(porad)` (trigger D3 to dovolí až po uzavření čísla);
6. po commitu: `poVzniku(id)`, `rezervaceTohotoBehu -= porad`, přepočet trvalých upozornění (zmizí `NedokoncenaQr`).

Trezor se při T2a nezapisuje: číslo se zapsalo už při T2.

**T2b `zrusQr(porad)`:** bez `predProdejem`. Zrušení nic neeviduje a musí jít i při rozhodnutí nebo nevěrohodných hodinách.

- `propadnout(porad, uzavren = ted, duvod)`, kde `duvod` = `ZRUSENO`, je-li `porad ∈ rezervaceTohotoBehu`, jinak `NEDOKONCENO` [D];
- `smazatRezervacniPolozky`, `CISLO_PROPADLO("porad=<p>;duvod=<d>")`;
- neexistující nebo uzavřená → `RezervaceNeplatna`.

`ted` se tu bere bez kontroly hodin. `uzavren` je jen údaj evidence propadlých čísel a nemá vliv na Data.

**Kombinovaná platba:** `castHotove = celkem` je prodej hotově, ne QR. Změna částky = `zrusQr` + nová `rezervujQr` (`16` 6.3).

### 5.4 Rezervace po pádu, s klonem, s restartem

| Situace | Chování |
|---|---|
| rezervace z minulého běhu (po pádu, zavření) | trvalé `NedokoncenaQr` (2b, beze změny); UI nabídne dokončit (`zaplacenoQr`, `dat_trzby` = teď, UI ukáže `pridelen`, `22` 15 ke N-e) nebo zrušit (`NEDOKONCENO`) |
| rezervace vzniklá v tomto běhu | **nehlásí se** jako `NedokoncenaQr`: `obnovOdvozenaUpozorneni` vynechá `rezervaceTohotoBehu` (nález 19). Přepočet po T2a/T2b ji odstraní |
| rezervace přišlá s klonem (`JINA_INSTALACE`, `ZNACKA_CHYBI`) | do vyřešení: Zaplaceno stojí (`predProdejem`), Zrušit jde. Při `zvolZ`: `puvodniProdava = true` → v téže transakci propadne (`NEDOKONCENO`); `false` → zůstane a klon ji smí dokončit (`24` 14, ke S3) |
| rezervace a `RESTART_RADY` (DB je starší kopie) | při `zvolZ` vždy propadne (`NEDOKONCENO`) [D]: číslo bylo přiděleno před kopií a ztracená DB ho mohla už evidovat. Zaplacení by poslalo duplicitní `porad_cis` s jinými Daty |
| rezervace a `NOVA_DB` | nová DB je prázdná, rezervace v ní není |
| rezervace a změna Z v nastavení | zůstane (číslo je legitimní); dokončení evidují starým Z |

### 5.5 Storno (T3)

`storno(puvodni, castka, zpusob, polozky)` (`03` 2.3, `17` kap. 7):

1. validace (`castka > 0`, položky storna volitelné, záporné `mnozstviTisicin` povolené, `Σ = −castka`);
2. v transakci: `podleId(puvodni)` → `PUVODNI_NEEXISTUJE` / `NENI_PRODEJ` (storno storna nejde); `celk + sumaStoren − castka < 0` → `PREVYSUJE_ZBYTEK` (trigger `trzba_storno` je pojistka); `stav_eet = ODMITNUTA` podle [P3];
3. `prideleni(STORNO)` s Daty: `celk_trzba = −castka`, `dat_trzby` = teď (okamžik vrácení peněz), **aktuální** `eic_popl`, `id_jednotky`, `id_pokl` (podle místa a zařízení vrácení, `03` 2.3);
4. `trzba.vlozit(typ = STORNO, castka_hotove = −castka` při `HOTOVE`, jinak `0`; `castka_qr = −castka` při `PREVOD`, jinak `0`; `puvodni_trzba_id = puvodni)`; položky;
5. po commitu jako T1.

Bez technické vazby v Datech (`03` 2.3). Vazba je jen `puvodni_trzba_id`. Storno přes rok je povolené (N11, dopad na roční mazání fáze 4). PIN je věc UI.

### 5.6 Data: sestavení, kontrola, limit

```kotlin
fun DataTrzby.sestav(p: Pokladna, porad: String, datTrzby: Long, celkem: Long): String? {
    val d = TrzbaData(p.eicPopl, p.idJednotky, p.idPokl, porad, datTrzby, celkem)     // nepovinné atributy v1 nikdy
    val xml = EetXml.dataElement(EetXml.dataAttributes(d))                           // jednou; uloží se a nemění
    if (xml.encodeToByteArray().size > 2048) return null                             // CHECK data_xml
    return if (EetPriprava.kontrolaDat(xml) == null) xml else null                   // [P6 A]: tatáž kontrola jako priprav
}
```

- `EetFormat.amount` hází `IllegalArgumentException` mimo rozsah. Validace kap. 5.1 to vylučuje; zachycení → `NeplatnaData`.
- Data nepotřebují nic z certifikátu. Shodu EIČ v konfiguraci a v certifikátu hlídá PR 4 (varování).
- **Limit 12 000 B:** obálku měří až `priprav` (PR 6). Data jsou ≤ 2 048 B. **Požadavek na PR 4:** import odmítne certifikát, se kterým by obálka s Daty 2 048 B a podpisem RSA 2048 přesáhla 12 000 B (test s fake signerem přes `EetPriprava`). Hrubě to odpovídá DER nad ~5 500 B; dnes CHECK dovoluje 8 192 B (nález 15).
- **Invariant serializace** (`20` kap. 8): změna `EetXml.dataElement`/`escapeAttr` potřebuje test proti uloženým Datům. PR 5 přidá `DataTrzbyTest`: `data_xml` z `prodejHotove` == `EetXml.dataElement(...)` bajtově, `dat_trzby` == `PragueTime.format(ted)`, `MiniXml.parse` vrátí atributy shodné se sloupci.

### 5.7 Stavy po PR 5

Číslo dokladu a rezervace:

```mermaid
stateDiagram-v2
  [*] --> POUZITO: hotově / storno (T1, T3: tx s tržbou)
  [*] --> REZERVOVANO: QR zobrazen (T2: + rezervace_qr, rezervace_polozka)
  REZERVOVANO --> POUZITO: Zaplaceno (T2a: tx s tržbou, položky přesunuty)
  REZERVOVANO --> PROPADLO: Zrušit v tomto běhu (ZRUSENO)
  REZERVOVANO --> PROPADLO: Zrušit po pádu / klon „originál prodává“ / restart řady (NEDOKONCENO)
  POUZITO --> [*]
  PROPADLO --> [*]
```

Tržba (PR 5 vytváří jen vstupní přechod; zbytek automatu `16` kap. 5.1 je PR 6):

```mermaid
stateDiagram-v2
  [*] --> CEKA: prodej / Zaplaceno / storno – data_xml jednou, bez pokusu
  CEKA --> [*]: dál PR 6 (POTVRZENA, ODMITNUTA)
```

---

## 6. Volba Z a `id_pokl`

### 6.1 Situace

| Situace | Vstup | Zápis | Audit |
|---|---|---|---|
| první konfigurace PRODUKCE (onboarding), bez rozhodnutí (ř. 7/8) | `nactiVolbuZ(rucne)` | `zalozPokladnu` (Z ∈ `volnaZ`) | `ZMENA_POKLADNY("prvni;z=-><b>;rucne=…;drivePouzivano=<0/1>")` |
| první konfigurace s `NOVA_DB` (ř. 3, 4 – např. iOS přeinstalace) | `nactiVolbuZ(r, rucne)` | `zalozPokladnu` vyřeší i rozhodnutí | `ROZHODNUTI_ZARIZENI("situace=<s>;duvod=NOVA_DB;volba=NOVE_Z;z=-><b>;…")` |
| klon (`JINA_INSTALACE`, `ZNACKA_CHYBI`) | `nactiVolbuZ(r, rucne)` | `zvolZ` + nová `instalace` | `KLON_INSTALACE("situace=<s>;duvod=<D>;volba=NOVE_Z;z=<a>-><b>;puvodniProdava=<0/1>;idPokl=<NOVE/BEZE_ZMENY>")` |
| `RESTART_RADY` (krok 7 nebo přidělení) | `nactiVolbuZ(r, rucne)` | `zvolZ` | `RESTART_RADY("situace=<s>;duvod=RESTART_RADY;volba=NOVE_Z;z=<a>-><b>")` |
| změna Z v nastavení | `nactiVolbuZ(rucne)` | `zvolZ` | `ZMENA_POKLADNY("z=<a>-><b>;…")` |
| „tentýž telefon“ | 2c `potvrdPuvodniTelefon` | beze změny | 2c |
| PLAYGROUND | – | `zalozPokladnu(null, …, z = 0)`; `zvolZ` → `Nepovoleno` | `ZMENA_POKLADNY("prvni;z=->0")` |

[D] **Volba bez rozhodnutí** (`24` 14, poslední řádky; nález 14) používá stejné čtení pod zámkem záznamu (`volbaPodZamkem` s `r = null`): vlastní DB, trezor, odložené DB, ruční vyloučení. Varianta „ř. 7/8 s neprázdnými `stavyRady` → `NOVA_DB`“ se nepoužije: měnila by detekci 2c a stavy v trezoru se do volby započítají tak jako tak.

### 6.2 Ruční vyloučení a neúplnost ([K3 A], [K6])

- `RucniVylouceni.drivePouzitaZ` → `VyloucenaZ(z, rok = null, ZdrojZ.OBSLUHA, tvrda = true)`. **Nová hodnota `ZdrojZ.OBSLUHA`** je aditivní (výčet v Kotlinu, ne v DB).
- `posledniCislo` (formát `RRZNNNNNNN`, jinak `NeplatneUdaje`) → Z z něj tvrdě, je-li `2000 + RR ≥ aktuální − 1`.
- Ruční vyloučení se zapíší do auditu volby (`rucne=3,5;posledni=2730000123`). `nactiVolbuZ` je čte zpět (`rucneVyloucenaZ`, roky ≥ aktuální − 1) jako `OBSLUHA`. Zadané údaje se tak neztratí při další změně Z [D].
- **Onboarding PRODUKCE:** otázka „Používali jste aplikaci dříve?“ nemá výchozí odpověď (`drivePouzivano: Boolean` povinné). „Ano“ bez zadaných Z a čísla → volba je neúplná a vyžaduje `potvrzeniNeuplne = true`.
- `Volba.uplne == false` a `potvrzeniNeuplne == false` → `VyzadujePotvrzeni`; UI pak Z automaticky nenabídne (`navrhZ` se nezobrazí jako výchozí).

### 6.3 Transakce „nové Z“ (`zvolZ`)

```kotlin
suspend fun zvolZ(volba, z, idPokl, odp): ZmenaZVysledek = try {
    if (prostredi != PRODUKCE || rezim != PLNY) return Nepovoleno
    val t = volba.token
    // trezor čerstvě, mimo dispečer (jako potvrdPuvodniTelefon): značka, alias aktivního certifikátu, stavy řady
    val (aktivni, inst) = withContext(zapis.dispatcher) { ZdrojDetekceDb(db, brana).let { it.aktivniAlias() to it.instalace() } }
    val cteni = withContext(Dispatchers.IO) { CteniTrezoru(znacka, alias(aktivni, inst), stavyRady) }
    val v = withContext(zapis.dispatcher) {
        if (t.r !== _rozhodnuti.value || t.generace != generaceVolby) return@withContext Neaktualni     // [MERGE] identita r
        val ted = ted()
        val p = zapis.zapisovaTransakce {
            // 1. rozhodnutí stále platí (stejný důvod a situace) – čerstvé vstupy (op S7)
            if (t.r != null && !platiStale(t.r, cteni, aktivni)) return@zapisovaTransakce Neaktualni
            // 2. volnaZ znovu V TRANSAKCI [MERGE]: vlastní DB + čerstvé stavy trezoru + snímek odložených z tokenu + ruční
            val vol = Volba.prepocet(vlastniDb(this, t.rok), cteni.stavy, t.odlozeneNalezy, t.rucne + rucneZAuditu(this))
            if (vol.volnaZ.isEmpty()) return@zapisovaTransakce ZVycerpano
            if (z !in vol.volnaZ) return@zapisovaTransakce ZNeniVolne
            if (!vol.uplne && !odp.potvrzeniNeuplne) return@zapisovaTransakce VyzadujePotvrzeni
            // 3. hodiny: rok(ted) ≥ max(rok odložených z tokenu) a kontrola kap. 4 bez přidělení
            kontrolaHodinProVolbu(ted, t)?.let { return@zapisovaTransakce NeverohodnyCas(it) }
            // 4. id_pokl: „originál prodává dál“ → nové a jiné než dosavadní; formát STRING20
            val stare = pokladna()!!
            if (odp.puvodniProdava == true && idPokl == stare.idPokl) return@zapisovaTransakce IdPoklMusiBytNove
            // 5. zápisy
            val klon = t.r?.duvod in setOf(JINA_INSTALACE, ZNACKA_CHYBI)
            val novaInst = if (klon) Uuid.random().toString() else null
            novaInst?.let { dbInfoQueries.novaInstalace(it) }
            konfiguraceQueries.zmenitZarizeni(z, idPokl, ted)
            otevrenaRezervace()?.let { rez ->
                if ((klon && odp.puvodniProdava == true) || t.r?.duvod == RESTART_RADY) propadnoutRezervaci(rez, NEDOKONCENO, ted)
            }
            // 6. audit vyřešení; situace u CIZI_ZNACKA z NOVÉ instalace (24 kap. 7.3), jinak r.situace
            AuditProdeje.noveZ(this, t.r, situaceAuditu(t.r, cteni.znacka, novaInst ?: inst), stare.z, z, odp, ted)
            Zmeneno(false)
        }
        if (p is Zmeneno) {
            _rozhodnuti.value = null; generaceVolby++
            krok7 = krok7.sZnackou(if (t.r != null) CEKA_BLOKUJE else krok7.znacka, audit = null)
            aktualizujUpozorneniZarizeni(); obnovOdvozenaUpozorneni()
        }
        p
    }
    if (v is Zmeneno && t.r != null) Zmeneno(zkusZapsatZnacku()) else v          // značka AŽ PO commitu (op N-V1)
} catch (e: CancellationException) { throw e } catch (e: DbZavrenaException) { Zavreno } catch (e: Exception) { Chyba(e::class.simpleName ?: "?") }
```

- **Pořadí** transakce vyřešení → `_rozhodnuti = null` → značka platí beze změny podle `24` 7.1. Dokud značka není zapsaná, prodej stojí (`CEKA_BLOKUJE`), zápis se opakuje v běžícím procesu. Po restartu se u `ZNACKA_CHYBI` a ř. 3 otázka položí znovu (fail-closed, `24` 7.1). U `CIZI_ZNACKA` audit s novou instalací potlačí opakovanou otázku a značka se zapíše při dalším `otevri`.
- **`platiStale`:** pro `NOVA_DB`, `JINA_INSTALACE`, `ZNACKA_CHYBI` = `krokZarizeni(this).znovu(…)` vrátí stejné `(duvod, situace)`. Pro `RESTART_RADY` = `porovnejRadu(cteni.stavy, radyDb, r.aktualniZ, r.rok)` je neprázdné, nebo rozdíl z přidělení stále platí (`posledni` v DB < trezor).
- **`generaceVolby`** (interní `Long` na dispečeru) se zvýší po každé změně Z. Starší token volby bez rozhodnutí (nastavení) je pak neaktuální.
- **Změna Z v PRODUKCI jinudy nejde:** `upravPokladnu` Z nemá, `ulozitPokladnu` zakazuje Z15b, triggery `pokladna_z_*` hlídají prostředí.

### 6.4 `id_pokl` (`22` Q6 A, O2) [P4]

- Výchozí hodnota pro onboarding: podle [P4]. Doporučeno `MOBIL-` + 4 náhodné znaky `[A-Z0-9]` (STRING20, `EetValidation.STRING20`).
- Klon, „originál prodává dál = ano“: `id_pokl` musí být nové a ≠ dosavadní. UI předvyplní novou náhodnou hodnotu, **nikdy odvozenou ze Z** (ke N3).
- Klon, „ne“: `id_pokl` beze změny. UI upozorní, že na originálu se už prodávat nesmí (`24` 14, ke S4).
- Onboarding dovolí zadat `id_pokl` používané jinde (`24` 14). `upravPokladnu` mění `id_pokl` kdykoli s auditem `ZMENA_POKLADNY("pole=id_pokl")`.

### 6.5 První konfigurace (`zalozPokladnu`)

1. `pokladna()` existuje → `Nepovoleno`; v `JEN_OVERENI` je konfigurace dovolená (ověřovací zprávy) a Z = 0.
2. PRODUKCE: `krok7.znacka == CEKA_BLOKUJE` bez rozhodnutí (ř. 7/8) → nejdřív `zkusZapsatZnacku()`. Neúspěch → `ZnackaNezapsana`, nic se nezapíše (`24` 14, op S2).
3. Rozhodnutí ≠ `null` je přípustné jen `NOVA_DB` (onboarding ho vyřeší). Jiný důvod → `Neaktualni`, UI nejdřív vyřeší dialog.
4. Validace `UdajePokladny`: EIČ formát a kontrolní součet (`16` 4.3 „Validace v aplikaci“), `id_jednotky` 1…999 999 999 (poslední cifra 1–4 jen varování, `EetValidation.idJednotkyLooksAssigned`), `id_pokl` STRING20, mezní doba 2 000–20 000.
5. V transakci (PRODUKCE): kroky 1–3 z kap. 6.3, `zalozitPokladnu`, audit (`ROZHODNUTI_ZARIZENI` při `NOVA_DB`, jinak `ZMENA_POKLADNY("prvni;…")`). Při `NOVA_DB` pak `zkusZapsatZnacku()`.

### 6.6 Vyčerpání Z (O15) [P5]

`volnaZ` prázdné (i bez měkkých) → `ZVycerpano`, prodej stojí srozumitelným stavem. Úniková cesta podle [P5]. Doporučeno A: v1 žádná, jen podpora a export logu. Devět změn Z za rok je mimo běžný provoz.

---

## 7. Propadlá čísla

- **Kdy vzniká mezera:** jen `PROPADLO` u čísla QR. Hotově a storno přidělují číslo ve stejné transakci jako tržbu, `cislo_z_rady` vylučuje přeskočení. Invariant pro každou řadu: `count(cislo_dokladu) = posledni` a každé číslo je `POUZITO`, `PROPADLO` nebo jediné `REZERVOVANO`.
- **Důvody** [D] (nález 20): `ZRUSENO` = obsluha zrušila rezervaci vzniklou v tomto běhu; `NEDOKONCENO` = rezervace z minulého běhu zrušená obsluhou, nebo propadlá při „novém Z“ (klon, restart); `OBNOVA_ZALOHY` = fáze 4.
- **Evidence:** `cislo_dokladu` (porad, `pridelen`, `uzavren`, důvod) + `rezervace_qr` (`castka_qr`, `celkem`; nemaže se) + audit `CISLO_PROPADLO`. Položky rezervace se mažou (D3). Částka a čas tedy zůstávají, popis zboží ne [D]: postačí pro prokázání mezery (`06` kap. 6).
- **Dotaz:** `ProdejService.propadlaCisla(od, doExkl)` nad `propadlaVObdobi` (podle `uzavren`).
- **Export (fáze 4):** CSV propadlých čísel (porad, důvod, přiděleno, uzavřeno, částka QR, celkem; neutralizace vzorců) a přehled řad (rok, Z, posledni, počty podle stavu) jako důkaz logické řady. Dotaz na FS č. 3 (`16` kap. 15) trvá.

---

## 8. Audit

Formát `detail`: `klic=hodnota` oddělené `;`, ASCII, ≤ 200 znaků, klíče z povoleného seznamu (`AuditProdeje`). Nikdy EIČ, IČO, IBAN, instalace, značka, alias ani Data. `porad_cis` a Z smějí (jsou na účtence).

| Typ | Detail | Kdy | Rate-limit |
|---|---|---|---|
| `NEVEROHODNY_CAS` | `duvod=<D>;ted=<t>;mez=<m>` | odmítnutí kontrolou hodin | 1× / 10 min pro důvod |
| `NEVEROHODNY_CAS` | `potvrzeno;ted=<t>;maxDo=<m>` | [P2 A] potvrzení obsluhou | – |
| `ODCHYLKA_CASU` | `zdroj=TREZOR;rok=<r>` | osamělý odlehlý rok | 1× / 24 h pro rok |
| `RESTART_RADY` | `zjisteno;rok=<r>;z=<z>;vDb=<n>;vTrezoru=<m>` | (b) v přidělení | jednou (další prodej stojí dřív) |
| `CISLO_PROPADLO` | `porad=<p>;duvod=<ZRUSENO\|NEDOKONCENO>` | T2b, propadnutí při „novém Z“ | – |
| `ROZHODNUTI_ZARIZENI` / `KLON_INSTALACE` / `RESTART_RADY` | `situace=<16hex>;duvod=<D>;volba=NOVE_Z;z=<a>-><b>[;puvodniProdava=0\|1][;idPokl=NOVE\|BEZE_ZMENY][;neuplna=1][;rucne=<z,…>][;posledni=<porad>]` | vyřešení rozhodnutí novým Z | – |
| `ZMENA_POKLADNY` | `prvni;z=-><b>;drivePouzivano=0\|1[;rucne=…]` / `z=<a>-><b>[;…]` / `pole=<eic,id_jednotky,id_pokl,mezni_doba>` | konfigurace | – |
| `TREZOR_NEDOSTUPNY` | `op=STAVY;kod=<k>` (stávající), `op=ZAPIS_RADY;kod=<k>` (nové) | načtení/zápis stavu řady | 1× / 24 h (stávající pravidlo) |

- Typ vyřešení podle důvodu odpovídá `24` 7.1 a labelu `nevyresenyKlon`: prefix `situace=` znamená „vyřešeno“.
- Běžný prodej a storno audit nepíší: evidencí je tržba sama.
- Test `AuditProdejeTest`: každý detail odpovídá regexu `^[a-zA-Z]+(=[A-Za-z0-9_,.:>-]*)?(;[a-zA-Z]+(=[A-Za-z0-9_,.:>-]*)?)*$` a neobsahuje EIČ ani instalaci z fixture.

---

## 9. Prostředí (R1, R8, R22)

| | PLAYGROUND `PLNY` (debug) | PLAYGROUND `JEN_OVERENI` (release, vývojářský režim) | PRODUKCE |
|---|---|---|---|
| Z | 0 (triggery `pokladna_z_*`, `rada_z_prostredi`) | 0, jen konfigurace | 1–9 jen přes volbu |
| `ProdejService` | plně | **vše `JenOvereni`**, DB se nedotkne; pojistky `trzba_vznik`, `rada_jen_plny`, `cislo_jen_plny` | plně |
| `overZarizeniProProdej` | nic neblokuje | – | rozhodnutí, značka, K5 |
| kontrola hodin | bez trezoru | – | vše |
| trezor (stavy, čas FS) | nečte ani nezapisuje (`StavRady.z ∈ 1..9`) | – | čte a zapisuje |
| volba Z | – (`Nepovoleno`) | – | kap. 6 |
| odeslání | PR 6 (PG) | ověřovací zprávy (O12, mimo PR 5) | PR 6; do fáze 5 blokace `PROSTREDI_NEPOVOLENO` (B-2) – tržby vznikají a čekají |

`trzba.prostredi` = `PokladnaCore.prostredi`, trigger `trzba_vznik` ho porovná s `db_info`.

---

## 10. Souběh

- **Zápisy** běží sériově na `zapis.dispatcher` (`limitedParallelism(1)`) v `zapisovaTransakce`. Pojistky v DB: `cislo_jedna_rezervace`, PK `porad_cis`, `rada_neklesa`, `cislo_z_rady`, `trzba_porad_cis`.
- **`overZarizeniProProdej` uvnitř transakce na dispečeru:** `_rozhodnuti` a `krok7` se mění jen na dispečeru (`24` 8). Mezi kontrolou a přidělením tak nemůže vzniknout rozhodnutí (bez TOCTOU) [MERGE].
- **Pořadí zámků:** zámek záznamu registru → zápisový dispečer (`otevri` → `opakujKrok7`; `nactiVolbuZ` → čtení). Prodej bere **jen** dispečer. Trezor se čte před vstupem na dispečer (výjimka 2c `opakujKrok7` zůstává). Opačné pořadí nikde nevzniká.
- **`zvolZ` × prodej:** obojí na dispečeru. Prodej před `zvolZ` dostane `ZarizeniNeovereno`, po něm (do zápisu značky) `ZNACKA_NEZAPSANA`.
- **`zvolZ` × `nactiVolbuZ` × odložení:** token nese snímek odložených. Nové odložení znamená poškození, tedy zavření instance → `Zavreno`. `generaceVolby` zneplatní starý token.
- **`zavri()`:** brána → kontrola na pozadí → `stavRady.dokonci()` → zavření driveru na dispečeru. Rozběhnutá prodejní transakce doběhne, nová skončí `DbNedostupna`. **`nactiVolbuZ` čte pod zámkem záznamu a `zavri` ho bere také**, takže zavření na čtení počká (`24` 14 „`BranaDb` počítá i `nactiVolbuZ`“ – splněno zámkem, test).
- **Trezor:** zápis stavu řady je sloučený a jeden naráz. Paměťové maximum se mění jen na dispečeru (v `poCommitu` přes `withContext(dispatcher)` nebo atomicky).
- **`rezervaceTohotoBehu`** a `rokyOdlozenych` se mění jen na dispečeru (`nactiVolbuZ` předá roky přes `withContext(zapis.dispatcher)`).

---

## 11. Testy

Společné testy (`commonTest`) běží na JVM (`JdbcSqliteDriver`), iOS simulátoru a Android zařízení. Hodiny, trezor (`FakeTrezor` + `casFs` při P1 A) a háček PR 6 jsou fake. Korutiny `TestScope`.

**Invariant prodeje** (pomocník `InvariantRady`): pro každou řadu `count(cislo_dokladu) = posledni`; nejvýš jedno `REZERVOVANO`; každá tržba má číslo `POUZITO` správného účelu; `data_xml` odpovídá sloupcům (parsováním). Kontroluje se po každém testu prodeje.

| Třída | Co ověřuje |
|---|---|
| `PrideleniCislaTest` | formát (`formatPoradCis` = CHECK `printf` na vzorku), souvislost 1…n, přechod roku 31. 12. 22:59:59 / 23:00:00 UTC (CET) a letní čas, první číslo nového roku = 1, Z = 0 v PG a 1–9 v PRODUKCI, `n = 9 999 999` → další `RadaVycerpana`, trigger `cislo_z_rady` (staré i přeskočené číslo → ABORT) |
| `PrideleniTrezorTest` **[MERGE]** | trezor `(rok, Z, 10)`, DB 5 → `RestartRady`, žádné číslo ani prázdná řada, audit `RESTART_RADY(zjisteno)`, `rozhodnutiZarizeni.duvod = RESTART_RADY`, další prodej `ZarizeniNeovereno`; **cesta po potlačení `CIZI_ZNACKA`** a **cesta po `potvrdPuvodniTelefon`** (krok 7 restart nekontroloval → přidělení odmítne); jiný rok nebo Z v trezoru nevadí; budoucí neověřený rok nevadí; trezor `Nedostupny` → prodej projde + audit `op=STAVY` (rate-limit); PG → `cteniStavu == 0`, `zapisyStavu == 0` |
| `StavRadyZapisTest` | po commitu `ulozStavRady` jen PRODUKCE, rok = `rok(ted)`; selhání/výjimka zápisu prodej neruší, audit `op=ZAPIS_RADY`; sloučení (10 rychlých prodejů → nejvýš 2 zápisy, poslední = max); `zavri()` počká; QR rezervace zapíše, Zaplaceno ne |
| `OverZarizeniProdejTest` **[MERGE]** | hotově, QR rezervace, Zaplaceno, storno: při rozhodnutí, `CEKA_BLOKUJE` a K5 (čtení i značka) → `ZarizeniNeovereno(duvod)` a **evidence beze změny** (SHA-256 tabulek evidence); Zrušit QR projde; PG nikdy neblokuje; souběh: rozhodnutí vystavené na dispečeru mezi dvěma prodeji → druhý odmítnut |
| `KontrolaHodinTest` (čistá) | každý řádek tabulky 4.2 a pořadí; hranice 300 s; R z řad, z odložených, z trezoru (2 různá Z) a jeho nepotvrzení (1 Z); odlehlý rok → `Ok(odlehle)`; `potvrditLze` jen u ř. 3 a 6 (z vlastních řad); [P2 A] interval potvrzení; [P1 A] `casFs` |
| `KontrolaHodinDbTest` | `NeverohodnyCas` → žádné číslo ani tržba, **audit commitnutý** (nález 2), rate-limit 10 min a budoucí čas; `ODCHYLKA_CASU` 1×/24 h; `potvrdCasTelefonu` jen po povoleném důvodu, pak prodej projde a pozdější tržby se do kontroly započítají; `zvolZ` s `rok(ted) < rok odložené DB` → `NeverohodnyCas` |
| `ProdejHotoveTest` | Data bajtově = `EetXml.dataElement(EetXml.dataAttributes(…))`, `dat_trzby = PragueTime.format(ted)`, `castka_hotove = celkem`, položky v pořadí; validace kap. 5.1 (každé pravidlo); `NeplatnaData` (např. `id_pokl` mimo STRING20 přes poškozenou fixture) → **číslo se nespotřebuje**; `Nenakonfigurovano`; `JenOvereni` bez dotyku DB; háček PR 6 zavolán jednou po commitu, ne při odmítnutí |
| `QrRezervaceTest` | N3: rozpad uložen (`castka_qr`, `castka_hotove`), `celkem − castHotove ≠ castka_qr` nebo jiné `celkem` → `NesouladCastky`, nic se nezmění; druhá rezervace → `RezervaceExistuje`; Zaplaceno: tržba s `dat_trzby` = čas potvrzení, položky přesunuty, `rezervace_polozka` prázdná, `rezervace_qr` zůstala; Zrušit → `PROPADLO/ZRUSENO` + audit; dvojí Zaplaceno → `RezervaceNeplatna`; trigger `rezervace_polozka_kontrola` |
| `RezervacePoPaduTest` | nová instance → `NedokoncenaQr` s `pridelen`; dokončení i zrušení (`NEDOKONCENO`) upozornění odstraní; rezervace z tohoto běhu se jako `NedokoncenaQr` nehlásí ani po `otevri` z registru |
| `RezervaceKlonTest` | klon s otevřenou rezervací: Zaplaceno stojí, Zrušit jde; `zvolZ(puvodniProdava = true)` → propadne v téže transakci; `false` → zůstane a Zaplaceno projde; `RESTART_RADY` → propadne vždy |
| `StornoTest` | záporná tržba, `puvodni_trzba_id`, vlastní číslo účelu `STORNO`, `dat_trzby` = teď, aktuální `id_pokl` (po změně v nastavení), `castka_hotove`/`castka_qr` podle způsobu; částečné storno, součet storen = původní, nad zbytek → `PREVYSUJE_ZBYTEK`; storno storna → `NENI_PRODEJ`; storno přes rok; `ODMITNUTA` podle [P3] |
| `PropadlaCislaTest` | `propadlaCisla` vrací důvod, časy a částky; pořadí; období podle `uzavren`; invariant „mezery jen `PROPADLO`“ |
| `VolbaZZapisTest` **[MERGE: identita a `volnaZ` v transakci]** | `r !==` → `Neaktualni`; Z mezitím vyloučené (prodej starého Z s vyšším číslem v trezoru, ruční vyloučení) → `ZNeniVolne`; neúplná bez potvrzení → `VyzadujePotvrzeni`; klon → nová `instalace`, audit `KLON_INSTALACE(situace=…)`, `nevyresenyKlon == false`; `CIZI_ZNACKA` → situace z nové instalace, při selhání zápisu značky další `otevri` potlačí a značku zapíše; **značka až po commitu** (hák mezi commitem a zápisem); `ZNACKA_CHYBI` + selhání značky → po restartu otázka znovu; `puvodniProdava = true` se stejným `id_pokl` → `IdPoklMusiBytNove`; `RESTART_RADY` z přidělení → po novém Z prodej projde; vyčerpání → `ZVycerpano`; PG → `Nepovoleno`; `navrhZ` se seedovaným `Random` rovnoměrně z `volnaZ` |
| `ZJenPresVolbuTest` | každá cesta (onboarding, nastavení, rozhodnutí) mění Z jen s auditem; `upravPokladnu` Z nezmění; Z použité letos (DB, trezor) se nenabídne |
| `PrvniKonfiguraceTest` | ř. 7/8 `CEKA_BLOKUJE` → nejdřív zápis značky, při selhání `ZnackaNezapsana` a nic se nezapíše; `NOVA_DB` (ř. 3, 4) vyřešena onboardingem; `drivePouzivano = true` bez údajů → neúplná; poslední číslo účtenky vyloučí své Z; validace EIČ a `id_jednotky` |
| `ProdejSoubehTest` | 100 korutin (hotově, QR, Zaplaceno, Zrušit, storno) → čísla jedinečná a souvislá, invariant; prodej × `zavri()` → `DbNedostupna`, žádné částečné zápisy; CORRUPT za běhu (fake) → `DbNedostupna(POSKOZENA)`; `zavri()` během `nactiVolbuZ` počká (zámek) |
| `AuditProdejeTest`, `VypisyProdejTest` | formát detailů (kap. 8); `toString` výsledků, `Pokladna`, `UdajePokladny`, `RezervaceQr`, `NovaTrzba` a zachycený log bez EIČ, instalace, značky a Dat |
| `SchemaPr5Test` | 4 nové triggery: `JEN_OVERENI` odmítne řadu i číslo (i bez `db_info`), `cislo_z_rady`, `rezervace_polozka_kontrola` (NULL, 0, 101 znaků); zlatý seznam; `1.db` přegenerováno (`Schema1DbJvmTest`), `verifySqlDelightMigration` |
| `DataTrzbyTest` (+ `KontrolaDatTest` v `eet` při P6 A) | `EetPriprava.kontrolaDat` = výsledek kontroly v `priprav` na sadě vstupů (diferenciálně, `EetPripravaTest` sdílí vzorky); Data z core projdou `priprav` s fake signerem |
| `kontrola-sql.sh --samotest` | Z14c (povolená místa, zákaz v `zarizeni/`), Z15, Z15b, Z16 – pozitivní i negativní vzorky |
| `MereniProdejeTest` (opt-in) | doba transakce prodeje na Androidu 12 a iPhonu s ročním vzorkem dat (cíl < 20 ms bez trezoru) |

Na zařízení: `:core:connectedAndroidDeviceTest` (API 31, 35) a `:core:iosSimulatorArm64Test`. `:eet:jvmTest --rerun` při změně `eet` (P6 A), včetně `GoldenTest`. `EetXml.kt` se nemění, `verify_template.py` tedy není potřeba; spustí se kontrolně.

---

## 12. Commity, rozsah, agenti

Při [P7 A] (rozdělení):

**PR 5a `feat/core-prodej`**

| # | Commit | Obsah |
|---|---|---|
| 1 | `feat(eet): kontrola Dat bez podpisu` (P6 A) | `EetPriprava.kontrolaDat`, `priprav` ji volá; testy |
| 2 | `feat(core): schéma PR 5 – triggery a labely` | kap. 2.4, 2.5, `1.db`, `SchemaPr5Test` |
| 3 | `feat(core): číselná řada, stav řady v trezoru a kontrola hodin` | `PrideleniCisla`, `KontrolaHodin`, `StavRadyTrezor`, `BezpecnyTrezor.ulozStavRady`, důvod v `ZarizeniNeovereneException`, `vystavRestartRady`, P1/P2 podle rozhodnutí |
| 4 | `feat(core): ProdejService – hotově, QR, storno` | `ProdejServiceImpl`, `DataTrzby`, `AuditProdeje`, `PoVznikuTrzby`, `NedokoncenaQr` bez rezervací tohoto běhu |
| 5 | `chore(ci): kontrola přidělení čísla a transakcí` | Z14c, Z15, Z15b, Z16, samotest |

**PR 5b `feat/core-volba-z`**

| # | Commit | Obsah |
|---|---|---|
| 1 | `feat(core): volba Z bez rozhodnutí a ruční vyloučení` | `nactiVolbuZ(rucne)`, token, `ZdrojZ.OBSLUHA` |
| 2 | `feat(core): nové Z a konfigurace pokladny` | `zvolZ`, `KonfiguracePokladny`, validace EIČ, rezervace s klonem/restartem |

**Odhad:** 5a ≈ 900–1 200 řádků kódu + 1 500–2 000 testů; 5b ≈ 500–700 + 900–1 200. Jeden PR 5 by měl ~1 500–1 900 + 2 400–3 200.

**Agenti:**

- plný postup;
- `bezpecak` povinný: ukládání dat, trezor, CI pravidla, při P6 A změna `eet`;
- `kontrolor-eet`: Data, `porad_cis`, storno, kontrola hodin, prostředí;
- `oponent`.

`tester` na kritické testy (přidělení, souběh, [MERGE]) model opus.

---

## 13. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Hodiny napřed + prodej → prodej stojí | [P2 A] potvrzení s auditem |
| R2 | Hodiny vrácené o rok po ztrátě DB → chybné `dat_trzby` (pod hranicí varování FS) | [P1 A]; volba Z odmítne rok pod odloženými DB; Android po odinstalaci jen onboarding |
| R3 | Trezor pozadu (pád mezi commitem a zápisem, trvale selhávající zápis) → restart řady se zjistí později | `16` 6.2 přijato; audit `op=ZAPIS_RADY`; `zavri` dokončí zápis |
| R4 | Data, která `priprav` odmítne → `SYSTEMOVA` s neměnnými Daty | [P6 A] tatáž kontrola při vzniku; `DataTrzbyTest` s `priprav` |
| R5 | Obálka > 12 000 B kvůli velkému certifikátu | požadavek PR 4 (kap. 5.6) |
| R6 | Změna serializace `EetXml` po vzniku tržeb | invariant `20` kap. 8; `DataTrzbyTest` |
| R7 | QR rezervace zaplacená na originálu i klonu | `24` 14: propadnutí při „originál prodává“; jinak přijato (obsluha zvolila „ne“) |
| R8 | Dvě zařízení se stejným `id_pokl` ve stejné EJ | [P4 A] náhodná přípona; po klonu nové `id_pokl` |
| R9 | Rok odložených DB zapomenut restartem procesu mezi volbou a prvním prodejem | přijato (úzké okno); P1 A pokryje po prvním `PRIJATO` |
| R10 | Latence prodeje (kontrola hodin = 4 malé dotazy, trezor mimo transakci) | `MereniProdejeTest`; index `pridelen` jen při potřebě |
| R11 | Produkční tržby do fáze 5 neodejdou (B-2) | brána prvního releasu (`22` 15: žádná produkční DB před PR 7), `12` fáze 5 |
| R12 | `ZdrojZ.OBSLUHA` z auditu kopírovaný s DB vylučuje Z i na klonu | fail-closed (Z jen ubývají); přijato |
| R13 | `cislo_z_rady` komplikuje obnovu ve fázi 4 | obnova přehrává řadu po jednom (kap. 17) |

---

## 14. Otázky pro autora

**P1 – Čím chránit prodej před hodinami vrácenými o rok po ztrátě databáze?** Kontext: když se databáze poškodí nebo telefon přeinstaluje a hodiny jsou zároveň o rok pozadu, nová databáze nemá s čím porovnat. Čísla účtenek nekolidují (rok je v čísle), ale tržby mají v EET chybné datum a FS je při posunu do 2 let ani neoznačí varováním. Datum tržby už nejde změnit.

- **A (doporučeno):** v trezoru telefonu (Keychain, Android soubor mimo DB) držet nejvyšší čas potvrzený serverem FS (`dat_prij`), zapsaný jen tehdy, když se shoduje s hodinami telefonu do 10 min. Prodej s hodinami pozadu za tímto časem se odmítne. Přežije poškození DB a přeinstalaci na iPhonu. Rozšíří rozhraní trezoru (fake v PR 5, zápis PR 6, úložiště PR 7).
- B: totéž v malém souboru vedle databáze (jako příznak poškození). Bez změny trezoru, přežije poškození DB, ne přeinstalaci.
- C: jen `dat_prij` ve vlastní databázi + při první tržbě nové databáze potvrzení data obsluhou („Je dnes 14. 12. 2026?“). Nepřežije ztrátu DB, spoléhá na pozornost.
- D: čas ze sítě (NTP, Android network time). Nefunguje offline, na iPhonu chybí API, NTP jde podvrhnout.

**P2 – Jak odblokovat prodej, když hodiny byly napřed a mezitím se prodávalo?** Kontext: kontrola odmítne prodej, je-li čas telefonu dřív než poslední tržba (o víc než 5 min) nebo v roce před rokem, ve kterém už se prodávalo. Po jediné tržbě s hodinami omylem napřed (např. o den) by se po opravě hodin nedalo prodávat, dokud ten čas nenastane.

- **A (doporučeno):** obsluha potvrdí „čas telefonu je správný“ (v aplikaci za PINem), potvrzení se zapíše do auditu. Kontrola pak přeskočí časy a roky vzniklé před potvrzením s hodinami napřed. Proti času serveru FS potvrzení nejde. Číslování zůstane bezpečné.
- B: odblokovat automaticky až podle času serveru FS (první novější odpověď). Bez sítě prodej stojí.
- C: žádná úniková cesta, jen podpora (prodej stojí, dokud čas nedožene poslední tržbu).

**P3 – Smí jít stornovat tržbu, kterou FS odmítl (stav „odmítnuto“)?** Kontext: storno se eviduje jako samostatná záporná tržba bez vazby na původní. Odmítnutá tržba v EET není, může se ale později opravit a poslat znovu (ruční zařazení).

- **A (doporučeno):** povolit a v UI varovat. Storno odpovídá skutečnému vrácení peněz, které se evidovat musí. Odmítnutou původní tržbu je potřeba napravit zvlášť.
- B: zakázat, dokud původní tržba není přijata nebo čeká. Hrozí, že vrácení peněz zůstane neevidované, pokud se původní tržba později přijme.

**P4 – Jaké výchozí označení pokladny (`id_pokl`) nabízet v onboardingu?** Kontext: dva telefony se stejným `id_pokl` ve stejné provozovně jsou podle metodiky typická chyba. Po klonu se `id_pokl` nemá odvozovat z čísla zařízení Z.

- **A (doporučeno):** `MOBIL-` + 4 náhodné znaky (např. `MOBIL-K3Q7`), lze přepsat.
- B: `MOBIL1` (dnešní `06`).
- C: `MOBIL{Z}` (např. `MOBIL3`).

**P5 – Co dělat, když dojdou čísla zařízení (všech 9 Z je letos použitých nebo vyloučených)?**

- **A (doporučeno):** v1 bez únikové cesty: srozumitelná hláška, prodej stojí, export logu pro podporu. Prakticky nenastane (9 změn Z za rok).
- B: dovolit obsluze ručně zadat Z i přes vyloučení, s výslovným potvrzením a auditem. Hrozí duplicitní čísla účtenek.
- C: rozšířit formát čísla (např. dvoumístné Z). Mění rozhodnutí R8 a `CLAUDE.md`.

**P6 – Kde ověřit Data tržby při vzniku?** Kontext: Data se uloží jednou a už nejdou změnit. Když je pak odesílání odmítne (`priprav`), tržba skončí v systémové blokaci.

- **A (doporučeno):** nová veřejná funkce `EetPriprava.kontrolaDat` v modulu `eet` = přesně ta kontrola, kterou používá `priprav`, jen bez podpisu. Malá změna `eet` (`kontrolor-eet`, `bezpecak`), šablony XML beze změny.
- B: kontrola v `core` přes stávající `EetValidation` s pomocnou hlavičkou. Bez změny `eet`, ale dvě kopie pravidel, které se mohou rozejít.

**P7 – Rozdělit PR 5?** Kontext: celý rozsah je odhadem ~1 500–1 900 řádků kódu a 2 400–3 200 řádků testů.

- **A (doporučeno):** 5a prodej (řada, hodiny, hotově, QR, storno, propadlá čísla, CI) a 5b volba Z a konfigurace pokladny. Podmínky merge (a)–(c) jsou v 5a, identita `r` a `volnaZ` v 5b.
- B: jeden PR 5.

---

## 15. Sledování požadavků

### 15.1 `24` kap. 14 – řádky „PR 5“ (závazné)

| # | Požadavek (`24` kap. 14) | Kapitola | Test | Stav |
|---|---|---|---|---|
| 1 | jediné místo přidělení volá `overZarizeniProProdej()` uvnitř `zapis {}`; totéž `zaplacenoQr` u rezervace z klonu; test každé cesty + statická kontrola labelů; fronta běží | 3.2, 3.3, 5.3, 2.6 (Z15) | `OverZarizeniProdejTest`, `RezervaceKlonTest`, samotest Z15 | **[MERGE]** |
| 2 | rezervace QR z klonu: „originál prodává dál“ → propadnout; „ne“ → smí dokončit | 5.4, 6.3 | `RezervaceKlonTest` | řešeno |
| 3 | `prideleni` odmítne `(rok, Z, n)`, je-li `n ≤ posledni` v trezoru | 3.3, 3.4 | `PrideleniTrezorTest` | **[MERGE]** |
| 4 | `kontrolaHodin`: `rok(ted) < R` (potvrzený rok) → `NeverohodnyCas`; osamělý odlehlý rok → jen `ODCHYLKA_CASU` | 4.2, 4.3 | `KontrolaHodinTest`, `KontrolaHodinDbTest` | řešeno |
| 5 | doplňkový zdroj proti hodinám vráceným o rok po ztrátě DB – rozhodnout | 4.4, P1 | `KontrolaHodinTest` (P1 A) | **čeká na P1** |
| 6 | „nové Z“: jedna transakce (Z + `id_pokl` + audit + nová `instalace` po klonu; `situace` z nové instalace u `CIZI_ZNACKA`); Z ∈ `volnaZ`, `r === value`; potom `zkusZapsatZnacku`; prodej stojí do zápisu; PUVODNI bez změny instalace | 6.3 | `VolbaZZapisTest` | řešeno (5b) |
| 7 | Z v PRODUKCI jen přes volbu; test každé cesty | 6.3, 2.4, 2.6 (Z15b) | `ZJenPresVolbuTest` | řešeno (5b) |
| 8 | K5: upozornění nebo blokace prodeje, fronta běží; PR 7 kódy | 2.1 (`DuvodBlokaceProdeje`), 3.3 | `OverZarizeniProdejTest` (K5) | řešeno (logika 2c, výsledek PR 5); kódy PR 7 |
| 9 | „Prodává se na původním dál?“ ano → nové `id_pokl`; ne → upozornit; O2; onboarding zadá hodnoty používané jinde | 6.4, P4 | `VolbaZZapisTest` | core řešeno; text upozornění = UI fáze 4 |
| 10 | dialog klonu: opravy odmítnutých tržeb jen na jednom zařízení; varování na neodeslané tržby předchozí instalace | 0.3 | – | **odloženo do UI (fáze 4)**: jde o texty dialogu; core dodá `duvod`, počty `CEKA`/`ODMITNUTA` dodá `StavFronty` (PR 6) |
| 11 | `NOVA_DB` u nenakonfigurované = krok onboardingu; ř. 7/8 `CEKA_BLOKUJE` → první konfigurace nejdřív zopakuje zápis značky | 6.5 | `PrvniKonfiguraceTest` | řešeno (5b) |
| 12 | neúplná volba [K3 A] + povinná otázka onboardingu PRODUKCE | 6.2 | `PrvniKonfiguraceTest`, `VolbaZZapisTest` | řešeno (5b) |
| 13 | vyčerpání Z: srozumitelný stav, prodej stojí; úniková cesta O15 | 6.6, P5 | `VolbaZZapisTest` | řešeno; úniková cesta **čeká na P5** |
| 14 | po zápisu čísla `ulozStavRady` (po commitu, chyba neruší), jen PRODUKCE, nikdy rok > `rok(ted)` | 3.4 | `StavRadyZapisTest` | řešeno |
| 15 | `BranaDb` počítá i `nactiVolbuZ` (čtení vlastní DB) | 10 | `ProdejSoubehTest` (`zavri` během volby) | řešeno zámkem záznamu (bez počítadla, kap. 15.2) |
| 16 | volba Z i bez rozhodnutí (nebo ř. 7/8 + stavy → `NOVA_DB`) – rozhodnout | 6.1, 6.2 | `PrvniKonfiguraceTest`, `ZJenPresVolbuTest` | rozhodnuto [D]: volba bez rozhodnutí |
| 17 | po potlačení `CIZI_ZNACKA` a po `potvrdPuvodniTelefon` → (3) s testy obou cest | 3.3 | `PrideleniTrezorTest` | **[MERGE]** |
| 18 | identitu `r` a `volnaZ` ověřit znovu v transakci | 6.3 | `VolbaZZapisTest` | **[MERGE] 5b** |
| 19 | Z náhodně z `volnaZ`; `id_pokl` po klonu neodvozovat ze Z | 2.1 (`navrhZ`), 6.4 | `VolbaZZapisTest` | řešeno |

### 15.2 `22` kap. 15 – řádky „PR 5“

| Požadavek | Řešení |
|---|---|
| `ProdejService` v PRODUKCI odmítne prodej uvnitř `zapis {}` při rozhodnutí; fronta běží | 15.1 ř. 1 |
| „nové Z“ [Q5], `id_pokl` [Q6]; „původní telefon“ nikdy bez „nové Z“; audit se `situace` | 6.3, 6.4 (původní telefon = 2c) |
| `RESTART_RADY` jen pro aktuální rok | hotovo v 2c (`porovnejRadu`); přidělení kontroluje rok přidělení (3.3) |
| `NedokoncenaQr`: UI ukáže `pridelen`; přepočet po změně rezervace | 5.4 (`pridelen` je v upozornění; přepočet po T2a/T2b, bez rezervací tohoto běhu) |
| dialog klonu: neodeslané tržby předchozí instalace | jako 15.1 ř. 10 – UI fáze 4 |
| `BranaDb` počítá rozběhnuté operace včetně čtení (Flow) a `zavri()` na ně počká | **odloženo do PR 6**: PR 5 nečte mimo dispečer ani zámek záznamu; první Flow (`StavFronty`, `stavTrzby`) přidá PR 6, a ten počítadlo zavede |
| počítadlo kryje i `hlasPoskozeni` | **odloženo do PR 6** se stejným počítadlem; PR 5 nemění cesty k `hlasPoskozeni` |
| `PoskozeniNepotvrzeno(true)` → nabídka odložení (PR 5/7) | **odloženo do PR 7**: potřebuje API odložení pod zámkem a UI, s prodejem nesouvisí |

---

## 16. Vypořádání review

*(zatím prázdné)*

---

## 17. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Soubor | Změna |
|---|---|
| `16` kap. 0 | nové 0.0e „Verze 3.8 (PR 5, `25`)“: přidělení, kontrola hodin, P1–P7 |
| `16` kap. 2 | tabulka PR: 5 → 5a/5b (při P7 A) |
| `16` kap. 3.3 | `ProdejService` s `ProdejVysledek`, `KonfiguracePokladny`, `nactiVolbuZ(rucne)`, `zvolZ`, `potvrdCasTelefonu`; typy `25` 2.1 |
| `16` kap. 3.4 | při P1 A `casFs`/`ulozCasFs` do smlouvy trezoru |
| `16` kap. 4.3 | 4 nové triggery (`25` 2.5) |
| `16` kap. 4.5 | labely `25` 2.4; `ulozitPokladnu` jen testy; `DbInfo.novaInstalace` = PR 5 |
| `16` kap. 5.4 | T1–T3: pořadí `overZarizeniProProdej` → hodiny → (b) trezor → číslo → tržba; Data před zápisem čísla; T2b bez kontroly hodin |
| `16` kap. 6.2 | pseudokód nahradit odkazem na `25` 3.3 a 4 (audit commitnutý, `ZapisDb`, `MIN_CAS_KODU_S` místo `BUILD_EPOCH_S`, potvrzený rok, P1, P2, `trzba.dat_prij`) |
| `16` kap. 6.3 | význam `NEDOKONCENO` a `ZRUSENO`; `NedokoncenaQr` jen z minulých běhů; rezervace s klonem/restartem |
| `16` kap. 6.5 | volba Z bez rozhodnutí, ruční vyloučení `ZdrojZ.OBSLUHA`, O2 podle P4 |
| `16` kap. 6.6.2 | obnova (fáze 4) přehrává řadu po jednom kvůli `cislo_z_rady` (`zvysitRadu` před každým `vlozitCislo`) |
| `16` kap. 9 | řádek „Číselná řada“ → `25` kap. 11 |
| `16` kap. 11 | hrozby R1–R13 z `25` kap. 13 (zejména R2, R4, R5) |
| `16` kap. 13 | O2 a O15 uzavřít podle P4 a P5 |
| `24` kap. 14 | u řádků PR 5 odkaz na `25` kap. 15 |
| `22` kap. 15 | řádky PR 5 → `25` 15.2 (počítadlo brány PR 6, odložení PR 7) |
| `12` fáze 3 | ř. 54 (E8) odškrtnout „hotovo v PR 2c“; ř. 55–56 → `25`, PR 5a/5b |
| `12` fáze 4 | UI: dialog klonu (opravy odmítnutých tržeb na jednom zařízení, neodeslané tržby předchozí instalace, „na originálu už neprodávat“), potvrzení času za PINem (P2 A), export propadlých čísel a přehled řad |
| `06` kap. 5.2, 5.4, 5.8, 6, 11 | QR: Zrušit = `ZRUSENO`/`NEDOKONCENO`; storno `ODMITNUTA` (P3); výchozí `id_pokl` (P4); propadlá čísla bez popisu zboží; kap. 11 čas: potvrzený rok, P1, P2 |
| `17` kap. 1, 7 | `porad_cis` přidělení jen zvýšením řady; kontrola hodin; storno podle P3 |
| `20` kap. 8 | `LIMIT_ZPRAVY_B` pro core nepotřebný (Data ≤ 2 048 B); při P6 A `kontrolaDat` |
| PR 4 (`12` fáze 3 ř. 53) | import odmítne certifikát, s nímž by obálka s Daty 2 048 B přesáhla 12 000 B |
| `21` | checklist vydání: aktualizace `MIN_CAS_KODU_S` |
| `11` | kontrola SQL: Z14c (zúžení), Z15, Z15b, Z16; opt-in `MereniProdejeTest` |
| `00` | řádek `25-navrh-core-prodej.md` |
| `CLAUDE.md` | beze změny |

---

## Odkazy

- `CLAUDE.md` (číslo účtenky, EET pravidla); `13` body 3, 6, 7, 12, 23
- `16` v3.7: kap. 3.3, 3.4, 4.3, 4.5, 5.4, 6, 7, 8, 9, 11, 13
- `24` v3: kap. 2, 5, 6.2, 7, 8, 14; `22` v2.1: kap. 10, 15; `20` v2.3: kap. 3, 4, 7.4, 8
- `17` kap. 1, 4, 6, 7, 8; `03` kap. 1.3, 2.3; `06` kap. 5, 6, 11, 12.1
- Kód `main` `6bbb153`: `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/{PokladnaCore,Zarizeni,Otevreni}.kt`, `db/BranaDb.kt`, `zarizeni/{KrokZarizeni,DetekceZarizeni}.kt`, `platform/{Platforma,BezpecnyTrezor}.kt`, `model/Vycty.kt`, `sqldelight/…/{CiselnaRada,Trzba,Konfigurace,DbInfo,Udalost,Polozka,Pokus}.sq`; `eet/src/commonMain/kotlin/cz/ok3nko/eet/{model/Trzba,xml/EetXml,odesilani/EetOdesilac,odesilani/EetPriprava,format/PragueTime,format/EetValidation,format/EetFormat}.kt`; `tools/ci/kontrola-sql.pl`
