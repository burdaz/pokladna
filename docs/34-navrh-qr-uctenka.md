# 34 – Návrh: QR platba (SPAYD) a účtenka (fáze 4, `feat/qr-uctenka`)

**Stav: v2.2, 15. 12. 2026 – implementováno ve větvích `feat/qr-uctenka` (#73) a `feat/qr-okamzita` (#75, `PT:IP`, kap. 4.5).** Zapracovává review návrhu (kap. 15), připomínky [35] (kap. 9.2) a review kódu (kap. 16). Rozhodnutí U24 učinil autor. Rozhodnutí U1–U23 zvolila řídicí session podle doporučených variant a čekají na potvrzení autorem (kap. 12).

**Zadání:** `12` fáze 4 (QR platba, Účtenka na žádost); `06` kap. 4.1 (F-03, F-07), 5.2, 5.3, 6, 7, 9, 12.1.

**Návaznost:** uložení vydané účtenky (`vydana_uctenka`) dělá session „Schéma, uzávěrka, export“ (`35`); požadavky na ni jsou v kap. 9.2.

**Vazby:** `16` kap. 3.2, 4.3, 4.4, 13 (O1); `25` kap. 5.1–5.5; `26` D1; `17` kap. 8; `04` kap. 3.6; `03` kap. 3.5; `13` bod 9 a 11; rešerše badatele z 15. 12. 2026.

**Značení:**
- **[U n]** rozhodnutí k potvrzení (kap. 12);
- **[Q n]** otázka na autora (kap. 13);
- **[35]** požadavek na session Schéma;
- **[D]** drobnost.

Návrh obsahuje jen signatury, pravidla a testy, žádný produkční kód. Navržené změny ostatních dokumentů jsou v kap. 14.

---

## 0. Shrnutí a rozsah

- **SPAYD** (`core.qr`) je čistá funkce `IBAN + částka + VS (= porad_cis) + MSG`, standardně s požadavkem na okamžitou platbu `PT:IP` (kap. 4.5, U24). Po normalizaci je řetězec vždy v **alfanumerické sadě QR**, takže escapování není potřeba. Nepoužíváme RN ani CRC32.
- **Bankovní účet** (`core.konfigurace.Iban`): vstup „IBAN nebo číslo účtu“, kontrola mod 97 a mod 11. V1 přijímá jen CZ IBAN. Každé čtení `prodejce.iban` jde přes `Iban.parsuj`.
- **QR kodér:** vlastní port Nayuki (MIT), **jen alfanumerický režim**, ECC M. Ověřuje se zlatými vektory ze `segno` (dev nástroj mimo Gradle a CI).
- **Účtenka** (`core.uctenka`): strukturované řádky nezávislé na šířce a jedno rozvržení s měřidlem šířky textu pro text 32/48 znaků, PDF i budoucí rastr.
  - Kopie vychází z **aktuálních** údajů prodejce a nastavení [U2, Q7]. Neměnný je jen popis sortimentu zadaný při prvním vydání.
  - „KOPIE“ určují jen dřívější vydání PDF, TISK nebo EMAIL [U3, Q6].
- **PDF** (`shared.uctenka`): Android `PdfDocument`, iOS `UIGraphicsPDFRenderer`. Proužek 80 mm, soubor v cache `uctenky/`, sdílení přes FileKit.
- **Uložení:** jedna atomická metoda portu `zaznamenejVydani`. Session `35` ji provede v jedné transakci a záznam vznikne, jen když jde účtenku sestavit.

**Mimo rozsah:**
- rastr a tisk BLE (odloženo);
- QR na účtence (`06` kap. 7);
- DDL a dotazy `vydana_uctenka` (`35`);
- obrazovky prodeje a onboardingu (jen požadavky v kap. 14);
- SMTP;
- ověření platby v bance.

---

## 1. Výchozí stav

| Zjištění | Dopad |
|---|---|
| Tabulka `prodejce` existuje, chybí API pro uložení a limity délek | limity jsou v kap. 3.2; uložení za PINem s auditem dodá PR onboardingu [U13] |
| `trzba` nese EIČ, EJ, `id_pokl`, rozpad platby, `stav_eet`, `pok`, `puvodni_porad_cis` a `prostredi` | údaje EET a prostředí na účtenku se berou z tržby, nikdy z typu buildu |
| Doplněk je syntetická poslední položka se jménem z `ValidaceProdeje.ZAOKROUHLENI`/`SPROPITNE` | jedna konstanta pro `core`, viz [U10] |
| `kotlinx-datetime` v projektu není, je `PragueTime` (`eet`) | datum se skládá z `PragueTime.format` [D] |
| `rezervujQr` povolí až 9 999 999 999 hal., SPAYD unese nejvýš 999 999 999 hal. | [U6] |
| FileKit sdílí jen `cache/export-logu/` | přidat `uctenky/` |
| `13` bod 9: texty patří do Compose resources | popisky jdou do `core` jako `TextyUctenky` [U8] |

---

## 2. Balíčky a soubory

| Kde | Soubory |
|---|---|
| `core.konfigurace` | `Iban.kt` |
| `core.qr` | `Spayd.kt`, `QrPlatba.kt`, `QrKoder.kt` + `ReedSolomon.kt` (port, hlavička MIT), `QrMatice.kt` |
| `core.uctenka` | `Uctenka.kt`, `SestaveniUctenky.kt`, `Rozvrzeni.kt`, `TextovaUctenka.kt`, `FormatUctenky.kt`, `TextyUctenky.kt`, `EvidenceUctenek.kt` (port), `UctenkyService.kt` |
| `core/commonTest` | `EvidenceUctenekKontrakt` (abstraktní sada pro fake i `35`), `QrZlateVektory.kt` (generovaný) |
| `shared.uctenka` | `PdfUctenky.kt` + `.android.kt` / `.ios.kt`, `UctenkaNahled.kt`, `QrObrazek.kt`, `TextyUctenkyZdroje.kt` |
| `tools/qr-verify/` | `generuj_vektory.py`, `requirements.txt` |
| kořen | `NOTICE` (Nayuki, MIT) |

**`toString()` bez citlivých hodnot** (IBAN, EIČ, adresa, SPAYD, obsah účtenky) mají `Iban`, `PlatbaQr`, `VysledekSpayd.Ok`, `HotovaQrPlatba`, `Uctenka`, `Vydani`, `DokladUctenky` a `ProdejceUctenky`. Hlídá to test [U16]. Do logu jde jen `trzba.id` a `porad_cis`.

---

## 3. Bankovní účet a prodejce

### 3.1 `Iban`

```kotlin
class Iban private constructor(val hodnota: String) {        // "CZ6508000000192000145399"
    fun ceskeCislo(): String                                  // "19-2000145399/0800"
    fun formatovany(): String                                 // "CZ65 0800 0000 1920 0014 5399"
    override fun toString() = "Iban(CZ…)"
    companion object { fun parsuj(vstup: String): VysledekUctu }
}
sealed interface VysledekUctu {
    class Ok(val iban: Iban, val zdroj: ZdrojUctu, val varovani: Set<VarovaniUctu>) : VysledekUctu
    data class Chyba(val chyba: ChybaUctu) : VysledekUctu
}
enum class ChybaUctu { PRAZDNY, NEZNAMY_FORMAT, NENI_CZ, IBAN_DELKA, IBAN_KONTROLNI_SOUCET,
    PREDCISLI_KONTROLNI_SOUCET, CISLO_KONTROLNI_SOUCET, CISLO_MALO_CISLIC }
enum class VarovaniUctu { VNITRNI_MOD11 }
```

1. Odstranit bílé znaky (i NBSP) a převést na velká písmena.
2. **IBAN:** dvě písmena na začátku.
   - Jiná země než `CZ` → `NENI_CZ` [U5].
   - Délka ≠ 24 → chyba.
   - Mod 97 podle ISO 13616 po blocích, bez `BigInteger`.
   - Neprojde-li vnitřní mod 11, je to jen varování.
3. **Číslo účtu:** `^(?:(\d{1,6})-)?(\d{2,10})/(\d{4})$`.
   - Mod 11: předčíslí doplněné na 6 číslic s vahami 10,5,8,4,2,1; číslo doplněné na 10 číslic s vahami 6,3,7,9,10,5,8,4,2,1.
   - Aspoň dvě nenulové číslice **[ověřit ve vyhlášce ČNB 169/2011]**.
   - Kód banky se kontroluje jen jako 4 číslice.
4. **IBAN z čísla:** `CZ` + `kk` + banka + předčíslí(6) + číslo(10).

**Vektory ČNB:** `19-2000145399/0800` ↔ `CZ6508000000192000145399`, `178124-4159/0710` ↔ `CZ6907101781240000004159`.

### 3.2 Limity údajů prodejce (jediná tabulka) [U12]

Stejné limity platí pro CHECK v `prodejce` [35] i pro validaci v API, které prodejce ukládá (onboarding). Všechny texty jsou po ořezu okrajů a bez řídicích znaků a znaků Unicode Cf (jako `ValidaceProdeje`).

| Pole | Limit |
|---|---|
| `jmeno` | 1–100 |
| `adresa` | 1–200 |
| `provozovna` | NULL nebo 1–100 |
| `text_paticka` | NULL nebo 1–200 |
| `vychozi_popis` | NULL nebo 1–100 (jako název položky) |
| `ico` | NULL nebo 8 číslic |
| `iban` | `length(iban) = 24 AND substr(iban, 1, 2) = 'CZ' AND substr(iban, 3) NOT GLOB '*[^0-9]*'` ([35] P6) |
| `qr_zprava` | NULL nebo 1–60, už normalizovaná (kap. 4.3) |

---

## 4. SPAYD (`core.qr`)

### 4.1 Rozhraní

```kotlin
class PlatbaQr(val iban: Iban, val castka: Halere, val vs: String, val zprava: String?, val prostredi: EetEnvironment,
               val okamzita: Boolean = true)                                   // PT:IP (kap. 4.5)
sealed interface VysledekSpayd { class Ok(val text: String) : VysledekSpayd; data class Chyba(val chyba: ChybaSpayd) : VysledekSpayd }
enum class ChybaSpayd { CASTKA_NEKLADNA, CASTKA_NAD_LIMIT, VS_FORMAT }
object Spayd {
    const val MAX_CASTKA_HAL = 999_999_999L
    fun sestav(p: PlatbaQr): VysledekSpayd
    fun normalizujZpravu(vstup: String?): String?
}
```

### 4.2 Sestavení

Tvar je `SPD*1.0*ACC:<IBAN>*AM:<částka>*CC:CZK[*PT:IP][*MSG:<zpráva>]*X-VS:<vs>`, pevné pořadí a na konci žádná `*`. `PT:IP` stojí před `MSG` jako v oficiálním příkladu ČBA 5.2.2.

- **`AM`:** 1–999 999 999 hal., formát `"%d.%02d"`.
- **`X-VS`:** `^[0-9]{10}$`.
- **`prostredi`:** vždy z DB (`PokladnaCore.prostredi`), nikdy z typu buildu.
- **Obranná kontrola výstupu:**
  - jen alfanumerická sada QR;
  - hodnoty bez `*` a `%`;
  - porušení vrátí `Chyba`.
  - Výjimka ani hláška nesmí obsahovat SPAYD ani IBAN (test).

### 4.3 Normalizace MSG

1. **Předpona:** v PLAYGROUNDU se před zprávu přidá `TEST ` (prázdná zpráva → `TEST`) [U11]. Přidává se **před** ořezem [N1].
2. **Diakritika:** pevná tabulka CZ/SK (`á ä→A, č→C, ď→D, é ě→E, í→I, ĺ ľ→L, ň→N, ó ô ö→O, ŕ ř→R, š→S, ť→T, ú ů ü→U, ý→Y, ž→Z` + velká písmena), pak `uppercaseChar()`.
3. **Povolené znaky:** `A-Z 0-9 mezera + - . /`; ostatní znaky se nahradí mezerou.
4. **Úprava:** sloučit mezery, ořezat okraje a oříznout na 60 znaků.
5. **Kontrola:** výsledek se znovu zkontroluje; prázdný → `null` (MSG se vynechá).

Do `prodejce.qr_zprava` se ukládá normalizovaná zpráva **bez** předpony.

### 4.4 Fasáda pro UI

```kotlin
sealed interface VysledekQrPlatby {
    class Ok(val spayd: String, val matice: QrMatice, val castka: Halere, val vs: String, val ucet: String) : VysledekQrPlatby
    data object UcetNenastaven : VysledekQrPlatby
    data object UcetNeplatny : VysledekQrPlatby                 // prodejce.iban neprojde Iban.parsuj
    data class Spayd(val chyba: ChybaSpayd) : VysledekQrPlatby
    data object Kodovani : VysledekQrPlatby
}
object QrPlatba {
    fun overPredRezervaci(ibanText: String?, castkaQr: Halere): VysledekQrPlatby?    // null = lze rezervovat
    fun sestav(ibanText: String?, rezervace: RezervaceQr, zprava: String?, prostredi: EetEnvironment,
               okamzitaPlatba: Boolean = true): VysledekQrPlatby                // PT:IP (kap. 4.5)
}
object NastaveniQr {                                                              // klíč tabulky nastaveni
    const val KLIC_OKAMZITA = "qr.okamzita"
    fun okamzita(hodnota: String?): Boolean      // null a cokoli kromě "0" = zapnuto
    fun hodnota(zapnuto: Boolean): String        // zápis "1" / "0"
}
```

- **Pořadí volání:** `overPredRezervaci` → `rezervujQr` → `sestav` z rezervace. Když `sestav` selže, následuje `zrusQr`.
- **[U6]** `rezervujQr` dostane kontrolu `castkaQr ≤ 999 999 999` (`ChybaVstupu.CastkaQrMimoRozsah`).
- **Text pod QR** (částka, VS a `ceskeCislo()`) se bere z téže instance `Iban` a `RezervaceQr` jako SPAYD. Test ověří shodu s hodnotami rozparsovanými zpět ze SPAYD [U16].
- **Zobrazení:**
  - černé na bílém, tichá zóna 4 moduly;
  - v PLAYGROUNDU pruh „Testovací prostředí – neplaťte“.
- **[U13]** QR v UI se zapne až s PR, které ukládá prodejce za PINem a zapisuje audit `ZMENA_PRODEJCE` (účet maskovaně, poslední 4 číslice).

### 4.5 Okamžitá platba `PT:IP` [U24]

**Zjištění (badatel, 15. 12. 2026, primární zdroj):**

- **Specifikace:** ČBA „Formát pro sdílení platebních údajů v rámci tuzemského platebního styku v CZK prostřednictvím QR kódů“ v1.2 (vydání 1. 6. 2021, účinnost 1. 1. 2022; https://qr-platba.cz/wp-content/uploads/1645-standard-qr-v1-2-cerven-2021.pdf, s. 6, 10, 15, 17; shodně https://qr-platba.cz/pro-vyvojare/specifikace-formatu/).
- **Pole:** klíč `PT` je nepovinný, má nejvýš 3 znaky, jediná popsaná hodnota je `IP`: „požadavek na provedení příkazu k úhradě formou okamžité platby, pokud je to v dané bance možné“. Oficiální příklad 5.2.2 ho řadí před `MSG`.
- **Podpora bank není zaručená:** tabulka 3 specifikace (atributy, které zpracují všechny banky) obsahuje jen ACC, ALT-ACC, AM, CC, DT, MSG, X-VS, X-SS a X-KS, `PT` mezi nimi není. Podporu u ČS, KB, ČSOB, Air Bank, Fio, Raiffeisenbank, mBank ani Moneta se dohledat nepodařilo.
- **Neznámé atributy:** specifikace výslovně nežádá, aby přijímač neznámé klíče ignoroval. Případ, kdy by banka QR s `PT:IP` odmítla, se nenašel, to ale není důkaz, že k tomu nedochází.
- **Poplatky:** podle ČNB banky za okamžité platby v CZK většinou neúčtují nic. Nařízení EU 2024/886 o cenové paritě se týká eurových okamžitých plateb.

**Rozhodnutí autora:** přepínač, výchozí **zapnuto** (`PlatbaQr.okamzita`, `QrPlatba.sestav(okamzitaPlatba)`, klíč `qr.okamzita`). Hodnotu z `nastaveni` čte a předává volající. Veřejné API pro čtení a zápis nastavení (`PokladnaCore`) a UI přepínače přijdou s Nastavením (kap. 14).

**Ruční test před ostrým provozem (kap. 10):** sken QR ve 2–3 bankovních aplikacích ověří i to, že banky pole `PT:IP` snesou, tedy že QR načtou a nabídnou okamžitou nebo běžnou platbu. Pokud některá větší banka QR s `PT:IP` odmítne, výchozí hodnota se přepne na vypnuto.
*Výsledek (19. 12. 2026):* ověřeno ručně v **jedné** bance (název autor neuvedl): správný účet, částka, VS, nabídnutá okamžitá platba. Pro vlastní provoz autora to stačilo (rozhodnutí 19. 12. 2026, QR v PRODUKCI zapnuté); další banky (2–3 celkem) jsou doporučeny před veřejným releasem.

---

## 5. QR kodér (`core.qr.QrKoder`) [U1, Q1]

```kotlin
class QrMatice internal constructor(val verze: Int, val maska: Int, private val moduly: BooleanArray) {
    val velikost: Int; operator fun get(x: Int, y: Int): Boolean
}
sealed interface VysledekQr { class Ok(val matice: QrMatice) : VysledekQr; data object PrilisDlouhe : VysledekQr; data object NepodporovanyZnak : VysledekQr }
object QrKoder {
    fun koduj(text: String): VysledekQr                                       // ECC M, alfanumerický režim
    internal fun koduj(text: String, korekce: UrovenKorekce, verze: Int?, maska: Int?): VysledekQr   // testy
}
```

- **Parametry kódování:**
  - port Nayuki bez číselného, bajtového a Kanji režimu, bez ECI;
  - jeden segment, `boostEcl = false`;
  - verze 1–40, maska podle penalizace z normy;
  - znak mimo 45 alfanumerických → `NepodporovanyZnak`.
- **Typická velikost:** SPAYD ~80 znaků → verze 4; nejvýš ~141 znaků → verze 6. S `PT:IP` (+6 znaků) přejde typická platba se zprávou kolem 20 znaků z verze 4 do verze 5 (moduly na displeji o něco menší); maximum 144 znaků zůstává ve verzi 6-M (kapacita 154).
- **Varianty:**
  - A: port, doporučeno;
  - B: `qrose-encoder-matrix` – runtime závislost;
  - C: platformní generátory – vracejí obrázek, ne matici; Android by potřeboval ZXing.
- **Licence:** hlavička MIT v portovaných souborech a `NOTICE`. Text licence v aplikaci → kap. 14.

### Ověření

- **Orákulum:** `tools/qr-verify/generuj_vektory.py` (segno), mimo Gradle a CI [U14].
  - `requirements.txt`: `segno==1.6.6 --hash=sha256:…` (hash doplní koder z PyPI).
  - Instalace `.venv/bin/pip install --require-hashes --only-binary :all: -r tools/qr-verify/requirements.txt`.
  - Renovate smí segno povýšit jen po úspěšném `--kontrola`.
- **Vektory:** pakované (hex), v `QrZlateVektory.kt`.
  - Plná mřížka masek 0–7 jen pro verze 1, 7 a 40 s ECC M.
  - Verze 2–6, 10 a 27 s automatickou maskou.
  - 20 reálných SPAYD.
  - Vstupy dohromady obsahují všech 45 alfanumerických znaků na různých pozicích.
- **Doplňkové testy:**
  - Reed–Solomon na příkladu z ISO/IEC 18004 (1-M „01234567“);
  - bity formátu a verze;
  - hranice kapacity;
  - `NepodporovanyZnak`.
- **Bez další závislosti:** ZXing ani dekódovací round-trip nepřidáváme. Povinný je **ruční sken** v aplikacích bank (kap. 10).

---

## 6. Model účtenky (`core.uctenka`)

### 6.1 Vstup (z portu) a výstup

```kotlin
class DokladUctenky(                                   // EET údaje z posledního článku řetězce nápravy (kap. 9.2)
    val trzbaId: TrzbaId, val typ: TypTrzby, val prostredi: EetEnvironment,
    val poradCis: String, val datTrzby: Long, val celkem: Halere, val hotove: Halere, val qr: Halere,
    val eicPopl: String, val idJednotky: Int, val idPokl: String,
    val stavEet: StavEet, val pok: String?, val puvodniPoradCis: String?, val vsPlatby: String?,
)
class ProdejceUctenky(val jmeno: String, val ico: String?, val adresa: String, val provozovna: String?, val paticka: String?)
class Vydani(val poradi: Int, val jeKopie: Boolean, val doklad: DokladUctenky, val polozky: List<PolozkaUctenky>,
             val prodejce: ProdejceUctenky, val popisSortimentu: String?, val zobrazitEic: Boolean)
class Uctenka(val radky: List<Radek>)
sealed interface Radek {   // Nadpis, Text(zarovnani, tucne), Hodnota(popis, hodnota, tucne), Polozka(nazev, detail?, castka),
                           // Kod(popis, kod – lámat po '-'), Upozorneni(text), Oddelovac
}
object SestaveniUctenky { fun sestav(v: Vydani, t: TextyUctenky): Uctenka }   // totální: předpoklady hlídá port (kap. 9.2)
```

### 6.2 Obsah a pořadí

| # | Řádek | Pravidlo |
|---|---|---|
| 1 | `Upozorneni` „NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ“ | `prostredi = PLAYGROUND`, nahoře i dole [U4] |
| 2 | `Upozorneni` „KOPIE“ | `jeKopie` |
| 3 | jméno, „IČO … · Neplátce DPH“, adresa, provozovna | **aktuální** prodejce [U2] |
| 4 | „STORNO dokladu č. X“ / „STORNO – vrácení“ | `typ = STORNO`, X = `puvodni_porad_cis` |
| 5 | `Hodnota("Doklad č. …", "d. m. rrrr hh:mm")` | `porad_cis`, `dat_trzby` v Europe/Prague |
| 6 | položky; syntetická poslední položka → `Hodnota` | název podle konstanty [U10] |
| 6′ | bez položek: `Polozka(popisSortimentu, null, celkem)` | storno bez položek má výchozí popis „Vrácení k dokladu č. X“, bez vazby „Vrácení“ [U9] |
| 7 | `CELKEM` | `celk_trzba` |
| 8 | platba: „Zaplaceno hotově“ / „převodem (QR)“ / dva řádky; storno „Vráceno …“ | **aktuální** rozpad tržby, i opravený [U2] |
| 8′ | „Platba QR, VS P“ | jen když `vsPlatby ≠ null` (QR po restartu řady, `QR_PO_RESTARTU`) |
| 9 | EET | `POTVRZENA` → `Kod("EET POK", pok)`; `CEKA` a `ODMITNUTA` → „EET: čeká na potvrzení“. Text „evidováno“ se nepoužije [U7] |
| 10 | „EJ … · pokladna …“ | z tržby; EIČ se netiskne nikdy (kap. 9.3) |
| 11 | `Oddelovac` + vlastní text na konci + `Oddelovac` | aktuální vzhled z Nastavení › Účtenka (`51` kap. 5); do prvního uložení záložně `text_paticka` aktuálního prodejce jako jeden odstavec. Upozornění PLAYGROUND / ZKUŠEBNÍ VÝTISK jsou vždy první a poslední řádek |

**Formáty:**
- částka `1 234,50` (hodnotu renderer nezalomí);
- množství `1`, `1,5`, `0,25`;
- datum přeskládané z `PragueTime.format`.

**[R-A] Náležitosti:** podle ZOS § 16 musí účtenka obsahovat datum, označení zboží, cenu a údaje o prodávajícím včetně IČO (citace `51` kap. 2; ve formuláři údajů prodejce je IČO povinné, `51` UV0). Znění od 1. 1. 2027 ověřit před ostrým provozem. FIK, BKP ani PKP nejsou (pojmy EET 1.0; `04` kap. 3.6, `03` kap. 3.5).

---

## 7. Rozvržení a text

```kotlin
fun interface MeridloTextu { fun sirka(text: String, styl: StylRadku): Float }
object Rozvrzeni { fun rozvrhni(u: Uctenka, sirka: Float, meridlo: MeridloTextu): List<RadekVystupu> }
object TextovaUctenka { fun vykresli(u: Uctenka, znaku: Int): String }       // 32 / 48
```

- **Text a nadpis:** zalamují se po slovech; slovo delší než řádek se zalomí natvrdo.
- **`Hodnota`:** popis i hodnota na jeden řádek, pokud se vejdou. Jinak jde hodnota vpravo na další řádek.
- **`Polozka`:** název přes celou šířku, `detail  castka` vpravo na posledním řádku názvu, nebo na dalším.
- **`Kod`:** zalamuje se jen za `-`.
- **`Oddelovac` a `Upozorneni`:** v textu `-` a `=`, v PDF čára a rámeček.

Ukázka (32 znaků, kopie, CEKA):

```
================================
             KOPIE
================================
       Včelařství Novák
   IČO 12345678 · Neplátce DPH
--------------------------------
Doklad č. 2710000123
                7. 1. 2027 14:32
--------------------------------
Med květový 500 g
             2 × 180,00   360,00
--------------------------------
CELKEM                 360,00 Kč
Zaplaceno hotově
--------------------------------
   EET: čeká na potvrzení
   EJ 181 · pokladna MOBIL-K7M3
```

---

## 8. PDF, náhled, sdílení (`shared.uctenka`)

```kotlin
interface PdfUctenky {
    /** Název souboru sestaví uvnitř z typovaných hodnot a ověří regexem. */
    suspend fun vytvor(u: Uctenka, poradCis: String, prostredi: EetEnvironment, poradi: Int): VysledekPdf   // Ok(cesta) | PrilisDlouha | Chyba
}
```

- **Stránka:** 80 mm = 227 b, okraje 8 b, písmo 9 b, nadpis 12 b [Q5]. Výška se vypočte z `Rozvrzeni` předem. Nad 14 400 b vrátí `PrilisDlouha` (jedna stránka, nedělíme) [U15]; 200 položek se vejde.
- **Měření textu:** Android `Paint.measureText` + `Typeface.DEFAULT`, iOS `sizeWithAttributes` + systémové písmo.
- **Název souboru:** `^uctenka(-test)?-[0-9]{10}(-kopie(-[0-9]{1,4})?)?\.pdf$`. Přípona podle `jeKopie` (U3), ne podle pořadí: originál bez přípony, kopie `-kopie-<poradi>`, nouzové vydání `-kopie`. V PLAYGROUNDU `uctenka-test-…`, na iOS v metadatech název „Účtenka TEST …“ (Android `PdfDocument` metadata neumí). Jiná metadata nejsou.
- **iOS ochrana `Complete`:** zamkne-li obsluha telefon během sdílení, cílová aplikace soubor nepřečte. Je to přijatelné, ověří se na zařízení.
- **Android:** `cacheDir/uctenky/`, `<cache-path name="uctenky" path="uctenky/"/>` v `filekit_file_paths.xml`.
- **iOS:** `NSTemporaryDirectory()/uctenky`.
  - Adresář se zakládá s `NSFileProtectionComplete`.
  - PDF vzniká přes `UIGraphicsPDFRenderer.pdfData` a zapisuje se `writeToFile` s `NSDataWritingFileProtectionComplete | NSDataWritingAtomic`.
  - Test ověří atribut ochrany.
- **Úklid:** při každém `vytvor` a při startu se smažou soubory starší 24 h (vzor exportu logu).
- **Zálohy:** samotné `allowBackup=false` nestačí. `dataExtractionRules` přidá PR 7 (kap. 14).
- **Sdílení a náhled:**
  - sdílení přes `FileKit.shareFile`; e-mail zákazníka se nikde neukládá;
  - náhled `UctenkaNahled` vykresluje řádky přímo v Compose, obsah je stejný jako v PDF.

---

## 9. Vydání a uložení

### 9.1 `UctenkyService` (`core`)

```kotlin
interface UctenkyService {
    suspend fun pripravit(trzba: TrzbaId): VysledekUctenky<NahledVydani>     // jeKopie, potrebaPopisu, navrhPopisu; jen čtení
    suspend fun vydej(trzba: TrzbaId, kanal: KanalUctenky, popisSortimentu: String?, texty: TextyUctenky): VysledekUctenky<VydanaUctenka>
}
class VydanaUctenka(val uctenka: Uctenka, val poradi: Int?, val zaznamenano: Boolean)   // false = nouzové vydání (S6)
```

**`vydej`:**

1. `popisSortimentu` se ořeže a zkontroluje stejně jako název položky (`ValidaceProdeje`, včetně znaků Cf). Neprojde-li → `NeplatnyPopis`.
2. `evidence.zaznamenejVydani(trzba, kanal, ted, popis)`. Port v jedné transakci ověří předpoklady, zapíše záznam a vrátí `Vydani`.
3. `SestaveniUctenky.sestav(vydani, texty)` je totální.

**Co `vydej` nedělá:** nevolá `predProdejem`, neřeší blokace řady ani hlídání času. Vydání účtenky nic neeviduje.

**Nouzové vydání [U17]:** když `zaznamenejVydani` vrátí `DbNedostupna` nebo `Chyba` a `nacti` uspěje, vydá se účtenka s označením **„KOPIE“** bez záznamu (`zaznamenano = false`). UI zobrazí varování „Vydání se nepodařilo zaznamenat“ bez údajů. Do logu jde jen typ chyby a `trzba.id`.

### 9.2 Požadavky na [35] (tuto část předat řídicí session)

**Tabulka `vydana_uctenka`** (append-only):

| Sloupec | Typ, omezení |
|---|---|
| `id` | `INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT` |
| `trzba_id` | `INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE`; u řetězce nápravy (`26` D1) **kořen** řetězce |
| `poradi` | `INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999)`, `UNIQUE (trzba_id, poradi)` |
| `kanal` | `TEXT AS KanalUctenky NOT NULL CHECK (kanal IN ('DISPLEJ','PDF','TISK','EMAIL'))` |
| `cas` | `INTEGER NOT NULL` |
| `popis_sortimentu` | `TEXT CHECK (popis_sortimentu IS NULL OR length(popis_sortimentu) BETWEEN 1 AND 100)` |

Snímek prodejce, `verze_formatu`, e-mail, PDF, text účtenky, IBAN ani stav EET se neukládají [U2].

**Triggery (vše `BEFORE … RAISE(ABORT)`, fail-closed podle `16` 4.2):**

- **Souvislé pořadí:** `new.poradi IS NOT coalesce(max(poradi), 0) + 1` pro tutéž tržbu → `RAISE`.
- **Popis jen v prvním záznamu:** `poradi > 1 AND popis_sortimentu IS NOT NULL` → `RAISE`.
- **Popis u tržby bez položek:** `poradi = 1`, tržba (kořen) nemá položky a `popis_sortimentu IS NULL` → `RAISE`. Pojistka pro sestavení.
- **Neměnnost:** `UPDATE` → `RAISE`.
- **Mazání jen kaskádou:** `DELETE` při existující tržbě → `RAISE` (vzor `polozka_nemazat`).

**Port:**

```kotlin
enum class KanalUctenky(override val kod: String) : KodDb { DISPLEJ("DISPLEJ"), PDF("PDF"), TISK("TISK"), EMAIL("EMAIL") }
sealed interface VysledekUctenky<out T> {
    data class Ok<T>(val hodnota: T) : VysledekUctenky<T>
    data object TrzbaNeexistuje : VysledekUctenky<Nothing>
    data object ProdejceNenastaven : VysledekUctenky<Nothing>
    data object ChybiPopis : VysledekUctenky<Nothing>
    data object NeplatnyPopis : VysledekUctenky<Nothing>
    data object Soubeh : VysledekUctenky<Nothing>
    data object LimitVydani : VysledekUctenky<Nothing>                  // poradi by přesáhlo 9999 ([35] P7); bez nouzového vydání
    data class DbNedostupna(val zdravi: ZdraviDb) : VysledekUctenky<Nothing>
    data class Chyba(val typ: String) : VysledekUctenky<Nothing>
}
interface EvidenceUctenek {
    /** Jedna zápisová transakce (`brana.operace`). */
    suspend fun zaznamenejVydani(trzba: TrzbaId, kanal: KanalUctenky, cas: Long, popis: String?): VysledekUctenky<Vydani>
    /** Jen čtení: náhled a nouzové vydání (S6). `poradi` = počet záznamů + 1, `jeKopie` jako výše. */
    suspend fun nacti(trzba: TrzbaId): VysledekUctenky<Vydani>
}
```

**`zaznamenejVydani` v transakci:**

1. Kořen a poslední článek řetězce nápravy; tržba neexistuje → `TrzbaNeexistuje`.
2. Prodejce neexistuje → `ProdejceNenastaven`.
3. (zrušeno: volba `uctenka.eic`, kap. 9.3)
4. Popis:
   - u prvního záznamu se použije parametr;
   - u dalších se vezme popis z `poradi = 1`, parametr se ignoruje;
   - když tržba nemá položky a popis chybí → `ChybiPopis`.
5. `jeKopie` = existuje dřívější záznam s `kanal IN ('PDF','TISK','EMAIL')` [U3].
6. INSERT s `poradi = max + 1`; porušení UNIQUE nebo triggeru → `Soubeh`.
7. Vrátí `Vydani`:
   - **z posledního článku:** `stavEet`, `pok`, `eicPopl`, `idJednotky`, `idPokl`;
   - **z kořene:** číslo dokladu, datum, položky a rozpad platby;
   - **z auditu `QR_PO_RESTARTU`:** `vsPlatby` (VS, kterým zákazník platil, je-li jiný než číslo dokladu).

**Kontraktní testy:** `EvidenceUctenekKontrakt` (abstraktní, `core/commonTest`) poběží nad fake i nad implementací `35`. Data připraví abstraktní fixture ([35] P10): tržby s položkami, bez položek, storno, kombinovaná/QR; prodejce (nastaven / nenastaven); volitelně QR po restartu. Pokrývá:

- originál → kopie a souvislé pořadí;
- DISPLEJ před PDF → PDF není kopie; PDF → další DISPLEJ je kopie;
- popis jen v prvním záznamu, `ChybiPopis`, `ProdejceNenastaven`;
- EIČ se nevytiskne ani s klíčem `uctenka.eic` = 1 (test nad DB);
- `Soubeh` při stejném `poradi`; `LimitVydani` nad 9999 ([35] P7);
- změna prodejce a rozpadu platby se projeví v kopii;
- řetězec nápravy: stav a POK z posledního článku, pořadí u kořene – **vypnuto** (`podporujeNapravu = false`), dokud nebude `nahrazuje_trzba_id`;
- `vsPlatby` u QR po restartu.

Kaskáda při mazání tržby se testuje jen u fake; nad DB ji nelze vyvolat přímým `DELETE` (trigger `trzba_nemazat`), pokrývá ji `RocniMazaniTest` v [35] (P1).

**Další požadavky:**

- **Limity prodejce:** CHECKy podle kap. 3.2, včetně `iban` [U12].
- **CSV:** počet vydání se neexportuje ([35] P8).
- **Pořadí PR ([35] P11):** PR A [35] schéma (DDL, CHECKy prodejce) → tento PR (port, fake, kontrakt; **bez DDL**) → PR B [35] implementace portu.

**Okamžik zápisu ([35] P4) [U23]:** záznam vzniká **před** výstupem a zůstává tak. Pád mezi výstupem a zápisem by jinak vydal dva originály a u sdílení PDF systém zrušení nehlásí. Cena: nepovedený výstup spotřebuje originál a další vydání nese „KOPIE“, což je pro zákazníka neškodné. UI před PDF a tiskem ukáže „Další vydání bude označeno KOPIE“ jen u kopie. Pro tisk (`47`, TI4, rozhodnuto 22. 12. 2026): zápis vydání `TISK` po připojení a prvním úspěšném zápisu `ESC @`, před daty účtenky (varianta Z-B′). Systémový tisk Androidu („Vytisknout přes systém…“, `47` kap. 5.4, PT4) zapisuje `TISK` před předáním `PrintManager`, stejně jako PDF.

### 9.3 Obrazovka (U5), 20. 12. 2026

Trasa `Uctenka(trzbaId)`, `UctenkaViewModel`, `UctenkaRoute`, `UctenkaObsah`, `UctenkaNahled` (balíček `shared.uctenka`).

- **Vstupy:** tlačítko „Účtenka“ na Potvrzení (po prodeji i stornu) a v Detailu tržby. Z Potvrzení se zastaví odpočet „Nový prodej“; Zpět vede na Potvrzení, tržba ani košík se neztratí a nic nevznikne podruhé.
- **Otevření** vydá účtenku kanálem DISPLEJ jednou za život ViewModelu (rotace ani návrat ze sdílení ho neopakují). Po zabití procesu se DISPLEJ zapíše znovu, což je neškodné (nezakládá kopii).
- **Dole** hlavní tlačítko „Poslat nebo uložit PDF“: `vydej(PDF)` → `PdfUctenky.vytvor` → `sdilejUctenku`. Dvojí ťuknutí = jedno vydání. U dalšího PDF po prvním je napsáno předem, že bude označené „KOPIE“. Selže-li PDF nebo sdílení po zápisu vydání, ukáže se chyba; zápis se nevrací (U23).
- **Stavy:** načítání; chybějící prodejce (text a tlačítko do Nastavení › Údaje prodejce, po návratu se načte znovu); tržba bez položek (pole popisu s návrhem `navrhPopisu`, `NeplatnyPopis` vrací k úpravě); nouzové vydání (varování „Vydání se nepodařilo zaznamenat“); `PrilisDlouha`; chyba DB s „Zkusit znovu“.
- **EIČ nikdy:** Q2 změněna autorem 20. 12. 2026 na variantu (B). Volba `uctenka.eic` je v `51` UV0 odstraněna i z `core`: účtenka klíč nečte a obnova ho ze starší zálohy zahodí jako neznámý (formát zálohy beze změny). Testy: EIČ se nevytiskne ani s klíčem `1` v DB, obnova klíč zahodí.
- **PLAYGROUND:** „NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ“ je na účtence nahoře i dole (model), další pruh nad náhledem není; prostředí účtenky se bere z DB, ne z typu buildu. Zkušební režim: povinný bod v `45`.
- **Náhled** prochází stejné rozvržení (`Rozvrzeni`) jako PDF, jen bez zalamování; obsah a pořadí tak nejsou jiné než v PDF (test).
- **Ochrana proti omylu:** po úspěšném sdílení zůstane tlačítko PDF 1,5 s vypnuté (ťuknutí těsně po návratu by zapsalo KOPII). Po vydání PDF displej ukáže přesně to, co odešlo. Čeká-li DB (např. po zabití procesu), obrazovka se načte sama po jejím otevření.
- **Úklid:** `PdfUctenky.uklid()` se volá i při startu hlavního procesu (Android i iOS), ne ve zkušebním procesu.
- **Soukromí:** do uloženého stavu ani logu jde jen `trzba.id` a typ chyby.

---

## 10. Testy

| Sada | Kde | Obsah |
|---|---|---|
| `IbanTest` | core common | vektory ČNB oběma směry, každá `ChybaUctu`, `VNITRNI_MOD11`, mezery/NBSP |
| `SpaydTest` | core common | referenční řetězec specifikace, `AM` na hranicích, VS, tabulka diakritiky, `*`/`%`/`:` → mezera, předpona TEST před ořezem, idempotence, výstup jen v alfanumerické sadě, výjimka bez SPAYD |
| `QrPlatbaTest` | core common | text pod QR = hodnoty rozparsované zpět ze SPAYD; `UcetNeplatny`; `overPredRezervaci` |
| `QrKoderTest` | core common | zlaté vektory (kap. 5), RS, formát a verze, `PrilisDlouhe`, `NepodporovanyZnak` |
| `UctenkaTextTest` | core common | snímky textu 32/48 znaků: hotově, jen částka s popisem, QR, kombinace, zaokrouhlení, spropitné, storno s vazbou, bez vazby a bez položek (výchozí popis), kopie, PLAYGROUND, POK / čeká, EIČ zap/vyp, `vsPlatby`, dlouhé názvy, max. částka |
| `DatumUctenkyTest` | core JVM | `PragueTime.format(dat_trzby)` = atribut `dat_trzby` v `data_xml` uložené tržby; přechod na letní čas a přelom roku |
| `UctenkyServiceTest` | core, fake | kopie po změně prodejce a opraveném rozpadu platby ukazuje aktuální hodnoty; nouzové vydání; neplatný popis |
| `EvidenceUctenekKontrakt` | core commonTest | kap. 9.2 |
| `VypisyTest` | core common | `toString` všech typů z kap. 2 neobsahuje IBAN, EIČ, adresu ani SPAYD |
| `TextyUctenkyZdrojeTest` | shared common | všechny klíče `receipt_*` existují |
| `PdfUctenkyIosTest` | iOS simulátor | `%PDF-`, 1 stránka, šířka 227, atribut ochrany souboru, regex názvu, úklid |
| `PdfUctenkyAndroidTest` | emulátor, instrumentovaný – **samostatný PR** | totéž; `FileProvider` sdílí jen `uctenky/`. Z tohoto PR vypuštěn: `androidDeviceTest` v `shared` potřebuje doplnit `verification-metadata.xml` (2 soubory `kotlin-stdlib-*.module`) a `ci.yml` (bezpecak, review kódu) |

**Ručně (povinné):**
- sken QR ve 2–3 bankovních aplikacích (19. 12. 2026 stačila jedna banka pro vlastní provoz autora; další banky doporučeny před veřejným releasem): částka, VS, zpráva, v PLAYGROUNDU `TEST`; QR s `PT:IP` banka načte a nabídne okamžitou (nebo běžnou) platbu, i s `qr.okamzita = 0` (kap. 4.5);
- PDF otevřít v Gmailu a v iOS Souborech.

---

## 11. Bezpečnost (souhrn)

- **Data:** PDF jen v cache, úklid po 24 h, iOS ochrana `Complete`, `FileProvider` jen `uctenky/`.
- **IBAN:** každé čtení přes `Iban.parsuj`; změna účtu za PINem s maskovaným auditem [U13].
- **Logy:** bez IBAN, EIČ, SPAYD a obsahu účtenky [U16].
- **Závislosti:** žádná nová runtime závislost; segno jen jako dev nástroj s pinem a hashem [U14].

---

## 12. Rozhodnutí k potvrzení autorem

| # | Rozhodnutí |
|---|---|
| R-A | Náležitosti podle ZOS § 16 + POK, nebo neutrální text; žádné FIK, BKP ani PKP |
| U1 | QR kodér = vlastní port Nayuki, jen alfanumerický režim (Q1 A) |
| U2 | Bez snímku: kopie bere aktuálního prodejce, aktuální volbu EIČ, aktuální rozpad platby a aktuální stav EET. Ukládá se jen `popis_sortimentu`, `kanal`, `cas`, `poradi`. Uzavírá `16` O1: „účtenka nese údaje prodejce platné v okamžiku vydání“ (Q7 A) |
| U3 | DISPLEJ se zaznamená, „KOPIE“ určují jen dřívější PDF, TISK a EMAIL (Q6 A) |
| U4 | PLAYGROUND: „NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ“ nahoře i dole, PDF `uctenka-test-…` |
| U5 | V1 jen CZ IBAN |
| U6 | `rezervujQr` odmítne QR část nad 9 999 999,99 Kč |
| U7 | `CEKA` i `ODMITNUTA` → „EET: čeká na potvrzení“, `POTVRZENA` → POK (nahrazuje Q3) |
| U8 | Popisky jsou v Compose resources, do `core` jdou jako `TextyUctenky` |
| U9 | Výchozí popis storna bez položek: „Vrácení k dokladu č. X“ / „Vrácení“ |
| U10 | Názvy doplňku jsou jedna veřejná konstanta v `core` (`NazvyDoplnku`) pro `ValidaceProdeje` i účtenku. `ValidaceProdeje` odmítne položku zadanou obsluhou s přesně tímto názvem (malá změna + test) |
| U11 | MSG v alfanumerické sadě, ukládá se normalizovaná; PLAYGROUND s předponou `TEST ` (Q4 A) |
| U12 | Limity prodejce podle kap. 3.2 v CHECKu i v API |
| U13 | QR v UI až s PR „prodejce za PINem + audit `ZMENA_PRODEJCE` maskovaně“ |
| U14 | segno 1.6.6 s hashem, `--require-hashes --only-binary :all:`, mimo Gradle a CI |
| U15 | PDF jen jednostránkové, nad limit `PrilisDlouha` (Q5 A: proužek 80 mm) |
| U16 | `toString` a výjimky bez citlivých údajů, test |
| U17 | Při selhání zápisu nouzové vydání „KOPIE“ bez záznamu a s varováním |
| U18 | EIČ na účtence nikdy (Q2 B, autor 20. 12. 2026; volba odstraněna v `51` UV0) |
| U19 | `prostredi` pro QR i účtenku jen z DB |
| U20 | Vydání nejde přes `predProdejem`, blokace ani hlídání času |
| U21 | U řetězce nápravy: EET údaje z posledního článku, pořadí vydání u kořene |
| U22 | `vsPlatby` + řádek „Platba QR, VS P“ |
| U23 | Vydání se zapisuje před výstupem i po připomínce [35] P4 (kap. 9.2); u tisku po připojení a prvním úspěšném zápisu `ESC @`, před daty (`47`, Z-B′); u systémového tisku před předáním jako PDF (`47` kap. 5.4) |
| U24 | **Rozhodl autor 15. 12. 2026:** `PT:IP` (okamžitá platba) přepínačem, **výchozí zapnuto**; klíč `nastaveni` `qr.okamzita`, zápis `"1"`/`"0"`, při čtení vypíná jen `"0"` (kap. 4.5) |

---

## 13. Otázky na autora (dialogem přes řídicí session)

U Q1, Q4 a Q5 zvolila řídicí session doporučenou variantu (U1, U11, U15); autor ji potvrdí. Q2: autor 20. 12. 2026 zvolil (B) nikdy (U18). Q3 je nahrazena U7.

- **Q1 – Generátor QR?**
  - (A) vlastní port Nayuki (Recommended);
  - (B) `qrose-encoder-matrix`;
  - (C) platformní generátory.
- **Q2 – EIČ na účtence** (u FO obsahuje rodné číslo)?
  - (A) volba, výchozí vypnuto (Recommended);
  - (B) nikdy;
  - (C) volba, výchozí zapnuto.
- **Q4 – QR v PLAYGROUNDU?**
  - (A) platný QR s `TEST` a pruhem „neplaťte“ (Recommended);
  - (B) QR nezobrazovat;
  - (C) bez rozdílu.
- **Q5 – Formát PDF?**
  - (A) proužek 80 mm (Recommended);
  - (B) A6;
  - (C) A4.
- **Q6 – Počítá se zobrazení na displeji jako vydání?**
  - (A) zaznamenat, ale „KOPIE“ určují jen PDF, tisk a e-mail (Recommended);
  - (B) zaznamenat a počítat jako vydání;
  - (C) nezaznamenávat.
- **Q7 – Údaje prodejce na kopii?**
  - (A) aktuální; ukládá se jen popis sortimentu (Recommended);
  - (B) snímek z prvního vydání (v1 návrhu: sloupce prodejce, volba EIČ a `verze_formatu` v `vydana_uctenka`).

---

## 14. Dopady a požadavky na pořadí PR (po schválení)

| Kam | Změna |
|---|---|
| `00` | řádek `34` |
| `06` kap. 7 | text EET „čeká na potvrzení“ místo „evidováno, potvrzení bude doplněno“ (U7); PLAYGROUND (U4); EIČ (U18); kopie s aktuálními údaji (U2) |
| `06` kap. 12.1 | `VydanaUctenka` podle kap. 9.2 |
| `12` fáze 4 | odkazy na `34`; **pořadí:** QR v UI až po PR prodejce za PINem s auditem `ZMENA_PRODEJCE` (U13); upozornění „účet pro QR změněn <datum>“ na hlavní obrazovce; po obnově zálohy s jiným IBAN potvrzení účtu obsluhou; s Nastavením veřejné API `PokladnaCore` pro `qr.okamzita` (čtení a zápis přes `NastaveniQr`) a přepínač v UI (U24) |
| `12` PR 7 | `dataExtractionRules` (vyloučit cache i `uctenky/`), `allowBackup=false` nestačí |
| `16` kap. 3.2, 4.3, 4.4, 13 | balíčky `core.qr` a `core.uctenka`; CHECKy prodejce (kap. 3.2); `vydana_uctenka` (kap. 9.2); O1 uzavřena (U2) |
| `25` kap. 5.1 | `CastkaQrMimoRozsah` (U6), vyhrazené názvy doplňku (U10) |
| `26` D1 | náprava: účtenka podle kořene a posledního článku (U21) |
| `17` kap. 8 | SPAYD: VS = `porad_cis`, QR jen 0,01–9 999 999,99 Kč |
| `30` | sady z kap. 10; `generuj_vektory.py --kontrola` |
| `12` | samostatný PR: instrumentovaný `PdfUctenkyAndroidTest` (`shared` `androidDeviceTest`, cílené doplnění `verification-metadata.xml` s bezpecakem, kompilace v `ci.yml`) |
| `25` / KDoc `storno()` | UI storna nepřebírá syntetickou položku doplňku z původní tržby, předá ji jako `Doplnek` (jinak `Polozka(i)`, U10) – v KDoc je |
| `11` | instalace `tools/qr-verify` přes `.venv` s `--require-hashes` |
| `NOTICE` + UI | Nayuki (MIT); text licence v aplikaci (obrazovka licencí, session UI) |
| `PRIVACY.md` | PDF účtenky v cache (24 h), sdílení přes systém, e-mail zákazníka se neukládá, EIČ na účtence není |

---

## 15. Vypořádání review (v1 → v2)

| Nález | Řešení |
|---|---|
| op V1 – záznam před sestavením | sestavení je totální, předpoklady ověří port v transakci, trigger na popis (9.2) |
| op V2 – atomicita | jedna metoda `zaznamenejVydani`, `ProdejceNenastaven`; TOCTOU neřešíme |
| op V3 – limity prodejce | tabulka 3.2, CHECK i API (U12) |
| op S1 – DISPLEJ | zaznamenat, KOPIE jen podle PDF/TISK/EMAIL (U3, Q6) |
| op S2 – snímek | vypuštěn i s `verze_formatu`, aktuální prodejce (U2, Q7), uzavírá `16` O1 |
| op S3 – rozpad platby | aktuální rozpad, test v `UctenkyServiceTest` a kontraktu |
| op S4 – kodér a vektory | jen alfanumerický režim, hex vektory, mřížka masek v1/v7/v40, 45 znaků |
| op S5 – kontrakt portu | `EvidenceUctenekKontrakt` |
| op S6 – blokace, chyba DB | bez `predProdejem`; nouzové vydání „KOPIE“ (U17, U20) |
| op S7 + ke 1 – text ODMITNUTA | „čeká na potvrzení“ pro CEKA i ODMITNUTA (U7), Q3 zrušena |
| op N1 / bz V9d | předpona TEST před ořezem, kontrola znovu |
| op N3 | `VysledekQrPlatby` + `UcetNeplatny` |
| op N5 | „Vrácení k dokladu č. X“ (U9) |
| op N6 + ke 6 | `NazvyDoplnku` + odmítnutí vyhrazeného názvu (U10) |
| op N9 | jednostránkové PDF, `PrilisDlouha` (U15) |
| op N10 | `EMAIL` v CHECK |
| op N11 | Android PDF test instrumentovaně a ručně, `30` |
| op N2, N4, N7, N8, N12 | přijato v textu (zkrácení, upřesnění signatur) |
| ke 2 – náprava D1 | poslední článek / kořen (U21), požadavek [35] + kontrakt |
| ke 3 – QR po restartu | `vsPlatby` (U22) |
| ke 4 – datum | `DatumUctenkyTest` proti `data_xml` |
| ke 5 – PLAYGROUND | `uctenka-test-…`, TEST v metadatech, `prostredi` z DB (U19) |
| ke 7 – ZOS § 16 | značka [ověřit] (IČO) |
| bz V1 – změna účtu | U13, upozornění a pořadí PR v kap. 14 |
| bz V2 – čtení IBAN | vždy `Iban.parsuj`, CHECK [35], obnova zálohy v kap. 14 |
| bz V3 – shoda textu a QR | `QrPlatbaTest`, bez ZXing, ruční sken povinný |
| bz V4 – iOS soubor | `pdfData` + `Complete|Atomic`, ochrana adresáře, název z typů + regex |
| bz V5 – zálohy | `dataExtractionRules` do PR 7 (kap. 14) |
| bz V6 – segno | pin + hash, `--only-binary`, mimo Gradle/CI, Renovate po `--kontrola` (U14) |
| bz V7 – licence | hlavička + `NOTICE`, obrazovka licencí (kap. 14) |
| bz V8 – výpisy | `VypisyTest`, výjimka bez SPAYD (U16) |
| bz V9 – soukromí, popis | `PRIVACY.md` (kap. 14), popis validovaný jako `ValidaceProdeje` |

---

## 16. Review kódu (oponent, kontrolor-eet, bezpecak) a odchylky implementace

Žádný nález [BLOKUJE] ani [KRITICKÉ]. Opraveno ve větvi:

| Nález | Řešení |
|---|---|
| op 1 [VYSOKÉ] + ke – storno bez položek nešlo vydat, návrh popisu z prodeje | u storna návrh = výchozí popis storna (U9); `vydej` s `null` ho dosadí před zápisem; testy služby a kontraktu |
| op 2 – název PDF podle pořadí | přípona podle `jeKopie` (kap. 8) |
| op 3 – přetečení pravé části řádku | detail a částka na samostatné řádky, tvrdé zalomení; testy 32/48 znaků |
| op 4 – vynechané vektory (chyba segno 1.6.6 v `write_padding_bits` při `length % 8 == 0`) | generátor chybu segno opraví podle ISO 18004 7.4.10 (zdůvodněno v hlavičce), 99 vektorů včetně plné kapacity v40; cílený test pad slov EC 11 |
| op 5 + ke – mezery kontraktu | fixture `pripravLimit`, `zmenKonfiguraciPokladny`, `prostredi`; testy limitu, pořadí položek, PLAYGROUND, storna bez popisu, ignorovaného popisu, EET údajů z tržby |
| bz 1 – `shared` `androidDeviceTest` padá na ověření závislostí | vypuštěno z PR, samostatný PR (kap. 10, 14) |
| bz 2 – Cf mimo BMP, osamocené náhradní znaky, U+2028/2029 | `ValidaceTextu` po kódových bodech, emoji projdou |
| op 6, 7 – úklid PDF při výjimce (Android), výjimka v bloku ObjC (iOS) | `finishPage`/`close` ošetřeny; kontroly před blokem `PDFDataWithActions` |
| op 8 + ke – U10 a UI storna | KDoc `storno()` + test |
| op 9 – IBAN s nulovým číslem účtu | `MIN_NENULOVYCH` i pro zadaný IBAN |
| op 10 – rok mimo 0–9999, `\n` v patičce, lámání po kódových bodech | rok ošetřen, `\n` = konec odstavce; tvrdé zalomení může oddělit kombinující diakritiku (NFD) od písmene – přijato (jen u slov delších než řádek) |

**Odchylky implementace od návrhu:** penalizace masky podle ISO/segno (ne Nayuki); `UrovenKorekce` jen M; kombinující znaky NFD se v MSG zahazují (ne mezera); `ChybaSpayd.VYSTUP_NEPLATNY`; `pripravit` a `PdfUctenky.vytvor` berou `TextyUctenky`; prázdný popis `""` = `NeplatnyPopis`, žádný popis = `null`; `ValidaceTextu` jako samostatný soubor (limit detektu).
