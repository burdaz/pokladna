# 31 – Návrh: certifikát a klíč (PR 4 `feat/eet-certifikat`)

**Stav: v1 – návrh architekta, 14. 12. 2026. Čeká na review (`oponent`, `bezpecak`, `kontrolor-eet`) a rozhodnutí autora C1–C6 (kap. 12).**

**Vazby:**

- `16` v3.8: kap. 3.2 (`core.konfigurace`), 3.4, 4.3 (`certifikat`, D12), 5.3 (blokace), 5.10 (postup importu, N-4, N13), 9 (řádek „Certifikát (PR 4)“), 10 (E7, E9), 11, 13 (O8).
- `28` v3 (návrh PR 6, lokální větev `feat/core-fronta`): kap. 2.2 **[F7]** `UlozisteKlicu`, požadavky (a)–(c) (bz 6), kap. 7.3 **[F3]** `Spoustec.CERTIFIKAT`, kap. 9, kap. 16 (pořadí PR). **Závazné.**
- `27` kap. 2.4 (`OvereneProstredi`, `PovolenaDb`, požadavek na PR 4); `25` kap. 0.3, 5.6, 17 (limit DER, EIČ v konfiguraci); `24` kap. 2.2, 14 (`existujeAlias`, [K2 A]); `20` kap. 2, 3.3 (`EetPodpisException`, D-f); `26` D2, D9.
- `02` kap. 2.1–2.5, 4.2, 4.3; `03` kap. 4.2; `09` kap. 1 (S1, S2, S6, S8), 7, 7a; `17` kap. 3, 6.

**Výchozí kód:** `main` `61bf5ab`. Kde se kód liší od `16`, platí kód (kap. 0.5).

Jen návrh: signatury, pseudokód, SQL, tabulky a testy, žádný produkční kód. Ostatní dokumenty se nemění, navržené změny jsou v kap. 13.

**Značení:** **[R]** rozhodnuto jinde · **[D]** drobnost, zvolena doporučená varianta · **[C n]** rozhodne autor (kap. 12) · **[MERGE]** podmínka merge · **[ODCHYLKA]** odchylka od schváleného dokumentu s důvodem · **[28]** smlouva s PR 6.

---

## 0. Shrnutí, rozsah, hranice

### 0.1 Shrnutí

- **E7 – parser DER v `eet/commonMain`** (čistý Kotlin, bez JVM API): striktní DER, nikdy nehází, typovaná chyba s offsetem. Vrací platnost (epoch s), subjekt a vydavatele (DER i text), CN/EIČ, SKI, AKI, politiky, KU, BC, SPKI a otisk SHA-256 (`Sha256`). Leaf má limit odvozený z 12 000 B obálky (kap. 2.3), certifikáty CA 8 192 B. Opraví i „platnost do: ?“ na iOS.
- **N-4 – kontrola prostředí** je čistá funkce v `eet`. Pořadí zdrojů: otisk rootu → otisk SubCA → AKI leaf. Rootu a SubCA se věří jen při správném provázání (subject/issuer + SKI/AKI). OID je jen doplňkový znak. Cílem je prostředí DB, které vzniklo z `PovolenaDb` (`27`). Konstanty známých CA jsou z `02` kap. 2.1. **Produkční CA jsou známé** (root 09/2026, SubCA 10/2026), neověřené je jen OID produkčního leaf (O8).
- **E9 – klíč:** alias `eet-{pg|prod}-{otisk16}` počítá `eet`. Klíč se **nikdy nepřepisuje**: když alias existuje se shodným veřejným klíčem, použije se, s jiným klíčem se import odmítne.
  - **Android:** AndroidKeyStore bez autentizace, bez `setUnlockedDeviceRequired` a bez StrongBoxu.
  - **iOS:** trvalé uložení do Keychain s `AfterFirstUnlockThisDeviceOnly` [C2]: privátní klíč jako `kSecClassKey` (tag podle aliasu) + metadatová položka `kSecClassGenericPassword` (`service` podle prostředí, `account` = alias, `generic` = instalace, data = DER).
  - **Nález:** `kSecAttrService` ani `kSecAttrGeneric` pro `kSecClassKey` neexistují, proto ty dvě položky (kap. 0.5 bod 1).
- **Podepisovač podle [F7]:** `KlicoveUloziste.podepisovac(prostredi, alias, certifikatDer)` v `eet` má přesně signaturu `UlozisteKlicu`. Nedělá I/O při vytvoření a nic nekešuje. V každém `sign()` ověří, že veřejný klíč pod aliasem = SPKI z DER, jinak `KLIC_CHYBI` (bz 6a).
- **Orchestrace importu v `core`** [C1]: `SpravaCertifikatu.importuj(p12, potvrzena)` provede kroky 1–8 z `16` 5.10. Platformní operace jdou přes nové rozhraní `core.platform.SpravaKlicu`, které implementuje `shared` adaptérem nad `eet`. Kontroly proběhnou **před** zápisem klíče, aktivace v jedné transakci s auditem, úklid starého aliasu po commitu.
- **Fronta:** po commitu se zavolá háček `PoAktivaciCertifikatu` (v PR 4 no-op). PR 6 ho napojí na `zpracuj(CERTIFIKAT)` [F3], PR 4 tak na PR 6 nečeká [C5].
- **Bez DDL:** jen labely v `Certifikat.sq`, `1.db` se nemění. Pojistku aktivace triggerem navrhuji schémovému PR (kap. 14).
- **Další body:** `e.message` → `PuvodChyby.z` (bod 5 zadání); `upravPokladnu`/`zalozPokladnu` varují při neshodě EIČ s aktivním certifikátem; limit DER testem přes `EetPriprava` (bez změny `EetPriprava`).
- **`KtorEetOdesilac`, `EetPriprava` ani `EetOdesilac` se nemění.**

### 0.2 Rozsah

- **`eet`:**
  - `certifikat/`: `DerCteni` (parser), `X509Udaje`, `JmenoX500`, `CasDer`, `ZnameCa`, `KontrolaProstrediCertifikatu`, `AliasKlice`, `MAX_DER_CERTIFIKATU_B`;
  - `crypto/`: `P12Import` (expect/actual, místo logiky v `P12Loader`), `NactenyP12`, `KlicoveUloziste` (expect/actual: Android, iOS, JVM v paměti), `OvereniPodpisuRsa` (expect/actual); `P12Loader` zůstává jako tenký obal pro testy a diagnostiku (kap. 4.6);
  - `androidDeviceTest` v `eet/build.gradle.kts` (jako v `core`).
- **`core`:**
  - `konfigurace/SpravaCertifikatu` (import, info o aktivním certifikátu);
  - `platform/SpravaKlicu`;
  - labely `Certifikat.sq`; `VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT`;
  - háček `PoAktivaciCertifikatu`; audit `CERTIFIKAT_IMPORT`/`CERTIFIKAT_AKTIVACE` (typy už existují);
  - CI Z17 (nový soubor se zápisem `udalost`).
- **`shared`:** adaptér `SpravaKlicuPlatforma`, úprava `DiagnostikaScreen` [C4].
- **CI:** `tools/ci/kontrola-klice.sh` (+ `--samotest`), kap. 8.6.
- **Nástroje:** `tools/eet-verify/gen_test_certs.py` (syntetické certifikáty pro testy, [C6]).

### 0.3 Mimo rozsah

| Co | Kam |
|---|---|
| `UlozisteKlicu` (rozhraní), `ParametryEet`, `Spoustec.CERTIFIKAT`, zapojení háčku | PR 6 + schémový PR [F3, F7, F8] |
| skutečný `ZarizeniTrezor.existujeAlias` nad iOS metadaty, `aktualizujInstalaci` po nové instalaci, DI `PokladnaCore`, sonda dostupnosti | PR 7 |
| UI importu v onboardingu a nastavení (výběr souboru, heslo, potvrzení varování, texty) | fáze 4 |
| úklid osiřelých klíčů mimo DB (po přeinstalaci na iOS, po smazání DB `JEN_OVERENI`) | fáze 4 (kap. 9) |
| obnova certifikátu přes API CA EET, upozornění na expiraci v UI | fáze 5 (`26` D9) |
| ověření podpisu odpovědi FS (B-2) | fáze 5 |
| kryptografické ověření podpisů řetězce `.p12` | nebude (`16` 5.10 bod 5) |

### 0.4 Hranice PR

| | PR 4 | schémový PR | PR 6 | PR 7 | fáze 4 |
|---|---|---|---|---|---|
| parser, N-4, alias | ✔ | | | | |
| klíč: uložení, podpis, mazání (platformy) | ✔ | | | | |
| `UlozisteKlicu` (core rozhraní) | implementace v `eet` se stejnou signaturou | | rozhraní + fake | DI adaptér | |
| import do DB, aktivace, audit | ✔ | (volitelně trigger aktivace, kap. 14) | | | UI |
| `zpracuj(CERTIFIKAT)` | háček no-op | `CERTIFIKAT` ve výčtu | zapojí háček | | |
| `existujeAlias` s instalací (iOS) | rozložení položek + `existuje(…)` v `eet` | | | skutečný trezor | |

### 0.5 Nálezy: kód × dokumenty

1. **[`28` 2.2 (b), `24` 2.2]** `kSecAttrService` a `kSecAttrGeneric` jsou atributy jen `kSecClassGenericPassword`. Položka `kSecClassKey` je nemá. Požadavek „iOS `kSecAttrService` podle prostředí“ a [K2 A] „`instalace` v `kSecAttrGeneric` položky certifikátu“ proto plní **metadatová položka** (kap. 4.3). Klíč je oddělený tagem s prefixem prostředí. → úprava textu `28` 2.2 (b) a `24` 2.2 (kap. 13).
2. **[`P12Loader.android.kt:22, 43`]** Pevný alias `eet-pokladni-certifikat` a `setEntry` bez `containsAlias`: každý import přepíše klíč. → E9. Starý alias ze spiku zůstal na testovacích zařízeních → smaže ho diagnostika (kap. 6.2).
3. **[`P12Loader.android.kt:32`]** `e.message` v textu výjimky. Android hlásí např. „PKCS12 key store mac invalid“, na jiných platformách může nést cestu. → `PuvodChyby.z(e)`, typovaná chyba bez textu (kap. 4.5).
4. **[`P12Loader.ios.kt:50, 100`]** Klíč drží jen v paměti, `notAfter = null`, komentář `WhenUnlocked…`. `SecCertificateCopyNotValidAfterDate` existuje na iOS až od 18 (minimum je 16) → parser v `commonMain` (E7).
5. **[`P12Loader.*:36`, `.ios.kt:79`]** Bere první klíč a první identitu bez kontroly počtu. → víc než jeden klíč = odmítnutí (`VICE_KLICU`).
6. **[`Certifikat.sq:10`]** `CHECK length(der) BETWEEN 300 AND 8192`. Leaf o velikosti 8 192 B by ale obálku přetáhl přes 12 000 B (`25` nález 15). → import vynutí přísnější `MAX_DER_CERTIFIKATU_B`, CHECK zůstává jako pojistka.
7. **[`28` 3.4]** PR 6 přidává label `Certifikat.aktivni`. → PR 4 tento název **nepoužije** (vlastní labely kap. 5.4), aby se PR nesrazily.
8. **[`EetSigner.kt:48`]** `eicFromSubject` hledá EIČ regexem v textu subjektu. → EIČ z CN parseru (`matchEntire`), funkce zůstane jen pro `LoadedCertificate`.
9. **[`16` 3.4]** `CertifikatProvider`/`StavKlice` jsou podle [F7] nahrazené. PR 4 je nezavádí.
10. **[`PodpisChyby.ios.kt:9`]** „Chráněná data nedostupná – sondu dodá PR 4/7“. S `AfterFirstUnlockThisDeviceOnly` stačí OSStatus −25308 (`KlasifikacePodpisu.ios`). Sonda zůstává pro DB v PR 7, v PR 4 je `null` [D].

---

## 1. Varianty (přehled; otázky kap. 12)

| # | Téma | Doporučeno | Alternativy |
|---|---|---|---|
| C1 | Kde leží orchestrace importu | **`core` (`SpravaCertifikatu` + `core.platform.SpravaKlicu`), testy na JVM s fake** | `shared` (use case): logika mimo JVM testy, invarianty rozdělené; `eet` dělá vše kromě DB: `eet` by musel znát stav DB (N13, aktivní) |
| C2 | Rozložení v iOS Keychain | **`kSecClassKey` (tag = alias) + metadatová `kSecClassGenericPassword`** | identita (`kSecClassIdentity` = certifikát + klíč), metadata stejně zvlášť; klíč jako bajty v generic password (`SecKeyCreateWithData` při každém podpisu, bajty klíče v haldě Kotlinu) |
| C3 | Neznámý vydavatel v produkční DB | **odmítnout** („aktualizujte aplikaci“) | varování + potvrzení |
| C4 | Diagnostika | **rozšířit: N-4 pro obě prostředí, uložení klíče (PG), podpis uloženým klíčem i po restartu** | jen parser a N-4 v paměti, perzistence až s onboardingem |
| C5 | Napojení na frontu | **háček no-op v PR 4, zapojí PR 6** | PR 4 až po PR 6 s přímým voláním |
| C6 | Testovací vektory | **veřejné CA (DER) + syntetické leaf ze skriptu jako konstanty v testech** | CA z `docs/zdroje` přes Gradle (v CI vynecháno); jen syntetické |

---

## 2. Parser DER (E7, `eet/commonMain`, balíček `cz.ok3nko.eet.certifikat`)

### 2.1 API

```kotlin
object DerCteni {
    /** Nikdy nehází (kromě OOM); čistá, deterministická; [max] ≤ MAX_DER_CA_B. */
    fun certifikat(der: ByteArray, max: Int): VysledekDer
}
sealed interface VysledekDer {
    class Ok(val udaje: X509Udaje) : VysledekDer
    data class Chyba(val duvod: ChybaDer, val offset: Int) : VysledekDer   // offset jen pro diagnostiku
}
enum class ChybaDer {
    PRAZDNY, PRILIS_VELKY, ORIZNUTY, NADBYTECNA_DATA, NENI_DER,      // NENI_DER = BER, neminimální délka/INTEGER, indefinitní délka, BOOLEAN ≠ FF
    NEOCEKAVANY_TAG, HLOUBKA, LIMIT_POCTU, VERZE, OID, CAS, RETEZEC,   // RETEZEC = neplatné UTF-8 / nepovolený typ řetězce v CN
    ROZSIRENI_DUPLICITNI, ROZSIRENI_KRITICKE_NEZNAME, ALGORITMUS_NESHODA, KLIC_NENI_RSA, KLIC_VELIKOST,
}

class X509Udaje internal constructor(                    // toString bez subjektu (EIČ / RČ!)
    val der: ByteArray,                                   // kopie
    val otiskSha256: String,                              // 64 hex malými
    val serioveCislo: String,                             // hex
    val vydavatel: JmenoX500, val subjekt: JmenoX500,
    val platnyOd: Long, val platnyDo: Long,               // epoch s UTC
    val spki: ByteArray,                                  // SubjectPublicKeyInfo (DER) – Android porovnání
    val rsaVerejnyKlic: ByteArray,                        // PKCS#1 RSAPublicKey (obsah BIT STRING) – iOS porovnání
    val rsaBitu: Int,
    val algoritmusPodpisu: String,                        // OID, jen informace
    val ski: ByteArray?, val aki: ByteArray?,             // AKI = jen keyIdentifier [0]
    val politiky: List<String>,                           // OID, bez qualifierů
    val keyUsage: Set<KeyUsage>?,                         // null = rozšíření chybí
    val jeCa: Boolean?,                                   // basicConstraints; null = chybí
) { val eic: String?   /* CN, jen když matchEntire CZ[0-9]{8,10} */ ; val jeSelfSigned: Boolean   /* subjekt.der == vydavatel.der */ }

class JmenoX500 internal constructor(val der: ByteArray, val atributy: List<Atribut>) {
    val cn: String?                                       // právě jeden CN, jinak null
    fun zobrazeni(): String                               // RFC 4514, jen CN, O, C, organizationIdentifier, description; řídicí znaky → \xx; ≤ 256 zn.
}
object CasDer { fun utc(rok: Int, mesic: Int, den: Int, h: Int, m: Int, s: Int): Long? }   // civil → epoch; null mimo rozsah
```

### 2.2 Pravidla přísnosti (DER, RFC 5280)

- **Délky:** jen definitní. Krátký tvar < 128, dlouhý tvar bez úvodních nul a jen pro ≥ 128, nejvýš 4 bajty délky. Délka nesmí přesáhnout rodiče ani vstup.
- **Tagy:** jen nízký tvar (číslo < 31). Konstruovaný a primitivní tvar podle typu. Neznámý tag v pevné struktuře znamená `NEOCEKAVANY_TAG`.
- **INTEGER** minimální a neprázdný. Sériové číslo 1–21 B. Modul RSA kladný, exponent kladný a ≤ 8 B.
- **BOOLEAN** jen `0xFF` (TRUE). Explicitní `critical FALSE` (DEFAULT) = `NENI_DER`.
- **BIT STRING:** u klíče a podpisu nevyužité bity = 0. U KU nevyužité bity nulové a bez koncových nulových bitů (DER named bit list).
- **OID** minimální base-128 (žádný úvodní `0x80`), ≤ 64 B, oblouk ≤ 2⁶³−1.
- **Čas:** UTCTime `YYMMDDHHMMSSZ` (13 zn., YY ≥ 50 → 19YY), GeneralizedTime `YYYYMMDDHHMMSSZ` (15 zn., bez zlomků). Kontrola rozsahu dne v měsíci a přestupného roku. `platnyDo > platnyOd`.
- **Struktura:**
  - `Certificate` = 3 prvky a žádná data za koncem.
  - Verze musí být v3, protože obsahuje rozšíření.
  - `tbs.signature` == vnější `signatureAlgorithm` (bajtově).
  - `issuerUniqueID`/`subjectUniqueID` se přeskočí.
  - Rozšíření: duplicitní OID se odmítne. Neznámé kritické se odmítne (RFC 5280 4.2), neznámé nekritické se ignoruje. Známá rozšíření: SKI, AKI, KU, BC, certificatePolicies, EKU.
- **Řetězce:** CN jen `UTF8String`/`PrintableString`. Ostatní atributy `UTF8String`/`PrintableString`/`IA5String`, jiné typy jako `#hex`. UTF-8 striktně (`decodeToString(throwOnInvalidSequence = true)`).
- **Klíč:** `rsaEncryption` (1.2.840.113549.1.1.1), parametry NULL, 2048–4096 bitů [D]. EC a jiné → `KLIC_NENI_RSA`.
- **Limity:** hloubka ≤ 10; rozšíření ≤ 32; politik ≤ 16; RDN ≤ 32; hodnota atributu ≤ 256 B.
- **Nekontroluje se:** podpis certifikátu ani řetězce (`16` 5.10 bod 5), CRL a čas vůči hodinám (to je logika importu).

### 2.3 Limity velikosti

| Konstanta | Hodnota | Účel |
|---|---|---|
| `MAX_P12_B` | 65 536 | vstup `.p12` před předáním platformě [D] |
| `MAX_DER_CA_B` | 8 192 | každý certifikát řetězce (= CHECK `certifikat.der`) |
| `MAX_DER_CERTIFIKATU_B` | literál (odhad ~6 000; skutečné leaf ~1,3–1,6 kB) | leaf: obálka s Daty 512 B a podpisem RSA 4096 (512 B) ≤ 12 000 B |

- Literál určí koder ze šablony `EetXml`. Test `LimitDerObalkyTest` (commonTest, kap. 8.1) ho svazuje s `LIMIT_ZPRAVY_B`:
  - **(1)** `EetPriprava.priprav(PLAYGROUND, fakeSigner(der = MAX B, podpis = 512 B), hlavicka, Data 512 B)` → `Priprava.Ok`, `velikostB ≤ 12 000`;
  - **(2)** s DER `MAX + 1 024` B obálka 12 000 B přesáhne (`VELIKOST`), tedy limit není zbytečně přísný o víc než 1 kB.
- Data 512 B = nejdelší platná Data (všechny atributy na maximu podle `01` kap. 3) doplněná na 512 B. Pokud `kontrolaDat` tak dlouhá Data odmítne, test použije nejdelší platná a velikost zdokumentuje.
- `LIMIT_ZPRAVY_B` je `internal` ve stejném modulu, `EetPriprava` se nemění.

### 2.4 Výpis a soukromí

- `X509Udaje.toString()` a `JmenoX500.toString()` neobsahují subjekt ani EIČ (CN může být RČ fyzické osoby).
- Do DB se `subjekt`/`vydavatel` ukládají přes `zobrazeni()`. DB EIČ obsahuje stejně.
- Do logu jen `ChybaDer` + offset.

---

## 3. Kontrola prostředí (N-4, `eet/commonMain`)

### 3.1 Známé CA

```kotlin
class ZnamaCa(val prostredi: EetEnvironment, val role: Role /* ROOT | SUB */, val otiskSha256: String, val ski: String, val cn: String)
class ZnameCa(val ca: List<ZnamaCa>) { companion object { val VYCHOZI: ZnameCa /* 4 položky z 02 kap. 2.1 */ } }
```

| Prostředí | Role | CN | Otisk SHA-256 (DER) | SKI |
|---|---|---|---|---|
| PRODUKCE | ROOT | EETv2 NCA Root CA RSA 09/2026 | `639554D8…11197A2F` | `4FC507C8…7FDB92BA` |
| PRODUKCE | SUB | EETv2 NCA SubCA RSA 10/2026 | `9F54D1FE…BC884AE0` | `4AFECCD2…E9156B64` |
| PLAYGROUND | ROOT | playground EETv2 NCA RootCA RSA 05/2026 | `61C1E3C7…7C604619` | `27626C8F…0B46E541` |
| PLAYGROUND | SUB | playground EETv2 NCA SubCA RSA 05/2026 | `464FFC1F…D60627CA` | `9EC23A59…48495177` |

- Plné hodnoty jsou v `02` kap. 2.1 (ověřeno dvakrát 12. 12. 2026).
- `ZnameCaTest` je přepočítá parserem z veřejných DER [C6] a porovná s konstantami [MERGE].
- Konstanty se píší ručně z `02`, ne ze souborů `docs/zdroje`.

### 3.2 Algoritmus (čistá funkce)

```kotlin
object KontrolaProstrediCertifikatu {
    fun vyhodnot(leaf: X509Udaje, ostatni: List<X509Udaje>, cil: EetEnvironment, zname: ZnameCa = ZnameCa.VYCHOZI): VerdiktProstredi
}
sealed interface VerdiktProstredi {
    data class Shoda(val prostredi: EetEnvironment, val zdroj: ZdrojUrceni /* ROOT|SUBCA|AKI */, val rootOtisk: String?,
                     val varovani: Set<VarovaniCertifikatu>) : VerdiktProstredi
    data class Odmitnuto(val duvod: DuvodOdmitnuti) : VerdiktProstredi
}
enum class DuvodOdmitnuti { JE_CA, KEY_USAGE, JINE_PROSTREDI, ZNAK_TESTU, NEZNAMY_VYDAVATEL, ROZPOR_RETEZCE }
```

```
1  leaf.jeCa == true → JE_CA;  keyUsage != null ∧ DIGITAL_SIGNATURE ∉ keyUsage → KEY_USAGE
2  sub  = certifikáty z ostatni, kde subjekt.der == leaf.vydavatel.der ∧ ski == leaf.aki   (> 1 → ROZPOR_RETEZCE)
   root = certifikáty z ostatni, kde subjekt.der == sub.vydavatel.der ∧ ski == sub.aki ∧ jeSelfSigned   (> 1 → ROZPOR)
3  znaky (množina prostředí):
     root ∈ zname (podle otisku)  → + prostředí, zdroj = ROOT
     sub  ∈ zname (podle otisku)  → + prostředí, zdroj ?= SUBCA
     sub == null ∧ ostatni == ∅ ∧ leaf.aki ∈ zname.ski(SUB) → + prostředí, zdroj = AKI   (jen .p12 bez řetězce)
   sub != null ∧ sub ∉ zname ∧ leaf.aki ∈ zname.ski  → ROZPOR_RETEZCE           (podvržená / jiná SubCA se známým SKI)
   sub ∈ zname ∧ root != null ∧ root ∉ zname           → ROZPOR_RETEZCE           (známá SubCA pod cizím rootem)
   |znaky| > 1                                         → ROZPOR_RETEZCE
4  test   = PLAYGROUND ∈ znaky ∨ „playground“ v CN vydavatele (bez ohledu na velikost) ∨ OID 1.2.203.19122063.10.{2|4}.102.*
   ostrá  = PRODUKCE ∈ znaky ∨ OID 1.2.203.19122063.10.1.102.*
5  cil = PLAYGROUND: PLAYGROUND ∈ znaky ∧ ¬(OID 10.1.102.*) → Shoda; PRODUKCE ∈ znaky → JINE_PROSTREDI;
                     OID 10.1 → ROZPOR; jinak NEZNAMY_VYDAVATEL
   cil = PRODUKCE:   test → ZNAK_TESTU (pravidlo 4 z 16 5.10); PRODUKCE ∈ znaky → Shoda
                     (+ OID_NEZNAME, pokud žádná politika 10.1.102.*); jinak NEZNAMY_VYDAVATEL [C3 A]
```

- Pravidla 3–4 z `16` 5.10 platí beze změny. Nová SubCA pod známým rootem projde podle rootu, proto je pořadí root → SubCA → AKI.
- **[D] Fallback AKI** jen u `.p12` bez dalších certifikátů. CA EET dodává řetězec (`02` 2.5); koder ověří, co vrátí iOS `kSecImportItemCertChain` (kap. 4.3).
- **Vztah k `OvereneProstredi` (`27` 2.4):** `cil` = `core.prostredi`. DB vzniká jen z `PovolenaDb` v grafu `Povoleno` (`27` kap. 2.2, CI P3). Přímé porovnání s `overene.prostredi` by bylo chybné: release + vývojářský režim legitimně importuje PG certifikát do DB PG/`JEN_OVERENI`.

### 3.3 Rozhodovací tabulka (výběr; úplná matice = test kap. 8.1)

| Řetězec v `.p12` | OID | DB PG | DB PRODUKCE |
|---|---|---|---|
| PG root + SubCA | 10.2.102.0.1 | **Shoda (ROOT)** | ZNAK_TESTU |
| PG SubCA bez rootu | 10.4.102.x | Shoda (SUBCA) | ZNAK_TESTU |
| jen leaf, AKI = SKI PG SubCA | – | Shoda (AKI) | ZNAK_TESTU |
| PROD root + SubCA | 10.1.102.x.y | JINE_PROSTREDI | **Shoda (ROOT)** |
| PROD root + SubCA | chybí / jiné | JINE_PROSTREDI | Shoda + `OID_NEZNAME` (potvrzení) |
| PROD root + SubCA | 10.2.102.* | JINE_PROSTREDI | ZNAK_TESTU |
| PROD root + **nová** SubCA (provázaná) | 10.1.102.* | JINE_PROSTREDI | Shoda (ROOT) |
| SubCA se známým SKI, cizí otisk | * | ROZPOR_RETEZCE | ROZPOR_RETEZCE |
| PG SubCA pod PROD rootem | * | ROZPOR_RETEZCE | ROZPOR_RETEZCE |
| neznámý vydavatel | – | NEZNAMY_VYDAVATEL | NEZNAMY_VYDAVATEL [C3] |

---

## 4. `.p12`, úložiště klíčů a podpis (E9, `eet`)

### 4.1 API

```kotlin
// cz.ok3nko.eet.crypto
expect object P12Import {
    /** Nehází. Heslo se po použití přepíše nulami (CharArray); soubor ani heslo se nikam neukládají. */
    fun nacti(p12: ByteArray, heslo: CharArray): VysledekNacteni
}
sealed interface VysledekNacteni {
    class Ok(val p12: NactenyP12) : VysledekNacteni
    data class Chyba(val druh: ChybaP12, val platformniKod: Long?, val puvod: String) : VysledekNacteni   // puvod = PuvodChyby.z
}
enum class ChybaP12 { PRILIS_VELKY, HESLO_NEBO_SOUBOR, POSKOZENY, BEZ_KLICE, VICE_KLICU, BEZ_CERTIFIKATU, PLATFORMA }

/** Klíč v paměti jako platformní objekt (PrivateKey / SecKeyRef), nikdy bajty. Jednorázový, zahod() po importu. */
class NactenyP12 internal constructor(/* platformní klíč */) : AutoCloseable {
    val certifikatDer: ByteArray          // leaf (certifikát k privátnímu klíči)
    val ostatniDer: List<ByteArray>       // ostatní certifikáty z .p12 (≤ 8)
    override fun close()                  // Android: zahodí reference; iOS: CFRelease
}

object AliasKlice {
    fun pro(prostredi: EetEnvironment, otiskSha256: String): String        // eet-pg-<16 hex> | eet-prod-<16 hex>
    fun platny(prostredi: EetEnvironment, alias: String): Boolean           // přesný regex + prefix podle prostředí
}

expect class KlicoveUloziste() {
    /** Nikdy nepřepíše: alias existuje se shodným veřejným klíčem → Ulozeno(novy = false) (iOS aktualizuje metadata);
     *  s jiným → JinyKlicPodAliasem. */
    fun uloz(prostredi: EetEnvironment, alias: String, p12: NactenyP12, instalace: String): UlozeniKlice
    /** Zkušební podpis uloženým klíčem + ověření veřejným klíčem z certifikatDer (16 5.10 krok 5). */
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean                        // idempotentní; chybí = true
    fun existuje(prostredi: EetEnvironment, alias: String, instalace: String?): StavAliasu   // bez načtení klíče; pro PR 7
    fun aktualizujInstalaci(prostredi: EetEnvironment, alias: String, instalace: String): Boolean   // iOS metadata; Android true
    fun seznam(prostredi: EetEnvironment): List<String>                                // jen platné aliasy prostředí (diagnostika)
    fun ulozenyCertifikat(prostredi: EetEnvironment, alias: String): ByteArray?        // Android AKS / iOS metadata (diagnostika)
    /** [F7] Přesně signatura UlozisteKlicu.podepisovac. Bez I/O; nekešuje klíč; chyby až v sign(). */
    fun podepisovac(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): EetSigner
}
sealed interface UlozeniKlice { data class Ulozeno(val novy: Boolean); data object JinyKlicPodAliasem
                                data class Nedostupne(val kod: Long?); data class Chyba(val puvod: String) }
sealed interface OvereniKlice { data object Ok; data object Nesouhlasi; data class Chyba(val druh: DruhChybyPodpisu, val kod: Long?) }
sealed interface StavAliasu { data object Ano; data object Ne; data class Nedostupny(val kod: Long?) }

expect object OvereniPodpisuRsa { fun over(certifikatDer: ByteArray, data: ByteArray, podpis: ByteArray): Boolean }   // SHA256withRSA PKCS#1 v1.5
```

- Neplatný alias nebo alias jiného prostředí:
  - `uloz`, `smaz`, `existuje` a `aktualizujInstalaci` vrátí chybu bez I/O (`Chyba("alias")`, `false`, `Ne`);
  - `podepisovac` vrátí podepisovač, jehož `sign()` hodí `EetPodpisException(PODPIS, null, "alias")`. Core prefix kontroluje předem (bz 6).
- **`sign()` v každém volání** (bz 6a, 6c):
  1. načte klíč a veřejný klíč pod aliasem;
  2. porovná ho s `spki` (Android) / `rsaVerejnyKlic` (iOS) z `certifikatDer`. Parsuje se při vytvoření, bez I/O, a chyba parseru se vyhodí až v `sign()`. Neshoda = `KLIC_CHYBI` (`puvod = "spkiNesouhlasi"`);
  3. podepíše.

  Žádná paměť mezi voláními.
- **Ověření podpisu je platformní:** RSA verify v čistém Kotlinu by bez `BigInteger` znamenalo vlastní aritmetiku, platformní API je bezpečnější. Fáze 5 ho znovu použije.

### 4.2 Android (`androidMain`)

| Krok | Volání |
|---|---|
| načtení | `KeyStore.getInstance("PKCS12").load(…, heslo)`; právě jeden `isKeyEntry`, jinak `BEZ_KLICE`/`VICE_KLICU`; `getCertificateChain(alias)` + ostatní `isCertificateEntry`; heslo `fill('\u0000')` ve `finally` |
| uložení | `containsAlias(alias)` → `getCertificate(alias).publicKey.encoded` vs SPKI: shoda → `Ulozeno(false)`, jinak `JinyKlicPodAliasem`; jinak `setEntry(alias, PrivateKeyEntry(klic, řetězec), KeyProtection.Builder(PURPOSE_SIGN).setDigests(SHA256).setSignaturePaddings(RSA_PKCS1).build())` |
| zakázáno | `setUnlockedDeviceRequired`, `setUserAuthenticationRequired`, `setIsStrongBoxBacked`, `setUserConfirmationRequired` (CI, kap. 8.6) |
| podpis | `load(null)` → `getCertificate` (shoda SPKI) → `getKey(alias, null)` (null → `KLIC_CHYBI`) → `Signature("SHA256withRSA")` |
| mazání | `deleteEntry` jen pro platný alias prostředí |
| úroveň | `KeyInfo.securityLevel` (API 31) jen do diagnostiky |

- **Přechodné chyby** (N14, D-f, `KlasifikacePodpisu.android` beze změny):
  - API 33+: `isTransientFailure` → `KLIC_DOCASNE_NEDOSTUPNY`, `ERROR_KEY_DOES_NOT_EXIST` → `KLIC_CHYBI`;
  - **API 31–32: vše `PODPIS`** [D]. Veřejné API chybí; heuristika přes skryté třídy (`KeyStoreConnectException`, `ServiceSpecificException`) by byla křehká a mohla by trvalou chybu vydávat za dočasnou. Důsledek: blokace `PODPIS` s automatickým pokusem po 15 min (N14). Při importu jde o chybu `setEntry` → `Chyba`, uživatel zkusí znovu.
- Klíč v AKS je neexportovatelný z principu (`getKey` vrací handle bez `encoded`). `PrivateKey` z PKCS12 zůstane do GC v haldě, vynulovat nejde (přijato).

### 4.3 iOS (`iosMain`) – Keychain [C2 A]

**Položky** (bez `kSecAttrAccessGroup`; výchozí skupina = Team ID + bundle ID, debug a release jsou tedy oddělené):

| Položka | Třída | Klíčové atributy | Data |
|---|---|---|---|
| privátní klíč | `kSecClassKey`, `kSecAttrKeyClassPrivate`, `kSecAttrKeyTypeRSA` | `kSecAttrApplicationTag` = `"cz.ok3nko.pokladna.eet." + alias` (UTF-8), `kSecAttrLabel` = alias, `kSecAttrIsPermanent` = true, `kSecAttrAccessible` = **`AfterFirstUnlockThisDeviceOnly`**, `kSecAttrSynchronizable` = false | `kSecValueRef` = `SecKeyRef` z `SecIdentityCopyPrivateKey`; když `SecItemAdd` s ref selže, pak `SecKeyCopyExternalRepresentation` → `kSecValueData` (ověří koder na simulátoru i zařízení a zapíše variantu) |
| metadata („položka certifikátu“, [K2 A]) | `kSecClassGenericPassword` | `kSecAttrService` = `"cz.ok3nko.pokladna.eet." + PLAYGROUND\|PRODUKCE`, `kSecAttrAccount` = alias, `kSecAttrGeneric` = instalace (UTF-8), `kSecAttrAccessible` = `AfterFirstUnlockThisDeviceOnly`, `kSecAttrSynchronizable` = false | DER certifikátu (veřejný) |

- **`uloz`:**
  1. `SecItemCopyMatching` klíče podle tagu (`kSecReturnRef`):
     - existuje → `SecKeyCopyPublicKey` + `SecKeyCopyExternalRepresentation` (veřejný, PKCS#1) vs `rsaVerejnyKlic`: shoda → jen upsert metadat (`SecItemUpdate` instalace a DER), `Ulozeno(false)`; jinak `JinyKlicPodAliasem`;
     - jinak `SecItemAdd` klíče a metadat; `errSecDuplicateItem` (−25299) → znovu větev „existuje“.
  2. Pořadí: klíč, pak metadata. Když metadata selžou, klíč zůstane a další `uloz` je doplní (idempotentní).
- **`podepisovac.sign`:**
  1. `SecItemCopyMatching(tag, kSecReturnRef)`: −25308 → `KLIC_DOCASNE_NEDOSTUPNY`, −25300 → `KLIC_CHYBI`;
  2. shoda veřejného klíče, jinak `KLIC_CHYBI`;
  3. `SecKeyCreateSignature(…PKCS1v15SHA256)`.

  Metadata se při podpisu nečtou (DER dodá core z DB).
- **`smaz`:** `SecItemDelete` klíče (tag) i metadat (service + account); −25300 = OK.
- **`existuje(…, instalace)` (pro PR 7):** dotaz na metadata bez `kSecReturnData`; při `instalace != null` je `Ano` jen se shodným `kSecAttrGeneric`. Android `instalace` ignoruje a volá `containsAlias`.

**Zamčené zařízení:**

| Stav | Čtení a podpis | Zápis (import) a mazání |
|---|---|---|
| po prvním odemčení, zamčeno | funguje (BG task, S8) | funguje |
| před prvním odemčením po restartu | −25308 → `KLIC_DOCASNE_NEDOSTUPNY` (D-f) | −25308 → `Nedostupne(−25308)`; mazání se odloží do dalšího úklidu (kap. 5.2 krok 7) |

**Neexportovatelnost (bz 6c):** iOS softwarový klíč RSA (Secure Enclave RSA neumí) **nezaručeně neexportovatelný**. `kSecAttrIsExtractable`/`kSecAttrIsSensitive` jsou v praxi atributy macOS. Kdo spustí kód v našem procesu, umí zavolat `SecKeyCopyExternalRepresentation` i na privátní klíč.

- Ochrana: sandbox, Keychain `ThisDeviceOnly` (klíč neodejde v záloze na jiné zařízení ani přes iCloud), žádná cesta exportu v kódu.
- CI pravidlo (kap. 8.6) povolí `SecKeyCopyExternalRepresentation` jen v souboru, kde se volá na výsledek `SecKeyCopyPublicKey`, případně na import do Keychainu ve fallbacku `uloz`.
- **Přijaté riziko**, zapsat do modelu hrozeb (`16` kap. 11).

**Další iOS fakta:**

- `SecPKCS12Import` na iOS do Keychainu nezapisuje, proto je potřeba `SecItemAdd`.
- Položky Keychainu přežijí odinstalaci aplikace: po přeinstalaci zůstane klíč a metadata se starou instalací. Opakovaný import stejného `.p12` je znovu použije a instalaci aktualizuje; jiný certifikát nechá osiřelý klíč (kap. 9).
- `kSecImportItemCertChain`: koder ověří na simulátoru i zařízení, že obsahuje SubCA i root z `.p12` (pro N-4). Pokud ne, `ostatniDer` se doplní z jiného výstupu importu, nebo platí fallback AKI (kap. 3.2), a výsledek se zapíše do `09`.

### 4.4 JVM (`jvmMain`)

`P12Import` přes JDK `KeyStore("PKCS12")`, `KlicoveUloziste` v paměti (mapa podle aliasu, instance = úložiště). Slouží jen testům a nástrojům.

### 4.5 Chyby bez obsahu (bod 5 zadání)

- `P12Loader.android.kt:32` a celé `P12Import`/`KlicoveUloziste`: žádné `e.message`, `toString()` výjimky ani `cause` do textu. Jen `PuvodChyby.z(e)` (simpleName řetězce příčin, maska) a `platformniKod` (OSStatus, `numericErrorCode`).
- **Rozlišení chyb `.p12`:**
  - iOS: `errSecAuthFailed` (−25293) a `errSecPkcs12VerifyFailure` (−25264) → `HESLO_NEBO_SOUBOR`; `errSecDecode` (−26275) → `POSKOZENY`;
  - Android/JVM: typ výjimky heslo a poškozený soubor spolehlivě nerozliší → `HESLO_NEBO_SOUBOR` [D]. Text UI (fáze 4): „Nesprávné heslo nebo poškozený soubor“.
- Výjimky `EetPodpisException` z `sign()` beze změny (`20` kap. 3.3).
- Heslo, `.p12`, DER, alias ani EIČ se nikdy nelogují. `NactenyP12.toString()` = `"NactenyP12(***)"`.

### 4.6 `P12Loader` a `LoadedCertificate`

- `P12Loader.load` zůstává pro testy (`SignatureJvmTest`, `SignatureIosTest`, `PlaygroundIT`, `EetPripravaJvmTest`) a diagnostiku. Je reimplementovaný nad `P12Import` s podpisem v paměti: na **Androidu už nezapisuje do AKS**.
- `LoadedCertificate.notAfter` plní parser na všech platformách. Přibude `platnyDo: Long?`, `eic` se bere z CN parseru.
- CI: `P12Loader` mimo testy jen v `DiagnostikaScreen.kt` (kap. 8.6).

---

## 5. Import v `core` (N13, `16` 5.10 kroky 1–8) [C1 A]

### 5.1 API

```kotlin
// core.platform – implementuje shared (adaptér nad eet KlicoveUloziste); core každé volání obalí (výjimka → Chyba/Nedostupne)
interface SpravaKlicu {
    fun uloz(prostredi: EetEnvironment, alias: String, p12: NactenyP12, instalace: String): UlozeniKlice
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean
}

// core.konfigurace – PokladnaCore.spravaCertifikatu(klice: SpravaKlicu): SpravaCertifikatu  (bez změny OtevreniParametry, kap. 10)
interface SpravaCertifikatu {
    /** Kroky 1–8. Mutex importu; volající vlastní p12 a zavře ho. Po commitu vždy Aktivovan (i při zrušení volajícího). */
    suspend fun importuj(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu> = emptySet()): ImportVysledek
    suspend fun aktivni(): ProdejVysledek<InfoCertifikatu?>
}

enum class VarovaniCertifikatu(val vyzadujePotvrzeni: Boolean) {
    OID_NEZNAME(true),               // PRODUKCE bez politiky 10.1.102.* (O8)
    EIC_JINY_NEZ_POKLADNA(true),     // CN ≠ pokladna.eic_popl, nebo CN není EIČ (FS jen varování 1)
    PLATNOST_OD_V_BUDOUCNU(true),    // platny_od > ted + 600 (hodiny?)
    BRZY_KONCI(false),               // platny_do < ted + 21 dní (FS doporučuje obnovu 2–3 týdny předem)
}
enum class ZmenaCertifikatu { NOVY, ZNOVU_AKTIVOVAN /* N13 */, KLIC_OBNOVEN /* stejný aktivní, klíč chyběl */, BEZ_ZMENY }

sealed interface ImportVysledek {
    data class Aktivovan(val id: Long, val zmena: ZmenaCertifikatu, val info: Set<VarovaniCertifikatu>) : ImportVysledek
    data class VyzadujePotvrzeni(val varovani: Set<VarovaniCertifikatu>) : ImportVysledek
    data class Odmitnut(val duvod: DuvodOdmitnutiImportu) : ImportVysledek
    data class KlicNedostupny(val kod: Long?) : ImportVysledek          // zamčeno / přechodná chyba → zkusit znovu
    data class UlozeniSelhalo(val puvod: String) : ImportVysledek
    data object OvereniPodpisuSelhalo : ImportVysledek
    data object Neaktualni : ImportVysledek                            // stav DB se mezi kontrolou a transakcí změnil
    data class DbNedostupna(val zdravi: ZdraviDb) : ImportVysledek
    data object Zavreno : ImportVysledek
    data class Chyba(val typ: String) : ImportVysledek
}
sealed interface DuvodOdmitnutiImportu {
    data class Parser(val chyba: ChybaDer, val vRetezci: Boolean)      // vRetezci = chyba v certifikátu CA z .p12
    data class Prostredi(val duvod: DuvodOdmitnuti)                   // z N-4
    data object Prosly                                                 // platny_do ≤ ted + 600 (rezerva jako N15)
    data object KlicNesouhlasi                                         // alias existuje s jiným klíčem
    data object KolizeAliasu                                           // jiný otisk se stejným otisk16 v DB
    data object PrilisMnohoCertifikatu                                 // ostatniDer > 8
}
class InfoCertifikatu(val id: Long, val eic: String?, val platnyOd: Long, val platnyDo: Long, val otisk16: String,
                      val vydavatel: String, val zdroj: ZdrojUrceni?)   // toString bez EIČ
```

### 5.2 Postup (pseudokód)

```
importuj(p12, potvrzena) = importZamek.withLock { vysledek("Import certifikátu") {        // vzor 5b: nehází, simpleName
  if core.zdravi != OK → DbNedostupna;  if ostatniDer.size > 8 → Odmitnut(PrilisMnoho…)
  // 1. eet, čisté (Dispatchers.Default)
  leaf  = DerCteni.certifikat(p12.certifikatDer, MAX_DER_CERTIFIKATU_B)  → Chyba → Odmitnut(Parser(_, false))
  chain = p12.ostatniDer.map { DerCteni.certifikat(it, MAX_DER_CA_B) }   → kterákoli Chyba → Odmitnut(Parser(_, true))
  verdikt = KontrolaProstrediCertifikatu.vyhodnot(leaf, chain, core.prostredi) → Odmitnuto → Odmitnut(Prostredi(d))
  // 2. čtení DB (brana.operace na zapis.dispatcher)
  ted = core.ted();  (pokladna, podleOtisku, aktivni, instalace) = cti()
  if leaf.platnyDo ≤ ted + 600 → Odmitnut(Prosly)
  var = verdikt.varovani + EIC_JINY… (pokladna != null ∧ leaf.eic != pokladna.eic) + PLATNOST_OD… + BRZY_KONCI
  (var.filter{vyzadujePotvrzeni} − potvrzena).ifNotEmpty → VyzadujePotvrzeni(...)
  alias = AliasKlice.pro(core.prostredi, leaf.otisk)
  podleOtisku != null ∧ podleOtisku.alias != alias → Chyba("alias")             // nemožné, alias = f(otisk)
  podleOtisku == null ∧ aliasVDb(alias)            → Odmitnut(KolizeAliasu)
  // 3.–5. klíč (mimo transakci, Dispatchers.IO; core obalí výjimky)
  u = klice.uloz(prostredi, alias, p12, instalace)       // N13: chybí-li klíč u existujícího řádku → obnoví ho
      JinyKlicPodAliasem → Odmitnut(KlicNesouhlasi); Nedostupne(k) → KlicNedostupny(k); Chyba(p) → UlozeniSelhalo(p)
  o = klice.overUlozeny(prostredi, alias, leaf.der)
      ≠ Ok → if (u.novy ∧ podleOtisku == null) klice.smaz(alias)   // jen právě založený a v DB nepoužitý
             → OvereniPodpisuSelhalo  (Chyba(KLIC_DOCASNE…) → KlicNedostupny)
  // 6. transakce (NonCancellable, zapis.zapisovaTransakce) – znovu ověřit db_info.prostredi a stav podle otisku
  r = tx {
     pred = aktivniId(); radek = podleOtisku(leaf.otisk)
     when {
       radek != null ∧ radek.id == pred → audit IMPORT("id=;otisk=;opakovany=1;klic=OBNOVEN|EXISTOVAL"); zmena = KLIC_OBNOVEN|BEZ_ZMENY
       radek != null → deaktivovat(); aktivovat(radek.id) == 1; audit AKTIVACE("id=;predchozi=;zmena=ZNOVU"); zmena = ZNOVU_AKTIVOVAN
       else          → audit IMPORT("id=…;otisk=;zdroj=;potvrzeno=") ; deaktivovat(); vlozit(…, aktivni = 0); id = vlozenoId
                       aktivovat(id) == 1; audit AKTIVACE("id=;predchozi=;zmena=NOVY"); zmena = NOVY
     } }                                                   // trigger certifikat_prostredi = pojistka D12
  // 7. po commitu (NonCancellable): úklid – smaz(alias) pro každý NEaktivní certifikát této DB (jen aliasy z DB);
  //    chyba → log W bez aliasu; opakuje se při dalším importu
  // 8. háček: core.poAktivaciCertifikatu.po(zmena)  – jen scope.launch, nikdy neblokuje, výjimku spolkne (log simpleName)
  Aktivovan(id, zmena, var.filterNot{vyzadujePotvrzeni})
}}
```

- **Pořadí `16` 5.10 [ODCHYLKA, drobná]:** audit (krok 8) je **uvnitř** transakce kroku 6, stejně jako ostatní audity (`25`: „audit PŘED zápisem“). Po commitu tak nemůže chybět.
- **Mutex importu** zabrání souběhu dvou importů. Transakce ověří stav znovu.
- Rozhodnutí zařízení (klon, restart) import **nemění**. Při nevyřešeném klonu je povolen a `nevyresenyKlon` zůstane (K3r, test).
- `JEN_OVERENI` (R22): import povolen. B-2 zavřená: import do PRODUKCE povolen (nic se neodesílá).
- Do PRODUKCE se import pustí jen tehdy, když `core.prostredi == PRODUKCE`. Taková DB existuje jen v release grafu `Povoleno` (`27`).

### 5.3 Stavy a přechody (certifikát × klíč)

| Stav (řádek DB / klíč pod aliasem) | Import téhož `.p12` | Import jiného `.p12` | Podpis (fronta) |
|---|---|---|---|
| žádný řádek / – | → NOVY: řádek aktivní, klíč | – | `CERT_NEPOUZITELNY` |
| aktivní / klíč OK | → BEZ_ZMENY | → NOVY, starý řádek neaktivní, starý klíč smazán (krok 7) | OK |
| aktivní / **klíč chybí** (obnova DB, smazání) | → KLIC_OBNOVEN | → NOVY | `KLIC_CHYBI` → blokace `PODPIS` |
| neaktivní / klíč smazán | → ZNOVU_AKTIVOVAN, klíč obnoven (N13 A→B→A) | – | – |
| neaktivní / klíč zbyl (krok 7 selhal) | → ZNOVU_AKTIVOVAN (klíč použit) | úklid ho smaže | – |
| – / osiřelý klíč (pád mezi 5 a 6) | → NOVY, klíč použit (`Ulozeno(false)`) | osiřelý klíč zůstane (kap. 9) | – |
| – / klíč s jiným veřejným klíčem pod aliasem | `Odmitnut(KlicNesouhlasi)` | – | – |

Invarianty:

- nejvýš jeden aktivní (`certifikat_jeden_aktivni`);
- řádek se nikdy nemaže ani nemění, kromě `aktivni`;
- klíč pod aliasem se nikdy nepřepíše;
- mazat se smí jen aliasy neaktivních řádků této DB, nebo právě založený a nepoužitý klíč.

### 5.4 Labely (`Certifikat.sq`, bez DDL; názvy se nekříží s PR 6)

```sql
podleOtisku:     SELECT id, alias, aktivni FROM certifikat WHERE otisk_sha256 = :otisk;
aliasExistuje:   SELECT EXISTS (SELECT 1 FROM certifikat WHERE alias = :alias);
aktivniId:       SELECT id FROM certifikat WHERE aktivni = 1;
aktivniInfo:     SELECT id, eic, platny_od, platny_do, otisk_sha256, vydavatel, root_otisk, vydavatel_aki FROM certifikat WHERE aktivni = 1;
eicAktivniho:    SELECT eic FROM certifikat WHERE aktivni = 1;
neaktivniAliasy: SELECT alias FROM certifikat WHERE aktivni = 0;
deaktivovat:     UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1;
aktivovat:       UPDATE certifikat SET aktivni = 1 WHERE id = :id AND aktivni = 0;
vlozenoId:       SELECT last_insert_rowid();
-- vlozit: beze změny (aktivni = 0)
```

Sloupce při `vlozit`:

- `subjekt`/`vydavatel` = `zobrazeni()`;
- `eic` = CN, je-li EIČ;
- `vydavatel_aki` = hex AKI;
- `root_otisk` = otisk rootu, je-li v řetězci a známý;
- `politika_oid` = OID oddělené čárkou (≤ 200 zn.);
- `platny_od`/`platny_do` z parseru;
- `importovan` = `ted`.

### 5.5 Audit a logy

| Typ | `detail` (bez EIČ, aliasu, subjektu) |
|---|---|
| `CERTIFIKAT_IMPORT` | `id=<id>;otisk=<16 hex>;zdroj=ROOT\|SUBCA\|AKI;potvrzeno=<VAROVANI,…>\|-` nebo `id=<id>;otisk=<16 hex>;opakovany=1;klic=OBNOVEN\|EXISTOVAL` |
| `CERTIFIKAT_AKTIVACE` | `id=<id>;predchozi=<id>\|-;zmena=NOVY\|ZNOVU` |

- Zápis `udalost` jen v `konfigurace/SpravaCertifikatuImpl.kt`, soubor se přidá do Z17 (`kontrola-sql.pl`).
- Log: I „import certifikátu: id=…, zmena=…“; W u úklidu nebo háčku jen `simpleName`.

### 5.6 EIČ v konfiguraci (`25` kap. 17)

- `VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT`:
  - `upravPokladnu`: jen při změně `eic_popl` a existujícím aktivním certifikátu s `eic != null` a jiným EIČ;
  - `zalozPokladnu`: při aktivním certifikátu (import před konfigurací);
  - čte se v téže transakci (`eicAktivniho`).
- Jen varování s potvrzením, jako `EIC_NEODESLANE_TRZBY` (FS: propustná kontrola, varování 1; `02` 2.3).

### 5.7 Háček pro frontu [C5 A]

```kotlin
internal fun interface PoAktivaciCertifikatu { fun po(zmena: ZmenaCertifikatu) }   // PokladnaCore: výchozí no-op (vzor PoVznikuTrzby)
```

**Požadavek na PR 6 [28]:**

- `NOVY`, `ZNOVU_AKTIVOVAN` → `scope.launch { fronta.zpracuj(Spoustec.CERTIFIKAT) }` [F3];
- `KLIC_OBNOVEN` → `uvolnitBlokaci(PODPIS)`. Import je výslovný zásah obsluhy, audit `ZASAH_BLOKACE` zapíše fronta. Bez toho by obnovený klíč čekal na N14;
- `BEZ_ZMENY` → nic.

`CERTIFIKAT_ODMITNUT` (kód 4) se stejným certifikátem import neruší.

---

## 6. `shared`

### 6.1 Adaptéry

- `SpravaKlicuPlatforma(uloziste: KlicoveUloziste) : SpravaKlicu` je jen delegace. DI zapojí PR 7 (`PokladnaCore` dnes v grafu není).
- Pro PR 6/7: `UlozisteKlicu(uloziste::podepisovac)` (odkaz na metodu, [F7]).

### 6.2 Diagnostika [C4 A] (jen `debug`, PG)

1. **Načíst `.p12`** (`P12Import`, v paměti): zobrazí CN/EIČ, platnost od–do (`PragueTime`), otisk16, CN vydavatele, OID, zdroj, `ChybaDer` s offsetem a **verdikt N-4 pro PLAYGROUND i PRODUKCE**. Tím je cesta pro S6: první produkční `.p12` se v debug jen analyzuje, nikam se neukládá.
2. **Golden test** jako dnes.
3. **Uložit klíč do úložiště (PG):** `uloz(PLAYGROUND, alias, p12, "diag")` + `overUlozeny`. Zobrazí úroveň (Android `securityLevel`; iOS „Keychain, AfterFirstUnlockThisDeviceOnly“).
4. **Podepsat uloženým klíčem** (i po restartu aplikace): `seznam(PLAYGROUND)` → `ulozenyCertifikat` → `podepisovac` → golden test. Slouží k ověření S2/S8 na zařízení.
5. **Smazat starý alias spiku** (`eet-pokladni-certifikat`, jen Android) a nic jiného. Aliasy PG se v diagnostice nemažou, protože je může používat DB PG. Pozdější import do DB je díky `Ulozeno(false)` znovu použije a metadata instalace přepíše.

`DiagnostikaScreen` zůstává `internal`; podle `27` se nespustí při blokaci.

---

## 7. Chybové stavy (souhrn)

| Kde | Stav | Výsledek | Co dál (UI fáze 4) |
|---|---|---|---|
| `P12Import` | `PRILIS_VELKY`, `HESLO_NEBO_SOUBOR`, `POSKOZENY`, `BEZ_KLICE`, `VICE_KLICU`, `BEZ_CERTIFIKATU`, `PLATFORMA` | před core | opravit soubor nebo heslo |
| parser | `ChybaDer` (leaf / řetězec) | `Odmitnut(Parser)` | jiný soubor; kód + offset do logu (**S6**: vadný produkční certifikát = aktualizace aplikace) |
| N-4 | `JINE_PROSTREDI`, `ZNAK_TESTU`, `NEZNAMY_VYDAVATEL`, `ROZPOR_RETEZCE`, `JE_CA`, `KEY_USAGE` | `Odmitnut(Prostredi)` | správný `.p12` pro dané prostředí |
| platnost | `Prosly` | odmítnuto | nový certifikát z DIS+ |
| varování | `OID_NEZNAME`, `EIC_JINY_NEZ_POKLADNA`, `PLATNOST_OD_V_BUDOUCNU` | `VyzadujePotvrzeni` | potvrdit → znovu `importuj` |
| klíč | `KlicNesouhlasi`, `KolizeAliasu` | odmítnuto | podpora (prakticky nenastane) |
| klíč | `Nedostupne` (−25308, transient API 33+) | `KlicNedostupny` | odemknout a zkusit znovu |
| klíč | `Chyba` (setEntry, SecItemAdd) | `UlozeniSelhalo` | zkusit znovu, log |
| ověření | zkušební podpis neověřen | `OvereniPodpisuSelhalo`, nový klíč smazán | podpora |
| DB | zavřená, poškozená, změna mezi kroky | `Zavreno`, `DbNedostupna`, `Neaktualni` | zopakovat |
| po commitu | úklid nebo háček selhal | `Aktivovan` (log W) | nic; úklid při dalším importu |
| podpis (fronta) | `KLIC_CHYBI` (chybí, nesouhlasí SPKI), `KLIC_DOCASNE…`, `PODPIS` | `LOKALNI_CHYBA` → `PODPIS` / D-f (PR 6) | znovu importovat `.p12` (KLIC_OBNOVEN) |

---

## 8. Testy

### 8.1 `eet` `commonTest` (JVM, iOS simulátor, Android zařízení)

- **`DerCteniTest` – skutečné certifikáty:**
  - 3 PG leaf z `FsVzory.certificateBase64` (už v gitu) a 4 CA [C6];
  - CN/EIČ, CN vydavatele, `platnyOd`/`platnyDo` (přesné sekundy; koder je zapíše z `openssl x509 -dates`), SKI/AKI provázání, politiky (PG leaf `…10.2.102.0.1`, CA `2.5.29.32.0`), KU, BC, `rsaBitu`, otisky = `02` 2.1.
- **`DerPrisnostTest` – ručně sestavené vektory:** pro každé pravidlo z kap. 2.2 jeden kladný a jeden záporný případ, mimo jiné:
  - indefinitní délka, dlouhá délka < 128, úvodní nula v délce, délka přes konec rodiče;
  - INTEGER `00 7F`, BOOLEAN `01`, explicitní `critical FALSE`, vysoký tag;
  - duplicitní a neznámé kritické rozšíření, data za koncem, hloubka 11, vstup `max + 1`;
  - OID `80 01`, UTCTime bez `Z` a bez sekund, GeneralizedTime se zlomky, 30. 2., 29. 2. v nepřestupném roce;
  - neplatné UTF-8 v CN, dva CN, EC klíč, RSA 1024, prázdný vstup.

  Pomocný stavitel DER `DerStavitel` je jen v testech.
- **`DerFuzzTest`** (seed pevný, JVM 20 000 iterací, iOS a Android 2 000):
  - mutace skutečných certifikátů: bit flip, vložení a smazání bajtu, změna délky ±1, `0x80`, `0x84 FF FF FF FF`, záměna tagu;
  - oříznutí na **každém** offsetu → `Chyba` (nikdy `Ok`);
  - invarianty: nehází, skončí, `Ok` jen s konzistentními poli (`platnyDo > platnyOd`, otisk = `Sha256(der)`).
- **`CasDerTest`:** hranice 1950/2049/2050, přestupné roky, porovnání s `PragueTime` (UTC část).
- **`KontrolaProstrediTest`:**
  - úplná matice kap. 3.3: cíl × {PG root+sub, PG sub, PG jen AKI, PROD root+sub, PROD sub, PROD jen AKI, nová PROD SubCA pod známým rootem, SubCA se známým SKI a cizím otiskem, PG SubCA pod PROD rootem, neznámý} × OID {žádné, 10.1.102.1.0, 10.2.102.0.1, 10.4.102.0.1, jiné} × CN vydavatele „playground“;
  - syntetická `ZnameCa` + jeden průchod se skutečnými konstantami: skutečný PG řetězec, syntetický PROD leaf pod skutečnou PROD SubCA [C6].
- **`ZnameCaTest`:** konstanty = otisk a SKI přepočtené z veřejných DER [MERGE].
- **`AliasKliceTest`:** tvar, prefix, malá písmena, délka, odmítnutí cizího prostředí.
- **`LimitDerObalkyTest`:** kap. 2.3 (fake signer přes `EetPriprava.priprav`) [MERGE, `25` 17].
- **`UlozisteKlicuKontrakt`** (abstraktní, běží proti každé implementaci `KlicoveUloziste`). Efemérní klíč RSA 2048 vznikne za běhu (JVM `KeyPairGenerator`, Android software `KeyPairGenerator`, iOS `SecKeyCreateRandomKey` bez Keychainu). Certifikát se sestaví `DerStavitelem` a podepíše tímto klíčem. `NactenyP12` dodá internal konstruktor pro testy. Do gitu se tak nedostane žádný `.p12` ani privátní klíč. Kontrakt ověřuje:
  - `uloz` → `Ulozeno(true)`; znovu → `Ulozeno(false)` a klíč se nezměnil (podpis se ověří původním DER);
  - jiný klíč pod stejným aliasem → `JinyKlicPodAliasem`, původní klíč dál podepisuje;
  - A → B → A (smazání a obnova);
  - `smaz` je idempotentní;
  - alias jiného prostředí → chyba bez I/O;
  - `podepisovac` s cizím DER → `KLIC_CHYBI`; po `smaz` → `KLIC_CHYBI`;
  - nová instance úložiště klíč najde (perzistence);
  - `seznam` vrací jen platné aliasy daného prostředí;
  - `existuje(…, instalace)` (iOS shoda instalace, Android ignoruje).

### 8.2 `eet` platformní

- **`jvmTest`:**
  - `DerDiferencialniJvmTest`: proti `CertificateFactory("X.509")` na skutečných a fuzzovaných vstupech. Když přijmou oba, pole se shodují. Když my přijmeme a JDK odmítne, je to selhání (musíme být aspoň stejně přísní);
  - `P12ImportJvmTest`: testovací `.p12` přes `EET_P12_DIR`, spouští se jen s `docs/zdroje`. Řetězec má 3 certifikáty a leaf = `FsVzory`. Špatné heslo → `HESLO_NEBO_SOUBOR` a text výjimky ani `toString` neobsahuje heslo; nesmysl → chyba; > 64 KiB → `PRILIS_VELKY`;
  - `UlozisteKlicuJvmTest : UlozisteKlicuKontrakt`.
- **`iosSimulatorArm64Test`:**
  - `UlozisteKlicuIosTest : UlozisteKlicuKontrakt`;
  - zpětné čtení atributů: `kSecAttrAccessible` = `AfterFirstUnlockThisDeviceOnly`, `Synchronizable` = false, `service` podle prostředí;
  - golden podpis testovacím `.p12` po uložení do Keychainu (`EET_P12_DIR`);
  - `P12Import` iOS: `kSecImportItemCertChain` obsahuje SubCA a root.
  - **Riziko:** testovací `.kexe` nemá bundle ID ani entitlements (`27` 4.4), Keychain může vracet −34018 (`errSecMissingEntitlement`). Koder to ověří v prvním commitu. Pokud ano: logika dotazů za rozhraním `KeychainApi` s fake v `iosTest`, skutečný Keychain ověřit v diagnostice na simulátoru (kap. 8.4) a zapsat do `30`. Test se **neskipuje potichu**.
- **`androidDeviceTest`** (nový v `eet`, `:eet:connectedAndroidDeviceTest`):
  - `UlozisteKlicuAndroidTest : UlozisteKlicuKontrakt`;
  - `KeyInfo`: `isUserAuthenticationRequired == false`, `securityLevel` se jen zaznamená;
  - po `setEntry` jde podepisovat i při zamčené obrazovce (ručně, kap. 8.4).

  [MERGE] emulátor API 31 + moto g06 (API 35). V CI neběží (`30`).

### 8.3 `core` (`jvmTest` + `commonTest`)

- **`ImportCertifikatuTest`** (fake `SpravaKlicu` s injektovanými chybami, PG i PRODUKCE DB):
  - každá větev `ImportVysledek`;
  - **PG certifikát do PRODUKCE a naopak → odmítnuto a `uloz` se nezavolá** (kontroly před klíčem);
  - neznámé OID → `VyzadujePotvrzeni`, s potvrzením → `Aktivovan`, audit `potvrzeno=OID_NEZNAME`;
  - EIČ jiné než pokladna; prošlý; `KlicNesouhlasi`; `KolizeAliasu` (syntetický řádek se stejným otisk16).
- **`N13Test`:**
  - A → B → A: řádky 2, aktivní A, klíč A obnoven, klíč B smazán, audity v pořadí;
  - stejný aktivní s chybějícím klíčem → `KLIC_OBNOVEN`;
  - selhání `smaz` v kroku 7 → `Aktivovan`, úklid při dalším importu.
- **`ImportPoruchyTest`:**
  - výjimka nebo zrušení mezi `uloz` a transakcí → DB beze změny, další import projde (`Ulozeno(false)`);
  - `overUlozeny` selže → nový klíč smazán, existující ne;
  - zrušení volajícího po commitu → `Aktivovan`;
  - 2 souběžné importy → serializované, jeden aktivní.
- **`ImportKlonTest`:** při nevyřešeném klonu import projde a `nevyresenyKlon` zůstane `true` (K3r).
- **`JenOvereniImportTest`:** DB `JEN_OVERENI` přijme PG certifikát.
- **`HakAktivaceTest`:** háček se volá po commitu s `zmena`, nikdy před ním; výjimka háčku výsledek nezmění.
- **`KonfiguraceEicTest`:** `upravPokladnu`/`zalozPokladnu` × aktivní certifikát s jiným, stejným a `null` EIČ.
- **`VypisyCertifikatuTest`:** `toString` všech nových typů a detail auditu bez EIČ, aliasu a subjektu.
- **`CertifikatSchemaTest`:** beze změny (D12 dál jako pojistka).

### 8.4 Ručně na zařízeních (checklist do `11`, výsledky do `09`)

| Kde | Co | Kdy |
|---|---|---|
| Android moto g06, emulátor API 31 | diagnostika 1–5: uložení, restart aplikace, podpis uloženým klíčem, zamčená obrazovka + podpis z `adb shell am broadcast` / testu, `securityLevel` | [MERGE] |
| iOS simulátor | diagnostika 1–4, restart aplikace → podpis uloženým klíčem, reinstalace → klíč zůstal, metadata se starou instalací | [MERGE] |
| **fyzický iPhone** | S2 (import), S3 (golden), Keychain přežije restart aplikace i telefonu; po restartu před odemčením podpis → `KLIC_DOCASNE_NEDOSTUPNY`, po odemčení a zamčení podpis projde (S8, část bez BG tasku); zda `SecKeyCopyExternalRepresentation` privátního klíče z Keychainu uspěje (zapsat jako fakt k riziku kap. 4.3) | **podmínka releasu, ne merge** (`09` S8, `12` fáze 5) |
| debug + produkční `.p12` | S6: N-4 verdikt PRODUKCE (zdroj ROOT, OID) bez uložení | fáze 6 / až bude certifikát |

### 8.5 Python

`tools/eet-verify/gen_test_certs.py` [C6]:

- vytvoří syntetické leaf a CA (issuer/AKI/OID podle matice, podpis zahozeným klíčem, privátní klíče se nikam neukládají) a vypíše base64 konstanty pro testy;
- deterministický vstup (pevná čísla, `cryptography`), spouští se ručně přes `.venv`;
- výstup se commituje jako testové konstanty.

### 8.6 CI `tools/ci/kontrola-klice.sh` (+ `--samotest`, job `jvm-android`)

Pravidla (vzor `kontrola-prostredi.sh`; prázdný rozsah = exit 2):

1. `setUnlockedDeviceRequired`, `setUserAuthenticationRequired`, `setIsStrongBoxBacked`, `setUserConfirmationRequired` nikde v `*/src/*Main`;
2. `kSecAttrAccessibleWhenUnlocked*`, `kSecAttrAccessibleAlways*`, `kSecAttrAccessGroup` nikde; `kSecAttrSynchronizable` jen s `false`;
3. `SecKeyCopyExternalRepresentation` jen v `KlicoveUloziste.ios.kt`;
4. `.message` a `stackTraceToString` v `eet/src/*Main/**/crypto/**` a `**/certifikat/**` zakázané;
5. `P12Loader` mimo testy jen v `DiagnostikaScreen.kt`;
6. alias se tvoří jen v `AliasKlice.kt` (literály `"eet-pg-"`/`"eet-prod-"` jinde než v `.sq` a v testech zakázané).

---

## 9. Bezpečnost (vstupy pro `bezpecak`)

| Hrozba | Aktivum (`16` 11) | Opatření | Zbytek |
|---|---|---|---|
| záměna `.p12` mezi prostředími (U5) | A6 | N-4 před uložením klíče, D12 trigger, alias podle prostředí | útočník napodobí řetězec (mimo rozsah, `16` 5.10 bod 5) |
| podvržený `.p12` s obřím nebo zrádným DER (parser, DoS) | A1, A6 | limity, striktní DER, fuzz, diferenciální test | – |
| přepsání klíče importem (dnes Android) | A1, A2 | `containsAlias` + shoda SPKI, nikdy `setEntry` na existující alias | – |
| únik hesla nebo `.p12` (log, chyba) | A1, A5 | `PuvodChyby.z`, CharArray, CI pravidlo 4 | String z UI nejde vynulovat (přijato) |
| export klíče na iOS | A1 | Keychain `ThisDeviceOnly`, bez access group a synchronizace, CI pravidlo 3 | softwarový klíč je pro kód v procesu exportovatelný (**přijato**, ověřit fakt na zařízení) |
| klíč nedostupný se zamčeným telefonem | A2 | `AfterFirstUnlock`, bez autentizace (CI 1–2) | před 1. odemčením po restartu nic (D-f) |
| podepsání starým nebo cizím klíčem | A2, A3 | kontrola SPKI v každém `sign()` (bz 6a), bez kešování | – |
| osiřelé klíče (iOS po přeinstalaci, DB `JEN_OVERENI` smazaná) | A1 | úklid aliasů z DB po každém importu | osiřelý klíč v Keychainu do fáze 4 (zbytkové; neplatí pro EET, CA ho nezná jinak než přes certifikát) |
| import „vypere“ klon (K3r) | A4 | rozhodnutí se nemění, test | – |
| alias v logu | A5 | jen `id` | – |

---

## 10. Rizika, souběh a pořadí PR

### 10.1 Rizika

| # | Riziko | Opatření |
|---|---|---|
| R1 | Přísný parser odmítne skutečný produkční certifikát (ne-DER kódování od CA) → onboarding v produkci nejde | diferenciální test, kód chyby + offset v diagnostice, **S6 před releasem** (`09`), uvolnění konkrétního pravidla jen novým PR s review |
| R2 | Keychain v `iosSimulatorArm64Test` (−34018) | kap. 8.2: ověřit hned, jinak fake `KeychainApi` + ruční test |
| R3 | `SecItemAdd` s `kSecValueRef` importovaného klíče na iOS nefunguje | fallback `kSecValueData` (kap. 4.3), rozhodne koder podle testu |
| R4 | `kSecImportItemCertChain` bez rootu nebo SubCA | N-4 podle SubCA nebo AKI (kap. 3.2), výsledek do `09` |
| R5 | Rotace CA (nový root) → import končí `NEZNAMY_VYDAVATEL` | root platí do 2036; nová SubCA pod známým rootem projde; jinak aktualizace aplikace [C3] |
| R6 | Android 31/32 přechodná chyba Keystore → `PODPIS` + 15 min (N14) | přijato, D-f |
| R7 | Smazání starého klíče během běžícího podpisu fronty | pokus skončí `LOKALNI_CHYBA` s `certifikat_id` neaktivního certifikátu → bez blokace `PODPIS` (`28` 5.1), další pokus s novým certifikátem |
| R8 | Produkční OID neznámé (O8) | varování + potvrzení; B-2 drží produkci zavřenou |

### 10.2 Souběh (jiné sessions)

- **Beze změny:** `KtorEetOdesilac`, `EetPriprava`, `EetOdesilac`, `EetTransport`. `EetPriprava.priprav` jen volá test. Malý PR F10 (`fix/eet-odesli-iae`) tedy kolizi nemá.
- **Schémový PR (F8):** PR 4 nemá DDL. Kolize jen textová, pokud schémový PR mění `Certifikat.sq` (dnes neplánováno).
- **PR 6:**
  - `Certifikat.sq`: oba PR přidávají labely na konec souboru, PR 4 nepoužije název `aktivni`;
  - `PokladnaCore.kt`: PR 4 přidá `spravaCertifikatu(…)` a pole háčku, PR 6 `fronta` a zapojení háčku;
  - `kontrola-sql.pl` Z17: allowlist, řádkové konflikty.

  Řeší je rebase druhého PR. `OtevreniParametry` PR 4 **nemění** (proto `spravaCertifikatu(klice)` jako metoda, ne parametr).
- **PR 5b kód** (`VolbaZ.kt`): PR 4 mění jen `uprava`/`zalozeni` (varování EIČ).

### 10.3 Pořadí

- PR 4 **nezávisí** na schémovém PR, PR `eet` (F10) ani PR 6. Smí běžet souběžně.
- Musí být mergnutý **před PR 7**: PR 7 potřebuje rozložení Keychainu (`existuje`, `aktualizujInstalaci`) a adaptéry pro DI.
- Doporučené pořadí merge: schémový PR → PR `eet` F10 → PR 6 → **PR 4** → PR 7. PR 4 smí i dřív; kdo mergne druhý, rebasuje.
- Výjimka z brány S1–S5 pro PR 4 je potřeba jako u R26/PR 6: S2/S3 na fyzickém iPhonu nejsou hotové. Rozsah výjimky: kód a testy na JVM, simulátoru a Androidu; fyzický iPhone je podmínka releasu (`12` fáze 5).

---

## 11. Commity a agenti

1. `feat(eet): striktní parser DER certifikátu (E7)` – parser, `CasDer`, `DerStavitel` + testy přísnosti a fuzz, diferenciální JVM test, `LimitDerObalkyTest`.
2. `feat(eet): kontrola prostředí certifikátu podle vydavatele (N-4)` – `ZnameCa`, `KontrolaProstrediCertifikatu`, matice, testovací vektory [C6], `gen_test_certs.py`.
3. `feat(eet): import .p12 a úložiště klíčů Android/iOS (E9)` – `P12Import`, `NactenyP12`, `KlicoveUloziste`, `OvereniPodpisuRsa`, `AliasKlice`, `P12Loader` nad novým API, `PuvodChyby` místo `e.message`, `androidDeviceTest`, kontrakt.
4. `feat(core): import a aktivace certifikátu (N13)` – `SpravaCertifikatu`, `SpravaKlicu`, labely, audit, háček, Z17, EIČ v konfiguraci.
5. `feat(shared): adaptér klíčů a diagnostika certifikátu` + `ci: kontrola-klice.sh`.

Velikost ≈ 3 000 řádků s testy. **Agenti** (`15`):

- `koder` opus (`eet`, klíče);
- `tester` opus (kritické: parser, Keychain);
- **`bezpecak` povinně** (certifikát a klíče, nová CI pravidla, Gradle device testy);
- **`kontrolor-eet` povinně** (N-4, limit 12 kB, podpis);
- `oponent`.

---

## 12. Otevřené otázky pro autora

| # | Otázka | Varianty (doporučená první) |
|---|---|---|
| **C1** | Kde má ležet orchestrace importu certifikátu (kontroly, uložení klíče, aktivace v DB, audit, úklid)? | **A: `core` (`SpravaCertifikatu` + rozhraní `SpravaKlicu`, které implementuje `shared` nad `eet`)** · B: `shared` (use case volá `eet` a nový zápisový API `core`) · C: `eet` dělá vše kromě DB a `core` jen uloží řádek |
| **C2** | Jak trvale uložit klíč v iOS Keychain? | **A: privátní klíč `kSecClassKey` (tag = alias) + metadatová `kSecClassGenericPassword` (service podle prostředí, account = alias, generic = instalace, data = DER)** · B: identita (`SecItemAdd` identity = certifikát + klíč), metadata stejně zvlášť · C: klíč jako bajty v `kSecClassGenericPassword`, při každém podpisu `SecKeyCreateWithData` |
| **C3** | Co s certifikátem neznámého vydavatele (bez znaku testu, root ani SubCA nejsou známé) při importu do produkční DB? | **A: odmítnout s textem „aktualizujte aplikaci“** · B: varování a výslovné potvrzení (jako neznámé OID) |
| **C4** | Má PR 4 rozšířit diagnostickou obrazovku (debug)? | **A: ano – N-4 verdikt pro obě prostředí, uložení klíče do úložiště PG a podpis uloženým klíčem i po restartu (ověření iOS Keychain a S6)** · B: jen parser a N-4 v paměti, perzistence se ověří až s onboardingem (fáze 4) |
| **C5** | Jak PR 4 spustí frontu po aktivaci certifikátu (`zpracuj(CERTIFIKAT)`, D2)? | **A: háček no-op v PR 4, zapojí PR 6 (PR 4 nezávislý na pořadí)** · B: PR 4 až po merge PR 6 a volá frontu přímo |
| **C6** | Smí do testů v gitu veřejné CA certifikáty EET (DER z eet.gov.cz) a syntetické leaf certifikáty ze skriptu? | **A: ano, jako base64 konstanty v testech (CA veřejné; syntetické bez klíčů CA; žádný `.p12` ani privátní klíč)** · B: CA načítat z `docs/zdroje` přes Gradle (v CI se testy N-4 se skutečnými CA vynechají) · C: jen syntetické certifikáty, skutečné konstanty ověřit ručně |

**Zdůvodnění:**

- **C1 A:** invarianty (N13, jeden aktivní, nikdy nepřepsat, úklid jen aliasů z DB, audit v transakci) jsou na jednom místě s testy na JVM. Odpovídá `16` 3.2 (`core.konfigurace`, import certifikátu).
- **C2 A:** jediná varianta, která splní `service` podle prostředí (bz 6b) i `generic` = instalace (K2 A). Klíč nikdy neprochází haldou Kotlinu jako bajty. B svazuje certifikát s Keychainem, což je dublování DB podle [F7]. C má bajty klíče v haldě při každém podpisu.
- **C3 A:** fail-closed. Produkční certifikáty vydává jen CA EET, nová SubCA pod známým rootem projde. B by dovolila omylem importovat cizí certifikát, který FS odmítne kódem 4.
- **C4 A:** bez onboardingu (fáze 4) jinak nejde ověřit perzistenci Keychainu ani S6 na zařízení. Diagnostika je jen v debug.
- **C5 A:** PR 4 je hotový nezávisle; zapojení je jeden řádek v PR 6.
- **C6 A:** leaf PG certifikáty už v gitu jsou (`FsVzory`). CA certifikáty jsou veřejné. Testy N-4 se skutečnými konstantami tak poběží v CI.

**Bez otázky [D]:**

- RSA 2048–4096;
- limit `.p12` 64 KiB;
- fallback AKI jen bez řetězce;
- `HESLO_NEBO_SOUBOR` na Androidu;
- Android 31/32 → `PODPIS`;
- audit v transakci;
- `BRZY_KONCI` 21 dní;
- `P12Loader` jen pro testy a diagnostiku;
- nové CI pravidlo;
- úklid aliasů jen z DB.

**Rozhodnuto jinde [R]:**

- EIČ jen varování (`16` 5.10 krok 2);
- smazání starého aliasu po commitu (krok 7);
- prostředí podle vydavatele, OID doplňkově (N-4);
- `UlozisteKlicu` podle [F7].

---

## 13. Dopady na dokumenty (pro dokumentaristu, po schválení; soubory teď neměnit)

| Soubor | Změna |
|---|---|
| `docs/00` | řádek `31` |
| `docs/12` fáze 3 | řádek PR 4: odkaz `31`, výjimka z brány S1–S5 (kap. 10.3), pořadí vůči PR 6/7; fáze 4 onboarding: UI importu podle `ImportVysledek` (kap. 7), texty potvrzení; fáze 4: úklid osiřelých klíčů; fáze 5: ověřit na iPhonu exportovatelnost klíče (kap. 4.3) |
| `docs/16` | kap. 0 (v3.9/3.10 podle pořadí s `28`): PR 4; kap. 3.4: `SpravaKlicu`; kap. 4.3 `certifikat`: popis plnění sloupců (kap. 5.4); kap. 5.10: krok 8 uvnitř transakce [ODCHYLKA], pořadí root → SubCA → AKI, rozhodovací tabulka `31` 3.3, iOS rozložení Keychain; kap. 9 řádek PR 4 → `31` kap. 8; kap. 10 E7, E9 = HOTOVO po merge; kap. 11: riziko exportu klíče na iOS, osiřelé klíče |
| `docs/28` | kap. 2.2 (b): `kSecAttrService` jen na metadatové položce, klíč oddělen tagem s prefixem prostředí (`31` 0.5 bod 1); kap. 7.3/5.2: `ZmenaCertifikatu` z háčku, `KLIC_OBNOVEN` → `uvolnitBlokaci(PODPIS)` |
| `docs/24` | kap. 2.2 a 14: `kSecAttrGeneric` = instalace na metadatové položce `kSecClassGenericPassword` (ne na certifikátu); PR 7 volá `KlicoveUloziste.existuje` a `aktualizujInstalaci` po `novaInstalace` |
| `docs/17` | kap. 3: klíč se nikdy nepřepisuje, podpis kontroluje shodu veřejného klíče s DER z DB; kap. 6: pořadí znaků prostředí (root → SubCA → AKI), neznámý vydavatel v produkci odmítnut [C3] → `31` |
| `docs/02` | kap. 2.5: varianty chyb hesla podle platformy; kap. 4.2: import do AKS bez přepisu (`containsAlias`), API 31–32 bez přechodných chyb; nová kap. 4.2a iOS (Keychain podle `31` 4.3); kap. 2.1: odkaz na `ZnameCa` + `ZnameCaTest` |
| `docs/09` | kap. 1: S2/S3/S8 doplnit o diagnostiku 3–4 (`31` 6.2); S6 přes diagnostiku 1 v debug; kap. 7a: „platnost do: ?“ vyřešeno v PR 4 |
| `docs/08` | Omezení iOS bod 3: softwarový klíč RSA nejde zaručeně označit jako neexportovatelný |
| `docs/11` | `:eet:connectedAndroidDeviceTest`, `kontrola-klice.sh`, `gen_test_certs.py`, ruční checklist `31` 8.4 |
| `docs/30` | `eet` má device testy; Keychain v `iosSimulatorArm64Test` (výsledek R2) |
| `docs/25` kap. 17 | řádek PR 4 odškrtnout po merge (limit DER, EIČ) |
| `docs/20` kap. 3.3 | `KLIC_CHYBI` i při neshodě veřejného klíče (`puvod = spkiNesouhlasi`) |
| `CLAUDE.md` | nic (pravidla platí); případně jen tabulka modulů: `KlicoveUloziste`, parser DER – rozhodne řídicí session |

---

## 14. Požadavky na další PR

| PR | Požadavek |
|---|---|
| schémový PR (F8) nebo samostatně před zmrazením v1 | volitelná pojistka U5: trigger `certifikat_aktivace_audit` – `aktivni 0 → 1` jen tehdy, když posledním záznamem `udalost` je `CERTIFIKAT_AKTIVACE` s `detail` začínajícím `id=<new.id>;` (vzor `pokladna_z_audit`); trigger detailu auditu certifikátu (formát kap. 5.5) |
| PR 6 | háček podle kap. 5.7; `UlozisteKlicu` adaptér = `KlicoveUloziste::podepisovac`; nepoužívat `Certifikat.aktivni` z PR 4 (neexistuje) |
| PR 7 | DI: `SpravaKlicuPlatforma`, `spravaCertifikatu(klice)`, `UlozisteKlicu`; `ZarizeniTrezor.existujeAlias` = `KlicoveUloziste.existuje(prostredi z prefixu, alias, instalace)`; po `novaInstalace` (`VolbaZ.poCommitu`) `aktualizujInstalaci` pro aktivní alias (iOS); `ZarizeniTrezorKontrakt` s položkami z kap. 4.3 |
| fáze 4 | UI importu (soubor, heslo, `VyzadujePotvrzeni`, texty chyb kap. 7), varování `BRZY_KONCI`, úklid osiřelých klíčů (`seznam` − aliasy všech DB prostředí, jen se zdravou DB a bez odložených DB), smazání DB `JEN_OVERENI` i s klíči |
| fáze 5 | obnova přes API CA EET použije `importuj` (nový `.p12` z `Pkcs12DTO`), `OvereniPodpisuRsa` pro ověření odpovědi FS; fyzický iPhone S8 |
