package cz.ok3nko.eet.certifikat

import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Diferenciálně proti parseru JDK (docs/31 kap. 8.2): co přijmeme my, musí přijmout i JDK a dát stejná pole;
 * `INTERNI` = selhání. Opačný směr (JDK přijme, my odmítneme) je v pořádku – jsme přísnější.
 *
 * Výjimky (části, které parser podle docs/31 kap. 2.2 záměrně nečte a JDK ano): obsah neznámých rozšíření,
 * kvalifikátory politik, `authorityCertIssuer` v AKI a klíč jiný než RSA (JDK ověřuje bod EC na křivce;
 * leaf s ním odmítne `KontrolaLeaf`). Takové vstupy se při odmítnutí JDK jen počítají.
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
        var neprurhledne = 0
        val mutace = List(FUZZ_ITERACI) { Mutace.mutuj(r, Mutace.vzory[r.nextInt(Mutace.vzory.size)]) }
        (Mutace.vzory + mutace).forEachIndexed { n, m ->
            val v = DerCteni.certifikat(m, MAX_DER_CA_B)
            if (v is VysledekDer.Chyba) assertNotEquals(ChybaDer.INTERNI, v.duvod, "vstup $n")
            if (v !is VysledekDer.Ok) return@forEachIndexed
            prijato++
            val j = jdk(m)
            when {
                j.isSuccess -> shodnaPole(v.udaje, j.getOrThrow(), n)
                v.udaje.algoritmusKlice != X509Udaje.OID_RSA || maNepruhledne(m) -> neprurhledne++
                else -> fail("vstup $n: my Ok, JDK odmítl: ${j.exceptionOrNull()?.message} HEX ${m.naHex()}")
            }
        }
        println("DerDiferencialniJvmTest: přijato $prijato, z toho JDK odmítl v neprůhledné části $neprurhledne")
        assertTrue(prijato >= Mutace.vzory.size)
    }

    /** Certifikát (už přijatý naším parserem) má část, kterou parser záměrně nečte. */
    private fun maNepruhledne(der: ByteArray): Boolean {
        val top = DerCtecka(der, 0, der.size, 0)
        val cert = top.uvnitr(top.dalsi())
        val tbs = cert.uvnitr(cert.dalsi())
        var ext: Tlv? = null
        while (!tbs.jeKonec()) {
            val t = tbs.dalsi()
            if (t.tag == DerTag.KONTEXT_3) ext = t
        }
        val seznam = ext?.let { e -> tbs.uvnitr(e).let { it.uvnitr(it.dalsi()) } } ?: return false
        var nalezeno = false
        while (!seznam.jeKonec()) {
            val e = seznam.uvnitr(seznam.dalsi())
            val oid = DerHodnoty.oid(der, e.dalsi())
            var hodnota = e.dalsi()
            if (hodnota.tag == DerTag.BOOLEAN) hodnota = e.dalsi()
            nalezeno = nalezeno || nepruhledneRozsireni(der, oid, hodnota)
        }
        return nalezeno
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
    }
}
