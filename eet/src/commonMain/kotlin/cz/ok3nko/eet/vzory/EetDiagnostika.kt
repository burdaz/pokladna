package cz.ok3nko.eet.vzory

import cz.ok3nko.eet.crypto.LoadedCertificate
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MessageIds

/** Výsledek [EetDiagnostika.goldenTest]: jen shoda se vzorem FS, bez obsahu zprávy. */
class GoldenVysledek internal constructor(val digestOk: Boolean, val podpisOk: Boolean) {
    val shoda: Boolean get() = digestOk && podpisOk

    override fun toString() = "GoldenVysledek(digest=$digestOk, podpis=$podpisOk)"
}

/**
 * Úzké veřejné API pro diagnostiku (spike `DiagnostikaScreen`). `EetMessageBuilder` i fragmenty obálky
 * v `EetXml` jsou `internal` (bezpecak N1a, docs/20 v2.3): podepsanou obálku mimo `eet` nevrací nic
 * kromě `EetPriprava`.
 */
object EetDiagnostika {

    /**
     * Golden test podpisu: podepíše vzorovou zprávu FS pro EIČ certifikátu a porovná DigestValue
     * a SignatureValue se vzorem. Funguje jen s testovacími certifikáty playgroundu ze vzorů FS ([FsVzory]).
     * Bere celý načtený certifikát (z `P12Loader`), aby nešlo předat EIČ jiného certifikátu než signeru.
     *
     * BLOKUJÍCÍ (podpis, AndroidKeyStore = IPC): volat mimo Main. Výjimka signeru propadne.
     *
     * @return `null`, pokud EIČ certifikátu není EIČ žádného vzoru FS (nebo ho nešlo zjistit).
     */
    fun goldenTest(certifikat: LoadedCertificate): GoldenVysledek? {
        val vzor = FsVzory.ALL.firstOrNull { it.eic == certifikat.eic } ?: return null
        val msg = EetMessageBuilder(certifikat.signer).build(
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
