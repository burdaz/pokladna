@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.zaloha.PotvrzeniZalohy
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Karta „Záloha“ na obrazovce Export dat a nabídka po uzávěrce (docs/41 kap. 6.1, 8.3 řádek VM). */
class ZalohaViewModelTest {
    private fun operace(j: FakeJadro) = OperaceExportuCore(FakeZdroj(j), generovani = Dispatchers.Unconfined)

    private fun export(j: FakeJadro): ExportViewModel {
        val zdroj = FakeZdroj(j)
        return ExportViewModel(
            rokVstup = null,
            zdroj = zdroj,
            operace = operace(j),
            soubory = FakeSouboryExportu(),
            aplikace = CoroutineScope(Dispatchers.Unconfined),
            handle = SavedStateHandle(),
            sdilet = {},
            io = Dispatchers.Unconfined,
        )
    }

    private fun nabidka(j: FakeJadro, nova: Boolean, handle: SavedStateHandle = SavedStateHandle()) =
        NabidkaZalohyViewModel(
            nova = nova,
            zdroj = FakeZdroj(j),
            operace = operace(j),
            soubory = FakeSouboryExportu(),
            aplikace = CoroutineScope(Dispatchers.Unconfined),
            handle = handle,
            sdilet = {},
            io = Dispatchers.Unconfined,
        )

    // --- karta na obrazovce Export dat ---

    @Test
    fun kartaBezZalohyAPosledniZaloha() = testVm {
        val a = export(FakeJadro())
        val bez = assertNotNull(a.uiState.value.zaloha)
        assertNull(bez.posledni)

        val j = FakeJadro()
        j.zaloha.nastavPosledni(vytvoreno = 1_800_000_000, trzeb = 37, odlozene = 2, p = PotvrzeniZalohy.SDILENO)
        val p = assertNotNull(export(j).uiState.value.zaloha)
        assertEquals(37, p.trzebOdPosledni)
        assertEquals(2, p.odlozeneDb)
        assertEquals(PotvrzeniZalohy.SDILENO, assertNotNull(p.posledni).potvrzeni)
    }

    @Test
    fun kartaJeSkrytaVJenOvereniAPriChybe() = testVm {
        val a = FakeJadro()
        a.zaloha.prehled = ZalohaVysledek.JenOvereni
        assertNull(export(a).uiState.value.zaloha)
        val b = FakeJadro()
        b.zaloha.prehled = ZalohaVysledek.Nepodporovano
        assertNull(export(b).uiState.value.zaloha)
        val c = FakeJadro()
        c.zaloha.vyjimka = IllegalStateException("x")
        assertNull(export(c).uiState.value.zaloha)
    }

    @Test
    fun tlacitkaOteviraDialogPrikazuZaloha() = testVm {
        val j = FakeJadro()
        val vm = export(j)
        vm.zalohuj(CilAkce.ULOZIT)
        val d = assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value)
        assertEquals(PrikazExportu.Zaloha, d.prikaz)
        assertEquals(CilAkce.ULOZIT, d.cil)
        // do potvrzení nic neběží
        assertEquals(listOf("posledni"), j.zaloha.volani)
        vm.tok.zrusit()
        vm.zalohuj(CilAkce.SDILET)
        assertEquals(CilAkce.SDILET, assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).cil)
    }

    @Test
    fun poZalozeSePrehledNactouZnovu() = testVm {
        val j = FakeJadro()
        val vm = export(j)
        vm.zalohuj(CilAkce.ULOZIT)
        vm.tok.pokracuj()
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(PlatformFile("x"))
        assertIs<StavToku.Hotovo>(vm.tok.stav.value)
        assertEquals(2, j.zaloha.volani.count { it == "posledni" })
    }

    @Test
    fun exportCsvSeZalohouNezmenil() = testVm {
        val j = FakeJadro()
        j.export.rokyVysledek = ExportVysledek.Ok(listOf(TestovaciTovarny.rokEvidence(rok = 2027)))
        val vm = export(j)
        vm.uloz(2027, CilAkce.ULOZIT)
        assertEquals(PrikazExportu.Rocni(2027, null), assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).prikaz)
        vm.tok.pokracuj()
        val vyber = assertIs<StavToku.VybratUmisteni>(vm.tok.stav.value)
        assertEquals("csv", priponaNazvu(vyber.nazev))
        vm.tok.launcherSpusten()
        vm.tok.umisteniVybrano(PlatformFile("x"))
        assertEquals(VysledekToku.Overeno("3fa81c0e"), assertIs<StavToku.Hotovo>(vm.tok.stav.value).vysledek)
        // CSV nikdy nevolá zálohu (kromě čtení přehledu pro kartu)
        assertTrue(j.zaloha.volani.all { it == "posledni" })
        assertEquals(listOf("roky", "zalozRocni:2027", "zapisRocni:11", "overUlozeny:11", "roky"), j.export.volani)
    }

    // --- nabídka po uzávěrce ---

    @Test
    fun nabidkaUDriveUlozeneUzaverkySeNenacita() = testVm {
        val j = FakeJadro()
        val vm = nabidka(j, nova = false)
        assertNull(vm.uiState.value.prehled)
        assertTrue(j.zaloha.volani.isEmpty())
    }

    @Test
    fun nabidkaUNoveUzaverkyMaPrehledATedNeJiZavre() = testVm {
        val j = FakeJadro()
        j.zaloha.nastavPosledni(1_800_000_000, 214)
        val handle = SavedStateHandle()
        val vm = nabidka(j, nova = true, handle = handle)
        assertEquals(214, assertNotNull(vm.uiState.value.prehled).trzebOdPosledni)
        vm.tedNe()
        assertTrue(vm.uiState.value.zavrena)
        // po návratu na obrazovku (nová instance nad uloženým stavem) zůstane zavřená
        assertTrue(nabidka(j, nova = true, handle = handle).uiState.value.zavrena)
    }

    @Test
    fun nabidkaVJenOvereniNeniVidet() = testVm {
        val j = FakeJadro()
        j.zaloha.prehled = ZalohaVysledek.JenOvereni
        assertNull(nabidka(j, nova = true).uiState.value.prehled)
    }

    @Test
    fun chybaZalohyUzaverkuNeMeniANicNeblokuje() = testVm {
        val j = FakeJadro()
        j.zaloha.vytvorVysledek = ZalohaVysledek.MaloMista(5_000_000)
        val vm = nabidka(j, nova = true)
        vm.ulozit()
        vm.tok.pokracuj()
        assertEquals(ChybaToku.MaloMista(5), assertIs<StavToku.Chyba>(vm.tok.stav.value).chyba)
        // uzávěrka se nezměnila: žádné uložení ani návrh
        assertTrue(j.uzaverky.uzavriVolani.isEmpty())
        assertTrue(j.uzaverky.navrhVolani.isEmpty())
        // nic neblokuje: tok jde zavřít a nabídka zopakovat
        vm.tok.zavri()
        assertEquals(StavToku.Klid, vm.tok.stav.value)
        vm.poslat()
        assertEquals(CilAkce.SDILET, assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).cil)
    }

    @Test
    fun nabidkaMaVlastniInstanciToku() = testVm {
        val j = FakeJadro()
        val export = export(j)
        val nabidka = nabidka(j, nova = true)
        nabidka.ulozit()
        assertIs<StavToku.PotvrditUdaje>(nabidka.tok.stav.value)
        assertEquals(StavToku.Klid, export.tok.stav.value)
    }
}
