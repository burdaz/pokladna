package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.FormatTrezoru.Obsah
import cz.ok3nko.pokladna.core.platform.FormatTrezoru.Polozka
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Okrajové případy pravidel řady ve [FormatTrezoru] (docs/52 Q2 B, docs/25 kap. 2.2), které běží na JVM i na iOS
 * (jiná implementace SHA-256): pořadí vyklízení mezi více minulými a budoucími roky, v roce podle prvního zápisu
 * (ne podle Z), invarianty po dlouhé náhodné posloupnosti (strop, nikdy nesnížit, zapisovaná položka zůstává)
 * a tam a zpět přes bajty.
 */
class FormatTrezoruOkrajeTest {
    private fun Obsah.klice() = polozky.map { it.rok to it.z }.toSet()

    private fun Obsah.zapis(rok: Int, poradiZ: Iterable<Int>, posledni: Long = 1): Obsah {
        var o = this
        for (z in poradiZ) o = assertNotNull(o.sPolozkou(StavRady(rok, z, posledni)), "$rok/$z")
        return o
    }

    /** Minulé roky: nejdřív nejstarší rok (ne nejstarší pořadí), v něm dříve založená (ne nejnižší Z). */
    @Test
    fun minulePodleRokuPakPodlePoradi() {
        // 2027 zapsán dřív (pořadí 1–9) než 2026 (10–18, Z obráceně); budoucí 2032 (19–27)
        val o = Obsah.PRAZDNY.zapis(2027, 1..9).zapis(2026, 9 downTo 1).zapis(2032, 1..9)
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, o.polozky.size)
        val p = assertNotNull(o.sPolozkou(StavRady(2030, 1, 1)))
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, p.polozky.size)
        assertEquals(o.klice() - (2026 to 9) + (2030 to 1), p.klice(), "odpadne 2026/9 (nejstarší rok, pořadí 10)")
        assertEquals(28L, p.polozky.single { it.rok == 2030 }.poradi)
        // další přidání: 2026/8 (pořadí 11), pořád ne 2027/1 s pořadím 1
        val q = assertNotNull(p.sPolozkou(StavRady(2030, 2, 1)))
        assertEquals(p.klice() - (2026 to 8) + (2030 to 2), q.klice())
    }

    /** Budoucí roky (bez minulých): nejvzdálenější rok, v něm dříve založená; rok − 1 zůstává. */
    @Test
    fun budouciNejvzdalenejsiPakPodlePoradi() {
        val o = Obsah.PRAZDNY.zapis(2031, 1..9).zapis(2035, 9 downTo 1).zapis(2029, 1..9)
        val p = assertNotNull(o.sPolozkou(StavRady(2030, 1, 1)))
        assertEquals(o.klice() - (2035 to 9) + (2030 to 1), p.klice(), "odpadne 2035/9 (nejvzdálenější, pořadí 10)")
        var r = p
        for (z in 2..9) r = assertNotNull(r.sPolozkou(StavRady(2030, z, 1)))
        assertEquals(9, r.polozky.count { it.rok == 2029 }, "rok − 1 se nevyklízí, dokud jsou budoucí")
        assertEquals(9, r.polozky.count { it.rok == 2031 }, "bližší budoucí rok zůstává")
        assertEquals(0, r.polozky.count { it.rok == 2035 })
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, r.polozky.size)
    }

    /** Pořadí řádků v souboru se zachová; `stavy()` řadí podle pořadí prvního zápisu (smlouva `stavyRady`). */
    @Test
    fun poradiRadkuVSouboruAStavy() {
        val o = Obsah(listOf(Polozka(2027, 3, 7, 9), Polozka(2026, 1, 5, 2), Polozka(2028, 2, 1, 5)), null)
        val b = FormatTrezoru.serializuj(EetEnvironment.PLAYGROUND, o)
        assertTrue(b.decodeToString().contains("r=2027;3;7;9\nr=2026;1;5;2\nr=2028;2;1;5\n"), "pořadí řádků")
        val r = assertNotNull(FormatTrezoru.rozloz(b, EetEnvironment.PLAYGROUND))
        assertContentEquals(b, FormatTrezoru.serializuj(EetEnvironment.PLAYGROUND, r))
        assertEquals(listOf(StavRady(2026, 1, 5), StavRady(2028, 2, 1), StavRady(2027, 3, 7)), r.stavy())
        // nové pořadí = maximum + 1 i při mezerách a neseřazených řádcích
        val n = assertNotNull(r.sPolozkou(StavRady(2027, 4, 1)))
        assertEquals(10L, n.polozky.single { it.z == 4 }.poradi)
    }

    /**
     * Dlouhá náhodná posloupnost přes celý rozsah roků, Z a čísel (pevná semínka): strop 27, unikátní `(rok, Z)`,
     * přítomná položka se nikdy nesníží, zapisovaná položka po zápisu existuje s hodnotou ≥ zapsané, čas FS je
     * monotónní a bajty projdou tam a zpět v obou prostředích.
     */
    @Test
    fun invariantyPoNahodnychOperacich() {
        for (seminko in 1..12) {
            val rnd = Random(seminko * 7919)
            var o = Obsah.PRAZDNY
            repeat(KROKU) { krok ->
                val pred = o.polozky.associate { (it.rok to it.z) to it.posledni }
                val popis = "semínko $seminko, krok $krok"
                if (rnd.nextInt(6) == 0) {
                    val cas = rnd.nextLong(CAS_MIN, CAS_MAX_MIMO)
                    val n = o.sCasem(cas)
                    if (n == null) {
                        assertTrue(cas <= (o.casFs ?: Long.MIN_VALUE), popis)
                    } else {
                        assertEquals(cas, n.casFs, popis)
                        o = n
                    }
                } else {
                    val rok = if (rnd.nextBoolean()) 2026 + rnd.nextInt(6) else 2026 + rnd.nextInt(74)
                    val s = StavRady(rok, 1 + rnd.nextInt(9), 1L + rnd.nextLong(9_999_999L))
                    val n = o.sPolozkou(s)
                    if (n == null) {
                        assertTrue((pred[s.rok to s.z] ?: 0) >= s.posledni, "$popis: null jen beze změny")
                    } else {
                        assertEquals(s.posledni, n.polozky.single { it.rok == s.rok && it.z == s.z }.posledni, popis)
                        for (p in n.polozky) {
                            val b = pred[p.rok to p.z] ?: continue
                            assertTrue(p.posledni >= b, "$popis: ${p.rok}/${p.z} snížena")
                        }
                        assertEquals(o.casFs, n.casFs, "$popis: zápis řady nemění čas")
                        o = n
                    }
                }
                assertTrue(o.polozky.size <= ZarizeniTrezor.MAX_STAVU_RADY, popis)
                assertEquals(o.polozky.size, o.klice().size, "$popis: duplicitní (rok, Z)")
                assertEquals(o.polozky.size, o.polozky.map { it.poradi }.toSet().size, "$popis: duplicitní pořadí")
                if (krok % 25 == 0) tamAZpet(o, popis)
            }
            tamAZpet(o, "semínko $seminko, konec")
        }
    }

    private fun tamAZpet(o: Obsah, popis: String) {
        for (p in EetEnvironment.entries) {
            val b = FormatTrezoru.serializuj(p, o)
            assertTrue(b.size <= FormatTrezoru.MAX_BAJTU, popis)
            val r = assertNotNull(FormatTrezoru.rozloz(b, p), "$popis: $p")
            assertEquals(o.casFs, r.casFs, popis)
            assertEquals(
                o.polozky.map { listOf(it.rok.toLong(), it.z.toLong(), it.posledni, it.poradi) },
                r.polozky.map { listOf(it.rok.toLong(), it.z.toLong(), it.posledni, it.poradi) },
                popis,
            )
            assertContentEquals(b, FormatTrezoru.serializuj(p, r), popis)
        }
    }

    private companion object {
        const val KROKU = 300
        const val CAS_MIN = 1_767_222_000L
        const val CAS_MAX_MIMO = 4_102_441_200L
    }
}
