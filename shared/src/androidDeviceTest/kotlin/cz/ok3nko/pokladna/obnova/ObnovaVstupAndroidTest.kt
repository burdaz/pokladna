package cz.ok3nko.pokladna.obnova

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.export.SouboryExportuAndroid
import cz.ok3nko.pokladna.export.UmisteniFileKit
import io.github.vinceglb.filekit.AndroidFile
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Vstup obnovy na zařízení (docs/43 kap. 2.3, AVD API 31): soubor vybraný v `MediaStore.Downloads` přečte skutečné
 * [SouboryExportuAndroid.precti] a [SpravceObnovy] ho předá jádru bajt po bajtu; pak výměna proběhne v relaci.
 *
 * **Omezení:** skutečnou zálohu (`Zaloha.vytvor`) a skutečnou výměnu DB zde vyrobit nejde. `ulozisteDbVAdresari` v
 * `core` je `internal` a veřejné `ulozisteDb(context)` míří na ostrá data ladicí aplikace, která test nesmí zasáhnout.
 * Balení, validaci a výměnu pokrývají testy `core` (`ObnovaTest`, `ObnovaOpravyTest`, JVM i zařízení). Zde je jádro
 * [FakeObnovaPristup]; ověřuje se jen to, co je specifické pro `shared`: skutečné čtení souboru a řazení stavů.
 */
class ObnovaVstupAndroidTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val vytvoreneUri = mutableListOf<Uri>()
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @AfterTest
    fun uklid() {
        scope.cancel()
        vytvoreneUri.forEach { ctx.contentResolver.delete(it, null, null) }
    }

    private fun souborVDownloads(obsah: ByteArray): Uri {
        val hodnoty = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "pokladna_TEST_zaloha_${System.nanoTime()}_v1.zip")
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, hodnoty)!!
        vytvoreneUri += uri
        ctx.contentResolver.openOutputStream(uri, "w")!!.use { it.write(obsah) }
        return uri
    }

    private suspend fun SpravceObnovy.cekejNa(podminka: (StavObnovy) -> Boolean): StavObnovy {
        val zacatek = TimeSource.Monotonic.markNow()
        while (!podminka(stav.value)) {
            check(zacatek.elapsedNow() < LIMIT) { "obnova nedošla do cílového stavu: ${stav.value}" }
            delay(POLL_MS)
        }
        return stav.value
    }

    @Test
    fun vybranySouborSeCtePresSouboryExportuAObnovaDobehne() = runBlocking<Unit> {
        val obsah = ByteArray(300_000) { (it % 251).toByte() }
        val obnova = FakeObnovaPristup()
        val relace = FakeObnovaRelace()
        val spravce = SpravceObnovy(obnova, SouboryExportuAndroid.pro(ctx), relace, scope)

        spravce.vybrano(UmisteniFileKit(PlatformFile(AndroidFile.UriWrapper(souborVDownloads(obsah)))))
        assertIs<StavObnovy.Nahled>(spravce.cekejNa { it is StavObnovy.Nahled || it is StavObnovy.Chyba })
        assertContentEquals(obsah, obnova.kopieZipu.single())

        spravce.obnov(udajeSpravne = true)
        assertIs<StavObnovy.Hotovo>(spravce.cekejNa { it is StavObnovy.Hotovo || it is StavObnovy.Chyba })
        assertEquals(1, relace.pocet)
        assertEquals(1, obnova.pocetObnov)
        assertTrue(obnova.pocetUklid >= 1)
    }

    @Test
    fun neexistujiciSouborJeSrozumitelnaChybaBezNactiJadra() = runBlocking<Unit> {
        val obnova = FakeObnovaPristup()
        val spravce = SpravceObnovy(obnova, SouboryExportuAndroid.pro(ctx), FakeObnovaRelace(), scope)
        val uri = souborVDownloads(ByteArray(8))
        ctx.contentResolver.delete(uri, null, null)

        spravce.vybrano(UmisteniFileKit(PlatformFile(AndroidFile.UriWrapper(uri))))
        val chyba = assertIs<StavObnovy.Chyba>(spravce.cekejNa { it is StavObnovy.Chyba || it is StavObnovy.Nahled })
        assertEquals(DruhChybyObnovy.SOUBOR_NEPRECTEN, chyba.chyba.druh)
        assertEquals(0, obnova.pocetNacti)
    }

    @Test
    fun jadroDostaneVysledekNacteniBezZmenyOdpovedi() = runBlocking<Unit> {
        val obnova = FakeObnovaPristup().also { it.nactiVysledek = ObnovaVysledek.NovejsiVerze }
        val spravce = SpravceObnovy(obnova, SouboryExportuAndroid.pro(ctx), FakeObnovaRelace(), scope)

        spravce.vybrano(UmisteniFileKit(PlatformFile(AndroidFile.UriWrapper(souborVDownloads(ByteArray(64))))))
        val chyba = assertIs<StavObnovy.Chyba>(spravce.cekejNa { it is StavObnovy.Chyba || it is StavObnovy.Nahled })
        assertEquals(DruhChybyObnovy.NOVEJSI_VERZE, chyba.chyba.druh)
    }

    private companion object {
        val LIMIT = 30.seconds
        const val POLL_MS = 50L
    }
}
