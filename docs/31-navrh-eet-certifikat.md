# 31 – Návrh: certifikát a klíč (PR 4 `feat/eet-certifikat`)

**Stav: v2 – po review kola 1 (`oponent`, `bezpecak`, `kontrolor-eet`), 14. 12. 2026. Čeká na kolo 2 a rozhodnutí autora C1–C12 (kap. 12).**

- v1 = architekt;
- v2 = zapracování kola 1 (tabulka níže). Text je psaný podle doporučených variant otevřených otázek, které jsou v textu označené **[C n]**.

**Vazby:**

- `16` v3.8: kap. 3.2, 3.4, 4.3 (`certifikat`, D12), 5.3, 5.10 (postup importu, N-4, N13), 9, 10 (E7, E9), 11, 13 (O8, O14).
- `28` v3 (návrh PR 6): kap. 2.2 **[F7]** `UlozisteKlicu`, požadavky (a)–(c) (bz 6), kap. 5.1, 7.3 **[F3]**, kap. 9, 16. **Závazné.**
- `27` kap. 2.4; `25` kap. 0.3, 5.6, 17; `24` kap. 2.2, 14 ([K2 A]); `20` kap. 2, 3.3; `26` D2, D9; `22` kap. 6.6 (odložené DB).
- `02` kap. 2.1–2.5, 3.6, 4.2, 4.3; `03` kap. 4.2; `09` kap. 1 (S1, S2, S6, S8), 7, 7a; `13` (MVVM, texty); `17` kap. 3, 6.

**Výchozí kód:** `main` `61bf5ab`. Kde se kód liší od `16`, platí kód (kap. 0.5).

Jen návrh: signatury, pseudokód, SQL, tabulky a testy, žádný produkční kód. Ostatní dokumenty se nemění, navržené změny jsou v kap. 13.

**Značení:** **[R]** rozhodnuto jinde · **[D]** drobnost, zvolena doporučená varianta · **[C n]** rozhodne autor (kap. 12), text podle doporučené varianty · **[MERGE]** podmínka merge · **[ODCHYLKA]** odchylka od schváleného dokumentu (souhrn kap. 13.1) · **[28]** smlouva s PR 6 · **[rev]** nález kola 1: `op` oponent, `bz` bezpecak, `ke` kontrolor-eet; `D`/`K` = důležitý/kritický, `d` = drobný.

### v2: zapracování review kola 1

| Nález | Řešení | Kap. |
|---|---|---|
| **op K1 [KRITICKÉ]** + ke 3 – `KLIC_OBNOVEN → uvolnitBlokaci(PODPIS)` = globální řez a `RUCNE` bez obsluhy | Háček **jen** `zpracuj(CERTIFIKAT)` pro každou změnu, žádný `ZASAH_BLOKACE`. Požadavek na PR 6: `CERTIFIKAT` = okamžitý jednorázový pokus (jako N14 bez čekání 15 min), blokace zmizí odvozením po `PRIJATO`. Zvolena varianta oponenta: kontrolorova (uvolnit jen při aktivní `PODPIS`) by dál zapisovala globální řez a rušila `CERTIFIKAT_ODMITNUT`, `EIC` i `SYSTEMOVA` | 5.7, 14 |
| ke 3 (doplněk) – `BEZ_ZMENY` při aktivní `PODPIS` (Android 31/32) | háček se volá i pro `BEZ_ZMENY` a `KLIC_OBNOVEN` | 5.7, 7 |
| op D5 + ke 1 – háček by zůstal no-op | [MERGE] háček zapojí ten z PR 4 a PR 6, který se mergne druhý; test se skutečnou frontou | 5.7, 10.3, 13 |
| ke 2 – fronta s jiným EIČ než nový certifikát | varování `EIC_FRONTA_JINY` [C12] | 5.1, 5.2, 12 |
| op D4, bz d12, ke 9 – mazání starého klíče (krok 7), odložené DB, `02` 3.6 bod 7 | **otevřené [C8]**, text podle A: neaktivní klíče se mažou až po vypršení | 5.2, 5.3, 12 |
| op D1 – pořadí auditu nejde provést | `deaktivovat → vlozit → IMPORT(id) → AKTIVACE → aktivovat` | 5.2, 14 |
| op D6 – mutex v instanci | mutex v `PokladnaCore` (jeden na DB) | 5.1 |
| bz D6 – úklid fáze 4 × import | požadavek: společný procesní zámek a úklid nesmaže klíč zapsaný v tomto běhu | 4.1, 14 |
| op d5 – selhání transakce | klíč nemazat (nejistý commit), test | 5.2, 8.3 |
| op d9 – `VyzadujePotvrzeni` → druhé volání | `NactenyP12` drží ViewModel po dobu dialogu, nikdy ne heslo ani uložený stav | 5.1 |
| op D7 – `NactenyP12` z testů `core` | testovací továrna s opt-in `@TestovaciApiEet` (bez klíče) | 4.1, 8.3 |
| op d4, ke 7 – `tedRef`; budoucí `platny_od` | `tedRef` jako fronta; budoucí `platny_od` **otevřené [C11]**, text podle A: odmítnout | 5.2, 12 |
| **bz D1** – pár klíč × certifikát se nekontroluje před zápisem | ověření páru v paměti před zápisem; po neúspěšném `overUlozeny` mazat vždy při `novy`; Android modul z klíče | 4.1, 4.2, 5.2 |
| op D3 – klíč se shodným veřejným klíčem nepodepisuje | řízená výměna stejného páru | 4.1, 5.3 |
| op d12 – porovnání `encoded` | modul + exponent | 4.1 |
| bz D2, op d1 – více položek pod jedním tagem | dotaz s tagem **a** `kSecAttrApplicationLabel`, `MatchLimitAll`, právě 1 | 4.3 |
| bz D3 – `uloz` nevynucuje N-4 | `uloz` bere jen `OverenyCertifikat` (vznik jen z N-4 `Shoda`) | 3.2, 4.1, 6.2 |
| bz D4 – CI allowlist dostupnosti | jen `AfterFirstUnlockThisDeviceOnly`, výslovně při každém `SecItemAdd`, zpětné čtení a oprava | 4.3, 8.6 |
| op D8, bz d6 – iOS neexportovatelnost, fallback | [ODCHYLKA] `28` bz 6(c) → **otevřené [C7]**; pořadí fallbacků ref → identita → `CFData` bez `toByteArray` | 4.3, 12 |
| bz d7, op d2 – `existuje`, `smaz` | `existuje` ověří metadata i klíč; `smaz` maže nejdřív metadata | 4.3 |
| op d3 – JVM instance | procesní úložiště, testy čistí | 4.4 |
| bz D5 – robustnost parseru | délka 1–2 B, odečítání, přetečení OID, `PRILIS_VELKY`, limity ATV, `INTERNI` | 2.2 |
| op D2 – přísnost leaf × CA, hloubka | parser jen struktura; pravidla leaf v importu; u CA se neznámé kritické nezamítá; kvalifikátory politik neprůhledně; leaf PG ≈ 1 036 B | 2.1–2.3, 3.2 |
| bz d3, bz d5 | escapování Cc/Cf; `der` vždy kopie | 2.1, 5.2 |
| ke 5 – `kSecImportItemCertChain` s leaf | `ostatni` bez leaf, dedup; fallback AKI + vydavatel | 3.2 |
| bz d4, op d7 | `contentEquals`, SKI/AKI nenulové | 3.2 |
| ke 6, op d6 – PG přísnější než `16` 5.10 bod 3 | **otevřené [C10]**, text podle A (= `16`); `core.prostredi` × `27` 2.4 = [ODCHYLKA] | 3.2, 12, 13 |
| ke 8 – OID | jen politiky leaf, prefix s tečkou | 3.2 |
| bz – N-4 není hranice | dopad `16` kap. 11 | 9, 13 |
| ke 10 – OpenSSL `-ext` | poznámka, pojistkou je `ZnameCaTest` | 3.1 |
| ke 4 – test limitu nikdy netestuje 512 B | nejdelší platná Data a hlavička + přepočet na 512 B; literál 6 000 B (strop ≈ 6 120 B) | 2.3 |
| op d8 – diagnostika (MVVM, CI P3, S6, alias spiku) | ViewModel, dvě explicitní volání, S6 přes JVM test [C4], API pro alias spiku | 6.2, 12 |
| bz d2, op d14 – CI pravidlo 4 | rozšířeno na soubory a tvary | 8.6 |
| bz d1 – CVE-2026-13586 (BC PKCS#12) | mimo hlavní vlákno + limit 64 KiB, jinak přijaté riziko | 4.2, 9 |
| bz d8, d9, d11 | do kap. 14 | 14 |
| bz d10, op d11 – `gen_test_certs.py` | fiktivní EIČ, značka SYNTETICKY, bez tvrzení o determinismu; zdroj CA (URL, datum) | 8.5 |
| op d10 – textové konflikty s PR 6 | samostatný záznam Z17; labely sjednotit po merge | 10.2 |
| op d13 – velikost | **otevřené [C9]** PR 4a/4b | 11, 12 |

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **E7 – parser DER** v `eet/commonMain` (čistý Kotlin, bez JVM API).
  - Kontroluje **strukturu** DER, nikdy nehází (vnější pojistka → `INTERNI`) a vrací typovanou chybu s offsetem.
  - Vrací platnost (epoch s), subjekt a vydavatele (DER i text), CN/EIČ, SKI, AKI, politiky, KU, BC, SPKI (modul, exponent) a otisk SHA-256.
  - Pravidla pro pokladní certifikát (RSA 2048–4096, KU, není CA, neznámé kritické rozšíření) kontroluje import, ne parser, aby CA s nepodstatným rozšířením neblokovala import.
  - Limit leaf je 6 000 B (obálka ≤ 12 000 B), certifikátů CA 8 192 B. Opraví i „platnost do: ?“ na iOS.
- **N-4 – kontrola prostředí** (čistá funkce v `eet`):
  - pořadí zdrojů: otisk rootu → otisk SubCA → AKI + vydavatel leaf (jen bez SubCA v `.p12`); rootu a SubCA se věří jen při provázání (subject/issuer + SKI/AKI);
  - OID jen u leaf a jen doplňkově; v PG stačí znak testu bez znaku produkce [C10];
  - výsledek `Shoda` nese `OverenyCertifikat`, bez něj klíč uložit nejde (bz D3);
  - cíl = prostředí DB [ODCHYLKA `27` 2.4];
  - produkční CA jsou známé, neověřené je jen OID produkčního leaf (O8).
- **E9 – klíč:**
  - alias `eet-{pg|prod}-{otisk16}`;
  - **pár klíč × certifikát se ověří v paměti před zápisem**;
  - nikdy se nepřepíše jiným klíčem; řízená výměna je povolená jen pro **týž pár**, když uložený klíč trvale nepodepisuje;
  - Android: AndroidKeyStore bez autentizace a bez StrongBoxu;
  - iOS: Keychain s `AfterFirstUnlockThisDeviceOnly`; klíč `kSecClassKey` (tag + `applicationLabel`) + metadatová položka (`service` podle prostředí, `generic` = instalace) [C2];
  - neexportovatelnost na iOS nejde zaručit [ODCHYLKA `28` bz 6(c), C7].
- **Podepisovač [F7]:** `KlicoveUloziste.podepisovac(prostredi, alias, certifikatDer)` nedělá I/O při vytvoření a nic nekešuje. V každém `sign()` ověří, že modul a exponent klíče pod aliasem = DER z DB, jinak `KLIC_CHYBI` (bz 6a).
- **Orchestrace importu v `core`** [C1]: `SpravaCertifikatu.importuj`, platformní operace přes `core.platform.SpravaKlicu` (implementuje `shared` nad `eet`).
  - Mutex v `PokladnaCore`.
  - Kontroly před zápisem klíče.
  - Aktivace a audit v jedné transakci [ODCHYLKA `16` 5.10 krok 8].
  - Úklid klíčů po commitu podle [C8]: neaktivní až po vypršení [ODCHYLKA `16` 5.10 krok 7].
- **Fronta:** po commitu háček `PoAktivaciCertifikatu` → `zpracuj(Spoustec.CERTIFIKAT)` [F3], **žádný zásah ani řez blokací** (op K1). Háček zapojí PR, který se mergne druhý [MERGE].
- **Bez DDL:** labely v `Certifikat.sq`; pojistný trigger aktivace navrhuji schémovému PR (kap. 14).
- **Další body:** `e.message` → `PuvodChyby.z` (i v `DiagnostikaScreen`); `upravPokladnu`/`zalozPokladnu` varují při neshodě EIČ; limit DER testem přes `EetPriprava`.
- **`KtorEetOdesilac`, `EetPriprava` ani `EetOdesilac` se nemění.**
- Rozdělení na PR 4a (parser, N-4) a PR 4b (klíče, import, diagnostika) [C9].

### 0.2 Rozsah (PR 4a + 4b podle [C9])

- **`eet` (4a):**
  - `certifikat/`: `DerCteni`, `X509Udaje`, `JmenoX500`, `CasDer`, `ZnameCa`, `KontrolaProstrediCertifikatu`, `KontrolaLeaf`, `OverenyCertifikat`, `AliasKlice`, `MAX_DER_CERTIFIKATU_B`;
  - testovací vektory [C6], `gen_test_certs.py`.
- **`eet` (4b):**
  - `crypto/`: `P12Import`, `NactenyP12`, `KlicoveUloziste` (Android, iOS, JVM), `OvereniPodpisuRsa`; `P12Loader` jako tenký obal;
  - `androidDeviceTest` v `eet/build.gradle.kts`.
- **`core` (4b):**
  - `konfigurace/SpravaCertifikatu`, `platform/SpravaKlicu`;
  - labely `Certifikat.sq`; `VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT`;
  - háček, mutex, audit, Z17.
- **`shared` (4b):** adaptér `SpravaKlicuPlatforma`, `DiagnostikaCertifikatuViewModel` + úprava `DiagnostikaScreen` [C4].
- **CI (4b):** `tools/ci/kontrola-klice.sh` (+ `--samotest`).

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| `UlozisteKlicu` (rozhraní), `ParametryEet`, `Spoustec.CERTIFIKAT`, sémantika jednorázového pokusu | PR 6 + schémový PR [F3, F7, F8] |
| `ZarizeniTrezor.existujeAlias` nad iOS metadaty, `aktualizujInstalaci` po nové instalaci, DI | PR 7 |
| UI importu, potvrzení varování, „Odebrat certifikát“, „Vrátit předchozí certifikát“ | fáze 4 |
| úklid osiřelých klíčů mimo DB | fáze 4 (požadavky kap. 14) |
| obnova přes API CA EET | fáze 5 |
| kryptografické ověření podpisů řetězce `.p12` | nebude (`16` 5.10 bod 5) |

### 0.4 Hranice PR

| | PR 4a | PR 4b | schémový PR | PR 6 | PR 7 | fáze 4 |
|---|---|---|---|---|---|---|
| parser, N-4, alias, `OverenyCertifikat` | ✔ | | | | | |
| klíč: uložení, podpis, mazání | | ✔ | | | | |
| `UlozisteKlicu` | | implementace se stejnou signaturou | | rozhraní + fake | DI | |
| import, aktivace, audit | | ✔ | (trigger aktivace, kap. 14) | | | UI |
| `zpracuj(CERTIFIKAT)` | | háček (zapojí, je-li PR 6 už v `main`) | `CERTIFIKAT` ve výčtu | jednorázový pokus; zapojí háček, je-li PR 4b už v `main` | | |
| `existujeAlias` s instalací (iOS) | | rozložení + `existuje` | | | skutečný trezor | |

### 0.5 Nálezy: kód × dokumenty

1. **[`28` 2.2 (b), `24` 2.2]** `kSecAttrService` a `kSecAttrGeneric` jsou jen atributy `kSecClassGenericPassword`. Plní je metadatová položka; klíč je oddělený tagem s prefixem prostředí [ODCHYLKA `28` bz 6(b), formální].
2. **[`P12Loader.android.kt:22, 43`]** pevný alias a `setEntry` bez `containsAlias` (přepis) → E9; starý alias spiku smaže diagnostika (kap. 6.2).
3. **[`P12Loader.android.kt:32`, `DiagnostikaScreen.kt:98, 109`]** `e.message` → `PuvodChyby.z(e)`.
4. **[`P12Loader.ios.kt:50, 100`]** klíč jen v paměti, `notAfter = null`; `SecCertificateCopyNotValidAfterDate` až od iOS 18 → parser v `commonMain`.
5. **[`P12Loader.*:36`, `.ios.kt:79`]** bere první klíč nebo identitu bez kontroly počtu → víc než jeden = odmítnutí.
6. **[`Certifikat.sq:10`]** CHECK `der` ≤ 8 192 > limit obálky → import vynutí 6 000 B, CHECK zůstává jako pojistka.
7. **[`28` 3.4]** PR 6 přidává label `aktivni`, PR 4 ho nepoužije; po merge obou labely sjednotit (kap. 10.2).
8. **[`EetSigner.kt:48`]** EIČ regexem z textu subjektu → CN parseru (`matchEntire`).
9. **[`16` 3.4]** `CertifikatProvider`/`StavKlice` jsou nahrazené podle [F7], PR 4 je nezavádí.
10. **[`PodpisChyby.ios.kt:9`]** sonda „chráněná data“ není s `AfterFirstUnlock` potřeba (stačí −25308) [D].
11. **[`02` 3.6 bod 7 × `16` 5.10 krok 7]** rozpor zdrojů v tom, kdy mazat starý klíč → [C8].

---

## 1. Varianty (přehled; otázky kap. 12)

| # | Téma | Text podle |
|---|---|---|
| C1 | orchestrace importu | **A: `core`** |
| C2 | iOS Keychain | **A: `kSecClassKey` + metadata** |
| C3 | neznámý vydavatel v produkci | **A: odmítnout** |
| C4 | diagnostika a S6 | **A: uložení jen při `Shoda(PLAYGROUND)`, S6 přes JVM test** |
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
    /** Nikdy nehází: vnitřní IndexOutOfBounds/IllegalArgument/CharacterCoding → Chyba(INTERNI). max > MAX_DER_CA_B → PRILIS_VELKY. */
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
    val der: ByteArray                                    // vždy KOPIE (get), bz d5
    val otiskSha256: String; val serioveCislo: String
    val vydavatel: JmenoX500; val subjekt: JmenoX500
    val platnyOd: Long; val platnyDo: Long                // epoch s UTC
    val algoritmusKlice: String                           // OID
    val rsaModul: ByteArray?; val rsaExponent: ByteArray? // bez úvodních nul; null u ne-RSA (kopie)
    val rsaBitu: Int?
    val spki: ByteArray                                   // kopie
    val ski: ByteArray?; val aki: ByteArray?              // AKI = jen keyIdentifier [0]
    val politiky: List<String>                            // OID, kvalifikátory se nečtou
    val keyUsage: Set<KeyUsage>?; val jeCa: Boolean?
    val kritickaNeznama: List<String>                     // OID neznámých kritických rozšíření (rozhoduje volající)
    val eic: String?                                      // CN, jen při matchEntire CZ[0-9]{8,10}
    val jeSelfSigned: Boolean                             // subjekt.der contentEquals vydavatel.der
}
class JmenoX500 internal constructor(/* der, atributy */) {
    val der: ByteArray                                    // kopie
    val cn: String?                                       // právě jeden CN, jinak null
    /** RFC 4514 (CN, O, C, organizationIdentifier, description); Unicode Cc a Cf (vč. U+200E/F, U+202A–E,
     *  U+2066–9) → \uXXXX; ≤ 256 zn. (bz d3) */
    fun zobrazeni(): String
}
object CasDer { fun utc(rok: Int, mesic: Int, den: Int, h: Int, m: Int, s: Int): Long? }
```

### 2.2 Pravidla (struktura DER, RFC 5280) – pro leaf i CA stejně

- **Délky** (bz D5):
  - jen definitní; krátký tvar < 128, dlouhý tvar **jen 1–2 bajty** (`0x81` jen pro 128–255, `0x82` jen pro ≥ 256), bez úvodní nuly;
  - `0x83`, `0x84` a `0x80` → `NENI_DER`;
  - kontrola odečtením (`len > end − pos`), nikdy sčítáním; každý bajt `and 0xFF`.
- **Tagy:** jen nízký tvar (< 31); neočekávaný tag v pevné struktuře → `NEOCEKAVANY_TAG`.
- **INTEGER** minimální a neprázdný; sériové číslo 1–21 B; modul a exponent kladné.
- **BOOLEAN** jen `0xFF`; explicitní `critical FALSE` → `NENI_DER`.
- **BIT STRING:** klíč a podpis s 0 nevyužitými bity; KU podle DER named bit list.
- **OID:** minimální base-128, ≤ 64 B, před posunem kontrola `arc > Long.MAX_VALUE ushr 7` → `OID`.
- **Čas:** UTCTime 13 zn. (YY ≥ 50 → 19YY), GeneralizedTime 15 zn. bez zlomků; kontrola dne v měsíci; `platnyDo > platnyOd`.
- **Struktura:**
  - 3 prvky `Certificate`, bez dat za koncem; v3;
  - `tbs.signature` == vnější algoritmus (`contentEquals`);
  - unique ID se přeskočí;
  - duplicitní OID rozšíření → chyba;
  - neznámé rozšíření (i kritické) se **jen zaznamená** do `kritickaNeznama` (op D2).
- **Hloubka a kvalifikátory** (op D2):
  - hloubka ≤ 10;
  - obsah `extnValue` (OCTET STRING) se čte jako nový DER s vlastním počítáním hloubky od 0;
  - `policyQualifiers` se přeskočí jako neprůhledný TLV (jen kontrola délky). Skutečný PG leaf (`userNotice`/`explicitText`) by jinak vyšel na hloubku 11.
- **Řetězce:**
  - CN jen `UTF8String`/`PrintableString`;
  - ostatní atributy `UTF8String`/`PrintableString`/`IA5String`, jiné typy `#hex`;
  - UTF-8 striktně, výjimka z dekódování → `RETEZEC`.
- **Limity:** rozšíření ≤ 32, politik ≤ 16, RDN ≤ 32, ATV v jednom RDN ≤ 4, ATV celkem ≤ 32, hodnota ≤ 256 B → `LIMIT_POCTU`.
- **Mimo parser:** RSA a velikost klíče, KU, BC a neznámá kritická rozšíření leaf (`KontrolaLeaf`, kap. 3.2); podpisy řetězce (`16` 5.10 bod 5); čas vůči hodinám (import).
- Oponent ověřil, že 4 CA a 3 PG leaf (≈ 1 036 B) projdou strukturálními pravidly.

### 2.3 Limity velikosti

| Konstanta | Hodnota | Účel |
|---|---|---|
| `MAX_P12_B` | 65 536 | vstup `.p12` [D] |
| `MAX_DER_CA_B` | 8 192 | každý certifikát v `.p12` (= CHECK `certifikat.der`) |
| `MAX_DER_CERTIFIKATU_B` | **6 000** | leaf: obálka s Daty 512 B a podpisem RSA 4096 ≤ 12 000 B; podle ke 4 vychází strop ≈ 6 120 B (režie ≈ 3 154 B) |

**`LimitDerObalkyTest`** (ke 4). `kontrolaDat` přijme nejvýš ≈ 316 B, Data 512 B tedy sestavit nejdou. Test proto:

- použije nejdelší platná Data, nejdelší hlavičku (`overeni` uvedeno, `prvni_zaslani=false`), fake signer s DER 6 000 B a podpisem 512 B (684 zn. base64) přes `EetPriprava.priprav`;
- tvrdí **`velikostB − len(Data) + 512 ≤ 12 000`** a zároveň, že s DER 6 200 B by přepočtená velikost 12 000 B přesáhla (limit není o víc než ~200 B přísnější);
- zapíše skutečnou délku nejdelších Dat.

`EetPriprava` se nemění.

### 2.4 Výpis a soukromí

`toString()` typů parseru je bez subjektu a EIČ. Do DB jde `zobrazeni()`, do logu jen `ChybaDer` + offset.

---

## 3. Kontrola prostředí (N-4, `eet/commonMain`)

### 3.1 Známé CA

```kotlin
class ZnamaCa(val prostredi: EetEnvironment, val role: Role /* ROOT | SUB */, val otiskSha256: String,
              val ski: String, val subjektSha256: String /* SHA-256 DER Name */, val cn: String)
class ZnameCa(val ca: List<ZnamaCa>) { companion object { val VYCHOZI: ZnameCa } }   // 4 položky z 02 kap. 2.1
```

| Prostředí | Role | CN | Otisk (DER) | SKI |
|---|---|---|---|---|
| PRODUKCE | ROOT | EETv2 NCA Root CA RSA 09/2026 | `639554D8…11197A2F` | `4FC507C8…7FDB92BA` |
| PRODUKCE | SUB | EETv2 NCA SubCA RSA 10/2026 | `9F54D1FE…BC884AE0` | `4AFECCD2…E9156B64` |
| PLAYGROUND | ROOT | playground EETv2 NCA RootCA RSA 05/2026 | `61C1E3C7…7C604619` | `27626C8F…0B46E541` |
| PLAYGROUND | SUB | playground EETv2 NCA SubCA RSA 05/2026 | `464FFC1F…D60627CA` | `9EC23A59…48495177` |

- Plné hodnoty jsou v `02` 2.1. `subjektSha256` dopočte koder.
- **Pojistka [MERGE]:** `ZnameCaTest` přepočítá otisk, SKI a `subjektSha256` vlastním parserem a `Sha256` z veřejných DER [C6].
- Konstanty se neopisují z výstupu OpenSSL 4.1 `-fingerprint -sha256` s `-ext` – ten vypisuje nestabilní otisk (ke 10).

### 3.2 Algoritmus

```kotlin
object KontrolaLeaf { fun over(leaf: X509Udaje): DuvodOdmitnuti? }      // JE_CA, KEY_USAGE, KLIC_NENI_RSA, KLIC_VELIKOST (2048–4096), KRITICKE_NEZNAME
object KontrolaProstrediCertifikatu {
    fun vyhodnot(leaf: X509Udaje, ostatni: List<X509Udaje>, cil: EetEnvironment, zname: ZnameCa = ZnameCa.VYCHOZI): VerdiktProstredi
}
sealed interface VerdiktProstredi {
    class Shoda internal constructor(val overeny: OverenyCertifikat, val zdroj: ZdrojUrceni /* ROOT|SUBCA|AKI|ZNAK_TESTU */,
                                     val rootOtisk: String?, val varovani: Set<VarovaniCertifikatu>) : VerdiktProstredi
    data class Odmitnuto(val duvod: DuvodOdmitnuti) : VerdiktProstredi
}
/** Jediný vstup pro uložení klíče (bz D3): vzniká jen při Shoda; nese prostředí, leaf a alias. */
class OverenyCertifikat internal constructor(val prostredi: EetEnvironment, val leaf: X509Udaje, val alias: String)
enum class DuvodOdmitnuti { JE_CA, KEY_USAGE, KLIC_NENI_RSA, KLIC_VELIKOST, KRITICKE_NEZNAME,
                            JINE_PROSTREDI, ZNAK_TESTU, NEZNAMY_VYDAVATEL, ROZPOR_RETEZCE }
```

```
0  KontrolaLeaf.over(leaf) ≠ null → Odmitnuto
1  ostatni := certifikáty z .p12 BEZ leaf (contentEquals DER), deduplikované podle DER (ke 5)
2  sub  = c ∈ ostatni: c.subjekt.der ≡ leaf.vydavatel.der ∧ leaf.aki ≠ null ∧ c.ski ≠ null ∧ c.ski ≡ leaf.aki   (≡ = contentEquals)
   root = c ∈ ostatni: c.subjekt.der ≡ sub.vydavatel.der ∧ sub.aki ≠ null ∧ c.ski ≡ sub.aki ∧ c.jeSelfSigned
   (> 1 kandidát → ROZPOR_RETEZCE)
3  znaky:
     root známý (otisk) → +prostředí, zdroj ROOT
     sub známý (otisk)  → +prostředí, zdroj ?= SUBCA
     ŽÁDNÝ c ∈ ostatni s c.subjekt.der ≡ leaf.vydavatel.der                          // fallback (ke 5) [ODCHYLKA 16 5.10 bod 1]
        ∧ leaf.aki ≡ zname.SUB.ski ∧ sha256(leaf.vydavatel.der) == zname.SUB.subjektSha256 → +prostředí, zdroj AKI
   sub ≠ null ∧ sub neznámý ∧ leaf.aki ∈ zname.ski → ROZPOR;  sub známý ∧ root ≠ null ∧ root neznámý → ROZPOR
   |znaky| > 1 → ROZPOR
4  OID: jen leaf.politiky (CA mají anyPolicy); prefix po celých obloucích – konstanty končí tečkou (ke 8):
     OID_PROD = "1.2.203.19122063.10.1.102."   OID_PG = { "…10.2.102.", "…10.4.102." }
   test  = PLAYGROUND ∈ znaky ∨ CN vydavatele obsahuje „playground“ (ignoreCase) ∨ politika s prefixem OID_PG
   ostrá = PRODUKCE ∈ znaky ∨ politika s prefixem OID_PROD
5  cil = PLAYGROUND [C10 A = 16 5.10 bod 3]:
         ostrá → (PRODUKCE ∈ znaky ? JINE_PROSTREDI : ROZPOR)
         PLAYGROUND ∈ znaky → Shoda(zdroj)
         test (bez známé CA) → Shoda(ZNAK_TESTU) + info VYDAVATEL_PG_NEZNAMY
         jinak → NEZNAMY_VYDAVATEL
   cil = PRODUKCE: test → ZNAK_TESTU;  PRODUKCE ∈ znaky → Shoda (+ OID_NEZNAME, chybí-li politika s OID_PROD)
                   jinak → NEZNAMY_VYDAVATEL [C3 A]
6  Shoda → OverenyCertifikat(cil, leaf, AliasKlice.pro(cil, leaf.otiskSha256))
```

- **[ODCHYLKA `27` 2.4]** `cil` = `core.prostredi`, ne `overene.prostredi`: v release + vývojářský režim je PG/`JEN_OVERENI` legitimní. Prostředí DB vzniká jen z `PovolenaDb` (`27` 2.2, CI P3), vazba na `OvereneProstredi` je tedy nepřímá.
- **[ODCHYLKA `16` 5.10 bod 1]** fallback AKI se použije jen u `.p12` bez certifikátu vydavatele, a to s kontrolou AKI **i** vydavatele (subject DER). Bod 1 předpokládá řetězec.
- **N-4 není bezpečnostní hranice** (`16` 5.10 bod 5). Oddělení prostředí drží DB, endpoint a D12. N-4 chrání před omylem.

### 3.3 Rozhodovací tabulka (výběr; úplná matice = test kap. 8.1)

| Obsah `.p12` (bez leaf) | OID leaf | DB PG | DB PRODUKCE |
|---|---|---|---|
| PG root + SubCA | 10.2.102.0.1 | **Shoda (ROOT)** | ZNAK_TESTU |
| PG SubCA bez rootu | 10.4.102.x | Shoda (SUBCA) | ZNAK_TESTU |
| nic; AKI + vydavatel = PG SubCA | – | Shoda (AKI) | ZNAK_TESTU |
| nová PG CA (neznámá), CN „playground“ / OID 10.2 | * | Shoda (ZNAK_TESTU) + info [C10] | ZNAK_TESTU |
| PROD root + SubCA | 10.1.102.x.y | JINE_PROSTREDI | **Shoda (ROOT)** |
| PROD root + SubCA | chybí / jiné | JINE_PROSTREDI | Shoda + `OID_NEZNAME` |
| PROD root + SubCA | 10.2.102.* | ROZPOR | ZNAK_TESTU |
| PROD root + nová SubCA (provázaná) | 10.1.102.* | JINE_PROSTREDI | Shoda (ROOT) |
| jen root (bez SubCA); AKI a vydavatel leaf = známá SubCA prostředí | OID prostředí | Shoda (AKI), je-li SubCA PG | Shoda (AKI), je-li SubCA PROD |
| SubCA se známým SKI, cizí otisk | * | ROZPOR | ROZPOR |
| PG SubCA pod PROD rootem | * | ROZPOR | ROZPOR |
| neznámý vydavatel bez znaku testu | – | NEZNAMY_VYDAVATEL | NEZNAMY_VYDAVATEL [C3] |
| `10.1.1020.x` (prefix bez tečky) | – | NEZNAMY_VYDAVATEL | ne-ostrá → `OID_NEZNAME` (ke 8) |

Řádek „jen root“: fallback se použije, protože v `ostatni` není certifikát se subjektem = vydavatel leaf. Neprovázaný root se ignoruje (ke 5: dřív by vedl na `NEZNAMY_VYDAVATEL`).

---

## 4. `.p12`, úložiště klíčů a podpis (E9, `eet`)

### 4.1 API

```kotlin
// cz.ok3nko.eet.crypto
expect object P12Import {
    /** Nehází; volat mimo hlavní vlákno (bz d1). Heslo se ve finally přepíše nulami. */
    fun nacti(p12: ByteArray, heslo: CharArray): VysledekNacteni
}
sealed interface VysledekNacteni {
    class Ok(val p12: NactenyP12) : VysledekNacteni
    data class Chyba(val druh: ChybaP12, val platformniKod: Long?, val puvod: String) : VysledekNacteni
}
enum class ChybaP12 { PRILIS_VELKY, HESLO_NEBO_SOUBOR, POSKOZENY, BEZ_KLICE, VICE_KLICU, BEZ_CERTIFIKATU, PLATFORMA }

class NactenyP12 internal constructor(/* platformní klíč */) : AutoCloseable {
    val certifikatDer: ByteArray; val ostatniDer: List<ByteArray>   // kopie
    override fun close(); override fun toString() = "NactenyP12(***)"
    companion object {
        /** Jen testy (op D7): bez klíče; uloz s ním vrátí Chyba("testovaci"). Opt-in ERROR; CI ho mimo test zakáže. */
        @TestovaciApiEet fun testovaci(certifikatDer: ByteArray, ostatniDer: List<ByteArray>): NactenyP12
    }
}
@RequiresOptIn(level = RequiresOptIn.Level.ERROR) annotation class TestovaciApiEet

object AliasKlice { fun pro(p: EetEnvironment, otiskSha256: String): String; fun platny(p: EetEnvironment, alias: String): Boolean }

expect class KlicoveUloziste() {
    /** Jen ověřený certifikát (bz D3). Postup kap. 4.1.1. Nikdy nepřepíše jiným klíčem. */
    fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean              // idempotentní
    fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu   // PR 7; metadata i klíč
    fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean
    fun seznam(prostredi: EetEnvironment): List<String>
    fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray?
    fun smazAliasSpiku(): Boolean                                             // Android: eet-pokladni-certifikat; iOS true (op d8)
    /** [F7] Signatura UlozisteKlicu.podepisovac. Bez I/O; nekešuje; chyby až v sign(). */
    fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner
}
sealed interface UlozeniKlice {
    data class Ulozeno(val novy: Boolean, val vymenen: Boolean = false)   // vymenen = řízená výměna téhož páru (op D3)
    data object ParNesouhlasi                                            // klíč z .p12 ≠ certifikát (bz D1) – nic nezapsáno
    data object JinyKlicPodAliasem
    data class Nedostupne(val kod: Long?); data class Chyba(val puvod: String)
}
sealed interface OvereniKlice { data object Ok; data object Nesouhlasi; data class Chyba(val druh: DruhChybyPodpisu, val kod: Long?) }
sealed interface StavAliasu { data object Ano; data object Ne; data class Nedostupny(val kod: Long?) }
expect object OvereniPodpisuRsa { fun over(certifikatDer: ByteArray, data: ByteArray, podpis: ByteArray): Boolean }
```

#### 4.1.1 `uloz` (všechny platformy)

```
0  overeny.leaf.der ≡ p12.certifikatDer, jinak Chyba("nesoulad")        // DER se bere z overeny (kopie), ne znovu z p12 (bz d5)
1  PÁR V PAMĚTI (bz D1): veřejný klíč privátního klíče z p12 (Android RSAPrivateCrtKey modulus + publicExponent;
   iOS SecKeyCopyPublicKey → PKCS#1) ≡ (rsaModul, rsaExponent) z leaf, jinak ParNesouhlasi – bez zápisu
2  pod aliasem nic → zapiš (platforma) → Ulozeno(novy = true)
3  pod aliasem klíč: (modul, exponent) uloženého ≡ leaf?                 // op d12: modul + exponent, ne `encoded`
     ne  → JinyKlicPodAliasem (nikdy nepřepsat)
     ano → zkušební podpis uloženým klíčem:
             OK → Ulozeno(false) (iOS: oprava atributů a upsert metadat, kap. 4.3)
             KLIC_DOCASNE_NEDOSTUPNY → Nedostupne
             jiná chyba → ŘÍZENÁ VÝMĚNA (op D3): smaz(alias) + zapiš klíč z p12 (týž pár, ověřeno v kroku 1)
                          → Ulozeno(novy = true, vymenen = true)
```

- Invariant „nikdy nepřepsat **jiným** klíčem“ platí dál: výměna je povolená jen po kroku 1 a jen pro shodný veřejný klíč.
- **`sign()` v každém volání** (bz 6a, 6c): načte klíč pod aliasem → porovná (modul, exponent) s DER z parametru (parsovaný při vytvoření, chyba až v `sign()`) → podepíše. Neshoda nebo chybějící klíč → `KLIC_CHYBI` (`puvod = "klicNesouhlasi"`/`"getKeyNull"`).
- **Procesní zámek zápisu** (bz D6): `uloz`, `smaz` a řízená výměna běží pod jedním procesním zámkem v `KlicoveUloziste` (`synchronized` objekt, resp. `Mutex` v adaptéru) a evidují aliasy zapsané v tomto běhu (`zapsaneVTomtoBehu()`) pro úklid ve fázi 4 (kap. 14).
- Ověření podpisu je platformní (RSA verify bez `BigInteger` v `commonMain` nedává smysl), fáze 5 ho znovu použije.

### 4.2 Android (`androidMain`)

| Krok | Volání |
|---|---|
| načtení | `KeyStore("PKCS12").load` na `Dispatchers.Default` (bz d1), právě jeden `isKeyEntry`; řetězec + ostatní certifikáty; heslo `fill(0)` |
| pár v paměti | `(key as RSAPrivateCrtKey).modulus/publicExponent` vs DER; jiný typ klíče → `ParNesouhlasi` |
| uložení | `containsAlias` → větve 4.1.1; zápis `setEntry(alias, PrivateKeyEntry(klic, řetězec), KeyProtection.Builder(PURPOSE_SIGN).setDigests(SHA256).setSignaturePaddings(RSA_PKCS1).build())` |
| shoda uloženého | **modul z `(getKey(alias) as RSAKey).modulus`** (klíč, ne uložený certifikát – bz D1), exponent z `getCertificate(alias)` |
| zakázáno | `setUnlockedDeviceRequired`, `setUserAuthenticationRequired`, `setIsStrongBoxBacked`, `setUserConfirmationRequired` (CI) |
| podpis | `load(null)` → `getKey` (null → `KLIC_CHYBI`) → shoda modulu a exponentu → `Signature("SHA256withRSA")` |
| úroveň | `KeyInfo.securityLevel` (API 31) jen do diagnostiky |

- **Přechodné chyby** (beze změny `KlasifikacePodpisu.android`): API 33+ `isTransientFailure` → `KLIC_DOCASNE_NEDOSTUPNY`; **API 31–32 vše `PODPIS`** [D]. Následek: blokace `PODPIS`; obnoví ji N14 nebo nový import (jednorázový pokus `CERTIFIKAT`, kap. 5.7).
- Klíč v AKS je neexportovatelný. `PrivateKey` z PKCS12 zůstane v haldě do GC (přijato).
- **CVE-2026-13586** (BC < 1.85, PKCS#12 bez horní meze iterací): import mimo hlavní vlákno, limit 64 KiB, jinak přijaté riziko [D]. Předkontrola `MacData.iterations` by vyžadovala čtečku BER (PFX bývá BER) a je mimo rozsah.

### 4.3 iOS (`iosMain`) – Keychain [C2 A]

| Položka | Třída | Atributy | Data |
|---|---|---|---|
| privátní klíč | `kSecClassKey`, `KeyClassPrivate`, `KeyTypeRSA` | `ApplicationTag` = `"cz.ok3nko.pokladna.eet." + alias`; **`ApplicationLabel`** = SHA-1 veřejného klíče (iOS ho plní sám; koder ověří, že jde o SHA-1 PKCS#1 a dopočte ho z DER); `Label` = alias; `IsPermanent`; **`Accessible` = `AfterFirstUnlockThisDeviceOnly` výslovně**; `Synchronizable` = false | viz fallbacky |
| metadata ([K2 A]) | `kSecClassGenericPassword` | `Service` = `"cz.ok3nko.pokladna.eet." + PLAYGROUND\|PRODUKCE`, `Account` = alias, `Generic` = instalace, `Accessible` = `AfterFirstUnlockThisDeviceOnly` výslovně, `Synchronizable` = false | DER (veřejný) |

- **Dotazy na klíč** (bz D2, op d1): vždy tag **a** `ApplicationLabel`, `kSecMatchLimitAll`. Právě 1 položka, jinak `Chyba("vicePolozek")` (import) / `PODPIS` (podpis). `SecItemDelete` jen s oběma atributy.
- **Fallbacky zápisu klíče** (op D8, bz d6), v tomto pořadí:
  1. `kSecValueRef` = `SecKeyRef` z identity;
  2. identita (`kSecValueRef` = `SecIdentityRef`, zapíše certifikát i klíč; varianta C2 B);
  3. `SecKeyCopyExternalRepresentation` → **jen `CFData`**, bez `toByteArray()`, předat do `kSecValueData`, ihned `CFRelease`, ve vlastní funkci `zapisKlicPresData` ve vlastním souboru.

  Koder zapíše použitou variantu do `09`.
- **Atributy u existující položky** (bz D4): ve větvi „existuje“ se čte `kSecReturnAttributes`. Když `Accessible` ≠ `AfterFirstUnlockThisDeviceOnly` nebo `Synchronizable` ≠ false, následuje `SecItemUpdate`. Pokud selže → `Chyba("atributy")`, import odmítnut.
- **`smaz`:** nejdřív metadata, pak klíč (bz d7, op d2); −25300 = OK.
- **`existuje`:** `Ano` jen tehdy, když existují metadata (se shodnou instalací, je-li zadaná) **i** klíč (bez `kSecReturnData`/`Ref`).
- **`podepisovac.sign`:** dotaz (tag + label): −25308 → `KLIC_DOCASNE_NEDOSTUPNY`, −25300 → `KLIC_CHYBI`; pak shoda veřejného klíče a `SecKeyCreateSignature`.

**Zamčené zařízení:**

| Stav | Čtení a podpis | Zápis a mazání |
|---|---|---|
| po prvním odemčení, zamčeno | funguje (S8) | funguje |
| před prvním odemčením | −25308 → `KLIC_DOCASNE_NEDOSTUPNY` (D-f) | `Nedostupne(−25308)`, úklid příště |

**Neexportovatelnost [ODCHYLKA `28` bz 6(c)] – otevřené [C7]:**

- `kSecAttrIsExtractable`/`IsSensitive` jsou atributy macOS (bezpecak potvrdil). `SecKeyCopyExternalRepresentation` selže jen pro klíč v Secure Enclave nebo na čipové kartě; SE RSA neumí.
- Kód v našem procesu tedy softwarový klíč exportovat umí. Podle C7 A je to přijaté riziko s opatřeními:
  - `ThisDeviceOnly` (záloha na jiné zařízení ani iCloud);
  - sandbox;
  - v kódu jediná exportní cesta, fallback 3 (CI pravidlo 3 povolí `SecKeyCopyExternalRepresentation` jen ve funkcích `verejnyKlic` a `zapisKlicPresData`);
  - ověření faktu na fyzickém iPhonu (kap. 8.4).

**Další iOS fakta:**

- `SecPKCS12Import` do Keychainu nezapisuje.
- Položky Keychainu přežijí odinstalaci aplikace (kap. 9, `PRIVACY.md`, kap. 14).
- `kSecImportItemCertChain` obvykle obsahuje i leaf. `ostatniDer` ho proto vynechá (contentEquals) a odstraní duplicity (ke 5). Koder ověří, že obsahuje SubCA a root.

### 4.4 JVM

`P12Import` přes JDK. `KlicoveUloziste` drží **procesní** mapu (jako skutečné úložiště: nová instance klíč najde, op d3). Testy ji čistí `internal fun vycistitProTesty()`.

### 4.5 Chyby bez obsahu

- Žádné `e.message`, `"$e"`, `toString()` výjimky ani `localizedDescription`. Jen `PuvodChyby.z(e)` + platformní kód. Platí i pro `DiagnostikaScreen.kt:98, 109`.
- **Chyby `.p12`:**
  - iOS −25293/−25264 → `HESLO_NEBO_SOUBOR`, −26275 → `POSKOZENY`;
  - Android/JVM → `HESLO_NEBO_SOUBOR` [D].
- Heslo, `.p12`, DER, alias ani EIČ se nikdy nelogují.

### 4.6 `P12Loader` a `LoadedCertificate`

- `P12Loader.load` je jen pro testy a diagnostiku: obal nad `P12Import`, podpis v paměti, na Androidu **bez zápisu do AKS**.
- `LoadedCertificate.notAfter` z parseru, nové `platnyDo: Long?`, `eic` z CN.

---

## 5. Import v `core` (N13, `16` 5.10) [C1 A]

### 5.1 API

```kotlin
// core.platform – implementuje shared adaptérem nad KlicoveUloziste; core každé volání obalí
interface SpravaKlicu {
    fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean
}

// core.konfigurace – PokladnaCore.spravaCertifikatu(klice): SpravaCertifikatu
// (lehký obal; MUTEX je PokladnaCore.zamekCertifikatu – jeden na DB, op D6; bez změny OtevreniParametry)
interface SpravaCertifikatu {
    suspend fun importuj(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu> = emptySet()): ImportVysledek
    suspend fun aktivni(): ProdejVysledek<InfoCertifikatu?>
}
enum class VarovaniCertifikatu(val vyzadujePotvrzeni: Boolean) {
    OID_NEZNAME(true), EIC_JINY_NEZ_POKLADNA(true),
    EIC_FRONTA_JINY(true),        // [C12 A] CEKA/ODMITNUTA s eic_popl ≠ CN nového (ke 2)
    VYDAVATEL_PG_NEZNAMY(false),  // [C10 A] PG jen podle znaku testu
    BRZY_KONCI(false),            // platny_do < tedRef + 21 dní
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
class InfoCertifikatu(val id: Long, val eic: String?, val platnyOd: Long, val platnyDo: Long, val otisk16: String,
                      val vydavatel: String)   // toString bez EIČ
```

- **Potvrzení varování** (op d9) [D]: UI (fáze 4) drží `NactenyP12` ve ViewModelu jen po dobu dialogu a zavře ho při zrušení, `onCleared` nebo po 5 min. Heslo se nedrží. `NactenyP12` ani heslo nikdy nejdou do `rememberSaveable`/`SavedStateHandle` (bz d9).

### 5.2 Postup

```
importuj(p12, potvrzena) = core.zamekCertifikatu.withLock { vysledek("Import certifikátu") {
  zdravi ≠ OK → DbNedostupna;  ostatniDer.size > 8 → Odmitnut(PrilisMnoho…)
  // 1. eet, čisté (Dispatchers.Default)
  leaf  = DerCteni.certifikat(p12.certifikatDer, MAX_DER_CERTIFIKATU_B) → Chyba → Odmitnut(Parser(_, false))
  chain = ostatniDer.map { DerCteni.certifikat(it, MAX_DER_CA_B) }      → Chyba → Odmitnut(Parser(_, true))
  verdikt = KontrolaProstrediCertifikatu.vyhodnot(leaf, chain, core.prostredi) → Odmitnuto → Odmitnut(Prostredi)
  ov = verdikt.overeny                                       // dále jen ov.leaf (kopie DER), ne p12.certifikatDer (bz d5)
  // 2. čtení DB
  tedRef = max(core.ted(), casFs, datPrijOvereny)           // jako fronta 28 8.1 (op d4, ke 7)
  ov.leaf.platnyDo ≤ tedRef + 600 → Odmitnut(Prosly);  ov.leaf.platnyOd > tedRef + 600 → Odmitnut(JesteNeplati) [C11 A]
  var = verdikt.varovani + EIC_JINY_NEZ_POKLADNA? + EIC_FRONTA_JINY? (počet CEKA/ODMITNUTA s eic_popl ≠ leaf.eic) + BRZY_KONCI?
  nepotvrzená → VyzadujePotvrzeni(var, n)
  radek = podleOtisku(otisk);  radek == null ∧ aliasExistuje(ov.alias) → Odmitnut(KolizeAliasu)
  // 3.–5. klíč (Dispatchers.IO)
  u = klice.uloz(ov, p12, instalace)
      ParNesouhlasi → Odmitnut(ParNesouhlasi); JinyKlicPodAliasem → Odmitnut(KlicNesouhlasi)
      Nedostupne → KlicNedostupny; Chyba → UlozeniSelhalo
  o = klice.overUlozeny(prostredi, ov.alias, ov.leaf.der)
      ≠ Ok → if (u.novy) klice.smaz(ov.alias)    // VŽDY při novy (bz D1); s řádkem v DB jde o klíč obnovený v tomto volání
             → OvereniPodpisuSelhalo (KLIC_DOCASNE → KlicNedostupny)
  // 6. transakce (NonCancellable); znovu ověřit db_info.prostredi a podleOtisku
  r = tx {
    pred = aktivniId(); radek = podleOtisku(otisk)
    when {
      radek?.id == pred → audit IMPORT("id=<id>;otisk=;opakovany=1;klic=OBNOVEN|EXISTOVAL")
                          zmena = u.novy ? KLIC_OBNOVEN : BEZ_ZMENY
      radek != null     → audit AKTIVACE("id=<radek>;predchozi=<pred|->;zmena=ZNOVU") ; deaktivovat() ; aktivovat(radek.id) == 1
                          (+ IMPORT(…;opakovany=1;klic=OBNOVEN) při u.novy)          zmena = ZNOVU_AKTIVOVAN
      else              → deaktivovat() ; vlozit(…, aktivni = 0) ; id = vlozenoId()                     // op D1: pořadí
                          audit IMPORT("id=<id>;otisk=;zdroj=;potvrzeno=") ; audit AKTIVACE("id=<id>;predchozi=;zmena=NOVY")
                          aktivovat(id) == 1                                                            zmena = NOVY
    } }
  selhání transakce → Chyba/DbNedostupna; KLÍČ SE NEMAŽE (commit mohl proběhnout; další import je idempotentní) (op d5)
  // 7. po commitu (NonCancellable) – úklid podle [C8 A]
  //    smaz(alias) jen pro neaktivní certifikáty této DB s platny_do < tedRef; ne, dokud existují nevyřešené
  //    odložené DB (upozornění OdlozeneDb); chyba → log W bez aliasu
  // 8. háček: core.poAktivaciCertifikatu.po(zmena) – scope.launch, nikdy neblokuje (kap. 5.7)
  Aktivovan(id, zmena, info)
}}
```

- **[ODCHYLKA `16` 5.10 krok 8]** Audit je uvnitř transakce, před `UPDATE aktivni` (připraveno pro trigger z kap. 14).
- **[ODCHYLKA `16` 5.10 krok 7, `02` 3.6 bod 7]** Kdy mazat klíč předchozího certifikátu je **otevřené [C8]**. Text je podle A: ponechat do vypršení a nemazat při odložených DB. Je to blíž `02` 3.6 bod 7, ale ten mluví o aliasu, ne o všech neaktivních.
- Rozhodnutí zařízení import nemění (K3r). `JEN_OVERENI` import povolí. B-2 zavřená nevadí.

### 5.3 Stavy a přechody (certifikát × klíč)

| Stav | Import téhož `.p12` | Import jiného `.p12` | Podpis |
|---|---|---|---|
| žádný řádek | → NOVY | – | `CERT_NEPOUZITELNY` |
| aktivní / klíč OK | → BEZ_ZMENY (háček → jednorázový pokus) | → NOVY, starý řádek neaktivní, klíč do vypršení [C8 A] | OK |
| aktivní / klíč chybí | → KLIC_OBNOVEN | → NOVY | `KLIC_CHYBI` → `PODPIS` |
| aktivní / klíč se shodným veř. klíčem nepodepisuje (OTA, `INVALID_KEY_BLOB`, poškozená položka) | řízená výměna → KLIC_OBNOVEN (op D3) | → NOVY | `PODPIS` |
| neaktivní / klíč smazán (vypršel) | → `Prosly` | – | – |
| neaktivní / klíč existuje | → ZNOVU_AKTIVOVAN | – | – |
| – / osiřelý klíč (pád mezi 5 a 6) | → NOVY (`Ulozeno(false)`) | zůstane (kap. 9) | – |
| `.p12` s cizím certifikátem ke klíči | `Odmitnut(ParNesouhlasi)`, nic nezapsáno | – | – |
| alias s jiným veř. klíčem | `Odmitnut(KlicNesouhlasi)` | – | – |

**Invarianty:**

- nejvýš jeden aktivní;
- řádek se nemaže ani nemění, kromě `aktivni`;
- klíč pod aliasem se nikdy nenahradí jiným párem;
- mazat se smí jen klíč neaktivního řádku podle [C8], nebo klíč zapsaný či vyměněný v tomtéž volání po neúspěšném ověření.

### 5.4 Labely (`Certifikat.sq`, bez DDL)

```sql
podleOtisku:       SELECT id, alias, aktivni FROM certifikat WHERE otisk_sha256 = :otisk;
aliasExistuje:     SELECT EXISTS (SELECT 1 FROM certifikat WHERE alias = :alias);
aktivniId:         SELECT id FROM certifikat WHERE aktivni = 1;
aktivniInfo:       SELECT id, eic, platny_od, platny_do, otisk_sha256, vydavatel FROM certifikat WHERE aktivni = 1;
eicAktivniho:      SELECT eic FROM certifikat WHERE aktivni = 1;
proslychNeaktivnich: SELECT alias FROM certifikat WHERE aktivni = 0 AND platny_do < :tedRef;
deaktivovat:       UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1;
aktivovat:         UPDATE certifikat SET aktivni = 1 WHERE id = :id AND aktivni = 0;
vlozenoId:         SELECT last_insert_rowid();
-- Trzba.sq
neodeslaneJinyEic: SELECT count(*) FROM trzba WHERE stav_eet IN ('CEKA', 'ODMITNUTA') AND eic_popl IS NOT :eic;
```

Plnění sloupců `certifikat`:

- `subjekt`/`vydavatel` = `zobrazeni()`;
- `eic` = CN, je-li EIČ;
- `vydavatel_aki` = hex;
- `root_otisk` = otisk rootu, je-li v řetězci a známý;
- `politika_oid` = OID politik leaf oddělené čárkou (≤ 200 zn.);
- `platny_od`/`platny_do`;
- `importovan` = `ted`.

### 5.5 Audit a logy

| Typ | `detail` (bez EIČ, aliasu, subjektu) |
|---|---|
| `CERTIFIKAT_IMPORT` | `id=<id>;otisk=<16 hex>;zdroj=ROOT\|SUBCA\|AKI\|ZNAK_TESTU;potvrzeno=<V,…>\|-` · `id=<id>;otisk=<16 hex>;opakovany=1;klic=OBNOVEN\|EXISTOVAL` |
| `CERTIFIKAT_AKTIVACE` | `id=<id>;predchozi=<id>\|-;zmena=NOVY\|ZNOVU` |

Zápis `udalost` jen v `konfigurace/SpravaCertifikatuImpl.kt` (Z17). Log: I `id`, `zmena`; W jen `simpleName`.

### 5.6 EIČ v konfiguraci (`25` kap. 17)

`VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT`: v `upravPokladnu` jen při změně `eic_popl`, v `zalozPokladnu` vždy, když existuje aktivní certifikát s jiným EIČ (čte se v téže transakci). Jen varování s potvrzením.

### 5.7 Háček pro frontu [C5 A] (op K1, op D5)

```kotlin
internal fun interface PoAktivaciCertifikatu { fun po(zmena: ZmenaCertifikatu) }   // PokladnaCore; výchozí no-op
```

- **Zapojení:** pro **každou** `zmena` (i `BEZ_ZMENY`, ke 3) `scope.launch { fronta.zpracuj(Spoustec.CERTIFIKAT) }`. Nic jiného: **žádné `uvolnitBlokaci`, žádný `ZASAH_BLOKACE`, žádné `RUCNE`.**
- **Proč ne `uvolnitBlokaci(PODPIS)` (op K1):**
  - řez `ZASAH_BLOKACE` je v `28` 5.1 globální: zrušil by i `CERTIFIKAT_ODMITNUT`, `EIC` a `SYSTEMOVA`;
  - `RUCNE` obchází backoff;
  - šlo by o zásah bez obsluhy;
  - kontrolorova varianta (uvolnit jen při aktivní `PODPIS`) má stejný globální řez.
- **Požadavek na PR 6 [28] (sémantika `CERTIFIKAT`, k rozhodnutí v `28` v4):**
  - `CERTIFIKAT` ignoruje globální backoff [F3];
  - je-li jedinou blokací `PODPIS` (nebo `CERTIFIKAT_ODMITNUT` při `NOVY`/`ZNOVU_AKTIVOVAN` – R17 „změna certifikátu“), provede **jeden okamžitý pokus jako N14 bez čekání 15 min**;
  - `PRIJATO` blokaci zruší odvozením (`r1` se změní), jiný výsledek nic nemění;
  - žádný audit zásahu.
- **[MERGE] (op D5):** háček zapojí ten z PR 4b a PR 6, který se do `main` mergne **druhý**. Podmínkou jeho merge je `HakAktivaceFrontaTest` se skutečnou `FrontaEet`: po importu se `zpracuj(CERTIFIKAT)` zavolá, při `PODPIS` proběhne právě jeden pokus a nevznikne `ZASAH_BLOKACE`. Do té doby release s PR 4b není možný: stejně platí „žádný release s PR 5 bez PR 6“.

---

## 6. `shared`

### 6.1 Adaptéry

- `SpravaKlicuPlatforma(uloziste) : SpravaKlicu` je delegace pod procesním zámkem (kap. 4.1.1).
- `UlozisteKlicu(uloziste::podepisovac)` (PR 6/7).

### 6.2 Diagnostika [C4 A] (jen `debug`, PG; op d8, bz D3)

- **Logika** v `DiagnostikaCertifikatuViewModel` (MVVM, testovatelné v `androidHostTest`). `DiagnostikaScreen` zůstává výjimkou z „texty jen v Compose resources“ (debug, natvrdo) [ODCHYLKA `13`, existující].
- **Funkce:**
  1. Načíst `.p12` (paměť): CN/EIČ, platnost, otisk16, CN vydavatele, OID, `ChybaDer` + offset. Verdikt N-4 **dvěma explicitními voláními** `vyhodnot(…, PLAYGROUND)` a `vyhodnot(…, PRODUKCE)`, ne přes `EetEnvironment.entries` (CI P3).
  2. Golden test (jako dnes).
  3. Uložit klíč do úložiště **jen při `Shoda` pro PLAYGROUND** (`uloz(overeny, …, "diag")`) + `overUlozeny`. Produkční `.p12` se v debug aplikaci nikdy neuloží (bz D3: debug Keychain s `get-task-allow`).
  4. Podepsat uloženým klíčem, i po restartu (`seznam` → `ulozenyCertifikat` → `podepisovac` → golden).
  5. `smazAliasSpiku()`.
- **S6 (produkční `.p12`)** podle C4 A mimo aplikaci: JVM test `ProdukcniCertifikatIT` (spouští se jen s `EET_PROD_P12` a heslem v souboru mimo repo, čte jen veřejné údaje, vypíše verdikt N-4, zdroj a OID). Příkaz do `11`.

---

## 7. Chybové stavy (souhrn)

| Kde | Stav | Výsledek | Co dál (UI fáze 4) |
|---|---|---|---|
| `P12Import` | `PRILIS_VELKY`, `HESLO_NEBO_SOUBOR`, `POSKOZENY`, `BEZ_KLICE`, `VICE_KLICU`, `BEZ_CERTIFIKATU`, `PLATFORMA` | před core | opravit soubor nebo heslo |
| parser | `ChybaDer` | `Odmitnut(Parser)` | jiný soubor; R1 (kap. 10) |
| leaf, N-4 | `KontrolaLeaf`, `JINE_PROSTREDI`, `ZNAK_TESTU`, `NEZNAMY_VYDAVATEL`, `ROZPOR_RETEZCE` | `Odmitnut(Prostredi)` | správný `.p12` |
| platnost | `Prosly`, `JesteNeplati` [C11] | odmítnuto | nový / později |
| varování | `OID_NEZNAME`, `EIC_JINY_NEZ_POKLADNA`, `EIC_FRONTA_JINY` [C12] | `VyzadujePotvrzeni` | potvrdit; u `EIC_FRONTA_JINY` text „neodeslané tržby budou podepsány certifikátem jiného EIČ; nejdřív je doslat“ |
| pár, klíč | `ParNesouhlasi`, `KlicNesouhlasi`, `KolizeAliasu` | odmítnuto | jiný soubor / podpora |
| klíč | `Nedostupne` | `KlicNedostupny` | odemknout, znovu |
| klíč | `Chyba` | `UlozeniSelhalo` | znovu, log |
| ověření | zkušební podpis | `OvereniPodpisuSelhalo`, nový klíč smazán | podpora |
| DB | zavřená, poškozená, nejistý commit | `Zavreno`, `DbNedostupna`, `Chyba` (klíč zůstává) | zopakovat |
| po commitu | úklid nebo háček | `Aktivovan` (log W) | nic |
| podpis (fronta) | `KLIC_CHYBI`, `KLIC_DOCASNE…`, `PODPIS` | blokace `PODPIS` / D-f | **znovu importovat `.p12`** → `KLIC_OBNOVEN`, nebo `BEZ_ZMENY` (Android 31/32 přechodná chyba); v obou případech `CERTIFIKAT` → jednorázový pokus |

---

## 8. Testy

### 8.1 `eet` `commonTest`

- **`DerCteniTest`:** 3 PG leaf (`FsVzory`) + 4 CA [C6]. Pole, přesné časy (z `openssl x509 -dates`), provázání SKI/AKI, politiky, otisky.
- **`DerPrisnostTest`:** kladný a záporný případ pro každé pravidlo kap. 2.2, mimo jiné:
  - `0x83`/`0x84` délky, `0x81` pro < 128, délka přes rodiče;
  - OID přetečení oblouku, 5 ATV v RDN, `max = 9 000` → `PRILIS_VELKY`;
  - neznámé kritické rozšíření → `Ok` s `kritickaNeznama`;
  - hloubka kvalifikátorů politik nevadí.
- **`DerFuzzTest`** (pevný seed; JVM 20 000, iOS a Android 2 000; mutace, oříznutí na každém offsetu): nehází, **nikdy `INTERNI`**, `Ok` jen s konzistentními poli.
- **`CasDerTest`.**
- **`KontrolaLeafTest`:** CA, KU bez `digitalSignature`, EC, RSA 1024/8192, neznámé kritické.
- **`KontrolaProstrediTest`:**
  - matice kap. 3.3 včetně: řetězce s leaf a duplicitami (ke 5); jen rootu; prázdných SKI/AKI (null ≠ null); kopie `ByteArray` (contentEquals); prefixu `10.1.1020`; OID jen na CA (nesmí se počítat); nové PG CA se znakem testu [C10];
  - `OverenyCertifikat` jen při `Shoda` a s aliasem podle cíle.
- **`ZnameCaTest`** [MERGE].
- **`AliasKliceTest`.**
- **`LimitDerObalkyTest`** (kap. 2.3) [MERGE].
- **`UlozisteKlicuKontrakt`** (abstraktní): efemérní klíče RSA a certifikáty z `DerStavitele` (bez `.p12` a klíčů v gitu). Kromě případů v1:
  - **`.p12` s cizím certifikátem → `ParNesouhlasi`, nic nezapsáno** (bz D1);
  - shodný veřejný klíč, ale nepodepisující položka → řízená výměna (simulace platformou: Android poškozený alias nejde, jen iOS fake `KeychainApi`/JVM);
  - po neúspěšném `overUlozeny` při `novy` se klíč smaže;
  - `existuje` bez metadat nebo bez klíče → `Ne`;
  - `smaz` po částečném stavu;
  - JVM nová instance klíč najde.

### 8.2 Platformní

- **`jvmTest`:**
  - `DerDiferencialniJvmTest`: proti `CertificateFactory`; my přijmeme a JDK odmítne = selhání; `INTERNI` = selhání;
  - `P12ImportJvmTest`;
  - `UlozisteKlicuJvmTest`;
  - `ProdukcniCertifikatIT` (S6, jen s `EET_PROD_P12`).
- **`iosSimulatorArm64Test`:**
  - `UlozisteKlicuIosTest`;
  - **zpětné čtení atributů klíče i metadat** (`Accessible`, `Synchronizable`, `Service`, `ApplicationLabel` = SHA-1 z DER) (bz D4);
  - dvě položky se stejným tagem → `vicePolozek` (bz D2);
  - oprava atributů u existující položky;
  - golden podpis přes `EET_P12_DIR`;
  - `kSecImportItemCertChain`.
  - Riziko −34018 v `.kexe` → fake `KeychainApi` + ruční test (R2), nikdy tiché přeskočení.
- **`androidDeviceTest`** (`:eet:connectedAndroidDeviceTest`): kontrakt, `KeyInfo.isUserAuthenticationRequired == false`, shoda modulu z `RSAKey` klíče. [MERGE] emulátor API 31 + moto g06.

### 8.3 `core`

`ImportCertifikatuTest`, `N13Test`, `ImportPoruchyTest`, `ImportKlonTest`, `JenOvereniImportTest`, `KonfiguraceEicTest`, `VypisyCertifikatuTest` jako v1. Navíc:

- **testy `core` používají `NactenyP12.testovaci` s opt-in a fake `SpravaKlicu`** (op D7); `OverenyCertifikat` vzniká skutečnou N-4 nad syntetickými vektory;
- PG do PRODUKCE: `uloz` se nezavolá;
- `ParNesouhlasi` → nic nezapsáno;
- **pořadí auditu a `UPDATE`** (op D1): `IMPORT` nese `id` vloženého řádku, `AKTIVACE` je před `aktivovat`;
- **selhání transakce (I/O, plné úložiště, `SQLITE_FULL`) → klíč nesmazán**, další import `Ulozeno(false)` → `NOVY` (op d5);
- `tedRef`: hodiny pozadu, `casFs` vpředu → `Prosly` podle `tedRef`; `JesteNeplati` [C11];
- `EIC_FRONTA_JINY` (počet, potvrzení) [C12];
- **mutex:** 2 instance `spravaCertifikatu(klice)` nad jednou DB a souběžné importy → serializované (op D6);
- úklid [C8 A]: neaktivní neprošlý zůstane, prošlý se smaže, s `OdlozeneDb` se nic nemaže;
- `HakAktivaceTest` (fake): `zmena` po commitu pro všechny 4 hodnoty;
- `HakAktivaceFrontaTest` se skutečnou frontou [MERGE druhého PR] (kap. 5.7).

### 8.4 Ručně (checklist `11`, výsledky `09`)

| Kde | Co | Kdy |
|---|---|---|
| Android moto g06, emulátor API 31 | diagnostika 1–5, restart, zamčená obrazovka + podpis, `securityLevel` | [MERGE] |
| iOS simulátor | diagnostika 1–4, restart → podpis uloženým klíčem, reinstalace → klíč zůstal | [MERGE] |
| **fyzický iPhone** | S2, S3, Keychain po restartu aplikace a telefonu; před 1. odemčením `KLIC_DOCASNE_NEDOSTUPNY`; zamčený po odemčení → podpis; **zda `SecKeyCopyExternalRepresentation` privátního klíče z Keychainu uspěje** (fakt k C7); použitý fallback zápisu | **podmínka releasu** (`09` S8) |
| JVM + produkční `.p12` | S6 `ProdukcniCertifikatIT` | fáze 6 / až bude certifikát |

### 8.5 `tools/eet-verify/gen_test_certs.py` [C6] (bz d10, op d11)

- Syntetické leaf a CA pro matici N-4: fiktivní EIČ (např. `CZ9900000001`), atribut `description` = `SYNTETICKY – jen test`, pevné SPKI a **fiktivní podpis** (N-4 podpisy neověřuje), issuer/AKI/OID podle matice.
- Pro kontraktní testy se klíče generují za běhu (kap. 8.1), skript privátní klíče nevypisuje ani neukládá.
- **Bez tvrzení o determinismu.** Výstup (base64 konstanty) se commituje a skript slouží k regeneraci a revizi.
- Konstanty veřejných CA v testech nesou URL zdroje (eet.gov.cz, Dokumenty ke stažení), datum stažení a SHA-256 shodný s `02` 2.1.

### 8.6 CI `tools/ci/kontrola-klice.sh` (+ `--samotest`)

1. Zakázané volby AKS (`setUnlockedDeviceRequired`, `setUserAuthenticationRequired`, `setIsStrongBoxBacked`, `setUserConfirmationRequired`) v `*/src/*Main`.
2. **Allowlist** (bz D4):
   - jediná povolená `kSecAttrAccessible…` je `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`;
   - `kSecAttrAccessGroup` nikde;
   - `kSecAttrSynchronizable` jen s `kCFBooleanFalse`;
   - každý `SecItemAdd` v `KlicoveUloziste.ios.kt` v souboru, kde je i `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` (heuristika; přesnost dává test zpětného čtení).
3. `SecKeyCopyExternalRepresentation` jen ve funkcích `verejnyKlic` a `zapisKlicPresData` (op D8); `toByteArray` v `zapisKlicPresData` zakázáno.
4. **Výpisy chyb** (bz d2, op d14): `.message`, `"$e"`, `${e}`, `e.toString()`, `localizedDescription`, `stackTraceToString` zakázané v `eet/src/*Main/**/{crypto,certifikat}/**`, `core/**/konfigurace/SpravaCertifikatu*.kt`, `shared/**/SpravaKlicuPlatforma.kt`, `shared/**/DiagnostikaScreen.kt`, `shared/**/DiagnostikaCertifikatuViewModel.kt`.
5. `P12Loader` mimo testy jen v diagnostice.
6. Literály `"eet-pg-"`/`"eet-prod-"` jen v `AliasKlice.kt`, `.sq` a testech.
7. `@OptIn(TestovaciApiEet::class)` a `NactenyP12.testovaci` jen v `src/*Test`.

---

## 9. Bezpečnost

| Hrozba | Aktivum | Opatření | Zbytek |
|---|---|---|---|
| záměna `.p12` mezi prostředími | A6 | N-4 + `OverenyCertifikat` jako jediný vstup `uloz`, D12, alias | **N-4 není hranice** – napodobený řetězec projde (`16` 5.10 bod 5); hranicí je DB, endpoint, D12 |
| `.p12` s cizím certifikátem ke klíči | A1, A2 | pár v paměti před zápisem, mazání při `novy` | – |
| zrádný DER | A1, A6 | struktura, limity, `INTERNI` místo pádu (K/N), fuzz, diferenciální test | – |
| přepis klíče | A1, A2 | jen týž pár (řízená výměna), nikdy jiný | – |
| únik hesla nebo `.p12` | A1, A5 | `PuvodChyby.z`, CharArray, CI 4, nikdy `SavedStateHandle` | String z UI; FileKit `asCopy` na iOS → kopii smazat (kap. 14) |
| PKCS#12 s obřím počtem iterací (CVE-2026-13586) | dostupnost | mimo hlavní vlákno, 64 KiB | přijato |
| export klíče na iOS | A1 | `ThisDeviceOnly`, bez skupiny a synchronizace, CI 2–3 | **[ODCHYLKA bz 6(c)], C7** |
| více položek v Keychainu pod tagem | A1, A2 | tag + `ApplicationLabel`, právě 1 | – |
| produkční klíč v debug Keychainu | A1 | diagnostika ukládá jen `Shoda(PLAYGROUND)` | – |
| klíč nedostupný se zamčeným telefonem | A2 | `AfterFirstUnlock`, bez autentizace | před 1. odemčením (D-f) |
| starý klíč v úložišti | A1 | úklid podle [C8] | podle C8: neaktivní do vypršení |
| osiřelé klíče (iOS po odinstalaci, smazaná DB `JEN_OVERENI`) | A1, A5 | úklid z DB; fáze 4: úklid mimo DB, „Odebrat certifikát“, `PRIVACY.md` | do fáze 4 |
| obnovená záloha s podvrženým DER | A6 | fáze 4: DER z obnovených řádků znovu parsovat + N-4 (kap. 14) | – |

---

## 10. Rizika, souběh, pořadí

### 10.1 Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | parser odmítne skutečný produkční certifikát | pravidla leaf mimo parser, CA bez kontroly rozšíření, S6 přes `ProdukcniCertifikatIT` před releasem |
| R2 | Keychain v `.kexe` (−34018) | fake `KeychainApi` + ruční test |
| R3 | `kSecValueRef` nefunguje | fallbacky 2 a 3 (kap. 4.3) |
| R4 | `kSecImportItemCertChain` bez SubCA | N-4 podle rootu (fallback AKI + vydavatel), zapsat do `09` |
| R5 | rotace CA | nová SubCA pod známým rootem projde; PG nová sada projde podle znaku testu [C10] |
| R6 | Android 31/32 → `PODPIS` | N14 nebo jednorázový pokus po importu |
| R7 | úklid během podpisu fronty | u [C8 A] se maže jen prošlý klíč, aktivní nikdy |
| R8 | OID produkce (O8) | varování; B-2 |
| R9 | háček zůstane no-op | [MERGE] druhého PR (kap. 5.7) |

### 10.2 Souběh

- **Beze změny:** `KtorEetOdesilac`, `EetPriprava`, `EetOdesilac`, `EetTransport`.
- **S PR 6 kolidují:**
  - `Certifikat.sq`: labely na konci;
  - `PokladnaCore.kt`: háček, `zamekCertifikatu`, `spravaCertifikatu`;
  - **Z17 v `kontrola-sql.pl`:** jeden regex na řádek → PR 4 přidá **samostatný záznam pravidla** pro `SpravaCertifikatuImpl.kt`, ne úpravu společného regexu (op d10).
- **Po merge obou** sjednotit `aktivniId`/`aktivniInfo`/`eicAktivniho` (PR 4) s `aktivni`/`aktivniAlias` (PR 6) – úkol druhého PR.
- `OtevreniParametry` se nemění.

### 10.3 Pořadí

- **PR 4a** (čistý `commonMain`) nezávisí na ničem a nepotřebuje výjimku z brány S1–S5 (bez zařízení).
- **PR 4b** nezávisí na schémovém PR ani na PR F10, s PR 6 se váže háčkem [MERGE druhého]. Musí být v `main` před PR 7. Potřebuje výjimku z brány S1–S5 (iPhone = podmínka releasu).
- Doporučeno: 4a kdykoli → schémový PR → F10 → PR 6 → 4b → PR 7. 4b smí i před PR 6; pak háček zapojí PR 6.

---

## 11. Commity a agenti

**PR 4a** `feat/eet-certifikat-der` (≈ 1 200 ř.):

1. `feat(eet): strukturální parser DER certifikátu (E7)`;
2. `feat(eet): kontrola leaf a prostředí podle vydavatele (N-4)` (+ vektory, skript, `LimitDerObalkyTest`).

**PR 4b** `feat/eet-certifikat` (≈ 1 800 ř.):

3. `feat(eet): import .p12 a úložiště klíčů Android/iOS (E9)`;
4. `feat(core): import a aktivace certifikátu (N13)`;
5. `feat(shared): adaptér klíčů a diagnostika certifikátu` + `ci: kontrola-klice.sh`.

**Agenti:**

- `koder` opus;
- `tester` opus;
- **`bezpecak` a `kontrolor-eet` povinně** u obou PR;
- `oponent`.

---

## 12. Otevřené otázky pro autora

| # | Otázka | Varianty (doporučená první) | Dopady |
|---|---|---|---|
| **C1** | Kde má ležet orchestrace importu certifikátu? | **A: `core` (`SpravaCertifikatu` + `SpravaKlicu` implementované `shared` nad `eet`; mutex v `PokladnaCore`, testovací `NactenyP12` s opt-in)** · B: `shared` (use case) · C: `eet` vše kromě DB | A: invarianty a testy na JVM; nové veřejné API `core` |
| **C2** | Jak trvale uložit klíč v iOS Keychain? | **A: `kSecClassKey` (tag + `applicationLabel`) + metadatová `kSecClassGenericPassword` (service podle prostředí, generic = instalace, data = DER)** · B: identita (certifikát + klíč) + metadata · C: klíč jako bajty v generic password, `SecKeyCreateWithData` při každém podpisu | A splní `service` i [K2 A]; B jako fallback 2; C bajty v haldě |
| **C3** | Neznámý vydavatel (bez znaku testu) při importu do produkční DB? | **A: odmítnout („aktualizujte aplikaci“)** · B: varování + potvrzení | A fail-closed; nová SubCA pod známým rootem projde |
| **C4** | Diagnostika a ověření S6 (produkční `.p12`)? | **A: diagnostika ukládá klíč jen při `Shoda(PLAYGROUND)` a podepisuje uloženým klíčem i po restartu; S6 přes JVM test `ProdukcniCertifikatIT` (`EET_PROD_P12`)** · B: jako A, ale S6 analýzou produkčního `.p12` v debug aplikaci (bez uložení) · C: jen parser a N-4 v paměti, perzistence až v onboardingu | A: produkční klíč nikdy v debug aplikaci; B: `.p12` s produkčním klíčem projde debug procesem; C: Keychain neověřen do fáze 4 |
| **C5** | Jak spustit frontu po aktivaci certifikátu? | **A: háček v PR 4b, zapojí ho druhý mergnutý z PR 4b/PR 6 (podmínka merge + test se skutečnou frontou); háček volá jen `zpracuj(CERTIFIKAT)`** · B: PR 4b až po PR 6 a volá frontu přímo | A: pořadí PR volné; požadavek na sémantiku `CERTIFIKAT` v `28` |
| **C6** | Testovací vektory v gitu? | **A: veřejné CA (DER, s URL a datem) + syntetické leaf ze skriptu (fiktivní EIČ, značka SYNTETICKY, bez klíčů)** · B: CA z `docs/zdroje` přes Gradle (v CI vynecháno) · C: jen syntetické | A: N-4 se skutečnými konstantami v CI |
| **C7** | iOS neumí zaručit neexportovatelnost softwarového RSA klíče (požadavek `28` bz 6(c), [F7]). Jak dál? | **A: přijmout jako [ODCHYLKA] s opatřeními (`ThisDeviceOnly`, bez synchronizace a skupiny, jediná exportní cesta v kódu hlídaná CI, fakt ověřit na iPhonu); znovu posoudit před pilotem** · B: obalit klíč klíčem ze Secure Enclave (ECIES) – při podpisu se stejně rozbalí do procesu, zisk malý, složitost velká · C: iOS ostrý provoz až po náhradním řešení (žádné dnes neexistuje) | A: zapsat do `16` kap. 11 a `28` 2.2; B: + ~300 ř., nová rizika; C: blokuje iOS |
| **C8** | Kdy mazat klíč předchozího (neaktivního) certifikátu? (`16` 5.10 krok 7 „hned“ × `02` 3.6 bod 7 „ponechat do vypršení“; odložené DB, O14) | **A: ponechat do vypršení, smazat neaktivní s `platny_do < tedRef`; nemazat nic, dokud existují nevyřešené odložené DB** · B: ponechat jen jeden předchozí (starší mazat) · C: mazat až po prvním `PRIJATO` s novým certifikátem (úklid spustí fronta PR 6) · D: hned po aktivaci (`16`) | A: návrat k předchozímu bez `.p12` možný (UI fáze 4), v úložišti víc klíčů téhož poplatníka; B: omezený počet; C: závislost na PR 6; D: po odmítnutí nového kódem 4 bez `.p12` starého nelze zpět |
| **C9** | Rozdělit PR 4? | **A: PR 4a (parser, N-4, `ZnameCa`, limit – čistý `commonMain`) a PR 4b (klíče, import v `core`, diagnostika, CI)** · B: jeden PR (~3 000 ř.) · C: tři PR (4a; 4b klíče v `eet`; 4c import v `core` + `shared`) | A: menší review, 4a bez výjimky z brány; C: víc režie |
| **C10** | PG DB a certifikát od **neznámé** PG CA se znakem testu (OID 10.2/10.4 nebo CN vydavatele „playground“)? | **A: přijmout (= `16` 5.10 bod 3), info `VYDAVATEL_PG_NEZNAMY`** · B: jen známé PG CA [ODCHYLKA `16`] | A: nová PG sada (dnešní testovací `.p12` končí 14. 5. 2027) bez aktualizace; B: přísnější, vyžaduje aktualizaci |
| **C11** | Certifikát, který ještě neplatí (`platny_od > tedRef + 600`)? | **A: odmítnout („importujte po …“)** · B: varování + potvrzení (v1) · C: uložit neaktivní a aktivovat automaticky od `platny_od` | A: nehrozí, že nahradí platný a FS vrací 4; C: nový stav a časovač |
| **C12** | Import certifikátu jiného EIČ, když fronta obsahuje neodeslané tržby se starým EIČ? | **A: varování `EIC_FRONTA_JINY` s potvrzením a počtem tržeb** · B: odmítnout, dokud nejsou doslané nebo vyřešené · C: bez varování (jen `EIC_JINY_NEZ_POKLADNA`) | A: FS jinou osobu zachytí jen varováním 1 (výjimka PP s. 6 jen pro změnu EIČ téhož poplatníka); B: může zablokovat legitimní změnu |

**Zdůvodnění doporučených:** C1–C6 jako v1 (recenzenti souhlasí s podmínkami, které v2 plní).

- **C7 A:** technicky lepší řešení na iOS neexistuje a ohrožuje to jen kód v našem procesu.
- **C8 A:** soulad se zdrojem `02` a možnost návratu; počet klíčů omezuje platnost 366 dní.
- **C9 A:** 4a je čistý kód bez zařízení.
- **C10 A:** soulad s `16` a riziko je jen v PG.
- **C11 A:** nejjednodušší a fail-safe.
- **C12 A:** nezablokuje legitimní změnu EIČ, ale obsluha ví, co podepíše.

**Bez otázky [D]:**

- RSA 2048–4096;
- limit 64 KiB;
- `HESLO_NEBO_SOUBOR`;
- Android 31/32 → `PODPIS`;
- `BRZY_KONCI` 21 dní;
- držení `NactenyP12` při dialogu;
- procesní zámek klíčů;
- `ParNesouhlasi`;
- řízená výměna téhož páru.

---

## 13. Dopady na dokumenty (pro dokumentaristu, po schválení; teď neměnit)

### 13.1 Odchylky

| # | Od | Odchylka | Kap. |
|---|---|---|---|
| O-1 | `16` 5.10 krok 8 | audit uvnitř transakce, před `UPDATE aktivni` | 5.2 |
| O-2 | `16` 5.10 krok 7, `02` 3.6 bod 7 | mazání klíče předchozího certifikátu podle [C8] | 5.2 |
| O-3 | `16` 5.10 bod 1 | fallback AKI + vydavatel bez SubCA v `.p12` | 3.2 |
| O-4 | `27` 2.4 | cíl N-4 = prostředí DB, ne `overene.prostredi` | 3.2 |
| O-5 | `28` 2.2 bz 6(b) | `kSecAttrService` jen na metadatové položce, klíč oddělen tagem | 4.3 |
| O-6 | `28` 2.2 bz 6(c) [F7] | iOS neexportovatelnost nesplněna [C7] | 4.3 |
| O-7 | `13` (texty, MVVM) | `DiagnostikaScreen` texty natvrdo (debug), logika ve ViewModelu | 6.2 |
| O-8 | `16` 5.10 bod 3 | jen při C10 B (při A žádná) | 3.2 |

### 13.2 Soubory

| Soubor | Změna |
|---|---|
| `docs/00` | řádek `31` |
| `docs/12` fáze 3 | PR 4 → 4a/4b [C9], výjimka z brány jen 4b; **[MERGE] háček zapojí druhý z PR 4b/PR 6**; fáze 4: UI importu, „Odebrat certifikát“, „Vrátit předchozí“ [C8], úklid mimo DB; fáze 5: iPhone (export klíče, fallback, S8) |
| `docs/16` | kap. 0: PR 4; kap. 3.4: `SpravaKlicu`; kap. 4.3: plnění sloupců; **kap. 5.10: O-1, O-2, O-3, rozhodovací tabulka `31` 3.3, iOS Keychain, pár v paměti, řízená výměna**; kap. 9: → `31` kap. 8; kap. 10: E7, E9 HOTOVO; **kap. 11: „N-4 není bezpečnostní hranice“, O-6 (export na iOS), osiřelé klíče** |
| `docs/28` | kap. 2.2 (b), (c): O-5, O-6; **kap. 7.3 + 5.1/5.2: sémantika `CERTIFIKAT` = jednorázový pokus bez `ZASAH_BLOKACE` (`31` 5.7)**; F7: smlouva `podepisovac` (modul + exponent) |
| `docs/27` | kap. 2.4: O-4 (vazba přes `PovolenaDb`) |
| `docs/24` | kap. 2.2, 14: `kSecAttrGeneric` na metadatové položce; `existuje` = metadata + klíč; `aktualizujInstalaci` (PR 7) |
| `docs/02` | kap. 2.5 chyby hesla; kap. 3.6 bod 7 ↔ [C8]; kap. 4.2: `containsAlias`, pár v paměti, API 31–32; nová kap. 4.2a iOS; kap. 2.1: `ZnameCa`, `subjektSha256`, pozn. OpenSSL `-ext` (ke 10) |
| `docs/17` | kap. 3: klíč jen týž pár, podpis kontroluje modul a exponent; kap. 6: pořadí znaků prostředí, PG podle znaku testu [C10], produkce neznámý vydavatel odmítnut [C3] |
| `docs/09` | S2/S3/S8 přes diagnostiku 3–4; **S6 přes `ProdukcniCertifikatIT`**; kap. 7a vyřešeno |
| `docs/08` | Omezení iOS bod 3: export softwarového klíče (O-6) |
| `docs/11` | `:eet:connectedAndroidDeviceTest`, `kontrola-klice.sh`, `gen_test_certs.py`, `ProdukcniCertifikatIT` (`EET_PROD_P12`), checklist 8.4 |
| `docs/30` | `eet` device testy, Keychain v `.kexe` |
| `docs/25` kap. 17 | odškrtnout po merge |
| `docs/20` kap. 3.3 | `KLIC_CHYBI` i při neshodě modulu nebo exponentu |
| `docs/13` | O-7 (výjimka diagnostiky) |
| `PRIVACY.md` | iOS: klíč a metadata v Keychainu přežijí odinstalaci aplikace, odebrání přes „Odebrat certifikát“ (fáze 4; bz d8) |

---

## 14. Požadavky na další PR

| PR | Požadavek |
|---|---|
| schémový PR (F8) nebo před zmrazením v1 | trigger `certifikat_aktivace_audit`: `aktivni 0 → 1` jen když posledním záznamem `udalost` je `CERTIFIKAT_AKTIVACE` s `detail` začínajícím `id=<new.id>;` (pořadí `31` 5.2 to umožní); trigger formátu detailu auditu certifikátu |
| PR 6 | sémantika `Spoustec.CERTIFIKAT` podle `31` 5.7 (jednorázový pokus, žádný zásah, žádný řez); `UlozisteKlicu` = `KlicoveUloziste::podepisovac`; je-li PR 4b v `main` dřív: zapojit háček + `HakAktivaceFrontaTest` [MERGE] |
| PR 7 | DI: `SpravaKlicuPlatforma`, `spravaCertifikatu`, `UlozisteKlicu`; `existujeAlias` = `KlicoveUloziste.existuje(prostředí z prefixu, alias, instalace)`; po `novaInstalace` volat `aktualizujInstalaci` (iOS); `ZarizeniTrezorKontrakt` s položkami kap. 4.3 |
| fáze 4 | UI importu (`ImportVysledek`, texty kap. 7, `NactenyP12` jen ve ViewModelu, nikdy `SavedStateHandle`/`rememberSaveable`); FileKit na iOS (`asCopy`) – dočasnou kopii `.p12` po importu smazat (bz d9); **úklid osiřelých klíčů pod společným procesním zámkem s importem a diagnostikou, nikdy aliasy z `zapsaneVTomtoBehu()`, jen se zdravou DB a bez odložených DB** (bz D6); „Odebrat certifikát“ (klíč + metadata; `PRIVACY.md`); „Vrátit předchozí certifikát“ při [C8 A]; **obnova zálohy: DER z obnovených řádků `certifikat` znovu parsovat + N-4 proti prostředí cílové DB** (bz d11) |
| fáze 5 | obnova přes API CA EET → `importuj`; `OvereniPodpisuRsa` pro odpověď FS; fyzický iPhone (S8, C7 fakt) |
