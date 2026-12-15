package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.certifikat.Der.bajty
import cz.ok3nko.eet.certifikat.Der.ext
import cz.ok3nko.eet.vzory.FsVzory
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Pravidla pokladního certifikátu mimo parser (docs/31 kap. 3.2 krok 0). */
class KontrolaLeafTest {

    private fun u(der: ByteArray) = assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje

    private fun over(der: ByteArray) = KontrolaLeaf.over(u(der))

    @Test
    fun skutecneLeafProjdou() {
        FsVzory.ALL.forEach { assertNull(over(Base64.decode(it.certificateBase64)), it.eic) }
        assertNull(over(SyntetickeCertifikaty.LEAF_PROD))
    }

    @Test
    fun synteticke() {
        val s = SyntetickeCertifikaty
        assertEquals(DuvodOdmitnuti.JE_CA, over(s.LEAF_JE_CA))
        assertEquals(DuvodOdmitnuti.KEY_USAGE, over(s.LEAF_BEZ_KU))
        assertEquals(DuvodOdmitnuti.KEY_USAGE, over(s.LEAF_KU_CERT_SIGN))
        assertEquals(DuvodOdmitnuti.KLIC_NENI_RSA, over(s.LEAF_EC))
        assertEquals(DuvodOdmitnuti.KLIC_VELIKOST, over(s.LEAF_RSA_1024))
        assertNull(over(s.LEAF_RSA_4096))
        assertEquals(DuvodOdmitnuti.KLIC_VELIKOST, over(s.LEAF_RSA_4160))
        assertEquals(DuvodOdmitnuti.KRITICKE_NEZNAME, over(s.LEAF_KRITICKE_NEZNAME))
        assertNull(over(s.LEAF_NEKRITICKE_NEZNAME))
    }

    @Test
    fun caNeniLeaf() {
        listOf(VerejneCa.PROD_ROOT, VerejneCa.PROD_SUB, VerejneCa.PG_ROOT, VerejneCa.PG_SUB).forEach {
            assertEquals(DuvodOdmitnuti.JE_CA, over(it))
        }
    }

    @Test
    fun keyUsageAHraniceKlice() {
        fun ku(vararg b: Int) = CertDer(rozsireni = listOf(ext(Der.OID_KU, bajty(*b), kriticke = true))).der()
        assertNull(over(ku(0x03, 0x02, 0x07, 0x80))) // jen digitalSignature
        assertEquals(DuvodOdmitnuti.KEY_USAGE, over(ku(0x03, 0x02, 0x06, 0x40))) // jen nonRepudiation
        assertEquals(DuvodOdmitnuti.KEY_USAGE, over(ku(0x03, 0x02, 0x01, 0x82))) // + cRLSign
        assertNull(over(CertDer(rozsireni = listOf(Der.KU_LEAF, ext(Der.OID_BC, Der.seq()))).der())) // cA FALSE
        assertNull(over(CertDer(spki = Der.rsaSpki(2048)).der()))
        assertEquals(DuvodOdmitnuti.KLIC_VELIKOST, over(CertDer(spki = Der.rsaSpki(2040)).der()))
        assertEquals(DuvodOdmitnuti.KLIC_VELIKOST, over(CertDer(spki = Der.rsaSpki(4104)).der()))
        // pořadí: CA má přednost před KU a klíčem
        val caBezKu = CertDer(rozsireni = listOf(ext(Der.OID_BC, Der.seq(Der.bool()))), spki = Der.rsaSpki(1024))
        assertEquals(DuvodOdmitnuti.JE_CA, over(caBezKu.der()))
    }
}
