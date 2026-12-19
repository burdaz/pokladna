@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.zaloha.InfoZalohy
import cz.ok3nko.pokladna.core.zaloha.VytvorenaZaloha
import cz.ok3nko.pokladna.core.zaloha.Zaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.Jadro
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File
import java.security.MessageDigest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Celý tok zálohy na zařízení (docs/41 kap. 8.3, AVD API 31): [TokUlozeni] + [SouboryExportuAndroid] nad skutečným
 * `MediaStore.Downloads` s názvem `.zip`. Obsah je syntetický ZIP (zdroj: fake `Zaloha`; balení testuje `core`), otisk
 * počítá `MessageDigest` jako `core`. Soubory ve Stažených i kopie ve sdílení po sobě test smaže.
 */
class ZalohaTokAndroidTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val vytvoreneUri = mutableListOf<Uri>()
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val adresar = File(ctx.cacheDir, "export-csv-zaloha-test")

    @AfterTest
    fun uklid() {
        scope.cancel()
        vytvoreneUri.forEach { ctx.contentResolver.delete(it, null, null) }
        adresar.deleteRecursively()
    }

    /** `Zaloha`, která vrací pevný „ZIP“ a zapamatuje si, co jí tok vrátil ke kontrole. */
    private class ZalohaZip(private val obsah: ByteArray) : Zaloha {
        val info = InfoZalohy(NAZEV, 1_800_000_000L, otisk(obsah), 42L)
        var zkontrolovane: ByteArray? = null
        var potvrzeno = false

        override suspend fun posledni() = ZalohaVysledek.Nepodporovano

        override suspend fun vytvor(): ZalohaVysledek<VytvorenaZaloha> = ZalohaVysledek.Ok(VytvorenaZaloha(info, obsah))

        override suspend fun zkontrolujUlozenou(info: InfoZalohy, bajty: ByteArray): ZalohaVysledek<Unit> {
            zkontrolovane = bajty
            return if (otisk(bajty) == info.otisk) ZalohaVysledek.Ok(Unit) else ZalohaVysledek.Neshoda
        }

        override suspend fun potvrdSdilenou(info: InfoZalohy): ZalohaVysledek<Unit> {
            potvrzeno = true
            return ZalohaVysledek.Ok(Unit)
        }

        override suspend fun uklid() = Unit

        companion object {
            const val NAZEV = "pokladna_TEST_zaloha_20261219_1805_v1.zip"

            fun otisk(b: ByteArray): String =
                MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
        }
    }

    private fun tok(zaloha: ZalohaZip): TokUlozeni {
        val zaklad = FakeJadro()
        val jadro = object : Jadro by zaklad {
            override val zaloha: Zaloha = zaloha
        }
        return TokUlozeni(
            operace = OperaceExportuCore(FakeZdroj(jadro)),
            soubory = SouboryExportuAndroid.pro(ctx),
            vmScope = scope,
            aplikace = scope,
            handle = SavedStateHandle(),
            sdilet = {},
        )
    }

    private fun noveUri(): Uri {
        val hodnoty = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "pokladna_TEST_zaloha_${System.nanoTime()}_v1.zip")
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, hodnoty)!!
        vytvoreneUri += uri
        return uri
    }

    private suspend fun TokUlozeni.cekejNa(podminka: (StavToku) -> Boolean): StavToku {
        val zacatek = TimeSource.Monotonic.markNow()
        while (!podminka(stav.value)) {
            check(zacatek.elapsedNow() < LIMIT) { "tok nedošel do cílového stavu: ${stav.value}" }
            delay(POLL_MS)
        }
        return stav.value
    }

    @Test
    fun ulozeniZalohyDoDownloadsSeZpetnouKontrolou() = runBlocking<Unit> {
        val obsah = ByteArray(300_000) { (it % 251).toByte() }
        val zaloha = ZalohaZip(obsah)
        val tok = tok(zaloha)
        tok.zahaj(PrikazExportu.Zaloha, CilAkce.ULOZIT)
        tok.pokracuj()
        val vyber = assertIs<StavToku.VybratUmisteni>(tok.cekejNa { it is StavToku.VybratUmisteni })
        assertEquals(ZalohaZip.NAZEV, vyber.nazev)
        assertEquals("zip", priponaNazvu(vyber.nazev))

        val uri = noveUri()
        tok.launcherSpusten()
        tok.umisteniVybrano(UmisteniFileKit(PlatformFile(AndroidFile.UriWrapper(uri))))
        val hotovo = assertIs<StavToku.Hotovo>(tok.cekejNa { it is StavToku.Hotovo || it is StavToku.Chyba })
        assertEquals(VysledekToku.Ulozeno, hotovo.vysledek)
        assertContentEquals(obsah, ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() })
        assertContentEquals(obsah, zaloha.zkontrolovane)
    }

    @Test
    fun sdileniZalohyVytvoriZipKopiiVJejimAdresariAPotvrdiJenAno() = runBlocking<Unit> {
        val obsah = ByteArray(10_000) { (it % 13).toByte() }
        val zaloha = ZalohaZip(obsah)
        val tok = tok(zaloha)
        tok.zahaj(PrikazExportu.Zaloha, CilAkce.SDILET)
        tok.pokracuj()
        val hotovo = assertIs<StavToku.Hotovo>(tok.cekejNa { it is StavToku.Hotovo || it is StavToku.Chyba })
        assertEquals(VysledekToku.Sdileno(ptatSe = true, velikostBajtu = obsah.size.toLong()), hotovo.vysledek)
        // kopie je v adresáři cache `export-csv` s názvem zálohy; MIME zip určí FileKit z přípony
        val kopie = File(ctx.cacheDir, "export-csv/${ZalohaZip.NAZEV}")
        assertTrue(kopie.isFile, "kopie pro sdílení chybí")
        assertContentEquals(obsah, kopie.readBytes())
        assertEquals(false, zaloha.potvrzeno)
        tok.potvrdSdileni(ano = true)
        tok.cekejNa { it == StavToku.Klid }
        assertTrue(zaloha.potvrzeno)
        kopie.delete()
    }

    private companion object {
        val LIMIT = 30.seconds
        const val POLL_MS = 20L
    }
}
