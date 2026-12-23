# 47 – Návrh tisku účtenky na Bluetooth tiskárnu (ESC/POS)

Verze v2, 22. 12. 2026, architekt. Zapracované posudky oponenta a bezpecaka (kolo 2 ze 2) a self-test referenční tiskárny. **Stav: schváleno autorem 22. 12. 2026 (Q1–Q10 varianta A), realizace PT1–PT4.** Kód se zatím nepíše.

## Změny v2

Recenzenti: oponent (K = kritické, D = důležité) a bezpecak (B = důležité). Ani jeden nenašel nic [BLOKUJE].

| Nález | Řešení | Kde |
|---|---|---|
| K1 stav tisku je společný pro proces a nezná své zadání | `StavTisku` nese zadání, ViewModely filtrují podle svého; cizí běžící úloha = „tiskne se jiná účtenka“; pravidlo resetu | 4, 8.1, 8.3 |
| K2 přerušení uprostřed `GS v 0` | pruh 24 řádků; `zrus()` dopíše pruh nulami a `ESC @`; po přerušení příznak `mozneRozpracovano` a další úloha začne nulovou výplní; rada vypnout a zapnout tiskárnu; test a krok S5 | 6.2, 8.3, 11, 12 |
| D1 `PRILIS_DLOUHA` až po zápisu | výška se ověří předem z náhledu s rezervou na KOPII; limit 40 000 řádků (není přísnější než PDF); podpora platformy se kontroluje na začátku | 6.1, 8.3 |
| D2 připojení projde, zápis ne (bonding) | Z-B′: po připojení nejdřív `ESC @`, teprve po úspěchu `vydej(TISK)` | 8.2, 8.3 |
| D3 služba nezná `jeKopie` | malá změna `core`: `VydanaUctenka.jeKopie` | 3, 4 |
| D4 blok podle MTU | blok = `min(paketB, maxZapisB)` při každém spojení; test | 5.1, 11 |
| D5 jednotka posunu `ESC J` / `ESC 3` | přeskakování prázdných řádků je přepínač profilu, **výchozí vypnutý**; značky na zkušební stránce | 4, 6.2, 7.2 |
| D6 průvodce bez „pomalejšího přenosu“ | otázka „jak výtisk vypadá“ s pěti odpověďmi a krokem podle odpovědi; měření doby a rychlý režim (self-test) | 7.1 |
| D7 šířka | násobek 8, 256–832, předvolby 384/576 | 4, 7.1 |
| D8 + B1 zápis do OTA/DFU nebo do zařízení, které není tiskárna | seznam vyřazených služeb, přednost vzoru UART, třídění SPP podle `BluetoothClass`, potvrzení před prvním odesláním neznámému zařízení | 5.1, 5.2, 5.3, 10.6 |
| D9 BLE s odezvou je pomalé | `requestConnectionPriority(HIGH)`, odhad přepočítán | 5.1, 6.4 |
| D10 změna BLE cíle a `overeno=false` | účtenka se tiskne jen s ověřeným profilem; změněný cíl = chyba `NEOVERENO` s výzvou ke zkušebnímu tisku | 4, 8.3 |
| D11 zmrazení procesu na pozadí | text „Nechte aplikaci otevřenou, dokud se tiskne“; FGS **odmítnuto** (níže) | 8.1 |
| D12 tvrzení o golden testech PDF | opraveno: PT1 nejdřív přidá snapshot `PrvekPdf`, pak refaktoruje | 6.1, 13 |
| D13 „oba procesy netisknou současně“ neplatí | opraveno; zámek souboru mezi procesy, druhý proces dostane `TISKNE_JINDE` | 8.3, 9 |
| B2 Kable v `:zkouska` | ruční inicializace `KableInitializer` při startu zkušebního procesu, ověřit na emulátoru | 9 |
| B3 `PRIVACY.md` | přesné nové znění cs i en | 10.4 |
| B4 výjimky z vrstvy Bluetooth | `Throwable` → `Chyba`, `CoroutineExceptionHandler`, `checkBluetoothAddress`; test | 8.3, 11 |
| drobné oponenta | API zkušební stránky a texty v resources; vlastní formát místo JSON; průběh v řádcích; `SOUBEH`; `vydej` v `NonCancellable`; SPP (`UNKNOWN`, watchdog zavře socket, zastavit sken); `getRemoteLeDevice`; PT4 z výsledku `vydej`; PT2a/PT2b; kritické testy opus; Diagnostika nezrušená; `ESC *` 8 bodů | průběžně |
| drobné bezpecaka | M8b přesně (všechny tagy, `0x10000`, bez `maxSdkVersion`, samotest z `aapt2`), M8c povinná; zákaz `kable-default-permissions`; očištění názvu (Cc, Cf, surogáty, kódové body); v1 nic nečte z tiskárny; validace profilu; logování Kable; MAC v `Redakce`; systémový tisk bez FileProvideru; tabulka hrozeb; znění `docs/42` | 5, 7.3, 8.3, 10 |
| self-test referenční tiskárny (autor) | doplněn do kap. 0 a 12; možný strop ≈ 960 B/s → měření doby v průvodci, volitelný rychlý režim „text bez diakritiky“ (TI17, Q10) | 0, 4, 6.4, 7.1, 12 |

**Odmítnuto:**
- **D11 – služba v popředí (`connectedDevice`):**
  - M8 zakazuje `FOREGROUND_SERVICE.*` záměrně (`docs/32`, BZ-1);
  - služba by přidala oprávnění i prohlášení v Play;
  - tisk spouští obsluha v popředí.
  - Zbytkové riziko pokryje text v UI a stav `PRERUSENO` s nápravou: další výtisk je KOPIE.
  - Vrátit se k tomu má smysl, pokud S5 ukáže, že tisk v ověřeném profilu běžně trvá přes 10 s a obsluha od něj odchází.
- **Companion Device Manager místo `BLUETOOTH_SCAN` (volitelný návrh oponenta):**
  - šetří oprávnění, ale přidává systémový dialog asociace, který se liší podle výrobce;
  - u SPP oprávnění SCAN stejně nepotřebujeme.
  - Je to varianta B v Q9, ve v1 ji nedoporučuji.

## 0. Rozhodnutí autora a co se mění

**Autor 22. 12. 2026:**
- Tisk se vrací do aplikace naplno, rovnou jako tisk účtenky. Neplatí už „tisk do produkce nebude“ (`42` kap. 1a bod 4).
- **Obecná funkce nezávislá na modelu.** Aplikace funguje s jakoukoli běžnou ESC/POS tiskárnou přes obecný ovladač. Referenční kus je jen k ověření. Žádná logika pro konkrétní model.
- **Bluetooth Classic (SPP/RFCOMM) na Androidu: ANO.** Android tak podporuje víc tiskáren než iPhone. iPhone zůstává jen u BLE, protože SPP bez MFi neumí.
- **Systémový tisk Androidu (Print Framework, sdílení PDF do tiskových aplikací): ANO, jako doplněk.**
- Implementace teď jen pro Android. iOS přijde ve fázi „iOS release“. Společný kód je multiplatformní všude, kde to nic nestojí.

**Mění se:**
- `CLAUDE.md` (řádek „Tisk BLE + ESC/POS …“);
- `docs/13` (nový bod 26);
- `docs/06` kap. 8;
- `docs/08` (omezení iOS, bod 1);
- `docs/10`;
- `docs/34` (U23);
- `docs/42`;
- `PRIVACY.md`.

Znění je v kap. 10.4, 10.7 a 15. Úpravy provede řídicí session až po schválení.

**Referenční tiskárna: Cashino PTP-II DUAL BT.**

**Self-test (autor, 22. 12. 2026):**
- System `PTP-II/BT24`, FW `V5.15 20200305`;
- sekce `[BT_SPP + BLE]` (umí obojí), název `PTP-II`, PIN `0000`, Discoverable On;
- výchozí písmo `12X24`: 32 znaků na řádek při 384 bodech (58 mm);
- výchozí kódová stránka `CP437`, takže **čeština textem nejde, rastr je správná volba**. Text 0x20–0x7E je stejný v každé kódové stránce;
- tiskne CODE39 a QR (pro v1 nevyužito);
- line feed LF (0x0A);
- Idle mode 60 s, Power off 120 min: po dvou hodinách nečinnosti se tiskárna sama vypne, aplikace pak hlásí `NEDOSTUPNA` s radou „zapněte tiskárnu“;
- **UART 9600 8N1 s HW řízením toku.** Jde-li o rozhraní vnitřního BT modulu, je propustnost asi **960 B/s pro SPP i BLE**: data jdou přes modul a jeho UART bez ohledu na rádio. Pak je nutná menší rychlost přenosu (BLE bez odezvy jinak přeplní buffer modulu) a rastrová účtenka trvá desítky sekund (kap. 6.4). Může jít i o nastavení externího RS-232. Rozhodne měření doby v S5.

**Android (Motorola):** spárovaná jako „PTP-II“ přes klasický Bluetooth, adresa ověřena. V detailu ukazuje „Připojit“ (nespojeno), což je u SPP tiskárny normální. Adresy Classic a BLE se mohou lišit, ověří se v nRF Connect.

**Zbývá ověřit (S5, kap. 12):**
- GATT služba a charakteristika, typ zápisu, MTU;
- `GS v 0` a `ESC *`;
- jednotka posunu (`GS P`, `ESC J`);
- skutečná propustnost SPP a BLE;
- bonding u BLE.

Návrh na těchto údajích nestaví. Do repa se nezapisuje MAC adresa ani sériové číslo kusu.

## 1. Rozsah

**V rozsahu:**
- obecný ovladač ESC/POS (rastr; volitelně rychlý text bez diakritiky, Q10);
- transport BLE GATT (Android, později iOS) a SPP (jen Android);
- výběr tiskárny, profil a zkušební tisk s průvodcem v Nastavení › Tiskárna;
- tisk účtenky a kopie z obrazovky Účtenka;
- tisk ve zkušebním režimu;
- systémový tisk Androidu z PDF;
- oprávnění, manifest, M8, `PRIVACY.md`;
- testy a ruční S5.

**Mimo rozsah:**
- tisk uzávěrky (později přes stejnou službu);
- automatický tisk po prodeji (účtenka jen na žádost, § 16 ZOS);
- tisk QR a čárových kódů;
- kódové stránky;
- MFi SDK;
- Wi-Fi a USB (kromě systémového tisku);
- čtení z tiskárny včetně stavu papíru (TI12);
- služba v popředí;
- „cat printers“;
- telemetrie.

## 2. Výchozí stav v kódu (`main` = c512e44c)

| Co | Kde | Stav |
|---|---|---|
| `BlePrinter` (Kable): sken 8 s, připojení, známé služby → první zapisovatelná charakteristika mimo standardní, blok `min(packetSize, maxWrite)`, `delay(15)` bez odezvy | `shared/src/commonMain/.../printing/BlePrinter.kt` | nic ho nevolá; `object` s měnitelným stavem, chyby přes `error("…")` |
| `EscPos` vč. `textCp852`, `raster` (`GS v 0`, pruhy ≤ 255), `testReceipt` | `.../printing/EscPos.kt` | buffer `ArrayList<Byte>`, pixel jako lambda |
| `awaitBluetooth` (Android přes deprecated `getDefaultAdapter()`) | `.../printing/BluetoothStatus*.kt` | funkční |
| Kable 0.46.0 (Apache-2.0, v `verification-metadata.xml`) | `gradle/libs.versions.toml:20`, `shared/build.gradle.kts:71` | v buildu; nová závislost nepřibývá |
| Model účtenky, `Rozvrzeni` + `MeridloTextu`, `TextovaUctenka` (32/48 znaků) | `core/.../uctenka/` | hotové (#73, #139); `TextovaUctenka` poslouží rychlému režimu |
| `KanalUctenky.TISK`, kopie podle PDF/TISK/EMAIL (U3) | `core/.../EvidenceUctenek.kt`, schéma v1 | hotové; **schéma se nemění** |
| `VydanaUctenka(uctenka, poradi, zaznamenano)` **bez `jeKopie`** (VM PDF si ho počítá sám z náhledu) | `core/.../UctenkyService.kt:19` | doplní se (D3) |
| PDF: `RozmeryPdf.sestav` → `PrvekPdf`, Android `PdfDocument` + `Paint` | `shared/.../uctenka/PdfUctenky*.kt` | vzor pro rastr; **snapshot prvků zatím není** |
| Zkušební výtisk: texty jsou v modelu (`nactiTextyUctenky(zkusebni)`) | `ZkusebniVytiskTest` | tisk je převezme |
| Diagnostika (`DiagnostikaScreen`) jen v debug buildu; sekce Tiskárna odebrána s B-D6 | `Trasy.kt:117` | zůstává; zkušební tisk patří do Nastavení › Tiskárna (oba buildy), ne zpět do Diagnostiky |
| Oprávnění Bluetooth odebrána, M8 je odmítá i v samotestu | `androidApp/.../AndroidManifest.xml:12`, `tools/ci/kontrola-manifestu.py:1193–1194` | vrátit (kap. 10) |
| Zkušební proces ručně inicializuje Compose resources a FileKit | `docs/45`:76 | přibude Kable (B2) |
| `shared` nemá `kotlinx-serialization-json` | `shared/build.gradle.kts` | profil vlastním formátem (kap. 7.3) |

## 3. Architektura

Tisk patří do `shared` (`docs/13` bod 6). Modul `eet` se nemění. Schéma DB se nemění. **Malé změny `core`:**
- `VydanaUctenka.jeKopie: Boolean` (D3). Nastavuje se v `UctenkyServiceImpl` z `Vydani.jeKopie`, u nouzového vydání `true`. VM PDF ho pak přestane počítat sám.
- `core/.../log/Redakce.kt`: vzor MAC adresy → `<mac>`.
- Jen při Q10 A: `TextovaUctenka` dostane variantu bez diakritiky (mapování českých a slovenských znaků a `×`, `–`, `·` na ASCII, rozšířené přes `ZnakyUctenky.ascii` podle allowlistu `51` kap. 6.3: `·`→`-`, `€`→`EUR`; ostatní znaky mimo 0x20–0x7E → `?`).

```
shared/commonMain/printing/
  ProfilTiskarny (+ formát souboru), DruhPripojeni, RezimTisku, PrikazRastru, BleCil
  TransportTisku (interface), PripojeniTisku, KandidatTiskarny, VyberCharakteristiky
  BleTransport (Kable; commonMain → Android i iOS)    – z dnešního BlePrinter
  EscPos (ByteArray builder)                           – jen standardní příkazy
  RozmeryVystupu (zobecněné RozmeryPdf) + KreslicRastru (interface) → pruhy 1 bit
  Odesilac (bloky, prodleva, průběh v řádcích, watchdog, dopsání pruhu, měření doby)
  TiskovaSluzba (stavový automat, jedna úloha v procesu, zámek mezi procesy)
  UlozisteTiskarny, ZamekTisku (interface)
  ZkusebniStranka (obsah z Compose resources)
shared/androidMain/printing/
  SppTransport (RFCOMM), KreslicRastruAndroid (Canvas/Bitmap), UlozisteTiskarnySoubor,
  ZamekTiskuSoubor (FileLock), StavBluetoothAndroid (BluetoothManager z Contextu),
  OpravneniBluetooth (žádost za běhu), SystemovyTisk (PrintManager)
shared/iosMain/printing/
  KreslicRastruIos: podporovano = false (UI tisk skryje); BLE transport už ze commonMain
shared/commonMain/nastaveni/tiskarna/  – Nastavení › Tiskárna + ViewModel
shared/commonMain/uctenka/             – tlačítko Vytisknout, stav tisku v UctenkaUiState
```

DI: Koin `single` v každém procesu (hlavní i `:zkouska`). V `eet` ani `core` se DI nemění.

## 4. Rozhraní a typy (signatury, ne kód)

```kotlin
enum class DruhPripojeni { BLE, SPP }                              // SPP jen Android
enum class RezimTisku { RASTR, TEXT_BEZ_DIAKRITIKY }                // výchozí RASTR; text jen volbou obsluhy (Q10)
enum class PrikazRastru { GS_V_0, ESC_HVEZDICKA_24, ESC_HVEZDICKA_8 } // GS v 0 výchozí; ESC * 33 záloha; ESC * 1 třetí záloha

/** Uložený profil. toString bez adresy a názvu. Validace kap. 7.3. */
data class ProfilTiskarny(
    val verze: Int = 1,
    val druh: DruhPripojeni,
    val adresa: String,                 // Android MAC (regex), iOS UUID
    val typAdresyLe: Int?,              // BLE public/random (pro getRemoteLeDevice, API 33+)
    val nazev: String,                  // jen UI; očištěný, max. 40 kódových bodů
    val sirkaBodu: Int,                 // násobek 8, 256..832; předvolby 384 (58 mm), 576 (80 mm)
    val znakuNaRadek: Int,              // jen TEXT_BEZ_DIAKRITIKY: 32 (384) / 48 (576), písmo A 12×24
    val paketB: Int,                    // BLE 20 výchozí, SPP 256; 20..512
    val prodlevaMs: Int,                // BLE bez odezvy 25, s odezvou 0; SPP 10; 0..300
    val rezim: RezimTisku = RezimTisku.RASTR,
    val prikazRastru: PrikazRastru = PrikazRastru.GS_V_0,
    val preskakovatPrazdne: Boolean = false,  // ESC J místo prázdných řádků (D5), výchozí vypnuto
    val ble: BleCil? = null,            // zjištěno autodetekcí
    val overeno: Boolean = false,       // obsluha potvrdila zkušební tisk „v pořádku“; jen tak se tiskne účtenka
    val mozneRozpracovano: Boolean = false, // poslední úloha skončila uprostřed rastru (K2)
    val zmerenoBps: Int? = null,        // propustnost ze zkušebního tisku (jen pro UI a průvodce)
)
data class BleCil(val sluzba: String, val charakteristika: String, val sOdezvou: Boolean)

interface UlozisteTiskarny {
    suspend fun nacti(): ProfilTiskarny?          // poškozený, cizí nebo neznámá verze = null; nikdy výjimka
    suspend fun uloz(p: ProfilTiskarny): Boolean  // tmp se jménem procesu + atomický rename
    suspend fun zapomen()
}
interface ZamekTisku { suspend fun <T> pod(blok: suspend () -> T): T? }   // null = drží jiný proces

class KandidatTiskarny(val druh: DruhPripojeni, val adresa: String, val nazev: String,
                       val konecAdresy: String,            // poslední 2 bajty pro UI
                       val rssi: Int?, val pravdepodobneTiskarna: Boolean)  // známá služba / třída IMAGING

interface TransportTisku {
    val druh: DruhPripojeni
    fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>>   // max. 100 položek
    suspend fun pripoj(p: ProfilTiskarny): VysledekPripojeni
}
sealed interface VysledekPripojeni {
    class Ok(val spojeni: PripojeniTisku, val zjistenyBle: BleCil?, val maxZapisB: Int, val zabezpecene: Boolean?)
    data object Nedostupna; data object Nekompatibilni; data class Chyba(val typ: String)
}
interface PripojeniTisku {
    suspend fun zapis(blok: ByteArray)     // v1 se z tiskárny nic nečte
    suspend fun zavri()
}

interface KreslicRastru {
    val podporovano: Boolean                                   // iOS do „iOS release“ false
    fun plan(u: Uctenka, sirkaBodu: Int): PlanRastru           // jen rozvržení: výška a pruhy na požádání
}
class PlanRastru(val vyska: Int, val pruh: (odY: Int, vyska: Int) -> ByteArray)  // 1 bit, MSB vlevo

sealed interface ZadaniTisku {
    data class Uctenka(val trzbaId: TrzbaId, val popisSortimentu: String?, val nahled: Uctenka) : ZadaniTisku
    data object ZkusebniStranka : ZadaniTisku
}

class TiskovaSluzba(/* transporty, uloziste, zamek, kreslic, zdrojJadra, texty, stavBt, hodiny, logger */) {
    val stav: StateFlow<StavTisku>
    fun tiskni(z: ZadaniTisku): Boolean   // false = v procesu běží jiná úloha
    fun zrus()
    fun potvrd(z: ZadaniTisku)            // vlastník uzavře koncový stav → Necinny (K1)
}
```

**Stav tisku:**

```kotlin
sealed interface StavTisku {
    val zadani: ZadaniTisku?
    data object Necinny
    data class Pripojovani(override val zadani: ZadaniTisku)
    data class Odesilani(override val zadani: ZadaniTisku, val radek: Int, val radku: Int)  // průběh v řádcích
    data class Dotisk(override val zadani: ZadaniTisku)
    data class Hotovo(override val zadani: ZadaniTisku, val kopie: Boolean, val nouzove: Boolean, val dobaMs: Long)
    data class Chyba(override val zadani: ZadaniTisku, val druh: ChybaTisku, val vydaniZapsano: Boolean)
}

enum class ChybaTisku {
    BEZ_TISKARNY,
    NEOVERENO,
    CHYBI_OPRAVNENI,
    BT_VYPNUTY,
    BT_NEPODPOROVAN,
    NEPODPOROVANO_PLATFORMOU,
    TISKNE_JINDE,
    NEDOSTUPNA,
    NEKOMPATIBILNI,
    ZAPIS_VYDANI,
    SOUBEH,
    LIMIT,
    PRILIS_DLOUHA,
    PRERUSENO,
    ZRUSENO,
    JINA,
}
```

## 5. Transporty

### 5.1 BLE GATT (`BleTransport`, commonMain, Kable 0.46.0)

- **Vznik:** z `BlePrinter` vznikne třída s typovanými výsledky.
- **Výběr charakteristiky (`VyberCharakteristiky`, čistá funkce, D8/B1):**
  1. Známé služby tiskáren podle `docs/10` v daném pořadí.
  2. Jinak **vzor UART**: služba se zapisovatelnou charakteristikou a charakteristikou s notify/indicate.
  3. Jinak první zapisovatelná charakteristika ve službě se 128bitovým UUID.
  - **Vždy vyřazené:**
    - 16bitové služby SIG (`0000xxxx-0000-1000-8000-00805f9b34fb`) kromě `18f0`, `ffe0`, `ff00`;
    - DFU, OTA a SMP: Nordic `fe59` a `00001530-1212-efde-1523-785feabcd123`, SMP `8d53dc1d-1db7-4cd3-868b-8a527460aa84`, TI OAD `f000ffc0-0451-4000-b000-000000000000`, Silabs OTA `1d14d6ee-fd63-4fa1-bfa4-8f47b42119f0`, Dialog SUOTA `fef5`, Telink OTA (UUID doplní koder ze zdroje, test ho drží);
    - HID `1812`.
  - Všechna UUID se před porovnáním ověří regulárním výrazem a převedou na malá písmena.
- **Autodetekce:** zvolená služba, charakteristika a typ zápisu se uloží do `ProfilTiskarny.ble` a dál se používají napřímo. Když je tiskárna už nenabízí, platí D10 (kap. 8.3).
- **Typ zápisu:** zápis s odezvou má přednost (řízení toku ATT). Zápis bez odezvy jen tehdy, když jiný chybí, a pak s `prodlevaMs`.
  - [ODCHYLKA] od `BlePrinter`, který preferuje zápis bez odezvy.
  - Odezva ATT potvrzuje příjem v BT modulu, ne odeslání do tiskárny. U modulu s pomalým UARTem (kap. 0) proto rozhoduje rychlost a průvodce ji umí snížit.
- **Velikost bloku (D4):** `min(paketB, maxZapisB)` při každém spojení (`maximumWriteValueLengthForType`), nejméně 20. Výchozí `paketB` = 20 (`CLAUDE.md`), větší jen po zkušebním tisku (TI6).
- **Po discovery:** `requestConnectionPriority(HIGH)` (Android, D9). Koder ověří, jak to Kable 0.46 zpřístupňuje. Jinak použije přímé volání nad `BluetoothGatt` v androidMain.
- **Připojení k uložené tiskárně:**
  - API 33+: `getRemoteLeDevice(addr, typAdresyLe)`;
  - API 31–32 nebo při selhání: krátký sken (max. 5 s) filtrovaný na adresu, k tomu je potřeba `BLUETOOTH_SCAN`;
  - adresa se před `getRemoteDevice` ověří `BluetoothAdapter.checkBluetoothAddress` (B4);
  - co z toho Kable umí přímo, ověří koder;
  - iOS: `retrievePeripherals(withIdentifiers:)`, později.
- **Logování Kable:** výslovně `logging { level = Warnings }`, nikdy `Data`. Engine je Kermit s redakcí, nebo prázdný.
- **Timeouty:**
  - připojení včetně discovery 12 s;
  - zápis bloku s odezvou 5 s;
  - watchdog: 10 s bez postupu = `PRERUSENO`.

### 5.2 SPP / RFCOMM (`SppTransport`, jen androidMain)

- **Kandidáti:** jen spárovaná zařízení (`bondedDevices`) typu CLASSIC, DUAL nebo UNKNOWN. Classic se v aplikaci nehledá (TI11). Párování dělá systém (`Settings.ACTION_BLUETOOTH_SETTINGS`).
  - Že systém u spárované SPP tiskárny ukazuje „Připojit“ (nespojeno), je normální. Aplikace se připojuje sama, jen na dobu tisku.
- **Třídění podle `BluetoothClass` (B1):**
  - nahoře major IMAGING a UNCATEGORIZED, výš ta s cachovanou službou `1101` (`device.uuids`);
  - AUDIO_VIDEO, PHONE, COMPUTER, WEARABLE, HEALTH a TOY jsou pod „Zobrazit všechna zařízení“ s označením „asi není tiskárna“.
- **Připojení:**
  - před připojením se zastaví případný BLE sken;
  - `createRfcommSocketToServiceRecord(00001101-0000-1000-8000-00805F9B34FB)`, při selhání `createInsecureRfcommSocketToServiceRecord`;
  - do logu jde jen `zabezpecene=ano/ne`;
  - `connect()` na `Dispatchers.IO`;
  - timeout 12 s se vynutí zavřením socketu z jiného vlákna;
  - zrušení korutiny socket zavře.
- **Zápis:**
  - `OutputStream.write` + `flush`, výchozí blok 256 B a prodleva 10 ms;
  - RFCOMM řízení toku a HW flow control modulu by měly zpomalit zápis samy; S5 ověří, že se nic neztrácí;
  - watchdog u blokujícího `write` (10 s bez postupu) zavře socket;
  - `InputStream` se v1 nečte.

### 5.3 Výběr v UI (Android)

- **„Spárované v telefonu“ (SPP):** nahoře, doporučený oddíl.
- **„Hledat v okolí (Bluetooth LE)“:** sken 8 s, nejvýš 100 kandidátů, štítek „tiskárna“ u známé služby, zařízení bez názvu skrytá.
- U každého kandidáta je očištěný název a poslední 2 bajty adresy (`…:A1:B2`). Dual-mode tiskárna se může objevit v obou oddílech, často pod jinou adresou.
- **Potvrzení před prvním odesláním (B1):** u kandidáta bez známé služby tiskárny a bez třídy IMAGING se zobrazí dotaz „Odeslat zkušební stránku na ‹název›? Pokud to není tiskárna, nepokračujte.“ Platí jen pro první zkušební tisk nového profilu.
- Na iOS je jen BLE oddíl.

### 5.4 Systémový tisk Androidu (doplněk, `SystemovyTisk`, PT4)

- Volba „Vytisknout přes systém…“ je na obrazovce Účtenka, i bez nastavené tiskárny. Postup:
  1. `vydej(TISK)`: zápis před předáním jako u PDF (U23), protože systém výsledek spolehlivě nehlásí;
  2. **nové PDF z výsledku tohoto vydání**;
  3. `PrintManager.print` s vlastním `PrintDocumentAdapter`, který v `onWrite` kopíruje bajty do předaného deskriptoru, bez FileProvideru.
- Nepotřebuje oprávnění ani novou závislost. Funguje s tiskovými službami (Mopria, výrobci, RawBT apod.).
- Sdílení PDF do RawBT funguje už dnes přes „Poslat nebo uložit PDF“. Vlastní integrace s aplikacemi třetích stran se nedělá.
- iOS AirPrint: volitelně ve fázi „iOS release“.

## 6. Rastr a ESC/POS

### 6.1 Renderer (TI3)

| | Varianta | + | − |
|---|---|---|---|
| R-A | **Společné rozvržení (`Rozvrzeni` + `RozmeryVystupu`), kreslí platforma po pruzích** | stejný princip i písmo jako PDF, rozvržení testovatelné na JVM | iOS kreslič zvlášť (malý) |
| R-B | Compose `ImageBitmap` + `TextMeasurer` mimo kompozici | jeden kreslič | offscreen v CMP neověřené, na hostu netestovatelné |
| R-C | textový režim + kódová stránka | malá data | diakritika závisí na modelu (zakázáno autorem; referenční kus má CP437) |

**Doporučeno R-A.**

- **Postup (D12):** PT1 **nejdřív přidá snapshot `PrvekPdf`** (souřadnice, texty, styly, výška) pro reprezentativní účtenky: originál, kopie, storno, bez položek, PLAYGROUND, zkouška, dlouhý název. Pak zobecní `RozmeryPdf.sestav` na `RozmeryVystupu` (šířka, okraj, písmo, nadpis, řádkování, čára). Snapshot musí zůstat shodný.
- **Rastr 58 mm:**
  - šířka `sirkaBodu`, okraj 4 px;
  - písmo 22 px, tučné `DEFAULT_BOLD`, nadpis 30 px;
  - řádkování 1,15;
  - čára 2 px;
  - asi 32 znaků na řádek, stejně jako písmo A tiskárny.
- **1 bit:** pruh ARGB `sirkaBodu × 24` s antialiasingem, práh luminance 50 %, bez ditheringu. Paměť nezávisí na délce.
- **Limit (D1):**
  - `vyska > 40 000` řádků (asi 5 m) → `PRILIS_DLOUHA`. PDF končí na 14 400 b ≈ 5,1 m, limit tedy není přísnější.
  - **Kontroluje se před `vydej`** z plánu náhledu (`ZadaniTisku.Uctenka.nahled`) s rezervou 200 řádků na blok „KOPIE“ a nouzové vydání.
  - Po vydání se výška jen přepočítá a v rámci rezervy vždy projde (test).

### 6.2 Příkazy (jen standardní ESC/POS)

| Účel | Příkaz |
|---|---|
| začátek úlohy | při `mozneRozpracovano` nulová výplň `24 × sirkaBodu/8` B (K2), pak vždy `ESC @` |
| rastr (výchozí) | `GS v 0 m=0 xL xH yL yH` + data, **pruh 24 řádků** (K2; S5 ověří, že mezi pruhy nejsou bílé mezery, jinak 32/64) |
| rastr (záloha 1) | `ESC 3 24` + po 24 řádcích `ESC * 33 nL nH` + sloupcová data + `LF`; na konci `ESC 2` |
| rastr (záloha 2) | `ESC 3 8` + po 8 řádcích `ESC * 1 nL nH` + data + `LF` |
| prázdné řádky | jen s `preskakovatPrazdne`: `ESC J n` (n ≤ 255), jinak jdou rastrem (D5) |
| text bez diakritiky (jen `TEXT_BEZ_DIAKRITIKY`) | `ESC @` (výchozí písmo A) + řádky `TextovaUctenka` (32/48 znaků) převedené na ASCII 0x20–0x7E + `LF`; bez `ESC t` |
| konec | `ESC d 4` |

- **Odstraní se** `textCp852`, `Cp852`, `align`, `bold` a `size`.
- `textAscii` zůstane pro první řádek zkušební stránky a pro textový režim.
- `EscPos` přejde na rostoucí `ByteArray`. Data se generují po pruzích a streamují.
- **Zrušení uprostřed pruhu (K2):**
  - `Odesilac` dopíše zbytek aktuálního pruhu nulami a pošle `ESC @`;
  - když už spojení není, nastaví `mozneRozpracovano=true` v profilu a další úloha začne nulovou výplní;
  - bajty `0x00` mimo rastr tiskárny ESC/POS ignorují (NUL), S5 krok 6 to ověří.
  - UI po `PRERUSENO` radí: „Když další tisk vyjde nesmyslně, vypněte a zapněte tiskárnu.“

### 6.3 Odesílání (`Odesilac`, commonMain)

- Pruhy (nebo textové řádky) jdou do bloků podle kap. 5.1. Prodleva platí u BLE bez odezvy a u SPP.
- Průběh se počítá **v řádcích**, ne v bajtech.
- Měří se doba přenosu a bajty za sekundu. Zkušební tisk je uloží do `zmerenoBps`.
- Po posledním bloku následuje `Dotisk`: `min(5 s, vyska / 8 / 60 mm·s⁻¹)`, pak zavření spojení.

### 6.4 Odhad rychlosti

Účtenka 58 mm ≈ 800 řádků rastru × 48 B ≈ 38 kB. S `ESC J` ≈ 25 kB. Textem ≈ 30 řádků × 33 B ≈ 1 kB.

| Cesta | Rastr | Rastr s `ESC J` | Text bez diakritiky |
|---|---|---|---|
| BLE 20 B s odezvou, výchozí interval (~2 intervaly 30–50 ms na zápis) | ≈ 60–120 s | ≈ 40–80 s | ≈ 3 s |
| BLE 20 B s odezvou, `HIGH` | ≈ 45–60 s | ≈ 30–40 s | ≈ 1–2 s |
| BLE 180 B s odezvou, `HIGH` (po ověření) | ≈ 5–7 s | ≈ 3–5 s | < 1 s |
| SPP 256 B / 10 ms, rychlý modul | ≈ 2 s + tisk ≈ 2 s | ≈ 2 s | < 1 s |
| **strop modulu s UART 9600 Bd (≈ 960 B/s), SPP i BLE** | **≈ 40 s** | **≈ 26 s** | **≈ 1–2 s** |

**Závěr:**
- 20 B přes BLE stačí jen na start a na krátkou zkušební stránku.
- Na Androidu se u dual-mode tiskáren doporučí SPP.
- Pokud S5 potvrdí strop 960 B/s u referenčního kusu, rastrová účtenka potrvá asi 25–40 s na jakémkoli transportu. Pro stánek je to na hraně, proto průvodce změří dobu a nabídne rychlý textový režim bez diakritiky (TI17, Q10).
- Výchozí zůstává rastr: bez měření se nic nemění.

## 7. Nastavení › Tiskárna

### 7.1 Obrazovka a průvodce

- **Stav:**
  - „Žádná tiskárna“, nebo název, druh („Bluetooth“ / „Bluetooth LE“), šířka a režim;
  - „Ověřeno zkušebním tiskem“ ano/ne;
  - naměřená rychlost.
- **Vybrat tiskárnu:**
  1. oprávnění (kap. 10.2);
  2. výběr (kap. 5.3);
  3. případně potvrzení B1;
  4. autodetekce;
  5. zkušební tisk;
  6. otázka **„Jak zkušební stránka vypadá?“** (D6).

| Odpověď | Další krok (vždy jedna změna + nový zkušební tisk) |
|---|---|
| V pořádku | `overeno=true`; nabídnout „Zrychlit tisk“; je-li odhad doby účtenky z `zmerenoBps` > 10 s, ukázat ho a nabídnout „Rychlý tisk bez diakritiky“ (Q10) |
| Nic nevyjelo | BLE: přepnout typ zápisu → `ESC *` 24 → `ESC *` 8; u dual-mode připomenout druhou cestu (spárovat a zvolit „Spárované“) |
| Nesmysly, rozsypaný obraz | pomalejší přenos: blok 20 B a prodleva 25 → 50 → 100 ms (≈ 800 → 200 B/s; pro modul s UART 9600 Bd); pak `ESC *` 24 |
| Useknuté, chybí konec | delší prodleva a delší dotisk; pak menší blok |
| Roztažené, zmáčknuté, posunuté nebo mezery mezi pruhy | šířka (384 ↔ 576, pak ruční zadání); vypnout přeskakování prázdných řádků; `ESC *` 24 |

  Když nic nepomůže: „Tiskárna asi nepodporuje ESC/POS rastr“, nabídka rychlého textového režimu, odkaz na návod (kap. 12.2) a na systémový tisk.

- **Zrychlit tisk** (po „V pořádku“): zkušební tisk se zapnutým přeskakováním prázdných řádků, u BLE navíc s blokem `min(maxZapisB, 180)`. Uloží se jen po „V pořádku“, jinak se vrátí předchozí hodnoty.
- **Rychlý tisk bez diakritiky** (Q10): přepne `rezim` na `TEXT_BEZ_DIAKRITIKY` po zkušební stránce v tomto režimu. Ukázka je „Prilis zlutoucky kun“. Kdykoli jde vrátit. Vlastní text účtenky (`51`) se v něm tiskne bez velikosti a tučného, zarovnání řeší mezery, logo se netiskne.
- **Pokročilé (sbalené):**
  - šířka: předvolby 58/80 mm nebo ruční zadání, násobek 8 v rozsahu 256–832 (D7);
  - znaků na řádek (textový režim);
  - velikost bloku, prodleva;
  - režim, příkaz rastru;
  - přeskakovat prázdné řádky;
  - u BLE zápis s odezvou.
  - Každá změna nastaví `overeno=false`.
- **Zkušební tisk:** kdykoli znovu.
- **Zapomenout tiskárnu:** smaže profil pro pokladnu i zkoušku. UI to řekne. Systémové spárování se nemění.

### 7.2 Zkušební stránka (`ZkusebniStranka`, texty v Compose resources)

1. **`ESC/POS TEXT OK`** v ASCII textovém režimu jako první řádek: i když rastr selže, je vidět, že tiskárna data přijímá.
2. Rastr, krátký (asi 250 řádků, ≈ 12 kB, při 960 B/s ≈ 12 s):
   - nadpis „TEST TISKÁRNY – NENÍ ÚČTENKA“;
   - „Příliš žluťoučký kůň úpěl ďábelské ódy“;
   - pravítko a rámeček přes celou `sirkaBodu`;
   - krátká šachovnice a diagonála;
   - **dvě vodorovné značky** oddělené mezerou 48 bodů: horní pár mezerou z `ESC J 48`, dolní pár mezerou z rastru (D5). Liší-li se mezery, jednotka posunu nesedí.
3. Parametry profilu (druh, šířka, režim, blok, prodleva, příkaz, přeskakování) a verze aplikace.

V režimu `TEXT_BEZ_DIAKRITIKY` je stránka jen textová: 32/48 znaků, pravítko z číslic.

Na stránce nejsou adresa, údaje prodejce ani zápis do DB. Vlastní API je `ZkusebniStranka.vytvor(profil, texty): Sequence<ByteArray>`, mimo `UctenkyService`. Po tisku aplikace ukáže naměřenou dobu a odhad pro účtenku.

### 7.3 Uložení profilu (TI5)

| | Varianta | + | − |
|---|---|---|---|
| U-A | **soubor mimo DB** (`noBackupFilesDir/tiskarna.cfg`, iOS Application Support s `isExcludedFromBackup`) | nastavení zařízení, ne evidence; společné pro oba procesy; nezávisí na otevřené DB ani na obnově | souběh zápisů = poslední vyhrává |
| U-B | `nastaveni` v DB (`tisk.*`) | existující mechanismus | DB pro každé prostředí: zkouška by tiskárnu ztratila; obnova cizí klíče zahazuje; zápis vyžaduje otevřenou DB |
| U-C | SharedPreferences | jednoduché | mezi procesy nespolehlivé |

**Doporučeno U-A.**
- **Formát:** vlastní řádky `klic=hodnota` (UTF-8, první řádek `verze=1`), bez `kotlinx-serialization-json`.
- **Načítání:**
  - limit 4 KiB, neznámé klíče se ignorují;
  - MAC `^[0-9A-F]{2}(:[0-9A-F]{2}){5}$`, iOS UUID a BLE UUID regulárním výrazem;
  - výčty jen z pevných hodnot, rozsahy podle kap. 4;
  - neznámá verze nebo jakákoli chyba = `null`.
- **Zápis:** `tiskarna.cfg.<proces>.tmp` + atomický rename. `nacti`/`uloz` jsou `suspend` na `IO`.
- **Očištění názvu:** odstraní znaky Unicode Cc a Cf (vč. U+200B–200F, U+202A–202E, U+2066–2069) a osamocené surogáty, pak zkrátí na 40 kódových bodů.
- V zálohách ani v exportu soubor není (`dataExtractionRules` vylučuje vše).

## 8. Tisk účtenky

### 8.1 UI (obrazovka Účtenka)

- **S ověřenou tiskárnou:** hlavní tlačítko „Vytisknout“, sekundární „Poslat nebo uložit PDF“, v přetečení „Vytisknout přes systém…“.
- **Bez tiskárny nebo bez ověření:** rozložení jako dnes, navíc „Nastavit tiskárnu“ a „Vytisknout přes systém…“.
- Před tiskem kopie text „Bude označeno KOPIE“ (`dalsiPdfJeKopie` → `dalsiVydaniJeKopie`).
- **Během tisku:**
  - průběh, „Zrušit“;
  - text „Nechte aplikaci otevřenou, dokud se tiskne“ (D11);
  - obrazovku lze opustit, protože úloha běží ve scope procesu.
- **Filtrování stavu (K1):**
  - VM zobrazuje jen stav, jehož `zadani` je jeho tržba;
  - běží-li úloha jiného zadání, ukáže „Tiskne se jiná účtenka“ a „Vytisknout“ je vypnuté;
  - koncový stav cizího zadání se ignoruje.
- **Po chybě:**
  - text podle `ChybaTisku` a „Zkusit znovu“;
  - když `vydaniZapsano`, navíc „Další výtisk bude označen KOPIE“;
  - `CHYBI_OPRAVNENI` → „Povolit“, při trvalém zamítnutí nastavení aplikace;
  - `BT_VYPNUTY` → „Zapnout Bluetooth“;
  - `NEDOSTUPNA` → „Je tiskárna zapnutá a v dosahu? Po delší nečinnosti se mohla sama vypnout.“;
  - `NEOVERENO` → „Zkušební tisk“;
  - `TISKNE_JINDE` → „Tiskne se ve zkušebním režimu / v pokladně, zkuste za chvíli“.
- **Tisk z Potvrzení:** v1 přes obrazovku Účtenka (Q3).

### 8.2 Okamžik zápisu vydání (TI4)

| | Kdy se zapíše `vydana_uctenka(TISK)` | + | − |
|---|---|---|---|
| Z-A | před připojením (jako PDF) | shodné s PDF | vypnutá tiskárna, BT nebo dosah spotřebují originál |
| **Z-B′** | **po připojení a po úspěšném zápisu `ESC @`, před daty** | selhání připojení i prvního zápisu (bonding, `INSUFFICIENT_AUTHENTICATION`, D2) nic nespotřebují; KOPII určí zápis jako dnes; nikdy dva originály | přerušení nebo papír uprostřed → další výtisk je KOPIE (neškodné, U23) |
| Z-C | po odeslání dat | originál se nespotřebuje při přerušení | obsah se určuje před zápisem → souběh a riziko dvou originálů; „odesláno“ ≠ „vytištěno“ |

**Doporučeno Z-B′.**
- U zápisu bez odezvy `ESC @` neprokáže doručení, jen místní přijetí. To je přijatá mez.
- Mění se doporučení v `34` kap. 9.2 U23.
- Systémový tisk (PT4, kap. 5.4) zapisuje `TISK` před předáním `PrintManager`, jako PDF: systém výsledek spolehlivě nehlásí.

### 8.3 Stavový automat `TiskovaSluzba`

```
Necinny
  tiskni(z): běží-li v procesu úloha → false
  ─ kontrola (rychlá, bez zápisu):
      profil? → BEZ_TISKARNY;   Uctenka && !profil.overeno → NEOVERENO
      oprávnění → CHYBI_OPRAVNENI;   BT → BT_VYPNUTY | BT_NEPODPOROVAN
      RASTR && !kreslic.podporovano → NEPODPOROVANO_PLATFORMOU
      Uctenka && RASTR: kreslic.plan(nahled).vyska + rezerva > LIMIT → PRILIS_DLOUHA
  ─ ZamekTisku.pod { … }  (null → TISKNE_JINDE)                         [D13]
  ─ Pripojovani(z)  12 s → NEDOSTUPNA | NEKOMPATIBILNI | JINA
      BLE: zjistenyBle ≠ profil.ble:
         Uctenka → zavřít, profil.overeno=false, Chyba(NEOVERENO, false)   [D10]
         ZkusebniStranka → profil.ble = zjištěný, pokračovat
      BLE: requestConnectionPriority(HIGH)
  ─ příprava: [mozneRozpracovano] nulová výplň; ESC @  (selhání → NEDOSTUPNA/NEKOMPATIBILNI, zapsáno=false)  [K2, D2]
  ─ [Uctenka] withContext(NonCancellable) { uctenky.vydej(trzba, TISK, popis, texty) }   ← jediný zápis do DB
      LimitVydani → LIMIT;  Soubeh → SOUBEH;  jiná bez nouzového → ZAPIS_VYDANI  (vše zapsáno=false)
      Ok(jeKopie, zaznamenano)  → plán z výsledné účtenky (vejde se díky rezervě)
      zrus() během vydej se uplatní až po něm → ZRUSENO, zapsáno=true
  ─ Odesilani(z, radek, radku)
      odpojení / watchdog → profil.mozneRozpracovano=true, Chyba(PRERUSENO, zapsáno)
      zrus() → dopsat pruh nulami + ESC @ (je-li spojení), Chyba(ZRUSENO, zapsáno)
  ─ Dotisk(z) → profil.mozneRozpracovano=false → Hotovo(z, kopie, nouzove, dobaMs)
  finally (NonCancellable): spojeni.zavri(), uvolnit zámek
  catch Throwable (mimo CancellationException) → Chyba(z, JINA, zapsáno podle fáze), log jen simpleName   [B4]

Reset (K1): Hotovo/Chyba drží, dokud vlastník nezavolá potvrd(z) (zavření hlášky, onCleared VM)
            nebo nezačne nová úloha; Pripojovani/Odesilani/Dotisk reset nemají.
```

- **Scope:** `CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler)`, handler loguje jen `simpleName` (B4). SPP I/O běží na `IO`.
- **Tisk neblokuje prodej ani frontu EET:**
  - transakce `vydej` je krátká a skončí před I/O tiskárny;
  - bez wake locku a bez FGS;
  - prodej, fronta ani `RelacePokladny` o tisku nevědí.
- **Tisk nemění data tržby.** Jediný zápis je `vydana_uctenka` přes `UctenkyService.vydej(TISK)`. Test hlídá, že jiné volání jádra nevznikne.
- **Zámek mezi procesy (D13):** Android `FileChannel.tryLock` na `noBackupFilesDir/tisk.lock` po dobu spojení. Druhý proces dostane `TISKNE_JINDE` dřív, než se připojí.
- **Spojení** se drží jen po dobu úlohy.
- **Log:**
  - zapisuje se: druh, režim, fáze, `ChybaTisku`, počet řádků a bajtů, doba, B/s, `trzba.id`, `zabezpecene`;
  - **nikdy** adresa, název, obsah účtenky ani text výjimky. `Redakce` maskuje MAC.

## 9. Zkušební režim (oddělený proces `:zkouska`) (TI8)

**Doporučeno: zkouška smí tisknout.**
- **Označení:** tiskne se stejná `Uctenka`. „ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ“ nahoře i dole, „Zkouška č.“, „Tržba nebyla zaevidována“, „UKÁZKA“ a chybějící EIČ jsou v modelu (`nactiTextyUctenky(zkusebni=true)`). Platí to v rastru i v textovém režimu a tisk je nemůže vynechat.
- **Profil:** společný (U-A). Nastavení › Tiskárna je dostupné i ve zkoušce (není v `TRASY_BEZ_ZKOUSKY`).
  - „Zapomenout tiskárnu“ ve zkoušce smaže tiskárnu i ostré pokladně. UI to řekne.
  - Konec zkoušky profil nesmaže. `PRIVACY.md` to uvede.
- **Souběh (D13):** tisk ostré pokladny může po přechodu do zkoušky ještě dobíhat. Proložení zápisů zabrání zámek (kap. 8.3).
- **Inicializace (B2):**
  - `KableInitializer` běží přes `androidx.startup` jen v hlavním procesu;
  - zkušební proces ho při startu zavolá ručně, vedle Compose resources a FileKit (`docs/45`:76): `AppInitializer.getInstance(app).initializeComponent(<KableInitializer>::class.java)`;
  - přesný název třídy v Kable 0.46 ověří koder;
  - ověřit na emulátoru: zkouška → Nastavení › Tiskárna → Hledat, bez pádu.
- Zkouška nic neodesílá ani nepodepisuje. Tisk na tom nic nemění (R22, `45`).

## 10. Oprávnění, manifest, CI, soukromí, závislosti

### 10.1 Manifest (`androidApp/src/main/AndroidManifest.xml`; minSdk 31)

```xml
<!-- Tisk účtenky (docs/47): spárované tiskárny a připojení (BLE i SPP) -->
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<!-- Hledání BLE tiskáren; nikdy k určení polohy (M8b hlídá neverForLocation) -->
<uses-permission android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" tools:targetApi="s" />
<uses-feature android:name="android.hardware.bluetooth" android:required="false" />
<uses-feature android:name="android.hardware.bluetooth_le" android:required="false" />
```

- **Nikdy:**
  - `BLUETOOTH`, `BLUETOOTH_ADMIN`;
  - `maxSdkVersion` u SCAN ani CONNECT;
  - oprávnění k poloze;
  - artefakt `kable-default-permissions`, který přidává legacy oprávnění a polohu (M8 by ho stejně odmítla).
- Komentář na ř. 12 se nahradí.

### 10.2 Žádost za běhu

| Akce | Oprávnění |
|---|---|
| seznam spárovaných, připojení SPP i BLE, `ACTION_REQUEST_ENABLE` | `BLUETOOTH_CONNECT` |
| BLE sken (výběr) a záložní sken před připojením na API 31–32 (kap. 5.1) | `BLUETOOTH_SCAN` |

- Aplikace se ptá až při potřebě: „Vybrat tiskárnu“ žádá obojí, „Vytisknout“ jen CONNECT. Před systémovým dialogem je jedna věta proč. Při trvalém zamítnutí nabídne nastavení aplikace.
- Bez oprávnění funguje vše ostatní včetně PDF a systémového tisku.
- `awaitBluetooth` přejde na `BluetoothManager` z `Context`.

### 10.3 Kontrola manifestu: **allowlist schválen autorem 22. 12. 2026 (Q9 A)**

- **M8:** `POVOLENA_OPRAVNENI` += `android.permission.BLUETOOTH_CONNECT`, `android.permission.BLUETOOTH_SCAN`.
- **M8b** pro **všechny** tagy oprávnění (`uses-permission`, `uses-permission-sdk-23`):
  - `BLUETOOTH_SCAN` musí mít `usesPermissionFlags` **přesně** `0x10000` (neverForLocation);
  - SCAN ani CONNECT nesmí mít `maxSdkVersion`.
- **M8c (povinná):** každé `uses-feature` `android.hardware.bluetooth*` má `required=false`.
- **Samotest:**
  - pozitivní případ z **reálného výstupu `aapt2`** nad debug APK;
  - případy „tisk odložen“ (ř. 1193–1194) obrátit;
  - nové negativní případy:
    - SCAN bez příznaku;
    - SCAN s `0x10001`;
    - SCAN ve `uses-permission-sdk-23` bez příznaku;
    - SCAN nebo CONNECT s `maxSdkVersion`;
    - `BLUETOOTH`, `BLUETOOTH_ADMIN`;
    - `ACCESS_FINE_LOCATION` vedle SCAN;
    - `uses-feature … required=true`.
- Jiné kontroly v `tools/ci` se nemění.

### 10.4 Soukromí: nové znění `PRIVACY.md` (B3)

Platí i pro kopii `shared/.../files/zasady.md` (shodu hlídá `PribaleneTextyTest`) a pro web. Věty o systémovém tisku přibudou až s PT4.

**Čeština:**

- **Úvod (ř. 5) nahradit:**

  > Aplikace **neposílá žádná data autorovi ani třetím stranám** a nemá žádný server. S údaji, které do ní zadáte, pracuje jen ve vašem telefonu. Sama odesílá ven jen tržby, protože to ukládá zákon, a zprávy testu spojení, obojí Finanční správě, a účtenky, když o tisk požádáte, na tiskárnu, kterou si vyberete. Export, zálohu, záznam pro hledání chyb a PDF účtenky uložíte, pošlete nebo předáte k tisku jiné aplikaci jen vy. Autorem aplikace je OK3NKO (ok3nko.cz).

- **„Komu aplikace údaje posílá“, první věta:** „Jen **Finanční správě ČR**, …“ → „**Finanční správě ČR**, …“ (dál beze změny). Na konec oddílu přidat: „Účtenku pošle tiskárně, kterou si vyberete (oddíl Tiskárna).“

- **Nový oddíl za „Export a záloha“:**

  > ## Tiskárna
  >
  > Vyberete-li v Nastavení tiskárnu, aplikace si v telefonu uloží její Bluetooth adresu, název a nastavení tisku. Tyto údaje nepatří do zálohy telefonu ani do zálohy z aplikace. Seznam spárovaných a okolních zařízení Bluetooth aplikace jen zobrazí k výběru a neukládá ho. Oprávnění „Zařízení v okolí“ používá jen k nalezení tiskárny a připojení k ní, nikdy k určení polohy. Při tisku pošle tiskárně obsah účtenky: údaje prodávajícího, položky, částky, číslo dokladu a stav evidence s POK. Přenos přes Bluetooth nemusí být šifrovaný. Tiskárnu sdílí pokladna i zkušební režim: konec zkoušky ji nesmaže, „Zapomenout tiskárnu“ ji smaže pro obojí.
  >
  > **Tisk přes systém:** zvolíte-li „Vytisknout přes systém“, předá aplikace PDF účtenky tiskové službě, kterou vyberete v Androidu. Ta ho může poslat tiskárně po místní síti nebo přes internet a zpracovává ho podle vlastních zásad.

- **„Co aplikace nedělá“, 3. odrážka:** „sama nesdílí data s nikým kromě Finanční správy a tiskárny, kterou si vyberete.“

- **„Zkušební režim“:** za „(export, PDF výtisku)“ doplnit „ani vybranou tiskárnu“.

**English:**

- **Odstavec 1:** „It communicates only with the **Czech Financial Administration**, …“ → „Apart from printing receipts on a printer you select (see below), it communicates only with the **Czech Financial Administration**, …“

- **Nový odstavec za odstavcem o exportu:**

  > **Printer.** If you select a printer, the app stores its Bluetooth address, name and print settings on the phone; they are excluded from phone and app backups. Paired and nearby Bluetooth devices are only listed for selection and are not stored; the "Nearby devices" permission is never used to determine your location. When you print, the receipt content (seller details, items, amounts, receipt number, registration status and confirmation code) is sent to the printer over Bluetooth, which may be unencrypted. The printer is shared by the register and trial mode; ending a trial does not remove it, "Forget printer" removes it for both. **Print via system:** the receipt PDF is handed to the Android print service you choose, which may send it to a printer over the local network or the internet under its own policy.

- **Trial mode:** „…(export, PDF printout) are not deleted when a trial ends“ → „…(export, PDF printout) and the selected printer are not deleted when a trial ends“.

### 10.5 Závislosti

**Žádná nová.** Kable 0.46.0 už je v buildu (v metadatech, Apache-2.0, bez známé CVE). SPP, `Canvas`/`Bitmap`, `PrintManager` a `FileLock` jsou z Android SDK nebo JDK v androidMain.

### 10.6 Model hrozeb

| Hrozba | Opatření |
|---|---|
| data do zařízení, které není tiskárna (podvržené nebo omylem zvolené) | třídění SPP podle `BluetoothClass`, výběr charakteristiky s vyřazením SIG, DFU, OTA, SMP a HID; potvrzení před prvním odesláním neznámému zařízení (kap. 5); obsah účtenky dostává zákazník tak jako tak |
| zápis do DFU/OTA charakteristiky (rozbití cizího zařízení) | deny-list a přednost vzoru UART (kap. 5.1); test s DFU službou |
| škodlivý název BLE zařízení | očištění (Cc, Cf, bidi, surogáty), 40 kódových bodů; nikdy do logu |
| SPP „insecure“, BLE bez šifrování | obsah účtenky není tajný; do logu jen příznak; přijaté riziko |
| EIČ po Bluetooth | EIČ se na účtenku netiskne nikdy (`34` kap. 9.3, volba odstraněna v `51` UV0) |
| poloha z BT skenu | `neverForLocation`, žádné oprávnění k poloze, M8b |
| poškozený nebo podvržený `tiskarna.cfg` | 4 KiB, regexy, pevné výčty, rozsahy, `null` při chybě |
| vstup z tiskárny (přetečení, parser) | v1 nic nečte (žádné notifikace GATT ani `InputStream`) |
| výjimka z Bluetooth shodí proces | `Throwable` → `Chyba`, `CoroutineExceptionHandler`, `checkBluetoothAddress` |
| proložené zápisy dvou procesů | zámek souboru |
| ustřižený nebo neúplný výtisk | `PRERUSENO`, další je KOPIE, rada vypnout a zapnout; zkušební stránka ustřižená = přijatelné |
| tisk mění evidenci | jediný zápis `vydej(TISK)`; test |
| únik do logu | jen typy a čísla; Kable `Warnings`; `Redakce` maskuje MAC |
| systémový tisk pošle PDF do sítě nebo cloudu | volba obsluhy, uvedeno v `PRIVACY.md`; bez FileProvideru |

### 10.7 Znění pro `docs/42`

- **Řádek Oprávnění:** doplnit „+ Zařízení v okolí (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` s `neverForLocation`) jen pro tisk účtenky (`47`)“.
- **B-D6:** doplnit „Vráceno s tiskem 22. 12. 2026 (`47`), kontrola M8/M8b/M8c“.
- **Kap. 1a bod 4:** „Tisk se do produkce nedělá“ → „Tisk účtenky se vrací (autor 22. 12. 2026, `47`)“.
- **Data safety (úvaha k zápisu):**
  - Přenos do tiskárny, kterou si obsluha sama zvolí, probíhá na její pokyn a bez účasti vývojáře ani třetí strany. Podle našeho výkladu proto nejde o „collection“ ani „sharing“ ve smyslu Google Play: data neodcházejí vývojáři ani na server třetí strany.
  - Systémový tisk je předání jiné aplikaci na pokyn uživatele, stejně jako sdílení.
  - Před vyplněním formuláře to ověřit v nápovědě Play Console. Při nejistotě uvést konzervativně.

## 11. Testy

| Úroveň | Co |
|---|---|
| JVM / host (`commonTest` → `:shared:testAndroidHostTest`, iOS simulátor) | **Snapshot `PrvekPdf`** pro reprezentativní účtenky (před refaktorem, D12) |
| | `EscPos`: přesné bajty `ESC @`, hlavička `GS v 0`, pruhy po 24, `ESC *` 33 a 1, `ESC J` jen s přepínačem, `ESC d`; žádné `ESC t`; textový režim jen bajty 0x20–0x7E a `LF` |
| | **Dekodér ESC/POS (jen v testech):** bajty → bitmapa, round-trip pro `GS v 0`, `ESC *` 24 a 8, s `ESC J` i bez; nulová výplň + `ESC @` po přerušeném pruhu dá čistý další výtisk (K2) |
| | 1 bit: MSB vlevo, šířka 256–832 po 8, práh |
| | `RozmeryVystupu`: rastr nepřeteče šířku, pořadí řádků jako `TextovaUctenka`; výška s rezervou KOPIE pokryje skutečnou (D1) |
| | Text bez diakritiky (Q10): mapování č/š/ř/ů…, `×`, `–`, `·`; zkušební označení a „KOPIE“ zůstanou; 32/48 znaků |
| | `Odesilac`: blok = `min(paketB, maxZapisB)` (D4), prodleva podle typu, průběh v řádcích, měření B/s (virtuální čas), watchdog, `zrus()` dopíše pruh, příznak `mozneRozpracovano` |
| | `VyberCharakteristiky`: známé pořadí, vzor UART, vyřazení SIG, DFU (`fe59`, `00001530-…`), SMP, OTA, HID (B1/D8) |
| | `TiskovaSluzba` (fake transport, kreslič, jádro, zámek): pořadí kroků (bez připojení a `ESC @` se `vydej` nevolá), každá `ChybaTisku` a `vydaniZapsano`, `NEOVERENO` při změně BLE cíle, `PRILIS_DLOUHA` před zápisem, `SOUBEH`, `vydej` nezrušitelný, KOPIE po přerušení, nouzové vydání, jedna úloha, `TISKNE_JINDE`, zavření spojení i po zrušení, **transport vyhodí `RuntimeException` → `Chyba(JINA)` a proces žije** (B4), **jediné volání jádra = `vydej(TISK)`**, stav nese zadání a `potvrd` resetuje (K1) |
| | `ProfilTiskarny`: formát tam a zpět, validace (MAC, UUID, výčty, rozsahy, 4 KiB, neznámá verze), očištění názvu (Cc, Cf, bidi, surogáty, 40 kódových bodů), `toString` bez adresy |
| | Zkouška: plán rastru i text zkušebního výtisku obsahují „ZKUŠEBNÍ VÝTISK“ nahoře i dole (rozšířit `ZkusebniVytiskTest`); zkušební stránka bez údajů prodejce; `Redakce` maskuje MAC |
| | ViewModely Nastavení › Tiskárna (průvodce podle odpovědi, odhad doby) a Účtenka (filtr podle zadání, KOPIE, tlačítka) |
| CI skript | samotest `kontrola-manifestu.py` (kap. 10.3), kontrola nad APK |
| Zařízení / emulátor (`connectedAndroidDeviceTest`) | `KreslicRastruAndroid`: šířka, výška = plán, pruhy po částech = celek pixel po pixelu, „Ř“ ≠ „R“; `UlozisteTiskarnySoubor` a `ZamekTiskuSoubor` ze dvou procesů; inicializace Kable ve zkoušce (B2) |
| Ruční (emulátor) | UI stavy bez tiskárny, oprávnění (zamítnuto i trvale), BT vypnutý, zkouška → Hledat bez pádu, systémový tisk („Uložit jako PDF“) |
| Ruční S5 (Motorola) | kap. 12 |

**Modely podle `docs/15`:** `TiskovaSluzbaTest`, `Odesilac`, dekodér a `VyberCharakteristiky` jsou kritické testy, píše je tester **opus**. Ostatní píše tester sonnet. Koder sonnet.

## 12. Ověření

### 12.1 S5 na referenční tiskárně (Motorola, Android 15), záznam do `docs/10` a `09`

Výchozí stav: tiskárna je spárovaná přes Classic jako „PTP-II“, adresa je ověřená, self-test v kap. 0.

1. **nRF Connect:**
   - služby, charakteristiky (write / write without response, notify), MTU, název;
   - zda se BLE adresa liší od Classic;
   - do `docs/10` zapsat jen UUID, ne adresu.
2. **SPP:**
   - vybrat „Spárované“, zkušební tisk (text, diakritika, rámeček, značky `ESC J`, šachovnice);
   - **naměřené B/s**: potvrdí, nebo vyvrátí strop ≈ 960 B/s (UART 9600 Bd);
   - účtenka originál a kopie, doba;
   - `zabezpecene`.
3. **BLE:**
   - sken a výběr, zkušební tisk s 20 B (doba, B/s);
   - „Zrychlit tisk“ (doba a správnost);
   - zápis bez odezvy s prodlevou 25 ms (≈ 800 B/s) a menší, zda modul nezahazuje data.
4. **Zálohy a režimy:**
   - `ESC *` 24 a 8 přes Pokročilé;
   - režim „Rychlý tisk bez diakritiky“ (doba účtenky);
   - jednotka `ESC J` podle značek.
5. **Pomalý přenos (D6):** při rozpadu rastru projít průvodce „Nesmysly“ a zapsat, která prodleva pomohla.
6. **Přerušení (K2):** vypnout tiskárnu uprostřed účtenky → `PRERUSENO`, zapnout a vytisknout znovu: KOPIE musí vyjít čistě. Totéž se „Zrušit“ uprostřed bez vypnutí.
7. **Chyby:**
   - BT vypnutý, tiskárna vypnutá (i automaticky po 120 min), mimo dosah;
   - oprávnění zamítnuté i trvale zamítnuté;
   - neznámé zařízení (sluchátka) → potvrzení B1.
8. **Prodej během tisku:** tisk běží, prodej Hotově projde, EET odešle.
9. **Zkouška:**
   - tisk s „ZKUŠEBNÍ VÝTISK“;
   - pokus o tisk v pokladně, zatímco dobíhá tisk ve zkoušce → `TISKNE_JINDE`;
   - Hledat ve zkoušce bez pádu (B2).
10. **Systémový tisk:** Mopria nebo „Uložit jako PDF“, volitelně RawBT přes sdílení.
11. **Výsledek:**
    - řádek tabulky `docs/10`: model a FW z self-testu, služba a charakteristika, paket, SPP, BLE, B/s, `GS v 0`, `ESC *`, jednotka `ESC J`, doby rastru a textu, poznámka;
    - do `09` S5 „Android ✅/❌“; iOS ve fázi „iOS release“.

### 12.2 Návod „Půjde vaše tiskárna?“ (README nebo Wiki, odkaz z Nastavení › Tiskárna)

- **Musí umět ESC/POS.** V popisu je „ESC/POS“ nebo „kompatibilní s Epson“. „Cat printer“ a tiskárny s vlastní aplikací (PeriPage, Phomemo apod.) nepůjdou.
- **Připojení:**
  - Android: klasický Bluetooth **nebo** Bluetooth LE / BT 4.0 „dual“;
  - iPhone: jen Bluetooth LE (v popisu „iOS“). Tiskárna „jen Android“ na iPhonu nepůjde.
- **Šířka:** 58 mm (384 bodů) nebo 80 mm (576 bodů), jiné šířky v Pokročilých.
- **Self-test tiskárny** (obvykle podržet tlačítko FEED při zapínání) ukáže:
  - zda umí BT/BLE;
  - PIN;
  - výchozí písmo (12×24 = 32 znaků na 58 mm);
  - kódovou stránku (pro rastr nevadí);
  - někdy i rychlost rozhraní.
- **Zkouška:** spárovat (Android: Nastavení telefonu › Bluetooth, PIN obvykle 0000 nebo 1234), v aplikaci Nastavení › Tiskárna › Vybrat a zkušební tisk. Aplikace ukáže dobu tisku.
- **Tiskne pomalu:** „Zrychlit tisk“, případně „Rychlý tisk bez diakritiky“.
- **Nejde to:** průvodce „Jak zkušební stránka vypadá?“. Na Androidu ještě „Vytisknout přes systém“ nebo sdílení PDF do tiskové aplikace (např. RawBT).

## 13. Rozdělení na PR a agenti

| PR | Větev | Obsah | Agenti (`docs/15`) |
|---|---|---|---|
| PT0 | `docs/navrh-tisk` | tento návrh; po schválení `CLAUDE.md`, `13`, `06`, `08`, `10`, `34` (U23), `12` (ř. 117, 118, 123) | řídicí session |
| PT1 | `feat/tisk-jadro` | **snapshot `PrvekPdf` → `RozmeryVystupu`**; `core`: `VydanaUctenka.jeKopie`, MAC v `Redakce`, případně text bez diakritiky (Q10); commonMain: profil a jeho formát, `EscPos`, 1 bit, `Odesilac`, `VyberCharakteristiky`, `TransportTisku`, `ZamekTisku`, `TiskovaSluzba` + fake, `ZkusebniStranka`, testy vč. dekodéru | koder sonnet → tester **opus** → oponent; bezpecak (log, parser profilu, výběr charakteristiky) |
| PT2a | `feat/tisk-android` | manifest, M8/M8b/M8c + samotest (po Q9), oprávnění za běhu, `SppTransport`, `KreslicRastruAndroid`, `UlozisteTiskarnySoubor`, `ZamekTiskuSoubor`, `StavBluetoothAndroid`, Nastavení › Tiskárna (SPP oddíl, průvodce, měření, pokročilé, zapomenout), inicializace Kable ve zkoušce, `PRIVACY.md` cs/en + `zasady.md` (kap. 10.4 bez systémového tisku), `docs/42`; **po něm S5 kroky 1, 2, 4, 5, 7** | **bezpecak povinný**, oponent, designer (UI), koder sonnet, tester |
| PT2b | `feat/tisk-ble` | `BleTransport` (z `BlePrinter`, `HIGH` priorita, `getRemoteLeDevice`, logování Kable), BLE oddíl v Nastavení, potvrzení B1, „Zrychlit tisk“ pro BLE; **S5 krok 3** | **bezpecak povinný**, oponent, tester |
| PT3 | `feat/tisk-uctenky` | obrazovka Účtenka: Vytisknout, filtr stavu, KOPIE, Z-B′, zkouška, rozšířený `ZkusebniVytiskTest`; **S5 kroky 6, 8, 9** | oponent, bezpecak (diff), kontrolor-eet krátce (EIČ se netiskne, tržba ani Data se nemění) |
| PT4 | `feat/tisk-system` | „Vytisknout přes systém…“ (`vydej(TISK)` → nové PDF → `PrintManager`, `onWrite` bez FileProvideru), věty o systémovém tisku v `PRIVACY.md`, návod 12.2; **S5 krok 10** | oponent, bezpecak krátce |
| později | „iOS release“ | `KreslicRastruIos`, `NSBluetoothAlwaysUsageDescription`, `retrievePeripherals`, AirPrint (volitelně), S5 na iPhonu | |

**Pořadí:** PT1 → PT2a → PT2b → PT3 → PT4.
- PT2b smí běžet souběžně s PT3 jen tehdy, když se nedotkne obrazovky Účtenka.
- PT4 sahá do stejných souborů jako PT3, proto až po něm.

### 13.1 Upřesnění při realizaci PT1

Kde se kód liší od kap. 4–8, platí toto:

- **`mozneRozpracovano`** se zapíše jako `true` už před prvním pruhem dat a zruší se až po dotisku nebo po čistém zrušení. Pokryje i ukončení procesu uprostřed tisku.
- **Nulová výplň** má vždy délku pro nejširší pruh (832 bodů) + 1 B: šířka v profilu se od přerušení mohla změnit.
- **`ESC *` 8 bodů** má svisle třetinovou hustotu: pruh má 24 řádků a tři řádky rastru tvoří jeden bod. Svislé rozlišení je třetinové; poměr stran ověří S5.
- **Profil** má navíc `dotiskNavicMs` (čekání před zavřením spojení, krok průvodce „Useknuté, chybí konec“). `ProfilTiskarny.sCilem` mění BLE cíl, zruší ověření a srovná výchozí prodlevu podle typu zápisu; použije ho i průvodce.
- **`UlozisteTiskarny.uprav`** mění profil pod zámkem, který má platit i mezi procesy. `uloz` odmítne profil, který by nešel načíst (`FormatProfilu.jePlatny`).
- **BLE cíl:** `VyberCharakteristiky.vyber` drží uložený cíl, dokud ho tiskárna nabízí včetně typu zápisu. BLE spojení bez cíle = `NEKOMPATIBILNI`. Nový cíl ze zkušební stránky je vždy neověřený.
- **Smlouva transportu** (`PripojeniTisku`): `zapis` i `zavri` musí jít zrušit; chyby spojení nejsou `RuntimeException`, tu služba bere jako chybu programu (`JINA`).
- **`zmerenoBps`** je u SPP horní odhad: zápis může skončit už v bufferu telefonu. Ověří S5.

### 13.2 Upřesnění při realizaci PT2a

- **Oprávnění:** PT2a žádá jen `BLUETOOTH_CONNECT`. `BLUETOOTH_SCAN` je v manifestu, ale žádá se o něj až s hledáním BLE (PT2b). Stejně tak zastavení BLE skenu před připojením SPP přijde až s PT2b.
- **Třídění SPP:** nahoře jen IMAGING, pak zařízení se službou `1101` v cache, pak ostatní (UNCATEGORIZED, MISC, neznámá třída). NETWORKING a PERIPHERAL jsou navíc mezi „asi není tiskárna“. Bez potvrzení B1 se tiskne jen na IMAGING: službu `1101` mívají i jiná zařízení.
- **SPP spojení:** blokující volání běží mimo volajícího; zrušení (timeout, watchdog, „Zrušit“) zavře socket a na konec volání nečeká. Připojuje se jen k zařízení, které je v tu chvíli spárované.
- **Soubory:** `tiskarna.cfg` a `tiskarna.lock` (profil), `tisk.lock` (tisk), vše v `noBackupFilesDir`. Přejmenování a mazání profilu má úzkou výjimku Z12/Z12b (`11`; autor 22. 12. 2026).
- **Zavření socketu** při zrušení běží na vlastním vlákně: zaseklé `close()` by jinak zablokovalo službu i zámek do restartu procesu. Zrušené spárování se hlásí jako `NEKOMPATIBILNI` (text radí zkontrolovat spárování).
- **„Zapomenout tiskárnu“** nesmaže případný `tiskarna.cfg.<proces>.tmp` po pádu uprostřed zápisu; přepíše ho další uložení. Vědomě ponecháno (soukromé úložiště, mimo zálohy).
- **`TiskPlatformy`** (služba, úložiště, transporty) je v Koinu jen na Androidu v grafu `Povoleno`, v obou procesech. Bez ní se řádek ani obrazovka Tiskárna nenabízí (iOS).
- **Průvodce:** šířka se zkusí přepnout jednou; nepomůže-li to, vrátí se spolu s dalším krokem. Odpověď „Nic“ nebo „Nesmysly“ po zkusmé šířce ji také vrátí a řeší se dál původní potíž. Když nic nepomůže, vrátí se profil z doby před průvodcem (jinak by zůstalo nejpomalejší nastavení). Otázku „Jak vypadá?“ dostane jen obrazovka, která tisk spustila; po odchodu se tiskne znovu. Nepotvrzené zrychlení a textový režim se vrátí i po opuštění obrazovky.
- **`awaitBluetooth`** (starý `BlePrinter`) zůstává do PT2b, tisk používá `StavBluetoothAndroid` nad `BluetoothManager`.
- **Chybí do dalších PR:** odkaz na návod (12.2) a na systémový tisk po „nic nepomůže“ (PT4), přepínač BLE zápisu s odezvou v Pokročilých (PT2b).

### 13.3 Upřesnění při realizaci PT3

- **`StavTisku.Hotovo` a `Chyba`** nesou i vydanou účtenku (`vydana`). Obrazovka po tisku ukazuje to, co šlo na papír, stejně jako po PDF, a nouzové vydání hlásí i po přerušeném tisku.
- **Po odstranění potíže s Bluetooth** (povolené oprávnění, zapnutý Bluetooth) a po ověření tiskárny v Nastavení se příslušná chyba zavře sama. Tisk se sám nespustí.
- **„Zkusit znovu“** nahrazuje „Vytisknout“ jen u chyb, které může spravit nový pokus. U `LIMIT`, `PRILIS_DLOUHA`, `BT_NEPODPOROVAN` a `NEPODPOROVANO_PLATFORMOU` zůstává „Vytisknout“; `NEKOMPATIBILNI` nabízí i „Nastavit tiskárnu“.
- **Průběh, „Zrušit“ a chyby** jsou v rolované části nad náhledem a při změně fáze se k nim obrazovka přiroluje. Spodní tlačítka jsou během tisku vypnutá.
- **„Bude označeno KOPIE“** se neukazuje během tisku (může vyjíždět originál) ani vedle chyby, která totéž už říká.
- **PDF a tisk téže účtenky** neběží z jedné obrazovky současně.
- **Tiskárna se po návratu na obrazovku čte dvakrát** (hned a po 0,5 s), není-li ověřená: Nastavení › Tiskárna vrací nepotvrzené zrychlení až po svém zavření.
- **Zkouška:** věty o vydání a o cizí úloze mají zkušební znění, i v Nastavení › Tiskárna.
- **Vědomě ponecháno:** koncový stav se páruje podle `trzba.id`. Kdyby ho nikdo nezavřel a v témže procesu se obnovila starší záloha, mohla by nová tržba se stejným `id` ukázat starý výsledek. Na výtisk ani evidenci to vliv nemá, o KOPII rozhoduje DB.
- **EIČ** se netiskne ani po obnově zálohy s `uctenka.eic=1`: volbu zrušilo #151.
- **Chybí do dalších PR:** „Vytisknout přes systém…“ (PT4).

### 13.5 Upřesnění při realizaci PT4

(13.4 patří opravě SPP, `fix/tisk-spp`.)

- **Umístění volby (autor 23. 12. 2026):** obrazovka Účtenka nemá nabídku přetečení. „Vytisknout přes systém…“ je proto vždy sekundární tlačítko pod ostatními, s ověřenou tiskárnou i bez ní. Na iOS se nevykreslí (`rememberSystemovyTisk() = null`).
- **Postup:** `vydej(TISK)` → PDF z výsledku (`jeKopie`, `poradi`) → bajty do paměti → `UctenkaUiState.systemovyTisk` → obrazovka je předá `PrintManager.print` → `predano(uspech)`. Vydání se zapíše před předáním a po selhání se nevrací (U23), stejně jako u PDF.
- **PDF:** systém dostane jen bajty přes deskriptor (`AdapterPdfUctenky.onWrite`). Soubor v `cache/uctenky` smaže úklid po 24 h jako u sdílení. Okamžité smazání by potřebovalo novou výjimku z Z12 (`kontrola-sql`), a proto se nedělá. Nouzové vydání tak nesmaže dříve sdílené PDF stejného jména, jen ho přepíše stejným obsahem.
- **Výjimka Z12b (autor 23. 12. 2026):** zápis do deskriptoru tiskové fronty je v `SystemovyTisk.android.kt` jen v přesném tvaru `java.io.FileOutputStream(fd)`, bez importu. Je to užší tvar, než autor schválil (`FileOutputStream(destination.fileDescriptor)` s importem). Výjimka je v hlavičce `kontrola-sql.pl`, v `11` a má samotesty. Pravidla Z12/Z12b se nemění.
- **Předání je synchronní:** od převzetí PDF z ViewModelu po `PrintManager.print` nic nečeká, takže otočení obrazovky úlohu nezdvojí. `bezi` drží od ťuknutí do `predano`. Po úspěšném předání ještě 1,5 s jako po sdílení PDF, aby náhodné ťuknutí nezapsalo další KOPII.
- **`PrintManager` z Activity:** z jiného kontextu systém tisk odmítne. Volba se nenabízí bez Activity, bez `FEATURE_PRINTING` a při zákazu tisku od správce zařízení (`DISALLOW_PRINTING`), aby zbytečně nespotřebovala originál. Když `print` vrátí `null` nebo vyhodí výjimku, je to chyba „Tisk přes systém se nepodařilo otevřít“ (`ChybaVystupu.SYSTEMOVY_TISK`). Vydání už je zapsané a další výtisk bude KOPIE (ukáže „Bude označeno KOPIE“).
- **Údaje prodejce** (při chybějícím IČO) jsou během vydání vypnuté. Jinak by se čekající tiskový dialog otevřel až po návratu.
- **Název úlohy** je název souboru bez přípony (`uctenka[-test]-<číslo>[-kopie-<n>]`). „Uložit jako PDF“ ho nabídne jako název souboru. Do logu nejde.
- **Rozvržení:** PDF má jednu stranu 80 mm a na atributech (papír, orientace) nezávisí. Obsah se zapíše jen při prvním rozvržení. Měřítko na A4 řeší tisková služba.
- **Návod „Půjde vaše tiskárna?“** (kap. 12.2; autor 23. 12. 2026) je v `web/navod.html#tiskarna` a vede na něj odkaz dole v Nastavení › Tiskárna (`URL_NAVODU_TISKARNY`). Do nahrání webu s 0.3.0 otevře jen začátek návodu. Po „nic nepomůže“ ukáže obrazovka větu o „Vytisknout přes systém…“.
- **Zkušební režim:** volba je i ve zkoušce, PDF nese zkušební označení jako při sdílení. Tisková služba ho může poslat po síti. Stejně jako sdílení PDF je to akce obsluhy, ne odesílání aplikací (R22).
- **Vědomě ponecháno:**
  - Když se Activity znovu vytvoří při otevřeném dialogu (tmavý režim, jazyk, velikost písma, rozdělená obrazovka), systém může dialog zavřít. Vydání by pak zůstalo zapsané bez výtisku a další výstup by byl KOPIE (U23). Řešit to přes `configChanges` se nebude. Na emulátoru API 37 dialog přepnutí tmavého režimu přežil (23. 12. 2026).
  - `AdapterPdfUctenky` nemá automatický test. Konstruktory `LayoutResultCallback` a `WriteResultCallback` nejsou v SDK veřejné. Adaptér ověřuje průchod na emulátoru („Uložit jako PDF“) a S5 krok 10.
  - Zápis do deskriptoru běží na hlavním vlákně. PDF účtenky má desítky kB, při pádu spooleru přijde `IOException` → `onWriteFailed`.

## 14. Rozhodnutí (TI) – shrnutí

| # | Rozhodnutí | Stav |
|---|---|---|
| TI1 | Obecný ovladač, jen standardní ESC/POS, bez logiky pro konkrétní model | autor 22. 12. |
| TI2 | Transport jako rozhraní: BLE GATT (Android, iOS) + SPP (jen Android) | autor 22. 12. |
| TI3 | Rastr R-A po pruzích 24 řádků, práh 1 bit, bez kódových stránek; snapshot PDF před refaktorem | doporučeno |
| TI4 | Zápis TISK po připojení a úspěšném `ESC @`, před daty (Z-B′) | Q1 |
| TI5 | Profil v souboru mimo DB, společný pro oba procesy, vlastní formát | Q2 |
| TI6 | BLE blok 20 B, zrychlení na `min(MTU−3, 180)` jen po potvrzeném zkušebním tisku; zápis s odezvou; `HIGH` priorita | Q4 |
| TI7 | Zkušební tisk, měření a průvodce v Nastavení › Tiskárna (oba buildy); Diagnostika zůstává jen v debug buildu | doporučeno |
| TI8 | Zkouška tiskne, označení z modelu; zámek mezi procesy | Q5 |
| TI9 | Tisk ve scope procesu, stav nese zadání, jediný zápis `vydej(TISK)`, bez FGS | doporučeno |
| TI10 | Systémový tisk jako doplněk, `vydej(TISK)` → nové PDF → systém | autor 22. 12.; termín Q8 |
| TI11 | SPP jen ze spárovaných (párování v systému), třídění podle `BluetoothClass` | Q6 |
| TI12 | Z tiskárny se v1 nic nečte (ani `DLE EOT`) | Q7 |
| TI13 | Tisk z Potvrzení přes obrazovku Účtenka | Q3 |
| TI14 | Účtenka se tiskne jen s ověřeným profilem (`overeno=true`) | doporučeno (D10) |
| TI15 | Přeskakování prázdných řádků (`ESC J`) je přepínač, výchozí vypnutý | doporučeno (D5) |
| TI16 | Allowlist manifestu + M8b + M8c | Q9 |
| TI17 | Volitelný rychlý režim „text bez diakritiky“ (ASCII 0x20–0x7E, bez kódové stránky), nabídnutý podle naměřené doby | Q10 |

## 15. Navržené nové znění rozhodnutí (provede řídicí session po schválení)

**`CLAUDE.md`, sekce Rozhodnutí, nahradit řádek „Tisk **BLE + ESC/POS** …“:**

> - Tisk: obecný ovladač ESC/POS pro libovolnou 58/80mm tiskárnu, účtenka **rastrem** (diakritika, bez kódových stránek; pomalé tiskárny volitelně text bez diakritiky); Android **BLE i Bluetooth Classic (SPP)**, iPhone jen BLE (SPP bez MFi neumí); BLE paket výchozí 20 B (větší jen po potvrzeném zkušebním tisku); doplňkově systémový tisk Androidu z PDF (`docs/47`). E-mail v1 = sdílení PDF.

**`docs/13`, nový bod 26** (do úvodu doplnit „Bod 26 přidán 22. 12. 2026 (`47`).“):

> | 26 | **Tisk** | **Obecný ESC/POS rastr; Android BLE + SPP, iOS BLE; systémový tisk jako doplněk** (autor 22. 12. 2026, `47`) | Žádná logika pro konkrétní model; profil tiskárny (šířka, blok, prodleva, režim, příkaz rastru) s autodetekcí, zkušebním tiskem a měřením rychlosti, účtenka jen s ověřeným profilem; rychlý text bez diakritiky jen volbou obsluhy, nikdy kódové stránky. Android 12+: `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` s `neverForLocation`, bez polohy a bez služby v popředí; SPP jen se spárovanými zařízeními. iPhone: jen BLE (SPP vyžaduje MFi). Kable jediná BT závislost. Vydání `TISK` se zapisuje po připojení a prvním úspěšném zápisu, před daty účtenky. |

**`docs/06` kap. 8:**
- ř. 18: „volitelně Bluetooth termotiskárna 58/80 mm (Android BLE nebo klasický Bluetooth, iPhone BLE)“;
- ř. 175: „levné 58/80mm ESC/POS tiskárny; Android přes BLE i klasický Bluetooth (SPP), iPhone jen BLE (SPP bez MFi neumí); doplňkově systémový tisk Androidu“;
- ř. 176: „Textový režim (CP852) jen jako volitelná rychlá varianta“ nahradit textem: „Pomalé tiskárny: volitelně text bez diakritiky (ASCII), nikdy kódové stránky.“

**`docs/08`, omezení iOS bod 1:**
- nahradit textem: „Tisk: iPhone neumí klasický Bluetooth SPP bez MFi, proto na iPhonu jen **BLE** (ESC/POS přes GATT). Android navíc podporuje SPP (`47`).“;
- „Testovací tiskárna musí umět BLE“ nahradit textem: „Referenční tiskárna je dual mode, ověří se obě cesty.“

**`docs/10`:**
- „Čemu se vyhnout“: u modelů „jen Android“ doplnit „na Androidu použitelné přes SPP (`47`), na iPhonu ne“;
- „Důsledky pro kód“: zápis s odezvou má přednost, deny-list DFU/OTA, propustnost se měří;
- tabulka výsledků: přidat sloupec „B/s“.

## 16. Otevřené otázky pro autora

Autor 22. 12. 2026 rozhodl **Q1–Q10 variantou A** (rozhodnutá varianta je u každé otázky označena „**ROZHODNUTO: A**“, ostatní zůstávají pro historii). Oba recenzenti doporučovali u Q1–Q9 variantu A; Q10 přibyla po self-testu.

- **ROZHODNUTO: A. Q1 (TI4) Kdy zapsat vydání „TISK“?**
  - (A) po připojení a prvním úspěšném zápisu do tiskárny, před daty účtenky (Recommended);
  - (B) před připojením jako u PDF;
  - (C) až po odeslání dat.
- **ROZHODNUTO: A. Q2 (TI5) Kde uložit vybranou tiskárnu?**
  - (A) malý soubor mimo DB, společný pro pokladnu i zkoušku (Recommended);
  - (B) `nastaveni` v DB každého prostředí;
  - (C) SharedPreferences.
- **ROZHODNUTO: A. Q3 (TI13) Tisk po prodeji?**
  - (A) v1 přes obrazovku Účtenka: Potvrzení → Účtenka → Vytisknout (Recommended);
  - (B) navíc tlačítko „Vytisknout“ přímo na Potvrzení.
- **ROZHODNUTO: A. Q4 (TI6) Rychlost BLE (20 B trvá u rastrové účtenky asi 30–120 s)?**
  - (A) výchozí 20 B, po zkušebním tisku nabídnout „Zrychlit tisk“ s potvrzením (Recommended);
  - (B) rovnou největší blok podle MTU, při chybě zpět na 20 B;
  - (C) jen ruční nastavení.
- **ROZHODNUTO: A. Q5 (TI8) Smí zkušební režim tisknout?**
  - (A) ano, s označením „ZKUŠEBNÍ VÝTISK“ z modelu a se zámkem proti souběhu s pokladnou (Recommended);
  - (B) ne, ve zkoušce jen displej a PDF.
- **ROZHODNUTO: A. Q6 (TI11) Klasický Bluetooth na Androidu – jak vybrat tiskárnu?**
  - (A) jen ze spárovaných v systému, tříděné podle typu zařízení (Recommended);
  - (B) vlastní hledání a párování v aplikaci.
- **ROZHODNUTO: A. Q7 (TI12) Číst z tiskárny stav papíru (`DLE EOT 4`)?**
  - (A) v1 ne, aplikace z tiskárny nic nečte; případně po S5 (Recommended);
  - (B) best-effort hned v PT2a (jen SPP).
- **ROZHODNUTO: A. Q8 (TI10) Kdy systémový tisk (PT4)?**
  - (A) hned po PT3 (Recommended);
  - (B) až po S5 a prvním provozu;
  - (C) později.
- **ROZHODNUTO: A. Q9 (TI16) Allowlist kontroly manifestu (`tools/ci/kontrola-manifestu.py`)?**
  - (A) povolit `BLUETOOTH_CONNECT` a `BLUETOOTH_SCAN` a zároveň přidat přísné M8b (`neverForLocation` přesně, bez `maxSdkVersion`, všechny tagy) a povinnou M8c (`required=false`) se samotestem (Recommended);
  - (B) povolit jen `BLUETOOTH_CONNECT` a BLE hledat přes Companion Device Manager (méně oprávnění, víc práce, chování podle výrobce);
  - (C) allowlist zatím neměnit a tisk odložit.
- **ROZHODNUTO: A. Q10 (TI17) Pomalé tiskárny: má-li tiskárna strop kolem 1 kB/s (u referenční je podle self-testu možný), tiskne se rastrová účtenka 25–40 s. Co nabídnout?**
  - (A) výchozí rastr; po zkušebním tisku změřit rychlost a při odhadu nad 10 s nabídnout volbu „Rychlý tisk bez diakritiky“ (písmo tiskárny, ASCII, bez kódové stránky, asi 1–2 s) (Recommended);
  - (B) hybrid: řádky bez diakritiky textem, řádky s diakritikou rastrem (zachová diakritiku, asi 2× rychlejší, složitější rozvržení a testy);
  - (C) jen rastr, pomalý tisk přijmout.

## 17. Dopady na další dokumenty (po schválení)

- `00`: řádek `47` aktualizovat na v2.
- `12`: ř. 33/35 (S5), 117, 118 a 123 nahradit odkazem na PT1–PT4. Ve fázi „iOS release“ přidat iOS tisk.
- `34` kap. 9.2 U23: tisk zapisuje po připojení a prvním zápisu (TI4). `VydanaUctenka.jeKopie`.
- `09` S5: kroky z kap. 12.1. Sekce 4 „Tiskárna“ odkáže na Nastavení › Tiskárna.
- `10`: self-test referenční tiskárny (bez adresy a sériového čísla), tabulka výsledků, „Čemu se vyhnout“, důsledky pro kód.
- `42`: kap. 10.7.
- `45`: zkouška tiskne, inicializace Kable, sdílený profil.
- `PRIVACY.md`, `zasady.md`, web: kap. 10.4.
- `CLAUDE.md`, `13`, `06`, `08`: kap. 15.
