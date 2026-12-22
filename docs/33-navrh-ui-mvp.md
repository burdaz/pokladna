# 33 – Návrh: UI MVP (první obrazovky, fáze 4)

**Verze 2.1, 15. 12. 2026 – schváleno autorem** (v1 `designer`; v2 po review `oponent` a `kontrolor-eet`, rozhodnutí řídicí session a rozhraní z `32` kap. 8a; v2.1 rozhodnutí autora, kap. 10). Modul `shared` (Compose MP). Cíl: co nejdřív **prodej hotově na Motorole** proti skutečnému `core` (playground); iOS se jen kompiluje.

**Vazby:** `06` kap. 3, 5, 7, 11 · `12` fáze 4 · `25` kap. 2, 4, 5, 17 · `26` D1, D2 · `28` kap. 2, 5, 8 · `29` kap. 3, 4, 11 · `27` · `31` kap. 5–7 · `32` kap. 2, 7.1, 8, 8a (větev `feat/shared-pozadi`).

**Označení:** **[Q n]** otázka pro autora (kap. 10) · **[REQ n]** požadavek na jinou oblast (kap. 11) · **TODO-F** dočasné rozhraní v `shared` s TODO.

---

## 0. Rozsah a zásady

**Rozhodnutí řídicí session:** název aplikace **„Stánková pokladna“** (`app_name`, titulky; nikdy s „EET“; ID beze změny). EET 2.0 nemá FIK ani BKP/PKP, potvrzením je **POK**; UI píše „potvrzeno FS (POK)“, „čeká ve frontě“, „odmítnuto“.

**PR 4c-1 (tento návrh):**
- pruh „TEST – PLAYGROUND“, `Start`, navigace;
- onboarding **jen PLAYGROUND**: odpovědnost → certifikát (lze přeskočit) → údaje;
- prodej hotově **jen v celých Kč** (bez `Doplnek`, bez haléřů), předvolby TODO-F, jednoduché „Přijato → Vrátit“ (jen odečtení, zobrazení);
- `ProdejRelace`, potvrzení se `stavTrzby`, chip fronty, minimální Stav EET;
- karta `blokujeProdej` a pruhy času, blokace fronty, upozornění z `core`;
- název aplikace a ikona.

**Další PR** (stručně, kap. 12): produkční onboarding (volba Z, „používali jste dříve“, `Chybi`, klon), PIN a potvrzení 2a, krok „Kontrola nastavení“, krok účet pro QR, haléře a zaokrouhlení, Nastavení s `upravPokladnu`, QR, účtenka, historie.

| Zásada (`06` kap. 3) | Důsledek |
|---|---|
| prodej na 2–3 ťuknutí | částka → **Hotově** → (Přijato) → potvrdit; předvolba = 1 ťuk |
| UI nečeká na EET | `prodejHotove` vrací po commitu; EET se jen **pozoruje** (`stavTrzby`) |
| fronta viditelná a nenápadná | jeden chip v liště; barva jen při potřebě zásahu |
| slunce, jedna ruka | text ≥ 7:1 (`KontrastTest`), tlačítka ≥ 56 dp, hlavní akce 64 dp dole vpravo |

---

## 1. Obrazovky a tok

### 1.1 Navigační graf (`@Serializable` trasy v `ui/navigation/Trasy.kt`)

```
PokladnaApp
 ├─ StavStartu.Zablokovano ──► ChybaProstredi            (beze změny)
 └─ StavStartu.Povoleno ──► PlaygroundPruh (jen jeLadici) + PokladnaNavHost
        Start ──┬──► Onboarding(krok)   PG: pokladna == null
                ├──► Blokace(duvod)     evidence neběží / produkce zatím nedostupná
                └──► Prodej
        Prodej ──► Potvrzeni(trzbaId) ──► Prodej
        Prodej ──► StavEet ──► Onboarding(CERTIFIKAT)
        Prodej ──► Nastaveni ──► Diagnostika (jen jeLadici; v release trasa neexistuje, R22)
```

`Domu` nahradí `Start`; „Diagnostika“ přejde do `Nastaveni` (jen `jeLadici`); `DomuViewModelTest` → `NastaveniViewModelTest`. Z `Prodej` zpět = zavřít aplikaci; `Potvrzeni` jen **Nový prodej**.

### 1.2 Start (`StartViewModel` nad `RelacePokladny.stav`)

| `StavRelace` | Krok |
|---|---|
| `Neotevreno`, PLAYGROUND | skeleton „Načítám…“ (relace otevře DB při prvním ON_START, `32` kap. 8.1) |
| `Neotevreno`, PRODUKCE | karta „Ostrý provoz zatím není v této verzi dostupný“ (fail-closed; produkční onboarding = další PR) |
| `Otevira` | skeleton |
| `Otevreno(core)` + `pokladna()` = `Ok(null)` | `Onboarding(ODPOVEDNOST)` |
| `Otevreno` + pokladna + (PG) | `Prodej` |
| `Otevreno` + `pokladna()` = `DbNedostupna`/`Chyba` | `Blokace(DB)` – chyba čtení ≠ prázdná DB |
| `Chyba(vysledek)` | `Blokace` dle kap. 2.1 |

Resume onboardingu se odvozuje ze stavu `core` (existuje pokladna? aktivní certifikát?), ne z příznaku v UI.

---

## 2. Stavy a blokace

Princip: **UI nerozhoduje o doméně.** `core` je autorita; UI předem ukáže, co `core` zveřejňuje ve `StateFlow`, a správně zobrazí **každou** větev výsledku.

### 2.1 Evidence neběží (`StavRelace.Chyba(OtevreniVysledek)`)

| `OtevreniVysledek` | UI | Akce |
|---|---|---|
| `NedostupnaDoOdemceni` (iOS) | „Odemkněte telefon a otevřete aplikaci znovu“ | – |
| `Poskozena(odlozenySoubor, odlozeniDokonceno)` | červeně: „Databáze se poškodila a byla odložena. Neodeslané tržby mohou být v odložené kopii.“ | Sdílet log; **Pokračovat** (další `otevri` dokončí odložení a založí novou DB, [REQ 11]) |
| `ChybaIo(kod, cekaPriznak)` | „Úložiště nedostupné (kód N)“ | Zkusit znovu ([REQ 11]); `cekaPriznak`: jen text |
| `NovejsiSchema`, `MigraceSelhala` | „Data jsou novější / migrace selhala. Neodinstalovávejte aplikaci.“ | Sdílet log |
| `NesouladProstredi`, `NesouladRezimu`, `NevhodnaPlatforma`, `NeocekavanaChyba`, `Chybi` | obecná chyba s kódem (jen typ, bez cest) | Sdílet log |

### 2.2 Připravenost prodeje (`PripravenostProdeje`, čistá funkce; první shoda shora rozhoduje)

Vstupy: `zdravi`, `rozhodnutiZarizeni`, `upozorneni`, `cas`, `fronta.stav`, `pokladna()`. Nic nevolá, jen třídí.

| # | Stav `core` | UI | Hotově |
|---|---|---|---|
| 1 | `zdravi` ≠ `OK` | červená karta „Databáze není dostupná, prodej zastaven“ + Sdílet log | zakázáno |
| 2 | `rozhodnutiZarizeni` ≠ `null` | karta „Zařízení čeká na rozhodnutí“ (dialog klonu = další PR) | zakázáno |
| 3 | `TrezorNedostupny(blokuje)` / `ZnackaNezapsana(blokuje)` | karta „Úložiště klíčů nedostupné, prodej čeká“ | zakázáno |
| 4 | `pokladna()` = `Ok(null)` | onboarding | – |
| 5 | `cas.blokujeProdej` | červená karta (kap. 2.3) | zakázáno |
| 6 | `blokace` = `PROSTREDI_NEPOVOLENO` | karta dle kap. 2.5 | **zakázáno** (výchozí návrh, [Q 2]) |
| 7 | ostatní blokace, `odmitnute > 0`, `po24h > 0`, `opakovana8 > 0` | pruh dle kap. 2.5 | povoleno |
| 8 | `cas`: `VAROVANI`, `KRITICKE ∧ ¬zivy`, `KRITICKE ∧ potvrzeno` | pruh dle kap. 2.3 | povoleno |
| 9 | upozornění z kap. 2.7 | karty/pruhy | povoleno |
| 10 | vše v pořádku | „Zadejte částku“ | povoleno |

Při návratu do popředí UI volá `core.prepocitejCas()`.

### 2.3 `StavCasu`

| Stav | Pruh / karta | Prodej |
|---|---|---|
| `pasmo = NEOVERENO` | nic; ve Stavu EET „Čas zatím neověřen“ | povolen (pravidla 1–6 hlídá `core`) |
| `OK` | nic | povolen |
| `VAROVANI` (2–10 min) | žlutý pruh „Hodiny telefonu se liší od času FS o ~N min“ + Nastavení času | povolen |
| **`KRITICKE ∧ ¬zivy`** (jen poslední měření; **stav celého debugu i produkce do PR 7**, kdy je `monotonicVcetneSpanku = false`) | červený pruh „Při posledním odeslání se hodiny lišily o ~N min“ + Nastavení času | **povolen** (blokace 2a vyžaduje živou kotvu) |
| `KRITICKE ∧ blokujeProdej` | červená karta místo číselníku | **zakázán** i QR (`29` kap. 4.3) |
| `KRITICKE ∧ potvrzeno` | červený pruh „Odchylka potvrzena obsluhou (platí nejvýš 24 h)“ | povolen |

- `zivy = false` **≠** `NEOVERENO`; pásmo se zobrazuje i bez živé kotvy.
- **Nápověda** `NapovedaCasu.z(odchylkaS, nejistotaS)` (`29` kap. 11): „celé hodiny“ (±1 h, ±12 h AM/PM; příklad ~60 min), od 23 h „zkontrolujte datum“. Vede vždy k automatickému času, **nikdy** k opsání času FS. `StavCasu.monoNespolehlive` ([REQ 10], 7a) doplní větu o spánku telefonu.
- **Pravidlo 2a a PIN** (`blokujeProdej`): v 4c-1 jen karta s „Nastavit čas“; PIN a potvrzení 2a jsou další PR. Nápověda k tomu: „Hodiny telefonu jsou správné, čas FS ne“ (ne „prodávat dál“); PIN **vynucuje `shared`**; bez `NeverohodnyCas.potvrzeni` PIN nenabízet. Údaje z `kryje` UI nedostane ([REQ 9]).
- **`OVERIT_DATUM` / pravidlo 6** v PRODUKCI: vlastní věta „Nová databáze vyžaduje potvrzení dnešního data za PINem“. Bez PINu slepá ulička → **PIN je podmínkou produkčního onboardingu** (kap. 11.2).

### 2.4 Varování FS, odmítnutí a kód 4

| Co | Zdroj | UI |
|---|---|---|
| Hodiny × čas FS | `StavCasu` | kap. 2.3 |
| **Varování FS 4** (`dat_trzby` > 2 h v budoucnu) | `Potvrzena.varovani` | **je** signál hodin napřed: „FS: čas tržby je napřed. Zkontrolujte hodiny telefonu.“ + pruh času |
| **Varování FS 5** (před minimálním datem / velmi stará) | dtto | jen prostý text FS + „FS upozornila na datum tržby. Tržba je přijata.“ Nikdy jako chyba hodin (D8) |
| **Kód 4** (`Blokace.CERTIFIKAT_ODMITNUT`) | `StavFronty.blokace` | červená karta: „FS odmítla podpis zprávy (kód 4): certifikát může být neplatný nebo zneplatněný, nebo jde o chybu aplikace. Tržby NEJSOU evidované a čekají. Po importu platného certifikátu se odešlou samy.“ Akce v pořadí: **Zkusit znovu** (zásah) → **Importovat certifikát** → **Aktualizovat aplikaci**. Záporná odpověď je nepodepsaná (B-3) |

Červený řádek u tržby řídí `StavFronty.blokace`, **ne** `Ceka.kod = 4`.

### 2.5 Fronta (`StavFronty`)

**Chip v horní liště** (ťuk → Stav EET); červená vždy přebíjí zelenou:

| Podmínka | Chip |
|---|---|
| `stav == StavFronty.POCATECNI` | neutrální „Zjišťuji stav…“ (ne zelená) |
| `aktivni = Neaktivni` | červeně „Odesílání vypnuto“ |
| `po48h > 0 ∨ odmitnute > 0 ∨ blokace ≠ ∅` | červeně „Zásah nutný“ |
| `po24h > 0 ∨ opakovana8 > 0` | žlutě „N čeká přes 24 h“ |
| `cekajici > 0` | neutrálně „N čeká“ |
| `cekajici = 0 ∧ odmitnute = 0 ∧ blokace = ∅ ∧ aktivni ≠ Neaktivni` | zeleně „Vše evidováno“ (PG: „Vše přijato (test)“) |

Stejná pravidla platí ve Stavu EET. `aktivni = Bezi` = jemná animace.

**Pruh na Prodeji** při `blokace ≠ ∅`, `odmitnute > 0` (D1), `po24h > 0`, `opakovana8 > 0`.

**Lhůty v textech (19. 12. 2026):** `po24h` a `po48h` z `core` zahrnují i `ODMITNUTA` (R7). Texty „čeká přes 24 h“ a „přes 48 h – odesílá se dál“ ale počítají jen čekající, bez odmítnutých (`odmitnutePo24h`, `odmitnutePo48h`) a bez tržeb s časem v budoucnosti; odmítnuté mají vlastní pruh. Při blokaci nebo vypnuté frontě text 48 h netvrdí, že se odesílá dál.

**Texty u prodeje podle blokace** (`28` kap. 5.2):
- `PROSTREDI_NEPOVOLENO`, `CERT_NEPOUZITELNY`, `PODPIS` (první pokus se vynechá): „Tržba se uloží, ale NEBUDE evidována (neodešle se). Opravte co nejdřív.“
- ostatní (`CERTIFIKAT_ODMITNUT`, `ODPOVED_PROSTREDI`, `SYSTEMOVA`, `EIC`): „Tržba se pokusí odeslat, ostatní čekající stojí.“ U `EIC` navíc „nová tržba bude nejspíš také odmítnuta“.

| `Blokace` | Text | Akce |
|---|---|---|
| `PROSTREDI_NEPOVOLENO` | „Tržby se v této instalaci neevidují. Neprodávejte.“ | žádná (`NelzeUvolnit`); Sdílet log; **prodej v UI zakázán** ([Q 2] A, odchylka od R27 jen v UX, `26` D2) |
| `CERT_NEPOUZITELNY` | „Certifikát chybí, ještě neplatí (začne platit v HH:MM), nebo vyprší do 10 minut / vypršel.“ | Importovat certifikát |
| `PODPIS` | „Podpis se nepodařil. Automatický pokus v HH:MM.“ (`podpisAutomatPo`) | Zkusit teď · Importovat certifikát |
| `CERTIFIKAT_ODMITNUT` | kap. 2.4 | pořadí dle 2.4 |
| `ODPOVED_PROSTREDI` | „Odpověď FS nebyla rozpoznána.“ | Aktualizovat aplikaci · Zkusit znovu |
| `SYSTEMOVA` | „FS opakovaně odmítá zprávu (systémová chyba).“ | Aktualizovat aplikaci · Zkusit znovu · Sdílet log |
| `EIC` | „FS odmítla EIČ (kód 6).“ | Zkontrolovat údaje pokladny (další PR) · Zkusit znovu |

**Zásah** `uvolnitBlokaci(b)` je globální (`28` kap. 5.1); dialog to řekne. `NelzeUvolnit`/`NeniCo`/`Chyba` mají vlastní hlášku.

**Odeslat nyní** (`zpracuj(RUCNE)` ignoruje backoff): zakázáno při `aktivni = Bezi`; cooldown 30 s po stisku; **nenabízet** u tržby s `pokusu = 0` ani při `opakovana8 > 0` (D3, postup `26` D1).

### 2.6 Výsledek prodeje (`ProdejVysledek<NovaTrzba>`)

| Výsledek | UI |
|---|---|
| `Ok` | `Potvrzeni(trzbaId)` |
| `ZarizeniNeovereno(duvod)` | karta (řádky 2–3 kap. 2.2) |
| `NeverohodnyCas(duvod, potvrzeni, …)` | karta času; „Zkontrolujte datum a čas telefonu“ + Nastavení; PIN až další PR |
| `RestartRady` | karta „Řada dokladů se musí restartovat“ (další PR) |
| `Nenakonfigurovano` | onboarding |
| `NeplatnyVstup(chyba)` | signál chyby UI (log), ne uživatele |
| `NeplatnaData`, `RadaVycerpana` | karta „Prodej nelze dokončit“ + log |
| `JenOvereni`, `RezervaceExistuje`, `RezervaceNeplatna`, `UzVyrizeno`, `NesouladCastky`, `StornoNelze` | „nevzniklo, chyba programu“ (log typu); u `prodejHotove` nenastanou |
| `DbNedostupna`, `Chyba` | rollback transakce → tržba nevznikla, ale **konzervativně ověřit** (kap. 3.3) |

`when` je vyčerpávající (bez `else`), takže nová větev `core` rozbije překlad.

### 2.7 Upozornění `core.upozorneni` (`UpozorneniPriOtevreni`)

`potvrd(u)` volá **`ProdejViewModel.zavriUpozorneni(u)`** po ťuknutí „Rozumím“, a to jen u jednorázových.

| Upozornění | UI | Zavřít |
|---|---|---|
| `OdlozeneDb` (trvalé) | červený pruh „Odložená databáze může obsahovat neodeslané tržby“ | ne |
| `PoskozeniNepotvrzeno(opakovane=true)` (trvalé) | červený pruh „Databáze opakovaně hlásí problém“ + Sdílet log | ne |
| `PoskozeniNepotvrzeno(false)`, `PrerusenePokusy(n)`, `Migrace(z, na, …)` (jednorázové) | informační karta („Odesílání bylo přerušeno u N tržeb, odešlou se znovu“, „Data byla aktualizována“) | ano (`potvrd`) |
| `OdchylkaPoPotvrzeniCasu` (trvalé) | červený pruh „Po potvrzení času ukázala FS odchylku > 10 min. Opravte čas.“ | ne |
| `NedokoncenaQr`, `PropadlaQrPoRestartu` | pruh „Nedokončená QR platba“ (řeší QR session) | ne |
| `TrezorNedostupny`, `ZnackaNezapsana` | viz řádek 3 kap. 2.2 | ne |

---

## 3. Napojení na `core`

### 3.1 Smlouva z PR 7 (`32` kap. 8a, balíček `cz.ok3nko.pokladna.pozadi`)

UI závisí **jen** na `RelacePokladny` (`val stav: StateFlow<StavRelace>`; `suspend fun otevri(zalozeni): OtevreniVysledek` jen pro onboarding PRODUKCE) a `StavRelace` (`Neotevreno`, `Otevira`, `Otevreno(core: PokladnaCore)`, `Chyba(vysledek)`). Vše ostatní čte z `Otevreno.core` (API `core`, nic nového).

**`Jadro`** je jen tenká fasáda `Jadro(core: PokladnaCore)` v `shared` kvůli testům VM: `prodej: ProdejService`, `konfigurace`, `fronta: EetFronta`, `cas`, `zdravi`, `rozhodnutiZarizeni`, `upozorneni`, `certifikaty: SpravaCertifikatu` (`core.spravaCertifikatu(klice)`), `prepocitejCas()`, `potvrd(u)`. VM berou `Jadro` z `StavRelace.Otevreno`, testy dosadí fake (`ProdejService`, `EetFronta` aj. jsou rozhraní).

**Vývojové náhrady** (`VyvojovyTrezor` s `podporujeStavRady=false`, hodiny, plánovač no-op) jsou **jen** v `androidApp/src/debug` (`VyvojovaPlatforma`, PR 7); release je nezkompiluje; platí P8, kontrola dexu a `require(PLAYGROUND)` (`32` kap. 8a.2). UI žádné `Demo*` nevytváří. **Neměnit:** `PokladnaDi.android.kt`, `modulyGrafu`, `platformniModul`.

**Soubory `di/ModulyProstredi.kt` a `RelacePokladny.kt` UI zatím nezakládá** (rozhodne řídicí session). Potřebuje: `RelacePokladny` + `StavRelace` přesně dle 8a.1. **Kdyby je muselo založit dřív** (`32` kap. 8a.2): `RelacePokladny.kt` podle 8a.1 a dočasný `di/ModulyProstredi.kt`, který bere `ZarizeniTrezor`, `Hodiny`, `PlanovacOdesilani` z Koinu přes `getOrNull()`; `OtevreniParametry(` smí být jen tam (CI P3); chybí-li služba, `stav = Chyba(NeocekavanaChyba("BezPlatformy"))` bez I/O. Kdo soubor vytvoří dřív, druhý ho jen rozšíří, nikdy souběžně.

### 3.2 ViewModely

| ViewModel | Volá |
|---|---|
| `StartViewModel` | `RelacePokladny.stav`, `konfigurace.pokladna()` |
| `OnboardingViewModel` (`SavedStateHandle` jen krok; nikdy heslo, `.p12`, EIČ) | `konfigurace.zalozPokladnu(null, udaje, 0, OdpovediOnboardingu, potvrzena)` (PG), `upravPokladnu`, `UdajePokladny.vychoziIdPokl()` |
| `CertifikatViewModel` | `P12Import.nacti`, `certifikaty.importuj(p12, potvrzena)`, `.aktivni()` |
| `ProdejViewModel` | `ProdejRelace`, `cas`, `fronta.stav`, `upozorneni`/`potvrd`, `PredvolbyZdroj` |
| `PotvrzeniViewModel(trzbaId)` | `fronta.stavTrzby(id)`, `znovuZaradit` (jen Stav EET), `zpracuj(RUCNE)` |
| `StavEetViewModel` | `fronta.stav`, `cas`, `uvolnitBlokaci`, `zpracuj(RUCNE)` |
| `NastaveniViewModel` | odkazy, diagnostika (debug) |

**`CertifikatViewModel`:** `ImportVysledek` → `Aktivovan` (další krok; `info` poznámka), `VyzadujePotvrzeni(varovani, neodeslanychJinyEic)` (dialog; potvrzená varování se při opakování **sjednocují**), `Odmitnut(duvod)` (věta; `JesteNeplati` → „zkontrolujte datum a čas telefonu“), `KlicNedostupny`, `UlozeniSelhalo`, `OvereniPodpisuSelhalo`, `Neaktualni`, `Chyba`, `DbNedostupna`, `Zavreno`. Texty z `31` kap. 7: `EIC_FRONTA_JINY` „N tržeb bude podepsáno certifikátem jiného EIČ“; `platny_od` v budoucnu „začne platit v HH:MM“. **`NactenyP12`** se zavře nejpozději za **5 min** (`31` kap. 5.1) a v debugu **hned** při `Shoda(PRODUKCE)` (`31` kap. 6.2); zavírá se mimo hlavní vlákno, vzor `DiagnostikaCertifikatuViewModel`.

### 3.3 Prodej ve scope nezávislém na obrazovce (`ProdejRelace`)

```kotlin
// Koin: single(named("aplikace")) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
class ProdejRelace(relace: RelacePokladny, scope: CoroutineScope) {
    val stav: StateFlow<StavProdeje>        // Volny | Probiha | Hotovo(NovaTrzba, dohledana) | Selhal(vysledek) | Nejasny
    fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere)       // bez Doplnek (4c-1)
    internal suspend fun <T> vykonej(op: suspend (ProdejService) -> ProdejVysledek<T>): ProdejVysledek<T>  // jediný vstup, jeden Mutex
    fun overZnovu(); fun novy()
}
```

1. **Invariant:** každá operace, při které vzniká tržba (dnes `prodejHotove`; později `zaplacenoQr`, `storno`, `zaevidujPropadlouQr`), jde přes `vykonej` s **jedním `Mutex`**. Test: dvě různé operace souběžně se neprolnou. Později porovnávat i `celkem` ([REQ 6]).
2. Před spuštěním `posledniTrzba()` → `zakladId`; selže-li čtení, prodej se nezačne.
3. `prodej.prodejHotove` běží v aplikačním scope; zavření obrazovky ho nezruší. Instance `core` se bere **při každém volání** z aktuálního `StavRelace.Otevreno` (ne zachycená dřív); to platí i pro **Ověřit znovu**.
4. `Ok` → `Hotovo`. **Košík se vyprázdní právě při `Hotovo`, při `Selhal` zůstane.** `Selhal` = výsledky, po nichž tržba nevznikla (kap. 2.6).
5. `Chyba`/`DbNedostupna` = rollback (`ProdejServiceImpl.kt:366–378`), přesto se konzervativně zavolá `posledniTrzba()`: `id ≠ zakladId` → `Hotovo` (dohledaná), jinak `Selhal` (možné zopakovat); čtení selhalo → `Nejasny` („Nejde ověřit, zda se prodej uložil“, **Ověřit znovu**, nový prodej zakázán).
6. **`CancellationException` se propustí**, žádné `Nejasny` (jediná skutečná nejistota je zrušení po commitu, ř. 365; aplikační scope se ruší jen koncem procesu). Po restartu ukazuje Prodej kartu **Poslední tržba** (číslo dokladu, čas) s ťukem na Potvrzení.
7. **Dohledaná tržba má `varovani` prázdné** (`ProdejServiceImpl.kt:292`): Potvrzení řekne „Varování k této tržbě nejsou k dispozici“.
8. Odeslání zařazuje `core` po commitu; UI jen pozoruje.

`NovaPolozka`: `mnozstviTisicin = ks × 1000`, `cenaCelkem = ks × cena` (celé Kč × 100 haléřů, jen celá množství); `celkem` = součet. **Důvod „jen celé Kč“:** `ValidaceProdeje.kt:34` vyžaduje `suma + doplněk == celkem`, takže haléřový prodej s `Doplnek.Zaokrouhleni` by skončil `SoucetPolozek`; haléře až po [REQ 2] (**vyřešeno v U9**, `36`: `celkem` je zaokrouhlená hotovost a doplněk se předává vždy). „Přijato → Vrátit“ je jen odečtení zobrazené v sheetu (žádná doménová logika).

---

## 4. Dočasná rozhraní (TODO-F, zůstávají v `shared`)

```kotlin
// predvolby/PredvolbyZdroj.kt   TODO-F: nahradí schéma „predvolba“ (session Schéma, uzávěrka, export)
interface PredvolbyZdroj { val predvolby: StateFlow<List<Predvolba>> }
data class Predvolba(val id: Long, val nazev: String, val cena: Halere)
// prodej/NastaveniProdeje.kt    TODO-F: výchozí popis položky pro prodej jen částkou (06 kap. 5.3)
interface NastaveniProdeje { val vychoziPopis: String }
```

`PredvolbyDocasne(sestaveni)`: při `jeLadici` 6 vzorových položek, **jinak prázdný seznam** (vzorová data se v release nikdy neukážou; test). Pozdější rozhraní pro QR (`UdajeUctu`), PIN (`OvereniObsluhy`) a účtenku přijdou s jejich PR. Konvence: rozhraní v balíčku cílové oblasti; nahrazuje se jen vazba v Koinu.

---

## 5. Wireframy

### 5.1 Prodej

```
┌──────────────────────────────────────┐
│ TEST – PLAYGROUND  (jen debug)       │
├──────────────────────────────────────┤
│ Stánková pokladna      ● Vše přijato │  chip → Stav EET; ☰ menu (`40` kap. 2)
│ ⚠ Pruh jen při potřebě (kap. 2.2–2.7)│
│ Poslední tržba 2710000123 · 14:32 ›  │  po restartu / dohledání
│ Med květový 500 g   2 × 180   360 Kč │
│ [Med 500 g][Propolis][Svíčka][+ jiná]│  předvolby ≥ 56 dp
│                   K zaplacení        │
│                   450 Kč             │
│ ┌───┬───┬───┐  číselník celé Kč     │
│ │ 7 │ 8 │ 9 │                        │
│ │ 4 │ 5 │ 6 │                        │
│ │ 1 │ 2 │ 3 │                        │
│ │ 00│ 0 │ ⌫ │                        │
│ └───┴───┴───┘                        │
│ ┌────────────┐ ┌───────────────────┐ │
│ │ QR (brzy)  │ │   HOTOVĚ  450 Kč  │ │
│ └────────────┘ └───────────────────┘ │
└──────────────────────────────────────┘
```

**Hotově** otevře sheet: `K zaplacení`, volitelné `Přijato` (100/200/500/1000/přesně), `Vrátit: N Kč`, **Potvrdit hotově**. Při `Probiha` „Ukládám…“ (bez čekání na síť). Karta času (kap. 2.3) nahradí číselník.

### 5.2 Potvrzení

```
│ ✔ Prodáno                       450 Kč │
│   Doklad č. 2710000123 · 14:32         │
│ ┌ EET ───────────────────────────────┐ │
│ │ čeká ve frontě – prodej je uložen  │ │
│ └────────────────────────────────────┘ │
│ ℹ jednorázová varování prodeje         │
│ [ Účtenka ] (neaktivní, TODO)          │
│ [      NOVÝ PRODEJ  (za 10 s) ]        │
```

Řádek EET podle `StavEetTrzby`; **priorita** (shora první shoda): blokace fronty > `KRITICKE_48H` > `VAROVANI_24H` > `odesilaSe` > `pokusu = 0`.

| Stav | Text | Barva | Navíc |
|---|---|---|---|
| blokace ≠ ∅ | dle kap. 2.4/2.5 (řízeno `StavFronty.blokace`) | červená | akce blokace |
| `Ceka`, `KRITICKE_48H` | „Neodesláno přes 48 h – odesílá se dál“ | červená | Stav EET |
| `Ceka`, `VAROVANI_24H` | „Neodesláno přes 24 h“ | žlutá | Odeslat nyní (kap. 2.5), Stav EET |
| `Ceka`, `odesilaSe` | „Odesílá se…“ | neutrální | – |
| `Ceka`, `pokusu = 0` | „čeká ve frontě“ | neutrální | bez Odeslat nyní |
| `Ceka` jinak | „čeká ve frontě, další pokus HH:MM“ | neutrální | Odeslat nyní |
| `Potvrzena` | PRODUKCE „potvrzeno FS (POK ab12…)“; **PG „Přijato (test)“** (POK s `-ff` je neplatný) | zelená | varování FS jako prostý text (kap. 2.4) |
| `Odmitnuta(kod, duvod, lhuta)` | „**Tržba NENÍ zaevidovaná.** FS ji odmítla (kód N)“; `kod = null` (Fault) „FS odpověděla chybou bez kódu“; zobrazit lhůtu 24/48 h | červená | Stav EET; **ne storno** jako náprava |
| `Neexistuje` | „Tržbu se nepodařilo najít“ + log | červená | – |
| Flow skončil (DB zavřená) | **není** `Neexistuje`: UI se přihlásí k `stavTrzby` znovu, jakmile je `StavRelace.Otevreno` | neutrální | – |

Kódy 2, 3, 6, 7: vysvětlit, že **„Zařadit znovu“ se stejnými Daty neprojde**; tlačítko se nabízí **jen ve Stavu EET** s tímto vysvětlením. Auto-zavření se nespustí při `Odmitnuta`, červeném stavu, varování ani `Nejasny`.

Text `PredMinimalnimDatem` podle prostředí: „Datum tržby je před 1. 7. 2026 (playground)“ / „před 1. 1. 2027“. `OdlehlyRokVTrezoru`, `DokoncenoPozde`, `PuvodniOdmitnuta`, `OdchylkaCasu` mají vlastní věty.

### 5.3 Onboarding (PG; „Krok N z 3“; dole vždy jedna hlavní akce)

```
1 ODPOVĚDNOST          2 CERTIFIKÁT (lze přeskočit)     3 ÚDAJE
┌─────────────────┐   ┌──────────────────────────┐   ┌──────────────────────┐
│ Než začnete …   │   │ [ Vybrat .p12 ]          │   │ EIČ [CZ…] ← z cert.  │
│ ☐ Rozumím       │   │ Heslo [••••••••]         │   │ Evid. jednotka [..]  │
│ [ POKRAČOVAT ]  │   │ ✔ Platí do 12. 3. 2028   │   │ ID pokladny MOBIL-…  │
└─────────────────┘   │ [ ULOŽIT A AKTIVOVAT ]   │   │ [ ULOŽIT A ZAČÍT ]   │
                      │ [ Přeskočit (PG) ]       │   └──────────────────────┘
                      └──────────────────────────┘
```

- **Pořadí certifikát → údaje:** EIČ se předvyplní z `InfoCertifikatu.eic`; `zalozPokladnu` při jiném EIČ vrátí `EIC_JINY_NEZ_CERTIFIKAT` (žlutá věta, potvrzení).
- **Pole „Jméno prodávajícího“ nemá v `UdajePokladny` kam uložit** → ve 4c-1 se nezobrazí; TODO-F `ProdavajiciUdaje`, [REQ 12] (potřebuje účtenka).
- **Po úspěšném `zalozPokladnu`** vede „Zpět“ na krok údajů v režimu `upravPokladnu` (jinak `Nepovoleno`, `VolbaZ.kt:229`).
- `ZmenaZVysledek` mapování: `Zmeneno(znackaZapsana=true)` → dál; **`Zmeneno(znackaZapsana=false)`** → karta „Prodej čeká na zápis značky zařízení“ (prodej stojí, `core` zápis opakuje), v PG nenastane; `NeplatneUdaje(pole)` → chyby u polí; `VyzadujePotvrzeniUdaju` → dialog; `ZnackaNezapsana`, `ZVycerpano`, `NeverohodnyCas`, `Nepovoleno`, `Zavreno`, `Chyba`, `Neaktualni`, `ZNeniVolne`, `VyzadujePotvrzeni`, `IdPoklMusiBytNove` → karta s vlastní větou.
- Přeskočený certifikát: varování „tržby se do FS neodešlou“ (prodej `core` stejně povolí, R27); chip/pruh pak ukáže `CERT_NEPOUZITELNY`.
- Odpovědnost se zobrazuje při každém onboardingu; trvalý záznam [REQ 4].

### 5.4 Stav EET

```
│ ← Stav EET                              │
│ ● Vše přijato (test)    (nebo ⚠/⛔ věta) │
│ Čeká 2 · Odmítnuto 0 · Přes 24 h 0 · V budoucnu 0 │  vBudoucnosti
│ Poslední přijetí: 14:31 · Hodiny: odchylka 3 s    │
│ ┌ Blokace ────────────────────────────┐ │
│ │ ⛔ Certifikát chybí – [Importovat]   │ │
│ └─────────────────────────────────────┘ │
│ [   ODESLAT NYNÍ   ]  (kap. 2.5)         │
```

---

## 6. Téma, název a ikona, texty

- **Téma:** `PokladnaTheme` zůstává; přidává se jen `PokladnaStavy` (ok, varování; světlá i tmavá sada) a `KontrastTest` se rozšíří (7:1). Stav nikdy jen barvou (ikona + text). Komponenty: `StavovyPruh`, `FrontaChip`, `Cislovnik`, `CastkaText`, `KartaBlokace`.
- **Název:** `app_name` i `common_app_name` = „Stánková pokladna“ (Android `androidApp` resources i Compose resources); v textech UI nikde „EET“ v názvu.
- **Ikona (adaptive, Android):** motiv účtenky = svislý proužek papíru se zubatým dolním okrajem. `ic_launcher_foreground.xml` a `ic_launcher_background.xml` jako vektor 108 dp, motiv uvnitř **bezpečné zóny 66 dp**, `monochrome` vrstva (jednobarevná silueta), vysoký kontrast (tmavý papír na světlém pozadí, mezi pozadím a motivem ≥ 7:1). `mipmap-anydpi-v26/ic_launcher(.xml,_round.xml)`. iOS ikona později. Debug varianta může mít jiný odstín pozadí (rozlišení od release).
- **Texty:** jen `composeResources/values/strings.xml`, klíče anglicky (`sale_`, `confirm_`, `eet_`, `block_`, `time_`, `onb_`, `cert_`); VM vrací enum/sealed, text skládá Composable. Texty FS jen prostý text, zkrácené. Částky `formatKc(Halere)`.
- **Pruh „TEST – PLAYGROUND“:** v `PokladnaApp` nad `NavHost` při `sestaveni.jeLadici`; jantarový, černý text ≥ 7:1, nejde zavřít; test `PlaygroundPruhTest`.

---

## 7. Testy

`commonTest`, fake `Jadro`/`ProdejService`/`EetFronta`/`SpravaCertifikatu`/`KonfiguracePokladny`:

| Test | Ověřuje |
|---|---|
| `PripravenostProdejeTest` | tabulka 2.2 a priorita |
| `NapovedaCasuTest` | celé hodiny (~60 min), ±12 h, ≥ 23 h |
| `StartViewModelTest` | tabulka 1.2, „chyba čtení ≠ onboarding“ |
| `ProdejRelaceTest` | zrušení VM nezruší prodej; dvojitý tap = jeden prodej; **invariant Mutexu** (dvě operace souběžně); `Chyba` + nové id → `Hotovo`, stejné id → `Selhal`; čtení selže → `Nejasny`; **`CancellationException` se propustí**; „Ověřit znovu“ používá aktuální instanci `core`; výpadek čtení před startem → bez prodeje |
| `ProdejViewModelTest` | košík **prázdný po `Hotovo`, zachovaný po `Selhal`**; `NovaPolozka`; všechny větve `ProdejVysledek` (vč. `RezervaceExistuje`, `UzVyrizeno`, `NesouladCastky`, `StornoNelze`) |
| `CasProdejTest` | všechny řádky 2.3 (`KRITICKE ∧ ¬zivy` prodej povolen), varování FS 4 × 5, `blokujeProdej` |
| `FrontaChipTest` | `POCATECNI` neutrální, červená přebíjí zelenou, PG text |
| `PotvrzeniViewModelTest` | priorita řádků, `Odmitnuta` (`kod = null`, 2/3/6/7), PG „Přijato (test)“, dohledaná tržba bez varování, Flow skončí → nový přihlásit |
| `StavEetViewModelTest` | blokace → text/akce, Odeslat nyní (Bezi, cooldown, `pokusu = 0`, `opakovana8`), `vBudoucnosti` |
| `UpozorneniTest` | 2.7, `potvrd` jen jednorázová |
| `OnboardingViewModelTest` | kroky, resume, **po Zpět `upravPokladnu`**, `Zmeneno(znackaZapsana=false)`, EIČ z certifikátu, potvrzení varování, nic tajného v `SavedStateHandle` |
| `CertifikatViewModelTest` | `ImportVysledek`, sjednocení varování, zavření `.p12` (5 min, `Shoda(PRODUKCE)`, zrušení) |
| `PredvolbyDocasneTest` | release = prázdný seznam |
| `KontrastTest` (rozšíření), `PlaygroundPruhTest`, `KoinVerifyTest` | |

`@Preview`: Prodej (prázdný, košík, karta času, pruhy, chip všechny barvy), Potvrzení (každý stav), onboarding, Stav EET, ikona; světlý/tmavý, písmo 1.3×.

**Ruční průchod na Motorole (debug):** (1) čistá instalace → pruh, onboarding s `.p12`; (2) prodej s předvolbami → Přijato → Vrátit → potvrzení; (3) letadlový režim → „čeká ve frontě“, po zapnutí sítě **Odeslat nyní**; (4) ukončit aplikaci hned po Potvrdit → karta Poslední tržba; (5) změna času +15 min (v debugu `zivy=false` → červený pruh „při posledním odeslání“); (6) bez certifikátu → pruh „NEBUDE evidována“; (7) tmavý režim, písmo 130 %, slunce, jedna ruka; (8) iOS jen kompilace a simulátor. **Známé omezení:** plánovač no-op v debugu nenaplánuje pokus na `platny_od + 60 s`; doslání na pozadí až PR 7.

---

## 8. Soubory

**Nové** (`shared/…/pokladna/`): `jadro/` (`Jadro`, `ProdejRelace`, `PripravenostProdeje`, `NapovedaCasu`), `prodej/`, `potvrzeni/`, `staveet/`, `onboarding/`, `certifikat/CertifikatViewModel.kt`, `nastaveni/`, `predvolby/`, `ui/components/`, `ui/theme/PokladnaStavy.kt`, `ui/formaty/FormatKc.kt`. Resources: `strings.xml`; `androidApp/src/main/res` (ikona, `app_name`).

**Změna sdílených:** `ui/PokladnaApp.kt` (pruh), `ui/navigation/Trasy.kt` + `PokladnaNavHost.kt`, `di/AppModule.kt` (VM, `ProdejRelace`, aplikační scope, `PredvolbyDocasne`), `ui/domu/*` → `nastaveni/`. **Nezakládá:** `di/ModulyProstredi.kt`, `pozadi/RelacePokladny.kt` (kap. 3.1). **Nemění:** `PokladnaDi.android.kt`, `modulyGrafu`, `platformniModul`, `libs.versions.toml`, `core`, `eet`.

---

## 9. Rizika

| # | Riziko | Opatření |
|---|---|---|
| 1 | souběh s PR 7 (`RelacePokladny`, `ModulyProstredi`) | UI závisí jen na rozhraní; zakládání souborů rozhodne řídicí session |
| 2 | dvojí prodej po nejasném výsledku | kap. 3.3 |
| 3 | stav jen barvou na slunci | ikona + text, `KontrastTest` |
| 4 | velké písmo rozbije číselník | scroll, `@Preview` 1.3× a 2.0× |
| 5 | `NactenyP12` / heslo ve stavu | vzor diagnostiky, 5 min, `bezpecak` u PR |
| 6 | debug nikdy nemá živé hodiny (`zivy=false`) | řádek `KRITICKE ∧ ¬zivy`; 2a ověřit až s PR 7 |

---

## 10. Otázky pro autora

**Rozhodnutí autora (15. 12. 2026):**
- **Q1 A** – rozsah 4c-1.
- **Q2 A** – při `PROSTREDI_NEPOVOLENO` je prodej v UI zakázán (fail-closed). [ODCHYLKA] od R27 (`28` kap. 5.2: prodej při blokaci povolen) jen v UX, opřeno o `26` D2; `core` se nemění.
- **Q3 – PIN je volitelný, výchozí vypnutý** (`06`). Bez PINu potvrdí citlivé akce (storno, údaje prodejce a QR účet, export, záloha, nastavení, potvrzení času 2a a pravidla 3) obsluha běžným potvrzovacím dialogem; s nastaveným PINem přes PIN. PIN = samostatný malý PR s `bezpecakem` později ve fázi 4, ne v 4c-1. **Ověřeno v `core`:** `ProdejService.potvrdCasTelefonu(token)` PIN nevyžaduje (vynucuje ho jen `shared`); token nese `ProdejVysledek.NeverohodnyCas.potvrzeni` pro všechny potvrditelné důvody (2a i pravidlo 3 `PRED_POSLEDNIM_ZAZNAMEM`). Potvrzení bez PINu tedy `core` umí; jediný požadavek zůstává [REQ 1] (token jen z výsledku prodeje). Text „PIN je podmínkou produkčního onboardingu“ (kap. 11.2) tím zaniká.
- **Q4 A** – zobrazit při každém onboardingu, trvalý záznam se schématem ([REQ 4]).
- **Koordinace s PR 7 – A:** UI session založí `pozadi/RelacePokladny.kt` doslova podle `32` kap. 8a.1, dočasný `di/ModulyProstredi.kt` podle 8a.2, `androidApp/src/debug/…/VyvojovaPlatforma` (jen PLAYGROUND, `podporujeStavRady = false`), minimální registraci jen pro debug a pravidlo P8 v `tools/ci/kontrola-prostredi.sh`; 7d1 je převezme a rozšíří. Kap. 3.1 „nezakládá“ tím zaniká. Podle `32` v3 (8a.2 [v3]): náhrady jen v balíčku `cz.ok3nko.pokladna.vyvoj`; zapojení funkcí `vyvojoveModuly()` ve dvou zdrojových sadách (`src/debug` modul, `src/release` `emptyList()`), jen do grafu Povoleno (test: v Zablokovano `getOrNull<ZarizeniTrezor>() == null`); P8 hlídá celý balíček, CI kontroluje, že release dex balíček `…vyvoj` nemá; v `ModulyProstredi.kt` vytvoření služeb v `try` → `Chyba(NeocekavanaChyba("BezPlatformy"))`; prostředí pro `require` z `OvereneProstredi`. `ZarizeniTrezor.produkcni` přidá 7a (pro debug PG není potřeba).
- **Hotově = hned zaevidovat (15. 12. 2026):** EET potřebuje jen celkovou částku. Ťuknutí na Hotově tržbu rovnou vytvoří a ukáže Potvrzení. Pomůcka „Přijato → Vrátit“ je volitelná, ve výchozím stavu **vypnutá** (`NastaveniProdeje.pomuckaVraceni = false`); sheet se ukáže jen při zapnuté pomůcce, přepínač přibude do Nastavení v dalším UI PR. QR beze změny (tržba vzniká až „Zaplaceno“). Kap. 0 a 5.1 („ťuk 2 = Potvrdit“) tím pro výchozí stav neplatí.
- **Hodiny se spánkem** až po pilotu (PR 7 Q5 B): `StavCasu.zivy` zůstává `false`, 2a ani O-C8 do té doby neblokují; UI ukazuje jen varování (řádek `KRITICKE ∧ ¬zivy`, kap. 2.3).

Původní otázky:

**[Q 1] Rozsah prvního PR.** Doporučeno **A**.
- **A (Recommended):** 4c-1 podle kap. 0 (PG onboarding, prodej v celých Kč, potvrzení, Stav EET, blokace, název a ikona); produkční onboarding, PIN, haléře a QR v dalších PR.
- B: jen prodej + potvrzení (pokladna se v debugu založí napevno), onboarding další PR.
- C: A + `Nastaveni` s úpravou údajů.

**[Q 2] `PROSTREDI_NEPOVOLENO`: smí se prodávat?** (kontrolor: odchylka od R27 jen v UX, `26` D2)
- **A (Recommended):** prodej v UI zakázat (fail-closed; tržba by se neodeslala).
- B: povolit s varováním „NEBUDE evidována“ jako u ostatních blokací.

**[Q 3] PIN jako podmínka produkčního onboardingu** (bez něj nejde potvrdit datum, `OVERIT_DATUM`, ani čas 2a).
- **A (Recommended):** PIN samostatným PR (s `bezpecakem`) **před** produkčním onboardingem.
- B: PIN součástí produkčního onboardingu.
- C: zámek zařízení (systémová biometrie) místo vlastního PINu.

**[Q 4] Potvrzení odpovědnosti – záznam.** Doporučeno **A**.
- **A (Recommended):** zobrazit při každém onboardingu, trvalý záznam s verzí textu se schématem ([REQ 4]).
- B: jednoduché úložiště nastavení (nová závislost, `bezpecak`).
- C: bez záznamu.

---

## 11. Dopady a požadavky

### 11.1 Požadavky

| # | Komu | Požadavek |
|---|---|---|
| [REQ 1] | `core` | `overCas(): ProdejVysledek<Unit>` bez vzniku tržby, vrací `NeverohodnyCas` s tokenem (PIN před převzetím hotovosti, `29` kap. 4.3) |
| [REQ 2] | `core` | veřejná funkce zaokrouhlení hotovosti na Kč; **povinný před haléři** (`ValidaceProdeje.kt:34`) |
| [REQ 3] | `core`/`eet` | API „test ověřovacím módem“ (krok „Kontrola nastavení“; v PRODUKCI do fáze 5 ukázat, že odesílání je zavřené, B-2; řádek „Spojení s FS zatím neověřeno“) |
| [REQ 4] | schéma | záznam potvrzení odpovědnosti (verze textu, čas) |
| [REQ 6] | `core` | `celkem` v `NovaTrzba`/`posledniTrzba` (porovnání v `ProdejRelace`, karta Poslední tržba) |
| [REQ 7] | historie | seznam tržeb podle stavu (`znovuZaraditVse`) |
| [REQ 8] | `core` (`StavEetTrzby`) | `transactionId` u `Odmitnuta`/`Ceka` (B-3, pro podporu) |
| [REQ 9] | `core` (`NeverohodnyCas`) | `kryje` nese jen `Set<DuvodNeverohodnehoCasu>`; UI potřebuje hodnoty (čas posledního záznamu, rok) |
| [REQ 10] | PR 7 (`32` 4.3) | `StavCasu.monoNespolehlive` |
| [REQ 11] | PR 7 (`RelacePokladny`) | metoda „znovu otevřít“ pro `Poskozena` (Pokračovat) a `ChybaIo` (Zkusit znovu); `otevri(zalozeni)` je jen pro onboarding PRODUKCE |
| [REQ 12] | schéma | údaje prodávajícího pro účtenku (jméno, adresa; `UdajePokladny` je nemá) |

([REQ 5] z v1 zaniká: izolaci náhrad řeší `32` kap. 8a.2, P8.)

### 11.2 Dopady na dokumenty

| Soubor | Změna |
|---|---|
| `12` fáze 4 | rozdělit na 4c-1 (tento návrh) a další PR (kap. 12); doplnit [REQ]; PIN volitelný, výchozí vypnutý, samostatný PR (Q3); odchylka Q2 od R27 v UX |
| `00` | řádek `33` |
| `29` kap. 11, 17 | [REQ 1], [REQ 9], [REQ 10] |
| `25` kap. 17 | odkaz na `33` kap. 3.3 |
| `32` kap. 8a | dohodnout vlastnictví `RelacePokladny.kt`, `ModulyProstredi.kt`; [REQ 11] |
| `11` | ruční checklist Motorola |
| `CLAUDE.md` | beze změny |

---

## 12. Další PR (stručně)

Produkční onboarding (`Chybi`, volba Z, „používali jste dříve“, klon, `RestartRady`); PIN a `OvereniObsluhy`, potvrzení 2a; krok „Kontrola nastavení“ (nadpis, ne „test“); krok účet pro QR (`UdajeUctu`); haléře, `Doplnek`, spropitné (po [REQ 2]); Nastavení s `upravPokladnu`, mezní doba; QR a účtenka (jejich session); historie, storno, uzávěrka, export; iOS ikona.

---

## 13. Vypořádání review

| Nález | Řešení |
|---|---|
| [KRIT] haléřový prodej + `Doplnek.Zaokrouhleni` → `SoucetPolozek` (`ValidaceProdeje.kt:34`) | 4c-1 jen celé Kč, bez `Doplnek`; [REQ 2] povinný před haléři (kap. 3.3, 11) |
| `ProdejRelace`: jeden Mutex pro všechny operace s tržbou | `vykonej` jako jediný vstup + test; porovnání `celkem` [REQ 6] (kap. 3.3) |
| `Chyba`/`DbNedostupna` = rollback; nejistá je jen `CancellationException` po commitu | CE se propustí, žádné `Nejasny`; konzervativní ověření u `Chyba` ponecháno (3.3 bod 5–6) |
| „Ověřit znovu“ přes zachycenou instanci | vždy aktuální `StavRelace.Otevreno.core` (3.3 bod 3) |
| Košík po `Hotovo`/`Selhal` | vyprázdnit při `Hotovo`, zachovat při `Selhal`, test (3.3, kap. 7) |
| Chip zelený v `POCATECNI` | neutrální „Zjišťuji stav…“; červená přebíjí zelenou (2.5) |
| Chybějící upozornění (`PoskozeniNepotvrzeno`, `PrerusenePokusy`, `Migrace`, `OdchylkaPoPotvrzeniCasu`), kdo volá `potvrd` | kap. 2.7, `ProdejViewModel.zavriUpozorneni` |
| `Poskozena` bez „Pokračovat“ | akce + [REQ 11] (2.1) |
| Onboarding: Zpět po `zalozPokladnu` → `Nepovoleno` | Zpět vede na `upravPokladnu` (5.3) |
| `Zmeneno(znackaZapsana=false)` neošetřeno | karta „čeká na zápis značky“ (5.3) |
| „Jméno“ nemá kam uložit | vypuštěno, TODO-F, [REQ 12] |
| Pořadí certifikát → údaje | přijato, EIČ z `InfoCertifikatu.eic` (5.3) |
| „Odeslat nyní“ ignoruje backoff | zakázat při `Bezi`, cooldown 30 s, ne při `pokusu=0` ani `opakovana8` (2.5) |
| `when` nad `ProdejVysledek` neúplné | doplněny `RezervaceExistuje`, `UzVyrizeno`, `NesouladCastky`, `StornoNelze` (2.6) |
| Dohledaná tržba má prázdné `varovani` | věta na Potvrzení (3.3 bod 7) |
| `stavTrzby` skončí při zavření DB | není `Neexistuje`, nový přihlášení (5.2) |
| `NactenyP12` bez limitu | ≤ 5 min, v debugu hned při `Shoda(PRODUKCE)` (3.2) |
| Chybějící testy | doplněny (kap. 7) |
| Texty blokací: první pokus se vynechá jen u 3 blokací | dvě sady textů, `EIC` navíc (2.5) |
| `PROSTREDI_NEPOVOLENO` povolit prodej? | [Q 2], výchozí zákaz |
| Chip zelený jen při úplné podmínce, „Vše evidováno“/PG | 2.5 |
| Pruh při `odmitnute > 0` (D1) | 2.2, 2.5 |
| Kód 4 = podpis zprávy, ne jen certifikát | text, pořadí akcí, řízeno `StavFronty.blokace` (2.4) |
| `Odmitnuta`: „NENÍ zaevidovaná“, `kod = null`, 2/3/6/7, storno, lhůta, `transactionId` | 5.2, [REQ 8] |
| `KRITICKE ∧ ¬zivy`, `zivy=false ≠ NEOVERENO` | samostatný řádek (2.3) |
| Varování FS 4 je signál hodin | 2.4 |
| Příklad nápovědy 14 min | ~60 min (2.3) |
| `OVERIT_DATUM` slepá ulička | vlastní věta, PIN podmínkou produkčního onboardingu (2.3, 11.2) |
| `kryje` bez hodnot, `monoNespolehlive` | [REQ 9], [REQ 10] |
| Krok „test“ | přesunut do dalšího PR jako „Kontrola nastavení“, [REQ 3] (kap. 12) |
| Texty certifikátu z `31` kap. 7 | `EIC_FRONTA_JINY`, `platny_od`, `CERT_NEPOUZITELNY` (2.5, 3.2) |
| Priorita řádků potvrzení | 5.2 |
| `PredMinimalnimDatem` podle prostředí; PG bez „Evidováno“ | 5.2 („Přijato (test)“) |
| `vBudoucnosti` ve Stavu EET | 5.4 |
| Plánovač no-op v debugu | známé omezení (kap. 7) |
| FIK v textech | odstraněno, POK (kap. 0, 5.2) |
| `ZdrojJadra`/`Demo*` místo smlouvy PR 7 | nahrazeno `RelacePokladny`/`StavRelace`, `Jadro` jako fasáda (3.1) |
| Název a ikona | kap. 6 |
| Rozsah první PR | zúžen na 4c-1 (kap. 0, [Q 1]) |

---

## 14. Odchylky implementace a ruční průchod (15. 12. 2026)

**Odchylky od návrhu:**

| Návrh | Implementace | Důvod |
|---|---|---|
| `Jadro` = fasáda nad `PokladnaCore` | `Jadro` je rozhraní, `JadroCore` adaptér; mezi `StavRelace` a VM vrstva `ZdrojJadra`/`StavJadra`; `HotovaTrzba` místo `NovaTrzba`, `CtenaPokladna` místo `Pokladna` | `PokladnaCore`, `NovaTrzba`, `Pokladna` mají `internal` konstruktory → VM by v `shared` nešly testovat ([REQ 13]); mapování `JadroCore` žádný test nepokrývá |
| trasa `Blokace` | není; karty chyb ukazuje `Start` a `Prodej` | jednodušší graf |
| `ProdejRelace.vykonej(op): ProdejVysledek<T>` | generické `suspend (ProdejPristup) -> T`; CE při živém scope → `Nejasny`, při zrušeném se propustí | výjimka z `core` mimo zrušení nesmí nechat stav `Probiha` |
| chip `POCATECNI` = „Zjišťuji stav…“ | zelená jen s `posledniPrijeti != null`, jinak neutrální „Nic nečeká“ | `StavFronty` nerozliší počáteční a klidnou prázdnou frontu ([REQ 14]); na Motorole svítilo „Zjišťuji“ trvale |
| `RucniOdeslani` ve VM | Koin `single` v aplikačním scope, sdílený Potvrzením a Stavem EET | cooldown a průchod nesmí zrušit odchod z obrazovky |
| „Nastavit čas“, „Aktualizovat aplikaci“ jako tlačítka | jen text | platformní intent / odkaz do obchodu – další PR |
| `ModulyProstredi.kt` podle `32` 8a.2 | navíc `PlatformaDb` + `modulPlatformyDb()` a `platformniModulPovoleno(stav, …)` (hradlo Povoleno testované), guard `otevri()` ve stavu `Otevreno` vrací existující `Ok`; Android `startPokladnaDi(app, dodatecneModuly)` | `modulyGrafu` nezná platformu; test hradla (bezpecak) |
| P8 | allowlist řádků release sady, zákaz `sourceSets`/`srcDir`/`src/debug` v `androidApp/build.gradle.kts`, povoleno i `src/testDebug/**`; kontrola dexu: přesná shoda `…vyvoj.VyvojovaPlatformaKt`; CI pouští `:androidApp:testDebugUnitTest` | nálezy oponenta a bezpecaka (obejití prefixem) |
| popisek pod ikonou = `app_name` | `MainActivity` `android:label` = „Pokladna“ (rozhodnutí autora); „Stánková pokladna“ zůstává `app_name` | dlouhý název se v launcheru zkracoval |

**Nové požadavky:** [REQ 13] `core`: veřejná testovací továrna / `testFixtures` pro `NovaTrzba` a `Pokladna`. [REQ 14] `core` `StavFronty`: příznak `prepocteno` (rozlišit počáteční stav). [REQ 6] platí dál (`celkem` v `NovaTrzba`/`posledniTrzba` – Potvrzení dohledané tržby nemá částku). [REQ 7] (seznam a zásah u odmítnutých tržeb) je podmínkou ostrého provozu – v 4c-1 jen „Pošlete log podpoře“.

**Ruční průchod Motorola moto g06 (debug, playground, 15. 12. 2026):** onboarding (odpovědnost → import `.p12` → EIČ předvyplněný z certifikátu) · prodej 410 Kč (předvolby + volná částka, Přijato 500 → Vrátit 90) → „Přijato (test)“ do 1 s, auto-zavření, chip zelený · offline prodej → „Čeká ve frontě“, chip „1 čeká“, po zapnutí sítě Odeslat nyní → přijato · ukončení procesu hned po potvrzení → tržba uložena, upozornění `PrerusenePokusy`, doslání při startu · tmavý režim, písmo 130 % (nalezené vady rozvržení opraveny, ověřovací průchod viz shrnutí PR) · ikona účtenky v launcheru.

---

## Odkazy

`06` · `12` · `25` · `26` · `27` · `28` · `29` · `31` · `32` kap. 8a · kód: `core/…/PokladnaCore.kt`, `prodej/*`, `fronta/EetFronta.kt`, `cas/StavCasu.kt`, `konfigurace/SpravaCertifikatu.kt`, `Konfigurace.kt`, `Otevreni.kt`, `shared/…/ui/*`, `certifikat/DiagnostikaCertifikatuViewModel.kt`.
