@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.export

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.posix.O_RDONLY
import platform.posix.close
import platform.posix.open
import platform.posix.usleep
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Doplňkové testy `PristupUrlIos` a `verzeAplikaceIos` (docs/53 kap. 2.2, 11.1; čtení přes deskriptor, Q14 B). */
@OptIn(ExperimentalAtomicApi::class)
class PristupUrlIosTest {
    private val fm = NSFileManager.defaultManager
    private val zaklad = NSTemporaryDirectory().trimEnd('/') + "/pristup-test-" + NSUUID().UUIDString
    private val kontejner = "$zaklad/kontejner"
    private val vyber = "$zaklad/vyber"

    init {
        for (d in listOf(kontejner, vyber)) fm.createDirectoryAtPath(d, true, null, null)
    }

    @AfterTest
    fun uklid() {
        fm.removeItemAtPath(zaklad, null)
    }

    private fun url(cesta: String) = NSURL.fileURLWithPath(cesta)

    private class PrimyKoordinator : Koordinator {
        override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? {
            blok(url)
            return null
        }

        override fun cancel() = Unit
    }

    private class ZablokovanyKoordinator(val uvnitr: AtomicBoolean, val zruseno: AtomicInt) : Koordinator {
        override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? {
            uvnitr.store(true)
            while (zruseno.load() == 0) usleep(5_000u)
            return "NSCocoaErrorDomain:3072"
        }

        override fun cancel() {
            zruseno.fetchAndAdd(1)
        }
    }

    private fun soubor(cesta: String, b: ByteArray): Boolean {
        val d = if (b.isEmpty()) {
            NSData()
        } else {
            b.usePinned { NSData.create(bytes = it.addressOf(0), length = b.size.toULong()) }
        }
        return d.writeToFile(cesta, true)
    }

    /** Čtení s přímou koordinací; vrátí výsledek a důvod odmítnutí. */
    private fun cti(cesta: String, k: String = kontejner, limit: Int = 1_000_000): Pair<CteniSouboru, String?> =
        runBlocking {
            var duvod: String? = null
            PristupUrlIos.ctiKoordinovane(url(cesta), limit, k, ::PrimyKoordinator) { duvod = it } to duvod
        }

    @Test
    fun souborovaOdmitneNefileUrlANil() {
        assertNull(PristupUrlIos.souborova(null))
        assertNull(PristupUrlIos.souborova(NSURL.URLWithString("https://example.com/a.zip")))
        assertNull(PristupUrlIos.souborova(NSURL.URLWithString("content://x/y")))
        assertNotNull(PristupUrlIos.souborova(url("$vyber/a.zip")))
    }

    @Test
    fun cteniMimoKontejnerProjdeVKontejneruNe() {
        check(soubor("$vyber/a.zip", byteArrayOf(1, 2)))
        check(soubor("$kontejner/db.sqlite", byteArrayOf(3)))
        assertIs<CteniSouboru.Ok>(cti("$vyber/a.zip").first)
        assertEquals(CteniSouboru.NeplatnyCil to PristupUrlIos.DUVOD_V_KONTEJNERU, cti("$kontejner/db.sqlite"))
        // cesta s ".." vedoucí zpět do kontejneru
        assertEquals(CteniSouboru.NeplatnyCil, cti("$vyber/../kontejner/db.sqlite").first)
    }

    @Test
    fun sourozenecSeStejnymPrefixemNeniUvnitr() {
        val sourozenec = "$kontejner-jiny"
        fm.createDirectoryAtPath(sourozenec, true, null, null)
        check(soubor("$sourozenec/a.csv", byteArrayOf(1)))
        assertIs<CteniSouboru.Ok>(cti("$sourozenec/a.csv").first)
    }

    @Test
    fun kontejnerPorovnavaPoRealpathPrivateVarAVar() {
        val real = assertNotNull(PristupUrlIos.kanonicky(kontejner))
        // dvojice zápisů téže cesty: „/private/var/…“ a „/var/…“ (na simulátoru je /var symlink na /private/var)
        val varTvar = if (real.startsWith("/private/")) real.removePrefix("/private") else real
        check(soubor("$real/x.db", ByteArray(0)))
        for (kontejnerTvar in listOf(real, varTvar)) {
            for (cilTvar in listOf(real, varTvar)) {
                assertEquals(
                    CteniSouboru.NeplatnyCil,
                    cti("$cilTvar/x.db", kontejnerTvar).first,
                    "$kontejnerTvar × $cilTvar",
                )
            }
        }
    }

    @Test
    fun podstrcenyKorenSeOdmitneJenKdyzSouborLeziUvnitr() {
        // podstrčený kořen: skutečný kontejner je jiný adresář, než jaký nese jméno; rozhoduje realpath a F_GETPATH
        val odkazNaKontejner = "$zaklad/odkaz-na-kontejner"
        assertTrue(fm.createSymbolicLinkAtPath(odkazNaKontejner, withDestinationPath = kontejner, error = null))
        check(soubor("$kontejner/a", byteArrayOf(1)))
        check(soubor("$vyber/a", byteArrayOf(1)))
        assertEquals(CteniSouboru.NeplatnyCil, cti("$kontejner/a", odkazNaKontejner).first)
        assertEquals(CteniSouboru.NeplatnyCil, cti("$odkazNaKontejner/a", kontejner).first)
        assertIs<CteniSouboru.Ok>(cti("$vyber/a", odkazNaKontejner).first)
        // kořen "/" = vše je uvnitř
        assertEquals(CteniSouboru.NeplatnyCil, cti("$vyber/a", "/").first)
    }

    @Test
    fun cestaDeskriptoruJeSkutecnaCesta() {
        check(soubor("$vyber/d.bin", byteArrayOf(1)))
        assertTrue(fm.createSymbolicLinkAtPath("$vyber/odkaz.bin", withDestinationPath = "$vyber/d.bin", null))
        val fd = open("$vyber/odkaz.bin", O_RDONLY)
        check(fd >= 0)
        try {
            assertEquals(PristupUrlIos.kanonicky("$vyber/d.bin"), PristupUrlIos.cestaDeskriptoru(fd))
        } finally {
            close(fd)
        }
        var chyba = 0
        assertNull(PristupUrlIos.cestaDeskriptoru(-1) { chyba = it })
        assertTrue(chyba != 0)
    }

    @Test
    fun uvnitrSrovnaPrivateVarITamKdeRealpathNejde() {
        // neexistující cesty (realpath selže): rozhoduje zápis bez `/private` na obou stranách
        assertTrue(
            PristupUrlIos.uvnitr("/private/var/mobile/Containers/Data/X/tmp/a.zip", "/var/mobile/Containers/Data/X"),
        )
        assertTrue(
            PristupUrlIos.uvnitr("/var/mobile/Containers/Data/X/tmp/a.zip", "/private/var/mobile/Containers/Data/X"),
        )
        assertTrue(PristupUrlIos.uvnitr("/private/var/mobile/Containers/Data/X", "/var/mobile/Containers/Data/X/"))
        assertFalse(PristupUrlIos.uvnitr("/private/var/mobile/Containers/Data/XY/a", "/var/mobile/Containers/Data/X"))
        assertFalse(
            PristupUrlIos.uvnitr("/private/var/mobile/Library/Mobile Documents/a.zip", "/var/mobile/Containers/Data/X"),
        )
        // prázdný kontejner = vše uvnitř (fail-closed)
        assertTrue(PristupUrlIos.uvnitr("/cokoli", ""))
    }

    @Test
    fun adresarNeniSoubor() {
        assertEquals(CteniSouboru.NeplatnyCil to PristupUrlIos.DUVOD_NENI_SOUBOR, cti(vyber))
    }

    @Test
    fun cteniPresneNaLimitAJedenNavic() = runBlocking {
        val cesta = "$vyber/l.bin"
        val data = ByteArray(1000) { 1 }
        check(soubor(cesta, data))
        val celeCteni = assertIs<CteniSouboru.Ok>(cti(cesta, limit = 1000).first)
        assertEquals(1000, celeCteni.bajty.size)
        assertEquals(CteniSouboru.PrilisVelky, cti(cesta, limit = 999).first)
        // limit 0: prázdný soubor projde, neprázdný je příliš velký
        val prazdny = "$vyber/p.bin"
        check(soubor(prazdny, ByteArray(0)))
        assertIs<CteniSouboru.Ok>(cti(prazdny, limit = 0).first)
        assertEquals(CteniSouboru.PrilisVelky, cti(cesta, limit = 0).first)
    }

    @Test
    fun vyjimkaZOdmitnutiSeZmeniNaChybuAProjdeBezPadu() = runBlocking {
        check(soubor("$kontejner/z.bin", byteArrayOf(1)))
        val v = PristupUrlIos.ctiKoordinovane(url("$kontejner/z.bin"), 10, kontejner, ::PrimyKoordinator) {
            error("tajna-cesta-a-nazev")
        }
        assertEquals(CteniSouboru.Chyba("IllegalStateException"), v)
    }

    @Test
    fun vyprseniLimituVolaCancelAVyhodiTimeout() = runBlocking {
        val uvnitr = AtomicBoolean(false)
        val zruseno = AtomicInt(0)
        check(soubor("$vyber/t.bin", ByteArray(10) { 1 }))
        val vyhozeno = try {
            withTimeout(300) {
                PristupUrlIos.ctiKoordinovane(url("$vyber/t.bin"), 100, kontejner, {
                    ZablokovanyKoordinator(uvnitr, zruseno)
                })
            }
            null
        } catch (e: TimeoutCancellationException) {
            e
        }
        assertNotNull(vyhozeno, "vypršení limitu se má projevit jako TimeoutCancellationException")
        assertTrue(uvnitr.load())
        assertEquals(1, zruseno.load(), "cancel() právě jednou")
    }

    @Test
    fun zruseniVolajicihoVolaCancelAKoordinaceSeUvolni() = runBlocking {
        val uvnitr = AtomicBoolean(false)
        val zruseno = AtomicInt(0)
        check(soubor("$vyber/w.bin", byteArrayOf(1)))
        val prace = async(Dispatchers.Default) {
            PristupUrlIos.ctiKoordinovane(url("$vyber/w.bin"), 10, kontejner, {
                ZablokovanyKoordinator(uvnitr, zruseno)
            })
        }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!uvnitr.load()) delay(10) } }
        prace.cancel()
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
        assertTrue(skoncilo)
        assertEquals(1, zruseno.load())
    }

    @Test
    fun uspesnaOperaceNevolaCancel() = runBlocking {
        val zruseno = AtomicInt(0)
        val k = object : Koordinator {
            override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? {
                blok(url)
                return null
            }

            override fun cancel() {
                zruseno.fetchAndAdd(1)
            }
        }
        check(soubor("$vyber/ok.bin", byteArrayOf(1)))
        val v = PristupUrlIos.ctiKoordinovane(url("$vyber/ok.bin"), 10, kontejner, { k })
        assertIs<CteniSouboru.Ok>(v)
        assertEquals(0, zruseno.load())
    }

    @Test
    fun zruseniPredSpustenimBlokuNicNeprecte() = runBlocking {
        val uvnitr = AtomicBoolean(false)
        val cancelVolan = AtomicInt(0)
        check(soubor("$vyber/z.bin", ByteArray(10) { 1 }))
        // koordinátor spustí blok teprve po cancel() (jako by koordinace dobíhala v okamžiku zrušení)
        val k = object : Koordinator {
            override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? {
                uvnitr.store(true)
                while (cancelVolan.load() == 0) usleep(5_000u)
                blok(url)
                return null
            }

            override fun cancel() {
                cancelVolan.fetchAndAdd(1)
            }
        }
        val prace =
            async(Dispatchers.Default) { PristupUrlIos.ctiKoordinovane(url("$vyber/z.bin"), 100, kontejner, { k }) }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!uvnitr.load()) delay(10) } }
        prace.cancel()
        val r = withContext(Dispatchers.Default) { withTimeout(5_000) { runCatching { prace.await() } } }
        assertEquals(1, cancelVolan.load())
        assertFalse(r.getOrNull() is CteniSouboru.Ok, "zrušené čtení nevrátí obsah")
    }

    @Test
    fun typChybyBezNsErroru() {
        assertEquals("NSError:nil", PristupUrlIos.typ(null))
    }

    @Test
    fun sPristupemNeScopedUrlSpustiBlokAVratiHodnotuIPriVyjimce() {
        // start… u běžné (ne security-scoped) URL vrací false: blok se přesto provede a výjimka projde ven
        assertEquals(42, PristupUrlIos.sPristupem(url(vyber)) { 42 })
        val e = runCatching { PristupUrlIos.sPristupem(url(vyber)) { error("x") } }.exceptionOrNull()
        assertIs<IllegalStateException>(e)
    }

    @Test
    fun stopSeVolaJenPoUspesnemStart() {
        val udalosti = mutableListOf<String>()
        val u = url(vyber)
        val startAno = { _: NSURL ->
            udalosti += "start-ano"
            true
        }
        val startNe = { _: NSURL ->
            udalosti += "start-ne"
            false
        }
        val stop = { _: NSURL -> udalosti += "stop" }
        PristupUrlIos.sPristupem(u, startAno, stop) { udalosti += "blok" }
        assertEquals(listOf("start-ano", "blok", "stop"), udalosti)
        udalosti.clear()
        PristupUrlIos.sPristupem(u, startNe, stop) { udalosti += "blok" }
        assertEquals(listOf("start-ne", "blok"), udalosti, "po start == false se stop nevolá")
        udalosti.clear()
        runCatching { PristupUrlIos.sPristupem(u, startAno, stop) { error("x") } }
        assertEquals(listOf("start-ano", "stop"), udalosti, "stop i při výjimce v bloku")
    }

    @Test
    fun cteniZnameVelikostiVraciPresnePoleBezKopie() {
        val bajty = ByteArray(70_000) { (it % 200).toByte() }
        check(soubor("$vyber/presne.bin", bajty))
        val c = assertIs<CteniSouboru.Ok>(cti("$vyber/presne.bin").first)
        assertTrue(bajty.contentEquals(c.bajty))
    }

    @Test
    fun verzeAplikaceIosOdpovidaInfoPlistNeboJeNula() {
        val text = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
        val ocekavana = cz.ok3nko.pokladna.di.kodVerze(text.orEmpty()) ?: 0
        assertEquals(ocekavana, cz.ok3nko.pokladna.di.verzeAplikaceIos())
        assertTrue(ocekavana >= 0)
    }
}
