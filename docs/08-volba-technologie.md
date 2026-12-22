# 08 – Volba technologie: Kotlin Multiplatform + Compose Multiplatform (ADR)

**Stav:** přijato 7. 12. 2026. **Nahrazuje:** rozhodnutí „nativní Kotlin jen pro Android“ (06, verze 0.1).

## Kontext

Aplikace má běžet na Androidu i iPhonu. Rozhodují schopnosti:

- tisk na Bluetooth termotiskárnu,
- e-mail a sdílení PDF,
- HTTPS/SOAP,
- podpis RSA-SHA256 klíčem z legacy `.p12` uloženým bezpečně v zařízení,
- offline fronta.

Většina těchto věcí je „nativní práce“ v každé technologii. Dosavadní kód (PoC) nikdy neběžel, takže neovlivňoval volbu.

## Rozhodnutí

**Kotlin Multiplatform (KMP) + Compose Multiplatform (CMP)**, jeden kód pro Android i iOS:

- **Logika EET, model, kanonická serializace, SHA-256 a parser** jsou v `commonMain`, testují se na JVM i iOS.
- **Platformní API** (AndroidKeyStore, Security.framework, CoreBluetooth přes Kable) se volají přímo z Kotlinu (`expect/actual`). Žádné mosty přes Swift.
- **UI** je sdílené v Compose Multiplatform (iOS stabilní od CMP 1.8.0, 5/2025).

## Zvažované varianty

| Varianta | Proč ne |
|---|---|
| Flutter | víc hotových balíčků pro tisk, ale bezpečné klíče (Keystore/Keychain) by stejně vyžadovaly nativní kód v Kotlinu + Swiftu; Epson/Star jen komunitní wrappery |
| React Native | oficiální SDK Star, ale slabší kryptografie (p12 jen přes JS) |
| 2× nativně (Kotlin + Swift) | dvojí práce na UI i logice |
| .NET MAUI | hlášený problém s RC2 PKCS#12 na Androidu, slabý ekosystém BT tisku |
| PWA | Safari na iOS neumí Web Bluetooth → žádný tisk |

## Omezení iOS (platí pro jakoukoli technologii)

1. **Tisk:** iPhone neumí klasický Bluetooth SPP bez MFi, proto na iPhonu jen **BLE** (ESC/POS přes GATT). Android navíc podporuje SPP (`47`). Referenční tiskárna je dual mode, ověří se obě cesty.
2. **Práce na pozadí:** BGTaskScheduler nic nezaručuje. Fronta EET se dosílá hlavně při běžící aplikaci (na stánku běží stále), při spuštění a při uzávěrce. Upozornění na neodeslané tržby. BG task (`BGAppRefreshTask`, ≈ 25 s) může běžet se zamčeným telefonem: dostupnost DB a klíče se zjišťuje **sondou skutečného přístupu** (ne `isProtectedDataAvailable`); před prvním odemčením po restartu vrátí otevření DB `NedostupnaDoOdemceni` a task skončí bez chyby, nic se nezakládá ani nepřejmenovává (`16` kap. 3.5, 5.12).
3. **Klíč certifikátu:** Secure Enclave umí jen EC P-256. RSA klíč EET bude v Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, R19), aby doslání fungovalo i se zamčeným telefonem po prvním odemčení. Soubory DB s ochranou `CompleteUntilFirstUserAuthentication`.
4. **HTTP/1.1:** rozhraní EET vyžaduje HTTP/1.1, Darwin engine (URLSession) ho vynutit neumí a může vyjednat HTTP/2 přes ALPN. Ověřeno 12. 12. 2026 (`09` S9): PG i produkce ALPN nevyjednaly (HTTP/1.1), `Alt-Svc` produkce neověřeno. Ktor Darwin hlásí verzi natvrdo HTTP/1.1, proto `SurovaOdpoved.verze` je na iOS `null`; zopakovat před ostrým provozem. CIO na iOS nemá TLS. Dotaz na FS (`16` kap. 15 dotaz 6). Dále: iOS zopakuje POST po 401 `Negotiate` (CFNetwork, bez dotazu delegáta), přijaté riziko (`19` kap. 0b); HTTP výzvy Basic/Digest/NTLM ruší `handleChallenge`.
5. **Air Bank přes notifikace** jen na Androidu: iOS nedovolí číst notifikace jiných aplikací.
6. **Distribuce:** Mac + Xcode. Zdarma s podpisem na 7 dní, za 99 USD/rok TestFlight a App Store.

## Stack (verze k 12/2026, podle oficiální šablony JetBrains KMP-App-Template)

| Oblast | Volba |
|---|---|
| Jazyk / build | Kotlin 2.4.21, Gradle 9.6.1, AGP 9.1.1 (`com.android.kotlin.multiplatform.library`) |
| UI | Compose Multiplatform 1.11.1, Material 3 |
| HTTP | Ktor 3.5.1 (OkHttp / Darwin) |
| BLE | Kable 0.46.0 (JuulLabs, Apache-2.0), postavená Kotlinem 2.4.21; 0.46.1 je postavená Kotlinem 2.5 a na iOS se s Kotlinem 2.4 nenačte. Kable tranzitivně zvedá `kotlin-stdlib` na 2.4.21; iOS link zatím neověřen (chybí Xcode). |
| Soubory | FileKit 0.15.0 (0.16+ vyžaduje CMP 1.12) |
| Čas, SHA-256, XML odpovědí | vlastní implementace v `commonMain` bez závislostí (ověřeno proti IANA tz a hashlib) |
| DB | **SQLite přes SQLDelight 2.4.x** (rozhodnuto 11. 12. 2026), dialekt `sqlite-3-30` (nejnižší společný: Android 12 má SQLite 3.32; podpora v 2.4.x k ověření), modul `core` (`16`) |
| Android | minSdk 31 (Android 12), compile/target 37 |
| iOS | deployment target 16.0 |

## Struktura repozitáře

```
eet/         KMP knihovna: EET jádro (common + android/ios/jvm actual)
core/        KMP: doména a data bez Compose (SQLDelight, fronta EET, číselná řada), fáze 2
shared/      KMP: sdílená aplikace (Compose UI, tisk, výběr souborů), iOS framework „Shared“
androidApp/  Android aplikace (MainActivity, oprávnění)
iosApp/      Xcode projekt (SwiftUI obal nad Compose)
```

## Důsledky

- Gradle wrapper je potřeba vygenerovat Gradlem 9.6.1 (`gradle wrapper --gradle-version 9.6.1`).
- iOS build jen na Macu. CI má macOS job.
- Platformní kód (`expect/actual`) držet malý a dobře testovaný ověřovacími prototypy na skutečných zařízeních.
