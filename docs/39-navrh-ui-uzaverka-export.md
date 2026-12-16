# 39 – Návrh: UI uzávěrky a exportu CSV (C5, UZ1, EX1)

**Verze 1, 16. 12. 2026 – návrh k review** (`oponent`, `bezpecak`; `kontrolor-eet` jen texty EET v UZ1) a ke schválení autorem. Jen návrh (obrazovky, toky, stavy, rozhraní, testy), žádný kód. Modul `shared` (Compose MP) a malý doplněk `core` (C5). iOS se jen kompiluje.

**Vazby:** `35` v1.2 (kap. 0.1c, 6, 7, 7.7, 9, 16) · `36` v3 (kap. 1 změna plánu 16. 12., 2.0, 3.1–3.2 [Q 3] B, 7) · `33` (kap. 2.5, 2.7, 5) · `38` (historie) · `13` body 23, 24 · `06` kap. 5.6, 10 · `11` (Z12/Z12b) · kód: `core/…/uzaverka/Uzaverky.kt`, `UzaverkyDb.kt`, `core/…/export/Export.kt`, `ExportDb.kt`, `shared/…/jadro/Jadro.kt`, `uctenka/PdfUctenkyAndroid.kt` (vzor souborů v cache).

**Značení:** **[D]** drobnost zvolená doporučenou variantou (k potvrzení autorem) · **[Q n]** otázka autorovi (kap. 10) · **[REQ-UE n]** požadavek na `core` (kap. 6.4).

---

## 0. Shrnutí a doporučení

1. **Tři PR za sebou: C5 (`core`, malý) → UZ1 (uzávěrka) → EX1 (export a připomenutí).** UZ1 a EX1 mění stejné soubory (`Trasy.kt`, `PokladnaNavHost.kt`, `AppModule.kt`, `Jadro.kt`, menu Prodeje), proto ne souběžně.
2. **Uzávěrka je směnová** (`35` [Q3 A]): obrazovka s přepínačem **Směna** (od poslední uzávěrky, k uzavření) a **Dnes** (jen přehled kalendářního dne, nic neukládá). Uzavření jde přes potvrzovací dialog. Hotovost v pokladně je nepovinná. Uzávěrka nic nezamyká.
3. **Roční úplný export:** upozornění na osobní údaje → vygenerovat do paměti → systémový výběr umístění → zápis v režimu `"wt"` → zpětné čtení (nejvýš 64 MiB + 1 B) → `overUlozeny` → stav **Ověřeno**. Sdílení posílá jen kopii z cache. Připomenutí vypne až odpověď obsluhy „uloženo mimo telefon“ ([Q 5]).
4. **FileKit 0.15.0 už v projektu je** (`filekit-dialogs-compose`, `shared/commonMain`; výběr `.p12`, sdílení logu a PDF). Nová závislost tedy nebude. Dialog uloží FileKit, zápis a čtení obstará vlastní platformní třída `SouboryExportu` (kvůli `"wt"`, limitu a ochraně souboru na iOS). Výjimky Z12/Z12b platí na 2 přesných cestách. `filekit_file_paths.xml` a pravidlo M9 dostanou `export-csv/` (rozšíření allowlistu, potřebuje souhlas autora) ([Q 4]).
5. **PIN je odložený.** Dialog s upozorněním na osobní údaje slouží zároveň jako potvrzení obsluhy (`36` [Q 3] B). VM drží zmrazený příkaz `PrikazExportu`, takže U2a později jen obalí `PotvrzeniAkceHost` (`CitlivaAkce.EXPORT`).
6. **Roční připomenutí** se ukáže jako informační pruh na Prodeji, pod kritickými pruhy, s volbami „Exportovat“ a „Za 14 dní“ ([Q 6]).
7. **PR D (roční mazání) není v rozsahu.** UI pro něj připraví stav „Ověřeno“ (podklad mazání podle `35` [Q5 A]) a místo pro akci v kartě roku. Nikde netvrdí „smazáno z telefonu“.
8. **Otázky pro autora: 6** (kap. 10). Odhad: C5 0,5–1 d, UZ1 2 d, EX1 3 d práce agentů.

---

## 1. Rozsah a rozdělení do PR

| PR | Obsah | Závisí na | Agenti (`15`) | Odhad |
|---|---|---|---|---|
| **C5** `core` | [REQ-UE 1–4]: `Uzaverky.podleId`, `SouhrnTrzeb.ocekavanaHotovost`, veřejný `KalendarPraha`, továrny v `TestovaciTovarny`. **`PokladnaCore.kt` se nemění** | – | koder sonnet, tester sonnet, oponent | 0,5–1 d |
| **UZ1** `shared` | menu Prodeje (pokud ho nepřinese U3), Uzávěrka (Směna/Dnes), uzavření, hotovost, seznam a detail uzávěrek | C5 | designer, tester, oponent, **kontrolor-eet** (texty EET, 24/48 h, „nezaevidováno“) | 2 d |
| **EX1** `shared` + CI | `SouboryExportu` (Android, iOS), automat `TokUlozeni`, obrazovka Roky, roční/neúplný/průběžný export, export uzávěrek, sdílení, připomenutí; Z12/Z12b, M9, `filekit_file_paths.xml`, `PRIVACY.md` | UZ1, C5 | designer/koder, **tester opus** (stav Ověřeno je podkladem mazání), oponent, **bezpecak** (soubory, osobní údaje, CI allowlist) | 3 d |

**Varianta B:** rozdělit EX1 na EX1a (Roky, roční export, uložení a ověření) a EX1b (sdílení, neúplný a průběžný export, uzávěrky, připomenutí). Má smysl, jen kdyby diff EX1 přesáhl ~1500 řádků; rozhodne řídicí session při plánování.

**Závislosti a zjištění:**

- **FileKit:** `gradle/libs.versions.toml` obsahuje `filekit = "0.15.0"` s poznámkou, že 0.16+ vyžaduje CMP 1.12. `shared/build.gradle.kts` ho používá v `commonMain` (`implementation(libs.filekit.dialogs.compose)`). `FileKitFileProvider` je v manifestu díky FileKitu, cesty jsou přepsané v `androidApp/src/main/res/xml/filekit_file_paths.xml` (dnes `export-logu/` a `uctenky/`) a hlídá je M9 v `tools/ci/kontrola-manifestu.py`. **Koder ověří v klib 0.15.0 signaturu `rememberFileSaverLauncher`/`FileKit.openFileSaver`** (v novější dokumentaci je `defaultExtension`, v 0.15 nejspíš `extension`) a přístup k `Uri`/`NSURL` z `PlatformFile`.
- **Session 7c je hotová** (manifest, pravidla zálohy, `filekit_file_paths.xml`). Požadavek `35` kap. 16 (`<cache-path name="export-csv" path="export-csv/"/>`) proto půjde v EX1 jako změna existujícího souboru, M9 a samotestu. Manifest se nemění: SAF `ACTION_CREATE_DOCUMENT` oprávnění nepotřebuje.
- **U3 (Historie):** obě větve přidávají vstup na Prodej. Kdo bude první, zavede menu (kap. 2), druhý do něj jen přidá položku. Odkaz z uzávěrky na tržbu vede na `Detail(trzbaId)`, pokud U3 existuje, jinak na `Potvrzeni(trzbaId)`.

**Mimo rozsah:** roční mazání (PR D), záloha a obnova, tisk uzávěrky (tisk odložen), XLSX, PIN (U2a), automatická záloha po uzávěrce (`06` kap. 5.7), odhad „uloženo ve Stažených“ podle URI [D].

---

## 2. Navigace

```
Prodej ─☰─► Menu (bottom sheet): Historie [U3] · Uzávěrka · Export dat · Nastavení
Uzaverka (Směna | Dnes) ──► Uzaverky (seznam) ──► DetailUzaverky(id)
Uzaverka ─Uzavřít─► DetailUzaverky(id, nova = true)        (Zpět → Prodej, popUpTo Uzaverka)
Uzaverka ─nepotvrzená tržba─► Detail(trzbaId) [U3] | Potvrzeni(trzbaId)
Uzaverka ─OtevrenaRezervace─► QrPlatba(poradCis)
Export(rok?) ──► sheet Období · Uzaverky (export uzávěrek) · StavEet / Prodej (řešení překážek)
Prodej ─pruh připomenutí─► Export(rok)
```

- **Nové trasy** (`Trasy.kt`): `Uzaverka`, `Uzaverky`, `DetailUzaverky(id: Long, nova: Boolean = false)`, `Export(rok: Int? = null)`. V argumentech jsou jen id a rok, nikdy URI ani částky.
- **Vstup [Q 1]:** na Prodeji nahradí ikona ☰ dnešní ⚙ a otevře bottom sheet se čtyřmi velkými řádky. Lišta zůstává stejně široká (chip se nezúží) a Nastavení je o jedno ťuknutí dál.
- **Připomenutí:** pruh na Prodeji (kap. 5) a tečka u ☰ a u řádku „Export dat“, dokud připomenutí platí.
- **JEN_OVERENI** (vývojářský režim): položky Uzávěrka a Export se nezobrazí. Kdyby přesto přišel výsledek `JenOvereni`, ukáže se obecná hláška (kap. 3.4, 4.7).

---

## 3. Uzávěrka (UZ1)

### 3.1 Obrazovka

- **Přepínač Směna | Dnes**, výchozí Směna [D].
  - **Směna** = `navrh()`. Nejdřív proběhne pokus o doslání, který trvá až 15–25 s (`35` kap. 0.1c), mezitím se ukáže stav „Odesílám čekající tržby…“ s indikátorem. Tlačítko „Přeskočit“ nebude [D]: přerušení běžícího pokusu nic neurychlí.
  - **Dnes** = `prehledDne(ted)`, pod obsahem věta „Jen přehled, nic se neukládá.“
- **Hlavička Směny:** „Od poslední uzávěrky 15. 12. 18:05“ (`vytvoreno` předchozí; bez ní „Od začátku evidence“) a pod tím období tržeb `casOd–casDo`.
- **Akce dole v zóně palce:** **Uzavřít směnu** (64 dp) a sekundárně „Uzávěrky“ (seznam).

### 3.2 Obsah (`SouhrnTrzeb`, `35` kap. 6.2)

| Řádek | Zdroj | Text a pravidlo |
|---|---|---|
| Prodeje | `pocetProdeju`, `prodejHotove`, `prodejQr` | „23 prodejů · hotově 4 200 Kč · QR 1 230 Kč“ |
| Storna | `pocetStoren`, `stornoHotove`, `stornoPrevod` | „2 storna · z pokladny −80 Kč · převodem −50 Kč“ |
| Vratky bez dokladu | `vratkyBezVazby` | jen když ≠ 0: „z toho vratky bez dokladu −30 Kč“ |
| **Celkem** | součet čtyř částek | „Hotově 4 120 Kč · QR 1 180 Kč · celkem 5 300 Kč“ (hotovost obsahuje zaokrouhlení a spropitné) |
| Propadlá čísla | `pocetPropadlych` | když > 0: „3 nedokončené QR platby (čísla propadla, jsou v exportu jako doklad řady)“ |
| EET tržeb směny | `eetPotvrzeno`, `eetCeka`, `eetOdmitnuto` | „Potvrzeno FS 21 · čeká 1 · **nezaevidováno 1**“. `ODMITNUTA` se vždy zobrazí jako **„nezaevidováno“** (`35` ke D-7). Červeně, když nezaevidováno > 0, žlutě, když čeká > 0 |
| Nepotvrzené tržby | `nepotvrzene` (≤ 50) | seznam: čas, číslo, částka, stav. Nad 50 řádků text „a další – viz Historie“. Ťuknutí otevře detail tržby |
| Fronta celkem | návrh: `fronta: StavFronty` (živě) | pravidla chipu `33` kap. 2.5: „N čeká přes 24 h“, „N přes 48 h (lhůta doslání uplynula, odesílá se dál)“, blokace textem z `33` kap. 2.5 a odkazem na Stav EET |

V **Dnes** jsou stejné řádky bez fronty a bez nepotvrzených tržeb (`prehled` je nevrací).

### 3.3 Hotovost v pokladně (nepovinná, [Q 3])

- **Rozbalovací sekce** „Hotovost v pokladně (nepovinné)“: počáteční stav (předvyplněný `navrhPocatku`, tj. konec předchozí uzávěrky) a konečný stav (prázdný). Zadávají se celé Kč [D], prázdné pole = `null`.
- **Rozdíl** se ukáže živě, jakmile jsou vyplněná obě pole: `konec − ocekavanaHotovost(pocatek)` přes [REQ-UE 2]. Vzorec je tak jen jeden, stejný jako `Uzaverka.rozdilHotovosti`. Texty: „Sedí“ / „Chybí 120 Kč“ (červeně) / „Přebývá 50 Kč“. Rozdíl uzavření neblokuje.
- **Validace v UI:** 0–99 999 999 Kč, jen číslice. `NeplatnyVstup(pole)` z `core` se ukáže u pole (pojistka).

### 3.4 Uzavření

**Potvrzovací dialog** (ověření obsluhy podle `36` kap. 3.2; výchozí fokus „Zrušit“, potvrzovací tlačítko je jinde):

> **Uzavřít směnu?** Uloží se neměnný záznam součtů od 15. 12. 18:05 do teď. Uzávěrku nejde změnit ani smazat.
> Storno a odesílání do EET fungují dál; pozdější storno se započítá do další uzávěrky.
> [jen když nepotvrzené > 0] 2 tržby nejsou potvrzené FS (z toho 1 nezaevidovaná) – uzávěrka je zaznamená tak, jak jsou teď.
> [Zrušit]                                [Uzavřít]

**Automat** (`UzaverkaViewModel`): `Nacita → Navrh → (dialog) → Uzavira → Hotovo(id) | Navrh + hláška | Nejasny`.

- `uzavri` běží v **aplikačním scope** (vzor `ProdejRelace.vykonej`, bez mutexu prodeje): odchod z obrazovky operaci nezruší. Výsledek si VM převezme podle `idOperace`.
- Během `Uzavira` je tlačítko zakázané. Dvojí stisk zachytí i `core` (`Neaktualni` podle `posledniId`).

| `UzaverkaVysledek` | UI |
|---|---|
| `Ok(u)` | `DetailUzaverky(u.id, nova = true)` s pruhem „Uzávěrka uložena“; Zpět → Prodej |
| `OtevrenaRezervace(porad)` | „Nejdřív dokončete nebo zrušte QR platbu č. {porad}.“ + [Otevřít QR platbu] → `QrPlatba(porad)` |
| `Neaktualni` | „Mezitím přibyla tržba nebo uzávěrka – součty jsou načtené znovu.“ Automaticky `navrh()`, **zadané hotovosti zůstanou**, dialog se zobrazí znovu až po dalším stisku |
| `NeplatnyVstup(pole)` | chyba u pole (`hotovostPocatek`/`hotovostKonec`) |
| `JenOvereni` | „V ověřovacím režimu se uzávěrka neukládá.“ |
| `DbNedostupna`, `Chyba` | **konzervativně ověřit:** `seznam(limit = 1)`. Je-li první id > `navrh.posledniId`, jde o `Hotovo(id)`. Jinak „Uzávěrka se neuložila“ + [Zkusit znovu]. Když selže i čtení, stav `Nejasny`: „Nevíme, zda se uzávěrka uložila“ + [Ověřit znovu] |

Do logu jde jen typ výsledku a id uzávěrky, žádné částky.

### 3.5 Seznam a detail

- **Seznam** (`seznam(predId, 50)`, stránkování kurzorem od nejnovější). Řádek: „16. 12. 2026 18:05 · 23 prodejů · 5 300 Kč“ a ikona EET při uzávěrce (✓ vše potvrzeno, ! čeká, ✕ nezaevidováno). Prázdný stav „Zatím žádná uzávěrka.“ Chyba čtení → [Zkusit znovu]. Akce **Exportovat uzávěrky (CSV)** vede do EX1 (kap. 4.4; v UZ1 skrytá).
- **Detail** (`podleId(id)` [REQ-UE 1]; id z trasy, přežije smrt procesu) obsahuje:
  - čas vytvoření a období tržeb;
  - součty podle kap. 3.2;
  - hotovost (počátek, konec, očekávaná, rozdíl);
  - EET a frontu **„stav k okamžiku uzávěrky“** (`frontaCeka`, `frontaOdmitnuto`, `frontaPo24h`, `frontaPo48h`, `blokace`) a pod tím „Aktuální stav najdete ve Stavu EET.“ [D] (snímek nesmí působit jako současný stav);
  - na konci text kap. 3.6.

  `Ok(null)` → „Uzávěrka nenalezena.“

### 3.6 Co uzávěrka uzamyká (`35` kap. 6.3, [Q2 A])

**Nic kromě sebe sama.** Text v dialogu (kap. 3.4) a v patičce detailu:

> Uzávěrka je neměnný záznam součtů. Neblokuje storno ani odesílání do EET. Storno tržby z uzavřené směny vznikne jako nová tržba a započítá se do další uzávěrky. Způsob platby tržby nejde změnit vůbec (ani před uzávěrkou).

### 3.7 Prázdná uzávěrka

Povolená (`35` [D]). Směna bez tržeb ukáže „Od poslední uzávěrky nebyl žádný prodej.“ a tlačítko **Uzavřít prázdnou směnu** (např. kvůli kontrole hotovosti). Dialog: „Uložit uzávěrku bez tržeb?“ Propadlá čísla (> 0) se ukážou i tady. Pokud se ani zadaná hotovost ani propadlá čísla nevyplní, uzavření je stejně povolené.

---

## 4. Export (EX1)

### 4.1 Obrazovka Export dat (Roky)

**Nahoře:**

- pruh prostředí (PLAYGROUND: „Testovací prostředí – soubory mají TEST v názvu a neobsahují ostré tržby.“);
- varování odložené DB (kap. 4.5);
- tlačítko **Export období…** (kap. 4.4).

**Pod tím karta za každý rok z `roky()`**, sestupně: rok, počet čísel a tržeb, stav, akce. Stav roku je **čistá funkce** `stavRoku(RokEvidence): StavRoku` s vyčerpávajícím `when`. Relevantní export je nejnovější nezastaralý.

| `StavRoku` | Podmínka | Text | Akce |
|---|---|---|---|
| `PROBIHA` | `ROK_NEUKONCEN` ∈ překážky | „Rok probíhá. Úplný export bude možný od 1. 1. {rok+1}.“ | [Neúplný export] |
| `BLOKOVANO(p)` | jiné překážky | texty překážek (níže) | [Neúplný export] + odkaz na řešení |
| `BEZ_EXPORTU` | bez překážek a bez relevantního exportu | „Úplný export zatím nevznikl.“ | **[Uložit úplný export]** · [Sdílet] |
| `ZAPSANO(id)` | relevantní export bez `potvrzeno` i `overeno` | „Export vytvořen {datum}, zatím neuložen.“ | **[Uložit a ověřit]** · [Sdílet] |
| `POTVRZENO(id)` | `potvrzeno`, bez `overeno` | „Sdíleno {datum}, neověřeno.“ | [Uložit a ověřit] (podklad PR D) · [Sdílet] |
| `OVERENO(id)` | `overeno` | „Uloženo a ověřeno {datum} · otisk {8 znaků}“ [D] | [Uložit další kopii] · [Sdílet] |
| `ZASTARALY` | jen zastaralé exporty | „Export je zastaralý (po obnově zálohy, smazání roku nebo novém čísle dokladu roku). Vytvořte nový.“ | **[Vytvořit nový export]** |

**Texty překážek** (`PrekazkaUplnosti`):

- `NEPOTVRZENE_TRZBY`: „{n} tržeb roku nemá potvrzení FS (čekají nebo nejsou zaevidované).“ → [Stav EET]
- `OTEVRENA_REZERVACE`: „Rok má nedokončenou QR platbu – dokončete ji nebo zrušte.“ → [Prodej]
- `NEVYRIZENA_QR`: „QR platba zaplacená před restartem řady čeká na rozhodnutí na Prodeji.“ → [Prodej]
- `ROK_NEUKONCEN`: viz `PROBIHA`.

**Opakované uložení** nezakládá nový export: použije se `zapisRocni(id)` relevantního exportu (otisk je deterministický). `zalozRocni` se volá, jen když relevantní export chybí nebo je zastaralý. Export s `otisk = null` (pád před prvním zápisem) se použije znovu.

### 4.2 Tok uložení (automat `TokUlozeni`, sdílený pro všechny druhy)

```kotlin
sealed interface PrikazExportu {                 // zmrazený příkaz (36 kap. 3.1); do SavedStateHandle jen tento + faze
    data class Rocni(val rok: Int, val exportId: Long?) : PrikazExportu       // úplný
    data class RocniNeuplny(val rok: Int) : PrikazExportu
    data class Obdobi(val od: Long, val doExkl: Long) : PrikazExportu
    data class Uzaverky(val od: Long?, val doExkl: Long?) : PrikazExportu
}
enum class CilAkce { ULOZIT, SDILET }
sealed interface StavToku {
    data object Klid
    data class PotvrditUdaje(val prikaz: PrikazExportu, val cil: CilAkce, val varovani: Set<VarovaniExportu>)
    data object Pripravuje                                   // zalozRocni? + zapis*(PametovyCil) na Dispatchers.Default
    data class VybratUmisteni(val nazev: String)             // UI spustí launcher právě jednou (příznak spusteno)
    data object Zapisuje                                     // SouboryExportu.zapis(soubor, bajty)  "wt"
    data object Overuje                                      // precti(soubor, 64 MiB) → overUlozeny(id, bajty); jen Rocni
    data class Hotovo(val v: VysledekToku)                   // OVERENO(otisk8) | ULOZENO | SDILENO
    data class Chyba(val c: ChybaToku)
}
```

```
zahaj(prikaz, cil) → PotvrditUdaje ─Zrušit→ Klid
  └ Pokračovat → Pripravuje
       Rocni: exportId ?: zalozRocni(rok) → id do SavedStateHandle; zapisRocni(id, PametovyCil)
       ostatní: zapisRocniNeuplny / zapisObdobi / zapisUzaverky (PametovyCil)
       ≠ Ok → Chyba (kap. 4.7)
  ├ cil = ULOZIT → VybratUmisteni(nazev) ─null (zrušeno)→ Klid + „Neuloženo“
  │     └ soubor → Zapisuje ─chyba→ Chyba(ZAPIS) „Zápis selhal; soubor v cíli může být neúplný – uložte znovu.“
  │          ├ ne Rocni → Hotovo(ULOZENO)
  │          └ Rocni → Overuje: precti ─PrilisVelky→ Chyba (bez volání core)
  │                              └ overUlozeny(id, bajty) → Hotovo(OVERENO) | Chyba
  └ cil = SDILET → kap. 4.3
```

- **Nejdřív vygenerovat, pak vybrat umístění** [D]. Když generování selže (`NekonzistentniRada`, `PrilisVelky`…), v úložišti uživatele nezůstane prázdný soubor, který by aplikace přes SAF nesměla smazat (Z12). Cena je druhá kopie souboru v paměti (kap. 9 R5).
- **Smrt procesu během systémového výběru:** výsledek launcheru přijde do nové instance. V SavedStateHandle je `prikaz`, `cil` a `faze`, bajty ne. VM je vygeneruje znovu: u `Rocni` přes `zapisRocni(id)` (stejný otisk, žádné nové `zalozRocni`), u ostatních druhů znovu (obsah se mezitím smí změnit, otisk nemají).
- **URI ani cestu VM nikdy neloguje ani neukládá** (URI Disku Google může obsahovat účet).
- **Ověřeno znamená:** soubor v cíli šel přečíst a je bajtově shodný. Netvrdí, že soubor je mimo telefon (kap. 4.5).

### 4.3 Sdílení (`35` kap. 7.7)

1. `PotvrditUdaje` → `Pripravuje` (jako výše) → `SouboryExportu.kopieProSdileni(nazev, bajty)`: kopie v `cacheDir/export-csv/` (iOS `NSTemporaryDirectory()/export-csv`, `NSFileProtectionComplete`); před zápisem úklid souborů starších 24 h.
2. `FileKit.shareFile(PlatformFile(cesta))` – MIME `text/csv` a `FLAG_GRANT_READ_URI_PERMISSION` ověřit na zařízení (jako u PDF, `36` kap. 2.4). Kopie se **nemaže synchronně**.
3. **Jen u `Rocni`:** po návratu do aplikace (`ON_RESUME`) dialog **„Uložili jste soubor mimo telefon (Disk, e-mail, počítač)?“** → [Ano] = `potvrd(id)` (vypne připomenutí) · [Ne] = nic ([Q 5]).
4. Neúplný, průběžný a export uzávěrek se nikdy nepotvrzují ani neověřují.

**iOS:** FileKit `shareFile` nejspíš nedává `completionWithItemsHandler`. Kopie se proto uklidí jen při startu a před dalším exportem (> 24 h). Jde o **odchylku od `35` kap. 7.7**, kterou musí posoudit `bezpecak` (iOS se zatím jen kompiluje).

### 4.4 Neúplný a průběžný export, uzávěrky

- **Neúplný roční** (`zapisRocniNeuplny(rok)`) z karty roku ve stavu `PROBIHA`/`BLOKOVANO`. V upozornění navíc: „Neúplný export není doklad celého roku a nevypne připomenutí.“ Soubor `…_neuplny_v1.csv`.
- **Export období** (sheet): Tento měsíc · Minulý měsíc · Letos · Vlastní (dva výběry data, Material 3 `DatePicker`). Hranice dnů v Praze přes `KalendarPraha` [REQ-UE 3], `doExkl` = začátek dne po posledním dni. Popisek: „Obsahuje čísla dokladů přidělená v období.“ (`zapisObdobi` filtruje podle `pridelen`). `NeplatneObdobi` → „Konec je před začátkem.“
- **Export uzávěrek** ze seznamu uzávěrek: Vše · Letos · Loni · Vlastní → `zapisUzaverky(od?, doExkl?)`. Upozornění v kratší podobě: „Soubor obsahuje součty tržeb.“ [D]

### 4.5 Upozornění a texty (závazné podle `35` kap. 7.7)

**Před každým uložením i sdílením** (stav `PotvrditUdaje`; dialog je zároveň potvrzením obsluhy):

> **Export obsahuje osobní údaje.** EIČ (u fyzické osoby často rodné číslo), položky tržeb a identifikátory zpráv EET. Ukládejte a posílejte ho jen tam, kam nemají přístup cizí lidé.
> **Soubor ve složce Stažené (Downloads) nebo „Na mém iPhonu“ zůstává v telefonu** – při ztrátě telefonu přijdete i o export. Uložte ho mimo telefon: Disk, e-mail, počítač.
> [odložené DB > 0] Na telefonu je {n} odložených databází; jejich tržby v exportu nejsou (soubor to neuvádí).
> [odložené DB = −1] Nepodařilo se zjistit, zda na telefonu nejsou odložené databáze s dalšími tržbami.
> [Zrušit]                                [Pokračovat]

**Po ověření:** „Export roku 2027 je uložený a ověřený (soubor je čitelný a shodný). Pokud jste ho uložili do Stažených, zkopírujte ho ještě mimo telefon.“

### 4.6 Prostředí

- **PLAYGROUND:** `core` dá do názvu `TEST` a do metadat `prostredi=PLAYGROUND`. UI ukáže pruh (kap. 4.1). Připomenutí je prázdné, `core` ho vrací jen v PRODUKCI.
- **PRODUKCE:** bez pruhu. Export funguje i před fází 5 (B-2): evidence se exportovat smí, i když se do FS neodesílá.
- **JEN_OVERENI:** obrazovky se nenabízejí (kap. 2), `JenOvereni` → „V ověřovacím režimu se nic neexportuje.“

### 4.7 Výsledky `ExportVysledek` (všechny větve)

| Větev | Kde | UI |
|---|---|---|
| `Ok` | vše | pokračuje tok |
| `Neexistuje` | `zalozRocni` (rok bez čísel), id | „Export nebyl nalezen.“ + obnovit `roky()` |
| `NeniUplny(p)` | `zalozRocni` | texty překážek (kap. 4.1) + [Neúplný export] |
| `Zastaraly` | `zapisRocni`, `potvrd`, `overUlozeny` | text `ZASTARALY` + [Vytvořit nový export] (`zalozRocni`) |
| `NeplatneObdobi` | období, rok | u období text u výběru; u roku chyba programu (log typu) |
| `PrilisVelky` | generování / zpětné čtení | „Export je větší než 64 MiB – exportujte po obdobích.“ / „Uložený soubor je větší než 64 MiB, nejde ověřit.“ |
| `NekonzistentniExport` | `zapisRocni` | „Obsah roku se od prvního exportu změnil – export nelze zopakovat. Pošlete log podpoře.“ + [Sdílet log] |
| `NekonzistentniExport` | `overUlozeny` | „Uložený soubor se liší od exportu (zápis nebyl úplný nebo ho úložiště změnilo). Uložte znovu, nejlépe jinam.“ |
| `NekonzistentniRada(rok, z)` | generování | „V řadě dokladů roku {rok} (zařízení {z}) chybí číslo. Export se nevytvořil. Pošlete log podpoře.“ |
| `NekonzistentniData(id)` | generování | „Data jedné tržby nesouhlasí. Export se nevytvořil. Pošlete log podpoře.“ (id jen do logu) |
| `ChybaZapisu` | `PametovyCil` | „Export se nepodařilo připravit.“ (+ log typu) |
| `JenOvereni` | vše | kap. 4.6 |
| `NeverohodnyCas` | `zalozRocni` | „Datum a čas telefonu nejsou ověřené – úplný export teď nejde založit. Potvrďte čas na Prodeji.“ → [Prodej] |
| `DbNedostupna` | vše | „Databáze je teď nedostupná.“ + [Zkusit znovu] |
| `Chyba(typ)` | vše | „Neočekávaná chyba.“ + [Zkusit znovu] · [Sdílet log] |

### 4.8 Co UI připraví pro PR D (mazání se neimplementuje)

- Stav `OVERENO` je jediný stav, ze kterého PR D nabídne mazání (`35` kap. 8.1 bod 5). `POTVRZENO` (sdílení) nestačí a karta to říká slovy „neověřeno“.
- Karta roku má místo pro sekundární akci „Smazat rok z telefonu…“ (v EX1 se nezobrazí). PR D doplní dialog s opsaným rokem a varováním `35` kap. 8.6 a nesmí použít text „smazáno z telefonu“.
- `SouboryExportu` (SAF, zpětné čtení, limit) půjde použít i pro zálohu a obnovu.

---

## 5. Roční připomenutí (`35` kap. 9)

- **Zdroj:** `export.pripominky()`. Volá se při `ON_RESUME` Prodeje a po návratu z Exportu. Čas bere `core` z vlastních hodin. Malý `PripominkaExportuViewModel` na obrazovce Prodeje [D], aby se nezvětšoval `ProdejViewModel`.
- **Pruh** (informační, neutrální barva) jen tehdy, když nesvítí kritická karta nebo pruh (blokace, čas, odložené DB, klon). Při více rocích jeden pruh s nejstarším rokem.
  - `nepotvrzene = 0`: „Uložte export tržeb za rok {rok} mimo telefon.“ [Exportovat] → `Export(rok)` · [Za 14 dní] → `odloz(rok)`.
  - `nepotvrzene > 0`: „Úplný export roku {rok} zatím nejde: {n} tržeb bez potvrzení FS.“ [Stav EET] · [Za 14 dní]. Neúplný export je dostupný z obrazovky Export.
- Po `odloz` nebo po vyřízení (`potvrzeno` či `overeno`) pruh zmizí po dalším načtení. Chyba `pripominky()` pruh skryje a zapíše se jen do logu (připomenutí není ochrana).
- **Debug = PLAYGROUND**, kde je seznam vždy prázdný. Ověří se jen testy VM s fake (kap. 9 R11).

---

## 6. Rozhraní

### 6.1 `Jadro`

```kotlin
interface Jadro {
    // … beze změny …
    /** Uzávěrka a přehledy (35 kap. 6); fake v testech přes TestovaciTovarny (REQ-UE 4). */
    val uzaverky: Uzaverky
    /** Export CSV a roční připomenutí (35 kap. 7, 9). */
    val export: Export
}
// JadroCore: override val uzaverky get() = core.uzaverky; override val export get() = core.export
```

Rozhraní `core` se použijí přímo, bez kopií jako `HotovaTrzba` (vzor `fronta`, `overeni`). Typy s `internal` konstruktorem vyrobí testy přes [REQ-UE 4].

### 6.2 ViewModely

| VM | Volá | Stav |
|---|---|---|
| `UzaverkaViewModel` | `navrh`, `prehledDne`, `uzavri` (aplikační scope), `seznam(limit = 1)` | `zalozka`, `faze` (`Nacita`/`Navrh`/`Uzavira`/`Nejasny`), `hotovostPocatek`/`Konec` (text), `rozdil`, `dialog`, `hlaska` |
| `UzaverkySeznamViewModel` | `seznam(predId, 50)` | stránky, `nacitaDalsi`, chyba |
| `DetailUzaverkyViewModel(id)` | `podleId(id)` | `Uzaverka?`, chyba |
| `ExportViewModel(rok?)` | `roky`, `TokUlozeni` | karty `StavRoku`, odložené DB, tok |
| `TokUlozeni` (třída, ne VM) | `zalozRocni`, `zapis*`, `overUlozeny`, `potvrd`, `SouboryExportu` | `StateFlow<StavToku>`; sdílí ho `ExportViewModel` a `UzaverkySeznamViewModel` |
| `PripominkaExportuViewModel` | `pripominky`, `odloz` | `RocniExport?` |

Koin jen v `shared` (`AppModule.kt`). `SouboryExportu` je platformní `single` (Android s `Context`), stejně jako `PdfUctenky`.

### 6.3 Platformní část `SouboryExportu`

Rozhraní v `commonMain` s implementací v Koinu (vzor `PdfUctenky`, `SpousteciNastaveni`), ne `expect fun`:

```kotlin
/** Jediné místo zápisu, čtení a mazání souborů exportu v shared (Z12/Z12b výjimka na přesných cestách). */
interface SouboryExportu {
    /** Android: contentResolver.openOutputStream(uri, "wt"); iOS: security-scoped přístup k NSURL. */
    suspend fun zapis(cil: PlatformFile, bajty: ByteArray): VysledekSouboru
    /** Proudově nejvýš [limit] + 1 bajt; víc = PrilisVelky (core se nevolá). */
    suspend fun precti(zdroj: PlatformFile, limit: Int = LIMIT_64_MIB): CteniSouboru   // Ok(bajty) | PrilisVelky | Chyba(typ)
    /** Kopie v cache/export-csv (název ověřený regexem NazvyExportu, 4 tvary); před zápisem úklid > 24 h. */
    suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru      // Ok(cesta) | NeplatnyNazev | Chyba(typ)
    /** Při startu aplikace: smaže jen soubory s názvem exportu (a `.tmp`) starší 24 h. */
    fun uklid()
}
```

- **Proč ne čistý FileKit (`PlatformFile.write`/`readBytes`):** režim otevření při přepisu existujícího souboru není zaručeně `"wt"` (zbytek starého obsahu by rozbil otisk). `readBytes` nemá limit a iOS potřebuje `NSFileProtectionComplete` a security-scoped přístup. FileKit `sink()` by navíc v `commonMain` padl na Z12b (`.sink(`).
- **Název souboru** pochází jen z `core` (`ExportInfo.nazevSouboru`, `NazvyExportu`). `shared` ho před použitím v cestě ověří regexem (bez `/`, `..`), stejně jako `NazvyPdf`.
- **Android:** `cacheDir/export-csv/<název>` přes `.tmp` → `Files.move(ATOMIC_MOVE)`, úklid podle `lastModified`. **iOS:** `NSFileManager` s atributem ochrany; zápis do vybraného URL mezi `startAccessingSecurityScopedResource`/`stop…`.

### 6.4 Požadavky na `core` (C5)

| # | Požadavek |
|---|---|
| **REQ-UE 1** | `Uzaverky.podleId(id: Long): UzaverkaVysledek<Uzaverka?>` (label `podleId` existuje). Detail po smrti procesu, bez obcházení přes `seznam(predId = id + 1, 1)` |
| **REQ-UE 2** | veřejná `SouhrnTrzeb.ocekavanaHotovost(pocatek: Halere): Halere` (= počátek + prodej hotově + storno hotově). `Uzaverka.rozdilHotovosti` ji použije (jeden vzorec pro náhled i uloženou uzávěrku) |
| **REQ-UE 3** | veřejný `KalendarPraha` v `core` (`zacatekDne(epoch)`, `den(r, m, d)`, `zacatekMesice(r, m)`, `zacatekRoku(r)` → epoch s; DST podle `PragueTime`). Dnes je `zacatekDne` jen v `internal UzaverkyDb` a `shared` nemá kotlinx-datetime |
| **REQ-UE 4** | `TestovaciTovarny` (`@JenProTesty`): `souhrnTrzeb`, `trzbaKratce`, `navrhUzaverky` (skutečné `uzavri` ho odmítne jako `Neaktualni`), `uzaverka`, `exportInfo`, `rokEvidence`, `rocniExport` |

### 6.5 CI a manifest (EX1)

- **`tools/ci/kontrola-sql.pl` Z12/Z12b**, `vyjimka_souboru` (vzor PDF účtenek), přesné cesty:
  - `shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt`
  - `shared/src/iosMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuIos.kt`

  Hlavička skriptu a `docs/11` se doplní. Samotest: stejný token v jiném souboru `shared/…/export/` dál selže a zakázaný token na povolené cestě projde.
- **`filekit_file_paths.xml`:** + `<cache-path name="export-csv" path="export-csv/" />`.
- **`kontrola-manifestu.py` M9:** povolit `export-csv/` (každá cesta nejvýš jednou, žádná jiná) + samotest (povoleno, `files-path`, `../`, duplicita). **Jde o rozšíření allowlistu, potřebuje výslovný souhlas autora** (a `bezpecak`).
- **`PRIVACY.md`:** CSV obsahuje EIČ (u FO často RČ), položky, stavy EET a identifikátory zpráv. Uložení jen systémovým výběrem nebo sdílením. Kopie pro sdílení se v cache maže po 24 h.

---

## 7. Textové wireframy

### 7.1 Menu a Uzávěrka

```
☰ ─► ┌ Historie ─────────────── ┐  ┌ Uzávěrka              [Směna][Dnes] ┐
     │ Uzávěrka                 │  │ Od poslední uzávěrky 15. 12. 18:05  │
     │ Export dat             ● │  │ Tržby 08:12–17:58                   │
     │ Nastavení                │  │ 23 prodejů  hotově 4 200 · QR 1 230 │
     └──────────────────────────┘  │ 2 storna    −80 z pokladny · −50 př.│
                                   │ Celkem  hotově 4 120 · QR 1 180      │
                                   │ EET: potvrzeno 21 · čeká 1 · NEZAEV. 1│
                                   │  17:40 2610000140  120 Kč  nezaevid. ›│
                                   │ Fronta: 1 čeká přes 24 h › Stav EET  │
                                   │ ▸ Hotovost v pokladně (nepovinné)    │
                                   │   začátek [ 2 000 ] konec [ 6 000 ]  │
                                   │   Chybí 120 Kč                       │
                                   │ [        Uzavřít směnu        ] 64 dp│
                                   │ [ Uzávěrky ]                         │
                                   └──────────────────────────────────────┘
```

### 7.2 Detail uzávěrky

```
←  Uzávěrka 16. 12. 2026 18:05            ▓ Uzávěrka uložena ▓ (nova)
Tržby 08:12–17:58 · 23 prodejů · 2 storna
Hotově 4 120 Kč · QR 1 180 Kč · celkem 5 300 Kč · vratky bez dokladu −30 Kč
Hotovost: začátek 2 000 · očekáváno 6 120 · konec 6 000 · chybí 120 Kč
Stav k okamžiku uzávěrky: potvrzeno 21 · čeká 1 · nezaevidováno 1
  fronta: čeká 3 (přes 24 h 1, přes 48 h 0) · blokace: žádná
  Aktuální stav najdete ve Stavu EET.
Uzávěrka je neměnný záznam součtů. Neblokuje storno ani odesílání do EET…
```

### 7.3 Export dat

```
←  Export dat                               [ Export období… ]
▓ Testovací prostředí – soubory mají TEST v názvu ▓       (PG)
┌ 2027 · 5 321 čísel · 5 290 tržeb ───────────────────────────┐
│ Uloženo a ověřeno 5. 1. 2028 · otisk 3fa81c0e               │
│ [ Uložit další kopii ]  [ Sdílet ]                          │
└─────────────────────────────────────────────────────────────┘
┌ 2028 · probíhá ─────────────────────────────────────────────┐
│ Úplný export bude možný od 1. 1. 2029.  [ Neúplný export ]  │
└─────────────────────────────────────────────────────────────┘
Tok: [dialog osobní údaje] → „Připravuji export…“ → systémový výběr
     → „Ukládám…“ → „Ověřuji uložený soubor…“ → ✓ Uloženo a ověřeno
```

### 7.4 Pruh připomenutí na Prodeji

```
ⓘ Uložte export tržeb za rok 2027 mimo telefon.   [ Exportovat ] [ Za 14 dní ]
```

---

## 8. Testy

VM v `commonTest` s fake `Jadro` (`Uzaverky`, `Export`, `SouboryExportu`) a továrnami [REQ-UE 4]. Preview ve světlém i tmavém režimu a při písmu 130 %. Texty v resources. **Test logu:** zápisy logu nesou jen typy výsledků a id, žádné částky, URI ani cesty (fake logger).

| PR | Testy |
|---|---|
| C5 | `podleId` (existující, neexistující → `Ok(null)`, `JEN_OVERENI`); `ocekavanaHotovost` = `rozdilHotovosti` (property test); `KalendarPraha` na přechodech SEČ/SELČ (poslední neděle v březnu a v říjnu), 1. 1., 29. 2.; továrny |
| UZ1 | `Nacita` během doslání → `Navrh`; **každá větev `UzaverkaVysledek`**; `Neaktualni` → nový návrh, **hotovost zůstane**; `DbNedostupna`/`Chyba` → `seznam(1)`: nové id = `Hotovo`, staré = `Selhal`, chyba čtení = `Nejasny`; dvojí stisk = jedno `uzavri`; `uzavri` dokončí i po zavření obrazovky (aplikační scope); parsování hotovosti (prázdné → `null`, haléře a nad max odmítnuty); rozdíl Sedí/Chybí/Přebývá; prázdná uzávěrka (texty, povolená); `ODMITNUTA` → „nezaevidováno“; 50 nepotvrzených → „a další“; Dnes bez fronty; seznam stránkování, prázdný, chyba; detail po smrti procesu (id z `SavedStateHandle`); `Ok` → detail, Zpět → Prodej |
| EX1 – automat | `stavRoku` vyčerpávající (všech 7 stavů, výběr relevantního exportu, `otisk = null` se použije znovu); **každá větev `ExportVysledek`** z `zalozRocni`/`zapisRocni`/`zapis*`/`overUlozeny`/`potvrd`; **žádné volání `core` bez potvrzení dialogu** (u každého uložení i sdílení); zrušený výběr → `Klid`, zápis ani ověření se nevolá; chyba zápisu → `overUlozeny` se nevolá; zpětné čtení > 64 MiB → `PrilisVelky` **bez volání `core`**; neshoda → text uložení jinam; existující nezastaralý export → žádné nové `zalozRocni`; zastaralý → nové `zalozRocni`; **smrt procesu ve `VybratUmisteni`** → `zapisRocni(id)` se stejným id; sdílení ročního → `potvrd` jen po „Ano“, ne při „Ne“ ani bez návratu; neúplný, období a uzávěrky nikdy `potvrd`/`overUlozeny`; PG pruh; odložené DB > 0 a −1; texty překážek; období (hranice dnů, `NeplatneObdobi`) |
| EX1 – připomenutí | zobrazí nejstarší rok; varianta s `nepotvrzene`; `odloz` → po načtení zmizí; chyba → skryto; skryto pod kritickou kartou |
| EX1 – platforma | Android instrumentační (`connectedAndroidDeviceTest`, AVD API 31): **`"wt"` zkrátí** (dlouhý → krátký zápis na stejný URI, zpětné čtení = krátký); limit + 1 bajt; kopie jen v `export-csv/`; úklid podle `lastModified` a jen názvy exportu; neplatný název (`../`, `/`) odmítnut. iOS: kompilace a test regexu názvů v `commonTest` |
| EX1 – CI | `kontrola-sql.sh --samotest` (nové výjimky Z12/Z12b); `kontrola-manifestu` samotest M9 a kontrola nad APK |

**Ruční (emulátor, PG):** uložení do Stažených a na Disk (je-li účet); zrušení výběru; přepsání existujícího souboru kratším (ověření musí projít); „Neuchovávat aktivity“ během výběru; sdílení do Gmailu a Disku a návrat (dialog); úklid po 24 h (posunutý čas souboru); otevření CSV v Excelu, LibreOffice a Numbers (`35` kap. 12); uzávěrka s jednou odmítnutou tržbou; tmavý režim, písmo 130 %. Připomenutí ručně ověřit nejde (debug = PG).

---

## 9. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | FileKit 0.15 má jiné API saveru, než uvádí novější dokumentace | koder ověří v klib; zápis a čtení jsou vlastní (`SouboryExportu`), FileKit dělá jen dialog |
| R2 | iOS: vrácený URL vyžaduje security-scoped přístup a zpětné čtení není ověřené | iOS se jen kompiluje; implementace `SouboryExportuIos` se ověří v iOS fázi a do té doby se na iOS položka Export dat nenabízí [D] |
| R3 | Smrt procesu během výběru umístění | deterministický `zapisRocni(id)`; v SavedStateHandle jen příkaz a fáze |
| R4 | „Ověřeno“ se plete s „uloženo mimo telefon“ (Disk synchronizuje asynchronně, Stažené jsou v telefonu) | texty kap. 4.5; Ověřeno = soubor čitelný a shodný |
| R5 | Paměť: soubor + zpětně přečtená kopie (2× až 64 MiB) na Androidu 12 | typický rok ~4 MiB (`35` 0.1c); limit 64 MiB; měření Androidu 12 v `core` čeká |
| R6 | URI Disku obsahuje účet → únik v logu | URI ani cesta se nelogují ani neukládají (test) |
| R7 | Obsluha neuzavírá směny | uzávěrka je dobrovolná ([Q 2]); export na ní nezávisí |
| R8 | Snímek EET v uzávěrce působí jako aktuální stav | popisek „stav k okamžiku uzávěrky“ a odkaz na Stav EET |
| R9 | `navrh()` čeká až 25 s na doslání | indikátor a text; offline síť selže rychle |
| R10 | iOS: kopie pro sdílení se uklidí až po 24 h | odchylka `35` 7.7, posoudí `bezpecak`; `NSFileProtectionComplete` |
| R11 | Připomenutí (jen PRODUKCE) nejde ověřit v debug | testy VM s fake; zbytkové riziko jako `36` R13 |
| R12 | Kolize menu s U3 | kdo bude první, zavede menu, druhý přidá řádek (kap. 1) |

---

## 10. Otázky pro autora (doporučená varianta první)

**[Q 1] Kde bude vstup do Uzávěrky a Exportu?** **A (Recommended):** ikona ☰ na Prodeji místo ⚙ otevře menu Historie · Uzávěrka · Export dat · Nastavení. Lišta zůstane stejně široká, Nastavení je o ťuknutí dál · B: řádky v Nastavení (uzávěrka denně jen přes 2 obrazovky) · C: tlačítko Uzávěrka přímo na Prodeji a Export v Nastavení (víc prvků v hlavním toku prodeje).

**[Q 2] Bude uzávěrka vázaná na export nebo připomínaná?** **A (Recommended):** úplně dobrovolná, export na ní nezávisí, ve v1 se nepřipomíná · B: dobrovolná, ale další den po prvním prodeji měkký pruh „Včerejší směna není uzavřená“ · C: úplný roční export vyžaduje uzavřenou poslední směnu roku.

**[Q 3] Bude ve v1 hotovost v pokladně (počáteční/konečný stav a rozdíl)?** **A (Recommended):** ano, nepovinně v rozbalovací sekci, celé Kč, počátek předvyplněný z minulé uzávěrky, rozdíl se ukazuje, ale neblokuje · B: jen konečný stav bez rozdílu · C: ve v1 ne (`core` ukládá `null`).

**[Q 4] Jak bude řešené ukládání souboru?** **A (Recommended):** dialog FileKit 0.15 (už v projektu), zápis `"wt"`, čtení s limitem a ochrana souboru ve vlastní platformní třídě; výjimka Z12/Z12b jen na 2 cestách · B: čistě FileKit (`write`/`readBytes`; režim přepisu a limit nejsou zaručené) · C: vlastní `expect/actual` bez FileKitu (ActivityResult a UIDocumentPicker; víc kódu, zbytečné).

**[Q 5] Vypne sdílení ročního exportu připomenutí?** **A (Recommended):** ano, ale až po dotazu „Uložili jste soubor mimo telefon?“ po návratu ze sdílení. Ověření (podklad budoucího mazání) dává jen uložení systémovým výběrem · B: hned při otevření sdílení · C: nikdy; připomenutí vypne jen ověřené uložení.

**[Q 6] Kde se ukáže roční připomenutí?** **A (Recommended):** informační pruh na Prodeji (pod kritickými) s volbami Exportovat / Za 14 dní a tečka v menu · B: dialog při prvním otevření aplikace v novém roce · C: jen tečka v menu a na obrazovce Export.

**Drobnosti [D] k potvrzení:**

- výchozí záložka Směna;
- doslání bez tlačítka Přeskočit;
- hotovost v celých Kč;
- uzávěrka se spouští v aplikačním scope;
- snímek EET popsaný jako „k okamžiku uzávěrky“;
- generovat před výběrem umístění;
- otisk zkrácený na 8 znaků;
- kratší upozornění u exportu uzávěrek;
- bez odhadu „Stažené“ podle URI;
- na iOS se export nenabízí, dokud neprojde ruční test;
- samostatný VM připomenutí.

---

## 11. Dopady na dokumenty (po schválení; mění řídicí session nebo dokumentarista)

| Soubor | Změna |
|---|---|
| `00` | řádek `39` |
| `12` fáze 4 | řádek „UI uzávěrka a export“ rozepsat na C5, UZ1, EX1; odškrtávat po merge |
| `35` kap. 7.7, 16 | požadavek pro „session 7c“ → EX1; odchylka iOS úklidu bez `completionWithItemsHandler` (kap. 4.3) |
| `36` kap. 2.0 | navigační graf: menu ☰, Uzávěrka, Export |
| `33` kap. 5.1 | lišta Prodeje: ⚙ → ☰ ([Q 1] A) |
| `11` | výjimky Z12/Z12b (2 cesty), M9 `export-csv/`, ruční checklist EX1 |
| `PRIVACY.md` | export CSV (kap. 6.5) |
| `tools/ci` | `kontrola-sql.pl` (+ samotest), `kontrola-manifestu.py` M9 (+ samotest) – se souhlasem autora |
| `CLAUDE.md` | beze změny |

## Odkazy

`35` · `36` · `33` · `38` · `06` kap. 5.6, 10 · `13` body 23, 24 · `11` · kód: `core/…/uzaverka/{Uzaverky,UzaverkyDb}.kt`, `core/…/export/{Export,ExportDb}.kt`, `core/…/testovani/TestovaciTovarny.kt`, `shared/…/jadro/Jadro.kt`, `shared/…/uctenka/{PdfUctenky,SdileniUctenky}.kt`, `shared/…/prodej/ProdejObsah.kt` (lišta), `androidApp/…/res/xml/filekit_file_paths.xml`, `tools/ci/kontrola-sql.pl`, `tools/ci/kontrola-manifestu.py`.
