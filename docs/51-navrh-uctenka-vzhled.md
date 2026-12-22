# 51 – Návrh: vzhled účtenky (údaje prodejce, logo, vlastní text)

Verze v1, 22. 12. 2026, architekt. **Stav: návrh, čeká na posudek oponenta a bezpecaka a na schválení autorem (Q1–Q8).** Kód se nepíše.

**Zadání autora 22. 12. 2026:** „Chtěl bych na účtenku dát povinné údaje o prodejci, ale také chci umožnit dát na začátek lístku logo a na konec lístku mít možnost napsat třeba i odstavec vlastního textu (s možností nějak základně formátovat – velikost textu, tučné, zarovnání řádku apod.).“

**Vazby:** `34` kap. 3.2, 6–9 (model, obsah, rozvržení, PDF, vydání) · `47` (tisk rastrem, `RozmeryVystupu`, rychlý režim, PT1–PT4) · `45` (zkouška) · `41`, `43` (záloha, obnova, `ZnameKliceNastaveni`) · `48` (schéma v2) · `04` kap. 3.6.

## 0. Shrnutí

| # | Rozhodnutí (doporučeno) | Q |
|---|---|---|
| V1 | Povinné údaje: jméno/obchodní firma, IČO, sídlo nebo místo podnikání. **IČO se stane povinným v UI a API** (DB zůstává `NULL`-ovatelná, schéma v1 se nemění). EIČ nikdy. | Q1 |
| V2 | Logo, text pod hlavičkou a text na konci se ukládají do **`nastaveni`** (klíč–hodnota) ve vlastním validovaném formátu. **Bez změny schématu**, záloha je obsahuje automaticky. | Q2 |
| V3 | Logo se ukládá **už převedené na 1 bit** (max. 384 × 240 bodů, 8 bodů/mm). Výstupy ho jen kreslí, obrázkový dekodér se volá jen při výběru souboru, nikdy při obnově. | – |
| V4 | Formátování = **odstavce s atributy**: velikost S/M/L, tučné, zarovnání vlevo/střed/vpravo. Žádný markup ani formátování uvnitř odstavce. | Q3 |
| V5 | Text pod hlavičkou (max. 3 odstavce), text na konci (max. 8 odstavců). Dnešní `prodejce.text_paticka` se stane výchozí hodnotou textu na konci. | Q4 |
| V6 | Rychlý tisk bez diakritiky: logo se vynechá, zarovnání se zachová mezerami, velikost a tučné se ignorují. | Q5 |
| V7 | Zkouška: bez loga a vlastních textů (vlastní DB, trasa nedostupná). | Q7 |
| V8 | Dvě PR **po PT3**: UV1 texty a údaje prodejce → UV2 logo. | Q8 |

## 1. Výchozí stav (`main` = 3871d735)

| Co | Kde | Stav |
|---|---|---|
| Údaje prodejce | `Konfigurace.sq` `prodejce`: `jmeno` 1–100, `ico` NULL/8 číslic, `adresa` 1–200, `provozovna`, `text_paticka` NULL/1–200 | IČO nepovinné |
| Hlavička účtenky | `SestaveniUctenky.hlavicka`: `Nadpis(jmeno)`, „IČO … · Neplátce DPH“ (bez IČO jen „Neplátce DPH“), adresa, provozovna | |
| Patička | `Radek.Text(paticka, STRED)` za blokem EET | jediný uživatelský text, bez formátu |
| `TextyUctenky` | `core/.../TextyUctenky.kt`, `shared/.../TextyUctenkyZdroje.kt` | **jen pevné popisky** z Compose resources (`receipt_*`, ve zkoušce zkušební znění). Uživatel je nemění a tento návrh je nemění. |
| Pole „Patička účtenky (nepovinné)“ | Nastavení › Údaje prodejce (`ProdejceObsah.kt:162`) | přesune se (kap. 8.4) |
| `Radek.Text(text, zarovnani, tucne)` | `Uctenka.kt:91` | chybí jen velikost |
| `StylRadku { NORMAL, TUCNY, NADPIS }` | `Rozvrzeni.kt:4` | rozšíří se |
| `nastaveni` + `ZnameKliceNastaveni.znamy(klic, hodnota)` | obnova zahodí neznámé klíče, `hodnota` dnes nevyužitá | využije se k validaci |
| Záloha | ZIP: `manifest.txt` + `pokladna.db`, **právě dvě položky** (`41` kap. 2.3) | soubor navíc = nový formát |

## 2. Povinné údaje o prodejci (V1)

**Zdroje:**
- **ZoET 180/2026** účtenku ani její náležitosti neupravuje (`04` kap. 3.6, `03` kap. 3.5). POK, EJ a pokladna jsou na účtence jen informativně. EIČ se netiskne (rozhodnutí autora, `34` kap. 9.3).
- **Zákon o ochraně spotřebitele 634/1992 Sb. § 16 odst. 1:** doklad vydaný na žádost obsahuje datum prodeje, označení výrobku nebo služby, cenu a identifikační údaje prodávajícího: **jméno a příjmení, nebo název či obchodní firmu, a IČO**. Tím je vyřešen bod `34` [R-A] „ověřit, zda IČO“: **ano**. Odstavec 3 (použité nebo vadné zboží zřetelně vyznačit) se týká položky, ne prodejce; zůstává na názvu položky.
- **Občanský zákoník § 435 odst. 1** (obchodní listiny; zda je jí účtenka, je sporné): jméno a sídlo, údaj o zápisu ve veřejném rejstříku včetně oddílu a vložky, nebo údaj o zápisu v jiné evidenci (živnostenský rejstřík), a přidělený identifikující údaj (IČO).

| Údaj | Povinnost | Dnes | Změna |
|---|---|---|---|
| Jméno a příjmení / obchodní firma | ZOS § 16 | `jmeno`, povinné, „Jméno nebo název“ | jen popisek a nápověda: „Jméno a příjmení nebo obchodní firma (jako v rejstříku)“. Značka stánku patří do loga nebo textu pod hlavičkou. |
| IČO | ZOS § 16 | nepovinné | **povinné v UI i v API** pro ukládání (`ValidaceProdejce`); DB beze změny. Starší instalace bez IČO: účtenka se vydá, obrazovka Účtenka ukáže upozornění s odkazem do Údajů prodejce. |
| Sídlo / místo podnikání | OZ § 435 | `adresa`, povinné | jen popisek „Sídlo nebo místo podnikání“ |
| Zápis v rejstříku | OZ § 435 (je-li účtenka obchodní listinou) | není | **text pod hlavičkou** s nápovědou („např. Zapsán v živnostenském rejstříku“, u s. r. o. spisová značka). Žádné nové pole (Q1 B ho přidává). |
| Provozovna | ne | nepovinné | beze změny |
| „Neplátce DPH“ | ne (informativní) | vždy | beze změny |
| Datum, zboží, cena | ZOS § 16 | ano | beze změny |
| EIČ | ne | nikdy | beze změny |

Zkouška: prodejce „UKÁZKA“ bez IČO zůstává (`45`). Pravidlo povinného IČO platí jen při ukládání v hlavním procesu.

## 3. Model (`core.uctenka`)

```kotlin
enum class VelikostTextu { S, M, L }

/** Odstavec vlastního textu. text: 1–200 znaků, LF = tvrdé zalomení, max. 6 řádků. */
class OdstavecTextu(val text: String, val velikost: VelikostTextu, val tucne: Boolean, val zarovnani: Zarovnani)

/** Logo už v 1 bitu: řádky zarovnané na bajt, MSB vlevo, 1 = černá. init ověří rozměry a délku. */
class LogoUctenky private constructor(val sirka: Int, val vyska: Int, val data: ByteArray) {
    companion object {
        const val MAX_SIRKA = 384; const val MAX_VYSKA = 240; const val MIN = 8
        fun z(sirka: Int, vyska: Int, data: ByteArray): LogoUctenky?   // null = neplatné
    }
    override fun toString() = "LogoUctenky(${sirka}x$vyska)"
}

/** Aktuální vzhled (jako prodejce, U2: kopie ukazuje aktuální stav, nic se nesnímkuje). */
class VzhledUctenky(
    val logo: LogoUctenky?,
    val hlavicka: List<OdstavecTextu>,     // max. 3, celkem max. 150 znaků
    val konec: List<OdstavecTextu>,        // max. 8, celkem max. 600 znaků
    val poskozeno: Boolean,                // některá uložená hodnota neprošla validací a vynechala se
) { companion object { val ZADNY: VzhledUctenky } }

// Rozšíření stávajících typů
data class Vydani(/* … */, val vzhled: VzhledUctenky)
sealed interface Radek {
    class Text(text, zarovnani, tucne, val velikost: VelikostTextu = VelikostTextu.M)
    class Obrazek(val logo: LogoUctenky) : Radek                       // vždy na střed
}
enum class StylRadku { MALY, MALY_TUCNY, NORMAL, TUCNY, VELKY, NADPIS }   // NADPIS = velký tučný
sealed interface RadekVystupu { class Obrazek(val logo: LogoUctenky, val vyska: Float) }

/** Kodeky a validace (core, commonMain, bez platformních API). */
object KodekVzhledu {
    fun zakodujLogo(l: LogoUctenky): String;        fun dekodujLogo(s: String): LogoUctenky?
    fun zakodujText(o: List<OdstavecTextu>): String; fun dekodujText(s: String, misto: MistoTextu): List<OdstavecTextu>?
}
enum class MistoTextu { HLAVICKA, KONEC }
object ValidaceVzhledu { fun odstavce(o: List<OdstavecTextu>, misto: MistoTextu): VysledekValidace }

interface VzhledUctenkyService {                     // jedna zápisová transakce na uložení (brana.operace)
    suspend fun nacti(): VysledekNastaveni<VzhledUctenky>
    suspend fun ulozText(misto: MistoTextu, odstavce: List<OdstavecTextu>): VysledekNastaveni<Unit>
    suspend fun ulozLogo(logo: LogoUctenky?): VysledekNastaveni<Unit>   // null = odebrat
}

/** Převod loga na 1 bit: čistá funkce, testy na JVM. */
object PrevodLoga {
    fun preved(jas: ByteArray, sirka: Int, vyska: Int, rezim: RezimPrevodu, tmavost: Int /* −50..+50 */): LogoUctenky
}
enum class RezimPrevodu { KRESBA /* práh, výchozí Otsu + posun */, FOTOGRAFIE /* Floyd–Steinberg, had */ }
```

- `ProdejceUctenky.paticka` zůstane jen jako vstup záložní hodnoty v portu (kap. 4.3). `SestaveniUctenky` čte vlastní texty jen z `Vydani.vzhled`.
- `toString` žádného typu nevypisuje text ani data (U16).

## 4. Uložení (V2)

### 4.1 Varianty

| | Varianta | + | − |
|---|---|---|---|
| **A** | **`nastaveni`, tři klíče, vlastní formát** (doporučeno) | žádná migrace ani otisk, nekoliduje s v2 (`48`); záloha obsahuje vše bez změny formátu; obnova přes existující `ZnameKliceNastaveni`; zkouška má vlastní DB, takže je oddělená sama | limity hlídá API a čtení, ne CHECK; base64 +33 % (logo ≤ 15,4 kB textu) |
| B | schéma v3: tabulka `vzhled_uctenky (id = 1, logo BLOB, …)` s CHECKy | limity i v DB | migrace a otisky po v2, `kontrola-sql`, koder opus, vazba na vydání 0.3.0; obnova starších záloh musí umět v1 → v2 → v3 |
| C | soubory v `filesDir` (logo.bin, texty) | nic v DB | záloha v2 (třetí položka ZIPu), obnova dalšího nedůvěryhodného souboru, atomicita mimo transakci; zkouška běží pod stejným UID, oddělení podle prostředí ručně |

Kosmetická data nepotřebují DB stráže jako tržby. Rozhoduje to, že A nemění schéma, zálohu ani obnovu.

### 4.2 Klíče a formát

| Klíč | Hodnota |
|---|---|
| `uctenka.logo` | `L1;<sirka>;<vyska>;<base64 se zarovnáním>`; dekódovaná délka = `ceil(sirka/8) × vyska`; výplňové bity 0; rozměry 8–384 × 8–240 |
| `uctenka.text.hlavicka` | `T1` a za ním pro každý odstavec `;<V><B><Z><n>:<text>`: V ∈ `S M L`, B ∈ `0 1`, Z ∈ `L C R`, n = délka textu v UTF-16 jednotkách, desítkově bez úvodních nul. Díky délce není potřeba escapovat. |
| `uctenka.text.konec` | totéž; **`T1` bez odstavců = výslovně prázdné** (potlačí záložní patičku) |

- Parser je striktní: neznámá verze, nadbytečné znaky za koncem, neplatný atribut, porušený limit nebo znak mimo povolenou sadu (kap. 6.2) znamená, že **celá hodnota je neplatná**. Nic se „neopravuje“.
- Zápis: `ulozitNastaveni` v jedné transakci; odebrání loga = `smazatNastaveni`.
- Bez nového dotazu v `.sq` a bez změny DDL.

### 4.3 Čtení pro účtenku

`EvidenceUctenekDb.zaznamenejVydani` i `nacti` přečtou vzhled **ve stejné transakci** jako prodejce a vloží ho do `Vydani.vzhled`:
- klíč chybí → hlavička prázdná; konec = `text_paticka` jako jeden odstavec (M, netučně, střed, tedy dnešní vzhled), jinak prázdný;
- hodnota neplatná → vynechá se, `poskozeno = true`; účtenka se vydá a obrazovka Účtenka i Nastavení › Účtenka ukážou „Část vzhledu účtenky je poškozená, nastavte ji znovu“. Do logu jde jen název klíče.
- Vzhled nikdy nezpůsobí chybu vydání (`VysledekUctenky` se nemění).

## 5. Obsah a pořadí (změna `34` kap. 6.2)

| # | Řádek | Změna |
|---|---|---|
| 1, 2 | upozornění PLAYGROUND / ZKUŠEBNÍ VÝTISK, „KOPIE“ | beze změny, **vždy nad logem** (nejdůležitější informace nahoře) |
| **2a** | `Obrazek(logo)` | nové, je-li logo |
| 3 | jméno, „IČO … · Neplátce DPH“, adresa, provozovna | beze změny |
| **3a** | odstavce `hlavicka` | nové |
| 4–10 | storno, doklad, položky, celkem, platba, EET, EJ | beze změny |
| 11 | odstavce `konec` (za oddělovačem) | místo `prodejce.paticka` |
| 12 | dolní upozornění PLAYGROUND / ZKUŠEBNÍ VÝTISK | beze změny |

Vlastní text nemůže nahradit ani skrýt povinné řádky ani upozornění: jsou mimo jeho blok a jejich pořadí je pevné.

## 6. Výstupy

### 6.1 Mapování prvků

| Prvek | Náhled (Compose) | PDF 80 mm | Rastr 58/80 mm (`47`) | Rychlý tisk bez diakritiky |
|---|---|---|---|---|
| Logo | 1 bit, bez vyhlazení (`FilterQuality.None`), měřítko jako PDF | bitmapa bez filtrace, 1 bod = 72/203 b (384 bodů = 48 mm ≈ 136 b), na střed | **1 : 1** na střed (80 mm: logo 48 mm na střed, nezvětšuje se) | **vynechá se** (Q5) |
| Velikost S / M / L | jako PDF | 7,5 / 9 / 12 b | 18 / 22 / 30 px | ignoruje se |
| Tučné | ano | ano | `DEFAULT_BOLD` | ignoruje se |
| Zarovnání | ano | ano | ano | mezerami (`TextovaUctenka` to umí už dnes) |
| LF v odstavci | nový řádek | nový řádek | nový řádek | nový řádek |
| Diakritika | ano | ano | ano | mapování z `47` Q10, ostatní znaky `?` |

- **Zalamování:** stávající `Rozvrzeni` (po slovech, dlouhé slovo natvrdo) pro každý řádek odstavce zvlášť, šířka podle stylu. Řádky v L se na 58 mm vejdou asi 22 znaky.
- **Rastr:** kreslič (`KreslicRastruAndroid`) kreslí logo bitmapou bez filtrace v měřítku 1 : 1. Práh 50 % ho tak nezmění. Test ověří, že bity v pruhu odpovídají přesně datům loga.
- **`RozmeryVystupu` (PT1):** potřebuje `pismo(StylRadku)` pro šest stylů a `meritkoObrazku` (rastr 1, PDF 72/203). Snapshot `PrvekPdf` z PT1 se rozšíří o účtenky s logem a s texty.
- **Limity výšky:** logo přidá nejvýš 240 řádků rastru, text na konci nejvýš asi 60. Limity `47` (40 000 řádků) a PDF (14 400 b) to nijak neohrozí.
- **Doba tisku:** logo přidá až 11,5 kB, text na konci až asi 30 kB rastru. Při stropu 960 B/s (`47` kap. 6.4) je to +12 s, respektive +30 s. Editor proto ukazuje „Prodlouží tisk asi o N s“ z `ProfilTiskarny.zmerenoBps`, je-li změřen. Odhad doby v průvodci tiskárnou (`47` kap. 7.1) se počítá z ukázkové účtenky **s aktuálním vzhledem**.

### 6.2 Povolené znaky vlastního textu

Písmena a číslice (latinka včetně diakritiky: Latin-1, Latin Extended-A), mezera, LF a běžná interpunkce (`.,;:!?-–—„“‚‘"'()/&%+*=#@€°•·×…`). **Nepovoleno:** emoji, řídicí znaky kromě LF, Cf, soukromé oblasti, surogáty bez páru.

Důvod: emoji a exotická písma se na Androidu a iOS kreslí různě a v 1 bitu z nich zůstanou skvrny. Omezená sada je zároveň druhou pojistkou proti vložení bajtů ESC/POS v rychlém režimu (ten stejně posílá jen 0x20–0x7E).

## 7. Logo

### 7.1 Výběr a čtení

- Tlačítko „Vybrat obrázek“ otevře systémový výběr přes FileKit, který se už používá pro `.p12` a obnovu (SAF nebo Photo Picker, filtr `image/*`). **Žádné oprávnění a žádná nová závislost.** Koder ověří, který režim FileKit nabídne i Soubory, i Galerii.
- Soubor se čte přes `SouboryExportu.precti(zdroj, limit = 10 MiB)` do paměti a dál se pracuje jen s bajty. URI ani název souboru se neukládají ani nelogují.
- **Formáty (allowlist podle magických bajtů, ne podle přípony nebo MIME):** PNG, JPEG, WebP a HEIC/HEIF (fotky z iPhonu), pokud je systémový dekodér zvládne. Ostatní formáty (GIF, BMP, SVG, PDF, TIFF) se odmítnou hláškou „Podporované jsou PNG, JPEG, WebP a HEIC“.

### 7.2 Bezpečné dekódování (`shared`, platformní)

```kotlin
interface DekoderObrazku {
    val podporovano: Boolean                       // iOS do fáze „iOS release“ false → výběr loga skrytý
    suspend fun dekoduj(bajty: ByteArray, cilSirka: Int, cilVyska: Int): VysledekDekodovani
}
sealed interface VysledekDekodovani {
    class Ok(val sirka: Int, val vyska: Int, val jas: ByteArray)   // 0–255, průhlednost složená na bílou, EXIF orientace použita
    data object NepodporovanyFormat; data object PrilisVelkeRozmery; data object Poskozeny; data object CasVyprsel
}
```

| Kontrola | Android (`ImageDecoder`, API 28+) | iOS (`CGImageSource`) |
|---|---|---|
| formát | magické bajty → `createSource(ByteBuffer)` | `CGImageSourceGetType` v allowlistu UTType |
| rozměry **před alokací** | `OnHeaderDecodedListener`: šířka i výška ≤ 12 000 a plocha ≤ 40 Mpx, jinak přerušit | `CGImageSourceCopyPropertiesAtIndex` (PixelWidth/Height), stejné limity |
| dekomprese | `setTargetSampleSize` tak, aby delší strana ≤ 2048; `ALLOCATOR_SOFTWARE`; jen první snímek | `CreateThumbnailAtIndex`, `MaxPixelSize` 2048, `FromImageAlways`, `WithTransform` |
| zmenšení na cíl | `createScaledBitmap(filter = true)` → `getPixels` → jas (Rec. 709) nad bílou | kreslení do 8bit `DeviceGray` kontextu s bílým pozadím |
| čas a paměť | `Dispatchers.Default`, `withTimeout(10 s)`; špička ≈ 10 MiB vstup + 16 MiB bitmapa | totéž |
| chyby | každá výjimka kromě `CancellationException` → `Poskozeny`; do logu jen typ | totéž |

- Dekóduje se **jen v hlavním procesu** (trasa ve zkoušce není) a **jen při výběru souboru**. Obnova, čtení pro účtenku ani tisk dekodér nevolají, pracují s vlastním 1bitovým formátem (kap. 4.2).
- Zbytkové riziko je chyba v systémovém dekodéru. Přijímá se stejně jako `43` R3 (aktualizace systému).

### 7.3 Převod a úprava

- **Cílový rámeček podle velikosti:** Malé 192 × 120, Střední 288 × 180, Velké 384 × 240 (výchozí Velké), poměr stran zachován. Velikost se nikam neukládá, je obsažena v rozměrech uloženého loga.
- **Kresba** (výchozí): automatický práh (Otsu) a posuvník „Tmavost“. **Fotografie:** Floyd–Steinberg, deterministický (stejný vstup dává stejné bity).
- **Náhled** ukazuje přesně uložené bity v měřítku papíru a vedle něj celou ukázkovou účtenku.
- Prázdné logo (žádný černý bod) nebo téměř černé (> 90 % černých bodů) → varování „Logo je po převodu prázdné / skoro celé černé“, uložit ale jde.
- Původní obrázek se drží jen v paměti ViewModelu po dobu úprav. Pozdější změna tmavosti vyžaduje nový výběr.

### 7.4 Stavy editoru loga

```
Necinny ──Vybrat──▶ Vyber (systém) ──zrušeno──▶ Necinny
Vyber ──soubor──▶ Cteni ──▶ Dekodovani ──Ok──▶ Uprava(rezim, velikost, tmavost, nahled)
Cteni/Dekodovani ──chyba──▶ Chyba(PrilisVelkySoubor | NepodporovanyFormat | PrilisVelkeRozmery | Poskozeny | CasVyprsel) ──OK──▶ Necinny
Uprava ──Uložit──▶ Ukladani ──Ok──▶ Necinny (nové logo)  │ ──chyba DB──▶ Uprava + hláška
Uprava ──Zrušit / Zpět──▶ (dialog „Zahodit úpravy?“) ──▶ Necinny
Necinny ──Odebrat logo (potvrzení)──▶ Ukladani ──▶ Necinny
```

Otočení obrazovky stav zachová. Po zabití procesu se rozpracovaný obrázek ztratí (nedrží se v `SavedState`) a editor začne v `Necinny`.

## 8. Vlastní text a UI

### 8.1 Rozsah

| | Hlavička | Konec |
|---|---|---|
| odstavců | 0–3 | 0–8 |
| znaků celkem | 150 | 600 |
| na odstavec | 1–200 znaků, max. 6 řádků (LF) | totéž |
| výchozí atributy nového odstavce | M, netučně, střed | M, netučně, střed |

Ořez: okraje odstavce a mezery na koncích řádků. Prázdný odstavec se při uložení vypustí. CRLF a CR se převedou na LF.

### 8.2 Nastavení › Účtenka (nová položka v Nastavení, hlavní proces, oba buildy)

```
Účtenka
 ├─ Logo            [náhled 1 bit]  Vybrat obrázek · Odebrat        (iOS skryto, dokud dekodér není)
 ├─ Text pod hlavičkou   [karty odstavců]  + Přidat odstavec
 ├─ Text na konci        [karty odstavců]  + Přidat odstavec
 ├─ Náhled účtenky  (ukázkový prodej s aktuálními údaji prodejce; „UKÁZKA – NENÍ DOKLAD“)
 └─ Uložit
Karta odstavce: víceřádkové pole · [S|M|L] · [B] · [⇤|↔|⇥] · ↑ ↓ · Smazat · počítadlo znaků
```

- Náhled používá stejné `Rozvrzeni` jako účtenka a překresluje se při každé změně.
- Uložení je výslovné, při odchodu s neuloženými změnami se zobrazí dialog. Logo se ukládá zvlášť ve svém editoru (kap. 7.4).
- Hláška u znaku mimo sadu: „Tento znak účtenka neumí (např. emoji)“ s pozicí. Pod textem na konci je poznámka: „V rychlém tisku bez diakritiky se text vytiskne bez háčků a čárek, bez velikostí a tučného písma.“
- Volitelně po PT3 (je-li tiskárna ověřená): „Vytisknout vzor“, tedy ukázka s označením „VZOR – NENÍ DOKLAD“. Nic se nezapisuje do `vydana_uctenka`.
- Trasa patří do `TRASY_BEZ_ZKOUSKY`.

### 8.3 Údaje prodejce (změny)

- Popisky a nápovědy podle kap. 2; IČO je povinné.
- Pole „Patička účtenky“ se odstraní. Při uložení Údajů prodejce se `text_paticka` předá beze změny (sloupec zůstává kvůli schématu v1 a slouží jako záložní hodnota).

### 8.4 Přechod z `text_paticka`

Editor otevřený bez klíče `uctenka.text.konec` předvyplní jeden odstavec z `text_paticka`. Po uložení rozhoduje už jen klíč. Sloupec zůstává jako mrtvá hodnota, nic ho nemaže. Dnešní účtenky se tedy po aktualizaci nezmění, dokud obsluha vzhled neuloží.

## 9. Zkouška, PLAYGROUND

- **Zkouška (V7):** zkušební DB nemá klíče vzhledu a trasa Nastavení › Účtenka ve zkoušce není. Navíc graf zkoušky předá do sestavení `VzhledUctenky.ZADNY` (pojistka, test v `ZkusebniVytiskTest`). Důvod: výtisk s pravým logem by víc připomínal účtenku (hlavní riziko `45` kap. 3.4). Jak bude účtenka vypadat, ukazuje náhled v Nastavení hlavního procesu.
- **PLAYGROUND (debug):** vlastní DB, vlastní vzhled, chování jako v produkci. Upozornění zůstávají nad logem a na konci.

## 10. Záloha, obnova, soukromí, log

- **Záloha:** klíče jsou v `pokladna.db`, formát `41` v1 se nemění.
- **Obnova (`43` kap. 2.4, řádek 1):** `ZnameKliceNastaveni.znamy(klic, hodnota)` pro tři nové klíče zavolá `KodekVzhledu.dekoduj*`. Neplatná hodnota se zahodí a započítá jako neznámá. Hodnota je vlastní 1bitový formát nebo text, **obrázkový dekodér se při obnově nevolá**. `ZnameKliceNastaveniTest` hlídá úplnost seznamu.
- **`PRIVACY.md` (cs, en, `zasady.md`):** doplnit větu, že logo a texty účtenky jsou uložené v aplikaci a v záloze.
- **Log:** jen typ chyby, název klíče a rozměry loga. Nikdy text, data loga, URI ani název souboru.

## 11. Model hrozeb (pro bezpecaka)

| Hrozba | Opatření | Zbytek |
|---|---|---|
| Škodlivý obrázek (exploit dekodéru, dekompresní bomba, obří rozměry) | allowlist magických bajtů, limit 10 MiB, kontrola rozměrů z hlavičky před alokací, vzorkování, timeout, jen hlavní proces, jen při výběru | chyba systémového dekodéru (přijato, `43` R3) |
| Upravená záloha (obří nebo poškozené logo, rozbitý text) | striktní parser, limity, celá hodnota neplatná → zahodit a započítat; žádný dekodér | – |
| Vložení řídicích bajtů ESC/POS přes text | povolená sada znaků (kap. 6.2), rychlý režim posílá jen 0x20–0x7E, rastr posílá pixely | – |
| Text, který klame zákazníka („EET potvrzeno“, falešný POK) | povinné řádky a upozornění jsou mimo uživatelský blok a v pevném pořadí | odpovědnost prodejce (upozornění v README a aplikaci) |
| Zkouška vypadá jako účtenka | žádný vzhled ve zkoušce (kap. 9) | – |
| Únik do logu | kap. 10 | – |

## 12. Testy

| Sada | Kde | Obsah |
|---|---|---|
| `KodekVzhleduTest` | core common | round-trip (náhodné odstavce včetně `;`, `:`, LF, diakritiky, hraničních délek); odmítnutí: verze, nadbytek, délka mimo text, neplatný atribut, limity počtu a znaků, zakázané znaky, surogáty; logo: rozměry, délka dat, neplatný base64, nenulové výplňové bity |
| `ValidaceVzhleduTest` | core common | ořez, CRLF, prázdné odstavce, 6 řádků, sada znaků, hranice 150/600 |
| `PrevodLogaTest` | core common | Otsu na syntetických vstupech, posun tmavosti, determinismus F–S, průhlednost (v jasu bílá), rámečky S/M/L se zachovaným poměrem, prázdné a černé logo |
| `SestaveniUctenkyTest` (rozšíření) | core common | pořadí 2a/3a/11, upozornění nad logem, záložní patička, `T1` bez odstavců = bez patičky, `poskozeno`, `VzhledUctenky.ZADNY` |
| `RozvrzeniTest`, `TextovaUctenkaTest` | core common | šest stylů, LF, zalamování podle velikosti; rychlý režim bez loga, zarovnání mezerami, mapování diakritiky |
| `EvidenceUctenekKontrakt` (rozšíření) | core common + jvm | vzhled čten ve stejné transakci jako vydání; poškozená hodnota nezabrání vydání |
| `ObnovaKliceTest` (rozšíření) | core | platné hodnoty projdou, neplatné a příliš velké se zahodí a započítají |
| snapshot `PrvekPdf` (z PT1) | shared | účtenka s logem, se S/M/L, tučným a zarovnáním |
| rastr | shared host | bity loga v pruhu = data loga (1 : 1, na střed); výška |
| ViewModely editoru | shared common | limity, neuložené změny, chyby uložení, stavy kap. 7.4, skrytí loga při `podporovano = false` |
| `DekoderObrazkuAndroidTest` | **androidDeviceTest** (ImageDecoder na hostu nejde) | PNG s hlavičkou 30 000 × 30 000 a malým IDAT, useknutý JPEG, GIF/SVG/BMP podle bajtů, JPEG s EXIF otočením, průhledné PNG, WebP, HEIC (best-effort), soubor 10 MiB + 1 B |
| ruční (S5 rozšíření) | referenční tiskárna | čitelnost S v 1 bitu, logo Kresba i Fotografie, doba tisku s logem, rychlý režim |

## 13. PR, pořadí, agenti, dopad na `47`

| PR | Větev | Obsah | Agenti (`15`) |
|---|---|---|---|
| UV1 | `feat/uctenka-texty` | core: `VelikostTextu`, `OdstavecTextu`, `VzhledUctenky` (bez loga), kodek a validace textů, `ZnameKliceNastaveni` s hodnotou, čtení v `EvidenceUctenekDb`, `SestaveniUctenky`, `Rozvrzeni`, `TextovaUctenka`, `ValidaceProdejce` (IČO); shared: styly v `RozmeryVystupu`, PDF, náhled a rastru, Nastavení › Účtenka (texty, náhled), Údaje prodejce (popisky, patička pryč), upozornění na chybějící IČO, `TRASY_BEZ_ZKOUSKY`, `PRIVACY.md` | koder sonnet → tester sonnet → oponent, **bezpecak** (obnova, validace hodnot), kontrolor-eet krátce (náležitosti, EIČ nikdy, Data tržby beze změny), designer (editor) |
| UV2 | `feat/uctenka-logo` | core: `LogoUctenky`, kodek, `PrevodLoga`, `Radek.Obrazek`; shared: `DekoderObrazku` (Android; iOS `podporovano = false`), výběr a editor loga, kreslení v náhledu, PDF a rastru, odhad doby tisku | **bezpecak povinný** (nedůvěryhodný obrázek), oponent, koder sonnet, **tester opus** pro dekodér a parser, designer |

- **Pořadí (Q8 A):** PT1 → PT2a → PT2b → PT3 → **UV1 → UV2** → (PT4 se souběžně nedotýká obrazovky Účtenka, jinak až po UV1).
  - Po PT3 už existují `RozmeryVystupu` i kreslič rastru, takže UV rozšiřuje hotový kód.
  - S5 změří skutečnou rychlost, a tím limity loga a textu ověří.
  - Tisk se nezdrží.
- **Dopad na `47`:** rozsah PT1–PT4 se nemění. Doporučení pro PT1 (`feat/tisk-jadro`, rozpracované): navrhnout `RozmeryVystupu` s písmem podle stylu (ne jen dvě konstanty), aby UV1 přidal styly bez refaktoru. Odhad doby v průvodci (PT2a) po UV počítá i se vzhledem. `ZkusebniStranka` beze změny.
- iOS: model, kodeky, převod, rozvržení a PDF jsou společné, logo obnovené ze zálohy se na iOS kreslí. Platformní je jen `DekoderObrazku`; iOS implementace patří do fáze „iOS release“.

## 14. Dopady na další dokumenty (po schválení)

- `34` kap. 6.2: tabulka podle kap. 5; [R-A] uzavřít (IČO ano, zdroj ZOS § 16); kap. 3.2: `text_paticka` je jen záložní hodnota.
- `12` fáze 4 ř. 123 „texty účtenky“ → odkaz na `51` UV1, UV2.
- `47` kap. 6.1: poznámka o stylech v `RozmeryVystupu`; kap. 7.1: odhad doby se vzhledem.
- `43` kap. 2.4: tři nové známé klíče s validací hodnoty.
- `13`, `CLAUDE.md`: beze změny.

## 15. Otázky pro autora

- **Q1 Povinné údaje prodejce**
  - (A) IČO povinné v UI a API (DB beze změny), popisky „Jméno a příjmení nebo obchodní firma“ a „Sídlo nebo místo podnikání“, zápis v rejstříku volitelně textem pod hlavičkou s nápovědou (Recommended);
  - (B) jako A a navíc samostatné nepovinné pole „Zápis v rejstříku“ (další klíč `nastaveni`, malé písmo pod adresou);
  - (C) beze změny (IČO nepovinné).
- **Q2 Kam uložit logo a texty**
  - (A) tabulka `nastaveni`, vlastní validovaný formát, bez změny schématu a formátu zálohy (Recommended);
  - (B) schéma v3 s tabulkou a CHECKy (navazuje na v2 z `48`);
  - (C) soubory mimo DB a záloha ve formátu v2.
- **Q3 Formátování textu**
  - (A) odstavce s atributy velikost S/M/L, tučné, zarovnání (Recommended);
  - (B) jako A, ale jen velikosti M/L (malé písmo v 1 bitu může být hůř čitelné);
  - (C) jednoduchý markup v jednom poli (`**tučně**`, `# velké`, zarovnání značkou).
- **Q4 Text pod hlavičkou**
  - (A) ano, max. 3 odstavce / 150 znaků (zápis v rejstříku, web, telefon, slogan) (Recommended);
  - (B) ne, jen logo a text na konci.
- **Q5 Logo v rychlém tisku bez diakritiky**
  - (A) vynechat (rychlý režim má být rychlý) (Recommended);
  - (B) tisknout rastrem i tam (až asi +12 s);
  - (C) volba obsluhy v Nastavení › Tiskárna.
- **Q6 Převod loga na 1 bit**
  - (A) Kresba (automatický práh a posuvník tmavosti) a přepínač Fotografie (rastrování) (Recommended);
  - (B) jen práh s posuvníkem;
  - (C) jen rastrování.
- **Q7 Logo a vlastní text ve zkoušce**
  - (A) ne, zkouška tiskne bez nich, vzhled ukazuje náhled v Nastavení (Recommended);
  - (B) ano, ukázkové logo a text ve zkušební DB.
- **Q8 Kdy realizovat**
  - (A) po PT3, dvě PR: UV1 texty a údaje prodejce → UV2 logo (Recommended);
  - (B) UV1 hned po PT1, souběžně s PT2a/PT2b (riziko konfliktů v rozvržení a kresliči);
  - (C) až po vydání 0.3.0.
