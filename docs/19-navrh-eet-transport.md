# 19 – Návrh: transport EET (PR 3c `fix/eet-transport`, E6)

**Verze 2, 12. 12. 2026 – SCHVÁLENO autorem 12. 12. 2026, implementováno 12. 12. 2026 (PR 3c; odchylky a zjištění v kap. 0b):** O1 A (nepinovat), brána B-2 ve 3 vrstvách (kap. 3.7), O2 A (pořadí 3a → 3c → 3b), O3–O11 podle doporučení v kap. 9; v2 bez dalšího kola review, kontrola až nad diffem implementace. Implementace až po merge PR 3a do `main`. Text níže je schválený návrh; kde implementace odchylně, platí kap. 0b. Verze 2 zapracovává 2. kolo review (`oponent` O-1 až O-11, `bezpecak` B-1 až B-11). Změny oproti v1 jsou v kap. 0.

Rozsah: nález E6 z `16` kap. 10. Jde o konfiguraci HTTP klienta (OkHttp na Androidu a JVM, Darwin na iOS), limit těla odpovědi a ochranu před opakováním POST a přesměrováním. Rozhraní 3b ↔ 3c vychází z návrhu PR 3b (`20`), odchylky jsou zdůvodněné v kap. 3.4.

Závazný rámec:

- `CLAUDE.md` (EET – pravidla), `17` kap. 2, `01` kap. 2;
- `02` kap. 1.2–1.3:
  - TLS 1.2+ a HTTP/1.1;
  - DNS a TTL;
  - nepinovat leaf ani SPKI;
  - EV DigiCert, certifikát se může kdykoli změnit;
  - při útoku FS neodpoví;
- `16` kap. 5.2, 5.7, 5.11, 10, 11;
- `18` kap. 2 (`EetResult`, `TELO_PRILIS_VELKE`, `REDIRECT`), 3.0, 3.7, 8.

Omezení:

- 3c nesahá na `EetClient.kt`, soubory PR 3a ani `core/`;
- bez nových závislostí, `eet/commonMain` bez JVM API;
- veřejná signatura `defaultHttpClient()` se nemění;
- spike v `shared` se nemění.

---

## 0. Změny ve v2

- **POST bez follow-up v OkHttp (B-1):**
  - OkHttp zopakuje POST při 503 + `Retry-After: 0` bez ohledu na `retryOnConnectionFailure`; 408, 401 a 407 také vedou na follow-up (F18);
  - tělo se proto na OkHttp posílá jako **jednorázové** (`isOneShot`, kap. 3.4);
  - `authenticator` a `proxyAuthenticator` jsou `NONE`;
  - nové testy na drátě (T13).
- **Rozhraní pro 3b:**
  - `posliSoap(prostredi: EetEnvironment, telo: ByteArray)`: posílají se přesně podepsané bajty (O-5) a hosty určuje enum (B-9);
  - testy používají interní `posliSoapNa(url, …)` (O-6).
- **Ukončení výjimkou (O-3, B-7):** `PrilisVelke`, zkratka přes `Content-Length` a 3xx ukončí `execute { }` interní výjimkou. Ta zruší OkHttp call nebo Darwin task. Normální návrat by čekal na writer, a pokud server zmlkne, skončil by `TIMEOUT`.
- **3xx (O-8):** tělo se nečte, výsledek je `Telo("")`, ze kterého parser 3a vrátí `REDIRECT`.
- **`verze` (O-1, B-5):**
  - na iOS je `null`, protože Ktor Darwin hlásí natvrdo HTTP/1.1 (F17);
  - O3 se ověří jen přes ALPN (curl, openssl, `CFNETWORK_DIAGNOSTICS`), jen lokálně, a kontroluje se i `Alt-Svc` (h3).
- **iOS `HTTPMaximumConnectionsPerHost` (O-4):** zůstává výchozí. Hodnota 1 jen serializovala požadavky, takže první pokus prodeje by čekal za dosláním (O9).
- **Source set `okhttp` (O-2):** přes `applyDefaultHierarchyTemplate` s `group("okhttp")` jako povinná podoba, ne přes `dependsOn` (kap. 3.1).
- **Brána ostrého provozu v kódu (B-2):** konstanta `OVERENI_PODPISU_ODPOVEDI = false`. `posliSoap` (poslední obrana) i 3b/`core` (dříve) odmítnou `PRODUKCE` (kap. 3.7).
- **Fáze 5 (B-4):** požadavky na ověření podpisu odpovědi jsou v kap. 4 a v dopadech.
- **Zbytková rizika (B-3):** podvrhnutelné záporné odpovědi, revokace, VPN a proxy, HTTP/3 (kap. 6).
- **Zakázané pluginy (B-6, O-10):**
  - seznam doplněn;
  - spolehlivá je jen varianta O3 A (veřejné API bez `HttpClient`);
  - F6 doplněno o `DefaultTransformers`, `HttpPlainText` a validaci.
- **Drobnosti:**
  - `MAX_MEZNI_DOBA_MS` a `POJISTKA_S` výslovně v kap. 3.2;
  - `transactionId` se v 3c ořízne na 128 znaků;
  - `Telo.toString()` bez těla (O-9, B-8);
  - `fastFallback` (O-7);
  - T4 doplněno o surrogát a overlong (B-11);
  - testy T2, T5, T6, T10 a T13 přepracovány (O-6), přibyl test gzip bomby.
- **Návaznost na 3b (session 3b):**
  - `defaultHttpClient()` zůstává v 3c veřejné; na `internal` ho změní 3b v jednom kroku spolu s `api` → `implementation`;
  - 3b uvnitř `withTimeoutOrNull` volá jen `posliSoap`;
  - nový test T9a (`POJISTKA_MS > MAX_MEZNI_DOBA_MS`);
  - podrobně v kap. 8.
- **Nové otázky:** O9 (spojení na iOS), O10 (`Accept-Encoding`), O11 (kontrola https a hostu). CT a EV kontrola zamítnuty (kap. 4).
- **Pokyn pro kodera a testera:** Gradle jen přes `tools/claude/gradle.sh`, **nikdy `./gradlew --stop`, `pkill java` ani nic, co zastaví daemony** (sdílí je víc sessions), viz kap. 7.

---

## 0b. Stav implementace a odchylky (12. 12. 2026)

Implementováno v PR 3c (větev `fix/eet-transport`). Nad schváleným návrhem platí:

1. **iOS `handleChallenge` (odchylka od kap. 3.3, F10, 5):** Darwin po 401 s výzvou Basic/Digest/NTLM zopakoval POST (porušení „jeden POST“). Autor schválil `rozhodniVyzvu`/`eetVyzva` v `EetDarwin.kt`:
   - `ServerTrust` a `ClientCertificate` → `PerformDefaultHandling` (TLS vrstva; `ClientCertificate` jako `ServerTrust`, FS klientský certifikát nežádá);
   - HTTP výzvy a neznámé → `Cancel` → `DarwinHttpRequestException` −999 → v 3b `Nedoruceno(SIT)`;
   - Android: 401 → `Telo(401)` → parser (bez follow-up, `Authenticator.NONE`).
2. **401 `Negotiate` na iOS (zbytkové riziko, kap. 6):** CFNetwork zopakuje POST bez dotazu delegáta, `handleChallenge` nepomůže. `HTTPBodyStream` by vedl na visící task, vlastní delegát by obešel Ktor. **Autor přijal jako známé riziko** (FS Negotiate neposílá); hlídač je test `znamaChyba401NegotiatePosilaPostDvakrat` (selže, až se chování změní).
3. **F19 se nepotvrdilo** na OkHttp 5.3.2 / Ktor 3.5.1 (koder ověřil: čekání na writer po normálním návratu z `execute { }` nenastalo). **F19: neověřeno pro OkHttp.** Ukončení výjimkou (`Ukonceno`) zůstává jako neškodná obrana.
4. **Nová `internal expect fun verzeProtokolu(odpoved): String?`:** OkHttp `"HTTP/1.1"`, Darwin `null` (F17).
5. **Gzip na Darwinu:** Ktor Darwin 3.5.1 (`dropCompressionHeaders`) odstraní `Content-Encoding` i `Content-Length`. Zkratka přes `Content-Length` se u gzip neuplatní, limit platí na dekomprimované bajty. Hlídá test `gzipHlavickyVKtoruDarwin`.
6. **O3 (HTTP/1.1 na iOS) – ověřeno kontrolorem EET 12. 12. 2026** (`openssl s_client -alpn h2,http/1.1`, `curl --http2`): PG i produkce TLSv1.3, „No ALPN negotiated“; curl na PG HTTP/1.1; PG bez `Alt-Svc`. Produkce na GET neodpověděla → **`Alt-Svc` produkce neověřeno**. Server `CertificateRequest` neposílá (oponent, `openssl -msg`). **O3 lze uzavřít variantou A s podmínkou zopakovat kontrolu ALPN/`Alt-Svc` před ostrým provozem** (fáze 6).
7. **Ověření proti PG:** `PlaygroundIT` (JVM) 3/3, včetně nového `transportPosliSoapNaPlayground` (`posliSoap(PLAYGROUND)` → `Telo` 200, verze HTTP/1.1, `Prijato` s POK `-ff`) a starých testů přes `EetClient` s novou konfigurací enginu.
8. **Brána B-2 je tvrdá i pro ověřovací mód** (autor schválil ve 3b jako O14 = A): v release nejde do fáze 5 ani test spojení v onboardingu. Fáze 5 musí počítat s ověřením produkční odpovědi až po přepnutí brány (nález kontrolora EET 1).
9. **Bezpečnost (bezpecak, info):** `MODERN_TLS` obsahuje i slabší sady (CBC-SHA1, RSA bez FS, 3DES). Volitelně `RESTRICTED_TLS` po ověření sad s FS (testssl) na PG i produkci. EV kontrola vědomě neprovedena (kap. 4).
10. **Pro 3b (převzato v `20`):** odstranění `EetClient`, −999 → `SIT`, `defaultHttpClient()` → `internal`, `api` → `implementation`.
11. **Nepokryto, ruční S-testy:** viz `09` kap. 1a (S10) a seznam v kap. 10.
12. **Ktor 3.6.3 / OkHttp 5.5.1 (25. 12. 2026):** fakta kap. 1 (ověřená na 3.5.1 / 5.3.2) zůstávají jako historie. Diff zdrojů enginů 3.5.1 → 3.6.3: Darwin (`KtorNSURLSessionDelegate`, `DarwinClientEngine`, `DarwinTaskHandler`, `DarwinSession`) beze změny, tedy i F17 a bod 5; OkHttp engine: `body.close()` asynchronně na dispatcheru enginu, u HEAD/1xx/204/304 prázdné tělo, přepsané čtení do kanálu (KTOR-9870), `Proxy-Authorization` se na https neposílá, zrušené volání → `IOException("Canceled")` (v odesílači `SIT`; dosažitelné jen pojistkou `callTimeout` 30 s, mimo mezní dobu). `MODERN_TLS` v OkHttp 5.5.1 obsahově stejný jako 5.3.2. Ktor 3.6.1 opravil KTOR-9943 (`execute` může viset, když blok opustí tělo) – obrana `Ukonceno` (bod 3) zůstává. Core (F6, F8: `HttpClient`, `SaveBody`, `HttpStatement`) se nediffoval, kryjí ho testy na skutečném OkHttp (`hraniceLimituNaOkHttp`, `velkeTeloATichoSkonciRychle`, `defaultHttpClientBezZakazanychPluginu`). Nově `useknuteTeloJeSit` (useknuté tělo s FIN/RST i chunked → `SIT`, KTOR-6905) a kontrola verzí TLS v `MODERN_TLS`.

---

## 1. Ověřená fakta (12. 12. 2026)

Zdroje: Ktor `3.5.1` (`https://github.com/ktorio/ktor/blob/3.5.1/…`) a OkHttp **5.3.2** (`ktor-client-okhttp-jvm-3.5.1.pom` ř. 47–49). Fakta F17–F19 doložili oponent a bezpecak ve 2. kole.

| # | Fakt | Zdroj | Dopad |
|---|---|---|---|
| F1 | Ktor OkHttp: výchozí `config = { followRedirects(false); followSslRedirects(false); retryOnConnectionFailure(true) }`, `config { }` se řetězí za ni | `ktor-client-okhttp/jvm/.../OkHttpConfig.kt` ř. 17–22, 81–87 | `retryOnConnectionFailure(false)` nastavit v `engine { config { } }` |
| F2 | `createOkHttpClient`: `(preconfigured ?: prototyp).newBuilder()` → `apply(config.config)` → timeouty z `HttpTimeout` | `OkHttpEngine.kt` ř. 149–161 | `preconfigured` by Ktor přepsal; nepoužívat |
| F3 | `HttpTimeout` u OkHttp nastavuje jen connect, read a write, `callTimeout` ne; klienti se kešují podle timeoutu | `OkHttpEngine.kt` ř. 66–67, 247–257 | `HttpTimeout` neinstalovat |
| F4 | Výchozí OkHttp: connect, read a write 10 s; `callTimeout` 0; `[MODERN_TLS, CLEARTEXT]`; pool 5 spojení / 5 min | OkHttp `OkHttpClient.Builder` 5.x | read 10 s by zkracoval mezní dobu |
| F5 | `MODERN_TLS` = TLS 1.3 + 1.2; `CLEARTEXT` = bez TLS | `okhttp3/ConnectionSpec.kt` ř. 358–363, 380 | TLS 1.2+ a zákaz `http://` |
| F6 | `HttpClient` vždy instaluje `HttpRequestLifecycle`, `BodyProgress`, `SaveBody`, `DefaultTransformers`, `HttpSend`, `HttpCallValidator`, `HttpPlainText` a výchozí validaci odpovědi (jen s `expectSuccess`); `HttpRedirect` jen při `followRedirects`. `HttpRequestRetry` ani `Logging` ne. | `ktor-client-core/.../HttpClient.kt`, `init` | `followRedirects = false` odstraní `HttpRedirect` |
| F7 | `HttpRedirect` sleduje jen GET a HEAD (`checkHttpMethod = true`) | `plugins/HttpRedirect.kt` ř. 17, 39, 109–116 | POST se nenásleduje ani dnes (T5 je regresní test) |
| F8 | `SaveBody` načte u `client.post()` celé tělo do paměti; jediná cesta je `prepareRequest(…).execute { }` | `plugins/SaveBody.kt` ř. 34–54, 134–142 | limit musí běžet uvnitř `execute { }` |
| F9 | Darwin: `defaultSessionConfiguration()`, `setHTTPCookieStorage(null)`, `sessionConfig` se aplikuje jako poslední, background session se nevytváří | `ktor-client-darwin/.../internal/DarwinSession.kt` ř. 86–104 | `URLCache` vypnout v `configureSession` |
| F10 | Darwin redirect: `completionHandler(null)`; TLS bez `handleChallenge` = `PerformDefaultHandling`; **HTTP výzva 401 bez `handleChallenge` → Darwin zopakuje POST** (zjištěno v implementaci, kap. 0b bod 1) | `KtorNSURLSessionDelegate.kt` ř. 139–147, 154–171 | redirect se nenásleduje |
| F11 | Darwin z `HttpTimeout` mapuje jen `socketTimeout` → `timeoutInterval`; výchozí request 60 s, resource 7 dní | `darwin/TimeoutUtils.kt` ř. 14–23; Apple `URLSessionConfiguration` | pojistku nastavit v session i v požadavku |
| F12 | Ktor CIO na Kotlin/Native nemá TLS | kotlinlang Slack (JetBrains), viz kap. 11 | CIO pro iOS odpadá |
| F13 | `PLUGIN_INSTALLED_LIST` je `internal`; veřejné je jen `pluginOrNull` | `plugins/HttpClientPlugin.kt` ř. 11, 46 | `Logging` a interceptory nejde v `eet` zjistit |
| F14 | Android (targetSdk ≥ 24) důvěřuje jen systémovým CA; od API 28 bez cleartext; OkHttp respektuje NSC | developer.android.com/privacy-and-security/security-config | 3c v enginu nic nevynucuje, NSC dodá PR 7 |
| F15 | iOS: uživatelská CA s „plnou důvěrou“ platí i pro NSURLSession/ATS; API k odlišení od systémové kotvy neexistuje | support.apple.com/en-us/102390 | detekce nejde |
| F16 | NSURLSession vyjednává h2 přes ALPN, veřejné API k vypnutí není | Apple URL Loading System | O3 trvá |
| F17 | Ktor Darwin hlásí `HttpProtocolVersion.HTTP_1_1` natvrdo; tělo jde přes `Channel.UNLIMITED` | `ktor-client-darwin/.../DarwinTaskHandler.kt` ř. 94, 31 (oponent, bezpecak) | `verze` na iOS = `null`; buffer bez zpětného tlaku do zrušení tasku |
| F18 | OkHttp `RetryAndFollowUpInterceptor.followUpRequest` zopakuje POST při 503 + `Retry-After: 0` nezávisle na `retryOnConnectionFailure`; 408 jen s ním; 401 a 407 přes autentikátor. Výjimka je jednorázové tělo (`isOneShot`). Ktor `ByteArrayContent`/`TextContent` → `toRequestBody` jednorázové není, `WriteChannelContent` → `StreamRequestBody` ano. | OkHttp 5.3.2 `RetryAndFollowUpInterceptor.kt`; Ktor `OkHttpEngine.kt` ř. 212–243 (bezpecak) | jednorázové tělo na OkHttp, `authenticator = NONE` |
| F19 | **(neověřeno pro OkHttp 5.3.2 / Ktor 3.5.1, kap. 0b bod 3)** Normální návrat z `execute { }` → `cleanup(null)` → `job.complete()` + `join()` čeká na writer. OkHttp blokuje v `source.read`, Darwin ruší task jen s `cause != null`. | `HttpStatement.kt`, `OkHttpEngine.kt` ř. 166–183 (oponent) | předčasné ukončení jen výjimkou |

Neověřeno, ověří S-test (kap. 7):

- zda CFNetwork tiše zopakuje POST na zastaralém spojení;
- zda NSURLSession respektuje `Accept-Encoding` nastavené aplikací (O10).

---

## 2. Rozsah

**V 3c:**

1. konfigurace `defaultHttpClient()` po platformách;
2. `posliSoap` s limitem těla;
3. `zakazanePluginy()`;
4. konstanta brány `OVERENI_PODPISU_ODPOVEDI`;
5. testy.

**Mimo 3c:**

| Co | Kam |
|---|---|
| `withTimeoutOrNull`, mapování na `EetResult`, podpis, `EetOdesilac` bez `HttpClient` ve veřejném API, kontrola brány při vytvoření | 3b |
| kontrola brány při aktivaci produkční DB, UX zásahu (B-3) | `core` (PR 6), `shared` (fáze 4) |
| NSC, manifest, ATS, CI kontrola konfigurace | PR 7 |
| ověření podpisu odpovědi FS (podle kap. 4) | fáze 5 |
| mezní doba v Nastavení 2–20 s | fáze 4 |

---

## 3. Návrh

### 3.1 Soubory a source set

| Soubor | Obsah |
|---|---|
| `eet/src/commonMain/kotlin/cz/ok3nko/eet/transport/EetTransport.kt` (nový) | konstanty, `eetZaklad()`, `SurovaOdpoved`, `posliSoap`, `posliSoapNa`, `zakazanePluginy()` |
| `…/transport/JednorazoveTelo.kt` (`expect`) a `actual` v `okhttpMain` a `iosMain` | tělo požadavku podle enginu (kap. 3.4) |
| `eet/src/okhttpMain/kotlin/cz/ok3nko/eet/transport/EetOkHttp.kt` (nový) | `OkHttpClient.Builder.eetOkHttp()` |
| `eet/src/iosMain/kotlin/cz/ok3nko/eet/transport/EetDarwin.kt` (nový) | `NSURLSessionConfiguration.eetDarwin()` |
| `Platform.{android,jvm,ios}.kt` | jen tělo `defaultHttpClient()` |
| `eet/build.gradle.kts` | source set `okhttp` a přesun `ktor-client-okhttp` do `okhttpMain`, žádná nová závislost |

**Povinná podoba source setu** (O-2, ověřeno buildem oponentem). `dependsOn` vypne výchozí šablonu hierarchie a `iosMain` by se nepřekládal. `withAndroidTarget()` neodpovídá AGP 9 `android {}`.

```kotlin
applyDefaultHierarchyTemplate {
    common { group("okhttp") { withCompilations { it.target.platformType in setOf(KotlinPlatformType.jvm, KotlinPlatformType.androidJvm) } } }
}
// okhttpMain.dependencies { implementation(libs.ktor.client.okhttp) }  (místo androidMain + jvmMain)
```

Kontrola: build bez varování „Unused Kotlin Source Sets“ a „Default Kotlin Hierarchy Template Not Applied“.

### 3.2 Konstanty a společný základ (`commonMain`)

```kotlin
internal const val MAX_TELO_BAJTU = 65_536            // parser 3a: > 65 536 znaků (obrana do hloubky)
const val MAX_MEZNI_DOBA_MS = 20_000L                 // veřejné: 3b require, core a Nastavení (O6)
internal const val POJISTKA_MS = 30_000L              // > MAX_MEZNI_DOBA_MS
internal const val POJISTKA_S = 30.0                  // Darwin (sekundy)
internal const val MAX_TRANSACTION_ID = 128           // ořez už v 3c, očištění 3a (64) dělá 3b
const val OVERENI_PODPISU_ODPOVEDI = false            // brána ostrého provozu (kap. 3.7); přepne PR fáze 5

internal fun HttpClientConfig<*>.eetZaklad() {
    followRedirects = false   // odinstaluje HttpRedirect
    expectSuccess = false     // 4xx/5xx nejsou výjimka (18 kap. 3.7)
    // žádné install(...)
}
```

### 3.3 Engine

**OkHttp (Android a JVM):**

```kotlin
internal fun OkHttpClient.Builder.eetOkHttp(): OkHttpClient.Builder = apply {
    followRedirects(false); followSslRedirects(false)
    retryOnConnectionFailure(false)                         // F1; 408 a obnova spojení
    authenticator(Authenticator.NONE); proxyAuthenticator(Authenticator.NONE)   // 401/407 bez follow-up (F18)
    protocols(listOf(Protocol.HTTP_1_1))
    connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
    connectTimeout/readTimeout/writeTimeout/callTimeout(POJISTKA_MS, MILLISECONDS)
    connectionPool(ConnectionPool(0, 1, SECONDS))           // bez reuse (O4)
    fastFallback(true)                                      // víc IP z DNS (O-7), výchozí, výslovně
    cache(null); cookieJar(CookieJar.NO_COOKIES)
    // NIKDY: sslSocketFactory, hostnameVerifier, certificatePinner, dns, interceptory
}
actual fun defaultHttpClient() = HttpClient(OkHttp) { eetZaklad(); engine { config { eetOkHttp() } } }
```

Proti 503 + `Retry-After: 0` chrání jednorázové tělo (kap. 3.4). Síťový interceptor, který by mazal `Retry-After`, se nepoužije, protože by šel proti zásadě „žádné interceptory“.

**Darwin (iOS):**

```kotlin
internal fun NSURLSessionConfiguration.eetDarwin() {
    URLCache = null; requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData
    HTTPCookieStorage = null; HTTPShouldSetCookies = false; URLCredentialStorage = null
    timeoutIntervalForRequest = POJISTKA_S; timeoutIntervalForResource = POJISTKA_S
    waitsForConnectivity = false
    allowsCellularAccess = true; allowsExpensiveNetworkAccess = true; allowsConstrainedNetworkAccess = true
    TLSMinimumSupportedProtocolVersion = tls_protocol_version_TLSv12
    HTTPShouldUsePipelining = false
    // HTTPMaximumConnectionsPerHost: výchozí (O9)
}
actual fun defaultHttpClient() = HttpClient(Darwin) {
    eetZaklad()
    engine { configureSession { eetDarwin() }; configureRequest { setTimeoutInterval(POJISTKA_S) } }
    // handleChallenge = rozhodniVyzvu (kap. 0b bod 1), bez usePreconfiguredSession
}
```

**DNS:** OkHttp bez poolu dělá nové spojení, a tedy i nový dotaz na systémový resolver (TTL), u každého POST. iOS spojení znovu používá (O9).

### 3.4 Výměna a limit těla (rozhraní pro 3b)

```kotlin
internal sealed interface SurovaOdpoved {
    val status: Int
    val transactionId: String?      // první hodnota hlavičky, ořez 128; očištění (3a, 64) dělá 3b
    val verze: String?              // "HTTP/1.1"/"HTTP/2.0" jen OkHttp; iOS null (F17)
    data class Telo(val text: String, …) : SurovaOdpoved { override fun toString() = "Telo(status, ${text.length} znaků)" }
    data class PrilisVelke(…) : SurovaOdpoved          // → Nedoruceno(TELO_PRILIS_VELKE)
    data class NeplatneKodovani(…) : SurovaOdpoved     // → Nedoruceno(NENI_XML)
}

/** Jeden POST bez opakování. Výjimky sítě propouští, CancellationException beze změny. */
internal suspend fun HttpClient.posliSoap(prostredi: EetEnvironment, telo: ByteArray, maxBajtu: Int = MAX_TELO_BAJTU): SurovaOdpoved
/** Jen pro posliSoap a testy (lokální server přes http). */
internal suspend fun HttpClient.posliSoapNa(url: Url, telo: ByteArray, maxBajtu: Int): SurovaOdpoved

internal expect fun jednorazoveTelo(bajty: ByteArray, typ: ContentType): OutgoingContent
//   okhttpMain: WriteChannelContent se známým contentLength → StreamRequestBody, isOneShot = true, Content-Length (ne chunked)
//   iosMain:    ByteArrayContent → NSData, Content-Length (WriteChannelContent by na Darwinu šel jako HTTPBodyStream = chunked)
```

```
posliSoap(prostredi, telo, max):
  check(prostredi != PRODUKCE || OVERENI_PODPISU_ODPOVEDI)   // brána (kap. 3.7), před jakýmkoli spojením
  posliSoapNa(Url(prostredi.endpoint), telo, max)            // https + host plynou z enumu (test T9)

posliSoapNa(url, telo, max):
  try {
    preparePost(url) { header("SOAPAction", …); setBody(jednorazoveTelo(telo, text/xml; charset=utf-8)) }
      .execute { r ->
        meta = (r.status.value, r.headers["X-Global-Transaction-Id"]?.take(128), verze)
        if r.status in 300..399 → throw Ukonceno(Telo("", meta))           // tělo se nečte (O-8), parser → REDIRECT
        if Content-Length > max && Content-Encoding chybí/identity → throw Ukonceno(PrilisVelke(meta))
        b = r.bodyAsChannel().prectiNejvys(max + 1)   // readAvailable do pole; po naplnění už nečeká
        if b.size > max → throw Ukonceno(PrilisVelke(meta))
        dekóduj UTF-8 striktně (bez BOM) → Telo | NeplatneKodovani          // tělo dočteno do EOF, normální návrat
      }
  } catch (u: Ukonceno) { u.vysledek }      // interní výjimka bez stack trace; cleanup(cause) zruší call/task (F19)
```

- **Chunked bez délky** pokrývá čtení s limitem `max + 1`. Kontrola `Content-Length` je jen zkratka.
- **Čtení bez Ktor `readRemaining(max)`:** ten po dosažení limitu na hranici bloku (prázdný buffer) ještě volá `awaitContent()` a čeká na další bajt nebo konec proudu. Při tichu serveru bez zavření spojení tak místo rychlého `PrilisVelke` vyprší mezní doba (3b → nedoručeno) nebo pojistka 30 s. Na Darwinu k tomu nestabilně vedl i souběh v getteru `readBuffer` (nestabilní `DarwinDratTest.velkeTeloATichoSkonciRychle`; pod zátěží CPU 13/3000 zaseknutí, po opravě 0/3000). `prectiNejvys` čte `readAvailable` do pole `max + 1` B a po jeho naplnění skončí (test `nadLimitemATichoVratiPrilisVelkeHned`). Kanál zavřený s chybou (přerušené spojení uprostřed těla) vyhodí příčinu, nevrátí useknuté `Telo` – `readAvailable` u `closedCause` vrací −1 bez výjimky (test `preruseniUprostredTelaVyhodiVyjimku`).
- **Komprese:** limit se počítá z dekomprimovaných bajtů, gzip bomba skončí na 64 KiB + 1 (O10).
- **UTF-8:** `decodeToString(throwOnInvalidSequence = true)`. Neplatná sekvence, osamocený surrogát (`ED A0 80`) i overlong (`C0 AF`) vedou na `NeplatneKodovani`.
- **Darwin:** `Channel.UNLIMITED` (F17). Do zrušení tasku může být v paměti víc než 64 KiB. Shora to omezuje rychlost sítě × čas do zrušení a pojistka 30 s.

**Mapování v 3b:**

| Vstup | `EetResult` |
|---|---|
| `Telo` | `EetResponseParser.parse(status, text, transactionId)` (3xx → `REDIRECT`) |
| `PrilisVelke` | `Nedoruceno(TELO_PRILIS_VELKE, httpStatus = status, transactionId = očištěné)` |
| `NeplatneKodovani` | `Nedoruceno(NENI_XML, httpStatus = status, …)` |
| `withTimeoutOrNull` → null | `Nedoruceno(TIMEOUT, httpStatus = null)` |
| jiná výjimka (pojistka enginu, TLS, síť) | `Nedoruceno(SIT, httpStatus = null)` |
| `IllegalStateException` z brány | nevolat: 3b/`core` musí `PRODUKCE` odmítnout dřív (kap. 3.7) |

**Proč ne `HttpResponse.teloOmezene()` z `20`:** po `post()` je tělo kvůli `SaveBody` celé v paměti (F8). Předčasné ukončení navíc musí jít výjimkou z `execute` (F19) a jednorázové tělo z podepsaných bajtů (F18). Všechno to drží jedna funkce.

**Darwin – limit platí pro čtení, ne pro paměť (bezpecak, cílené ověření 12. 12. 2026, [NÍZKÉ], přijato):** Ktor 3.5.1 `DarwinTaskHandler` řadí data od NSURLSession do `Channel.UNLIMITED` bez zpětného tlaku. Po překročení limitu se task zruší (`DarwinSession.kt` `invokeOnCompletion` → `task.cancel()`), do té doby se ale nahromadí, co CFNetwork stihne dekomprimovat. U gzip bomby od serveru s platným certifikátem tak přechodně řádově desítky MB; dopad nanejvýš ukončení aplikace systémem, tržba zůstává ve frontě. Test `gzipBombaSkonciRychleATaskSeZrusi` (2 MB) ověřuje výsledek a zrušení, ne strop paměti.

**Požadavek do budoucna (bezpecak, PR 4 / fáze 5):** pokladní identita (`kSecClassIdentity`) v keychainu se nesmí dostat do `NSURLCredentialStorage` a `eetDarwin()` musí dál nastavovat `URLCredentialStorage = null`. Výzva `ClientCertificate` má `PerformDefaultHandling` s credential `null`, takže dnes se žádný klientský certifikát nepošle.

### 3.5 Timeouty

- **Primární limit = mezní doba** v 3b: `withTimeoutOrNull` kolem celého `posliSoap` → `TIMEOUT`.
- **Pojistka enginu 30 s** → `SIT`. Je větší než `MAX_MEZNI_DOBA_MS`; to platí i pro opakování, protože `max(mez, 10 s)` ≤ 20 s.
- **`HttpTimeout` se neinstaluje** (F3, F11).

### 3.6 Zakázané pluginy

```kotlin
internal fun HttpClient.zakazanePluginy(): List<String>
//  HttpRequestRetry, HttpRedirect, HttpTimeout, HttpCookies, HttpCache, DefaultRequest (pluginOrNull; vše v ktor-client-core)
```

Nezachytí `Logging`, `ContentEncoding` (jiné artefakty), interceptory `sendPipeline`/`HttpSend` ani `config { install }` (F13, B-6). **Spolehlivá ochrana je jen O3 A:** veřejné API 3b `HttpClient` nepřijímá. Jakmile spike přestane předávat klienta, `defaultHttpClient()` se v 3b změní na `internal` a zváží se `api(ktor-client-core)` → `implementation`. `zakazanePluginy()` zůstává jako `require` v interním konstruktoru pro testy. `Logging` se v `eet` nepoužije ani v debug buildu.

### 3.7 Brána ostrého provozu v kódu (B-2)

- **Stav 17. 12. 2026: brána otevřená** – `OVERENI_PODPISU_ODPOVEDI = true` (PR otevření B-2 po `37` PR 1a, 1b, 2; `37` kap. 13). Všechny tři vrstvy níže zůstávají a sdílí predikát `branaB2Otevrena`, aby šla brána případně znovu zavřít jen změnou konstant. Původní znění: `false`, dokud fáze 5 neověřuje podpis odpovědi (kap. 4).
- **Kontroly ve třech vrstvách:**
  1. `posliSoap` vyhodí `IllegalStateException` pro `PRODUKCE`, ještě před spojením (poslední obrana, 3c);
  2. `EetOdesilac` (3b) odmítne `PRODUKCE` už při vytvoření;
  3. `core` (PR 6) odmítne aktivaci produkční DB s blokací `PROSTREDI_NEPOVOLENO`.
- Testy jsou v 3c i 3b. Konstantu přepne PR fáze 5.
- **Nepoužije se** „`Prijato` bez podpisu → `NeplatnaOdpoved`“: vedlo by na nekonečné opakování. Místo toho (`37` Q1 A): `Prijato` v PRODUKCI bez ověřeného podpisu → `PODPIS_NEOVEREN`, tržba `CEKA` s backoffem (2× po sobě globální backoff O4 B), bez blokace.
- Dopad do otevření brány: release s produkcí nic neodešle, dokud není fáze 5. Odpovídá to R22 (vývojářský režim jen PG) a `12` (ostrý provoz až po dokončení).

---

## 4. Pinning (O1)

Hrozba: síťový útočník s CA, které zařízení důvěřuje (na iOS stačí uživatelský profil, F15). Podvrhne `Prijato`, tržba je `POTVRZENA` bez POK a už se nepošle. Útočník vidí odeslané UUID, takže kontroly `core` tomu nezabrání.

| Var. | Popis | Hodnocení |
|---|---|---|
| **A** | Nepinovat. Systémová validace. **Ověření podpisu odpovědi FS (fáze 5) je brána ostrého provozu, vynucená v kódu (kap. 3.7).** | **doporučeno**; souhlasí oponent i bezpecak (podmíněno B-2, B-4) |
| B | Kotvy jen kořeny DigiCert. iOS: `SecTrustSetAnchorCertificates` + `…Only(true)`; OkHttp: `CertificatePinner` na SPKI DigiCert. | záloha, pokud fáze 5 nepůjde. Při změně CA u FS výpadek všech instalací do aktualizace, riziko lhůty 48 h. |
| C | Pin leaf nebo SPKI serveru | vyloučeno (`02` kap. 1.2) |
| D | Detekce uživatelské CA | nejde (F15) |
| – | CT (`NSRequiresCertificateTransparency`), EV (`kSecTrustExtendedValidation`) | zamítnuto bezpecakem: CT neplatí pro vlastní CA, EV na iOS 16+ neověřené |
| – | CT na Androidu (`<certificateTransparency enabled="true"/>` v NSC) | **nezapíná se, přijaté riziko** (autor 25. 12. 2026): chránila by jen proti chybně vydanému certifikátu serveru FS od systémové CA. Podle dokumentace Androidu (`developer.android.com/about/versions/17/behavior-changes-17`, stav 25. 12. 2026) je CT ve výchozím stavu zapnutá na Androidu 17 pro aplikace s targetSdk ≥ 37 (pokladna 37 má); na Androidu 16 jde jen zapnout v NSC, na 12–15 vůbec. Certifikáty serverů PG i produkce nesou SCT (ověřeno 25. 12. 2026), výchozí CT spojení neshodí. Podvržené potvrzení zastaví B-2, zbývá podvržená nepodepsaná záporná odpověď (B-3, kap. 6) |

**Požadavky na fázi 5 (B-4, pro `12`):**

1. kotva = vložený kořen I.CA (Public CA/RSA 06/2022) se `SecTrustSetAnchorCertificatesOnly(true)`, případně vlastní ověření řetězce, ne systémové úložiště;
2. subjekt `O=GFŘ` a **CN podle prostředí**: PG `NEOSTRE - playground prostredi EET`, produkce `Spolecne technicke zarizeni spravce dane EET` (`02` kap. 1.1);
3. keyUsage podpisu, platnost certifikátu k `dat_prij`;
4. ochrana proti XML Signature Wrapping (podepsaný prvek = ten, ze kterého se čte);
5. podpis kryje `uuid_zpravy`, `pok`, `test` **a `Hlavicka/@dat_prij`**; hodnoty (včetně `dat_prij`) se čtou jen z podepsaného uzlu. Důvod: `dat_prij` je od PR 6/8 důvěryhodný čas (čas FS v trezoru, kotva hlídání času, blokace prodeje; `29` kap. 1.5, `26` D11). Do fáze 5 `core` v PRODUKCI měření z `dat_prij` nepoužije (`podpisOveren`, `29` kap. 19).

---

## 5. Android, iOS a O3 (HTTP/1.1 na iOS)

**Android:**

- **3c:** engine nepřenastavuje důvěru (F14). Cleartext zakáže `connectionSpecs`.
- **PR 7:** `network_security_config.xml` s `base-config cleartextTrafficPermitted="false"` a jen `system` kotvami, **bez `debug-overrides`**. Ruční test s proxy a uživatelskou CA musí na Androidu selhat. **Stav (PR 7c):** NSC je v `androidApp/src/main/res/xml/network_security_config.xml`, hlídá ho `tools/ci/kontrola-manifestu.sh` (M6) i `kontrola-site.sh` (S3b); ruční test R-8 viz `09` kap. 8a (zatím neprovedeno).

**iOS:**

- **3c:** `handleChallenge` jen pro TLS výzvy (default handling), HTTP výzvy `Cancel` (kap. 0b bod 1); 401 `Negotiate` CFNetwork zopakuje (zbytkové riziko, kap. 0b bod 2).
- **PR 7:** ATS bez výjimek.
- Ruční test s proxy na iOS **projde**. Je to přijaté riziko varianty A do fáze 5.
- CI kontrola v PR 7: `plutil` bez výjimek ATS, NSC bez `user` a `debug-overrides`.

**O3 – ověření ALPN** (lokálně, bez POST, jen handshake, PG i produkce):

1. `curl -sv --http2 -o /dev/null https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4 2>&1 | grep -iE 'ALPN|alt-svc'`;
2. `openssl s_client -connect pg.trzbyeet.gov.cz:443 -alpn h2,http/1.1 </dev/null | grep -i ALPN`;
3. když server vybere `h2` nebo hlásí `Alt-Svc: h3`: na iPhonu `CFNETWORK_DIAGNOSTICS=3` v lokálním Xcode schématu (**`.xcscheme` necommitovat**) a jedna ověřovací zpráva na PG;
4. výsledek a datum zapsat do `09`.

`SurovaOdpoved.verze` na iOS nic nedokazuje (F17).

| Var. | Popis | Hodnocení |
|---|---|---|
| **A** | Server h2 nenabízí → O3 uzavřít. Jinak přijmout h2 na iOS do odpovědi FS (dotaz 6; od 14. 12. 2026 bez dotazu, ověříme sami – `26` D10), uvést v `08`. | doporučeno |
| B | Ktor CIO na iOS | nejde (F12) |
| C | Vlastní HTTP/1.1 nad Network.framework (ALPN `http/1.1`) | jen při odpovědi FS „h2 odmítáme“ |

---

## 6. Model hrozeb transportu (STRIDE)

| | Hrozba | Opatření v 3c | Zbytkové riziko → kde |
|---|---|---|---|
| S | MITM s důvěryhodnou CA vrátí `Prijato` | systémová validace, nic nepřenastaveno; brána v kódu | iOS s uživatelskou CA → fáze 5 |
| S | **MITM podvrhne zápornou odpověď**: nepodepsanou `Chybu` 2/3/4/6/7, Fault `Client`, neshodu `test` (B-3) | – | i po fázi 5 (záporné odpovědi FS nepodepisuje): `ODMITNUTA` nebo blokace. Přijato v A. Do `16` kap. 11; UX: „Zkusit znovu (stejná Data)“ na prvním místě a zobrazit `transactionId` (`core`/`shared`) |
| S | Chybně vydaný certifikát serveru FS od systémové CA | systémová validace; Android 12–16 bez Certificate Transparency (kap. 4) | DoS jako u B-3 (`ODMITNUTA` nebo blokace) a přečtení obsahu požadavku (EIČ, částky) jako u řádku I; potvrzení chrání B-2. Přijato (autor 25. 12. 2026) |
| S | Přesměrování jinam | `followRedirects=false`, Darwin delegate, 3xx bez čtení těla | – |
| S | Revokovaný certifikát serveru | Android revokaci TLS nekontroluje, iOS jen částečně | integritu kryje fáze 5 |
| T | Změna požadavku | podepsané Body | zahození → `Nedoruceno` |
| T | Tichý druhý POST | `retryOnConnectionFailure(false)`, jednorázové tělo (503 + `Retry-After`), `Authenticator.NONE`, bez poolu, bez `HttpRequestRetry`; iOS `handleChallenge` ruší HTTP výzvy 401 | iOS reuse a CFNetwork → S-test (O9); **401 `Negotiate` na iOS zopakuje POST bez dotazu delegáta – přijato autorem** (kap. 0b bod 2) |
| R | Nedohledatelnost | `status`, `transactionId`, `verze` (OkHttp) → `pokus_odeslani` | – |
| I | Únik EIČ a částek | TLS 1.2+, bez cleartext, cache, cookies a `Logging`; `Telo.toString()` bez obsahu | MITM s uživatelskou CA na iOS (A) |
| I | VPN nebo systémová proxy | TLS end-to-end, proxy bez MITM CA nic nevidí | – |
| D | Obří nebo nekonečné tělo, gzip bomba, 64 KiB + ticho | limit streamováním + ukončení výjimkou (zruší call) | Darwin buffer do zrušení |
| D | Slowloris, FS neodpoví | `withTimeoutOrNull` (3b) + pojistka 30 s | – |
| D | HTTP/3 přes `Alt-Svc` (iOS) | – | ověřit v O3 kroku 1 |
| E | – | parser 3a | – |

---

## 7. Testy

**Pokyn pro kodera a testera:**

- Gradle jen přes `tools/claude/gradle.sh`;
- **nikdy `./gradlew --stop`, `pkill java` ani nic, co zastaví Gradle daemony** (sdílí je víc sessions);
- lokální servery v testech jen na `127.0.0.1` s náhodným portem a s uzavřením v `finally`.

**`commonTest`** (JVM i iOS simulátor; `HttpClient(MockEngine) { eetZaklad() }` + `posliSoapNa`):

| # | Test |
|---|---|
| T1 | tělo 65 536 B → `Telo`; 65 537 B → `PrilisVelke`; s `Content-Length` i bez něj |
| T2 | nekonečné tělo (`GlobalScope.writer`, počítá zapsané bajty) → `PrilisVelke`; čas `TimeSource.Monotonic` na `Dispatchers.Default` < 1 s; zapsaných bajtů ≤ několik násobků limitu |
| T3 | `Content-Length: 10000000` bez `Content-Encoding` → `PrilisVelke` bez čtení; s `gzip` se čte |
| T4 | neplatné UTF-8 (`C3 28`, `80`, `ED A0 80`, `C0 AF`) → `NeplatneKodovani`; BOM odstraněn; vícebajtový znak přes hranici bloků (kanál po 1 B) v pořádku |
| T5 | regresní: 302 a 307 → `Telo("", 302/307)`, tělo nečteno, 1 požadavek; navíc klient s `followRedirects=true` POST stejně nesleduje (F7) |
| T6 | engine vyhodí `IOException` → výjimka propadne; **vlastní čítač volání handleru = 1** (`requestHistory` se plní až po úspěchu) |
| T7 | 500 a 503 s tělem → `Telo` |
| T8 | `SOAPAction`, `Content-Type: text/xml; charset=utf-8`, odeslané bajty == `telo`; `transactionId` 200 znaků → 128; `Telo.toString()` neobsahuje text |
| T9a | `POJISTKA_MS > MAX_MEZNI_DOBA_MS` a `POJISTKA_S * 1000 == POJISTKA_MS` (hlídá vztah konstant) |
| T9 | `posliSoap(PRODUKCE)` → `IllegalStateException`, 0 požadavků (brána); oba endpointy `EetEnvironment` jsou `https` s hosty `pg.trzbyeet.gov.cz` a `trzbyeet.gov.cz`; `zakazanePluginy()`: čistý klient prázdný, `HttpRequestRetry`, `HttpTimeout`, `HttpCookies`, `HttpCache`, `DefaultRequest`, `followRedirects=true` → názvy |

**`jvmTest`** (skutečný OkHttp, lokální `ServerSocket`, bez nových závislostí):

| # | Test |
|---|---|
| T10 | `OkHttpClient.Builder().followRedirects(true).retryOnConnectionFailure(true).eetOkHttp().build()`: `protocols == [HTTP_1_1]`, `!retryOnConnectionFailure`, `!followRedirects`, `!followSslRedirects`, `authenticator`/`proxyAuthenticator == NONE`, `fastFallback`, 4× 30 s, `connectionSpecs == [MODERN_TLS]`, `certificatePinner == DEFAULT`, `hostnameVerifier is OkHostnameVerifier`, `cache == null`, `cookieJar == NO_COOKIES` |
| T11 | `defaultHttpClient()`: `zakazanePluginy().isEmpty()` |
| T12 | čistý `eetOkHttp()` na `http://127.0.0.1` → `UnknownServiceException` |
| T13 | `HttpClient(OkHttp) { eetZaklad(); engine { config { eetOkHttp(); connectionSpecs(MODERN_TLS + CLEARTEXT) } } }` (ověří i F2) + `posliSoapNa`. Server vidí přesně 1 požadavek, když: (a) zavře socket bez odpovědi; (b) vrátí 503 + `Retry-After: 0`; (c) 408; (d) 401; (e) 302. Dále: (f) na drátě `SOAPAction`, `Content-Type`, `Content-Length` == velikost, bez `Transfer-Encoding: chunked`; (g) 70 KiB a pak ticho → `PrilisVelke` do 2 s; (h) gzip bomba (1 MB nul, `Content-Encoding: gzip`) → `PrilisVelke`; (i) po požadavku `connectionPool.idleConnectionCount() == 0`; (j) `dns` vrátí [nedostupná IP, 127.0.0.1] → úspěch, 1 požadavek |

**`iosTest`:**

| # | Test |
|---|---|
| T14 | `defaultSessionConfiguration().apply { eetDarwin() }`: `URLCache == null`, cookies vypnuté, timeouty 30, `!waitsForConnectivity`, `allowsConstrainedNetworkAccess`, TLS min 1.2 |
| T15 | `defaultHttpClient()`: `zakazanePluginy().isEmpty()`; `jednorazoveTelo` je `ByteArrayContent` |

**Ručně / S-testy (`09`):**

- `PlaygroundIT` přes `posliSoapNa`: `verze == "HTTP/1.1"`;
- O3 kroky 1–4;
- iOS reuse: lokální server zavře keep-alive spojení bez odpovědi, spočítat požadavky. Zopakuje-li CFNetwork POST, nová session pro každou dávku (O9);
- na testovacím iPhonu žádný CA profil ani proxy.

Spouštět `:eet:jvmTest`, `:eet:iosSimulatorArm64Test` (`--rerun`), `:androidApp:assembleDebug` a iOS framework.

---

## 8. Pořadí 3a → 3b / 3c (O2)

3c z 3a nic nepotřebuje, 3b potřebuje 3a (typy) a 3c (`posliSoap`).

| Pořadí | Důsledek |
|---|---|
| **3a → 3c → 3b** (doporučeno, oba reviewři souhlasí) | konfigurace enginu platí hned i pro dnešní `EetClient` a spike (před S-testy, R26); `posliSoap` volají do 3b jen testy; 3b ho volá rovnou |
| 3a → 3b → 3c | 3b dočasně `post()` + `bodyAsText()` (bez limitu, s `SaveBody`); 3c pak změní volání v `EetOdesilac` (kolize v cizím souboru) |

Signatury z kap. 3.4 jsou závazné pro obě pořadí.

**Návaznost na 3b (dohodnuto se session 3b):**

- **Viditelnost:** 3c nechá `defaultHttpClient()` (expect i všechny actualy) **veřejné**, protože ho volá spike v `shared`. 3b pak v jednom kroku:
  - změní expect i všechny actualy na `internal` (expect a actual musí mít shodnou viditelnost, proto vše v jednom PR);
  - změní `api(libs.ktor.client.core)` na `implementation`;
  - upraví spike, aby nepředával `HttpClient` (O3 A).
- **Uvnitř `withTimeoutOrNull` volá 3b jen `posliSoap`.** Parse a mapování na `EetResult` až po něm, mimo zrušitelný úsek (parser 3a je omezený a nikdy nevyhodí).
- **`posliSoap` bere `EetEnvironment`, ne `url`** (odchylka od `20`, O11 A): https a host plynou z enumu, kontrola brány má prostředí přímo. Pro testy s lokálním serverem je `posliSoapNa(url, …)`. 3b volá `posliSoap(prostredi, zprava.bytes)`.
- `MAX_MEZNI_DOBA_MS` (kap. 3.2) používá 3b v `require(timeoutMs in 2_000..MAX_MEZNI_DOBA_MS)`.

---

## 9. Otevřené otázky pro autora

| # | Otázka | Varianty | Doporučení | Reviewer |
|---|---|---|---|---|
| O1 | Pinning | **A: nepinovat + podpis odpovědi (fáze 5) jako brána v kódu**; B: kotvy DigiCert; C, D vyloučeno | A | oba A (bezpecak s B-2, B-4) |
| O2 | Pořadí merge | **A: 3a → 3c → 3b**; B: 3a → 3b → 3c | A | oba A |
| O3 | Klient zvenku (`Logging`, interceptory) | **A: veřejné API 3b bez `HttpClient`, později `defaultHttpClient()` `internal`**; B: jen `zakazanePluginy()`; C: KDoc | A | oba A |
| O4 | Pool OkHttp | **A: bez reuse**; B: keep-alive 10–30 s | A | oba A |
| O5 | Kód OkHttp pro android + jvm | **A: `group("okhttp")` podle kap. 3.1**; B: duplicita | A | oponent (ověřeno buildem) |
| O6 | Horní mez mezní doby | **A: 20 s** (`MAX_MEZNI_DOBA_MS`), pojistka 30 s; B: bez meze, pojistka 60 s | A | oba A |
| O7 | Rozhraní limitu | **A: `posliSoap(prostredi, ByteArray)`**; B: `HttpResponse.teloOmezene` | A | oba A |
| O8 | Neplatné UTF-8 | **A: `NENI_XML` bez parseru**; B: U+FFFD a parser | A | oba A |
| O9 | Spojení na iOS | **A: výchozí `HTTPMaximumConnectionsPerHost`, reuse přijmout, S-test**; B: 1 (serializuje → první pokus čeká za dosláním); C: nová session pro každou dávku | A; C jen podle S-testu | oponent A |
| O10 | `Accept-Encoding: identity` | A: posílat (odpadne gzip bomba a dekomprese, `Content-Length` spolehlivý; u NSURLSession neověřeno); **B: výchozí, limit z dekomprimovaných bajtů + test T13h** | B: stejné chování na obou platformách, bomba je pokrytá limitem a testem | oponent: zvážit |
| O11 | Kde kontrolovat https a host | **A: `posliSoap` bere `EetEnvironment`, test enumu, `posliSoapNa(url)` jen pro testy**; B: `URLProtocol.HTTPS` + seznam hostů za běhu; C: `startsWith("https://")` (v1) | A | bezpecak B-9, oponent O-6 |

---

## 10. Dopady na dokumenty

Stav 12. 12. 2026: **provedeno dokumentaristou v PR 3c:** `17` kap. 2, `02` kap. 1.2, `08` (omezení iOS bod 4), `09` (S9, S10, výsledky), `00` (řádek `19`, klíčové zjištění 9), `01` kap. 2, `19`. **`16` a `17` provedeno dokumentaristou (PR 3c, dodatečně); čeká na řídicí session** `12` (a `20`):

| Soubor | Změna |
|---|---|
| `16` kap. 10, E6 | „vyřešeno v `19`, PR 3c (implementováno)“; F1 (OkHttp `retryOnConnectionFailure`), F8 (`SaveBody` → limit v `execute { }`), F18 (503 + `Retry-After: 0`) jednou větou; iOS `handleChallenge` ruší HTTP výzvy 401 – **provedeno** |
| `16` kap. 5.11 | pojistka enginu 30 s, mezní doba 2–20 s (`MAX_MEZNI_DOBA_MS`) – **provedeno** |
| `16` kap. 5.12 | iOS: session z Ktor + `eetDarwin()` (ne background) – **provedeno** |
| `16` kap. 7 / 5.3 | brána `OVERENI_PODPISU_ODPOVEDI`: `posliSoap(PRODUKCE)` hází `IllegalStateException`; aktivace produkční DB → `PROSTREDI_NEPOVOLENO` do fáze 5; brána platí i pro ověřovací mód (O14), v release tedy ani test spojení v onboardingu – **provedeno** |
| `16` kap. 11 | U2: podpis odpovědi = brána v kódu; **nepodepsané záporné odpovědi podvrhnutelné i po fázi 5** (B-3), UX „Zkusit znovu (stejná Data)“ první + zobrazit `transactionId`; obří tělo/slowloris (limit 64 KiB po dekompresi, pojistka 30 s); HTTP/3 (`Alt-Svc` produkce neověřeno); **iOS 401 `Negotiate`: CFNetwork zopakuje POST, `handleChallenge` nepomůže – přijato autorem** (hlídač: test `znamaChyba401NegotiatePosilaPostDvakrat`); uživatelská CA na iOS (přijaté riziko A) – **provedeno** |
| `16` kap. 13 O3, kap. 15 dotaz 6 | O3 ověřeno 12. 12. 2026 (ALPN nevyjednán, PG bez `Alt-Svc`), uzavřít variantou A s podmínkou zopakovat ALPN/`Alt-Svc` před ostrým provozem; CIO vyloučeno (F12); dotaz 6 „Nabízí server h2/h3? Je h2 přípustné?“ zůstává jako potvrzení u FS – **provedeno**; 14. 12. 2026 nahrazeno ověřením S9 před ostrým provozem (`26` D10) |
| `12` fáze 2 | PR 3c odškrtnout (`19`, implementováno 12. 12. 2026, commit podle merge); pořadí 3a → 3c → 3b |
| `12` fáze 3 (PR 7) | NSC bez `debug-overrides`, ATS bez výjimek; ruční test s proxy/user CA (Android selže, iOS projde = přijaté riziko); CI kontrola `plutil` a NSC |
| `12` fáze 4 | Nastavení mezní doby 2–20 s; UX zásahu podle B-3 |
| `12` fáze 5 | ověření podpisu odpovědi = **brána ostrého provozu**, požadavky 1–5 z kap. 4, přepnutí `OVERENI_PODPISU_ODPOVEDI`; ověření první produkční odpovědi (a testu spojení v onboardingu) je možné až po přepnutí brány |
| `12` fáze 6 | před ostrým provozem zopakovat kontrolu ALPN a `Alt-Svc` produkce (`09` S9); volitelně `RESTRICTED_TLS` po ověření sad s FS (testssl); ruční S10 na zařízeních |
| `20` (3b) | už převzato: `posliSoap(prostredi, zprava.bytes)` v `withTimeoutOrNull`, mapování z kap. 3.4, −999 → `SIT`, `require(timeoutMs in 2_000..MAX_MEZNI_DOBA_MS)`, brána při vytvoření, odstranění `EetClient`, `defaultHttpClient()` → `internal`, `api` → `implementation` |

Postup podle `15`: schválení → koder → tester + kontrolor-eet → oponent + bezpecak nad diffem.

---

## 11. Zdroje mimo repo

- Ktor 3.5.1: https://github.com/ktorio/ktor/tree/3.5.1
- OkHttp 5.3.2: https://github.com/square/okhttp/blob/parent-5.3.2/okhttp/src/commonJvmAndroid/kotlin/okhttp3/ConnectionSpec.kt
- CIO bez TLS na Native:
  - https://slack-chats.kotlinlang.org/t/27555790/hi-folks-i-understand-that-the-cio-client-engine-for-ktor-su
  - https://slack-chats.kotlinlang.org/t/15512483/is-there-any-kmm-projects-that-support-websockets-given-ktor
- Android NSC: https://developer.android.com/privacy-and-security/security-config
- iOS důvěra profilům: https://support.apple.com/en-us/102390
- Apple `URLSessionConfiguration`: https://developer.apple.com/documentation/foundation/urlsessionconfiguration
