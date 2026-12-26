# 35 – Návrh: schéma fáze 4, předvolby, vydané účtenky, uzávěrka, export CSV a roční mazání

**Stav: v1.2 – schváleno autorem 15. 12. 2026, Q1–Q7 vše A (kap. 15). Implementace: PR A (schéma), pak B, C; mazání v PR D se zálohou a obnovou.** Větev `feat/core-uzaverka-export`. Zadání: `12` fáze 4 (předvolby, evidence vydané účtenky, uzávěrka, schéma v1, roční připomenutí a mazání, export CSV), `16` kap. 4.4.

**Vazby:**

- `16` v3.10: kap. 3.3, 4.2–4.6, 5.3, 6.3, 6.6.2, 8, 11, 13 (O1, O10/N11, O12, O14, O16).
- `25` v3: kap. 2.4–2.5, 4 (kontrola hodin, snímek `idT`/`idC` v 4.5), 5.1, 5.5, 7, 8, 0.9 (`QR_PO_RESTARTU`, `konce;rady=`).
- `26` D1, D5, D6; `28` kap. 2.1, 3.2, 5.1; `29` kap. 11 (export, H10); `31` kap. 14 (alias při obnově); `04` kap. 3.8, 6.3.
- `06` kap. 4.1, 5.3, 5.6, 7, 9, 10, 12.1, 17; `13` body 23, 24; `17` kap. 1, 7, 8.
- `34` „QR SPAYD a účtenka“ (v2, commity `057f003`, `7d33a14`, větev `feat/qr-uctenka`, zatím mimo `main`): tabulka `vydana_uctenka`, port `EvidenceUctenek`, limity prodejce (`34` kap. 3.2, 9.2). Převzato, dohoda v kap. 10.

**Značení:** **[R]** rozhodnuto jinde; **[D]** drobnost, zvolena doporučená varianta (kap. 14); **[Q n]** rozhodne autor (kap. 15); **[U n]** rozhodnutí `34` (potvrzuje autor tam); **[MERGE]** podmínka merge; **[ODCHYLKA]** odchylka od schváleného dokumentu s důvodem. Nálezy review: `op` oponent, `bz` bezpecak, `ke` kontrolor-eet.

Jen návrh: DDL, signatury, pseudokód a testy, žádný produkční kód. SQL je normativní v DDL a triggerech; syntaxi ověří implementace proti sql-psi a SQLite 3.32 (Android 12). `16`, `12`, `00` ani `CLAUDE.md` se nemění, dopady jsou v kap. 16.

---

## 0. Změny

### 0.1 v1.2 – mapa nálezů 2. kola

Nic nebylo [BLOKUJE]. Hlavní změna: **roční mazání se vyjímá z PR A** a navrhuje se jako PR D spolu se zálohou a obnovou ([Q1 A]). Důvod: nálezy `op` Z1–Z5, D1, D9, `bz` Z-2–Z-4 a `ke` Z-1–Z-2 ukázaly, že mazání, obnova a otisk exportu se navzájem podmiňují a v PR A by přidaly 6 triggerů a 4 změněné stráže, které závisí na nenavrženém toku obnovy (`op` D11). Kap. 8 zůstává jako opravený podklad pro PR D.

| Nález | Řešení | Kde |
|---|---|---|
| op Z1 storno po exportu → převod N11 skončí ABORT | `n` v auditu = **globální** `max(trzba.id)` při auditu; export se ověřuje zvlášť: `e.trzba_max ≥ max(id tržeb Y)` a počty | 8.2, 8.3 |
| op Z2 nevyřízená QR po restartu bez způsobilosti → rok zablokován navždy | podmínka **QRC(Y)** = přesně `propadleQrCekajici` omezené na rok Y; stejně v aplikaci, `export_dat_vznik` i auditu | 3.6, 8.3 |
| op Z3 determinismus: čtení `udalost` bez meze, úplný export s nevyřízenou QR | všechna čtení `udalost` v exportu `id ≤ udalost_max`; QRC(Y) v úplnosti exportu | 3.6, 7.6 |
| op Z4, bz Z-3 obnova nepřehraje historické `ROCNI_MAZANI`, export po smazání | tvar `obnova;…` (neoprávňující, jen s `cas < db_info.vytvoreno`) a `export_dat` větev „rok bez čísel“; požadavek Z13 | 8.3, 11 |
| op Z5 stráže neověřují min. rok, export, tvar | všechny 4 stráže: `GLOB` tvaru, nejstarší rok, potvrzený export (predikát A(Y)) | 8.4 |
| op D1 oprávnění platí i po commitu | závěrečný záznam `hotovo;rok=Y;trzeb=t;cisel=c` (neoprávňující) | 8.2, 8.3 |
| op D2 horní mez `uzaverka.trzba_do` | `trzba_do = trzba_po` nebo `≤ max(trzba.id)` (bez `sqlite_sequence`, které sql-psi nemusí znát) | 3.5 |
| op D3, bz D-7 `export_dat` s libovolnými maximy (DoS na opravu platby) | `trzba_max`, `udalost_max ≤` aktuální max; neúplné exporty se nezaznamenávají | 3.6 |
| op D4 neúplný export není snímek | `export_dat` = **jen úplné roční exporty**; průběžný a neúplný bez záznamu a bez otisku; sloupec `uplny` zrušen | 3.6, 7.1 |
| op D5 číslo roku Y po exportu | stav **`ExportZastaraly`** (počty nesedí) – nelze potvrdit ani podle něj mazat; text UI | 7.6 |
| op D6, ke D-2, D-4 řazení, rok události, časy, `\|`, apostrof | řádky podle `rowid` (chronologicky), události podle času, rok = rok(cas) v Praze; **všechny časy ISO s offsetem** jako v EET; `\|` a `\` v názvech escapované; apostrof popsán v metadatech | 7.2–7.5 |
| op D7, bz D-5 NUL | CHECK NUL u `predvolba.nazev` a textů prodejce | 3.2, 3.4a |
| op D8 `JEN_OVERENI` | `rezim IS 'PLNY'` fail-closed v `uzaverka_navaznost`, `export_dat_vznik` | 3.5, 3.6 |
| op D9 „rok skončil“ jen podle hodin | audit mazání vyžaduje přijetí FS s `dat_prij ≥ 1. 1. Y+1` | 8.3 |
| op D10 invariant storen po mazání | opraveno: po smazání je limit jen měkký (UI) | 8.5 |
| op D11 Z20/Z12b do PR B/C; R12 | Z20 do B/C, Z12b do `shared` (session 7c); kap. 1.1 opravena: v1 se zmrazí při prvním distribuovaném buildu, PR 7 zavádí jen konstantu otisku; zpřísnění `db_info_instalace_audit` odloženo do návrhu obnovy | 1.1, 3.8, 11 |
| op D12 komentář `trzba_data_nemenna`, `check()` | komentář upravit v PR A; kontrolní počty → `Chyba` | 3.5, 8.2 |
| op D13, bz, ke testy | doplněny | 12 |
| op k Q1 (dříve) – nasadit nejdřív zákaz | PR A: rozpad platby neměnný (vyměnitelný trigger), oprava s auditem až se službou opravy [Q2 A] | 3.5, 6.3 |
| bz Z-1 neutralizace: pořadí a rozsah | pořadí: surogáty → U+FFFD; řídicí a Zl/Zp → mezera; celá kategorie Cf pryč; pak test prvního znaku po úvodních bílých znacích (vč. Zs, NBSP, plnošířkové `＝＋－＠`); pak uvozovky. Totéž v `verify_export.py` | 7.5 |
| bz Z-2, ke Z-4 legitimní operace rozbijí otisk (H10, N11) | **`ExportZastaraly`** po `OBNOVA_ZALOHY` nebo `ROCNI_MAZANI hotovo` s `id > udalost_max`; otisk se porovná jen u nezastaralého; alternativa `ke` (stabilní odvození vazby) zamítnuta pro složitost | 7.6 |
| bz Z-4 nevratné mazání na kliknutí | `smaz()` vyžaduje opsaný rok a opětovné ověření obsluhy (`shared`: PIN, jinak systémový zámek); podkladem mazání jen export uložený systémovým výběrem a **zpětně přečtený** (otisk) [Q5 A]; sdílený export jen vypne připomenutí; kopie pro sdílení se nemaže synchronně | 7.7, 8.6 |
| bz D-1 Android/iOS detaily sdílení | požadavky pro `shared` a session 7c (`filekit_file_paths.xml`, manifest) jen v dopadech | 7.7, 16 |
| bz D-2 upozornění na osobní údaje | závazný požadavek pro `shared`/`33` u každého uložení a sdílení | 7.7 |
| bz D-3 zbytková data po mazání | UI a `PRIVACY.md` nesmí tvrdit „smazáno z telefonu“; `secure_delete=FAST` zvážit v PR D | 8.6, 13 |
| bz D-4 stráže neověřují počet čísel | text opraven (počty ověřuje audit, stráže ne); test „PROPADLO po exportu“ | 8.4, 12 |
| bz D-6 `OBNOVA_ZALOHY` vázat na hodnotu | požadavek pro návrh obnovy (Z7) | 11 |
| bz D-8 otisk po obnově | H5/H6 | 13 |
| ke Z-1 číslo po smazání roku znovu vznikne | nevyměnitelný `rada_smazany_rok`; kontrola hodin: smazaný rok = nepotvrditelný | 8.3, 8.6 |
| ke Z-2 mazání pokusů změní stav fronty | v transakci snímek blokací, `datPrijOvereny`, `existujePrijato` před a po; rozdíl → rollback, překážka `ZMENA_STAVU_FRONTY` | 8.2 |
| ke Z-3 doklad včasného prvního pokusu | export: `prvni_pokus_odesl`, `prvni_pokus_vysledek`, `prvni_pokus_blokovan`, `prijato_uuid`, `prijato_dat_odesl`, `prijato_transaction_id` | 7.3 |
| ke D-1 pravidla opravy platby | požadavek na službu opravy (celková částka se nemění, rozdíl zaokrouhlení → storno + nová tržba, příznak v exportu) | 6.3 |
| ke D-3 `qr_puvodni_porad` | nový sloupec | 7.3 |
| ke D-5 shoda `dat_trzby` | `dat_trzby` z Dat, ověřeno proti `PragueTime.format(trzba.dat_trzby)`, fail-closed | 7.3 |
| ke D-7 uzávěrka 24/48 h | `fronta_po24h`, `fronta_po48h`; UI `ODMITNUTA` = „nezaevidováno“ | 3.5, 6 |
| ke D-8 okno potvrzení času | `POTVRZENI_CASU` s `info` (důvod, platnost) chronologicky mezi čísly | 7.3 |
| ke D-9, D-10 dopady, odložené DB | `25` 7, `17` (uchování), text varování; metadata `odlozene_db=<n>` + varování | 7.3, 16 |
| dohoda `34` (`7d33a14`) | P6 IBAN CHECK do PR A; P10 abstraktní fixture; P1 kaskáda v `RocniMazaniTest`; P7 `LimitVydani`; P4 předloží autorovi session `34`; P11 pořadí A → port → B | 10 |

### 0.1a Implementace PR A – odchylky od DDL a požadavky z review diffu (15. 12. 2026)

Normativní je `.sq` v kódu; DDL v kap. 3 je stav návrhu.

- **NUL:** v CHECKech `instr(CAST(x AS BLOB), zeroblob(1)) = 0` místo `x'00'` (generátor SQLDelight `x'00'` nezpracuje; význam shodný).
- **CHECKy tvaru odolné proti NUL** (tester: `length()` i `GLOB` končí na prvním NUL): tvarová ASCII pole ověřují délku ve znacích i v bajtech (`length(x) = n AND length(CAST(x AS BLOB)) = n`) – `prodejce.ico`, `iban`, `pokladna.eic_popl`, `id_pokl`, `certifikat.alias`, `otisk_sha256`, `export_dat.otisk_sha256`, `uzaverka.fronta_blokace`, `pokus_odeslani.uuid_zpravy`, `pok`, `trzba.pok`; volné texty bez NUL (`trzba.data_xml`, `polozka.nazev`, `rezervace_polozka_kontrola`); detail `QR_PO_RESTARTU` jen ASCII bez NUL. `pokus_odeslani.text` a `transaction_id` jen strop délky (výsledek pokusu se musí zapsat vždy).
- **`uzaverka`:** bez křížového CHECK `eet_* <= fronta_*` (`ke`: náprava R17/D1 nepočítá nahrazenou tržbu do `odmitnute`, `28` kap. 5.4; CHECK evidence po zmrazení nejde změnit) – křížovou kontrolu dělá `core` v PR C. `fronta_blokace` povoluje `[A-Z0-9_,]` (`op` D2).
- **`vydana_uctenka.kanal`** bez `AS KanalUctenky` (adaptér a konstruktor `PokladnaDb` až PR B); shodu výčtu hlídá `VycetCheckTest`.
- **Labely jen minimální** (`vlozit`, `vlozenoId`, `podleId`); ostatní kap. 3.9 v PR B/C. `Polozka.vlozit` a `vlozitRezervacniPolozku` zatím bez `predvolba_id` (PR B).
- **Z21** i nad slitými literály (`bz`).

**Požadavky pro PR B/C/D z review PR A:**

- PR C `uzavri`: `fronta_ceka`, `fronta_odmitnuto`, `fronta_po24h`, `fronta_po48h` počítat **v téže zápisové transakci** jako součty (`souhrnCeka`/`souhrnOdmitnute`, stejný `tedRef`), ne ze `StavFronty` návrhu (`ke`); křížová kontrola eet × fronta v `core` s ohledem na nápravu D1.
- PR C: label `qrCekajiciVRoce` přesně podle QRC v triggeru `export_dat_vznik` (bez JOIN na `rezervace_qr`), aby UI ukázalo blokující číslo (`bz`, `ke`).
- PR C/D: `export_dat.vytvoreno` brát až po `KontrolaHodin`; před ročním mazáním kontrolu hodin zopakovat (`ke`).
- PR C (nebo `eet` transport): `transaction_id` normalizovat na tisknutelné ASCII `[\x21-\x7E]`, jinak `null`; CSV ho stejně neutralizuje (`bz`).
- P2 doplněn: **náprava D1 × uzávěrka** (zařazení nahrazené tržby do souhrnu) – požadavek na PR nápravy.
- **Ověření na Androidu 12 (API 31)** `CAST … AS BLOB`, `instr` nad BLOB, `zeroblob`, `strftime(…,'unixepoch')`, JOIN v triggerech: `:core:connectedAndroidDeviceTest` na AVD `Pokladna_API_31` před merge PR A (`op` D3).

### 0.1b Implementace PR B – odchylky a známé body (16. 12. 2026)

- `PredvolbaId` je v `model/Prodej.kt` (vedle `TrzbaId`), aby `model` nezávisel na `predvolby/`; `NovaPolozka.predvolba` volitelné.
- Neexistující předvolba se ověří čtecím labelem před transakcí prodeje (předvolba se nemaže, jen archivuje; FK zůstává pojistkou) → `NeplatnyVstup(ChybaVstupu.Polozka(i))`, číslo se nespotřebuje.
- `EvidenceUctenekDb`: čas z portu (bez hodin); porušení omezení: `Soubeh` jen UNIQUE/trigger pořadí, `_popis_*` → `ChybiPopis`, ostatní → `Chyba` (nouzové vydání U17), vždy log typu a kódu. V `JEN_OVERENI` vrací `Chyba("JenOvereni")` – bez nové varianty portu (**k potvrzení autorem**).
- Label VS platby je `Udalost.vsPlatbyQrPoRestartu` (čte `udalost`), ne v `VydanaUctenka.sq`.
- **Z20** obráceně: mimo `predvolby/*` a `vydani/EvidenceUctenekDb.kt` jen výslovně povolené čtecí labely `PredvolbaQueries`/`VydanaUctenkaQueries` (nový čtecí label je nutné doplnit do `kontrola-sql.pl`); DML na `predvolba`/`vydana_uctenka` jen v jejich `.sq` (mimo těla triggerů).
- `PokladnaCore` vystavuje `predvolby`, `uctenky` (`UctenkyService.vytvor`), `internal evidenceUctenek`.
- Kontrakt `34` (`commonTest`): `PripravaUctenek.podporujeVicProstredi`, `potvrd` vrací uložený POK (DB fixtura nemůže uložit libovolný POK – trigger D11); `POK_UKAZKA` opraven na 39 znaků (`01` kap. 5.1).
- **Známé body na později:** porovnání vyhrazených názvů doplňků po normalizaci NFC (`bz` D6, stav z U10); CI pravidlo, že `hakPredZapisem` se nastavuje jen v `commonTest` (`bz` D5).
### 0.1c Implementace PR C – odchylky (16. 12. 2026; rozhodnuto doporučenou variantou, k potvrzení autorem)

- **`odlozene_db` není v úplném ročním exportu** (počet odložených DB se mezi dvěma zápisy může změnit → rozbil by otisk). Je jen v neúplném a průběžném exportu (`-1` = nezjištěno); varování `ke` D-10 nese `RokEvidence.odlozeneDb` a UI ho ukáže před exportem.
- Překážka úplnosti `QR_PO_RESTARTU` se jmenuje **`NEVYRIZENA_QR`** (Z17 zakazuje literál typu auditu mimo audit); sloupec CSV zůstává `qr_po_restartu`.
- `ExportVysledek.NeverohodnyCas`: `zalozRocni` při nevěrohodných hodinách nic nevloží.
- `POTVRZENI_CASU.platnost`: u `ODCHYLKA_OD_FS` čas potvrzení + 24 h, jinak `do_mereni`; řádky ze `zdroj=FS` mají v `info` `;zdroj=FS`.
- Název neúplného ročního exportu `pokladna_<PROD|TEST>_<rok>_neuplny_v1.csv` (`NazvyExportu`); labely navíc `CiselnaRada.prvniCisloRady`, parametry snímku u `cislaRokuProExport`.
- Zastaralost (c) navíc `maxIdRoku > trzba_max`.
- `pripominky()` a `odloz(rok)` berou čas z hodin jádra (ne parametr z UI); odložení = `pripominka_exportu.<rok>` = čas + 14 dní.
- Export uzávěrek je samostatný soubor s vlastní hlavičkou (`typ_radku = UZAVERKA`, 28 sloupců, bez otisku), název `pokladna_<PROD|TEST>_uzaverky_<od|zacatek>_<do|dosud>_v1.csv`.
- Uzávěrka čte podklady fronty (24/48 h, blokace) v téže zápisové transakci přes `FrontaEet.podkladyUzaverky` (jen čtení); křížová kontrola eet × fronta jen loguje.
- Neutralizace CSV používá **pevnou tabulku** Cf/Zs/Zl/Zp (jedna verze Unicode) místo `CharCategory` platformy – jinak by se otisk lišil mezi JVM, iOS a Androidem 12 (U+0890/0891, tester); `verify_export.py` stejnou tabulku.
- **Známé body (tester, nízké):** schéma nebrání `INSERT INTO varovani` k ukončenému pokusu potvrzené tržby – obsah exportovaného roku by se změnil, export ale selže fail-closed (`NekonzistentniExport`); trigger „varování jen k běžícímu pokusu“ případně s nejbližší změnou schématu. `prvniCisloRady` nerespektuje snímek `ridMax` (teoreticky jen v neúplném exportu při souběhu).
- **Rok exportu = rok čísla dokladu** (RR), ne rok `dat_trzby` – export je doklad logické řady; `dat_trzby` je v každém řádku a daňový pohled podle `dat_trzby` dává `Uzaverky.prehled(od, doExkl)`. Týká se QR přes přelom roku a QR po restartu; položka `25` kap. 17 („podle `dat_trzby`“) se tím uzavírá (`ke`).
- `odlozene_db` v úplném exportu ne (viz výše) – soubor se `stav=uplny` tedy neříká, že tržby téhož roku mohou ležet v odložené DB; varuje UI z `RokEvidence.odlozeneDb` a dokumentace exportu to musí uvést (`ke`, k potvrzení autorem).
- `verify_export.py` kontroluje formát a neutralizaci; porovnání s DIS+ a odstranění úvodního `'` (kap. 7.5) zatím **nedělá** – při porovnání ručně (`id_pokl` je jediné pole šestice, kterému může apostrof přibýt, a jen před `-`).
- Neúplný a průběžný export čtou stav čísla bez snímku (tržba se snímkem): QR dokončená během generování může dát `POUZITO` bez údajů tržby. Úplný export se netýká (`op`).
- **Bezpečnost (úměrně, `bz`, nízké – jen zapsáno):** `potvrd`/`overUlozeny` kontrolují zastaralost mimo zápisovou transakci (mikroskopické okno; **PR D musí zastaralost ověřit ve své transakci/triggeru**, kap. 8.3); zastaralost nepokrývá změny na místě (viz varování k ukončenému pokusu; PR D před mazáním export znovu vygeneruje a porovná otisk, nebo trigger varování); `uzavri` bere `vytvoreno` bez kontroly hodin (vliv jen na počet propadlých a datum v exportu uzávěrek, ne na EET); časová pole bez uvozovek (formátovač, čtyřmístný rok).
- **`shared` (`bz` D-1):** soubor pro `overUlozeny` číst proudově nejvýš 64 MiB + 1 bajt; při překročení `PrilisVelky` bez volání core.
- **Po review (`op`, `ke`):** `KONCE_RAD` i pro `rady=` prázdné s `neuplna=1` (NOVA_DB); generování a SHA-256 na `Dispatchers.Default`, zápis do `CilExportu` na `Dispatchers.IO`; dvojí `uzavri` téhož návrhu → `Neaktualni` (`NavrhUzaverky.posledniId`); propadlá čísla `uzavren <= ted`; `zalozRocni` pro rok bez čísel → `Neexistuje` (větev triggeru zůstává pro obnovu).
- **`navrh()` výchozí limit doslání se odvozuje z fronty** (kap. 6.4 uváděla 10 s): fronta nezačne pokus, když limit nestačí na timeout opakování `max(mezní doba, 10 s)` + rezervu 2 s (R5); výchozí limit = timeout opakování + rezerva fronty + vlastní rezerva (mezní doba 2–20 s). Kap. 6.4 „10 s“ tím neplatí.
- Pokusy nemají mez snímku (`pokus_max`): pokus zapsaný mezi stránkami neúplného/průběžného exportu u tržby ze snímku změní počet a poslední pokus. Úplný export se netýká (nepotvrzené tržby jsou překážkou); platilo i před dávkovými dotazy (`ke`, známý bod).
- **Výkon:** údaje pokusů, varování, auditu blokace a položky se čtou dávkově po rozsazích tržeb (`Pokus.souhrnProExport`, `Polozka.podleRozsahuTrzeb`); labely `Export.posledniPotvrzeny`, `Udalost.prvniPokusBlokovan` a `max_id` ve `stavRoku` zrušeny (kap. 3.9 je uvádí). Měření `MereniExportuTest` (opt-in, 50 000 čísel / 5 let): roční úplný 10 000 řádků 4,2 MiB – JVM 0,32 s, iOS simulátor 1,57 s; průběžný 50 000 řádků 20,8 MiB – JVM 0,88 s, iOS 6,09 s. **Android 12 změřit** (`-Pandroid.testInstrumentationRunnerArguments.mereni=1`).
- **Paměť:** buffer po kouscích 256 KiB, jedna kopie na přesnou délku; `Sha256.digest` v `eet` kopíruje vstup do paddingu (špička ≈ 2× soubor) – úprava (rozsah/průběžný hash) patří do `eet`, při limitu 64 MiB zatím přijatelné (známý bod).

- **Pravidlo autora 16. 12. 2026 (bezpečnost úměrně):** CI kontroly se dál nezpřísňují – rozšíření Z20 o `exportQueries` (kap. 3.8) se v PR C nedělá, jen zapisuje; nízké a teoretické nálezy se jen zapisují sem.

### 0.2 Dřívější verze

- **v1.1:** převzat tvar `vydana_uctenka`, port a limity prodejce z `34`.
- **v1:** první verze.

---

## 1. Kontext a rozsah

### 1.1 Kontext

- Schéma v1 není zmrazené. **Zmrazí se při prvním distribuovaném buildu (R12).**
- PR 7 zavádí jen **konstantu otisku `sqlite_master`**. Každá pozdější změna schématu před zmrazením znamená aktualizovat konstantu, nic víc.
- **„Uzavřené“ schéma před PR 7 je volba** (méně změn konstanty), ne povinnost. Proto PR A obsahuje jen to, co nezávisí na nenavržených tocích (`op` D11). Mazání a zpřísnění pro obnovu půjdou s návrhem zálohy a obnovy, stále před zmrazením.
- Evidence se dnes nemaže vůbec (D1).

### 1.2 Rozsah

| PR | Obsah |
|---|---|
| **A** schéma | `predvolba`, `vydana_uctenka` (tvar `34`), `uzaverka`, `export_dat`; `predvolba_id` v položkách; CHECKy prodejce; neměnný rozpad platby [Q2 A]; přesný alias certifikátu [D]; CI Z15c, Z21 |
| B `core` | předvolby, implementace `EvidenceUctenek` nad DB (po portu `34`) |
| C `core` | uzávěrka, export CSV (roční, průběžný, uzávěrky), záznam a ověření exportu, připomenutí |
| D | roční mazání (kap. 8) spolu se zálohou a obnovou [Q1 A] |

### 1.3 Mimo rozsah

| Co | Kam |
|---|---|
| model, renderer a PDF účtenky, SPAYD | `34` |
| UI, PIN, ověření obsluhy, sdílení a uložení souboru | `33` / `shared`; `res/xml` a manifest session 7c |
| záloha a obnova (jen požadavky, kap. 11) | návrh fáze 4 (s PR D) |
| služba opravy způsobu platby | fáze 4, po [Q2] |
| náprava odmítnuté tržby R17/D1 | rozhodnutí autora (`26` D1) |

---

## 2. Shrnutí voleb

- **PR A:** 4 tabulky, 17 triggerů, 2 indexy (+ autoindex `UNIQUE`), sloupce `predvolba_id`, CHECKy prodejce. Žádný nový typ `udalost`. Stráže mazání evidence (D1) beze změny.
- **Předvolby** se jen archivují [Q7].
- **Vydaná účtenka** podle `34`: pořadí, kanál, čas a popis sortimentu jen u prvního vydání, bez snímku. Kopie z aktuálních údajů [U2], „KOPIE“ podle dřívějšího PDF, TISK nebo EMAIL [U3].
- **Uzávěrka:** směnová podle `trzba.id` [Q3], neměnná a navazující, s 24/48 h fronty. Storno ani EET nikdy nezamyká. Rozpad platby je v PR A neměnný [Q2 A].
- **Export:** jeden CSV, řádek na číslo dokladu, chronologicky, s řádky přechodů Z, konců řad a potvrzení času [Q4]. Časy ISO s offsetem, částky s čárkou. Doklad prvního pokusu. Neutralizace podle bz Z-1.
- **`export_dat`** jen pro **úplný** roční export: rok skončil, vše `POTVRZENA`, bez rezervace a nevyřízené QR. Obsah je deterministický, otisk se ukládá. Stav `ExportZastaraly` po obnově, mazání nebo novém čísle.
- **Roční mazání (PR D):** celý nejstarší rok; audit s globálním `n` a ověřeným exportem; přijetí FS po roce; závěrečný záznam; zákaz znovuzaložení roku; kontrola stavu fronty; opětovné ověření obsluhy; zpětně přečtený export [Q5]. `udalost` se nemaže [Q6].

---

## 3. Schéma v1 – PR A

### 3.1 Přehled objektů

| Objekt | Druh | Soubor | Výměna (Z11) |
|---|---|---|---|
| `predvolba` + `predvolba_poradi`, `predvolba_id_nemenne`, `predvolba_nemazat` | tabulka, index, 2 triggery | `Predvolba.sq` (nový) | ne |
| `polozka.predvolba_id`, `polozka_nemenna` bez výčtu sloupců | sloupec, trigger změněn | `Polozka.sq` | ne |
| `rezervace_polozka.predvolba_id` | sloupec | `CiselnaRada.sq` | – |
| `vydana_uctenka` + `_poradi`, `_popis_prvni`, `_popis_povinny`, `_nemenna`, `_nemazat` | tabulka, 5 triggerů | `VydanaUctenka.sq` (nový) | `_popis_*` ano |
| CHECKy `prodejce` | tabulka změněna | `Konfigurace.sq` | – |
| `uzaverka` + `_navaznost`, `_nemenna`, `_nemazat` | tabulka, 3 triggery | `Uzaverka.sq` (nový) | `_navaznost` ano |
| `trzba_platba_oprava` | trigger | `Trzba.sq` | ano |
| `export_dat` + `export_dat_rok`, `_vznik`, `_nemenny`, `_id_nemenne`, `_doplneni`, `_nemazat` | tabulka, index, 5 triggerů | `Export.sq` (nový) | `_vznik` ano |
| `certifikat_alias_presny` [D] | trigger | `Certifikat.sq` | ne |

Beze změny: `udalost*`, `db_info*`, stráže mazání evidence, `trzba_vazba_nemenna`. Celkem 17 nových triggerů.

### 3.2 `Predvolba.sq`

```sql
-- Předvolby položek (docs/35 kap. 4). Konfigurace, ne evidence: položka tržby nese snímek názvu a ceny,
-- predvolba_id je jen vazba pro přehledy. Nemaže se, jen archivuje (aktivni = 0) [Q7 A].
CREATE TABLE predvolba (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  nazev TEXT NOT NULL CHECK (length(nazev) BETWEEN 1 AND 100 AND instr(CAST(nazev AS BLOB), x'00') = 0),
  cena_jednotkova INTEGER NOT NULL CHECK (cena_jednotkova BETWEEN 1 AND 9999999999),
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 0 AND 9999),
  aktivni INTEGER NOT NULL DEFAULT 1 CHECK (aktivni IN (0, 1)),
  vytvoreno INTEGER NOT NULL,
  zmeneno INTEGER NOT NULL
);

CREATE INDEX predvolba_poradi ON predvolba (aktivni, poradi, id);

CREATE TRIGGER predvolba_id_nemenne BEFORE UPDATE ON predvolba WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id predvolby je nemenne'); END;

-- Q7 A: jen archivace; na předvolbu odkazují položky tržeb a rezervací (FK bez akce)
CREATE TRIGGER predvolba_nemazat BEFORE DELETE ON predvolba
BEGIN SELECT RAISE(ABORT, 'predvolbu nelze smazat'); END;
```

### 3.3 `predvolba_id` v položkách

- `polozka` a `rezervace_polozka` dostanou `predvolba_id INTEGER REFERENCES predvolba (id)`. FK bez akce, předvolba se nemaže, proto index není potřeba.
- Sloupec je i v rezervaci, jinak by se vazba ztratila u QR, kde T2a kopíruje položky z rezervace.
- `polozka_nemenna` se změní na `BEFORE UPDATE ON polozka` **bez výčtu sloupců**. Důvod výčtu (SET NULL, N11) odpadá; bez výčtu jsou neměnné i budoucí sloupce (`ext_*`).

### 3.4 `VydanaUctenka.sq` (tvar `34` kap. 9.2)

```sql
-- Vydané účtenky (docs/34 kap. 9.2, docs/35 kap. 5, 10): append-only, bez snímku (U2). „KOPIE“ odvozuje port
-- z dřívějších PDF/TISK/EMAIL (U3). U řetězce nápravy (26 D1) je trzba_id kořen. E-mail zákazníka se neukládá.
CREATE TABLE vydana_uctenka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  trzba_id INTEGER NOT NULL REFERENCES trzba (id) ON DELETE CASCADE,
  poradi INTEGER NOT NULL CHECK (poradi BETWEEN 1 AND 9999),
  kanal TEXT AS KanalUctenky NOT NULL CHECK (kanal IN ('DISPLEJ', 'PDF', 'TISK', 'EMAIL')),
  cas INTEGER NOT NULL,
  popis_sortimentu TEXT CHECK (popis_sortimentu IS NULL OR (length(popis_sortimentu) BETWEEN 1 AND 100
                               AND instr(CAST(popis_sortimentu AS BLOB), x'00') = 0)),
  UNIQUE (trzba_id, poradi)
);

-- Souvislé pořadí vydání tržby (fail-closed i pro NULL). Nevyměnitelný.
CREATE TRIGGER vydana_uctenka_poradi BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS NOT (SELECT coalesce(max(poradi), 0) + 1 FROM vydana_uctenka WHERE trzba_id = new.trzba_id)
BEGIN SELECT RAISE(ABORT, 'poradi vydani neni souvisle'); END;

-- Popis sortimentu jen u prvního vydání. Vyměnitelný (Z11).
CREATE TRIGGER vydana_uctenka_popis_prvni BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS NOT 1 AND new.popis_sortimentu IS NOT NULL
BEGIN SELECT RAISE(ABORT, 'popis sortimentu jen u prvniho vydani'); END;

-- Tržba bez položek má u prvního vydání popis povinný (pojistka totálního sestavení). Vyměnitelný.
CREATE TRIGGER vydana_uctenka_popis_povinny BEFORE INSERT ON vydana_uctenka
WHEN new.poradi IS 1 AND new.popis_sortimentu IS NULL
 AND NOT EXISTS (SELECT 1 FROM polozka WHERE trzba_id = new.trzba_id)
BEGIN SELECT RAISE(ABORT, 'trzba bez polozek vyzaduje popis sortimentu'); END;

CREATE TRIGGER vydana_uctenka_nemenna BEFORE UPDATE ON vydana_uctenka
BEGIN SELECT RAISE(ABORT, 'vydana uctenka je nemenna'); END;

-- Jen kaskádou se smazáním tržby (vzor polozka_nemazat). Nevyměnitelný.
CREATE TRIGGER vydana_uctenka_nemazat BEFORE DELETE ON vydana_uctenka
WHEN EXISTS (SELECT 1 FROM trzba WHERE id = old.trzba_id)
BEGIN SELECT RAISE(ABORT, 'vydanou uctenku nelze smazat'); END;
```

`UNIQUE (trzba_id, poradi)` slouží i jako index pro `max(poradi)` a pro kaskádu. Výčet `kanal` zůstává v CHECK (F2: v triggerech jen často měněné výčty); `EMAIL` už ve výčtu je.

### 3.4a `prodejce` – limity (`34` kap. 3.2, [U12]; P6 dohodnuto)

```sql
-- Limity podle docs/34 kap. 3.2. iban: jen CZ IBAN, za 'CZ' jen číslice (dohoda P6). qr_zprava: uložená normalizovaná
-- (34 kap. 4.3). Textová pole bez NUL (length() v SQLite končí na NUL). Komentáře jen nad příkazem (S2).
CREATE TABLE prodejce (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  jmeno TEXT NOT NULL CHECK (length(jmeno) BETWEEN 1 AND 100 AND instr(CAST(jmeno AS BLOB), x'00') = 0),
  ico TEXT CHECK (ico IS NULL OR (length(ico) = 8 AND ico NOT GLOB '*[^0-9]*')),
  adresa TEXT NOT NULL CHECK (length(adresa) BETWEEN 1 AND 200 AND instr(CAST(adresa AS BLOB), x'00') = 0),
  provozovna TEXT CHECK (provozovna IS NULL
                         OR (length(provozovna) BETWEEN 1 AND 100 AND instr(CAST(provozovna AS BLOB), x'00') = 0)),
  text_paticka TEXT CHECK (text_paticka IS NULL
                           OR (length(text_paticka) BETWEEN 1 AND 200 AND instr(CAST(text_paticka AS BLOB), x'00') = 0)),
  vychozi_popis TEXT CHECK (vychozi_popis IS NULL
                            OR (length(vychozi_popis) BETWEEN 1 AND 100 AND instr(CAST(vychozi_popis AS BLOB), x'00') = 0)),
  iban TEXT CHECK (iban IS NULL OR (length(iban) = 24 AND substr(iban, 1, 2) = 'CZ' AND substr(iban, 3) NOT GLOB '*[^0-9]*')),
  qr_zprava TEXT CHECK (qr_zprava IS NULL OR (length(qr_zprava) BETWEEN 1 AND 60 AND instr(qr_zprava, '*') = 0
                        AND instr(CAST(qr_zprava AS BLOB), x'00') = 0)),
  zmeneno INTEGER NOT NULL
);
```

- Ořez, řídicí znaky a Unicode Cf hlídá API.
- `uctenka.eic` ([U18]) **zrušeno** (`51` UV0): EIČ se na účtenku netiskne nikdy, klíč se nečte.

### 3.5 `Uzaverka.sq` a rozpad platby

```sql
-- Uzávěrka (docs/35 kap. 6): směnová (Q3 A), rozsah (trzba_po, trzba_do]. Neměnný snímek; součty počítá core v téže
-- zápisové transakci, trigger hlídá navázání a horní mez (přepočet součtů by znemožnil obnovu uzávěrek smazaných let).
CREATE TABLE uzaverka (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  vytvoreno INTEGER NOT NULL,
  trzba_po INTEGER NOT NULL CHECK (trzba_po >= 0),
  trzba_do INTEGER NOT NULL,
  cas_od INTEGER,
  cas_do INTEGER,
  pocet_prodeju INTEGER NOT NULL CHECK (pocet_prodeju >= 0),
  pocet_storen INTEGER NOT NULL CHECK (pocet_storen >= 0),
  prodej_hotove INTEGER NOT NULL CHECK (prodej_hotove >= 0),
  prodej_qr INTEGER NOT NULL CHECK (prodej_qr >= 0),
  storno_hotove INTEGER NOT NULL CHECK (storno_hotove <= 0),
  storno_prevod INTEGER NOT NULL CHECK (storno_prevod <= 0),
  vratky_bez_vazby INTEGER NOT NULL CHECK (vratky_bez_vazby <= 0),
  pocet_propadlych INTEGER NOT NULL CHECK (pocet_propadlych >= 0),
  eet_potvrzeno INTEGER NOT NULL CHECK (eet_potvrzeno >= 0),
  eet_ceka INTEGER NOT NULL CHECK (eet_ceka >= 0),
  eet_odmitnuto INTEGER NOT NULL CHECK (eet_odmitnuto >= 0),
  fronta_ceka INTEGER NOT NULL CHECK (fronta_ceka >= 0),
  fronta_odmitnuto INTEGER NOT NULL CHECK (fronta_odmitnuto >= 0),
  fronta_po24h INTEGER NOT NULL CHECK (fronta_po24h >= 0),
  fronta_po48h INTEGER NOT NULL CHECK (fronta_po48h >= 0),
  fronta_blokace TEXT CHECK (fronta_blokace IS NULL
                             OR (length(fronta_blokace) BETWEEN 1 AND 200 AND fronta_blokace NOT GLOB '*[^A-Z_,]*')),
  hotovost_pocatek INTEGER CHECK (hotovost_pocatek IS NULL OR hotovost_pocatek BETWEEN 0 AND 9999999999),
  hotovost_konec INTEGER CHECK (hotovost_konec IS NULL OR hotovost_konec BETWEEN 0 AND 9999999999),
  verze INTEGER NOT NULL CHECK (verze BETWEEN 1 AND 99),
  CHECK (trzba_do >= trzba_po),
  CHECK ((cas_od IS NULL) = (cas_do IS NULL) AND (cas_od IS NULL OR cas_od <= cas_do)),
  CHECK ((cas_od IS NULL) = (pocet_prodeju + pocet_storen = 0)),
  CHECK (eet_potvrzeno + eet_ceka + eet_odmitnuto = pocet_prodeju + pocet_storen),
  CHECK (eet_ceka <= fronta_ceka AND eet_odmitnuto <= fronta_odmitnuto),
  CHECK (fronta_po48h <= fronta_po24h AND fronta_po24h <= fronta_ceka + fronta_odmitnuto),
  CHECK (vratky_bez_vazby >= storno_hotove + storno_prevod)
);

-- Jen v režimu PLNY (fail-closed bez db_info); trzba_po = trzba_do poslední uzávěrky; trzba_do = trzba_po (prázdná,
-- i po smazání posledních tržeb) nebo ≤ max(trzba.id). Vyměnitelný (Z11).
CREATE TRIGGER uzaverka_navaznost BEFORE INSERT ON uzaverka
WHEN NOT coalesce(
  (SELECT rezim FROM db_info WHERE id = 1) IS 'PLNY'
  AND new.trzba_po = coalesce((SELECT trzba_do FROM uzaverka WHERE id = (SELECT max(id) FROM uzaverka)), 0)
  AND (new.trzba_do = new.trzba_po OR new.trzba_do <= (SELECT coalesce(max(id), 0) FROM trzba)),
  0)
BEGIN SELECT RAISE(ABORT, 'uzaverka nenavazuje'); END;

CREATE TRIGGER uzaverka_nemenna BEFORE UPDATE ON uzaverka
BEGIN SELECT RAISE(ABORT, 'uzaverka je nemenna'); END;

CREATE TRIGGER uzaverka_nemazat BEFORE DELETE ON uzaverka
BEGIN SELECT RAISE(ABORT, 'uzaverku nelze smazat'); END;
```

```sql
-- Trzba.sq – Q2 A: rozpad platby (castka_hotove, castka_qr) je neměnný. Vyměnitelný (Z11): služba opravy (fáze 4)
-- ho nahradí variantou s auditem OPRAVA_PLATBY, zámkem uzávěrkou a ročním exportem (docs/35 kap. 6.3).
CREATE TRIGGER trzba_platba_oprava BEFORE UPDATE OF castka_hotove, castka_qr ON trzba
BEGIN SELECT RAISE(ABORT, 'zpusob platby nelze zmenit'); END;
```

Komentář u `trzba_data_nemenna` v `Trzba.sq` („`castka_*` měnitelné – `opravitZpusobPlatby`“) se upraví na odkaz na `trzba_platba_oprava` (`op` D12).

### 3.6 `Export.sq`

**Podmínka QRC(Y)** – rok Y nemá nevyřízenou QR zaplacenou před restartem řady. Je to přesně `CiselnaRada.propadleQrCekajici` omezené na rok Y (`op` Z2):

```sql
NOT EXISTS (SELECT 1 FROM cislo_dokladu c
  JOIN udalost pr ON pr.typ = 'CISLO_PROPADLO' AND pr.detail = 'porad=' || c.porad_cis || ';duvod=NEDOKONCENO;restart=1'
  JOIN udalost v ON v.id = pr.id + 1 AND v.typ = 'RESTART_RADY' AND substr(v.detail, 1, 8) = 'situace='
  WHERE c.rok = :Y AND c.ucel = 'QR' AND c.stav = 'PROPADLO' AND c.duvod_propadnuti = 'NEDOKONCENO'
    AND EXISTS (SELECT 1 FROM udalost z WHERE z.typ = 'QR_PO_RESTARTU' AND z.detail = 'zaplaceno;porad=' || c.porad_cis)
    AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.typ = 'QR_PO_RESTARTU'
                    AND (u.detail = 'odmitnuto;puvodni=' || c.porad_cis
                         OR (substr(u.detail, 1, 6) = 'porad=' AND substr(u.detail, -10) = c.porad_cis))))
```

```sql
-- Úplný roční export (docs/35 kap. 7.6): rok skončil, všechna čísla uzavřená, všechny tržby POTVRZENA, žádná nevyřízená
-- QR po restartu. Neúplné a průběžné exporty se nezaznamenávají. Vazba na stav DB přes počty a trzba.id
-- (AUTOINCREMENT), ne rowid. Cyklus: vznik → otisk (jednou) → potvrzení obsluhou a/nebo ověření zpětným přečtením
-- (každé jednou). Nemaže se.
CREATE TABLE export_dat (
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  rok INTEGER NOT NULL CHECK (rok BETWEEN 2026 AND 2099),
  verze_formatu INTEGER NOT NULL CHECK (verze_formatu BETWEEN 1 AND 99),
  trzba_max INTEGER NOT NULL CHECK (trzba_max >= 0),
  udalost_max INTEGER NOT NULL CHECK (udalost_max >= 0),
  pocet_trzeb INTEGER NOT NULL CHECK (pocet_trzeb >= 0),
  pocet_cisel INTEGER NOT NULL CHECK (pocet_cisel >= 0),
  vytvoreno INTEGER NOT NULL,
  otisk_sha256 TEXT CHECK (otisk_sha256 IS NULL OR (length(otisk_sha256) = 64 AND otisk_sha256 NOT GLOB '*[^0-9a-f]*')),
  potvrzeno INTEGER,
  overeno INTEGER,
  CHECK ((potvrzeno IS NULL AND overeno IS NULL) OR otisk_sha256 IS NOT NULL)
);

CREATE INDEX export_dat_rok ON export_dat (rok, id);

-- Vznik jen v PLNY, bez otisku a potvrzení, s maximy ne nad stavem DB (op D3, bz D-7). Rok skončil (rok(vytvoreno)
-- v Praze; 1. 1. je vždy zimní čas, proto UTC rok z vytvoreno + 3600). Buď rok nemá čísla (obnova záznamu o smazaném
-- roce, kap. 11 Z13), nebo počty sedí, nic není REZERVOVANO, všechny tržby roku jsou POTVRZENA s id ≤ trzba_max a platí
-- QRC(rok). Vyměnitelný (Z11).
CREATE TRIGGER export_dat_vznik BEFORE INSERT ON export_dat
WHEN NOT coalesce(
  (SELECT rezim FROM db_info WHERE id = 1) IS 'PLNY'
  AND new.otisk_sha256 IS NULL AND new.potvrzeno IS NULL AND new.overeno IS NULL
  AND new.trzba_max <= (SELECT coalesce(max(id), 0) FROM trzba)
  AND new.udalost_max <= (SELECT coalesce(max(id), 0) FROM udalost)
  AND new.rok < CAST(strftime('%Y', new.vytvoreno + 3600, 'unixepoch') AS INTEGER)
  AND (NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = new.rok)
    OR (new.pocet_cisel = (SELECT count(*) FROM cislo_dokladu WHERE rok = new.rok)
        AND new.pocet_trzeb = (SELECT count(*) FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                               WHERE c.rok = new.rok)
        AND NOT EXISTS (SELECT 1 FROM cislo_dokladu WHERE rok = new.rok AND stav = 'REZERVOVANO')
        AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c JOIN trzba t ON t.porad_cis = c.porad_cis
                        WHERE c.rok = new.rok AND (t.stav_eet IS NOT 'POTVRZENA' OR t.id > new.trzba_max))
        AND /* QRC(new.rok) – SQL výše */ 1)),
  0)
BEGIN SELECT RAISE(ABORT, 'export neodpovida stavu databaze'); END;

CREATE TRIGGER export_dat_nemenny
BEFORE UPDATE OF rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, vytvoreno ON export_dat
BEGIN SELECT RAISE(ABORT, 'export je nemenny'); END;

CREATE TRIGGER export_dat_id_nemenne BEFORE UPDATE ON export_dat WHEN new.id IS NOT old.id
BEGIN SELECT RAISE(ABORT, 'id exportu je nemenne'); END;

-- Přechody: otisk jednou (bez potvrzení a ověření); potvrzení a ověření každé jednou, otisk beze změny
CREATE TRIGGER export_dat_doplneni BEFORE UPDATE OF otisk_sha256, potvrzeno, overeno ON export_dat
WHEN NOT coalesce(
  (old.otisk_sha256 IS NULL AND new.otisk_sha256 IS NOT NULL AND new.potvrzeno IS NULL AND new.overeno IS NULL)
  OR (old.otisk_sha256 IS NOT NULL AND new.otisk_sha256 IS old.otisk_sha256
      AND (old.potvrzeno IS NULL OR new.potvrzeno IS old.potvrzeno)
      AND (old.overeno IS NULL OR new.overeno IS old.overeno)
      AND (new.potvrzeno IS NOT old.potvrzeno OR new.overeno IS NOT old.overeno)),
  0)
BEGIN SELECT RAISE(ABORT, 'export: neplatna zmena'); END;

CREATE TRIGGER export_dat_nemazat BEFORE DELETE ON export_dat
BEGIN SELECT RAISE(ABORT, 'export nelze smazat'); END;
```

`potvrzeno` = obsluha potvrdila uložení (vypne připomenutí). `overeno` = soubor uložený systémovým výběrem byl zpětně přečten a otisk sedí (podklad mazání [Q5 A]). Zastaralost (kap. 7.6) se neukládá, odvozuje se.

### 3.7 Přesný alias certifikátu [D]

```sql
-- Certifikat.sq – docs/31 kap. 14: alias v přesném tvaru AliasKlice (prefix + prvních 16 znaků otisku), ne jen prefix
-- (certifikat_prostredi). Řádek s jiným tvarem by fronta trvale odmítla (PROSTREDI_NEPOVOLENO). Fail-closed. Nevyměnitelný.
CREATE TRIGGER certifikat_alias_presny BEFORE INSERT ON certifikat
WHEN new.alias IS NOT ('eet-pg-' || substr(new.otisk_sha256, 1, 16))
 AND new.alias IS NOT ('eet-prod-' || substr(new.otisk_sha256, 1, 16))
BEGIN SELECT RAISE(ABORT, 'alias certifikatu neodpovida otisku'); END;
```

Na trigger se shodli `op` i `bz`. Zpřísnění `db_info_instalace_audit` pro `OBNOVA_ZALOHY` se **odkládá** do návrhu obnovy (`op` D11; `bz` D-6 doporučuje vázat na hodnotu `instalace`, kap. 11 Z7).

### 3.8 Vyměnitelnost, evidence, CI

- **`kontrola-sql-povoleno.txt` (PR A), řádky `vymenitelny`:** `trzba_platba_oprava`, `uzaverka_navaznost`, `export_dat_vznik`, `vydana_uctenka_popis_prvni`, `vydana_uctenka_popis_povinny`. Ostatní nové triggery jsou nevyměnitelné.
- **Tabulky evidence** (`16` kap. 8, jen `ADD COLUMN`): přibývají `vydana_uctenka`, `uzaverka`, `export_dat`. `predvolba` a `prodejce` jsou konfigurace.
- **Kontrola SQL** (`tools/ci/kontrola-sql.pl`, samotest; `bz`):
  - **PR A – Z15c:** seznam tabulek rozšířit o `predvolba`, `vydana_uctenka`, `uzaverka`, `export_dat`.
  - **PR A – Z21:** `VACUUM` bez `INTO` nikde v produkčním kódu ani v `.sq`/`.sqm`; `VACUUM INTO` jen `db/Snimkovac.kt` a budoucí záloha (přesná cesta). Důvod: dokumentace SQLite připouští, že `VACUUM` změní `rowid` tabulek bez `INTEGER PRIMARY KEY` (`cislo_dokladu`, snímek `idC` `25` 4.5).
  - **PR B/C – Z20** (`op` D11; cesty pod `core/src/commonMain/…`): zápisové labely `Predvolba` jen `predvolby/`; `vydanaUctenkaQueries.vlozit` jen `vydani/EvidenceUctenekDb.kt`; `uzaverkaQueries.vlozit` jen `uzaverka/`; `exportQueries.vlozit`/`doplnitOtisk`/`potvrdit`/`overit` jen `export/`; v PR D navíc `zapsatRocniMazani`, `prevestStornaRoku`, `smazat*Roku` jen `export/RocniMazani.kt`.
  - **Z12/Z12b:** výjimka pro zápis souboru exportu a úklid dočasné kopie platí jen na přesné cestě v `shared` (PR session UI/7c, kap. 7.7). Vzor je `core/…/log/ExportLogu.kt`.

### 3.9 Labely `.sq`

| Soubor | Labely |
|---|---|
| `Predvolba` | `vlozit`, `vlozenoId`, `upravit` (`WHERE id = ? AND aktivni = 1`), `archivovat`, `obnovit`, `nastavitPoradi`, `aktivni`, `vsechny`, `podleId`, `pocetAktivnich`, `maxPoradi` |
| `Polozka` | `vlozit` (+ `predvolba_id`), `podleTrzby` |
| `CiselnaRada` | `vlozitRezervacniPolozku` (+ `predvolba_id`); `roky`, `rezervovanoVRoce`, `pocetCiselRoku`, `cislaRokuProExport` (stránka podle `rowid`), `propadlaOd`, `qrCekajiciVRoce` (QRC) |
| `Trzba` | `souhrnRozsahu`, `souhrnObdobi` (index `trzba_cas`), `maxId`, `nepotvrzeneVRozsahu`, `stavRoku`, `pocetTrzebRoku`, `maxIdRoku` |
| `Pokus` | `souhrnProExport` (počet bez `LOKALNI_CHYBA`, první pokus, poslední výsledek, přijatý pokus, `odchylka_casu_s` prvního zaslání) |
| `Udalost` | `udalostiProExport` (`id <= :udalostMax`), `prvniPokusBlokovan` (`PRVNI_POKUS_BLOKOVAN` `trzba=<id>;…`, `id <= :udalostMax`), `zastaralostExportu` (`OBNOVA_ZALOHY`/`ROCNI_MAZANI hotovo` s `id > :udalostMax`), `maxId` |
| `VydanaUctenka` | `vlozit`, `podleTrzby`, `dalsiPoradi`, `existujeVydaniKopie` (`kanal IN ('PDF', 'TISK', 'EMAIL')`), `popisPrvniho` |
| `Uzaverka` | `vlozit`, `posledni`, `seznam`, `podleId` |
| `Export` | `vlozit`, `vlozenoId`, `doplnitOtisk` (`… AND otisk_sha256 IS NULL`), `potvrdit` (`… AND potvrzeno IS NULL AND otisk_sha256 IS NOT NULL`), `overit` (obdobně), `podleId`, `rocni`, `posledniPotvrzeny` |

```sql
souhrnRozsahu:
SELECT count(CASE WHEN typ = 'PRODEJ' THEN 1 END) AS pocet_prodeju,
       count(CASE WHEN typ = 'STORNO' THEN 1 END) AS pocet_storen,
       coalesce(sum(CASE WHEN typ = 'PRODEJ' THEN castka_hotove END), 0) AS prodej_hotove,
       coalesce(sum(CASE WHEN typ = 'PRODEJ' THEN castka_qr END), 0) AS prodej_qr,
       coalesce(sum(CASE WHEN typ = 'STORNO' THEN castka_hotove END), 0) AS storno_hotove,
       coalesce(sum(CASE WHEN typ = 'STORNO' THEN castka_qr END), 0) AS storno_prevod,
       coalesce(sum(CASE WHEN typ = 'STORNO' AND duvod_bez_vazby IS NOT NULL THEN celk_trzba END), 0) AS vratky_bez_vazby,
       count(CASE WHEN stav_eet = 'POTVRZENA' THEN 1 END) AS eet_potvrzeno,
       count(CASE WHEN stav_eet = 'CEKA' THEN 1 END) AS eet_ceka,
       count(CASE WHEN stav_eet = 'ODMITNUTA' THEN 1 END) AS eet_odmitnuto,
       min(dat_trzby) AS cas_od, max(dat_trzby) AS cas_do
FROM trzba WHERE id > :po AND id <= :do;
```

### 3.10 Postup a dotčené testy

1. Upravit `.sq` (komentáře jen nad příkazy, S2; `new.`/`old.` malými písmeny; bez `CASE` v tělech triggerů).
2. Smazat `1.db` a samostatně spustit `:core:generateCommonMainPokladnaDbSchema` (`16` kap. 8).
3. `:core:verifySqlDelightMigration`, `tools/ci/kontrola-sql.sh --samotest && tools/ci/kontrola-sql.sh`.
4. Zlatý seznam `SchemaSnimekTest`: +4 tabulky, +2 indexy + autoindex, +17 triggerů; změněné `prodejce`, `polozka`, `rezervace_polozka`, `polozka_nemenna`.
5. **Fixture:**
   - `KonfiguraceSchemaTest` (IBAN dřív 15–34 znaků);
   - `CertifikatSchemaTest`, `TestDb` (alias odvozený z otisku);
   - `SchemaV1DoplnekTest` (dnes mění `castka_*` u `ODMITNUTA` – nově `RAISE`, `trzba_platba_oprava`);
   - testy UPDATE položek (`polozka_nemenna` bez výčtu).
6. JVM, iOS simulátor a **Android 12 (API 31)**: `strftime(…, 'unixepoch')`, `x'00'`, `JOIN` v triggerech.

---

## 4. `core/predvolby` (PR B)

```kotlin
@JvmInline value class PredvolbaId(val hodnota: Long)
class Predvolba internal constructor(val id: PredvolbaId, val nazev: String, val cena: Halere, val poradi: Int, val aktivni: Boolean)
data class NovaPredvolba(val nazev: String, val cena: Halere)

sealed interface PredvolbyVysledek<out T> {
    data class Ok<T>(val hodnota: T) : PredvolbyVysledek<T>
    data class NeplatnyVstup(val pole: List<String>) : PredvolbyVysledek<Nothing>
    data object PrilisMnoho : PredvolbyVysledek<Nothing>        // > 200 aktivních [D]
    data object Neexistuje : PredvolbyVysledek<Nothing>
    data object JenOvereni : PredvolbyVysledek<Nothing>
    data class DbNedostupna(val zdravi: ZdraviDb) : PredvolbyVysledek<Nothing>
    data class Chyba(val typ: String) : PredvolbyVysledek<Nothing>
}

interface Predvolby {
    val aktivni: Flow<List<Predvolba>>
    suspend fun vsechny(): PredvolbyVysledek<List<Predvolba>>
    suspend fun pridej(p: NovaPredvolba): PredvolbyVysledek<Predvolba>
    suspend fun uprav(id: PredvolbaId, p: NovaPredvolba): PredvolbyVysledek<Predvolba>
    suspend fun archivuj(id: PredvolbaId): PredvolbyVysledek<Unit>
    suspend fun obnov(id: PredvolbaId): PredvolbyVysledek<Unit>
    suspend fun serad(poradi: List<PredvolbaId>): PredvolbyVysledek<Unit>
}
// NovaPolozka(…, val predvolba: PredvolbaId? = null) – zpětně kompatibilní
```

Validace názvu sdílí `ValidaceProdeje` (ořez, 1–100, bez řídicích znaků a Cf, ne vyhrazené názvy doplňku `34` U10). Úprava ceny historii nemění.

---

## 5. `core/vydani` – evidence vydané účtenky (PR B)

Převzato z `34` kap. 9.2. Port `EvidenceUctenek`, `UctenkyService` a kontrakt definuje `34` v `core/uctenka`. `35` dodá `core/vydani/EvidenceUctenekDb.kt` a nad ní spustí `EvidenceUctenekKontrakt`.

- **Ukládá se:** tržba (kořen nápravy), pořadí, kanál, čas, popis sortimentu jen u prvního vydání. Žádný snímek [U2].
- **„KOPIE“** = existuje dřívější PDF, TISK nebo EMAIL [U3]. Odvozuje se v transakci, neukládá se.
- **`zaznamenejVydani`** = jedna zápisová transakce (`ZapisDb.zapis`), body 1–7 `34` 9.2. Porušení `UNIQUE`/`_poradi` → `Soubeh`, nad 9999 vydání → `LimitVydani` (P7), `_popis_*` → `ChybiPopis`. Zápis je před výstupem (P4, předloží autorovi `34`).
- **Údaje EET** z tržby, nikdy z konfigurace. `vsPlatby` z auditu `QR_PO_RESTARTU` (`udalost` se nemaže [Q6 A], takže zůstane i po smazání roku propadlého čísla).

---

## 6. Uzávěrka (`core/uzaverka`, PR C)

### 6.1 Pojmy

- **Přehled** (`prehled(od, doExkl)`, `prehledDne(ted)`): čtení součtů podle `dat_trzby`, nic nezapisuje. Hranice dne `Europe/Prague` z `PragueTime`.
- **Uzávěrka** (`uzavri`): neměnný záznam **od poslední uzávěrky do teď** podle `trzba.id` [Q3 A]. Bez mezer a překryvů nezávisle na hodinách.

### 6.2 Výpočet

| Údaj | Výpočet |
|---|---|
| rozsah | `trzba_po` = `trzba_do` poslední uzávěrky (0); `trzba_do` = `max(trzba.id)`, nebo `trzba_po`, když tržby chybí |
| prodeje / storna | počty podle `typ` |
| hotovost | Σ `castka_hotove` (zaokrouhlení a spropitné jsou v ní, `25` 5.1) |
| QR / převod | `prodej_qr` = Σ `castka_qr` prodejů, `storno_prevod` = Σ `castka_qr` storen |
| vratky bez vazby | Σ `celk_trzba` storen s `duvod_bez_vazby` (`16` O10) |
| propadlá čísla | `PROPADLO` s `uzavren` ≥ `vytvoreno` předchozí uzávěrky [D] |
| EET v rozsahu | `POTVRZENA` / `CEKA` / `ODMITNUTA` při uzávěrce. V UI se `ODMITNUTA` zobrazí jako **„nezaevidováno“** (`ke` D-7) |
| fronta | `fronta_ceka`, `fronta_odmitnuto`, `fronta_po24h`, `fronta_po48h` (`StavFronty`, R7), `fronta_blokace` |
| hotovost v pokladně | počátek (návrh = konec předchozí) a konec zadá obsluha, obojí nepovinné; rozdíl se počítá, neukládá |

Karty v1 nejsou (`06` 4.3). Spropitné a zaokrouhlení se neukládají zvlášť. UI je smí dopočítat z položek až s `34` U10 (vyhrazené názvy).

### 6.3 Co uzávěrka uzamyká [Q2]

| | **A (doporučeno)** | B | C |
|---|---|---|---|
| storno tržby z uzavřené směny | povoleno | povoleno | povoleno |
| stav EET, doslání, znovuzařazení | nikdy nezamčeno | nezamčeno | nezamčeno |
| oprava způsobu platby (pozn.: audit `OPRAVA_PLATBY` s prefixem `obnova;` z obnovy ze zálohy, `43` kap. 2.4, **není** oprávnění ke změně platby, jen vazba starého a nového čísla QR; výjimka z Q5, rozhodnuto autorem 19. 12. 2026, viz `25` Q5) | v PR A zakázaná (`trzba_platba_oprava` bez podmínky, vyměnitelný); služba opravy později výměnou triggeru za variantu s auditem `OPRAVA_PLATBY` a zámkem uzávěrkou a ročním exportem | hned s auditem a zámkem | kdykoli s auditem, UI „změněno po uzávěrce“ |

**Požadavky na budoucí službu opravy** (`ke` D-1):

- `celk_trzba` (skutečně přijatá částka) se nemění.
- Když by se lišila (hotově se zaokrouhlením 25,00 × QR 24,50), jde o storno + novou tržbu, ne o opravu.
- Oprava vyžaduje potvrzení obsluhou.
- Export ponese příznak `oprava_platby`.

### 6.4 Stavy a chyby

- `navrh()` spustí `fronta.zpracuj(UZAVERKA, limit = 10 s)`. Vrátí souhrn, nepotvrzené tržby rozsahu (nejvýš 50) a `StavFronty`.
- `uzavri(navrh, …)` v jedné zápisové transakci přepočítá rozsah a součty z DB. Při jiném `trzba_do` vrátí `Neaktualni`.
- `OtevrenaRezervace(porad)`: číslo by jinak propadlo mimo uzávěrku.
- Prázdná uzávěrka povolena; PIN ne [D]. `JEN_OVERENI` → `JenOvereni` (a trigger).

```kotlin
class SouhrnTrzeb internal constructor(val pocetProdeju: Int, val pocetStoren: Int, val prodejHotove: Halere, val prodejQr: Halere,
    val stornoHotove: Halere, val stornoPrevod: Halere, val vratkyBezVazby: Halere, val pocetPropadlych: Int,
    val eetPotvrzeno: Int, val eetCeka: Int, val eetOdmitnuto: Int, val casOd: Long?, val casDo: Long?)
class NavrhUzaverky internal constructor(internal val trzbaPo: Long, internal val trzbaDo: Long, val souhrn: SouhrnTrzeb,
    val nepotvrzene: List<TrzbaKratce>, val fronta: StavFronty, val navrhPocatku: Halere?)
class Uzaverka internal constructor(val id: Long, val vytvoreno: Long, val souhrn: SouhrnTrzeb, val frontaCeka: Int,
    val frontaOdmitnuto: Int, val frontaPo24h: Int, val frontaPo48h: Int, val blokace: Set<Blokace>,
    val hotovostPocatek: Halere?, val hotovostKonec: Halere?) { val rozdilHotovosti: Halere? }
sealed interface UzaverkaVysledek<out T> { /* Ok, OtevrenaRezervace(porad), Neaktualni, NeplatnyVstup(pole), JenOvereni, DbNedostupna, Chyba(typ) */ }
interface Uzaverky {
    suspend fun prehled(od: Long, doExkl: Long): UzaverkaVysledek<SouhrnTrzeb>
    suspend fun prehledDne(ted: Long): UzaverkaVysledek<SouhrnTrzeb>
    suspend fun navrh(limitDoslani: Duration = 10.seconds): UzaverkaVysledek<NavrhUzaverky>
    suspend fun uzavri(navrh: NavrhUzaverky, hotovostPocatek: Halere?, hotovostKonec: Halere?): UzaverkaVysledek<Uzaverka>
    suspend fun seznam(predId: Long? = null, limit: Int = 50): UzaverkaVysledek<List<Uzaverka>>
}
```

---

## 7. Export CSV (`core/export`, PR C)

### 7.1 Druhy

| Export | Rozsah | Záznam v DB |
|---|---|---|
| **roční úplný** | všechna čísla roku Y + události roku Y | `export_dat` (otisk, potvrzení, ověření) |
| roční neúplný / průběžný | čísla roku Y, resp. s `pridelen` v `[od, doExkl)` | ne (žádný otisk, není snímek, `op` D4) |
| uzávěrky | `uzaverka` v období | ne |

### 7.2 Formát [Q4 A]

- **Jeden soubor, řádek na každé číslo dokladu.**
  - Řádky `CISLO` jsou seřazené podle `cislo_dokladu.rowid`, tedy chronologicky podle vzniku; Z je náhodné (`ke` D-2).
  - Řádky událostí (`PRECHOD_Z`, `KONCE_RAD`, `POTVRZENI_CASU`) stojí před prvním číslem s `pridelen ≥ cas_udalosti`; když takové není, na konci; při shodě jde událost první.
  - Událost patří do roku Y, když rok(`cas`) v Praze = Y.
- UTF-8 s BOM, oddělovač `;`, CRLF, první řádek = názvy sloupců (ASCII `snake_case`). Textová pole vždy v uvozovkách (vnitřní `"` zdvojené), čísla a časy bez uvozovek.
- **Částky:** `-?[0-9]+,[0-9]{2}` (jediný formátovač, kontrola regexem).
- **Časy:** **ISO 8601 s offsetem** `2027-01-07T14:32:05+01:00` (`PragueTime.format`, stejně jako v EET; jednoznačné i při podzimním přechodu, `op` D6, `ke` D-4). Excel je čte jako text.
- Výčty jako text, seznamy kódů oddělené `|`.
- **Verze formátu 1** je v metadatech i v názvu souboru. Nové sloupce jen na konec se zvýšením verze.
- **Název:** `pokladna_<PROD|TEST>_<rok>_e<id>_v1.csv`, průběžný `pokladna_<PROD|TEST>_<od>_<do>_v1.csv`.

### 7.3 Sloupce (verze 1)

| # | Sloupec | Obsah |
|---|---|---|
| 1 | `typ_radku` | `EXPORT`, `CISLO`, `PRECHOD_Z`, `KONCE_RAD`, `POTVRZENI_CASU` |
| 2–7 | `porad_cis`, `rok`, `z`, `poradi`, `stav_cisla`, `ucel` | číslo dokladu (= VS) |
| 8–9 | `pridelen`, `uzavren` | čas |
| 10–13 | `duvod_propadnuti`, `qr_po_restartu`, `zaevidovano_jako`, `qr_puvodni_porad` | propadlé QR a jeho zaevidování po restartu; u nového čísla VS, kterým zákazník platil (`ke` D-3) |
| 14–15 | `rezervace_qr_kc`, `rezervace_celkem_kc` | QR (i propadlé) |
| 16–17 | `typ_trzby`, `dat_trzby` | `dat_trzby` = atribut z uložených Dat; při neshodě s `PragueTime.format(trzba.dat_trzby)` export selže (`NekonzistentniData`, `ke` D-5) |
| 18–20 | `celk_trzba_kc`, `hotove_kc`, `prevod_kc` | |
| 21–23 | `eic_popl`, `id_jednotky`, `id_pokl` | z tržby (šestice párování FS) |
| 24–27 | `stav_eet`, `pok`, `dat_prij`, `prijeti_po_s` | `prijeti_po_s` = `dat_prij − dat_trzby` |
| 28–29 | `odchylka_casu_s`, `pocet_pokusu` | odchylka z prvního zaslání; pokusy bez `LOKALNI_CHYBA` a bez umělého pokusu z obnovy (`43` kap. 2.5) |
| 30–32 | `prvni_pokus_odesl`, `prvni_pokus_vysledek`, `prvni_pokus_blokovan` | doklad včasného prvního pokusu (`ke` Z-3, `04` 6.3): `dat_odesl` a `stav[:kód]` prvního pokusu s `prvni_zaslani = 1`; `blokovan` = 1, když má pokus `pri_blokaci = 1` nebo existuje `PRVNI_POKUS_BLOKOVAN("trzba=<id>;…")`. Umělý pokus doplněný při obnově ze zálohy (`PRERUSENY_POKUS` s `zdroj=OBNOVA;umely=1`, `43` kap. 2.5): `prvni_pokus_odesl` prázdný, `prvni_pokus_vysledek` = `DOPLNENO_OBNOVOU` |
| 33–35 | `prijato_uuid`, `prijato_dat_odesl`, `prijato_transaction_id` | pokus `PRIJATO` |
| 36–37 | `posledni_vysledek`, `varovani_fs` | `ODMITNUTO:6`, `NEDORUCENO:TIMEOUT`; kódy `1\|6`; je-li posledním ukončeným pokusem jen umělý pokus z obnovy (`43` kap. 2.5), `posledni_vysledek` = `DOPLNENO_OBNOVOU` (shodně s `prvni_pokus_vysledek`) |
| 38–39 | `puvodni_porad_cis`, `duvod_bez_vazby` | storno |
| 40 | `polozky` | `název množství × cena = celkem` oddělené ` \| `; v názvu `\` → `\\`, `\|` → `\|` (escapované) |
| 41–46 | `cas_udalosti`, `z_puvodni`, `konec_stare_rady`, `prvni_nove_rady`, `duvod_udalosti`, `neuplne` | řádky událostí; na iPhonu v PRODUKCI je `neuplne` u `PRECHOD_Z` a `KONCE_RAD` vždy 1 (`54` R-Z1) |
| 47 | `info` | `EXPORT`: metadata; `KONCE_RAD`: `rady=…`; `POTVRZENI_CASU`: `duvod=…;platnost=<do>` nebo `platnost=do_mereni` (`ke` D-8) |

- **Metadata** (`EXPORT`, `info`):
  - `format=pokladna-export;verze=1;export=<id>;prostredi=…;rok=…;stav=uplny|neuplny|prubezny`;
  - `vytvoreno=…;trzba_max=…;udalost_max=…`;
  - `neutralizace=apostrof` (`bz` Z-1, `ke` D-6);
  - `odlozene_db=<n>` = počet nevyřešených odložených DB (`16` O14). Při n > 0 UI varuje, že tržby z odložené DB v exportu nejsou (`ke` D-10).
- **Doklad logické řady** (`26` D6):
  - každé číslo roku právě jednou;
  - mezera v `poradi` mimo `PROPADLO` → `NekonzistentniRada` (fail-closed);
  - `PRECHOD_Z` z auditů se `;z=<a>-><b>` (a ≠ b) nebo `prvni;z=-><b>`, s `konec=` a dopočteným `prvni_nove_rady` (nejnižší číslo Z = b s `pridelen` ≥ čas přechodu; prázdné, když vznikne až příští rok).
- **Všechna čtení `udalost` jen `id ≤ udalost_max`** (`op` Z3). Detaily auditu se nikdy nevypisují surově, jen klíče z allowlistu.

### 7.4 Ukázka (výřez; soubor začíná BOM, řádky CRLF)

```
typ_radku;porad_cis;rok;z;poradi;stav_cisla;ucel;…;typ_trzby;dat_trzby;celk_trzba_kc;hotove_kc;prevod_kc;…;stav_eet;pok;…;prvni_pokus_odesl;prvni_pokus_vysledek;prvni_pokus_blokovan;…;info
"EXPORT";;;;;;;…;;;;;;…;;;…;;;;…;"format=pokladna-export;verze=1;export=7;prostredi=PRODUKCE;rok=2027;stav=uplny;vytvoreno=2028-01-05T10:12:00+01:00;trzba_max=5321;udalost_max=880;neutralizace=apostrof;odlozene_db=0"
"CISLO";"2710000001";2027;1;1;"POUZITO";"HOTOVE";…;"PRODEJ";2027-01-02T09:14:03+01:00;450,00;450,00;0,00;…;"POTVRZENA";"987a6be5-…-02";…;2027-01-02T09:14:03+01:00;"PRIJATO";0;…;
"CISLO";"2710000002";2027;1;2;"PROPADLO";"QR";…;;;;;;…;;;…;;;;…;
"PRECHOD_Z";;2027;3;;;;…;;;;;;…;;;…;;;;…;
"CISLO";"2730000001";2027;3;1;"POUZITO";"STORNO";…;"STORNO";2027-03-02T08:05:11+01:00;-24,00;-24,00;0,00;…;"CEKA";;…;2027-03-02T08:05:11+01:00;"NEDORUCENO:TIMEOUT";0;…;
```

### 7.5 Neutralizace (CSV injection; `bz` Z-1)

`CsvPole.Text` v tomto pořadí:

1. osamocené surogáty → U+FFFD (stejný výsledek na Androidu i iOS);
2. `isISOControl` (C0, C1 vč. NEL) a kategorie Zl/Zp (U+2028/2029) → mezera;
3. odstranit celou kategorii `CharCategory.FORMAT` (Cf, jako `ValidaceProdeje.zakazanyZnak`);
4. přeskočit úvodní bílé znaky včetně Zs (NBSP); je-li první další znak `=`, `+`, `-`, `@`, TAB, CR, LF nebo plnošířkový `＝`, `＋`, `－`, `＠`, předřadit `'`;
5. uvozovky a zdvojení `"`.

- Číselná a časová pole vznikají jen ve formátovačích (`Castka`, `Cislo`, `Cas`) s regexem. Záporná částka neutralizaci nepodléhá.
- **Apostrof mění hodnotu** (např. `id_pokl` „-ABC“ → `'-ABC`). Metadata to uvádějí; `verify_export.py` a dokumentace exportu ho při porovnání s DIS+ odstraní.
- Text chyb a varování FS se nevypisuje, jen kódy.

### 7.6 Úplnost, determinismus, otisk, zastaralost

- **Úplný roční export** splňuje podmínky triggeru `export_dat_vznik` (kap. 3.6). `trzba_max` = **globální** `max(trzba.id)` při vzniku (`op` Z1).
- **Postup:**
  1. `zalozRocni(rok)`: zápisová transakce přečte maxima a počty a vloží `export_dat`.
  2. `zapisRocni(id, cil)`: čte po stránkách jen čísla roku, tržby s `id ≤ trzba_max` a události s `id ≤ udalost_max`. Všechny čtené řádky jsou konečné, takže obsah = stav v kroku 1:
     - `POTVRZENA` je konečná a pokusy potvrzených tržeb nevznikají;
     - rozpad platby je neměnný [Q2 A];
     - QRC zaručí, že se vazba QR po restartu později nezmění.
  3. Otisk se doplní při prvním zápisu. Další zápis musí dát týž otisk, jinak `NekonzistentniExport`.
- **`ExportZastaraly`** (odvozený stav; nelze potvrdit, ověřit, mazat podle něj, otisk se neporovná; `bz` Z-2, `ke` Z-4, `op` D5) nastane, když platí kterékoli:
  - (a) po exportu proběhla obnova (`OBNOVA_ZALOHY` s `id > udalost_max`; obnova nepřebírá `odchylka_casu_s`, H10);
  - (b) po exportu se smazal rok (`ROCNI_MAZANI hotovo;…` s `id > udalost_max`; převod N11 mění `duvod_bez_vazby` storen pozdějších let);
  - (c) počty čísel nebo tržeb roku nesedí (nové číslo roku Y po exportu, např. posunuté hodiny).

  UI: „Export je zastaralý, vytvořte nový“.
- **Paměť:** soubor v paměti, jednorázový `Sha256` (`eet`, beze změny). Nad 64 MiB → `PrilisVelky`. Měřit (`MereniExportuTest`).

### 7.7 API a požadavky na `shared`

```kotlin
fun interface CilExportu { fun zapis(bajty: ByteArray, od: Int, delka: Int) }   // implementuje shared; core soubory nepíše
class ExportInfo internal constructor(val id: Long, val rok: Int, val vytvoreno: Long, val potvrzeno: Long?, val overeno: Long?,
    val otisk: String?, val zastaraly: Boolean, val nazevSouboru: String, val pocetTrzeb: Int, val pocetCisel: Int)
class RokEvidence internal constructor(val rok: Int, val pocetCisel: Int, val pocetTrzeb: Int, val nepotvrzene: Int,
    val exporty: List<ExportInfo>, val prekazkyUplnosti: Set<PrekazkaUplnosti>)   // ROK_NEUKONCEN, NEPOTVRZENE_TRZBY, OTEVRENA_REZERVACE, QR_PO_RESTARTU
sealed interface ExportVysledek<out T> { /* Ok, Neexistuje, NeniUplny(prekazky), Zastaraly, NeplatneObdobi, PrilisVelky,
    NekonzistentniExport, NekonzistentniRada(rok, z), NekonzistentniData(trzbaId), ChybaZapisu, JenOvereni, DbNedostupna, Chyba */ }
interface Export {
    suspend fun roky(): ExportVysledek<List<RokEvidence>>
    suspend fun zalozRocni(rok: Int): ExportVysledek<ExportInfo>
    suspend fun zapisRocni(id: Long, cil: CilExportu): ExportVysledek<ExportInfo>
    suspend fun potvrd(id: Long): ExportVysledek<ExportInfo>                     // obsluha: soubor uložen (připomenutí)
    suspend fun overUlozeny(id: Long, bajty: ByteArray): ExportVysledek<ExportInfo>  // zpětně přečtený soubor ze systémového výběru [Q5 A]
    suspend fun zapisRocniNeuplny(rok: Int, cil: CilExportu): ExportVysledek<Unit>
    suspend fun zapisObdobi(od: Long, doExkl: Long, cil: CilExportu): ExportVysledek<Unit>
    suspend fun zapisUzaverky(od: Long?, doExkl: Long?, cil: CilExportu): ExportVysledek<Unit>
}
```

**Požadavky na `shared` / `33` (závazné; `bz` Z-4, D-1, D-2):**

- **Při každém uložení i sdílení** upozornění na osobní údaje (EIČ, u FO často RČ, položky).
- **Uložení** jen systémovým výběrem umístění (Android SAF `ACTION_CREATE_DOCUMENT`, zápis v režimu `"wt"`; iOS `UIDocumentPickerViewController`). Pro `overUlozeny` aplikace soubor zpětně přečte ze stejného URI.
- **Sdílení:**
  - kopie v `cacheDir/export-csv/` (iOS `NSTemporaryDirectory()/export-csv` s `NSFileProtectionComplete`);
  - MIME `text/csv`, `FLAG_GRANT_READ_URI_PERMISSION`;
  - kopie se **nemaže synchronně**, úklid souborů starších 24 h při startu; na iOS po `completionWithItemsHandler`;
  - sdílený export splní jen připomenutí, ne mazání.
- **Text UI:** soubor ve „Stažených“ v telefonu **není** mimo telefon.
- **`res/xml/filekit_file_paths.xml`** (jen `<cache-path name="export-csv" path="export-csv/"/>`) a manifest patří session 7c – požadavek je v kap. 16.
- **Prostředí:** PLAYGROUND exportuje s `prostredi=PLAYGROUND` a `TEST` v názvu. `JEN_OVERENI` nikdy.

---

## 8. Roční mazání (PR D, podle [Q1])

> **Nahrazeno návrhem `48`** (schváleno 22. 12. 2026, `core` implementováno). Rozdíly proti této kapitole: `48` kap. 13.

Podklad pro PR D, opravený podle 2. kola. **V PR A se nic z této kapitoly neimplementuje** [Q1 A]; při [Q1 B] jde do PR A.

### 8.1 Podmínky

Rok Y se smaže **celý**, jen když platí všechny podmínky:

1. Y < `rok(ted)` a Y < rok(čas auditu);
2. **existuje přijetí FS s `dat_prij ≥ 1. 1. Y+1`** (pokus `PRIJATO`, v PRODUKCI s `podpis_overen = 1`; `op` D9), tedy rok skončil i podle FS, ne jen podle hodin;
3. Y je nejstarší rok v `ciselna_rada` a existuje pozdější rok;
4. všechny tržby Y jsou `POTVRZENA`, žádné `REZERVOVANO`, platí QRC(Y);
5. existuje **ověřený** (Q5 A: zpětně přečtený) nezastaralý úplný export Y: `e.trzba_max ≥ max(id tržeb Y)` a počty sedí;
6. smazání nezmění stav fronty (`ke` Z-2, kap. 8.2);
7. obsluha opíše rok a znovu se ověří (PIN, jinak systémový zámek zařízení – vynucuje `shared`, `bz` Z-4).

Nepotvrzené a odmítnuté tržby se nemažou nikdy a drží svůj rok i všechny pozdější (náprava R17/D1).

### 8.2 Algoritmus (jedna zápisová transakce, `NonCancellable`)

```kotlin
suspend fun smaz(navrh: NavrhMazani, opsanyRok: Int, overeni: OvereniObsluhy): MazaniVysledek<SmazanyRok> = transakce {
    if (opsanyRok != navrh.rok) return NeplatnePotvrzeni
    prekazky(navrh.rok).takeIf { it.isNotEmpty() }?.let { return Odmitnuto(it) }      // 8.1 znovu v transakci
    val pred = snimekStavuFronty()            // VyhodnoceniBlokaci, datPrijOvereny, existujePrijato, posledniRelevantni
    val n = trzbaQueries.maxId()              // GLOBÁLNÍ max(trzba.id) (op Z1)
    udalostQueries.zapsatRocniMazani(ted, "rok=${navrh.rok};trzba_max=$n")            // 0) audit PRVNÍ (oprávnění)
    val prevedeno = trzbaQueries.prevestStornaRoku(navrh.rok)                         // 1) N11
    ciselnaRadaQueries.smazatRezervaceRoku(navrh.rok)                                 // 2) + rezervace_polozka
    val t = trzbaQueries.smazatTrzbyRoku(navrh.rok)                                   // 3) + polozka, pokus → varovani, vydana_uctenka
    val c = ciselnaRadaQueries.smazatCislaRoku(navrh.rok)                             // 4)
    ciselnaRadaQueries.smazatRadyRoku(navrh.rok)                                      // 5)
    if (t != navrh.pocetTrzeb || c != navrh.pocetCisel) throw NekonzistenceMazani()   // → rollback, Chyba (op D12)
    if (snimekStavuFronty() != pred) return Rollback(Odmitnuto(setOf(ZMENA_STAVU_FRONTY)))   // ke Z-2
    udalostQueries.zapsatRocniMazani(ted, "hotovo;rok=${navrh.rok};trzeb=$t;cisel=$c")  // 6) konec oprávnění (op D1)
    Interni.Ok(SmazanyRok(navrh.rok, t, c, prevedeno))
}
```

- Mazání se volá ve scope nezávislém na obrazovce, UI během něj vypne prodej.
- Cíl je do 15 s pro 50 000 tržeb na Androidu 12 (`MereniMazaniTest`).
- `PRAGMA secure_delete = FAST` během transakce zvážit v PR D (`bz` D-3; pravidla pragmat `16` 3.5).
- `VACUUM` se nespouští (Z21).

### 8.3 Audit `ROCNI_MAZANI` (vyměnitelný `udalost_rocni_mazani`) a zákaz znovuzaložení roku

Tři tvary detailu:

| Tvar | Smí vzniknout, když | Oprávňuje stráže |
|---|---|---|
| `rok=<Y>;trzba_max=<n>` | `rezim = 'PLNY'`; tvar (`GLOB 'rok=20[2-9][0-9];trzba_max=[0-9]*'`, kanonické n, ASCII); `n = max(trzba.id)`; podmínky 8.1 body 1–5: `Y < rok(cas)`, přijetí s `dat_prij ≥ strftime('%s', (Y+1)\|\|'-01-01') − 3600` (přes index `pokus_prijato`), Y = `min(rok)`, pozdější rok existuje, tržby Y `POTVRZENA` s `id ≤ n`, bez `REZERVOVANO`, QRC(Y), export Y s vyplněným `overeno` (Q5 A; při Q5 B `potvrzeno`), `e.trzba_max ≥ max(id tržeb Y)`, počty sedí, a **nezastaralý**: neexistuje `OBNOVA_ZALOHY` ani `ROCNI_MAZANI` `hotovo;*` s `id > e.udalost_max` | ano |
| `hotovo;rok=<Y>;trzeb=<t>;cisel=<c>` | předchozí záznam (`max(id)`) je `rok=<Y>;…` a rok Y nemá řadu ani čísla | ne (ukončí oprávnění, `op` D1) |
| `obnova;<původní detail>` | jen přehrání historie při obnově: `cas < db_info.vytvoreno`, ASCII, ≤ 80 znaků, rok z detailu nemá v DB řadu ani čísla (`op` Z4, `bz` Z-3) | ne |

`trzba_vazba_nemenna` beze změny: parsuje `rok=…;trzba_max=n` a s globálním `n` převede i storno vzniklé po exportu (`op` Z1).

```sql
-- ke Z-1: po smazání roku se jeho řada nesmí znovu založit (jinak by vzniklo stejné číslo). Nevyměnitelný.
CREATE TRIGGER rada_smazany_rok BEFORE INSERT ON ciselna_rada
WHEN EXISTS (SELECT 1 FROM udalost WHERE typ = 'ROCNI_MAZANI'
             AND instr(detail, 'hotovo;rok=' || new.rok || ';') > 0)
BEGIN SELECT RAISE(ABORT, 'rok byl smazan'); END;
```

V kontrole hodin (`rada/`, PR D) se smazaný rok přidá k potvrzenému roku R jako **nepotvrditelný** důvod (`ke` Z-1).

### 8.4 Stráže mazání (nahradí nepodmíněné D1; nevyměnitelné)

Společný predikát **A(Y)** nad posledním záznamem `udalost`:

- typ `ROCNI_MAZANI`;
- `detail GLOB 'rok=20[2-9][0-9];trzba_max=[0-9]*'` a `substr(detail, 20) NOT GLOB '*[^0-9]*'` (`op` Z5: tvar, ne jen pozice);
- Y = rok z detailu = `(SELECT min(rok) FROM ciselna_rada)`;
- `EXISTS export_dat e` s `e.rok = Y` a vyplněným `overeno` (Q5).

| Stráž | Podmínka povolení |
|---|---|
| `trzba_nemazat` | A(rok čísla tržby) ∧ `old.stav_eet = 'POTVRZENA'` ∧ `old.id ≤ n` ∧ `e.trzba_max ≥ old.id` ∧ (`old.puvodni_trzba_id IS NULL` ∨ RR `puvodni_porad_cis` = RR `porad_cis`) |
| `rezervace_qr_nemazat` | A(rok čísla) ∧ číslo není `REZERVOVANO` |
| `cislo_nemazat` | A(`old.rok`) ∧ `old.stav IS NOT 'REZERVOVANO'` ∧ `rowid` < `max(rowid)` (žádné znovupoužití `rowid`, snímek `idC`) |
| `rada_nemazat` | A(`old.rok`) ∧ existuje pozdější rok |

- Stráže **neověřují počty** čísel a tržeb. Ty ověřuje audit (tvar `rok=…`) a kontrolní počty v transakci (`bz` D-4).
- Každou stráž testovat i s `DROP TRIGGER udalost_rocni_mazani` (`op` D13).

### 8.5 Invarianty

| Invariant | Zajištění |
|---|---|
| id se znovu nepoužije | `AUTOINCREMENT`; obnova přenese `sqlite_sequence` (Z3) |
| `rowid` čísel se znovu nepoužije | stráž `max(rowid)`, Z21, obnova s explicitním `rowid` |
| `count(cislo_dokladu) = posledni` | maže se celá řada |
| logická řada smazaného roku doložitelná | jen ověřený úplný export (`26` D6) |
| FS má vše, co se maže | jen `POTVRZENA` + přijetí FS po roce |
| smazaný rok nevznikne znovu | `rada_smazany_rok`, kontrola hodin |
| stav fronty se nezmění | snímek před a po (`ke` Z-2) |
| storno nepřečerpá prodej | **jen do smazání.** Po něm zůstává limit převedených storen (`trzba_bez_vazby`), ale nové storno bez vazby k prodeji smazaného roku je omezené jen měkce v UI (`op` D10) |

### 8.6 Ostatní

- **Zůstává:** `udalost` celá [Q6 A]; `export_dat` s otiskem; `uzaverka`; stavy řady v trezoru.
- **UI a `PRIVACY.md`:** nikdy „smazáno z telefonu“. Data zůstávají ve volných stránkách, WAL, snímcích `pred-migraci-*` / `pred-obnovou-*` a v odložených DB (`bz` D-3).
- **Varování před mazáním** (`ke` D-9): ZoET uchování neupravuje (`04` kap. 3.8). Prokazatelnost řady (PP str. 9–10) a daňové lhůty jsou na poplatníkovi a po smazání je jediným dokladem soubor exportu.

```kotlin
class NavrhMazani internal constructor(val rok: Int, internal val exportId: Long, val export: ExportInfo,
    val pocetTrzeb: Int, val pocetCisel: Int, val prevedeStoren: Int)
/** Vzniká v shared po PIN / systémovém ověření; core ho jen vyžaduje (nemůže ověřit). */
class OvereniObsluhy(val cas: Long)
enum class PrekazkaMazani { ROK_NEUKONCEN, BEZ_PRIJETI_PO_ROCE, NEJDE_O_NEJSTARSI_ROK, CHYBI_POZDEJSI_ROK, NEPOTVRZENE_TRZBY,
    OTEVRENA_REZERVACE, QR_PO_RESTARTU, BEZ_OVERENEHO_EXPORTU, EXPORT_ZASTARALY, STORNO_K_POZDEJSIMU_PRODEJI,
    POSLEDNI_CISLO_DB, ZMENA_STAVU_FRONTY }
interface RocniMazani {
    suspend fun navrh(rok: Int): MazaniVysledek<NavrhMazani>
    suspend fun smaz(navrh: NavrhMazani, opsanyRok: Int, overeni: OvereniObsluhy): MazaniVysledek<SmazanyRok>
}
```

---

## 9. Roční připomenutí (PR C)

- Trvalé odvozené upozornění `RocniExport(rok, nepotvrzene)`. Platí jen v PRODUKCI, pro rok Y < `rok(ted)` s čísly v DB, když k Y není potvrzený (`potvrzeno` nebo `overeno`) nezastaralý úplný export.
- Rok s nepotvrzenými tržbami: text „úplný export zatím nejde (N tržeb bez potvrzení FS)“ a nabídka neúplného exportu.
- Odložení o 14 dní (`nastaveni` `pripominka_exportu.<rok>`) [D].

---

## 10. Rozhraní `vydana_uctenka` – dohoda s `34` (`7d33a14`)

**Přijato:** tvar a port `34` kap. 9.2 (DDL kap. 3.4), limity prodejce `34` kap. 3.2 s IBAN CHECK podle P6 (kap. 3.4a). `35` dodá:

```kotlin
// core/vydani/EvidenceUctenekDb.kt – jediné místo vydanaUctenkaQueries.vlozit (Z20)
internal class EvidenceUctenekDb(private val zapis: ZapisDb, private val brana: BranaDb, private val hodiny: Hodiny) : EvidenceUctenek
// core/commonTest: class EvidenceUctenekDbTest : EvidenceUctenekKontrakt() – implementuje abstraktní fixture nad TestDb
```

| # | Téma | Stav dohody |
|---|---|---|
| P1 | kaskáda × roční mazání | v souladu; kaskádu nad DB kryje `RocniMazaniTest` (`35`, PR D), kontrakt jen nad fake |
| P2 | náprava D1 × mazání | požadavek na PR nápravy: nahrazená tržba s `POTVRZENA` posledním článkem = vyřízená, převod vazby jako N11, úprava auditu a stráží (kap. 8) |
| P3 | `kanal` v CHECK | přijato |
| P4 | zápis před výstupem (nepovedený tisk → další „KOPIE“) | předloží autorovi session `34` |
| P5 | NUL v popisu | v DDL |
| P6 | IBAN CHECK | dohodnuto, PR A |
| P7 | > 9999 vydání | `VysledekUctenky.LimitVydani` (`34`) |
| P8 | počet vydání v CSV | ne v úplném ročním exportu (determinismus); v průběžném nepovinně |
| P9 | záloha | vydání po tržbách v pořadí `trzba_id`, `poradi` |
| P10 | kontrakt nad DB | abstraktní fixture `34`: tržby s položkami / bez položek / storno / kombinovaná-QR; prodejce nastaven i ne; volitelně QR po restartu; náprava vypnuta `podporujeNapravu = false`. `35` fixture poskytne nad DB |
| P11 | pořadí PR | A (`35`) → port, fake a kontrakt (`34`) → B (`35`) |
| P12 | `uctenka.eic` | zrušeno, EIČ se netiskne nikdy (`51` UV0) |

---

## 11. Požadavky pro zálohu a obnovu (návrh fáze 4, s PR D)

| # | Požadavek |
|---|---|
| Z1 | **Nové tabulky:** `predvolba`, `vydana_uctenka`, `uzaverka`, `export_dat` a `nastaveni` do zálohy. Přehrání: předvolby před položkami; vydání po tržbách (`trzba_id`, `poradi`); uzávěrky v pořadí `id`; exporty na konci |
| Z2 | **`export_dat` ze zálohy jen jako historie:** INSERT, pak `doplnitOtisk`; `potvrzeno` ani `overeno` se nepřenáší. Po `OBNOVA_ZALOHY` jsou všechny exporty zastaralé (kap. 7.6), mazání vyžaduje nový ověřený export |
| Z3 | **Id a `rowid`:** explicitní `id` u tabulek s `AUTOINCREMENT`, `sqlite_sequence` = max(záloha, max id); `cislo_dokladu` s explicitním `rowid` (snímek `idC`) |
| Z4 | Potvrzení času starší než poslední `OBNOVA_ZALOHY` kontrola hodin nebere |
| Z5 | H10: `odchylka_casu_s` se nepřebírá; `podpis_overen` se přenáší |
| Z6 | Alias certifikátu vynucuje `certifikat_alias_presny` (PR A); obnova navíc znovu parsuje DER, N-4 a shodu otisku |
| Z7 | `OBNOVA_ZALOHY` v `db_info_instalace_audit` vázat na **hodnotu** (detail `…;instalace=<nová>` = `new.instalace`, `bz` D-6), ne na hodiny. Rozhodne se a zpřísní v návrhu obnovy |
| Z8 | `popis_sortimentu` a údaje prodejce ze zálohy: CHECK + validace API; IBAN přes `Iban.parsuj` a potvrzení účtu po obnově (`34`) |
| Z9 | Uzávěrky ze zálohy (`bz` D-7): když rozsah obsahuje všechna id (`count = trzba_do − trzba_po`), přepočítat součty a nesoulad odmítnout; jinak (smazaný rok) označit v UI „neověřitelná“ |
| Z10 | `JEN_OVERENI` se nezálohuje ani neexportuje; manifest nese `rezim` |
| Z11 | Záloha neobsahuje soubory exportu ani kopie ze sdílení |
| Z12 | Snímek `VACUUM INTO` použitý k obnově: platí Z3, Z4 |
| Z13 | **Historické `ROCNI_MAZANI`** se přehrají ve tvaru `obnova;<detail>` (kap. 8.3), včetně `hotovo` (`rada_smazany_rok` hledá `hotovo;rok=Y;` kdekoli v detailu); `export_dat` smazaných let projde větví „rok bez čísel“; export s nesedícími počty se vynechá s auditem. Rozhodnout spolu s PR D (`op` Z4, `bz` Z-3) |

---

## 12. Testovací strategie

**Kritické = `tester` opus.**

| Sada | PR | Obsah | Kritické |
|---|---|---|---|
| `ExportDatSchemaTest` | A | vznik jen v `PLNY`, bez otisku; maxima nad DB; rok neskončil; počty; `REZERVOVANO`; nepotvrzená tržba; QRC: způsobilá nevyřízená QR blokuje, zaplacení bez způsobilosti (bez `restart=1`, jiné id + 1) **neblokuje** (`op` Z2); přechody otisk → potvrzení/ověření; neměnnost; `SET rowid`; nemazat | ano |
| `UzaverkaSchemaTest` | A | navázání, horní mez, `JEN_OVERENI`, CHECKy, neměnnost, nemazat | ne |
| `PlatbaNemennaTest` | A | `trzba_platba_oprava` vždy `RAISE` (i `UPDATE OR REPLACE`) | ne |
| `VydanaUctenkaSchemaTest` | A | pořadí, popis, NUL, `UPDATE`, `DELETE` mimo kaskádu | ne |
| Schéma | A | zlatý seznam, `Schema1DbJvmTest`, `VycetCheckTest` (`KanalUctenky`), `ZadneReplaceTest`, `KonfiguraceSchemaTest`, `CertifikatSchemaTest`, `PredvolbaSchemaTest`, samotest Z15c/Z21 | ano |
| `EvidenceUctenekDbTest` | B | kontrakt `34` nad DB (P10) | ne |
| `PredvolbyTest` | B | CRUD, archivace, FK, QR zachová `predvolba_id` | ne |
| `UzaverkaTest` | C | součty proti nezávislému výpočtu, kombinovaná, storna, vratka bez vazby, `Neaktualni`, `OtevrenaRezervace`, 24/48 h | ano |
| `ExportRadaTest` | C | každé číslo jednou, `rowid` řazení, události podle času a roku, `PRECHOD_Z` s prázdným `prvni_nove_rady`, `KONCE_RAD`, `POTVRZENI_CASU`, první pokus (normální, `pri_blokaci`, `PRVNI_POKUS_BLOKOVAN`), `qr_puvodni_porad`, `NekonzistentniRada`, `NekonzistentniData` (`dat_trzby` ≠ Data) | ano |
| `ExportDeterminismusTest` | C | týž otisk po nových tržbách, pokusech a vydáních; **vazba QR po exportu** nemění obsah (`op` Z3); zastaralost po `OBNOVA_ZALOHY`, po `hotovo` a po novém čísle roku (`op` D5, `bz` Z-2); golden soubor v1 | ano |
| `CsvTest` | C | pořadí neutralizace (Cf/ZWSP před `=`, NBSP, C1, NEL, U+2028, plnošířkové, osamocené surogáty), property test, escapování `\|`, **čas při přechodu na zimní čas** (dva různé offsety), referenční parser | ano |
| `RocniMazaniTest` | D | celý tok; **storno po exportu** převedeno (`op` Z1); kaskáda vydání (P1); rollback v každém kroku; vzestupně; ostatní roky beze změny (SHA-256); oprávnění **po commitu** neplatí (`op` D1); `rada_smazany_rok` (`ke` Z-1); **změna stavu fronty** → `ZMENA_STAVU_FRONTY` (`ke` Z-2); bez přijetí po roce (`op` D9); zastaralý a neověřený export; nesoulad opsaného roku | ano |
| `RocniMazaniSchemaTest` | D | každá podmínka `udalost_rocni_mazani`, tvary `hotovo` a `obnova`; každá stráž s `DROP TRIGGER udalost_rocni_mazani` (`op` D13); `rok=2027;trzba_max=5;x` odmítnuto (`op` Z5); `PROPADLO` po exportu (`bz` D-4) | ano |
| Obnova | návrh obnovy | přehrání `ROCNI_MAZANI` a exportů smazaných let (Z13) | ano |
| Měření | C, D | `MereniExportuTest`, `MereniMazaniTest` (50 000 / 5 let; JVM, iOS, Android 12) | – |
| Ruční | C | Excel (Windows, macOS), LibreOffice, Numbers | – |

`tools/export-verify/verify_export.py` (stdlib, `.venv`) kontroluje BOM, hlavičku, úplnost řady, formát částek a časů a neutralizaci **stejným algoritmem** jako kap. 7.5.

---

## 13. Model hrozeb

| # | Hrozba | Opatření | Zbytkové riziko |
|---|---|---|---|
| H1 | CSV injection | pipeline kap. 7.5, typová pole, property test, `verify_export.py` | nový vektor mimo sadu |
| H2 | Únik osobních údajů exportem | bez IBAN, adresy, prodejce, `data_xml`, textů FS, surového auditu, `instalace`; UUID a `transaction_id` přijatého pokusu jsou nutné pro doklad prvního pokusu (`ke` Z-3) a nejsou osobní; upozornění při každém uložení a sdílení; `PRIVACY.md` | sdílení dál |
| H3 | Chyba kódu smaže neexportované či nepotvrzené tržby | audit ověřený proti ověřenému exportu, stráže s A(Y), kontrolní počty, snímek fronty, `hotovo` | – |
| H4 | Insider skrývá prodeje | mazat lze jen to, co FS má a co je ve zpětně ověřeném souboru | smazání souboru mimo aplikaci |
| H5 | Podvržená záloha povolí mazání | Z2 (bez potvrzení a ověření, zastaralost) | – |
| H6 | Úprava souboru po vývozu | otisk v `export_dat` (i po smazání). **Po obnově je otisk jen tak důvěryhodný jako záloha** (`bz` D-8) | bez podpisu jen integrita |
| H7 | Znovupoužití `rowid`/id | stráž `max(rowid)`, Z21, Z3 | – |
| H8 | Zpětná změna uzávěrky či platby | neměnná uzávěrka, rozpad platby neměnný [Q2 A] | – |
| H9 | Škodlivé texty a IBAN ze zálohy | Z8 | – |
| H10 | Obří export | stránkování, 64 MiB | – |
| H11 | Záměna PG a produkce | metadata, `TEST` v názvu | – |
| H12 | Mazání při posunutých hodinách | přijetí FS po roce (`op` D9), pozdější rok v DB, `rada_smazany_rok` | – |
| H13 | Nevratné mazání omylem či cizí osobou | opsaný rok, opětovné ověření obsluhy, zpětně ověřený soubor | zařízení bez zámku |
| H14 | Smazaná data zůstanou v zařízení | UI nepíše „smazáno z telefonu“; `secure_delete` zvážit | snímky a odložené DB |

---

## 14. Rozhodnutí [D]

- `certifikat_alias_presny` už v PR A (shoda `op` a `bz`); `db_info_instalace_audit` až s obnovou.
- `export_dat` jen pro úplné roční exporty; neúplné a průběžné bez záznamu.
- Časy v CSV ISO s offsetem; řádky podle `rowid`; události podle času; `|` a `\` escapované.
- Uzávěrka: prázdná povolená, bez PINu, propadlá čísla podle `uzavren`, počáteční hotovost = konečná z předchozí, 24/48 h ve snímku.
- Spropitné a zaokrouhlení se v uzávěrce neukládají.
- Počet vydání v úplném exportu ne.
- Mazání v jedné transakci (dávky jen po měření); bez snímku DB před mazáním.
- Limit 200 aktivních předvoleb; index `polozka.predvolba_id` ne.
- Připomenutí odložitelné o 14 dní, jen PRODUKCE.
- Bez změny `eet`.

---

## 15. Otázky pro autora (finální)

**Rozhodnuto autorem 15. 12. 2026: Q1–Q7 vše (A).** Roční mazání se odkládá do PR D se zálohou a obnovou; teď export CSV a roční připomenutí. Rozpad platby neměnný, uzávěrka neměnný snímek (směnová podle `trzba.id`), jeden CSV, podkladem budoucího mazání zpětně ověřený soubor (otisk), `udalost` se nemaže, použitá předvolba se jen archivuje.

**Známé omezení (N11 × otisk exportu, `ke` Z-4, `bz` Z-2b):** místo stabilního odvození vazby storna platí stav `ExportZastaraly` – po smazání roku se pozdější roky musí exportovat znovu (kap. 7.6, týká se až PR D).

| # | Otázka | Varianty |
|---|---|---|
| **Q1** | **Kdy zavést ruční roční mazání tržeb?** Mazání je nevratné a jeho zabezpečení závisí na návrhu zálohy a obnovy (přehrání historie mazání, zastarání exportu, stav fronty). | **(A) (doporučeno)** Odložit do samostatného PR spolu se zálohou a obnovou (stále fáze 4, před zmrazením schématu v1); teď jen export a připomenutí, kap. 8 je hotový podklad · (B) Zavést hned ve schémovém PR v plném rozsahu kap. 8 (+2 triggery, 4 změněné stráže, kontrola fronty) · (C) Ve v1 vůbec ne; vrátit se po prvním roce provozu (po zmrazení bude potřeba výměna dnes nevyměnitelných stráží – nové rozhodnutí) |
| **Q2** | **Smí obsluha zpětně opravit způsob platby (hotově ↔ QR) a co uzamyká uzávěrka?** Storno a odesílání do EET uzávěrka nikdy neblokuje. | **(A) (doporučeno)** Zatím ne: rozpad platby je neměnný (vyměnitelným triggerem); oprava s auditem, zámkem uzávěrkou a ročním exportem přijde se samostatnou službou opravy; uzávěrka je jen neměnný snímek · (B) Oprava hned: jen s auditem, jen před uzávěrkou a ročním exportem · (C) Oprava kdykoli s auditem, bez zámku; UI ukáže „změněno po uzávěrce“ |
| **Q3** | **Jaký rozsah má denní uzávěrka?** | **(A) (doporučeno)** Směnová: od poslední uzávěrky do teď podle pořadí tržeb, bez mezer a překryvů nezávisle na hodinách; denní přehled zvlášť bez zápisu · (B) Kalendářní den podle času tržby |
| **Q4** | **V jakém tvaru exportovat tržby a doklad logické řady čísel?** | **(A) (doporučeno)** Jeden CSV soubor, řádek na každé číslo dokladu chronologicky + řádky přechodů čísla zařízení, konců řad a potvrzení času · (B) ZIP s více CSV (tržby, položky, řada, události) · (C) Dva samostatné CSV (tržby, řada) |
| **Q5** | **Co musí platit o exportu, než půjde rok smazat?** (Recenzenti se liší: oponent stačí potvrzení, bezpecak chce zpětné ověření.) | **(A) (doporučeno)** Soubor uložený systémovým výběrem umístění aplikace zpětně přečte a otisk sedí; sdílený export jen vypne připomenutí · (B) Stačí výslovné potvrzení obsluhy po uložení nebo sdílení + otisk v DB |
| **Q6** | **Mazat při ročním mazání i auditní záznamy (`udalost`)?** Původní návrh `16` 4.4 počítal s výjimkou. | **(A) (doporučeno)** Nikdy: audit je malý, bez osobních údajů a stráže z něj čtou historii (řez certifikátu, klon, QR po restartu, smazané roky) · (B) Mazat vybrané typy svázané se smazaným rokem |
| **Q7** | **Co se stane s předvolbou, která už byla použita v prodejích, když ji obsluha odebere?** | **(A) (doporučeno)** Jen archivace (skryje se z prodeje, lze obnovit); mazání zakáže DB · (B) Nepoužitou smazat, použitou archivovat |

Otázky k účtence (U2, U3, P4) klade session `34`.

---

## 16. Dopady na ostatní dokumenty (po schválení)

| Soubor | Změna |
|---|---|
| `16` kap. 4.1, 4.4 | 4.4 → odkaz na `35` kap. 3 a 8; nová `export_dat`; výjimka v `udalost_append_only_d` se nezavádí [Q6 A] |
| `16` kap. 3.2, 4.3, 4.5, 8 | CHECKy prodejce, labely kap. 3.9, evidence + `vydana_uctenka`, `uzaverka`, `export_dat`; vyměnitelnost kap. 3.8; komentář `trzba_data_nemenna` |
| `16` kap. 9, 11, 13, 15 | testy, hrozby; O1 uzavírá `34` U2; O16 validace `ROCNI_MAZANI` → PR D; dotaz 3 = export řady |
| `12` fáze 4 | PR A–D; řádek „Snímek `idC`…“ → kap. 8.5, 11 Z3, Z4, Z21; mazání s obnovou [Q1 A] |
| `00` | řádek `35` |
| `06` kap. 5.6, 10, 12.1 | uzávěrka, CSV, `VydanaUctenka` (`34`), `ExportDat` |
| `13` bod 23 | celý rok, vzestupně, s přijetím FS po roce a zpětně ověřeným exportem |
| `17` kap. 7 a nový řádek | mazání (N11, storno k pozdějšímu prodeji); **uchování: ZoET neupravuje (`04` kap. 3.8), řada prokazatelná (PP str. 9–10)** (`ke` D-9) |
| `25` kap. 7 | „`rezervace_qr` se nemaže“ → maže se jen s ročním mazáním roku (PR D) (`ke` D-9) |
| `26` D6 | export: `CISLO`, `PRECHOD_Z`, `KONCE_RAD`, chronologické řazení |
| `29` kap. 11 | export `odchylka_casu_s`, `prijeti_po_s`, `POTVRZENI_CASU` |
| `31` kap. 14 | `certifikat_alias_presny` (PR A) |
| `34` | dohoda P1–P12 (kap. 10) |
| `30`, `11` | sady kap. 12, `tools/export-verify`, Z15c, Z20, Z21, výjimky Z12/Z12b, měření |
| **session 7c** (`res/xml`, manifest) | `filekit_file_paths.xml`: jen `<cache-path name="export-csv" path="export-csv/"/>` pro kopii exportu; FileProvider bez dalších cest (`bz` D-1) |
| `PRIVACY.md` | CSV obsahuje EIČ (u FO často RČ), položky, stavy EET a identifikátory zpráv; uložení jen systémovým výběrem nebo sdílením; po ročním mazání data mohou zůstat ve volných stránkách a snímcích |

---

## 17. PR, commity, agenti

| PR | Obsah | Agenti | Podmínka |
|---|---|---|---|
| **A `feat/core-schema-v1-faze4`** | kap. 3 (DDL, `1.db`, fixture, zlatý seznam, `kontrola-sql-povoleno.txt`, Z15c, Z21 + samotest), schémové testy | `koder` opus, `tester` opus; `oponent`, `bezpecak`, `kontrolor-eet` | před PR 7 (méně změn konstanty otisku) |
| B `feat/core-predvolby-vydani` | kap. 4, 5, 10; Z20 část | `koder`/`tester` sonnet; `oponent`, `bezpecak` | po A a po PR `34` (port, fake, kontrakt) |
| C `feat/core-uzaverka-export` | kap. 6, 7, 9; Z20 část; `tools/export-verify` | `koder` opus (export řady), `tester` opus; `oponent`, `bezpecak`, `kontrolor-eet` | po A; měření na Androidu 12 |
| D (s návrhem zálohy a obnovy) | kap. 8, 11 | `koder`/`tester` opus; všichni tři recenzenti | [Q1 A]; před zmrazením v1 |

---

## Odkazy

- `CLAUDE.md`; `13` body 23, 24; `16`; `25`; `26` D1, D5, D6; `28`; `29` kap. 11; `31` kap. 14; `34` kap. 3.2, 9.2; `04` kap. 3.8, 6.3; `06`.
- Kód: `core/…/db/{Trzba,Polozka,CiselnaRada,Udalost,Certifikat,DbInfo,Konfigurace}.sq`; `core/…/fronta/{AuditFronty,EetFronta,VyhodnoceniBlokaci}.kt`; `core/…/zarizeni/DetekceZarizeni.kt`; `core/…/prodej/ValidaceProdeje.kt`; `core/…/db/BranaDb.kt`; `eet/…/certifikat/AliasKlice.kt`; `eet/…/format/PragueTime.kt`; `tools/ci/kontrola-sql-povoleno.txt`.
- OWASP: CSV Injection.
