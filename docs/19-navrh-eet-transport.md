# 19 – Návrh: transport EET (PR 3c `fix/eet-transport`, E6)

**Verze 1, 12. 12. 2026 – NÁVRH**, čeká na schválení autorem.

Rozsah: nález E6 z `16` kap. 10. Jde o konfiguraci HTTP klienta (OkHttp na Androidu a JVM, Darwin na iOS), limit těla odpovědi a ochranu před opakováním POST a přesměrováním. Zapracováno rozhraní 3b ↔ 3c podle návrhu PR 3b (`20`). Kde se od něj návrh liší, je to zdůvodněné (kap. 3.4).

Závazný rámec:

- `CLAUDE.md` (EET – pravidla);
- `17` kap. 2;
- `01` kap. 2;
- `02` kap. 1.2–1.3 (TLS 1.2+, HTTP/1.1, DNS a TTL, nepinovat leaf ani SPKI, EV DigiCert, certifikát se může kdykoli změnit, při útoku FS neodpoví);
- `16` kap. 5.2, 5.7, 5.11, 10, 11;
- `18` kap. 2 (typy `EetResult`, `DuvodNedoruceni.TELO_PRILIS_VELKE`, `REDIRECT`), 3.7 a 8.

Omezení:

- 3c nesahá na `EetClient.kt`, `EetResponseParser.kt`, `MiniXml.kt`, `EetResult.kt` ani do `core/`;
- bez nových závislostí;
- `eet/commonMain` bez JVM API;
- veřejná signatura `defaultHttpClient()` se nemění;
- volání `EetClient` ve spiku `shared` se nemění.

---

## 1. Ověřená fakta (12. 12. 2026)

Zdroje Ktor jsou ze značky `3.5.1` (`https://github.com/ktorio/ktor/blob/3.5.1/…`, níže zkráceně `ktor:`). OkHttp je ve verzi **5.3.2**, jak ji táhne `ktor-client-okhttp-jvm-3.5.1.pom` ř. 47–49 (`https://github.com/square/okhttp/blob/parent-5.3.2/…`, zkráceně `okhttp:`).

| # | Fakt | Zdroj | Dopad / odchylka od zadání |
|---|---|---|---|
| F1 | Ktor OkHttp engine má výchozí `config = { followRedirects(false); followSslRedirects(false); retryOnConnectionFailure(true) }`. `config { }` se řetězí za tuto výchozí konfiguraci. | `ktor:…/ktor-client-okhttp/jvm/src/io/ktor/client/engine/okhttp/OkHttpConfig.kt` ř. 17–22, 81–87 | **Redirect OkHttp nenásleduje už dnes, ale `retryOnConnectionFailure` je výslovně `true`.** `false` se proto musí nastavit v `engine { config { … } }`. |
| F2 | `createOkHttpClient`: `(preconfigured ?: prototyp).newBuilder()`, pak `apply(config.config)`, `proxy`, `dns` a nakonec timeouty z `HttpTimeout`. | `ktor:…/okhttp/OkHttpEngine.kt` ř. 149–161 | **`preconfigured` klient s `retryOnConnectionFailure(false)` by Ktor přepsal na `true`.** `preconfigured` proto nepoužívat a konfigurovat jen přes `config { }`. |
| F3 | `HttpTimeout` mění u OkHttp jen `connectTimeout` a `readTimeout`/`writeTimeout` (ze `socketTimeout`). `requestTimeout` řeší Ktor korutinou, `callTimeout` nenastavuje. Klient se kešuje podle konfigurace timeoutu. | `OkHttpEngine.kt` ř. 66–67, 247–257 | `HttpTimeout` neinstalovat (kap. 3.5). |
| F4 | Výchozí OkHttp: connect, read a write 10 s, `callTimeout` 0 (bez limitu), `connectionSpecs = [MODERN_TLS, CLEARTEXT]`, pool 5 nečinných spojení / 5 min, `CookieJar.NO_COOKIES`, bez cache. | OkHttp `OkHttpClient.Builder` (dokumentace API 5.x) | **Bez úprav by read timeout 10 s vystřelil dřív než mezní doba > 10 s.** |
| F5 | `MODERN_TLS` = TLS 1.3 a 1.2 se schválenými šiframi. `CLEARTEXT` = bez TLS. | `okhttp:okhttp/src/commonJvmAndroid/kotlin/okhttp3/ConnectionSpec.kt` ř. 358–363, 380 | `connectionSpecs(listOf(MODERN_TLS))` dá TLS 1.2+ a zakáže `http://`. |
| F6 | `HttpClient` instaluje vždy `HttpRequestLifecycle`, `BodyProgress`, `SaveBody`, `HttpSend` a `HttpCallValidator`, a `HttpRedirect` jen při `followRedirects`. `HttpRequestRetry` ani `Logging` se automaticky neinstalují. | `ktor:…/ktor-client-core/common/src/io/ktor/client/HttpClient.kt`, blok `init` | `followRedirects = false` odstraní i plugin `HttpRedirect`. |
| F7 | `HttpRedirect` sleduje jen GET a HEAD (`checkHttpMethod = true`), takže POST nenásleduje. | `ktor:…/plugins/HttpRedirect.kt` ř. 17, 39, 109–116 | Potvrzuje `18` kap. 3.7: 3xx dorazí do parseru už dnes. `followRedirects = false` je obrana do hloubky. |
| F8 | **`SaveBody` (vždy instalovaný) načte u ne-streamovaných volání (`client.post(…)`) celé tělo do paměti dřív, než volající dostane `HttpResponse`.** `skipSavingBody()` je zastaralé a nic nedělá. Jediná cesta je `prepareRequest(…).execute { }`. | `ktor:…/plugins/SaveBody.kt` ř. 34–54, 134–142 | **Odchylka od návrhu 3b:** `HttpResponse.teloOmezene()` po `post()` by limit jen předstírala, protože tělo už je v paměti celé. Limit musí běžet uvnitř `preparePost(…).execute { }` (kap. 3.4). |
| F9 | Darwin: `NSURLSessionConfiguration.defaultSessionConfiguration()`, `setHTTPCookieStorage(null)`. `config.sessionConfig` se aplikuje jako poslední, background session se nevytváří. | `ktor:…/ktor-client-darwin/darwin/src/io/ktor/client/engine/darwin/internal/DarwinSession.kt` ř. 86–104 | Session není ephemeral, `URLCache` je výchozí. Nastavit v `configureSession` (kap. 3.3). |
| F10 | Darwin delegate na `willPerformHTTPRedirection` volá `completionHandler(null)`, takže redirect nenásleduje. Bez `handleChallenge` se TLS ověřuje výchozím způsobem (`PerformDefaultHandling`). | `ktor:…/darwin/KtorNSURLSessionDelegate.kt` ř. 139–147, 154–171 | Na iOS stačí `followRedirects = false` v klientu. |
| F11 | Darwin mapuje z `HttpTimeout` jen `socketTimeout` → `NSMutableURLRequest.timeoutInterval`. Výchozí `timeoutIntervalForRequest` je 60 s a `timeoutIntervalForResource` 7 dní. | `ktor:…/darwin/TimeoutUtils.kt` ř. 14–23; Apple `NSURLSessionConfiguration` (developer.apple.com/documentation/foundation/urlsessionconfiguration) | Pojistku nastavit v `configureSession` i v `configureRequest`. |
| F12 | Ktor CIO na Kotlin/Native **neumí TLS** („TLS sessions are not supported on Native platform“). | kotlinlang Slack, vyjádření JetBrains: https://slack-chats.kotlinlang.org/t/27555790/hi-folks-i-understand-that-the-cio-client-engine-for-ktor-su, https://slack-chats.kotlinlang.org/t/15512483/is-there-any-kmm-projects-that-support-websockets-given-ktor | Varianta „CIO na iOS“ pro O3 odpadá. |
| F13 | `PLUGIN_INSTALLED_LIST` je `internal`. Veřejné je jen `pluginOrNull(plugin)`. | `ktor:…/plugins/HttpClientPlugin.kt` ř. 11, 46 | **`Logging` (artefakt `ktor-client-logging`, na který `eet` nezávisí) nejde v `eet` zjistit.** Kontrolovat jde jen `HttpRequestRetry`, `HttpRedirect` a `HttpTimeout` (kap. 3.6). |
| F14 | Android od targetSdk 24 ve výchozím stavu důvěřuje jen systémovým CA (uživatelské CA ne) a od API 28 nepovoluje cleartext. OkHttp na Androidu používá platformní `TrustManager`, takže `networkSecurityConfig` respektuje. | developer.android.com/privacy-and-security/security-config | `targetSdk = 37`, takže 3c v enginu nic nevynucuje. Explicitní konfiguraci dodá PR 7. |
| F15 | iOS: CA z uživatelem nainstalovaného profilu se po zapnutí „plné důvěry“ v Nastavení přidá k důvěryhodným a použije ji i NSURLSession/ATS. Veřejné API, které by odlišilo uživatelskou kotvu od systémové, neexistuje. | support.apple.com/en-us/102390 | Detekce (varianta D) není možná. Zbývá jen omezení kotev (B) nebo spoléhat na fázi 5. |
| F16 | NSURLSession vyjednává HTTP/2 přes ALPN automaticky. Veřejné API pro vypnutí h2 není. | Apple URL Loading System; `16` O3 | Beze změny: O3 platí (kap. 5). |

Neověřeno (ověří `koder` nebo S-test):

- zda Darwin engine bufferuje mezi `didReceiveData` a kanálem bez zpětného tlaku (vliv jen na paměť do zrušení tasku, kap. 3.4);
- zda CFNetwork tiše opakuje POST na zastaralém znovupoužitém spojení. Podle dostupných informací ne, výsledkem je chyba `-1005`.

---

## 2. Cíl a rozsah

**V 3c:**

1. konfigurace `defaultHttpClient()` po platformách;
2. funkce výměny SOAP s limitem těla (nový soubor, volá ji 3b);
3. pomocná kontrola zakázaných pluginů;
4. testy.

**Mimo 3c (cílové PR):**

| Co | Kam |
|---|---|
| `withTimeoutOrNull` a mezní doba, mapování na `EetResult`, podpis, `priprav`/`odesli`, úprava spiku | 3b |
| `res/xml/network_security_config.xml`, manifest, iOS ATS v `Info.plist` | PR 7 (`12` fáze 3, Ochrana dat) |
| Ověření podpisu odpovědi FS (GFŘ / I.CA), `podpis_overen` | fáze 5 (samostatné issue) |
| Horní mez mezní doby v nastavení | fáze 4 (Nastavení), viz O6 |
| Dotaz na FS k HTTP/2 | `16` kap. 15 dotaz 6 (existuje), doplnění kap. 9 |

---

## 3. Návrh

### 3.1 Soubory

| Soubor | Obsah |
|---|---|
| `eet/src/commonMain/kotlin/cz/ok3nko/eet/transport/EetTransport.kt` (nový) | konstanty, `eetZaklad()`, `SurovaOdpoved`, `posliSoap()`, `zakazanePluginy()` |
| `eet/src/okhttpMain/kotlin/cz/ok3nko/eet/transport/EetOkHttp.kt` (nový, mezilehlý source set pro `android` a `jvm`, viz O5) | `OkHttpClient.Builder.eetOkHttp()` |
| `eet/src/iosMain/kotlin/cz/ok3nko/eet/transport/EetDarwin.kt` (nový) | `NSURLSessionConfiguration.eetDarwin()` |
| `Platform.android.kt`, `Platform.jvm.kt`, `Platform.ios.kt` | jen tělo `defaultHttpClient()` (signatura beze změny) |
| `eet/build.gradle.kts` | jen mezilehlý source set `okhttpMain` (O5), **žádná nová závislost** |

### 3.2 Společný základ (`commonMain`)

```kotlin
internal const val MAX_TELO_BAJTU = 65_536          // 64 KiB; parser 3a kontroluje > 65 536 znaků (obrana do hloubky)
internal const val POJISTKA_MS = 30_000L            // timeouty enginu; > max. mezní doby (O6)

internal fun HttpClientConfig<*>.eetZaklad() {
    followRedirects = false     // odinstaluje HttpRedirect (F6)
    expectSuccess = false       // 4xx/5xx nejsou výjimka, rozhoduje tělo (18 kap. 3.7)
    // žádné install(...): HttpRequestRetry, HttpTimeout, Logging, ContentEncoding, HttpCookies, HttpCache
}
```

`eetZaklad()` se volá v každém `defaultHttpClient()` i v testech (`HttpClient(MockEngine) { eetZaklad() }`), takže `MockEngine` testuje stejné nastavení klienta.

### 3.3 Engine

**OkHttp (Android a JVM):**

```kotlin
internal fun OkHttpClient.Builder.eetOkHttp(): OkHttpClient.Builder = apply {
    followRedirects(false); followSslRedirects(false)          // už výchozí v Ktor (F1), výslovně
    retryOnConnectionFailure(false)                            // Ktor dává true (F1) → tichý druhý POST se stejným UUID
    protocols(listOf(Protocol.HTTP_1_1))                       // ALPN nabídne jen http/1.1 (ROZH 2.3.2)
    connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))         // TLS 1.3/1.2, bez CLEARTEXT (F5)
    connectTimeout(POJISTKA_MS, MILLISECONDS); readTimeout(…); writeTimeout(…); callTimeout(…)
    connectionPool(ConnectionPool(0, 1, SECONDS))              // bez znovupoužití spojení (O4)
    cache(null); cookieJar(CookieJar.NO_COOKIES)
    // NIKDY: sslSocketFactory, hostnameVerifier, certificatePinner (varianta A, kap. 4), dns, interceptory
}

actual fun defaultHttpClient(): HttpClient = HttpClient(OkHttp) {
    eetZaklad()
    engine { config { eetOkHttp() } }   // ne preconfigured (F2)
}
```

**Darwin (iOS):**

```kotlin
internal fun NSURLSessionConfiguration.eetDarwin() {
    URLCache = null; requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData
    HTTPCookieStorage = null; HTTPShouldSetCookies = false; URLCredentialStorage = null
    timeoutIntervalForRequest = POJISTKA_S; timeoutIntervalForResource = POJISTKA_S   // výchozí 60 s / 7 dní (F11)
    waitsForConnectivity = false            // bez sítě hned chyba, ne čekání
    allowsCellularAccess = true; allowsExpensiveNetworkAccess = true
    allowsConstrainedNetworkAccess = true   // „Úsporný režim dat“ nesmí blokovat EET
    TLSMinimumSupportedProtocolVersion = tls_protocol_version_TLSv12
    HTTPMaximumConnectionsPerHost = 1; HTTPShouldUsePipelining = false
}

actual fun defaultHttpClient(): HttpClient = HttpClient(Darwin) {
    eetZaklad()
    engine {
        configureSession { eetDarwin() }
        configureRequest { setTimeoutInterval(POJISTKA_S) }
        // bez handleChallenge (varianta A), bez usePreconfiguredSession (žádná background session)
    }
}
```

HTTP/1.1 na Darwinu vynutit nejde (kap. 5). Spojení se na iOS znovu používají; omezení je `HTTPMaximumConnectionsPerHost = 1` (O4).

**DNS:** OkHttp bez poolu otevře pro každý požadavek nové spojení a `Dns.SYSTEM` se zeptá systémového resolveru, který respektuje TTL (`02` kap. 1.2). Na iOS řeší DNS systém u každého nového spojení. Výjimkou je jen JVM: `InetAddress` tam drží kladné výsledky ~30 s, ale JVM slouží jen pro testy.

### 3.4 Výměna a limit těla (rozhraní pro 3b)

Návrh 3b (`20`) počítá s `HttpResponse.teloOmezene(maxBajtu): String?` volanou po `post()`. To nestačí, protože `SaveBody` by tělo načetlo celé (F8). **Doporučení:** 3c dodá celou výměnu jako jednu funkci a 3b ji jen zavolá uvnitř `withTimeoutOrNull`.

```kotlin
internal sealed interface SurovaOdpoved {
    val status: Int
    val transactionId: String?      // surové (první hodnota hlavičky); očistí volající funkcí z 3a (18 kap. 3.6)
    val verze: String               // "HTTP/1.1" / "HTTP/2.0": diagnostika O3, PlaygroundIT
    data class Telo(val text: String, …) : SurovaOdpoved
    data class PrilisVelke(…) : SurovaOdpoved           // → Nedoruceno(TELO_PRILIS_VELKE)
    data class NeplatneKodovani(…) : SurovaOdpoved      // → Nedoruceno(NENI_XML)
}

/** Jeden POST bez opakování. Výjimky sítě propouští (3b → SIT), CancellationException beze změny. */
internal suspend fun HttpClient.posliSoap(url: String, xml: String, maxBajtu: Int = MAX_TELO_BAJTU): SurovaOdpoved
```

```
posliSoap(url, xml, max):
  require(url.startsWith("https://"))                      // obrana; endpoint je z EetEnvironment
  preparePost(url) {
      header("SOAPAction", EetXml.SOAP_ACTION)
      setBody(TextContent(xml, text/xml; charset=utf-8))
  }.execute { r ->                                         // streamování, SaveBody se nepoužije (F8)
      meta = (r.status.value, r.headers["X-Global-Transaction-Id"], r.version.toString())
      if r.contentLength() > max && Content-Encoding chybí/identity → PrilisVelke   // bez čtení těla
      b = r.bodyAsChannel().readRemaining(max + 1L).readByteArray()
      if b.size > max → PrilisVelke                        // konec execute{} zruší zbytek a zavře spojení
      b = bez UTF-8 BOM (EF BB BF) na začátku
      text = b.decodeToString(throwOnInvalidSequence = true)   // common stdlib
             catch CharacterCodingException → NeplatneKodovani
      Telo(text)
  }
```

- **Chunked bez délky:** pokrývá čtení s limitem `max + 1`. Kontrola `Content-Length` je jen zkratka.
- **Komprese:** OkHttp (`BridgeInterceptor`) i NSURLSession dekomprimují gzip transparentně. Limit se proto počítá z **dekomprimovaných** bajtů, takže gzip bomba skončí na 64 KiB + 1. Předběžnou kontrolu `Content-Length` lze použít jen bez `Content-Encoding`, protože OkHttp po dekompresi `Content-Length` odstraní.
- **Kódování:** vždy UTF-8 bez ohledu na `charset` v `Content-Type`, protože FS odpovídá v UTF-8. Neplatné UTF-8 je nesprávně utvořené XML, takže `NENI_XML` (stejně jako by rozhodl parser). Náhrada znakem U+FFFD se nepoužije, aby se poškozená odpověď nikdy nedostala do parseru jako zdánlivě platná.
- **Darwin:** data chodí průběžně přes `didReceiveData`. Po překročení limitu se task zruší. Mezi delegátem a kanálem může být krátce v paměti víc než 64 KiB (neověřeno, viz kap. 1). Shora to omezuje zrušení a pojistka 30 s.
- **3xx:** tělo se přečte s limitem a jde do parseru, který vrátí `Nedoruceno(REDIRECT)` (`18` kap. 3.0).

**Mapování v 3b** (pro úplnost, implementuje 3b):

| Vstup | `EetResult` |
|---|---|
| `Telo` | `EetResponseParser.parse(status, text, transactionId)` |
| `PrilisVelke` | `Nedoruceno(TELO_PRILIS_VELKE, popis = "tělo odpovědi > 64 KiB", httpStatus = status, transactionId = očištěné)` |
| `NeplatneKodovani` | `Nedoruceno(NENI_XML, popis = "neplatné UTF-8", httpStatus = status, …)` |
| `withTimeoutOrNull` → null | `Nedoruceno(TIMEOUT, httpStatus = null)` |
| výjimka (včetně pojistky enginu: OkHttp `InterruptedIOException`/`SocketTimeoutException`, Darwin `NSURLErrorTimedOut`, chyba TLS, `UnknownServiceException` pro cleartext) | `Nedoruceno(SIT, httpStatus = null)` |

**Varianta B (podle `20`):** 3c dodá jen `internal suspend fun HttpResponse.teloOmezene(max): SurovaOdpoved` a 3b napíše `preparePost(…).execute { it.teloOmezene(…) }` sám. Kolize jsou stejně malé, ale povinnost volat funkci uvnitř `execute { }` hlídá jen review a test „nekonečné tělo“ (kap. 7, T2). Proto se doporučuje A.

### 3.5 Timeouty: primární vs. pojistka

- **Primární limit = mezní doba**, vlastní ji 3b: `withTimeoutOrNull(timeoutMs)` kolem celého `posliSoap` (connect + POST + čtení těla), `TIMEOUT`.
- **Pojistka enginu = 30 s** (OkHttp connect, read, write a call; Darwin request, resource a `timeoutInterval` požadavku). Je vždy větší než nejdelší `timeoutMs` (opakování `max(mez, 10 s)`). Uplatní se, jen když zrušení korutiny nezabere. Vystřelí-li, výsledek je `SIT`.
- **`HttpTimeout` plugin se neinstaluje:**
  - u OkHttp by přepsal connect/read/write (F3);
  - u Darwinu by přepsal `timeoutInterval` (F11);
  - druhý mechanismus by zbytečně vedl ke sporu `TIMEOUT` vs. `SIT`.
- **Podmínka:** horní mez mezní doby (`20 s`, O6) musí být menší než pojistka. Jinak by pojistka zkracovala mezní dobu nastavenou uživatelem.

### 3.6 Zakázané pluginy (Retry, Logging)

- `eet` nezávisí na `ktor-client-logging`, takže `defaultHttpClient()` `Logging` mít nemůže. Retry se instaluje jen výslovně (F6).
- **Riziko je jen v klientovi předaném zvenku** (`EetClient(httpClient = …)` ve spiku, později `EetOdesilac`).
- 3c dodá kontrolu:

```kotlin
/** Názvy zakázaných pluginů nainstalovaných v klientovi; prázdné = OK. */
internal fun HttpClient.zakazanePluginy(): List<String> =
    listOfNotNull(
        "HttpRequestRetry".takeIf { pluginOrNull(HttpRequestRetry) != null },
        "HttpRedirect".takeIf { pluginOrNull(HttpRedirect) != null },
        "HttpTimeout".takeIf { pluginOrNull(HttpTimeout) != null },
    )
```

`Logging` takto zjistit nejde (F13). **Doporučení pro 3b (O3):** veřejné API `EetOdesilac` `HttpClient` nepřijímá a vytváří si ho samo přes `defaultHttpClient()` (jeden na proces). `internal` konstruktor s `HttpClient` slouží jen testům a v `init` volá `require(zakazanePluginy().isEmpty())`. Spike `shared` předává `SharedHttp.client = defaultHttpClient()`, takže 3b parametr jen odstraní. Do té doby (3c před 3b) platí dokumentovaná povinnost v KDoc `EetClient`/`defaultHttpClient`. `Logging` se v `eet` nepoužije **ani v debug**: tělo nese EIČ a částky, logujeme vlastním souhrnem přes Kermit (ROZH 13 bod 10).

---

## 4. Pinning – rozhodnutí autora (O1)

Hrozba: síťový útočník (U2) s CA, které zařízení důvěřuje. Na iOS stačí uživatelský profil s plnou důvěrou (F15), na Androidu by šlo jen o root nebo kompromitovanou veřejnou CA. Útočník podvrhne `Prijato`, tržba je `POTVRZENA` bez skutečného POK a už se nikdy neodešle (`16` kap. 1). Kontrola formátu POK, UUID a `test` v `core` tomu nezabrání, protože útočník vidí odeslané UUID.

| Var. | Popis | Pro | Proti |
|---|---|---|---|
| **A** | Nepinovat. Systémová validace řetězce a hostname. **Ověření podpisu odpovědi FS (fáze 5) je podmínkou ostrého provozu.** | V souladu s `02` kap. 1.2 a `17` kap. 2. Žádné riziko výpadku při změně certifikátu nebo CA. Podpis GFŘ chrání integritu i proti kompromitované veřejné CA. Podvrhnout podepsanou odpověď s naším novým UUID nejde. | Do fáze 5 je iOS s uživatelskou CA zranitelný (jen PG a vývoj, žádný ostrý provoz). Důvěrnost (EIČ, částky) proti MITM s uživatelskou CA nechrání. |
| B | Omezit kotvy na sadu kořenů DigiCert (~6: Global Root G2/G3, Global Root CA, High Assurance EV Root, TLS RSA4096 Root G5, TLS ECC P384 Root G5). iOS: `handleChallenge` + `SecTrustSetAnchorCertificates` + `SecTrustSetAnchorCertificatesOnly(true)` + `SecTrustEvaluateWithError`. OkHttp: `CertificatePinner` na SPKI kořenů a intermediátů DigiCert. | Odolá uživatelské CA na iOS i kompromitaci jiné CA. Odpovídá „důvěryhodná CA“ z PR-CZ 3.2. | Při změně dodavatele TLS u FS (veřejná zakázka) nebo nového kořene DigiCert výpadek všech instalací do aktualizace z obchodu (review iOS dny), tedy riziko lhůty 48 h. Nutná údržba seznamu. Nový kód v `iosMain` s cinteropem Security. Je to rozporné s „nepinovat“, i když nejde o leaf ani SPKI serveru. |
| C | Pin leaf nebo SPKI serveru | – | Výslovně zakázáno (`02` kap. 1.2). Certifikát se může kdykoli změnit. **Vyloučeno.** |
| D | Jen detekce nebo varování uživatelské CA | – | Na iOS neexistuje API (F15). Na Androidu zbytečné (F14). **Vyloučeno.** |

**Doporučení: A.** Integritu výsledku má chránit podpis odpovědi FS, ne TLS. Ten platí i při kompromitaci veřejné CA a nezavádí riziko výpadku. Dopady:

- v `12` přesunout „Ověření podpisu potvrzovacích zpráv FS“ z „samostatné issue“ na **bránu ostrého provozu** (release s produkcí nesmí jít k uživatelům bez něj);
- B zůstává připravená záloha, kdyby ověření podpisu ve fázi 5 nešlo realizovat.

---

## 5. Android, iOS a O3 (HTTP/1.1 na iOS)

**Android (rozdělení 3c × PR 7):**

- **3c:** engine nepřebírá `TrustManager`, `HostnameVerifier`, `SSLSocketFactory` ani `CertificatePinner`, takže platí `networkSecurityConfig` aplikace (F14). Cleartext zakáže `connectionSpecs` i bez manifestu. JVM test (T10) kontroluje, že nic z toho není přenastavené.
- **PR 7:** `res/xml/network_security_config.xml` obsahuje `<base-config cleartextTrafficPermitted="false"><trust-anchors><certificates src="system"/></trust-anchors></base-config>`, **bez `<debug-overrides>`** (ani v debug, aby se PG chovalo jako produkce) a s `android:networkSecurityConfig` v manifestu. Kontrola: review a ruční ověření s proxy a uživatelskou CA, kdy se spojení musí odmítnout.

**iOS:**

- **3c:** bez `handleChallenge` (A), TLS 1.2+.
- **PR 7:** ATS bez výjimek v `Info.plist`.
- **Fáze 5:** ověření podpisu odpovědi (kap. 4).

**O3: HTTP/1.1 na iOS.** NSURLSession nabízí v ALPN `h2` a HTTP/1.1 vynutit neumí (F16). Server, který h2 nenabízí, vyjedná http/1.1 a problém nevznikne.

Postup ověření (lokálně, bez POST, jen TLS handshake):

1. `curl -sv --http2 -o /dev/null https://pg.trzbyeet.gov.cz/eet/services/EETServiceSOAP/v4 2>&1 | grep -i ALPN`, totéž pro `trzbyeet.gov.cz`;
2. `openssl s_client -connect pg.trzbyeet.gov.cz:443 -alpn h2,http/1.1 </dev/null | grep -i ALPN`;
3. výsledek (server vybral `h2` / `http/1.1` / bez ALPN) a datum zapsat do `09`.

Pokud server vybere `h2`:

- spike na iPhonu proti PG (ostrá i ověřovací zpráva) a zaznamenat `SurovaOdpoved.verze`;
- spolehlivější zdroj: `CFNETWORK_DIAGNOSTICS=3` v Xcode schématu, kde log ukazuje vyjednaný protokol.

| Var. | Popis | Hodnocení |
|---|---|---|
| **A** | Přijmout h2 na iOS, dokud FS neodpoví na dotaz 6 (`16` kap. 15). Uvést v `08` (omezení iOS). | doporučeno; nulový kód |
| B | Ktor CIO na iOS | **nejde**, CIO na Native nemá TLS (F12) |
| C | Vlastní HTTP/1.1 klient nad Network.framework (`NWConnection` + `sec_protocol_options_add_tls_application_protocol("http/1.1")`) | stovky řádků (rámování, chunked, cinterop), nové riziko; jen pokud FS h2 odmítá |

**Doporučení:** nejdřív krok 1–3. Když server h2 nenabízí, O3 se uzavře. Jinak A a dotaz na FS. C jen při odpovědi „h2 nepodporujeme / odmítáme“.

---

## 6. Model hrozeb transportu (STRIDE, pro bezpecaka)

Aktiva podle `16` kap. 11: A2 fronta a tržby, A3 neměnnost Dat, A5 údaje, A6 oddělení prostředí.

| | Hrozba | Opatření v 3c | Zbytkové riziko → kde |
|---|---|---|---|
| S | Podvržený server (MITM s uživatelskou CA, kompromitovaná CA) vrátí `Prijato` | systémová validace řetězce a hostname, nic se nepřenastavuje | iOS s uživatelskou CA → **fáze 5 (podpis odpovědi), brána ostrého provozu** (kap. 4) |
| S | Přesměrování na jiný host | `followRedirects=false`, Darwin delegate (F7, F10), parser → `REDIRECT` | – |
| T | Změna požadavku | Body podepsané (WS-Security), změna = chyba 4/Fault | jen zahození → `Nedoruceno` |
| T | Tichý druhý POST (stejné UUID a `dat_odesl`) | `retryOnConnectionFailure(false)`, bez `HttpRequestRetry`, bez pool (O4) | Darwin: CFNetwork POST neopakuje (neověřeno → S-test) |
| R | Nedohledatelnost pokusu | `transactionId`, `status`, `verze` v `SurovaOdpoved` → `pokus_odeslani` | – |
| I | Únik EIČ a částek | TLS 1.2+, bez cleartext, bez cache a cookies, bez `Logging`, výjimky bez obsahu těla | MITM s uživatelskou CA (iOS) → A přijímá |
| D | Obří nebo nekonečné tělo, gzip bomba | limit 64 KiB streamováním (dekomprimované bajty) | Darwin krátký buffer do zrušení |
| D | Pomalé kapání (slowloris), FS při útoku neodpoví | `withTimeoutOrNull` (3b) + pojistka 30 s | – |
| D | `waitsForConnectivity`, Low Data Mode | vypnuto / povoleno | – |
| E | – | žádné vykonávání obsahu; parser 3a | – |

---

## 7. Testy

**`commonTest`** (JVM i `iosSimulatorArm64`, `HttpClient(MockEngine) { eetZaklad() }`), soubor `EetTransportTest`:

| # | Test |
|---|---|
| T1 | tělo přesně 65 536 B → `Telo`; 65 537 B → `PrilisVelke`; obojí s `Content-Length` i bez (`ByteReadChannel` bez délky = chunked) |
| T2 | **nekonečné tělo** (writer bez konce) → `PrilisVelke` do 1 s, tedy důkaz, že se `SaveBody` nepoužije |
| T3 | `Content-Length: 10000000` bez `Content-Encoding` → `PrilisVelke` bez čtení těla; s `Content-Encoding: gzip` se rozhoduje až čtením |
| T4 | neplatné UTF-8 (`C3 28`, osamocené `80`) → `NeplatneKodovani`; BOM se odstraní; vícebajtový znak přes hranici bloků (`ByteReadChannel` po 1 B) se dekóduje správně |
| T5 | 302 i 307 s `Location` → `Telo(status=302/307)`, **počet požadavků v MockEngine = 1** |
| T6 | engine vyhodí `IOException` → výjimka propadne, **počet požadavků = 1** |
| T7 | 500 a 503 s tělem → `Telo` (žádná výjimka, `expectSuccess=false`) |
| T8 | požadavek: `SOAPAction`, `Content-Type: text/xml; charset=utf-8`, tělo beze změny; odpověď: `transactionId` surový, `verze` |
| T9 | `http://…` → `IllegalArgumentException` (require) bez požadavku; `zakazanePluginy()`: čistý klient → prázdné, s `HttpRequestRetry`/`HttpTimeout` nebo `followRedirects=true` → názvy |

**`jvmTest`** (skutečný OkHttp, bez nových závislostí):

| # | Test |
|---|---|
| T10 | `OkHttpClient.Builder().followRedirects(true).retryOnConnectionFailure(true).eetOkHttp().build()` (simulace výchozí konfigurace Ktor, F1) → `protocols == [HTTP_1_1]`, `!retryOnConnectionFailure`, `!followRedirects`, `!followSslRedirects`, 4× timeout = 30 s, `connectionSpecs == [MODERN_TLS]`, `certificatePinner == CertificatePinner.DEFAULT`, `hostnameVerifier is OkHostnameVerifier`, `cache == null`, `cookieJar == NO_COOKIES`, `connectionPool.idleConnectionCount() == 0` po požadavku |
| T11 | `defaultHttpClient()`: `zakazanePluginy().isEmpty()`, `pluginOrNull(HttpRedirect) == null` |
| T12 | klient z `eetOkHttp()` (přímo `OkHttpClient`, mimo `posliSoap`) na `http://127.0.0.1:…` → `UnknownServiceException` (cleartext zakázán `connectionSpecs`) |
| T13 | Lokální `java.net.ServerSocket` (jvmTest smí JVM API): přijme požadavek a zavře socket bez odpovědi → výjimka a **server viděl 1 spojení a 1 požadavek**. Varianta: 302 → klient vrátí 302, server viděl 1 požadavek. Klient = `eetOkHttp()` + v testu navíc `CLEARTEXT` (jediná odchylka; TLS pokrývá T10). |

**`iosTest`** (`iosSimulatorArm64Test`):

| # | Test |
|---|---|
| T14 | `defaultSessionConfiguration().apply { eetDarwin() }` → `URLCache == null`, `HTTPCookieStorage == null`, `!HTTPShouldSetCookies`, timeouty 30, `!waitsForConnectivity`, `allowsConstrainedNetworkAccess`, TLS min 1.2, max. spojení 1 |
| T15 | `defaultHttpClient()`: `zakazanePluginy().isEmpty()` |

**Ručně (lokálně, z ČR):**

- `PlaygroundIT`: `SurovaOdpoved.verze == "HTTP/1.1"` (OkHttp);
- spike na iPhonu, kde se zaznamená `verze` a ALPN (kap. 5);
- O3 kroky 1–3 → `09`.

Spouštět `:eet:jvmTest`, `:eet:iosSimulatorArm64Test` (`--rerun`), `:androidApp:assembleDebug` a iOS framework.

Před merge 3b je `posliSoap` volaná jen z testů. Spike se nemění.

---

## 8. Pořadí 3a → 3b / 3c (O2)

Závislosti:

- 3c z 3a nic nepotřebuje. `SurovaOdpoved` je vlastní typ, mapování na `EetResult` dělá 3b.
- 3b potřebuje 3a (typy) a z 3c `posliSoap`.

| Pořadí | Co se stane |
|---|---|
| **3a → 3c → 3b** (doporučeno) | 3c je malé a nezávislé, konfigurace enginu (bez retry, timeouty, TLS) platí hned i pro současný `EetClient` a spike, ještě před S-testy (R26). `posliSoap` do merge 3b nikdo nevolá, limit těla tedy začne platit až s 3b. 3b pak volá `posliSoap` rovnou, bez dočasného kódu. |
| 3a → 3b → 3c | 3b dočasně `post()` + `bodyAsText()`. 3c pak v souboru 3b (`EetOdesilac`) změní jedno volání na `posliSoap` a mapování `SurovaOdpoved`, tedy malá kolize v cizím souboru. Limit začne platit až s 3c. |
| 3c paralelně s 3b | Bez kolize souborů (3c nesahá na `EetClient.kt`). 3b se musí dohodnout jen na signatuře z kap. 3.4, která je tímto dokumentem zafixovaná. |

3c **nemusí čekat na merge 3a** (nepoužívá typy z 3a). Doporučení zachovat 3a → 3c kvůli pořadí review a `16` R26.

---

## 9. Otevřené otázky pro autora

| # | Otázka | Varianty | Doporučení |
|---|---|---|---|
| O1 | Pinning | **A: nepinovat + podpis odpovědi (fáze 5) jako brána ostrého provozu**; B: kotvy DigiCert; C: leaf/SPKI (vyloučeno); D: detekce (nejde) | A (kap. 4) |
| O2 | Pořadí merge | **A: 3a → 3c → 3b**; B: 3a → 3b → 3c (3b dočasně `bodyAsText`) | A (kap. 8) |
| O3 | Ochrana před klientem s `Logging`/`Retry` zvenku | **A: veřejné API 3b bez `HttpClient`, `internal` konstruktor pro testy + `zakazanePluginy()` v `init`**; B: jen kontrola `zakazanePluginy()` a KDoc; C: jen KDoc | A (realizuje 3b, spike se tím zjednoduší) |
| O4 | Znovupoužití spojení (OkHttp) | **A: bez poolu (`ConnectionPool(0, …)`)**: nové spojení i DNS u každého POST, žádné zastaralé spojení, cena 1 TLS handshake (~100–300 ms, při nízkém provozu EET zanedbatelné); B: keep-alive 10–30 s, rychlejší dávka, ale zastaralé spojení → první pokus `SIT` bez opakování | A |
| O5 | Sdílení kódu OkHttp mezi `android` a `jvm` | **A: mezilehlý source set `okhttpMain`** (jen změna `build.gradle.kts`, test T10 na JVM pokrývá i Android); B: duplicita ~15 řádků ve dvou souborech | A, nepůjde-li s AGP 9 KMP pluginem čistě, B s komentářem |
| O6 | Horní mez mezní doby | **A: 20 s** (pojistka 30 s, iOS BG task ~25 s), konstanta `MAX_MEZNI_DOBA_MS` v `eet`, `require` v 3b, omezení v Nastavení (fáze 4); B: bez meze, pojistka 60 s | A |
| O7 | Rozhraní limitu těla | **A: celá výměna `posliSoap` v 3c**; B: `HttpResponse.teloOmezene` (návrh `20`), 3b volá v `execute { }` | A (F8, kap. 3.4) |
| O8 | Neplatné UTF-8 v odpovědi | **A: `Nedoruceno(NENI_XML)` bez parseru**; B: náhrada U+FFFD a parser | A |

---

## 10. Dopady na dokumenty (pro dokumentaristu, po schválení)

Jiné dokumenty než tento se v rámci 3c nemění. Seznam pro pozdější promítnutí:

| Soubor | Změna |
|---|---|
| `16` kap. 10, E6 | „řeší `19`, PR 3c“; doplnit: Ktor OkHttp výchozí `retryOnConnectionFailure(true)` (F1), `SaveBody` → limit jen ve streamovaném `execute` (F8) |
| `16` kap. 5.11 | pojistka enginu 30 s, horní mez mezní doby 20 s (O6) |
| `16` kap. 5.12 | iOS: session z Ktor (default, ne background) + `eetDarwin()`, ne „jen výchozí URLSession“ bez úprav |
| `16` kap. 11 | řádek „U2 podvržená odpověď“: podpis odpovědi = brána ostrého provozu (O1); nové řádky „obří tělo / slowloris“ → limit + timeouty |
| `16` kap. 13, O3 | postup ověření ALPN (kap. 5), CIO vyloučeno (F12) |
| `16` kap. 15, dotaz 6 | doplnit: „Nabízí server v ALPN h2? Je h2 přípustné, když iOS HTTP/1.1 vynutit neumí?“ |
| `16` kap. 12, zdůvodnění R26 | 3c nemění veřejné API (platí); `posliSoap` je `internal` |
| `17` kap. 2 | doplnit: bez poolu spojení; limit 64 KiB z dekomprimovaných bajtů ve streamu; bez `HttpTimeout` a `Logging` (ani v debug); TLS 1.2+ přes `MODERN_TLS`/`TLSMinimumSupportedProtocolVersion`; pinning ne, integrita = podpis odpovědi (fáze 5) |
| `12` fáze 2 | PR 3c odkaz na `19`, pořadí podle O2 |
| `12` fáze 5 | „Ověření podpisu potvrzovacích zpráv FS“ → **podmínka ostrého provozu** (O1) |
| `12` fáze 3 (Ochrana dat, PR 7) | `network_security_config.xml` bez `debug-overrides`; ruční test s proxy a uživatelskou CA |
| `12` fáze 4 (Nastavení) | mezní doba 2–20 s (O6) |
| `02` kap. 1.2 | [naše] doplnit: uživatelská CA na iOS je důvěryhodná (F15), proto podpis odpovědi; CIO na iOS bez TLS |
| `08` (omezení iOS) | HTTP/1.1 nejde vynutit, výsledek ověření ALPN |
| `09` | výsledek ALPN (curl/openssl) pro PG i produkci; `verze` ze spiku na iPhonu; S-test „zastaralé spojení na iOS“ |
| `00` | řádek `19-navrh-eet-transport.md` |

Postup podle `15`: oponent + **bezpecak (povinný: síť, `eet`)** nad tímto návrhem → schválení → koder → tester + kontrolor-eet → oponent + bezpecak nad diffem.
