# 37 – Návrh: ověření podpisu odpovědi FS (fáze 5, brána B-2)

**Stav: v1 – návrh architekta 16. 12. 2026, čeká na review (`oponent`, `bezpecak`, `kontrolor-eet`) a schválení autorem.** Jen návrh: signatury, pseudokód, tabulky a testy, žádný produkční kód. Ostatní dokumenty se nemění, dopady jsou v kap. 16.

**Zadání (autor 16. 12. 2026):** `eet` ověří XML podpis potvrzení FS a certifikát proti řetězci I.CA přibalenému v aplikaci; `core` vezme výsledek jako zdroj `podpisOveren`. Bezpečnost úměrně (pokladna, ne banka), CI nezpřísňovat; ochrana klíče, úplnost evidence a B-2 beze změny. **Konstanty B-2 `OVERENI_PODPISU_ODPOVEDI` (`eet`) a `OSTRY_PROVOZ_CORE` (`core`) zůstávají `false`**, přepnutí je samostatné rozhodnutí autora (kap. 13).

**Vazby:** `01` kap. 4, 5, 6 · `02` kap. 1.1, 4.2 · `17` kap. 2, 3, 5 · `18` kap. 3.8, 4 · `19` kap. 3.7, 4 (B-4), 6 · `20` O-3 · `26` D11 · `28` kap. 4.2, 10.3, 14.3 (Z18) · `29` kap. 1.5 · `31` kap. 2, 3.1 (bz d7), 4.1 · `12` fáze 5, 6.

**Zdroje FS:** ROZH 5.3 („potvrzovací datové zprávy … opatřeny elektronickým podpisem“); PG-CZ a PR-CZ kap. 3.3 (vydavatel `I.CA Public CA/RSA 06/2022`, SN 100000002 a 100001063; subjekt); SEM s. 44, 53 („Klient ověřuje podpis odpovědi“, „O = Generální finanční ředitelství“, „Může se kdykoli změnit při zachování atributů“, „Ověřujte O při zpracování odpovědi“).

**Značení:** **[V n]** rozhodne autor (kap. 14, 15) · **[D]** drobnost, zvolena doporučená varianta · **[K0]** ověří krok 0 na skutečných odpovědích (kap. 3) · **[ODCHYLKA]** odchylka od schváleného dokumentu · **[MERGE]** podmínka merge.

---

## 0. Změny a verze

| Verze | Datum | Změna |
|---|---|---|
| v1 | 16. 12. 2026 | první návrh |

---

## 1. Kontext a rozsah

### 1.1 Proč

- Bez ověření podpisu podvrhne útočník s důvěryhodnou CA (na iOS stačí uživatelský profil, `19` kap. 4) `Prijato`. Tržba je pak `POTVRZENA` bez evidence u FS a už se nepošle. Proto B-2: do PRODUKCE se neodesílá, dokud se podpis neověřuje (`19` kap. 3.7, `28` F6).
- **Důležité pro posouzení rizika výpadku ověření:** když ověření selže u pravé odpovědi FS (např. FS vymění certifikát), FS tržbu **přijal a eviduje**. Selže jen naše potvrzení: tržba zůstane `CEKA`, opakuje se (FS deduplikuje podle šestice z `01` kap. 3) a od 24 h upozorňuje. Evidenční povinnost tím porušena není. Fail-closed je proto správná volba i při riziku výpadku.

### 1.2 Rozsah

- **`eet` (PR 1):** věrný strom v `MiniXml`, exc-c14n přijatého XML, ověření `ds:Signature` nad `soap:Body`, certifikát a kotva I.CA, kontrola subjektu, výsledek v `EetResult.Prijato.podpis`, krok 0 (zachycení skutečných odpovědí PG a nezávislé ověření v Pythonu).
- **`core` (PR 2):** skutečný `ZdrojOvereniPodpisu`, text důvodu u `PODPIS_NEOVEREN`, chování PG, příznak ve `StavFronty`, testy brány.

### 1.3 Mimo rozsah

| Co | Kam / proč |
|---|---|
| přepnutí `OVERENI_PODPISU_ODPOVEDI`, `OSTRY_PROVOZ_CORE` | samostatné rozhodnutí autora, kap. 13 |
| revokace (CRL, OCSP) certifikátu GFŘ | nebude ve v1, kap. 6.5 |
| podpis `Chyba`, `Fault`, `OverenoOk` | FS je nepodepisuje (ROZH tab. 1, `01` kap. 5.2); B-3 trvá (`19` kap. 6) |
| UI (banner „aktualizujte aplikaci“) | fáze 4; `core` dá jen příznak (kap. 8.2) |
| TLS pinning | beze změny (`19` O1 A) |
| `EetXml`, `EetPriprava`, podpis zprávy | beze změny; `GoldenTest`, `SignatureJvmTest`, `verify_template.py` musí projít |
| schéma DB | beze změny (`podpis_overen`, `PODPIS_NEOVEREN`, `trzba_potvrzeni_podpis` už jsou) |

---

## 2. Analýza stávajícího kódu

| Místo | Co umí | Co chybí |
|---|---|---|
| `xml/EetXml.kt` | **jen šablony vlastních zpráv** přímo v kanonickém tvaru (Body, SignedInfo) | kanonizace **přijatého** XML; odpověď v kanonickém tvaru nemáme |
| `xml/MiniXml.kt` (`XmlElement`) | striktní, bez DTD, limity; prvky a atributy podle lokálního jména | zahazuje `xmlns` a prefixy, text slepuje bez pořadí uzlů, nemá rodiče, nenormalizuje konce řádků ani hodnoty atributů (XML 1.0 §2.11, §3.3.3), PI přeskočí bez stopy |
| `xml/EetResponseParser.kt` | právě jedno `Body`, hodnoty `Prijato` čte z jeho `Odpoved`; nikdy nehází | ověření podpisu, prostředí na vstupu |
| `crypto/OvereniPodpisuRsa.kt` | SHA256withRSA z DER certifikátu, fail-closed; JCA (JVM, Android) a `SecKeyVerifySignature` (iOS) | jen SHA-256 (podpis certifikátu vydavatelem může být SHA-384/512 [K0]); KDoc říká „ne ověření odpovědi FS“ |
| `certifikat/DerCteni`, `CteniX509` | striktní DER (E7), platnost, SKI/AKI, KU, BC, RSA | nevrací `tbsCertificate`, `signatureAlgorithm`, `signatureValue` |
| `certifikat/JmenoX500` | jen `cn` | přístup k atributu podle OID (O `2.5.4.10`, organizationIdentifier `2.5.4.97`) |
| `certifikat/ZnameCa` | CA EET pro **pokladní** certifikát | nepoužije se (jiná hierarchie); vzor pro `KotvyFs` (internal konstruktor, bz d7) |
| `crypto/Sha256`, `kotlin.io.encoding.Base64` | společný kód | – |
| `api/EetResult.Prijato` | POK, UUID, `dat_prij`, `test`, varování | informace o podpisu |
| `odesilani/KtorEetOdesilac.mapuj` | parse mimo mezní dobu (`20` O-3) | prostředí do parseru |
| `core/fronta/ZdrojOvereniPodpisu` | `VYCHOZI = { null }` pro obě prostředí | skutečný zdroj (požadavek `28` kap. 10.3: stabilní instance, pro PRODUKCI ≠ `VYCHOZI`) |
| `core/fronta/Klasifikace` | krok 4: PRODUKCE bez `podpisOveren == true` → `PODPIS_NEOVEREN` (`text = null`) | důvod do `text`; pořadí proti kroku 2 [V4] |
| DB | `pokus_odeslani.podpis_overen`, trigger `trzba_potvrzeni_podpis` (mimo PG jen s `podpis_overen = 1`), `datPrijOvereny`, `casFs` jen s ověřeným podpisem | nic |
| `tools/eet-verify/verify_fs_samples.py` | ověřuje **požadavky** (`*.eet.v4.req.xml` podepsané pokladními certifikáty PG) | **odpověď FS neověřuje; podepsanou vzorovou odpověď nemáme** (eet.gov.cz ji nezveřejňuje, `PlaygroundIT` tělo neukládá) → krok 0 |

---

## 3. Krok 0: skutečné odpovědi (podmínka implementace) [K0]

Bez skutečné podepsané odpovědi nelze navrhnout profil přesně (tvar `KeyInfo`, prefixy, `InclusiveNamespaces`, případný Timestamp). Proto je krok 0 prvním commitem PR 1 a **kontrolním bodem**.

1. `PlaygroundIT` s příznakem `EET_ZACHYTIT=1` (vedle `EET_PLAYGROUND=1`) uloží surová těla odpovědí (`Prijato`, chyba 0) do `eet/build/eet-odpovedi/` (mimo git). Zachytí se přes interní konstruktor `KtorEetOdesilac(vymena = …)`, který obalí `posliSoap` (jen `jvmTest`, produkční kód beze změny).
2. Nový `tools/eet-verify/verify_fs_responses.py <adresář>` (lxml + cryptography, `.venv`) jako nezávislá referenční implementace (obdoba `verify_fs_samples.py`):
   - vypíše profil (níže P1–P8);
   - ověří digest (c14n podstromu podle `Reference/@URI` s `PrefixList` z dokumentu), podpis SignedInfo, podpis leaf přibalenou mezilehlou I.CA a platnost k `dat_prij`;
   - vypíše subjekt a vydavatele leaf (veřejné údaje GFŘ), KU, kritická rozšíření, algoritmus podpisu.
3. Výsledek a datum do `09` (nový bod S) a do kap. 0 tohoto dokumentu.

**Předpokládaný profil (podle požadavků FS a struktury vzorů):**

| # | Předpoklad | Když neplatí |
|---|---|---|
| P1 | právě jeden `ds:Signature` v `Envelope/Header/wsse:Security` | stop, architekt |
| P2 | `CanonicalizationMethod` = exc-c14n (volitelně `InclusiveNamespaces`), `SignatureMethod` = rsa-sha256 | jiný RSA hash: doplnit; jiný typ: stop |
| P3 | právě jedna `Reference`, `URI="#…"` na `soap:Body` (`wsu:Id`), `Transforms` = jen exc-c14n, `DigestMethod` = sha256 | reference na `Odpoved` místo `Body`: povolit totéž s `Odpoved`; víc referencí: stop |
| P4 | `KeyInfo` → `wsse:SecurityTokenReference/wsse:Reference URI="#…"` → `wsse:BinarySecurityToken` (X509v3, Base64Binary) v témže `Security`; alternativně `ds:X509Data/ds:X509Certificate` | `KeyIdentifier`/`IssuerSerial` **bez certifikátu**: stop, rozhodne autor (vyžadovalo by pin leaf) |
| P5 | token nese jen leaf | mezilehlá v odpovědi: ignorovat (kotva je přibalená, [V1]) |
| P6 | žádný `wsu:Timestamp` ani jiná podepsaná část | podepsaný Timestamp: stop, architekt |
| P7 | v `Body` žádné instrukce zpracování (PI) | stop (c14n by je musela vykreslit) |
| P8 | leaf vydán `I.CA Public CA/RSA 06/2022`; subjekt podle PG-CZ 3.3; KU `digitalSignature`/`nonRepudiation`; žádná neznámá kritická rozšíření | doplnit kontroly podle skutečnosti, rozhodne architekt |

Odchylka „stop“ = nová verze návrhu před dalším kódem; u zásadní změny rozhodne autor.

---

## 4. Algoritmus ověření

### 4.1 Kde a kdy

- V `eet`: `KtorEetOdesilac.mapuj` → `EetResponseParser.parse(status, text, tx, prostredi)`. Po HTTP výměně, **mimo mezní dobu** (jako parse, `20` O-3). Cena: c14n několika kB a 2× ověření RSA, jednotky ms.
- Jen pro potvrzení (`Prijato`). `Chyba`, `Fault` a `OverenoOk` se neověřují (FS je nepodepisuje).
- **Nikdy nevyhodí:** každá výjimka → `Neoveren(INTERNI)`; `Error` propadne (jako parser).
- **Jeden strom:** parser i ověření pracují nad týmž objektem `XmlElement`. Hodnoty `Prijato` se čtou z `Body`, jehož identita (`===`) s podepsaným prvkem je podmínkou ověření. „Co se podepsalo, to se čte“ platí konstrukcí.

### 4.2 Kroky (první chyba končí)

```
vstup: koren (Envelope), body (jediné Body z parseru), prostredi, datPrij (z téhož body)

1  STRUKTURA OBÁLKY
   koren = {SOAP11}Envelope; přímé děti: ≤ 1 {SOAP11}Header, právě 1 {SOAP11}Body (=== body)   → STRUKTURA
   věrný strom bez nesvázaných prefixů a bez duplicitních atributů (NS URI, lokální jméno)        → STRUKTURA

2  NALEZENÍ PODPISU
   sigs = všichni potomci kořene s lokálním jménem „Signature“ (jakýkoli NS i prefix)
   |sigs| = 0 → CHYBI;  |sigs| > 1 → VICE_PODPISU
   sig ∈ {DS}; rodič sig = {WSSE}Security, jeho rodič = Header; v Header právě 1 Security       → STRUKTURA

3  SIGNEDINFO
   sig: děti v pořadí SignedInfo, SignatureValue, KeyInfo (Object ani nic dalšího)                → STRUKTURA
   SignedInfo: děti přesně CanonicalizationMethod, SignatureMethod, Reference (1×)               → STRUKTURA
   CanonicalizationMethod/@Algorithm == ALG_EXC_C14N (ne #WithComments)                         → ALGORITMUS
   SignatureMethod/@Algorithm == ALG_RSA_SHA256, bez dětí (HMACOutputLength)                    → ALGORITMUS
   pcSI = PrefixList z ≤ 1 {EC}InclusiveNamespaces (tokeny podle XML whitespace, „#default“)     → STRUKTURA

4  REFERENCE
   @URI = „#“ + NCName (ne „“, ne xpointer, ne externí); Type chybí nebo je libovolný (neověřuje se) → REFERENCE
   Transforms: právě 1 Transform, @Algorithm == ALG_EXC_C14N, ≤ 1 InclusiveNamespaces → pcRef    → ALGORITMUS
   DigestMethod/@Algorithm == ALG_SHA256; DigestValue = Base64 (XML whitespace se ignoruje) 32 B  → ALGORITMUS

5  ROZLIŠENÍ ID (obrana XSW)
   ids = v celém dokumentu atributy s lokálním jménem Id, ID nebo id (jakýkoli prefix i bez NS)
   hodnota z URI se v ids vyskytuje právě 1× → prvek E                                           → REFERENCE
   E === body (identita objektu, ne shoda jména)                                                  → REFERENCE

6  DIGEST
   c = ExcC14n.kanonizuj(body, pcRef) ?: → C14N
   SHA-256(c) == DigestValue                                                                      → DIGEST

7  KEYINFO → CERTIFIKÁT
   KeyInfo má právě 1 dítě:
     (a) {WSSE}SecurityTokenReference s právě 1 {WSSE}Reference @URI „#id“ → v ids právě 1 prvek,
         a to {WSSE}BinarySecurityToken, přímé dítě téhož Security,
         @ValueType == VT_X509V3, @EncodingType == ENC_BASE64 (nebo chybí [K0])
     (b) {DS}X509Data s právě 1 {DS}X509Certificate
   jinak → KLIC_INFO;  Base64 → DER, ≤ MAX_DER_CA_B                                              → KLIC_INFO

8  PODPIS SIGNEDINFO
   s = ExcC14n.kanonizuj(SignedInfo, pcSI) ?: → C14N
   OvereniPodpisuRsa.over(leafDer, s, Base64(SignatureValue))                                     → PODPIS

9  CERTIFIKÁT A KOTVA (kap. 6) k času datPrij                → CERTIFIKAT | VYDAVATEL | PLATNOST | SUBJEKT | CN_JINE_PROSTREDI

10 Overen(otiskLeaf, cnZnamy)
```

- Algoritmy se porovnávají **přesně** s konstantami `EetXml` (bez trimování, bez velikosti písmen).
- Base64: jen abeceda RFC 4648 s paddingem, XML whitespace (vč. CR) se před dekódováním odstraní; jiný znak → příslušný důvod.
- Pořadí: levné strukturální kontroly → digest → RSA → kotva. Bezpečnost na pořadí nezávisí (musí projít vše).

### 4.3 Obrana proti XML Signature Wrapping a podobným útokům

| Útok | Obrana | Krok |
|---|---|---|
| podepsané `Body` přesunuto do `Header`/`Object`, podvržené `Body` v obálce | jediné `Body` jako dítě `Envelope`; reference musí trefit **tentýž objekt**; `Object` v `Signature` zakázán | 1, 3, 5 |
| duplicitní `Id` (podvržený prvek se stejným `wsu:Id`) | hodnota z URI právě 1× mezi všemi `Id`/`ID`/`id` | 5 |
| druhá `Signature` (v Body, v Header) | právě jedna v celém dokumentu, na pevné cestě | 2 |
| reference na jiný prvek (Header, Timestamp) | E === `body` | 5 |
| transformace XPath, XSLT, enveloped, `#WithComments` | přesný seznam algoritmů | 3, 4 |
| downgrade (rsa-sha1, sha1, HMAC) | přesná shoda algoritmů | 3, 4 |
| `KeyInfo` na token mimo `Security`, dva tokeny, STR i X509Data | právě jeden tvar, token přímé dítě téhož `Security`, unikátní Id | 7 |
| komentář nebo CDATA rozdělující text (typ SAML) | hodnoty `Prijato` jsou v atributech; text `Varovani` skládá parser i c14n stejně (komentáře vypuštěné, CDATA jako text) | 6 |
| záměna prefixu nebo NS | c14n zahrnuje URI NS; struktura podpisu se kontroluje podle NS | 1–4, 6 |
| DTD, XXE, entitní bomba, velikost | `MiniXml` DTD odmítá, limity prvků, hloubky a atributů, tělo ≤ 64 KiB | 1 |
| odpověď playgroundu v produkci (útočník pošle na PG vlastní zprávu s naším UUID a podepsanou odpověď přepošle) | CN [V2]; `test` a `-ff` jsou podepsané → `core` `TEST_PRIZNAK` | 9, `core` |
| replay starší pravé odpovědi | `uuid_zpravy` je podepsané → `core` `UUID_NESOUHLASI` | `core` |
| hodnoty čtené mimo podepsaný uzel | parser čte jen z `body`, které je podepsané identicky | 5 |

B-4 bod 5 (`19` kap. 4: podpis kryje `uuid_zpravy`, `pok`, `test`, `dat_prij`) je splněn tím, že reference kryje **celé** `Body` a hodnoty se čtou jen z něj.

---

## 5. Kanonizace přijatého XML (exc-c14n)

### 5.1 Varianty [D]

| Var. | Popis | Hodnocení |
|---|---|---|
| **A** | **Obecná exc-c14n (bez komentářů) v `commonMain` nad věrným stromem `MiniXml`**. Odmítne jen to, co strom nereprezentuje (PI v podstromu). | **doporučeno.** ~200 řádků čistého Kotlinu, shoda prokazatelná proti lxml a JDK (kap. 5.4). Odolné vůči formátování FS (whitespace, prefixy, pořadí atributů). |
| B | Šablona z přečtených hodnot (jako u požadavků): sestavit kanonické `Body` z `uuid`, `dat_prij`, `pok`, `test`, varování a porovnat digest | XSW-imunní konstrukcí, ale křehké: jiný prefix, whitespace nebo pořadí prvků u FS = výpadek všech potvrzení. SignedInfo stejně potřebuje obecnou c14n. |
| C | Platformní knihovna | Android JSR-105 nemá, iOS nic, Santuario těžké (`01` kap. 4). Vyloučeno. |

**Omezená varianta stačí ve smyslu:** exc-c14n je úplná pro všechny typy uzlů, které `MiniXml` přijme (prvek, atribut, deklarace NS, text). Jediné, co `MiniXml` přeskočí a c14n by vykreslila, jsou PI → v podstromu se odmítnou (`C14N`). Komentáře c14n bez komentářů vypouští stejně jako `MiniXml`. DTD `MiniXml` odmítá, takže výchozí atributy z DTD nevznikají.

### 5.2 Věrný strom v `MiniXml`

Stávající API (`localName`, `attributes`, `children`, `text`, `deti`, `duplicitniAtributy`) se nemění, parser odpovědi i jeho testy zůstávají. Přibude:

```kotlin
internal class XmlElement(/* stávající */) {
    val qName: String
    val prefix: String?                                  // null = bez prefixu
    val parent: XmlElement?
    val nsDeklarace: List<DeklaraceNs>                   // v pořadí; prefix "" = default, i xmlns=""
    val atributyQ: List<AtributQ>                        // všechny mimo xmlns: QName, prefix, lokální jméno, hodnota
    val uzly: List<Uzel>                                 // děti v pořadí dokumentu: Uzel.Prvek | Uzel.Text
    val obsahujePi: Boolean                              // PI přímo v obsahu prvku
    fun nsUri(prefix: String?): String?                  // rozlišení v rozsahu přes parent; "xml" → XML NS
}
internal class DeklaraceNs(val prefix: String, val uri: String)
internal class AtributQ(val prefix: String?, val lokalni: String, val hodnota: String)
internal sealed interface Uzel { class Prvek(val e: XmlElement) : Uzel; class Text(val t: String) : Uzel }
```

- **Normalizace podle XML 1.0:** konce řádků (§2.11: `\r\n` a samotné `\r` → `\n`) na celém vstupu před parsováním; hodnoty atributů (§3.3.3: doslovné TAB, LF, CR → mezera; znakové odkazy `&#9;` apod. zůstávají). Dopad na stávající parser: hodnoty, které parser trimuje (`trimXmlWs`), vychází stejně; testy parseru musí projít beze změny očekávání.
- **Kontroly NS** (jen pro ověření, parser odpovědi je dál nepotřebuje): nesvázaný prefix prvku nebo atributu, nebo dva atributy se stejným (URI NS, lokální jméno) → strom neplatný pro ověření (`STRUKTURA`).
- Limity beze změny. `MAX_ATRIBUTU = 16` počítá i `xmlns` [K0: kolik NS deklaruje `Envelope` FS].

### 5.3 Pravidla exc-c14n a jejich pokrytí

Podle W3C Exclusive XML Canonicalization 1.0 a Canonical XML 1.0 kap. 2.3, varianta bez komentářů, podmnožina = podstrom s vrcholem `apex`.

| Pravidlo | Implementace |
|---|---|
| výstup UTF-8 | ano |
| prvek: `<qName` + NS + atributy + `>` + obsah + `</qName>`; prázdný prvek jako pár | ano |
| deklarace prefixu `p` se vykreslí, když (a) `p` je **viditelně použit** prvkem (prefix prvku, default u prvku bez prefixu, prefixy atributů), nebo `p` ∈ `PrefixList` a je v rozsahu; a (b) nejbližší vykreslený předek ji nevykreslil se stejnou hodnotou (u `apex` předek není) | ano |
| `xmlns=""`: jen u prvku bez prefixu, je-li default v rozsahu prázdný a nejbližší vykreslený předek vykreslil neprázdný default | ano |
| řazení NS podle prefixu (default první); atributů podle (URI NS, lokální jméno), bez NS první | ano |
| `xml:*` atributy jen vlastní (exc-c14n je nedědí); prefix `xml` se nedeklaruje | ano |
| escapování atributu `&` `<` `"` `#x9` `#xA` `#xD`; textu `&` `<` `>` `#xD` | ano (atributy shodně s `EetXml.escapeAttr`) |
| komentáře vypustit | ano (`MiniXml` je přeskakuje) |
| CDATA jako text; předdefinované entity a znakové odkazy dekódované | ano |
| PI v podstromu vykreslit | **odmítnout** (`null` → `C14N`) |
| relativní URI NS | neřešit [D]: FS nepoužívá, digest by nesouhlasil |

```kotlin
internal object ExcC14n {
    /** Kanonické bajty podstromu; null = mimo podporovaný profil (PI, nesvázaný prefix). Iterativně, bez rekurze. */
    fun kanonizuj(apex: XmlElement, inclusivePrefixy: Set<String>): ByteArray?
}
```

### 5.4 Důkaz shody

1. **Vektory z lxml** (`tools/eet-verify/gen_c14n_vectors.py`, commit výstupu jako Kotlin konstanty): prefixy a jejich přejmenování, default NS, `xmlns=""`, `PrefixList` včetně `#default` a prefixu mimo rozsah, atributy z více NS, `xml:lang`, escapování, CRLF, TAB/LF v atributu, znakové odkazy, CDATA, komentáře, prázdné prvky, ne-ASCII, apex hluboko v dokumentu s předky deklarujícími NS → `ExcC14nTest` (`commonTest`: JVM, iOS simulátor, Android host).
2. **Diferenciálně na JVM** proti JDK `javax.xml.crypto.dsig` (`TransformService` exc-c14n) nad náhodně generovanými dokumenty (`ExcC14nDiferencialniJvmTest`, vzor `DerDiferencialniJvmTest`). JDK API jen v `jvmTest`.
3. **Vzorové požadavky FS** (3× `*.req.xml`) a vlastní obálky z `EetPriprava`: XML část ověření (kroky 1–8 bez kotvy) musí projít a dát stejný výsledek jako `verify_fs_samples.py`. Pozitivní vektory existují ještě před krokem 0.
4. **Skutečné odpovědi PG** (krok 0): Kotlin = `verify_fs_responses.py` = JDK `DOMValidateContext` (secure validation zapnutá, `wsu:Id` registrované).

---

## 6. Certifikát a kotva

### 6.1 Kotva [V1]

| Var. | Popis | Hodnocení |
|---|---|---|
| **A** | **Kotva = přibalená mezilehlá `I.CA Public CA/RSA 06/2022`** (SN 100001063 = `5F5E527`, 20. 6. 2022 – 17. 6. 2032), DER jako konstanta, pin otiskem SHA-256. Leaf musí být podepsaný jejím klíčem. Kořen `I.CA Root CA/RSA 05/2022` (SN 100000002 = `5F5E102`, 3. 5. 2022 – 3. 5. 2047) jen v testech: ověří, že mezilehlá řetězí ke kořeni, který uvádí FS. | **doporučeno.** Cesta délky 1, jedno ověření RSA, žádné pathLen ani KU CA za běhu. Užší důvěra než kořen (kořen I.CA podepisuje i TLS a kvalifikované CA). |
| B | Kotvy = kořeny I.CA (05/2022 a nový v2 10/2026); mezilehlé přibalené i z odpovědi; plné ověření cesty (BC, pathLen, KU `keyCertSign`) | Pomůže jen tehdy, když FS začne posílat mezilehlou v odpovědi ([K0] P5; `BinarySecurityToken` X509v3 nese jeden certifikát). Víc kódu a testů. |
| C | Platformní API (Android `CertPathValidator` s `TrustAnchor`, iOS `SecTrust` s `SecTrustSetAnchorCertificatesOnly`) | Dvě implementace s různým chováním (Android PKIX zapíná revokaci, iOS stahuje AIA a revokaci po síti – nutné vypínat), test iOS jen na zařízení. Pro cestu délky 1 pod pinovanou kotvou zbytečné. |

- **[ODCHYLKA `19` kap. 4 B-4 bod 1, `12` fáze 5]:** kotvou je mezilehlá, ne kořen. Bezpečnostně užší, chování při výměně vydavatele stejné (nutná aktualizace).
- `class KotvyFs internal constructor(...)` s `VYCHOZI` stejným vzorem jako `ZnameCa` (bz d7): produkční kód nevyrobí `Overen` podvrženou sadou kotev.
- **Otisky z DER ověřit dvakrát nezávisle** (`openssl x509 -fingerprint -sha256` a `shasum -a 256` z DER, jako `02` kap. 2.1). Stránka `ica.cz/korenove-certifikaty` uvádí u `Root CA/RSA 05/2022` stejný otisk jako u `Root CA/RSA v2 10/2026`, tedy zjevnou chybu; otisky ze stránky nepřebírat.

### 6.2 Kontroly leaf (`KontrolaCertifikatuFs`)

```
1  DerCteni.certifikat(der, MAX_DER_CA_B) = Ok                                            → CERTIFIKAT
2  kotva k ∈ KotvyFs: leaf.vydavatel.der ≡ k.subjekt.der ∧ (leaf.aki == null ∨ leaf.aki ≡ k.ski)
   leaf.algoritmusPodpisu ∈ {sha256, sha384, sha512}WithRSAEncryption (PSS a jiné ne)
   overRsa(hash, k.spki, k.pkcs1, leaf.tbs, leaf.podpisHodnota)                             → VYDAVATEL
   (víc kotev se stejným subjektem: stačí jedna platná)
3  k.platnyOd ≤ datPrij < k.platnyDo  ∧  leaf.platnyOd ≤ datPrij < leaf.platnyDo          → PLATNOST
4  leaf: jeCa ≠ true; keyUsage == null ∨ (DIGITAL_SIGNATURE ∨ NON_REPUDIATION) ∧ bez KEY_CERT_SIGN, CRL_SIGN;
   RSA 2048–4096 (KontrolaLeaf.MIN/MAX_RSA_BITU); kritickaNeznama prázdné [K0]           → CERTIFIKAT
5  subjekt: O == "Generální finanční ředitelství" ∧ organizationIdentifier == "NTRCZ-72080043"
   (každý právě jednou, přesná shoda dekódovaného řetězce)                                 → SUBJEKT
6  CN podle [V2]                                                                            → CN_JINE_PROSTREDI
7  leaf.otiskSha256 ∉ ZAKAZANE_OTISKY (prázdné; nouzová cesta aktualizací)                → VYDAVATEL
```

**Doplnění parseru DER** (bez změny chování pro stávající volající): `X509Udaje` interně `tbs` (celý TLV `tbsCertificate`), `algoritmusPodpisu` (OID), `podpisHodnota` (obsah BIT STRING bez bajtu nevyužitých bitů, který musí být 0); `JmenoX500.atribut(oid): String?` (null, když chybí nebo je víc než jeden).

### 6.3 Čas platnosti [D]

| Var. | Popis | Hodnocení |
|---|---|---|
| **A** | **k `dat_prij`** z ověřeného `Body`, bez tolerance | **doporučeno.** Čas FS, podepsaný. Ověření nezávisí na hodinách stánku (`29`: mohou být chybné). Rozsah 2020–2099 už hlídá parser. |
| B | k času zařízení s tolerancí | chybné hodiny stánku = nic se nepotvrdí |
| C | obojí | totéž jako B |

Zbytkové riziko A: útočník s klíčem **prošlého** certifikátu GFŘ a MITM nastaví `dat_prij` do jeho platnosti. Klíč by musel uniknout z GFŘ; přijato.

### 6.4 CN a prostředí [V2]

Certifikát PG (`CN=NEOSTRE - playground prostredi EET`) i produkce (`CN=Spolecne technicke zarizeni spravce dane EET`, navíc `SERIALNUMBER=ICA - 1275857`) vydává táž mezilehlá I.CA a oba mají O a organizationIdentifier GFŘ. Prostředí odliší jen CN. FS zaručuje jen O („může se kdykoli změnit při zachování atributů“, `26` D11).

| Var. | Popis | Hodnocení |
|---|---|---|
| **B** | **O + organizationIdentifier povinně; CN jen negativně:** v PRODUKCI odmítnout CN playgroundu, v PG odmítnout CN produkce (přesná shoda); jiné CN přijmout s `cnZnamy = false` (log W, příznak v diagnostice) | **doporučeno.** Zachytí reálnou záměnu prostředí a přežije přejmenování CN u FS bez výpadku. Zbytkové riziko: jiný certifikát I.CA s O a IČ GFŘ (zaměstnanecký) + MITM; přijato (zasvěcený útočník u FS). |
| A | CN přesně podle prostředí (allowlist) | nejpřísnější; přejmenování CN u FS = výpadek potvrzení všech instalací do aktualizace (tržby čekají, evidence u FS proběhla) |
| C | jen O + organizationIdentifier, CN ignorovat | nejodolnější; odpověď podepsaná certifikátem PG projde v produkci podpisem a zastaví ji až `core` (`test`/`-ff` → `TEST_PRIZNAK`) |

`SERIALNUMBER` se nekontroluje (PG ho nemá a FS ho nezaručuje).

### 6.5 Revokace [D]: ve v1 ne

- CRL I.CA je další hostitel a síťová závislost: offline-first stánek by ověření buď blokoval (fail-closed při nedostupném CRL = výpadek potvrzení), nebo by kontrolu tiše přeskočil (bez užitku). OCSP navíc prozrazuje provoz třetí straně.
- Hrozba (kompromitovaný podpisový klíč GFŘ + MITM u stánku) je proti ceně zanedbatelná. FS by certifikát vyměnil; aplikace zablokuje otisk aktualizací (`ZAKAZANE_OTISKY`).
- Vrátit se k tomu při incidentu u I.CA nebo FS.

### 6.6 Aktualizace kotev

- Kotvy jsou konstanty v kódu; změna = vydání aplikace.
- **Riziko 2027:** I.CA vydala 14. 10. 2026 novou hierarchii (`I.CA Root CA/RSA v2 10/2026`). GFŘ může při obnově leaf přejít na novou mezilehlou. Mitigace: sledovat `ica.cz` a `eet.gov.cz` (PG-CZ/PR-CZ 3.3); nové mezilehlé přidat hned po zveřejnění (víc kotev je podporováno).
- Checklist vydání (`21`): kotvy odpovídají PR-CZ/PG-CZ 3.3 a platí ještě ≥ 12 měsíců (`I.CA Public CA/RSA 06/2022` do 17. 6. 2032). Bez časované bomby v unit testech.
- Při `VYDAVATEL` zaloguje `eet` CN vydavatele a AKI leaf (veřejné údaje) pro rychlou diagnózu.

---

## 7. KMP a platformy

- **Vše v `commonMain`, čistý Kotlin:** `MiniXml` (věrný strom), `ExcC14n`, `OvereniOdpovediFs`, `KontrolaCertifikatuFs`, `KotvyFs`, rozšíření DER. Base64 `kotlin.io.encoding`, SHA-256 vlastní `Sha256`. Žádné `java.*`, `javax.*`, BigDecimal (CLAUDE.md).
- **Platforma jen RSA PKCS#1 v1.5**, už existuje: `expect overRsaSha256(...)` se zobecní na `overRsa(hash: HashRsa, spki, pkcs1, data, podpis)`. JVM/Android `SHA{256,384,512}withRSA`, iOS `kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA{256,384,512}`. Žádná nová závislost.
- **Proč ne platformní ověření řetězce:** viz [V1] varianta C. Vlastní kontrola = jedna implementace, stejné chování na JVM, Androidu i iOS, diferenciálně testovatelná na JVM.
- **Android:** `androidDeviceTest` se skutečným vektorem PG (Conscrypt se liší od SunRsaSign).
- **iOS:** `commonTest` na simulátoru lokálně před PR (iOS v CI vypnuté, `14` kap. 5).

---

## 8. API `eet` a napojení `core`

### 8.1 `eet`

```kotlin
// api/EetResult.kt
data class Prijato(
    /* stávající pole beze změny */,
    /** Výsledek ověření podpisu potvrzení. Výchozí = neověřeno (fail-closed). */
    val podpis: PodpisOdpovedi = PodpisOdpovedi.Neoveren(DuvodNeovereni.NEPROVEDENO),
) : EetResult

sealed interface PodpisOdpovedi {
    /** Podpis, kotva i subjekt v pořádku; hodnoty Prijato pochází z podepsaného Body. */
    class Overen internal constructor(val otiskCertifikatu: String, val cnZnamy: Boolean) : PodpisOdpovedi {
        companion object {
            @TestovaciPodpisFs fun testovaci(cnZnamy: Boolean = true): Overen   // jen testy (RequiresOptIn)
        }
    }
    data class Neoveren(val duvod: DuvodNeovereni) : PodpisOdpovedi
}

enum class DuvodNeovereni {
    NEPROVEDENO, CHYBI, VICE_PODPISU, STRUKTURA, ALGORITMUS, REFERENCE, C14N, DIGEST, KLIC_INFO, PODPIS,
    CERTIFIKAT, VYDAVATEL, PLATNOST, SUBJEKT, CN_JINE_PROSTREDI, INTERNI,
}

// xml/EetResponseParser.kt – parametr povinný, bez výchozí hodnoty; null jen testy parseru (→ NEPROVEDENO)
fun parse(status: Int, body: String?, transactionId: String?, prostredi: EetEnvironment?): EetResult

// overeni/ (nový balíček, internal)
internal object OvereniOdpovediFs {
    fun over(koren: XmlElement, body: XmlElement, prostredi: EetEnvironment, datPrij: Long,
             kotvy: KotvyFs = KotvyFs.VYCHOZI): PodpisOdpovedi              // nikdy nehází
}
internal object KontrolaCertifikatuFs {
    fun over(leaf: X509Udaje, kotvy: KotvyFs, datPrij: Long, prostredi: EetEnvironment): DuvodNeovereni?
}
class KotvyFs internal constructor(kotvy: List<X509Udaje>) { companion object { val VYCHOZI: KotvyFs } }  // by lazy
```

- `@TestovaciPodpisFs` (`@RequiresOptIn`) umožní testům `core` vyrobit `Overen`; CI kontrola zakáže opt-in v `*Main` (obdobně jako pravidlo 7 `kontrola-klice.sh`, `31` kap. 8.6).
- `KtorEetOdesilac.mapuj` předá `prostredi`. `OdeslaniVysledek`, `EetOdesilac` a brána B-2 se nemění.
- Log (`eet`): jen `DuvodNeovereni`, prvních 16 znaků otisku leaf, u `VYDAVATEL` CN vydavatele a AKI. Nikdy tělo odpovědi.

### 8.2 `core`

```kotlin
// fronta/ZdrojOvereniPodpisu.kt
internal fun zdrojOvereniPro(prostredi: EetEnvironment): ZdrojOvereniPodpisu = Z_EET   // stabilní instance, ≠ VYCHOZI
private val Z_EET = ZdrojOvereniPodpisu { o ->
    (o.result as? EetResult.Prijato)?.let { it.podpis is PodpisOdpovedi.Overen }        // jiné výsledky → null
}
```

- **Klasifikace:** `PODPIS_NEOVEREN` dostane `text = "podpis: <DuvodNeovereni>"` (≤ 300 znaků; text čte z `o.result`, rozhoduje dál jen `podpisOveren` ze zdroje – Z18 beze změny). Pořadí podle [V4].
- **`podpis_overen`** v pokusu: `1`/`0` u `Prijato` (obě prostředí), `NULL` u ostatních.
- **`StavFronty.podpisFsNeoveren: Boolean`** [D]: poslední ukončený pokus s `podpis_overen IS NOT NULL` má hodnotu `0`. Bez DDL (dotaz `ORDER BY id DESC LIMIT 1`). Pro UI fáze 4 („Potvrzení FS nelze ověřit – aktualizujte aplikaci; tržby se posílají dál“) a diagnostiku. Log W `Tagy.FRONTA` jen při změně hodnoty.
- **Beze změny:** `PolitikaProstredi`, obě konstanty, trigger `trzba_potvrzeni_podpis`, `datPrijOvereny`, `casFs`, `HlidaniCasu`, `StavRadyTrezor`, schéma.
- **Tripwire `BranaB2VazbaTest` (b)** přestane být podmíněný `OSTRY_PROVOZ_CORE`: `zdrojOvereniPro(PRODUKCE) !== VYCHOZI` a pro `Prijato` s výchozím (neověřeným) podpisem vrací `false` – už teď. Tripwire (a) (`VYCHOZI` ≠ `true`) zůstává.

### 8.3 Chování PG × PRODUKCE

| Situace | PLAYGROUND [V3 A] | PRODUKCE (po přepnutí B-2) |
|---|---|---|
| `Prijato`, podpis `Overen` | `POTVRZENA`, `podpis_overen = 1` | `POTVRZENA`, `podpis_overen = 1`; `casFs`, `datPrijOvereny` |
| `Prijato`, `Neoveren(*)` | `POTVRZENA`, `podpis_overen = 0`, log W, `podpisFsNeoveren` | `NEPLATNA_ODPOVED`/`PODPIS_NEOVEREN`, `text` = důvod, tržba `CEKA`, backoff tržby, **bez blokace**, `podpisFsNeoveren` |
| `Overen` s `cnZnamy = false` | jako `Overen`, log W | jako `Overen`, log W |
| `Chyba`, `Fault`, `OverenoOk` | beze změny (`podpis_overen` NULL) | beze změny; B-3 trvá |
| do přepnutí B-2 | – | nic se neodesílá (3 vrstvy + trigger) |

### 8.4 Stavy tržby

Automat (`16` kap. 5, `01` kap. 6) se nemění. Mění se jen vstup kroku `Prijato` v PRODUKCI: `podpisOveren` = skutečný výsledek. Při [V4 A] navíc: neověřený `Prijato` v PRODUKCI nikdy nevede na blokaci `ODPOVED_PROSTREDI`.

---

## 9. Chybové stavy

| `DuvodNeovereni` | Kdy | Reakce |
|---|---|---|
| `NEPROVEDENO` | parser bez prostředí (testy), výchozí hodnota | PRODUKCE `PODPIS_NEOVEREN` |
| `CHYBI`, `VICE_PODPISU`, `STRUKTURA` | podpis chybí, je jich víc, špatné umístění nebo tvar, nesvázaný prefix | dtto |
| `ALGORITMUS`, `REFERENCE`, `KLIC_INFO` | jiný algoritmus nebo transformace, URI/Id/identita Body, tvar KeyInfo | dtto |
| `C14N` | PI v podepsaném podstromu | dtto |
| `DIGEST`, `PODPIS` | změněné Body nebo SignedInfo, jiný klíč | dtto |
| `CERTIFIKAT`, `VYDAVATEL`, `PLATNOST` | vadný DER, cizí vydavatel nebo zakázaný otisk, mimo platnost k `dat_prij` | dtto; u `VYDAVATEL` log vydavatele |
| `SUBJEKT`, `CN_JINE_PROSTREDI` | O nebo IČ ≠ GFŘ, certifikát druhého prostředí | dtto |
| `INTERNI` | výjimka ve vlastním kódu (pojistka) | dtto; testy ji zakazují |

V PG vždy `POTVRZENA` s `podpis_overen = 0` [V3 A]. Žádný důvod nevede na `ODMITNUTA` ani na blokaci.

---

## 10. Testy

**Kritické → `tester` opus** (`15`: modul `eet`, fronta a oddělení prostředí v `core`).

### 10.1 `eet` `commonTest` (JVM, iOS simulátor, Android host)

- `ExcC14nTest`: vektory z lxml (kap. 5.4 bod 1); PI v podstromu → `null`.
- `MiniXmlVernyTest`: NS v rozsahu, nesvázaný prefix, duplicitní (URI, lokální jméno), normalizace CRLF a hodnot atributů, pořadí uzlů; stávající `MiniXmlTest`, `MiniXmlOkrajeTest`, `ResponseParser*Test` beze změny očekávání.
- `OvereniXmlPozadavkuTest`: 3 vzorové požadavky FS a vlastní obálky z `EetPriprava` (náhodná Data) – kroky 1–8 projdou.
- `OvereniOdpovediFsTest`:
  - **pozitivní:** skutečné odpovědi PG [V5] s `KotvyFs.VYCHOZI` (`Overen`, CN PG); syntetická „produkční“ odpověď s testovací sadou kotev (`gen_test_certs.py` vyrobí CA a leaf s O, IČ a CN produkce) → `Overen`;
  - **negativní, každý s očekávaným důvodem:** změna atributu, textu `Varovani` i whitespace v Body; změna SignedInfo; chybějící Signature; dvě Signature (v Header, v Body); Signature mimo `Security`; `Object` v Signature; reference na Header, `URI=""`, `xpointer(...)`, na neexistující Id; duplicitní `wsu:Id`; podepsané Body přesunuté do Header + podvržené Body; druhé Body; Transform XPath/enveloped/`#WithComments`; dvě Reference; rsa-sha1, sha1 digest, HMAC; STR na token mimo `Security`, dva tokeny, STR + X509Data, `ValueType` jiný; nevalidní Base64; DER nad limit; self-signed leaf s atributy GFŘ; leaf od jiné CA I.CA (např. TLS); prošlý leaf a leaf s `notBefore` po `dat_prij` (vůči `dat_prij`, ne hodinám); prošlá kotva; jiné O; jiné organizationIdentifier; dvojí O; CN playgroundu v PRODUKCI a CN produkce v PG; neznámé CN → `Overen(cnZnamy=false)`; KU bez `digitalSignature`/`nonRepudiation`; `cA=true`; neznámé kritické rozšíření; RSA 1024; PSS; zakázaný otisk; PI v Body; komentář a CDATA uvnitř `Varovani` (projde, hodnoty shodné); nesvázaný prefix;
  - **identita:** hodnoty `Prijato` (`pok`, `uuid`, `dat_prij`, `test`, varování) při `Overen` vždy z podepsaného Body (útok s podvrženým Body v Header).
- `KotvyFsTest`: otisk, SKI, subjekt a platnost přepočítané vlastním parserem a `Sha256` z DER (vzor `ZnameCaTest`).
- `ParserPodpisTest`: `Chyba`/`Fault`/`OverenoOk` nikdy neověřuje; `parse(..., null)` → `NEPROVEDENO`; parse nikdy nehází (fuzz vzor `DerFuzzTest`).
- `OdesilacOdpovedTest`: `mapuj` předá prostředí, ověření mimo mezní dobu.

### 10.2 `jvmTest`

- `ExcC14nDiferencialniJvmTest` a `OvereniDiferencialniJvmTest`: náhodné dokumenty a skutečné odpovědi proti JDK `javax.xml.crypto.dsig` (secure validation).
- `PlaygroundIT` (lokálně z ČR, `EET_PLAYGROUND=1`): **`podpis is Overen`** u každého `Prijato`; `EET_ZACHYTIT=1` uloží těla (krok 0).

### 10.3 Platformy

- iOS simulátor: celý `commonTest` (RSA přes Security.framework, SHA-256/384/512).
- Android: `androidDeviceTest` se skutečným vektorem PG (emulátor API 31 a Motorola).

### 10.4 `core` (PR 2)

- `ZdrojOvereniTest`: `Z_EET` → `true` jen pro `Prijato(Overen)`, `false` pro `Prijato(Neoveren)`, `null` jinak; stabilní identita.
- `BranaB2VazbaTest`: tripwire (b) nepodmíněně; tripwire (a) beze změny; `assertFalse` obou konstant.
- `KlasifikaceTest`: `text` u `PODPIS_NEOVEREN`; pořadí podle [V4] (neověřený `Prijato` s `test=true` v PRODUKCI → `PODPIS_NEOVEREN`, ne blokace).
- Fronta s fake odesílačem: PG `Neoveren` → `POTVRZENA` + `podpis_overen = 0`; PRODUKCE přes `vyhodnotPro` (otevřená brána jen v testu) → `CEKA` + `PODPIS_NEOVEREN`, s `Overen` → `POTVRZENA` (projde trigger `trzba_potvrzeni_podpis`); `StavFronty.podpisFsNeoveren`.

### 10.5 Skripty

- `verify_fs_responses.py` (nový) – Kotlin musí dát na všech vektorech (pozitivních i negativních) stejný výsledek.
- `gen_c14n_vectors.py` (nový), `gen_test_certs.py` (rozšířit o syntetickou „I.CA“ a leaf GFŘ).

### 10.6 Beze změny, musí projít

`GoldenTest`, `SignatureJvmTest`, `verify_template.py`, `verify_fs_samples.py`, `ZnameCaTest`, testy DER parseru.

---

## 11. Model hrozeb (STRIDE)

| | Hrozba | Opatření | Zbytkové riziko |
|---|---|---|---|
| S | MITM s důvěryhodnou CA podvrhne `Prijato` | podpis + kotva + O/IČ | – |
| S | odpověď PG přeposlaná do produkce | CN [V2 B]; `test`/`-ff` podepsané → `TEST_PRIZNAK` | – |
| S | certifikát I.CA s O a IČ GFŘ (zaměstnanec) + MITM | O, IČ, CN negativně | přijato [V2] |
| S | klíč prošlého certifikátu GFŘ | platnost k `dat_prij` | přijato (6.3) |
| S | kompromitace klíče GFŘ nebo mezilehlé I.CA | `ZAKAZANE_OTISKY` aktualizací | bez revokace (6.5) |
| T | změna Body, SignedInfo; XSW | kap. 4.3 | – |
| R | – | `podpis_overen` a důvod v pokusu, audit beze změny | – |
| I | log odpovědi | jen důvod, otisk, vydavatel; tělo nikdy | – |
| D | složité XML, velké RSA | limity `MiniXml`, 64 KiB, RSA ≤ 4096, cesta délky 1 | – |
| D | MITM vyvolá blokaci neověřeným `Prijato` (`test=true`) | [V4 A] | `Chyba`/`Fault` dál podvrhnutelné (B-3) |
| D | FS vymění vydavatele nebo CN | fail-closed `PODPIS_NEOVEREN`, tržby čekají a opakují se, `podpisFsNeoveren` → aktualizace | evidence u FS proběhla; upozornění 24/48 h do aktualizace |

---

## 12. Rozdělení do PR a agenti

| PR | Větev | Obsah | Agenti (model) |
|---|---|---|---|
| **1** | `feat/eet-overeni-podpisu` | **commit 1 = krok 0** (zachycení v `PlaygroundIT`, `verify_fs_responses.py`) → **kontrolní bod:** výsledek P1–P8 řídicí session předá architektovi; při odchylce „stop“ nová verze návrhu. Pak věrný strom `MiniXml`, `ExcC14n`, rozšíření DER, `overRsa`, `KotvyFs`, `KontrolaCertifikatuFs`, `OvereniOdpovediFs`, `PodpisOdpovedi`, parser a `mapuj`, testy kap. 10.1–10.3, 10.5. Konstanty B-2 `false`. | `koder` **opus**, `tester` **opus**; review diffu `kontrolor-eet`, `bezpecak`, `oponent` (opus) |
| **2** | `feat/core-overeni-podpisu` | `Z_EET`, `Klasifikace` (text, [V4]), `podpis_overen` v PG, `StavFronty.podpisFsNeoveren`, testy kap. 10.4, CI pravidlo opt-in. Konstanty B-2 `false`. Po merge PR 1. | `koder` sonnet (`core` bez schématu), `tester` **opus** (fronta, B-2); review `oponent`, `bezpecak`, `kontrolor-eet` (opus) |
| po PR 2 | `docs/…` | dopady kap. 16 | `dokumentarista` sonnet |

- Před implementací: review tohoto návrhu `oponent` + `bezpecak` (+ `kontrolor-eet`), nejvýš 2 kola, pak schválení autorem.
- **[MERGE] PR 1:** `PlaygroundIT` s `Overen` lokálně (Mac, z ČR) a výsledek v popisu PR; iOS simulátor lokálně; `verify_fs_responses.py` = Kotlin na všech vektorech.
- Nový `.venv` balíček není potřeba (lxml a cryptography už jsou v `requirements.txt`); `bezpecak` nová závislost nehrozí.

---

## 13. Přepnutí brány B-2 (mimo rozsah, podmínky pro samostatné rozhodnutí autora)

1. PR 1 a PR 2 v `main`; `PlaygroundIT` s `Overen` na Macu, Android test na Motorole, iOS simulátor.
2. B-4 body 1–5 (`19` kap. 4) splněné, bod 1 s [ODCHYLKA] kap. 6.1.
3. Ostatní brány ostrého provozu podle `12` fáze 4–6 (R-8, release checklist, iPhone).
4. **První produkční podepsaná odpověď je zároveň první test produkčního certifikátu** (ověřovací mód vrací nepodepsanou chybu 0). Pilot (`12` fáze 6): jedna skutečná tržba; při `PODPIS_NEOVEREN` je důvod v `pokus.text` a tržba čeká (FS ji má). Oprava aktualizací.
5. Přepnout obě konstanty jedním PR; tripwire `BranaB2VazbaTest` hlídá vazbu na skutečný zdroj.

---

## 14. Rozhodnutí (souhrn)

| # | Téma | Doporučeno | Kdo |
|---|---|---|---|
| V1 | kotva | A: přibalená mezilehlá I.CA, pin otiskem | autor (Q1) |
| V2 | CN | B: O + IČ povinně, CN jen negativně | autor (Q2) |
| V3 | PG při neověřeném podpisu | A: zapsat a varovat, tržba potvrzena | autor (Q3) |
| V4 | pořadí v `Klasifikace` | A: neověřený `Prijato` v PRODUKCI → `PODPIS_NEOVEREN` před kontrolou prostředí | autor (Q4) |
| V5 | skutečné odpovědi PG v gitu | A: commitnout jako vektory | autor (Q5) |
| V6 | kanonizace | A: vlastní obecná exc-c14n nad věrným `MiniXml` | [D] |
| V7 | revokace | žádná ve v1, blocklist otisků | [D] |
| V8 | čas platnosti | `dat_prij`, bez tolerance | [D] |

---

## 15. Otázky pro autora

**Q1 [V1] – Proti čemu má aplikace ověřovat certifikát, kterým FS podepisuje potvrzení (POK)?** FS podepisuje certifikátem GFŘ od I.CA; certifikát GFŘ se může kdykoli vyměnit, vydávající CA I.CA platí do 2032.
- **A (doporučeno):** kotva = přibalená mezilehlá CA `I.CA Public CA/RSA 06/2022`, pinovaná otiskem; certifikát GFŘ musí být podepsaný jí. Nejjednodušší a nejužší důvěra; při přechodu GFŘ na jinou CA I.CA je nutná aktualizace aplikace.
- B: kotvy = kořeny I.CA, mezilehlé z aplikace i z odpovědi, plné ověření cesty. Víc kódu; pomůže jen, když FS začne mezilehlou posílat v odpovědi.
- C: systémové API Androidu a iOS s vlastní kotvou. Dvě různé implementace, nutné vypínat revokaci a síťové stahování.

**Q2 [V2] – Má aplikace kontrolovat i CN (jméno) podpisového certifikátu FS, když FS zaručuje jen O = Generální finanční ředitelství?** CN je jediné, co odliší certifikát playgroundu od produkčního.
- **B (doporučeno):** O a IČ GFŘ povinně; CN jen odmítnout, když patří druhému prostředí (playground v produkci a naopak); neznámé CN přijmout s varováním v logu. Přežije přejmenování u FS.
- A: CN přesně podle prostředí. Nejpřísnější; přejmenování u FS zastaví potvrzování všech instalací do aktualizace (tržby čekají, FS je má).
- C: CN vůbec nekontrolovat. Odpověď z playgroundu v produkci zastaví až kontrola příznaku `test`.

**Q3 [V3] – Co dělat na playgroundu, když podpis odpovědi FS nejde ověřit?** Na playgroundu POK neplatí, jde jen o vývoj a testy; v produkci tržba vždy čeká a opakuje se.
- **A (doporučeno):** výsledek zapsat (`podpis_overen = 0`), zalogovat a ukázat v diagnostice, tržbu potvrdit; `PlaygroundIT` ověření vyžaduje. Vývoj neuvízne, když playground FS změní certifikát.
- B: jako v produkci – tržba čeká a opakuje se. Věrnější test, ale vývoj a onboarding mohou uvíznout na chybě playgroundu.

**Q4 [V4] – Má v produkci neověřené potvrzení s příznakem `test=true` založit blokaci fronty (`ODPOVED_PROSTREDI`), jako dnes?** Dnes se prostředí kontroluje před podpisem (pořadí F11), takže podvržené nepodepsané potvrzení může frontu zablokovat až do zásahu.
- **A (doporučeno):** ne – neověřený `Prijato` v produkci je vždy jen `PODPIS_NEOVEREN` (tržba čeká, bez blokace); blokaci smí založit jen ověřená odpověď. Malá změna pořadí F11 jen pro `Prijato`.
- B: ponechat pořadí F11. Podvržená odpověď může frontu zablokovat (útočník v síti ji ale může zdržet i jinak).

**Q5 [V5] – Smí jít skutečné odpovědi z playgroundu FS do veřejného repozitáře jako testovací vektory?** Obsahují POK `-ff`, UUID testovací zprávy, čas a veřejný certifikát GFŘ pro playground; žádná osobní data ani EIČ.
- **A (doporučeno):** ano, vybrané odpovědi jako konstanty v `commonTest`; CI ověří skutečný formát FS na všech platformách.
- B: ne, jen lokálně (testy s nimi běží jen s `EET_PLAYGROUND`); CI má jen syntetické vektory, skutečný formát se ověří až ručně.

---

## 16. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Dokument | Změna |
|---|---|
| `00` | řádek `37` v obsahu; klíčové zjištění 9 (ověření podpisu navrženo) |
| `01` kap. 5.2, 6 | odkaz na `37`; neověřený podpis = `PODPIS_NEOVEREN` s důvodem |
| `02` kap. 1.1, 4.2 | tabulka I.CA (mezilehlá a kořen: SN, platnost, otisky ověřené dvakrát z DER), kotva = mezilehlá, nová hierarchie I.CA v2 10/2026 jako riziko |
| `09` | nový bod S: zachycení a ověření odpovědí PG (krok 0) |
| `11` | příkazy `verify_fs_responses.py`, `gen_c14n_vectors.py`, `EET_ZACHYTIT=1` |
| `12` fáze 5 | odkaz na `37`, B-4 bod 1 [ODCHYLKA], rozhodnutí CN odškrtnout; fáze 6 bod pilotní tržby (kap. 13 bod 4) |
| `16` O7 | odkaz na `37` |
| `17` kap. 2, 3, 5 | pravidla ověření (jeden podpis, reference = Body, kotva, O/IČ, CN podle V2, čas `dat_prij`, bez revokace); `PODPIS_NEOVEREN` s textem, pořadí podle V4 |
| `18` kap. 3.8, 4 | ověření už není mimo rozsah; `parse` s prostředím; pořadí podle V4 |
| `19` kap. 3.7, 4 | B-4 bod 1 [ODCHYLKA], bod 2 podle V2 |
| `21` | checklist vydání: kontrola kotev I.CA (≥ 12 měsíců, shoda s PR-CZ/PG-CZ 3.3) |
| `26` D11 | CN rozhodnuto (V2) |
| `28` kap. 4.2, 10.3 | skutečný zdroj `Z_EET`, tripwire (b) nepodmíněně, pořadí V4, `podpisFsNeoveren` |
| `29` | `podpisOveren` v PG nově 0/1 (pravidla PG beze změny) |
| `30` | nové sady testů a skripty |

## Odkazy

- W3C: Exclusive XML Canonicalization 1.0 (https://www.w3.org/TR/xml-exc-c14n/), Canonical XML 1.0 kap. 2.3, XML Signature Syntax and Processing 2nd ed. (ROZH 5.2), XML 1.0 §2.11, §3.3.3.
- I.CA kořenové a mezilehlé certifikáty: https://www.ica.cz/korenove-certifikaty (stav 16. 12. 2026; otisky ověřit z DER, kap. 6.1).
