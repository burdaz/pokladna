# 02 – Certifikáty (CA EET) a prostředí EET 2.0

Podklad pro implementaci Android pokladny (stánek, hotovost + QR, offline fronta). Stav zdrojů k 7. 12. 2026.
Vše níže je převzato z oficiálních souborů FS. Naše závěry a doporučení jsou vždy označeny **[naše]**.

## Zdroje a zkratky

| Zkratka | Soubor (`zdroje/oficialni/…`) | Poznámka |
|---|---|---|
| **CP** | `txt/CAEET_certifikacni_politika_v1.txt` | Veřejný souhrn certifikační politiky, 7 stran. Hlavička uvádí „CA EET v 1.0“, text ale popisuje CA EET pro EET 2.0. |
| **NAP** | `txt/CAEET_napoveda_webove_aplikace_v2.txt` | Nápověda webové aplikace „Správa pokladních certifikátů EET“, 13 stran |
| **INST** | `txt/CAEET_postupy_instalace_certifikatu_v1.txt` | Modelové postupy instalace, 18 stran |
| **ZAD** | `txt/CAEET_postupy_zadost_certifikat_v2.txt` | Postupy získání a obnovy certifikátu, 9 stran |
| **API** | `rozbalene/caeetapi_jwt/caeetapi_jwt.yml` | OpenAPI 3.1.0 „CAEET API – JWT Token“ v1.0.0 |
| **PG-CZ** | `txt/EET_pristupove_provozni_informace_playgr-4.txt` | Playground, **česky**, verze 1.2 z 11. 11. 2026, TLP:AMBER |
| **PG-EN** | `txt/EET_pristupove_provozni_informace_playgr-5.txt` | Playground, **anglický překlad téže verze 1.2**, TLP:AMBER |
| **PR-CZ** | `txt/EET_pristupove_provozni_informace_Produk-4.txt` | Produkce, **česky**, verze 1.2 z 11. 11. 2026 (v textovém převodu chybí značka TLP) |
| **PR-EN** | `txt/EET_pristupove_provozni_informace_produk-5.txt` | Produkce, **anglický překlad téže verze 1.2**, TLP:AMBER |
| **IMP** | `txt/Import_evidencnich_ jednotek_popis_struk.txt` | Struktura CSV pro import evidenčních jednotek, verze 26. 11. 2026 |
| **ROZH** | `txt/EET_popis_rozhrani_v1.2.txt` | Popis datového rozhraní (25. 8. 2026). Použit jen pro doplnění souvislostí. |
| **SEM** | `txt/EET2_Prezentace_Seminar_pro_vyvojare_23-.txt` | Prezentace ze semináře pro vývojáře. Použita jen pro doplnění. |
| **OSSL** | výstupy `openssl` nad soubory v `eet.gov.cz/` a `rozbalene/CAEET_Playground_2026_v1/` | Spuštěno 7. 12. 2026, OpenSSL 3.0.2 |

**Dvojice -4/-5:** soubory -4 jsou české originály, soubory -5 anglické verze. Obě dvojice mají stejné číslo verze (1.2) i datum (11. 11. 2026). Obsahově se shodují s jednou věcnou chybou v PG-EN (OID, viz bod 6.1).

---

## 1. Prostředí: playground vs. produkce

### 1.1 Přehled

| Parametr | Playground (PG) | Produkce | Zdroj |
|---|---|---|---|
| SOAP endpoint | `https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4` | `https://trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4` | PG-CZ 2.1, PR-CZ 2.1 |
| URL pro další verze | „resp. URL odpovídající aktuální verzi rozhraní“ | totéž | PG-CZ 2.1, PR-CZ 2.1 |
| Implementovaná verze rozhraní | 4.1 | 4.1 | PG-CZ 2.2, PR-CZ 2.2 |
| Souběh verzí | nová + předchozí verze, od 4.0 výš | totéž | PG-CZ 2.3, PR-CZ 2.3 |
| Kde se oznamují nové verze | https://eet.gov.cz | https://eet.gov.cz | PG-CZ 2.2, PR-CZ 2.2 |
| CA EET API (obnova certifikátu) | v API jsou uvedeny `https://ca.test.caeet.gov.cz/api` („Testovací“) a `https://ca.zkus.caeet.gov.cz/api` („Zkušební“). Vztah k PG není popsán, viz bod 6. | `https://ca.caeet.gov.cz/api` | API `servers` |
| CRL | nevydává se, „CA EET není pro Playground v provozu“ | `https://ca.caeet.gov.cz/crldp/rcaeet.crl` (root), `https://ca.caeet.gov.cz/crldp/subca_2026.crl` (SubCA) | PG-CZ 3.1.4, PR-CZ 3.1.3 |
| TLS certifikát serveru | DigiCert, typ EV | DigiCert, typ EV, pro doménu trzbyeet.gov.cz; může se kdykoli změnit | PG-CZ 3.2, PR-CZ 3.2 |
| Podpis potvrzovacích zpráv | I.CA Public CA/RSA 06/2022 → `CN=NEOSTRE - playground prostredi EET`, O=GFŘ | I.CA Public CA/RSA 06/2022 → `CN=Spolecne technicke zarizeni spravce dane EET`, SERIALNUMBER=ICA - 1275857, O=GFŘ | PG-CZ 3.3, PR-CZ 3.3 |
| Provozní doba / dostupnost | provoz 24x7, „dostupnost 8x5“, roční dostupnost 99,5 % | 24x7, roční dostupnost 99,99 %, kritická závada vyřešena do 4 h | PG-CZ 4.1, PR-CZ 4.1 |
| Servisní okno | zpravidla každý čtvrtek 20:00–6:00 | zpravidla každý čtvrtek 20:00–6:00 | PG-CZ 4.1, PR-CZ 4.1 |
| Minimální datum přijetí tržby | 1. 7. 2026 00:00 | 1. 1. 2027 0:00; přechodný režim od 1. 11. 2026 | PG-CZ 4.1, PR-CZ 4.1, ROZH 2.2.4 |
| Platnost POK | POK z PG **není** platný potvrzovací kód (končí na „-ff“, odpověď má `test="true"`) | platný | PG-CZ 1.1, ROZH 2.2.2 |
| Podpora | epodpora@fs.gov.cz, formulář na eet.gov.cz | totéž | PG-CZ 4.2, PR-CZ 4.2 |

### 1.2 Síť, TLS, DNS
- Komunikace musí běžet přes HTTPS. Klient se na úrovni TLS **neautentizuje certifikátem**, pokladní certifikát slouží jen k podpisu XML. Podporováno je TLS 1.2 a vyšší. (PG-CZ 3.2, PR-CZ 3.2, ROZH 2.3.1)
- Povinně se používá HTTP/1.1. (ROZH 2.3.2)
- Klient musí kontrolovat platnost TLS certifikátu serveru, důvěryhodnost vydavatele a shodu jména s hostem. (ROZH 5.1)
- Produkce: FS doporučuje při navázání spojení kontrolovat atributy TLS certifikátu, tedy důvěryhodnou CA, typ EV a produkční doménu EET. Konkrétní certifikát se může kdykoli změnit. (PR-CZ 3.2) **[naše]** Proto nepinovat leaf certifikát ani SPKI. Android neumí EV ověřit přímo; stačí standardní ověření řetězce a hostname, případně kontrola vydavatele DigiCert.
  - **[naše]** Rozhodnuto (`19` O1 A, 12. 12. 2026): bez pinningu, bez EV kontroly (CT ani EV neověřitelné na obou platformách) a bez detekce uživatelské CA (iOS ji nerozliší, `19` kap. 4). Integritu odpovědi má dát ověření podpisu FS ve fázi 5 (brána ostrého provozu).
  - **[naše]** ALPN 12. 12. 2026 (`openssl s_client -alpn h2,http/1.1`, `curl --http2`): PG i produkce TLSv1.3, „No ALPN negotiated“, curl na PG HTTP/1.1, PG bez `Alt-Svc`; produkce na GET neodpověděla, její `Alt-Svc` neověřen. Server `CertificateRequest` neposílá. Zopakovat před ostrým provozem.
  - **[naše]** Revokaci TLS certifikátu serveru Android nekontroluje, iOS jen částečně.
- **DNS:** Produkce využívá DNS balancování a DNS vrací několik IP adres. Pokladna musí používat DNS jméno, respektovat TTL a u každého nového spojení znovu dotazovat DNS. (PR-CZ 2.1) Na PG se IP adresa během provozu změní, IP v URL se nedoporučuje. (PG-CZ 2.1)
- Produkce běží ve dvou geograficky oddělených DC SPCSS v režimu Active-Active s globálním load balancingem a globálním DNS. (PR-CZ 4.1)
- **Port:** výslovně neuveden. Ze schématu `https://` plyne 443. **[naše]**
- **IP whitelisting a omezení zdrojových IP:** zdroje nic takového neuvádějí. Rozhraní podporuje i CORS, tedy volání z prohlížeče. (ROZH 2.3.3)

### 1.3 Limity a chování při nedostupnosti
- **Velikost zprávy:** celá datová zpráva včetně SOAP obálky smí mít nejvýše **12 kB**. Jde o kritickou kontrolu. (ROZH 2.2.3 bod 5)
- Nepřidávat další WS-Security hlavičky (Timestamp, WS-Addressing) a podepisovat jen `<soap:Body>`. Jinak „by mohly být považovány za útok a odmítány“. (ROZH 5.2)
- Pokud systém EET vyhodnotí chybu jako možný kybernetický útok, **neodpoví vůbec**. (ROZH 2.2.3) **[naše]** Klient musí mít timeout a zprávu po něm zařadit do offline fronty.
- **Timeout:** v dokumentech PG/PR není uveden. Seminář uvádí „Mezní doba odezvy nejméně 2 sekundy“. Při jejím překročení, například při výpadku spojení, se zpráva musí odeslat bezodkladně po pominutí příčiny, **nejpozději do 48 hodin** od uskutečnění tržby. (SEM, snímky „Obsah evidenční povinnosti“ a „Výpadek internetového připojení 1/2“) Právní text zde neověřujeme, viz další dokumenty projektu.
- **Rate limit SOAP:** ve zdrojích neuveden.
- **Rate limit CA EET API:** existuje odpověď `429 ErrorTooManyRequests` (kód 6), ale pouze u `POST /request/renew`. Konkrétní limity uvedeny nejsou. (API)
- Kontrola času tržby je propustná, tedy POK se přesto vydá: tržba nesmí být o více než 2 h novější ani o více než 2 roky starší než čas přijetí. (ROZH 2.2.4 bod 4)
- **Trasování:** odpovědi obsahují hlavičku `X-Global-Transaction-Id`, max. 64 znaků. FS doporučuje ji logovat. (ROZH 5.4)

---

## 2. Pokladní certifikát

### 2.1 Vydavatel a hierarchie
- Certifikáty vydává **Certifikační autorita EET (CA EET)**. Autentizaci poplatníka zajišťuje portál MOJE daně (DIS+). (CP s. 3)
- Hierarchie má tři úrovně: kořenový certifikát → mezilehlý certifikát → pokladní certifikát. (CP s. 3, PR-CZ 3.1.1)

| Certifikát | Algoritmus | Platnost | Zdroj |
|---|---|---|---|
| Root CA „EETv2 NCA Root CA RSA MM/RRRR“ | RSA 4096, sha256WithRSAEncryption | 10 let | CP s. 5–6, PR-CZ 3.1.1 |
| SubCA „EETv2 NCA SubCA RSA MM/RRRR“ | RSA 2048 | 4 roky | CP s. 6, PR-CZ 3.1.1 |
| Pokladní certifikát | RSA 2048, sha256WithRSAEncryption | **366 dní** (notAfter = notBefore + 366 d) | CP s. 4, 6 |

Issuer a subject obou CA: `O=Správa státních služeb vytvářejících důvěru, organizationIdentifier=NTRCZ-19122063, C=CZ`. (CP s. 5, PG-CZ 3.1.2–3.1.3)

**Skutečné CA certifikáty (OSSL).** Všechny soubory jsou ve formátu PEM. Playgroundové `.crt` v `eet.gov.cz/` a v `rozbalene/CAEET_Playground_2026_v1/` jsou bajtově shodné.

| Soubor | Subject CN | Issuer CN | Platnost (UTC) | Klíč | SHA-256 otisk |
|---|---|---|---|---|---|
| `ca_eet-root_prod.pem` | EETv2 NCA Root CA RSA 09/2026 | (self-signed) | 2026-09-30 → 2036-09-30 | RSA 4096, sha256RSA, serial 03 | `63:95:54:D8:…:11:19:7A:2F` |
| `ca_eet-sub_prod.pem` | EETv2 NCA SubCA RSA 10/2026 | EETv2 NCA Root CA RSA 09/2026 | 2026-10-05 → 2030-10-06 | RSA 2048, serial 1F | `9F:54:D1:FE:…:BC:88:4A:E0` |
| `ca_eet-root_cert-playground.crt` | playground EETv2 NCA **RootCA** RSA 05/2026 | (self-signed) | 2026-05-05 → 2036-05-02 | RSA 4096 | `61:C1:E3:C7:…:7C:60:46:19` |
| `ca_eet-sub_cert-playground.crt` | playground EETv2 NCA SubCA RSA 05/2026 | playground … RootCA RSA 05/2026 | 2026-05-05 → 2030-05-04 | RSA 2048 | `46:4F:FC:1F:…:D6:06:27:CA` |

Všechny CA certifikáty mají `basicConstraints CA:TRUE (critical)`, `keyUsage keyCertSign, cRLSign (critical)` a politiku `anyPolicy`. Rozšíření CDP ani AIA nemají. (OSSL)

**Plné otisky pro kontrolu prostředí certifikátu při importu** (`16` kap. 5.10, N-4). SHA-256 z DER (ověřeno 12. 12. 2026 dvakrát nezávisle: `openssl x509 -noout -fingerprint -sha256` a `shasum -a 256` dekódovaného DER). Pokladní certifikát má AKI = SKI své SubCA, SubCA má AKI = SKI rootu. Do kódu se otisky přepíšou jako konstanty (zdrojem jsou veřejné soubory z eet.gov.cz; soubory z `docs/zdroje/` do gitu nepatří).

| Prostředí | Certifikát | SHA-256 otisk (DER) | SKI |
|---|---|---|---|
| produkce | Root CA RSA 09/2026 | `63:95:54:D8:78:15:D6:89:3E:CA:44:19:EC:25:E8:C9:19:98:4A:3D:89:E9:2F:14:4C:EC:AE:B6:11:19:7A:2F` | `4F:C5:07:C8:11:E6:03:15:3F:B9:04:A7:35:D6:C2:F8:7F:DB:92:BA` |
| produkce | SubCA RSA 10/2026 | `9F:54:D1:FE:6D:F6:86:9D:35:65:E1:5B:86:C4:EB:2D:9B:93:B5:58:42:0E:A1:A0:46:F1:BC:85:BC:88:4A:E0` | `4A:FE:CC:D2:3B:39:40:2C:91:75:63:DF:11:11:BC:96:E9:15:6B:64` |
| playground | RootCA RSA 05/2026 | `61:C1:E3:C7:22:9E:9D:32:89:F5:6D:52:93:DB:2D:79:09:B8:49:FF:CE:87:1B:5E:A0:1C:69:0A:7C:60:46:19` | `27:62:6C:8F:48:9D:EF:37:F8:DE:84:13:87:E8:E5:28:0B:46:E5:41` |
| playground | SubCA RSA 05/2026 | `46:4F:FC:1F:C4:81:0C:AE:F3:79:31:0C:85:7B:16:3B:E1:CA:32:88:EB:BE:3A:5D:E3:41:3E:24:D6:06:27:CA` | `9E:C2:3A:59:40:F8:DA:08:6D:AD:33:6B:45:1E:7B:62:48:49:51:77` |

**[naše]** Kontrola prostředí se opírá primárně o vydavatele (issuer + AKI pokladního certifikátu proti SubCA z řetězce v `.p12`, otisk rootu nebo SubCA proti této tabulce), OID politiky je jen doplňkový znak. Při výměně CA (nový root nebo SubCA) je potřeba tabulku i konstanty v kódu doplnit, jinak import nového certifikátu skončí varováním nebo odmítnutím.

### 2.2 Profil pokladního certifikátu
(CP s. 4–5, PR-CZ 3.1.2, PG-CZ 3.1.5)
- `subject`: **CN = EIČ poplatníka** (resp. DIČ/RČ/VČP). Je to jediný povinný identifikátor. Dále `description` = volitelná poznámka poplatníka (max. 64 znaků, UTF-8, neověřuje se) a `C=CZ`.
- `keyUsage` (kritické): `digitalSignature, nonRepudiation`.
- `certificatePolicies`: produkce `1.2.203.19122063.10.1.102.x.y`, kde x.y je verze politiky. Playground `1.2.203.19122063.10.2.102.0.1` s userNotice „Toto je cert pouze pro testování EET2“.
  **[naše]** Prefix `1.2.203.19122063.10.1.102.` je u skutečného produkčního certifikátu **nepřímo potvrzený** (19. 12. 2026, `39` kap. 8): import v PRODUKCI proběhl bez varování `OID_NEZNAME`. Přesné hodnoty x.y zapsané nejsou (`16` kap. 13 O8). U produkčního vydavatele s neznámým OID aplikace u produkčního vydavatele s neznámým OID jen varuje a chce výslovné potvrzení. Seminář uvádí pro playground `…10.4.102.*` (P s.45, `03` kap. 4.2); oba tvary se v PG akceptují.
- Rozšíření dále obsahují `subjectKeyIdentifier` a `authorityKeyIdentifier`. **Distribuční body CRL v certifikátu nejsou.** (CP s. 3)
- Certifikáty téhož poplatníka se liší jen sériovým číslem a poznámkou. Více certifikátů může mít stejný subject. (CP s. 4)

### 2.3 Vazba na DIČ, evidenční jednotku a pokladnu
- Certifikát je vázán **jen na EIČ poplatníka**. Na evidenční jednotku ani na pokladnu vázán není a v profilu pro ně žádný atribut neexistuje. (CP s. 4, PR-CZ 3.1.2)
- Počet certifikátů není omezen, protože limit byl odstraněn ve verzi 1.1 PR. Počet certifikátů a jejich přiřazení k pokladnám je zcela v kompetenci poplatníka. Všechny platné certifikáty jednoho poplatníka jsou rovnocenné. (CP s. 4, PR-CZ 3.1 a historie změn) Seminář výslovně uvádí: „Jeden certifikát lze použít pro jedno nebo více pokladních zařízení.“ (SEM, „Certifikační autorita EET 1/2“)
- EIČ v `<Data eic_popl>` se má shodovat s CN certifikátu. Neshoda je ale jen **propustná** chyba, tedy POK se vydá s varováním. Pokud se poplatníkovi změnilo EIČ, smí podepisovat původním certifikátem, dokud nedostane nový. (ROZH 2.2.4 bod 1, 3.3.3.5)
- `id_jednotky` (číslo evidenční jednotky přidělené v DIS+) a `id_pokl` se uvádějí v datové zprávě, ne v certifikátu. (ROZH 3.3.3.8–3.3.3.9)

### 2.4 Získání (vydání)
(CP s. 6, NAP s. 3–9, ZAD s. 3–4)
1. Poplatník se přihlásí do **DIS+ na portálu MOJE daně** (https://mojedane.gov.cz/pmd/home/prihlaseni-do-dis) a v části EVIDENCE TRŽEB přejde do **Obslužného portálu EET**, aplikace „Správa pokladních certifikátů EET“. Jiná cesta neexistuje. Identitu i EIČ převezme CA EET z DIS+.
2. Klikne na „Vytvořit nový certifikát“ a vyplní volitelný **e-mail pro notifikace** (o blížící se expiraci a o připravenosti ke stažení) a volitelné **„Označení certifikátu“** (max. 64 znaků, uloží se do `description`). E-mail **nelze doplnit dodatečně**. (NAP s. 5–6)
3. **Pár klíčů RSA 2048 generuje CA EET na své straně.** Pokladna ani prohlížeč CSR nevytváří. (CP s. 3, 6, ZAD s. 4)
4. Vydání obvykle trvá do 30 s. Pokud trvá déle, žádost čeká ve frontě (stav „Připravuje se“) a poplatník dostane e-mail. (NAP s. 6–7)
5. Poplatník si stáhne `.p12` a **heslo zobrazené v portálu**, potom potvrdí převzetí. Soubor je ke stažení, dokud převzetí nepotvrdí, **nejdéle však 30 dní** od vydání. Potom se z CA smaže. (NAP s. 8–9, ZAD s. 4)
6. Vydání je bezplatné. (CP s. 6)

Stavy v portálu: Připravuje se, Ke stažení, K dokončení, Platný, Expirovaný, Zneplatněný. (NAP s. 11)

### 2.5 Formát souboru `.p12`
- PKCS#12 obsahuje pokladní certifikát, privátní klíč a certifikáty z cesty (root + SubCA). (ZAD s. 4, 8)
- **Heslo má 8 znaků** a obsahuje velká a malá písmena a číslice, v API `^[A-Za-z0-9]{8}$`. (ZAD s. 8, API `Pkcs12DTO.password`, PG-CZ 3.1.6)
- Jde o **legacy formát** kvůli zpětné kompatibilitě. Klíč je šifrován **3DES-CBC**. Pod OpenSSL 3 načtení selže bez legacy provideru. (ZAD s. 8)
- Ověřeno nad testovacími `.p12` (OSSL): MAC SHA-1 (2048 iterací), certifikáty šifrované **`pbeWithSHA1And40BitRC2-CBC`**, klíč `pbeWithSHA1And3-KeyTripleDES-CBC` (2048 iterací). Soubor obsahuje 3 certifikáty, pouze `localKeyID` a žádný `friendlyName`. Bez `-legacy` OpenSSL 3 končí chybou `unsupported RC2-40-CBC`.

### 2.6 Zneplatnění (revokace)
- Provádí se **pouze ručně v Obslužném portálu**, nevratně a okamžitě. API pro revokaci neexistuje. (CP s. 7, NAP s. 11–12, API neobsahuje žádný revoke endpoint)
- CRL se vydává každých 8 h a navíc do 1 minuty po každém zneplatnění. Platnost CRL SubCA je 24 h, CRL root je platné 365 dní a vydává se každých 180 dní. Na CRL zůstávají certifikáty, které vypršely později než 3 dny před vydáním CRL. **OCSP není k dispozici.** (CP s. 7, PR-CZ 3.1.3)
- Server ověřuje platnost certifikátu „včetně kontroly CRL, které jsou aktuálně technickému zařízení dostupné“. Jde o kritickou kontrolu. (ROZH 2.2.3 bod 3b)
- V API má `CertificateDTO.state` hodnoty `VALID | EXPIRED | REVOKED | ON_CRL`. Pro REVOKED a ON_CRL obsahuje také `revocationTime`. (API)

### 2.7 Obnova – princip
- Obnovu lze provést **ručně**, vydáním nového certifikátu v portálu, nebo **automaticky z pokladny přes API CA EET**. (ZAD s. 3–4)
- Žádost se podepisuje privátním klíčem **platného** obnovovaného certifikátu. Nový certifikát dostane **nový klíčový pár**, který opět generuje CA. Obsah položek se převezme z původního certifikátu. Expirovaný nebo zneplatněný certifikát obnovit nelze. (CP s. 6)
- Obnova musí proběhnout před koncem platnosti. **FS doporučuje 2–3 týdny předem.** (ZAD s. 5) Doporučení platí pro **automatizovanou** obnovu; u ruční výměny je stejný předstih naše doporučení (`49`).

---

## 3. Automatizovaná obnova přes API (`caeetapi_jwt.yml`)

### 3.1 Base URL
`https://ca.caeet.gov.cz/api` (produkce), `https://ca.zkus.caeet.gov.cz/api` (zkušební), `https://ca.test.caeet.gov.cz/api` (testovací). (API `servers`) ZAD s. 5 uvádí: „URL pro přístup k API jsou součástí definice API.“

### 3.2 Autentizace – JWT RS256 (JWS Compact)
Token se posílá v hlavičce `Authorization: Bearer <token>`. (ZAD s. 5, API `securitySchemes.bearerJwtRs256`)

- **JOSE header:** `alg: "RS256"` (povinné), `typ: "JWT"` (doporučené, nepovinné), `x5t#S256: base64url(SHA-256(DER(X.509 certifikát)))`. Hodnota je otisk **obnovovaného pokladního certifikátu** a server podle ní vyhledá certifikát v databázi. `x5c` se nepoužívá.
- **Podpis:** RS256, tedy RSASSA-PKCS1-v1_5 se SHA-256, **privátním klíčem obnovovaného pokladního certifikátu**. Je to tentýž klíč, kterým se podepisují SOAP zprávy. (ZAD s. 5–6, API)
- **Payload:** ZAD s. 5 požaduje povinné `exp` a `iat` (NumericDate), `exp > iat` a `exp − iat ≤ 5 min`. API (YAML) naopak uvádí „minimální podporovaný payload je {}“. **Rozpor, viz bod 6.** **[naše]** Vždy posílat `{"iat":now,"exp":now+240}`, což vyhovuje oběma variantám.
- U všech JWT volání musí být podpisový certifikát platný. (API, popisy endpointů)

**[naše] Pseudokód:**
```
header  = {"alg":"RS256","typ":"JWT","x5t#S256": b64url(sha256(cert.getEncoded()))}
payload = {"iat": now, "exp": now + 240}
signing_input = b64url(json(header)) + "." + b64url(json(payload))
jwt = signing_input + "." + b64url(RSA_PKCS1v15_SHA256_sign(privKey, signing_input))
```

### 3.3 Endpointy
| Metoda a cesta | Účel | Úspěch | Chyby | Pozn. |
|---|---|---|---|---|
| `POST /request/renew` | podá žádost o „následný certifikát“ | `201` `RequestResDTO {reqId: uuid}` | 400, 401, **429**, 500 | **nemá request body**, CSR se neposílá |
| `GET /request/{reqId}/status` | vrátí stav žádosti | `200` `RequestStatusDTO` (oneOf podle `state`) + hlavička `Retry-After` (jen při INPROCESS) | 400, 401, 404, 500 | — |
| `POST /request/{reqId}/claim-download` | stáhne PKCS#12 a heslo | `200` `Pkcs12DTO` + `Cache-Control: no-store…`, `Pragma: no-cache`, `Expires: 0` | 400, 401, 404, **409**, 500 | jen ve stavu ISSUED nebo DELIVERING |
| `POST /request/{reqId}/ack-download` | potvrdí převzetí, server smaže p12 i heslo | `204` | 400, 401, 404, 409, 500 | jen ve stavu DELIVERING |
| `GET /request/not-finished` | vrátí neukončené žádosti pro EIČ | `200` `ReqIdListDTO {count, data:[uuid]}` | 401, 500 | stavy INPROCESS, ISSUED, DELIVERING |

Endpointy status, claim-download, ack-download a not-finished umí také UI režim (session cookie a CSRF). Pro pokladnu je relevantní jen JWT. (API)

### 3.4 Stavy žádosti
`INPROCESS` (obsahuje `pollAfterSeconds` ≥ 1) → `ISSUED` → po prvním claim-download `DELIVERING` → po ack-download `FINISHED`. Alternativou je `REJECTED` s `rejectedReason` (příklad: „Selhání kontroly parametrů žádosti“). Data ke stažení server drží **max. 30 dní od vydání**. Pokud do té doby nedojde ke stažení nebo potvrzení, server je smaže a workflow skončí. (API, ZAD s. 6–7)

### 3.5 Klíčová schémata (výňatek z YAML)
```yaml
Pkcs12DTO:
  required: [pkcs12, password, certificate]
  properties:
    pkcs12:   { type: string, format: byte, description: PKCS#12 v base64 }
    password: { type: string, pattern: '^[A-Za-z0-9]{8}$' }
    certificate: { $ref: CertificateDTO }
CertificateDTO:
  required: [sn, validFrom, validTo, state]
  properties:
    sn:        { type: string, pattern: '^\d+$' }        # sériové číslo dekadicky
    validFrom: { type: string, format: date-time }       # příklad "2026-01-04 11:13:33+00:00"
    validTo:   { type: string, format: date-time }
    state:     { enum: [VALID, EXPIRED, REVOKED, ON_CRL] }
    revocationTime: { format: date-time }                # jen REVOKED / ON_CRL
    description: { type: string }
    email:     { type: string, format: email }
RequestInProcessDTO: { reqId, state: INPROCESS, pollAfterSeconds: int>=1 }
RequestRejectedDTO:  { reqId, state: REJECTED, rejectedReason: string }
ErrorDTO: { code: int, message: string, additionalInfo?: string }
# kódy: 1=400 ErrInvalidInput, 2=401 Unauthorized, 4=404 NotFound,
#       5=409 Conflict, 6=429 TooManyRequests, 99=500 Internal
```
Poznámka: příklad `validFrom` v YAML používá mezeru místo `T`, takže neodpovídá RFC 3339. **[naše]** Parser data musí být tolerantní.

### 3.6 Sekvence (ZAD s. 7) a naše robustní varianta
Oficiální postup: `POST /request/renew` → opakovaně `GET …/status` podle `pollAfterSeconds` nebo `Retry-After`, dokud je stav INPROCESS → při ISSUED `POST …/claim-download` → po uložení p12 a hesla `POST …/ack-download`.

**[naše] Implementace s ohledem na offline provoz** – **nerealizuje se** (autor 22. 12. 2026, `49`); popis API a sekvence zůstává jako podklad:
1. Plánovač (WorkManager, podmínka síť) spustí obnovu **21 dní** před `notAfter`, při neúspěchu denně opakuje. Uživatele varuje od T−14 dní a důrazně od T−3 dní.
2. Nejdřív zavolá `GET /request/not-finished`. Pokud existuje rozpracovaná žádost, pokračuje v ní a nezakládá novou. `reqId` si ukládá perzistentně **před** dalším krokem.
3. Zavolá `renew`, pak polluje `status`. Při 429 nebo 5xx použije exponenciální backoff. Při 401 je pravděpodobně problém s časem zařízení, s certifikátem nebo jeho revokací.
4. `claim-download`. Výsledek se nesmí logovat ani cachovat (FS to výslovně uvádí: ZAD s. 6, API).
5. Lokálně otevře p12, ověří, že CN odpovídá EIČ a že řetězec vede na root CA EET, importuje klíč do Android Keystore pod novým aliasem a ověří test podpisem.
6. Teprve potom zavolá `ack-download`. Pokud ack selže, stav zůstane DELIVERING a claim lze opakovat až 30 dní.
7. Aktivní certifikát přepne atomicky. Starý alias ponechá, dokud nevyprší, protože by se ještě mohl hodit.

---

## 4. Instalace a ukládání klíče

### 4.1 Co uvádí FS
- Postupy v INST jsou jen „modelové“. Je třeba postupovat podle dodavatele pokladny. (INST s. 3, NAP s. 3)
- **Android (INST s. 13):** otevřít `.p12` → zadat heslo → zvolit typ „**Certifikát pro VPN a aplikaci**“ → pojmenovat. Tím se certifikát uloží do **systémového úložiště přihlašovacích údajů (KeyChain)**, ne do úložiště aplikace. Nainstaluje se celá cesta.
- Postupy existují i pro Windows 11 (průvodce importem, případně dotaz na instalaci root CA), iOS (root se instaluje zvlášť a ručně se mu zapíná plná důvěra) a macOS (Klíčenka, u root „playground EETv2 NCA RootCA RSA 05/2026“ nastavit „Vždy důvěřovat“). (INST s. 4–18)
- **Ochrana klíče:** ochrana privátního klíče je **zákonnou povinností poplatníka**. `.p12` se má ukládat tam, kam má přístup jen oprávněná osoba. (INST s. 3, CP s. 4, ZAD s. 8)
- **Doporučení FS** (ZAD s. 8–9):
  - Legacy p12 nenačítat pod OpenSSL 3 globálně s legacy providerem. Legacy provider povolit cíleně a jen pro daný proces.
  - Dlouhodobě je lepší po stažení provést **import nebo převod do úložiště aplikace** (PEM nebo nově zabalený PKCS#12). Převod nemění klíčový pár a má proběhnout v důvěryhodném prostředí.
  - Preferovaná varianta je **vault nebo secret management**, nejlépe takový, kde privátní klíč úložiště neopouští a podpis probíhá uvnitř. Pokud to knihovna pro XML podpis neumí, načítat klíč dočasně, s minimálními oprávněními a bez nešifrované kopie na disku.
  - Privátní klíč nepředávat mimo systém provozovatele, neukládat ho nešifrovaně a dočasné soubory bezpečně likvidovat.

### 4.2 [naše] Android
- **Cíl:** po importu nesmí klíč existovat jinde než v `AndroidKeyStore`, nejlépe hardwarově chráněném v TEE nebo StrongBox. Tomu odpovídá doporučení FS „klíč neopouští vault“.
- **Import:**
  1. Načíst p12 přes `KeyStore.getInstance("PKCS12")` v paměti, ze SAF `InputStream` nebo z `Pkcs12DTO.pkcs12`.
  2. Vzít `PrivateKey` a řetězec certifikátů.
  3. Uložit `KeyStore.getInstance("AndroidKeyStore").setEntry(alias, PrivateKeyEntry(key, chain), KeyProtection.Builder(PURPOSE_SIGN).setDigests(DIGEST_SHA256).setSignaturePaddings(SIGNATURE_PADDING_RSA_PKCS1).build())`.
  4. Vynulovat pole s heslem a bajty p12.
  5. Původní soubor neukládat. Případně nabídnout export zálohy, ale jen jako původní p12 a se souhlasem uživatele.
- Stejný klíč pokryje XML-DSig `rsa-sha256` (ROZH 5.2) i JWT RS256, protože obojí je RSA PKCS#1 v1.5 se SHA-256.
- **Kompatibilita legacy p12:** soubor používá RC2-40 a 3DES (viz 2.5). Na **minimální podporované verzi Androidu je nutné ověřit**, že systémový PKCS12 KeyStore takový soubor otevře. Pokud ne, přibalit Bouncy Castle (`bcprov`/`bcpkix`) jen pro parsování. Ověřit to na testovacích p12 z PG.
- **KeyChain varianta** (instalace podle FS INST s. 13): aplikace by klíč získala přes `KeyChain.choosePrivateKeyAlias`, což vyžaduje interakci uživatele. Automatickou obnovu přes API by ale stejně musela importovat do vlastního úložiště. **Doporučujeme jako primární import přímo do aplikace (SAF picker na .p12 + heslo). KeyChain podporovat jen volitelně.**
- **Ochrana:**
  - `setUserAuthenticationRequired` **nepoužívat** pro každý podpis. Stánek podepisuje často a obnova i offline dosílání běží na pozadí. Místo toho chránit aplikaci PINem nebo biometrií na úrovni UI.
  - Zakázat zálohování: `android:allowBackup="false"` nebo vyloučit DB s frontou a nastavení v `dataExtractionRules`. Klíče z AndroidKeyStore se do záloh stejně nedostanou.
  - Do logů nezapisovat heslo, p12, JWT ani tělo `Pkcs12DTO`.
- **Offline fronta a platnost certifikátu:** certifikát musí být platný **v okamžiku zpracování zprávy na serveru**. Pokud certifikát použitý v době tržby už neplatí, podepíše se zpráva aktuálně platným certifikátem. (ROZH 5.2, 3.3) **Proto podepisovat až při odeslání**, případně při každém pokusu podepsat znovu. Zprávy ve frontě tedy neukládat jako finální podepsaný SOAP.
- **Čas zařízení:** JWT `exp − iat ≤ 5 min` (ZAD s. 5). Při velkém posunu hodin na zařízení může `renew` selhat s 401. Před obnovou čas porovnat například s HTTP hlavičkou `Date` a uživatele upozornit.
- **Více zařízení:** jeden p12 může běžet na více pokladnách (SEM). Při automatické obnově na jednom zařízení ale vznikne nový klíč, který ostatní zařízení nemají. **Doporučení: jeden certifikát na jedno zařízení.**
- **Důvěra v CA:** pro odesílání tržeb není CA EET v trust store potřeba, protože TLS používá DigiCert. Root a SubCA CA EET slouží jen k lokální validaci importovaného p12. Přibalit `ca_eet-root_prod.pem` (případně playgroundový root jen v debug buildu) a pinovat SHA-256 otisk rootu z tabulky v 2.1.
- **Podpis potvrzovacích zpráv:** potvrzovací zprávy podepisuje GFŘ certifikátem od I.CA (PR-CZ 3.3). Pro jejich ověření je potřeba řetězec I.CA, který FS odkazuje na https://www.ica.cz/korenove-certifikaty, s uvedenými SN 100000002 a 100001063.

### 4.3 Testovací materiál pro playground
Adresář `zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1/` (rozbalený `eet.gov.cz/CAEET_Playground_2026_v1.zip`) obsahuje:

| Soubor | Obsah (OSSL) |
|---|---|
| `CA_EET-Playground-CZ8551015704.p12` | CN=CZ8551015704, description „fyzicka osoba“ (RČ), serial …A6AE |
| `CA_EET-Playground-CZ00000019.p12` | CN=CZ00000019, description „pravnicka osoba“ (IČ), serial …A6AC |
| `CA_EET-Playground-CZ683555118.p12` | CN=CZ683555118, description „cislo platce“ (VČP), serial …A6AD |
| `ca_eet-root_cert-playground.crt`, `ca_eet-sub_cert-playground.crt` | root a SubCA PG (PEM) |
| `password_pokladni_cert_playground.txt` | společné heslo ke všem třem p12, **nevypisujeme ho** |

Všechny tři certifikáty: issuer „playground EETv2 NCA SubCA RSA 05/2026“, RSA 2048, sha256WithRSA, KU `digitalSignature, nonRepudiation` (critical), politika `1.2.203.19122063.10.2.102.0.1`. **Platnost od 13. 5. 2026 do 14. 5. 2027.** Certifikáty jsou sdílené pro všechny testující subjekty a EIČ jsou vyhrazená jen pro PG. (PG-CZ 2.4, 3.1.6–3.1.8, OSSL)

---

## 5. Import evidenčních jednotek

- Podle § 15 ZoET (zák. č. 180/2026 Sb.) musí poplatník **před získáním certifikátu** oznámit přes DIS+ údaje o všech svých evidenčních jednotkách, pokud alespoň v jedné z nich uskutečňuje evidované tržby. CSV import je **hromadná alternativa** k ručnímu zadání v DIS+. (IMP s. 1)
- Formát CSV:
  - oddělovač `;`, jeden řádek odpovídá jedné jednotce;
  - max. 500 řádků, 5000 znaků na řádek a 5 MB;
  - kódování UTF-8, ISO-8859-2 nebo Windows-1250;
  - 16 sloupců, z nichž prvních 7 je povinných;
  - nepovinný první řádek se záhlavím se ignoruje. (IMP s. 1)
- Sloupce:
  1. název
  2. **druh** `S|M|A|I|D|P`: S pevná provozovna, **M mobilní provozovna**, A automat, I web nebo aplikace, D dopravní prostředek, P poplatník
  3. CZ-NACE (číslice, povinné)
  4. upřesnění činnosti
  5. příznak evidovaných tržeb 0/1
  6. příznak nepřímého zastoupení 0/1
  7. kód adresního místa RÚIAN (preferovaný pro S, A, P)
  8–13. adresa: ulice, č.p./č.e., č.o., obec, část obce, PSČ
  14. lokalizace volným textem (povinná pro M, I a D, pro A bez adresy)
  15–16. druh dopravního prostředku a jeho upřesnění (jen D)

  (IMP s. 1–4)
- **Význam pro pokladnu:**
  - Import samotný pokladnu **nezajímá**. Provádí ho poplatník v DIS+ a pokladna ani CA EET API s ním nepracují. (IMP s. 1)
  - Pokladnu zajímá výsledek: DIS+ přidělí **číslo evidenční jednotky**, které se posílá v `id_jednotky` (1–999 999 999). Má obvykle alespoň 2 číslice a poslední číslice bývá 1–4. Nesoulad formátu je jen propustná kontrola. (ROZH 3.3.3.8, 2.2.4 bod 5)
  - **[naše]** Aplikace má při nastavení vyžadovat `id_jednotky` a validovat ho regexem `^[1-9][0-9]{0,8}$`. Stánek bude typicky druh **M** (mobilní provozovna), případně S, pokud jde o stálé místo. To ale určuje poplatník v DIS+.
  - **[naše]** V onboardingu uvést pořadí kroků: (1) oznámit evidenční jednotky v DIS+, (2) vydat certifikát, (3) importovat ho do aplikace a zadat `id_jednotky`.
  - Generátor CSV v aplikaci nedává smysl, protože jde o jednu nebo několik jednotek a ty lze zadat ručně v DIS+.

---

## 6. Otevřené otázky a nejasnosti k ověření

### 6.1 Rozpory mezi zdroji
1. **JWT payload:** ZAD s. 5 vyžaduje `exp` a `iat` s rozdílem nejvýše 5 min, API YAML uvádí minimální payload `{}`. Platí přísnější varianta. Ověřit, jakou toleranci posunu hodin má server.
2. **OID politiky na playgroundu:** PG-CZ 3.1.5 uvádí `1.2.203.19122063.10.2.102.0.1`, což odpovídá skutečným certifikátům. PG-EN 3.1.5 uvádí `1.3.6.1.4.1.23624.10.1.71.1.1`, tedy OID I.CA z kap. 3.3. **Chyba v EN verzi.**
3. **Formát CA certifikátů:** podle PG-CZ 3.1.2–3.1.3 jsou publikovány „v binárním formátu DER“, skutečné soubory jsou **PEM**. Loader musí zvládnout oba formáty.
4. **CN rootu PG:** dokument uvádí „playground EETv2 NCA **Root CA** RSA“, certifikát obsahuje „…**RootCA** RSA 05/2026“ bez mezery. Produkční root mezeru má. Nevalidovat podle CN, ale podle otisku.
5. PG-CZ 4.1 uvádí „Provozní doba PG je 24x7, dostupnost 8x5“. Co v praxi znamená „dostupnost 8x5“, tedy kdy je garantovaná podpora?
6. CP a INST mají v hlavičce „CA EET v 1.0“, ale obsahem patří k EET 2.0.
7. ZAD s. 7 obsahuje překlepy „INPROCCESS“ a „PCSK#12“. Platné jsou hodnoty z YAML (`INPROCESS`).

### 6.2 Nejasnosti
8. **Testování obnovy:** PG nemá CA EET v provozu (PG-CZ 3.1.4). Lze `ca.test` nebo `ca.zkus.caeet.gov.cz` volat s testovacími p12 z PG? Jsou tyto servery veřejně dostupné? Kde získat certifikát, na kterém lze obnovu vyzkoušet?
9. **Rate limit a opakování `renew`:** neznáme konkrétní limity u 429. Vytvoří opakovaný `renew` pro tentýž certifikát další žádost, když stávající čeká? Odpověď 409 u `renew` definovaná není. Může být jeden certifikát obnoven víckrát? Mezitím se jistíme voláním `not-finished`.
10. **Osud starého certifikátu po obnově:** zůstává platný do svého `notAfter`, nebo se zneplatní? CP to neříká.
11. **E-mail pro notifikace** se při obnově přes API zřejmě převezme z původního certifikátu (CP s. 6: „naplnění položek … přebíráno“). Ověřit.
12. **SOAP timeouty a rate limit:** v PG ani PR nejsou uvedeny. Seminář uvádí „mezní doba odezvy nejméně 2 s“ a lhůtu 48 h. Obojí ověřit v ZoET nebo prováděcím předpisu, mimo rozsah tohoto dokumentu.
13. **Rozhraní v5 a další verze:** URL „odpovídající aktuální verzi rozhraní“. Jaký bude vzor URL a jak dlouho poběží souběh verzí?
14. **Legacy p12 na Androidu:** otevře systémový PKCS12 KeyStore soubor s RC2-40 certifikátovými bagy na naší minimální API úrovni? Ověřit testem.
15. **Platnost testovacích p12 končí 14. 5. 2027.** Kdy FS vydá novou sadu?
16. **TLP:AMBER:** dokumenty PG-CZ, PG-EN a PR-EN mají označení TLP:AMBER, tedy omezené sdílení. **Pro open-source repozitář:** je třeba zjistit, zda je smíme commitovat a zda smíme přibalit testovací p12 s heslem. Do té doby je držet mimo veřejný repozitář (`zdroje/oficialni` dát do `.gitignore`) a v README odkazovat na eet.gov.cz.
17. **Význam poslední číslice `id_jednotky` (1–4):** zdroje ho nevysvětlují. Pravděpodobně kóduje druh jednotky, ale není to doložené. Proto jen validovat formát a nic z čísla neodvozovat.
18. **Kontrola EV certifikátu:** FS ji doporučuje (PR-CZ 3.2), ale Android API EV neexponuje. Stačí kontrola vydavatele DigiCert a hostname?
