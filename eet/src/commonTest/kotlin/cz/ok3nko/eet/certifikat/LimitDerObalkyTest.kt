package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.EetPriprava
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.eet.xml.EetXml
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [MERGE] Limit DER pokladního certifikátu proti limitu zprávy 12 000 B (docs/31 kap. 2.3), přes
 * `EetPriprava.priprav` (beze změny). Nejdelší platná Data a nejdelší hlavička (`overeni="false"`,
 * `prvni_zaslani="false"`), fake signer s DER dané délky a podpisem 512 B (RSA 4096, 684 znaků base64).
 *
 * Přepočet na Data 512 B (rezerva nad nejdelšími platnými Daty): `velikost − len(Data) + 512 ≤ 12 000`.
 */
class LimitDerObalkyTest {

    private class FakeSigner(derB: Int) : EetSigner {
        override val certificateDer: ByteArray = ByteArray(derB) { 0x5A }

        override fun sign(data: ByteArray): ByteArray = ByteArray(PODPIS_B) { 0x33 }
    }

    /** Nejdelší Data, která `kontrolaDat` přijme: všechny atributy v nejdelším tvaru masky XSD. */
    private val nejdelsiAtributy = mapOf(
        "eic_popl" to "CZ1234567890",
        "eic_poverujiciho" to "CZ1234567891",
        "povereni_vice_popl" to "false",
        "id_jednotky" to "999999999",
        "id_pokl" to "A".repeat(20),
        "porad_cis" to "9".repeat(25),
        "dat_trzby" to "2026-07-01T09:02:18+02:00",
        "celk_trzba" to "-99999999.99",
        "urceno_cerp_zuct" to "-99999999.99",
        "cerp_zuct" to "-99999999.99",
    )
    private val nejdelsiData = EetXml.dataElement(nejdelsiAtributy)

    /** Nejdelší hlavička: `overeni="false"` (v ostrém provozu se vynechává) a `prvni_zaslani="false"`. */
    private val hlavicka = TrzbaHlavicka(
        uuidZpravy = "03965780-6457-4842-bd80-5f9195c0b8c8",
        datOdesl = 1_782_896_538,
        prvniZaslani = false,
        overeni = false,
    )

    private fun velikost(derB: Int): Int {
        val p = EetPriprava.priprav(EetEnvironment.PLAYGROUND, FakeSigner(derB), hlavicka, nejdelsiData)
        return assertIs<Priprava.Ok>(p, "DER $derB B").zprava.bytes.size
    }

    private fun prepoctena(derB: Int) = velikost(derB) - nejdelsiData.length + DATA_REZERVA_B

    @Test
    fun nejdelsiDataJsouPlatna() {
        assertNull(EetPriprava.kontrolaDat(nejdelsiData))
        assertEquals(NEJDELSI_DATA_B, nejdelsiData.encodeToByteArray().size) // zapsáno do docs/31 kap. 2.3 (≈ 316 B)
        assertEquals(nejdelsiData.length, nejdelsiData.encodeToByteArray().size) // jen ASCII
    }

    /** Každý atribut je v nejdelším tvaru: o znak delší hodnota nebo atribut navíc `kontrolaDat` odmítne. */
    @Test
    fun nejdelsiDataJsouMaximalni() {
        val zaklad = nejdelsiAtributy
        val delsi = mapOf(
            "eic_popl" to "CZ12345678901",
            "eic_poverujiciho" to "CZ12345678911",
            "id_jednotky" to "1000000000",
            "id_pokl" to "A".repeat(21),
            "porad_cis" to "9".repeat(26),
            "dat_trzby" to "2026-07-01T09:02:18.1+02:00",
            "celk_trzba" to "-100000000.00",
            "urceno_cerp_zuct" to "-999999999.99",
            "cerp_zuct" to "-99999999.990",
            "povereni_vice_popl" to "false0",
        )
        assertEquals(zaklad.keys, delsi.keys) // všechny povolené atributy jsou v nejdelších Datech
        delsi.forEach { (atribut, hodnota) ->
            val d = EetXml.dataElement(zaklad + (atribut to hodnota))
            assertTrue(d.length > nejdelsiData.length, atribut)
            assertTrue(EetPriprava.kontrolaDat(d) != null, "$atribut: delší hodnota prošla kontrolou")
        }
        val sNavic = EetXml.dataElement(zaklad + ("rezim" to "0"))
        assertTrue(EetPriprava.kontrolaDat(sNavic) != null, "atribut navíc prošel kontrolou")
        // hlavička: oba volitelné/booleovské atributy v delším tvaru („false“ > „true“), overeni přítomné
        val h = EetXml.hlavickaAttributes(hlavicka)
        assertEquals("false", h["prvni_zaslani"])
        assertEquals("false", h["overeni"])
        assertEquals(36, h.getValue("uuid_zpravy").length)
        assertEquals(25, h.getValue("dat_odesl").length) // s posunem +01:00/+02:00
    }

    @Test
    fun derNaLimituSeVejde() {
        val v = prepoctena(MAX_DER_CERTIFIKATU_B)
        val obalka = velikost(MAX_DER_CERTIFIKATU_B)
        println("LimitDerObalkyTest: DER $MAX_DER_CERTIFIKATU_B B → obálka $obalka B, přepočteno $v B")
        assertTrue(v <= LIMIT_ZPRAVY_B, "přepočtená velikost $v B > $LIMIT_ZPRAVY_B B")
    }

    @Test
    fun derNadLimitemBySeNevesel() {
        val v = prepoctena(KONTROLNI_DER_B)
        println("LimitDerObalkyTest: DER $KONTROLNI_DER_B B → přepočteno $v B")
        assertTrue(v > LIMIT_ZPRAVY_B, "kontrolní DER $KONTROLNI_DER_B B: přepočteno $v B, čekáno > $LIMIT_ZPRAVY_B B")
    }

    /** Platný leaf přesně [cil] B: výplň v neznámém nekritickém rozšíření (délky v tvaru 0x82 → lineárně). */
    private fun leafVelikosti(cil: Int): ByteArray {
        fun der(n: Int) = CertDer(
            rozsireni = listOf(Der.KU_LEAF, Der.SKI, Der.AKI, Der.ext("1.3.6.1.4.1.99999.9", ByteArray(n))),
        ).der()
        val n = cil - der(0).size
        return (n - 8..n).map { der(it) }.single { it.size == cil }
    }

    @Test
    fun limitLeafVynucenParseremIKontrolouLeaf() {
        assertEquals(6_000, MAX_DER_CERTIFIKATU_B)
        assertEquals(8_192, MAX_DER_CA_B)
        val naLimitu = leafVelikosti(MAX_DER_CERTIFIKATU_B)
        val nad = leafVelikosti(MAX_DER_CERTIFIKATU_B + 1)
        // parser s limitem leaf
        val ok = assertIs<VysledekDer.Ok>(DerCteni.certifikat(naLimitu, MAX_DER_CERTIFIKATU_B)).udaje
        assertNull(KontrolaLeaf.over(ok))
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), DerCteni.certifikat(nad, MAX_DER_CERTIFIKATU_B))
        // pojistka: leaf parsovaný s limitem CA odmítne KontrolaLeaf i N-4
        val velky = assertIs<VysledekDer.Ok>(DerCteni.certifikat(nad, MAX_DER_CA_B)).udaje
        assertEquals(DuvodOdmitnuti.LEAF_PRILIS_VELKY, KontrolaLeaf.over(velky))
        EetEnvironment.entries.forEach {
            assertEquals(
                VerdiktProstredi.Odmitnuto(DuvodOdmitnuti.LEAF_PRILIS_VELKY),
                KontrolaProstrediCertifikatu.vyhodnot(velky, emptyList(), it),
            )
        }
    }

    private companion object {
        const val PODPIS_B = 512
        const val DATA_REZERVA_B = 512
        const val LIMIT_ZPRAVY_B = 12_000
        const val KONTROLNI_DER_B = 6_200
        const val NEJDELSI_DATA_B = 316
    }
}
