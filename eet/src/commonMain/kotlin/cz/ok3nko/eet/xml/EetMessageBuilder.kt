package cz.ok3nko.eet.xml

import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64

/** Podepsaná SOAP zpráva připravená k odeslání. */
class SignedMessage(
    val xml: String,
    val uuidZpravy: String,
    val digestBase64: String,
    val ids: MessageIds,
) {
    val bytes: ByteArray by lazy { xml.encodeToByteArray() }
}

/**
 * Sestaví a podepíše datovou zprávu (WS-Security, XMLDSig):
 *  1. kanonický `<soap:Body>` → SHA-256 → DigestValue,
 *  2. kanonický `<ds:SignedInfo>` → RSA-SHA256 → SignatureValue,
 *  3. obálka s certifikátem v `BinarySecurityToken`.
 *
 * Podepisovat až těsně před odesláním: certifikát musí být platný v okamžiku zpracování na serveru.
 */
class EetMessageBuilder(private val signer: EetSigner) {

    fun build(
        hlavickaAttributes: Map<String, String>,
        dataElement: String,
        ids: MessageIds = MessageIds.random(),
    ): SignedMessage {
        val uuid = requireNotNull(hlavickaAttributes["uuid_zpravy"]) { "Hlavička bez uuid_zpravy" }
        val body = EetXml.body(ids.bodyId, EetXml.hlavickaElement(hlavickaAttributes), dataElement)
        val digest = Base64.encode(Sha256.digest(body.encodeToByteArray()))
        val signedInfo = EetXml.signedInfo(ids.bodyId, digest)
        val signature = Base64.encode(signer.sign(signedInfo.encodeToByteArray()))
        val xml = EetXml.envelope(
            ids = ids,
            certificateBase64 = Base64.encode(signer.certificateDer),
            signedInfo = signedInfo,
            signatureBase64 = signature,
            body = body,
        )
        val message = SignedMessage(xml, uuid, digest, ids)
        check(message.bytes.size <= EetXml.MAX_MESSAGE_BYTES) {
            "Zpráva má ${message.bytes.size} B, limit FS je ${EetXml.MAX_MESSAGE_BYTES} B"
        }
        return message
    }
}
