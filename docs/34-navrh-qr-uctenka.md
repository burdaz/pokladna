# 34 – Návrh: QR platba (SPAYD) a účtenka (fáze 4, `feat/qr-uctenka`)

**Stav: NÁVRH v1, 15. 12. 2026 – čeká na review (oponent, kontrolor-eet, bezpecak; jedno kolo) a schválení autorem.** Zadání: `12` fáze 4 (řádky „QR platba“ a „Účtenka na žádost“), `06` kap. 4.1 (F-03, F-07), 5.2, 5.3, 6, 7, 9, 12.1. Uložení vydané účtenky (tabulka `vydana_uctenka`) dělá session „Schéma, uzávěrka, export“ (`35`). Pro ni je určena kap. 9.

**Vazby:** `16` kap. 3.2, 4.3 (`prodejce`, `trzba`, `polozka`), 4.4; `25` kap. 5.1–5.5 (doplněk, QR rezervace, storno); `17` kap. 8; `04` kap. 3.6; `03` kap. 3.5; `13` bod 9 (texty), 11 (logy); rešerše badatele z 15. 12. 2026 (SPAYD, IBAN, QR knihovny, PDF).

**Značení:** **[R]** rozhodnuto jinde · **[D]** drobnost, zvolena doporučená varianta · **[U n]** rozhodnutí k potvrzení autorem (kap. 12) · **[Q n]** otevřená otázka (kap. 13) · **[35]** požadavek na session Schéma.

Je to jen návrh: signatury, pravidla, tabulky a testy, žádný produkční kód. Ostatní dokumenty se nemění, navržené změny jsou v kap. 14.

---

## 0. Shrnutí a rozsah

- **SPAYD** (`core.qr`) je čistá funkce: `IBAN + částka + VS (= porad_cis) + MSG`. Celý řetězec se drží v **alfanumerické sadě QR** (velká písmena bez diakritiky). Díky tomu je QR menší a escapování (`%2A`) není potřeba. CRC32 ani RN nepoužíváme.
- **Bankovní účet** (`core.konfigurace`): jeden parser vstupu „IBAN nebo číslo účtu“. Kontroluje mod 97 a mod 11, převádí `předčíslí-číslo/kód` na IBAN. V1 přijímá jen CZ IBAN.
- **QR kodér**: doporučujeme **vlastní port Nayuki QR Code generator (MIT)** v `core.qr`. Nepřidává žádnou runtime závislost. Ověřuje se zlatými maticemi ze `segno`, který běží jen v nástroji `tools/qr-verify/` (dev závislost, posoudí bezpecak).
- **Účtenka** (`core.uctenka`): z neměnné tržby, položek a **snímku** měnitelných údajů vznikne strukturovaný model řádků. Ten nezávisí na šířce. Jedno rozvržení se zalamováním (`MeridloTextu`) slouží textovému výstupu (32/48 znaků), PDF i budoucímu rastru.
- **PDF** (`shared.uctenka`): Android `PdfDocument`, iOS `UIGraphicsPDFRenderer`. Stránka je široká 80 mm a vysoká podle obsahu. Soubor jde do cache (`uctenky/`) a sdílí se přes FileKit jako export logu.
- **Kopie** vypadá stejně jako originál díky snímku údajů prodávajícího a popisu sortimentu, uloženému při prvním vydání (kap. 9). Liší se jen označením „KOPIE“ a aktuálním stavem EET.

**V rozsahu:** `core.qr` (SPAYD, kodér, matice), `core.konfigurace` (`Iban`, parser účtu), `core.uctenka` (model, sestavení, rozvržení, textový výstup, formáty), rozhraní `EvidenceUctenek` (implementuje `35`), `shared.uctenka` (PDF, náhled v Compose, sdílení, kreslení QR na displej), `tools/qr-verify/`.

**Mimo rozsah:** rastr a tisk BLE (odloženo), QR na účtence (`06` kap. 7: v1 ne), DDL a dotazy `vydana_uctenka` (`35`), obrazovky prodeje a onboardingu (jen požadavky), SMTP (v1.x), ověření platby v bance.

---

## 1. Výchozí stav (kód × dokumenty)

| Zjištění | Dopad |
|---|---|
| `prodejce` už v DB je: `jmeno`, `ico`, `adresa`, `provozovna`, `text_paticka`, `vychozi_popis`, `iban` (CHECK jen délka 15–34), `qr_zprava` (bez `*`, ≤ 60). Chybí API `core` pro uložení prodejce | parser a normalizace zde, uložení s PINem a auditem `ZMENA_PRODEJCE` udělá PR onboardingu (`16` kap. 4.3) |
| `trzba` nese `eic_popl`, `id_jednotky`, `id_pokl`, `castka_hotove/qr`, `stav_eet`, `pok`, `puvodni_porad_cis`, `prostredi` (neměnné) | údaje EET a platby na účtenku jdou **z tržby**, ne z aktuální konfigurace |
| Doplněk je uložený jako syntetická poslední položka `"Zaokrouhlení"` / `"Spropitné"` (`ValidaceProdeje`, m = 1 000). Bez položek je doplněk zakázaný | účtenka ho pozná podle názvu (konstanty) a pozice „poslední“ |
| `kotlinx-datetime` v projektu není; `cz.ok3nko.eet.format.PragueTime` (veřejný, bez JVM API, ověřený proti IANA) | datum účtenky = přeskládání `PragueTime.format(t)`, žádná nová závislost [D] |
| `rezervujQr` validuje `celkem ≤ 9 999 999 999` hal., SPAYD unese `AM ≤ 9 999 999,99` Kč | QR část nad limit by spálila číslo → kap. 4.4 [U6] |
| Sdílení souborů: FileKit `shareFile`, `filekit_file_paths.xml` povoluje jen `cache/export-logu/` | přidat `cache-path uctenky/` (bezpecak) |
| `13` bod 9: texty jen v Compose resources | `core` dostane popisky zvenku (`TextyUctenky`) [U8] |

---

## 2. Balíčky a soubory

| Modul / balíček | Soubory (návrh) |
|---|---|
| `core.konfigurace` | `Iban.kt` (typ, parser, mod 97, mod 11, převody) |
| `core.qr` | `Spayd.kt` (sestavení, normalizace MSG), `QrPlatba.kt` (fasáda pro UI), `QrKoder.kt` + `QrSegment.kt` + `ReedSolomon.kt` (port Nayuki, hlavička s copyrightem), `QrMatice.kt` |
| `core.uctenka` | `Uctenka.kt` (řádky), `VstupUctenky.kt`, `SestaveniUctenky.kt`, `Rozvrzeni.kt` (+ `MeridloTextu`), `TextovaUctenka.kt`, `FormatUctenky.kt` (částka, množství, datum), `TextyUctenky.kt`, `EvidenceUctenek.kt` (port pro `35`), `UctenkyService.kt` |
| `shared.uctenka` | `PdfUctenky.kt` (rozhraní) + `PdfUctenky.android.kt` / `.ios.kt`, `UctenkaNahled.kt` (Compose), `QrObrazek.kt` (Compose Canvas), `TextyUctenkyZdroje.kt` (resources → `TextyUctenky`), `SdileniUctenky.kt` |
| `tools/qr-verify/` | `generuj_vektory.py`, `requirements.txt` (segno, pin + hash) |
| kořen | `NOTICE` (doplnit Nayuki, MIT) |

Výpisy: `Iban`, `PlatbaQr`, `Uctenka`, `VstupUctenky`, `SnimekUctenky` a `DokladUctenky` mají `toString()` bez IBAN, EIČ, adresy a obsahu (`16` kap. 3.2). Do logu jde jen `trzba.id` a `porad_cis`.

---

## 3. Bankovní účet (`core.konfigurace.Iban`)

```kotlin
class Iban private constructor(val hodnota: String) {        // "CZ6508000000192000145399" (24 znaků, kompaktně)
    val kodBanky: String                                       // "0800"
    fun ceskeCislo(): String                                   // "19-2000145399/0800" (bez úvodních nul, předčíslí jen ≠ 0)
    fun formatovany(): String                                  // "CZ65 0800 0000 1920 0014 5399"
    override fun toString() = "Iban(CZ…)"
    companion object { fun parsuj(vstup: String): VysledekUctu }
}
enum class ZdrojUctu { IBAN, CISLO_UCTU }
sealed interface VysledekUctu {
    class Ok(val iban: Iban, val zdroj: ZdrojUctu, val varovani: Set<VarovaniUctu>) : VysledekUctu
    data class Chyba(val chyba: ChybaUctu) : VysledekUctu
}
enum class ChybaUctu { PRAZDNY, NEZNAMY_FORMAT, NENI_CZ, IBAN_DELKA, IBAN_KONTROLNI_SOUCET,
    PREDCISLI_KONTROLNI_SOUCET, CISLO_KONTROLNI_SOUCET, CISLO_MALO_CISLIC }
enum class VarovaniUctu { VNITRNI_MOD11 }   // CZ IBAN projde mod 97, ale vnitřní předčíslí/číslo ne mod 11
```

**Pravidla `parsuj`:**

1. Odstranit bílé znaky (i NBSP) a převést na velká písmena. Prázdný vstup → `PRAZDNY`.
2. Začíná dvěma písmeny → **IBAN**. Jiné než `CZ` → `NENI_CZ` [U5]. Délka ≠ 24 nebo nečíselný zbytek → `IBAN_DELKA`. Mod 97 podle ISO 13616 (první 4 znaky na konec, písmena 10–35, zbytek po blocích; žádný `BigInteger`) ≠ 1 → `IBAN_KONTROLNI_SOUCET`. Vnitřní mod 11 jen varuje: o platnosti rozhoduje banka, která IBAN vydala.
3. Jinak **číslo účtu** `^(?:(\d{1,6})-)?(\d{2,10})/(\d{4})$`, jinak `NEZNAMY_FORMAT`. Mod 11 počítá zvlášť předčíslí doplněné na 6 číslic (váhy 10,5,8,4,2,1) a číslo doplněné na 10 číslic (6,3,7,9,10,5,8,4,2,1). Součet mod 11 ≠ 0 → chyba. Základní část musí mít aspoň dvě nenulové číslice → `CISLO_MALO_CISLIC` **[ověřit ve vyhlášce ČNB 169/2011 testem]**. Kód banky se kontroluje jen jako 4 číslice, číselník ČNB nedržíme.
4. IBAN z čísla účtu: `CZ` + `kk` + banka(4) + předčíslí(6) + číslo(10), `kk = 98 − mod97(BBAN + "CZ00")`.

**Vektory ČNB:** `19-2000145399/0800` ↔ `CZ6508000000192000145399`, `178124-4159/0710` ↔ `CZ6907101781240000004159`.

**Onboarding a nastavení:** UI ukáže `ceskeCislo()` i `formatovany()`, aby obsluha poznala překlep. Do `prodejce.iban` se ukládá kompaktní tvar. **[35]/[onboarding]** CHECK zúžit na `length(iban) = 24 AND substr(iban,1,2) = 'CZ'` (v1 není zmrazená, R12).

---

## 4. SPAYD (`core.qr.Spayd`)

### 4.1 Rozhraní

```kotlin
class PlatbaQr(val iban: Iban, val castka: Halere, val vs: String, val zprava: String?, val prostredi: EetEnvironment)
sealed interface VysledekSpayd {
    class Ok(val text: String) : VysledekSpayd                  // toString bez textu (obsahuje IBAN)
    data class Chyba(val chyba: ChybaSpayd) : VysledekSpayd
}
enum class ChybaSpayd { CASTKA_NEKLADNA, CASTKA_NAD_LIMIT, VS_FORMAT }
object Spayd {
    const val MAX_CASTKA_HAL = 999_999_999L                     // AM ≤ 9999999.99
    const val MAX_ZPRAVA = 60
    fun sestav(p: PlatbaQr): VysledekSpayd
    fun normalizujZpravu(vstup: String?): String?              // null = MSG vynechat
}
```

### 4.2 Sestavení (přesně)

`SPD*1.0*ACC:<IBAN>*AM:<částka>*CC:CZK[*MSG:<zpráva>]*X-VS:<vs>`. Na konci není `*`. Pořadí klíčů je pevné podle referenčního příkladu specifikace (ACC první) [D].

| Klíč | Pravidlo |
|---|---|
| `ACC` | kompaktní CZ IBAN (24 znaků), bez `+BIC` |
| `AM` | `castka` musí být 1 … 999 999 999 hal., jinak `CASTKA_NEKLADNA` / `CASTKA_NAD_LIMIT`. Formát `"%d.%02d"` vždy se 2 desetinnými místy, tečka, bez oddělovačů (1 → `0.01`, 45 000 → `450.00`) |
| `CC` | vždy `CZK` |
| `X-VS` | `porad_cis`, `^[0-9]{10}$`, jinak `VS_FORMAT` |
| `MSG` | `normalizujZpravu(prodejce.qr_zprava)`; v PLAYGROUNDU s předponou `TEST ` [Q4]; prázdná → klíč se vynechá |
| `RN`, `DT`, `X-SS`, `X-KS`, `CRC32` | nepoužívat. CRC32 nemá jednoznačnou definici ani testovací vektor; RN viz [U4] |

**Kontrola na výstupu (obrana):** výsledek obsahuje jen znaky alfanumerické sady QR `0-9 A-Z mezera $ % * + - . / :`. Hodnoty (mimo oddělovače) neobsahují `*` ani `%`. Porušení je chyba programu (`IllegalStateException` v testech, v produkci `Chyba`).

### 4.3 Normalizace MSG

1. Pevná tabulka (bez `java.text.Normalizer`): `á ä à â→A, č ç→C, ď→D, é ě è ê ë→E, í î ï→I, ĺ ľ→L, ň ñ→N, ó ô ö ò→O, ŕ ř→R, š→S, ť→T, ú ů ü ù û→U, ý ÿ→Y, ž→Z` a velká písmena stejně. Ostatní písmena `uppercaseChar()`.
2. Povolené znaky jsou `A-Z 0-9 mezera + - . /`. Vše ostatní (čárka, `*`, `%`, `:`, `$`, emoji, cizí písmo, řídicí znaky) se nahradí mezerou. `:` a `$` jsou v alfanumerické sadě, ale vyřazujeme je kvůli naivním parserům [D].
3. Sloučit opakované mezery, ořezat okraje, oříznout na 60 znaků **po** normalizaci a znovu ořezat. Prázdný výsledek → `null`.

Příklad: `„Med, vosk & propolis – děkujeme!“` → `MED VOSK PROPOLIS DEKUJEME`.

Do `prodejce.qr_zprava` se ukládá **už normalizovaný** tvar: obsluha v nastavení vidí, co půjde do QR [D]. Funkce je idempotentní, při sestavení se volá znovu.

### 4.4 Fasáda pro UI (`QrPlatba`) a pořadí s rezervací

```kotlin
sealed interface ChybaQrPlatby { data object UcetNenastaven : ChybaQrPlatby; data class Spayd(val chyba: ChybaSpayd) : ChybaQrPlatby; data object Kodovani : ChybaQrPlatby }
class HotovaQrPlatba(val spayd: String, val matice: QrMatice, val castka: Halere, val vs: String, val ucet: String /* ceskeCislo */)
object QrPlatba {
    /** Před `rezervujQr`: chyba = nerezervovat (číslo by propadlo zbytečně). */
    fun overPredRezervaci(iban: Iban?, castkaQr: Halere): ChybaQrPlatby?
    fun sestav(iban: Iban, rezervace: RezervaceQr, zprava: String?, prostredi: EetEnvironment): Result<HotovaQrPlatba, ChybaQrPlatby>   // sealed, ne kotlin.Result
}
```

- Postup: UI zavolá `overPredRezervaci`, pak `rezervujQr`, pak `sestav` z **rezervace** (`poradCis`, `castkaQr`). Pokud `sestav` po rezervaci selže (nemělo by), UI zavolá `zrusQr` → `ZRUSENO`.
- **[U6]** Do `ValidaceProdeje` u `rezervujQr` přidat `castkaQr ≤ 999 999 999` (`ChybaVstupu.CastkaQrMimoRozsah`). Kontrola je v `core`, ne jen v UI. Je to malá změna kódu 5a s testem.
- Nedokončená QR po pádu (`NedokoncenaQr`): QR se sestaví znovu z rezervace a **aktuálního** IBAN. Částka a VS jsou neměnné, změna IBAN mezitím je přijaté riziko [D].
- Displej (`06` 5.2): QR je černé na bílém i v tmavém režimu, tichá zóna 4 moduly. Pod QR čitelně částka, VS a `ceskeCislo()`. V PLAYGROUNDU pruh „Testovací prostředí – neplaťte“ [Q4].

---

## 5. QR kodér

### 5.1 Varianty

| | Varianta | Pro | Proti |
|---|---|---|---|
| **A (doporučeno)** | **vlastní port Nayuki QR Code generator** (Java → Kotlin common, ~700 řádků bez Kanji, ECI a strukturovaného připojení) | bez závislosti, kritická část pod kontrolou, testy na JVM i iOS, referenční implementace známá korektností | vlastní údržba; povinnost zachovat copyright a licenci MIT (hlavička + `NOTICE`) |
| B | `qrose-encoder-matrix` 1.3.1 (MIT, jen stdlib) | hotové, všechny targety | nová runtime závislost (bezpecak, Renovate), udržovatel jednotlivec |
| C | `qrcode-kotlin` 4.5.0 | bez závislostí | Kotlin/iOS targety neověřené, poslední vydání 6/2025 |
| D | platformní (iOS `CIQRCodeGenerator`, Android ZXing) | systémové | vrací obrázek, ne matici (nejde do PDF ani rastru), Android potřebuje závislost, dvě implementace |

Doporučujeme A: rozsah je malý, kód je deterministický a ověřitelný orákulem (5.3). Závislost by přidala riziko dodavatelského řetězce do modulu, který jinak závisí jen na `eet`.

### 5.2 Rozhraní

```kotlin
enum class UrovenKorekce { L, M, Q, H }
class QrMatice internal constructor(val verze: Int, val maska: Int, private val moduly: BooleanArray) {
    val velikost: Int                                    // 17 + 4·verze, bez tiché zóny
    operator fun get(x: Int, y: Int): Boolean            // true = tmavý
}
sealed interface VysledekQr { class Ok(val matice: QrMatice) : VysledekQr; data object PrilisDlouhe : VysledekQr }
object QrKoder {
    fun koduj(text: String, korekce: UrovenKorekce = UrovenKorekce.M): VysledekQr
    internal fun koduj(text: String, korekce: UrovenKorekce, verze: Int?, maska: Int?): VysledekQr   // testy: vynucení
}
```

- Jeden segment. Režim je **alfanumerický**, pokud to text dovolí, jinak bajtový UTF-8. Číselný režim a mix segmentů se nepoužívají, takže 5.3 má jednodušší orákulum [D].
- Pevně ECC **M**, `boostEcl = false` (Nayuki jinak úroveň zvyšuje; potřebujeme determinismus proti orákulu). Nejmenší verze 1–40, maska se volí podle penalizace ze specifikace.
- Typická SPAYD má ~80 znaků (verze 4, 33×33). Maximum s MSG 60 je ~141 znaků (verze 6, 41×41).

### 5.3 Ověření kodéru

- **Orákulum `segno`** (nezávislá implementace, čistý Python, BSD) v `tools/qr-verify/generuj_vektory.py` přes `.venv`, s pevnou verzí v `requirements.txt` a `--require-hashes`. Generuje matice pro sadu vstupů:
  - alfanumerické i bajtové;
  - verze 1–10, 27 a 40 (hranice kapacity a verze s informací o verzi od 7);
  - ECC L/M/Q/H;
  - každou masku 0–7 vynuceně a automatickou volbu;
  - 20 reálných SPAYD (s MSG i bez, krajní částky).
- Výstup je generovaný soubor `core/src/commonTest/.../qr/QrZlateVektory.kt` (řádky `0/1` jako řetězce; commonTest nečte soubory, takže to funguje na JVM i iOS). Hlavička uvádí verzi segno a příkaz.
- `generuj_vektory.py --kontrola` vektory přegeneruje a porovná se souborem v repu (jako `verify_template.py`). Běží lokálně, CI jen pustí Kotlin testy.
- Doplňkové testy: Reed–Solomon proti hodnotám z normy ISO/IEC 18004 (příklad „01234567“ 1-M), bity formátu a verze proti tabulkám normy, `PrilisDlouhe` na hranici kapacity.
- Pokud se automatická maska segno a portu někde liší (rozdílný výklad penalizace), test selže. Rozhodne vynucená maska a ruční rozbor; nepřizpůsobovat port orákulu naslepo.
- Volitelně, ne v1: round-trip dekódováním (`zxing-cpp`) – další závislost, nepřidáváme.

---

## 6. Model účtenky (`core.uctenka`)

### 6.1 Vstupy

```kotlin
class DokladUctenky internal constructor(                   // z řádku `trzba` (neměnné), čte `core`
    val trzbaId: TrzbaId, val typ: TypTrzby, val prostredi: EetEnvironment,
    val poradCis: String, val datTrzby: Long, val celkem: Halere, val hotove: Halere, val qr: Halere,
    val eicPopl: String, val idJednotky: Int, val idPokl: String,
    val stavEet: StavEet, val pok: String?, val puvodniPoradCis: String?,
)
class PolozkaUctenky(val nazev: String, val mnozstviTisicin: Long, val cenaJednotkova: Halere, val cenaCelkem: Halere)
class SnimekUctenky(                                         // měnitelné vstupy zmrazené při 1. vydání (kap. 9)
    val jmeno: String, val ico: String?, val adresa: String, val provozovna: String?, val paticka: String?,
    val popisSortimentu: String?, val zobrazitEic: Boolean, val verzeFormatu: Int,
)
class VstupUctenky(val doklad: DokladUctenky, val polozky: List<PolozkaUctenky>, val snimek: SnimekUctenky, val poradiVydani: Int)
class TextyUctenky(/* popisky z Compose resources: dokladC, celkem, zaplacenoHotove, zaplacenoQr, vracenoHotove,
    vracenoPrevodem, neplatceDph, ico, eic, ej, pokladna, eetPok, eetCeka, eetOdmitnuta, kopie, testovaci,
    storno, stornoBezVazby, zaokrouhleni, spropitne */)
```

### 6.2 Výstup (strukturovaný, nezávislý na šířce)

```kotlin
class Uctenka(val radky: List<Radek>)                        // toString = "Uctenka(n řádků)"
sealed interface Radek {
    data class Nadpis(val text: String) : Radek                                       // na střed, tučně, větší
    data class Text(val text: String, val zarovnani: Zarovnani = Zarovnani.STRED, val tucne: Boolean = false) : Radek
    data class Hodnota(val popis: String, val hodnota: String, val tucne: Boolean = false) : Radek   // popis vlevo, hodnota vpravo
    data class Polozka(val nazev: String, val detail: String?, val castka: String) : Radek           // detail "2 × 180,00"
    data class Kod(val popis: String, val kod: String) : Radek                       // POK; lámat jen po '-'
    data class Upozorneni(val text: String) : Radek                                  // rámeček/inverze: KOPIE, TESTOVACÍ
    data object Oddelovac : Radek
}
enum class Zarovnani { VLEVO, STRED }
object SestaveniUctenky { fun sestav(v: VstupUctenky, t: TextyUctenky): VysledekSestaveni }  // Ok(Uctenka) | ChybiPopisSortimentu
```

### 6.3 Pořadí a pravidla obsahu

| # | Řádek | Pravidlo |
|---|---|---|
| 1 | `Upozorneni("NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ")` | jen `prostredi = PLAYGROUND`, opakuje se i na konci [U3] |
| 2 | `Upozorneni("KOPIE")` | `poradiVydani > 1` |
| 3 | `Nadpis(jmeno)`, `Text("IČO … · Neplátce DPH")`, `Text(adresa)`, `Text(provozovna)` | ze snímku. IČO jen je-li vyplněné. „Neplátce DPH“ vždy (`06` 5.8, model je bez DPH) |
| 4 | `Upozorneni`/`Text(tucne)` „STORNO dokladu č. X“ | `typ = STORNO`. X = `puvodni_porad_cis`; bez něj (storno bez vazby) „STORNO – vrácení“ |
| 5 | `Hodnota("Doklad č. 2710000123", "7. 1. 2027 14:32")` | `porad_cis`, `dat_trzby` v Europe/Prague |
| 6 | položky | `Polozka(nazev, "m × cena", cenaCelkem)`. Syntetická **poslední** položka s názvem `ZAOKROUHLENI`/`SPROPITNE` → `Hodnota(popisek, částka)` za oddělovačem |
| 6′ | tržba bez položek | `Polozka(popisSortimentu, null, celkem)`; bez popisu → `ChybiPopisSortimentu` (UI ho vyžádá, `06` 5.3). Platí i pro storno bez položek |
| 7 | `Hodnota("CELKEM", "450,00 Kč", tucne)` | `celk_trzba` (u storna záporné) |
| 8 | platba | jen hotově: „Zaplaceno hotově“; jen QR: „Zaplaceno převodem (QR)“; kombinace: dva řádky `Hodnota` s částkami. Storno: „Vráceno hotově / převodem“ |
| 9 | EET | `POTVRZENA` → `Kod("EET POK", pok)` celý (39 znaků); `CEKA` → „EET: evidováno, potvrzení bude doplněno“ (`06` 7); `ODMITNUTA` → [Q3]. Stav je vždy **aktuální**, i u kopie [U2] |
| 10 | `Text("EJ 181 · pokladna MOBIL-K7M3")`, volitelně `Text("EIČ CZ…")` | z tržby, ne z konfigurace. EIČ jen při `zobrazitEic` [Q2] |
| 11 | `Text(paticka)` | ze snímku |

Formáty (`FormatUctenky`, čisté):

- **částka:** `1 234,50` (obyčejná mezera po tisících, čárka, záporné s `-`). Renderer hodnotu nikdy nezalomí.
- **množství:** `mnozstviTisicin` 1000 → `1`, 1500 → `1,5`, 250 → `0,25`.
- **datum:** `d. m. rrrr hh:mm` přeskládáním `PragueTime.format` (letní čas i přelom roku řeší `eet`).

**[R-A] Náležitosti** (k potvrzení, kap. 12): FIK, BKP a PKP jsou pojmy EET 1.0. EET 2.0 je nezná a zákon 180/2026 Sb. náležitosti účtenky nestanoví (`04` kap. 3.6, `03` kap. 3.5). Obsah proto určuje zákon o ochraně spotřebitele § 16: datum, označení zboží, cena, údaje o prodávajícím. POK, EJ a `id_pokl` jsou doplněk pro dohledání.

---

## 7. Rozvržení a textový výstup

```kotlin
enum class StylRadku { NADPIS, NORMAL, TUCNE, UPOZORNENI }
fun interface MeridloTextu { fun sirka(text: String, styl: StylRadku): Float }
class Usek(val text: String, val x: Float)
class RadekVystupu(val useky: List<Usek>, val styl: StylRadku, val ramecek: Boolean)
object Rozvrzeni { fun rozvrhni(u: Uctenka, sirka: Float, meridlo: MeridloTextu): List<RadekVystupu> }
object TextovaUctenka { fun vykresli(u: Uctenka, znaku: Int): String }   // 32 (58 mm), 48 (80 mm); meridlo = počet znaků
```

Jedno rozvržení pro text, PDF i budoucí rastr; liší se jen měřidlem. Pravidla:

- `Text`/`Nadpis`: zalamovat po slovech; slovo delší než řádek se láme natvrdo.
- `Hodnota`: popis a hodnota na jeden řádek, pokud se vejdou s mezerou ≥ 1 znak (u PDF ≥ šířka mezery). Jinak se zalomí popis a hodnota jde zarovnaná vpravo na poslední řádek. Když se nevejde ani tam, přejde na samostatný řádek.
- `Polozka`: název se zalamuje na plnou šířku. Na posledním řádku názvu je vpravo `detail  castka`, pokud se vejde, jinak jde na další řádek vpravo.
- `Kod`: popis na řádek, kód pod něj. Láme se jen za `-`, aby šel POK přepsat.
- `Oddelovac`: `-` × šířka (text) nebo čára (PDF). `Upozorneni`: text, nad ním a pod ním `=` (text), nebo rámeček (PDF).
- Měřidlo textu počítá znaky `String.length` (české znaky jsou předkomponované). Kombinující znaky v názvech položek `core` nepouští (`ValidaceProdeje` vyřazuje jen Cf); [D] přijímáme.

Ukázka (32 znaků, CEKA, kopie):

```
================================
             KOPIE
================================
       Včelařství Novák
   IČO 12345678 · Neplátce DPH
      Lhota 12, 123 45 Lhota
--------------------------------
Doklad č. 2710000123
                7. 1. 2027 14:32
--------------------------------
Med květový 500 g
             2 × 180,00   360,00
Propolis kapky
              1 × 90,00    90,00
--------------------------------
CELKEM                 450,00 Kč
Zaplaceno hotově
--------------------------------
  EET: evidováno, potvrzení bude
            doplněno
   EJ 181 · pokladna MOBIL-K7M3
       Děkujeme za nákup
```

---

## 8. PDF, náhled a sdílení (`shared.uctenka`)

```kotlin
interface PdfUctenky { suspend fun vytvor(u: Uctenka, nazev: String): String }   // cesta k souboru; Koin, platformní implementace
```

| | Android (`PdfDocument`) | iOS (`UIGraphicsPDFRenderer`) |
|---|---|---|
| šířka | 80 mm = 227 b (1/72″), okraje 8 b [Q5] | totéž |
| písmo | `Typeface.DEFAULT` (Roboto), 9 b / nadpis 12 b tučně | `UIFont.systemFont` (SF), stejné velikosti |
| měřidlo | `Paint.measureText` | `NSString.sizeWithAttributes` |
| výška | nejdřív `Rozvrzeni.rozvrhni`, výška = součet řádků + okraje (strop 14 400 b, limit PDF; 200 položek se vejde) | totéž, `bounds` předem |
| adresář | `cacheDir/uctenky/`, `filekit_file_paths.xml` + `<cache-path name="uctenky" path="uctenky/"/>` | `NSTemporaryDirectory()/uctenky`, `NSFileProtectionComplete` |

- Název souboru je `uctenka-<porad_cis>.pdf`, u kopie `uctenka-<porad_cis>-kopie-<n>.pdf`. Metadata PDF jsou jen název „Účtenka <porad_cis>“, bez autora a aplikace.
- **Úklid** jako export logu: při každém `vytvor` a při startu se smažou soubory v `uctenky/` starší 24 h. Hned se nemaže, protože cílová aplikace čte soubor až po návratu. Cache není v zálohách (`allowBackup=false`, iOS tmp).
- Sdílení: `FileKit.shareFile` (e-mail v1 = sdílení PDF, `06` kap. 9). E-mail zákazníka aplikace nevidí ani neukládá.
- Displej: `UctenkaNahled` vykreslí `Uctenka` přímo v Compose (řádky, `Row` s vahou). Není pixelově shodný s PDF, ale obsah ano [D]. Bílé pozadí, velké písmo pro vyfocení.
- `TextyUctenkyZdroje`: `suspend fun texty(): TextyUctenky` přes `getString(Res.string.receipt_*)`.

---

## 9. Tvar dat pro uložení vydané účtenky (pro session Schéma, `35`)

**Co musí kopie zachovat:**

- **Z tržby (neměnné, neukládat znovu):** číslo, datum, položky, částky, rozpad platby, EIČ/EJ/`id_pokl`, vazba storna, prostředí.
- **Měnitelné vstupy (snímek):**
  - údaje prodejce (`prodejce` je jeden přepisovatelný řádek);
  - popis sortimentu (zadaný při vydání);
  - volba EIČ (nastavení);
  - verze formátu.
- **Záměrně aktuální, ne ze snímku:** stav EET a POK [U2]. Kopie po doplnění POK ho ukáže.

**Tabulka `vydana_uctenka`** (append-only, jako `polozka`):

| Sloupec | Typ, omezení | Důvod |
|---|---|---|
| `id` | `INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT` | export, záloha (`16` 4.2) |
| `trzba_id` | `INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE` | roční mazání jde kaskádou |
| `poradi` | `INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999)`, `UNIQUE (trzba_id, poradi)` | 1 = originál, > 1 = „KOPIE“; UNIQUE chytí souběh dvou vydání |
| `kanal` | `TEXT AS KanalUctenky NOT NULL CHECK (kanal IN ('DISPLEJ','PDF','TISK'))` | `06` 12.1. `TISK` už teď (v1 nezmrazená); `EMAIL` až v1.x (SMTP) |
| `cas` | `INTEGER NOT NULL` | s od epochy |
| `verze_formatu` | `INTEGER NOT NULL CHECK (verze_formatu >= 1)` | budoucí změna rozvržení: kopie podle verze originálu |
| `jmeno`, `adresa` | `TEXT`, `length 1..200` | snímek prodejce, jen originál |
| `ico` | `TEXT`, jako `prodejce.ico` | snímek |
| `provozovna`, `text_paticka` | `TEXT`, `length ≤ 200` | snímek |
| `popis_sortimentu` | `TEXT CHECK (… IS NULL OR length BETWEEN 1 AND 100)` | jen originál a jen tržba bez položek |
| `zobrazit_eic` | `INTEGER CHECK (… IN (0,1))` | snímek volby |

**Pravidla (CHECK / triggery):**

- **Snímek nese jen originál:** `CHECK ((poradi = 1) = (jmeno IS NOT NULL AND adresa IS NOT NULL AND zobrazit_eic IS NOT NULL))` a u `poradi > 1` jsou všechny sloupce snímku `NULL`. Kopie čte snímek z řádku `poradi = 1`, zdroj je jeden.
- **Souvislé pořadí:** trigger `BEFORE INSERT` `RAISE` vyvolá, když `new.poradi IS NOT (SELECT coalesce(max(poradi), 0) + 1 FROM vydana_uctenka WHERE trzba_id = new.trzba_id)`. Tím je zaručeno, že originál existuje dřív než kopie. Podmínka je fail-closed (`16` 4.2 N1).
- **Neměnnost:** `BEFORE UPDATE` → `RAISE`. `BEFORE DELETE` při existující tržbě → `RAISE`, takže maže jen kaskáda (vzor `polozka_nemazat`).
- **Neukládá se:** e-mail zákazníka (`06` 9), PDF ani text účtenky, IBAN, stav EET.
- Záloha a obnova: tabulka je součástí DB. Obnova = nedůvěryhodný vstup (`16` 6.6.2), délkové CHECKy chrání renderer.
- Export: CSV smí přidat „počet vydání“ k tržbě (nepovinné, `35`).

**Rozhraní (port v `core.uctenka`, implementace nad DB = `35`):**

```kotlin
enum class KanalUctenky(override val kod: String) : KodDb { DISPLEJ("DISPLEJ"), PDF("PDF"), TISK("TISK") }
class StavVydani(val pocet: Int, val original: SnimekUctenky?)        // original = null ⇔ pocet = 0
sealed interface VysledekUctenky<out T> {
    data class Ok<T>(val hodnota: T) : VysledekUctenky<T>
    data object TrzbaNeexistuje : VysledekUctenky<Nothing>
    data object Soubeh : VysledekUctenky<Nothing>                       // UNIQUE/trigger pořadí → UI zopakuje
    data class DbNedostupna(val zdravi: ZdraviDb) : VysledekUctenky<Nothing>
    data class Chyba(val typ: String) : VysledekUctenky<Nothing>
}
interface EvidenceUctenek {
    suspend fun podklad(trzba: TrzbaId): VysledekUctenky<Pair<DokladUctenky, List<PolozkaUctenky>>>
    suspend fun stav(trzba: TrzbaId): VysledekUctenky<StavVydani>
    suspend fun zaznamenej(trzba: TrzbaId, poradi: Int, kanal: KanalUctenky, cas: Long, snimek: SnimekUctenky?): VysledekUctenky<Unit>
}
interface UctenkyService {                                              // core, nad portem
    suspend fun pripravit(trzba: TrzbaId): VysledekUctenky<NahledVydani>   // jeKopie, potrebaPopisu, navrhPopisu (prodejce.vychozi_popis)
    suspend fun vydej(trzba: TrzbaId, kanal: KanalUctenky, popisSortimentu: String?, texty: TextyUctenky): VysledekUctenky<Uctenka>
}
```

**`vydej`** (jedna zápisová transakce přes `brana.operace`):

1. Přečíst `stav`.
2. `pocet = 0` → snímek z aktuálního `prodejce`, z `popisSortimentu` (validace jako název položky, `ValidaceProdeje`) a z nastavení `uctenka.eic`. Jinak snímek originálu; parametr `popisSortimentu` se ignoruje.
3. `zaznamenej(poradi = pocet + 1)`. Záznam vznikne **před** výstupem [U7]. Selhání kanálu (PDF, tisk) neruší záznam, další vydání bude „KOPIE“. Pád mezi záznamem a výstupem tak nezpůsobí dva originály.
4. Po commitu: `podklad` → `SestaveniUctenky.sestav`.

---

## 10. Testy

| Sada | Kde | Obsah |
|---|---|---|
| `IbanTest`, `CisloUctuTest` | core common (JVM + iOS) | vektory ČNB oběma směry; mezery, NBSP, malá písmena; každá `ChybaUctu`; `VNITRNI_MOD11`; mod 11 na hranách (předčíslí 0, číslo s 2 číslicemi); `toString` bez čísla |
| `SpaydTest` | core common | referenční řetězec specifikace (`ACC:CZ9106000000000000000123*AM:450.00*CC:CZK*MSG:PLATBA ZA ZBOZI*X-VS:1234567890`); `AM` 1, 100, 999 999 999, chyby 0 / −1 / 10⁹; VS 9 a 11 číslic; MSG: tabulka všech CZ/SK znaků v obou velikostech, `*`/`%`/`:` → mezera, ořez 60 po normalizaci, prázdná → bez klíče, idempotence; PLAYGROUND předpona; vlastnost „výstup jen v alfanumerické sadě“ (náhodné vstupy, pevné semínko) |
| `QrKoderTest` | core common | zlaté matice ze segno (kap. 5.3), vynucené masky i automatická, bity formátu a verze, RS příklad z normy, `PrilisDlouhe` |
| `UctenkaTextTest` | core common | snímky textu 32 a 48 znaků: hotově s položkami; jen částkou s popisem; bez popisu → chyba; QR; kombinace; zaokrouhlení; spropitné; storno s vazbou, bez vazby i bez položek; kopie; PLAYGROUND; CEKA / POTVRZENA / ODMITNUTA; EIČ zapnuto i vypnuto; dlouhý název (100 znaků) a slovo delší než řádek; maximální částka `99 999 999,99`; záporné částky |
| `RozvrzeniTest`, `FormatUctenkyTest` | core common | pravidla kap. 7 s měřidlem s různou šířkou znaků; datum přes přechod na letní čas a přelom roku; množství |
| `UctenkyServiceTest` | core JVM s fake `EvidenceUctenek` | originál → kopie; snímek z originálu po změně prodejce; ignorování popisu u kopie; `Soubeh`; selhání kanálu po záznamu |
| `TextyUctenkyZdrojeTest` | shared common | všechny klíče `receipt_*` existují a nejsou prázdné |
| `PdfUctenkyIosTest` | iOS simulátor | `%PDF-` hlavička, 1 stránka (`CGPDFDocument`), šířka 227 b, výška roste s počtem položek, úklid > 24 h |
| `PdfUctenkyAndroidTest` | emulátor API 31 (instrumentovaný; `PdfDocument` na hostu nejde) | totéž; `FileProvider` sdílí jen `uctenky/` |
| `generuj_vektory.py --kontrola` | lokálně (`.venv`) | shoda generovaných vektorů se souborem v repu |

Ruční (`09`): naskenovat QR v aplikacích 2–3 bank (Air Bank, ČSOB, Fio – co je po ruce): správné částka, VS a zpráva; v PLAYGROUNDU vidět `TEST`. PDF otevřít v Gmailu a v Souborech (iOS).

---

## 11. Bezpečnost a soukromí (pro bezpecaka)

- PDF obsahuje údaje prodávajícího (u FO adresu, volitelně EIČ = RČ) → jen cache, úklid 24 h, `FileProvider` jen `uctenky/`, iOS `Complete`.
- IBAN, EIČ ani obsah účtenky nejdou do logu (`toString`, `13` bod 11). SPAYD řetězec se neloguje.
- Nová **dev** závislost `segno` (jen `tools/`, pin + hash). Žádná nová runtime závislost (varianta A). Licence Nayuki MIT → `NOTICE`, hlavička souborů.
- Snímek ve `vydana_uctenka` je kopie dat, která už jsou v `prodejce`. Záloha se nemění, upozornění k záloze (`06` 5.7) už EIČ a adresu zmiňuje.

---

## 12. Rozhodnutí k potvrzení autorem

| # | Rozhodnutí (doporučeno) |
|---|---|
| R-A | Náležitosti podle ZOS § 16, na účtence POK, nebo text o čekání; žádné FIK, BKP ani PKP (kap. 6.3, potvrdila řídicí session) |
| U1 | QR kodér = vlastní port Nayuki (5.1 A) – viz [Q1] |
| U2 | Kopie = snímek originálu, ale **aktuální** stav EET a POK |
| U3 | PLAYGROUND: „NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ“ nahoře i dole (text, PDF i displej) |
| U4 | SPAYD bez `RN` (jméno FO je osobní údaj, RN nepodporují všechny banky a QR by bylo větší); vrátit se k tomu, až by si stěžovali zákazníci |
| U5 | V1 jen CZ IBAN (platba v CZK, tuzemský převod); zúžit CHECK `prodejce.iban` |
| U6 | `rezervujQr` odmítne QR část > 9 999 999,99 Kč (`ChybaVstupu.CastkaQrMimoRozsah`) dřív, než spotřebuje číslo |
| U7 | Vydání se zapisuje před výstupem; „Zobrazit“ je také vydání (`06` 12.1 kanál displej) |
| U8 | Popisky účtenky jsou v Compose resources (`13` bod 9) a do `core` jdou jako `TextyUctenky`. Snímkové testy `core` používají testovací české texty |
| U9 | `qr_zprava` se ukládá normalizovaná; MSG v alfanumerické sadě, bez `: $ %` |

---

## 13. Otevřené otázky na autora (dialogem přes řídicí session)

- **Q1 – Generátor QR matice?**
  - (A) vlastní port Nayuki, bez závislosti, ověřený proti segno (Recommended);
  - (B) `qrose-encoder-matrix` jako runtime závislost;
  - (C) platformní generátory (obrázek, Android ZXing).
- **Q2 – EIČ na účtence?** U fyzické osoby je EIČ = CZ + rodné číslo.
  - (A) volba v nastavení, výchozí vypnuto (Recommended);
  - (B) nikdy;
  - (C) volba, výchozí zapnuto.
- **Q3 – Text EET u tržby, kterou FS odmítl (`ODMITNUTA`)?**
  - (A) „EET: potvrzení bude doplněno“ (bez „evidováno“, nic nepravdivého) a v UI varování obsluze před vydáním (Recommended);
  - (B) stejný text jako `CEKA`;
  - (C) řádek EET vynechat.
- **Q4 – QR platba v PLAYGROUNDU (debug)?**
  - (A) platný QR s předponou `TEST ` v MSG a pruhem „neplaťte“ (Recommended);
  - (B) QR nezobrazovat, jen text;
  - (C) bez rozdílu proti produkci.
- **Q5 – Formát PDF?**
  - (A) proužek 80 mm s výškou podle obsahu (Recommended);
  - (B) A6;
  - (C) A4 s účtenkou nahoře.

---

## 14. Dopady na jiné dokumenty (po schválení, pro dokumentaristu)

| Dokument | Změna |
|---|---|
| `00` | řádek `34` v tabulce |
| `06` kap. 5.2, 7, 12.1 | text stavů EET (Q3), PLAYGROUND (U3), EIČ (Q2), kopie s aktuálním POK (U2), atributy `VydanaUctenka` podle kap. 9; poznámka „bez RN“ |
| `12` fáze 4 | řádky QR a Účtenka odkázat na `34`; rastr a tisk zůstávají odložené; nový řádek `tools/qr-verify` |
| `16` kap. 3.2, 4.3, 4.4 | balíčky `core.qr`, `core.uctenka`; CHECK `prodejce.iban` (U5); `vydana_uctenka` podle kap. 9 (zapíše `35`) |
| `25` kap. 5.1 | `CastkaQrMimoRozsah` (U6) |
| `17` kap. 8 | SPAYD: VS = `porad_cis`, QR jen > 0 a ≤ 9 999 999,99 Kč |
| `30` | sady z kap. 10, instrumentovaný PDF test, `generuj_vektory.py --kontrola` |
| `11` | příkaz pro `tools/qr-verify` (`.venv`) |
| `NOTICE` | Nayuki QR Code generator (MIT) |

**Postup:** oponent + kontrolor-eet (obsah účtenky, stavy EET) + bezpecak (kap. 11) v jednom kole → autor. Pak koder (sonnet; kodér QR a `Iban` bez snižování modelu, je to kritická logika), tester, review diffu.
