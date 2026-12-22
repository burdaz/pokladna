package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.junit.Assume.assumeFalse
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Chybové stavy a souběh profilu a zámku tisku, i se skutečným druhým procesem (docs/47 kap. 7.3, D13). */
class SouboryTiskuKritickeTest {
    private val koren: File = Files.createTempDirectory("tisk").toFile()
    private val adresar = File(koren, "nobackup").apply { mkdirs() }
    private val soubor = File(adresar, "tiskarna.cfg")
    private val zamekProfilu = File(adresar, "tiskarna.lock")
    private val zamekTisku = File(adresar, "tisk.lock")
    private val tmpPokladny = File(adresar, "tiskarna.cfg.pokladna.tmp")
    private val tmpZkousky = File(adresar, "tiskarna.cfg.zkouska.tmp")

    private val profil = ProfilTiskarny(druh = DruhPripojeni.SPP, adresa = "00:11:22:33:A1:B2", nazev = "PT-210")
    private val jiny = profil.copy(nazev = "Jiná", sirkaBodu = ProfilTiskarny.SIRKA_80)

    @AfterTest
    fun uklid() {
        adresar.setWritable(true)
        koren.deleteRecursively()
    }

    private fun uloziste(proces: String = "pokladna", cekaniMs: Long = DLOUHE_MS, kde: File = adresar) =
        UlozisteTiskarnySoubor(kde, proces, cekaniMs)

    private fun test(blok: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(LIMIT_MS) { blok() } }

    private fun otevri(f: File) = FileChannel.open(f.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)

    /** Zámek nikdo v tomto procesu nedrží (jinak `tryLock` hodí `OverlappingFileLockException`). */
    private fun overVolny(f: File) = otevri(f).use { assertNotNull(it.tryLock()) }

    // --- přerušený zápis

    @Test
    fun zbytekPrerusenehoZapisuPlatnySouborNemeni() = test {
        assertTrue(uloziste().uloz(profil))
        val platny = soubor.readBytes()
        val zbytky = listOf(
            ByteArray(0),
            platny.copyOf(platny.size / 2),
            ByteArray(2 * FormatProfilu.MAX_BAJTU) { 0x7F },
        )
        for (zbytek in zbytky) {
            tmpPokladny.writeBytes(zbytek)
            tmpZkousky.writeBytes(zbytek)
            assertEquals(profil, uloziste().nacti())
            assertEquals(profil, uloziste("zkouska").nacti())
            assertContentEquals(platny, soubor.readBytes())

            // další zápis starý zbytek celý nahradí, i delší než nový obsah, a cizího se nedotkne
            assertTrue(uloziste().uloz(jiny))
            assertContentEquals(FormatProfilu.zakoduj(jiny), soubor.readBytes())
            assertFalse(tmpPokladny.exists())
            assertContentEquals(zbytek, tmpZkousky.readBytes())
            assertTrue(uloziste().uloz(profil))
        }
    }

    @Test
    fun rozepsanySouborBezPlatnehoSeNenacte() = test {
        tmpPokladny.writeBytes(FormatProfilu.zakoduj(profil))
        assertNull(uloziste().nacti())
        assertTrue(uloziste().uprav { error("nevolat") })
        assertFalse(soubor.exists())
    }

    @Test
    fun nezapsatelnyTmpJeFalseAPuvodniZustane() = test {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        File(tmpPokladny, "obsah").mkdirs()
        assertFalse(u.uloz(jiny))
        assertFalse(u.uprav { jiny })
        assertEquals(profil, u.nacti())
        overVolny(zamekProfilu)
        // druhý proces má vlastní soubor
        assertTrue(uloziste("zkouska").uloz(jiny))
        assertEquals(jiny, u.nacti())
    }

    @Test
    fun nejdePrejmenovatJeFalse() = test {
        File(soubor, "obsah").mkdirs()
        assertFalse(uloziste().uloz(profil))
        assertNull(uloziste().nacti())
        uloziste().zapomen()
        overVolny(zamekProfilu)
    }

    // --- velikost a neplatný obsah

    @Test
    fun presneLimitSeNacteOBajtVicNe() = test {
        val zaklad = FormatProfilu.zakoduj(profil) + "x=".encodeToByteArray()
        val limit = zaklad + ByteArray(FormatProfilu.MAX_BAJTU - zaklad.size) { 'a'.code.toByte() }
        assertEquals(FormatProfilu.MAX_BAJTU, limit.size)
        soubor.writeBytes(limit)
        assertEquals(profil, uloziste().nacti())
        soubor.writeBytes(limit + 'a'.code.toByte())
        assertNull(uloziste().nacti())
    }

    @Test
    fun neplatnyProfilSouborNezmeniAniNicNenecha() = test {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        val platny = soubor.readBytes()
        val neplatne = listOf(
            profil.copy(adresa = "nesmysl"),
            profil.copy(adresa = "00:11:22:33:A1:B2\novereno=true"),
            profil.copy(prodlevaMs = -1),
            profil.copy(dotiskNavicMs = ProfilTiskarny.DOTISK_NAVIC_MAX + 1),
        )
        for (n in neplatne) {
            assertFalse(u.uloz(n))
            assertFalse(u.uprav { n })
            assertContentEquals(platny, soubor.readBytes())
        }
        assertEquals(setOf(soubor.name, zamekProfilu.name), adresar.list().orEmpty().toSet())
    }

    // --- adresář

    @Test
    fun chybejiciAdresar() = test {
        val chybi = File(koren, "a/b")
        val u = uloziste(kde = chybi)
        assertNull(u.nacti())
        assertFalse(chybi.exists())
        assertTrue(u.uloz(profil))
        assertEquals(profil, u.nacti())
    }

    @Test
    fun adresarNejdeVytvorit() = test {
        val prekazka = File(koren, "soubor").apply { writeText("x") }
        val u = uloziste(kde = File(prekazka, "nobackup"))
        assertNull(u.nacti())
        assertFalse(u.uloz(profil))
        assertFalse(u.uprav { it })
        u.zapomen()
        assertEquals("x", prekazka.readText())
    }

    @Test
    fun adresarJenProCteni() = test {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        adresar.setWritable(false)
        assumeFalse("root práva obchází", adresar.canWrite())
        assertFalse(u.uloz(jiny))
        assertFalse(u.uprav { jiny })
        assertEquals(profil, u.nacti())
        u.zapomen()
        assertEquals(profil, u.nacti())
        // totéž bez existujícího souboru zámku
        adresar.setWritable(true)
        assertTrue(zamekProfilu.delete())
        adresar.setWritable(false)
        assertFalse(u.uloz(jiny))
        assertEquals(profil, u.nacti())
    }

    // --- souběh

    @Test
    fun soubezneUpravyDvouInstanciNicNeztratiACteniJeVzdyCele() = test {
        val instance = listOf(uloziste("pokladna"), uloziste("zkouska"))
        assertTrue(instance[0].uloz(profil))
        val ctenar = async(Dispatchers.Default) {
            var precteno = 0
            while (isActive) {
                assertNotNull(uloziste().nacti(), "čtení uviděl rozepsaný soubor")
                precteno++
                yield()
            }
            precteno
        }
        val vysledky = List(UPRAV) { i ->
            async(Dispatchers.Default) {
                instance[i % 2].uprav { it.copy(dotiskNavicMs = it.dotiskNavicMs + 1) }
            }
        }.awaitAll()
        ctenar.cancelAndJoin()
        assertTrue(vysledky.all { it })
        assertEquals(UPRAV, uloziste().nacti()?.dotiskNavicMs)
    }

    @Test
    fun vyjimkaZeZmenyUvolniZamekASouborNezmeni() = test {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        val e = assertFailsWith<IllegalStateException> { u.uprav { error("chyba změny") } }
        assertEquals("chyba změny", e.message)
        overVolny(zamekProfilu)
        assertEquals(profil, u.nacti())
        assertTrue(uloziste("zkouska", cekaniMs = 0).uprav { jiny })
        assertEquals(jiny, u.nacti())
    }

    @Test
    fun zruseniPriCekaniNaZamekHoNenechaDrzeny() = test {
        val u = uloziste(cekaniMs = LIMIT_MS)
        assertTrue(u.uloz(profil))
        otevri(zamekProfilu).use { cizi ->
            cizi.lock()
            assertNull(withTimeoutOrNull(KRATCE_MS) { u.uprav { error("nevolat") } })
            assertNull(withTimeoutOrNull(KRATCE_MS) { u.uloz(jiny) })
        }
        overVolny(zamekProfilu)
        assertEquals(profil, u.nacti())
        assertTrue(uloziste(cekaniMs = 0).uloz(jiny))
    }

    @Test
    fun zruseniPriCekaniVProcesuNezablokujeDalsi() = test {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        val uvnitr = CompletableDeferred<Unit>()
        val pustit = CountDownLatch(1)
        val drzi = launch(Dispatchers.Default) {
            u.uprav {
                uvnitr.complete(Unit)
                check(pustit.await(LIMIT_MS, TimeUnit.MILLISECONDS))
                jiny
            }
        }
        uvnitr.await()
        assertNull(withTimeoutOrNull(KRATCE_MS) { uloziste("zkouska").uprav { error("nevolat") } })
        pustit.countDown()
        drzi.join()
        assertEquals(jiny, u.nacti())
        assertTrue(uloziste("zkouska").uloz(profil))
    }

    @Test
    fun zapomenBehemUpravyProfilNevzkrisi() = test {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        val uvnitr = CompletableDeferred<Unit>()
        val pustit = CountDownLatch(1)
        val uprava = async(Dispatchers.Default) {
            u.uprav {
                uvnitr.complete(Unit)
                check(pustit.await(LIMIT_MS, TimeUnit.MILLISECONDS))
                jiny
            }
        }
        uvnitr.await()
        val zapomenuti = launch(Dispatchers.Default) { uloziste("zkouska").zapomen() }
        pustit.countDown()
        assertTrue(uprava.await())
        zapomenuti.join()
        assertNull(u.nacti())
        assertTrue(u.uprav { error("nevolat") })
        assertFalse(soubor.exists())
    }

    @Test
    fun zapomenMeziMnohaUpravamiZustaneZapomenute() = test {
        val instance = listOf(uloziste("pokladna"), uloziste("zkouska"))
        repeat(KOL) {
            assertTrue(instance[0].uloz(profil))
            val upravy = List(UPRAV_V_KOLE) { i ->
                launch(Dispatchers.Default) { instance[i % 2].uprav { it.copy(overeno = !it.overeno) } }
            }
            instance[1].zapomen()
            upravy.forEach { it.join() }
            assertNull(instance[0].nacti())
        }
    }

    // --- dva procesy

    @Test
    fun profilZamcenyJinymProcesem() = test {
        val u = uloziste(cekaniMs = 0)
        assertTrue(u.uloz(profil))
        DruhaJvm.drziciZamek(zamekProfilu).use { druha ->
            assertFalse(u.uloz(jiny))
            assertFalse(u.uprav { error("nevolat") })
            assertEquals(profil, u.nacti())
            druha.zabij()
            assertTrue(u.uloz(jiny))
        }
        assertEquals(jiny, u.nacti())
    }

    @Test
    fun upravyZeDvouProcesuNicNeztrati() = test {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        DruhaJvm.upravujici(adresar, UPRAV).use { druha ->
            assertEquals(DruhaJvm.DRZI, druha.radek())
            repeat(UPRAV) {
                assertTrue(u.uprav { it.copy(dotiskNavicMs = it.dotiskNavicMs + 1) })
            }
            assertEquals(DruhaJvm.HOTOVO, druha.radek())
        }
        assertEquals(2 * UPRAV, u.nacti()?.dotiskNavicMs)
    }

    @Test
    fun zamekTiskuDrzenyJinymProcesemDoJehoKonce() = test {
        val zamek = ZamekTiskuSoubor(adresar)
        DruhaJvm.drziciZamek(zamekTisku).use { druha ->
            assertNull(zamek.pod { error("nevolat") })
            assertNull(ZamekTiskuSoubor(adresar).pod { error("nevolat") })
            druha.zabij()
            assertEquals(1, zamek.pod { 1 })
        }
    }

    /** Odmítnutý pokus ve stejném procesu nesmí zámek pustit (POSIX: zavření jiného kanálu téhož souboru). */
    @Test
    fun jinyProcesVidiZamekTiskuPoCelyBlok() = test {
        val zamek = ZamekTiskuSoubor(adresar)
        zamek.pod {
            assertEquals(DruhaJvm.OBSAZENO, DruhaJvm.stavZamku(zamekTisku))
            assertNull(zamek.pod { error("nevolat") })
            assertNull(ZamekTiskuSoubor(adresar).pod { error("nevolat") })
            assertEquals(DruhaJvm.OBSAZENO, DruhaJvm.stavZamku(zamekTisku))
        }
        assertEquals(DruhaJvm.VOLNO, DruhaJvm.stavZamku(zamekTisku))
        assertFailsWith<IllegalStateException> { zamek.pod<Unit> { error("chyba bloku") } }
        assertEquals(DruhaJvm.VOLNO, DruhaJvm.stavZamku(zamekTisku))
    }

    // --- zámek tisku v procesu

    @Test
    fun zruseniPriZiskavaniZamekTiskuNenechaDrzeny() = test {
        val zamek = ZamekTiskuSoubor(adresar)
        repeat(ZRUSENI) { i ->
            val uloha = launch(Dispatchers.Default) { zamek.pod { CompletableDeferred<Unit>().await() } }
            // zrušení padne pokaždé jinam: před získáním, během něj i do bloku
            repeat(i) { Thread.onSpinWait() }
            uloha.cancelAndJoin()
            assertEquals(i, ZamekTiskuSoubor(adresar).pod { i })
        }
        overVolny(zamekTisku)
    }

    @Test
    fun neotevrenySouborZamkuTiskuPriPristimPokusuNevadi() = test {
        assertTrue(zamekTisku.mkdirs())
        val zamek = ZamekTiskuSoubor(adresar)
        assertFailsWith<IOException> { zamek.pod { error("nevolat") } }
        assertTrue(zamekTisku.delete())
        assertEquals("x", zamek.pod { "x" })
    }

    private companion object {
        const val UPRAV = 100
        const val KOL = 10
        const val UPRAV_V_KOLE = 20
        const val ZRUSENI = 300
        const val KRATCE_MS = 80L
        const val DLOUHE_MS = 20_000L
        const val LIMIT_MS = 30_000L
    }
}
