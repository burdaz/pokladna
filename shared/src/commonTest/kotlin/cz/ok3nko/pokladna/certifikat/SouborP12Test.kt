package cz.ok3nko.pokladna.certifikat

import cz.ok3nko.eet.crypto.MAX_P12_B
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.RawSource
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zdroj o [delka] bajtech po nejvýš [blok] B; počítá vydané bajty a zavření, volitelně selže po [chybaPo] B. */
private class PocitanyZdroj(
    private val delka: Long,
    private val blok: Long = 8192,
    private val chybaPo: Long = Long.MAX_VALUE,
) : RawSource {
    var precteno = 0L
        private set
    var zavreno = 0
        private set

    override fun readAtMostTo(sink: Buffer, byteCount: Long): Long {
        if (precteno >= chybaPo) throw IOException("cloud bez signálu")
        if (precteno == delka) return -1
        val n = minOf(byteCount, blok, delka - precteno)
        sink.write(ByteArray(n.toInt()) { (precteno + it).toByte() })
        precteno += n
        return n
    }

    override fun close() {
        zavreno++
    }
}

private const val DESET_MIB = 10L * 1024 * 1024

/** Držák vybraného `.p12` (docs/44 kap. 5): limit, chyba čtení, nulování. */
@OptIn(ExperimentalCoroutinesApi::class)
class SouborP12Test {
    @Test
    fun nacteAPoZahozeniVynuluje() = runTest {
        val s = SouborP12()
        val bajty = byteArrayOf(1, 2, 3)
        s.nacti({ "a.p12" }, { 3 }, { bajty })
        assertEquals("a.p12", s.nazev)
        assertContentEquals(byteArrayOf(1, 2, 3), s.bajty)
        s.zahod()
        assertNull(s.nazev)
        assertNull(s.bajty)
        assertTrue(bajty.all { it == 0.toByte() })
    }

    @Test
    fun velkySouborSeNecte() = runTest {
        val s = SouborP12()
        s.nacti({ "a.p12" }, { MAX_P12_B + 1L }, { error("nesmí se číst") })
        assertEquals(ChybaSouboru.PRILIS_VELKY, s.chyba)
        assertNull(s.bajty)
    }

    /** Poskytovatel velikost nezná (−1) nebo hlásí menší: rozhodne počítadlo a soubor se nečte celý. */
    @Test
    fun velkySouborSNeznamouNeboNepresnouVelikosti() = runTest {
        for (hlasena in listOf(-1L, 0L, 1L, MAX_P12_B.toLong())) {
            val zdroj = PocitanyZdroj(DESET_MIB)
            val s = SouborP12()
            s.nacti({ "a.p12" }, { hlasena }, { prectiNejvys(it) { zdroj } })
            assertEquals(ChybaSouboru.PRILIS_VELKY, s.chyba, "velikost $hlasena")
            assertNull(s.bajty)
            assertNull(s.nazev)
            assertEquals(MAX_P12_B + 1L, zdroj.precteno)
            assertEquals(1, zdroj.zavreno)
        }
    }

    @Test
    fun malySouborSNeznamouVelikostiSeNacteCely() = runTest {
        val zdroj = PocitanyZdroj(delka = 3000, blok = 7)
        val s = SouborP12()
        s.nacti({ "a.p12" }, { -1 }, { prectiNejvys(it) { zdroj } })
        assertNull(s.chyba)
        assertEquals("a.p12", s.nazev)
        assertContentEquals(ByteArray(3000) { it.toByte() }, s.bajty)
        assertEquals(1, zdroj.zavreno)
    }

    @Test
    fun hraniceLimitu() = runTest {
        assertEquals(0, prectiNejvys(MAX_P12_B) { PocitanyZdroj(0) }?.size)
        assertEquals(MAX_P12_B, prectiNejvys(MAX_P12_B) { PocitanyZdroj(MAX_P12_B.toLong()) }?.size)
        assertNull(prectiNejvys(MAX_P12_B) { PocitanyZdroj(MAX_P12_B + 1L) })
    }

    @Test
    fun chybaUprostredCteniZdrojZavre() = runTest {
        val zdroj = PocitanyZdroj(delka = 3000, blok = 1000, chybaPo = 1000)
        assertFailsWith<IOException> { prectiNejvys(MAX_P12_B) { zdroj } }
        assertEquals(1, zdroj.zavreno)
        val s = SouborP12()
        s.nacti({ "a.p12" }, { -1 }, { prectiNejvys(it) { PocitanyZdroj(3000, 1000, chybaPo = 1000) } })
        assertEquals(ChybaSouboru.NECITELNY, s.chyba)
    }

    /** Opuštěná obrazovka: čtení skončí po rozečteném bloku, zdroj se zavře a chyba se neukáže. */
    @Test
    fun zruseniUkonciCteniPoBloku() = runTest {
        val zdroj = PocitanyZdroj(DESET_MIB)
        val s = SouborP12()
        lateinit var cteni: Job
        val rusici = object : RawSource by zdroj {
            override fun readAtMostTo(sink: Buffer, byteCount: Long): Long =
                zdroj.readAtMostTo(sink, byteCount).also { cteni.cancel() }
        }
        cteni = launch { s.nacti({ "a.p12" }, { -1 }, { prectiNejvys(it) { rusici } }) }
        cteni.join()
        assertTrue(cteni.isCancelled)
        assertEquals(8192L, zdroj.precteno)
        assertEquals(1, zdroj.zavreno)
        assertNull(s.chyba)
        assertNull(s.bajty)
    }

    /** „Příliš velký“ u staršího výběru se neukáže u novějšího souboru. */
    @Test
    fun pomalyStarsiVelkyVyberNeohlasiChybuUNovejsiho() = runTest {
        val s = SouborP12()
        val pomaly = CompletableDeferred<ByteArray?>()
        launch { s.nacti({ "stary.p12" }, { -1 }, { pomaly.await() }) }
        runCurrent()
        s.nacti({ "novy.p12" }, { 1 }, { byteArrayOf(7) })
        pomaly.complete(null)
        runCurrent()
        assertNull(s.chyba)
        assertEquals("novy.p12", s.nazev)
    }

    @Test
    fun chybaCteniNespadneADalsiVyberJiSmaze() = runTest {
        val s = SouborP12()
        s.nacti({ "a.p12" }, { 3 }, { error("cloud bez signálu") })
        assertEquals(ChybaSouboru.NECITELNY, s.chyba)
        assertNull(s.nazev)
        s.nacti({ error("bez názvu") }, { error("bez velikosti") }, { byteArrayOf(1) })
        assertEquals(ChybaSouboru.NECITELNY, s.chyba)
        s.nacti({ "b.p12" }, { 1 }, { byteArrayOf(1) })
        assertNull(s.chyba)
        assertEquals("b.p12", s.nazev)
    }

    @Test
    fun pomalyStarsiVyberNeprepiseNovejsi() = runTest {
        val s = SouborP12()
        val pomaly = CompletableDeferred<ByteArray>()
        launch { s.nacti({ "stary.p12" }, { 1 }, { pomaly.await() }) }
        runCurrent()
        s.nacti({ "novy.p12" }, { 1 }, { byteArrayOf(7) })
        val stare = byteArrayOf(5)
        pomaly.complete(stare)
        runCurrent()
        assertEquals("novy.p12", s.nazev)
        assertContentEquals(byteArrayOf(7), s.bajty)
        assertContentEquals(byteArrayOf(0), stare)
    }
}
