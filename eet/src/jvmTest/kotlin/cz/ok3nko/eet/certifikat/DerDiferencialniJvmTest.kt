package cz.ok3nko.eet.certifikat

import org.ietf.jgss.Oid
import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.naming.ldap.LdapName
import javax.security.auth.x500.X500Principal
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Diferenciálně proti parseru JDK (docs/31 kap. 8.2): co přijmeme my, musí přijmout i JDK a dát stejná pole
 * (platnost, sériové číslo, subjekt, vydavatel, CN, klíč RSA, KU, cA, SKI, AKI keyIdentifier, OID politik);
 * `INTERNI` = selhání. Opačný směr (JDK přijme, my odmítneme) je v pořádku – jsme přísnější.
 *
 * Výjimky (JDK odmítne, my přijmeme), jen se počítají:
 * - mutace se od zdroje liší **jen uvnitř `[3]` extensions** a tam **jen v neprůhledných rozšířeních**
 *   (porovnání po jednotlivých TLV `Extension`; každé odlišné rozšíření musí být v mutaci neprůhledné):
 *   části, které parser podle docs/31 kap. 2.2 záměrně nečte – neznámé rozšíření, politiky s kvalifikátory,
 *   AKI s `authorityCertIssuer` `[1]`;
 * - klíč jiný než RSA (JDK ověřuje bod EC na křivce; leaf s ním odmítne `KontrolaLeaf`).
 *
 * **Závisí na verzi JDK:** které části JDK parsuje a co odmítne, se mezi verzemi mění (nová známá rozšíření,
 * přísnost kódování). Selhání po aktualizaci JDK nejdřív posoudit, zda jde o změnu JDK, nebo o chybu parseru.
 */
class DerDiferencialniJvmTest {

    private val cf = CertificateFactory.getInstance("X.509")

    /** Certifikát z JDK, nebo text výjimky JDK (vstupy jsou syntetické mutace, ne tajné). */
    private fun jdk(der: ByteArray): Result<X509Certificate> = try {
        Result.success(cf.generateCertificate(ByteArrayInputStream(der)) as X509Certificate)
    } catch (e: CertificateException) {
        Result.failure(e)
    }

    @Test
    fun coPrijmemePrijmeIJdk() {
        val r = Random(Mutace.SEED + 2)
        var prijato = 0
        var vyjimky = 0
        val dvojice = Mutace.vzory.map { it to it } + List(FUZZ_ITERACI) {
            val zdroj = Mutace.vzory[r.nextInt(Mutace.vzory.size)]
            zdroj to Mutace.mutuj(r, zdroj)
        }
        dvojice.forEachIndexed { n, (zdroj, m) ->
            val v = DerCteni.certifikat(m, MAX_DER_CA_B)
            if (v is VysledekDer.Chyba) assertNotEquals(ChybaDer.INTERNI, v.duvod, "vstup $n")
            if (v !is VysledekDer.Ok) return@forEachIndexed
            prijato++
            val j = jdk(m)
            when {
                j.isSuccess -> shodnaPole(v.udaje, j.getOrThrow(), n)
                v.udaje.algoritmusKlice != X509Udaje.OID_RSA -> vyjimky++
                jenVRozsirenich(zdroj, m) && jenVNepruhlednych(zdroj, m) -> vyjimky++
                else -> fail("vstup $n: my Ok, JDK odmítl: ${j.exceptionOrNull()?.message} HEX ${m.naHex()}")
            }
        }
        println("DerDiferencialniJvmTest: přijato $prijato, z toho výjimka (JDK odmítl) $vyjimky")
        assertTrue(prijato >= Mutace.vzory.size)
    }

    /** TLV certifikátu mimo `[3]` extensions: prvky tbs kromě `[3]`, algoritmus a podpis. */
    private fun castiMimoRozsireni(der: ByteArray): List<ByteArray> {
        val top = DerCtecka(der, 0, der.size, 0)
        val cert = top.uvnitr(top.dalsi())
        val tbs = cert.uvnitr(cert.dalsi())
        val casti = mutableListOf<ByteArray>()
        while (!tbs.jeKonec()) {
            val t = tbs.dalsi()
            if (t.tag != DerTag.KONTEXT_3) casti += der.tlvBajty(t)
        }
        while (!cert.jeKonec()) casti += der.tlvBajty(cert.dalsi())
        return casti
    }

    /** Mutace (přijatá naším parserem) se od zdroje liší jen uvnitř `[3]` extensions. */
    private fun jenVRozsirenich(zdroj: ByteArray, m: ByteArray): Boolean {
        val a = castiMimoRozsireni(zdroj)
        val b = castiMimoRozsireni(m)
        return a.size == b.size && a.indices.all { a[it].contentEquals(b[it]) }
    }

    /**
     * Rozšíření zdroje a mutace (obě přijatá naším parserem) se liší jen v neprůhledných rozšířeních: stejný
     * počet a po jednotlivých TLV buď bajtově shodná, nebo je rozšíření mutace neprůhledné (neznámé OID,
     * politiky s kvalifikátory, AKI s `[1]`). Mutace OID známého rozšíření na neznámé (např. KU → CDP) je
     * výjimka: neznámé rozšíření parser podle kap. 2.2 nečte, JDK ano.
     */
    private fun jenVNepruhlednych(zdroj: ByteArray, m: ByteArray): Boolean {
        val a = rozsireni(zdroj)
        val b = rozsireni(m)
        return a.size == b.size && a.indices.all { i -> a[i].first.contentEquals(b[i].first) || b[i].second }
    }

    /** Jednotlivá rozšíření: (celý TLV `Extension`, je neprůhledné). */
    private fun rozsireni(der: ByteArray): List<Pair<ByteArray, Boolean>> {
        val top = DerCtecka(der, 0, der.size, 0)
        val cert = top.uvnitr(top.dalsi())
        val tbs = cert.uvnitr(cert.dalsi())
        var ext: Tlv? = null
        while (!tbs.jeKonec()) {
            val t = tbs.dalsi()
            if (t.tag == DerTag.KONTEXT_3) ext = t
        }
        val seznam = ext?.let { e -> tbs.uvnitr(e).let { it.uvnitr(it.dalsi()) } } ?: return emptyList()
        val vysledek = mutableListOf<Pair<ByteArray, Boolean>>()
        while (!seznam.jeKonec()) {
            val extTlv = seznam.dalsi()
            val e = seznam.uvnitr(extTlv)
            val oid = DerHodnoty.oid(der, e.dalsi())
            var hodnota = e.dalsi()
            if (hodnota.tag == DerTag.BOOLEAN) hodnota = e.dalsi()
            vysledek += der.tlvBajty(extTlv) to nepruhledneRozsireni(der, oid, hodnota)
        }
        return vysledek
    }

    private fun nepruhledneRozsireni(der: ByteArray, oid: String, hodnota: Tlv): Boolean {
        val r = DerCtecka(der, hodnota.od, hodnota.konec, 0)
        return when (oid) {
            Der.OID_SKI, Der.OID_KU, Der.OID_BC -> false
            Der.OID_AKI -> akiSVydavatelem(r)
            Der.OID_POLITIKY -> politikySKvalifikatory(r)
            else -> true
        }
    }

    private fun akiSVydavatelem(r: DerCtecka): Boolean {
        val a = r.uvnitr(r.dalsi())
        return generateSequence { if (a.jeKonec()) null else a.dalsi().tag }.any { it == DerTag.KONTEXT_1 }
    }

    private fun politikySKvalifikatory(r: DerCtecka): Boolean {
        val s = r.uvnitr(r.dalsi())
        return generateSequence { if (s.jeKonec()) null else s.dalsi() }.any { pi ->
            val p = s.uvnitr(pi)
            p.dalsi()
            !p.jeKonec()
        }
    }

    private fun shodnaPole(u: X509Udaje, j: X509Certificate, n: Int) {
        assertEquals(j.notBefore.time / 1000, u.platnyOd, "vstup $n notBefore")
        assertEquals(j.notAfter.time / 1000, u.platnyDo, "vstup $n notAfter")
        // obsah INTEGER (dvojkový doplněk) jako JDK
        assertEquals(j.serialNumber, BigInteger(Der.hex(u.serioveCislo)), "vstup $n serial")
        assertTrue(j.subjectX500Principal.encoded.contentEquals(u.subjekt.der), "vstup $n subjekt")
        assertTrue(j.issuerX500Principal.encoded.contentEquals(u.vydavatel.der), "vstup $n vydavatel")
        assertEquals(cnJdk(j.subjectX500Principal), u.subjekt.cn, "vstup $n CN subjektu")
        assertEquals(cnJdk(j.issuerX500Principal), u.vydavatel.cn, "vstup $n CN vydavatele")
        // SPKI JDK normalizuje (doplní NULL parametry), porovnává se modul a exponent
        val klic = j.publicKey
        if (klic is RSAPublicKey) {
            assertEquals(klic.modulus, BigInteger(1, u.rsaModul ?: fail("vstup $n: JDK RSA, my ne")), "vstup $n modul")
            assertEquals(klic.publicExponent, BigInteger(1, u.rsaExponent), "vstup $n exponent")
        } else {
            assertNull(u.rsaModul, "vstup $n: my RSA, JDK ne")
        }
        assertEquals(3, j.version, "vstup $n verze")
        val jku = j.keyUsage
        val ku = u.keyUsage
        assertEquals(jku != null, ku != null, "vstup $n KU")
        if (jku != null && ku != null) {
            KeyUsage.entries.forEach { assertEquals(jku.getOrElse(it.ordinal) { false }, it in ku, "vstup $n KU $it") }
        }
        assertEquals(j.basicConstraints >= 0, u.jeCa == true, "vstup $n cA")
        rozsireniJakoJdk(u, j, n)
    }

    /** SKI, AKI keyIdentifier a OID politik z `getExtensionValue` (nezávislé čtení TLV, OID přes JGSS). */
    private fun rozsireniJakoJdk(u: X509Udaje, j: X509Certificate, n: Int) {
        val ski = j.getExtensionValue(Der.OID_SKI)?.let { Tlv1.obsah(Tlv1.obsah(it)) }
        assertEquals(ski?.takeIf { it.isNotEmpty() }?.naHex(), u.ski?.naHex(), "vstup $n SKI")
        val aki = j.getExtensionValue(Der.OID_AKI)?.let { e ->
            Tlv1.prvky(Tlv1.obsah(Tlv1.obsah(e))).firstOrNull { it[0].toInt() and 0xFF == 0x80 }?.let { Tlv1.obsah(it) }
        }
        assertEquals(aki?.takeIf { it.isNotEmpty() }?.naHex(), u.aki?.naHex(), "vstup $n AKI")
        val politiky = j.getExtensionValue(Der.OID_POLITIKY)?.let { e ->
            Tlv1.prvky(Tlv1.obsah(Tlv1.obsah(e))).map { pi -> Oid(Tlv1.prvky(Tlv1.obsah(pi)).first()).toString() }
        }
        assertEquals(politiky ?: emptyList(), u.politiky, "vstup $n politiky")
    }

    /** CN podle JDK (RFC 2253 → LdapName); null, když chybí nebo je víc než jeden, nebo není řetězec. */
    private fun cnJdk(p: X500Principal): String? {
        val cn = LdapName(p.getName(X500Principal.RFC2253)).rdns.filter { it.type.equals("CN", ignoreCase = true) }
        return (cn.singleOrNull()?.value as? String)
    }

    /** Minimální čtení TLV nezávislé na parseru (jen pro výstup JDK: délky krátké, 0x81, 0x82). */
    private object Tlv1 {
        fun hlavicka(b: ByteArray, i: Int): Pair<Int, Int> {
            val l0 = b[i + 1].toInt() and 0xFF
            return when (l0) {
                0x81 -> 3 to (b[i + 2].toInt() and 0xFF)
                0x82 -> 4 to (((b[i + 2].toInt() and 0xFF) shl 8) or (b[i + 3].toInt() and 0xFF))
                else -> 2 to l0
            }
        }

        fun obsah(b: ByteArray): ByteArray {
            val (h, d) = hlavicka(b, 0)
            return b.copyOfRange(h, h + d)
        }

        fun prvky(b: ByteArray): List<ByteArray> {
            val vysledek = mutableListOf<ByteArray>()
            var i = 0
            while (i < b.size) {
                val (h, d) = hlavicka(b, i)
                vysledek += b.copyOfRange(i, i + h + d)
                i += h + d
            }
            return vysledek
        }
    }
}
