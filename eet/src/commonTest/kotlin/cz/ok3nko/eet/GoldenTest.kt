package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.format.EetValidation
import cz.ok3nko.eet.odesilani.LIMIT_ZPRAVY_B
import cz.ok3nko.eet.vzory.FsVzory
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MiniXml
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Kanonická serializace musí dát přesně tytéž bajty jako vzorové zprávy FS. Běží na všech platformách. */
class GoldenTest {

    @Test
    fun digestBodyOdpovidaVzorumFs() {
        FsVzory.ALL.forEach { v ->
            val body = EetXml.body(v.bodyId, EetXml.hlavickaElement(v.hlavicka), EetXml.dataElement(v.data))
            assertEquals(v.digestValue, Base64.encode(Sha256.digest(body.encodeToByteArray())), v.eic)
        }
    }

    @Test
    fun presnyKanonickyTvarBody() {
        val v = FsVzory.CZ00000019
        val expected =
            "<soapenv:Body xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
                "xmlns:v4=\"http://fs.gov.cz/eet/schema/v4\" " +
                "xmlns:wsu=\"http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd\" " +
                "wsu:Id=\"id-73E2DBECC9F62C5AB8177998819768224\">" +
                "<v4:Trzba><v4:Hlavicka dat_odesl=\"2026-07-01T09:02:18Z\" overeni=\"false\" " +
                "prvni_zaslani=\"true\" uuid_zpravy=\"03965780-6457-4842-bd80-5f9195c0b8c8\"></v4:Hlavicka>" +
                "<v4:Data celk_trzba=\"188580.00\" cerp_zuct=\"302.00\" dat_trzby=\"2026-07-01T09:02:18Z\" " +
                "eic_popl=\"CZ00000019\" id_jednotky=\"303\" id_pokl=\"/5604/MA65\" porad_cis=\"00/2224/SO57\" " +
                "urceno_cerp_zuct=\"25.00\"></v4:Data></v4:Trzba></soapenv:Body>"
        assertEquals(expected, EetXml.body(v.bodyId, EetXml.hlavickaElement(v.hlavicka), EetXml.dataElement(v.data)))
    }

    @Test
    fun vzoryProjdouValidaci() {
        FsVzory.ALL.forEach { v ->
            assertEquals(emptyList<String>(), EetValidation.validate(v.hlavicka, v.data), v.eic)
        }
    }

    @Test
    fun obalkaJeWellFormedAObsahujeDigest() {
        val v = FsVzory.CZ00000019
        val fakeSigner = object : EetSigner {
            override val certificateDer: ByteArray = Base64.decode(v.certificateBase64)
            override fun sign(data: ByteArray): ByteArray = ByteArray(256)
        }
        val msg = EetMessageBuilder(fakeSigner).build(v.hlavicka, EetXml.dataElement(v.data))
        val root = MiniXml.parse(msg.xml)
        assertEquals("Envelope", root.localName)
        assertEquals(msg.digestBase64, root.first("DigestValue")?.text)
        assertTrue(msg.bytes.size <= LIMIT_ZPRAVY_B, "zpráva ${msg.bytes.size} B")
    }
}
