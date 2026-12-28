# 16 – Návrh modulu `core`: datový model, fronta EET, číselná řada

**Verze 3.11 – SCHVÁLENO autorem 12. 12. 2026** (rozhodnutí R1–R29, R26 varianta B; v3.1 = R27–R29 po review promítnutí kap. 14; v3.2 = poznatky z PR 1, kap. 0.0a; v3.3 = schéma v1 podle implementace PR 2, kap. 0.0b; v3.4 = review `kontrolor-eet` PR 2; v3.5 = závěrečné review PR 2, kap. 0.0b; v3.6 = otevření DB podle implementace PR 2b, kap. 0.0c, podrobně `22`; v3.7 = detekce klonu a restartu řady podle implementace PR 2c, kap. 0.0d, podrobně `24`; v3.8 = prodej, číselná řada a kontrola hodin podle implementace PR 5a, kap. 0.0e, podrobně `25`; v3.9 = rozhodnutí O10 (vč. směru N11) a O12, kap. 13, realizace ve schémovém PR s O11; v3.10 = návrh PR 6 `28` (rozhodnutí F1–F11, 14. 12. 2026) a schéma podle schémového PR, kap. 0.0f; v3.11 = hlídání času podle implementace PR 8 (#68), kap. 0.0g, podrobně `29`; R17 zůstává neschválená, viz kap. 12).

**Verze 3**, 12. 12. 2026. Zapracovává druhé kolo review oponenta (K3, N1–N15) a bezpecaka (N-1 až N-4, D-a až D-g) nad verzí 2 (commit `ec81534`). Verze 1 = commit `3b421f8`.

Ukázky SQL a Kotlinu jsou návrh, ne hotový kód: syntaxi ověří implementace proti dialektu SQLDelight. Ostatní dokumenty tento návrh nemění. Co je v nich potřeba upravit, je v kap. 14.

Závazný rámec: `CLAUDE.md` (Rozhodnutí, EET – pravidla), `13` (body 3, 6, 7, 11, 12, 23, 24). Zdroje: `06` kap. 5, 6, 10, 11, 12.1; `01` kap. 3, 5, 6; `03` kap. 1.3, 2.3, 3.3, 4.2, 6; `04` kap. 6.1; `02` kap. 1.3, 2.1, 2.2.

---

## 0. Změny

### 0.0g Verze 3.11 oproti v3.10 (PR 8 `feat/core-cas`, #68, 15. 12. 2026)

Hlídání času zařízení proti `dat_prij`: `29-navrh-core-cas.md` (v3, schváleno 14. 12. 2026; O-C1–O-C8 A; odchylky implementace kap. 19). Podrobnosti se sem nepřepisují, platí `29`. R1–R29 se nemění, schéma bez změny DDL.

- **Kap. 1 (princip 7):** výjimka „nevěrohodné hodiny“ zahrnuje i jistou odchylku od času FS (pravidlo 2a, potvrditelné PINem, `29` kap. 4).
- **Kap. 3.3:** `PokladnaCore.cas: StateFlow<StavCasu>` a `prepocitejCas()` (`29` kap. 3.2, 9); `StavFronty` bez `odchylkaCasuS` (O-C6).
- **Kap. 3.4:** `Hodiny.monotonicVcetneSpanku` (výchozí `false`, `29` kap. 2.3, 19); `ZapisCasuFs.poPrijeti`; `ulozCasFs` se zapisuje jen při \|o\| + n ≤ 300 s z měření prvního zaslání a v PRODUKCI s ověřeným podpisem.
- **Kap. 4.3:** `pokus_odeslani.odchylka_casu_s` = jen platné měření prvního zaslání, kladná = hodiny zařízení napřed.
- **Kap. 5.4:** T5 volá hlídání času v pořadí `kontext` → `vyhodnot` → zápis; výjimka v hlídání času = T5 znovu bez času (`29` kap. 10.1 body 4, 8).
- **Kap. 5.13, 6.2:** vzorec, pásma, pravidlo 2a a automatické splnění 3 a 5 (O-C8) podle `29`; start je fail-closed (`29` kap. 19).
- **Kap. 11:** hrozby H1–H11 a R1–R3 viz `29` kap. 14.
- **Kap. 15 dotaz 4:** u opakovaného zaslání vrací FS **nový** `dat_prij` (ověřeno 15. 12. 2026 na playgroundu, `26` D4).

### 0.0f Verze 3.10 oproti v3.9 (PR 6 návrh `28`, schémový PR `feat/core-schema-v1`, 14. 12. 2026)

Návrh fronty EET: `28-navrh-core-fronta.md` (v3.2, schváleno 14. 12. 2026; kap. 18 = rozhodnutí, kap. 21 = dopady na dokumenty). Rozhodnutí autora: **F1–F11 vše varianta A** (kap. 12). R1–R29 se nemění. Podrobnosti fronty se sem nepřepisují, platí `28`. Schéma níže odpovídá implementaci schémového PR (O9–O12, N11), `1.db` přegenerováno.

- **Kap. 3.3:** `EetFronta`, typy výsledků a `ParametryEet` (povinné) podle `28`; **`StavFronty` bez `odchylkaCasuS`** (`29` O-C6, dopad na PR 8 zapisuje `29`, zde jen odkaz).
- **Kap. 3.4 [F7, ODCHYLKA]:** `CertifikatProvider` a `StavKlice` nahrazeno `UlozisteKlicu.podepisovac(prostredi, alias, der)`; certifikát (id, platnost, otisk) je jen z DB. Smlouva `Hodiny`: `monotonicMs` počítá i hluboký spánek zařízení, `ted()` = `epochSecondsNow`.
- **Kap. 4.3, 4.5, 4.6 (schéma, **noční rozhodnutí – potvrdit autorem**, kap. 13):** vyměnitelné triggery `*_i/_u` místo CHECK výčtů a konzistence (O11 hybrid [F2]): `udalost_typ`, `pokus_spoustec`, `pokus_vysledek`, `cislo_propadnuti`; `trzba_storno` (O10) a `trzba_vazba_nemenna` (N11) vyměnitelné, `trzba_data_nemenna` nevyměnitelný (review schémového PR, kap. 4.3); nové `udalost_overeni_spojeni` (O12), `trzba_odmitnuti`, `trzba_znovu_audit`, stráž certifikátu v `pokus_vznik`; index `trzba_odmitnute`; sloupce `trzba.duvod_bez_vazby`, `trzba.puvodni_porad_cis`; výčty `PRED_ODESLANIM`, `PODPIS_NEOVEREN`, `Spoustec.CERTIFIKAT`, `TypUdalosti.OVERENI_SPOJENI` a `ROCNI_MAZANI`, `DuvodBezVazby`. **−10 CHECK** (9 z O11 + „bez důvodu“ přesunuto do triggeru).
- **Kap. 5.x:** klasifikace a pořadí kontrol UUID → prostředí → kód [F11, mění `18` kap. 4]; `PODPIS_NEOVEREN` (`26` D11), `PRED_ODESLANIM` [F1] a T4b; spouštěč `CERTIFIKAT` [F3]; opakovaná 8 jako upozornění (D3, F4: ≥ 5 pokusů, první starší 24 h); lhůty od `max(teď, ověřený čas FS)` [F5]; dávka jako úloha ve scope `core` sledovaná `zavri()` [F9] (**drobná [ODCHYLKA] od 5.5:** připojený volající čeká na svůj `Deferred` místo `UzBezi`); **`zavri()` před bránou [ODCHYLKA `22` 5.3]**; „starší 60 s“ → `jeCerstva` 50 s, pojistka 60 s.
- **Kap. 7 [F6]:** 3. vrstva B-2 v `core`: `PolitikaProstredi`, konstanta `OSTRY_PROVOZ_CORE` a vazba na injektovaný zdroj `podpisOveren` (`ZdrojOvereniPodpisu`); do fáze 5 se do PRODUKCE neodesílá.
- **Kap. 8:** výměna vyměnitelných triggerů v `.sqm` po zmrazení v1 (DROP + CREATE, záznam Z11); seznam v `tools/ci/kontrola-sql-povoleno.txt`.
- **Kap. 9:** nové testy `O11DiferencialniTest`, `SchemaFrontaTest`, `StornoSchemaTest`, `VycetCheckTest`, `UdalostSchemaTest`, `StareSchemaCheck`; testy fronty `28` kap. 15.
- **Kap. 12, 13:** F1–F11 zapsány; **O9 a O11 uzavřeny** (F1, F2), O10 a O12 realizovány schématem; nová otevřená položka O16 (zbytky schémového PR).
- **Co zbývá:** F10 (malý PR `eet`: IAE z výměny → `Nedoruceno(SIT)`), PR 6 (fronta), PR 7 (trezor), PR 8; pořadí schéma → PR `eet` → PR 6 → PR 7 [F8].

### 0.0e Verze 3.8 oproti v3.7 (PR 5a `feat/core-prodej`, `25`, 14. 12. 2026)

Návrh a implementace prodeje, číselné řady a kontroly hodin: `25-navrh-core-prodej.md` (v3, schváleno 14. 12. 2026; odchylky implementace kap. 0.8). Rozhodnutí autora: **P1–P8 vše varianta A**; zaokrouhlení hotovosti na celé Kč **polovina od nuly** (symetricky pro prodej i storno). R1–R29 se nemění. **R17 (náprava odmítnuté tržby) zůstává neschválená:** P8 A (trigger `trzba_shoda_cisla` jen pro první tržbu k číslu) variantě (a) „stejné `porad_cis` s opravenými Daty“ jen nebrání. Rozhodnuto 20. 12. 2026: oprava se nestaví (`26` D1, `46` kap. 0.2); kdyby se stavěla, varianta (a).

- **PR 5 rozdělen (P7 A):** **5a hotovo** (prodej hotově, QR rezervace, storno, číselná řada, kontrola hodin, stav řady v trezoru, audit), **5b** = volba Z, `zalozPokladnu`/`upravPokladnu`, `navrhZ`, ruční vyloučení, `id_pokl`.
- **Kap. 3.3, 3.4:** `ProdejService` s `ProdejVysledek<T>`, `KonfiguracePokladny`, `nactiVolbuZ(rucne)`, `zvolZ`, `potvrdCasTelefonu(token)`; `ZarizeniTrezor.casFs`/`ulozCasFs` [P1 A]; smlouva PR 7 (nepřepisovat nečitelné úložiště, vyklízení podle roku, vadná položka bez trvalé blokace).
- **Kap. 4.3, 4.5:** nové objekty schématu 5a: **10 triggerů a 3 indexy** (`rada_jen_plny`, `cislo_jen_plny`, `rada_od_nuly`, `cislo_z_rady`, `rada_po_jedne`, `rezervace_polozka_kontrola`, `trzba_shoda_cisla`, `pokladna_z_audit`, `pokladna_z_audit_insert`, `db_info_instalace_audit`; indexy `cislo_pridelen`, `pokus_prijato`, `udalost_typ`); labely PR 5a; `ulozitPokladnu` jen testy.
- **Kap. 5.4, 6.2:** pořadí T1–T3, T2a kontrola trezoru, T2b bez kontroly hodin, `NonCancellable`. Kontrola hodin podle `25` kap. 3–4: **vypuštěno pravidlo `rok > rok(dat_prij) + 1`** (po sezónní pauze > 1 rok by blokovalo natrvalo), pravidlo „čas FS“ bere jen ověřený `dat_prij`, potvrzený rok R, `MIN_CAS_KODU_S`, potvrzení času obsluhou za PINem [P2 A], jednorázové potvrzení data u nové produkční DB [P1 A], `TREZOR_BEZ_PODPORY`. Rok odložených DB se bere jen z věrohodných DB a jen roky ≤ rok(teď) + 1 (`25` 0.8).
- **Kap. 6.3, 6.5:** Zrušit → `ZRUSENO` / `NEDOKONCENO`; `NedokoncenaQr` jen z minulých běhů; volba bez rozhodnutí; `NOVA_DB` s prázdnou evidencí bez zdroje `DB_POKLADNA` [ODCHYLKA `24` 5.2]; výchozí `id_pokl` [P4 A]; vyčerpání Z [P5 A].
- **Kap. 6.6.2:** obnova přehrává řadu po jednom (`rada_po_jedne`, `cislo_z_rady`, `trzba_shoda_cisla`) a před změnou instalace zapíše audit `OBNOVA_ZALOHY`.
- **Kap. 9, 11, 12, 13, 15:** testy PR 5a → `25` kap. 11; útočník **U8 insider**; O2 a O15 uzavřeny (P4, P5); R17 beze změny stavu.
- **Co zbývá:** PR 5b, PR 6 (fronta; zápis `casFs`, kontrola po potvrzení času, lhůty pro `dat_trzby > teď`), PR 7 (skutečný trezor), fáze 4 (UI, export propadlých čísel, `rowid` `cislo_dokladu`) – `25` kap. 17, `12`. **Žádný release s PR 5 bez PR 6** (tržba bez prvního pokusu, § 16 odst. 1 ZoET).

### 0.0d Verze 3.7 oproti v3.6 (PR 2c `feat/core-klon`, 13. 12. 2026)

Návrh a implementace detekce klonu a restartu řady (krok 7): `24-navrh-core-klon.md` (v3, schváleno 13. 12. 2026; odchylky implementace kap. 0.5). Rozhodnutí autora: **K1–K6 vše varianta A**. R1–R29 se nemění, R9 je zpřesněno (kap. 12).

- **K1 A:** volba „tentýž telefon, data nebyla přenesena“ (`potvrdPuvodniTelefon`) jen na Androidu při `ZNACKA_CHYBI`, nikdy jako výchozí. **K2 A (mění `22` kap. 8.3):** první zjištění klonu se zapíše jako `KLON_INSTALACE(zjisteno)`; dokud není vyřešen, přítomnost klíče certifikátu se nebere jako důkaz „tentýž telefon“. **K3 A:** nečitelná odložená DB → volba Z je neúplná a vyžaduje výslovné potvrzení obsluhy (PR 5). **K4 A:** letošní Z vždy, loňská jen dokud zbývá volné Z. **K5 A:** trvalá nedostupnost nebo výjimka trezoru a trvale nezapsaná značka po > 72 h při tržbách v DB → prodej stojí (odesílání a doslání běží). **K6 A:** stav řady na Androidu v souboru mimo DB (PR 7).
- **Kap. 3.3, 3.4:** `rozhodnutiZarizeni`, `nactiVolbuZ`, `potvrdPuvodniTelefon`, trvalá upozornění `TrezorNedostupny` a `ZnackaNezapsana`; `ZarizeniTrezor.stavyRady` (místo `posledniStavRady`), `StavRady`, `existujeAlias(alias, instalace)`, smlouva pro PR 7.
- **Kap. 3.5 krok 7, 6.2, 6.5, 6.6.1:** krok 7 hotov, tabulka 6.6.1 nahrazena souhrnem a odkazem na `24` kap. 4; restart řady a trezor i na Androidu (K6); opravy rozporů (stav řady se po vyřešení jen přidává/zvyšuje, nikdy nesnižuje; situace se znovu nehlásí jen u cizí značky).
- **Kap. 9, 10 (E8), 11, 12, 13:** testy PR 2c, `PragueTime.rok` hotovo, hrozby K2r–K15r, R9, O13 implementováno, nová O15 (vyčerpání Z).
- **Co zbývá (`24` kap. 14):** PR 5 (blokace prodeje `overZarizeniProProdej`, volba Z, onboarding, kontrola hodin), PR 7 (skutečný trezor, soubor stavu řady na Androidu, `prechodneKody`), fáze 4 (doslání a Z z odložených DB).

### 0.0c Verze 3.6 oproti v3.5 (PR 2b `feat/core-otevreni`, 13. 12. 2026)

Návrh a implementace otevření DB: `22-navrh-core-otevreni.md` (v2.1, schváleno 13. 12. 2026). Rozhodnutí autora: **Q1–Q10 vše varianta A**; Q4 A: PR 2b = kroky 1–6, 8, D2 = B1, upozornění a zavírání, **detekce klonu a restartu řady (krok 7) = PR 2c** (zatím neimplementováno). R1–R29 se nemění.

- **Kap. 3.3:** minimální `PokladnaCore` (`prostredi`, `rezim`, `zdravi`, `upozorneni` jako `StateFlow` + `potvrd`, `zavri()`), nové výsledky `Chybi(odlozene, prazdnySouborExistoval)`, `Poskozena(…, odlozeniDokonceno)`, `MigraceSelhala`, `NesouladRezimu`, `NeocekavanaChyba`; `OtevreniParametry`, `Zalozeni`, `UlozisteDb` (adresář odvozuje `core`).
- **Kap. 3.5:** pořadí kroků podle `22` kap. 3.1 (identita před migrací, `povolitZalozeni`), příznak poškození jako atomický žurnál odložení a [Q1 A], mapování výjimek `22` kap. 4, iOS [Q9 A], pravidlo pragmat nad schématem upřesněno (krok 4, výjimka `quick_check`/`integrity_check`).
- **Kap. 5.6, 5.9:** registr instancí (jeden driver na soubor, jeden proces), notifikace 24 h se nezruší, dokud existují nevyřešené odložené DB ([Q8 A], O14).
- **Kap. 6.6.1, 6.6.2:** `NOVA_DB`, stavy řady v trezoru, [Q5]–[Q7] jako **PR 2c**; pravidlo pragmat v kopii zálohy.
- **Kap. 8:** snímek před migrací (místo, `synchronous`, `.tmp` + fsync + přejmenování, ověření existujícího).
- **Kap. 9, 11, 13:** testy PR 2b, hrozby (`android_metadata` [Q3 A], checkpoint při zavření), O13 a O14.

### 0.0b Verze 3.3–3.5 oproti v3.2 (PR 2, 12. 12. 2026)

Rozhodnutí autora k implementačnímu návrhu PR 2: Q1 a, Q2 A, Q3 A, Q4 A, Q5 (D2–D11 přijaty), Q6 ano, Q7 podle doporučení. R1–R29 se nemění.

- **Kap. 4.3 = implementace** (`.sq`): evidence se ve fázi 2 nemaže vůbec (D1, stráže mazání bez `WHEN`), potomci jen kaskádou (D2), rezervace a její položky jen k rezervovanému číslu (D3, D4), neměnné `id` i přes `SET rowid =` (D5), `pokus_vznik` (D6: jen `PROBIHA` k `CEKA`, `prvni_zaslani` podle historie), neměnná hlavička pokusu (D7), identita a prostředí řady (D8), `poradi` ≤ 9 999 999 (D9), neměnné varování (D10), potvrzení jen z `CEKA` se shodným POK i `dat_prij` (D11), alias certifikátu podle prostředí DB `eet-pg-*`/`eet-prod-*` (D12, Q2), fail-closed stráže (N1).
- **Z PR 3a (`docs/18`):** `pokus_odeslani.duvod` + `DAT_PRIJ_NEPLATNY`, `STRUKTURA`. **Z PR 3b (`docs/20`):** `pokladna.mezni_doba_ms BETWEEN 2000 AND 20000`, `duvod` + `SESTAVENI` (blokace `SYSTEMOVA` vedle `VELIKOST`) a `ZASTARALA` (`LOKALNI_CHYBA` bez blokace, není relevantní pokus).
- **Kap. 4.2:** pravidla S2 (komentáře jen nad příkazem), v triggerech jen `SELECT RAISE`, fail-closed, literály u částečných indexů (S4), kontrola SQL Z1–Z11 (Q4); N12 neplatí. sql-psi vyžaduje `new.`/`old.` malými písmeny.
- **Kap. 3.5 / `PragmyDb`:** zpětné čtení i `ignore_check_constraints = 0` (Q6).
- **Kap. 4.5:** rozsah labelů PR 2, `Polozka.vlozit`, adaptéry výčtů.
- **Kap. 6.6.2:** obnova přehrává tržby a pokusy v pořadí `id` (D6).
- **Kap. 8:** ověřené názvy úloh, negativní kontrola, pravidlo migrací (Q3 A: evidence jen `ADD COLUMN`), test upgradu hashuje všechny tabulky evidence.
- **Kap. 9:** testy PR 2.
- **v3.5 – závěrečné review PR 2 (oponent, bezpecak, kontrolor-eet):** potvrzení v produkci jen s `test = 0` a pokus `PRIJATO` s povinným `test` (parser: chybějící `test` = false); `certifikat.otisk_sha256` jen malá hex; kap. 5.3 `SYSTEMOVA` z posledního relevantního pokusu `VELIKOST`/`SESTAVENI`; kap. 5.4 požadavky pro PR 6 (T4 při blokaci s odeslaným pokusem, T5r bez opakování deterministické chyby, POK neplatné odpovědi do `text`, aktivní certifikát v T4); kap. 5.10 přesný tvar aliasu; kap. 6.6.2 přehrání čísel s rezervací a pokusů po jednom; kap. 13 O9 doplněno, nové O11 (výčty v CHECK po zmrazení) a O12 (`JEN_OVERENI`); kontrola SQL Z11 i `DROP INDEX` a `ALTER TABLE … RENAME/DROP`.
- **v3.4 – review `kontrolor-eet` (rozhodnutí autora):** index `trzba_porad_cis` místo `UNIQUE` ve sloupci (kap. 4.6, náprava R17 bez přestavby); CHECK konzistence pokusu (`ODMITNUTO` = kladný kód kromě 8, nebo `FAULT_CLIENT` bez kódu; `DOCASNA_CHYBA` = −1…−999 nebo 8, nebo `FAULT_SERVER` bez kódu; `NEDORUCENO`/`LOKALNI_CHYBA`/`NEPLATNA_ODPOVED` jen důvod své skupiny; `PROBIHA`/`PRERUSENO`/`PRIJATO` bez důvodu); `pokus_odeslani.certifikat_id` NOT NULL (platnost certifikátu hlídá aplikace, PR 6); POK pokusu 39 znaků; `trzba_potvrzeni` ověřuje `test` a koncovku `-ff` podle prostředí `db_info` (`18` kap. 4); `pokladna.eic_popl` = CZ + číslice, `id_pokl` jen znaky string20 z XSD (`EetValidation`); CHECK shody `data_xml` se sloupci (kap. 4.6); kap. 5.2 a 5.3: `SESTAVENI` → `SYSTEMOVA` a relevantní pokus, `ZASTARALA` bez blokace (`20` kap. 4); kap. 13 O9 (K4) a O10 (storno bez vazby).

### 0.0a Verze 3.2 oproti v3.1 (PR 1, 12. 12. 2026)

- **`NevhodnaPlatforma`** (kap. 3.3): nový výsledek `otevri` při neshodě pragmat po otevření (rozhodnutí autora).
- **Kap. 3.5:** předkontrola souborů DB je už v PR 1 (bez zápisu); Android specifika (WAL před otevřením, `android_metadata`, `allowDataLossOnRecovery(false)`, `onCorruption` nemaže). Ověřeno na zařízeních (`09` S7).
- **D2 = B1:** neshoda pragmat se kontroluje v zápisové transakci (PR 2b/5): obnovit pragmy, jednou zopakovat, jinak zápis odmítnout s blokující chybou.

### 0.0 Verze 3.1 oproti v3 (rozhodnutí autora 12. 12. 2026 po review `kontrolor-eet`)

- **R27 – první pokus při blokaci:** vynechá se jen u blokací, při nichž nejde podepsat nebo odeslat (`CERT_NEPOUZITELNY`, `PODPIS`, `PROSTREDI_NEPOVOLENO`). U ostatních (`CERTIFIKAT_ODMITNUT`, `EIC`, `SYSTEMOVA`, `ODPOVED_PROSTREDI`) se první pokus provede. Důvod: bez pokusu nevzniká překročení mezní doby (§ 19), nepoužije se § 20 a hrozí § 24 (`04` kap. 3.5, 6.1 bod 1). Přínos je jen šance na přijetí a případ timeoutu: odmítnutí bývá u těchto blokací deterministické a odmítnutá zpráva ochranu § 20 nemá (`04` kap. 7 bod 9), UI proto po odmítnutém prvním pokusu varuje stejně jako po vynechaném. Pokus při blokaci (`pokus_odeslani.pri_blokaci = 1`) blokaci **ruší jen výsledkem `PRIJATO`** a pak hned spustí doslání fronty; jiný výsledek blokace nemění (rozhodnutí autora po kontrole `kontrolor-eet`). Kap. 1, 4.3, 5.3, 5.4, 5.5, 9.
- **R28 – `faultcode` (E4):** SOAP 1.1 QName, porovnává se lokální část před první tečkou (`soap:Server.Busy` = `Server`); `Sender`/`Receiver` (SOAP 1.2) jen obranně. Kap. 10.
- **R29 – `SYSTEMOVA`:** sjednoceno podle kap. 5.3 – jen 2× po sobě stejný kód 2, 3, 7 nebo `FAULT_CLIENT` (+ `VELIKOST`); jiný kladný kód = `ODMITNUTA` bez systémové blokace. Vědomé riziko (nový kladný kód systémové chyby FS → fronta postupně do `ODMITNUTA`) kryje hromadné zařazení odmítnutých tržeb (`znovuZaraditVse`, hotovo v C2, `38`). Kap. 3.3, 5.2, 5.3.

### 0.1 Oproti v2

- **Pozdní POK vypuštěn** (K3, N15). Přechody `PRERUSENO → PRIJATO` a `ODMITNUTA → POTVRZENA` i dotaz `prijatoPozde` jsou pryč a trigger `pokus_konecny` je bez výjimky. Ztrátu POK řeší opakovaný zápis v `finally`. Kdyby se zápis přesto nepovedl, další pokus dostane POK znovu díky deduplikaci FS (kap. 5.7).
- **Výjimka R-6 vypuštěna** (N15). Prošlý certifikát = blokace bez výjimky.
- **Neúspěšný první pokus z prodeje** se vyhodnocuje stejně jako v dávce (backoff, plánování) přes společné `poVysledku` (N1).
- **Slévání spouštěčů bez ztráty probuzení:** kontrola po `unlock`, uchovává se nejsilnější čekající spouštěč (N4).
- **Relevantní pokus pro blokace** jen s rozhodnou odpovědí serveru nebo trvalou lokální chybou (N6).
- **Úložiště klíčů:**
  - `KlicDocasneNedostupny` jen podle konkrétního kódu; pokud trvá v popředí s odemčeným telefonem, vede na blokaci `PODPIS` (D-f);
  - přechodné chyby AndroidKeyStore: jeden automatický pokus za 15 min místo trvalé blokace (N14).
- **`PRIJATO` ruší backoff tržeb z kódu 8**, backoff z neplatné odpovědi zůstává (N10).
- **QR a kombinovaná platba:** QR nese jen část převodem a kontroluje se `celkem − castHotove == castka_qr` (N3).
- **Otevření DB (kap. 3.5):**
  - dostupnost na iOS se zjišťuje skutečným přístupem, ne `isProtectedDataAvailable`; nový výsledek `NedostupnaDoOdemceni`; `Poskozena` jen pro `SQLITE_CORRUPT`/`SQLITE_NOTADB` nebo selhání `quick_check`; I/O chyba nikdy nevede k přejmenování ani `Chybi` (N-1);
  - poškození za běhu: jen příznak, zavřít a zastavit, přejmenovat až při dalším otevření (N-3);
  - pragmy na Androidu v `onConfigure`/`onOpen` (N8, D-e);
  - `quick_check` mimo kritickou cestu startu (N9).
- **Detekce klonu a restartu řady (N-2, N7):**
  - `ZarizeniTrezor` vrací `Nalezeno`/`Chybi`/`Nedostupny`;
  - heuristika podle aliasu certifikátu;
  - jednorázový dialog s volbou „toto je původní telefon“;
  - Android značka = alias v AndroidKeyStore, stav řady jen na iOS;
  - porovnání podle `(rok, Z)`;
  - užší výběr vyloučených Z.
- **Prostředí certifikátu podle vydavatele** (AKI/issuer + známé SubCA a root z `02` kap. 2.1), OID jen doplňkově; neznámé OID v produkci = varování + potvrzení (N-4). Tím odpadá O5.
- **Opakovaný import dříve použitého certifikátu** obnoví klíč a aktivuje stávající řádek (N13).
- **Schéma:**
  - `polozka_nemenna` opět s výčtem sloupců (N11);
  - `rezervace_qr` neměnná (D-c);
  - kontrola věrohodnosti hodin před přidělením čísla (D-d);
  - mazání podle `max(rok)` je známé omezení, potvrzuje se v UI (N12).
- **Obnova přes ATTACH** zpřesněná (D-a). `dataExtractionRules` vylučuje vše (D-g).
- **PR:** nové PR 2b `feat/core-otevreni` ve fázi 2. Rozhodnutí **R26**: autor schválil variantu B (3a, 3b i 3c hned, v rámci výjimky R21).

### 0.2 Oproti v1 (souhrn, podrobně v `ec81534`)

- Zapracovaná rozhodnutí autora R7–R9, R12, R18–R25.
- Automat podle K1–K6.
- Otevření DB a ochrana před ztrátou dat (K-1).
- Ochrana schématu (R-1, D-1).
- Obnova jako nedůvěryhodný vstup (R-2).
- Model hrozeb.
- Kapitoly Dopady a Dotazy na FS.

---

## 1. Kontext a cíle

`core` je doména a data bez UI (`13` bod 6). Cíle seřazené podle priority:

1. **Žádná tržba se neztratí** (`06` kap. 3 bod 4, kap. 11): tržba je trvale zapsaná dřív, než odejde první bajt. Poškozená, nedostupná nebo chybějící DB se nikdy potichu nenahradí prázdnou ani nesmaže.
2. **`<v4:Data>` je od vzniku tržby neměnné.** Opakování mění jen hlavičku.
3. **Tržba nikdy neodejde do jiného prostředí**, než ve kterém vznikla (`13` bod 3).
4. **Opakovat jen bez POK.** Potvrzená tržba se už nikdy neposílá.
5. **Číselná řada** je unikátní a logická a mezery jsou dohledatelné.
6. **Invarianty hlídá DB.** Chrání to před chybou vlastního kódu, **ne před vlastníkem s root/jailbreak** (U7).
7. **Prodej nikdy neblokuje EET:** tržba vzniká vždy, blokuje se jen odesílání a uživatel dostane výrazné varování. Výjimka: nevěrohodné hodiny (D-d; od PR 8 i jistá odchylka od času FS, pravidlo 2a, potvrditelné PINem, `29` kap. 4) a poškozená DB. První pokus se vynechá jen tehdy, když nejde podepsat ani odeslat (R27).

**Mimo rozsah:** UI, tisk, renderer účtenky, implementace zálohy a exportu (fáze 4; zde požadavky), WorkManager a BGTaskScheduler (fáze 3, `shared`), ověření podpisu odpovědi FS (fáze 5).

---

## 2. Rozsah fází a pořadí PR

| Fáze | Obsah |
|---|---|
| **2 – hned** (R21, výjimka z brány fáze 1) | modul `core`, drivery, pragmy, otevření DB (kap. 3.5) s fake trezorem; **jádro schématu v1** (`db_info`, `prodejce`, `pokladna`, `nastaveni`, `certifikat`, `ciselna_rada`, `cislo_dokladu`, `rezervace_qr`, `rezervace_polozka`, `trzba`, `polozka`, `pokus_odeslani`, `varovani`, `udalost`); `1.db` + ověření migrací; test `sqlite_master`; DB testy na JVM a smoke test na iOS simulátoru |
| **3 – po S1–S5** (kromě R26) | změny `eet` (kap. 10), číselná řada a `ProdejService`, fronta, práce na pozadí a skutečný trezor v `shared`, hlídání času |
| **4 – s UI** | do v1 (zatím nezmrazené, R12): `predvolba`, `vydana_uctenka`, `uzaverka`, roční export a mazání; záloha a obnova (kap. 6.6, 8) |
| **5** | ověření podpisu odpovědi FS (`podpis_overen`), dotazy na FS (kap. 15) |

| # | Větev | Obsah | Fáze |
|---|---|---|---|
| 1 | `feat/core-modul` | modul, Gradle, drivery, pragmy se zpětným čtením (kap. 3.5 krok 3), `db_info`, CI (`:core:jvmTest`, `:core:iosSimulatorArm64Test`) | 2 |
| 2 | `feat/core-schema-jadro` | jádro schématu v1, triggery, `1.db`, ověření migrací, test `sqlite_master`, grep „žádné OR REPLACE“ v CI, testy invariantů | 2 |
| 2b | `feat/core-otevreni` | kap. 3.5 kroky 1–2 a 4–8: dostupnost, poškození (odložit, nikdy nemazat), `quick_check`, migrace se snímkem, `Chybi`, detekce klonu a restartu řady proti **fake** `ZarizeniTrezor`, obnova po pádu | 2 |
| 3a | `fix/eet-odpoved` | E1–E4 (parser) | 2 (R26 B) |
| 3b | `refactor/eet-odesilani` | E5 (`priprav`/`odesli`, `withTimeoutOrNull`) + úprava diagnostického spiku v `shared` | 2 (R26 B) |
| 3c | `fix/eet-transport` | E6 | 2 (R26 B) |
| 4 | `feat/eet-certifikat` | E7, E9, kontrola prostředí certifikátu (N-4), opakovaný import (N13) | 3 |
| 5a | `feat/core-prodej` | **hotovo (#48, 14. 12. 2026; `25`):** číselná řada, kontrola hodin (D-d), QR rezervace, `ProdejService`, storno, audit, stav řady v trezoru | 3 |
| 5b | (`25`) | volba Z (`zvolZ`, `nactiVolbuZ`), `zalozPokladnu`/`upravPokladnu`, `id_pokl`, ruční vyloučení | 3 |
| 6 | `feat/core-fronta` | fronta (kap. 5), blokace, `StavFronty` | 3 |
| 7 | `feat/shared-pozadi` | `PlanovacOdesilani`, `Konektivita`, **skutečný** `ZarizeniTrezor` (Keychain / AndroidKeyStore), iOS ochrana souborů, sonda dostupnosti | 3 |
| 8 | `feat/core-cas` | **hotovo (#68, 15. 12. 2026; `29`):** hlídání času proti `dat_prij` | 3 |

PR 3a–4 mění `eet`, proto plný postup s `kontrolor-eet` a `bezpecak`.

---

## 3. Struktura modulu

### 3.1 Gradle

- Cíle jako `eet` (namespace `cz.ok3nko.pokladna.core`).
- Závislosti: `api(project(":eet"))`, SQLDelight `runtime` + `coroutines-extensions`, `kotlinx-coroutines-core` (`implementation`; od PR 2b), Kermit; drivery `android-driver`, `native-driver`, `sqlite-driver` (JVM).
- Bez Compose a Koinu. Synchronní API, zápisy přes `Dispatchers.IO.limitedParallelism(1)`.

```kotlin
sqldelight {
    databases {
        create("PokladnaDb") {
            packageName.set("cz.ok3nko.pokladna.core.db")
            dialect("app.cash.sqldelight:sqlite-3-30-dialect:<verze>")   // Android 12 = SQLite 3.32; ověřit v 2.4.x
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations.set(true)
            deriveSchemaFromMigrations.set(false)
        }
    }
}
```

### 3.2 Balíčky

| Balíček | Obsah |
|---|---|
| `core.db` | `PokladnaDb`, `DriverFactory`, `OtevreniDb` (kap. 3.5), `ZdraviDb` (poškození za běhu), adaptéry |
| `core.model` | `TrzbaId`, `Halere`, výčty stavů, `Spoustec`, `StavFronty`, `Blokace`, `DuvodPokusu` |
| `core.konfigurace` | prodejce (IBAN mod 97), pokladna (EIČ s kontrolním součtem), nastavení, import certifikátu (N-4, N13) |
| `core.rada` | `CiselnaRada`, kontrola hodin (D-d), QR rezervace, klon a restart řady (N-2) |
| `core.prodej` | `ProdejService`, sestavení a validace Data |
| `core.fronta` | `EetFronta`, `Klasifikace`, `Blokace`, `BackoffPolitika`, `Lhuty`, `PolitikaProstredi` |
| `core.historie`, `core.audit`, `core.platform` | historie; typované události (`detail` z povoleného seznamu klíčů); rozhraní pro `shared` |

Datové třídy s `data_xml`, EIČ, IBAN nebo adresou mají `toString()` bez těchto hodnot. V logu je jen `trzba.id` a `porad_cis`. Do `nastaveni` nikdy nepatří tajemství (D-3).

### 3.3 Veřejné API pro `shared`

```kotlin
class PokladnaCore internal constructor(/* … */) {
    companion object { suspend fun otevri(parametry: OtevreniParametry): OtevreniVysledek }
    val prostredi: EetEnvironment
    val rezim: RezimDb                              // PLNY | JEN_OVERENI (R22); public
    val zdravi: StateFlow<ZdraviDb>                 // OK | POSKOZENA (N-3) | ZAVRENA → UI zastaví prodej a frontu
    val upozorneni: StateFlow<List<UpozorneniPriOtevreni>>   // trvalá odvozená + jednorázová do potvrd() (PR 2b)
    fun potvrd(u: UpozorneniPriOtevreni)
    suspend fun zavri()                             // idempotentní; počká na rozběhnuté operace (PR 2b); v3.10 [ODCHYLKA `22` 5.3]: zruší dávku fronty (pokus a HTTP až po limitu) a výsledek HTTP zapíše před zavřením brány (`28` kap. 6.1)
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>   // PR 2c (`24` 2.1): klon / restart řady / nová DB; null = bez rozhodnutí; v PG vždy null
    suspend fun nactiVolbuZ(r: RozhodnutiZarizeni, rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek   // vyloučená a volná Z pro volbu (5b); r !== value → Neaktualni
    suspend fun nactiVolbuZ(rucne: RucniVylouceni = RucniVylouceni()): VolbaZVysledek   // 5b: bez rozhodnutí (onboarding, nastavení)
    suspend fun zvolZ(volba: VolbaZVysledek.Volba, z: Int, idPokl: String, odpovedi: OdpovediVolby): ZmenaZVysledek   // 5b
    suspend fun potvrdPuvodniTelefon(r: RozhodnutiZarizeni): PotvrzeniZarizeni   // [K1 A] jen Android, ZNACKA_CHYBI
    // PR 5a+: služby níže jako aditivní vlastnosti (PR 6+ fronta atd.)
    val prodej: ProdejService                       // 5a hotovo, podpis `25` kap. 2.1
    val konfigurace: KonfiguracePokladny            // 5b (`25` kap. 2.1, 6)
    val fronta: EetFronta
    val cas: StateFlow<StavCasu>                    // PR 8 (`29` kap. 3.2, 9): pásmo, odhad času FS, blokace; stav vlastní zápisový dispečer
    fun prepocitejCas()                             // PR 8: přepočet z kotvy bez DB (změna hodin/pásma, návrat do popředí; volá `shared`)
    val historie: HistorieRepository
    val overeni: OvereniSpojeni
}

sealed interface OtevreniVysledek {
    data class Ok(val core: PokladnaCore, val upozorneni: List<UpozorneniPriOtevreni>) : OtevreniVysledek
    data object NedostupnaDoOdemceni : OtevreniVysledek          // N-1: nic se nezakládá ani nepřejmenovává
    data class Poskozena(val odlozenySoubor: String, val odlozeniDokonceno: Boolean) : OtevreniVysledek   // jen SQLITE_CORRUPT/NOTADB, quick_check, příznak
    data class ChybaIo(val kod: Int, val cekaPriznak: Boolean = false) : OtevreniVysledek   // ostatní I/O: nic neměnit, zkusit později; cekaPriznak = čeká příznak ZJISTENO bez provedené/potvrzené kontroly (22 kap. 15)
    data class Chybi(val odlozene: List<String>, val prazdnySouborExistoval: Boolean) : OtevreniVysledek   // soubor prokazatelně neexistuje (nebo je prázdný)
    data class NovejsiSchema(val verze: Long) : OtevreniVysledek
    data class MigraceSelhala(val z: Long, val na: Long) : OtevreniVysledek   // chyba SQL v migraci; rollback, snímek zůstává
    data class NesouladProstredi(val vDb: EetEnvironment) : OtevreniVysledek
    data class NesouladRezimu(val vDb: RezimDb) : OtevreniVysledek            // [Q2 A]
    data class NevhodnaPlatforma(val neshody: List<NeshodaPragmy>) : OtevreniVysledek   // v3.2: pragmy po otevření ≠ očekávané (např. foreign_keys, journal_mode)
    data class NeocekavanaChyba(val typ: String) : OtevreniVysledek           // [Q10 A]; jen simpleName
}
// OtevreniParametry(prostredi, rezim, uloziste: UlozisteDb, trezor, hodiny, zalozeni: Zalozeni, kontrola) – podrobně 22 kap. 2.1
// PR 2c (podrobně `24` kap. 2.1): DuvodRozhodnuti { NOVA_DB, JINA_INSTALACE, ZNACKA_CHYBI, RESTART_RADY };
//   RozhodnutiZarizeni (ne data class, identita === je součást kontraktu; duvod, rok, aktualniZ, rozdily, trezorNedostupny, puvodniTelefonPovolen);
//   VolbaZVysledek { Volba(vyloucena, neuplnost, volnaZ), Neaktualni }; PotvrzeniZarizeni { Potvrzeno(znackaZapsana), Neaktualni, Zavreno, Chyba(typ) }
// UpozorneniPriOtevreni + TRVALÁ TrezorNedostupny(kod, dlouhodobe, blokuje) a ZnackaNezapsana(blokuje) (odvozená při každém otevri)
// UlozisteDb je neprůhledný: adresář odvozuje core (Android noBackupFilesDir/pokladna, iOS Application Support/pokladna)

// PR 5a (hotovo; podpisy, `ProdejVysledek<T>`, `Doplnek`, `TokenPotvrzeni`, `VarovaniProdeje`: `25` kap. 2.1):
interface ProdejService {
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere, doplnek: Doplnek? = null): ProdejVysledek<NovaTrzba>
    /** QR nese jen část převodem: castkaQr = celkem − castHotove (N3, 06 kap. 5.2 bod 4). */
    suspend fun rezervujQr(polozky: List<NovaPolozka>, celkem: Halere, castHotove: Halere = Halere(0), doplnek: Doplnek? = null): ProdejVysledek<RezervaceQr>
    suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<NovaTrzba>   // celkem − castHotove == castka_qr
    suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit>                                          // ZRUSENO / NEDOKONCENO
    suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni, polozky: List<NovaPolozka> = emptyList(), doplnek: Doplnek? = null): ProdejVysledek<NovaTrzba>
    suspend fun posledniTrzba(): ProdejVysledek<NovaTrzba?>          // typované čtení: chyba čtení ≠ „žádná tržba“ (`25` 0.8)
    suspend fun otevrenaRezervace(): ProdejVysledek<RezervaceQr?>
    suspend fun propadlaCisla(od: Long, doExkl: Long): ProdejVysledek<List<PropadleCislo>>
    suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit>   // [P2 A], UI za PINem, verdikt se v transakci přepočítá
}
// KonfiguracePokladny (zalozPokladnu, upravPokladnu), ZmenaZVysledek, UdajePokladny: 5b, `25` kap. 2.1 a 6.

interface EetFronta {
    val stav: StateFlow<StavFronty>
    fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby>
    suspend fun zpracuj(spoustec: Spoustec, limit: Duration? = null): VysledekDavky
    suspend fun znovuZaradit(id: TrzbaId)
    suspend fun znovuZaraditVse(): HromadnyZasah          // R29: všechny ODMITNUTA, jeden audit; `HromadnyZasah(pocet, vysledek)`, `38` kap. 3 (C2-1: TOCTOU)
    suspend fun uvolnitBlokaci(blokace: Blokace)
}
// v3.10: konečné typy (VysledekDavky, StavEetTrzby, Blokace, ParametryEet povinně, ZdrojOvereniPodpisu) a rozhraní podle `28` kap. 3;
// StavFronty (kap. 5.9) bez `odchylkaCasuS` (`29` O-C6). Zde jen přehled, nepřepisovat.
// Dále `PokladnaCore.historie: Historie` (`seznam`, `detail`; C2) a `ProdejService.vratkaBezVazby` (O10; C3): `38` kap. 2 a 6.
```

### 3.4 Platformní rozhraní (implementuje `shared`)

```kotlin
/**
 * v3.10 (`28`): `monotonicMs` počítá i hluboký spánek (elapsedRealtime / uptime se spánkem), `ted()` = `epochSecondsNow`.
 * v3.11 (PR 8, `29` kap. 2.3, 19): `monotonicVcetneSpanku` (výchozí `false`, konzervativně; `true` až po kontraktním testu PR 7 na zařízení).
 * Bez příznaku se kotva neextrapoluje přes spánek a kontrola spánku za běhu se nepoužije.
 * PR 7a (`32` kap. 4): `SystemoveHodiny` (Android, `core/androidMain`; `elapsedRealtime` počítá spánek, backoff a limit dávky ho používají hned);
 * příznak `monotonicVcetneSpanku` zůstává na Androidu `false` až do pilotu (Q5 B; `SPANEK_OVEREN_ANDROID`), `SpanekHodinTest` je jen podklad (`32` kap. 4.2).
 */
interface Hodiny { fun ted(): Long; fun monotonicMs(): Long; val monotonicVcetneSpanku: Boolean get() = false }

/**
 * v3.10 [F7, ODCHYLKA `16` v3.9, `28` kap. 18]: `CertifikatProvider.aktivni()` a `StavKlice` jsou nahrazeny.
 * Certifikát (id, platnost, otisk, alias) je jen z DB; z platformy jen podepisovač. Typy výsledku (klíč dočasně
 * nedostupný – iOS −25308, Android isTransientFailure API 33+ (D-f); klíč chybí) se hlásí výjimkou z `podepisovac`
 * a core ji mapuje na `LOKALNI_CHYBA` (`28` kap. 4.2); podepisovač vzniká pro každý pokus znovu, přesný tvar aliasu (`AliasKlice`: prefix + otisk16) podle prostředí DB.
 */
fun interface UlozisteKlicu { fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner }

interface EetOdesilac {
    val prostredi: EetEnvironment                    // endpoint výhradně z EetEnvironment
    fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): SignedMessage
    suspend fun odesli(zprava: SignedMessage, timeoutMs: Long): OdeslaniVysledek
}
fun interface EetOdesilacFactory { fun vytvor(prostredi: EetEnvironment): EetOdesilac }

/** Keystore/Keychain ThisDeviceOnly, mimo DB a zálohu (N-2). */
sealed interface Trezor<out T> {
    data class Nalezeno<T>(val hodnota: T) : Trezor<T>
    data object Chybi : Trezor<Nothing>
    data class Nedostupny(val kod: Int) : Trezor<Nothing>
}
interface ZarizeniTrezor {
    /** iOS: Keychain item (AfterFirstUnlockThisDeviceOnly); Android: existence aliasu eet-instalace-{prostredi}-{uuid}. */
    fun znackaInstalace(prostredi: EetEnvironment): Trezor<String>
    fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean
    val podporujeStavRady: Boolean                   // iOS true (Keychain přežije přeinstalaci), Android true podle [K6 A] (soubor mimo DB, PR 7)
    val prechodneKody: Set<Int>                      // výchozí ∅; Android (PR 7a) `{KOD_KEYSTORE_PRECHODNY}` pro [K5 A]; prázdná = každý kód „neočekávaný“
    fun odlozVadnyStav(prostredi: EetEnvironment): Boolean = false   // PR 7a: cesta opravy `KOD_TREZOR_VADNY`, přejmenuje `…vadny-<epoch s>`, nikdy nemaže (`32` kap. 3.4)
    val produkcni: Boolean get() = false             // PR 7a: jen skutečný trvalý trezor zařízení; PRODUKCE s `false` se bez I/O neotevře
    fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>>    // všechny uložené (rok, Z, posledni), nejvýš 27; jen PRODUKCE
    fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean   // volá jen `StavRadyTrezor` (PR 5a), jen PRODUKCE; core v kroku 7 ne
    fun casFs(prostredi: EetEnvironment): Trezor<Long>               // [P1 A] poslední ověřený čas FS (`dat_prij`), jen PRODUKCE; abstraktní, bez výchozí implementace
    fun ulozCasFs(prostredi: EetEnvironment, datPrij: Long): Boolean  // zapisuje jen v PRODUKCI, při prvním zaslání a ověřeném podpisu odpovědi; podmínka od PR 8: platné měření s |o| + n ≤ 300 s (ne ±600 s; `28` kap. 13, `29` kap. 1.4), jen přes `StavRadyTrezor` / `ZapisCasuFs` (Z14c)
    fun existujeAlias(alias: String, instalace: String): Trezor<Boolean>  // bez načtení klíče; Android `instalace` nepoužije
}
data class StavRady(val rok: Int, val z: Int, val posledni: Long)   // rok 2026..2099, Z 1..9, posledni 1..9 999 999
const val KOD_VYJIMKA_TREZORU: Int = Int.MIN_VALUE
// Kódy platformy (PR 7a, `Platforma.kt`): KOD_TREZOR_IO −1001, KOD_TREZOR_VADNY −1002, KOD_KEYSTORE_PRECHODNY −1003 (isTransientFailure, API 33+), KOD_KEYSTORE −1004, KOD_TREZOR_NEPODPOROVAN −1005 (na iOS po PR A `52` už nenastává; trezor ve větvi `feat/ios-platforma`).
// Android trezor (PR 7a, `32` kap. 3): značka = alias v AndroidKeyStore (HMAC-SHA256 `PURPOSE_SIGN`, nepoužívá se); stav řady a čas FS = soubor `noBackupFilesDir/trezor/stav-{produkce|playground}.v1` se součtem SHA-256;
// čas FS mimo 1 767 222 000 ≤ c < 4 102 441 200 s → false (čtení i zápis); oprava `PokladnaCore.opravTrezor()` (NonCancellable, po Ok krok 7 znovu, maxima přidělená v běhu se zapíší do nového souboru).
// Smlouva doplněná v PR 2b/2c (22 kap. 2.2; skutečný trezor PR 7, v 2b/2c jen fake):
//  - ulozZnackuInstalace NAHRADÍ předchozí značku prostředí (Android: založí nový alias, ostatní eet-instalace-{prostredi}-* smaže);
//  - znackaInstalace při více aliasech vrátí nejnovější, nebo Chybi, nikdy výjimku;
//  - Nedostupny(−25308) = ERR_SEC_INTERACTION_NOT_ALLOWED (konstanta v core);
//  - [PR 2c, `24` kap. 2.2 – závazná smlouva pro PR 7, podmínka merge = podtřída `ZarizeniTrezorKontrakt` na zařízení]:
//    · žádná metoda nehází výjimku (core ji obalí třídou `BezpecnyTrezor`: každý Throwable kromě zrušení korutiny → Nedostupny(KOD_VYJIMKA_TREZORU), u zápisu false);
//    · stavyRady vrací VŠECHNY uložené položky (nejvýš 27); neplatná položka → Nedostupny; bez podpory → Nalezeno(∅) a ulozStavRady false;
//    · ulozStavRady: serializovaný read-modify-write, přidá nebo zvýší (rok, Z), nikdy nesníží; NIC se nemaže podle roku
//      (posunuté hodiny nesmí smazat historii), strop 27: při překročení odpadne [ODCHYLKA `24` 2.2; `25` 0.8]
//      podle roku (minulé, budoucí nejvzdálenější, rok − 1; rok položky nikdy), v rámci téhož roku dříve založená;
//      nečitelné úložiště se nepřepisuje; vadná položka nezpůsobí trvalou blokaci;
//      jen PRODUKCE; krok 7 ji nikdy nevolá (kontrola Z14c);
//    · ulozZnackuInstalace s hodnotou, která není UUID → false; existujeAlias mimo vzor eet-<prostředí>-<16 hex> → Nalezeno(false);
//    · existujeAlias: Android containsAlias, iOS SecItemCopyMatching bez kSecReturnData; při [K2 A] na iOS true jen s `instalace` v kSecAttrGeneric (jen proti přeinstalaci, klon nechrání);
//    · iOS: AfterFirstUnlockThisDeviceOnly, Synchronizable=false, bez sdílené access group, service podle prostředí; Android: značka = alias bez autentizace a StrongBox, stav řady v souboru mimo DB ([K6 A]: atomický zápis, noBackupFilesDir, dataExtractionRules).
//  - Spotřebitelé stavů (krok 7, kontrolaHodin v PR 5) musí počítat s osamělým odlehlým rokem (kap. 6.2).

interface PlanovacOdesilani {
    fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration)   // jedinečné jméno práce pro každé prostředí
    fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long)  // pro PLAYGROUND potlačeno
    fun zrusUpozorneni(prostredi: EetEnvironment)
}
interface Konektivita { val dostupna: Flow<Boolean> }
data class PolitikaProstredi(val povolena: Set<EetEnvironment>)
```

### 3.5 Otevření DB (`PokladnaCore.otevri`)

API je dostupné až po posledním kroku (K3). Kroky:

1. **Dostupnost (N-1).** `isProtectedDataAvailable` se **nepoužívá**: vrací `false` při každém zamčení (třída Complete), takže BG task se zamčeným telefonem by DB nikdy neotevřel. Místo toho se zkouší skutečný přístup:
   - (a) přečíst `trezor.znackaInstalace` (Keychain s třídou AfterFirstUnlock); `Nedostupny(−25308)` vede na `NedostupnaDoOdemceni`;
   - (b) ověřit čitelnost adresáře DB (soubory mají `CompleteUntilFirstUserAuthentication`);
   - (c) otevřít DB.

   I/O chyby (`SQLITE_IOERR*`, `SQLITE_CANTOPEN`, `SQLITE_PERM`, `SQLITE_AUTH`, `EPERM`) vedou na iOS na `NedostupnaDoOdemceni`, jinde na `ChybaIo`. **[Q9 A, PR 2b]:** `shared` předá `chranenaDataDostupna(): Boolean?` (jen upřesnění, ne sonda); `true` + I/O chyba → `ChybaIo`, jinak `NedostupnaDoOdemceni`. **Nikdy** se nic nepřejmenovává a nevrací se `Chybi`. BG task skončí, aplikace čeká na `protectedDataDidBecomeAvailable`.

   Android: aplikace není direct-boot aware, takže DB v úložišti chráněném heslem je dostupná po prvním odemčení.
   **Krok 1a (PR 2c, `24` nález 14):** výjimka z `znackaInstalace` se obalem převede na `Nedostupny(KOD_VYJIMKA_TREZORU)` (dřív `NeocekavanaChyba`, která zastavila i doslání).
   **PR 7a:** PRODUKCE se `ZarizeniTrezor.produkcni == false` se **neotevře** (odmítnutí bez I/O, jistič proti náhradě trezoru; `32` kap. 3.1, O-8a-2); playground ho nevyžaduje. Kroky otisku `sqlite_master` (před migrací, 6c) přibudou v PR 7b.
   **Pořadí kroků v kódu** je v `22` kap. 3.1 (`Chybi` se zjišťuje před otevřením, identita DB před migrací, `povolitZalozeni` v `ZalozeniDb`, mapování výjimek `22` kap. 4).
   **Předkontrola souborů (PR 1, společná pro všechny platformy, před otevřením, bez zápisu):** vadný stav je soubor chybějící nebo 0 B s `-wal` > 0 B (rollback `-journal` k prázdné DB nic nenese a vzniká běžně při založení), soubor 1–99 B, neplatná hlavička SQLite, záporná nebo novější `user_version`. Nic se nepřejmenuje ani nezapíše; PR 2b výsledek mapuje na `OtevreniVysledek` (`Poskozena`, `NovejsiSchema`, `Chybi`).
2. **Poškození (K-1, N-3).** `Poskozena` vznikne jen ze tří příčin:
   - existuje příznak `pokladna-<prostredi>.poskozena` (soubor mimo DB) z minulého běhu;
   - otevření skončilo `SQLITE_CORRUPT`/`SQLITE_NOTADB`;
   - selhal `quick_check` (krok 4).

   Pak se soubor (+ `-wal`, `-shm`, `-journal`) přejmenuje na `….db.poskozena-<čas>` (nikdy se nemaže), smaže se příznak a vrátí se `Poskozena`. Příznak je atomický žurnál odložení (`22` kap. 6.3): `.tmp` + přejmenování, přechod jen `ZJISTENO → ODKLADANI`, pád mezi kroky dokončí další otevření.

   **Příznak ze `ZJISTENO` se [Q1 A, 13. 12. 2026] neodkládá slepě:** `integrity_check` přes spojení jen pro čtení bez správy schématu a bez zápisu. Projde → pokračovat, jednorázové upozornění `PoskozeniNepotvrzeno(false)` a `udalost(POSKOZENI_NEPOTVRZENO)` (nový `TypUdalosti`); příznak se smaže až po commitu události. **≥ 2× nepotvrzené poškození za 30 dní** → trvalé upozornění `PoskozeniNepotvrzeno(true)` odvozené z `udalost` při každém otevření (nejde potvrdit, zmizí samo), nabídka odložení v UI je požadavek PR 5/7. Selže-li kontrola, nižší `user_version` nebo trvalá chyba čtení (`22` kap. 2.1) → odložit; jiná I/O chyba → `ChybaIo`, příznak zůstane.

   **Za běhu:** Android `onCorruption` (výchozí implementace soubor maže!) se přepíše, stejně jako reakce na `SQLITE_CORRUPT` na všech platformách. Za běhu se **jen** zapíše příznak, zavře DB a `PokladnaCore`, `zdravi = POSKOZENA` a UI zastaví prodej i frontu viditelnou chybou. Soubor se přejmenuje až v tomto kroku při dalším otevření.
3. **Pragmy (N8, D-e).**
   - **Android:** `setWriteAheadLoggingEnabled(true)` **před otevřením** (jinak framework při každém otevření 2× přepíná žurnál a zapisuje hlavičku i do poškozené DB); `allowDataLossOnRecovery(false)`; framework zakládá `android_metadata` (tolerováno, mimo objekty schématu). `onConfigure`: `setForeignKeyConstraintsEnabled(true)`, `enableWriteAheadLogging()`; `onOpen`: `PRAGMA synchronous=FULL`, `PRAGMA recursive_triggers=ON`; od PR 2b se `synchronous` a `recursive_triggers` nastavují přes `execPerConnectionSQL` (API 30, v `onConfigure`), takže je obnoví každé nově vytvořené spojení (drift pragmat na zařízení, `09` kap. 6). `OpenParams` přes androidx helper dostupné nejsou.
   - **iOS:** `DatabaseConfiguration.Extended(foreignKeyConstraints = true, synchronousFlag = FULL)` + PRAGMA; `fullfsync = ON` a `checkpoint_fullfsync = ON` na každém spojení (O4, 26. 12. 2026), zpětně čtené spolu s ostatními.
   - **JVM:** `Properties`.
   - **Všude zpětné čtení** `foreign_keys=1`, `journal_mode=wal`, `synchronous=2`, `recursive_triggers=1`, při neshodě `NevhodnaPlatforma`. Ověřeno instrumentovaně na Androidu 12 a 15 (`09` S7). Kontrola za běhu (D2 = B1, **PR 2b hotovo**): `ZapisDb.zapisovaTransakce { }` přečte pragmy v transakci, při neshodě je obnoví (`execPerConnectionSQL` na Androidu, jinde pragmy mimo transakci) a jednou zopakuje, jinak `NevhodnaPlatforma` (`22` kap. 10).
4. **`quick_check` (N9).** Při spuštění po příznaku nebo po migraci synchronně, jinak hned po otevření na pozadí. Selhání se řeší jako poškození za běhu (krok 2). Na roční vzorku dat změřit; je-li < 100 ms, smí běžet vždy synchronně (`06` kap. 11: start < 2 s).

   **Pravidlo (13. 12. 2026, rozhodnutí autora; upřesněno 13. 12. 2026 po review oponenta V1):** pragmy nad schématem se v produkci čtou **jen uvnitř transakce** (na Androidu = primární spojení poolu) přes produkční pomocník `PragmySchematu` (analogie testovacího `SqlDriver.pragma`). Povinně pro `table_info`, `index_list`, `foreign_key_list` a `foreign_key_check`. Důvod: na Androidu 12 (SQLite 3.32) tyto pragmy na čtecím spojení WAL po DDL na jiném spojení (založení, migrace) vracejí výsledek podle zastaralého schématu – `table_info` prázdné, `foreign_key_check` **falešně bez porušení** (ověřeno na AVD API 31, PR `fix/core-api31-testy`).

   **Výjimka: `quick_check` a `integrity_check`.** Ověřují schema cookie a při změně schématu se připraví znovu, proto na API 31 vracejí správný výsledek i na čtecím spojení. Povinná transakce by je naopak poškodila: na Androidu (`BEGIN IMMEDIATE` na primárním spojení) i na iOS by blokovala prodej po celou dobu kontroly, a čerstvé spojení jen pro čtení na Androidu < 35 transakci neumí (`BEGIN EXCLUSIVE` → `SQLITE_READONLY`). Proto:
   - **synchronní `quick_check` po migraci** jde přes pomocník v transakci (běží před zpřístupněním API, prodej neblokuje);
   - **kontrola na pozadí** běží na čtecím spojení (ve WAL zápisy neblokuje);
   - **`integrity_check` po příznaku** ([Q1 A]) běží na čerstvém spojení jen pro čtení před otevřením, mimo pravidlo.
   - **`foreign_key_check` nad zálohovým snímkem** (`41` kap. 3.2) běží na čerstvém čtecím spojení bez transakce; důvod pravidla (zastaralé schéma po DDL na jiném spojení) tu nenastává, protože snímek už nikdo nemění.

   Čtení ostatních pragmat nad schématem mimo pomocník je chyba (hlídá test `PragmySchematuTest`).
5. **Verze.** `user_version` > kód vede na `NovejsiSchema`. Nižší verze: snímek `VACUUM INTO ….db.pred-migraci-v<N>` (podrobnosti kap. 8, `22` kap. 7), pak `Schema.migrate` v transakci a `udalost(MIGRACE)`; chyba SQL v migraci → `MigraceSelhala` (rollback, snímek zůstává). Identita DB (`db_info`: prostředí, režim) se ověřuje **před** migrací (háček `overIdentitu`), bez zápisu a bez snímku.
6. **Prostředí.** `Chybi` jen tehdy, když soubor prokazatelně neexistuje a adresář je čitelný. Produkční DB se **nezakládá potichu**: onboarding se zeptá na předchozí používání (obnova) a na Z. Debug a `JEN_OVERENI` se zakládají rovnou (`Zalozeni.ZALOZIT`; `zalozeno` se odvozuje ze skutečného volání `zaloz()`, `povolitZalozeni`). `db_info.prostredi` ≠ očekávané vede na `NesouladProstredi`, `rezim` ≠ očekávaný na `NesouladRezimu` ([Q2 A], i u instance z registru).
7. **Klon a restart řady (N-2, N7) – PR 2c hotovo** (`24`, nahrazuje `22` kap. 8; odchylky implementace `24` kap. 0.5). Mezi `POSKOZENI_NEPOTVRZENO` a krokem 8; vyhodnotí se podle `24` kap. 4 (souhrn kap. 6.6.1). Výsledkem je `rozhodnutiZarizeni` (v PRODUKCI blokuje prodej v PR 5, frontu nikdy), nikdy změna dat tržeb a řad. Zapisuje se jen značka instalace a audit `udalost` (`KLON_INSTALACE(zjisteno)` při K2 A, `TREZOR_NEDOSTUPNY`, `TREZOR_ZNACKA_OBNOVENA`, `ROZHODNUTI_ZARIZENI`). Potlačení jen u `CIZI_ZNACKA` (podklad s hodnotou vázanou na zařízení). Odložené DB se čtou jen v `nactiVolbuZ` (zpevněně, `24` kap. 5.3), ne při otevření. V PLAYGROUNDU (`PLNY` i `JEN_OVERENI`) bez rozhodnutí, jen se zapíše chybějící značka. Při `Nedostupny` se detekce přeskočí (neúplný běh) a zapíše `udalost` nejvýš 1× za 24 h.
8. **Obnova po pádu (PR 2b hotovo).** `prerusitBezici` + `udalost(PRERUSENY_POKUS)` za každý pokus (další pokus má `prvni_zaslani = 0`). Nedokončená QR rezervace → trvalé upozornění `NedokoncenaQr`; odložené soubory → trvalé `OdlozeneDb` (v produkci kritické). Obě se odvozují při každém otevření z disku a z DB.
9. Vrátit `Ok`. `shared` spustí `fronta.zpracuj(START)`.

---

## 4. Datový model a schéma v1

### 4.1 Mapování `06` kap. 12.1 na tabulky

| Entita (12.1) | Tabulka | Fáze | Poznámka |
|---|---|---|---|
| – | `db_info` | 2 | prostředí a režim DB, UUID instalace |
| `Prodejce` | `prodejce` | 2 | údaje pro účtenku, IBAN pro QR |
| `Pokladna` | `pokladna` | 2 | EIČ, EJ, `id_pokl`, Z, mezní doba |
| `Certifikat` | `certifikat` | 2 | alias, DER, vydavatel, OID, platnost, otisk. **Klíč nikdy.** |
| `CiselnaRada` | `ciselna_rada`, `cislo_dokladu`, `rezervace_qr`, `rezervace_polozka` | 2 | včetně propadlých čísel a QR rezervací |
| `Trzba` | `trzba` | 2 | VS = `porad_cis` |
| `Polozka` | `polozka` | 2 | `predvolba_id` ve fázi 4, `ext_*` v2 |
| `PokusOdeslani` | `pokus_odeslani`, `varovani` | 2 | |
| – | `udalost` | 2 | audit, append-only |
| – | `nastaveni` | 2 | UI preference |
| – | `predvolba`, `vydana_uctenka`, `uzaverka` | 4 | stále v1 |

### 4.2 Konvence

- Částky v haléřích, časy v sekundách od epochy, výčty `TEXT` + CHECK, booleany 0/1. `AUTOINCREMENT` u tabulek, na které odkazuje export nebo záloha.
- **Žádné konfliktní klauzule u evidence** (`INSERT OR REPLACE`, `REPLACE INTO`, `OR IGNORE/FAIL/ROLLBACK`, `DO NOTHING`, `RAISE(IGNORE)`), konfigurace jen `ON CONFLICT (…) DO UPDATE` v `Konfigurace.sq`. Hlídá to `tools/ci/kontrola-sql.sh` v CI (vzory Z1–Z11: i Android `CONFLICT_*`/`insertWithOnConflict`/`replaceOrThrow`, spojování řetězců, pragmata `ignore_check_constraints`/`writable_schema`/`defer_foreign_keys`, `foreign_keys=`/`recursive_triggers=` mimo `*DriverFactory.kt`, `TEMP TRIGGER`, `DROP TABLE/TRIGGER/INDEX` a `ALTER TABLE … RENAME/DROP` mimo povolené `.sqm`) a testy `SchemaSnimekTest` a `ZadneReplaceTest` (R-1). O zakázaném SQL psát v `.kt` komentář jen na samostatný řádek (komentář za kódem kontrola neodstraní).
- **Komentáře jen nad příkazem (S2):** komentář `--` uvnitř `CREATE` se uloží do `sqlite_master` (hlídá `SchemaSnimekTest`).
- **V triggerech jen `SELECT RAISE(ABORT, '…')` s volitelným `WHERE`**, žádné DML a jen `BEFORE`; rekurze triggerů tak nemůže vzniknout (hlídá `SchemaSnimekTest`). `NEW`/`OLD` malými písmeny (sql-psi).
- **Fail-closed stráže (N1):** podmínka stráže je zapsaná tak, aby NULL z poddotazu (chybějící `db_info`, číslo, tržba) vedl na `RAISE`: `IS NOT`, `NOT EXISTS`, `coalesce`. Nepoužívat `IS DISTINCT FROM` (3.39) ani `format()` (3.38).
- **Částečné indexy (S4):** dotazy musí mít podmínku indexu ve `WHERE` literálem (`stav_eet = 'CEKA'`, `stav = 'PROBIHA'`), ne parametrem, jinak SQLite index nepoužije.
- **BEFORE triggery běží před NOT NULL, CHECK, UNIQUE a FK; pořadí více triggerů na tutéž událost není dané (S8).** Testy proto mění jednu vlastnost platného řádku a tam, kde reaguje víc triggerů, přijímají kteroukoli zprávu.
- **N12 (v3.2) už neplatí:** stráže mazání ve fázi 2 `max(rok)` nepoužívají, evidence se nemaže vůbec (kap. 4.3, D1). Roční mazání (fáze 4) určí aktuální rok jinak (rok z `PragueTime` potvrzený v UI) a vyžaduje potvrzený export.

### 4.3 DDL – jádro (fáze 2)

**Upraveno v PR 2 (v3.3):** DDL odpovídá implementaci, zdrojem pravdy jsou soubory `.sq` v `core/src/commonMain/sqldelight/…/core/db/` (zde bez labelů a importů). Sloupce výčtů jsou v `.sq` zapsané jako `TEXT AS <Výčet>` (adaptéry `KodAdapter`, kap. 4.5); do `sqlite_master` se typ nepropisuje. Změny proti v3.2: invarianty D1–D12 a fail-closed stráže (kap. 0.0b), `duvod` z PR 3a (`DAT_PRIJ_NEPLATNY`, `STRUKTURA`, `docs/18`) a PR 3b (`SESTAVENI`, `ZASTARALA`, `docs/20`), `mezni_doba_ms BETWEEN 2000 AND 20000` (PR 3b); po review `kontrolor-eet` (v3.4) index `trzba_porad_cis`, konzistence `stav` × `kod_chyby` × `duvod` pokusu, povinné `certifikat_id`, POK pokusu 39 znaků, potvrzení jen s `test` a koncovkou `-ff` podle prostředí, formát `eic_popl` a `id_pokl` a shoda `data_xml` se sloupci.

**Schémový PR (v3.10, `28` kap. 3.2–3.3; **noční rozhodnutí kodera – potvrdit autorem**, kap. 13 O16):** DDL níže odpovídá implementaci (`.sq`, `Vycty.kt`). Hlavní změny proti v3.9:

- **Vyměnitelné triggery místo CHECK (O11 hybrid [F2]):** výčty `udalost.typ` (`udalost_typ_i/_u`), `pokus_odeslani.spoustec` (`pokus_spoustec_i/_u`), `pokus_odeslani.duvod` a konzistence `stav` × `kod_chyby` × `duvod` (`pokus_vysledek_i/_u`; fail-closed i pro NULL, bez `CASE` v těle triggeru), `cislo_dokladu.duvod_propadnuti` (`cislo_propadnuti_i/_u`, NULL povolený). Výčtové triggery `*_i/_u` jsou vždy dvojice INSERT i UPDATE (bz 5); samostatné jednosměrné triggery jsou `udalost_overeni_spojeni`, `trzba_storno` (jen INSERT) a `trzba_vazba_nemenna` (jen UPDATE vazby). **−10 CHECK** (F2 odhadoval 9; „bez důvodu“ pro `PROBIHA`/`PRERUSENO`/`PRIJATO` je nově v `pokus_vysledek`).
- **Nové triggery:** `udalost_overeni_spojeni` (O12), `trzba_odmitnuti`, `trzba_znovu_audit`; stráž certifikátu v `pokus_vznik` (aktivní certifikát s `platny_od ≤ dat_odesl` a platný ještě 10 min po `dat_odesl`). Nový index `trzba_odmitnute` (částečný, `stav_eet = 'ODMITNUTA'`; souhrn lhůt odmítnutých tržeb) a `trzba_bez_vazby` (`puvodni_porad_cis` WHERE `puvodni_trzba_id IS NULL AND typ = 'STORNO'`; limit storen po převodu N11).
- **Review schémového PR (commity `76f744a`, `1163c01`; noční rozhodnutí – potvrdit autorem, O16):** (a) `trzba_data_nemenna` je **nevyměnitelný**, bez výjimky a bez sloupců vazby; vazbu hlídá nový **vyměnitelný** `trzba_vazba_nemenna` (`UPDATE OF puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis`) s jedinou výjimkou N11; `SET` neměnného sloupce se odmítne i se stejnou hodnotou. (b) `trzba_storno` u storna s vazbou vyžaduje `puvodni_porad_cis` = číslo prodeje (i NULL se odmítne); součet storen počítá i storna už převedená podle N11 (index `trzba_bez_vazby`). (c) Storno bez vazby odmítne `puvodni_porad_cis`, které je v `cislo_dokladu` (i propadlé a rezervované) nebo je vlastním číslem storna; `JINE_ZARIZENI` povolí tvar `porad_cis` podle XSD (1–25 znaků `[0-9a-zA-Z.,:;/#_ -]`), `PRODEJ_NEDOSTUPNY` dál 10 číslic. (d) Detaily auditu (`OVERENI_SPOJENI`, `ZASAH_ODMITNUTA`, `ROCNI_MAZANI`) jen ASCII bez NUL (`length` a `GLOB` končí na NUL). (e) `ZASAH_ODMITNUTA` = `trzba=<id>;pokus=<maxId>` nebo `vse;do=<t>;pokus=<p>`; trigger `trzba_znovu_audit` hlídá poslední ukončený pokus tržby (id ≤ pokus), starý audit po znovuodmítnutí nestačí. (f) `ROCNI_MAZANI` = `rok=<Y>;trzba_max=<n>`; převést jde jen storno s id ≤ n. (g) O12: `kod` povinný jen u `OK`, `ODMITNUTO`, `DOCASNA_CHYBA`; `kod=0` právě u `OK`; kód v kanonickém tvaru −999…999. (h) Audit a `UPDATE` (znovuzařazení, převod N11) patří do **jedné transakce, audit jde první** (trigger čte poslední záznam `udalost`; viz kap. 5.3/5.4).
- **Nové sloupce `trzba`:** `duvod_bez_vazby` (`DuvodBezVazby`: `JINE_ZARIZENI`, `PRODEJ_NEDOSTUPNY`; výčet jen v triggeru `trzba_storno`) a `puvodni_porad_cis` (nepovinné; 10 číslic, u `JINE_ZARIZENI` tvar XSD; u storna s vazbou povinné a = číslo prodeje). CHECK `STORNO` hlídá jen záporné částky.
- **Výčty (`Vycty.kt`):** `DuvodPokusu` + `PRED_ODESLANIM` [F1], `PODPIS_NEOVEREN`; `Spoustec` + `CERTIFIKAT` [F3]; `TypUdalosti` + `OVERENI_SPOJENI` (O12), `ROCNI_MAZANI` (N11); nový `DuvodBezVazby`.
- **Bez `.sqm`:** do zmrazení v1 se schéma mění přímo, `1.db` je přegenerováno (kap. 8); struktura tabulek evidence se mění jen přidáním dvou sloupců `trzba` a odebráním CHECK uvedených výše.

**PR 5a (v3.8, `25` kap. 2.5, 0.8):** k jádru přibylo **10 triggerů a 3 indexy** (bez změny tabulek, sloupců a výčtů; `1.db` přegenerováno, zlatý seznam `SchemaSnimekTest` rozšířen): `rada_jen_plny`, `cislo_jen_plny` (nové řady a čísla jen v režimu `PLNY`, fail-closed bez `db_info`), `rada_od_nuly` (řada vzniká s `posledni = 0`), `cislo_z_rady` (číslo = právě zvýšené `posledni`), `rada_po_jedne` (zvýšení jen o 1 a jen s odpovídajícím číslem; s ostatními platí invariant `count(cislo_dokladu) = posledni`), `rezervace_polozka_kontrola`, `trzba_shoda_cisla` (čas a částky první tržby k číslu = čas a rezervace čísla; **[P8 A] jen první tržba k číslu**, vztah k R17 (a) viz kap. 12), `pokladna_z_audit`, `pokladna_z_audit_insert`, `db_info_instalace_audit` (změna Z, první nastavení pokladny a změna `instalace` jen s předchozím auditem; PG i produkce). Indexy `cislo_pridelen`, `pokus_prijato` (částečný, `stav = 'PRIJATO'`), `udalost_typ`. Triggery auditu lze po zmrazení vyměnit (`DROP TRIGGER` v `.sqm` se záznamem Z11, O11). Obnova ve fázi 4 přehrává řadu po jednom (kap. 6.6.2).

- **sql-psi (SQLDelight 2.4.1) rozpozná `NEW`/`OLD` v triggerech jen malými písmeny** (`new.x`, `old.x`); velkými hlásí „No table found with name NEW“. SQLite je na velikost písmen necitlivé.
- **Od schématu v2 platí `48` kap. 3:** `trzba_nemazat`, `rezervace_qr_nemazat`, `cislo_nemazat` a `rada_nemazat` pustí smazání celého ukončeného roku, ale jen s auditem `ROCNI_MAZANI` jako posledním záznamem `udalost`. Audit ověří `udalost_rocni_mazani`, opětovnému založení řady brání `rada_smazany_rok`. DDL níže a body D1 a Roční mazání popisují stav v1.
- **Evidence se ve fázi 2 nemaže vůbec (D1, Q1 a):** stráže mazání evidence jsou bez `WHEN`, potomci (`polozka`, `pokus_odeslani`, `varovani`) jdou smazat jen kaskádou (D2). Tím je odmítnut i každý REPLACE (konfliktní klauzule maže kolidující řádek, `recursive_triggers=ON`).
- **Roční mazání (fáze 4)** přidá změnou `.sq` (v1 není zmrazená, R12) s vlastním určením „aktuálního roku“ (ne `max(rok)`) a potvrzeným exportem. Pořadí: `rezervace_polozka` → `rezervace_qr` → `trzba` (storna i prodeje, potomci kaskádou) → `cislo_dokladu` → `ciselna_rada`.
- **Storno přes rok (N11):** storno z roku 2027 k prodeji z roku 2026 zablokuje smazání samotného roku 2026, protože FK `puvodni_trzba_id` je NO ACTION (ověřeno v `KaskadyTest`). **Rozhodnuto (kap. 13, O10): storno ponechat** – před smazáním roku se vazba storna převede na „bez vazby“ (N11, `trzba_vazba_nemenna`).

**`DbInfo.sq`**

```sql
-- Identita DB: prostředí a režim, UUID instalace (docs/16 kap. 4.3). Jeden neměnný řádek id = 1.
-- Řetězce jen v jednoduchých uvozovkách (SQLite 3.32 na Androidu 12, dialekt 3.30).
--
-- Pravidlo (O9): v1 není zmrazená (R12). Schéma se do zmrazení mění bez .sqm: 1.db se přegeneruje
-- (nejdřív smazat, pak :core:generateCommonMainPokladnaDbSchema) a vývojové DB se smažou.
-- DB z PR 1 (user_version = 1 jen s db_info) nejsou podporované.

CREATE TABLE db_info (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  prostredi TEXT NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  rezim TEXT NOT NULL CHECK (rezim IN ('PLNY', 'JEN_OVERENI')),
  instalace TEXT NOT NULL,
  vytvoreno INTEGER NOT NULL,
  CHECK (rezim = 'PLNY' OR prostredi = 'PLAYGROUND')
);
CREATE TRIGGER db_info_nemenne BEFORE UPDATE OF id, prostredi, rezim, vytvoreno ON db_info
BEGIN SELECT RAISE(ABORT, 'db_info je nemenne'); END;
CREATE TRIGGER db_info_jediny BEFORE INSERT ON db_info WHEN EXISTS (SELECT 1 FROM db_info)
BEGIN SELECT RAISE(ABORT, 'db_info uz existuje'); END;
CREATE TRIGGER db_info_nemazat BEFORE DELETE ON db_info
BEGIN SELECT RAISE(ABORT, 'db_info nelze smazat'); END;
```

**`Konfigurace.sq`**

```sql
-- Konfigurace (docs/16 kap. 4.3): prodejce a pokladna (jeden řádek id = 1), nastavení UI.
-- Jediné místo s ON CONFLICT: konfigurace se ukládá jen upsertem ON CONFLICT (…) DO UPDATE
-- (docs/16 kap. 4.2, kontrola SQL Z3). Komentáře jen nad příkazy (S2: komentář uvnitř CREATE
-- by se uložil do sqlite_master).

CREATE TABLE prodejce (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  jmeno TEXT NOT NULL,
  ico TEXT CHECK (ico IS NULL OR (length(ico) = 8 AND ico NOT GLOB '*[^0-9]*')),
  adresa TEXT NOT NULL,
  provozovna TEXT,
  text_paticka TEXT,
  vychozi_popis TEXT,
  iban TEXT CHECK (iban IS NULL OR length(iban) BETWEEN 15 AND 34),
  qr_zprava TEXT CHECK (qr_zprava IS NULL OR (instr(qr_zprava, '*') = 0 AND length(qr_zprava) <= 60)),
  zmeneno INTEGER NOT NULL
);

-- eic_popl = CZ + 8–10 číslic, id_pokl = string20 z XSD [0-9a-zA-Z.,:;/#\-_ ] (EetValidation; v GLOB je - na konci třídy).
CREATE TABLE pokladna (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  eic_popl TEXT NOT NULL CHECK (substr(eic_popl, 1, 2) = 'CZ' AND length(eic_popl) BETWEEN 10 AND 12
                                 AND substr(eic_popl, 3) NOT GLOB '*[^0-9]*'),
  id_jednotky INTEGER NOT NULL CHECK (id_jednotky BETWEEN 1 AND 999999999),
  id_pokl TEXT NOT NULL CHECK (length(id_pokl) BETWEEN 1 AND 20 AND id_pokl NOT GLOB '*[^0-9a-zA-Z.,:;/#_ -]*'),
  cislo_zarizeni INTEGER NOT NULL CHECK (cislo_zarizeni BETWEEN 0 AND 9),
  mezni_doba_ms INTEGER NOT NULL CHECK (mezni_doba_ms BETWEEN 2000 AND 20000),
  zmeneno INTEGER NOT NULL
);

-- Z = 0 právě v playgroundu (R8). Fail-closed (S7, N1): bez db_info se odmítne každé Z.
CREATE TRIGGER pokladna_z_insert BEFORE INSERT ON pokladna
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (prostredi = 'PLAYGROUND') = (new.cislo_zarizeni = 0))
BEGIN SELECT RAISE(ABORT, 'cislo zarizeni neodpovida prostredi'); END;

CREATE TRIGGER pokladna_z_update BEFORE UPDATE OF cislo_zarizeni ON pokladna
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (prostredi = 'PLAYGROUND') = (new.cislo_zarizeni = 0))
BEGIN SELECT RAISE(ABORT, 'cislo zarizeni neodpovida prostredi'); END;

CREATE TABLE nastaveni (klic TEXT NOT NULL PRIMARY KEY, hodnota TEXT NOT NULL);
```

Validace v aplikaci:

- **EIČ** (K5) podle formátu z XSD + kontrolní součet:
  - 8 číslic = IČO, mod 11;
  - 10 číslic = RČ, mod 11;
  - 9 číslic = RČ před rokem 1954 nebo VČP, jen formát.
- **IBAN** mod 97. Změna vyžaduje PIN a zapíše `udalost(ZMENA_PRODEJCE)`.
- **PIN** se v DB neukládá.

**`Certifikat.sq`**

```sql
-- Certifikáty (docs/16 kap. 4.3, 5.10). Jen veřejná část a metadata, klíč nikdy (je v AndroidKeyStore
-- / iOS Keychain pod `alias`). Alias = eet-{pg|prod}-{otisk16}; vydavatel = issuer DN,
-- vydavatel_aki = authorityKeyIdentifier (hex), root_otisk = otisk kořene z řetězce .p12 (N-4),
-- politika_oid = doplňkový znak prostředí.
-- Evidence: neměnná a nesmazatelná (D2, D5); jediná měnitelná vlastnost je `aktivni`.

CREATE TABLE certifikat (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  alias TEXT NOT NULL UNIQUE CHECK (alias GLOB 'eet-*'),
  der BLOB NOT NULL CHECK (length(der) BETWEEN 300 AND 8192),
  otisk_sha256 TEXT NOT NULL UNIQUE CHECK (length(otisk_sha256) = 64 AND otisk_sha256 NOT GLOB '*[^0-9a-f]*'),
  subjekt TEXT NOT NULL,
  eic TEXT,
  vydavatel TEXT NOT NULL,
  vydavatel_aki TEXT,
  root_otisk TEXT,
  politika_oid TEXT,
  platny_od INTEGER NOT NULL,
  platny_do INTEGER NOT NULL,
  importovan INTEGER NOT NULL,
  aktivni INTEGER NOT NULL DEFAULT 0 CHECK (aktivni IN (0, 1)),
  CHECK (platny_do > platny_od)
);

CREATE UNIQUE INDEX certifikat_jeden_aktivni ON certifikat (aktivni) WHERE aktivni = 1;

CREATE TRIGGER certifikat_nemenny
BEFORE UPDATE OF alias, der, otisk_sha256, subjekt, eic, vydavatel, vydavatel_aki, root_otisk,
                 politika_oid, platny_od, platny_do, importovan ON certifikat
BEGIN SELECT RAISE(ABORT, 'certifikat je nemenny'); END;

-- D5: UPDATE OF jde obejít přes SET rowid = (rowid je alias id)
CREATE TRIGGER certifikat_id_nemenne BEFORE UPDATE ON certifikat WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id certifikatu je nemenne'); END;

-- D2: na certifikát odkazují pokusy; mazání (i přes REPLACE) se odmítne vždy
CREATE TRIGGER certifikat_nemazat BEFORE DELETE ON certifikat
BEGIN SELECT RAISE(ABORT, 'certifikat nelze smazat'); END;

-- D12 (Q2): alias odpovídá prostředí DB; fail-closed i bez db_info. Skutečné prostředí
-- certifikátu (vydavatel) ověřuje N-4 v PR 4; alias eet-instalace-* sem nepatří.
CREATE TRIGGER certifikat_prostredi BEFORE INSERT ON certifikat
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (
  (prostredi = 'PLAYGROUND' AND new.alias GLOB 'eet-pg-*') OR (prostredi = 'PRODUKCE' AND new.alias GLOB 'eet-prod-*')))
BEGIN SELECT RAISE(ABORT, 'certifikat neodpovida prostredi databaze'); END;

-- `31` kap. 5.2 a 14 (autor schválil PR 4 15. 12. 2026): aktivace jen s auditem jako oprávněním (vzor
-- pokladna_z_audit) – aktivni 0 → 1 jen když posledním záznamem udalost je CERTIFIKAT_AKTIVACE s detailem
-- začínajícím 'id=<id>;' (tvar hlídá udalost_certifikat_detail). Nevyměnitelný (Z11).
CREATE TRIGGER certifikat_aktivace_audit BEFORE UPDATE OF aktivni ON certifikat
WHEN new.aktivni IS NOT old.aktivni AND new.aktivni IS NOT 0
 AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.id = (SELECT max(id) FROM udalost) AND u.typ = 'CERTIFIKAT_AKTIVACE'
                 AND substr(u.detail, 1, length('id=' || new.id || ';')) = 'id=' || new.id || ';')
BEGIN SELECT RAISE(ABORT, 'aktivace certifikatu bez auditu'); END;

-- `31` kap. 5.2: certifikát vzniká neaktivní a aktivuje se UPDATE s auditem (v BEFORE INSERT není id řádku
-- s AUTOINCREMENT známé, audit by nešel svázat). Fail-closed i pro NULL. Nevyměnitelný (Z11).
CREATE TRIGGER certifikat_vznik_neaktivni BEFORE INSERT ON certifikat
WHEN new.aktivni IS NOT 0
BEGIN SELECT RAISE(ABORT, 'certifikat vznika jen neaktivni'); END;
```

**`CiselnaRada.sq`**

```sql
-- Číselná řada RRZNNNNNNN (docs/16 kap. 4.3, 6; R8). Evidence: ve fázi 2 se nemaže vůbec (D1, Q1 a);
-- roční mazání s exportem přidá fáze 4 změnou .sq. Pořadí ročního mazání (fáze 4):
-- rezervace_polozka → rezervace_qr → trzba → cislo_dokladu → ciselna_rada.

CREATE TABLE ciselna_rada (
  rok INTEGER NOT NULL CHECK (rok BETWEEN 2026 AND 2099),
  zarizeni INTEGER NOT NULL CHECK (zarizeni BETWEEN 0 AND 9),
  posledni INTEGER NOT NULL CHECK (posledni BETWEEN 0 AND 9999999),
  PRIMARY KEY (rok, zarizeni)
);

CREATE TRIGGER rada_neklesa BEFORE UPDATE OF posledni ON ciselna_rada
WHEN (new.posledni >= old.posledni) IS NOT 1
BEGIN SELECT RAISE(ABORT, 'ciselna rada nesmi klesnout'); END;

-- D8 (M4): identita řady (rok, Z) je neměnná
CREATE TRIGGER rada_identita_nemenna BEFORE UPDATE OF rok, zarizeni ON ciselna_rada
BEGIN SELECT RAISE(ABORT, 'identita rady je nemenna'); END;

-- D8: Z = 0 právě v playgroundu, fail-closed i bez db_info (jako pokladna_z_insert)
CREATE TRIGGER rada_z_prostredi BEFORE INSERT ON ciselna_rada
WHEN NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND (prostredi = 'PLAYGROUND') = (new.zarizeni = 0))
BEGIN SELECT RAISE(ABORT, 'rada neodpovida prostredi'); END;

-- D1: bez výjimky pro starší roky (uzavírá REPLACE i chybu max(rok), N12)
CREATE TRIGGER rada_nemazat BEFORE DELETE ON ciselna_rada
BEGIN SELECT RAISE(ABORT, 'radu nelze smazat'); END;

CREATE TABLE cislo_dokladu (
  porad_cis TEXT NOT NULL PRIMARY KEY,
  rok INTEGER NOT NULL,
  zarizeni INTEGER NOT NULL,
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999999),
  ucel TEXT AS UcelCisla NOT NULL CHECK (ucel IN ('HOTOVE', 'QR', 'STORNO')),
  stav TEXT AS StavCisla NOT NULL CHECK (stav IN ('REZERVOVANO', 'POUZITO', 'PROPADLO')),
  pridelen INTEGER NOT NULL,
  uzavren INTEGER,
  duvod_propadnuti TEXT AS DuvodPropadnuti,   -- výčet v triggerech cislo_propadnuti_i/_u (O11)
  UNIQUE (rok, zarizeni, poradi),
  FOREIGN KEY (rok, zarizeni) REFERENCES ciselna_rada (rok, zarizeni),
  CHECK (porad_cis = printf('%02d%d%07d', rok % 100, zarizeni, poradi)),
  CHECK ((stav = 'REZERVOVANO') = (uzavren IS NULL)),
  CHECK ((stav = 'PROPADLO') = (duvod_propadnuti IS NOT NULL)),
  CHECK (stav != 'REZERVOVANO' OR ucel = 'QR')
);

CREATE UNIQUE INDEX cislo_jedna_rezervace ON cislo_dokladu (stav) WHERE stav = 'REZERVOVANO';

-- O11 [F2]: výčet duvod_propadnuti ve vyměnitelných triggerech (INSERT i UPDATE); NULL povolený
-- (shodu se stavem PROPADLO drží CHECK výše)
CREATE TRIGGER cislo_propadnuti_i BEFORE INSERT ON cislo_dokladu
WHEN new.duvod_propadnuti IS NOT NULL AND new.duvod_propadnuti NOT IN ('ZRUSENO', 'NEDOKONCENO', 'OBNOVA_ZALOHY')
BEGIN SELECT RAISE(ABORT, 'duvod propadnuti mimo vycet'); END;
-- cislo_propadnuti_u: totéž BEFORE UPDATE

CREATE TRIGGER cislo_identita_nemenna
BEFORE UPDATE OF porad_cis, rok, zarizeni, poradi, ucel, pridelen ON cislo_dokladu
BEGIN SELECT RAISE(ABORT, 'identita cisla je nemenna'); END;

CREATE TRIGGER cislo_konecny_stav BEFORE UPDATE OF stav, uzavren, duvod_propadnuti ON cislo_dokladu
WHEN old.stav IS NOT 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'cislo dokladu je uzavrene'); END;

-- D1: bez výjimky (ani REZERVOVANO, ani starší rok)
CREATE TRIGGER cislo_nemazat BEFORE DELETE ON cislo_dokladu
BEGIN SELECT RAISE(ABORT, 'cislo nelze smazat'); END;

-- QR rezervace (R-c, N3): castka_qr = částka v QR (jen část převodem), celkem = celá tržba
CREATE TABLE rezervace_qr (
  porad_cis TEXT NOT NULL PRIMARY KEY REFERENCES cislo_dokladu (porad_cis),
  castka_qr INTEGER NOT NULL CHECK (castka_qr > 0),
  celkem INTEGER NOT NULL,
  CHECK (celkem >= castka_qr)
);

-- D4: rezervace vzniká jen k rezervovanému číslu s účelem QR
CREATE TRIGGER rezervace_qr_vznik BEFORE INSERT ON rezervace_qr
WHEN NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE porad_cis = new.porad_cis AND stav = 'REZERVOVANO' AND ucel = 'QR')
BEGIN SELECT RAISE(ABORT, 'rezervace jen k rezervovanemu cislu QR'); END;

-- D-c
CREATE TRIGGER rezervace_qr_nemenna BEFORE UPDATE ON rezervace_qr
BEGIN SELECT RAISE(ABORT, 'rezervace je nemenna'); END;

-- D1
CREATE TRIGGER rezervace_qr_nemazat BEFORE DELETE ON rezervace_qr
BEGIN SELECT RAISE(ABORT, 'rezervaci nelze smazat'); END;

CREATE TABLE rezervace_polozka (
  porad_cis TEXT NOT NULL REFERENCES rezervace_qr (porad_cis) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL,
  mnozstvi_tisicin INTEGER NOT NULL,
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,
  PRIMARY KEY (porad_cis, poradi)
);

-- D3: položky vznikají jen k rezervovanému číslu
CREATE TRIGGER rezervace_polozka_vznik BEFORE INSERT ON rezervace_polozka
WHEN (SELECT stav FROM cislo_dokladu WHERE porad_cis = new.porad_cis) IS NOT 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'polozky jen k rezervovanemu cislu'); END;

-- D3
CREATE TRIGGER rezervace_polozka_nemenna BEFORE UPDATE ON rezervace_polozka
BEGIN SELECT RAISE(ABORT, 'polozky rezervace jsou nemenne'); END;

-- D3: smazat jen po uzavření čísla (T2a, T2b: nejdřív pouzitRezervaci/propadnout, pak smazat)
CREATE TRIGGER rezervace_polozka_nemazat BEFORE DELETE ON rezervace_polozka
WHEN (SELECT stav FROM cislo_dokladu WHERE porad_cis = old.porad_cis) IS 'REZERVOVANO'
BEGIN SELECT RAISE(ABORT, 'polozky aktivni rezervace nelze smazat'); END;
```

**`Trzba.sq`**

```sql
-- Tržby (docs/16 kap. 4.3, 5). data_xml = <v4:Data> serializované jednou, autoritativní a neměnné
-- (CLAUDE.md, EET – pravidla). Evidence: ve fázi 2 se nemaže (D1).
-- CHECK shody data_xml se sloupci: atributy eic_popl, id_jednotky, id_pokl, porad_cis, celk_trzba
-- (EetXml.dataAttributes, EetFormat.amount; povolené znaky se neescapují). dat_trzby kontroluje aplikace.
-- Dotazy fronty (PR 6) musí mít podmínku částečného indexu ve WHERE literálem (S4): stav_eet = 'CEKA' / 'ODMITNUTA'.
-- O10 (kap. 13, rozhodnutí autora 14. 12. 2026): storno má buď vazbu puvodni_trzba_id na prodej v této DB,
-- nebo duvod_bez_vazby (JINE_ZARIZENI, PRODEJ_NEDOSTUPNY; výčet jen v triggeru trzba_storno).
-- puvodni_porad_cis = číslo původního prodeje; u storna s vazbou povinné a rovné číslu prodeje (review op 1, bz 2:
-- předpoklad převodu N11), u storna bez vazby nepovinné. CHECK hlídá u storna jen záporné částky; prodej nemá
-- ani vazbu, ani důvod, ani původní číslo. Limit vratky bez vazby je jen měkký (UI).

CREATE TABLE trzba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  prostredi TEXT AS EetEnvironment NOT NULL CHECK (prostredi IN ('PLAYGROUND', 'PRODUKCE')),
  typ TEXT AS TypTrzby NOT NULL CHECK (typ IN ('PRODEJ', 'STORNO')),
  porad_cis TEXT NOT NULL REFERENCES cislo_dokladu (porad_cis),
  eic_popl TEXT NOT NULL,
  id_jednotky INTEGER NOT NULL,
  id_pokl TEXT NOT NULL,
  dat_trzby INTEGER NOT NULL,
  celk_trzba INTEGER NOT NULL CHECK (abs(celk_trzba) < 10000000000),
  castka_hotove INTEGER NOT NULL,
  castka_qr INTEGER NOT NULL,
  data_xml TEXT NOT NULL CHECK (substr(data_xml, 1, 9) = '<v4:Data ' AND length(data_xml) <= 2048),
  puvodni_trzba_id INTEGER REFERENCES trzba (id),
  duvod_bez_vazby TEXT AS DuvodBezVazby,
  puvodni_porad_cis TEXT,
  stav_eet TEXT AS StavEet NOT NULL DEFAULT 'CEKA' CHECK (stav_eet IN ('CEKA', 'POTVRZENA', 'ODMITNUTA')),
  pok TEXT,
  dat_prij INTEGER,
  dalsi_pokus_po INTEGER,
  vytvoreno INTEGER NOT NULL,
  CHECK (castka_hotove + castka_qr = celk_trzba),
  CHECK (
    (typ = 'PRODEJ' AND celk_trzba > 0 AND castka_hotove >= 0 AND castka_qr >= 0 AND puvodni_trzba_id IS NULL
     AND duvod_bez_vazby IS NULL AND puvodni_porad_cis IS NULL)
    OR (typ = 'STORNO' AND celk_trzba < 0 AND castka_hotove <= 0 AND castka_qr <= 0)
  ),
  CHECK ((stav_eet = 'POTVRZENA') = (pok IS NOT NULL)),
  CHECK (pok IS NULL OR length(pok) = 39),
  CHECK ((pok IS NULL) = (dat_prij IS NULL)),
  CHECK (instr(data_xml, ' eic_popl="' || eic_popl || '"') > 0),
  CHECK (instr(data_xml, ' id_jednotky="' || id_jednotky || '"') > 0),
  CHECK (instr(data_xml, ' id_pokl="' || id_pokl || '"') > 0),
  CHECK (instr(data_xml, ' porad_cis="' || porad_cis || '"') > 0),
  CHECK (instr(data_xml, ' celk_trzba="' || printf('%s%d.%02d', CASE WHEN celk_trzba < 0 THEN '-' ELSE '' END,
                                                    abs(celk_trzba) / 100, abs(celk_trzba) % 100) || '"') > 0)
);

-- Jedno číslo = jedna tržba. Samostatný index místo UNIQUE ve sloupci: náprava R17 (a) ho může
-- nahradit (DROP INDEX + nový) bez přestavby tabulky evidence (kap. 8).
CREATE UNIQUE INDEX trzba_porad_cis ON trzba (porad_cis);

CREATE INDEX trzba_fronta ON trzba (dat_trzby, id) WHERE stav_eet = 'CEKA';
-- `28` kap. 3.2: souhrn lhůt odmítnutých tržeb (souhrnOdmitnute, nejblizsiHraniceOdmitnute)
CREATE INDEX trzba_odmitnute ON trzba (dat_trzby, id) WHERE stav_eet = 'ODMITNUTA';
CREATE INDEX trzba_cas ON trzba (dat_trzby, id);
CREATE INDEX trzba_storna ON trzba (puvodni_trzba_id) WHERE puvodni_trzba_id IS NOT NULL;
-- Storna bez vazby podle čísla původního prodeje: limit storen po převodu N11 (trzba_storno, sumaStoren)
CREATE INDEX trzba_bez_vazby ON trzba (puvodni_porad_cis) WHERE puvodni_trzba_id IS NULL AND typ = 'STORNO';

-- Vznik (docs/16 kap. 7 vrstva 2): jen CEKA, prostředí DB, režim PLNY, číslo POUZITO s účelem
-- podle typu. Fail-closed (N1): bez db_info nebo čísla se odmítne.
CREATE TRIGGER trzba_vznik BEFORE INSERT ON trzba
BEGIN
  SELECT RAISE(ABORT, 'trzba vznika jen jako CEKA') WHERE new.stav_eet IS NOT 'CEKA';
  SELECT RAISE(ABORT, 'prostredi trzby neodpovida databazi')
   WHERE new.prostredi IS NOT (SELECT prostredi FROM db_info WHERE id = 1);
  SELECT RAISE(ABORT, 'databaze jen pro overeni')
   WHERE (SELECT rezim FROM db_info WHERE id = 1) IS NOT 'PLNY';
  SELECT RAISE(ABORT, 'cislo dokladu neni pouzito nebo neodpovida typu')
   WHERE NOT EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = new.porad_cis AND c.stav = 'POUZITO'
                     AND ((new.typ = 'PRODEJ' AND c.ucel IN ('HOTOVE', 'QR')) OR (new.typ = 'STORNO' AND c.ucel = 'STORNO')));
END;

-- O10 (vyměnitelný, O11 [F2]; fail-closed): právě jedno z puvodni_trzba_id / duvod_bez_vazby. S vazbou: storno jen
-- k prodeji, puvodni_porad_cis povinně = číslo toho prodeje (i NULL se odmítne; předpoklad převodu N11), součet
-- storen nepřesáhne prodej – včetně storen už převedených podle N11 na „bez vazby“ se stejným puvodni_porad_cis
-- (index trzba_bez_vazby; jinak dvojí vratka po převodu). Bez vazby: důvod z výčtu; puvodni_porad_cis nepovinné –
-- u JINE_ZARIZENI ve tvaru porad_cis podle XSD (1–25 znaků [0-9a-zA-Z.,:;/#_ -], cizí pokladna), jinak 10 číslic
-- (PRODEJ_NEDOSTUPNY); nesmí být číslem z této DB (cislo_dokladu: tržba, propadlé, rezervované ani vlastní číslo
-- storna – dvojí vratka, obejití zbytku: pak jen s vazbou). Jen ASCII bez NUL (length(CAST(x AS BLOB)) = length(x)).
-- Pozn. R17/D1: s nápravou (nahrazuje_trzba_id) přestane být porad_cis v trzba jednoznačné – stráž upravit tam.
CREATE TRIGGER trzba_storno BEFORE INSERT ON trzba WHEN new.typ IS 'STORNO'
BEGIN
  SELECT RAISE(ABORT, 'storno ma bud vazbu na prodej, nebo duvod bez vazby')
   WHERE (new.puvodni_trzba_id IS NULL) = (new.duvod_bez_vazby IS NULL);
  SELECT RAISE(ABORT, 'duvod storna bez vazby mimo vycet')
   WHERE new.duvod_bez_vazby IS NOT NULL AND new.duvod_bez_vazby NOT IN ('JINE_ZARIZENI', 'PRODEJ_NEDOSTUPNY');
  SELECT RAISE(ABORT, 'puvodni porad_cis neni 10 cislic')
   WHERE new.puvodni_porad_cis IS NOT NULL AND new.duvod_bez_vazby IS NOT 'JINE_ZARIZENI'
     AND (length(new.puvodni_porad_cis) != 10 OR new.puvodni_porad_cis GLOB '*[^0-9]*'
          OR length(CAST(new.puvodni_porad_cis AS BLOB)) != 10);
  SELECT RAISE(ABORT, 'puvodni porad_cis neni porad_cis podle XSD')
   WHERE new.puvodni_porad_cis IS NOT NULL AND new.duvod_bez_vazby IS 'JINE_ZARIZENI'
     AND (length(new.puvodni_porad_cis) < 1 OR length(new.puvodni_porad_cis) > 25
          OR new.puvodni_porad_cis GLOB '*[^0-9a-zA-Z.,:;/#_ -]*'
          OR length(CAST(new.puvodni_porad_cis AS BLOB)) != length(new.puvodni_porad_cis));
  SELECT RAISE(ABORT, 'storno musi odkazovat na prodej')
   WHERE new.puvodni_trzba_id IS NOT NULL AND (SELECT typ FROM trzba WHERE id = new.puvodni_trzba_id) IS NOT 'PRODEJ';
  SELECT RAISE(ABORT, 'puvodni porad_cis neodpovida prodeji')
   WHERE new.puvodni_trzba_id IS NOT NULL
     AND new.puvodni_porad_cis IS NOT (SELECT porad_cis FROM trzba WHERE id = new.puvodni_trzba_id);
  SELECT RAISE(ABORT, 'storno prevysuje puvodni trzbu')
   WHERE new.puvodni_trzba_id IS NOT NULL
     AND coalesce((SELECT celk_trzba FROM trzba WHERE id = new.puvodni_trzba_id)
       + (SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id = new.puvodni_trzba_id)
       + (SELECT coalesce(sum(celk_trzba), 0) FROM trzba WHERE puvodni_trzba_id IS NULL AND typ = 'STORNO'
            AND puvodni_porad_cis = (SELECT porad_cis FROM trzba WHERE id = new.puvodni_trzba_id))
       + new.celk_trzba < 0, 1);
  SELECT RAISE(ABORT, 'storno bez vazby k prodeji v databazi')
   WHERE new.duvod_bez_vazby IS NOT NULL
     AND (new.puvodni_porad_cis = new.porad_cis
          OR EXISTS (SELECT 1 FROM trzba WHERE porad_cis = new.puvodni_porad_cis)
          OR EXISTS (SELECT 1 FROM cislo_dokladu WHERE porad_cis = new.puvodni_porad_cis));
END;

-- Data tržby jsou neměnná bez výjimky – NEvyměnitelný trigger (bz 3, op 3; castka_hotove/castka_qr jsou měnitelné –
-- opravitZpusobPlatby, chrání je CHECK součtu). Sloupce vazby storna hlídá trzba_vazba_nemenna. SET neměnného
-- sloupce se odmítne vždy, i se stejnou hodnotou.
CREATE TRIGGER trzba_data_nemenna
BEFORE UPDATE OF prostredi, typ, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, celk_trzba,
                 data_xml, vytvoreno ON trzba
BEGIN SELECT RAISE(ABORT, 'data trzby jsou nemenna'); END;

-- Vazba storna (O10) je neměnná; vyměnitelný (O11 [F2]) kvůli jediné výjimce N11 (roční mazání, fáze 4): před smazáním
-- roku Y storno z pozdějšího roku převede vazbu na prodej z Y na „bez vazby“: puvodni_trzba_id → NULL, duvod_bez_vazby
-- NULL → PRODEJ_NEDOSTUPNY, puvodni_porad_cis zůstává (vyplněné a = číslo prodeje). Oprávnění = audit (vzor
-- pokladna_z_audit): posledním záznamem udalost je ROCNI_MAZANI 'rok=<Y>;trzba_max=<n>' (Y = rok čísla prodeje, jen
-- ASCII bez NUL, n 1–18 číslic) a storno vzniklo před auditem (id ≤ n) – audit nepovolí převod pozdějších storen.
CREATE TRIGGER trzba_vazba_nemenna
BEFORE UPDATE OF puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis ON trzba
WHEN NOT coalesce(
  old.typ = 'STORNO' AND old.puvodni_trzba_id IS NOT NULL AND new.puvodni_trzba_id IS NULL
  AND old.duvod_bez_vazby IS NULL AND new.duvod_bez_vazby IS 'PRODEJ_NEDOSTUPNY'
  AND old.puvodni_porad_cis IS NOT NULL AND new.puvodni_porad_cis IS old.puvodni_porad_cis
  AND EXISTS ( /* p = prodej, cp/cs = čísla prodeje/storna, cs.rok > cp.rok, a = poslední udalost ROCNI_MAZANI,
                  detail 'rok=' || cp.rok || ';trzba_max=' || n, jen ASCII, old.id <= n – přesné výrazy: Trzba.sq */ ),
  0)
BEGIN SELECT RAISE(ABORT, 'data trzby jsou nemenna'); END;

-- D5: UPDATE OF jde obejít přes SET rowid =
CREATE TRIGGER trzba_id_nemenne BEFORE UPDATE ON trzba WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id trzby je nemenne'); END;

CREATE TRIGGER trzba_potvrzena_konecna BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN old.stav_eet IS 'POTVRZENA'
BEGIN SELECT RAISE(ABORT, 'potvrzena trzba je konecna'); END;

-- D11: potvrdit jen z CEKA a jen s přijatým pokusem téže tržby se stejným POK a dat_prij;
-- odpověď odpovídá prostředí DB (docs/18 kap. 4): PG test = 1 a POK končí -ff, produkce
-- test = 0 (parser: chybějící test = false) a POK nekončí -ff (bez ohledu na velikost písmen).
-- Fail-closed bez db_info.
CREATE TRIGGER trzba_potvrzeni BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN new.stav_eet IS 'POTVRZENA' AND (old.stav_eet IS NOT 'CEKA' OR NOT EXISTS (
  SELECT 1 FROM pokus_odeslani p, db_info i WHERE i.id = 1 AND p.trzba_id = new.id AND p.stav = 'PRIJATO'
     AND p.pok = new.pok AND p.dat_prij IS new.dat_prij
     AND ((i.prostredi = 'PLAYGROUND' AND p.test IS 1 AND lower(substr(p.pok, -3)) = '-ff')
       OR (i.prostredi = 'PRODUKCE' AND p.test IS 0 AND lower(substr(p.pok, -3)) != '-ff'))))
BEGIN SELECT RAISE(ABORT, 'potvrzeni bez prijateho pokusu'); END;

-- Q-d A (autor 15. 12. 2026; 4. pojistka B-2, F6, `26` D11; vyměnitelný, Z11): mimo PLAYGROUND potvrdit jen
-- s přijatým pokusem téže tržby (stejný POK a dat_prij), jehož podpis odpovědi FS byl ověřen (podpis_overen = 1;
-- NULL i 0 = neověřeno). Bez db_info fail-closed jako PRODUKCE.
CREATE TRIGGER trzba_potvrzeni_podpis BEFORE UPDATE OF stav_eet, pok, dat_prij ON trzba
WHEN new.stav_eet IS 'POTVRZENA'
 AND NOT EXISTS (SELECT 1 FROM db_info WHERE id = 1 AND prostredi = 'PLAYGROUND')
 AND NOT EXISTS (SELECT 1 FROM pokus_odeslani p WHERE p.trzba_id = new.id AND p.stav = 'PRIJATO'
                 AND p.pok = new.pok AND p.dat_prij IS new.dat_prij AND p.podpis_overen IS 1)
BEGIN SELECT RAISE(ABORT, 'potvrzeni bez overeneho podpisu'); END;

-- `28` kap. 3.2 (invariant U5): CEKA → ODMITNUTA jen z CEKA s posledním ukončeným pokusem tržby ODMITNUTO
-- a kódem jiným než 4 (kód 4 = tržba čeká, R17; FAULT_CLIENT má kod_chyby NULL a projde).
CREATE TRIGGER trzba_odmitnuti BEFORE UPDATE OF stav_eet ON trzba
WHEN new.stav_eet IS 'ODMITNUTA' AND (old.stav_eet IS NOT 'CEKA' OR NOT EXISTS (
  SELECT 1 FROM pokus_odeslani p
  WHERE p.id = (SELECT max(id) FROM pokus_odeslani WHERE trzba_id = new.id AND stav != 'PROBIHA')
    AND p.stav = 'ODMITNUTO' AND p.kod_chyby IS NOT 4))
BEGIN SELECT RAISE(ABORT, 'odmitnuti bez odmitnuteho pokusu'); END;

-- `28` kap. 3.2: ODMITNUTA → jinam (CEKA; POTVRZENA odmítne trzba_potvrzeni) jen s auditem jako oprávněním
-- (vzor pokladna_z_audit): posledním záznamem udalost je ZASAH_ODMITNUTA 'trzba=<id>;pokus=<maxId>', nebo
-- 'vse;do=<t>;pokus=<p>' (hromadné zařazení, fáze 4) s id tržby ≤ t. Poslední ukončený pokus tržby musí mít id ≤ pokus:
-- audit platí jen pro odmítnutí, které obsluha viděla – po znovuodmítnutí (nový pokus) starý audit nestačí.
-- Čísla 1–18 číslic, jen ASCII bez NUL. Chytá i UPDATE OR REPLACE. Audit a UPDATE patří do jedné transakce, audit první.
CREATE TRIGGER trzba_znovu_audit BEFORE UPDATE OF stav_eet ON trzba
WHEN old.stav_eet IS 'ODMITNUTA' AND new.stav_eet IS NOT 'ODMITNUTA' AND NOT EXISTS (
  /* poslední udalost ZASAH_ODMITNUTA, detail rozdělený na ';pokus=' (instr), jen ASCII bez NUL, čísla 1–18 číslic;
     (SELECT max(id) FROM pokus_odeslani WHERE trzba_id = new.id AND stav != 'PROBIHA') <= pokus;
     'trzba=' || new.id  NEBO  'vse;do=<t>' s new.id <= t – přesné výrazy: Trzba.sq */ )
BEGIN SELECT RAISE(ABORT, 'znovuzarazeni bez auditu'); END;

-- D1: bez výjimky (roční mazání přidá fáze 4)
CREATE TRIGGER trzba_nemazat BEFORE DELETE ON trzba
BEGIN SELECT RAISE(ABORT, 'trzbu nelze smazat'); END;
```

**`Polozka.sq`**

```sql
-- Položky tržby (docs/16 kap. 4.3). Neměnné; mazat jen kaskádou se smazáním tržby (D2).
-- Fáze 4 (stále v1) přidá ADD COLUMN predvolba_id INTEGER REFERENCES predvolba (id) ON DELETE SET NULL;
-- polozka_nemenna proto vyjmenovává sloupce, aby SET NULL na predvolba_id prošlo (N11).

CREATE TABLE polozka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100),
  mnozstvi_tisicin INTEGER NOT NULL CHECK (mnozstvi_tisicin != 0),
  cena_jednotkova INTEGER NOT NULL,
  cena_celkem INTEGER NOT NULL,
  UNIQUE (trzba_id, poradi)
);

CREATE TRIGGER polozka_nemenna
BEFORE UPDATE OF trzba_id, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem ON polozka
BEGIN SELECT RAISE(ABORT, 'polozky jsou nemenne'); END;

-- D5
CREATE TRIGGER polozka_id_nemenne BEFORE UPDATE ON polozka WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id polozky je nemenne'); END;

-- D2: jen kaskádou (při CASCADE už rodičovská tržba není vidět)
CREATE TRIGGER polozka_nemazat BEFORE DELETE ON polozka
WHEN EXISTS (SELECT 1 FROM trzba WHERE id = old.trzba_id)
BEGIN SELECT RAISE(ABORT, 'polozku nelze smazat'); END;
```

**`Pokus.sq`**

```sql
-- Pokusy o odeslání a varování (docs/16 kap. 4.3, 5). Hlavička pokusu (UUID, prvni_zaslani,
-- dat_odesl …) vzniká při zabrání (T4) a je neměnná; ukončený pokus je neměnný bez výjimek (K3, D-b).
-- pri_blokaci (R27) = první pokus při aktivní blokaci. Evidence: mazat jen kaskádou (D2).
-- Hodnoty duvod: PR 3a (STRUKTURA, DAT_PRIJ_NEPLATNY), PR 3b (SESTAVENI, ZASTARALA; docs/20), schémový PR
-- (PRED_ODESLANIM – O9 [F1], PODPIS_NEOVEREN – docs/26 D11; docs/28 kap. 3.2).
-- O11 [F2]: výčty spoustec a duvod a konzistence stav × kod_chyby × duvod jsou ve vyměnitelných triggerech
-- pokus_spoustec_i/_u a pokus_vysledek_i/_u (INSERT i UPDATE, fail-closed), ne v CHECK: po zmrazení v1 je jde vyměnit
-- (DROP TRIGGER + CREATE TRIGGER v .sqm se záznamem Z11) bez přestavby tabulky evidence (kap. 8).
-- Konzistence podle docs/16 kap. 5.2 a docs/18 kap. 4: ODMITNUTO = kladný kód kromě 8, nebo FAULT_CLIENT bez kódu;
-- DOCASNA_CHYBA = −1…−999 nebo 8, nebo FAULT_SERVER bez kódu; NEDORUCENO, LOKALNI_CHYBA a NEPLATNA_ODPOVED jen
-- s důvodem z vlastní skupiny; PROBIHA, PRERUSENO a PRIJATO bez důvodu. certifikat_id je povinné; pokus vzniká jen
-- s aktivním certifikátem platným ještě 10 min po dat_odesl (pokus_vznik, kap. 5.4).

CREATE TABLE pokus_odeslani (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  uuid_zpravy TEXT NOT NULL UNIQUE CHECK (length(uuid_zpravy) = 36),
  prvni_zaslani INTEGER NOT NULL CHECK (prvni_zaslani IN (0, 1)),
  dat_odesl INTEGER NOT NULL,
  spoustec TEXT AS Spoustec NOT NULL,
  pri_blokaci INTEGER NOT NULL DEFAULT 0 CHECK (pri_blokaci IN (0, 1)),
  certifikat_id INTEGER NOT NULL REFERENCES certifikat (id),
  stav TEXT AS StavPokusu NOT NULL CHECK (stav IN ('PROBIHA', 'PRIJATO', 'DOCASNA_CHYBA', 'NEDORUCENO',
                                     'NEPLATNA_ODPOVED', 'ODMITNUTO', 'PRERUSENO', 'LOKALNI_CHYBA')),
  duvod TEXT AS DuvodPokusu,
  kod_chyby INTEGER,
  text TEXT CHECK (text IS NULL OR length(text) <= 300),
  pok TEXT,
  dat_prij INTEGER,
  test INTEGER CHECK (test IN (0, 1)),
  http_status INTEGER,
  transaction_id TEXT CHECK (transaction_id IS NULL OR length(transaction_id) <= 64),
  trvani_ms INTEGER,
  velikost_b INTEGER,
  odchylka_casu_s INTEGER,   -- PR 8 (`29` kap. 1.1): s, > 0 = hodiny zařízení napřed; jen platné měření z prvního zaslání `PRIJATO`, jinak NULL
  podpis_overen INTEGER CHECK (podpis_overen IN (0, 1)),
  ukonceno INTEGER,
  CHECK (pri_blokaci = 0 OR (spoustec = 'PRODEJ' AND prvni_zaslani = 1)),
  CHECK ((stav = 'PROBIHA') = (ukonceno IS NULL)),
  CHECK ((stav = 'PRIJATO') = (pok IS NOT NULL)),
  CHECK (stav != 'PRIJATO' OR (dat_prij IS NOT NULL AND test IS NOT NULL)),
  CHECK (pok IS NULL OR length(pok) = 39)
);

CREATE UNIQUE INDEX pokus_jeden_bezici ON pokus_odeslani (trzba_id) WHERE stav = 'PROBIHA';
CREATE UNIQUE INDEX pokus_jeden_prvni ON pokus_odeslani (trzba_id)
  WHERE prvni_zaslani = 1 AND stav != 'LOKALNI_CHYBA';
CREATE INDEX pokus_trzba ON pokus_odeslani (trzba_id, id);

-- D6: pokus vzniká jen jako PROBIHA k čekající tržbě; prvni_zaslani = žádný pokus, který mohl
-- opustit zařízení (R24, docs/16 kap. 5.4). Obnova (kap. 6.6.2) proto přehrává pokusy v pořadí id.
CREATE TRIGGER pokus_vznik BEFORE INSERT ON pokus_odeslani
BEGIN
  SELECT RAISE(ABORT, 'pokus vznika jen jako PROBIHA k cekajici trzbe')
   WHERE new.stav IS NOT 'PROBIHA' OR (SELECT stav_eet FROM trzba WHERE id = new.trzba_id) IS NOT 'CEKA';
  SELECT RAISE(ABORT, 'prvni_zaslani neodpovida historii pokusu')
   WHERE new.prvni_zaslani IS NOT (NOT EXISTS (SELECT 1 FROM pokus_odeslani p
                                               WHERE p.trzba_id = new.trzba_id AND p.stav != 'LOKALNI_CHYBA'));
  SELECT RAISE(ABORT, 'pokus jen s aktivnim certifikatem platnym po odeslani')
   WHERE NOT EXISTS (SELECT 1 FROM certifikat c WHERE c.id = new.certifikat_id AND c.aktivni = 1
                     AND c.platny_od <= new.dat_odesl AND c.platny_do > new.dat_odesl + 600);   -- review: i platny_od
END;

-- O11 [F2]: výčet spouštěčů (kap. 5.8; CERTIFIKAT – D2 [F3]); INSERT i UPDATE (bz 5), fail-closed i pro NULL
CREATE TRIGGER pokus_spoustec_i BEFORE INSERT ON pokus_odeslani
WHEN new.spoustec IS NULL
  OR new.spoustec NOT IN ('PRODEJ', 'SIT', 'START', 'POPREDI', 'RUCNE', 'PLAN', 'POZADI', 'UZAVERKA', 'CERTIFIKAT')
BEGIN SELECT RAISE(ABORT, 'spoustec pokusu mimo vycet'); END;
-- pokus_spoustec_u: totéž BEFORE UPDATE

-- O11 [F2]: výčet důvodů a konzistence stav × kod_chyby × duvod (dříve 6 CHECK; kap. 5.2); INSERT i UPDATE (bz 5).
-- Stav mimo skupiny (i NULL) odmítne fail-closed i konzistence (žádná větev neplatí); výčet stav hlídá CHECK.
-- Bez CASE … END v těle triggeru (generování schématu SQLDelight ho nezpracuje).
CREATE TRIGGER pokus_vysledek_i BEFORE INSERT ON pokus_odeslani
BEGIN
  SELECT RAISE(ABORT, 'duvod pokusu mimo vycet')
   WHERE new.duvod IS NOT NULL AND new.duvod NOT IN (
     'KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI', 'ZASTARALA', 'PRED_ODESLANIM',
     'POK_NEPLATNY', 'UUID_NESOUHLASI', 'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA',
     'PODPIS_NEOVEREN', 'FAULT_SERVER', 'FAULT_CLIENT', 'TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML',
     'TELO_PRILIS_VELKE');
  SELECT RAISE(ABORT, 'vysledek pokusu je nekonzistentni')
   WHERE NOT coalesce(
     (new.stav IN ('PROBIHA', 'PRERUSENO', 'PRIJATO') AND new.duvod IS NULL)
     OR (new.stav = 'ODMITNUTO'
         AND ((coalesce(new.kod_chyby > 0 AND new.kod_chyby != 8, 0) AND new.duvod IS NULL)
              OR (new.kod_chyby IS NULL AND new.duvod IS 'FAULT_CLIENT')))
     OR (new.stav = 'DOCASNA_CHYBA'
         AND ((coalesce(new.kod_chyby BETWEEN -999 AND -1 OR new.kod_chyby = 8, 0) AND new.duvod IS NULL)
              OR (new.kod_chyby IS NULL AND new.duvod IS 'FAULT_SERVER')))
     OR (new.stav = 'NEDORUCENO'
         AND coalesce(new.duvod IN ('TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML', 'TELO_PRILIS_VELKE'), 0))
     OR (new.stav = 'LOKALNI_CHYBA'
         AND coalesce(new.duvod IN ('KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI',
                                    'ZASTARALA', 'PRED_ODESLANIM'), 0))
     OR (new.stav = 'NEPLATNA_ODPOVED'
         AND coalesce(new.duvod IN ('POK_NEPLATNY', 'DAT_PRIJ_NEPLATNY', 'STRUKTURA', 'UUID_NESOUHLASI',
                                    'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'PODPIS_NEOVEREN'), 0)),
     0);
END;
-- pokus_vysledek_u: totéž BEFORE UPDATE

-- D7 (M3): hlavička je neměnná i u běžícího pokusu
CREATE TRIGGER pokus_hlavicka_nemenna
BEFORE UPDATE OF trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, pri_blokaci, certifikat_id
ON pokus_odeslani
BEGIN SELECT RAISE(ABORT, 'hlavicka pokusu je nemenna'); END;

-- D5
CREATE TRIGGER pokus_id_nemenne BEFORE UPDATE ON pokus_odeslani WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id pokusu je nemenne'); END;

-- ukončený pokus je neměnný, bez výjimek (K3, D-b)
CREATE TRIGGER pokus_konecny BEFORE UPDATE ON pokus_odeslani WHEN old.stav IS NOT 'PROBIHA'
BEGIN SELECT RAISE(ABORT, 'ukonceny pokus je nemenny'); END;

-- D2: jen kaskádou
CREATE TRIGGER pokus_nemazat BEFORE DELETE ON pokus_odeslani
WHEN EXISTS (SELECT 1 FROM trzba WHERE id = old.trzba_id)
BEGIN SELECT RAISE(ABORT, 'pokus nelze smazat'); END;

-- Varování z odpovědi FS; délku textu drží parser (PR 3a)
CREATE TABLE varovani (
  pokus_id INTEGER NOT NULL REFERENCES pokus_odeslani (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL,
  kod INTEGER NOT NULL,
  text TEXT NOT NULL,
  PRIMARY KEY (pokus_id, poradi)
);

-- D10
CREATE TRIGGER varovani_nemenne BEFORE UPDATE ON varovani
BEGIN SELECT RAISE(ABORT, 'varovani je nemenne'); END;

-- D2: jen kaskádou
CREATE TRIGGER varovani_nemazat BEFORE DELETE ON varovani
WHEN EXISTS (SELECT 1 FROM pokus_odeslani WHERE id = old.pokus_id)
BEGIN SELECT RAISE(ABORT, 'varovani nelze smazat'); END;
```

**`Udalost.sq`**

```sql
-- Audit (docs/16 kap. 4.3): jen pro připis. Detail nesmí obsahovat hesla, klíče ani e-maily (CLAUDE.md).
-- O11 [F2]: výčet typ je ve vyměnitelných triggerech udalost_typ_i/_u (INSERT i UPDATE, fail-closed), ne v CHECK –
-- nový typ po zmrazení v1 = výměna triggerů v .sqm (Z11), bez přestavby tabulky.

CREATE TABLE udalost (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  cas INTEGER NOT NULL,
  typ TEXT AS TypUdalosti NOT NULL,
  detail TEXT
);

-- OVERENI_SPOJENI: O12; ROCNI_MAZANI: audit ročního mazání, oprávnění výjimky N11 v trzba_vazba_nemenna ('rok=<Y>;trzba_max=<n>')
CREATE TRIGGER udalost_typ_i BEFORE INSERT ON udalost
WHEN new.typ IS NULL OR new.typ NOT IN (
    'ZMENA_POKLADNY', 'ZMENA_PRODEJCE', 'CERTIFIKAT_IMPORT', 'CERTIFIKAT_AKTIVACE',
    'OBNOVA_ZALOHY', 'KLON_INSTALACE', 'RESTART_RADY', 'ROZHODNUTI_ZARIZENI', 'TREZOR_NEDOSTUPNY',
    'TREZOR_ZNACKA_OBNOVENA', 'CISLO_PROPADLO', 'OPRAVA_PLATBY', 'PRERUSENY_POKUS', 'BLOKACE',
    'ZASAH_BLOKACE', 'ZASAH_ODMITNUTA', 'PRVNI_POKUS_BLOKOVAN', 'NEPLATNA_ODPOVED',
    'ZAPIS_POK_SELHAL', 'ODCHYLKA_CASU', 'NEVEROHODNY_CAS', 'MIGRACE',
    'POSKOZENI_NEPOTVRZENO', 'QR_PO_RESTARTU', 'OVERENI_SPOJENI', 'ROCNI_MAZANI')
BEGIN SELECT RAISE(ABORT, 'typ udalosti mimo vycet'); END;
-- udalost_typ_u: totéž BEFORE UPDATE

-- O12 (kap. 13, varianta B): výsledek ověřovací zprávy (DB JEN_OVERENI i test spojení v onboardingu) jen v pevném
-- tvaru 'vysledek=<V>[;kod=<k>];cert=<id>[;uuid=<36 malých hex>]'. V: OK (kód 0, jen diagnostika), skupina
-- StavPokusu (bez PROBIHA a PRIJATO) nebo PROSTREDI (POK, nesoulad test); cert = id certifikátu v téže DB; nejvýš
-- 120 znaků. kod = celé číslo −999…999 v kanonickém tvaru (round-trip přes CAST, bez „+“, „007“, „-0“); povinný jen
-- u OK, ODMITNUTO a DOCASNA_CHYBA (jinde FS kód nevrací); kod=0 právě u OK (review op 7). Úseky mezi klíči se
-- dlaždicově pokryjí (pozice prvních výskytů), každý úsek má přesný tvar – nic dalšího (EIČ, Data, text FS) se do
-- detailu nevejde. Jen ASCII bez NUL (length a GLOB končí na NUL: length(CAST(x AS BLOB)) = length(x), bz 1).
-- NULL a cokoli jiného fail-closed.
CREATE TRIGGER udalost_overeni_spojeni BEFORE INSERT ON udalost
WHEN new.typ IS 'OVERENI_SPOJENI' AND NOT coalesce(( /* … podrobné GLOB/instr výrazy: `Udalost.sq` */ ), 0)
BEGIN SELECT RAISE(ABORT, 'overeni spojeni: neplatny detail'); END;

-- `31` kap. 5.5 a 14 (autor schválil PR 4 15. 12. 2026): audit certifikátu jen v pevném tvaru (bez EIČ, aliasu
-- a subjektu); CERTIFIKAT_AKTIVACE je oprávnění pro certifikat_aktivace_audit. Vyměnitelný (Z11).
--  IMPORT nový:      'id=<id>;otisk=<16 hex>;zdroj=ROOT|SUBCA|AKI|ZNAK_TESTU;potvrzeno=<V,…>|-'
--  IMPORT opakovaný: 'id=<id>;otisk=<16 hex>;opakovany=1;klic=OBNOVEN|EXISTOVAL;pokus=<n>'
--  AKTIVACE:         'id=<id>;predchozi=<id>|-;zmena=NOVY|ZNOVU;pokus=<n>'
-- id a predchozi = certifikát v téže DB (kanonické číslo, predchozi ≠ id), otisk = 16 malých hex, n = 0 nebo
-- kanonické číslo 1–18 číslic, V = názvy VarovaniCertifikatu (`31` kap. 5.1) oddělené čárkou, každé nejvýš
-- jednou (i duplicita oddělená jiným názvem: délka seznamu = součet délek přítomných názvů + čárky). Úseky se
-- dlaždicově pokryjí, jen ASCII bez NUL, nejvýš 200 znaků, NULL fail-closed. Horní mez řezu sem nepatří.
CREATE TRIGGER udalost_certifikat_detail BEFORE INSERT ON udalost
WHEN new.typ IN ('CERTIFIKAT_IMPORT', 'CERTIFIKAT_AKTIVACE') AND NOT coalesce(( /* … výrazy: `Udalost.sq` */ ), 0)
BEGIN SELECT RAISE(ABORT, 'audit certifikatu: neplatny detail'); END;

-- Cílené ověření (bezpecak VYSOKÉ, kontrolor-eet): řez certifikátu 'pokus=<n>' (`31` kap. 5.7) u CERTIFIKAT_AKTIVACE
-- a opakovaného CERTIFIKAT_IMPORT nesmí mířit nad poslední pokus (jinak by budoucí pokusy, např. kód 4 se starým
-- certifikátem, spadly „před řez“). <= (ne =) kvůli obnově zálohy (kap. 6.6.2). Fail-closed i bez 'pokus='.
-- NEvyměnitelný (Z11): smí se jen zpřísnit novým triggerem.
CREATE TRIGGER udalost_certifikat_rez BEFORE INSERT ON udalost
WHEN (new.typ IS 'CERTIFIKAT_AKTIVACE' OR (new.typ IS 'CERTIFIKAT_IMPORT' AND instr(new.detail, ';opakovany=1;') > 0))
 AND NOT coalesce(instr(new.detail, ';pokus=') > 0
                  AND CAST(substr(new.detail, instr(new.detail, ';pokus=') + 7) AS INTEGER)
                      <= (SELECT coalesce(max(id), 0) FROM pokus_odeslani), 0)
BEGIN SELECT RAISE(ABORT, 'audit certifikatu: rez nad poslednim pokusem'); END;

CREATE TRIGGER udalost_append_only_u BEFORE UPDATE ON udalost
BEGIN SELECT RAISE(ABORT, 'udalost je jen pro pripis'); END;

CREATE TRIGGER udalost_append_only_d BEFORE DELETE ON udalost
BEGIN SELECT RAISE(ABORT, 'udalost je jen pro pripis'); END;
```

### 4.4 DDL – fáze 4 (stále v1)

`predvolba`, `vydana_uctenka` a `uzaverka` jako ve v1 tohoto dokumentu, s doplněním:

- `uzaverka` neměnná (trigger);
- `polozka.predvolba_id`;
- roční mazání: trigger navázaný na potvrzený export, pořadí mazání podle 4.3;
- výjimka v `udalost_append_only_d`.

### 4.5 Dotazy (labely `.sq`)

| Soubor | Labely |
|---|---|
| `DbInfo` | `vlozit`, `nacist`, `novaInstalace` |
| `Konfigurace` | `prodejce`, `ulozitProdejce`, `pokladna`, `ulozitPokladnu`, `zmenitZarizeni`, `nastaveni`, `ulozitNastaveni` |
| `Certifikat` | `vlozit`, `aktivni`, `deaktivovatVse`, `aktivovat`, `podleAliasu`, `podleOtisku`, `vsechny` |
| `CiselnaRada` | `zalozitRadu`, `zvysitRadu`, `posledniVRade`, `stavRad`, `zarizeniVRoce`, `vlozitCislo`, `pouzitRezervaci`, `propadnout`, `otevrenaRezervace`, `vlozitRezervaci`, `vlozitRezervacniPolozku`, `smazatRezervacniPolozky`, `propadlaVObdobi`, `posledniDatTrzby` |
| `Trzba` | `vlozit`, `posledniId`, `podleId`, `podlePoradCis`, `dalsiKOdeslani` a `dalsiKOdeslaniBezBackoffu` (obě s `NOT EXISTS … stav = 'PROBIHA'`, K2), `potvrdit` (`WHERE id = ? AND stav_eet = 'CEKA'`), `neuspech`, `odmitnout`, `znovuZaradit`, `znovuZaraditVse` (hotovo v C2, `38`), `zrusitBackoffKodu8` (N10), `souhrnFronty`, `historie`, `stornaKTrzbe`, `opravitZpusobPlatby` |
| `Pokus` | `existujeOdeslany`, `bezi`, `zahajit`, `naLokalniChybu`, `ukoncit` (`… AND stav = 'PROBIHA'`), `prerusit`, `prerusitBezici`, `vlozitVarovani`, `posledniRelevantni` (N6), `posledniKlicDocasne`, `podleTrzby`, `pocetPokusu`, `posledniDatPrij` |
| `Polozka` | `vlozit` |
| `Udalost` | `zapsat`, `posledniTypu`, `seznam`, `historieObnov` |

**PR 2b doplnil labely pro otevření a obnovu po pádu (`22` kap. 9):** `Udalost.posledniTypu` a `pocetTypuOd` (eskalace [Q1 A]), `CiselnaRada.otevrenaRezervace` (nedokončená QR), `Konfigurace.nastaveni` (značka `kontrola_po_migraci`, R5), `Pokus.vsechnyBezici` a `prerusitBezici` a typ `TypUdalosti.POSKOZENI_NEPOTVRZENO` ([Q1 A]); `1.db` přegenerováno.

**Schémový PR (v3.10) labely nepřidal ani nezměnil**; labely fronty (kap. 3.4 `28`, vč. `souhrnOdmitnute` a `nejblizsiHraniceOdmitnute` nad indexem `trzba_odmitnute`) doplní PR 6. Zúžení `datPrijOvereny` (300 s, jen ověřený podpis) je v kódu fronty, ne ve schématu.

**PR 2c doplnil labely (`24` kap. 2.4, bez změny DDL):** `CiselnaRada.radyOd` a `evidencePrazdna`, `Konfigurace.cisloZarizeni`, `Certifikat.aktivniAlias`, `Udalost.posledniTypuSDetailem`, `rozhodnutiSituace`, `nevyresenyKlon` a `pocetTypuSDetailemOd` (K5 A). `DbInfo.novaInstalace` (změna `instalace` při „novém Z“) zůstává **fáze 4 / PR 5**.

**PR 5a doplnil labely (`25` kap. 2.4):** `CiselnaRada` (`posledniVRade`, `zvysitRadu`, kontrola hodin `posledniCasTrzeb`/`posledniCasCisel`/`maxRokCisel` a varianty `…Po`/`…Do` se snímkem `snimekId`, `rezervace`, `rezervacniPolozky`, `propadlaVObdobi`), `Pokus.datPrijOvereny` a `existujePrijato`, `Trzba` (`vlozenoId`, `podleId`, `sumaStoren`, `neodeslaneEic`, `posledniTrzba`), `Konfigurace` (`zalozitPokladnu`, `upravitPokladnu`; **`ulozitPokladnu` jen testy**), `DbInfo.novaInstalace`, `Udalost` (`posledniTypuSPrefixem`, `pocetTypuSPrefixemOd`, `auditVolbyOd`); `Polozka.podleTrzby` je podle `25` 2.4 zatím neimplementováno (fáze 4). Žádné `RETURNING` (Android 12 = SQLite 3.32).

**PR 2 obsahuje jen labely pro fixture testů a ty, jejichž SQL tento dokument předepisuje:** `Konfigurace` (`ulozitPokladnu`, `ulozitProdejce`, `ulozitNastaveni` – upsert `ON CONFLICT (id|klic) DO UPDATE`), `Certifikat.vlozit`, `CiselnaRada` (`zalozitRadu` – `INSERT … SELECT … WHERE NOT EXISTS`, bez konfliktní klauzule; `vlozitCislo`, `pouzitRezervaci`, `propadnout` – oba jen `WHERE … AND stav = 'REZERVOVANO'`; `vlozitRezervaci`, `vlozitRezervacniPolozku`, `smazatRezervacniPolozky`), `Trzba` (`vlozit`, `potvrdit`), `Polozka.vlozit`, `Pokus` (`zahajit`, `ukoncit`, `naLokalniChybu`, `prerusit` – vše `… AND stav = 'PROBIHA'`; `vlozitVarovani`), `Udalost.zapsat`; `DbInfo` beze změny. Ostatní labely přidají PR 2b, 5 a 6. Výčty mají adaptéry `KodAdapter` přes výslovný `kod` (ne `name`), `trzba.prostredi` přes `kodDb`; `PokladnaDb` vzniká jen v `pokladnaDb(driver)`. Generovaná třída `core.db.Varovani` koliduje jménem s `cz.ok3nko.eet.api.Varovani` (PR 3a) – v doméně import s aliasem.

```sql
-- N10: PRIJATO ruší backoff tržeb, jejichž poslední pokus skončil kódem 8
zrusitBackoffKodu8:
UPDATE trzba SET dalsi_pokus_po = NULL
WHERE stav_eet = 'CEKA' AND dalsi_pokus_po IS NOT NULL
  AND (SELECT p.kod_chyby FROM pokus_odeslani p WHERE p.trzba_id = trzba.id ORDER BY p.id DESC LIMIT 1) = 8;
```

### 4.6 Zdůvodnění klíčových voleb

- **`data_xml` je autoritativní**: při odeslání se nikdy znovu neserializuje. Shodu se sloupci hlídá test, při obnově se kontroluje parsováním.
- **Stav tržby je souhrn, detail je v pokusech.** `pok`/`dat_prij` na tržbě kryje trigger D-1.
- **Storno** odkazuje na původní tržbu jen lokálně (`03` kap. 2.3). **v3.10 (O10):** vazba je buď `puvodni_trzba_id`, nebo `duvod_bez_vazby` (vratka bez vazby je v souladu s § 8 a PP, storno u FS technickou vazbu nemá); `puvodni_porad_cis` je nepovinné, formát hlídá trigger `trzba_storno`; storno bez vazby se odmítne, pokud číslo v DB existuje (dvojí vratka). Limit vratky bez vazby je jen měkký (UI), schéma ho nehlídá.
- **Roční mazání (N11, v3.10; fáze 4):** výjimka ve vyměnitelném `trzba_vazba_nemenna` (ne v `trzba_data_nemenna`, ten je bez výjimky) je vázaná na audit: poslední `udalost` je `ROCNI_MAZANI` s `detail = 'rok=<Y>;trzba_max=<n>'` (Y = rok čísla prodeje) a převést jde jen storno s `id ≤ n`. Smí změnit jen `puvodni_trzba_id` → NULL a `duvod_bez_vazby` → `PRODEJ_NEDOSTUPNY`; storno z pozdějšího roku nese `puvodni_porad_cis` = číslo smazaného prodeje (u storna s vazbou ho `trzba_storno` vyžaduje). Převedené storno se do limitu storen počítá dál (podle `puvodni_porad_cis`, index `trzba_bez_vazby`). Audit i `UPDATE` v jedné transakci, audit první.
- **Odmítnutí a znovuzařazení (v3.10, `28` kap. 3.2):** `trzba_odmitnuti` (jen z `CEKA`, s odmítnutým posledním pokusem a kódem ≠ 4), `trzba_znovu_audit` (`ODMITNUTA` → jinam jen s posledním auditem `ZASAH_ODMITNUTA` ve tvaru `trzba=<id>;pokus=<maxId>` nebo `vse;do=<t>;pokus=<p>`, vázaným na poslední ukončený pokus tržby; chytá i `UPDATE OR REPLACE`; audit a `UPDATE` v jedné transakci, audit první).
- **Aktivace certifikátu jen s auditem (`31` kap. 5.2, 5.5, 14; autor schválil PR 4 15. 12. 2026; v3.10):** certifikát vzniká vždy neaktivní (`certifikat_vznik_neaktivni`; v `BEFORE INSERT` není id řádku s AUTOINCREMENT známé, audit by se k němu nedal svázat, a import podle `31` 5.2 stejně vkládá `aktivni = 0`). `aktivni` 0 → 1 jen tehdy, když posledním záznamem `udalost` je `CERTIFIKAT_AKTIVACE` s detailem `id=<id>;…` (`certifikat_aktivace_audit`, vzor `pokladna_z_audit`; chytá i `UPDATE OR REPLACE` a UPSERT); deaktivace audit nepotřebuje. Oba triggery jsou nevyměnitelné. Tvar detailu `CERTIFIKAT_IMPORT` a `CERTIFIKAT_AKTIVACE` hlídá vyměnitelný `udalost_certifikat_detail` (kap. 4.3); horní mez řezu `pokus=` (≤ poslední pokus) nevyměnitelný `udalost_certifikat_rez` (cílené ověření, bezpecak VYSOKÉ) – řez nad posledním pokusem by budoucí pokusy se starým certifikátem (kód 4) zařadil „před řez“. Audit a aktivace v jedné transakci, audit první (`31` 5.2).
- **Potvrzení jen s ověřeným podpisem (Q-d A, autor 15. 12. 2026; v3.10):** samostatný **nevyměnitelný** trigger `trzba_potvrzeni_podpis` (autor 15. 12. 2026 podle `bezpecak`) – mimo PLAYGROUND vyžaduje přechod do `POTVRZENA` přijatý pokus (týž POK a `dat_prij`) s `podpis_overen = 1`; NULL i 0 = neověřeno, bez `db_info` jako PRODUKCE. Stráž je na potvrzení tržby, ne na pokusu: **schéma samo** pokus `PRIJATO` s neověřeným podpisem vložit dovolí, tržba by ale zůstala `CEKA`. **Řádná cesta je jiná:** fronta (PR 6) v PRODUKCI bez ověřeného podpisu výsledek klasifikuje už před T5 jako `NEPLATNA_ODPOVED`/`PODPIS_NEOVEREN` a `PRIJATO` nikdy nezapíše (kap. 5.2, 7, `28` kap. 4.2); `datPrijOvereny` mimo PLAYGROUND bere jen `podpis_overen IS 1`. Trigger je jen pojistka. **Požadavek pro PR 6 (kap. 5.4):** T5 dělá `ukoncit` + `potvrdit` v jedné transakci, takže ABORT tohoto triggeru vrátí i pokus; je deterministický (`SQLITE_CONSTRAINT`) a patří do T5r bez opakování: `PRERUSENO` + audit + blokace `SYSTEMOVA` (chyba programu), jinak by vznikla smyčka odeslání (D3). `trzba_potvrzeni` (shoda odpovědi s prostředím, D11) zůstává nevyměnitelný beze změny. **`trzba_potvrzeni_podpis` je také nevyměnitelný** (není v `kontrola-sql-povoleno.txt`, `DROP` v `.sqm` kontrola Z11 odmítne): fáze 5 může podmínku jen **zpřísnit novým triggerem bez `DROP`**; oslabení nebo náhrada vyžaduje nové rozhodnutí autora a změnu jen přestavbou schématu s review `bezpecak` (`PotvrzeniPodpisTest` se nesmí oslabit).
- **Výsledek ověřovací zprávy (O12, v3.10):** `udalost_overeni_spojeni` – detail nejvýš 120 znaků, výsledek z výčtu bez `PRIJATO` a `PROBIHA` (+ `OK`, `PROSTREDI`), `kod` povinný jen u `OK`, `ODMITNUTO` a `DOCASNA_CHYBA` (kanonické celé číslo −999…999, `kod=0` právě u `OK`), `cert` = id certifikátu v téže DB, jen ASCII bez NUL.
- **`data_xml` ↔ sloupce (v3.4):** CHECK hlídá atributy `eic_popl`, `id_jednotky`, `id_pokl`, `porad_cis` a `celk_trzba` (formát `EetFormat.amount`; povolené znaky polí se neescapují). `dat_trzby` (čas v `Europe/Prague`) CHECK neověřuje, hlídá ho aplikace a obnova (kap. 6.6.2).
- **Jedno číslo = jedna tržba** přes samostatný index `trzba_porad_cis`, ne `UNIQUE` ve sloupci: náprava odmítnuté tržby podle R17 nebude potřebovat přestavbu tabulky evidence (kap. 8). Varianta (a) „stejné `porad_cis` s opravenými Daty“ nahradí index (`DROP INDEX` + např. částečný index nad nenahrazenými tržbami), varianta (b) „nová tržba s novým `porad_cis` a lokální vazbou“ přidá `ADD COLUMN nahrazuje_trzba_id INTEGER REFERENCES trzba (id)` a úpravu triggeru `trzba_storno` (storno nahrazené tržby). Rozhodne autor (`26` D1).
- **Neplatná odpověď** se ukládá s `duvod` a surovým POK (zkráceným) v `text`.

---

## 5. Stavový automat fronty EET

### 5.1 Stavy

Tržba (`trzba.stav_eet`):

```mermaid
stateDiagram-v2
  [*] --> CEKA: prodej / Zaplaceno / storno (tx: číslo POUZITO + tržba + položky)
  CEKA --> CEKA: −1/8, Fault Server, síť, timeout, 5xx, neplatná odpověď, kód 4, přerušeno, lokální chyba
  CEKA --> POTVRZENA: platný POK (UUID sedí, test odpovídá prostředí)
  CEKA --> ODMITNUTA: 2/3/6/7, jiný kladný kód, Fault Client
  ODMITNUTA --> CEKA: zásah uživatele (znovuZaradit, audit)
  POTVRZENA --> [*]
```

Pokus (`pokus_odeslani.stav`):

```mermaid
stateDiagram-v2
  [*] --> PROBIHA: tx zabrání (prvni, uuid, dat_odesl) – K1
  PROBIHA --> LOKALNI_CHYBA: podpis/sestavení selhalo, nic neodešlo
  PROBIHA --> PRIJATO
  PROBIHA --> DOCASNA_CHYBA
  PROBIHA --> NEDORUCENO
  PROBIHA --> NEPLATNA_ODPOVED
  PROBIHA --> ODMITNUTO
  PROBIHA --> PRERUSENO: finally po zrušení nebo selhání zápisu / otevření DB po pádu
```

### 5.2 Klasifikace výsledku

Předpokládá E1–E6. E1–E4 (typy výsledku a parser) jsou hotové v PR 3a, podrobně `18` kap. 3–4. Pořadí kontrol ve `Klasifikace.vyhodnot`: prostředí (`test`, `-ff`, kód 0) → UUID → kód. Typy: `Prijato`, `OverenoOk`, `DocasnaChyba`, `Odmitnuto`, `SoapFault(druh)`, `NeplatnaOdpoved(duvod)`, `Nedoruceno(duvod)`.

- **`-ff`** se porovnává bez ohledu na velikost písmen (`equals(ignoreCase = true)`; maska povoluje `-FF`): POK končící `-ff` v produkci, nebo nekončící `-ff` v PG = `TEST_PRIZNAK`.
- **`Prijato.uuidZpravy == null`** nebo jiné než odeslané = `UUID_NESOUHLASI`. UUID kontrolovat i u `DocasnaChyba`/`Odmitnuto`/`OverenoOk`, je-li uvedené: odpověď jiné zprávy nesmí vést na `ODMITNUTA` ani blokaci (`CEKA`).
- **`test` u Chyby (O3 A):** jen `test=true` v produkci → `NEPLATNA_ODPOVED` / `TEST_PRIZNAK`, blokace `ODPOVED_PROSTREDI`.
- **`NeplatnaOdpoved`:** `POK_NEPLATNY`, `DAT_PRIJ_NEPLATNY` (chybí, neplatné, rok mimo 2020–2099) a `STRUKTURA` → `NEPLATNA_ODPOVED` s `duvod` 1 : 1, tržba `CEKA`, backoff tržby. **SOAP Fault bez kódu nebo s prázdným kódem = `NeplatnaOdpoved(STRUKTURA)`** (rozhodnutí autora 12. 12. 2026); `SoapFault(NEROZPOZNANY)` je jen přítomný neprázdný neznámý QName → `FAULT_CLIENT`.
- **O4 B:** 2× po sobě nekritická `NeplatnaOdpoved` (i `UUID_NESOUHLASI` u Chyby) → konec dávky + globální backoff (jinak by systémová vada FS poslala požadavek za každou tržbu).
- **`dat_prij` jako referenční čas** (D-d, kap. 5.13) se smí použít až po shodě UUID a prostředí.
- **Text pokusu** u Faultu `faultcode: faultstring` se ořízne na 300 až po spojení (až 402 znaků).
- **Texty z FS** (`text`, varování) v CSV exportu neutralizovat: buňka začínající `= + - @ \t \r` se prefixuje (vzorce). Na účtence jen validovaný `pok`, nikdy `surovyPok` (ten je jen pro audit).

| Výsledek | Pokus (stav / `duvod`) | Tržba | Dávka a blokace |
|---|---|---|---|
| `Prijato`: POK podle `EetValidation.POK`, `uuid_zpravy` přítomné a shodné, `test` odpovídá prostředí | `PRIJATO` + `varovani` | `POTVRZENA` | pokračuje; reset globálního backoffu; `zrusitBackoffKodu8` (N10); zrušit upozornění, pokud nic nečeká |
| `Prijato`, POK prázdný nebo neplatný | `NEPLATNA_ODPOVED` / `POK_NEPLATNY` | `CEKA`, backoff tržby | pokračuje |
| `Prijato`, jiné nebo chybějící UUID | `NEPLATNA_ODPOVED` / `UUID_NESOUHLASI` | `CEKA`, backoff tržby | pokračuje |
| `test=true` v produkci, chybějící `test` v PG, `OverenoOk` u ostré zprávy | `NEPLATNA_ODPOVED` / `TEST_PRIZNAK`, `OVERENI_V_OSTREM` | `CEKA` | **konec dávky, blokace `ODPOVED_PROSTREDI`** |
| `DocasnaChyba` −1 (−2…−999); UUID v `Chyba` je volitelné | `DOCASNA_CHYBA` | `CEKA` | globální backoff (min. 1 min), konec dávky |
| `DocasnaChyba` 8 | `DOCASNA_CHYBA` | `CEKA` + hned backoff tržby | zkusit jednu další; je-li i ta −1/8 → globální backoff, konec (K6) |
| SOAP Fault `Server`/`Receiver` | `DOCASNA_CHYBA` / `FAULT_SERVER` | `CEKA` | jako −1 (R20) |
| `Nedoruceno` (timeout, síť, 5xx bez Fault, 3xx, ne-XML, tělo > 64 kB) | `NEDORUCENO` / … | `CEKA` | globální backoff, konec dávky |
| `Odmitnuto` 4 | `ODMITNUTO` (4) | **`CEKA`** | konec dávky, blokace `CERTIFIKAT_ODMITNUT` |
| `Odmitnuto` 6 | `ODMITNUTO` (6) | `ODMITNUTA` | konec dávky, blokace `EIC` |
| `Odmitnuto` 2, 3, 7, jiný kladný kód, Fault `Client`/`Sender`/nerozpoznaný | `ODMITNUTO` (/ `FAULT_CLIENT`) | `ODMITNUTA` | konec dávky; 2× po sobě stejný kód 2, 3, 7 nebo `FAULT_CLIENT` → blokace `SYSTEMOVA` (jiný kladný kód ne, R29) |
| klíč dočasně nedostupný, **jen** iOS −25308 nebo Android `isTransientFailure` (API 33+) | bez pokusu, nebo `LOKALNI_CHYBA` / `KLIC_DOCASNE_NEDOSTUPNY` | `CEKA` | neblokuje; konec dávky, přeplánovat za 1 min. **Trvá-li i v popředí s odemčeným telefonem** (2 po sobě) → blokace `PODPIS` (D-f) |
| klíč chybí, jiná chyba podpisu nebo AndroidKeyStore | `LOKALNI_CHYBA` / `KLIC_CHYBI`, `PODPIS` | `CEKA` | blokace `PODPIS` (s automatickým pokusem po 15 min, N14) |
| zpráva > 12 kB | `LOKALNI_CHYBA` / `VELIKOST` | `CEKA` | blokace `SYSTEMOVA` |
| chyba sestavení zprávy nebo nekanonická Data (`Priprava.Chyba`, `20` kap. 4.1) | `LOKALNI_CHYBA` / `SESTAVENI` | `CEKA` | blokace `SYSTEMOVA` (jako `VELIKOST`) |
| připravená zpráva, která není `jeCerstva` (50 s; pojistka 60 s, v3.10 `28` ke 10c; `20` kap. 4.2) se neodešle | `LOKALNI_CHYBA` / `ZASTARALA` | `CEKA`, další pokus hned (nové UUID a `dat_odesl`, `prvni_zaslani` podle R24) | bez blokace, není relevantní pokus (N6) |
| (bez pokusu) chybí aktivní certifikát nebo `platny_do ≤ ted + 10 min` | – | `CEKA` | blokace `CERT_NEPOUZITELNY` (bez výjimky, N15) |

**Doplnění v3.10 (`28` kap. 4):**

- **`LOKALNI_CHYBA` / `PRED_ODESLANIM` [F1]:** pokus zrušený před voláním `odesli`, nebo pokus, který po T4 čekal na zámek podpisu, zatímco předchozí podpis přesáhl limit (Q-b, rozhodnutí autora 15. 12. 2026); tržba `CEKA`, bez blokace, není relevantní pokus; další pokus má `prvni_zaslani = true` (R24). Pád mezi T4 a `odesli` se dál počítá jako odeslání (O9 uzavřeno).
- **`NEPLATNA_ODPOVED` / `PODPIS_NEOVEREN`:** `Prijato` bez ověřeného podpisu FS v PRODUKCI (`26` D11; do fáze 5 nenastane); tržba `CEKA`, backoff tržby.
- **Pořadí kontrol [F11, mění `18` kap. 4]:** je-li uvedené UUID jiné, je to `UUID_NESOUHLASI` bez blokace (přednost před prostředím); kritická blokace (nesoulad prostředí, `ODPOVED_PROSTREDI`) jen při shodném nebo chybějícím UUID (`Prijato` i Chyba). Pořadí tedy UUID (je-li uvedené a jiné) → prostředí → kód; věta o pořadí „prostředí → UUID → kód“ výše je tím překonána.
- **Čas pro klasifikaci:** `datPrijOvereny` jen s ověřeným podpisem, tolerance 300 s (`25` kap. 4.1).
- **Chyba programu z `odesli` u čerstvé zprávy [Q-a, rozhodnutí autora 15. 12. 2026]:** po F10 vyhazuje `odesli`
  IAE/ISE jen z kontrol před I/O, toto volání tedy nic neodeslalo. Zapíše se `LOKALNI_CHYBA` / `SESTAVENI` (relevantní
  pokus, blokace `SYSTEMOVA` s verzí); další pokus má `prvni_zaslani = true` (R24). Výjimka: **jednorázovost** (IAE při
  platných ostatních kontrolách – zpráva už mohla odejít dřívějším voláním) → `PRERUSENO` + `BLOKACE(SYSTEMOVA;
  zdroj=ODESLI)`, další pokus `prvni_zaslani = false`. Rozlišení stojí na pořadí kontrol v `KtorEetOdesilac.odesli`.
  Zastaralá zpráva: rychlá výjimka (< 1 s) → `ZASTARALA`, po I/O → `PRERUSENO` bez `SYSTEMOVA` (`28` kap. 4.3).

Varování nebrání přijetí.

### 5.3 Blokace

Blokace se odvozují z DB, takže přežijí restart. **Relevantní pokus (N6)** = ukončený pokus s rozhodnou odpovědí serveru (`PRIJATO`, `ODMITNUTO`, `NEPLATNA_ODPOVED` s `duvod` `TEST_PRIZNAK`/`OVERENI_V_OSTREM`), nebo s trvalou lokální chybou (`LOKALNI_CHYBA` s `KLIC_CHYBI`, `PODPIS`, `VELIKOST`, `SESTAVENI`; `ZASTARALA` ani `KLIC_DOCASNE_NEDOSTUPNY` ne), novější než poslední `udalost(ZASAH_BLOKACE)`. `NEDORUCENO`, `DOCASNA_CHYBA`, `PRERUSENO` a nekritická `NEPLATNA_ODPOVED` blokace nezakládají ani neruší. `PRIJATO` blokace ruší. **Pokus s `pri_blokaci = 1` (R27) je relevantní jen se stavem `PRIJATO`**; jiný jeho výsledek blokaci nemění ani nenahrazuje (zapíše se jen `udalost(BLOKACE)` pro audit).

| Blokace | Platí, když | Uvolní |
|---|---|---|
| `CERT_NEPOUZITELNY` | žádný aktivní certifikát, nebo `platny_do ≤ ted + 10 min`, nebo `platny_od > ted` | import a aktivace certifikátu; u `platny_od > ted` navíc plán pokusu na `platny_od + 60 s` (Q-4b-2 A, `31` kap. 12a, `28` kap. 0.6; import přijímá s rezervou 600 s) |
| `CERTIFIKAT_ODMITNUT` | poslední relevantní = `ODMITNUTO` kód 4 s `certifikat_id` = aktivní a `id > rezAktivace` (řez certifikátu, `31` kap. 5.7) | nová aktivace certifikátu (`NOVY` i `ZNOVU`, tedy i A→B→A – `rezAktivace`), změna aktivního certifikátu nebo zásah; první nový kód 4 blokaci obnoví (nejvýš jeden pokus) |
| `PODPIS` | z pokusů s `id > rezKlice` (`31` kap. 5.7): poslední relevantní = `LOKALNI_CHYBA` (`KLIC_CHYBI`, `PODPIS`) s `certifikat_id` = aktivní; nebo 2 po sobě `KLIC_DOCASNE_NEDOSTUPNY` v popředí s odemčeným telefonem (D-f); nebo 6× po sobě `ZASTARALA` | nová aktivace, obnova klíče nebo opakovaný import se zdařeným zkušebním podpisem (`rezKlice`), změna certifikátu, zásah, nebo **automaticky jeden pokus 15 min po posledním** (N14) |
| `EIC` | poslední relevantní = `ODMITNUTO` kód 6 a `eic_popl` tržby = `pokladna.eic_popl` | změna EIČ nebo zásah |
| `SYSTEMOVA` | poslední 2 relevantní `ODMITNUTO` se stejným kódem (2/3/7/`FAULT_CLIENT`), nebo poslední relevantní pokus je `LOKALNI_CHYBA` s `VELIKOST` či `SESTAVENI` (pozdější `PRIJATO` ji ruší); verze aplikace v `udalost(BLOKACE)` = aktuální | aktualizace aplikace nebo zásah |
| `ODPOVED_PROSTREDI` | poslední relevantní = kritická `NEPLATNA_ODPOVED` | zásah nebo aktualizace |
| `PROSTREDI_NEPOVOLENO` | prostředí DB není v `PolitikaProstredi`; **do fáze 5 je produkce nepovolená** (brána B-2, viz kap. 7) | – |

**Při blokaci tržba vzniká vždy.** První pokus (R27):

- **neprovede se** jen u `CERT_NEPOUZITELNY`, `PODPIS` a `PROSTREDI_NEPOVOLENO` (nejde podepsat ani odeslat): zapíše se `udalost(PRVNI_POKUS_BLOKOVAN)` a UI výrazně varuje, že tržba není evidovaná včas (§ 16, § 19);
- **provede se** u `CERTIFIKAT_ODMITNUT`, `EIC`, `SYSTEMOVA` a `ODPOVED_PROSTREDI` (jeden požadavek s `pri_blokaci = 1`; nová tržba může projít). Výsledek se zapíše a vyhodnotí jako v dávce (`poVysledku`). Blokaci zruší jen `PRIJATO` a hned po něm se spustí dávka (`zpracuj(PRODEJ)`), aby se fronta doslala bezodkladně (§ 20). Jiný výsledek blokaci nemění a UI varuje stejně jako u vynechaného pokusu. Dávka (doslání fronty) zůstává při blokaci zastavená.
- **Zaseknutý podpis [Q-b, rozhodnutí autora 15. 12. 2026]:** `LOKALNI_CHYBA` / `PODPIS` (a tím blokaci `PODPIS` a čas
  N14) zapíše jen pokus, jehož podpis sám přesáhl limit 10 s. Pokus, který po T4 čekal na zámek podpisu a mezitím
  předchozí podpis limit přesáhl, se zapíše jako `LOKALNI_CHYBA` / `PRED_ODESLANIM` (není relevantní, neposouvá N14)
  s výsledkem `PodpisZaseknuty`; před T4 se při zaseknutí pokus nezakládá, pokud blokace `PODPIS` platí. Neplatí-li
  (pokus, který limit přesáhl, byl zrušen při zavírání a zapsán jako `PRED_ODESLANIM`, nebo obsluha blokaci uvolnila
  zásahem a podpis je dál zaseknutý), zapíše další pokus během zaseknutí `LOKALNI_CHYBA` / `PODPIS` („podpis:
  zaseknuty“) – blokace je pak v DB i ve `StavFronty`. Výjimka: první pokus při jiné blokaci mimo R27 (`EIC`,
  `SYSTEMOVA`, `CERTIFIKAT_ODMITNUT`, `ODPOVED_PROSTREDI`; `pri_blokaci = 1` není relevantní) `PODPIS` nezapisuje
  a vrací `PodpisZaseknuty` bez pokusu – zaseknutí pak ve `StavFronty` nevidět, dávka stojí kvůli té jiné blokaci.
  `PODPIS` se zapíše až ve větvi zaseknutí po T4: uvolní-li se podpis mezitím, pokus normálně podepíše.
- Audit `PRVNI_POKUS_BLOKOVAN` a varování se odvozují **z výsledku** (`Vysledek.nicNeodeslo()` = nic neopustilo zařízení: `Blokovano`, `KlicDocasne`, `LokalniChyba`, `Zastarala`, `PredOdeslanim`, `PodpisZaseknuty`, `Zastaveno` a `ZapisSelhal` před odesláním – fáze `PRED_T4`, `PO_T4_NEODESLANO`), ne jen z kontroly předem, aby je zachytil i souběh (certifikát mezitím přejde do rezervy 10 min).
- **Hromadné zařazení (R29; hotovo v C2, `38` kap. 3):** `znovuZaraditVse()` vrátí všechny `ODMITNUTA` do `CEKA` se stejnými Daty, jedním potvrzením v UI a jednou `udalost(ZASAH_ODMITNUTA)` ve tvaru `vse;do=<maxId>;pokus=<p>` (rozsah podle `id` tržby, ne seznam; trigger `trzba_znovu_audit` navíc hlídá poslední ukončený pokus každé tržby).

### 5.4 Přechody a transakce

**v3.10 (review schémového PR):** u přechodů, které trigger váže na audit (znovuzařazení `ODMITNUTA` → `CEKA`, převod vazby storna při N11), patří zápis `udalost` a `UPDATE` do **jedné transakce a audit jde první** – trigger čte poslední záznam `udalost` (`ZASAH_ODMITNUTA` s `pokus=` / `ROCNI_MAZANI` s `trzba_max=`).

| # | Událost | Zápis do DB (jedna transakce) | Po commitu |
|---|---|---|---|
| T1 | Prodej hotově | kontrola hodin (D-d) → číslo `POUZITO` → `TrzbaData` → validace oblasti Data → `data_xml` → INSERT `trzba` + `polozka` | `trezor.ulozStavRady`; není-li blokace bránící podpisu nebo odeslání (R27), T4 (`PRODEJ`, `pri_blokaci` podle blokace) → `poVysledku` (N1); `PRIJATO` při blokaci → `zpracuj(PRODEJ)` |
| T2 | QR zobrazen | kontrola hodin → číslo `REZERVOVANO` + `rezervace_qr` (`castka_qr` = celkem − castHotove, `celkem`) + `rezervace_polozka` | – |
| T2a | Zaplaceno | `celkem − castHotove == castka_qr` a `celkem == rezervace.celkem` (jinak chyba, N3) → `pouzitRezervaci` → INSERT `trzba` (`castka_qr`, `castka_hotove`, `dat_trzby` = teď) + `polozka` → smazat `rezervace_polozka` | jako T1 |
| T2b | Zrušit | `propadnout(ZRUSENO)` + smazat `rezervace_polozka` + `udalost(CISLO_PROPADLO)` | – |
| T3 | Storno | kontrola hodin → číslo `POUZITO` (`STORNO`) + INSERT `trzba` | jako T1 |
| T4 | Zabrání (K1) | tržba `CEKA` ∧ žádný `PROBIHA` → `prvni = !existujeOdeslany`, UUID, `dat_odesl` → INSERT `PROBIHA`. Porušení indexu → `UzBezi`. | podpis |
| T4a | Podpis selhal | `naLokalniChybu` (`PROBIHA → LOKALNI_CHYBA`, `duvod`) | `poVysledku` |
| T5 | `PRIJATO` | `ukoncit` + `varovani` + `potvrdit` + `zrusitBackoffKodu8` + případně `udalost(ODCHYLKA_CASU)` | `poVysledku` |
| T5r | Zápis T5 selhal | v `finally` opakovat zápis T5 (až 3× v `NonCancellable`); pak `prerusit` + `udalost(ZAPIS_POK_SELHAL)` (POK bez EIČ a Dat) | tržba zůstává `CEKA`, další pokus dostane POK díky deduplikaci FS |
| T6 | dočasné / nedoručeno / neplatná odpověď | `ukoncit` + `neuspech` (`dalsi_pokus_po` u 8 a neplatné odpovědi) | `poVysledku` |
| T7 | `ODMITNUTO` | `ukoncit` + (`odmitnout`, ne u kódu 4) + `udalost(BLOKACE)` | `poVysledku` |
| T8 | Otevření DB | `prerusitBezici` + `udalost(PRERUSENY_POKUS)` | kap. 3.5 |
| T9 | Zrušení korutiny / výjimka | `finally`: `prerusit(id)` | – |
| T10 | Zásah | `znovuZaradit` nebo `udalost(ZASAH_BLOKACE)` | `zpracuj(RUCNE)` |

**PR 5a (v3.8, `25` kap. 3.2, 3.5, 5):** T1–T3 běží v jedné transakci v pořadí `overZarizeniProProdej` → pokladna → kontrola hodin → číslo → ověření (b) proti trezoru → Data (`kontrolaDat`) → řada, číslo, tržba, položky; `predProdejem` je první krok i u storna. **T2a** navíc ověří rezervaci proti stavu řady v trezoru (`RestartRady`, ne-li `vDb ≥ vTrezor`). **T2b** `zrusQr` neprochází kontrolou hodin a propadne číslo jako `ZRUSENO` (rezervace z tohoto běhu) nebo `NEDOKONCENO`. Commit a kroky po něm běží v `NonCancellable`; po commitu je výsledek vždy `Ok`, háček PR 6 (`poVzniku`) se nikdy neblokuje a jeho výjimka výsledek nemění. Prodej tržbu jen založí (`CEKA`, `data_xml` jednou, bez pokusu); první pokus a T4 řeší PR 6. **Bez PR 6 se tržba neodešle, tedy není evidovaná nejpozději při uskutečnění (§ 16 odst. 1 ZoET; bez pokusu se nepoužije ani § 20, hrozí přestupek podle § 24; `04` kap. 3.3, 3.5) – proto žádný release s PR 5 bez PR 6.**

**`prvni_zaslani`** (R24) je `true`, právě když neexistuje pokus, který mohl opustit zařízení (stav ≠ `LOKALNI_CHYBA`).

**Požadavky pro PR 6 (závěrečné review PR 2, v3.5):**

- **T4 při blokaci (oponent 1):** CHECK vyžaduje u `pri_blokaci = 1` `prvni_zaslani = 1`. Je-li `priBlokaci` a `existujeOdeslany` (tržba už má odeslaný pokus), T4 nic nevloží a vrátí `UzBezi`/`UzOdeslano`; tržbu doslá dávka po zrušení blokace.
- **T5 a hlídání času (PR 8, `29` kap. 10.1):** pořadí v T5 je `kontext` → `vyhodnot` → `ukoncit(odchylkaCasuS)` + `varovani` + `potvrdit` + události času; `poZapisu` po commitu v `NonCancellable`. Výjimka v hlídání času = rollback a T5 se zopakuje **bez času** (žádné události, `odchylka_casu_s = NULL`, `casFs` se nezapíše; log `T5 bez casu`), do T5r se nepočítá. Selhání hlídání času nikdy nemění výsledek pokusu ani tržby.
- **T5r:** deterministické selhání zápisu (`SQLITE_CONSTRAINT`: porušení CHECK nebo triggeru, např. neodpovídající `test`/`-ff`) se neopakuje; hned `prerusit` + audit a blokace `SYSTEMOVA` (chyba programu, opakování nepomůže). Opakuje se jen přechodná chyba (I/O, `SQLITE_BUSY`).
- **Neplatná odpověď s POK** (`UUID_NESOUHLASI`, `TEST_PRIZNAK`): surový POK uložit do `text` kvůli auditu (sloupec `pok` je jen pro `PRIJATO`).
- **`pokus_vznik` vyžaduje aktivní certifikát platný ještě 10 min po `dat_odesl`** (v3.10, stráž ve schémovém PR; dříve jen `certifikat_id NOT NULL` a FK): aplikace (T4) ho navíc kontroluje před zabráním a při `platny_do ≤ tedRef + 600` blokuje `CERT_NEPOUZITELNY` (`28`).

### 5.5 Algoritmus (pseudokód)

**v3.10:** pseudokód je přehled schváleného automatu (v3). Závazné jsou `28` kap. 5–6 s odchylkami: certifikát z DB a `UlozisteKlicu.podepisovac` místo `certifikaty.aktivni()`/`StavKlice` [F7]; `PRED_ODESLANIM` pro zrušení před `odesli` [F1], T4b a `PODPIS_NEOVEREN`; pořadí klasifikace [F11]; spouštěč `CERTIFIKAT` [F3]; opakovaná 8 [F4, D3]; lhůty [F5]; dávka jako úloha ve scope `core` [F9, drobná odchylka: připojený volající čeká na svůj `Deferred` místo `UzBezi`]; `zavri()` před bránou [ODCHYLKA `22` 5.3]; `jeCerstva` 50 s (pojistka 60 s, kap. 5.2).

```kotlin
// N4: nejsilnější čekající spouštěč (RUCNE > SIT > PRODEJ > POPREDI/START > PLAN/POZADI/UZAVERKA)
private val cekajici = AtomicReference<Spoustec?>(null)

suspend fun zpracuj(spoustec: Spoustec, limit: Duration?): VysledekDavky {
    cekajici.update { silnejsi(it, spoustec) }
    var posledni: VysledekDavky = UZ_BEZI
    while (true) {
        if (!davka.tryLock()) return posledni                       // běžící dávka si spouštěč vyzvedne
        try {
            while (true) {
                val s = cekajici.getAndSet(null) ?: break
                posledni = jednaDavka(s, limit)                       // opakuje se po JAKÉMKOLI výsledku, je-li čekající spouštěč
            }
        } finally { davka.unlock() }
        if (cekajici.get() == null) return posledni                   // kontrola po unlock: bez ztráty probuzení
    }
}

private suspend fun jednaDavka(spoustec: Spoustec, limit: Duration?): VysledekDavky {
    if (spoustec.respektujeBackoff && backoff.aktivni(hodiny.monotonicMs())) return CEKA_NA_SIT
    val konec = limit?.let { hodiny.monotonicMs() + it.inWholeMilliseconds }
    var posledniByla8 = false
    while (true) {
        if (konec != null && konec - hodiny.monotonicMs() < timeoutOpakovani + REZERVA_MS) return LIMIT
        blokace.vyhodnot()?.let { return BLOKOVANO(it) }
        val t = repo.dalsiKOdeslani(hodiny.ted(), bezBackoffu = spoustec == RUCNE) ?: return HOTOVO
        val v = odesliJednu(t, spoustec, timeoutOpakovani)
        val akce = poVysledku(v, posledniByla8)                       // společné s prvním pokusem (N1)
        posledniByla8 = v is Vysledek.Docasna && v.kod == 8
        if (akce != POKRACOVAT) return akce.vysledekDavky
    }
}

/** Jediné místo, které z výsledku odvozuje backoff a plánování – volá ho dávka i první pokus z prodeje. */
private fun poVysledku(v: Vysledek, posledniByla8: Boolean = false): Akce = when {
    v is Vysledek.Prijato -> { backoff.reset(); POKRACOVAT }
    v is Vysledek.UzBezi -> POKRACOVAT
    v is Vysledek.NeplatnaOdpoved && !v.kriticka -> POKRACOVAT
    v is Vysledek.Docasna && v.kod == 8 && !posledniByla8 -> POKRACOVAT          // K6
    v is Vysledek.Docasna || v is Vysledek.Nedoruceno ->
        { backoff.zvys(v); planovac.naplanuj(prostredi, backoff.dalsi()); KONEC(CEKA_NA_SIT) }
    v is Vysledek.KlicDocasneNedostupny ->
        { planovac.naplanuj(prostredi, 1.minutes); KONEC(CEKA_NA_ODEMCENI) }
    v is Vysledek.LokalniChyba && v.duvod == PODPIS_NEBO_KLIC ->
        { planovac.naplanuj(prostredi, 15.minutes); KONEC(BLOKOVANO) }                // N14
    else -> KONEC(BLOKOVANO_NEBO_ODMITNUTO)   // Odmitnuto, kritická NeplatnaOdpoved, Blokovano; blokace z DB
}

/** První pokus nové tržby (T1–T3): mimo zámek dávky, výsledek jako v dávce (N1). */
suspend fun odesliPrvni(id: TrzbaId) {
    // R27: první pokus vynechat jen tam, kde nejde podepsat ani odeslat
    val b = blokace.vyhodnot()
    if (b in setOf(CERT_NEPOUZITELNY, PODPIS, PROSTREDI_NEPOVOLENO)) { audit.prvniPokusBlokovan(id, b); return }
    val v = odesliJednu(repo.kOdeslani(id), PRODEJ, mezniDobaMs, priBlokaci = b != null)
    if (v is Vysledek.Blokovano || v is Vysledek.KlicDocasneNedostupny || v is Vysledek.LokalniChyba)
        audit.prvniPokusBlokovan(id, v)                                                    // z výsledku, i při souběhu
    poVysledku(v)
    if (b != null && v is Vysledek.Prijato) zpracuj(PRODEJ, limit = null)                   // blokace zrušena → doslat frontu (§ 20)
}

suspend fun odesliJednu(t: TrzbaKOdeslani, spoustec: Spoustec, timeoutMs: Long, priBlokaci: Boolean = false): Vysledek {
    check(t.prostredi == prostrediDb && odesilac.prostredi == prostrediDb)
    if (prostrediDb !in politika.povolena) return Blokovano(PROSTREDI_NEPOVOLENO)
    val cert = when (val k = certifikaty.aktivni()) {
        is StavKlice.Aktivni -> k
        StavKlice.KlicDocasneNedostupny -> return KlicDocasneNedostupny
        StavKlice.Zadny -> return Blokovano(CERT_NEPOUZITELNY)
    }
    if (cert.platnyDo <= hodiny.ted() + REZERVA_PLATNOSTI_S) return Blokovano(CERT_NEPOUZITELNY)
    val pokus = repo.zabrat(t.id, spoustec, cert.id, hodiny.ted(), priBlokaci) ?: return UzBezi              // T4
    var v: Vysledek? = null
    var zapsano = false
    try {
        val zprava = try { odesilac.priprav(cert.signer, pokus.hlavicka, t.dataXml) }
        catch (e: Exception) {
            val d = DuvodPokusu.z(e)                 // KLIC_DOCASNE_NEDOSTUPNY jen pro konkrétní kódy (D-f)
            withContext(NonCancellable) { repo.naLokalniChybu(pokus.id, d, e::class.simpleName) }; zapsano = true
            return if (d == KLIC_DOCASNE_NEDOSTUPNY) KlicDocasneNedostupny else LokalniChyba(d)
        }
        val r = odesilac.odesli(zprava, timeoutMs)
        v = Klasifikace.vyhodnot(r, pokus.hlavicka.uuidZpravy, prostrediDb)
        withContext(NonCancellable) { repo.zapsatVysledek(pokus.id, t.id, v, hodiny.ted()) }     // T5–T7
        zapsano = true
        return v
    } finally {
        if (!zapsano) withContext(NonCancellable) {
            if (v is Vysledek.Prijato) zapsano = opakuj(3) { repo.zapsatVysledek(pokus.id, t.id, v, hodiny.ted()) }   // T5r
            if (!zapsano) { repo.prerusit(pokus.id); if (v is Vysledek.Prijato) audit.zapisPokSelhal(pokus.id) }
        }
    }
}
```

`respektujeBackoff` je `true` pro `PLAN`, `POZADI`, `POPREDI`, `START` a `UZAVERKA`. `SIT` předtím zruší backoff z `NEDORUCENO` (5.8). `RUCNE` a `PRODEJ` backoff ignorují.

### 5.6 Souběh

- Na tržbu nejvýš jeden běžící pokus (T4 + `pokus_jeden_bezici`). Prohra = `UzBezi`.
- Výběr k odeslání vylučuje tržby s `PROBIHA` (K2).
- Nejvýš jedna dávka. Spouštěče se slévají bez ztráty probuzení (N4): čekající spouštěč se vyzvedne po každém průchodu i po `unlock`, uchovává se nejsilnější a `RUCNE`/`SIT` během dávky vždy vyvolá další průchod.
- Jeden proces, `PokladnaCore` jako singleton na každou DB. **Od PR 2b registr instancí** (`RegistrDb`, zámek pro každý soubor): zdravá instance se vrací znovu při shodném režimu, nezdravá se pod zámkem zavře a soubor se otevře znovu. `zavri()` běží ve scope registru, zavře bránu, počká na rozběhnuté operace a kontrolu na pozadí (`cancelAndJoin`) a zavře driver na zápisovém dispečeru; počkání na doběhnutí fronty (HTTP pokus) je požadavek PR 6 (`22` kap. 15). Nárok v DB a testy souběhu platí i přes `limitedParallelism(1)`.

### 5.7 Obnova po pádu a duplicita

- `PROBIHA` po pádu změní na `PRERUSENO` krok 8 v kap. 3.5 (K3). Další pokus: nové UUID, nový `dat_odesl`, `prvni_zaslani=false`.
- Přijal-li FS přerušenou zprávu, jde o případ z PP str. 5 a FS pozná tutéž tržbu podle klíče z `01` kap. 3.
- **POK:** zapisuje se v `NonCancellable`. Při chybě zápisu se v `finally` zkusí znovu (T5r). Kdyby i to selhalo, pokus je `PRERUSENO`, tržba `CEKA` a příští pokus dostane POK díky deduplikaci FS. Pozdní zápis do ukončeného pokusu proto není potřeba (N15).
- Transport neopakuje POST ani nenásleduje přesměrování (E6).
- **Plné úložiště (22. 12. 2026):** zápis skončí `SQLITE_FULL` (13), nic se neuloží a číslo dokladu se nespotřebuje. SQLite přitom transakci vrátí sám a `ROLLBACK` ohlásí „cannot rollback“; `ZapisDb` proto pouští ven původní výjimku a chybu ukončení jen jako potlačenou (poškození DB se hledá v obou). Po uvolnění místa se prodává dál bez restartu. Na Androidu to zajišťuje vlastní správa transakce v `AndroidDriverSHelperem`: ovladač SQLDelight 2.4.1 nechal po chybě `BEGIN`/`COMMIT`/`ROLLBACK` na vlákně odkaz na transakci a každý další zápis skončil „Vnořená zápisová transakce“ (odstranění viz `12`, údržba). Plný disk může přijít i jako `SQLITE_IOERR` (10); od jiné chyby I/O ho odlišit nejde, obsluha pak dostane obecný text místo „došlo místo“. **Ověřeno se skutečně plným úložištěm** (emulátor API 31, `AndroidPlneUlozisteTest`): běžný malý zápis skončí `SQLITE_FULL` (13) až při `COMMIT`, velký (nad cache stránek) už při příkazu. **Otevření DB** při plném úložišti skončí `SQLITE_IOERR` (`IOERR_SHMSIZE`, 4874), tedy `ChybaIo`: soubory DB zůstanou na místě, nic se neodloží a po uvolnění místa se DB otevře při dalším návratu do aplikace. Start proto u `ChybaIo` radí zkontrolovat místo v telefonu, ale netvrdí, že je to příčina.

### 5.8 Backoff a spouštěče

- **Spouštěče:** `PRODEJ`, `SIT`, `START`, `POPREDI`, `RUCNE`, `PLAN`, `POZADI`, `UZAVERKA`, `CERTIFIKAT` (po aktivaci certifikátu, D2 [F3], v3.10). Háček aktivace podle `31` kap. 5.7 (C5 A): `NOVY`, `ZNOVU_AKTIVOVAN`, `KLIC_OBNOVEN` → `CERTIFIKAT` (obyčejný spouštěč ignorující globální backoff), `BEZ_ZMENY` → `PLAN`; žádné `uvolnitBlokaci`, `ZASAH_BLOKACE` ani `RUCNE` – blokace uvolní řez certifikátu v DB (kap. 5.3).
- **Opakovaná 8 (D3 [F4], v3.10):** jen upozornění, když tržba má ≥ 5 pokusů s kódem 8 a první z nich je starší než 24 h.
- **Globální backoff** (v paměti): 15 s → 30 s → 1 min → 2 min → 5 min → strop 10 min, jitter ±20 %.
  - Po `DOCASNA_CHYBA` (−1, 8, `FAULT_SERVER`) je minimum 1 min.
  - `PRIJATO` backoff resetuje.
  - `SIT` resetuje jen backoff z `NEDORUCENO` (R-h).
- **Backoff tržby** (`dalsi_pokus_po`): kód 8 a `NEPLATNA_ODPOVED`, exponenciálně od 1 min, strop 1 h. `PRIJATO` ruší backoff z kódu 8 (problém byl nejspíš u FS), backoff z neplatné odpovědi zůstává (N10).
- **N1:** neúspěšný první pokus z prodeje projde `poVysledku`, takže doslání se naplánuje i bez změny sítě.
- **Po chybě průchodu (22. 12. 2026):** skončí-li průchod dávky výjimkou (`VysledekDavky.Chyba`, např. plné úložiště), naplánuje se další nejpozději za 1 min, i když žádná tržba nemá termín nebo termín nejde přečíst. Dřív jen podle budoucího termínu backoffu tržby; prošlý termín se bere jako 1 min, aby trvalá chyba nevedla ke smyčce po sekundě. Naplánovaný průchod dál respektuje blokace a globální backoff. Worker na Androidu má po `Chyba` jen pojistku za 2 min pro případ, že by `core` nenaplánoval nic: 1 min + rezerva 60 s, o kterou se v popředí plán pro pozadí odsouvá za časovač (`32` kap. 7). Plán `core` tak nepřepíše v pozadí ani v popředí. **Omezení:** WorkManager ukládá plán do vlastní DB v témže úložišti, při plném disku se zápis plánu nemusí podařit; další pokus pak přijde až po otevření aplikace nebo z periodické pojistky (6 h).
- **WorkManager při plném úložišti (22. 12. 2026, zdroj `work-runtime` 2.12.0, ověřeno na API 31):** po startu procesu si WorkManager uklízí vlastní DB (`ForceStopRunnable`). Selže-li to třikrát na chybě SQLite (`SQLiteFullException`, `SQLiteDiskIOException`, `SQLiteCantOpenDatabaseException` a další), bez `initializationExceptionHandler` vyhodí `IllegalStateException` a **shodí celou aplikaci** dřív, než Start ukáže radu. `konfiguracePrace` proto handler nastavuje; zaloguje jen typ prvotní příčiny a kód SQLite. Dostává jen chyby WorkManageru, nic jiného nepolyká.
  - **Stav po chybě:** instance zůstává použitelná, ale úklid se v témže procesu neopakuje. Po uvolnění místa se plán doslání zapíše při příštím naplánování (odchod do pozadí, návrat, prodej). Periodická pojistka, která přišla o úlohu v `JobScheduler` (např. vynucené zastavení), se obnoví až při dalším startu procesu.
  - **Vlastní volání:** `enqueue…` a `cancel…` při plném disku nehází, chyba zůstane jen v `Operation`; čtení (`getWorkInfos…`) chrání `bezpecne`. `schedulingExceptionHandler` se nenastavuje: týká se jen překročení limitu úloh `JobScheduler`, ne úložiště.
  - **Zbytkové riziko:** zaplní-li se úložiště během běhu workeru, úklid po jeho doběhnutí (`Schedulers.registerRescheduling`) zapisuje mimo handlery a výjimka by proces shodila. Vychází z četby zdroje, na zařízení nenastalo; data evidence to neohrozí.

### 5.9 Lhůty 24 / 48 h

**v3.10 [F5]:** lhůty se počítají od `max(teď, ověřený čas FS)`; tržba s `dat_trzby > teď` (hodiny telefonu zpět) je do varování 24 h v budoucnosti (fail-safe, možné falešné varování po změně hodin). `StavFronty` je bez `odchylkaCasuS` (`29` O-C6).

Od `dat_trzby`: `< 24 h` OK, `24–48 h` VAROVÁNÍ, `≥ 48 h` KRITICKÉ, posílá se dál (R7). `ODMITNUTA` se počítá také. Časovač na nejbližší hranici; notifikace na hranici 24 h, zrušená po zmizení tržeb bez POK, pro playground potlačená. **[Q8 A, 13. 12. 2026]:** notifikace se **nezruší, dokud existují nevyřešené odložené DB** (`pokladna-<p>.db.poskozena-*`), protože tržby `CEKA` v odloženém souboru nikdo nedošle (§ 20, § 24) a prázdná nová DB by jinak varování zrušila. Odložený soubor je „vyřešený“ po doslání jeho `CEKA` nebo po výslovném potvrzení uživatele s auditem; soubor se nemaže. Doslání z odložené DB (jen pro čtení, Data beze změny, `prvni_zaslani = false`) je **podmínkou ostrého provozu (fáze 4)**, viz O14. Do té doby (PR 2b) je v produkci trvalé kritické upozornění `OdlozeneDb`.

```kotlin
data class StavFronty(
    val cekajici: Int, val po24h: Int, val po48h: Int, val odmitnute: Int,
    val nejstarsiBezPok: Long?, val blokace: Blokace?, val posledniPrijeti: Long?,   // v3.10: bez odchylkaCasuS (29 O-C6)
    val konecCertifikatu: KonecCertifikatu? = null,   // pásmo konce platnosti (49 kap. 2.1, 6)
)
```

### 5.10 Certifikát a klíč (R19, E9, N-4, N13)

- Podepisuje se až v `priprav`. Ve frontě nikdy není podepsaná obálka.
- **iOS:** Keychain `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`. **Android:** nikdy `setUnlockedDeviceRequired` ani `setUserAuthenticationRequired`.
- **Kontrola prostředí při importu (N-4)**, primárně podle vydavatele:
  1. `.p12` obsahuje řetězec (pokladní → SubCA → root, `03` kap. 4.2). Ověří se, že issuer a AKI pokladního certifikátu odpovídají SubCA z řetězce a že **otisk rootu** (stabilnější) nebo SubCA je ze známé sady pro dané prostředí: produkce „EETv2 NCA Root CA RSA 09/2026“ / „SubCA RSA 10/2026“, playground „playground EETv2 NCA RootCA RSA 05/2026“ / „SubCA RSA 05/2026“ (`02` kap. 2.1). Otisky se zapíšou do kódu jako konstanty z veřejných souborů eet.gov.cz; soubory z `docs/zdroje` do gitu nepatří.
  2. OID politiky je jen doplňkový znak: produkce `1.2.203.19122063.10.1.102.*`, playground `…10.2.102.*` (`02` kap. 2.2, 4.3; seminář P s.45 uvádí `…10.4.102.*`, viz `03` kap. 4.2).
  3. **DB playgroundu** přijme jen certifikát se znaky playgroundu (root/SubCA, OID 10.2 nebo 10.4, CN vydavatele „playground …“).
  4. **Produkční DB** odmítne certifikát s jakýmkoli známým znakem testu. Neznámé OID u produkčního vydavatele vede na varování + výslovné potvrzení, ne odmítnutí, dokud se OID neověří na skutečném produkčním certifikátu (S-testy, kap. 15).
  5. Účel: chránit před omylem (záměna `.p12`), ne před útočníkem. Ten by řetězec dokázal napodobit, proto se nepočítá s plným ověřením podpisu řetězce.
- **Postup importu:**
  1. parsovat (E7) a zkontrolovat prostředí;
  2. EIČ z CN porovnat s konfigurací (jen varování);
  3. existuje-li řádek se stejným otiskem (**opakovaný import A → B → A, N13**), jen obnovit klíč pod jeho aliasem (`containsAlias`, chybí-li) a aktivovat stávající řádek;
  4. jinak nový alias přesně `eet-pg-{otisk16}` v playgroundu, `eet-prod-{otisk16}` v produkci (nikdy nepřepisovat; trigger `certifikat_prostredi` jiný tvar odmítne);
  5. zkušební podpis + ověření veřejným klíčem;
  6. **v jedné transakci (`31` kap. 5.2, v3.10):** deaktivovat předchozí → nový řádek vložit **neaktivní** (`certifikat_vznik_neaktivni`) → audit `CERTIFIKAT_IMPORT` (`zdroj=`, `potvrzeno=`; u opakovaného `opakovany=1;klic=…;pokus=<řez>`) → audit `CERTIFIKAT_AKTIVACE` (`id=<id>;predchozi=<id>|-;zmena=NOVY|ZNOVU;pokus=<řez>`, řez = `max(id)` pokusů, nejvýš poslední pokus – `udalost_certifikat_rez`) → `aktivovat(id)` (`certifikat_aktivace_audit`: posledním záznamem musí být ta aktivace). Tvar auditu `31` kap. 5.5;
  7. po commitu **ne** okamžité smazání aliasu předchozího certifikátu: klíč neaktivního certifikátu se maže až podle [C8 A] (`31` kap. 5.2 krok 7 – jen neaktivní s `platny_do < tedRef`, nic, dokud existují nevyřešené odložené DB; chyba → log bez aliasu);
  8. háček `poAktivaciCertifikatu` (fronta, `31` kap. 5.7); audit je už v transakci (krok 6) – [ODCHYLKA původního kroku 8].
- Před každým pokusem `platny_do > ted + 10 min`, bez výjimky (N15).

### 5.11 Mezní doba odezvy

První pokus používá `pokladna.mezni_doba_ms` (≥ 2000, výchozí 3000). Opakování `max(mezni_doba_ms, 10 000)` (R5). `withTimeoutOrNull` v `odesli` (E5). Mezní doba je v aplikaci 2–20 s (`MAX_MEZNI_DOBA_MS`, `19`); engine má vlastní pojistku 30 s, která je vždy větší než maximum mezní doby (test T9a).

### 5.12 Práce na pozadí (rozhraní)

- `fronta.zpracuj(spoustec, limit)`, vynucené zrušení řeší T9.
- **Android:** síťový callback → `SIT`; WorkManager s jedinečným jménem pro každé prostředí, `CONNECTED`, `setInitialDelay`.
- **iOS:** `START`/`POPREDI`, `NWPathMonitor`, `BGAppRefreshTask` (`limit` ≈ 25 s). `PokladnaCore.otevri` může vrátit `NedostupnaDoOdemceni`, task pak skončí bez chyby. Session z Ktor + `eetDarwin()` (ne background session; `19` kap. 3.3). Realizace na iOS (PR B, `52` kap. 4 a 17): `BGAppRefreshTask` (limit 25 s), `BGProcessingTask` (3 min, se sítí), `beginBackgroundTask` při odchodu z popředí, N14 a konec backoffu tržby se plánují i na pozadí.

### 5.13 Hlídání času

**[v3.9, PR 8 implementováno; podrobně `29` kap. 1, 3, 5]** Měří se jen z odpovědi na první zaslání: `odchylka = tedOdeslani − dat_prij + trvani/2` (**kladná = hodiny zařízení napřed**; původní vzorec s opačným znaménkem je nahrazen), s nejistotou `trvani/2 + 1 s`. Do `pokus_odeslani.odchylka_casu_s` se ukládá jen platné měření. Audit `ODCHYLKA_CASU` se nezapisuje při každé odchylce nad 120 s, ale podle pásma (`OK`/`VAROVANI`/`KRITICKE`) a anti-flapu (`29` kap. 5.2). Kontrolu věrohodnosti hodin před prodejem popisuje kap. 6.2.

---

## 6. Číselná řada `RRZNNNNNNN`

### 6.1 Formát (R8)

| Část | Význam |
|---|---|
| `RR` | rok okamžiku přidělení v `Europe/Prague` (`PragueTime.rok`, E8) |
| `Z` | 0 = playground, 1–9 = produkční zařízení |
| `NNNNNNN` | pořadí v (rok, Z) |

### 6.2 Atomické přidělení a věrohodnost hodin (D-d)

**[PR 5a hotovo, v3.8]** Atomické přidělení (`prideleni`, kostra transakce) a kontrola hodin (`KontrolaHodin`) jsou popsané v `25` kap. 3–4; pseudokód v3.7 je nahrazen odkazem. Shrnutí:

- číslo vzniká jen zvýšením řady (`zalozitRadu` → `zvysitRadu` → `vlozitCislo`, triggery `cislo_z_rady`, `rada_po_jedne`), až po všech kontrolách a po sestavení Data (`NeplatnaData` číslo nespotřebuje);
- kontrola hodin (`25` 4.2, první zásah rozhoduje): rok mimo 2026–2099; `ted < MIN_CAS_KODU_S` (konstanta v `core`, aktualizuje se při vydání, `21`); `ted` o víc než 300 s před posledním záznamem v DB; `ted` před **ověřeným** časem FS (label `datPrijOvereny` – PR 8, `29` kap. 1.4: pokus `PRIJATO` s `odchylka_casu_s IS NOT NULL`, \|odchylka\| ≤ 287 s a `(podpis_overen IS 1 OR PLAYGROUND)`; nebo `casFs` z trezoru [P1 A] jen z PRODUKCE, prvního zaslání, ověřeného podpisu a \|odchylka\| + nejistota ≤ 300 s; neověřený budoucí `dat_prij` se ignoruje); `rok(ted) < R` (potvrzený rok, viz níže); [P1 A] u nové produkční DB s prázdnou evidencí bez ověřeného času jednorázové potvrzení data (`OVERIT_DATUM`);
- **pravidlo „rok(ted) > rok(posledního `dat_prij`) + 1“ z v3.7 je vypuštěno** [ODCHYLKA, `25` 4.2]: po sezónní pauze delší než rok by blokovalo natrvalo (bez tržby nepřijde odpověď FS a `dat_prij` se neposune). Hodiny napřed zachytí FS varováním 4 (jen při `dat_trzby` > 2 h po `dat_prij`, `01` kap. 5.1; menší odchylku hlídá PR 8 proti `dat_prij`, > 2 min) a PR 6/8 je ohlásí jako `ODCHYLKA_CASU`;
- potvrzení času obsluhou za PINem (`potvrdCasTelefonu(token)`, [P2 A]; ne u hodin před `MIN_CAS_KODU_S`, před ověřeným časem FS ani u roku mimo 2026–2099): verdikt se v transakci přepočítá, token nese důvod a prostředí, okno 10 min, vylučování podle snímku `idT`/`idC`, audit `NEVEROHODNY_CAS("potvrzeno;…")`; PR 6 po prvním `PRIJATO` porovná `dat_prij` s `ted` (|Δ| > 600 s → `ODCHYLKA_CASU("zdroj=POTVRZENI")`);
- **[v3.9, PR 8 implementováno; `29` kap. 4]** pravidlo **2a** (`ODCHYLKA_OD_FS`): jistá odchylka od FS > 600 s (`|o| − n > 600 s`) blokuje prodej včetně „Zaplaceno“ (**O-C7 A:** 2a platí i na T2a a `zaevidujPropadlouQr`, obsluha potvrdí PINem); potvrzení platí 24 h, ±2 min, zaniká při prvním měření v pásmu `OK`/`VAROVANI`; autoritou je DB, PIN vynucuje `shared`. Pravidla 3 a 5 (před posledním záznamem, rok pod vlastními čísly) automaticky splní živá kotva (**O-C8**, `potvrzeno;…;zdroj=FS`). Měření se v PRODUKCI zapisuje jen s ověřeným podpisem, takže 2a a O-C8 jsou do fáze 5 neaktivní.
- `PLAYGROUND`: pravidla bez trezoru a bez potvrzení data; `JEN_OVERENI` kontrolu nespouští.

U hotovosti a storna proběhne přidělení ve stejné transakci jako vznik tržby. Po commitu se `(rok, Z, posledni)` zapíše do trezoru (**iOS Keychain i Android soubor mimo DB podle [K6 A], `24`; skutečný trezor PR 7**; jen PRODUKCE, nikdy rok > `rok(ted)`). Chyba zápisu prodej neruší.

**PR 5a (`24` kap. 14, podmínky merge; splněno):** (a) `kontrolaHodin`: `rok(ted) < R` → `NeverohodnyCas`, kde R = nejvyšší **potvrzený** rok (z řad vlastní nebo odložených DB, nebo rok, který mají v trezoru ≥ 2 položky s různým Z); osamělý odlehlý rok v trezoru jen varování (`ODCHYLKA_CASU`); **rok odložených DB se bere jen z věrohodně přečtených DB a jen roky ≤ rok(teď) + 1** [ODCHYLKA, `25` 0.8] (vadná odložená DB s rokem 2099 jinak nepotvrditelně zablokuje prodej; zbytkové riziko: hodiny o ≥ 2 roky zpět odložené DB neodhalí, chytí je pravidla 3 a 5, stavy řady a čas FS); (b) `prideleni` odmítne `(rok, Z, n)`, je-li `n ≤ posledni` v trezoru (všechny roky) – nutné i po potlačení `CIZI_ZNACKA` a po `potvrdPuvodniTelefon`, kdy se restart v témže běhu nekontroluje; (c) jediné místo přidělení volá `overZarizeniProProdej()` uvnitř `zapis {}`. Stav řady v trezoru se čte před prvním prodejem v běhu **single-flight** s limitem 3 s (vypršení = nedostupný trezor, kód `KOD_CASOVY_LIMIT`); `podporujeStavRady == false` v PRODUKCI → prodej stojí (`TREZOR_BEZ_PODPORY`, fail-closed), fronta běží (`25` 3.4, 0.8).

### 6.3 QR a propadlá čísla

- Číslo vzniká při zobrazení QR.
- **Kombinovaná platba (N3)**, podle `06` kap. 5.2 bod 4 (jedna tržba s celkovou částkou, část hotově, část QR): QR nese jen **část převodem**, `castka_qr = celkem − castHotove`. `zaplacenoQr` kontroluje `celkem − castHotove == castka_qr` a `celkem == rezervace.celkem`. Změna částky = zrušit a nová rezervace (jiný VS i částka v QR).
- Po pádu se rezervace nezneplatní. UI nabídne „Nedokončená QR platba č. X, Y Kč“ (`NedokoncenaQr` jen z **minulých běhů**; rezervace z tohoto běhu se nehlásí). Zrušit propadne číslo jako `ZRUSENO` (rezervace z tohoto běhu) nebo `NEDOKONCENO` (po pádu, klon, restart řady); `25` kap. 5.3, 5.4.
- **[náš výklad]** Propadlá čísla = mezery z neevidovaných tržeb (PP str. 10: nespojitá řada přípustná, „poplatník ji musí umět prokázat“). Evidence a export mezer s důvodem, časem a částkou. Dotaz na FS je v kap. 15.

### 6.4 Přechod roku

`RR` z okamžiku přidělení, nová řada se zakládá líně. Omezení „aktuální rok = `max(rok)`“ je popsané v kap. 4.2.

### 6.5 Více zařízení

V1 je jedno zařízení na provozovnu. Každé zařízení má vlastní Z a `id_pokl` a nikdy nesdílí počítadlo.

**PR 2c (hotovo; `24`, dříve návrh `22` kap. 8, rozhodnutí autora 13. 12. 2026):** [Q5 A] nová DB, která nenavazuje na dříve použitá čísla (restart řady, nová DB vedle odložené, nová DB s cizí značkou), dostane jen **„nové Z“**; volba „původní telefon“ ani posun řady se nenabízí. Vyloučená Z se čtou z odložených DB (jen pro čtení, zpevněně, `24` kap. 5.3) a ze všech stavů řady v trezoru (`nactiVolbuZ`; pravidla vylučování [K4 A] a neúplná volba [K3 A] v `24` kap. 5). Volba Z a `id_pokl` jsou **PR 5b** (`25` kap. 6), Z se vybírá náhodně z `volnaZ`; volba funguje i bez rozhodnutí (onboarding, nastavení). **[ODCHYLKA `24` 5.2]** `NOVA_DB` s nakonfigurovanou pokladnou a prázdnou evidencí smí potvrdit stávající Z bez zdroje `DB_POKLADNA`, jen při splnění (a)–(c) z `25` 6.1. Výchozí `id_pokl` = `MOBIL-` + 4 znaky z `[A-HJ-NP-Z2-9]` (bez 0/O, 1/I) [P4 A]; vyčerpání Z v1 jen srozumitelná hláška a podpora [P5 A]. [Q6 A] dialog se zeptá „Prodává se na původním telefonu dál?“: ano → nové Z i nové `id_pokl`, ne → nové Z, `id_pokl` beze změny (implementace PR 5b; O2 uzavřena podle P4 A).

### 6.6 Obnova ze zálohy, klon, přeinstalace

#### 6.6.1 Detekce (kap. 3.5 krok 7; N-2, N7)

**Stav: PR 2c hotovo.** Podrobný popis, rozhodovací tabulka (ř. P, 1–11), pseudokód a testy jsou v `24` (kap. 3–10); tabulka z `16` v3.6 je nahrazena souhrnem. Platí:

- **Důvody rozhodnutí** (`DuvodRozhodnuti`): `NOVA_DB` (existují odložené soubory, evidence nové DB je prázdná a značka ≠ `instalace`; nebo cizí značka při prázdné evidenci – iOS přeinstalace), `JINA_INSTALACE` (cizí značka, evidence neprázdná), `ZNACKA_CHYBI` (značka chybí a alias aktivního certifikátu neexistuje, nebo je klon nevyřešen), `RESTART_RADY` (trezor má pro stejné `(rok, Z)` větší `posledni` než DB). Rozhodnutí má jeden důvod; `NOVA_DB` se vyhodnocuje jako první, nezávisle na trezoru.
- **Značka `Nedostupny`** (nebo výjimka trezoru): detekce se přeskočí, běh je neúplný, `TREZOR_NEDOSTUPNY(op=…;kod=…)` 1× za 24 h, trvalé upozornění `TrezorNedostupny`; **R9 nikdy**. Dlouhodobě ([K5 A], > 72 h = ≥ 4 záznamy téhož detailu za 96 h) při tržbách v DB prodej stojí, odesílání běží.
- **Značka chybí, ale alias aktivního certifikátu existuje** a není nevyřešený klon: značka se zapíše znovu (`TREZOR_ZNACKA_OBNOVENA`), Z beze změny. **Nulová konfigurace** (nenakonfigurováno, prázdná evidence, [Q7 A]): značka bez dialogu (`BEZ_KONFIGURACE`). Zápis značky `false` → první konfigurace pokladny stojí, jinak jen opakovat.
- **Restart řady** (`podporujeStavRady`, i Android podle [K6 A] po dodání PR 7): porovnání podle `(rok, Z)` proti `stavyRady`; `vDb ≥ posledni` je OK (trezor smí být pozadu); jiná Z se nesrovnávají, slouží jen k vyloučení. Hodiny: kap. 6.2 (potvrzený rok).
- **[K2 A]** první zjištění `JINA_INSTALACE`/`ZNACKA_CHYBI` zapíše `KLON_INSTALACE(zjisteno;…)`; dokud není vyřešeno, klíč certifikátu není důkaz „tentýž telefon“ (label `nevyresenyKlon`).
- **Volba „tentýž telefon“** ([K1 A], `potvrdPuvodniTelefon`): jen Android, jen `ZNACKA_CHYBI`, nikdy výchozí, vždy vedle „nového Z“ ([Q5 A]); audit `ROZHODNUTI_ZARIZENI(volba=PUVODNI)` před zápisem značky.
- **Dialog** je před prvním prodejem (PR 5), **nikdy nemění ani nemaže data tržeb a řad**; PR 5 změní jen `pokladna.cislo_zarizeni` (+ `id_pokl`), po `ZNACKA_CHYBI`/`JINA_INSTALACE` i novou `db_info.instalace`, a audit `volba=NOVE_Z` v jedné transakci; **teprve potom** zapíše značku.
- **Po vyřešení se zapíše značka; stav řady v trezoru se jen přidává nebo zvyšuje** (`ulozStavRady` nikdy nesníží; rozpor z `16` v3.6 odstraněn, `24` nález 6). Stav řady zapisuje PR 5 po commitu čísla, krok 7 nikdy.
- **Potlačení opakované otázky:** jen u `CIZI_ZNACKA` (podklad obsahuje značku vázanou na trezor zařízení); `ZNACKA_CHYBI`, `NOVA_DB_ODLOZENE` a restart se nepotlačují (kopie DB s auditem vyřešení by potichu potlačila další klon, `24` kap. 7.3). „Situace se znovu nehlásí“ tedy **jen u cizí značky**. Selže-li zápis značky po vyřešení, otázka přijde znovu (fail-closed).
- **Nabídka Z** (`nactiVolbuZ`, `24` kap. 5.2): aktuální `pokladna.cislo_zarizeni` vždy tvrdě; řady a trezor: rok ≥ aktuální tvrdě, předchozí měkce, starší se ignorují ([K4 A]); odložené DB tvrdě, jsou-li nečitelné nebo mají rok ≥ aktuální − 1; osamělý odlehlý rok vylučuje své Z tvrdě. Nečitelná odložená DB nebo nevěrohodné hodiny → volba **neúplná**, nabídka Z vyžaduje výslovné potvrzení ([K3 A]). `volnaZ` prázdné → vyčerpání Z (O15). Historie obnov a Z ze zálohy přidá fáze 4 (aditivní `ZdrojZ`); výběr Z a varování při opakované obnově téže zálohy = PR 5 / fáze 4.
- **iPhone v PRODUKCI:** každá volba Z je neúplná (`Neuplnost.TrezorMuzeBytStary`), protože obnova iPhonu ze zálohy vrací trezor ve starém stavu (`54` kap. 7). Nejde-li DB vyloučit ze zálohy iPhonu, hlásí to trvalé upozornění `DbVZalozeTelefonu` (neblokuje).
- **Android přeinstalace** skončí na „značka chybí, nenakonfigurováno“ a nic nezjistí; řeší ji onboarding (PR 5, povinná otázka na dřívější používání) a [K6 A] (soubor stavu řady, PR 7).
- **PLAYGROUND** (Z = 0): bez dialogu, jen zapsat chybějící značku; do DB se nezapisuje.

#### 6.6.2 Obnova jako nedůvěryhodný vstup (R-2, D-a, D-7; fáze 4)

> **Změna 19. 12. 2026 (rozhodl autor, `43` kap. 8):** obnova **převezme celý ověřený soubor** místo přenosu po řádcích a jde spustit **jen na telefonu bez tržeb**. Závazný postup je v **`43` kap. 2**; body 3–5, 8 a 9 níže platí jen jako historie rozhodnutí. Místo triggerů obsah hlídá otisk schématu a společný validátor (`43` kap. 2.7). Platí dál: zpevněné čtení (bod 0), kontrola prostředí, potvrzení IBAN, jména a EIČ, nová `instalace`, nové Z a audit `OBNOVA_ZALOHY`.

0. **Čtení odložených a zálohových DB** (obnova, doslání z odložené DB, Z ze zálohy) jde zpevněnou továrnou `24` kap. 5.3 (`immutable=1`, `NOFOLLOW`, `DEFENSIVE`, `trusted_schema=OFF`, `cell_size_check`, allowlist DDL, limity a časový rozpočet), ne běžným spojením.
1. **Manifest:** `formatZalohy`, `verzeSchematu`, `prostredi`, `id_zalohy`, `vytvoreno`. U staré zálohy varování s datem. Prostředí musí odpovídat cílové DB. Produkční zálohu do debug buildu nelze obnovit (R25).
2. **Příprava:** `PokladnaCore` zavřít, WorkManager a BGTask zastavit (zrušit naplánované práce).
3. **Kopie zálohy:** dočasná kopie, starší schéma nejdřív migrovat v ní. `integrity_check`, `foreign_key_check`: `foreign_key_check` **uvnitř transakce přes pomocník `PragmySchematu`** (pravidlo v kap. 3.5 krok 4; jinak na Androidu 12 po migraci kopie falešně „bez porušení“). `integrity_check` je z pravidla vyňat (ověřuje schema cookie, přepíná se na čerstvé spojení jen pro čtení nebo běží před zpřístupněním API), jinak by transakce blokovala prodej.
4. **Nová DB** (nový soubor) ze schématu aplikace. Na připojení, které dělá `ATTACH`, nastavit `trusted_schema=OFF`, `cell_size_check=ON`, `mmap_size=0` a připojit kopii jen pro čtení jako `zaloha`. V `zaloha.sqlite_master` ověřit, že každý zdroj je `type='table'` s očekávanými sloupci (žádné views ani triggery místo tabulek). Používat **jen plně kvalifikované názvy** (`zaloha.trzba`). Schéma a triggery zálohy se nikdy nespouštějí.
5. **Přenos přes `INSERT … SELECT`** (řada se přehrává **po jednom**, číslo za číslem – triggery `rada_po_jedne`, `cislo_z_rady`, `trzba_shoda_cisla`, `25` kap. 2.5; před změnou instalace se zapíše audit `OBNOVA_ZALOHY`, který trigger `db_info_instalace_audit` vyžaduje):
   - **pořadí přehrání (D6, PR 2):** každá tržba vznikne jako `CEKA` (`trzba_vznik`), pak její pokusy **v pořadí `id`**, každý vznikne jako `PROBIHA` (`pokus_vznik`: jen `PROBIHA` k `CEKA`, `prvni_zaslani` podle historie) a hned se ukončí původním stavem (pokus `PROBIHA` ze zálohy jako `PRERUSENO`), pak varování, nakonec konečný stav tržby (`UPDATE` na `POTVRZENA` ověří triggery `trzba_potvrzeni` a v PRODUKCI `trzba_potvrzeni_podpis` – obnova proto musí přenést `podpis_overen` pokusu ze zálohy, jinak potvrzení selže; `ODMITNUTA`);
   - **čísla s rezervací** (v záloze `POUZITO`, `PROPADLO` i `REZERVOVANO`): rezervace a její položky vzniknou jen k číslu `REZERVOVANO` (D3, D4), proto **postupně po jednom**: číslo jako `REZERVOVANO` → rezervace a položky → `pouzitRezervaci` (bylo `POUZITO`) nebo `propadnout` (bylo `PROPADLO`; `REZERVOVANO` ze zálohy jako `PROPADLO` / `OBNOVA_ZALOHY`) → další číslo; najednou smí existovat jen jedna rezervace (`cislo_jedna_rezervace`);
   - **pokusy po jednom:** vložit a hned ukončit, teprve pak další (`pokus_jeden_bezici`); `INSERT … SELECT` celé sady pokusů nejde;
   - certifikáty jen s aliasem prostředí cílové DB (`certifikat_prostredi`, D12);
   - **certifikáty a jejich audit (v3.10, požadavek pro fázi 4 – rozhodnout před zmrazením v1):** certifikáty se vkládají **neaktivní** (`certifikat_vznik_neaktivni`), aktivní ze zálohy se aktivuje jen s auditem `CERTIFIKAT_AKTIVACE` jako posledním záznamem (`certifikat_aktivace_audit`). Finální `CERTIFIKAT_AKTIVACE` nese **původní řez ze zálohy** (`pokus=` posledního auditu aktivace v záloze), ne aktuální `max(id)` – jinak by se ztratil historický kód 4 (pokusy před řezem by se po obnově počítaly jako po aktivaci). Kvůli horní mezi (`udalost_certifikat_rez`: řez ≤ poslední pokus) musí audit s řezem jít **až po přehrání pokusů s `id ≤ řez`** (id pokusů se při obnově zachovávají, jinak by řez neodpovídal). Přehrávané auditní záznamy ze zálohy (`CERTIFIKAT_IMPORT`/`AKTIVACE`) projdou stejnými triggery tvaru i řezu – pořadí přehrání `udalost` × pokusy je třeba navrhnout s fází 4.
6. **Kontrola obsahu:** atributy `data_xml` (přes `MiniXml`) proti sloupcům, formát a vazby `porad_cis`, prostředí, `ciselna_rada.posledni ≥ max(poradi)`.
7. Uživatel potvrdí IBAN, jméno a EIČ.
8. Má-li aktuální DB `CEKA`/`ODMITNUTA` nebo novější tržby, obnovu odmítnout, nebo vyžadovat výslovné potvrzení se seznamem.
9. **Výměna souborů** (`.db`, `-wal`, `-shm`) se zavřeným driverem. Nahrazovaná DB zůstane jako `….db.pred-obnovou-<čas>`.
10. Nová `instalace` + značka v trezoru, volba Z (6.6.1), ověření aliasů certifikátů (jinak import `.p12`), `udalost(OBNOVA_ZALOHY)` s `id_zalohy`.

**Záloha v1 (R23):** nešifrovaná, s rozšířeným upozorněním (EIČ může obsahovat RČ, IBAN, adresa, tržby), jen přes systémový výběr umístění nebo sdílení. Heslo AES-GCM ve v1.x. Snímek přes `VACUUM INTO`.

---

## 7. Prostředí playground / produkce (R1, R22)

Samostatná DB pro každé prostředí + `trzba.prostredi` + triggery.

**3. vrstva B-2 v `core` (v3.10, [F6], `28`, `19`, `20`):** `PolitikaProstredi` s vlastní konstantou `OSTRY_PROVOZ_CORE` (spolu s konstantou z `eet` obě `true`) a vazbou na `podpisOveren` (injektovaný `ZdrojOvereniPodpisu`; tripwire testy proti `{ true }`). `Prijato` bez ověřeného podpisu FS v PRODUKCI = neplatná odpověď `PODPIS_NEOVEREN` (`26` D11). Fáze 5 přepíná dvě konstanty a dodá zdroj `podpisOveren`; do té doby se do PRODUKCE neodesílá.

| Build | DB a režim | Odesílání |
|---|---|---|
| `debug` | playground, `PLNY` | jen PG; produkční zálohu nelze obnovit |
| `release` | produkce, `PLNY` | jen produkce |
| `release`, proces `:zkouska` (zkušební režim, `45`) | playground, `PLNY`, vlastní adresář; smí prodávat | **nic**, odesílač ani klíč v procesu nejsou |

Vývojářský režim (`JEN_OVERENI`) je od 19. 12. 2026 zrušený, hodnota ve schématu zůstává nevyužitá.

**Brána B-2 (`19` kap. 3.7):** od fáze 5 **otevřená** (`17` kap. 2). Do té doby byla konstanta `OVERENI_PODPISU_ODPOVEDI` `false`; při zavření platí: `posliSoap(PRODUKCE)` hází `IllegalStateException` a aktivace produkční DB končí blokací `PROSTREDI_NEPOVOLENO`. Brána platí i pro ověřovací mód (O14 v `20`): v release nejde do fáze 5 ani test spojení v onboardingu, první produkční odpověď (a test spojení) lze ověřit až po přepnutí brány.

Vrstvy ochrany:

1. neměnné `db_info` (prostředí, režim), ochrana proti INSERT/DELETE;
2. trigger `trzba_vznik`;
3. `PokladnaCore` a `EetOdesilac` vázané na prostředí DB + `check`;
4. `PolitikaProstredi`;
5. kontrola `test` a `-ff` v odpovědi (trigger `trzba_potvrzeni`) a **v PRODUKCI potvrzení jen s ověřeným podpisem odpovědi FS** (`podpis_overen = 1`, trigger `trzba_potvrzeni_podpis`; 4. pojistka B-2 vedle konstanty v `eet`, `OSTRY_PROVOZ_CORE` a `ZdrojOvereniPodpisu`; Q-d A, autor 15. 12. 2026);
6. prostředí certifikátu podle vydavatele (N-4);
7. záloha jen do téhož prostředí;
8. test s `MockEngine`: host požadavku = host `EetEnvironment`.

---

## 8. Migrace a verzování schématu

- Pravdou jsou `.sq`, migrace `.sqm`, `verifyMigrations = true`, `core/src/commonMain/sqldelight/databases/1.db` v repu (`.gitattributes`: `*.db binary`). Úlohy (ověřeno, PR 2): `:core:generateCommonMainPokladnaDbSchema` vytvoří `1.db`, `:core:verifyCommonMainPokladnaDbMigration` ověří, agregát `:core:verifySqlDelightMigration` (napojený na `check`). CI (`jvm-android`): `:core:jvmTest`, `tools/ci/kontrola-sql.sh --samotest`, `tools/ci/kontrola-sql.sh`, `:core:verifySqlDelightMigration`; job `ios`: `:core:iosSimulatorArm64Test`.
- **Do zmrazení v1 (R12)** se schéma mění bez `.sqm`: `1.db` se v každém commitu se změnou DDL přegeneruje (nejdřív smazat, pak generovat) a vývojové DB se smažou. DB z PR 1 nejsou podporované. Generování spouštět **samostatně**, ne v jednom běhu Gradlu s `generateCommonMainPokladnaDbInterface` (výstup leží ve zdrojové složce SQLDelight a validace Gradlu ohlásí implicitní závislost).
- Bez `.sqm` úloha porovná `1.db` s čerstvou DB z `.sq`; definice normalizuje (komentáře, bílé znaky, velikost písmen). **Negativní kontrola (PR 2):** změna triggeru `rada_nemazat` (`… WHEN 0`) bez přegenerování → úloha selže (`/tables[ciselna_rada]/triggers[ciselna_rada.rada_nemazat]/actionStatement - CHANGED`), stejně jako `Schema1DbJvmTest` a testy mazání. `1.db` se nikdy neporovnává bajtově (hlavička závisí na verzi sqlite-jdbc); `Schema1DbJvmTest` porovnává normalizovaný text SQL a ověřuje, že `1.db` nemá data ani volné stránky.
- **Test upgradu:** vzorek `v<N>-vzorek.db`, migrace, srovnání normalizovaného `sqlite_master` (včetně triggerů) s čerstvou DB, **počty řádků a SHA-256 obsahu všech tabulek evidence** (ne jen `data_xml`), integrita.
- **Na zařízení:** snímek `VACUUM INTO` před migrací (**PR 2b hotovo**, `22` kap. 7): nejdřív identita DB (bez zápisu a snímku), kontrola `synchronous = FULL` (jinak bez migrace) a volného místa (`2 × velikost + 10 MiB`, jinak `ChybaIo(13)`); `VACUUM INTO` do `.tmp` → fsync souboru → přejmenování na `….db.pred-migraci-v<N>` → fsync adresáře. `N` = verze **před** migrací. Existující snímek se znovu použije jen po ověření přes `CteciDb` (`user_version`, `instalace`, otisk obsahu `max(id)`/`count(*)` tabulek evidence); jinak vznikne nový s pořadím `-2`, `-3`. Migrace běží v transakci s `udalost(MIGRACE)` a značkou R5, pak synchronní `quick_check` (přes pomocník, kap. 3.5 krok 4). Chyba SQL v migraci → `MigraceSelhala` (rollback, snímek zůstává). **Retence:** snímky se nemažou; pravidlo se rozhodne s první skutečnou migrací po zmrazení v1, mazat jen snímek, jehož migrovaná DB prošla `integrity_check`.
- **Výměna vyměnitelných triggerů po zmrazení v1 (v3.10, O11 [F2], Z11):** povolení je **po objektech** (commit `1163c01`). `tools/ci/kontrola-sql-povoleno.txt` má dva druhy řádků (pole oddělená tabulátorem): `vymenitelny<TAB>objekt<TAB>důvod` (objekt, který smí `.sqm` vyměnit) a `soubor.sqm<TAB>objekt<TAB>důvod<TAB>review` (v tomto `.sqm` smí být výměna objektu). **Výměna vyžaduje `DROP` i `CREATE` téhož objektu (téhož typu a názvu)**; samotný `DROP` nebo `CREATE` jiného objektu se odmítne. Výčtové triggery se vyměňují po dvojicích `_i`/`_u` (fail-closed `NOT IN`); `udalost_overeni_spojeni`, `udalost_certifikat_detail`, `trzba_storno` a `trzba_vazba_nemenna` jsou samostatné. Vyměnitelné: `udalost_typ_i/_u`, `udalost_overeni_spojeni`, `udalost_certifikat_detail` (tvar auditu certifikátu, `31` kap. 5.5), `pokus_spoustec_i/_u`, `pokus_vysledek_i/_u`, `cislo_propadnuti_i/_u`, `trzba_storno`, `trzba_vazba_nemenna` a **index `trzba_porad_cis`** (náprava R17 (a), kap. 4.6). **Nevyměnitelné jsou i `certifikat_aktivace_audit`, `certifikat_vznik_neaktivni` a `udalost_certifikat_rez`** (`31` kap. 14; horní mez řezu – jen zpřísnit novým triggerem bez `DROP`). **`trzba_data_nemenna` vyměnitelný není** (řádek pro něj v seznamu kontrola odmítne), stejně jako `trzba_potvrzeni` a `trzba_potvrzeni_podpis` (pojistky B-2; Q-d A – nevyměnitelný, autor 15. 12. 2026; zpřísnit jen novým triggerem bez `DROP`, oslabit jen přestavbou schématu s review a novým rozhodnutím autora), `trzba_vznik`, `trzba_nemazat` a ostatní stráže evidence. Ostatní `DROP` (tabulky evidence, ostatní indexy, jiné triggery) povolené není. `kontrola-sql.pl` se nemění (Z11 platí, dnes žádný `.sqm`). Dopad: nový výčet = výměna triggeru, bez přestavby tabulky. **Otevřené:** otisk `sqlite_master` při startu (bz 5) není implementován (O16).
- **Pravidla (Q3 A, PR 2):** nikdy neměnit Data, žádné destruktivní migrace. **Tabulky evidence** (`ciselna_rada`, `cislo_dokladu`, `rezervace_qr`, `trzba`, `polozka`, `pokus_odeslani`, `varovani`, `certifikat`, `udalost`, `db_info`) **se nepřestavují**: povolené je jen `ADD COLUMN` a nové tabulky, triggery a indexy. Důvody: `DROP TABLE` rodičovské tabulky při zapnutých FK provede implicitní `DELETE` s kaskádou na evidenci, aniž se spustí triggery mazání; `PRAGMA foreign_keys` uvnitř transakce nemá účinek (Android `onUpgrade` běží v transakci). Přestavbu lze provést jen zvláštním postupem mimo transakci se snímkem, rozhodne se, až bude potřeba. `DROP TABLE`/`DROP TRIGGER`/`DROP INDEX` a `ALTER TABLE … RENAME/DROP` v `.sqm` kontrola SQL odmítne bez záznamu v `tools/ci/kontrola-sql-povoleno.txt` (soubor, důvod, odkaz na review).
- **Zmrazení v1** při prvním distribuovaném buildu (R12). Novější DB se neotevře.
- **v2 = `1.sqm`** (`48` kap. 3, první migrace vydané DB): výměna čtyř stráží mazání a dva nové triggery, tabulky a data beze změny. Výjimka z nevyměnitelnosti `trzba_nemazat` a dalších tří stráží: autor 22. 12. 2026 (`48` Q2 A), řádky v `tools/ci/kontrola-sql-povoleno.txt`. `1.db` a `1.sql` (vydaná v1) se už nemění.

---

## 9. Testovací strategie (JVM, `JdbcSqliteDriver`)

Hodiny, odesílač, trezor, poskytovatel certifikátu a „platforma“ (dostupnost souborů, kódy chyb) jsou fake. Korutiny `TestScope`.

| Oblast | Co testovat |
|---|---|
| Otevření DB | pragmy zpět, při neshodě chyba. **N-1:** zamčeno po prvním odemčení (trezor dostupný, soubory dostupné) → DB se otevře a dávka proběhne; před prvním odemčením (−25308, `EPERM`) → `NedostupnaDoOdemceni`, nic se nepřejmenuje ani nezaloží; obecná I/O chyba → `ChybaIo`, ne `Poskozena`/`Chybi`. **K-1:** poškozený soubor se nesmaže, jen odloží. **N-3:** poškození za běhu → příznak, zavření, `zdravi = POSKOZENA`, prodej i fronta stojí, přejmenování až při dalším otevření. Chybějící produkční DB → `Chybi`; novější schéma → odmítnuto; obnova po pádu dřív, než je API dostupné. |
| Otevření DB – PR 2b | `22` kap. 11: poruchy na k-té souborové operaci (odložení, snímek, čtení), invariant „nic se nesmaže“ (multimnožina SHA-256), tabulka mapování výjimek, registr a zavírání (`ZavreniTest`), příznak a [Q1 A] (`PriznakKontrolaTest`), `NedokoncenaQr` a `OdlozeneDb`, obnova po pádu, `ZapisovaTransakceTest` (drift pragmat), `VypisyTest` (bez cest, značek a otisků), `PragmySchematuTest`; na zařízení `AndroidLocaleTest` ([Q3 A]) a drift `synchronous`/`foreign_keys`/`recursive_triggers`; opt-in `MereniKontrolyTest` (`09` kap. 6, `11`) |
| Klon a restart (**PR 2c, hotovo**) | podrobně `24` kap. 10: `KlonOtevreniTest`, `PotlaceniTest`, `RozhodnutiZarizeniTest`, `CteniZarizeniTest`, `VolbaZSoubehTest`, `VypisyZarizeniTest`, `DetekceZarizeniTest`, `VyloucenaZTest`, `ZarizeniTrezorKontrakt`, `PragueTimeRokTest`, opt-in `MereniCteniOdlozenychTest`; všechny řádky rozhodovací tabulky, `Nedostupny` → bez dialogu, potlačení jen `CIZI_ZNACKA`, K2 A, K5 A, zpevněné čtení nedůvěryhodné DB. **Zbývá (PR 5, fáze 4):** výběr Z se zápisem, Z ze zálohy a z historie obnov, varování při opakované obnově téže zálohy |
| Schéma a triggery | CHECK, UNIQUE, FK; neměnnost Dat, položek (a `SET NULL` na jiném sloupci projde, N11), certifikátu, identity čísla, `rezervace_qr` (D-c), `db_info`; `INSERT OR REPLACE` a DELETE `db_info` selžou; tržba jen `CEKA` s číslem `POUZITO` a účelem; `JEN_OVERENI` bez tržeb; `POTVRZENA` bez pokusu `PRIJATO` selže; ukončený pokus nejde změnit; `udalost` append-only; ~~mazání jen starších roků~~ evidence se ve fázi 2 nemaže (D1); Z = 0 jen v PG. **PR 2 (commonTest: JVM, iOS, Android):** `SchemaSnimekTest` (zlatý seznam 64 objektů, žádná konfliktní klauzule ani komentář v DDL, triggery jen `BEFORE` a jen `SELECT RAISE(ABORT …)`, `integrity_check`, `foreign_key_check`, cíle FK = PK/UNIQUE); `VycetCheckTest` (kódy výčtů = literály CHECK, každý kód projde, cizí selže, `KodAdapter`); `KonfiguraceSchemaTest` (CHECK, mezní doba 1999/2000/20000/20001, Z podle prostředí i upsertem, bez `db_info` fail-closed); `CertifikatSchemaTest` (neměnnost 12 sloupců, `id`/`rowid`, jeden aktivní, alias podle prostředí D12); `CiselnaRadaSchemaTest` (rozsahy, řada neklesá, identita, `rada_z_prostredi`, formát `printf`, `poradi` ≤ 9 999 999, přechody, nemazat v každém stavu i roce); `RezervaceSchemaTest` (D3, D4); `TrzbaSchemaTest` (vznik, `JEN_OVERENI`, CHECK, neměnnost, potvrzení D11 vč. cizího pokusu, jiného POK, jiného `dat_prij` a z `ODMITNUTA`); `StornoSchemaTest`; `PolozkaSchemaTest` (N11 `ADD COLUMN` + `SET NULL`); `PokusSchemaTest` (`pokus_vznik`, `prvni_zaslani` po `LOKALNI_CHYBA`/`PRERUSENO`/`NEDORUCENO`, hlavička, ukončený pokus, varování); `UdalostSchemaTest`; `ZadneReplaceTest` (`INSERT OR REPLACE`, `REPLACE INTO`, `UPDATE OR REPLACE` i `SET rowid =` pro každý klíč včetně částečných indexů, u aktuálního i staršího roku; žádná tabulka evidence se nezmění); `KaskadyTest` (simulace fáze 4 bez `trzba_nemazat`: potomci jen kaskádou, prodej se stornem v jednom DELETE, storno přes rok blokuje smazání staršího roku). Pragmy: `ignore_check_constraints = 0` ve zpětném čtení. **v3.4 (kontrolor):** konzistence `stav` × `kod_chyby` × `duvod` (platné i neplatné kombinace každé skupiny), `certifikat_id` NOT NULL a FK, POK 39 znaků, potvrzení podle prostředí (`test` 1/NULL/0, `-ff`/`-FF`/jiná koncovka v PG i produkci, bez `db_info`), `trzba_porad_cis`, formát `eic_popl`/`id_pokl`, shoda `data_xml` (každý atribut zvlášť, haléře, záporné storno). |
| Schéma – schémový PR (v3.10) | `O11DiferencialniTest` (diferenciální: CHECK ze starého DDL × nové vyměnitelné triggery, INSERT i UPDATE, ~1500 náhodných kombinací na tabulku, vč. hodnot mimo výčet, NULL a malých písmen; staré DDL rozšířené o nové hodnoty výčtů jako reference); `SchemaFrontaTest` (stráž certifikátu v `pokus_vznik`, `trzba_odmitnuti` jen z `CEKA` s odmítnutým pokusem a kódem ≠ 4, `trzba_znovu_audit` s auditem `ZASAH_ODMITNUTA` vč. `UPDATE OR REPLACE` a hromadného `vse;do=`, index `trzba_odmitnute`); `StornoSchemaTest` (O10: vazba × `duvod_bez_vazby`, formát a shoda `puvodni_porad_cis`, dvojí vratka; N11: výjimka jen s posledním `ROCNI_MAZANI`, jen povolené sloupce); `UdalostSchemaTest` (`OVERENI_SPOJENI` formát, O12); `PotvrzeniPodpisTest` (Q-d A: prostředí × `podpis_overen` NULL/0/1, rozhoduje pokus potvrzení, obejití přes `UPDATE OR …`/UPSERT, bez `db_info`); `VycetCheckTest` (kódy výčtů = CHECK i vyměnitelné triggery, `DuvodBezVazby`); `PokusSchemaTest`, `TrzbaSchemaTest`, `CiziKliceTest`, `RezimKonfliktuTest` upraveny; `StareSchemaCheck` (referenční staré DDL pro diferenciální test); zlatý seznam objektů (`ZlatySeznam`) rozšířen. **Podmínka bz 5 ze schválení F2 – otisk `sqlite_master` při startu – není implementována (O16).** |
| Migrace | ověření migrací (`verifySqlDelightMigration`, negativní kontrola kap. 8); `Schema1DbJvmTest` (jen JVM: text SQL v `1.db` = čerstvá DB = zlatý seznam, žádná data, `freelist_count = 0`); upgrade ze vzorku (`sqlite_master`, počty a SHA-256 všech tabulek evidence); snímek |
| Číselná řada | souvislost; přechod roku; **D-d:** hodiny před `MIN_CAS_KODU_S` nebo před poslední tržbou (víc než 5 min), před ověřeným časem FS, rok pod potvrzeným rokem → `NeverohodnyCas`, žádné číslo (**pauza > 1 rok prodej neblokuje**, pravidlo `rok > rok(dat_prij) + 1` neexistuje); testy PR 5a podrobně `25` kap. 11 (`PrideleniCislaTest`, `KontrolaHodinTest`, `ProdejHotoveTest`, `QrRezervaceTest`, `StornoTest`, `SchemaPr5Test`, `kontrola-sql.sh --samotest`, opt-in `MereniProdejeTest`); QR: `celkem − castHotove ≠ castka_qr` → chyba (N3), kombinovaná platba uloží správný rozpad; souběh 100 korutin |
| Data | bajtově shodná Data u všech pokusů; UUID různé; `prvni_zaslani` po `LOKALNI_CHYBA` opět true |
| Automat | tabulka 5.2 (každý řádek). **K1, K2.** **N1:** neúspěšný první pokus, síť beze změny → doslání naplánované. **N4:** spouštěč přijde těsně před `unlock` → další průchod proběhne; `RUCNE` během dávky ukončené `CEKA_NA_SIT` → nový průchod. **K6:** trvalý kód 8 nezablokuje ostatní. **N10:** `PRIJATO` zruší backoff kódu 8, ne backoff neplatné odpovědi. **T5r:** chyba zápisu `PRIJATO` → opakovaný zápis uspěje; trvalé selhání → `PRERUSENO` + audit, tržba `CEKA`. Kritická neplatná odpověď → konec + blokace; −1 bez UUID; Fault Server/Client; potvrzená tržba se nikdy neodešle. |
| Blokace | každá blokace vzniká a uvolňuje se podle 5.3 a přežije restart; **N6:** `NEDORUCENO`/`DOCASNA_CHYBA` po kódu 4 blokaci neruší; **N14:** `PODPIS` → automatický pokus po 15 min; **D-f:** `KLIC_DOCASNE_NEDOSTUPNY` 2× v popředí odemčeno → `PODPIS`; při blokaci tržba vzniká; **R27:** u `CERT_NEPOUZITELNY`, `PODPIS`, `PROSTREDI_NEPOVOLENO` se první pokus neprovede (`PRVNI_POKUS_BLOKOVAN`), u `CERTIFIKAT_ODMITNUT`, `EIC`, `SYSTEMOVA`, `ODPOVED_PROSTREDI` se provede a dávka přesto neběží; `PRIJATO` prvního pokusu blokaci zruší. **R29:** 2× jiný kladný kód → bez `SYSTEMOVA`. **R27 upřesnění:** pokus s `pri_blokaci = 1` a výsledkem kód 3 / kritická neplatná odpověď / kód 6 blokaci nezruší ani nenahradí (`ODPOVED_PROSTREDI`, `SYSTEMOVA`, `CERTIFIKAT_ODMITNUT` trvají); `PRIJATO` při blokaci → dávka doslala frontu; souběh (certifikát v rezervě mezi kontrolou a pokusem) → `PRVNI_POKUS_BLOKOVAN`; `znovuZaraditVse` (C2, `ZnovuZaraditVseTest`) vrátí všechny `ODMITNUTA` se stejnými Daty a jedním auditem |
| Certifikát (PR 4) | N-4: PG certifikát do produkční DB → odmítnut; produkční do PG → odmítnut; neznámé OID u produkčního vydavatele → varování + potvrzení; N13: A → B → A aktivuje původní řádek a obnoví klíč; parser DER: diferenciální test proti `X509Certificate`, fuzzing, BER odmítnut |
| Lhůty a backoff | hranice 24/48 h, časovač, zrušení upozornění; `SIT` resetuje jen `NEDORUCENO`; `respektujeBackoff` |
| Prostředí, integrace | odesílač jiného prostředí → výjimka; host = `EetEnvironment`; `MockEngine` + RSA klíč: Data v těle = `data_xml`, ≤ 12 kB, bez retry a redirectů |
| Obnova (fáze 4) | ATTACH s view místo tabulky → odmítnuto; `PROBIHA` ze zálohy → `PRERUSENO`; nahrazovaná DB zůstane jako snímek |

---

## 10. Závislosti na modulu `eet`

| # | Nález | Místo | Návrh |
|---|---|---|---|
| E1 | **HOTOVO (`18`, PR 3a)** parser nečte `uuid_zpravy` | `eet/src/commonMain/kotlin/cz/ok3nko/eet/xml/EetResponseParser.kt:33-46`; `EetResult.kt:12-31` | `uuidZpravy: String?` ve všech výsledcích, u `Chyba` volitelné (příklad 3 rozhraní) |
| E2 | **HOTOVO (`18`, PR 3a)** prázdný POK = `Prijato` | `EetResponseParser.kt:40` | `NeplatnaOdpoved(duvod, surovyPok)` |
| E3 | **HOTOVO (`18`, PR 3a)** `datPrij` je text | `EetResult.kt:14` | parser xsd:dateTime → epoch s |
| E4 | **HOTOVO (`18`, PR 3a)** chybí HTTP status a `faultcode` | `EetClient.kt:24-30`; `EetResponseParser.kt:25-29` | `httpStatus`; `faultcode` (`Server`/`Receiver` vs. `Client`/`Sender`): SOAP 1.1 QName, porovnávat lokální část před první tečkou (`soap:Server.Busy` = `Server`), `Sender`/`Receiver` (SOAP 1.2) jen obranně, jinak nerozpoznaný (R28); Fault bez kódu = `NeplatnaOdpoved(STRUKTURA)`. Namespace prefixu se nekontroluje (`MiniXml` ho neřeší), záměrně. `ResponseParserTest`: bez prefixu, `Server.Busy`, jiná velikost písmen (→ nerozpoznaný), `Sender`, `Receiver` |
| E5 | podpis mimo `try`, pevný timeout, zachytává `TimeoutCancellationException` | `EetClient.kt:42`, `:52-69` | `priprav(signer, …)` + `odesli(zprava, timeoutMs)` s `withTimeoutOrNull`; typované výjimky podpisu (dočasně nedostupný jen pro konkrétní kódy, D-f). **Ve 3b doplnit (bezpecak k PR 3a):** `EetSigner.kt:41` `Regex("CZ\\d{8,10}").find` → `[0-9]` a `matchEntire`/kotvení |
| E6 | **vyřešeno v `19`, PR 3c (implementováno 12. 12. 2026).** F1 (OkHttp `retryOnConnectionFailure`), F8 (`SaveBody` → limit v `execute { }`), F18 (503 + `Retry-After: 0`) ošetřeny; iOS `handleChallenge` ruší HTTP výzvy 401. Původní zadání: transport | `Platform.android.kt:6`, JVM, `Platform.ios.kt:8` | `retryOnConnectionFailure(false)`, `followRedirects(false)`, HTTP/1.1, timeouty enginu, limit těla ~64 kB, bez `HttpRequestRetry` a Ktor `Logging` v release; Darwin bez background session, HTTP/1.1 nejde vynutit (O3). **Doplnit (bezpecak k PR 3a):** `bodyAsText()` bez limitu → limit při čtení těla; `followRedirects(false)` i pro Darwin a ověřit chování NSURLSession u 307/308 POST; pinning bezpecak navrhuje zvážit, ale `02` kap. 1.2 a `17` kap. 2 říkají „nepinovat“ → **rozhodne autor v 3c** |
| E7 | iOS nevrací `notAfter` | `P12Loader.ios.kt:95` | striktní parser DER v `commonMain` (validity, CN, issuer, AKI, certificatePolicies, otisk), limit ~8 kB, BER odmítnout, selhání = odmítnutý import; navíc otisky certifikátů řetězce z `.p12` (N-4) |
| E8 | **HOTOVO (PR 2c, `24` kap. 6.1)** `PragueTime` nemá veřejný rok | `PragueTime.kt:53` | `PragueTime.rok(epoch)` (test `PragueTimeRokTest`, `verify_prague_time.py`) |
| E9 | pevný alias | `P12Loader.android.kt:22`, `:39-48`, `:58` | alias jako parametr, `containsAlias`, nepřepisovat; opakovaný import podle otisku (N13); iOS `AfterFirstUnlockThisDeviceOnly` (`P12Loader.ios.kt:50`); Android mapovat přechodné chyby (`KeyStoreException.isTransientFailure`, API 33+) na „dočasně nedostupný“ (N14) |

---

## 11. Model hrozeb a rizika

**Aktiva:**

| # | Aktivum |
|---|---|
| A1 | klíč certifikátu |
| A2 | fronta a tržby |
| A3 | neměnnost Dat |
| A4 | číselná řada |
| A5 | osobní a obchodní údaje |
| A6 | oddělení prostředí |
| A7 | záloha |

**Útočníci a příčiny:**

| # | Útočník / příčina |
|---|---|
| U1 | nálezce zamčeného telefonu |
| U2 | síťový útočník |
| U3 | škodlivá aplikace |
| U4 | podvržená záloha |
| U5 | chyba vlastního kódu |
| U6 | cloudová záloha nebo přenos zařízení |
| U7 | root/jailbreak – mimo rozsah |
| U8 | insider: majitel nebo obsluha ovládá hodiny, UI a PIN (potvrzení času, storno); opatření a hrozby R1–R15: `25` kap. 13 |

| Hrozba | Aktiva | Opatření |
|---|---|---|
| U5 změní Data, smaže frontu, pošle jinam, přepíše POK | A2, A3, A6 | triggery a CHECK, vrstvy z kap. 7, zákaz OR REPLACE, testy |
| Ztráta commitu při vybití | A2 | `synchronous=FULL` se zpětným čtením; iOS navíc `fullfsync` a `checkpoint_fullfsync` se zpětným čtením (O4, 26. 12. 2026) |
| Poškozená DB smazána nebo nahrazena prázdnou; I/O chyba vyložená jako poškození | A2, A4 | kap. 3.5 kroky 1, 2, 6 (N-1, N-3, K-1) |
| Zamčený telefon zastaví doslání na iOS | A2 | sonda skutečného přístupu, `AfterFirstUnlock`, `CompleteUntilFirstUserAuthentication` (N-1, R19) |
| U4 škodlivá záloha (views, triggery, nekonzistence) | A2–A5 | kap. 6.6.2 (R-2, D-a) |
| U6 klon DB, kolize řady | A4 | `dataExtractionRules` (vše), `isExcludedFromBackup`, detekce 6.6.1 |
| Android přepíše `android_metadata` po změně jazyka telefonu dřív, než se DB zkontroluje (u skrytě poškozené DB zápis do poškozeného souboru) | A2 | riziko přijato ([Q3 A]), ověřeno `AndroidLocaleTest` (schéma i `quick_check` beze změny), odložení data zachová |
| Poškození za běhu: zápis příznaku a odložení při dalším otevření | A2, A4 | příznak = atomický žurnál, vše bez přepisu a mazání (`22` kap. 6), invariant v testech; zavření DB při `zavri()` provede checkpoint WAL, test porovnává stav po zavření |
| Tržby `CEKA` v odložené DB nikdo nedošle | A2 | trvalé kritické `OdlozeneDb`, notifikace 24 h se nezruší (kap. 5.9), doslání z odložené DB před ostrým provozem (O14) |
| Falešný poplachem vyvolaná změna Z | A4 | `Nedostupny` → bez dialogu, heuristika aliasu, volba „toto je původní telefon“ jen na Androidu při chybějící značce a nikdy jako výchozí ([K1 A]) |
| Hodiny zařízení posunuté oproti FS (U8, podvržená odpověď, nespolehlivé monotónní hodiny, duplicita s původním `dat_prij`; H1–H11) | A2, A4 | pravidlo 2a a potvrzení PINem, měření jen z prvního zaslání, kotva jen z ověřeného `Prijato` (PRODUKCE s podpisem, fáze 5), kontrola spánku, rate-limity v paměti podle mono; podrobně `29` kap. 14 |
| K2r potlačení vyřešení se kopíruje s DB | A4 | potlačitelný jen `CIZI_ZNACKA` (obsahuje značku z trezoru); `ZNACKA_CHYBI`, `NOVA_DB_ODLOZENE` a restart nikdy (`24` 7.3, 12) |
| K3r import certifikátu „vypere“ nevyřešený klon | A4 | [K2 A] `KLON_INSTALACE(zjisteno)`; zbytek (přechodná chyba přesně na 1. startu klonu) přijat |
| K4r stejný `.p12` na více zařízeních, Android ř. 9 bez vazby na instalaci | A4 | ř. 9 jen bez nevyřešeného klonu; iOS vazba na `instalace` jen proti přeinstalaci; Android přijato |
| K6r nečitelná odložená DB → neznámé Z | A4 | [K3 A] neúplná volba, výslovné potvrzení obsluhy (PR 5) |
| K8r trvale nedostupný nebo vyhazující trezor, trvale nezapsaná značka | A4 | [K5 A] po > 72 h při tržbách v DB prodej stojí (fronta běží); neočekávaná chyba = každý kód mimo `prechodneKody` (Android od PR 7a `{KOD_KEYSTORE_PRECHODNY}`, iOS po PR A `52` `{−25308}`) |
| K10r podvržený soubor v adresáři DB (chyba parseru, nekonečné čtení) | A2, A4 | zpevněné čtení `24` 5.3: `lstat`/`NOFOLLOW`, limity, `DEFENSIVE`, `trusted_schema=OFF`, `cell_size_check`, `mmap_size=0`, allowlist DDL, jen literální `SELECT` s `LIMIT`, časový rozpočet 2 s/soubor a 5 s celkem; kontrola Z14a–d |
| K11r iOS přímý přenos zařízení × `isExcludedFromBackup` | A4 | neověřeno, ověřit v PR 7 |
| K14r `CIZI_ZNACKA` není plně vázaný na zařízení (root, zásah do Keychainu) | A4 | přijato, root/jailbreak mimo rozsah (U7) |
| K15r osamělý odlehlý rok v trezoru | A4 | vylučuje jen svá Z; kontrolu hodin ani restart neblokuje bez potvrzení (kap. 6.2) |
| Vadný nebo podvržený soubor trezoru (stav řady, čas FS) – PR 7a | A4 | součet SHA-256 chrání proti poškození, ne útočníkovi (`32` kap. 10, H-T1); čtení `NOFOLLOW_LINKS`, limit 16 KiB, vadný → `KOD_TREZOR_VADNY` bez přepisu; oprava jen přejmenováním (nikdy mazání) s auditem, maxima jen z paměti běhu, nikdy z DB (`32` kap. 3.4) |
| Záměna `.p12` mezi prostředími | A6 | kontrola vydavatele (N-4) |
| Nevěrohodné hodiny → špatné `dat_trzby` a rok čísla | A3, A4 | kontrola D-d, `ODCHYLKA_CASU` |
| U2 podvržená odpověď | A2 | TLS bez výjimek, kontrola POK/UUID/`test`; ověření podpisu odpovědi je brána v kódu (B-2, kap. 7), do fáze 5 produkce nepovolená |
| U2 nepodepsané záporné odpovědi (B-3) | A2 | **podvrhnutelné i po fázi 5** (Chyba/Fault nejsou podepsané). UX zásahu: „Zkusit znovu (stejná Data)“ první volba, zobrazit `transactionId` |
| U2 obří tělo, slowloris | A2 | limit 64 KiB po dekompresi, pojistka enginu 30 s; na Darwinu omezeno časem do zrušení |
| HTTP/3 (`Alt-Svc`) | A2 | produkce neověřeno, zopakovat před ostrým provozem (O3) |
| iOS 401 `Negotiate` | A2 | CFNetwork zopakuje POST, `handleChallenge` nepomůže; **přijaté riziko**, hlídač test `znamaChyba401NegotiatePosilaPostDvakrat` |
| Uživatelská CA na iOS | A2 | přijaté riziko A (Android: NSC bez uživatelských CA) |
| Transport zopakuje POST | A2 | E6 |
| Vadný certifikát, přechodné chyby úložiště klíčů | A2 | blokace (5.3) s automatickým pokusem, import s kontrolou |
| Poloprůhledné nebo částečné překrytí cizí aplikace (U3, tapjacking) přes potvrzení storna, výměny certifikátu nebo obnovy zálohy | A1, A2 | **přijaté riziko** (autor 25. 12. 2026): vyžaduje škodlivou aplikaci, které uživatel povolil „Zobrazení přes jiné aplikace“, a přesné načasování. Android 12+ zahodí dotyk procházející cizím překrytím s krytím nad 80 %; poloprůhledné překrytí a překrytí jen části obrazovky mimo místo dotyku ne. Nechtěné storno je zaznamenané a napravitelné novou tržbou, obnova jde jen do telefonu bez tržeb, roční mazání chrání opsání roku. Ochrana (`setHideOverlayWindows`, filtr zakrytých dotyků) se nestaví |
| Únik osobních údajů z logů, exportu, zálohy | A5 | D-3, upozornění u zálohy, neutralizace vzorců v CSV |
| Výpis chyb SQLiteru (SQL, texty RAISE, stack trace) do logu zařízení na iOS | A5 | SQLiter na iOS bez výpisu (tichý logger, autor 15. 12. 2026 – A); chyby DB jen přes výjimky do core a Kermit s redakcí (typ a kód) |
| Rozdíl SQLite mezi platformami | A2 | dialekt 3.30, testy na iOS, kontrolní bod na Androidu 12 |
| Max. 9 čísel zařízení | A4 | výběr Z vylučuje jen aktuální rok a historii; později nový formát |
| Ruční vstupy kontrolované přes `isDigit` (částky, datum, IČO, ID jednotky, poslední číslo účtenky) propustí ne-ASCII číslice (např. arabsko-indické, plnošířkové) | A2, A4 | **nízké, přijaté riziko** (autor 25. 12. 2026), neopravuje se: vstup zadává obsluha sama na vlastním telefonu a číselná klávesnice nabízí jen 0–9. Kód verze a tvar EIČ přijímají jen 0–9 (#194) |
| iOS: restart a první odemčení, pozadí a BGTask neověřené ručně (`54` B-iOS-6, 7); obnova zálohy na samotném iPhonu (B-iOS-10 jen zúženě: uložení z iPhonu a obnova na Androidu splněno 28. 12. 2026, `09` kap. 13) | A2, A4 | **přijaté riziko** (autor 26. 12. 2026), B-iOS-6 a 7 neblokují (`54` kap. 0.2a). Nejhorší výsledek je čekající tržba, srozumitelná chyba nebo odložená DB s dosláním z ní (kap. 5.9); potvrzená data se neztratí. Čekající tržba ale znamená doslání později než „bezodkladně“ a bez otevření aplikace i po 48 h (§ 20, § 24 nese poplatník), rozšíření zbytkového rizika `52` Q22 A / `26` D12. R7 a oznámení 2 a 40 h nezávisí na BGTask. Ověřeno: Keychain po restartu (kontrakt C0), návrat do aplikace (kroky C1, C2 ručního postupu), ochrana souborů (krok A4), `09` kap. 13; před prvním odemčením jen simulátor |

---

## 12. Rozhodnutí

| # | Otázka | Varianty | Doporučeno / schváleno | Stav |
|---|---|---|---|---|
| R1 | Oddělení prostředí | A: jedna DB + sloupec; **B: DB pro každé prostředí + triggery** | B | **SCHVÁLENO autorem 12. 12. 2026** (varianta B) |
| R2 | Uložení Data | **řetězec autoritativní + sloupce + trigger** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R3 | Odesílání v běhu | **pokus `PROBIHA` + částečný index** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R4 | Souběh | **zámek dávky bez ztráty probuzení (N4) + nárok v DB; první pokus mimo dávku přes `poVysledku` (N1)** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R5 | Timeout opakování | **`max(mezní doba, 10 s)`** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R6 | Backoff | **exponenciální 15 s → 10 min; síť resetuje jen `NEDORUCENO`; backoff tržby u 8 a neplatné odpovědi; `PRIJATO` ruší backoff kódu 8** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R7 | Upozornění bez POK | 24 h | 24 h | **SCHVÁLENO autorem 12. 12. 2026** |
| R8 | Z pro playground | Z = 0 | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R9 | Z po obnově, klonu, přeinstalaci | nabídka Z, historie obnov, varování u opakované obnovy, potvrzení; PG Z = 0. Zpřesněno v v3 (6.6.1): volba „toto je původní telefon“, `Nedostupny` bez dialogu, užší výběr vyloučených Z. **Zpřesněno v `24` (v3.7, PR 2c):** [K1–K6 A], rozhodovací tabulka, jen „nové Z“, potlačení jen `CIZI_ZNACKA` | – | **SCHVÁLENO autorem 12. 12. 2026** (zpřesnění v3 k informaci) |
| R10 | QR rezervace | **nejvýš jedna, neměnná, s `castka_qr` (část převodem) a `celkem`, po pádu ji vyřeší uživatel** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R11 | Zdroj pravdy schématu | **`.sq` + `.sqm` + ověření migrací + test `sqlite_master`** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R12 | Zmrazení v1 | při prvním distribuovaném buildu | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R13 | Konfigurace | **typované jednořádkové tabulky + klíč–hodnota pro UI** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R14 | PIN | **mimo DB** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R15 | Trvanlivost | **`synchronous=FULL` se zpětným čtením; iOS `fullfsync` po změření (O4)**; O4 uzavřeno 26. 12. 2026: iOS `fullfsync` a `checkpoint_fullfsync` zapnuté bez měření, se zpětným čtením | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R16 | Množství | **tisíciny; `ext_*` v2** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R17 | Odmítnutá tržba | kód 4: `CEKA` a automaticky po změně certifikátu; 2/3/6/7: `ODMITNUTA`, jen ruční zařazení se stejnými Daty; náprava podle rozhodnutí autora (`26` D1): (a) stejné `porad_cis` s opravenými Daty, nebo (b) nová tržba s novým `porad_cis` a lokální vazbou | do rozhodnutí autora jen ruční zařazení | **Základ (ruční zařazení) schválen autorem 12. 12. 2026; náprava (a)/(b) (D1) NENÍ schválená:** (a) je jen doporučená, autor rozhodne podle `26` D1 před zmrazením schématu v1 (nejpozději před ostrým provozem). **[P8 A, 14. 12. 2026]** trigger `trzba_shoda_cisla` hlídá jen první tržbu k číslu, takže (a) nebrání (dnes ji odmítne `trzba_porad_cis`, kap. 4.6) |
| R18 | Schéma ve fázi 2 | jádro; zbytek v1 ve fázi 4 | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R19 | iOS Keychain | `AfterFirstUnlockThisDeviceOnly`, `KlicDocasneNedostupny`, ochrana souborů. V3 mění způsob zjištění dostupnosti (sonda místo `isProtectedDataAvailable`, N-1) | – | **SCHVÁLENO autorem 12. 12. 2026** (oprava v3 k informaci) |
| R20 | SOAP Fault | Server → dočasná, Client → odmítnuto | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R21 | Start fáze 2 | hned (PR 1, 2, 2b) s výjimkou z brány | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R22 | Zkušební režim v release (dříve vývojářský režim) | oddělený proces, DB PG/`PLNY`, nic neodesílá ani nepodepisuje, jen ruční zapnutí (`45`) | dočasný vývojářský režim `JEN_OVERENI` (schváleno 12. 12. 2026, zrušeno) | **ZMĚNĚNO autorem 19. 12. 2026** |
| R23 | Záloha | v1 nešifrovaná s upozorněním, systémový výběr nebo sdílení, heslo ve v1.x | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R24 | `prvni_zaslani` po lokální chybě | `true` | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R25 | Produkční záloha do `debug` | zakázat | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R26 | Rozšíření výjimky R21 o `eet` | A: 3a–3c až po S1–S5; **B: 3a–3c hned**; C: 3a (parser) a 3c (transport) hned, 3b (změna API `EetClient`) až po S1–S5 | C | **SCHVÁLENO autorem 12. 12. 2026: varianta B** (3a, 3b i 3c hned; změna API `EetClient` znamená úpravu diagnostického spiku v `shared`) |
| R27 | První pokus při blokaci | A: vynechat při každé blokaci (v3); **B: vynechat jen u `CERT_NEPOUZITELNY`, `PODPIS`, `PROSTREDI_NEPOVOLENO`**. Upřesnění: pokus při blokaci ji **ruší jen `PRIJATO`** (pak hned doslání fronty), jiný výsledek ji nemění | B | **SCHVÁLENO autorem 12. 12. 2026: varianta B + „ruší jen PRIJATO“** |
| R28 | `faultcode` | **lokální část QName před první tečkou; SOAP 1.2 obranně** | – | **SCHVÁLENO autorem 12. 12. 2026** |
| R29 | Rozsah `SYSTEMOVA` | **A: podle 5.3 (2, 3, 7, `FAULT_CLIENT`, `VELIKOST`)**; B: i jiný kladný kód. Riziko A kryje hromadné zařazení `ODMITNUTA` ve fázi 4 | A | **SCHVÁLENO autorem 12. 12. 2026: varianta A + hromadné zařazení ve fázi 4** |

**Rozhodnutí F1–F11 (návrh PR 6, `28` kap. 18): autor 14. 12. 2026, všechna varianta A (doporučená)**; zamítnuté varianty a recenzenti `28` kap. 18. R1–R29 se nemění.

| # | Otázka | Rozhodnuto (A) |
|---|---|---|
| F1 (O9) | pokus přerušený před odesláním | `LOKALNI_CHYBA` s `duvod` `PRED_ODESLANIM` |
| F2 (O11) | výčty a konzistence v evidenci | hybrid: vyměnitelné triggery `_i/_u` + výměna `trzba_storno` a `trzba_vazba_nemenna` (`trzba_data_nemenna` nevyměnitelný, review schémového PR); diferenciální test CHECK × trigger |
| F3 | spouštěč po aktivaci certifikátu (D2) | `Spoustec.CERTIFIKAT` |
| F4 | opakovaná 8 (D3) | ≥ 5 pokusů s kódem 8, první starší než 24 h (jen upozornění) |
| F5 | lhůty při `dat_trzby > teď` | od `max(teď, ověřený čas FS)`; tržba v budoucnosti do varování 24 h |
| F6 | 3. vrstva B-2 v `core` | `OSTRY_PROVOZ_CORE` + vazba na `podpisOveren` + tripwire testy |
| F7 | certifikát a klíč | certifikát z DB, z platformy jen `UlozisteKlicu.podepisovac(prostredi, alias, der)` [ODCHYLKA v3.9 kap. 3.4] |
| F8 | schémový PR | samostatný před PR 6; pořadí schéma → malý PR `eet` (F10) → PR 6 → PR 7 |
| F9 | kde běží dávka | úloha ve scope `core` sledovaná `zavri()`; připojený volající čeká na `Deferred` [drobná ODCHYLKA od 5.5] |
| F10 | IAE zevnitř výměny v `odesli` | malý PR `eet`: IAE z výměny → `Nedoruceno(SIT)`; výjimka z brány S1–S5 jako u R26 (obrací `20` B12) |
| F11 | kritická odpověď s cizím UUID | přednost UUID: jiné uvedené UUID → `UUID_NESOUHLASI` bez blokace (mění pořadí `18` kap. 4) |

**Zdůvodnění R26 (architekt doporučoval C, autor zvolil B):** 3a mění typy výsledku (`EetResult`, `18`), ne způsob volání `EetClient` (spike se nemění); 3c veřejné API nemění. Obě nezávisí na zařízeních a jdou plně otestovat na JVM (`ResponseParserTest`, `MockEngine`). Navíc opravují vlastnosti, které mohou zkreslit výsledky S-testů: prázdný POK bere jako přijetí a transport může opakovat POST. 3b mění `EetClient`, který používá diagnostický spike pro S1–S5. Změna během testů na zařízeních by míchala dvě proměnné.

**Vypuštěno v3 (N15):** výjimka R-6 (pokus s certifikátem prošlým podle posunutých hodin) a pozdní zápis POK do ukončeného pokusu.

---

## 13. Otevřené otázky

1. **O1** Údaje prodávajícího na kopii účtenky: aktuální, nebo snímek z doby prodeje? (fáze 4)
2. **O2** ~~Výchozí `id_pokl`: `MOBIL1`, nebo `MOBIL{Z}`?~~ **Uzavřeno 14. 12. 2026 [P4 A]:** `MOBIL-` + 4 náhodné znaky z `[A-HJ-NP-Z2-9]` (bez 0/O, 1/I), nikdy odvozené ze Z (`25` kap. 6.4; implementace 5b).
3. **O3** HTTP/1.1 na iOS (Darwin to vynutit neumí): **ověřeno 12. 12. 2026** (ALPN nevyjednán, PG bez `Alt-Svc`), uzavřít variantou A s podmínkou zopakovat ALPN/`Alt-Svc` před ostrým provozem (fáze 6); CIO vyloučeno (F12), `19` kap. 5.
4. **O4** ~~iOS `fullfsync`: změřit a rozhodnout.~~ **Uzavřeno 26. 12. 2026 (autor, `52` Q21 B „trvanlivost před rychlostí“):** zapnuto bez měření. Na každém spojení iOS DB (zápis, čtení i kopie obnovy) `PRAGMA fullfsync = ON` a `checkpoint_fullfsync = ON` (hák SQLiteru `onCreateConnection`, `obnovPragmy`, `DriverObnovyIos`), zpětné čtení na zapisujícím spojení při otevření i v každé zápisové transakci (`DriverFactory.ocekavanePragmy`, `PragmyDb.FULLFSYNC`). Android beze změny. Zpomalení prodeje ověří autor běžným prodejem.
5. **O5** OID politiky playgroundu (`02` 10.2 vs. `03` 10.4): **vyřešeno N-4** (vydavatel primárně, obě OID akceptována v PG). `03` kap. 4.2 opraveno 12. 12. 2026.
6. **O6** `06` kap. 6 má Z 1–9, playground ale používá Z = 0: **vyřešeno**, `06` upraveno 12. 12. 2026.
7. **O7** `podpis_overen` ve v1 (návrh), nebo migrací s fází 5?
8. **O8** OID politiky skutečného produkčního pokladního certifikátu: ověřit v S-testech a fázi 6 (DIS+), do té doby varování + potvrzení (N-4).
9. **O9 – UZAVŘENO 14. 12. 2026 [F1 A]:** pokus zrušený před voláním `odesli` = `LOKALNI_CHYBA` s `duvod` `PRED_ODESLANIM` (jedna hodnota výčtu, bez nového sloupce; další pokus má `prvni_zaslani = true`, R24); pád mezi T4 a `odesli` se dál počítá jako odeslání. Zamítnuto B (sloupec `odeslani_zahajeno`), C (`PRERUSENO` s důvodem). **Implementováno ve schémovém PR** (`DuvodPokusu`, trigger `pokus_vysledek_*`), logika v PR 6 (`28`). Původní znění: **O9 (K4, review `kontrolor-eet` PR 2):** pokus `PRERUSENO` před skutečným odesláním (zrušení během podpisu, pád před `odesli`) se v `pokus_vznik` počítá jako první zaslání, další pokus má `prvni_zaslani = false`, i když nic neodešlo. Řešit v PR 6: sloupec `odeslani_zahajeno` (`ADD COLUMN`, `pokus_vznik` ho zohlední), nebo zvláštní hodnota `duvod` u `PRERUSENO`. Druhá varianta mění CHECK konzistence pokusu (dnes `PRERUSENO` → `duvod IS NULL`), který po zmrazení nejde změnit bez přestavby (O11), proto spíš `ADD COLUMN odeslani_zahajeno`. Souvisí s dotazem FS č. 7 (kap. 15) a s `20` kap. 4.2.
10. **O10 (review `kontrolor-eet` PR 2) – rozhodnout s ročním mazáním (N11), před zmrazením v1 (R12):** storno bez vazby na prodej v této DB (vratné obaly, prodej z jiného zařízení, prodej ze smazaného roku). Schéma dnes vyžaduje `puvodni_trzba_id` na prodej (CHECK, `trzba_storno`); varianta: `puvodni_trzba_id` nepovinné jen s výslovným důvodem a limitem z UI. **Realizace (C3, rozhodnutí autora 16. 12. 2026):** limit je jen dialog v UI (nastavitelná částka, výchozí 1 000 Kč); core limit, PIN ani `udalost` nemá (odchylka od původního „potvrzení / PIN a `udalost`“); API `ProdejService.vratkaBezVazby`, `38` kap. 6. Související rozhodnutí: C2-1 (TOCTOU hromadného zařazení, `38` kap. 3) a C3-1 (budoucí vlastní číslo → `PuvodniCislo`, `38` kap. 6.4).
    **Rozhodnuto autorem 14. 12. 2026: varianta B upravená** (posudek `kontrolor-eet`: vratka bez vazby je v souladu s § 8 a PP str. 25–27, storno u FS technickou vazbu nemá a `id_pokl` smí být jiné než u prodeje; zmrazení dnešního CHECK = [BLOKUJE]; zamítnuto A ponechat, C typ `VRATKA`, D jen uvolnit CHECK):
    - CHECK `trzba` u `STORNO` jen záporné částky (`celk_trzba < 0`, `castka_hotove <= 0`, `castka_qr <= 0`), u `PRODEJ` dál `puvodni_trzba_id IS NULL`.
    - Vazbu hlídá vyměnitelný trigger `trzba_storno` (fail-closed): právě jedno z `puvodni_trzba_id` / `duvod_bez_vazby`; výčet důvodů jen v triggeru, ne v CHECK (v1 `JINE_ZARIZENI`, `PRODEJ_NEDOSTUPNY`; `VRATNY_OBAL` až s UI); limit součtu storen jen ve větvi s vazbou.
    - Nový nepovinný sloupec `puvodni_porad_cis` (10 číslic, vyplňuje se i u storna s vazbou, kde je povinný): storno bez vazby trigger odmítne, pokud ten prodej v DB je (dvojí vratka, obejití zbytku). U nápravy R17/D1 stráž počítá s nejednoznačným `porad_cis`, proto řešit ve stejném PR jako `nahrazuje_trzba_id`.
    - Limit částky jen měkký: nad limitem potvrzení / PIN a `udalost`, nikdy odmítnutí (povinnou vratku nesmí zablokovat). V uzávěrce a exportu samostatný řádek „vratky bez vazby“. Data zprávy, `typ` ani `cislo_dokladu.ucel` se nemění.
    - **N11 (roční mazání, fáze 4) – rozhodnuto: storno ponechat.** Rok Y se smaže celý (řada a čísla celá, invariant `rada_po_jedne` i přehrávání při obnově zůstanou). Storno z Y+1 si nechá `puvodni_porad_cis` a vazbu převede na `puvodni_trzba_id = NULL` s `duvod_bez_vazby = PRODEJ_NEDOSTUPNY`; pořadí UPDATE storen, pak DELETE; výjimka jen při auditovaném ročním mazání (navrženo v `trzba_data_nemenna`, implementováno ve vyměnitelném `trzba_vazba_nemenna`, `trzba_data_nemenna` je bez výjimky); FK zůstává NO ACTION. „Mazat jen celé řetězce“ = záložní varianta.
    - **Realizace:** schémový PR před zmrazením v1 spolu s O11 (vyměnitelné triggery, návrh PR 6 v `28`). Dopady na `06` kap. 5.4, `17` kap. 7 (vratné obaly, kauce), `25` kap. 5.5: `30` kap. 8.
    - **Implementováno ve schémovém PR (v3.10; noční rozhodnutí kodera – potvrdit autorem):** `puvodni_porad_cis` je nepovinné, u storna s vazbou povinné a = číslo prodeje (plní ho `ProdejServiceImpl`); formát hlídá trigger `trzba_storno` (10 číslic, u `JINE_ZARIZENI` tvar XSD); storno bez vazby se odmítne, pokud číslo je v `cislo_dokladu` nebo je vlastním číslem storna. N11: přes typ `udalost` `ROCNI_MAZANI` s `detail = 'rok=<Y>;trzba_max=<n>'`, který musí být posledním záznamem; vyměnitelný `trzba_vazba_nemenna` pak smí u storna s `id ≤ n` změnit jen `puvodni_trzba_id` → NULL a `duvod_bez_vazby` → `PRODEJ_NEDOSTUPNY`; storno z pozdějšího roku nese `puvodni_porad_cis` = číslo prodeje. Převedené storno se do limitu storen počítá dál (`sumaStoren`, index `trzba_bez_vazby`; přečerpání = `StornoNelze`).
11. **O11 – UZAVŘENO 14. 12. 2026 [F2 A]: hybrid** – vyměnitelné triggery (INSERT i UPDATE, fail-closed) jen pro často měněné výčty a konzistenci pokusu (`udalost.typ`, `spoustec`, `duvod` + konzistence `stav` × `kod_chyby` × `duvod`, `duvod_propadnuti`), výměna `trzba_storno` (O10) a `trzba_data_nemenna` (N11); ostatní výčty (`stav` pokusu, `stav_eet`, `prostredi`, `typ`, `ucel`, `stav` čísla) zůstávají v CHECK; diferenciální test CHECK × trigger (`O11DiferencialniTest`). Zamítnuto B (vše do triggerů), C (CHECK + přestavba). **Implementováno ve schémovém PR** (−10 CHECK, kap. 4.3; výměna po zmrazení kap. 8). Původní znění: **O11 (závěrečné review PR 2, rozhodnutí autora) – rozhodnout před zmrazením v1 (R12), nejpozději s PR 6:** výčty a konzistence v CHECK tabulek evidence (`udalost.typ`, `pokus_odeslani.spoustec`, `stav`, `duvod`, CHECK `stav` × `kod_chyby` × `duvod`, `trzba.stav_eet` …) nejdou po zmrazení změnit bez přestavby tabulky, kterou pravidlo migrací (kap. 8, Q3 A) zakazuje. Varianty: (a) přesunout výčty a konzistenci z CHECK do vyměnitelných triggerů (`BEFORE INSERT/UPDATE`, fail-closed `NOT IN`; výměna `DROP TRIGGER` + `CREATE TRIGGER` v `.sqm` se záznamem v seznamu povolených výjimek Z11); (b) ponechat CHECK a popsat zvláštní postup přestavby mimo transakci se snímkem (kap. 8).
12. **O12 (závěrečné review PR 2) – rozhodnout před zmrazením v1 (R12):** DB v režimu `JEN_OVERENI` (R22) nemá kam zapsat ověřovací zprávy: `pokus_odeslani.trzba_id` je `NOT NULL` a tržba v tomto režimu nevznikne (`trzba_vznik`), typ události pro ověření chybí. Varianty: vlastní tabulka ověřovacích zpráv, nebo typ `udalost` s výsledkem v `detail`.
    **Rozhodnuto autorem 14. 12. 2026: varianta B** (posudek `bezpecak`; zamítnuto A vlastní tabulka, C jen paměť a log, D nullable `pokus_odeslani.trzba_id`):
    - Nový typ `udalost` `OVERENI_SPOJENI` (literál do výčtu `udalost.typ` před zmrazením v1), jedna cesta pro DB `JEN_OVERENI` i test spojení v onboardingu produkce (`06` F-10 krok 6, po bráně B-2).
    - `detail` v pevném formátu `vysledek=<výčet>;kod=<-?\d{1,3}>;cert=<id>[;uuid=<36 malých hex>]`, hlídaný fail-closed triggerem (délka, GLOB, výčet výsledku podle skupin `StavPokusu` vč. `PROSTREDI`, certifikát v téže DB). Neukládá se EIČ, Data/XML/PKP/BKP ani text chyby FS; `X-Global-Transaction-Id` jen do logu (sanitizovaný, s prostředím a režimem).
    - Ověřovací zpráva nesahá na číselnou řadu, `cislo_dokladu`, `trzba` ani `pokus_odeslani` (`porad_cis` mimo formát `RRZNNNNNNN`; test: počty beze změny). Výsledek OK je jen diagnostický, nic neodemyká (kód 0 FS nepodepisuje); POK nebo nesoulad `test` → `vysledek=PROSTREDI`.
    - DB `JEN_OVERENI` se nezálohuje ani neexportuje, obnova do ní zakázána, manifest zálohy dostane `rezim`; po konci vývojářského režimu se soubor smí smazat celý (neobsahuje evidenci).
    - **Realizace:** schémový PR před zmrazením v1 spolu s O11 (návrh PR 6 v `28`); záloha a export fáze 4. Dopady: `30` kap. 8.
    - **Implementováno ve schémovém PR (v3.10; noční rozhodnutí kodera – potvrdit autorem):** trigger `udalost_overeni_spojeni`: výsledek z výčtu bez `PRIJATO`/`PROBIHA` (+ `OK`, `PROSTREDI`), `detail` nejvýš 120 znaků, `kod` povinný.
13. **O13 ([Q5 A], PR 2c, `22` kap. 8) – rozhodnuto 13. 12. 2026:** číslování po restartu řady, nové DB vedle odložené a nové DB s cizí značkou: jen „nové Z“ (9 na rok, přeinstalace jsou vzácné), nikdy posun řady. Důvod: čísla mezi DB a trezorem byla použita, trezor smí být pozadu (zápis po commitu může selhat) a Android stav řady nemá. FS duplicitní `porad_cis` s jinými Daty přijme (páruje šestici `eic|jednotka|pokladna|porad_cis|dat_trzby|částka`), škoda je v neprokazatelné logické řadě a v duplicitním VS v QR i čísle dokladu. **Implementováno v PR 2c** (detekce a `nactiVolbuZ`, `24`); volba Z, onboarding a `id_pokl` ([Q6 A]) PR 5.
14. **O14 ([Q8 A], fáze 4) – rozhodnuto 13. 12. 2026:** doslání tržeb `CEKA` z odložené (poškozené) DB. Odložený soubor se otevře jen pro čtení (`CteciDb`, Data beze změny, `prvni_zaslani = false`) a tržby se dosílají. Po doslání, nebo po výslovném potvrzení uživatele s auditem (`udalost` s názvem souboru), je soubor „vyřešený“, varování `OdlozeneDb` a blokace notifikace 24 h končí; soubor se nemaže. ~~Podmínka ostrého provozu (fáze 4/6)~~ **Změna 19. 12. 2026 (rozhodl autor):** není podmínkou ostrého provozu, přijde hned po celé obnově (Z3) jako Z2, návrh `43` kap. 3. V PR 2b je jen trvalé kritické varování, stav „vyřešeno“ zatím neexistuje.
15. **O15 (`24`, K9r) – PR 5b – uzavřeno 14. 12. 2026 [P5 A]: v1 jen srozumitelná hláška (`ZVycerpano`, prodej stojí) a podpora, bez únikové cesty** (`25` kap. 6.6). Původní znění: vyčerpání Z (`volnaZ` prázdné, tj. všech 9 Z letos použito nebo vyloučeno): v1 ukáže srozumitelný stav a prodej stojí; úniková cesta (např. ručně ověřené Z, nebo nový formát čísla) se rozhodne v návrhu PR 5.
16. **O16 (schémový PR, v3.10; commity `76f744a`, `1163c01`) – noční rozhodnutí kodera, vše potvrdit autorem před mergem:**
    - N11 přes `ROCNI_MAZANI` (`rok=<Y>;trzba_max=<n>`, poslední záznam `udalost`), výjimka ve vyměnitelném `trzba_vazba_nemenna`; svázání s id (převést jde jen storno s `id ≤ n`); převedené storno se do limitu storen počítá (dřívější zbytkové riziko „mimo limit“ **zrušeno**, `sumaStoren` + index `trzba_bez_vazby`);
    - O10: `puvodni_porad_cis` nepovinné s hlídaným formátem (10 číslic, u `JINE_ZARIZENI` tvar XSD), u storna s vazbou povinné a = číslo prodeje (plní `ProdejServiceImpl`); storno bez vazby odmítnuto, pokud číslo je v `cislo_dokladu`; **zákaz vlastního čísla storna**;
    - O12: výsledek z výčtu bez `PRIJATO`/`PROBIHA`, nejvýš 120 znaků, `kod` povinný jen u `OK`/`ODMITNUTO`/`DOCASNA_CHYBA`, **`OK` jen s kódem 0** (a kód 0 jen u `OK`), kanonický tvar −999…999;
    - `trzba_odmitnuti` jen z `CEKA`; `trzba_znovu_audit` chytá i `UPDATE OR REPLACE` a audit `ZASAH_ODMITNUTA` je svázaný s id tržby a posledním ukončeným pokusem (`pokus=`);
    - **`SET` neměnného sloupce `trzba_data_nemenna` se odmítne i se stejnou hodnotou**; `trzba_data_nemenna` je nevyměnitelný, bez výjimky;
    - **`trzba_porad_cis` (index) je vyměnitelný** kvůli R17 (a);
    - detaily auditu jen ASCII bez NUL; `pokus_vznik` kontroluje i `platny_od ≤ dat_odesl`;
    - audit a `UPDATE` (znovuzařazení, převod N11) v jedné transakci, **audit první**;
    - „bez důvodu“ (`PROBIHA`/`PRERUSENO`/`PRIJATO`) přesunuto z CHECK do triggeru `pokus_vysledek_*`, tedy −10 CHECK (F2 odhadoval −9).
    - **Otevřené:** validace formátu a způsobilosti roku v `ROCNI_MAZANI` (fáze 4, bz 5); otisk `sqlite_master` při startu (bz 5, podmínka F2) není implementován – **autor 15. 12. 2026: realizuje PR 7** (`12`).
    - **Q-d – rozhodnuto autorem 15. 12. 2026: varianta A** (nález kontrolora): potvrzení tržby v PRODUKCI vyžaduje přijatý pokus s `podpis_overen = 1` – nový trigger `trzba_potvrzeni_podpis` (kap. 4.3, 4.6, 7, 8), `trzba_potvrzeni` beze změny. **Vyměnitelnost: rozhodnuto autorem 15. 12. 2026 – nevyměnitelný** (podle `bezpecak`; řádek `vymenitelny` odebrán, zpřísnění jen novým triggerem bez `DROP`). V PLAYGROUNDU se nevyžaduje; NULL = neověřeno; bez `db_info` fail-closed. Testy `PotvrzeniPodpisTest` (matice prostředí × NULL/0/1, rozhoduje pokus potvrzení, `UPDATE OR REPLACE`/UPSERT, bez `db_info`).
    - **Požadavek `31` kap. 14 – autor schválil PR 4 15. 12. 2026, realizováno ve schémovém PR:** nevyměnitelné `certifikat_aktivace_audit` (`aktivni` 0 → 1 jen s posledním `CERTIFIKAT_AKTIVACE` `id=<id>;…`) a `certifikat_vznik_neaktivni` (**rozhodnutí kodera, potvrdit:** INSERT s `aktivni ≠ 0` zakázán úplně – v `BEFORE INSERT` není id známé, `31` 5.2 vkládá neaktivní); vyměnitelný `udalost_certifikat_detail` (tvary `31` 5.5). **Rozhodnutí kodera, potvrdit:** `potvrzeno=` jen názvy `VarovaniCertifikatu` z `31` kap. 5.1 (`OID_NEZNAME`, `EIC_JINY_NEZ_POKLADNA`, `EIC_FRONTA_JINY`, `VYDAVATEL_PG_NEZNAMY`, `BRZY_KONCI`; všech pět, ne jen ty s `vyzadujePotvrzeni`), každý nejvýš jednou, pořadí libovolné; `otisk` = 16 malých hex bez vazby na `otisk_sha256` řádku (`31` neříká, kterých 16 znaků); `id` a `predchozi` musí existovat v `certifikat`, `predchozi ≠ id`; délka ≤ 200. Testovací fixture aktivuje certifikát s auditem (`TestDb.aktivujCertifikat`). Testy `CertifikatAuditTest`. **Cílené ověření (bezpecak VYSOKÉ, kontrolor-eet):** nový **nevyměnitelný** `udalost_certifikat_rez` – řez `pokus=` u aktivace a opakovaného importu ≤ poslední pokus (`<=` kvůli obnově, kap. 6.6.2 – požadavek pro fázi 4); `potvrzeno=` odmítá i nesousední duplicity.

---

## 14. Dopady na ostatní dokumenty (pro dokumentaristu, po schválení)

**Stav 12. 12. 2026:** promítnuto do `CLAUDE.md`, `PRIVACY.md` a `docs/00`, `01`, `02`, `03`, `06`, `08`, `09`, `11`, `12`, `13`, `17`. Poslední tři řádky (manifest, `Info.plist`, `P12Loader`) jsou kód: zařazeny do `12` fáze 3 (PR 4 a PR 7).

| Soubor | Co změnit |
|---|---|
| `CLAUDE.md` | **Jen jednořádková pravidla** (CLAUDE.md je zkrácený na ~80 řádků, viz `docs/15` Zásady a větev `chore/uspora-tokenu`). **EET – pravidla:** SOAP Fault `Server`/`Receiver` → opakovat později, `Client`/`Sender` → odmítnuto (R20); kód 4 → tržba čeká, blokace do změny certifikátu (R17); upozornění bez POK od 24 h (R7). **Rozhodnutí:** jedna řádka „iOS Keychain `AfterFirstUnlockThisDeviceOnly`“ (mění stávající pravidlo o klíči). **Moduly:** popis `core` jednou větou. **Dokumenty:** řádek `16`. **Nepatří do CLAUDE.md:** stav fáze a výjimka z brány → `docs/12`; technické detaily (dostupnost DB sondou, Android klíč bez `setUnlockedDeviceRequired`/`setUserAuthenticationRequired`, dialekt SQLite 3.30, `synchronous=FULL`, zákaz `OR REPLACE`, poškozená DB se nemaže, zápis POK s opakováním) → `docs/16` (zdroj) a výtah do `docs/17-eet-tahak.md` u EET bodů; příkazy (`:core:jvmTest`, ověření migrací) → `docs/11`, sekce Příkazy. |
| `docs/17-eet-tahak.md` | odstavec „Platí po merge `docs/16`“ rozpustit do pravidel (R7, R17, R20, R22, R24, kap. 5.2, 5.7, 5.9) a odkazy na `docs/16` ponechat jako zdroj |
| `docs/00-README.md` | řádek `16-navrh-modulu-core.md` |
| `docs/01` kap. 6 | 40 h → 24 h; SOAP Fault rozdělit; kód 4 → `CEKA` + blokace; „po opravě zpět do CEKA“ podle R17; `uuid_zpravy` v `Chyba` může chybět |
| `docs/02` kap. 2.1 | doplnit plné otisky SHA-256 rootů a SubCA (z veřejných souborů) jako referenci pro N-4; kap. 2.2: OID produkce ověřit (O8) |
| `docs/03` kap. 4.2 | OID playgroundu `…10.2.102.*` (podle `02`), poznámka k rozporu se snímkem P s.45 |
| `docs/06` | Kap. 5.2: QR nese jen část převodem, změna částky = nová rezervace. Kap. 5.7: obnova → volba Z (R9) a varování u staré zálohy; ztráta telefonu → zneplatnit certifikát v DIS+. Kap. 6: Z = 0 playground, 1–9 produkce; „[ověřit v metodice]“ → „[náš výklad] + dotaz na FS“. Kap. 10: CSV neutralizovat vzorce (`=`, `+`, `-`, `@` → prefix `'`); záloha s rozšířeným upozorněním, jen systémový výběr nebo sdílení, heslo ve v1.x. Kap. 11: prodej odmítne nevěrohodné hodiny. Kap. 12: DB a fronta v `core`. Kap. 12.1: doplnit `db_info`, `cislo_dokladu`, `rezervace_qr`, `udalost`, `varovani`. Kap. 17: „pokračuje číselná řada (s novým Z)“. F-12: vývojářský režim dočasný. |
| `docs/08` ř. 38–39 | `…WhenUnlockedThisDeviceOnly` → `…AfterFirstUnlockThisDeviceOnly`; BG task: sonda dostupnosti, `NedostupnaDoOdemceni`; omezení HTTP/1.1 na Darwin; dialekt SQLite 3.30 |
| `docs/09` | S-testy doplnit: OID politiky a řetězec v produkčním `.p12` (O8), Android 12 zpětné čtení pragmat, iOS otevření DB a podpis se zamčeným telefonem po prvním odemčení (BG task) |
| `docs/12` | Stav: fáze 2 běží s výjimkou z brány fáze 1 – PR 1, 2, 2b a 3a–3c před S1–S5 (R21, R26 varianta B). Fáze 2 ř. 28: „jádro schématu v1 a otevření DB podle `16`“. Fáze 3 ř. 40: schéma přesunout, doplnit E1–E9. Fáze 4: `predvolba`, `vydana_uctenka`, `uzaverka` do v1, obnova podle `16` kap. 6.6.2, CSV vzorce. Fáze 5 ř. 64: `AfterFirstUnlockThisDeviceOnly`; ověření podpisu odpovědi FS jako samostatné issue. |
| `docs/13` | Bod 3: vývojářský režim dočasný, DB playgroundu jen pro ověření. Bod 12: test `sqlite_master`, snímek před migrací. Bod 23: mazat jen potvrzené tržby z roků před aktuálním, po exportu a potvrzení v UI. Bod 24: rozšířené upozornění, jen systémový výběr nebo sdílení, heslo ve v1.x, obnova jako nedůvěryhodný vstup. |
| `PRIVACY.md` | DB a záloha obsahují EIČ (u FO bez DIČ rodné číslo), IBAN, adresu, tržby a audit; DB je vyloučená ze systémových a cloudových záloh; záloha je nešifrovaná a jde jen tam, kam ji uživatel uloží nebo nasdílí |
| `androidApp/src/main/AndroidManifest.xml` (+ `res/xml`) | ponechat `allowBackup="false"`; `android:dataExtractionRules`: v `cloud-backup` **i** `device-transfer` vyloučit `root`, `file`, `database`, `sharedpref`, `external` a varianty `device_root`, `device_file`, `device_database`, `device_sharedpref` (D-g); `android:networkSecurityConfig` bez cleartext, jen systémové CA; aplikace není direct-boot aware |
| `iosApp/iosApp/Info.plist` + `shared` iOS | ATS bez výjimek; bez `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace`; DB v Application Support, `isExcludedFromBackup`, ochrana `CompleteUntilFirstUserAuthentication` pro `.db`, `-wal`, `-shm` i adresář |
| `eet/.../P12Loader.ios.kt:50` | komentář `WhenUnlocked…` → `AfterFirstUnlock…` (v rámci E9) |

---

## 15. Dotazy na FS (epodpora@fs.gov.cz)

1. **UUID při opakování:** P s.53 vs. P s.57 a PP str. 5, 33. Postupujeme s novým UUID.
2. **Odmítnutí 2, 3, 6, 7** (dotaz se FS neposílá, rozhoduje autor, `26` D1; kap. 15 nahradí odkaz na `26` v další verzi): doslat opravená Data se stejným `porad_cis`, nebo novou tržbu s novým `porad_cis`? Platí lhůta 48 h od původního `dat_trzby`? (Náprava (a) je jen doporučená, R17/D1 není schválená; trigger `trzba_shoda_cisla` podle [P8 A] hlídá jen první tržbu k číslu, takže (a) nebrání, `25` kap. 0.7.)
3. **Propadlá čísla** z nezaplacených QR: je mezera přípustná a stačí lokální evidence (číslo, čas, důvod, částka)?
4. **Opakované zaslání přijaté tržby:** původní, nebo nový POK? Párování podle klíče [ROZH 4]? **`dat_prij`:** ověřeno 15. 12. 2026 na playgroundu (`PlaygroundIT`, stejná Data 2× s novým UUID, odstup 12 s): FS vrací při opakování **nový** `dat_prij` (o 13 s pozdější), ne původní; platí pro playground, pro produkci předpokládáme totéž (`26` D4, `29` kap. 1.3). POK u duplicity zůstává nerozhodnutý.
5. **SOAP Fault `Server`:** dočasná chyba? Kdy server vrací Fault místo `Chyba`? Vrací brána (hlavička `X-Global-Transaction-Id` naznačuje IBM DataPower) při přetížení nebo porušení politiky `env:Client`? Podle R20 by šlo o odmítnutí a hrozila by lhůta 48 h. A jaký HTTP status a tvar odpovědi FS vrací při neplatném podpisu (kód 4 nebo Fault; související `18` O5 B)?
6. **HTTP/1.1:** nabízí server h2/h3? Je h2 přípustné? (zůstává jako potvrzení u FS)
7. **`prvni_zaslani`** u tržby, jejíž první pokus selhal ještě v zařízení: je správně `true`?
8. **OID politiky produkčního pokladního certifikátu** (`1.2.203.19122063.10.1.102.x.y`): jaké hodnoty x.y lze očekávat a mohou se měnit? Rozpor PG OID 10.2 (certifikáty) vs. 10.4 (seminář P s.45).
9. Převzato z `00`: **minimální datum tržby** v produkci, **obnova certifikátu** na testu (nedělá se, `26` D9).

---

## Odkazy

- `CLAUDE.md`; `13` body 3, 6, 7, 11, 12, 23, 24
- `06` kap. 3, 5, 6, 9–12.1, 17
- `01` kap. 3, 5, 6; `02` kap. 1.3, 2.1, 2.2; `03` kap. 1.3, 2.3, 3.3, 4.2, 6; `04` kap. 6.1
- Kód:
  - `eet/src/commonMain/kotlin/cz/ok3nko/eet/{EetClient.kt, api/EetResult.kt, model/Trzba.kt, xml/EetXml.kt, xml/EetResponseParser.kt, crypto/EetSigner.kt, format/*.kt}`
  - `eet/src/{androidMain,iosMain}/kotlin/cz/ok3nko/eet/{Platform.*.kt, crypto/P12Loader.*.kt}`
  - `androidApp/src/main/AndroidManifest.xml`
