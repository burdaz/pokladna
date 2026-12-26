package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSProcessInfo
import platform.Foundation.lowPowerModeEnabled
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidFinishLaunchingNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `StavPoprediIos` a `StavPozadiIos` (docs/52 kap. 4.3, 4.9; O9, Q8 A). */
@OptIn(ExperimentalCoroutinesApi::class)
class StavAplikaceIosTest {
    @Test
    fun vychoziStavJeMimoPopredi() {
        val zdroj = FakeZdrojAplikace()
        val s = StavPoprediIos(zdroj)
        assertEquals(Popredi(viditelne = false, odemceno = false), s.stav.value)
        assertEquals(1, zdroj.pocet)
    }

    /** O8 (docs/52 kap. 4.3): popředí mění jen `didBecomeActive` a `didEnterBackground`, ne `willResignActive`. */
    @Test
    fun viditelnostMeniJenDveUdalosti() {
        val zdroj = FakeZdrojAplikace()
        val s = StavPoprediIos(zdroj)
        zdroj.aktivace(chranenaData = true)
        assertEquals(Popredi(true, true), s.stav.value)
        zdroj.deaktivace()
        assertEquals(Popredi(true, true), s.stav.value, "Ovládací centrum, hovor: aplikace zůstává v popředí")
        zdroj.naPozadi()
        assertEquals(Popredi(false, false), s.stav.value)
        zdroj.aktivace(chranenaData = false)
        assertEquals(Popredi(true, false), s.stav.value, "zamčeno: odemčeno = protectedDataAvailable")
        zdroj.naPozadi()
        assertEquals(Popredi(false, false), s.stav.value)
        // zpřístupnění dat viditelnost nemění
        zdroj.chranenaData()
        assertEquals(Popredi(false, false), s.stav.value)
    }

    /** O9: úloha spuštěná na pozadí (bez `didBecomeActive`) se nesmí vyhodnotit jako první popředí. */
    @Test
    fun spusteniNaPozadiNevolaPrvniPopredi() = runTest {
        val zdroj = FakeZdrojAplikace()
        val s = StavPoprediIos(zdroj)
        val prvni = mutableListOf<Long>()
        val navraty = mutableListOf<Boolean>()
        val planovac = PlanovacPopredi(
            scope = backgroundScope,
            stavPopredi = s.stav,
            monoMs = { testScheduler.currentTime },
            spust = { _, _ -> },
            cekajici = { false },
            prvniPopredi = { prvni += testScheduler.currentTime },
            poNavratu = { navraty += it },
            prostredi = setOf(PG),
            pozadi = ZaznamPozadi(),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        planovac.start()
        runCurrent()
        assertTrue(prvni.isEmpty(), "proces na pozadí není popředí")
        assertFalse(planovac.aktivni)
        // teprve uživatel aplikaci otevře
        zdroj.aktivace()
        runCurrent()
        assertEquals(1, prvni.size)
        assertTrue(navraty.isEmpty())
        zdroj.naPozadi()
        runCurrent()
        zdroj.aktivace()
        runCurrent()
        assertEquals(1, prvni.size)
        assertEquals(listOf(true), navraty)
    }

    private class FakeOmezeni(var omezeno: Boolean) : ZdrojOmezeniPozadi {
        var zmena: () -> Unit = {}
        var odhlaseno = false

        override fun omezeno(): Boolean = omezeno

        override fun pozoruj(zmena: () -> Unit): () -> Unit {
            this.zmena = zmena
            return { odhlaseno = true }
        }
    }

    @Test
    fun stavPozadiSledujeZmenyNastaveni() {
        val z = FakeOmezeni(omezeno = false)
        val s = StavPozadiIos(z)
        assertEquals(StavPozadi.DOSTUPNE, s.stav.value)
        z.omezeno = true // vypnutá „Aktualizace na pozadí“ nebo úsporný režim
        z.zmena()
        assertEquals(StavPozadi.OMEZENE, s.stav.value)
        z.omezeno = false
        z.zmena()
        assertEquals(StavPozadi.DOSTUPNE, s.stav.value)
    }

    @Test
    fun stavPozadiZacinaPodleAktualnihoNastaveni() {
        assertEquals(StavPozadi.OMEZENE, StavPozadiIos(FakeOmezeni(true)).stav.value)
    }

    @Test
    fun androidMaPozadiVzdyDostupne() {
        assertEquals(StavPozadi.DOSTUPNE, StavPozadiVzdyDostupne.stav.value)
        assertFalse(NezhasinaniNedostupne.dostupne)
    }

    /** Regrese: bez `UIApplication` (zpráva na nil = 0 = Restricted) se obnova na pozadí nesmí brát jako omezená. */
    @Test
    fun uikitOmezeniBezUIApplicationNeniFalesneOmezene() {
        assertNull(UIKitOmezeniPozadi.stavObnovy())
        assertEquals(NSProcessInfo.processInfo.lowPowerModeEnabled, UIKitOmezeniPozadi.omezeno())
        val popis = UIKitOmezeniPozadi.popisProDiagnostiku()
        assertTrue("neznámý" in popis, popis)
        assertTrue("lowPowerModeEnabled=" in popis, popis)
    }

    @Test
    fun uikitPozorujeSpusteniAAktivaciAOdhlasiSe() {
        var pocet = 0
        val odhlas = UIKitOmezeniPozadi.pozoruj { pocet++ }
        val centrum = NSNotificationCenter.defaultCenter
        try {
            // z hlavního vlákna na hlavní frontu se blok provede hned
            centrum.postNotificationName(UIApplicationDidFinishLaunchingNotification, `object` = null)
            assertEquals(1, pocet, "didFinishLaunching")
            centrum.postNotificationName(UIApplicationDidBecomeActiveNotification, `object` = null)
            assertEquals(2, pocet, "didBecomeActive")
        } finally {
            odhlas()
        }
        centrum.postNotificationName(UIApplicationDidFinishLaunchingNotification, `object` = null)
        centrum.postNotificationName(UIApplicationDidBecomeActiveNotification, `object` = null)
        assertEquals(2, pocet, "po odhlášení se už nevolá")
    }
}
