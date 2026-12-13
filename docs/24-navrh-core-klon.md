# 24 – Návrh: detekce klonu a restartu řady (PR 2c `feat/core-klon`)

**Verze 1, 13. 12. 2026 – NÁVRH** (architekt; čeká na review `oponent`, `bezpecak`, `kontrolor-eet` a schválení autorem).

Vazby:

- `22` v2.1 (schváleno 13. 12. 2026). Výchozí bod je kap. 8 a rozhodnutí `22` Q4–Q7 A (kap. 14).
- `16` v3.6: kap. 3.4, 3.5 krok 7, 6.5, 6.6.1, 9, 11, 13 O13.

**Závislost:** PR 2b zatím není v `main`. Návrh vychází z kódu větve `feat/core-otevreni-oprava2`, commit `2183636`. Implementace 2c začne až po merge 2b (`feat/core-klon` se přebuduje na `main`). Kde se kód 2b liší od `22`, platí kód (kap. 1.2).

Rozsah: krok 7 otevření DB (`16` kap. 3.5), tedy detekce, `rozhodnutiZarizeni`, případné potvrzení a audit, proti **fake** `ZarizeniTrezor`. Jen návrh: signatury, pseudokód, tabulky a testy, žádný produkční kód. `docs/16` se tímto PR nemění, navržené změny jsou v kap. 16.

**Značení:** **[R]** rozhodnuto v `16`/`22`/`13`, jen se implementuje · **[D]** drobnost, zvolena doporučená varianta · **[Q n]** rozhodne autor (kap. 13) · **[rev X]** zdroj z review (kap. 15).

---

## 0. Shrnutí a rozsah

### 0.1 Shrnutí

- **Krok 7 = čistá rozhodovací funkce + sběr vstupů.** `DetekceZarizeni.vyhodnot(vstupy)` je bez I/O a tabulkový test pokrývá každý řádek kap. 4. `KrokZarizeni` sbírá vstupy z DB, trezoru a disku a provádí jen povolené zápisy: značku do trezoru a `udalost` (kap. 7).
- **Pořadí podle `22` kap. 8.1 (op S1):** nejdřív `NOVA_DB` z odložených souborů (nezávisle na trezoru), pak trezor.
- **Výsledek:** veřejné `rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>`. Rozhodnutí nese důvod, vyloučená Z (se zdrojem a rokem), volná Z, neúplnost (nečitelný zdroj) a rozdíly řady.
- **Rozsah 2c a PR 5:** výběr Z a jeho zápis (`pokladna.cislo_zarizeni`, `id_pokl`) dělá PR 5 (`22` Q4 A). 2c dodá vstupy a internou bránu prodeje.
- **Detekce nikdy nemění data evidence, `pokladna`, `db_info` ani stav řady v trezoru** (`ulozStavRady` 0×). Hlídá to invariant v testech.
- **Odložené DB a snímky** se čtou jen pro čtení přes `CteciDb` (rozšíření v `commonMain`, kap. 5.3). Čte se jen tehdy, když rozhodnutí vzniká. Nečitelný zdroj je fail-closed: rozhodnutí je „neúplné“ ([Q2]).
- **Restart řady** (jen `podporujeStavRady`, tj. iOS) se porovnává podle `(rok, Z)` pro aktuální Z. Blokuje jen aktuální a budoucí rok ([Q3]). Potřebuje E8 (`PragueTime.rok`).
- **Rozpor `22` Q6 A × `22` kap. 8.3** (volba „původní telefon“) se řeší zúžením významu ([Q1]).
- **Playground a `JEN_OVERENI`:** bez rozhodnutí a bez zápisu do DB, jen se doplní chybějící nebo cizí značka (kap. 9).

### 0.2 Mimo rozsah

- Nabídka a zápis Z, `id_pokl` a dialogy (PR 5).
- Onboardingová otázka „používali jste aplikaci dříve?“ (Android, PR 5).
- Skutečný trezor (PR 7).
- Zdroje Z z historie obnov a ze zálohy (fáze 4).
- Kontrola hodin D-d (PR 5).
- Doslání z odložené DB (fáze 4, O14).

Požadavky na tato PR jsou v kap. 14.

---

## 1. Výchozí stav (2b)

### 1.1 Co 2c použije

| Hotovo v 2b | Kde | Použití v 2c |
|---|---|---|
| krok 1a čte `znackaInstalace` (`−25308` → `NedostupnaDoOdemceni`) | `OtevreniDb.kroky` | hodnota se předá do kroku 7 (dnes se zahazuje) |
| `poOtevreni` s místem `// 7 klon a restart řady: PR 2c` | `OtevreniDb.kt` | krok 7 mezi auditem `POSKOZENI_NEPOTVRZENO` a krokem 8 |
| `sprava.zalozeno` (skutečné volání `zaloz()`) | `ZalozeniDb` | vstup `zalozeno` |
| `odkladani.odlozene()`, `SouborDb.odlozeneZVypisu` (typované, kotvený regex) | `Priznak.kt`, `ParametryDb.kt` | vstup `odlozene` a čtení Z |
| `CteciSpojeni` (platformní, `dotaz(sql)`) + `CteciDb` (společná třída) | `UpravySouboruDb.kt`, `CteciSpojeni*.kt` | rozšíření `CteciDb.zarizeni()`, **bez platformního kódu** |
| `ZapisDb.zapisovaTransakce` / `zapis` (dispečer s paralelismem 1) | `BranaDb.kt` | audit, potvrzení, změny `_rozhodnuti` |
| `Trezor.Nalezeno.toString() = "Nalezeno(***)"` | `Platforma.kt` | kontrakt výpisů |
| `TypUdalosti`: `KLON_INSTALACE`, `RESTART_RADY`, `ROZHODNUTI_ZARIZENI`, `TREZOR_NEDOSTUPNY`, `TREZOR_ZNACKA_OBNOVENA` | `Vycty.kt`, `Udalost.sq` | **beze změny schématu**, žádný nový typ [D] |
| `FakeTrezor` (značka, počet čtení, zápisy, `zapisUspeje`), `Otevirac`, `sCore` | `commonTest` | rozšíření (kap. 10) |

### 1.2 Nálezy: kód 2b × `22`/`16`

1. **[`22` 2.1 × kód] `CteciDb`:** v `22` je to rozhraní s platformní implementací, v kódu platformní `CteciSpojeni.dotaz(sql)` + společná třída `CteciDb`. 2c proto rozšiřuje jen `commonMain` (výhoda: jedna implementace, testy na třech platformách).
2. **[`22` kap. 9 × kód] Chybějící labely:** labely uvedené jako „2c“ (`posledniVRade`, `aktivni`, `pokladna`, `evidencePrazdna`, `posledniTypuSDetailem`) v `.sq` nejsou. Nejsou ani v `16` kap. 4.5, kde je `DbInfo.novaInstalace`. 2c je přidá (kap. 2.4). Labely schéma nemění, `1.db` se nepřegeneruje.
3. **[`22` 2.1 × kód] Upozornění:** `UpozorneniPriOtevreni.TrezorNedostupny` a `ZnackaNezapsana` v kódu nejsou. 2c je přidá a rozšíří `trvale` (kap. 2.1).
4. **[`16` kap. 10 E8] `PragueTime.rok` neexistuje** (`eet/format/PragueTime.kt` má jen `offsetSeconds` a `format`). Restart řady a vyloučená Z podle roku ho potřebují ([Q3]).
5. **[`16` 3.4] Nekonzistence uvnitř `16`:** blok kódu stále uvádí `posledniStavRady`, komentář pod ním `stavyRady` (`22` Q5 A). Opravit podle kap. 2.2.
6. **[`16` 6.6.1] „Po vyřešení se přepíše značka i stav řady v trezoru“** odporuje smlouvě `ulozStavRady` (přidá nebo zvýší, nikdy nesníží). Opravit (kap. 16).
7. **[`16` 6.6.1 × `22` Q5 A] Starší roky:** podle `16` starší roky Z nevylučují, podle `22` Q5 A se vylučují Z „ze všech stavů řady v trezoru“, tedy i z předchozího roku → [Q4].
8. **[`22` Q6 A × `22` 8.3] Volba „původní telefon“:** podle `22` Q6 A dostane klon nové Z v obou odpovědích, `22` 8.3 a `22` Q4 A přitom ponechávají `potvrdPuvodniTelefon` → [Q1].
9. **[`22` 8.3] `situace` se stejným vstupem pro všechny důvody** (značka, rok, Z) by u `NOVA_DB` znovu vyvolala dialog po vyřešení: PR 5 nastaví Z a zapíše značku, změní se tím vstup a s ním i `situace`. Navíc nepopisuje, co následuje po potlačení: řádky 8–10 by mohly hned vyvolat `ZNACKA_CHYBI`. Řeší kap. 7.3 (`situace` podle důvodu, po potlačení jen opakovaný zápis značky).
10. **[`16` kap. 9] Řádek „Klon a restart (PR 2c)“** obsahuje i výběr Z, historii obnov a opakovanou obnovu téže zálohy, tedy věci PR 5 a fáze 4. Zúžit (kap. 16).
11. **[testy 2b] `FakeTrezor` má výchozí `Chybi`.** Po 2c zapíše otevření existující nenakonfigurované produkční DB `TREZOR_ZNACKA_OBNOVENA` (řádek 8), tedy změní obsah DB. Dotčené testy 2b se upraví (kap. 11, commit 2). PG testy se nemění: PG do DB nezapisuje (kap. 9).

---

## 2. API

### 2.1 Veřejné (`core`)

```kotlin
class PokladnaCore {
    // … 2b …
    /**
     * Krok 7 (16 kap. 3.5, 6.6.1; 24): null = bez rozhodnutí. V PRODUKCI blokuje prodej (PR 5),
     * frontu (doslání CEKA) nikdy. Mění se jen na zapis.dispatcher (kap. 8). V PLAYGROUNDU vždy null.
     */
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>

    /**
     * [Q1 A]: „Tentýž telefon, data nebyla přenesena“ – Z beze změny. Jen JINA_INSTALACE a ZNACKA_CHYBI
     * (r.puvodniTelefonPovolen), jen r === rozhodnutiZarizeni.value. Podmínky (22 kap. 8.3, v KDoc):
     * (a) s touto DB se na jiném zařízení neprodává; (b) DB obsahuje všechna čísla, která zařízení přidělilo.
     * Pořadí: udalost(ROZHODNUTI_ZARIZENI) → rozhodnutí null → ulozZnackuInstalace (kap. 7).
     */
    suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni
}

sealed interface PotvrzeniZarizeni {
    data class Potvrzeno(val znackaZapsana: Boolean) : PotvrzeniZarizeni   // false → i ZnackaNezapsana v upozornění
    data object Neaktualni : PotvrzeniZarizeni   // r !== value nebo se změnila situace → UI načte nové rozhodnutí
    data object Zavreno : PotvrzeniZarizeni      // DB zavřená / poškozená; nic se nezapsalo
}

enum class DuvodRozhodnuti { NOVA_DB, JINA_INSTALACE, ZNACKA_CHYBI, RESTART_RADY }
enum class ZdrojZ { DB_POKLADNA, DB_RADA, TREZOR, ODLOZENA_POKLADNA, ODLOZENA_RADA, SNIMEK }

/** tvrda = vylučuje vždy; měkká = jen pokud po ní zbude volné Z ([Q4 A]). Bez tajemství → data class. */
data class VyloucenaZ(val z: Int, val rok: Int?, val zdroj: ZdrojZ, val tvrda: Boolean)

/** Proč množina vyloučených Z nemusí být úplná ([Q2]). */
sealed interface Neuplnost {
    data class OdlozenaNecitelna(val nazev: String, val duvod: DuvodNecitelnosti) : Neuplnost  // název, ne cesta
    data class TrezorNedostupny(val kod: Int) : Neuplnost
    data object HodinyNeverohodne : Neuplnost
    data class Limit(val neprectenych: Int) : Neuplnost
}
enum class DuvodNecitelnosti { CHYBI_HLAVNI_SOUBOR, CHYBA_CTENI, CHYBI_TABULKY, JINE_PROSTREDI, NEVEROHODNA_DATA }

data class RozdilRady(val rok: Int, val z: Int, val vDb: Long?, val vTrezoru: Long)

/** Záměrně ne data class: identita (===) je součást kontraktu potvrzení. */
class RozhodnutiZarizeni internal constructor(
    val duvod: DuvodRozhodnuti,
    val rok: Int?,                       // aktuální rok podle hodin; null = nevěrohodné
    val aktualniZ: Int?,                 // pokladna.cislo_zarizeni; null = nenakonfigurováno
    val vyloucena: List<VyloucenaZ>,
    val neuplnost: List<Neuplnost>,
    val rozdily: List<RozdilRady>,       // jen RESTART_RADY
    internal val situace: String,        // 16 hex (kap. 7.3); nikdy do výpisu
) {
    val uplne: Boolean get() = neuplnost.isEmpty()
    /** 1..9 bez tvrdých a měkkých; je-li prázdné, 1..9 bez tvrdých ([Q4 A]). Výběr a zápis = PR 5. */
    val volnaZ: List<Int>
    val puvodniTelefonPovolen: Boolean get() = duvod == JINA_INSTALACE || duvod == ZNACKA_CHYBI   // [Q1 A]
    override fun toString() =
        "RozhodnutiZarizeni($duvod, rok=$rok, z=$aktualniZ, vyloucena=${vyloucena.map { it.z }.distinct().sorted()}, " +
        "neuplne=${neuplnost.size}, rozdily=${rozdily.size})"     // bez značky, instalace, situace a názvů
}

sealed interface UpozorneniPriOtevreni {
    // … 2b …
    /** TRVALÉ (odvozené z posledního běhu kroku 7): trezor nedostupný, detekce neúplná (22 ř. 2, 11). */
    data class TrezorNedostupny(val kod: Int) : UpozorneniPriOtevreni
    /** Jednorázové: značku instalace se nepodařilo zapsat (ř. 7–9, potvrzení). */
    data object ZnackaNezapsana : UpozorneniPriOtevreni
    // trvale: + this is TrezorNedostupny
}
```

[D] Rozhodnutí má jeden důvod, ne množinu. Při `JINA_INSTALACE` a `ZNACKA_CHYBI` se restart nekontroluje (`22` 8.2) a `NOVA_DB` se vyhodnocuje jako první. Souběh s nedostupným trezorem nese `TrezorNedostupny` (upozornění) a `Neuplnost`.

### 2.2 Platformní (`core.platform`, aditivně k `Platforma.kt` 2b)

```kotlin
/** (rok, Z, poslední přidělené pořadí). Bez tajemství. */
data class StavRady(val rok: Int, val z: Int, val posledni: Long) {
    init { require(rok in 2026..2099 && z in 0..9 && posledni in 0..9_999_999) }
}

interface ZarizeniTrezor {
    fun znackaInstalace(prostredi: EetEnvironment): Trezor<String>                 // 2b
    fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean      // 2b
    /** iOS true (Keychain přežije přeinstalaci), Android false. */
    val podporujeStavRady: Boolean
    /** Všechna (rok, Z, posledni) pro rok ≥ (nejvyšší uložený rok − 1); ≤ 18 položek. Android: Nalezeno(emptyList()). */
    fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>>
    /** Přidá nebo zvýší (rok, Z); nikdy nesníží; starší než (max rok − 1) odstraní. Android: false bez účinku. */
    fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean
    /** Nalezeno(true/false) | Nedostupny(kod); Chybi se nepoužívá. */
    fun existujeAlias(alias: String): Trezor<Boolean>
}
```

Smlouva pro PR 7 (doplňuje `22` 2.2):

- Žádná metoda nehází výjimku. [D] Obranně: výjimku z volání v kroku 7 `core` zachytí a bere ji jako `Nedostupny(KOD_VYJIMKA_TREZORU = Int.MIN_VALUE)`, u zápisu jako `false`. Krok 1a (2b) se nemění.
- [D] **Retence stavů se řídí uloženými daty, ne hodinami.** Trezor nezná čas a posunuté hodiny tak nemohou smazat platné záznamy.
- [D] Bez výchozích implementací: PR 7 nesmí žádnou metodu zapomenout.
- `ulozStavRady` volá jen PR 5 (po commitu přidělení čísla, `16` 6.2). **Krok 7 ji nikdy nevolá.**

### 2.3 Interní

```kotlin
internal class VstupyZarizeni(
    val znacka: Trezor<String>, val instalace: String, val zalozeno: Boolean,
    val odlozene: Boolean, val evidencePrazdna: Boolean, val nakonfigurovano: Boolean,
    val alias: Trezor<Boolean>?,          // null = nezjišťováno (ne Chybi, nebo zalozeno, nebo ř. 8)
    val maAktivniCertifikat: Boolean,
)
internal sealed interface ZaverZarizeni {
    data class Rozhodnuti(val duvod: DuvodRozhodnuti, val varianta: VariantaSituace) : ZaverZarizeni
    data class ZapsatZnacku(val audit: DuvodObnovy?, val kontrolaRady: Boolean) : ZaverZarizeni   // audit null = ř. 7
    data class Preskoceno(val operace: OperaceTrezoru, val kod: Int) : ZaverZarizeni
    data object Ok : ZaverZarizeni                                          // ř. 6 → kontrola řady
}
internal enum class DuvodObnovy { BEZ_KONFIGURACE, ALIAS, PO_ROZHODNUTI }
internal enum class OperaceTrezoru { ZNACKA, ALIAS, STAVY }
internal object DetekceZarizeni {
    fun vyhodnot(v: VstupyZarizeni): ZaverZarizeni                                         // kap. 4, čistá
    fun porovnejRadu(stavy: List<StavRady>, radyDb: Map<Pair<Int, Int>, Long>, z: Int, rok: Int): List<RozdilRady>  // kap. 6
    fun vyloucena(zdroje: List<NalezZ>, rok: Int?): List<VyloucenaZ>                       // kap. 5
}
internal class KrokZarizeni(p: OtevreniParametry, s: SouborDb, u: UlozisteDb, db: PokladnaDb, zapis: ZapisDb) {
    fun proved(znacka: Trezor<String>, zalozeno: Boolean): VysledekKroku7                  // kap. 3
}
internal class VysledekKroku7(val rozhodnuti: RozhodnutiZarizeni?, val trezorNedostupny: Int?, val jednorazova: List<UpozorneniPriOtevreni>, val uplny: Boolean)
internal object Situace { fun spocti(duvod: DuvodRozhodnuti, podklad: String): String }  // 16 hex SHA-256 (eet Sha256)
internal fun CteciDb.zarizeni(prostredi: EetEnvironment): CteniZ                             // kap. 5.3
internal fun PokladnaCore.overZarizeniProProdej()   // PR 5 volá uvnitř zapis {}; PRODUKCE && rozhodnutí ≠ null → ZarizeniNerozhodnutoException
```

### 2.4 Labely (`.sq`, bez změny DDL)

```sql
-- CiselnaRada.sq
radyOd:
SELECT rok, zarizeni, posledni FROM ciselna_rada WHERE rok >= :od ORDER BY rok, zarizeni;

evidencePrazdna:
SELECT NOT EXISTS (SELECT 1 FROM ciselna_rada) AND NOT EXISTS (SELECT 1 FROM trzba);

-- Konfigurace.sq
cisloZarizeni:
SELECT cislo_zarizeni FROM pokladna WHERE id = 1;

-- Certifikat.sq
aktivniAlias:
SELECT alias FROM certifikat WHERE aktivni = 1;

-- Udalost.sq – rate-limit TREZOR_NEDOSTUPNY (22 op N6)
posledniTypuSDetailem:
SELECT cas FROM udalost WHERE typ = :typ AND detail = :detail ORDER BY id DESC LIMIT 1;

-- Udalost.sq – potlačení situace (kap. 7.3); prefix = 'situace=<16 hex>;' (25 znaků)
rozhodnutiSituace:
SELECT count(*) FROM udalost
WHERE typ IN ('ROZHODNUTI_ZARIZENI', 'KLON_INSTALACE', 'RESTART_RADY') AND substr(detail, 1, 25) = :prefix;
```

Literály v `IN` u sloupce s adaptérem `TypUdalosti`: syntaxi ověří implementace. Záložní varianta je `typ IN (:a, :b, :c)`. [D] Index nad `udalost.typ` se nepřidává (změna DDL), plný průchod se počítá jednou za otevření, stejně jako `pocetTypuOd` v 2b.

---

## 3. Algoritmus kroku 7

### 3.1 Místo v otevření

```kotlin
// OtevreniDb.kroky(): val znacka = p.trezor.znackaInstalace(p.prostredi)  – 2b; NOVĚ se předá dál
// poOtevreni(d, sprava, brana, znacka):
//   4 quick_check … audit POSKOZENI_NEPOTVRZENO + smazání příznaku (2b)
//   7: val k7 = KrokZarizeni(p, s, u, db, zapis).proved(znacka, sprava.zalozeno)     // výjimka → mapuj (22 kap. 4)
//      jednorazova += k7.jednorazova
//   8 obnova po pádu (2b)
//   9 PokladnaCore(…, krok7 = k7)  → _rozhodnuti = k7.rozhodnuti; obnovOdvozenaUpozorneni() přidá TrezorNedostupny
```

Krok 7 běží pod zámkem záznamu registru, v režimu otevírání brány (CORRUPT → výjimka → odložení, `22` 6.4) a před vznikem instance. Proto smí volat `zapis.zapisovaTransakce` přímo, stejně jako 2b. Značka se čte jen jednou (krok 1a) [D].

### 3.2 Pseudokód

```kotlin
fun KrokZarizeni.proved(znacka, zalozeno): VysledekKroku7 {
    if (p.prostredi == PLAYGROUND) return playground(znacka)                        // kap. 9
    val inst = db.dbInfoQueries.nacist().executeAsOne().instalace
    val ted = p.hodiny.ted(); val rok = PragueTime.rok(ted).takeIf { it in 2026..2099 }   // [Q3 A] E8
    val odl = s.odlozeneZVypisu(u.upravy.vypis())
    val ev = db.ciselnaRadaQueries.evidencePrazdna().executeAsOne()
    val z = db.konfiguraceQueries.cisloZarizeni().executeAsOneOrNull()?.toInt()
    val aktivni = db.certifikatQueries.aktivniAlias().executeAsOneOrNull()
    val alias = if (znacka is Chybi && !zalozeno && !(z == null && ev) && aktivni != null)
                    bezpecne { p.trezor.existujeAlias(aktivni) } else null
    val v = VstupyZarizeni(znacka, inst, zalozeno, odl.isNotEmpty(), ev, z != null, alias, aktivni != null)

    return when (val zaver = DetekceZarizeni.vyhodnot(v)) {
        is Rozhodnuti   -> rozhodnuti(zaver, inst, z, rok, odl, znacka)              // kap. 3.3
        is ZapsatZnacku -> { val ok = zapisZnacku(inst, zaver.audit)                  // kap. 7.1
                             val r = if (zaver.kontrolaRady) kontrolaRady(inst, z, rok) else Bez
                             r.plus(if (ok) emptyList() else listOf(ZnackaNezapsana)) }
        is Preskoceno   -> { auditNedostupny(zaver.operace, zaver.kod, ted); neuplny(zaver.kod) }
        Ok              -> kontrolaRady(inst, z, rok)                                  // kap. 6
    }
    // NOVA_DB + Nedostupny(značka): vyhodnot vrátí Rozhodnuti(NOVA_DB); rozhodnuti() navíc auditNedostupny(ZNACKA)
}

fun rozhodnuti(zaver, inst, z, rok, odl, znacka): VysledekKroku7 {
    val situace = Situace.spocti(zaver.duvod, podklad(zaver.varianta, inst, odl, znacka, …))    // kap. 7.3
    if (db.udalostQueries.rozhodnutiSituace("situace=$situace;").executeAsOne() > 0) {
        val ok = if (znacka !is Nedostupny && znacka != Nalezeno(inst)) zapisZnacku(inst, PO_ROZHODNUTI) else true
        return VysledekKroku7(null, …, if (ok) emptyList() else listOf(ZnackaNezapsana))       // potlačeno: dál nic
    }
    val zdroje = vlastniDb(z, rok) + trezorStavy(rok) + odlozeneASnimky(odl, rok)            // kap. 5 – líně, jen tady
    return VysledekKroku7(RozhodnutiZarizeni(zaver.duvod, rok, z, DetekceZarizeni.vyloucena(zdroje.nalezy, rok),
                                             zdroje.neuplnost, rozdily = …, situace), …)
}
```

### 3.3 Pravidla

- **Potlačená situace ukončí vyhodnocení** (nález 9). Žádné další řádky, jen opakovaný pokus o zápis značky, pokud chybí nebo je cizí. Audit `TREZOR_ZNACKA_OBNOVENA(PO_ROZHODNUTI)` jen po úspěchu.
- **Vstupy pro vyloučená Z se čtou líně:** jen při nepotlačeném rozhodnutí. Běžný start tak odložené DB neotevírá (doba startu, `06` kap. 11).
- **Výjimky:** čtení vlastní DB a audit jdou přes `zapis`/`db` v režimu otevírání a mapují se podle `22` kap. 4 (I/O → `ChybaIo`, CORRUPT → odložení). Chyby čtení **odložených souborů a snímků** se nikdy nepropagují (kap. 5.3). Volání trezoru jsou obalená (`bezpecne`, kap. 2.2).

---

## 4. Rozhodovací tabulka (PRODUKCE)

Číslování řádků podle `22` 8.1. **Pořadí vyhodnocení:** P → 1 (krok 1a) → **3** → 2 → 4 → 5 → 6 → 7 → 8 → 9/10/11 (`22` op S1).

| # | Podmínka | Typicky Android | Typicky iOS | Závěr | Zápis |
|---|---|---|---|---|---|
| P | prostředí PLAYGROUND (`PLNY` i `JEN_OVERENI`) | debug | debug, vývojářský režim | bez rozhodnutí | kap. 9 |
| 1 | značka `Nedostupny(−25308)` | – | před 1. odemčením | krok 1a: `NedostupnaDoOdemceni` | – |
| 3 | `odlozene ≠ ∅` ∧ evidence prázdná (značka libovolná, i `Nedostupny`) | nová DB po odložení | totéž | **`NOVA_DB`** | –; při `Nedostupny` i audit ř. 2 |
| 2 | značka `Nedostupny(jiný)` | chyba KeyStore | chyba Keychain | přeskočit; trvalé `TrezorNedostupny` | `TREZOR_NEDOSTUPNY(op=ZNACKA)` 1×/24 h |
| 4 | `Nalezeno ≠ instalace` ∧ evidence prázdná | prakticky ne (alias zmizí s aplikací) | přeinstalace (Keychain přežije) | **`NOVA_DB`** | – |
| 5 | `Nalezeno ≠ instalace` ∧ evidence neprázdná | cizí soubor DB (root, ruční zásah) | DB přenesená na zařízení s vlastní instalací | **`JINA_INSTALACE`** | – |
| 6 | `Nalezeno = instalace` | běžný start | běžný start | OK → restart (kap. 6) | – |
| 7 | `Chybi` ∧ `zalozeno` | 1. instalace, přeinstalace | 1. instalace | OK | značka; `false` → `ZnackaNezapsana` |
| 8 | `Chybi` ∧ ¬nakonfigurováno ∧ evidence prázdná (`22` Q7 A) | pád mezi založením a zápisem značky | totéž | OK (restart bez Z nemá co porovnat) | značka → `TREZOR_ZNACKA_OBNOVENA(BEZ_KONFIGURACE)` |
| 9 | `Chybi` ∧ alias aktivního `Nalezeno(true)` | značka ztracena, klíč ne | totéž | OK → restart | značka → `TREZOR_ZNACKA_OBNOVENA(ALIAS)` |
| 10 | `Chybi` ∧ (alias `Nalezeno(false)` ∨ bez aktivního certifikátu) | ztráta KeyStore na **témže** telefonu (falešný klon) | přenos dat na nový telefon (Keychain `ThisDeviceOnly` se nepřenáší) | **`ZNACKA_CHYBI`** | – |
| 11 | `Chybi` ∧ alias `Nedostupny` | | | přeskočit; trvalé `TrezorNedostupny` | `TREZOR_NEDOSTUPNY(op=ALIAS)` 1×/24 h |

Poznámky:

- `zalozeno ⇒ evidence prázdná`, takže `zalozeno` s odloženými soubory skončí na řádku 3 (podmínka „bez odložených“ z `22` ř. 7 je nadbytečná). `zalozeno` s cizí značkou končí na řádku 4.
- **Android přeinstalace** (bez odložených, alias zmizí s aplikací) skončí na řádku 7 a nic nezjistí. Restart řady pokrývá onboardingová otázka v PR 5 (kap. 14).
- **iOS přeinstalace:** po `Chybi` → onboarding → `ZALOZIT` vznikne nová DB s novou `instalace` a cizí značkou v Keychainu → řádek 4. Rozhodnutí `NOVA_DB` je **krok onboardingu** (volba Z z `volnaZ`), ne samostatný dialog (kap. 14). Pokladna je nenakonfigurovaná, ale řádek 8 neplatí, protože značka není `Chybi`.
- Podmínka „evidence prázdná“ = prázdné `ciselna_rada` i `trzba` (`cislo_dokladu` bez řady nevznikne, FK).
- Prodej blokuje (PR 5) každé rozhodnutí ≠ `null`. Řádky 2 a 11 prodej neblokují (`16` 6.6.1: „R9 nikdy“, přijaté riziko `22` bz N-h).

---

## 5. Vyloučená Z a odložené DB

### 5.1 Zdroje

| Zdroj | Data | Kdy | Rok |
|---|---|---|---|
| `DB_POKLADNA` | `pokladna.cislo_zarizeni` aktuální DB | `JINA_INSTALACE`, `ZNACKA_CHYBI`, `RESTART_RADY` | – (tvrdá) |
| `DB_RADA` | `ciselna_rada` aktuální DB, `rok ≥ rok − 1` (`radyOd`) | vždy (u `NOVA_DB` prázdné) | podle řádku |
| `TREZOR` | `stavyRady` (jen `podporujeStavRady`) | vždy; `Nedostupny` → `Neuplnost.TrezorNedostupny` + audit `op=STAVY` | podle položky |
| `ODLOZENA_POKLADNA` / `ODLOZENA_RADA` | odložené DB přes `CteciDb.zarizeni()` | vždy | konfigurované Z tvrdě; řady podle roku |
| `SNIMEK` | snímky `pred-migraci-v*` (stejné čtení) | vždy, jen jako záloha | jako odložené |

**Pravidlo roku ([Q4 A]):** řady roku ≥ `rok` (aktuální a budoucí) jsou tvrdé, řady roku `rok − 1` měkké. Při `rok == null` (nevěrohodné hodiny) je tvrdé vše a přidá se `Neuplnost.HodinyNeverohodne`. Starší roky se ignorují (`RR` je jiné).

**Proč snímky:** jde o kopie historie aktuální nebo odložené DB, takže nic nového nevyloučí, ale pomohou, když je odložená DB nečitelná (snímek před migrací nese stejné Z). Nečitelný snímek **nezakládá** neúplnost (jeho historii pokrývá aktuální nebo odložená DB) [D].

**Z z historie obnov a ze zálohy** (`16` 6.6.1) přidá fáze 4 jako další `ZdrojZ` (aditivně).

### 5.2 Limit a pořadí čtení [D]

Čte se nejvýš **16 souborů**: nejdřív odložené od nejnovějšího, pak snímky od nejnovějšího. Nepřečtené odložené soubory nad limit → `Neuplnost.Limit(n)`. Odložený záznam bez hlavního souboru (jen `T-wal`, typicky po `OSIRELY_ZURNAL`) → `OdlozenaNecitelna(CHYBI_HLAVNI_SOUBOR)`.

Výpis snímků: nový `SouborDb.snimkyZVypisu(nazvy)` s kotveným regexem `^pokladna-produkce\.db\.pred-migraci-v(\d{1,19})(?:-(\d{1,4}))?$`. Výsledek je typovaný `NazevSouboru.Snimek`. Cesty ani vstup zvenku se nepoužijí.

### 5.3 Čtení (`CteciDb.zarizeni`, `commonMain`)

```kotlin
internal sealed interface CteniZ {
    class Precteno(val z: Int?, val rady: List<Pair<Int, Int>>, val neverohodne: Boolean) : CteniZ   // (rok, Z)
    data class Necitelne(val duvod: DuvodNecitelnosti) : CteniZ
}
internal fun CteciDb.zarizeni(prostredi: EetEnvironment): CteniZ   // jen SELECT, žádné PRAGMA, žádná transakce
//  1. SELECT name, type FROM sqlite_master WHERE name IN ('db_info','pokladna','ciselna_rada')
//       → všechny tři type = 'table', jinak CHYBI_TABULKY (view/trigger místo tabulky = nevěrohodné)
//  2. SELECT prostredi FROM db_info WHERE id = 1     → = prostredi.kodDb, jinak JINE_PROSTREDI
//  3. SELECT cislo_zarizeni FROM pokladna WHERE id = 1 → 0–1 řádek; Z ∉ 1..9 → neverohodne, hodnota se zahodí
//  4. SELECT DISTINCT rok, zarizeni FROM ciselna_rada LIMIT 1000 → řádky mimo 2026..2099 × 1..9 → neverohodne
```

- **Otevření** přes `u.otevriJenProCteni(NazevSouboru.Odlozeny/Snimek)`, tedy platformní `CteciSpojeni` z 2b: Android `OPEN_READONLY | NO_LOCALIZED_COLLATORS` s prázdným `DatabaseErrorHandler`, iOS `SQLITE_OPEN_READONLY`, JVM `READONLY`. Soubor se nikdy nezakládá ani nemění. U WAL smí SQLite založit `T-shm` (`22` 2.1, ověřeno); výpis ho přiřadí k témuž záznamu (regex 2b). Invariant testů ho vyjímá.
- **Bez správy schématu, bez `BranaDb`:** CORRUPT z odloženého souboru nesmí přepnout zdraví **aktuální** DB. Každá výjimka kromě `CancellationException` → `Necitelne(CHYBA_CTENI)`, zavřít, pokračovat dalším souborem.
- `neverohodne = true` → věrohodná Z se přidají a navíc `OdlozenaNecitelna(NEVEROHODNA_DATA)`.
- **Fail-closed ([Q2 A]):** neúplné rozhodnutí smí PR 5 vyřešit až po výslovném potvrzení obsluhou (kap. 14).

---

## 6. Restart řady (jen `podporujeStavRady`)

Běží po řádcích 6 a 9 (u řádku 8 bez Z nemá co porovnat), jen když `z != null`.

| Stav | Výsledek |
|---|---|
| `podporujeStavRady == false` (Android) | nic |
| `rok == null` (`PragueTime.rok` mimo 2026–2099) | přeskočit; prodej v PR 5 zastaví kontrola hodin D-d (`16` 6.2) |
| `stavyRady` → `Nedostupny(k)` | přeskočit, `TREZOR_NEDOSTUPNY(op=STAVY;kod=k)` 1×/24 h, trvalé `TrezorNedostupny` |
| položka `s.z == z`, `s.rok ≥ rok`, DB `posledni` chybí nebo `< s.posledni` | **`RESTART_RADY`**, `rozdily += RozdilRady(s.rok, z, vDb, s.posledni)` |
| `s.z == z`, `s.rok == rok − 1`, nesoulad | **nehlásí se** ([Q3 A]; po ročním mazání ve fázi 4 by šlo o falešný poplach) |
| DB `posledni ≥ s.posledni` | OK (trezor smí být pozadu, zápis po commitu může selhat) |
| položky s jiným Z | nesrovnávají se (nové Z po přeinstalaci nechá v trezoru staré Z; `16` 6.6.1), slouží jen k vyloučení (kap. 5) |
| položka s `z ∉ 1..9` | ignorovat (obrana; smlouva `StavRady` ji vyloučí) |

Rok `s.rok > rok` (hodiny vrácené proti dřívějšímu použití) se porovnává jako aktuální (fail-closed) [D]. Restart se hlásí jen u stavu „DB pozadu za trezorem“, nikdy obráceně.

---

## 7. Zápisy, audit a potlačení

### 7.1 Co a v jakém pořadí

| Zápis | Kdy | Pořadí | Selhání |
|---|---|---|---|
| `ulozZnackuInstalace(PRODUKCE, instalace)` | ř. 7, 8, 9; potlačená situace | **první** | `false` / výjimka → jednorázové `ZnackaNezapsana`, bez auditu; další otevření to zkusí znovu (ř. 7 přejde na ř. 8, ř. 9 zůstane) |
| `udalost(TREZOR_ZNACKA_OBNOVENA, "duvod=…")` | ř. 8, 9, potlačení | **až po úspěšném zápisu značky** (audit = fakt) | výjimka → mapování `22` kap. 4, otevření selže; značka už je správně zapsaná, audit chybí (přijato, jako `22` R14) |
| `udalost(TREZOR_NEDOSTUPNY, "op=<ZNACKA\|ALIAS\|STAVY>;kod=<n>")` | ř. 2, 3 s `Nedostupny`, ř. 11, stavy | jen když `posledniTypuSDetailem` je `null`, nebo `cas < ted − 86 400`; čas v budoucnosti = v okně (jako [Q1 A] v 2b) | jako výše |
| `udalost(ROZHODNUTI_ZARIZENI, "situace=<16hex>;duvod=<D>;volba=PUVODNI")` | `potvrdPuvodniTelefon` ([Q1 A]) | **před** zápisem značky (rozhodnutí je fakt, na něm stojí potlačení) | výjimka/`DbZavrenaException` → `Zavreno`, trezor se nezapisuje |

**Nikdy:** `pokladna`, `db_info`, `ciselna_rada`, `cislo_dokladu`, `trzba` a další tabulky evidence, `nastaveni`, `ulozStavRady`. Žádná nová hodnota `TypUdalosti` a žádná změna DDL [D].

Detail nikdy neobsahuje značku, instalaci, alias ani cestu. [D] Ani alias certifikátu (je to otisk, ne tajemství, ale zbytečný).

### 7.2 Potvrzení „tentýž telefon“ ([Q1 A])

```kotlin
suspend fun potvrdPuvodniTelefon(r): PotvrzeniZarizeni {
    require(r.puvodniTelefonPovolen)                                   // chyba programu, ne stav
    val znacka = bezpecne { trezor.znackaInstalace(PRODUKCE) }         // mimo transakci
    val v = try {
        withContext(zapis.dispatcher) {                                // změny _rozhodnuti jen zde (kap. 8)
            if (r !== _rozhodnuti.value) return@withContext Neaktualni
            zapis.zapisovaTransakce {
                if (situaceZDb(znacka) != r.situace) return@zapisovaTransakce Neaktualni   // znovu ověřit (22 op N10, bz N-i)
                udalostQueries.zapsat(ted, ROZHODNUTI_ZARIZENI, "situace=${r.situace};duvod=${r.duvod};volba=PUVODNI")
                Potvrzeno(false)
            }.also { if (it is Potvrzeno) _rozhodnuti.value = null }
        }
    } catch (e: DbZavrenaException) { return Zavreno }
    if (v !is Potvrzeno) return v
    val ok = bezpecneZapis { trezor.ulozZnackuInstalace(PRODUKCE, instalace) }
    if (!ok) pridejJednorazove(ZnackaNezapsana)
    return Potvrzeno(ok)
}
```

Zápis značky po zavření DB je v pořádku: trezor na DB nezávisí. Selže-li zápis značky, situace se při dalším otevření potlačí (kap. 7.3) a zápis se zopakuje.

### 7.3 `situace` a potlačení

`situace` = prvních 16 hex `Sha256("v1|" + podklad)` (UTF-8, `cz.ok3nko.eet.crypto.Sha256`). Podklad se liší podle důvodu (nález 9):

| Důvod | Podklad | Proč |
|---|---|---|
| `NOVA_DB` (ř. 3) | `NOVA_DB\|O\|<instalace>\|<názvy odložených, seřazené, „,“>` | bez značky a Z: PR 5 je při vyřešení mění. Nový odložený soubor = nová situace |
| `NOVA_DB` (ř. 4) | `NOVA_DB\|Z\|<instalace>\|<značka>` | po úspěšném zápisu značky už ř. 4 neplatí |
| `JINA_INSTALACE` | `JINA_INSTALACE\|<instalace>\|<značka>` | `16` 6.6.1: „stejná dvojice značka/instalace“ |
| `ZNACKA_CHYBI` | `ZNACKA_CHYBI\|<instalace>` | |
| `RESTART_RADY` | `RESTART_RADY\|<instalace>\|<z>\|<rok:vDb:vTrezoru;…>` | po „nové Z“ (PR 5) se staré Z nesrovnává |

- **Potlačeno**, pokud existuje `udalost` typu `ROZHODNUTI_ZARIZENI`, `KLON_INSTALACE` nebo `RESTART_RADY` s detailem začínajícím `situace=<s>;`. Zapisuje ji 2c (`PUVODNI`) a PR 5 („nové Z“, `22` op N11) **v téže transakci jako změnu Z**.
- **Rozhodnutí zmizí:** po potvrzení (2c), po volbě PR 5, při dalším otevření s potlačenou situací, nebo když podmínka pomine.
- **Prodej:** dokud trvá rozhodnutí, prodej neběží (PR 5). Evidence nové DB proto zůstane prázdná a `NOVA_DB` nezmizí „sama“.
- 16 hex = 64 bitů: kolize je zanedbatelná, z hodnoty se nedá nic zpětně zjistit. `situace` nejde do výpisů (kontrakt `22` 2.1).

---

## 8. Souběh

- **Otevření:** krok 7 běží pod zámkem záznamu před vznikem instance. Zápisy jdou přímo přes `zapisovaTransakce` (jako 2b).
- **Instance z registru** (`otevri` vrací existující) [D]: krok 7 se zopakuje jen tehdy, když minulý běh nebyl úplný (`TrezorNedostupny`, `uplny = false`). Trezor mezitím mohl začít odpovídat. Jinak se rozhodnutí nepřepočítává: data k němu mění jen tato instance. Opakování běží pod zámkem záznamu. DB část (čtení, kontrola potlačení, nastavení `_rozhodnuti`) běží celá na `zapis.dispatcher` (`withContext`), aby se nestřetla s `potvrdPuvodniTelefon` ani se zápisy PR 5. Čtení trezoru a odložených DB probíhá předem, mimo dispečer.
- **`_rozhodnuti` se mění jen na `zapis.dispatcher`** (paralelismus 1). `r === value` a zápis auditu se tak nedají proložit. PR 5 kontroluje `overZarizeniProProdej()` uvnitř `zapis {}` a TOCTOU s potvrzením tím nevzniká.
- **`zavri()` × potvrzení:** `brana.zavri()` → další `zapisovaTransakce` hodí `DbZavrenaException` → `Zavreno`, nic se nezapsalo. Rozběhnutá transakce doběhne (2b, `22` 5.3), potvrzení tedy skončí `Potvrzeno` a zápis značky proběhne i po zavření.
- **Zámek není reentrantní** (2b): `potvrdPuvodniTelefon` zámek registru nebere. Opakování kroku 7 při vrácení instance běží uvnitř už drženého zámku a znovu ho nezamyká.
- `rozhodnutiZarizeni` je `StateFlow`. Hodnota z dokončeného `otevri` je konzistentní s `OtevreniVysledek.Ok`.

---

## 9. Playground a `JEN_OVERENI`

[D] Pro obě (prostředí PLAYGROUND, Z = 0, R8):

- Rozhodnutí je vždy `null`, restart se nekontroluje, odložené DB se nečtou.
- Značka `Chybi` nebo `Nalezeno ≠ instalace` → `ulozZnackuInstalace(PLAYGROUND, instalace)`. Selhání se ignoruje (bez upozornění).
- `Nedostupny(jiný)` → nic.
- **Do DB se nic nezapisuje** (ani `TREZOR_*`). Testy 2b nad PG proto zůstanou beze změny (nález 11) a `JEN_OVERENI` nedostane žádné záznamy kromě O12.
- Debug `PLNY` a release `JEN_OVERENI` sdílejí značku prostředí PLAYGROUND jen při stejném bundle ID (iOS, `22` kap. 17). Soubor pak hlídá `22` Q2 A (`NesouladRezimu`), značka nemá vliv.

---

## 10. Testy

Společné testy (`commonTest`) běží na JVM, iOS simulátoru i Android zařízení. Fake:

- **`FakeTrezor`**, rozšířený:
  - `stavy: Trezor<List<StavRady>>`, `aliasy: Map<String, Trezor<Boolean>>`, `podporujeStavRady`;
  - počítadla `cteniZnacky`, `zapisyZnacky`, `cteniStavu`, `zapisyStavu`, `dotazyAlias`;
  - vkládání chyb: `zapisUspeje`, `vyjimka` pro každou metodu;
  - režim „značka = instalace DB“ pro testy 2b (nález 11).
- **`FakeHodiny`** (rok podle `ted`).

**Invariant (`bz`):** v každém testu kroku 7 se před a po porovná SHA-256 obsahu všech tabulek kromě `udalost` (`db_info`, `pokladna`, `prodejce`, `nastaveni`, `certifikat`, evidence). `udalost` smí jen přibývat, a to jen typy `TREZOR_*` a `ROZHODNUTI_ZARIZENI`. Dál platí `zapisyStavu == 0` a bajty odložených souborů a snímků se nezmění (bez `-shm`).

| Třída | Co ověřuje |
|---|---|
| `DetekceZarizeniTest` (čistá) | každý řádek kap. 4 a pořadí: ř. 3 před ř. 2 (`Nedostupny` + odložené + prázdná → `NOVA_DB`), ř. 4 před ř. 8; ř. 8 jen s prázdnou evidencí **a** nenakonfigurovanou pokladnou (konfigurace bez prodeje → ř. 9/10, `22` Q7 A); `zalozeno` × značka; alias se zjišťuje jen u `Chybi` ∧ ¬`zalozeno` ∧ ¬ř. 8 |
| `RestartRadyTest` (čistá + integrační) | `(rok, Z)`; jiné Z se nesrovnává; předchozí rok se nehlásí ([Q3 A]); budoucí rok = aktuální; DB napřed = OK; chybějící řádek v DB = restart; `rok == null` → přeskočit; Android `podporujeStavRady = false` → `cteniStavu == 0`; `Nedostupny` → audit + `TrezorNedostupny` |
| `VyloucenaZTest` (čistá) | tvrdé a měkké ([Q4 A]); `volnaZ` při vyčerpání měkkých; `rok == null` → vše tvrdé + `HodinyNeverohodne`; zdroje a roky ve výsledku |
| `CteniZOdlozenychTest` | čitelná odložená DB → Z a řady; náhodné bajty, zkrácený soubor, jen `T-wal`, `db_info` PG pod produkčním jménem, chybějící tabulka, view místo tabulky, Z = 0 nebo 12, rok 2100 → správný `DuvodNecitelnosti` a neúplnost; **CORRUPT v odloženém souboru nepřepne `zdravi` aktuální DB**; limit 16 → `Limit(n)`; snímek nahradí nečitelnou odloženou; nečitelný snímek neúplnost nezakládá; odložené se čtou jen při rozhodnutí (u ř. 6 žádné otevření, počítadlo v obalu `cteni`) |
| `KlonOtevreniTest` (integrační, PRODUKCE) | každý řádek end-to-end přes `Otevirac`; invariant; `TREZOR_NEDOSTUPNY` nejvýš 1× za 24 h podle `op` a `kod` (posun hodin o 86 399 a 86 401 s, čas zpět); `TREZOR_ZNACKA_OBNOVENA` jen po úspěšném zápisu; `zapisUspeje = false` → `ZnackaNezapsana` a další otevření zkusí znovu; výjimka z trezoru = `Nedostupny`/`false`, ne pád; iOS přeinstalace (cizí značka, nová DB) → `NOVA_DB` s vyloučenými Z z trezoru; Android přeinstalace → ř. 7 bez rozhodnutí |
| `PotlaceniTest` | stejná situace po `PUVODNI` (2c) i po simulovaném auditu „nové Z“ (PR 5, `KLON_INSTALACE`/`RESTART_RADY`) → `null` + opakovaný zápis značky; potlačení ukončí vyhodnocení (bez ř. 8–10); nový odložený soubor = nová situace; `NOVA_DB` (ř. 3) zůstane potlačená po změně Z a zápisu značky |
| `PotvrzeniZarizeniTest` ([Q1 A]) | jen `JINA_INSTALACE`/`ZNACKA_CHYBI` (`require`); `r !==` aktuální → `Neaktualni`; změna značky mezi detekcí a potvrzením → `Neaktualni`; pořadí audit → `null` → trezor; trezor `false` → `Potvrzeno(false)` + `ZnackaNezapsana`, další otevření potlačeno; `zavri()` před potvrzením → `Zavreno`, audit 0×, trezor 0× |
| `RozhodnutiSoubehTest` | vrácení instance z registru: úplný běh se nepřepočítá (`cteniZnacky` beze změny), neúplný ano a `TrezorNedostupny` zmizí; 100× souběžně `potvrd` + `otevri` + `zavri` bez dvojího auditu; `overZarizeniProProdej` hází v PRODUKCI při ≠ `null`, v PG nikdy |
| `PlaygroundZarizeniTest` | PG `PLNY` a `JEN_OVERENI`: rozhodnutí `null`, značka doplněna, **žádný nový řádek `udalost`**, odložené se nečtou, `cteniStavu == 0` |
| `ZarizeniTrezorKontrakt` (abstraktní) + `FakeTrezorKontraktTest` | nahrazení značky; oddělená prostředí; prázdný → `Chybi`; `ulozStavRady` přidá, zvýší, nesníží; retence podle `max(rok) − 1`; ≤ 18 položek; Android: `podporujeStavRady = false` → `Nalezeno(∅)`, `ulozStavRady = false`; `existujeAlias` neznámého → `Nalezeno(false)`; žádná metoda nehází. **PR 7 jen dodá podtřídu** v `androidDeviceTest`/`iosTest` |
| `VypisyTest` (rozšíření) | `RozhodnutiZarizeni`, `PotvrzeniZarizeni`, `VyloucenaZ`, `Neuplnost`, `StavRady`, nová upozornění: bez instalace, značky, situace a cest |
| `PragueTimeRokTest` (`eet`, [Q3 A]) | přelom roku v UTC × Praha (31. 12. 23:30 UTC = 1. 1. Praha), CET/CEST, záporný epoch |

Na zařízení: `:core:connectedAndroidDeviceTest` (API 31 a 35) kvůli `CteciSpojeniAndroid` nad poškozeným souborem (prázdný `DatabaseErrorHandler`, soubor zůstane) a iOS simulátor.

---

## 11. Commity a rozsah

| # | Commit | Obsah |
|---|---|---|
| 1 | `feat(eet): PragueTime.rok (E8)` | veřejná funkce, test ([Q3 A]) |
| 2 | `feat(core): ZarizeniTrezor – stav řady a aliasy` | `StavRady`, rozšíření rozhraní, `FakeTrezor`, `ZarizeniTrezorKontrakt`, úprava testů 2b (nález 11) |
| 3 | `feat(core): čtení Z z odložených DB a snímků` | `CteciDb.zarizeni`, `SouborDb.snimkyZVypisu`, labely kap. 2.4, `CteniZOdlozenychTest` |
| 4 | `feat(core): detekce klonu a restartu řady (krok 7)` | `DetekceZarizeni`, `KrokZarizeni`, `Situace`, audit a rate-limit, PG, místo v `poOtevreni`, testy kap. 10 kromě potvrzení |
| 5 | `feat(core): rozhodnutí zařízení v API` | `rozhodnutiZarizeni`, `potvrdPuvodniTelefon` (dle [Q1]), upozornění, opakování při vrácení z registru, `overZarizeniProProdej`, `PotvrzeniZarizeniTest`, `RozhodnutiSoubehTest`, `VypisyTest` |

**Odhad:** ≈ 450–600 řádků kódu + 800–1 000 řádků testů (víc než odhad v `22`: čtení odložených DB, kontraktní testy, neúplnost). Při [Q1 B/C] zhruba −80 kódu a −150 testů.

**Agenti:**

- plný postup; `bezpecak` povinný (trezor, ukládání, čtení poškozených souborů);
- `kontrolor-eet` k číselné řadě, E8 a [Q2]–[Q4];
- `oponent` ke kap. 4, 7.3 a 8.

---

## 12. Rizika

| # | Riziko | Opatření |
|---|---|---|
| K1 | Klon DB → duplicitní `porad_cis` a VS v QR. FS duplicitu podle šestice `eic\|jednotka\|pokladna\|porad_cis\|dat_trzby\|částka` přijme, škodou je neprokazatelná logická řada (`22` 0.4) | detekce kap. 4, jen „nové Z“ (`22` Q5 A), blokace prodeje do vyřešení (PR 5) |
| K2 | Potlačená situace po selhání zápisu značky + pozdější klon téže DB: klon nese stejnou `instalace` i audit, takže se nezjistí | vyžaduje dvě vzácné události; zápis značky se při každém otevření opakuje, po úspěchu riziko na původním telefonu mizí; přijato (`16` 6.6.1 „znovu nehlásí“) |
| K3 | Falešný klon (Android: ztráta KeyStore na témže telefonu, ř. 10) | [Q1 A] „tentýž telefon“; certifikát se stejně musí importovat znovu |
| K4 | Nečitelná odložená DB → neznámé Z → kolize | [Q2 A] neúplné rozhodnutí, výslovné potvrzení obsluhou (PR 5) |
| K5 | Vyčerpání Z (9 za rok; tvrdá vyloučení) | měkký předchozí rok ([Q4 A]); úplné vyčerpání → požadavek PR 5 (kap. 14) |
| K6 | Smlouva fake ≠ skutečný trezor | `ZarizeniTrezorKontrakt` spustí PR 7 nad skutečnou implementací |
| K7 | Trvale `Nedostupny` trezor → detekce stále přeskočena, prodej běží | trvalé `TrezorNedostupny`, audit 1×/24 h (`22` bz N-h, přijato) |
| K8 | iOS přímý přenos zařízení přenese DB, i když je `isExcludedFromBackup` (neověřeno) | ř. 10 to zachytí (Keychain `ThisDeviceOnly` se nepřenáší); ověřit v PR 7 |
| K9 | Doba startu při mnoha odložených souborech | líné čtení, limit 16 souborů, jen `SELECT` nad malými tabulkami |
| K10 | Testy 2b po zapnutí kroku 7 (nález 11) | PG beze změny; PRODUKCE: režim `FakeTrezor` „značka = instalace“ |

---

## 13. Otázky pro autora

**Q1 – Zůstane v 2c volba „Toto je původní telefon“ (Z beze změny)?** Kontext:

- `22` Q4 A ji do 2c zařadilo u `JINA_INSTALACE` a `ZNACKA_CHYBI`.
- `22` Q6 A ale u klonu dává nové Z v obou odpovědích na otázku „Prodává se na původním telefonu dál?“.
- Typický falešný klon je Android, kde KeyStore ztratí aliasy na témže telefonu: značka i klíč certifikátu chybí, DB je neporušená → `ZNACKA_CHYBI`.
- Skutečný klon na iOS (přenos na nový telefon) vypadá stejně.
- Chybná odpověď „tentýž telefon“ vede na duplicitní čísla. Zbytečné „nové Z“ jen spotřebuje jedno z 9 Z v roce.

- **A (doporučeno):** ponechat, ale zúžit význam na „tentýž telefon, data nebyla přenesena“. `22` Q6 A pak platí pro skutečný přenos. PR 5 se nejdřív zeptá „Byla data přenesena z jiného telefonu?“: ne → `potvrdPuvodniTelefon`; ano → otázka z Q6 A. Volba nikdy není výchozí a nikdy u `NOVA_DB`/`RESTART_RADY`.
- B: zrušit. Každý `JINA_INSTALACE`/`ZNACKA_CHYBI` dostane nové Z (doslovně `22` Q6 A). Jednodušší, bez lidské chyby, ale falešný klon spotřebuje Z a při vyčerpání Z nezbude úniková cesta.
- C: v 2c jen detekce, `potvrdPuvodniTelefon` i „nové Z“ až v PR 5.

**Q2 – Co když nejde přečíst Z z odložené (poškozené) DB?** Odložená DB je z definice poškozená. Pokud z ní nejde přečíst `pokladna.cislo_zarizeni` a `ciselna_rada`, množina vyloučených Z je neúplná a nabídnuté Z může kolidovat s čísly, která stará DB už přidělila.

- **A (doporučeno):** rozhodnutí nese `neuplnost` (stejně jako při nedostupném trezoru nebo nevěrohodných hodinách). PR 5 nenabídne Z automaticky: obsluha výslovně potvrdí, případně zadá dříve používaná Z, s auditem.
- B: pokračovat s tím, co je známo, a jen zobrazit varování.
- C: volbu Z zablokovat, dokud se odložená DB nevyřeší (doslání ve fázi 4, O14).

**Q3 – Restart řady: který rok a odkud ho brát?** `22` 8.2 říká „hlásit jen aktuální rok až s E8 v PR 5“. `PragueTime.rok` (E8) v `eet` zatím neexistuje, 2c ho ale potřebuje i pro vyloučená Z. Nesoulad v předchozím roce by po ročním mazání (fáze 4) dával falešné poplachy.

- **A (doporučeno):** E8 přidat v 2c jako samostatný commit (aditivní veřejná funkce v `eet` + test, `kontrolor-eet`). `RESTART_RADY` blokuje jen aktuální a budoucí rok, předchozí rok se nehlásí.
- B: `eet` neměnit, rok v `core` dočasně z `PragueTime.format(…).take(4)`, jinak jako A. E8 zůstane v PR 5.
- C: restart v 2c jen detekovat do `rozdily` bez blokace, blokaci řeší PR 5.

**Q4 – Vylučují se Z použitá v předchozím roce?** `16` 6.6.1 říká „starší roky Z nevylučují“ (`RR` je jiné). `22` Q5 A vylučuje Z „ze všech stavů řady v trezoru“, tedy i z předchozího roku. Kolize v předchozím roce hrozí jen při hodinách posunutých zpět přes přelom roku u nové DB (kontrola D-d nová DB bez tržeb nezachytí).

- **A (doporučeno):** předchozí rok vylučovat měkce: vyloučit, pokud zbude volné Z, jinak jen aktuální rok. Aktuální a budoucí rok tvrdě.
- B: vylučovat tvrdě i předchozí rok (rychlejší vyčerpání 9 Z).
- C: nevylučovat předchozí rok (podle `16` 6.6.1).

---

## 14. Požadavky na další PR

| PR | Požadavek | Zdroj |
|---|---|---|
| PR 5 | `ProdejService` v PRODUKCI volá `overZarizeniProProdej()` **uvnitř** `zapis {}`; fronta, konfigurace a import certifikátu běží dál (onboarding nesmí uváznout) | `22` kap. 15, kap. 8 |
| PR 5 | „nové Z“: zápis `pokladna.cislo_zarizeni` (+ `id_pokl` podle `22` Q6 A) a `udalost(KLON_INSTALACE \| RESTART_RADY \| ROZHODNUTI_ZARIZENI, "situace=<s>;duvod=…;volba=NOVE_Z;z=<a>-><b>")` v **jedné** transakci; pak `ulozZnackuInstalace`; `_rozhodnuti = null` na `zapis.dispatcher` | kap. 7.3, `22` op N11 |
| PR 5 | `NOVA_DB` u nenakonfigurované pokladny = krok onboardingu (volba Z z `volnaZ`), ne samostatný dialog; první konfigurace pokladny při ≠ `null` musí zapsat audit se `situace` | kap. 4 |
| PR 5 | neúplné rozhodnutí ([Q2 A]): bez automatické nabídky, výslovné potvrzení nebo zadání dříve používaných Z, audit | kap. 5.3 |
| PR 5 | vyčerpání Z (`volnaZ` prázdné): srozumitelný stav, prodej stojí; úniková cesta se rozhodne v PR 5 | K5 |
| PR 5 | Android přeinstalace (ř. 7 nic nezjistí): onboarding „Používali jste aplikaci dříve?“ → obsluha zadá dříve používané Z → vyloučit (`16` 6.6.1) | kap. 4 |
| PR 5 | dialog klonu: varování na možné neodeslané tržby předchozí instalace (DIS+, obnova zálohy) | `22` kap. 15 |
| PR 5 | po zápisu čísla `ulozStavRady` (jen iOS, po commitu, chyba prodej neruší, `16` 6.2) | kap. 2.2 |
| PR 5 (zvážit) | při klonu („nové Z“ po `JINA_INSTALACE`/`ZNACKA_CHYBI`) nová `db_info.instalace` (trigger `db_info_nemenne` ji nekryje), aby se identity obou zařízení rozdělily | K2 |
| PR 7 | skutečný `ZarizeniTrezor` podle kap. 2.2; podtřída `ZarizeniTrezorKontrakt` na Androidu (device) i iOS | K6 |
| PR 7 | ověřit, zda iOS přímý přenos zařízení (Quick Start) přenáší soubory s `isExcludedFromBackup` | K8 |
| fáze 4 | zdroje Z z historie obnov a ze zálohy (`ZdrojZ` aditivně); obnova = nová `instalace` + značka | `16` 6.6.1, 6.6.2 |

---

## 15. Vypořádání review

Zatím prázdné.

---

## 16. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

Návrhy textu, nic se teď nemění.

| Soubor | Změna |
|---|---|
| `docs/16` kap. 0 | nové 0.0d „Verze 3.7 (PR 2c, `24`)“: rozhodnutí Q1–Q4 z `24`, krok 7 implementován |
| `docs/16` kap. 3.3 | `rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>`, `potvrdPuvodniTelefon` (dle [Q1]), typy `RozhodnutiZarizeni`, `DuvodRozhodnuti`, `VyloucenaZ`, `Neuplnost`, `PotvrzeniZarizeni`; upozornění `TrezorNedostupny` (trvalé), `ZnackaNezapsana` (jednorázové); odkaz `24` kap. 2.1 |
| `docs/16` kap. 3.4 | v bloku kódu nahradit `posledniStavRady` za `stavyRady` + `StavRady`; smlouva: retence podle nejvyššího uloženého roku (ne hodin), ≤ 18 položek, Android `Nalezeno(∅)` / `false`, `existujeAlias` `Nalezeno(false)` = neexistuje, žádná výjimka (výjimka = `Nedostupny`), krok 7 `ulozStavRady` nevolá (nález 5) |
| `docs/16` kap. 3.5 krok 7 | „**PR 2c** (`24`)“: pořadí (`NOVA_DB` první), PG bez rozhodnutí a bez zápisu do DB, rozhodnutí blokuje prodej (ne frontu), zapisuje se jen značka a `udalost` |
| `docs/16` kap. 4.5 | labely `24` kap. 2.4; `DbInfo.novaInstalace` označit jako fáze 4 (v kódu není, nález 2) |
| `docs/16` kap. 6.5 | odkaz na `24` místo „zatím neimplementováno“ |
| `docs/16` kap. 6.6.1 | tabulku nahradit souhrnem a odkazem na `24` kap. 4 (Android/iOS příčiny); „Po vyřešení se přepíše značka i stav řady“ → „zapíše se značka; stav řady se jen přidává nebo zvyšuje (PR 5), nikdy nesnižuje“ (nález 6); „Nabídka Z“ → zdroje `24` kap. 5.1, pravidlo roku podle [Q4], neúplnost podle [Q2]; historie obnov a Z ze zálohy = fáze 4 (aditivní zdroj); volba „původní telefon“ podle [Q1] |
| `docs/16` kap. 9 | řádek „Klon a restart“: odkaz na `24` kap. 10; výběr Z, historie obnov a opakovaná obnova → PR 5 / fáze 4 (nález 10) |
| `docs/16` kap. 10 E8 | při [Q3 A]: „HOTOVO v PR 2c“ |
| `docs/16` kap. 11 | řádek „Falešný poplach…“ doplnit o [Q1]; nové hrozby K2 (klon po potlačení), K4 (nečitelná odložená DB), K8 (iOS přenos) z `24` kap. 12 |
| `docs/16` kap. 12 R9 | „zpřesněno v `24` (Q1–Q4)“ |
| `docs/16` kap. 13 | O13 doplnit „implementováno v PR 2c (`24`)“; nová **O15** (vyčerpání Z: úniková cesta, rozhodne PR 5) |
| `docs/22` | kap. 0.1 a 8: „podrobný návrh a odchylky v `24`“; kap. 2.1 komentář `// 2c` → odkaz na `24` 2.1; kap. 11 řádek `KlonRestartTest` → `24` kap. 10; kap. 15 řádek „2c / PR 5“ → `24` kap. 14 |
| `docs/17` | k řádku o `porad_cis` (ř. 13) doplnit: „klon, restart řady, nová DB vedle odložené → jen nové Z, nikdy posun řady; prodej stojí do rozhodnutí → `16` 6.6.1, `24`“ |
| `docs/12` | ř. 32 (PR 2b): vypustit „detekce klonu a restartu řady proti fake trezoru“; nový řádek „PR 2c `feat/core-klon`: detekce klonu a restartu řady (krok 7) proti fake trezoru, kontraktní testy trezoru (`24`)“; po merge odškrtnout s výsledky (JVM, iOS, Android API 31 a 35) |
| `docs/00`, `CLAUDE.md` | řádek `24` v seznamu dokumentů (CLAUDE.md jen dokumentarista po dokončení úkolu, ne uprostřed) |
| `docs/11` | beze změny (testy běží v `:core:jvmTest`, `:core:iosSimulatorArm64Test`, `:core:connectedAndroidDeviceTest`) |
| `docs/13` | beze změny |

---

## Odkazy

- `CLAUDE.md` (číslo účtenky `RRZNNNNNNN`, EET pravidla); `13` body 3, 6, 7, 12; `15`
- `22` v2.1: kap. 0, 1 (nálezy 5, 6, 10), 2.1–2.3, 3.1, 6.6, 8, 14 (Q4–Q7), 15, 16
- `16` v3.6: kap. 3.3, 3.4, 3.5 krok 7, 4.3, 6.2, 6.5, 6.6.1, 7, 9, 10 (E8), 11, 12 (R9), 13 (O13)
- Kód 2b (`feat/core-otevreni-oprava2`, `2183636`): `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/{Otevreni,PokladnaCore,UlozisteDb}.kt`, `platform/Platforma.kt`, `db/{OtevreniDb,UpravySouboruDb,ParametryDb,Priznak,BranaDb}.kt`, `model/Vycty.kt`, `.sq` (`DbInfo`, `Konfigurace`, `CiselnaRada`, `Certifikat`, `Udalost`), `androidMain/…/CteciSpojeniAndroid.kt`, `commonTest/…/platform/Fake.kt`, `commonTest/…/db/CoreTestPomoc.kt`
- `eet/src/commonMain/kotlin/cz/ok3nko/eet/{format/PragueTime,crypto/Sha256}.kt`
- `03` kap. 1.3 (`id_pokl`, logická řada); `01` kap. 3 (párování duplicit, `00` bod 4)
