package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Diferenciální test (docs/52 Q2 B): [FormatTrezoru] se chová přesně jako původní implementace Androidu
 * ([ReferenceTrezoruV1]) – stejné bajty po každé operaci (přidání, zvýšení, vyklízení, čas) a stejné rozhodnutí
 * rozkladu nad náhodně poškozenými obsahy. Pevná semínka (opakovatelné).
 */
class FormatTrezoruShodaJvmTest {
    private fun FormatTrezoru.Obsah.bajty(p: EetEnvironment) = FormatTrezoru.serializuj(p, this)
    private fun ReferenceTrezoruV1.Obsah.bajty(p: EetEnvironment) = ReferenceTrezoruV1.serializuj(p, this)

    @Test
    fun stejneBajtyPoNahodnychOperacich() {
        for (seminko in 1..40) {
            val rnd = Random(seminko)
            val p = if (seminko % 2 == 0) EetEnvironment.PRODUKCE else EetEnvironment.PLAYGROUND
            var novy = FormatTrezoru.Obsah.PRAZDNY
            var ref = ReferenceTrezoruV1.Obsah.PRAZDNY
            repeat(OPERACI) { krok ->
                if (rnd.nextInt(5) == 0) {
                    val cas = rnd.nextLong(1_767_222_000L, 4_102_441_200L)
                    val n = novy.sCasem(cas)
                    val r = ref.sCasem(cas)
                    assertEquals(r == null, n == null, "semínko $seminko, krok $krok: čas")
                    if (n != null && r != null) {
                        novy = n
                        ref = r
                    }
                } else {
                    val s = StavRady(2026 + rnd.nextInt(8), 1 + rnd.nextInt(9), 1L + rnd.nextInt(50))
                    val n = novy.sPolozkou(s)
                    val r = ref.sPolozkou(s)
                    assertEquals(r == null, n == null, "semínko $seminko, krok $krok: $s")
                    if (n != null && r != null) {
                        novy = n
                        ref = r
                    }
                }
                assertContentEquals(ref.bajty(p), novy.bajty(p), "semínko $seminko, krok $krok")
            }
        }
    }

    @Test
    fun stejneRozhodnutiNadPoskozenymObsahem() {
        val zaklady = ZlateVzorkyTrezoru.VSE.map { it.prostredi to it.bajty } +
            ZlateVzorkyTrezoru.NEPLATNE_TELA.map { EetEnvironment.PRODUKCE to ReferenceTrezoruV1.sSouctem(it.second) }
        val rnd = Random(SEMINKO_MUTACI)
        var platnych = 0
        for ((p, zaklad) in zaklady) {
            for (i in 0 until MUTACI) {
                val b = zmen(zaklad, rnd)
                // mutace s přepočteným součtem zkoumá validaci řádků, ne jen součet
                val vstup = if (rnd.nextBoolean()) prepocitejSoucet(b) else b
                for (prostredi in EetEnvironment.entries) {
                    val r = ReferenceTrezoruV1.rozloz(vstup, prostredi)
                    val n = FormatTrezoru.rozloz(vstup, prostredi)
                    assertEquals(r == null, n == null, "mutace $i ${vstup.decodeToString()}")
                    if (r != null && n != null) {
                        platnych++
                        assertContentEquals(r.bajty(prostredi), n.bajty(prostredi))
                    }
                }
            }
        }
        assertTrue(platnych > 0, "žádná mutace neprošla – test by nic neověřil")
    }

    private fun zmen(b: ByteArray, rnd: Random): ByteArray {
        val m = b.copyOf()
        if (m.isEmpty()) return m
        return when (rnd.nextInt(4)) {
            0 -> m.also { it[rnd.nextInt(it.size)] = ZNAKY[rnd.nextInt(ZNAKY.size)] }

            1 -> m.copyOf(rnd.nextInt(m.size))

            2 -> {
                val i = rnd.nextInt(m.size)
                m.copyOfRange(0, i) + ZNAKY[rnd.nextInt(ZNAKY.size)] + m.copyOfRange(i, m.size)
            }

            else -> m
        }
    }

    /** Nahradí řádek `sha256=` správným součtem těla před ním (je-li celý). */
    private fun prepocitejSoucet(b: ByteArray): ByteArray {
        val t = b.toString(Charsets.ISO_8859_1)
        val i = t.lastIndexOf("sha256=")
        if (i < 0) return b
        return ReferenceTrezoruV1.sSouctem(t.substring(0, i)).takeIf { t.substring(0, i).all { it.code < 128 } } ?: b
    }

    private companion object {
        const val OPERACI = 400
        const val MUTACI = 300
        const val SEMINKO_MUTACI = 52
        val ZNAKY = "0123456789;=\nrc-+ \rxé".encodeToByteArray() + byteArrayOf(0x80.toByte(), 0)
    }
}
