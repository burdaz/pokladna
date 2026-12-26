# 52 – Návrh: platforma iOS (fáze „iOS release“)

Stav 26. 12. 2026: **v3 schválena autorem 23. 12. 2026**; **PR A v `main` (#166)** (odchylky kap. 16); **PR B v `main` (#170)** (odchylky kap. 17); **PR D v `main` (#177)** (odchylky kap. 18); `fullfsync` zapnutý bez měření 26. 12. 2026 (Q21 B, kap. 5.4); výsledky iPhonu `09` kap. 13; rozhodnutí v kap. 0.0 (po 2 kolech review: oponent, bezpecak, kontrolor-eet; vypořádání v kap. 15). Rozsah: fáze „iOS release“ (`12` ř. 144–148) **bez oblasti iOS-B** (import `.p12`, export, PDF, tisk, záloha a obnova; `53`). Produkční kód se tímto dokumentem nemění.

**Vazby:** `16` kap. 3.5, 5.8, 5.12, O4, R15 · `24` kap. 2.2 (smlouva trezoru, K2, K5, K6) · `26` · `04` kap. 7.1 · `27` (P5) · `28` kap. 6.1 (invarianty fronty) · `29` · `31` kap. 4.3 (C2, C7) · `32` kap. 3.4, 3.7, 7, 8.2 · `42` B-D5 · `45` kap. 3.8 · `53` kap. 9 · `09` S8.

**Cesty:** `CI/` = `core/src/iosMain/kotlin/cz/ok3nko/pokladna/core/`, `CC/` = `core/src/commonMain/kotlin/cz/ok3nko/pokladna/core/`, `EI/` = `eet/src/iosMain/kotlin/cz/ok3nko/eet/`, `EC/` = `eet/src/commonMain/kotlin/cz/ok3nko/eet/`, `SI/` = `shared/src/iosMain/kotlin/cz/ok3nko/pokladna/`, `SC/` = `shared/src/commonMain/kotlin/cz/ok3nko/pokladna/`, `SA/` = `shared/src/androidMain/kotlin/cz/ok3nko/pokladna/`, `CA/` = `core/src/androidMain/kotlin/cz/ok3nko/pokladna/core/`, `A/` = `iosApp/`.
**Značení:** **[neověřeno]** ověřit při realizaci (kap. 13) · **[D]** drobnost · **[ODCHYLKA]** odchylka od schváleného dokumentu · **[MERGE]** podmínka merge · **[v2]**, **[v3]** změna proti předchozí verzi.

## 0.0 Rozhodnutí autora (23.–25. 12. 2026)

- **Doporučené varianty:**
  - samostatně: Q1 A, Q2 B, Q3 A, Q5 A, Q6 A, Q7 A, Q8 A, Q10 A, Q16 A, Q18 A, Q21 A;
  - hromadně [D]: Q4 A, Q9 A, Q11 A, Q13 A, Q14 A, Q15 A (25. 12. změněno na C, viz níže), Q17 A.
- **Q19 A:** úzká výjimka K2 v `tools/ci/kontrola-klice.sh` se samotestem podle kap. 10.2, schválená autorem.
- **Q20 B:** kontrakt trezoru na iPhonu je podmínkou PR C.
- **Q22 A:** přijmout se zmírněním, včetně volitelného přepínače „Nezhasínat displej“ (kap. 4.6a).
- **Q15 C, změna 25. 12. 2026 (dříve A):** zdroj monotónního času zůstává `clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)`. Měření na Macu po 39 dnech běhu (kap. 18, bod 6): RAW spánek počítá (shodně s `mach_continuous_time`) a úpravy času ho nemění; `CLOCK_MONOTONIC` se dolaďuje se systémovým časem (7,2 s za 39 dní). Krok 13 na iPhonu změří oba zdroje.
- **Q12 B, odchylka od doporučené A:** PRODUKCE na iOS bude už s bezplatným podpisem z Xcode (Personal Team). Nečeká se na ADP ani na TestFlight, takže PR C na ADP nezávisí.
  - **Riziko 7denního profilu:** po vypršení profilu aplikace nejde spustit, takže se nedá prodávat ani dosílat (R7, § 20). Zapsat do `27`, do README a do návodu: podpis z Xcode obnovit do 7 dnů.
  - **Riziko změny týmu:** změna Personal Team nebo přechod na placený tým změní prefix App ID. Aplikace tím ztratí přístup ke Keychainu (klíč, trezor) a pomůže jen nový import certifikátu a onboarding (K6). Zapsat do návodu.
  - **Q13 a Q20 zůstávají v PR C.**
- **Q13, upraveno autorem 23. 12. 2026 (varianta A k rozporu s Q12 B):** bez ADP má `get-task-allow` každá instalace, a proto se při něm PRODUKCE **neblokuje**.
  - PR C místo blokace přidá trvalý pruh „vývojový podpis: platí do <konec profilu>“ a varování před koncem 7denního profilu.
  - Riziko se zapíše do `27` P5, `SECURITY.md`, README a do návodu: podpis obnovit do 7 dnů a Personal Team neměnit.
  - Blokace PRODUKCE při `get-task-allow` (kap. 6.3, B4, N5) se zapne až s ADP. Build z TestFlightu nebo App Storu tento entitlement nemá.
  - Zbytkové riziko C7 a P5 (debugger ze spárovaného Macu u odemčeného telefonu) je přijaté.
- **Pořadí PR (autor 23. 12. 2026):** A → B → D → C. D může běžet souběžně s B.
- Text, který počítá s Q12 A nebo s blokací podle Q13 (kap. 0 bod 6, kap. 2.5, kap. 6.3, PR C v kap. 11), platí s výhradou kap. 0.0. Upraví se při přípravě PR C.
- **K realizaci PR B (autor 24. 12. 2026):**
  1. `tools/ci/kontrola-bgtask.sh` se zapojí do `.github/workflows/ci.yml` stejně jako ostatní `kontrola-*.sh`: samotest i ostrý běh v jobu `jvm-android` na ubuntu, nezávisle na `CI_IOS`.
  2. Po 48 h zůstává jen upozornění R7, nový text se nepřidává.
  3. Oznámení, které obsluha smaže, se po restartu procesu ozve znovu, nejvýš jednou za proces. Přijato; trvalý záznam v DB se nezavádí (kap. 4.8).

## 0. Shrnutí

1. **Trezor:** `IosZarizeniTrezor` v `core/iosMain` závisí na rozhraní `KeychainTrezoru` (také `core/iosMain`). Jeho adaptér `PolozkyKeychainu` je v `eet/iosMain`, kde se dostupnost Keychainu dál nastavuje na jediném místě. Položky `kSecClassGenericPassword` (`AfterFirstUnlockThisDeviceOnly`, bez synchronizace a access group) se ukládají pod službu podle prostředí. Pravidla číselné řady a formát se přesunou do `core/commonMain` a sdílí je s Androidem (Q2 B). Čtení dat potřebuje úzkou výjimku v CI K2 (Q19).
2. **Klíč certifikátu** je v Keychainu od PR 4b. Před prvním odemčením skončí otevření DB `NedostupnaDoOdemceni`: tržba čeká, nejde o chybu. Sonda dostupnosti chráněných dat přes soubor (Q5). C7 zůstává přijaté riziko, rozšířené o vývojový podpis [ODCHYLKA `31`].
3. **Pozadí:** iOS běh na pozadí nezaručuje. Vrstvy jsou:
   - (a) popředí: dávka při otevření a návratu;
   - (b) **doslání fronty po přijatém prvním pokusu u dalšího prodeje** (R27, už dnes);
   - (c) `beginBackgroundTask` při odchodu z aplikace;
   - (d) `BGAppRefreshTask`;
   - (e) `BGProcessingTask` s podmínkou sítě;
   - (f) místní oznámení: R7 po 24 h, připomínka po 2 h od odchodu a „lhůta končí“ 40 h od nejstarší čekající tržby.
   Vypršení úlohy dávku ani HTTP nezruší (invariant 3). Úloha se jen hned ohlásí jako dokončená. Úloha, která DB neotevřela (chráněná data nedostupná, I/O), se před koncem sama znovu naplánuje, aby se doslání nezastavilo do dalšího otevření aplikace [v3].
4. **§ 20 a 48 h na iPhonu:** „bezodkladně po pominutí příčiny“ je spolehlivé jen v popředí. Zbytkové riziko je nová otázka Q22, zapíše se do `26` a `04` kap. 7.1 a je podmínkou PR C.
5. **Ochrana souborů:** výchozí třída aplikací je už `CompleteUntilFirstUserAuthentication`. Kód ji nastaví i ověří a adresář DB vyloučí ze zálohy, a to i hned po jeho prvním založení. Pomocná funkce slouží i iOS-B. `fullfsync` (O4, R15) se změří na iPhonu a rozhodne v PR A (Q21).
6. **Pojistka a bezplatný podpis:** bez ADP je každá instalace vývojově podepsaná (`get-task-allow`, profil na 7 dní). PRODUKCE na iOS zůstává zakázaná. PR A to pokryje testem (`produkcePovolena == false`). PR C až s ADP a v něm blokace PRODUKCE při `get-task-allow`.
7. **Pád:** `setUnhandledExceptionHook`, rámce bez cest a bez textu výjimky. **Verze** z `CFBundleShortVersionString` (dělá iOS-B v B1b, kap. 8). **Hodiny:** `CLOCK_MONOTONIC_RAW` (Darwin: včetně spánku, bez dolaďování; Q15 C), příznak `false` do pilotu [ODCHYLKA `32`].
8. **Zkušební režim na iOS** zatím ne (kap. 9).
9. **PR:** A (trezor, ochrana, sonda, fullfsync) → B (pozadí, oznámení) → D (pád, hodiny; kdykoli po A; verze se přesunula do iOS-B, PR B1b) → C (PRODUKCE; jen po Q12 a Q22).

### Otázky k rozhodnutí

**Přehled.** Sloupec [D] označuje drobnost, kterou lze schválit hromadně s ostatními [D]: **Q4, Q9, Q11, Q13, Q14, Q15, Q17** (7 z 22). Ostatních 15 otázek potřebuje samostatné rozhodnutí. Nejdůležitější jsou Q12, Q19, Q20 a Q22.

| # | Otázka jednou větou | Varianty | Doporučená | [D] |
|---|---|---|---|---|
| Q1 | Kde ukládat stav číselné řady a čas FS? | A Keychain · B soubor · C kombinace | **A** | |
| Q2 | Kde má být logika formátu a pravidel řady? | B společně v `core/commonMain` · A kopie v `iosMain` | **B** | |
| Q3 | Jak má `core` přistupovat ke Keychainu? | A rozhraní v `core/iosMain` + adaptér v `eet/iosMain` · B vlastní CF vrstva v `core` | **A** | |
| Q4 | Jak odložit vadný stav trezoru? | A přejmenovat položku · B vracet `false` | **A** | D |
| Q5 | Jak zjistit dostupnost chráněných dat? | A sonda souborem · B `protectedDataAvailable` · C nic | **A** | |
| Q6 | Jaké mechanismy pozadí použít? | A vše (R27, `beginBackgroundTask`, BGTask, oznámení) · B bez BGTask · C navíc iOS 26 | **A** | |
| Q7 | Jaká oznámení přidat nad rámec R7? | A po 2 h a „lhůta končí“ 40 h od tržby · B jen 2 h · C jen R7 | **A** | |
| Q8 | Jak ukázat, že pozadí je omezené? | A `StateFlow` + pruh + karta · B jen nápověda | **A** | |
| Q9 | Kde registrovat úlohy BGTask? | A Kotlin v `startPokladnaDi()` · B delegát ve Swiftu | **A** | D |
| Q10 | Jak zajistit ochranu souborů DB? | A kódem · B entitlement · C obojí | **A** | |
| Q11 | Co když ochranu nejde nastavit? | A log a provoz běží · B fail-closed | **A** | D |
| Q12 | Kdy povolit PRODUKCI na iOS? | A s ADP a TestFlightem (PR C) · B s bezplatným podpisem · C B + pruh | **A** | |
| Q13 | Co s P5 při bezplatném podpisu? | A přijmout teď, v PR C blokovat `get-task-allow` · B blokovat hned | **A** | D |
| Q14 | Co zachytávat při pádu? | A výjimky Kotlinu · B i ObjC | **A** | D |
| Q15 | Odkud brát monotónní čas? | A `CLOCK_MONOTONIC` · B `mach_continuous_time` · C beze změny | **A** (rozhodnuto C, kap. 0.0) | D |
| Q16 | Zkušební režim na iOS? | A teď ne · B restart se značkou · C přepnutí grafu · D další aplikace | **A** | |
| Q17 | Ověřovat export klíče na iPhonu (C7)? | A převzít fakt z dokumentace · B dočasná větev | **A** | D |
| Q18 | Jak rozdělit práci na PR? | A A → B → D → C · B tři PR · C jedno PR | **A** | |
| Q19 | Výjimka v CI K2 pro čtení dat trezoru (mění jen autor)? | A úzká výjimka v přesném souboru · B data v atributu bez výjimky | **A** | |
| Q20 | Kontrakt trezoru na iPhonu? | B přesun do PR C · A ladicí spouštěč v Diagnostice | **B** | |
| Q21 | Zapnout `fullfsync`? | A změřit a rozhodnout v PR A · B zapnout · C odložit | **A** → **B** (autor 26. 12. 2026) | |
| Q22 | Jak naložit s rizikem § 20 / 48 h na iPhonu? | A přijmout se zmírněním + hlídaný přepínač displeje · B bez přepínače · C PRODUKCE na iOS nikdy | **A** | |

### 0.1 Varianty podrobně

| # | Otázka | Varianty (doporučená první) |
|---|---|---|
| **Q1** | Kde má iPhone ukládat stav číselné řady a čas FS? | **A: Keychain** (položka `stav`, formát v1 jako Android). Přežije přeinstalaci, takže po ní aplikace ví, která Z už použila (`24` K6). Odpovídá `32` kap. 3.7. · B: soubor v `Application Support` (jako Android). `odlozVadnyStav` je pak přejmenování souboru, ale stav přeinstalaci nepřežije. · C: značka v Keychainu, stav v souboru. |
| **Q2** [v2] | Kde má být logika formátu a pravidel řady (validace, vyklízení podle roku, strop 27, nikdy nesnížit)? | **B: přesun čisté logiky z `CA/platform/SouborTrezoru.android.kt` (`Obsah`, `serializuj`, `rozloz`, `casPlatny`) do `CC/platform/FormatTrezoru.kt`.** SHA-256 se počítá přes `EC/crypto/Sha256`, ASCII bez `Charsets`. Android si nechá jen I/O. Podmínkou je test bajtové shody (zlaté vzorky z dnešní implementace) a znovu device testy trezoru na API 31 a 35. Pravidla tak existují jednou a testují se na JVM. · A: vlastní implementace v `core/iosMain`. Android se nemění, ale pravidla kritická pro smlouvu by existovala dvakrát. |
| **Q3** [v2] | Jak má `core` přistupovat ke Keychainu? | **A: rozhraní `KeychainTrezoru` v `core/iosMain` + adaptér `PolozkyKeychainu` v `eet/iosMain`** (veřejný, zúžený na `EetEnvironment` a výčet účtů: `zapis` jen `znacka` a `stav`, přejmenování jen `stav` → `stav.vadny-*` [v3, N3]; třída natvrdo GenericPassword, každý zápis přes `zakladniAtributy`). Fake pro testy `core` implementuje rozhraní. `KeychainApi` zůstává `internal`. · B: vlastní CF vrstva v `core/iosMain`, tedy druhé místo, kde se nastavují atributy Keychainu. |
| **Q4** [D] | Jak na iOS odložit vadný stav (`odlozVadnyStav`)? | **A: přejmenovat účet položky** (`stav` → `stav.vadny-<s>`), nikdy nemazat. [ODCHYLKA] od KDoc `Platforma.kt:143-146` a `32` kap. 3.4 („bez Keychain“); obojí se upraví. · B: vracet `false` (bez cesty opravy, K5 po 72 h zastaví prodej). |
| **Q5** | Jak zjistit, že jsou chráněná data dostupná? | **A: sonda přes soubor** s třídou CUFUA mimo adresář DB. Vrací `null`, pokud ochranu souborů DB v tomto běhu nejde opravit (kap. 5.2). `null` se předá do otevření DB (I/O chyba pak skončí `NedostupnaDoOdemceni`, nic se neodkládá) a úloha na pozadí při `null` **pokračuje**, končí jen při `false` [v3]. · B: `UIApplication.protectedDataAvailable` (třída `Complete`, při zamčení `false`, jen z hlavního vlákna). · C: nic jako dnes (každá I/O chyba = `NedostupnaDoOdemceni`). |
| **Q6** | Mechanismy pozadí | **A: popředí + R27 + `beginBackgroundTask` + `BGAppRefreshTask` + `BGProcessingTask` (síť) + místní oznámení.** · B: jen popředí, R27 a oznámení. · C: jako A, navíc `BGContinuedProcessingTask` (iOS 26+). |
| **Q7** [v3] | Další oznámení na iPhonu nad rámec R7 (24 h) | **A: připomínka 2 h od odchodu z aplikace (jen tržby `CEKA` bez blokace) a „lhůta končí“ v termínu nejstarší `dat_trzby` mezi `CEKA` + 40 h.** Do 40 h se počítají všechny `CEKA` **včetně blokovaných** (kód 4, `CERT_NEPOUZITELNY`), bez `ODMITNUTA` (§ 20 se na ně nevztahuje, `04` kap. 3.5). Termín v minulosti → hned. Jen PRODUKCE, obě zruší prázdná fronta. · B: jen připomínka po 2 h. · C: jen R7 jako Android. |
| **Q8** [v2] | Jak upozornit, že iPhone na pozadí neodesílá spolehlivě? | **A: `StateFlow<StavPozadi>` z Koinu** (sleduje `backgroundRefreshStatus` a úsporný režim) pro ViewModely Prodeje a Nastavení. Pruh v Prodeji, když je pozadí omezené a tržby čekají. Karta v prvním nastavení a v Nastavení. Android `Dostupne`. · B: jen text v nápovědě. |
| **Q9** [D] | Kde registrovat úlohy BGTask? | **A: v Kotlinu jako první krok `startPokladnaDi()`** (z `iOSApp.init`), vždy a jednou. · B: `@UIApplicationDelegateAdaptor` ve Swiftu, pokud se ukáže, že je `App.init` pozdě. |
| **Q10** | Jak zajistit ochranu souborů DB? | **A: kódem** (CUFUA na adresář a všechny soubory DB, čtení zpět, log), bez entitlementu. · B: entitlement `default-data-protection` (u Personal Team neověřeno). · C: obojí. |
| **Q11** [D] | Ochranu souboru nejde nastavit | **A: log W + Diagnostika, provoz běží, sonda v tomto běhu `null`.** · B: fail-closed. |
| **Q12** | Kdy povolit PRODUKCI na iOS? | **A: až s ADP a TestFlightem (PR C), a jen po Q22.** · B: po ručních testech i s bezplatným podpisem. · C: jako B, navíc pruh konce profilu. |
| **Q13** [D] | P5 s bezplatným podpisem | **A: přijaté riziko (`27` P5 A), dokud je PRODUKCE zakázaná. V PR C blokovat PRODUKCI při `get-task-allow = true` (kap. 6.3).** · B: blokovat už teď (iOS by bez ADP nešel vůbec). |
| **Q14** [D] | Zápis pádu | **A: jen výjimky Kotlinu** (`setUnhandledExceptionHook` + `terminateWithUnhandledException`). · B: navíc výjimky ObjC (jen název). |
| **Q15** [D, v2] | Zdroj monotónního času | **Rozhodnuto 25. 12. 2026: C** (kap. 0.0, kap. 18 bod 6). · A: `clock_gettime_nsec_np(CLOCK_MONOTONIC)`. Podle man page Darwinu počítá i spánek a není v seznamu API vyžadujících důvod v `PrivacyInfo` [neověřeno]. Příznak `false` do pilotu. · B: `mach_continuous_time()` (dokumentováno, ale nejspíš patří mezi „system boot time“ API s důvodem). · **C: ponechat `CLOCK_MONOTONIC_RAW`** (původně „zdroje se rozcházejí“; měření na Macu ukázalo, že RAW spánek počítá a nedolaďuje se). |
| **Q16** | Zkušební režim na iOS | **A: v první verzi ne**, vrátit se před App Storem (pak varianta B). · B: restart se značkou. · C: přepnutí grafu v procesu (mění R22). · D: samostatná aplikace. |
| **Q17** [D] | C7: export klíče na iPhonu | **A: fakt převzít z dokumentace Apple a ze simulátoru, bez nové exportní cesty.** [ODCHYLKA] od `31` ř. 840 („ověřit na iPhonu“). · B: dočasná lokální větev s kontrolou exportu (nikdy merge). |
| **Q18** [v2] | Rozdělení na PR | **A: A (trezor, ochrana, sonda, fullfsync) → B (pozadí) → D (pád, hodiny; kdykoli po A; verze se přesunula do iOS-B, PR B1b) → C (PRODUKCE).** · B: A s pádem, verzí a hodinami → B → C (v1). · C: jedno PR. |
| **Q19** [v2, nová] | CI K2 (`tools/ci/kontrola-klice.sh:13, 94`) povoluje `kSecReturnData` jen ve funkci `ulozenyCertifikat`. Trezor potřebuje číst data položky. **Allowlist CI mění jen autor.** | **A: úzká výjimka:** `kSecReturnData` navíc jen ve funkci `cti` v **přesné cestě** `eet/src/iosMain/kotlin/cz/ok3nko/eet/crypto/PolozkyKeychainu.ios.kt`. V tom souboru je jako třída povolená **jen `kSecClassGenericPassword`** (jakékoli jiné `kSecClass[A-Z]…`, např. `kSecClassKey`, `kSecClassIdentity` nebo `kSecClassCertificate`, je porušení) a zakázané jsou `kSecValueRef` a `SecKeyCopyExternalRepresentation`. Zároveň se **dnešní výjimka `ulozenyCertifikat` omezí na přesnou cestu** `EI/crypto/KlicoveUloziste.ios.kt` [v3, N2]. Samotest (porušení): `cti` v jiném souboru; jiná funkce v souboru; `kSecClassKey` nebo `kSecClassIdentity` v souboru; `ulozenyCertifikat` mimo `KlicoveUloziste.ios.kt`. Samotest (v pořádku): `cti` v přesné cestě. Koder funkci nesmí pojmenovat `ulozenyCertifikat`. · B: ukládat blob do atributu `kSecAttrGeneric` a číst přes `kSecReturnAttributes` (bez výjimky). Metadata Keychainu ale mají jiný klíč a cache, takže chování před prvním odemčením je nejisté [neověřeno]. Nedoporučuji. |
| **Q20** [v2, nová] | `32` kap. 3.7 chce kontrakt trezoru i **na iPhonu** jako podmínku merge. Gradle testy K/N na zařízení nespustí a stav řady je jen PRODUKCE (na iOS zakázaná). | **B: [ODCHYLKA] `32` kap. 3.7:** PR A se sloučí s kontraktem na simulátoru (skutečný Keychain) a s ručními kroky na iPhonu v PG (značka, přežití restartu aplikace i telefonu, atributy v logu). Kontrakt stavu řady na iPhonu se stane podmínkou **PR C**, kde se PRODUKCE zapíná. PR C nejdřív navrhne, jak kontrakt na iPhonu spustit (např. balíček XCTest s testy z Kotlinu na Personal Team, testovací služba mimo produkční API) [v3, N4]. · A: ladicí spouštěč kontraktu v Diagnostice (jen debug, služba `…trezor.TEST`, úklid). Kontrakt by se kopíroval do produkčního zdrojového kódu a vznikla by testovací služba v API i mazání. |
| **Q21** [v2, nová] | iOS `fullfsync` (`16` O4, R15 „po změření“; `IosDriverFactory.kt:17-18` odkládá) | **A: v PR A změřit na iPhonu** (dočasná lokální větev, 100 prodejů v PG s `PRAGMA fullfsync = ON` + `checkpoint_fullfsync = ON` a bez nich, p50 a p95 uložení prodeje). Zapnout, pokud p95 vzroste nejvýš o 100 ms. Pragmy nastavit na každém spojení se zpětným čtením (vzor R15). Rozhodnutí zapsat do `16` O4. · B: zapnout bez měření (trvanlivost před rychlostí). · C: odložit do PR C. |
| **Q22** [v2, nová] | Riziko § 20 / 48 h na iPhonu (zamčený telefon na stánku je běžný stav) | **A: přijmout jako zbytkové riziko se zmírněním** (R27, `beginBackgroundTask`, BGTask, oznámení 2/24/40 h, pruhy, text v onboardingu, PRIVACY a README) **+ volitelný přepínač „Nezhasínat displej, dokud čekají tržby“** (`isIdleTimerDisabled`), hlídaný podle kap. 4.6a [v3, N1]: výchozí vypnuto; účinný jen při tržbách `CEKA` bez blokace; sám se vypne při prázdné frontě, odchodu na pozadí, blokaci nebo po 60 min; u přepínače varování „Telefon se mezitím sám nezamkne. Nenechávejte ho bez dozoru.“ (PIN je odložený, zámek telefonu je jediná ochrana). Zapsat do `26` (nový bod) a `04` kap. 7.1. Souhlas autora je podmínkou PR C. · B: totéž bez přepínače. · C: PRODUKCE na iOS nepovolit nikdy (iOS jen PG). |

## 1. Výchozí stav

| Oblast | V kódu dnes | Chybí |
|---|---|---|
| Trezor | `CI/platform/ZarizeniTrezorIos.kt:3-4` vrací `NepodporovanyTrezor` (`CC/platform/NepodporovanyTrezor.kt:10`, `produkcni = false`); smlouva `CC/platform/Platforma.kt:117-159` | skutečný trezor; kontrakt na simulátoru [MERGE A], na iPhonu [MERGE C] (Q20) |
| Logika řady | `CA/platform/SouborTrezoru.android.kt:29-305` (formát, `Obsah`, vyklízení; Java jen `MessageDigest`, `File`, `Charsets`) | sdílení s iOS (Q2 B) |
| Klíč | `EI/crypto/KlicoveUloziste.ios.kt:65-75`, `EI/crypto/Keychain.ios.kt:48-57, 66-71 (KeychainApi, internal), 92-95 (zakladniAtributy)`, `EI/crypto/ZapisKlicePresData.ios.kt:24-33`; −25308 → `KLIC_DOCASNE_NEDOSTUPNY` (`EC/crypto/KlasifikacePodpisu.kt:29-33`) → `CekaNaOdemceni` (`CC/fronta/FrontaEet.kt:597-600`); D-f jen PRODEJ/RUCNE/POPREDI (`CC/fronta/VyhodnoceniBlokaci.kt:82-88, 203-206`) | ruční ověření na iPhonu |
| CI K2 | `kSecReturnData` jen v `ulozenyCertifikat` (`tools/ci/kontrola-klice.sh:13, 94`) | výjimka (Q19) |
| Testy Keychainu | `eet/build.gradle.kts:44-54, 159-178`, `eet/simulator-test.entitlements` | `core` nic (`core/build.gradle.kts:13-14`) → −34018 |
| Otevření DB | `NedostupnaDoOdemceni` (`CC/db/OtevreniDb.kt:162`), `chranenaDataDostupna` (`CC/PokladnaCore.kt:123-137`, výchozí `null`) | `SC/di/ModulyProstredi.kt:113-124` ho nepředává |
| Trvanlivost | `CI/db/IosDriverFactory.kt:17-18`: `fullfsync` (O4) se nenastavuje | měření a rozhodnutí (Q21) |
| Fronta | invariant 3: zrušení volajícího neruší dávku ani HTTP (`CC/fronta/FrontaEet.kt:50-58, 212-217`); další výměna jen při zbytku > `timeout + REZERVA_MS` (`:424-429`, `REZERVA_MS = 2 s`, `:1140`); timeout opakování `max(mezní doba, 10 s)` v mezích 2–20 s (`:457-461`); R27 doslání po `PRIJATO` (`:1039-1041`); `PodpisProcesu.LIMIT_PODPISU = 10 s` | – (využívá se beze změny) |
| Pozadí | `SI/di/PokladnaDi.ios.kt:31-34` popředí jako konstanta, `:73` `PlanovacPozadiLog`; `SC/pozadi/PlanovacPozadi.kt:8-24`; `SC/pozadi/RelaceDb.kt:104-113` `zpracuj` bez limitu | BGTask, `beginBackgroundTask`, síť, popředí, oznámení |
| Oznámení | `SI/oznameni/Oznameni.ios.kt:6-14` `NEPODPOROVANO`; R7 jen PRODUKCE (`CC/fronta/PrepocetStavu.kt:291-306`); text `notif_late_text` (`strings_pozadi.xml:6`) | iOS implementace |
| Info.plist | `A/iosApp/Info.plist:1-47` bez klíčů BGTask; bez ATS výjimek, `UIFileSharingEnabled` a `LSSupportsOpeningDocumentsInPlace` | klíče BGTask |
| Ochrana souborů | adresář DB CUFUA (`CI/db/UpravySouboruIos.kt:87-94`), příznak a `.tmp` (`:111-128`), snímek (`:168-174`); logy CUFUA + vyloučení (`SI/log/Logovani.ios.kt:77-104`) | soubory SQLite bez explicitní třídy (`IosDriverFactory.kt:40-59`); **adresář DB se zálohuje** (`CI/db/UlozisteIos.kt:17`) |
| Pojistka | `SI/prostredi/VstupyPojistky.ios.kt:14-28`; `PokladnaDi.ios.kt:75` `produkcePovolena = false` – **test chybí** (`32` ř. 780 ho slibuje) | test, checklist iPhonu |
| Pád | Android `SA/log/ZachytPadu.kt:26-87`, `SA/log/Logovani.android.kt:60`; `CC/log/ZaznamPadu.kt:16-40` | iOS |
| Verze | `PokladnaDi.ios.kt:27-29` konstanta `1`; `A/Configuration/Config.xcconfig:19-20` `CFBundleVersion = MARKETING_VERSION` | skutečná verze |
| Hodiny | `CI/platform/SystemoveHodiny.ios.kt:7-10` `CLOCK_MONOTONIC_RAW`, `false` | Q15 |
| Podpis | `Config.xcconfig:1-2` `TEAM_ID` prázdný = Personal Team; v projektu nejsou entitlements | – |

## 2. Trezor v Keychainu

### 2.1 Typy (pseudokód)

```kotlin
// CI/platform/KeychainTrezoru.kt – rozhraní, na kterém trezor závisí (fake v core/iosTest) [v2, B2/O3]
interface KeychainTrezoru {
    enum class Ucet { ZNACKA, STAV }                              // odložené účty vznikají jen přes odlozStav
    sealed interface Cteni { class Data(val bajty: ByteArray) : Cteni; data object Chybi : Cteni; data class Chyba(val osStatus: Int) : Cteni }
    fun cti(p: EetEnvironment, ucet: Ucet, maxBajtu: Int): Cteni
    fun zapis(p: EetEnvironment, ucet: Ucet, data: ByteArray): Int          // OSStatus
    /** `stav` → první volný `stav.vadny-<s>`, `-1` … `-1000`; kolize řeší jen adaptér, výsledek jeden [v3, O-5]. */
    fun odlozStav(p: EetEnvironment, epochS: Long): Odlozeni
    sealed interface Odlozeni { data object Ok : Odlozeni; data object VsechnaJmenaObsazena : Odlozeni; data class Chyba(val osStatus: Int) : Odlozeni }
}
// CI/platform/KeychainTrezoruSystem.kt – most: implementuje KeychainTrezoru voláním veřejného PolozkyKeychainu (eet)

// CI/platform/ZarizeniTrezorIos.kt
fun zarizeniTrezor(): ZarizeniTrezor = TrezorProcesuIos.instance        // jedna instance na proces
internal class IosZarizeniTrezor(
    private val keychain: KeychainTrezoru,
    private val klice: KlicoveUloziste,                // existujeAlias (K2 A)
    private val ted: () -> Long = ::epochSecondsNow,
    private val log: Logger = Logger.withTag(Tagy.DB),
) : ZarizeniTrezor {
    override val podporujeStavRady = true
    override val prechodneKody = setOf(ERR_SEC_INTERACTION_NOT_ALLOWED)   // −25308 (K5)
    override val produkcni = true
}
```

```kotlin
// EI/crypto/PolozkyKeychainu.ios.kt – adaptér; veřejný jen kvůli core; NEimplementuje rozhraní z core (eet na core nezávisí) [v3, N3]
class PolozkyKeychainu internal constructor(private val api: KeychainApi) {
    enum class Ucet { ZNACKA, STAV }                    // jediné zapisovatelné účty
    // služba přesně "cz.ok3nko.pokladna.trezor." + p.name; kSecClass jen kSecClassGenericPassword (Q19)
    fun cti(p: EetEnvironment, ucet: Ucet, maxBajtu: Int): …          // jediná funkce s kSecReturnData mimo ulozenyCertifikat (Q19)
    fun zapis(p: EetEnvironment, ucet: Ucet, data: ByteArray): Int    // Update → při −25300 Add (−25299 → znovu Update); zakladniAtributy + zpětné čtení
    fun odlozStav(p: EetEnvironment, epochS: Long): …                 // jen `stav` → `stav.vadny-<s>[-n]`: hledá volné jméno (≤ 1000 pokusů),
                                                                      // SecItemUpdate kSecAttrAccount + zakladniAtributy; nikdy Delete
    companion object { fun systemove(): PolozkyKeychainu }
}
```

`core` závisí na `eet`, ne naopak. Rozhraní `KeychainTrezoru` je proto v `core/iosMain` a most (`KeychainTrezoruSystem` v `CI/`) volá veřejné `PolozkyKeychainu`. Chybové případy samotného adaptéru (−25308, −34018, částečný zápis, oprava atributů) se testují v `eet/iosTest` s fake `KeychainApi`. API nemá mazání.

### 2.2 Položky

| Položka | `kSecAttrService` | `kSecAttrAccount` | Data |
|---|---|---|---|
| značka instalace | `cz.ok3nko.pokladna.trezor.PRODUKCE` / `.PLAYGROUND` | `znacka` | UUID (36 ASCII) |
| stav řady + čas FS | totéž | `stav` | `FormatTrezoru` v1 (Q2 B; ≤ 16 KiB, SHA-256) |
| odložený vadný stav | totéž | `stav.vadny-<epoch s>[-n]` | beze změny |

Všechny položky mají `zakladniAtributy` a žádné `kSecAttrAccessGroup` (výchozí skupina `TEAMID.bundleID`, debug a release jsou tak oddělené).

### 2.3 Chování metod

| Metoda | iOS |
|---|---|
| `znackaInstalace(p)` | `Data` s platným UUID → `Nalezeno`; `Chybi` nebo neplatné → `Chybi` (jako filtr regexem na Androidu, směr „nové Z“ je bezpečný); `Chyba(s)` → `Nedostupny(s)` |
| `ulozZnackuInstalace(p, uuid)` | neplatné UUID → `false`; jinak `zapis` (přepis jednou položkou = „nahradí předchozí“) |
| `stavyRady(p)`, `casFs(p)` | `Chybi` → `Nalezeno(∅)` / `Chybi`; `FormatTrezoru.rozloz` selže → `Nedostupny(KOD_TREZOR_VADNY)`; `Chyba(s)` → `Nedostupny(s)` |
| `ulozStavRady`, `ulozCasFs` | read-modify-write pod `NSRecursiveLock` instance; pravidla z `FormatTrezoru` (sdílená s Androidem); nečitelné nebo vadné → `false` bez přepisu |
| `existujeAlias(alias, instalace)` | prostředí z `AliasKlice.platny`, jinak `Nalezeno(false)`; `klice.existuje(p, alias, instalace)`: `Ano`/`Ne` → `Nalezeno`; `Nedostupny(kod)` → `Nedostupny(kod?.toInt() ?: KOD_VYJIMKA_TREZORU)` [v2, P1] |
| `odlozVadnyStav(p)` | pod zámkem znovu přečíst; jen `KOD_TREZOR_VADNY` → `odlozStav` (kolize přípon `-1`…`-1000` řeší jen adaptér); `Ok` → `true`, `VsechnaJmenaObsazena` nebo `Chyba` → `false`; jinak `false`; nikdy mazání (Q4 A) |

`CancellationException` se nepolyká. Do logu jde jen operace, náš kód a OSStatus, nikdy UUID, data ani název účtu. Obnova ze zálohy (iOS-B, `53` kap. 9 ř. 4) zapisuje značku a stav **jen přes `ZarizeniTrezor`**, a to do služby prostředí obnovované DB. `ulozStavRady` přitom nikdy nesníží.

### 2.4 Životní cyklus na iPhonu

| Situace | DB | Trezor | Klíč | Krok 7 (`24` kap. 4) |
|---|---|---|---|---|
| aktualizace | zůstává | zůstává | zůstává | beze změny |
| restart, před prvním odemčením | nedostupná | −25308 | −25308 | `NedostupnaDoOdemceni`, nic se nezapíše |
| odinstalace a nová instalace | pryč | **zůstává** (nezaručeno [neověřeno]) | zůstává (i DER s DIČ a CN) | cizí značka → `NOVA_DB`; stav řady zabrání opakování Z (jen bez návratu k záloze, viz kap. 2.5) |
| obnova iPhonu ze zálohy na tentýž telefon (i po „Smazat obsah a nastavení“) | nepřenese se | `ThisDeviceOnly` se vrátí jen sem, **ve stavu ze zálohy** | totéž | jako přeinstalace, **ale stav řady je starý** (kap. 2.5) |
| nový iPhone (záloha, Rychlý start) | nepřenese se [neověřeno pro Rychlý start] | ne | ne | DB bez značky → ř. 10, nové Z |
| změna týmu (Personal → ADP) | závisí na přeinstalaci [neověřeno] | nedostupný (jiný prefix App ID) | nedostupný | jako ztráta Keychainu |

Ostrá data proto nezakládat na Personal Team (Q12 A).

### 2.5 Rizika

- Q2 B mění Android. Podmínkou je test bajtové shody (vzorky z dnešní implementace se commitnou před přesunem) a `:core:connectedAndroidDeviceTest` na API 31 a 35 (`AndroidTrezorKontraktTest`).
- **Zbytkové riziko: návrat ke stavu ze zálohy (kontrolor-eet K1, bezpecak D4).** Obnova šifrované zálohy na tentýž iPhone vrátí položky Keychainu `ThisDeviceOnly`, tedy trezor ve stavu ze zálohy, ale DB ne (je vyloučena ze zálohy). Cizí značka a prázdná evidence dají `NOVA_DB` a `nactiVolbuZ` může nabídnout Z, které po záloze už letos platilo. Řada pak začne od 1 a vznikne duplicitní `porad_cis`. Pro PR A neplatí (PRODUKCE na iOS zakázaná). **Před PR C rozhodne autor:** (a) povinná otázka onboardingu na dříve použitá Z (`24` ř. ~913), nebo (b) volba Z po iOS `NOVA_DB`/`CIZI_ZNACKA` jako neúplná s výslovným potvrzením (K3 A). Zapsáno do checklistu PR C.
- Položky `stav.vadny-*` se mohou hromadit (teoreticky, jen při opakované vadě). Strop 1000 kolizí, mazání se nedělá.

### 2.6 Testy

- **Simulátor:** `IosTrezorKontraktTest : ZarizeniTrezorKontrakt` nad skutečným Keychainem (`ocekavaneProdukcni = true`); úklid služeb `cz.ok3nko.pokladna.trezor.*` voláním `SecItemDelete` přímo v `core/iosTest`. Navíc s fake `KeychainTrezoru`: −25308, −34018, vadný blob → −1002, `odlozVadnyStav` zachová obsah, oddělení PG/PROD. V `eet/iosTest`: atributy (`spravneAtributy`), zúžení služby a účtu (jiný účet → `IllegalArgumentException`), oprava atributů, `odlozStav` volá `zakladniAtributy`, **1000 obsazených jmen → `VsechnaJmenaObsazena`, trezor vrátí `false`** [v3, O-5].
- **JVM (Q2 B):** `FormatTrezoruTest` (vyklízení, strop, rozsahy, zlaté vzorky bajtů).
- **iPhone:** kap. 12 kroky 2 a 9; kontrakt stavu řady až v PR C (Q20 B).

## 3. Klíč certifikátu

### 3.1 Stav

Kód klíče (`31` kap. 4.3) se nemění. Mění se jen sonda (Q5) a pozadí, které klíč používá.

### 3.2 Stavy zařízení

| Stav | Keychain | Výsledek |
|---|---|---|
| po prvním odemčení, odemčeno i zamčeno | OK | dávka podepíše a odešle (S8) |
| před prvním odemčením | −25308 | sonda `false` → úloha se znovu naplánuje (kap. 4.5) a skončí `dokonci(true)` bez DB a bez Keychainu [v3, K1]; kdyby DB prošla, podpis → `KLIC_DOCASNE_NEDOSTUPNY` → `CekaNaOdemceni`, spouštěč pozadí se do D-f nepočítá |
| v popředí | – | před prvním odemčením nejde aplikaci otevřít; D-f v popředí znamená skutečnou poruchu |
| −34018 | trvalá | `PODPIS` / K5 |

Tržba čeká, nejde o chybu: nevzniká oznámení, audit ani zápis. Po zpřístupnění chráněných dat (`UIApplicationProtectedDataDidBecomeAvailable`) se, **jen je-li aplikace v popředí** a jádro není otevřené, zavolá `RelaceDb.poNavratu`, které ho znovu otevře (`16` ř. 390) [v2, P6]. Na pozadí se nic neděje [v3, K3]: `znovuOtevrit()` by v PG DB zakládal (`ZALOZIT`) a pustil `START` bez limitu. Doslání na pozadí zajistí znovu naplánované úlohy (K1).

### 3.3 C7 – nové posouzení (Q17 A, [ODCHYLKA] `31` ř. 840)

- `SecKeyCopyExternalRepresentation` selže jen u klíčů v Secure Enclave nebo na čipové kartě, softwarový RSA klíč exportovat jde.
- Bez ADP je každá instalace vývojově podepsaná (`get-task-allow = true`) a vyžaduje Vývojářský režim. Debugger se připojí jen ze spárovaného Macu k odemčenému telefonu. Zbytkové riziko se tím rozšiřuje z „U7 + ladicí buildy“ na „každá instalace bez ADP“. Pro autora je přijatelné, PR C ho uzavře blokací (kap. 6.3).
- Ověřování na iPhonu se nahrazuje fakty z dokumentace a simulátoru. Nová exportní cesta nevzniká (K3).

### 3.4 Sonda (Q5 A)

```kotlin
// CI/db/SondaOchranyIos.kt [v2, P3: veřejné pro shared]
fun chranenaDataDostupnaIos(): Boolean?   // true = sonda CUFUA čitelná; false = EPERM/EACCES; null = jiná chyba
                                          // nebo OchranaSouboruIos v tomto běhu hlásí neopravitelné SOUBOR_TRIDA (B5)
// soubor Application Support/sonda-ochrany (1 B, CUFUA, vyloučený ze zálohy), mimo adresář DB
// SC/di/ModulyProstredi.kt: PlatformaPozadi.chranenaDataDostupna: () -> Boolean? = { null } → OtevreniParametry
```

`null` je při neopravitelné třídě souboru DB nutné kvůli B5. Sonda by jinak vrátila `true`, DB by byla nečitelná a `jeTrvalaChybaCteni` (`CC/db/MapovaniVyjimek.kt:170`) by mohla přes příznak vést k odložení DB a novému Z.

**Použití výsledku [v3, O-2]:** pro otevření DB je `null` bezpečné. I/O chyba se pak převede na `NedostupnaDoOdemceni` a nic se neodkládá. Úloha na pozadí proto **končí jen při `false`**. Při `null` pokračuje do `otevriProPozadi` a při `true` taky. B5 a O-2 nejsou v rozporu: `null` zůstává vstupem otevření, úloha jen nekončí předčasně.

## 4. Práce na pozadí

### 4.1 Co iOS zaručuje a co ne

| Fakt | Dopad |
|---|---|
| BGTask spouští systém podle používání, baterie a sítě; termín je jen „nejdřív“ | doslání může trvat hodiny |
| po zavření švihnutím iOS úlohy nespouští, dokud aplikaci uživatel znovu neotevře | obsluha nesmí aplikaci „zavírat“ |
| vypnutá „Aktualizace na pozadí“ nebo úsporný režim → `BGAppRefreshTask` neběží | pruh (Q8) |
| `BGAppRefreshTask` ≈ 30 s, `BGProcessingTask` minuty (spíš v klidu a při nabíjení) | rozpočty podle druhu |
| `beginBackgroundTask` ≈ ≤ 30 s | dokončení po odchodu |
| při vypršení systém proces uspí; rozběhnutá výměna doběhne po probuzení, nebo skončí chybou | kap. 4.5 |
| ladicí spouštění úloh funguje jen na zařízení (Apple) | logika přes fake, spuštění ručně |
| místní oznámení se doručí bez běžící aplikace, bez entitlementu | R7 a připomínky spolehlivě |

**Závěr:** „bezodkladně po pominutí příčiny“ (§ 20) splní iPhone spolehlivě jen v popředí, krátce po odchodu a s dalším prodejem (R27). Na delší dobu zamčený telefon je na stánku běžný stav. Zbytkové riziko řeší Q22.

### 4.2 Mechanismy (Q6 A) [v2]

| Spouštěč | Kdy | Rozpočet | `Spoustec` |
|---|---|---|---|
| **R27, hlavní mechanismus** | přijatý pokus (typicky první pokus nového prodeje) zařadí doslání ostatních čekajících (`FrontaEet.kt:1039-1041`) | bez limitu | `PRODEJ` (interní) |
| časovač v popředí, návrat do popředí (beze změny) | slot uplyne / `didBecomeActive` | bez limitu | `POPREDI` |
| obnovení sítě (`SitIos`, `NWPathMonitor`) | přechod na `satisfied`, nejvýš 1× za 30 s, **jen v popředí** s otevřenou DB [v2, E7] | bez limitu | `SIT` |
| odchod z aplikace (`PokracovaniNaPozadi`) | `didEnterBackground` s otevřenou DB a čekajícími | `min(backgroundTimeRemaining − 5 s, 25 s)` | **`SIT` jen tehdy, když `NWPathMonitor` od posledního pokusu ohlásil přechod na `satisfied`; jinak `PLAN`** [v3, O-3: SIT ruší backoff (`FrontaEet.kt:188`) a nesmí ho rušit při každém odchodu] |
| `BGAppRefreshTask` `cz.ok3nko.pokladna.doslani` | `naplanuj` (nejdřív za `nejdrive`) | **25 s** [v2, D2] | `PLAN` |
| `BGProcessingTask` `cz.ok3nko.pokladna.doslani-sit` | `requiresNetworkConnectivity = true`; při odchodu s čekajícími | 3 min | **`SIT`** [v2, E2] (ruší backoff jako `eet-sit` na Androidu, `16` kap. 5.8 R-h) |
| místní oznámení R7 | `naplanujUpozorneni(p, casS)` z `core` | – | – |
| připomínka 2 h (Q7 A) | 2 h od odchodu z aplikace s tržbami `CEKA` bez blokace, jen PRODUKCE | – | – |
| „lhůta končí“ 40 h (Q7 A) [v3, K2] | termín = nejstarší `dat_trzby` mezi **všemi** `CEKA` (i blokovanými: kód 4, `CERT_NEPOUZITELNY`) + 40 h, bez `ODMITNUTA`; termín v minulosti → hned; přepočítá se při odchodu z aplikace a po každé dávce; jen PRODUKCE | – | – |

**Rozpočet 25 s:** další výměna začne jen při zbytku > `timeout + REZERVA_MS`, přičemž timeout opakování je 10–20 s a `REZERVA_MS` 2 s. Limit tedy musí být aspoň `MAX_TIMEOUT_MS + REZERVA_MS = 22 s` (hlídá test), jinak by se nevešla ani jedna výměna při mezní době 20 s. 25 s odpovídá KDoc `EetFronta.kt:25` a `16` ř. 1558. Při výchozí mezní době (timeout 10 s) se vejdou dvě výměny. Limit se počítá od začátku obsluhy, otevření DB se do něj započítá.

**`poStartu` [v2, P7]:** platí jen pro start procesu a plánuje jen při `relace.ceka(p)`. Při startu procesu DB ještě otevřená není, takže se nic nenaplánuje. Plán založí `core` (`naplanuj`) a odchod z popředí. **Úloha, která DB neotevřela, se znovu naplánuje sama** (kap. 4.5, K1). Jinak by iOS požadavek spotřeboval, `core` bez otevřené DB nic nenaplánoval a doslání na pozadí by stálo do dalšího otevření aplikace.

**Nejstarší čekající tržba (K2):** `StavFronty.nejstarsiBezPok` dnes zahrnuje i `ODMITNUTA` (`CC/fronta/PrepocetStavu.kt:170, 190`). Pro termín 40 h přibude aditivní pole `StavFronty.nejstarsiCeka: Long? = null` z již počítaného `souhrnCeka.nejstarsi`. Bez změny SQL a schématu (kap. 10.2).

**Zamítnuto:** URLSession na pozadí (systém sám opakuje POST, `00` bod 9; podpis by nebyl „při odeslání“), tichý push (server a entitlement), režimy polohy nebo VoIP.

### 4.3 Rozhraní a typy (pseudokód, `shared/iosMain`)

```kotlin
// SI/pozadi/StavPoprediIos.kt [v2, O9]
internal class StavPoprediIos(zdroj: ZdrojStavuAplikace = UIKitStavAplikace) : StavPopredi
// začíná (false, false) – nečte applicationState v iOSApp.init (spuštění na pozadí se nesmí vyhodnotit jako popředí);
// didBecomeActive → (true, protectedDataAvailable); didEnterBackground → (false, false); pozorovatelé na hlavní frontě.
// [PR B, O8] Popředí mění jen didBecomeActive a didEnterBackground. willResignActive (Ovládací centrum, hovor, přepínač aplikací)
// jen vypne displej přes AktivitaAplikaceIos, bez změny popředí a bez nového 60min okna.

// SI/pozadi/DruhUlohy.kt
internal enum class DruhUlohy(val id: String, val spoustec: Spoustec, val limit: Duration) {
    OBNOVA("cz.ok3nko.pokladna.doslani", Spoustec.PLAN, 25.seconds),
    ZPRACOVANI("cz.ok3nko.pokladna.doslani-sit", Spoustec.SIT, 3.minutes),
}

internal interface PlanovacUlohIos {                       // tenká vrstva nad BGTaskScheduler (fake v testech)
    fun odesli(druh: DruhUlohy, nejdriveS: Long): Boolean  // submit; false + log W
    fun zrusVse()
}

// SI/pozadi/PlanovacBgTask.kt – PlanovacPozadi (SC/pozadi/PlanovacPozadi.kt:9-24)
internal class PlanovacBgTask(
    private val ulohy: PlanovacUlohIos,
    private val oznameni: OznameniEvidenceIos,
    private val povolene: Set<EetEnvironment>,             // jen PLNY a povolené (v release s produkcePovolena=false prázdné) [E8]
    private val tedS: () -> Long,
    private val logger: Logger?,
) : PlanovacPozadi
// naplanuj(p, d)       → p ∉ povolene → nic; jinak odesli(OBNOVA, d) a při d ≤ 60 s i ZPRACOVANI
// naplanujUpozorneni   → R7 (stejný čas → nic); zrusUpozorneni → zruší R7 i připomínky
// poStartu             → jen start procesu a jen při relace.ceka(p) (P7)
// poObnoveSite         → no-op
// znovuPoNeotevreni(p) → OBNOVA i ZPRACOVANI za 15 min; jen p ∈ povolene (K1)
// poDavce(stav)        → prázdná fronta: zruší připomínky (i po restartu procesu) [P8];
//                        jinak 40h termín = stav.nejstarsiCeka + 40 h (v minulosti → hned), 2h jen při odchodu (K2)

// SI/pozadi/DrzakDispleje.kt [v3, N1] – jediné místo, které nastavuje a obnovuje UIApplication.idleTimerDisabled
internal class DrzakDispleje(nastaveni: StateFlow<Boolean>, fronta: StateFlow<StavFronty?>, popredi: StateFlow<Popredi>, mono: () -> Long)
// idleTimerDisabled = nastaveni ∧ popredi.viditelne ∧ cekajici > 0 ∧ blokace = ∅ ∧ (mono − zapnutoOd) < 60 min
// jakákoli podmínka přestane platit → false (hlavní vlákno); strop 60 min se obnoví až dalším prodejem nebo návratem

// SI/pozadi/StavPozadiIos.kt + SC/pozadi/StavPozadi.kt [v2, O10]
internal enum class StavPozadi { DOSTUPNE, OMEZENE }
internal interface StavPozadiPlatformy { val stav: StateFlow<StavPozadi> }   // Koin; Android: konstanta DOSTUPNE
// iOS: backgroundRefreshStatus != Available || lowPowerModeEnabled → OMEZENE;
//      pozorovatelé UIApplicationBackgroundRefreshStatusDidChange, NSProcessInfoPowerStateDidChange (hlavní vlákno)
// [kap. 19] bez UIApplication (iOSApp.init běží před UIApplicationMain) je status neznámý = ne omezení;
//      přepočet i po UIApplicationDidFinishLaunching a při každém UIApplicationDidBecomeActive

internal fun zaregistrujUlohyPozadi()   // jednou za proces, obě id, i při Zablokovano
```

### 4.4 Info.plist a registrace (Q9 A)

```xml
<key>UIBackgroundModes</key>
<array><string>fetch</string><string>processing</string></array>
<key>BGTaskSchedulerPermittedIdentifiers</key>
<array><string>cz.ok3nko.pokladna.doslani</string><string>cz.ok3nko.pokladna.doslani-sit</string></array>
```

- Background Modes jsou jen klíč Info.plist, s Personal Team by měly fungovat [neověřeno].
- Apple: každý identifikátor musí mít handler a registrace musí skončit do konce `didFinishLaunching`. Druhá registrace aplikaci ukončí. Registrace je proto první příkaz `startPokladnaDi()` (`SI/di/PokladnaDi.ios.kt:41`, z `iOSApp.init`), s `AtomicBoolean`. Zda `App.init` běží včas, je [neověřeno], záloha je Q9 B.
- Handler se registruje i při `Zablokovano`. Při blokaci zavolá `zrusVse()` + `dokonci(false)`.
- Ladicí a vydaná aplikace mají plánovač každá zvlášť. iOS-B Info.plist nemění (`53` kap. 9 ř. 6).

### 4.5 Obsluha úlohy (pseudokód) [v2, D1, P4, E8; v3, K1, K4, O-2]

```kotlin
internal suspend fun obsluzUlohu(druh: DruhUlohy, uloha: DokonceniUlohy /* setTaskCompleted právě jednou */) {
    try {
        val zacatek = mono()
        val koin = KoinPlatform.getKoinOrNull()                                       // bez I/O
        if (koin?.getOrNull<StavStartu>() !is StavStartu.Povoleno) { planovacUloh.zrusVse(); uloha.dokonci(false); return }
        val relace = koin.get<RelaceDb>()
        val db = relace.jedinaPlna()
        if (db == null || db.prostredi !in povolene) { planovacUloh.zrusVse(); uloha.dokonci(false); return }   // E8
        if (chranenaDataDostupnaIos() == false) {                                     // O-2: končí jen false, null pokračuje
            planovac.znovuPoNeotevreni(db.prostredi); uloha.dokonci(true); return     // K1
        }
        when (val v = relace.otevriProPozadi(db, Zalozeni.NEZAKLADAT)) {
            is OtevreniVysledek.Ok -> {
                val zbyva = druh.limit - (mono() - zacatek)
                val r = v.core.fronta.zpracuj(druh.spoustec, zbyva)                   // přímo, ne RelaceDb.zpracuj [E1]
                planPoDavce(r)?.let { planovac.naplanuj(db.prostredi, it) }
                planovac.poDavce(v.core.fronta.stav.value)                            // připomínky (P8, K2)
                uloha.dokonci(true)
            }
            OtevreniVysledek.NedostupnaDoOdemceni, is OtevreniVysledek.ChybaIo -> {
                planovac.znovuPoNeotevreni(db.prostredi); uloha.dokonci(true)        // K1: tržba čeká, plán nezmizí
            }
            else -> uloha.dokonci(true)                     // trvalé stavy (poškozená DB, Chybi…) řeší UI v popředí
        }
    } finally {
        uloha.dokonciPokudNe(true)                          // K4: i při výjimce právě jedno setTaskCompleted
    }
}
// expirationHandler = { uloha.dokonci(false) }   – nic nerušit: invariant 3 (zrušení volajícího neruší dávku ani HTTP)
```

- **[PR B] Čerstvý stav a pořadí v obsluze:**
  - Po `zpracuj` se čte čerstvý stav `EetFronta.aktualniStav()` (core, aditivní), ne `stav.value`, které se přepočítává asynchronně (O1, K-D1). `poDavce`/`priOdchodu` při `!prepocteno` nic neruší.
  - Obsluha počká na oznámení (strop 3 s) před `dokonci` / `endBackgroundTask`.
  - `uloha.dokonceno` se kontroluje před sondou, otevřením DB i `zpracuj` (vypršení před začátkem dávky nic nespouští, O3); výjimka → znovu naplánovat (`znovuPoNeotevreni`, O4).
  - `casovacJadra`: N14 (jen při blokaci PODPIS) a konec backoffu tržby (`StavFronty.konecBackoffuTrzeb`, jen bez blokace) se plánují i na pozadí (O2).
  - `naplanujNejvyse`: kratší plán z core se nepřepíše (obdoba Androidu, O9).
  - `REZERVA_DAVKY_MS` je veřejná konstanta v core (O11, K-D4).
- **Znovu naplánovat bez DB (K1):** ve větvích sonda `false`, `NedostupnaDoOdemceni` a `ChybaIo` iOS požadavek spotřeboval a `core` bez otevřené DB nic nenaplánuje. Obsluha proto před `dokonci(true)` zadá OBNOVA i ZPRACOVANI za 15 min, jen pro povolenou PLNY DB. U trvalých stavů se znovu neplánuje (DB je třeba vyřešit v popředí).
- **Pořadí kontrol:** nejdřív Koin a povolená DB (bez I/O), pak sonda. Při blokaci nebo `NepovolenaDb` se tak úlohy zruší, ne znovu naplánují.

- **Vypršení (D1):** `job.cancel()` by z fronty odebral jen požadavek volajícího. Dávka i HTTP běží dál (`FrontaEet.kt:212-217`) a interní požadavky (`zaradit`, R27, N14) jsou bez limitu (`:220-230`). Obsluha proto při vypršení jen ohlásí dokončení a systém proces uspí. Rozběhnutý pokus se po probuzení dokončí (`PRIJATO`), nebo skončí `Prerusen`/`NEDORUCENO`. Další pokus má nové UUID a `prvni_zaslani=false`, duplicitu páruje FS (`26` D4). Nová výměna po limitu nezačne (`:424-429`).
- `planPoDavce` a `limitPro` jsou v `SA/pozadi/DoslaniWorker.kt:60-74`. Pro iOS se `planPoDavce` zkopíruje do `shared/iosMain` [D] (pět řádků; přesun by měnil Android bez užitku).
- **Odchod z aplikace:** `PokracovaniNaPozadi` volá `beginBackgroundTask`, pak `otevrena(p)?.fronta?.zpracuj(SIT|PLAN, limit)` a po návratu nebo vypršení `endBackgroundTask`. `PlanovacPopredi.odchodDoPozadi` beze změny plánuje pozadí za ≤ 60 s.

### 4.6 Upozornění obsluze

| Co | Kde | Text |
|---|---|---|
| R7 po 24 h | místní oznámení `eet-r7-PRODUKCE`, jen PRODUKCE | **stávající `notif_late_title` a `notif_late_text`** (počítá i `ODMITNUTA`) [v2, E3] |
| připomínka 2 h | `eet-pripominka-PRODUKCE`, 2 h od odchodu, jen `CEKA` bez blokace [E4] | „Některé tržby se ještě neodeslaly. Otevřete Pokladnu, až budete mít signál.“ |
| lhůta 40 h | `eet-lhuta-PRODUKCE`, termín `nejstarsiCeka + 40 h` (všechny `CEKA` včetně blokovaných, bez `ODMITNUTA`; v minulosti → hned) [E5; v3, K2] | „Lhůta pro odeslání tržeb do EET brzy vyprší. Otevřete Pokladnu.“ |
| výzva k aktualizaci | `eet-aktualizace-PRODUKCE`, hned, stálý termín 0 (`49` kap. 13) | `notif_update_title`, `notif_update_text` |
| oprávnění | `rememberOznameni` iOS: `requestAuthorization`, `getNotificationSettings`, `openNotificationSettingsURLString` | stávající texty |
| pozadí omezené (Q8 A) | pruh v Prodeji (`StavPozadi.OMEZENE` a čekající) | „Na pozadí se tržby neodesílají (vypnutá aktualizace na pozadí nebo úsporný režim). Nechte Pokladnu otevřenou, dokud se tržby neodešlou.“ |
| první nastavení a Nastavení (iOS) | karta | „iPhone odesílá tržby hlavně tehdy, když je Pokladna otevřená. Nezavírejte ji švihnutím, nechte zapnutou aktualizaci na pozadí a po výpadku signálu Pokladnu otevřete.“ |
| přepínač (Q22 A) | Nastavení, jen iOS | „Nezhasínat displej, dokud čekají tržby“ (výchozí vypnuto) a pod ním varování „Telefon se mezitím sám nezamkne. Nenechávejte ho bez dozoru.“ |

Oznámení nenesou částky ani čísla. Klepnutí otevře aplikaci a návrat do popředí spustí dávku.

**[PR B] Upřesnění realizace:**
- Termín oznámení je v `userInfo["termin"]`. Deduplikace platí pro čekající i doručená oznámení (R7 i lhůta), takže se stejný termín nezadává znovu (O7, K-D3).
- Lhůta 40 h se zadává jen do `nejstarsiCeka + 48 h`; po 48 h zůstává jen R7.
- Připomínka 2 h se ruší i při blokaci (K-D2).
- V PRODUKCI běží při odchodu krátký `beginBackgroundTask` jen kvůli oznámením.

### 4.6a Přepínač „Nezhasínat displej“ (Q22 A) [v3, N1]

- **Proč hlídaný:** dokud je displej zapnutý, telefon se sám nezamkne. Na stánku bez dozoru je zámek telefonu jediná ochrana, protože PIN aplikace je odložený.
- **Kdy platí:** `idleTimerDisabled = true` jen tehdy, když platí současně:
  - přepínač je zapnutý;
  - aplikace je v popředí;
  - čekají tržby `CEKA`;
  - fronta není blokovaná;
  - od zapnutí neuplynulo 60 min.
- **Kdy se sám vypne:** jakmile kterákoli podmínka přestane platit, tedy při prázdné frontě, odchodu na pozadí, blokaci nebo po 60 min. Po 60 min se znovu zapne až dalším prodejem nebo návratem do popředí.
- **Jediné místo:** `DrzakDispleje` (4.3) hodnotu nastavuje i obnovuje, jinde se `idleTimerDisabled` nesmí měnit (koder ověří grepem).
- **Výchozí stav:** vypnuto.
- **[PR B] Okno 60 min** se nuluje jen při návratu do popředí, zapnutí volby a novém prodeji (nárůst čekajících po stropu nebo z prázdné fronty). Blokace, zavřená fronta a `willResignActive` displej jen vypnou, okno nenulují (S3).
- **[PR B] Úložiště volby:** `displej.nezhasinat` je v DB `nastaveni` (ne soubor; kvůli Z12b), platí pro každou DB zvlášť a obnoví se zálohou (`ZnameKliceNastaveni`, PRESNE). Přijato; varování pod přepínačem je trvale vidět (S4, O12).
- **Testy:** `DrzakDisplejeTest` (fake `UIApplication`): každá podmínka zvlášť, prázdná fronta → `false`, blokace → `false`, pozadí → `false`, 60 min (virtuální čas) → `false`.

### 4.7 Pravidla EET (beze změny) [v2]

Dávku na pozadí dělá stejný `fronta.zpracuj`. `<v4:Data>` se nemění, opakování dostane nové `uuid_zpravy`, nový `dat_odesl` a `prvni_zaslani=false`, podepisuje se až při odeslání a timeout je `max(mezní doba, 10 s)`. Platforma dávku ani HTTP nikdy neruší (invariant 3). Přerušení uspáním procesu je `Prerusen`/`NEDORUCENO`. Žádná platformní vrstva neodesílá zprávu sama.

### 4.8 Rizika

- Úloha se nemusí spustit vůbec. Řeší to Q22, oznámení a pruhy.
- **Falešná blokace PODPIS po uspání [D1, přijato]:** když systém proces uspí během podpisu, `PodpisProcesu` po probuzení vyprší (10 s). Výsledkem je chyba podpisu, blokace `PODPIS` a automatický pokus N14 po 15 min (`VyhodnoceniBlokaci.kt:126`). Tržba čeká, pruh blokace se ukáže až do dalšího úspěchu. Přijímá se, protože podpis trvá milisekundy a okno je malé.
- Zapomenuté `setTaskCompleted` nebo dvojí registrace: `DokonceniUlohy` „právě jednou“ a `AtomicBoolean`, obojí s testy.
- Oznámení R7 se může doručit těsně po doslání (malé okno, ruší ho `core`).
- **[PR B, jen zápis]** Smazané doručené oznámení se po restartu procesu ozve znovu nejvýš jednou za proces (termín nemá trvalou paměť).
- **[PR B, jen zápis]** Koin kontext `null` = `zrusVse` (teoretické; `startPokladnaDi` běží v `App.init` synchronně).
- **[PR B, přijato]** `ZPRACOVANI` (SIT) se zadává při každém `naplanuj(d ≤ 60 s)`, tedy zrušení backoffu bez změny sítě.
- **[PR B]** Rozpočet `OBNOVA` (25 s) je těsný: `zpracuj` + čerstvý stav + oznámení proti ~30 s systému. Vypršení nic nerozbije (invariant 3), mohou se jen ztratit oznámení.
- **[PR B]** Znovuotevření DB na pozadí a okno displeje: souběh se řídí stavem popředí a `DrzakDispleje`, viz 4.6a.
- Teoretické (jen zápis): výpis `terminateWithUnhandledException` do stderr, snímek přepínače aplikací s UI, access group stejného týmu.

### 4.9 Testy

- **Simulátor:**
  - `PlanovacBgTaskTest`: parametry `odesli`, PG bez oznámení, `p ∉ povolene` → nic, zrušení R7 i připomínek, `poStartu` jen při `ceka`; **termín 40 h z `nejstarsiCeka` (včetně blokované tržby, bez `ODMITNUTA`, v minulosti → hned)** [K2].
  - `ObsluhaUlohyTest`:
    - sonda `false` → `dokonci(true)` bez otevření **a znovu naplánované OBNOVA i ZPRACOVANI** [K1];
    - sonda `null` → pokračuje do otevření [O-2];
    - `NedostupnaDoOdemceni` a `ChybaIo` → znovu naplánováno a `dokonci(true)` [K1];
    - výjimka uvnitř → `setTaskCompleted` právě jednou [K4];
    - blokace a `NepovolenaDb` → `zrusVse` + `dokonci(false)`, nic se neplánuje;
    - **vypršení → `dokonci(false)` jednou, dávka běží dál, pokus se dokončí nebo skončí `PRERUSENO`, další pokus má nové UUID** [D1];
    - spouštěč a limit podle druhu.
  - **`limit OBNOVA ≥ MAX_TIMEOUT_MS + REZERVA_MS`** [D2].
  - `PokracovaniNaPozadiTest`: `SIT` jen po přechodu sítě na `satisfied` od posledního pokusu, jinak `PLAN` [O-3].
  - `DrzakDisplejeTest` (kap. 4.6a) [N1].
  - `StavPoprediIosTest`: výchozí `(false, false)`, **spuštění na pozadí → `prvniPopredi` se nevolá** [O9].
  - `StavPozadiIosTest`: změna stavu → nová hodnota.
  - `RegistraceUlohTest`: druhé volání nic; id v kódu = Info.plist (test nebo skript v `tools/ci`).
- **iPhone:** kap. 12 kroky 5–11.

## 5. Ochrana souborů a vyloučení ze zálohy

### 5.1 Soubory aplikace

| Soubor | Kde | Třída | Záloha | Kdo |
|---|---|---|---|---|
| adresář DB | `Application Support/pokladna` | CUFUA (`UpravySouboruIos.kt:87-94`) | **dnes se zálohuje** → vyloučit | 52 |
| `.db`, `-wal`, `-shm`, `-journal` | tamtéž | výchozí → explicitně CUFUA | adresář | 52 |
| snímky, příznak, `ObnovaTmp` | tamtéž | CUFUA; `ObnovaTmp` přes helper (5.2) | adresář | 52 / iOS-B |
| logy, `pad.txt` | `Application Support/logs` | CUFUA | vyloučeno | hotovo |
| sonda | `Application Support/sonda-ochrany` | CUFUA | vyloučená | 52 |
| profil tiskárny | `Application Support/tiskarna.cfg` | CUFUA | vyloučený | iOS-B (`53` B2) |
| kopie exportu a zálohy | `tmp/export-csv` | `Complete` | tmp se nezálohuje | iOS-B (`53` Q6) |
| PDF účtenek | `tmp/uctenky` | `Complete` | tmp | iOS-B |
| export logu | `tmp/export-logu` | výchozí | tmp | beze změny |
| Keychain | – | `AfterFirstUnlockThisDeviceOnly` | jen totéž zařízení | 52 |

Aplikace nepoužívá `NSUserDefaults` ani `Documents`. Bez kódu zámku na zařízení ochrana dat neplatí (teoretické).

### 5.2 Návrh (Q10 A, Q11 A) [v2]

```kotlin
// CI/db/OchranaSouboruIos.kt
internal object OchranaSouboruIos {
    fun zajistiAdresar(adresar: String): List<Problem>   // CUFUA + vyloučení ze zálohy, idempotentní
    fun zajistiSoubory(adresar: String): List<Problem>   // volá i zajistiAdresar; db, -wal, -shm, -journal, snímky, příznak
    /** Helper pro nové soubory v adresáři DB (iOS-B `zapisProudove`, O7a): po open(O_CREAT|O_EXCL), před prvním write. */
    fun nastavTridu(cesta: String)                       // setAttributes CUFUA; chyba → ChybaSouboruException
}
internal enum class Problem { ADRESAR_ZALOHA, ADRESAR_TRIDA, SOUBOR_TRIDA }   // log jen druh a počet
```

- **Kdy [v2, O6]:**
  - `zajistiAdresar` v `ulozisteDb()`, pokud adresář existuje;
  - **`zajistiSoubory` po každém otevření driveru** (`IosDriverFactory.kt:56-59`), tedy i po prvním založení adresáře v `OtevreniDb` kroku 1b. Nový adresář je vyloučený ze zálohy hned po prvním otevření, ne až při dalším startu.
- Alternativa pro iOS-B: `open_dprotected_np(…, PROTECTION_CLASS_C, …)` [neověřeno, dostupnost v `platform.posix`]. Doporučuje se `nastavTridu`.
- `UpravySouboruIos.kt` se nemění (patří iOS-B).
- Neopravitelné `SOUBOR_TRIDA` → log W, Diagnostika a příznak, podle kterého sonda v tomto běhu vrací `null` (3.4).

### 5.3 Entitlement a bezplatný podpis

- Apple: neoznačená data aplikací mají výchozí třídu „Protected Until First User Authentication“. Entitlement by nastavil totéž.
- Dostupnost entitlementu Data Protection pro Personal Team je [neověřeno]. Projekt dál nemá `.entitlements`.

### 5.4 Trvanlivost: `fullfsync` (Q21) [v2, O5]

`synchronous = FULL` na iOS zapisuje přes `fsync`, který nemusí vyprázdnit cache disku. `PRAGMA fullfsync = ON` (a `checkpoint_fullfsync = ON` pro WAL) používá `F_FULLFSYNC`. Návrh: měření podle Q21 A na iPhonu v PR A. Pokud se zapne, pragmy se nastaví v `IosDriverFactory.obnovPragmy` a při otevření každého spojení se zpětným čtením (vzor R15). Výsledek měření patří do `09`, rozhodnutí do `16` O4. Snímky a příznak už `F_FULLFSYNC` používají (`UpravySouboruIos.kt:198-207`).

**Rozhodnutí 26. 12. 2026 (autor): Q21 B, zapnout bez měření** (trvanlivost před rychlostí; zpomalení prodeje ověří autor běžným prodejem). `fix/ios-fullfsync`: pragmy na každém spojení přes hák SQLiteru `onCreateConnection` (zápis i čtení), v `obnovPragmy` a v `DriverObnovyIos`; zpětné čtení na zapisujícím spojení při otevření i v každé zápisové transakci (`DriverFactory.ocekavanePragmy`, `PragmyDb.FULLFSYNC`). `16` O4 uzavřeno.

### 5.5 Testy

- **Simulátor:**
  - `OchranaSouboruIosTest`: `NSFileProtectionKey == CUFUA` u `.db`, `-wal` a `-shm`; **nový adresář → po prvním otevření `NSURLIsExcludedFromBackupKey == true`** [O6]; `nastavTridu` na prázdném souboru.
  - `SondaOchranyIosTest`: `true`, při `SOUBOR_TRIDA` `null`.
- **iPhone:** kap. 12 kroky 3–4.

## 6. Pojistka prostředí a bezplatný podpis

### 6.1 Kód

`VstupyPojistky.ios.kt:14-28` se nemění. Debug (`cz.ok3nko.pokladna.debug`) = PLAYGROUND, release (`cz.ok3nko.pokladna`) = PRODUKCE, na iOS zakázaná. **[v2, B3]** Od PR A je `produkcni = true`, takže PRODUKCI drží zavřenou jen `produkcePovolena = false` (přesun do `PlatformaPozadi.ios.kt`). PR A proto přidá test na simulátoru: `platformaPozadi().produkcePovolena == false` a `RelaceDb` pro PRODUKCI → `NepovolenaDb` (slib `32` ř. 780).

### 6.2 Bezplatný podpis (Personal Team)

| Oblast | Důsledek | Jistota |
|---|---|---|
| profil | 7 dní, pak aplikace nejde spustit do nového spuštění z Xcode (data zůstanou) | známé |
| podpis | vždy „Apple Development“, `get-task-allow = true` i v Release | ano |
| Vývojářský režim | nutný (iOS 16+) | ano |
| počet aplikací | nejvýš 3 na zařízení (Debug + Release = 2) | známé |
| Background Modes, BGTask | jen Info.plist | [neověřeno], krok 7 |
| místní oznámení | bez entitlementu | ano |
| Data Protection entitlement | nepotřebujeme | [neověřeno] |
| `keychain-access-groups` | výchozí `TEAMID.bundleID` | ano |
| změna týmu | Keychain nedostupný | [neověřeno] instalace |

### 6.3 P5 a PRODUKCE (Q12 A, Q13 A)

- Do PR C platí `27` P5 A, ladit jde jen PLAYGROUND.
- **PR C [v2, B4]:** i s ADP má „Run Release“ z Xcode `get-task-allow`. PR C proto zablokuje PRODUKCI, pokud `embedded.mobileprovision` obsahuje `get-task-allow = true` (chybová obrazovka pojistky, nový kód). Buildy z App Storu a TestFlightu `embedded.mobileprovision` s tímto příznakem nemají [neověřeno, ověří PR C]. Zapsat do `27` P5 a `SECURITY.md`.
- Přepnutí `produkcePovolena` posuzuje bezpecak (BZ-16).

### 6.4 Ruční checklist (`11`, iPhone)

Run Debug → Domů (PG, diagnostika) · Run Release → karta „Evidence neběží“, bez DB (Download Container) · P5 a P6 dočasnými větvemi · **`codesign -d --entitlements - <app>` u Debug i Release:** žádný zástupný znak v `keychain-access-groups`, zapsat stav `get-task-allow` [v2, B7].

## 7. Zápis pádu (Q14 A)

```kotlin
// SI/log/ZachytPaduIos.kt – vzor SA/log/ZachytPadu.kt
internal fun zapniZachytPaduIos(adresarLogu: String, logger: Logger, verze: String) {
    val zaznam = ZaznamPadu(adresarLogu)          // CC/log/ZaznamPadu.kt, beze změny
    prevezmiPadIos(zaznam, logger)                // kopie prevezmiPad (Android beze změny) [D]
    val zapsano = AtomicInt(0)
    var predchozi: ReportUnhandledExceptionHook? = null
    predchozi = setUnhandledExceptionHook { e ->
        try { if (zapsano.compareAndSet(0, 1)) zaznam.zapis(popisPaduIos(e, tedMs(), verze)) } catch (_: Throwable) {}
        predchozi?.invoke(e)
        terminateWithUnhandledException(e)
    }
}
// popisPaduIos: cas, verze; „vyjimka=“/„pricina=“ + PuvodChyby.maska(e::class.qualifiedName ?: "?");
// nejvýš 20 rámců z getStackTrace(): jen token „kfun:…“, bez adres, cest (/Users/<jméno>/…) a názvu binárky
```

Volá se z `inicializujLogovani` (`SI/log/Logovani.ios.kt:53-65`). Neodchytí ObjC, nativní pády ani `fatalError`. Text výjimky se nezapisuje. iOS-B nedovolí výjimkám Kotlinu projít bloky Objective-C (`53` kap. 9 ř. 8). **Testy:** `ZachytPaduIosTest` (bez zprávy, bez `/`, ≤ 20 rámců, řetěz příčin, převzetí a smazání `pad.txt`). Háček samotný se ověří ručně (krok 12).

## 8. Hodiny a verze

**Verzi aplikace nedělá PR D.** Podle rozhodnutí autora (`53` Q13, 24. 12. 2026) ji dělá iOS-B v PR B1b (větev `feat/ios-soubory`), včetně `TODO` v `SI/di/PlatformaPozadi.ios.kt`. Řádek „verze“ níže zůstává jako podklad pro B1b.

| Položka | Dnes | Návrh |
|---|---|---|
| verze (→ B1b) | konstanta `1` (`PokladnaDi.ios.kt:27-29, 74`) | `verzeZRetezce(CFBundleShortVersionString)` = `MAJOR*10000+MINOR*100+PATCH`; neplatná → výjimka uvnitř otevření (jako Android). `CFBundleVersion` je podle `Config.xcconfig:19-20` stejná hodnota a hlídá ji `check-version.sh`, takže `53` kap. 9 ř. 10 („`CFBundleVersion`“) se tím sjednotí [v2, O7d]. **Přechod 1 → skutečná verze uvolní blokace vázané na verzi (`SYSTEMOVA`, `ODPOVED_PROSTREDI`); týká se jen PG** [v2, P11] |
| monotónní čas | `CLOCK_MONOTONIC_RAW`, `false` | Q15 C (25. 12.): beze změny `CLOCK_MONOTONIC_RAW`; příznak `false` do pilotu. [ODCHYLKA] `32` ř. 57 („hodiny iOS s příznakem `true`“) → upravit `32` [v2, E6] |
| přepočet času | dnes nenastane (konstantní popředí) | skutečný `StavPoprediIos` + `NSSystemClockDidChangeNotification` → `prepocitejCas()` [D]. Dokud je příznak spánku `false`, `core` z kotvy neextrapoluje, takže přepočet pásmo ani blokaci nezmění. Účinný bude až po zapnutí příznaku |
| nastavení času | `SpousteciNastaveniIos` jen návod | beze změny |

## 9. Zkušební režim na iOS (jen varianty, Q16)

| | A: v první verzi ne (doporučeno) | B: restart se značkou | C: přepnutí grafu | D: samostatná aplikace |
|---|---|---|---|---|
| Princip | `PrepinacNedostupny` | „příští start = zkouška“; obsluha aplikaci zavře a otevře (programový restart iOS nedovoluje) | zavřít ostré jádro, vyměnit moduly Koinu | třetí bundle ID |
| Ostré tržby během zkoušky | – | neodesílají se (BGTask ve zkoušce bez práce), zkouška jen bez čekajících | neodesílají se | odesílají se |
| R22 | beze změny | beze změny | **mění se** | beze změny |
| Riziko záměny | – | střední | vysoké | nízké |
| Cena | 0 | střední | vysoká | vysoká (ADP, dvojí vydávání) |
| App Store (pravidlo 2.1, ukázkový režim) | řešit s ADP | splní | splní | splní |

## 10. Překryv s iOS-B a změny mimo `iosMain`

### 10.1 Překryv s iOS-B (srovnáno s `53` kap. 9) [v2, O7]

| # `53` | Soubor / oblast | Dohoda |
|---|---|---|
| 1 | `SI/di/PokladnaDi.ios.kt` | `platformaPozadi()` a `StavPoprediIos` přesunout do nového `SI/di/PlatformaPozadi.ios.kt`. `PokladnaDi.ios.kt` dostane jen volání registrace úloh. iOS-B přidává `ModulSouboruIos.kt` a `ModulTiskuIos.kt` přes `includes`. Kdo sloučí druhý, ten rebasuje |
| 2 | ochrana v adresáři DB | politika patří 52 (CUFUA). **Helper `OchranaSouboruIos.nastavTridu(cesta)`** použije iOS-B v `zapisProudove` po `open(O_CREAT\|O_EXCL)`. `zajistiSoubory` při dalším otevření pokryje i obnovené soubory. Chyba `nastavTridu` je `ChybaSouboruException` a iOS-B ji obslouží jako ostatní chyby `zapisProudove` (`close` a úklid `ObnovaTmp`) [v3, O-6] |
| 3 | `tmp/export-csv` `Complete` | 52 jen zapíše do přehledu (5.1, `PRIVACY.md`) |
| 4 | trezor | obnova zapisuje značku a stav řady jen přes `ZarizeniTrezor` do služby prostředí obnovované DB (2.3). Plný průchod se skutečným trezorem až po merge PR A (`53` Q3) |
| 5 | BGTask | záloha a obnova běží v popředí, souběh řeší zámky `core` |
| 6 | `A/iosApp/Info.plist` | iOS-B ho nemění, 52 přidá klíče BGTask. **Nepřidávat `UIFileSharingEnabled` ani `LSSupportsOpeningDocumentsInPlace`** |
| 7 | `iOSApp.swift`, `ContentView.swift` | 52 je nemění (Q9 A). Změna oproti `53` ř. 378, kde se počítá s registrací ve Swiftu: registrace je v Kotlinu |
| 8 | háček pádu | iOS-B nedovolí výjimkám projít bloky ObjC |
| 9 | `PrivacyInfo.xcprivacy` | samostatný úkol fáze vydání, **checklist PR C** (B11): `stat`/`fstat`, časové značky souborů (C617.1), `NSFileSystemFreeSize` (E174.1), případně uptime/boot time podle Q15 |
| 10 | verze | zdroj `CFBundleShortVersionString` (= `CFBundleVersion`), `53` ř. 372 a 381 sjednotit při rebase |
| 11 | klíč | iOS-B jen předá bajty `.p12` |
| – | `CI/db/UpravySouboruIos.kt`, `UlozisteIos.kt` | 52 `UpravySouboruIos.kt` nemění, do `UlozisteIos.kt` přidá jedno volání |
| – | `EI/crypto/*` | 52 přidá jen nový `PolozkyKeychainu.ios.kt` |
| – | `SC/di/ModulyProstredi.kt` | jedno pole s výchozí hodnotou |

### 10.2 Změny mimo `iosMain`/`iosApp` (zdůvodnění)

| Změna | Proč |
|---|---|
| `core/build.gradle.kts` + `core/simulator-test.entitlements` (jiné testovací ID než `eet`) | kontrakt nad Keychainem simulátoru [MERGE A]; vzor `eet` |
| `tools/ci/kontrola-klice.sh` + samotest: výjimka Q19 | čtení dat trezoru; **jen se souhlasem autora** |
| **Q2 B:** `CC/platform/FormatTrezoru.kt` + `CA/platform/SouborTrezoru.android.kt` jen I/O + zlaté vzorky | jedna implementace pravidel řady |
| `CC/platform/Platforma.kt` – KDoc | iOS úložiště, `prechodneKody`, výjimka `odlozVadnyStav` (Q4) |
| `SC/di/ModulyProstredi.kt` – `PlatformaPozadi.chranenaDataDostupna = { null }` | sonda (Q5); Android předá `null` |
| `SC/pozadi/StavPozadi.kt` (rozhraní + Android konstanta) a ViewModely Prodeje a Nastavení | Q8 A jako `StateFlow` (MVVM) |
| `CC/fronta/EetFronta.kt` – aditivní pole `StavFronty.nejstarsiCeka: Long? = null`, plní `PrepocetStavu` z již počítaného `souhrnCeka.nejstarsi` [v3, K2] | termín 40 h jen z tržeb `CEKA` (bez `ODMITNUTA`); bez změny SQL a schématu; Android pole nepoužije |
| přepínač displeje (Q22 A): uložení volby v nastavení pokladny (`core` `nastaveni`), nebo pokud allowlist klíčů vyžaduje změnu DDL, v souboru `Application Support` (CUFUA, vyloučený ze zálohy); koder ověří a vybere bez změny schématu [v3, N1] | volba musí přežít restart |
| `SC/pozadi/PlanovacPozadi.kt` – KDoc | iOS: BGTaskScheduler |
| `shared/src/commonMain/composeResources/values/*.xml` | texty z 4.6 |
| docs, `PRIVACY.md`, `SECURITY.md` (kap. 14) | soulad |

`RelaceDb.zpracuj` se nemění: obsluha volá `otevrena(p)?.fronta?.zpracuj(s, limit)` (E1). Schéma DB se nemění a nepřibývá závislost.

## 11. Rozdělení na PR a checklist kodera (Q18 A) [v2]

| PR | Větev | Obsah | Závisí na | Koder | Agenti |
|---|---|---|---|---|---|
| **A** | `feat/ios-platforma` | 2, 3.4, 5, 6.1 test | Q19 (souhlas s CI) | **opus** | oponent, bezpecak, kontrolor-eet, tester |
| **B** | `feat/ios-pozadi` | 4 | A | sonnet; obsluhu úlohy a vypršení testuje opus | oponent, bezpecak, kontrolor-eet, tester, designer (texty) |
| **D** | `feat/ios-pad-verze` | 7, 8 (bez verze, ta je v B1b) | A (soubor `PlatformaPozadi.ios.kt`) | sonnet | oponent, bezpecak (log), tester |
| **C** | `feat/ios-produkce` | 6.3, Q22, PrivacyInfo | A, B, D, ruční kap. 12, ADP, Q12, Q22 | sonnet | bezpecak povinně, kontrolor-eet |

**Checklist PR A**

- [x] `KeychainTrezoru` (CI), `PolozkyKeychainu.ios.kt` (EI, zúžené), most; výjimka K2 a samotest (Q19)
- [x] `FormatTrezoru` v `core/commonMain`, Android jen I/O, zlaté vzorky, `FormatTrezoruTest` (Q2 B)
- [x] `IosZarizeniTrezor` podle 2.1–2.3, `TrezorProcesuIos`; log bez UUID a dat
- [x] `IosTrezorKontraktTest` + fake případy; testy adaptéru v `eet/iosTest`; `core/build.gradle.kts` + entitlements
- [x] `chranenaDataDostupnaIos()`, `PlatformaPozadi.chranenaDataDostupna`, předání do `OtevreniParametry`
- [x] `OchranaSouboruIos` (+ `nastavTridu`), volání v `ulozisteDb()` a po otevření driveru; testy včetně nového adresáře
- [x] (26. 12. 2026, `fix/ios-fullfsync`) `fullfsync` (Q21): zapnuto bez měření (Q21 B), pragmy se zpětným čtením, `16` O4 (kap. 5.4)
- [x] `platformaPozadi()` → `SI/di/PlatformaPozadi.ios.kt`, trezor `zarizeniTrezor()`; **test `produkcePovolena == false` a `NepovolenaDb`** (B3)
- [x] `tools/claude/gradle.sh :eet:iosSimulatorArm64Test :core:iosSimulatorArm64Test :shared:iosSimulatorArm64Test --rerun`, `:core:jvmTest`, `:eet:jvmTest`, `:shared:testAndroidHostTest`, `:core:connectedAndroidDeviceTest` (API 31 a 35, Q2 B), `:androidApp:assembleDebug`; Xcode build pro simulátor; `tools/ci/kontrola-klice.sh [--samotest]`, `kontrola-prostredi.sh`, `kontrola-site.sh`, `kontrola-sql.sh`
- [ ] iPhone 26. 12. 2026 (`09` kap. 13), zčásti: krok 1 bez S10 (odloženo, `54` B-iOS-3); krok 2 jen ukončení aplikace a restart v kontraktu C0, prodej po restartu a varianta REF/DATA [B8] nezapsané; krok 3 jen z logu (třídy souborů v Diagnostice ne); krok 4 neověřitelný (záloha iCloud na telefonu vypnutá, zůstává `54` B-iOS-5); krok 9 vynechán, přijaté riziko (`54` B-iOS-6)

**Checklist PR B** (v `main`, #170, 24. 12. 2026)

- [x] `StavPoprediIos` (start `(false, false)`), `StavPozadiIos`, `PlanovacUlohIos`, `PlanovacBgTask` (`povolene`, `znovuPoNeotevreni`, `poDavce`), `DruhUlohy` (25 s / 3 min, SIT), registrace, `obsluzUlohu` (pořadí kontrol, sonda končí jen `false`, K1, E8, vypršení bez rušení, `try/finally`), `DokonceniUlohy` (`dokonciPokudNe`)
- [x] `StavFronty.nejstarsiCeka` v `core` (kontrolor-eet), termín 40 h podle K2
- [x] `DrzakDispleje` jako jediné místo `idleTimerDisabled` (4.6a), volba přepínače, varování
- [x] `PokracovaniNaPozadi`, `SitIos` (jen popředí), pozorovatel `ProtectedDataDidBecomeAvailable` (P6)
- [x] `Oznameni.ios.kt`, `OznameniEvidenceIos` (R7 s `notif_late_*`, 2 h, 40 h, zrušení po prázdné frontě)
- [x] Info.plist, shoda id; texty, pruh a karta (Q8), přepínač displeje (Q22 A)
- [x] testy z 4.9; host testy Androidu zelené
- [ ] iPhone kroky 5–11, 15, 16 (čekají na ruční test)

**Checklist PR D** (implementováno ve větvi `feat/ios-pad-verze`, 24. 12. 2026, nesloučeno)

- [x] `ZachytPaduIos` + zapnutí, test bez cest
- [x] `CLOCK_MONOTONIC_RAW` (Q15 C); `NSSystemClockDidChangeNotification`
- verze aplikace (`verzeZRetezce` / `kodVerze` + test): **přesunuto do iOS-B, PR B1b** (`53` Q13, autor 24. 12. 2026)
- [ ] iPhone kroky 12–13 (čekají na ruční test)

**Checklist PR C**

- [ ] souhlas autora s Q22, zápis do `26` a `04` kap. 7.1; ADP, obě App ID, TestFlight
- [ ] blokace PRODUKCE při `get-task-allow = true` (B4), `27` P5, `SECURITY.md`. Pravidla detekce [v3, N5]: `embedded.mobileprovision` chybí = v pořádku (App Store); existuje, ale nejde přečíst nebo v něm není plist = fail-closed (blokace P5); `get-task-allow = true` = blokace
- [ ] **rozhodnutí o návratu ke stavu ze zálohy (kap. 2.5, K1/D4):** (a) povinná otázka onboardingu na dříve použitá Z (`24` ř. ~913), nebo (b) volba Z po iOS `NOVA_DB`/`CIZI_ZNACKA` jako neúplná s výslovným potvrzením (K3 A); rozhodne autor
- [ ] **kontrakt stavu řady na iPhonu** (Q20 B, PRODUKCE/TestFlight) [MERGE]. Nejdřív navrhnout, jak ho spustit (např. balíček XCTest s testy z Kotlinu na Personal Team, testovací služba mimo produkční API) [v3, N4]
- [ ] **S10 povinně** (TLS, proxy/user CA) [B9]; S9
- [ ] **B-2 v PRODUKCI na iPhonu:** ověření podpisu odpovědi přes iOS `overRsa` (`EI/crypto/ZamekKlicu.ios.kt:42`), `PODPIS_NEOVEREN` vede na `CEKA` [E9]
- [ ] entitlements v `tools/release/check-bundle-id.sh`; kontrola `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace` v CI, nebo výslovné odložení autorem [B7]
- [ ] **[z PR D]** symboly v záznamu pádu z archivovaného buildu: vypnout odstranění symbolů, nebo zapisovat offsety rámců a UUID binárky pro dSYM (kap. 18, bod 5)
- [ ] `PrivacyInfo.xcprivacy` [B11, P10]
- [ ] `PRIVACY.md`: klíč i DER certifikátu (DIČ, CN) přežijí odinstalaci, doporučit před odinstalací odebrat certifikát v aplikaci (ověřit, že akce existuje) [B10]
- [ ] `produkcePovolena = true` (bezpecak)
- [ ] **[z PR B]** `rememberOznameni` na iOS zůstává `NEPODPOROVANO`, dokud není `produkcePovolena = true`; zapne se v PR C
- [ ] **[z PR B]** karta „Aktualizace na pozadí“ a přepínač displeje se v iOS release s `produkcePovolena = false` ukazují, i když se DB neotevře; posoudit v PR C (O13)

## 12. Ruční postup na iPhonu (osnova)

Osobní iPhone 16 Pro autora, **jen nedestruktivně**: `cz.ok3nko.pokladna.debug`, PLAYGROUND, Personal Team. Aplikaci nemazat a nepřeinstalovávat s jiným týmem. Výsledky do `09`.

1. **Příprava:** Vývojářský režim, Run (Debug), onboarding PG, import PG `.p12` (S2, S3; iOS-B), prodej → POK (S4). S9 a S10 lze už tady, **S10 je povinné před PR C** [B9].
2. **Keychain:** ukončit a spustit aplikaci → klíč i značka nalezené; restart telefonu → odemknout → prodej → POK. **Zapsat použitou variantu zápisu klíče (REF/DATA) z Diagnostiky nebo logu** [B8].
3. **Ochrana souborů:** v logu „ochrana: … v pořádku, záloha=vyloučeno“; v Diagnostice třídy souborů.
4. **Záloha:** Nastavení › [jméno] › iCloud › Spravovat úložiště › Zálohy: Pokladna ≈ 0 kB.
5. **Popředí:** režim letadlo → prodej → Domů → vypnout režim letadlo → otevřít → `POPREDI` → POK. **R27:** dva prodeje offline, pak síť a třetí prodej → POK u všech.
6. **Odchod z aplikace:** prodej offline → zapnout síť → hned Domů → dávka `SIT` do 30 s → POK.
7. **S8 zamčený:** tržba čeká → zamknout → síť z Ovládacího centra → v Xcode `e -l objc -- (void)[[BGTaskScheduler sharedScheduler] _simulateLaunchForTaskWithIdentifier:@"cz.ok3nko.pokladna.doslani"]` → POK. Totéž pro `…doslani-sit`. Krok ověří i BGTask s Personal Team.
8. **Vypršení:** během úlohy `_simulateExpirationForTaskWithIdentifier` → úloha hlásí konec, pokus se dokončí po probuzení nebo `PRERUSENO`, další má nové UUID.
9. **Před prvním odemčením:** tržba čeká → restart → neodemykat ≥ 30 min → odemknout → v logu buď úloha neproběhla (zapsat), nebo sonda `false` bez změny DB a se znovu naplánovanou úlohou (K1); po odemčení POK.
10. **Oznámení:** dialog oprávnění; R7, 2 h a 40 h jsou jen PRODUKCE (v PG nic), doručení se ověří v PR C.
11. **Síť v popředí:** vypnout a zapnout Wi-Fi → `SIT` nejvýš 1× za 30 s.
12. **Pád (PR D):** dočasná větev s vynuceným pádem → další start: „předchozí běh skončil pádem“, bez `/Users/` a bez textu.
13. **Hodiny (PR D):** zamknout ≥ 5 min, Δmono vs. Δreal do `09`. Měřit oba zdroje, `CLOCK_MONOTONIC_RAW` (aplikace) i `CLOCK_MONOTONIC` (kap. 18, bod 6, Q15 C). Před zapnutím příznaku `monotonicVcetneSpanku` navíc ověřit, že ruční posun hodin monotónní čas nezmění.
14. **Pojistka:** kap. 6.4 včetně `codesign`.
15. **Pozadí omezené:** vypnout Aktualizaci na pozadí, nebo zapnout úsporný režim → s čekající tržbou se pruh objeví a po zapnutí zmizí.
16. **Přepínač displeje (PR B):** zapnout, tržba offline → displej nezhasne; zapnout síť → po odeslání zhasne podle systému; Domů → přepínač přestane platit.
17. **fullfsync (Q21):** dočasná větev s měřením 100 prodejů s pragmou a bez ní.

**Simulátor automaticky:** trezor, formát, adaptér, ochrana, sonda, plánovač, obsluha úloh, popředí, stav pozadí, registrace, verze, popis pádu, `produkcePovolena`. **Jen ručně:** skutečné BGTask, vynucení ochrany dat, před prvním odemčením, doručení oznámení, spánek, záloha iCloud, fullfsync, kontrakt na iPhonu (PR C).

## 13. Nejistá fakta a zdroje

| # | Fakt | Stav | Jak ověřit |
|---|---|---|---|
| N1 | Personal Team smí Background Modes a BGTask | pravděpodobně ano (jen Info.plist; DTS) | krok 7 |
| N2 | Personal Team smí entitlement Data Protection | neznámo, nepotřebujeme | Xcode |
| N3 | `App.init` běží před koncem `didFinishLaunching` | běžná praxe | krok 7 |
| N4 | `submit` na simulátoru selže | podle zkušeností; ladicí spuštění „jen na zařízení“ (doloženo) | log |
| N5 | iOS spouští BGTask před prvním odemčením | neznámo, návrh funguje v obou případech | krok 9 |
| N6 | soubory SQLite dědí třídu z adresáře | nedokumentováno, řeší se explicitně | test |
| N7 | vyloučení adresáře platí pro obsah; Rychlý start | QA1719; Rychlý start neověřen | krok 4 |
| N8 | Keychain přežije odinstalaci | dnes ano, nezaručeno | počítá se s obojím |
| N9 | `CLOCK_MONOTONIC_RAW` na Darwinu počítá spánek (na Macu změřeno) a úpravy času ho nemění (jen man page); `clock_gettime` mimo required-reason API | na Macu změřeno (kap. 18, bod 6), na iPhonu ne; seznam „System boot time“ uvádí jen `systemUptime` a `mach_absolute_time()` (dokumentace Apple, 25. 12. 2026) | krok 13 |
| N10 | po návratu z háčku aplikace skončí | ano, ověřeno na simulátoru (25. 12. 2026) | krok 12 |
| N11 | symboly rámců ve vydaném frameworku | simulátor 25. 12. 2026: Release z Xcode symboly má; po `strip` (jako archiv pro TestFlight a App Store) žádné, zbude jen druh výjimky | PR C; na iPhonu krok 12 v Release |
| N12 | změna týmu a instalace | neověřeno | s ADP |
| N13 | 30 s refresh; úsporný režim vs. processing | nezaručeno | log délek |
| N14 | `submit` nahradí čekající požadavek | běžně uváděno | log |
| N15 [v2] | metadata Keychainu (atributy) jsou před prvním odemčením stejně nedostupná jako data | neznámo (proto Q19 B nedoporučeno) | – |
| N16 [v2] | `open_dprotected_np` je v `platform.posix` | neověřeno | koder iOS-B |
| N17 [v2] | App Store a TestFlight buildy nemají `get-task-allow = true` v `embedded.mobileprovision` | neověřeno | PR C |

**Zdroje:** [Apple Platform Security – třídy Data Protection](https://support.apple.com/guide/security/secb010e978a/web) · [Encrypting Your App’s Files](https://developer.apple.com/documentation/uikit/encrypting-your-app-s-files) · [BGTaskScheduler.register](https://developer.apple.com/documentation/backgroundtasks/bgtaskscheduler/register(fortaskwithidentifier:using:launchhandler:)) · [Starting and Terminating Tasks During Development](https://developer.apple.com/documentation/backgroundtasks/starting-and-terminating-tasks-during-development) · [Supported capabilities (iOS)](https://developer.apple.com/help/account/reference/supported-capabilities-ios) · [fórum Apple 787026](https://developer.apple.com/forums/thread/787026) · [fórum Apple 36442](https://developer.apple.com/forums/thread/36442) · [setUnhandledExceptionHook](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.native/set-unhandled-exception-hook.html) · [clock_gettime(3) Darwin](https://opensource.apple.com/source/Libc/Libc-1244.1.7/gen/clock_gettime.3.auto.html).

## 14. Dopady na dokumenty

| Dokument | Změna | Kdy |
|---|---|---|
| `12` „iOS release“ | ř. 145–148 → PR A/B/D/C s odkazem na `52` | po schválení |
| `26` | nový bod: § 20 / 48 h na iPhonu (Q22) | po schválení |
| `04` kap. 7.1 | totéž riziko | po schválení |
| `31` kap. 4.3 a ř. 840 | C7 rozšíření, [ODCHYLKA] Q17 | po schválení |
| `27` P5 | bez ADP každá instalace; PR C blokuje při `get-task-allow` | po schválení / PR C |
| `32` kap. 3.4, 3.7, ř. 57, 780, 1043 | `odlozVadnyStav` v Keychainu (Q4); kontrakt na iPhonu → PR C (Q20); hodiny `false` (E6); test `produkcePovolena`; entitlements a plist kontroly → PR C | po schválení |
| `24` kap. 2.2 | iOS položky, neplatná značka → `Chybi` | po merge A |
| `28` kap. 2.1 | `StavFronty.nejstarsiCeka` (K2) | po merge B |
| `16` O4, R15, ř. 390, 1558 | výsledek fullfsync; P6; rozpočet 25 s | po merge A/B |
| `09` | S8, kroky kap. 12, měření fullfsync | po ručních testech |
| `11` | checklist iPhonu, LLDB pro BGTask, `codesign` | po merge B |
| `PRIVACY.md` (cs, en, web) | DB vyloučená ze zálohy; trezor i klíč s DER (DIČ, CN) mohou přežít odinstalaci; místní oznámení | po merge A/B, C |
| `SECURITY.md` | povolení PRODUKCE na iOS, `get-task-allow` | PR C |
| `00` | řádek `52` | hotovo |
| `16` ř. ~352, ~1778 | `KOD_TREZOR_NEPODPOROVAN` na iOS už nenastává; `prechodneKody` iOS = {−25308} | hotovo (PR A) |
| `24` ř. ~917 | iOS trezor ve větvi `feat/ios-platforma` | hotovo (PR A) |
| `32` ř. ~238 | poznámka o odchylce Q4 (Keychain v zápisové transakci) | hotovo (PR A) |

## 15. Vypořádání nálezů 1. kola

| Nález | Závažnost | Vypořádání |
|---|---|---|
| O1 / B1 K2 `kSecReturnData` | BLOKUJE / DŮL. | zapracováno: Q19 (výjimka jen se souhlasem autora, samotest), 10.2 |
| O2 kontrakt na iPhonu | KRITICKÉ | zapracováno: Q20 (doporučeno B, [ODCHYLKA] → PR C) |
| B2 / O3 fake `KeychainApi` z `core` | DŮL. | zapracováno: rozhraní `KeychainTrezoru` v `core/iosMain` (2.1), testy adaptéru v `eet/iosTest` |
| B3 test `produkcePovolena` | DŮL. | zapracováno: 6.1, checklist A |
| B4 `get-task-allow` → blokace | DŮL. (PR C) | zapracováno: 6.3, checklist C, `27`, `SECURITY.md` |
| B5 sonda vs. třída DB | DROBNÉ | zapracováno: 3.4, 5.2 (`null`) |
| B6 zúžení `PolozkyKeychainu` | DROBNÉ | zapracováno: 2.1 |
| B7 entitlements a plist v CI, `codesign` | DROBNÉ | zapracováno: 6.4; CI kontroly do checklistu C (rozhodne autor) |
| B8 Q17 [ODCHYLKA], varianta zápisu | DROBNÉ | zapracováno: Q17, krok 2 |
| B9 S10 povinné | DROBNÉ | zapracováno: krok 1, checklist C |
| B10 PRIVACY – klíč a DER po odinstalaci | DROBNÉ | zapracováno: checklist C, kap. 14 |
| B11 `PrivacyInfo.xcprivacy` | DROBNÉ | zapracováno: checklist C, 10.1 ř. 9 |
| B – teoretické | – | zapsáno: 2.5, 4.8, 5.1 |
| D1 vypršení dávku neruší | DŮL. | zapracováno: 4.5, 4.7, 4.8 (falešná PODPIS přijata), test 4.9 |
| D2 rozpočet OBNOVA | DŮL. | zapracováno: 25 s + test `≥ MAX_TIMEOUT_MS + REZERVA_MS` |
| D3 / O8 § 20 a 48 h | DŮL. | zapracováno: Q22, 4.1, 4.2 (R27 jako hlavní mechanismus), `26`, `04` |
| E1 / P5 `RelaceDb.zpracuj` bez limitu | DROBNÉ | zapracováno: přímo `fronta.zpracuj(s, limit)`, `RelaceDb` beze změny |
| E2 ZPRACOVANI a odchod → SIT | DROBNÉ | zapracováno: 4.2, 4.3 |
| E3 text R7 | DROBNÉ | zapracováno: `notif_late_*` |
| E4 připomínka jen `CEKA` bez blokace | DROBNÉ | zapracováno: 4.6, Q7 |
| E5 oznámení 40 h | DROBNÉ | zapracováno: Q7 A |
| E6 příznak spánku [ODCHYLKA] | DROBNÉ | zapracováno: kap. 8, `32` |
| E7 / P9 SIT jen v popředí | DROBNÉ | zapracováno: 4.2, checklist B |
| E8 `NepovolenaDb`, `povolene` v plánovači | DROBNÉ | zapracováno: 4.3, 4.5 |
| E9 B-2 na iPhonu | DROBNÉ | zapracováno: checklist C |
| O4 Q2 | DŮL. | zapracováno: doporučeno B, zrušeno [D] |
| O5 fullfsync | DŮL. | zapracováno: Q21, 5.4 |
| O6 vyloučení nového adresáře | DŮL. | zapracováno: 5.2, test |
| O7 překryv s `53` (a–d) | DŮL. | zapracováno: 10.1 (helper `nastavTridu`, trezor při obnově, Info.plist, verze) |
| O9 `StavPoprediIos` při spuštění na pozadí | DŮL. | zapracováno: 4.3, test |
| O10 Q8 jako `StateFlow` | DŮL. | zapracováno: Q8, 4.3, 10.2 |
| P1 `kod` null | DROBNÉ | zapracováno: 2.3 |
| P2 `32` kap. 3.4 | DROBNÉ | zapracováno: Q4, kap. 14 |
| P3 veřejná sonda | DROBNÉ | zapracováno: 3.4 |
| P4 `jeZkusebni`, sonda na začátku | DROBNÉ | zapracováno: 4.5 (`jeZkusebni` vypuštěno, na iOS `PrepinacNedostupny`) |
| P6 `ProtectedDataDidBecomeAvailable` | DROBNÉ | zapracováno: 3.2, checklist B |
| P7 `poStartu` jen při `ceka` | DROBNÉ | zapracováno: 4.2 |
| P8 zrušení připomínky po restartu | DROBNÉ | zapracováno: 4.3 |
| P10 `CLOCK_MONOTONIC`, PrivacyInfo | DROBNÉ | zapracováno: Q15 A, 25. 12. změněno na C (`CLOCK_MONOTONIC_RAW`), checklist C |
| P11 přechod verze uvolní blokace | DROBNÉ | zapracováno: kap. 8 |
| P12 menší PR A | DROBNÉ | zapracováno: Q18 A (PR D zvlášť) |
| — | — | **odmítnuto: nic.** Jen u E1 zvolena varianta „bez změny `RelaceDb`“ místo rozšíření `commonMain` (menší diff) a u O7a helper `nastavTridu` místo `open_dprotected_np` (dostupnost neověřena) |

### Kolo 2 (v2 → v3)

| Nález | Závažnost | Vypořádání |
|---|---|---|
| N1 přepínač displeje bez hlídání | DŮL. | zapracováno: Q22, kap. 4.6a (jen `CEKA` bez blokace, samo se vypne při prázdné frontě, pozadí, blokaci a po 60 min, varování, výchozí vypnuto, jediné místo `DrzakDispleje`, test), 10.2 (uložení volby), krok 16 |
| N2 zúžení Q19 | DROBNÉ | zapracováno: v souboru jen `kSecClassGenericPassword`, samotest `kSecClassIdentity`; dnešní výjimka `ulozenyCertifikat` přesnou cestou na `KlicoveUloziste.ios.kt` |
| N3 účty a komentář adaptéru | DROBNÉ | zapracováno: 2.1 (`zapis` jen `znacka`/`stav`, `odlozStav` jen `stav`; adaptér rozhraní z `core` neimplementuje, most `KeychainTrezoruSystem` v `CI/`), Q3 |
| N4 spuštění kontraktu na iPhonu | DROBNÉ | zapracováno: Q20, checklist C |
| N5 pravidla detekce `get-task-allow` | DROBNÉ | zapracováno: checklist C (chybí = OK, nečitelný nebo bez plistu = fail-closed) |
| K1 / oponent: úloha bez DB nic nenaplánuje | DŮL. | zapracováno: 4.5 (`znovuPoNeotevreni`: OBNOVA i ZPRACOVANI za 15 min ve větvích sonda `false`, `NedostupnaDoOdemceni`, `ChybaIo`, jen povolená DB), 4.2, 3.2, test, krok 9 |
| K2 / O-4: termín 40 h | DŮL. | zapracováno: Q7, 4.2, 4.6 (nejstarší `dat_trzby` mezi všemi `CEKA` včetně blokovaných + 40 h, bez `ODMITNUTA`, v minulosti hned), nové pole `StavFronty.nejstarsiCeka` (10.2), test |
| K3 P6 na pozadí | DROBNÉ | zapracováno: 3.2 (`poNavratu` při zpřístupnění dat jen v popředí, na pozadí kryje K1) |
| K4 `try/finally` | DROBNÉ | zapracováno: 4.5 (`dokonciPokudNe(true)`), test |
| O-2 sonda `null` zastaví pozadí | DŮL. | zapracováno: 3.4, 4.5, Q5 (končí se jen při `false`, `null` pokračuje do otevření; s B5 bez rozporu) |
| O-3 SIT ruší backoff při každém odchodu | DROBNÉ | zapracováno: 4.2 (SIT jen po přechodu sítě od posledního pokusu), test |
| O-5 kolize přípon | DROBNÉ | zapracováno: 2.1, 2.3 (řeší jen adaptér, jediný výsledek `Odlozeni`), test „1000 kolizí → `false`“ |
| O-6 chyba `nastavTridu` u iOS-B | DROBNÉ | zapracováno: 10.1 ř. 2 |
| — | — | **odmítnuto: nic** |

## 16. Realizace PR A – odchylky (#166, 23. 12. 2026)

V `main`. iPhone 26. 12. 2026 (`09` kap. 13): kroky 1–4 zčásti (checklist PR A), krok 9 vynechán (přijaté riziko, `54` B-iOS-6); `fullfsync` zapnutý bez měření (Q21 B, kap. 5.4).

1. `IosZarizeniTrezor` dostává funkci `existujeKlic` místo `KlicoveUloziste` (konstruktor `internal`).
2. `OchranaSouboruIos` nastavuje `CompleteUntilFirstUserAuthentication` na všechny regulární soubory v adresáři DB; podadresáře a odkazy přeskakuje, zmizelý soubor také.
3. Chybějící `NSFileProtectionKey` se toleruje jen na simulátoru (`SIMULATOR_DEVICE_NAME`).
4. `nastavTridu` odmítá chybějící soubor, adresář i odkaz.
5. `PolozkyKeychainu.CHYBA_ATRIBUTU` = −1101; data jiného typu → −26275.
6. Zmrazená reference formátu trezoru v1 v `core/jvmTest` (`ReferenceTrezoruV1`) slouží jako orákulum.
7. Diagnostika: jeden řádek stavu ochrany souborů (jen iOS, jen debug).
8. Zámek trezoru na úrovni procesu (`ZAMEK_PROCESU`).
9. Výjimka Z12b v `kontrola-sql.pl` pro `writeToFile` v `SondaOchranyIos.kt` (autor, 23. 12. 2026).
10. `iosApp` `OTHER_LDFLAGS` `-lsqlite3` (oprava sestavení `iosApp`; chyba byla už na `main`).
11. **Pád při startu, enum v argumentech tras (`fix/ios-navigace`, 25. 12. 2026):** mimo PR A, chyba byla už na `main`. Navigation Compose 2.9.2 odvodí typ enumu jen na Androidu, na iOS spadlo sestavení grafu.
    - Enum v trase musí mít `@Serializable` a záznam v `TYPY_TRAS` (`NavTypEnumu.kt`); samotný `typeMap` na iOS nestačí. Ukládá se název konstanty.
    - Neznámá hodnota dá výchozí, ne pád: první krok onboardingu, Historie bez filtru, zásady soukromí. Pád by se při obnově zásobníku opakoval při každém startu.
    - Android do 0.3.0 ukládal enum jako `Serializable`; `nazevZeStarsiVerze` ho po aktualizaci aplikace přečte.
    - Graf staví `grafTras` mimo Compose, `GrafTrasIosTest` ho sestaví celý. iOS testy v CI běžně neběží, proto enumy v trasách hlídá i `TypyTrasHostTest` na hostiteli.

**Zbytková rizika z review (bez změny kódu):**
- `SIMULATOR_DEVICE_NAME` je proměnná prostředí za běhu (bezpecak D1).
- K2 v CI hlídá jen tokeny; nepřímá konstanta ho obejde (D2). CI nezpřísňovat bez souhlasu autora.
- `PolozkyKeychainu.systemove()` je veřejné, `shared` by mohl obejít `FormatTrezoru` (oponent O5); případné pravidlo v CI jen se souhlasem autora.
- Vyklízení při plném trezoru a zápisu staršího roku zahodí i aktuální rok (tester); stejné jako Android (`25` kap. 2.2).
- Keychain se volá v zápisové transakci DB (odchylka od požadavku Q4, `32`).
- Návrat ke stavu ze zálohy: kap. 2.5, rozhodnutí před PR C.

## 17. Realizace PR B – odchylky (#170, 24. 12. 2026)

V `main` (#170). iPhone 26. 12. 2026 (`09` kap. 13): kroky 5, 15, 16 ověřené (krok 15 až po opravě falešného omezení pozadí v #200); kroky 6–11 (včetně S8 a skutečných BGTask) vynechané, přijaté riziko (`54` B-iOS-7).

1. **Volba displeje v DB `nastaveni`** (klíč `displej.nezhasinat`), ne v souboru (kvůli Z12b). Platí pro každou DB zvlášť a jde zálohou (`ZnameKliceNastaveni`, PRESNE); přijato.
2. **`QrObrazovkaRezim`** zapisuje přes `IdleTimerIos` / `SlozeniDispleje`; jediné místo zápisu `idleTimerDisabled` je `DrzakDispleje.kt`.
3. **`rememberOznameni` na iOS zůstává `NEPODPOROVANO`** až do `produkcePovolena = true` (zapne PR C).
4. **`platformaPozadi(povolene)`** místo bezparametrové varianty.
5. **`planPoDavce` a konstanty `PLAN_PO_*`** jsou kopie v `iosMain` (viz 4.5).
6. **`priOdchodu` / `priNavratu`** v plánovači pro přechody popředí a pozadí.
7. **Nový CI skript `tools/ci/kontrola-bgtask.sh`** (`--samotest`): id BGTask v `DruhUlohy` × Info.plist, `UIBackgroundModes` přesně `fetch` + `processing`, zápis `idleTimerDisabled` jen v `DrzakDispleje.kt`. Zapojený v `.github/workflows/ci.yml`, job `jvm-android` (samotest i ostrý běh; autor 24. 12. 2026, kap. 0.0). **Známé meze (bezpecak, DROBNÉ, neopraveno):** položku enumu `DruhUlohy` zalomenou na víc řádků nebo s číslicí v názvu skript nevidí; chybu čtení v `grep` bere jako „bez nálezu“.
8. **Core (aditivní, bez SQL):** `EetFronta.aktualniStav()`, `StavFronty.nejstarsiCeka`, `StavFronty.konecBackoffuTrzeb`, veřejná `REZERVA_DAVKY_MS`.
9. **UI:** `PozadiViewModel`; pruh v Prodeji (pod pruhy EET); karta v Nastavení a v prvním nastavení (krok Odpovědnost); přepínač s varováním; texty v `strings_pozadi.xml`. **Ověřit na iPhonu přesný český název cesty „Nastavení › Obecné › Aktualizace na pozadí“** v textu karty.

**Ze review (zapsáno, beze změny kódu):** rizika viz 4.8 (opakované oznámení po restartu, Koin `null`, SIT bez změny sítě, těsný rozpočet OBNOVA); karta a přepínač při `produkcePovolena = false` → PR C.

## 18. Realizace PR D – odchylky (#177, 25. 12. 2026)

V `main` (#177). iPhone kroky 12–13 vynechané rozhodnutím autora 26. 12. 2026; brána neblokuje (`54` B-iOS-13). **Podmínka všech kroků na iPhonu:** oprava `fix/ios-navigace`, **v `main` od #175 a sloučená do této větve**. Při ověřování háčku se ukázalo, že aplikace z `main` na iOS spadne hned po startu, protože Navigation Compose tam neumí enum v argumentu trasy bez `typeMap` (`Onboarding.krok`, `Dokument.druh`, `Historie.chip`). Opravu udělal samostatný PR (autor 25. 12. 2026; kap. 16 bod 11).

1. **Verze aplikace** se přesunula do iOS-B, PR B1b (`53` Q13).
2. **Háček** ukončuje proces ve `finally` (`poPadu`), tedy i když předchozí háček vyhodí výjimku.
3. **Rámce:** konstruktory výjimek stdlib na začátku zásobníku se vynechávají, aby nezabíraly místo v limitu 20. Soukromé funkce mají symbol `Trida.funkce#internal` bez signatury. Číslo řádku v záznamu není, je jen v zahazované cestě. Symbol má nejvýš 160 znaků. Bezejmenná výjimka se zapíše jako `Anonymni` nebo jednoduchým názvem.
4. **Ověřeno na simulátoru** (iOS 27.2, skutečný pád): zápis a ukončení procesu v Debug (kompozice i korutina) a v Release (kompozice), převzetí při dalším startu v Debug.
5. **Archivovaný build:** po odstranění symbolů zůstane v záznamu jen čas, verze a druh výjimky. Instalace z Xcode (dokud není ADP) symboly má. Řešení je v checklistu PR C.
6. **Zdroj hodin, nový podklad ke Q15.** Měření na Macu po 39 dnech běhu: `CLOCK_MONOTONIC_RAW` spánek **počítá** (o 884 604 s víc než `CLOCK_UPTIME_RAW`; shodně s `mach_continuous_time`, měření autora 25. 12. 2026) a úpravy času na něj podle man page nemají vliv. `CLOCK_MONOTONIC` se rovná systémovému času minus času startu, proto se jemně doladuje se systémovými hodinami (rozdíl proti RAW 7,2 s). Pochybnost u varianty C („zdroje se rozcházejí“) tak na macOS odpadá. Na iPhonu to změřené není. **Autor 25. 12. 2026 rozhodl o návratu k RAW (Q15 C, kap. 0.0)**; kód je zpět na `CLOCK_MONOTONIC_RAW`, krok 13 na iPhonu změří oba zdroje.
7. **Posluchač změny času** je zapojený v `sestavPosluchace`, takže ve zkušebním procesu a při blokaci pojistkou neběží.

**Ze review (zapsáno, beze změny kódu):**
- Druhý pád z jiného vlákna může ukončit proces dřív, než první dopíše. Záznam pak chybí nebo je neúplný; stejné jako na Androidu.
- Převzetí se zkouší jednou za proces. Proces spuštěný před prvním odemčením záznam nepřečte a nechá ho na další start.
- `pad.txt` dědí třídu ochrany z adresáře logů, výslovně se nenastavuje.
- Pád před inicializací logu (registrace BGTask, pojistka prostředí) se nezapíše.

## 19. Oprava: falešné „aktualizace na pozadí vypnutá“ (větev `fix/ios-stav-pozadi`, 26. 12. 2026)

**Projev (iPhone 16 Pro, iOS 27.3, debug z `main` 0cc3f6d8):** karta „Odesílání tržeb na iPhonu“ hlásila vypnutou aktualizaci na pozadí, i když byla v Nastavení iPhonu zapnutá (hlavní volba i Pokladna) a úsporný režim vypnutý.

**Příčina (ověřeno na simulátoru iOS 27.2):** `StavPozadiIos` vzniká v `startPokladnaDi()` z `iOSApp.init()`, tedy dřív, než `UIApplicationMain` vytvoří `UIApplication`. `UIApplication.sharedApplication` je tam `nil` (hlavička ObjC slibuje nenulovou hodnotu, Kotlin/Native ji nekontroluje). Zpráva na `nil` vrátila 0 = `UIBackgroundRefreshStatusRestricted`, proto `OMEZENE`. `try/catch` nic nezachytil. Po spuštění byl status `Available`, ale žádné oznámení o změně nepřišlo, takže stav zůstal `OMEZENE` až do konce procesu.

**Oprava (`StavPozadiIos.kt`):**
1. `UIKitOmezeniPozadi.stavObnovy()` čte `sharedApplication` přes návratový typ s `?`, a bez aplikace vrací `null`. Neznámý status se nebere jako omezení, úsporný režim platí vždy.
2. Přepočet i po `UIApplicationDidFinishLaunchingNotification` (první platné čtení, i při spuštění na pozadí kvůli BGTask) a při každém `UIApplicationDidBecomeActiveNotification` (pojistka po návratu z Nastavení iPhonu).
3. Ladicí Diagnostika ukazuje stav aplikace (`DOSTUPNE`/`OMEZENE`) a surové `backgroundRefreshStatus` a `lowPowerModeEnabled` (`stavPozadiProDiagnostiku()`, na Androidu `null`).

**Mimo stav pozadí:** Diagnostika má šipku Zpět (`ObrazovkaHlavicka`, společný kód). Dřív na iPhonu šla zavřít jen gestem.

**Ze review (oponent):** `stavObnovy()` má pojistku `try/catch` (hodnota mimo enum cinteropu by z obsluhy oznámení ukončila proces). Zapsáno, beze změny kódu:
- Stejná slabina je u dalších volání `UIApplication.sharedApplication` (`PokracovaniNaPozadi.kt`, `DrzakDispleje.kt`), kdyby proběhla před `UIApplicationMain`. Při dnešním pořadí startu se neprojeví. **Pravidlo:** v `startPokladnaDi()` a v tom, co z něj synchronně běží, `UIApplication` nečíst.
- Test `uikitPozorujeSpusteniAAktivaciAOdhlasiSe` posílá oznámení do globálního `NSNotificationCenter`. Neodhlášení pozorovatelé z jiných testů je dostanou taky, dnes to nic neovlivní.
- Surový řádek v Diagnostice se obnoví jen při rekompozici. Jde o ladicí obrazovku.
- Release konfiguraci na zařízení ověřit jednou ručně: karta po studeném startu ukazuje `DOSTUPNE`.
