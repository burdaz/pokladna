package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Bajty z `EscPos` čte nezávislý simulátor tiskárny [DekoderEscPos] (docs/47 kap. 6.2, 11). */
@OptIn(ExperimentalCoroutinesApi::class)
class EscPosDekoderTest {
    private val sirky = listOf(256, 384, 576, 832)

    /** Nesouměrný vzor, aby se poznalo prohození os, bitů i pruhů; [prazdne] řádky jsou bílé. */
    private fun cerny(x: Int, y: Int, prazdne: (Int) -> Boolean) =
        !prazdne(y) && ((x * 7 + y * 13 + x * y) % 5 == 0 || x == y || x == 0)

    private fun plan(sirka: Int, vyska: Int, prazdne: (Int) -> Boolean = { false }) = PlanRastru(vyska) { od, h ->
        val bity = ByteArray(sirka / 8 * h)
        for (y in 0 until h) {
            for (x in 0 until sirka) {
                if (cerny(x, od + y, prazdne)) {
                    val i = y * sirka / 8 + x / 8
                    bity[i] = (bity[i].toInt() or (1 shl (7 - x % 8))).toByte()
                }
            }
        }
        bity
    }

    private fun ocekavane(sirka: Int, vyska: Int, prazdne: (Int) -> Boolean = { false }) =
        List(vyska) { y -> BooleanArray(sirka) { x -> cerny(x, y, prazdne) } }.obraz()

    private fun spoj(davky: Sequence<DavkaTisku>): ByteArray {
        val s = davky.toList()
        val vystup = ByteArray(s.sumOf { it.bajty.size })
        s.fold(0) { od, d -> d.bajty.copyInto(vystup, od).let { od + d.bajty.size } }
        return vystup
    }

    /** Výška, kterou příkaz skutečně vytiskne: `ESC *` tiskne jen celé pruhy. */
    private fun vyskaTisku(prikaz: PrikazRastru, vyska: Int) = when (prikaz) {
        PrikazRastru.GS_V_0 -> vyska
        PrikazRastru.ESC_HVEZDICKA_24, PrikazRastru.ESC_HVEZDICKA_8 -> (vyska + 23) / 24 * 24
    }

    /** `ESC *` 8 bodů: každá trojice řádků splyne do jednoho bodu (černá vyhrává). */
    private fun poTrojicich(radky: List<String>): List<String> = radky.chunked(3).flatMap { t ->
        val bod = CharArray(t[0].length) { x -> if (t.any { it[x] == '#' }) '#' else '.' }.concatToString()
        List(t.size) { bod }
    }

    private fun overRoundTrip(
        sirka: Int,
        vyska: Int,
        prikaz: PrikazRastru,
        preskakovat: Boolean,
        prazdne: (Int) -> Boolean,
    ) {
        val popis = "$sirka×$vyska $prikaz preskakovat=$preskakovat"
        val davky = EscPos.rastr(plan(sirka, vyska, prazdne), sirka, prikaz, preskakovat)
        val d = DekoderEscPos(sirka).dekoduj(spoj(davky))
        assertEquals(emptyList(), d.chyby, popis)
        assertTrue(!d.utrzeno && d.textVBufferu.isEmpty() && d.texty.isEmpty(), popis)
        val bila = ".".repeat(sirka)
        // prázdný konec se posouvá přes `ESC J` přesně, na celý pruh se dorovnává jen tištěný
        val celych = vyskaTisku(prikaz, vyska)
        val pruh = vyskaTisku(prikaz, 1)
        val konecPrazdny = preskakovat && (celych - pruh until vyska).all(prazdne)
        val rastr = ocekavane(sirka, vyska, prazdne) + List(if (konecPrazdny) 0 else celych - vyska) { bila }
        val cekano = if (prikaz == PrikazRastru.ESC_HVEZDICKA_8) poTrojicich(rastr) else rastr
        assertEquals(cekano, d.radky.obraz(), popis)
        assertEquals(preskakovat, "ESC J" in d.prikazy, popis)
    }

    @Test
    fun roundTripVsechPrikazuASirek() {
        // prázdné: začátek, přes hranici pruhu, celé pruhy i konec; 131 není násobek 8 ani 24
        val prazdne = { y: Int -> y < 3 || y in 20..29 || y in 48..103 || y >= 121 }
        for (sirka in sirky) {
            for (prikaz in PrikazRastru.entries) {
                overRoundTrip(sirka, 131, prikaz, preskakovat = false, prazdne)
                overRoundTrip(sirka, 131, prikaz, preskakovat = true, prazdne)
            }
        }
    }

    @Test
    fun roundTripKrajnichVysek() {
        for (prikaz in PrikazRastru.entries) {
            for (vyska in listOf(1, 7, 8, 9, 23, 24, 25, 48)) {
                overRoundTrip(256, vyska, prikaz, preskakovat = false) { false }
            }
        }
    }

    @Test
    fun dlouhaMezeraSePosouvaPo255() {
        // 600 bílých řádků mezi dvěma černými: posuv nejde do jednoho bajtu
        for (prikaz in PrikazRastru.entries) {
            overRoundTrip(256, 648, prikaz, preskakovat = true) { it in 24 until 624 }
        }
    }

    @Test
    fun zcelaBilyRastrJeJenPosuv() {
        for (prikaz in PrikazRastru.entries) {
            val davky = EscPos.rastr(plan(256, 48) { true }, 256, prikaz, preskakovat = true)
            val d = DekoderEscPos(256).dekoduj(spoj(davky))
            assertEquals(48, d.radky.size, "$prikaz")
            assertTrue("GS v 0" !in d.prikazy && "ESC *" !in d.prikazy, "$prikaz")
        }
    }

    // --- přerušený a zrušený tisk

    private val malaSirka = 64

    private fun uloha(prikaz: PrikazRastru, sirka: Int = malaSirka) = sequenceOf(EscPos.init()) +
        EscPos.rastr(plan(sirka, 30), sirka, prikaz, preskakovat = false) + EscPos.konec()

    private fun stejne(a: List<BooleanArray>, b: List<BooleanArray>) =
        a.size == b.size && a.indices.all { a[it].contentEquals(b[it]) }

    /** Vše za posledním `ESC @` je přesně [cista] úloha a na papíře nezbyl text ze zbytků příkazů. */
    private fun jeCistyVytisk(d: DekoderEscPos, cista: DekoderEscPos): Boolean {
        val (radku, textu) = d.resety.lastOrNull() ?: return false
        return textu == 0 && d.texty.isEmpty() && d.textVBufferu.isEmpty() && !d.utrzeno && d.chyby.isEmpty() &&
            stejne(d.radky.subList(radku, d.radky.size), cista.radky)
    }

    /** Pozice utržení, po kterých nulová výplň a `ESC @` nedá čistý výtisk. */
    private fun spatnePozice(prikaz: PrikazRastru, sirka: Int): Map<Int, String> {
        val davky = uloha(prikaz, sirka).toList()
        val prvni = spoj(davky.asSequence())
        // init, (řádkování), celý první pruh a kus druhého; pak konec úlohy
        val pruh = davky.indexOfFirst { it.bajty.size > 100 }
        val doPozice = davky.take(pruh + 1).sumOf { it.bajty.size }
        val pozice = (0..doPozice + 20) + (prvni.size - 5..prvni.size)
        val dalsi = spoj(sequenceOf(EscPos.vypln()) + uloha(prikaz, sirka))
        val cista = DekoderEscPos(sirka).dekoduj(spoj(uloha(prikaz, sirka)))
        return pozice.distinct().mapNotNull { k ->
            val d = DekoderEscPos(sirka).dekoduj(prvni.copyOf(k) + dalsi)
            // neznámý příkaz utržený na `ESC`/`GS` + NUL tiskárna přeskočí
            d.chyby.removeAll { it == "ESC 0" || it == "GS 0" || it.startsWith("ESC * 0") || it == "GS v bez 0" }
            if (jeCistyVytisk(d, cista)) null else k to "resety=${d.resety.size}, text='${d.textVBufferu}', ${d.chyby}"
        }.toMap()
    }

    @Test
    fun utrzenyTiskSeZotaviNulovouVyplni() {
        for (prikaz in PrikazRastru.entries) {
            for (sirka in listOf(256, 384, 832)) {
                assertEquals(emptyMap(), spatnePozice(prikaz, sirka), "$prikaz $sirka")
            }
        }
    }

    @Test
    fun zruseniNaKazdemBajtuDaCistyDalsiVytisk() = runTest {
        for (prikaz in PrikazRastru.entries) {
            val cista = DekoderEscPos(malaSirka).dekoduj(spoj(uloha(prikaz)))
            val celkem = spoj(uloha(prikaz)).size
            for (k in 0 until celkem) {
                val spojeni = SberBajtu()
                val o = Odesilac(spojeni, blokB = 1, prodlevaMs = 0, cas = testTimeSource) { spojeni.zapisu >= k }
                val v = o.posli(uloha(prikaz))
                // po posledním bajtu poslední dávky už není co rušit
                assertTrue(assertIs<VysledekOdeslani.Zruseno>(v, "$prikaz $k").dopsano)
                val zruseno = DekoderEscPos(malaSirka).dekoduj(spojeni.data)
                assertTrue(!zruseno.utrzeno && zruseno.chyby.isEmpty(), "$prikaz $k ${zruseno.chyby}")
                assertEquals(zruseno.radky.size, assertNotNull(zruseno.resety.lastOrNull()).first, "$prikaz $k")
                // další úloha bez nulové výplně
                val d = DekoderEscPos(malaSirka).dekoduj(spojeni.data + spoj(uloha(prikaz)))
                assertTrue(jeCistyVytisk(d, cista), "$prikaz $k: ${d.chyby} '${d.textVBufferu}'")
            }
        }
    }

    @Test
    fun zruseniTextuNenechaZbytekVBufferu() = runTest {
        val uloha = { sequenceOf(EscPos.init()) + EscPos.text(listOf("Kava 40,00", "CELKEM")) + EscPos.konec() }
        for (k in 0 until spoj(uloha()).size) {
            val spojeni = SberBajtu()
            val o = Odesilac(spojeni, blokB = 1, prodlevaMs = 0, cas = testTimeSource) { spojeni.zapisu >= k }
            o.posli(uloha())
            val d = DekoderEscPos(malaSirka).dekoduj(spojeni.data)
            assertEquals("", d.textVBufferu, "$k")
            assertEquals("ESC @", d.prikazy.last(), "$k")
            assertEquals(emptyList(), d.chyby, "$k")
        }
    }

    // --- zkušební stránka

    @Test
    fun zkusebniStrankaJeCitelnaVeVsechRezimech() {
        for (prikaz in PrikazRastru.entries) {
            for (preskakovat in listOf(false, true)) {
                for (sirka in sirky) {
                    val p = testProfil().copy(
                        sirkaBodu = sirka,
                        prikazRastru = prikaz,
                        preskakovatPrazdne = preskakovat,
                    )
                    val popis = "$prikaz $preskakovat $sirka"
                    val obsah = ZkusebniStranka.vytvor(p, testTextyStranky(), FakeKreslic(vyska = 48))
                    val davky = obsah.davky.toList()
                    overKonec(davky)
                    val d = DekoderEscPos(sirka).dekoduj(spoj(davky.dropLast(1).asSequence()))
                    assertEquals(emptyList(), d.chyby, popis)
                    assertEquals(listOf("ESC/POS TEXT OK"), d.texty, popis)
                    // první řádek stránky je text, zbytek body
                    assertEquals(obsah.radku - 1, d.radky.size, popis)
                    overZnacky(d.radky, popis)
                }
            }
        }
    }

    private fun overKonec(davky: List<DavkaTisku>) =
        assertEquals(EscPos.konec().bajty.toList(), davky.last().bajty.toList())

    /** Oba páry značek (posuv `ESC J` nahoře, prázdné řádky dole) mají stejný rozestup 48 řádků. */
    private fun overZnacky(radky: List<BooleanArray>, popis: String) {
        val plne = radky.indices.filter { y -> radky[y].all { it } }
        val mezery = plne.zipWithNext { a, b -> b - a - 1 }
        assertEquals(2, mezery.count { it == 48 }, "$popis $mezery")
    }

    @Test
    fun nikdeZadnaKodovaStranka() {
        for (rezim in RezimTisku.entries) {
            for (prikaz in PrikazRastru.entries) {
                val p = testProfil().copy(rezim = rezim, prikazRastru = prikaz, preskakovatPrazdne = true)
                val data = spoj(ZkusebniStranka.vytvor(p, testTextyStranky(), FakeKreslic()).davky)
                val d = DekoderEscPos(p.sirkaBodu).dekoduj(data)
                val povolene = setOf("ESC *", "ESC 2", "ESC 3", "ESC J", "ESC d", "GS v 0")
                assertEquals(emptySet(), d.prikazy.toSet() - povolene, "$rezim $prikaz")
                assertEquals(emptyList(), d.chyby, "$rezim $prikaz")
            }
        }
    }
}
