# 25 – Návrh: prodej, číselná řada a volba Z (PR 5 `feat/core-prodej`)

**Stav: návrh v2, 14. 12. 2026.**

- v1 = architekt, commit `7fc4603`.
- v2 = 1. kolo review (`oponent`, `bezpecak`, `kontrolor-eet`), změny v kap. 0.5, vypořádání v kap. 16.

Větev `feat/core-prodej`. Čeká na 2. kolo review a rozhodnutí autora P1–P7 (kap. 14).

**Vazby:**

- `16` v3.7: kap. 3.3, 3.4, 4.3, 4.5, 5.4, 6 (zdroj), 7, 9, 11, 13 (O2, O15).
- `24` v3: kap. 14 – **všechny řádky „PR 5“ jsou závazné**, sledování v kap. 15; K1–K6 A.
- `22` v2.1: `zapis {}`, pravidlo pragmat v transakci (kap. 10), kap. 15.
- `20` v2.3: `priprav`, `<v4:Data>` beze změny, limit 12 000 B.
- `17` kap. 1, 6, 7, 8. `03` kap. 1.3, 2.3, 2.4. `06` kap. 5, 6, 11, 12.1.

**Výchozí kód:** `main` `6bbb153` (PR 2, 2b, 2c, 3a–3c). Kde se kód liší od `16`/`24`, platí kód (kap. 1.2).

Jen návrh: signatury, pseudokód, SQL, tabulky a testy, žádný produkční kód. `docs/16` se nemění, navržené změny jsou v kap. 17.

**Značení:**

- **[R]** rozhodnuto v `16`/`22`/`24`/`13`;
- **[D]** drobnost, zvolena doporučená varianta;
- **[P n]** rozhodne autor (kap. 14);
- **[MERGE]** podmínka merge;
- **[ODCHYLKA]** odchylka od schváleného `16`/`22`/`24`, s důvodem.

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **Jediné místo přidělení čísla:** `PrideleniCisla.prideleni` (hotově, QR rezervace, storno).
  - Běží uvnitř `ZapisDb.zapisovaTransakce` na `zapis.dispatcher`.
  - Prvním krokem je `predProdejem`: `overZarizeniProProdej()` + kontrola hodin.
  - `zaplacenoQr` čísla nepřiděluje, volá ale `predProdejem` i kontrolu proti trezoru [MERGE] (kap. 3).
- **Kontrola proti trezoru** [MERGE]:
  - přidělení odmítne `n ≤ posledni` v trezoru pro `(rok, Z)`;
  - `zaplacenoQr` odmítne rezervaci, je-li `posledni` její řady v DB < trezor;
  - obojí vystaví `RESTART_RADY`;
  - v PRODUKCI bez podpory stavu řady prodej stojí (`TREZOR_BEZ_PODPORY`, fail-closed).
- **Transakce a následné kroky běží v `NonCancellable`.** Po commitu je výsledek vždy `Ok`, i když selže háček nebo zápis do trezoru (kap. 3.2).
- **Kontrola hodin** je čistá funkce (kap. 4):
  - pravidlo `ROK_ZA_CASEM_FS` z `16` 6.2 je vypuštěné, protože trvale blokovalo po sezónní pauze [ODCHYLKA];
  - čas FS se bere jen ověřený (±600 s);
  - audit `NEVEROHODNY_CAS` se commitne.
- **Doplňkový zdroj** [P1]: doporučen čas FS v trezoru + jednorázové potvrzení data u nové produkční DB.
- **Úniková cesta pro hodiny napřed** [P2]: potvrzení s tokenem, přepočtem v transakci a vylučováním podle snímku `id`/`rowid` (ne podle času).
- **`ProdejService`** vrací typované výsledky; tržba vzniká `CEKA`, první pokus je PR 6.
- **Data:**
  - sestaví se jednou z aktuální konfigurace, limit 512 B;
  - kontrolují se stejnou funkcí jako v `priprav` [P6];
  - `celk_trzba` = skutečně přijatá částka, zaokrouhlení a spropitné jako doplněk.
- **QR (N3):** rezervace z minulého běhu → `NedokoncenaQr`. Rezervace s klonem nebo restartem řady propadne podle `24` 14.
- **Volba Z:**
  - funguje i bez rozhodnutí;
  - povinná odpověď „Používali jste aplikaci dříve?“ je přímo v API;
  - nové Z se zapíše v jedné transakci: nejdřív audit, pak změna;
  - DB triggery změnu Z a instalace bez auditu odmítnou;
  - značka se zapíše až po commitu, i když se DB mezitím zavře.
- **Schéma:** tabulky beze změny, 9 nových triggerů a 2 indexy (kap. 2.5).
- **`BranaDb` počítá operace** (čtení i `hlasPoskozeni`) a `zavri()` na ně počká. Požadavek `22` 15 se tím plní už v PR 5.
- **CI:** nová pravidla Z15, Z15b, Z15c, zpřísněná Z16 a zúžená Z14c, pro všechny produkční `.kt` (kap. 2.6).
- Doporučeno rozdělit na PR 5a a 5b [P7].

### 0.2 Rozsah

- **Číselná řada a hodiny:**
  - číselná řada a stav řady v trezoru;
  - kontrola hodin, potvrzení času a data.
- **Prodej (`ProdejService`):**
  - hotově, QR, kombinovaná platba;
  - Zaplaceno, Zrušit, storno;
  - doplněk (zaokrouhlení, spropitné).
- **Tržba a evidence:**
  - vznik tržby `CEKA` se zkontrolovanými Daty;
  - propadlá čísla a dotaz nad nimi;
  - audit.
- **Konfigurace:**
  - volba Z a `id_pokl`;
  - konfigurace pokladny (bez prodejce).
- **Infrastruktura:**
  - počítadlo operací `BranaDb`;
  - triggery, labely, pravidla CI.

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| první pokus, fronta, blokace, `StavFronty`, lhůty 24/48 h | PR 6; PR 5 volá jen háček `PoVznikuTrzby` (no-op) |
| zápis času FS do trezoru po `PRIJATO` [P1 A], kontrola potvrzeného času proti první odpovědi | PR 6 |
| certifikát, limit DER, shoda EIČ konfigurace × certifikát | PR 4 |
| skutečný trezor, `prechodneKody`, zákaz produkční DB bez trezoru | PR 7 |
| UI dialogů (klon, neodeslané tržby, opravy na jednom zařízení) | fáze 4 |
| prodejce, SPAYD, CSV export, obnova zálohy | fáze 4 |
| ověřovací zprávy v `JEN_OVERENI` (O12) | před zmrazením v1 |

**Podmínka vydání:** žádný release (ani interní) s PR 5 bez PR 6. Bez háčku PR 6 se tržby neodesílají (§ 16, `04` 3.3; kontrolor 10).

### 0.4 Hranice PR 5 × PR 6

| | PR 5 | PR 6 |
|---|---|---|
| tržba | vznik `CEKA`, `data_xml`, položky, rozpad platby, `puvodni_trzba_id` | přechody, `dalsi_pokus_po` |
| pokus | nevzniká | T4–T10 |
| po commitu | stav řady do trezoru; `PoVznikuTrzby.poVzniku(id)` no-op | `odesliPrvni(id)` ve scope core (UI nečeká) |
| čas | kontrola kap. 4 (čte ověřený `dat_prij` z pokusů a `casFs`) | zápis `casFs` (±600 s), `ODCHYLKA_CASU` z odpovědi, varování FS 4 |
| `overZarizeniProProdej` | jen prodejní cesty | nikdy (doslání běží i při rozhodnutí) |
| Data | serializace a kontrola jednou | `priprav` s Daty bajtově beze změny |

### 0.5 Změny ve v2 (1. kolo review)

1. **Pravidlo `ROK_ZA_CASEM_FS` vypuštěno.** Po pauze delší než rok trvale blokovalo (kontrolor 1, oponent 2, bezpecak S2) [ODCHYLKA `16` 6.2, `06` 11]. Hodiny napřed hlásí FS varováním 4 (PR 6/8).
2. **Kostra transakce:** transakce i kroky po commitu v `NonCancellable`; po commitu vždy `Ok`; interní obal mimo veřejný sealed typ (oponent 1, 23).
3. **`zaplacenoQr` kontroluje trezor:** porovná řadu rezervace s trezorem (oponent 3).
4. **Potvrzení času (P2 A):**
   - token z verdiktu, přepočet v transakci, okno 10 min (bezpecak S1, oponent 4);
   - vylučování podle snímku `max(id)`/`max(rowid)`, ne podle času (bezpecak V1);
   - dotazy bez `OR`, nové indexy (oponent 6, 16).
5. **Fail-closed `TREZOR_BEZ_PODPORY`** (bezpecak V2). Trvale nečitelné stavy řady spadají pod K5 (bezpecak S3).
6. **Ověřený čas FS:** jen `dat_prij` pokusu s \|`dat_prij` − `dat_odesl`\| ≤ 600 s (oponent 5, bezpecak S2).
7. **Audit před změnou Z a instalace** + triggery, které změnu bez auditu odmítnou (bezpecak S4).
8. **CI pravidla zpřísněna** proti obejití (bezpecak S5, oponent 12).
9. **`BranaDb` počítadlo operací v PR 5** (oponent 9). Čtení jdou přes dispečer a bránu (bezpecak N6).
10. **`zvolZ` po commitu:** zavření DB → značka přímo přes trezor, výsledek `Zmeneno` (oponent 7). Vyřešení `RESTART_RADY` nenastavuje `CEKA_BLOKUJE` (oponent 21).
11. **`NOVA_DB` při nakonfigurované pokladně** smí potvrdit stávající Z (oponent 8) [ODCHYLKA `24` 5.2].
12. **`drivePouzivano` povinně v API** (oponent 10). Kontrolní součet EIČ jen varování s potvrzením (kontrolor 3). Změna EIČ jen bez neodeslaných tržeb (oponent 11).
13. **Doplněk k přijaté částce:** zaokrouhlení a spropitné; Data = skutečně přijatá částka (kontrolor 2).
14. **Nové triggery:** `rada_po_jedne`, `trzba_shoda_cisla` (oponent 13, bezpecak N1, N2).
15. **Limit Dat 512 B** (kontrolor 8). Validace: přetečení, znaky Unicode Cf (bezpecak N3).
16. **Rok odložených DB v auditu volby** (oponent 20): zbytkové riziko R9 z v1 zaniká.
17. **Nová varování:** `PredMinimalnimDatem`, `DokoncenoPozde` (kontrolor 5, 6).
18. **Otázky přepracovány:**
   - P1 = A + potvrzení data u nové DB; tvrzení o hranici varování 5 ověřeno v `03` 1.3: „více než 2 roky do minulosti“ (oponent 19);
   - P2 s riziky a variantou B;
   - P3 nově formulované + varianta C;
   - P4 abeceda bez 0/O a 1/I;
   - P6 přesné vyčlenění.

---

## 1. Výchozí stav

### 1.1 Co PR 5 použije

| Hotovo | Kde | Použití |
|---|---|---|
| `ZapisDb.zapis {}` / `zapisovaTransakce` (D2 = B1) | `BranaDb.kt` | všechny zápisy |
| `overZarizeniProProdej()` (rozhodnutí, `CEKA_BLOKUJE`, K5) | `PokladnaCore.kt` | `predProdejem`; rozšířit o důvod a `TREZOR_BEZ_PODPORY` |
| `rozhodnutiZarizeni`, `nactiVolbuZ(r)`, `potvrdPuvodniTelefon`, `zkusZapsatZnacku`, `krok7` | `PokladnaCore.kt` | volba Z, vyřešení |
| `KrokZarizeni.znovu`, `DetekceZarizeni.porovnejRadu`, `vyloucena`, `Situace`, `Podklad` | `zarizeni/` | ověření rozhodnutí v transakci, `RESTART_RADY` |
| `BezpecnyTrezor` | `platform/` | `stavyRady`; doplnit obal `ulozStavRady` |
| `PragueTime.rok`/`format`, `EetXml.dataAttributes`/`dataElement`, `EetValidation`, `EetFormat.amount` | `eet` | `RR`, Data |
| labely řady, rezervace, `Trzba.vlozit`, `Polozka.vlozit`, `Udalost.*` | `.sq` | kap. 2.4 doplní zbytek |
| `NedokoncenaQr` (odvozené při `otevri`) | `Otevreni.kt` | rezervace z minulého běhu |
| `FakeTrezor` (`podpora`, `stavyVysledek`, počítadla) | `commonTest` | testy |

### 1.2 Nálezy: kód × dokumenty

1. **[`12` ř. 54]** `PragueTime.rok` (E8) je hotový v PR 2c (`PragueTime.kt:48`).
2. **[`16` 6.2] Pseudokód `kontrolaHodin`:**
   - `audit…; throw` uvnitř transakce → rollback audit smaže;
   - `transactionWithResult` mimo `ZapisDb` odporuje `22` kap. 10.
3. **[`16` 6.2]** `BUILD_EPOCH_S` v kódu neexistuje.
4. **[`16` 6.2, 4.5]** `posledniDatPrij` (label `Pokus`) v kódu chybí. Navíc nefiltrovaný `dat_prij` je riziko trvalé blokace (v2: ověřený, kap. 4.1).
5. **[`16` 4.5]** Chybějící labely (kap. 2.4).
6. **[`16` 3.3]** `ProdejService` hází výjimky a jeho typy nejsou definované.
7. **[`Konfigurace.sq`]** Upsert `ulozitPokladnu` mění i `cislo_zarizeni` → obchází „Z jen přes volbu“ (ke S-c).
8. **[`CiselnaRada.sq` × R22]** Režim `JEN_OVERENI` hlídá jen `trzba_vznik`. Řada, číslo i QR rezervace v něm vzniknou.
9. **[`CiselnaRada.sq`]** `rezervace_polozka` nemá omezení položky → T2a může selhat až po zaplacení.
10. **[`CiselnaRada.sq`]** DB nevynucuje `poradi = posledni` ani zvyšování řady po jedné.
11. **[CI Z14c]** Z14c zakazuje každou zmínku `ulozStavRady` v `core/src`; `BezpecnyTrezor` nemá obal zápisu.
12. **[`ZarizeniNeovereneException`]** Výjimka nenese důvod.
13. **[`VolbaZVysledek.Volba`]** Má veřejný konstruktor → volbu Z jde podvrhnout.
14. **[`24` 14]** Volba Z bez rozhodnutí chybí.
15. **[`20` 8]** `LIMIT_ZPRAVY_B` je `internal`. `certifikat.der` až 8 192 B může obálku přetáhnout přes 12 000 B → požadavek PR 4.
16. **[`eet`]** Kontrola Dat v `priprav` je `private` [P6]. KDoc `EetPriprava` („jen pro fake a testy“) neplatí, produkce ji volá přes `KtorEetOdesilac.kt:78` (kontrolor 9).
17. **[`22` 15]** `BranaDb` nemá počítadlo operací.
18. **[`16` 6.2, `06` 11] D-d bez únikové cesty:**
   - hodiny napřed + prodej → trvalá blokace;
   - pravidlo `rok > rok(dat_prij) + 1` blokuje natrvalo po pauze delší než rok (v2: vypuštěno).
19. **[`22` 15]** Přepočet `NedokoncenaQr` po každé změně by ohlásil i živou rezervaci.
20. **[`CiselnaRada.sq`]** Význam `NEDOKONCENO` není definovaný.
21. **[KMP]** `printf`/`String.format` je JVM API.
22. **[`06` 5.8]** Výchozí `id_pokl` `MOBIL1` vede na typickou chybu dvou zařízení se stejným `id_pokl` (`03` 1.3) [P4].
23. **[`Platforma.kt` × `22` 15]**
    - Kontrakt trezoru připouští `podporujeStavRady = false`, (b) se pak tiše vypne.
    - Brána „žádná produkční DB před PR 7“ je jen procesní (bezpecak V2).
24. **[`16` 11]** Chybí útočník U8 „insider“ (majitel nebo obsluha ovládá hodiny a UI); vstupem jsou P2 a storno (bezpecak).

---

## 2. API

### 2.1 Veřejné (`core`)

```kotlin
// core.model
@JvmInline value class TrzbaId(val hodnota: Long)
@JvmInline value class Halere(val hodnota: Long)                       // |h| < 10^10 (EetFormat)

data class NovaPolozka(val nazev: String, val mnozstviTisicin: Long, val cenaJednotkova: Halere, val cenaCelkem: Halere)
/** Rozdíl skutečně přijaté částky proti součtu položek (03 1.3, 2.4); jen hotovostní část. */
data class Doplnek(val typ: TypDoplnku, val castka: Halere)
enum class TypDoplnku { ZAOKROUHLENI, SPROPITNE }
enum class ZpusobVraceni { HOTOVE, PREVOD }

class RezervaceQr internal constructor(val poradCis: String, val castkaQr: Halere, val celkem: Halere, val pridelen: Long)
class NovaTrzba internal constructor(val id: TrzbaId, val poradCis: String, val datTrzby: Long, val varovani: List<VarovaniProdeje>)
sealed interface VarovaniProdeje {
    data class OdlehlyRokVTrezoru(val rok: Int) : VarovaniProdeje      // ODCHYLKA_CASU (kap. 4.3)
    data object PredMinimalnimDatem : VarovaniProdeje                   // dat_trzby < min. datum prostředí (02 1.1)
    data class DokoncenoPozde(val pridelen: Long) : VarovaniProdeje     // QR dokončena > 1 h po přidělení
}
data class PropadleCislo(val poradCis: String, val duvod: DuvodPropadnuti, val pridelen: Long, val uzavren: Long,
                         val castkaQr: Halere?, val celkem: Halere?)

/** Token potvrzení času (P2 A, P1 A): vzniká jen v core, nese ted a důvod verdiktu. Ne data class. */
class TokenPotvrzeni internal constructor(internal val ted: Long, internal val duvod: DuvodNeverohodnehoCasu)

sealed interface ProdejVysledek<out T> {
    data class Ok<T>(val hodnota: T) : ProdejVysledek<T>
    data class ZarizeniNeovereno(val duvod: DuvodBlokaceProdeje) : ProdejVysledek<Nothing>
    class NeverohodnyCas(val duvod: DuvodNeverohodnehoCasu, val potvrzeni: TokenPotvrzeni?) : ProdejVysledek<Nothing>
    data object RestartRady : ProdejVysledek<Nothing>        // rozhodnutiZarizeni = RESTART_RADY
    data object Nenakonfigurovano : ProdejVysledek<Nothing>
    data object JenOvereni : ProdejVysledek<Nothing>
    data class NeplatnyVstup(val chyba: ChybaVstupu) : ProdejVysledek<Nothing>
    data class RezervaceExistuje(val poradCis: String) : ProdejVysledek<Nothing>
    data object RezervaceNeplatna : ProdejVysledek<Nothing>
    data object NesouladCastky : ProdejVysledek<Nothing>
    data class StornoNelze(val duvod: DuvodStorna) : ProdejVysledek<Nothing>
    data object RadaVycerpana : ProdejVysledek<Nothing>
    data object NeplatnaData : ProdejVysledek<Nothing>
    data class DbNedostupna(val zdravi: ZdraviDb) : ProdejVysledek<Nothing>
    data class Chyba(val typ: String) : ProdejVysledek<Nothing>
}
enum class DuvodBlokaceProdeje { ROZHODNUTI_ZARIZENI, ZNACKA_NEZAPSANA, TREZOR_DLOUHODOBE, ZNACKA_DLOUHODOBE, TREZOR_BEZ_PODPORY }
enum class DuvodNeverohodnehoCasu { ROK_MIMO_ROZSAH, PRED_VERZI_APLIKACE, PRED_POSLEDNIM_ZAZNAMEM, PRED_CASEM_FS,
                                    ROK_PRED_POTVRZENYM, OVERIT_DATUM }
sealed interface ChybaVstupu { /* CASTKA_MIMO_ROZSAH, CAST_HOTOVE_NEPLATNA, SOUCET_POLOZEK, POLOZKA(index), PRILIS_POLOZEK, DOPLNEK */ }
enum class DuvodStorna { PUVODNI_NEEXISTUJE, NENI_PRODEJ, PREVYSUJE_ZBYTEK /*, podle P3 */ }

interface ProdejService {
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere, doplnek: Doplnek? = null): ProdejVysledek<NovaTrzba>
    suspend fun rezervujQr(polozky: List<NovaPolozka>, celkem: Halere, castHotove: Halere = Halere(0),
                           doplnek: Doplnek? = null): ProdejVysledek<RezervaceQr>
    suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<NovaTrzba>
    suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit>
    suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni,
                       polozky: List<NovaPolozka> = emptyList()): ProdejVysledek<NovaTrzba>
    suspend fun otevrenaRezervace(): RezervaceQr?
    suspend fun propadlaCisla(od: Long, doExkl: Long): List<PropadleCislo>
    /** P2 A / P1 A: potvrzení času/data obsluhou (UI za PINem); verdikt se v transakci přepočítá. */
    suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit>
}

// 5b
data class UdajePokladny(val eicPopl: String, val idJednotky: Int, val idPokl: String, val mezniDobaMs: Long)   // toString bez EIČ
class Pokladna internal constructor(val eicPopl: String, val idJednotky: Int, val idPokl: String, val z: Int, val mezniDobaMs: Long)
data class RucniVylouceni(val drivePouzitaZ: Set<Int> = emptySet(), val posledniCislo: String? = null)
/** Onboarding PRODUKCE: odpověď je povinná, bez výchozí hodnoty ([K3 A], [K6], 24 14). */
class OdpovediOnboardingu(val drivePouzivano: Boolean, val rucne: RucniVylouceni)
class OdpovediVolby(val puvodniProdava: Boolean?, val potvrzeniNeuplne: Boolean)
enum class VarovaniUdaju { EIC_KONTROLNI_SOUCET, ID_JEDNOTKY_NEPRIDELENA }
sealed interface ZmenaZVysledek {
    data class Zmeneno(val znackaZapsana: Boolean) : ZmenaZVysledek
    data object Neaktualni : ZmenaZVysledek; data object ZNeniVolne : ZmenaZVysledek
    data object VyzadujePotvrzeni : ZmenaZVysledek; data object ZVycerpano : ZmenaZVysledek
    data object IdPoklMusiBytNove : ZmenaZVysledek; data object ZnackaNezapsana : ZmenaZVysledek
    data class VyzadujePotvrzeniUdaju(val varovani: Set<VarovaniUdaju>) : ZmenaZVysledek
    data class NeverohodnyCas(val duvod: DuvodNeverohodnehoCasu) : ZmenaZVysledek
    data class NeplatneUdaje(val pole: List<String>) : ZmenaZVysledek
    data object EicNelzeZmenit : ZmenaZVysledek          // existují CEKA/ODMITNUTA se starým EIČ
    data object Nepovoleno : ZmenaZVysledek
    data object Zavreno : ZmenaZVysledek; data class Chyba(val typ: String) : ZmenaZVysledek
}
interface KonfiguracePokladny {
    suspend fun pokladna(): Pokladna?
    suspend fun zalozPokladnu(volba: VolbaZVysledek.Volba?, udaje: UdajePokladny, z: Int,
                              onboarding: OdpovediOnboardingu, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek
    suspend fun upravPokladnu(udaje: UdajePokladny, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek   // bez Z
}

class PokladnaCore {
    // … 2b, 2c …
    val prodej: ProdejService
    val konfigurace: KonfiguracePokladny
    suspend fun nactiVolbuZ(r: RozhodnutiZarizeni, rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek
    suspend fun nactiVolbuZ(rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek       // bez rozhodnutí
    suspend fun zvolZ(volba: VolbaZVysledek.Volba, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek
}
// VolbaZVysledek.Volba: konstruktor internal + internal token (r, generace, rok, odlozeneNalezy, rucne);
//   fun navrhZ(nahoda: Random = Random.Default): Int?   // náhodně z volnaZ (ke N3)
```

[D] Ven propadá jen `CancellationException`, a to jen před vstupem do transakce (kap. 3.2). Nové typy s tokenem nejsou `data class` (`copy()`, bezpecak). Logy obsahují jen `simpleName`, nikdy `e.message` (zprávy SQLite nesou hodnoty).

### 2.2 Platformní (`core.platform`)

Podpisy 2c beze změny. **Při [P1 A]** přibudou do `ZarizeniTrezor` (smlouva PR 7, fake v PR 5):

```kotlin
fun casFs(prostredi: EetEnvironment): Trezor<Long>                    // Chybi = nikdy nezapsán
fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean          // monotónní maximum; mimo 2026–2099 → false
```

**Doplnění smlouvy pro PR 7** (z review, kap. 17):

- `ulozStavRady`/`ulozCasFs` nad nečitelným nebo neplatným úložištěm vrátí `false` a nic nepřepíše (bezpecak S3).
- Strop 27 vyklízí nejdřív položky nejstaršího roku, nikdy rok zapisované položky (bezpecak N6) [ODCHYLKA `24` 2.2 „podle pořadí prvního zápisu“].
- Vadná položka (stav i `casFs`) nesmí zastavit prodej natrvalo: kód mimo `prechodneKody`, cesta opravy s auditem (`24` 14, kontrolor 4).

### 2.3 Interní

```kotlin
internal class KontextProdeje(val ted: Long, val rok: Int, val pokladna: Pokladna, val varovani: List<VarovaniProdeje>)

/** rada/PrideleniCisla.kt – jediný soubor s labely přidělení (Z15). */
internal class PrideleniCisla(core: PokladnaCore, stavRady: StavRadyTrezor, hodiny: Hodiny) {
    fun PokladnaDb.predProdejem(): Predprodej                                   // kap. 3.3
    fun PokladnaDb.prideleni(ucel: UcelCisla, sestavData: ((KontextProdeje, String) -> String?)?): Prideleni
    fun PokladnaDb.overRezervaciProtiTrezoru(rok: Int, z: Int): RozdilRady?     // T2a (oponent 3)
}
internal object KontrolaHodin { fun vyhodnot(ted: Long, v: VstupyHodin): VerdiktHodin }   // čistá
internal class StavRadyTrezor(trezor: BezpecnyTrezor, prostredi: EetEnvironment, scope: CoroutineScope) {
    suspend fun nactiJednou()            // single-flight (Mutex), IO; neúspěch → zkusí další prodej
    val podpora: Boolean?                // false → TREZOR_BEZ_PODPORY (PRODUKCE)
    fun maximum(rok: Int, z: Int): Long?
    val casFs: Long?                     // P1 A
    fun poCommitu(s: StavRady)           // paměť hned, trezor sloučeně asynchronně
    suspend fun dokonci()                // zavri(): počká na zápis (limit 2 s)
}
internal object DataTrzby { fun sestav(p: Pokladna, porad: String, datTrzby: Long, celkem: Long): String? }   // injektovatelné v testech
internal object AuditProdeje { /* detaily jen z enumů, čísel a zvalidovaného porad (bezpecak N4) */ }
internal fun interface PoVznikuTrzby { fun poVzniku(id: TrzbaId) }              // PR 6; v PR 5 no-op
/** Interní výsledek transakce (oponent 23): RestartRady s rozdílem a hodnota pro poCommitu; navenek ProdejVysledek. */
internal sealed interface Interni<out T>

// Změny 2c a 2b:
//  - overZarizeniProProdej(): ZarizeniNeovereneException(duvod); v PRODUKCI navíc TREZOR_BEZ_PODPORY (stavRady.podpora == false)
//    a TREZOR_DLOUHODOBE i z neúspěšného načtení stavů v běhu (K5 kritérium, kap. 3.4)
//  - BezpecnyTrezor.ulozStavRady(p, s): Zapis
//  - BranaDb.operace { } – počítadlo rozběhnutých operací (čtení, zápisy, hlasPoskozeni); zavri() čeká (kap. 10)
//  - PokladnaCore: vystavRestartRady(rozdil) jen na dispečeru; rokyOdlozenych; rezervaceTohotoBehu jako
//    AtomicReference<Set<String>> (neměnný snímek, čte i otevri mimo dispečer – oponent 14); generaceVolby
```

### 2.4 Labely `.sq`

```sql
-- CiselnaRada.sq ------------------------------------------------------------
posledniVRade:
SELECT posledni FROM ciselna_rada WHERE rok = :rok AND zarizeni = :zarizeni;
zvysitRadu:
UPDATE ciselna_rada SET posledni = posledni + 1 WHERE rok = :rok AND zarizeni = :zarizeni;

-- kontrola hodin bez potvrzení (indexy trzba_cas, cislo_pridelen, UNIQUE(rok, …))
posledniCasTrzeb:   SELECT max(dat_trzby) FROM trzba;
posledniCasCisel:   SELECT max(pridelen) FROM cislo_dokladu;
maxRokCisel:        SELECT max(rok) FROM cislo_dokladu;
-- s potvrzením (P2 A): snímek idT/idC a mez = t + 300; bez OR – volající bere maximum z „po snímku“ a „do meze“
posledniCasTrzebPo: SELECT max(dat_trzby) FROM trzba WHERE id > :idT;
posledniCasTrzebDo: SELECT max(dat_trzby) FROM trzba WHERE dat_trzby <= :mez;
posledniCasCiselPo: SELECT max(pridelen) FROM cislo_dokladu WHERE rowid > :idC;
posledniCasCiselDo: SELECT max(pridelen) FROM cislo_dokladu WHERE pridelen <= :mez;
maxRokCiselPo:      SELECT max(rok) FROM cislo_dokladu WHERE rowid > :idC;
maxRokCiselDo:      SELECT max(rok) FROM cislo_dokladu WHERE rok <= :rokT;
snimekId:           SELECT (SELECT coalesce(max(id), 0) FROM trzba), (SELECT coalesce(max(rowid), 0) FROM cislo_dokladu);

rezervace:
SELECT c.porad_cis, c.rok, c.zarizeni, c.poradi, c.pridelen, r.castka_qr, r.celkem
FROM cislo_dokladu c JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.porad_cis = :poradCis AND c.stav = 'REZERVOVANO' AND c.ucel = 'QR';
rezervacniPolozky:
SELECT poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem FROM rezervace_polozka WHERE porad_cis = :poradCis ORDER BY poradi;
propadlaVObdobi:
SELECT c.porad_cis, c.duvod_propadnuti, c.pridelen, c.uzavren, r.castka_qr, r.celkem
FROM cislo_dokladu c LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.stav = 'PROPADLO' AND c.uzavren >= :od AND c.uzavren < :doExkl ORDER BY c.rok, c.zarizeni, c.poradi;

-- Pokus.sq: ověřený čas FS (oponent 5, bezpecak S2); index pokus_prijato, literál S4
datPrijOvereny:
SELECT dat_prij FROM pokus_odeslani WHERE stav = 'PRIJATO' AND abs(dat_prij - dat_odesl) <= 600
ORDER BY dat_prij DESC LIMIT 1;

-- Trzba.sq
vlozenoId:     SELECT last_insert_rowid();
podleId:       SELECT id, typ, stav_eet, celk_trzba FROM trzba WHERE id = :id;
sumaStoren:    SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id = :id;
neodeslaneEic: SELECT EXISTS (SELECT 1 FROM trzba WHERE stav_eet IN ('CEKA', 'ODMITNUTA') AND eic_popl = :eic);

-- Konfigurace.sq (bez ON CONFLICT; ulozitPokladnu jen testy – Z15b)
pokladna:        SELECT eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms FROM pokladna WHERE id = 1;
zalozitPokladnu: INSERT INTO pokladna (id, eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms, zmeneno)
                 VALUES (1, :eicPopl, :idJednotky, :idPokl, :cisloZarizeni, :mezniDobaMs, :zmeneno);
upravitPokladnu: UPDATE pokladna SET eic_popl = :eicPopl, id_jednotky = :idJednotky, id_pokl = :idPokl,
                 mezni_doba_ms = :mezniDobaMs, zmeneno = :zmeneno WHERE id = 1;
zmenitZarizeni:  UPDATE pokladna SET cislo_zarizeni = :cisloZarizeni, id_pokl = :idPokl, zmeneno = :zmeneno WHERE id = 1;

-- DbInfo.sq
novaInstalace:   UPDATE db_info SET instalace = :instalace WHERE id = 1;

-- Udalost.sq
posledniTypuSPrefixem:
SELECT id, cas, detail FROM udalost WHERE typ = :typ AND substr(detail, 1, length(:prefix)) = :prefix ORDER BY id DESC LIMIT 1;
-- ruční vyloučení a rok odložených z auditu volby (oponent 15, 20)
auditVolbyOd:
SELECT cas, detail FROM udalost
WHERE typ IN ('ROZHODNUTI_ZARIZENI', 'KLON_INSTALACE', 'RESTART_RADY', 'ZMENA_POKLADNY')
  AND (instr(detail, ';rucne=') > 0 OR instr(detail, ';posledni=') > 0 OR instr(detail, ';rokOdl=') > 0) AND cas >= :od;

-- Polozka.sq
podleTrzby: SELECT poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem FROM polozka WHERE trzba_id = :id ORDER BY poradi;
```

`rowid` v `cislo_dokladu` (textový PK, tabulka s rowid, bez mazání) roste monotónně; ověří test. `RETURNING` nejde (Android 12 = SQLite 3.32).

### 2.5 Změny DDL (jen nové objekty; `16` kap. 8, Q3 A)

| Objekt | Podmínka `RAISE(ABORT, …)` | Důvod |
|---|---|---|
| `rada_jen_plny` (BEFORE INSERT `ciselna_rada`) | `(SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY'` | nález 8; fail-closed bez `db_info` |
| `cislo_jen_plny` (BEFORE INSERT `cislo_dokladu`) | totéž | nález 8; `rezervace_qr` vyžaduje číslo (D4) |
| `cislo_z_rady` (BEFORE INSERT `cislo_dokladu`) | `new.poradi IS NOT (SELECT posledni FROM ciselna_rada WHERE rok = new.rok AND zarizeni = new.zarizeni)` | nález 10: číslo = právě zvýšené `posledni` |
| `rada_po_jedne` (BEFORE UPDATE OF `posledni`) | `new.posledni IS NOT old.posledni + 1` | nález 10: s `cislo_z_rady` platí `count(cislo_dokladu) = posledni` (oponent 13, bezpecak N1); obnova ve fázi 4 přehrává po jednom. Mění hlášky testů `CiziKliceTest:110`, `CiselnaRadaSchemaTest:30` |
| `rezervace_polozka_kontrola` (BEFORE INSERT) | `coalesce(length(new.nazev) BETWEEN 1 AND 100 AND new.mnozstvi_tisicin != 0, 0) = 0` | nález 9 |
| `trzba_shoda_cisla` (BEFORE INSERT `trzba`) | neexistuje číslo, kde `ucel IN ('HOTOVE','STORNO') AND pridelen = new.dat_trzby`, nebo `ucel = 'QR' AND uzavren = new.dat_trzby AND r.celkem = new.celk_trzba AND r.castka_qr = new.castka_qr` (LEFT JOIN `rezervace_qr`) | bezpecak N2: čas a částky tržby = čas a rezervace čísla. Fixture testů `TrzbaSchemaTest`, `StornoSchemaTest` upravit |
| `pokladna_z_audit` (BEFORE UPDATE OF `cislo_zarizeni`) | `new.cislo_zarizeni IS NOT old.cislo_zarizeni AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ IN ('ROZHODNUTI_ZARIZENI','KLON_INSTALACE','RESTART_RADY','ZMENA_POKLADNY') AND u.cas = new.zmeneno AND instr(u.detail, ';z=' \|\| old.cislo_zarizeni \|\| '->' \|\| new.cislo_zarizeni) > 0)` | bezpecak S4: změna Z jen s auditem zapsaným těsně předtím |
| `db_info_instalace_audit` (BEFORE UPDATE OF `instalace`) | `new.instalace IS NOT old.instalace AND NOT EXISTS (… u.id = max(id) AND ((u.typ = 'KLON_INSTALACE' AND substr(u.detail, 1, 8) = 'situace=') OR u.typ = 'OBNOVA_ZALOHY'))` | bezpecak S4; `OBNOVA_ZALOHY` pro fázi 4 |
| index `cislo_pridelen ON cislo_dokladu (pridelen)` | – | oponent 6 |
| index `pokus_prijato ON pokus_odeslani (dat_prij) WHERE stav = 'PRIJATO'` | – | oponent 6: `datPrijOvereny` |

- Tabulky, sloupce a výčty se nemění. `TypUdalosti` stačí (kap. 8).
- `1.db` se přegeneruje, zlatý seznam `SchemaSnimekTest` +9 triggerů +2 indexy.
- Triggery auditu lze po zmrazení vyměnit (`DROP TRIGGER` v `.sqm` se záznamem Z11, O11).

### 2.6 Statická kontrola (`tools/ci/kontrola-sql.pl`)

Rozsah všech nových a upravených pravidel = **všechny produkční `.kt`** jako u Z12, ne jen `core/src` (bezpecak S5).

| Pravidlo | Obsah | Povoleno |
|---|---|---|
| **Z14c (úprava)** | `ulozStavRady`, `ulozCasFs`, `StavRadyTrezor`, `poCommitu` | deklarace v `Platforma.kt`; obal `platform/BezpecnyTrezor.kt`; `rada/StavRadyTrezor.kt`; `poCommitu` jen `prodej/`. **Nikdy `zarizeni/`** |
| **Z15 [MERGE]** | `zalozitRadu`, `zvysitRadu`, `vlozitCislo`, `overZarizeniProProdej(`, `predProdejem(`, `overRezervaciProtiTrezoru(` | jen `rada/PrideleniCisla.kt`; `predProdejem(` a `overRezervaciProtiTrezoru(` navíc `prodej/ProdejServiceImpl.kt`; deklarace v `PokladnaCore.kt` |
| **Z15b** | `ulozitPokladnu`, `trzbaQueries.vlozit`, `pouzitRezervaci`, `propadnout`, `zmenitZarizeni`, `novaInstalace`; `PokladnaDb(`, `PokladnaDb.Schema`, `*Queries` | `ulozitPokladnu` nikde; `vlozit`/`pouzitRezervaci` jen `prodej/`; `propadnout` `prodej/` a `rada/VolbaZ.kt`; `zmenitZarizeni`, `novaInstalace` jen `rada/VolbaZ.kt`; `PokladnaDb`/`Queries` mimo `core/src` nikde |
| **Z15c (nové)** | literál `\b(INSERT\|UPDATE\|DELETE)\b[^"]*\b(ciselna_rada\|cislo_dokladu\|rezervace_\w+\|trzba\|polozka\|pokladna\|db_info\|udalost)\b`; literál `"(BEGIN\|COMMIT\|ROLLBACK\|SAVEPOINT\|RELEASE)\b` | jen `db/` (a stávající výjimky 2b) |
| **Z16** | `\btransaction(WithResult)?\s*[({]` | `db/BranaDb.kt`, `db/SpravaSchematu.kt` (migrace, oponent 12) |

Samotest dostane vzorky obejití (`driver.execute(null, "UPDATE ciselna_rada …")`, `.transaction{`, `stavRady.poCommitu` v `zarizeni/`, `PokladnaDb(driver)` v `shared`).

---

## 3. Číselná řada a přidělení

### 3.1 Formát (R8)

`RR` = `PragueTime.rok(ted) % 100`, `Z` = `pokladna.cislo_zarizeni`, `NNNNNNN` = 1…9 999 999. Formát bez `String.format`:

`(rok % 100).toString().padStart(2,'0') + z + n.toString().padStart(7,'0')`

Test hlídá shodu s CHECK `printf`.

### 3.2 Kostra prodejní transakce

```kotlin
private suspend fun <T> transakce(blok: PokladnaDb.() -> Interni<T>, poCommitu: (T) -> Unit): ProdejVysledek<T> {
    if (core.rezim == RezimDb.JEN_OVERENI) return JenOvereni
    if (core.prostredi == PRODUKCE) stavRady.nactiJednou()                // IO mimo dispečer, single-flight
    return try {
        withContext(zapis.dispatcher + NonCancellable) {                  // commit a kroky po něm nelze přerušit (vzor zavriPodZamkem)
            brana.operace {
                val r = zapis.zapisovaTransakce(blok)
                when (r) {
                    is Interni.Restart -> { core.vystavRestartRady(r.rozdil); RestartRady }   // _rozhodnuti jen na dispečeru
                    is Interni.Ok -> {
                        runCatching { poCommitu(r.hodnota) }.onFailure { log.w { "Po commitu: ${it::class.simpleName}" } }
                        Ok(r.hodnota)                                     // po commitu VŽDY Ok (oponent 1)
                    }
                    is Interni.Odmitnuto -> r.vysledek
                }
            }
        }
    } catch (e: CancellationException) { throw e                          // jen před vstupem do NonCancellable
    } catch (e: ZarizeniNeovereneException) { ZarizeniNeovereno(e.duvod)
    } catch (e: DbZavrenaException) { DbNedostupna(core.zdravi.value)
    } catch (e: Exception) { if (core.zdravi.value != OK) DbNedostupna(core.zdravi.value) else Chyba(e::class.simpleName ?: "?") }
}
```

- `poCommitu` (trezor, háček PR 6) se nikdy neblokuje: jen paměť a `launch` ve scope core.
- Proběhne vždy, i když volající mezitím zrušil. Pak se ztratí jen návratová hodnota. **Požadavek fáze 4:** UI volá prodej ve scope nezávislém na obrazovce a po návratu načte poslední tržbu. Tím se brání dvojímu prodeji.
- Odmítnutí bez výjimky (`Interni.Odmitnuto`) commitne jen audit, který se zapsal před ním (kap. 3.5). Rollback nastane jen u výjimky.

### 3.3 `predProdejem`, `prideleni`, kontrola rezervace

```kotlin
fun PokladnaDb.predProdejem(): Predprodej {
    check(driver.currentTransaction() != null)
    core.overZarizeniProProdej()                                     // [MERGE] (c): rozhodnutí, značka, K5, TREZOR_BEZ_PODPORY
    val ted = hodiny.ted()
    val p = pokladna() ?: return Odmitnuto(Nenakonfigurovano)
    val v = KontrolaHodin.vyhodnot(ted, vstupyHodin(ted))            // kap. 4
    if (v is Neverohodne) { AuditProdeje.neverohodnyCas(this, v, ted)
        return Odmitnuto(NeverohodnyCas(v.duvod, if (v.potvrditLze) TokenPotvrzeni(ted, v.duvod) else null)) }
    return Ok(KontextProdeje(ted, PragueTime.rok(ted), p, varovaniCasu(v, ted)))   // odlehlé roky, PredMinimalnimDatem
}

fun PokladnaDb.prideleni(ucel: UcelCisla, sestavData: ((KontextProdeje, String) -> String?)?): Prideleni {
    val k = predProdejem().okNeboVrat { return it }
    val z = k.pokladna.z
    val n = (posledniVRade(k.rok, z) ?: 0) + 1                       // nic nezapsáno
    if (n > 9_999_999) return Odmitnuto(RadaVycerpana)
    stavRady.maximum(k.rok, z)?.let { vT ->                          // [MERGE] (b); PRODUKCE
        if (n <= vT) { AuditProdeje.restartZjisten(this, k.rok, z, n - 1, vT, k.ted); return Restart(RozdilRady(k.rok, z, (n - 1).takeIf { it > 0 }, vT)) }
    }
    val porad = formatPoradCis(k.rok, z, n)
    val data = sestavData?.let { it(k, porad) ?: return Odmitnuto(NeplatnaData) }   // před zápisem čísla
    zalozitRadu(k.rok, z); check(zvysitRadu(k.rok, z) == 1L)         // až po kontrolách (evidencePrazdna)
    vlozitCislo(porad, k.rok, z, n, ucel, if (ucel == QR) REZERVOVANO else POUZITO, k.ted, if (ucel == QR) null else k.ted)
    return Ok(porad, k, data, StavRady(k.rok, z, n).takeIf { core.prostredi == PRODUKCE })
}

/** T2a (oponent 3): rezervace ze starší kopie DB – čísla řady mohla evidovat ztracená DB. */
fun PokladnaDb.overRezervaciProtiTrezoru(rok: Int, z: Int): RozdilRady? {
    val vT = stavRady.maximum(rok, z) ?: return null
    val vDb = posledniVRade(rok, z) ?: 0
    return if (vDb < vT) RozdilRady(rok, z, vDb, vT).also { AuditProdeje.restartZjisten(this, rok, z, vDb, vT, hodiny.ted()) } else null
}
```

- **(b) porovnává položku trezoru se stejným `(rok, Z)` jako přidělované číslo**, bez ohledu na potvrzení roku. Kryje i cesty po potlačení `CIZI_ZNACKA` a po `potvrdPuvodniTelefon`, kde krok 7 restart nekontroluje (`24` 14). Stav trezoru se načte při prvním prodeji v běhu.
- **`RESTART_RADY` z přidělení nebo z T2a:** vznikne `RozhodnutiZarizeni(RESTART_RADY, …, situace = Situace.spocti(Podklad.RestartRady(inst, z, [rozdil])))`. Další prodej zastaví už `overZarizeniProProdej`, audit se tedy neopakuje.

### 3.4 Stav řady v trezoru

| Krok | Chování |
|---|---|
| načtení | `nactiJednou()` před 1. prodejem v běhu (`Mutex`, IO, mimo dispečer). Neúspěch → zkusí znovu další prodej |
| podpora | `podporujeStavRady == false` v PRODUKCI → `overZarizeniProProdej` hodí `TREZOR_BEZ_PODPORY`. Prodej stojí, fronta běží (bezpecak V2, fail-closed). `null` (výjimka) = jako `Nedostupny` |
| `Nedostupny` | prodej pokračuje (jako ř. 2/11 `24`). Audit `TREZOR_NEDOSTUPNY(op=STAVY;kod=…)` 1×/24 h ve vlastní `zapisovaTransakce` na dispečeru. Splní-li se kritérium K5 (≥ 4 záznamy téhož detailu za 96 h, evidence neprázdná, kód mimo `prechodneKody`), další prodej hodí `TREZOR_DLOUHODOBE` (bezpecak S3; rozšíření K5 [R] z kroku 7 na běh) |
| (b) | `maximum(rok, Z)` = max(načteno, zapsáno v běhu) |
| zápis | po commitu, jen PRODUKCE, rok = `rok(ted)` (`require`). Paměť ihned; trezor sloučeně (nejvyšší `n` pro `(rok, Z)`), jeden zápis naráz. Chyba → `TREZOR_NEDOSTUPNY(op=ZAPIS_RADY;kod=…)` 1×/24 h, bez blokace |
| zavření | `zavri()` → `dokonci()` (limit 2 s) před zavřením driveru |

[D] Selhání zápisu stavu řady prodej neblokuje (trezor smí být pozadu, `16` 6.2), riziko R3.

### 3.5 Pořadí kroků a co se commitne

| Krok | Výsledek | Commit |
|---|---|---|
| 1 `overZarizeniProProdej()` | `ZarizeniNeovereno` | nic (výjimka) |
| 2 `ted`, pokladna | `Nenakonfigurovano` | nic |
| 3 hodiny | `NeverohodnyCas(token?)` | audit `NEVEROHODNY_CAS` |
| 3b varování | odlehlý rok, `PredMinimalnimDatem` | audit `ODCHYLKA_CASU` (odlehlý rok) |
| 4 `n` | `RadaVycerpana` | audit z 3b |
| 5 (b) trezor | `RestartRady` | audit `RESTART_RADY(zjisteno;…)` |
| 6 Data | `NeplatnaData` | audit z 3b (číslo se nespotřebuje) |
| 7 řada, číslo, tržba, položky | výjimka → rollback | vše |

### 3.6 Přechod roku a hranice

- `RR` z okamžiku přidělení, řada se zakládá líně.
- QR z 31. 12. zaplacená 1. 1. má `RR` starého roku a `dat_trzby` nového; přípustné.
- `n > 9 999 999` → `RadaVycerpana`.

---

## 4. Kontrola hodin (D-d)

### 4.1 Vstupy (čtené v transakci přidělení)

| Vstup | Zdroj |
|---|---|
| `minCasKodu` | konstanta `MIN_CAS_KODU_S` (kap. 4.7) |
| `posledniCasDb` | `max(posledniCasTrzeb, posledniCasCisel)`; při potvrzení (kap. 4.5) maximum z variant `…Po` a `…Do` |
| `rokyVlastni` | `maxRokCisel` (při potvrzení `…Po`/`…Do`) |
| `datPrijOvereny` | `datPrijOvereny` (pokusy `PRIJATO`, \|`dat_prij` − `dat_odesl`\| ≤ 600 s); v PR 5 `null` |
| `casFs` | [P1 A] trezor (načteno se stavy) |
| `rokOdlozenych` | max z `PokladnaCore.rokyOdlozenych` (poslední `nactiVolbuZ`) a `rokOdl` z auditu volby (`auditVolbyOd`) |
| `stavyTrezoru` | `StavRadyTrezor` (PRODUKCE) |
| `potvrzeni` | `posledniTypuSPrefixem(NEVEROHODNY_CAS, 'potvrzeno;')` |
| `datumOvereno` | PRODUKCE: `casFs ≠ null`, existuje pokus `PRIJATO`, nebo audit `potvrzeno;duvod=OVERIT_DATUM` |
| `evidencePrazdna` | `evidencePrazdna` (2c) |

### 4.2 Pravidla (pořadí; první zásah rozhoduje)

| # | Podmínka | Důvod | Token (potvrdit lze) |
|---|---|---|---|
| 1 | `rok(ted) ∉ 2026..2099` | `ROK_MIMO_ROZSAH` | ne |
| 2 | `ted < minCasKodu` | `PRED_VERZI_APLIKACE` | ne |
| 3 | `ted < posledniCasDb − 300` | `PRED_POSLEDNIM_ZAZNAMEM` | ano [P2] |
| 4 | `ted < max(datPrijOvereny, casFs) − 300` | `PRED_CASEM_FS` | ne |
| 5 | `rok(ted) < R` (kap. 4.3) | `ROK_PRED_POTVRZENYM` | ano, jen když R plyne jen z `rokyVlastni` |
| 6 | [P1 A] PRODUKCE ∧ `evidencePrazdna` ∧ ¬`datumOvereno` | `OVERIT_DATUM` | ano (jednorázově) |
| – | odlehlé roky; `ted < MIN_DATUM_TRZBY(prostředí)` | `Ok` + varování | – |

- **Vypuštěno `ROK_ZA_CASEM_FS`** (`rok > rok(dat_prij) + 1`) [ODCHYLKA `16` 6.2, `06` 11]. Po pauze delší než rok (sezónní prodej) by blokovalo natrvalo, protože bez tržby nepřijde odpověď FS a `dat_prij` se neposune. Hodiny napřed zachytí FS varováním 4 (`03` 1.3: `dat_trzby` > 2 h v budoucnosti) a PR 6/8 je ohlásí jako `ODCHYLKA_CASU`. Po návratu hodin platí pravidla 3 a 5.
- **Pravidlo 4 bere jen ověřený čas FS.** Jediná odpověď s budoucím `dat_prij` (podpis odpovědi se do fáze 5 neověřuje) tak trvale nezablokuje.
- `MIN_DATUM_TRZBY`: PRODUKCE 1. 1. 2027 0:00, PG 1. 7. 2026 0:00 (`02` 1.1). Jde jen o varování, FS by vrátil varování 5 (kontrolor 6).
- **PLAYGROUND:** pravidla 1–5 bez trezoru a bez pravidla 6. `JEN_OVERENI` kontrolu nespouští.

### 4.3 Potvrzený rok R a osamělý rok (`24` 6.2, 14)

```
R = max(rokyVlastni ∪ {rokOdlozenych} ∪ { r : položky trezoru s rokem r mají ≥ 2 různá Z })
odlehleRoky = { s.rok : s.rok > rok(ted), rok s.rok není potvrzený }   → ODCHYLKA_CASU("zdroj=TREZOR;rok=<r>") 1×/24 h, prodej pokračuje
```

- Roky odložených DB se zapíšou do auditu volby Z (`rokOdl=<max>`) a čtou se z něj. Restart procesu mezi volbou a prvním prodejem je tedy nezapomene (oponent 20).
- `zvolZ` odmítne, je-li `rok(ted) < max(rok odložených z tokenu)`.

### 4.4 Doplňkový zdroj [P1]

**Problém:** po ztrátě DB s hodinami vrácenými o rok:

- se `porad_cis` nekoliduje (jiné `RR`);
- Data nesou chybné `dat_trzby` a FS ho neoznačí, protože varování 5 hlásí až posun o více než 2 roky do minulosti (`03` 1.3; ověřeno).

**Doporučeno A**, kombinace dvou opatření:

- **čas FS v trezoru:** PR 6 po `PRIJATO` (shoda UUID a prostředí) zapíše `ulozCasFs(dat_prij)`, jen když \|`dat_prij` − `ted`\| ≤ 600 s. PR 5 ho čte (pravidlo 4).
- **jednorázové potvrzení data** u nové produkční DB bez ověřeného času (pravidlo 6): je celé v PR 5 a kryje i odinstalaci na Androidu.

Při trvalé odchylce hodin nad 10 min se čas FS nikdy nezapíše; pak chrání jen pravidlo 6 a ODCHYLKA z PR 6.

### 4.5 Potvrzení času obsluhou (`potvrdCasTelefonu`, [P2 A], [P1 A] pravidlo 6)

1. Vstupem je jen `TokenPotvrzeni` z verdiktu (`internal` konstruktor; bezpecak S1).
2. V transakci se verdikt **přepočítá** s čerstvým `ted`. Potvrzení se zapíše, jen když:
   - verdikt má stejný důvod;
   - důvod lze potvrdit;
   - \|`ted` − `token.ted`\| ≤ 600 s.

   Jinak `NeverohodnyCas` s novým tokenem.
3. Audit `NEVEROHODNY_CAS("potvrzeno;duvod=<D>;ted=<t>;idT=<max trzba.id>;idC=<max cislo_dokladu.rowid>")` (`snimekId`).
4. **Vylučování podle snímku, ne času** (bezpecak V1, oponent 4):
   - mimo kontrolu jsou jen záznamy s `id ≤ idT` (`rowid ≤ idC`) a časem nad `t + 300`, resp. rokem nad `rok(t)`;
   - záznamy vzniklé po potvrzení se počítají vždy (dotazy `…Po`), takže pozdější vrácení hodin se znovu chytí;
   - platí poslední potvrzení.
5. `OVERIT_DATUM`: stejný mechanismus, audit `potvrzeno;duvod=OVERIT_DATUM;…` splní pravidlo 6.
6. **PR 6:** první `PRIJATO` po potvrzení porovná `dat_prij` s `ted`. Při \|Δ\| > 600 s zapíše `ODCHYLKA_CASU("zdroj=POTVRZENI;…")` a ukáže trvalé upozornění (bezpecak S1).
7. UI: za PINem ukáže čas posledního záznamu a obsluha opíše dnešní datum (oponent 18). `JEN_OVERENI` → `JenOvereni`.
8. **Riziko U8** (insider): obsluha může potvrdit hodiny skutečně pozadu a nevratně zapsat chybné `dat_trzby`. Do zápisu času FS (P1 A) to odhalí jen bod 6, s audit trailem. Proto P2 nabízí i variantu B.

### 4.6 Audit a rate-limit

- `NEVEROHODNY_CAS("duvod=<D>;ted=<t>;mez=<m>")`: 1× za 10 min pro důvod.
- `ODCHYLKA_CASU`: 1× za 24 h pro rok.
- Čas v budoucnosti = mimo okno, tedy zapsat (vzor `24` 7.1).

### 4.7 Minimální čas kódu [D]

`MIN_CAS_KODU_S` = 1. 12. 2026 0:00 Prague, konstanta v `core`. Aktualizuje se při vydání (checklist `21`). Generování z času buildu se nepoužije (reprodukovatelnost).

---

## 5. Prodej

### 5.1 Validace vstupu (čistá) [D]

| Pravidlo | Chyba |
|---|---|
| `celkem` 1…9 999 999 999 hal.; storno `castka` totéž | `CASTKA_MIMO_ROZSAH` |
| QR: `0 ≤ castHotove < celkem` | `CAST_HOTOVE_NEPLATNA` |
| položky ≤ 200 | `PRILIS_POLOZEK` |
| položka: `nazev` po ořezu 1–100 znaků, bez řídicích znaků a bez Unicode Cf (U+200B–F, U+202A–E, U+2066–9); `mnozstviTisicin ≠ 0`, \|m\| ≤ 99 999 000; \|cena\| < 10¹⁰; součin s kontrolou přetečení (bez `Math.*Exact`, bezpecak N3); `cenaCelkem` = zaokrouhlení `m × cena / 1000` (polovina od nuly) | `POLOZKA(i)` |
| položky neprázdné → `Σ cenaCelkem + doplnek == celkem` | `SOUCET_POLOZEK` |
| doplněk: `ZAOKROUHLENI` \|x\| ≤ 99 hal., `SPROPITNE` > 0; jen hotovostní část (u QR \|x\| ≤ `castHotove`); bez položek nedává smysl | `DOPLNEK` |

**Doplněk** (kontrolor 2, `03` 1.3, 2.4):

- `celk_trzba` v Datech = skutečně přijatá částka;
- doplněk se uloží jako syntetická položka „Zaokrouhlení“ / „Spropitné“ (množství 1 000);
- QR část zůstává přesná.

### 5.2 Hotově (T1)

```kotlin
suspend fun prodejHotove(polozky, celkem, doplnek) = validace(…) ?: transakce({
    when (val p = prideleni(HOTOVE) { k, porad -> DataTrzby.sestav(k.pokladna, porad, k.ted, celkem.hodnota) }) {
        is Ok -> { trzbaQueries.vlozit(…, datTrzby = p.k.ted, castkaHotove = celkem, castkaQr = 0, dataXml = p.data, …)
                   val id = vlozenoId(); vlozitPolozky(id, polozky + doplnek?.jakoPolozka())
                   Interni.Ok(NovaTrzba(TrzbaId(id), p.porad, p.k.ted, p.k.varovani), p.stavRady) }
        is Restart -> Interni.Restart(p.rozdil)
        is Odmitnuto -> Interni.Odmitnuto(p.vysledek)
    }
}, poCommitu = { stavRady.poCommitu(it.stav); poVznikuTrzby.poVzniku(it.id) })
```

### 5.3 QR (T2, T2a, T2b; N3)

**T2 `rezervujQr`:**

1. validace;
2. otevřená rezervace → `RezervaceExistuje`;
3. `prideleni(QR)`;
4. `vlozitRezervaci(castka_qr = celkem − castHotove, celkem)` + položky (včetně doplňku);
5. po commitu `stavRady.poCommitu` a `rezervaceTohotoBehu += porad`.

**T2a `zaplacenoQr`:**

1. `predProdejem()` [MERGE];
2. `rezervace(porad)`, jinak `RezervaceNeplatna`;
3. **`overRezervaciProtiTrezoru(rok, z)` ≠ null → `RestartRady`** (oponent 3) [MERGE];
4. `celkem == r.celkem ∧ celkem − castHotove == r.castka_qr`, jinak `NesouladCastky`;
5. Data z aktuální konfigurace a `ted`; při selhání `NeplatnaData`, rezervace zůstává;
6. `pouzitRezervaci(uzavren = ted)` → tržba → položky z rezervace → `smazatRezervacniPolozky`;
7. varování `DokoncenoPozde`, je-li `ted − pridelen > 3600` (kontrolor 5);
8. po commitu háček, odebrat z `rezervaceTohotoBehu`, přepočet upozornění.

**T2b `zrusQr`:**

- bez `predProdejem` (zrušení nic neeviduje);
- `propadnout(ZRUSENO` pro rezervaci z tohoto běhu, jinak `NEDOKONCENO)` + smazat položky + `CISLO_PROPADLO`.

`castHotove = celkem` je prodej hotově. Změna částky = zrušit a vytvořit novou rezervaci.

### 5.4 Rezervace po pádu, s klonem, s restartem

| Situace | Chování |
|---|---|
| z minulého běhu | trvalé `NedokoncenaQr` (2b); dokončit (UI ukáže `pridelen`, `DokoncenoPozde`) nebo zrušit (`NEDOKONCENO`) |
| z tohoto běhu | nehlásí se jako `NedokoncenaQr` (snímek `rezervaceTohotoBehu`) |
| s klonem | do vyřešení Zaplaceno stojí, Zrušit jde (ale propadlá čísla klonu a originálu se mohou lišit – R7). `zvolZ(puvodniProdava = true)` → propadne; `false` → zůstane |
| s `RESTART_RADY` | Zaplaceno → `RestartRady` (T2a krok 3); při `zvolZ` propadne vždy [D] |
| změna Z v nastavení | zůstane |

### 5.5 Storno (T3)

1. Validace; položky storna volitelné (`Σ = −castka`).
2. `podleId` → `PUVODNI_NEEXISTUJE` / `NENI_PRODEJ`; `PREVYSUJE_ZBYTEK`; `ODMITNUTA` podle [P3].
3. `prideleni(STORNO)` s Daty:
   - `celk_trzba = −castka`;
   - `dat_trzby` = teď;
   - aktuální `eic_popl`, `id_jednotky`, `id_pokl` (`03` 2.3).
4. `castka_hotove`/`castka_qr` podle `zpusob`; `puvodni_trzba_id`.
5. Po commitu jako T1.

Bez technické vazby v Datech. Storno přes rok je povolené (N11).

### 5.6 Data

```kotlin
fun DataTrzby.sestav(p, porad, datTrzby, celkem): String? {
    val xml = EetXml.dataElement(EetXml.dataAttributes(TrzbaData(p.eicPopl, p.idJednotky, p.idPokl, porad, datTrzby, celkem)))
    if (xml.encodeToByteArray().size > 512) return null                     // v1 Data ~200 B (kontrolor 8)
    return if (EetPriprava.kontrolaDat(xml) == null) xml else null          // [P6 A]
}
```

- Nic z certifikátu se nepotřebuje.
- **Požadavek PR 4:** import odmítne certifikát, se kterým by obálka s Daty 512 B přesáhla 12 000 B. Test s fake signerem přes `EetPriprava`.
- **Invariant serializace** (`20` 8): `DataTrzbyTest` porovná uložená Data s `EetXml.dataElement` a ověří, že projdou `priprav` s fake signerem.

### 5.7 Stavy po PR 5

```mermaid
stateDiagram-v2
  [*] --> POUZITO: hotově / storno (T1, T3: tx s tržbou)
  [*] --> REZERVOVANO: QR zobrazen (T2)
  REZERVOVANO --> POUZITO: Zaplaceno (T2a)
  REZERVOVANO --> PROPADLO: Zrušit v tomto běhu (ZRUSENO)
  REZERVOVANO --> PROPADLO: po pádu / klon „originál prodává“ / restart řady (NEDOKONCENO)
  POUZITO --> [*]
  PROPADLO --> [*]
```

```mermaid
stateDiagram-v2
  [*] --> CEKA: prodej / Zaplaceno / storno – data_xml jednou, bez pokusu
  CEKA --> [*]: dál PR 6
```

---

## 6. Volba Z a `id_pokl`

### 6.1 Situace

| Situace | Vstup | Zápis | Audit (před změnou) |
|---|---|---|---|
| onboarding PRODUKCE (ř. 7/8, bez rozhodnutí) | `nactiVolbuZ(rucne)` | `zalozPokladnu` | `ZMENA_POKLADNY("prvni;z=-><b>;drivePouzivano=0\|1[;rucne=…][;posledni=…][;rokOdl=…]")` |
| onboarding s `NOVA_DB` (ř. 3, 4) | `nactiVolbuZ(r, rucne)` | `zalozPokladnu` | `ROZHODNUTI_ZARIZENI("situace=…;duvod=NOVA_DB;volba=NOVE_Z;z=-><b>;…")` |
| `NOVA_DB` při nakonfigurované pokladně s prázdnou evidencí (oponent 8) | `nactiVolbuZ(r, rucne)` | `zvolZ`; smí potvrdit stávající Z | `ROZHODNUTI_ZARIZENI(…;z=<a>-><a>)` |
| klon (`JINA_INSTALACE`, `ZNACKA_CHYBI`) | `nactiVolbuZ(r, rucne)` | `zvolZ` + nová `instalace` | `KLON_INSTALACE("situace=…;duvod=<D>;volba=NOVE_Z;z=<a>-><b>;puvodniProdava=0\|1;idPokl=NOVE\|BEZE_ZMENY…")` |
| `RESTART_RADY` | `nactiVolbuZ(r, rucne)` | `zvolZ` | `RESTART_RADY("situace=…;…;z=<a>-><b>")` |
| nastavení | `nactiVolbuZ(rucne)` | `zvolZ` | `ZMENA_POKLADNY("zmena;z=<a>-><b>…")` |
| PLAYGROUND | – | `zalozPokladnu(null, …, z = 0)`; `zvolZ` → `Nepovoleno` | `ZMENA_POKLADNY("prvni;z=->0")` |

- [D] **Volba bez rozhodnutí** používá stejné čtení pod zámkem (`r = null`). Varianta „ř. 7/8 + stavy → `NOVA_DB`“ se nepoužije, protože by měnila detekci 2c.
- **`NOVA_DB` s prázdnou evidencí:** zdroj `DB_POKLADNA` se nevylučuje. Z této DB nikdy nevydalo číslo a jinak by se zbytečně spálilo Z [ODCHYLKA `24` 5.2 „`DB_POKLADNA` vždy tvrdě“].

### 6.2 Ruční vyloučení a neúplnost ([K3 A], [K6])

- `drivePouzitaZ` → `ZdrojZ.OBSLUHA` tvrdě (aditivní hodnota výčtu v Kotlinu).
- `posledniCislo` (formát `RRZNNNNNNN`) → jeho Z tvrdě pro rok ≥ aktuální − 1.
- Obojí se zapíše do auditu a `nactiVolbuZ` to čte zpět (`auditVolbyOd`, včetně samotného `posledni=`, oponent 15).
- **Onboarding PRODUKCE:**
  - `OdpovediOnboardingu.drivePouzivano` je povinné, bez výchozí hodnoty (oponent 10);
  - `true` bez údajů → volba je neúplná.
- Neúplná volba bez `potvrzeniNeuplne` → `VyzadujePotvrzeni`; `navrhZ` se nezobrazí jako výchozí.
- `stavyRady` `Nedostupny` → volba neúplná, nikdy úplná „bez trezoru“ (bezpecak N4).

### 6.3 Transakce „nové Z“ (`zvolZ`)

```kotlin
suspend fun zvolZ(volba, z, idPokl, odp): ZmenaZVysledek = try {
    if (prostredi != PRODUKCE || rezim != PLNY) return Nepovoleno
    val t = volba.token
    val cteni = withContext(Dispatchers.IO) { /* značka, alias aktivního certifikátu, stavy řady – čerstvě */ }
    val inst = …; var novaInst: String? = null
    val v = withContext(zapis.dispatcher + NonCancellable) { brana.operace {
        if (t.r !== _rozhodnuti.value || t.generace != generaceVolby) return@operace Neaktualni     // [MERGE] identita r
        val ted = ted(); if (KrokZarizeni.rokZ(ted) != t.rok) return@operace Neaktualni
        val p = zapis.zapisovaTransakce {
            if (t.r != null && !platiStale(t.r, cteni)) return@zapisovaTransakce Neaktualni
            val vol = Volba.prepocet(vlastniDb(this, t.rok, bezDbPokladna = nova_db_prazdna(t.r)), cteni.stavy,
                                     t.odlozeneNalezy, t.rucne + rucneZAuditu(this))                   // [MERGE] volnaZ v transakci
            when { vol.volnaZ.isEmpty() -> return@zapisovaTransakce ZVycerpano
                   z !in vol.volnaZ -> return@zapisovaTransakce ZNeniVolne
                   !vol.uplne && !odp.potvrzeniNeuplne -> return@zapisovaTransakce VyzadujePotvrzeni }
            kontrolaHodinProVolbu(ted, t)?.let { return@zapisovaTransakce NeverohodnyCas(it) }      // vč. rok odložených
            val stare = pokladna()!!
            if (odp.puvodniProdava == true && idPokl == stare.idPokl) return@zapisovaTransakce IdPoklMusiBytNove
            val klon = t.r?.duvod in setOf(JINA_INSTALACE, ZNACKA_CHYBI)
            novaInst = if (klon) Uuid.random().toString() else null
            otevrenaRezervace()?.let { if ((klon && odp.puvodniProdava == true) || t.r?.duvod == RESTART_RADY) propadnoutRezervaci(it, NEDOKONCENO, ted) }
            AuditProdeje.noveZ(this, t.r, situaceAuditu(t.r, cteni.znacka, novaInst ?: inst), stare.z, z, odp, t, ted)   // PŘED změnou (S4)
            novaInst?.let { dbInfoQueries.novaInstalace(it) }                                        // trigger db_info_instalace_audit
            konfiguraceQueries.zmenitZarizeni(z, idPokl, ted)                                        // trigger pokladna_z_audit
            Zmeneno(false)
        }
        if (p is Zmeneno) { _rozhodnuti.value = null; generaceVolby++
            if (t.r != null && t.r.duvod != RESTART_RADY) krok7 = krok7.sZnackou(CEKA_BLOKUJE, null)   // oponent 21
            aktualizujUpozorneniZarizeni(); obnovOdvozenaUpozorneni() }
        p
    } }
    if (v !is Zmeneno || t.r == null || t.r.duvod == RESTART_RADY) v
    else Zmeneno(try { zkusZapsatZnacku() } catch (e: DbZavrenaException) { trezor.ulozZnackuInstalace(prostredi, novaInst ?: inst).ok }
                 catch (e: Exception) { false })                                                  // po commitu vždy Zmeneno (oponent 7)
} catch (e: CancellationException) { throw e } catch (e: DbZavrenaException) { Zavreno } catch (e: Exception) { Chyba(e::class.simpleName ?: "?") }
```

- **Pořadí** (`24` 7.1): transakce → `_rozhodnuti = null` → značka.
  - Do zápisu značky prodej stojí (`CEKA_BLOKUJE`).
  - Po restartu se u `ZNACKA_CHYBI` a ř. 3 otázka položí znovu.
  - U `CIZI_ZNACKA` audit s novou instalací potlačí další otázku.
- **`platiStale`:**
  - `NOVA_DB`, klon: `KrokZarizeni.znovu` vrátí stejné `(duvod, situace)`;
  - `RESTART_RADY`: rozdíl stále trvá (`porovnejRadu` nebo `posledni` v DB < trezor).
- **Z se mění jen přes volbu:** `upravPokladnu` Z nemá; `ulozitPokladnu` zakazuje Z15b; trigger `pokladna_z_audit` je pojistka.

### 6.4 `id_pokl` [P4]

- Výchozí podle [P4]: doporučeno `MOBIL-` + 4 znaky z `[A-HJ-NP-Z2-9]` (bez 0/O, 1/I, kontrolor).
- **Klon:**
  - „originál prodává dál = ano“ → nové `id_pokl` ≠ dosavadní, **nikdy odvozené ze Z** (ke N3);
  - „ne“ → beze změny + upozornění UI.
- `upravPokladnu` mění `id_pokl` s auditem `ZMENA_POKLADNY("pole=id_pokl")`. Převzetí `id_pokl` náhradním zařízením je přípustné (PP str. 8 př. 2).

### 6.5 První konfigurace (`zalozPokladnu`) a úprava

1. Pokladna existuje, nebo PRODUKCE s `volba == null` → `Nepovoleno` (bezpecak N4). Token: `r ===`, generace, rok.
2. PRODUKCE: `CEKA_BLOKUJE` bez rozhodnutí → nejdřív `zkusZapsatZnacku()`; neúspěch → `ZnackaNezapsana`.
3. Rozhodnutí ≠ `null` jen `NOVA_DB`, jinak `Neaktualni`.
4. Validace `UdajePokladny`:
   - formát EIČ, `id_jednotky`, `id_pokl` (STRING20) a mezní doba jsou tvrdé;
   - **kontrolní součet EIČ** (mod 11) a poslední cifra `id_jednotky` 1–4 jsou jen varování. Bez jejich potvrzení → `VyzadujePotvrzeniUdaju` (kontrolor 3: výjimka RČ 1954–1985, VČP neznáme; FS kontroluje jen strukturu).
5. Transakce:
   - kroky jako v kap. 6.3 (volnaZ, hodiny);
   - audit;
   - `zalozitPokladnu`;
   - při `NOVA_DB` pak `zkusZapsatZnacku()`.
6. **`upravPokladnu`:**
   - mění bez Z;
   - **změna EIČ jen bez tržeb `CEKA`/`ODMITNUTA` se starým EIČ** (`neodeslaneEic`) → jinak `EicNelzeZmenit` (oponent 11, [D]); jejich neměnná Data by po výměně certifikátu nešla odeslat;
   - audit `ZMENA_POKLADNY("pole=…")` (jen názvy polí, nikdy hodnoty EIČ).

### 6.6 Vyčerpání Z (O15) [P5]

`volnaZ` prázdné → `ZVycerpano`, prodej stojí. Úniková cesta podle [P5].

---

## 7. Propadlá čísla

- **Mezera** vzniká jen `PROPADLO` u QR čísla. Invariant: pro každou řadu `count(cislo_dokladu) = posledni` (vynucuje `cislo_z_rady` + `rada_po_jedne` v transakci).
- **Důvody** [D]:
  - `ZRUSENO` = rezervace tohoto běhu;
  - `NEDOKONCENO` = rezervace z minulého běhu, nebo propadnutí při novém Z (klon, restart);
  - `OBNOVA_ZALOHY` = fáze 4.
- **Evidence:** `cislo_dokladu` (časy, důvod) + `rezervace_qr` (částky; nemaže se) + audit `CISLO_PROPADLO`. Popis zboží se nezachovává (D3); pro prokázání mezery stačí.
- **Dotaz:** `propadlaCisla(od, doExkl)`.
- **Export a přehled řad:** fáze 4. Dotaz FS č. 3 (`16` 15) trvá.

---

## 8. Audit

**Formát `detail`:**

- `klic=hodnota` oddělené `;`, ASCII, ≤ 200 znaků;
- skládá ho jen `AuditProdeje` z enumů, čísel a zvalidovaného `porad` (bezpecak N4);
- nikdy EIČ, IČO, IBAN, instalace, značka, alias, Data.

| Typ | Detail | Kdy | Rate-limit |
|---|---|---|---|
| `NEVEROHODNY_CAS` | `duvod=<D>;ted=<t>;mez=<m>` | odmítnutí | 10 min / důvod |
| `NEVEROHODNY_CAS` | `potvrzeno;duvod=<D>;ted=<t>;idT=<n>;idC=<n>` | potvrzení (4.5) | – |
| `ODCHYLKA_CASU` | `zdroj=TREZOR;rok=<r>` | odlehlý rok | 24 h / rok |
| `RESTART_RADY` | `zjisteno;rok=<r>;z=<z>;vDb=<n>;vTrezoru=<m>` | (b), T2a | jednou |
| `CISLO_PROPADLO` | `porad=<p>;duvod=<d>` | T2b, nové Z | – |
| `ROZHODNUTI_ZARIZENI` / `KLON_INSTALACE` / `RESTART_RADY` | `situace=<16hex>;duvod=<D>;volba=NOVE_Z;z=<a>-><b>[;puvodniProdava=…][;idPokl=…][;neuplna=1][;rucne=…][;posledni=…][;rokOdl=…]` | vyřešení | – |
| `ZMENA_POKLADNY` | `prvni;z=-><b>;drivePouzivano=…` / `zmena;z=<a>-><b>…` / `pole=<…>` | konfigurace | – |
| `TREZOR_NEDOSTUPNY` | `op=STAVY;kod=<k>` / `op=ZAPIS_RADY;kod=<k>` | načtení / zápis stavu řady | 24 h |

Běžný prodej a storno audit nepíší. Detail změny Z vždy obsahuje `;z=<a>-><b>` (trigger `pokladna_z_audit`).

---

## 9. Prostředí (R1, R8, R22)

| | PG `PLNY` (debug) | PG `JEN_OVERENI` | PRODUKCE |
|---|---|---|---|
| Z | 0 | 0, jen konfigurace | 1–9 jen přes volbu |
| `ProdejService` | plně | vše `JenOvereni` (pojistky v triggerech) | plně |
| `overZarizeniProProdej` | nic | – | rozhodnutí, značka, K5, `TREZOR_BEZ_PODPORY` |
| kontrola hodin | pravidla 1–5 bez trezoru | – | vše |
| trezor | ne | ne | čte a zapisuje |
| odeslání | PR 6 | O12 | PR 6; do fáze 5 `PROSTREDI_NEPOVOLENO` (B-2) |

---

## 10. Souběh

- **Zápisy:** sériově na `zapis.dispatcher` v `zapisovaTransakce`, uvnitř `NonCancellable` a `brana.operace`. Pojistky v DB: unikátní indexy a triggery řady.
- **Bez TOCTOU:** `overZarizeniProProdej` běží uvnitř transakce; `_rozhodnuti` a `krok7` se mění jen na dispečeru [MERGE].
- **Pořadí zámků:** zámek záznamu → dispečer. Prodej bere jen dispečer, trezor čte předem.
- **`zvolZ` × prodej:** obojí na dispečeru. `generaceVolby` a rok tokenu zneplatní starou volbu.
- **`BranaDb.operace`** (oponent 9, `22` 15):
  - počítadlo rozběhnutých operací: zápisy, čtení `otevrenaRezervace`, `propadlaCisla`, `pokladna` (všechna přes dispečer a `brana.hlidej`, bezpecak N6), `hlasPoskozeni`;
  - `zavri()`: brána zavřít → počkat, až počítadlo klesne na 0 (limit 5 s) → kontrola na pozadí → `stavRady.dokonci()` → driver;
  - `hlasPoskozeni` spouští zavření asynchronně ve scope registru, takže na sebe nečeká;
  - Flow dotazy z PR 6 pojedou přes stejné počítadlo.
- **`nactiVolbuZ`** čte pod zámkem záznamu; `zavri` bere týž zámek (`24` 14).
- **Stav trezoru v paměti** se mění jen na dispečeru; `rezervaceTohotoBehu` je neměnný snímek v `AtomicReference`.

---

## 11. Testy

Testy jsou v `commonTest` (JVM, iOS simulátor, Android). Fake: hodiny, trezor (`podpora`, `stavyVysledek`, `casFs`), háček PR 6, `DataTrzby` (injekce).

**Invariant `InvariantRady`** po každém testu prodeje:

- `count = posledni`;
- nejvýš jedno `REZERVOVANO`;
- tržba ↔ číslo (účel, čas, částky);
- `data_xml` = sloupce.

| Třída | Ověřuje |
|---|---|
| `PrideleniCislaTest` | formát = CHECK `printf`; souvislost; přechod roku (CET, CEST); Z 0 / 1–9; `RadaVycerpana`; `cislo_z_rady`, `rada_po_jedne` (dvojí zvýšení → ABORT) |
| `PrideleniTrezorTest` **[MERGE]** | (b) odmítne, žádné číslo ani prázdná řada, audit, `RESTART_RADY`; **po potlačení `CIZI_ZNACKA`** a **po `potvrdPuvodniTelefon`**; **T2a:** rezervace ze starší kopie (DB 5, trezor 10) → `RestartRady` na obou cestách (oponent 3); jiný rok/Z nevadí; `Nedostupny` → projde + audit; K5 po 4 záznamech/96 h → `TREZOR_DLOUHODOBE`; **`podpora = false` v PRODUKCI → `TREZOR_BEZ_PODPORY` na všech prodejních cestách** (bezpecak V2); PG bez čtení a zápisu |
| `StavRadyZapisTest` | zápis jen PRODUKCE, rok = `rok(ted)`; selhání neruší, audit; sloučení; `zavri` počká; `nactiJednou` single-flight (2 souběžné prodeje → 1 čtení) |
| `TransakceNonCancellableTest` (oponent 1) | zrušení volající korutiny během transakce → tržba existuje, `poCommitu` proběhl; výjimka z háčku i ze `stavRady.poCommitu` → `Ok` |
| `OverZarizeniProdejTest` **[MERGE]** | všechny prodejní cesty při rozhodnutí, `CEKA_BLOKUJE`, K5 → `ZarizeniNeovereno`, SHA-256 evidence beze změny; Zrušit projde; PG neblokuje; souběh na dispečeru |
| `KontrolaHodinTest` (čistá) | tabulka 4.2 a pořadí; **pauza > 1 rok → prodej projde** (kontrolor 1); ověřený `dat_prij` ±600 s, budoucí neověřený ignorován (oponent 5); R ze tří zdrojů, osamělý rok; `OVERIT_DATUM` jen PRODUKCE, prázdná evidence, bez ověření |
| `KontrolaHodinDbTest` | audit commitnutý, rate-limit; `potvrdCasTelefonu`: token jiného důvodu nebo starší než 10 min → odmítnuto; **po potvrzení prodej v T, hodiny na T − 1 h → `PRED_POSLEDNIM_ZAZNAMEM`** (bezpecak V1); po Novém roce vrácení o rok → `ROK_PRED_POTVRZENYM`; `rokOdl` z auditu po restartu; `zvolZ` s rokem pod odloženými → `NeverohodnyCas`; `JEN_OVERENI` → `JenOvereni` |
| `ProdejHotoveTest` | Data bajtově, `dat_trzby`, rozpad; validace (přetečení, Unicode Cf, doplněk, součet); `NeplatnaData` přes injekci `DataTrzby` → číslo nespotřebováno (oponent 24); `PredMinimalnimDatem`; háček jednou |
| `QrRezervaceTest` | N3; `RezervaceExistuje`; Zaplaceno (položky, doplněk, `DokoncenoPozde`), Zrušit; `trzba_shoda_cisla` (jiný čas nebo částka → ABORT) |
| `RezervacePoPaduTest`, `RezervaceKlonTest` | `NedokoncenaQr` jen z minulých běhů (i přes `otevri` z registru); klon ano/ne; restart → propadne |
| `StornoTest` | záporná, vazba, účel `STORNO`, aktuální `id_pokl`, rozpad podle způsobu, zbytek, storno storna, přes rok, [P3] |
| `PropadlaCislaTest` | dotaz, invariant mezer |
| `VolbaZZapisTest` **[MERGE 5b]** | `r !==`, generace, rok tokenu → `Neaktualni`; `volnaZ` v transakci; neúplná; klon → nová instalace, audit před změnou; `CIZI_ZNACKA` s novou instalací; značka po commitu; **`zavri()` mezi commitem a zápisem značky → `Zmeneno`, značka nové instalace v trezoru** (oponent 7); `IdPoklMusiBytNove`; `RESTART_RADY` bez `CEKA_BLOKUJE`; `ZVycerpano`; `navrhZ` seedovaně |
| `ZJenPresVolbuTest` | každá cesta s auditem; **UPDATE Z nebo instalace bez auditu → ABORT** (bezpecak S4); `upravPokladnu` Z nemění |
| `PrvniKonfiguraceTest` | `CEKA_BLOKUJE` → zápis značky napřed; `NOVA_DB` (ř. 3, 4); **`NOVA_DB` s nakonfigurovanou pokladnou a selhanou značkou → potvrzení stávajícího Z** (oponent 8); `drivePouzivano` povinné; EIČ `CZ683555118`, `CZ8551015704`, `CZ00000019` a výjimka RČ → varování s potvrzením (kontrolor 3); změna EIČ s `CEKA` → `EicNelzeZmenit` |
| `ProdejSoubehTest` | 100 korutin → jedinečná souvislá čísla; prodej × `zavri` (počítadlo, čtení i zápis); CORRUPT → `DbNedostupna`; `zavri` během `nactiVolbuZ`; `hlasPoskozeni` během `zavri` |
| `AuditProdejeTest`, `VypisyProdejTest` | formát detailů (regex, `;z=` u změny Z); `toString` a log bez EIČ, instalace, značky, Dat, `e.message` |
| `SchemaPr5Test` | 9 triggerů (fail-closed bez `db_info`), 2 indexy (plán dotazů používá index), zlatý seznam, `1.db`, `rowid` `cislo_dokladu` monotónní |
| `DataTrzbyTest` + `KontrolaDatTest` (`eet`, P6 A) | `kontrolaDat` diferenciálně = `priprav`; vrací jen jména atributů; limit 512 B |
| `kontrola-sql.sh --samotest` | Z14c, Z15, Z15b, Z15c, Z16 včetně vzorků obejití |
| `MereniProdejeTest` (opt-in) | Android 12, iPhone; vzorek s tržbami `POTVRZENA` a pokusy `PRIJATO` (oponent 6) |

Na zařízení: `:core:connectedAndroidDeviceTest` (API 31, 35), iOS simulátor. Při P6 A `:eet:jvmTest --rerun` včetně `GoldenTest`, `SignatureJvmTest` a `verify_template.py` (kontrolor 9).

---

## 12. Commity, rozsah, agenti

**PR 5a `feat/core-prodej`** ([P7 A]):

| # | Commit |
|---|---|
| 1 | `feat(eet): kontrola Dat bez podpisu` (P6 A; `kontrolaDat` vyčleněná z `kontrolaVstupu`, `priprav` ji volá, KDoc) |
| 2 | `feat(core): schéma PR 5 – triggery, indexy, labely` (`1.db`, úprava hlášek testů 2) |
| 3 | `feat(core): počítadlo operací BranaDb` |
| 4 | `feat(core): číselná řada, stav řady v trezoru a kontrola hodin` |
| 5 | `feat(core): ProdejService – hotově, QR, storno` |
| 6 | `chore(ci): kontrola přidělení čísla, SQL a transakcí` |

**PR 5b `feat/core-volba-z`:**

| # | Commit |
|---|---|
| 1 | `feat(core): volba Z bez rozhodnutí a ruční vyloučení` |
| 2 | `feat(core): nové Z a konfigurace pokladny` |

**Odhad:** 5a ≈ 1 100–1 400 řádků kódu + 1 800–2 300 testů; 5b ≈ 550–750 + 1 000–1 300.

**Agenti:** plný postup; `bezpecak` povinný; `kontrolor-eet`; `oponent`; `tester` opus na [MERGE] a souběh.

---

## 13. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Hodiny napřed + prodej → prodej stojí | [P2] |
| R2 | Hodiny vrácené o rok po ztrátě DB → chybné `dat_trzby` | [P1 A]; `rokOdl`; Android po odinstalaci jen pravidlo 6 |
| R3 | Trezor pozadu | `16` 6.2 přijato; audit; `dokonci` |
| R4 | Data, která `priprav` odmítne | [P6 A]; `DataTrzbyTest` |
| R5 | Obálka > 12 000 B | PR 4 (Data 512 B) |
| R6 | Změna serializace `EetXml` | invariant `20` 8 |
| R7 | Rezervace zaplacená na originálu i klonu; Zrušit na klonu před vyřešením → evidence propadlých se liší od originálu | `24` 14; přijato (obsluha volí) |
| R8 | Stejné `id_pokl` na dvou zařízeních | [P4 A] |
| R9 | U8 insider: potvrzení času, storno | P2 A s tokenem a snímkem, PR 6 kontrola po `PRIJATO`, audit; `16` 11 (U8) |
| R10 | Latence prodeje | indexy, `MereniProdejeTest` |
| R11 | Tržby bez PR 6 neodejdou; produkční do fáze 5 neodejdou (B-2) | podmínka vydání (kap. 0.3); brána `22` 15 |
| R12 | `ZdrojZ.OBSLUHA` kopírované s DB | fail-closed, přijato |
| R13 | `cislo_z_rady`, `rada_po_jedne` a triggery auditu komplikují obnovu | fáze 4 přehrává po jednom s auditem (kap. 17) |
| R14 | Tržby s hodinami napřed mají `dat_trzby` v budoucnosti → upozornění 24/48 h pozdě (kontrolor 7) | PR 6: tržby s `dat_trzby > teď` počítat jako nejstarší (kap. 17) |
| R15 | Trvale vadná hodnota (`casFs`, rok v odložené DB) blokuje pravidly 4/5 bez potvrzení | PR 7 cesta opravy vadné položky s auditem; podpora (kontrolor 4) |

---

## 14. Otázky pro autora

**P1 – Čím chránit prodej před hodinami vrácenými o rok po ztrátě databáze?**

Kontext:

- Po poškození DB nebo přeinstalaci s hodinami o rok pozadu nová DB nemá s čím porovnat.
- Čísla účtenek nekolidují, ale tržby mají v EET chybné datum, které už nejde změnit.
- FS hlásí varování 5 až při posunu o více než 2 roky do minulosti (`03` 1.3), o rok zpět tedy neoznačí nic.

Varianty:

- **A (doporučeno):** dvě opatření najednou:
  - v trezoru telefonu držet nejvyšší čas potvrzený serverem FS (zapíše se jen při shodě s hodinami do 10 min, PR 6/7);
  - u nové produkční DB bez takového času si první prodej nechá obsluhou potvrdit dnešní datum (PR 5).

  Kryje poškození DB, přeinstalaci na iPhonu i odinstalaci na Androidu. Rozšíří rozhraní trezoru. Při trvalé odchylce hodin nad 10 min se čas FS nezapíše a zůstane jen potvrzení data.
- B: čas FS v souboru vedle DB + potvrzení data. Bez změny trezoru, nepřežije přeinstalaci.
- C: jen potvrzení data u nové DB (+ `dat_prij` ve vlastní DB). Nejjednodušší, spoléhá na pozornost obsluhy.
- D: čas ze sítě (NTP, Android network time). Nefunguje offline, na iPhonu chybí, podvrhnutelné.

**P2 – Jak odblokovat prodej, když hodiny byly napřed a mezitím se prodávalo?**

Kontext:

- Kontrola odmítne prodej s časem dřívějším než poslední tržba (o víc než 5 min) nebo v roce před rokem, ve kterém se už prodávalo.
- Po jediné tržbě s hodinami omylem napřed by prodej stál, dokud reálný čas nedožene ten okamžik.

Varianty:

- **A (doporučeno):** obsluha za PINem potvrdí, že čas telefonu je správný.
  - Aplikace ukáže čas posledního záznamu a obsluha opíše dnešní datum.
  - Potvrzení se v databázi znovu ověří, platí 10 min a zapíše se do auditu.
  - Vyloučí se jen záznamy vzniklé před potvrzením. Pozdější vrácení hodin se chytí znovu.
  - První odpověď FS po potvrzení porovná čas a nesoulad trvale ohlásí.
  - **Riziko:** majitel nebo obsluha může potvrdit hodiny, které jsou skutečně pozadu, a zapsat chybná data tržeb. Odhalí to až první odpověď FS a audit.
- B: odblokovat jen automaticky podle ověřeného času FS (odpověď na odeslání čekající tržby nebo na ověřovací zprávu, PR 6). Bezpečnější, ale bez sítě prodej stojí.
- C: žádná úniková cesta, jen podpora.

**P3 – Smí jít stornovat tržbu, kterou FS odmítl?**

Kontext:

- Storno se eviduje jako samostatná záporná tržba bez vazby na původní.
- Evidovat se musí vrácení **evidované** tržby (`03` 2.3).
- Odmítnutá tržba zůstává k evidenci a obvykle se opraví a pošle znovu (R17).

Varianty:

- **A (doporučeno):** povolit, v UI varovat a vést k nápravě původní tržby.
  - Storno zaeviduje skutečné vrácení peněz.
  - **Riziko:** když se původní tržba nikdy nepřijme, storno sníží přiznanou tržbu pod skutečnost.
- B: zakázat, dokud původní tržba není přijata nebo nečeká. Při pozdějším přijetí originálu zůstane vrácení neevidované.
- C: storno povolit, ale odeslat až po přijetí původní tržby (PR 6 drží storno ve frontě). Přesné, ale složitější fronta a riziko lhůty 48 h u storna.

**P4 – Jaké výchozí označení pokladny (`id_pokl`) nabízet?** Dvě zařízení se stejným `id_pokl` v provozovně jsou typická chyba.

- **A (doporučeno):** `MOBIL-` + 4 náhodné znaky bez záměnných (0/O, 1/I), lze přepsat.
- B: `MOBIL1`.
- C: `MOBIL{Z}`.

**P5 – Co dělat, když dojdou čísla zařízení (9 Z za rok)?**

- **A (doporučeno):** v1 bez únikové cesty: srozumitelná hláška, prodej stojí, podpora. Prakticky nenastane.
- B: ruční zadání Z přes vyloučení s potvrzením a auditem. Hrozí duplicitní čísla.
- C: rozšířit formát čísla. Mění R8 a `CLAUDE.md`.

**P6 – Kde ověřit Data tržby při vzniku?** Data se uloží jednou. Když je odesílání odmítne, tržba skončí v systémové blokaci.

- **A (doporučeno):** veřejná `EetPriprava.kontrolaDat` v `eet`.
  - Vznikne vyčleněním datové části dnešní kontroly: povolené atributy, XSD, zpětná kanonická shoda.
  - `priprav` ji volá; vrací jen jména atributů; upraví se KDoc.
  - Testy `GoldenTest`, `SignatureJvmTest`, `verify_template.py`.
- B: kontrola v `core` přes `EetValidation`. Bez změny `eet`, ale dvě kopie pravidel.

**P7 – Rozdělit PR 5?** Rozsah je odhadem ~1 650–2 150 řádků kódu a 2 800–3 600 řádků testů.

- **A (doporučeno):** 5a prodej, 5b volba Z a konfigurace.
- B: jeden PR.

---

## 15. Sledování požadavků

### 15.1 `24` kap. 14 – řádky „PR 5“

| # | Požadavek | Kap. | Test | Stav |
|---|---|---|---|---|
| 1 | jediné místo přidělení + `overZarizeniProProdej()` v `zapis {}`; totéž `zaplacenoQr`; statická kontrola; fronta běží | 3.2, 3.3, 5.3, 2.6 | `OverZarizeniProdejTest`, samotest Z15 | **[MERGE]** |
| 2 | rezervace z klonu: ano → propadne, ne → smí dokončit | 5.4, 6.3 | `RezervaceKlonTest` | řešeno |
| 3 | `prideleni` odmítne `n ≤ posledni` v trezoru | 3.3 (+ T2a) | `PrideleniTrezorTest` | **[MERGE]** |
| 4 | potvrzený rok R; osamělý rok → `ODCHYLKA_CASU` | 4.2, 4.3 | `KontrolaHodinTest` | řešeno |
| 5 | doplňkový zdroj | 4.4, P1 | `KontrolaHodinTest` | **čeká P1** |
| 6 | nové Z: jedna transakce, nová instalace, situace, `volnaZ`, `r`, značka potom | 6.3 | `VolbaZZapisTest` | řešeno (5b) |
| 7 | Z v PRODUKCI jen přes volbu (onboarding, nastavení, obnova) | 6.3, 2.5 (`pokladna_z_audit`), 2.6 | `ZJenPresVolbuTest` | řešeno (5b); **cesta „obnova“ = fáze 4** (oponent 25) |
| 8 | K5 → blokace, fronta běží; kódy PR 7 | 3.4 | `PrideleniTrezorTest` | řešeno, rozšířeno na běh (S3) |
| 9 | „Prodává se na původním dál?“, `id_pokl`, O2 | 6.4, P4 | `VolbaZZapisTest` | core řešeno; text UI fáze 4 |
| 10 | dialog klonu: opravy na jednom zařízení, neodeslané tržby | 0.3 | – | **UI fáze 4**; core dodá `duvod`, počty `StavFronty` (PR 6) |
| 11 | `NOVA_DB` = krok onboardingu; ř. 7/8 nejdřív značka | 6.1, 6.5 | `PrvniKonfiguraceTest` | řešeno (5b) |
| 12 | neúplná volba + povinná otázka onboardingu | 6.2; **`OdpovediOnboardingu.drivePouzivano` v API** | `PrvniKonfiguraceTest` | řešeno (5b) |
| 13 | vyčerpání Z | 6.6, P5 | `VolbaZZapisTest` | úniková cesta čeká P5 |
| 14 | `ulozStavRady` po commitu, jen PRODUKCE, rok ≤ `rok(ted)` | 3.4 | `StavRadyZapisTest` | řešeno |
| 15 | `BranaDb` počítá i `nactiVolbuZ` | 10 | `ProdejSoubehTest` | řešeno (zámek + počítadlo) |
| 16 | volba Z i bez rozhodnutí | 6.1 | `PrvniKonfiguraceTest` | [D] bez rozhodnutí |
| 17 | (3) i po potlačení `CIZI_ZNACKA` a `potvrdPuvodniTelefon` | 3.3 | `PrideleniTrezorTest` | **[MERGE]** |
| 18 | `r` a `volnaZ` znovu v transakci | 6.3 | `VolbaZZapisTest` | **[MERGE] 5b** |
| 19 | Z náhodně; `id_pokl` ne ze Z | 2.1, 6.4 | `VolbaZZapisTest` | řešeno |

### 15.2 `22` kap. 15 – řádky „PR 5“

| Požadavek | Řešení |
|---|---|
| prodej odmítnut v `zapis {}`, fronta běží | 15.1 ř. 1 |
| nové Z [Q5], `id_pokl` [Q6], audit se `situace` | 6.3, 6.4 |
| `RESTART_RADY` jen aktuální rok | hotovo v 2c; přidělení podle roku čísla |
| `NedokoncenaQr`: `pridelen`, přepočet | 5.3, 5.4 |
| dialog klonu: neodeslané tržby | UI fáze 4 |
| `BranaDb` počítá operace včetně čtení, `zavri` počká | **v PR 5** (kap. 10) |
| počítadlo kryje `hlasPoskozeni` | **v PR 5** (kap. 10) |
| `PoskozeniNepotvrzeno(true)` → nabídka odložení (PR 5/7) | PR 7: potřebuje API odložení pod zámkem a UI, s prodejem nesouvisí (`22` 15 připouští PR 7) |

---

## 16. Vypořádání review

### 16.1 1. kolo (v1 → v2)

Verdikty:

- `kontrolor-eet`: soulad s výhradami, 1× BLOKUJE;
- `bezpecak`: přijatelný po V1, V2;
- `oponent`: opravit 1–3.

Tvrzení v P1 o hranici varování 5 jsem ověřil v `03` 1.3: „více než 2 roky do minulosti → varování 5 (K12)“. Platí.

| Nález | Řešení | Kap. |
|---|---|---|
| ke 1 [BLOKUJE], op 2, bz S2 (ř. 4) – `ROK_ZA_CASEM_FS` | vypuštěno, hodiny napřed přes varování FS 4 (PR 6/8) [ODCHYLKA] | 4.2, 17 |
| op 1 – zrušení, výjimka po commitu | `NonCancellable`, `poCommitu` v `runCatching`, vždy `Ok`; požadavek fáze 4 na scope UI | 3.2 |
| op 3 – T2a bez (b) | `overRezervaciProtiTrezoru` | 3.3, 5.3 |
| bz V1, op 4 – vylučování podle času | snímek `idT`/`idC`, dotazy `…Po`/`…Do`, přepočet v transakci | 4.5, 2.4 |
| bz V2 – (b) tiše vypnutelné | `TREZOR_BEZ_PODPORY` fail-closed; PR 7 zákaz produkční DB bez trezoru | 3.4, 17 |
| bz S1 – potvrzení naslepo | token, okno 10 min, PR 6 kontrola po `PRIJATO`, U8; P2 s variantou B | 4.5, 14 |
| op 5, bz S2 (ř. 5) – `dat_prij` bez filtru | `datPrijOvereny` (±600 s) | 4.1, 2.4 |
| op 6 – výkon dotazů | indexy `cislo_pridelen`, `pokus_prijato`; dotazy bez `OR`; měření s `POTVRZENA` | 2.4, 2.5, 11 |
| op 7 – `zavri` po commitu `zvolZ` | značka přímo přes trezor, vždy `Zmeneno` | 6.3 |
| op 8 – `NOVA_DB` s nakonfigurovanou pokladnou | potvrzení stávajícího Z bez `DB_POKLADNA` [ODCHYLKA `24` 5.2] | 6.1 |
| op 9 – odklad počítadla | zapracováno do PR 5 | 10, 15.2 |
| op 10 – `drivePouzivano` | povinné v API | 2.1, 6.2 |
| op 11 – změna EIČ | technické omezení: jen bez neodeslaných tržeb se starým EIČ [D] | 6.5 |
| ke 2 – zaokrouhlení, spropitné | `Doplnek`, syntetická položka, Data = přijatá částka | 5.1 |
| ke 3 – mod 11 | varování s potvrzením | 6.5 |
| bz S3 – trvale nečitelné stavy | K5 i v běhu; kontrakt PR 7 nepřepisovat nečitelné | 3.4, 2.2 |
| bz S4 – audit nevynucen | audit před změnou + 2 triggery | 6.3, 2.5 |
| bz S5 – obejití CI | Z15c, Z16 regex, Z14c rozšířeno, rozsah všech `.kt`, zákaz `PokladnaDb` mimo core | 2.6 |
| op 12 | výjimka `SpravaSchematu.kt` | 2.6 |
| op 13, bz N1 | `rada_po_jedne` | 2.5 |
| op 14 | `AtomicReference` snímek | 2.3 |
| op 15 | `auditVolbyOd` čte i `posledni=` | 2.4 |
| op 16 | nové labely s parametry | 2.4 |
| op 17 | P3 přeformulováno, + C | 14 |
| op 18 | riziko v P2 A, UI opíše datum | 4.5, 14 |
| op 19 | P1 A = čas FS + potvrzení data | 4.4, 14 |
| op 20 | `rokOdl` v auditu | 4.3 |
| op 21 | `RESTART_RADY` bez `CEKA_BLOKUJE` | 6.3 |
| op 22 | `Mutex`, audit ve vlastní transakci | 3.4 |
| op 23 | `Interni` obal | 2.3, 3.2 |
| op 24 | injekce `DataTrzby` | 11 |
| op 25 | poznámka „obnova = fáze 4“ | 15.1 |
| bz N2 | `trzba_shoda_cisla` | 2.5 |
| bz N3 | přetečení, Unicode Cf | 5.1 |
| bz N4 | volba `null` v PRODUKCI, rok tokenu, `Nedostupny` = neúplná, audit z enumů | 6.2, 6.5, 8 |
| bz N5 | jména atributů; PR 4 shoda EIČ | 14 P6, 17 |
| bz N6 | čtení přes dispečer a bránu; `JEN_OVERENI`; R7; vyklízení trezoru podle roku (PR 7) [ODCHYLKA `24` 2.2] | 10, 4.5, 13, 2.2 |
| ke 4 | R15, PR 7 | 13 |
| ke 5 | `DokoncenoPozde` | 5.3 |
| ke 6 | `PredMinimalnimDatem` (varování) | 4.2 |
| ke 7 | R14, požadavek PR 6 | 13, 17 |
| ke 8 | limit 512 B | 5.6 |
| ke 9 | P6 A upřesněno | 14 |
| ke 10 | podmínka vydání | 0.3, 17 |
| bz U8 | R9, `16` 11 | 13, 17 |

**Odmítnuto nebo upraveno:**

1. **ke 1 (b), op 2 „jen varování“, bz S2 „ř. 4 jako `ODCHYLKA_CASU`“:** pravidlo je vypuštěné úplně. Varování by po každé sezónní pauze dávalo falešný poplach; hodiny napřed hlásí přesněji FS (varování 4).
2. **op 6 index `trzba(dat_prij)`:** nepotřebný, pravidlo 4 čte ověřený čas z pokusů (index `pokus_prijato`).
3. **op 5 / bz S2 varianta „jen `casFs`“:** nepřijato samostatně. Ověřený `dat_prij` z DB chrání i bez PR 7 a obě hodnoty jsou filtrované.
4. **bz S1 „v PRODUKCI zakázat potvrzení, dokud chybí `casFs`“:** nepřijato. Bez PR 7 a na Androidu po odinstalaci by vznikla trvalá blokace. Přijata slabší kontrola po prvním `PRIJATO` (PR 6) a P2 B jako bezpečnější varianta pro autora.
5. **ke 5 parametr `datTrzby ∈ [pridelen, ted]`:** nepřijato. Zpětné datování je vstup pro U8; přijato varování `DokoncenoPozde`.
6. **ke 6 „odmítnout před minimálním datem“:** jen varování. FS tržbu přijme s varováním 5 a odmítnutí by blokovalo playground testy před 1. 7. 2026.

### 16.2 2. kolo

*(zatím prázdné)*

---

## 17. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Soubor | Změna |
|---|---|
| `16` 0 | 0.0e „v3.8 (PR 5, `25`)“ |
| `16` 2 | PR 5 → 5a/5b (P7 A) |
| `16` 3.3 | `ProdejService` s `ProdejVysledek`, `KonfiguracePokladny`, `nactiVolbuZ(rucne)`, `zvolZ`, `potvrdCasTelefonu(token)` |
| `16` 3.4 | P1 A `casFs`; smlouva PR 7: nepřepisovat nečitelné úložiště, vyklízení podle roku [ODCHYLKA `24` 2.2], vadná položka bez trvalé blokace |
| `16` 4.3, 4.5 | 9 triggerů, 2 indexy, labely; `ulozitPokladnu` jen testy |
| `16` 5.4 | T1–T3 pořadí; T2a kontrola trezoru; T2b bez kontroly hodin; `NonCancellable` |
| `16` 6.2 | pseudokód → `25` 3–4; **vypustit pravidlo `rok > rok(dat_prij) + 1`**; ověřený `dat_prij`; `MIN_CAS_KODU_S`; potvrzený rok; P1, P2; `TREZOR_BEZ_PODPORY` |
| `16` 6.3, 6.5 | `ZRUSENO`/`NEDOKONCENO`; `NedokoncenaQr` jen z minulých běhů; volba bez rozhodnutí; `NOVA_DB` s prázdnou evidencí bez `DB_POKLADNA` [ODCHYLKA `24` 5.2]; O2 |
| `16` 6.6.2 | obnova přehrává řadu po jednom (`rada_po_jedne`, `cislo_z_rady`, `trzba_shoda_cisla`) a zapisuje audit `OBNOVA_ZALOHY` před změnou instalace |
| `16` 9, 13 | testy → `25` 11; O2, O15 uzavřít podle P4, P5 |
| `16` 11 | **útočník U8 insider** (hodiny, UI, PIN); hrozby R1–R15 z `25` 13 |
| `24` 14, `22` 15 | odkazy na `25` 15 |
| `06` 5.1, 5.2, 5.4, 5.8, 6 | doplněk (zaokrouhlení, spropitné); Zrušit `ZRUSENO`/`NEDOKONCENO`; storno podle P3; výchozí `id_pokl` (P4); povinná otázka na dřívější používání |
| `06` 11 | čas: vypustit „rok o víc než 1 za posledním `dat_prij`“; doplnit ověřený čas FS, potvrzený rok, potvrzení času/data (P1, P2) |
| `17` 1, 7 | přidělení jen zvýšením řady; kontrola hodin; storno podle P3 |
| `20` 8 | `LIMIT_ZPRAVY_B` pro core nepotřebný; P6 A `kontrolaDat`, KDoc `EetPriprava` |
| `12` fáze 3 | ř. 54 E8 odškrtnout; ř. 55–56 → `25`, 5a/5b; **podmínka „žádný release s PR 5 bez PR 6“**; PR 6: zápis `casFs` (±600 s), kontrola po potvrzení, lhůty 24/48 h pro `dat_trzby > teď`, Flow přes `brana.operace`; PR 7: smlouva trezoru (kap. 2.2), zákaz produkční DB bez trezoru |
| `12` fáze 4 | UI: dialog klonu, potvrzení času za PINem, prodej ve scope nezávislém na obrazovce, export propadlých čísel |
| PR 4 | limit DER pro obálku s Daty 512 B; `upravPokladnu` porovná EIČ s certifikátem (varování) |
| `21` | checklist: `MIN_CAS_KODU_S`; žádný release s PR 5 bez PR 6 |
| `11` | Z14c, Z15, Z15b, Z15c, Z16; `MereniProdejeTest` |
| `00` | řádek `25` |
| `CLAUDE.md` | beze změny |

---

## Odkazy

- `CLAUDE.md`; `13` body 3, 6, 7, 12, 23
- `16` v3.7 kap. 3.3, 3.4, 4.3, 4.5, 5.4, 6, 7, 8, 9, 11, 13; `24` v3 kap. 2, 5, 6.2, 7, 8, 14; `22` v2.1 kap. 10, 15; `20` v2.3 kap. 3, 4, 7.4, 8
- `17` kap. 1, 4, 6, 7, 8; `03` kap. 1.3, 2.3, 2.4; `02` kap. 1.1; `06` kap. 5, 6, 11, 12.1
- Kód `main` `6bbb153`: `core/…/{PokladnaCore,Zarizeni,Otevreni}.kt`, `db/{BranaDb,SpravaSchematu}.kt`, `zarizeni/{KrokZarizeni,DetekceZarizeni}.kt`, `platform/{Platforma,BezpecnyTrezor}.kt`, `model/Vycty.kt`, `.sq`; `eet/…/{model/Trzba,xml/EetXml,odesilani/{EetOdesilac,EetPriprava,KtorEetOdesilac},format/*}.kt`; `tools/ci/kontrola-sql.pl`
