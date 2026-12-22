# 20 – Návrh: API odesílání EET (PR 3b `refactor/eet-odesilani`, E5)

**Stav: implementováno** (commity na větvi `refactor/eet-odesilani`), návrh v2.3 + doplňky implementace (kap. 0.1). **v2.4 (14. 12. 2026, PR `fix/eet-odesli-iae`, rozhodnutí autora F10 A):** IAE zevnitř výměny → `Nedoruceno(SIT)`, obrácena část B12 „IAE z výměny propadne“ (`require(https)` z B12 platí dál; kap. 0.0d).

**[PŘEKONÁNO F10, autor 14. 12. 2026; `28` kap. 4.3, 18]:** rozhodnutí B12 „`IllegalArgumentException` z výměny propadne jako chyba programu“ se obrací. IAE zevnitř `vymena` (po zahájení POST) → `Vymena.Vyjimka` → `Nedoruceno(SIT)` jako ostatní výjimky enginu; IAE se propouští jen z kontrol **před I/O** (prostředí, mezní doba, stáří, jednorázovost) a ISE z brány B-2. Test 6.2/8 se obrací. Úkol „IAE z enginu po odeslání (N4)“ je tím splněný. Provede malý PR `fix/eet-odesli-iae` před PR 6 (výjimka z brány S1–S5 jako u R26); místa označená níže „B12“ platí do jeho merge.

**Verze 2.3, 13. 12. 2026 – v2.3 SCHVÁLENA autorem 13. 12. 2026** (kap. 0.0c: stáří i podle reálného času, `EetMessageBuilder` internal, jediný limit 12 000 B). **v2.1 SCHVÁLENA autorem 12. 12. 2026** (O1–O13 podle doporučení); **v2.2 SCHVÁLENA 12. 12. 2026** (3c-1 kontrola v `odesli` před `try`, O14 A), review: `oponent` 2 kola, `bezpecak`, `kontrolor-eet`. Implementace po merge 3a (pořadí O6).

Rozsah: nález E5 z `16` kap. 10:

- `EetOdesilac.priprav`/`odesli`;
- mezní doba přes `withTimeoutOrNull`;
- typované chyby podpisu (D-f, N14);
- náhrada `EetClient`;
- úprava diagnostického spiku v `shared` (R26 B; po `feat/shared-zaklad` v `DiagnostikaScreen.kt`, kap. 7.3).

Staví na **PR 3a** (`18`, zatím nemergnuto): `EetResult` s `httpStatus`/`transactionId`, `Nedoruceno(DuvodNedoruceni)`, `EetResponseParser.parse` nikdy nevyhodí, `Ocisteni`, zpevněný `MiniXml`.

Závazný rámec: `CLAUDE.md` (EET – pravidla), `17` kap. 3–4, `16` kap. 3.4, 5.2–5.5, 5.10, 5.11, R5, R24, R27, D-f, N14.

Omezení:

- šablony `EetXml` se nemění;
- bez nových závislostí;
- v `eet/commonMain` žádné JVM API;
- `eet` neloguje.

**[ověřit]** = tvrzení o API Ktor/Android/iOS/coroutines, které není ověřené ve zdroji ani testem. Koder ho ověří testem z kap. 6 a výsledek zapíše do PR.

**Předpoklad 3c** = rozhraní s PR 3c (`19` v1), které session 3c předběžně potvrdila, ale autor ho neschválil. Slaďuje se s 3c (kap. 7.2).

---

## 0. Změny

### 0.0d Verze 2.4 (F10) – rozhodnutí autora 14. 12. 2026

Podklad: návrh PR 6 `28` kap. 4.3 a 16.2 (ke 3, bz 2, op 18), rozhodnutí **F10 A**. Výjimka z brány S1–S5 jako u R26.

- **Problém:** `catch (e: IllegalArgumentException) { throw e }` uvnitř výměny (v2 „IAE propadne“, komentář B12 v kap. 3.2, test 6.2/8) propouštěl IAE i po zahájení POST. Z `core` pak nešlo poznat, zda zpráva odešla; podle pojistky `28` kap. 4.3 by propuštěná IAE vedla buď k `ZASTARALA` s chybným `prvni_zaslani=true` u dalšího pokusu (R24), nebo k `PRERUSENO` se zbytečnou blokací `SYSTEMOVA`. Kontrakt „nikdy po odeslání“ (kap. 2) neplatil doslova.
- **Obrácena část B12 „IAE z výměny propadne“** (`require(https)` v `init`, rovněž B12, platí beze změny): IAE zevnitř `vymena` → `Vymena.Vyjimka` → `Nedoruceno(SIT)`, stejně jako ostatní výjimky enginu. Pořadí `catch`: `CancellationException` první, pak `Exception` (kap. 3.2, O-9).
- **IAE/ISE z `odesli` už jen z kontrol před I/O:** prostředí, mezní doba, stáří, brána B-2 (ISE), jednorázovost. Kontrakt „chyba programu, nikdy po zahájení výměny“ platí doslova: **toto volání** nic neodeslalo. U jednorázovosti ale zpráva mohla odejít dřívějším voláním, takže IAE z `odesli` neznamená obecně „zpráva nikdy neodešla“. `Error` dál propadá. Za `try` běží jen `mapuj` a `popisSite`, které nevyhodí (podmínka kontraktu).
- **Kontroly v `posliSoapNa`** (`require(maxBajtu …)`, `Url`, hlavička `SOAPAction`) běží až uvnitř výměny, stejně jako líné sestavení klienta enginu (`eetOkHttp()`, Darwin), takže jejich selhání skončí jako `SIT`. V produkci jsou vstupy jen konstanty (`EetEnvironment.endpoint`, `MAX_TELO_BAJTU`, `EetXml.SOAP_ACTION`), proto je hlídá test konstant (6.2/18), testy enginů a KDoc. **`check` brány B-2 v `posliSoap`** je 3. vrstva, dnes nedosažitelná (konstruktor, factory, `check` v `odesli` před `try`, `BranaB2OdesliJvmTest`). Jeho ISE byla `SIT` už před F10. Kdyby se k němu došlo, skončí `SIT` bez spojení, takže ochrana se neztrácí.
- **Riziko:** deterministická IAE/ISE z enginu nebo konfigurace dá `SIT` při každém pokusu (bez `SYSTEMOVA`) a dalším pokusům `prvni_zaslani=false`, i když nic neodešlo. Pro FS je to neškodné. `popis` začíná typem výjimky (`IllegalArgumentException…`), takže je případ rozlišitelný. Diagnostiku dřív než R7 (24 h) navrhuje review jako dopad na PR 6.
- **Testy:** 6.2/8 obrácen (IAE z `vymena` → `SIT`, volající scope aktivní). Nové jsou 6.2/18 (konstanty `posliSoapNa`) a 6.2/19 (IAE z kontrol před I/O propadne, výměna se nezavolá, zpráva se nespotřebuje). Doplňky testera jsou v `OdesilacF10Test`: timeout, vnější zrušení, IAE v řetězci příčin, podtřídy, `Error` s příčinou IAE. V `OdesilacOkHttpTest` přibyla IAE po odeslání na drát (server viděl 1 požadavek) a `require` v `posliSoapNa` → `SIT` bez spojení.
- **`core` (PR 6):** pojistka pro výjimku z `odesli` podle `28` kap. 4.3 (`ZASTARALA` / `PRERUSENO`, `SYSTEMOVA`) předpokládá tuto opravu; úkol „IAE z enginu po odeslání (kontrolor N4)“ v kap. 8 je splněn.

### 0.0c Verze 2.3 (nálezy review implementace) – schváleno autorem 13. 12. 2026

- **S1 (oponent [STŘEDNÍ], bezpecak N2) – stáří i podle reálného času:** `TimeSource.Monotonic` na Androidu (a nejspíš iOS) v hlubokém spánku stojí. Zpráva je **zastaralá, pokud ji za zastaralou označí monotónní hodiny NEBO reálné hodiny** (`epochSecondsNow() − dat_odesl` mimo povolený rozsah; hodiny posunuté dopředu i dozadu). Platí pro `jeCerstva()` (hystereze 50 s) i pojistku v `odesli` (60 s). Zastaralá zpráva → `core` `ZASTARALA` a nové sestavení (kap. 4.2). Testy: spánek (monotónní stojí, reálný čas běží), posun hodin dopředu i dozadu.
- **Bezpecak N1a – `EetMessageBuilder` a `SignedMessage` jsou `internal`:** podepsanou obálku lze vytvořit jen přes `EetPriprava`. Pro golden test ve spiku úzká veřejná funkce v `eet`. CI zákaz `io.ktor` v build souborech a importech `shared`/`core` → úkol pro CI (kap. 8).
- **Jediný limit zprávy 12 000 B:** `EetXml.MAX_MESSAGE_BYTES` (12 288) se odstraní; `GoldenTest` a `verify_template.py` na 12 000 (`LIMIT_ZPRAVY_B`). Změna `EetXml.kt` musí projít `GoldenTest`, `SignatureJvmTest` a `verify_template.py`.
- **Potvrzeno:** všechna noční rozhodnutí z kap. 0.1 (oprava `EetSigner`, `LIMIT_ZPRAVY_B` internal, formáty popisů chyb, `povereni_vice_popl`, `&`/`"` → `SESTAVENI`, hystereze 50/60 s, `popisSite` bez lokální adresy); zapojení odesílače do Koinu až v PR s `core`+`shared`.

### 0.0a Verze 2.2 (nálezy z implementace 3c, `kontrolor-eet` v session 3c) – schváleno autorem 12. 12. 2026

- **3c-1 (ISE z brány B-2):** brána v `posliSoap` je obyčejné `check()` → `IllegalStateException`, nerozlišitelná od ISE enginu/okio. Obecný `catch (Exception)` by z ní udělal `SIT` → produkční tržba by visela v `NEDORUCENO` místo chyby programu. **Řešení (doporučené):** `odesli` ověří bránu B-2 **před** `try` (`check(prostredi != PRODUKCE || OVERENI_PODPISU_ODPOVEDI)`), ISE propadne; větev v `posliSoap` je pak nedosažitelná (stejná podmínka, stejné prostředí). Jde o **obranu do hloubky**: už v2.1 byla větev nedosažitelná díky `require` v `init`; kontrola v `odesli` je dnes nedosažitelná ze stejného důvodu a chrání pro případ, že by se `require` v `init` změnil (proto ji test 15 nepokryje; oponent v2.2 [NÍZKÉ] 2). Rozhraní 3c se nemění (kap. 3.2, O-9, 7.2, test 6.2/15). Varianta: 3c vyhodí vlastní podtyp `EetBranaException : IllegalStateException` a 3b ho propustí – testovatelné přes `vymena`, ale mění rozhraní 3c.
- **3c-2 (`EetClient`):** starý `EetClient` (TextContent + `bodyAsText`) nemá ochrany 3c – na OkHttp hrozí druhý POST po 503 + `Retry-After: 0` (F18 potvrzeno testem 3c), tělo bez limitu, `EetClient(PRODUKCE)` jde vytvořit. Už v plánu: 3b ho **smaže** (D3, O3); do merge 3b ho nic nového nesmí volat.
- **3c-3 (ověřovací mód v produkci):** brána B-2 blokuje i `overeni=true` v produkci (onboarding krok 6, `06` F-10). Nová otázka **O14** (kap. 9).
- 3c navíc přidal `internal expect fun verzeProtokolu(odpoved): String?` (OkHttp `HTTP/1.1`, Darwin `null`); 3b ho nepoužívá. PG ani produkce nenabízejí h2 v ALPN (12. 12. 2026).

### 0.0b Doplnění po review 3c (12. 12. 2026, bez změny rozhodnutí)

- **Kritérium přijetí 3b:** `EetClient` smazán (oponent i bezpecak 3c: [STŘEDNÍ] – obchází bránu B-2, one-shot tělo i limit těla) + test 6.2/15 (kap. 7.2).
- **iOS, HTTP výzva 401** (3c, schváleno autorem): `handleChallenge` výzvy ruší → `DarwinHttpRequestException` (`NSURLErrorCancelled` −999) → v 3b `SIT`, ne zrušení korutiny; Android 401 → `Telo(401)` → parser. Test 6.2/8 (iOS), mapování 7.2.
- **CI (volitelné):** detekt `ForbiddenMethodCall` na `posliSoapNa` mimo `EetTransport.kt` a testy (kap. 8).

### 0.0 Verze 2.1 (cílené ověření oponentem, kolo 2)

- **[KRITICKÉ] k2-1:** `CancellationException` je podtřída `IllegalStateException` → ve výměně se chytá **první** (`ensureActive()`, jinak `SIT`); ISE se nepropouští (→ `SIT`), bránu B-2 hlídá konstruktor (kap. 3.2, O-9, 7.2, test 6.2/8).
- **k2-2:** stáří zprávy není chyba programu → veřejné `jeCerstva()`, `core` zastaralou zprávu neodešle (`LOKALNI_CHYBA/ZASTARALA`, bez blokace), `require` jen pojistka; `ZASTARALA` do CHECK pro PR 2 (kap. 4.2, 8).
- **k2-3, k2-4:** testy 6.2/2, 6.2/14 s bránou B-2; 6.3 s `CLEARTEXT` v testu a `maxBajtu` u `posliSoapNa`.

### v2 (review kolo 1; O = oponent, B = bezpecak, K = kontrolor-eet)

- **Kontrola Dat v `priprav`** (K1, B2, O4). Data se dál nemění. Přibyly tři kontroly: předběžná délka, zpětná kanonická kontrola přes `MiniXml` a `EetValidation`. Nový druh `SESTAVENI` vede na blokaci `SYSTEMOVA` (kap. 3.1).
- **Signer v delegátu** (O3, O4 → B). Cizí výjimka signeru vede na `PODPIS`, chyba vlastního kódu a neplatná hlavička na `SESTAVENI` (kap. 3.1, 3.3, 4.1).
- **Zaseknutý podpis** (B1, K2): pravidla pro `core` jsou v kap. 3.4 a v kap. 8. Pomocnou funkci doporučuji v `core`, ne v `eet` (D9).
- **Mezní doba z DB** (O1, O2): `core` povinně volá `coerceIn`. CHECK a `SESTAVENI` jdou do PR 2 hned po schválení (kap. 8 „Pro PR 2 ihned“).
- **Výměna** (O9, K3, O8):
  - uvnitř `withTimeoutOrNull` je jen `posliSoap`;
  - parse a mapování běží až za ním;
  - hotová odpověď se nezahodí;
  - `ensureActive` je jen pojistka (kap. 3.2).
- **Jednorázovost atomicky** (B8, O10), stáří zprávy max. 60 s (B10, K8), `require(https)` v `init` (B12).
- **Prostředí** (B3, O11): D2 je přejmenované. `ktorEetOdesilacFactory(povolena)` je jediné veřejné API odesílače. `EetPriprava` je jen pro testy. Prostředí certifikátu řeší PR 4.
- **Síť** (B4, O16): `defaultHttpClient()` → `internal`, `api(ktor)` → `implementation`.
- **Texty chyb sítě** (B7, B11): `message` jen z povoleného seznamu typů, u Darwinu doména a kód `NSError`, `puvod` maskou.
- **Android** (B5, O13): `@RequiresApi(33) private object`, `LinkageError`, `klicNeexistuje`, opravené zdůvodnění.
- **iOS** (B6): fakt „chráněná data nedostupná“; pravidlo pro PR 4, že `KLIC_CHYBI` nic nemaže.
- **`TrzbaHlavicka.opakovani`** (B9, O14): parametr `overeni` je povinný.
- **Testy** (O5, O6, O15, K7): testovací `TimeSource`, produkční OkHttp, `.p12` přes novou cestu, hranice 12 kB.
- **Nové otázky:** O9 (12 288 vs. 12 000 B), O10 (zaseknutý podpis), O11 (`opakovani`), O12 (spike v release), O13 (brána B-2, předpoklad 3c). Rozšířená O6.
- **Spike** (O7, K9, B13): Data si serializuje sám, v release jen `overeni=true`, brána releasu (kap. 7.3, 8).
- **Sjednocení s 3c `19` v2:**
  - `posliSoap(prostredi, ByteArray)` s tělem one-shot;
  - 3xx → `Telo("")` → `REDIRECT` z parseru;
  - `transactionId` ≤ 128 od 3c;
  - `vymena` v interním konstruktoru pro `posliSoapNa` v testech (bez interceptoru);
  - ~~IAE propadne~~ (v2.4 F10: IAE z výměny → `SIT`, kap. 0.0d); `CancellationException` se chytá první (je podtřídou ISE), ISE → `SIT` (v2.1, oponent k2-1);
  - brána B-2 (O13);
  - `internal` u `defaultHttpClient` mění 3b v `expect` i `actual`.
- **Drobnosti:**
  - `@Throws` (O16);
  - `PRERUSENO` během podpisu jako úkol PR 6 (K4);
  - `dat_odesl` (K6);
  - grep v CI (B14);
  - tělo jako `ByteArray` (O12, přijato v 3c).

### v1

První verze. Obsahovala rozhraní s 3c (`posliSoap`, klient vlastní `eet`) a spike v `DiagnostikaScreen.kt`.

---

## 0.1 Odchylky implementace (od v2.2)

- **Stáří:** `jeCerstva()` ≤ 50 s (`MAX_STARI_CERSTVA`), `require` v `odesli` ≤ 60 s. Od v2.3 podle monotónních **i** reálných hodin (kap. 2, 4.2).
- **`&`/`"` v Datech → `SESTAVENI`:** žádná maska XSD je nepřipouští, `priprav` je odmítne a neopravuje (test `escapovaneZnakyVDatechNeprojdouKontrolou`).
- **`jeHttps`** se testuje přímo; `KeystoreFakta.kod` (kód chyby keystore pro klasifikaci); interní `priprav` má hook `ids` (testy, pevná `wsu:Id`).
- **Android API 33:** `@TargetApi` + guard přímo v `Api33.fakta` místo `@RequiresApi` (bez nové závislosti; `LinkageError` zachycen tamtéž).
- **Kontrola `povereni_vice_popl ∈ {true,false}`** v `priprav`.
- **`popisSite`** ořízne zprávu výjimky od `" from "` (lokální IP a port zařízení na Androidu, B7).
- **Limit zprávy:** `LIMIT_ZPRAVY_B = 12_000` (`internal`) – jediná hodnota; `EetXml.MAX_MESSAGE_BYTES` (12 288) v2.3 odstraněn, `GoldenTest` i `verify_template.py` kontrolují 12 000 B.
- **Oprava `EetSigner.eicFromSubject`:** čte `CZ[0-9]{8,10}` jako celé tokeny (dříve se bralo 11 číslic a zkracovalo na 10). Dořešit v PR 4 (kap. 8).
- **Pojistka `ensureActive` v `catch`** (O-5) je ekvivalentní mutant – nelze ji testem dokázat.
- **Nový `tools/eet-verify/verify_envelope.py`:** nezávislé ověření struktury, vazeb referencí, algoritmů, digestu a podpisu obálky vytvořené testem (`docs/11`).
- **PR 5a (14. 12. 2026, `25` kap. 0.8, P6 A):** `LIMIT_ZPRAVY_B` zůstává `internal`; `core` ho **nepotřebuje** (Data kontroluje vlastním limitem 512 B v `DataTrzby` a veřejnou `EetPriprava.kontrolaDat`). Ta je volaná z `priprav` (co projde jí, projde i v `priprav`, kromě hlavičky a podpisu), vrací `null` nebo popis vady **jen se jmény atributů, nikdy s hodnotami** (smí se logovat a ukládat), sama odmítne vstup delší než 12 000 znaků a Data nemění. `EetValidation` je rozdělena na `validateHlavicka`/`validateData`; popis vady Dat začíná `Data:`, hlavičky `Hlavička:`. KDoc `EetPriprava` to uvádí; test `KontrolaDatTest`.
- **Po merge main (#19 Kermit), 13. 12.:** `core/log` potřebuje coroutines, které dřív dostával jen tranzitivně přes `api` Ktoru z `eet` → `core` deklaruje `kotlinx-coroutines-core` výslovně (bez nové závislosti v grafu). `RedakceTest` v `core` skládal obálku přes `EetXml` (teď internal) → nová úzká funkce `FsVzor.obalka()` (jen hotové vzory FS, nic nepodepisuje).

---

## 1. Cíl a rozsah

`core` dostane jediné typované rozhraní pro jeden pokus o odeslání:

1. **`priprav`** zkontroluje vstup a podepíše zprávu až těsně před odesláním. Uložený `<v4:Data>` vloží bajtově beze změny, zkontroluje 12 kB a vrátí sealed výsledek. Nikdy nevyhodí výjimku.
2. **`odesli`** pošle zprávu do prostředí, ke kterému je vázaná, s mezní dobou 2–20 s (§ 19). Vyhodí jen `CancellationException` (vnější zrušení) a `IllegalArgumentException`/`IllegalStateException` (chyba programu, vč. brány B-2), a to **jen z kontrol před I/O – nikdy po zahájení výměny** (v2.4 F10: cokoli z výměny, i IAE, → `Nedoruceno(SIT)`).
3. **Chyby podpisu jsou typované.** Druh „klíč dočasně nedostupný“ vznikne jen v těchto případech (D-f):
   - iOS −25308;
   - iOS „chráněná data nedostupná“;
   - Android `isTransientFailure()` na API 33+.

**Mimo rozsah:**

| Co | Kam |
|---|---|
| engine, redirect, retry, timeouty enginu, limit těla, `posliSoap` | 3c (`19`) |
| aliasy klíčů, Keychain a AndroidKeyStore pod aliasem, opakovaný import, prostředí certifikátu v signeru | PR 4 (E7, E9, N13, N-4) |
| fronta, `Klasifikace`, `DuvodPokusu`, blokace, limit podpisu (kap. 3.4) | PR 6 (`core`) |
| validace Dat při vzniku tržby a obnově | `core` T1, `16` kap. 6.6.2. `priprav` kontroluje znovu jako obranu do hloubky. |
| ověření podpisu odpovědi FS | fáze 5 |

---

## 2. Typy a signatury

Balíček **`cz.ok3nko.eet.odesilani`** (`eet/commonMain`). `core` má `api(project(":eet"))`.

```kotlin
/** Jeden odesílač = jedno prostředí. Endpoint výhradně z [prostredi]. Bezstavový, vláknově bezpečný. */
interface EetOdesilac {
    val prostredi: EetEnvironment

    /** BLOKUJÍCÍ (AndroidKeyStore = IPC), volat mimo Main, s limitem podle kap. 3.4.
     *  Nikdy nevyhodí výjimku (Error propadne). [dataElement] se vloží bajtově beze změny.
     *  Výsledek odeslat ihned, neukládat (max. 60 s, kap. 3.2). */
    fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava

    /** Jedna HTTP výměna, nikdy neopakuje. Vyhodí jen CancellationException a IllegalArgumentException/IllegalStateException
     *  (chyba programu, vč. brány B-2) jen z kontrol před I/O; výjimka z výměny (i IAE) → Nedoruceno(SIT) (v2.4 F10). */
    suspend fun odesli(zprava: PripravenaZprava, timeoutMs: Long): OdeslaniVysledek

    companion object {
        const val MIN_TIMEOUT_MS = 2_000L                 // § 19 ZoET
        const val MAX_TIMEOUT_MS = MAX_MEZNI_DOBA_MS      // 20 000, konstanta z 3c transport/ (předpoklad 3c)
    }
}

fun interface EetOdesilacFactory { fun vytvor(prostredi: EetEnvironment): EetOdesilac }

/** Jediné veřejné API implementace. vytvor(p) pro p ∉ povolena → IAE. Množinu dodá shared podle buildu (debug nikdy PRODUKCE).
 *  Brána B-2 (předpoklad 3c, O13): vytvor(PRODUKCE) → IAE, dokud OVERENI_PODPISU_ODPOVEDI == false. */
fun ktorEetOdesilacFactory(povolena: Set<EetEnvironment>): EetOdesilacFactory

sealed interface Priprava {
    class Ok(val zprava: PripravenaZprava) : Priprava
    class Chyba(val druh: DruhChybyPripravy, val popis: String) : Priprava   // popis bez hodnot, max. 200
}
enum class DruhChybyPripravy { KLIC_DOCASNE_NEDOSTUPNY, KLIC_CHYBI, PODPIS, VELIKOST, SESTAVENI }

/** Podepsaná, zkontrolovaná zpráva vázaná na odesílač daného prostředí. Jednorázová. */
class PripravenaZprava internal constructor(
    val prostredi: EetEnvironment,
    val uuidZpravy: String,
    val datOdesl: Long,
    val prvniZaslani: Boolean,
    val overeni: Boolean?,
    internal val bytes: ByteArray,                       // UTF-8 obálky = přesně to, co odejde
    internal val vytvoreno: ComparableTimeMark,          // monotónní značka konce přípravy
    internal val realnyCas: () -> Long,                  // reálné hodiny (s od epochy), produkce epochSecondsNow (v2.3)
) {
    internal val odeslana = AtomicBoolean(false)         // kotlin.concurrent.atomics, @ExperimentalAtomicApi [ověřit v 2.4]
    val velikostB: Int get() = bytes.size
    fun jeCerstva(): Boolean = stariVMezich(MAX_STARI_CERSTVA, TOLERANCE_ZPET_CERSTVA)   // 50 s / −5 s; core kontroluje před odesli (kap. 4.2)
    // v2.3 (S1): zastaralá, pokud to řeknou monotónní hodiny (vytvoreno > max) NEBO reálné (realnyCas() − datOdesl mimo −zpet..max);
    // pojistka v odesli: stariVMezich(MAX_STARI = 60 s, TOLERANCE_ZPET = 15 s) – hystereze +10 s v obou směrech
    internal fun stariVMezich(max: Duration, zpet: Duration): Boolean
    override fun toString() = "PripravenaZprava($prostredi, $uuidZpravy, prvni=$prvniZaslani, $velikostB B)"   // bez Dat
}

/** = EetResult + metadata pokusu (18 kap. 8). Nahrazuje Pokus. */
data class OdeslaniVysledek(val result: EetResult, val durationMillis: Long, val requestBytes: Int)

/** Čistá příprava bez HTTP. JEN pro fake odesílače a testy; produkce volá EetOdesilac.priprav. */
object EetPriprava {
    fun priprav(prostredi: EetEnvironment, signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava
    internal fun priprav(…, cas: TimeSource.WithComparableMarks, realnyCas: () -> Long): Priprava   // testy (virtuální čas)
}

// internal
internal val eetHttpClient: HttpClient by lazy { defaultHttpClient() }   // jeden na proces, nezavírá se (kap. 3.5)
internal class KtorEetOdesilac(
    override val prostredi: EetEnvironment,
    private val http: HttpClient = eetHttpClient,
    private val cas: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val realnyCas: () -> Long = ::epochSecondsNow,                                          // v2.3, testy: virtuální čas
    private val vymena: suspend (ByteArray) -> SurovaOdpoved = { http.posliSoap(prostredi, it) },   // testy: posliSoapNa(url, …)
) : EetOdesilac {
    init {
        require(prostredi.endpoint.startsWith("https://"))                     // B12 (https vynucuje i 3c)
        require(prostredi != PRODUKCE || OVERENI_PODPISU_ODPOVEDI)              // brána B-2 (O13)
        require(http.zakazanePluginy().isEmpty())     // 3c: Retry, Redirect, Timeout, Cookies, Cache, DefaultRequest
    }
}
```

Podpis (`cz.ok3nko.eet.crypto`):

```kotlin
interface EetSigner {
    val certificateDer: ByteArray
    @Throws(EetPodpisException::class) fun sign(data: ByteArray): ByteArray   // jen EetPodpisException, blokující
}
enum class DruhChybyPodpisu { KLIC_DOCASNE_NEDOSTUPNY, KLIC_CHYBI, PODPIS }
class EetPodpisException(
    val druh: DruhChybyPodpisu,
    val platformniKod: Long?,        // OSStatus (iOS), numericErrorCode (Android 33+)
    val puvod: String,               // simpleName řetězce příčin (max. 3), maska [A-Za-z0-9_$<.]{0,120}
) : Exception("Podpis: $druh, kód ${platformniKod ?: "-"}, $puvod")          // bez cause

internal object KlasifikacePodpisu {
    fun android(sdkInt: Int, fakta: KeystoreFakta?, klicNenalezen: Boolean): DruhChybyPodpisu
    fun ios(osStatus: Long?, chranenaDataNedostupna: Boolean?): DruhChybyPodpisu
}
internal class KeystoreFakta(val transient: Boolean, val klicNeexistuje: Boolean)
```

Ostatní změny:

| Typ | Změna |
|---|---|
| `EetClient`, `Pokus`, `ktorEetOdesilac(prostredi)` | odstranit, resp. nezavádět veřejně (D3, B3) |
| `defaultHttpClient()`, `epochSecondsNow()` | `expect` se přesune do nového `Platform.kt`. 3b v jednom kroku změní `defaultHttpClient()` v `expect` i ve všech `actual` (`Platform.*.kt`) na **`internal`** (B4; viditelnost musí být shodná). 3c nechává funkci veřejnou a mění jen těla actualů, kolize s 3c je triviální. |
| `eet/build.gradle.kts` | `api(libs.ktor.client.core)` → `implementation`. Veřejné API typy Ktoru nevystavuje (`HttpClient` jen internal) [ověřit kompilací `core` a `shared`] |
| `EetMessageBuilder` / `SignedMessage` | **`internal`** (v2.3, N1a); odstranit `check` 12 kB, kontrola je typovaná v `priprav`. Spike volá úzké veřejné `EetDiagnostika.goldenTest(signer, eic): GoldenVysledek?` (`vzory/`, jen `digestOk`/`podpisOk`, bez dat zprávy; `null` = EIČ není vzor FS) |
| `EetXml.MAX_MESSAGE_BYTES` | odstraněno (v2.3); jediný limit `LIMIT_ZPRAVY_B` = 12 000 B |
| `TrzbaHlavicka` | `prvni(now, overeni)` a `opakovani(now, overeni)` s **povinným** `overeni: Boolean?` (B9, O11) |

---

## 3. Pravidla

### 3.1 `priprav`

```
priprav(prostredi, signer, h, dataElement):
  if (dataElement.length > LIMIT_ZPRAVY_B)               → Chyba(VELIKOST, "Data > limit")        // bez parse, bez signeru
  try {
    // kontrola vstupu (K1, B2, O4) – Data se NEMĚNÍ, jen se ověří
    chyby = EetValidation.validate(EetXml.hlavickaAttributes(h), attrs)  // attrs z MiniXml níže
    el = MiniXml.parse(dataElement)            // jediný kořen, lokální jméno Data, prefix v4, bez dětí a textu
    el.attrs.keys ⊆ POVOLENE_ATRIBUTY_DAT      // eic_popl, eic_poverujiciho, povereni_vice_popl, id_jednotky,
                                               // id_pokl, porad_cis, dat_trzby, celk_trzba, urceno_cerp_zuct, cerp_zuct
    EetXml.dataElement(el.attrs) == dataElement   // kanonický tvar, zachytí `</v4:Trzba>`, pořadí, mezery, escapování
    chyby.isEmpty()
    jinak                                       → Chyba(SESTAVENI, "Data: <kategorie>; atributy: <jména>")   // bez hodnot
    // podpis
    z = EetMessageBuilder(ChranenySigner(signer)).build(EetXml.hlavickaAttributes(h), dataElement)
    if (z.bytes.size > LIMIT_ZPRAVY_B)          → Chyba(VELIKOST, "zpráva ${size} B")
    → Ok(PripravenaZprava(…, z.bytes, cas.markNow()))
  } catch (e: EetPodpisException)             → Chyba(e.druh, popis(e))     // jen z ChranenySigner
    catch (e: Exception)                      → Chyba(SESTAVENI, "sestavení: " + puvod(e))   // vlastní kód (MiniXml, EetXml…)
```

- **`ChranenySigner`** (delegát) obalí `certificateDer` i `sign`. Cizí výjimka z nich se změní na `EetPodpisException(PODPIS)`. Do `catch (Exception)` se tedy dostane jen chyba vlastního kódu → `SESTAVENI`. Rozlišení nestojí na tom, že se cizí signer drží kontraktu (O3).
- **`SESTAVENI`** = vstup nebo vlastní kód je vadný. Opakování nepomůže, proto blokace `SYSTEMOVA` (uvolní aktualizace nebo zásah). Data se nikdy neopravují (`16` kap. 1 cíl 2).
- **`popis`** nikdy neobsahuje hodnoty (EIČ, částky, `porad_cis`). Zprávy `EetValidation` hodnotu obsahují (`'$v'`), proto se z nich bere jen jméno atributu. `MiniXml` zprávy bez vstupu má (3a).
- **`MiniXml` API** po 3a (atributy, děti, text, prefix): **[ověřit]** při implementaci. Limity `MiniXml` (3a) a předběžná délka chrání před velkým vstupem.
- **Data beze změny:** do `EetXml.body` jde původní řetězec `dataElement`, ne `EetXml.dataElement(attrs)`. Zpětná shoda jen dokládá, že jsou to stejné bajty.
- **Podpis až zde.** Pro každý pokus vznikne nová obálka (nové `MessageIds`, aktuální certifikát).
- **Limit** `LIMIT_ZPRAVY_B` (O9, doporučeno 12 000) se kontroluje na celé obálce v bajtech UTF-8.
- Nechytá se `Throwable` (`Error` propadne). `CancellationException` nevzniká (ne-suspend).

### 3.2 `odesli`

```kotlin
override suspend fun odesli(zprava: PripravenaZprava, timeoutMs: Long): OdeslaniVysledek {
    require(zprava.prostredi == prostredi)                                   // nejdřív prostředí (B8)
    require(timeoutMs in MIN_TIMEOUT_MS..MAX_TIMEOUT_MS)
    require(zprava.stariVMezich(MAX_STARI, TOLERANCE_ZPET))                 // B10, K8: neukládat; 60 s / −15 s, monotónní i reálné hodiny (v2.3)
    check(prostredi != PRODUKCE || OVERENI_PODPISU_ODPOVEDI)                 // brána B-2 MIMO try: ISE propadne (v2.2, 3c-1)
    require(zprava.odeslana.compareAndSet(false, true))                      // jednorázová, atomicky (B8, O10)
    val mark = cas.markNow()
    var hotovo: SurovaOdpoved? = null
    val blok: Vymena? = withTimeoutOrNull(timeoutMs) {                       // uvnitř JEN posliSoap (O9, K3)
        try {
            Vymena.Odpoved(vymena(zprava.bytes).also { hotovo = it })   // = http.posliSoap(prostredi, bytes), ne-null
        } catch (e: CancellationException) {                                  // MUSÍ být první: CE je podtřída ISE (oponent k2-1)
            currentCoroutineContext().ensureActive()                          // náš timeout i vnější zrušení propadnou
            Vymena.Vyjimka(e)                                                 // zbloudilá CE při aktivní korutině → SIT (O-7)
        } catch (e: Exception) {                                              // vč. ISE z enginu/okio a IAE (v2.4 F10, dříve „IAE propadne“, B12) → SIT
            currentCoroutineContext().ensureActive()                          // pojistka (O-5)
            Vymena.Vyjimka(e)
        }
    }
    val r = when {
        blok is Vymena.Odpoved -> mapuj(blok.o)
        blok is Vymena.Vyjimka -> Nedoruceno(SIT, popisSite(blok.e), null, null)
        hotovo != null         -> mapuj(hotovo!!)      // odpověď dorazila, timeout jen předběhl návrat → nezahodit (O8)
        else                   -> Nedoruceno(TIMEOUT, "Překročena mezní doba odezvy $timeoutMs ms", null, null)
    }
    return OdeslaniVysledek(r, mark.elapsedNow().inWholeMilliseconds, zprava.velikostB)
}

private fun mapuj(o: SurovaOdpoved): EetResult = when (o) {                  // MIMO mezní dobu; parse je omezený (3a)
    is SurovaOdpoved.Telo -> EetResponseParser.parse(o.status, o.text, o.transactionId)   // 3xx: Telo("") → parser vrátí REDIRECT (3a)
    is SurovaOdpoved.PrilisVelke -> Nedoruceno(TELO_PRILIS_VELKE, "tělo > 64 kB", o.status, Ocisteni.id(o.transactionId))
    is SurovaOdpoved.NeplatneKodovani -> Nedoruceno(NENI_XML, "neplatné kódování těla", o.status, Ocisteni.id(o.transactionId))
}
```

**Předpoklad 3c** (`19` v2, balíček `cz.ok3nko.eet.transport`):

- `internal suspend fun HttpClient.posliSoap(prostredi: EetEnvironment, telo: ByteArray, maxBajtu: Int = MAX_TELO_BAJTU): SurovaOdpoved`:
  - URL, `https` a host bere z výčtu;
  - tělo posílá jako one-shot, takže OkHttp nezopakuje POST (např. 503 + `Retry-After: 0`);
  - čte přes `execute { }` s limitem, protože SaveBody v Ktor 3.5.1 u `post()` načte celé tělo do paměti.
- `posliSoapNa(url: Url, …)` slouží jen testům.
- `SurovaOdpoved` (sealed) má varianty `Telo(text)`, `PrilisVelke`, `NeplatneKodovani`. Každá nese `status`, `transactionId` (uříznutý na `MAX_TRANSACTION_ID = 128`, jinak surový) a `verze: String?` (na iOS `null`, 3b ji nepoužívá).
- 3xx vrací `Telo("")` a parser 3a z toho udělá `REDIRECT`.
- Konstanty: `MAX_TELO_BAJTU = 65_536`, `MAX_MEZNI_DOBA_MS = 20_000L`, `POJISTKA_MS = 30_000L` (test `POJISTKA_MS > MAX`), `OVERENI_PODPISU_ODPOVEDI = false`.
- Pomocné funkce: `HttpClientConfig<*>.eetZaklad()`, `HttpClient.zakazanePluginy()`.
- **Brána B-2:** `posliSoap` vyhodí `IllegalStateException` pro `PRODUKCE`, dokud platí `OVERENI_PODPISU_ODPOVEDI == false`. 3b odmítne `PRODUKCE` už při vytvoření odesílače (O13).

| # | Pravidlo | Důvod |
|---|---|---|
| O-1 | `require` 2–20 s v `eet` zůstává; `core` povinně `coerceIn(MIN, MAX)` (kap. 8) | § 19; vadná hodnota z DB nesmí vést na výjimku ve frontě (O1) |
| O-2 | Mezní doba pokrývá celou výměnu v `posliSoap`: DNS, TLS, odeslání, čtení těla | konzervativní |
| O-3 | Podpis ani parse v mezní době nejsou | `priprav` je před, `mapuj` za `withTimeoutOrNull` |
| O-4 | Blok vrací ne-null `Vymena` | `null` znamená jen timeout |
| O-5 | `ensureActive()` v `catch` je **jen pojistka**; v implementaci je ekvivalentní mutant (tester): žádný test ji nedokazuje, je to obrana do hloubky | Pokud engine po zrušení vyhodí ne-cancellation výjimku, má z ní být `TIMEOUT`, ne `SIT`. Že to tak skutečně je, **test 6.2/6 s `MockEngine` nedokazuje**, protože Ktor může výjimku zabalit jinak [ověřit]. Skutečné chování OkHttp ověří 6.3, Darwin ručně. |
| O-6 | Vnější zrušení (T9), včetně vnějšího `withTimeout`, vždy propadne | `withTimeoutOrNull` převede na `null` jen vlastní timeout; odstraňuje vadu E5 |
| O-7 | Zbloudilá `CancellationException` z Ktoru při aktivní korutině → `SIT` | volající scope zůstane aktivní (test 6.2/8) |
| O-8 | Odpověď, která doběhla, se nezahodí (`hotovo`) | timeout může přijít i po doběhnutí bloku (dokumentace `withTimeoutOrNull`). Opačně: chyba sítě těsně před vypršením mezní doby skončí jako `TIMEOUT`, ne `SIT` – klasifikace v `core` musí obojí brát stejně (oponent N4) |
| O-9 | Pořadí `catch`: nejdřív `CancellationException` (`ensureActive()`, jinak `SIT`), pak `Exception` → `SIT` (**v2.4 F10:** i `IllegalArgumentException`; dřívější „IAE propadne“, B12, obráceno – po zahájení výměny nejde poznat, zda zpráva odešla, R24). **`IllegalStateException` se nepropouští:** `CancellationException` je její podtřída a ISE hází i engine/okio („closed“). Bránu B-2 hlídá už konstruktor a znovu `odesli` **před** `try` (ISE propadne jako chyba programu, ne `SIT`; v2.2, 3c-1), `posliSoap(PRODUKCE)` se tedy nikdy nezavolá. | `Error` se nemaskuje jako `SIT`; chyby programu (IAE/ISE) se hlásí jen z kontrol před I/O; zrušení se nespolkne ani nevydá za chybu programu (oponent k2-1) |
| O-10 | `TIMEOUT` a `SIT` mají `httpStatus = transactionId = null`. U variant bez parseru 3b čistí `transactionId` (≤ 128 od 3c) přes `Ocisteni.id` na 64. | `posliSoap` vrací výsledek najednou |
| O-11 | Tělo = `PripravenaZprava.bytes` (one-shot `ByteArray`), `requestBytes = bytes.size` | jedno kódování, bez opakování POST |
| O-12 | Endpoint jen z výčtu (`posliSoap(prostredi, …)`), `https://`, bez override v produkci | `16` kap. 7. Testy použijí `posliSoapNa(url)` přes parametr `vymena` interního konstruktoru. |

**Text chyby sítě** (`popisSite`, B7):

- `simpleName` řetězce příčin, max. 3, maskou `[A-Za-z0-9_$<.]{0,120}`;
- `message` jen u typů z povoleného seznamu (`UnknownHostException`, `ConnectException`, `NoRouteToHostException`, `SocketTimeoutException`; rozhoduje `simpleName`);
- Darwin (`DarwinHttpRequestException`): jen doména a kód `NSError` (malý `expect`/`actual` v `iosMain`) [ověřit pole `origin`];
- jinak jen `simpleName`;
- vše přes `Ocisteni.text(…, 200)`.

### 3.3 Chyby podpisu

Mapují se v actual signerech (`P12Loader.*`, jen tělo `sign()`). Fakta z platformy sbírají nové soubory `PodpisChyby.{android,ios}.kt`, rozhoduje čistá `KlasifikacePodpisu`. Úplně oddělit od E9 to nejde, protože podepisovače žijí v `P12Loader`. PR 4 převezme `chybaPodpisu*`.

**Android:**

```
sign():
  k = try { aks.getKey(alias, null) } catch (e: Exception) { throw chybaPodpisuAndroid(e) }
      ?: throw EetPodpisException(KLIC_CHYBI, null, "getKey=null")
  try { Signature…sign() } catch (e: Exception) { throw chybaPodpisuAndroid(e) }

fakta (jen SDK_INT >= 33):
  @RequiresApi(33) private object Api33 {
    fun fakta(e: Throwable): KeystoreFakta? =
      první android.security.KeyStoreException v cause (max. 8, ochrana proti cyklu)
      → KeystoreFakta(isTransientFailure, numericErrorCode == ERROR_KEY_DOES_NOT_EXIST)
  }
  try { Api33.fakta(e) } catch (e: LinkageError) { null }      // pak PODPIS

KlasifikacePodpisu.android(sdk, fakta, klicNenalezen):
  klicNenalezen || fakta?.klicNeexistuje == true → KLIC_CHYBI
  sdk >= 33 && fakta?.transient == true          → KLIC_DOCASNE_NEDOSTUPNY
  jinak (vč. requiresUserAuthentication, 31–32)  → PODPIS
```

- `android.security.KeyStoreException` na API 31–32 existuje jako skrytá třída, ale veřejné metody (`isTransientFailure`, `getNumericErrorCode`) chybí. Volání by skončilo `NoSuchMethodError`. Proto platí guard podle verze, `@RequiresApi(33)`, lint `NewApi` a `catch (LinkageError)`.
- Že `Signature` a `KeyStore.getKey` nesou výjimku jako `cause`, je [ověřit]. Ověří se S-testem na emulátoru API 31 a API 33.
- `requiresUserAuthentication` → `PODPIS` (O8): klíč nikdy nemá vazbu na odemčení (`16` 5.10).

**iOS:**

```
fakta: osStatus z CFError (doména kCFErrorDomainOSStatus [ověřit]);
       chranenaDataNedostupna – v 3b null (neznámo), v PR 4/7 ze sondy N-1 (Keychain položka AfterFirstUnlock → −25308)
KlasifikacePodpisu.ios(osStatus, chranenaDataNedostupna):
  chranenaDataNedostupna == true → KLIC_DOCASNE_NEDOSTUPNY      // vždy, bez ohledu na kód (B6)
  −25308                          → KLIC_DOCASNE_NEDOSTUPNY
  −25300                          → KLIC_CHYBI
  jinak                           → PODPIS
```

`UIApplication.isProtectedDataAvailable` je MainActor, mimo hlavní vlákno ho proto nepoužívat. Navíc vrací `false` při každém zamčení (`16` kap. 3.5 N-1). Použije se sonda z N-1 [ověřit v PR 4/7]. Dnes je klíč jen v paměti, takže −25308 reálně nastane až po PR 4.

**JVM:** vždy `PODPIS`.

**Pravidlo pro PR 4:** `KLIC_CHYBI` nikdy nemaže ani nepřepisuje alias a nedeaktivuje certifikát, jen blokuje (`PODPIS`, N14).

**Texty:**

- bez klíče, hesla, certifikátu, SignedInfo, Dat, EIČ a aliasu;
- bez `message` cizí výjimky a bez popisu `CFError`;
- `cause = null`;
- max. 200 znaků.

### 3.4 Dispatcher a zaseknutý podpis (B1, K2)

`priprav` je ne-suspend a blokující a podpis nelze přerušit (IPC keystore). `withTimeoutOrNull` kolem `withContext(…) { priprav }` nepomůže: `withContext` čeká na doběhnutí blokujícího volání. **Pravidla pro `core` (PR 6):**

1. Podpis běží na vlastním jednovláknovém dispatcheru `Dispatchers.IO.limitedParallelism(1)`, odděleném od zápisů DB.
2. Volá se přes `async` v dlouho žijícím scope `PokladnaCore`, čeká se `withTimeoutOrNull(LIMIT_PODPISU ≈ 10 s) { deferred.await() }`.
3. Po vypršení:
   - pokus → `LOKALNI_CHYBA/PODPIS`, blokace `PODPIS` s automatickým pokusem po 15 min (N14);
   - zaseknuté vlákno se opustí, výsledek opožděného podpisu se zahodí;
   - nový podpis se nespustí, dokud starý neskončí (příznak `podpisBezi` → hned `PODPIS` bez čekání ve frontě dispatcheru).
4. **Proč `PODPIS`, ne dočasně:** D-f povoluje „dočasně“ jen pro konkrétní kódy. Zaseknutí na 10 s je vada úložiště, ne zamčený telefon. N14 přesto zajistí automatický pokus.
5. UI prodeje na první pokus nečeká déle než mezní doba + rezerva (~1 s). Pak ukáže „odesílá se“ a pokus doběhne na pozadí.
6. Test PR 6: signer, který nikdy neskončí, neblokuje dávku ani prodej. Druhý pokus nespustí druhý podpis.

**D9 – pomocná funkce:** doporučuji ji v `core`, ne v `eet`. Potřebuje scope s životním cyklem `PokladnaCore` a stav `podpisBezi`, oboje patří `core`. `eet` zůstane bez scope a dispatcherů. Spike a testy volají `priprav` přímo (O10).

`dat_odesl` vzniká v T4 před podpisem (K6). Běžně jde o desítky ms. Při limitu 10 s může `dat_odesl` předcházet skutečnému odeslání až o ~10 s. To je přípustné, kontrola stáří u FS je jen propustná.

### 3.5 `HttpClient` a `shared`

- **Veřejné API klient nepřijímá** (předpoklad 3c). `shared` dodá přes Koin jen `single<EetOdesilacFactory> { ktorEetOdesilacFactory(povolena) }`:
  - `debug`: `{PLAYGROUND}`;
  - `release`: `{PRODUKCE}`; zkušební proces (`45`) odesílač nemá vůbec (vývojářský režim s `{PLAYGROUND}` zrušen, R22);
  - **brána B-2:** dokud platí `OVERENI_PODPISU_ODPOVEDI == false`, `vytvor(PRODUKCE)` vyhodí IAE. `shared` to v release musí ošetřit (stav „ostrý provoz zatím nepovolen“), aplikace nesmí spadnout.
- **Jeden klient na proces** (`eetHttpClient`), sdílený oběma prostředími. **Nezavírá se**, žije s procesem. Factory je bezstavová.
- Interní konstruktor je jen pro testy. Kontroluje `https` a `zakazanePluginy()`. `Logging` detekovat nejde, proto je v kap. 8 grep v CI.
- `core` kontroluje `odesilac.prostredi == prostrediDb` (`16` 5.5). To je skutečná ochrana prostředí. `require` v `odesli` chrání jen vztah zpráva ↔ odesílač (D2).

---

## 4. Mapování na `16` kap. 5.2 a 5.5

### 4.1 Příprava → pokus (T4a)

| `druh` | `pokus_odeslani` | `Vysledek` | Tržba / blokace |
|---|---|---|---|
| `KLIC_DOCASNE_NEDOSTUPNY` | `LOKALNI_CHYBA` / `KLIC_DOCASNE_NEDOSTUPNY` | `KlicDocasneNedostupny` | `CEKA`, za 1 min; 2× v popředí odemčeno → `PODPIS` (D-f) |
| `KLIC_CHYBI` | `LOKALNI_CHYBA` / `KLIC_CHYBI` | `LokalniChyba` | `CEKA`, `PODPIS`, pokus po 15 min (N14) |
| `PODPIS` (i zaseknutý podpis, kap. 3.4) | `LOKALNI_CHYBA` / `PODPIS` | `LokalniChyba` | totéž |
| `VELIKOST` | `LOKALNI_CHYBA` / `VELIKOST` | `LokalniChyba` | `CEKA`, `SYSTEMOVA` |
| **`SESTAVENI`** | `LOKALNI_CHYBA` / **`SESTAVENI`** (nová hodnota CHECK) | `LokalniChyba` | `CEKA`, **`SYSTEMOVA`**; relevantní pokus pro blokace (N6) jako `VELIKOST` |

`text` = `popis`. Další pokus má `prvni_zaslani = true` (R24). `DuvodPokusu.z(druh)` mapuje 1 : 1.

### 4.2 Pseudokód `odesliJednu` (náhrada `16` ř. 842–848)

```kotlin
val p = podpis.priprav(odesilac, cert.signer, pokus.hlavicka, t.dataXml)   // kap. 3.4: async + limit, vrací Priprava
val zprava = when (p) {
    is Priprava.Ok -> p.zprava
    is Priprava.Chyba -> { /* T4a: naLokalniChybu(DuvodPokusu.z(p.druh), p.popis) v NonCancellable */ }
}
if (!zprava.jeCerstva()) { /* naLokalniChybu(ZASTARALA) – bez blokace, nic neodešlo; tržba CEKA, další pokus hned (nové uuid, dat_odesl) */ }
val o = odesilac.odesli(zprava, mezniDoba.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS))
v = Klasifikace.vyhodnot(o.result, zprava.uuidZpravy, prostrediDb)          // 18 kap. 4
```

- Kolem `priprav` není žádný `catch (Exception)`.
- **Stáří zprávy (v2.1, oponent k2-2):** stáří není chyba programu – iOS/Doze může proces mezi `priprav` a `odesli` uspat. `core` proto před `odesli` volá veřejné `PripravenaZprava.jeCerstva()` (≤ 50 s, `MAX_STARI_CERSTVA`; `require` v `odesli` ≤ 60 s – hystereze proti uspání procesu mezi voláními). **v2.3 (S1):** stáří se měří monotónními hodinami (stojí ve spánku zařízení) **i** reálnými (`epochSecondsNow() − dat_odesl`, běží ve spánku, zahrnuje i dobu podpisu); zastaralá je zpráva, kterou za zastaralou označí kterékoli z nich. Hodiny posunuté dozadu: `jeCerstva` toleruje 5 s (`TOLERANCE_ZPET_CERSTVA`: kvantování na celé sekundy, krokové korekce NTP), pojistka 15 s (`TOLERANCE_ZPET`, hystereze); větší posun dozadu i posun dopředu → zastaralá. Zastaralou zprávu neodešle: pokus → `LOKALNI_CHYBA` s `duvod = ZASTARALA` (neblokuje, `prvni_zaslani` zůstává `true` podle R24, protože nic neodešlo) a tržba se zkusí hned znovu s novým pokusem. `require` v `odesli` zůstává jen jako pojistka. Test v PR 6.
- Zrušení během podpisu → `finally` → `PRERUSENO`. Další pokus pak má `prvni_zaslani = false`, i když nic neodešlo (K4). Úkol pro PR 6: příznak „odesílání zahájeno“ (kap. 8).

### 4.3 Odeslání

`OdeslaniVysledek.result` → `Klasifikace.vyhodnot` podle `18` kap. 4 beze změny. `TIMEOUT` znamená jen naši mezní dobu, `SIT` ostatní výjimky.

---

## 5. Varianty a rozhodnutí

| # | Otázka | Doporučeno | Důvod |
|---|---|---|---|
| D1 | Chyby přípravy: A výjimky (`16` 5.5); **B sealed `Priprava` + `EetPodpisException` jen signer → `priprav`**; C `sign` vrací výsledek | **B** | Exhaustivní `when`, `core` nic nechytá. C by měnilo golden testy. |
| D2 | **Vazba zpráva ↔ odesílač**: **A pole `prostredi` + `require` + internal konstruktor**; B phantom typ; C reference na odesílač | **A** | Chrání jen proti záměně zprávy mezi odesílači. Ochrana prostředí je `check` v `core`, `PolitikaProstredi` a `povolena` ve factory (B3). |
| D3 | `EetClient`/`Pokus`: **odstranit**; fasáda; `@Deprecated` | **odstranit** | Jediná cesta k síti |
| D4 | `priprav`: **ne-suspend**; `suspend` s IO uvnitř | **ne-suspend** | Čistá funkce. Limit a dispatcher řeší `core` (kap. 3.4). |
| D5 | Mezní doba: **`withTimeoutOrNull` jen kolem `posliSoap`**; `withTimeout` + catch (E5); `HttpTimeout` | **první** | Vnější zrušení propadne a parse je mimo mezní dobu |
| D6 | Mez 2–20 s v `eet` i v DB + `coerceIn` v `core` | ano | Pojistka enginu 30 s, BG task ~25 s (O2) |
| D7 | Výměna přes `posliSoap` (3c) | ano | SaveBody |
| D8 | Klient vlastní `eet`, jeden na proces, nezavírá se | ano | `shared` nemůže přidat plugin |
| D9 | Limit zaseknutého podpisu: **v `core`**; pomocná funkce v `eet` | **`core`** | Kap. 3.4, O10 |

---

## 6. Testy

`commonTest` (JVM + `iosSimulatorArm64`), pokud není uvedeno jinak.

Čas:

- interní konstruktor a `EetPriprava` přijímají `TimeSource.WithComparableMarks` a reálné hodiny `() -> Long` (v2.3); testy předají `testScheduler.timeSource` (virtuální čas pro `durationMillis`, stáří a timeout s `MockEngine` na testovacím dispatcheru [ověřit `MockEngineConfig.dispatcher`]);
- testy v reálném čase běží ve `withContext(Dispatchers.Default)` s `timeoutMs = 2000`.

### 6.1 `EetPripravaTest`

1. **Data bajtově beze změny** při `prvni` i `opakovani` (úsek mezi `</v4:Hlavicka>` a `</v4:Trzba>` == `dataElement`), i s `&amp;`, `&quot;` a nepovinnými atributy.
2. **Opakování:**
   - nové UUID;
   - `prvni_zaslani="false"`;
   - `dat_odesl`;
   - `opakovani(now, overeni = true)` zachová `overeni="true"` (B9);
   - `null` → atribut chybí.
3. Nová obálka pro každý pokus (`bodyId`, `SignatureValue`), signer se zavolá jednou.
4. **Hranice limitu** se trefí délkou Dat: certifikát fake signeru nastaví velikost hrubě, `porad_cis`/`id_pokl` po 1 B v mezích masek. `= limit` → `Ok`, `+1` → `VELIKOST`. Data delší než limit → `VELIKOST` a signer se nezavolá.
5. **Kontrola Dat** → `SESTAVENI` a signer se nezavolá v těchto případech:
   - vložené `></v4:Data></v4:Trzba><v4:Trzba><v4:Data …`;
   - nekanonické Data (jiné pořadí atributů, mezera navíc, `'` místo `"`, neescapované `>`);
   - neznámý atribut;
   - dva elementy, dítě, text;
   - neplatné `celk_trzba` nebo `eic_popl`;
   - neplatné UUID nebo `dat_odesl`.

   `popis` přitom neobsahuje hodnotu EIČ ani částku.
6. **Signer:**
   - `EetPodpisException` každého druhu → odpovídající `druh`;
   - `RuntimeException("TAJNE-123")` ze `sign` i z `certificateDer` → `PODPIS` (delegát) a `popis` neobsahuje „TAJNE-123“;
   - výjimka vlastního kódu (podstrčená přes interní hook) → `SESTAVENI`.
7. `toString()` je bez Dat. `velikostB == bytes.size`.
8. **JVM s testovacím `.p12`** (přes Gradle, `EET_P12_DIR`):
   - `EetPriprava` → podpis ověřený veřejným klíčem certifikátu;
   - obálka se zapíše do `build/eet-verify/obalka.xml` a `tools/eet-verify` ji ověří (c14n, digest, podpis). Případné rozšíření nástroje o vstupní soubor je [ověřit].

### 6.2 `EetOdesilacTest` (`MockEngine` + `eetZaklad()`, interní konstruktor)

1. Šťastná cesta:
   - `SOAPAction`;
   - `Content-Type: text/xml; charset=utf-8`;
   - tělo == `bytes`, `requestBytes`;
   - výsledek `Prijato` s `httpStatus = 200` a `transactionId`.
2. Hostitel a cesta = `endpoint` pro `PLAYGROUND` (mock). `PRODUKCE` odesílač kvůli bráně B-2 nevznikne → jen test hodnoty `EetEnvironment.PRODUKCE.endpoint` (https, host); žádný testovací přepínač brány v produkčním kódu.
3. Jiné prostředí → IAE, mock nezavolán.
4. Mez: 1999 a 20 001 → IAE; 2000 a 20 000 projdou.
5. Timeout (virtuální čas) → `TIMEOUT`, `null`/`null`, `durationMillis == timeoutMs`.
6. Handler při zrušení vyhodí `IOException` → `TIMEOUT`. Test ověřuje jen pojistku O-5, ne chování skutečného enginu; pojistka je ekvivalentní mutant (kap. 0.1).
7. **Vnější zrušení:**
   - `job.cancel()` → zrušeno, výsledek nevznikne;
   - vnější `withTimeout(2500) { odesli(…, 10_000) }` → propadne `TimeoutCancellationException`.
8. **Výjimka enginu** → `SIT`:
   - zbloudilá `CancellationException` při aktivní korutině → `SIT` a **volající scope je po návratu aktivní** (`isActive`);
   - `IOException(<text požadavku>)` → `popis` neobsahuje `eic_popl` ani `celk_trzba` (B7);
   - `IllegalArgumentException` z `vymena` → `SIT`, volající scope aktivní, zpráva spotřebovaná (**v2.4 F10**, dříve „propadne“, B12);
   - `IllegalStateException("closed")` z `vymena` při aktivní korutině → `SIT`, volající scope aktivní (pořadí `catch`, O-9);
   - **iOS (`iosTest`):** `DarwinHttpRequestException(NSError(NSURLErrorDomain, −999))` z `vymena` (zrušená HTTP výzva 401, 3c `handleChallenge`) při aktivní korutině → `SIT` (ne zrušení), volající scope aktivní, `popis` = doména + kód [ověřit veřejný konstruktor; jinak ručně proti mocku 401 s výzvou].
9. **`SurovaOdpoved`:**
   - `PrilisVelke` → `TELO_PRILIS_VELKE` se statusem;
   - `NeplatneKodovani` → `NENI_XML`;
   - `transactionId` s `\r\n` a 100 znaky → očištěný na 64.
10. **Odpověď těsně před timeoutem** (handler vrátí odpověď a hned se posune virtuální čas za limit) → výsledek z odpovědi, ne `TIMEOUT` (O-8) [ověřit proveditelnost].
11. Zakázaný plugin, nebo endpoint bez `https` (podstrčený) → IAE v konstruktoru.
12. **Jednorázovost:**
    - druhé `odesli` → IAE;
    - **dvě souběžná `odesli`** (`async` ×2) → přesně jedno projde, mock zavolán jednou.
13. Stáří: zpráva starší než 60 s (virtuální čas) → IAE (`jeCerstva()` je false už od 50 s). **v2.3 (`StariZpravyTest`, monotónní i reálné hodiny virtuální):** spánek (monotónní stojí, reálný +2 h) → `jeCerstva` false, `odesli` IAE, výměna se nezavolá, zpráva se nespotřebuje; posun dopředu (reálný +61 s, monotónní +1 s) → zastaralá; posun dozadu −4/−5 s čerstvá, −6/−10 s zastaralá, pojistka −15 s projde, −16 s IAE; hranice reálného času 50/51 s (`jeCerstva`) a 60/61 s (`odesli`); monotónní hranice beze změny; odesílač předá své reálné hodiny přípravě; veřejná `EetPriprava.priprav` měří podle `epochSecondsNow`.
14. Factory: `vytvor(PRODUKCE)` při `povolena = {PLAYGROUND}` → IAE; pořadí kontrol `povolena` → brána B-2, test ověří důvod (text výjimky „nepovolené prostředí“), aby se nezaměnil s 15.
15. **Brána B-2:** `vytvor(PRODUKCE)` i při `povolena = {PRODUKCE}` → IAE, dokud `OVERENI_PODPISU_ODPOVEDI == false`; totéž interní konstruktor. Kontrola v `odesli` (v2.2) je bez přepínače brány v testu nedosažitelná; implementace ji pokrývá `BranaB2OdesliJvmTest` (Unsafe + reflexe, jen `jvmTest`), review (`kontrolor-eet`) ověřilo, že `check` stojí před `try`.
16. 3xx (`Telo("")` se statusem 302) → `Nedoruceno(REDIRECT)` z parseru.
17. Regrese 3a: typy výsledků projdou 1 : 1.
18. **Konstanty `posliSoapNa` (v2.4 F10):** kontroly v `posliSoapNa` běží uvnitř výměny (selhání = `SIT`), proto test, že produkční vstupy jsou platné: `MAX_TELO_BAJTU` projde `require`, `Url(endpoint)` všech prostředí je platné `https` s očekávaným hostem, hlavička `SOAPAction` projde Ktorem.
19. **IAE z kontrol před I/O (v2.4 F10):** prostředí, mez, stáří a jednorázovost → IAE propadne, výměna se nezavolá a odmítnutá zpráva se nespotřebuje (po návratu hodin projde).

### 6.3 Reálný engine (`jvmTest`, OkHttp)

Interní konstruktor s klientem z produkční konfigurace OkHttp (`eetOkHttp()` z 3c) **doplněné v testu o `CLEARTEXT`** (produkční `MODERN_TLS` na `http://127.0.0.1` skončí `UnknownServiceException`, 3c T12) a parametrem `vymena = { http.posliSoapNa(Url("http://127.0.0.1:<port>/…"), it, MAX_TELO_BAJTU) }` (`maxBajtu` v `posliSoapNa` nemá výchozí hodnotu). Server je lokální `java.net.ServerSocket`. Bez interceptoru.

- Server mlčí → `TIMEOUT` po ~`timeoutMs` (± 500 ms). Ověřuje O-5 na skutečném enginu.
- Server resetuje spojení → `SIT`. Server viděl **1 spojení a 1 požadavek** (bez retry).
- Vnější `cancel()` → propadne.
- Darwin: ručně proti playgroundu.

### 6.4 `KlasifikacePodpisuTest`

- **Android:**
  - `(33, transient)` → `DOCASNE`;
  - `(32, transient)` → `PODPIS`;
  - `klicNeexistuje` → `KLIC_CHYBI`;
  - `klicNenalezen` → `KLIC_CHYBI` (i na 31);
  - `fakta = null` → `PODPIS`.
- **iOS:**
  - `chranenaDataNedostupna = true` (s libovolným kódem) → `DOCASNE`;
  - −25308 → `DOCASNE`;
  - −25300 → `KLIC_CHYBI`;
  - ostatní → `PODPIS`.
- **`puvod`:** maska, ≤ 3 úrovně, cyklus v `cause`, `cause == null`.

### 6.5 Regrese, integrace, S-testy

| Test | Změna |
|---|---|
| `GoldenTest`, `PodpisTestovacimP12`, `verify_template.py`, `verify_fs_samples.py` | beze změny, musí projít |
| `PlaygroundIT` (ručně, z ČR) | interní konstruktor `PLAYGROUND`. Tvrzení z 3a zůstávají. Navíc: 2. pokus má bajtově stejná Data, `requestBytes ≤ limit`; ověřovací mód s `timeoutMs = 10 000` |
| S-test Android | emulátor API 31 a API 33: chyba keystore (smazaný alias → `KLIC_CHYBI`), na 31 bez pádu (`LinkageError`) |
| `shared` | po rebase na `feat/shared-zaklad`: `:androidApp:assembleDebug`, iOS framework, ručně „Playground FS“ |

---

## 7. Návaznost

### 7.1 PR 3a

3b staví na typech z `18` kap. 2 a na `MiniXml` z 3a. Smaže `EetClient.kt` a přepíše `EetClientTest` a `PlaygroundIT`.

### 7.2 PR 3c – předpoklad, slaďuje se s 3c

| `SurovaOdpoved` / stav | Mapování v 3b |
|---|---|
| `Telo` (vč. 3xx = `Telo("")` → `REDIRECT` z parseru) | `EetResponseParser.parse(status, text, txId)` (očištění v parseru) |
| `PrilisVelke` | `Nedoruceno(TELO_PRILIS_VELKE, status, Ocisteni.id(txId))` |
| `NeplatneKodovani` | `Nedoruceno(NENI_XML, status, Ocisteni.id(txId))` |
| výjimka (i IAE – v2.4 F10, ISE a zbloudilá CE při aktivní korutině) | `Nedoruceno(SIT)` |
| `IllegalStateException` (brána B-2) z `posliSoap` | nenastane: odesílač `PRODUKCE` nevznikne (konstruktor/factory) a `odesli` ověří bránu před `try` → ISE z **této** kontroly propadne, nikdy `SIT` (v2.2, 3c-1). Kdyby se přesto došlo ke `check` v `posliSoap` (3. vrstva uvnitř výměny), skončí `SIT` bez spojení (kap. 0.0d). |
| iOS: `DarwinHttpRequestException` −999 (`NSURLErrorCancelled`, 3c zrušila HTTP výzvu 401 v `handleChallenge`) | výjimka enginu → `Nedoruceno(SIT)`; **nezaměnit za zrušení korutiny** (propouští se jen `CancellationException` při neaktivní korutině) |
| Android: HTTP 401 | `Telo(401)` → parser (jako ostatní stavy) |
| `null` bez hotové odpovědi | `Nedoruceno(TIMEOUT)` |

`verze` 3b zatím nepoužívá. iOS 401 `Negotiate`: CFNetwork POST zopakuje bez dotazu delegáta – autor přijal jako známé riziko (3c).

**Kritérium přijetí 3b** (review 3c, oponent + bezpecak [STŘEDNÍ]): `EetClient.kt` smazán, v `*Main` žádný výskyt `EetClient` (starý klient obchází bránu B-2, one-shot tělo i limit těla); test 6.2/15 (`PRODUKCE` odmítnuta při vytvoření) zelený.

Od 3c (`19` v2) 3b použije:

- `posliSoap(prostredi, ByteArray)` a `posliSoapNa` (testy);
- `MAX_MEZNI_DOBA_MS`, `OVERENI_PODPISU_ODPOVEDI`;
- `zakazanePluginy()` a `eetZaklad()`.

Rozdělení souborů:

| PR | Soubory |
|---|---|
| 3b | `odesilani/*` (nové); `Platform.kt` (nový expect); v `Platform.*.kt` jen modifikátor `internal` u `defaultHttpClient`; smazat `EetClient.kt`; `xml/EetMessageBuilder.kt`; `crypto/EetSigner.kt`; `crypto/EetPodpisException.kt`, `KlasifikacePodpisu.kt`, `PodpisChyby.{android,ios}.kt` (nové); `P12Loader.*` (jen `sign()`); `model/Trzba.kt` (`opakovani`); `eet/build.gradle.kts` (`implementation`); testy; `DiagnostikaScreen.kt` |
| 3c | `Platform.{android,ios,jvm}.kt`, `transport/*`, vlastní testy |

3b změní `defaultHttpClient()` v `expect` i ve všech `actual` na `internal` a `api` → `implementation`. 3c mění jen těla actualů, kolize je triviální.

**Pořadí merge: 3a → 3c → `feat/shared-zaklad` → 3b** (O6).

### 7.3 `feat/shared-zaklad` a spike

- 3b **nemění `App.kt`**. Spike se upraví v `DiagnostikaScreen.kt` až po merge `feat/shared-zaklad`.
- Spike:
  - si Data serializuje sám (`EetXml.dataElement(EetXml.dataAttributes(data))`);
  - používá `ktorEetOdesilacFactory(setOf(PLAYGROUND)).vytvor(PLAYGROUND)` (spike potřebuje odesílač, Koin ho jen dodá);
  - volá `priprav` ve `withContext(Dispatchers.Default)` a `odesli(…, 10_000)`;
  - výpis má stejný formát jako dřív.
- **V release** smí spike odeslat jen `overeni = true` (R22). Ostrý mód na playground jen v `debug` (O12).
- Když `feat/shared-zaklad` nebude včas mergnutý: **doporučuji počkat**. Záložně lze minimálně upravit `App.kt` (jen sekci „Playground FS“). Řídicí session si přeje `App.kt` neměnit, rozhodne autor (O6).

### 7.4 PR 4 a PR 6

- **PR 4:**
  - aliasy;
  - `getKey == null` a −25300 → `KLIC_CHYBI` bez mazání čehokoli (kap. 3.3);
  - sonda „chráněná data nedostupná“;
  - **kontrola prostředí certifikátu v signeru** (B3 b, N-4).
- **PR 6:**
  - kap. 3.4 (limit podpisu), kap. 4.2, `coerceIn`;
  - příznak „odesílání zahájeno“ (K4);
  - fake odesílač s `EetPriprava`.
  - **chyba programu z `odesli`** (výjimka mimo zrušení, tj. IAE/ISE vč. brány B-2): `core` ji zaloguje bez dat a nastaví na prostředí blokaci `SYSTEMOVA` (uvolní aktualizace nebo zásah) – žádná smyčka `PRERUSENO` při každém spouštěči (oponent v2.2 [NÍZKÉ] 3, schváleno autorem 12. 12. 2026). Od v2.4 (F10) vzniká jen z kontrol před I/O; přesná pravidla (`ZASTARALA` / `PRERUSENO` / `SYSTEMOVA`) v `28` kap. 4.3;
  - Integrační kontroly s `MockEngine` zůstávají v `eet` (6.2, 6.3).

---

## 8. Dopady na ostatní dokumenty

### Pro PR 2 ihned (řídicí session předá hned po schválení autorem, ne až po merge 3a)

Postup (dohoda s řídicí session): po schválení `20` autorem je přidá PR 2, pokud bude ještě otevřený. Jinak je doplní 3b přímo v `.sq` a přegeneruje `core/src/commonMain/sqldelight/databases/1.db`. v1 není zmrazená, migrace není potřeba; musí projít `verifyMigrations` a test `sqlite_master` (zlatý seznam). V tom případě 3b mění i `core/` (jen schéma).

**Stav 12. 12. 2026:** PR 2 byl ještě otevřený, řídicí session všechny tři změny předala koderovi PR 2 (vč. `16` kap. 4.3). 3b je v `.sq` nedoplňuje; při implementaci jen ověřit, že jsou v main.

- `mezni_doba_ms INTEGER NOT NULL CHECK (mezni_doba_ms BETWEEN 2000 AND 20000)`;
- `pokus_odeslani.duvod` CHECK + `'SESTAVENI'` a `'ZASTARALA'` (zastaralá zpráva podle `jeCerstva` neodeslána, kap. 4.2; nezakládá blokaci, není relevantní pokus N6);
- `SESTAVENI` v definici relevantního pokusu (N6) a blokace `SYSTEMOVA` (`16` kap. 5.3) vedle `VELIKOST`.

### Pro dokumentaristu (po merge 3a a schválení)

| Soubor | Změna |
|---|---|
| `16` kap. 3.4 | `EetOdesilac`, `Priprava` (+ `SESTAVENI`), `PripravenaZprava`, `OdeslaniVysledek`, `ktorEetOdesilacFactory(povolena)`. Implementace i `HttpClient` jsou v `eet`, `shared` dodá jen factory. |
| `16` kap. 5.2, 5.3 | řádek `SESTAVENI` → `SYSTEMOVA`; zaseknutý podpis → `PODPIS`; Android `requiresUserAuthentication` → `PODPIS`; iOS „chráněná data nedostupná“ → dočasně |
| `16` kap. 5.5 | kap. 4.2; **pravidla zaseknutého podpisu** z kap. 3.4 (dispatcher `limitedParallelism(1)`, `async` v dlouho žijícím scope, `withTimeoutOrNull(LIMIT_PODPISU ≈ 10 s)`, po vypršení `PODPIS`, nový podpis až po doběhnutí starého, test „signer, který neskončí, neblokuje dávku ani prodej“); příznak „odesílání zahájeno“ pro `prvni_zaslani` (K4) |
| `16` kap. 5.11 | `coerceIn(2000, 20000)` povinně s testem; mezní doba měří celou výměnu, ne podpis ani parse; UI prodeje nečeká déle než mezní doba + rezerva |
| `16` kap. 9 | fake odesílač přes `EetPriprava`; integrační řádek s `MockEngine` → testy `eet` |
| `16` kap. 10 | E5 → „řeší `20`, PR 3b“ |
| `01` kap. 2 | výklad limitu: 12 kB = [náš výklad] konzervativně 12 000 B celé obálky v UTF-8 (O9) |
| `17` kap. 3, 4 | podpis není v mezní době; mezní doba 2–20 s; vnější zrušení nevede na výsledek; Data se před podpisem kontrolují, ale nemění |
| `12` | PR 3b → `20`. **Brána ostrého provozu:** `OVERENI_PODPISU_ODPOVEDI = true` až po fázi 5 (O13). **Brána prvního releasu:** diagnostika jen v `debug` (v release jen `overeni=true`), heslo `.p12` nikdy do logu. **CI:** grep na `addInterceptor`/`CLEARTEXT` v `*Main` (B14); pojistka (detekt/Gradle) proti závislosti `ktor-client-logging` (B4); volitelně detekt `ForbiddenMethodCall` na `posliSoapNa` mimo `EetTransport.kt` a testy (návrh 3c) |
| `00` | řádek `20-navrh-eet-odesilani.md` |
| `CLAUDE.md` (Moduly) | `EetClient` → `EetOdesilac` (po merge, dokumentarista) |
| `18` kap. 8 | odkaz na `20` |

### Úkoly z implementace 3b (stav po review; `12` a `16` mění řídicí session / PR 6, ne 3b)

| Kam | Úkol |
|---|---|
| `16` (PR 6, `core`) | `jeCerstva` je 50 s (ne 60 s) a od v2.3 i podle reálného času (`dat_odesl`; chybná hodnota `dat_odesl` z `core` → zpráva hned zastaralá); chyba programu z `odesli` → blokace `SYSTEMOVA` (viz kap. 7.4); ~~`IllegalArgumentException` z enginu po odeslání (kontrolor N4) – test nebo poznámka~~ (splněno v2.4 F10: → `SIT`, test 6.2/8); klasifikace `TIMEOUT` ≡ `SIT` (O-8); **invariant:** serializace Dat (`EetXml.dataElement`, `escapeAttr`) je zmrazená – každá změna potřebuje test proti uloženým Datům, jinak čekající tržby skončí `SESTAVENI` (oponent N3). Ověřeno: `GoldenTest` hlídá přesný řetězec Body vč. `dataElement` jen pro vzory FS (bez `&`/`"`); `escapeAttr` s `&`/`"` golden nehlídá (jen `EetPripravaTest`, že takový vstup skončí `SESTAVENI`); `shared` musí u `vytvor` chytat obecně `Exception` |
| `16` (PR 6) – kontrolor v2.3 | ř. ~951: „starší 60 s“ → „starší 50 s (`jeCerstva`, monotónní i reálné hodiny; pojistka `odesli` 60 s)“; ř. ~1171 odchylka hodin `dat_prij − (dat_odesl + trvani/2)` je zkreslená až o 50 s (zpráva čeká po `dat_odesl`) → měřit od reálného času na začátku `odesli`, nebo zkreslení zapsat; **skok reálných hodin mezi `jeCerstva` a `odesli`** (> ~+10 s nebo za −15 s) vyvolá IAE → **rozhodnuto 13. 12.:** když `odesli` vyhodí IAE, `core` znovu zavolá `zprava.jeCerstva()`; `false` → `LOKALNI_CHYBA/ZASTARALA` bez blokace a nové sestavení, jinak chyba programu → `SYSTEMOVA` (zpráva se nespotřebuje, `require` stáří stojí před `compareAndSet`). **v2.4: pravidlo nahrazeno `28` kap. 4.3** (`MEZ_BEZ_IO_MS`, větev `PRERUSENO`) |
| `16` (PR 6) – oponent v2.3 | **smyčka ZASTARALA** (rozhodnuto 13. 12.): `dat_odesl` výhradně z `epochSecondsNow()` těsně před `priprav` (s testem) + pojistka: 3× po sobě `ZASTARALA` bez odeslání → odklad a log, při opakování blokace s upozorněním |
| PR 4 | `eicFromSubject`: číst přímo RDN CN a porovnat celé s `^CZ[0-9]{8,10}$` (kontrolor N3, tester N3) |
| `12` (CI) | místo jen `ktor-client-logging`: zakázat `io.ktor` v build souborech `shared`/`core` a import `io.ktor.*` v jejich zdrojích (bezpecak N1b), detekt `ForbiddenImport` nebo grep; volitelně detekt `ForbiddenMethodCall` na `posliSoapNa` |
| `CLAUDE.md` (po merge) | Moduly: `EetClient` → `EetOdesilac`; odkaz na `19`, `20` |
| Otevřené otázky na autora (jen výčet) | ~~stáří i podle reálného času (S1, N2)~~, ~~`EetMessageBuilder`/`SignedMessage` `internal` (N1a)~~, ~~sjednocení limitu 12 000 vs 12 288~~ – rozhodnuto a implementováno v2.3 (kap. 0.0c); ~~`LIMIT_ZPRAVY_B` veřejný pro `core`~~ (zůstal `internal`, `core` ho nepotřebuje – kap. 0.1, PR 5a); zapojení odesílače do Koinu v PR s `core`/`shared` |

---

## 9. Otevřené otázky pro autora

**Rozhodnuto 13. 12. 2026 (cílené ověření v2.3):** potvrzeny detaily kodera (tolerance zpět 5 s / pojistka 15 s, stáří od `dat_odesl`, `EetDiagnostika` v `vzory`; `goldenTest` bere celý načtený certifikát); `EetXml.body`/`signedInfo`/`envelope`/`hlavickaElement` → `internal` (dokončení N1a); pro PR 6: IAE z `odesli` → znovu `jeCerstva()` → `ZASTARALA` místo `SYSTEMOVA` (v2.4: nahrazeno `28` kap. 4.3); zdroj `dat_odesl` + pojistka proti smyčce `ZASTARALA` (kap. 8).

**Rozhodnuto 13. 12. 2026:** v2.3 (kap. 0.0c) – stáří i podle reálného času, `EetMessageBuilder` internal + CI zákaz `io.ktor`, jediný limit 12 000 B, noční rozhodnutí potvrzena.

**Rozhodnuto 12. 12. 2026:** autor schválil všechna doporučení (tučně) O1–O13 a v2.2: 3c-1 kontrola brány v `odesli` před `try` (bez `EetBranaException`), O14 **A**. Autor schválil i `19` v2 (brána B-2 ve 3 vrstvách, O1 „B-2“), rozhraní 3c z kap. 3.2 a 7.2 tím platí.

| # | Otázka | Varianty | Doporučení |
|---|---|---|---|
| O1 | Výsledek přípravy | A: výjimky (`16` 5.5); **B: sealed `Priprava`** | **B** (D1) |
| O2 | Mez mezní doby | A: bez meze; **B: 2–20 s** (eet + CHECK + `coerceIn`); C: 30 s | **B** |
| O3 | `EetClient`, `Pokus` | **A: odstranit**; B: fasáda | **A** |
| O4 | Neplatný vstup | – | **rozhodnuto v review:** `SESTAVENI` → `SYSTEMOVA` (CHECK v PR 2 ihned) |
| O5 | Neplatné kódování těla | – | **vyřešeno s 3c:** `NENI_XML` |
| O6 | Pořadí merge; `feat/shared-zaklad` nestihne | **A: 3a → 3c → `feat/shared-zaklad` → 3b**; při zpoždění **počkat**, záložně minimální úprava `App.kt` | **A + počkat** (řídicí session nechce měnit `App.kt`) |
| O7 | `cause` u `EetPodpisException` | **A: bez `cause`**; B: s `cause` | **A** |
| O8 | Android `requiresUserAuthentication` | **A: `PODPIS`**; B: dočasně | **A** |
| O9 | Limit zprávy | A: 12 288 B (12 × 1024); **B: 12 000 B** | **B**: reálné zprávy mají ~4–5 kB, nejednoznačnost „kB“ nic nestojí. Výklad do `01` kap. 2 |
| O10 | Zaseknutý podpis | **A: limit v `core` (≈ 10 s) → `PODPIS`**; B: → dočasně; C: pomocná funkce v `eet` | **A**: D-f, scope patří `core` (kap. 3.4) |
| O11 | `TrzbaHlavicka.opakovani` | **A: povinný parametr `overeni`**; B: metoda instance `h.dalsiPokus(now)` | **A**: `core` skládá hlavičku z DB bez předchozí instance, povinný parametr je vidět u každého volání |
| O12 | Spike v release | **A: v release jen `overeni=true`, ostrý mód na PG jen v `debug`**; B: celý spike jen v `debug` | **A** (R22); B je přísnější, pokud S-testy v release nepotřebuješ |
| O13 | Brána B-2: `OVERENI_PODPISU_ODPOVEDI = false` blokuje `PRODUKCE` (v 3c součást O1 / otázka „B-2“, schváleno) | **A: ano, `vytvor(PRODUKCE)` → IAE už při vytvoření + `posliSoap` ISE jako druhá vrstva** (v2.2: navíc `odesli` před `try`, kap. 0.0a); B: jen `povolena` | **předpoklad, doporučení A**: technická brána ostrého provozu (`18` kap. 9) nezávislá na konfiguraci `shared`. `povolena` (R22) zůstává jako první vrstva; produkce musí projít oběma. |
| O14 | Ověřovací mód (`overeni=true`) v produkci před zrušením brány B-2 (3c-3; onboarding krok 6, `06` F-10) | **A: brána zůstává tvrdá** (žádný provoz na produkci, dokud `OVERENI_PODPISU_ODPOVEDI == false`); B: výjimka pro `overeni=true` (FS kladnou odpověď ověřovacího módu – chyba 0 – nepodepisuje, ověření podpisu odpovědi ji tedy nepotřebuje) | **A**: onboarding s produkcí má smysl až s ostrým provozem, tj. po zrušení B-2 ve fázi 5; B mění vrstvu 3c (`posliSoap` nezná `overeni`, musel by dostat příznak nebo bránu přesunout do 3b) a otvírá cestu na produkci dřív. Pokud chceš ověřit vlastní ostrý certifikát před fází 5, je to argument pro B – rozhodnutí lze odložit do fáze 5. |

### Rizika

| Riziko | Opatření |
|---|---|
| Engine po zrušení vyhodí jinou výjimku nebo zrušení zabalí | pojistka `ensureActive`; test 6.3 s OkHttp; Darwin ručně |
| Zaseknutý AndroidKeyStore | limit podpisu v `core` (kap. 3.4), `PODPIS` + N14 |
| `KeyStoreException` na API 31–32 | `@RequiresApi(33)`, guard, `LinkageError`, S-test API 31 |
| −25308 a „chráněná data“ dnes nevznikají | čistá klasifikace s testy; reálně PR 4 a S-test se zamčeným telefonem |
| `Logging` v klientu | `eet` klient nepřijímá; grep a detekt v CI (kap. 8) |
| `SESTAVENI` zablokuje celou frontu kvůli jedné vadné tržbě | vědomě (vadná Data = vada programu nebo zálohy); uvolní aktualizace nebo zásah |
| Dohoda s 3c se změní | změny jen v `KtorEetOdesilac.kt`, mapování v jedné tabulce (7.2) |

---

## Odkazy

- `16` kap. 3.4, 3.5, 5.2–5.5, 5.10, 5.11, 7, 9, 10; `17` kap. 2–4; `18` kap. 2, 4, 8; `19` (3c)
- Android `android.security.KeyStoreException`: https://developer.android.com/reference/android/security/KeyStoreException
- kotlinx.coroutines `withTimeoutOrNull`: https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/with-timeout-or-null.html
- Ktor `HttpRequestTimeoutException` (Ktor 3: `IOException`): https://api.ktor.io/ktor-client-core/io.ktor.client.plugins/-http-request-timeout-exception/index.html
- Apple Developer Forums k −25308 (vlákna 748434, 697263)
