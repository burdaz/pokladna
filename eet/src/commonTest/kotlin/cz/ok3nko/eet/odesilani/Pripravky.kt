package cz.ok3nko.eet.odesilani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.transport.eetZaklad
import cz.ok3nko.eet.xml.EetXml
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import kotlin.concurrent.Volatile
import kotlin.test.assertIs
import kotlin.time.TimeSource

/** Společné přípravky testů odesílání (docs/20 kap. 6). */
internal object Pripravky {
    const val NOW = 1_799_465_129L
    const val EIC = "CZ00000019"
    const val CASTKA = "450.00"

    val data = TrzbaData(
        eicPopl = EIC,
        idJednotky = 181,
        idPokl = "MOBIL1",
        poradCis = "2710000123",
        datTrzby = 1_799_465_128,
        celkTrzbaHalere = 45_000,
    )
    val dataEl: String = EetXml.dataElement(EetXml.dataAttributes(data))

    fun hlavicka(overeni: Boolean? = null) = TrzbaHlavicka.prvni(NOW, overeni)

    /** Připravená zpráva (fake signer); selže, pokud příprava neprojde. Reálné hodiny stojí na [NOW] = `dat_odesl`. */
    fun zprava(
        prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
        cas: TimeSource.WithComparableMarks = TimeSource.Monotonic,
        signer: EetSigner = FakeSigner(),
        realnyCas: () -> Long = { NOW },
    ): PripravenaZprava =
        assertIs<Priprava.Ok>(EetPriprava.priprav(prostredi, signer, hlavicka(), dataEl, cas, realnyCas)).zprava

    /** Úsek mezi `</v4:Hlavicka>` a `</v4:Trzba>` (= vložená Data). */
    fun dataVObalce(xml: String): String =
        xml.substring(xml.indexOf("</v4:Hlavicka>") + "</v4:Hlavicka>".length, xml.indexOf("</v4:Trzba>"))
}

/** Klient nad MockEngine se základem EET (bez přesměrování, bez zakázaných pluginů). */
internal fun mockKlient(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): HttpClient =
    HttpClient(MockEngine(handler)) { eetZaklad() }

/** Fake signer: podpis = SHA-256 dat zopakovaný na 256 B (pro každou obálku jiný), počítá volání. */
internal class FakeSigner(
    private val cert: ByteArray = ByteArray(10) { it.toByte() },
    private val chybaSign: (() -> Exception)? = null,
    private val chybaCert: (() -> Exception)? = null,
) : EetSigner {
    @Volatile var volaniSign = 0

    override val certificateDer: ByteArray
        get() {
            chybaCert?.let { throw it() }
            return cert
        }

    override fun sign(data: ByteArray): ByteArray {
        volaniSign++
        chybaSign?.let { throw it() }
        val h = Sha256.digest(data)
        return ByteArray(256) { h[it % h.size] }
    }
}
