# 17 – Tahák pravidel EET (rejstřík)

Stav 12. 12. 2026. **Rejstřík, ne zdroj pravdy.** Každý bod odkazuje na kapitolu v `01`–`04` (případně `00`, `13`); při pochybnosti nebo kontrole platí odkazovaná kapitola. Rozpor taháku se zdrojem je chyba taháku.

## 1. Položky a formáty
- Povinné: `uuid_zpravy`, `dat_odesl`, `prvni_zaslani` (Hlavička); `eic_popl`, `id_jednotky`, `id_pokl`, `porad_cis`, `dat_trzby`, `celk_trzba` (Data). Nepovinné buď s hodnotou, nebo vynechat, nikdy prázdné; jen ASCII 32–126 → `01` kap. 3, `04` kap. 3.4 (§ 17)
- `celk_trzba` z haléřů: přesně 2 desetinná místa, desetinná tečka, bez úvodních nul, `-0.00` zakázáno, |x| < 100 mil.; skutečně přijatá částka v Kč → `01` kap. 3, `03` kap. 1.3 (`celk_trzba`)
- Časy lokálně pro ČR s posunem `+01:00`/`+02:00`, bez milisekund; `dat_trzby` = přijetí platby nebo dřívější vydání platebního příkazu → `01` kap. 3, `03` kap. 1.3 (`dat_odesl`, `dat_trzby`)
- `eic_popl` `CZ[0-9]{8,10}`, má odpovídat CN certifikátu (jinak varování 1) → `01` kap. 3, `03` kap. 1.3 (`eic_popl`)
- `id_jednotky` číslo EJ z DIS+; `id_pokl` unikátní v rámci EJ a času (dva telefony nesmí sdílet); `porad_cis` logická řada prokazatelná správci daně, storno má vlastní číslo → `03` kap. 1.3 (`id_jednotky`, `id_pokl`, `porad_cis`)
- `uuid_zpravy` patří k **pokusu o odeslání**, ne k tržbě; doporučena v4 → `01` kap. 3, `03` kap. 1.3 (`uuid_zpravy`)

## 2. Podpis a kanonizace
- Podepisuje se **jen `<soap:Body>`** (s `wsu:Id`); Exclusive C14N s `InclusiveNamespaces PrefixList` (`soapenv v4` u SignedInfo, `v4` u Transform); digest SHA-256; RSA-SHA256 (`xmldsig-more#rsa-sha256`, tj. PKCS#1 v1.5) → `01` kap. 4
- Certifikát v `wsse:BinarySecurityToken`, odkaz přes `SecurityTokenReference` → `01` kap. 4
- Žádný Timestamp, WS-Addressing ani jiná podepsaná část (hrozí odmítnutí jako útok) → `01` kap. 4, `02` kap. 1.3
- Celá zpráva včetně obálky nejvýš **12 kB** (jinak chyba 7) → `01` kap. 2, `02` kap. 1.3
- Podepisovat až při odeslání: certifikát musí platit v okamžiku zpracování na serveru → `01` kap. 4, `00` bod 6
- Golden data: vzorové podepsané zprávy FS → `01` kap. 4

## 3. Fronta a opakování
- Při každé tržbě **vždy okamžitý první pokus** (`prvni_zaslani=true`), i když síť vypadá nedostupná → `03` kap. 3.3 (náš výklad, bod 1), `04` kap. 3.5 (§ 16)
- Mezní doba odezvy **≥ 2 s**, nastavuje poplatník (§ 19) → `04` kap. 3.5, `03` kap. 3.1
- Po překročení: doslat **bezodkladně po pominutí příčiny, nejpozději do 48 h** od tržby; **posílat i po 48 h** (§ 20) → `04` kap. 3.5, `03` kap. 3.3, `00` bod 4
- Opakování = nové `uuid_zpravy`, nový `dat_odesl`, `prvni_zaslani=false`; **`Data` beze změny** (serializovat jednou a uložit) → `03` kap. 3.3, `01` kap. 3
- Opakovat jen bez POK (i když server zprávu přijal, ale POK nedorazil); ne dávkově ani „kdykoliv“, ale po obnovení spojení, s backoffem → `03` kap. 1.3 (`prvni_zaslani`), kap. 3.3
- FS páruje duplicity podle `eic_popl|id_jednotky|id_pokl|porad_cis|dat_trzby|celk_trzba` → `01` kap. 3, `00` bod 4
- Kontrola stáří tržby je jen propustná (varování 4, 5), pozdní doslání server neodmítne → `01` kap. 5.1, `02` kap. 1.3
- Stavový automat tržby (CEKA / POTVRZENA / ODMITNUTA) → `01` kap. 6; upozornění, když se tržba bez POK blíží 48 h → `03` kap. 3.3 (náš výklad, bod 4); konkrétně od 24 h → `04` kap. 6.1, `06` kap. 5.5

## 4. Klasifikace odpovědí
- POK 39 znaků (`UUIDv4-XX`); uložit POK, `dat_prij`, varování, `X-Global-Transaction-Id` → `01` kap. 5.1, kap. 2
- **−1 a 8** (a rezervované −2…−999) → dočasné, opakovat později, nezahlcovat → `01` kap. 5.2, `03` kap. 3.2–3.3
- **2, 3, 4, 6, 7 a SOAP Fault** → odmítnuto, vyžaduje zásah; opakování stejných dat nepomůže → `01` kap. 5.2, kap. 6, `03` kap. 3.3 (bod 6)
- Timeout, síť, HTTP 5xx → zůstává ve frontě (server při podezření na útok neodpoví vůbec) → `01` kap. 5.2, kap. 6, `02` kap. 1.3
- **Varování** (1, 2, 4, 5, 6, 7) nebrání přijetí: POK uložit, varování zobrazit → `01` kap. 5.1, `03` kap. 3.2–3.3
- Kód 0 jen v ověřovacím módu (`overeni=true`, neeviduje se, v ostrém provozu atribut vynechat) → `01` kap. 5.3, `03` kap. 3.4

## 5. Prostředí
- Playground vs. produkce: endpointy, minimální datum tržby, podpis odpovědí GFŘ → `02` kap. 1.1, `01` kap. 2
- Na playgroundu POK končí `-ff`, odpověď `test="true"`, POK není platný; v produkci `test` chybí → `01` kap. 5.1, 5.3, `02` kap. 1.1
- Testovací `.p12` pro playground (sdílené EIČ, platnost do 14. 5. 2027) → `02` kap. 4.3
- `debug` = playground, `release` = produkce; tržba se nikdy neodešle do jiného prostředí, než ve kterém vznikla → `13` bod 3
- Min. datum v produkci 0:00 vs. 20:00 (rozpor zdrojů, pracovně 0:00) → `00` Rozpory bod 2, `02` kap. 1.1

## 6. Storno
- Záporná tržba (§ 8), povinná při vrácení evidované tržby; částečné storno = jen vrácená část → `03` kap. 2.3, `04` kap. 2.9
- **Bez technické vazby** na původní zprávu: nové UUID, vlastní `porad_cis`, `dat_trzby` = okamžik vrácení peněz; vazba na původní tržbu jen v naší DB → `03` kap. 2.3, `06` kap. 12.1

## 7. Okamžik tržby u QR platby
- Okamžik = **vydání platebního příkazu** zákazníkem (§ 16 odst. 2); prakticky ruční „Zaplaceno“ prodejcem → `04` kap. 2.5, `00` bod 5, `03` kap. 1.3 (`dat_trzby`)

## Platí po merge `docs/16`
Schválené změny z návrhu modulu `core` (zdroj: `docs/16` ve větvi `docs/navrh-core`, kap. 12; promítnutí do `01` kap. 6 a `CLAUDE.md` předepisuje kap. 14). Po promítnutí se odstavec rozpustí do bodů výše.
- **R20:** SOAP Fault `Server`/`Receiver` → dočasná chyba (jako −1); `Client`/`Sender` a nerozpoznaný → odmítnuto.
- **R17:** kód 4 → tržba zůstává `CEKA` (ne `ODMITNUTA`), blokace odesílání do změny aktivního certifikátu.
- **R7:** upozornění na tržbu bez POK od **24 h**. **Rozpor:** `01` kap. 6 (ř. 157) má 40 h; `04` kap. 6.1, `06` kap. 5.5 a `12` (fáze 3) už mají 24 h.
