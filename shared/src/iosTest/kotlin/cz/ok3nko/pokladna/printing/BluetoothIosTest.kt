package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateResetting
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnknown
import platform.CoreBluetooth.CBManagerStateUnsupported
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Stav a podmínky Bluetooth na iOS přes podstrčené oprávnění a centrál (CoreBluetooth se v testu nepoužije,
 * docs/53 kap. 6.3, 11.1).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BluetoothIosTest {
    private class Zkouska(var opravneni: OpravneniBt = OpravneniBt.POVOLENO) {
        var vytvoreno = 0
        var hlas: (StavRadia) -> Unit = {}
        val central = CentralBluetooth(opravneniSystemu = { opravneni }, tovarna = { onStav ->
            vytvoreno++
            hlas = onStav
            Any()
        })
    }

    @Test
    fun mapovaniStavuProUi() {
        for (radio in StavRadia.entries + null) {
            assertEquals(StavBluetoothUi.CHYBI_OPRAVNENI, stavUi(OpravneniBt.NEURCENO, radio))
            assertEquals(StavBluetoothUi.CHYBI_OPRAVNENI, stavUi(OpravneniBt.ZAKAZANO, radio))
            assertEquals(StavBluetoothUi.OMEZENY, stavUi(OpravneniBt.OMEZENO, radio))
        }
        val povoleno = mapOf(
            StavRadia.VYPNUTO to StavBluetoothUi.VYPNUTY,
            StavRadia.NEPODPOROVANO to StavBluetoothUi.NEDOSTUPNY,
            // zastaralé `unauthorized` po povolení: rozhoduje `authorization`
            StavRadia.NEPOVOLENO to StavBluetoothUi.ZAPNUTY,
            StavRadia.ZAPNUTO to StavBluetoothUi.ZAPNUTY,
            StavRadia.NEZNAMY to StavBluetoothUi.ZAPNUTY,
        )
        povoleno.forEach { (radio, ui) -> assertEquals(ui, stavUi(OpravneniBt.POVOLENO, radio), "$radio") }
        assertEquals(StavBluetoothUi.ZAPNUTY, stavUi(OpravneniBt.POVOLENO, null))
    }

    @Test
    fun mapovaniStavuRadia() {
        assertEquals(StavRadia.ZAPNUTO, stavRadia(CBManagerStatePoweredOn))
        assertEquals(StavRadia.VYPNUTO, stavRadia(CBManagerStatePoweredOff))
        assertEquals(StavRadia.NEPODPOROVANO, stavRadia(CBManagerStateUnsupported))
        assertEquals(StavRadia.NEPOVOLENO, stavRadia(CBManagerStateUnauthorized))
        assertEquals(StavRadia.NEZNAMY, stavRadia(CBManagerStateUnknown))
        assertEquals(StavRadia.NEZNAMY, stavRadia(CBManagerStateResetting))
    }

    @Test
    fun konstrukceAStavCentralNevytvori() {
        for (opravneni in OpravneniBt.entries) {
            val z = Zkouska(opravneni)
            val platforma = BluetoothIos(z.central) { true }
            StavBluetoothIos(z.central)
            val stav = BluetoothStav(platforma)
            stav.obnov()
            assertEquals(0, z.vytvoreno, "$opravneni")
        }
    }

    @Test
    fun podminkyBezOpravneniAOmezeniCentralNevytvori() = runTest {
        val cile = mapOf(
            OpravneniBt.NEURCENO to ChybaTisku.CHYBI_OPRAVNENI,
            OpravneniBt.ZAKAZANO to ChybaTisku.CHYBI_OPRAVNENI,
            OpravneniBt.OMEZENO to ChybaTisku.BT_OMEZENY,
        )
        cile.forEach { (opravneni, chyba) ->
            val z = Zkouska(opravneni)
            assertEquals(chyba, StavBluetoothIos(z.central).over(DruhPripojeni.BLE))
            assertEquals(0, z.vytvoreno)
        }
    }

    @Test
    fun podminkyCekajiNaPrvniStavRadia() = runTest {
        val cile = mapOf(
            StavRadia.VYPNUTO to ChybaTisku.BT_VYPNUTY,
            StavRadia.NEPODPOROVANO to ChybaTisku.BT_NEPODPOROVAN,
            StavRadia.ZAPNUTO to null,
        )
        cile.forEach { (radio, chyba) ->
            val z = Zkouska()
            val over = async { StavBluetoothIos(z.central).over(DruhPripojeni.BLE) }
            runCurrent()
            assertEquals(1, z.vytvoreno)
            z.hlas(StavRadia.NEZNAMY) // neustálený stav se přeskočí
            z.hlas(StavRadia.NEPOVOLENO) // zastaralý po povolení: taky
            runCurrent()
            assertFalse(over.isCompleted)
            z.hlas(radio)
            assertEquals(chyba, over.await(), "$radio")
        }
    }

    @Test
    fun podminkyBezStavuPokracujiPoDvouSekundach() = runTest {
        val z = Zkouska()
        val over = async { StavBluetoothIos(z.central).over(DruhPripojeni.BLE) }
        advanceTimeBy(1_999)
        assertFalse(over.isCompleted)
        advanceTimeBy(2)
        runCurrent()
        assertTrue(over.isCompleted)
        assertNull(over.await())
    }

    @Test
    fun centralVznikneJenJednouAZmenaStavuSeOhlasi() {
        val z = Zkouska()
        var hlaseno = 0
        val posluchac: () -> Unit = { hlaseno++ }
        z.central.pridej(posluchac)
        z.central.zajisti()
        z.central.zajisti()
        assertEquals(1, z.vytvoreno)
        z.hlas(StavRadia.VYPNUTO)
        assertEquals(StavRadia.VYPNUTO, z.central.posledni())
        assertEquals(1, hlaseno)
        z.central.odeber(posluchac)
        z.hlas(StavRadia.ZAPNUTO)
        assertEquals(1, hlaseno)
    }

    @Test
    fun vyjimkaPosluchaceNeprobublaZDelegata() {
        val z = Zkouska()
        z.central.pridej { error("chyba posluchače") }
        z.central.zajisti()
        z.hlas(StavRadia.ZAPNUTO)
        assertEquals(StavRadia.ZAPNUTO, z.central.posledni())
    }

    @Test
    fun zadostSNeurcenymOpravnenimVytvoriCentralAVyridiSeAzPoOdpovedi() {
        val z = Zkouska(OpravneniBt.NEURCENO)
        val platforma = BluetoothIos(z.central) { true }
        var vyrizeno = 0
        platforma.poZadosti = { vyrizeno++ }
        platforma.zadejOpravneni()
        assertEquals(1, z.vytvoreno)
        assertFalse(platforma.vyridZadost(), "uživatel ještě neodpověděl")
        assertEquals(0, vyrizeno)
        z.opravneni = OpravneniBt.POVOLENO
        assertTrue(platforma.vyridZadost())
        assertEquals(1, vyrizeno)
        assertFalse(platforma.vyridZadost(), "vyřídí se jednou")
    }

    @Test
    fun zamitnuteOpravneniDotazNeukazeANabidneNastaveni() {
        val z = Zkouska(OpravneniBt.ZAKAZANO)
        val platforma = BluetoothIos(z.central) { true }
        val stav = BluetoothStav(platforma)
        platforma.poZadosti = stav::poZadosti
        stav.povolit()
        assertEquals(0, z.vytvoreno)
        assertTrue(stav.odmitnuto)
    }

    @Test
    fun zapnoutAParovaniZAplikaceNejde() {
        var otevreno = 0
        val platforma = BluetoothIos(Zkouska().central) {
            otevreno++
            true
        }
        assertTrue(platforma.ios)
        assertFalse(platforma.zapni())
        assertFalse(platforma.otevriParovani())
        assertTrue(platforma.otevriNastaveniAplikace())
        assertEquals(1, otevreno)
    }

    @Test
    fun zamekTiskuPustiJenJednuUlohu() = runTest {
        val zamek = ZamekTiskuIos()
        val pusti = CompletableDeferred<Unit>()
        val prvni = async {
            zamek.pod {
                pusti.await()
                1
            }
        }
        runCurrent()
        assertNull(zamek.pod { 2 }, "druhá úloha nedostane zámek")
        pusti.complete(Unit)
        assertEquals(1, prvni.await())
        assertEquals(3, zamek.pod { 3 }, "po uvolnění jde znovu")

        val zrusena = launch { zamek.pod { awaitCancellation() } }
        runCurrent()
        zrusena.cancel()
        runCurrent()
        assertEquals(4, zamek.pod { 4 }, "zrušení zámek uvolní")
    }

    @Test
    fun vsechnyKombinaceOpravneniAStavuRadiaPredTiskem() = runTest {
        for (opravneni in OpravneniBt.entries) {
            for (radio in StavRadia.entries + null) {
                val z = Zkouska(opravneni)
                // centrál už existuje a stav ohlásil (null = neohlásil nic)
                z.central.zajisti()
                radio?.let { z.hlas(it) }
                val cil = when (opravneni) {
                    OpravneniBt.NEURCENO, OpravneniBt.ZAKAZANO -> ChybaTisku.CHYBI_OPRAVNENI

                    OpravneniBt.OMEZENO -> ChybaTisku.BT_OMEZENY

                    OpravneniBt.POVOLENO -> when (radio) {
                        StavRadia.VYPNUTO -> ChybaTisku.BT_VYPNUTY

                        StavRadia.NEPODPOROVANO -> ChybaTisku.BT_NEPODPOROVAN

                        // `unauthorized` je při povoleném přístupu zastaralý: čeká se na další stav
                        StavRadia.NEPOVOLENO, StavRadia.ZAPNUTO, StavRadia.NEZNAMY, null -> null
                    }
                }
                val pred = testScheduler.currentTime
                assertEquals(cil, StavBluetoothIos(z.central).over(DruhPripojeni.BLE), "$opravneni $radio")
                val neustalene = radio == null || radio == StavRadia.NEZNAMY || radio == StavRadia.NEPOVOLENO
                val ceka = opravneni == OpravneniBt.POVOLENO && neustalene
                assertEquals(if (ceka) 2_000L else 0L, testScheduler.currentTime - pred, "$opravneni $radio")
            }
        }
    }

    @Test
    fun podminkyBerouPosledniStavIOdebraneOpravneni() = runTest {
        val z = Zkouska()
        z.central.zajisti()
        z.hlas(StavRadia.VYPNUTO)
        val podminky = StavBluetoothIos(z.central)
        assertEquals(ChybaTisku.BT_VYPNUTY, podminky.over(DruhPripojeni.BLE))
        z.hlas(StavRadia.ZAPNUTO)
        assertNull(podminky.over(DruhPripojeni.BLE))
        z.opravneni = OpravneniBt.ZAKAZANO
        assertEquals(ChybaTisku.CHYBI_OPRAVNENI, podminky.over(DruhPripojeni.BLE))
        assertEquals(1, z.vytvoreno)
    }

    @Test
    fun odpovedNaDialogSeProjeviNaObrazovce() {
        val cile = mapOf(
            OpravneniBt.POVOLENO to (StavBluetoothUi.ZAPNUTY to false),
            OpravneniBt.ZAKAZANO to (StavBluetoothUi.CHYBI_OPRAVNENI to true),
            OpravneniBt.OMEZENO to (StavBluetoothUi.OMEZENY to false),
        )
        cile.forEach { (odpoved, cil) ->
            val z = Zkouska(OpravneniBt.NEURCENO)
            val platforma = BluetoothIos(z.central) { true }
            val stav = BluetoothStav(platforma)
            platforma.poZadosti = stav::poZadosti
            stav.povolit()
            assertFalse(stav.odmitnuto, "dialog je ještě otevřený")
            z.opravneni = odpoved
            assertTrue(platforma.vyridZadost())
            assertEquals(cil.first, stav.stav, "$odpoved")
            assertEquals(cil.second, stav.odmitnuto, "$odpoved")
        }
    }

    @Test
    fun sUdelenymOpravnenimZadostCentralNevytvoriAHnedSeVyridi() {
        val z = Zkouska(OpravneniBt.POVOLENO)
        val platforma = BluetoothIos(z.central) { true }
        var vyrizeno = 0
        platforma.poZadosti = { vyrizeno++ }
        assertFalse(platforma.vyridZadost(), "bez žádosti není co vyřídit")
        platforma.zadejOpravneni()
        assertEquals(1, vyrizeno)
        assertEquals(0, z.vytvoreno)
    }
}
