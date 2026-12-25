package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.printing.CentralBluetooth
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.OpravneniBt
import cz.ok3nko.pokladna.printing.PlatformaBleIos
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.uctenka.ZdrojTextuUctenky
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * Sestavení tisku v iOS grafu: CoreBluetooth (vlastní centrál ani centrál Kable) se nepoužije, dokud obsluha nic
 * neudělá; jen BLE (docs/53 kap. 6.3, 6.4, 11.1).
 */
class ModulTiskuIosTest {
    private class Neotevreno : ZdrojJadra {
        override val stav: StateFlow<StavJadra> = MutableStateFlow(StavJadra.Neotevreno)
    }

    private var centralu = 0
    private var skeneru = 0
    private var opravneni = OpravneniBt.POVOLENO

    private val central = CentralBluetooth(opravneniSystemu = { opravneni }, tovarna = { centralu++ })

    private fun platforma() = PlatformaBleIos(central, skener = {
        skeneru++
        error("skener v testu nevzniká")
    })

    @Test
    fun sestaveniGrafuCoreBluetoothNepouzije() {
        val app = koinApplication {
            modules(
                module {
                    single<ZdrojJadra> { Neotevreno() }
                    single { ZdrojTextuUctenky(zkusebni = false) }
                },
                modulTiskuIos(central, platforma = { platforma() }),
            )
        }
        try {
            val tisk = app.koin.get<TiskPlatformy>()
            assertEquals(listOf(DruhPripojeni.BLE), tisk.transporty.map { it.druh }, "SPP na iOS není")
            assertEquals(0, centralu)
            assertEquals(0, skeneru)
        } finally {
            app.close()
        }
    }

    @Test
    fun hledaniPoAkciObsluhyVytvoriCentralASkener() {
        assertFailsWith<IllegalStateException> { platforma().inzeraty() }
        assertEquals(1, centralu)
        assertEquals(1, skeneru)
    }

    @Test
    fun bezOpravneniSeVlastniCentralNevytvari() {
        opravneni = OpravneniBt.NEURCENO
        assertFailsWith<IllegalStateException> { platforma().inzeraty() }
        assertEquals(0, centralu)
    }

    @Test
    fun adresaKteraNeniUuidJeNeplatnaBezBluetooth() = runTest {
        val p = ProfilTiskarny(druh = DruhPripojeni.BLE, adresa = "00:11:22:AA:BB:CC", nazev = "x")
        assertNull(platforma().periferie(p))
        assertEquals(0, centralu)
        assertEquals(0, skeneru)
    }
}
