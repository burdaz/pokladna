package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.certifikat.Der.ext
import cz.ok3nko.eet.certifikat.Der.seq
import cz.ok3nko.eet.certifikat.Der.tlv
import cz.ok3nko.eet.certifikat.DuvodOdmitnuti.JINE_PROSTREDI
import cz.ok3nko.eet.certifikat.DuvodOdmitnuti.NEZNAMY_VYDAVATEL
import cz.ok3nko.eet.certifikat.DuvodOdmitnuti.ROZPOR_RETEZCE
import cz.ok3nko.eet.certifikat.DuvodOdmitnuti.ZNAK_TESTU
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu.OID_NEZNAME
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu.VYDAVATEL_PG_NEZNAMY
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.vzory.FsVzory
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * N-4 (docs/31 kap. 3.2, 3.3) navíc ke [KontrolaProstrediTest]: řádek `…10.1.1020.x` rozepsaný podle obsahu
 * `.p12`, OID 10.4 u produkčního řetězce, prefixy OID s tečkou, znak „playground“ jen v CN vydavatele,
 * podmínky fallbacku AKI (subjekt i AKI, jen bez vydavatele v `.p12`), neprovázané certifikáty, SubCA bez AKI,
 * leaf přímo pod rootem a fiktivnost syntetických vektorů.
 *
 * Syntetické leaf a CA sestavuje [CertDer] (podpisy se neověřují, docs/16 kap. 5.10 bod 5).
 */
class KontrolaProstrediMaticeTest {

    private val s = SyntetickeCertifikaty

    private fun u(der: ByteArray) = assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje

    private val pgLeaf = u(Base64.decode(FsVzory.CZ00000019.certificateBase64))
    private val prodRoot = u(VerejneCa.PROD_ROOT)
    private val prodSub = u(VerejneCa.PROD_SUB)
    private val pgRoot = u(VerejneCa.PG_ROOT)
    private val pgSub = u(VerejneCa.PG_SUB)
    private val pgRetezec = listOf(pgRoot, pgSub)
    private val prodRetezec = listOf(prodRoot, prodSub)

    // ------------------------------------------------------------------ očekávání a ověření

    private sealed interface Ocekavani
    private data class S(
        val zdroj: ZdrojUrceni,
        val varovani: Set<VarovaniCertifikatu> = emptySet(),
        val root: X509Udaje? = null,
    ) : Ocekavani
    private data class O(val duvod: DuvodOdmitnuti) : Ocekavani

    private val nv = O(NEZNAMY_VYDAVATEL)
    private val jine = O(JINE_PROSTREDI)
    private val akiOid = S(ZdrojUrceni.AKI, setOf(OID_NEZNAME))
    private val rozpor = O(ROZPOR_RETEZCE)
    private val pgInfo = S(ZdrojUrceni.ZNAK_TESTU, setOf(VYDAVATEL_PG_NEZNAMY))

    /** Důvody N-4 (bez důvodů [KontrolaLeaf]). */
    private val duvodyN4 = setOf(JINE_PROSTREDI, ZNAK_TESTU, NEZNAMY_VYDAVATEL, ROZPOR_RETEZCE)

    private fun over(
        popis: String,
        leaf: X509Udaje,
        ostatni: List<X509Udaje>,
        pg: Ocekavani,
        prod: Ocekavani,
        zname: ZnameCa = ZnameCa.VYCHOZI,
    ) {
        mapOf(PLAYGROUND to pg, PRODUKCE to prod).forEach { (cil, ocek) ->
            val v = KontrolaProstrediCertifikatu.vyhodnot(leaf, ostatni, cil, zname)
            val p = "$popis → $cil"
            when (ocek) {
                is O -> assertEquals(VerdiktProstredi.Odmitnuto(ocek.duvod), v, p)

                is S -> {
                    val shoda = assertIs<VerdiktProstredi.Shoda>(v, p)
                    assertEquals(ocek.zdroj, shoda.zdroj, p)
                    assertEquals(ocek.varovani, shoda.varovani, p)
                    assertEquals(ocek.root?.otiskSha256, shoda.rootOtisk, p)
                    assertEquals(cil, shoda.overeny.prostredi, p)
                    assertEquals(AliasKlice.pro(cil, leaf.otiskSha256), shoda.overeny.alias, p)
                    assertTrue(AliasKlice.platny(cil, shoda.overeny.alias), p)
                    assertEquals(leaf.otiskSha256, shoda.overeny.leaf.otiskSha256, p)
                }
            }
            if (zname === ZnameCa.VYCHOZI) {
                val verejne = KontrolaProstrediCertifikatu.vyhodnot(leaf, ostatni, cil)
                assertEquals(v.toString(), verejne.toString(), "$p (veřejné přetížení)")
            }
        }
    }

    // ------------------------------------------------------------------ syntetické certifikáty

    private fun ski(b: ByteArray) = ext(Der.OID_SKI, Der.octet(b))
    private fun aki(b: ByteArray) = ext(Der.OID_AKI, seq(tlv(0x80, b)))
    private fun id(v: Int) = ByteArray(20) { v.toByte() }

    /** Leaf (KU digitalSignature + nonRepudiation, RSA 2048) s daným vydavatelem, AKI a politikami. */
    private fun leaf(vydavatel: ByteArray, akiB: ByteArray?, vararg oid: String): X509Udaje {
        val e = listOfNotNull(
            Der.KU_LEAF,
            Der.SKI,
            akiB?.let { aki(it) },
            if (oid.isEmpty()) null else Der.politiky(*oid),
        )
        return u(CertDer(vydavatel = vydavatel, rozsireni = e).der())
    }

    /** CA (basicConstraints cA) s daným subjektem, vydavatelem, SKI a AKI. */
    private fun ca(subjekt: ByteArray, vydavatel: ByteArray, skiB: ByteArray?, akiB: ByteArray?): X509Udaje {
        val bc = ext(Der.OID_BC, seq(Der.bool()), kriticke = true)
        val e = listOfNotNull(bc, skiB?.let { ski(it) }, akiB?.let { aki(it) })
        return u(CertDer(subjekt = subjekt, vydavatel = vydavatel, rozsireni = e).der())
    }

    private fun znama(c: X509Udaje, p: EetEnvironment, role: ZnamaCa.Role) = ZnamaCa(
        p,
        role,
        c.otiskSha256,
        c.ski!!.naHex(),
        Sha256.digest(c.subjekt.der).naHex(),
        c.subjekt.cn!!,
    )

    private val neznamyVydavatel = Der.jmenoCn("Test SubCA")
    private val oidProd = "1.2.203.19122063.10.1.102.1.1"
    private val oidPg = "1.2.203.19122063.10.2.102.0.1"
    private val oidPg104 = "1.2.203.19122063.10.4.102.1"

    // ------------------------------------------------------------------ řádek …10.1.1020.x podle obsahu .p12

    @Test
    fun oid1020PodleObsahuP12() {
        val l = u(s.LEAF_PROD_OID_1020)
        assertEquals(listOf("1.2.203.19122063.10.1.1020.1"), l.politiky)
        over("1020, PROD root + SubCA", l, prodRetezec, jine, S(ZdrojUrceni.ROOT, setOf(OID_NEZNAME), prodRoot))
        over("1020, jen PROD SubCA", l, listOf(prodSub), jine, S(ZdrojUrceni.SUBCA, setOf(OID_NEZNAME)))
        over("1020, jen PROD root", l, listOf(prodRoot), jine, akiOid)
        over("1020, nic", l, emptyList(), jine, akiOid)
        // cizí (PG) řetězec v .p12 s leaf neprovázaný → fallback AKI na PROD SubCA
        over("1020, PG řetězec", l, pgRetezec, jine, akiOid)
        // neznámý vydavatel s 1020: nikde
        over("1020, neznámý, nic", u(s.LEAF_NEZNAMY_OID_1020), emptyList(), nv, nv)
        over("1020, neznámý, PROD řetězec", u(s.LEAF_NEZNAMY_OID_1020), prodRetezec, nv, nv)
    }

    @Test
    fun prodRetezecSOid104() {
        val l = leaf(prodSub.subjekt.der, prodSub.ski, oidPg104)
        over("PROD root + SubCA, OID 10.4", l, prodRetezec, jine, O(ZNAK_TESTU))
        over("jen PROD SubCA, OID 10.4", l, listOf(prodSub), jine, O(ZNAK_TESTU))
        over("nic (AKI PROD), OID 10.4", l, emptyList(), jine, O(ZNAK_TESTU))
    }

    // ------------------------------------------------------------------ OID jen u leaf, prefix s tečkou

    @Test
    fun prefixyOidSTeckou() {
        // neznámý vydavatel, neznámé AKI: o výsledku rozhoduje jen OID leaf
        fun l(vararg oid: String) = leaf(neznamyVydavatel, id(0x22), *oid)
        listOf(
            "1.2.203.19122063.10.1.102", // přesně prefix bez dalšího arcu
            "1.2.203.19122063.10.2.102",
            "1.2.203.19122063.10.4.102",
            "1.2.203.19122063.10.1.1021.1",
            "1.2.203.19122063.10.2.1020.1",
            "1.2.203.19122063.10.4.1020.1",
            "1.2.203.191220630.10.1.102.1",
            "1.2.203.19122063.10.3.102.1",
            "1.2.203.19122063.110.2.102.1",
        ).forEach { over("OID $it", l(it), emptyList(), nv, nv) }
        listOf("1.2.203.19122063.10.2.102.5", "1.2.203.19122063.10.4.102.0").forEach {
            over("OID $it", l(it), emptyList(), pgInfo, O(ZNAK_TESTU))
        }
        over("OID 10.1.102.0", l("1.2.203.19122063.10.1.102.0"), emptyList(), rozpor, nv)
        // politika PG i PROD na jednom leaf: v PG ostrý znak bez PROD CA → rozpor, v produkci znak testu
        over("OID PG + PROD", l(oidPg, oidProd), emptyList(), rozpor, O(ZNAK_TESTU))
        val obe = leaf(prodSub.subjekt.der, prodSub.ski, oidPg, oidProd)
        over("OID PG + PROD, PROD řetězec", obe, prodRetezec, jine, O(ZNAK_TESTU))
    }

    @Test
    fun oidJenULeafNeUCa() {
        // CA řetězce nese OID PROD, leaf (neznámá CA) bez politiky → nic
        val root = ca(Der.jmenoCn("Synt Root"), Der.jmenoCn("Synt Root"), id(0x41), id(0x41))
        val subPolitika = CertDer(
            subjekt = neznamyVydavatel,
            vydavatel = Der.jmenoCn("Synt Root"),
            rozsireni = listOf(
                ext(Der.OID_BC, seq(Der.bool()), kriticke = true),
                ski(id(0x42)),
                aki(id(0x41)),
                Der.politiky(oidProd),
            ),
        )
        val sub = u(subPolitika.der())
        assertEquals(listOf(oidProd), sub.politiky)
        over("OID PROD jen na CA", leaf(neznamyVydavatel, id(0x42)), listOf(root, sub), nv, nv)
    }

    // ------------------------------------------------------------------ znak „playground“ v CN vydavatele

    @Test
    fun znakPlaygroundJenVCnVydavatele() {
        over("CN PLAYGROUND", leaf(Der.jmenoCn("PLAYGROUND Test CA"), id(0x22)), emptyList(), pgInfo, O(ZNAK_TESTU))
        over("CN …Playgroundx…", leaf(Der.jmenoCn("xPlaygroundx"), id(0x22)), emptyList(), pgInfo, O(ZNAK_TESTU))
        over("CN bez AKI", leaf(Der.jmenoCn("playground"), null), emptyList(), pgInfo, O(ZNAK_TESTU))
        // „playground“ jen v O, CN jiný → není znak testu
        val jenO = Der.jmeno(
            Der.rdn(Der.atv(Der.OID_O, Der.utf8("playground s.r.o."))),
            Der.rdn(Der.atv(Der.OID_CN, Der.utf8("Test CA"))),
        )
        over("playground jen v O", leaf(jenO, id(0x22)), emptyList(), nv, nv)
        // dva CN (cn = null) → není znak testu
        val dvaCn = Der.jmeno(
            Der.rdn(Der.atv(Der.OID_CN, Der.utf8("playground A"))),
            Der.rdn(Der.atv(Der.OID_CN, Der.utf8("playground B"))),
        )
        over("dva CN", leaf(dvaCn, id(0x22)), emptyList(), nv, nv)
        // „playground“ v CN subjektu leaf se nepočítá
        val leafPgSubjekt = u(
            CertDer(subjekt = Der.jmenoCn("playground"), vydavatel = neznamyVydavatel).der(),
        )
        over("playground v subjektu leaf", leafPgSubjekt, emptyList(), nv, nv)
        // znak testu v CN vydavatele, ale PROD řetězec v .p12 provázaný? Nelze – vydavatel ≠ PROD SubCA;
        // PROD řetězec je pak neprovázaný a ignoruje se
        val pgCnProdAki = leaf(Der.jmenoCn("playground X"), prodSub.ski)
        over("CN playground + PROD řetězec", pgCnProdAki, prodRetezec, pgInfo, O(ZNAK_TESTU))
    }

    // ------------------------------------------------------------------ fallback AKI

    @Test
    fun fallbackAkiVyzadujeSubjektIAki() {
        val prodSubjekt = prodSub.subjekt.der
        // kontrola: subjekt i AKI = PROD SubCA → AKI
        over("AKI + subjekt PROD", leaf(prodSubjekt, prodSub.ski), emptyList(), jine, akiOid)
        // jen AKI, jiný subjekt
        over("jen AKI PROD", leaf(neznamyVydavatel, prodSub.ski), emptyList(), nv, nv)
        // jen subjekt, jiné AKI / AKI jiné známé CA / AKI rootu / bez AKI
        over("subjekt PROD, cizí AKI", leaf(prodSubjekt, id(0x22)), emptyList(), nv, nv)
        over("subjekt PROD, AKI PG SubCA", leaf(prodSubjekt, pgSub.ski), emptyList(), nv, nv)
        over("subjekt PROD, AKI PROD root", leaf(prodSubjekt, prodRoot.ski), emptyList(), nv, nv)
        over("subjekt PROD, bez AKI", leaf(prodSubjekt, null), emptyList(), nv, nv)
        // subjekt PG SubCA + AKI PROD SubCA: znak testu z CN, fallback se nepoužije
        over("subjekt PG, AKI PROD", leaf(pgSub.subjekt.der, prodSub.ski), emptyList(), pgInfo, O(ZNAK_TESTU))
        // s OID PROD: v PG ostrý znak bez PROD CA → rozpor, v produkci neznámý vydavatel (C3 A)
        over("jen AKI PROD, OID PROD", leaf(neznamyVydavatel, prodSub.ski, oidProd), emptyList(), rozpor, nv)
    }

    @Test
    fun fallbackAkiJenBezVydavateleVP12() {
        val prodSubjekt = prodSub.subjekt.der
        // v .p12 je certifikát se subjektem PROD SubCA, ale jiným SKI → SubCA neprovázaná, fallback zakázán
        val napodobenina = ca(prodSubjekt, prodRoot.subjekt.der, id(0x33), prodRoot.ski)
        over("vydavatel v .p12, jiné SKI", leaf(prodSubjekt, prodSub.ski), listOf(napodobenina), nv, nv)
        val sOidProd = leaf(prodSubjekt, prodSub.ski, oidProd)
        over("vydavatel v .p12, jiné SKI, OID PROD", sOidProd, listOf(napodobenina), rozpor, nv)
        // totéž bez SKI
        val bezSki = ca(prodSubjekt, prodRoot.subjekt.der, null, prodRoot.ski)
        over("vydavatel v .p12 bez SKI", leaf(prodSubjekt, prodSub.ski), listOf(bezSki, prodRoot), nv, nv)
        // kontrola: s prázdným .p12 tentýž leaf projde fallbackem
        over("kontrola bez vydavatele", leaf(prodSubjekt, prodSub.ski), listOf(prodRoot), jine, akiOid)
    }

    // ------------------------------------------------------------------ provázání řetězce

    @Test
    fun neprovazaneCertifikatySeIgnoruji() {
        // PG SubCA provázaná, PROD root neprovázaný → SUBCA, rootOtisk null
        over("PG SubCA + PROD root", pgLeaf, listOf(pgSub, prodRoot), S(ZdrojUrceni.SUBCA), O(ZNAK_TESTU))
        val leafProd = u(s.LEAF_PROD)
        over("PROD SubCA + PG root", leafProd, listOf(prodSub, pgRoot), jine, S(ZdrojUrceni.SUBCA))
        // celý cizí řetězec + vlastní SubCA
        over("PROD SubCA + PG řetězec", leafProd, listOf(prodSub) + pgRetezec, jine, S(ZdrojUrceni.SUBCA))
        // neprovázaná neznámá CA vedle známého řetězce nevadí
        val cizi = listOf(u(s.NEZNAMA_ROOT), u(s.NEZNAMA_SUB))
        over("PG řetězec + cizí CA", pgLeaf, pgRetezec + cizi, S(ZdrojUrceni.ROOT, root = pgRoot), O(ZNAK_TESTU))
    }

    @Test
    fun syntetickyRetezecPodminkyRootu() {
        val rootJm = Der.jmenoCn("Synt Root")
        val subJm = Der.jmenoCn("Synt Sub")
        val root = ca(rootJm, rootJm, id(0x51), id(0x51))
        val sub = ca(subJm, rootJm, id(0x52), id(0x51))
        val subBezAki = ca(subJm, rootJm, id(0x52), null)
        val rootNeSelfSigned = ca(rootJm, Der.jmenoCn("Jiny"), id(0x51), id(0x51))
        val rootJineSki = ca(rootJm, rootJm, id(0x59), id(0x59))
        val rootBezSki = ca(rootJm, rootJm, null, null)
        fun sada(r: X509Udaje, sb: X509Udaje) =
            ZnameCa(listOf(znama(r, PRODUKCE, ZnamaCa.Role.ROOT), znama(sb, PRODUKCE, ZnamaCa.Role.SUB)))
        val l = leaf(subJm, id(0x52), oidProd)
        val sRoot = S(ZdrojUrceni.ROOT, root = root)
        val subca = S(ZdrojUrceni.SUBCA)
        val zname = sada(root, sub)
        over("úplný řetězec", l, listOf(root, sub), jine, sRoot, zname)
        // SubCA bez AKI → root se neprováže, zdroj SUBCA bez rootOtisk
        over("SubCA bez AKI", l, listOf(root, subBezAki), jine, subca, sada(root, subBezAki))
        // root není self-signed / má jiné SKI / nemá SKI → neprovázaný, zdroj SUBCA
        over("root ne self-signed", l, listOf(rootNeSelfSigned, sub), jine, subca, zname)
        over("root jiné SKI", l, listOf(rootJineSki, sub), jine, subca, zname)
        over("root bez SKI", l, listOf(rootBezSki, sub), jine, subca, zname)
        // známý root (ze sady) s novou SubCA (nové SKI) → ROOT (nová SubCA pod známým rootem)
        val novaJm = Der.jmenoCn("Synt Sub 2")
        val novaSub = ca(novaJm, rootJm, id(0x53), id(0x51))
        val leafNova = leaf(novaJm, id(0x53), oidProd)
        over("známý root, nová SubCA", leafNova, listOf(root, novaSub), jine, sRoot, zname)
        // SubCA se stejným subjektem a SKI jako známá, jiný otisk, pod známým rootem téhož prostředí = obnovená
        // SubCA → ROOT (rozhodnutí autora Q-4a-1 A, 15. 12. 2026)
        val napodobenina = u(
            CertDer(
                subjekt = subJm,
                vydavatel = rootJm,
                serio = Der.int(0x77),
                rozsireni = listOf(ext(Der.OID_BC, seq(Der.bool()), kriticke = true), ski(id(0x52)), aki(id(0x51))),
            ).der(),
        )
        assertFalse(napodobenina.otiskSha256 == sub.otiskSha256)
        over("obnovená SubCA", l, listOf(root, napodobenina), jine, sRoot, zname)
        // bez rootu v .p12 → rozpor
        over("obnovená SubCA bez rootu", l, listOf(napodobenina), rozpor, rozpor, zname)
    }

    @Test
    fun leafPrimoPodRootem() {
        // vydavatel leaf = PG root, AKI = SKI PG rootu: root se chová jako „SubCA“ se známým SKI, ale neznámým
        // otiskem v roli SUB → rozpor (fail-closed, FS leaf přímo pod rootem nevydává)
        val l = leaf(pgRoot.subjekt.der, pgRoot.ski, oidPg)
        over("leaf pod PG rootem, root v .p12", l, listOf(pgRoot), rozpor, rozpor)
        // bez rootu v .p12: fallback jen na roli SUB → jen znak testu (CN rootu obsahuje „playground“)
        over("leaf pod PG rootem, nic", l, emptyList(), pgInfo, O(ZNAK_TESTU))
        val lp = leaf(prodRoot.subjekt.der, prodRoot.ski, oidProd)
        over("leaf pod PROD rootem, root v .p12", lp, listOf(prodRoot), rozpor, rozpor)
        over("leaf pod PROD rootem, nic", lp, emptyList(), rozpor, nv)
    }

    // ------------------------------------------------------------------ výsledek a vektory

    @Test
    fun invariantyVerdiktu() {
        // Shoda: prostředí a alias cíle, rootOtisk jen u zdroje ROOT a jen známý root téhož prostředí;
        // Odmitnuto u leaf, který prošel KontrolaLeaf: jen důvody N-4
        val leafy = listOf(pgLeaf, u(s.LEAF_PROD), u(s.LEAF_NOVA_PG), u(s.LEAF_NEZNAMY), u(s.LEAF_PROD_OID_1020))
        val sady = listOf(emptyList(), pgRetezec, prodRetezec, pgRetezec + prodRetezec, listOf(pgSub, prodSub))
        val pripady = leafy.flatMap { l -> sady.flatMap { o -> EetEnvironment.entries.map { Triple(l, o, it) } } }
        val shod = pripady.count { (l, o, cil) ->
            val p = "${l.otiskSha256.take(8)} ${o.size} $cil"
            val v = KontrolaProstrediCertifikatu.vyhodnot(l, o, cil)
            when (v) {
                is VerdiktProstredi.Shoda -> overShodu(v, cil, p)
                is VerdiktProstredi.Odmitnuto -> assertTrue(v.duvod in duvodyN4, p)
            }
            v is VerdiktProstredi.Shoda
        }
        assertTrue(shod > 0)
    }

    private fun overShodu(v: VerdiktProstredi.Shoda, cil: EetEnvironment, p: String) {
        assertEquals(cil, v.overeny.prostredi, p)
        assertTrue(AliasKlice.platny(cil, v.overeny.alias), p)
        assertEquals(v.zdroj == ZdrojUrceni.ROOT, v.rootOtisk != null, p)
        v.rootOtisk?.let { r ->
            val k = ZnameCa.VYCHOZI.ca.single { it.otiskSha256 == r }
            assertEquals(ZnamaCa.Role.ROOT, k.role, p)
            assertEquals(cil, k.prostredi, p)
        }
        assertEquals(v.zdroj == ZdrojUrceni.ZNAK_TESTU, VYDAVATEL_PG_NEZNAMY in v.varovani, p)
    }

    @Test
    fun syntetickeVektoryJsouFiktivni() {
        val leafy = listOf(
            s.LEAF_PROD, s.LEAF_PROD_BEZ_OID, s.LEAF_PROD_OID_JINE, s.LEAF_PROD_OID_1020, s.LEAF_PROD_OID_PG,
            s.LEAF_PG_OID_PROD, s.LEAF_PG_OID_10_4, s.LEAF_PG_BEZ_OID, s.LEAF_PG_BEZ_AKI, s.LEAF_NOVA_PG,
            s.LEAF_NEZNAMY, s.LEAF_NEZNAMY_OID_1020, s.LEAF_NEZNAMY_OID_PROD, s.LEAF_NEZNAMY_OID_PG,
            s.LEAF_NOVA_PROD_SUB, s.LEAF_JE_CA, s.LEAF_BEZ_KU, s.LEAF_KU_CERT_SIGN, s.LEAF_EC, s.LEAF_RSA_1024,
            s.LEAF_RSA_4096, s.LEAF_RSA_4160, s.LEAF_KRITICKE_NEZNAME, s.LEAF_NEKRITICKE_NEZNAME,
        ).map { u(it) }
        leafy.forEach {
            assertEquals(SyntetickeCertifikaty.EIC, it.eic)
            assertTrue("description=SYNTETICKY" in it.subjekt.zobrazeni(), it.subjekt.zobrazeni())
        }
        // napodobeniny skutečných CA mají jiný otisk než známé CA
        val zname = ZnameCa.VYCHOZI.ca.map { it.otiskSha256 }.toSet()
        listOf(
            s.PODVRZENA_PG_SUB, s.PG_SUB_POD_PROD_ROOT, s.PODVRZENY_PG_ROOT, s.PG_SUB_BEZ_SKI, s.NOVA_PROD_SUB,
            s.NOVA_PG_ROOT, s.NOVA_PG_SUB, s.NEZNAMA_ROOT, s.NEZNAMA_SUB,
        ).forEach { assertFalse(u(it).otiskSha256 in zname) }
    }
}
