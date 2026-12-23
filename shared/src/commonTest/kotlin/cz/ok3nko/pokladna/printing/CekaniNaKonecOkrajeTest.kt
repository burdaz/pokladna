package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Okrajové případy čekání na konec úlohy (docs/47 kap. 13.4, O1): mez limitu, strop 4 KiB přesně a souhrnně přes
 * vyčtení i čekání, poloha platného bajtu v přečteném bloku, výjimka až po dotazu.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CekaniNaKonecOkrajeTest {
    private class Odpojeno : Exception()

    /** Tiskárna se scénářem: bloky před dotazem a po něm, každé `precti` vrátí nejvýš jeden blok. */
    private class Skript(private val spojeni: FakeSpojeni) : PrijemTisku {
        val predDotazem = ArrayDeque<ByteArray>()
        val poDotazu = ArrayDeque<ByteArray>()
        var chybaPoDotazu: Exception? = null
        var nejvetsiCil = 0

        override suspend fun precti(cil: ByteArray): Int {
            nejvetsiCil = maxOf(nejvetsiCil, cil.size)
            val fronta = if (spojeni.dotazZapsan) {
                chybaPoDotazu?.let { throw it }
                poDotazu
            } else {
                predDotazem
            }
            val blok = fronta.removeFirstOrNull() ?: return 0
            check(blok.size <= cil.size) { "blok větší než buffer" }
            blok.copyInto(cil)
            return blok.size
        }
    }

    private fun cizi(n: Int) = ByteArray(n) { 0x11 }

    /** [n] cizích bajtů po 64 B. */
    private fun ArrayDeque<ByteArray>.pridejCizi(n: Int) {
        var zbyva = n
        while (zbyva > 0) {
            val k = minOf(CekaniNaKonec.BUFFER_B, zbyva)
            addLast(cizi(k))
            zbyva -= k
        }
    }

    private fun TestScope.over(
        cekani: CekaniNaKonec,
        spojeni: FakeSpojeni,
        prijem: PrijemTisku,
        limitMs: Long,
        minimumMs: Long = 0,
        ukoncit: () -> Boolean = { false },
    ): KonecUlohy {
        var konec: KonecUlohy? = null
        val uloha = launch { konec = cekani.over(spojeni, prijem, limitMs, minimumMs, ukoncit) }
        testScheduler.advanceUntilIdle()
        assertTrue(uloha.isCompleted)
        return checkNotNull(konec)
    }

    // --- pomalé vyprázdnění: odpověď pozdě, ale v limitu

    @Test
    fun odpovedTesnePredLimitemPotvrdiVLimituUzNe() = runTest {
        val limit = 2_000L
        val pozde = FakeSpojeni()
        pozde.sPrijmem(testTimeSource).zpozdeniMs = limit - CekaniNaKonec.KROK_MS
        assertEquals(KonecUlohy.POTVRZENO, over(CekaniNaKonec(testTimeSource), pozde, pozde.prijem!!, limit))
        assertEquals(limit - CekaniNaKonec.KROK_MS, currentTime)
        val od = currentTime
        val vLimitu = FakeSpojeni()
        vLimitu.sPrijmem(testTimeSource).zpozdeniMs = limit
        assertEquals(KonecUlohy.NEPOTVRZENO, over(CekaniNaKonec(testTimeSource), vLimitu, vLimitu.prijem!!, limit))
        assertEquals(limit, currentTime - od)
    }

    @Test
    fun poPotvrzeniSeLimitNeuplatniACekaSeNaMinimum() = runTest {
        // doba tisku je delší než limit odpovědi: potvrzená úloha stejně počká na dotištění
        val s = FakeSpojeni()
        val prijem = s.sPrijmem(testTimeSource)
        val cekani = CekaniNaKonec(testTimeSource)
        assertEquals(KonecUlohy.POTVRZENO, over(cekani, s, prijem, limitMs = 1_000, minimumMs = 6_000))
        assertTrue(currentTime in 6_000..6_000 + CekaniNaKonec.KROK_MS, "$currentTime")
        assertEquals(currentTime, cekani.cekaniMs)
    }

    @Test
    fun poPotvrzeniSeUzNecte() = runTest {
        val s = FakeSpojeni()
        val skript = Skript(s)
        s.prijem = skript
        skript.poDotazu += byteArrayOf(0x12)
        // cokoli dalšího by po potvrzení přišlo, se nečte (ani nepočítá do stropu)
        skript.poDotazu.pridejCizi(2 * CekaniNaKonec.STROP_B)
        val cekani = CekaniNaKonec(testTimeSource)
        assertEquals(KonecUlohy.POTVRZENO, over(cekani, s, skript, limitMs = 1_000, minimumMs = 3_000))
        assertEquals(1, cekani.prijato)
    }

    // --- strop 4 KiB

    /** Do stropu se počítá i odpověď: strop přesně = ještě platí, o bajt víc = konec (blok přes strop se nevykládá). */
    @Test
    fun stropPresneVcetneOdpovediJesteNeukonci() = runTest {
        val pripady = listOf(
            CekaniNaKonec.STROP_B - 1 to KonecUlohy.POTVRZENO,
            CekaniNaKonec.STROP_B to KonecUlohy.NEPOTVRZENO,
        )
        for ((cizich, ocekavano) in pripady) {
            val s = FakeSpojeni()
            val skript = Skript(s)
            skript.predDotazem.pridejCizi(cizich)
            skript.poDotazu += byteArrayOf(0x12)
            val cekani = CekaniNaKonec(testTimeSource)
            val od = currentTime
            assertEquals(ocekavano, over(cekani, s, skript, limitMs = 5_000), "cizich=$cizich")
            assertEquals(cizich + 1, cekani.prijato)
            assertEquals(1, s.pocetDotazu)
            assertEquals(0, currentTime - od, "konec bez čekání na limit")
        }
    }

    @Test
    fun bajtNadStropPredDotazemUkonciBezDotazu() = runTest {
        val s = FakeSpojeni()
        val skript = Skript(s)
        skript.predDotazem.pridejCizi(CekaniNaKonec.STROP_B + 1)
        skript.poDotazu += byteArrayOf(0x12)
        val cekani = CekaniNaKonec(testTimeSource)
        assertEquals(KonecUlohy.NEPOTVRZENO, over(cekani, s, skript, limitMs = 5_000))
        assertEquals(0, currentTime)
        assertEquals(0, s.pocetDotazu)
        assertEquals(CekaniNaKonec.BUFFER_B, skript.nejvetsiCil)
    }

    @Test
    fun stropSeScitaPresVycteniICekani() = runTest {
        val s = FakeSpojeni()
        val skript = Skript(s)
        skript.predDotazem.pridejCizi(CekaniNaKonec.STROP_B - 100)
        // po dotazu jen cizí bajty, platná odpověď až za stropem
        skript.poDotazu.pridejCizi(101)
        skript.poDotazu += byteArrayOf(0x12)
        val cekani = CekaniNaKonec(testTimeSource)
        assertEquals(KonecUlohy.NEPOTVRZENO, over(cekani, s, skript, limitMs = 20_000))
        assertTrue(currentTime < 1_000, "strop, ne limit: $currentTime")
        assertEquals(CekaniNaKonec.STROP_B + 1, cekani.prijato)
    }

    @Test
    fun stropPlatiNaUlohuPocitadloSeNuluje() = runTest {
        val cekani = CekaniNaKonec(testTimeSource)
        repeat(3) { i ->
            val s = FakeSpojeni()
            val skript = Skript(s)
            skript.predDotazem.pridejCizi(CekaniNaKonec.STROP_B - 10)
            skript.poDotazu += byteArrayOf(0x12)
            assertEquals(KonecUlohy.POTVRZENO, over(cekani, s, skript, limitMs = 5_000), "úloha $i")
            assertEquals(CekaniNaKonec.STROP_B - 9, cekani.prijato)
        }
    }

    // --- platný bajt v bloku

    @Test
    fun platnyBajtKdekoliVBlokuPotvrdi() = runTest {
        val bloky = listOf(
            byteArrayOf(0x12, 0x11, 0x11),
            byteArrayOf(0x00, 0x12, 0x11),
            byteArrayOf(0x11, 0x00, 0x16),
            ByteArray(CekaniNaKonec.BUFFER_B) { 0x11 }.also { it[it.lastIndex] = 0x12 },
        )
        for (blok in bloky) {
            val s = FakeSpojeni()
            val skript = Skript(s)
            skript.poDotazu += blok
            val konec = over(CekaniNaKonec(testTimeSource), s, skript, 2_000)
            assertEquals(KonecUlohy.POTVRZENO, konec, blok.toList().toString())
        }
    }

    @Test
    fun platnyBajtJenVeVycteniNepotvrdiIKdyzJichJeHodne() = runTest {
        val s = FakeSpojeni()
        val skript = Skript(s)
        repeat(10) { skript.predDotazem += ByteArray(CekaniNaKonec.BUFFER_B) { 0x12 } }
        val cekani = CekaniNaKonec(testTimeSource)
        assertEquals(KonecUlohy.NEPOTVRZENO, over(cekani, s, skript, limitMs = 1_500))
        assertEquals(1_500, currentTime)
        assertEquals(1, s.pocetDotazu, "dotaz jde až po vyčtení všeho")
        assertEquals(10 * CekaniNaKonec.BUFFER_B, cekani.prijato)
    }

    @Test
    fun dotazSeZapiseAzPoUplnemVycteni() = runTest {
        val s = FakeSpojeni()
        val skript = Skript(s)
        repeat(5) { skript.predDotazem += cizi(10) }
        var predDotazemZbyvalo = -1
        s.priZapisu = { _, blok ->
            if (blok.contentEquals(EscPos.dotazStavu())) predDotazemZbyvalo = skript.predDotazem.size
        }
        skript.poDotazu += byteArrayOf(0x12)
        assertEquals(KonecUlohy.POTVRZENO, over(CekaniNaKonec(testTimeSource), s, skript, 2_000))
        assertEquals(0, predDotazemZbyvalo)
    }

    // --- chyby

    @Test
    fun vyjimkaCteniAzPoDotazuProbublaACekaniMsSeZapise() = runTest {
        val s = FakeSpojeni()
        val skript = Skript(s)
        val cekani = CekaniNaKonec(testTimeSource)
        launch {
            delay(700)
            skript.chybaPoDotazu = Odpojeno()
        }
        assertFailsWith<Odpojeno> { cekani.over(s, skript, 5_000, 0) { false } }
        assertEquals(1, s.pocetDotazu)
        assertTrue(currentTime in 700..700 + CekaniNaKonec.KROK_MS, "$currentTime")
        assertEquals(currentTime, cekani.cekaniMs)
    }
}
