# 40 – Návrh: UI uzávěrky a exportu CSV (UZ1, EX1a, EX1b)

**Verze 2, 16. 12. 2026 – po 2. (posledním) kole review** (`oponent` 0 BLOKUJE, `bezpecak` 0 KRIT/VYS, souhlas s allowlistem za podmínek kap. 6.5). **Schváleno autorem 17. 12. 2026** (Q1–Q8 A, kap. 10). Jen návrh (obrazovky, toky, stavy, rozhraní, testy), žádný kód. Modul `shared` (Compose MP) a malý doplněk `core` jako první commit UZ1. iOS má jen stub (kap. 6.3).

**Vazby:** `35` v1.2 (kap. 0.1c, 6, 7, 7.7, 9, 16) · `36` v3 (kap. 1 změna plánu 16. 12., 2.0, 3.1–3.2 [Q 3] B, 7) · `33` (kap. 2.5, 2.7, 5) · `38` (historie) · `13` body 23, 24 · `06` kap. 5.6, 10 · `11` (Z12/Z12b) · kód: `core/…/uzaverka/Uzaverky.kt`, `UzaverkyDb.kt`, `core/…/export/Export.kt`, `ExportDb.kt`, `shared/…/jadro/Jadro.kt`, `uctenka/PdfUctenkyAndroid.kt` (vzor souborů v cache), `core/src/iosMain/…/platform/NepodporovanyTrezor.kt` (vzor iOS stubu).

**Značení:** **[D]** drobnost zvolená doporučenou variantou (k potvrzení autorem) · **[Q n]** otázka autorovi (kap. 10) · **[REQ-UE n]** požadavek na `core` (kap. 6.4).

## Zapracované připomínky (v2)

| Nález | Kapitola |
|---|---|
| op D1 – ověřené uložení vypne připomenutí bez dotazu (`pripominky()`: `potvrzeno` **nebo** `overeno`) | 0, 4.3, 5, Q5 |
| op D2 – `uzavri` je jedna transakce: bez `Nejasny` a `seznam(1)`, po chybě `navrh(0.seconds)` | 3.4, 6.2, 8 |
| op D3 – `NekonzistentniExport` → [Vytvořit nový export]; relevantní export OVERENO > POTVRZENO > nejnovější | 4.1, 4.7 |
| op D4, bz N6 – zápis a ověření v aplikačním scope; po obnově `Chyba(PRERUSENO)` bez opakování | 4.2, 8 |
| op D5 – zápis prošel, zpětné čtení selhalo; text stavu ZAPSANO | 4.1, 4.2 |
| op D6 – paměť: uvolnit bajty před `precti`, měření Android 12, OOM | 4.2, 9 R5 |
| op D7 – export období odložen (Q7), REQ-UE 3 odpadá; export uzávěrek jen z Export dat; iOS stub, výjimka jen Android, R10 odpadá | 1, 2, 4.4, 6.3–6.5, 9 |
| op D8 – C5 sloučen do UZ1; EX1 → EX1a + EX1b (Q8) | 0, 1 |
| op Q4 – otázka přeformulována na souhlas s výjimkou a allowlistem | 10 |
| op Q5 – dotaz po sdílení jako trvalá karta `Hotovo(SDILENO)` | 4.3 |
| op drobné – `Neaktualni` → `navrh(0.seconds)`; „a další“ podle součtů; prázdná směna podle počtů; haléře v rozdílu; dialog podle `36` 3.2; `TokUlozeni` na VM; `SavedStateHandle` zdůvodněn; `uklid()` suspend; `"wt"`/`"w"` s ověřením; signatury FileKit 0.15; `kontrolor-eet` u EX1 | 1, 3.2–3.4, 3.7, 4.2, 4.5, 6.2, 6.3 |
| bz S1 – jen `content://` s cizí authority; cache jen ve vlastním adresáři, úklid bez rekurze | 6.3, 8 |
| bz N1 – iOS odchylka až ve fázi iOS | 9 R2 |
| bz N2 – text `PRIVACY.md` (cs + en) | 6.5 |
| bz N3 – čtení s počítadlem bloků, timeout `Overuje` 60 s, `"w"` bez tichého ústupu, PR D dialog | 4.2, 4.8, 6.3 |
| bz N4 – z výjimek jen `simpleName`, test loggeru | 6.3, 8 |
| bz N5 – výjimka jen Android; rozšíření o zálohu = nové review; `openOutputStream` Z12b nehlídá (jen zapsáno) | 4.8, 6.5 |
| bz N7 – text u exportu uzávěrek | 4.4 |
| bz N8, N9 – přijatá rizika (Ano po zrušení chooseru; dialog jediná autorizace) | 9 R13, R14 |
| bz allowlist M9 – přesný tvar a samotest | 6.5 |
| bz JEN_OVERENI – launcher se nespustí; upozornění + „částky a časy prodejů“ | 4.5, 4.6, 8 |

---

## 0. Shrnutí a doporučení

1. **Tři PR za sebou: UZ1 (první commit = doplněk `core`) → EX1a (export, uložení, ověření, sdílení) → EX1b (připomenutí, export uzávěrek)** ([Q 8]). Všechny mění `Trasy.kt`, `PokladnaNavHost.kt`, `AppModule.kt`, `Jadro.kt`, proto ne souběžně.
2. **Uzávěrka je směnová** (`35` [Q3 A]): přepínač **Směna** (od poslední uzávěrky, k uzavření) a **Dnes** (jen přehled). Uzavření přes potvrzovací dialog, hotovost v pokladně nepovinná, uzávěrka nic nezamyká.
3. **Roční úplný export:** upozornění na osobní údaje → vygenerovat do paměti → systémový výběr → zápis `"wt"` → uvolnit bajty → zpětné čtení (nejvýš 64 MiB + 1 B) → `overUlozeny` → **Ověřeno**. **Ověřené uložení kamkoli** (i do Stažených) vypne připomenutí, tak to dělá `core` (`pripominky()`: `potvrzeno` nebo `overeno`). Sdílení posílá kopii z cache a připomenutí vypne až po odpovědi „Ano“ na kartě ([Q 5]).
4. **Nová závislost nebude:** FileKit 0.15.0 už v projektu je. Dělá jen dialog. Zápis, čtení a cache obstará vlastní `SouboryExportuAndroid`, jediný soubor s výjimkou Z12/Z12b. `filekit_file_paths.xml` a M9 dostanou `export-csv/` ([Q 4]: souhlas s výjimkou a allowlistem). iOS je jen stub `Chyba("Nepodporovano")` a Export dat se tam nenabízí.
5. **PIN je odložený.** Dialog s upozorněním na osobní údaje je zároveň jediným potvrzením obsluhy (`36` [Q 3] B, přijaté riziko R14). VM drží zmrazený příkaz `PrikazExportu`, U2a ho později obalí `PotvrzeniAkceHost` (`CitlivaAkce.EXPORT`).
6. **Roční připomenutí** = informační pruh na Prodeji pod kritickými pruhy ([Q 6]).
7. **Export období a vlastní rozsahy se odkládají** ([Q 7]); `REQ-UE 3` (`KalendarPraha`) proto odpadá.
8. **PR D (mazání) není v rozsahu.** UI připraví stav Ověřeno a místo pro akci.
9. **Otázky: 8** (kap. 10). **Odhad:** UZ1 2,5 d, EX1a 3 d, EX1b 1–1,5 d (EX1 celkem 4–5 d).

---

## 1. Rozsah a rozdělení do PR

| PR | Obsah | Závisí na | Agenti (`15`) | Odhad |
|---|---|---|---|---|
| **UZ1** | **1. commit `core`:** [REQ-UE 1, 2, 4] (`Uzaverky.podleId`, `SouhrnTrzeb.ocekavanaHotovost`, továrny vč. typů exportu); `PokladnaCore.kt` se nemění. **Dál `shared`:** menu Prodeje (pokud ho nepřinese U3), Uzávěrka (Směna/Dnes), uzavření, hotovost, seznam a detail | – | designer, koder sonnet (`core` commit), tester, oponent, **kontrolor-eet** (texty EET, 24/48 h, „nezaevidováno“) | 2,5 d |
| **EX1a** | `SouboryExportu` (Android; iOS stub), `TokUlozeni`, obrazovka Export dat (roky), roční úplný a neúplný export, uložení, ověření, sdílení; Z12/Z12b, M9, `filekit_file_paths.xml`, `PRIVACY.md` | UZ1 | designer/koder, **tester opus** (Ověřeno je podkladem mazání), oponent, **bezpecak**, **kontrolor-eet** (doklad řady, prostředí, texty) | 3 d |
| **EX1b** | roční připomenutí (pruh, tečka v menu), export uzávěrek z obrazovky Export dat | EX1a | designer, tester, oponent, kontrolor-eet (texty) | 1–1,5 d |

**Rozdělení [Q 8]** může rozhodnout i řídicí session. Alternativou je jeden EX1 (diff nad ~1500 řádků).

**Závislosti a zjištění:**

- **FileKit 0.15.0** (`gradle/libs.versions.toml`; 0.16+ vyžaduje CMP 1.12) je v `shared/commonMain` (`libs.filekit.dialogs.compose`). Použije se **jen dialog**:
  - `rememberFileSaverLauncher(dialogSettings, onResult)` a `launch(suggestedName, extension, directory)` (signatury 0.15);
  - z vráceného `PlatformFile` se vezme `Uri`.
  - `FileKitFileProvider` je v manifestu díky FileKitu. Jeho cesty jsou přepsané v `androidApp/src/main/res/xml/filekit_file_paths.xml` (dnes `export-logu/`, `uctenky/`) a hlídá je M9.
- **Session 7c je hotová.** Požadavek `35` kap. 16 proto jde do EX1a jako změna existujícího souboru, M9 a samotestu. Manifest se nemění: SAF `ACTION_CREATE_DOCUMENT` oprávnění nepotřebuje.
- **U3 (Historie):** kdo bude první, zavede menu (kap. 2), druhý přidá řádek. Odkaz na tržbu vede na `Detail(trzbaId)`, pokud U3 existuje, jinak na `Potvrzeni(trzbaId)`.

**Mimo rozsah:**

- roční mazání (PR D), záloha a obnova;
- export období a vlastní rozsahy ([Q 7]);
- iOS implementace souborů;
- tisk uzávěrky (tisk odložen), XLSX, PIN (U2a), automatická záloha po uzávěrce (`06` 5.7);
- odhad „uloženo ve Stažených“ podle URI [D].

---

## 2. Navigace

```
Prodej ─☰─► Menu (bottom sheet): Historie [U3] · Uzávěrka · Export dat (ne iOS) · Nastavení
Uzaverka (Směna | Dnes) ──► Uzaverky (seznam) ──► DetailUzaverky(id)
Uzaverka ─Uzavřít─► DetailUzaverky(id, nova = true)        (Zpět → Prodej, popUpTo Uzaverka)
Uzaverka ─nepotvrzená tržba─► Detail(trzbaId) [U3] | Potvrzeni(trzbaId)
Uzaverka ─OtevrenaRezervace─► QrPlatba(poradCis)
Export(rok?) ──► export uzávěrek [EX1b] · StavEet / Prodej (řešení překážek)
Prodej ─pruh připomenutí─► Export(rok)                    [EX1b]
```

- **Trasy:** `Uzaverka`, `Uzaverky`, `DetailUzaverky(id: Long, nova: Boolean = false)`, `Export(rok: Int? = null)`. V argumentech jen id a rok, nikdy URI ani částky.
- **Vstup [Q 1]:** ☰ nahradí ⚙ a otevře bottom sheet se čtyřmi velkými řádky. Tečka u ☰ a u „Export dat“, dokud platí připomenutí.
- **JEN_OVERENI** (vývojářský režim): Uzávěrka a Export se nenabízejí. Výsledek `JenOvereni` dostane obecnou hlášku (kap. 3.4, 4.6).

---

## 3. Uzávěrka (UZ1)

### 3.1 Obrazovka

- **Přepínač Směna | Dnes**, výchozí Směna [D].
  - **Směna** = `navrh()`. Pokus o doslání trvá až 15–25 s (`35` 0.1c), mezitím „Odesílám čekající tržby…“. Tlačítko Přeskočit nebude [D].
  - **Dnes** = `prehledDne(ted)` a věta „Jen přehled, nic se neukládá.“
- **Hlavička:** „Od poslední uzávěrky 15. 12. 18:05“ (bez předchozí „Od začátku evidence“), pod ní `casOd–casDo`.
- **Akce dole:** **Uzavřít směnu** (64 dp) a sekundárně „Uzávěrky“.

### 3.2 Obsah (`SouhrnTrzeb`, `35` kap. 6.2)

| Řádek | Zdroj | Text a pravidlo |
|---|---|---|
| Prodeje | `pocetProdeju`, `prodejHotove`, `prodejQr` | „23 prodejů · hotově 4 200 Kč · QR 1 230 Kč“ |
| Storna | `pocetStoren`, `stornoHotove`, `stornoPrevod` | „2 storna · z pokladny −80 Kč · převodem −50 Kč“ |
| Vratky bez dokladu | `vratkyBezVazby` | jen ≠ 0: „z toho vratky bez dokladu −30 Kč“ |
| **Celkem** | součet čtyř částek | „Hotově 4 120 Kč · QR 1 180 Kč · celkem 5 300 Kč“ (hotovost obsahuje zaokrouhlení a spropitné; `formatKc`, haléře jen nenulové) |
| Propadlá čísla | `pocetPropadlych` | > 0: „3 nepoužitá čísla QR plateb (propadla, zůstávají v evidenci jako doklad řady)“; číslo mohlo propadnout i u platby zaevidované pod jiným číslem (UZ1, review) |
| EET tržeb směny | `eetPotvrzeno`, `eetCeka`, `eetOdmitnuto` | „Potvrzeno FS 21 · čeká 1 · **nezaevidováno 1**“. `ODMITNUTA` = vždy **„nezaevidováno“** (`35` ke D-7). Nezaevidováno > 0 červeně, čeká > 0 žlutě |
| Nepotvrzené tržby | `nepotvrzene` (≤ 50) | čas, číslo, částka, stav; ťuknutí → detail. **„a další – viz Historie“**, když `eetCeka + eetOdmitnuto > nepotvrzene.size` |
| Fronta celkem | `navrh.fronta: StavFronty` | stav podle chipu `33` 2.5 (i vypnuté nebo nezjištěné odesílání), „Nezaevidováno N – vyžaduje zásah“, „Bez potvrzení FS přes 24 h: N“, „… přes 48 h: N (lhůta doslání uplynula)“ a „Čekající tržby se odesílají dál“ jen když nějaká čeká (UZ1, review), blokace textem `33` 2.5 + odkaz na Stav EET |

V záložce Dnes chybí fronta a nepotvrzené tržby (`prehled` je nevrací).

### 3.3 Hotovost v pokladně (nepovinná, [Q 3])

- **Rozbalovací sekce:** počáteční stav (předvyplněný `navrhPocatku`) a konečný stav (prázdný). Zadávají se celé Kč [D], prázdné pole = `null`. Validace 0–99 999 999 Kč, `NeplatnyVstup(pole)` z `core` jako pojistka.
- **Rozdíl** živě, když jsou vyplněná obě pole: `konec − ocekavanaHotovost(pocatek)` přes [REQ-UE 2], tedy stejný vzorec jako `Uzaverka.rozdilHotovosti`.
  - Zobrazí se přes `formatKc` **včetně haléřů**, pokud nejsou nulové (součty hotovosti haléře mít mohou, i když se zadávají celé Kč).
  - Texty: „Sedí“ / „Chybí 120,50 Kč“ (červeně) / „Přebývá 50 Kč“.
  - Rozdíl uzavření neblokuje.

### 3.4 Uzavření

**Potvrzovací dialog** podle `36` kap. 3.2 (výchozí fokus „Zrušit“, potvrzovací tlačítko v jiné poloze):

> **Uzavřít směnu?** Uloží se neměnný záznam součtů od 15. 12. 18:05 do teď. Uzávěrku nejde změnit ani smazat.
> Storno a odesílání do EET fungují dál; pozdější storno se započítá do další uzávěrky.
> [nepotvrzené > 0] 2 tržby nejsou potvrzené FS (z toho 1 nezaevidovaná) – uzávěrka je zaznamená tak, jak jsou teď.
> [Zrušit]                                [Uzavřít]

**Automat** (`UzaverkaViewModel`): `Nacita → Navrh → (dialog) → Uzavira → Hotovo(id) | Navrh + hláška`.

- `uzavri` běží v **aplikačním scope** (vzor `ProdejRelace.vykonej`, bez mutexu prodeje): odchod z obrazovky operaci nezruší.
- `uzavri` je **jedna zápisová transakce**: chyba znamená rollback. Stav „nejasný“ proto neexistuje.
- Během `Uzavira` je tlačítko zakázané. Dvojí stisk zachytí i `core` (`Neaktualni`).

| `UzaverkaVysledek` | UI |
|---|---|
| `Ok(u)` | `DetailUzaverky(u.id, nova = true)` s pruhem „Uzávěrka uložena“; Zpět → Prodej |
| `OtevrenaRezervace(porad)` | „Nejdřív dokončete nebo zrušte QR platbu č. {porad}.“ + [Otevřít QR platbu] |
| `Neaktualni` | „Mezitím přibyla tržba nebo uzávěrka – součty jsou načtené znovu.“ → `navrh(limitDoslani = 0.seconds)` (bez nového doslání); **zadané hotovosti zůstanou**; dialog až po dalším stisku |
| `NeplatnyVstup(pole)` | chyba u pole |
| `JenOvereni` | „V ověřovacím režimu se uzávěrka neukládá.“ |
| `DbNedostupna`, `Chyba` | „Uzávěrka se neuložila.“ → `navrh(0.seconds)`; hotovosti zůstanou; uživatel může zkusit znovu |

Do logu jde jen typ výsledku a id uzávěrky, žádné částky.

### 3.5 Seznam a detail

- **Seznam:** `seznam(predId, 50)`, od nejnovější.
  - Řádek: „16. 12. 2026 18:05 · 23 prodejů · 5 300 Kč“ a ikona EET při uzávěrce (✓ / ! / ✕).
  - Prázdný seznam: „Zatím žádná uzávěrka.“ Chyba čtení: [Zkusit znovu].
  - **Export uzávěrek tu není**, je jen na obrazovce Export dat (EX1b).
- **Detail:** `podleId(id)` [REQ-UE 1], id z trasy. Obsahuje:
  - čas vytvoření a období;
  - součty podle kap. 3.2;
  - hotovost (počátek, konec, očekávaná, rozdíl);
  - EET a frontu jako **„stav k okamžiku uzávěrky“** (`frontaCeka`, `frontaOdmitnuto`, `frontaPo24h`, `frontaPo48h`, `blokace`) s větou „Aktuální stav najdete ve Stavu EET.“ [D];
  - patičku podle kap. 3.6.

  `Ok(null)` → „Uzávěrka nenalezena.“

### 3.6 Co uzávěrka uzamyká (`35` kap. 6.3, [Q2 A])

**Nic kromě sebe sama.** Text v dialogu a v patičce detailu:

> Uzávěrka je neměnný záznam součtů. Neblokuje storno ani odesílání do EET. Storno tržby z uzavřené směny vznikne jako nová tržba a započítá se do další uzávěrky. Způsob platby tržby nejde změnit vůbec (ani před uzávěrkou).

### 3.7 Prázdná uzávěrka

Prázdná uzávěrka je povolená (`35` [D]). Pozná se podle **`pocetProdeju + pocetStoren == 0`**.

- Text: „Od poslední uzávěrky nebyl žádný prodej.“ a tlačítko **Uzavřít prázdnou směnu** (např. kvůli kontrole hotovosti).
- Dialog: „Uložit uzávěrku bez tržeb?“
- Propadlá čísla (> 0) se ukážou i tady.

---

## 4. Export (EX1a, EX1b)

### 4.1 Obrazovka Export dat (roky)

**Nahoře:**

- pruh prostředí (PLAYGROUND: „Testovací prostředí – soubory mají TEST v názvu a neobsahují ostré tržby.“);
- varování odložené DB (kap. 4.5);
- v EX1b tlačítko **Exportovat uzávěrky** (kap. 4.4).

**Karty roků** z `roky()`, sestupně. Stav roku je **čistá funkce** `stavRoku(RokEvidence): StavRoku` s vyčerpávajícím `when`.

**Relevantní export** = z **nezastaralých** exportů roku první podle pořadí: s `overeno` > s `potvrzeno` > nejnovější.

| `StavRoku` | Podmínka | Text | Akce |
|---|---|---|---|
| `PROBIHA` | `ROK_NEUKONCEN` ∈ překážky | „Rok probíhá. Úplný export bude možný od 1. 1. {rok+1}.“ | [Neúplný export] |
| `BLOKOVANO(p)` | jiné překážky | texty překážek | [Neúplný export] + odkaz na řešení |
| `BEZ_EXPORTU` | bez překážek a relevantního exportu | „Úplný export zatím nevznikl.“ | **[Uložit úplný export]** · [Sdílet] |
| `ZAPSANO(id)` | relevantní bez `potvrzeno` i `overeno` (i `otisk = null`) | **„Export připraven, uložení zatím neověřeno.“** | **[Uložit a ověřit]** · [Sdílet] |
| `POTVRZENO(id)` | `potvrzeno`, bez `overeno` | „Sdíleno {datum}, neověřeno.“ | [Uložit a ověřit] · [Sdílet] |
| `OVERENO(id)` | `overeno` | „Uloženo a ověřeno {datum} · otisk {8 znaků}“ [D] | [Uložit další kopii] · [Sdílet] |
| `ZASTARALY` | jen zastaralé exporty | „Export je zastaralý (po obnově zálohy, smazání roku nebo novém čísle dokladu roku). Vytvořte nový.“ | **[Vytvořit nový export]** |

**Texty překážek** (`PrekazkaUplnosti`):

- `NEPOTVRZENE_TRZBY`: „{n} tržeb roku nemá potvrzení FS (čekají nebo nejsou zaevidované).“ → [Stav EET]
- `OTEVRENA_REZERVACE`: „Rok má nedokončenou QR platbu – dokončete ji nebo zrušte.“ → [Prodej]
- `NEVYRIZENA_QR`: „QR platba zaplacená před restartem řady čeká na rozhodnutí na Prodeji.“ → [Prodej]

**Opakované uložení** relevantního exportu použije `zapisRocni(id)` (otisk je deterministický). `zalozRocni` se volá jen bez relevantního exportu, u zastaralého nebo po `NekonzistentniExport` (kap. 4.7).

### 4.2 Tok uložení (`TokUlozeni`)

```kotlin
sealed interface PrikazExportu {      // zmrazený příkaz (36 kap. 3.1); jen ten + faze do SavedStateHandle
    data class Rocni(val rok: Int, val exportId: Long?) : PrikazExportu      // úplný
    data class RocniNeuplny(val rok: Int) : PrikazExportu
    data object Uzaverky : PrikazExportu                                     // EX1b: všechny (od = do = null)
}
enum class CilAkce { ULOZIT, SDILET }
sealed interface StavToku {
    data object Klid
    data class PotvrditUdaje(val prikaz: PrikazExportu, val cil: CilAkce, val varovani: Set<VarovaniExportu>)
    data object Pripravuje                          // zalozRocni? + zapis*(PametovyCil) na Dispatchers.Default
    data class VybratUmisteni(val nazev: String)    // UI spustí launcher právě jednou (příznak spusteno)
    data object Zapisuje                            // aplikační scope: SouboryExportu.zapis(...)
    data object Overuje                             // aplikační scope, timeout 60 s: precti → overUlozeny / délka
    data class Hotovo(val v: VysledekToku)          // OVERENO(otisk8) | ULOZENO | SDILENO (karta, kap. 4.3)
    data class Chyba(val c: ChybaToku)              // … | PRERUSENO | CTENI | ZBYTEK | VYPRSELO | NEPODPOROVANO
}
```

```
zahaj(prikaz, cil) → PotvrditUdaje ─Zrušit→ Klid
  └ Pokračovat → Pripravuje: Rocni: exportId ?: zalozRocni(rok) → id do SavedStateHandle; zapisRocni(id, PametovyCil)
  │                          ostatní: zapisRocniNeuplny / zapisUzaverky(null, null)      ≠ Ok → Chyba (kap. 4.7)
  ├ ULOZIT → VybratUmisteni ─null→ Klid + „Neuloženo“
  │    └ soubor → Zapisuje ─chyba→ Chyba(ZAPIS) „Zápis selhal; soubor v cíli může být neúplný – smažte ho a uložte znovu.“
  │         └ ok (bajty uvolnit) → Overuje: precti ─PrilisVelky→ Chyba (core se nevolá)
  │                                         ─chyba čtení→ Chyba(CTENI) „Soubor se možná uložil, ale nejde zpětně
  │                                                       přečíst – ověření neproběhlo. Uložte jinam.“
  │              Rocni: overUlozeny(id, bajty) → Hotovo(OVERENO) | Chyba (kap. 4.7)
  │              ostatní: délka přečteného = délka zapsaného → Hotovo(ULOZENO), jinak Chyba(ZBYTEK)
  │              > 60 s → Chyba(VYPRSELO) „Ověření trvalo příliš dlouho. Soubor se možná uložil – uložte jinam.“
  └ SDILET → kap. 4.3
```

**Pořadí a paměť:**

- **Nejdřív vygenerovat, pak vybrat umístění** [D]. Když generování selže, v úložišti uživatele nezůstane prázdný soubor, který by aplikace přes SAF nesměla smazat.
- **Bajty se po zápisu uvolní** (stav je nedrží) a teprve potom se volá `precti`. Ve špičce je tak v paměti přečtená kopie a kopie uvnitř `Sha256` v `core`, ne tři kopie (kap. 9 R5).

**Zápis a ověření v aplikačním scope:**

- `TokUlozeni` je **instance na VM** a launcher spouští VM.
- `Zapisuje` a `Overuje` běží v aplikačním scope (vzor `ProdejRelace`), takže odchod z obrazovky je nezruší. Výsledek se zapíše do DB (`overeno`) i bez VM a karta roku ho ukáže při dalším `roky()`.

**Smrt procesu:**

- Ve **`VybratUmisteni`** přijde výsledek launcheru do nové instance. Bajty se vygenerují znovu: u `Rocni` přes `zapisRocni(id)` (stejný otisk, žádné nové `zalozRocni`), u ostatních znovu.
- V **`Zapisuje`/`Overuje`** po obnově → **`Chyba(PRERUSENO)`**: „Uložení se nedokončilo, soubor v cíli může být neúplný – smažte ho a uložte znovu.“ **Zápis ani launcher se automaticky neopakují** (op D4, bz N6).

**Proč `SavedStateHandle`** (v projektu dosud hlavně pro kroky formulářů – onboarding, prodejce, certifikát): tok tu poprvé přechází přes cizí aktivitu (systémový výběr, sdílení), kde je smrt procesu běžná, a bez fáze by šlo zápis zopakovat naslepo. Ukládá se jen `PrikazExportu` (rok, id, druh), `CilAkce` a `faze`. Bajty, URI, cesty ani částky se neukládají.

**URI a cesty** VM nikdy neloguje ani neukládá. **Ověřeno** = soubor v cíli šel přečíst a je bajtově shodný, ne „je mimo telefon“.

### 4.3 Sdílení (`35` kap. 7.7)

1. `PotvrditUdaje` → `Pripravuje` → `SouboryExportu.kopieProSdileni(nazev, bajty)`: kopie v `cacheDir/export-csv/`, před zápisem úklid souborů starších 24 h.
2. `FileKit.shareFile(PlatformFile(cesta))`. MIME `text/csv` a `FLAG_GRANT_READ_URI_PERMISSION` ověřit na zařízení (jako PDF, `36` 2.4). Kopie se **nemaže synchronně**.
3. **Jen u `Rocni`:** po spuštění sdílení stav **`Hotovo(SDILENO)`** = **trvalá karta** (fáze v `SavedStateHandle`, přežije návrat i smrt procesu): **„Uložili jste soubor mimo telefon (Disk, e-mail, počítač)?“** [Ano] = `potvrd(id)` (vypne připomenutí) · [Ne] = zavřít kartu ([Q 5]). Karta nezávisí na `ON_RESUME`.
4. Neúplný export a export uzávěrek se nepotvrzují ani neověřují přes `core`.

**Ověřené uložení** (`overeno`) vypne připomenutí samo, bez dotazu, i když cíl je ve Stažených. Tak to dělá `core` a nemění se. Text po ověření proto výslovně vyzve ke kopii mimo telefon (kap. 4.5).

### 4.4 Neúplný export a export uzávěrek

- **Neúplný roční** (`zapisRocniNeuplny(rok)`) z karty `PROBIHA`/`BLOKOVANO`: **[Uložit neúplný export]** a **[Poslat neúplný export]** (doplněno 19. 12. 2026: u probíhajícího roku by jinak nešlo e-mailem poslat nic). V upozornění navíc „Neúplný export není doklad celého roku.“ (o připomenutí až s EX1b). Soubor `…_neuplny_v1.csv`. Ukládá se s kontrolou délky (kap. 4.2).
- **Export uzávěrek (EX1b)** z obrazovky Export dat: všechny uzávěrky, `zapisUzaverky(null, null)`; rozsahy odloženy ([Q 7]). **[Exportovat uzávěrky]** a **[Poslat uzávěrky]** (sdílení se nepotvrzuje); bez uzávěrek jsou vypnuté. Skryté jen bez databáze a v `JEN_OVERENI`, chyba čtení roků jim nebrání. Ve zkušebním režimu má upozornění zkušební znění (`45`). Upozornění (bz N7): „**Soubor obsahuje součty tržeb a hotovost. Ukládejte a posílejte ho jen tam, kam nemají přístup cizí lidé.**“ (+ věta o Stažených).
- **Export období** (`zapisObdobi`) ve v1 není ([Q 7]).

### 4.5 Upozornění a texty (závazné podle `35` kap. 7.7)

**Před každým uložením i sdílením** (stav `PotvrditUdaje`). Dialog podle `36` kap. 3.2: výchozí fokus „Zrušit“, „Pokračovat“ v jiné poloze. Je to zároveň jediné potvrzení obsluhy:

> **Export obsahuje osobní údaje.** EIČ (u fyzické osoby často rodné číslo), položky, částky a časy prodejů a identifikátory zpráv EET. Ukládejte a posílejte ho jen tam, kam nemají přístup cizí lidé.
> **Soubor ve složce Stažené (Downloads) zůstává v telefonu** – při ztrátě telefonu přijdete i o export. Uložte ho mimo telefon: Disk, e-mail, počítač.
> [odložené DB > 0] Na telefonu je {n} odložených databází; jejich tržby v exportu nejsou. U úplného ročního exportu navíc „a soubor to neuvádí“ (neúplný export a uzávěrky tu větu nemají); na obrazovce Export dat stejné varování bez ní, i když není žádný rok s čísly dokladů (`UpozorneniPriOtevreni.OdlozeneDb`).
> [odložené DB = −1] Nepodařilo se zjistit, zda na telefonu nejsou odložené databáze s dalšími tržbami.
> [Zrušit]                                [Pokračovat]

**Po ověření:** „Export roku 2027 je uložený a ověřený (soubor je čitelný a shodný). Pokud jste ho uložili do Stažených, zkopírujte ho ještě mimo telefon.“

### 4.6 Prostředí

- **PLAYGROUND:** `core` dá `TEST` do názvu a `prostredi=PLAYGROUND` do metadat. UI ukáže pruh. Připomenutí je vždy prázdné.
- **PRODUKCE:** export funguje i před fází 5 (B-2).
- **JEN_OVERENI:** obrazovky se nenabízejí. `JenOvereni` z kterékoli operace → „V ověřovacím režimu se nic neexportuje.“ a **launcher se nespustí** (test VM).
- **iOS:** `SouboryExportuIos` je stub, Export dat se nenabízí. Kdyby se tok přesto spustil, `Chyba(NEPODPOROVANO)`.

### 4.7 Výsledky `ExportVysledek` (všechny větve)

| Větev | Kde | UI |
|---|---|---|
| `Ok` | vše | pokračuje tok |
| `Neexistuje` | `zalozRocni` (rok bez čísel), id | „Export nebyl nalezen.“ + obnovit `roky()` |
| `NeniUplny(p)` | `zalozRocni` | texty překážek + [Neúplný export] |
| `Zastaraly` | `zapisRocni`, `potvrd`, `overUlozeny` | text `ZASTARALY` + **[Vytvořit nový export]** (`zalozRocni`) |
| `NeplatneObdobi` | rok | chyba programu (log typu) |
| `PrilisVelky` | generování / zpětné čtení | „Export je větší než 64 MiB, nejde vytvořit. Pošlete log podpoře.“ / „Uložený soubor je pro ověření příliš velký.“ |
| `NekonzistentniExport` | `zapisRocni` | „Obsah roku se od prvního exportu změnil.“ + **[Vytvořit nový export]** (`zalozRocni`; starý zůstane bez ověření) · [Sdílet log] |
| `NekonzistentniExport` | `overUlozeny` | „Uložený soubor se liší od exportu (zápis nebyl úplný nebo ho úložiště změnilo). Uložte znovu, nejlépe jinam.“ |
| `NekonzistentniRada(rok, z)` | generování | „V řadě dokladů roku {rok} (zařízení {z}) chybí číslo. Export se nevytvořil. Pošlete log podpoře.“ |
| `NekonzistentniData(id)` | generování | „Data jedné tržby nesouhlasí. Export se nevytvořil. Pošlete log podpoře.“ (id jen do logu) |
| `ChybaZapisu` | `PametovyCil` | „Export se nepodařilo připravit.“ |
| `JenOvereni` | vše | kap. 4.6 |
| `NeverohodnyCas` | `zalozRocni` | „Datum a čas telefonu nejsou ověřené – úplný export teď nejde založit. Potvrďte čas na Prodeji.“ → [Prodej] |
| `DbNedostupna` | vše | „Databáze je teď nedostupná.“ + [Zkusit znovu] |
| `Chyba(typ)` | vše | „Neočekávaná chyba.“ + [Zkusit znovu] · [Sdílet log] |

### 4.8 Co UI připraví pro PR D (mazání se neimplementuje)

> UI mazání, texty a překážky určuje `48` kap. 11; bez PIN, zato s čerstvou kopií exportu v toku mazání.

- `OVERENO` je jediný stav, ze kterého PR D nabídne mazání (`35` 8.1 bod 5). `POTVRZENO` nestačí.
- Doplněno v PR 4 (22. 12. 2026, `48` kap. 19): vstup „Smazat tržby roku … z aplikace…“ je na kartě nejstaršího ukončeného roku, mazání má vlastní obrazovku a pod kartami zůstává řádek o smazaných rocích. Relevantní export se v kap. 4.1 řadí podle id, ne podle času vzniku; zastaralý neúplný export nabídne opakování téhož.
- Původní požadavek na dialog:
  - opsaný rok a varování `35` 8.6;
  - **znovu řekne, že „Ověřeno“ neznamená „uloženo mimo telefon“** (bz N3);
  - nikdy nepoužije text „smazáno z telefonu“.
- **Rozšíření `SouboryExportu` o zálohu a obnovu bude samostatné review** `bezpecaka` (bz N5).

---

## 5. Roční připomenutí (EX1b, `35` kap. 9)

- **Zdroj:** `export.pripominky()` při `ON_RESUME` Prodeje a po návratu z Exportu; čas z hodin `core`. Malý `PripominkaExportuViewModel` [D].
- **Pruh** (informační, neutrální) jen bez kritické karty či pruhu (blokace fronty, tržby přes 48 h nebo opakovaný kód 8, čas, poškozená DB, trezor nedostupný déle než 72 h, chybějící klíč, certifikát končící do 7 dnů (`49`), klon, karta výsledku prodeje, připomínka převzaté hotovosti (`50`)) a jen s prázdným košíkem. **Odmítnuté tržby, odložené DB ani certifikát končící do 30 dnů ho neskrývají** (stav v praxi trvá, pruh by zmizel navždy; u odložených DB změna proti schválenému návrhu, autor 22. 12. 2026). Při více rocích nejstarší rok.
- **Obnovení** také po otevření jádra, při změně počtů fronty a po dokončení zápisu nebo potvrzení exportu.
- **„Za 14 dní“:** během zápisu jsou akce vypnuté; po úspěchu pruh zmizí a další rok se ukáže až po dalším `ON_RESUME`; neúspěch ohlásí krátká věta místo textu pruhu (na dalším řádku by při písmu 1,3 nebyla vidět).
  - `nepotvrzene = 0`: „Uložte export tržeb za rok {rok} mimo telefon.“ [Exportovat] → `Export(rok)` · [Za 14 dní] → `odloz(rok)`.
  - `nepotvrzene > 0`: „Úplný export roku {rok} zatím nejde: {n} tržeb bez potvrzení FS.“ [Stav EET] · [Za 14 dní].
- **Zmizí** po `odloz`, po ověřeném uložení (`overeno`, kamkoli) nebo po „Ano“ na kartě sdílení (`potvrzeno`). Chyba `pripominky()` pruh skryje a jde jen do logu.
- **Debug = PLAYGROUND** (seznam prázdný): připomenutí ověří jen testy VM s fake (R11).

---

## 6. Rozhraní

### 6.1 `Jadro`

```kotlin
interface Jadro {
    // … beze změny …
    val uzaverky: Uzaverky     // 35 kap. 6; fake přes TestovaciTovarny (REQ-UE 4)
    val export: Export         // 35 kap. 7, 9
}
// JadroCore: override val uzaverky get() = core.uzaverky; override val export get() = core.export
```

Rozhraní `core` se použijí přímo (vzor `fronta`, `overeni`), bez kopií typů.

### 6.2 ViewModely

| VM | Volá | Stav |
|---|---|---|
| `UzaverkaViewModel` | `navrh`, `navrh(0.seconds)`, `prehledDne`, `uzavri` (aplikační scope) | `zalozka`, `faze` (`Nacita`/`Navrh`/`Uzavira`), hotovosti (text), `rozdil`, `dialog`, `hlaska` |
| `UzaverkySeznamViewModel` | `seznam(predId, 50)` | stránky, `nacitaDalsi`, chyba |
| `DetailUzaverkyViewModel(id)` | `podleId(id)` | `Uzaverka?`, chyba |
| `ExportViewModel(rok?)` | `roky`, vlastní instance `TokUlozeni` | karty `StavRoku`, odložené DB, `StavToku` |
| `TokUlozeni` (třída, instance na VM) | `zalozRocni`, `zapis*`, `overUlozeny`, `potvrd`, `SouboryExportu`; aplikační scope pro `Zapisuje`/`Overuje` | `StateFlow<StavToku>`, `SavedStateHandle` (příkaz, cíl, fáze) |
| `PripominkaExportuViewModel` | `pripominky`, `odloz` | `RocniExport?` |

Koin jen v `shared` (`AppModule.kt`). `SouboryExportu` je platformní `single` (Android s `Context`) jako `PdfUctenky`.

### 6.3 Platformní část `SouboryExportu`

```kotlin
/** Jediné místo zápisu, čtení a mazání souborů exportu v shared (Z12/Z12b výjimka jen pro Android). */
interface SouboryExportu {
    /** Android: jen content:// s cizí authority; openOutputStream(uri, "wt"), viz níže. */
    suspend fun zapis(cil: PlatformFile, bajty: ByteArray): VysledekSouboru         // Ok | NeplatnyCil | Chyba(typ)
    /** Po blocích s vlastním počítadlem, nejvýš [limit] + 1 B; víc = PrilisVelky. */
    suspend fun precti(zdroj: PlatformFile, limit: Int = LIMIT_64_MIB): CteniSouboru // Ok(bajty) | PrilisVelky | NeplatnyCil | Chyba(typ)
    /** Kopie ve vlastním adresáři (z konstruktoru); název ověřený regexem NazvyExportu; před zápisem uklid(). */
    suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru   // Ok(cesta) | NeplatnyNazev | Chyba(typ)
    /** Na Dispatchers.IO: smaže jen soubory (isFile) s názvem exportu nebo .tmp starší 24 h; listFiles() bez rekurze. */
    suspend fun uklid()
}
```

**Android (`SouboryExportuAndroid`, bz S1, N3, N4):**

- **Cíl a zdroj** jen `content://`, jehož authority **není** `${applicationId}` ani `${applicationId}.*`. Jinak `NeplatnyCil` bez I/O. `file://` a vlastní FileProvider se odmítnou.
- **Režim `"wt"`.** Odmítne-li ho provider výjimkou režimu, je **dovolen ústup na `"w"`**, ale nikdy tichý:
  - zaloguje se typ (`ZapisBezZkraceni`);
  - zpětné ověření je povinné: otisk u ročního, délka u ostatních.
  - Zbytek starého obsahu ověření vždy odhalí → `NekonzistentniExport` / `Chyba(ZBYTEK)`: „Soubor v cíli obsahuje zbytek starého obsahu – uložte do nového souboru.“
- **Čtení** po blocích (např. 64 KiB) s vlastním počítadlem, `available()` ani velikost z providera se nepoužijí.
- **Cache** jen v adresáři předaném konstruktorem (`cacheDir/export-csv`): zápis přes `.tmp` → `Files.move(ATOMIC_MOVE)`; úklid `listFiles()` bez rekurze, `isFile` + regex názvu + `lastModified`.
- **Log** z výjimek jen `e::class.simpleName`, nikdy `message` (může obsahovat URI s účtem).
- **Název** jen z `core` (`ExportInfo.nazevSouboru`, `NazvyExportu`), před použitím ověřen regexem (bez `/`, `..`) jako `NazvyPdf`.

**iOS (`SouboryExportuIos`):** stub, všechny metody vrací `Chyba("Nepodporovano")`, `uklid()` nic nedělá (vzor `NepodporovanyTrezor`). Bez výjimky Z12/Z12b.

**Proč ne čistý FileKit:** režim `"wt"`, limit čtení a kontrolu authority FileKit nezaručuje. `PlatformFile.sink()` by v `commonMain` narazil na Z12b. Rozhodnuto v návrhu (op Q4).

### 6.4 Požadavky na `core` (1. commit UZ1)

| # | Požadavek |
|---|---|
| **REQ-UE 1** | `Uzaverky.podleId(id: Long): UzaverkaVysledek<Uzaverka?>` (label `podleId` existuje) |
| **REQ-UE 2** | veřejná `SouhrnTrzeb.ocekavanaHotovost(pocatek: Halere): Halere` (= počátek + prodej hotově + storno hotově); `Uzaverka.rozdilHotovosti` ji použije |
| ~~REQ-UE 3~~ | `KalendarPraha` – **odpadá** s odložením exportu období ([Q 7]) |
| **REQ-UE 4** | `TestovaciTovarny` (`@JenProTesty`): `souhrnTrzeb`, `trzbaKratce`, `navrhUzaverky` (skutečné `uzavri` ho odmítne jako `Neaktualni`), `uzaverka`, `exportInfo`, `rokEvidence`, `rocniExport` |

### 6.5 CI, manifest, `PRIVACY.md` (EX1a)

**`tools/ci/kontrola-sql.pl` Z12/Z12b (bz N5):**

- `vyjimka_souboru` jen pro **`shared/src/androidMain/kotlin/cz/ok3nko/pokladna/export/SouboryExportuAndroid.kt`**.
- Doplní se hlavička skriptu a `docs/11`.
- Samotest: tentýž token v jiném souboru `shared/…/export/` selže, na povolené cestě projde.
- Z12b nehlídá `openOutputStream`/`"wt"`. Jen se to zapíše, CI se nezpřísňuje (pravidlo autora).

**`filekit_file_paths.xml`:** přesně `<cache-path name="export-csv" path="export-csv/" />` s komentářem „zapisuje jen `SouboryExportuAndroid` (kopie pro sdílení, úklid po 24 h)“.

**`kontrola-manifestu.py` M9:** `M9_POVOLENE += ("cache-path", "export-csv/")`. Samotest:

- povoleno;
- `files-path export-csv/` → chyba;
- `export-csv/x` → chyba;
- duplicita → chyba;
- `../` → chyba;
- zanořená položka → chyba.

Rozšíření allowlistu jen se souhlasem autora ([Q 4]); `bezpecak` souhlasí za těchto podmínek.

**`PRIVACY.md` (cs i en, bz N2):**

> Export CSV obsahuje EIČ (u fyzické osoby často rodné číslo), položky, částky a časy prodejů, POK, stavy EET, UUID zpráv a `transaction_id`. Export uzávěrek obsahuje jen součty. Soubor se ukládá jen systémovým výběrem umístění nebo sdílením. Kopie pro sdílení zůstává v úložišti aplikace a smaže se při dalším spuštění nebo exportu, je-li starší 24 h. Uložené či sdílené soubory aplikace smazat nemůže.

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
←  Export dat                          [ Exportovat uzávěrky ] (EX1b)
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
Po sdílení (karta): Uložili jste soubor mimo telefon?   [ Ne ] [ Ano ]
```

### 7.4 Pruh připomenutí na Prodeji (EX1b)

```
ⓘ Uložte export tržeb za rok 2027 mimo telefon.   [ Exportovat ] [ Za 14 dní ]
```

---

## 8. Testy

**Obecně:**

- VM v `commonTest` s fake `Jadro` (`Uzaverky`, `Export`, `SouboryExportu`) a továrnami [REQ-UE 4];
- preview ve světlém i tmavém režimu a při písmu 130 %; texty v resources;
- **test logu:** jen typy výsledků a id, žádné částky, URI ani cesty. Fake `SouboryExportu` hodí výjimku s URI ve `message` a v logu smí být jen `simpleName` (bz N4).

| PR | Testy |
|---|---|
| UZ1 – `core` | `podleId` (existující, neexistující → `Ok(null)`, `JEN_OVERENI`); `ocekavanaHotovost` = `rozdilHotovosti` (property test); továrny |
| UZ1 – UI | `Nacita` během doslání → `Navrh`; **každá větev `UzaverkaVysledek`**; `Neaktualni` i `DbNedostupna`/`Chyba` → `navrh(0.seconds)`, **hotovost zůstane**; dvojí stisk = jedno `uzavri`; `uzavri` dokončí i po zavření obrazovky; parsování hotovosti (prázdné → `null`, haléře a nad max odmítnuty); rozdíl Sedí/Chybí/Přebývá **i s haléři**; prázdná směna podle `pocetProdeju + pocetStoren == 0`; `ODMITNUTA` → „nezaevidováno“; „a další“ podle součtů (49 nepotvrzených v seznamu, součet 49 → bez „a další“; 50 a součet 51 → s ním); Dnes bez fronty; seznam (stránkování, prázdný, chyba); detail po smrti procesu; `Ok` → detail, Zpět → Prodej |
| EX1a – automat | `stavRoku` vyčerpávající (7 stavů; relevantní export OVERENO > POTVRZENO > nejnovější, zastaralé se nepočítají; `otisk = null` se použije znovu); **každá větev `ExportVysledek`**; `NekonzistentniExport` ze `zapisRocni` → [Vytvořit nový] = `zalozRocni`; **žádné volání `core` ani launcheru bez potvrzení dialogu**; `JenOvereni` → launcher se nespustí; zrušený výběr → `Klid`; chyba zápisu → `precti` se nevolá; chyba čtení po úspěšném zápisu → `Chyba(CTENI)`; > 64 MiB → `PrilisVelky` bez volání `core`; `OutOfMemoryError` z fake `precti` → `PrilisVelky`; timeout 60 s → `Chyba(VYPRSELO)`; neúplný export s nesedící délkou → `Chyba(ZBYTEK)`; existující nezastaralý export → žádné nové `zalozRocni`; **smrt procesu ve `VybratUmisteni`** → `zapisRocni(id)` se stejným id; **obnova ve `Zapisuje`/`Overuje` → `Chyba(PRERUSENO)`, zápis ani launcher se nevolají**; po zápisu stav bajty nedrží; sdílení ročního → karta `Hotovo(SDILENO)` přežije obnovu, `potvrd` jen po „Ano“; neúplný export nikdy `potvrd`/`overUlozeny`; PG pruh; odložené DB > 0 a −1; texty překážek |
| EX1a – Android | instrumentační (`connectedAndroidDeviceTest`, AVD API 31): **`"wt"` zkrátí** (dlouhý → krátký zápis na stejný URI) **i proti `MediaStore.Downloads`**; provider bez `"wt"` (testovací provider) → ústup na `"w"` se zalogovaným typem a zbytek odhalí ověření; **`file://` a vlastní authority → `NeplatnyCil`**; čtení limit + 1 B s počítadlem; kopie jen v `export-csv/`; úklid jen `isFile`, regex názvu, `lastModified`, bez rekurze (podadresář zůstane); neplatný název (`../`, `/`) odmítnut. **Měření paměti:** 64 MiB soubor celým tokem na API 31 |
| EX1a – iOS | kompilace; stub vrací `Chyba("Nepodporovano")`; položka Export dat skrytá |
| EX1a – CI | `kontrola-sql.sh --samotest` (výjimka jen Android cesta); `kontrola-manifestu` samotest M9 (6 případů kap. 6.5) a kontrola nad APK |
| EX1b | připomenutí: nejstarší rok, varianta s `nepotvrzene`, `odloz`, zmizí po `overeno` i `potvrzeno`, chyba → skryto, skryto pod kritickou kartou; export uzávěrek (upozornění N7, kontrola délky) |

**Ruční (emulátor, PG):**

- uložení do Stažených a na Disk (je-li účet);
- zrušení výběru;
- přepsání existujícího souboru kratším;
- „Neuchovávat aktivity“ během výběru a během ověření (→ PRERUSENO);
- sdílení do Gmailu a Disku a karta;
- úklid po 24 h;
- otevření CSV v Excelu, LibreOffice a Numbers;
- uzávěrka s odmítnutou tržbou;
- tmavý režim, písmo 130 %.

Připomenutí ručně ověřit nejde (debug = PG).

---

## 9. Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | API saveru FileKit 0.15 se liší od novější dokumentace | signatury v kap. 1; FileKit dělá jen dialog |
| R2 | iOS nemá implementaci souborů; odchylka `35` 7.7 (úklid bez `completionWithItemsHandler`) | iOS stub a skrytá položka; **odchylka i `NSFileProtectionComplete` se řeší až ve fázi iOS** novým návrhem a review (bz N1) |
| R3 | Smrt procesu během výběru nebo zápisu | `VybratUmisteni` → deterministická regenerace; `Zapisuje`/`Overuje` → `PRERUSENO` bez opakování |
| R4 | „Ověřeno“ se plete s „uloženo mimo telefon“; ověřené uložení do Stažených vypne připomenutí | texty kap. 4.5 a po ověření; PR D to zopakuje; chování `core` se nemění (op D1) |
| R5 | **Paměť** na Androidu 12: přečtená kopie (≤ 64 MiB) + kopie v `Sha256.digest` (`35` 0.1c) | bajty uvolnit před `precti`; **povinné měření na API 31 s 64 MiB**. **Doporučení:** `OutOfMemoryError` kolem `precti` + `overUlozeny` chytat v `shared` jako `PrilisVelky` („pro ověření v tomto telefonu příliš velký“); když měření selže, snížit limit zpětného čtení pro Android (např. 32 MiB). Typický rok ~4 MiB |
| R6 | URI Disku obsahuje účet → únik v logu | jen `simpleName`, URI se neloguje ani neukládá (test) |
| R7 | Obsluha neuzavírá směny | uzávěrka dobrovolná ([Q 2]) |
| R8 | Snímek EET v uzávěrce působí jako aktuální stav | „stav k okamžiku uzávěrky“ + odkaz |
| R9 | `navrh()` čeká až 25 s | indikátor; po chybě a `Neaktualni` `navrh(0.seconds)` |
| R11 | Připomenutí (jen PRODUKCE) nejde ověřit v debug | testy VM s fake; zbytkové riziko jako `36` R13 |
| R12 | Kolize menu s U3 | kdo bude první, zavede menu |
| R13 | „Ano“ na kartě sdílení i po zrušení chooseru (bz N8) | **přijaté riziko**: vypne jen připomenutí, ne podklad mazání |
| R14 | Bez PINu je dialog jedinou autorizací exportu (bz N9) | **přijaté riziko** do U2a; zmrazený příkaz připraven pro `PotvrzeniAkceHost` |

R10 (iOS úklid) odpadá, je součástí R2.

---

## 10. Otázky pro autora (doporučená varianta první)

**Rozhodnutí autora (17. 12. 2026) – návrh SCHVÁLEN:** Q1 A (menu ☰ na Prodeji) · Q2 A (uzávěrka dobrovolná, nepřipomíná se) · Q3 A (hotovost nepovinně, celé Kč, rozdíl neblokuje) · Q4 A (výjimka Z12/Z12b pro `SouboryExportuAndroid.kt` a M9 `export-csv/` přesně podle kap. 6.5) · Q5 A (trvalá karta po sdílení, „Ano“ → `potvrd`) · Q6 A (pruh na Prodeji + tečka v menu) · Q7 A (export období a vlastní rozsahy odloženy) · Q8 A (UZ1 → EX1a → EX1b; rozhodla řídicí session). Související rozhodnutí k vratce (`36` kap. 4.2 bod 10): **úložiště UI nastavení hned** a v Nastavení řádek „Limit vratky bez dokladu“ (výchozí 1 000 Kč) – jde do PR vratky, před UZ1.

**[Q 1] Kde bude vstup do Uzávěrky a Exportu?**
- **A (Recommended):** ikona ☰ na Prodeji místo ⚙ otevře menu Historie · Uzávěrka · Export dat · Nastavení.
- B: řádky v Nastavení.
- C: tlačítko Uzávěrka přímo na Prodeji, Export v Nastavení.

**[Q 2] Bude uzávěrka vázaná na export nebo připomínaná?**
- **A (Recommended):** dobrovolná, export na ní nezávisí, ve v1 se nepřipomíná.
- B: další den měkký pruh „Včerejší směna není uzavřená“.
- C: úplný roční export vyžaduje uzavřenou poslední směnu roku.

**[Q 3] Bude ve v1 hotovost v pokladně?**
- **A (Recommended):** ano, nepovinně, v celých Kč, počátek předvyplněný, rozdíl neblokuje.
- B: jen konečný stav bez rozdílu.
- C: ve v1 ne.

**[Q 4] Povolit výjimku Z12/Z12b pro `SouboryExportuAndroid.kt` a `export-csv/` v M9 (`filekit_file_paths.xml`)?**
- **A (Recommended):** ano, přesně podle kap. 6.5. `bezpecak` souhlasí za podmínek S1 a N1–N9.
- B: ne. Export jen uložením přes systémový výběr, bez sdílení a bez úklidu cache.

**[Q 5] Jak vypnout připomenutí po sdílení ročního exportu?** Ověřené uložení ho vypne vždy samo, tak to dělá `core`.
- **A (Recommended):** po sdílení trvalá karta „Uložili jste soubor mimo telefon?“; až „Ano“ zavolá `potvrd`.
- B: `potvrd` hned při otevření sdílení.
- C: sdílení připomenutí nevypíná nikdy.

**[Q 6] Kde se ukáže roční připomenutí?**
- **A (Recommended):** informační pruh na Prodeji (pod kritickými) s volbami Exportovat / Za 14 dní a tečka v menu.
- B: dialog při prvním otevření v novém roce.
- C: jen tečka v menu a obrazovka Export.

**[Q 7] Export období (měsíc, letos, vlastní rozsah) a rozsahy u exportu uzávěrek ve v1?**
- **A (Recommended):** odložit; ve v1 roční úplný a neúplný export a všechny uzávěrky. Odpadá i požadavek na kalendář v `core`.
- B: zahrnout do EX1b (výběr data, `KalendarPraha` v `core`, +1 d).

**[Q 8] Rozdělení exportu do PR (může rozhodnout i řídicí session)?**
- **A (Recommended):** UZ1 (s commitem `core`) → EX1a (soubory, roky, roční a neúplný export, uložení, ověření, sdílení, CI) → EX1b (připomenutí, export uzávěrek).
- B: UZ1 → jeden EX1 (diff nad ~1500 řádků).

**Drobnosti [D] k potvrzení:**

- výchozí záložka Směna;
- doslání bez tlačítka Přeskočit;
- hotovost v celých Kč;
- uzávěrka v aplikačním scope;
- snímek EET „k okamžiku uzávěrky“;
- generovat před výběrem umístění;
- otisk zkrácený na 8 znaků;
- bez odhadu „Stažené“ podle URI;
- iOS stub se skrytou položkou;
- samostatný VM připomenutí.

---

## 11. Dopady na dokumenty (po schválení; mění řídicí session nebo dokumentarista)

| Soubor | Změna |
|---|---|
| `00` | řádek `40` |
| `12` fáze 4 | „UI uzávěrka a export“ → UZ1, EX1a, EX1b; export období jako odložená položka ([Q 7]) |
| `35` kap. 7.7, 16 | požadavek „session 7c“ → EX1a; iOS (kopie, úklid, ochrana souboru) až ve fázi iOS; ověřené uložení vypíná připomenutí kamkoli (popis stávajícího chování) |
| `36` kap. 2.0 | navigační graf: menu ☰, Uzávěrka, Export |
| `33` kap. 5.1 | lišta Prodeje: ⚙ → ☰ ([Q 1] A) |
| `11` | výjimka Z12/Z12b (Android cesta), M9 `export-csv/`, ruční checklist EX1 |
| `PRIVACY.md` | text kap. 6.5 (cs i en) |
| `tools/ci` | `kontrola-sql.pl` (+ samotest), `kontrola-manifestu.py` M9 (+ samotest) – se souhlasem autora |
| `CLAUDE.md` | beze změny |

## Odkazy

`35` · `36` · `33` · `38` · `06` kap. 5.6, 10 · `13` body 23, 24 · `11` · kód: `core/…/uzaverka/{Uzaverky,UzaverkyDb}.kt`, `core/…/export/{Export,ExportDb}.kt`, `core/…/testovani/TestovaciTovarny.kt`, `core/src/iosMain/…/platform/NepodporovanyTrezor.kt`, `shared/…/jadro/Jadro.kt`, `shared/…/uctenka/{PdfUctenky,SdileniUctenky}.kt`, `shared/…/prodej/ProdejObsah.kt`, `androidApp/…/res/xml/filekit_file_paths.xml`, `tools/ci/kontrola-sql.pl`, `tools/ci/kontrola-manifestu.py`.
