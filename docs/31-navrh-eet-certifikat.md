# 31 – Návrh: certifikát a klíč (PR 4 `feat/eet-certifikat`)

**Stav: v3.3 – PR 4b sloučen s main po PR 6 (#63); háček zapojen (commit a53cc35, kap. 5.7; odchylky O-50, O-51). v3.2 – PR 4a v main (#62); PR 4b implementováno (odchylky O-23 až O-49, kap. 13.1; rozhodnuto Q-4b-1 A a Q-4b-2 A, kap. 12a). Dříve v3.1: schváleno 15. 12. 2026, PR 4a (O-10 až O-22, Q-4a-1/2).** Implementace: PR 4a `feat/eet-certifikat-4a`, pak PR 4b (kap. 10.3, 11).

- **Historie:** v1 = architekt; v2 = review kola 1 (`oponent`, `bezpecak`, `kontrolor-eet`); v2.1 = review kola 2 (poslední, bez [BLOKUJE]/[KRITICKÉ]); v3 = rozhodnutí autora; v3.1 = skutečná implementace PR 4a a nálezy review kódu; v3.2 = skutečná implementace PR 4b a opravy review kódu (O-23 až O-48); v3.3 = merge PR 4b s main po PR 6, zapojený háček, sjednocené labely (O-35, O-46, O-50, O-51).
- **Rozhodnutí autora (15. 12. 2026):** C1–C12 všechny variantou **A** (kap. 12). Potvrzena i noční rozhodnutí: řez certifikátu odvozený z DB (kap. 5.7, požadavek na `28` v4 přijat) a vypuštění záložního zápisu klíče přes identitu na iOS (kap. 4.3).
- Značka **[C n]** v textu odkazuje na rozhodnutí v kap. 12; text odpovídá variantě A.

**Vazby:**

- `16` v3.8: kap. 3.2, 3.4, 4.3 (`certifikat`, D12), 5.3, 5.10 (postup importu, N-4, N13), 9, 10 (E7, E9), 11, 13 (O8, O14).
- `28` v3 (návrh PR 6): kap. 2.2 **[F7]** `UlozisteKlicu`, požadavky (a)–(c) (bz 6), kap. 5.1, 7.3 **[F3]**, kap. 9, 16. **Závazné**, změny navrhuji jako požadavky na `28` v4 (kap. 14).
- `27` kap. 2.2, 2.4; `25` kap. 0.3, 5.6, 17; `24` kap. 2.2, 14 ([K2 A]); `20` kap. 2, 3.3; `26` D2, D9; `22` kap. 6.6.
- `02` kap. 2.1–2.5, 3.6, 4.2, 4.3; `03` kap. 4.2; `09` kap. 1, 7, 7a; `13`; `17` kap. 3, 6.

**Výchozí kód:** `main` `61bf5ab`. Kde se kód liší od `16`, platí kód (kap. 0.5).

Jen návrh: signatury, pseudokód, SQL, tabulky a testy, žádný produkční kód. Ostatní dokumenty se nemění, navržené změny jsou v kap. 13 a 14.

**Značení:** **[R]** rozhodnuto jinde · **[D]** drobnost, zvolena doporučená varianta · **[C n]** rozhodl autor (kap. 12) · **[MERGE]** podmínka merge · **[ODCHYLKA]** odchylka od schváleného dokumentu (souhrn kap. 13.1) · **[28]** smlouva s PR 6 · **[rev]** nález review: `op` oponent, `bz` bezpecak, `ke` kontrolor-eet; `K`/`D` = kritický/důležitý, `d` = drobný; `-v2-` = kolo 2.

### v2: zapracování review kola 1

| Nález | Řešení | Kap. |
|---|---|---|
| **op K1 [KRITICKÉ]** + ke 3 – `KLIC_OBNOVEN → uvolnitBlokaci(PODPIS)` = globální řez a `RUCNE` bez obsluhy | žádný `uvolnitBlokaci`, `ZASAH_BLOKACE` ani `RUCNE`; v2.1 upřesněno odvozením z DB (op D-v2-2) | 5.7, 14 |
| op D5 + ke 1 – háček by zůstal no-op | [MERGE] háček zapojí druhý mergnutý z PR 4b/PR 6 | 5.7, 10.3 |
| ke 2 – fronta s jiným EIČ | `EIC_FRONTA_JINY` [C12] | 5.1, 5.2 |
| op D4, bz d12, ke 9 – mazání starého klíče | otevřené [C8] | 5.2, 12 |
| op D1 – pořadí auditu | audit před `aktivovat` | 5.2 |
| op D6 – mutex v instanci | `PokladnaCore.zamekCertifikatu` | 5.1 |
| bz D6 – úklid fáze 4 × import | procesní zámek, `zapsaneVTomtoBehu` | 4.1.1, 14 |
| op d5 – selhání transakce | klíč se nemaže | 5.2 |
| op d9 – potvrzení varování | `NactenyP12` ve ViewModelu po dobu dialogu | 5.1 |
| op D7 – `NactenyP12` v testech `core` | `NactenyP12.testovaci` s opt-in | 4.1 |
| op d4, ke 7 – `tedRef`, budoucí `platny_od` | `tedRef`; [C11] | 5.2 |
| bz D1 – pár před zápisem | ověření páru v paměti | 4.1.1 |
| op D3 – nepodepisující klíč | řízená výměna téhož páru | 4.1.1, 5.3 |
| op d12 – porovnání klíčů | modul + exponent | 4.1.1 |
| bz D2, op d1 – více položek pod tagem | tag + `ApplicationLabel`, právě 1 | 4.3 |
| bz D3 – `uloz` bez N-4 | `OverenyCertifikat` | 3.2, 4.1 |
| bz D4 – dostupnost položek | allowlist, zpětné čtení, oprava | 4.3, 8.6 |
| op D8, bz d6 – iOS export, fallback | [ODCHYLKA] → [C7]; `CFData` bez `toByteArray` | 4.3 |
| bz d7, op d2 – `existuje`, `smaz` | metadata i klíč; metadata první | 4.3 |
| op d3 – JVM | procesní úložiště | 4.4 |
| bz D5 – robustnost parseru | délka 1–2 B, odečítání, OID, `INTERNI` | 2.2 |
| op D2 – leaf × CA | `KontrolaLeaf`; CA jen struktura; kvalifikátory neprůhledně | 2.2, 3.2 |
| bz d3, d5 | Cc/Cf; kopie DER | 2.1 |
| ke 5 – řetězec s leaf | `ostatni` bez leaf; fallback AKI + vydavatel | 3.2 |
| bz d4, op d7 | `contentEquals`, nenulové SKI/AKI | 3.2 |
| ke 6, op d6 – PG pravidlo | [C10]; [ODCHYLKA `27` 2.4] | 3.2 |
| ke 8 – OID | jen leaf, prefix s tečkou | 3.2 |
| ke 4 – test limitu | přepočet na Data 512 B | 2.3 |
| op d8 – diagnostika | ViewModel, dvě volání, S6 přes JVM [C4] | 6.2 |
| bz d1–d2, d8–d11, op d10–d14 | CVE BC, CI 4, kap. 14, skript, Z17, [C9] | 4.2, 8, 10.2, 14 |

### v2.1: zapracování review kola 2

| Nález | Řešení | Kap. |
|---|---|---|
| **op D-v2-1** – `radek?.id == pred` platí i pro `null == null` (první import) | `radek != null ∧ radek.id == pred`; test „první import do prázdné DB → NOVY“ | 5.2, 8.3 |
| **op D-v2-2 + ke A** – fronta nezná `zmena`, chování v paměti nepřežije pád | **požadavek na PR 6 / `28` v4: řez certifikátu odvozený z DB.** Audit aktivace a opakovaného importu nese `pokus=<max id>`; `CERTIFIKAT_ODMITNUT` a `PODPIS` se počítají jen z pokusů za řezem. `CERTIFIKAT` je obyčejný spouštěč bez paměťové větve. Zvolena varianta kontrolora: přežije restart a nepotřebuje `zmena` ve frontě | 5.5, 5.7, 14 |
| ke B – `BEZ_ZMENY` obchází backoff | `BEZ_ZMENY` → `zpracuj(PLAN)` (respektuje backoff) | 5.7 |
| op D-v2-3 – pořadí ve větvi ZNOVU | `IMPORT → AKTIVACE → deaktivovat → aktivovat`; `N13Test` se zapnutým triggerem | 5.2, 8.3 |
| **bz 1** + op d4 – fallback identita | **vypuštěn** (jen ref → `CFData`); C2 B zůstává jen jako zamítnutá varianta s dopady | 4.3, 12 |
| **bz 2** – diagnostika: `OverenyCertifikat(PRODUKCE)` v debug | `SpravaKlicuPlatforma` v debug odmítne PRODUKCE bez I/O; diagnostika při `Shoda(PRODUKCE)` hned zavře `NactenyP12`; test ViewModelu; text C4 opraven | 6, 12 |
| ke C + op d1 – tabulka × algoritmus | řádky 10.2 v PG a `10.1.1020` opraveny a rozepsány | 3.3 |
| ke (4) – nejdelší hlavička | `overeni="false"`, `prvni_zaslani="false"`; 6 200 B → ≈ 12 106 B | 2.3 |
| ke D + op d7 – `JesteNeplati` | text chyby s kontrolou hodin; dopad v C11 | 5.1, 7, 12 |
| op d2 + bz d2 – výměna na Android 31/32 | Android atomicky `setEntry` (týž pár); iOS smazání + zápis, selhání = `UlozeniSelhalo`; mazání po `overUlozeny` jen při `Nesouhlasi` | 4.1.1, 5.2 |
| bz d1 – n, e nedokazují pár | v kroku 1 navíc zkušební podpis klíčem v paměti + ověření veřejným klíčem z DER | 4.1.1 |
| op d3 – zámek v K/N | `expect class ZamekKlicu`: iOS `NSLock`, JVM/Android `ReentrantLock`; bez nové závislosti | 4.1.1 |
| op d5 – jiný typ klíče | `Chyba("typKlice-verejny")` (certifikát bez RSA `typKlice-pkcs1`), ne `ParNesouhlasi` (O-52) | 4.1.1, 4.2 |
| op d6 – negativní testy háčku | `EIC`/`SYSTEMOVA` → žádný pokus; `CERTIFIKAT_ODMITNUT` po A→B→A → právě jeden | 14 |
| op d7 – dopady u všech variant | doplněno C1–C12; zdůvodnění jednou větou | 12 |
| bz d3 – `ApplicationLabel` | nepočítat SHA-1; label z `SecKeyCopyAttributes` veřejného `SecKey` (`SecKeyCreateWithData`) | 4.3 |
| bz d4 – `smaz` | maže podle tagu bez labelu | 4.3 |
| bz d5 – CI pravidlo 2 | všechny `*/src/iosMain/**`; společná funkce atributů; zpětné čtení pro každou variantu | 4.3, 8.6 |
| bz d6 – CI pravidlo 7 | i `@file:OptIn`, `optIn` v Gradlu, `INVISIBLE_*` | 8.6 |
| bz d7 – `ZnameCa` | konstruktor a parametr `zname` jen `internal` | 3.1, 3.2 |
| bz d8 – `INTERNI` | číslice výslovně `'0'..'9'`; pojistka chytá `Exception` | 2.2 |
| bz d9 – `extnValue` | známé rozšíření přečtené celé, jinak `NADBYTECNA_DATA` | 2.2 |
| bz d10 – `ProdukcniCertifikatIT` | jen cesta, čtení za běhu, bez cache, bez subjektu a EIČ ve výstupu | 6.2, 8.2 |
| bz d11 – C7 | zbytkové riziko = U7 + debug `get-task-allow`; rozdíl proti Androidu | 4.3, 12 |

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **E7 – parser DER** (`eet/commonMain`, čistý Kotlin):
  - kontroluje strukturu DER, nikdy nehází (pojistka → `INTERNI`) a vrací typovanou chybu s offsetem;
  - vrací platnost (epoch s), subjekt a vydavatele, CN/EIČ, SKI, AKI, politiky, KU, BC, SPKI, RSA (n, e, PKCS#1) a otisk SHA-256;
  - pravidla pokladního certifikátu kontroluje `KontrolaLeaf`, ne parser;
  - limit leaf 6 000 B (obálka ≤ 12 000 B), CA 8 192 B;
  - opraví „platnost do: ?“ na iOS.
- **N-4** (čistá funkce v `eet`):
  - pořadí zdrojů: root → SubCA → AKI + vydavatel (jen bez certifikátu vydavatele v `.p12`); jen provázané certifikáty;
  - OID jen u leaf a doplňkově; v PG stačí znak testu [C10];
  - `Shoda` nese `OverenyCertifikat`, jediný vstup pro uložení klíče;
  - cíl = prostředí DB [ODCHYLKA `27` 2.4];
  - produkční CA jsou známé, OID produkčního leaf ne (O8).
- **E9 – klíč:**
  - alias `eet-{pg|prod}-{otisk16}`;
  - **pár se ověří v paměti (n, e + zkušební podpis) před zápisem**;
  - nikdy se nenahradí jiným párem; řízená výměna jen pro týž pár, když uložený klíč nepodepisuje;
  - Android: AndroidKeyStore bez autentizace a bez StrongBoxu;
  - iOS: Keychain `AfterFirstUnlockThisDeviceOnly`, `kSecClassKey` (tag + `ApplicationLabel`) + metadatová položka [C2];
  - neexportovatelnost na iOS nejde zaručit [ODCHYLKA `28` bz 6(c), C7].
- **Podepisovač [F7]:** `KlicoveUloziste.podepisovac(prostredi, alias, certifikatDer)` je bez I/O při vytvoření a bez kešování. V každém `sign()` ověří (n, e) klíče proti DER z DB, jinak `KLIC_CHYBI`.
- **Import v `core`** [C1]: `SpravaCertifikatu.importuj`.
  - Mutex v `PokladnaCore`.
  - Kontroly před zápisem klíče.
  - Aktivace a audit v jedné transakci [ODCHYLKA `16` 5.10 krok 8]; audit nese řez `pokus=<max id>`.
  - Úklid klíčů podle [C8].
- **Fronta [28]:** háček → `zpracuj(CERTIFIKAT)` (resp. `PLAN` u `BEZ_ZMENY`).
  - Uvolnění blokací `CERTIFIKAT_ODMITNUT`/`PODPIS` se **odvozuje z DB** (řez certifikátu, požadavek na `28` v4). Žádný zásah ani paměťová větev.
  - [MERGE] splněno v PR 4b (a53cc35): háček zapojen po merge s PR 6.
- **Bez DDL** (jen labely); trigger aktivace navrhuji schémovému PR.
- `e.message` → `PuvodChyby.z`; varování EIČ v konfiguraci; limit DER testem přes `EetPriprava`.
- **`KtorEetOdesilac`, `EetPriprava`, `EetOdesilac` se nemění.**
- Rozdělení PR 4a + 4b [C9].

### 0.2 Rozsah (PR 4a + 4b podle [C9])

- **`eet` (4a):** `certifikat/` – `DerCteni`, `X509Udaje`, `JmenoX500`, `CasDer`, `ZnameCa`, `KontrolaLeaf`, `KontrolaProstrediCertifikatu`, `OverenyCertifikat`, `AliasKlice`, `MAX_DER_CERTIFIKATU_B`; vektory [C6], `gen_test_certs.py`.
- **`eet` (4b):** `crypto/` – `P12Import`, `NactenyP12`, `KlicoveUloziste` (Android, iOS, JVM), `ZamekKlicu`, `OvereniPodpisuRsa`; `P12Loader` jako tenký obal; `androidDeviceTest`.
- **`core` (4b):** `konfigurace/SpravaCertifikatu`, `platform/SpravaKlicu`, labely, `VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT`, háček, mutex, audit, Z17.
- **`shared` (4b):** `SpravaKlicuPlatforma`, `DiagnostikaCertifikatuViewModel`, úprava `DiagnostikaScreen` [C4].
- **CI (4b):** `tools/ci/kontrola-klice.sh` (+ `--samotest`).

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| `UlozisteKlicu`, `ParametryEet`, `Spoustec.CERTIFIKAT`, řez certifikátu v odvození blokací | PR 6 / `28` v4 + schémový PR |
| `existujeAlias` nad iOS metadaty, `aktualizujInstalaci`, DI | PR 7 |
| UI importu, „Odebrat certifikát“, „Vrátit předchozí certifikát“ | fáze 4 |
| úklid osiřelých klíčů mimo DB | fáze 4 (kap. 14) |
| obnova přes API CA EET | nebude (autor 22. 12. 2026, `49`) |
| ověření podpisů řetězce `.p12` | nebude (`16` 5.10 bod 5) |

### 0.4 Hranice PR

| | PR 4a | PR 4b | schémový PR | PR 6 | PR 7 | fáze 4 |
|---|---|---|---|---|---|---|
| parser, N-4, alias | ✔ | | | | | |
| klíč: uložení, podpis, mazání | | ✔ | | | | |
| `UlozisteKlicu` | | implementace (stejná signatura) | | rozhraní + fake | DI | |
| import, aktivace, audit s řezem | | ✔ | (trigger aktivace) | | | UI |
| uvolnění blokací řezem certifikátu | | zapisuje řez | `CERTIFIKAT` ve výčtu | odvozuje z řezu | | |
| zapojení háčku | | když je PR 6 v `main` | | když je PR 4b v `main` | | |
| `existujeAlias` s instalací | | rozložení + `existuje` | | | skutečný trezor | |

### 0.5 Nálezy: kód × dokumenty

1. **[`28` 2.2 (b), `24` 2.2]** `kSecAttrService`/`kSecAttrGeneric` jsou jen atributy `kSecClassGenericPassword`. Plní je metadatová položka, klíč je oddělený tagem [ODCHYLKA `28` bz 6(b), formální].
2. **[`P12Loader.android.kt:22, 43`]** pevný alias a přepis `setEntry` → E9; alias spiku smaže diagnostika.
3. **[`P12Loader.android.kt:32`, `DiagnostikaScreen.kt:98, 109`]** `e.message` → `PuvodChyby.z(e)`.
4. **[`P12Loader.ios.kt:50, 100`]** klíč v paměti, `notAfter = null` (`SecCertificateCopyNotValidAfterDate` až od iOS 18).
5. **[`P12Loader.*:36`, `.ios.kt:79`]** první klíč nebo identita bez kontroly počtu.
6. **[`Certifikat.sq:10`]** CHECK `der` ≤ 8 192 > limit obálky → import vynutí 6 000 B.
7. **[`28` 3.4]** label `aktivni` patří PR 6, PR 4 ho nepoužije; sjednocení po merge.
8. **[`EetSigner.kt:48`]** EIČ regexem → CN parseru.
9. **[`16` 3.4]** `CertifikatProvider`/`StavKlice` nahrazené [F7].
10. **[`PodpisChyby.ios.kt:9`]** sonda „chráněná data“ není potřeba (−25308) [D].
11. **[`02` 3.6 bod 7 × `16` 5.10 krok 7]** rozpor zdrojů v tom, kdy mazat klíč → [C8].
12. **[`28` 5.1]** blokace `PODPIS`/`CERTIFIKAT_ODMITNUT` vázané na `certifikat_id = aktivní` se po A→B→A obnoví a po opakovaném importu téhož certifikátu neuvolní → řez certifikátu (kap. 5.7).

---

## 1. Varianty (přehled; rozhodnutí autora 15. 12. 2026 v kap. 12)

| # | Téma | Rozhodnuto (autor, 15. 12. 2026) |
|---|---|---|
| C1 | orchestrace importu | **A: `core`** |
| C2 | iOS Keychain | **A: `kSecClassKey` + metadata** |
| C3 | neznámý vydavatel v produkci | **A: odmítnout** |
| C4 | diagnostika a S6 | **A: ukládat jen PG, produkci v debug hned zahodit, S6 přes JVM test** |
| C5 | napojení na frontu | **A: háček, zapojí druhý mergnutý PR** |
| C6 | testovací vektory | **A: veřejné CA + syntetické** |
| C7 | iOS neexportovatelnost | **A: přijaté riziko [ODCHYLKA]** |
| C8 | mazání klíče předchozího certifikátu | **A: neaktivní až po vypršení** |
| C9 | rozdělení PR | **A: 4a + 4b** |
| C10 | PG pravidlo | **A: stačí znak testu (= `16`)** |
| C11 | budoucí `platny_od` | **A: odmítnout** |
| C12 | fronta s jiným EIČ | **A: varování s potvrzením** |

---

## 2. Parser DER (E7, `eet/commonMain`, `cz.ok3nko.eet.certifikat`)

### 2.1 API

```kotlin
object DerCteni {
    /** Nikdy nehází: pojistka chytá Exception (ne Error) → Chyba(INTERNI). max > MAX_DER_CA_B → PRILIS_VELKY. */
    fun certifikat(der: ByteArray, max: Int): VysledekDer
}
sealed interface VysledekDer {
    class Ok(val udaje: X509Udaje) : VysledekDer
    data class Chyba(val duvod: ChybaDer, val offset: Int) : VysledekDer
}
enum class ChybaDer {
    PRAZDNY, PRILIS_VELKY, ORIZNUTY, NADBYTECNA_DATA, NENI_DER, NEOCEKAVANY_TAG, HLOUBKA, LIMIT_POCTU,
    VERZE, OID, CAS, RETEZEC, ROZSIRENI_DUPLICITNI, ALGORITMUS_NESHODA, INTERNI,   // INTERNI = chyba parseru (testy ji zakazují)
}

class X509Udaje internal constructor(/* … */) {          // toString bez subjektu (EIČ / RČ)
    val der: ByteArray                                    // vždy KOPIE (get)
    val otiskSha256: String; val serioveCislo: String
    val vydavatel: JmenoX500; val subjekt: JmenoX500
    val platnyOd: Long; val platnyDo: Long                // epoch s UTC
    val algoritmusKlice: String                           // OID
    val rsaModul: ByteArray?; val rsaExponent: ByteArray? // bez úvodních nul, kopie; null u ne-RSA
    val rsaPkcs1: ByteArray?                              // RSAPublicKey (obsah BIT STRING) – iOS SecKeyCreateWithData
    val rsaBitu: Int?
    val spki: ByteArray
    val ski: ByteArray?; val aki: ByteArray?              // AKI = jen keyIdentifier [0]
    val politiky: List<String>                            // OID, kvalifikátory se nečtou
    val keyUsage: Set<KeyUsage>?; val jeCa: Boolean?
    val kritickaNeznama: List<String>
    val eic: String?                                      // CN, jen při matchEntire CZ[0-9]{8,10}
    val jeSelfSigned: Boolean                             // subjekt.der contentEquals vydavatel.der
}
class JmenoX500 internal constructor(/* … */) {
    val der: ByteArray; val cn: String?
    /** RFC 4514 (CN, O, C, organizationIdentifier, description); Unicode Cc a Cf → \uXXXX; ≤ 256 zn. */
    fun zobrazeni(): String
}
object CasDer { fun utc(rok: Int, mesic: Int, den: Int, h: Int, m: Int, s: Int): Long? }
```

### 2.2 Pravidla (struktura DER, RFC 5280) – leaf i CA stejně

- **Délky:**
  - jen definitní; krátký tvar < 128;
  - dlouhý tvar jen 1–2 bajty (`0x81` jen 128–255, `0x82` jen ≥ 256), bez úvodní nuly;
  - `0x80`, `0x83`, `0x84` → `NENI_DER`;
  - kontrola odečtením (`len > end − pos`), každý bajt `and 0xFF`.
- **Tagy:** nízký tvar (< 31); neočekávaný → `NEOCEKAVANY_TAG`.
- **INTEGER** minimální a neprázdný; sériové číslo 1–21 B; modul a exponent kladné. **BOOLEAN** jen `0xFF`; explicitní `critical FALSE` → `NENI_DER`.
- **BIT STRING:** klíč a podpis s 0 nevyužitými bity; KU podle DER named bit list.
- **OID:** minimální base-128, ≤ 64 B, před posunem `arc > Long.MAX_VALUE ushr 7` → `OID`.
- **Čas:**
  - UTCTime 13 zn. (YY ≥ 50 → 19YY), GeneralizedTime 15 zn. bez zlomků;
  - **každý znak číslice se kontroluje výslovně `c in '0'..'9'`**, žádné `toInt()` (to by přijalo `+5` a házelo);
  - kontrola dne v měsíci; `platnyDo > platnyOd`.
- **Struktura:**
  - 3 prvky, bez dat za koncem; v3;
  - `tbs.signature` ≡ vnější algoritmus;
  - unique ID se přeskočí;
  - duplicitní OID rozšíření → chyba;
  - neznámé rozšíření (i kritické) jen do `kritickaNeznama`;
  - **známé rozšíření musí přečíst celý `extnValue`, jinak `NADBYTECNA_DATA`** (bz d9).
- **Hloubka:** ≤ 10. Obsah `extnValue` se čte jako nový DER s hloubkou od 0. `policyQualifiers` se přeskočí jako neprůhledný TLV.
- **Řetězce:** CN `UTF8String`/`PrintableString`; ostatní `UTF8String`/`PrintableString`/`IA5String`, jinak `#hex`; UTF-8 striktně → `RETEZEC` **jen u CN** (z CN se bere EIČ); vadný řetězec v jiném atributu se přijme a v `zobrazeni()` je `#hex`; strukturální chyby DER dál odmítají [Q-4a-2 A, O-22].
- **Limity:** rozšíření ≤ 32, politik ≤ 16, RDN ≤ 32, ATV v RDN ≤ 4, ATV celkem ≤ 32, hodnota ≤ 256 B → `LIMIT_POCTU`.
- **Mimo parser:** RSA a velikost, KU, BC, neznámá kritická rozšíření leaf (`KontrolaLeaf`); podpisy řetězce; čas vůči hodinám.
- 4 CA a 3 PG leaf (≈ 1 036 B) strukturou projdou (ověřil oponent).

### 2.3 Limity velikosti

| Konstanta | Hodnota | Účel |
|---|---|---|
| `MAX_P12_B` | 65 536 | vstup `.p12` [D] |
| `MAX_DER_CA_B` | 8 192 | certifikáty v `.p12` (= CHECK `certifikat.der`) |
| `MAX_DER_CERTIFIKATU_B` | **6 000** | leaf; strop ≈ 6 120 B (režie ≈ 3 154 B, ke 4); `KontrolaLeaf` leaf přes limit odmítne i sama (O-20) |

**`LimitDerObalkyTest`:**

- `kontrolaDat` přijme nejvýš ≈ 316 B Dat. Test proto použije **nejdelší platná Data** a **nejdelší hlavičku** (`overeni="false"` a `prvni_zaslani="false"`; v ostrém provozu `overeni` vynecháváme, pro test je to horní mez).
- Fake signer: DER 6 000 B, podpis 512 B (684 zn. base64), volání přes `EetPriprava.priprav`.
- Tvrzení:
  - `velikostB − len(Data) + 512 ≤ 12 000`;
  - s DER 6 200 B přepočtená velikost (≈ 12 106 B) 12 000 B přesáhne.
- Skutečná délka nejdelších Dat se zapíše. `EetPriprava` se nemění.
- **Naměřeno (PR 4a):** nejdelší platná Data 316 B; DER 6 000 B → obálka 11 643 B, po přepočtu na Data 512 B 11 839 B; kontrolní DER 6 200 B → 12 107 B (> 12 000 B); strop ≈ 6 120 B.

### 2.4 Výpis a soukromí

`toString()` bez subjektu a EIČ. Do DB `zobrazeni()`, do logu jen `ChybaDer` + offset.

---

## 3. Kontrola prostředí (N-4, `eet/commonMain`)

### 3.1 Známé CA

```kotlin
class ZnamaCa internal constructor(val prostredi: EetEnvironment, val role: Role, val otiskSha256: String,
                                   val ski: String, val subjektSha256: String, val cn: String)
class ZnameCa internal constructor(val ca: List<ZnamaCa>) { companion object { val VYCHOZI: ZnameCa } }   // bz d7: internal
```

| Prostředí | Role | CN | Otisk (DER) | SKI |
|---|---|---|---|---|
| PRODUKCE | ROOT | EETv2 NCA Root CA RSA 09/2026 | `639554D8…11197A2F` | `4FC507C8…7FDB92BA` |
| PRODUKCE | SUB | EETv2 NCA SubCA RSA 10/2026 | `9F54D1FE…BC884AE0` | `4AFECCD2…E9156B64` |
| PLAYGROUND | ROOT | playground EETv2 NCA RootCA RSA 05/2026 | `61C1E3C7…7C604619` | `27626C8F…0B46E541` |
| PLAYGROUND | SUB | playground EETv2 NCA SubCA RSA 05/2026 | `464FFC1F…D60627CA` | `9EC23A59…48495177` |

- Plné hodnoty jsou v `02` 2.1; `subjektSha256` dopočte koder.
- **[MERGE]** `ZnameCaTest` přepočítá otisk, SKI a `subjektSha256` vlastním parserem a `Sha256` z veřejných DER [C6].
- Neopisovat z OpenSSL 4.1 `-fingerprint` s `-ext` (nestabilní výstup, ke 10).

### 3.2 Algoritmus

```kotlin
object KontrolaLeaf { fun over(leaf: X509Udaje): DuvodOdmitnuti? }   // JE_CA, KEY_USAGE, KLIC_NENI_RSA, KLIC_VELIKOST (2048–4096), KRITICKE_NEZNAME
//   LEAF_PRILIS_VELKY (DER > MAX_DER_CERTIFIKATU_B) se kontroluje jako první [O-20]
object KontrolaProstrediCertifikatu {
    fun vyhodnot(leaf: X509Udaje, ostatni: List<X509Udaje>, cil: EetEnvironment): VerdiktProstredi        // vždy ZnameCa.VYCHOZI
    internal fun vyhodnot(leaf: X509Udaje, ostatni: List<X509Udaje>, cil: EetEnvironment, zname: ZnameCa): VerdiktProstredi   // testy eet
}
sealed interface VerdiktProstredi {
    class Shoda internal constructor(val overeny: OverenyCertifikat, val zdroj: ZdrojUrceni /* ROOT|SUBCA|AKI|ZNAK_TESTU */,
                                     val rootOtisk: String?, val varovani: Set<VarovaniCertifikatu>) : VerdiktProstredi
    data class Odmitnuto(val duvod: DuvodOdmitnuti) : VerdiktProstredi
}
class OverenyCertifikat internal constructor(val prostredi: EetEnvironment, val leaf: X509Udaje, val alias: String)
enum class DuvodOdmitnuti { LEAF_PRILIS_VELKY, JE_CA, KEY_USAGE, KLIC_NENI_RSA, KLIC_VELIKOST, KRITICKE_NEZNAME,
                            JINE_PROSTREDI, ZNAK_TESTU, NEZNAMY_VYDAVATEL, ROZPOR_RETEZCE }
```

```
0  KontrolaLeaf.over(leaf) ≠ null → Odmitnuto
1  ostatni := certifikáty .p12 bez leaf (contentEquals), bez duplicit
2  sub  = c: c.subjekt.der ≡ leaf.vydavatel.der ∧ leaf.aki ≠ null ∧ c.ski ≠ null ∧ c.ski ≡ leaf.aki
   root = c: c.subjekt.der ≡ sub.vydavatel.der ∧ sub.aki ≠ null ∧ c.ski ≡ sub.aki ∧ c.jeSelfSigned
   (> 1 kandidát → ROZPOR_RETEZCE; neprovázané certifikáty se ignorují)
3  znaky: root známý (otisk) → +prostředí, ROOT;  sub známý → +prostředí, ?= SUBCA
          fallback [ODCHYLKA 16 5.10 bod 1]: žádné c ∈ ostatni se c.subjekt.der ≡ leaf.vydavatel.der
             ∧ leaf.aki ≡ zname.SUB.ski ∧ sha256(leaf.vydavatel.der) == zname.SUB.subjektSha256 → +prostředí, AKI
   [Q-4a-1 A, O-21] obnovená SubCA: sub se známým SKI a cizím otiskem = obnovenaSub, pokud sha256(sub.subjekt.der) == zname.SUB.subjektSha256
             ∧ je provázaná se známým rootem téhož prostředí → znak +prostředí, ROOT (Shoda); jinak (jiný subjekt, jiné prostředí, bez známého rootu) → ROZPOR
   sub ≠ null ∧ sub neznámý ∧ ¬obnovenaSub ∧ leaf.aki ∈ zname.ski → ROZPOR;  sub známý ∧ root ≠ null ∧ root neznámý → ROZPOR;  |znaky| > 1 → ROZPOR
4  OID jen leaf, prefix s tečkou: OID_PROD = "1.2.203.19122063.10.1.102."; OID_PG = {"…10.2.102.", "…10.4.102."}
   test  = PLAYGROUND ∈ znaky ∨ „playground“ v CN vydavatele (ignoreCase) ∨ OID_PG
   ostrá = PRODUKCE ∈ znaky ∨ OID_PROD
5  cil = PLAYGROUND [C10 A]: ostrá → (PRODUKCE ∈ znaky ? JINE_PROSTREDI : ROZPOR_RETEZCE)
                             PLAYGROUND ∈ znaky → Shoda(zdroj);  test → Shoda(ZNAK_TESTU) + VYDAVATEL_PG_NEZNAMY;  jinak NEZNAMY_VYDAVATEL
   cil = PRODUKCE: test → ZNAK_TESTU;  PRODUKCE ∈ znaky → Shoda (+ OID_NEZNAME bez OID_PROD);  jinak NEZNAMY_VYDAVATEL [C3 A]
6  Shoda → OverenyCertifikat(cil, leaf, AliasKlice.pro(cil, leaf.otiskSha256))
```

- **[ODCHYLKA `27` 2.4]** `cil` = `core.prostredi`: v release + vývojářský režim je PG/`JEN_OVERENI` legitimní. DB vzniká jen z `PovolenaDb` (`27` 2.2, CI P3).
- **[ODCHYLKA `16` 5.10 bod 1]** Fallback AKI + vydavatel se použije jen bez certifikátu vydavatele v `.p12`.
- **N-4 není bezpečnostní hranice** (`16` 5.10 bod 5). Hranicí je DB, endpoint a D12.
- `zname` je jen `internal`: produkční kód nemůže vyrobit `Shoda(PRODUKCE)` pro libovolný certifikát podvrženou sadou CA (bz d7).

### 3.3 Rozhodovací tabulka (výběr; úplná matice = test kap. 8.1)

| Obsah `.p12` (bez leaf) | OID leaf | DB PG | DB PRODUKCE |
|---|---|---|---|
| PG root + SubCA | 10.2.102.0.1 | **Shoda (ROOT)** | ZNAK_TESTU |
| PG SubCA | 10.4.102.x | Shoda (SUBCA) | ZNAK_TESTU |
| nic; AKI + vydavatel = PG SubCA | – | Shoda (AKI) | ZNAK_TESTU |
| jen PG root (neprovázaný s leaf); AKI + vydavatel = PG SubCA | – | Shoda (AKI) | ZNAK_TESTU |
| PG root + SubCA | 10.1.102.x.y | ROZPOR_RETEZCE | ZNAK_TESTU |
| nová PG CA (neznámá), CN „playground“ nebo OID 10.2 | * kromě 10.1.102.* (pak `ROZPOR_RETEZCE`) | Shoda (ZNAK_TESTU) + info [C10] | ZNAK_TESTU |
| PROD root + SubCA | 10.1.102.x.y | JINE_PROSTREDI | **Shoda (ROOT)** |
| PROD root + SubCA | chybí / jiné | JINE_PROSTREDI | Shoda + `OID_NEZNAME` |
| PROD root + SubCA | `…10.1.1020.x` (prefix bez tečky) | JINE_PROSTREDI | Shoda + `OID_NEZNAME` |
| PROD root + SubCA | 10.2.102.* | **JINE_PROSTREDI** | ZNAK_TESTU |
| PROD root + nová SubCA (provázaná) | 10.1.102.* | JINE_PROSTREDI | Shoda (ROOT) |
| nic; AKI + vydavatel = PROD SubCA | 10.1.102.* | JINE_PROSTREDI | Shoda (AKI) |
| obnovená SubCA: známé SKI, cizí otisk, stejný subjekt, provázaná se známým rootem téhož prostředí [Q-4a-1] | * | Shoda (ROOT) (PG) | Shoda (ROOT) (PROD); v cizí DB JINE_PROSTREDI / ZNAK_TESTU |
| SubCA se známým SKI, cizí otisk, jiný subjekt, jiné prostředí nebo bez známého rootu | * | ROZPOR_RETEZCE | ROZPOR_RETEZCE |
| PG SubCA pod PROD rootem | * | ROZPOR_RETEZCE | ROZPOR_RETEZCE |
| neznámý vydavatel bez znaku testu | – / `…10.1.1020.x` / 10.1.102.* | NEZNAMY_VYDAVATEL (u 10.1.102.* ROZPOR_RETEZCE) | NEZNAMY_VYDAVATEL [C3] |

---

## 4. `.p12`, úložiště klíčů a podpis (E9, `eet`)

### 4.1 API

```kotlin
// cz.ok3nko.eet.crypto (AliasKlice: cz.ok3nko.eet.certifikat, O-11)
expect object P12Import { fun nacti(p12: ByteArray, heslo: CharArray): VysledekNacteni }   // mimo hlavní vlákno; heslo nulováno
sealed interface VysledekNacteni {
    class Ok(val p12: NactenyP12) : VysledekNacteni
    data class Chyba(val druh: ChybaP12, val platformniKod: Long?, val puvod: String) : VysledekNacteni
}
enum class ChybaP12 { PRILIS_VELKY, HESLO_NEBO_SOUBOR, POSKOZENY, BEZ_KLICE, VICE_KLICU, BEZ_CERTIFIKATU, PLATFORMA }

class NactenyP12 internal constructor(/* platformní klíč */) : AutoCloseable {
    val certifikatDer: ByteArray; val ostatniDer: List<ByteArray>    // kopie
    override fun close(); override fun toString() = "NactenyP12(***)"
    companion object { @TestovaciApiEet fun testovaci(certifikatDer: ByteArray, ostatniDer: List<ByteArray>): NactenyP12 }  // bez klíče
}
@RequiresOptIn(level = RequiresOptIn.Level.ERROR) annotation class TestovaciApiEet

object AliasKlice { fun pro(p: EetEnvironment, otiskSha256: String): String; fun platny(p: EetEnvironment, alias: String): Boolean }

expect class KlicoveUloziste() {
    fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice      // kap. 4.1.1
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean                                // idempotentní
    fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu      // metadata i klíč (PR 7)
    fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean
    fun seznam(prostredi: EetEnvironment): List<String>
    fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray?
    fun zapsaneVTomtoBehu(): Set<String>                                                       // pro úklid ve fázi 4
    fun smazAliasSpiku(): Boolean                                                              // Android eet-pokladni-certifikat; iOS true
    /** [F7] signatura UlozisteKlicu.podepisovac; bez I/O; nekešuje; chyby až v sign(). */
    fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner
}
internal expect class ZamekKlicu() { fun <T> s(blok: () -> T): T }   // JVM/Android ReentrantLock, iOS NSLock (op d3; bez nové závislosti)

sealed interface UlozeniKlice {
    data class Ulozeno(val novy: Boolean, val vymenen: Boolean = false)
    data object ParNesouhlasi                 // klíč z .p12 netvoří pár s certifikátem – nic nezapsáno
    data object JinyKlicPodAliasem
    data class Nedostupne(val kod: Long?)
    data class Chyba(val puvod: String)        // mj. "typKlice-*", "vymena", "atributy", "vicePolozek", "produkceVDebug", "testovaci"
}
sealed interface OvereniKlice { data object Ok; data object Nesouhlasi; data class Chyba(val druh: DruhChybyPodpisu, val kod: Long?) }
sealed interface StavAliasu { data object Ano; data object Ne; data class Nedostupny(val kod: Long?) }
expect object OvereniPodpisuRsa { fun over(certifikatDer: ByteArray, data: ByteArray, podpis: ByteArray): Boolean }
```

#### 4.1.1 `uloz` (pod `ZamekKlicu`, všechny platformy)

```
0  overeny.leaf.der ≡ p12.certifikatDer, jinak Chyba("nesoulad"); dál jen overeny.leaf.der (kopie)
1  PÁR V PAMĚTI:
   a) typ: JVM/Android RSAPrivateCrtKey → (n, e) z klíče; jen RSAPrivateKey (Android 12: Conscrypt
      OpenSSLRSAPrivateKey z PKCS12) → n z klíče, e z leaf; iOS RSA SecKey; jinak Chyba("typKlice-verejny"),
      certifikát bez RSA Chyba("typKlice-pkcs1")                                                    (op d5, O-52)
   b) (n, e) veřejného klíče z privátního ≡ (rsaModul, rsaExponent) leaf; u klíče bez e jen shoda modulu (op d12)
   c) zkušební podpis klíčem v PAMĚTI + OvereniPodpisuRsa.over(leaf.der, …)                         (bz d1)
   b) nebo c) selže → ParNesouhlasi, nic nezapsáno
2  pod aliasem nic → zapiš → Ulozeno(novy = true); alias do zapsaneVTomtoBehu
3  pod aliasem klíč: (n, e) uloženého ≡ leaf?
     ne  → JinyKlicPodAliasem (nikdy nenahradit)
     ano → zkušební podpis uloženým klíčem:
             OK                       → Ulozeno(false) (iOS: atributy + metadata, kap. 4.3)
             KLIC_DOCASNE_NEDOSTUPNY  → Nedostupne
             jiná chyba               → ŘÍZENÁ VÝMĚNA téhož páru (ověřen v kroku 1; op D3, op d2, bz d2):
                Android: setEntry na TENTÝŽ alias (atomické nahrazení; i když byla chyba přechodná – API 31/32 ji
                         neodliší –, nahrazení týmž párem je neškodné)
                iOS:     smaz klíče (tag) → zápis; selhání zápisu → Chyba("vymena") (→ UlozeniSelhalo „zkuste znovu“,
                         log W); klíč téhož páru je dál v .p12 a další import ho zapíše
                → Ulozeno(novy = true, vymenen = true)
```

- **Invariant:** klíč pod aliasem se nikdy nenahradí **jiným párem**. Výměna je povolená jen po kroku 1.
- **`sign()` při každém volání:** klíč pod aliasem → shoda (n, e) s DER z parametru (parsovaný při vytvoření, chyba až v `sign()`) → podpis. Neshoda nebo chybějící klíč → `KLIC_CHYBI`.
- **`ZamekKlicu`:** `uloz`, `smaz` a výměna běží pod jedním procesním zámkem (bz D6). `zapsaneVTomtoBehu` slouží úklidu ve fázi 4.

### 4.2 Android (`androidMain`)

| Krok | Volání |
|---|---|
| načtení | `KeyStore("PKCS12").load` (volající na `Dispatchers.Default`), právě jeden `isKeyEntry`, ostatní certifikáty, heslo `fill(0)` |
| pár | `RSAPrivateCrtKey.modulus/publicExponent`, jen `RSAPrivateKey` (API 31: Conscrypt `OpenSSLRSAPrivateKey`) → modul z klíče, exponent z certifikátu; + `Signature` v paměti + ověření; jiný typ → `Chyba("typKlice-verejny")`, klíč mimo JCA → `Chyba("typKlice-jca")` (O-52) |
| zápis | `setEntry(alias, PrivateKeyEntry(klic, řetězec), KeyProtection.Builder(PURPOSE_SIGN).setDigests(SHA256).setSignaturePaddings(RSA_PKCS1).build())`; `containsAlias` předem (krok 2/3) |
| shoda uloženého | modul z `(getKey(alias) as RSAKey).modulus`, exponent z `getCertificate(alias)` |
| zakázáno | `setUnlockedDeviceRequired`, `setUserAuthenticationRequired`, `setIsStrongBoxBacked`, `setUserConfirmationRequired` |
| podpis | `load(null)` → `getKey` (null → `KLIC_CHYBI`) → shoda (n, e) → `Signature("SHA256withRSA")` |
| úroveň | `KeyInfo.securityLevel` jen do diagnostiky |

- **Přechodné chyby:** API 33+ `isTransientFailure` → `KLIC_DOCASNE_NEDOSTUPNY`; **API 31–32 vše `PODPIS`** [D].
- Klíč v AKS je neexportovatelný. `PrivateKey` z PKCS12 zůstane v haldě do GC (přijato).
- **CVE-2026-13586** (BC PKCS#12): mimo hlavní vlákno + 64 KiB, jinak přijaté riziko [D].

### 4.3 iOS (`iosMain`) – Keychain [C2 A]

| Položka | Třída | Atributy (společná funkce `zakladniAtributy()`, bz d5) | Data |
|---|---|---|---|
| privátní klíč | `kSecClassKey`, `KeyClassPrivate`, `KeyTypeRSA` | `ApplicationTag` = `"cz.ok3nko.pokladna.eet." + alias`; `ApplicationLabel` (viz níže); `Label` = alias; `IsPermanent`; **`Accessible` = `AfterFirstUnlockThisDeviceOnly`**; `Synchronizable` = false | ref / `CFData` |
| metadata ([K2 A]) | `kSecClassGenericPassword` | `Service` = `"cz.ok3nko.pokladna.eet." + PLAYGROUND\|PRODUKCE`, `Account` = alias, `Generic` = instalace, `Accessible` a `Synchronizable` jako u klíče | DER (veřejný) |

- **`ApplicationLabel` (bz d3):** SHA-1 se v Kotlinu nepočítá (formát SDK nezaručuje).
  - Při `uloz` se label vezme ze `SecKeyCopyAttributes(SecKeyCopyPublicKey(klíč))`.
  - Při vytvoření podepisovače se z `rsaPkcs1` sestaví veřejný `SecKey` přes `SecKeyCreateWithData` (paměť, ne Keychain) a label se vezme z jeho atributů.
  - Koder testem ověří, že label položky privátního klíče = label veřejného klíče.
- **Dotazy pro podpis a shodu:** tag **a** `ApplicationLabel`, `kSecMatchLimitAll`, právě 1 položka. Jinak `Chyba("vicePolozek")` (import), resp. `PODPIS` (podpis).
- **`smaz`:** nejdřív metadata, pak klíč **podle tagu bez labelu** (smaže i zbloudilé položky; bz d4); −25300 = OK.
- **Zápis klíče** (op D8, **bez varianty identita**, bz 1), v tomto pořadí:
  1. `kSecValueRef` = `SecKeyRef`;
  2. `SecKeyCopyExternalRepresentation` → **jen `CFData`**, bez `toByteArray()`, do `kSecValueData`, ihned `CFRelease` – funkce `zapisKlicPresData` ve vlastním souboru.

  Identita (`SecIdentityRef`) se nepoužije: založila by klíč bez našeho tagu (dotazy by ho nenašly, `smaz` by ho nesmazal) a `kSecClassCertificate` s EIČ/RČ, která přežije odinstalaci.
- **Atributy u existující položky** (bz D4): čtení `kSecReturnAttributes`; při jiném `Accessible`/`Synchronizable` `SecItemUpdate`, při selhání `Chyba("atributy")`.
- **`existuje`:** `Ano` jen s metadaty (se shodnou instalací, je-li zadaná) **i** klíčem.
- **`sign`:** −25308 → `KLIC_DOCASNE_NEDOSTUPNY`, −25300 → `KLIC_CHYBI`; pak shoda (n, e) a `SecKeyCreateSignature`.

| Stav zařízení | Čtení a podpis | Zápis a mazání |
|---|---|---|
| po prvním odemčení, zamčeno | funguje (S8) | funguje |
| před prvním odemčením | `KLIC_DOCASNE_NEDOSTUPNY` (D-f) | `Nedostupne(−25308)` |

**Neexportovatelnost [ODCHYLKA `28` bz 6(c)] – otevřené [C7]:**

- `kSecAttrIsExtractable`/`IsSensitive` jsou atributy macOS. `SecKeyCopyExternalRepresentation` selže jen u Secure Enclave nebo čipové karty a SE RSA neumí. Kód v našem procesu tedy softwarový klíč exportovat umí.
- **Zbytkové riziko:**
  - odpovídá U7 (jailbreak, mimo rozsah `16` kap. 11), protože do procesu podepsaného App Storem se cizí kód bez jailbreaku nedostane;
  - a debug buildům s `get-task-allow` (připojený debugger); ostrý provoz ve vývojové instalaci blokuje pojistka P11 (`27` kap. 3), ale vlastní build podepsaný identitou autora (stejné ID a tým, tedy stejná skupina Keychainu) na odemčeném spárovaném iPhonu ji může vynechat (`54` kap. 4.5);
  - na rozdíl od Androidu, kde klíč z AKS nevytáhne ani root.
- **Opatření (C7 A):** `ThisDeviceOnly`, bez synchronizace a skupiny, jediná exportní cesta `zapisKlicPresData` hlídaná CI, fakt ověřit na iPhonu.

**Další fakta:**

- `SecPKCS12Import` do Keychainu nezapisuje.
- Položky přežijí odinstalaci (`PRIVACY.md`, kap. 14).
- `kSecImportItemCertChain` obvykle obsahuje i leaf; koder ověří SubCA a root.

### 4.4 JVM

`P12Import` přes JDK. `KlicoveUloziste` používá procesní mapu (nová instance klíč najde), testy ji čistí `internal fun vycistitProTesty()`.

### 4.5 Chyby bez obsahu

- Žádné `e.message`, `"$e"`, `toString()` výjimky ani `localizedDescription` – jen `PuvodChyby.z(e)` + platformní kód. Platí i pro `DiagnostikaScreen.kt:98, 109`.
- iOS −25293/−25264 → `HESLO_NEBO_SOUBOR`, −26275 → `POSKOZENY`; Android/JVM → `HESLO_NEBO_SOUBOR` [D].
- Heslo, `.p12`, DER, alias ani EIČ se nelogují.

### 4.6 `P12Loader`

- Jen testy a diagnostika: obal nad `P12Import`, podpis v paměti, na Androidu bez AKS.
- `LoadedCertificate.notAfter` z parseru, nové `platnyDo`, `eic` z CN.

---

## 5. Import v `core` (N13, `16` 5.10) [C1 A]

### 5.1 API

```kotlin
// core.platform – implementuje shared (SpravaKlicuPlatforma nad KlicoveUloziste); core volání obalí
interface SpravaKlicu {
    fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean
}
// core.konfigurace – PokladnaCore.spravaCertifikatu(klice): SpravaCertifikatu (obal; mutex PokladnaCore.zamekCertifikatu, jeden na DB)
interface SpravaCertifikatu {
    suspend fun importuj(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu> = emptySet()): ImportVysledek
    suspend fun aktivni(): ProdejVysledek<InfoCertifikatu?>
}
// cz.ok3nko.eet.certifikat (v `eet`, odkazuje na něj Shoda.varovani; core ho jen používá, O-10)
enum class VarovaniCertifikatu(val vyzadujePotvrzeni: Boolean) {
    OID_NEZNAME(true), EIC_JINY_NEZ_POKLADNA(true),
    EIC_FRONTA_JINY(true),        // [C12 A]
    VYDAVATEL_PG_NEZNAMY(false),  // [C10 A]
    BRZY_KONCI(false),            // platny_do ≤ tedRef + 30 dní (PrahyCertifikatu, 49)
}
enum class ZmenaCertifikatu { NOVY, ZNOVU_AKTIVOVAN, KLIC_OBNOVEN, BEZ_ZMENY }
sealed interface ImportVysledek {
    data class Aktivovan(val id: Long, val zmena: ZmenaCertifikatu, val info: Set<VarovaniCertifikatu>)
    data class VyzadujePotvrzeni(val varovani: Set<VarovaniCertifikatu>, val neodeslanychJinyEic: Int = 0)
    data class Odmitnut(val duvod: DuvodOdmitnutiImportu)
    data class KlicNedostupny(val kod: Long?); data class UlozeniSelhalo(val puvod: String)
    data object OvereniPodpisuSelhalo; data object Neaktualni
    data class DbNedostupna(val zdravi: ZdraviDb); data object Zavreno; data class Chyba(val typ: String)
}
sealed interface DuvodOdmitnutiImportu {
    data class Parser(val chyba: ChybaDer, val vRetezci: Boolean); data class Prostredi(val duvod: DuvodOdmitnuti)
    data object Prosly                      // platny_do ≤ tedRef + 600
    data object JesteNeplati                // [C11 A] platny_od > tedRef + 600
    data object ParNesouhlasi; data object KlicNesouhlasi; data object KolizeAliasu; data object PrilisMnohoCertifikatu
}
class InfoCertifikatu(val id: Long, val eic: String?, val platnyOd: Long, val platnyDo: Long, val otisk16: String, val vydavatel: String)
```

**Potvrzení varování [D]:** UI (fáze 4) drží `NactenyP12` ve ViewModelu jen po dobu dialogu. Zavře ho při zrušení, `onCleared` nebo po 5 min. Heslo se nedrží; nic z toho nejde do `rememberSaveable`/`SavedStateHandle`.

### 5.2 Postup

```
importuj(p12, potvrzena) = core.zamekCertifikatu.withLock { vysledek("Import certifikátu") {
  zdravi ≠ OK → DbNedostupna;  ostatniDer.size > 8 → Odmitnut(PrilisMnoho…)
  // 1. eet, čisté (Dispatchers.Default)
  leaf  = DerCteni.certifikat(p12.certifikatDer, MAX_DER_CERTIFIKATU_B) → Chyba → Odmitnut(Parser(_, false))
  chain = ostatniDer.map { DerCteni.certifikat(it, MAX_DER_CA_B) }      → Chyba → Odmitnut(Parser(_, true))
  verdikt = KontrolaProstrediCertifikatu.vyhodnot(leaf, chain, core.prostredi) → Odmitnuto → Odmitnut(Prostredi)
  ov = verdikt.overeny                                       // dál jen ov.leaf (kopie DER)
  // 2. čtení DB
  tedRef = max(core.ted(), casFs, datPrijOvereny)            // jako fronta 28 8.1; v PRODUKCI do fáze 5 = ted (casFs i datPrijOvereny null bez ověřeného podpisu)
  ov.leaf.platnyDo ≤ tedRef + 600 → Odmitnut(Prosly)
  ov.leaf.platnyOd > tedRef + 600 → Odmitnut(JesteNeplati)   [C11 A]
  var = verdikt.varovani + EIC_JINY_NEZ_POKLADNA? + EIC_FRONTA_JINY?(neodeslaneJinyEic(leaf.eic) > 0) + BRZY_KONCI?
  nepotvrzená → VyzadujePotvrzeni(var, n)
  radek = podleOtisku(otisk);  radek == null ∧ aliasExistuje(ov.alias) → Odmitnut(KolizeAliasu)
  // 3.–5. klíč (Dispatchers.IO)
  u = klice.uloz(ov, p12, instalace)
      ParNesouhlasi → Odmitnut(ParNesouhlasi); JinyKlicPodAliasem → Odmitnut(KlicNesouhlasi)
      Nedostupne → KlicNedostupny; Chyba → UlozeniSelhalo
  o = klice.overUlozeny(prostredi, ov.alias, ov.leaf.der)
      Nesouhlasi → if (u.novy) klice.smaz(ov.alias); OvereniPodpisuSelhalo      // op d2: mazat jen při Nesouhlasi
      Chyba(KLIC_DOCASNE…) → KlicNedostupny            // klíč ověřeného páru zůstává
      Chyba(jiná)          → OvereniPodpisuSelhalo     // klíč zůstává; další import → řízená výměna
  // 6. transakce (NonCancellable); znovu ověřit db_info.prostredi a podleOtisku
  r = tx {
    pred = aktivni().id; radek = podleOtisku(otisk); rez = pokusQueries.maxId()                 // řez certifikátu (kap. 5.7)
    when {
      radek != null ∧ radek.id == pred →                                                // op D-v2-1 (ne null == null)
          audit IMPORT("id=<id>;otisk=;opakovany=1;klic=OBNOVEN|EXISTOVAL;pokus=<rez>")
          zmena = u.novy ? KLIC_OBNOVEN : BEZ_ZMENY
      radek != null →                                                                   // ZNOVU (op D-v2-3)
          (u.novy ? audit IMPORT("id=<radek>;otisk=;opakovany=1;klic=OBNOVEN;pokus=<rez>"))
          audit AKTIVACE("id=<radek>;predchozi=<pred|->;zmena=ZNOVU;pokus=<rez>")
          deaktivovat(); aktivovat(radek.id) == 1                                         zmena = ZNOVU_AKTIVOVAN
      else →                                                                            // NOVY (op D1)
          deaktivovat(); vlozit(…, aktivni = 0); id = vlozenoId()
          audit IMPORT("id=<id>;otisk=;zdroj=;potvrzeno=") ; audit AKTIVACE("id=<id>;predchozi=;zmena=NOVY;pokus=<rez>")
          aktivovat(id) == 1                                                              zmena = NOVY
    } }
  selhání transakce → Chyba/DbNedostupna; KLÍČ SE NEMAŽE (nejistý commit; další import idempotentní)
  // 7. po commitu (NonCancellable): úklid [C8 A] – smaz(alias) jen u neaktivních certifikátů této DB s platny_do < tedRef,
  //    nic, dokud existují nevyřešené odložené DB; chyba → log W bez aliasu
  // 8. háček: core.poAktivaciCertifikatu.po(zmena) – scope.launch, nikdy neblokuje (kap. 5.7)
  Aktivovan(id, zmena, info)
}}
```

- **Pořadí v transakci:** v každé větvi je poslední `udalost` před `aktivovat` záznam `CERTIFIKAT_AKTIVACE` s `id=<aktivovaný>;`. Tak to vyžaduje trigger z kap. 14.
- **[ODCHYLKA `16` 5.10 krok 8]** audit v transakci.
- **[ODCHYLKA `16` 5.10 krok 7, `02` 3.6 bod 7]** mazání podle [C8].
- Rozhodnutí zařízení import nemění (K3r). `JEN_OVERENI` i zavřená B-2 import povolí.

### 5.3 Stavy a přechody (certifikát × klíč)

| Stav | Import téhož `.p12` | Import jiného `.p12` | Podpis |
|---|---|---|---|
| prázdná DB | → NOVY | – | `CERT_NEPOUZITELNY` |
| aktivní / klíč OK | → BEZ_ZMENY | → NOVY; předchozí neaktivní, klíč do vypršení [C8 A] | OK |
| aktivní / klíč chybí | → KLIC_OBNOVEN | → NOVY | `KLIC_CHYBI` → `PODPIS` |
| aktivní / klíč téhož páru nepodepisuje | řízená výměna → KLIC_OBNOVEN (iOS: selhání zápisu → `UlozeniSelhalo`, zkusit znovu) | → NOVY | `PODPIS` |
| neaktivní / klíč smazán (vypršel) | → `Prosly` | – | – |
| neaktivní / klíč existuje | → ZNOVU_AKTIVOVAN | – | – |
| osiřelý klíč (pád mezi 5 a 6) | → NOVY (`Ulozeno(false)`) | zůstane (kap. 14) | – |
| `.p12` s cizím certifikátem | `ParNesouhlasi`, nic nezapsáno | – | – |
| alias s jiným párem | `KlicNesouhlasi` | – | – |

**Invarianty:**

- nejvýš jeden aktivní;
- řádek se nemaže ani nemění, kromě `aktivni`;
- klíč pod aliasem nikdy jiným párem;
- mazat se smí jen klíč neaktivního řádku podle [C8], nebo nově zapsaný klíč s výsledkem `Nesouhlasi`.

### 5.4 Labely (bez DDL)

```sql
-- Certifikat.sq
podleOtisku:         SELECT id, alias, aktivni FROM certifikat WHERE otisk_sha256 = :otisk;
aliasExistuje:       SELECT EXISTS (SELECT 1 FROM certifikat WHERE alias = :alias);
aktivni:             SELECT id, alias, der, eic, platny_od, platny_do, otisk_sha256, vydavatel FROM certifikat WHERE aktivni = 1;   -- jediný label (sjednoceno s PR 6; zrušeny aktivniId, aktivniInfo, eicAktivniho, aktivniAlias)
proslychNeaktivnich: SELECT alias FROM certifikat WHERE aktivni = 0 AND platny_do < :tedRef;
deaktivovat:         UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1;
aktivovat:           UPDATE certifikat SET aktivni = 1 WHERE id = :id AND aktivni = 0;
vlozenoId:           SELECT last_insert_rowid();
-- řez: pokusQueries.maxId (PR 6); label maxIdPokusu zrušen
-- Trzba.sq
neodeslaneJinyEic:   SELECT count(*) FROM trzba WHERE stav_eet IN ('CEKA', 'ODMITNUTA') AND eic_popl IS NOT :eic;
```

Sloupce:

- `subjekt`/`vydavatel` = `zobrazeni()`;
- `eic` = CN, je-li EIČ;
- `vydavatel_aki` = hex;
- `root_otisk` = otisk známého rootu z řetězce;
- `politika_oid` = OID politik leaf oddělené čárkou (≤ 200 zn.);
- `platny_od`/`platny_do`;
- `importovan` = `ted`.

### 5.5 Audit a logy

| Typ | `detail` (bez EIČ, aliasu, subjektu) |
|---|---|
| `CERTIFIKAT_IMPORT` | nový: `id=<id>;otisk=<16 hex>;zdroj=ROOT\|SUBCA\|AKI\|ZNAK_TESTU;potvrzeno=<V,…>\|-` · opakovaný: `id=<id>;otisk=<16 hex>;opakovany=1;klic=OBNOVEN\|EXISTOVAL;pokus=<max id pokusu>` |
| `CERTIFIKAT_AKTIVACE` | `id=<id>;predchozi=<id>\|-;zmena=NOVY\|ZNOVU;pokus=<max id pokusu>` |

- `pokus=` je **řez certifikátu**: pokusy s `id ≤ pokus` vznikly před aktivací nebo obnovou klíče (kap. 5.7).
- Zápis jen v `SpravaCertifikatuImpl.kt` (Z17). Log: I `id`, `zmena`; W `simpleName`.

### 5.6 EIČ v konfiguraci (`25` kap. 17)

`VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT`: v `upravPokladnu` při změně `eic_popl`, v `zalozPokladnu` vždy při aktivním certifikátu s jiným EIČ. Jen varování s potvrzením.

### 5.7 Fronta: háček a řez certifikátu [C5 A] [28]

```kotlin
internal fun interface PoAktivaciCertifikatu { fun po(zmena: ZmenaCertifikatu) }   // PokladnaCore; výchozí no-op
```

**Zapojení háčku:**

- `NOVY`, `ZNOVU_AKTIVOVAN`, `KLIC_OBNOVEN` → `scope.launch { fronta.zpracuj(Spoustec.CERTIFIKAT) }`;
- `BEZ_ZMENY` → `zpracuj(Spoustec.PLAN)`: respektuje globální backoff, opakovaný import téhož `.p12` ho tedy neobchází (ke B).

Nic jiného: žádné `uvolnitBlokaci`, `ZASAH_BLOKACE` ani `RUCNE` (op K1).

**Požadavek na PR 6 / `28` v4 – řez certifikátu v odvození blokací (op D-v2-2, ke A):**

1. `rezAktivace` = `pokus` z posledního `CERTIFIKAT_AKTIVACE` s `id=<aktivní certifikát>`, jinak 0.
2. `rezKlice` = `max(rezAktivace, pokus z posledního CERTIFIKAT_IMPORT s opakovany=1 aktivního certifikátu)`.
3. **`CERTIFIKAT_ODMITNUT`** se odvodí jen z `r1` s `id > rezAktivace`. Nová aktivace (`NOVY`, `ZNOVU`) je „změna certifikátu“ podle R17. Po A→B→A tak kód 4 od A **neplatí**; první nový kód 4 blokaci obnoví – nejvýš jeden pokus.
4. **`PODPIS`** (všechny zdroje: `KLIC_CHYBI`/`PODPIS`, D-f, 6× `ZASTARALA`) se odvodí jen z pokusů s `id > rezKlice`. Obnova klíče nebo opakovaný import se zdařeným zkušebním podpisem (Android 31/32) ji uvolní.
5. **`EIC`, `SYSTEMOVA`, `ODPOVED_PROSTREDI`** se řezem certifikátu nemění (dál jen `ZASAH_BLOKACE`, verze, …).
6. **`Spoustec.CERTIFIKAT`** = obyčejný spouštěč ignorující globální backoff [F3], **bez paměťové větve** „jako N14“. N14 zůstává jen pro situaci bez importu.

Řez je v DB, takže přežije pád mezi commitem a `launch`: po restartu spustí dávku `START` a uvolnění platí.

**[MERGE] (op D5) – SPLNĚNO v PR 4b (commit a53cc35):** háček zapojil druhý mergnutý PR (4b po PR 6). `PokladnaCore.init`: `poAktivaciCertifikatu = PoAktivaciCertifikatu { z -> frontaImpl.poAktivaciCertifikatu(zmena = z != ZmenaCertifikatu.BEZ_ZMENY) }`. `HakAktivaceFrontaTest` přepsán na skutečný import: případy a–e (kap. 14) + restart mezi commitem a háčkem, `KLIC_OBNOVEN`, `BEZ_ZMENY` po `PODPIS`, certifikát s `platny_od` v budoucnosti → plán na `platny_od + 60 s` (Q-4b-2 A), `hacekNeblokujeImport`. Pasivní fronta háček ignoruje (O-50).

---

## 6. `shared`

### 6.1 `SpravaKlicuPlatforma`

- `SpravaKlicuPlatforma(uloziste: KlicoveUloziste, sestaveni: SestaveniInfo) : SpravaKlicu`: delegace pod `ZamekKlicu`.
- **V debug (`sestaveni.jeLadici`) odmítne `overeny.prostredi == PRODUKCE` bez I/O** (`Chyba("produkceVDebug")`, bz 2). Pojistka: debug graf PRODUKCE DB nemá (`27`).
- `UlozisteKlicu(uloziste::podepisovac)` (PR 6/7).

### 6.2 Diagnostika [C4 A] (jen `debug`)

- **Logika** v `DiagnostikaCertifikatuViewModel` (test v `androidHostTest`). `DiagnostikaScreen` zůstává výjimkou z „texty v resources“ [ODCHYLKA `13`, existující].
- **Funkce:**
  1. **Načíst `.p12`:** `P12Import` → parser → `vyhodnot(…, PLAYGROUND)` a `vyhodnot(…, PRODUKCE)` (dvě explicitní volání, CI P3).
     - **Při `Shoda(PRODUKCE)` ViewModel hned zavře `NactenyP12`** a zobrazí jen „produkční certifikát – v debug se nezpracovává“. Nic dalšího se s ním nedělá: golden test, uložení ani výpis subjektu.
     - Jinak zobrazí CN/EIČ, platnost, otisk16, CN vydavatele, OID, zdroj a `ChybaDer`.
     - **Poctivě:** produkční `.p12` se v debug procesu dostane do paměti (klíč) do okamžiku verdiktu. Vydavatele nejde zjistit bez otevření `.p12`.
  2. Golden test (jen PG).
  3. Uložit klíč přes `SpravaKlicuPlatforma` (jen `Shoda(PLAYGROUND)`) + `overUlozeny`.
  4. Podepsat uloženým klíčem i po restartu (`seznam` → `ulozenyCertifikat` → `podepisovac`).
  5. `smazAliasSpiku()`.
- **S6** mimo aplikaci: JVM test `ProdukcniCertifikatIT` (bz d10):
  - Gradle předá jen **cestu** (`EET_PROD_P12`, `EET_PROD_P12_HESLO`, cesty k souborům mimo repo) jako proměnnou prostředí;
  - soubory čte test **za běhu** a nedeklarují se jako vstup úlohy (configuration cache);
  - test se nekešuje (`outputs.upToDateWhen { false }`);
  - **výstup bez subjektu a EIČ** (stdout jde do `build/test-results/*.xml`): jen verdikt, zdroj, OID a platnost.

---

## 7. Chybové stavy (souhrn)

| Kde | Stav | Výsledek | Co dál (UI fáze 4) |
|---|---|---|---|
| `P12Import` | `PRILIS_VELKY`, `HESLO_NEBO_SOUBOR`, `POSKOZENY`, `BEZ_KLICE`, `VICE_KLICU`, `BEZ_CERTIFIKATU`, `PLATFORMA` | před core | soubor nebo heslo |
| parser | `ChybaDer` | `Odmitnut(Parser)` | jiný soubor; R1 |
| leaf, N-4 | `KontrolaLeaf`, `JINE_PROSTREDI`, `ZNAK_TESTU`, `NEZNAMY_VYDAVATEL`, `ROZPOR_RETEZCE` | `Odmitnut(Prostredi)` | správný `.p12` |
| leaf, velikost | `LEAF_PRILIS_VELKY` (DER > 6 000 B) | `Odmitnut(Prostredi)` | „Certifikát je příliš velký pro zprávu EET.“ |
| platnost | `Prosly` | odmítnuto | nový certifikát |
| platnost | `JesteNeplati` [C11] | odmítnuto | „Certifikát ještě neplatí. Zkontrolujte datum a čas v telefonu, nebo importujte po <platny_od>.“ |
| varování | `OID_NEZNAME`, `EIC_JINY_NEZ_POKLADNA`, `EIC_FRONTA_JINY` [C12] | `VyzadujePotvrzeni` | potvrdit; u `EIC_FRONTA_JINY` „N neodeslaných tržeb bude podepsáno certifikátem jiného EIČ; nejdřív je doslat“ |
| pár, klíč | `ParNesouhlasi`, `KlicNesouhlasi`, `KolizeAliasu` | odmítnuto | jiný soubor / podpora |
| klíč | `Nedostupne` | `KlicNedostupny` | odemknout, znovu |
| klíč | `Chyba` (`typKlice-*`, `vymena`, `atributy`, `vicePolozek`, `produkceVDebug`) | `UlozeniSelhalo` | znovu / podpora |
| ověření | `Nesouhlasi` / chyba | `OvereniPodpisuSelhalo` (nový klíč smazán jen u `Nesouhlasi`) | podpora / znovu |
| DB | zavřená, poškozená, nejistý commit | `Zavreno`, `DbNedostupna`, `Chyba` (klíč zůstává) | znovu |
| po commitu | úklid nebo háček | `Aktivovan` (log W) | nic |
| podpis (fronta) | `KLIC_CHYBI`, `KLIC_DOCASNE…`, `PODPIS` | `PODPIS` / D-f | znovu importovat `.p12` → `KLIC_OBNOVEN` nebo `BEZ_ZMENY` → řez `PODPIS` (kap. 5.7) |

---

## 8. Testy

### 8.1 `eet` `commonTest`

- **`DerCteniTest`:** 3 PG leaf (`FsVzory`) + 4 CA [C6]; pole, časy (`openssl x509 -dates`), provázání, politiky, otisky.
- **`DerPrisnostTest`:** každé pravidlo kap. 2.2 kladně i záporně, mimo jiné:
  - `0x83`/`0x84`, `0x81` < 128;
  - přetečení OID, 5 ATV v RDN, `max = 9 000`;
  - čas s `+5` a s ne-ASCII číslicí → `CAS`, ne `INTERNI`;
  - známé rozšíření s daty navíc v `extnValue` → `NADBYTECNA_DATA`;
  - neznámé kritické → `Ok` s `kritickaNeznama`;
  - hluboké kvalifikátory politik.
- **`DerFuzzTest`** (pevný seed; JVM 20 000 iterací, iOS 2 000): nehází, **nikdy `INTERNI`**, `Ok` konzistentní. Android: `eet` nemá Android host testy, fuzz na Androidu neběží (bytecode shodný s JVM); `actual` se doplní, až host testy vzniknou.
- **`CasDerTest`, `KontrolaLeafTest`.**
- **`KontrolaProstrediTest`** (přes `internal` přetížení se syntetickou `ZnameCa` + veřejné s `VYCHOZI`):
  - **všechny řádky kap. 3.3**;
  - řetězec s leaf a duplicitami; null SKI/AKI; kopie `ByteArray`; OID jen na CA;
  - `OverenyCertifikat` jen při `Shoda` a s aliasem cíle.
- **`ZnameCaTest`, `LimitDerObalkyTest`** [MERGE]; **`AliasKliceTest`**.
- **`UlozisteKlicuKontrakt`** (efemérní klíče a certifikáty z `DerStavitele`, nic tajného v gitu):
  - zápis, opakování, jiný pár pod aliasem;
  - **cizí certifikát → `ParNesouhlasi`, nic nezapsáno**;
  - **klíč se správným (n, e), ale chybným d → `ParNesouhlasi`** (zkušební podpis, bz d1);
  - jiný typ klíče → `Chyba("typKlice-verejny")`;
  - klíč jen `RSAPrivateKey` bez veřejného exponentu (úplné PKCS#8): uloží se a podepíše; cizí modul i stejný modul
    s jiným e v certifikátu → `ParNesouhlasi`, nic nezapsáno (iOS takový klíč nemá – případ nic nedělá; O-52);
  - řízená výměna (iOS přes fake `KeychainApi`, JVM injekcí; Android atomické `setEntry`);
  - iOS: selhání zápisu po smazání → `Chyba("vymena")`, další `uloz` projde;
  - `existuje` bez metadat nebo bez klíče → `Ne`;
  - `smaz` smaže i zbloudilou položku se stejným tagem;
  - nová instance klíč najde;
  - `zapsaneVTomtoBehu`.

### 8.2 Platformní

- **`jvmTest`:**
  - `DerDiferencialniJvmTest` (my přijmeme a JDK odmítne = selhání; `INTERNI` = selhání; jen JVM, výsledek závisí na verzi JDK);
  - `P12ImportJvmTest`, `UlozisteKlicuJvmTest`;
  - `ProdukcniCertifikatIT` (kap. 6.2).
- **`iosSimulatorArm64Test`:** (skutečný Keychain na simulátoru i v CI [Q-4b-1 A], kap. 12a)
  - kontrakt;
  - **zpětné čtení atributů klíče i metadat pro každou vynucenou variantu zápisu (ref, `CFData`)** (bz d5);
  - label položky = label veřejného klíče z `SecKeyCreateWithData`;
  - dvě položky se stejným tagem → `vicePolozek`;
  - oprava atributů;
  - golden přes `EET_P12_DIR`;
  - `kSecImportItemCertChain`.
  - Riziko −34018 vyřešeno [Q-4b-1 A]: `eet/simulator-test.entitlements` (fiktivní tým, jen `TestExecutable` pro `iosSimulatorArm64`), `KotlinNativeSimulatorTest` se `standalone = false` a bootem výchozího simulátoru v `doFirst` (`xcrun simctl bootstatus … -b`). Fake `KeychainApi` jen pro chybové stavy; nikdy tiché přeskočení.
- **`androidDeviceTest`:** zahrnuje `commonTest` (`FUZZ_ITERACI` na Androidu 2 000, O-27); kontrakt, `KeyInfo.isUserAuthenticationRequired == false`, `purposes == PURPOSE_SIGN`, `digests` = {SHA-256}, modul z `RSAKey`, výměna `setEntry` na tentýž alias, `vymenaObnoviOchranuKlice` (po výměně přesně PURPOSE_SIGN, jen SHA-256, bez autentizace). `KeyInfo.isUnlockedDeviceRequired` na API 31 ani 35 neexistuje (`NoSuchMethodError`) – test ho volá reflexí jen tam, kde metoda je; jinak to hlídá CI K1 a pevná `ochrana()` (O-49). [MERGE] emulátor API 31 + moto g06 – **oba prošly 15. 12. 2026** (všechny sady 0 selhání, `UlozisteKlicuAndroidTest` 15/15).
  `ImportTestovacimP12AndroidTest` (O-52): reálná PG `.p12` přes `P12Import` → `KlicoveUloziste.uloz` (AndroidKeyStore) → podpis vzorů FS bajtově. `.p12` a heslo předá Gradle Base64 v argumentech instrumentace (jen veřejné PG podklady; produkční certifikát nikdy – bz d10); bez `docs/zdroje` `notClass`. Na API 31 vrací PKCS12 `OpenSSLRSAPrivateKey` bez CRT (16. 12. 2026: před opravou `Chyba("typKlice")`, po opravě prošlo, `UlozisteKlicuAndroidTest` 17/17). Device testy v CI neběží a na novějším Androidu jde import větví CRT → změny `crypto` a importu ověřit ručně na emulátoru API 31 (s `docs/zdroje`) i na aktuálním API.

### 8.3 `core`

`ImportCertifikatuTest`, `N13Test`, `ImportPoruchyTest`, `ImportKlonTest`, `JenOvereniImportTest`, `KonfiguraceEicTest`, `VypisyCertifikatuTest` (fake `SpravaKlicu`, `NactenyP12.testovaci` s opt-in, `OverenyCertifikat` ze skutečné N-4 nad syntetickými vektory):

- **první import do prázdné DB → `NOVY`, 1 řádek, aktivní, `pokus=0`** (op D-v2-1);
- PG do PRODUKCE → `uloz` se nezavolá; `ParNesouhlasi` → nic nezapsáno;
- **pořadí auditu v každé větvi**; `N13Test` A→B→A **včetně ZNOVU s `u.novy`**. Test vytvoří v testovací DB navržený trigger `certifikat_aktivace_audit` a všechny větve jím projdou (op D-v2-3);
- `pokus=` v auditu = `max(id)` pokusů v okamžiku transakce;
- **selhání transakce → klíč nesmazán**, další import → `NOVY`;
- `overUlozeny`: `Nesouhlasi` u nového klíče → smazán; `Chyba` → nesmazán;
- `tedRef`: `Prosly`, `JesteNeplati` [C11];
- `EIC_FRONTA_JINY` [C12];
- mutex: dvě instance `spravaCertifikatu` a souběžné importy → serializované;
- úklid [C8 A]: neaktivní neprošlý zůstane, prošlý se smaže, s `OdlozeneDb` nic;
- `HakAktivaceTest`: `zmena` po commitu pro všechny 4 hodnoty; háček volá `CERTIFIKAT`, u `BEZ_ZMENY` `PLAN`.
- `shared`: `DiagnostikaCertifikatuViewModelTest`:
  - `Shoda(PRODUKCE)` → `NactenyP12` zavřen, žádné `uloz`, text bez subjektu;
  - `SpravaKlicuPlatforma` v debug s PRODUKCE → `Chyba("produkceVDebug")` bez volání úložiště.

### 8.4 Ručně (checklist `11`, výsledky `09`)

| Kde | Co | Kdy |
|---|---|---|
| Android moto g06, emulátor API 31 | diagnostika 1–5, restart, zamčená obrazovka, `securityLevel` | [MERGE] |
| iOS simulátor | diagnostika 1–4, restart, reinstalace | [MERGE] |
| **fyzický iPhone** | S2, S3, Keychain po restartu aplikace i telefonu, před 1. odemčením `KLIC_DOCASNE…`, zamčený → podpis, **export privátního klíče z Keychainu (fakt pro C7)**, použitá varianta zápisu | **podmínka releasu** (`09` S8) |
| JVM + produkční `.p12` | S6 `ProdukcniCertifikatIT`; **první produkční certifikát ověřit i na neznámá kritická rozšíření** (např. EKU → `KRITICKE_NEZNAME`) spolu s O8 (OID) | až bude certifikát |

### 8.5 `gen_test_certs.py` [C6]

- Syntetické certifikáty: fiktivní EIČ (`CZ9900000001`), `description` = `SYNTETICKY – jen test`, pevné SPKI, fiktivní podpis, issuer/AKI/OID podle matice.
- Privátní klíče skript nevypisuje ani neukládá. Bez tvrzení o determinismu; výstup (base64) se commituje.
- Konstanty CA nesou URL (eet.gov.cz), datum stažení a SHA-256 = `02` 2.1.

### 8.6 CI `tools/ci/kontrola-klice.sh` (+ `--samotest`)

1. Zakázané volby AKS v `*/src/*Main`.
2. **Allowlist v celém `*/src/iosMain/**`:**
   - jediná povolená `kSecAttrAccessible…` je `…AfterFirstUnlockThisDeviceOnly`;
   - `kSecAttrAccessGroup` nikde;
   - `kSecAttrSynchronizable` jen s `kCFBooleanFalse`;
   - každý soubor se `SecItemAdd`/`SecItemUpdate` volá `zakladniAtributy()` (heuristika; přesnost dává zpětné čtení v testech).
3. `SecKeyCopyExternalRepresentation` jen ve funkcích `verejnyKlic` (veřejný klíč) a `zapisKlicPresData`; v `zapisKlicPresData` zakázané `toByteArray`.
4. Výpisy chyb (`.message`, `"$e"`, `${e}`, `e.toString()`, `localizedDescription`, `stackTraceToString`) zakázané v `eet/src/*Main/**/{crypto,certifikat}/**`, `SpravaCertifikatu*.kt`, `SpravaKlicuPlatforma.kt`, `DiagnostikaScreen.kt`, `DiagnostikaCertifikatuViewModel.kt`.
5. `P12Loader` mimo testy jen v diagnostice.
6. Literály `"eet-pg-"`/`"eet-prod-"` jen v `AliasKlice.kt`, `.sq` a testech.
7. **Mimo `src/*Test` zakázané:** `TestovaciApiEet`, `NactenyP12.testovaci`, `@OptIn`/`@file:OptIn` s `TestovaciApiEet`; v `*.gradle.kts` `optIn`/`-opt-in` s `TestovaciApiEet`; `@Suppress("INVISIBLE_REFERENCE")`/`("INVISIBLE_MEMBER")` kdekoli v `*Main` (bz d6).
8. (K8, 25. 12. 2026) `KlicoveUloziste(` a `::KlicoveUloziste` mimo testy jen v `ModulyProstredi.kt`, `DiagnostikaScreen.kt`, `AndroidZarizeniTrezor.kt` a `ZarizeniTrezorIos.kt` (přesné cesty); žádný alias importu ani `typealias`. Doplňuje testy grafu zkušební části (`45` kap. 3.2), které vidí jen závislosti z Koinu. Seznam souborů pro `shared` má i P3 v `kontrola-prostredi.sh`; měnit oba.

---

## 9. Bezpečnost

| Hrozba | Aktivum | Opatření | Zbytek |
|---|---|---|---|
| záměna `.p12` mezi prostředími | A6 | N-4, `OverenyCertifikat`, `zname` jen `internal`, D12, alias | N-4 není hranice (napodobený řetězec) |
| `.p12` s cizím certifikátem ke klíči | A1, A2 | pár v paměti (n, e + zkušební podpis) před zápisem | – |
| zrádný DER | A1, A6 | struktura, limity, `INTERNI`, fuzz, diferenciální test | – |
| přepis klíče | A1, A2 | jen týž pár | – |
| únik hesla nebo `.p12` | A1, A5 | `PuvodChyby.z`, CharArray, CI 4, ne `SavedStateHandle` | String z UI; FileKit kopie (kap. 14) |
| PKCS#12 s obřím počtem iterací | dostupnost | mimo hlavní vlákno, 64 KiB | přijato |
| export klíče na iOS | A1 | `ThisDeviceOnly`, CI 2–3 | [ODCHYLKA bz 6(c)], C7: zbytek = U7 + debug `get-task-allow` |
| víc položek v Keychainu | A1, A2 | tag + label, právě 1; `smaz` podle tagu | – |
| produkční klíč v debug | A1 | adaptér odmítne PRODUKCE v debug, diagnostika ho hned zavře | klíč v paměti debug procesu do verdiktu |
| zamčený telefon | A2 | `AfterFirstUnlock`, bez autentizace | před 1. odemčením |
| starý klíč | A1 | [C8] | podle C8 |
| osiřelé klíče | A1, A5 | úklid z DB; fáze 4 (kap. 14) | do fáze 4 |
| podvržený DER v záloze | A6 | fáze 4: znovu parser + N-4 | – |

---

## 10. Rizika, souběh, pořadí

### 10.1 Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | parser odmítne produkční certifikát | pravidla leaf mimo parser, S6 před releasem; zmírněno: vadný řetězec mimo CN se nepřijímá jako chyba [Q-4a-2] |
| R2 | Keychain v `.kexe` (−34018) | fake `KeychainApi` + ruční test |
| R3 | `kSecValueRef` nefunguje | varianta `CFData` |
| R4 | `kSecImportItemCertChain` bez SubCA | **uzavřeno (PR 4b):** na simulátoru ověřeno, že řetězec obsahuje SubCA i root (3 PG `.p12`); fallback AKI + vydavatel zůstává pro `.p12` bez řetězce; potvrdit na iPhonu (S8) |
| R5 | rotace CA | nová i obnovená SubCA (stejné SKI a subjekt, nový otisk) pod známým rootem projde [Q-4a-1]; PG podle znaku testu [C10]. **Známá omezení (fail-closed, řeší aktualizace aplikace):** stará i obnovená SubCA v jednom `.p12` → dva kandidáti → `ROZPOR_RETEZCE`; přejmenovaná SubCA se stejným klíčem (stejné SKI, jiný subjekt) → `ROZPOR_RETEZCE`; nový root → doplnit `ZnameCa`. Rozhodne autor podle skutečného `.p12` po rotaci. |
| R6 | Android 31/32 → `PODPIS` | N14; nový import → řez `PODPIS` |
| R7 | úklid během podpisu | maže se jen prošlý klíč [C8 A] |
| R8 | OID produkce (O8) | varování; B-2 |
| R9 | háček zůstane no-op | [MERGE] druhého PR – splněno v PR 4b (a53cc35) |
| R10 | PR 6 řez certifikátu nepřevezme | bez něj zůstane `CERTIFIKAT_ODMITNUT` po A→B→A a `PODPIS` po opakovaném importu; podmínka merge druhého PR (kap. 14) |
| R11 | `MAX_P12_B` neomezuje počet iterací PKCS#12 (CVE-2026-13586, BC < 1.85 na Androidu) | **přijaté riziko:** import mimo hlavní vlákno; DoS jen souborem, který obsluha sama otevře |
| R12 | iOS heslo jako `CFString` nelze vynulovat; Kotlin `String` odstraněn (`CFStringCreateWithCharacters` nad připnutým `CharArray`, `CFRelease` při zavření) | přijaté; heslo se neloguje, žije jen po dobu importu |
| R13 | iOS `vymen` není atomická (smaž + zapiš) | souběžný `sign` mezi kroky dostane `KLIC_CHYBI`; vzácné; ověřit při zapojení háčku (R7, R10) |
| R14 | úklid C8 A maže podle `tedRef = max(…)` | hodiny telefonu dopředu smažou klíč předchozího dřív; jen ztráta návratu bez `.p12` |
| R15 | iOS `existuje` hledá klíč podle tagu bez labelu | pro PR 7 přidat label (kap. 14) |
| R16 | `JvmUloziste` nechává PKCS#8 v haldě | jen testy a nástroje, ne produkce |

### 10.2 Souběh

- **Beze změny:** `KtorEetOdesilac`, `EetPriprava`, `EetOdesilac`, `EetTransport`.
- **S PR 6:**
  - `Certifikat.sq`: labely, PR 4 nepoužije `aktivni`; `maxIdPokusu` × `Pokus.maxId`;
  - `PokladnaCore.kt`;
  - Z17: samostatný záznam pro `SpravaCertifikatuImpl.kt`.
- **Po merge obou** sjednotit labely – úkol druhého PR. `OtevreniParametry` se nemění.

### 10.3 Pořadí

- **PR 4a** nezávisí na ničem a nepotřebuje výjimku z brány.
- **PR 4b** nezávisí na schémovém PR ani na F10. S PR 6 ho spojuje háček a řez certifikátu: [MERGE] druhého PR. Musí být v `main` před PR 7. Potřebuje výjimku z brány S1–S5 (iPhone = podmínka releasu).
- Doporučeno: 4a kdykoli → schémový PR → F10 → PR 6 → 4b → PR 7. 4b smí i před PR 6.

---

## 11. Commity a agenti

- **PR 4a** `feat/eet-certifikat-4a` (≈ 1 200 ř.; nese i tento dokument `31`): (1) `feat(eet): strukturální parser DER certifikátu (E7)`; (2) `feat(eet): kontrola leaf a prostředí podle vydavatele (N-4)`.
- **PR 4b** `feat/eet-certifikat-4b` (≈ 1 800 ř.): (3) `feat(eet): import .p12 a úložiště klíčů Android/iOS (E9)`; (4) `feat(core): import a aktivace certifikátu (N13)`; (5) `feat(shared): adaptér klíčů a diagnostika certifikátu` + `ci: kontrola-klice.sh`.
- **Agenti:** `koder` opus, `tester` opus, **`bezpecak` a `kontrolor-eet` povinně** u obou PR, `oponent`.

---

## 12. Otázky pro autora – rozhodnuto

**Rozhodnutí autora 15. 12. 2026: C1–C12 všechny variantou A** (doporučená). Tabulka zůstává jako záznam variant a dopadů.

| # | Otázka | Varianty (doporučená první) a dopady |
|---|---|---|
| **C1** | Kde má ležet orchestrace importu certifikátu (kontroly, uložení klíče, aktivace v DB, audit, úklid)? | **A: `core`** (`SpravaCertifikatu` + `SpravaKlicu`, které implementuje `shared` nad `eet`; mutex v `PokladnaCore`) – invarianty a testy na JVM, nové veřejné API `core`. · B: `shared` (use case) – logika testovatelná jen na Androidu a iOS, invarianty rozdělené mezi moduly, `core` musí otevřít zápis certifikátu. · C: `eet` vše kromě DB – `eet` by musel znát stav DB (N13, aktivní certifikát), audit by nebyl v transakci. |
| **C2** | Jak trvale uložit klíč v iOS Keychain? | **A: privátní klíč `kSecClassKey` (tag + `ApplicationLabel`) + metadatová `kSecClassGenericPassword`** (service podle prostředí, generic = instalace, data = DER) – splní `service` i [K2 A], klíč nikdy jako bajty v Kotlinu. · B: identita (`SecIdentityRef` = certifikát + klíč) + metadata – klíč bez našeho tagu (dotazy a mazání ho nenajdou), v Keychainu `kSecClassCertificate` s EIČ/RČ, která přežije odinstalaci. · C: klíč jako bajty v generic password, při každém podpisu `SecKeyCreateWithData` – jednoduché, ale bajty klíče v haldě při každém podpisu. |
| **C3** | Certifikát neznámého vydavatele (bez znaku testu) při importu do produkční DB? | **A: odmítnout („aktualizujte aplikaci“)** – fail-closed; nová SubCA pod známým rootem projde, jen úplně nová CA vyžaduje aktualizaci. · B: varování + výslovné potvrzení – onboarding projde i při nové CA, ale omylem vybraný cizí certifikát se ukáže až kódem 4 u FS (tržby čekají v blokaci). |
| **C4** | Diagnostika (debug) a ověření S6 s produkčním `.p12`? | **A: diagnostika ukládá a podepisuje jen PG (i po restartu); produkční `.p12` v debug po verdiktu hned zahodí (adaptér PRODUKCE v debug odmítne); S6 přes JVM test `ProdukcniCertifikatIT`** – produkční klíč se v debug nikdy neuloží, ale do verdiktu je v paměti debug procesu. · B: jako A, ale S6 přímo v diagnostice (analýza bez uložení) – pohodlnější; produkční `.p12` zpracovává debug proces záměrně (debugger, `get-task-allow`). · C: jen parser a N-4 v paměti, bez úložiště – iOS Keychain a S8 neověřené až do onboardingu (fáze 4). |
| **C5** | Jak spustit frontu po aktivaci certifikátu (`26` D2)? | **A: háček v PR 4b (`CERTIFIKAT`, u `BEZ_ZMENY` `PLAN`), zapojí ho druhý mergnutý z PR 4b/PR 6; uvolnění blokací odvozením z řezu v DB (požadavek na `28` v4)** – pořadí PR volné, podmínka merge s testem. · B: PR 4b až po PR 6 a volá frontu přímo – jednodušší, ale PR 4b čeká na PR 6; řez je potřeba stejně. |
| **C6** | Smí do testů v gitu veřejné CA EET a syntetické certifikáty? | **A: ano – veřejné CA (DER s URL a datem) + syntetické leaf ze skriptu (fiktivní EIČ, značka SYNTETICKY, bez klíčů)** – N-4 se skutečnými konstantami běží v CI. · B: CA z `docs/zdroje` přes Gradle – v CI se testy se skutečnými CA vynechají, kontrola konstant jen lokálně. · C: jen syntetické – konstanty `ZnameCa` by v CI nikdo neověřil (překlep = odmítnutý produkční import). |
| **C7** | iOS neumí zaručit neexportovatelnost softwarového RSA klíče (požadavek `28` bz 6(c), [F7]). Jak dál? | **A: přijmout jako [ODCHYLKA] s opatřeními** (`ThisDeviceOnly`, bez synchronizace a skupiny, jediná exportní cesta hlídaná CI, fakt ověřit na iPhonu, znovu posoudit před pilotem) – zbytkové riziko odpovídá U7 (jailbreak, mimo rozsah) a debug buildům s `get-task-allow`; Android je silnější (AKS nevytáhne ani root). · B: obalit klíč klíčem ze Secure Enclave (ECIES) – při podpisu se klíč stejně rozbalí do procesu, zisk malý, ~300 ř. a nová rizika. · C: iOS do ostrého provozu až s jiným řešením – dnes žádné neexistuje, iOS by stál. |
| **C8** | Kdy mazat klíč předchozího (neaktivního) certifikátu? (`16` 5.10 krok 7 „hned“ × `02` 3.6 bod 7 „ponechat do vypršení“; odložené DB, O14) | **A: ponechat do vypršení (mazat neaktivní s `platny_do < tedRef`) a nic nemazat, dokud existují nevyřešené odložené DB** – návrat k předchozímu certifikátu bez jeho `.p12` možný (UI fáze 4), v úložišti víc klíčů téhož poplatníka (omezeno platností 366 dní). · B: ponechat jen jeden předchozí – návrat o krok zpět, starší se mažou; potřeba sledovat „předchozí“. · C: mazat až po prvním `PRIJATO` s novým certifikátem – nejméně klíčů, ale závislost úklidu na PR 6 a odložené DB řešit zvlášť. · D: hned po aktivaci (`16`) – po odmítnutí nového certifikátu kódem 4 bez `.p12` starého nelze zpět, odložené DB bez klíče. |
| **C9** | Rozdělit PR 4? | **A: PR 4a (parser, N-4, `ZnameCa`, limit – čistý `commonMain`) a PR 4b (klíče, import, diagnostika, CI)** – menší review, 4a bez výjimky z brány a hned použitelný. · B: jeden PR (~3 000 ř.) – méně režie, náročnější review a delší čekání na zařízení. · C: tři PR (4a; 4b klíče v `eet`; 4c import v `core` + `shared`) – nejmenší review, nejvíc režie a mezistav bez použití. |
| **C10** | PG DB a certifikát od **neznámé** PG CA se znakem testu (OID 10.2/10.4 nebo CN vydavatele „playground“)? | **A: přijmout (= `16` 5.10 bod 3), info `VYDAVATEL_PG_NEZNAMY`** – nová PG sada (dnešní testovací `.p12` končí 14. 5. 2027) projde bez aktualizace; riziko jen v PG. · B: jen známé PG CA [ODCHYLKA `16`] – přísnější, při nové PG sadě je potřeba aktualizace aplikace. |
| **C11** | Certifikát, který ještě neplatí (`platny_od > tedRef + 600`)? | **A: odmítnout** („zkontrolujte datum a čas v telefonu, nebo importujte po …“) – nenahradí platný certifikát (FS by vracel 4). Telefon s hodinami pozadu o > 10 min ale čerstvý certifikát neimportuje, dokud se hodiny neopraví (`tedRef` pomůže jen se známým časem FS). · B: varování + potvrzení – projde i se špatnými hodinami; potvrzený budoucí certifikát nahradí platný a tržby dostávají kód 4. · C: uložit neaktivní a aktivovat automaticky od `platny_od` – správné chování, ale nový stav, časovač a test. |
| **C12** | Import certifikátu jiného EIČ, když ve frontě čekají neodeslané tržby se starým EIČ? | **A: varování `EIC_FRONTA_JINY` s potvrzením a počtem tržeb** – nezablokuje legitimní změnu EIČ; obsluha ví, že FS jinou osobu zachytí jen varováním 1 (výjimka PP s. 6 platí jen pro změnu EIČ téhož poplatníka). · B: odmítnout, dokud nejsou doslané nebo vyřešené – bezpečnější, ale při výpadku FS zablokuje výměnu certifikátu. · C: bez varování (jen `EIC_JINY_NEZ_POKLADNA`) – nejjednodušší, riziko podpisu cizích tržeb bez upozornění. |

**Zdůvodnění doporučených:**

- **C1 A:** invarianty na jednom místě s testy na JVM.
- **C2 A:** jediná varianta, která splní `service` i [K2 A] bez bajtů klíče v haldě a bez certifikátu s EIČ v Keychainu.
- **C3 A:** fail-closed a v praxi bez dopadu.
- **C4 A:** ověří Keychain bez produkčního klíče v debug úložišti.
- **C5 A:** pořadí PR volné, uvolnění přežije restart.
- **C6 A:** skutečné konstanty se ověřují v CI.
- **C7 A:** lepší technické řešení na iOS neexistuje.
- **C8 A:** soulad s `02` a možnost návratu.
- **C9 A:** 4a je čistý kód bez zařízení.
- **C10 A:** soulad s `16`, riziko jen v PG.
- **C11 A:** fail-safe a jednoduché.
- **C12 A:** nezablokuje změnu EIČ, obsluha je informovaná.

**Bez otázky [D]:**

- RSA 2048–4096; 64 KiB;
- `HESLO_NEBO_SOUBOR`; Android 31/32 → `PODPIS`;
- `BRZY_KONCI` 30 dní (původně 21; od `49` zdroj `PrahyCertifikatu`);
- `NactenyP12` při dialogu;
- `ZamekKlicu`; `ParNesouhlasi`; řízená výměna téhož páru;
- `BEZ_ZMENY` → `PLAN`.

**Požadavek, ne otázka:** řez certifikátu v PR 6 (kap. 5.7). Mění návrh `28`; autor ho přijal 15. 12. 2026, do `28` v4 ho promítne session PR 6.

---

## 12a. Rozhodnuto po implementaci 4a

Rozhodnuto autorem 15. 12. 2026, obě variantou A (změna schváleného návrhu v3):

- **Q-4a-1 A:** SubCA se známým SKI a cizím otiskem → `ROZPOR_RETEZCE` jen když má jiný subjekt (`subjektSha256`) než známá SubCA, je z jiného prostředí, nebo nemá provázaný známý root téhož prostředí; jinak `Shoda(ROOT)`. Obnovená SubCA pod známým rootem projde, napodobenina s cizím nebo žádným rootem ne. Implementace `obnovenaSub` (6af479a), test `KontrolaProstrediTest.obnovenaSubCa` (kap. 3.2, 3.3, R5, O-21).
- **Q-4a-2 A:** vadný řetězec v atributu jiném než CN → certifikát se přijme, v `zobrazeni()` je `#hex`; `RETEZEC` jen u CN (z CN se bere EIČ); strukturální chyby DER dál odmítají. Implementace b208e37, test `DerPrisnostTest.retezce` (kap. 2.2, R1, O-22).

Rozhodnuto po implementaci 4b:

- **Q-4b-1 A (15. 12. 2026):** iOS testy `eet` používají skutečný Keychain na simulátoru i v CI. `eet/simulator-test.entitlements` (fiktivní tým, jen `TestExecutable` pro `iosSimulatorArm64`), `KotlinNativeSimulatorTest` se `standalone = false` a bootem výchozího simulátoru v `doFirst` (`xcrun simctl bootstatus … -b`); fake `KeychainApi` jen pro chybové stavy. Při nestabilitě CI jeden opakovaný pokus (zatím nepřidán). Mění R2 (kap. 8.2, O-23).
- **Q-4b-2 – rozhodnuto autorem 15. 12. 2026 variantou A:** certifikát s `platny_od` v blízké budoucnosti: import zůstává s rezervou 600 s ([C11 A], kap. 5.2); fronta (PR 6, #63) při `CERT_NEPOUZITELNY` kvůli `platny_od` naplánuje pokus na `platny_od + 60 s` (`PlanovacOdesilani`). Zpoždění nejvýš ≈ 11 min (600 + 60 s) při správných hodinách, pak se dosílá automaticky; s hodinami telefonu pozadu za časem FS (PRODUKCE, `tedRef` posunutý časem FS) čekají tržby až do opravy hodin (nové prodeje zastaví pravidlo `PRED_CASEM_FS`). Fáze 4: po importu zobrazit „certifikát začne platit v HH:MM, do té doby se tržby neodesílají“. **Implementováno v PR 6** (`28` kap. 0.6), ověřeno v `HakAktivaceFrontaTest`.

---

## 13. Dopady na dokumenty (pro dokumentaristu, po schválení; teď neměnit)

### 13.1 Odchylky

| # | Od | Odchylka | Kap. |
|---|---|---|---|
| O-1 | `16` 5.10 krok 8 | audit uvnitř transakce, před `UPDATE aktivni`, s řezem `pokus=` | 5.2, 5.5 |
| O-2 | `16` 5.10 krok 7, `02` 3.6 bod 7 | mazání klíče předchozího certifikátu podle [C8] | 5.2 |
| O-3 | `16` 5.10 bod 1 | fallback AKI + vydavatel bez certifikátu vydavatele v `.p12` | 3.2 |
| O-4 | `27` 2.4 | cíl N-4 = prostředí DB (vazba přes `PovolenaDb`) | 3.2 |
| O-5 | `28` 2.2 bz 6(b) | `kSecAttrService` na metadatové položce, klíč oddělen tagem | 4.3 |
| O-6 | `28` 2.2 bz 6(c) [F7] | iOS neexportovatelnost nesplněna [C7] | 4.3 |
| O-7 | `13` (texty, MVVM) | `DiagnostikaScreen` texty natvrdo (debug), logika ve ViewModelu | 6.2 |
| O-8 | `16` 5.10 bod 3 | jen při C10 B | 3.2 |
| O-9 | `28` 5.1, 7.3 | blokace `CERTIFIKAT_ODMITNUT`/`PODPIS` jen z pokusů za řezem certifikátu; `CERTIFIKAT` bez paměťové větve; `BEZ_ZMENY` → `PLAN` | 5.7 |
| O-10 | `31` v3 5.1 | `VarovaniCertifikatu` je v `eet` (`cz.ok3nko.eet.certifikat`; 5 hodnot + `vyzadujePotvrzeni`), ne v `core` (odkazuje na něj `Shoda.varovani`); `core` ho jen používá | 5.1 |
| O-11 | `31` v3 4.1 | `AliasKlice` je v balíčku `certifikat`, ne `crypto` | 4.1 |
| O-12 | `31` v3 3.1, 4.1 | otisk, SKI a `subjektSha256` = malé hex bez dvojteček; alias = prefix + prvních 16 znaků otisku; `AliasKlice.pro` s neplatným otiskem hází `IllegalArgumentException` (chyba volajícího) | 3.1, 4.1 |
| O-13 | `31` v3 2.2 | prázdné SKI/AKI keyIdentifier = `null` (ne chyba) | 2.2 |
| O-14 | `31` v3 3.2 | známá SubCA se hledá podle otisku i role; leaf přímo pod rootem = `ROZPOR_RETEZCE` | 3.2 |
| O-15 | `31` v3 3.2 | `KontrolaLeaf`: KU musí mít `digitalSignature`, nesmí mít `keyCertSign`/`cRLSign`; `nonRepudiation` se nevyžaduje a kritičnost KU se nekontroluje (R1) | 3.2 |
| O-16 | `31` v3 2.2 | přísnosti navíc: parametry AlgorithmIdentifier typu OID se kontrolují jako OID a NULL musí být prázdný; RDN nesmí být prázdný; víc CN → `cn = null` a `eic = null` | 2.2 |
| O-17 | `31` v3 2.4 | `zobrazeni()` escapuje i Zl/Zp, osamocené surogáty a Cf mimo BMP; zkracuje po celých výstupních jednotkách (nerozdělí surogát ani escape) | 2.4 |
| O-18 | `31` v3 2.1 | kolekce v `X509Udaje`, `ZnameCa.ca`, `OID_PG` a `Shoda.varovani` jsou neměnné (`NemenneKolekce.kt`) | 2.1, 3.1 |
| O-19 | `31` v3 2.2 | tolerováno (R1): GeneralizedTime před 2050 a záporné sériové číslo (RFC 5280, tolerantní zpracování); všechny CA a PG leaf FS mají UTCTime a kladné sériové číslo | 2.2 |
| O-20 | `31` v3 2.3 | `KontrolaLeaf.over` jako první odmítne leaf přes limit 6 000 B novým `DuvodOdmitnuti.LEAF_PRILIS_VELKY` (ne `KLIC_VELIKOST`, ten znamená délku modulu); text UI „Certifikát je příliš velký pro zprávu EET.“ | 2.3, 3.2, 7 |
| O-21 | `31` v3 3.2 (schváleno autorem) **[ODCHYLKA od v3, Q-4a-1 A]** | SubCA se známým SKI a cizím otiskem → `ROZPOR_RETEZCE` jen při jiném subjektu, jiném prostředí nebo bez provázaného známého rootu téhož prostředí; jinak `Shoda(ROOT)` (obnovená SubCA) | 3.2, 3.3 |
| O-22 | `31` v3 2.2 (schváleno autorem) **[ODCHYLKA od v3, Q-4a-2 A]** | `RETEZEC` jen u CN; vadný řetězec v ostatních atributech subjektu → přijmout, `#hex` v `zobrazeni()`; strukturální chyby DER odmítají | 2.2 |
| O-23 | `31` v3 8.2 (schváleno autorem) **[ODCHYLKA od v3, Q-4b-1 A]** | iOS testy `eet` na skutečném Keychainu (entitlements, `standalone = false`, boot simulátoru); fake `KeychainApi` jen pro chybové stavy | 8.2, 12a |
| O-24 | `31` v3 4.6 | `P12Loader` = společný `object` nad `P12Import` s podpisem v paměti (bez AKS, bez parametru alias), jen pro testy; diagnostika ho nepoužívá | 4.6 |
| O-25 | `31` v3 2.1, 4.1 | `LoadedCertificate.platnyDo` z parseru (iOS „platnost do: ?“ vyřešeno); `eicFromSubject` odstraněn | 4.1, 4.6 |
| O-26 | `31` v3 4.1 | `KlicoveUloziste` = společná třída nad interním `PlatformaKlicu` (`AndroidKlice`, `IosKeychain(KeychainApi)`, `JvmUloziste`) místo `expect class`; algoritmus kap. 4.1.1 jednou ve společném kódu | 4.1, 4.1.1 |
| O-27 | `31` v3 8.2 | JCA kód v `eet/src/jvmCommon` (+ `jvmCommonTest`); `androidDeviceTest` v `eet` zahrnuje `commonTest` (`FUZZ_ITERACI` Android 2 000) | 4.2, 8.2 |
| O-28 | `31` v3 4.1 | `OvereniPodpisuRsa` s `expect fun overRsaSha256` | 4.1 |
| O-29 | `31` v3 4.3 | iOS dotazy tag + label `MatchLimitAll` právě 1; když s labelem nic, hledá se podle samotného tagu → `JinyKlicPodAliasem` / `KLIC_CHYBI` | 4.3 |
| O-30 | `31` v3 4.2 | Android `existuje` ignoruje instalaci (AKS zaniká s aplikací); `aktualizujInstalaci` = `existuje` | 4.2 |
| O-31 | `31` v3 4.1, 4.5 | `UlozeniKlice` hodnoty a `puvod` (`typKlice-pkcs1`/`-verejny`/`-jca`/`-ios` – O-52, `vymena`, `atributy`, `vicePolozek`, `metadata`, `nesoulad`, `alias`, `testovaci`, `zavreno`, `produkceVDebug`) | 4.1, 4.5 |
| O-32 | `31` v3 4.1.1 | `ZamekKlicu` internal; `KlicoveUloziste` zamyká samo (i `NactenyP12.close()`); iOS zámek `NSRecursiveLock` (reentrantní jako JVM `ReentrantLock`) | 4.1.1 |
| O-33 | `31` v3 5.1 | `SpravaKlicu.zapsaneVTomtoBehu()` navíc | 5.1 |
| O-34 | `31` v3 5.5, `16` Z17 | audit přes vlastní labely `Udalost.sq: zapsatImportCertifikatu` / `zapsatAktivaciCertifikatu` (typ v SQL) se samostatnými záznamy Z17; `TypUdalosti.CERTIFIKAT_IMPORT\|AKTIVACE` jen v `SpravaCertifikatuImpl.kt` | 5.4, 5.5 |
| O-35 | `31` v3 5.4 | `certifikatQueries.vlozit/aktivovat/deaktivovat` jen v `SpravaCertifikatuImpl.kt`; **sjednoceno po merge s PR 6 (v3.3):** jediný label `aktivni` (id, alias, der, eic, platny_od, platny_do, otisk_sha256, vydavatel), zrušeny `aktivniId`, `aktivniInfo`, `eicAktivniho`, `aktivniAlias`; řez přes `pokusQueries.maxId` (zrušen `maxIdPokusu`). Zdroj času v importu = `Lhuty.tedRef(core.ted(), core.stavRady.casFs, cteni.datPrij)` jako fronta, před výpočtem `core.stavRady.nactiJednou()` (v PG `casFs` null; chyba trezoru v PRODUKCI → audit jako u prodeje, `TREZOR_NEDOSTUPNY`); label `datPrijOvereny` po PR 8: \|`odchylka_casu_s`\| ≤ `MEZ_DB_S` = 287 s a ověřený podpis mimo PLAYGROUND (`29` kap. 1.4) | 5.4, 10.2 |
| O-36 | `31` v3 5.1, 5.2 | `VyzadujePotvrzeni` nese jen nepotvrzená varování; `potvrzena` = sjednocení všech dosud potvrzených; `Aktivovan.info` = varování bez potvrzení; `Neaktualni` i při nesouladu `db_info.prostredi` | 5.1, 5.2 |
| O-37 | `31` v3 5.7 | háček `PoAktivaciCertifikatu.po(zmena)` volán synchronně po commitu v try/catch uvnitř bloku `NonCancellable`; nesmí suspendovat ani volat `importuj` | 5.7 |
| O-38 | `31` v3 5.1 | `PuvodChyby` veřejný | 5.1, 7 |
| O-39 | `31` v3 6.2 | `EetDiagnostika.goldenTest(EetSigner)` (EIČ z DER signeru, obsah zprávy beze změny) | 6.2 |
| O-40 | `31` v3 6.2 | diagnostika podepisuje jen uloženým klíčem; instalace v metadatech pevně „diagnostika“ (PR 7 přepíše); `popis` (subjekt/EIČ) jen při `Shoda(PLAYGROUND)` | 6.2 |
| O-41 | O-7 | texty diagnostiky natvrdo i ve ViewModelu: rozšíření O-7 o `DiagnostikaCertifikatuViewModel` (jen `debug`) | 6.2 |
| O-42 | `31` v3 8.6 | CI: úzké výjimky `kontrola-sql` Z12 (`KeyStore.deleteEntry` jen v `AndroidKlice.kt`) a `kontrola-prostredi` P1 (`KontrolaProstrediCertifikatu.vyhodnot(`); `git grep -a` | 8.6 |
| O-43 | `31` v3 8.6 | `kontrola-klice.sh` K1–K7: K1 i `PURPOSE_*` mimo SIGN, `setUserAuthenticationParameters`, `setInvalidatedByBiometricEnrollment`; K2/K3 import s `as`, `kSecReturnData` jen v `ulozenyCertifikat`; K4 i `localizedMessage`, `.cause`; K5 `P12Loader` jen v testech; kontroluje jen soubory sledované gitem | 8.6 |
| O-44 | `31` v3 8.6, 11 | v `ci.yml` jediný nový krok v jobu `jvm-android`; commit typ `chore(ci):` (hook `ci:` odmítá) | 8.6, 11 |
| O-45 | `31` v3 8.5 | `gen_test_certs.py --kopie` zapíše tytéž bajty do `core` a `shared` `commonTest` | 8.5 |
| O-46 | `31` v3 8.6 (Z17) | `TypUdalosti.CERTIFIKAT_(IMPORT\|AKTIVACE)` povolen jen v `SpravaCertifikatuImpl.kt`, `model/Vycty.kt` a předem v `fronta/RepozitarFronty.kt` (PR 6 v něm čte řez přes `posledniTypuSPrefixem`); **ověřeno po merge PR 6 (v3.3):** výjimka zúžena jen na `CERTIFIKAT_AKTIVACE` | 8.6 |
| O-47 | `31` v3 6.2 | `DiagnostikaCertifikatuViewModel`: načtení a posouzení `.p12` v jednom bloku `NonCancellable`, převzetí jen při aktivním volajícím, jinak zavřít; zavírání `.p12` ve vlastním scope `io + SupervisorJob` mimo `viewModelScope` (nečeká na `ZAMEK_KLICU` na hlavním vlákně); testovací parametr `zavri` | 6.2 |
| O-49 | `31` v3 8.2 | Android kontrakt: `rizenaVymenaTehozParu` vkládá místo klíče s poškozenými CRT (KeyMint ho neimportuje) platný klíč téhož páru chráněný jen pro SHA-512 (`INCOMPATIBLE_DIGEST` → řízená výměna); háček `vlozNepodepisujici` jen v testech; JVM a iOS beze změny. `KeyInfo.isUnlockedDeviceRequired` (na API 31 i 35 chybí) se volá reflexí jen, když metoda existuje | 8.2 |
| O-50 | `31` v3.3 5.7 | `FrontaEet.poAktivaciCertifikatu` ignoruje pasivní frontu (`if (pasivni) return`); pasivní fronta existuje jen v testech (Z18) | 5.7 |
| O-51 | `31` v3.3 5.4 | `PolitikaProstredi.aliasOdpovida` volá `AliasKlice.platny` (přesný tvar prefix + otisk16) místo literálů prefixu (kontrola-klice K6) | 5.4 |
| O-52 | `31` v3 4.1.1, 4.2, 8.2 | Android 12 (API 31): PKCS12 vrací Conscrypt `OpenSSLRSAPrivateKey` (jen `RSAPrivateKey`; `KeyFactory` ani PKCS#8 na CRT nepřevede) → `KlicVPameti.verejnyRsa(leaf)`: n z klíče, e z leaf; shoda (n, e) je pak jen shoda modulu, pár dokazuje nepodmíněný zkušební podpis (bz d1). `puvod` rozlišen: `typKlice-pkcs1`, `-verejny`, `-jca`, `-ios`. Test `ImportTestovacimP12AndroidTest` s reálnými PG `.p12` | 4.1.1, 4.2, 8.2 |
| O-48 | `31` v3 5.2 | transakce importu i kroky po commitu (úklid, háček) v jednom bloku `withContext(NonCancellable)` – zrušení volajícího nezahodí háček (vzor `ProdejServiceImpl`) | 5.2, 5.7 |

### 13.2 Soubory

| Soubor | Změna |
|---|---|
| `docs/00` | řádek `31` |
| `docs/12` fáze 3 | PR 4 → 4a/4b [C9], výjimka z brány jen 4b; [MERGE] háček a řez – druhý z PR 4b/PR 6; fáze 4: UI importu, „Odebrat certifikát“, „Vrátit předchozí“ [C8], úklid mimo DB; fáze 5: iPhone (export, varianta zápisu, S8) |
| `docs/16` | kap. 0: PR 4; kap. 3.4: `SpravaKlicu`; kap. 4.3: plnění sloupců; **kap. 5.3: řez certifikátu (O-9)**; **kap. 5.10: O-1, O-2, O-3, tabulka `31` 3.3, Keychain, pár v paměti, řízená výměna**; kap. 9 → `31` 8; kap. 10 E7, E9 HOTOVO; **kap. 11: N-4 není hranice, O-6 (U7 + `get-task-allow`), osiřelé klíče** |
| `docs/28` (v4) | kap. 2.2 (b), (c): O-5, O-6; **kap. 5.1, 7.3: O-9 (řez, sémantika `CERTIFIKAT`, `PLAN` u `BEZ_ZMENY`)**; kap. 3.4: `maxId` sjednotit s `maxIdPokusu`; F7: smlouva `podepisovac` (n, e) |
| `docs/27` | kap. 2.4: O-4; kap. 2.2: `SpravaKlicuPlatforma` odmítá PRODUKCE v debug |
| `docs/24` | kap. 2.2, 14: `kSecAttrGeneric` na metadatech; `existuje` = metadata + klíč; `aktualizujInstalaci` (PR 7) |
| `docs/02` | kap. 2.5 chyby hesla; kap. 3.6 bod 7 ↔ [C8]; kap. 4.2 (pár v paměti, `setEntry` jen pro týž pár, API 31–32); nová 4.2a iOS; kap. 2.1 `ZnameCa`, OpenSSL `-ext`; kap. 2.1 (ř. ~108) věta „při výměně CA … import skončí varováním nebo odmítnutím“ upřesnit: nový root vyžaduje doplnění `ZnameCa`; nová nebo obnovená SubCA (stejné SKI a subjekt) pod známým rootem téhož prostředí projde podle otisku rootu (O-21); SubCA se známým SKI a jiným subjektem → `ROZPOR_RETEZCE` |
| `docs/17` | kap. 3: klíč jen týž pár, podpis kontroluje (n, e); kap. 4: řez certifikátu (blokace po aktivaci a obnově klíče); kap. 6: pořadí znaků, PG podle znaku testu [C10], neznámý vydavatel v produkci [C3] |
| `docs/09` | S2/S3/S8 přes diagnostiku 3–4; S6 přes `ProdukcniCertifikatIT`; kap. 7a vyřešeno |
| `docs/08` | Omezení iOS bod 3: O-6 |
| `docs/11` | `:eet:connectedAndroidDeviceTest`, `kontrola-klice.sh`, `gen_test_certs.py`, `ProdukcniCertifikatIT` (proměnné, bez cache), checklist 8.4 |
| `docs/30` | `eet` device testy; Keychain v `.kexe` |
| `docs/25` kap. 17 | odškrtnout po merge |
| `docs/20` kap. 3.3 | `KLIC_CHYBI` i při neshodě (n, e) |
| `docs/13` | O-7 |
| `docs/11` (PR 4a) | `tools/eet-verify/gen_test_certs.py`: jak přegenerovat `TestovaciCertifikaty.kt` (`.venv`, RSA je nedeterministické, výstup se commituje) |
| `docs/16` kap. 10 (PR 4a) | E7 → HOTOVO v PR 4a (doplnit datum a commit) |
| `docs/12` (PR 4a) | odškrtnout parser DER, N-4, `ZnameCa`, limit obálky (datum, commit); odchylky O-10 až O-22 |
| `PRIVACY.md` | iOS: klíč a metadata přežijí odinstalaci; „Odebrat certifikát“ (fáze 4) |
| `docs/24` (PR 4b) | Android `existuje` bez instalace; instalace „diagnostika“ v metadatech iOS do PR 7; iOS `existuje` + label (O-29, O-30, O-40) |
| `docs/11` (PR 4b) | `kontrola-klice.sh`, `gen_test_certs.py --kopie`, `:eet:connectedAndroidDeviceTest`, boot simulátoru u iOS testů `eet` (O-23, O-43, O-45) |
| `docs/27` (PR 4b) | výjimka P1 `kontrola-prostredi` (O-42) |
| `docs/12` (PR 4b) | brána releasu: [MERGE] háček – doplní řídicí session; odchylky O-23 až O-48 |
| `docs/09` (PR 4b) | S8 na simulátoru: Keychain přes ref i `CFData` ověřen; `kSecImportItemCertChain` obsahuje SubCA i root (R4 odpadá) |
| `docs/16` kap. 10 (PR 4b) | E9 → HOTOVO v PR 4b (datum a commit) |
| `PRIVACY.md` (PR 4b) | klíč na iOS přežije odinstalaci – fáze 4 |

---

## 14. Požadavky na další PR

| PR | Požadavek |
|---|---|
| schémový PR (F8) nebo před zmrazením v1 | trigger `certifikat_aktivace_audit`: `aktivni 0 → 1` jen když posledním záznamem `udalost` je `CERTIFIKAT_AKTIVACE` s `detail` začínajícím `id=<new.id>;` (pořadí `31` 5.2); trigger formátu detailu auditu certifikátu včetně `pokus=<číslo>` |
| PR 6 / `28` v4 | **řez certifikátu podle `31` 5.7 body 1–6** (O-9); `UlozisteKlicu` = `KlicoveUloziste::podepisovac`. Pokud je PR 4b v `main` dřív, zapojit háček. **`HakAktivaceFrontaTest` se skutečnou frontou [MERGE druhého PR]:** (a) `ZNOVU_AKTIVOVAN` po kódu 4 → právě jeden pokus, **i s restartem mezi commitem a háčkem** (dávka `START`); (b) `KLIC_OBNOVEN` po `PODPIS` → pokus; (c) blokace `EIC` nebo `SYSTEMOVA` → **žádný pokus**; (d) `BEZ_ZMENY` bez blokace → `PLAN` respektuje globální backoff; (e) nevznikne `ZASAH_BLOKACE` |
| PR 7 | DI: `SpravaKlicuPlatforma(uloziste, SestaveniInfo)`, `spravaCertifikatu`, `UlozisteKlicu`; `existujeAlias` = `KlicoveUloziste.existuje(…)`; po `novaInstalace` `aktualizujInstalaci` (iOS); `ZarizeniTrezorKontrakt` s položkami kap. 4.3 |
| [MERGE] druhý z PR 4b/PR 6 – **splněno v PR 4b (a53cc35)** | zapojen háček: `core.poAktivaciCertifikatu = PoAktivaciCertifikatu { z -> frontaImpl.poAktivaciCertifikatu(z != ZmenaCertifikatu.BEZ_ZMENY) }` + `HakAktivaceFrontaTest` se skutečnou frontou (body a–e výše); sjednotit labely, `maxIdPokusu` × `Pokus.maxId`, `casFs` přes `Lhuty.tedRef` (O-35) |
| zařízení / release | `androidDeviceTest` (`UlozisteKlicuAndroidTest`, `:eet:connectedAndroidDeviceTest`) na emulátoru API 31 – prošel 15. 12. 2026 (riziko s poškozenými CRT se potvrdilo: KeyMint takový klíč neimportuje, `ErrorCode(-1000)`; test upraven, O-49); moto g06 (API 35) – prošel 15. 12. 2026 (na 5cccf91). **Po merge s PR 6 (v3.3):** `:eet:connectedAndroidDeviceTest` na emulátoru API 31 – 357 testů, 0 selhání; moto g06 po merge neběžel (nepřipojen). Na zařízení se dosud neověřila větev `KLIC_DOCASNE_NEDOSTUPNY` (API 33+, `isTransientFailure`) ani `cause` chyby (S-test `docs/20`). Fyzický iPhone (export klíče C7, S8, stav před prvním odemčením) – podmínka releasu |
| PR 4b | (kontrolor-eet) `P12ImportJvmTest` nad třemi PG `.p12` přes Gradle ověří `Shoda(PLAYGROUND, ROOT)`, `rootOtisk == 61c1e3c7229e9d3289f56d5293db2d7909b849ffce871b5ea01c690a7c604619`, v produkční DB `ZNAK_TESTU` a bajtovou shodu přibalených CA s `VerejneCa`. (oponent) testovací vektory pro `core`: `gen_test_certs.py` vygeneruje i soubor pro `core/src/commonTest` (tytéž bajty); testovací DER nikdy do `commonMain`. (oponent) hex pro `vydavatel_aki`: veřejné `akiHex`/`skiHex` v `X509Udaje`, nebo převod v `core`. (bezpecak) CI `kontrola-klice.sh` pravidlo 4 zakáže `.cn` a `.eic` v argumentech logovacích volání. (kontrolor-eet) `serioveCislo` je hex obsahu INTEGER (vč. úvodní 00), API CA EET vrací dekadicky: při porovnání s API převést, nebo porovnávat otiskem (fáze 5) |
| fáze 4 | UI importu (`ImportVysledek`, texty kap. 7, `NactenyP12` jen ve ViewModelu, nikdy `SavedStateHandle`/`rememberSaveable`); FileKit na iOS (`asCopy`) – kopii `.p12` po importu smazat; **úklid osiřelých klíčů pod `ZamekKlicu`, nikdy aliasy ze `zapsaneVTomtoBehu()`, jen se zdravou DB a bez odložených DB**; „Odebrat certifikát“ (klíč + metadata; `PRIVACY.md`); „Vrátit předchozí certifikát“ [C8 A]; obnova zálohy: DER z obnovených řádků znovu parser + N-4 a **alias v přesném tvaru `AliasKlice`** (trigger `certifikat_prostredi` hlídá jen prefix `GLOB`; řádek s jiným tvarem by fronta trvale odmítla `PROSTREDI_NEPOVOLENO` do restartu – ke po merge PR 6; buď zpřísnit trigger v další verzi schématu, nebo kontrolovat při obnově); po importu zobrazit „certifikát začne platit v HH:MM“ (Q-4b-2) |
| fáze 5 | ~~obnova přes API CA EET → `importuj`~~ (nebude, `49`); `OvereniPodpisuRsa` pro odpověď FS; fyzický iPhone (S8, fakt pro C7) |
