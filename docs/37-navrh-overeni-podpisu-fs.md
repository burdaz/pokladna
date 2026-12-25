# 37 – Návrh: ověření podpisu odpovědi FS (fáze 5, brána B-2)

**Stav: v2 – 16. 12. 2026. Zapracované výsledky kroku 0 (skutečné odpovědi PG), review v1 (`oponent`, `kontrolor-eet`, `bezpecak`) a pokyny k rozsahu (řídicí session za autora). Schváleno autorem 16. 12. 2026: Q1 A, Q2 A, Q3 A (kap. 15). Implementace: PR 1a → 1b → 2 (kap. 12).** Jen návrh: signatury, pseudokód, tabulky a testy, žádný produkční kód. Ostatní dokumenty se nemění, dopady jsou v kap. 16.

**Zadání (autor 16. 12. 2026):** `eet` ověří XML podpis potvrzení FS a certifikát proti řetězci I.CA přibalenému v aplikaci; `core` vezme výsledek jako zdroj `podpisOveren`. **Konstanty B-2 `OVERENI_PODPISU_ODPOVEDI` (`eet`) a `OSTRY_PROVOZ_CORE` (`core`) zůstávají `false`**, přepnutí je samostatné rozhodnutí autora (kap. 13).

**Rozsah (pokyn 16. 12. 2026):** B-2 úměrně, bez teoretických vrstev. Ověřit čtyři věci: (1) podpis odpovědi (Body, exc-c14n, RSA), (2) řetězec I.CA, (3) atributy certifikátu FS (O = GFŘ, IČ, OID politiky), (4) shodu prostředí. Zbytková rizika protokolu se jen zapíší jako přijatá vlastnost (kap. 11).

**Vazby:** `01` kap. 4–6 · `02` kap. 1.1, 4.2 · `16` O4 B · `17` kap. 2, 3, 5 · `18` kap. 3.8, 4 · `19` kap. 3.7, 4 (B-4), 6 · `20` O-3, O14 · `21` · `26` D11 · `28` kap. 4.2 (F11), 10.3, 14.3 (Z18) · `29` kap. 1.5 · `31` kap. 2, 3.1 · `12` fáze 5, 6.

**Zdroje FS:** ROZH 5.3; PG-CZ a PR-CZ kap. 3.3 (vydavatel `I.CA Public CA/RSA 06/2022`, SN 100000002 a 100001063, subjekt, OID 1.3.6.1.4.1.23624.10.1.71.1.1); SEM s. 44, 53 („Klient ověřuje podpis odpovědi“, „O = Generální finanční ředitelství“, „Může se kdykoli změnit při zachování atributů“, „Ověřujte O … a platnost podpisového certifikátu při zpracování odpovědi“).

**Značení:** **[Q n]** rozhodne autor (kap. 15) · **[R n]** rozhodnuto v návrhu (kap. 14) · **[ODCHYLKA]** odchylka od schváleného dokumentu (souhrn kap. 16) · **[MERGE]** podmínka merge · review: `op` oponent, `ke` kontrolor-eet, `bz` bezpecak.

---

## 0. Změny v2

| Nález / vstup | Řešení | Kap. |
|---|---|---|
| **Krok 0** (9 požadavků na PG, 16. 12. 2026): `Prijato` podepsané; digest, RSA i řetězec leaf → `I.CA Public CA/RSA 06/2022` → `I.CA Root CA/RSA 05/2022` OK (`verify_fs_responses.py`) | profil P1–P14 zapsán jako skutečnost, ne předpoklad; ověření je **úzké na tento profil** | 3 |
| krok 0: Signature ve výchozím NS bez prefixu, nepoužité `xmlns:ds`, dva prefixy na stejném URI, `xmlns=""` na STR | věrný strom umí default NS, `xmlns=""`, nepoužité deklarace a aliasy URI | 5.2 |
| krok 0: SignedInfo odsazené, bílé uzly podepsané | c14n zachovává bílé textové uzly | 5.3 |
| krok 0: KU leaf `digitalSignature, nonRepudiation, keyEncipherment` | KU vyžaduje jen `digitalSignature`, jiné bity nevadí | 6.2 |
| krok 0: podpis leaf sha512WithRSA, RSA 4096 | `overRsa` s SHA-512 na všech platformách | 6.2, 7 |
| krok 0: leaf vyprší 8. 6. 2027 | pin leaf vyloučen, kotva = mezilehlá | 6.1 |
| krok 0: otisky kotev ze dvou kanálů (AIA http, `ica.cz` https) bajtově shodné | otisky do kódu a `02`; chyba stránky I.CA vysvětlena | 6.1 |
| **ke Z1** – pravá odpověď PG v PRODUKCI nesmí skončit tichým `PODPIS_NEOVEREN` | nový výsledek `JineProstredi` (podpis platný, certifikát druhého prostředí) → `TEST_PRIZNAK`, blokace `ODPOVED_PROSTREDI` | 6.4, 8 |
| **op 2** – Q4 (pořadí F11) | rozhodnuto **B: F11 beze změny** (A proti DoS nic nepřináší) | 8.2, 14 |
| **op 4, bz D3** – OID politiky | OID 1.3.6.1.4.1.23624.10.1.71.1.1 povinné (PG i PRODUKCE); Q2 rozhodnuto: O + IČ + OID povinné, CN odmítnout jen u druhého prostředí | 6.2, 6.4 |
| **op 6, bz D4** – opt-in API a nové CI pravidlo | vypuštěno. `Overen` nese ověřené `pok`, `uuid`, `datPrij`, `test`; `core` je porovná s `Prijato`. Testy `core` vyrobí `Overen` parserem nad vektorem PG, frontu testují fake zdrojem (`NastaveniFronty.zdrojOvereni`) | 8 |
| **bz D1** – „see what is signed“ | hodnoty pro `Overen` se čtou z **kanonických bajtů** ověřeného Body (nový parse `c`) | 4.2 krok 7 |
| **op 5** – XSW vektory | kryptograficky platné (z pravé odpovědi PG), aby test prokázal naši obranu, ne vadný podpis | 10 |
| **op drobné** – c14n | odmítat vše mimo profil kroku 0 místo zobecňování; orákulum = vektory z lxml; JDK jen přes `DOMValidateContext` | 5 |
| **op drobné** – dopad normalizace `MiniXml` na `EetPriprava.kontrolaDat` | věrný režim je **zvláštní režim** `MiniXml` jen pro odpověď; výchozí režim beze změny | 5.2 |
| **ke D6, bz N4** – čas | platnost k `dat_prij`, `notAfter` včetně (≤); označeno jako náš výklad SEM s. 53 | 6.3 |
| **ke Z2** – vydavatel certifikátu FS se už měnil (PG-CZ/PR-CZ v1.1) | kap. 6.6; checklist `21`: kotvy + verze PG-CZ/PR-CZ | 6.6, 16 |
| **ke D10, op** – `PODPIS_NEOVEREN` a O4 B | počítá se do O4 B (2× po sobě → konec dávky, globální backoff) | 8.2 |
| **ke D11** – surové tělo neověřených potvrzení v pilotu | uložení těla není pár řádků (eet → core → soubor) → **bod checklistu fáze 5/6**; v kódu jen `detail` (vydavatel, otisk) v `pokus.text` | 8.1, 13 |
| **bz N7** – CN vydavatele v logu | očistit `Ocisteni.text` před logem i `pokus.text` | 8.1 |
| **ke D7, op** – odchylky od `19` B-4 bod 1, 2 a `26` D11 | označeny [ODCHYLKA], v dopadech | 6.1, 6.4, 16 |
| **op** – rozdělení PR | PR 1a (věrný strom + c14n + vektory, bez změny chování), PR 1b (ověření, kotvy, API), PR 2 (`core`) | 12 |
| pokyn – zbytková rizika protokolu | jen zapsána jako přijatá vlastnost | 11 |
| pokyn – otázky jen tři | Q1 reakce na neověřený podpis, Q2 O14, Q3 vektory v repu; ostatní rozhodnuto [R] | 14, 15 |
| bz N1–N11 (nízké) | zapracovány jen N4 a N7 (zadarmo); ostatní přijaty bez změny návrhu, seznam v reportu `bezpecak` | – |

**Vypuštěno z v1:** opt-in `@TestovaciPodpisFs` a CI pravidlo, obecná exc-c14n s `InclusiveNamespaces` a CDATA, `X509Data` jako alternativa `KeyInfo`, `StavFronty.podpisFsNeoveren` jako samostatný dotaz (zůstává jen jako příznak odvozený z posledního pokusu, kap. 8.2), varianta Q4 A.

---

## 0a. Implementace PR 1a, 1b, 2 – odchylky a rozhodnutí (16.–17. 12. 2026)

Rozhodnuto doporučenou variantou (nemění chování vůči EET), k potvrzení autorem:

- **PR 1a:** věrný režim `MiniXml` odmítá relativní URI NS (v `ExcC14n` → `null`) a `]]>` v textu; API `XmlElement.atribut(namespaceUri, localName)`, `nsVRozsahu(prefix)`; kontroly podpisu jen přes ně.
- **PR 1b:**
  - `Overen`/`JineProstredi`: `uuidZpravy: String` (povinné; chybí-li v podepsaném Body → `Neoveren(STRUKTURA)`), rovnost podle hodnot, `internal constructor`, bez `copy`.
  - Nepodepsané potvrzení bez `Header` → `STRUKTURA` (ne `CHYBI`); token, který není X.509 DER → `CERTIFIKAT`.
  - Profil přísnější v atributech než kap. 4.2 (Envelope, Header, Signature, … bez atributů; jiné `Id` než `wsu:Id` → `STRUKTURA`).
  - Podpis certifikátu vydavatelem SHA-256/384/512 PKCS#1 (parametry NULL nebo chybí), PSS ne; O i v BMPString.
  - Výběr kotvy: všechny kotvy se shodným subjektem a AKI = SKI, první s úspěšným podpisem a platností k `dat_prij`.
  - `KotvyFs.VYCHOZI`: nenačtená vestavěná kotva = chyba programu → `Neoveren(INTERNI)`; `ZAKAZANE_OTISKY` se normalizují, jiný formát = výjimka.
  - Subjekt s `givenName`/`surname`/`pseudonym` → `SUBJEKT` (osobní certifikáty).
  - `eet` nemá logger – diagnostika v `Neoveren.detail` (očištěno, ≤ 120 znaků); log je v `core` (PR 2).
  - DER kotev mimo git (`.gitignore *.der`); mezilehlá v `KotvyFs.kt` (Base64), kořen jen v testech; vektory `gen_xsw_vectors.py` (efemérní klíče – regenerace = nové review, `--kontrola`).
- **PR 2:**
  - `Z_EET` přesně podle kap. 8.2 + `r.uuidZpravy != null`; **bez kontroly času `dat_prij`** (navržená dolní mez `dat_trzby − 24 h` byla odstraněna – rozpor s EET: FS přijímá budoucí `dat_trzby` s varováním 4 a kontrola by vypnula hlídání hodin napřed; `ke` Z1, `op` 1).
  - `podpis_overen` jen u pokusu `PRIJATO` (t5), u ostatních včetně `PODPIS_NEOVEREN` a replaye NULL (`op` 6).
  - Texty pokusu: `podpis: <DuvodNeovereni>[ <detail>]`, `podpis: NESOUHLAS` (Overen s jinými hodnotami), `podpis: JINE_PROSTREDI …`; log W (důvod, detail, 16 znaků otisku; nikdy POK, UUID, EIČ, Data).
  - Test-only `NastaveniFronty.branaB2OtevrenaTest` → `PolitikaProstredi.vyhodnot(…, otevrenaTest)`; produkce vždy bez parametru (Z18 hlídá `NastaveniFronty(` s argumenty; vlastní pravidlo pro třetí parametr není – CI se nezpřísňuje).

**Zbytkové riziko doplněné k kap. 11:** zpětné datování `dat_prij` klíčem **prošlého** certifikátu GFŘ (platnost se měří k podepsanému `dat_prij`) – **přijato, schváleno autorem 17. 12. 2026 (Q-B2-1 A)**; nouzová cesta `ZAKAZANE_OTISKY` (aktualizace aplikace). Zamítnutá alternativa B: dolní mez z `min(dat_trzby, čas odeslání) − 24 h` s vlastním textem `podpis: DAT_PRIJ` (`op`).

**Pro dokumentaristu (kap. 16):** kap. 8.1 (`uuidZpravy: String`, log v `core`), 8.2 (`r.uuidZpravy != null`, `podpis_overen` jen `PRIJATO`, texty, `branaB2OtevrenaTest`), 8.3 (PRODUKCE `Neoveren` → `podpis_overen` NULL); `17` kap. 1, 2, 5; `19` B-4 bod 1 (Public CA/RSA 06/2022 je mezilehlá); `18` kap. 3.8 a `01` ř. 141 (SEM s. 44 „Klient ověřuje podpis odpovědi“); `01` kap. 5.3 (potvrzení PG je podepsané); `28` kap. 10.3; šablona PR a `11` (`gen_c14n_vectors.py --kontrola`, `gen_xsw_vectors.py --kontrola`).

## 1. Kontext a rozsah

### 1.1 Proč

- Bez ověření podpisu podvrhne útočník s důvěryhodnou TLS CA (na iOS stačí uživatelský profil, `19` kap. 4) `Prijato`: tržba je `POTVRZENA` bez evidence u FS a už se nepošle. Proto B-2 (`19` kap. 3.7, `28` F6).
- Když ověření selže u **pravé** odpovědi (FS vymění certifikát), FS tržbu přijal a eviduje. Selže jen naše potvrzení: tržba zůstane `CEKA`, opakuje se (FS deduplikuje podle šestice, `01` kap. 3) a od 24 h upozorňuje. Fail-closed tedy evidenční povinnost neohrožuje.

### 1.2 Rozsah

- **`eet`:** věrný režim `MiniXml`, exc-c14n v profilu kroku 0, ověření `Signature` nad `soapenv:Body`, kotva I.CA, atributy certifikátu, shoda prostředí, výsledek v `EetResult.Prijato.podpis`.
- **`core`:** skutečný `ZdrojOvereniPodpisu`, `JineProstredi` → `TEST_PRIZNAK`, text důvodu u `PODPIS_NEOVEREN`, chování podle [Q1], testy brány.

### 1.3 Mimo rozsah

| Co | Kam / proč |
|---|---|
| přepnutí obou konstant B-2 | rozhodnutí autora, kap. 13 |
| ověřovací zprávy do PRODUKCE (O14 v `20`) | [Q2] |
| revokace (CRL, OCSP) | nebude ve v1 [R7] |
| podpis `Chyba`, `Fault`, `OverenoOk` | FS je nepodepisuje (krok 0 P14); B-3 trvá |
| zbytková rizika protokolu (kap. 11) | přijatá vlastnost, nic se na ně nestaví |
| UI (banner „aktualizujte aplikaci“) | hotovo, `49` kap. 13 |
| `EetXml`, `EetPriprava`, podpis zprávy, schéma DB | beze změny; `GoldenTest`, `SignatureJvmTest`, `verify_template.py`, `verify_fs_samples.py` musí projít |

---

## 2. Analýza stávajícího kódu

| Místo | Co umí | Co chybí |
|---|---|---|
| `xml/EetXml.kt` | šablony **vlastních** zpráv přímo v kanonickém tvaru | kanonizace **přijatého** XML |
| `xml/MiniXml.kt` | striktní, bez DTD, limity; jména lokálně | zahazuje `xmlns` a prefixy, slepuje text bez pořadí uzlů, nemá rodiče, nenormalizuje konce řádků a hodnoty atributů, komentáře a PI přeskočí bez stopy |
| `xml/EetResponseParser.kt` | jediné `Body`, hodnoty `Prijato` z jeho `Odpoved`; nikdy nehází | ověření, prostředí na vstupu, čtení `Odpoved` z kanonických bajtů |
| `crypto/OvereniPodpisuRsa.kt` | SHA256withRSA z DER certifikátu; JCA a `SecKeyVerifySignature` | SHA-512 (podpis leaf mezilehlou CA) |
| `certifikat/DerCteni`, `CteniX509` | striktní DER, platnost, SKI/AKI, KU, BC, politiky, RSA | `tbsCertificate`, `signatureAlgorithm`, `signatureValue` |
| `certifikat/JmenoX500` | jen `cn` | atribut podle OID (O, organizationIdentifier) |
| `api/EetResult.Prijato` | POK, UUID, `dat_prij`, `test`, varování | výsledek ověření |
| `odesilani/KtorEetOdesilac.mapuj` | parse mimo mezní dobu (`20` O-3) | prostředí do parseru |
| `core/fronta/ZdrojOvereniPodpisu` | `VYCHOZI = { null }`, `NastaveniFronty.zdrojOvereni` pro testy | skutečný zdroj (`28` kap. 10.3) |
| `core/fronta/Klasifikace` | F11: UUID → prostředí → UUID null → `PODPIS_NEOVEREN` → kód | `JineProstredi`, text důvodu |
| DB | `podpis_overen`, `PODPIS_NEOVEREN`, trigger `trzba_potvrzeni_podpis`, `datPrijOvereny`, `casFs` | nic |
| `tools/eet-verify/verify_fs_responses.py`, `ZachyceniOdpovediFsIT` (větev, krok 0) | profil a nezávislé ověření odpovědí | – (orákulum pro testy) |

---

## 3. Krok 0 – skutečný profil odpovědi (PG, 16. 12. 2026)

Zachyceno `ZachyceniOdpovediFsIT` (9 požadavků), ověřeno `verify_fs_responses.py`. `Prijato` (a) bez varování, (b) s varováním 1 a 6, (c) `prvni_zaslani=false`: všechny podepsané, profil shodný; (c) má nový `dat_prij` i POK.

| # | Skutečnost | Dopad na návrh |
|---|---|---|
| P1 | právě jedna `Signature`, cesta `Envelope/Header/wsse:Security/Signature`, **výchozí NS** (`xmlns="…xmldsig#"`), bez Id; `xmlns:ds` na Envelope nepoužité; `Security` s `mustUnderstand="1"` | kontrola podle URI NS, ne prefixu |
| P2 | `CanonicalizationMethod` = exc-c14n **bez `InclusiveNamespaces`**; `SignatureMethod` = rsa-sha256 | `InclusiveNamespaces` → odmítnout |
| P3 | jedna `Reference URI="#Body-<uuid>"` na `soapenv:Body` s `wsu:Id`; `Transforms` = jen exc-c14n bez `InclusiveNamespaces`; `DigestMethod` = sha256; cíl v dokumentu 1× | přesně tak |
| P4 | `KeyInfo` → `wsse:SecurityTokenReference xmlns=""` → `wsse:Reference URI="#SecurityToken-<uuid>"` (ValueType X509v3) → `wsse:BinarySecurityToken` (`wsu:Id`, Base64Binary, X509v3), přímé dítě téhož `Security`, **před** `Signature` | jen tento tvar |
| P5 | token = jen leaf | kotva přibalená |
| P6 | bez Timestamp | – |
| P7 | bez PI, komentářů a CDATA | v podepsaných podstromech odmítnout |
| P8 | leaf PG: `CN=NEOSTRE - playground prostredi EET`, `C=CZ`, `O=Generální finanční ředitelství`, `organizationIdentifier=NTRCZ-72080043`, `serialNumber=ICA - 1275853`; RSA 4096, e = 65537; podpis **sha512WithRSA**; KU [kritické] `digitalSignature, nonRepudiation, keyEncipherment`; EKU `emailProtection, clientAuth`; politiky `1.3.6.1.4.1.23624.10.1.71.1.1`, `0.4.0.2042.1.1`; BC `cA=false`; platnost do 8. 6. 2027; jediné kritické rozšíření KU | kap. 6.2 |
| P9 | prefixy `eet`, `ds`, `wsu`, `wsse`, `soapenc`, `soapenv`, `soap` na Envelope (`soap` a `soapenv` = stejné URI); default NS na `Signature`; `xmlns=""` na STR | věrný strom (5.2) |
| P10 | jen LF; SignedInfo odsazené (bílé uzly podepsané), Body kompaktní | c14n zachová text (5.3) |
| P11 | nejvýš 7 atributů na prvek | limit 16 stačí |
| P12 | kotvy: `I.CA Public CA/RSA 06/2022` (pathLen 0) a `I.CA Root CA/RSA 05/2022` | kap. 6.1 |
| P13 | chyby 0, 3, 4, 6: **nepodepsané**, `Header` prázdný, `Body` bez Id | ověřuje se jen `Prijato` |
| P14 | SOAP Fault nešel vyvolat: poškozené požadavky zastaví WAF (HTTP 400 `text/html`) → dnes `Nedoruceno(NENI_XML)` | beze změny |

Odchylka od P1–P10 u skutečné odpovědi = `Neoveren` (fail-closed); změnu profilu u FS řeší aktualizace aplikace.

---

## 4. Algoritmus ověření

### 4.1 Kde a kdy

- `KtorEetOdesilac.mapuj` → `EetResponseParser.parse(status, text, tx, prostredi)`, po HTTP výměně, mimo mezní dobu (`20` O-3). Cena: c14n několika kB, 2× RSA (SignedInfo 2048/4096, leaf 4096), jednotky ms.
- Jen pro potvrzení (`Prijato`). Nikdy nevyhodí: každá výjimka → `Neoveren(INTERNI)`.

### 4.2 Kroky (první chyba končí)

```
vstup: text odpovědi, body (jediné Body z parseru), prostredi

1  VĚRNÝ STROM: MiniXml.parse(text, verny = true)                                              → STRUKTURA
   Envelope {SOAP11}; přímé děti: právě 1 Header, právě 1 Body (=== body)
   bez nesvázaných prefixů, bez duplicitních (URI NS, lokální jméno)

2  PODPIS A TOKEN
   všechny prvky s lokálním jménem Signature v dokumentu: právě 1                                  → CHYBI | VICE_PODPISU
   Header/{WSSE}Security (právě 1) má děti přesně: {WSSE}BinarySecurityToken, {DS}Signature        → STRUKTURA
   Signature: děti přesně SignedInfo, SignatureValue, KeyInfo (žádný Object)                       → STRUKTURA

3  SIGNEDINFO (přesně profil P2, P3)
   děti: CanonicalizationMethod, SignatureMethod, Reference (1×); bílé texty mezi nimi povoleny
   C14N == ALG_EXC_C14N bez dětí; SignatureMethod == ALG_RSA_SHA256 bez dětí                        → ALGORITMUS
   Reference: @URI = "#" + NCName; Transforms = 1× Transform ALG_EXC_C14N bez dětí;
              DigestMethod == ALG_SHA256; DigestValue Base64 → 32 B                                → ALGORITMUS | REFERENCE

4  ID
   ids = atributy {WSU}Id v celém dokumentu (jiné Id/ID/id v profilu nejsou → STRUKTURA)
   hodnota z Reference/@URI právě 1× a patří prvku === body                                      → REFERENCE

5  DIGEST
   c = ExcC14n.kanonizuj(body) ?: → C14N;  SHA-256(c) == DigestValue                              → DIGEST

6  KEYINFO → CERTIFIKÁT
   KeyInfo/STR (xmlns="" povoleno)/Reference @URI "#id" @ValueType == VT_X509V3 → v ids právě 1×
   = BinarySecurityToken z kroku 2; @ValueType == VT_X509V3, @EncodingType == ENC_BASE64
   Base64 → DER ≤ MAX_DER_CA_B                                                                     → KLIC_INFO

7  PODPIS SIGNEDINFO
   s = ExcC14n.kanonizuj(SignedInfo) ?: → C14N
   OvereniPodpisuRsa.over(leafDer, s, Base64(SignatureValue))                                      → PODPIS
   „see what is signed“ (bz D1): o = EetResponseParser.odpovedZKanonickeho(c)
     = MiniXml.parse(c.decodeToString()) → Odpoved → stejná pravidla jako parser; musí být Prijato  → STRUKTURA
     (pok, uuid, datPrij, test) := z o

8  CERTIFIKÁT (kap. 6) k o.datPrij                                     → CERTIFIKAT | VYDAVATEL | PLATNOST | SUBJEKT
   CN druhého prostředí → JineProstredi(prostrediCertifikatu, pok, uuid, datPrij, test)

9  Overen(pok, uuid, datPrij, test, otiskLeaf, cnZnamy)
```

- Algoritmy a URI NS se porovnávají přesně s konstantami `EetXml`.
- Base64: abeceda RFC 4648 s paddingem; XML whitespace se před dekódováním odstraní (krok 0: hodnoty bez zalomení).
- Profil je **úzký záměrně**: co krok 0 neukázal (`InclusiveNamespaces`, `X509Data`, Timestamp, další `Reference`, `Object`, komentáře, CDATA, PI), se odmítne.

### 4.3 Obrana proti XSW (výběr, úměrně)

| Útok | Obrana | Krok |
|---|---|---|
| podepsané Body přesunuto, podvržené Body v obálce | jediné Body jako dítě Envelope a reference trefí tentýž objekt; navíc `core` porovná `Prijato` s hodnotami z kanonických bajtů | 1, 4, 7 + `core` |
| duplicitní `wsu:Id` | hodnota právě 1× | 4 |
| druhá Signature, `Object`, jiný KeyInfo | přesná struktura P1–P4 | 2, 3, 6 |
| jiné algoritmy, transformace, downgrade | přesná shoda | 3 |
| komentář/CDATA dělící text | v podpisu odmítnuto (P7) | 1 |
| DTD, velikost | `MiniXml` DTD odmítá, limity, tělo ≤ 64 KiB | 1 |

B-4 bod 5 (`19` kap. 4: podpis kryje `uuid_zpravy`, `pok`, `test`, `dat_prij`) je splněn: reference kryje celé Body a hodnoty pro `core` pochází z kanonických bajtů.

---

## 5. Kanonizace (exc-c14n v profilu kroku 0)

### 5.1 Volba [R6]

Vlastní exc-c14n v `commonMain` nad věrným stromem, **jen pro profil kroku 0**; vše ostatní se odmítne (`null` → `C14N`). Zamítnuto: šablona z přečtených hodnot (křehká, SignedInfo je odsazené), platformní knihovna (Android ani iOS ji nemají, `01` kap. 4).

### 5.2 Věrný režim `MiniXml`

- `MiniXml.parse(xml, verny = true)` – **zvláštní režim jen pro odpověď**. Výchozí režim (`EetPriprava.kontrolaDat`, parser odpovědi) se nemění, testy beze změny.
- Ve věrném režimu navíc: `qName`, `prefix`, `parent`, deklarace NS v pořadí (vč. `xmlns=""` a nepoužitých), atributy jako (prefix, lokální jméno, hodnota), děti v pořadí jako prvek | text; příznak, že obsah měl komentář, CDATA nebo PI (pro odmítnutí v podepsaném podstromu).
- Normalizace XML 1.0: konce řádků (§2.11) a hodnoty atributů (§3.3.3: doslovné TAB, LF, CR → mezera). Krok 0: CR nepřichází, atributy bez bílých znaků.
- Kontroly NS: nesvázaný prefix, duplicitní (URI, lokální jméno) → `STRUKTURA`. `soap` a `soapenv` se stejným URI jsou v pořádku.

```kotlin
internal class XmlElement(/* stávající pole */) {
    // jen ve věrném režimu (jinak prázdné/null):
    val qName: String; val prefix: String?; val parent: XmlElement?
    val nsDeklarace: List<DeklaraceNs>            // prefix "" = default
    val atributyQ: List<AtributQ>
    val uzly: List<Uzel>                          // XmlElement : Uzel | Uzel.Text (implementace PR 1a)
    val mimoProfil: Boolean                       // komentář, CDATA nebo PI přímo v obsahu
    fun nsVRozsahu(prefix: String?): String?      // PR 1a: přejmenováno z nsUri
    fun atribut(namespaceUri: String?, localName: String): String?  // PR 1a: kontroly podpisu jen přes toto a namespaceUri
}
```

### 5.3 Pravidla

| Pravidlo exc-c14n | V profilu |
|---|---|
| UTF-8; prvek `<qName` + NS + atributy + `>` … `</qName>`; prázdný jako pár | ano |
| deklarace se vykreslí, když je prefix (nebo default u prvku bez prefixu) **viditelně použit** prvkem či atributem a nejbližší vykreslený předek ji nevykreslil se stejnou hodnotou | ano – mj. `xmlns:eet` přejde na `Odpoved`, nepoužité `ds`, `soap`, `soapenc` vypadnou |
| `xmlns=""` jen u prvku bez prefixu, když default v rozsahu je prázdný a předek vykreslil neprázdný | ano (v podstromech kroku 0 nenastane; test z lxml) |
| řazení NS podle prefixu, atributů podle (URI, lokální jméno), bez NS první | ano |
| escapování atributu `& < " #x9 #xA #xD`, textu `& < > #xD` | ano |
| bílé textové uzly zachovat | ano (SignedInfo) |
| `InclusiveNamespaces`, komentáře, CDATA, PI, `xml:*` atributy | **odmítnout** |

```kotlin
internal object ExcC14n {
    /** Kanonické bajty podstromu bez InclusiveNamespaces; null = mimo profil kroku 0. Iterativně. */
    fun kanonizuj(apex: XmlElement): ByteArray?
}
```

### 5.4 Důkaz shody (op)

- **Orákulum = lxml:** `gen_c14n_vectors.py` vyrobí očekávané bajty pro skutečné odpovědi (Body, SignedInfo) a malou sadu okrajů profilu (default NS, `xmlns=""`, nepoužité deklarace, alias URI, escapování, bílé uzly, apex s předky) → `ExcC14nTest` v `commonTest`.
- **JDK jen přes `DOMValidateContext`** (`jvmTest`, secure validation, `wsu:Id` registrované): skutečné odpovědi = platné; XSW vektory – JDK je smí přijmout (tím se ukáže, že vektor je kryptograficky platný), náš verifikátor musí odmítnout.
- `verify_fs_responses.py` = Kotlin na všech vektorech.

---

## 6. Certifikát a kotva

### 6.1 Kotva [R1]

**Kotva = přibalená mezilehlá `I.CA Public CA/RSA 06/2022`**, DER jako konstanta, pin otiskem; leaf musí být podepsaný jejím klíčem. Kořen jen v testech (ověří, že mezilehlá řetězí ke kořeni, který uvádí FS).

| Certifikát | SN | Platnost | SHA-256 (DER) |
|---|---|---|---|
| `I.CA Public CA/RSA 06/2022` | 100001063 (`5F5E527`), pathLen 0 | 20. 6. 2022 – 17. 6. 2032 | `df5baf6d7e1a7d14e9911c5b8c676ec6ebcad9354a74f4ac7314e133e07a94de` |
| `I.CA Root CA/RSA 05/2022` (jen testy) | 100000002 (`5F5E102`) | 3. 5. 2022 – 3. 5. 2047 | `d279c01a12e8dd9a6230e459faa447ceb336998477338c2ee4135c96737418eb` |

- Otisky ověřené z DER ze dvou kanálů (AIA http a `ica.cz` https, bajtově shodné; krok 0).
- Stránka `ica.cz/korenove-certifikaty` (stav 16. 12. 2026) uvádí otisk `d279c01a…` u **obou** kořenů 05/2022 i v2 10/2026. Stažený DER potvrzuje `d279c01a…` pro **05/2022**, chyba je tedy v řádku v2 10/2026. Ze stránky nepřebírat.
- Pin leaf vyloučen (vyprší 8. 6. 2027). Kořen I.CA jako kotva zamítnut: podepisuje i TLS a kvalifikované CA, za běhu by navíc bylo potřeba ověřit cestu délky 2.
- **[ODCHYLKA `19` kap. 4 B-4 bod 1]:** kotva je mezilehlá, ne kořen. Důvěra je užší, při výměně vydavatele je chování stejné (nutná aktualizace).
- `class KotvyFs internal constructor(...)` s `VYCHOZI` (vzor `ZnameCa`, bz d7).

### 6.2 Kontroly leaf (`KontrolaCertifikatuFs`)

```
1  DerCteni.certifikat(der, MAX_DER_CA_B) = Ok                                           → CERTIFIKAT
2  vydavatel: leaf.vydavatel.der ≡ kotva.subjekt.der ∧ leaf.aki ≡ kotva.ski
   alg ∈ {sha256, sha512}WithRSAEncryption (krok 0: sha512)
   overRsa(alg, kotva.spki, kotva.pkcs1, leaf.tbs, leaf.podpisHodnota)                    → VYDAVATEL
3  kotva.platnyOd ≤ t ≤ kotva.platnyDo ∧ leaf.platnyOd ≤ t ≤ leaf.platnyDo, t = dat_prij → PLATNOST
4  jeCa ≠ true; DIGITAL_SIGNATURE ∈ keyUsage (jiné bity nevadí, vč. keyEncipherment);
   RSA 2048–4096; kritickaNeznama prázdné (krok 0: jen KU)                               → CERTIFIKAT
5  O == "Generální finanční ředitelství" ∧ organizationIdentifier == "NTRCZ-72080043"
   (každý právě 1×, přesná shoda) ∧ politiky ∋ "1.3.6.1.4.1.23624.10.1.71.1.1"           → SUBJEKT
6  CN (kap. 6.4)                                                         → JineProstredi | cnZnamy
```

- **Doplnění parseru DER:** `X509Udaje` interně `tbs`, `algoritmusPodpisu`, `podpisHodnota`; `JmenoX500.atribut(oid)` (null, když chybí nebo je víckrát). EKU ani `serialNumber` se nekontrolují.

### 6.3 Čas [R8]

Platnost kotvy i leaf **k `dat_prij`** z kanonických bajtů, `notBefore ≤ t ≤ notAfter` (RFC 5280: obě meze včetně). **Náš výklad** SEM s. 53 („platnost podpisového certifikátu při zpracování odpovědi“): `dat_prij` je čas zpracování u FS a je podepsaný. Hodiny zařízení se nepoužijí (`29`: mohou být chybné).

### 6.4 Prostředí a CN [R2]

- Certifikát PG (`NEOSTRE - playground prostredi EET`) i produkce (`Spolecne technicke zarizeni spravce dane EET`) vydává táž mezilehlá CA, oba mají O, IČ i OID politiky GFŘ. Prostředí odliší jen CN.
- **Rozhodnuto:** O + IČ + OID povinné (kap. 6.2). CN přesně rovný CN **druhého** prostředí → `JineProstredi` (ke Z1). Jiné neznámé CN → `Overen(cnZnamy = false)`, log W. Přejmenování CN u FS tak nezastaví potvrzování.
- **[ODCHYLKA `19` kap. 4 B-4 bod 2, `12` fáze 5]:** CN se nekontroluje pozitivně podle prostředí, jen negativně. **`26` D11:** CN rozhodnuto.

### 6.5 Revokace [R7]

Ve v1 ne. CRL I.CA je další síťová závislost (offline-first: buď blokuje, nebo je bez užitku), OCSP prozrazuje provoz. Nouzová cesta: `ZAKAZANE_OTISKY` (prázdné) aktualizací aplikace.

### 6.6 Výměna vydavatele (ke Z2)

- **Vydavatel podpisového certifikátu FS se už měnil** (PG-CZ/PR-CZ v1.1). I.CA navíc 14. 10. 2026 spustila hierarchii `Root CA/RSA v2 10/2026`. Při obnově leaf GFŘ (nejpozději 6/2027) může přijít nová mezilehlá.
- Kotvy jsou konstanty; podporuje se jich víc najednou. Novou mezilehlou přidat hned po zveřejnění.
- **Checklist vydání (`21`):** kotvy odpovídají aktuální verzi PG-CZ/PR-CZ kap. 3.3 (číslo verze dokumentu zapsat) a platí ještě ≥ 12 měsíců.
- Při `VYDAVATEL` jde do logu a `pokus.text` očištěné (`Ocisteni.text`, bz N7) CN vydavatele a AKI.
- Dopad výpadku: tržby čekají a opakují se, FS je eviduje (kap. 1.1).

---

## 7. KMP a platformy

- **`commonMain`, čistý Kotlin:** věrný režim `MiniXml`, `ExcC14n`, `OvereniOdpovediFs`, `KontrolaCertifikatuFs`, `KotvyFs`, rozšíření DER; Base64 `kotlin.io.encoding`, SHA-256 `Sha256`. Žádné `java.*`, `javax.*`.
- **Platforma jen RSA PKCS#1 v1.5:** `expect overRsaSha256` → `overRsa(hash: HashRsa /* SHA256, SHA512 */, spki, pkcs1, data, podpis)`. JVM/Android `SHA512withRSA`, iOS `kSecKeyAlgorithmRSASignatureMessagePKCS1v15SHA512`. Bez nové závislosti.
- **Vlastní ověření řetězce** místo `CertPathValidator`/`SecTrust` (cesta délky 1 pod pinovanou kotvou; jedna implementace, stejné chování všude).
- Android: `androidDeviceTest` se skutečným vektorem (Conscrypt, RSA-SHA512 4096). iOS: `commonTest` na simulátoru lokálně před PR.

---

## 8. API a napojení `core`

### 8.1 `eet`

```kotlin
// api/EetResult.kt
data class Prijato(/* stávající pole */, val podpis: PodpisOdpovedi = PodpisOdpovedi.Neoveren(DuvodNeovereni.NEPROVEDENO, null))

sealed interface PodpisOdpovedi {
    /** Podpis, kotva a atributy v pořádku; hodnoty přečtené z kanonických bajtů podepsaného Body. */
    class Overen internal constructor(
        val pok: String, val uuidZpravy: String, val datPrij: Long, val test: Boolean,
        val otiskCertifikatu: String, val cnZnamy: Boolean,
    ) : PodpisOdpovedi

    /** Podpis platný, ale certifikát druhého prostředí (CN) – ke Z1. */
    class JineProstredi internal constructor(val prostrediCertifikatu: EetEnvironment, /* pok, uuid, datPrij, test */) : PodpisOdpovedi

    /** [detail]: očištěný, ≤ 120 znaků (CN vydavatele, AKI nebo otisk), bez obsahu těla. */
    data class Neoveren(val duvod: DuvodNeovereni, val detail: String?) : PodpisOdpovedi
}

enum class DuvodNeovereni {
    NEPROVEDENO, CHYBI, VICE_PODPISU, STRUKTURA, ALGORITMUS, REFERENCE, C14N, DIGEST, KLIC_INFO, PODPIS,
    CERTIFIKAT, VYDAVATEL, PLATNOST, SUBJEKT, INTERNI,
}

// xml/EetResponseParser.kt – prostředí povinné, bez výchozí hodnoty; null jen testy parseru (→ NEPROVEDENO)
fun parse(status: Int, body: String?, transactionId: String?, prostredi: EetEnvironment?): EetResult
```

- Konstruktory `Overen` a `JineProstredi` jsou `internal`; **žádné opt-in API ani nové CI pravidlo** (op 6, bz D4). `Overen` vzniká jen ověřením; `core` ho vyrobit nemůže.
- `KtorEetOdesilac.mapuj` předá `prostredi`. `OdeslaniVysledek`, `EetOdesilac` a brána B-2 se nemění.
- Log `eet`: `DuvodNeovereni`, `detail`, prvních 16 znaků otisku leaf; nikdy tělo.

### 8.2 `core`

```kotlin
// fronta/ZdrojOvereniPodpisu.kt – stabilní instance pro každé prostředí, obě ≠ VYCHOZI
internal fun zdrojOvereniPro(prostredi: EetEnvironment): ZdrojOvereniPodpisu = Z_EET
private val Z_EET = ZdrojOvereniPodpisu { o ->
    val r = o.result as? EetResult.Prijato ?: return@ZdrojOvereniPodpisu null
    val p = r.podpis
    p is PodpisOdpovedi.Overen && p.pok == r.pok && p.uuidZpravy == r.uuidZpravy &&
        p.datPrij == r.datPrij && p.test == r.test                     // see what is signed (bz D1, op 6)
}
```

- **Klasifikace – pořadí F11 beze změny [R4] (op 2):** (1) cizí UUID; (2) prostředí (`test`, `-ff`, kód 0) **a nově `podpis is JineProstredi`** → `TEST_PRIZNAK`, kritická, blokace `ODPOVED_PROSTREDI`; (3) UUID null; (4) `podpisOveren != true` → `PODPIS_NEOVEREN` s `text = "podpis: <duvod>[ <detail>]"` (≤ 300). Krok (2) čte `podpis` jen pro prostředí; o ověření dál rozhoduje jen zdroj (Z18 beze změny).
- **`PODPIS_NEOVEREN` je nekritická neplatná odpověď a počítá se do O4 B** (2× po sobě → konec dávky + globální backoff; ke D10). Bez blokace.
- PG podle [Q1]. `podpis_overen` 1/0 u `Prijato`, `NULL` jinak.
- **Beze změny:** `PolitikaProstredi`, obě konstanty, trigger `trzba_potvrzeni_podpis`, `datPrijOvereny`, `casFs`, `HlidaniCasu`, schéma.
- **Tripwire `BranaB2VazbaTest` (b)** nepodmíněně: `zdrojOvereniPro(PRODUKCE) !== VYCHOZI`; pro `Prijato` s výchozím podpisem i pro `Overen` s jinými hodnotami než `Prijato` → `false`. Tripwire (a) beze změny.

### 8.3 Chování PG × PRODUKCE (doporučená varianta [Q1] A)

| Situace | PLAYGROUND | PRODUKCE (po přepnutí B-2) |
|---|---|---|
| `Overen`, hodnoty sedí | `POTVRZENA`, `podpis_overen = 1` | `POTVRZENA`, `podpis_overen = 1`; `casFs`, `datPrijOvereny` |
| `JineProstredi` | `TEST_PRIZNAK`, blokace `ODPOVED_PROSTREDI` | totéž |
| `Neoveren` nebo hodnoty nesedí | `POTVRZENA`, `podpis_overen = 0`, log W | `PODPIS_NEOVEREN`, `CEKA`, backoff tržby, O4 B, bez blokace |
| `Chyba`, `Fault`, `OverenoOk` | beze změny | beze změny (B-3) |

---

## 9. Chybové stavy

| Výsledek | Kdy | PRODUKCE |
|---|---|---|
| `Neoveren(CHYBI, VICE_PODPISU, STRUKTURA, ALGORITMUS, REFERENCE, C14N, KLIC_INFO)` | odpověď mimo profil kroku 0 | `PODPIS_NEOVEREN` |
| `Neoveren(DIGEST, PODPIS)` | změněné Body nebo SignedInfo, jiný klíč | `PODPIS_NEOVEREN` |
| `Neoveren(CERTIFIKAT, VYDAVATEL, PLATNOST, SUBJEKT)` | vadný DER, cizí vydavatel nebo zakázaný otisk, mimo platnost k `dat_prij`, O/IČ/OID ≠ GFŘ | `PODPIS_NEOVEREN`; u `VYDAVATEL` CN vydavatele v `text` |
| `Neoveren(INTERNI)` | pojistka; testy ji zakazují | `PODPIS_NEOVEREN` |
| `JineProstredi` | CN druhého prostředí | `TEST_PRIZNAK` + blokace |
| `Overen`, hodnoty ≠ `Prijato` | XSW (podvržené Body) | `PODPIS_NEOVEREN` |

---

## 10. Testy (kritické → `tester` opus)

**Vektory:** skutečné odpovědi PG (a), (b), (c) a nepodepsané chyby 0, 3, 4, 6 ([Q3]); syntetická „produkční“ odpověď a cizí certifikáty z `gen_test_certs.py` (testovací kotva přes `internal` konstruktor `KotvyFs`); **XSW vektory kryptograficky platné** (op 5) – `gen_xsw_vectors.py` je odvodí z pravé odpovědi PG beze změny podepsaných bajtů. Platnost se měří k `dat_prij` vektoru, testy proto nemají časovanou bombu (leaf PG vyprší 6/2027).

### 10.1 PR 1a – `eet`, bez změny chování

- `ExcC14nTest` (vektory z lxml), `MiniXmlVernyTest` (default NS, `xmlns=""`, alias URI, nepoužité deklarace, pořadí uzlů, normalizace, odmítnutí komentáře/CDATA/PI v profilu); stávající testy `MiniXml`, parseru a `EetPriprava` beze změny očekávání.
- `jvmTest`: JDK `DOMValidateContext` nad skutečnými odpověďmi (platné).

### 10.2 PR 1b – `eet`, ověření

- **Pozitivní:** (a), (b), (c) → `Overen` s hodnotami shodnými s `Prijato`; syntetická produkční → `Overen`; neznámé CN → `cnZnamy = false`.
- **Negativní (každý s očekávaným důvodem):** změna atributu, textu `Varovani` a bílého uzlu v SignedInfo; chybějící/dvě Signature; `Object`; `InclusiveNamespaces`; reference na Header, `URI=""`, na neexistující Id; duplicitní `wsu:Id`; rsa-sha1, sha1; STR na token mimo `Security`; dva tokeny; nevalidní Base64; leaf od jiné CA; self-signed leaf s atributy GFŘ; leaf mimo platnost k `dat_prij` (hranice `notAfter` včetně); jiné O, IČ, chybějící OID; KU bez `digitalSignature`; `cA=true`; neznámé kritické rozšíření; komentář nebo PI v Body.
- **XSW (kryptograficky platné, JDK je přijme):** podepsané Body přesunuté do Header + podvržené Body; druhé Body; podepsané Body jako dítě podvrženého → `REFERENCE`/`STRUKTURA`, a v `core` nesoulad hodnot → `false`.
- **Prostředí:** odpověď PG volaná s `PRODUKCE` → `JineProstredi`; syntetická produkční s `PLAYGROUND` → `JineProstredi`.
- `KotvyFsTest` (otisk, SKI, platnost přepočtené vlastním parserem; mezilehlá řetězí ke kořeni), `ParserPodpisTest` (`Chyba` se neověřuje; `parse(..., null)` → `NEPROVEDENO`; fuzz – nikdy nehází), `OdesilacOdpovedTest` (`mapuj` předá prostředí).
- `jvmTest`: diferenciálně s JDK `DOMValidateContext`; `PlaygroundIT` (lokálně z ČR) vyžaduje `Overen`.
- Platformy: iOS simulátor (celý `commonTest`, RSA-SHA512), `androidDeviceTest` s vektorem (a).
- `verify_fs_responses.py` = Kotlin na všech vektorech.

### 10.3 PR 2 – `core`

- `ZdrojOvereniTest`: `Z_EET` nad `Prijato` z parseru a vektoru PG (kopie konstanty v testech `core`) → `true`; podvržené `Prijato` → `false`; `Overen` z jiné odpovědi než `Prijato` → `false`; jiné výsledky → `null`; stabilní identita.
- `KlasifikaceTest`: `JineProstredi` → `TEST_PRIZNAK` kritická; `PODPIS_NEOVEREN` s textem; pořadí F11 beze změny.
- Fronta s fake zdrojem (`NastaveniFronty.zdrojOvereni`): PRODUKCE přes `vyhodnotPro` (otevřená brána jen v testu) `true` → `POTVRZENA` (projde trigger), `false` → `CEKA` + `PODPIS_NEOVEREN`, 2× po sobě → globální backoff (O4 B); PG podle [Q1].
- `BranaB2VazbaTest`: tripwire (b) nepodmíněně, (a) beze změny, `assertFalse` obou konstant.

---

## 11. Zbytková rizika (přijatá vlastnost protokolu, nic se na ně nestaví)

| Riziko | Proč zůstává |
|---|---|
| **Podpis odpovědi váže jen `uuid_zpravy`, ne Data ani EIČ.** MITM s vlastním platným produkčním pokladním certifikátem pošle FS svou zprávu s naším UUID a pravou podepsanou odpověď nám přepošle; tržba je `POTVRZENA` bez evidence. | vlastnost rozhraní FS (odpověď nenese otisk Dat) |
| **DoS:** MITM zahodí provoz nebo podvrhne nepodepsanou `Chyba`/`OverenoOk`/`test=true` → backoff nebo blokace `ODPOVED_PROSTREDI` (F11, B-3) | záporné odpovědi FS nepodepisuje |
| **Kompromitace klíče GFŘ:** podvržené `Prijato`, `dat_prij` do budoucnosti → hlídání času (`29`, pravidlo 2a) zablokuje prodej | bez revokace [R7]; nouzově `ZAKAZANE_OTISKY` aktualizací |
| **Certifikáty zaměstnanců GFŘ od téže CA I.CA** (O a IČ GFŘ) + MITM | zmírněno povinným OID politiky a negativní kontrolou CN; zbytek přijat |
| **Výměna vydavatele nebo CN u FS** | fail-closed: tržby čekají a opakují se, FS je eviduje; oprava aktualizací (kap. 6.6) |

---

## 12. Rozdělení do PR a agenti [R5]

| PR | Větev | Obsah | Agenti (model) |
|---|---|---|---|
| **1a** | `feat/eet-overeni-podpisu` (navazuje na `63d8731f`: krok 0) | věrný režim `MiniXml`, `ExcC14n`, vektory z lxml (`gen_c14n_vectors.py`), testy 10.1. **Bez změny chování** (nic se zatím nevolá z produkční cesty). | `koder` opus, `tester` opus; review diffu `oponent`, `bezpecak`, `kontrolor-eet` (opus) |
| **1b** | `feat/eet-overeni-podpisu-2` (po merge 1a) | rozšíření DER, `overRsa` (SHA-512), `KotvyFs`, `KontrolaCertifikatuFs`, `OvereniOdpovediFs`, `PodpisOdpovedi`, parser a `mapuj`, XSW vektory, testy 10.2. Konstanty B-2 `false`. | `koder` opus, `tester` opus; review `kontrolor-eet`, `bezpecak`, `oponent` (opus) |
| **2** | `feat/core-overeni-podpisu` (po merge 1b) | `Z_EET`, `Klasifikace` (`JineProstredi`, text), O4 B, PG podle [Q1], testy 10.3. Konstanty B-2 `false`. | `koder` sonnet (`core` bez schématu), `tester` opus (fronta, B-2); review `oponent`, `bezpecak`, `kontrolor-eet` (opus) |
| po 2 | `docs/…` | dopady kap. 16 | `dokumentarista` sonnet |

- Zvolený důvod rozdělení 1a/1b: c14n a věrný strom jsou nejrizikovější kus, review nad nimi je samostatné a nemění chování. Alternativa jeden PR 1 je menší režie, ale velký diff `eet`.
- **[MERGE] 1b:** `PlaygroundIT` s `Overen` lokálně (Mac, z ČR) v popisu PR; iOS simulátor; `verify_fs_responses.py` = Kotlin.
- Nová závislost žádná (`lxml`, `cryptography` už jsou v `requirements.txt`).

---

## 13. Přepnutí brány B-2 (podmínky pro samostatné rozhodnutí autora)

1. PR 1a, 1b, 2 v `main`; `PlaygroundIT` s `Overen`, Android test na Motorole, iOS simulátor.
2. B-4 body 1–5 (`19` kap. 4) splněné, body 1 a 2 s [ODCHYLKA] (kap. 6.1, 6.4).
3. Ověřovací zprávy do PRODUKCE podle [Q2].
4. Ostatní brány ostrého provozu (`12` fáze 4–6: R-8, iPhone, release checklist s kontrolou kotev).
5. **První podepsaná produkční odpověď je první test produkčního certifikátu** (chyba 0 je nepodepsaná). **Checklist fáze 5/6 (ke D11):** v pilotu jedna skutečná tržba; při `PODPIS_NEOVEREN` stačí k diagnóze `pokus.text` (důvod + vydavatel/otisk); když nestačí, zachytit jednu odpověď diagnostickým postupem `ZachyceniOdpovediFsIT` proti produkci (lokálně, ruční jednorázový test, tělo bez osobních údajů) – v aplikaci se surové tělo neukládá.
6. Obě konstanty přepnout jedním PR; tripwire hlídá vazbu na skutečný zdroj.

**Výjimka (autor 17. 12. 2026, `39` O1 A):** B-2 se přepíná v `main` (PR `feat/b2-otevreni`) před splněním bodu 4
(R-8, iPhone, release checklist s kontrolou kotev) a bez zapsaného Android testu ověření na Motorole z bodu 1. Body
1–3, 5 a 6 splněné (PR 1a #101, 1b #105, 2 #107; Q2 A součástí PR). Důvod: první ostrý test (1 Kč + storno,
prosinec 2026, `39`). Kompenzace: první build s B-2 jen interní sideload na Motorolu, ne Google Play ani GitHub
Release; bod 4 zůstává podmínkou veřejného releasu (`12` brána prvního releasu, `21`). Po merge je každý Android
release z `main` ostrý; iOS PRODUKCE dál vypnutá (`produkcePovolena = false`).

**Bod 5 splněn 19. 12. 2026** (`39` kap. 8): prodej i storno v PRODUKCI ve stavu potvrzeno, tedy s ověřeným podpisem
odpovědi FS (trigger `trzba_potvrzeni_podpis`); `PODPIS_NEOVEREN` nenastal. Tím je ověření podpisu poprvé prověřené
i na Motorole; Android test z bodu 1 zapsaný není.

---

## 14. Rozhodnutí

| # | Téma | Rozhodnutí | Kdo |
|---|---|---|---|
| R1 | kotva | přibalená mezilehlá `I.CA Public CA/RSA 06/2022`, pin otiskem; kořen jen v testech [ODCHYLKA B-4 bod 1] | návrh (pokyn) |
| R2 | atributy a CN | O + IČ + OID 1.3.6.1.4.1.23624.10.1.71.1.1 povinné; CN druhého prostředí → `JineProstredi` (→ `TEST_PRIZNAK`); neznámé CN → `Overen(cnZnamy=false)` [ODCHYLKA B-4 bod 2] | návrh (op 4, bz D3, ke Z1) |
| R3 | hodnoty pro `core` | z kanonických bajtů ověřeného Body; `core` porovná s `Prijato`; bez opt-in API | návrh (bz D1, op 6) |
| R4 | pořadí F11 | beze změny; `JineProstredi` patří do kroku prostředí | návrh (op 2) |
| R5 | PR | 1a / 1b / 2 | návrh (op) |
| R6 | kanonizace | vlastní exc-c14n jen v profilu kroku 0, jinak odmítnout | návrh (op) |
| R7 | revokace | ne ve v1; `ZAKAZANE_OTISKY` | návrh |
| R8 | čas | k `dat_prij`, meze včetně; náš výklad SEM s. 53 | návrh (ke D6, bz N4) |
| R9 | `PODPIS_NEOVEREN` | nekritická, do O4 B, `text` s důvodem a detailem | návrh (ke D10) |
| Q1 | reakce na neověřený podpis (PG/PRODUKCE) | A (kap. 15) | autor 16. 12. 2026 |
| Q2 | ověřovací zprávy do PRODUKCE (O14) | A (kap. 15) | autor 16. 12. 2026 |
| Q3 | vektory PG v repu | A (kap. 15) | autor 16. 12. 2026 |

---

## 15. Otázky pro autora

**Rozhodnuto autorem 16. 12. 2026 – vše (A):**

- **Q1 A:** v PRODUKCI neověřený podpis → tržba čeká a opakuje se (`PODPIS_NEOVEREN`, bez blokace; 2× po sobě → globální backoff O4 B; upozornění od 24 h). V PLAYGROUND se výsledek jen zapíše (`podpis_overen = 0`) a zaloguje, tržba se potvrdí; `PlaygroundIT` ověření vyžaduje (podmínka merge 1b). Platný podpis s certifikátem druhého prostředí → blokace `ODPOVED_PROSTREDI`.
- **Q2 A:** ověřovací zprávy do PRODUKCE až spolu s přepnutím B-2 (O14 A beze změny).
- **Q3 A:** zachycené odpovědi PG (jen tělo, bez HTTP hlaviček) smí do repa jako testovací vektory (`eet` a `core`, bajty beze změny – Base64 konstanty nebo soubory s `-text` v `.gitattributes`); před commitem ruční kontrola, že neobsahují jiné EIČ než testovací.

**Q1 – Co má aplikace udělat, když podpis potvrzení FS nejde ověřit?** V produkci FS tržbu nejspíš přijal, jen jí nemůžeme věřit; na playgroundu POK neplatí. Ve všech variantách platí: když je podpis platný, ale certifikát patří druhému prostředí, fronta se zablokuje jako dnes u příznaku `test`.
- **A (doporučeno):** v produkci tržba čeká a opakuje se (nekritická neplatná odpověď, globální backoff po 2 po sobě, bez blokace, upozornění od 24 h). Na playgroundu se výsledek jen zapíše a zaloguje a tržba se potvrdí; `PlaygroundIT` ověření vyžaduje.
- B: playground i produkce stejně – tržba čeká a opakuje se. Věrnější test, ale vývoj a onboarding mohou uvíznout na chybě playgroundu.
- C: v produkci po opakovaném neověření zablokovat odesílání do zásahu. Šetří FS, ale zastaví i doslání nových tržeb.

**Q2 – Kdy povolit ověřovací zprávy (`overeni=true`, nic se neeviduje) do produkce?** Dnes je brána B-2 blokuje (O14 A v `20`). Slouží k testu spojení v onboardingu a kontrole produkčního certifikátu a EIČ. Odpověď (chyba 0) FS nepodepisuje, takže ověření podpisu tím otestovat nejde.
- **A (doporučeno):** až spolu s přepnutím brány B-2 (beze změny). Brána zůstane jednoduchá ve všech třech vrstvách; test spojení proběhne hned po přepnutí, před první tržbou.
- B: už před přepnutím, jen ověřovací zprávy. Produkční certifikát a síť jdou ověřit dřív, ale všechny tři vrstvy brány potřebují výjimku podle příznaku zprávy (transport vidí jen bajty) a přibudou testy.

**Q3 – Smí zachycené odpovědi z playgroundu FS do veřejného repozitáře jako testovací vektory?** Jde o tělo odpovědi (bez HTTP hlaviček a cookies): UUID testovací zprávy, POK `-ff`, čas a veřejný certifikát GFŘ pro playground (s veřejnou adresou podpory FS). Žádné osobní údaje ani EIČ.
- **A (doporučeno):** ano, vybrané odpovědi jako konstanty v testech `eet` a `core`; CI ověří skutečný formát FS na všech platformách a `core` testuje `Overen` z pravé odpovědi.
- B: ne, jen lokálně (testy s nimi jen s `EET_PLAYGROUND`); CI má jen syntetické vektory a `core` testuje jen fake zdrojem.

---

## 16. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Dokument | Změna |
|---|---|
| `00` | řádek `37`; klíčové zjištění 9 |
| `01` kap. 5.1, 5.2, 6 | potvrzení podepsané podle profilu kroku 0; chyby nepodepsané (P13); `JineProstredi` → `TEST_PRIZNAK`; `PODPIS_NEOVEREN` s důvodem |
| `02` kap. 1.1, 4.2 | tabulka I.CA (SN, platnost, otisky z DER, chyba stránky u v2 10/2026); kotva = mezilehlá; profil leaf (KU, OID, sha512, platnost do 8. 6. 2027); vydavatel se měnil (v1.1) a nová hierarchie I.CA v2 |
| `09` | bod S: krok 0 (9 požadavků, 16. 12. 2026, P1–P14) |
| `11` | `verify_fs_responses.py`, `gen_c14n_vectors.py`, `gen_xsw_vectors.py`, `ZachyceniOdpovediFsIT` |
| `12` fáze 5, 6 | odkaz na `37`; B-4 body 1, 2 [ODCHYLKA]; checklist pilotu (kap. 13 bod 5); O14 podle Q2 |
| `16` O7, O4 B | odkaz na `37`; `PODPIS_NEOVEREN` v O4 B |
| `17` kap. 2, 3, 5 | pravidla ověření (profil, kotva, O/IČ/OID, CN negativně, `dat_prij` včetně mezí, bez revokace); `JineProstredi` |
| `18` kap. 3.8, 4 | ověření už není mimo rozsah; `parse` s prostředím; `JineProstredi` v tabulce mapování |
| `19` kap. 3.7, 4 | **[ODCHYLKA] B-4 bod 1** (kořen → mezilehlá), **bod 2** (CN jen negativně); zbytková rizika kap. 11 do modelu hrozeb |
| `20` O14 | podle Q2 |
| `21` | checklist vydání: kotvy I.CA platné ≥ 12 měsíců a shodné s aktuální verzí PG-CZ/PR-CZ kap. 3.3 |
| `26` D11 | CN rozhodnuto (R2), OID politiky povinné |
| `28` kap. 4.2, 10.3 | `Z_EET` s porovnáním hodnot, `JineProstredi` v kroku 2, `PODPIS_NEOVEREN` v O4 B, tripwire (b) nepodmíněně |
| `29` | `podpis_overen` v PG nově 0/1 |
| `30` | nové sady testů a skripty |

## Odkazy

- W3C Exclusive XML Canonicalization 1.0 (https://www.w3.org/TR/xml-exc-c14n/), Canonical XML 1.0 kap. 2.3, XML 1.0 §2.11, §3.3.3, RFC 5280 kap. 4.1.2.5.
- I.CA kořenové a mezilehlé certifikáty: https://www.ica.cz/korenove-certifikaty (stav 16. 12. 2026; u v2 10/2026 chybně uveden otisk kořene 05/2022).
