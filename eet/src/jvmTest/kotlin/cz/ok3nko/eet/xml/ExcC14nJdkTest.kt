package cz.ok3nko.eet.xml

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.security.Key
import java.security.cert.CertificateFactory
import java.util.Base64
import javax.xml.XMLConstants
import javax.xml.crypto.AlgorithmMethod
import javax.xml.crypto.KeySelector
import javax.xml.crypto.KeySelectorResult
import javax.xml.crypto.XMLCryptoContext
import javax.xml.crypto.dsig.Reference
import javax.xml.crypto.dsig.XMLSignature
import javax.xml.crypto.dsig.XMLSignatureFactory
import javax.xml.crypto.dsig.dom.DOMValidateContext
import javax.xml.crypto.dsig.keyinfo.KeyInfo
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Diferenciálně s JDK (docs/37 kap. 5.4): skutečné odpovědi PG ověří `DOMValidateContext` (secure validation,
 * `wsu:Id` registrované) – digest Body i podpis SignedInfo platí – a kanonické bajty JDK (vstup digestu reference,
 * kanonický SignedInfo) jsou bajtově shodné s [ExcC14n]. Klíč z `BinarySecurityToken` (JDK `SecurityTokenReference`
 * nezná); certifikát a jeho řetězec se tu neověřují (PR 1b).
 */
class ExcC14nJdkTest {

    private fun dom(xml: ByteArray) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        isExpandEntityReferences = false
    }.newDocumentBuilder().parse(ByteArrayInputStream(xml))

    /** Selektor vrátí veřejný klíč leaf z jediného `wsse:BinarySecurityToken` dokumentu. */
    private class KlicZTokenu(private val klic: Key) : KeySelector() {
        override fun select(
            keyInfo: KeyInfo?,
            purpose: Purpose?,
            method: AlgorithmMethod?,
            context: XMLCryptoContext?,
        ): KeySelectorResult = KeySelectorResult { klic }
    }

    @Test
    fun odpovediPgPlatneAKanonickeBajtyShodne() {
        val podepsane = C14nVektory.ODPOVEDI.filter { it.body != null }
        assertEquals(3, podepsane.size)
        for (v in podepsane) {
            val surove = Base64.getDecoder().decode(v.b64)
            val doc = dom(surove)
            val tokeny = doc.getElementsByTagNameNS(EetXml.NS_WSSE, "BinarySecurityToken")
            assertEquals(1, tokeny.length)
            val token = tokeny.item(0) as Element
            val cert = CertificateFactory.getInstance("X.509").generateCertificate(
                ByteArrayInputStream(Base64.getMimeDecoder().decode(token.textContent)),
            )
            val podpisy = doc.getElementsByTagNameNS(EetXml.NS_DS, "Signature")
            assertEquals(1, podpisy.length)

            val ctx = DOMValidateContext(KlicZTokenu(cert.publicKey), podpisy.item(0))
            ctx.setProperty("org.jcp.xml.dsig.secureValidation", true)
            ctx.setProperty("javax.xml.crypto.dsig.cacheReference", true)
            val body = doc.getElementsByTagNameNS(EetXml.NS_SOAP, "Body").item(0) as Element
            ctx.setIdAttributeNS(body, EetXml.NS_WSU, "Id")
            ctx.setIdAttributeNS(token, EetXml.NS_WSU, "Id")

            val podpis: XMLSignature = XMLSignatureFactory.getInstance("DOM").unmarshalXMLSignature(ctx)
            assertTrue(podpis.validate(ctx), "${v.nazev}: JDK podpis neověřil")
            val ref = podpis.signedInfo.references.single() as Reference
            assertTrue(ref.validate(ctx), "${v.nazev}: JDK digest Body neověřil")

            val koren = MiniXml.parse(surove.decodeToString(), verny = true)
            val nasBody = assertNotNull(ExcC14n.kanonizuj(koren.children.single { it.localName == "Body" }))
            val nasSi = assertNotNull(ExcC14n.kanonizuj(koren.first("SignedInfo")!!))
            assertContentEquals(ref.digestInputStream.readBytes(), nasBody, "${v.nazev}: Body ≠ JDK")
            assertContentEquals(podpis.signedInfo.canonicalizedData.readBytes(), nasSi, "${v.nazev}: SignedInfo ≠ JDK")
        }
    }
}
