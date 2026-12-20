@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** docs/45 kap. 3.5: řádný konec zkoušky – přehled prodejů a ukončení, které nesmí uváznout na databázi. */
@OptIn(ExperimentalCoroutinesApi::class)
class KonecZkouskyTest {
    private val konec = KonecZkousky()
    private val jadro = FakeJadro()

    private fun vm(zdroj: ZdrojJadra = FakeZdroj(jadro), zavri: suspend () -> Unit = {}) =
        KonecZkouskyViewModel(konec, zdroj, zavri)

    // --- přehled ---

    @Test
    fun prehledSecteProdejeIStorna() = testVm {
        jadro.uzaverky.dnes = UzaverkaVysledek.Ok(
            TestovaciTovarny.souhrnTrzeb(
                pocetProdeju = 5,
                pocetStoren = 2,
                prodejHotove = Halere(50_000),
                prodejQr = Halere(20_050),
                stornoHotove = Halere(-10_000),
                stornoPrevod = Halere(-50),
                // vratka bez vazby už je ve stornech, nesmí se odečíst podruhé
                vratkyBezVazby = Halere(-10_000),
                casOd = 100,
                casDo = 200,
            ),
        )
        val v = vm()
        konec.pozadej()
        val p = assertIs<PrehledZkousky.Znamy>(v.prehled.value)
        assertEquals(listOf<Any?>(7, 60_000L, 100L, 200L), listOf(p.pocet, p.celkem, p.prvni, p.posledni))
    }

    @Test
    fun prehledSeCteZnovuPriKazdemZobrazeni() = testVm {
        val v = vm()
        konec.pozadej()
        assertEquals(0, assertIs<PrehledZkousky.Znamy>(v.prehled.value).pocet)
        v.zpet()
        assertFalse(konec.dialog.value)
        assertFalse(konec.ukonceno.value)

        jadro.uzaverky.dnes = UzaverkaVysledek.Ok(TestovaciTovarny.souhrnTrzeb(pocetProdeju = 1))
        konec.pozadej()
        assertEquals(1, assertIs<PrehledZkousky.Znamy>(v.prehled.value).pocet)
    }

    /** Nepřečtený přehled nesmí tvrdit „žádné prodeje“ (skryl by uložení seznamu) ani bránit konci. */
    @Test
    fun neprectenyPrehledJeNeznamyAKonecJdePotvrdit() = testVm {
        jadro.uzaverky.dnes = UzaverkaVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        for (zdroj in listOf(FakeZdroj(jadro), FakeZdroj(StavJadra.Otevira))) {
            val k = KonecZkousky()
            val v = KonecZkouskyViewModel(k, zdroj) {}
            k.pozadej()
            assertSame(PrehledZkousky.Neznamy, v.prehled.value)
            v.ukoncit()
            assertTrue(k.ukonceno.value)
        }
    }

    // --- ukončení ---

    @Test
    fun zkouskaSkonciAzPoZavreniEvidence() = testVm {
        val brana = CompletableDeferred<Unit>()
        val v = vm { brana.await() }
        v.ukoncit()
        runCurrent()
        assertFalse(konec.ukonceno.value)
        brana.complete(Unit)
        runCurrent()
        assertTrue(konec.ukonceno.value)
    }

    @Test
    fun dvojiUkonceniZavreEvidenciJednou() = testVm {
        var zavreni = 0
        val brana = CompletableDeferred<Unit>()
        val v = vm {
            zavreni++
            brana.await()
        }
        repeat(2) { v.ukoncit() }
        brana.complete(Unit)
        runCurrent()
        v.ukoncit()
        assertEquals(1, zavreni)
    }

    @Test
    fun chybaZavreniKonciZkouskuStejne() = testVm {
        vm { error("disk") }.ukoncit()
        assertTrue(konec.ukonceno.value)
    }

    @Test
    fun visiciZavreniKonciZkouskuPoLimitu() = testVm {
        vm { awaitCancellation() }.ukoncit()
        advanceTimeBy((KonecZkouskyViewModel.LIMIT_ZAVRENI_MS - 1).milliseconds)
        assertFalse(konec.ukonceno.value)
        advanceTimeBy(2.milliseconds)
        assertTrue(konec.ukonceno.value)
    }

    /**
     * `PokladnaCore.zavri` běží celé v `NonCancellable` (čeká na frontu, operace brány a `quick_check`), zrušení po
     * limitu ho tedy nepřeruší. Konec zkoušky na něj přesto nesmí čekat.
     */
    @Test
    fun nezrusitelneZavreniKonciZkouskuPoLimitu() = testVm {
        val brana = CompletableDeferred<Unit>()
        vm { withContext(NonCancellable) { brana.await() } }.ukoncit()
        advanceTimeBy((KonecZkouskyViewModel.LIMIT_ZAVRENI_MS + 1).milliseconds)
        val ukonceno = konec.ukonceno.value
        brana.complete(Unit) // jinak by test visel místo selhání
        assertTrue(ukonceno, "po limitu se dál čeká na zavření databáze")
    }
}
