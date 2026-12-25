@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.printing

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.writeToFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Profil tiskárny na iOS simulátoru (docs/53 kap. 6.2, 11.1). */
class UlozisteTiskarnyIosTest {
    private val adresar = NSTemporaryDirectory().trimEnd('/') + "/tiskarna-test-" + NSUUID().UUIDString
    private val fm = NSFileManager.defaultManager
    private val soubor = "$adresar/tiskarna.cfg"
    private val uloziste = UlozisteTiskarnyIos(adresar)

    private val profil = ProfilTiskarny(
        druh = DruhPripojeni.BLE,
        adresa = "1b0e8c4a-3d9f-4f6e-9b2a-7c1d2e3f4a5b",
        nazev = "PT-210",
        overeno = true,
    )

    @AfterTest
    fun uklid() {
        fm.removeItemAtPath(adresar, error = null)
    }

    private fun zapisText(text: String) {
        fm.createDirectoryAtPath(adresar, true, null, null)
        assertTrue(NSString.create(string = text).writeToFile(soubor, true, NSUTF8StringEncoding, null))
    }

    @Test
    fun zapisACteniATmpNezustane() = runTest {
        assertNull(uloziste.nacti(), "bez souboru")
        assertTrue(uloziste.uloz(profil))
        assertEquals(profil, uloziste.nacti())
        assertFalse(fm.fileExistsAtPath("$soubor.tmp"))
        assertTrue(uloziste.uprav { it.copy(paketB = 40) })
        assertEquals(40, uloziste.nacti()?.paketB)
        assertEquals(40, UlozisteTiskarnyIos(adresar).nacti()?.paketB, "nová instance čte totéž")
    }

    @Test
    fun profilJeVyloucenyZeZalohy() = runTest {
        assertTrue(uloziste.uloz(profil))
        assertTrue(jeVylouceny(soubor))
        assertTrue(uloziste.uloz(profil.copy(paketB = 40)), "přepis")
        assertTrue(jeVylouceny(soubor), "po přepisu přejmenováním")
    }

    private fun jeVylouceny(cesta: String): Boolean = memScoped {
        val hodnota = alloc<ObjCObjectVar<Any?>>()
        NSURL.fileURLWithPath(cesta).getResourceValue(hodnota.ptr, NSURLIsExcludedFromBackupKey, null)
        (hodnota.value as? NSNumber)?.boolValue == true
    }

    @Test
    fun poskozenyNeboPrilisVelkyObsahJeNull() = runTest {
        val velky = "x".repeat(FormatProfilu.MAX_BAJTU + 1)
        for (obsah in listOf("", "nesmysl", "verze=2\n", "verze=1\nverze=1\n", velky)) {
            zapisText(obsah)
            assertNull(uloziste.nacti(), "délka ${obsah.length}")
        }
        fm.removeItemAtPath(soubor, error = null)
        assertTrue(fm.createDirectoryAtPath(soubor, true, null, null))
        assertNull(uloziste.nacti(), "adresář místo souboru")
    }

    @Test
    fun neplatnyProfilSeNeulozi() = runTest {
        assertTrue(uloziste.uloz(profil))
        assertFalse(uloziste.uloz(profil.copy(sirkaBodu = 7)))
        assertEquals(profil, uloziste.nacti(), "platný zůstal")
    }

    @Test
    fun uprava_bezProfiluNicNedela() = runTest {
        assertTrue(uloziste.uprav { it.copy(paketB = 40) })
        assertNull(uloziste.nacti())
    }

    @Test
    fun zapomenutiSmazeProfil() = runTest {
        assertTrue(uloziste.uloz(profil))
        uloziste.zapomen()
        assertNull(uloziste.nacti())
        assertFalse(fm.fileExistsAtPath(soubor))
        uloziste.zapomen() // bez souboru nehází
    }
}
