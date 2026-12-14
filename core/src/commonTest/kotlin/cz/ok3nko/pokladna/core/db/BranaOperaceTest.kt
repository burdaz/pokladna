package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.ZdraviDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** Počítadlo operací [BranaDb] (docs/22 kap. 15, docs/25 kap. 10): `zavri()` počká na rozběhnuté operace. */
@OptIn(ExperimentalAtomicApi::class)
class BranaOperaceTest {

    /** Operace drží počítadlo; zavření počká, nové operace po zavření selžou, počítadlo se vrátí na 0. */
    @Test
    fun zavriPockaNaRozbehnutouOperaci() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        val op = async(Dispatchers.Default) {
            c.brana.operace {
                uvnitr.store(true)
                @Suppress("ControlFlowWithEmptyBody")
                while (!pust.load()) {
                    // aktivní čekání (bez blokujícího API v commonTest)
                }
                42
            }
        }
        cekejNa { uvnitr.load() }
        assertEquals(1, c.brana.operaci)
        val z = async(Dispatchers.Default) { c.zavri() }
        assertNull(realneNeboNull(300.milliseconds) { z.await() }, "zavri nečekalo na operaci")
        assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value)
        assertFailsWith<DbZavrenaException> { c.brana.operace { } }
        assertEquals(1, c.brana.operaci, "odmítnutá operace počítadlo nezvýší natrvalo")
        pust.store(true)
        assertEquals(42, realne { op.await() })
        realne { z.await() }
        assertEquals(0, c.brana.operaci)
    }

    /** `zapis {}` je operace: po zavření selže a počítadlo nezůstane zvýšené. */
    @Test
    fun zapisJeOperace() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        assertEquals(1L, c.zapis.zapis { 1L })
        assertEquals(0, c.brana.operaci)
        c.zavri()
        assertFailsWith<DbZavrenaException> { c.zapis.zapis { 1L } }
        assertEquals(0, c.brana.operaci)
    }

    /** Limit čekání: operace, která nedoběhne, zavření nezablokuje natrvalo. */
    @Test
    fun limitCekani() = runTest {
        val adresar = platforma.novyAdresar()
        try {
            val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 5 }))
            brana.vstup()
            brana.zavri()
            assertFalse(brana.pockejNaOperace(100.milliseconds))
            brana.vystup()
            assertTrue(brana.pockejNaOperace(100.milliseconds))
        } finally {
            platforma.smaz(adresar)
        }
    }

    /** `hlasPoskozeni` se počítá po celou dobu (i zápis příznaku) a funguje i u zavřené instance. */
    @Test
    fun hlasPoskozeniSePocita() = vAdresari { adresar ->
        val s = parametry().soubor
        var behem = -1
        val u = object : UpravySouboruDb by platforma.uloziste(adresar).upravy {
            override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) {
                behem = brana!!.operaci
                platforma.uloziste(adresar).upravy.zapisNovy(n, obsah)
            }

            var brana: BranaDb? = null
        }
        val brana = BranaDb(Odkladani(u, s, { 5 }))
        u.brana = brana
        var zavreni = 0
        brana.spust { zavreni++ }
        brana.zavri()
        brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
        assertEquals(1, behem, "zápis příznaku mimo počítadlo")
        assertEquals(0, brana.operaci)
        assertEquals(0, zavreni, "zavřená instance se znovu nezavírá")
        assertTrue(platforma.existuje(cesta(adresar, s.priznak.nazev)))
    }
}
