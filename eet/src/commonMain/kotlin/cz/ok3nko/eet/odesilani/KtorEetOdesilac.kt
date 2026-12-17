@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.defaultHttpClient
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.EetOdesilac.Companion.MAX_TIMEOUT_MS
import cz.ok3nko.eet.odesilani.EetOdesilac.Companion.MIN_TIMEOUT_MS
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.eet.transport.SurovaOdpoved
import cz.ok3nko.eet.transport.posliSoap
import cz.ok3nko.eet.transport.zakazanePluginy
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.eet.xml.Ocisteni
import io.ktor.client.HttpClient
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource

/**
 * Jediné veřejné API implementace odesílače (docs/20 kap. 2, 3.5).
 *
 * `vytvor(p)` pro `p ∉ povolena` → `IllegalArgumentException` („nepovolené prostředí“). Množinu dodá `shared`
 * podle buildu (debug nikdy `PRODUKCE`, R22). Brána B-2 (O13): `vytvor(PRODUKCE)` → `IllegalArgumentException`,
 * dokud [OVERENI_PODPISU_ODPOVEDI] == false – `shared` to v release musí ošetřit, aplikace nesmí spadnout.
 * Při prvním `vytvor` se líně staví [eetHttpClient]; selhání enginu propadne jako jiná výjimka než IAE
 * (`shared` chytá obecně, viz [EetOdesilacFactory.vytvor]).
 */
fun ktorEetOdesilacFactory(povolena: Set<EetEnvironment>): EetOdesilacFactory {
    val kopie = povolena.toSet()
    return EetOdesilacFactory { prostredi ->
        require(prostredi in kopie) { "nepovolené prostředí $prostredi" }
        require(branaOtevrena(prostredi)) { ZPRAVA_BRANA }
        KtorEetOdesilac(prostredi)
    }
}

private const val ZPRAVA_BRANA =
    "Brána B-2: produkce je zavřená, dokud se neověřuje podpis odpovědi FS (docs/19 kap. 3.7)"

/** Brána B-2: do produkce až po ověření podpisu odpovědi FS (fáze 5). */
private fun branaOtevrena(prostredi: EetEnvironment): Boolean =
    prostredi != EetEnvironment.PRODUKCE || OVERENI_PODPISU_ODPOVEDI

/** Endpoint jen přes https (B12; vynucuje i 3c). Samostatně kvůli testu – endpointy jsou pevně ve výčtu. */
internal fun jeHttps(endpoint: String): Boolean = endpoint.startsWith("https://")

/** Jeden HTTP klient EET na proces, sdílený oběma prostředími; nezavírá se (docs/20 kap. 3.5, D8). */
internal val eetHttpClient: HttpClient by lazy { defaultHttpClient() }

/**
 * Odesílač nad Ktor a transportem 3c (`posliSoap`). Interní konstruktor jen pro testy:
 * [cas] a [realnyCas] (virtuální čas) a [vymena] (`posliSoapNa` na lokální server / podstrčená výjimka).
 */
internal class KtorEetOdesilac(
    override val prostredi: EetEnvironment,
    private val http: HttpClient = eetHttpClient,
    private val cas: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val realnyCas: () -> Long = ::epochSecondsNow,
    private val vymena: suspend (ByteArray) -> SurovaOdpoved = { http.posliSoap(prostredi, it) },
) : EetOdesilac {

    init {
        require(jeHttps(prostredi.endpoint)) { "Endpoint EET musí být https" }
        require(branaOtevrena(prostredi)) { ZPRAVA_BRANA }
        val zakazane = http.zakazanePluginy()
        require(zakazane.isEmpty()) { "Klient EET má zakázané pluginy: $zakazane" }
    }

    override fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava =
        EetPriprava.priprav(prostredi, signer, hlavicka, dataElement, cas, realnyCas)

    override suspend fun odesli(zprava: PripravenaZprava, timeoutMs: Long): OdeslaniVysledek {
        // Kontroly PŘED I/O (F10, docs/20 kap. 0.0d): jen ony smí vyhodit IAE/ISE; toto volání nic neodeslalo
        // (jednorázovost: zpráva mohla odejít dřívějším voláním). Vše za nimi
        // (výměna) končí výsledkem, nikdy IAE/ISE – volající by jinak nepoznal, zda zpráva odešla (R24).
        require(zprava.prostredi == prostredi) { "Zpráva pro ${zprava.prostredi}, odesílač pro $prostredi" } // B8
        require(timeoutMs in MIN_TIMEOUT_MS..MAX_TIMEOUT_MS) { "Mezní doba $timeoutMs ms mimo 2–20 s (§ 19 ZoET)" }
        // B10, K8: neukládat; monotónní i reálné hodiny (S1, v2.3)
        require(zprava.stariVMezich(MAX_STARI, TOLERANCE_ZPET)) { "Zpráva starší než $MAX_STARI nebo posun hodin" }
        // Brána B-2 MIMO try: ISE propadne jako chyba programu, nikdy SIT (v2.2, 3c-1). Dnes nedosažitelné (init).
        check(branaOtevrena(prostredi)) { ZPRAVA_BRANA }
        require(zprava.odeslana.compareAndSet(false, true)) { "Zpráva už byla odeslána (jednorázová)" } // B8, O10

        val mark = cas.markNow()
        var hotovo: SurovaOdpoved? = null
        val blok: Vymena? = withTimeoutOrNull(timeoutMs) {
            // uvnitř JEN výměna (O9, K3); podpis je před, parse za mezní dobou (O-3)
            try {
                Vymena.Odpoved(vymena(zprava.bytes).also { hotovo = it })
            } catch (e: CancellationException) {
                // MUSÍ být první: CancellationException je podtřída IllegalStateException (oponent k2-1)
                currentCoroutineContext().ensureActive() // náš timeout i vnější zrušení propadnou
                Vymena.Vyjimka(e) // zbloudilá CE při aktivní korutině → SIT (O-7)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // Cokoli z výměny → SIT, vč. IllegalStateException z enginu/okio (O-9) a IllegalArgumentException
                // (F10, docs/20 kap. 0.0d: POST mohl začít, další pokus musí mít prvni_zaslani=false).
                // `Error` propadne.
                currentCoroutineContext().ensureActive() // pojistka (O-5)
                Vymena.Vyjimka(e)
            }
        }
        val odpoved = hotovo
        val r = when {
            blok is Vymena.Odpoved -> mapuj(blok.o)

            blok is Vymena.Vyjimka -> EetResult.Nedoruceno(DuvodNedoruceni.SIT, popisSite(blok.e), null, null)

            // odpověď dorazila, timeout jen předběhl návrat bloku → nezahodit (O-8)
            odpoved != null -> mapuj(odpoved)

            else -> EetResult.Nedoruceno(
                DuvodNedoruceni.TIMEOUT,
                "Překročena mezní doba odezvy $timeoutMs ms",
                null,
                null,
            )
        }
        return OdeslaniVysledek(r, mark.elapsedNow().inWholeMilliseconds, zprava.velikostB)
    }

    /** MIMO mezní dobu; parse je omezený (3a) a nikdy nevyhodí – podmínka kontraktu F10 (stejně `popisSite`). */
    private fun mapuj(o: SurovaOdpoved): EetResult = when (o) {
        // 3xx: Telo("") → parser vrátí REDIRECT (3a); očištění transactionId dělá parser
        is SurovaOdpoved.Telo -> EetResponseParser.parse(o.status, o.text, o.transactionId, prostredi)

        is SurovaOdpoved.PrilisVelke ->
            EetResult.Nedoruceno(
                DuvodNedoruceni.TELO_PRILIS_VELKE,
                "tělo > 64 kB",
                o.status,
                Ocisteni.id(o.transactionId),
            )

        is SurovaOdpoved.NeplatneKodovani ->
            EetResult.Nedoruceno(
                DuvodNedoruceni.NENI_XML,
                "neplatné kódování těla",
                o.status,
                Ocisteni.id(o.transactionId),
            )
    }

    private sealed interface Vymena {
        class Odpoved(val o: SurovaOdpoved) : Vymena

        class Vyjimka(val e: Exception) : Vymena
    }

    override fun toString() = "KtorEetOdesilac($prostredi)"
}
