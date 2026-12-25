# 26 – Výklad nejasností EET – naše rozhodnutí

Stav 14. 12. 2026, verze 1.

**Účel:** Veřejné podklady FS v několika bodech mlčí nebo si odporují. Autor rozhodl, že **dotaz na FS se neposílá**, pokud si věc umíme rozhodnout sami (14. 12. 2026). Tento dokument proto ke každému bodu zaznamenává:

- kontext a zdroj;
- nejasnost;
- naše rozhodnutí;
- riziko, pokud by FS věc vykládala jinak;
- dopad na kód.

D1 (náprava odmítnuté tržby) autor rozhodl 20. 12. 2026: oprava se nestaví (`46` kap. 0.2); kdyby se stavěla, platí varianta (a). D10 ověříme sami, D11 dořeší návrh fáze 5; D9 je uzavřené (automatická obnova se nedělá, autor 22. 12. 2026).

Nahrazuje seznam „Dotazy na FS“ (`16` kap. 15) a sloupec „Pracovní řešení“ v `00` (Rozpory a nejasnosti). Mapování je v kap. 3.

## Zdroje

Všechny jsou ke stažení na https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni (ověřeno 14. 12. 2026), zákon v e-Sbírce.

| Zkratka | Dokument | Verze |
|---|---|---|
| **ROZH** | Formát a struktura údajů o evidované tržbě a popis datového rozhraní | 1.2, 25. 8. 2026 |
| **PP** | Popis položek datové zprávy s příklady jejich vyplnění | 1.0, 5. 10. 2026 |
| **SEM** | Prezentace ze semináře pro vývojáře 23. 6. 2026 (číslo snímku = strana PDF) | aktualizováno 31. 7. 2026 |
| **CP** | Certifikační politika CA EET (veřejný souhrn) | 1.0 |
| **ZAD** | Postupy získání pokladního certifikátu (`CAEET_postupy_zadost_certifikat_v2.pdf`) | v2 (22. 6. 2026 podle webu) |
| **API** | OpenAPI „CAEET API – JWT Token“ (`caeetapi_jwt.zip`) | 1.0.0 |
| **ZoET** | zákon č. 180/2026 Sb., o evidenci tržeb (https://e-sbirka.gov.cz/sb/2026/180) | znění od 8. 10. 2026 |

---

## 1. Přehled

| # | Bod | Stav | Kde se projeví |
|---|---|---|---|
| D1 | Náprava tržby odmítnuté kritickou chybou 2/3/6/7 | **rozhodnuto 20. 12. 2026:** oprava se nestaví (`46` kap. 0.2); kdyby se stavěla, varianta (a) | R17, schéma, UI fáze 4 |
| D2 | Chyba 4 a nepoužitelný certifikát | rozhodnuto (beze změny R17, R27) | blokace, upozornění |
| D3 | SOAP Fault, chyba 8, chybějící odpověď | rozhodnuto (beze změny R20, R28) | klasifikace |
| D4 | Opakované zaslání: UUID a POK u duplicity | rozhodnuto (nové UUID) | – |
| D5 | Okamžik tržby u okamžité QR platby | rozhodnuto („Zaplaceno“) | tok prodeje PR 5 |
| D6 | Mezery a nová řada v pořadovém čísle | rozhodnuto (nespojitá řada s auditem) | PR 5 |
| D7 | `prvni_zaslani` po pokusu, který neopustil zařízení | rozhodnuto (R24) | PR 6 (O9) |
| D8 | Minimální datum tržby v produkci | rozhodnuto (1. 1. 2027 0:00) | onboarding |
| D9 | Obnova certifikátu přes API CA EET | **uzavřeno: automatická obnova se nedělá** (autor 22. 12. 2026, `49`) | – |
| D10 | HTTP/2 | **ověříme sami** (S9, ALPN před ostrým provozem) | fáze 6 |
| D11 | Certifikát pro podpis odpovědí, kontrola TLS EV | rozhodnuto (bez pinningu, O = GFŘ); CN rozhodne návrh fáze 5 | fáze 5 |

---

## 2. Body

### D1 – Náprava tržby odmítnuté kritickou chybou (2, 3, 6, 7) – **rozhodnuto, oprava se nestaví**

> **Rozhodnutí (autor 20. 12. 2026):** oprava se nestaví, chybné EIČ se předchází (EIČ s chybným kontrolním součtem nejde uložit, kromě shodného s certifikátem). Co FS skutečně odmítá: `46` kap. 0. Varianta (a) níže platí, kdyby se oprava někdy stavěla.

- **Kontext a zdroj:**
  - Když neprojde kritická kontrola, „datová zpráva o evidované tržbě nebude přijata a POK nebude vydán“ [ROZH 2.2.3]. Seznam kódů je v ROZH 3.5.4.
  - Lhůta 48 h (§ 20 ZoET) se váže na překročení mezní doby odezvy (§ 19 odst. 1: od pokusu o odeslání do přijetí potvrzovacího kódu), ne na odmítnutí.
  - SEM s. 58 („Storno a opravy“) popisuje opravu **zaevidované** tržby: storno a nová zpráva, nebo rozdílová zpráva, vždy s aktuálním datem a časem a novým UUID.
  - Párování tržeb probíhá podle šestice `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` [ROZH 4]. [náš výklad] Unikátnost samotného pořadového čísla FS nekontroluje (`16` kap. 13 O13).
- **Nejasnost:** Jak doevidovat tržbu, kterou FS nepřijal? Stejná Data u kódů 3 (schéma) a 6 (EIČ) z principu neprojdou. Postup opravy zaevidované tržby (aktuální datum a čas) se nehodí, protože u odmítnuté tržby se nic neopravuje a jen poprvé správně eviduje. Zákon pro tento případ lhůtu nestanoví.
- **Platí už teď (R17, R27, R29, `16` kap. 5.2–5.3, beze změny):**
  - Tržba je `ODMITNUTA` a dávka končí. Uživatel dostane výrazné upozornění, že tržba **není zaevidovaná**.
  - Zpět do fronty ji vrátí jen ručně, se stejnými Daty, i hromadně (R29).
  - Upozornění běží od 24 h, kritické je od 48 h (R7).
  - Blokace odesílání:
    - kód 6 zablokuje hned (`EIC`) do změny EIČ nebo zásahu;
    - 2× po sobě stejný kód 2, 3, 7 nebo Fault `Client` zablokuje (`SYSTEMOVA`) do aktualizace nebo zásahu;
    - jiný kladný kód blokaci nezakládá.
  - Prodej běží dál. Nová tržba se i při blokaci jednou pokusí odeslat a blokaci zruší jen přijetí (R27).
- **Varianty nápravy s opravenými Daty (rozhodne autor):**

| | (a) **stejné `porad_cis`**, opravená Data | (b) **nové `porad_cis`**, lokální vazba na odmítnutou |
|---|---|---|
| Princip | odmítnutá zpráva u FS neexistuje, číslo se použije poprvé „správně“ | odmítnutá tržba se uzavře jako neevidovaná, náprava je nová tržba |
| `dat_trzby` | původní (skutečný okamžik, § 16 odst. 2, § 17 odst. 1 písm. e) | původní. SEM s. 58 by u opravy vedl na aktuální čas; nehodí se, protože u nezaevidované tržby se nic neopravuje |
| `prvni_zaslani` | `false`: jde o další pokus o zaslání téže tržby (PP str. 5) | sporné: `true` = pro FS nový klíč (ROZH 4), `false` = táž ekonomická tržba |
| Číslo dokladu a VS v QR | sedí s tím, co zákazník viděl nebo zaplatil | liší se; vazbu drží jen lokální záznam |
| Logická řada | souvislá | mezera + odkaz (jako propadlé číslo, D6) |
| Riziko při jiném výkladu FS | FS by mohl chtít nové číslo. Odmítnutá zpráva ale v jeho evidenci není a párování podle šestice duplicitu nezakládá. Platí jen pro skutečné odmítnutí: nepodepsaná záporná odpověď je podvrhnutelná (B-3, `19` kap. 6), proto UX nabízí nejdřív „Zkusit znovu (stejná Data)“ | FS by mohl považovat novou tržbu za jinou tržbu a původní za neevidovanou; vysvětlení stojí jen na lokálním záznamu |

  **Schéma (obě varianty, ověřeno proti `Trzba.sq` a `Pokus.sq`):**
  - Data jsou neměnná (trigger `trzba_data_nemenna`), náprava je proto vždy **nový řádek** `trzba` s vazbou na nahrazený: `ADD COLUMN nahrazuje_trzba_id`. Nový stav `NAHRAZENA` by měnil CHECK `stav_eet`, a to po zmrazení v1 jde jen přestavbou tabulky (O11).
  - Stráž, že nahrazenou tržbu už nejde ručně vrátit do fronty (R17, R29). Jinak by čekaly dva řádky téže tržby.
  - `trzba_storno`: zakázat storno nahrazené tržby, storno vést na nápravný řádek. `trzba_vznik`: nový řádek se stejným číslem (a) jen jako náprava.
  - Jen (a): `DROP INDEX trzba_porad_cis` a částečný unikátní index nad nenahrazenými tržbami (`16` kap. 4.6).
  - Jen (a), nebo (b) s `false`: `pokus_vznik` dnes počítá `prvni_zaslani` jen z pokusů téže `trzba_id`. Musí zohlednit pokusy nahrazené tržby, a to i u pokusu při blokaci (`16` kap. 5.4).
  - Výjimka z pravidla „Data se serializují jednou a při opakování se nemění“ (CLAUDE.md): nová serializace vzniká jen u nápravného řádku, s auditem a vazbou na nahrazenou tržbu. Původní řádek zůstává beze změny.

  **Doporučení: (a).** Odmítnutá zpráva se u FS nikde neuložila, takže stejné číslo nic nepřepisuje. Číslo dokladu a VS zůstanou shodné s tím, co dostal zákazník. Řada zůstane souvislá bez dalšího vysvětlování. Jen v (a) jsou `prvni_zaslani=false` i původní `dat_trzby` konzistentní s PP str. 5 („každý další pokus o zaslání téže tržby“). Schémově jsou obě varianty podobně náročné. V obou variantách platí:
  - doslat bezodkladně po pominutí příčiny (obdobně § 20; po aktualizaci aplikace u kódů 2/3/7, po opravě EIČ u kódu 6);
  - dokud trvá, tržba se počítá do upozornění 24/48 h.
- **Riziko obecně:** Odmítnutá tržba není zaevidovaná a nemá ochranu 48 h, hrozí § 24. Snižuje ho lokální validace (XSD, velikost, kódování) před odesláním, kontrola EIČ při nastavení a testy proti playgroundu. Kódy 2, 3, 7 jsou v praxi chyba naší aplikace.
- **Dopad na kód:** rozhodnutí **před zmrazením schématu v1** (R12, kvůli O11), nejpozději před ostrým provozem (`12` fáze 6). Pak PR podle varianty:
  - schéma: `nahrazuje_trzba_id`, index, `pokus_vznik`, `trzba_storno`, `trzba_vznik`, stráž znovuzařazení;
  - `core`: služba nápravy;
  - UI fáze 4: „Opravit a odeslat“. Opravují se jen EIČ, jednotka a pokladna z nastavení, případně serializace novou verzí aplikace, nikdy částka ani čas.

### D2 – Chyba 4 a nepoužitelný certifikát

- **Kontext a zdroj:**
  - Kritická kontrola 3 ověřuje vydavatele a platnost pokladního certifikátu včetně CRL a kryptografickou správnost podpisu [ROZH 2.2.3]. Chyba 4 = „Neplatny podpis SOAP zpravy“ [ROZH 3.5.4].
  - „Certifikát poplatníka musí být platný k okamžiku zpracování datové zprávy“ [ROZH 5.2]. Podepisuje se právě element `<soap:Body>` s celou e-tržbou včetně hlavičky [ROZH 5.2]. Hlavička se při opakování mění (nové UUID a `dat_odesl`), Data ne [PP str. 33; SEM s. 57]. Podepisuje se proto až při odeslání.
  - PP str. 6 (EIČ poplatníka) počítá se zprávou zasílanou „opakovaně či se zpožděním“ za tržbu z doby původního EIČ, když už se používá nový pokladní certifikát. Podpis pozdějším certifikátem tedy FS u změny EIČ výslovně připouští.
- **Nejasnost:** Certifikát může mezi tržbou a odesláním vypršet nebo být zneplatněn. Zdroje obecně neříkají, zda lze Data podepsat novým certifikátem téhož EIČ. Neříkají ani, zda pro takovou tržbu platí § 20, a to ve dvou situacích: (i) první pokus skončil chybou 4; (ii) první pokus se kvůli chybějícímu nebo prošlému certifikátu vůbec neuskutečnil.
- **Rozhodnutí (R17, R27, beze změny):**
  - Po chybě 4 tržba zůstává `CEKA` a odesílání se zablokuje do změny certifikátu nebo zásahu (`CERTIFIKAT_ODMITNUT`). Po změně se fronta odešle při nejbližším spouštěči, stejná Data s podpisem nového certifikátu téhož poplatníka. Požadavek na PR 6: aktivace certifikátu je sama spouštěčem dávky (`16` kap. 5.8 ho zatím nevyjmenovává).
  - Bez použitelného certifikátu (chybí, nebo končí do 10 min) tržba vznikne, ale první pokus se neprovede (`CERT_NEPOUZITELNY`). UI výrazně varuje, že tržba není evidovaná včas.
  - Prodej se nezastavuje.
  - Certifikát s `platny_od` v blízké budoucnosti (Q-4b-2 A, `31` kap. 12a, `28` kap. 0.6): import ho přijme s rezervou 600 s; `CERT_NEPOUZITELNY` kvůli `platny_od` naplánuje pokus na `platny_od + 60 s`, pak se dosílá automaticky (zpoždění nejvýš ≈ 11 min při správných hodinách; s hodinami telefonu pozadu za časem FS až do jejich opravy).
- **Riziko při jiném výkladu FS:** V situaci (i) proběhl pokus, takže nastupuje opakování podobně jako při výpadku. V situaci (ii) pokus neproběhl. FS může takové tržby považovat za evidované pozdě (§ 16 odst. 1, § 24; PP str. 33: první pokus nejpozději při uskutečnění) a ochrana 48 h je sporná. Zmírnění:
  - upozornění na blížící se konec platnosti 30 a 7 dní předem (`49`; automatická obnova se nedělá, D9);
  - rezerva 10 min před koncem platnosti;
  - text varování říká, že tržba není evidovaná včas.

  Kdyby FS požadoval zastavit prodej, šlo by jen o změnu UX (blokace prodeje při `CERT_NEPOUZITELNY`), ne o změnu fronty.
- **Dopad na kód:** žádný (implementováno v návrhu `16` kap. 5.2, 5.3, 5.10; realizace PR 6).

### D3 – SOAP Fault, chyba 8, chybějící odpověď

- **Kontext a zdroj:**
  - Při podezření na kybernetický útok systém „žádnou odpověď … nedává“ [ROZH 2.2.3].
  - U chyby 2 lze reagovat i „navrácením technické chyby, např. tzv. SOAP fault, nebo dokonce ignorováním datové zprávy“ [ROZH 3.5.4, pozn. ****].
  - Chyba 8 = „Datova zprava nebyla zpracovana kvuli technicke chybe nebo chybe dat“ [ROZH 3.5.4]. SEM s. 51 ji uvádí jako „Kritická kontrola K13 (ADIS vrátil HTTP 400)“, u −1 „Neuložení do DB / bez odpovědi ADIS“.
  - SEM s. 53: „Pro chyby −1 a 8 zopakujte odeslání později …; nezahlcujte systém.“
- **Nejasnost:** Zdroje neuvádějí:
  - kdy přijde Fault místo chybové zprávy a s jakým `faultcode`;
  - zda `Client` může mít dočasnou příčinu (přetížení, politika vstupní brány);
  - zda chyba 8 „chyba dat“ projde při opakování (SEM s. 51 naznačuje trvalé odmítnutí dat, SEM s. 53 doporučuje opakovat);
  - jaký HTTP status doprovází jednotlivé odpovědi.
- **Rozhodnutí (R20, R28, `18`, beze změny):**
  - −1 (a rezervované −2…−999), 8 a Fault `Server`/`Receiver` = dočasné, tržba `CEKA`, opakovat s backoffem:
    - po −1 a Faultu `Server` globální backoff, nejméně 1 min, a konec dávky;
    - po chybě 8 backoff tržby 1 min → 1 h a pokus o další tržbu; je-li i ta −1/8, globální backoff a konec dávky (K6).
  - Fault `Client`/`Sender` a nerozpoznaný Fault = odmítnuto (D1).
  - Fault bez kódu a jiná nekritická neplatná odpověď = `CEKA` a opakovat; 2× po sobě → globální backoff (O4 B). Kritická neplatná odpověď (příznak `test` neodpovídá prostředí, kód 0 u ostré zprávy) = blokace `ODPOVED_PROSTREDI`.
  - O výsledku rozhoduje tělo odpovědi, HTTP status ho jen doplňuje; 3xx = nedoručeno.
  - Žádná odpověď = nedoručeno, opakovat jako při překročení mezní doby odezvy (§ 20).
- **Riziko při jiném výkladu FS:**
  - **`Client` z dočasné příčiny** by tržby zbytečně označil jako odmítnuté. Zmírnění: 2× po sobě → blokace `SYSTEMOVA` (zastaví lavinu), hromadné ruční zařazení (R29), upozornění 24 h, zobrazení `X-Global-Transaction-Id` pro podporu.
  - **Chyba 8 trvalá („chyba dat“, SEM s. 51)** by se opakovala donekonečna a tržba by nikdy nebyla označena jako odmítnutá. Zmírnění: backoff do 1 h (nezahlcuje), upozornění od 24 h, kritické od 48 h, detail pokusů s textem chyby a `X-Global-Transaction-Id`. Ruční náprava ale dnes chybí: tržba po 8 je `CEKA` a „znovu“ pošle stejná Data. **Požadavek na PR 6 / fázi 4:** opakovaná chyba 8 u téže tržby (např. ≥ 5 pokusů a > 24 h) → zvláštní upozornění „FS tržbu opakovaně nezpracoval“ a nabídka postupu podle D1. Je to zároveň spouštěč k přehodnocení (kap. 4).
  - **Rate limit** SOAP zdroje neuvádějí. Backoff 15 s → 10 min (po −1/8/Fault `Server` nejméně 1 min) je naše volba podle „nezahlcujte systém“ (SEM s. 53, 57).
- **Dopad na kód:** klasifikace beze změny. Nový je jen požadavek na detekci opakované chyby 8 (výše). Pozorování v provozu (např. Fault `Client` s textem o přetížení) je spouštěčem pro přehodnocení mapování v `Klasifikace` (kap. 4). Ověření neplatného podpisu na playgroundu (`18` O5) zůstává volitelné: ručně, jedna zpráva.
- **Postup pro obsluhu** u opakované chyby 8: `49` kap. 3; nahrazuje výše uvedenou nabídku postupu podle D1.

### D4 – Opakované zaslání: UUID a POK u duplicity

- **Kontext a zdroj:**
  - SEM s. 53 doporučuje u −1 a 8 opakovat „**se stejným UUID** a prvni_zaslani=false“.
  - Ostatní zdroje požadují nové UUID:
    - SEM s. 57 („Položky … které se mění: UUID datové zprávy“) a s. 58 („UUID vždy nové“);
    - PP str. 5 („UUID nesmí být použito opakovaně“, nové UUID i při opakovaném zaslání);
    - PP str. 33 (příklad);
    - ROZH 3.3, položka `uuid_zpravy` („I při opakovaném zaslání datové zprávy má být vytvořeno nové UUID zprávy“);
    - § 17 odst. 1 písm. g ZoET („identifikace této datové zprávy“).
  - Zpráva se stejnými základními položkami jako dříve přijatá je „zaslání údajů o téže evidované tržbě“ [ROZH 4]. Postup je stejný, i když FS přijal a jen potvrzení nedorazilo [PP str. 5].
- **Nejasnost:** SEM s. 53 proti všem ostatním zdrojům. Zdroje neuvádějí, zda FS u duplicity vrací původní, nebo nový POK, **ani původní, nebo nový `dat_prij`**.
- **Rozhodnutí:**
  - Vždy nové UUID, nový `dat_odesl`, `prvni_zaslani=false`, Data beze změny. Snímek 53 považujeme za nepřesný: proti němu stojí normativní ROZH, PP i zákon.
  - Přijme se jakýkoli platný POK z odpovědi na poslední pokus. Tržba se tím potvrdí a dál se neposílá.
  - PR 8 měří odchylku hodin jen z prvního zaslání (opakování → `OPAKOVANI`), na odpovědi FS u duplicity tedy nezávisí (`29` kap. 1.3, implementováno v #68).
- **Ověření `dat_prij` u opakovaného zaslání (playground, 15. 12. 2026, lokální `PlaygroundIT.datPrijUOpakovanehoZasilaniTehozObsahu`):**
  - Tatáž Data odeslána 2× s novým UUID: poprvé `prvni_zaslani=true`, podruhé `false`, odstup 12 s.
  - `dat_prij` 1. zaslání 1797363455, opakování 1797363468 (o 13 s později).
  - **FS vrací při opakování nový `dat_prij`** (čas přijetí opakované zprávy), ne původní. Platí pro playground; pro produkci předpokládáme totéž (neověřeno).
  - Na PR 8 to nic nemění: měření hodin se z opakování nedělá, výsledek jen potvrzuje bezpečný směr (H9 v `29` kap. 14 se týká hypotetického původního `dat_prij`, který se nepotvrdil). Nepotvrzeno zůstává, zda FS u duplicity vrací původní, nebo nový POK.
- **Riziko při jiném výkladu FS:** prakticky žádné. Nové UUID výslovně požaduje ROZH. Kdyby FS vracel u duplicity nový POK, máme uložen ten poslední, a to stačí.
- **Dopad na kód:** žádný (implementováno v `eet` a `core`).

### D5 – Okamžik tržby u okamžité QR platby

- **Kontext a zdroj:**
  - Okamžikem uskutečnění je přijetí tržby, nebo vydání příkazu k jejímu provedení, pokud předchází (§ 16 odst. 2 ZoET; PP str. 10: „typicky při platbě kartou nebo QR kódem“).
  - Dřívější evidence je možná jen při „dostatečné určitosti ve smyslu existence konkrétní objednávky“ [PP str. 10].
  - Povinnost je evidovat „nejpozději“ při uskutečnění (§ 16 odst. 1).
- **Nejasnost:** Prodejce nezná přesný okamžik, kdy zákazník v bankovní aplikaci odeslal platbu. Vidí jen potvrzení na jeho telefonu. Napojení na banku v1 nemá.
- **Rozhodnutí (`06` kap. 5.2, beze změny):**
  - Tržba vzniká ručním „Zaplaceno“ prodejcem, bezprostředně poté, co vidí odeslanou platbu. `dat_trzby` = tento okamžik a ve stejném okamžiku proběhne první pokus o odeslání.
  - Nezaplacený QR kód se neeviduje (číslo propadne, D6).
- **Riziko při jiném výkladu FS:** Skutečný okamžik příkazu předchází „Zaplaceno“ o sekundy až desítky sekund. Evidence je tedy formálně o tento čas pozdější a `dat_trzby` o něj posunuté.
  - Technická kontrola času na straně FS se posunem o sekundy nespustí. Varování 4 hlídá `dat_trzby` novější než přijetí o víc než 2 h [ROZH 2.2.4 bod 4]. Kontrola na místě by rozdíl vidět mohla, šlo by ale o sekundy, ne o neevidovanou tržbu.
  - [náš výklad] Alternativa „evidovat při zobrazení QR a při nezaplacení stornovat“ je podle PP str. 10 zřejmě přípustná (konkrétní objednávka existuje). PP ale zároveň odmítá evidenci „do zásoby“ s pozdějším stornem. Alternativa nese storna a rozdíl mezi evidovanou a skutečně přijatou tržbou, proto ji nevolíme.
  - Pokud by FS výslovně požadoval čas příkazu, doplní se ruční úprava času, nebo napojení na banku (Air Bank, později).
- **Platba dorazí po zrušení QR (bez restartu řady):** aplikace ji k původnímu (propadlému) číslu zaevidovat neumí; postup obsluhy (nový QR prodej bez zobrazení kódu na dosud nezaevidovanou přijatou částku – u kombinace jen na QR část, je-li hotovost zaevidovaná nebo vrácená –, hned „Zaplaceno“, poznamenat odlišný VS v bance) je v `17` kap. 8.
- **QR zaplacená před restartem řady** (podle návrhu `25` kap. 0.9 Q1/Q3, PR 5b; rozhodnutí autora 14. 12. 2026): při trvajícím `RESTART_RADY` s otevřenou rezervací se stisk „Zaplaceno“ nezaeviduje (číslo staré řady nelze použít), ale zapíše se jeho záznam s časem stisku. Tržba se zaeviduje až po volbě nového Z pod novým číslem a `dat_trzby` = čas stisku „Zaplaceno“, ne okamžik pozdní evidence.
  - Evidence tak vznikne později než „nejpozději při uskutečnění“ (§ 16 odst. 1) – formálně porušení, hrozí přestupek podle § 24 (obdobně `04` kap. 7 bod 9); proto zkrátit dobu do volby Z (UI). § 20 (48 h) se nepoužije, protože nejde o překročení mezní doby odezvy. [náš výklad]
  - **Přijaté riziko dvojí evidence:** u staré kopie DB mohla novější, ztracená DB platbu už zaevidovat. Napravuje se stornem; UI před zaevidováním varuje (`25` kap. 17, fáze 4).
- **Kombinovaná platba, QR nepřišla** (`50` kap. 2.5): převzatá hotovost se zaeviduje samostatně s `dat_trzby` = okamžik potvrzení, ne převzetí (dřívější čas nedovolí trigger `trzba_shoda_cisla`; okamžik převzetí se nikde nezapisuje).
  - Formálně pozdní evidence podle § 16 odst. 1; § 20 se nepoužije, hrozí § 24. [náš výklad] Na QR obrazovce jde o minuty, u nedokončené nebo propadlé QR o hodiny i dny. **Riziko přijal autor 22. 12. 2026**; u nedokončené a propadlé QR dialog upozorní na dnešní čas.
  - QR zaevidovaná po restartu řady naproti tomu nese čas stisku „Zaplaceno“ (odrážka výše).
  - [náš výklad] QR přišla, ale hotovost chybí → „Zaplaceno“ a hned storno hotové části: na chvíli se eviduje nepřijatá částka, součet po stornu sedí.
- **Dopad na kód:** tok prodeje QR (PR 5); zaevidování po restartu řady PR 5b (`25` kap. 0.9, 5.4).

### D6 – Mezery a nová řada v pořadovém čísle

- **Kontext a zdroj:** Pořadová čísla tvoří „logickou řadu (spojitou či nespojitou)“. Konstrukci volí poplatník a naplnění logické řady musí umět prokázat. „Z logické řady však musí vyplývat, jaké pořadové číslo evidované tržbě předcházelo a jaké bude následovat“ [PP str. 9–10].
- **Nejasnost:** V aplikaci vznikají mezery ze dvou důvodů:
  - číslo se přidělí už při zobrazení QR (je to i VS) a při nezaplacení propadne;
  - po přeinstalaci, obnově nebo klonu zpravidla začne nová řada s novým číslem zařízení Z (`24`, O13). Výjimka: u chybějící značky na Androidu jde zvolit „tentýž telefon“ se stejným Z (`16` kap. 6.6.1, K1 A).

  PP uvádí jen příklad mezer z neevidovaných tržeb.
- **Rozhodnutí (`06` kap. 6, `16` kap. 6, `24`, beze změny):**
  - Nespojitá řada `RRZNNNNNNN` je logická řada. Prokazuje se lokální evidencí:
    - propadlá čísla (číslo, čas, částka, důvod);
    - přechody na nové Z (čas, důvod, audit `udalost`);
    - obojí v exportu.
  - Číslo se nikdy nepoužije podruhé a řada se nikdy neposouvá. Jedinou výjimkou je náprava odmítnuté tržby podle D1 (a), pokud ji autor zvolí.
- **Riziko při jiném výkladu FS:** FS by mohl chtít souvislou řadu nebo jiný doklad mezer. Přechod na nové Z naráží na větu „co předcházelo a co bude následovat“. Proto audit přechodu nese poslední číslo staré řady (`konec=`) a první číslo nové řady plyne z `cislo_dokladu`. Export s důvodem každé mezery je nejsilnější doklad, který stánek může mít. Změna by znamenala přidělovat číslo až po zaplacení a QR s jiným VS (PR 5).
- **Dopad na kód:** požadavek na PR 5 a fázi 4: propadlá čísla a přechody Z musí být v auditu i v CSV exportu; export spojí audit (čas, důvod, `konec=`) s `cislo_dokladu` (první číslo nové řady).
- **Upřesnění podle návrhu `25` (PR 5b, kap. 0.9, 8):** audit přechodu Z (`ROZHODNUTI_ZARIZENI`/`KLON_INSTALACE`/`RESTART_RADY`/`ZMENA_POKLADNY`) z čísel nese jen `z=<a>-><b>`, ručně zadané `posledni=` (vstup pro vyloučení Z z onboardingu, `RucniVylouceni.posledniCislo`, ne poslední číslo staré řady) a `konec=<RRZNNNNNNN>`; vedle toho nese `situace`, `duvod`, `volba`, `idPokl`, příznaky a `rokOdl` (kap. 8).
  - **Poslední číslo staré řady** nese audit nového Z jako `;konec=<RRZNNNNNNN>`. U `RESTART_RADY` je `konec` = max(DB, `vTrezoru`) z rozdílů rozhodnutí; stav v trezoru je jen **dolní mez** (smí být pozadu). U klonu (a nastavení) je `konec` jen konec řady na tomto zařízení (poslední číslo v této DB). **U `NOVA_DB` (onboarding i volba Z)** je evidence nové DB prázdná a poslední čísla starých řad jsou jen v odložené DB nebo ve stavech řady v trezoru – právě tam, kde je doklad „co předcházelo“ nejpotřebnější [PP str. 9–10]. **Rozhodnutí autora (Q8 A, 14. 12. 2026):** u `NOVA_DB` a onboardingu se do auditu zapíše **samostatným záznamem snímek konců starých řad ze všech čitelných zdrojů** – stavy řady v trezoru (dolní mez) a čitelné odložené DB, pro každé Z letos a loni; při neúplném čtení s příznakem neúplnosti. Implementuje PR 5b.
  - **První číslo nové řady se do auditu nezapisuje, dopočte se z `cislo_dokladu`:** nová řada vzniká s `posledni = 0` (trigger `rada_od_nuly`), její první číslo je `RRZ0000001` a vznikne až prvním prodejem (i v jiném roce); čas přidělení nese `cislo_dokladu.pridelen`.
  - Audit tedy přechod datuje a zdůvodňuje a nese `konec`; první číslo nové řady doplní `cislo_dokladu`. V CSV exportu (fáze 4) je nutné obojí spojit. Řádek „poslední číslo staré a první nové“ výše znamená **výstup exportu**, ne obsah `detail`.

### D7 – `prvni_zaslani` po pokusu, který neopustil zařízení

- **Kontext a zdroj:** „Hodnotou true se označí první pokus o zaslání tržby, bez ohledu na to, zda zaslání proběhlo úspěšně. Hodnotou false se označí každý další pokus“ [PP str. 5].
- **Nejasnost:** Je „pokusem o zaslání“ i pokus, který selhal ještě v zařízení (chyba podpisu, nedostupný klíč, přerušení před odesláním)?
- **Rozhodnutí (R24, beze změny):** `true`, dokud žádný pokus neopustil zařízení. Zpráva, kterou FS nikdy neviděl, nebyla „zaslána“.
- **Riziko při jiném výkladu FS:** Nízké. `prvni_zaslani` není mezi kontrolami [ROZH 2.2.3, 2.2.4] a FS ho používá jen k rozlišení. Opačný výklad by u několika tržeb ukázal `true` místo `false` a obráceně.
- **Dopad na kód:** O9 rozhodnuto (F1, autor 14. 12. 2026, `28` kap. 18): zrušení před odesláním = `LOKALNI_CHYBA`/`PRED_ODESLANIM`, další pokus `prvni_zaslani=true`. Pád procesu mezi zabráním pokusu (T4) a `odesli` se dál počítá jako odeslání (konzervativně). Sloupec `odeslani_zahajeno` se nezavádí. Hodnotu výčtu dodá schémový PR, logiku PR 6.

### D8 – Minimální datum tržby v produkci

- **Kontext a zdroj:**
  - ROZH 2.2.4 bod 4: tržba starší než minimální datum prostředí je propustná chyba, POK se vydá (varování 5). Uvedená data jsou bez času: playground 01.07.2026, produkce před 01.01.2027 01.11.2026, produkce 01.01.2027.
  - SEM s. 43: „01.01.2027 20:00 (přechod 01.11.2026)“, playground „01.07.2026 20:00“.
  - Evidenční povinnost platí od 1. 1. 2027 (ZoET).
- **Nejasnost:** 20:00 proti 0:00. Silvestrovský prodej po půlnoci je pro stánky typický.
- **Rozhodnutí:** 1. 1. 2027 0:00 místního času (ROZH a zákon, normativní a bez hodiny). 20:00 na snímku považujeme za nepřesnost. Před 1. 1. 2027 do produkce neposíláme (brána B-2 do fáze 5).
- **Riziko při jiném výkladu FS:** žádné pro evidenci. I kdyby produkce používala 20:00, tržby mezi 0:00 a 20:00 dostanou POK s varováním 5. Varování se uloží a zobrazí, tržbu neblokuje.
- **Dopad na kód:** jen text upozornění v onboardingu (`06` kap. 5, bod 7) a nápověda k varování 5.

### D9 – Obnova certifikátu přes API CA EET – **uzavřeno, nedělá se**

> **Rozhodnutí (autor 22. 12. 2026):** automatická obnova certifikátu přes API CA EET se nedělá, ověření na testovacím serveru se neprovede. Certifikát se mění ručně novým `.p12` z DIS+, aplikace upozorní předem (`49`). Text níže zůstává jako podklad.

- **Kontext a zdroj:**
  - API uvádí servery `https://ca.test.caeet.gov.cz/api` („Testovací prostředí“), `https://ca.zkus.caeet.gov.cz/api` („Zkušební prostředí“) a produkční `https://ca.caeet.gov.cz/api`.
  - ZAD: povinné `exp` a `iat`, server odmítne `exp` víc než 5 min po `iat`. API uvádí minimální payload `{}`.
  - U `POST /request/renew` je definovaná odpověď 429. Chování při opakovaném `renew` a osud starého certifikátu zdroje neuvádějí.
- **Rozhodnutí do ověření:**
  - JWT vždy s `exp` a `iat`, rozdíl ≤ 5 min (přísnější varianta vyhoví oběma).
  - Před novou žádostí kontrola nedokončených žádostí (`not-finished`), žádné souběžné `renew`.
  - Starý certifikát se používá do aktivace nového.
- **Ověření (fáze 5, úkol automatické obnovy):**
  - dostupnost testovacího a zkušebního serveru a s jakým certifikátem fungují;
  - tolerance hodin;
  - opakovaný `renew` a 429;
  - platnost starého certifikátu po obnově.

  Výsledky zapsat do `02` kap. 3 a 6.
- **Riziko:** Když testovací server nebude dostupný, první skutečná obnova proběhne až v produkci. Pak obnovu spouštět s velkou rezervou před koncem platnosti (např. 30 dní) a s ručním náhradním postupem (nový `.p12` z DIS+).
- **Dopad na kód:** žádný; úkol `12` fáze 5 „Automatická obnova pokladního certifikátu“ je vyřazený.

### D10 – HTTP/2 – **ověříme sami**

- **Kontext a zdroj:** „Použití protokolu HTTP/1.1 je povinné“ [ROZH 2.3.2]. Síťová knihovna iOS HTTP/2 vypnout neumí. Měření 12. 12. 2026: ALPN nevyjednán, server h2 nenabízí (`19` O3).
- **Rozhodnutí:** platí varianta A z `19` O3, tedy přijato, dokud server h2 nenabízí.
- **Ověření:** před ostrým provozem zopakovat ALPN a `Alt-Svc` produkce (`09` S9, `12` fáze 6). Kdyby server h2 nabídl, rozhodne se znovu (iOS jiná cesta, nebo přijetí h2).
- **Dopad na kód:** žádný.

### D11 – Certifikát pro podpis odpovědí a kontrola TLS EV

- **Kontext a zdroj:**
  - Potvrzovací zprávy podepisuje společné technické zařízení správce daně [ROZH 5.3].
  - SEM s. 44 (podpisový certifikát): „O = Generální finanční ředitelství“, „Může se kdykoli změnit při zachování atributů“, „Ověřujte O při zpracování odpovědi“. U SSL certifikátu: „Kontrolujte atributy (CA, typ EV, doména)“.
  - SEM s. 53: „Kontrolujte atribut O … a platnost podpisového certifikátu při zpracování odpovědi“.
- **Nejasnost:** Které atributy podpisového certifikátu jsou stálé? Jistotu dává jen O. Zdroje nespecifikují CN ani vydávající CA. Kontrolu EV u TLS Android ani iOS spolehlivě neumožní (`19` O1).
- **Rozhodnutí:**
  - Ověření podpisu odpovědi (brána ostrého provozu, `12` fáze 5) nepinuje konkrétní certifikát. Ověřuje kotvu (kořen vydavatele), O = GFŘ, platnost k `dat_prij` a pokrytí `uuid_zpravy`, `pok`, `test` a `Hlavicka/@dat_prij` podpisem; hodnoty se čtou jen z podepsaného uzlu (ochrana proti XSW). `dat_prij` je od PR 6/8 důvěryhodný čas (čas FS v trezoru, blokace prodeje), proto ho podpis musí krýt (`29` kap. 1.5).
  - Zda kontrolovat i CN podle prostředí (dnes v požadavcích fáze 5), rozhodne návrh fáze 5. CN zdroje jako stálý atribut nezaručují, zato s ním jde spolehlivě rozlišit prostředí.
  - TLS: bez EV kontroly a bez pinningu, standardní ověření řetězce a jména serveru (`19` O1 A, rozhodnuto 12. 12. 2026).
- **Riziko při jiném výkladu FS:** Změna vydávající CA nebo CN by u všech instalací vedla na neověřitelné potvrzení. Návrh fáze 5 proto musí neověřený podpis vést na „neplatnou odpověď“ (tržba `CEKA`, opakovat, nikdy ztráta ani odmítnutí) s výrazným upozorněním a opravou aktualizací. Bez kontroly EV hrozí jen podvržený TLS server s jiným důvěryhodným certifikátem. Integritu potvrzení pak ale chrání ověření podpisu.
- **Dopad na kód:** požadavek na návrh fáze 5 (ověření podpisu odpovědi): reakce na neověřený podpis podle výše, rozhodnutí o CN. PR 6: `Prijato` v produkci bez ověřeného podpisu = `PODPIS_NEOVEREN` (neplatná odpověď, `CEKA`, opakovat; `28` kap. 4.2).

---

## 3. Mapování na dřívější seznamy a vyřazené body

| Zde | `16` kap. 15 | `00` Rozpory | Jinde |
|---|---|---|---|
| D1 | 2 | 3 | R17, `01` kap. 6, `04` kap. 7 bod 9, `12` fáze 6 |
| D2 | – | 3 (kód 4) | R17, R27, `16` kap. 5.10 |
| D3 | 5 | 3 (Fault) | R20, R28, `18` O5 |
| D4 | 1, 4 | 1 | `03` kap. 6 body 1 a 4 |
| D5 | – | – | `03` kap. 6 bod 16, `04` kap. 7 bod 16, `17` kap. 8 |
| D6 | 3 | – | `06` kap. 6, `16` kap. 6.3, O13 |
| D7 | 7 | – | R24, O9 |
| D8 | 9 | 2 | `03` kap. 6 bod 6 |
| D9 | 9 | 4, 5 | `02` kap. 6.1 bod 1, 6.2 body 8–11 |
| D10 | 6 | – | `19` O3 |
| D11 | – | – | `02` kap. 6.2 bod 18, `19` O1, `12` fáze 5 |

Další otevřené body z `03` kap. 6, `04` kap. 7 a `02` kap. 6: `03` bod 3 → D7; `03` bod 17 (intervaly opakování) a `02` 6.2 bod 12 (rate limit) → D3; `04` kap. 7 bod 6 → D8; `02` 6.2 bod 18 (EV) → D11.

**Vyřazeno:**

- `03` kap. 6 bod 7 (POK v ověřovacím módu): ROZH 2.2.2 tab. 1 je jednoznačná (chyba 0, bez POK), snímek je nepřesný.
- `03` kap. 6 bod 10 a `04` kap. 7 bod 10 („pilotní“ provoz 1/2027): zákon úlevu nezná, aplikace se chová stejně.
- `04` kap. 7.1 (co je pokladní zařízení): řeší PP str. 8–9 (`id_pokl` pro každé zařízení, `06` kap. 6).
- `02` kap. 6.2 bod 13 (rozhraní v5 a souběh verzí) a bod 15 (nová sada testovacích `.p12` po 14. 5. 2027): nejde o výklad. Hlídá se jako změna podkladů FS (kap. 4).
- `02` kap. 6.2 bod 17 (význam poslední číslice `id_jednotky`): z čísla nic neodvozujeme, validuje se jen formát.

- `16` kap. 15 bod 8 (OID politiky produkčního certifikátu): CP uvádí `1.2.203.19122063.10.1.102.x.y`, „kde x.y je verze.subverze politiky“. Hodnota se tedy může měnit s verzí politiky. Prostředí určujeme podle vydavatele, OID je jen doplňkové (N-4). Ověří se v S-testech (O8).
- `00` Rozpory bod 6 (legacy `.p12` na Androidu) a bod 7 (BKP podle třetích stran): nejde o výklad FS.

---

## 4. Kdy se k bodu vrátit

Rozhodnutí platí, dokud nenastane jeden ze spouštěčů:

1. **Problém v provozu:** odpověď serveru, se kterou rozhodnutí nepočítá (např. Fault `Client` s textem o přetížení, opakovaná chyba 8 u stejných Dat, chyba 4 po změně certifikátu). Dále výtka nebo dotaz FS při kontrole, nebo hlášení uživatele.
2. **Změna podkladů FS:** nová verze ROZH, PP nebo dokumentů CA EET, nová odpověď v FAQ (https://app.fs.gov.cz/dotazy-verejnosti/dotaz/kategorie/EET) nebo zpráva v newsletteru pro vývojáře (přihlášení na https://eet.gov.cz/cs/pro-vyvojare). Při každé změně projít body D1–D11.
3. **D1** rozhodne autor nejpozději před ostrým provozem (`12` fáze 6). **D9** je uzavřené (nedělá se, autor 22. 12. 2026), **D10** se uzavře ověřením ve fázi 6. **D11** se uzavře návrhem ověření podpisu odpovědi (fáze 5).

Pokud by bylo nutné se FS zeptat: pro vývojáře pokladních zařízení uvádí FS e-mail `epodpora@fs.gov.cz` (https://eet.gov.cz/cs/kontakty, ověřeno 14. 12. 2026). Odpověď e-mailem je informativní výklad, ne závazné posouzení.

Změna rozhodnutí = nová verze tohoto dokumentu a samostatný úkol podle `15`.

---

## 5. Dopady na ostatní dokumenty (pro dokumentaristu, po schválení)

`docs/16` se v tomto úkolu nemění.

**Stav 14. 12. 2026:** promítnuto do `00`, `01`, `03`, `04`, `06`, `12`, `17`, `18`, `19`. `00` a `12` byly změněny na pokyn řídicí session. Zbývá `16` s jeho další verzí.

| Soubor | Co změnit |
|---|---|
| `docs/00` | rozcestník: řádek `26`. Rozpory a nejasnosti: sloupec „Pracovní řešení“ u bodů 1–5 odkázat na `26` D4, D8, D1–D3, D9 místo dotazu na FS. **Mění řídicí session.** |
| `docs/12` | fáze 5 „Dotaz na FS k rozporům“ → „Výklad nejasností (`26`)“, hotovo po merge. Fáze 6 „Náprava odmítnuté tržby“: „rozhodnutí autora podle `26` D1“ místo „odpověď FS na dotaz 2“. **Mění řídicí session.** |
| `docs/16` | kap. 15 nahradit odkazem na `26` (mapování kap. 3). Kap. 2 tabulka fáze 5 „dotazy na FS (kap. 15)“ → `26`. R17: „náprava podle rozhodnutí autora (`26` D1)“. Až s další verzí `16`. |
| `docs/17` | kap. 4, 5, 8: „dotaz na FS“ → `26` Dx (D1 u 2/3/6/7, D5 u QR) |
| `docs/01` | kap. 6: „do odpovědi FS (`16` kap. 15, dotaz 2)“ → „do rozhodnutí autora (`26` D1)“ |
| `docs/03` | kap. 6 body 1, 3, 6, 16: odkaz na `26` |
| `docs/04` | kap. 7 body 9 a 16: „Dotaz na FS“ → `26` D1, D5 |
| `docs/06` | kap. 5 (ř. 113, číslo zařízení po obnově) a kap. 6 (ř. 138, propadlá čísla): „dotaz na FS“ → `26` D6. Kap. 16 bod 8 (ř. 290) → `26`. |
| `docs/12` fáze 4, `docs/06` kap. 10 | export a audit: propadlá čísla a přechody Z (poslední číslo staré, první číslo nové řady) v CSV (D6); upozornění na opakovanou chybu 8 (D3). **`12` mění řídicí session.** |
| `docs/12` fáze 3 (PR 6) | aktivace certifikátu jako spouštěč dávky (D2); detekce opakované chyby 8 (D3). **Mění řídicí session.** |
| `docs/18` | O5: „nejdřív dotaz na FS č. 5“ → „`26` D3, test volitelný“ |
| `docs/19` | O3, dotaz 6 → `26` D10 |

---

## Odkazy

- `00` Rozpory a nejasnosti; `16` kap. 4.6, 5.2–5.4, 5.10, 6, 12 (R7, R17, R20, R24, R27, R28, R29), 13 (O8, O9, O13), 15; `17`
- `01` kap. 5, 6; `02` kap. 3, 6; `03` kap. 1.3, 6; `04` kap. 3.5, 7; `06` kap. 5.2, 6; `18` O5; `19` O3; `24`
