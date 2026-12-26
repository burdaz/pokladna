# 25 – Návrh: prodej, číselná řada a volba Z (PR 5 `feat/core-prodej`)

**Stav: v3 – SCHVÁLENO autorem 14. 12. 2026 (P1–P8 = A, kap. 0.7). Implementace: PR 5a (odchylky kap. 0.8), PR 5b (odchylky kap. 0.9; Q1–Q8 = A).**

- v1 = architekt.
- v2 = 1. kolo review (`oponent`, `bezpecak`, `kontrolor-eet`).
- v2.1 = 2. kolo review; všichni tři: lze předložit autorovi.
- v3 = rozhodnutí autora P1–P8 (vše A), návrh schválen.

Změny v kap. 0.5–0.7, vypořádání v kap. 16. Větev `feat/core-prodej`. Rozhodnutí autora v kap. 0.7 a 14.

**Vazby:**

- `16` v3.7: kap. 3.3, 3.4, 4.3, 4.5, 5.4, 6 (zdroj), 7, 9, 11, 13 (O2, O15).
- `24` v3: kap. 14 – **všechny řádky „PR 5“ jsou závazné**, sledování v kap. 15; K1–K6 A.
- `22` v2.1: `zapis {}`, pravidlo pragmat v transakci (kap. 10), kap. 15.
- `20` v2.3: `priprav`, `<v4:Data>` beze změny, limit 12 000 B.
- `17` kap. 1, 6, 7, 8. `03` kap. 1.3, 2.3, 2.4. `06` kap. 5, 6, 11, 12.1.

**Výchozí kód:** `main` `6bbb153` (PR 2, 2b, 2c, 3a–3c). Kde se kód liší od `16`/`24`, platí kód (kap. 1.2).

Jen návrh: signatury, pseudokód, SQL, tabulky a testy, žádný produkční kód. `docs/16` se nemění, navržené změny jsou v kap. 17.

**Značení:**

- **[R]** rozhodnuto v `16`/`22`/`24`/`13`;
- **[D]** drobnost, zvolena doporučená varianta;
- **[P n]** rozhodne autor (kap. 14);
- **[MERGE]** podmínka merge;
- **[ODCHYLKA]** odchylka od schváleného `16`/`22`/`24`, s důvodem.

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **Jediné místo přidělení čísla:** `PrideleniCisla.prideleni` (hotově, QR rezervace, storno).
  - Běží uvnitř `ZapisDb.zapisovaTransakce` na `zapis.dispatcher`.
  - Prvním krokem je `predProdejem`: `overZarizeniProProdej()` + kontrola hodin.
  - `zaplacenoQr` čísla nepřiděluje, volá ale `predProdejem` i kontrolu proti trezoru [MERGE] (kap. 3).
- **Kontrola proti trezoru** [MERGE]:
  - přidělení odmítne `n ≤ posledni` v trezoru pro `(rok, Z)`;
  - `zaplacenoQr` odmítne rezervaci, je-li `posledni` její řady v DB < trezor;
  - obojí vystaví `RESTART_RADY`;
  - v PRODUKCI bez podpory stavu řady prodej stojí (`TREZOR_BEZ_PODPORY`, fail-closed).
- **Transakce a následné kroky běží v `NonCancellable`.** Po commitu je výsledek vždy `Ok`, i když selže háček nebo zápis do trezoru (kap. 3.2).
- **Kontrola hodin** je čistá funkce (kap. 4):
  - pravidlo `ROK_ZA_CASEM_FS` z `16` 6.2 je vypuštěné, protože trvale blokovalo po sezónní pauze [ODCHYLKA];
  - čas FS se bere jen ověřený (±600 s) [zúženo v PR 6: ±300 s a v PRODUKCI jen s ověřeným podpisem, `28` kap. 13];
  - audit `NEVEROHODNY_CAS` se commitne.
- **Doplňkový zdroj** [P1]: doporučen čas FS v trezoru + jednorázové potvrzení data u nové produkční DB.
- **Úniková cesta pro hodiny napřed** [P2]: potvrzení s tokenem, přepočtem v transakci a vylučováním podle snímku `id`/`rowid` (ne podle času).
- **`ProdejService`** vrací typované výsledky; tržba vzniká `CEKA`, první pokus je PR 6.
- **Data:**
  - sestaví se jednou z aktuální konfigurace, limit 512 B;
  - kontrolují se stejnou funkcí jako v `priprav` [P6];
  - `celk_trzba` = skutečně přijatá částka;
  - zaokrouhlení hotovosti spočítá core deterministicky, spropitné je doplněk.
- **QR (N3):** rezervace z minulého běhu → `NedokoncenaQr`. Rezervace s klonem nebo restartem řady propadne podle `24` 14.
- **Volba Z:**
  - funguje i bez rozhodnutí;
  - povinná odpověď „Používali jste aplikaci dříve?“ je přímo v API;
  - nové Z se zapíše v jedné transakci: nejdřív audit, pak změna;
  - DB triggery změnu Z a instalace bez auditu odmítnou;
  - značka se zapíše až po commitu, i když se DB mezitím zavře.
- **Schéma:** tabulky beze změny, 9 nových triggerů a 2 indexy (kap. 2.5).
- **`BranaDb` počítá operace** (čtení i `hlasPoskozeni`) a `zavri()` na ně počká. Požadavek `22` 15 se tím plní už v PR 5.
- **CI:** nová pravidla Z15, Z15b, Z15c, zpřísněná Z16 a zúžená Z14c, pro všechny produkční `.kt` (kap. 2.6).
- Doporučeno rozdělit na PR 5a a 5b [P7].

### 0.2 Rozsah

- **Číselná řada a hodiny:**
  - číselná řada a stav řady v trezoru;
  - kontrola hodin, potvrzení času a data.
- **Prodej (`ProdejService`):**
  - hotově, QR, kombinovaná platba;
  - Zaplaceno, Zrušit, storno;
  - doplněk (zaokrouhlení, spropitné).
- **Tržba a evidence:**
  - vznik tržby `CEKA` se zkontrolovanými Daty;
  - propadlá čísla a dotaz nad nimi;
  - audit.
- **Konfigurace:**
  - volba Z a `id_pokl`;
  - konfigurace pokladny (bez prodejce).
- **Infrastruktura:**
  - počítadlo operací `BranaDb`;
  - triggery, labely, pravidla CI.

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| první pokus, fronta, blokace, `StavFronty`, lhůty 24/48 h | PR 6; PR 5 volá jen háček `PoVznikuTrzby` (no-op) |
| zápis času FS do trezoru po `PRIJATO` [P1 A], kontrola potvrzeného času proti první odpovědi | PR 6 |
| certifikát, limit DER, shoda EIČ konfigurace × certifikát | PR 4 |
| skutečný trezor, `prechodneKody`, zákaz produkční DB bez trezoru | PR 7 |
| UI dialogů (klon, neodeslané tržby, opravy na jednom zařízení) | fáze 4 |
| prodejce, SPAYD, CSV export, obnova zálohy | fáze 4 |
| ověřovací zprávy v `JEN_OVERENI` (O12) | před zmrazením v1 |

**Podmínka vydání:** žádný release (ani interní) s PR 5 bez PR 6. Bez háčku PR 6 se tržby neodesílají (§ 16, `04` 3.3; kontrolor 10).

### 0.4 Hranice PR 5 × PR 6

| | PR 5 | PR 6 |
|---|---|---|
| tržba | vznik `CEKA`, `data_xml`, položky, rozpad platby, `puvodni_trzba_id` | přechody, `dalsi_pokus_po` |
| pokus | nevzniká | T4–T10 |
| po commitu | stav řady do trezoru; `PoVznikuTrzby.poVzniku(id)` no-op | `odesliPrvni(id)` ve scope core (UI nečeká) |
| čas | kontrola kap. 4 (čte ověřený `dat_prij` z pokusů a `casFs`) | zápis `casFs` (±600 s; [ZMĚNA `28` 13.4] ≤ 300 s, jen první zaslání, kap. 4.4), `ODCHYLKA_CASU` z odpovědi, varování FS 4 |
| `overZarizeniProProdej` | jen prodejní cesty | nikdy (doslání běží i při rozhodnutí) |
| Data | serializace a kontrola jednou | `priprav` s Daty bajtově beze změny |

### 0.5 Změny ve v2 (1. kolo review)

1. **Pravidlo `ROK_ZA_CASEM_FS` vypuštěno.** Po pauze delší než rok trvale blokovalo (kontrolor 1, oponent 2, bezpecak S2) [ODCHYLKA `16` 6.2, `06` 11]. Hodiny napřed hlásí FS varováním 4 (PR 6/8).
2. **Kostra transakce:** transakce i kroky po commitu v `NonCancellable`; po commitu vždy `Ok`; interní obal mimo veřejný sealed typ (oponent 1, 23).
3. **`zaplacenoQr` kontroluje trezor:** porovná řadu rezervace s trezorem (oponent 3).
4. **Potvrzení času (P2 A):**
   - token z verdiktu, přepočet v transakci, okno 10 min (bezpecak S1, oponent 4);
   - vylučování podle snímku `max(id)`/`max(rowid)`, ne podle času (bezpecak V1);
   - dotazy bez `OR`, nové indexy (oponent 6, 16).
5. **Fail-closed `TREZOR_BEZ_PODPORY`** (bezpecak V2). Trvale nečitelné stavy řady spadají pod K5 (bezpecak S3).
6. **Ověřený čas FS:** jen `dat_prij` pokusu s \|`dat_prij` − `dat_odesl`\| ≤ 600 s (oponent 5, bezpecak S2) [zúženo v PR 6: ≤ 300 s a v PRODUKCI jen pokus s ověřeným podpisem odpovědi, `28` kap. 13].
7. **Audit před změnou Z a instalace** + triggery, které změnu bez auditu odmítnou (bezpecak S4).
8. **CI pravidla zpřísněna** proti obejití (bezpecak S5, oponent 12).
9. **`BranaDb` počítadlo operací v PR 5** (oponent 9). Čtení jdou přes dispečer a bránu (bezpecak N6).
10. **`zvolZ` po commitu:** zavření DB → značka přímo přes trezor, výsledek `Zmeneno` (oponent 7). Vyřešení `RESTART_RADY` nenastavuje `CEKA_BLOKUJE` (oponent 21).
11. **`NOVA_DB` při nakonfigurované pokladně** smí potvrdit stávající Z (oponent 8) [ODCHYLKA `24` 5.2].
12. **`drivePouzivano` povinně v API** (oponent 10). Kontrolní součet EIČ jen varování s potvrzením (kontrolor 3). Změna EIČ jen bez neodeslaných tržeb (oponent 11).
13. **Doplněk k přijaté částce:** zaokrouhlení a spropitné; Data = skutečně přijatá částka (kontrolor 2).
14. **Nové triggery:** `rada_po_jedne`, `trzba_shoda_cisla` (oponent 13, bezpecak N1, N2).
15. **Limit Dat 512 B** (kontrolor 8). Validace: přetečení, znaky Unicode Cf (bezpecak N3).
16. **Rok odložených DB v auditu volby** (oponent 20): zbytkové riziko R9 z v1 zaniká.
17. **Nová varování:** `PredMinimalnimDatem`, `DokoncenoPozde` (kontrolor 5, 6).
18. **Otázky přepracovány:**
   - P1 = A + potvrzení data u nové DB; tvrzení o hranici varování 5 ověřeno v `03` 1.3: „více než 2 roky do minulosti“ (oponent 19);
   - P2 s riziky a variantou B;
   - P3 nově formulované + varianta C;
   - P4 abeceda bez 0/O a 1/I;
   - P6 přesné vyčlenění.

### 0.6 Změny ve v2.1 (2. kolo review)

1. **P3:** varianta C označena jako v rozporu s § 16/§ 8, nedoporučená; riziko A upřesněno (kontrolor N1).
2. **Změna EIČ:** místo zákazu varování s počtem neodeslaných tržeb a potvrzením; odůvodnění podle `03` 1.3 (kontrolor N2).
3. **`NOVA_DB` se stávajícím Z:** výslovné podmínky (a)–(c) a testy (kontrolor N3).
4. **`trzba_shoda_cisla`:** výslovně `c.porad_cis = new.porad_cis`; vztah k doporučené (zatím neschválené) R17 (a) → nová otázka **P8** (oponent N1, kontrolor N4).
5. **Triggery auditu Z a instalace:**
   - `EXISTS db_info` (deterministická fail-closed hláška);
   - vazba instalace na `pokladna.zmeneno`, `zmenitZarizeni` před `novaInstalace`;
   - nový `pokladna_z_audit_insert` (bezpecak N-2.1, N-2.2; oponent N2, N3).
6. **Zaokrouhlení hotovosti** počítá core deterministicky (na celé Kč, \|x\| ≤ 50 hal., bezpecak). Storno smí mít zaokrouhlení (kontrolor N5).
7. **K5 pro stavy řady** se počítá podle `op=STAVY` bez ohledu na kód; trvale selhávající zápis stavu → trvalé upozornění. Vyklízení trezoru: pořadí a změna KDoc/`FakeTrezor` už v PR 5 (bezpecak N-2.3, oponent N6).
8. **CI Z15d:** `driver.execute`/`executeQuery` jen v `db/` (bezpecak N-2.4).
9. **Kostra transakce:** opraven komentář o zrušení; `ProdejService.posledniTrzba()`; zápis značky ve `zvolZ` uvnitř `NonCancellable`; dotazy `…Po` přes `ORDER BY … LIMIT 1` (oponent N4, N5).
10. **Testy:** doplněn seznam dotčených testů 2b/2c (oponent N2), storno se spropitným (oponent N7).

### 0.7 Rozhodnutí autora (v3, 14. 12. 2026)

Autor odpověděl na P1–P8 (kap. 14) přes řídicí session a návrh **schválil**. Všude varianta **A**:

| Otázka | Rozhodnutí |
|---|---|
| P1 | čas FS v trezoru (zápis jen při shodě ±10 min) + jednorázové potvrzení data u nové produkční DB |
| P2 | potvrzení času obsluhou za PINem s tokenem, přepočtem v transakci, oknem 10 min a auditem |
| P3 | storno odmítnuté tržby povolit, hned odeslat, varovat a vést k nápravě originálu |
| P4 | výchozí `id_pokl` = `MOBIL-` + 4 náhodné znaky bez 0/O, 1/I |
| P5 | vyčerpání Z: v1 jen srozumitelná hláška a podpora |
| P6 | veřejná `EetPriprava.kontrolaDat` v `eet`, volaná i z `priprav` (GoldenTest, SignatureJvmTest, `verify_template.py`) |
| P7 | rozdělit: **5a** prodej, **5b** volba Z a konfigurace pokladny |
| P8 | `trzba_shoda_cisla` hlídá jen první tržbu k číslu |
| Zaokrouhlení (14. 12. 2026, po review kódu 5a) | hotovost na celé Kč **polovina od nuly**, symetricky pro prodej i storno: 24,50 → 25,00, −24,50 → −25,00 (kap. 5.1) |
| Q1 (14. 12. 2026, implementace 5b) | QR zaplacená před restartem řady: `ProdejService.zaevidujPropadlouQr(poradCis, celkem, castHotove)` po volbě Z, když obsluha potvrdí „platba už přišla“; jen číslo propadlé po `RESTART_RADY`, jen jednou, částky = rezervace; nové QR číslo + tržba v jedné transakci přes `prideleni`, audit vazby (typ podle Q5) (kap. 0.9) |
| Q2 (14. 12. 2026, implementace 5b) | audit povolí právě jednu změnu instalace: trigger AFTER UPDATE OF `instalace` zapíše značku spotřebování (kap. 0.9) |
| Q3 (14. 12. 2026, review 5b) | Zaplaceno s `RestartRady` zapíše záznam stisku; zaevidovat jde jen číslo s ním, `dat_trzby` = `uzavren` nového čísla = čas stisku; trigger svázaný i s tímto záznamem (kap. 0.9) |
| Q4 (14. 12. 2026, review 5b) | trvalé upozornění „propadlá QR po restartu čeká na rozhodnutí“ odvozené z DB do zaevidování nebo odmítnutí; `ProdejService.odmitniPropadlouQr`; `PropadleCislo.poRestartu`, `zaevidovanoJako` (kap. 0.9) |
| Q5 (14. 12. 2026, review 5b) | vazba má nový typ auditu `QR_PO_RESTARTU` (výčet, CHECK); `OPRAVA_PLATBY` zůstává volný (kap. 0.9). **Výjimka (autor 19. 12. 2026, varianta A):** QR po obnově ze zálohy (propadlá `OBNOVA_ZALOHY`, trigger `QR_PO_RESTARTU` pustí jen `NEDOKONCENO`) nese vazbu v `OPRAVA_PLATBY` s prefixem `obnova;`; prefix není oprávnění ke změně platby, budoucí `opravitZpusobPlatby` ho ignoruje |
| Q6 (14. 12. 2026, review 5b) | ruční vyloučení Z (`drivePouzitaZ`) vázané na rok auditu jako `posledniCislo`: tvrdě pro rok ≥ aktuální − 1, starší se ignoruje (kap. 0.9) |
| Q7 (14. 12. 2026, ověření 5b) | Zaplaceno při trvajícím `RESTART_RADY` (zjištěném při otevření nebo jiným prodejem) zapíše záznam stisku bez `predProdejem` (po kontrole hodin) a vrátí `RestartRady`; dál stejná cesta jako Q3. Přijaté riziko dvojí evidence u staré kopie DB (kap. 0.9, 13, 17) |
| Q8 (14. 12. 2026, ověření 5b) | u `NOVA_DB` a onboardingu snímek konců starých řad (`konce;rady=…`) ze všech čitelných zdrojů (odložené DB, trezor jako dolní mez) za rok a rok − 1, před auditem vyřešení; neúplné čtení s příznakem (kap. 0.9, 8) |

**Upřesnění k P8:** R17/D1 (`16` kap. 12) **není schválená**. Varianta (a) „stejné `porad_cis` s opravenými Daty“ je jen doporučená a autor o ní rozhodne před zmrazením schématu v1. P8 A ji nepředjímá, jen jí nebrání.

### 0.8 Implementace 5a: odchylky od návrhu (14. 12. 2026)

Chování a schéma podle v3; jde o upřesnění a nutné technické úpravy. Volba Z, `zalozPokladnu`, `upravPokladnu`, ruční vyloučení a `navrhZ` jsou PR 5b (labely a triggery už jsou ve schématu 5a). Pokladnu nastavují testy 5a fixturou.

**`eet` (P6 A)**

- `EetValidation` rozdělena na `validateHlavicka` a `validateData` (`validate` = obojí, beze změny výsledku). `kontrolaVstupu` kontroluje nejdřív Data (`kontrolaDat`), pak hlavičku. Popis vady hodnot Dat začíná `Data:`, hlavičky `Hlavička:` (dřív společné `Vstup:`); kategorie `SESTAVENI` se nemění.
- `kontrolaDat` sama odmítne vstup delší než 12 000 znaků (pro samostatné volání z `core`; `priprav` délku kontroluje už před ní).

**Schéma a labely**

- Labely navíc proti kap. 2.4: `Pokus.existujePrijato` (pravidlo 6, „existuje pokus `PRIJATO`“) a `Trzba.posledniTrzba` (`ProdejService.posledniTrzba`).
- `posledniTypuSPrefixem` a `pocetTypuSPrefixemOd` mají podmínku `:prefix = substr(detail, 1, length(:prefix))`: v pořadí z kap. 2.4 SQLDelight odvodil typ `:prefix` z `length()` jako `Long`.
- **Navíc proti kap. 2.5 (review kódu 5a, bezpecak 4, oponent N2, N7):** trigger `rada_od_nuly` (řada vzniká s `posledni = 0`); `rada_po_jedne` navíc odmítne zvýšení, když k dosavadnímu `posledni > 0` neexistuje číslo (dvě zvýšení bez čísla by daly mezeru bez `PROPADLO`); index `udalost_typ ON udalost (typ, id)` pro dotazy auditu při každém prodeji. Celkem 10 triggerů a 3 indexy; invariant `count = posledni` tak drží DB pro každou řadu. Obnova ve fázi 4 přehrává řadu po jednom (číslo za číslem).

**Přidělení a prodej**

- `PrideleniCisla.prideleni(ucel, kontrola, sestavData)`: parametr `kontrola` běží hned po `predProdejem` a před výpočtem `n`. Storno (`PUVODNI_NEEXISTUJE`, `NENI_PRODEJ`, `PREVYSUJE_ZBYTEK`) a `RezervaceExistuje` se tak vyhodnotí až po `overZarizeniProProdej()`, aby `predProdejem` zůstalo prvním krokem i u storna (kap. 5.5 měla kontrolu storna před přidělením).
- `potvrdCasTelefonu`: je-li čas při přepočtu už věrohodný, vrátí `Ok` a nic nezapíše.
- P3 A „varovat“: nové `VarovaniProdeje.PuvodniOdmitnuta` u storna tržby `ODMITNUTA`.
- `ChybaVstupu` jako sealed typ s objekty `CastkaMimoRozsah`, `CastHotoveNeplatna`, `SoucetPolozek`, `Polozka(index)`, `PrilisPolozek`, `Doplnek`. Zakázané znaky v názvu položky = řídicí znaky a celá kategorie Unicode Cf (`CharCategory.FORMAT`, nadmnožina rozsahů z kap. 5.1).
- `Doplnek.Zaokrouhleni` s výsledkem 0 hal. syntetickou položku nevytváří. Spropitné u QR se ukládá jako položka rezervace a přejde do tržby.
- Čtení `posledniTrzba`, `otevrenaRezervace`, `propadlaCisla` vracejí `ProdejVysledek<…>` (odchylka od signatur kap. 2.1, oponent S2): `Ok(null)`/`Ok(∅)` = opravdu nic, chyba čtení (zavřená DB, I/O) = `DbNedostupna`/`Chyba` – „žádná tržba“ při chybě by UI vedlo k dvojímu prodeji, „žádné mezery“ ke ztrátě evidence propadlých čísel.
- `rokOdl` z auditu volby se čte z celé historie (`auditVolbyOd(0)`). `PokladnaCore.rokyOdlozenych` plní `nactiVolbuZ(r)` z 2c (doplněno v 5a). **[ODCHYLKA kap. 4.3, oponent S1]** Rok odložených DB se bere jen z věrohodně přečtených DB (bez `NEVEROHODNA_DATA`) a jen roky ≤ rok(teď) + 1; filtr se uplatní na **každou** hodnotu (paměť i každý `rokOdl` z auditu) před maximem, takže vadný rok neskryje platný (D2); `KontrolaHodin` vyšší rok ignoruje i jako pojistka. Vadná nebo cizí odložená DB s rokem 2099 tak pravidlem 5 (nepotvrditelným) neblokuje prodej natrvalo. Test `RokOdlozenychTest`.
  - **Zbytkové riziko (vědomý kompromis proti DoS, D2, bezpecak N2):** hodiny posunuté o ≥ 2 roky zpět odložené DB neodhalí (jejich rok je pak nad rok(teď) + 1 a ignoruje se). Chytí je vlastní čísla v DB (pravidla 3, 5), stavy řady v trezoru (≥ 2 Z) a čas FS (pravidlo 4).

**Stav řady v trezoru**

- `ZarizeniTrezor.casFs`/`ulozCasFs` jsou abstraktní (bez výchozí implementace); testovací dvojníci doplněni. Obal `BezpecnyTrezor` má `ulozStavRady`, `casFs`, `ulozCasFs`.
- `casFs` nečitelný (`Nedostupny`) = celé načtení stavu neúspěšné (audit `op=STAVY;kod`), stejně jako nečitelné stavy.
- `OperaceTrezoru.ZAPIS_RADY` (audit `op=ZAPIS_RADY;kod`). Trvalé upozornění po K5 zápisu zmizí po dalším úspěšném zápisu.
- Review kódu 5a: čtení trezoru před prodejem má limit 3 s (`StavRadyTrezor.LIMIT_CTENI`, oponent N1); vypršení = nedostupný trezor s kódem `KOD_CASOVY_LIMIT` (audit `op=STAVY`, K5). Čtení je single-flight i přes limit (R1): běžící čtení se nespouští znovu, další prodej čeká na totéž a pozdní úspěch použije; časovač běží na `Dispatchers.Default`. Zavírání (zrušený scope core) se jako nedostupnost nehlásí (D1). Po zotavení (čtení zase projde) blokující upozornění K5 hned zmizí. Upozornění `TrezorNedostupny` z kroku 7 nese blokaci i z K5 stavu řady v běhu (oponent N3). `poCommitu` přijme jen rok 2026–2099 a ≤ rok(teď) (bezpecak 3). `TokenPotvrzeni` nese prostředí; token z jiného prostředí `potvrdCasTelefonu` nepřijme (bezpecak 5).
- Pořadí vyklízení při stropu 27: v rámci téhož roku odpadne dříve založená položka. Krok (3) „rok − 1“ při 9 Z na rok prakticky nenastane (strop zaplní jen roky mimo rok položky a rok − 1).

**`RESTART_RADY` z prodeje (oponent N8)**

- `vystavRestartRady` u T2a přes přelom roku: rozhodnutí nese `rok = rok(teď)` (např. 2027), rozdíl patří řadě rezervace (2026). Prodej zastaví i v novém roce (konzervativní, fail-closed). Opakovaný krok 7 z registru (`!k.uplny`) může rozhodnutí z prodeje přepsat na `null`; další prodej pak rozdíl zjistí znovu (b) nebo T2a. 5b musí při volbě Z počítat s `rozdil.rok ≠ r.rok`.

**Vydání**

- Podmínka „žádný release s PR 5 bez PR 6“ (kap. 0.3, kontrolor-eet N2) platí i pro 5a; do `docs/12` ji zapíše řídicí session.

**Počítadlo `BranaDb`**

- `operace {}` zvýší počítadlo **před** kontrolou stavu (souběh se `zavri()` neunikne čekání); `ZapisDb.zapis {}` se počítá také. `hlasPoskozeni` se počítá i u zavřené instance.

**CI (kap. 2.6)**

- Z14c: deklarace `fun ulozStavRady`/`fun ulozCasFs` povolená kdekoli (implementace trezoru v PR 7); volání jen `platform/BezpecnyTrezor.kt` a `rada/StavRadyTrezor.kt`. Typ `StavRadyTrezor` smí i `rada/PrideleniCisla.kt` a `PokladnaCore.kt` (vznik a předání), nikdy `zarizeni/` ani mimo `core`. Samotest „Z14c mimo core (shared)“ s delegujícím voláním `x.ulozStavRady(…)` nově čeká porušení.
- Z14c `poCommitu` jen ve tvaru `stavRady.poCommitu` / `::poCommitu` (obecný identifikátor, např. parametr, je volný; oponent N6).
- Z15d navíc chytá `.execute(null|číslo, …)` s libovolným jménem driveru, `execute(null, …)` bez tečky (`with(driver) { … }`), reference `::execute`/`::executeQuery` a identifikátor `driver`/`SqlDriver` mimo `db/` (výjimky `PokladnaCore.kt`, `rada/PrideleniCisla.kt` kvůli `currentTransaction()`, `zarizeni/CteniZarizeni.kt`; bezpecak 1).
- Z16 navíc typový argument (`transactionWithResult<T> {`), `newTransaction` a reference `::transaction` (bezpecak 1).
- Z15c u řízení transakce hlásí literál, který začíná SQL příkazem a končí nebo pokračuje `;` (`BEGIN [IMMEDIATE …]`, `COMMIT;`, `ROLLBACK [TO]`, `SAVEPOINT x`, `RELEASE x`), bez ohledu na velikost písmen; jinak by hlásil např. typ buildu `"release"` nebo log „Rollback selhal“.
- Z17 (bezpecak 2): `udalostQueries.zapsat` jen `db/`, `prodej/AuditProdeje.kt`, `rada/StavRadyTrezor.kt`, `rada/VolbaZ.kt` (5b), `zarizeni/KrokZarizeni.kt`, `PokladnaCore.kt`; literál `"potvrzeno;` jen `AuditProdeje.kt` (audit funguje jako oprávnění: potvrzení času, audit změny Z).
- Nová pravidla platí jen pro `.kt` (labely jsou v `.sq`).
- **Známé meze kontroly** (samotest `znamaChyba`, opravená mez samotest shodí – oponent N5): pojmenované argumenty `execute(identifier = null, …)`, identifikátor v proměnné `d.execute(id, …)` přes jiný než `driver` objekt, šablona `"${"tabulka"}"`, `.plus()`, `buildString`/`append`, tabulka v proměnné, Z14c `with(core.stavRady) { poCommitu(s) }` (volání bez příjemce; D4); falešná hlášení: český log „Update pokladna …“, `.execute(1, …)` jiného API. Hlavní ochranou zůstávají triggery DB.

**Testy**

- Fixture `TestDb.pokladna` zapisuje audit změny Z (`prvni;z=-><b>` / `zmena;z=<a>-><b>`) s koncovkou `;test=fixture`; pomůcka `udalosti()` ji vynechá. Testy schématu 2b/2c, kterým nové triggery zakryjí testované omezení (CHECK, FK, `trzba_vznik`), triggery v testovací DB ruší (`DROP TRIGGER`, `bezAudituZ()`), nebo přijmou kteroukoli z hlášek (`odmitneNekterou`). `kopieSWalem` zapíše předem audit `OBNOVA_ZALOHY`.
- `TransakceNonCancellableTest` ověřuje výjimku z háčku PR 6; výjimku přímo ze `stavRady.poCommitu` bez úpravy produkčního kódu vyvolat nejde (zápis do trezoru je asynchronní a chyby nepropaguje). Část `zvolZ` je 5b.
- `MereniProdejeTest` (opt-in, zařízení) v 5a není.

### 0.9 Implementace 5b: odchylky od návrhu (14. 12. 2026)

Chování podle v3 a kap. 0.8. Kód: `rada/VolbaZ.kt` (jediné místo `zmenitZarizeni`, `novaInstalace`, `zalozitPokladnu`, `upravitPokladnu` a auditu volby – Z15b, Z17), `rada/PrepocetVolby.kt`, `rada/ValidacePokladny.kt`, `Konfigurace.kt`. Schéma: 2 nové triggery (`qr_po_restartu`, `db_info_instalace_spotreba`), nový typ auditu `QR_PO_RESTARTU` (výčet a CHECK, Q5), labely `propadlaPoRestartu`, `propadleQrCekajici`, `zaplacenoPredRestartem`, rozšířené `propadlaVObdobi` a `neodeslaneEic`; tabulky beze změny, `1.db` přegenerovaná (v1 není zmrazená, R12).

**Q1, Q3–Q5 A – QR zaplacená před restartem řady** (kap. 5.4, 17 „PR 5b“; rozhodnutí autora 14. 12. 2026; review 5b bezpecak 1, oponent R3, kontrolor M3):

- **Záznam stisku (Q3):** když Zaplaceno (T2a) vrátí `RestartRady`, zapíše se `QR_PO_RESTARTU("zaplaceno;porad=<P>")` s časem stisku; commitne se s auditem `RESTART_RADY(zjisteno;…)`, zapisuje se jen jednou. Samostatný typ nekoliduje s rate-limitem auditu `zjisteno` ani s triggery Z (ty čtou jen `ROZHODNUTI_ZARIZENI`, `KLON_INSTALACE`, `RESTART_RADY`, `ZMENA_POKLADNY`).
- **Propadnutí při volbě Z po `RESTART_RADY`:** `AuditProdeje.cisloPropadloPoRestartu` (jen `rada/VolbaZ.kt`, Z17) zapíše `CISLO_PROPADLO("porad=…;duvod=NEDOKONCENO;restart=1")` hned před auditem vyřešení. Položky rezervace zůstanou jen při záznamu stisku (jinak se smažou jako u klonu). Klon „originál prodává“, `ZRUSENO` a `NEDOKONCENO` po pádu příznak nemají.
- **Způsobilost** (aplikace i trigger shodně): propadlé číslo QR `PROPADLO/NEDOKONCENO`, propadnutí s `;restart=1`, po kterém **hned** (id + 1) následuje vyřešení `RESTART_RADY` (`situace=…`), před ním záznam stisku, a dosud nevyřízené. Restart zjištěný při otevření nebo jiným prodejem řeší Q7 (záznam stisku i při trvajícím `RESTART_RADY`).
- **`ProdejService.zaevidujPropadlouQr(poradCis, celkem, castHotove)`:** celá cesta přes `prideleni(QR, kontrola, Data)` (`predProdejem`, hodiny, trezor (b), Z15). Kontrola: způsobilost (`RezervaceNeplatna`) → vyřízeno (`UzVyrizeno(zaevidovanoJako)`, nový výsledek; `null` = odmítnuto) → částky = `rezervace_qr` (`NesouladCastky`) → otevřená rezervace (`RezervaceExistuje`). Nové QR číslo nového Z, `rezervace_qr` se stejnými částkami, `pouzitRezervaci(uzavren = stisk)`, tržba `CEKA` s **`dat_trzby` = `uzavren` = čas stisku** (Q3; Data se stejným časem, z aktuální konfigurace), položky propadlé rezervace, audit vazby `QR_PO_RESTARTU("porad=<nové>;puvodni=<propadlé>")`.
  - `trzba_shoda_cisla` platí (QR: `uzavren = dat_trzby`, částky = rezervace); `pridelen` nového čísla = teď, takže `dat_trzby` je starší než `pridelen` (CHECK to nezakazuje). Kontrola hodin běží s `ted` (předProdejem); `posledniCasTrzeb` (max `dat_trzby`) starší tržba neposune a `posledniCasCisel` je `pridelen` = teď – další prodej projde (test). `DokoncenoPozde` se počítá jako v T2a: čas stisku (= `dat_trzby`) proti `pridelen` propadlého čísla [D].
- **`ProdejService.odmitniPropadlouQr(poradCis)` (Q4):** bez přidělení čísla (jako `zrusQr`): audit `QR_PO_RESTARTU("odmitnuto;puvodni=<P>")`, smazání položek rezervace, částky v `rezervace_qr` zůstanou; jen jednou a jen pro způsobilé číslo.
- **Trvalé upozornění (Q4)** `UpozorneniPriOtevreni.PropadlaQrPoRestartu(poradCis, pridelen, castkaQr, celkem)` – odvozené z DB (`propadleQrCekajici`) při každém `otevri`, po volbě Z, zaevidování a odmítnutí; přežije restart aplikace.
- **`PropadleCislo`** má navíc `poRestartu` (propadlo s `;restart=1`) a `zaevidovanoJako` (nové číslo, jinak `null`); parametry s výchozí hodnotou [D].
- **Trigger `qr_po_restartu`** (BEFORE INSERT `udalost`, jen typ `QR_PO_RESTARTU`; nahrazuje `oprava_platby_jednou`) pustí jen jeden ze tří tvarů: `zaplaceno;porad=<P>` (P je QR `REZERVOVANO`), vazbu (způsobilé P; nové číslo QR `POUZITO`, **s tržbou**, bez jiné vazby) a odmítnutí (způsobilé P). Vazba i odmítnutí jen jednou na P; `udalost` je jen pro připis, takže nevratně.
- **Q5:** vazba má vlastní typ `QR_PO_RESTARTU`; `OPRAVA_PLATBY` zůstává volný (budoucí `opravitZpusobPlatby`). **Výjimka z Q5 (Z3b, rozhodnuto autorem 19. 12. 2026, varianta A; schéma DB se nemění):** QR zaplacená před restartem řady a propadlá obnovou ze zálohy (`duvod_propadnuti = OBNOVA_ZALOHY`) trigger `qr_po_restartu` nepustí, proto se její zaevidování a odmítnutí audituje typem `OPRAVA_PLATBY` s prefixem `obnova;` (`obnova;zaevidovano=<nové>;puvodni=<staré>`, `obnova;odmitnuto;puvodni=<staré>`). Prefix `obnova;` **není oprávnění ke změně platby** (`trzba_platba_oprava`), jen označení původu záznamu; budoucí `opravitZpusobPlatby` ho musí ignorovat. Typ je v Kotlinu na jednom místě (`AuditProdeje`), Z17 ho jinde nepustí (+ samotest).

**Q2 A – audit povolí jen jednu změnu instalace** (nález testera 5b-T1; rozhodnutí autora 14. 12. 2026):

- Nový trigger `db_info_instalace_spotreba` (AFTER UPDATE OF `instalace`, jen při skutečné změně) zapíše `KLON_INSTALACE("spotrebovano;instalace")` s časem povolujícího auditu (SQL nezná hodiny aplikace). Audit vyřešení pak už není posledním záznamem, takže další změna potřebuje nový audit – i když mezitím nevznikl žádný jiný záznam (prodeje audit nepíší). Platí i pro `OBNOVA_ZALOHY`: značka má jiný typ, takže ji `db_info_instalace_audit` nepovažuje za audit obnovy.
- **Nikdo značku nečte:**
  - detekce klonu čte `KLON_INSTALACE` jen s prefixem `zjisteno;` nebo `situace=` (`nevyresenyKlon`, `rozhodnutiSituace`);
  - `auditVolbyOd`, `Obsluha.zAuditu` ani rok odložených ji nevyberou (chybí `;rucne=`, `;posledni=`, `;rokOdl=`);
  - triggery Z (`;z=`, `z=->`) ji také nevyberou.
- **Výjimka z pravidla `16` kap. 4.2 / ř. 381** „v triggerech jen BEFORE a `SELECT RAISE`“: tento jediný trigger obsahuje DML (INSERT do `udalost`). Rekurze nevzniká – na INSERT typu `KLON_INSTALACE` nereaguje v `udalost` žádný zapisující trigger. `SchemaSnimekTest.triggeryJenSelectRaise` výjimku přesně vymezuje (název, AFTER UPDATE OF `instalace`, jediný INSERT).
- **`pokladna_z_audit` tutéž slabinu nemá:** audit povoluje jen přechod `a→b` z aktuálního Z, takže po změně je Z = b a stejný audit už nesedí; návrat `b→a` potřebuje nový audit. `pokladna_z_audit_insert`: případný opakovaný INSERT (po DELETE, které API nemá) s týmž auditem nastaví totéž Z. Značka spotřebování tam proto není potřeba [D].
- Test `ZJenPresVolbuDoplnekTest.druhaInstalaceBezNovehoAudituPoProdejich` je zapnutý.

**`IdPoklMusiBytNove` jen u klonu** (nález testera): kontrola platí jen pro klon podle kap. 6.4 a `OdpovediVolby.puvodniProdava` se mimo klon nepoužije (shodně s KDoc).

**Q3 – rok a varování (review 5b, oponent N1):** `dat_trzby` zaevidované QR je čas stisku, číslo ale vzniká až při zaevidování – rok `dat_trzby` se může lišit od RR nového čísla (stisk 31. 12., zaevidování 1. 1.; přípustné jako u QR přes přelom roku, kap. 3.6). Varování z kontroly hodin (`PredMinimalnimDatem`, odlehlý rok) se počítají z `ted` (`predProdejem`), ne z `dat_trzby`.

**Q8 A – konce starých řad v auditu** (rozhodnutí autora 14. 12. 2026; `26` D6, `03` kap. 1.3):

- U `NOVA_DB` (`zalozPokladnu` i `zvolZ`) a onboardingu bez rozhodnutí se ve stejné transakci, **před auditem vyřešení** (triggery Z berou poslední záznam se stejným `ted`), zapíše `ZMENA_POKLADNY("konce;rady=<RRZNNNNNNN>,…[;neuplna=1]")`.
- Zdroje: čitelné odložené DB z volby (`CteniZarizeni` nově čte `max(poradi)` z `cislo_dokladu` pro `(rok, Z)`, token `odlozeneKonce`; jen věrohodné hodnoty a jen z odložené DB přečtené věrohodně – `!neverohodne`, stejně jako `rokOdl` (oponent R-b); nevěrohodná DB dává jen `;neuplna=1`. **Selhání `konceRad`** (nevěrohodný řádek, dosažený limit) označí odloženou DB jako nevěrohodnou – změna proti 2c, fail-closed: volba je pak neúplná) a stavy řady v trezoru z čerstvého čtení (dolní mez). Pro každé Z poslední číslo za rok(teď) a rok − 1; ve sloučení vyhraje vyšší.
- Neúplné čtení (nečitelná/nevěrohodná odložená DB, limit, nevěrohodné hodiny, nedostupný trezor; na iPhonu v PRODUKCI vždy, `54` R-Z1) → `;neuplna=1`; zapíše se jen přečtené, při neúplné volbě bez čitelných zdrojů i prázdné `rady=` (jednoznačnost exportu, kontrolor N3). Bez zdrojů a při úplném čtení záznam nevzniká.
- Tvar: jen ověřená čísla (`RucniVylouceni.platneCislo`), seřazená, nejvýš 16 na záznam (≤ 196 znaků ASCII), víc → víc záznamů (max. 18 čísel = 2 záznamy). Prefix `konce;` ani klíč `rady=` nečte `auditVolbyOd`, `Obsluha.zAuditu`, detekce klonu ani triggery Z (`;z=`, `z=->`, `situace=`). Zápis přes `AuditVolby` (Z17). Zdroj `;konec=` podle situace – kap. 8.

**Q7 A – Zaplaceno při trvajícím `RESTART_RADY`** (rozhodnutí autora 14. 12. 2026):

- Trvá-li v PRODUKCI rozhodnutí `RESTART_RADY` (zjištěné při otevření nebo jiným prodejem), `zaplacenoQr` neběží přes `predProdejem`: v transakci (na dispečeru, bez TOCTOU) zkontroluje hodiny se stejnými vstupy jako `predProdejem`, ale **bez auditu** (`PrideleniCisla.hodinyBezAuditu(ted)`, stejný `ted` pro kontrolu hodin i záznam stisku – kontrolor N1; nevěrohodný čas → `NeverohodnyCas` s tokenem, nic se nezapíše), ověří rezervaci `REZERVOVANO` (`RezervaceNeplatna`) a jen jednou zapíše záznam stisku; výsledek `RestartRady` (rozhodnutí se nemění, `Interni.Odmitnuto` – audit se commitne).
- **Částky se nekontrolují** [D] – stejně jako v T2a, kde restart vyjde před kontrolou částek; kontroluje je `zaevidujPropadlouQr`.
- Jiné rozhodnutí (klon, `NOVA_DB`) i jiné blokace (`CEKA_BLOKUJE`, K5, …) dál vracejí `ZarizeniNeovereno` a nic nezapíší.
- Dál stejná cesta jako Q3: `zvolZ` propadne s `;restart=1` a ponechá položky, upozornění, zaevidování (`dat_trzby` = stisk) nebo odmítnutí. Vazba „propadnutí id + 1 = vyřešení“ i „stisk před propadnutím“ v triggeru platí (stisk vzniká před volbou Z; test).
- Přijaté riziko dvojí evidence u staré kopie DB – kap. 13 R18, kap. 17.

**Drobnosti po cíleném ověření (review 5b):**

- **Bezpecak D1:** trigger `qr_po_restartu` u vazby navíc vyžaduje, aby nové číslo bylo poslední v `cislo_dokladu` podle `max(rowid)`, tedy vzniklo v téže transakci (po něm žádné další číslo). Test: číslo QR `POUZITO` s tržbou, po kterém vznikla další čísla → ABORT.
- **Bezpecak D2:** zvolena jednodušší varianta – `propadniRezervaci` při restartu vyžaduje nejvýš jednu otevřenou rezervaci (`check`, jinak rollback celé volby). DB to stejně vynucuje (`cislo_jedna_rezervace`), pojistka chrání vazbu „propadnutí id + 1 = vyřešení“ v triggeru.
- **Bezpecak D3:** Z17 – zápis auditu QR po restartu (`AuditProdeje.zaplacenoPredRestartem`, `qrPoRestartu…`, i reference `::`) jen z `prodej/ProdejServiceImpl.kt`; čtecí label `ciselnaRadaQueries.zaplacenoPredRestartem` je volný (samotest).

**Q6 A – ruční vyloučení Z podle roku auditu:** `drivePouzitaZ` se váže na rok stejně jako `posledniCislo` – tvrdě pro rok ≥ aktuální − 1, starší se ignoruje. Z auditu volby se bere rok jeho času (`Obsluha.zAuditu` dostává čas a detail), v aktuální volbě rok teď. Překlep v onboardingu tak Z neblokuje navždy (v R a R + 1 tvrdě, v R + 2 znovu volné). `VyloucenaZ` ze zdroje `OBSLUHA` proto nese rok (dřív `null`).

**Opravy z review 5b (bez rozhodnutí autora):**

- Z15b navíc `zalozitPokladnu`/`upravitPokladnu` jen `rada/VolbaZ.kt`; Z17 `cisloPropadloPoRestartu` jen `rada/VolbaZ.kt`, literál `;restart=1` jen `prodej/AuditProdeje.kt`, `QR_PO_RESTARTU` jen `AuditProdeje.kt` (výčet `model/Vycty.kt`); samotest (bezpecak 1, 4).
- `SchemaSnimekTest` ověřuje i přesné `WHEN new.instalace IS NOT old.instalace` u `db_info_instalace_spotreba` (bezpecak 4).
- Přímý zápis značky po zavření DB (`zvolZ` po commitu) obalený: výjimka (kromě zrušení) = `false`, výsledek vždy `Zmeneno` (bezpecak 6).
- `VolbaZ.hakPoCommitu` zůstává `internal var` (bezpecak 7): injekce přes konstruktor by vyžadovala nový háček v `HakyOtevreni` a předávání přes `OtevreniDb`/`PokladnaCore`; testy (i testera) háček během testu mění a ruší. Precedent: `PokladnaCore.sestavData`, `poVznikuTrzby`.
- `RESTART_RADY`: `;konec=` = max(DB, `vTrezoru`) z rozdílů rozhodnutí (oponent R1, kontrolor M1).
- `zalozPokladnu`: rozhodnutí vzniklé po volbě bez rozhodnutí → `Neaktualni` ještě před zápisem čekající značky (oponent R2). `CEKA_NEBLOKUJE` (ř. 9) nastává jen u nakonfigurované pokladny – `znackaNapred` zkusí zápis, neúspěch → `ZnackaNezapsana`, úspěch → transakce vrátí `Nepovoleno` (pokladna existuje).
- `poVyreseniVolby` bez `runCatching`: explicitní try/catch, zrušení propadá (oponent R9).
- `neodeslaneEic` počítá `CEKA`/`ODMITNUTA` s EIČ **různým od nového** (kontrolor M4) – i po dvou změnách EIČ za sebou.

**API**

- `RucniVylouceni` se ověří už při vzniku (`require`: Z 1–9, `posledniCislo` = `RRZNNNNNNN` produkce – rok 26–99, Z 1–9, pořadí ≥ 1; veřejné `RucniVylouceni.platneCislo` pro UI). Neověřená hodnota tak nikdy nedojde do auditu (bezpecak); neplatný vstup = `IllegalArgumentException`, ne `ZmenaZVysledek`.
- **`OdpovediOnboardingu.potvrzeniNeuplne: Boolean = false`** navíc: API kap. 2.1 nemělo pro `zalozPokladnu` cestu, jak potvrdit neúplnou volbu (nečitelná odložená DB, nedostupný trezor, „dříve používáno“ bez údajů) – onboarding by nešel dokončit.
- `zalozPokladnu` sloučí ruční vyloučení z volby a z onboardingu; audit `posledni=` proto smí nést až 2 čísla oddělená čárkou (parser je čte zpět).
- `nactiVolbuZ(rucne)` bez rozhodnutí: trvá-li rozhodnutí, nebo v PLAYGROUNDU → `Neaktualni`.
- `navrhZ` vrací `null` i u neúplné volby (kap. 6.2: Z se nenabídne jako výchozí).
- `zvolZ`: bez pokladny → `Nepovoleno` (první konfigurace = `zalozPokladnu`); u klonu bez odpovědi `puvodniProdava` → `NeplatneUdaje(["puvodniProdava"])`; `id_pokl` mimo STRING20 → `NeplatneUdaje(["idPokl"])`.
- Výsledek `Zmeneno(znackaZapsana)` bez zápisu značky (`RESTART_RADY`, nastavení, onboarding bez rozhodnutí) = `krok7.znacka ≠ CEKA_BLOKUJE` (pseudokód kap. 6.3 vracel `Zmeneno(false)`, což podle KDoc znamená „prodej stojí“). `upravPokladnu` a PLAYGROUND vracejí `Zmeneno(true)`.
- `zalozPokladnu` v PRODUKCI bez rozhodnutí se stavem značky `NEZJISTENO` (detekce přeskočena, trezor nečitelný) → `ZnackaNezapsana` (fail-closed; kap. 6.5 bod 2 řešil jen `CEKA_BLOKUJE`).
- PLAYGROUND: `zalozPokladnu` s volbou → `Nepovoleno`, Z ≠ 0 → `NeplatneUdaje(["z"])`; PRODUKCE Z mimo 1–9 → totéž. `JEN_OVERENI`: konfigurace i úprava ano.
- `KonfiguracePokladny.pokladna()` vrací `ProdejVysledek<Pokladna?>` (review 5b oponent D4, stejně jako čtení prodeje v kap. 0.8, oponent S2): `Ok(null)` = nenakonfigurováno, chyba čtení = `DbNedostupna`/`Chyba`, nikdy výjimka. Typ výsledku prodeje se použil i pro konfiguraci kvůli jednotnému zpracování chyb čtení v UI [D].
- `upravPokladnu`: beze změny → `Zmeneno(true)` bez auditu; varování jen pro změněná pole; `VyzadujePotvrzeniUdaju` nese všechna nepotvrzená varování najednou.
- Kontrolní součet EIČ: 8 číslic = IČO (mod 11), 9 číslic = RČ před 1954 (bez kontroly), 10 číslic = RČ dělitelné 11 nebo výjimka (zbytek prvních 9 číslic 10, poslední 0); jinak varování. Datum v RČ se neověřuje.

**Volba a transakce**

- **`NOVA_DB` (a)–(c) už v `nactiVolbuZ`:** jinak by UI stávající Z nemělo jak nabídnout (`DB_POKLADNA` je tvrdě). V transakci `zvolZ` se (a)–(c) ověří znovu; (b) „evidence přestala být prázdná“ se v praxi projeví už jako změna situace (`Neaktualni`).
- **Kontrola hodin volby** (`PrideleniCisla.hodinyVolby`): stejná pravidla jako prodej + rok odložených DB z tokenu, ale rozhodují jen **nepotvrditelné** důvody (1, 2, 4, 5 s rokem nejen z vlastních čísel). Potvrditelné (3, 5 jen z vlastních čísel, 6 `OVERIT_DATUM`) by volbu zablokovaly bez tokenu (prodej při rozhodnutí stojí dřív, než token vznikne); ověří je první prodej po volbě. `zvolZ` s rokem pod rokem odložených → `NeverohodnyCas(ROK_PRED_POTVRZENYM)`.
- Po vyřešení `RESTART_RADY` z kroku 7 se vynuluje i rozhodnutí ve výsledku kroku 7 (`sZnackou` se stejnou značkou), aby se při vrácení instance z registru nevrátilo.
- Propadnutí rezervace při volbě klonu maže položky rezervace (jako `zrusQr`, D3); po `RESTART_RADY` zůstanou jen při záznamu stisku Zaplaceno (Q3 A).
- `zvolZ` čte před transakcí `stavRady.nactiJednou()` (audit a K5 jako u prodeje); **kontrola hodin volby ale bere stavy řady a čas FS z čerstvého čtení trezoru** (`CteniVolby`), ne ze snímku `StavRadyTrezor` (review 5b bezpecak 5). Nečitelný čas FS = neúplná volba (potvrzení, audit `neuplna=1`).

**Audit (kap. 8)**

- Audit nového Z navíc `;konec=<RRZNNNNNNN>` = poslední číslo staré řady (docs/26 D6). První číslo nové řady se neuvádí: vznikne až prvním prodejem (i v jiném roce) a plyne z `cislo_dokladu`.
- `;idPokl=NOVE|BEZE_ZMENY` u každého nového Z (návrh jen u klonu).
- `AuditVolby.zapis` ověří ASCII a ≤ 200 znaků (jinak výjimka → rollback → `Chyba`); nejdelší možný detail test hlídá (klon, 8 ručních Z – 9 = vyčerpání, 2 čísla, `rokOdl`, `konec`).

**Lint**

- `PrideleniCisla`: `@Suppress("TooManyFunctions")` (jediný soubor přidělení a vstupů kontroly hodin); `volbaVOperaci`: `@Suppress("CyclomaticComplexMethod")` (čtení zdrojů volby); zastaralá položka baseline `volbaPodZamkem` odebrána (review 5b oponent R7), nic nepřidáno.

**Testy (kap. 11)**

- `VolbaZRucneTest`, `VolbaZZapisTest`, `ZJenPresVolbuTest` (triggery samotné kryje `SchemaPr5Test` z 5a), `PrvniKonfiguraceTest`, `RezervaceKlonTest`, `ValidacePokladnyTest`, `AuditVolbyTest` (formát a výpisy 5b).
- Části jiných tříd: `zvolZ` zrušené po commitu = `VolbaZZapisTest.zruseniPoCommitu`; `zvolZ` s rokem pod odloženými = `KontrolaHodinDbTest.zvolZSRokemPodOdlozenymi`; `zavri` během `nactiVolbuZ` = `VolbaZSoubehTest.zavriBehemVolby`.
- Testovací háček `VolbaZ.hakPoCommitu` (mezi commitem a značkou).
- Q1, Q3–Q5: `QrPoRestartuTest` (zaevidování s časem stisku, Data bajtově, invariant, další prodej; odmítnutí; upozornění přežije restart; Q7 – stisk při trvajícím `RESTART_RADY` z otevření i z prodeje, nevěrohodný čas, jiné rozhodnutí, druhý stisk; `RezervaceExistuje`, `ZarizeniNeovereno`; jen číslo propadlé po restartu; mimo PRODUKCI; trigger – `ZRUSENO`, ne-QR, nové číslo `HOTOVE`/`REZERVOVANO`/bez tržby, záznam mezi propadnutím a vyřešením, bez stisku, tvar, jen jednou), `RezervaceKlonTest` (klon → `RezervaceNeplatna`). Q2: `SchemaPr5Test.auditPovoliJenJednuZmenuInstalace`, `ZJenPresVolbuDoplnekTest.druhaInstalaceBezNovehoAudituPoProdejich`. Q6: `VolbaZRucneTest.rucneVazanaNaRokAuditu`. Review 5b: `VolbaZZapisTest.casFsZCerstvehoCteni`, `PrvniKonfiguraceTest.dveZmenyEic`, `rozhodnutiPredZnackouNapred`. `VycetCheckTest.kodyUdalostiProjdou` ruší pro test CHECK výčtu trigger `qr_po_restartu`.

---

## 1. Výchozí stav

### 1.1 Co PR 5 použije

| Hotovo | Kde | Použití |
|---|---|---|
| `ZapisDb.zapis {}` / `zapisovaTransakce` (D2 = B1) | `BranaDb.kt` | všechny zápisy |
| `overZarizeniProProdej()` (rozhodnutí, `CEKA_BLOKUJE`, K5) | `PokladnaCore.kt` | `predProdejem`; rozšířit o důvod a `TREZOR_BEZ_PODPORY` |
| `rozhodnutiZarizeni`, `nactiVolbuZ(r)`, `potvrdPuvodniTelefon`, `zkusZapsatZnacku`, `krok7` | `PokladnaCore.kt` | volba Z, vyřešení |
| `KrokZarizeni.znovu`, `DetekceZarizeni.porovnejRadu`, `vyloucena`, `Situace`, `Podklad` | `zarizeni/` | ověření rozhodnutí v transakci, `RESTART_RADY` |
| `BezpecnyTrezor` | `platform/` | `stavyRady`; doplnit obal `ulozStavRady` |
| `PragueTime.rok`/`format`, `EetXml.dataAttributes`/`dataElement`, `EetValidation`, `EetFormat.amount` | `eet` | `RR`, Data |
| labely řady, rezervace, `Trzba.vlozit`, `Polozka.vlozit`, `Udalost.*` | `.sq` | kap. 2.4 doplní zbytek |
| `NedokoncenaQr` (odvozené při `otevri`) | `Otevreni.kt` | rezervace z minulého běhu |
| `FakeTrezor` (`podpora`, `stavyVysledek`, počítadla) | `commonTest` | testy |

### 1.2 Nálezy: kód × dokumenty

1. **[`12` ř. 54]** `PragueTime.rok` (E8) je hotový v PR 2c (`PragueTime.kt:48`).
2. **[`16` 6.2] Pseudokód `kontrolaHodin`:**
   - `audit…; throw` uvnitř transakce → rollback audit smaže;
   - `transactionWithResult` mimo `ZapisDb` odporuje `22` kap. 10.
3. **[`16` 6.2]** `BUILD_EPOCH_S` v kódu neexistuje.
4. **[`16` 6.2, 4.5]** `posledniDatPrij` (label `Pokus`) v kódu chybí. Navíc nefiltrovaný `dat_prij` je riziko trvalé blokace (v2: ověřený, kap. 4.1).
5. **[`16` 4.5]** Chybějící labely (kap. 2.4).
6. **[`16` 3.3]** `ProdejService` hází výjimky a jeho typy nejsou definované.
7. **[`Konfigurace.sq`]** Upsert `ulozitPokladnu` mění i `cislo_zarizeni` → obchází „Z jen přes volbu“ (ke S-c).
8. **[`CiselnaRada.sq` × R22]** Režim `JEN_OVERENI` hlídá jen `trzba_vznik`. Řada, číslo i QR rezervace v něm vzniknou.
9. **[`CiselnaRada.sq`]** `rezervace_polozka` nemá omezení položky → T2a může selhat až po zaplacení.
10. **[`CiselnaRada.sq`]** DB nevynucuje `poradi = posledni` ani zvyšování řady po jedné.
11. **[CI Z14c]** Z14c zakazuje každou zmínku `ulozStavRady` v `core/src`; `BezpecnyTrezor` nemá obal zápisu.
12. **[`ZarizeniNeovereneException`]** Výjimka nenese důvod.
13. **[`VolbaZVysledek.Volba`]** Má veřejný konstruktor → volbu Z jde podvrhnout.
14. **[`24` 14]** Volba Z bez rozhodnutí chybí.
15. **[`20` 8]** `LIMIT_ZPRAVY_B` je `internal`. `certifikat.der` až 8 192 B může obálku přetáhnout přes 12 000 B → požadavek PR 4.
16. **[`eet`]** Kontrola Dat v `priprav` je `private` [P6]. KDoc `EetPriprava` („jen pro fake a testy“) neplatí, produkce ji volá přes `KtorEetOdesilac.kt:78` (kontrolor 9).
17. **[`22` 15]** `BranaDb` nemá počítadlo operací.
18. **[`16` 6.2, `06` 11] D-d bez únikové cesty:**
   - hodiny napřed + prodej → trvalá blokace;
   - pravidlo `rok > rok(dat_prij) + 1` blokuje natrvalo po pauze delší než rok (v2: vypuštěno).
19. **[`22` 15]** Přepočet `NedokoncenaQr` po každé změně by ohlásil i živou rezervaci.
20. **[`CiselnaRada.sq`]** Význam `NEDOKONCENO` není definovaný.
21. **[KMP]** `printf`/`String.format` je JVM API.
22. **[`06` 5.8]** Výchozí `id_pokl` `MOBIL1` vede na typickou chybu dvou zařízení se stejným `id_pokl` (`03` 1.3) [P4].
23. **[`Platforma.kt` × `22` 15]**
    - Kontrakt trezoru připouští `podporujeStavRady = false`, (b) se pak tiše vypne.
    - Brána „žádná produkční DB před PR 7“ je jen procesní (bezpecak V2).
24. **[`16` 11]** Chybí útočník U8 „insider“ (majitel nebo obsluha ovládá hodiny a UI); vstupem jsou P2 a storno (bezpecak).

---

## 2. API

### 2.1 Veřejné (`core`)

```kotlin
// core.model
@JvmInline value class TrzbaId(val hodnota: Long)
@JvmInline value class Halere(val hodnota: Long)                       // |h| < 10^10 (EetFormat)

data class NovaPolozka(val nazev: String, val mnozstviTisicin: Long, val cenaJednotkova: Halere, val cenaCelkem: Halere)
/** Rozdíl skutečně přijaté částky proti součtu položek (03 1.3, 2.3, 2.4); jen hotovostní část. */
sealed interface Doplnek {
    /** Částku spočítá core: hotovostní část matematicky na celé Kč, |x| ≤ 50 hal. (bezpecak). */
    data object Zaokrouhleni : Doplnek
    data class Spropitne(val castka: Halere) : Doplnek     // > 0
}
enum class ZpusobVraceni { HOTOVE, PREVOD }

class RezervaceQr internal constructor(val poradCis: String, val castkaQr: Halere, val celkem: Halere, val pridelen: Long)
class NovaTrzba internal constructor(val id: TrzbaId, val poradCis: String, val datTrzby: Long, val varovani: List<VarovaniProdeje>)
sealed interface VarovaniProdeje {
    data class OdlehlyRokVTrezoru(val rok: Int) : VarovaniProdeje      // ODCHYLKA_CASU (kap. 4.3)
    data object PredMinimalnimDatem : VarovaniProdeje                   // dat_trzby < min. datum prostředí (02 1.1)
    data class DokoncenoPozde(val pridelen: Long) : VarovaniProdeje     // QR dokončena > 1 h po přidělení
}
data class PropadleCislo(val poradCis: String, val duvod: DuvodPropadnuti, val pridelen: Long, val uzavren: Long,
                         val castkaQr: Halere?, val celkem: Halere?)

/** Token potvrzení času (P2 A, P1 A): vzniká jen v core, nese ted a důvod verdiktu. Ne data class. */
class TokenPotvrzeni internal constructor(internal val ted: Long, internal val duvod: DuvodNeverohodnehoCasu)

sealed interface ProdejVysledek<out T> {
    data class Ok<T>(val hodnota: T) : ProdejVysledek<T>
    data class ZarizeniNeovereno(val duvod: DuvodBlokaceProdeje) : ProdejVysledek<Nothing>
    class NeverohodnyCas(val duvod: DuvodNeverohodnehoCasu, val potvrzeni: TokenPotvrzeni?) : ProdejVysledek<Nothing>
    data object RestartRady : ProdejVysledek<Nothing>        // rozhodnutiZarizeni = RESTART_RADY
    data object Nenakonfigurovano : ProdejVysledek<Nothing>
    data object JenOvereni : ProdejVysledek<Nothing>
    data class NeplatnyVstup(val chyba: ChybaVstupu) : ProdejVysledek<Nothing>
    data class RezervaceExistuje(val poradCis: String) : ProdejVysledek<Nothing>
    data object RezervaceNeplatna : ProdejVysledek<Nothing>
    data object NesouladCastky : ProdejVysledek<Nothing>
    data class StornoNelze(val duvod: DuvodStorna) : ProdejVysledek<Nothing>
    data object RadaVycerpana : ProdejVysledek<Nothing>
    data object NeplatnaData : ProdejVysledek<Nothing>
    data class DbNedostupna(val zdravi: ZdraviDb) : ProdejVysledek<Nothing>
    data class Chyba(val typ: String) : ProdejVysledek<Nothing>
}
enum class DuvodBlokaceProdeje { ROZHODNUTI_ZARIZENI, ZNACKA_NEZAPSANA, TREZOR_DLOUHODOBE, ZNACKA_DLOUHODOBE, TREZOR_BEZ_PODPORY }
enum class DuvodNeverohodnehoCasu { ROK_MIMO_ROZSAH, PRED_VERZI_APLIKACE, PRED_POSLEDNIM_ZAZNAMEM, PRED_CASEM_FS,
                                    ROK_PRED_POTVRZENYM, OVERIT_DATUM }
sealed interface ChybaVstupu { /* CASTKA_MIMO_ROZSAH, CAST_HOTOVE_NEPLATNA, SOUCET_POLOZEK, POLOZKA(index), PRILIS_POLOZEK, DOPLNEK */ }
enum class DuvodStorna { PUVODNI_NEEXISTUJE, NENI_PRODEJ, PREVYSUJE_ZBYTEK /*, podle P3 */ }

interface ProdejService {
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere, doplnek: Doplnek? = null): ProdejVysledek<NovaTrzba>
    suspend fun rezervujQr(polozky: List<NovaPolozka>, celkem: Halere, castHotove: Halere = Halere(0),
                           doplnek: Doplnek? = null): ProdejVysledek<RezervaceQr>
    suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<NovaTrzba>
    suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit>
    /** doplnek jen Doplnek.Zaokrouhleni a jen ZpusobVraceni.HOTOVE (kontrolor N5, 03 2.3 „−24,00 po zaokrouhlení“). */
    suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni,
                       polozky: List<NovaPolozka> = emptyList(), doplnek: Doplnek? = null): ProdejVysledek<NovaTrzba>
    /** Poslední tržba (id, porad, čas) – UI ji načte po zrušeném nebo ztraceném výsledku prodeje (kap. 3.2). */
    suspend fun posledniTrzba(): NovaTrzba?
    suspend fun otevrenaRezervace(): RezervaceQr?
    suspend fun propadlaCisla(od: Long, doExkl: Long): List<PropadleCislo>
    /** P2 A / P1 A: potvrzení času/data obsluhou (UI za PINem); verdikt se v transakci přepočítá. */
    suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit>
}

// 5b
data class UdajePokladny(val eicPopl: String, val idJednotky: Int, val idPokl: String, val mezniDobaMs: Long)   // toString bez EIČ
class Pokladna internal constructor(val eicPopl: String, val idJednotky: Int, val idPokl: String, val z: Int, val mezniDobaMs: Long)
data class RucniVylouceni(val drivePouzitaZ: Set<Int> = emptySet(), val posledniCislo: String? = null)
/** Onboarding PRODUKCE: odpověď je povinná, bez výchozí hodnoty ([K3 A], [K6], 24 14). */
class OdpovediOnboardingu(val drivePouzivano: Boolean, val rucne: RucniVylouceni)
class OdpovediVolby(val puvodniProdava: Boolean?, val potvrzeniNeuplne: Boolean)
enum class VarovaniUdaju { ID_JEDNOTKY_NEPRIDELENA, EIC_NEODESLANE_TRZBY }
sealed interface ZmenaZVysledek {
    data class Zmeneno(val znackaZapsana: Boolean) : ZmenaZVysledek
    data object Neaktualni : ZmenaZVysledek; data object ZNeniVolne : ZmenaZVysledek
    data object VyzadujePotvrzeni : ZmenaZVysledek; data object ZVycerpano : ZmenaZVysledek
    data object IdPoklMusiBytNove : ZmenaZVysledek; data object ZnackaNezapsana : ZmenaZVysledek
    /** neodeslanych = počet CEKA/ODMITNUTA se starým EIČ (EIC_NEODESLANE_TRZBY, kap. 6.5). */
    data class VyzadujePotvrzeniUdaju(val varovani: Set<VarovaniUdaju>, val neodeslanych: Int = 0) : ZmenaZVysledek
    data class NeverohodnyCas(val duvod: DuvodNeverohodnehoCasu) : ZmenaZVysledek
    data class NeplatneUdaje(val pole: List<String>) : ZmenaZVysledek
    data object Nepovoleno : ZmenaZVysledek
    data object Zavreno : ZmenaZVysledek; data class Chyba(val typ: String) : ZmenaZVysledek
}
interface KonfiguracePokladny {
    suspend fun pokladna(): Pokladna?
    suspend fun zalozPokladnu(volba: VolbaZVysledek.Volba?, udaje: UdajePokladny, z: Int,
                              onboarding: OdpovediOnboardingu, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek
    suspend fun upravPokladnu(udaje: UdajePokladny, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek   // bez Z
}

class PokladnaCore {
    // … 2b, 2c …
    val prodej: ProdejService
    val konfigurace: KonfiguracePokladny
    suspend fun nactiVolbuZ(r: RozhodnutiZarizeni, rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek
    suspend fun nactiVolbuZ(rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek       // bez rozhodnutí
    suspend fun zvolZ(volba: VolbaZVysledek.Volba, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek
}
// VolbaZVysledek.Volba: konstruktor internal + internal token (r, generace, rok, odlozeneNalezy, rucne);
//   fun navrhZ(nahoda: Random = Random.Default): Int?   // náhodně z volnaZ (ke N3)
```

[D] Ven propadá jen `CancellationException`, a to jen před vstupem do transakce (kap. 3.2). Nové typy s tokenem nejsou `data class` (`copy()`, bezpecak). Logy obsahují jen `simpleName`, nikdy `e.message` (zprávy SQLite nesou hodnoty).

### 2.2 Platformní (`core.platform`)

Podpisy 2c beze změny. **Při [P1 A]** přibudou do `ZarizeniTrezor` (smlouva PR 7, fake v PR 5):

```kotlin
fun casFs(prostredi: EetEnvironment): Trezor<Long>                    // Chybi = nikdy nezapsán
fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean          // monotónní maximum; mimo 2026–2099 → false
```

**Doplnění smlouvy pro PR 7** (z review, kap. 17):

- `ulozStavRady`/`ulozCasFs` nad nečitelným nebo neplatným úložištěm vrátí `false` a nic nepřepíše (bezpecak S3).
- **Pořadí vyklízení při stropu 27** [ODCHYLKA `24` 2.2 „podle pořadí prvního zápisu“] (bezpecak N6, N-2.3; oponent N6):
  1. roky < rok zapisované položky − 1, nejstarší první;
  2. budoucí roky > rok položky, nejvzdálenější první (osamělý rok 2099 nezůstane navždy);
  3. rok − 1.

  Rok zapisované položky se nevyklízí nikdy. **Mění smlouvu 2c**, proto KDoc `Platforma.kt`, `FakeTrezor` a `ZarizeniTrezorKontrakt` se upraví už v PR 5.
- Vadná položka (stav i `casFs`) nesmí zastavit prodej natrvalo: kód mimo `prechodneKody`, cesta opravy s auditem (`24` 14, kontrolor 4).

### 2.3 Interní

```kotlin
internal class KontextProdeje(val ted: Long, val rok: Int, val pokladna: Pokladna, val varovani: List<VarovaniProdeje>)

/** rada/PrideleniCisla.kt – jediný soubor s labely přidělení (Z15). */
internal class PrideleniCisla(core: PokladnaCore, stavRady: StavRadyTrezor, hodiny: Hodiny) {
    fun PokladnaDb.predProdejem(): Predprodej                                   // kap. 3.3
    fun PokladnaDb.prideleni(ucel: UcelCisla, sestavData: ((KontextProdeje, String) -> String?)?): Prideleni
    fun PokladnaDb.overRezervaciProtiTrezoru(rok: Int, z: Int): RozdilRady?     // T2a (oponent 3)
}
internal object KontrolaHodin { fun vyhodnot(ted: Long, v: VstupyHodin): VerdiktHodin }   // čistá
internal class StavRadyTrezor(trezor: BezpecnyTrezor, prostredi: EetEnvironment, scope: CoroutineScope) {
    suspend fun nactiJednou()            // single-flight (Mutex), IO; neúspěch → zkusí další prodej
    val podpora: Boolean?                // false → TREZOR_BEZ_PODPORY (PRODUKCE)
    fun maximum(rok: Int, z: Int): Long?
    val casFs: Long?                     // P1 A
    fun poCommitu(s: StavRady)           // paměť hned, trezor sloučeně asynchronně
    suspend fun dokonci()                // zavri(): počká na zápis (limit 2 s)
}
internal object DataTrzby { fun sestav(p: Pokladna, porad: String, datTrzby: Long, celkem: Long): String? }   // injektovatelné v testech
internal object AuditProdeje { /* detaily jen z enumů, čísel a zvalidovaného porad (bezpecak N4) */ }
internal fun interface PoVznikuTrzby { fun poVzniku(id: TrzbaId) }              // PR 6; v PR 5 no-op
/** Interní výsledek transakce (oponent 23): RestartRady s rozdílem a hodnota pro poCommitu; navenek ProdejVysledek. */
internal sealed interface Interni<out T>

// Změny 2c a 2b:
//  - overZarizeniProProdej(): ZarizeniNeovereneException(duvod); v PRODUKCI navíc TREZOR_BEZ_PODPORY (stavRady.podpora == false)
//    a TREZOR_DLOUHODOBE i z neúspěšného načtení stavů v běhu (K5 kritérium, kap. 3.4)
//  - BezpecnyTrezor.ulozStavRady(p, s): Zapis
//  - BranaDb.operace { } – počítadlo rozběhnutých operací (čtení, zápisy, hlasPoskozeni); zavri() čeká (kap. 10)
//  - PokladnaCore: vystavRestartRady(rozdil) jen na dispečeru; rokyOdlozenych; rezervaceTohotoBehu jako
//    AtomicReference<Set<String>> (neměnný snímek, čte i otevri mimo dispečer – oponent 14); generaceVolby
```

### 2.4 Labely `.sq`

```sql
-- CiselnaRada.sq ------------------------------------------------------------
posledniVRade:
SELECT posledni FROM ciselna_rada WHERE rok = :rok AND zarizeni = :zarizeni;
zvysitRadu:
UPDATE ciselna_rada SET posledni = posledni + 1 WHERE rok = :rok AND zarizeni = :zarizeni;

-- kontrola hodin bez potvrzení (indexy trzba_cas, cislo_pridelen, UNIQUE(rok, …))
posledniCasTrzeb:   SELECT max(dat_trzby) FROM trzba;
posledniCasCisel:   SELECT max(pridelen) FROM cislo_dokladu;
maxRokCisel:        SELECT max(rok) FROM cislo_dokladu;
-- s potvrzením (P2 A): snímek idT/idC a mez = t + 300; bez OR – volající bere maximum z „po snímku“ a „do meze“
-- …Po přes index sestupně s LIMIT 1 (oponent N5): po roce od potvrzení se nečtou desítky tisíc řádků
posledniCasTrzebPo: SELECT dat_trzby FROM trzba WHERE id > :idT ORDER BY dat_trzby DESC LIMIT 1;      -- trzba_cas
posledniCasTrzebDo: SELECT max(dat_trzby) FROM trzba WHERE dat_trzby <= :mez;
posledniCasCiselPo: SELECT pridelen FROM cislo_dokladu WHERE rowid > :idC ORDER BY pridelen DESC LIMIT 1;  -- cislo_pridelen
posledniCasCiselDo: SELECT max(pridelen) FROM cislo_dokladu WHERE pridelen <= :mez;
maxRokCiselPo:      SELECT max(rok) FROM cislo_dokladu WHERE rowid > :idC;
maxRokCiselDo:      SELECT max(rok) FROM cislo_dokladu WHERE rok <= :rokT;
snimekId:           SELECT (SELECT coalesce(max(id), 0) FROM trzba), (SELECT coalesce(max(rowid), 0) FROM cislo_dokladu);

rezervace:
SELECT c.porad_cis, c.rok, c.zarizeni, c.poradi, c.pridelen, r.castka_qr, r.celkem
FROM cislo_dokladu c JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.porad_cis = :poradCis AND c.stav = 'REZERVOVANO' AND c.ucel = 'QR';
rezervacniPolozky:
SELECT poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem FROM rezervace_polozka WHERE porad_cis = :poradCis ORDER BY poradi;
propadlaVObdobi:
SELECT c.porad_cis, c.duvod_propadnuti, c.pridelen, c.uzavren, r.castka_qr, r.celkem
FROM cislo_dokladu c LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis
WHERE c.stav = 'PROPADLO' AND c.uzavren >= :od AND c.uzavren < :doExkl ORDER BY c.rok, c.zarizeni, c.poradi;

-- Pokus.sq: ověřený čas FS (oponent 5, bezpecak S2); index pokus_prijato, literál S4
-- [zúženo v PR 6 na 300 s a v PRODUKCI jen ověřený podpis, `28` kap. 13; viz kód v Pokus.sq]
datPrijOvereny:
SELECT dat_prij FROM pokus_odeslani WHERE stav = 'PRIJATO' AND abs(dat_prij - dat_odesl) <= 600
ORDER BY dat_prij DESC LIMIT 1;

-- Trzba.sq
vlozenoId:     SELECT last_insert_rowid();
podleId:       SELECT id, typ, stav_eet, celk_trzba FROM trzba WHERE id = :id;
sumaStoren:    SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id = :id;
neodeslaneEic: SELECT count(*) FROM trzba WHERE stav_eet IN ('CEKA', 'ODMITNUTA') AND eic_popl = :eic;

-- Konfigurace.sq (bez ON CONFLICT; ulozitPokladnu jen testy – Z15b)
pokladna:        SELECT eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms FROM pokladna WHERE id = 1;
zalozitPokladnu: INSERT INTO pokladna (id, eic_popl, id_jednotky, id_pokl, cislo_zarizeni, mezni_doba_ms, zmeneno)
                 VALUES (1, :eicPopl, :idJednotky, :idPokl, :cisloZarizeni, :mezniDobaMs, :zmeneno);
upravitPokladnu: UPDATE pokladna SET eic_popl = :eicPopl, id_jednotky = :idJednotky, id_pokl = :idPokl,
                 mezni_doba_ms = :mezniDobaMs, zmeneno = :zmeneno WHERE id = 1;
zmenitZarizeni:  UPDATE pokladna SET cislo_zarizeni = :cisloZarizeni, id_pokl = :idPokl, zmeneno = :zmeneno WHERE id = 1;

-- DbInfo.sq
novaInstalace:   UPDATE db_info SET instalace = :instalace WHERE id = 1;

-- Udalost.sq
posledniTypuSPrefixem:
SELECT id, cas, detail FROM udalost WHERE typ = :typ AND substr(detail, 1, length(:prefix)) = :prefix ORDER BY id DESC LIMIT 1;
-- K5 pro stavy řady podle operace bez ohledu na kód (bezpecak N-2.3)
pocetTypuSPrefixemOd:
SELECT count(*) FROM udalost WHERE typ = :typ AND substr(detail, 1, length(:prefix)) = :prefix AND cas >= :od;
-- ruční vyloučení a rok odložených z auditu volby (oponent 15, 20)
auditVolbyOd:
SELECT cas, detail FROM udalost
WHERE typ IN ('ROZHODNUTI_ZARIZENI', 'KLON_INSTALACE', 'RESTART_RADY', 'ZMENA_POKLADNY')
  AND (instr(detail, ';rucne=') > 0 OR instr(detail, ';posledni=') > 0 OR instr(detail, ';rokOdl=') > 0) AND cas >= :od;

-- Polozka.sq
podleTrzby: SELECT poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem FROM polozka WHERE trzba_id = :id ORDER BY poradi;
```

`rowid` v `cislo_dokladu` (textový PK, tabulka s rowid, bez mazání) roste monotónně; ověří test. `RETURNING` nejde (Android 12 = SQLite 3.32).

### 2.5 Změny DDL (jen nové objekty; `16` kap. 8, Q3 A)

| Objekt | Podmínka `RAISE(ABORT, …)` | Důvod |
|---|---|---|
| `rada_jen_plny` (BEFORE INSERT `ciselna_rada`) | `(SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY'` | nález 8; fail-closed bez `db_info` |
| `cislo_jen_plny` (BEFORE INSERT `cislo_dokladu`) | totéž | nález 8; `rezervace_qr` vyžaduje číslo (D4) |
| `cislo_z_rady` (BEFORE INSERT `cislo_dokladu`) | `new.poradi IS NOT (SELECT posledni FROM ciselna_rada WHERE rok = new.rok AND zarizeni = new.zarizeni)` | nález 10: číslo = právě zvýšené `posledni` |
| `rada_po_jedne` (BEFORE UPDATE OF `posledni`) | `new.posledni IS NOT old.posledni + 1` | nález 10: s `cislo_z_rady` platí `count(cislo_dokladu) = posledni` (oponent 13, bezpecak N1); obnova ve fázi 4 přehrává po jednom. Mění hlášky testů `CiziKliceTest:110`, `CiselnaRadaSchemaTest:30` |
| `rezervace_polozka_kontrola` (BEFORE INSERT) | `coalesce(length(new.nazev) BETWEEN 1 AND 100 AND new.mnozstvi_tisicin != 0, 0) = 0` | nález 9 |
| `trzba_shoda_cisla` (BEFORE INSERT `trzba`) | při [P8 A] jen `WHEN NOT EXISTS (SELECT 1 FROM trzba WHERE porad_cis = new.porad_cis)`; pak neexistuje číslo `c` s **`c.porad_cis = new.porad_cis`** a `(c.ucel IN ('HOTOVE','STORNO') AND c.pridelen = new.dat_trzby) OR (c.ucel = 'QR' AND c.uzavren = new.dat_trzby AND r.celkem = new.celk_trzba AND r.castka_qr = new.castka_qr)` (LEFT JOIN `rezervace_qr r`) | bezpecak N2: čas a částky první tržby k číslu = čas a rezervace čísla; vztah k R17 (a) → P8. Fixture `TrzbaSchemaTest`, `StornoSchemaTest` upravit |
| `pokladna_z_audit` (BEFORE UPDATE OF `cislo_zarizeni`) | `new.cislo_zarizeni IS NOT old.cislo_zarizeni AND EXISTS (SELECT 1 FROM db_info WHERE id = 1) AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ IN ('ROZHODNUTI_ZARIZENI','KLON_INSTALACE','RESTART_RADY','ZMENA_POKLADNY') AND u.cas = new.zmeneno AND instr(u.detail, ';z=' \|\| old.cislo_zarizeni \|\| '->' \|\| new.cislo_zarizeni) > 0)` | bezpecak S4; `EXISTS db_info` → bez `db_info` vyhraje deterministicky hláška `pokladna_z_update` (oponent N2) |
| `pokladna_z_audit_insert` (BEFORE INSERT `pokladna`) | `EXISTS (SELECT 1 FROM db_info WHERE id = 1) AND NOT EXISTS (… u.id = max(id) AND u.typ IN ('ZMENA_POKLADNY','ROZHODNUTI_ZARIZENI') AND u.cas = new.zmeneno AND instr(u.detail, 'z=->' \|\| new.cislo_zarizeni) > 0)` | bezpecak N-2.2: první nastavení Z (`zalozitPokladnu`) také jen s auditem (`prvni;z=-><b>`, platí i PG) |
| `db_info_instalace_audit` (BEFORE UPDATE OF `instalace`) | `new.instalace IS NOT old.instalace AND EXISTS (SELECT 1 FROM db_info WHERE id = 1) AND NOT EXISTS (… u.id = max(id) AND ((u.typ = 'KLON_INSTALACE' AND substr(u.detail, 1, 8) = 'situace=' AND u.cas = (SELECT zmeneno FROM pokladna WHERE id = 1)) OR u.typ = 'OBNOVA_ZALOHY'))` | bezpecak S4, N-2.1: vazba na čas změny Z, protože vyřešení klonu Z vždy mění a `zmenitZarizeni` běží před `novaInstalace`. Starý audit vyřešení tedy pozdější změnu instalace nepovolí. `OBNOVA_ZALOHY` se ve fázi 4 sváže obdobně |
| index `cislo_pridelen ON cislo_dokladu (pridelen)` | – | oponent 6 |
| index `pokus_prijato ON pokus_odeslani (dat_prij) WHERE stav = 'PRIJATO'` | – | oponent 6: `datPrijOvereny` |

- Tabulky, sloupce a výčty se nemění. `TypUdalosti` stačí (kap. 8).
- Celkem **9 triggerů** (`rada_jen_plny`, `cislo_jen_plny`, `cislo_z_rady`, `rada_po_jedne`, `rezervace_polozka_kontrola`, `trzba_shoda_cisla`, `pokladna_z_audit`, `pokladna_z_audit_insert`, `db_info_instalace_audit`) a **2 indexy**. `1.db` se přegeneruje, zlatý seznam `SchemaSnimekTest` se rozšíří.
- **Dotčené testy a fixture 2b/2c** (oponent N2) – fixture nejdřív zapíší audit ve správném formátu:
  - `SchemaDbInfoTest.kt:87` (UPDATE `instalace`);
  - `DbTestPomoc.kt:187` (`SET instalace = 'z-walu'`);
  - `CteniZarizeniTest.kt:116` (UPDATE `cislo_zarizeni`);
  - `KonfiguraceSchemaTest.kt:54, 66`;
  - `FailClosedTest.kt:28–30`;
  - testy, které mění Z druhým upsertem `t.pokladna(z = …)`;
  - `CiziKliceTest:110`, `CiselnaRadaSchemaTest:30` (hláška `rada_po_jedne`);
  - fixture tržeb v `TrzbaSchemaTest`, `StornoSchemaTest`.
- Triggery auditu lze po zmrazení vyměnit (`DROP TRIGGER` v `.sqm` se záznamem Z11, O11).

### 2.6 Statická kontrola (`tools/ci/kontrola-sql.pl`)

Rozsah všech nových a upravených pravidel = **všechny produkční `.kt`** jako u Z12, ne jen `core/src` (bezpecak S5).

| Pravidlo | Obsah | Povoleno |
|---|---|---|
| **Z14c (úprava)** | `ulozStavRady`, `ulozCasFs`, `StavRadyTrezor`, `poCommitu` | deklarace v `Platforma.kt`; obal `platform/BezpecnyTrezor.kt`; `rada/StavRadyTrezor.kt`; `poCommitu` jen `prodej/`. **Nikdy `zarizeni/`** |
| **Z15 [MERGE]** | `zalozitRadu`, `zvysitRadu`, `vlozitCislo`, `overZarizeniProProdej(`, `predProdejem(`, `overRezervaciProtiTrezoru(` | jen `rada/PrideleniCisla.kt`; `predProdejem(` a `overRezervaciProtiTrezoru(` navíc `prodej/ProdejServiceImpl.kt`; deklarace v `PokladnaCore.kt` |
| **Z15b** | `ulozitPokladnu`, `trzbaQueries.vlozit`, `pouzitRezervaci`, `propadnout`, `zmenitZarizeni`, `novaInstalace`; `PokladnaDb(`, `PokladnaDb.Schema`, `*Queries` | `ulozitPokladnu` nikde; `vlozit`/`pouzitRezervaci` jen `prodej/`; `propadnout` `prodej/` a `rada/VolbaZ.kt`; `zmenitZarizeni`, `novaInstalace` jen `rada/VolbaZ.kt`; `PokladnaDb`/`Queries` mimo `core/src` nikde |
| **Z15c (nové)** | literál `\b(INSERT\|UPDATE\|DELETE)\b[^"]*\b(ciselna_rada\|cislo_dokladu\|rezervace_\w+\|trzba\|polozka\|pokladna\|db_info\|udalost)\b`; literál `"(BEGIN\|COMMIT\|ROLLBACK\|SAVEPOINT\|RELEASE)\b` | jen `db/` (a stávající výjimky 2b) |
| **Z15d (nové)** | `driver.execute(`, `executeQuery(` (surové SQL, které Z15c neodhalí při spojování řetězců) | jen `db/`; přesná výjimka: `zarizeni/CteniZarizeni.kt` (hlídá Z14a) (bezpecak N-2.4). Výjimka `PokladnaCore.kt` zrušena 22. 12. 2026 (autor), `allowlistVlastniDb` zanikl (`48` kap. 4.1) |
| **Z16** | `\btransaction(WithResult)?\s*[({]` | `db/BranaDb.kt`, `db/SpravaSchematu.kt` (migrace, oponent 12) |

Samotest dostane vzorky obejití (`driver.execute(null, "UPDATE ciselna_rada …")`, `.transaction{`, `stavRady.poCommitu` v `zarizeni/`, `PokladnaDb(driver)` v `shared`).

---

## 3. Číselná řada a přidělení

### 3.1 Formát (R8)

`RR` = `PragueTime.rok(ted) % 100`, `Z` = `pokladna.cislo_zarizeni`, `NNNNNNN` = 1…9 999 999. Formát bez `String.format`:

`(rok % 100).toString().padStart(2,'0') + z + n.toString().padStart(7,'0')`

Test hlídá shodu s CHECK `printf`.

### 3.2 Kostra prodejní transakce

```kotlin
private suspend fun <T> transakce(blok: PokladnaDb.() -> Interni<T>, poCommitu: (T) -> Unit): ProdejVysledek<T> {
    if (core.rezim == RezimDb.JEN_OVERENI) return JenOvereni
    if (core.prostredi == PRODUKCE) stavRady.nactiJednou()                // IO mimo dispečer, single-flight
    return try {
        withContext(zapis.dispatcher + NonCancellable) {                  // commit a kroky po něm nelze přerušit (vzor zavriPodZamkem)
            brana.operace {
                val r = zapis.zapisovaTransakce(blok)
                when (r) {
                    is Interni.Restart -> { core.vystavRestartRady(r.rozdil); RestartRady }   // _rozhodnuti jen na dispečeru
                    is Interni.Ok -> {
                        runCatching { poCommitu(r.hodnota) }.onFailure { log.w { "Po commitu: ${it::class.simpleName}" } }
                        Ok(r.hodnota)                                     // po commitu VŽDY Ok (oponent 1)
                    }
                    is Interni.Odmitnuto -> r.vysledek
                }
            }
        }
    } catch (e: CancellationException) { throw e                          // před vstupem i na výstupu withContext (změna dispečera):
                                                                          // commit a poCommitu proběhly, ztratí se jen návratová hodnota
    } catch (e: ZarizeniNeovereneException) { ZarizeniNeovereno(e.duvod)
    } catch (e: DbZavrenaException) { DbNedostupna(core.zdravi.value)
    } catch (e: Exception) { if (core.zdravi.value != OK) DbNedostupna(core.zdravi.value) else Chyba(e::class.simpleName ?: "?") }
}
```

- `poCommitu` (trezor, háček PR 6) se nikdy neblokuje: jen paměť a `launch` ve scope core.
- Proběhne vždy, i když volající mezitím zrušil. `withContext` pak na výstupu vyhodí `CancellationException` a ztratí se jen návratová hodnota (oponent N4).
- **Požadavek fáze 4:** UI volá prodej ve scope nezávislém na obrazovce. Po zrušení nebo nejasném výsledku načte `ProdejService.posledniTrzba()`, aby nevznikl dvojí prodej.
- Odmítnutí bez výjimky (`Interni.Odmitnuto`) commitne jen audit, který se zapsal před ním (kap. 3.5). Rollback nastane jen u výjimky.

### 3.3 `predProdejem`, `prideleni`, kontrola rezervace

```kotlin
fun PokladnaDb.predProdejem(): Predprodej {
    check(driver.currentTransaction() != null)
    core.overZarizeniProProdej()                                     // [MERGE] (c): rozhodnutí, značka, K5, TREZOR_BEZ_PODPORY
    val ted = hodiny.ted()
    val p = pokladna() ?: return Odmitnuto(Nenakonfigurovano)
    val v = KontrolaHodin.vyhodnot(ted, vstupyHodin(ted))            // kap. 4
    if (v is Neverohodne) { AuditProdeje.neverohodnyCas(this, v, ted)
        return Odmitnuto(NeverohodnyCas(v.duvod, if (v.potvrditLze) TokenPotvrzeni(ted, v.duvod) else null)) }
    return Ok(KontextProdeje(ted, PragueTime.rok(ted), p, varovaniCasu(v, ted)))   // odlehlé roky, PredMinimalnimDatem
}

fun PokladnaDb.prideleni(ucel: UcelCisla, sestavData: ((KontextProdeje, String) -> String?)?): Prideleni {
    val k = predProdejem().okNeboVrat { return it }
    val z = k.pokladna.z
    val n = (posledniVRade(k.rok, z) ?: 0) + 1                       // nic nezapsáno
    if (n > 9_999_999) return Odmitnuto(RadaVycerpana)
    stavRady.maximum(k.rok, z)?.let { vT ->                          // [MERGE] (b); PRODUKCE
        if (n <= vT) { AuditProdeje.restartZjisten(this, k.rok, z, n - 1, vT, k.ted); return Restart(RozdilRady(k.rok, z, (n - 1).takeIf { it > 0 }, vT)) }
    }
    val porad = formatPoradCis(k.rok, z, n)
    val data = sestavData?.let { it(k, porad) ?: return Odmitnuto(NeplatnaData) }   // před zápisem čísla
    zalozitRadu(k.rok, z); check(zvysitRadu(k.rok, z) == 1L)         // až po kontrolách (evidencePrazdna)
    vlozitCislo(porad, k.rok, z, n, ucel, if (ucel == QR) REZERVOVANO else POUZITO, k.ted, if (ucel == QR) null else k.ted)
    return Ok(porad, k, data, StavRady(k.rok, z, n).takeIf { core.prostredi == PRODUKCE })
}

/** T2a (oponent 3): rezervace ze starší kopie DB – čísla řady mohla evidovat ztracená DB. */
fun PokladnaDb.overRezervaciProtiTrezoru(rok: Int, z: Int): RozdilRady? {
    val vT = stavRady.maximum(rok, z) ?: return null
    val vDb = posledniVRade(rok, z) ?: 0
    return if (vDb < vT) RozdilRady(rok, z, vDb, vT).also { AuditProdeje.restartZjisten(this, rok, z, vDb, vT, hodiny.ted()) } else null
}
```

- **(b) porovnává položku trezoru se stejným `(rok, Z)` jako přidělované číslo**, bez ohledu na potvrzení roku. Kryje i cesty po potlačení `CIZI_ZNACKA` a po `potvrdPuvodniTelefon`, kde krok 7 restart nekontroluje (`24` 14). Stav trezoru se načte při prvním prodeji v běhu.
- **`RESTART_RADY` z přidělení nebo z T2a:** vznikne `RozhodnutiZarizeni(RESTART_RADY, …, situace = Situace.spocti(Podklad.RestartRady(inst, z, [rozdil])))`. Další prodej zastaví už `overZarizeniProProdej`, audit se tedy neopakuje.

### 3.4 Stav řady v trezoru

| Krok | Chování |
|---|---|
| načtení | `nactiJednou()` před 1. prodejem v běhu (`Mutex`, IO, mimo dispečer). Neúspěch → zkusí znovu další prodej |
| podpora | `podporujeStavRady == false` v PRODUKCI → `overZarizeniProProdej` hodí `TREZOR_BEZ_PODPORY`. Prodej stojí, fronta běží (bezpecak V2, fail-closed). `null` (výjimka) = jako `Nedostupny` |
| `Nedostupny` | prodej pokračuje (jako ř. 2/11 `24`). Audit `TREZOR_NEDOSTUPNY(op=STAVY;kod=…)` 1×/24 h ve vlastní `zapisovaTransakce` na dispečeru. Kritérium K5 (≥ 4 záznamy **`op=STAVY` bez ohledu na kód** za 96 h, `pocetTypuSPrefixemOd`, evidence neprázdná, poslední kód mimo `prechodneKody`) → další prodej hodí `TREZOR_DLOUHODOBE` (bezpecak S3, N-2.3; rozšíření K5 [R] z kroku 7 na běh). Střídající se kódy tak kritérium neobejdou |
| (b) | `maximum(rok, Z)` = max(načteno, zapsáno v běhu) |
| zápis | po commitu, jen PRODUKCE, rok = `rok(ted)` (`require`). Paměť ihned; trezor sloučeně (nejvyšší `n` pro `(rok, Z)`), jeden zápis naráz. Chyba → `TREZOR_NEDOSTUPNY(op=ZAPIS_RADY;kod=…)` 1×/24 h, bez blokace. Při splnění kritéria K5 (`op=ZAPIS_RADY`, ≥ 4 za 96 h) přibude **trvalé upozornění** `TrezorNedostupny(dlouhodobe = true, blokuje = false)`, protože (b) je pak neúčinná (bezpecak N-2.3) |
| zavření | `zavri()` → `dokonci()` (limit 2 s) před zavřením driveru |

[D] Selhání zápisu stavu řady prodej neblokuje (trezor smí být pozadu, `16` 6.2), riziko R3. Trezor, který hlásí podporu, ale stavy trvale vrací `Chybi`, nejde odlišit od nového zařízení. To je riziko R16 a kontraktní test PR 7.

### 3.5 Pořadí kroků a co se commitne

| Krok | Výsledek | Commit |
|---|---|---|
| 1 `overZarizeniProProdej()` | `ZarizeniNeovereno` | nic (výjimka) |
| 2 `ted`, pokladna | `Nenakonfigurovano` | nic |
| 3 hodiny | `NeverohodnyCas(token?)` | audit `NEVEROHODNY_CAS` |
| 3b varování | odlehlý rok, `PredMinimalnimDatem` | audit `ODCHYLKA_CASU` (odlehlý rok) |
| 4 `n` | `RadaVycerpana` | audit z 3b |
| 5 (b) trezor | `RestartRady` | audit `RESTART_RADY(zjisteno;…)` |
| 6 Data | `NeplatnaData` | audit z 3b (číslo se nespotřebuje) |
| 7 řada, číslo, tržba, položky | výjimka → rollback | vše |

### 3.6 Přechod roku a hranice

- `RR` z okamžiku přidělení, řada se zakládá líně.
- QR z 31. 12. zaplacená 1. 1. má `RR` starého roku a `dat_trzby` nového; přípustné.
- `n > 9 999 999` → `RadaVycerpana`.

---

## 4. Kontrola hodin (D-d)

### 4.1 Vstupy (čtené v transakci přidělení)

| Vstup | Zdroj |
|---|---|
| `minCasKodu` | konstanta `MIN_CAS_KODU_S` (kap. 4.7) |
| `posledniCasDb` | `max(posledniCasTrzeb, posledniCasCisel)`; při potvrzení (kap. 4.5) maximum z variant `…Po` a `…Do` |
| `rokyVlastni` | `maxRokCisel` (při potvrzení `…Po`/`…Do`) |
| `datPrijOvereny` | `datPrijOvereny` (pokusy `PRIJATO`, \|`dat_prij` − `dat_odesl`\| ≤ 600 s); v PR 5 `null`. **[ZMĚNA `28` 13.4, `29` 1.4]:** PR 6 zúží na ≤ 300 s a v PRODUKCI jen ověřený podpis (600 s × tolerance 300 s pravidla 4 by u hodin pozadu o 301–600 s blokovalo prodej po každém `PRIJATO`); PR 8 (implementováno, `29` kap. 1.4, 19) nahradil platným měřením prvního zaslání: `odchylka_casu_s IS NOT NULL`, \|o\| ≤ 287 s a `(podpis_overen IS 1 OR PLAYGROUND)`; pravidla 2a, O-C7 (2a i u Zaplaceno a `zaevidujPropadlouQr`), O-C8 → `29` kap. 4 |
| `casFs` | [P1 A] trezor (načteno se stavy) |
| `rokOdlozenych` | max z `PokladnaCore.rokyOdlozenych` (poslední `nactiVolbuZ`) a `rokOdl` z auditu volby (`auditVolbyOd`) |
| `stavyTrezoru` | `StavRadyTrezor` (PRODUKCE) |
| `potvrzeni` | `posledniTypuSPrefixem(NEVEROHODNY_CAS, 'potvrzeno;')` |
| `datumOvereno` | PRODUKCE: `casFs ≠ null`, existuje pokus `PRIJATO`, nebo audit `potvrzeno;duvod=OVERIT_DATUM` |
| `evidencePrazdna` | `evidencePrazdna` (2c) |

### 4.2 Pravidla (pořadí; první zásah rozhoduje)

| # | Podmínka | Důvod | Token (potvrdit lze) |
|---|---|---|---|
| 1 | `rok(ted) ∉ 2026..2099` | `ROK_MIMO_ROZSAH` | ne |
| 2 | `ted < minCasKodu` | `PRED_VERZI_APLIKACE` | ne |
| **2a** | **[PR 8, `29` kap. 4.2]** živá kotva ∧ `\|o\| − n > 600 s` ∧ odchylka nepotvrzena | `ODCHYLKA_OD_FS` | ano (PIN; platí i u Zaplaceno a `zaevidujPropadlouQr`, O-C7 A) |
| 3 | `ted < posledniCasDb − 300` | `PRED_POSLEDNIM_ZAZNAMEM` | ano [P2] |
| 4 | `ted < max(datPrijOvereny, casFs) − 300` | `PRED_CASEM_FS` | ne |
| 5 | `rok(ted) < R` (kap. 4.3) | `ROK_PRED_POTVRZENYM` | ano, jen když R plyne jen z `rokyVlastni` |
| 6 | [P1 A] PRODUKCE ∧ `evidencePrazdna` ∧ ¬`datumOvereno` | `OVERIT_DATUM` | ano (jednorázově) |
| – | odlehlé roky; `ted < MIN_DATUM_TRZBY(prostředí)` | `Ok` + varování | – |

- **Vypuštěno `ROK_ZA_CASEM_FS`** (`rok > rok(dat_prij) + 1`) [ODCHYLKA `16` 6.2, `06` 11]. Po pauze delší než rok (sezónní prodej) by blokovalo natrvalo, protože bez tržby nepřijde odpověď FS a `dat_prij` se neposune. Hodiny napřed zachytí FS varováním 4 (`03` 1.3: `dat_trzby` > 2 h v budoucnosti) a PR 6/8 je ohlásí jako `ODCHYLKA_CASU`. Po návratu hodin platí pravidla 3 a 5.
- **Pravidlo 2a (PR 8, implementováno):** jistá odchylka od času FS nad 600 s blokuje, před 3, aby jedno potvrzení pokrylo všechna potvrditelná pravidla; zasáhne-li nepotvrditelné pravidlo 4, vrací se jeho verdikt bez tokenu. Platí i na Zaplaceno. Pravidla 3 a 5 po opravě hodin automaticky splní živá kotva v pásmu `OK` z tržby tohoto běhu (O-C8, audit `potvrzeno;…;zdroj=FS`). V PRODUKCI do fáze 5 neaktivní (měření se bez ověřeného podpisu neukládá). Volbu Z 2a neblokuje (`29` kap. 4.2, 4.4, 19).
- **Smazaný rok (`48` kap. 6):** `rok(ted)` ≤ poslední ročně smazaný rok (`VstupyHodin.smazanyRok`) → `ROK_PRED_POTVRZENYM` bez tokenu; vyhodnotí se hned po pravidlech 1 a 2 a výjimka po obnově z kap. 4.3 pro něj neplatí.
- **Pravidlo 4 bere jen ověřený čas FS.** Jediná odpověď s budoucím `dat_prij` (podpis odpovědi se do fáze 5 neověřuje) tak trvale nezablokuje.
- `MIN_DATUM_TRZBY`: PRODUKCE 1. 1. 2027 0:00, PG 1. 7. 2026 0:00 (`02` 1.1). Jde jen o varování, FS by vrátil varování 5 (kontrolor 6).
- **PLAYGROUND:** pravidla 1–5 bez trezoru a bez pravidla 6. `JEN_OVERENI` kontrolu nespouští.

### 4.3 Potvrzený rok R a osamělý rok (`24` 6.2, 14)

**Výjimka po obnově ze zálohy (autor 19. 12. 2026, `43` kap. 8):** u pokladny obnovené ze zálohy (v evidenci je audit `OBNOVA_ZALOHY`) smí obsluha `ROK_PRED_POTVRZENYM` plynoucí z odložených DB nebo z trezoru potvrdit (v UI opsáním data); po potvrzení se tyto zdroje roku přestanou brát. Jinde zákaz trvá (`VstupyHodin.poObnove`, `rokPotvrzenObsluhou`). Potvrzení času a `rokOdl` z auditů s `id` ≤ poslednímu `OBNOVA_ZALOHY` se po obnově neberou (rozhoduje `id`, nikdy čas). **Mez potvrzení:** audit potvrzení nese `mez=<rok>` (potvrzený rok); potvrzení platí jen do něj, vyšší rok vyžádá nové potvrzení; potvrzení bez `mez=` po obnově neplatí; automatické kotvy (`zdroj=FS`) se nepočítají (`PokladnaCore`/`PrideleniCisla.vstupyHodin`, `Udalost.sq posledniPotvrzeniRokuObsluhou`).

```
R = max(rokyVlastni ∪ {rokOdlozenych} ∪ { r : položky trezoru s rokem r mají ≥ 2 různá Z })
odlehleRoky = { s.rok : s.rok > rok(ted), rok s.rok není potvrzený }   → ODCHYLKA_CASU("zdroj=TREZOR;rok=<r>") 1×/24 h, prodej pokračuje
```

- Roky odložených DB se zapíšou do auditu volby Z (`rokOdl=<max>`) a čtou se z něj. Restart procesu mezi volbou a prvním prodejem je tedy nezapomene (oponent 20).
- `zvolZ` odmítne, je-li `rok(ted) < max(rok odložených z tokenu)`.

### 4.4 Doplňkový zdroj [P1]

**Problém:** po ztrátě DB s hodinami vrácenými o rok:

- se `porad_cis` nekoliduje (jiné `RR`);
- Data nesou chybné `dat_trzby` a FS ho neoznačí, protože varování 5 hlásí až posun o více než 2 roky do minulosti (`03` 1.3; ověřeno).

**Doporučeno A**, kombinace dvou opatření:

- **čas FS v trezoru:** PR 6 po `PRIJATO` (shoda UUID a prostředí) zapíše `ulozCasFs(dat_prij)`, jen když \|`dat_prij` − `ted`\| ≤ 600 s. PR 5 ho čte (pravidlo 4). **[ZMĚNA `28` 13.4, `29` 1.4]:** zápis jen z prvního zaslání (`fsNemohlVidet`), v PRODUKCI jen s ověřeným podpisem a jen při \|`dat_prij` − `ted`\| ≤ 300 s (PR 6) – **PR 8 (implementováno) to nahradil podmínkou \|o\| + n ≤ 300 s z platného měření prvního zaslání** (`29` kap. 1.4); zapisuje se přes `ZapisCasuFs`, `StavRadyTrezor` podmínky ověří znovu. Hodiny pozadu o 300–600 s `casFs` nezapíšou, P1 pak drží pravidlo 6 a pásmo `VAROVANI` z PR 8.
- **jednorázové potvrzení data** u nové produkční DB bez ověřeného času (pravidlo 6): je celé v PR 5 a kryje i odinstalaci na Androidu.

Při trvalé odchylce hodin nad 5 min ([ZMĚNA `29` 1.4]: |o| + n > 300 s) se čas FS nikdy nezapíše; pak chrání jen pravidlo 6 a ODCHYLKA z PR 6.

### 4.5 Potvrzení času obsluhou (`potvrdCasTelefonu`, [P2 A], [P1 A] pravidlo 6)

1. Vstupem je jen `TokenPotvrzeni` z verdiktu (`internal` konstruktor; bezpecak S1).
2. V transakci se verdikt **přepočítá** s čerstvým `ted`. Potvrzení se zapíše, jen když:
   - verdikt má stejný důvod;
   - důvod lze potvrdit;
   - \|`ted` − `token.ted`\| ≤ 600 s.

   Jinak `NeverohodnyCas` s novým tokenem.
3. Audit `NEVEROHODNY_CAS("potvrzeno;duvod=<D>;ted=<t>;idT=<max trzba.id>;idC=<max cislo_dokladu.rowid>")` (`snimekId`).
4. **Vylučování podle snímku, ne času** (bezpecak V1, oponent 4):
   - mimo kontrolu jsou jen záznamy s `id ≤ idT` (`rowid ≤ idC`) a časem nad `t + 300`, resp. rokem nad `rok(t)`;
   - záznamy vzniklé po potvrzení se počítají vždy (dotazy `…Po`), takže pozdější vrácení hodin se znovu chytí;
   - platí poslední potvrzení.
5. `OVERIT_DATUM`: stejný mechanismus, audit `potvrzeno;duvod=OVERIT_DATUM;…` splní pravidlo 6.
6. **PR 6:** první `PRIJATO` po potvrzení porovná `dat_prij` s `ted`. Při \|Δ\| > 600 s zapíše `ODCHYLKA_CASU("zdroj=POTVRZENI;…")` a ukáže trvalé upozornění (bezpecak S1). **PR 8:** bere se jen první `PRIJATO` s `odchylka_casu_s IS NOT NULL` (měření z prvního zaslání; zahozené měření kontrolu nespotřebuje); kontrola se týká jen potvrzení z allowlistu (`PRED_POSLEDNIM_ZAZNAMEM`, `ROK_PRED_POTVRZENYM`, `OVERIT_DATUM`, bez `zdroj=FS`), ne `ODCHYLKA_OD_FS` ani automatického potvrzení kotvou (`29` kap. 10.1 body 9, 15).
   - **Potvrzení 2a (PR 8, `29` kap. 4.2):** token nese `odchylkaMs` a `kryje`; přepočet přijme jen stejný důvod a `kryje` a \|o − o_token\| ≤ 120 s. Platí 24 h podle `ted` (posun dozadu ho zneplatní), spotřebuje se prvním měřením v pásmu `OK`/`VAROVANI` (audit pásma bez anti-flapu). Autoritou je DB (poslední potvrzení v `udalost`), paměť jen zrychluje; PIN vynucuje `shared`.
7. UI: za PINem ukáže čas posledního záznamu a obsluha opíše dnešní datum (oponent 18). `JEN_OVERENI` → `JenOvereni`.
8. **Riziko U8** (insider): obsluha může potvrdit hodiny skutečně pozadu a nevratně zapsat chybné `dat_trzby`. Do zápisu času FS (P1 A) to odhalí jen bod 6, s audit trailem. Proto P2 nabízí i variantu B.

### 4.6 Audit a rate-limit

- `NEVEROHODNY_CAS("duvod=<D>;ted=<t>;mez=<m>")`: 1× za 10 min pro důvod.
- `ODCHYLKA_CASU`: 1× za 24 h pro rok.
- **PR 8 (`29` kap. 5, implementováno):** `NEVEROHODNY_CAS("duvod=ODCHYLKA_OD_FS;…")` 1× za 10 min, rate-limit v paměti podle monotónních hodin (posun `ted` ho neobejde). Potvrzení 2a: `NEVEROHODNY_CAS("potvrzeno;duvod=ODCHYLKA_OD_FS;…;odchylka=…;pokus=…;kryje=…")`, automatické potvrzení kotvou `potvrzeno;duvod=<3|5>;…;zdroj=FS;pokus=…` (jediný volající `potvrzeniKotvou`, jen z `rada/PrideleniCisla.kt`). `ODCHYLKA_CASU` s `zdroj=FS` (pásmo, zahození, mono), `zdroj=TRZBA` zapisuje fronta v T5 (Z17); `zdroj=TREZOR` a `zdroj=ZAPLACENO` `AuditProdeje`. Detail jen enumy a čísla.
- Čas v budoucnosti = mimo okno, tedy zapsat (vzor `24` 7.1).

### 4.7 Minimální čas kódu [D]

`MIN_CAS_KODU_S` = 1. 12. 2026 0:00 Prague, konstanta v `core`. Aktualizuje se při vydání (checklist `21`). Generování z času buildu se nepoužije (reprodukovatelnost).

---

## 5. Prodej

### 5.1 Validace vstupu (čistá) [D]

| Pravidlo | Chyba |
|---|---|
| `celkem` 1…9 999 999 999 hal.; storno `castka` totéž | `CASTKA_MIMO_ROZSAH` |
| QR: `0 ≤ castHotove < celkem` | `CAST_HOTOVE_NEPLATNA` |
| položky ≤ 200 | `PRILIS_POLOZEK` |
| položka: `nazev` po ořezu 1–100 znaků, bez řídicích znaků a bez Unicode Cf (U+200B–F, U+202A–E, U+2066–9); `mnozstviTisicin ≠ 0`, \|m\| ≤ 99 999 000; \|cena\| < 10¹⁰; součin s kontrolou přetečení (bez `Math.*Exact`, bezpecak N3); `cenaCelkem` = zaokrouhlení `m × cena / 1000` (polovina od nuly) | `POLOZKA(i)` |
| položky neprázdné → `Σ cenaCelkem + doplněk == celkem` | `SOUCET_POLOZEK` |
| doplněk: viz níže; bez položek nedává smysl | `DOPLNEK` |

**Doplněk** (kontrolor 2, N5, `03` 1.3, 2.3, 2.4; bezpecak):

- `celk_trzba` v Datech = skutečně přijatá (vrácená) částka. Doplněk se uloží jako syntetická položka „Zaokrouhlení“ / „Spropitné“ (množství 1 000).
- **`Zaokrouhleni`** spočítá core deterministicky: `x = zaokrouhli(Σ) − Σ` na celé Kč, **polovina od nuly** (symetricky: 24,50 → 25,00, −24,50 → −25,00), \|x\| ≤ 50 hal. **Rozhodnutí autora 14. 12. 2026** (kap. 0.7); dřívější [D] „polovina nahoru“ vracela u storna −24,00 místo −25,00, vrácení je přitom placená částka.
  - Volající jen ověří `celkem == Σ + x`.
  - Povoleno jen u prodeje celé hotově a u storna `HOTOVE` (`−24,40` → `−24,00`).
  - V QR ani kombinované platbě není: QR část je přesná. Přijato, zaokrouhlení kombinace je okrajové.
  - Parametr z UI by insiderovi dovolil libovolný „rozdíl“; bez něj ne.
- **`Spropitne(x)`**: `x > 0`, jen hotovostní část. U QR platí `x ≤ castHotove`; u storna není.

### 5.2 Hotově (T1)

```kotlin
suspend fun prodejHotove(polozky, celkem, doplnek) = validace(…) ?: transakce({
    when (val p = prideleni(HOTOVE) { k, porad -> DataTrzby.sestav(k.pokladna, porad, k.ted, celkem.hodnota) }) {
        is Ok -> { trzbaQueries.vlozit(…, datTrzby = p.k.ted, castkaHotove = celkem, castkaQr = 0, dataXml = p.data, …)
                   val id = vlozenoId(); vlozitPolozky(id, polozky + doplnek?.jakoPolozka())
                   Interni.Ok(NovaTrzba(TrzbaId(id), p.porad, p.k.ted, p.k.varovani), p.stavRady) }
        is Restart -> Interni.Restart(p.rozdil)
        is Odmitnuto -> Interni.Odmitnuto(p.vysledek)
    }
}, poCommitu = { stavRady.poCommitu(it.stav); poVznikuTrzby.poVzniku(it.id) })
```

### 5.3 QR (T2, T2a, T2b; N3)

**T2 `rezervujQr`:**

1. validace;
2. otevřená rezervace → `RezervaceExistuje`;
3. `prideleni(QR)`;
4. `vlozitRezervaci(castka_qr = celkem − castHotove, celkem)` + položky (včetně doplňku);
5. po commitu `stavRady.poCommitu` a `rezervaceTohotoBehu += porad`.

**T2a `zaplacenoQr`:**

1. `predProdejem()` [MERGE];
2. `rezervace(porad)`, jinak `RezervaceNeplatna`;
3. **`overRezervaciProtiTrezoru(rok, z)` ≠ null → `RestartRady`** (oponent 3) [MERGE];
4. `celkem == r.celkem ∧ celkem − castHotove == r.castka_qr`, jinak `NesouladCastky`;
5. Data z aktuální konfigurace a `ted`; při selhání `NeplatnaData`, rezervace zůstává;
6. `pouzitRezervaci(uzavren = ted)` → tržba → položky z rezervace → `smazatRezervacniPolozky`;
7. varování `DokoncenoPozde`, je-li `ted − pridelen > 3600` (kontrolor 5);
8. po commitu háček, odebrat z `rezervaceTohotoBehu`, přepočet upozornění.

**T2b `zrusQr`:**

- bez `predProdejem` (zrušení nic neeviduje);
- `propadnout(ZRUSENO` pro rezervaci z tohoto běhu, jinak `NEDOKONCENO)` + smazat položky + `CISLO_PROPADLO`.
- **Požadavek UI fáze 4 (kontrolor-eet N1, review kódu 5a):** zrušení **kombinované** platby (`castHotove > 0`) po převzetí hotovosti by hotovost nechalo neevidovanou. UI na to upozorní a nabídne prodej hotově na hotovostní část (nová tržba T1), nebo vrácení hotovosti zákazníkovi. Řešení (ve větvi `feat/kombinovana-platba`): `50`.

`castHotove = celkem` je prodej hotově. Změna částky = zrušit a vytvořit novou rezervaci.

### 5.4 Rezervace po pádu, s klonem, s restartem

| Situace | Chování |
|---|---|
| z minulého běhu | trvalé `NedokoncenaQr` (2b); dokončit (UI ukáže `pridelen`, `DokoncenoPozde`) nebo zrušit (`NEDOKONCENO`) |
| z tohoto běhu | nehlásí se jako `NedokoncenaQr` (snímek `rezervaceTohotoBehu`) |
| s klonem | do vyřešení Zaplaceno stojí, Zrušit jde (ale propadlá čísla klonu a originálu se mohou lišit – R7). `zvolZ(puvodniProdava = true)` → propadne; `false` → zůstane |
| s `RESTART_RADY` | Zaplaceno → `RestartRady` (T2a krok 3); při `zvolZ` propadne vždy [D]. **Požadavek 5b (oponent S3, review kódu 5a):** je-li platba už přijatá (obsluha potvrdila Zaplaceno a dostala `RestartRady`), musí ji 5b po `zvolZ` zaevidovat jako novou tržbu pod novým číslem nového Z (s auditem vazby na propadlé číslo), jinak přijatá platba zůstane neevidovaná; test v `RezervaceKlonTest`/restart |
| změna Z v nastavení | zůstane |

### 5.5 Storno (T3)

1. Validace; položky storna volitelné (`Σ + zaokrouhlení = −castka`; zaokrouhlení jen `HOTOVE`).
2. `podleId` → `PUVODNI_NEEXISTUJE` / `NENI_PRODEJ`; `PREVYSUJE_ZBYTEK` (zbytek = `celk_trzba` původní včetně spropitného + součet storen); `ODMITNUTA` podle [P3].
3. `prideleni(STORNO)` s Daty:
   - `celk_trzba = −castka`;
   - `dat_trzby` = teď;
   - aktuální `eic_popl`, `id_jednotky`, `id_pokl` (`03` 2.3).
4. `castka_hotove`/`castka_qr` podle `zpusob`; `puvodni_trzba_id`.
5. Po commitu jako T1.

Bez technické vazby v Datech. Storno přes rok je povolené (N11).

**Vratka bez vazby (C3, O10; `38` kap. 6):** `ProdejService.vratkaBezVazby(castka, zpusob, duvod, puvodniPoradCis?, polozky, doplnek?)` jde sdílenou cestou `transakce` → `prideleni(STORNO, kontrola, …)` → `poPrideleni` → `poVznikuTrzby`, tedy stejné kontroly jako prodej a storno (čas, zařízení, B-2, restart řady, `JenOvereni`, vyčerpání řady) a číslo účelu `STORNO` v téže řadě. Místo kroku 2: formát `puvodniPoradCis` ve vstupu (`ChybaVstupu.PuvodniCislo`) a v transakci kontrola čísla (prodej k číslu – i propadlé QR zaevidované po restartu pod novým číslem (audit `QR_PO_RESTARTU`) → `StornoNelze(PRODEJ_V_POKLADNE, prodej = id tržby)`, jiné číslo této DB → `CISLO_TETO_POKLADNY`). Zápis: `puvodni_trzba_id = NULL`, `duvod_bez_vazby`, `puvodni_porad_cis`; `PuvodniOdmitnuta` se neuplatní. Limit částky core nemá (jen dialog v UI).

### 5.6 Data

```kotlin
fun DataTrzby.sestav(p, porad, datTrzby, celkem): String? {
    val xml = EetXml.dataElement(EetXml.dataAttributes(TrzbaData(p.eicPopl, p.idJednotky, p.idPokl, porad, datTrzby, celkem)))
    if (xml.encodeToByteArray().size > 512) return null                     // v1 Data ~200 B (kontrolor 8)
    return if (EetPriprava.kontrolaDat(xml) == null) xml else null          // [P6 A]
}
```

- Nic z certifikátu se nepotřebuje.
- **Požadavek PR 4:** import odmítne certifikát, se kterým by obálka s Daty 512 B přesáhla 12 000 B. Test s fake signerem přes `EetPriprava`.
- **Invariant serializace** (`20` 8): `DataTrzbyTest` porovná uložená Data s `EetXml.dataElement` a ověří, že projdou `priprav` s fake signerem.

### 5.7 Stavy po PR 5

```mermaid
stateDiagram-v2
  [*] --> POUZITO: hotově / storno (T1, T3: tx s tržbou)
  [*] --> REZERVOVANO: QR zobrazen (T2)
  REZERVOVANO --> POUZITO: Zaplaceno (T2a)
  REZERVOVANO --> PROPADLO: Zrušit v tomto běhu (ZRUSENO)
  REZERVOVANO --> PROPADLO: po pádu / klon „originál prodává“ / restart řady (NEDOKONCENO)
  POUZITO --> [*]
  PROPADLO --> [*]
```

```mermaid
stateDiagram-v2
  [*] --> CEKA: prodej / Zaplaceno / storno – data_xml jednou, bez pokusu
  CEKA --> [*]: dál PR 6
```

---

## 6. Volba Z a `id_pokl`

### 6.1 Situace

| Situace | Vstup | Zápis | Audit (před změnou) |
|---|---|---|---|
| onboarding PRODUKCE (ř. 7/8, bez rozhodnutí) | `nactiVolbuZ(rucne)` | `zalozPokladnu` | `ZMENA_POKLADNY("prvni;z=-><b>;drivePouzivano=0\|1[;rucne=…][;posledni=…][;rokOdl=…]")` |
| onboarding s `NOVA_DB` (ř. 3, 4) | `nactiVolbuZ(r, rucne)` | `zalozPokladnu` | `ROZHODNUTI_ZARIZENI("situace=…;duvod=NOVA_DB;volba=NOVE_Z;z=-><b>;…")` |
| `NOVA_DB` při nakonfigurované pokladně s prázdnou evidencí (oponent 8) | `nactiVolbuZ(r, rucne)` | `zvolZ`; smí potvrdit stávající Z | `ROZHODNUTI_ZARIZENI(…;z=<a>-><a>)` |
| klon (`JINA_INSTALACE`, `ZNACKA_CHYBI`) | `nactiVolbuZ(r, rucne)` | `zvolZ` + nová `instalace` | `KLON_INSTALACE("situace=…;duvod=<D>;volba=NOVE_Z;z=<a>-><b>;puvodniProdava=0\|1;idPokl=NOVE\|BEZE_ZMENY…")` |
| `RESTART_RADY` | `nactiVolbuZ(r, rucne)` | `zvolZ` | `RESTART_RADY("situace=…;…;z=<a>-><b>")` |
| nastavení | `nactiVolbuZ(rucne)` | `zvolZ` | `ZMENA_POKLADNY("zmena;z=<a>-><b>…")` |
| PLAYGROUND | – | `zalozPokladnu(null, …, z = 0)`; `zvolZ` → `Nepovoleno` | `ZMENA_POKLADNY("prvni;z=->0")` |

- [D] **Volba bez rozhodnutí** používá stejné čtení pod zámkem (`r = null`). Varianta „ř. 7/8 + stavy → `NOVA_DB`“ se nepoužije, protože by měnila detekci 2c.
- **`NOVA_DB` s nakonfigurovanou pokladnou – ponechání stávajícího Z** [ODCHYLKA `24` 5.2 „`DB_POKLADNA` vždy tvrdě“] (oponent 8, kontrolor N3). Stávající Z smí zůstat **jen při současném splnění** (vše ověřeno znovu v transakci `zvolZ`):
  - (a) Z ∈ `volnaZ` přepočtené ze **všech ostatních zdrojů** (vlastní řady, trezor, odložené DB, obsluha, audit); vynechá se jen zdroj `DB_POKLADNA`;
  - (b) `evidencePrazdna` v téže transakci, tedy z tohoto Z v této DB nikdy nevzniklo číslo;
  - (c) volba je **úplná** (`vol.uplne`). Při neúplné volbě (nečitelná odložená DB, [K3 A]) se `DB_POKLADNA` vylučuje tvrdě jako v `24` 5.2, protože stávající Z je nejspíš Z poškozené DB.

  Jinak `ZNeniVolne`. Bez (a)–(c) by se Z spálilo zbytečně.
- **iPhone v PRODUKCI [ODCHYLKA, `54` kap. 7.3 R-Z1]:** podmínka (c) není nikdy splněna, protože každá volba Z je tam neúplná (kap. 6.2). U nové DB s nakonfigurovanou pokladnou se proto stávající Z nepodrží a vždy se spálí (zásoba 9 za rok). Android beze změny.

### 6.2 Ruční vyloučení a neúplnost ([K3 A], [K6])

- `drivePouzitaZ` → `ZdrojZ.OBSLUHA` tvrdě (aditivní hodnota výčtu v Kotlinu).
- `posledniCislo` (formát `RRZNNNNNNN`) → jeho Z tvrdě pro rok ≥ aktuální − 1.
- Obojí se zapíše do auditu a `nactiVolbuZ` to čte zpět (`auditVolbyOd`, včetně samotného `posledni=`, oponent 15).
- **Onboarding PRODUKCE:**
  - `OdpovediOnboardingu.drivePouzivano` je povinné, bez výchozí hodnoty (oponent 10);
  - `true` bez údajů → volba je neúplná.
- Neúplná volba bez `potvrzeniNeuplne` → `VyzadujePotvrzeni`; `navrhZ` se nezobrazí jako výchozí.
- `stavyRady` `Nedostupny` → volba neúplná, nikdy úplná „bez trezoru“ (bezpecak N4).
- **iPhone v PRODUKCI (`54` kap. 7, Q4 A):** `nactiVolbuZ` přidá vždy `Neuplnost.TrezorMuzeBytStary` (`ZarizeniTrezor.muzeVratitStarsiStav`): obnova iPhonu ze zálohy vrátí Keychain ve starém stavu a nic to neprozradí. Platí pro první konfiguraci, novou DB, obnovu, klon, restart řady i nastavení. Záznam volby má stávající tvar (`neuplna=1`), příčina je jen v UI a v logu. Snímek konců řad (`konce;rady=…`) nese `neuplna=1` také. Dialog rozhodnutí na iPhonu nabídne zadání posledního čísla účtenky (např. VS poslední QR platby) a dříve použitých Z; na Androidu se nemění.

### 6.3 Transakce „nové Z“ (`zvolZ`)

```kotlin
suspend fun zvolZ(volba, z, idPokl, odp): ZmenaZVysledek = try {
    if (prostredi != PRODUKCE || rezim != PLNY) return Nepovoleno
    val t = volba.token
    val cteni = withContext(Dispatchers.IO) { /* značka, alias aktivního certifikátu, stavy řady – čerstvě */ }
    val inst = …; var novaInst: String? = null
    val v = withContext(zapis.dispatcher + NonCancellable) { brana.operace {
        if (t.r !== _rozhodnuti.value || t.generace != generaceVolby) return@operace Neaktualni     // [MERGE] identita r
        val ted = ted(); if (KrokZarizeni.rokZ(ted) != t.rok) return@operace Neaktualni
        val p = zapis.zapisovaTransakce {
            if (t.r != null && !platiStale(t.r, cteni)) return@zapisovaTransakce Neaktualni
            val vol0 = Volba.prepocet(vlastniDb(this, t.rok, bezDbPokladna = false), cteni.stavy,
                                      t.odlozeneNalezy, t.rucne + rucneZAuditu(this))                  // [MERGE] volnaZ v transakci
            // kap. 6.1 (a)–(c): DB_POKLADNA vynechat jen u NOVA_DB, prázdné evidence (v této tx) a úplné volby
            val vol = if (t.r?.duvod == NOVA_DB && evidencePrazdna() && vol0.uplne) vol0.bezZdroje(DB_POKLADNA) else vol0
            when { vol.volnaZ.isEmpty() -> return@zapisovaTransakce ZVycerpano
                   z !in vol.volnaZ -> return@zapisovaTransakce ZNeniVolne
                   !vol.uplne && !odp.potvrzeniNeuplne -> return@zapisovaTransakce VyzadujePotvrzeni }
            kontrolaHodinProVolbu(ted, t)?.let { return@zapisovaTransakce NeverohodnyCas(it) }      // vč. rok odložených
            val stare = pokladna()!!
            if (odp.puvodniProdava == true && idPokl == stare.idPokl) return@zapisovaTransakce IdPoklMusiBytNove
            val klon = t.r?.duvod in setOf(JINA_INSTALACE, ZNACKA_CHYBI)
            novaInst = if (klon) Uuid.random().toString() else null
            otevrenaRezervace()?.let { if ((klon && odp.puvodniProdava == true) || t.r?.duvod == RESTART_RADY) propadnoutRezervaci(it, NEDOKONCENO, ted) }
            AuditProdeje.noveZ(this, t.r, situaceAuditu(t.r, cteni.znacka, novaInst ?: inst), stare.z, z, odp, t, ted)   // PŘED změnou (S4)
            konfiguraceQueries.zmenitZarizeni(z, idPokl, ted)                                        // trigger pokladna_z_audit
            novaInst?.let { dbInfoQueries.novaInstalace(it) }                                        // až po Z: db_info_instalace_audit (bz N-2.1)
            Zmeneno(false)
        }
        if (p !is Zmeneno) return@operace p
        _rozhodnuti.value = null; generaceVolby++
        val znacka = t.r != null && t.r.duvod != RESTART_RADY                                       // oponent 21
        if (znacka) krok7 = krok7.sZnackou(CEKA_BLOKUJE, null)
        aktualizujUpozorneniZarizeni(); obnovOdvozenaUpozorneni()
        // značka po commitu, stále v NonCancellable – zrušení volajícího ji nepřeskočí (oponent N4)
        if (!znacka) p else Zmeneno(try { zkusZapsatZnackuNaDispeceru() }
            catch (e: DbZavrenaException) { trezor.ulozZnackuInstalace(prostredi, novaInst ?: inst).ok }
            catch (e: Exception) { false })                                                          // po commitu vždy Zmeneno (oponent 7)
    } }
    v
} catch (e: CancellationException) { throw e } catch (e: DbZavrenaException) { Zavreno } catch (e: Exception) { Chyba(e::class.simpleName ?: "?") }
```

- **Pořadí** (`24` 7.1): transakce → `_rozhodnuti = null` → značka.
  - Do zápisu značky prodej stojí (`CEKA_BLOKUJE`).
  - Po restartu se u `ZNACKA_CHYBI` a ř. 3 otázka položí znovu.
  - U `CIZI_ZNACKA` audit s novou instalací potlačí další otázku.
- **`platiStale`:**
  - `NOVA_DB`, klon: `KrokZarizeni.znovu` vrátí stejné `(duvod, situace)`;
  - `RESTART_RADY`: rozdíl stále trvá (`porovnejRadu` nebo `posledni` v DB < trezor).
- **Z se mění jen přes volbu:** `upravPokladnu` Z nemá; `ulozitPokladnu` zakazuje Z15b; pojistkou jsou triggery `pokladna_z_audit` a `pokladna_z_audit_insert`.
- **Pořadí v transakci:** `CISLO_PROPADLO` → audit vyřešení → `zmenitZarizeni` → `novaInstalace`. Všechny kroky se stejným `ted`, takže triggery auditu projdou (oponent ověřil v 2. kole).
- **Zrušení volajícího:**
  - commit i zápis značky proběhnou (`NonCancellable`), ztratí se jen výsledek;
  - když selže sám zápis značky, prodej stojí na `CEKA_BLOKUJE` do dalšího `zkusZapsatZnacku`/`opakujKrok7` (fail-closed).

### 6.4 `id_pokl` [P4]

- Výchozí podle [P4]: doporučeno `MOBIL-` + 4 znaky z `[A-HJ-NP-Z2-9]` (bez 0/O, 1/I, kontrolor).
- **Klon:**
  - „originál prodává dál = ano“ → nové `id_pokl` ≠ dosavadní, **nikdy odvozené ze Z** (ke N3);
  - „ne“ → beze změny + upozornění UI.
- `upravPokladnu` mění `id_pokl` s auditem `ZMENA_POKLADNY("pole=id_pokl")`. Převzetí `id_pokl` náhradním zařízením je přípustné (PP str. 8 př. 2).

### 6.5 První konfigurace (`zalozPokladnu`) a úprava

1. Pokladna existuje, nebo PRODUKCE s `volba == null` → `Nepovoleno` (bezpecak N4). Token: `r ===`, generace, rok.
2. PRODUKCE: `CEKA_BLOKUJE` bez rozhodnutí → nejdřív `zkusZapsatZnacku()`; neúspěch → `ZnackaNezapsana`.
3. Rozhodnutí ≠ `null` jen `NOVA_DB`, jinak `Neaktualni`.
4. Validace `UdajePokladny`:
   - formát EIČ, `id_jednotky`, `id_pokl` (STRING20) a mezní doba jsou tvrdé;
   - **kontrolní součet EIČ** (mod 11) a poslední cifra `id_jednotky` 1–4 jsou jen varování. Bez jejich potvrzení → `VyzadujePotvrzeniUdaju` (kontrolor 3: výjimka RČ 1954–1985, VČP neznáme; FS kontroluje jen strukturu).
5. Transakce:
   - kroky jako v kap. 6.3 (volnaZ, hodiny);
   - audit;
   - `zalozitPokladnu`;
   - při `NOVA_DB` pak `zkusZapsatZnacku()`.
6. **`upravPokladnu`:**
   - mění bez Z;
   - audit `ZMENA_POKLADNY("pole=…")` (jen názvy polí, nikdy hodnoty EIČ).

   **Změna EIČ** [D] (oponent 11, kontrolor N2):
   - Existují-li tržby `CEKA`/`ODMITNUTA` se starým EIČ (`neodeslaneEic`), vrátí se `VyzadujePotvrzeniUdaju({EIC_NEODESLANE_TRZBY}, neodeslanych = n)`. UI ukáže počet a vysvětlení a po potvrzení se změna provede.
   - **Proč nezakazovat:** neshoda EIČ v Datech s certifikátem je jen propustná kontrola K5 (varování 1). Metodika výslovně počítá se zpožděně odesílanými tržbami z doby platnosti starého EIČ (`03` 1.3 `eic_popl`, PP str. 6). Neměnná Data tedy projdou i s novým certifikátem.
   - Zákaz by navíc blokoval nápravu po chybě 6 (`ODMITNUTA`, blokace `EIC`) a opravu překlepu při offline frontě.
   - v1 tvrzení „Data by po výměně certifikátu nešla odeslat“ bylo chybné.

### 6.6 Vyčerpání Z (O15) [P5]

`volnaZ` prázdné → `ZVycerpano`, prodej stojí. Úniková cesta podle [P5].

---

## 7. Propadlá čísla

- **Mezera** vzniká jen `PROPADLO` u QR čísla. Invariant: pro každou řadu `count(cislo_dokladu) = posledni` (vynucuje `cislo_z_rady` + `rada_po_jedne` v transakci).
- **Důvody** [D]:
  - `ZRUSENO` = rezervace tohoto běhu;
  - `NEDOKONCENO` = rezervace z minulého běhu, nebo propadnutí při novém Z (klon, restart);
  - `OBNOVA_ZALOHY` = fáze 4.
- **Evidence:** `cislo_dokladu` (časy, důvod) + `rezervace_qr` (částky; nemaže se) + audit `CISLO_PROPADLO`. Popis zboží se nezachovává (D3); pro prokázání mezery stačí.
- **Dotaz:** `propadlaCisla(od, doExkl)`.
- **Export a přehled řad:** fáze 4. Dotaz FS č. 3 (`16` 15) trvá.

---

## 8. Audit

**Formát `detail`:**

- `klic=hodnota` oddělené `;`, ASCII, ≤ 200 znaků;
- skládá ho jen `AuditProdeje` z enumů, čísel a zvalidovaného `porad` (bezpecak N4);
- nikdy EIČ, IČO, IBAN, instalace, značka, alias, Data.

| Typ | Detail | Kdy | Rate-limit |
|---|---|---|---|
| `NEVEROHODNY_CAS` | `duvod=<D>;ted=<t>;mez=<m>` | odmítnutí | 10 min / důvod |
| `NEVEROHODNY_CAS` | `potvrzeno;duvod=<D>;ted=<t>;idT=<n>;idC=<n>` | potvrzení (4.5) | – |
| `ODCHYLKA_CASU` | `zdroj=TREZOR;rok=<r>` | odlehlý rok | 24 h / rok |
| `RESTART_RADY` | `zjisteno;rok=<r>;z=<z>;vDb=<n>;vTrezoru=<m>` | (b), T2a | jednou |
| `CISLO_PROPADLO` | `porad=<p>;duvod=<d>` | T2b, nové Z | – |
| `ROZHODNUTI_ZARIZENI` / `KLON_INSTALACE` / `RESTART_RADY` | `situace=<16hex>;duvod=<D>;volba=NOVE_Z;z=<a>-><b>[;puvodniProdava=…][;idPokl=…][;neuplna=1][;rucne=…][;posledni=…][;rokOdl=…]` | vyřešení | – |
| `ZMENA_POKLADNY` | `prvni;z=-><b>;drivePouzivano=…` / `zmena;z=<a>-><b>…` / `pole=<…>` | konfigurace | – |
| `TREZOR_NEDOSTUPNY` | `op=STAVY;kod=<k>` / `op=ZAPIS_RADY;kod=<k>` | načtení / zápis stavu řady | 24 h |

Běžný prodej a storno audit nepíší. Detail změny Z vždy obsahuje `;z=<a>-><b>` (trigger `pokladna_z_audit`).

**Doplnění 5b (kap. 0.9):**

| Typ | Detail | Kdy |
|---|---|---|
| `QR_PO_RESTARTU` | `zaplaceno;porad=<P>` / `porad=<nové>;puvodni=<P>` / `odmitnuto;puvodni=<P>` | stisk Zaplaceno s `RestartRady` (Q3, Q7), zaevidování (Q1), odmítnutí (Q4); trigger `qr_po_restartu` |
| `CISLO_PROPADLO` | `porad=<p>;duvod=NEDOKONCENO;restart=1` | propadnutí při volbě Z po `RESTART_RADY` (hned před auditem vyřešení) |
| `ZMENA_POKLADNY` | `konce;rady=<RRZNNNNNNN>,…[;neuplna=1]` (nejvýš 16 čísel na záznam, jinak víc záznamů) | Q8: snímek konců starých řad u `NOVA_DB` a onboardingu, před auditem vyřešení |
| `KLON_INSTALACE` | `spotrebovano;instalace` | trigger `db_info_instalace_spotreba` po změně instalace (Q2) |

Zdroj `;konec=` v auditu nového Z podle situace (Q8 A, `26` D6):

- **nastavení (`ZMENA_POKLADNY zmena;…`):** vlastní DB – poslední číslo starého Z;
- **`RESTART_RADY`:** max(vlastní DB, `vTrezoru` z rozdílů rozhodnutí);
- **klon (`KLON_INSTALACE`):** konec řady **na tomto zařízení** (vlastní DB), ne konec Z – originál mohl prodávat dál;
- **`NOVA_DB` a onboarding:** `;konec=` se nepíše (vlastní evidence je prázdná); místo něj nový snímek `konce;rady=…` ze všech čitelných zdrojů.

---

## 9. Prostředí (R1, R8, R22)

| | PG `PLNY` (debug; zkušební proces release, `45`) | PG `JEN_OVERENI` (zrušeno, `45`) | PRODUKCE |
|---|---|---|---|
| Z | 0 | 0, jen konfigurace | 1–9 jen přes volbu |
| `ProdejService` | plně | vše `JenOvereni` (pojistky v triggerech) | plně |
| `overZarizeniProProdej` | nic | – | rozhodnutí, značka, K5, `TREZOR_BEZ_PODPORY` |
| kontrola hodin | pravidla 1–5 bez trezoru | – | vše |
| trezor | ne | ne | čte a zapisuje |
| odeslání | PR 6 | O12 | PR 6; do fáze 5 `PROSTREDI_NEPOVOLENO` (B-2) |

---

## 10. Souběh

- **Zápisy:** sériově na `zapis.dispatcher` v `zapisovaTransakce`, uvnitř `NonCancellable` a `brana.operace`. Pojistky v DB: unikátní indexy a triggery řady.
- **Bez TOCTOU:** `overZarizeniProProdej` běží uvnitř transakce; `_rozhodnuti` a `krok7` se mění jen na dispečeru [MERGE].
- **Pořadí zámků:** zámek záznamu → dispečer. Prodej bere jen dispečer, trezor čte předem.
- **`zvolZ` × prodej:** obojí na dispečeru. `generaceVolby` a rok tokenu zneplatní starou volbu.
- **`BranaDb.operace`** (oponent 9, `22` 15):
  - počítadlo rozběhnutých operací: zápisy, čtení `otevrenaRezervace`, `propadlaCisla`, `pokladna` (všechna přes dispečer a `brana.hlidej`, bezpecak N6), `hlasPoskozeni`;
  - `zavri()`: brána zavřít → počkat, až počítadlo klesne na 0 (limit 5 s) → kontrola na pozadí → `stavRady.dokonci()` → driver;
  - `hlasPoskozeni` spouští zavření asynchronně ve scope registru, takže na sebe nečeká;
  - Flow dotazy z PR 6 pojedou přes stejné počítadlo.
- **`nactiVolbuZ`** čte pod zámkem záznamu; `zavri` bere týž zámek (`24` 14).
- **Stav trezoru v paměti** se mění jen na dispečeru; `rezervaceTohotoBehu` je neměnný snímek v `AtomicReference`.

---

## 11. Testy

Testy jsou v `commonTest` (JVM, iOS simulátor, Android). Fake: hodiny, trezor (`podpora`, `stavyVysledek`, `casFs`), háček PR 6, `DataTrzby` (injekce).

**Invariant `InvariantRady`** po každém testu prodeje:

- `count = posledni`;
- nejvýš jedno `REZERVOVANO`;
- tržba ↔ číslo (účel, čas, částky);
- `data_xml` = sloupce.

| Třída | Ověřuje |
|---|---|
| `PrideleniCislaTest` | formát = CHECK `printf`; souvislost; přechod roku (CET, CEST); Z 0 / 1–9; `RadaVycerpana`; `cislo_z_rady`, `rada_po_jedne` (dvojí zvýšení → ABORT) |
| `PrideleniTrezorTest` **[MERGE]** | (b) odmítne, žádné číslo ani prázdná řada, audit, `RESTART_RADY`; **po potlačení `CIZI_ZNACKA`** a **po `potvrdPuvodniTelefon`**; **T2a:** rezervace ze starší kopie (DB 5, trezor 10) → `RestartRady` na obou cestách (oponent 3); jiný rok/Z nevadí; `Nedostupny` → projde + audit; K5 po 4 záznamech `op=STAVY` / 96 h **i se střídajícími se kódy** → `TREZOR_DLOUHODOBE`; trvale selhávající `ZAPIS_RADY` → trvalé upozornění (N-2.3); **`podpora = false` v PRODUKCI → `TREZOR_BEZ_PODPORY` na všech prodejních cestách** (bezpecak V2); PG bez čtení a zápisu |
| `StavRadyZapisTest` | zápis jen PRODUKCE, rok = `rok(ted)`; selhání neruší, audit; sloučení; `zavri` počká; `nactiJednou` single-flight (2 souběžné prodeje → 1 čtení) |
| `TransakceNonCancellableTest` (oponent 1) | zrušení volající korutiny během transakce → tržba existuje, `poCommitu` proběhl; výjimka z háčku i ze `stavRady.poCommitu` → `Ok`; `posledniTrzba()` po zrušení vrátí vzniklou tržbu; `zvolZ` zrušené po commitu → značka zapsána |
| `OverZarizeniProdejTest` **[MERGE]** | všechny prodejní cesty při rozhodnutí, `CEKA_BLOKUJE`, K5 → `ZarizeniNeovereno`, SHA-256 evidence beze změny; Zrušit projde; PG neblokuje; souběh na dispečeru |
| `KontrolaHodinTest` (čistá) | tabulka 4.2 a pořadí; **pauza > 1 rok → prodej projde** (kontrolor 1); ověřený `dat_prij` ±600 s [zúženo v PR 6, `28` kap. 13], budoucí neověřený ignorován (oponent 5); R ze tří zdrojů, osamělý rok; `OVERIT_DATUM` jen PRODUKCE, prázdná evidence, bez ověření |
| `KontrolaHodinDbTest` | audit commitnutý, rate-limit; `potvrdCasTelefonu`: token jiného důvodu nebo starší než 10 min → odmítnuto; **po potvrzení prodej v T, hodiny na T − 1 h → `PRED_POSLEDNIM_ZAZNAMEM`** (bezpecak V1); po Novém roce vrácení o rok → `ROK_PRED_POTVRZENYM`; `rokOdl` z auditu po restartu; `zvolZ` s rokem pod odloženými → `NeverohodnyCas`; `JEN_OVERENI` → `JenOvereni` |
| `ProdejHotoveTest` | Data bajtově, `dat_trzby`, rozpad; validace (přetečení, Unicode Cf, součet); `Zaokrouhleni` deterministicky (81,60 → 82,00; 81,50 → 82,00; 81,49 → 81,00; v QR odmítnuto), `Spropitne`; `NeplatnaData` přes injekci `DataTrzby` → číslo nespotřebováno (oponent 24); `PredMinimalnimDatem`; háček jednou |
| `QrRezervaceTest` | N3; `RezervaceExistuje`; Zaplaceno (položky, spropitné, `DokoncenoPozde`), Zrušit; `trzba_shoda_cisla`: jiný čas nebo částka → ABORT, **jiné číslo se stejným časem → ABORT** (kontrolor N4 a); při [P8 A] druhá tržba k číslu trigger nespouští (test s dočasně odstraněným `trzba_porad_cis` v testovací DB) |
| `RezervacePoPaduTest`, `RezervaceKlonTest` | `NedokoncenaQr` jen z minulých běhů (i přes `otevri` z registru); klon ano/ne; restart → propadne |
| `StornoTest` | záporná, vazba, účel `STORNO`, aktuální `id_pokl`, rozpad podle způsobu, zbytek, storno storna, přes rok, [P3]; **storno prodeje se spropitným** (zbytek včetně spropitného, nad zbytek → `PREVYSUJE_ZBYTEK`; oponent N7); **zaokrouhlení storna** `−24,40` → `−24,00` jen `HOTOVE` (kontrolor N5) |
| `PropadlaCislaTest` | dotaz, invariant mezer |
| `VolbaZZapisTest` **[MERGE 5b]** | `r !==`, generace, rok tokenu → `Neaktualni`; `volnaZ` v transakci; neúplná; klon → nová instalace, audit před změnou; `CIZI_ZNACKA` s novou instalací; značka po commitu; **`zavri()` mezi commitem a zápisem značky → `Zmeneno`, značka nové instalace v trezoru** (oponent 7); `IdPoklMusiBytNove`; `RESTART_RADY` bez `CEKA_BLOKUJE`; `ZVycerpano`; `navrhZ` seedovaně |
| `ZJenPresVolbuTest` | každá cesta s auditem; **UPDATE Z nebo instalace bez auditu → ABORT** (bezpecak S4); **INSERT pokladny bez auditu → ABORT**, s `prvni;z=->b` projde i v PG (N-2.2); **druhé `novaInstalace` po dřívějším vyřešení klonu → ABORT** (N-2.1); bez `db_info` vyhraje deterministicky hláška fail-closed (oponent N2); `upravPokladnu` Z nemění |
| `PrvniKonfiguraceTest` | `CEKA_BLOKUJE` → zápis značky napřed; `NOVA_DB` (ř. 3, 4); **`NOVA_DB` s nakonfigurovanou pokladnou a selhanou značkou → potvrzení stávajícího Z** (oponent 8); **(a) odložená DB čitelná se stejným Z v aktuálním roce → `ZNeniVolne`; (c) odložená DB nečitelná → stávající Z se nenabídne; (b) evidence neprázdná → `DB_POKLADNA` tvrdě** (kontrolor N3); `drivePouzivano` povinné; EIČ `CZ683555118`, `CZ8551015704`, `CZ00000019` a výjimka RČ → varování s potvrzením (kontrolor 3); změna EIČ s `CEKA`/`ODMITNUTA` → `VyzadujePotvrzeniUdaju(EIC_NEODESLANE_TRZBY, n)`, po potvrzení provedeno (kontrolor N2) |
| `ProdejSoubehTest` | 100 korutin → jedinečná souvislá čísla; prodej × `zavri` (počítadlo, čtení i zápis); CORRUPT → `DbNedostupna`; `zavri` během `nactiVolbuZ`; `hlasPoskozeni` během `zavri` |
| `AuditProdejeTest`, `VypisyProdejTest` | formát detailů (regex, `;z=` u změny Z); `toString` a log bez EIČ, instalace, značky, Dat, `e.message` |
| `SchemaPr5Test` | 9 triggerů (fail-closed bez `db_info`), 2 indexy (plán dotazů používá index), zlatý seznam, `1.db`, `rowid` `cislo_dokladu` monotónní |
| `DataTrzbyTest` + `KontrolaDatTest` (`eet`, P6 A) | `kontrolaDat` diferenciálně = `priprav`; vrací jen jména atributů; limit 512 B |
| `kontrola-sql.sh --samotest` | Z14c, Z15, Z15b, Z15c, Z15d, Z16 včetně vzorků obejití (`"UPDATE " + "ciselna_rada"`, `driver.execute` mimo `db/`) |
| `ZarizeniTrezorKontrakt` (úprava 2c) | pořadí vyklízení kap. 2.2 (minulé, budoucí nejvzdálenější, rok − 1; rok položky nikdy); `FakeTrezor` upraven |
| `MereniProdejeTest` (opt-in) | Android 12, iPhone; vzorek s tržbami `POTVRZENA` a pokusy `PRIJATO` (oponent 6); scénář „potvrzení času před rokem“ (oponent N5). **Stav PR 7a (15. 12. 2026): zatím jen kostra** (první prodej se skutečným trezorem, p50/p95/max na prázdné PRODUKČNÍ DB); roční a pětiletý vzorek a „potvrzení času před rokem“ zbývají – otevřená položka |

Na zařízení: `:core:connectedAndroidDeviceTest` (API 31, 35), iOS simulátor. Při P6 A `:eet:jvmTest --rerun` včetně `GoldenTest`, `SignatureJvmTest` a `verify_template.py` (kontrolor 9).

---

## 12. Commity, rozsah, agenti

**PR 5a `feat/core-prodej`** ([P7 A]):

| # | Commit |
|---|---|
| 1 | `feat(eet): kontrola Dat bez podpisu` (P6 A; `kontrolaDat` vyčleněná z `kontrolaVstupu`, `priprav` ji volá, KDoc) |
| 2 | `feat(core): schéma PR 5 – triggery, indexy, labely` (`1.db`, úprava hlášek testů 2) |
| 3 | `feat(core): počítadlo operací BranaDb` |
| 4 | `feat(core): číselná řada, stav řady v trezoru a kontrola hodin` |
| 5 | `feat(core): ProdejService – hotově, QR, storno` |
| 6 | `chore(ci): kontrola přidělení čísla, SQL a transakcí` |

**PR 5b `feat/core-volba-z`:**

| # | Commit |
|---|---|
| 1 | `feat(core): volba Z bez rozhodnutí a ruční vyloučení` |
| 2 | `feat(core): nové Z a konfigurace pokladny` |

**Odhad:** 5a ≈ 1 100–1 400 řádků kódu + 1 800–2 300 testů; 5b ≈ 550–750 + 1 000–1 300.

**Agenti:** plný postup; `bezpecak` povinný; `kontrolor-eet`; `oponent`; `tester` opus na [MERGE] a souběh.

---

## 13. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Hodiny napřed + prodej → prodej stojí | [P2] |
| R2 | Hodiny vrácené o rok po ztrátě DB → chybné `dat_trzby` | [P1 A]; `rokOdl`; Android po odinstalaci jen pravidlo 6 |
| R3 | Trezor pozadu | `16` 6.2 přijato; audit; `dokonci` |
| R4 | Data, která `priprav` odmítne | [P6 A]; `DataTrzbyTest` |
| R5 | Obálka > 12 000 B | PR 4 (Data 512 B) |
| R6 | Změna serializace `EetXml` | invariant `20` 8 |
| R7 | Rezervace zaplacená na originálu i klonu; Zrušit na klonu před vyřešením → evidence propadlých se liší od originálu | `24` 14; přijato (obsluha volí) |
| R8 | Stejné `id_pokl` na dvou zařízeních | [P4 A] |
| R9 | U8 insider: potvrzení času, storno | P2 A s tokenem a snímkem, PR 6 kontrola po `PRIJATO`, audit; `16` 11 (U8) |
| R10 | Latence prodeje | indexy, `MereniProdejeTest` |
| R11 | Tržby bez PR 6 neodejdou; produkční do fáze 5 neodejdou (B-2) | podmínka vydání (kap. 0.3); brána `22` 15 |
| R12 | `ZdrojZ.OBSLUHA` kopírované s DB | fail-closed, přijato |
| R13 | `cislo_z_rady`, `rada_po_jedne`, `trzba_shoda_cisla` a triggery auditu komplikují obnovu a nápravu R17 (a) | fáze 4 přehrává po jednom s auditem (kap. 17); R17 (a) podle P8 |
| R14 | Tržby s hodinami napřed mají `dat_trzby` v budoucnosti → upozornění 24/48 h pozdě (kontrolor 7) | PR 6: tržby s `dat_trzby > teď` počítat jako nejstarší (kap. 17) |
| R15 | Trvale vadná hodnota (`casFs`, rok v odložené DB) blokuje pravidly 4/5 bez potvrzení | PR 7 cesta opravy vadné položky s auditem; podpora (kontrolor 4) |
| R16 | Trezor hlásí podporu, ale stavy trvale vrací `Chybi` (vadná implementace) → (b) neúčinná, nejde odlišit od nového zařízení (bezpecak N-2.3) | kontraktní test PR 7 na zařízení (zápis → čtení) |
| R16b | Změna EIČ při neodeslaných tržbách → tržby se starým EIČ odejdou s varováním 1 | metodika to připouští (`03` 1.3); potvrzení s počtem (kap. 6.5) |
| R17 | Pozdní evidence QR zaplacené před restartem řady (Q1, Q3): tržba vzniká až po volbě Z, první pokus tedy neproběhl při uskutečnění (§ 16 odst. 1) a § 20 (48 h při výpadku spojení) se nepoužije (kontrolor-eet N1, review 5b) | `dat_trzby` = čas stisku (skutečné uskutečnění); UI fáze 4 vede obsluhu po `RestartRady` k volbě Z a zaevidování **bezodkladně** (kap. 17) |
| R18 | **Přijaté riziko (autor 14. 12. 2026, Q7 A):** dvojí evidence u staré kopie DB – rezervace mohla být zaplacena a zaevidována ve ztraceném novějším stavu DB (proto restart řady); zaevidování pod novým číslem by tutéž platbu evidovalo podruhé. `dat_trzby` je navíc čas stisku v této kopii (teď), ne skutečné dřívější zaplacení (§ 16 odst. 2; kontrolor N2) | UI varování fáze 4 před zaevidováním s `pridelen` („pokud jste platbu zaevidovali v jiné kopii nebo na jiném zařízení, nepokračujte“); náprava stornem |

---

## 14. Otázky pro autora

**Rozhodnuto 14. 12. 2026: P1–P8 = A (kap. 0.7).**

**P1 – Čím chránit prodej před hodinami vrácenými o rok po ztrátě databáze?**

Kontext:

- Po poškození DB nebo přeinstalaci s hodinami o rok pozadu nová DB nemá s čím porovnat.
- Čísla účtenek nekolidují, ale tržby mají v EET chybné datum, které už nejde změnit.
- FS hlásí varování 5 až při posunu o více než 2 roky do minulosti (`03` 1.3), o rok zpět tedy neoznačí nic.

Varianty:

- **A (doporučeno):** dvě opatření najednou:
  - v trezoru telefonu držet nejvyšší čas potvrzený serverem FS (zapíše se jen při shodě s hodinami do 10 min, PR 6/7);
  - u nové produkční DB bez takového času si první prodej nechá obsluhou potvrdit dnešní datum (PR 5).

  Kryje poškození DB, přeinstalaci na iPhonu i odinstalaci na Androidu. Rozšíří rozhraní trezoru. Při trvalé odchylce hodin nad 10 min se čas FS nezapíše a zůstane jen potvrzení data.
- B: čas FS v souboru vedle DB + potvrzení data. Bez změny trezoru, nepřežije přeinstalaci.
- C: jen potvrzení data u nové DB (+ `dat_prij` ve vlastní DB). Nejjednodušší, spoléhá na pozornost obsluhy.
- D: čas ze sítě (NTP, Android network time). Nefunguje offline, na iPhonu chybí, podvrhnutelné.

**P2 – Jak odblokovat prodej, když hodiny byly napřed a mezitím se prodávalo?**

Kontext:

- Kontrola odmítne prodej s časem dřívějším než poslední tržba (o víc než 5 min) nebo v roce před rokem, ve kterém se už prodávalo.
- Po jediné tržbě s hodinami omylem napřed by prodej stál, dokud reálný čas nedožene ten okamžik.

Varianty:

- **A (doporučeno):** obsluha za PINem potvrdí, že čas telefonu je správný.
  - Aplikace ukáže čas posledního záznamu a obsluha opíše dnešní datum.
  - Potvrzení se v databázi znovu ověří, platí 10 min a zapíše se do auditu.
  - Vyloučí se jen záznamy vzniklé před potvrzením. Pozdější vrácení hodin se chytí znovu.
  - První odpověď FS po potvrzení porovná čas a nesoulad trvale ohlásí.
  - **Riziko:** majitel nebo obsluha může potvrdit hodiny, které jsou skutečně pozadu, a nevratně zpětně datovat tržby. Odhalí se to jen zpětně: první odpověď FS (PR 6) a audit. Upozornil na to `bezpecak`.
- B: odblokovat jen automaticky podle ověřeného času FS (odpověď na odeslání čekající tržby nebo na ověřovací zprávu, PR 6). Bezpečnější, ale bez sítě prodej stojí.
- C: žádná úniková cesta, jen podpora.

**P3 – Smí jít stornovat tržbu, kterou FS odmítl?**

Kontext:

- Storno se eviduje jako samostatná záporná tržba bez vazby na původní.
- Evidovat se musí vrácení **evidované** tržby (`03` 2.3).
- Odmítnutá tržba zůstává k evidenci a obvykle se opraví a pošle znovu (R17).

Varianty:

- **A (doporučeno):** povolit, v UI varovat a vést k nápravě původní tržby.
  - Storno zaeviduje skutečné vrácení peněz a odešle se hned jako každá tržba (§ 8, § 16).
  - **Riziko:** přiznaná tržba se sníží pod skutečnost jen tehdy, když původní tržba zůstane nenapravená. Náprava podle R17 je ale povinná tak jako tak.
- B: zakázat, dokud původní tržba není přijata nebo nečeká. Při pozdějším přijetí originálu zůstane vrácení peněz neevidované.
- ~~C: storno odeslat až po přijetí původní tržby.~~ **V rozporu s § 16 a § 8, nedoporučeno** (kontrolor, 2. kolo N1). Zadržené storno nemá první pokus při uskutečnění a nekryje ho § 20 (48 h).

**P4 – Jaké výchozí označení pokladny (`id_pokl`) nabízet?** Dvě zařízení se stejným `id_pokl` v provozovně jsou typická chyba.

- **A (doporučeno):** `MOBIL-` + 4 náhodné znaky bez záměnných (0/O, 1/I), lze přepsat.
- B: `MOBIL1`.
- C: `MOBIL{Z}`.

**P5 – Co dělat, když dojdou čísla zařízení (9 Z za rok)?**

- **A (doporučeno):** v1 bez únikové cesty: srozumitelná hláška, prodej stojí, podpora. Prakticky nenastane.
- B: ruční zadání Z přes vyloučení s potvrzením a auditem. Hrozí duplicitní čísla.
- C: rozšířit formát čísla. Mění R8 a `CLAUDE.md`.

**P6 – Kde ověřit Data tržby při vzniku?** Data se uloží jednou. Když je odesílání odmítne, tržba skončí v systémové blokaci.

- **A (doporučeno):** veřejná `EetPriprava.kontrolaDat` v `eet`.
  - Vznikne vyčleněním datové části dnešní kontroly: povolené atributy, XSD, zpětná kanonická shoda.
  - `priprav` ji volá; vrací jen jména atributů; upraví se KDoc.
  - Testy `GoldenTest`, `SignatureJvmTest`, `verify_template.py`.
- B: kontrola v `core` přes `EetValidation`. Bez změny `eet`, ale dvě kopie pravidel.

**P7 – Rozdělit PR 5?** Rozsah je odhadem ~1 650–2 150 řádků kódu a 2 800–3 600 řádků testů.

- **A (doporučeno):** 5a prodej, 5b volba Z a konfigurace.
- B: jeden PR.

**P8 – Má pojistka v DB „čas a částka tržby = čas a částka jejího čísla“ platit i pro budoucí opravu odmítnuté tržby stejným číslem?**

Kontext:

- Nový trigger `trzba_shoda_cisla` zabrání chybě programu, která by tržbě dala jiný čas nebo jinou částku QR, než má její číslo dokladu.
- Doporučená (zatím neschválená, autor rozhodne před zmrazením v1) náprava odmítnutých tržeb R17 (a) („stejné `porad_cis` s opravenými Daty“, po odpovědi FS) ale potřebuje opravit právě chybné `dat_trzby` (typicky po špatných hodinách), a to trigger zakazuje.

Varianty:

- **A (doporučeno):** trigger hlídá jen první tržbu k číslu (`WHEN NOT EXISTS (SELECT 1 FROM trzba WHERE porad_cis = new.porad_cis)`). Opravná tržba podle R17 (a), bude-li schválena, projde a běžný provoz je chráněný stejně.
- B: trigger hlídá vždy; až se R17 (a) bude implementovat, vymění se v `.sqm` (`DROP TRIGGER` se záznamem výjimky Z11).
- C: trigger vypustit a hlídat jen v aplikaci.

---

## 15. Sledování požadavků

### 15.1 `24` kap. 14 – řádky „PR 5“

| # | Požadavek | Kap. | Test | Stav |
|---|---|---|---|---|
| 1 | jediné místo přidělení + `overZarizeniProProdej()` v `zapis {}`; totéž `zaplacenoQr`; statická kontrola; fronta běží | 3.2, 3.3, 5.3, 2.6 | `OverZarizeniProdejTest`, samotest Z15 | **[MERGE]** |
| 2 | rezervace z klonu: ano → propadne, ne → smí dokončit | 5.4, 6.3 | `RezervaceKlonTest` | řešeno |
| 3 | `prideleni` odmítne `n ≤ posledni` v trezoru | 3.3 (+ T2a) | `PrideleniTrezorTest` | **[MERGE]** |
| 4 | potvrzený rok R; osamělý rok → `ODCHYLKA_CASU` | 4.2, 4.3 | `KontrolaHodinTest` | řešeno |
| 5 | doplňkový zdroj | 4.4, P1 | `KontrolaHodinTest` | **čeká P1** |
| 6 | nové Z: jedna transakce, nová instalace, situace, `volnaZ`, `r`, značka potom | 6.3 | `VolbaZZapisTest` | řešeno (5b) |
| 7 | Z v PRODUKCI jen přes volbu (onboarding, nastavení, obnova) | 6.3, 2.5 (`pokladna_z_audit`), 2.6 | `ZJenPresVolbuTest` | řešeno (5b); **cesta „obnova“ = fáze 4** (oponent 25) |
| 8 | K5 → blokace, fronta běží; kódy PR 7 | 3.4 | `PrideleniTrezorTest` | řešeno, rozšířeno na běh (S3) |
| 9 | „Prodává se na původním dál?“, `id_pokl`, O2 | 6.4, P4 | `VolbaZZapisTest` | core řešeno; text UI fáze 4 |
| 10 | dialog klonu: opravy na jednom zařízení, neodeslané tržby | 0.3 | – | **UI fáze 4**; core dodá `duvod`, počty `StavFronty` (PR 6) |
| 11 | `NOVA_DB` = krok onboardingu; ř. 7/8 nejdřív značka | 6.1, 6.5 | `PrvniKonfiguraceTest` | řešeno (5b) |
| 12 | neúplná volba + povinná otázka onboardingu | 6.2; **`OdpovediOnboardingu.drivePouzivano` v API** | `PrvniKonfiguraceTest` | řešeno (5b) |
| 13 | vyčerpání Z | 6.6, P5 | `VolbaZZapisTest` | úniková cesta čeká P5 |
| 14 | `ulozStavRady` po commitu, jen PRODUKCE, rok ≤ `rok(ted)` | 3.4 | `StavRadyZapisTest` | řešeno |
| 15 | `BranaDb` počítá i `nactiVolbuZ` | 10 | `ProdejSoubehTest` | řešeno (zámek + počítadlo) |
| 16 | volba Z i bez rozhodnutí | 6.1 | `PrvniKonfiguraceTest` | [D] bez rozhodnutí |
| 17 | (3) i po potlačení `CIZI_ZNACKA` a `potvrdPuvodniTelefon` | 3.3 | `PrideleniTrezorTest` | **[MERGE]** |
| 18 | `r` a `volnaZ` znovu v transakci | 6.3 | `VolbaZZapisTest` | **[MERGE] 5b** |
| 19 | Z náhodně; `id_pokl` ne ze Z | 2.1, 6.4 | `VolbaZZapisTest` | řešeno |

### 15.2 `22` kap. 15 – řádky „PR 5“

| Požadavek | Řešení |
|---|---|
| prodej odmítnut v `zapis {}`, fronta běží | 15.1 ř. 1 |
| nové Z [Q5], `id_pokl` [Q6], audit se `situace` | 6.3, 6.4 |
| `RESTART_RADY` jen aktuální rok | hotovo v 2c; přidělení podle roku čísla |
| `NedokoncenaQr`: `pridelen`, přepočet | 5.3, 5.4 |
| dialog klonu: neodeslané tržby | UI fáze 4 |
| `BranaDb` počítá operace včetně čtení, `zavri` počká | **v PR 5** (kap. 10) |
| počítadlo kryje `hlasPoskozeni` | **v PR 5** (kap. 10) |
| `PoskozeniNepotvrzeno(true)` → nabídka odložení (PR 5/7) | PR 7: potřebuje API odložení pod zámkem a UI, s prodejem nesouvisí (`22` 15 připouští PR 7) |

---

## 16. Vypořádání review

### 16.1 1. kolo (v1 → v2)

Verdikty:

- `kontrolor-eet`: soulad s výhradami, 1× BLOKUJE;
- `bezpecak`: přijatelný po V1, V2;
- `oponent`: opravit 1–3.

Tvrzení v P1 o hranici varování 5 jsem ověřil v `03` 1.3: „více než 2 roky do minulosti → varování 5 (K12)“. Platí.

| Nález | Řešení | Kap. |
|---|---|---|
| ke 1 [BLOKUJE], op 2, bz S2 (ř. 4) – `ROK_ZA_CASEM_FS` | vypuštěno, hodiny napřed přes varování FS 4 (PR 6/8) [ODCHYLKA] | 4.2, 17 |
| op 1 – zrušení, výjimka po commitu | `NonCancellable`, `poCommitu` v `runCatching`, vždy `Ok`; požadavek fáze 4 na scope UI | 3.2 |
| op 3 – T2a bez (b) | `overRezervaciProtiTrezoru` | 3.3, 5.3 |
| bz V1, op 4 – vylučování podle času | snímek `idT`/`idC`, dotazy `…Po`/`…Do`, přepočet v transakci | 4.5, 2.4 |
| bz V2 – (b) tiše vypnutelné | `TREZOR_BEZ_PODPORY` fail-closed; PR 7 zákaz produkční DB bez trezoru | 3.4, 17 |
| bz S1 – potvrzení naslepo | token, okno 10 min, PR 6 kontrola po `PRIJATO`, U8; P2 s variantou B | 4.5, 14 |
| op 5, bz S2 (ř. 5) – `dat_prij` bez filtru | `datPrijOvereny` (±600 s) [zúženo v PR 6: 300 s + ověřený podpis v PRODUKCI, `28` kap. 13] | 4.1, 2.4 |
| op 6 – výkon dotazů | indexy `cislo_pridelen`, `pokus_prijato`; dotazy bez `OR`; měření s `POTVRZENA` | 2.4, 2.5, 11 |
| op 7 – `zavri` po commitu `zvolZ` | značka přímo přes trezor, vždy `Zmeneno` | 6.3 |
| op 8 – `NOVA_DB` s nakonfigurovanou pokladnou | potvrzení stávajícího Z bez `DB_POKLADNA` [ODCHYLKA `24` 5.2] | 6.1 |
| op 9 – odklad počítadla | zapracováno do PR 5 | 10, 15.2 |
| op 10 – `drivePouzivano` | povinné v API | 2.1, 6.2 |
| op 11 – změna EIČ | technické omezení: jen bez neodeslaných tržeb se starým EIČ [D] | 6.5 |
| ke 2 – zaokrouhlení, spropitné | `Doplnek`, syntetická položka, Data = přijatá částka | 5.1 |
| ke 3 – mod 11 | varování s potvrzením | 6.5 |
| bz S3 – trvale nečitelné stavy | K5 i v běhu; kontrakt PR 7 nepřepisovat nečitelné | 3.4, 2.2 |
| bz S4 – audit nevynucen | audit před změnou + 2 triggery | 6.3, 2.5 |
| bz S5 – obejití CI | Z15c, Z16 regex, Z14c rozšířeno, rozsah všech `.kt`, zákaz `PokladnaDb` mimo core | 2.6 |
| op 12 | výjimka `SpravaSchematu.kt` | 2.6 |
| op 13, bz N1 | `rada_po_jedne` | 2.5 |
| op 14 | `AtomicReference` snímek | 2.3 |
| op 15 | `auditVolbyOd` čte i `posledni=` | 2.4 |
| op 16 | nové labely s parametry | 2.4 |
| op 17 | P3 přeformulováno, + C | 14 |
| op 18 | riziko v P2 A, UI opíše datum | 4.5, 14 |
| op 19 | P1 A = čas FS + potvrzení data | 4.4, 14 |
| op 20 | `rokOdl` v auditu | 4.3 |
| op 21 | `RESTART_RADY` bez `CEKA_BLOKUJE` | 6.3 |
| op 22 | `Mutex`, audit ve vlastní transakci | 3.4 |
| op 23 | `Interni` obal | 2.3, 3.2 |
| op 24 | injekce `DataTrzby` | 11 |
| op 25 | poznámka „obnova = fáze 4“ | 15.1 |
| bz N2 | `trzba_shoda_cisla` | 2.5 |
| bz N3 | přetečení, Unicode Cf | 5.1 |
| bz N4 | volba `null` v PRODUKCI, rok tokenu, `Nedostupny` = neúplná, audit z enumů | 6.2, 6.5, 8 |
| bz N5 | jména atributů; PR 4 shoda EIČ | 14 P6, 17 |
| bz N6 | čtení přes dispečer a bránu; `JEN_OVERENI`; R7; vyklízení trezoru podle roku (PR 7) [ODCHYLKA `24` 2.2] | 10, 4.5, 13, 2.2 |
| ke 4 | R15, PR 7 | 13 |
| ke 5 | `DokoncenoPozde` | 5.3 |
| ke 6 | `PredMinimalnimDatem` (varování) | 4.2 |
| ke 7 | R14, požadavek PR 6 | 13, 17 |
| ke 8 | limit 512 B | 5.6 |
| ke 9 | P6 A upřesněno | 14 |
| ke 10 | podmínka vydání | 0.3, 17 |
| bz U8 | R9, `16` 11 | 13, 17 |

**Odmítnuto nebo upraveno:**

1. **ke 1 (b), op 2 „jen varování“, bz S2 „ř. 4 jako `ODCHYLKA_CASU`“:** pravidlo je vypuštěné úplně. Varování by po každé sezónní pauze dávalo falešný poplach; hodiny napřed hlásí přesněji FS (varování 4).
2. **op 6 index `trzba(dat_prij)`:** nepotřebný, pravidlo 4 čte ověřený čas z pokusů (index `pokus_prijato`).
3. **op 5 / bz S2 varianta „jen `casFs`“:** nepřijato samostatně. Ověřený `dat_prij` z DB chrání i bez PR 7 a obě hodnoty jsou filtrované.
4. **bz S1 „v PRODUKCI zakázat potvrzení, dokud chybí `casFs`“:** nepřijato. Bez PR 7 a na Androidu po odinstalaci by vznikla trvalá blokace. Přijata slabší kontrola po prvním `PRIJATO` (PR 6) a P2 B jako bezpečnější varianta pro autora.
5. **ke 5 parametr `datTrzby ∈ [pridelen, ted]`:** nepřijato. Zpětné datování je vstup pro U8; přijato varování `DokoncenoPozde`.
6. **ke 6 „odmítnout před minimálním datem“:** jen varování. FS tržbu přijme s varováním 5 a odmítnutí by blokovalo playground testy před 1. 7. 2026.

### 16.2 2. kolo (v2 → v2.1)

Verdikty: `oponent`, `bezpecak` a `kontrolor-eet` – lze předložit autorovi, žádné BLOKUJE ani VYSOKÉ. Další kolo review není (po 2 kolech rozhoduje autor).

| Nález | Řešení | Kap. |
|---|---|---|
| ke N1 – P3 C v rozporu s § 16/§ 8 | C přeškrtnuta a označena „v rozporu, nedoporučeno“; riziko A upřesněno | 14 |
| ke N2 – změna EIČ, chybné odůvodnění | varování `EIC_NEODESLANE_TRZBY` s počtem a potvrzením místo zákazu; odůvodnění podle `03` 1.3 (K5 = varování 1, výjimka pro zpožděně odesílané tržby) | 2.1, 6.5 |
| ke N3 – `NOVA_DB` se stávajícím Z | podmínky (a)–(c) v textu i pseudokódu, testy | 6.1, 6.3, 11 |
| op N1, ke N4 (b) – `trzba_shoda_cisla` × R17 (a) | otázka **P8** (A: jen první tržba k číslu) | 2.5, 14 |
| ke N4 (a) | `c.porad_cis = new.porad_cis` výslovně + negativní test | 2.5, 11 |
| ke N5 – storno se zaokrouhlením | `storno(…, doplnek)` jen `Zaokrouhleni` a `HOTOVE` | 2.1, 5.1, 5.5 |
| op N2 – dotčené testy, deterministická hláška | seznam testů; `EXISTS db_info` v triggerech auditu | 2.5 |
| op N3 – počet triggerů | sjednoceno: 9 + 2 indexy | 0.1, 2.5 |
| op N4 – komentář zrušení, `posledniTrzba`, `zvolZ` po zrušení | komentář opraven; `posledniTrzba()`; značka uvnitř `NonCancellable` | 2.1, 3.2, 6.3 |
| op N5 – `…Po` dotazy | `ORDER BY … DESC LIMIT 1` přes index; scénář měření | 2.4, 11 |
| op N6, bz N-2.3 (vyklízení) | pořadí vyklízení; změna KDoc, `FakeTrezor` a kontraktu v PR 5 | 2.2, 11 |
| op N7 – storno se spropitným | test | 11 |
| bz N-2.1 – instalace bez vazby na čas | `zmenitZarizeni` před `novaInstalace`; trigger `u.cas = pokladna.zmeneno`; test | 2.5, 6.3 |
| bz N-2.2 – INSERT pokladny bez auditu | `pokladna_z_audit_insert`; testy | 2.5, 11 |
| bz N-2.3 – K5 podle detailu, `ZAPIS_RADY` | K5 podle `op=STAVY` bez kódu; `ZAPIS_RADY` → trvalé upozornění; R16 | 3.4, 13 |
| bz N-2.4 – obejití Z15c | Z15d (`driver.execute`/`executeQuery` jen `db/`) | 2.6 |
| bz – `ZAOKROUHLENI` deterministicky | přijato: `Doplnek.Zaokrouhleni` počítá core, jen prodej celé hotově a storno hotově | 2.1, 5.1 |
| bz – poznámka k P2 A (insider) | doplněno do rizika P2 A | 14 |

**Odmítnuto nebo upraveno:**

1. **Zaokrouhlení u kombinované platby:** nepovoleno. Deterministický výpočet pro hotovostní část kombinace by komplikoval kontrolu rozpadu N3 a je okrajový.
2. **ke N2 varianta „zákaz jen při `CEKA`“:** nezvolena. Varování s potvrzením kryje oba případy a neblokuje opravu překlepu při offline frontě.

---

## 17. Dopady na ostatní dokumenty (po schválení, pro dokumentaristu)

| Soubor | Změna |
|---|---|
| `16` 0 | 0.0e „v3.8 (PR 5, `25`)“ |
| `16` 2 | PR 5 → 5a/5b (P7 A) |
| `16` 3.3 | `ProdejService` s `ProdejVysledek`, `KonfiguracePokladny`, `nactiVolbuZ(rucne)`, `zvolZ`, `potvrdCasTelefonu(token)` |
| `16` 3.4 | P1 A `casFs`; smlouva PR 7: nepřepisovat nečitelné úložiště, vyklízení podle roku [ODCHYLKA `24` 2.2], vadná položka bez trvalé blokace |
| `16` 4.3, 4.5 | 9 triggerů, 2 indexy, labely; `ulozitPokladnu` jen testy |
| `16` 5.4 | T1–T3 pořadí; T2a kontrola trezoru; T2b bez kontroly hodin; `NonCancellable` |
| `16` 6.2 | pseudokód → `25` 3–4; **vypustit pravidlo `rok > rok(dat_prij) + 1`**; ověřený `dat_prij`; `MIN_CAS_KODU_S`; potvrzený rok; P1, P2; `TREZOR_BEZ_PODPORY` |
| `16` 6.3, 6.5 | `ZRUSENO`/`NEDOKONCENO`; `NedokoncenaQr` jen z minulých běhů; volba bez rozhodnutí; `NOVA_DB` s prázdnou evidencí bez `DB_POKLADNA` [ODCHYLKA `24` 5.2]; O2 |
| `16` 6.6.2 | obnova přehrává řadu po jednom (`rada_po_jedne`, `cislo_z_rady`, `trzba_shoda_cisla`) a zapisuje audit `OBNOVA_ZALOHY` před změnou instalace |
| `16` 9, 13 | testy → `25` 11; O2, O15 uzavřít podle P4, P5 |
| `16` 12 R17, 15 dotaz 2 | náprava (a) „stejné `porad_cis` s opravenými Daty“ a trigger `trzba_shoda_cisla` podle P8 (A: trigger jen pro první tržbu k číslu; B: výměna triggeru v `.sqm` při implementaci (a)) |
| `24` 2.2, `Platforma.kt` KDoc | pořadí vyklízení trezoru (kap. 2.2) – změní PR 5 [ODCHYLKA] |
| `16` 11 | **útočník U8 insider** (hodiny, UI, PIN); hrozby R1–R15 z `25` 13 |
| `24` 14, `22` 15 | odkazy na `25` 15 |
| `06` 5.1, 5.2, 5.4, 5.8, 6 | zaokrouhlení hotovosti na celé Kč (core) a spropitné; změna EIČ s varováním; Zrušit `ZRUSENO`/`NEDOKONCENO`; storno podle P3; výchozí `id_pokl` (P4); povinná otázka na dřívější používání |
| `06` 11 | čas: vypustit „rok o víc než 1 za posledním `dat_prij`“; doplnit ověřený čas FS, potvrzený rok, potvrzení času/data (P1, P2) |
| `17` 1, 7 | přidělení jen zvýšením řady; kontrola hodin; storno podle P3 |
| `20` 8 | `LIMIT_ZPRAVY_B` pro core nepotřebný; P6 A `kontrolaDat`, KDoc `EetPriprava` |
| `12` fáze 3 | ř. 54 E8 odškrtnout; ř. 55–56 → `25`, 5a/5b; **podmínka „žádný release s PR 5 bez PR 6“**; PR 6: zápis `casFs` (±600 s), kontrola po potvrzení, lhůty 24/48 h pro `dat_trzby > teď`, Flow přes `brana.operace`; PR 7: smlouva trezoru (kap. 2.2), zákaz produkční DB bez trezoru |
| `12` fáze 4 | UI: dialog klonu, potvrzení času za PINem, prodej ve scope nezávislém na obrazovce, export propadlých čísel; zrušení kombinované QR po převzetí hotovosti (kap. 5.3 T2b) |
| fáze 4 (bezpecak 6, review kódu 5a) | snímek `idC = max(rowid)` u potvrzení času (kap. 4.5) předpokládá stabilní `rowid` `cislo_dokladu`: roční mazání s exportem, obnova ze zálohy ani `VACUUM`/`VACUUM INTO` ho nesmí rozbít – po takové operaci zapsat nové potvrzení se snímkem, nebo přejít na stabilní pořadový sloupec; `db_info_instalace_audit` u `OBNOVA_ZALOHY` svázat s časem obnovy |
| PR 6 (bezpecak, review kódu 5a) | po `ulozCasFs` aktualizovat `StavRadyTrezor.casFs` v paměti; zápis času FS jen přes `StavRadyTrezor` (Z14c) |
| PR 5b (review kódu 5a) | zaplacená QR + `RESTART_RADY` → nové číslo nového Z (kap. 5.4, oponent S3); `RucniVylouceni.posledniCislo` do auditu jen ověřené regexem `RRZNNNNNNN` (bezpecak); u T2a přes přelom roku počítat s `rozdil.rok ≠ r.rok` (oponent N8, kap. 0.8) |
| PR 4 | limit DER pro obálku s Daty 512 B; `upravPokladnu` porovná EIČ s certifikátem (varování) |
| fáze 4 – obnova (review 5b, oponent R4) | obnova ze zálohy a nové triggery `db_info_instalace_spotreba` a `qr_po_restartu`: pořadí přehrávání (`udalost` před evidencí, jejíž audit triggery vyžadují; vazba `QR_PO_RESTARTU` až po tržbě, propadnutí s `;restart=1` hned před vyřešením `RESTART_RADY`); rozšíření auditu (nové typy, tvary) je nevratné – audit je jen pro připis |
| UI fáze 4 (review 5b, oponent R8) | varovat, když `upravPokladnu` po klonu vrací `id_pokl` na hodnotu originálu („originál prodává dál“ vyžadoval nové `id_pokl`) |
| UI fáze 4 (review 5b, kontrolor M4) | změna EIČ = tentýž poplatník (DIČ ↔ RČ); jiný poplatník = nová DB, ne úprava pokladny |
| UI fáze 4 (review 5b, kontrolor N1) | po `RestartRady` vést obsluhu bezodkladně k volbě Z a zaevidování zaplacené QR (riziko R17: pozdní evidence, § 16 odst. 1) |
| UI fáze 4 (review 5b, kontrolor N2) | `zrusQr` rezervace se záznamem stisku Zaplaceno: varovat „platba byla potvrzena – nejdřív zvolte Z a zaevidujte“ |
| fáze 4 – export (review 5b, kontrolor N3) | export propadlých čísel s `poRestartu` a `zaevidovanoJako` (VS z QR → nové číslo; prokázání logické řady podle `26` D6) |
| fáze 4 – roční export a přehled řad (review 5b, oponent N1) | podle `dat_trzby`, ne podle RR čísla: QR zaevidovaná po restartu (Q3) může mít rok `dat_trzby` ≠ RR nového čísla |
| UI fáze 4 (review 5b, oponent N2) | vysvětlit, že ruční vyloučení Z platí 2 roky (rok zadání a následující, Q6 A) |
| UI fáze 4 (Q3 A) | `zaevidujPropadlouQr`: před potvrzením varovat „pokud jste platbu zaevidovali v jiné kopii nebo na jiném zařízení, nepokračujte“ a ukázat čas přidělení čísla (`pridelen`); trvalé upozornění `PropadlaQrPoRestartu` nabízí zaevidovat, nebo odmítnout |
| UI fáze 4 (Q7 A, přijaté riziko R18) | dvojí evidence u staré kopie DB (rezervace zaplacená a zaevidovaná ve ztraceném novějším stavu): před `zaevidujPropadlouQr` varovat s `pridelen`; při zjištění dvojí evidence náprava stornem |
| UI fáze 4 (review 5b, oponent R-c) | před volbou Z při `RESTART_RADY` s otevřenou rezervací se zeptat „přišla platba za otevřenou QR?“ a při „ano“ zavolat `zaplacenoQr` (záznam stisku, Q7) |
| fáze 4 – obnova (review 5b, oponent R-d) | vazba `QR_PO_RESTARTU` musí jít hned po svém čísle (trigger: nové číslo je poslední podle `rowid`) – přehrávání obnovy proto prokládá evidenci a audit |
| PR 7 (review 5b, bezpecak Q7-1) | **Vyřešeno v PR 7a (Q6 A, P7-15; `32` kap. 3.10):** detail stisku `QR_PO_RESTARTU("zaplaceno;porad=<P>")` beze změny, ve stejné transakci hned za ním `NEVEROHODNY_CAS("qr;porad=<P>;hodiny=NEUPLNE")`; podmínka = čtení trezoru v tomto běhu selhalo (chyba, výjimka, časový limit), ne „čas FS nikdy nezapsán“; obě cesty stisku (Q7 i T2a/Q3 A); zápis jen `AuditProdeje.kt` (Z17), bez změny DDL; testy `QrPoRestartuTest`. Původně: Q7 při nečitelném trezoru přeskočí pravidlo hodin 4 – varianty (blokovat, nebo neúplnost) |
| fáze 4 – export (review 5b, bezpecak Q8-1) | snímek konců `konce;rady=…` nerozlišuje zdroj čísla (trezor jako dolní mez × odložená DB); rozlišení případně doplnit (např. `;zdroj=`) |
| `21` | checklist: `MIN_CAS_KODU_S`; žádný release s PR 5 bez PR 6 |
| `11` | Z14c, Z15, Z15b, Z15c, Z16; `MereniProdejeTest` |
| `00` | řádek `25` |
| `CLAUDE.md` | beze změny |

---

## Odkazy

- `CLAUDE.md`; `13` body 3, 6, 7, 12, 23
- `16` v3.7 kap. 3.3, 3.4, 4.3, 4.5, 5.4, 6, 7, 8, 9, 11, 13; `24` v3 kap. 2, 5, 6.2, 7, 8, 14; `22` v2.1 kap. 10, 15; `20` v2.3 kap. 3, 4, 7.4, 8
- `17` kap. 1, 4, 6, 7, 8; `03` kap. 1.3, 2.3, 2.4; `02` kap. 1.1; `06` kap. 5, 6, 11, 12.1
- Kód `main` `6bbb153`: `core/…/{PokladnaCore,Zarizeni,Otevreni}.kt`, `db/{BranaDb,SpravaSchematu}.kt`, `zarizeni/{KrokZarizeni,DetekceZarizeni}.kt`, `platform/{Platforma,BezpecnyTrezor}.kt`, `model/Vycty.kt`, `.sq`; `eet/…/{model/Trzba,xml/EetXml,odesilani/{EetOdesilac,EetPriprava,KtorEetOdesilac},format/*}.kt`; `tools/ci/kontrola-sql.pl`
