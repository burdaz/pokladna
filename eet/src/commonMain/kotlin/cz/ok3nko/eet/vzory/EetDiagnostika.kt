package cz.ok3nko.eet.vzory

import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MessageIds

/** Výsledek [EetDiagnostika.goldenTest]: jen shoda se vzorem FS, bez obsahu zprávy. */
class GoldenVysledek internal constructor(val digestOk: Boolean, val podpisOk: Boolean) {
    val shoda: Boolean get() = digestOk && podpisOk

    override fun toString() = "GoldenVysledek(digest=$digestOk, podpis=$podpisOk)"
}

/**
 * Úzké veřejné API pro diagnostiku (spike `DiagnostikaScreen`). `EetMessageBuilder` je `internal`
 * (bezpecak N1a, docs/20 v2.3): podepsanou obálku mimo `eet` nevrací nic kromě `EetPriprava`.
 */
object EetDiagnostika {

    /**
     * Golden test podpisu: podepíše vzorovou zprávu FS pro [eic] a porovná DigestValue a SignatureValue se vzorem.
     * Funguje jen s testovacími certifikáty playgroundu ze vzorů FS ([FsVzory]).
     *
     * BLOKUJÍCÍ (podpis, AndroidKeyStore = IPC): volat mimo Main. Výjimka signeru propadne.
     *
     * @return `null`, pokud [eic] není EIČ žádného vzoru FS.
     */
    fun goldenTest(signer: EetSigner, eic: String?): GoldenVysledek? {
        val vzor = FsVzory.ALL.firstOrNull { it.eic == eic } ?: return null
        val msg = EetMessageBuilder(signer).build(
            vzor.hlavicka,
            EetXml.dataElement(vzor.data),
            MessageIds(vzor.bodyId, "X509-T", "SIG-T", "KI-T", "STR-T"),
        )
        return GoldenVysledek(
            digestOk = msg.digestBase64 == vzor.digestValue,
            podpisOk = msg.xml.contains("<ds:SignatureValue>${vzor.signatureValue}</ds:SignatureValue>"),
        )
    }
}
