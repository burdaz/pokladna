@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.posix.mkfifo
import platform.posix.usleep
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `SouboryExportuIos` na simulátoru (docs/53 kap. 11.1, Q14 B): kopie pro uložení a sdílení, zápis bez I/O, čtení
 * přes deskriptor, cíle, limit, úklid.
 */
class SouboryExportuIosTest {
    private val fm = NSFileManager.defaultManager
    private val zaklad = NSTemporaryDirectory().trimEnd('/') + "/soubory-test-" + NSUUID().UUIDString
    private val kontejner = "$zaklad/kontejner"
    private val vyber = "$zaklad/vyber"
    private val adresar = "$zaklad/tmp/export-csv"
    private val adresarUlozeni = "$zaklad/tmp/export-ulozeni"
    private val koren = "$zaklad/tmp"
    private val nazev = "pokladna_TEST_zaloha_20261224_1015_v1.zip"

    private class FakeSystem : cz.ok3nko.pokladna.pozadi.SystemovePozadi {
        var zacato = 0
        var skonceno = 0
        private var handler: (() -> Unit)? = null

        override fun zacni(priVypsreni: () -> Unit): ULong? {
            zacato++
            handler = priVypsreni
            return 7uL
        }

        override fun skonci(id: ULong) {
            skonceno++
        }

        override fun zbyvaS(): Double = 30.0

        fun vyprs() = handler?.invoke()
    }

    /** Skutečný (ne virtuální) čas: koordinátor a úloha na pozadí běží na vláknech. */
    private fun beh(blok: suspend CoroutineScope.() -> Unit) {
        runBlocking { blok() }
    }

    init {
        for (d in listOf(kontejner, vyber, adresar)) fm.createDirectoryAtPath(d, true, null, null)
    }

    @AfterTest
    fun uklid() {
        fm.removeItemAtPath(zaklad, null)
    }

    /** Bez koordinace: `filecoordinationd` v samostatné testovací binárce simulátoru nedostupný (256/512). */
    private class PrimyKoordinator : Koordinator {
        override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? {
            blok(url)
            return null
        }

        override fun cancel() = Unit
    }

    /** Koordinace, která čeká, dokud ji někdo nezruší přes `cancel()` (jako čekání na poskytovatele). */
    private class ZablokovanyKoordinator(val uvnitr: AtomicBoolean, val zruseno: AtomicBoolean) : Koordinator {
        override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? {
            uvnitr.store(true)
            while (!zruseno.load()) usleep(5_000u)
            return "NSCocoaErrorDomain:3072"
        }

        override fun cancel() = zruseno.store(true)
    }

    private class ChybnyKoordinator : Koordinator {
        override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? = "NSCocoaErrorDomain:512"

        override fun cancel() = Unit
    }

    private fun soubory(
        ted: () -> Long = { NSDate().timeIntervalSince1970.toLong() },
        system: FakeSystem = FakeSystem(),
        koordinace: () -> Koordinator = ::PrimyKoordinator,
        logger: Logger? = null,
    ) = SouboryExportuIos(adresar, koren, logger, kontejner, ted, system, koordinace, adresarUlozeni)

    private fun umisteni(cesta: String) = UmisteniFileKit(PlatformFile(NSURL.fileURLWithPath(cesta)))

    private fun nsData(b: ByteArray): NSData =
        if (b.isEmpty()) NSData() else b.usePinned { NSData.create(bytes = it.addressOf(0), length = b.size.toULong()) }

    private fun zapisSoubor(cesta: String, b: ByteArray) {
        assertTrue(nsData(b).writeToFile(cesta, true))
    }

    private fun prectiSoubor(cesta: String): ByteArray {
        val d = NSData.dataWithContentsOfFile(cesta) ?: return ByteArray(0)
        val b = ByteArray(d.length.toInt())
        if (b.isNotEmpty()) b.usePinned { platform.posix.memcpy(it.addressOf(0), d.bytes, d.length) }
        return b
    }

    // --- uložení přes systémovou kopii (asCopy) ---

    @Test
    fun ulozeniCelyTokKopieSystemovaKopieUvolneniOvereni() = beh {
        val s = soubory()
        val bajty = ByteArray(200_000) { (it * 31).toByte() }
        assertIs<VysledekSouboru.Ok>(s.pripravUlozeni(nazev, bajty))
        assertContentEquals(bajty, prectiSoubor("$adresarUlozeni/$nazev"))
        assertFalse(fm.fileExistsAtPath("$adresarUlozeni/$nazev.tmp"))
        val proVyber = assertNotNull(kopieProVyber(nazev, adresarUlozeni))
        // systémový výběr (asCopy) zkopíruje kopii do cíle
        assertTrue(fm.copyItemAtPath(assertNotNull(proVyber.path), "$vyber/zaloha.zip", null))
        assertTrue(s.uvolniUlozeni(nazev))
        assertFalse(fm.fileExistsAtPath("$adresarUlozeni/$nazev"))
        val cil = umisteni("$vyber/zaloha.zip")
        assertIs<VysledekSouboru.Ok>(s.zapis(cil, bajty))
        val c = assertIs<CteniSouboru.Ok>(s.precti(cil, 1_000_000))
        assertContentEquals(bajty, c.bajty)
    }

    @Test
    fun zapisNicNezapiseAniNeprepiseExistujiciSoubor() = beh {
        val s = soubory()
        zapisSoubor("$vyber/a.csv", ByteArray(5000) { 1 })
        assertIs<VysledekSouboru.Ok>(s.zapis(umisteni("$vyber/a.csv"), byteArrayOf(9, 8, 7)))
        assertContentEquals(ByteArray(5000) { 1 }, prectiSoubor("$vyber/a.csv"))
        // ani neexistující cíl nevznikne
        assertIs<VysledekSouboru.Ok>(s.zapis(umisteni("$vyber/novy.csv"), byteArrayOf(1)))
        assertFalse(fm.fileExistsAtPath("$vyber/novy.csv"))
    }

    @Test
    fun kopieProUlozeniJeVOddelenemAdresariAChranena() = beh {
        val s = soubory()
        assertIs<VysledekSouboru.Ok>(s.pripravUlozeni(nazev, byteArrayOf(1)))
        assertIs<VysledekSouboru.Ok>(s.kopieProSdileni(nazev, byteArrayOf(2)))
        // uvolnění kopie pro uložení nesmaže kopii pro sdílení téhož názvu
        assertTrue(s.uvolniUlozeni(nazev))
        assertContentEquals(byteArrayOf(2), prectiSoubor("$adresar/$nazev"))
        val simulator = NSProcessInfo.processInfo.environment["SIMULATOR_DEVICE_NAME"] != null
        assertIs<VysledekSouboru.Ok>(s.pripravUlozeni(nazev, byteArrayOf(1)))
        for (cesta in listOf("$adresarUlozeni/$nazev", adresarUlozeni)) {
            val ochrana = fm.attributesOfItemAtPath(cesta, null)?.get(NSFileProtectionKey)
            if (simulator && ochrana == null) continue
            assertEquals(NSFileProtectionComplete, ochrana)
        }
    }

    @Test
    fun kopieProUlozeniNeplatnyNazevAUvolneni() = beh {
        val s = soubory()
        for (n in listOf("../x.csv", "a/b.csv", "x.csv", "", "$nazev/../y")) {
            assertEquals(VysledekSouboru.NeplatnyNazev, s.pripravUlozeni(n, byteArrayOf(1)), n)
            assertNull(kopieProVyber(n, adresarUlozeni), n)
            // neplatný název nic nemaže
            assertTrue(s.uvolniUlozeni(n), n)
        }
        // neexistující kopie = hotovo
        assertTrue(s.uvolniUlozeni(nazev))
        assertNull(kopieProVyber(nazev, adresarUlozeni))
    }

    @Test
    fun uvolneniKterePoMazaniNejdeVraciFalse() = beh {
        // na místě kopie je adresář: unlink selže (ne ENOENT), ověření se pak nesmí spustit
        fm.createDirectoryAtPath("$adresarUlozeni/$nazev", true, null, null)
        assertFalse(soubory().uvolniUlozeni(nazev))
        assertNull(kopieProVyber(nazev, adresarUlozeni), "adresář se výběru nenabídne")
    }

    @Test
    fun kopieProVyberOdkazNenabidne() = beh {
        fm.createDirectoryAtPath(adresarUlozeni, true, null, null)
        zapisSoubor("$vyber/cizi.zip", byteArrayOf(1))
        assertTrue(fm.createSymbolicLinkAtPath("$adresarUlozeni/$nazev", withDestinationPath = "$vyber/cizi.zip", null))
        assertNull(kopieProVyber(nazev, adresarUlozeni))
    }

    // --- čtení ---

    @Test
    fun prazdnySouborSePrecte() = beh {
        zapisSoubor("$vyber/prazdny.csv", ByteArray(0))
        val c = assertIs<CteniSouboru.Ok>(soubory().precti(umisteni("$vyber/prazdny.csv"), 10))
        assertEquals(0, c.bajty.size)
    }

    @Test
    fun limitAJedenBajtNavic() = beh {
        val s = soubory()
        zapisSoubor("$vyber/b.bin", ByteArray(10) { 5 })
        val c = s.precti(umisteni("$vyber/b.bin"), 10)
        assertIs<CteniSouboru.Ok>(c)
        assertEquals(10, c.bajty.size)
        assertEquals(CteniSouboru.PrilisVelky, s.precti(umisteni("$vyber/b.bin"), 9))
    }

    @Test
    fun rychleOdmitnutiPodleVelikosti() = beh {
        val s = soubory()
        zapisSoubor("$vyber/velky.bin", ByteArray(3 * 1024 * 1024) { 2 })
        assertEquals(CteniSouboru.PrilisVelky, s.precti(umisteni("$vyber/velky.bin"), 1024))
    }

    @Test
    fun cteniVicBlokuSePrecteCele() = beh {
        val s = soubory()
        val bajty = ByteArray(64 * 1024 * 3 + 17) { (it % 251).toByte() }
        zapisSoubor("$vyber/tri.bin", bajty)
        val c = s.precti(umisteni("$vyber/tri.bin"), bajty.size)
        assertIs<CteniSouboru.Ok>(c)
        assertContentEquals(bajty, c.bajty)
    }

    @Test
    fun neexistujiciZdrojJeChybaPosix() = beh {
        assertEquals(CteniSouboru.Chyba("POSIX:2"), soubory().precti(umisteni("$vyber/neni.zip"), 100))
    }

    @Test
    fun neplatneCile() = beh {
        val s = soubory()
        // ne-file URL a jiný druh umístění
        val http = UmisteniFileKit(PlatformFile(NSURL.URLWithString("https://example.com/a.zip")!!))
        assertEquals(VysledekSouboru.NeplatnyCil, s.zapis(http, byteArrayOf(1)))
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(http))
        val cizi = object : VybraneUmisteni {}
        assertEquals(VysledekSouboru.NeplatnyCil, s.zapis(cizi, byteArrayOf(1)))
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(cizi))
        // existující soubor v kontejneru: čtení odmítnuto, nic se nezměnilo
        zapisSoubor("$kontejner/db.sqlite", byteArrayOf(1, 2))
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(umisteni("$kontejner/db.sqlite")))
        assertContentEquals(byteArrayOf(1, 2), prectiSoubor("$kontejner/db.sqlite"))
        // adresář a FIFO nejsou regulární soubor (FIFO se při otevření nezablokuje)
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(umisteni(vyber)))
        check(mkfifo("$vyber/fifo", 0x180u) == 0)
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(umisteni("$vyber/fifo")))
    }

    @Test
    fun cestaPresSymbolickyOdkazDoKontejneruSeOdmitne() = beh {
        val s = soubory()
        assertTrue(fm.createSymbolicLinkAtPath("$vyber/odkaz", withDestinationPath = kontejner, error = null))
        zapisSoubor("$kontejner/tajne.db", byteArrayOf(4, 4))
        // odkaz ve složce i odkaz jako poslední složka: rozhoduje skutečná cesta otevřeného souboru (F_GETPATH)
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(umisteni("$vyber/odkaz/tajne.db")))
        assertTrue(
            fm.createSymbolicLinkAtPath("$vyber/soubor-odkaz.db", withDestinationPath = "$kontejner/tajne.db", null),
        )
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(umisteni("$vyber/soubor-odkaz.db")))
        // odkaz mimo kontejner projde
        zapisSoubor("$vyber/pravy.csv", byteArrayOf(7))
        assertTrue(fm.createSymbolicLinkAtPath("$vyber/odkaz-ven.csv", withDestinationPath = "$vyber/pravy.csv", null))
        assertIs<CteniSouboru.Ok>(s.precti(umisteni("$vyber/odkaz-ven.csv")))
    }

    @Test
    fun vlastniKopieProUlozeniSeJakoCilOdmitne() = beh {
        // kdyby výběr vrátil URL naší kopie (leží v kontejneru aplikace = tady `tmp`), ověření ji nesmí přečíst
        val ted = NSDate().timeIntervalSince1970.toLong()
        val s =
            SouboryExportuIos(adresar, koren, null, koren, { ted }, FakeSystem(), ::PrimyKoordinator, adresarUlozeni)
        assertIs<VysledekSouboru.Ok>(s.pripravUlozeni(nazev, byteArrayOf(1, 2, 3)))
        assertEquals(CteniSouboru.NeplatnyCil, s.precti(umisteni("$adresarUlozeni/$nazev")))
    }

    @Test
    fun duvodOdmitnutiSeZalogujeBezCesty() = beh {
        val logy = mutableListOf<String>()
        val logger = Logger(StaticConfig(Severity.Verbose, listOf(ZachytLogu(logy))), "t")
        val s = soubory(logger = logger)
        zapisSoubor("$kontejner/db.sqlite", byteArrayOf(1))
        s.precti(umisteni("$kontejner/db.sqlite"))
        s.precti(umisteni(vyber))
        s.zapis(object : VybraneUmisteni {}, byteArrayOf(1))
        assertEquals(
            listOf(
                "export cil neplatny op=cteni duvod=v-kontejneru",
                "export cil neplatny op=cteni duvod=neni-soubor",
                "export cil neplatny op=zapis duvod=neni-file",
            ),
            logy.map { it.substringAfter(":t:") },
        )
        assertTrue(logy.none { "/" in it || "db.sqlite" in it || "soubory-test" in it })
    }

    @Test
    fun uvnitrKontejneruPoRealpath() {
        // `kontejner` jako /private/var × /var: posouzení skutečné cesty (od jádra) je stejné
        val home = platform.Foundation.NSHomeDirectory()
        val real = assertNotNull(PristupUrlIos.kanonicky(home))
        assertTrue(PristupUrlIos.uvnitr("$real/Library/neco.db", home))
        assertTrue(PristupUrlIos.uvnitr(real, home))
        assertFalse(PristupUrlIos.uvnitr("$real-jiny/a.csv", home), "prefix bez lomítka není uvnitř")
        assertFalse(PristupUrlIos.uvnitr("/private/var/mobile/Library/Mobile Documents/a.zip", home))
        assertTrue(PristupUrlIos.uvnitr("/cokoli", "/"))
    }

    // --- kopie pro sdílení ---

    @Test
    fun kopieProSdileni() = beh {
        val s = soubory()
        val bajty = ByteArray(1000) { 3 }
        val v = s.kopieProSdileni(nazev, bajty)
        assertIs<VysledekSouboru.Ok>(v)
        assertEquals("$adresar/$nazev", v.cesta)
        assertContentEquals(bajty, prectiSoubor("$adresar/$nazev"))
        assertFalse(fm.fileExistsAtPath("$adresar/$nazev.tmp"))
        // simulátor ochranu dat souborů nepodporuje (atribut chybí); na zařízení musí být Complete
        val simulator = NSProcessInfo.processInfo.environment["SIMULATOR_DEVICE_NAME"] != null
        for (cesta in listOf("$adresar/$nazev", adresar)) {
            val ochrana = fm.attributesOfItemAtPath(cesta, null)?.get(NSFileProtectionKey)
            if (simulator && ochrana == null) continue
            assertEquals(NSFileProtectionComplete, ochrana)
        }
    }

    @Test
    fun kopiePrepiseStarou() = beh {
        val s = soubory()
        s.kopieProSdileni(nazev, ByteArray(500) { 1 })
        s.kopieProSdileni(nazev, byteArrayOf(2))
        assertContentEquals(byteArrayOf(2), prectiSoubor("$adresar/$nazev"))
    }

    @Test
    fun kopieNeplatnyNazev() = beh {
        val s = soubory()
        for (n in listOf("../x.csv", "a/b.csv", "x.csv", "", "pokladna_TEST_zaloha_20261224_1015_v1.zip/../y")) {
            assertEquals(VysledekSouboru.NeplatnyNazev, s.kopieProSdileni(n, byteArrayOf(1)), n)
        }
        assertFalse(fm.fileExistsAtPath(adresar + "/x.csv"))
    }

    @Test
    fun kopieZbytekTmpNevadi() = beh {
        zapisSoubor("$adresar/$nazev.tmp", byteArrayOf(8, 8, 8))
        val s = soubory()
        assertIs<VysledekSouboru.Ok>(s.kopieProSdileni(nazev, byteArrayOf(1)))
        assertContentEquals(byteArrayOf(1), prectiSoubor("$adresar/$nazev"))
        assertFalse(fm.fileExistsAtPath("$adresar/$nazev.tmp"))
    }

    @Test
    fun kopiePoChyboNenechaTmp() = beh {
        // cíl je neprázdný adresář: rename(2) selže, `.tmp` se musí smazat
        fm.createDirectoryAtPath("$adresar/$nazev", true, null, null)
        zapisSoubor("$adresar/$nazev/x", byteArrayOf(1))
        val s = soubory()
        assertIs<VysledekSouboru.Chyba>(s.kopieProSdileni(nazev, byteArrayOf(1)))
        assertFalse(fm.fileExistsAtPath("$adresar/$nazev.tmp"))
    }

    @Test
    fun kopieSoubehNechaJedenCelySoubor() = beh {
        val s = soubory()
        val s2 = soubory()
        val vysledky = (0 until 12).map { i ->
            async(Dispatchers.Default) {
                (if (i % 2 == 0) s else s2).kopieProSdileni(nazev, ByteArray(20_000) { i.toByte() })
            }
        }.awaitAll()
        assertTrue(vysledky.all { it is VysledekSouboru.Ok })
        val obsah = prectiSoubor("$adresar/$nazev")
        assertEquals(20_000, obsah.size)
        assertTrue(obsah.all { it == obsah[0] })
        assertFalse(fm.fileExistsAtPath("$adresar/$nazev.tmp"))
    }

    // --- úklid ---

    @Test
    fun uklidMazeJenStareARegularniSouboryVAdresarich() = beh {
        fm.createDirectoryAtPath(adresarUlozeni, true, null, null)
        zapisSoubor("$adresar/$nazev", byteArrayOf(1))
        zapisSoubor("$adresar/$nazev.tmp", byteArrayOf(1))
        zapisSoubor("$adresarUlozeni/$nazev", byteArrayOf(1))
        zapisSoubor("$adresar/cizi.txt", byteArrayOf(1))
        fm.createDirectoryAtPath("$adresar/pokladna_TEST_zaloha_20260101_0000_v1.zip", true, null, null)
        fm.createSymbolicLinkAtPath(
            "$adresar/pokladna_TEST_zaloha_20260102_0000_v1.zip",
            withDestinationPath = vyber,
            error = null,
        )
        val ted = NSDate().timeIntervalSince1970.toLong()
        // mladší než 24 h: nic se nesmaže
        soubory({ ted + 23 * 3600 }).uklid()
        assertTrue(fm.fileExistsAtPath("$adresar/$nazev"))
        assertTrue(fm.fileExistsAtPath("$adresar/$nazev.tmp"))
        assertTrue(fm.fileExistsAtPath("$adresarUlozeni/$nazev"))
        // starší než 24 h
        soubory({ ted + 25 * 3600 }).uklid()
        assertFalse(fm.fileExistsAtPath("$adresar/$nazev"))
        assertFalse(fm.fileExistsAtPath("$adresar/$nazev.tmp"))
        assertFalse(fm.fileExistsAtPath("$adresarUlozeni/$nazev"))
        assertTrue(fm.fileExistsAtPath("$adresar/cizi.txt"))
        assertTrue(fm.fileExistsAtPath("$adresar/pokladna_TEST_zaloha_20260101_0000_v1.zip"))
        assertTrue(fm.fileExistsAtPath(vyber))
        assertEquals(
            vyber,
            fm.destinationOfSymbolicLinkAtPath("$adresar/pokladna_TEST_zaloha_20260102_0000_v1.zip", null),
        )
    }

    @Test
    fun uklidKoreneTmpMazeJenPrazdneZastupneSoubory() = beh {
        val prazdny = "$koren/pokladna_TEST_2026_e1_v1.csv"
        val neprazdny = "$koren/pokladna_TEST_2026_e2_v1.csv"
        val cizi = "$koren/neco.csv"
        zapisSoubor(prazdny, ByteArray(0))
        zapisSoubor(neprazdny, byteArrayOf(1))
        zapisSoubor(cizi, ByteArray(0))
        val ted = NSDate().timeIntervalSince1970.toLong()
        soubory({ ted + 3600 }).uklid()
        assertTrue(fm.fileExistsAtPath(prazdny), "mladší než 24 h se nemaže")
        soubory({ ted + 25 * 3600 }).uklid()
        assertFalse(fm.fileExistsAtPath(prazdny))
        assertTrue(fm.fileExistsAtPath(neprazdny))
        assertTrue(fm.fileExistsAtPath(cizi))
        assertTrue(fm.fileExistsAtPath(adresar))
    }

    @Test
    fun uklidKoreneIgnorujeAdresarAOdkazSPlatnymNazvem() = beh {
        val adresarSNazvem = "$koren/pokladna_TEST_2026_e3_v1.csv"
        val odkaz = "$koren/pokladna_TEST_2026_e4_v1.csv"
        val cilOdkazu = "$vyber/cil-odkazu.csv"
        fm.createDirectoryAtPath(adresarSNazvem, true, null, null)
        zapisSoubor(cilOdkazu, ByteArray(0))
        assertTrue(fm.createSymbolicLinkAtPath(odkaz, withDestinationPath = cilOdkazu, error = null))
        val ted = NSDate().timeIntervalSince1970.toLong()
        soubory({ ted + 48 * 3600 }).uklid()
        assertTrue(fm.fileExistsAtPath(adresarSNazvem))
        assertEquals(cilOdkazu, fm.destinationOfSymbolicLinkAtPath(odkaz, null))
        assertTrue(fm.fileExistsAtPath(cilOdkazu))
    }

    @Test
    fun uklidHraniceDvaceticteriHodin() = beh {
        zapisSoubor("$adresar/$nazev", byteArrayOf(1))
        val ted = NSDate().timeIntervalSince1970.toLong()
        soubory({ ted + 24 * 3600 - 60 }).uklid()
        assertTrue(fm.fileExistsAtPath("$adresar/$nazev"))
        soubory({ ted + 24 * 3600 + 60 }).uklid()
        assertFalse(fm.fileExistsAtPath("$adresar/$nazev"))
    }

    @Test
    fun uklidBezAdresareNehodiVyjimku() = beh {
        fm.removeItemAtPath(adresar, null)
        soubory().uklid()
    }

    // --- úloha na pozadí a zrušení ---

    @Test
    fun cteniAKopieJdouPodUlohouNaPozadi() = beh {
        val system = FakeSystem()
        val s = soubory(system = system)
        zapisSoubor("$vyber/u.csv", byteArrayOf(1))
        assertIs<CteniSouboru.Ok>(s.precti(umisteni("$vyber/u.csv")))
        assertIs<VysledekSouboru.Ok>(s.kopieProSdileni(nazev, byteArrayOf(1)))
        assertIs<VysledekSouboru.Ok>(s.pripravUlozeni(nazev, byteArrayOf(1)))
        assertEquals(3, system.zacato)
        assertEquals(3, system.skonceno)
    }

    @Test
    fun uloha_priVypsreniVraciFallbackABlokSeZrusi() = beh {
        val system = FakeSystem()
        val spusteno = AtomicBoolean(false)
        val vysledek = podUlohouNaPozadi(system, { "vyprselo" }) {
            spusteno.store(true)
            system.vyprs()
            delay(10_000)
            "hotovo"
        }
        assertEquals("vyprselo", vysledek)
        assertTrue(spusteno.load())
        assertEquals(1, system.skonceno)
    }

    @Test
    fun uloha_bezFallbackuVypsreniBlokNerusi() = beh {
        val system = FakeSystem()
        val vysledek = podUlohouNaPozadi(system, null) {
            system.vyprs()
            delay(50)
            "hotovo"
        }
        assertEquals("hotovo", vysledek)
        assertEquals(1, system.skonceno, "úloha skončí jednou (handler i finally)")
    }

    @Test
    fun uloha_zruseniVolajicihoSeNepreklopiDoFallbacku() = beh {
        val system = FakeSystem()
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            podUlohouNaPozadi(system, { "vyprselo" }) { delay(10_000) }
        }
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertEquals(1, system.skonceno)
    }

    @Test
    fun zruseniBehemKoordinaceNehodiVyjimkuZBloku() = beh {
        val soubor = "$vyber/drzeny.bin"
        zapisSoubor(soubor, ByteArray(1000) { 1 })
        val uvnitr = AtomicBoolean(false)
        val zruseno = AtomicBoolean(false)
        val s = soubory(koordinace = { ZablokovanyKoordinator(uvnitr, zruseno) })
        val prace = async(Dispatchers.Default) { s.precti(umisteni(soubor), 10_000) }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!uvnitr.load()) delay(10) } }
        prace.cancel()
        // zrušení volajícího musí zavolat Koordinator.cancel(), jinak by čekání nikdy neskončilo
        val skoncilo = withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                try {
                    prace.await()
                    false
                } catch (@Suppress("SwallowedException") e: CancellationException) {
                    true
                }
            }
        }
        assertTrue(skoncilo, "zrušení se má projevit jako CancellationException")
        assertTrue(zruseno.load(), "Koordinator.cancel() musí být zavolán")
        assertContentEquals(ByteArray(1000) { 1 }, prectiSoubor(soubor))
    }

    @Test
    fun vyprseniCasuNaPozadiBehemCteniJeChybaACancel() = beh {
        val soubor = "$vyber/vyprs.bin"
        zapisSoubor(soubor, ByteArray(100) { 1 })
        val system = FakeSystem()
        val uvnitr = AtomicBoolean(false)
        val zruseno = AtomicBoolean(false)
        val s = soubory(system = system, koordinace = { ZablokovanyKoordinator(uvnitr, zruseno) })
        val prace = async(Dispatchers.Default) { s.precti(umisteni(soubor), 10_000) }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!uvnitr.load()) delay(10) } }
        system.vyprs()
        val vysledek = withContext(Dispatchers.Default) { withTimeout(5_000) { prace.await() } }
        assertEquals(CteniSouboru.Chyba("VyprselCasNaPozadi"), vysledek)
        assertTrue(zruseno.load(), "Koordinator.cancel() po vypršení")
        assertEquals(1, system.skonceno, "úloha skončí právě jednou")
    }

    @Test
    fun chybaKoordinatoruJeChybaSTypem() = beh {
        zapisSoubor("$vyber/k.bin", byteArrayOf(1))
        val s = soubory(koordinace = ::ChybnyKoordinator)
        assertEquals(CteniSouboru.Chyba("NSCocoaErrorDomain:512"), s.precti(umisteni("$vyber/k.bin")))
    }
}
