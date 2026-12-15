package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.DerCtecka
import cz.ok3nko.eet.certifikat.DerHodnoty
import cz.ok3nko.eet.certifikat.DerTag
import cz.ok3nko.eet.certifikat.DerVyjimka
import cz.ok3nko.eet.certifikat.X509Udaje

/**
 * Veřejný klíč RSA jako (n, e) bez úvodních nul – porovnání klíčů v úložišti (docs/31 kap. 4.1.1, op d12).
 * Veřejná data, ale `toString()` je i tak bez hodnot.
 */
internal class RsaVerejny private constructor(private val modul: ByteArray, private val exponent: ByteArray) {

    /** Shoda s veřejným klíčem certifikátu (n i e). */
    fun shoda(leaf: X509Udaje): Boolean {
        val n = leaf.rsaModul
        val e = leaf.rsaExponent
        return n != null && e != null && shoda(n, e)
    }

    fun shoda(n: ByteArray, e: ByteArray): Boolean =
        modul.contentEquals(bezUvodnichNul(n)) && exponent.contentEquals(bezUvodnichNul(e))

    fun shoda(jiny: RsaVerejny): Boolean = shoda(jiny.modul, jiny.exponent)

    override fun toString(): String = "RsaVerejny(${modul.size * BITU_V_BAJTU} b)"

    companion object {
        private const val BITU_V_BAJTU = 8

        /** Z big-endian hodnot (i se znaménkovou úvodní nulou, např. `BigInteger.toByteArray()`). */
        fun z(n: ByteArray, e: ByteArray): RsaVerejny? {
            val nn = bezUvodnichNul(n)
            val ee = bezUvodnichNul(e)
            return if (nn.isEmpty() || ee.isEmpty()) null else RsaVerejny(nn, ee)
        }

        /** Z `RSAPublicKey` PKCS#1 (`SEQUENCE { INTEGER n, INTEGER e }`), přísně DER; jinak null. */
        fun zPkcs1(pkcs1: ByteArray): RsaVerejny? = try {
            val c = DerCtecka(pkcs1, 0, pkcs1.size, 0)
            val s = c.dalsi(DerTag.SEQUENCE)
            c.konec()
            val r = c.uvnitr(s)
            val n = DerHodnoty.kladnyInteger(pkcs1, r.dalsi(DerTag.INTEGER))
            val e = DerHodnoty.kladnyInteger(pkcs1, r.dalsi(DerTag.INTEGER))
            r.konec()
            z(n, e)
        } catch (@Suppress("SwallowedException") _: DerVyjimka) {
            // neplatný DER = žádný klíč (volající to hlásí jako neshodu nebo chybu)
            null
        }

        private fun bezUvodnichNul(b: ByteArray): ByteArray {
            var i = 0
            while (i < b.size && b[i] == 0.toByte()) i++
            return b.copyOfRange(i, b.size)
        }
    }
}
