package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.vzory.FsVzory
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Parser DER nad skutečnými certifikáty (docs/31 kap. 8.1): 3 PG leaf z `FsVzory` a 4 veřejné CA (C6 A).
 * Očekávané hodnoty z `openssl x509 -dates -serial` a Python `cryptography` (otisky = docs/02 kap. 2.1).
 */
class DerCteniTest {

    private class Leaf(val vzorDer: ByteArray, val serio: String, val od: Long, val doCas: Long, val ski: String)

    private val leafy = mapOf(
        "CZ00000019" to Leaf(
            der(FsVzory.CZ00000019.certificateBase64),
            "15584c0a86bb6e65cc5c7097792cb26481a9a6ac",
            1_778_665_223,
            1_810_287_623,
            "eaed786792573aa7d33e425197f5f471ee727bdb",
        ),
        "CZ683555118" to Leaf(
            der(FsVzory.CZ683555118.certificateBase64),
            "15584c0a86bb6e65cc5c7097792cb26481a9a6ad",
            1_778_665_419,
            1_810_287_819,
            "49a3e0b20f7d0186c2a6c1bb6bcf392fb5293b9c",
        ),
        "CZ8551015704" to Leaf(
            der(FsVzory.CZ8551015704.certificateBase64),
            "15584c0a86bb6e65cc5c7097792cb26481a9a6ae",
            1_778_665_519,
            1_810_287_919,
            "ace653e79eab4a8f95622bb26aee11a38d19880e",
        ),
    )

    private fun der(b64: String) = Base64.decode(b64)

    private fun ok(der: ByteArray, max: Int = MAX_DER_CA_B): X509Udaje =
        assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, max), "DER ${der.size} B").udaje

    @Test
    fun pgLeafPoleAPlatnost() {
        val pgSub = ok(VerejneCa.PG_SUB)
        leafy.forEach { (eic, l) ->
            val u = ok(l.vzorDer, MAX_DER_CERTIFIKATU_B)
            assertEquals(eic, u.eic)
            assertEquals(eic, u.subjekt.cn)
            assertEquals(l.serio, u.serioveCislo)
            assertEquals(l.od, u.platnyOd, eic)
            assertEquals(l.doCas, u.platnyDo, eic)
            assertEquals(366L * 86_400, u.platnyDo - u.platnyOd, eic) // 366 dní (docs/02 kap. 2.1)
            assertEquals(X509Udaje.OID_RSA, u.algoritmusKlice)
            assertEquals(2048, u.rsaBitu)
            assertContentEquals(byteArrayOf(1, 0, 1), u.rsaExponent)
            assertEquals(256, u.rsaModul!!.size)
            assertEquals(listOf("1.2.203.19122063.10.2.102.0.1"), u.politiky)
            assertEquals(setOf(KeyUsage.DIGITAL_SIGNATURE, KeyUsage.NON_REPUDIATION), u.keyUsage)
            assertNull(u.jeCa)
            assertTrue(u.kritickaNeznama.isEmpty())
            assertEquals(l.ski, u.ski!!.naHex())
            // provázání: AKI leaf = SKI PG SubCA, vydavatel leaf = subjekt PG SubCA
            assertContentEquals(pgSub.ski, u.aki)
            assertContentEquals(pgSub.subjekt.der, u.vydavatel.der)
            assertEquals("playground EETv2 NCA SubCA RSA 05/2026", u.vydavatel.cn)
            assertFalse(u.jeSelfSigned)
            assertEquals(Sha256.digest(l.vzorDer).naHex(), u.otiskSha256)
            assertContentEquals(l.vzorDer, u.der)
        }
    }

    @Test
    fun otiskyPgLeaf() {
        assertEquals(
            "7ec806e61e00a9d9851cb9073dbba66da0ae0604a62d62cd02a93c8edc061c05",
            ok(leafy.getValue("CZ00000019").vzorDer).otiskSha256,
        )
        assertEquals(
            "3f026d9a42e18c2a5c0f727e15d305432a813d24386e09486212e88faf7a52a9",
            ok(leafy.getValue("CZ8551015704").vzorDer).otiskSha256,
        )
    }

    @Test
    fun pgLeafZobrazeniSubjektu() {
        val u = ok(leafy.getValue("CZ00000019").vzorDer)
        assertEquals("C=CZ,CN=CZ00000019,description=pravnicka osoba", u.subjekt.zobrazeni())
        assertEquals(
            "C=CZ,organizationIdentifier=NTRCZ-19122063,O=Správa státních služeb vytvářejících důvěru," +
                "CN=playground EETv2 NCA SubCA RSA 05/2026",
            u.vydavatel.zobrazeni(),
        )
    }

    @Test
    fun ctyriCa() {
        data class Ca(val der: ByteArray, val serio: String, val od: Long, val doCas: Long, val bitu: Int)
        val pgRootSerio = "5a4170cf3525fdfbc3c3c25a03438a222906342d"
        val pgSubSerio = "23b4d5094bb8b56fa92974f693ce1afd5fe64926"
        val ca = mapOf(
            "PROD_ROOT" to Ca(VerejneCa.PROD_ROOT, "03", 1_790_726_400, 2_106_345_600, 4096),
            "PROD_SUB" to Ca(VerejneCa.PROD_SUB, "1f", 1_791_158_400, 1_917_475_200, 2048),
            "PG_ROOT" to Ca(VerejneCa.PG_ROOT, pgRootSerio, 1_777_976_951, 2_093_336_951, 4096),
            "PG_SUB" to Ca(VerejneCa.PG_SUB, pgSubSerio, 1_777_977_850, 1_904_121_850, 2048),
        )
        ca.forEach { (nazev, c) ->
            val u = ok(c.der)
            assertEquals(VerejneCa.OTISKY_DOCS_02.getValue(nazev).lowercase(), u.otiskSha256, nazev)
            assertEquals(c.serio, u.serioveCislo, nazev)
            assertEquals(c.od, u.platnyOd, nazev)
            assertEquals(c.doCas, u.platnyDo, nazev)
            assertEquals(c.bitu, u.rsaBitu, nazev)
            assertEquals(true, u.jeCa, nazev)
            assertEquals(setOf(KeyUsage.KEY_CERT_SIGN, KeyUsage.CRL_SIGN), u.keyUsage, nazev)
            assertEquals(listOf("2.5.29.32.0"), u.politiky, nazev)
            assertNull(u.eic, nazev)
            assertNotNull(u.ski, nazev)
        }
        val prodRoot = ok(VerejneCa.PROD_ROOT)
        val prodSub = ok(VerejneCa.PROD_SUB)
        val pgRoot = ok(VerejneCa.PG_ROOT)
        val pgSub = ok(VerejneCa.PG_SUB)
        assertTrue(prodRoot.jeSelfSigned)
        assertTrue(pgRoot.jeSelfSigned)
        assertFalse(prodSub.jeSelfSigned)
        assertNull(pgRoot.aki) // PG root AKI nemá
        assertContentEquals(prodRoot.ski, prodSub.aki)
        assertContentEquals(pgRoot.ski, pgSub.aki)
        assertContentEquals(prodRoot.subjekt.der, prodSub.vydavatel.der)
        assertContentEquals(pgRoot.subjekt.der, pgSub.vydavatel.der)
        assertEquals("EETv2 NCA Root CA RSA 09/2026", prodRoot.subjekt.cn)
    }

    @Test
    fun spkiARsaPkcs1() {
        val u = ok(leafy.getValue("CZ683555118").vzorDer)
        val spki = u.spki
        val pkcs1 = u.rsaPkcs1!!
        // SPKI končí BIT STRING (0 nevyužitých bitů) s RSAPublicKey
        assertContentEquals(pkcs1, spki.copyOfRange(spki.size - pkcs1.size, spki.size))
        assertEquals(0, spki[spki.size - pkcs1.size - 1].toInt())
        assertEquals(0x30, pkcs1[0].toInt() and 0xFF)
    }

    @Test
    fun poleJsouKopie() {
        val u = ok(leafy.getValue("CZ00000019").vzorDer)
        val otisk = u.otiskSha256
        val pole = listOf(u.der, u.rsaModul!!, u.rsaExponent!!, u.rsaPkcs1!!, u.spki, u.ski!!, u.aki!!)
        (pole + listOf(u.subjekt.der, u.vydavatel.der)).forEach { it.fill(0) }
        assertEquals(otisk, Sha256.digest(u.der).naHex())
        assertEquals(0x30, u.subjekt.der[0].toInt())
        assertTrue(u.rsaModul!!.any { it.toInt() != 0 })
        // vstup se kopíruje: změna vstupu po čtení údaje nezmění
        val vstup = leafy.getValue("CZ00000019").vzorDer.copyOf()
        val v = ok(vstup)
        vstup.fill(0)
        assertEquals(otisk, Sha256.digest(v.der).naHex())
    }

    @Test
    fun vypisBezSubjektuAEic() {
        val u = ok(leafy.getValue("CZ8551015704").vzorDer)
        val texty = listOf(u.toString(), u.subjekt.toString(), u.vydavatel.toString(), VysledekDer.Ok(u).toString())
        texty.forEach { t ->
            assertFalse(t.contains("CZ8551015704") || t.contains("fyzicka") || t.contains("playground"), t)
        }
    }

    @Test
    fun limitLeaf() {
        val l = leafy.getValue("CZ00000019").vzorDer
        assertIs<VysledekDer.Ok>(DerCteni.certifikat(l, l.size))
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), DerCteni.certifikat(l, l.size - 1))
    }
}
