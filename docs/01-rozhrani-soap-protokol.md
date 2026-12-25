# 01 – Rozhraní EET 2.0: protokol, zpráva, podpis, odpovědi

Výtah z oficiálního dokumentu **„EET 2.0 – Popis datového rozhraní“, verze 1.2 z 25. 8. 2026** (`zdroje/oficialni/eet.gov.cz/EET_popis_rozhrani_v1.2.pdf`, textová verze `zdroje/oficialni/txt/EET_popis_rozhrani_v1.2.txt`), dále z `EETXMLSchema.xsd` (verze 4.1), `EETServiceSOAP.wsdl` (verze 4.1) a vzorových zpráv `CZ*.eet.v4.req.xml`. Odkazy v hranatých závorkách vedou na kapitoly dokumentu [ROZH x.y].

Stav k 7. 12. 2026, kap. 6 podle návrhu `16` k 12. 12. 2026. Naše poznámky jsou označené **[naše]**.

---

## 1. Zásadní rozdíly proti EET 1.0 (technicky)

| | EET 1.0 (rozhraní v3) | EET 2.0 (rozhraní v4.1) |
|---|---|---|
| Podpisové kódy v těle zprávy | PKP (RSA podpis) + BKP (SHA-1 z PKP) | **žádné**: tělo obsahuje jen data, celé `<soap:Body>` se podepisuje přes WS-Security |
| Kód od FS | FIK | **POK** (potvrzovací kód, 39 znaků) |
| Obsah tržby | rozpad DPH, cestovní služby atd. | 7 věcných údajů + 2 nepovinné částky čerpání/zúčtování |
| Režimy | běžný / zjednodušený | jen online; „offline“ = dodatečné zaslání |
| Namespace | `http://fs.gov.cz/eet/schema/v3` | `http://fs.gov.cz/eet/schema/v4` |
| Kompatibilita | – | nekompatibilní s v3 [ROZH 1.1] |
| Volání z prohlížeče | ne | **ano, CORS** [ROZH 2.3.3] |

**[naše]** Bez PKP/BKP nemá pokladna při výpadku žádný kód, který by mohla dát zákazníkovi. Tržba je do přijetí POK jen v lokální frontě. Tvrzení některých webů (např. eet-2-0.cz), že při výpadku pokladna „podepíše tržbu záložním kódem BKP“, **neodpovídá oficiální specifikaci v4.1**.

---

## 2. Transport

- SOAP 1.1, WS-Security 1.1, document/literal [ROZH 1; WSDL].
- HTTPS, **TLS 1.2+**, **bez klientského certifikátu** [ROZH 2.3.1]. Klient musí ověřit TLS certifikát serveru (řetězec + hostname) [ROZH 5.1].
- HTTP/1.1 povinně [ROZH 2.3.2].
- **[naše]** Klient posílá každou zprávu jedním POST bez opakování a bez následování přesměrování; odpověď čte s limitem 64 KiB (`19`, `17` kap. 2).
- Hlavičky požadavku: `Content-Type: text/xml; charset=utf-8`, `SOAPAction: http://fs.gov.cz/eet/OdeslaniTrzby` (podle WSDL). Bez Content-Type musí zpráva začínat `<?xml version="1.0" encoding="UTF-8"?>` [ROZH 3.1].
- Endpointy (podrobně viz `02-certifikaty-a-prostredi.md`):
  - playground: `https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4`
  - produkce: `https://trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4`
- Odpověď nese hlavičku `X-Global-Transaction-Id` (≤ 64 znaků). Je potřeba ji logovat kvůli podpoře [ROZH 5.4].
- **CORS:** `Access-Control-Allow-Origin: *`, preflight `OPTIONS` → 204 [ROZH 2.3.3]. **[naše]** Umožňuje čistě webovou / PWA pokladnu bez backendu. Takto zřejmě funguje i státní MOJE eet.
- Max. velikost celé zprávy včetně obálky je **12 kB** [ROZH 2.2.3/5]. **[náš výklad]** konzervativně 12 000 B celé obálky v UTF-8 (kB nemusí být 1024 B; reálné zprávy mají ~4–5 kB; `20` O9 B).
- Verzování: minor (4.1 → 4.2) je kompatibilní, URL a namespace zůstávají `/v4`. Major mění `/v5` [ROZH 1.1].

---

## 3. Datová zpráva `<Trzba>`

```xml
<v4:Trzba xmlns:v4="http://fs.gov.cz/eet/schema/v4">
  <v4:Hlavicka uuid_zpravy="…" dat_odesl="2027-01-08T21:19:40+01:00" prvni_zaslani="true" [overeni="true"]/>
  <v4:Data eic_popl="CZ…" [eic_poverujiciho="CZ…"] [povereni_vice_popl="true"]
           id_jednotky="181" id_pokl="…" porad_cis="…"
           dat_trzby="2027-01-07T22:01:00+01:00" celk_trzba="350.00"
           [urceno_cerp_zuct="…"] [cerp_zuct="…"]/>
</v4:Trzba>
```

| # | Atribut | Povinný | Formát (regex z XSD) | Poznámka |
|---|---|---|---|---|
| 1 | `uuid_zpravy` | ano | UUID v1–5, varianta 8/9/a/b, 36 znaků | identifikuje **zprávu**, ne tržbu. **Při každém opakování nové UUID** [ROZH 3.3.3.1]. Doporučena v4. |
| 2 | `dat_odesl` | ano | `\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(Z\|[+-]\d\d:\d\d)` | lokální čas ČR s `+01:00`/`+02:00`, bez milisekund |
| 3 | `prvni_zaslani` | ano | boolean | `true` při prvním pokusu, `false` při opakování |
| 4 | `overeni` | ne | boolean | `true` = ověřovací mód (neeviduje se) |
| 5 | `eic_popl` | ano | `CZ[0-9]{8,10}` | EIČ = DIČ. Má se shodovat s CN certifikátu (jinak jen varování 1). |
| 6 | `eic_poverujiciho` | ne | totéž | při pověření |
| 7 | `povereni_vice_popl` | ne | boolean | sdružení / spoluvlastnictví |
| 8 | `id_jednotky` | ano | `[1-9][0-9]{0,8}` | číslo evidenční jednotky přidělené v DIS+. Obvykle ≥ 2 cifry, poslední cifra 1–4 (jinak varování 6). |
| 9 | `id_pokl` | ano | `[0-9a-zA-Z.,:;/#\-_ ]{1,20}` | volí poplatník. Unikátní v rámci (EIČ, jednotka, čas). |
| 10 | `porad_cis` | ano | `[0-9a-zA-Z.,:;/#\-_ ]{1,25}` | volí poplatník. Typicky číslo účtenky. |
| 11 | `dat_trzby` | ano | jako `dat_odesl` | okamžik přijetí platby **nebo vydání platebního příkazu**, pokud byl dřív |
| 12 | `celk_trzba` | ano | `((0\|-?[1-9]\d{0,7})\.\d\d\|-0\.(0[1-9]\|[1-9]\d))` | přesně 2 desetinná místa, bez úvodních nul, `-0.00` zakázáno, \|x\| < 100 mil. |
| 13 | `urceno_cerp_zuct` | ne | jako 12 | platby určené k pozdějšímu čerpání (zálohy, poukázky) |
| 14 | `cerp_zuct` | ne | jako 12 | čerpání / zúčtování |

- Nepovinné položky **nesmí být prázdné**: buď se uvedou s hodnotou, nebo se vynechají [ROZH 3.3.2].
- Všechny hodnoty jsou jen ASCII 32–126 (+ 9, 10, 13) [ROZH 3.1].
- **Jednoznačnost tržby** [ROZH 4]: `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba`. Zpráva se stejnými hodnotami = „téže tržba“, tedy deduplikace na straně FS. **[naše]** Proto se `Data` při opakování nikdy nesmí změnit, ani formátování času nebo částky. Serializovat jednou a uložit.

Věcný popis položek, storna, zálohy a pověření jsou v `03-polozky-zpravy-a-metodika.md`.

---

## 4. Podpis (WS-Security / XMLDSig) [ROZH 5.2]

- Podepisuje se **právě jeden element: `<soap:Body>`** (s `wsu:Id`), odkazovaný relativní referencí.
- Kanonikalizace: **Exclusive C14N** `http://www.w3.org/2001/10/xml-exc-c14n#`. Vzorové zprávy používají `InclusiveNamespaces PrefixList="soapenv v4"` u SignedInfo a `"v4"` u Transform.
- Digest **SHA-256** `http://www.w3.org/2001/04/xmlenc#sha256`.
- Podpis **RSA-SHA256** `http://www.w3.org/2001/04/xmldsig-more#rsa-sha256`.
- Certifikát v `wsse:BinarySecurityToken` (EncodingType Base64Binary, ValueType X509v3), ze `ds:KeyInfo` přes `wsse:SecurityTokenReference/wsse:Reference`.
- **Žádné další hlavičky** (Timestamp, WS-Addressing) a nic dalšího nepodepisovat, jinak hrozí odmítnutí jako útok.
- Certifikát musí být platný **v okamžiku zpracování na serveru**, ne v okamžiku tržby. Pokud certifikát mezitím expiroval, podepíše se aktuálně platným [ROZH 3.3, 5.2]. **[naše]** Podepisovat až těsně před odesláním, ne při vzniku tržby.
- Úplná podepsaná zpráva: `zdroje/oficialni/eet.gov.cz/CZ00000019.eet.v4.req.xml` (a další dvě). Jsou podepsané testovacími certifikáty z `CAEET_Playground_2026_v1.zip`, takže poslouží jako **golden testy** kanonikalizace a podpisu.

**[naše] Android:** `javax.xml.crypto.dsig` (JSR-105) na Androidu není a Santuario je těžké. Doporučení: **sestavit zprávu šablonou** (pevné pořadí atributů, žádné whitespace) a exc-c14n spočítat nad vlastním deterministickým výstupem. U takto omezené struktury (2 elementy, jen atributy) je kanonická forma triviální a ověřitelná proti vzorům FS. Podpis přes `java.security.Signature("SHA256withRSA")`, klíč z Android Keystore.

---

## 5. Odpověď `<Odpoved>`

### 5.1 Potvrzení (podepsané certifikátem GFŘ)

```xml
<Odpoved>
  <Hlavicka uuid_zpravy="…" dat_prij="2027-03-04T18:25:21+01:00"/>
  <Potvrzeni pok="987a6be5-6af5-44f3-b4fc-987654321000-02" [test="true"]/>
  <Varovani kod_varov="1">EIC poplatnika v datove zprave se neshoduje s EIC v certifikatu</Varovani>*
</Odpoved>
```

- **POK** = `UUIDv4-XX` (39 znaků), kde XX je hex ID přijímacího zařízení. Na playgroundu končí `-ff` a není platný [ROZH 3.4.2.3].
- `test="true"` znamená neprodukční prostředí.
- Varování (propustné chyby, POK je vydán):

| kód | text |
|---|---|
| 1 | EIČ ve zprávě ≠ EIČ v certifikátu |
| 2 | chybný formát EIČ pověřujícího |
| 3 | (používáno před v4) |
| 4 | datum tržby je novější než datum přijetí (o > 2 h) |
| 5 | datum tržby je výrazně v minulosti (> 2 roky nebo před min. datem prostředí) |
| 6 | `id_jednotky` neodpovídá formátu |
| 7 | EIČ pověřujícího = EIČ poplatníka |

**[naše]** Kontrola času tržby je **propustná**: tržba se zpožděním 3 dny i tržba před „minimálním datem“ dostane POK, jen s varováním. To je pro offline frontu zásadní, protože pozdní doslání server neodmítne.

### 5.2 Chyba (nepodepsaná)

| kód | význam | reakce pokladny **[naše]** |
|---|---|---|
| −999 … −2 | rezervováno | jako −1 |
| **−1** | dočasná technická chyba, „odešlete později“ | ponechat ve frontě, backoff |
| **0** | ověřovací mód: zpráva by prošla | jen test spojení |
| 2 | neplatné kódování XML | bug, nerepetovat |
| 3 | nevyhovuje XSD | bug / data, nerepetovat |
| 4 | neplatný podpis | certifikát / klíč / c14n, zásah uživatele |
| 6 | chybná struktura EIČ (kontrola integrity EIČ včetně kontrolní číslice; ověřeno na playgroundu 20. 12. 2026, `46` kap. 0.1) | konfigurace |
| 7 | zpráva > 12 kB | bug |
| **8** | „nezpracováno kvůli technické chybě nebo chybě dat“ | podle metodiky opakovat později (viz 03) |

- **[naše]** Jiný kladný kód (rezervované 1, 5, 9–999 nebo neznámý) → odmítnuto, zásah. Neznámé varování (rezervované 8–999 [ROZH 3.4.4]) nebrání přijetí: POK uložit, varování zobrazit. ROZH oba číselníky jen rezervuje, chování výslovně nepředepisuje.
- U kódu 2 může server podle situace místo chybové zprávy vrátit SOAP Fault, nebo zprávu ignorovat [ROZH 3.5.4, pozn. ****].
- Při podezření na útok server **neodpoví vůbec** (timeout) nebo vrátí SOAP Fault [ROZH 2.2.3, 3.5.4]. Klient tedy musí počítat s timeoutem, HTTP 5xx, SOAP Fault i chybovou zprávou.
- **[naše]** SOAP Fault: `faultcode` `Server`/`Receiver` → dočasná chyba (jako −1), `Client`/`Sender` a nerozpoznaný → odmítnuto (`16` R20, R28, kap. 5.2; dotaz na FS č. 5 v `16` kap. 15). EET používá SOAP 1.1: `faultcode` je QName, jehož lokální část může mít tečkovou příponu (`soap:Server.Busy`). Porovnává se lokální část po první tečku. `Sender`/`Receiver` (SOAP 1.2) jen obranně (`16` R28, E4; PR 3a).
- **[naše]** O výsledku rozhoduje **tělo odpovědi, ne HTTP status** (`500` + `Chyba` se zpracuje podle kódu; `4xx`/`5xx` s HTML = nedoručeno). **3xx = nedoručeno** (POST se nenásleduje). **Neplatná odpověď** (`STRUKTURA`, `DAT_PRIJ_NEPLATNY` = `dat_prij` chybí/neplatné/mimo roky 2020–2099, `POK_NEPLATNY`) i **SOAP Fault bez kódu** = tržba zůstává `CEKA` a opakuje se (opakování stejných Dat je bezpečné díky deduplikaci). Podrobně `18` kap. 3.
- Pokladna by měla **ověřovat podpis potvrzení** (certifikát GFŘ vydaný I.CA, viz 02). Specifikace to výslovně nepřikazuje.

### 5.3 Matice odpovědí podle módu a prostředí [ROZH 2.2.2, tab. 1]

| mód \ prostředí | produkce | playground |
|---|---|---|
| ostrý, validní | potvrzení, **platný POK**, podepsáno | potvrzení, POK `-ff`, `test=true` |
| ostrý, nevalidní | chyba ≠ 0 | chyba ≠ 0, `test=true` |
| ověřovací, validní | chyba 0 | chyba 0, `test=true` |
| ověřovací, nevalidní | chyba ≠ 0 | chyba ≠ 0, `test=true` |

---

## 6. Stavový automat tržby **[naše]**

Závazně podle návrhu modulu `core` (`16` kap. 5, rozhodnutí R7, R17, R20, R24 v `16` kap. 12). Zde zjednodušeně:

```
(prodej) ──(serializace Data, uložení, porad_cis – jedna transakce)──► CEKA
CEKA ──pokus (nové UUID, nový dat_odesl; prvni_zaslani=true, dokud žádný pokus neopustil zařízení)──►
     ├─ potvrzení + platný POK, shodné uuid_zpravy, test odpovídá prostředí,
     │  v produkci ověřený podpis odpovědi (jinak PODPIS_NEOVEREN = neplatná odpověď)
     │                                ──► POTVRZENA (uložit POK, dat_prij, varování, X-Global-Transaction-Id)
     ├─ chyba −1/8, SOAP Fault Server/Receiver, timeout, síť, 5xx
     │                                ──► CEKA (backoff, trigger na obnovení sítě)
     ├─ neplatná odpověď (prázdný POK, nesouhlasí UUID) ──► CEKA (backoff tržby)
     ├─ chyba 4                       ──► CEKA + blokace odesílání do změny certifikátu nebo zásahu
     └─ chyba 2/3/6/7, jiný kladný kód, SOAP Fault Client/Sender nebo nerozpoznaný
                                      ──► ODMITNUTA (vyžaduje zásah)
ODMITNUTA ──jen ruční zařazení, Data beze změny──► CEKA
CEKA i ODMITNUTA starší než 24 h ─► upozornění; ≥ 48 h ─► kritické; CEKA se posílá dál, ODMITNUTA čeká na zásah
```

- **SOAP Fault** (R20): `Server`/`Receiver` = dočasná chyba (jako −1), `Client`/`Sender` a nerozpoznaný = odmítnuto.
- **Kód 4** (R17): tržba zůstává `CEKA`, odesílání se zablokuje a po změně certifikátu se tržba odešle automaticky.
- **Náprava odmítnuté tržby 2/3/6/7** (R17): rozhodnuto (a) stejné `porad_cis` s opravenými Daty (`26` D1), stavba odložena (autor 20. 12. 2026, `46` kap. 0.2: chybnému EIČ se předchází při uložení). Dnes jen ruční zařazení se stejnými Daty. **Riziko:** odmítnutá tržba není zaevidovaná, nemá ochranu 48 h a hrozí § 24; u kódů 3 a 6 stejná Data nikdy neprojdou (`04` kap. 7 bod 9).
- **`uuid_zpravy`** v odpovědi `Chyba` může chybět (příklad 3 rozhraní); v potvrzení musí být a souhlasit s odeslanou zprávou.
- **Neplatná odpověď** (struktura, `dat_prij`, POK, Fault bez kódu) = `CEKA` a opakovat; o výsledku rozhoduje tělo, ne HTTP status (`18`).
- **`test`** neodpovídající prostředí = neplatná odpověď a blokace (`16` kap. 5.2): u `Prijato` `test` nebo přípona POK `-ff` v obou směrech a platný podpis certifikátem druhého prostředí (`JineProstredi`, `37` kap. 8.2), u `Chyba` (kterýkoli kód) jen `test=true` v PRODUKCI (O3 A, `18` kap. 4). Stejně kód 0 u ostré zprávy. Platí **jen při shodném nebo chybějícím `uuid_zpravy`**. Odpověď s uvedeným jiným UUID je `UUID_NESOUHLASI` bez blokace, i když nese `test=true` nebo kód 0 (F11, `28` kap. 4.2, `18` kap. 4).
- Úplná klasifikace, blokace a backoff: `16` kap. 5.2, 5.3 a 5.8.

Varianta „uncertain“ (spojení spadlo po odeslání): zůstává v CEKA. Další pokus s novým UUID a `prvni_zaslani=false` je správně podle metodiky. FS duplicitu rozpozná podle klíče z kap. 3. Selže-li zápis přijatého POK, další pokus dostane POK díky téže deduplikaci (`16` kap. 5.7).
