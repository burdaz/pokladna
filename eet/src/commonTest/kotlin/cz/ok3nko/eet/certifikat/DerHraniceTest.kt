package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.certifikat.Der.bajty
import cz.ok3nko.eet.certifikat.Der.ext
import cz.ok3nko.eet.certifikat.Der.seq
import cz.ok3nko.eet.certifikat.Der.tlv
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Hraniční případy parseru DER (docs/31 kap. 2.2, 2.3) navíc k [DerPrisnostTest]: délky na hranici
 * minimálního tvaru, oříznutí na každém bajtu, nadbytečná data v každé úrovni, BOOLEAN a INTEGER na hranici,
 * čas na hranici století, limity velikosti ±1 a escapování dalších znaků Cf/Cc při zobrazení.
 */
class DerHraniceTest {

    private val zaklad = CertDer()

    private fun cti(der: ByteArray, max: Int = MAX_DER_CA_B) = DerCteni.certifikat(der, max)

    private fun ok(c: CertDer): X509Udaje = assertIs<VysledekDer.Ok>(cti(c.der()), c.toString()).udaje

    private fun chyba(ocekavana: ChybaDer, der: ByteArray, popis: String) {
        val v = assertIs<VysledekDer.Chyba>(cti(der), popis)
        assertEquals(ocekavana, v.duvod, popis)
        assertTrue(v.offset in 0..der.size, "$popis: offset ${v.offset}")
    }

    private fun chyba(ocekavana: ChybaDer, c: CertDer, popis: String) = chyba(ocekavana, c.der(), popis)

    // ------------------------------------------------------------------ délky

    @Test
    fun dlouhyTvarDelkyNaHranici() {
        val pet = bajty(0x05)
        // 0x81 jen 128–255: 0, 127 → NENI_DER (i když data stačí)
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x81, 0x00)), "0x81 0x00")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x81, 0x7F) + ByteArray(127) { 1 }), "0x81 0x7F")
        // 0x82 jen ≥ 256: 0x00FF, 0x0080, 0x0001 → NENI_DER
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x82, 0x00, 0xFF) + ByteArray(255)), "0x82 00FF")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x82, 0x00, 0x80) + ByteArray(128)), "0x82 0080")
        // neurčitá délka a víc bajtů délky uvnitř struktury
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x80) + pet + bajty(0, 0)), "0x80 uvnitř")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x83, 0, 0, 1) + pet), "0x83 uvnitř")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0x84, 0, 0, 0, 1) + pet), "0x84 uvnitř")
        chyba(ChybaDer.NENI_DER, zaklad.copy(serio = bajty(0x02, 0xFF) + pet), "0xFF jako délka")
        // nejmenší hodnoty dlouhého tvaru projdou: 0x81 0x80 (128) a 0x82 0x01 0x00 (256)
        fun ski(n: Int) = zaklad.copy(rozsireni = listOf(Der.KU_LEAF, ext(Der.OID_SKI, Der.octet(ByteArray(n) { 7 }))))
        assertEquals(128, ok(ski(128)).ski!!.size)
        assertEquals(255, ok(ski(255)).ski!!.size)
        assertEquals(256, ok(ski(256)).ski!!.size)
        // délka přesně do konce rodiče projde, o 1 B víc → ORIZNUTY (kontrola odečtením)
        chyba(ChybaDer.ORIZNUTY, zaklad.copy(podpis = bajty(0x03, 0x02, 0x00)), "podpis o 1 B přes konec")
    }

    @Test
    fun oriznutiNaKazdemBajtu() {
        Mutace.vzory.forEachIndexed { n, vzor ->
            for (i in 1 until vzor.size) {
                assertEquals(VysledekDer.Chyba(ChybaDer.ORIZNUTY, 0), cti(vzor.copyOf(i)), "vzor $n, $i B")
            }
        }
    }

    @Test
    fun oriznutiTbsSeSpravnymiDelkamiRodicu() {
        // tbs useknutý na každém bajtu a znovu obalený se správnými délkami: nikdy Ok (kromě konce SPKI,
        // kde je tbs bez rozšíření platný), nikdy INTERNI
        val tbs = zaklad.tbs()
        val t = DerCtecka(tbs, 0, tbs.size, 0).dalsi()
        val obsah = tbs.copyOfRange(t.od, t.konec)
        val bezRozsireni = zaklad.copy(rozsireni = null).tbs()
        val konecSpki = bezRozsireni.size - DerCtecka(bezRozsireni, 0, bezRozsireni.size, 0).dalsi().od
        for (i in 0 until obsah.size) {
            val der = seq(tlv(0x30, obsah.copyOf(i)), zaklad.algVnejsi, zaklad.podpis)
            val v = cti(der)
            if (i == konecSpki) {
                assertIs<VysledekDer.Ok>(v, "tbs useknutý za SPKI")
            } else {
                val ch = assertIs<VysledekDer.Chyba>(v, "tbs $i B")
                assertNotEquals(ChybaDer.INTERNI, ch.duvod, "tbs $i B")
                assertTrue(ch.offset in 0..der.size, "tbs $i B: offset ${ch.offset}")
            }
        }
    }

    // ------------------------------------------------------------------ nadbytečná data v každé úrovni

    @Test
    fun nadbytecnaDataVeStrukture() {
        val n = Der.nul()
        fun r(vararg e: ByteArray) = zaklad.copy(rozsireni = e.toList())
        chyba(ChybaDer.NADBYTECNA_DATA, r(ext(Der.OID_AKI, seq(tlv(0x80, bajty(1))) + n)), "AKI: data za SEQUENCE")
        chyba(ChybaDer.NADBYTECNA_DATA, r(ext(Der.OID_POLITIKY, seq(seq(Der.oid("1.2.3"))) + n)), "politiky: data za")
        val ext3 = seq(Der.oid(Der.OID_SKI), Der.octet(Der.octet(bajty(1))), n)
        chyba(ChybaDer.NADBYTECNA_DATA, r(ext3), "Extension: 3 prvky")
        chyba(ChybaDer.NADBYTECNA_DATA, r(seq(Der.oid("1.2.3.4"), Der.octet(bajty(5, 0)), n)), "neznámé: prvek navíc")
        chyba(ChybaDer.NADBYTECNA_DATA, r(ext(Der.OID_BC, seq(Der.bool(), Der.int(0), n))), "BC: prvek za pathLen")
        val piNavic = ext(Der.OID_POLITIKY, seq(seq(Der.oid("1.2.3"), seq(), n)))
        chyba(ChybaDer.NADBYTECNA_DATA, r(piNavic), "PolicyInformation: 3 prvky")
        // [3] se sekvencí rozšíření a daty navíc; dvakrát [3]
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(rozsireni = null, zaTbs = tlv(0xA3, seq(Der.KU_LEAF), n)), "[3]")
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(zaTbs = tlv(0xA3, seq(Der.SKI))), "dvakrát [3]")
        // Validity se třemi časy, AlgorithmIdentifier se dvěma parametry, ATV se třemi prvky
        val platnost = seq(Der.utc("261101080000Z"), Der.utc("271103080000Z"), Der.utc("281103080000Z"))
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(platnost = platnost), "Validity: 3 časy")
        val alg = seq(Der.oid(Der.OID_SHA256_RSA), n, n)
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(algTbs = alg, algVnejsi = alg), "AlgorithmIdentifier: 3 prvky")
        val atv = Der.jmeno(Der.rdn(seq(Der.oid(Der.OID_O), Der.utf8("x"), n)))
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(subjekt = atv), "ATV: 3 prvky")
        // RSAPublicKey se třemi INTEGER
        val rsa3 = seq(Der.alg(Der.OID_RSA), Der.bitString(0, seq(Der.int(5), Der.int(3), Der.int(1))))
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(spki = rsa3), "RSAPublicKey: 3 prvky")
        // SPKI se třemi prvky
        val spki3 = Der.rsaSpki().let { s -> tlv(0x30, s.copyOfRange(4, s.size), n) }
        chyba(ChybaDer.NADBYTECNA_DATA, zaklad.copy(spki = spki3), "SPKI: 3 prvky")
    }

    @Test
    fun neznameRozsireniSeNecteAleObalkaAno() {
        // obsah extnValue neznámého rozšíření je neprůhledný (i neplatný DER); obálka Extension ne
        val u = ok(zaklad.copy(rozsireni = listOf(Der.KU_LEAF, ext("1.2.3.4", bajty(0x30, 0x84, 0xFF)))))
        assertTrue(u.kritickaNeznama.isEmpty())
        val bezOctet = seq(Der.oid("1.2.3.4"), Der.nul())
        chyba(ChybaDer.NEOCEKAVANY_TAG, zaklad.copy(rozsireni = listOf(bezOctet)), "Extension bez OCTET STRING")
    }

    // ------------------------------------------------------------------ BOOLEAN, INTEGER

    @Test
    fun booleanNaHranici() {
        val ku = Der.octet(bajty(0x03, 0x02, 0x07, 0x80))
        listOf(
            bajty(0x01, 0x00) to "BOOLEAN bez obsahu",
            bajty(0x01, 0x02, 0xFF, 0xFF) to "BOOLEAN 2 B",
            bajty(0x01, 0x01, 0x7F) to "BOOLEAN 0x7F",
            bajty(0x01, 0x01, 0xFE) to "BOOLEAN 0xFE",
        ).forEach { (b, popis) ->
            chyba(ChybaDer.NENI_DER, zaklad.copy(rozsireni = listOf(seq(Der.oid(Der.OID_KU), b, ku))), popis)
            chyba(ChybaDer.NENI_DER, zaklad.copy(rozsireni = listOf(ext(Der.OID_BC, seq(b)))), "cA: $popis")
        }
    }

    @Test
    fun integerNaHranici() {
        // minimální tvar na hranici znaménka projde
        assertEquals("0080", ok(zaklad.copy(serio = Der.int(0x00, 0x80))).serioveCislo)
        assertEquals("ff7f", ok(zaklad.copy(serio = Der.int(0xFF, 0x7F))).serioveCislo)
        assertEquals("7f", ok(zaklad.copy(serio = Der.int(0x7F))).serioveCislo)
        // záporné sériové číslo: strukturálně přípustné (kap. 2.2 omezuje jen 1–21 B; JDK ho také přijme)
        assertEquals("80", ok(zaklad.copy(serio = Der.int(0x80))).serioveCislo)
        // nadbytečná nula / 0xFF i u pathLenConstraint a sériového čísla v AKI
        fun bc(i: ByteArray) = zaklad.copy(rozsireni = listOf(ext(Der.OID_BC, seq(Der.bool(), i))))
        chyba(ChybaDer.NENI_DER, bc(Der.int(0x00, 0x7F)), "pathLen s nadbytečnou nulou")
        chyba(ChybaDer.NENI_DER, bc(Der.int(0xFF, 0xFF)), "pathLen s nadbytečnou 0xFF")
        chyba(ChybaDer.NENI_DER, bc(Der.int(0xFF)), "pathLen záporný")
        chyba(ChybaDer.NENI_DER, bc(tlv(0x02)), "pathLen prázdný")
        assertEquals(true, ok(bc(Der.int(0x00, 0x80))).jeCa)
        val akiFF = ext(Der.OID_AKI, seq(tlv(0x80, bajty(1)), bajty(0x82, 0x02, 0xFF, 0x80)))
        chyba(ChybaDer.NENI_DER, zaklad.copy(rozsireni = listOf(akiFF)), "AKI serial s nadbytečnou 0xFF")
        // modul RSA s nadbytečnou nulou
        val modul0 = seq(Der.alg(Der.OID_RSA), Der.bitString(0, seq(Der.int(0x00, 0x05), Der.int(3))))
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = modul0), "modul s nadbytečnou nulou")
        val modulNula = seq(Der.alg(Der.OID_RSA), Der.bitString(0, seq(Der.int(0x00), Der.int(3))))
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = modulNula), "nulový modul")
    }

    // ------------------------------------------------------------------ BIT STRING

    @Test
    fun bitStringNevyuziteBity() {
        val spki7 = seq(Der.alg(Der.OID_RSA), Der.bitString(7, seq(Der.int(5), Der.int(3))))
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = spki7), "SPKI se 7 nevyužitými bity")
        chyba(ChybaDer.NENI_DER, zaklad.copy(podpis = Der.bitString(1, ByteArray(256))), "podpis s 1 nevyužitým")
        val spkiPrazdny = seq(Der.alg(Der.OID_RSA), tlv(0x03))
        chyba(ChybaDer.NENI_DER, zaklad.copy(spki = spkiPrazdny), "SPKI s prázdným BIT STRING")
        // keyUsage: nevyužité bity nenulové v posledním bajtu
        fun ku(vararg b: Int) = zaklad.copy(rozsireni = listOf(ext(Der.OID_KU, bajty(*b), kriticke = true)))
        chyba(ChybaDer.NENI_DER, ku(0x03, 0x02, 0x01, 0x83), "KU: nevyužitý bit 1 nastaven")
        chyba(ChybaDer.NENI_DER, ku(0x03, 0x03, 0x07, 0x80, 0x81), "KU: 2 B, nevyužitý bit nastaven")
        assertEquals(
            setOf(KeyUsage.DIGITAL_SIGNATURE, KeyUsage.KEY_CERT_SIGN, KeyUsage.CRL_SIGN),
            ok(ku(0x03, 0x02, 0x01, 0x86)).keyUsage,
        )
    }

    // ------------------------------------------------------------------ čas

    @Test
    fun casNaHraniciStoletiAGeneralizedTime() {
        fun p(od: ByteArray, doCas: ByteArray) = zaklad.copy(platnost = seq(od, doCas))
        // UTCTime 49 → 2049, 50 → 1950: notAfter „50…“ je před notBefore „49…“
        val u = ok(p(Der.utc("491231235959Z"), Der.gen("20500101000000Z")))
        assertEquals(2_524_607_999, u.platnyOd)
        assertEquals(2_524_608_000, u.platnyDo)
        chyba(ChybaDer.CAS, p(Der.utc("491231235959Z"), Der.utc("500101000000Z")), "UTCTime 50 = 1950 < 2049")
        assertEquals(-631_152_000, ok(p(Der.utc("500101000000Z"), Der.utc("991231235959Z"))).platnyOd)
        // GeneralizedTime před 2050: kap. 2.2 ho nezakazuje (RFC 5280 kap. 4.1.2.5 ano) → stejný čas jako UTCTime
        val gen = ok(p(Der.gen("20261101080000Z"), Der.gen("20491231235959Z")))
        val utc = ok(p(Der.utc("261101080000Z"), Der.utc("491231235959Z")))
        assertEquals(utc.platnyOd, gen.platnyOd)
        assertEquals(utc.platnyDo, gen.platnyDo)
        assertEquals(-631_152_000, ok(p(Der.gen("19500101000000Z"), Der.utc("261101080000Z"))).platnyOd)
        // přestupný rok: 2000 ano (UTCTime), 2100 ne (GeneralizedTime)
        assertEquals(951_782_400, ok(p(Der.utc("000229000000Z"), Der.utc("261101080000Z"))).platnyOd)
        chyba(ChybaDer.CAS, p(Der.utc("261101080000Z"), Der.gen("21000229000000Z")), "29. 2. 2100")
        chyba(ChybaDer.CAS, p(Der.gen("00000101000000Z"), Der.utc("261101080000Z")), "rok 0000")
    }

    @Test
    fun casSpatnyTvar() {
        fun od(t: ByteArray) = zaklad.copy(platnost = seq(t, Der.utc("271103080000Z")))
        listOf(
            Der.utc("261101080000z") to "malé z",
            Der.utc(" 61101080000Z") to "mezera",
            Der.utc("2611010800-0Z") to "minus",
            Der.utc("26110108000+5") to "+5 místo Z",
            Der.utc("26111+080000Z") to "+ uvnitř",
            Der.gen("2026+501080000Z") to "GeneralizedTime +5",
            Der.gen("2026110108000 Z") to "GeneralizedTime mezera",
            Der.gen("202611010800Z") to "GeneralizedTime bez sekund",
            Der.gen("20261101080000") to "GeneralizedTime bez Z",
            tlv(0x18, "2026110108000".encodeToByteArray(), bajty(0xD9, 0x5A)) to "GeneralizedTime ne-ASCII",
            tlv(0x17) to "prázdný UTCTime",
        ).forEach { (t, popis) -> chyba(ChybaDer.CAS, od(t), popis) }
        chyba(ChybaDer.NEOCEKAVANY_TAG, od(Der.octet("261101080000Z".encodeToByteArray())), "OCTET STRING")
    }

    // ------------------------------------------------------------------ limity velikosti ±1

    /** Syntetický leaf přesně [velikost] B (vycpávka neznámým nekritickým rozšířením). */
    private fun certVelikosti(velikost: Int): ByteArray {
        fun s(n: Int): ByteArray {
            val vycpavka = ext("1.3.6.1.4.1.99999.9", ByteArray(n))
            return CertDer(rozsireni = listOf(Der.KU_LEAF, Der.SKI, Der.AKI, vycpavka)).der()
        }
        val zakladni = s(0).size
        val kandidati = (maxOf(0, velikost - zakladni - 16)..velikost - zakladni).map { s(it) }
        return kandidati.single { it.size == velikost }
    }

    @Test
    fun limityVelikostiPlusMinusJedna() {
        val leaf = certVelikosti(MAX_DER_CERTIFIKATU_B)
        val leafPlus = certVelikosti(MAX_DER_CERTIFIKATU_B + 1)
        assertIs<VysledekDer.Ok>(cti(leaf, MAX_DER_CERTIFIKATU_B))
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), cti(leafPlus, MAX_DER_CERTIFIKATU_B))
        assertIs<VysledekDer.Ok>(cti(leafPlus, MAX_DER_CA_B)) // jako CA projde
        val ca = certVelikosti(MAX_DER_CA_B)
        val caPlus = certVelikosti(MAX_DER_CA_B + 1)
        assertIs<VysledekDer.Ok>(cti(ca, MAX_DER_CA_B))
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), cti(caPlus, MAX_DER_CA_B))
        // max nad MAX_DER_CA_B je chyba volajícího → PRILIS_VELKY i pro malý certifikát
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), cti(zaklad.der(), MAX_DER_CA_B + 1))
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), cti(caPlus, MAX_DER_CA_B + 1))
        // max 0 nebo záporný → PRILIS_VELKY (ne výjimka)
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), cti(zaklad.der(), 0))
        assertEquals(VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0), cti(zaklad.der(), -1))
        // prázdný vstup má přednost před velikostí
        assertEquals(VysledekDer.Chyba(ChybaDer.PRAZDNY, 0), cti(ByteArray(0), MAX_DER_CA_B + 1))
    }

    // ------------------------------------------------------------------ zobrazení

    @Test
    fun zobrazeniEscapujeDalsiCfACc() {
        fun z(s: String) = ok(zaklad.copy(subjekt = Der.jmeno(Der.rdn(Der.atv(Der.OID_O, Der.utf8(s))))))
            .subjekt.zobrazeni()
        val escapovane = listOf(
            0x0009, 0x000A, 0x000D, 0x001B, 0x007F, 0x0080, 0x009F, // Cc
            0x00AD, 0x061C, 0x200E, 0x200F, 0x202A, 0x202B, 0x202C, 0x202D, 0x202E, // Cf, bidi
            0x2066, 0x2067, 0x2068, 0x2069, 0x2060, 0xFEFF, 0xFFF9, // izoláty, WJ, BOM, anotace
            0x2028, 0x2029, // Zl, Zp
        )
        escapovane.forEach { kod ->
            val hex = kod.toString(16).uppercase().padStart(4, '0')
            assertEquals("O=a\\u${hex}b", z("a" + Char(kod) + "b"), "U+$hex")
        }
        // běžné znaky (i nezlomitelná mezera a diakritika) zůstávají
        assertEquals("O=Žluťoučký kůň", z("Žluťoučký kůň"))
        assertEquals("O=a b", z("a b")) // NBSP (Zs)
        // U+E0041 TAG LATIN CAPITAL LETTER A (Cf mimo BMP)
        assertEquals("O=\\uDB40\\uDC41", z("󠁁"))
    }
}
