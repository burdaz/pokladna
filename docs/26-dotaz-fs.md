# 26 – Dotaz na Finanční správu k rozporům a nejasnostem EET 2.0

Stav 14. 12. 2026, verze 1 (návrh k odsouhlasení autorem). Plní `12` fáze 5 „Dotaz na FS k rozporům“ a připravuje podklad pro `12` fáze 6 „Náprava odmítnuté tržby 2/3/6/7 (R17)“.

**Nic se neodesílá automaticky.** Odeslání, podpis a volbu kanálu má autor (kap. 2, kap. 7).

**Zdroje:** dotaz se opírá o popis rozhraní, popis položek, prezentaci ze semináře, dokumenty CA EET a zákon (kap. 1). Všechny jsou ke stažení na webu FS. Dokumenty „Přístupové a provozní informace“ dotaz nepotřebuje a necituje.

---

## 1. Veřejné zdroje

Ověřeno 14. 12. 2026 (`badatel`, stránka https://eet.gov.cz/cs/pro-vyvojare/dokumenty-ke-stazeni, stahování bez přihlášení).

| Zkratka zde | Dokument | Kde | Verze |
|---|---|---|---|
| **ROZH** | Elektronická evidence tržeb 2.0 – Formát a struktura údajů o evidované tržbě a popis datového rozhraní | eet.gov.cz, `EET_popis_rozhrani_v1.2.pdf` | 1.2, 25. 8. 2026 |
| **PP** | Popis položek datové zprávy s příklady jejich vyplnění | eet.gov.cz, kategorie Metodické materiály, `EET_popis_polozek_datove_zpravy.pdf` | 1.0, 5. 10. 2026 |
| **SEM** | Prezentace ze semináře pro vývojáře 23. 6. 2026 | eet.gov.cz, `EET2_Prezentace_Seminar_pro_vyvojare_23-.pdf` | aktualizováno 31. 7. 2026; číslo snímku = strana PDF |
| **CP** | Certifikační politika CA EET (veřejný souhrn) | eet.gov.cz, `CAEET_certifikacni_politika_v1.pdf` | 1.0 |
| **ZAD** | Postupy získání a obnovy certifikátu | eet.gov.cz, `CAEET_postupy_zadost_certifikat_v2.pdf` | v2, 22. 6. 2026 |
| **API** | OpenAPI „CAEET API – JWT Token“ | eet.gov.cz, `caeetapi_jwt.zip` | 1.0.0, aktualizováno 30. 9. 2026 |
| **ZoET** | Zákon č. 180/2026 Sb., o evidenci tržeb | https://e-sbirka.gov.cz/sb/2026/180 | znění účinné od 8. 10. 2026 |

Na stejné stránce jsou i XSD, WSDL, vzorové zprávy, CA certifikáty, testovací certifikáty pro playground (`CAEET_Playground_2026_v1.zip`) a „Přístupové a provozní informace“ pro playground i produkci.

---

## 2. Kanál

Ověřeno 14. 12. 2026 (`badatel`).

| Kanál | Adresa | Pro co | Zdroj | Stav |
|---|---|---|---|---|
| **E-mail podpory** | `epodpora@fs.gov.cz` | výslovně uveden pro vývojáře pokladních zařízení | https://eet.gov.cz/cs/kontakty | ověřeno |
| Kontaktní formulář | odkaz v patičce eet.gov.cz | obecné dotazy | https://eet.gov.cz/cs/kontakty | existence ověřena, URL formuláře nezjištěna |
| Infolinka | 953 109 109 (Po–Čt 9–17, Pá 9–14) | obecné dotazy k EET 2.0 | https://eet.gov.cz/cs/podpora, https://eet.gov.cz/cs/kontakty | ověřeno |
| FAQ „Dotazy veřejnosti“ | https://app.fs.gov.cz/dotazy-verejnosti/dotaz/kategorie/EET | 125 odpovědí, nic pro vývojáře | eet.gov.cz/cs/podpora | ověřeno; před odesláním projít, zda něco z D1–D10 už není zodpovězeno |
| Datová schránka GFŘ | `p9iwj4f` | obecná podatelna, ne specificky EET | jen výsledky vyhledávání | **neověřeno** |
| Newsletter pro vývojáře | formulář na https://eet.gov.cz/cs/pro-vyvojare | změny specifikací, výpadky | stránka | ověřeno (doporučeno se přihlásit) |

Nenalezeno: zvláštní adresa pro výkladové dotazy, pokyny k formě dotazu, lhůta odpovědi, závaznost odpovědí. Odpověď e-mailem je proto **informativní výklad FS, ne závazné posouzení**. V dokumentaci ji tak budeme i uvádět.

**Doporučení:** jeden e-mail na `epodpora@fs.gov.cz`, předmět „EET 2.0 – dotazy vývojáře pokladní aplikace (náprava odmítnuté zprávy, opakování, SOAP Fault)“. Záložní cesta: kontaktní formulář a po 30 dnech bez odpovědi infolinka s odkazem na datum e-mailu. Datová schránka jen tehdy, kdyby autor chtěl doložitelné podání.

---

## 3. Dotazy (seřazeno podle důležitosti pro ostrý provoz)

Formát každého dotazu: **Kontext** (co říkají veřejné zdroje) → **Nejasnost** → **Otázka** → **Pracovní interpretace** (co aplikace dělá, dokud FS neodpoví) → **Dopad na kód**. Čísla D1–D10 platí jen v tomto dokumentu. Mapování na starší číslování (`16` kap. 15, `00` Rozpory) je v kap. 3.11.

### D1 – Tržba odmítnutá kritickou chybou (2, 3, 6, 7): je zaevidovaná, jak ji napravit, jaká lhůta – **priorita 1**

- **Kontext:** Když neprojde kritická kontrola, „datová zpráva o evidované tržbě nebude přijata a POK nebude vydán“ [ROZH 2.2.3]. Lhůta 48 h podle § 20 ZoET se váže na **překročení mezní doby odezvy** (§ 19 odst. 1: od pokusu o odeslání do přijetí potvrzovacího kódu). SEM s. 57 („Storno a opravy“) popisuje opravu **chybně zaevidované** tržby: storno a nová zpráva, nebo rozdílová zpráva, vždy s aktuálním datem a časem a novým UUID. PP str. 5 a 33 popisují opakování při výpadku: tělo `Data` se nemění.
- **Nejasnost:** Tržba odmítnutá kritickou chybou zaevidovaná není. Zdroje ale neříkají, jak ji „doevidovat“. Opakování se stejnými Daty u chyb 3 (schéma) a 6 (EIČ) z principu neprojde. Postup pro opravu zaevidované tržby (aktuální datum a čas) se na nezaevidovanou tržbu zřejmě nehodí. Není jasné ani to, zda pro ni platí lhůta 48 h.
- **Otázka:**
  1. Považuje FS tržbu, jejíž zpráva byla odmítnuta kritickou chybou, za nezaevidovanou s tím, že povinnost zaslat údaje trvá?
  2. Jak ji správně doevidovat: (A) opravenou zprávou se **stejným pořadovým číslem** tržby a původním datem a časem uskutečnění, nebo (B) zprávou s **novým pořadovým číslem** (a původním, nebo aktuálním datem a časem uskutečnění)?
  3. Má mít opravená zpráva `prvni_zaslani` `true`, nebo `false`?
  4. Jaká lhůta platí pro opravené zaslání: „bezodkladně po odstranění příčiny“ obdobně jako v § 20, i když nejde o překročení mezní doby odezvy? Platí 48 h od uskutečnění tržby?
  5. Jak postupovat, když příčinou je chyba pokladního software (typicky chyba 3) a oprava vyžaduje jeho aktualizaci? Smí poplatník mezitím dál prodávat?
- **Pracovní interpretace:** Tržba se označí jako odmítnutá a uživatel dostane výrazné upozornění, že tržba není zaevidovaná. Zpět do fronty ji vrátí jen ručně, se stejnými Daty. Upozornění běží od 24 h, kritické je od 48 h. Opravu Dat aplikace zatím nenabízí. Dvě stejné odmítnutí po sobě zablokují odesílání (systémová chyba) až do aktualizace nebo zásahu.
- **Dopad:** R17 (`16` kap. 12) a `12` fáze 6, kde se musí rozhodnout před ostrým provozem. Odpověď A znamená výměnu indexu `trzba_porad_cis` (`16` kap. 4.6). Odpověď B znamená `ADD COLUMN nahrazuje_trzba_id` a úpravu triggeru `trzba_storno`. Dále se změní UI odmítnuté tržby (fáze 4) a texty upozornění.

### D2 – Chyba 4 a nepoužitelný certifikát: odeslání stejných Dat později, novým certifikátem – **priorita 1**

- **Kontext:** Kritická kontrola 3 ověřuje vydavatele, platnost pokladního certifikátu včetně CRL a kryptografickou správnost podpisu [ROZH 2.2.3]. Chyba 4 = „Neplatny podpis SOAP zpravy“ [ROZH 3.5.4]. Zpráva se podepisuje celá včetně hlavičky, která se při opakování mění (nové UUID, nový `dat_odesl`) [PP str. 33]. Podepsat ji tedy lze až při odeslání.
- **Nejasnost:** Certifikát může mezi tržbou a odesláním vypršet nebo být zneplatněn (ztráta telefonu, obnova). Pokladna pak dostane chybu 4, nebo podepsat vůbec nemůže. Pak nastává otázka, zda jde o „překročení mezní doby odezvy“ s lhůtou 48 h, nebo o odmítnutí jako v D1.
- **Otázka:**
  1. Je správné odeslat Data tržby vzniklé za platnosti certifikátu A (beze změny) až později, podepsaná **novým certifikátem B** téhož poplatníka?
  2. Platí pro takovou tržbu lhůta podle § 20 (bezodkladně, nejpozději do 48 h), když první pokus skončil chybou 4, nebo se kvůli neplatnému certifikátu vůbec neuskutečnil?
  3. Má pokladna, která ví, že nemá platný certifikát, prodej zastavit, nebo smí prodávat a tržby doslat po získání nového certifikátu?
- **Pracovní interpretace:** Po chybě 4 tržba čeká a odesílání se zastaví až do změny certifikátu nebo zásahu uživatele. Po změně se tržby odešlou automaticky se stejnými Daty a podpisem nového certifikátu. Bez použitelného certifikátu (chybí, nebo končí do 10 min) tržba vznikne. První pokus se ale neprovede a UI výrazně varuje, že tržba není evidovaná včas. Prodej se nezastavuje.
- **Dopad:** R17 (kód 4), R27 a blokace `CERT_NEPOUZITELNY`, `CERTIFIKAT_ODMITNUT` (`16` kap. 5.2–5.3, 5.10). Kdyby FS chtěl zastavit prodej, šlo by o změnu UX prodeje (PR 5, fáze 4). Souvisí s obnovou certifikátu (D9).

### D3 – SOAP Fault, chyba 8, chybějící odpověď: dočasné, nebo trvalé? – **priorita 1**

- **Kontext:** Při podezření na kybernetický útok systém „žádnou odpověď … nedává“ [ROZH 2.2.3]. U chyby 2 lze reagovat „i navrácením technické chyby, např. tzv. SOAP fault, nebo dokonce ignorováním datové zprávy“ [ROZH 3.5.4, pozn. ****]. Chyba 8 znamená „Datova zprava nebyla zpracovana kvuli technicke chybe nebo chybe dat“ [ROZH 3.5.4]. SEM s. 53 doporučuje u −1 a 8 opakovat později a nezahlcovat systém.
- **Nejasnost:** Pokladna musí automaticky rozhodnout, zda opakovat. Kdyby opakovala trvalou chybu, zahlcuje systém. Kdyby neopakovala dočasnou, tržba zůstane nezaevidovaná. Ze zdrojů není jasné:
  - kdy přijde SOAP Fault místo chybové zprávy a s jakým `faultcode`;
  - zda může `Client` přijít i z dočasného důvodu (přetížení, politika brány);
  - zda chyba 8 „chyba dat“ projde při opakování se stejnými Daty;
  - jaký HTTP status doprovází chybovou zprávu a Fault.
- **Otázka:**
  1. V jakých situacích vrací systém EET SOAP Fault místo chybové datové zprávy? Lze `faultcode` `Server` brát jako dočasnou chybu (opakovat později) a `Client` jako trvalé odmítnutí zprávy?
  2. Může `Client` Fault vzniknout i z dočasné příčiny (např. přetížení nebo omezení na vstupní bráně), kdy má smysl opakovat?
  3. Má pokladna u chyby 8 vždy opakovat se stejnými Daty? Pokud je příčinou „chyba dat“, jak ji odliší a jak má postupovat?
  4. Jaký HTTP status doprovází chybovou datovou zprávu, SOAP Fault a chybu 4 (neplatný podpis)? Je správné řídit se obsahem odpovědi a HTTP status brát jen jako doplňkový údaj?
  5. Když systém na zprávu neodpoví (např. při podezření na útok), je správné postupovat jako při překročení mezní doby odezvy, tedy opakovat bezodkladně s novou hlavičkou?
- **Pracovní interpretace:**
  - −1, 8 a Fault `Server`/`Receiver` = dočasné. Tržba čeká a opakuje se s backoffem: u −1 a Faultu nejméně 1 min, u chyby 8 backoff tržby 1 min až 1 h.
  - Fault `Client`/`Sender` a nerozpoznaný Fault = odmítnuto, postup jako v D1.
  - Fault bez kódu a jiná neplatná odpověď = tržba čeká a opakuje se.
  - O výsledku rozhoduje tělo odpovědi. Bez odpovědi = nedoručeno, opakovat.
- **Dopad:** R20, R28 a klasifikace `16` kap. 5.2. Rozhoduje se tu i o `18` O5 (zda zkoušet neplatný podpis na playgroundu). Kdyby `Client` mohl být dočasný, změní se mapování v `Klasifikace` a blokace `SYSTEMOVA` (PR 6).

### D4 – Opakované zaslání: nové, nebo stejné UUID? Jaký POK u duplicity? – **priorita 2**

- **Kontext:**
  - Pro UUID:
    - SEM s. 53 („Doporučení pro vývojáře“): „Pro chyby −1 a 8 zopakujte odeslání později **se stejným UUID** a prvni_zaslani=false“.
    - SEM s. 57: při opakování se mění UUID, `prvni_zaslani` a `dat_odesl`.
    - PP str. 5: „UUID nesmí být použito opakovaně“ a nové UUID se použije i při opakovaném zaslání.
    - PP str. 33 v příkladu výpadku mění UUID.
  - Pro duplicitu:
    - ROZH kap. 4: zpráva se stejnými základními položkami (`eic_popl`, `id_jednotky`, `id_pokl`, `porad_cis`, `dat_trzby`, `celk_trzba`) jako dříve přijatá se považuje za zaslání údajů o téže tržbě.
    - PP str. 5–6: postup je stejný, i když FS zprávu přijal a jen potvrzení nedorazilo.
- **Otázka:**
  1. Potvrzujete, že při každém opakovaném zaslání má být nové UUID (a údaj na snímku 53 je nepřesný)?
  2. Když FS zprávu už přijal a pokladna ji zašle znovu (potvrzení se ztratilo), vrátí systém **původní** POK, nebo nový? Je v obou případech tržba zaevidovaná jen jednou?
- **Pracovní interpretace:** vždy nové UUID, nový `dat_odesl`, `prvni_zaslani=false`, Data beze změny. Přijme se jakýkoli platný POK z odpovědi na poslední pokus.
- **Dopad:** Při odpovědi „nové UUID“ žádný (implementováno v `eet` a `core`). Odpověď „stejné UUID“ by změnila model pokusu (`16` kap. 5.4) a `EetOdesilac` (`20`). Odpověď o POK ovlivní, zda ukládat více POK k jedné tržbě (dnes se ukládá POK přijetí).

### D5 – Okamžik tržby u okamžité QR platby – **priorita 2**

- **Kontext:** Okamžikem uskutečnění je přijetí tržby, nebo vydání příkazu k jejímu provedení, pokud předchází (§ 16 odst. 2 ZoET; PP str. 10: „typicky při platbě kartou nebo QR kódem“). Evidovat dřív než při uskutečnění lze jen při „dostatečné určitosti ve smyslu existence konkrétní objednávky“ [PP str. 10].
- **Nejasnost:** Prodejce na stánku nezná přesný okamžik, kdy zákazník v bankovní aplikaci platbu odeslal. Vidí jen potvrzení na displeji zákazníka nebo pozdější připsání. Pokladna nemá napojení na banku.
- **Otázka:**
  1. Je přípustné uvést jako datum a čas uskutečnění okamžik, kdy prodejce v pokladně potvrdí „zaplaceno“ (bezprostředně poté, co mu zákazník ukáže odeslanou platbu), a tržbu v tomto okamžiku evidovat?
  2. Je přípustná i varianta, kdy se tržba eviduje už při zobrazení QR kódu (konkrétní objednávka existuje) a při nezaplacení se stornuje?
- **Pracovní interpretace:** tržba vzniká až ručním „Zaplaceno“ a `dat_trzby` = tento okamžik. Nezaplacený QR kód se neeviduje.
- **Dopad:** tok prodeje QR (PR 5 a fáze 4, `06` kap. 5.2). Odpověď „jen přesný okamžik příkazu“ by vyžadovala ruční zadání času, nebo napojení na banku (zatím mimo v1).

### D6 – Pořadové číslo: mezery a nová řada po přeinstalaci – **priorita 2**

- **Kontext:** Pořadová čísla tvoří „logickou řadu (spojitou či nespojitou)“, konstrukci volí poplatník a naplnění logické řady musí umět prokázat [PP str. 9–10].
- **Nejasnost:** V aplikaci vznikají mezery ze dvou důvodů.
  - Číslo se přidělí už při zobrazení QR kódu (je zároveň variabilním symbolem). Když zákazník nezaplatí, číslo propadne.
  - Po přeinstalaci, obnově ze zálohy nebo výměně telefonu začne nová řada s jiným číslem zařízení v čísle tržby. Tak se vyloučí duplicita čísel.
- **Otázka:**
  1. Je taková nespojitá řada logickou řadou ve smyslu metodiky, když pokladna lokálně eviduje každé propadlé číslo (číslo, čas, částku, důvod) a každý přechod na novou řadu (čas, důvod) a umí je exportovat?
  2. Stačí tato lokální evidence k prokázání logické řady, nebo FS očekává jiný doklad?
- **Pracovní interpretace:** ano a stačí. Formát `RRZNNNNNNN`: rok, číslo zařízení, pořadí v roce. Propadlá čísla a přechody se auditují a exportují.
- **Dopad:** `06` kap. 6, `16` kap. 6, `24` (nové Z místo posunu řady, O13). Záporná odpověď by znamenala přidělovat číslo až po zaplacení a QR kód s jiným VS (PR 5).

### D7 – `prvni_zaslani` po pokusu, který zařízení neopustil – **priorita 3**

- **Kontext:** „Hodnotou true se označí první pokus o zaslání tržby, bez ohledu na to, zda zaslání proběhlo úspěšně. Hodnotou false se označí každý další pokus“ [PP str. 5].
- **Nejasnost:** První pokus může selhat ještě v zařízení (chyba podpisu, nedostupné úložiště klíče, přerušení před odesláním). Zpráva tak FS nikdy nedošla. Pak není jasné, zda je další, skutečně odeslaný pokus „první“.
- **Otázka:** Má mít `prvni_zaslani` hodnotu `true` i zpráva, které předcházel jen pokus neúspěšný už v pokladním zařízení (zpráva neopustila zařízení)?
- **Pracovní interpretace:** `true`, dokud žádný pokus neopustil zařízení (R24). Přerušení během podpisu se dnes počítá jako odeslaný pokus (otevřená otázka O9).
- **Dopad:** R24, `16` kap. 5.4 a O9 (sloupec `odeslani_zahajeno`, PR 6, rozhodnout před zmrazením schématu v1).

### D8 – Minimální datum a čas tržby v produkci (Silvestr) – **priorita 3**

- **Kontext:**
  - ROZH 2.2.4 bod 4: tržba starší než minimální datum prostředí se označí propustnou chybou, POK se vydá. Uvedená minimální data: playground 01.07.2026, produkce před 01.01.2027 01.11.2026, produkce 01.01.2027 (bez času).
  - SEM s. 43: „Min. datum tržby: 01.01.2027 20:00 (přechod 01.11.2026)“ a pro playground „01.07.2026 20:00“.
  - Evidenční povinnost platí od 1. 1. 2027 (ZoET).
- **Nejasnost:** Zdroje se rozcházejí ve 20:00 a 0:00. Stánkový prodej o silvestrovské noci po půlnoci je typický případ. Nejasný je i význam „přechod 01.11.2026“, tedy zda lze produkci používat už před 1. 1. 2027.
- **Otázka:**
  1. Platí v produkci minimální datum a čas 1. 1. 2027 0:00 (místního času)? Je údaj 20:00 na snímku 43 nepřesný, nebo jde o čas v UTC?
  2. Co znamená období od 1. 11. 2026: lze v produkci před 1. 1. 2027 zasílat zprávy v ověřovacím, případně ostrém módu?
- **Pracovní interpretace:** 1. 1. 2027 0:00 místního času. Kontrola je navíc jen propustná, tržby po půlnoci se tedy evidují normálně. Před 1. 1. 2027 do produkce neposíláme (brána B-2 do fáze 5).
- **Dopad:** jen upozornění v onboardingu (`06` kap. 5, bod 7) a `00` Rozpory bod 2. Kód se nemění.

### D9 – Obnova certifikátu přes API CA EET: testování a chování – **priorita 3**

- **Kontext:**
  - API uvádí servery `https://ca.test.caeet.gov.cz/api` („Testovací prostředí“), `https://ca.zkus.caeet.gov.cz/api` („Zkušební prostředí“) a produkční `https://ca.caeet.gov.cz/api`.
  - ZAD: JWT musí obsahovat `exp` a `iat` a server odmítne `exp` víc než 5 min po `iat`. API uvádí jako minimální payload prázdný objekt.
  - API u `POST /request/renew` definuje odpověď 429.
- **Otázka:**
  1. Jsou testovací a zkušební server CA EET dostupné vývojářům a s jakými certifikáty na nich lze obnovu vyzkoušet (např. s testovacími certifikáty pro playground)?
  2. Platí pro JWT povinné `exp` a `iat` s rozdílem nejvýše 5 min (ZAD), nebo stačí prázdný payload (API)? Jakou odchylku hodin klienta server toleruje?
  3. Zůstává původní certifikát po obnově platný do konce své platnosti?
  4. Vytvoří opakované volání `renew` pro tentýž certifikát další žádost, když předchozí není dokončená? Jaké jsou limity, které vedou na 429?
- **Pracovní interpretace:**
  - JWT vždy s `exp` a `iat`, rozdíl ≤ 5 min.
  - Před novou žádostí kontrola nedokončených žádostí.
  - Starý certifikát se používá do aktivace nového.
  - Obnova se zatím netestuje.
- **Dopad:** `12` fáze 5 „Automatická obnova pokladního certifikátu“, `02` kap. 3.

### D10 – HTTP/2 – **priorita 4**

- **Kontext:** „Použití protokolu HTTP/1.1 je povinné“ [ROZH 2.3.2].
- **Nejasnost:** Síťová knihovna iOS neumožňuje HTTP/2 zakázat. Kdyby ho server někdy nabídl, iOS by ho použil. Dnes ho server nenabízí (vlastní test 12. 12. 2026).
- **Otázka:** Plánujete na službě nabízet HTTP/2? Bylo by spojení přes HTTP/2 přípustné, nebo má pokladna trvat na HTTP/1.1?
- **Pracovní interpretace:** server h2 nenabízí, přijato. Před ostrým provozem se to znovu ověří.
- **Dopad:** `19` O3, `12` fáze 6 (opakovaná kontrola ALPN). Kód se nemění.

### 3.11 Mapování a vyřazené body

| Zde | `16` kap. 15 | `00` Rozpory | Jinde |
|---|---|---|---|
| D1 | 2 | 3 | R17, `01` kap. 6, `04` kap. 7 bod 9, `12` fáze 6 |
| D2 | – | 3 (kód 4) | R17, R27, `16` kap. 5.10 |
| D3 | 5 | 3 (Fault) | R20, R28, `18` O5 |
| D4 | 1, 4 | 1 | `03` kap. 6 bod 1, 4 |
| D5 | – | – | `03` kap. 6 bod 16, `04` kap. 7 bod 16, `17` kap. 8 |
| D6 | 3 | – | `06` kap. 6, O13 |
| D7 | 7 | – | R24, O9 |
| D8 | 9 | 2 | `03` kap. 6 bod 6 |
| D9 | 9 | 4, 5 | `02` kap. 6.1 bod 1, 6.2 body 8–11 |
| D10 | 6 | – | `19` O3 |

**Vyřazeno z dotazu:**

- `16` kap. 15 dotaz 8 (OID politiky produkčního certifikátu): CP uvádí `1.2.203.19122063.10.1.102.x.y`, „kde x.y je verze.subverze politiky“. Hodnota se tedy může měnit s verzí politiky. Prostředí určujeme podle vydavatele a OID je jen doplňkové (N-4). Rozpor OID playgroundu (SEM s. 45 `…10.4…` vs. skutečné testové certifikáty `…10.2…`) na kód nemá vliv. Ověří se v S-testech (O8).
- `00` Rozpory bod 6 (legacy `.p12` na Androidu) a bod 7 (BKP podle třetích stran) nejsou otázky na FS.
- Výklad zákona mimo EET (účtenka podle zákona o ochraně spotřebitele) není dotaz na FS.

---

## 4. Text k odeslání

Hranaté závorky doplní autor. Bez interních zkratek. Odkazy jen na veřejné dokumenty.

---

**Komu:** epodpora@fs.gov.cz
**Předmět:** EET 2.0 – dotazy vývojáře pokladní aplikace (odmítnutá zpráva, opakování, SOAP Fault)

Dobrý den,

vyvíjím [open-source] pokladní aplikaci pro EET 2.0 určenou pro drobné prodejce, zejména stánkový prodej (Android a iPhone, hotovost a okamžitá QR platba, odesílání s frontou pro případ výpadku připojení). [Odkaz na projekt.]

Při implementaci podle zveřejněné dokumentace jsme narazili na několik nejasností. Ty se týkají hlavně situací, kdy zpráva není přijata. Prosím o Váš výklad. Otázky jsou seřazené podle důležitosti. Nejvíc nám záleží na bodech 1 až 3.

Odkazuji na tyto dokumenty zveřejněné na eet.gov.cz:
- „Formát a struktura údajů o evidované tržbě a popis datového rozhraní“, verze 1.2 z 25. 8. 2026 (dále „popis rozhraní“);
- „Popis položek datové zprávy s příklady jejich vyplnění“, verze 1.0 z 5. 10. 2026 (dále „popis položek“);
- prezentace ze semináře pro vývojáře 23. 6. 2026 (dále „prezentace“, číslo snímku = strana PDF);
- dokumenty CA EET („Postupy získání a obnovy certifikátu“ v2, OpenAPI „CAEET API – JWT Token“).

**1. Zpráva odmítnutá kritickou chybou (kódy 2, 3, 6, 7)**
Podle popisu rozhraní (kap. 2.2.3) se zpráva s kritickou chybou nepřijme a POK se nevydá. Lhůta 48 hodin (§ 20 zákona č. 180/2026 Sb.) se váže na překročení mezní doby odezvy. Prezentace (snímek 57) popisuje opravu chybně zaevidované tržby, nikoli tržby, jejíž zpráva přijata nebyla.
a) Je taková tržba nezaevidovaná a povinnost zaslat údaje trvá?
b) Jak ji správně doevidovat: opravenou zprávou se stejným pořadovým číslem tržby a původním datem a časem uskutečnění, nebo zprávou s novým pořadovým číslem? Má mít taková zpráva `prvni_zaslani` true, nebo false?
c) Jaká lhůta pro ni platí? Lze postupovat obdobně jako podle § 20 (bezodkladně po odstranění příčiny)?
d) Pokud je příčinou chyba pokladního software (typicky kód 3) a oprava vyžaduje jeho aktualizaci, smí poplatník mezitím dál prodávat a tržby doslat po aktualizaci?

**2. Chyba 4 a neplatný certifikát**
Zpráva se podepisuje celá a hlavička se při opakování mění, takže podepisujeme až při odeslání.
a) Je správné odeslat nezměněná Data tržby, která vznikla za platnosti certifikátu A, později a podepsaná novým certifikátem B téhož poplatníka (např. po vypršení, obnově nebo zneplatnění certifikátu A)?
b) Platí pro takovou tržbu lhůta podle § 20, když první pokus skončil chybou 4, nebo se kvůli neplatnému certifikátu vůbec neuskutečnil?
c) Má pokladna bez platného certifikátu prodej zastavit, nebo smí prodávat a tržby doslat po získání nového certifikátu?

**3. SOAP Fault, chyba 8 a chybějící odpověď**
Popis rozhraní připouští místo chybové zprávy SOAP Fault, nebo žádnou odpověď (kap. 2.2.3 a 3.5.4). Chyba 8 zahrnuje „technickou chybu nebo chybu dat“.
a) Kdy systém vrací SOAP Fault místo chybové datové zprávy? Je správné brát `faultcode` Server jako dočasnou chybu (opakovat později) a Client jako trvalé odmítnutí?
b) Může Fault Client vzniknout i z dočasné příčiny (např. přetížení nebo omezení na vstupní bráně)?
c) Má pokladna u chyby 8 vždy opakovat se stejnými Daty? Jak rozpozná „chybu dat“, kterou opakování nevyřeší?
d) Jaký HTTP status doprovází chybovou zprávu, SOAP Fault a chybu 4? Je správné řídit se obsahem odpovědi a HTTP status brát jen jako doplňkový údaj?
e) Když systém neodpoví vůbec, je správné postupovat jako při překročení mezní doby odezvy?

**4. Opakované zaslání**
Prezentace na snímku 53 doporučuje u chyb −1 a 8 opakovat „se stejným UUID“. Snímek 57 a popis položek (str. 5 a 33) uvádějí nové UUID.
a) Potvrzujete, že každé opakované zaslání má nové UUID?
b) Když systém zprávu už přijal a pokladna ji kvůli ztracenému potvrzení zašle znovu se stejnými Daty, vrátí původní POK, nebo nový? Je tržba v obou případech zaevidovaná jen jednou (popis rozhraní, kap. 4)?

**5. Okamžik tržby u okamžité QR platby**
Prodejce na stánku nezná přesný okamžik, kdy zákazník v bankovní aplikaci odeslal platbu. Vidí jen potvrzení na jeho telefonu.
a) Je přípustné uvést jako datum a čas uskutečnění okamžik, kdy prodejce v pokladně potvrdí „zaplaceno“ (bezprostředně po zhlédnutí odeslané platby), a v tom okamžiku tržbu evidovat?
b) Je přípustné evidovat tržbu už při zobrazení QR kódu (konkrétní objednávka existuje, popis položek str. 10) a při nezaplacení ji stornovat?

**6. Pořadové číslo tržby**
Pořadové číslo přidělujeme už při zobrazení QR kódu, protože slouží i jako variabilní symbol. Při nezaplacení číslo propadne. Po přeinstalaci nebo výměně telefonu začíná nová řada s jiným označením zařízení v čísle, aby se čísla neopakovala. Každé propadlé číslo (čas, částka, důvod) i každý přechod na novou řadu pokladna lokálně eviduje a umí je exportovat.
Je taková nespojitá řada logickou řadou ve smyslu popisu položek (str. 9–10)? Stačí tato evidence k prokázání?

**7. První zaslání**
Popis položek (str. 5) označuje hodnotou true „první pokus o zaslání … bez ohledu na to, zda zaslání proběhlo úspěšně“. Má být true i zpráva, které předcházel jen pokus neúspěšný už v pokladním zařízení (zpráva zařízení vůbec neopustila, např. chyba podpisu)?

**8. Minimální datum tržby v produkci**
Popis rozhraní (kap. 2.2.4) uvádí pro produkci minimální datum 01.01.2027 bez času. Prezentace (snímek 43) uvádí „01.01.2027 20:00 (přechod 01.11.2026)“.
a) Platí minimální datum a čas 1. 1. 2027 0:00 místního času? Tržby na stáncích po silvestrovské půlnoci jsou běžné.
b) Co znamená období od 1. 11. 2026: lze v produkci před 1. 1. 2027 zasílat zprávy v ověřovacím, případně ostrém módu?

**9. Obnova certifikátu přes API CA EET**
a) Jsou testovací a zkušební server CA EET uvedené v OpenAPI dostupné vývojářům? S jakými certifikáty na nich lze obnovu vyzkoušet?
b) Jsou v JWT povinné `exp` a `iat` s rozdílem nejvýše 5 minut („Postupy“), nebo stačí prázdný payload (OpenAPI)? Jakou odchylku hodin server toleruje?
c) Zůstává původní certifikát po obnově platný do konce své platnosti?
d) Vytvoří opakované volání renew další žádost, když předchozí ještě není dokončená? Jaké limity vedou na odpověď 429?

**10. HTTP/2**
Popis rozhraní (kap. 2.3.2) vyžaduje HTTP/1.1. Síťová knihovna iOS neumožňuje HTTP/2 vypnout, kdyby ho server nabídl (dnes ho nenabízí). Plánujete HTTP/2 nabízet? Bylo by spojení přes HTTP/2 přípustné?

Do Vaší odpovědi postupujeme takto:
- Odmítnutou tržbu označíme a upozorníme uživatele. Znovu se odešle jen ručně, se stejnými Daty.
- U chyb −1 a 8 a Fault Server opakujeme později. Fault Client bereme jako odmítnutí.
- Při každém opakování použijeme nové UUID, nový čas odeslání a `prvni_zaslani` false.
- Tržbu QR platbou evidujeme až potvrzením „zaplaceno“.

Pokud by bylo vhodnější některé body směřovat jinam, prosím o nasměrování.

Děkuji za odpověď.

S pozdravem
[jméno a příjmení]
[projekt, odkaz na repozitář]
[kontakt]

---

## 5. Po odpovědi FS

1. Odpověď uložit mimo veřejné repo, pokud obsahuje cokoli neveřejného. Do `docs/` dát jen výtah s datem odpovědi a označením „informativní výklad FS“.
2. Podle odpovědi aktualizovat:
   - D1: rozhodnout R17 (a)/(b) a `12` fáze 6;
   - D2: R27 a blokace;
   - D3: R20 a klasifikaci;
   - D4: `03` kap. 6 bod 1;
   - D5: `06` kap. 5.2;
   - D6: `06` kap. 6;
   - D7: O9 a R24;
   - D8: `00` Rozpory bod 2;
   - D9: `02` kap. 3 a 6;
   - D10: `19` O3.
3. Každou změnu chování zadat jako samostatný úkol (architekt → oponent → …, `15`). Výklad FS rozhodnutí nemění automaticky.
4. Bez odpovědi do 30 dnů: připomenout (formulář nebo infolinka). Bez odpovědi před ostrým provozem rozhodne autor R17 sám (`12` fáze 6).

---

## 6. Dopady na ostatní dokumenty (pro dokumentaristu, po odsouhlasení)

`docs/16` se v tomto úkolu nemění.

| Soubor | Co změnit |
|---|---|
| `docs/00` | rozcestník: řádek `26`. Rozpory: sloupec „Pracovní řešení“ u bodů 1–3 a 5 doplnit „dotaz `26` D4/D8/D1–D3/D9“. **Mění řídicí session.** |
| `docs/12` | fáze 5 „Dotaz na FS k rozporům“: odškrtnout až po odeslání (s datem). Fáze 6 R17: odkaz na `26` D1. **Mění řídicí session.** |
| `docs/16` kap. 15 | v příští verzi nahradit seznam odkazem na `26` (mapování kap. 3.11) a dotaz 8 označit jako vyřazený (CP: x.y = verze politiky) |
| `docs/17` | u bodů s odkazem na „dotaz na FS“ (kap. 4, 5, 8) doplnit `26` Dx |

---

## 7. Otázky pro autora (předány řídicí session)

1. **Rozdělení:** (A, doporučeno) jeden e-mail s 10 body, priority 1–3 nahoře; (B) dva e-maily: technický (D3, D4, D7, D9, D10) a výkladový (D1, D2, D5, D6, D8); (C) jen D1–D4 teď, zbytek později.
2. **Jménem koho:** (A, doporučeno) autor jako fyzická osoba a vývojář s odkazem na veřejný repozitář; (B) jen jménem projektu bez osobních údajů; (C) autor bez zmínky o open-source.
3. **Kanál:** (A, doporučeno) e-mail `epodpora@fs.gov.cz`; (B) datová schránka GFŘ (doložitelné, ale jen obecná podatelna, ID neověřeno); (C) kontaktní formulář.

Rozhodnuto 14. 12. 2026 (autor přes řídicí session): nález TLP:AMBER se neřeší, podklady FS jsou z veřejného webu FS pro vývojáře. Dotaz na zveřejnění těchto údajů proto v dokumentu není.

---

## 8. Agenti

Doplní se po review (kap. 9).

---

## Odkazy

- `00` Rozpory a nejasnosti; `16` kap. 5.2–5.4, 5.10, 12 (R17, R20, R24, R27, R28), 13 (O8, O9, O13), 15; `17`
- `01` kap. 2, 5, 6; `02` kap. 3, 6; `03` kap. 1.3, 6; `04` kap. 3.5, 7; `06` kap. 5.2, 6; `18` O5; `19` O3; `24`
