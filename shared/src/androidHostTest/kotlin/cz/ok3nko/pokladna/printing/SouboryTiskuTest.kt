package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SouboryTiskuTest {
    private val adresar: File = Files.createTempDirectory("tisk").toFile()
    private val soubor = File(adresar, "tiskarna.cfg")

    @AfterTest
    fun uklid() {
        adresar.deleteRecursively()
    }

    private val profil = ProfilTiskarny(druh = DruhPripojeni.SPP, adresa = "00:11:22:33:A1:B2", nazev = "PT-210")

    private fun uloziste(proces: String = "cz.ok3nko.pokladna", cekaniMs: Long = 2_000) =
        UlozisteTiskarnySoubor(adresar, proces, cekaniMs)

    /** Zámek držený mimo třídy, jako by ho držel někdo jiný. */
    private fun <T> sCizimZamkem(nazev: String, blok: () -> T): T =
        FileChannel.open(File(adresar, nazev).toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use {
            it.lock()
            blok()
        }

    @Test
    fun ulozNactiZapomen() = runBlocking {
        val u = uloziste("cz.ok3nko.pokladna:zkouska")
        assertNull(u.nacti())
        assertTrue(u.uloz(profil))
        assertEquals(profil, u.nacti())
        assertEquals(profil, uloziste().nacti())
        assertEquals(setOf("tiskarna.cfg", "tiskarna.lock"), adresar.list().orEmpty().toSet())
        u.zapomen()
        assertNull(u.nacti())
        assertFalse(soubor.exists())
        u.zapomen()
    }

    @Test
    fun neplatnyProfilSeNeulozi() = runBlocking {
        val u = uloziste()
        assertTrue(u.uloz(profil))
        assertFalse(u.uloz(profil.copy(sirkaBodu = 100)))
        assertFalse(u.uprav { it.copy(paketB = 1) })
        assertEquals(profil, u.nacti())
    }

    @Test
    fun poskozenyAPrilisVelkyJeNull() = runBlocking {
        val u = uloziste()
        soubor.writeText("nesmysl")
        assertNull(u.nacti())
        val platny = FormatProfilu.zakoduj(profil)
        val vypln = "x=" + "a".repeat(FormatProfilu.MAX_BAJTU) + "\n"
        soubor.writeBytes(platny + vypln.encodeToByteArray())
        assertNull(u.nacti())
        soubor.delete()
        soubor.mkdirs()
        assertNull(u.nacti())
    }

    @Test
    fun upravBezProfiluNicNezapise() = runBlocking {
        val u = uloziste()
        assertTrue(u.uprav { error("nevolat") })
        assertTrue(u.uloz(profil))
        assertTrue(u.uprav { null })
        assertEquals(profil, u.nacti())
    }

    @Test
    fun soubezneUpravyVeDvouInstancichSeNeprepisou() = runBlocking {
        uloziste().uloz(profil.copy(dotiskNavicMs = 0))
        coroutineScope {
            (1..UPRAV).map {
                async { uloziste().uprav { p -> p.copy(dotiskNavicMs = p.dotiskNavicMs + 1) } }
            }.awaitAll()
        }
        assertEquals(UPRAV, uloziste().nacti()?.dotiskNavicMs)
    }

    @Test
    fun drzenyZamekSouboruZabraniZapisuAleNeZapomenuti() = runBlocking {
        val u = uloziste(cekaniMs = KRATCE_MS)
        assertTrue(u.uloz(profil))
        sCizimZamkem("tiskarna.lock") {
            runBlocking {
                assertFalse(u.uloz(profil.copy(nazev = "jiná")))
                assertFalse(u.uprav { it.copy(nazev = "jiná") })
                assertEquals(profil, u.nacti())
                u.zapomen()
                assertNull(u.nacti())
            }
        }
        assertTrue(u.uloz(profil))
    }

    @Test
    fun zamekTiskuPustiJenJednoho() = runBlocking {
        val prvni = ZamekTiskuSoubor(adresar)
        val druhy = ZamekTiskuSoubor(adresar)
        val vysledek = prvni.pod {
            assertNull(druhy.pod { "podruhé" })
            assertNull(prvni.pod { "potřetí" })
            "hotovo"
        }
        assertEquals("hotovo", vysledek)
        assertEquals("znovu", druhy.pod { "znovu" })
    }

    @Test
    fun zamekTiskuDrzenyKanalemJeNull() = runBlocking {
        sCizimZamkem("tisk.lock") {
            runBlocking { assertNull(ZamekTiskuSoubor(adresar).pod { "x" }) }
        }
        assertEquals("x", ZamekTiskuSoubor(adresar).pod { "x" })
    }

    @Test
    fun zamekTiskuSeUvolniPoVyjimceIZruseni() = runBlocking {
        val zamek = ZamekTiskuSoubor(adresar)
        assertFailsWith<IllegalStateException> { zamek.pod<Unit> { error("chyba bloku") } }
        assertEquals(1, zamek.pod { 1 })

        val uvnitr = CompletableDeferred<Unit>()
        val uloha = launch {
            zamek.pod {
                uvnitr.complete(Unit)
                CompletableDeferred<Unit>().await()
            }
        }
        uvnitr.await()
        uloha.cancelAndJoin()
        assertEquals(2, zamek.pod { 2 })
        assertEquals(3, ZamekTiskuSoubor(adresar).pod { 3 })
    }

    private companion object {
        const val UPRAV = 50
        const val KRATCE_MS = 100L
    }
}
