package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * N-4 (docs/31 kap. 3.2, 3.3): úplná matice rozhodovací tabulky pro obě prostředí DB, řetězec s leaf
 * a duplicitami, chybějící SKI/AKI, OID jen u leaf, `OverenyCertifikat` jen ve `Shoda`.
 */
class KontrolaProstrediTest {

    private val s = SyntetickeCertifikaty

    private fun u(der: ByteArray) = assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje

    private val pgLeaf = u(Base64.decode(FsVzory.CZ00000019.certificateBase64))
    private val prodRoot = u(VerejneCa.PROD_ROOT)
    private val prodSub = u(VerejneCa.PROD_SUB)
    private val pgRoot = u(VerejneCa.PG_ROOT)
    private val pgSub = u(VerejneCa.PG_SUB)
    private val pgRetezec = listOf(pgRoot, pgSub)
    private val prodRetezec = listOf(prodRoot, prodSub)

    /** Očekávaný výsledek: Shoda se zdrojem a varováním, nebo odmítnutí. */
    private sealed interface Ocekavani
    private data class S(
        val zdroj: ZdrojUrceni,
        val varovani: Set<VarovaniCertifikatu> = emptySet(),
        val root: X509Udaje? = null,
    ) : Ocekavani
    private data class O(val duvod: DuvodOdmitnuti) : Ocekavani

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
                    assertEquals(leaf.otiskSha256, shoda.overeny.leaf.otiskSha256, p)
                }
            }
            if (zname === ZnameCa.VYCHOZI) {
                // veřejné přetížení = interní s výchozí sadou
                assertEquals(popis(v), popis(KontrolaProstrediCertifikatu.vyhodnot(leaf, ostatni, cil)), p)
            }
        }
    }

    private fun popis(v: VerdiktProstredi): String = when (v) {
        is VerdiktProstredi.Odmitnuto -> v.toString()
        is VerdiktProstredi.Shoda -> "${v.zdroj} ${v.varovani} ${v.rootOtisk} ${v.overeny.alias} ${v.overeny.prostredi}"
    }

    private val pgRoot1 = S(ZdrojUrceni.ROOT, root = pgRoot)
    private val prodRoot1 = S(ZdrojUrceni.ROOT, root = prodRoot)

    // ------------------------------------------------------------------ řádky tabulky kap. 3.3

    @Test
    fun pgRootASubCa() {
        over("PG root + SubCA, OID 10.2.102.0.1", pgLeaf, pgRetezec, pgRoot1, O(ZNAK_TESTU))
        FsVzory.ALL.forEach {
            over(it.eic, u(Base64.decode(it.certificateBase64)), pgRetezec, pgRoot1, O(ZNAK_TESTU))
        }
    }

    @Test
    fun pgJenSubCa() {
        over("PG SubCA, OID 10.4.102.x", u(s.LEAF_PG_OID_10_4), listOf(pgSub), S(ZdrojUrceni.SUBCA), O(ZNAK_TESTU))
        over("PG SubCA, OID 10.2", pgLeaf, listOf(pgSub), S(ZdrojUrceni.SUBCA), O(ZNAK_TESTU))
    }

    @Test
    fun pgFallbackAki() {
        over("nic; AKI + vydavatel = PG SubCA", pgLeaf, emptyList(), S(ZdrojUrceni.AKI), O(ZNAK_TESTU))
        over("nic; bez OID", u(s.LEAF_PG_BEZ_OID), emptyList(), S(ZdrojUrceni.AKI), O(ZNAK_TESTU))
        over("jen PG root (neprovázaný)", u(s.LEAF_PG_BEZ_OID), listOf(pgRoot), S(ZdrojUrceni.AKI), O(ZNAK_TESTU))
    }

    @Test
    fun pgRetezecSOidProdukce() {
        over("PG root + SubCA, OID 10.1.102", u(s.LEAF_PG_OID_PROD), pgRetezec, O(ROZPOR_RETEZCE), O(ZNAK_TESTU))
        over("PG SubCA, OID 10.1.102", u(s.LEAF_PG_OID_PROD), listOf(pgSub), O(ROZPOR_RETEZCE), O(ZNAK_TESTU))
    }

    @Test
    fun novaPgCaSeZnakemTestu() {
        val info = S(ZdrojUrceni.ZNAK_TESTU, setOf(VYDAVATEL_PG_NEZNAMY))
        val novaPg = listOf(u(s.NOVA_PG_ROOT), u(s.NOVA_PG_SUB))
        over("nová PG CA, CN playground", u(s.LEAF_NOVA_PG), novaPg, info, O(ZNAK_TESTU))
        over("nová PG CA bez řetězce", u(s.LEAF_NOVA_PG), emptyList(), info, O(ZNAK_TESTU))
        val neznama = listOf(u(s.NEZNAMA_ROOT), u(s.NEZNAMA_SUB))
        over("neznámá CA, OID 10.2", u(s.LEAF_NEZNAMY_OID_PG), neznama, info, O(ZNAK_TESTU))
    }

    @Test
    fun prodRootASubCa() {
        over("PROD root + SubCA, OID 10.1.102", u(s.LEAF_PROD), prodRetezec, O(JINE_PROSTREDI), prodRoot1)
        val bezOid = S(ZdrojUrceni.ROOT, setOf(OID_NEZNAME), prodRoot)
        over("PROD, OID chybí", u(s.LEAF_PROD_BEZ_OID), prodRetezec, O(JINE_PROSTREDI), bezOid)
        over("PROD, OID jiné", u(s.LEAF_PROD_OID_JINE), prodRetezec, O(JINE_PROSTREDI), bezOid)
        over("PROD, OID 10.1.1020.x", u(s.LEAF_PROD_OID_1020), prodRetezec, O(JINE_PROSTREDI), bezOid)
        over("PROD, OID 10.2.102", u(s.LEAF_PROD_OID_PG), prodRetezec, O(JINE_PROSTREDI), O(ZNAK_TESTU))
        over("PROD SubCA bez rootu", u(s.LEAF_PROD), listOf(prodSub), O(JINE_PROSTREDI), S(ZdrojUrceni.SUBCA))
    }

    @Test
    fun prodNovaSubCaPodZnamymRootem() {
        // NOVA_PROD_SUB má politiku CA = OID PG: OID se čte jen u leaf
        val retezec = listOf(prodRoot, u(s.NOVA_PROD_SUB))
        assertEquals(listOf("1.2.203.19122063.10.2.102.0.1"), u(s.NOVA_PROD_SUB).politiky)
        over("PROD root + nová SubCA", u(s.LEAF_NOVA_PROD_SUB), retezec, O(JINE_PROSTREDI), prodRoot1)
    }

    @Test
    fun prodFallbackAki() {
        over("nic; AKI + vydavatel = PROD SubCA", u(s.LEAF_PROD), emptyList(), O(JINE_PROSTREDI), S(ZdrojUrceni.AKI))
        over("jen PROD root", u(s.LEAF_PROD), listOf(prodRoot), O(JINE_PROSTREDI), S(ZdrojUrceni.AKI))
        val akiOid = S(ZdrojUrceni.AKI, setOf(OID_NEZNAME))
        over("nic; bez OID", u(s.LEAF_PROD_BEZ_OID), emptyList(), O(JINE_PROSTREDI), akiOid)
        // fallback jen bez certifikátu vydavatele v .p12: s napodobeninou SubCA bez SKI se nepoužije
        val bezSki = u(s.PG_SUB_BEZ_SKI)
        val info = S(ZdrojUrceni.ZNAK_TESTU, setOf(VYDAVATEL_PG_NEZNAMY))
        over("vydavatel v .p12 bez SKI", pgLeaf, listOf(bezSki, pgRoot), info, O(ZNAK_TESTU))
    }

    @Test
    fun rozporRetezce() {
        val rozpor = O(ROZPOR_RETEZCE)
        over("napodobenina SubCA bez rootu", pgLeaf, listOf(u(s.PODVRZENA_PG_SUB)), rozpor, rozpor)
        over("PG SubCA pod PROD rootem", pgLeaf, listOf(u(s.PG_SUB_POD_PROD_ROOT), prodRoot), rozpor, rozpor)
        over("známá SubCA pod cizím rootem", pgLeaf, listOf(pgSub, u(s.PODVRZENY_PG_ROOT)), rozpor, rozpor)
        over("dva kandidáti na SubCA", pgLeaf, listOf(pgSub, u(s.PODVRZENA_PG_SUB), pgRoot), rozpor, rozpor)
        over("dva kandidáti na root", pgLeaf, listOf(pgSub, pgRoot, u(s.PODVRZENY_PG_ROOT)), rozpor, rozpor)
    }

    /** Q-4a-1 A (autor 15. 12. 2026): SubCA se známým SKI a cizím otiskem. */
    @Test
    fun obnovenaSubCa() {
        val rozpor = O(ROZPOR_RETEZCE)
        // stejný subjekt i SKI, nový otisk, pod známým provázaným rootem téhož prostředí → Shoda(ROOT)
        val obnovenaPg = u(s.OBNOVENA_PG_SUB)
        val obnovenaProd = u(s.OBNOVENA_PROD_SUB)
        assertTrue(obnovenaPg.otiskSha256 != pgSub.otiskSha256 && obnovenaProd.otiskSha256 != prodSub.otiskSha256)
        val leafProd = u(s.LEAF_PROD)
        over("obnovená PG SubCA pod PG rootem", pgLeaf, listOf(obnovenaPg, pgRoot), pgRoot1, O(ZNAK_TESTU))
        val prodObnoveny = listOf(prodRoot, obnovenaProd)
        over("obnovená PROD SubCA pod PROD rootem", leafProd, prodObnoveny, O(JINE_PROSTREDI), prodRoot1)
        // stejný subjekt i SKI bez rootu / s neznámým rootem / s napodobeninou rootu → rozpor
        over("obnovená PROD SubCA bez rootu", leafProd, listOf(obnovenaProd), rozpor, rozpor)
        val podNeznamym = listOf(u(s.PG_SUB_POD_NEZNAMYM_ROOTEM), u(s.NEZNAMA_ROOT))
        over("SKI PG SubCA pod neznámým rootem", pgLeaf, podNeznamym, rozpor, rozpor)
        val podNapodobeninou = listOf(u(s.PODVRZENA_PG_SUB), u(s.PODVRZENY_PG_ROOT))
        over("SKI PG SubCA pod napodobeninou rootu", pgLeaf, podNapodobeninou, rozpor, rozpor)
        // stejné SKI, jiný subjekt, pod známým rootem → rozpor
        val jinySubjekt = listOf(u(s.PG_SUB_JINY_SUBJEKT), pgRoot)
        over("SKI PG SubCA, jiný subjekt", u(s.LEAF_PG_SUB_JINY_SUBJEKT), jinySubjekt, rozpor, rozpor)
        // SKI a subjekt PG SubCA pod PROD rootem (jiné prostředí) → rozpor
        over("PG SubCA pod PROD rootem", pgLeaf, listOf(u(s.PG_SUB_POD_PROD_ROOT), prodRoot), rozpor, rozpor)
        // souměrně: SKI a subjekt PROD SubCA pod PG rootem → rozpor
        over("PROD SubCA pod PG rootem", leafProd, listOf(u(s.PROD_SUB_POD_PG_ROOT), pgRoot), rozpor, rozpor)
    }

    @Test
    fun rozporZnakuZRuznychProstredi() {
        // syntetická sada: napodobenina PG rootu vedená jako PRODUKCE ROOT, skutečná PG SubCA jako PG SUB
        val falesnyRoot = u(s.PODVRZENY_PG_ROOT)
        val zname = ZnameCa(
            listOf(znama(falesnyRoot, PRODUKCE, ZnamaCa.Role.ROOT), znama(pgSub, PLAYGROUND, ZnamaCa.Role.SUB)),
        )
        val rozpor = O(ROZPOR_RETEZCE)
        over("znaky PG i PROD", pgLeaf, listOf(pgSub, falesnyRoot), rozpor, rozpor, zname)
    }

    @Test
    fun neznamyVydavatel() {
        val neznama = listOf(u(s.NEZNAMA_ROOT), u(s.NEZNAMA_SUB))
        val nv = O(NEZNAMY_VYDAVATEL)
        over("neznámý, bez OID", u(s.LEAF_NEZNAMY), neznama, nv, nv)
        over("neznámý, bez řetězce", u(s.LEAF_NEZNAMY), emptyList(), nv, nv)
        over("neznámý, OID 10.1.1020.x", u(s.LEAF_NEZNAMY_OID_1020), neznama, nv, nv)
        over("neznámý, OID 10.1.102", u(s.LEAF_NEZNAMY_OID_PROD), neznama, O(ROZPOR_RETEZCE), nv)
    }

    @Test
    fun syntetickaSadaCa() {
        // interní přetížení: neznámá CA zapsaná jako produkční → Shoda(ROOT) v produkci
        val root = u(s.NEZNAMA_ROOT)
        val sub = u(s.NEZNAMA_SUB)
        val zname = ZnameCa(listOf(znama(root, PRODUKCE, ZnamaCa.Role.ROOT), znama(sub, PRODUKCE, ZnamaCa.Role.SUB)))
        val leaf = u(s.LEAF_NEZNAMY_OID_PROD)
        val jine = O(JINE_PROSTREDI)
        over("syntetická PROD sada", leaf, listOf(root, sub), jine, S(ZdrojUrceni.ROOT, root = root), zname)
        over("syntetická sada, AKI", leaf, emptyList(), jine, S(ZdrojUrceni.AKI), zname)
        // výchozí sada ji nezná
        over("výchozí sada", leaf, listOf(root, sub), O(ROZPOR_RETEZCE), O(NEZNAMY_VYDAVATEL))
    }

    // ------------------------------------------------------------------ další pravidla

    @Test
    fun leafVRetezciADuplicity() {
        val dup = listOf(pgLeaf, pgSub, pgSub, pgRoot, pgRoot, u(VerejneCa.PG_SUB), pgLeaf)
        over("leaf a duplicity v .p12", pgLeaf, dup, pgRoot1, O(ZNAK_TESTU))
        over("jen leaf v .p12", pgLeaf, listOf(pgLeaf), S(ZdrojUrceni.AKI), O(ZNAK_TESTU))
    }

    @Test
    fun chybejiciAki() {
        val info = S(ZdrojUrceni.ZNAK_TESTU, setOf(VYDAVATEL_PG_NEZNAMY))
        over("leaf bez AKI, s řetězcem", u(s.LEAF_PG_BEZ_AKI), pgRetezec, info, O(ZNAK_TESTU))
        over("leaf bez AKI, bez řetězce", u(s.LEAF_PG_BEZ_AKI), emptyList(), info, O(ZNAK_TESTU))
        assertNull(u(s.LEAF_PG_BEZ_AKI).aki)
    }

    @Test
    fun kontrolaLeafMaPrednost() {
        over("leaf je CA", u(s.LEAF_JE_CA), pgRetezec, O(DuvodOdmitnuti.JE_CA), O(DuvodOdmitnuti.JE_CA))
        over("leaf EC", u(s.LEAF_EC), pgRetezec, O(DuvodOdmitnuti.KLIC_NENI_RSA), O(DuvodOdmitnuti.KLIC_NENI_RSA))
        over("SubCA místo leaf", pgSub, listOf(pgRoot), O(DuvodOdmitnuti.JE_CA), O(DuvodOdmitnuti.JE_CA))
    }

    @Test
    fun overenyCertifikatJeKopie() {
        val v = KontrolaProstrediCertifikatu.vyhodnot(pgLeaf, pgRetezec, PLAYGROUND)
        val shoda = assertIs<VerdiktProstredi.Shoda>(v)
        assertEquals("eet-pg-7ec806e61e00a9d9", shoda.overeny.alias)
        shoda.overeny.leaf.der.fill(0)
        assertEquals(pgLeaf.otiskSha256, Sha256.digest(shoda.overeny.leaf.der).naHex())
        val vp = KontrolaProstrediCertifikatu.vyhodnot(u(s.LEAF_PROD), prodRetezec, PRODUKCE)
        val p = assertIs<VerdiktProstredi.Shoda>(vp)
        assertTrue(p.overeny.alias.startsWith("eet-prod-"))
        assertTrue(AliasKlice.platny(PRODUKCE, p.overeny.alias))
        // výpis bez subjektu a EIČ
        listOf(shoda.toString(), shoda.overeny.toString()).forEach { assertTrue("CZ00000019" !in it, it) }
    }

    @Test
    fun prefixyOid() {
        assertTrue(KontrolaProstrediCertifikatu.OID_PROD.endsWith("."))
        assertTrue(KontrolaProstrediCertifikatu.OID_PG.all { it.endsWith(".") })
    }

    private fun znama(c: X509Udaje, p: EetEnvironment, role: ZnamaCa.Role) = ZnamaCa(
        p,
        role,
        c.otiskSha256,
        c.ski!!.naHex(),
        Sha256.digest(c.subjekt.der).naHex(),
        c.subjekt.cn!!,
    )
}
