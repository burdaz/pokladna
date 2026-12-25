# 27 – Návrh: runtime pojistka prostředí (fail-closed)

**Verze 2, 14. 12. 2026 – SCHVÁLENO autorem 14. 12. 2026; implementováno (větev `feat/pojistka-prostredi`)** (v1 architekt; v2 po review `oponent`, `bezpecak`, `kontrolor-eet`, 2. a poslední kolo; P1–P5 = varianta A, kap. 6). Zadání: rozhodnutí autora 13. 12. 2026 z PR #23, `12` fáze 2 „Oddělení prostředí“.

**Změna 19. 12. 2026 (R22, `45`):** vývojářský režim je zrušený (`povoleneDb()` je bez parametru). V release smí oddělený proces `:zkouska` otevřít PG/`PLNY` bez odesílání. Nové kódy blokace: **P7** = zkušební proces v ladicím sestavení, **P8** = jiný proces. Přepis hotový v T3 (20. 12. 2026): vývojářský režim a jeho scope jsou ve zbytku textu nahrazené zkušebním provozem (`Provoz.ZKUSEBNI`); kde se text liší, platí `45` a kód.

**Změna 25. 12. 2026 (`54` kap. 4, Q1 A):** nový povinný vstup `VstupyPojistky.instalace` (`InstalaceIos`) a kódy blokace **P9–P12**. PRODUKCE na iPhonu se povolí jen v instalaci z TestFlightu nebo App Storu; simulátor (P9), Mac (P10), instalace z Xcode (P11) i nezjištěný stav (P12) se zablokují. Android a ladicí sestavení beze změny. Tím je nahrazené rozhodnutí P5 A (kap. 6).

**Vazby:** `13` bod 3, `16` kap. 7 (R1, R22, vrstvy ochrany), `22` (`NesouladProstredi`, `NesouladRezimu`), `20` kap. 3.5 (Koin `EetOdesilacFactory`, B-2), `21` kap. 6 (bundle ID, `check-bundle-id.sh`), `11` (logování), `17` kap. 6.

**Značení:** **[R]** rozhodnuto jinde · **[D]** drobnost, zvolena doporučená varianta · **[P n]** rozhodne autor (kap. 6) · **[rev]** nález review (`op` oponent, `bz` bezpecak, `ke` kontrolor-eet).

Jen návrh: signatury a pseudokód, žádný produkční kód. **`core` ani `eet` se nemění** (`RezimDb`, `InstanceLogovani.aktualni` a `Logovani.zaznamenejProstredi` se jen používají).

### Změny v1 → v2

| Oblast | v2 | Nález |
|---|---|---|
| R22 | `povolena(): Set<EetEnvironment>` nahrazeno dvojicemi `PovolenaDb(prostredi, rezim)`; PG v release jen ve zkušebním procesu (`Provoz.ZKUSEBNI`, PG/`PLNY` bez odesílání; původní vývojářský režim `JEN_OVERENI` zrušen, `45`) | op 1, ke 3 |
| Chybová obrazovka | neodinstalovávat, aktualizovat, lhůta běží; žádné obejití; falešná blokace v produkci jako riziko s mitigací | bz K1, ke 1+2 |
| iOS typ binárky | KGP bere typ nejdřív z `CONFIGURATION`, `KOTLIN_FRAMEWORK_BUILD_TYPE` (KFBT) jen jako záloha; skutečné cesty `kotlin.envOverride.CONFIGURATION` a `-g`; oprava komentáře `check-bundle-id.sh` | op 2 |
| Kontrola artefaktu | `aapt2 dump badging` debug/release APK v CI; iOS release test binárka (pokud levně) | bz D1 |
| CI skript | hlídá místa, kde prostředí **vzniká**, ne literály; aliasy, `androidApp/src/**`, exit 2; jen pojistka proti omylu | op 5, 7, 12; bz D2, D6 |
| Logování | `Logovani` jen v grafu, když existuje; bez logování ztlumený Kermit; `inicializujLogovani` internal; skutečný typ binárky v hlavičce | op 4, 9; bz d1 |
| Start | `provedStart` v `commonMain`, platformy jen adaptér; testy pořadí a výjimek | op 6; bz d2 |
| `SestaveniInfo` | konstruktor `SestaveniInfo(overene)` | op 8 |
| Holder | zrušen, `MainActivity` čte stav z Koinu | op 10 |
| PR 7 | `WorkerFactory` nikdy `null`, přeplánování, entitlements, `.p12` | op 3; bz D4, D5; ke 4 |
| Otázky | P2 upravena, nová P5 (iOS Release z Xcode) | bz D3 |

---

## 1. Kontext a cíl

Prostředí určuje build (`13` bod 3). Na každé platformě ho ale tvoří **dva nezávislé signály**:

| | typ binárky (za běhu) | identita instalace (kontejner, Keychain) |
|---|---|---|
| Android | `ApplicationInfo.FLAG_DEBUGGABLE` | `context.packageName` (s `applicationIdSuffix = ".debug"`) |
| iOS | `Platform.isDebugBinary` | `NSBundle.mainBundle.bundleIdentifier` (`BUNDLE_ID_SUFFIX[config=Debug]`) |

Dnes `shared` čte jen typ binárky, a to dvakrát nezávisle (`SestaveniInfo` a logování). Nejhorší případ rozpojení je **ladicí binárka s produkčním ID**. Na iOS ho stačí vyvolat vývojovým buildem stejného týmu přes produkční instalaci: build dostane tentýž kontejner i Keychain. Ladicí kód (Verbose do Logcatu/OSLogu, diagnostika, playground) by pak běžel nad produkčními daty a certifikátem. Opačný případ (release binárka s `.debug` ID) by založil produkční evidenci v kontejneru playgroundu.

**Cíl:** v `shared` jeden zdroj pravdy o prostředí. Prostředí vzniká jen při shodě obou signálů: `(debug, cz.ok3nko.pokladna.debug)` → PLAYGROUND, `(release, cz.ok3nko.pokladna)` → PRODUKCE. Cokoli jiného, včetně nejistoty a výjimky, je **Zablokováno**: nevznikne DB, trezor, odesílač ani práce na pozadí, zobrazí se jen chybová obrazovka.

## 2. Návrh

### 2.1 Varianty umístění

| | Varianta | Hodnocení |
|---|---|---|
| **A** | **`shared`: čistá rozhodovací funkce + `provedStart` v `commonMain`, tenké platformní adaptéry; podle výsledku plný, nebo minimální graf Koinu** | **doporučeno**: jedno místo pro obě platformy, testy na JVM, platí i pro práci na pozadí |
| B | pojistka jen v kořeni UI, graf plný | fail-open pro WorkManager/BGTask → zamítnuto |
| C | pojistka v `androidApp` + Swift | dvojí logika, Swift netestovatelný → zamítnuto |
| D | prostředí jen z ID | nepozná ladicí binárku s produkčním ID → zamítnuto |
| E | „token“ prostředí v `core` `OtevreniParametry` | `core` nesmí záviset na `shared`, token by byl veřejný; zásah do `core` během PR 5 → zamítnuto |

### 2.2 Typy (`shared/commonMain`, balíček `cz.ok3nko.pokladna.prostredi`)

```kotlin
internal const val ID_PRODUKCE = "cz.ok3nko.pokladna"        // napevno, NE z Gradlu/xcconfig (jinak by chybu buildu převzala)
internal const val ID_LADICI = "cz.ok3nko.pokladna.debug"

// Od v2 přibyly povinné vstupy `druhProcesu` (`45`) a `instalace` (`54`) a důvody P7–P12; platí kód.
/** Surové vstupy; null = nezjištěno. [chybaCteni] = jen simpleName výjimky (bez zprávy, jako `22` Q10 A). */
internal class VstupyPojistky(val ladiciBinarka: Boolean?, val idAplikace: String?, val chybaCteni: String? = null)

enum class DuvodBlokace(val kod: String) {
    CHYBA_CTENI("P1"), TYP_NEZJISTEN("P2"), ID_NEZJISTENO("P3"), CIZI_ID("P4"),
    LADICI_BINARKA_PRODUKCNI_ID("P5"), VYDANI_BINARKA_LADICI_ID("P6"),
}

/** Povolená dvojice prostředí + režim DB (R22). RezimDb je z `core` (jen použití). */
data class PovolenaDb(val prostredi: EetEnvironment, val rezim: RezimDb)

/** Jediný zdroj prostředí pro DB a odesílač. Ne data class (copy by obešla konstruktor). */
class OvereneProstredi private constructor(val prostredi: EetEnvironment) {
    val jeLadici: Boolean get() = prostredi == EetEnvironment.PLAYGROUND
    /**
     * VYVOJ (debug) a ZKUSEBNI (druhý proces release): {PG/PLNY};
     * OSTRY (hlavní proces release): {PRODUKCE/PLNY} – nikdy PRODUKCE v debug (`45`).
     */
    fun povoleneDb(): Set<PovolenaDb>
    internal companion object {
        fun vyhodnot(v: VstupyPojistky): StavStartu       // čistá, nikdy nehází, jediné místo vzniku instance
    }
}

sealed interface StavStartu {
    class Povoleno internal constructor(val overene: OvereneProstredi, val typBinarky: String) : StavStartu
    data class Zablokovano(val duvod: DuvodBlokace, val typBinarky: String) : StavStartu   // "debug" | "release" | "?"
}

/** Příznak pro UI; vzniká jen z ověřeného prostředí. */
class SestaveniInfo(overene: OvereneProstredi) { val jeLadici: Boolean = overene.jeLadici }
```

**Z `povoleneDb` se staví vše ostatní:**

- `OtevreniParametry(prostredi, rezim, …)` pro každou dvojici;
- množina pro `ktorEetOdesilacFactory(povoleneDb.map { it.prostredi }.toSet())`. Zkušební proces má vlastní graf bez odesílače (`45` kap. 3.2); PG v release nikdy není v grafu hlavního procesu.

**Vynucení jediného zdroje** [P3]:

1. **Typ:** privátní konstruktor `OvereneProstredi` a povinný argument `SestaveniInfo(overene)`. V praxi chrání asi jako `internal`: obejde ho reflexe i úprava souboru. Je to vodítko pro autora kódu, ne hranice.
2. **Graf:** `OvereneProstredi`, `SestaveniInfo` a moduly DB/EET/trezoru/pozadí (PR 5–7) existují jen v grafu `Povoleno` a prostředí berou výhradně z `get<OvereneProstredi>()`.
3. **CI** `tools/ci/kontrola-prostredi.sh` hlídá místa, kde prostředí vzniká (kap. 4.3). Kontrola artefaktu hlídá výsledný build (kap. 4.4).

### 2.3 Vstupy na platformách (adaptéry)

| | Android (`androidMain`) | iOS (`iosMain`) |
|---|---|---|
| typ | `(applicationInfo.flags and FLAG_DEBUGGABLE) != 0` | `Platform.isDebugBinary` |
| ID | `applicationContext.packageName` (applicationId s příponou; `namespace` se nepoužívá) | `NSBundle.mainBundle.bundleIdentifier` (nil → null) |
| výjimka | každé čtení zvlášť v `runCatching` → null + `chybaCteni` | totéž (u instalace `NEZJISTENO`, ne `chybaCteni`) |
| instalace (`54` kap. 4.1) | vždy `NEPOUZIVA_SE` | `prostredi/InstalaceIos.kt`, v tomto pořadí: simulátor (určený při kompilaci) → `isiOSAppOnMac` → existence `embedded.mobileprovision` v balíku (`VYVOJOVA`, chybí = `OBCHOD`) → jinak `NEZJISTENO`; soubor se nečte |

- Porovnání **přesné** (`==`, citlivé na velikost písmen, bez `trim`, bez prefixu).
- `jeLadiciSestaveni(...)` (dnes veřejné v `Logovani.*.kt`) se přesune do adaptéru jako `internal`. Odpadne tím druhý zdroj pravdy [D].

**Hrany, vše fail-closed:**

- **Android:**
  - release s `isDebuggable = true` nebo `android:debuggable` → P5;
  - debug bez `applicationIdSuffix` → P5;
  - instrumentační testy `androidApp` běží s cílovým balíčkem `….debug` → `Povoleno` (PG);
  - device testy knihovny `shared` (`….shared.test`) → P4.

  Primární kontrolou je artefakt (kap. 4.4), grep je jen levná první vrstva.
- **iOS – jak KGP volí typ frameworku** (`embedAndSignAppleFrameworkForXcode`, ověřeno oponentem na KGP 2.4.21):
  - typ se bere **nejdřív z `CONFIGURATION`** (`Debug`/`Release`);
  - `KOTLIN_FRAMEWORK_BUILD_TYPE` se použije, jen když `CONFIGURATION` není ani jedno; jiný název konfigurace bez KFBT build zastaví;
  - **skutečné cesty k rozpojení:**
    - Gradle property `kotlin.envOverride.CONFIGURATION` (přepíše vstup z Xcode);
    - `-g` ve `freeCompilerArgs` release frameworku (zda nastaví `isDebugBinary`, ověří koder);
  - obojí zakáže CI (kap. 4.3) a za běhu to chytí pojistka (P5/P6);
  - komentář `tools/release/check-bundle-id.sh:6` („KFBT by přebilo typ binárky“) je nepřesný a opraví se v rámci tohoto PR. Kontrola KFBT v projektu zůstává jako neškodná.
- **iOS – další případy:**
  - Run v konfiguraci Release z Xcode dá release binárku s produkčním ID → od 25. 12. 2026 `Zablokovano` P11 (telefon), P9 (simulátor) nebo P10 (Mac), `54` kap. 4;
  - rozšíření (budoucí) mají vlastní `mainBundle` → P4;
  - testovací binárka na simulátoru → `Zablokovano` (kap. 4.2).

### 2.4 Tok startu

Sekvence je v `commonMain`, platformní `startPokladnaDi` jen sestaví vstupy a lambdy [rev op 6]:

```kotlin
internal fun provedStart(
    vstupy: VstupyPojistky,
    initLogu: (ladiciBuild: Boolean, typBinarky: String) -> Logovani,   // platformní inicializujLogovani (internal)
    platformniModul: (StavStartu, Logovani?) -> Module,                // Context (Android), Logovani/Logger jen když != null
    spustKoin: (List<Module>) -> Unit = ::spustitPokladnaDi,
): StavStartu
```

```
1  stav = OvereneProstredi.vyhodnot(vstupy)                     // čistá
2  ladici = stav is Povoleno && stav.overene.jeLadici
3  logovani = initLogu(ladici, stav.typBinarky)
     Povoleno:    výjimka propadne (programová chyba; Koin ještě neběží → nic nevzniklo)
     Zablokovano: výjimka spolknuta → logovani = null, Logger.setLogWriters(emptyList()), setMinSeverity(Assert)
4  Povoleno:    logovani.zaznamenejProstredi(overene.prostredi); I "start: binarka=…"
   Zablokovano: W (kap. 2.5)
5  spustKoin(modulyGrafu(stav) + platformniModul(stav, logovani))
     Povoleno:    appModule + single{overene} + single{SestaveniInfo(overene)} + single<StavStartu> (+ PR 5–7)
     Zablokovano: single<StavStartu> + viewModel{ChybaProstrediViewModel(duvod, getOrNull<Logovani>())}
                  – `modulyGrafu` je `when` bez jiné větve; Zablokovano NIKDY nesloží plný graf
```

- **Logování:**
  - `inicializujLogovani` bude `internal` a volá ho jen start;
  - ostatní vstupní body (worker, BGTask) použijí `logovaniProcesu(): Logovani?` nad existujícím `InstanceLogovani.aktualni`;
  - `Logovani` se registruje do grafu jen tehdy, když existuje (žádný nullable `single`);
  - `typBuildu` v hlavičce exportu = skutečný typ binárky (`debug`/`release`/`?`), ne úroveň logování.
- **Kořen UI** (`ui/PokladnaApp.kt`): `koinInject<StavStartu>()`; `Povoleno` → `PokladnaNavHost()`, `Zablokovano` → `ChybaProstrediRoute()`. Při blokaci nevznikne trasa diagnostiky ani `SpikeEet`. `DiagnostikaScreen` bude `internal` [D].
- **Android:** `MainActivity` žádá BLE jen při `jeStartPovolen()` [P4]. Funkce je v `shared/androidMain`: `getKoinOrNull()?.getOrNull<StavStartu>() is Povoleno`, při null = nežádat. Žádný druhý holder.
- **iOS:** `iOSApp.swift`, `ContentView.swift` a `MainViewController.kt` beze změny.

**Požadavky na PR 5–7** (každý vstupní bod se nejdřív ptá na `StavStartu`):

- **PR 5/6:**
  - DB, odesílač a fronta jen z `povoleneDb` v grafu `Povoleno`;
  - B-2 zavřená v release → stav „ostrý provoz nepovolen“, **nikdy fallback na PLAYGROUND**.
- **PR 7 Android:**
  - vypnout výchozí inicializaci WorkManageru (`androidx.startup` běží před `Application.onCreate`), `Configuration.Provider` v `PokladnaApplication`;
  - při blokaci `WorkerFactory.createWorker` **nikdy nevrací `null`**, protože WorkManager by pak použil reflexní výchozí továrnu, což je obejití. Vrací no-op worker s `Result.failure()`, včetně testu;
  - totéž platí pro receivery, notifikační akce a sdílení; žádný `ContentProvider` na DB;
  - zakázat `sharedUserId`.
- **PR 7 obecně:**
  - **DB je pravda o frontě:** každý start `Povoleno` znovu naplánuje doslání (unique work `KEEP`, iOS `BGTaskScheduler.submit`);
  - worker ani BGTask kvůli blokaci nikdy nemění stav tržby.
- **PR 7 iOS:**
  - `BGTaskScheduler.register` při každém startu; při blokaci handler hned `setTaskCompleted(false)` a `cancelAllTaskRequests()`;
  - Debug a Release nesmí sdílet `keychain-access-groups` ani App Group; kontrolu entitlements v `check-bundle-id.sh` doplnit s PR 7, zde jen požadavek.
- **PR 4:** import `.p12` ověří, že vydavatel certifikátu odpovídá `overene.prostredi` (N-4).

### 2.5 Chování při blokaci

- **Obrazovka** `ChybaProstrediScreen` (Compose, texty v Compose resources, čeština, téma M3) [P2]. Navrhované texty:
  - titulek: „Aplikace je zablokovaná – evidence tržeb stojí“;
  - text: „Tato instalace je chybně sestavená: typ sestavení neodpovídá označení aplikace. Aby se tržby nedostaly do nesprávného prostředí EET, aplikace teď nic neodesílá a nové tržby v ní evidovat nelze.“;
  - body:
    - „Aplikaci **neodinstalovávejte** a nemažte její data. Neodeslané tržby jsou v ní uložené a odešlou se po aktualizaci.“
    - „Aktualizujte aplikaci z obchodu (Google Play, App Store), nebo kontaktujte podporu a pošlete jí log.“
    - „Neodeslané tržby se teď neodesílají a zákonná lhůta pro jejich doslání běží. Řešte to hned.“
  - „Kód: PROSTŘEDÍ-P5“ a tlačítko „Sdílet log“ (jen když existuje logování).
- **Záměrně bez tlačítka k obejití** (pokračovat, přepnout prostředí, smazat data). Bez typu binárky a ID na obrazovce.
- **ViewModel** `ChybaProstrediViewModel(duvod, logovani: Logovani?)`: `uiState(duvod, sdileniDostupne, sdileniBezi, chybaSdileni)`, akce `sdilejLog()`.
- **Nic jiného:** žádná navigace, DB, `ZarizeniTrezor`, `P12Loader`, odesílač, BLE oprávnění ani plánování. **Evidence a DB zůstanou beze změny.** Zapisuje se jen log.
- **Log** (Warn, jeden řádek, tag `Prostredi` jako lokální konstanta v `shared` [D]): `pojistka: ZABLOKOVANO kod=P5 binarka=debug|release|? id=<ID>|[nezjisteno]|[neplatne, delka N] chyba=<simpleName>? instalace=<InstalaceIos>` (instalace od 25. 12. 2026, i v řádku `start:`). ID se zapíše doslova, jen pokud odpovídá `[A-Za-z0-9._-]{1,100}`. Žádné zprávy výjimek ani cesty.

## 3. Rozhodovací tabulka

Pořadí vyhodnocení: `chybaCteni` → typ null → ID null → ID mimo {produkční, ladicí} → shoda/nesoulad.

| # | `chybaCteni` | `ladiciBinarka` | `idAplikace` | Výsledek |
|---|---|---|---|---|
| 1 | – | `true` | `cz.ok3nko.pokladna.debug` | **Povoleno(PLAYGROUND)**, logy ladicí |
| 2 | – | `false` | `cz.ok3nko.pokladna` | **Povoleno(PRODUKCE)**, logy release; na iPhonu jen z obchodu (tabulka instalace níže) |
| 3 | – | `true` | `cz.ok3nko.pokladna` | Zablokovano P5 |
| 4 | – | `false` | `cz.ok3nko.pokladna.debug` | Zablokovano P6 |
| 5 | – | `true`/`false` | jiné (`""`, `….debug.test`, `….shared.test`, velká písmena, mezery, homoglyf, `\u0000`, fork) | Zablokovano P4 |
| 6 | – | `true`/`false` | `null` | Zablokovano P3 |
| 7 | – | `null` | cokoli | Zablokovano P2 |
| 8 | `!= null` (i prázdná `""`) | cokoli | cokoli | Zablokovano P1 |

Invariant: `Povoleno` ⇔ ř. 1 nebo 2; na ř. 2 navíc musí projít instalace.

**Instalace na iPhonu** (`54` kap. 4.3) se vyhodnotí až po P1–P8 a jen na ř. 2:

| `InstalaceIos` | Výsledek |
|---|---|
| `OBCHOD` (TestFlight, App Store) | beze změny, `Povoleno(PRODUKCE)` |
| `NEPOUZIVA_SE` (jen Android, hlídá CI) | beze změny, `Povoleno(PRODUKCE)` |
| `SIMULATOR` | Zablokovano P9 |
| `MAC` | Zablokovano P10 |
| `VYVOJOVA` (z Xcode) | Zablokovano P11 |
| `NEZJISTENO` | Zablokovano P12 |

Obrazovka blokace má pro P9–P12 vlastní text (`54` kap. 4.3) místo textu o chybném sestavení a bez bodu o aktualizaci z obchodu.

**`povoleneDb`:**

| Stav | `vyvojarskyRezim = false` | `true` |
|---|---|---|
| ř. 1 (debug) | {PG/PLNY} | {PG/PLNY} |
| ř. 2 (release) | {PRODUKCE/PLNY} | {PRODUKCE/PLNY, PG/JEN_OVERENI} |

**Vztah k ostatním vrstvám:**

| Vrstva | Hlídá | Vztah |
|---|---|---|
| pojistka (`27`) | správný kontejner a typ kódu → která prostředí a režimy proces smí použít | vrstva 0 nad `16` kap. 7 |
| `core` `NesouladProstredi`/`NesouladRezimu`, DB pro každé prostředí | soubor DB patří prostředí a režimu | beze změny, nezávislá |
| `ktorEetOdesilacFactory(povolena)` | odesílač jen pro povolená prostředí | množina z `povoleneDb` |
| **B-2** | produkce až po ověření podpisu odpovědi | nezávislá: `Povoleno(PRODUKCE)` + zavřená B-2 = DB ano, odesílání ne; žádná z vrstev nenahrazuje druhou |

## 4. Testy

### 4.1 `commonTest` (`:shared:testAndroidHostTest` i `:shared:iosSimulatorArm64Test`)

- `PojistkaProstrediTest`:
  - kartézský součin `ladici ∈ {true, false, null}` × ID (2 platná + ≥ 12 neplatných) × `chybaCteni ∈ {null, "X"}`;
  - invariant, přesný důvod podle pořadí, `vyhodnot` nehází;
  - `povoleneDb` podle tabulky, zejména **release: OSTRY → PRODUKCE, ZKUSEBNI → PG/`PLNY`** a debug nikdy PRODUKCE.
- `ProvedStartTest` (fake `initLogu`, `platformniModul`, `spustKoin`):
  - pořadí: vyhodnocení → log → Koin;
  - `ladiciBuild` je `true` jen u ř. 1;
  - výjimka `initLogu` v `Povoleno` propadne a `spustKoin` se nezavolá;
  - v `Zablokovano` se výjimka spolkne a Kermit se ztlumí;
  - pro **každý** `DuvodBlokace` vede minimální graf na `getOrNull` = null pro `OvereneProstredi`, `SestaveniInfo` a `DomuViewModel` (později i `EetOdesilacFactory`, `PokladnaCore`).
- `ChybaProstrediViewModelTest`: kód, sdílení bez logování nedostupné, chyba sdílení jako stav.
- Úpravy: `KoinModulyTest` (`SestaveniInfo` z `vyhodnot`), `KoinVerifyTest` (`androidHostTest`) `verify()` pro oba grafy.

### 4.2 Platformní

- `iosTest` `InstalaceIosTest`: skutečný adaptér na simulátoru hlásí `SIMULATOR` (release vstupy → P9), pořadí simulátor → Mac → profil, výjimka → `NEZJISTENO`, profil nad dočasnou složkou. Kartézský součin v `PojistkaProstrediTest` zahrnuje i `InstalaceIos`.
- `iosTest` `VstupyPojistkyIosTest` tvrdí jen dvě věci: skutečný adaptér má `ladiciBinarka == true` a výsledek je `Zablokovano` (P3 nebo P4). Skutečné `bundleIdentifier` zapíše koder do `11`.
- Android adaptér se ověří ručně (kap. 4.5) a artefaktem (kap. 4.4).

### 4.3 CI `tools/ci/kontrola-prostredi.sh` (+ `--samotest`, job `jvm-android`)

Shell podle `kontrola-sql.sh`: `set -euo pipefail`, `git grep`, bez `eval`, prázdný rozsah nebo nečitelné konstanty → **exit 2**. Rozsah P1–P5: celé `shared/src/**/*.kt`, `androidApp/src/**/*.kt` (i `src/debug`, `src/release`), `iosApp/**/*.swift`; testové zdroje (`src/*Test`, `src/test`) vyňaté. Povolené soubory se zapisují **přesnou celou cestou**. Komentáře se nevynechávají (zákaz platí i pro ně).

1. **P1 vznik prostředí:** `vyhodnot(`, `VstupyPojistky(`, `provedStart(` (i odkaz `::`) jen v `prostredi/OvereneProstredi.kt`, `prostredi/Start.kt`, v adaptérech `prostredi/VstupyPojistky.{android,ios}.kt` a v `di/PokladnaDi.{android,ios}.kt`.
2. **P2:** `SestaveniInfo(` (i `::`) jen v `prostredi/Start.kt` (`modulyGrafu`) a v souboru třídy.
3. **P3 množiny, odesílač, DB, Koin:**
   - `setOf/listOf/arrayOf(EetEnvironment.` (i `mutable…`, `hashSetOf` …), `buildSet`/`buildList` s `EetEnvironment.` na témže řádku, `EetEnvironment.entries/values`, `ktorEetOdesilacFactory(`, `OtevreniParametry(` jen v `di/ModulyProstredi.kt` (PR 5–6); výjimka `DiagnostikaScreen.kt`, a to jen přesně `ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND))` a bez `PRODUKCE`;
   - `PovolenaDb(` jen v `prostredi/OvereneProstredi.kt` (R22: povolení DB vytvoří jedině pojistka);
   - `startKoin(`/`startKoin {` a `spustitPokladnaDi(` (i `::`) jen v `di/PokladnaDi.kt` a `prostredi/Start.kt`.
4. **P4 aliasy a hvězdičky:** `import …EetEnvironment as`, `…EetEnvironment.*`, `…EetEnvironment.<člen>`, `import …ktorEetOdesilacFactory as`, alias `OvereneProstredi`/`SestaveniInfo`/`PovolenaDb` (import `as`, `typealias`) → chyba všude. Swift nesmí obsahovat `EetEnvironment` vůbec.
5. **P5:** `isDebugBinary`, `FLAG_DEBUGGABLE`, `jeLadiciSestaveni`, `BuildConfig.DEBUG` jen v adaptérech `VstupyPojistky.{android,ios}.kt`.
6. **P6 build a přepis vstupu:**
   - `envOverride` (Gradle property `kotlin.env…Override`) nikde v `**/*.kts`, `**/gradle.properties`, `iosApp/**`, `.github/workflows/**` a `tools/**/*.sh` (mimo samotný skript);
   - v `**/*.kts` a manifestech žádné `"-g"` ani `debuggable`/`isDebuggable`; v `**/gradle.properties` navíc ani volné `-g`.
7. **P7 shoda ID:** `ID_PRODUKCE`/`ID_LADICI` (`OvereneProstredi.kt`) = `applicationId` + `applicationIdSuffix` v `androidApp/build.gradle.kts` = `release_id` (a `.debug`) v `check-bundle-id.sh`. Ten už ověřuje vyhodnocené iOS ID.

- **P9 instalace na iPhonu** (`54` kap. 4.1, stejný rozsah jako P1–P5; alias a import členů `InstalaceIos` hlídá P4): zjišťování (profil, Mac, simulátor) jen v `prostredi/InstalaceIos.kt`, iOS adaptéru a v dvou souborech s hodnotou simulátoru při kompilaci (`iosSimulatorArm64Main`, `iosArm64Main`); hodnoty `InstalaceIos` jen v pojistce a adaptérech; `NEPOUZIVA_SE` jen v `OvereneProstredi.kt` a v Android adaptéru. (Číslo P8 ve skriptu hlídá vývojové náhrady, `32` kap. 8a.2.)

Literály `EetEnvironment.PRODUKCE`/`PLAYGROUND` v porovnáních (UI, B-2, pruh TEST) jsou legitimní a nehlídají se. `--samotest` ověří pravidla na dočasném git repu.

### 4.4 Kontrola artefaktu

- **Android** (CI už sestavuje debug i release APK, `ci.yml`): `tools/release/check-apk-prostredi.sh` volá `aapt2 dump badging` (`--samotest` nad falešným aapt2).
  - release: `package: name='cz.ok3nko.pokladna'`, **bez** `application-debuggable`;
  - debug: `name='cz.ok3nko.pokladna.debug'` a `application-debuggable`;
  - stejnou kontrolu spustit na podepsaném artefaktu před nahráním (`21` checklist; u AAB `bundletool dump manifest`, ověří koder).
- **iOS:** release testovací binárka pro simulátor (`binaries.test(…, RELEASE)` + spouštěcí úloha) s testem `Platform.isDebugBinary == false`. Koder ověří režii. Pokud není malá, zůstane **otevřenou položkou** a nahradí ji ruční ověření TestFlight buildu (kap. 4.5). Omezení: test ověří volby testovací binárky, ne `freeCompilerArgs` frameworku. Ty hlídá pravidlo 6.
- CI čte cesty APK z `output-metadata.json` (přepínače `--release-metadata <soubor>` a `--debug-metadata <soubor>`, lze oba), ne z napevno zadaného názvu; APK = `elements[].outputFile` ve stejném adresáři. Prázdný nebo neplatný seznam výstupů, chybějící APK nebo jiná varianta než očekávaná = exit 2.
- **Zjištění z implementace (iOS):** testovací binárka (debug) má `isDebugBinary=true` a `bundleIdentifier=null` (v testovacím `.kexe` není ID aplikace) → vyhodnocení **P3** (`Zablokovano`). Release testovací binárka hlásí `isDebugBinary=false`, s `-g` `true`.

**OTEVŘENÉ POLOŽKY** (stav po implementaci):

- **(a) iOS release testovací binárka v CI není zařazena.** Lokálně ověřeno: release testovací binárka hlásí `isDebugBinary=false`, s `-g` `true`. Režie ~95–107 s na běh; do CI zatím nepřidána, náhradou je ruční ověření TestFlight buildu (kap. 4.5) a pravidlo 6.
- **(b) AAB (`bundletool dump manifest`) skript nepodporuje.** `check-apk-prostredi.sh` umí jen APK; kontrola AAB před nahráním do obchodu zůstává otevřená. **Od PR 7c** kontroluje manifest AAB (přes universal APK podepsané jen ladicím keystore) `tools/ci/kontrola-manifestu.sh --aab`: universal APK se kontroluje jako release (M1 hlídá i `debuggable`, kontrola `package` = `cz.ok3nko.pokladna`, M2–M9; M10 je zdrojový grep, `32` kap. 6.2). Samotný soubor AAB (jeho `bundletool dump manifest`) se kontroluje jen zběžně (zálohové atributy), ne přes `check-apk-prostredi.sh`.
- **(c) Doplněno 25. 12. 2026:** `tools/release/build-release.sh` volá nad podepsaným APK `check-apk-prostredi.sh`, `check-apk-vyvoj.sh` a `kontrola-manifestu.sh` a nad AAB `kontrola-manifestu.sh --aab` (vyžaduje `bundletool`); selhání ukončí skript před zkopírováním výstupů. Skript spouští jen autor.

### 4.5 Ručně (checklist do `11`, před vydáním do `21`)

Release se ručně testuje **jen na zařízení bez produkčního onboardingu a jen dokud platí B-2**.

- **Android:**
  - debug APK → Domů s diagnostikou; release APK → Domů bez diagnostiky;
  - **P5:** dočasná lokální větev (nikdy merge) s release `isDebuggable = true` → chybová obrazovka. Ověřit, že nepřišel dotaz na BLE, že `run-as … ls files no_backup` neukazuje novou DB, že log obsahuje řádek a že sdílení funguje;
  - **P6:** dočasně natvrdo přepsaný vstup adaptéru (`ladiciBinarka = false` v debug).
- **iOS:**
  - Run (Debug) → Domů; Run se schématem Release → blokace P11 na iPhonu, P9 na simulátoru, bez DB;
  - **P5:** dočasná větev s `-g` ve `freeCompilerArgs` release frameworku a Run v Release (zároveň ověří vliv `-g`);
  - **P6:** dočasně `kotlin.envOverride.CONFIGURATION=Release` při Debug, nebo přepsaný vstup adaptéru;
  - v kontejneru (Xcode → Download Container) nevznikne DB;
  - TestFlight build → Domů, v logu `instalace=OBCHOD` (`54` B-iOS-9).

## 5. Model hrozeb

**Řeší:**

- chyby sestavení a konfigurace: přípona ID, `isDebuggable`, `kotlin.envOverride.CONFIGURATION`, `-g`, nová konfigurace Xcode, změna chování AGP/KGP po aktualizaci;
- ladicí build nainstalovaný přes produkční (iOS, stejný tým);
- omyl v kódu `shared` (i agenta);
- forky se změněným ID: fail-closed, CI je navede na konstanty.

**Neřeší (přijaté riziko):**

- root/jailbreak, repackaging, patch bajtkódu, hooking, podvržené `ApplicationInfo`. Kdo ovládá zařízení nebo binárku, obejde libovolnou kontrolu v aplikaci;
- privátní konstruktor a CI skript jsou **pojistka proti omylu, ne bezpečnostní hranice**;
- iOS Release spuštěný z Xcode (vývojový podpis, `get-task-allow`): ostrý provoz v něm od 25. 12. 2026 blokuje P11. **Zbytkové riziko** (`54` kap. 4.5): kdo má Mac s podpisovou identitou autora a odemčený spárovaný iPhone, nainstaluje vlastní build se stejným ID a týmem, tedy se stejnou skupinou Keychainu, a pojistku vynechá. Na produkční iPhone proto z Xcode nic s `cz.ok3nko.pokladna` neinstalovat. Android analogii nemá: release podepsaný vlastním klíčem není debuggable a jinak podepsaný build se přes produkční nenainstaluje.

**Nová rizika pojistky:**

- **Falešná blokace v produkci** je provozní riziko. Stojí evidence nových tržeb i doslání a lhůta 48 h (§ 20) běží, sankce § 24. Data zůstanou netknutá a náprava je aktualizace. **Mitigace je prevence:**
  - kontrola artefaktu (kap. 4.4) v CI a na podepsaném buildu;
  - ruční test release (kap. 4.5);
  - postupné vydávání: TestFlight, App Store phased release, Google Play staged rollout;
  - kód na obrazovce a log pro rychlou diagnostiku.
- **Vstupní body mimo `Application.onCreate`** (`androidx.startup`, providery, `WorkerFactory` vracející `null`, BGTask) řeší požadavky PR 7 v kap. 2.4.
- **ID v logu** není osobní údaj a zapisuje se sanitizované (kap. 2.5).

## 6. Rozhodnutí a otevřené otázky

**Rozhodnutí autora 14. 12. 2026:** P1 A, P2 A, P3 A, P4 A, P5 A (riziko přijato, zdokumentováno, znovu posoudit před pilotem – fáze 6). **P5 znovu posouzeno 25. 12. 2026:** platí `54` Q1 A (vývojová instalace se blokuje, P11). Tabulka otázek níže zůstává pro dohledatelnost.

Bez otázky [D]:

- varianta A;
- přesné porovnání ID, konstanty napevno;
- `provedStart` v `commonMain`;
- logování až po rozhodnutí;
- `SestaveniInfo(overene)`;
- `jeLadiciSestaveni`, `inicializujLogovani` a `DiagnostikaScreen` jako `internal`;
- stav z Koinu bez holderu;
- tag `Prostredi` lokálně;
- `PovolenaDb` a graf zkušebního provozu (hotovo, `45`).

| # | Otázka | Varianty (doporučená první) |
|---|---|---|
| **P1** | Logování při blokaci | **A: úroveň release (jen soubor, od Info) + jeden řádek Warn s kódem, typem binárky a sanitizovaným ID; když init selže, Kermit ztlumený** · B: úroveň podle binárky (ladicí → i Logcat/OSLog) · C: při blokaci nelogovat |
| **P2** | Chybová obrazovka | **A: text z kap. 2.5 (neodinstalovávat, aktualizovat/podpora, lhůta běží) + kód + „Sdílet log“, bez obejití** · B: totéž bez sdílení logu · C: A + technické detaily (typ binárky, ID) |
| **P3** | Vynucení jediného zdroje prostředí | **A: privátní konstruktor + dva grafy Koinu + blokující `kontrola-prostredi.sh` (místa vzniku) + kontrola artefaktu** · B: jako A, ale pravidla detektu místo skriptu (lint zatím neblokuje) · C: jen typ + review |
| **P4** | BLE oprávnění v `MainActivity` | **A: při blokaci nežádat, jinak beze změny** · B: přesunout žádost do místa použití už teď |
| **P5** | iOS Release z Xcode (vývojový podpis) jde ladit nad produkčním kontejnerem a Keychainem | **A: přijmout jako riziko a zdokumentovat (jen autor, B-2 zavřená, zařízení bez produkčního onboardingu); znovu posoudit před pilotem (fáze 6)** · B: detekovat build mimo App Store/TestFlight (`embedded.mobileprovision`) a blokovat (P7); nutno ověřit chování TestFlight buildů, autor pak nespustí Release lokálně · C: detekovat a jen označit (pruh „VÝVOJOVÝ PODPIS“), neblokovat |

Zdůvodnění doporučených:

- **P1 A:** ladicí výstup do systémového logu je přesně to, čemu pojistka brání, a jeden řádek v souboru podpoře stačí.
- **P2 A:** prodejce musí hlavně vědět, že nemá mazat data a že lhůta běží. Sdílení logu už existuje.
- **P3 A:** skript a kontrola artefaktu blokují hned, detekt zatím ne.
- **P4 A:** minimální zásah, přesun žádosti patří k tisku.
- **P5 A:** ohrožen je jen autor na vlastním zařízení a B-2 drží produkci zavřenou. Detekci B nejde spolehlivě ověřit bez TestFlightu a dnes by blokovala legitimní lokální test release.

## 7. Dopady na dokumenty a rozsah PR (pro dokumentaristu a kodéra, po schválení)

**Rozsah PR navíc ke `shared`:**

- `tools/ci/kontrola-prostredi.sh`;
- `tools/release/check-apk-prostredi.sh`;
- kroky v `ci.yml` (bezpecak povinně);
- oprava komentáře `tools/release/check-bundle-id.sh:6` (KFBT);
- úpravy `KoinModulyTest` a `KoinVerifyTest`;
- případně iOS release testovací binárka (kap. 4.4).

| Soubor | Změna |
|---|---|
| `docs/12` fáze 2 | podbod „Runtime pojistka“ odškrtne řídicí session (odkaz `27`, PR); do PR 4–7 a fáze 4 doplnit požadavky z kap. 2.2 a 2.4 |
| `docs/00` | řádek `27` |
| `docs/13` bod 3 | prostředí platí jen při shodě typu binárky a ID, jinak se aplikace nespustí (`27`) |
| `docs/16` kap. 7 | vrstva 0 „runtime pojistka startu (`27`)“; R22 přes `PovolenaDb` |
| `docs/17` kap. 6 | „Blokace pojistkou prostředí = žádné doslání, lhůta 48 h běží (`27`)“ |
| `docs/11` | checklist kap. 4.5 (release ručně jen bez produkčního onboardingu a dokud platí B-2), nové skripty v příkazech, řádek logu, `bundleIdentifier` testovací binárky |
| `docs/21` kap. 6 a checklist vydání | kontrola artefaktu na podepsaném buildu, postupné vydávání, ruční test pojistky, P5 |
| `docs/20` kap. 3.5 | `povolena` z `povoleneDb`; PG v release jen ve zkušebním procesu (`45`) |
| `CLAUDE.md` | případně jedna věta k prostředí, rozhodne řídicí session |
