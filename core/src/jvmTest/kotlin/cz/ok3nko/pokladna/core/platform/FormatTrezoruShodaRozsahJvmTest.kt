package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * Doplněk diferenciálního testu (docs/52 Q2 B – chování Androidu se nesmí změnit): [FormatTrezoru] proti zmrazené
 * původní implementaci ([ReferenceTrezoruV1]) přes **celý** rozsah roků 2026–2099, Z 1–9, čísel do 9 999 999
 * a času FS; zápisy starších roků vedle novějších (vyklízení budoucích z pohledu zapisované položky), `stavy()`
 * proti původnímu řazení `sortedBy { poradi }` a rozklad bajtů původní implementace novou (a naopak).
 */
class FormatTrezoruShodaRozsahJvmTest {
    @Test
    fun celyRozsahStejneBajtyAStavy() {
        for (seminko in 100..130) {
            val rnd = Random(seminko)
            val p = EetEnvironment.entries[seminko % 2]
            var novy = FormatTrezoru.Obsah.PRAZDNY
            var ref = ReferenceTrezoruV1.Obsah.PRAZDNY
            repeat(OPERACI) { krok ->
                val popis = "semínko $seminko, krok $krok"
                if (rnd.nextInt(7) == 0) {
                    val cas = when (rnd.nextInt(3)) {
                        0 -> CAS_MIN
                        1 -> CAS_MAX_MIMO - 1
                        else -> rnd.nextLong(CAS_MIN, CAS_MAX_MIMO)
                    }
                    assertEquals(ReferenceTrezoruV1.casPlatny(cas), FormatTrezoru.casPlatny(cas), popis)
                    val n = novy.sCasem(cas)
                    val r = ref.sCasem(cas)
                    assertEquals(r == null, n == null, "$popis: čas")
                    if (n != null && r != null) {
                        novy = n
                        ref = r
                    }
                } else {
                    val rok = when (rnd.nextInt(3)) {
                        0 -> 2026 + rnd.nextInt(74)
                        1 -> 2099 - rnd.nextInt(3)
                        else -> 2040 + rnd.nextInt(4)
                    }
                    val posledni = if (rnd.nextInt(10) == 0) 9_999_999L else 1L + rnd.nextInt(5000)
                    val s = StavRady(rok, 1 + rnd.nextInt(9), posledni)
                    val n = novy.sPolozkou(s)
                    val r = ref.sPolozkou(s)
                    assertEquals(r == null, n == null, "$popis: $s")
                    if (n != null && r != null) {
                        novy = n
                        ref = r
                    }
                }
                val bn = FormatTrezoru.serializuj(p, novy)
                val br = ReferenceTrezoruV1.serializuj(p, ref)
                assertContentEquals(br, bn, popis)
                assertEquals(
                    ref.polozky.sortedBy { it.poradi }.map { StavRady(it.rok, it.z, it.posledni) },
                    novy.stavy(),
                    "$popis: stavy",
                )
                // bajty jedné implementace rozloží druhá se stejným výsledkem
                val zRef = checkNotNull(FormatTrezoru.rozloz(br, p)) { popis }
                val zNoveho = checkNotNull(ReferenceTrezoruV1.rozloz(bn, p)) { popis }
                assertContentEquals(br, FormatTrezoru.serializuj(p, zRef), popis)
                assertContentEquals(bn, ReferenceTrezoruV1.serializuj(p, zNoveho), popis)
            }
        }
    }

    /** Meze času a mimo ně (včetně záporných a `Long` extrémů) – stejné rozhodnutí obou implementací. */
    @Test
    fun mezeCasuShodne() {
        val pripady = listOf(
            Long.MIN_VALUE, -1L, 0L, CAS_MIN - 1, CAS_MIN, CAS_MIN + 1, 1_800_000_000L,
            CAS_MAX_MIMO - 1, CAS_MAX_MIMO, CAS_MAX_MIMO + 1, Long.MAX_VALUE,
        )
        for (c in pripady) assertEquals(ReferenceTrezoruV1.casPlatny(c), FormatTrezoru.casPlatny(c), "$c")
        val ocekavane = listOf(false, false, false, false, true, true, true, true, false, false, false)
        assertEquals(ocekavane, pripady.map { FormatTrezoru.casPlatny(it) })
    }

    private companion object {
        const val OPERACI = 250
        const val CAS_MIN = 1_767_222_000L
        const val CAS_MAX_MIMO = 4_102_441_200L
    }
}
