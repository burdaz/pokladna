package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.certifikat.Der.bajty
import cz.ok3nko.eet.certifikat.Der.ext
import cz.ok3nko.eet.certifikat.Der.seq
import cz.ok3nko.eet.certifikat.Der.tlv
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Každé pravidlo kap. 2.2 docs/31 kladně i záporně (syntetický DER z [CertDer]). */
class DerPrisnostTest {

    private val zaklad = CertDer()

    private fun cti(der: ByteArray, max: Int = MAX_DER_CA_B) = DerCteni.certifikat(der, max)

    private fun ok(c: CertDer): X509Udaje = assertIs<VysledekDer.Ok>(cti(c.der()), c.toString()).udaje

    private fun chyba(ocekavana: ChybaDer, der: ByteArray, popis: String = "") {
        val v = assertIs<VysledekDer.Chyba>(cti(der), popis)
        assertEquals(ocekavana, v.duvod, popis)
        assertTrue(v.offset in 0..der.size, "$popis: offset ${v.offset}")
    }

    private fun chyba(ocekavana: ChybaDer, c: CertDer, popis: String = "") = chyba(ocekavana, c.der(), popis)

    @Test
    fun zakladProjde() {
        val u = ok(zaklad)
        assertEquals("CZ1234567890", u.eic)
        assertEquals("012345", u.serioveCislo)
        assertEquals(2048, u.rsaBitu)
    }

    // ------------------------------------------------------------------ velikost, délky, tagy

    @Test
    fun velikost() {
        assertEquals(VysledekDer.Chyba(ChybaDer.PRAZDNY, 0), cti(ByteArray(0)))
        val d = zaklad.der()
        assertIs<VysledekDer.Ok>(cti(d, d.size))
        assertEquals(ChybaDer.PRILIS_VELKY, (cti(d, d.size - 1) as VysledekDer.Chyba).duvod)
        assertEquals(ChybaDer.PRILIS_VELKY, (cti(d, 9_000) as VysledekDer.Chyba).duvod) // max > MAX_DER_CA_B
        assertIs<VysledekDer.Ok>(cti(d, MAX_DER_CA_B))
    }

    @Test
    fun delkyDlouhehoTvaru() {
        val d = zaklad.der()
        // 0x80 neurčitá délka, 0x83/0x84 více bajtů délky
        chyba(ChybaDer.NENI_DER, bajty(0x30, 0x80) + d.copyOfRange(4, d.size) + bajty(0, 0), "0x80")
        chyba(ChybaDer.NENI_DER, bajty(0x30, 0x83, 0x00) + d.copyOfRange(2, d.size), "0x83")
        chyba(ChybaDer.NENI_DER, bajty(0x30, 0x84, 0x00, 0x00) + d.copyOfRange(2, d.size), "0x84")
        // 0x81 s délkou < 128 a 0x82 s délkou < 256 (neminimální tvar)
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x81, 0x01, 0x05)), "0x81 < 128")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x82, 0x00, 0x01, 0x05)), "0x82 < 256")
        // minimální dlouhý tvar projde (0x81 0x80 = 128 B v rozšíření SKI)
        val u = ok(zaklad.copy(rozsireni = listOf(Der.KU_LEAF, ext(Der.OID_SKI, Der.octet(ByteArray(128) { 7 })))))
        assertEquals(128, u.ski!!.size)
    }

    @Test
    fun oriznutiANadbytek() {
        val d = zaklad.der()
        chyba(ChybaDer.ORIZNUTY, d.copyOf(d.size - 1), "chybí poslední bajt")
        chyba(ChybaDer.ORIZNUTY, d.copyOf(1), "jen tag")
        chyba(ChybaDer.ORIZNUTY, d.copyOf(3), "jen hlavička")
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(zaKoncem = bajty(0x00)), "bajt za koncem")
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(zaTbs = Der.nul()), "prvek navíc v tbs")
        // čtvrtý prvek certifikátu
        chyba(ChybaDer.NADBYTECNA_DATA, seq(zaklad.tbs(), Der.alg(), zaklad.podpis, Der.nul()), "4 prvky")
        // délka vnitřního prvku přes konec rodiče (kontrola odečtením)
        chyba(ChybaDer.ORIZNUTY, seq(seq(bajty(0xA0, 0x05, 0x01))), "[0] přes konec tbs")
    }

    @Test
    fun tagy() {
        chyba(ChybaDer.NEOCEKAVANY_TAG, zaklad.copy(serio = Der.octet(bajty(1))), "sériové číslo jako OCTET STRING")
        chyba(ChybaDer.NEOCEKAVANY_TAG, zaklad.copy(serio = bajty(0x1F, 0x01, 0x01)), "vysoký tvar tagu")
        chyba(ChybaDer.NEOCEKAVANY_TAG, Der.set(zaklad.tbs(), Der.alg(), zaklad.podpis), "SET místo SEQUENCE")
        chyba(ChybaDer.NEOCEKAVANY_TAG, zaklad.copy(platnost = seq(Der.ia5("261101080000Z"), Der.utc("271103080000Z"))))
    }

    @Test
    fun hloubka() {
        var vnoreni = Der.nul()
        repeat(11) { vnoreni = seq(vnoreni) }
        fun prochazej(r: DerCtecka) {
            while (!r.jeKonec()) {
                val t = r.dalsi()
                if ((t.tag and 0x20) != 0) prochazej(r.uvnitr(t))
            }
        }
        val e = runCatching { prochazej(DerCtecka(vnoreni, 0, vnoreni.size, 0)) }.exceptionOrNull()
        assertEquals(ChybaDer.HLOUBKA, assertIs<DerVyjimka>(e).chyba)
        var deset = Der.nul()
        repeat(10) { deset = seq(deset) }
        prochazej(DerCtecka(deset, 0, deset.size, 0))
    }

    // ------------------------------------------------------------------ verze, INTEGER, BOOLEAN, BIT STRING

    @Test
    fun verze() {
        chyba(ChybaDer.VERZE, zaklad.copy(verze = ByteArray(0)), "v1 bez [0]")
        chyba(ChybaDer.VERZE, zaklad.copy(verze = tlv(0xA0, Der.int(0x01))), "v2")
        chyba(ChybaDer.NENI_DER, zaklad.copy(verze = tlv(0xA0, Der.int(0x00, 0x02))), "neminimální INTEGER")
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(verze = tlv(0xA0, Der.int(0x02), Der.nul())), "[0] s daty navíc")
    }

    @Test
    fun integerASerioveCislo() {
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = Der.int(0x00, 0x05)), "úvodní nula")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = Der.int(0xFF, 0x80)), "úvodní 0xFF")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = tlv(0x02)), "prázdný INTEGER")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = tlv(0x02, ByteArray(22) { 0x11 })), "22 B")
        assertEquals("11".repeat(21), ok(zaklad.copy(serio = tlv(0x02, ByteArray(21) { 0x11 }))).serioveCislo)
        assertEquals("00", ok(zaklad.copy(serio = Der.int(0x00))).serioveCislo)
    }

    @Test
    fun rsaKlic() {
        val zaporny = seq(Der.alg(Der.OID_RSA), Der.bitString(0, seq(Der.int(0x85, 0x01), Der.int(0x03))))
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = zaporny), "záporný modul")
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = Der.rsaSpki(exponent = Der.int(0x00))), "nulový exponent")
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = Der.rsaSpki(exponent = Der.int(0x00, 0x03))), "neminimální")
        val nevyuzite = seq(Der.alg(Der.OID_RSA), Der.bitString(1, seq(Der.int(0x05), Der.int(0x03))))
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = nevyuzite), "klíč s nevyužitými bity")
        val navic = seq(Der.alg(Der.OID_RSA), Der.bitString(0, seq(Der.int(5), Der.int(3)), bajty(0)))
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(spki = navic), "RSAPublicKey s bajtem navíc")
        assertEquals(4096, ok(zaklad.copy(spki = Der.rsaSpki(4096))).rsaBitu)
        // jiný algoritmus: obsah BIT STRING se nečte, RSA pole null
        val ec = ok(zaklad.copy(spki = seq(seq(Der.oid("1.2.840.10045.2.1")), Der.bitString(0, bajty(4, 1, 2)))))
        assertEquals("1.2.840.10045.2.1", ec.algoritmusKlice)
        assertNull(ec.rsaModul)
        assertNull(ec.rsaBitu)
    }

    @Test
    fun podpisAAlgoritmus() {
        chyba(ChybaDer.NENI_DER, zaklad.copy(podpis = Der.bitString(3, ByteArray(10))), "podpis s nevyužitými bity")
        chyba(ChybaDer.NENI_DER, zaklad.copy(podpis = tlv(0x03)), "prázdný BIT STRING")
        chyba(ChybaDer.ALGORITMUS_NESHODA, zaklad.copy(algVnejsi = Der.alg("1.2.840.113549.1.1.5")), "jiný OID")
        chyba(ChybaDer.ALGORITMUS_NESHODA, zaklad.copy(algVnejsi = seq(Der.oid(Der.OID_SHA256_RSA))), "bez NULL")
        chyba(ChybaDer.NENI_DER, zaklad.copy(algTbs = seq(Der.oid(Der.OID_SHA256_RSA), bajty(0x05, 0x01, 0x00))))
    }

    @Test
    fun booleanKriticke() {
        val ku = Der.octet(bajty(0x03, 0x02, 0x07, 0x80))
        val falseExplicitne = seq(Der.oid(Der.OID_KU), bajty(0x01, 0x01, 0x00), ku)
        chyba(ChybaDer.NENI_DER, zaklad.copy(rozsireni = listOf(falseExplicitne)), "critical FALSE")
        val jedna = seq(Der.oid(Der.OID_KU), bajty(0x01, 0x01, 0x01), ku)
        chyba(ChybaDer.NENI_DER, zaklad.copy(rozsireni = listOf(jedna)), "BOOLEAN 0x01")
        val bcFalse = ext(Der.OID_BC, seq(bajty(0x01, 0x01, 0x00)))
        chyba(ChybaDer.NENI_DER, zaklad.copy(rozsireni = listOf(bcFalse)), "cA FALSE")
    }

    @Test
    fun keyUsageNamedBitList() {
        fun ku(vararg b: Int) = zaklad.copy(rozsireni = listOf(ext(Der.OID_KU, bajty(*b), kriticke = true)))
        assertEquals(setOf(KeyUsage.DIGITAL_SIGNATURE), ok(ku(0x03, 0x02, 0x07, 0x80)).keyUsage)
        assertEquals(setOf(KeyUsage.DECIPHER_ONLY), ok(ku(0x03, 0x03, 0x07, 0x00, 0x80)).keyUsage)
        assertEquals(emptySet(), ok(ku(0x03, 0x01, 0x00)).keyUsage)
        chyba(ChybaDer.NENI_DER, ku(0x03, 0x02, 0x00, 0x80), "koncové nulové bity")
        chyba(ChybaDer.NENI_DER, ku(0x03, 0x02, 0x07, 0x81), "nenulový nevyužitý bit")
        chyba(ChybaDer.NENI_DER, ku(0x03, 0x02, 0x08, 0x00), "8 nevyužitých bitů")
        chyba(ChybaDer.NENI_DER, ku(0x03, 0x01, 0x01), "prázdný s nevyužitým bitem")
        chyba(ChybaDer.NENI_DER, ku(0x03, 0x03, 0x07, 0x80, 0x00), "nulový poslední bajt")
    }

    // ------------------------------------------------------------------ OID

    @Test
    fun oid() {
        // OID jako extnID neznámého kritického rozšíření → objeví se v kritickaNeznama
        fun s(oid: ByteArray) =
            zaklad.copy(rozsireni = listOf(Der.KU_LEAF, seq(oid, Der.bool(), Der.octet(bajty(5, 0)))))
        chyba(ChybaDer.OID, s(bajty(0x06, 0x03, 0x2A, 0x80, 0x01)), "neminimální arc")
        chyba(ChybaDer.OID, s(bajty(0x06, 0x02, 0x2A, 0x81)), "poslední bajt s pokračováním")
        chyba(ChybaDer.OID, s(bajty(0x06, 0x00)), "prázdný")
        chyba(ChybaDer.OID, s(tlv(0x06, bajty(0x2A), ByteArray(64) { 0x01 })), "65 B")
        // přetečení: 10 skupin po 7 bitech (70 bitů) v jednom arcu
        chyba(ChybaDer.OID, s(tlv(0x06, bajty(0x2A), ByteArray(9) { 0xFF.toByte() }, bajty(0x7F))), "přetečení")
        // 9 skupin (63 bitů) projde: Long.MAX_VALUE
        val max = ok(s(tlv(0x06, bajty(0x2A), ByteArray(8) { 0xFF.toByte() }, bajty(0x7F))))
        assertEquals(listOf("1.2.${Long.MAX_VALUE}"), max.kritickaNeznama)
        assertEquals(listOf("2.5.29.32.0"), ok(zaklad.copy(rozsireni = listOf(Der.politiky("2.5.29.32.0")))).politiky)
        assertEquals(listOf("2.999.3"), ok(zaklad.copy(rozsireni = listOf(Der.politiky("2.999.3")))).politiky)
        assertEquals(listOf("0.39.1"), ok(zaklad.copy(rozsireni = listOf(Der.politiky("0.39.1")))).politiky)
    }

    // ------------------------------------------------------------------ čas

    @Test
    fun cas() {
        fun p(od: ByteArray, doCas: ByteArray = Der.utc("271103080000Z")) = zaklad.copy(platnost = seq(od, doCas))
        chyba(ChybaDer.CAS, p(Der.utc("26+101080000Z")), "znaménko místo číslice")
        chyba(ChybaDer.CAS, p(tlv(0x17, "26110108000".encodeToByteArray(), bajty(0xB5, 0x5A))), "ne-ASCII")
        chyba(ChybaDer.CAS, p(tlv(0x17, "2611010800".encodeToByteArray(), bajty(0xD9, 0xA1, 0x5A))), "arabská 1")
        chyba(ChybaDer.CAS, p(Der.utc("260230080000Z")), "30. 2.")
        chyba(ChybaDer.CAS, p(Der.utc("261301080000Z")), "13. měsíc")
        chyba(ChybaDer.CAS, p(Der.utc("261101240000Z")), "24 h")
        chyba(ChybaDer.CAS, p(Der.utc("261101080060Z")), "60 s")
        chyba(ChybaDer.CAS, p(Der.utc("2611010800Z")), "bez sekund")
        chyba(ChybaDer.CAS, p(Der.utc("261101080000+0100")), "offset")
        chyba(ChybaDer.CAS, p(Der.utc("2611010800000")), "bez Z")
        chyba(ChybaDer.CAS, p(Der.gen("20261101080000.5Z")), "zlomek")
        chyba(ChybaDer.CAS, p(Der.gen("2026110108000Z")), "GeneralizedTime 14 znaků")
        chyba(ChybaDer.CAS, p(Der.utc("271103080000Z")), "do = od")
        chyba(ChybaDer.CAS, p(Der.utc("271103080001Z")), "do < od")
        val u = ok(p(Der.utc("240229000000Z"), Der.gen("20500101000000Z")))
        assertEquals(1_709_164_800, u.platnyOd) // přestupný 29. 2. 2024
        assertEquals(2_524_608_000, u.platnyDo)
        // UTCTime: YY ≥ 50 → 19YY, jinak 20YY
        assertEquals(-631_152_000, ok(p(Der.utc("500101000000Z"), Der.utc("490101000000Z"))).platnyOd)
    }

    // ------------------------------------------------------------------ rozšíření

    @Test
    fun rozsireni() {
        chyba(ChybaDer.ROZSIRENI_DUPLICITNI, zaklad.copy(rozsireni = listOf(Der.KU_LEAF, Der.SKI, Der.SKI)))
        chyba(
            ChybaDer.NADBYTECNA_DATA,
            zaklad.copy(rozsireni = listOf(ext(Der.OID_SKI, Der.octet(bajty(1, 2)) + bajty(0x05, 0x00)))),
            "SKI s daty navíc v extnValue",
        )
        chyba(
            ChybaDer.NADBYTECNA_DATA,
            zaklad.copy(rozsireni = listOf(ext(Der.OID_KU, bajty(0x03, 0x02, 0x07, 0x80, 0x00), kriticke = true))),
            "KU s bajtem navíc",
        )
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(rozsireni = listOf(ext(Der.OID_BC, seq(Der.bool()) + Der.nul()))))
        val skiUtf8 = ext(Der.OID_SKI, Der.utf8("x"))
        chyba(ChybaDer.NEOCEKAVANY_TAG, zaklad.copy(rozsireni = listOf(skiUtf8)), "SKI jako UTF8")
        val neznameKriticke = ext("1.3.6.1.4.1.99999.1", bajty(0xFF, 0xFF), kriticke = true)
        val neznameNekriticke = ext("1.3.6.1.4.1.99999.2", bajty(0x30, 0x80))
        val u = ok(zaklad.copy(rozsireni = listOf(Der.KU_LEAF, neznameKriticke, neznameNekriticke)))
        assertEquals(listOf("1.3.6.1.4.1.99999.1"), u.kritickaNeznama)
        assertNull(u.ski)
        assertNull(u.jeCa)
        assertEquals(true, ok(zaklad.copy(rozsireni = listOf(ext(Der.OID_BC, seq(Der.bool(), Der.int(0)))))).jeCa)
        assertEquals(false, ok(zaklad.copy(rozsireni = listOf(ext(Der.OID_BC, seq())))).jeCa)
        chyba(ChybaDer.NENI_DER, zaklad.copy(rozsireni = listOf(ext(Der.OID_BC, seq(Der.bool(), Der.int(0xFF))))))
        assertNull(ok(zaklad.copy(rozsireni = null)).keyUsage)
        assertTrue(ok(zaklad.copy(rozsireni = emptyList())).politiky.isEmpty())
    }

    @Test
    fun skiAki() {
        fun aki(vararg casti: ByteArray) = zaklad.copy(rozsireni = listOf(ext(Der.OID_AKI, seq(*casti))))
        val plne = aki(tlv(0x80, bajty(1, 2, 3)), tlv(0xA1, tlv(0xA4, Der.jmenoCn("X"))), bajty(0x82, 0x01, 0x07))
        assertContentEquals(bajty(1, 2, 3), ok(plne).aki)
        assertNull(ok(aki(tlv(0xA1, tlv(0xA4, Der.jmenoCn("X"))))).aki)
        assertNull(ok(aki(tlv(0x80))).aki) // prázdný keyIdentifier = null
        assertNull(ok(zaklad.copy(rozsireni = listOf(ext(Der.OID_SKI, Der.octet())))).ski)
        chyba(ChybaDer.NADBYTECNA_DATA, aki(bajty(0x82, 0x01, 0x07), tlv(0x80, bajty(1))), "pořadí [2] před [0]")
        chyba(ChybaDer.NENI_DER, aki(bajty(0x82, 0x02, 0x00, 0x07)), "neminimální serial")
    }

    @Test
    fun politikyAKvalifikatory() {
        var hluboke = Der.nul()
        repeat(40) { hluboke = seq(hluboke) }
        val pi = seq(Der.oid("1.2.203.19122063.10.2.102.0.1"), seq(seq(Der.oid("1.3.6.1.5.5.7.2.2"), hluboke)))
        val u = ok(zaklad.copy(rozsireni = listOf(ext(Der.OID_POLITIKY, seq(pi)))))
        assertEquals(listOf("1.2.203.19122063.10.2.102.0.1"), u.politiky)
        // kvalifikátory se nečtou: i neplatný DER uvnitř projde
        val neplatne = seq(Der.oid("1.2.3"), seq(bajty(0x30, 0x80, 0x00, 0x00)))
        val sNeplatnymi = zaklad.copy(rozsireni = listOf(ext(Der.OID_POLITIKY, seq(neplatne))))
        assertEquals(listOf("1.2.3"), ok(sNeplatnymi).politiky)
        val sestnact = (1..16).map { "1.2.3.$it" }.toTypedArray()
        assertEquals(16, ok(zaklad.copy(rozsireni = listOf(Der.politiky(*sestnact)))).politiky.size)
        chyba(ChybaDer.LIMIT_POCTU, zaklad.copy(rozsireni = listOf(Der.politiky(*sestnact, "1.2.3.17"))))
        val kvalifikatorNull = ext(Der.OID_POLITIKY, seq(seq(Der.oid("1.2"), Der.nul())))
        chyba(ChybaDer.NEOCEKAVANY_TAG, zaklad.copy(rozsireni = listOf(kvalifikatorNull)), "kvalifikátory ne SEQUENCE")
    }

    @Test
    fun limitRozsireni() {
        val e = (1..32).map { ext("1.2.3.$it", bajty(5, 0)) }
        assertIs<VysledekDer.Ok>(cti(zaklad.copy(rozsireni = e).der()))
        chyba(ChybaDer.LIMIT_POCTU, zaklad.copy(rozsireni = e + ext("1.2.3.33", bajty(5, 0))))
    }

    // ------------------------------------------------------------------ jména a řetězce

    @Test
    fun limityJmena() {
        fun j(vararg rdn: ByteArray) = zaklad.copy(subjekt = Der.jmeno(*rdn))
        val atv = Der.atv(Der.OID_O, Der.utf8("x"))
        val ctyri = Der.rdn(atv, atv, atv, atv)
        assertIs<VysledekDer.Ok>(cti(j(ctyri).der()))
        chyba(ChybaDer.LIMIT_POCTU, j(Der.rdn(atv, atv, atv, atv, atv)), "5 ATV v RDN")
        assertIs<VysledekDer.Ok>(cti(j(*Array(8) { ctyri }).der())) // 32 ATV
        chyba(ChybaDer.LIMIT_POCTU, j(*Array(8) { ctyri }, Der.rdn(atv)), "33 ATV")
        assertIs<VysledekDer.Ok>(cti(j(*Array(32) { Der.rdn(atv) }).der()))
        chyba(ChybaDer.LIMIT_POCTU, j(*Array(33) { Der.rdn(atv) }), "33 RDN")
        assertIs<VysledekDer.Ok>(cti(j(Der.rdn(Der.atv(Der.OID_O, Der.utf8("a".repeat(256))))).der()))
        chyba(ChybaDer.LIMIT_POCTU, j(Der.rdn(Der.atv(Der.OID_O, Der.utf8("a".repeat(257))))), "hodnota 257 B")
        chyba(ChybaDer.NENI_DER, j(Der.set()), "prázdný RDN")
        assertIs<VysledekDer.Ok>(cti(j().der())) // prázdné jméno
    }

    @Test
    fun retezce() {
        fun cn(h: ByteArray) = zaklad.copy(subjekt = Der.jmeno(Der.rdn(Der.atv(Der.OID_CN, h))))
        fun o(h: ByteArray) = zaklad.copy(subjekt = Der.jmeno(Der.rdn(Der.atv(Der.OID_O, h))))
        chyba(ChybaDer.RETEZEC, cn(Der.ia5("CZ1234567890")), "CN jako IA5String")
        chyba(ChybaDer.RETEZEC, cn(tlv(0x1E, bajty(0, 0x41))), "CN jako BMPString")
        // vadné řetězce: v CN → RETEZEC (z CN se bere EIČ), v jiném atributu → Ok a #hex (Q-4a-2 A)
        val vadne = mapOf(
            "overlong" to tlv(0x0C, bajty(0xC0, 0x80)),
            "overlong 3 B" to tlv(0x0C, bajty(0xE0, 0x80, 0x80)),
            "surogát" to tlv(0x0C, bajty(0xED, 0xA0, 0x80)),
            "nad U+10FFFF" to tlv(0x0C, bajty(0xF4, 0x90, 0x80, 0x80)),
            "useknutá sekvence" to tlv(0x0C, bajty(0x41, 0xC5)),
            "osamocené pokračování" to tlv(0x0C, bajty(0x80)),
            "5 B" to tlv(0x0C, bajty(0xF8, 0x80, 0x80, 0x80, 0x80)),
            "PrintableString s @" to Der.printable("a@b"),
            "IA5 nad 0x7F" to tlv(0x16, bajty(0x41, 0x80)),
        )
        vadne.forEach { (popis, h) ->
            chyba(ChybaDer.RETEZEC, cn(h), "CN: $popis")
            assertEquals("O=#" + h.naHex(), ok(o(h)).subjekt.zobrazeni(), "O: $popis")
            val cnRdn = Der.rdn(Der.atv(Der.OID_CN, Der.utf8("CZ12345678")))
            val u = ok(zaklad.copy(subjekt = Der.jmeno(Der.rdn(Der.atv(Der.OID_DESCRIPTION, h)), cnRdn)))
            assertEquals("CN=CZ12345678,description=#" + h.naHex(), u.subjekt.zobrazeni(), "description: $popis")
            assertEquals("CZ12345678", u.eic)
        }
        // strukturální vada v jiném atributu než CN dál odmítá
        chyba(ChybaDer.ORIZNUTY, o(bajty(0x0C, 0x05, 0x41)), "délka hodnoty přes konec")
        assertEquals("O=ž😀", ok(o(Der.utf8("ž😀"))).subjekt.zobrazeni())
        assertEquals("O=a@b", ok(o(Der.ia5("a@b"))).subjekt.zobrazeni())
        assertEquals("O=#1e020041", ok(o(tlv(0x1E, bajty(0, 0x41)))).subjekt.zobrazeni())
        val vsechnyZnaky = "A-z 0'()+,-./:=?"
        assertEquals("O=$vsechnyZnaky", ok(o(Der.printable(vsechnyZnaky))).subjekt.zobrazeni().replace("\\", ""))
    }

    @Test
    fun eicZCn() {
        fun eic(cn: String) = ok(zaklad.copy(subjekt = Der.jmenoCn(cn))).eic
        assertEquals("CZ12345678", eic("CZ12345678"))
        assertEquals("CZ1234567890", eic("CZ1234567890"))
        assertNull(eic("CZ1234567"))
        assertNull(eic("CZ12345678901"))
        assertNull(eic("CZ1234567890 "))
        assertNull(eic("cz12345678"))
        assertNull(eic("CZ١٢٣٤٥٦٧٨")) // arabské číslice
        // printable CN projde
        val p = ok(zaklad.copy(subjekt = Der.jmeno(Der.rdn(Der.atv(Der.OID_CN, Der.printable("CZ00000019"))))))
        assertEquals("CZ00000019", p.eic)
        // dva CN → cn i eic null
        fun cn(s: String) = Der.rdn(Der.atv(Der.OID_CN, Der.utf8(s)))
        val dva = Der.jmeno(cn("CZ12345678"), cn("CZ87654321"))
        val u = ok(zaklad.copy(subjekt = dva))
        assertNull(u.subjekt.cn)
        assertNull(u.eic)
    }

    @Test
    fun zobrazeniEscapuje() {
        fun z(vararg rdn: ByteArray) = ok(zaklad.copy(subjekt = Der.jmeno(*rdn))).subjekt.zobrazeni()
        fun o(s: String) = Der.rdn(Der.atv(Der.OID_O, Der.utf8(s)))
        assertEquals("O=a\\,b\\+c\\;d\\\"e\\\\f\\<g\\>", z(o("a,b+c;d\"e\\f<g>")))
        assertEquals("O=\\#x\\ ", z(o("#x ")))
        assertEquals("O=\\ x", z(o(" x")))
        assertEquals("O=a\\u0007b\\u0000", z(o("a\u0007b\u0000")))
        assertEquals("O=x\\u202Eexe.txt", z(o("x‮exe.txt"))) // bidi (Cf)
        assertEquals("O=a\\u200Bb\\u2028", z(o("a​b ")))
        assertEquals("O=\\uDB40\\uDC01x", z(o("󠀁x"))) // U+E0001 LANGUAGE TAG (Cf mimo BMP)
        assertEquals("O=\\u0085", z(o("\u0085")))
        // pořadí obráceně, víc atributů v RDN přes +, neznámý OID číselně
        val rdn = Der.rdn(Der.atv(Der.OID_CN, Der.utf8("A")), Der.atv("1.2.3.4", Der.utf8("B")))
        assertEquals("C=CZ,CN=A+1.2.3.4=B", z(rdn, Der.rdn(Der.atv(Der.OID_C, Der.printable("CZ")))))
        // nejvýš 256 znaků
        val dlouhe = z(*Array(8) { o("ř".repeat(100)) })
        assertEquals(JmenoX500.MAX_ZOBRAZENI, dlouhe.length)
        assertTrue(dlouhe.endsWith("…"))
    }

    @Test
    fun uniqueIdSePreskoci() {
        val u = ok(zaklad.copy(uniqueId = bajty(0x81, 0x02, 0x00, 0x01, 0x82, 0x02, 0x00, 0x02)))
        assertEquals(2048, u.rsaBitu)
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(uniqueId = bajty(0x82, 0x02, 0x00, 0x02, 0x81, 0x02, 0x00, 0x01)))
    }
}
