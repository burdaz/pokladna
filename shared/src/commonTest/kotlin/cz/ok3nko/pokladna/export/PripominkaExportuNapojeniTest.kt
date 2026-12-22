@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Obrazovka Export a pruh na Prodeji nad společným `BeziciExporty` a skutečnou `OperaceExportuCore`: pruh se načte
 * znovu až poté, co zápis do `core` doběhl. Co `core` po zápisu vrací, ověřují testy `core`
 * (`ExportUzaverkyPripominkyTest`); zde to nahrazuje `FakeExport`.
 */
class PripominkaExportuNapojeniTest {
    private val j = FakeJadro().apply {
        export.pripominkyVysledek = ExportVysledek.Ok(listOf(TestovaciTovarny.rocniExport(2027)))
    }
    private val zdroj = FakeZdroj(j)
    private val bezici = BeziciExporty()

    private fun exportVm() = ExportViewModel(
        rokVstup = null,
        zdroj = zdroj,
        operace = OperaceExportuCore(zdroj, generovani = Dispatchers.Unconfined),
        soubory = FakeSouboryExportu(),
        aplikace = CoroutineScope(Dispatchers.Unconfined),
        handle = SavedStateHandle(),
        sdilet = {},
        io = Dispatchers.Unconfined,
        bezici = bezici,
    )

    @Test
    fun poUlozeniAOvereniPruhZmizi() = testVm {
        val pruh = PripominkaExportuViewModel(zdroj, bezici)
        val brana = CompletableDeferred<Unit>()
        j.export.branaPotvrzeni = brana
        val export = exportVm()
        export.uloz(2027, CilAkce.ULOZIT)
        export.tok.pokracuj()
        export.tok.launcherSpusten()
        export.tok.umisteniVybrano(TestoveUmisteni)
        // `overUlozeny` ještě běží: pruh dál platí
        j.export.pripominkyVysledek = ExportVysledek.Ok(emptyList())
        assertEquals(PripominkaExportu(2027, 0), pruh.pripominka.value)
        brana.complete(Unit)
        assertNull(pruh.pripominka.value)
    }

    @Test
    fun poPotvrzeniSdileniPruhZmiziAzSPotvrzenim() = testVm {
        val pruh = PripominkaExportuViewModel(zdroj, bezici)
        val export = exportVm()
        export.uloz(2027, CilAkce.SDILET)
        export.tok.pokracuj()
        // samotné sdílení nic nepotvrzuje
        assertEquals(PripominkaExportu(2027, 0), pruh.pripominka.value)
        val brana = CompletableDeferred<Unit>()
        j.export.branaPotvrzeni = brana
        export.tok.potvrdSdileni(ano = true)
        j.export.pripominkyVysledek = ExportVysledek.Ok(emptyList())
        assertEquals(PripominkaExportu(2027, 0), pruh.pripominka.value)
        brana.complete(Unit)
        assertNull(pruh.pripominka.value)
    }
}
