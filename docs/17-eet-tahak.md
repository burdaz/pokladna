# 17 – Tahák pravidel EET (rejstřík)

Stav 14. 12. 2026. **Rejstřík, ne zdroj pravdy.** Výklad nejasností a rozhodnutí bez dotazu na FS → `26`. Každý bod odkazuje na kapitolu v `01`–`04` (případně `00`, `06`, `12`, `13`, `16`); při pochybnosti nebo kontrole platí odkazovaná kapitola. Rozpor taháku se zdrojem je chyba taháku. ROZH = popis rozhraní FS v1.2 (v `docs/zdroje/`).

## 1. Položky a formáty
- Povinné: `uuid_zpravy`, `dat_odesl`, `prvni_zaslani` (Hlavička); `eic_popl`, `id_jednotky`, `id_pokl`, `porad_cis`, `dat_trzby`, `celk_trzba` (Data). Nepovinné buď s hodnotou, nebo vynechat, nikdy prázdné; jen ASCII 32–126 → `01` kap. 3, `04` kap. 3.4 (§ 17)
- `uuid_zpravy`: UUID v1–5, varianta 8/9/a/b, 36 znaků, doporučena v4; patří k **pokusu o odeslání**, ne k tržbě → `01` kap. 3, `03` kap. 1.3
- `celk_trzba` z haléřů: `((0|-?[1-9]\d{0,7})\.\d\d|-0\.(0[1-9]|[1-9]\d))` – 2 desetinná místa, bez úvodních nul, `-0.00` zakázáno; skutečně přijatá částka v Kč → `01` kap. 3, `03` kap. 1.3
- `dat_odesl`, `dat_trzby`: lokální čas ČR s `+01:00`/`+02:00`, bez milisekund; `dat_trzby` = přijetí platby nebo dřívější vydání platebního příkazu → `01` kap. 3, `03` kap. 1.3
- `eic_popl` `CZ[0-9]{8,10}`, má odpovídat CN certifikátu (jinak varování 1) → `01` kap. 3
- `id_jednotky` `[1-9][0-9]{0,8}` (číslo EJ z DIS+); méně než 2 cifry nebo poslední cifra mimo 1–4 → varování 6 → `01` kap. 3, kap. 5.1
- `id_pokl` `[0-9a-zA-Z.,:;/#\-_ ]{1,20}`, unikátní v EJ a čase (dva telefony nesmí sdílet) → `01` kap. 3, `03` kap. 1.3
- `porad_cis` `[0-9a-zA-Z.,:;/#\-_ ]{1,25}`, logická řada prokazatelná správci daně, storno má vlastní číslo → `01` kap. 3, `03` kap. 1.3. Klon DB, restart řady, nová DB vedle odložené → jen nové Z (nikdy posun řady), prodej stojí do rozhodnutí, fronta EET běží → `16` kap. 6.6.1, `24`. **Výjimka `NOVA_DB`** u nakonfigurované pokladny s prázdnou evidencí: obsluha smí potvrdit stávající Z, jen když je volné ze všech ostatních zdrojů (vynechá se pouze `DB_POKLADNA`), evidence je v téže transakci prázdná a volba je úplná (jinak `DB_POKLADNA` vylučuje tvrdě → nové Z) → `25` kap. 6.1 [odchylka od `24` kap. 5.2]
- Přidělení čísla `RRZNNNNNNN` jen **zvýšením řady po jedné** (`cislo_z_rady` + `rada_po_jedne`), v téže transakci jako vznik tržby nebo rezervace; řada se nikdy neposouvá ani nevrací; mezera vzniká jen propadlým QR číslem (`PROPADLO` s důvodem, evidence a audit `CISLO_PROPADLO`), jediné místo přidělení hlídá CI (Z15) → `25` kap. 3, 7, `26` D6, `16` kap. 6.3, 6.6.2
- Před přidělením čísla se kontroluje **věrohodnost hodin** zařízení (D-d, [naše]): rok mimo 2026–2099; čas před `MIN_CAS_KODU_S` (1. 12. 2026); čas o víc než 5 min před posledním záznamem v DB; před **ověřeným** časem FS (`dat_prij` s |`dat_prij` − `dat_odesl`| ≤ 600 s; neověřený čas neblokuje); rok pod **potvrzeným** rokem (z vlastních čísel, odložených DB a stavů řady v trezoru ≥ 2 různá Z); u nové produkční DB bez ověřeného času jednorázově potvrdit datum. Pravidlo „rok > rok(`dat_prij`) + 1“ **neplatí** (po pauze delší než rok by blokovalo natrvalo); hodiny napřed zachytí FS varováním 4 (`dat_trzby` > 2 h v budoucnosti). **Potvrzení času** obsluhou za PINem (token z verdiktu, přepočet v transakci, okno 10 min, audit): nelze u roku mimo rozsah, času před verzí kódu a času před ověřeným časem FS, roku pod potvrzeným rokem jen když ho dosvědčují odložené DB nebo trezor; lze u času před posledním záznamem, roku pod rokem z vlastních čísel a u jednorázového potvrzení data. Záznamy vzniklé po potvrzení se kontrolují znovu → `25` kap. 4, `16` kap. 6.2, `03` kap. 1.3 (`dat_trzby`)
- Hotovost core zaokrouhluje na celé Kč **polovinou od nuly** (24,50 → 25,00; −24,50 → −25,00) jen u prodeje celého hotově a storna `HOTOVE`, jako syntetická položka „Zaokrouhlení“; `celk_trzba` = skutečně přijatá (vrácená) částka; část placená QR je přesná, bez zaokrouhlení → `25` kap. 5.1, `03` kap. 1.3, 2.3, 2.4

## 2. Transport a odpověď
- HTTPS **TLS 1.2+** bez klientského certifikátu; ověřit certifikát serveru (řetězec + hostname); **nepinovat** leaf ani SPKI → `01` kap. 2, `02` kap. 1.2
- HTTP/1.1; `Content-Type: text/xml; charset=utf-8`, `SOAPAction: http://fs.gov.cz/eet/OdeslaniTrzby` → `01` kap. 2
- Vždy DNS jméno (ne IP), respektovat TTL, u každého nového spojení znovu DNS → `02` kap. 1.2
- Logovat `X-Global-Transaction-Id`; ověřovat podpis potvrzení (certifikát GFŘ, atribut O) → `01` kap. 2, kap. 5.2, `03` kap. 3.1
- Transport (`eet/transport`, `19`): **jeden POST bez opakování a bez follow-up** (`retryOnConnectionFailure(false)`, `followRedirects(false)`, `Authenticator.NONE`, bez poolu; tělo na OkHttp jednorázové, jinak by 503 + `Retry-After: 0`, 408, 401 a 407 vedly na druhý POST); 3xx se nesleduje (`REDIRECT`); bez `HttpTimeout`, `Logging` a interceptorů; pojistka enginu 30 s, mezní doba 2–20 s → `19` kap. 3, F18
- Tělo odpovědi max. **64 KiB po dekompresi** (streamem, ne přes `SaveBody`); neplatné UTF-8 → `NENI_XML`. Odpověď a HTTP status se hodnotí až v parseru → `19` kap. 3.4, `18`
- iOS: HTTP/1.1 vynutit nelze, v testu ALPN 12. 12. 2026 server h2 nenabídl (PG i produkce „No ALPN negotiated“; `Alt-Svc` produkce neověřeno, zopakovat před ostrým provozem – O3). `handleChallenge`: TLS výzvy default, HTTP výzvy 401 → zrušit (−999 → `Nedoruceno(SIT)`); 401 `Negotiate` CFNetwork zopakuje (přijaté riziko) → `19` kap. 0b
- **B-3:** nepodepsané záporné odpovědi (Chyba, Fault) jsou podvrhnutelné i po fázi 5 → UX „Zkusit znovu (stejná Data)“ první, zobrazit `transactionId` → `19` kap. 6
- **Brána B-2:** `posliSoap(PRODUKCE)` hází výjimku, dokud `OVERENI_PODPISU_ODPOVEDI = false` (do fáze 5), i pro ověřovací mód → `19` kap. 3.7

## 3. Podpis a kanonizace
- Podepisuje se **jen `<soap:Body>`** (s `wsu:Id`); Exclusive C14N s `InclusiveNamespaces PrefixList` (`soapenv v4` u SignedInfo, `v4` u Transform); digest SHA-256; RSA-SHA256 (`xmldsig-more#rsa-sha256`, tj. PKCS#1 v1.5); certifikát v `wsse:BinarySecurityToken` → `01` kap. 4
- Žádný Timestamp, WS-Addressing ani jiná podepsaná část (hrozí odmítnutí jako útok) → `01` kap. 4, `02` kap. 1.3
- Celá zpráva včetně obálky nejvýš **12 kB** (jinak chyba 7); náš výklad: **12 000 B** celé obálky v UTF-8 (O9 B) → `01` kap. 2, `02` kap. 1.3, `20`
- Podepisovat až při odeslání: certifikát musí platit při zpracování na serveru; mezitím expiroval → podepsat aktuálně platným → `01` kap. 4, `00` bod 6. Ve frontě nikdy podepsaná obálka; před pokusem `platny_do > teď + 10 min`, jinak blokace bez výjimky → `16` kap. 5.10. Neplatný nebo revokovaný certifikát → chyba 4 (K4: podpis, certifikát, CRL) → `03` kap. 3.2
- Klíč pro podpis i se zamčeným telefonem: iOS Keychain `AfterFirstUnlockThisDeviceOnly`, Android nikdy `setUnlockedDeviceRequired` ani `setUserAuthenticationRequired` → `16` kap. 5.10, `08` Omezení iOS bod 3

## 4. Fronta a opakování
- Při každé tržbě **vždy okamžitý první pokus** (`prvni_zaslani=true`, § 16) → `04` kap. 3.3; i při zdánlivě nedostupné síti → `04` kap. 6.1 bod 1, `03` kap. 3.3. Výjimka [naše]: jen když nejde podepsat ani odeslat (blokace `CERT_NEPOUZITELNY`, `PODPIS`, `PROSTREDI_NEPOVOLENO`) tržba vznikne, první pokus se neprovede a UI výrazně varuje; při ostatních blokacích se první pokus provede a blokaci zruší jen `PRIJATO` (pak hned doslání fronty), jiný výsledek ji nemění (R27) → `16` kap. 5.3. **Právní riziko:** bez pokusu nevzniká překročení mezní doby (§ 19), nepoužije se § 20 (48 h) a tržba není evidovaná včas → `04` kap. 3.5, kap. 6.1 bod 1
- `prvni_zaslani=true`, dokud žádný pokus neopustil zařízení (po lokální chybě podpisu nebo sestavení opět `true`, R24) → `16` kap. 5.4, `26` D7
- Mezní doba odezvy **≥ 2 s**, nastavuje poplatník (§ 19) → `04` kap. 3.5, `03` kap. 3.1. V aplikaci [naše] **2–20 s** (`pokladna.mezni_doba_ms` CHECK 2000–20000, `coerceIn`) → `16` kap. 4.3, `20` kap. 4.2
- Po překročení doslat **bezodkladně po pominutí příčiny, nejpozději do 48 h** od tržby; **posílat i po 48 h** (§ 20) → `04` kap. 3.5, `03` kap. 3.3, `00` bod 4
- Opakování = nové `uuid_zpravy`, nový `dat_odesl`, `prvni_zaslani=false`; **`Data` beze změny** (serializovat jednou a uložit) → `03` kap. 3.3, `01` kap. 3. Rozpor P s. 53 („stejné UUID“) je vyřešen: platí nové UUID → `00` Rozpory bod 1, `03` kap. 6 bod 1, `26` D4
- Opakovat jen bez POK (i když server přijal a POK nedorazil); po obnovení spojení s backoffem, ne dávkově → `03` kap. 1.3 (`prvni_zaslani`), kap. 3.3. Potvrzená tržba se už nikdy neposílá → `16` kap. 1
- Přijatý POK se zapisuje v `NonCancellable`, při chybě zápisu znovu (až 3×); selže-li i to, tržba zůstává `CEKA` a příští pokus dostane POK díky deduplikaci FS → `16` kap. 5.7
- Opakování: timeout `max(mezní doba, 10 s)` (R5); backoff exponenciální 15 s → 10 min, po −1/8/Fault `Server` min. 1 min; kód 8 a neplatná odpověď = backoff tržby (1 min → 1 h) → `16` kap. 5.8, 5.11
- FS páruje duplicity podle `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` (ROZH 4) → `01` kap. 3, `00` bod 4
- Kontrola stáří tržby je jen propustná (varování 4, 5), pozdní doslání server neodmítne → `01` kap. 5.1, `02` kap. 1.3
- Minimální datum tržby: produkce 1. 1. 2027 0:00 (seminář 20:00), playground 1. 7. 2026 0:00 (`02`) vs. 20:00 (`03`); i pod ním jen varování 5 → `26` D8, `00` Rozpory bod 2, `02` kap. 1.1, `03` kap. 1.3 (`dat_trzby`)
- Stavový automat tržby → `16` kap. 5 (zjednodušeně `01` kap. 6). Upozornění na tržbu bez POK od **24 h**, kritické od **48 h**, posílá se dál; počítají se i `ODMITNUTA` (R7); pro playground bez notifikace. **Notifikace 24 h se nezruší, dokud existují nevyřešené odložené (poškozené) DB** s tržbami `CEKA`; doslání z odložené DB je podmínka ostrého provozu (fáze 4) [naše, Q8 A] → `16` kap. 5.9, 13 O14, `22` kap. 6.6, `04` kap. 6.1, `06` kap. 5.5

## 5. Klasifikace odpovědí
- POK 39 znaků (`UUIDv4-XX`); uložit POK, `dat_prij`, varování, `X-Global-Transaction-Id` → `01` kap. 5.1
- **−1 a 8** (a rezervované −2…−999) → dočasné, opakovat později, nezahlcovat → `01` kap. 5.2, `03` kap. 3.2–3.3. Opakovaná 8 u téže tržby → zvláštní upozornění (PR 6, fáze 4) → `26` D3
- **SOAP Fault `Server`/`Receiver`** → dočasné (jako −1); **`Client`/`Sender` a nerozpoznaný** → odmítnuto (R20); SOAP 1.1 `faultcode` porovnávat podle lokální části před první tečkou (`Server.Busy` = `Server`, R28) → `01` kap. 5.2, kap. 6, `16` kap. 5.2, kap. 10 E4
- **2, 3, 6, 7** → `ODMITNUTA`, vyžaduje zásah; opakování stejných dat nepomůže → `01` kap. 5.2, kap. 6, `03` kap. 3.3 bod 6. Jiný (rezervovaný, neznámý) kladný kód → odmítnuto [naše] → `01` kap. 5.2. Zpět do fronty jen ručně se stejnými Daty; náprava s opravenými Daty: (a) stejné `porad_cis` s opravenými Daty, nebo (b) nová tržba s novým `porad_cis` a lokální vazbou (R17); rozhodne autor, doporučeno (a) → `26` D1. **Riziko:** odmítnutá tržba není zaevidovaná, nemá ochranu 48 h, hrozí § 24; kódy 3 a 6 se stejnými Daty neprojdou → `04` kap. 7 bod 9. Kód 6 = blokace `EIC`; 2× po sobě stejný kód 2, 3, 7 nebo Fault `Client` = blokace `SYSTEMOVA`, jiný kladný kód ne (R29); `SYSTEMOVA` zakládá i lokální `VELIKOST` (zpráva > 12 kB) a `SESTAVENI` (chyba sestavení, nekanonická Data); `ZASTARALA` (připravená zpráva starší 50 s podle monotónních i reálných hodin od `dat_odesl`, posun hodin dozadu nad 5 s – `jeCerstva`; pojistka v `odesli` 60 s / 15 s – se neodešle) neblokuje → `16` kap. 5.2, 5.3, `20` kap. 4
- **4** → tržba zůstává `CEKA`, odesílání blokované do změny certifikátu nebo zásahu; po změně se odešle automaticky (R17) → `01` kap. 6, `16` kap. 5.2–5.3
- U kódu 2 (a při podezření na útok) může server místo chybové zprávy vrátit SOAP Fault nebo neodpovědět vůbec (ROZH 3.5.4) → `01` kap. 5.2, `02` kap. 1.3
- Timeout, síť, HTTP 5xx → zůstává ve frontě → `01` kap. 5.2, kap. 6
- **Neplatná odpověď** [naše]: prázdný nebo neplatný POK (`POK_NEPLATNY`), chybějící či mimo 2020–2099 `dat_prij` (`DAT_PRIJ_NEPLATNY`), porušená struktura, **SOAP Fault bez kódu** (`STRUKTURA`), chybějící či jiné `uuid_zpravy` v potvrzení → tržba `CEKA` s backoffem a opakuje se. O výsledku rozhoduje tělo, ne HTTP status; 3xx = nedoručeno (`18`); `test` neodpovídá prostředí nebo kód 0 u ostré zprávy → blokace `ODPOVED_PROSTREDI`. `uuid_zpravy` v `Chyba` může chybět → `16` kap. 5.2, `01` kap. 6
- **Varování** nebrání přijetí: POK uložit, varování zobrazit. Kódy 1–7 → `01` kap. 5.1 (6 = formát `id_jednotky`, 7 = EIČ pověřujícího = EIČ poplatníka); neznámé (rezervované 8–999, ROZH 3.4.4) také nebrání přijetí [naše] → `01` kap. 5.1–5.2
- Kód 0 jen v ověřovacím módu (`overeni=true`, neeviduje se, v ostrém provozu atribut vynechat; FS připouští i `false`, my vynecháváme) → `01` kap. 5.3, `03` kap. 3.4

## 6. Prostředí
- Playground vs. produkce: endpointy, minimální datum, podpis odpovědí GFŘ → `02` kap. 1.1, `01` kap. 2
- Na playgroundu POK končí `-ff`, odpověď `test="true"`, POK není platný; v produkci `test` chybí → `01` kap. 5.1, 5.3, `02` kap. 1.1
- Testovací `.p12` pro playground (sdílené EIČ, platnost do 14. 5. 2027) → `02` kap. 4.3
- `debug` = playground, `release` = produkce; tržba se nikdy neodešle do jiného prostředí, než ve kterém vznikla; každé prostředí má vlastní DB (R1) → `13` bod 3, `16` kap. 7
- Release + dočasný vývojářský režim = playground jen ověřovací zprávy (`JEN_OVERENI`), žádný prodej (R22) → `13` bod 3, `16` kap. 7
- Prostředí certifikátu podle vydavatele (otisk rootu/SubCA z řetězce `.p12`), OID jen doplňkově; produkční OID neověřené (O8) → `02` kap. 2.1–2.2, `16` kap. 5.10
- Pojistka prostředí (vrstva 0, `27`): typ binárky × ID aplikace; blokace = žádná evidence ani doslání, lhůta 48 h běží; release + vývojářský režim jen PG/`JEN_OVERENI` (`PovolenaDb`, R22) → `27`, `16` kap. 7
- Číslo zařízení Z v `porad_cis`: 0 = playground, 1–9 = produkce (R8) → `06` kap. 6, `16` kap. 6.1

## 7. Storno
- Záporná tržba (§ 8); povinná jen při **kontaktním** vrácení evidované tržby, při vrácení převodem na účet ne (dobrovolně lze); částečné storno = jen vrácená část → `03` kap. 2.2–2.3 (PP str. 25–27), `04` kap. 2.9
- **Bez technické vazby** na původní zprávu: nové UUID, vlastní `porad_cis`, `dat_trzby` = okamžik vrácení peněz; `id_jednotky` a `id_pokl` podle místa a zařízení vrácení → `03` kap. 2.3. Vazba na původní tržbu jen lokálně → `06` kap. 5.4
- Lhůty obdobně jako u tržby (nejpozději při vrácení, 48 h při výpadku) → `04` kap. 2.9, kap. 3.5
- Storno původní tržby ve stavu `ODMITNUTA` core **povolí** (P3 A, rozhodnutí autora 14. 12. 2026), odešle jako každou jinou tržbu a vrátí varování `PuvodniOdmitnuta`: původní tržba není zaevidovaná (nemá ochranu 48 h, hrozí § 24), UI má vést k nápravě originálu → `25` kap. 0.7, 5.5, `26` D1, `04` kap. 7 bod 9. Storno nesmí přesáhnout zbytek (`celk_trzba` původní včetně spropitného + součet storen), povoleno i přes přelom roku → `25` kap. 5.5

## 8. Okamžik tržby u QR platby
- Okamžik = **vydání platebního příkazu** zákazníkem (§ 16 odst. 2) → `04` kap. 2.5, `03` kap. 1.3 (`dat_trzby`)
- [náš výklad] Prakticky ruční „Zaplaceno“ prodejcem, `dat_trzby` = tento okamžik (rozhodnuto, `26` D5) → `00` bod 5, `03` kap. 6 bod 16, `04` kap. 7 bod 16. Nezaplaceno → neeviduje se → `06` kap. 5.2
- Číslo (= VS) se přidělí při zobrazení QR; **nezaplacené QR číslo propadne** a nikdy se nepoužije podruhé: `ZRUSENO` (zrušeno v tomto běhu), `NEDOKONCENO` (rezervace z minulého běhu, nové Z po klonu nebo restartu řady); tržba vzniká až při „Zaplaceno“ (`dat_trzby` = tento okamžik, číslo je už přidělené) → `25` kap. 5.3, 5.4, 7, `26` D6
