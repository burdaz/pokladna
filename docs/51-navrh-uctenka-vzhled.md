# 51 – Návrh: vzhled účtenky (údaje prodejce, logo, vlastní text)

Verze v2, 22. 12. 2026, architekt. Zapracované posudky oponenta, bezpecaka a kontrolora-eet (kolo 2 ze 2). **Stav: schváleno autorem 22. 12. 2026, Q1–Q11 všude doporučená varianta (kap. 15).** Realizace: UV0 hned, UV1a → UV1b → UV2 po PT3 (`47`). **Vše v `main`:** UV0 #151, UV1a #161, UV1b #162, UV2 #163; vzhled na tiskárně zatím neověřen (`09` kap. 11). **26. 12. 2026:** mez vstupního obrázku loga 2000 px na stranu a nápověda v editoru (rozhodnutí autora, kap. 18).

**Zadání autora 22. 12. 2026:** „Chtěl bych na účtenku dát povinné údaje o prodejci, ale také chci umožnit dát na začátek lístku logo a na konec lístku mít možnost napsat třeba i odstavec vlastního textu (s možností nějak základně formátovat – velikost textu, tučné, zarovnání řádku apod.).“

**Vazby:** `34` kap. 3.2, 6–9 · `47` (rastr, `RozmeryVystupu`, rychlý režim, PT1–PT4) · `45` (zkouška) · `41`, `43` (záloha, obnova, `ZnameKliceNastaveni`) · `48` (schéma v2) · `04` kap. 3.6 · `03` kap. 3.5.

## Změny v2

| Nález | Řešení | Kap. |
|---|---|---|
| op K1, bz D7: povinné IČO v API rozbije zkoušku (`UkazkovaData.kt:137` ukládá `ico = null` přes `ValidaceProdejce`) | IČO povinné **jen ve formuláři** (`ProdejceViewModel`). V `ValidaceProdejce` přibude jen kontrolní číslice mod 11 u **vyplněného** IČO, jako u EIČ v #140. Upozornění „chybí IČO“ se ve zkoušce nezobrazuje. Test: `zalozUkazkovaData` projde. | 2, 8.3, 12 |
| op D1, ke 1: doslovná citace zákonů | doslovné znění ZOS § 16 odst. 1 a OZ § 435 odst. 1 se zdrojem a datem znění; text uložen do `docs/zdroje/legislativa/zos-16-oz-435.md` (mimo git). V § 16 **není** „bylo-li přiděleno“: IČO je povinné ze zákona, ne jen rozhodnutím produktu. | 2 |
| op D2, bz D3: podhodnocená délka a doba tisku, chyběl text pod hlavičkou | přepočet podle rastrových řádků; limit podle **výstupních řádků po zalomení** (konec ≤ 16, hlavička ≤ 4) v editoru i ve `ValidaceVzhledu` | 6.2, 8.1 |
| op D3: povinné údaje nezávisí na tisku | samostatné malé PR **UV0** hned | 13 |
| op D4: stará `text_paticka` se může vrátit na účtenku | při prvním uložení konce se v téže transakci nastaví `text_paticka = NULL`. Neplatná hodnota znamená prázdný konec, bez náhradní hodnoty. | 4.3, 8.4 |
| op D5, bz I1, ke 4: povolené znaky a mapování na ASCII | jeden allowlist kódových bodů `ZnakyUctenky.povolen` v `core`, použitý všude. Každý povolený znak má náhradu v ASCII (test, že nic nekončí jako `?`). Seznam odmítaných znaků je v testovacích vektorech. | 6.3 |
| op D6: rozsah proti „jednoduše“ | kandidáti na vypuštění jsou otázky pro autora: Fotografie (Q6), text pod hlavičkou (Q4), velikost loga, šipky, vzor, odhad doby (Q10). Doporučení je všechno vypustit. | 15 |
| bz I2: kodeky musí být totální | `dekoduj*` vrací `null`, nikdy nehází. Délka se omezuje před dělením i před base64, `n` je nejvýš 3 číslice bez znaménka, base64 se kontroluje kanonicky. Fuzz test. Neznámá verze `T2`/`L2` se zahodí potichu. | 4.2, 12 |
| bz I3: `withTimeout` nativní dekodér nepřeruší | Mutex (jedno dekódování najednou, i po timeoutu), skutečnou ochranou je kontrola hlavičky; `setTargetSize`, `MEMORY_POLICY_LOW_RAM`; přerušení vlastní výjimkou z listeneru | 7.2 |
| bz I4, op 9: vzor a náhled | „Vytisknout vzor“ je kandidát na vypuštění (Q10). Náhled v Nastavení nese „VZOR – NENÍ DOKLAD“ nahoře i dole a fiktivní číslo mimo `RRZNNNNNNN`; v bloku EET je „VZOR“; nic se nezapisuje | 8.2 |
| bz D1: formáty | allowlist magických bajtů v commonMain před dekodérem. **Doporučeno jen PNG a JPEG** (WebP a HEIC = Q9). | 7.1 |
| bz D4, ke 3: vlastní text napodobí povinné údaje | pevný oddělovač před i za každým blokem vlastního textu, pevné pořadí, upozornění první a poslední. Seznam vyhrazených slov je Q11 (doporučeno ne). | 5, 11 |
| bz D5: kopie ukáže aktuální vzhled | uvedeno v nápovědě editoru a v dopadech na `34` | 8.2, 14 |
| bz D6: oprávnění výběru | ověřit nad sloučeným manifestem, že FileKit nepřidá `READ_MEDIA_IMAGES`/`READ_EXTERNAL_STORAGE`; iOS PHPicker bez `NSPhotoLibraryUsageDescription` | 7.1, 12 |
| bz D8: `PRIVACY.md` | doplněno znění | 10 |
| ke 2: `docs/17` účtenku nezmiňuje | v dopadech nový oddíl „Účtenka“ | 14 |
| ke 5: bez IČO nepůjde změnit IBAN | hláška ve formuláři | 8.3 |
| ke 7: zemědělský podnikatel | v nápovědě | 2, 8.3 |
| op drobné 1 | `ZnameKliceNastaveni` se rozdělí na `znamyKlic` a `platnaHodnota`, nové klíče jako `const val KLIC_…` | 10 |
| op drobné 2: `Rozvrzeni.zalam` zahodí prázdný řádek | prázdný řádek uvnitř odstavce = jeden prázdný výstupní řádek (víc za sebou se sloučí), test | 6.1 |
| op drobné 3 | výška obrázku z `RozmeryVystupu.meritkoObrazku`; y loga zaokrouhlené na celé body | 6.1 |
| op drobné 4 | jedno `ulozTexty` v jedné transakci; `JEN_OVERENI` → `JenOvereni` | 3 |
| op drobné 5, ke 6: rovnost a `toString` | `Vydani` zůstává data class (už má vlastní `toString`, testy používají `equals`), výchozí `vzhled = ZADNY`. `VzhledUctenky` a `LogoUctenky` jsou běžné třídy se strukturním `equals` (`contentEquals`) a obrannou kopií dat. `OdstavecTextu.toString` bez textu. | 3 |
| op drobné 6: pojistka `ZADNY` ve zkoušce | parametr `cistVzhled = false` v grafu zkoušky pro `EvidenceUctenekDb`, test v `GrafyProvozuTest` | 9 |
| op drobné 8: obnova a „neznámé nastavení“ | neplatný vzhled má vlastní počet a vlastní hlášku | 10 |
| op drobné 10: tučné v rychlém režimu přes `ESC E` | poznámka, v1 ne (`TextovaUctenka` vrací prostý text) | 6.1 |
| op drobné 11 | UV1 rozdělen na UV1a (`core`) a UV1b (UI) | 13 |
| op drobné 13 | doporučení pro PT1 vypuštěno (`pismo(styl)` už ve `feat/tisk-jadro` je) | 13 |

**Odmítnuto nebo přijato jen částečně:**
- **ke 3, odmítání vyhrazených slov:** jako výchozí odmítnuto (bezpecak D4). Seznam se dá obejít (mezera, jiný znak) a falešně zasahuje běžné věty („Celkem spokojeni?“). Zákazníka chrání pevná struktura: oddělovače, pořadí, upozornění první a poslední, POK jen na pevném místě. Varianty jsou v Q11.
- **op drobné 12, jednorázová nápověda:** přijato jako **trvalý** pomocný text pod polem Jméno. Jednorázovost by potřebovala další klíč v `nastaveni` a obsluha by nápovědu po prvním zobrazení stejně ztratila.
- **op drobné 5, `Vydani` jako `class`:** ne. Má vlastní `toString` bez údajů (U16) a strukturní `equals` je pro testy užitečné.
- **bz D1, `isolatedProcess`:** ne, zbytkové riziko je zapsáno v kap. 11 (souhlasí s bezpecakem).

## 0. Shrnutí (doporučené varianty)

| # | Rozhodnutí | Q |
|---|---|---|
| V1 | Povinné údaje podle ZOS § 16: jméno/obchodní firma, IČO, k tomu sídlo podle OZ § 435. IČO povinné ve formuláři s kontrolní číslicí. Zápis v rejstříku nebo evidenci jde nápovědou do textu na konci. EIČ nikdy. Hned jako **UV0**. | Q1 |
| V2 | Logo a texty v `nastaveni` ve vlastním totálním formátu, bez změny schématu i formátu zálohy | Q2 |
| V3 | Logo uložené už v 1 bitu, max. 384 × 240 bodů. Dekodér obrázků jen při výběru souboru, jen PNG a JPEG. Vstupní obrázek nejvýš 2000 px na stranu, nápověda „ideálně 384 × 240 px, černobílý, PNG“ (rozhodnutí autora 26. 12. 2026, kap. 18). | Q9 |
| V4 | Text na konci: odstavce s atributy S/M/L, tučné a zarovnání; max. 16 výstupních řádků a 500 znaků | Q3 |
| V5 | Bez textu pod hlavičkou | Q4 |
| V6 | Rychlý tisk: bez loga, zarovnání mezerami, velikost a tučné se ignorují | Q5 |
| V7 | Převod loga: jen práh s posuvníkem tmavosti | Q6 |
| V8 | Zkouška bez loga a textu | Q7 |
| V9 | UV0 hned; UV1a → UV1b → UV2 po PT3 | Q8 |
| V10 | Editor bez velikosti loga, šipek, vzoru a odhadu doby | Q10 |
| V11 | Ochrana proti napodobení: pevná struktura, bez seznamu slov | Q11 |

## 1. Výchozí stav (`main` = 3871d735)

| Co | Kde | Stav |
|---|---|---|
| Údaje prodejce | `Konfigurace.sq` `prodejce`: `jmeno` 1–100, `ico` NULL nebo 8 číslic, `adresa` 1–200, `provozovna`, `text_paticka` NULL nebo 1–200 | IČO nepovinné, bez kontrolní číslice |
| Validace | `ValidaceProdejce.over` (`NastaveniPokladnyDb.kt:165`), volají ji formulář i `UkazkovaData.kt:137` (ve zkoušce `ico = null`) | |
| Hlavička | `SestaveniUctenky.hlavicka`: `Nadpis(jmeno)`, „IČO … · Neplátce DPH“, adresa, provozovna | |
| Patička | `Radek.Text(paticka, STRED)` za blokem EET | jediný uživatelský text |
| `TextyUctenky` | `core/.../TextyUctenky.kt`, `shared/.../TextyUctenkyZdroje.kt` | **jen pevné popisky** z resources (ve zkoušce zkušební znění), návrh je nemění |
| Pole „Patička účtenky (nepovinné)“ | `ProdejceObsah.kt:162` | přesune se (8.4) |
| `Radek.Text(text, zarovnani, tucne)`, `StylRadku { NORMAL, TUCNY, NADPIS }` | `Uctenka.kt:91`, `Rozvrzeni.kt:4` | chybí velikost |
| `Rozvrzeni.zalam` | `Rozvrzeni.kt:118` | LF dělí odstavce, prázdný řádek zahodí |
| `ZnameKliceNastaveni.znamy(klic, hodnota)` | obnova zahodí neznámé klíče, `hodnota` je nevyužitá | rozdělí se (10) |
| Záloha | ZIP, **právě dvě položky** (`41` kap. 2.3) | |

## 2. Povinné údaje o prodejci (V1)

**ZoET 180/2026** účtenku ani její náležitosti neupravuje (`04` kap. 3.6, `03` kap. 3.5). EIČ se netiskne (`34` kap. 9.3).

**Zákon č. 634/1992 Sb., o ochraně spotřebitele, § 16 odst. 1** (zakonyprolidi.cz, znění 20. 8. 2025 – 31. 12. 2026, verze 57, staženo 22. 12. 2026; text složený z navazujících úryvků, před ostrým provozem porovnat s e-Sbírkou a ověřit znění od 1. 1. 2027):

> „Na žádost spotřebitele je prodávající povinen vydat doklad o zakoupení výrobku nebo o poskytnutí služby s uvedením data prodeje výrobku nebo poskytnutí služby, o jaký výrobek nebo o jakou službu se jedná a za jakou cenu byl výrobek prodán nebo služba poskytnuta, spolu s identifikačními údaji prodávajícího obsahujícími jméno a příjmení nebo název nebo obchodní firmu, případně název prodávajícího, jeho identifikační číslo osoby, pokud zvláštní právní předpis nestanoví jinak.“

Výhrada „bylo-li přiděleno“ v textu **není**. IČO je tedy povinná náležitost dokladu podle zákona, kromě případů, kdy zvláštní předpis stanoví jinak. Tím se uzavírá `34` [R-A].

**Zákon č. 89/2012 Sb., občanský zákoník, § 435 odst. 1** (zakonyprolidi.cz, znění 1. 1. 2026 – 31. 12. 2026, verze 18), jen je-li účtenka obchodní listinou (sporné):

> „Každý podnikatel musí uvádět na obchodních listinách a v rámci informací zpřístupňovaných veřejnosti prostřednictvím dálkového přístupu své jméno a sídlo. Podnikatel zapsaný v obchodním rejstříku uvede na obchodní listině též údaj o tomto zápisu včetně oddílu a vložky; podnikatel zapsaný v jiném veřejném rejstříku uvede údaj o svém zápisu do tohoto rejstříku; podnikatel nezapsaný ve veřejném rejstříku uvede údaj o svém zápisu do jiné evidence. Byl-li podnikateli přidělen identifikující údaj, uvede i ten.“

| Údaj | Zdroj | Dnes | Změna (UV0) |
|---|---|---|---|
| Jméno a příjmení / obchodní firma | ZOS § 16 | `jmeno` povinné | popisek „Jméno a příjmení nebo obchodní firma“ + trvalá nápověda „jak je uvedeno v rejstříku; značka stánku patří do loga nebo textu na konci“ |
| IČO | ZOS § 16, OZ § 435 | nepovinné | **povinné ve formuláři**, v `ValidaceProdejce` kontrolní číslice u vyplněného IČO; DB beze změny |
| Sídlo / místo podnikání | OZ § 435 | `adresa` povinná | popisek „Sídlo nebo místo podnikání“ |
| Zápis v rejstříku / evidenci | OZ § 435 | není | nápověda u textu na konci: „např. Zapsán v živnostenském rejstříku · Zapsán v evidenci zemědělského podnikatele · u s. r. o. spisová značka“ (Q1 B = samostatné pole) |
| Provozovna, „Neplátce DPH“ | – | ano | beze změny |
| Datum, zboží, cena | ZOS § 16 | ano | beze změny |
| EIČ | – | nikdy | beze změny |

Ve zkoušce zůstává prodejce „UKÁZKA“ bez IČO (`45`) a upozornění na chybějící IČO se tam nezobrazí.

## 3. Model (`core.uctenka`)

```kotlin
enum class VelikostTextu { S, M, L }

/** Odstavec: text 1–200 znaků z ZnakyUctenky, LF = tvrdé zalomení. toString bez textu. */
data class OdstavecTextu(val text: String, val velikost: VelikostTextu, val tucne: Boolean, val zarovnani: Zarovnani)

/** 1 bit, řádky zarovnané na bajt, MSB vlevo, 1 = černá. Obranná kopie, equals přes contentEquals. */
class LogoUctenky private constructor(val sirka: Int, val vyska: Int, private val bity: ByteArray) {
    fun data(): ByteArray                                   // kopie
    companion object {
        const val MAX_SIRKA = 384; const val MAX_VYSKA = 240; const val MIN = 8
        fun z(sirka: Int, vyska: Int, data: ByteArray): LogoUctenky?   // null = neplatné; výplňové bity musí být 0
    }
}

class VzhledUctenky(val logo: LogoUctenky?, val hlavicka: List<OdstavecTextu>, val konec: List<OdstavecTextu>,
                    val poskozeno: Boolean) { companion object { val ZADNY: VzhledUctenky } }   // strukturní equals

data class Vydani(/* … */, val vzhled: VzhledUctenky = VzhledUctenky.ZADNY)
sealed interface Radek {
    class Text(text, zarovnani, tucne, val velikost: VelikostTextu = VelikostTextu.M)
    class Obrazek(val logo: LogoUctenky) : Radek                        // na střed
}
enum class StylRadku { MALY, MALY_TUCNY, NORMAL, TUCNY, VELKY, NADPIS }   // NADPIS = velký tučný
sealed interface RadekVystupu { class Obrazek(val logo: LogoUctenky) }   // výšku určí RozmeryVystupu.meritkoObrazku

object ZnakyUctenky { fun povolen(kodovyBod: Int): Boolean; fun ascii(kodovyBod: Int): String }  // kap. 6.3
object KodekVzhledu {                                                     // totální: nikdy nehází
    fun zakodujLogo(l: LogoUctenky): String;         fun dekodujLogo(s: String): LogoUctenky?
    fun zakodujText(o: List<OdstavecTextu>): String;  fun dekodujText(s: String, misto: MistoTextu): List<OdstavecTextu>?
}
enum class MistoTextu { HLAVICKA, KONEC }                                 // HLAVICKA jen při Q4 A
object ValidaceVzhledu { fun odstavce(o: List<OdstavecTextu>, misto: MistoTextu): VysledekValidace }  // znaky, počty, výstupní řádky

interface VzhledUctenkyService {
    suspend fun nacti(): VysledekVzhledu<VzhledUctenky>
    /** Jedna transakce; první uložení konce nastaví i prodejce.text_paticka = NULL (8.4). */
    suspend fun ulozTexty(konec: List<OdstavecTextu>, hlavicka: List<OdstavecTextu> = emptyList()): VysledekVzhledu<Unit>
    suspend fun ulozLogo(logo: LogoUctenky?): VysledekVzhledu<Unit>       // null = odebrat
}
sealed interface VysledekVzhledu<out T> { Ok; JenOvereni; NeplatneUdaje(chyby); DbNedostupna(zdravi); Chyba(typ) }

object PrevodLoga {   // čistá funkce, JVM testy
    fun preved(jas: ByteArray, sirka: Int, vyska: Int, tmavost: Int /* −50..+50, výchozí 0 = Otsu */): LogoUctenky
}
```

`SestaveniUctenky` čte vlastní texty jen z `Vydani.vzhled`. `ProdejceUctenky.paticka` slouží jen portu jako záložní hodnota (4.3).

## 4. Uložení (V2)

### 4.1 Varianty

| | Varianta | + | − |
|---|---|---|---|
| **A** | **`nastaveni`, vlastní formát** (doporučeno) | žádná migrace ani otisk, nekoliduje s v2 (`48`); záloha beze změny formátu; zkouška má vlastní DB | limity hlídá kodek a API, ne CHECK; base64 +33 % |
| B | schéma v3, tabulka s BLOB a CHECKy | limity i v DB | migrace a otisky po v2, `kontrola-sql`, koder opus, obnova v1 → v2 → v3 |
| C | soubory v `filesDir` | nic v DB | záloha v2 (třetí položka), další nedůvěryhodný soubor při obnově, atomicita, oddělení zkoušky pod stejným UID |

### 4.2 Klíče a formát (`const val` v `VzhledUctenkyDb`)

| Klíč | Hodnota | Max. délka (UTF-16) |
|---|---|---|
| `KLIC_LOGO` = `uctenka.logo` | `L1;<sirka>;<vyska>;<base64>`; dekódovaná délka = `ceil(sirka/8) × vyska` | 15 400 |
| `KLIC_KONEC` = `uctenka.text.konec` | `T1` + pro každý odstavec `;<V><B><Z><n>:<text>`: V ∈ `S M L`, B ∈ `0 1`, Z ∈ `L C R`, n = 1–3 číslice bez znaménka a bez úvodní nuly, ≤ 200; `T1` bez odstavců = výslovně prázdné | 2 048 |
| `KLIC_HLAVICKA` = `uctenka.text.hlavicka` | totéž (jen při Q4 A) | 1 024 |

**Kodek (totální, bz I2):**
1. Délka hodnoty se ověří **před** jakýmkoli dělením nebo base64.
2. Neznámá verze (`L2`, `T2` …) → `null`, potichu.
3. Rozměry se parsují jako 1–3 číslice v rozsahu, base64 musí být kanonický (znovu zakódovaný dá stejný řetězec), výplňové bity 0.
4. Text: přesně `n` jednotek, každý znak `ZnakyUctenky.povolen`, žádné neúplné surogáty, nic za koncem, platí limity `ValidaceVzhledu`.
5. Jakákoli výjimka uvnitř se zachytí a vrátí se `null` (pojistka; `CancellationException` tu nevzniká).

Zápis přes `ulozitNastaveni` nebo `smazatNastaveni` v jedné transakci. Žádná změna DDL.

### 4.3 Čtení pro účtenku

`EvidenceUctenekDb.zaznamenejVydani` i `nacti` čtou vzhled **ve stejné transakci** jako prodejce (jen když `cistVzhled = true`, kap. 9):
- klíč konce chybí a `text_paticka` je vyplněná → jeden odstavec (M, netučně, střed), tedy dnešní vzhled; jen když všechny znaky splní `ZnakyUctenky.povolen` (kap. 16);
- klíč konce chybí a `text_paticka` je NULL → bez konce;
- hodnota je neplatná → prázdná, `poskozeno = true`, **bez záložní hodnoty** (op D4); do logu jde jen název klíče;
- neplatná hodnota vzhledu nikdy nezpůsobí chybu vydání; chyby DB se ale nepolykají (kap. 16).

## 5. Obsah a pořadí (změna `34` kap. 6.2)

| # | Řádek | |
|---|---|---|
| 1, 2 | upozornění PLAYGROUND / ZKUŠEBNÍ VÝTISK, „KOPIE“ | **vždy první**, nad logem |
| 2a | `Obrazek(logo)` | nové |
| 3 | jméno, „IČO … · Neplátce DPH“, adresa, provozovna | beze změny |
| 3a | `Oddelovac` + odstavce `hlavicka` | jen při Q4 A |
| 4–10 | storno, doklad, položky, celkem, platba, EET, EJ | beze změny |
| 11 | `Oddelovac` + odstavce `konec` + `Oddelovac` | místo patičky |
| 12 | dolní upozornění PLAYGROUND / ZKUŠEBNÍ VÝTISK | **vždy poslední** |

Vlastní text je vždy ohraničený pevnými oddělovači. Povinné řádky, POK a upozornění leží mimo něj na pevných místech.

## 6. Výstupy

### 6.1 Mapování prvků

| Prvek | Náhled | PDF 80 mm | Rastr (`47`) | Rychlý tisk bez diakritiky |
|---|---|---|---|---|
| Logo | 1 bit, `FilterQuality.None`, měřítko jako PDF | bitmapa bez filtrace, 1 bod = 72/203 b (384 = 48 mm), na střed, y zaokrouhlené na celé body | **1 : 1**, na střed (80 mm: 48 mm na střed) | vynechá se (Q5) |
| S / M / L | jako PDF | 7,5 / 9 / 12 b | 18 / 22 / 30 px | ignoruje se |
| Tučné | ano | ano | `DEFAULT_BOLD` | ignoruje se (`ESC E` by šlo, v1 ne) |
| Zarovnání | ano | ano | ano | mezerami |
| LF / prázdný řádek | nový / prázdný řádek | totéž | totéž | totéž |
| Znaky | jak jsou | jak jsou | jak jsou | `ZnakyUctenky.ascii` |

- **Zalamování:** `Rozvrzeni` po slovech pro každý řádek odstavce. Pro vlastní text dává prázdný řádek jeden prázdný výstupní řádek a víc prázdných za sebou se sloučí (op drobné 2). Ostatní texty LF neobsahují, takže se jich změna netýká.
- **Výška obrázku:** `RozmeryVystupu.meritkoObrazku` (rastr 1, PDF 72/203). `Rozvrzeni` výšku nezná.
- **Rastr:** kreslič kreslí logo bez filtrace 1 : 1. Test ověří, že bity v pruhu přesně odpovídají datům loga.

### 6.2 Délka a doba tisku (op D2, bz D3)

| Prvek (58 mm, 384 bodů) | Rastr | Při 960 B/s |
|---|---|---|
| řádek S / M / L | ≈ 21 / 25 / 35 řádků rastru ≈ 1,0 / 1,2 / 1,66 kB | ≈ 1 / 1,3 / 1,7 s |
| logo 384 × 240 | 11,5 kB | ≈ 12 s |
| konec 16 řádků L (maximum) | ≈ 26,5 kB | ≈ 28 s |

Na 576 bodech je to 1,5× víc bajtů.

**Limit se počítá ve výstupních řádcích:**
- `ValidaceVzhledu` zalomí text po slovech na 58mm šířku v znacích: S 40, M 32, L 22. Je to konzervativní odhad stejným algoritmem jako `TextovaUctenka`.
- Konec: max. 16 řádků a 500 znaků. Hlavička (jen Q4 A): max. 4 řádky a 150 znaků.
- Editor ukazuje „řádků X / 16“ a statickou poznámku: „Logo a každý řádek textu prodlužují tisk na pomalé tiskárně (logo až o 12 s, řádek o 1–2 s). Rychlý tisk bez diakritiky je netiskne nebo tiskne bez formátu.“

### 6.3 Povolené znaky (`ZnakyUctenky`, op D5 + bz I1)

Jedna funkce v `core`, používá ji editor, `ValidaceVzhledu` i `KodekVzhledu`.

- **Povoleno:**
  - LF;
  - ASCII 0x20–0x7E;
  - U+00C0–U+00FF kromě × (U+00D7) a ÷ (U+00F7);
  - U+0100–U+017F;
  - vyjmenované znaky `° § · – — ‘ ’ ‚ “ ” „ • … €`.
- **Vše ostatní se odmítne**, mimo jiné C0 kromě LF (i VT a FF), C1 0x80–0x9F, U+00A0, U+00AD, U+2028, U+2029, kombinující znaky (NFD; hláška „napište písmeno s diakritikou přímo“), bidi a neviditelné znaky, emoji, cyrilice, RTL.
- **Mapování na ASCII:** každý povolený znak má náhradu, třeba `č→c`, `ß→ss`, `æ→ae`, `ł→l`, `œ→oe`, `€→EUR`, `•→*`, `’ ‘ ‚→'`, `“ ” „→"`, `– —→-`, `…→...`, `°→o`, `§→S`, `·→.`. Rozšiřuje se tím funkce rychlého režimu z PT1. Test projde všechny povolené kódové body a ověří, že žádný nekončí jako `?` (kromě `?` samotného) a výstup je jen 0x20–0x7E.

## 7. Logo

### 7.1 Výběr, čtení, formáty

- Android: výběr přes FileKit (SAF nebo Photo Picker, `image/*`), bez oprávnění a bez nové závislosti. **Test nad sloučeným manifestem:** bez `READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED` a `READ_EXTERNAL_STORAGE`.
- **iOS (B3, rozhodnutí autora 25. 12. 2026, Q1 A a Q2 A):** výběr ze **Souborů** vlastním document pickerem z #187 (`rememberVyberSouboru(druh = OBRAZEK_LOGA)`), filtr jen PNG a JPEG. Bez PHPickeru a bez `NSPhotoLibraryUsageDescription`. **Známé omezení:** logo, které je jen ve Fotkách, je nutné nejdřív uložit do Souborů („Uložit do Souborů“).
- Čtení přes `SouboryExportu.precti(zdroj, limit = 10 MiB)`. URI ani název souboru se neukládají ani nelogují.
- **Allowlist magických bajtů v commonMain**, ještě před platformním dekodérem. Doporučeno **jen PNG a JPEG** (Q9 A): logo nic víc nepotřebuje a menší plocha dekodérů znamená menší riziko (WebP: CVE-2023-4863). Při Q9 B navíc WebP (`RIFF…WEBP`) a HEIF se značkou `ftyp` ∈ {heic, heix, hevc, heim, heis, mif1, msf1}.

### 7.2 Dekódování (`shared`, platformní)

```kotlin
interface DekoderObrazku {
    val podporovano: Boolean                         // od B3 true na Androidu i iOS
    suspend fun dekoduj(bajty: ByteArray, cilSirka: Int, cilVyska: Int): VysledekDekodovani
}
sealed interface VysledekDekodovani {
    class Ok(val sirka: Int, val vyska: Int, val jas: ByteArray)   // průhlednost na bílou, EXIF orientace použita
    data object NepodporovanyFormat; data object PrilisVelkeRozmery; data object Poskozeny
    data object CasVyprsel; data object Zaneprazdneno
}
```

| | Android (`ImageDecoder`) | iOS (`CGImageSource`) |
|---|---|---|
| rozměry před alokací | `OnHeaderDecodedListener`: obě strany ≤ 2000 (`MezeRozmeru`, společný kód; do 26. 12. 2026 12 000 a plocha ≤ 40 Mpx), jinak vyhodit vlastní výjimku → `PrilisVelkeRozmery` | `CGImageSource` bez hintu typu; `GetType` ∈ {`public.png`, `public.jpeg`} před čtením vlastností (MPO se odmítá); surové rozměry z `CopyPropertiesAtIndex` před dekódováním, stejné limity |
| dekódování | `setTargetSize` (delší strana ≤ 2048, poměr zachován), `ALLOCATOR_SOFTWARE`, `MEMORY_POLICY_LOW_RAM`, první snímek | `CreateThumbnailAtIndex` (`FromImageAlways`, `WithTransform`, `MaxPixelSize` 2048, `SubsampleFactor` 2/4/8 podle delší strany; při mezi 2000 px vychází 1, jen obrana do hloubky), `Dispatchers.Default` |
| na cíl | `createScaledBitmap(filter = true)` → jas (Rec. 709) nad bílou | kreslení do sRGB RGBA s bílým pozadím a jas Rec. 709 společnou funkcí `jasNadBilou` (ne `DeviceGray`, kvůli shodě s Androidem; Android ji také používá) |
| souběh a čas | **Mutex**: jedno dekódování v procesu; `withTimeout(10 s)` vrátí `CasVyprsel`, ale nativní volání doběhne a zámek drží dál, další pokus dostane `Zaneprazdneno` | totéž |
| chyby | každá výjimka kromě `CancellationException` → `Poskozeny`; do logu jen typ | totéž |

Mez 2000 px na stranu je rozhodnutí autora 26. 12. 2026 (kap. 18): logo se tiskne nejvýš 384 × 240 bodů, větší obrázek nic nepřidá a jen zvyšuje paměť a dobu dekódování. Obrázek nad mez se odmítne podle rozměrů z hlavičky, ještě před dekódováním, s hláškou, co si připravit. Limit 10 MiB na soubor (7.1) zůstává.

Skutečnou ochranou je kontrola hlavičky. Timeout jen odblokuje UI. Dekóduje se jen v hlavním procesu a jen při výběru. Obnova, vydání ani tisk dekodér nevolají.

### 7.3 Převod

- Rámeček 384 × 240, poměr zachován (při Q10 B navíc volba velikosti S/M/L).
- Práh: výchozí Otsu a posuvník „Tmavost“ (při Q6 A navíc režim Fotografie s Floydem–Steinbergem).
- Náhled ukazuje přesně uložené bity. Prázdné nebo téměř černé (> 90 %) logo dostane varování, uložit ale jde.
- Původní obrázek se drží jen v paměti ViewModelu. EXIF a poloha se nikam neukládají.

### 7.4 Stavy editoru loga

```
Necinny ─Vybrat─▶ Vyber ─zrušeno─▶ Necinny
Vyber ─soubor─▶ Cteni ─▶ Dekodovani ─Ok─▶ Uprava(tmavost, nahled)
Cteni/Dekodovani ─chyba─▶ Chyba(PrilisVelkySoubor|NepodporovanyFormat|PrilisVelkeRozmery|Poskozeny|CasVyprsel|Zaneprazdneno) ─OK─▶ Necinny
Uprava ─Uložit─▶ Ukladani ─Ok─▶ Necinny │ ─chyba─▶ Uprava + hláška
Uprava ─Zpět─▶ „Zahodit úpravy?“ ─▶ Necinny
Necinny ─Odebrat (potvrzení)─▶ Ukladani ─▶ Necinny
```

Rotace stav zachová. Po zabití procesu se rozpracovaný obrázek ztratí.

## 8. Vlastní text a UI

### 8.1 Rozsah

| | Konec | Hlavička (jen Q4 A) |
|---|---|---|
| odstavců | 0–8 | 0–3 |
| znaků celkem | 500 | 150 |
| výstupních řádků (58 mm) | 16 | 4 |
| na odstavec | 1–200 znaků | totéž |
| nový odstavec | M, netučně, střed | totéž |

Při uložení se ořežou okraje odstavce a mezery na koncích řádků, CRLF a CR se převedou na LF a prázdné odstavce se vypustí.

### 8.2 Nastavení › Účtenka (hlavní proces, oba buildy, `TRASY_BEZ_ZKOUSKY`)

```
Účtenka
 ├─ Logo          [náhled 1 bit]  Vybrat obrázek · Odebrat      (skryto při podporovano = false)
 ├─ Text na konci [karty odstavců]  + Přidat odstavec   · řádků X / 16
 ├─ Náhled        „VZOR – NENÍ DOKLAD“ nahoře i dole, číslo „VZOR“, blok EET „VZOR“; aktuální prodejce
 └─ Uložit
Karta: víceřádkové pole · [S|M|L] · [B] · [⇤|↔|⇥] · Smazat · počítadlo
```

- Náhled používá stejné `Rozvrzeni` jako účtenka. Nic nezapisuje do `vydana_uctenka` ani do řady (test).
- Uložení je výslovné, odchod s neuloženými změnami vyvolá dialog. Logo se ukládá zvlášť (7.4).
- **Nápověda editoru:**
  - zápis v rejstříku nebo evidenci (kap. 2);
  - „Změna se projeví i na kopiích dřívějších účtenek.“ (bz D5);
  - u znaku mimo sadu hláška s pozicí;
  - poznámka o době tisku (6.2).
- Při Q10 B navíc: šipky ↑↓, velikost loga, „Vytisknout vzor“ (vzor stejně označený jako náhled, bez zápisu) a odhad doby ze `zmerenoBps`.

### 8.3 Údaje prodejce (UV0)

- Popisky a trvalé nápovědy podle kap. 2. IČO je povinné a má kontrolní číslici.
- Hláška bez IČO: „Doplňte IČO. Je povinné na účtence (zákon o ochraně spotřebitele § 16), bez něj nejde údaje uložit.“ Platí i při pouhé změně účtu pro QR (ke 5) a i v onboardingu.
- Obrazovka Účtenka u instalace bez IČO ukáže upozornění s odkazem do Údajů prodejce. Účtenka se vydá. Ve zkoušce se upozornění nezobrazí.

### 8.4 Přechod z `text_paticka` (UV1b)

- Pole patičky zmizí z Údajů prodejce. Formulář `text_paticka` předává beze změny.
- Editor otevřený bez klíče konce předvyplní jeden odstavec z `text_paticka`.
- **První `ulozTexty` v téže transakci zapíše klíč a přes `ulozitProdejce` nastaví `text_paticka = NULL`.** Bez nového dotazu, koder ověří proti `kontrola-sql`. Stará hodnota se tak nevrátí ani po poškození klíče, ani po obnově.
- Do prvního uložení zůstává obsah účtenek beze změny; patička je jen nově ohraničená pevnými oddělovači (kap. 5).

## 9. Zkouška, PLAYGROUND

- **Zkouška (Q7 A):** zkušební DB klíče vzhledu nemá a trasa ve zkoušce není. Pojistka: graf zkoušky předá `EvidenceUctenekDb(cistVzhled = false)`, takže `Vydani.vzhled = ZADNY`. Test v `GrafyProvozuTest` a `ZkusebniVytiskTest`. Důvod: výtisk s pravým logem by víc připomínal účtenku (`45` kap. 3.4).
- **PLAYGROUND:** vlastní DB a vlastní vzhled. Upozornění zůstávají první a poslední.

## 10. Záloha, obnova, soukromí, log

- **Záloha:** klíče jsou v `pokladna.db`, formát `41` v1 se nemění.
- **Obnova:** `ZnameKliceNastaveni` se rozdělí na `znamyKlic(klic)` a `platnaHodnota(klic, hodnota)`. Úpravy:
  - `ZnameKliceNastaveniJvmTest` už nevolá `znamy(klic, "1;x")`;
  - `PripravaObnovy` známý klíč vzhledu s neplatnou hodnotou smaže a započítá do **vlastního** počtu `zahozenyVzhled`, ne mezi neznámá nastavení;
  - náhled obnovy ukáže „Vzhled účtenky ze zálohy nejde použít, po obnově ho nastavte znovu“;
  - dekodér obrázků se nevolá.
- **`PRIVACY.md` (cs, en, `zasady.md`):** „Logo a texty účtenky jsou uložené v aplikaci a v záloze a jsou i v každém sdíleném PDF a výtisku účtenky. Texty mohou obsahovat vaše kontaktní údaje. Původní obrázek ani jeho metadata (EXIF, poloha) se neukládají.“
- **Log:** jen typ chyby, název klíče a rozměry loga.

## 11. Model hrozeb

| Hrozba | Opatření | Zbytek |
|---|---|---|
| Škodlivý obrázek | allowlist magických bajtů (PNG, JPEG), 10 MiB, rozměry z hlavičky před alokací, `setTargetSize`, Mutex, jen hlavní proces, jen při výběru | chyba systémového dekodéru; bez `isolatedProcess` (přijato, `43` R3) |
| Upravená záloha | totální kodek, limity před parsováním, neplatné → smazat a započítat | – |
| Bajty ESC/POS z textu | `ZnakyUctenky`; rychlý režim posílá jen 0x20–0x7E; rastr posílá pixely | – |
| Napodobení povinných údajů textem (falešný POK, „KOPIE“) | pevné oddělovače kolem textu, pevné pořadí, upozornění první a poslední, POK jen na pevném místě | **logo** může napodobit cokoli (text v obrázku); odpovědnost prodejce, upozornění v README a aplikaci; Q11 |
| Zkouška vypadá jako účtenka | `cistVzhled = false` | – |
| Únik do logu | kap. 10 | – |

## 12. Testy

| Sada | Kde | Obsah |
|---|---|---|
| `ZnakyUctenkyTest` | core common | všechny povolené kódové body → ASCII bez `?`; odmítnuté vektory: U+202E, U+2066, U+200B, U+FEFF, U+00AD, U+0085, U+00A0, U+2028, U+2029, VT, FF, cyrilské „А“, hebrejské písmeno, U+0301, emoji, osamocený surogát |
| `KodekVzhleduTest` | core common | round-trip; neplatná hodnota pro každý klíč; délka nad limit před parsováním; `n` se znaménkem, úvodní nulou nebo 4 číslicemi; nekanonický base64; nenulové výplňové bity; `T2`/`L2` → `null`; **fuzz** (náhodné řetězce a mutace platných: nikdy výjimka) |
| `ValidaceVzhleduTest` | core common | ořez, CRLF, prázdné odstavce, 16 výstupních řádků a 500 znaků na hranici |
| `PrevodLogaTest` | core common | Otsu, posun tmavosti, průhlednost, poměr stran, prázdné a černé logo |
| `SestaveniUctenkyTest` | core common | pořadí 2a a 11 s oddělovači; **KOPIE a obě upozornění PLAYGROUND jsou první a poslední řádek i s logem a s maximem textu**; záložní patička; `T1` bez odstavců; poškozená hodnota → prázdný konec bez záložní hodnoty; `ZADNY` |
| `RozvrzeniTest`, `TextovaUctenkaTest` | core common | šest stylů, LF, prázdné řádky (sloučení); rychlý režim bez loga, zarovnání mezerami |
| `EvidenceUctenekKontrakt` | core common + jvm | vzhled ve stejné transakci; `cistVzhled = false`; poškozený vzhled nezabrání vydání |
| `VzhledUctenkyServiceTest` | core jvm | `ulozTexty` atomicky i s `text_paticka = NULL`; `JEN_OVERENI` |
| `ObnovaKliceTest`, `ZnameKliceNastaveniJvmTest` | core | platné projdou; neplatné se smažou a započítají do `zahozenyVzhled`, ne mezi neznámé |
| `ValidaceProdejceTest` | core common | kontrolní číslice IČO; `ico = null` projde; **`zalozUkazkovaData` projde** |
| `GrafyProvozuTest`, `ZkusebniVytiskTest` | shared | zkouška: `cistVzhled = false`, žádné logo ani text, žádné upozornění na IČO |
| snapshot `PrvekPdf` | shared | účtenka s logem, S/M/L, tučným a zarovnáním |
| rastr | shared host | bity loga v pruhu = data loga |
| ViewModely | shared common | formulář prodejce (IČO povinné, hláška), editor (limity, neuložené změny, chyby), stavy 7.4, `Zaneprazdneno`, náhled bez zápisu |
| `DekoderObrazkuAndroidTest` | androidDeviceTest | PNG s hlavičkou 30 000 × 30 000, hranice 2000 / 2001 px na stranu (od 26. 12. 2026, kap. 18), useknutý JPEG, nepovolené formáty podle bajtů, EXIF otočení, průhledné PNG, 10 MiB + 1 B, dvě souběžná dekódování |
| manifest | `tools/ci` / ruční | sloučený manifest bez oprávnění k médiím (bz D6) |
| ruční (S5) | referenční tiskárna | čitelnost S, logo, doba tisku s logem a 16 řádky, rychlý režim |

## 13. PR, pořadí, agenti

| PR | Větev | Obsah | Agenti |
|---|---|---|---|
| **UV0** | `feat/udaje-prodejce` | popisky a nápovědy, IČO povinné ve formuláři, kontrolní číslice v `ValidaceProdejce`, upozornění na obrazovce Účtenka (ne ve zkoušce), test ukázkových dat | koder sonnet, tester sonnet, oponent krátce, kontrolor-eet krátce |
| UV1a | `feat/uctenka-texty-jadro` | core: model, `ZnakyUctenky`, kodek, validace, `VzhledUctenkyService`, čtení v `EvidenceUctenekDb` (`cistVzhled`), `SestaveniUctenky`, `Rozvrzeni`, `TextovaUctenka`, rozšíření mapování na ASCII, `ZnameKliceNastaveni`, `PripravaObnovy` | koder sonnet, **tester opus** (kodek, fuzz, obnova), oponent, **bezpecak**, kontrolor-eet krátce |
| UV1b | `feat/uctenka-texty-ui` | shared: styly v `RozmeryVystupu`, PDF, náhled, rastr; Nastavení › Účtenka (text, náhled VZOR); přesun patičky; graf zkoušky; `PRIVACY.md` | koder sonnet, tester sonnet, oponent, bezpecak krátce, designer |
| UV2 | `feat/uctenka-logo` | core: `LogoUctenky`, kodek, `PrevodLoga`, `Radek.Obrazek`; shared: magické bajty, `DekoderObrazku` (Android; iOS `podporovano = false`), editor loga, kreslení, test manifestu | **bezpecak povinný**, oponent, koder sonnet, **tester opus** (dekodér), designer |

- **Pořadí (Q8 A):** UV0 hned, nezávisle na tisku. Pak PT1 → PT2a → PT2b → PT3 → **UV1a → UV1b → UV2**. PT4 se souběžně s UV1b nesmí dotknout obrazovky Účtenka.
- **`47`:** rozsah PT1–PT4 se nemění. S PT1 se čeká jen nová větev `Obrazek` v `PrvekVystupu` v UV1b/UV2. Mapování rychlého režimu rozšíří UV1a.
- **iOS:** všechno kromě `DekoderObrazku` je společné. Logo obnovené ze zálohy se na iOS vykreslí; iOS dekodér je hotový v B3 (kap. 18, `53` kap. 6.7).

## 14. Dopady na další dokumenty (po schválení)

- `34` kap. 6.2 podle kap. 5; [R-A] uzavřít citací ZOS § 16; kap. 3.2: `text_paticka` je záložní hodnota do prvního uložení; U2: kopie ukazuje i aktuální logo a text.
- `17`: nový oddíl **„Účtenka“** s odkazy na `04` kap. 3.6, `03` kap. 3.5, `34` kap. 6.2 a 9.3 a `51` kap. 2 a 5 (náležitosti podle ZOS, EIČ nikdy, POK jen informativně, vlastní text mimo povinné řádky).
- `12` fáze 4, ř. 123 „texty účtenky“ → `51` UV0, UV1a, UV1b, UV2.
- `47` kap. 7.1 a 6.2: rychlý režim bez loga, rozšířené mapování.
- `43` kap. 2.4: `znamyKlic` / `platnaHodnota`, počet `zahozenyVzhled`.
- `13`, `CLAUDE.md`: beze změny.

## 15. Otázky pro autora

**Rozhodnuto autorem 22. 12. 2026:** u všech otázek Q1–Q11 platí doporučená varianta (uvedená jako první); varianty níže ponechány pro historii.

- **Q1 IČO a zápis v rejstříku**
  - (A) IČO povinné ve formuláři s kontrolní číslicí (ZOS § 16 ho vyžaduje), DB beze změny; zápis v rejstříku nebo evidenci nápovědou do textu na konci (Recommended);
  - (B) jako A a navíc samostatné pole „Zápis v rejstříku / evidenci“ pod adresou;
  - (C) IČO nepovinné, jen upozornění.
- **Q2 Úložiště loga a textů**
  - (A) `nastaveni`, bez změny schématu a formátu zálohy (Recommended);
  - (B) schéma v3 s tabulkou;
  - (C) soubory a záloha v2.
- **Q3 Formátování textu**
  - (A) odstavce S/M/L, tučné, zarovnání; malé písmo ověří S5 (Recommended);
  - (B) jen M/L, tučné, zarovnání;
  - (C) markup v jednom poli.
- **Q4 Text pod hlavičkou**
  - (A) ne, jen logo nahoře a text na konci (Recommended);
  - (B) ano, max. 3 odstavce / 4 řádky.
- **Q5 Logo v rychlém tisku bez diakritiky**
  - (A) vynechat (Recommended);
  - (B) tisknout rastrem (asi +12 s);
  - (C) volba obsluhy.
- **Q6 Převod loga**
  - (A) jen práh s automatickým nastavením a posuvníkem tmavosti (Recommended);
  - (B) navíc režim Fotografie (rastrování).
- **Q7 Logo a text ve zkoušce**
  - (A) ne (Recommended);
  - (B) ukázkové logo a text.
- **Q8 Kdy**
  - (A) UV0 hned, UV1a → UV1b → UV2 po PT3 (Recommended);
  - (B) vše až po PT3;
  - (C) vše až po vydání 0.3.0.
- **Q9 Formáty obrázku loga**
  - (A) jen PNG a JPEG (Recommended);
  - (B) navíc WebP a HEIC (fotky z iPhonu bez převodu, větší plocha dekodérů).
- **Q10 Zjednodušení editoru: velikost loga S/M/L, šipky ↑↓ u odstavců, „Vytisknout vzor“, odhad doby tisku ze změřené rychlosti**
  - (A) vše vypustit; místo odhadu statická poznámka a počítadlo řádků (Recommended);
  - (B) vše ponechat;
  - (C) ponechat jen vybrané.
- **Q11 Ochrana proti vlastnímu textu, který napodobí povinné údaje („EET POK: …“, „KOPIE“)**
  - (A) jen pevná struktura: oddělovače kolem textu, pevné pořadí, upozornění první a poslední (Recommended);
  - (B) navíc nezávazné varování v editoru u vyhrazených slov (POK, FIK, BKP, PKP, EET, KOPIE, NEPLATNÝ DOKLAD, TESTOVACÍ PROSTŘEDÍ, ZKUŠEBNÍ, VZOR, Doklad č., CELKEM, STORNO) a u řádků jen z `=`, `-`, `_`;
  - (C) tyto texty odmítnout.

## 16. Upřesnění při realizaci UV1a (23. 12. 2026)

Odchylky a upřesnění proti kap. 3–13, bez změny schématu DB a formátu zálohy:

- **Rozsah modelu:** `VzhledUctenky` má zatím jen `konec` a `poskozeno`. Logo (`LogoUctenky`, `Radek.Obrazek`, `KLIC_LOGO`, `PrevodLoga`) přidá UV2. Text pod hlavičkou (`KLIC_HLAVICKA`, `MistoTextu.HLAVICKA`) se podle Q4 A nedělá. `MistoTextu` má jen `KONEC` a nese limity 8 odstavců, 500 znaků a 16 řádků.
- **Umístění:** `VzhledUctenkyDb` je v `core.vydani` vedle `EvidenceUctenekDb`, služba je `PokladnaCore.vzhledUctenky`. Příznak `cistVzhled` prochází přes `OtevreniParametry.cistVzhled`, výchozí `true`. Graf zkoušky ho nastaví na `false` v UV1b (`ModulyProstredi.kt`).
- **Znaky (6.3):** `·` se v ASCII mapuje na `-`, ne na `.` (zachované chování PT1, řádek „IČO … · Neplátce DPH“). `€` je povolené a mapuje se na `EUR`.
- **Validace (6.2):** výstupní řádky se počítají stejným `Rozvrzeni` s měřidlem v kódových bodech (S 40, M 32, L 22). Je to odhad: široká písmena v proporcionálním písmu rastru a náhrady v ASCII (`€`→`EUR`) mohou dát víc řádků. Ověří S5. Chyby znaků se hlásí nejvýš u prvních 20 výskytů.
- **Chyby DB při čtení vzhledu (4.3, oponent D1, tester):** „vzhled nikdy nezpůsobí chybu vydání“ platí pro **obsah** hodnoty. Chyby SQLite (poškození, I/O, zavřená DB) se při čtení klíče nepolykají a jdou do brány DB jako u ostatních dotazů, jinak by se poškození nenahlásilo a po automatickém rollbacku SQLite by se porušila atomicita vydání.
- **Obnova (kap. 10, oponent D2):** neplatná hodnota klíče konce se při obnově **přepíše na `T1`** (výslovně prázdné), ne smaže. Smazáním by se vrátila stará `text_paticka` jako záložní hodnota (porušení 8.4). Jiný neplatný klíč vzhledu bez záložní hodnoty (logo v UV2) se smaže. Počet jde do `VysledekObnovy.zahozenyVzhled`; hlášku ukáže výsledek obnovy (ne náhled, `NahledObnovy` ho nemá), UV1b.
- **Záložní patička (4.3, bezpecak):** `text_paticka` se jako záložní odstavec použije, jen když všechny znaky splní `ZnakyUctenky.povolen`; jinak je konec prázdný.
- **Zbytkové riziko (kap. 11):** vlastní text z řádku pomlček nebo `=` v rychlém režimu vypadá jako pevný oddělovač nebo rámeček upozornění. Upozornění jsou dál první a poslední a POK je na pevném místě; přijato podle Q11 A.
- **Pro UV1b:** formulář prodejce nemá po odebrání pole `text_paticka` přepisovat hodnotou načtenou před `ulozTexty` (oponent D2); provizorní mapování nových `StylRadku` v `shared` (`// UV1b: vlastní velikost`) nahradit skutečnými velikostmi.

## 17. Upřesnění při realizaci UV1b (23. 12. 2026)

- **Velikosti (6.1):** S = 7,5 b PDF / 18 px rastr, M = 9 / 22, L = 12 / 30; `VELKY` = L netučně, `NADPIS` = L tučně. Dnešní NORMAL/NADPIS se nemění. Náhled v Compose má jen přibližné velikosti (14 / 16 / 22 sp).
- **Náhled VZOR (8.2):** řádky se rozvrhují přes `Rozvrzeni` na 58 mm stejnou kapacitou jako `ValidaceVzhledu` (S 40, M 32, L 22 znaků) a vykreslují se bez zalamování Compose, písmo se odvodí z šířky „papíru“. Počet řádků vlastního textu ve vzoru se tak rovná počítadlu „řádků X / 16“ (test). Ostatní náhledy (obrazovka Účtenka) zalamují dál podle displeje. Vzor je jen na obrazovce, nejde tisknout ani sdílet.
- **Editor:** zarovnání se volí textem „Vlevo | Střed | Vpravo“ místo symbolů ⇤ ↔ ⇥ (písmo na obou platformách, čitelnost venku). Po uložení editor zůstává otevřený s pruhem „Text na konci účtenky je uložený“. Poškozený text jde uložit i prázdný. Vstup pole je kvůli obraně ořezán na 2 000 znaků; nad limit 200 editor hlásí chybu, nic tiše nezkracuje. Neviditelné, řídicí a bidi znaky se v chybě ukazují jako `U+XXXX`.
- **iOS:** gesto zpět od okraje neuložené změny nehlídá (stejně jako obrazovka QR; společný back handler by potřeboval novou závislost `ui-backhandler`). Hlídá se tlačítko ← v hlavičce. Řeší fáze „iOS release“.
- **Patička (8.4):** pole zmizelo z Údajů prodejce i z prvního nastavení. Formulář ukládá přes `ulozProdejce(udaje, ponechatPaticku = true)`: `text_paticka` se přečte a zapíše v téže transakci, takže formulář otevřený před uložením textu starou patičku nevrátí. Ukázková data zkoušky ukládají dál bez příznaku (`null`).
- **Zkouška (9):** `ModulyProstredi` předává `cistVzhled = cistVzhledUctenky(overene)` (vypnuto jen pro `Provoz.ZKUSEBNI`); napojení hlídá zdrojový test `ZapojeniVzhleduZkouskyTest`. Řádek „Účtenka“ v Nastavení se ve zkoušce nezobrazuje a trasa je v `TRASY_BEZ_ZKOUSKY`.
- **Obnova (10):** hláška „Text na konci účtenky ze zálohy nešel použít…“ je ve výsledku obnovy (`ObnovaObsah`), ne v náhledu.
- **Služba ve zkoušce (bezpecak, drobné):** `Jadro.vzhledUctenky` nemá obal pro zkušební proces jako `zalohaProUi`; ve zkoušce ho nic nevolá (trasa uzavřená, výtisk `cistVzhled = false`). Ponecháno.
- **Rozhodnutí autora 23. 12. 2026 (UX editoru):** po uložení editor zůstává otevřený s pruhem „uloženo“; odstavec se maže bez potvrzení; náhled VZOR je vždy rozbalený; zarovnání se volí textem Vlevo | Střed | Vpravo.

## 18. Upřesnění při realizaci UV2 (23. 12. 2026)

- **Rozhraní dekodéru (7.2):** `DekoderObrazku.dekoduj(bajty)` bez cílových rozměrů; výsledek je už zmenšený do rámečku 384 × 240 (`PrevodLoga.cilovaVelikost`). Společný obal `BezpecnyDekoder` ověří magické bajty (jen PNG a JPEG) ještě před platformou, drží Mutex (`tryLock` → `Zaneprazdneno`), `withTimeout(10 s)` → `CasVyprsel` a každou chybu včetně `Error` (OOM) převede na `Poskozeny`; `CancellationException` z platformy bez zrušení volajícího je také `Poskozeny`. Dekódování běží ve vlastním scope, takže po timeoutu nebo zrušení drží zámek dobíhající nativní volání.
- **Android:** místo `setTargetSize` je `setTargetSampleSize` (mocnina dvou, delší strana ≤ 2048; JPEG škálované IDCT, PNG vynechání řádků) a pak zmenšení po krocích nejvýš 2× (bilineárně) na cílovou velikost. Meze z hlavičky do 26. 12. 2026 12 000 / 40 Mpx, od té doby 2000 px na stranu (viz níže); podvzorkování pak vychází 1 a zůstává jen jako obrana do hloubky.
- **Velikost loga:** obrázek menší než rámeček se do něj zvětší (zachovaný poměr stran). Pod logem není pevná mezera (jen řádkování dalšího textu). Obojí ověří S5. Logo širší než papír tiskárny (profil pod 384 bodů) se zmenší na šířku papíru (nejbližší soused, bez filtrace); na 58 mm zůstává 1 : 1; y loga se zaokrouhluje nahoru.
- **Převod:** Otsu; obrázek s rozpětím jasu pod 32 úrovní se bere jako jednobarevný (prázdné nebo celé černé logo, posuvník nemá vliv).
- **Poškození:** `VzhledUctenky.poskozeneLogo` je oddělené od `poskozeno` (text na konci); poškozené logo jde v editoru odebrat.
- **Editor:** Úprava loga je celoobrazovkový režim v téže trase se samostatným `LogoViewModel`; Zpět a dialog „Zahodit úpravy?“ patří jen jí. Uložení počítá logo z jasu a aktuální tmavosti. Chyba čtení souboru (`NeplatnyCil`, `Chyba`) dává hlášku jako poškozený obrázek. Výběr jen `FileKitType.Image`, bez kamery; čtení `precti(zdroj, 10 MiB)`; bajty souboru ani jas se neukládají (`SavedStateHandle`, soubor) a URI ani název se nelogují. *(Aktualizace B3: iOS dekodér je hotový, sekce loga je na iPhonu dostupná stejně jako na Androidu; do B3 byla na iOS skrytá, `podporovano = false`.)*
- **Zbytková rizika (kap. 11, bezpecak):** progresivní JPEG do 40 Mpx může v libjpeg držet ~100 MB nativní paměti; na slabém zařízení může systém hlavní proces zabít (DoS, který si obsluha způsobí sama; fronta EET je odolná; od 26. 12. 2026 mez 2000 px, nejvýš 4 Mpx). iOS `cgObrazek` v PDF: opraveno v B3 (buffer vlastní CoreGraphics), zbytkové riziko odpadá. Při tažení posuvníku vzniká na hlavním vlákně bitmapa náhledu i vzoru – plynulost ověřit na Motorole (S5).
- **Rozhodnutí autora 23. 12. 2026 (UX editoru loga):** po chybě obrázku jde vybrat jiný až po „OK“; posuvník Tmavost jen tažením (bez tlačítek − a +); Zpět v Úpravě loga se ptá vždy.

### Realizace B3: logo na iPhonu (25. 12. 2026, `feat/ios-logo`)

- **Výběr a dekodér:** viz 7.1 a 7.2. Rozhodnutí autora Q1 A (ze Souborů) a Q2 A (jen PNG a JPEG). `DruhSouboru` (výchozí `LIBOVOLNY`, za běhu se nemění); na iOS `OBRAZEK_LOGA` = {PNG, JPEG}, prázdný seznam typů spadne na `UTTypeImage` (picker bez typů nikdy). Android beze změny (`FileKitType.Image`). V iOS dekodéru se nelogují URL, název, vlastnosti ani EXIF.
- **PDF:** oprava `cgObrazek` v `PdfUctenkyIos` (buffer vlastní CoreGraphics, `CGBitmapContextCreate(null, …)`, zápis po řádcích podle bytesPerRow) s kontrolou délky řádku loga; pinovaný buffer Kotlinu tím odpadá.
- **Přijatá a zbytková rizika iOS:**
  - Bez `CGImageSourceSetAllowableTypes`: volba platí pro celý proces (iOS 17.2+), pro jeden zdroj až iOS 27. Typ hlídá `GetType` a allowlist magických bajtů v `BezpecnyDekoder`.
  - ImageIO je útočná plocha: parsery metadat běží dřív než kontrola mezí. Zmírnění: kontrola typu a mezí, Mutex a timeout v obalu.
  - ImageIO nepozná useknutý PNG nebo JPEG: vrátí `Ok` s neúplným obrázkem, kdežto Android vrací `Poskozeny`. Obsluha to vidí v náhledu před uložením.
  - MPO (`public.mpo-image`) se odmítá, rozdíl proti Androidu. **Ověřit ručně HDR JPEG z iPhonu.**
  - Paměť: velký nebo prokládaný PNG až ~160–320 MB přechodně (`SubsampleFactor` pomáhá hlavně u JPEG). Na slabším iPhonu může systém proces ukončit; fronta EET je odolná. *(Od 26. 12. 2026 mez 2000 px, nejvýš 4 Mpx.)*
- **Kritické testy (tester, opus):** fuzz PNG a JPEG (pevný seed), dekompresní bomby 30 000 × 30 000, velký JPEG a velký PNG v limitu (`DekoderObrazkuIosKritickyTest`); základní testy v `DekoderObrazkuIosTest`; hodnoty jasu 0/255/54/182/18 ve společném `JasLogaTest`.
- **Zbývá:** ruční ověření na iPhonu (Soubory, logo, náhled, tisk a PDF), včetně HDR JPEG a velkého PNG.

### Rozhodnutí autora 26. 12. 2026: mez rozměrů loga a nápověda (`feat/logo-mez-rozmeru`)

- **Zadání:** nenačítat zbytečně velké obrázky a říct obsluze, co si připravit.
- **Nápověda v editoru** (sekce Logo u „Vybrat obrázek“, před výběrem souboru, jen kde je výběr dostupný): „Ideálně 384 × 240 px, černobílý obrázek ve formátu PNG. Nejvýš 2000 px na každou stranu.“
- **Mez:** šířka i výška nejvýš **2000 px** (`MezeRozmeru.MAX_STRANA`, společný kód pro Android i iPhone). Mez plochy odpadá (2000 × 2000 = 4 Mpx). Kontrola podle rozměrů z hlavičky **před dekódováním** jako dosud (Android `OnHeaderDecodedListener`, iOS `CGImageSourceCopyPropertiesAtIndex`). Nad mezí `PrilisVelkeRozmery` s hláškou „Obrázek má víc než 2000 px na stranu. Ideálně 384 × 240 px, černobílý obrázek ve formátu PNG.“ Limit 10 MiB na soubor beze změny. Podvzorkování (`vzorek`, 2048) zůstává jako obrana do hloubky.
- **Dopad:** fotku z fotoaparátu nebo velký snímek obrazovky je nutné před výběrem zmenšit. Dekompresní bomby se dál odmítají před alokací.
- **Testy:** hranice `MezeRozmeru` (2000 projde, 2001 ne, 0, záporné, `Int.MAX_VALUE`) v `BezpecnyDekoderKritickyTest`; iOS `DekoderObrazkuIosTest` a `DekoderObrazkuIosKritickyTest`, Android `DekoderObrazkuAndroidTest` a `DekoderObrazkuAndroidKritickyTest` s hranicí 2000 / 2001 (plný PNG 2000 × 2000 → `Ok`, 2001 × 1 a 1 × 2001 → `PrilisVelkeRozmery`; na Androidu 2001 z hlavičky PNG i JPEG); texty a pořadí dosazených čísel v `LogoTextyRozmeruZdrojTest`; bomby 30 000 × 30 000 beze změny.
