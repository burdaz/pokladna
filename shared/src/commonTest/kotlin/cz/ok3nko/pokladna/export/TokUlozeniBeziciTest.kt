@file:OptIn(JenProTesty::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zánik obrazovky bez smrti procesu („Neuchovávat aktivity“): zápis a ověření běží dál a nová instance se připojí. */
class TokUlozeniBeziciTest {
    private val soubor = PlatformFile("x")
    private val rocni = PrikazExportu.Rocni(2027, null)

    private fun TestScope.tok(
        handle: SavedStateHandle,
        bezici: BeziciExporty,
        soubory: FakeSouboryExportu = FakeSouboryExportu(),
        operace: OperaceExportu = FakeOperaceExportu(),
    ) = TokUlozeni(
        operace = operace,
        soubory = soubory,
        vmScope = backgroundScope,
        aplikace = backgroundScope,
        handle = handle,
        sdilet = {},
        io = Dispatchers.Unconfined,
        bezici = bezici,
    )

    private fun TokUlozeni.dojdiDoZapisu() {
        zahaj(rocni, CilAkce.ULOZIT)
        pokracuj()
        launcherSpusten()
        umisteniVybrano(soubor)
    }

    @Test
    fun novaInstancePrevezmeVysledekBeziciOperaceMistoPreruseno() = testVm {
        val handle = SavedStateHandle()
        val bezici = BeziciExporty()
        val brana = CompletableDeferred<Unit>()
        val soubory = FakeSouboryExportu().apply { branaZapis = brana }
        val stara = tok(handle, bezici, soubory)
        stara.dojdiDoZapisu()
        assertEquals(StavToku.Zapisuje, stara.stav.value)

        // obrazovka zanikla bez smrti procesu: nová instance nad uloženým stavem a týmž držitelem
        val nova = tok(handle, bezici, soubory)
        assertEquals(StavToku.Zapisuje, nova.stav.value)
        assertEquals(1, soubory.pocetZapisu)

        brana.complete(Unit)
        assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(nova.stav.value).vysledek)
        assertIs<StavToku.Hotovo>(stara.stav.value)
        // zápis proběhl jednou, uložený stav je uklizený
        assertEquals(1, soubory.pocetZapisu)
        assertNull(handle.get<String>("export.faze"))
    }

    @Test
    fun novaInstanceUvidiIChybuSkoncenouPoZanikuObrazovky() = testVm {
        val handle = SavedStateHandle()
        val bezici = BeziciExporty()
        val brana = CompletableDeferred<Unit>()
        val soubory = FakeSouboryExportu().apply {
            branaZapis = brana
            zapisVysledek = VysledekSouboru.Chyba("IOException")
        }
        tok(handle, bezici, soubory).dojdiDoZapisu()
        val nova = tok(handle, bezici, soubory)
        brana.complete(Unit)
        assertEquals(ChybaToku.Zapis, assertIs<StavToku.Chyba>(nova.stav.value).chyba)
    }

    @Test
    fun bezBeziciOperaceJePreruseno() = testVm {
        val handle = SavedStateHandle()
        val brana = CompletableDeferred<Unit>()
        tok(handle, BeziciExporty(), FakeSouboryExportu().apply { branaZapis = brana }).dojdiDoZapisu()
        // skutečná smrt procesu: držitel je nový a prázdný
        val nova = tok(handle, BeziciExporty())
        assertEquals(ChybaToku.Preruseno, assertIs<StavToku.Chyba>(nova.stav.value).chyba)
        brana.complete(Unit)
    }

    @Test
    fun dveSoucasneOperaceTehozPrikazuNevzniknou() = testVm {
        val bezici = BeziciExporty()
        val prvni = bezici.zaregistruj("R:2027:11")
        assertNotNull(prvni)
        assertNull(bezici.zaregistruj("R:2027:11"))
        assertNotNull(bezici.zaregistruj("R:2028:12"))
        // skončenou lze nahradit až po převzetí výsledku
        prvni.value = StavToku.Hotovo(VysledekToku.Ulozeno)
        bezici.odeber("R:2027:11")
        assertNull(bezici.najdi("R:2027:11"))
        assertNotNull(bezici.zaregistruj("R:2027:11"))
    }

    /** Druhý cíl téhož příkazu zůstal prázdný: výsledek prvního zápisu o něm nesmí nic tvrdit. */
    @Test
    fun druhyVyberTehozPrikazuNeprevezmeVysledekPrvniho() = testVm {
        val bezici = BeziciExporty()
        val brana = CompletableDeferred<Unit>()
        val soubory = FakeSouboryExportu().apply { branaZapis = brana }
        val prvni = tok(SavedStateHandle(), bezici, soubory)
        prvni.dojdiDoZapisu()
        val druha = tok(SavedStateHandle(), bezici, soubory)
        druha.dojdiDoZapisu()
        assertEquals(1, soubory.pocetZapisu)
        assertEquals(ChybaToku.JizBezi, assertIs<StavToku.Chyba>(druha.stav.value).chyba)
        brana.complete(Unit)
        assertIs<StavToku.Hotovo>(prvni.stav.value)
        assertEquals(ChybaToku.JizBezi, assertIs<StavToku.Chyba>(druha.stav.value).chyba)
        assertEquals(1, soubory.pocetZapisu)
    }

    // --- 20. export zastaralý během ověření ---

    @Test
    fun zastaralyExportNeniOvereny() = testVm {
        val j = FakeJadro()
        j.export.overVysledek = ExportVysledek.Ok(
            TestovaciTovarny.exportInfo(id = 11, overeno = 1_800_000_200, otisk = "ab".repeat(32), zastaraly = true),
        )
        val operace = OperaceExportuCore(FakeZdroj(j), generovani = Dispatchers.Unconfined)
        val v = operace.zkontroluj(PrikazExportu.Rocni(2027, 11), byteArrayOf(1), 1, null)
        assertEquals(VysledekKontroly.Chyba(ChybaToku.Zastaraly), v)
    }

    @Test
    fun zastaralyExportPotvrzeniSdileniNeprojde() = testVm {
        val j = FakeJadro()
        j.export.potvrdVysledek = ExportVysledek.Ok(TestovaciTovarny.exportInfo(id = 11, zastaraly = true))
        val operace = OperaceExportuCore(FakeZdroj(j), generovani = Dispatchers.Unconfined)
        assertEquals(ChybaToku.Zastaraly, operace.potvrdSdileni(PrikazExportu.Rocni(2027, 11), null))
    }
}
