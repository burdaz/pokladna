@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.loggerConfigInit
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFilePosixPermissions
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

private const val PRAVA_JEN_CTENI = 0b101_000_000
private const val PRAVA_VSE = 0b111_000_000

/** Profil tiskárny na iOS simulátoru (docs/53 kap. 6.2, 11.1). */
class UlozisteTiskarnyIosTest {
    private class Zaznam : LogWriter() {
        val zpravy = mutableListOf<String>()

        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zpravy += "$tag $message ${throwable?.message.orEmpty()}"
        }
    }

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

    private fun zapisBajty(bajty: ByteArray) {
        bajty.usePinned { pin ->
            val data = NSData.create(bytes = pin.addressOf(0), length = bajty.size.toULong())
            assertTrue(data.writeToFile(soubor, true))
        }
    }

    private fun prava(mod: Int) {
        val atributy = mapOf<Any?, Any?>(NSFilePosixPermissions to NSNumber(int = mod))
        assertTrue(fm.setAttributes(atributy, ofItemAtPath = adresar, error = null))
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

    /** Ostrý a zkušební graf mají každý svou instanci nad jedním souborem: souběžná změna se nesmí ztratit. */
    @Test
    fun soubezneZmenyZDvouInstanciSeNeztrati() = runTest {
        assertTrue(uloziste.uloz(profil.copy(paketB = 20)))
        val instance = listOf(uloziste, UlozisteTiskarnyIos(adresar))
        withContext(Dispatchers.Default) {
            repeat(100) { i ->
                launch { assertTrue(instance[i % 2].uprav { it.copy(paketB = it.paketB + 1) }) }
            }
        }
        assertEquals(120, uloziste.nacti()?.paketB)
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
    fun poskozenyObsahJeNull() = runTest {
        val platny = FormatProfilu.zakoduj(profil).decodeToString()
        val useknuty = platny.substringBefore("overeno=")
        for (obsah in listOf("", "nesmysl", "verze=2\n", "verze=1\nverze=1\n", useknuty)) {
            zapisText(obsah)
            assertNull(uloziste.nacti(), "délka ${obsah.length}")
        }
        zapisBajty(platny.encodeToByteArray() + byteArrayOf(0xC3.toByte(), 0x28))
        assertNull(uloziste.nacti(), "neplatné UTF-8")
        fm.removeItemAtPath(soubor, error = null)
        assertTrue(fm.createDirectoryAtPath(soubor, true, null, null))
        assertNull(uloziste.nacti(), "adresář místo souboru")
    }

    @Test
    fun hraniceVelikostiPlatiIProJinakPlatnyProfil() = runTest {
        // neznámý klíč se ignoruje, takže o výsledku rozhoduje jen velikost
        val zaklad = FormatProfilu.zakoduj(profil).decodeToString() + "x="
        val naHranici = zaklad + "y".repeat(FormatProfilu.MAX_BAJTU - zaklad.encodeToByteArray().size)
        zapisText(naHranici)
        assertEquals(profil, uloziste.nacti())
        zapisText(naHranici + "y")
        assertNull(uloziste.nacti())
    }

    @Test
    fun odkazMistoSouboruSeNecte() = runTest {
        assertTrue(uloziste.uloz(profil))
        val cil = "$adresar/jinam"
        assertTrue(fm.moveItemAtPath(soubor, toPath = cil, error = null))
        assertTrue(fm.createSymbolicLinkAtPath(soubor, withDestinationPath = cil, error = null))
        assertNull(uloziste.nacti())
    }

    @Test
    fun neplatnyProfilSeNeulozi() = runTest {
        assertTrue(uloziste.uloz(profil))
        assertFalse(uloziste.uloz(profil.copy(sirkaBodu = 7)))
        assertEquals(profil, uloziste.nacti(), "platný zůstal")
    }

    @Test
    fun adresarNejdeVytvoritZapisSelze() = runTest {
        zapisText("x")
        val pod = UlozisteTiskarnyIos("$soubor/pod")
        assertFalse(pod.uloz(profil))
        assertNull(pod.nacti())
    }

    @Test
    fun selhaniPrejmenovaniUklidiTmp() = runTest {
        assertTrue(fm.createDirectoryAtPath("$soubor/neprazdny", true, null, null))
        assertFalse(uloziste.uloz(profil))
        assertFalse(fm.fileExistsAtPath("$soubor.tmp"))
    }

    @Test
    fun zapisDoAdresareJenProCteniSelzeAPuvodniProfilZustane() = runTest {
        val zaznam = Zaznam()
        val log = Logger(loggerConfigInit(zaznam, minSeverity = Severity.Verbose), "test")
        val sLogem = UlozisteTiskarnyIos(adresar, log)
        assertTrue(sLogem.uloz(profil))
        prava(PRAVA_JEN_CTENI)
        try {
            assertFalse(sLogem.uloz(profil.copy(paketB = 40)))
            assertFalse(sLogem.uprav { it.copy(paketB = 40) }, "úprava hlásí neúspěch")
            sLogem.zapomen() // nesmazaný soubor nehází
            assertEquals(profil, sLogem.nacti())
        } finally {
            prava(PRAVA_VSE)
        }
        assertTrue(zaznam.zpravy.any { "nezapsal" in it } && zaznam.zpravy.any { "nesmazal" in it })
        assertFalse(zaznam.zpravy.any { profil.adresa in it || profil.nazev in it }, "${zaznam.zpravy}")
    }

    @Test
    fun uprava_bezProfiluNicNedela() = runTest {
        assertTrue(uloziste.uprav { it.copy(paketB = 40) })
        assertNull(uloziste.nacti())
    }

    @Test
    fun soubezneUpravySeNeprepisuji() = runTest {
        assertTrue(uloziste.uloz(profil))
        withContext(Dispatchers.Default) {
            repeat(50) { launch { assertTrue(uloziste.uprav { it.copy(dotiskNavicMs = it.dotiskNavicMs + 1) }) } }
        }
        assertEquals(50, uloziste.nacti()?.dotiskNavicMs)
    }

    @Test
    fun zapomenutiSmazeProfilIZbytekPoPreruseni() = runTest {
        assertTrue(uloziste.uloz(profil))
        assertTrue(fm.copyItemAtPath(soubor, toPath = "$soubor.tmp", error = null))
        uloziste.zapomen()
        assertNull(uloziste.nacti())
        assertFalse(fm.fileExistsAtPath(soubor))
        assertFalse(fm.fileExistsAtPath("$soubor.tmp"))
        uloziste.zapomen() // bez souboru nehází
    }
}
