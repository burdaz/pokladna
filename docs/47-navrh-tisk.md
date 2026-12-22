# 47 – Návrh tisku účtenky na Bluetooth tiskárnu (ESC/POS)

Verze v1, 22. 12. 2026, architekt. **Stav: návrh, čeká na posudek oponenta a bezpecaka a na schválení autorem.** Kód se zatím nepíše.

## 0. Rozhodnutí autora a co se mění

**Autor 22. 12. 2026:**
- Tisk se vrací do aplikace naplno, tedy rovnou tisk účtenky, ne jen diagnostika. Neplatí už „tisk do produkce nebude“ (`42` kap. 1a bod 4).
- **Tisk je obecná funkce nezávislá na modelu.** Bude fungovat s jakoukoli běžnou ESC/POS tiskárnou přes obecný ovladač. Referenční kus k ověření je Cashino PTP-II DUAL BT. Žádná logika specifická pro model.
- **Bluetooth Classic (SPP/RFCOMM) na Androidu: ANO.** Android tak podporuje víc tiskáren než iPhone. iPhone zůstává jen u BLE, protože SPP bez MFi neumí.
- **Systémový tisk Androidu (Print Framework, sdílení PDF do tiskových aplikací): ANO, jako doplněk.** Hlavní cestou zůstává vlastní tisk.
- Implementace teď jen pro Android. iOS přijde ve fázi „iOS release“. Společný kód je multiplatformní všude, kde to nic nestojí.

**Mění se tím:**
- `CLAUDE.md`: řádek „Tisk BLE + ESC/POS …“;
- `docs/13`: nový bod 26;
- `docs/06` kap. 8;
- `docs/08` kap. „Omezení iOS“ bod 1;
- `docs/10`: oddíl „Čemu se vyhnout“.

Přesné znění je v kap. 15. Úpravy provede řídicí session až po schválení.

**Referenční tiskárna, body k ověření po vybalení:** primární zdroj se nenašel (rešerše badatele 22. 12. 2026).
- Od prodejců: BT 4.0/4.2 dual mode, 203 DPI, tisková šířka 48 mm = 384 bodů, PIN Classic pravděpodobně `0000`. Původ je pravděpodobně Rongta nebo Xprinter, ale nedoložený.
- Neznámé:
  - GATT služba a charakteristika;
  - zápis s odezvou, nebo bez ní;
  - MTU;
  - podpora `GS v 0` a `ESC *`;
  - odpověď na `DLE EOT`;
  - vyžaduje-li BLE bonding.
- Návrh na těchto údajích nestaví. Ověří je ruční průchod S5 (kap. 12) a výsledek se zapíše do `docs/10`.

## 1. Rozsah

**V rozsahu:**
- obecný ovladač ESC/POS (rastr);
- transport BLE GATT (Android, později iOS) a SPP (jen Android);
- výběr tiskárny, její profil a zkušební tisk v Nastavení, který nahrazuje zrušenou Diagnostiku;
- tisk účtenky a kopie z obrazovky Účtenka;
- tisk ve zkušebním režimu;
- systémový tisk Androidu z PDF jako doplněk;
- oprávnění, manifest, kontrola M8, `PRIVACY.md`;
- testy a ruční S5.

**Mimo rozsah:**
- tisk uzávěrky (později přes stejnou službu);
- automatický tisk po každém prodeji (účtenka jen na žádost, § 16 ZOS);
- tisk QR kódu;
- MFi SDK (Epson, Star);
- Wi-Fi a USB tiskárny (kromě systémového tisku);
- stav papíru (TI12);
- „cat printers“ s proprietárním protokolem;
- telemetrie.

## 2. Výchozí stav v kódu (`main` = c512e44c)

| Co | Kde | Stav |
|---|---|---|
| `BlePrinter` (Kable): sken 8 s, připojení, výběr charakteristiky (známé služby → první zapisovatelná mimo standardní), bloky `packetSize = 20`, `delay(15)` u zápisu bez odezvy | `shared/src/commonMain/.../printing/BlePrinter.kt` | nic ho nevolá; `object` s měnitelným stavem, chyby přes `error("…")` s českým textem |
| `EscPos`: `init`, `align`, `bold`, `size`, `textAscii`, `textCp852`, `feed`, `raster` (`GS v 0`, pruhy max. 255 řádků), `testReceipt` | `.../printing/EscPos.kt` | buffer `ArrayList<Byte>` (boxing), pixel jako lambda; obsahuje CP852 |
| `awaitBluetooth` (`expect`), Android přes deprecated `BluetoothAdapter.getDefaultAdapter()` | `.../printing/BluetoothStatus*.kt` | funkční |
| Kable 0.46.0 | `gradle/libs.versions.toml:20`, `shared/build.gradle.kts:71` | závislost v buildu je; nová se nepřidává |
| Model účtenky, `Rozvrzeni` s `MeridloTextu`, `TextovaUctenka` (32/48 znaků) | `core/.../uctenka/` | hotové (#73, #139) |
| `KanalUctenky.TISK`, `vydana_uctenka.kanal IN (…,'TISK',…)`, kopie podle PDF/TISK/EMAIL (U3) | `core/.../EvidenceUctenek.kt`, schéma v1 | hotové, **beze změny schématu** |
| PDF: `RozmeryPdf.sestav(radky, meridlo)` → prvky, Android `PdfDocument` + `Paint` | `shared/.../uctenka/PdfUctenky*.kt` | vzor pro rastr |
| Zkušební výtisk: texty „ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ“ jsou **v modelu** (`nactiTextyUctenky(zkusebni)`) | `ZkusebniVytiskTest` | tisk je převezme automaticky |
| Oprávnění Bluetooth odebrána (B-D6), M8 je odmítá i v samotestu („tisk odložen“) | `androidApp/.../AndroidManifest.xml:12`, `tools/ci/kontrola-manifestu.py:1193–1194` | vrátit (kap. 10) |
| `docs/34` U23: „u budoucího tisku zápis až po odeslání tiskárně (rozhodne PR tisku)“ | `34` kap. 9.2 | rozhoduje TI4, doporučení se liší |

## 3. Architektura

Vše je v `shared` (`docs/13` bod 6: tisk = `shared`). Modul `eet` se nemění. Modul `core` se nemění kromě případného drobného zobecnění, které nevyžaduje (TI3). Schéma DB se nemění.

```
shared/commonMain/printing/
  ProfilTiskarny, DruhPripojeni, PrikazRastru      – profil a jeho validace
  TransportTisku (interface), PripojeniTisku          – abstrakce BLE/SPP
  BleTransport (Kable; commonMain → Android i iOS)    – z dnešního BlePrinter
  EscPos (ByteArray builder)                           – jen standardní příkazy
  RastrUctenky (rozvržení v px) + KreslicRastru (expect/interface) → Pruh1bit
  Odesilac (bloky, prodleva, průběh, watchdog)
  TiskovaSluzba (stavový automat, jedna úloha naráz, scope procesu)
  UlozisteTiskarny (interface)
shared/androidMain/printing/
  SppTransport (RFCOMM), KreslicRastruAndroid (Canvas/Bitmap), UlozisteTiskarnySoubor,
  StavBluetoothAndroid (BluetoothManager z Contextu), OpravneniBluetooth (žádost za běhu),
  SystemovyTisk (PrintManager + PrintDocumentAdapter nad PDF)
shared/iosMain/printing/
  KreslicRastruIos = zatím „nepodporováno“ (UI tisk skryje); BLE transport už ze commonMain
shared/commonMain/nastaveni/tiskarna/  – obrazovka Nastavení › Tiskárna + ViewModel
shared/commonMain/uctenka/             – tlačítko Vytisknout, stav tisku v UctenkaUiState
```

DI: Koin `single` v každém procesu (hlavní i `:zkouska`) pro `TiskovaSluzba`, transporty a `UlozisteTiskarny`. Do `eet` a `core` se Koin nezavádí.

## 4. Rozhraní a typy (signatury, ne kód)

```kotlin
enum class DruhPripojeni { BLE, SPP }            // SPP jen Android
enum class PrikazRastru { GS_V_0, ESC_HVEZDICKA } // GS v 0 výchozí; ESC * 33 (24 bodů, dvojitá hustota) záloha

/** Uložený profil; toString bez adresy a názvu. */
data class ProfilTiskarny(
    val verze: Int = 1,
    val druh: DruhPripojeni,
    val adresa: String,            // Android MAC "AA:BB:…", iOS UUID periferie
    val nazev: String,             // jen pro UI; očištěný (bez řídicích znaků, max. 40 znaků)
    val sirkaBodu: Int,            // 384 (58 mm) | 576 (80 mm)
    val paketB: Int,               // BLE výchozí 20; SPP výchozí 256; rozsah 20..512
    val prodlevaMs: Int,           // BLE bez odezvy 15, s odezvou 0; SPP 10; rozsah 0..100
    val prikazRastru: PrikazRastru = PrikazRastru.GS_V_0,
    val ble: BleCil? = null,       // zjištěno autodetekcí při výběru, pak se používá napřímo
    val overeno: Boolean = false,  // obsluha potvrdila zkušební tisk
)
data class BleCil(val sluzba: String, val charakteristika: String, val sOdezvou: Boolean)

interface UlozisteTiskarny {
    fun nacti(): ProfilTiskarny?           // poškozený nebo neznámý formát = null (jako nenastaveno), nikdy výjimka
    fun uloz(p: ProfilTiskarny): Boolean   // atomicky: tmp + rename
    fun zapomen()
}

/** Nalezené nebo spárované zařízení pro výběr. */
class KandidatTiskarny(val druh: DruhPripojeni, val adresa: String, val nazev: String,
                       val rssi: Int?, val inzerujeZnamouSluzbu: Boolean)

interface TransportTisku {
    val druh: DruhPripojeni
    /** BLE: sken [trvaniMs]; SPP: spárovaná zařízení typu CLASSIC/DUAL (bez skenu). */
    fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>>
    /** Připojí a (BLE) najde zapisovatelnou charakteristiku; timeout uvnitř. */
    suspend fun pripoj(p: ProfilTiskarny): VysledekPripojeni
}
sealed interface VysledekPripojeni {
    class Ok(val spojeni: PripojeniTisku, val zjistenyBle: BleCil?, val maxZapisB: Int) : VysledekPripojeni
    data object Nedostupna : VysledekPripojeni          // vypnutá, mimo dosah, obsazená jiným telefonem
    data object Nekompatibilni : VysledekPripojeni      // BLE bez zapisovatelné charakteristiky; SPP bez služby 1101
    data class Chyba(val typ: String) : VysledekPripojeni
}
interface PripojeniTisku : AutoCloseable-like {
    suspend fun zapis(blok: ByteArray)    // BLE: write/writeWithoutResponse; SPP: OutputStream.write + flush
    suspend fun zavri()
}

/** Vykreslí jeden pruh rastru (řádky [odY] až [odY]+[vyska]) jako 1bit, MSB vlevo, sirkaBodu/8 B na řádek. */
interface KreslicRastru {
    fun pripravit(u: Uctenka, sirkaBodu: Int): PlanRastru?   // null = platforma nepodporuje (iOS do „iOS release“)
}
class PlanRastru(val vyska: Int, val pruh: (odY: Int, vyska: Int) -> ByteArray)

sealed interface ZadaniTisku {
    data class Uctenka(val trzbaId: TrzbaId, val popisSortimentu: String?) : ZadaniTisku
    data object ZkusebniStranka : ZadaniTisku
}

class TiskovaSluzba(/* transporty, uloziste, kreslic, zdrojJadra, texty, stavBt, hodiny, logger */) {
    val stav: StateFlow<StavTisku>
    fun tiskni(z: ZadaniTisku): Boolean     // false = už běží jiná úloha
    fun zrus()
}
```

**Stav tisku:**

```kotlin
sealed interface StavTisku {
    data object Necinny
    data object Pripojovani
    data class Odesilani(val odeslanoB: Int, val celkemB: Int)
    data object Dotisk
    data class Hotovo(val kopie: Boolean, val nouzove: Boolean)
    data class Chyba(val druh: ChybaTisku, val vydaniZapsano: Boolean)
}

enum class ChybaTisku {
    BEZ_TISKARNY,
    CHYBI_OPRAVNENI,
    BT_VYPNUTY,
    BT_NEPODPOROVAN,
    NEDOSTUPNA,
    NEKOMPATIBILNI,
    ZAPIS_VYDANI,
    LIMIT,
    PRILIS_DLOUHA,
    PRERUSENO,
    ZRUSENO,
    NEPODPOROVANO_PLATFORMOU,
}
```

## 5. Transporty

### 5.1 BLE GATT (`BleTransport`, commonMain, Kable 0.46.0)

- Vzniká z `BlePrinter`. Místo `object` je to třída a místo textů v `error()` vrací typované výsledky. Pořadí známých služeb zůstává podle `docs/10`. Pak následuje obecný fallback: první zapisovatelná charakteristika mimo standardní služby.
- **Autodetekce při výběru:** zvolená služba, charakteristika a typ zápisu se uloží do `ProfilTiskarny.ble`. Další připojení je použije napřímo. Když je tiskárna už nenabízí (jiný firmware), přejde se na heuristiku a profil se aktualizuje.
- **Typ zápisu:** když charakteristika umí zápis s odezvou, má přednost. Dává řízení toku na úrovni ATT a je pomalejší, ale spolehlivější. Zápis bez odezvy se použije jen tehdy, když jiný chybí, a pak s `prodlevaMs`.
  - [ODCHYLKA] Dnešní kód preferuje zápis bez odezvy. Gprinter (`docs/10`) tiskne s velkými pakety nesmysly, protože nemá řízení toku.
- **Paket:** výchozí 20 B (`CLAUDE.md`). Větší jen po zkušebním tisku a potvrzení obsluhou: `min(maxZapisB, 180)` (TI6).
  - Kable při připojení vyjednává MTU 517 (`09` S5). Na velikosti bloku to nic nemění, ověří se jen, že to tiskárně nevadí.
- **Připojení k uložené tiskárně:**
  - Android: `getRemoteDevice(MAC)` / Kable `Peripheral` z identifikátoru. **Ověří koder**, zda to Kable 0.46 umí bez skenu. Jinak se použije krátký sken (max. 5 s) filtrovaný na adresu, k tomu je potřeba `BLUETOOTH_SCAN`.
  - iOS: `retrievePeripherals(withIdentifiers:)`, později.
- **Timeout:** připojení včetně discovery 12 s. Zápis bloku s odezvou 5 s. Watchdog: 10 s bez postupu = `PRERUSENO`.

### 5.2 SPP / RFCOMM (`SppTransport`, jen androidMain)

- **Kandidáti** jsou jen spárovaná zařízení (`BluetoothAdapter.bondedDevices`, typ CLASSIC nebo DUAL). V aplikaci se Classic nehledá.
  - Párování (PIN obvykle `0000`/`1234`) dělá systém. Aplikace k němu nabídne tlačítko „Spárovat v Nastavení telefonu“ (`Settings.ACTION_BLUETOOTH_SETTINGS`).
  - Odpadá tak `BLUETOOTH_SCAN` pro Classic a celé UI párování.
- **Připojení:**
  - `createRfcommSocketToServiceRecord(00001101-0000-1000-8000-00805F9B34FB)`, při selhání `createInsecureRfcommSocketToServiceRecord`;
  - `connect()` běží blokující na `Dispatchers.IO`;
  - timeout 12 s se vynutí zavřením socketu z jiného vlákna;
  - zrušení korutiny také zavře socket.
- **Zápis:** `OutputStream.write(blok)` + `flush()`. Výchozí blok 256 B a prodleva 10 ms, tedy nejvýš asi 25 kB/s, což zhruba odpovídá rychlosti tisku.
  - RFCOMM má řízení toku, levné moduly ale nehlídají buffer tiskové hlavy. Ověří S5.
- **Výhody proti BLE:**
  - mnoho levných tiskáren umí jen Classic;
  - je výrazně rychlejší (kap. 6.4);
  - dual-mode tiskárny reálně běží hlavně přes SPP.

### 5.3 Výběr transportu ve výběru tiskárny (Android)

Obrazovka výběru má dva oddíly:
1. **„Spárované v telefonu“ (Bluetooth)** – SPP, nahoře. Doporučená cesta na Androidu.
2. **„Hledat v okolí (Bluetooth LE)“** – tlačítko spustí sken na 8 s. U zařízení, která inzerují známou službu tiskárny, je štítek „tiskárna“. Zařízení bez názvu jsou skrytá.

Dual-mode tiskárna se může objevit v obou oddílech, často pod jinou adresou. Uloží se, co obsluha zvolí. Na iOS je jen oddíl 2.

### 5.4 Systémový tisk Androidu (doplněk, `SystemovyTisk`)

- Na obrazovce Účtenka je sekundární volba „Vytisknout přes systém…“. Spustí `PrintManager.print(název, PrintDocumentAdapter nad existujícím PDF 80 mm)`.
- Funguje s každou tiskárnou, pro kterou má telefon tiskovou službu: Mopria, Wi-Fi a AirPrint-like tiskárny, výrobcem dodaná služba nebo služba RawBT.
- Nepotřebuje oprávnění ani novou závislost. Vyžaduje kontext Activity.
- **Kanál `TISK`** se zapíše před předáním systému. Je to stejný vzor jako u PDF (U23): systém výsledek tisku spolehlivě nehlásí.
- **Sdílení PDF do RawBT a podobných aplikací funguje už dnes** přes „Poslat nebo uložit PDF“ (kanál PDF). Vlastní integrace s RawBT ani s jinými aplikacemi třetích stran se nedělá. Do návodu (kap. 12.2) se jen doplní.
- iOS: obdoba `UIPrintInteractionController` (AirPrint) ve fázi „iOS release“, volitelně.

## 6. Rastr a ESC/POS

### 6.1 Renderer

**Varianty:**

| | Varianta | + | − |
|---|---|---|---|
| R-A | **Rozvržení společné (`Rozvrzeni` + zobecněné `RozmeryPdf.sestav`), kreslení platformou:** Android `Canvas` do `Bitmap` po pruzích, iOS CoreGraphics později | stejný princip i písmo jako PDF, ověřený `Paint.measureText`, diakritika z písma systému; rozvržení je testovatelné na JVM | iOS kreslič zvlášť (malý) |
| R-B | Compose `ImageBitmap` + `TextMeasurer` mimo kompozici (commonMain) | jeden kreslič pro obě platformy | offscreen `FontFamily.Resolver`/`Density` mimo UI není v CMP ověřený, na hostu netestovatelné, riziko odlišného písma |
| R-C | Textový režim ESC/POS + kódová stránka | malá data, rychlé | diakritika závisí na modelu (zakázáno autorem) |

**Doporučeno R-A (TI3):** `RozmeryPdf.sestav` se zobecní na `RozmeryVystupu`, parametrizované šířkou, okrajem, písmem, nadpisem, řádkováním a čarou.
- PDF zůstává v bodech beze změny výstupu (golden testy PDF hlídají shodu).
- Rastr 58 mm:
  - šířka 384 px, okraj 4 px;
  - písmo 22 px, tučné jako `DEFAULT_BOLD`, nadpis 30 px;
  - čára 2 px.
- Na řádek se tak vejde přibližně 32 znaků, stejně jako u textu 32 a písma A ESC/POS.
- 80 mm = 576 px, písmo stejné, řádek je delší.
- **Náhled, PDF, rastr i `TextovaUctenka` prochází stejný `Rozvrzeni`.** Obsah a pořadí řádků jsou shodné, liší se jen zalomení podle šířky.

**1 bit:** kreslí se s antialiasingem do pruhu ARGB 384 × ≤ 256 řádků (asi 0,4 MB). Na 1 bit se převádí prahem luminance 50 % (konstanta), bez ditheringu: jde jen o text a čáry. Pruhy se generují líně. Paměť nezávisí na délce účtenky.

**Limit délky:** `vyska > 16 000` řádků (asi 2 m) → `PRILIS_DLOUHA`, obdoba U15. 200 položek se vejde.

### 6.2 Příkazy (jen standardní ESC/POS)

| Účel | Příkaz |
|---|---|
| reset | `ESC @` |
| rastr (výchozí) | `GS v 0 m=0 xL xH yL yH` + data; pruh **max. 128 řádků** (dnes 255; menší pruh šetří buffer levných tiskáren, S5 ověří) |
| rastr (záloha) | `ESC 3 24` (řádkování 24 bodů) + po 24 řádcích `ESC * 33 nL nH` + sloupcová data + `LF`; nakonec `ESC 2` |
| prázdné řádky | `ESC J n` (posun o n bodů, n ≤ 255) místo posílání nul: ušetří 30–40 % dat |
| konec | `ESC d 4` (posun papíru) |

- **Odstraní se:** `textCp852`, objekt `Cp852`, `align`, `bold` a `size` z cesty účtenky. Kódové stránky se nepoužijí (rozhodnutí autora).
- `textAscii` zůstane jen pro řádek zkušební stránky, který ověřuje textový režim (diagnostika „tiskárna rozumí ESC/POS“).
- `EscPos` přejde na rostoucí `ByteArray` místo `ArrayList<Byte>`. Rastr se nevytváří celý v paměti: generuje se po pruzích a streamuje do `Odesilac`.

### 6.3 Odesílání (`Odesilac`, commonMain)

- Vstupem je sekvence bajtů po pruzích, výstupem bloky `paketB`. Mezi bloky je `prodlevaMs`: u BLE jen při zápisu bez odezvy, u SPP vždy.
- Průběh se hlásí po blocích (`Odesilani(odeslanoB, celkemB)`). `celkemB` je známé předem z `PlanRastru.vyska`.
- Po posledním bloku následuje `Dotisk`: čeká se `min(5 s, vyska / 8 / 60 mm·s⁻¹)`, potom odpojení. Předčasné odpojení BLE u některých tiskáren zahodí konec bufferu.

### 6.4 Odhad rychlosti (pro rozhodnutí TI6)

Účtenka 58 mm, asi 30 řádků textu, je asi 900 řádků rastru × 48 B ≈ 43 kB. S `ESC J` je to asi 28 kB.

| Cesta | Odhad |
|---|---|
| BLE 20 B, bez odezvy, 15 ms | ≈ 1 400 bloků → **≈ 21–28 s** (na stánku nepoužitelné) |
| BLE 20 B s odezvou (interval 7,5–30 ms) | ≈ 10–40 s |
| BLE 180 B (po ověření) | ≈ 2–4 s |
| SPP 256 B / 10 ms | ≈ 1–2 s přenos, tisk ≈ 2 s (rychlost hlavy) |

Bezpečných 20 B je proto jen start. Zkušební tisk nabídne zrychlení (kap. 7.2). Na Androidu se u dual-mode tiskáren doporučí SPP.

## 7. Nastavení › Tiskárna (výběr, profil, zkušební tisk)

### 7.1 Obrazovka

- **Stav:**
  - „Žádná tiskárna“, nebo název, druh („Bluetooth“ / „Bluetooth LE“) a šířka;
  - „Ověřeno zkušebním tiskem“ ano/ne.
- **Vybrat tiskárnu:** při prvním ťuknutí se Android zeptá na oprávnění (kap. 10.2), potom výběr podle kap. 5.3. Po výběru:
  - autodetekce (připojení, u BLE charakteristika);
  - ihned zkušební tisk;
  - otázka „Vytiskla se zkušební stránka čitelně?“ s volbami Ano / Ne.
- **Ne → průvodce zkouší postupně** (vždy jedna změna a nový zkušební tisk):
  - (1) BLE: zápis s odezvou;
  - (2) `ESC *` místo `GS v 0`;
  - (3) druhá šířka 58 ↔ 80 mm;
  - (4) u dual-mode připomenutí druhé cesty (spárovat a zvolit „Spárované“).
  - Když nic nepomůže: text „Tiskárna asi nepodporuje ESC/POS rastr“, odkaz na návod (kap. 12.2) a na systémový tisk.
- **Zrychlit tisk** (jen BLE, po „Ano“): zkušební tisk s blokem `min(maxZapisB, 180)`. Uloží se jen po „Ano“. Při „Ne“ se vrátí 20 B.
- **Pokročilé (sbalené):**
  - šířka 58/80 mm;
  - velikost bloku (20–512 B);
  - prodleva (0–100 ms);
  - příkaz rastru;
  - u BLE zápis s odezvou ano/ne.
  - Každá změna nastaví `overeno=false`, dokud neproběhne zkušební tisk.
- **Zkušební tisk:** kdykoli znovu.
- **Zapomenout tiskárnu:** smaže profil. Systémové spárování zůstane, aplikace ho nemění.

### 7.2 Zkušební stránka

Obsah:
- nadpis „TEST TISKÁRNY – NENÍ ÚČTENKA“, rastrem s diakritikou „Příliš žluťoučký kůň úpěl ďábelské ódy“;
- pravítko šířky s rámečkem přes celých `sirkaBodu`, podle kterého se pozná špatná šířka;
- šachovnice a diagonála, podle kterých se pozná rozpad dat při velkém bloku;
- jeden řádek ASCII textem `ESC/POS TEXT OK`;
- verze aplikace a parametry profilu (druh, šířka, blok, prodleva, příkaz);
- **bez** adresy zařízení a bez údajů prodejce.

Zkušební stránka nic nezapisuje do DB.

### 7.3 Uložení profilu

| | Varianta | + | − |
|---|---|---|---|
| U-A | **Malý soubor JSON mimo DB** (`noBackupFilesDir/tiskarna.json`, iOS Application Support s `isExcludedFromBackup`), atomický zápis | nastavení zařízení, ne evidence; sdílí ho hlavní i zkušební proces (tiskárna se nevybírá dvakrát); nezávisí na otevřené DB ani na obnově; debug má vlastní (jiné app ID) | další malý soubor; souběh dvou procesů = poslední zápis vyhrává (přijatelné) |
| U-B | `nastaveni` v evidenční DB (`tisk.*`) | existující mechanismus | DB per prostředí: zkouška by měla vlastní výběr a při nové zkoušce by ho ztratila; obnova zálohy cizí klíče zahazuje (`ObnovaKliceTest`); zápis vyžaduje otevřenou DB |
| U-C | SharedPreferences | jednoduché | mezi procesy nespolehlivé (`MODE_MULTI_PROCESS` deprecated) |

**Doporučeno U-A (TI5).** Soubor se čte při každém tisku. Poškozený soubor se bere jako „nenastaveno“ a nikdy nespadne. V zálohách ani v exportu není (`dataExtractionRules` vylučuje vše).

## 8. Tisk účtenky (obrazovka Účtenka)

### 8.1 UI

- **S nastavenou tiskárnou je hlavní tlačítko „Vytisknout“.** „Poslat nebo uložit PDF“ je sekundární. Volba „Vytisknout přes systém…“ je v přetečení (jen Android).
- **Bez tiskárny** zůstává rozložení jako dnes. Navíc je odkaz „Nastavit tiskárnu“ (Nastavení › Tiskárna) a „Vytisknout přes systém…“.
- Před tiskem kopie je tam jako u PDF text „Bude označeno KOPIE“. `dalsiPdfJeKopie` se přejmenuje na `dalsiVydaniJeKopie`.
- **Během tisku:** průběh v % a tlačítko „Zrušit“. Obrazovku lze opustit, tisk doběhne, protože úloha běží ve scope procesu, ne ViewModelu.
- **Po chybě:**
  - text podle `ChybaTisku` bez technických detailů a tlačítko „Zkusit znovu“;
  - je-li `vydaniZapsano`, s poznámkou „Další výtisk bude označen KOPIE“;
  - u `CHYBI_OPRAVNENI` tlačítko „Povolit“ (při trvalém zamítnutí do nastavení aplikace);
  - u `BT_VYPNUTY` tlačítko „Zapnout Bluetooth“ (`ACTION_REQUEST_ENABLE`);
  - u `NEDOSTUPNA` text „Je tiskárna zapnutá a v dosahu?“.
- **Tisk přímo z Potvrzení** (jedno ťuknutí) se v1 nedělá (Q3, kap. 16). Cesta je Potvrzení → Účtenka → Vytisknout: obrazovka Účtenka řeší popis sortimentu u tržby bez položek a chybějícího prodejce.

### 8.2 Okamžik zápisu vydání (TI4)

`34` U23 zapisuje vydání **před** výstupem (PDF). Pro tisk nechal otevřené „až po odeslání“.

| | Kdy se zapíše `vydana_uctenka(TISK)` | + | − |
|---|---|---|---|
| Z-A | před připojením (jako PDF) | jednoduché, shodné s PDF | nejčastější selhání (vypnutá tiskárna, BT, dosah) spotřebují originál → zákazník dostane „KOPIE“ |
| **Z-B** | **po úspěšném připojení, před odesláním dat** | většina selhání nastane před zápisem a nic nespotřebuje; obsah (KOPIE ano/ne) určuje zápis jako dnes, žádné nové API v `core`; pád ani výpadek nikdy nevydá dva originály | vypadne-li spojení nebo dojde-li papír během tisku, další výtisk je „KOPIE“ (neškodné, U23) |
| Z-C | po odeslání posledního bloku | originál se nespotřebuje ani při přerušení | obsah se určuje před zápisem (`nacti`), pak zápis → souběh a riziko **dvou originálů** (pád nebo selhání zápisu po vytištění); „odesláno“ ≠ „vytištěno“ (papír), takže výhoda je zdánlivá |

**Doporučeno Z-B.** Mění doporučení v `34` kap. 9.2 („u budoucího tisku až po odeslání“). Po schválení se tam doplní odkaz.

### 8.3 Stavový automat `TiskovaSluzba` (jedna úloha naráz, `Mutex`)

```
Necinny
  └ tiskni(z) ─► kontrola: profil? oprávnění? BT zapnutý? platforma umí rastr?
                 └ ne ─► Chyba(BEZ_TISKARNY | CHYBI_OPRAVNENI | BT_VYPNUTY | BT_NEPODPOROVAN | NEPODPOROVANO_PLATFORMOU, zapsano=false)
  ─► Pripojovani (timeout 12 s)
                 └ Nedostupna/Nekompatibilni/Chyba ─► Chyba(…, zapsano=false)
                 └ Ok: BLE cíl se liší od profilu ─► profil aktualizovat (ne overeno)
  ─► [jen Uctenka] uctenky.vydej(trzba, TISK, popis, texty)          ← jediný zápis do DB
                 └ LimitVydani ─► Chyba(LIMIT, false)
                 └ jiná chyba bez nouzového vydání ─► Chyba(ZAPIS_VYDANI, false)
                 └ Ok(zaznamenano=false) ─► pokračuje jako KOPIE, nouzove=true (U17)
  ─► kreslic.pripravit(uctenka, sirka) ─► null ─► Chyba(NEPODPOROVANO_PLATFORMOU) / vyska>limit ─► Chyba(PRILIS_DLOUHA, true)
  ─► Odesilani(odeslano, celkem)  (pruhy → EscPos → Odesilac → spojeni.zapis)
                 └ odpojení / watchdog ─► Chyba(PRERUSENO, zapsano=true)
                 └ zrus() ─► Chyba(ZRUSENO, zapsano=…)
  ─► Dotisk ─► spojeni.zavri() ─► Hotovo(kopie, nouzove)
  (spojení se zavře vždy ve finally; NonCancellable)
```

**Pravidla:**
- **Tisk neblokuje prodej ani frontu EET.**
  - Běží ve vlastním `CoroutineScope(SupervisorJob() + Dispatchers.Default)` služby. SPP I/O běží na `IO`.
  - Žádná DB transakce neběží přes I/O tiskárny: `vydej` je krátká transakce před odesláním.
  - Žádný wake lock ani služba v popředí.
  - Prodej, fronta i `RelacePokladny` o tisku nevědí.
- **Tisk nemění data tržby.** Jediný zápis je `vydana_uctenka` přes existující `UctenkyService.vydej(TISK)`. `<v4:Data>`, stav ani fronta se nemění. Hlídá to test s fake jádrem, viz kap. 11.
- Druhý `tiskni` během běžící úlohy vrátí `false` a UI tlačítko vypne. Dvojí ťuknutí tak znamená jedno vydání.
- Spojení se drží jen po dobu úlohy (připojit → tisk → odpojit). Udržování spojení mezi tisky je možná optimalizace po S5, v1 ji nemá.
- **Log:** jen druh (`BLE`/`SPP`), fáze, `ChybaTisku`, velikost dat, `trzba.id` a doba trvání. **Nikdy** adresu, název zařízení, obsah účtenky ani text výjimky (jen `simpleName`).

## 9. Zkušební režim (oddělený proces `:zkouska`)

**Doporučeno: zkouška smí tisknout (TI8).**
- Tiskne se stejná `Uctenka`. Texty zkoušky („ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ“ nahoře i dole, „Zkouška č.“, „Tržba nebyla zaevidována“, prodejce „UKÁZKA“, bez EIČ) jsou už v modelu (`nactiTextyUctenky(zkusebni=true)`). Tisk je tedy nemůže vynechat.
- Test na úrovni rastru potvrdí, že plán kreslení dostává stejné řádky.
- Profil tiskárny (U-A) sdílí zkouška s ostrou pokladnou, takže obsluha si tiskárnu vyzkouší ve zkoušce a v ostrém provozu ji nevybírá znovu.
- Nastavení › Tiskárna je dostupné i ve zkoušce (nepatří do `TRASY_BEZ_ZKOUSKY`). Tiskárna s EET ani s certifikátem nesouvisí.
- Souběh: oba procesy současně netisknou, protože v popředí je vždy jeden. Kdyby k souběhu došlo, druhé připojení selže jako `NEDOSTUPNA`.
- Zkouška nic neodesílá ani nepodepisuje. Tisk to nemění (R22, `45`).

## 10. Oprávnění, manifest, CI, soukromí, závislosti

### 10.1 Manifest (`androidApp/src/main/AndroidManifest.xml`; minSdk 31, takže žádné `BLUETOOTH`/`BLUETOOTH_ADMIN`)

```xml
<!-- Tisk účtenky (docs/47): spárované tiskárny a připojení (BLE i SPP) -->
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<!-- Hledání BLE tiskáren; nikdy k určení polohy (M8 hlídá neverForLocation) -->
<uses-permission android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" tools:targetApi="s" />
<uses-feature android:name="android.hardware.bluetooth" android:required="false" />
<uses-feature android:name="android.hardware.bluetooth_le" android:required="false" />
```

- Komentář na ř. 12 se nahradí.
- Žádné oprávnění k poloze. `ZAKAZANA_OPRAVNENI_RE` už `*LOCATION*` zakazuje a zůstane.
- Kable dnes do sloučeného manifestu nic nepřidává, ověří se kontrolou nad APK.

### 10.2 Žádost za běhu

| Akce | Oprávnění |
|---|---|
| seznam spárovaných, připojení SPP i BLE, `ACTION_REQUEST_ENABLE` | `BLUETOOTH_CONNECT` |
| sken BLE (výběr) a záložní sken před připojením (kap. 5.1) | `BLUETOOTH_SCAN` |

- Ptá se až v okamžiku potřeby: „Vybrat tiskárnu“ (obojí najednou) nebo „Vytisknout“ (CONNECT). Před systémovým dialogem je jedna věta proč.
- Při trvalém zamítnutí se nabídne odkaz do nastavení aplikace.
- Bez oprávnění funguje všechno ostatní včetně PDF a systémového tisku.
- `awaitBluetooth` na Androidu přejde z deprecated `getDefaultAdapter()` na `BluetoothManager` z `Context` (DI).

### 10.3 Kontrola manifestu (`tools/ci/kontrola-manifestu.py`), **jen návrh, allowlist mění koder až se souhlasem autora**

- `POVOLENA_OPRAVNENI` se rozšíří o `android.permission.BLUETOOTH_CONNECT` a `android.permission.BLUETOOTH_SCAN`.
- **Nové pravidlo M8b:** `BLUETOOTH_SCAN` musí mít `android:usesPermissionFlags` s bitem `neverForLocation` (0x10000). Bez něj nebo s jinou hodnotou je to chyba.
- **Nové pravidlo M8c (volitelné):** `uses-feature` `android.hardware.bluetooth*` jen s `required=false`. Jinak by Play skryl aplikaci telefonům bez BT.
- **Samotest:**
  - případy „M8 BLUETOOTH_SCAN/CONNECT (tisk odložen)“ (ř. 1193–1194) se obrátí na pozitivní;
  - nové negativní: SCAN bez příznaku, SCAN s jiným příznakem, `BLUETOOTH_ADMIN`, `BLUETOOTH` (legacy), `ACCESS_FINE_LOCATION` vedle SCAN;
  - uses-feature `required=true`.
- Nic dalšího v `tools/ci` se nemění. `kontrola-site.sh` se tisku netýká (žádná síť).

### 10.4 Soukromí

`PRIVACY.md` cs + en, kopie `shared/.../files/zasady.md` (shodu hlídá `PribaleneTextyTest`) a web, nový odstavec:

> **Tiskárna:** pokud tiskárnu vyberete, aplikace si v telefonu uloží její Bluetooth adresu, název a nastavení tisku. Při tisku pošle tiskárně přes Bluetooth jen obsah účtenky. Oprávnění „Zařízení v okolí“ aplikace používá jen k nalezení a připojení tiskárny, nikdy k určení polohy. Nic z toho neodchází z telefonu jinam.

`docs/42`, řádek Oprávnění: Bluetooth vráceno 22. 12. 2026 (tisk, `47`). `docs/13` bod 20 už „komunikaci s tiskárnou“ zmiňuje.

### 10.5 Závislosti

**Žádná nová.** Kable 0.46.0 už v buildu je. SPP, `Canvas`/`Bitmap` a `PrintManager` jsou Android SDK. Renovate skupina Kable zůstává (`docs/13` bod 17).

### 10.6 Model hrozeb (stručně, k doplnění bezpecakem)

| Hrozba | Opatření |
|---|---|
| podvržené zařízení se jménem tiskárny dostane obsah účtenky | obsluha vybírá ručně, zobrazí se síla signálu, zkušební tisk; obsah účtenky dostává zákazník tak jako tak (nízký dopad) |
| škodlivý název BLE zařízení (řídicí znaky, dlouhý) | očištění a zkrácení v `KandidatTiskarny`/`ProfilTiskarny`; nikdy se neloguje |
| SPP „insecure“ socket: přenos bez šifrování | obsah účtenky není tajný; přijaté riziko |
| poloha z BT skenu | `neverForLocation`, žádné oprávnění k poloze, M8b |
| poškozený `tiskarna.json` | parser odolný, chyba = nenastaveno; čte se jen náš tvar, limit velikosti 4 KiB |
| tisk mění evidenci | jediný zápis přes `UctenkyService.vydej(TISK)`; test |
| únik do logu | jen typy a čísla (kap. 8.3) |

## 11. Testy

| Úroveň | Co | Kde |
|---|---|---|
| JVM / host (`commonTest` → `:shared:testAndroidHostTest`, iOS simulátor) | `EscPos`: přesné bajty `ESC @`, hlavička `GS v 0` (xL xH yL yH), dělení na pruhy ≤ 128, `ESC *` 33 sloupcově (24 bodů), `ESC J` místo prázdných řádků, `ESC d`; žádný `ESC t` v účtence | nové `EscPosTest` |
| | **Dekodér ESC/POS v testech** (jen test): bajty → bitmapa; round-trip zdroj = výstup pro `GS v 0` i `ESC *`, s `ESC J` i bez | `DekoderEscPos` (testovací) |
| | 1 bit: balení MSB vlevo, 384 → 48 B a 576 → 72 B na řádek, práh | `Rastr1bitTest` |
| | `RozmeryVystupu`: PDF beze změny (stávající testy zelené), rastr se nevejde přes šířku, řádky ve stejném pořadí jako `TextovaUctenka` (falešné měřidlo) | rozšířit `PdfUctenkyCommonTest` |
| | `Odesilac`: velikost bloků, prodleva jen u bez odezvy / SPP (virtuální čas), průběh, watchdog → `PRERUSENO`, zrušení | `OdesilacTest` |
| | `TiskovaSluzba` s fake transportem, kresličem a jádrem: pořadí (bez připojení se `vydej` nezavolá), každá `ChybaTisku`, `vydaniZapsano`, KOPIE po přerušení, nouzové vydání, jedna úloha naráz, zavření spojení i po zrušení, **jediné volání jádra = `vydej(TISK)`** | `TiskovaSluzbaTest` |
| | `ProfilTiskarny`: serializace tam a zpět, validace rozsahů, poškozený nebo cizí JSON → `null`, očištění názvu, `toString` bez adresy | `ProfilTiskarnyTest` |
| | Zkouška: rastrový plán zkušebního výtisku dostane řádky s „ZKUŠEBNÍ VÝTISK“ nahoře i dole (rozšířit `ZkusebniVytiskTest`); zkušební stránka bez údajů prodejce | |
| | ViewModely Nastavení › Tiskárna a Účtenka (stav tisku, tlačítka, KOPIE) | `commonTest` |
| CI skript | samotest `kontrola-manifestu.py` (kap. 10.3), kontrola nad APK | `tools/ci` |
| Zařízení / emulátor (`connectedAndroidDeviceTest`) | `KreslicRastruAndroid`: šířka přesně 384/576, výška = plán, pruhy po částech = celek pixel po pixelu, „Ř“ ≠ „R“ (diakritika se vykreslí), černé pixely v očekávaném rozsahu | emulátor API 31 |
| | `UlozisteTiskarnySoubor`: atomický zápis, čtení z obou procesů (zkouška) | emulátor |
| Ruční (emulátor) | UI stavy bez tiskárny: žádná tiskárna, oprávnění zamítnuto a trvale zamítnuto, BT vypnutý, systémový tisk („Uložit jako PDF“) | emulátor (BT tiskárnu nemá) |
| Ruční S5 (Motorola) | kap. 12 | Motorola + Cashino |

Kritické testy (`TiskovaSluzbaTest`, dekodér) píše tester na modelu podle `docs/15`. Doporučen je sonnet, protože nejde o `eet` ani schéma.

## 12. Ověření

### 12.1 S5 na referenční tiskárně (Motorola, Android 15), záznam do `docs/10` a `09`

1. nRF Connect: služby, charakteristiky (write / write without response), MTU, název. Zapsat do tabulky `docs/10`.
2. **SPP:** spárovat v systému a v aplikaci vybrat „Spárované“. Zkušební tisk (diakritika, rámeček přes celou šířku, šachovnice bez rozpadu). Účtenka originál, pak kopie (KOPIE). Doba tisku. Odpojit tiskárnu uprostřed (`PRERUSENO`, další je KOPIE).
3. **BLE:** sken, výběr, zkušební tisk s 20 B (doba), „Zrychlit tisk“ (doba, správnost). Vypnout zápis s odezvou a ověřit, zda tiskárna nezahodí data.
4. `ESC *` místo `GS v 0` (zkušební stránka).
5. Chyby: BT vypnutý, tiskárna vypnutá, mimo dosah, zamítnuté oprávnění, trvale zamítnuté oprávnění.
6. Prodej během tisku: tisk běží, prodej Hotově projde a EET odešle.
7. Zkušební režim: tisk s „ZKUŠEBNÍ VÝTISK“.
8. Systémový tisk (Mopria nebo „Uložit jako PDF“). Volitelně RawBT přes sdílení PDF.
9. Výsledek: řádek tabulky `docs/10` (FW/název, služba a charakteristika, paket, SPP, BLE, `GS v 0`, `ESC *`, doba, poznámka). Do `09` S5 se zapíše „Android ✅/❌“. iOS zůstává ve fázi „iOS release“.

### 12.2 Návod „Půjde vaše tiskárna?“ (do README / Wiki a odkaz z Nastavení › Tiskárna)

- **Musí umět ESC/POS.** V popisu je „ESC/POS“ nebo „kompatibilní s Epson“. „Cat printer“ nebo tiskárna s vlastní aplikací (PeriPage, Phomemo apod.) nepůjde.
- **Připojení:**
  - Android: Bluetooth (klasický) **nebo** Bluetooth LE / BT 4.0 „dual“;
  - iPhone: jen Bluetooth LE / BT 4.0 (v popisu „iOS“). Tiskárna „jen Android“ na iPhonu nepůjde.
- **Šířka:** 58 mm (384 bodů), nebo 80 mm (576 bodů).
- **Zkouška:** spárovat (Android: Nastavení telefonu › Bluetooth, PIN obvykle 0000 nebo 1234), v aplikaci Nastavení › Tiskárna › Vybrat a zkušební tisk.
- **Nejde to:** zkusit průvodce „Nevytisklo se správně“. Na Androidu jde ještě „Vytisknout přes systém“ nebo sdílení PDF do tiskové aplikace (např. RawBT).

## 13. Rozdělení na PR a agenti

| PR | Větev | Obsah | Agenti (`docs/15`) |
|---|---|---|---|
| PT0 | `docs/tisk` | tento návrh; po schválení úpravy `CLAUDE.md`, `13`, `06`, `08`, `10`, `34` (odkaz U23), `12` (řádky 117, 118, 123) | řídicí session |
| PT1 | `feat/tisk-jadro` | commonMain bez platformy a bez UI: `ProfilTiskarny`, `EscPos` (ByteArray, `GS v 0` ≤ 128, `ESC *`, `ESC J`, bez CP852), `Rastr1bit`, `RozmeryVystupu` (zobecnění PDF), `Odesilac`, `TransportTisku`, `TiskovaSluzba` + fake, testy vč. dekodéru | koder sonnet → tester → oponent (diff); bezpecak krátce (log, parser profilu) |
| PT2 | `feat/tisk-android` | manifest + M8/M8b/M8c + samotest (se souhlasem autora k allowlistu), oprávnění za běhu, `BleTransport` (z `BlePrinter`), `SppTransport`, `KreslicRastruAndroid`, `UlozisteTiskarnySoubor`, **Nastavení › Tiskárna** (výběr, autodetekce, zkušební tisk, průvodce, pokročilé, zapomenout), `PRIVACY.md` cs/en + `zasady.md`, `docs/42`; **po něm S5 kroky 1–5** | **bezpecak povinný** (oprávnění, BT, ukládání), oponent, designer (UI), koder sonnet, tester |
| PT3 | `feat/tisk-uctenky` | obrazovka Účtenka: „Vytisknout“, stav a chyby, KOPIE, zápis Z-B, zkouška; `ZkusebniVytiskTest` rozšířit; **po něm S5 kroky 6–7** | oponent, bezpecak (diff), kontrolor-eet krátce (EIČ se netiskne, tržba ani Data se nemění) |
| PT4 | `feat/tisk-system` | „Vytisknout přes systém…“ (`PrintManager` nad PDF, kanál TISK před předáním); návod 12.2; S5 krok 8 | oponent; bezpecak jen krátce (žádné oprávnění) |
| později | fáze „iOS release“ | `KreslicRastruIos` (CoreGraphics), `NSBluetoothAlwaysUsageDescription`, `retrievePeripherals`, AirPrint (volitelně), S5 na iPhonu | |

- PT1 je nezávislé na zařízení a může začít hned po schválení. PT2 a PT3 jsou na sobě závislé (pořadí). PT4 je nezávislé na PT2 a může běžet souběžně po PT1 (jiné soubory).
- Model kodera: sonnet. Nejde o `eet` ani o schéma DB.

## 14. Rozhodnutí (TI) – shrnutí

| # | Rozhodnutí | Stav |
|---|---|---|
| TI1 | Obecný ovladač, jen standardní ESC/POS, bez logiky pro konkrétní model | autor 22. 12. |
| TI2 | Transport jako rozhraní: BLE GATT (Android, iOS) + SPP (jen Android) | autor 22. 12. |
| TI3 | Rastr R-A: společné rozvržení (`Rozvrzeni` + `RozmeryVystupu`), kreslí platforma po pruzích, práh 1 bit; bez kódových stránek | doporučeno |
| TI4 | Zápis vydání TISK po připojení, před odesláním (Z-B) | Q1 |
| TI5 | Profil v souboru mimo DB, společný pro oba procesy (U-A) | Q2 |
| TI6 | BLE paket výchozí 20 B, zrychlení na `min(MTU−3, 180)` jen po potvrzeném zkušebním tisku; preferovat zápis s odezvou | Q4 |
| TI7 | Zkušební tisk a průvodce v Nastavení › Tiskárna nahrazují Diagnostiku | doporučeno |
| TI8 | Zkouška tiskne, označení z modelu | Q5 |
| TI9 | Tisk ve scope procesu, jedna úloha, bez vlivu na prodej a EET, jediný zápis `vydej(TISK)` | doporučeno |
| TI10 | Systémový tisk (Print Framework) jako doplněk, kanál TISK před předáním | autor 22. 12. |
| TI11 | SPP jen přes spárovaná zařízení (párování v systému), Classic se v aplikaci nehledá | Q6 |
| TI12 | Stav papíru (`DLE EOT`) v1 není | Q7 |
| TI13 | Tisk z Potvrzení přes obrazovku Účtenka (v1 bez přímého tlačítka) | Q3 |

## 15. Navržené nové znění rozhodnutí (provede řídicí session po schválení)

**`CLAUDE.md`, sekce Rozhodnutí, nahradit řádek „Tisk **BLE + ESC/POS** …“:**

> - Tisk: obecný ovladač ESC/POS pro libovolnou 58/80mm tiskárnu, účtenka **rastrem** (diakritika, bez kódových stránek); Android **BLE i Bluetooth Classic (SPP)**, iPhone jen BLE (SPP bez MFi neumí); BLE paket výchozí 20 B (větší jen po potvrzeném zkušebním tisku); doplňkově systémový tisk Androidu z PDF (`docs/47`). E-mail v1 = sdílení PDF.

**`docs/13`, nový bod 26:**

> | 26 | **Tisk** | **Obecný ESC/POS rastr; Android BLE + SPP, iOS BLE; systémový tisk jako doplněk** (autor 22. 12. 2026, `47`) | Žádná logika pro konkrétní model; profil tiskárny (šířka 384/576, paket, prodleva, příkaz rastru) s autodetekcí a zkušebním tiskem. Android 12+: `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` s `neverForLocation`, bez polohy; SPP jen se spárovanými zařízeními. iPhone: jen BLE (SPP vyžaduje MFi). Kable jediná BT závislost. Vydání `TISK` se zapisuje po připojení, před odesláním dat. |

Do úvodu `13` doplnit: „Bod 26 přidán 22. 12. 2026 (`47`).“

**`docs/06` kap. 8:**
- ř. 18: „volitelně Bluetooth termotiskárna 58/80 mm (Android BLE nebo klasický Bluetooth, iPhone BLE)“;
- ř. 175: „levné 58/80mm ESC/POS tiskárny; Android přes BLE i klasický Bluetooth (SPP), iPhone jen BLE (SPP bez MFi neumí); doplňkově systémový tisk Androidu“;
- ř. 176: vypustit „Textový režim (CP852) jen jako volitelná rychlá varianta“.

**`docs/08` kap. Omezení iOS bod 1:** „Tisk: iPhone neumí klasický Bluetooth SPP bez MFi, proto na iPhonu jen **BLE** (ESC/POS přes GATT). Android navíc podporuje SPP (`47`).“ Vypustit „Testovací tiskárna musí umět BLE“, nahradit textem: „referenční tiskárna dual mode, ověří se obě cesty“.

**`docs/10` „Čemu se vyhnout“:** u modelů „jen Android“ doplnit: „na Androidu použitelné přes SPP (`47`), na iPhonu ne“.

## 16. Otevřené otázky pro autora

- **Q1 (TI4) Kdy zapsat vydání „TISK“?**
  - (A) po připojení k tiskárně, před odesláním dat (Recommended);
  - (B) před připojením jako u PDF;
  - (C) až po odeslání dat.
- **Q2 (TI5) Kde uložit vybranou tiskárnu?**
  - (A) malý soubor mimo DB, společný pro ostrou pokladnu i zkoušku (Recommended);
  - (B) `nastaveni` v DB každého prostředí;
  - (C) SharedPreferences.
- **Q3 (TI13) Tisk z obrazovky Potvrzení po prodeji?**
  - (A) v1 přes obrazovku Účtenka (Potvrzení → Účtenka → Vytisknout) (Recommended);
  - (B) navíc tlačítko „Vytisknout“ přímo na Potvrzení (jedno ťuknutí; u tržby bez položek nebo bez prodejce přechod na Účtenku).
- **Q4 (TI6) Rychlost BLE:**
  - (A) výchozí 20 B, po zkušebním tisku nabídnout „Zrychlit tisk“ s potvrzením (Recommended);
  - (B) rovnou největší blok podle MTU a při chybném tisku zpět na 20 B;
  - (C) jen ruční nastavení v Pokročilých.
- **Q5 (TI8) Smí zkušební režim tisknout?**
  - (A) ano, s označením „ZKUŠEBNÍ VÝTISK“ z modelu (Recommended);
  - (B) ne, ve zkoušce jen displej a PDF.
- **Q6 (TI11) Klasický Bluetooth na Androidu – jak vybrat tiskárnu?**
  - (A) jen ze spárovaných v systému, párování přes Nastavení telefonu (Recommended);
  - (B) vlastní hledání a párování v aplikaci (navíc `BLUETOOTH_SCAN` pro Classic a UI párování s PINem).
- **Q7 (TI12) Kontrola papíru (`DLE EOT 4`) před tiskem?**
  - (A) v1 ne, případně po S5, pokud referenční tiskárna odpovídá (Recommended);
  - (B) best-effort hned v PT2 (jen SPP, kde jde číst odpověď).
- **Q8 Systémový tisk (PT4) – kdy?**
  - (A) hned po PT3, před dalším vydáním (Recommended);
  - (B) souběžně s PT2 hned po PT1;
  - (C) později.

## 17. Dopady na další dokumenty (po schválení)

- `00`: řádek `47` (hotovo tímto návrhem).
- `12`: ř. 117, 118, 123 a 33/35 (S5) nahradit odkazem na PT1–PT4. Ve fázi „iOS release“ přidat položku iOS tisk.
- `34` kap. 9.2: U23 doplnit, že tisk zapisuje po připojení (TI4).
- `09` S5: rozšířit o SPP, kroky kap. 12.1. Sekce 4 „Tiskárna“ odkáže na Nastavení › Tiskárna.
- `10`: tabulka výsledků, „Čemu se vyhnout“, důsledky pro kód (zápis s odezvou má přednost).
- `42`: řádek Oprávnění. B-D6 doplnit o „vráceno s tiskem 22. 12. 2026“.
- `45`: zkouška tiskne (TI8).
- `CLAUDE.md`, `13`, `06`, `08`: kap. 15.
