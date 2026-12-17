package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.certifikat.KotvyFs
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.security.Key
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.util.Base64
import javax.xml.XMLConstants
import javax.xml.crypto.AlgorithmMethod
import javax.xml.crypto.KeySelector
import javax.xml.crypto.KeySelectorResult
import javax.xml.crypto.XMLCryptoContext
import javax.xml.crypto.dsig.XMLSignatureFactory
import javax.xml.crypto.dsig.dom.DOMValidateContext
import javax.xml.crypto.dsig.keyinfo.KeyInfo
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Diferenciálně s JDK (docs/37 kap. 5.4, 10.2): vektory s `jdkPlatny` ověří `DOMValidateContext` (secure validation,
 * `wsu:Id` registrované na `soap:Body`, klíč z prvního `BinarySecurityToken`) jako platné – XSW a profilové vektory
 * jsou tedy kryptograficky platné a odmítá je až naše obrana ([OdpovediFsVektoryTest]). Certifikát JDK neověřuje.
 */
class OdpovediFsJdkTest {

    private fun dom(xml: ByteArray) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        isExpandEntityReferences = false
    }.newDocumentBuilder().parse(ByteArrayInputStream(xml))

    private class KlicZTokenu(private val klic: Key) : KeySelector() {
        override fun select(
            keyInfo: KeyInfo?,
            purpose: Purpose?,
            method: AlgorithmMethod?,
            context: XMLCryptoContext?,
        ): KeySelectorResult = KeySelectorResult { klic }
    }

    private fun surove(v: OdpovediFsVektory.Vektor): ByteArray =
        Base64.getDecoder().decode(v.b64 ?: C14nVektory.ODPOVEDI.single { it.nazev == v.zdroj }.b64)

    /** JDK: první Signature dokumentu platná (všechny Reference i SignatureValue). */
    private fun jdkPlatny(xml: ByteArray): Boolean {
        val doc = dom(xml)
        val token = doc.getElementsByTagNameNS(EetXml.NS_WSSE, "BinarySecurityToken").item(0) as Element
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(
            ByteArrayInputStream(Base64.getMimeDecoder().decode(token.textContent)),
        )
        val podpis = doc.getElementsByTagNameNS(EetXml.NS_DS, "Signature").item(0)
        val ctx = DOMValidateContext(KlicZTokenu(cert.publicKey), podpis)
        ctx.setProperty("org.jcp.xml.dsig.secureValidation", true)
        val bodies = doc.getElementsByTagNameNS(EetXml.NS_SOAP, "Body")
        for (i in 0 until bodies.length) {
            val b = bodies.item(i) as Element
            if (b.hasAttributeNS(EetXml.NS_WSU, "Id")) ctx.setIdAttributeNS(b, EetXml.NS_WSU, "Id")
        }
        ctx.setIdAttributeNS(token, EetXml.NS_WSU, "Id")
        return XMLSignatureFactory.getInstance("DOM").unmarshalXMLSignature(ctx).validate(ctx)
    }

    @Test
    fun kryptografickyPlatneVektoryJdkPrijme() {
        val platne = OdpovediFsVektory.VEKTORY.filter { it.jdkPlatny }
        assertTrue(platne.size >= 30)
        for (v in platne) assertTrue(jdkPlatny(surove(v)), "${v.nazev}: JDK podpis neověřil")
    }

    @Test
    fun xswJdkPrijmeANasOvereniOdmitne() {
        for (v in OdpovediFsVektory.VEKTORY.filter { it.nazev.startsWith("xsw_") || it.nazev == "vice_podpisu" }) {
            val xml = surove(v)
            assertTrue(jdkPlatny(xml), v.nazev)
            val p = OvereniOdpovediFs.over(xml.decodeToString(), EetEnvironment.PLAYGROUND, KotvyFs.VYCHOZI)
            assertTrue(p is PodpisOdpovedi.Neoveren, "${v.nazev}: $p")
        }
    }

    @Test
    fun overeneMutaceJdkTakePrijme() {
        // diferenciálně: každá mutace pravé odpovědi, kterou náš kód ověří (nepodepsané změny obálky, Header, tokenu,
        // SignatureValue), je kryptograficky platná i pro JDK – nepřijmeme nic, co JDK odmítne
        var overenych = 0
        for (m in OdpovediFsVektory.MUTACE) {
            val xml = m.bajty()
            val p = OvereniOdpovediFs.over(xml.decodeToString(), EetEnvironment.PLAYGROUND, KotvyFs.VYCHOZI)
            if (p !is PodpisOdpovedi.Overen) continue
            overenych++
            assertTrue(jdkPlatny(xml), "${m.nazev}: náš kód ověřil, JDK podpis odmítl")
        }
        assertTrue(overenych >= 50, "ověřených mutací $overenych")
    }

    @Test
    fun kotvaIcaShodnaSJdk() {
        // pin a podpis mezilehlé kořenem 05/2022 nezávisle přes JCA
        val cf = CertificateFactory.getInstance("X.509")
        val mezilehla = KotvyFs.VYCHOZI.kotvy.single()
        val m = cf.generateCertificate(ByteArrayInputStream(mezilehla.der))
        val korenDer = Base64.getDecoder().decode(OdpovediFsVektory.KOREN_ICA_05_2022)
        val k = cf.generateCertificate(ByteArrayInputStream(korenDer))
        m.verify(k.publicKey)
        val otisk = MessageDigest.getInstance("SHA-256").digest(mezilehla.der).joinToString("") { "%02x".format(it) }
        assertTrue(otisk == KotvyFs.PIN_ICA_PUBLIC_RSA_06_2022)
    }
}
