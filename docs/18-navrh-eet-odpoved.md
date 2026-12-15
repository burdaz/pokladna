# 18 – Návrh: parser odpovědi FS (PR 3a `fix/eet-odpoved`, E1–E4)

**Verze 2, 12. 12. 2026 – SCHVÁLENO autorem 12. 12. 2026 (v2), implementováno v PR 3a; kap. 4 změněna 14. 12. 2026 podle `28` F11 (pořadí kontrol, `PODPIS_NEOVEREN`)** (O1 A, O2 A, O3 A, O4 B, O5 B, O6 A, O7 A, O8 A; kap. 10). Po review diffu přibylo rozhodnutí autora a odchylky implementace od textu níže (kap. 11). Verze 2 zapracovává 2. kolo review (`oponent` 1–10, `bezpecak` 1–8). Změny oproti v1 jsou v kap. 0.

Rozsah: nálezy E1–E4 z `16` kap. 10, rozhodnutí R28 a zpevnění `MiniXml` (parser, na kterém E1–E4 stojí). E5 (`priprav`/`odesli`, `withTimeoutOrNull`, typované výjimky podpisu) patří do PR 3b, E6 (transport) do PR 3c. Zde jsou jen rozhraní, na která navážou (kap. 8).

Závazný rámec: `CLAUDE.md` (EET – pravidla), `16` kap. 5.1–5.3, R17, R20, R28, R29; ROZH kap. 3.4, 3.5; XSD `EETXMLSchema.xsd` v4.1 (`OdpovedType`).

Omezení:

- beze změny `eet/build.gradle.kts`, `shared/build.gradle.kts` a šablon `EetXml`;
- bez nových závislostí, v `commonMain` žádné JVM API;
- diagnostický spike (`shared/.../App.kt:243–244`) používá jen `pokus.durationMillis`, `pokus.requestBytes` a `pokus.result.toString()`. Třída `Pokus` se proto nemění a `shared` se přeloží bez úprav.

---

## 0. Změny ve v2

- **`MiniXml` zpevněný (kap. 3.1, bezpecak 1–2, oponent 1, 6):**
  - lineární tokenizér bez regexu;
  - striktní gramatika tagu a shoda celého QName u koncového tagu;
  - neznámá entita a znakový odkaz mimo XML Char vedou na výjimku;
  - limity hloubky, počtu prvků, počtu atributů a délky jména entity;
  - nerekurzivní `descendants`;
  - zprávy výjimek bez obsahu vstupu.
- **`parse` nikdy nevyhodí výjimku** a kontroluje délku těla (`TELO_PRILIS_VELKE`). Neočekávaná výjimka vede na `NeplatnaOdpoved(STRUKTURA)` (kap. 3.0).
- **Čísla a masky** jen ASCII `[0-9]` přes `matchEntire`. Ořez jen `[ \t\r\n]`, délka se kontroluje před regexem. Kód chyby jen v kanonickém tvaru (`-0`, `008`, `+3` vedou na `STRUKTURA`) (kap. 3.3, bezpecak 5).
- **`dat_prij`** se přijme jen v letech 2020–2099 (kap. 3.3, bezpecak 6).
- **Fault:** hledají se jen přímé děti. Dvojí `faultcode` nebo `faultstring`, případně `faultcode` současně s `Code/Value`, vede na `STRUKTURA` (kap. 3.4, bezpecak 7, oponent 4).
- **Varování:** nejvýš 10, příznak `varovaniZkracena` (bezpecak 7).
- **Očištění textů** rozšířeno (C1, bidi, BOM, osamocené surrogáty) a zkracuje se po kódových bodech. `popis` max. 200 znaků, text Faultu se ořezává až po spojení (kap. 3.6, bezpecak 4, oponent 7, 8).
- **`-ff` bez ohledu na velikost písmen** (kap. 4, oponent 2).
- **Testy doplněné** (kap. 7, oponent 3, bezpecak 1, 5). Výkonnostní testy mají limit 1 s na vzor na JVM i na iOS simulátoru (kap. 11).
- **Kap. 9 doplněna** o body pro dokumentaristu (bezpecak 3, oponent 9, 10).
- **Otázky (kap. 10):** zapracovány názory obou reviewerů, nová O7 (rozsah PR).

---

## 1. Cíl

Parser dává `core` úplný a typovaný obraz odpovědi. Rozhodnutí o tržbě (POTVRZENA/CEKA/ODMITNUTA) a blokace dělá dál `core` (`16` kap. 5.2).

Zásady:

1. **`Prijato` jen s důkazem:** syntakticky platný POK, platné a věrohodné `dat_prij`, právě jedno `Potvrzeni` a nic sporného.
2. **`Odmitnuto` jen z jednoznačné `Chyby`** s kanonickým kódem, nebo z jednoznačného `Fault` s druhem Client nebo nerozpoznaným (R20, R28).
3. **Sporná, poškozená nebo nečekaná odpověď se zopakuje:** `NeplatnaOdpoved` nebo `Nedoruceno`, tržba zůstává `CEKA`. Opakování se stejnými Daty je bezpečné díky deduplikaci FS (`01` kap. 3).
4. **Parser kontroluje jen to, co nezávisí na prostředí a na odeslané zprávě:** formát POK, `dat_prij`, kód chyby, boolean `test`, strukturu. Shodu `uuid_zpravy`, `test` a `-ff` proti prostředí a kód 0 u ostré zprávy kontroluje `core`.
5. **Parser je odolný proti nepřátelskému vstupu:** lineární čas, omezená paměť i hloubka, nikdy nevyhodí výjimku. Pád nebo zaseknutí parseru by zastavilo doslání celé fronty.

---

## 2. Typy (`eet/commonMain`, balíček `cz.ok3nko.eet.api`)

```kotlin
sealed interface EetResult {
    /** HTTP status; null jen tehdy, když nepřišla žádná HTTP odpověď (timeout, síť). */
    val httpStatus: Int?
    /** X-Global-Transaction-Id, očištěné, max. 64 znaků (ROZH 5.4). */
    val transactionId: String?

    /** Potvrzení: POK odpovídá EetValidation.POK, dat_prij je platné a věrohodné. UUID ani test proti prostředí parser NEkontroluje. */
    data class Prijato(
        val pok: String,
        val uuidZpravy: String?,          // E1: surové (max. 64 znaků), porovná core
        val datPrij: Long,                // E3: epoch s, rok 2020–2099
        val test: Boolean,                // chybí = false (ROZH 3.4.2.4)
        val varovani: List<Varovani>,     // max. 10 (XSD maxOccurs)
        val varovaniZkracena: Boolean,    // přišlo víc než 10
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Chyba 0 (ověřovací mód). Zda byla zpráva ověřovací, rozhodne core. */
    data class OverenoOk(
        val test: Boolean,
        val uuidZpravy: String?,
        val varovani: List<Varovani>,
        val varovaniZkracena: Boolean,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Chyba −1…−999 a 8: opakovat později. */
    data class DocasnaChyba(
        val kod: Int,
        val text: String,                 // max. 300
        val uuidZpravy: String?,          // v Chybě volitelné (ROZH 3.5.3, příklad 3)
        val test: Boolean,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Chyba s kladným kódem kromě 8 (2, 3, 4, 6, 7, rezervované). Kód 4 rozliší core (R17). */
    data class Odmitnuto(
        val kod: Int,                     // NE nullable: Fault je samostatný typ, Chyba bez kódu je NeplatnaOdpoved
        val text: String,
        val uuidZpravy: String?,
        val test: Boolean,
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** E4: SOAP Fault. Druh určí parser podle R28, dočasnost a odmítnutí rozhodne core (R20). */
    data class SoapFault(
        val druh: DruhFaultu,
        val faultcode: String,            // surový, očištěný, max. 100 znaků; neprázdný (prázdný = NeplatnaOdpoved(STRUKTURA))
        val faultstring: String,          // očištěný, max. 300 znaků
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** E2: odpověď, která porušuje kontrakt, nebo selhání parseru. Tržba zůstává CEKA (core: NEPLATNA_ODPOVED). */
    data class NeplatnaOdpoved(
        val duvod: DuvodNeplatnosti,
        val surovyPok: String?,           // max. 64 znaků, jen tisknutelné ASCII; pro audit (16 kap. 4.6)
        val uuidZpravy: String?,
        val popis: String,                // technický popis bez obsahu těla, očištěný, max. 200
        override val httpStatus: Int,
        override val transactionId: String?,
    ) : EetResult

    /** Odpověď nelze přičíst službě EET: timeout, síť, 3xx, prázdné/příliš velké tělo, ne-XML či ne-SOAP. */
    data class Nedoruceno(
        val duvod: DuvodNedoruceni,
        val popis: String,                // dnešní `reason`; očištěný, max. 200
        override val httpStatus: Int?,
        override val transactionId: String?,
    ) : EetResult
}

enum class DruhFaultu { SERVER, CLIENT, NEROZPOZNANY }
enum class DuvodNeplatnosti { POK_NEPLATNY, DAT_PRIJ_NEPLATNY, STRUKTURA }
enum class DuvodNedoruceni { TIMEOUT, SIT, HTTP, REDIRECT, NENI_XML, TELO_PRILIS_VELKE }

data class Varovani(val kod: Int, val text: String)   // beze změny; neplatný kod_varov = 0, text max. 300
```

Další změny:

- **`EetFormat.parseDateTime(text: String): Long?`:** xsd:dateTime → epoch s, `null` = neplatné (kap. 3.5). Je obecná, bez kontroly věrohodnosti roku; tu dělá parser odpovědi. Implementace vedle `PragueTime` (interní `daysFromCivil`). Funkce je veřejná, protože poslouží i obnově (`16` kap. 6.6.2 krok 6).
- **`MiniXml` / `XmlElement` (internal):** zpevnění podle kap. 3.1. Nové `duplicitniAtributy: Set<String>`: lokální jména, která se v tagu opakují pod **různými** QName (`pok` + `x:pok`). Stejný QName dvakrát je nesprávně utvořené XML, a tedy výjimka. `descendants`/`first` bez rekurze; parser odpovědi je nepoužívá, zůstávají kvůli `GoldenTest`.
- **`EetResponseParser.parse(status: Int, body: String?, transactionId: String?): EetResult`:** signatura beze změny, nikdy nevyhodí výjimku.
- **`EetClient`:**
  - timeout → `Nedoruceno(TIMEOUT, httpStatus = null)`;
  - jiná výjimka → `Nedoruceno(SIT, popis = simpleName + očištěná zpráva)`.

  Výjimka z `parse` už nastat nemůže, takže chyba parseru se nevydává za chybu sítě. Jinak beze změny (zbytek přepíše 3b). `Pokus` beze změny.

---

## 3. Pravidla parseru

### 3.0 Vstup a obálka

```
parse(status, body, txId):                       // celé v try/catch, nikdy nevyhodí
  tx = ocistit(txId, 64, jenAscii = true)
  status in 300..399                    → Nedoruceno(REDIRECT)         // tělo se ignoruje
  body prázdné / jen [ \t\r\n]          → Nedoruceno(HTTP)
  body.length > 65 536                  → Nedoruceno(TELO_PRILIS_VELKE) // obrana do hloubky, E6 v 3c zůstává
  MiniXml.parse: XmlParseException (vč. limitů a DOCTYPE) → Nedoruceno(NENI_XML)
  kořen ≠ Envelope, nebo ≠ 1 přímé dítě Body → Nedoruceno(NENI_XML)
  P = přímé děti Body s lokálním jménem Odpoved nebo Fault (ostatní se ignorují)
  |P| = 0                               → Nedoruceno(NENI_XML)
  |P| > 1                               → NeplatnaOdpoved(STRUKTURA)
  P = Fault                             → soapFault(...)            // 3.4
  P = Odpoved                           → odpoved(...)              // 3.2
catch (e: Exception)                    → NeplatnaOdpoved(STRUKTURA, popis = "interní chyba parseru: " + simpleName)
```

`StackOverflowError` není `Exception`. Nemůže nastat, protože parser i `descendants` jsou iterativní a hloubka je omezená. Hledá se jen strukturálně (Envelope → Body → přímé dítě), ne přes `descendants`. Namespace se nekontroluje, záměrně a v souladu s R28 (D6).

### 3.1 Zpevnění `MiniXml` (bezpecak 1, 2; oponent 1, 6)

| Oblast | Pravidlo |
|---|---|
| Složitost | jeden průchod vstupem, lineární čas; tokenizér tagu a atributů ručně, **bez regexu** (dnešní `ATTR` má na dlouhém tagu bez `=` kvadratický backtracking) |
| Entity | jméno entity ≤ 10 znaků, hledá se `;` jen v tomto okně. Jinak, nebo u neznámé entity → výjimka. Dnešní `indexOf(';')` od každého `&` dává O(n²). |
| Znakový odkaz | `&#[0-9]{1,7};` / `&#x[0-9a-fA-F]{1,6};`, hodnota musí být XML Char (`#x9`, `#xA`, `#xD`, `#x20–#xD7FF`, `#xE000–#xFFFD`, `#x10000–#x10FFFF`). Jinak výjimka (`&#0;`, `&#xD800;`, `&#x110000;`). |
| Tag | `<` QName (S QName S? `=` S? (`"…"` \| `'…'`))* S? `/`? `>`. Cokoli jiného je výjimka: smetí, atribut bez uvozovek (`test=true`), `<` v hodnotě, neuzavřená hodnota. |
| Koncový tag | shoda **celého QName** s otevíracím (dnes jen lokálního jména) |
| Duplicity | stejný QName atributu dvakrát → výjimka; stejné lokální jméno pod jiným QName → `duplicitniAtributy` |
| Limity | hloubka ≤ 32, prvků ≤ 1000, atributů v tagu ≤ 16 (včetně `xmlns*`), délka jména ≤ 64. Překročení → výjimka, vyhodnocená hned při dosažení limitu. |
| Text mimo kořen | jen whitespace, jinak výjimka |
| `XmlParseException` | zpráva = kategorie + pozice, **nikdy obsah vstupu** (dnes `Nepárový tag </$name>`) |
| `descendants`/`first` | iterativní (explicitní zásobník) |
| Beze změny | DOCTYPE/DTD → výjimka (XXE), komentáře, PI a CDATA jako dnes; namespace se neřeší |

Vlastní podepsaný požadavek (`GoldenTest`) i vzory FS musí projít. Limity mají vůči nim několikanásobnou rezervu: hloubka obálky ≈ 7, atributy ≤ 6.

### 3.2 `<Odpoved>`

| Vstup | Výsledek |
|---|---|
| `Hlavicka` > 1, nebo počet `Potvrzeni` + `Chyba` ≠ 1 (obojí, dvakrát, ani jedno) | `NeplatnaOdpoved(STRUKTURA)`, `surovyPok` z prvního `Potvrzeni`, je-li |
| některé lokální jméno z `uuid_zpravy`, `dat_prij`, `pok`, `test`, `kod` je v `duplicitniAtributy` prvku `Hlavicka`/`Potvrzeni`/`Chyba` | `NeplatnaOdpoved(STRUKTURA)` |
| `test` (ořez `[ \t\r\n]`): chybí → `false`; `true`/`1` → `true`; `false`/`0` → `false`; jinak (`TRUE`, `yes`) | jinak `NeplatnaOdpoved(STRUKTURA)` |
| `Potvrzeni` bez `Hlavicka` | `NeplatnaOdpoved(STRUKTURA)` |
| `pok` chybí, nemá délku 39 nebo neodpovídá `EetValidation.POK` (`matchEntire`, bez ořezu) | `NeplatnaOdpoved(POK_NEPLATNY, surovyPok)` |
| `dat_prij` chybí, `parseDateTime` vrátí `null`, nebo rok (UTC) mimo 2020–2099 | `NeplatnaOdpoved(DAT_PRIJ_NEPLATNY, surovyPok = pok)` |
| jinak `Potvrzeni` | `Prijato` |
| `Chyba`: `kod` (ořez `[ \t\r\n]`, délka ≤ 4) neodpovídá `^(0\|-?[1-9][0-9]{0,2})$` | `NeplatnaOdpoved(STRUKTURA)`: `-0`, `008`, `+3`, `1000`, ne-ASCII číslice |
| `kod` = 0 | `OverenoOk` |
| `kod` < 0 nebo = 8 | `DocasnaChyba` |
| `kod` > 0 kromě 8 | `Odmitnuto` |
| `Chyba` bez `Hlavicka` | toleruje se, rozhodne `kod` |
| `Varovani` | jen přímé děti `Odpoved`; prvních 10, zbytek se zahodí a nastaví `varovaniZkracena`; `kod_varov` mimo `^[1-9][0-9]{0,2}$` → 0 |
| pořadí prvků porušuje `xs:sequence` | toleruje se |

`uuidZpravy`: atribut `Hlavicka`, očištěný, max. 64 znaků, bez kontroly formátu (porovnání v `core` odhalí i neplatný).

Kanonický kód je přísnější než maska ROZH (`^-?\d{1,3}$`). Odchylka vede jen na opakování, a hlavně nejde podvrhnout kód 0 (`-0`), který vede na `OverenoOk`.

### 3.3 Čísla a masky (bezpecak 5)

- Všude `[0-9]`, nikdy `\d`. Na K/N a v některých režimech regexu by `\d` propustilo ne-ASCII číslice, `toInt()` je pak přijme.
- Jen `matchEntire` / `matches`, nikdy `find` (`$` u `find` projde i před `\n`).
- Ořez jen `[ \t\r\n]` (xs whitespace collapse), ne `trim()`, který ořeže i NBSP a další Unicode mezery.
- Délka se kontroluje před regexem: POK = 39, `kod` ≤ 4, `kod_varov` ≤ 3, dateTime ≤ 35, `test` ≤ 5.
- `EetValidation.POK` a `DATE_TIME` přepsat na `[0-9]` (`POK` už je hex `[0-9a-fA-F]`, `DATE_TIME` používá `\d`).

### 3.4 `<Fault>` (E4, R28)

Hledají se jen přímé děti `Fault` (oponent 4): `faultcode`, `faultstring`, `Code/Value` a první `Reason/Text`. `faultcode` uvnitř `detail` se ignoruje.

```
faultcode > 1 nebo faultstring > 1                   → NeplatnaOdpoved(STRUKTURA)
faultcode i Code současně                            → NeplatnaOdpoved(STRUKTURA)   // spor 1.1 × 1.2, ne „první vyhrává“
code = faultcode ?: Code/Value (SOAP 1.2, obranně)
code chybí nebo je po ořezu prázdný                  → NeplatnaOdpoved(STRUKTURA)   // rozhodnutí autora 12. 12. 2026
druh(code):
  q = orez(code)                                     // xs:QName: collapse
  casti = q.split(':'); casti.size > 2 → NEROZPOZNANY
  zaklad = casti.last().substringBefore('.')         // soap:Server.Busy → Server
  "Server", "Receiver" → SERVER                       // rozlišuje velikost písmen
  "Client", "Sender"   → CLIENT
  jinak (server, SERVER, VersionMismatch, MustUnderstand, …) → NEROZPOZNANY
```

**Rozhodnutí autora (12. 12. 2026, po review diffu):** SOAP Fault bez kódu nebo s prázdným kódem je `NeplatnaOdpoved(STRUKTURA)` (tržba `CEKA`, opakovat), ne odmítnutí. `NEROZPOZNANY` (→ `Odmitnuto` podle R20) je jen pro přítomný neprázdný, neznámý QName.

Prefix ani jeho namespace se nekontrolují (R28). Na druh nemá vliv HTTP status.

### 3.5 `parseDateTime` (E3)

- Po ořezu `[ \t\r\n]` a kontrole délky ≤ 35 se použije maska `^([0-9]{4})-([0-9]{2})-([0-9]{2})T([0-9]{2}):([0-9]{2}):([0-9]{2})(\.[0-9]{1,9})?(Z|[+-][0-9]{2}:[0-9]{2})$`.
- Rozsahy:
  - měsíc 1–12;
  - den podle měsíce a přestupného roku;
  - hodina 0–23 (bez `24:00:00`);
  - minuta 0–59;
  - sekunda 0–59;
  - offset ≤ ±14:00, minuty offsetu 0–59.
- Zlomky 1–9 číslic se zahodí (D7). `-00:00` = UTC.
- Offset se nekontroluje proti pravidlům `Europe/Prague`: s explicitním offsetem je okamžik jednoznačný.
- Výsledek: `daysFromCivil(y, m, d) * 86400 + h*3600 + min*60 + s − offsetSekund`.
- Věrohodnost roku (2020–2099) kontroluje parser odpovědi, ne `parseDateTime` (bezpecak 6).

### 3.6 Očištění textů (bezpecak 4, oponent 7, 8)

`faultstring`, `faultcode`, text `Chyby` a `Varovani`, `popis`, `surovyPok`, `uuidZpravy` a `transactionId` jsou vstup ze sítě.

1. Nahradit mezerou:
   - C0 (< 0x20), 0x7F a C1 (0x80–0x9F);
   - U+200B–200F, U+202A–202E, U+2066–2069 (bidi a formátovací znaky);
   - U+2028/2029 a U+FEFF;
   - osamocené surrogáty.
2. Sloučit běhy mezer a ořezat okraje.
3. Zkrátit na limit **po kódových bodech** (nikdy nerozdělit pár surrogátů).
4. U `surovyPok`, `uuidZpravy` a `transactionId` (přes `Ocisteni.identifikator`) se znaky mimo 0x20–0x7E nahradí `?`, nic se nezahazuje. Pozměněné UUID se tak nikdy nesloučí s odeslaným (nález N1 testera).

Limity:

| Pole | Limit |
|---|---|
| `text`, `faultstring`, varování | 300 |
| `faultcode` | 100 |
| `popis` | 200 (místo pro prefix `duvod: ` v DB `text` ≤ 300) |
| `surovyPok`, `uuidZpravy`, `transactionId` | 64 |

`core` skládá `text` pokusu u Faultu jako `faultcode: faultstring`. Spojený řetězec (až 402 znaků) ořízne na 300 až po spojení (pozn. pro `core`).

### 3.7 HTTP status vs. tělo (D3)

**O výsledku rozhoduje tělo, status ho jen doplňuje.** Výjimkou je 3xx: Ktor `HttpRedirect` POST nenásleduje, takže 3xx do parseru dorazí už dnes. 3c nastaví `followRedirects(false)` výslovně. Proto:

- 200 + Fault → `SoapFault`;
- 500 + `Odpoved` → podle obsahu;
- 4xx/5xx s HTML → `NENI_XML`;
- prázdné tělo → `HTTP`.

### 3.8 Výslovně mimo rozsah

- **`bkp`:** odpověď v4.1 ho nemá (XSD `OdpovedType`, `00` Rozpory bod 7).
- **`dat_odmit`:** ignoruje se. Nemá konzumenta ani sloupec v DB. Případně ho později přidá PR 8 jako nullable pole.
- **Ověření podpisu potvrzení** (fáze 5, viz kap. 9), **limit těla v transportu a redirect** (3c), **timeout a podpis** (3b).

---

## 4. Mapování na klasifikaci `16` kap. 5.2

`pokus_odeslani.http_status` ← `r.httpStatus` a `transaction_id` ← `r.transactionId` u **každého** výsledku. `dat_prij` ← `Prijato.datPrij`, `test` ← `test`, je-li.

| `EetResult` | Pokus (stav / `duvod`) | Tržba, blokace | Pozn. |
|---|---|---|---|
| `Prijato`, UUID shodné, `test` a `-ff` odpovídají prostředí, v PRODUKCI navíc `podpisOveren == true` | `PRIJATO` + `varovani` | `POTVRZENA` | `varovaniZkracena` → `udalost` nebo poznámka |
| `Prijato`, `uuidZpravy` null a prostředí (`test`, `-ff`) odpovídá | `NEPLATNA_ODPOVED` / `UUID_NESOUHLASI` | `CEKA`, backoff tržby | `equals(ignoreCase = true)`; uvedené jiné UUID viz řádek [F11] níže |
| `Prijato`, PRODUKCE, `podpisOveren != true` (UUID a prostředí v pořádku) | `NEPLATNA_ODPOVED` / `PODPIS_NEOVEREN` | `CEKA`, backoff tržby, bez blokace | `26` D11, `28` kap. 4.2; do fáze 5 nedosažitelné (B-2); hodnota výčtu ze schémového PR |
| `Prijato` s UUID shodným nebo chybějícím [F11]: `test` neodpovídá prostředí, **nebo POK končí `-ff` v produkci, či nekončí `-ff` v PG** (porovnání **bez ohledu na velikost písmen**, maska povoluje `-FF`) | `NEPLATNA_ODPOVED` / `TEST_PRIZNAK` | `CEKA`, blokace `ODPOVED_PROSTREDI` | `-ff` je doplnění kap. 5.2 (kap. 7 vrstva 5 ho zmiňuje) |
| `OverenoOk` u ostré zprávy (UUID shodné nebo chybějící [F11]) | `NEPLATNA_ODPOVED` / `OVERENI_V_OSTREM` | blokace `ODPOVED_PROSTREDI` | beze změny |
| `NeplatnaOdpoved(POK_NEPLATNY)` | `NEPLATNA_ODPOVED` / `POK_NEPLATNY`, `text` = `surovyPok` | `CEKA`, backoff tržby | beze změny |
| `NeplatnaOdpoved(DAT_PRIJ_NEPLATNY)` | `NEPLATNA_ODPOVED` / **`DAT_PRIJ_NEPLATNY`** | `CEKA`, backoff tržby | **nová hodnota CHECK** |
| `NeplatnaOdpoved(STRUKTURA)` (vč. Faultu bez kódu) | `NEPLATNA_ODPOVED` / **`STRUKTURA`** | `CEKA`, backoff tržby | **nová hodnota CHECK** |
| `DocasnaChyba` −1…−999 | `DOCASNA_CHYBA`, `kod_chyby` | `CEKA`, globální backoff | beze změny |
| `DocasnaChyba` 8 | `DOCASNA_CHYBA`, 8 | `CEKA` + backoff tržby (K6) | beze změny |
| `SoapFault(SERVER)` | `DOCASNA_CHYBA` / `FAULT_SERVER` | jako −1 | R20 |
| `SoapFault(CLIENT)`, `SoapFault(NEROZPOZNANY)` (jen přítomný neprázdný neznámý QName) | `ODMITNUTO` / `FAULT_CLIENT`, `text` = `faultcode: faultstring` (≤ 300 po spojení) | `ODMITNUTA`; 2× po sobě → `SYSTEMOVA` (R29) | nerozpoznaný = Client (R20) |
| `Odmitnuto(4)` | `ODMITNUTO`, 4 | **`CEKA`**, `CERTIFIKAT_ODMITNUT` | `kod` není null |
| `Odmitnuto(6)` | `ODMITNUTO`, 6 | `ODMITNUTA`, `EIC` | beze změny |
| `Odmitnuto(2, 3, 7, jiný)` | `ODMITNUTO`, kód | `ODMITNUTA` (`SYSTEMOVA` jen 2, 3, 7) | R29 |
| kterýkoli výsledek (i `Prijato`) s uvedeným `uuidZpravy` ≠ odeslané – **i s `test=true`, `-ff` nebo kódem 0** [F11] | `NEPLATNA_ODPOVED` / `UUID_NESOUHLASI` | `CEKA`, backoff tržby, **bez blokace** | odpověď jiné zprávy nesmí vést na `ODMITNUTA` ani na blokaci (`28` kap. 4.2) |
| `DocasnaChyba`/`Odmitnuto` s `test=true` v PRODUKCE, UUID shodné nebo chybějící [F11] | `NEPLATNA_ODPOVED` / `TEST_PRIZNAK` | blokace `ODPOVED_PROSTREDI` | O3 |
| `Nedoruceno(duvod)` | `NEDORUCENO` / `duvod` 1 : 1 | `CEKA`, globální backoff | hodnoty už v CHECK jsou |

Poznámky pro `core`:

- **Pořadí kontrol v `Klasifikace.vyhodnot` [ZMĚNA F11, autor 14. 12. 2026; `28` kap. 4.2]:**
  1. uvedené jiné UUID → `UUID_NESOUHLASI` (bez blokace);
  2. prostředí (`test`, `-ff`, kód 0) → blokace `ODPOVED_PROSTREDI`;
  3. `Prijato` bez UUID → `UUID_NESOUHLASI`;
  4. PRODUKCE bez ověřeného podpisu → `PODPIS_NEOVEREN` (`26` D11);
  5. kód.

  Chybějící UUID (`Prijato` i Chyba) s nesouladem prostředí je tedy kritické; cizí odpověď s `test=true` nebo kódem 0 frontu neblokuje. Původní pořadí „prostředí → UUID → kód“ je překonané.
- **`dat_prij` jako referenční čas** (D-d, kap. 5.13) se smí použít až po shodě UUID a prostředí (bezpecak 6), v produkci jen s ověřeným podpisem a od PR 8 jen z prvního zaslání (`29` kap. 1.4).
- **Texty z FS** (`text`, varování) v CSV exportu neutralizovat proti vzorcům (`06` kap. 10, bezpecak 4).

---

## 5. Stavy a data

Parser je bezstavový. Automaty tržby a pokusu (`16` kap. 5.1) se nemění, mění se jen vstupy (kap. 4). Žádná nová tabulka. Do `pokus_odeslani.duvod` CHECK (`16` kap. 4.3, PR 2) přibudou `STRUKTURA` a `DAT_PRIJ_NEPLATNY`. Schéma zatím neexistuje, migrace tedy není potřeba.

---

## 6. Varianty a rozhodnutí

| # | Otázka | Varianty | Doporučeno | Důvod / dopad |
|---|---|---|---|---|
| D1 | Model Faultu | **A: samostatný `SoapFault`**; B: pole `fault` v `DocasnaChyba`/`Odmitnuto`; C: surový `faultcode`, R28 v `core` | **A** | Exhaustivní `when` v `core`. `kod` zůstane ne-null (kód 4, K6 jednoznačné). R28 je na jednom místě s testy (`16` E4). |
| D2 | Kde je `httpStatus` | **A: v `EetResult` spolu s `transactionId`**; B: v `Pokus`; C: obal | **A** | Parser status potřebuje (3xx). `Pokus` a spike se nemění. |
| D3 | Status vs. tělo | **A: rozhoduje tělo, 3xx = `REDIRECT`**; B: `Odpoved` jen s 200 | **A** | Status FS u `Chyby` není dokumentovaný. U B by `500 + Chyba 3` vedlo na nekonečné opakování bez `ODMITNUTA` a `SYSTEMOVA`. |
| D4 | Platný POK, ale chybějící, neplatné nebo nevěrohodné `dat_prij` | **A: `NeplatnaOdpoved(DAT_PRIJ_NEPLATNY)`**; B: `Prijato(datPrij = null)` + místní čas | **A** | ROZH 3.4.2: `dat_prij` je povinné, DB ho u `POTVRZENA` vyžaduje a opakování je bezpečné. Oponent souhlasí. |
| D5 | Kde validovat POK a `test` | **A: parser syntaxi, `core` sémantiku**; B: parser jen surové hodnoty; C: parser i UUID | **A** | `parse()` nezná prostředí ani odeslané UUID. Chybějící `test` = produkce, o tom rozhoduje `core`. |
| D6 | Namespace `Odpoved` | **A: nekontrolovat, hledat strukturálně**; B: namespace v `MiniXml` | **A** | V souladu s R28. B je nový kód bez reálné hrozby. |
| D7 | Zlomky sekund v `dat_prij` | **A: 1–9 číslic `[0-9]`, zahodit**; B: striktně podle XSD | **A** | Neškodí. B by při změně formátu FS zastavilo všechna potvrzení. Oponent souhlasí. |
| D8 | Zpevnění `MiniXml` | **A: v 3a**; B: samostatné PR před 3a; C: později | **A** | Jde o tentýž parser. Bez zpevnění by striktní pravidla 3.2 stála na tolerantním tokenizéru (`test=true` bez uvozovek → v produkci `Prijato`) a DoS by mohl zastavit frontu. PR naroste přibližně o přepis `MiniXml` (≈ 200 řádků) a testy. Viz O7. |

---

## 7. Testy

Vše v `commonTest`, tedy na JVM i na `iosSimulatorArm64`. Odpovědi podle příkladů ROZH 3.4.3 a 3.5.3 a XSD.

### 7.1 `ResponseParserTest`

**Potvrzení**

1. Produkční vzor → `Prijato`: `pok`, `uuidZpravy = "123e4567-e89b-42d3-a456-426655440000"`, `datPrij = 1_804_181_121` (2027-03-04T17:25:21Z), `test = false`, `httpStatus = 200`, `transactionId`.
2. Vzor z PG s varováními → `test = true`, varování `[1, 2]`, text na jednom řádku.
3. `test="1"` → true; `"0"` a `"false"` → false. `STRUKTURA` vrátí: `"TRUE"`, `"yes"`, duplicitní `test` + `x:test`. `test` dvakrát se stejným QName a `test=true` bez uvozovek → `NENI_XML`.
4. POK:
   - `pok=""` → `POK_NEPLATNY`, `surovyPok = ""`;
   - bez `pok` → `POK_NEPLATNY`, `null`;
   - mezera na začátku, NBSP, verze 1 místo 4, jednomístná přípona, 1000 znaků, `\n` → `POK_NEPLATNY`, `surovyPok` očištěný a zkrácený na 64;
   - POK končící `-FF` → `Prijato` (velikost písmen řeší `core`).
5. Bez `uuid_zpravy` → `Prijato(uuidZpravy = null)`.
6. `DAT_PRIJ_NEPLATNY` (s `surovyPok`) vrátí:
   - chybějící `dat_prij`;
   - `2027-02-30T…` a `2027-03-04 18:25:21`;
   - hodnota bez zóny;
   - rok 2019, rok 2100;
   - ne-ASCII číslice (`２０２７-…`, arabsko-indické).
7. `STRUKTURA` vrátí:
   - `Potvrzeni` + `Chyba` (`surovyPok` vyplněný);
   - 2× `Potvrzeni`, 2× `Hlavicka`;
   - `Odpoved` bez `Potvrzeni` i `Chyby`;
   - `Potvrzeni` bez `Hlavicka`;
   - `pok` + `x:pok`.
8. Ostatní struktura:
   - `Odpoved` v jiném namespace → zpracuje se (D6);
   - `Odpoved` v Header při prázdném Body, `Odpoved` jako kořen, `Odpoved` zanořená v jiném prvku Body → `NENI_XML`.
9. Varování: neplatný `kod_varov` → 0; `Varovani` uvnitř `Potvrzeni` se ignoruje; 11 varování → 10 + `varovaniZkracena = true`; 10 varování → `false`.

**Chyba**

10. Vzory ROZH:
    - příklad 1 → `Odmitnuto(7)` s UUID;
    - příklad 2 → `Odmitnuto(3, uuidZpravy = null)`;
    - příklad 3 → `DocasnaChyba(-1)`, text na jednom řádku;
    - příklad z PG → `test = true`.
11. Kódy:
    - 8, −2, −999 → `DocasnaChyba`;
    - 4 → `Odmitnuto(4)`;
    - 1, 5, 999 → `Odmitnuto`;
    - 0 + `test` + varování → `OverenoOk`.
12. `kod` chybí, `"abc"`, `"1000"`, `"+3"`, `"-0"`, `"008"`, `""`, `"３"` a duplicitní `kod` + `x:kod` → `STRUKTURA`. `kod=" 3 "` a `kod="3\n"` → `Odmitnuto(3)`. `kod=" 3"` (NBSP) → `STRUKTURA`.
13. `Chyba` bez `Hlavicka` → klasifikace podle kódu.

**Fault (R28, `16` E4)**

14. `SERVER`: `soapenv:Server`, `Server` bez prefixu, `soap:Server.Busy`, `env:Receiver`, `x:Server` s neznámým namespace, `" soapenv:Server "`.
15. `CLIENT`: `soapenv:Client`, `Client.Authentication`, `Sender`.
16. `NEROZPOZNANY`:
    - jiná velikost písmen (`server`, `SERVER`, `soapenv:client`);
    - `VersionMismatch`, `MustUnderstand`;
    - prázdný nebo chybějící `faultcode`, a také `faultcode` jen uvnitř `detail`;
    - `a:b:Server`, `.Server`.
17. HTTP 200 + Fault → `SoapFault(httpStatus = 200)`. HTTP 500 + Client + `Bad &amp; wrong` → `faultstring = "Bad & wrong"`.
18. SOAP 1.2 (`Code/Value = env:Receiver`, `Reason/Text`) → `SERVER`.
19. `STRUKTURA` vrátí: dva `faultcode`, dva `faultstring`, `faultcode` + `Code/Value` současně, `Fault` + `Odpoved` v Body.

**Status, Nedoručeno, nikdy nevyhodí**

20. 500 + platné `Potvrzeni` → `Prijato(httpStatus = 500)`. 500 + `Chyba 3` → `Odmitnuto(3)`.
21. 302 a 307 s tělem `Potvrzeni` → `Nedoruceno(REDIRECT)`.
22. `NENI_XML` vrátí:
    - 502 + HTML;
    - DOCTYPE;
    - XML bez `Envelope`;
    - `Envelope` bez `Body` nebo se dvěma `Body`;
    - neznámá entita `&foo;`, `&#0;`, `&#xD800;`, `&#x110000;`;
    - koncový tag s jiným prefixem (`<a:X></b:X>`);
    - smetí v tagu (`<X pok=x pok="…">`);
    - neuzavřená hodnota atributu.

    Zvlášť: 503 + prázdné tělo → `HTTP`; tělo > 65 536 znaků → `TELO_PRILIS_VELKE`.
23. `transactionId` se 100 znaky, `\r\n` nebo U+202E → očištěné a zkrácené na 64. `faultstring` s U+202E, C1 a osamoceným surrogátem → očištěný. Zkrácení nerozdělí emoji (pár surrogátů). `popis` neobsahuje obsah vstupu.
24. **Nikdy nevyhodí:** pro zkrácené vzory (každá délka prefixu vzoru ROZH), hluboké zanoření a náhodný vstup vrátí vždy `EetResult` (žádná výjimka). U všech typů se předá `httpStatus` i `transactionId`.

### 7.2 `parseDateTime` (rozšířit `FormatTest`)

1. `2027-03-04T18:25:21+01:00`, `…17:25:21Z`, `…19:25:21+02:00` a `…12:25:21-05:00` → všechny `1_804_181_121`.
2. Přechod na letní čas 2027 (28. 3.): `01:59:59+01:00` a `03:00:00+02:00` se liší o 1 s. `02:30:00+01:00` → přijato.
3. Přechod na zimní čas 2027 (31. 10.): `02:30:00+02:00` a `02:30:00+01:00` se liší o 3600 s.
4. Round trip `parseDateTime(PragueTime.format(e)) == e`: vzorek 2026–2030 s prvočíselným krokem a ±1 s kolem všech přechodů.
5. Přestupné roky: `2028-02-29` a `2000-02-29` platí, `2027-02-29` a `2100-02-29` ne.
6. Neplatné:
   - měsíc a den: `2027-13-01`, `2027-04-31`;
   - čas: `T24:00:00`, `:60`;
   - offset: `+15:00`, `+01:60`, chybějící zóna;
   - formát: `t`/`z` malými písmeny, `2027-3-4`, znaky navíc, prázdný řetězec, délka 36+ znaků, zlomek s 10 číslicemi;
   - znaky: ne-ASCII číslice, NBSP na okraji.
7. Zlomky: `…18:25:21.999+01:00` → `1_804_181_121`. Mezera, `\t` nebo `\n` na okraji → přijato.

### 7.3 `MiniXmlTest` (nový)

- **Gramatika:**
  - atribut bez uvozovek, smetí mezi atributy, `<` v hodnotě, stejný QName dvakrát → výjimka;
  - `pok` + `x:pok` → `duplicitniAtributy = {pok}`; `xmlns*` se nepočítá;
  - koncový tag se shodou jen lokálního jména → výjimka.
- **Entity:**
  - pět předdefinovaných entit a platné `&#…;` / `&#x…;` projdou;
  - neznámá entita, jméno > 10 znaků, `&` bez `;`, odkaz mimo XML Char → výjimka.
- **Limity:** hloubka 33, 1001 prvků, 17 atributů → výjimka. Hraniční hodnoty 32 / 1000 / 16 projdou.
- **Zprávy výjimek:** neobsahují vstup (testovací vstup s jedinečným řetězcem se nesmí objevit v `message`).
- **Výkon** (každý případ < 1 s na JVM i iOS simulátoru, kap. 11; měřeno `TimeSource.Monotonic`):
  - 64 kB `&`;
  - 64 kB `&a` bez `;`;
  - 64 kB názvu tagu;
  - tag s 64 kB atributů bez `=`;
  - zanoření 10 000 (výjimka hned při hloubce 33).
- **Mutační fuzz** (pevný seed, ~10 000 mutací vzorů ROZH a podepsaného požadavku; bajt smazán, zdvojen nebo nahrazen znakem `<>&"'=:;/`): `MiniXml.parse` vrátí výsledek nebo `XmlParseException`, nikdy jinou výjimku. `EetResponseParser.parse` nevyhodí nikdy.
- **Regrese:** podepsaný požadavek z `GoldenTest` a vzory FS projdou.

### 7.4 Dopady na existující testy

| Test | Změna |
|---|---|
| `ResponseParserTest.potvrzeniZProdukce` | `datPrij` → `1_804_181_121L`; kontrola `uuidZpravy`, `httpStatus` |
| `ResponseParserTest.chyby` | doplnit `test`, `uuidZpravy` |
| `ResponseParserTest.soapFaultAPrazdnaOdpoved` | `Odmitnuto` → `SoapFault(CLIENT)`, `text` → `faultstring`; `Nedoruceno` s `duvod` |
| `EetClientTest.odesleSoap…` | mock vrací `uuid_zpravy` z požadavku; `prijato.uuidZpravy == pokus.uuidZpravy`, `httpStatus == 200` |
| `EetClientTest.chybaSiteJeNedoruceno` | `duvod == SIT`, `httpStatus == null` |
| `PlaygroundIT` | `uuidZpravy == prvni.uuidZpravy`, \|`datPrij − now`\| < 300 s, `httpStatus == 200`, `transactionId != null`; 2. pokus: jiné UUID a shoda v odpovědi; ověřovací mód: `test == true`, `httpStatus` |
| `GoldenTest` | používá `MiniXml.parse` + `first` → musí projít beze změny (regrese zpevnění) |
| `SignatureJvmTest`, `verify_template.py` | beze změny, spustit |
| `shared` (spike) | beze změny; ověřit `:androidApp:assembleDebug` a iOS framework |

Spouštět `:eet:jvmTest` a `:eet:iosSimulatorArm64Test` (`--rerun`) a ručně `PlaygroundIT` z ČR.

---

## 8. Návaznost na 3b a 3c

- **3b (E5):** `EetOdesilac.odesli(zprava, timeoutMs): OdeslaniVysledek` = `EetResult` + `durationMillis` + `requestBytes`. Metadata HTTP už nese `EetResult`.
  - Timeout přes `withTimeoutOrNull` → `Nedoruceno(TIMEOUT)`.
  - Parser je lineární a omezený, takže jeho běh mimo zrušitelný úsek nehrozí zaseknutím.
  - Výjimky podpisu se do `EetResult` nemapují.
- **3c (E6):** `followRedirects(false)` výslovně a limit těla v transportu → `Nedoruceno(TELO_PRILIS_VELKE)` bez volání parseru. Kontrola délky v `parse` zůstává jako obrana do hloubky. Signatura `parse` se nemění.

---

## 9. Dopady na dokumenty (pro dokumentaristu, po schválení)

| Soubor | Změna |
|---|---|
| `16` kap. 4.3 | `pokus_odeslani.duvod` CHECK + `STRUKTURA`, `DAT_PRIJ_NEPLATNY` – **řeší PR 2** (dohoda s řídicí session, v PR 3a se nemění) |
| `16` kap. 5.2 | řádky z kap. 4: `-ff` (bez ohledu na velikost písmen), `SoapFault(NEROZPOZNANY)` → `FAULT_CLIENT`, UUID u Chyby, `test` u Chyby (O3), pořadí kontrol, `dat_prij` jako reference až po shodě UUID, ořez `text` po spojení; O4 podle rozhodnutí |
| `16` kap. 10 | E1–E4 → „řeší `18`, PR 3a“ |
| `16` kap. 12, zdůvodnění R26 | věta „3a a 3c nemění veřejné API“ neplatí: 3a mění `EetResult` (oponent 9). Opravit na „3a mění typy výsledku, ne způsob volání `EetClient`; spike se nemění“ |
| `16` kap. 15, dotaz 5 | doplnit: vrací FS (DataPower) při přetížení `env:Client`? Podle R20 by to vedlo na `ODMITNUTA`/`SYSTEMOVA`. R20 se nepřehodnocuje, dotaz se jen zdůrazní (oponent 10). Související O5. **14. 12. 2026:** dotaz se neposílá, riziko a spouštěč přehodnocení v `26` D3 |
| `12` (brána ostrého provozu) | **ověření podpisu odpovědi FS = podmínka ostrého provozu** (bezpecak 3 [VYSOKÉ]): na iOS uživatelsky nainstalovaná CA umožní MITM s podvrženým `Prijato`. Na Androidu ověřit `networkSecurityConfig` bez user CA a bez `debug-overrides` v release. Pinning zvážit v 3c, ale **v rozporu s pravidlem „nepinovat“** (`02` kap. 1.2, `17` kap. 2) → rozhodne autor v 3c |
| `17` kap. 5 | neplatná odpověď: + struktura, + `dat_prij`; o výsledku rozhoduje tělo (3xx = nedoručeno) |
| `01` kap. 5.2 | [naše] o výsledku rozhoduje tělo, ne HTTP status; sporná odpověď = opakovat |
| `00` | řádek `18-navrh-eet-odpoved.md` |
| `12` | PR 3a odkaz na `18`, zpevnění `MiniXml` součástí 3a (podle O7) |

Postup podle `15`: po implementaci `tester` + `kontrolor-eet`, pak `oponent` + `bezpecak` nad diffem.

---

## 10. Otázky pro autora – rozhodnuto 12. 12. 2026

Autor schválil doporučené varianty: **O1 A, O2 A, O3 A, O4 B, O5 B, O6 A, O7 A, O8 A** (tučně v tabulce). Dodatečné rozhodnutí po review diffu: Fault bez kódu = `STRUKTURA` (kap. 3.4).

| # | Otázka | Varianty | Doporučení | Reviewer |
|---|---|---|---|---|
| O1 | Platný POK, ale `dat_prij` chybí, je neplatné nebo mimo 2020–2099 | **A: neplatná odpověď, opakovat**; B: přijmout s místním časem | A | oponent A |
| O2 | Zlomky sekund v `dat_prij` | **A: tolerovat 1–9 číslic, zahodit**; B: striktně podle XSD | A | oponent A |
| O3 (`core`) | `test` u Chyby | **A: jen `test=true` v produkci → `TEST_PRIZNAK`**; B: oba směry; C: nekontrolovat | A | oponent A |
| O4 (`core`) | Nekritická `NeplatnaOdpoved` při systémové vadě FS pošle požadavek za každou tržbu | A: ponechat; **B: 2× po sobě → konec dávky + globální backoff** (i pro `UUID_NESOUHLASI` u Chyby) | B | oponent B, bezpecak B |
| O5 | `PlaygroundIT` s neplatným podpisem (zjistit skutečný status a tvar odpovědi u kódu 4 a Faultu) | A: ne; **B: nejdřív dotaz na FS č. 5 (14. 12. 2026: dotaz se neposílá, rozhodnuto v `26` D3); test volitelný, ručně, s vlastním příznakem (ne `EET_PLAYGROUND=1`), pojistka `EetEnvironment.PLAYGROUND`, jedna zpráva**; C: hned | B | oponent: nejdřív dotaz FS; bezpecak: jen PG s pojistkou, jedna zpráva |
| O6 | SOAP 1.2 `Code/Value` jako záloha | **A: ano, jen bez `faultcode`; obojí současně = `STRUKTURA`**; B: jen jména `Sender`/`Receiver` ve `faultcode` | A | oponent ano, bezpecak (spor = `STRUKTURA`) |
| O7 | Zpevnění `MiniXml` (kap. 3.1, ≈ 200 řádků + testy) | **A: v 3a**; B: samostatné PR těsně před 3a; C: později | A: tentýž parser, striktní pravidla bez něj nedrží; větší PR je přijatelný | řídicí session A |
| O8 | Limit `popis` | **A: 200** (místo pro prefix v DB `text` ≤ 300); B: 300 | A | bezpecak 200, oponent 300 |

---

## 11. Odchylky implementace od textu (PR 3a)

- **ID pole** (`uuidZpravy`, `surovyPok`, `transactionId`) přes `Ocisteni.identifikator`: znaky mimo 0x20–0x7E → `?`, nic se nezahazuje (kap. 3.6 bod 4).
- **SOAP 1.2:** dvakrát `Code` nebo `Value` → `STRUKTURA`. **SOAP Fault bez kódu / s prázdným kódem → `STRUKTURA`** (rozhodnutí autora, kap. 3.4).
- **BOM** na pozici 0 se přeskočí. Přímo zapsané znaky mimo XML Char → `NENI_XML`.
- **`Ocisteni`** nahrazuje navíc U+061C, U+00AD, U+180E, U+2060–206F, U+FFF9–FFFB a tagové znaky U+E0000–E007F. Zkrácení textu nekončí mezerou.
- **Masky:** `CASTKA` také `[0-9]`. `kod_varov` se ořezává (kap. 3.3).
- **`MiniXml`:** jména jen ASCII `[A-Za-z_][A-Za-z0-9_.-]*` s nejvýš jednou dvojtečkou.
- **Chybějící `faultstring`** = `""`; prázdné `transactionId` = `null`.
- **Pořadí kontrol:** tělo > 64 kB se kontroluje před „samé mezery“.
- **Výkonnostní testy:** limit 1 s na vzor (návrh v1 počítal se 100 ms), aby nebyly křehké na CI.
