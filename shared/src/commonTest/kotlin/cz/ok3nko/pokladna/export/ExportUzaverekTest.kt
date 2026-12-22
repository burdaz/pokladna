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
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Export uzávěrek z obrazovky Export dat (docs/40 kap. 4.4) nad skutečnou `OperaceExportuCore`. */
class ExportUzaverekTest {
    private val j = FakeJadro().apply { uzaverky.ulozene += TestovaciTovarny.uzaverka(id = 1) }
    private val soubory = FakeSouboryExportu()
    private var bezici = BeziciExporty()

    private fun jePotvrzeni(volani: String) = volani.startsWith("potvrd") || volani.startsWith("overUlozeny")

    private fun vm(handle: SavedStateHandle = SavedStateHandle()): ExportViewModel {
        val zdroj = FakeZdroj(j)
        return ExportViewModel(
            rokVstup = null,
            zdroj = zdroj,
            operace = OperaceExportuCore(zdroj, generovani = Dispatchers.Unconfined),
            soubory = soubory,
            aplikace = CoroutineScope(Dispatchers.Unconfined),
            handle = handle,
            sdilet = {},
            io = Dispatchers.Unconfined,
            bezici = bezici,
        )
    }

    @Test
    fun chybaCteniRokuUzaverkamNebrani() = testVm {
        j.export.rokyVysledek = ExportVysledek.Chyba("X")
        assertFalse(vm().uiState.value.bezUzaverek)
        j.uzaverky.ulozene.clear()
        assertTrue(vm().uiState.value.bezUzaverek)
    }

    /** Připomenutí na Prodeji se o dokončeném zápisu i potvrzeném sdílení dozví z `BeziciExporty`. */
    @Test
    fun dokonceniZapisuAPotvrzeniSdileniSeOznami() = testVm {
        val vm = vm()
        vm.exportujUzaverky(CilAkce.ULOZIT)
        vm.tok.pokracuj()
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(TestoveUmisteni)
        assertEquals(1, bezici.zmeny.value)
        vm.tok.zavri()
        vm.uloz(2027, CilAkce.SDILET)
        vm.tok.pokracuj()
        vm.tok.potvrdSdileni(ano = true)
        assertEquals(2, bezici.zmeny.value)
    }

    @Test
    fun bezUzaverekJsouTlacitkaVypnuta() = testVm {
        assertFalse(vm().uiState.value.bezUzaverek)
        j.uzaverky.ulozene.clear()
        assertTrue(vm().uiState.value.bezUzaverek)
    }

    /** Chyba čtení seznamu export nezakazuje; případnou chybu ohlásí až tok. */
    @Test
    fun chybaCteniUzaverekExportNezakaze() = testVm {
        j.uzaverky.ulozene.clear()
        j.uzaverky.vyjimka = IllegalStateException("x")
        assertFalse(vm().uiState.value.bezUzaverek)
    }

    @Test
    fun ulozeniSUpozornenimAKontrolouDelky() = testVm {
        val vm = vm()
        vm.exportujUzaverky(CilAkce.ULOZIT)
        val dialog = assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value)
        assertEquals(PrikazExportu.Uzaverky, dialog.prikaz)
        // do potvrzení se nevolá `core`
        assertFalse("zapisUzaverky" in j.export.volani)
        vm.tok.pokracuj()
        val vyber = assertIs<StavToku.VybratUmisteni>(vm.tok.stav.value)
        assertTrue("uzaverky" in vyber.nazev, vyber.nazev)
        assertTrue("TEST" in vyber.nazev, vyber.nazev)
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(TestoveUmisteni)
        assertEquals(VysledekToku.Ulozeno, assertIs<StavToku.Hotovo>(vm.tok.stav.value).vysledek)
        assertContentEquals(j.export.obsah, soubory.zapsane.single())
        assertTrue(j.export.volani.none(::jePotvrzeni))
    }

    @Test
    fun zbytekStarehoObsahuJeChyba() = testVm {
        soubory.cteni = { CteniSouboru.Ok(j.export.obsah + 1) }
        val vm = vm()
        vm.exportujUzaverky(CilAkce.ULOZIT)
        vm.tok.pokracuj()
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(TestoveUmisteni)
        assertEquals(ChybaToku.Zbytek, assertIs<StavToku.Chyba>(vm.tok.stav.value).chyba)
    }

    @Test
    fun sdileniSeNaNicNepta() = testVm {
        val vm = vm()
        vm.exportujUzaverky(CilAkce.SDILET)
        vm.tok.pokracuj()
        val hotovo = assertIs<StavToku.Hotovo>(vm.tok.stav.value)
        assertEquals(VysledekToku.Sdileno(ptatSe = false), hotovo.vysledek)
        assertTrue("uzaverky" in soubory.kopie.single().first)
        assertEquals(0, soubory.pocetZapisu)
    }

    @Test
    fun chybaZCore() = testVm {
        j.export.uzaverkyVysledek = ExportVysledek.ChybaZapisu
        val vm = vm()
        vm.exportujUzaverky(CilAkce.ULOZIT)
        vm.tok.pokracuj()
        assertEquals(ChybaToku.Priprava, assertIs<StavToku.Chyba>(vm.tok.stav.value).chyba)
        assertEquals(0, soubory.pocetZapisu)
    }

    /** Smrt procesu během systémového výběru: obsah se připraví znovu a doručený výsledek se použije. */
    @Test
    fun obnovaProcesuVeVyberuUmisteni() = testVm {
        val handle = SavedStateHandle()
        val prvni = vm(handle)
        prvni.exportujUzaverky(CilAkce.ULOZIT)
        prvni.tok.pokracuj()
        prvni.tok.launcherSpusten()

        val obnoveny = vm(handle)
        val vyber = assertIs<StavToku.VybratUmisteni>(obnoveny.tok.stav.value)
        assertTrue(vyber.spusteno, "výběr se nespouští podruhé")
        obnoveny.tok.umisteniVybrano(TestoveUmisteni)
        assertEquals(VysledekToku.Ulozeno, assertIs<StavToku.Hotovo>(obnoveny.tok.stav.value).vysledek)
        assertEquals(2, j.export.volani.count { it == "zapisUzaverky" })
        assertTrue(j.export.volani.none(::jePotvrzeni), j.export.volani.toString())
    }

    /** Smrt procesu během zápisu: nic se neopakuje ani nepotvrdí. */
    @Test
    fun smrtProcesuBehemZapisuNicNeopakujeAniNepotvrdi() = testVm {
        val handle = SavedStateHandle()
        soubory.branaZapis = CompletableDeferred()
        val prvni = vm(handle)
        prvni.exportujUzaverky(CilAkce.ULOZIT)
        prvni.tok.pokracuj()
        prvni.tok.launcherSpusten()
        prvni.tok.umisteniVybrano(TestoveUmisteni)

        // nový proces = prázdný `BeziciExporty`
        bezici = BeziciExporty()
        val obnoveny = vm(handle)
        val chyba = assertIs<StavToku.Chyba>(obnoveny.tok.stav.value)
        assertEquals(ChybaToku.Preruseno, chyba.chyba)
        assertEquals(PrikazExportu.Uzaverky, chyba.prikaz)
        assertEquals(1, j.export.volani.count { it == "zapisUzaverky" })
        assertEquals(1, soubory.pocetZapisu)
        assertTrue(j.export.volani.none(::jePotvrzeni), j.export.volani.toString())
    }

    @Test
    fun poSdileniSeAniPoObnoveNeptaANicNepotvrdi() = testVm {
        val handle = SavedStateHandle()
        val prvni = vm(handle)
        prvni.exportujUzaverky(CilAkce.SDILET)
        prvni.tok.pokracuj()
        // i kdyby „Ano“ přišlo (karta ho nenabízí), uzávěrky se v `core` nepotvrzují
        prvni.tok.potvrdSdileni(ano = true)

        assertEquals(StavToku.Klid, vm(handle).tok.stav.value)
        assertTrue(j.export.volani.none(::jePotvrzeni), j.export.volani.toString())
    }
}
