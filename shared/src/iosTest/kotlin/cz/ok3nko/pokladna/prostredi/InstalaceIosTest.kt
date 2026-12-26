@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.prostredi

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Zjištění instalace (docs/54 kap. 4.1–4.3) na simulátoru: skutečný adaptér, pořadí a profil nad dočasnou složkou. */
class InstalaceIosTest {

    private val soubory = NSFileManager.defaultManager
    private val koren = NSTemporaryDirectory() + "instalace-" + NSUUID().UUIDString
    private val profil = "$koren/embedded.mobileprovision"

    @BeforeTest
    fun setUp() {
        assertTrue(soubory.createDirectoryAtPath(koren, true, null, null))
    }

    @AfterTest
    fun tearDown() {
        soubory.removeItemAtPath(koren, null)
    }

    @Test
    fun adapterNaSimulatoruHlasiSimulator() {
        val instalace = vstupyPojistky().instalace
        assertEquals(InstalaceIos.SIMULATOR, instalace)
        assertNotEquals(InstalaceIos.NEPOUZIVA_SE, instalace)
    }

    @Test
    fun vydanaBinarkaSeZjistenouInstalaciNaSimulatoruJeZablokovana() {
        val vstupy = VstupyPojistky(false, ID_PRODUKCE, null, DruhProcesu.HLAVNI, vstupyPojistky().instalace)
        val stav = OvereneProstredi.vyhodnot(vstupy)
        assertEquals(StavStartu.Zablokovano(DuvodBlokace.PRODUKCE_NA_SIMULATORU, TYP_RELEASE), stav)
    }

    @Test
    fun poradiSimulatorMacProfil() {
        val obchod = { InstalaceIos.OBCHOD }
        assertEquals(InstalaceIos.SIMULATOR, urciInstalaci({ true }, { true }, obchod))
        // Mac bez profilu nesmí vypadat jako instalace z obchodu
        assertEquals(InstalaceIos.MAC, urciInstalaci({ false }, { true }, obchod))
        assertEquals(InstalaceIos.OBCHOD, urciInstalaci({ false }, { false }, obchod))
        assertEquals(InstalaceIos.VYVOJOVA, urciInstalaci({ false }, { false }, { InstalaceIos.VYVOJOVA }))
    }

    @Test
    fun vyjimkaPriZjistovaniJeNezjisteno() {
        val obchod = { InstalaceIos.OBCHOD }
        assertEquals(InstalaceIos.NEZJISTENO, urciInstalaci({ error("simulator") }, { false }, obchod))
        assertEquals(InstalaceIos.NEZJISTENO, urciInstalaci({ false }, { error("mac") }, obchod))
        assertEquals(InstalaceIos.NEZJISTENO, urciInstalaci({ false }, { false }, { error("profil") }))
    }

    @Test
    fun bezProfiluJeObchod() {
        assertEquals(InstalaceIos.OBCHOD, instalaceZProfilu(koren))
    }

    @Test
    fun profilJakoSouborJeVyvojova() {
        assertTrue(soubory.createFileAtPath(profil, null, null))
        assertEquals(InstalaceIos.VYVOJOVA, instalaceZProfilu(koren))
    }

    @Test
    fun visiciOdkazJeVyvojova() {
        assertTrue(soubory.createSymbolicLinkAtPath(profil, "$koren/neexistuje", null))
        assertEquals(InstalaceIos.VYVOJOVA, instalaceZProfilu(koren))
    }

    @Test
    fun nezjistenaCestaBaliku() {
        assertEquals(InstalaceIos.NEZJISTENO, instalaceZProfilu(null))
        assertEquals(InstalaceIos.NEZJISTENO, instalaceZProfilu(""))
        assertEquals(InstalaceIos.NEZJISTENO, instalaceZProfilu("$koren/neexistuje"))
    }

    @Test
    fun cestaPresSouborJeNezjisteno() {
        val soubor = "$koren/soubor"
        assertTrue(soubory.createFileAtPath(soubor, null, null))
        assertEquals(InstalaceIos.NEZJISTENO, instalaceZProfilu(soubor))
    }
}
