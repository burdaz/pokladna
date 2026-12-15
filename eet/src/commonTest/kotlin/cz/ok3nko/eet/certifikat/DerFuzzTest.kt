package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.vzory.FsVzory
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** Počet iterací fuzzu: JVM 20 000, iOS 2 000 (docs/31 kap. 8.1). */
internal expect val FUZZ_ITERACI: Int

/** Mutace platných certifikátů (pevný seed; sdílí `DerFuzzTest` a `DerDiferencialniJvmTest`). */
internal object Mutace {
    const val SEED = 20_261_215

    val vzory: List<ByteArray> by lazy {
        FsVzory.ALL.map { Base64.decode(it.certificateBase64) } +
            listOf(VerejneCa.PROD_ROOT, VerejneCa.PROD_SUB, VerejneCa.PG_ROOT, VerejneCa.PG_SUB) +
            listOf(
                SyntetickeCertifikaty.LEAF_PROD,
                SyntetickeCertifikaty.LEAF_EC,
                SyntetickeCertifikaty.LEAF_KRITICKE_NEZNAME,
                SyntetickeCertifikaty.NEZNAMA_ROOT,
            ) +
            CertDer().der()
    }

    private val ZAJIMAVE = intArrayOf(0x00, 0x01, 0x7F, 0x80, 0x81, 0x82, 0x83, 0x84, 0xFF, 0x30, 0x1F, 0x2B, 0x5A)

    fun mutuj(r: Random, vstup: ByteArray): ByteArray {
        var b = vstup
        repeat(1 + r.nextInt(3)) { b = jedna(r, b) }
        return b
    }

    private fun jedna(r: Random, b: ByteArray): ByteArray {
        if (b.isEmpty()) return byteArrayOf(r.nextInt().toByte())
        val i = r.nextInt(b.size)
        val pred = b.copyOfRange(0, i)
        val za = b.copyOfRange(i, b.size)
        return when (r.nextInt(7)) {
            0 -> b.copyOf().also { it[i] = r.nextInt().toByte() }
            1 -> b.copyOf().also { it[i] = ZAJIMAVE[r.nextInt(ZAJIMAVE.size)].toByte() }
            2 -> b.copyOf().also { it[i] = (it[i].toInt() xor (1 shl r.nextInt(8))).toByte() }
            3 -> pred + b.copyOfRange(minOf(b.size, i + 1 + r.nextInt(4)), b.size)
            4 -> pred + ByteArray(1 + r.nextInt(3)) { r.nextInt().toByte() } + za
            5 -> pred
            else -> pred + kopieUseku(r, b) + za
        }
    }

    private fun kopieUseku(r: Random, b: ByteArray): ByteArray {
        val j = r.nextInt(b.size)
        return b.copyOfRange(j, j + minOf(1 + r.nextInt(16), b.size - j))
    }
}

/** Fuzz parseru (docs/31 kap. 8.1): nikdy nehází, nikdy `INTERNI`, `Ok` je konzistentní. */
class DerFuzzTest {

    @Test
    fun vzoryProjdou() {
        Mutace.vzory.forEach { v ->
            val r = DerCteni.certifikat(v, MAX_DER_CA_B)
            assertTrue(r is VysledekDer.Ok, "$r")
        }
    }

    @Test
    fun mutaceNikdyInterni() {
        val r = Random(Mutace.SEED)
        var ok = 0
        val duvody = mutableMapOf<ChybaDer, Int>()
        repeat(FUZZ_ITERACI) { n ->
            val m = Mutace.mutuj(r, Mutace.vzory[r.nextInt(Mutace.vzory.size)])
            val v = try {
                DerCteni.certifikat(m, MAX_DER_CA_B)
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                fail("iterace $n: výjimka ${e::class.simpleName}")
            }
            if (v is VysledekDer.Ok) {
                ok++
                konzistentni(m, v.udaje, n)
            } else if (v is VysledekDer.Chyba) {
                assertNotEquals(ChybaDer.INTERNI, v.duvod, "iterace $n")
                assertTrue(v.offset in 0..m.size, "iterace $n: offset ${v.offset}")
                duvody[v.duvod] = (duvody[v.duvod] ?: 0) + 1
            }
        }
        println("DerFuzzTest: $FUZZ_ITERACI iterací, Ok $ok, chyby $duvody")
        assertTrue(ok > 0, "žádná mutace neprošla – fuzz by netestoval konzistenci Ok")
    }

    @Test
    fun nahodneBajtyNikdyInterni() {
        val r = Random(Mutace.SEED + 1)
        repeat(FUZZ_ITERACI / 10) { n ->
            val m = ByteArray(r.nextInt(64)) { r.nextInt().toByte() }
            if (m.isNotEmpty() && r.nextBoolean()) m[0] = 0x30
            val v = DerCteni.certifikat(m, MAX_DER_CA_B)
            assertFalse(v is VysledekDer.Chyba && v.duvod == ChybaDer.INTERNI, "iterace $n")
        }
    }

    private fun konzistentni(m: ByteArray, u: X509Udaje, n: Int) {
        assertContentEquals(m, u.der, "iterace $n")
        assertEquals(Sha256.digest(m).naHex(), u.otiskSha256, "iterace $n")
        assertTrue(u.platnyDo > u.platnyOd, "iterace $n")
        assertEquals(u.rsaModul != null, u.rsaBitu != null, "iterace $n")
        u.rsaModul?.let { assertTrue(it[0].toInt() != 0 && u.rsaBitu!! in (it.size - 1) * 8 + 1..it.size * 8) }
        assertTrue(u.politiky.size <= CteniRozsireni.MAX_POLITIK, "iterace $n")
        u.eic?.let { assertTrue(Regex("CZ[0-9]{8,10}").matches(it), "iterace $n") }
        listOf(u.subjekt.zobrazeni(), u.vydavatel.zobrazeni()).forEach { z ->
            assertTrue(z.length <= JmenoX500.MAX_ZOBRAZENI, "iterace $n")
            assertTrue(z.none { it.isISOControl() || it.category == CharCategory.FORMAT }, "iterace $n")
        }
        assertEquals(u.jeSelfSigned, u.subjekt.der.contentEquals(u.vydavatel.der), "iterace $n")
        KontrolaLeaf.over(u) // nehází ani nad mutovanými údaji
    }
}
