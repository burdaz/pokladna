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

/** Doplňkové testy `PristupUrlIos` a `verzeAplikaceIos` (docs/53 kap. 2.2, 11.1). */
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
        override fun koordinuj(url: NSURL, zapis: Boolean, blok: (NSURL) -> Unit): String? {
            blok(url)
            return null
        }

        override fun cancel() = Unit
    }

    private class ZablokovanyKoordinator(val uvnitr: AtomicBoolean, val zruseno: AtomicInt) : Koordinator {
        override fun koordinuj(url: NSURL, zapis: Boolean, blok: (NSURL) -> Unit): String? {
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

    @Test
    fun povolenaOdmitneNefileUrlNilAUrlBezCesty() {
        assertNull(PristupUrlIos.povolena(null, kontejner))
        assertNull(PristupUrlIos.povolena(NSURL.URLWithString("https://example.com/a.zip"), kontejner))
        assertNull(PristupUrlIos.povolena(NSURL.URLWithString("content://x/y"), kontejner))
    }

    @Test
    fun povolenaPustiCilMimoKontejner() {
        val cil = url("$vyber/a.zip")
        assertNotNull(PristupUrlIos.povolena(cil, kontejner))
        // neexistující cíl v existujícím adresáři mimo kontejner
        assertNotNull(PristupUrlIos.povolena(url("$vyber/novy-soubor.csv"), kontejner))
    }

    @Test
    fun povolenaNeplatiPrefixBezLomitka() {
        // sourozenecký adresář se stejným prefixem jako kontejner není uvnitř
        val sourozenec = "$kontejner-jiny"
        fm.createDirectoryAtPath(sourozenec, true, null, null)
        assertNotNull(PristupUrlIos.povolena(url("$sourozenec/a.csv"), kontejner))
    }

    @Test
    fun povolenaOdmitneCilUvnitrKontejneruExistujiciINeexistujici() {
        check(soubor("$kontejner/db.sqlite", ByteArray(0)))
        assertNull(PristupUrlIos.povolena(url("$kontejner/db.sqlite"), kontejner))
        assertNull(PristupUrlIos.povolena(url("$kontejner/novy.zip"), kontejner))
        assertNull(PristupUrlIos.povolena(url(kontejner), kontejner))
        assertNull(PristupUrlIos.povolena(url("$kontejner/"), kontejner))
        // cesta s ".." vedoucí zpět do kontejneru
        assertNull(PristupUrlIos.povolena(url("$vyber/../kontejner/db.sqlite"), kontejner))
    }

    @Test
    fun povolenaPorovnavaPoRealpathPrivateVarAVar() {
        val real = assertNotNull(PristupUrlIos.kanonicky(kontejner))
        // dvojice zápisů téže cesty: „/private/var/…“ a „/var/…“ (na simulátoru je /var symlink na /private/var)
        val varTvar = if (real.startsWith("/private/")) real.removePrefix("/private") else real
        val privateTvar = if (real.startsWith("/private/")) real else "/private$real"
        check(soubor("$real/x.db", ByteArray(0)))
        for (kontejnerTvar in listOf(real, varTvar, privateTvar)) {
            for (cilTvar in listOf(real, varTvar, privateTvar)) {
                // cíl uvnitř kontejneru: odmítnut bez ohledu na tvar zápisu kterékoli strany
                assertNull(PristupUrlIos.povolena(url("$cilTvar/x.db"), kontejnerTvar), "$kontejnerTvar × $cilTvar")
                assertNull(PristupUrlIos.povolena(url("$cilTvar/novy.db"), kontejnerTvar), "$kontejnerTvar × $cilTvar")
            }
        }
    }

    @Test
    fun povolenaPodstrcenyKorenSeOdmitneJenKdyzCilLeziUvnitr() {
        // podstrčený kořen: skutečný kontejner je jiný adresář, než jaký nese jméno; rozhoduje realpath
        val odkazNaKontejner = "$zaklad/odkaz-na-kontejner"
        assertTrue(fm.createSymbolicLinkAtPath(odkazNaKontejner, withDestinationPath = kontejner, error = null))
        assertNull(PristupUrlIos.povolena(url("$kontejner/a"), odkazNaKontejner))
        assertNull(PristupUrlIos.povolena(url("$odkazNaKontejner/a"), kontejner))
        assertNotNull(PristupUrlIos.povolena(url("$vyber/a"), odkazNaKontejner))
        // kořen "/" = vše je uvnitř
        assertNull(PristupUrlIos.povolena(url("$vyber/a"), "/"))
    }

    @Test
    fun povolenaCilSNeexistujicimRodicemNejdeUrcit() {
        assertNull(PristupUrlIos.povolena(url("$vyber/neni/dalsi/a.csv"), kontejner))
    }

    @Test
    fun kanonickyCilSNeexistujicimPosledniSlozkou() {
        val real = assertNotNull(PristupUrlIos.kanonicky(vyber))
        assertEquals("$real/neni.csv", PristupUrlIos.kanonickyCil("$vyber/neni.csv"))
        assertNull(PristupUrlIos.kanonickyCil("$vyber/neni/.."))
        assertNull(PristupUrlIos.kanonickyCil("bez-lomitka-a-neexistuje"))
    }

    @Test
    fun cteniPresneNaLimitAJedenNavic() = runBlocking {
        val cesta = "$vyber/l.bin"
        val data = ByteArray(1000) { 1 }
        check(soubor(cesta, data))
        val celeCteni = assertIs<CteniSouboru.Ok>(PristupUrlIos.ctiKoordinovane(url(cesta), 1000, ::PrimyKoordinator))
        assertEquals(1000, celeCteni.bajty.size)
        assertEquals(CteniSouboru.PrilisVelky, PristupUrlIos.ctiKoordinovane(url(cesta), 999, ::PrimyKoordinator))
        // limit 0: prázdný soubor projde, neprázdný je příliš velký
        val prazdny = "$vyber/p.bin"
        check(soubor(prazdny, ByteArray(0)))
        assertIs<CteniSouboru.Ok>(PristupUrlIos.ctiKoordinovane(url(prazdny), 0, ::PrimyKoordinator))
        assertEquals(CteniSouboru.PrilisVelky, PristupUrlIos.ctiKoordinovane(url(cesta), 0, ::PrimyKoordinator))
    }

    @Test
    fun vyjimkaZBlokuZapisuSeZmeniNaChybuAProjdeBezPadu() = runBlocking {
        val v = PristupUrlIos.zapisKoordinovane(url("$vyber/z.bin"), ::PrimyKoordinator) {
            error("tajna-cesta-a-nazev")
        }
        assertEquals(VysledekSouboru.Chyba("IllegalStateException"), v)
    }

    @Test
    fun vyprseniLimituVolaCancelAVyhodiTimeout() = runBlocking {
        val uvnitr = AtomicBoolean(false)
        val zruseno = AtomicInt(0)
        check(soubor("$vyber/t.bin", ByteArray(10) { 1 }))
        val vyhozeno = try {
            withTimeout(300) {
                PristupUrlIos.ctiKoordinovane(url("$vyber/t.bin"), 100) { ZablokovanyKoordinator(uvnitr, zruseno) }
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
        val prace = async(Dispatchers.Default) {
            PristupUrlIos.zapisKoordinovane(url("$vyber/w.bin"), { ZablokovanyKoordinator(uvnitr, zruseno) }) {
                VysledekSouboru.Ok()
            }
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
            override fun koordinuj(url: NSURL, zapis: Boolean, blok: (NSURL) -> Unit): String? {
                blok(url)
                return null
            }

            override fun cancel() {
                zruseno.fetchAndAdd(1)
            }
        }
        val v = PristupUrlIos.zapisKoordinovane(url("$vyber/ok.bin"), { k }) { VysledekSouboru.Ok() }
        assertIs<VysledekSouboru.Ok>(v)
        assertEquals(0, zruseno.load())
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
    fun zapisSeNezacneKdyzBylaOperaceZrusenaPredSpustenimBloku() = runBlocking {
        val uvnitr = AtomicBoolean(false)
        val cancelVolan = AtomicInt(0)
        val zapisSpusten = AtomicInt(0)
        // koordinátor spustí blok teprve po cancel() (jako by koordinace dobíhala v okamžiku zrušení)
        val k = object : Koordinator {
            override fun koordinuj(url: NSURL, zapis: Boolean, blok: (NSURL) -> Unit): String? {
                uvnitr.store(true)
                while (cancelVolan.load() == 0) usleep(5_000u)
                blok(url)
                return null
            }

            override fun cancel() {
                cancelVolan.fetchAndAdd(1)
            }
        }
        val prace = async(Dispatchers.Default) {
            PristupUrlIos.zapisKoordinovane(url("$vyber/z.bin"), { k }) {
                zapisSpusten.fetchAndAdd(1)
                VysledekSouboru.Ok()
            }
        }
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (!uvnitr.load()) delay(10) } }
        prace.cancel()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { runCatching { prace.await() } }
        }
        assertEquals(1, cancelVolan.load())
        assertEquals(0, zapisSpusten.load(), "zrušený zápis se nesmí začít (zkrácení cíle)")
    }

    @Test
    fun cteniZnameVelikostiVraciPresnePoleBezKopie() = runBlocking {
        val bajty = ByteArray(70_000) { (it % 200).toByte() }
        check(soubor("$vyber/presne.bin", bajty))
        val c = PristupUrlIos.ctiKoordinovane(url("$vyber/presne.bin"), 1_000_000, ::PrimyKoordinator)
        assertIs<CteniSouboru.Ok>(c)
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
