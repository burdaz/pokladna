# 33 – Návrh: UI MVP (první obrazovky, fáze 4)

**Verze 1, 15. 12. 2026 – k schválení autorem.** Autor: `designer`. Jen návrh, žádný kód. Modul `shared` (Compose MP), cíl: co nejdřív **prodej hotově na Motorole** proti skutečnému `core` (playground), iOS se jen kompiluje.

**Vazby:** `06` kap. 3, 4.1, 5, 7, 11 · `12` fáze 4 · `25` kap. 2, 4, 5, 6, 17 · `28` kap. 2, 5, 8 · `29` kap. 3, 4, 11 · `27` · `31` kap. 5, 6.

**Označení:** **[Q n]** otázka pro autora (kap. 10) · **[REQ n]** požadavek na jinou oblast (kap. 11) · **TODO-F** fake s TODO do doby, než vznikne skutečné rozhraní.

---

## 0. Shrnutí a hranice

**Do tohoto PR (4c):** téma (rozšíření), pruh „TEST – PLAYGROUND“, start a navigace, onboarding (5 kroků), prodej hotově (částka, položky, předvolby), potvrzení se živým stavem EET, indikátor fronty a obrazovka „Stav EET“, pásma `StavCasu`, blokace, import `.p12` (využije logiku `DiagnostikaCertifikatuViewModel`, ne její obrazovku).

**Mimo (jiné sessions / PR):** QR a účtenka (`qr/`, `uctenka/`), schéma `predvolba`/`uzaverka` (`predvolby/`, `uzaverka/`), historie a storno, export a záloha, dialog klonu a volba Z v produkci, skutečný trezor, `Hodiny`, WorkManager (PR 7). UI z nich dostane jen **místa v rozvržení** (tlačítko QR a „Účtenka“ neaktivní) a **TODO-F rozhraní** (kap. 4.3).

**Zásady (`06` kap. 3) → rozhodnutí:**

| Zásada | Důsledek v návrhu |
|---|---|
| prodej na 2–3 ťuknutí | částka → **Hotově** → potvrdit → potvrzení; předvolba: 1 ťuk = 1 položka |
| UI nikdy nečeká na EET | `prodejHotove` vrací po commitu; stav EET se jen **pozoruje** (`stavTrzby`) |
| fronta viditelná a nenápadná | jeden chip v horní liště; barva jen při potřebě zásahu |
| venku na slunci | text ≥ 7:1 (jako dnes `KontrastTest`), tlačítka ≥ 56 dp, hlavní akce 64 dp (`hlavniAkceVyska`) |
| jedna ruka | primární akce ve spodní třetině, číselník dole, horní lišta jen informace |

---

## 1. Obrazovky a tok

### 1.1 Navigační graf (Navigation Compose, `@Serializable` trasy v `ui/navigation/Trasy.kt`)

```
PokladnaApp
 ├─ StavStartu.Zablokovano ──► ChybaProstredi            (beze změny, bez navigace)
 └─ StavStartu.Povoleno ──► PlaygroundPruh (jen jeLadici) + PokladnaNavHost
        Start ──┬──► Onboarding(krok)      pokladna == null  nebo  chybí certifikát (PRODUKCE)
                ├──► Blokace(duvod)        jádro nejde otevřít (kap. 2.1)
                └──► Prodej                hotovo
        Prodej ─────► Potvrzeni(trzbaId) ──► Prodej (Nový prodej / auto-zavření)
        Prodej ─────► StavEet ─────► Onboarding(CERTIFIKAT)   (výměna certifikátu)
        Prodej ─────► Nastaveni ─────► Diagnostika (jen jeLadici, trasa v release není – R22)
```

- `Domu` (`DomuRoute`, `DomuViewModel`, `DomuUiState`) se **nahradí** trasou `Start`; položka „Diagnostika“ přejde do `Nastaveni` (jen `jeLadici`). `DomuViewModelTest` se přesune na `NastaveniViewModelTest`.
- Zpět z `Prodej` aplikaci zavře (žádný návrat do onboardingu); `Potvrzeni` nemá „zpět“, jen **Nový prodej** (zabrání návratu na rozpracovaný košík).
- Max. 2 úrovně; žádný bottom navigation v MVP (historie, uzávěrka přibudou jako položky `Nastaveni`/menu).

### 1.2 Start (rozhodovací tabulka `StartViewModel`)

Pojistka prostředí **běží dřív** než jakékoli UI (`provedStart`, `27`); `Zablokovano` nikdy nevytvoří graf s jádrem. `StartViewModel` čte `ZdrojJadra.stav` (kap. 3.1):

| `StavJadra` | Další krok |
|---|---|
| `Otevira` | skeleton „Načítám pokladnu…“ (< 2 s, `06` kap. 11) |
| `Pripraveno` + `konfigurace.pokladna()` = `Ok(null)` | `Onboarding(ODPOVEDNOST)` |
| `Pripraveno` + pokladna existuje + (PRODUKCE ∧ `certifikaty.aktivni()` = `Ok(null)`) | `Onboarding(CERTIFIKAT)` |
| `Pripraveno` + pokladna (+ certifikát, nebo PLAYGROUND) | `Prodej` |
| `Pripraveno` + `pokladna()`/`aktivni()` = `DbNedostupna`/`Chyba` | `Blokace(DB)` (nikdy ne onboarding: chyba čtení ≠ prázdná DB) |
| `Neni(Chybi)` (PRODUKCE, DB neexistuje) | `Onboarding(ODPOVEDNOST)`; DB se založí až po potvrzení odpovědnosti (`zalozAOtevri()` = `Zalozeni.ZALOZIT`) |
| `Neni(…)` ostatní | `Blokace(duvod)` |

Resume onboardingu se **odvozuje ze stavu `core`** (existence pokladny, aktivního certifikátu), ne z příznaku v UI. Potvrzení odpovědnosti se opakuje při každém vstupu do onboardingu (trvalý záznam = [REQ 4]).

---

## 2. Stavy obrazovek a blokace

Princip: **UI nerozhoduje o doméně.** `core` je autorita (typované výsledky); UI jen (a) předem ukáže to, co `core` zveřejňuje ve `StateFlow`, aby obsluha nezačala prodej, který neprojde, (b) správně zobrazí výsledek každého volání.

### 2.1 Jádro nejde otevřít (`OtevreniVysledek` → obrazovka `Blokace`)

| `OtevreniVysledek` / stav | UI | Povolená akce |
|---|---|---|
| `Ok` | dál (kap. 1.2) | – |
| `Chybi` (PRODUKCE) | onboarding | pokračovat |
| `NedostupnaDoOdemceni` (iOS) | „Odemkněte telefon a otevřete aplikaci znovu“ | Zkusit znovu |
| `Poskozena(odlozenySoubor, …)` | „Databáze se poškodila a byla odložena. Neodeslané tržby mohou být v odložené kopii.“ červeně | **Sdílet log** (`SdileniLogu`), podpora; žádné „vymazat“ |
| `ChybaIo(kod, cekaPriznak)` | „Úložiště nedostupné (kód N)“ | Zkusit znovu; u `cekaPriznak` jen text (výslovné odložení = PR 7, `22` kap. 15) |
| `NovejsiSchema`, `MigraceSelhala` | „Data jsou novější / migrace selhala. Neodinstalovávejte aplikaci.“ | Sdílet log |
| `NesouladProstredi`, `NesouladRezimu`, `NevhodnaPlatforma`, `NeocekavanaChyba` | obecná chyba s kódem (jen typ, bez cest) | Sdílet log |
| produkční `ZdrojJadra` dosud neexistuje (před PR 7) | „Aplikace ještě není připravena k ostrému provozu“ | žádná (fail-closed, kap. 4.2) |

### 2.2 Připravenost prodeje (`PripravenostProdeje`, čistá funkce nad `StateFlow`y; první shoda shora rozhoduje)

Vstupy: `zdravi`, `rozhodnutiZarizeni`, `upozorneni`, `cas`, `fronta.stav`, `konfigurace.pokladna()`, `certifikaty.aktivni()`. Funkce **nic nevolá**, jen třídí – testovatelná v `commonTest`.

| # | Stav `core` | UI na obrazovce Prodej | Hotově | Poznámka |
|---|---|---|---|---|
| 1 | `zdravi` = `POSKOZENA` / `ZAVRENA` | červená karta „Databáze není dostupná, prodej zastaven“ | zakázáno | Sdílet log |
| 2 | `rozhodnutiZarizeni` ≠ `null` (PRODUKCE) | karta „Zařízení čeká na rozhodnutí (nová DB / jiné zařízení / restart řady)“ | zakázáno | dialog klonu a volba Z **nejsou v tomto PR** → TODO-F obrazovka (text + log); v playgroundu nikdy |
| 3 | `upozorneni` má `TrezorNedostupny(blokuje=true)` nebo `ZnackaNezapsana(blokuje=true)` | karta „Úložiště klíčů nedostupné, prodej čeká“ | zakázáno | core by stejně vrátilo `ZarizeniNeovereno` |
| 4 | `pokladna()` = `Ok(null)` | přesměrování na onboarding | – | |
| 5 | `cas.blokujeProdej` | červená karta „Hodiny telefonu se liší od času FS o N min“ (kap. 2.3) | zakázáno (i QR) | `29` kap. 4.3: ukázat **před** převzetím hotovosti |
| 6 | `OdlozeneDb` v `upozorneni` | červený pruh (trvalý) | povoleno | tržby `CEKA` mohou být v odložené DB |
| 7 | `fronta.stav.blokace` neprázdné | pruh dle kap. 2.5 | **povoleno** | tržba vznikne, první pokus se vynechá; pruh výrazně varuje „nebude evidována včas“ (`06` kap. 5.5) |
| 8 | `cas.pasmo` = `VAROVANI` | žlutý pruh (kap. 2.3) | povoleno | |
| 9 | `NedokoncenaQr`, `PropadlaQrPoRestartu` | pruh „Nedokončená QR platba č. X“ | povoleno | řešení v QR session, zde jen odkaz na TODO-F |
| 10 | vše v pořádku | prázdný stav „Zadejte částku“ | povoleno | |

Po návratu do popředí UI volá `core.prepocitejCas()` (levné; Android přijímače změny času jsou PR 7).

### 2.3 `StavCasu` – pásma a pravidlo 2a

| `StavCasu` | Pruh / karta | Prodej | Akce |
|---|---|---|---|
| `NEOVERENO` (`zivy=false`) | nic; ve Stavu EET řádek „Čas zatím neověřen“ | povolen (core hlídá pravidla 1–6) | – |
| `OK` | nic | povolen | – |
| `VAROVANI` (120–600 s) | žlutý pruh „Hodiny telefonu se liší od času FS o ~N min. Zkontrolujte datum a čas.“ | povolen; po prodeji `VarovaniProdeje.OdchylkaCasu` na potvrzení | Nastavení data a času |
| `KRITICKE` ∧ `blokujeProdej` | červená karta místo číselníku, Hotově i QR zakázáno | **zakázán** | Nastavení času; **Potvrdit za PINem** jen když lze získat token ([REQ 1]) |
| `KRITICKE` ∧ `potvrzeno` | červený pruh „Odchylka potvrzena obsluhou (platí nejvýš 24 h)“ | povolen | – |
| `trzbaNapredS` > 0 | řádek na potvrzení „Čas tržby byl napřed o N s“ | – | – |

- **Nápověda** `NapovedaCasu.z(odchylkaS, nejistotaS)` v `shared` podle `29` kap. 11: „celé hodiny“ (±1 h, ±12 h AM/PM), `a ≥ 23 h` navíc „zkontrolujte datum“; text vždy vede k **automatickému času**, nikdy k opsání času FS (`29` kap. 4.2).
- **Pravidlo 2a + PIN:** dialog „Hodiny telefonu jsou správné, čas FS ne“ (ne „prodávat dál“), pod ním údaje z `NeverohodnyCas.kryje` (čas posledního záznamu, rok). PIN **vynucuje `shared`** (`core` ne, `29` kap. 19). PIN se **nenabízí**, když `NeverohodnyCas.potvrzeni == null` (nepotvrditelné pravidlo 4). U `OVERIT_DATUM` obsluha opíše dnešní datum. Po `potvrdCasTelefonu` návrat na Prodej s **nedotčeným košíkem**; Hotově se stiskne znovu (žádná skrytá akce po PINu).
- **PIN v tomto PR:** rozhraní `OvereniObsluhy` (kap. 4.3); produkční vazba **není**, potvrzení 2a je v release nedostupné (fail-closed), v debugu fake [Q 2].

### 2.4 Varování FS a chyba 4 – nezaměňovat

| Co | Zdroj | UI |
|---|---|---|
| Hodiny telefonu × čas FS | `StavCasu` | pruhy z kap. 2.3 |
| **Varování FS 4 / 5** u přijaté tržby | `StavEetTrzby.Potvrzena.varovani`, `StavCasu.varovaniFs` | **jen** řádek na potvrzení / ve Stavu EET: prostý text FS (nedůvěryhodný vstup) + vlastní věta podle kódu. Varování 5 (`dat_trzby` před minimálním datem nebo velmi stará tržba) **nesmí** vyvolat pruh o hodinách (`29` kap. 11, D8): „FS upozornila na datum tržby. Tržba je přijata.“ |
| **Odmítnutí s kódem 4** (certifikát) | `Blokace.CERTIFIKAT_ODMITNUT`, `StavEetTrzby.Ceka` s `kod = 4` | červená karta „FS odmítla certifikát. Odesílání čeká na nový certifikát.“ → **Importovat certifikát** |

### 2.5 Fronta EET (`StavFronty`) – kde a jak

| Místo | Co ukáže |
|---|---|
| **Chip v horní liště Prodej** (vždy) | `cekajici = 0 ∧ blokace = ∅` → malá zelená tečka + „Odesláno“; `cekajici > 0` → „N čeká“ (neutrální); `po24h > 0` → žlutě „N čeká přes 24 h“; `po48h > 0 ∨ odmitnute > 0 ∨ blokace ≠ ∅` → červeně; `aktivni = Bezi` → jemná animace; `Neaktivni(duvod)` → červeně „Odesílání vypnuto“. Ťuk → `StavEet` |
| **Potvrzení** | stav **této tržby** (`stavTrzby(id)`) + chip |
| **Stav EET** | souhrn čísel, `lhuty`, `hlavniBlokace` s lidským textem a akcí, `posledniPrijeti`, `backoffDoMs`, `opakovana8`, `opakovanaChybaSite`, řádek `StavCasu`, **Odeslat nyní** |
| **Pruh na Prodej** | jen při `blokace ≠ ∅`, `po24h > 0`, `opakovana8 > 0` (postup dle `26` D1 odkazem na Stav EET) |
| Onboarding | nezobrazuje se |

`Blokace` → text a akce (`hlavniBlokace` = nejnižší priorita; ostatní jako seznam):

| `Blokace` | Text | Akce |
|---|---|---|
| `PROSTREDI_NEPOVOLENO` | „Odesílání je v této instalaci zastavené.“ | žádná (`NelzeUvolnit`); sdílet log |
| `CERT_NEPOUZITELNY` | „Certifikát chybí nebo vypršel.“ | **Importovat certifikát** (zásah nelze) |
| `PODPIS` | „Podpis se nepodařil. Zkusí se znovu v HH:MM.“ (`podpisAutomatPo`) | Importovat certifikát · **Zkusit teď** (`uvolnitBlokaci`) |
| `CERTIFIKAT_ODMITNUT` | kap. 2.4 (kód 4) | Importovat nový certifikát · Zásah |
| `ODPOVED_PROSTREDI` | „Odpověď FS nebyla rozpoznána.“ | Aktualizovat aplikaci · Zásah |
| `SYSTEMOVA` | „FS opakovaně odmítá zprávu (systémová chyba).“ | Aktualizovat aplikaci · Zásah · Sdílet log |
| `EIC` | „FS odmítla EIČ (kód 6). Zkontrolujte údaje pokladny.“ | Údaje pokladny (úprava) · Zásah |

Zásah `uvolnitBlokaci(b)` je **globální** (`28` kap. 5.1) – dialog to řekne („uvolní všechny blokace odesílání“); `ZasahVysledek.NelzeUvolnit` / `NeniCo` / `Chyba` mají vlastní hlášku, nikdy tichý neúspěch.

### 2.6 Výsledky prodeje (`ProdejVysledek<NovaTrzba>` → UI)

| Výsledek | UI |
|---|---|
| `Ok(NovaTrzba)` | `Potvrzeni(trzbaId)`; `varovani` jako řádky (kap. 5.3) |
| `ZarizeniNeovereno(duvod)` | karta dle `DuvodBlokaceProdeje` (řádky 2–3 kap. 2.2) |
| `NeverohodnyCas(duvod, potvrzeni, ocekavanyCas, kryje)` | karta času; PIN dialog jen s `potvrzeni ≠ null` (kap. 2.3); jinak „Zkontrolujte datum a čas telefonu“ + Nastavení času |
| `RestartRady` | karta „Řada dokladů se musí restartovat“ → TODO-F (volba Z) |
| `Nenakonfigurovano` | onboarding |
| `JenOvereni` | chyba programu (v debugu/produkci nenastane), jen log |
| `NeplatnyVstup(chyba)` | zvýraznění pole (`SoucetPolozek`, `Polozka(index)`, `CastkaMimoRozsah`, `PrilisPolozek`, `Doplnek`) – signál chyby UI, ne uživatele |
| `NeplatnaData`, `RadaVycerpana` | karta „Prodej nelze dokončit“ + log |
| `DbNedostupna`, `Chyba` | **nejasný výsledek** (kap. 3.3): „Ověřuji, zda se prodej uložil…“ |

---

## 3. Napojení na `core`

### 3.1 Vrstva `jadro/` (v `shared`, jediné místo, které zná `PokladnaCore`)

```kotlin
interface ZdrojJadra {                         // produkce (PR 7) a playground (tento PR) = dvě implementace
    val stav: StateFlow<StavJadra>
    suspend fun otevri()                       // OtevreniParametry → PokladnaCore.otevri(p)
    suspend fun zalozAOtevri()                 // PRODUKCE po potvrzení odpovědnosti: Zalozeni.ZALOZIT
}
sealed interface StavJadra { Otevira; Pripraveno(val jadro: Jadro); Neni(val duvod: DuvodNeni) }

interface Jadro {                              // úzký pohled pro VM (fakeovatelný; PokladnaCore je třída s internal konstruktorem)
    val prostredi: EetEnvironment
    val prodej: ProdejService;  val konfigurace: KonfiguracePokladny;  val fronta: EetFronta
    val cas: StateFlow<StavCasu>;  val zdravi: StateFlow<ZdraviDb>
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>;  val upozorneni: StateFlow<List<UpozorneniPriOtevreni>>
    val certifikaty: SpravaCertifikatu         // core.spravaCertifikatu(klice)
    fun prepocitejCas();  fun potvrd(u: UpozorneniPriOtevreni)
}
```

`PokladnaCoreJadro(core, klice: SpravaKlicu)` je tenký adaptér (delegace na `PokladnaCore.prodej`, `.konfigurace`, `.fronta`, `.cas`, `.zdravi`, `.rozhodnutiZarizeni`, `.upozorneni`, `.spravaCertifikatu(klice)`, `.prepocitejCas()`, `.potvrd(u)`). Mapování `OtevreniVysledek` → `DuvodNeni` je 1:1 s tabulkou 2.1. Všechny ostatní typy jsou rozhraní `core`, takže VM jdou testovat s fake.

### 3.2 Co volá který ViewModel

| ViewModel | Stav | Volá |
|---|---|---|
| `StartViewModel` | `Nacita` / `Cil(trasa)` | `ZdrojJadra.stav`, `konfigurace.pokladna()`, `certifikaty.aktivni()` |
| `OnboardingViewModel` (`SavedStateHandle` jen pro krok; **nikdy** heslo, `.p12`, EIČ) | krok + pole + chyby | `ZdrojJadra.zalozAOtevri()`, `nactiVolbuZ(rucne)` → `Volba.navrhZ()`, `konfigurace.zalozPokladnu(volba, udaje, z, OdpovediOnboardingu, potvrzenaVarovani)`; PLAYGROUND `zalozPokladnu(null, udaje, 0, …)`; předvyplnění `UdajePokladny.vychoziIdPokl()` |
| `CertifikatViewModel` | `StavImportu` | `P12Import.nacti` (eet), `certifikaty.importuj(p12, potvrzena)`, `.aktivni()`; **jediný** držitel `NactenyP12` (zavírá ho mimo hlavní vlákno, vzor `DiagnostikaCertifikatuViewModel`) |
| `ProdejViewModel` | `ProdejUiState` (košík, částka, `PripravenostProdeje`, chip fronty, `StavProdeje`) | `ProdejRelace.prodejHotove`, `cas`, `fronta.stav`, `upozorneni`, `PredvolbyZdroj` |
| `PotvrzeniViewModel(trzbaId)` | `PotvrzeniUiState` | `fronta.stavTrzby(id)` (Flow), `fronta.znovuZaradit(id)` u `Odmitnuta`, `fronta.zpracuj(Spoustec.RUCNE)` |
| `StavEetViewModel` | `StavEetUiState` | `fronta.stav`, `cas`, `fronta.uvolnitBlokaci(b)`, `fronta.zpracuj(Spoustec.RUCNE)` |
| `NastaveniViewModel` | `NastaveniUiState` | `konfigurace.pokladna()` / `upravPokladnu`, odkazy |

`CertifikatViewModel` je **skutečný** import přes `SpravaCertifikatu.importuj` (diagnostika zůstává beze změny; klíč ukládá `core`, ne UI). Mapování `ImportVysledek`: `Aktivovan` → další krok (`info` jako poznámka); `VyzadujePotvrzeni(varovani, neodeslanychJinyEic)` → dialog s větou pro každé `VarovaniCertifikatu` (potvrzená se **sjednocují** při opakovaném volání); `Odmitnut(DuvodOdmitnutiImportu)` → srozumitelná věta (vadný soubor/heslo, prošlý, `JesteNeplati` → „zkontrolujte datum a čas telefonu“, jiné prostředí, …); `KlicNedostupny` → „Zkuste znovu po odemčení“; `UlozeniSelhalo`/`OvereniPodpisuSelhalo`/`Neaktualni`/`Chyba` → obecná chyba + Zkusit znovu; `DbNedostupna`/`Zavreno` → blokace.

### 3.3 Prodej ve scope nezávislém na obrazovce (`ProdejRelace`) a obnova

Požadavek `25` kap. 17 / `12` fáze 4: zrušení obrazovky nesmí přerušit prodej ani vést k dvojímu prodeji.

```kotlin
// Koin: single(named("aplikace")) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
class ProdejRelace(private val zdroj: ZdrojJadra, private val scope: CoroutineScope /* aplikační */) {
    val stav: StateFlow<StavProdeje>   // Volny | Probiha | Hotovo(NovaTrzba) | Selhal(ProdejVysledek) | Nejasny
    fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere, doplnek: Doplnek?)  // neblokuje, ignoruje při Probiha
    fun potvrdCas(token: TokenPotvrzeni)    // po PINu
    fun novy()                              // Hotovo/Selhal → Volny
}
```

1. **Jeden prodej najednou** (`Mutex`; Hotově zakázané při `Probiha`, žádný dvojitý tap).
2. **Před spuštěním** se přečte `posledniTrzba()` → `zakladId`. Selže-li čtení (`DbNedostupna`/`Chyba`), prodej se **nezačne** („Nelze ověřit stav úložiště“).
3. `prodej.prodejHotove(…)` běží v aplikačním `scope`; `ProdejViewModel` jen sbírá `stav`. Zavření obrazovky, otočení či zamčení telefonu prodej nezruší.
4. `Ok` → `Hotovo`. Výsledky, po nichž `core` zaručuje, že tržba nevznikla (`ZarizeniNeovereno`, `NeverohodnyCas`, `RestartRady`, `Nenakonfigurovano`, `JenOvereni`, `NeplatnyVstup`, `NeplatnaData`, `RadaVycerpana`) → `Selhal`.
5. **Nejasný výsledek** = `Chyba`, `DbNedostupna` nebo výjimka z volání: relace zavolá `posledniTrzba()`. `id ≠ zakladId` → tržba vznikla, jde se na `Potvrzeni` (poznámka „Prodej byl uložen“); `id = zakladId` → nevznikla, `Selhal` s možností zopakovat; čtení selhalo → `Nejasny`: karta „Nejde ověřit, zda se prodej uložil“ s **Ověřit znovu**, nový prodej zakázán, dokud se nevyřeší.
6. **Po restartu procesu** (stav v paměti zaniká) ukazuje `Prodej` vždy kartu **Poslední tržba** (`posledniTrzba()`: číslo dokladu, čas) s ťukem na `Potvrzeni`; obsluha před opakováním vidí, zda se prodej uložil.
7. Odeslání zařazuje `core` samo po commitu (`PoVznikuTrzby`); UI neposílá nic. **Odeslat nyní** = `fronta.zpracuj(Spoustec.RUCNE)` také v aplikačním scope (zrušení obrazovky průchod nezruší, `28` kap. 6.1).

`ProdejViewModel` skládá `NovaPolozka` z košíku: `mnozstviTisicin = ks × 1000`, `cenaCelkem = ks × cena` (**jen celá množství**, takže UI žádné zaokrouhlení nepočítá). Prodej jen částkou = jedna položka s výchozím popisem (`06` kap. 5.3, TODO-F `NastaveniProdeje.vychoziPopis`). `celkem` = součet položek; `core` shodu kontroluje (`ChybaVstupu.SoucetPolozek`).

**Hotově a vrácení:** „Přijato“ je volitelné; `vratit = přijato − k_zaplaceni` se jen **zobrazí**. Zaokrouhlení na celé Kč počítá `core` (`Doplnek.Zaokrouhleni`); UI při haléřovém součtu předá `Doplnek.Zaokrouhleni` a pro náhled používá `internal zaokrouhliNaKc(Halere)` (polovina od nuly) s testem proti příkladům `06` kap. 5.1 – [REQ 2] žádá veřejnou funkci v `core`. Spropitné (`Doplnek.Spropitne`) v 4c není.

---

## 4. Fake do PR 7 a jeho izolace od produkce

### 4.1 Co je skutečné a co fake v debugu (playground) na Motorole

| Součást | Debug (PLAYGROUND) v tomto PR | Produkce |
|---|---|---|
| `UlozisteDb` | **skutečné** (`ulozisteDb(context)`, soubor DB playgroundu) | PR 7 |
| `PokladnaCore.otevri`, prodej, fronta, čas | **skutečné** (`core`) | PR 7 |
| `SpravaKlicu`, `UlozisteKlicu` | **skutečné** (`SpravaKlicuPlatforma`, AndroidKeyStore) – import `.p12` playgroundu je reálný | PR 7 |
| `EetOdesilacFactory` | **skutečný** (Ktor, playground FS, jen z ČR) | PR 7 |
| `ZarizeniTrezor` | **fake** `DemoTrezor` (v paměti; po restartu prázdný – v PG se nekontroluje, `overZarizeniProProdej` PG přeskakuje) | PR 7 |
| `Hodiny` | **fake** `DemoHodiny` (`Clock.System` + `TimeSource.Monotonic`, `monotonicVcetneSpanku = false` ⇒ `StavCasu.zivy = false`, pravidlo 2a se v debugu neuplatní) | PR 7 (`shared/androidMain`) |
| `PlanovacOdesilani` | **fake** `DemoPlanovac` (no-op; odeslání po prodeji a **Odeslat nyní** fungují přes scope; doslání na pozadí = PR 7) | PR 7 |
| `OvereniObsluhy` (PIN) | **fake** `DemoPin` (přijme libovolné 4 číslice, v UI označeno) | **bez vazby** → akce s PINem nedostupné [Q 2] |
| `PredvolbyZdroj`, `NastaveniProdeje`, `UdajeUctu` (IBAN) | **TODO-F** v paměti | `predvolby/`, `qr/`, `uctenka/` |

Pojmenování: vše `Demo*` v balíčku `…pokladna.jadro.demo`, aby se nekřížilo s třídami PR 7.

### 4.2 Mechanismus, který zaručí, že fake nikdy neuvidí produkce

Čtyři nezávislé vrstvy (fail-closed jako `27`):

1. **Graf Koinu:** `modulyGrafu(Povoleno)` přidá `playgroundJadroModul` **jen** při `stav.overene.prostredi == PLAYGROUND`; větev PRODUKCE sestaví jen `produkcniJadroModul` (do PR 7: `ZdrojJadraNeni` → karta „není připraveno“). `ZdrojJadra` má v každém grafu **právě jednu** vazbu.
2. **Konstruktor:** každá třída `Demo*` je `internal`, bere `OvereneProstredi` a v `init` má `require(overene.prostredi == EetEnvironment.PLAYGROUND)`. Vytvoření v PRODUKCI vyhodí hned (nikdy tiché použití).
3. **Core:** `OtevreniParametry` už dnes odmítá `RezimDb ≠ PLNY` mimo PLAYGROUND a v PRODUKCI `PokladnaCore` vyžaduje rozhodnutí o zařízení z trezoru – `DemoTrezor` by v PRODUKCI neprošel.
4. **Test (`JadroIzolaceTest`, commonTest, povinný):** (a) graf z `modulyGrafu(vyhodnot(VstupyPojistky(false, ID_PRODUKCE)))` **neobsahuje** žádnou definici typu z `jadro.demo`; (b) `DemoTrezor` s produkčním `OvereneProstredi` vyhodí `IllegalArgumentException`; (c) `Zablokovano` nevytvoří `ZdrojJadra` (styl `ProvedStartTest`). Navíc kontrola v CI ([REQ 5]): importy `jadro.demo.*` jen z `jadro/demo/`.

### 4.3 Minimální fake rozhraní (snadná výměna)

```kotlin
// predvolby/PredvolbyZdroj.kt   TODO-F: nahradí schéma „predvolba“ (session Schéma, uzávěrka, export)
interface PredvolbyZdroj { val predvolby: StateFlow<List<Predvolba>> }
data class Predvolba(val id: Long, val nazev: String, val cena: Halere)      // DemoPredvolby: 6 položek

// prodej/NastaveniProdeje.kt    TODO-F: výchozí popis (06 kap. 5.3), auto-zavření potvrzení (výchozí 10 s)
interface NastaveniProdeje { val vychoziPopis: String; val potvrzeniZavritZaS: Int }

// onboarding/UdajeUctu.kt       TODO-F: IBAN + zpráva pro SPAYD; skutečný tvar určí session „QR SPAYD“
interface UdajeUctu { suspend fun uloz(iban: String, zprava: String?); val ucet: StateFlow<String?> }

// bezpecnost/OvereniObsluhy.kt  PIN vynucuje shared (29 kap. 19)
interface OvereniObsluhy { val dostupne: Boolean; suspend fun over(ucel: UcelPinu): Boolean }
enum class UcelPinu { POTVRZENI_CASU, STORNO, NASTAVENI }
```

Konvence: rozhraní v balíčku **cílové oblasti**, `Demo*` v `jadro/demo/`. Session, která skutečné rozhraní vytvoří, nahradí **jen** vazbu v Koin modulu a případně typ; VM se mění jen v adaptéru.

---

## 5. Wireframy (textové)

Tlačítka ≥ 56 dp, primární 64 dp (`PokladnaTheme.rozmery`), okraje 16 dp. Pruh TEST – PLAYGROUND je nad vším (kap. 6.3).

### 5.1 Prodej (`Prodej`)

```
┌──────────────────────────────────────┐
│ TEST – PLAYGROUND  (jen debug)       │  jantarový pruh, černý text
├──────────────────────────────────────┤
│ MOBIL-K7M3               ●  Odesláno │  horní lišta: chip fronty → Stav EET; ⚙ Nastavení
│ ⚠ Hodiny se liší o ~4 min   [Nastavit]│  pruh jen při potřebě (kap. 2.2–2.3)
├──────────────────────────────────────┤
│ Poslední tržba 2710000123 · 14:32 ›  │  karta (kap. 3.3 bod 6)
│ Položky                              │
│  Med květový 500 g   2 × 180   360 Kč│  odebrat: dlouhý stisk / ⌫
│  Propolis kapky      1 ×  90    90 Kč│
│ [Med 500 g][Propolis][Svíčka][+ jiná]│  předvolby: chips ≥ 56 dp, 1 ťuk = +1 ks
│                   K zaplacení        │
│                   450,00 Kč          │  headline, tabular číslice
│ ┌───┬───┬───┐                        │
│ │ 7 │ 8 │ 9 │  číselník: celé Kč, „,“ pro haléře (klávesa ≥ 56 dp)
│ │ 4 │ 5 │ 6 │
│ │ 1 │ 2 │ 3 │
│ │ , │ 0 │ ⌫ │
│ └───┴───┴───┘                        │
│ ┌──────────────┐ ┌─────────────────┐ │
│ │ QR (připravu-│ │   HOTOVĚ  450 Kč│ │  QR neaktivní; Hotově 64 dp, vpravo (palec)
│ │ jeme)        │ │                 │ │
│ └──────────────┘ └─────────────────┘ │
└──────────────────────────────────────┘
```

Číselník zadává „volnou položku“ (název = výchozí popis); předvolby a volná částka se sčítají do košíku. Při `Probiha` je Hotově nahrazeno „Ukládám…“ (typicky < 300 ms); nikdy se nečeká na síť. **Hotově** otevře **bottom sheet**: `K zaplacení`, volitelné `Přijato` (rychlé 100/200/500/1000 + přesně), `Vrátit: N Kč`, přepínač „Zaokrouhlit na Kč“ (výchozí zapnuto při haléřích), velké **Potvrdit hotově**. Tedy ťuk 1 = Hotově, ťuk 2 = Potvrdit (vrácení volitelné).

### 5.2 Blokace času (nahrazuje číselník, dolní tlačítka zakázána)

```
│ ┌────────────────────────────────┐ │
│ │ ⛔ Prodej je zastaven           │ │  errorContainer; ikona + text (ne jen barva)
│ │ Hodiny telefonu se liší od času │ │
│ │ FS asi o 14 min (napřed).       │ │
│ │ Je to celá hodina? Zkontrolujte │ │  nápověda z odchylkaS (kap. 2.3)
│ │ časové pásmo a AM/PM.           │ │
│ │ [ Otevřít nastavení data a času ]│ │  64 dp
│ │ [ Potvrdit za PINem ]            │ │  jen s tokenem
│ └────────────────────────────────┘ │
```

### 5.3 Potvrzení (`Potvrzeni`)

```
│ ✔  Prodáno                    450,00 Kč │
│    Doklad č. 2710000123 · 14:32         │
│ ┌────────────────────────────────────┐ │
│ │ EET: ⏳ Čeká na odeslání            │ │  živě z stavTrzby (tabulka níže)
│ │ Prodej je uložen, odešle se sám.   │ │
│ └────────────────────────────────────┘ │
│ ℹ Datum tržby je před 1. 1. 2027 …      │  jednorázová `VarovaniProdeje`, každé vlastní věta
│ [ Účtenka ]   (neaktivní, TODO)         │
│ [        NOVÝ PRODEJ  (za 10 s) ]       │  64 dp; odpočet se zastaví po dotyku a při varování/chybě
```

`StavEetTrzby` → řádek:

| Stav | Text | Barva | Navíc |
|---|---|---|---|
| `Ceka`, `odesilaSe` | „Odesílá se…“ | neutrální, progress | – |
| `Ceka`, `pokusu = 0` / `dalsiPokusPo` | „Čeká na odeslání – prodej je uložen“ | neutrální | **Odeslat nyní** |
| `Ceka`, `lhuta = VAROVANI_24H` | „Neodesláno přes 24 h“ | žlutá | Odeslat nyní, Stav EET |
| `Ceka`, `lhuta = KRITICKE_48H` | „Neodesláno přes 48 h – odesílá se dál“ | červená | Stav EET |
| `Ceka`, `kod = 4` / blokace | text dle kap. 2.4/2.5 | červená | akce blokace |
| `Potvrzena` | „Evidováno ✔ POK ab12…“ (zkrácený; POK = dřívější „FIK“) | zelená | varování FS jako prostý text |
| `Odmitnuta(kod, duvod, lhuta)` | „FS tržbu odmítla (kód N)“ + věta dle kódu | červená | **Zařadit znovu** (`znovuZaradit`), Stav EET; storno až v historii |
| `Neexistuje` | „Tržbu se nepodařilo najít“ | červená | Sdílet log (chyba programu) |

Auto-zavření se **nikdy** nespustí při `Odmitnuta`, červeném stavu, varování ani `Nejasny`.

### 5.4 Onboarding (jedna `OnboardingScreen`, 5 kroků, „Krok 2 z 5“, dole vždy 1 hlavní akce)

```
1 ODPOVĚDNOST          2 ÚDAJE                       3 CERTIFIKÁT
┌─────────────────┐   ┌──────────────────────┐   ┌──────────────────────────┐
│ Než začnete     │   │ Jméno / obch. jméno  │   │ Certifikát (.p12)        │
│ Aplikace je     │   │ [..................] │   │ [ Vybrat soubor ]        │
│ nástroj, …      │   │ EIČ (DIČ)            │   │ Heslo  [••••••••]        │
│ odpovědnost za  │   │ [CZ........]  ⚠      │   │ [ Načíst ]               │
│ evidenci nese   │   │ Evidenční jednotka   │   │ ✔ Platí do 12. 3. 2028   │
│ prodávající.    │   │ [........]  ⚠        │   │   (EIČ shodný / ⚠ jiný)  │
│ ☐ Rozumím       │   │ ID pokladny          │   │ Prostředí: Playground    │
│ [ POKRAČOVAT ]  │   │ [MOBIL-K7M3] (lze)   │   │ [ ULOŽIT A AKTIVOVAT ]   │
└─────────────────┘   │ ─ jen PRODUKCE ─     │   └──────────────────────────┘
                      │ Používali jste aplikaci│
4 TEST                │ dříve? ( ) Ne ( ) Ano │  5 ÚČET PRO QR (lze přeskočit)
┌─────────────────┐   │ [ ULOŽIT ÚDAJE ]     │  ┌──────────────────────────┐
│ Kontrola spojení│   └──────────────────────┘  │ IBAN / číslo účtu        │
│ ✔ certifikát    │                              │ Zpráva pro příjemce      │
│ ✔ pokladna      │                              │ [ HOTOVO – ZAČÍT PRODÁVAT]│
│ ✔ bez blokací   │                              └──────────────────────────┘
│ [ POKRAČOVAT ]  │
└─────────────────┘
```

- **Krok 2:** `UdajePokladny` z polí (mezní doba výchozí). `VarovaniUdaju` (`EIC_KONTROLNI_SOUCET`, `ID_JEDNOTKY_NEPRIDELENA`, `EIC_JINY_NEZ_CERTIFIKAT`) se ukážou jako žlutá potvrzovací věta pod polem a potvrzená jdou v `potvrzenaVarovani`. `ZmenaZVysledek`: `NeplatneUdaje(pole)` → chyba u polí; `VyzadujePotvrzeniUdaju` → dialog; `ZnackaNezapsana`, `ZVycerpano`, `NeverohodnyCas`, `Nepovoleno`, `Zavreno`, `Chyba`, `Neaktualni`, `ZNeniVolne`, `VyzadujePotvrzeni`, `IdPoklMusiBytNove` → karta s vlastní větou. PRODUKCE: otázka „Používali jste aplikaci dříve?“ **bez výchozí odpovědi** (`OdpovediOnboardingu.drivePouzivano`); „Ano“ → pole dříve použité Z / poslední číslo (`RucniVylouceni`), jinak neúplná volba s výslovným potvrzením (`potvrzeniNeuplne`). Z navrhne `Volba.navrhZ()`, obsluha ho nevybírá („Číslo zařízení: 7“).
- **Krok 3:** výběr souboru přes FileKit (jako diagnostika); heslo `CharArray`, po volání vynulované; stav bez tajemství. PLAYGROUND: krok lze **přeskočit** s varováním „tržby se do FS neodešlou“ (prodej `core` stejně povolí, R27). PRODUKCE: povinný.
- **Krok 4:** „test ověřovacím módem“ **nemá API v `core`** [REQ 3]. Do vzniku API krok jen ukáže stav z reálných dat (aktivní certifikát, pokladna, `fronta.stav.blokace`, `StavCasu`); v PLAYGROUNDU řekne, že skutečným testem je první prodej.
- **Krok 5:** `UdajeUctu` (TODO-F; validaci IBAN/čísla účtu dodá QR session). Lze přeskočit (hotově stačí).
- „Zpět“ mění jen zobrazení, ne zapsaná data. Resume dle kap. 1.2.

### 5.5 Stav EET

```
│ ← Stav EET                              │
│ ● Vše odesláno          (nebo ⚠/⛔ věta) │
│ Čeká 2 · Odmítnuto 0 · Přes 24 h 0      │
│ Poslední přijetí: 14:31                  │
│ Hodiny: v pořádku (odchylka 3 s)         │  z StavCasu
│ ┌ Blokace ────────────────────────────┐ │
│ │ ⛔ Certifikát chybí – [Importovat]   │ │
│ └─────────────────────────────────────┘ │
│ [   ODESLAT NYNÍ   ]                     │
```

---

## 6. Téma, texty, pruh playground

### 6.1 Téma (navázat na existující)

`PokladnaTheme` zůstává (světlé i tmavé, bez dynamic color, `KontrastTest`: text ≥ 7:1, outline ≥ 3:1). Přidává se **jen** `PokladnaStavy` (CompositionLocal vedle `PokladnaRozmery`): `ok`/`naOk`/`okContainer`, `varovani`/`naVarovani`/`varovaniContainer` (jantar; Material nemá slot pro „warning“), světlá i tmavá sada. Chyba = existující `error`/`errorContainer`. **`KontrastTest` se rozšíří** o páry stavových barev (stejná mez 7:1). Stav se **nikdy** nevyjadřuje jen barvou (ikona + text).

Nové komponenty (`ui/components/`): `StavovyPruh`, `FrontaChip`, `Cislovnik`, `CastkaText` (tabular číslice), `KartaBlokace`, `PoleSChybou`. `PrimaryActionButton` beze změny.

### 6.2 Texty

Jen `composeResources/values/strings.xml` (čeština), klíče anglicky `snake_case` s prefixy `sale_`, `confirm_`, `eet_`, `block_`, `time_`, `onb_`, `cert_`, `settings_`. VM nevrací hotové věty, jen enum/sealed důvody; text skládá Composable ze `stringResource`. Odhad ~120 klíčů. Texty FS (`VarovaniFs.text`) jen jako **prostý text**, zkrácené (`28` bz 7). Částky formátuje jedna funkce `formatKc(Halere)`.

### 6.3 Pruh „TEST – PLAYGROUND“

V `PokladnaApp`: `Column { if (sestaveni.jeLadici) PlaygroundPruh(); Surface { NavHost } }`; výrazný (černý text na jantarové, ≥ 7:1), nad všemi obrazovkami včetně onboardingu, nejde zavřít, `semantics` „Testovací prostředí“. V release se nevolá (podmínka z `SestaveniInfo`, tedy z pojistky prostředí). Test: `PlaygroundPruhTest`.

---

## 7. Testy

### 7.1 `commonTest` (fake `Jadro`, `ProdejService`, `EetFronta`, `SpravaCertifikatu`, `KonfiguracePokladny`; `StandardTestDispatcher`)

| Test | Ověřuje |
|---|---|
| `PripravenostProdejeTest` | tabulka kap. 2.2 řádek po řádku a **priorita** (poškozená DB nad časem, čas nad frontou) |
| `NapovedaCasuTest` | celé hodiny, ±12 h, ≥ 23 h, nejistota (`29` kap. 11) |
| `StartViewModelTest` | tabulka kap. 1.2 včetně „chyba čtení ≠ onboarding“ |
| `ProdejRelaceTest` | zrušení VM nezruší prodej; dvojitý tap = jeden prodej; **nejasný výsledek**: `Chyba` + `posledniTrzba` s novým id → `Potvrzeni`, se stejným id → `Selhal`, čtení selže → `Nejasny` a nový prodej zakázán; selhání `posledniTrzba` před startem → prodej se nespustí |
| `ProdejViewModelTest` | košík (předvolby, volná částka, mazání), `NovaPolozka`, `celkem` = součet, doplněk, vrácení; Hotově zakázané při každém řádku 2.2; mapování všech větví `ProdejVysledek` (kap. 2.6) |
| `CasProdejTest` | pásma `OK`/`VAROVANI`/`KRITICKE` (blokuje, potvrzeno), `trzbaNapredS`; **varování FS 5 nevytvoří pruh o hodinách** (D8); 2a: PIN jen s tokenem, bez tokenu jen Nastavení; `potvrdCasTelefonu` → košík zachován |
| `PotvrzeniViewModelTest` | každý `StavEetTrzby` (tabulka 5.3), přechod `Ceka` → `Potvrzena` ve Flow, `znovuZaradit`, auto-zavření se při chybě/varování nespustí |
| `FrontaChipTest` | `StavFronty` → chip (barva, text), `Neaktivni` |
| `StavEetViewModelTest` | každá `Blokace` → text a akce, `NelzeUvolnit`/`NeniCo` hlášky, globální dialog zásahu |
| `OnboardingViewModelTest` | kroky, resume ze stavu `core`, mapování `ZmenaZVysledek` (každá větev), potvrzení `VarovaniUdaju`, PRODUKCE „dříve používali“ bez výchozí, PLAYGROUND `zalozPokladnu(null, …, 0, …)`, heslo/`.p12`/EIČ nejsou ve `SavedStateHandle` |
| `CertifikatViewModelTest` | mapování `ImportVysledek` a `DuvodOdmitnutiImportu`, sjednocení potvrzených `VarovaniCertifikatu`, zavření `NactenyP12` v každé větvi (i při zrušení) |
| `JadroIzolaceTest` | kap. 4.2 bod 4 |
| `KontrastTest` (rozšíření) | stavové barvy |
| `KoinVerifyTest` (existující) | nové definice nerozbijí graf |

`@Preview`: Prodej (prázdný, košík, blokace času, varování, fronta červená), Potvrzení (každý stav), kroky onboardingu, Stav EET, `PlaygroundPruh` – světlý i tmavý režim, písmo 1.3×.

### 7.2 Ruční průchod na Motorole (debug)

1. Čistá instalace → pruh TEST – PLAYGROUND, onboarding 1–2 (EIČ s chybným součtem → varování, potvrdit), krok 3 playground `.p12` (heslo nikdy do logu), krok 4, krok 5 přeskočit.
2. Prodej: předvolba ×2 + volná částka → Hotově → přijato 500 → vrátit → Potvrdit; potvrzení projde `Čeká` → `Evidováno` (playground FS, z ČR).
3. **Letadlový režim:** prodej → „Čeká na odeslání“, chip „1 čeká“; po zapnutí sítě **Odeslat nyní** (WorkManager je PR 7).
4. **Ukončit aplikaci hned po Potvrdit** (task switcher) → po startu karta Poslední tržba.
5. Čas: vypnout automatický čas, posun +15 min → pravidla 1–6 `core`; v debugu je `zivy=false`, takže 2a a pásma z kotvy se naplno projeví až s PR 7 `Hodiny` (ověřit pak).
6. Smazat/nepoužitelný certifikát → blokace `CERT_NEPOUZITELNY`; prodej se uloží s varováním „nebude evidována včas“.
7. Tmavý režim, písmo 130 %, venku na slunci, ovládání jednou rukou.
8. iOS: jen sestavení a testy na simulátoru.

---

## 8. Soubory a balíčky

**Nové** (`shared/src/commonMain/kotlin/cz/ok3nko/pokladna/`): `jadro/` (`ZdrojJadra`, `Jadro`, `PokladnaCoreJadro`, `StavJadra`, `ProdejRelace`, `PripravenostProdeje`, `NapovedaCasu`), `jadro/demo/` (`Demo*`, `playgroundJadroModul`), `prodej/` (VM, UiState, Screen, Route, `Cislovnik`), `potvrzeni/`, `staveet/`, `onboarding/` (VM, kroky, `UdajeUctu`), `certifikat/CertifikatViewModel.kt` (vedle diagnostiky), `nastaveni/`, `predvolby/PredvolbyZdroj.kt`, `bezpecnost/OvereniObsluhy.kt`, `ui/components/*`, `ui/theme/PokladnaStavy.kt`, `ui/formaty/FormatKc.kt`.
**Resources:** `shared/src/commonMain/composeResources/values/strings.xml` (rozšíření).
**Testy:** `shared/src/commonTest/…` (kap. 7.1).

**Změna sdílených souborů (minimálně):**

| Soubor | Změna |
|---|---|
| `ui/PokladnaApp.kt` | pruh playground |
| `ui/navigation/Trasy.kt`, `PokladnaNavHost.kt` | nové trasy, `Start` místo `Domu` |
| `ui/domu/*` | přesun do `nastaveni/` |
| `di/AppModule.kt` | `viewModelOf` pro nové VM, `ProdejRelace`, aplikační scope |
| `prostredi/Start.kt` (`modulyGrafu`) | **jeden řádek na větev**: PLAYGROUND `playgroundJadroModul`, PRODUKCE `produkcniJadroModul` |
| `di/PokladnaDi.android.kt`, `.ios.kt` | `single<UlozisteDb>` (`ulozisteDb(context)` / `ulozisteDb()`) – **koordinovat s PR 7** |
| `libs.versions.toml`, `shared/build.gradle.kts` | **beze změny** (Compose, Koin, FileKit už jsou) |
| `core`, `eet` | **nic** (požadavky v kap. 11) |

**Nesahá se:** `shared/androidMain` mimo `PokladnaDi.android.kt`, WorkManager, `Hodiny`, trezor, `printing/`, `certifikat/Diagnostika*`.

---

## 9. Rizika

| # | Riziko | Opatření |
|---|---|---|
| 1 | Souběh s PR 7 (`UlozisteDb`, `Hodiny`, `ZarizeniTrezor`, `PokladnaDi.android.kt`, `modulyGrafu`) | UI vlastní **jen** `playgroundJadroModul` a `Demo*`; PR 7 produkční vazby; kdo se mergne druhý, rebasuje; konflikt omezen na jednu větev `when` |
| 2 | Fake v produkci | kap. 4.2 (4 vrstvy, test) |
| 3 | PIN chybí (2a v release nedostupné) | fail-closed; zbývá oprava hodin – bezpečnější než falešný PIN [Q 2] |
| 4 | Dvojí prodej po nejasném výsledku / pádu | kap. 3.3; zbytek (pád mezi commitem a zobrazením) kryje karta Poslední tržba |
| 5 | Duplicitní pravidlo zaokrouhlení v `shared` | [REQ 2]; do té doby `zaokrouhliNaKc` s testem |
| 6 | Barva jako jediný nosič stavu na slunci | ikona + text + tvar, `KontrastTest` rozšířen |
| 7 | Velké písmo systému rozbije číselník | `heightIn`, scroll nad číselníkem, `@Preview` 1.3× a 2.0× |
| 8 | `NactenyP12` / heslo ve stavu UI | vzor diagnostiky (zavření mimo main, `CharArray`, nic do `SavedStateHandle`); `bezpecak` u PR povinný (certifikát, klíče, oprávnění) |
| 9 | iOS jen kompiluje | testy simulátoru; běh na iPhonu až fáze „iOS release“ |

---

## 10. Otázky pro autora

**[Q 1] Rozsah prvního PR 4c.** Doporučeno **A**.
- **A (Recommended):** onboarding + prodej hotově + potvrzení + Stav EET + blokace a čas (celý tento návrh); QR, účtenka, historie později.
- B: bez onboardingu (v debugu se pokladna založí na pevné údaje), jen prodej + potvrzení – nejrychlejší k prvnímu prodeji, onboarding další PR.
- C: A + `Nastaveni` s úpravou údajů (`upravPokladnu`) a mezní dobou.

**[Q 2] PIN (potvrzení času 2a, později storno).** Doporučeno **A**.
- **A (Recommended):** teď jen rozhraní `OvereniObsluhy`, v debugu fake, v release bez vazby (2a nedostupné, fail-closed); skutečný PIN samostatný PR s `bezpecakem`.
- B: PIN hned (4–6 číslic, hash v trezoru PR 7) – zdrží tento PR.
- C: zámek zařízení (systémová biometrie/PIN telefonu) místo vlastního PINu.

**[Q 3] „Test ověřovacím módem“ v onboardingu** (v `core` nemá API). Doporučeno **A**.
- **A (Recommended):** krok 4 jen kontrola stavu, skutečný test po [REQ 3].
- B: krok vypustit do vzniku API.
- C: [REQ 3] zadat `core` session hned (blokuje onboarding PRODUKCE).

**[Q 4] Trvalý záznam potvrzení odpovědnosti.** Doporučeno **A**.
- **A (Recommended):** zobrazovat při každém onboardingu, trvalý záznam s verzí textu se schématem ([REQ 4]).
- B: jednoduché úložiště nastavení (nová závislost, `bezpecak`).
- C: bez záznamu.

**[Q 5] Auto-zavření potvrzení.** Doporučeno **A**.
- **A (Recommended):** odpočet 10 s jako `06` kap. 5.1, zastaví se dotykem a při varování/chybě.
- B: bez auto-zavření.
- C: nastavitelné hned (`NastaveniProdeje`).

---

## 11. Dopady a požadavky

### 11.1 Požadavky na jiné oblasti

| # | Komu | Požadavek |
|---|---|---|
| [REQ 1] | `core` (`ProdejService`) | Funkce bez vzniku tržby (např. `overCas(): ProdejVysledek<Unit>`) vracející `NeverohodnyCas` s `TokenPotvrzeni`, aby UI mohlo nabídnout PIN **před** převzetím hotovosti (`29` kap. 4.3: nesmí nechat začít prodej při `blokujeProdej`, ale token vzniká jen z výsledku prodeje). Bez toho je PIN potvrzení fakticky mimo MVP. |
| [REQ 2] | `core` | Veřejná čistá funkce zaokrouhlení hotovosti na celé Kč (nebo částka/zaokrouhlení v `NovaTrzba`), aby UI nekopírovalo pravidlo. |
| [REQ 3] | `core`/`eet` | API „test ověřovacím módem“ (`overeni=true`, očekávaná chyba 0), typovaný výsledek, bez tržby. |
| [REQ 4] | schéma / `core` | Záznam potvrzení odpovědnosti (verze textu, čas) při `zalozPokladnu`. |
| [REQ 5] | CI (`tools/ci`) | Kontrola, že `jadro.demo.*` se importuje jen z `jadro/demo/` (vrstva 4.2). |
| [REQ 6] | `core` (`NovaTrzba`) | Volitelně `celkem` v `NovaTrzba`/`posledniTrzba` (karta Poslední tržba po restartu s částkou). |
| [REQ 7] | historie (fáze 4) | Seznam tržeb podle stavu pro `znovuZaraditVse` a detail odmítnutých (Stav EET zatím nabízí `znovuZaradit` jen z Potvrzení). |

### 11.2 Dopady na dokumenty (po schválení, pro dokumentaristu)

| Soubor | Změna |
|---|---|
| `12` fáze 4 | rozdělit na 4c (UI MVP, tento návrh) a navazující PR; odškrtnout Onboarding, Prodej, Potvrzovací obrazovka po implementaci; doplnit [REQ 1–7] |
| `00` | řádek `33` |
| `29` kap. 11, 17 | zapsat [REQ 1] |
| `25` kap. 17 | odkaz na `33` kap. 3.3 (prodej ve scope nezávislém na obrazovce) |
| `11` | ruční checklist Motorola (kap. 7.2) |
| `CLAUDE.md` | beze změny |

---

## Odkazy

`06` · `12` · `25` · `27` · `28` · `29` · `31` · kód: `core/…/PokladnaCore.kt`, `prodej/ProdejService.kt`, `prodej/ProdejVysledek.kt`, `fronta/EetFronta.kt`, `cas/StavCasu.kt`, `konfigurace/SpravaCertifikatu.kt`, `Konfigurace.kt`, `shared/…/ui/*`, `prostredi/Start.kt`, `certifikat/DiagnostikaCertifikatuViewModel.kt`.
