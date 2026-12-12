# 20 – Návrh: API odesílání EET (PR 3b `refactor/eet-odesilani`, E5)

**Verze 1, 12. 12. 2026 – NÁVRH**, čeká na review (`oponent`, `bezpecak`) a schválení autorem.

Rozsah: nález E5 z `16` kap. 10 – `EetOdesilac.priprav`/`odesli`, mezní doba přes `withTimeoutOrNull`, typované chyby podpisu (D-f, N14), náhrada `EetClient` a úprava diagnostického spiku v `shared` (R26 B; po `feat/shared-zaklad` v `DiagnostikaScreen.kt`, kap. 7.3).

Staví na **PR 3a** (`18`, větev `fix/eet-odpoved`, zatím nemergnuto): `EetResult` s `httpStatus`/`transactionId`, `Nedoruceno(DuvodNedoruceni)`, `EetResponseParser.parse` nikdy nevyhodí, `Ocisteni`.

Závazný rámec: `CLAUDE.md` (EET – pravidla), `17` kap. 3–4, `16` kap. 3.4, 5.2–5.5, 5.10, 5.11, R5, R24, R27, D-f, N14.

Omezení: šablony `EetXml` beze změny; bez nových závislostí; v `eet/commonMain` žádné JVM API; `eet` neloguje.

Označení **[ověřit]** = tvrzení o API Ktor/Android/iOS/coroutines, které není ověřené ve zdroji nebo testem; koder ho ověří testem z kap. 6 a výsledek zapíše do PR.

---

## 0. Změny

- **v1** (12. 12. 2026): první verze. Rozhraní s PR 3c (`19` v1) je **předpoklad, slaďuje se s 3c** (session 3c ho předběžně potvrdila, autor ho neschválil), viz kap. 7.2:
  - výměnu dělá `posliSoap` z 3c (SaveBody u `post()` načítá celé tělo);
  - veřejné API nepřijímá `HttpClient`, klient vlastní `eet`;
  - spike se upravuje v `DiagnostikaScreen.kt` po `feat/shared-zaklad`.

---

## 1. Cíl a rozsah

Cíl: `core` dostane jediné, typované a otestované rozhraní pro jeden pokus o odeslání:

1. **`priprav`** podepíše zprávu až těsně před odesláním (nikdy ve frontě). Uložený `<v4:Data>` vloží bajtově beze změny, zkontroluje 12 kB a vrátí sealed výsledek. Nikdy nevyhodí výjimku.
2. **`odesli`** odešle zprávu do prostředí, ke kterému je vázaná, s mezní dobou `timeoutMs ≥ 2000` (§ 19). Vrátí `EetResult` + metadata. Vyhodí jen `CancellationException` (vnější zrušení) a porušení předpokladů (`IllegalArgumentException`, chyba programu).
3. Chyby podpisu jsou typované. „Klíč dočasně nedostupný“ vzniká **jen** z iOS `errSecInteractionNotAllowed` (−25308) a Android `isTransientFailure()` na API 33+ (D-f).

**Mimo rozsah:**

| Co | Kam |
|---|---|
| konfigurace enginu, `followRedirects(false)`, `retryOnConnectionFailure(false)`, timeouty enginu, limit těla 64 kB | 3c (`19`) |
| aliasy klíčů, `containsAlias`, ukládání klíče do Keychain/AndroidKeyStore pod aliasem, opakovaný import | PR 4 (E7, E9, N13) |
| fronta, `Klasifikace`, `DuvodPokusu`, blokace, plánování | PR 6 (`core`) |
| validace oblasti Data | `core` T1 a obnova (`16` kap. 5.4, 6.6.2); `priprav` Data jen vkládá |
| ověření podpisu odpovědi FS | fáze 5 |

---

## 2. Typy a signatury

Balíček **`cz.ok3nko.eet.odesilani`** (`eet/commonMain`). `core` závisí na `eet` (`api(project(":eet"))`), takže rozhraní vidí. Implementace je v `eet`, `shared` dodá jen `HttpClient` (kap. 3.5).

```kotlin
/** Jeden odesílač = jedno prostředí. Endpoint výhradně z [prostredi]. Bezstavový, vláknově bezpečný. */
interface EetOdesilac {
    val prostredi: EetEnvironment

    /**
     * Sestaví a podepíše zprávu. BLOKUJÍCÍ (AndroidKeyStore = IPC), nevolat z hlavního vlákna.
     * Nikdy nevyhodí výjimku (Error propadne). [dataElement] se vloží bajtově beze změny.
     */
    fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava

    /**
     * Jedna HTTP výměna s mezní dobou [timeoutMs]. Nikdy neopakuje.
     * Vyhodí jen CancellationException (vnější zrušení) a IllegalArgumentException
     * (timeoutMs mimo rozsah, zpráva z jiného prostředí, opakované použití zprávy).
     */
    suspend fun odesli(zprava: PripravenaZprava, timeoutMs: Long): OdeslaniVysledek

    companion object {
        const val MIN_TIMEOUT_MS = 2_000L          // § 19 ZoET
        const val MAX_TIMEOUT_MS = MAX_MEZNI_DOBA_MS   // 20 000, konstanta z 3c transport/ (předpoklad); pojistka enginu 30 s
    }
}

fun interface EetOdesilacFactory { fun vytvor(prostredi: EetEnvironment): EetOdesilac }

/** Výsledek přípravy (varianta B, kap. 5 D1). */
sealed interface Priprava {
    class Ok(val zprava: PripravenaZprava) : Priprava
    class Chyba(val druh: DruhChybyPripravy, val popis: String) : Priprava   // popis: kap. 3.3, max. 200
}

enum class DruhChybyPripravy { KLIC_DOCASNE_NEDOSTUPNY, KLIC_CHYBI, PODPIS, VELIKOST }

/**
 * Podepsaná zpráva vázaná na prostředí. Konstruktor internal: vzniká jen v [EetPriprava],
 * tedy vždy podepsaná a s kontrolou velikosti. Jednorázová (jedno uuid = jedno odeslání).
 */
class PripravenaZprava internal constructor(
    val prostredi: EetEnvironment,
    val uuidZpravy: String,
    val datOdesl: Long,
    val prvniZaslani: Boolean,
    val overeni: Boolean?,
    internal val bytes: ByteArray,            // UTF-8 obálky = přesně to, co odejde
) {
    val velikostB: Int get() = bytes.size
    override fun toString() = "PripravenaZprava($prostredi, $uuidZpravy, prvni=$prvniZaslani, $velikostB B)"  // bez Dat
}

/** = EetResult + metadata pokusu (18 kap. 8). Nahrazuje `Pokus`. */
data class OdeslaniVysledek(val result: EetResult, val durationMillis: Long, val requestBytes: Int)

/** Čistá funkce přípravy (bez HTTP). Používá ji KtorEetOdesilac i fake odesílače v testech core. */
object EetPriprava {
    fun priprav(prostredi: EetEnvironment, signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava
}

/** Veřejné API nepřijímá HttpClient (dohoda s 3c, kap. 3.5). */
fun ktorEetOdesilac(prostredi: EetEnvironment): EetOdesilac       // klient = sdílený eetHttpClient
fun ktorEetOdesilacFactory(): EetOdesilacFactory

// internal:
internal val eetHttpClient: HttpClient by lazy { defaultHttpClient() }   // jeden na proces, nezavírá se (kap. 3.5)
internal class KtorEetOdesilac(override val prostredi: EetEnvironment, private val http: HttpClient) : EetOdesilac {
    init { require(http.zakazanePluginy().isEmpty()) { "Zakázané pluginy HttpClient" } }   // 3c: HttpRequestRetry, HttpRedirect, HttpTimeout
}
```

Podpis (`cz.ok3nko.eet.crypto`):

```kotlin
enum class DruhChybyPodpisu { KLIC_DOCASNE_NEDOSTUPNY, KLIC_CHYBI, PODPIS }

/** Jediná výjimka, kterou smí vyhodit EetSigner.sign (kontrakt v KDoc EetSigner). Bez cause. */
class EetPodpisException(
    val druh: DruhChybyPodpisu,
    val platformniKod: Long?,       // OSStatus (iOS), KeyStoreException.numericErrorCode (Android 33+)
    val puvod: String,              // simpleName řetězce příčin, max. 3 úrovně, např. "SignatureException<KeyStoreException"
) : Exception("Podpis: $druh, kód ${platformniKod ?: "-"}, $puvod")

/** Čistá klasifikace (commonMain, testovatelná na JVM i iOS); platformy jen dodají fakta. */
internal object KlasifikacePodpisu {
    fun android(sdkInt: Int, keystore: KeystoreFakta?, klicNenalezen: Boolean): DruhChybyPodpisu
    fun ios(osStatus: Long?): DruhChybyPodpisu
}
internal class KeystoreFakta(val transient: Boolean, val numericCode: Int)
```

Ostatní změny typů:

| Typ | Změna |
|---|---|
| `EetClient`, `Pokus` | **odstranit** (kap. 5 D3) |
| `expect fun defaultHttpClient()`, `expect fun epochSecondsNow()` | přesun z `EetClient.kt` do nového `eet/commonMain/.../Platform.kt`, signatury beze změny (actualy v `Platform.*.kt` patří 3c) |
| `EetMessageBuilder` / `SignedMessage` | beze změny API (golden testy, spike sekce 2). **Odstranit `check` 12 kB** z `build` – kontrola je typovaná v `EetPriprava` |
| `EetSigner` | jen KDoc: `sign` smí vyhodit jen `EetPodpisException`, je blokující |
| `TrzbaHlavicka` | beze změny (`prvni`/`opakovani` zůstávají; UUID a `dat_odesl` v provozu dodává `core` z T4) |

---

## 3. Pravidla

### 3.1 `priprav` (`EetPriprava.priprav`)

```
priprav(prostredi, signer, h, dataElement):
  try {
    if (!EetValidation.UUID.matches(h.uuidZpravy)) → Chyba(PODPIS, "neplatná hlavička: uuid")   // chyba programu, O4
    zprava = EetMessageBuilder(signer).build(EetXml.hlavickaAttributes(h), dataElement)   // náhodné MessageIds
    bytes  = zprava.bytes
    if (bytes.size > EetXml.MAX_MESSAGE_BYTES) → Chyba(VELIKOST, "zpráva ${bytes.size} B > 12288 B")
    → Ok(PripravenaZprava(prostredi, h.uuidZpravy, h.datOdesl, h.prvniZaslani, h.overeni, bytes))
  } catch (e: EetPodpisException) → Chyba(e.druh.naPripravu(), popis(e))
    catch (e: Exception)          → Chyba(PODPIS, "sestavení: " + puvod(e))   // cizí výjimka signeru i chyba vlastního kódu
```

- **Data beze změny:** `dataElement` se vloží do `EetXml.body` jako řetězec. Neparsuje se, nenormalizuje ani neescapuje. Opakování mění jen hlavičku (`uuid_zpravy`, `dat_odesl`, `prvni_zaslani` dodává `core` v `TrzbaHlavicka`).
- **Podpis až zde:** fronta drží jen `data_xml`. Obálka vzniká pro každý pokus znovu (nové `MessageIds`, nový podpis aktuálním certifikátem).
- **Velikost:** kontroluje se celá obálka v bajtech UTF-8 (`≤ 12 288`, `01` kap. 2). Hranice 12 288 projde, 12 289 → `VELIKOST`.
- **Žádná síť, žádné korutiny:** funkce je čistá až na volání `signer` (a náhodu `MessageIds`). Proto ji fake odesílače v `core` volají s falešným signerem.
- **Bez `Error`:** `OutOfMemoryError` apod. propadnou (nechytá se `Throwable`).
- **`CancellationException` vzniknout nemůže** (ne-suspend). Kdyby ji cizí signer vyhodil, chytí ji `catch (e: Exception)` → `PODPIS`. To je správně, protože nejde o zrušení volající korutiny.

### 3.2 `odesli` (`KtorEetOdesilac`)

```kotlin
override suspend fun odesli(zprava: PripravenaZprava, timeoutMs: Long): OdeslaniVysledek {
    require(zprava.prostredi == prostredi) { "Zpráva je pro jiné prostředí" }            // bez dat ve zprávě
    require(timeoutMs in MIN_TIMEOUT_MS..MAX_TIMEOUT_MS) { "Mezní doba mimo 2–20 s (§ 19 ZoET)" }
    zprava.oznacOdeslanou()                                                               // jednorázová, jinak IAE
    val mark = TimeSource.Monotonic.markNow()
    val r: EetResult = withTimeoutOrNull(timeoutMs) { vymena(zprava) }   // blok vrací EetResult (NE-null)
        ?: Nedoruceno(TIMEOUT, "Překročena mezní doba odezvy $timeoutMs ms", httpStatus = null, transactionId = null)
    return OdeslaniVysledek(r, mark.elapsedNow().inWholeMilliseconds, zprava.velikostB)
}

private suspend fun vymena(z: PripravenaZprava): EetResult = try {
    // posliSoap = 3c (transport/EetTransport.kt): preparePost().execute { readRemaining(max+1) },
    // SOAPAction, text/xml; charset=utf-8; předpoklad, slaďuje se s 3c
    when (val o = http.posliSoap(prostredi.endpoint, z.bytes /* nebo xml: String, slaďuje se */)) {
        is SurovaOdpoved.Telo -> EetResponseParser.parse(o.status, o.text, o.transactionId)   // parser čistí txId (3a)
        is SurovaOdpoved.PrilisVelke -> Nedoruceno(TELO_PRILIS_VELKE, "tělo > 64 kB", o.status, Ocisteni.id(o.transactionId))
        is SurovaOdpoved.NeplatneKodovani -> Nedoruceno(NENI_XML, "neplatné kódování těla", o.status, Ocisteni.id(o.transactionId))
    }
} catch (e: Exception) {
    currentCoroutineContext().ensureActive()   // náš timeout i vnější zrušení propadnou jako CancellationException
    Nedoruceno(SIT, popisVyjimky(e), httpStatus = null, transactionId = null)   // vč. „zbloudilé“ CancellationException z Ktoru
}
```

Předpoklad (slaďuje se s 3c, `19`): 3c dodá v `transport/` funkci `internal suspend fun HttpClient.posliSoap(url, xml, maxBajtu = 65_536): SurovaOdpoved`, sealed `SurovaOdpoved` (`Telo`/`PrilisVelke`/`NeplatneKodovani`, každá s `status`, surovým `transactionId` a `verze`), `MAX_MEZNI_DOBA_MS = 20_000`, `zakazanePluginy()` a `HttpClientConfig.eetZaklad()` (`followRedirects = false`, `expectSuccess = false`). 3b je jen použije, do `transport/`, `Platform.*.kt` ani `defaultHttpClient()` nesahá. Důvod: plugin SaveBody v Ktor 3.5.1 u `post()` načte celé tělo dřív, než ho volající dostane, takže účinný limit je jen v `execute { }`.

Pravidla a důvody:

| # | Pravidlo | Důvod |
|---|---|---|
| O-1 | `require(timeoutMs ≥ 2000)` v `odesli`, ne v konstruktoru | § 19; timeout se liší pro první pokus a opakování (R5) |
| O-2 | `withTimeoutOrNull` obaluje **celou** výměnu: DNS, TCP, TLS, odeslání, hlavičky, čtení těla i parse | mezní doba = odezva na odeslanou zprávu. Připojení se počítá dovnitř, což je konzervativní. Parse je lineární a omezený (`18` kap. 8). |
| O-3 | **Podpis není v mezní době** | `priprav` běží před `odesli`; `durationMillis` měří jen `odesli` |
| O-4 | Blok `withTimeoutOrNull` má typ `EetResult` (ne-null) | **Past:** kdyby blok vracel `null`, splynul by s timeoutem. Každá varianta `SurovaOdpoved` se mapuje **uvnitř** bloku. Typ hlídá kompilátor. |
| O-5 | `try/catch` je **uvnitř** bloku a začíná `ensureActive()` | **Past:** když engine po zrušení timeoutem vyhodí ne-cancellation výjimku (OkHttp `IOException("Canceled")`, Darwin `NSURLErrorCancelled`) [ověřit], `withTimeoutOrNull` ji vyhodí místo `null`. Job preferuje první výjimku, která není `CancellationException` [ověřit testem]. `ensureActive()` v zrušeném bloku vyhodí `TimeoutCancellationException` naší mezní doby, ze které je `null` → `TIMEOUT`. |
| O-6 | **Vnější zrušení (T9) vždy propadne** | `ensureActive()` vyhodí `CancellationException` vnějšího jobu (i `TimeoutCancellationException` vnějšího `withTimeout` z `core`/BG tasku). `withTimeoutOrNull` ji nepřevede na `null`, protože nepatří jeho korutině. Tím se odstraňuje vada E5 (zachycení `TimeoutCancellationException`). |
| O-7 | `CancellationException` z Ktoru při **aktivní** korutině → `SIT` | Neznamená zrušení volajícího. Kdyby se znovu vyhodila, tiše by ukončila pokus jako `PRERUSENO`. |
| O-8 | Timeout naší mezní doby → `TIMEOUT`. Timeout enginu (OkHttp `SocketTimeoutException`, Darwin `NSURLErrorTimedOut`, případně `HttpRequestTimeoutException`, který je v Ktor 3 `IOException` [ověřit]) → `SIT` s `simpleName` v popisu | Dohoda s 3c: pojistka enginu > `MAX_TIMEOUT_MS`, bez pluginu `HttpTimeout`. Pro `core` je to stejné (`NEDORUCENO`, globální backoff). |
| O-9 | Nikdy jiná výjimka. Chytá se `Exception`, ne `Throwable` | `Error` propadne. `parse` nevyhodí (3a). |
| O-10 | `TIMEOUT` a `SIT` mají `httpStatus = null`, `transactionId = null`. Varianty `SurovaOdpoved` nesou status a txId, které 3b u variant bez parseru očistí přes `Ocisteni.id` | `posliSoap` je atomická, mezistav (hlavičky bez těla) 3b nevidí. Zjednodušení proti `18` kap. 2 je přijatelné. |
| O-11 | Tělo požadavku = `PripravenaZprava.bytes`, `requestBytes = bytes.size` | Jedno kódování, velikost odpovídá kontrole 12 kB. Pokud `posliSoap` přijme `String`, `requestBytes` = délka UTF-8 téhož řetězce (slaďuje se). |
| O-12 | Výměna jen přes `posliSoap` (3c) | Limit těla je účinný jen uvnitř `execute { }` (SaveBody), viz předpoklad výše |
| O-13 | Klient vždy s `eetZaklad()` (`expectSuccess = false`, `followRedirects = false`) a kontrolou `zakazanePluginy()` v `init` | Klient s `expectSuccess = true` by u 4xx/5xx ztratil tělo (`Fault`, `Chyba`) → chybné `SIT`. `Logging` detekovat nejde, hlídá ho review. |
| O-14 | Žádné opakování, žádný retry, jeden požadavek | `17` kap. 2; transport (3c) |
| O-15 | Endpoint jen `prostredi.endpoint`; žádný parametr URL ani override | `16` kap. 7 vrstva 3 a 8. Testy s reálným enginem předají interním konstruktorem klient s interceptorem (kap. 6.3), produkční kód override nemá. |

**Popis výjimky** (`popisVyjimky`): `simpleName` řetězce příčin (max. 3) + `message` **jen nejvnější výjimky**, přes `Ocisteni.text(…, LIMIT_POPIS)`. Zprávy Ktoru a enginu obsahují nanejvýš URL a hostitele, ne tělo požadavku [ověřit].

**Souběh timeoutu a odpovědi:** timeout může nastat i po doběhnutí bloku, ale před návratem výsledku (dokumentace `withTimeoutOrNull`). Odpověď s POK se pak zahodí jako `TIMEOUT`. Je to přípustné, protože příští pokus dostane POK díky deduplikaci FS (`16` kap. 5.7). Riziko je uvedené v kap. 9.

### 3.3 Chyby podpisu a texty

**Kde se mapuje:** v actual implementacích `EetSigner` (dnes v `P12Loader.{android,ios,jvm}.kt`). Tělo `sign()` se zabalí:

```kotlin
override fun sign(data: ByteArray): ByteArray = try { /* stávající kód */ }
    catch (e: EetPodpisException) { throw e }
    catch (e: Exception) { throw chybaPodpisuAndroid(e) }   // resp. chybaPodpisuIos / Jvm
```

Fakta z platformy vytahují nové soubory `PodpisChyby.android.kt` / `PodpisChyby.ios.kt`. Rozhoduje čistá `KlasifikacePodpisu` v `commonMain`. Zásah do `P12Loader.*` je tím jen pár řádků v `sign()`, takže PR 4 (E9), který `P12Loader` přepíše na aliasy, převezme `chybaPodpisu*` beze změny. Úplně oddělit od E9 to nejde: podepisovače dnes žijí v `P12Loader.*`. Jiné místo pro mapování zatím neexistuje.

**Android** (`chybaPodpisuAndroid`):

```
fakta:
  klicNenalezen = getKey(alias) == null                     // dnes NPE z „null as PrivateKey“ → explicitní kontrola
  ks = první android.security.KeyStoreException v řetězci cause (max. 8 úrovní, ochrana proti cyklu)
       – POUZE když Build.VERSION.SDK_INT >= 33, v metodě @RequiresApi(33)
       – na 31–32 se na třídu vůbec nesahá (NoClassDefFoundError při instanceof [ověřit]; lint NewApi)
  KeystoreFakta(ks.isTransientFailure, ks.numericErrorCode)
KlasifikacePodpisu.android(sdk, fakta, klicNenalezen):
  klicNenalezen || fakta?.numericCode == 6 (ERROR_KEY_DOES_NOT_EXIST) → KLIC_CHYBI
  sdk >= 33 && fakta?.transient == true                               → KLIC_DOCASNE_NEDOSTUPNY
  jinak (vč. requiresUserAuthentication, API 31–32)                    → PODPIS
```

`android.security.KeyStoreException` (API 33) má `isTransientFailure()`, `getNumericErrorCode()`, `requiresUserAuthentication()` a `getRetryPolicy()` (ověřeno v referenci Android). Že ji `Signature.initSign/sign` a `KeyStore.getKey` nesou jako `cause` (`InvalidKeyException`, `SignatureException`, `ProviderException`, `UnrecoverableKeyException`), je **[ověřit]** na zařízení s API 33+. `requiresUserAuthentication` → `PODPIS`, ne dočasně: klíč nikdy nemá `setUserAuthenticationRequired` ani `setUnlockedDeviceRequired` (`16` kap. 5.10), takže tento stav znamená vadu (O8).

**iOS** (`chybaPodpisuIos`):

```
fakta: osStatus = CFErrorGetCode(err), je-li CFErrorGetDomain(err) == kCFErrorDomainOSStatus [ověřit doménu]
       (u SecKeyCreateSignature; v PR 4 i OSStatus z SecItemCopyMatching při načtení klíče)
KlasifikacePodpisu.ios(osStatus):
  −25308 errSecInteractionNotAllowed → KLIC_DOCASNE_NEDOSTUPNY
  −25300 errSecItemNotFound          → KLIC_CHYBI        // relevantní až s Keychain (PR 4)
  jinak                              → PODPIS
```

Dnes je klíč na iOS jen v paměti (spike). −25308 tedy v praxi vznikne až po PR 4 (Keychain `AfterFirstUnlockThisDeviceOnly`). 3b připravuje mapování a testuje ho přes `KlasifikacePodpisu`. Uvolnění `CFErrorRef` zůstává (`CFBridgingRelease`).

**JVM:** vždy `PODPIS` (bez dočasné varianty), `platformniKod = null`.

**Co nesmí být v textu** (`EetPodpisException.message`, `Priprava.Chyba.popis`):

- žádný klíč, heslo, certifikát, podepisovaná data (SignedInfo), Data tržby, EIČ ani alias;
- žádný `message` cizí výjimky, jen `simpleName` řetězce (max. 3), `druh` a číselný kód; `CFError` description také ne;
- `cause = null`, aby se cizí zpráva nedostala do logu ani přes stack trace;
- délka: `Ocisteni.text(…, LIMIT_POPIS = 200)`.

`popis` se ukládá do `pokus_odeslani.text` (≤ 300).

### 3.4 Dispatcher

- `priprav` je **ne-suspend a blokující**. `core` ho volá ve `withContext(Dispatchers.IO)` (na K/N dostupné od coroutines 1.7 [ověřit verzi v `libs.versions.toml`]), ne na dispatcheru zápisů DB (`limitedParallelism(1)`), aby podpis neblokoval zápisy.
- Podpis nelze přerušit (IPC keystore, `SecKeyCreateSignature`). Případné zaseknutí AndroidKeyStore není kryté mezní dobou (O-3). Kryje ho až limit dávky nebo BG tasku v `core` (riziko v kap. 9).
- `dat_odesl` vzniká v T4 před podpisem. Podpis trvá řádově desítky ms, odchylka je zanedbatelná.
- Spike (`DiagnostikaScreen.kt`, kap. 7.3) volá `priprav` ve `withContext(Dispatchers.Default)` jako dnes `P12Loader.load`.

### 3.5 Vlastnictví `HttpClient`, `shared`

- **Veřejné API `HttpClient` nepřijímá** (předpoklad, slaďuje se s 3c). `shared` dodá přes Koin jen factory: `single<EetOdesilacFactory> { ktorEetOdesilacFactory() }`. Klient ze `shared` se do `eet` nedostane, takže tam nejde ani přidat plugin.
- **Rozhodnutí:** jeden klient na proces (`internal val eetHttpClient by lazy { defaultHttpClient() }`), sdílený všemi odesílači a oběma prostředími (R22). **Nezavírá se**, žije s procesem (Android i iOS proces ukončí systém). Factory je bezstavová, takže `AutoCloseable` nepotřebuje. Alternativa „klient na factory + factory `AutoCloseable` + Koin `onClose`“ přináší jen kód navíc bez přínosu.
- Interní konstruktor `KtorEetOdesilac(prostredi, http)` slouží jen testům. V `init` kontroluje `zakazanePluginy()` z 3c (`HttpRequestRetry`, `HttpRedirect`, `HttpTimeout`), test svůj klient zavírá sám.
- Konfigurace klienta (engine, `eetZaklad()`, timeouty enginu jako pojistka 30 s) je výhradně ve `defaultHttpClient()` (3c).
- `core` drží jeden `EetOdesilac` na `PokladnaCore` a kontroluje `odesilac.prostredi == prostrediDb` (`16` kap. 5.5).

---

## 4. Mapování na `16` kap. 5.2 a 5.5

### 4.1 Příprava → pokus (T4a)

| `Priprava.Chyba.druh` | `pokus_odeslani` | `Vysledek` (`core`) | Tržba / blokace (`16` 5.2, 5.3) |
|---|---|---|---|
| `KLIC_DOCASNE_NEDOSTUPNY` | `LOKALNI_CHYBA` / `KLIC_DOCASNE_NEDOSTUPNY` | `KlicDocasneNedostupny` | `CEKA`, za 1 min; 2× v popředí odemčeno → `PODPIS` (D-f) |
| `KLIC_CHYBI` | `LOKALNI_CHYBA` / `KLIC_CHYBI` | `LokalniChyba(KLIC_CHYBI)` | `CEKA`, blokace `PODPIS`, pokus po 15 min (N14) |
| `PODPIS` | `LOKALNI_CHYBA` / `PODPIS` | `LokalniChyba(PODPIS)` | totéž |
| `VELIKOST` | `LOKALNI_CHYBA` / `VELIKOST` | `LokalniChyba(VELIKOST)` | `CEKA`, blokace `SYSTEMOVA` |

`text` = `popis`. `prvni_zaslani` další pokus = `true` (R24: `LOKALNI_CHYBA` nic neodeslala). `DuvodPokusu.z(druh)` je mapování 1 : 1 jmen, bez heuristiky.

### 4.2 Upravený pseudokód `odesliJednu` (náhrada řádků 842–848 v `16`)

```kotlin
val pokus = repo.zabrat(...) ?: return UzBezi                                        // T4
...
val p = withContext(Dispatchers.IO) { odesilac.priprav(cert.signer, pokus.hlavicka, t.dataXml) }
val zprava = when (p) {
    is Priprava.Ok -> p.zprava
    is Priprava.Chyba -> {
        val d = DuvodPokusu.z(p.druh)
        withContext(NonCancellable) { repo.naLokalniChybu(pokus.id, d, p.popis) }; zapsano = true   // T4a
        return if (d == KLIC_DOCASNE_NEDOSTUPNY) KlicDocasneNedostupny else LokalniChyba(d)
    }
}
val o = odesilac.odesli(zprava, timeoutMs)
v = Klasifikace.vyhodnot(o.result, zprava.uuidZpravy, prostrediDb)   // 18 kap. 4
// trvani_ms ← o.durationMillis, velikost_b ← o.requestBytes, http_status/transaction_id ← o.result
```

- **Žádné `catch (e: Exception)` kolem `priprav`.** Odpadá riziko, že `core` spolkne `CancellationException` nebo vlastní chybu jako chybu podpisu.
- Zrušení během `withContext(IO)` (podpis) propadne do `finally` → `PRERUSENO`. Nic přitom neodešlo, ale R24 to bere jako „mohlo odejít“, takže další pokus má `prvni_zaslani = false`. Je to vzácné (ms okno) a pro FS neškodné. Případné zpřesnění (příznak „odesláno“) patří do PR 6, ne do `eet`.
- `odesli` vyhodí `IllegalArgumentException` jen při chybě programu. `core` ji nechytá (T9 → `PRERUSENO`, test v PR 6).

### 4.3 Odeslání → klasifikace

`OdeslaniVysledek.result` jde do `Klasifikace.vyhodnot` podle `18` kap. 4 beze změny. Nové chování 3b: `Nedoruceno(TIMEOUT)` jen z naší mezní doby, `Nedoruceno(SIT)` z ostatních výjimek, `httpStatus` podle O-10. `core` nic dalšího nerozlišuje.

---

## 5. Varianty a rozhodnutí

| # | Otázka | Varianty | Doporučeno | Důvod / dopad |
|---|---|---|---|---|
| D1 | Chyby přípravy | A: sealed hierarchie výjimek z `priprav` (`16` 5.5, `DuvodPokusu.z(e)`); **B: sealed `Priprava` + jediná typovaná `EetPodpisException` jen mezi signerem a `priprav`**; C: `EetSigner.sign` vrací sealed výsledek | **B** | Exhaustivní `when` v `core`, žádný `catch (Exception)`, který by mohl spolknout zrušení nebo chybu programu. `VELIKOST` není výjimečný stav. Výjimka zůstává jen tam, kde ji vynucuje `EetSigner.sign(): ByteArray`. C mění rozhraní, na kterém stojí golden testy (`PodpisTestovacimP12`), bez přínosu. Dopad: úprava `16` 3.4 a 5.5 (kap. 8). |
| D2 | Vazba zprávy na prostředí | **A: pole `prostredi` + `require` v `odesli` + internal konstruktor**; B: phantom typ `PripravenaZprava<P>`; C: zpráva drží referenci na instanci odesílače | **A** | Jednoduché a s testem. B nejde rozumně vyjádřit s výčtem `EetEnvironment`. C je přísnější, než vyžaduje R1 (stejné prostředí = stejný endpoint). |
| D3 | Osud `EetClient` a `Pokus` | **A: odstranit**; B: tenká fasáda nad `EetOdesilac`; C: ponechat s `@Deprecated` | **A** | Jediná cesta k síti. Fasáda by byla druhé API se stejnými pastmi (timeout, podpis), které by šlo omylem použít v `shared`. Uživatelé jsou jen spike a dva testy. |
| D4 | Dispatcher podpisu | **A: `priprav` ne-suspend, volající přepne na IO**; B: `suspend priprav` s `withContext(IO)` uvnitř | **A** | Shoda s `16` 3.4, čistá funkce, deterministické testy. B skryje volbu dispatcheru, ale nic neřeší (podpis stejně nejde přerušit). Riziko volání z Main hlídá KDoc a review `shared`. |
| D5 | Konstrukce mezní doby | **A: `withTimeoutOrNull` + `catch` uvnitř s `ensureActive()`**; B: `withTimeout` + `catch TimeoutCancellationException` (dnešní, E5); C: Ktor `HttpTimeout.requestTimeoutMillis` | **A** | B spolkne i vnější `withTimeout` z `core` a T9 nepropadne. C hlásí `HttpRequestTimeoutException` (`IOException`), který nejde spolehlivě odlišit od timeoutu enginu, a je v rozporu s dohodou s 3c. |
| D6 | Horní mez `timeoutMs` | A: bez meze; **B: 2–20 s, v `eet` i v CHECK `mezni_doba_ms`**; C: jen konstanta pro 3c | **B** | Pojistka enginu (3c, 30 s) musí být výš než každý `timeoutMs`. Jinak by se z `TIMEOUT` stalo `SIT`, což je funkčně stejné, ale zkresluje to audit. Neomezená mezní doba by blokovala dávku i BG task (~25 s). O2. |
| D7 | Výměna a čtení odpovědi | `post` + `bodyAsText` ve 3b; **`posliSoap` z 3c (`execute { }` s limitem)** | **`posliSoap`** | SaveBody u `post()` načte celé tělo do paměti. Transport je pak na jednom místě (3c), 3b jen mapuje. |
| D8 | Kdo vlastní `HttpClient` | A: `shared` (Koin) a předává ho; **B: `eet`, jeden na proces, nezavírá se** | **B** | `shared` nemůže přidat plugin. Interní konstruktor jen pro testy (kap. 3.5). |

---

## 6. Testy

Vše v `commonTest` (JVM + `iosSimulatorArm64`), pokud není uvedeno jinak. `MockEngine` v testech timeoutu dostane `dispatcher = StandardTestDispatcher(testScheduler)`, aby `delay` a `withTimeoutOrNull` běžely ve virtuálním čase [ověřit `MockEngineConfig.dispatcher`]. Jinak reálný čas s `timeoutMs = 2000`.

### 6.1 `EetPripravaTest` (nový)

1. **Data bajtově beze změny:** stejný `dataElement`, hlavičky `prvni(t)` a `opakovani(t+60)` → v obou zprávách je úsek mezi `</v4:Hlavicka>` a `</v4:Trzba>` bajtově roven `dataElement.encodeToByteArray()`. Platí i pro Data s `&amp;`, `&quot;`, `&#xA;` a pro nepovinné atributy.
2. **Opakování:** `uuid_zpravy` ve zprávě = `hlavicka.uuidZpravy`, liší se mezi pokusy; `prvni_zaslani="false"`; `dat_odesl` = `PragueTime` formát `t+60`; `overeni` chybí, když je null.
3. **Nová obálka pro každý pokus:** `bodyId` a `SignatureValue` (fake signer vrací hash vstupu) se mezi pokusy liší; signer zavolán přesně jednou na `priprav`.
4. **Velikost:** fake signer s certifikátem nastaveným tak, aby obálka měla 12 288 B → `Ok`; 12 289 B → `Chyba(VELIKOST)`. Pokud nejde trefit přesně kvůli Base64, pak `≤` a `>` a samostatný test interní kontroly na hranici.
5. **Chyby signeru:** `EetPodpisException` každého `druh` → odpovídající `DruhChybyPripravy`; `RuntimeException("TAJNE-123")` → `PODPIS`, `popis` neobsahuje „TAJNE-123“; výjimka z `certificateDer` → `PODPIS`; `popis` ≤ 200.
6. **Neplatné `uuid_zpravy`** → `Chyba(PODPIS)`, signer nezavolán.
7. **Vazba:** `Ok.zprava.prostredi`, `prvniZaslani`, `datOdesl`, `velikostB == bytes.size`; `toString()` neobsahuje `eic_popl` ani `celk_trzba`.

### 6.2 `EetOdesilacTest` (náhrada `EetClientTest`, `MockEngine`)

Odesílač vzniká interním konstruktorem `KtorEetOdesilac(prostredi, HttpClient(MockEngine) { eetZaklad() })`.

1. **Šťastná cesta:** `SOAPAction`, `Content-Type: text/xml; charset=utf-8`, tělo požadavku == `zprava.bytes`, `requestBytes == bytes.size`; mock vrátí `Potvrzeni` s UUID z požadavku → `Prijato`, `httpStatus = 200`, `transactionId`.
2. **Hostitel a cesta** požadavku = `EetEnvironment.X.endpoint` pro oba výčty (`16` kap. 7 vrstva 8).
3. **Jiné prostředí:** zpráva z `PLAYGROUND` do odesílače `PRODUKCE` → `IllegalArgumentException`, mock nezavolán.
4. **`require` mezní doby:** 1999 → IAE; 2000 a 20 000 projdou; 20 001 → IAE. Mock není zavolán.
5. **Timeout:** handler `awaitCancellation()` → `Nedoruceno(TIMEOUT, httpStatus = null, transactionId = null)`, `durationMillis ≥ timeoutMs`.
6. **Timeout s „hlučným“ enginem:** handler při zrušení vyhodí `IOException("Canceled")` → stále `TIMEOUT` (past O-5).
7. **Vnější zrušení:** `launch { odesli(…) }`, handler čeká, `job.cancel()` → job skončí zrušený, výsledek nevznikne. Totéž s handlerem, který při zrušení vyhodí `IOException`. Vnější `withTimeout(2500) { odesli(…, 10_000) }` → propadne `TimeoutCancellationException` vnějšího scope, ne `Nedoruceno`.
8. **Výjimka enginu:** `RuntimeException("x")`, `IOException` → `Nedoruceno(SIT)`, `popis` začíná `simpleName`. Zbloudilá `CancellationException` z handleru při aktivní korutině → `SIT` [ověřit chování Ktoru].
9. **Varianty `SurovaOdpoved`:** tělo > 64 kB → `Nedoruceno(TELO_PRILIS_VELKE, httpStatus = 200)`; neplatné kódování → `Nedoruceno(NENI_XML)`; `transactionId` s `\r\n` a 100 znaky je očištěný a zkrácený na 64 (O-10). Pomalé tělo → `TIMEOUT`.
10. **Klient se zakázaným pluginem** (`HttpRequestRetry`, `HttpTimeout`, výchozí `HttpRedirect`) → interní konstruktor vyhodí IAE (O-13).
11. **Jednorázovost:** druhé `odesli` se stejnou zprávou → IAE, mock zavolán jednou.
12. **Výsledek beze změny:** `Prijato`, `Odmitnuto`, `SoapFault`, `NeplatnaOdpoved` a `Nedoruceno(REDIRECT)` projdou z parseru 1 : 1 (regrese 3a).

### 6.3 Reálný engine (`jvmTest`, OkHttp = engine Androidu)

Interní konstruktor s `HttpClient(OkHttp) { eetZaklad(); engine { addInterceptor(přepis URL na http://127.0.0.1:<port>) } }` a lokální `java.net.ServerSocket` (bez nové závislosti). Produkční kód override endpointu nemá (O-15).

- Server přijme spojení a mlčí → `TIMEOUT` po ~`timeoutMs` (± 500 ms), ne `SIT`. Ověřuje O-5 s výjimkou, kterou OkHttp opravdu vyhodí.
- Server spojení resetuje → `SIT`.
- Vnější `cancel()` během čekání → propadne.
- iOS (Darwin) obdobně jen pokud jde lokální server v simulátoru bez výjimky ATS [ověřit]. Jinak ručně proti playgroundu (kap. 6.5).

### 6.4 `KlasifikacePodpisuTest` (commonTest)

- Android: `(sdk 33, transient = true)` → `DOCASNE`; `(32, transient = true)` → `PODPIS` (na 31–32 nikdy dočasně); `(33, code 6)` → `KLIC_CHYBI`; `klicNenalezen` → `KLIC_CHYBI` (i na 31); `(33, transient = false)` → `PODPIS`; bez faktů → `PODPIS`.
- iOS: −25308 → `DOCASNE`; −25300 → `KLIC_CHYBI`; −25293, −50, null → `PODPIS`.
- `EetPodpisException.message`: jen `druh`, kód a `puvod`; `cause == null`; `puvod` ≤ 3 úrovně a ochrana proti cyklu v řetězci `cause`.

### 6.5 Regrese a integrace

| Test | Změna |
|---|---|
| `GoldenTest`, `PodpisTestovacimP12` (`SignatureJvmTest`, `SignatureIosTest`) | beze změny, musí projít (`EetMessageBuilder` API stejné) |
| `verify_template.py`, `verify_fs_samples.py` | spustit, šablony `EetXml` se nemění |
| `PlaygroundIT` (ručně, z ČR) | přepsat na `ktorEetOdesilac(PLAYGROUND)` + `priprav`/`odesli`; tvrzení z 3a zůstávají; navíc: 2. pokus má bajtově stejná Data, `requestBytes ≤ 12 288`, `prvniZaslani = false`; ověřovací mód s `timeoutMs = 2000` (min. mezní doba proti reálnému serveru) |
| `shared` (`DiagnostikaScreen.kt`, po rebase na `feat/shared-zaklad`) | `:androidApp:assembleDebug`, iOS framework; ručně sekce „Playground FS“ (výstup ve stejném formátu jako dřív, srovnatelné S-testy) |

Spouštět `tools/claude/gradle.sh :eet:jvmTest :eet:iosSimulatorArm64Test --rerun`.

---

## 7. Návaznost

### 7.1 PR 3a

3b staví na typech z `18` kap. 2. Odstraňuje `EetClient.kt`, který 3a mění. Proto 3b vychází z větve 3a nebo z `main` po merge 3a. `EetClientTest.kt` a `PlaygroundIT.kt` z 3a se přepíšou (kap. 6).

### 7.2 PR 3c (`19`) – předpoklad, slaďuje se s 3c

Předběžně potvrzeno session 3c, autor zatím neschválil:

1. Mezní doba = jediný primární limit, vlastní ho 3b: `withTimeoutOrNull(timeoutMs) { http.posliSoap(...) }`.
2. Timeouty enginu (OkHttp/Darwin) jsou jen pojistka 30 s, vždy výš než `MAX_MEZNI_DOBA_MS = 20_000`. Bez pluginu `HttpTimeout`. Pojistka → `Nedoruceno(SIT)`.
3. Výměnu dělá 3c: `internal suspend fun HttpClient.posliSoap(url, xml, maxBajtu = 65_536): SurovaOdpoved` v `transport/EetTransport.kt`. 3b mapuje **uvnitř** bloku (O-4):

   | `SurovaOdpoved` | Mapování v 3b |
   |---|---|
   | `Telo` | `EetResponseParser.parse(status, text, transactionId)` (txId čistí parser) |
   | `PrilisVelke` | `Nedoruceno(TELO_PRILIS_VELKE, status, Ocisteni.id(txId))` |
   | `NeplatneKodovani` | `Nedoruceno(NENI_XML, status, Ocisteni.id(txId))` |
   | výjimka | `Nedoruceno(SIT)` po `ensureActive()` |
   | `null` z `withTimeoutOrNull` | `Nedoruceno(TIMEOUT)` |

   Pole `verze` (HTTP protokol) 3b zatím nepoužívá. Případný sloupec v DB řeší PR 2 nebo 6.
4. 3c dodá i `MAX_MEZNI_DOBA_MS`, `zakazanePluginy()` a `HttpClientConfig.eetZaklad()` (`followRedirects = false`, `expectSuccess = false`). Konfigurace enginu je jen v `Platform.*.kt` (actual), `defaultHttpClient()` má signaturu beze změny. 3b nesahá do `transport/`, `Platform.*.kt` ani do `defaultHttpClient()`. 3c nesahá do `EetClient.kt` ani do `odesilani/*`.
5. **Pořadí merge 3a → 3c → `feat/shared-zaklad` → 3b**: 3c ho předloží autorovi jako otevřenou otázku, 3b doporučuje totéž (O6). Při opačném pořadí by 3c musela sahat do `KtorEetOdesilac.kt`. Pozici `feat/shared-zaklad` vysvětluje kap. 7.3.

**Soubory, aby se 3b a 3c nepotkaly:**

| PR | Soubory |
|---|---|
| 3b | `odesilani/*.kt` (nové), `Platform.kt` (nový, common expect), smazat `EetClient.kt`, `xml/EetMessageBuilder.kt`, `crypto/EetSigner.kt` (KDoc), `crypto/EetPodpisException.kt`, `crypto/KlasifikacePodpisu.kt` (nové), `crypto/PodpisChyby.{android,ios}.kt` (nové), `crypto/P12Loader.{android,ios,jvm}.kt` (jen `sign()`), testy `EetPripravaTest`, `EetOdesilacTest`, `KlasifikacePodpisuTest`, `OdesilacOkHttpTest` (jvm), `PlaygroundIT`, `shared/.../DiagnostikaScreen.kt` (kap. 7.3; `App.kt` 3b nemění) |
| 3c | `Platform.{android,ios,jvm}.kt` (actual), `transport/*.kt` (nové), vlastní testy v **samostatných** souborech (ne `EetClientTest`/`PlaygroundIT`) |

Jediný bod dotyku je volání `posliSoap` v `KtorEetOdesilac.kt`. Při pořadí 3c → 3b ho přidá 3b nad hotovou funkcí.

### 7.3 `feat/shared-zaklad` (diagnostický spike)

Větev `feat/shared-zaklad` přesouvá spike z `shared/App.kt` do `shared/commonMain/.../DiagnostikaScreen.kt`. Proto:

- 3b **nemění `App.kt`**. Úprava spiku (sekce „Playground FS“, náhrada `EetClient.odeslat`) se týká `DiagnostikaScreen.kt` a provede se **až po merge `feat/shared-zaklad`** (rebase 3b na `main`).
- Úprava je malá: `ktorEetOdesilac(PLAYGROUND)` (`SharedHttp` ze spiku odpadá), `priprav` ve `withContext(Dispatchers.Default)`, `when (Priprava)`, `odesli(…, 10_000)`. Výpis zůstává `"Výsledek (… ms, … B): …"`. Sekce golden testu (`EetMessageBuilder`) se nemění.
- Do té doby se 3b v `shared` nepřeloží. Implementaci `eet` a testy `:eet:*` to neblokuje, `:androidApp:assembleDebug` a iOS framework se ověří až po rebase.
- Pořadí merge: **3a → 3c → `feat/shared-zaklad` → 3b** (3c a `feat/shared-zaklad` jsou na sobě nezávislé).

### 7.4 PR 4 (E9) a PR 6 (`core`)

- PR 4 převezme `chybaPodpisuAndroid/Ios` do nového načítání klíče podle aliasu: `getKey == null` → `KLIC_CHYBI`, `SecItemCopyMatching` −25308 → `DOCASNE`. Pro `CertifikatProvider.aktivni()` (`StavKlice`) použije stejnou `KlasifikacePodpisu`.
- PR 6 implementuje kap. 4.2. Fake odesílač v testech `core` volá `EetPriprava.priprav` s falešným signerem a `odesli` simuluje. Interní konstruktor s `MockEngine` je z `core` nedostupný, takže integrační kontroly z `16` kap. 9 (host = prostředí, Data v těle = `data_xml`, ≤ 12 kB, bez retry a redirectů) pokrývají testy v `eet` (kap. 6.2, 6.3). `core` testuje proti fake odesílači.

---

## 8. Dopady na ostatní dokumenty (pro dokumentaristu, po merge 3a a schválení)

| Soubor | Změna |
|---|---|
| `16` kap. 3.4 | `EetOdesilac` podle kap. 2: `priprav(...) : Priprava`, `odesli(zprava: PripravenaZprava, …)`, `MIN/MAX_TIMEOUT_MS`, `EetOdesilacFactory`. Nadpis kapitoly upřesnit: implementace je v `eet` (balíček `odesilani`), `HttpClient` vlastní `eet` (jeden na proces, nezavírá se), `shared` dodá přes Koin jen `ktorEetOdesilacFactory()` |
| `16` kap. 5.5 | řádky 842–848 nahradit kap. 4.2 (`when (Priprava)`, `DuvodPokusu.z(druh)`, `priprav` ve `withContext(Dispatchers.IO)`, `text = popis`); `trvani_ms`/`velikost_b` z `OdeslaniVysledek` |
| `16` kap. 4.3 | podle O2: `mezni_doba_ms` `CHECK (mezni_doba_ms BETWEEN 2000 AND 20000)`; schéma v1 zatím není v `core` (PR 2), migrace není potřeba |
| `16` kap. 5.11 | mezní doba měří celou HTTP výměnu (DNS, TLS, odeslání, odpověď, parse), ne podpis; rozsah 2–20 s; timeout naší mezní doby = `TIMEOUT`, pojistka enginu = `SIT` |
| `16` kap. 5.2 | řádky klíče: zdroj „dočasně“ = `Priprava.Chyba(KLIC_DOCASNE_NEDOSTUPNY)`; Android `requiresUserAuthentication` = `PODPIS` |
| `16` kap. 9 | fake odesílač: `EetPriprava.priprav` + falešný signer; řádek „Prostředí, integrace“ (`MockEngine`) přesunout do testů `eet` (kap. 6.2, 6.3), protože interní konstruktor je z `core` nedostupný |
| `16` kap. 10 | E5 → „řeší `20`, PR 3b“ |
| `17` kap. 3 | + „podpis není součástí mezní doby; podepisuje se pro každý pokus znovu (nové `MessageIds`)“ → `20` kap. 3.1, 3.4 |
| `17` kap. 4 | mezní doba: „měří celou HTTP výměnu, 2–20 s (O2); vnější zrušení nikdy nevede na výsledek pokusu“ → `20` kap. 3.2 |
| `12` | PR 3b: odkaz na `20`; po merge odškrtnout E5 |
| `00` | řádek `20-navrh-eet-odesilani.md` |
| `CLAUDE.md` (Moduly, řádek `eet`) | `EetClient` (Ktor) → `EetOdesilac` (`priprav`/`odesli`, Ktor). Až po merge, dokumentarista, ne uprostřed jiného úkolu |
| `18` kap. 8 | odkaz na `20` (názvy `OdeslaniVysledek`, `PripravenaZprava`) |

---

## 9. Otevřené otázky pro autora

| # | Otázka | Varianty | Doporučení |
|---|---|---|---|
| O1 | Výsledek přípravy | A: výjimky podle `16` 5.5; **B: sealed `Priprava`** | **B**: exhaustivní, `core` nic nechytá (D1); mění `16` 3.4 a 5.5 |
| O2 | Horní mez mezní doby | A: bez meze; **B: 20 s** (eet + CHECK v DB, UI 2–20 s, pojistka 3c 30 s); C: 30 s (pojistka 45 s) | **B**: BG task na iOS má ~25 s, opakování používá 10 s (R5) |
| O3 | `EetClient` a `Pokus` | **A: odstranit**; B: fasáda | **A** (D3) |
| O4 | Neplatný vstup `priprav` (UUID) | **A: `PODPIS`**; B: nový `duvod` `SESTAVENI` v CHECK | **A**: jen chyba programu, stejná blokace; B jen pokud ho chceš v auditu rozlišit (PR 2 ještě nemergnuto, CHECK jde levně rozšířit) |
| O5 | Neplatné kódování těla | – | **vyřešeno dohodou s 3c:** `NeplatneKodovani` → `Nedoruceno(NENI_XML)` |
| O6 | Pořadí merge | **A: 3a → 3c → `feat/shared-zaklad` → 3b**; B: 3a → 3b → 3c | **A** (shodně s 3c): 3c pak nesahá do souborů 3b; spike je po `feat/shared-zaklad` v `DiagnostikaScreen.kt` (kap. 7.3) |
| O7 | `cause` u `EetPodpisException` | **A: bez `cause`, jen `simpleName` řetězce + kód**; B: s `cause` (jen lokální log) | **A**: nic cizího se nedostane do logu ani do DB |
| O8 | Android `requiresUserAuthentication()` | **A: `PODPIS`** (D-f striktně); B: dočasně | **A**: klíč nikdy nemá vazbu na odemčení (`16` 5.10), stav znamená vadu, N14 to zkusí za 15 min |

### Rizika

| Riziko | Dopad | Opatření |
|---|---|---|
| Ktor/engine po zrušení vyhodí jinou výjimku nebo zabalí zrušení (O-5–O-7) | `SIT` místo `TIMEOUT`, nebo zrušení nepropadne | `ensureActive()` v `catch`; testy 6.2/5–8 a s reálným OkHttp 6.3; Darwin ručně |
| Timeout těsně po přijetí POK | POK zahozen, tržba `CEKA` | příští pokus dostane POK deduplikací FS (`16` 5.7) |
| AndroidKeyStore se zasekne v `priprav` | dávka stojí bez mezní doby | IO dispatcher, limit dávky a BG tasku v `core`; mimo `eet` |
| `android.security.KeyStoreException` na API 31–32 | `NoClassDefFoundError` | přístup jen za `SDK_INT >= 33` v metodě `@RequiresApi(33)`, lint `NewApi` |
| −25308 dnes nevzniká (klíč v paměti) | mapování iOS bez reálného ověření | čistá `KlasifikacePodpisu` s testy; reálně v PR 4 a S-testu se zamčeným telefonem (`09`) |
| Plugin v klientu (`HttpTimeout`, `HttpRequestRetry`, `Logging`) | rozbije D5 a pravidla transportu, `Logging` může logovat Data | veřejné API klient nepřijímá, `zakazanePluginy()` v `init`; `Logging` detekovat nejde, hlídá ho review `defaultHttpClient()` (3c) |
| Dohoda s 3c se změní | přepis `vymena` a testů 6.2 | změny jen v `KtorEetOdesilac.kt`, mapování je v jedné tabulce (kap. 7.2) |

---

## Odkazy

- `16` kap. 3.4, 5.2–5.5, 5.10, 5.11, 7, 9, 10; `17` kap. 2–4; `18` kap. 2, 4, 8; `19` (3c, souběžně)
- Android `android.security.KeyStoreException` (API 33): https://developer.android.com/reference/android/security/KeyStoreException
- kotlinx.coroutines `withTimeoutOrNull` (asynchronní timeout, kooperativní zrušení): https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/with-timeout-or-null.html
- Ktor `HttpStatement` (proudové čtení v `execute`), `HttpRequestTimeoutException` (Ktor 3: `IOException`): https://api.ktor.io/ktor-client-core/io.ktor.client.plugins/-http-request-timeout-exception/index.html
- Apple Developer Forums k −25308 a `AfterFirstUnlockThisDeviceOnly` (vlákna 748434, 697263)
