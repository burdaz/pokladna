# 27 – Návrh: runtime pojistka prostředí (fail-closed)

**Verze 1, 14. 12. 2026 – NÁVRH** (architekt; čeká na review `oponent` + `bezpecak` a schválení autorem). Zadání: rozhodnutí autora 13. 12. 2026 z PR #23, `12` fáze 2 „Oddělení prostředí“.

**Vazby:** `13` bod 3 (prostředí podle buildu), `16` kap. 7 (R1, R22, vrstvy ochrany), `22` (`NesouladProstredi`, `NesouladRezimu`), `20` kap. 3.5 (Koin `EetOdesilacFactory`, B-2), `21` kap. 6 (bundle ID, `check-bundle-id.sh`), `11` (logování).

**Značení:** **[R]** rozhodnuto jinde, jen se implementuje · **[D]** drobnost, zvolena doporučená varianta · **[P n]** rozhodne autor (kap. 6).

Jen návrh: signatury a pseudokód, žádný produkční kód. **`core` ani `eet` se nemění.**

---

## 1. Kontext a cíl

Prostředí určuje build (`13` bod 3): `debug` = playground, `release` = produkce. Na každé platformě to ale určují **dva nezávislé signály**:

| | typ binárky (za běhu) | identita instalace (kontejner dat, Keychain) |
|---|---|---|
| Android | `ApplicationInfo.FLAG_DEBUGGABLE` | `context.packageName` (s `applicationIdSuffix = ".debug"`) |
| iOS | `Platform.isDebugBinary` (Kotlin framework podle `CONFIGURATION` v `embedAndSignAppleFrameworkForXcode`) | `NSBundle.mainBundle.bundleIdentifier` (`BUNDLE_ID_SUFFIX[config=Debug]`) |

Dnes `shared` čte jen typ binárky (`jeLadiciSestaveni`, dvakrát nezávisle: pro `SestaveniInfo` a pro logování). Když se signály rozejdou, vznikne nebezpečný stav. Nejhorší případ je **ladicí binárka s produkčním ID**, např. iOS Debug s chybným xcconfig nainstalovaný přes App Store build. Takový stav je reálný, protože vývojový podpis stejného týmu má tentýž kontejner i Keychain access group. Ladicí kód (Verbose do Logcatu/OSLogu, diagnostika, playground) pak běží nad produkčními daty a produkčním certifikátem. Opačný případ (release binárka s `.debug` ID) by zase založil produkční evidenci v kontejneru playgroundu.

**Cíl:** jeden zdroj pravdy o prostředí v `shared`. Prostředí vzniká jen tehdy, když oba signály souhlasí: `(debug, cz.ok3nko.pokladna.debug)` → PLAYGROUND, `(release, cz.ok3nko.pokladna)` → PRODUKCE. Cokoli jiného, včetně nejistoty a výjimky, je **Zablokováno**. Pak se nevytvoří DB, trezor, odesílač ani práce na pozadí a zobrazí se jen chybová obrazovka.

## 2. Návrh

### 2.1 Varianty umístění

| | Varianta | Hodnocení |
|---|---|---|
| **A** | **`shared`: čistá rozhodovací funkce v `commonMain` + tenké adaptéry; `startPokladnaDi` rozhodne před logováním a Koinem a podle výsledku spustí plný, nebo minimální graf** | **doporučeno**: jedno místo pro Android i iOS, testovatelné na JVM, platí i pro práci na pozadí (graf bez DB a EET vůbec nevznikne) |
| B | pojistka jen v kořeni UI (`PokladnaApp`), graf plný | fail-open pro WorkManager/BGTask a pro každý vstup mimo UI → zamítnuto |
| C | pojistka v `androidApp` + Swift v `iosApp` | dvojí logika, Swift netestovatelný na JVM → zamítnuto |
| D | prostředí jen z ID (typ binárky ignorovat) | nepozná ladicí binárku s produkčním ID (hlavní riziko) → zamítnuto |
| E | `core` přijímá „token“ prostředí v `OtevreniParametry` | `core` nesmí záviset na `shared`, token by musel mít veřejný konstruktor a nic by nepřinesl; zásah do `core` během PR 5 → zamítnuto |

### 2.2 Typy (`shared/commonMain`, balíček `cz.ok3nko.pokladna.prostredi`)

```kotlin
internal const val ID_PRODUKCE = "cz.ok3nko.pokladna"        // napevno, NE z Gradlu/xcconfig (kap. 2.6)
internal const val ID_LADICI = "cz.ok3nko.pokladna.debug"

/** Surové vstupy; null = nezjištěno. [chybaCteni] = jen simpleName výjimky (bez zprávy, jako `22` Q10 A). */
internal class VstupyPojistky(val ladiciBinarka: Boolean?, val idAplikace: String?, val chybaCteni: String? = null)

enum class DuvodBlokace(val kod: String) {
    CHYBA_CTENI("P1"), TYP_NEZJISTEN("P2"), ID_NEZJISTENO("P3"), CIZI_ID("P4"),
    LADICI_BINARKA_PRODUKCNI_ID("P5"), VYDANI_BINARKA_LADICI_ID("P6"),
}

/** Jediný zdroj EetEnvironment pro DB a odesílač. Ne data class (copy by obešla konstruktor). */
class OvereneProstredi private constructor(val prostredi: EetEnvironment) {
    val jeLadici: Boolean get() = prostredi == EetEnvironment.PLAYGROUND
    /** R22 (fáze 4): debug {PG}; release {PRODUKCE}, ve vývojářském režimu + PG jen JEN_OVERENI. */
    fun povolena(vyvojarskyRezim: Boolean): Set<EetEnvironment>
    internal companion object {
        /** Čistá, nikdy nehází. Jediné místo, kde instance vzniká. */
        fun vyhodnot(v: VstupyPojistky): StavStartu
    }
}

sealed interface StavStartu {
    class Povoleno internal constructor(val overene: OvereneProstredi) : StavStartu
    data class Zablokovano(val duvod: DuvodBlokace) : StavStartu
}

/** Čistý plán startu (testovatelný): stav + úroveň logování. */
internal class PlanStartu(val stav: StavStartu, val ladiciLogovani: Boolean)   // ladici jen u Povoleno && jeLadici
internal fun planStartu(v: VstupyPojistky): PlanStartu
internal fun modulyGrafu(stav: StavStartu, platformni: Module): List<Module>
```

**Vynucení „jediného zdroje“** (tři vrstvy, [P3]):

1. **Typ:** `OvereneProstredi` má privátní konstruktor. V `shared` vznikne jen přes `vyhodnot`, `internal` by uvnitř modulu nestačil.
2. **Graf:** `single<OvereneProstredi>`, `SestaveniInfo` a všechny moduly s DB/EET/trezorem/pozadím (PR 5–7) jsou jen v grafu `Povoleno`. Definice `EetOdesilacFactory` a `OtevreniParametry` berou prostředí výhradně z `get<OvereneProstredi>()`, nikdy z literálu.
3. **CI** `tools/ci/kontrola-prostredi.sh` (+ `--samotest`, vzor `kontrola-sql.sh`): kap. 4.3.

### 2.3 Vstupy na platformách (adaptéry)

| | Android (`androidMain`) | iOS (`iosMain`) |
|---|---|---|
| typ | `(applicationInfo.flags and FLAG_DEBUGGABLE) != 0` | `Platform.isDebugBinary` |
| ID | `applicationContext.packageName` (= applicationId včetně přípony; `namespace` se nepoužívá) | `NSBundle.mainBundle.bundleIdentifier` (nil → null) |
| výjimka | každé čtení zvlášť v `runCatching` → null + `chybaCteni` | totéž |

- Porovnání **přesné** (`==`, citlivé na velikost písmen, bez `trim`, bez prefixu): `….debug.test`, homoglyfy, mezery a `\u0000` jsou `CIZI_ID`.
- Stávající `jeLadiciSestaveni(...)` (dnes veřejné v `Logovani.*.kt`) se přesune do adaptéru a bude `internal`. `inicializujLogovani(…, ladiciBuild)` ztratí výchozí hodnotu, parametr bude povinný. Odstraní se tak druhý zdroj pravdy [D].
- `SestaveniInfo(jeLadici)` zůstává jako příznak pro UI (diagnostika), ale vzniká **jen** v grafu `Povoleno` jako `SestaveniInfo(overene.jeLadici)` [D]. `DomuViewModel`, `PokladnaNavHost` ani `DiagnostikaScreen` se nemění.

**Hrany (vše fail-closed):**

- Android `isDebuggable = true` v release nebo `android:debuggable` v manifestu: produkční ID + debuggable → P5. CI zakáže `isDebuggable` v `androidApp` (kap. 4.3).
- Android debug bez `applicationIdSuffix`: P5. Instrumentační testy `androidApp`: Application běží s cílovým balíčkem `….debug`, takže výsledek je `Povoleno` (PG). Device testy knihovny `shared` mají balíček `cz.ok3nko.pokladna.shared.test` → P4, což je správně.
- iOS: KGP odvozuje typ frameworku z `CONFIGURATION` (Debug/Release) a jiný název konfigurace build zastaví. Hlídá to `check-bundle-id.sh`: právě Debug+Release, bez `KOTLIN_FRAMEWORK_BUILD_TYPE` v projektu. Rozejít se to může přes `xcodebuild KOTLIN_FRAMEWORK_BUILD_TYPE=…` z příkazové řádky, přes proměnnou prostředí nebo přes `-g` ve `freeCompilerArgs` release (dopad na `isDebugBinary` ověří koder). Takový stav CI nevidí, pojistka ano (P5/P6).
- Spuštění z Xcode v konfiguraci Release dá release binárku a produkční ID → `Povoleno(PRODUKCE)`. Konzistentní, jde o produkční aplikaci (B-2 platí dál).
- iOS rozšíření (widget apod., budoucí) mají vlastní `mainBundle` → P4. Rozšíření si pojistku vyřeší samo, až vznikne.
- Testovací binárka na simulátoru: `isDebugBinary = true`, `bundleIdentifier` očekávaně nil → P3 (ověří test, kap. 4.2).

### 2.4 Tok startu

```
startPokladnaDi(app)  /  startPokladnaDi()          // Android Application.onCreate, iOS iOSApp.init – beze změny volání
  1  vstupy  = nactiVstupy(…)                        // nikdy nehází
  2  plan    = planStartu(vstupy)                    // čistá
  3  logovani = inicializujLogovani(…, ladiciBuild = plan.ladiciLogovani)
       Zablokovano: výjimka spolknuta → logovani = null (obrazovka bez sdílení); Povoleno: beze změny proti dnešku
  4  log: Povoleno → I "start: binarka=…, prostredi=…"; Zablokovano → W (kap. 2.5)
  5  spustitPokladnaDi(modulyGrafu(plan.stav, platformni))
       Povoleno:    appModule + platformni + single{overene} + single{SestaveniInfo} + single<StavStartu> (+ PR 5–7)
       Zablokovano: jen single<StavStartu>, Logovani?, Logger, Context (Android) + viewModel ChybaProstredi
  6  StavStartuHolder.nastav(plan.stav)              // AtomicReference, čte platformní kód (MainActivity, PR 7)
```

Logování se inicializuje **až po rozhodnutí**. `InstanceLogovani.ziskej` při druhém volání s jinými parametry hází, úroveň tedy musí být jasná hned napoprvé. Při blokaci se loguje s úrovní release [P1]: jen soubor, od Info, bez Logcatu a OSLogu, protože ladicí výstup do systémového logu nad případně produkčním kontejnerem je přesně to, čemu se má pojistka vyhnout.

**Kořen UI** (`ui/PokladnaApp.kt`): `koinInject<StavStartu>()` → `Povoleno` → `PokladnaNavHost()`, `Zablokovano` → `ChybaProstrediRoute()`. Při blokaci se `PokladnaNavHost` nesloží, takže trasa diagnostiky ani `SpikeEet` (líný objekt) nevzniknou. `DiagnostikaScreen` doporučuji změnit na `internal` [D].

**Android:** `MainActivity` žádá BLE oprávnění jen při `jeStartPovolen()` (holder; null = nespuštěno = false) [P4]. `PokladnaApplication` se nemění (výsledek drží holder).
**iOS:** `iOSApp.swift`, `ContentView.swift` ani `MainViewController.kt` se nemění. CoreBluetooth vzniká líně až při hledání tiskárny.

**Požadavky na PR 5–7 (každý vstupní bod se nejdřív ptá na `StavStartu`):**

- PR 5/6: moduly `PokladnaCore`, `EetOdesilacFactory` a fronty jen v grafu `Povoleno`, prostředí jen z `OvereneProstredi`. B-2 zavřená v release vede na stav „ostrý provoz nepovolen“, **nikdy fallback na PLAYGROUND**.
- PR 7 Android: vypnout výchozí inicializaci WorkManageru přes `androidx.startup` (běží **před** `Application.onCreate`). `Configuration.Provider` v `PokladnaApplication` dává `WorkerFactory` jen při `Povoleno`, jinak továrnu, která vrací `Result.failure()` a nic nevytváří. Totéž platí pro receivery (síť, boot), notifikační akce a sdílení. Žádný `ContentProvider` nesmí sahat na DB.
- PR 7 iOS: `BGTaskScheduler.register` musí proběhnout při každém startu. Při `Zablokovano` handler hned zavolá `setTaskCompleted(false)` a `cancelAllTaskRequests()`, nic neotevírá.

### 2.5 Chování při blokaci

- **Obrazovka** `ChybaProstrediScreen` (Compose, texty v Compose resources, čeština, téma M3, velká tlačítka). Navrhované texty: titulek „Aplikaci nelze bezpečně spustit“; text „Typ sestavení aplikace neodpovídá jejímu označení. Aby se tržby nedostaly do nesprávného prostředí EET, aplikace neotevřela data a nic neodesílá. Data v telefonu zůstala beze změny. Nainstalujte aplikaci z oficiálního zdroje (Google Play, App Store, GitHub Releases), nebo kontaktujte podporu.“; „Kód: PROSTŘEDÍ-P5“; tlačítko „Sdílet log“ [P2]. Bez typu binárky a ID na obrazovce.
- **ViewModel** `ChybaProstrediViewModel(duvod, logovani: Logovani?)`: `uiState(kod, sdileniDostupne, sdileniBezi, chybaSdileni)`, akce `sdilejLog()` přes stávající `Logovani.sdilejLog()`.
- **Nic jiného:** žádná navigace, žádná DB, `ZarizeniTrezor`, `P12Loader`, odesílač, BLE oprávnění ani plánování práce. Data na disku zůstanou nedotčená, takže nápravou je oprava buildu nebo aktualizace.
- **Log (Warn, jeden řádek, tag `Prostredi` jako lokální konstanta v `shared`, přesun do `core` `Tagy` až bude `core` volné [D]):** `pojistka: ZABLOKOVANO kod=P5 binarka=debug|release|? id=<ID>|<nezjisteno>|<neplatne, delka N> chyba=<simpleName>?`. ID se zapíše doslova, jen pokud odpovídá `[A-Za-z0-9._-]{1,100}`. Nejde o osobní údaj a pro podporu je užitečné. Neloguje se zpráva výjimky ani cesty. Hlavička exportu ukáže `typBuildu=release` (úroveň logování), skutečný typ binárky je v řádku.

## 3. Rozhodovací tabulka

Pořadí vyhodnocení: `chybaCteni` → typ null → ID null → ID mimo {produkční, ladicí} → shoda/nesoulad.

| # | `chybaCteni` | `ladiciBinarka` | `idAplikace` | Výsledek |
|---|---|---|---|---|
| 1 | – | `true` | `cz.ok3nko.pokladna.debug` | **Povoleno(PLAYGROUND)**, logy ladicí |
| 2 | – | `false` | `cz.ok3nko.pokladna` | **Povoleno(PRODUKCE)**, logy release |
| 3 | – | `true` | `cz.ok3nko.pokladna` | Zablokovano P5 |
| 4 | – | `false` | `cz.ok3nko.pokladna.debug` | Zablokovano P6 |
| 5 | – | `true`/`false` | jiné (`""`, `….debug.test`, `….shared.test`, velká písmena, mezery, homoglyf, `\u0000`, fork) | Zablokovano P4 |
| 6 | – | `true`/`false` | `null` | Zablokovano P3 |
| 7 | – | `null` | cokoli | Zablokovano P2 |
| 8 | neprázdná | cokoli | cokoli | Zablokovano P1 |

Invariant: `Povoleno` ⇔ řádek 1 nebo 2. V `Povoleno` platí `jeLadici == ladiciBinarka`.

**Vztah k ostatním vrstvám (nic se nepřekrývá ani neodporuje):**

| Vrstva | Co hlídá | Vztah k pojistce |
|---|---|---|
| pojistka (`27`) | správný **kontejner** a typ kódu → které prostředí smí proces vůbec použít | nová vrstva 0, nad `16` kap. 7 |
| `core` `NesouladProstredi`/`NesouladRezimu`, DB pro každé prostředí, triggery | soubor DB patří prostředí a režimu | beze změny; chytá např. ručně přesunutý soubor |
| `ktorEetOdesilacFactory(povolena)` | odesílač jen pro povolená prostředí | `povolena` = `overene.povolena(…)` |
| **B-2** `OVERENI_PODPISU_ODPOVEDI` | produkce až po ověření podpisu odpovědi (fáze 5) | nezávislá; `Povoleno(PRODUKCE)` + zavřená B-2 = DB ano, odesílání ne; pojistka B-2 nenahrazuje a B-2 nenahrazuje pojistku |

## 4. Testy

### 4.1 `commonTest` (běží v `:shared:testAndroidHostTest` i `:shared:iosSimulatorArm64Test`)

- `PojistkaProstrediTest`: kartézský součin `ladici ∈ {true, false, null}` × ID (2 platná + ≥ 12 neplatných z ř. 5) × `chybaCteni ∈ {null, "X"}`. Ověřuje se invariant „Povoleno ⇔ ř. 1/2“, přesný `DuvodBlokace` podle pořadí a `vyhodnot` nikdy nehází.
- `PlanStartuTest`: `ladiciLogovani` je `true` jen u ř. 1, při každé blokaci `false`.
- `GrafStartuTest` (izolovaná `koinApplication`, jako `KoinModulyTest`): v grafu `Zablokovano` vrací `getOrNull` pro `OvereneProstredi`, `SestaveniInfo` a `DomuViewModel` (později i `EetOdesilacFactory`, `PokladnaCore`) null. V grafu `Povoleno` dají `SestaveniInfo.jeLadici` a `povolena(false)` správné hodnoty.
- `ChybaProstrediViewModelTest`: kód, sdílení bez logování (`null`) nedostupné, chyba sdílení jako stav.
- Úprava `KoinModulyTest` (`SestaveniInfo` z `vyhodnot`, ne z konstruktoru) a `KoinVerifyTest` (`androidHostTest`): `verify()` pro oba grafy.

### 4.2 Platformní

- `iosTest` `VstupyPojistkyIosTest`: skutečný adaptér má `ladiciBinarka == true` (testovací binárka je debug), nehází a skutečné vstupy vedou na `Zablokovano` (očekávaně P3, `bundleIdentifier` nil; přesnou hodnotu zapíše koder do `11`).
- Android adaptér je přímé čtení dvou hodnot. Test na JVM by vyžadoval mock `Context`, proto se ověří ručně (kap. 4.4).

### 4.3 CI `tools/ci/kontrola-prostredi.sh` (job `jvm-android`, blokující)

1. `EetEnvironment\.(PRODUKCE|PLAYGROUND|entries|values|valueOf)` a `import …EetEnvironment.<člen>` v `shared/src/*Main`, `androidApp/src` jen ve whitelistu: `prostredi/OvereneProstredi.kt` a `DiagnostikaScreen.kt` (spike, jen `PLAYGROUND`, do fáze 4). V `iosApp/**/*.swift` žádné `EetEnvironment`.
2. `ktorEetOdesilacFactory(`, `OtevreniParametry(`, `PokladnaCore.otevri(` jen v jednom DI souboru (`di/ModulyProstredi.kt`, PR 5–6) a ve whitelistu spiku.
3. Konstanty `ID_PRODUKCE`/`ID_LADICI` = `applicationId` + `applicationIdSuffix` v `androidApp/build.gradle.kts` = `BUNDLE_ID` + `BUNDLE_ID_SUFFIX[config=Debug]` v `Config.xcconfig`.
4. Žádné `isDebuggable` ani `android:debuggable` v `androidApp`.
5. `jeLadiciSestaveni` a `isDebugBinary`/`FLAG_DEBUGGABLE` jen v adaptérech pojistky.

`--samotest` ověří, že každé pravidlo zachytí vzorový prohřešek. Grep je pojistka proti omylu, ne proti úmyslu (kap. 5).

### 4.4 Ručně na zařízení (checklist do `11`, před vydáním do `21`)

- Android: debug APK → Domů + diagnostika. Release APK (lokálně podepsaný) → Domů bez diagnostiky. **Dočasné lokální větve, nikdy merge:** release s `isDebuggable = true` → chybová obrazovka. Pak ověřit, že nebyl dotaz na BLE, že `run-as … ls files no_backup` neukazuje novou DB, že log obsahuje řádek a že sdílení funguje. Debug bez `applicationIdSuffix` → P5.
- iOS: Run (Debug) → Domů. Run se schématem Release → Domů (produkce). `xcodebuild … KOTLIN_FRAMEWORK_BUILD_TYPE=release` v Debug → P6, v kontejneru (Xcode → Download Container) nevznikne DB.

## 5. Model hrozeb

**Řeší:**

- chyby sestavení a konfigurace: změna `applicationIdSuffix`/xcconfig, `isDebuggable`, `KOTLIN_FRAMEWORK_BUILD_TYPE`, `-g` v release, nová konfigurace Xcode, změna chování AGP/KGP po aktualizaci (Renovate);
- instalace ladicího buildu přes produkční aplikaci (iOS, stejný tým), tedy ladicí kód nad produkčními daty a certifikátem;
- omyl v kódu `shared` (i agenta), který by prostředí zadal literálem nebo ho odvodil jinde (typ + CI);
- forky se změněným ID: fail-closed, dokud nezmění konstanty. CI kontrola konzistence je k tomu navede.

**Neřeší (přijaté riziko):** útočníka s root/jailbreakem, repackaging, patch bajtkódu, hooking (Frida), podvržené `ApplicationInfo` na upraveném OS. Kdo ovládá zařízení nebo binárku, obejde libovolnou kontrolu v aplikaci. Za evidenci odpovídá poplatník (`13` bod 21).

**Nová rizika pojistky:**

- falešná blokace u uživatele (DoS): data zůstanou netknutá, kód na obrazovce a v logu, náprava aktualizací. Mitigace je ruční test release před každým vydáním (`21`);
- vstupní body mimo `Application.onCreate` (`androidx.startup`, providery, BGTask), viz požadavky PR 7 v kap. 2.4;
- ID v logu není osobní údaj; sanitizace kap. 2.5.

## 6. Rozhodnutí a otevřené otázky

Bez otázky [D]: varianta A (kap. 2.1), přesné porovnání ID, konstanty napevno, logování až po rozhodnutí, `SestaveniInfo` jen odvozené, `jeLadiciSestaveni` jako `internal`, tag `Prostredi` lokálně, `DiagnostikaScreen` jako `internal`.

| # | Otázka | Varianty (doporučená první) |
|---|---|---|
| **P1** | Logování při blokaci | **A: inicializovat s úrovní release (jen soubor, od Info) + jeden řádek Warn s kódem, typem binárky a sanitizovaným ID** · B: úroveň podle binárky (ladicí → i Logcat/OSLog) · C: při blokaci nelogovat |
| **P2** | Obsah chybové obrazovky | **A: srozumitelný text + kód `PROSTŘEDÍ-Pn` + „Sdílet log“** · B: text + kód, bez sdílení · C: text + kód + technické detaily (typ binárky, ID) |
| **P3** | Vynucení jediného zdroje prostředí | **A: privátní konstruktor + dva grafy Koinu + blokující skript `kontrola-prostredi.sh`** · B: jako A, ale vlastní pravidla detektu (lint zatím neblokuje, nutný modul s pravidly) · C: jen typ + review |
| **P4** | BLE oprávnění v `MainActivity` | **A: při blokaci nežádat, jinak beze změny** · B: přesunout žádost do místa použití (diagnostika/tisk) už teď (tisk je odložen) |

Zdůvodnění doporučených: P1 A, protože ladicí výstup do systémového logu je přesně to, co pojistka zastavuje, a jeden řádek v souboru stačí podpoře. P2 A, protože sdílení logu už existuje a bez něj by podpora neměla podklad. P3 A, protože skript je blokující hned, kdežto detekt zatím ne (`12` „Lint blokující“). P4 A, protože jde o minimální zásah a přesun patří k tisku.

## 7. Dopady na dokumenty (pro dokumentaristu, po schválení)

| Soubor | Změna |
|---|---|
| `docs/12` fáze 2 | podbod „Runtime pojistka“ odškrtne řídicí session s odkazem na `27` a PR; do PR 5–7 doplnit požadavky z kap. 2.4 |
| `docs/00` | řádek `27` v tabulce obsahu |
| `docs/13` bod 3 | věta: prostředí platí jen při shodě typu binárky a ID, jinak se aplikace nespustí (`27`) |
| `docs/16` kap. 7 | vrstva 0 „runtime pojistka startu (`27`)“ před `db_info`; tabulka beze změny |
| `docs/17` (prostředí) | jednořádkový výtah s odkazem na `27` |
| `docs/11` | ruční checklist kap. 4.4, `kontrola-prostredi.sh` v seznamu příkazů, řádek logu při blokaci, hodnota `bundleIdentifier` v testovací binárce |
| `docs/21` kap. 6 a checklist vydání | ruční ověření pojistky na release buildu, souvislost s `check-bundle-id.sh` |
| `docs/20` kap. 3.5 | `povolena` z `OvereneProstredi.povolena(…)` |
| `CLAUDE.md` | případně jedna věta do pravidel prostředí, rozhodne řídicí session |
