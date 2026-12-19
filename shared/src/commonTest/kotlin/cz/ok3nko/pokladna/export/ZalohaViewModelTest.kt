@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.zaloha.PotvrzeniZalohy
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Karta „Záloha“ na obrazovce Export dat a nabídka po uzávěrce (docs/41 kap. 6.1, 8.3 řádek VM). */
class ZalohaViewModelTest {
    private fun operace(j: FakeJadro) = OperaceExportuCore(FakeZdroj(j), generovani = Dispatchers.Unconfined)

    private fun export(
        j: FakeJadro,
        bezici: BeziciExporty = BeziciExporty(),
        soubory: FakeSouboryExportu = FakeSouboryExportu(),
        handle: SavedStateHandle = SavedStateHandle(),
    ): ExportViewModel = ExportViewModel(
        rokVstup = null,
        zdroj = FakeZdroj(j),
        operace = operace(j),
        soubory = soubory,
        aplikace = CoroutineScope(Dispatchers.Unconfined),
        handle = handle,
        sdilet = {},
        io = Dispatchers.Unconfined,
        bezici = bezici,
    )

    private fun nabidka(
        j: FakeJadro,
        nova: Boolean,
        handle: SavedStateHandle = SavedStateHandle(),
        bezici: BeziciExporty = BeziciExporty(),
        soubory: FakeSouboryExportu = FakeSouboryExportu(),
    ) = NabidkaZalohyViewModel(
        nova = nova,
        zdroj = FakeZdroj(j),
        operace = operace(j),
        soubory = soubory,
        aplikace = CoroutineScope(Dispatchers.Unconfined),
        handle = handle,
        sdilet = {},
        io = Dispatchers.Unconfined,
        bezici = bezici,
    )

    private fun PrehledZalohyUi.zname() = assertIs<PrehledZalohyUi.Zname>(this).prehled

    /** Karta zálohy se načítá jen tam, kde je implementace souborů (Android); na iOS je vždy skrytá. */
    private fun testVmAndroid(blok: suspend kotlinx.coroutines.test.TestScope.() -> Unit) = testVm {
        if (exportDatDostupny()) blok()
    }

    @Test
    fun naIosJeKartaVzdySkryta() = testVm {
        if (!exportDatDostupny()) {
            assertEquals(PrehledZalohyUi.Skryto, export(FakeJadro()).uiState.value.zaloha)
            assertEquals(PrehledZalohyUi.Skryto, nabidka(FakeJadro(), nova = true).uiState.value.zaloha)
        }
    }

    private fun TokUlozeni.projdiUlozenim() {
        pokracuj()
        launcherSpusten()
        umisteniVybrano(PlatformFile("x"))
    }

    // --- karta na obrazovce Export dat ---

    @Test
    fun kartaBezZalohyAPosledniZaloha() = testVmAndroid {
        val bez = export(FakeJadro()).uiState.value.zaloha.zname()
        assertEquals(null, bez.posledni)

        val j = FakeJadro()
        j.zaloha.nastavPosledni(vytvoreno = 1_800_000_000, trzeb = 37, odlozene = 2, p = PotvrzeniZalohy.SDILENO)
        val p = export(j).uiState.value.zaloha.zname()
        assertEquals(37, p.trzebOdPosledni)
        assertEquals(2, p.odlozeneDb)
        assertEquals(PotvrzeniZalohy.SDILENO, p.posledni?.potvrzeni)
    }

    @Test
    fun kartaJeSkrytaJenKdyzZalohaNeniDostupna() = testVm {
        val a = FakeJadro()
        a.zaloha.prehled = ZalohaVysledek.JenOvereni
        assertEquals(PrehledZalohyUi.Skryto, export(a).uiState.value.zaloha)
        val b = FakeJadro()
        b.zaloha.prehled = ZalohaVysledek.Nepodporovano
        assertEquals(PrehledZalohyUi.Skryto, export(b).uiState.value.zaloha)
    }

    @Test
    fun nezjistenyPrehledNeniNepodporovano() = testVmAndroid {
        val vysledky: List<ZalohaVysledek<*>> = listOf(
            ZalohaVysledek.DbNedostupna(ZdraviDb.OK),
            ZalohaVysledek.Chyba("X"),
            ZalohaVysledek.KontrolaSelhala,
        )
        for (v in vysledky) {
            val j = FakeJadro()

            @Suppress("UNCHECKED_CAST")
            j.zaloha.prehled = v as ZalohaVysledek<cz.ok3nko.pokladna.core.zaloha.PrehledZalohy>
            val vm = export(j)
            assertEquals(PrehledZalohyUi.Nezjisteno, vm.uiState.value.zaloha, v.toString())
            // tlačítka zůstávají funkční
            vm.zalohuj(CilAkce.ULOZIT)
            assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value)
        }
        val vyjimka = FakeJadro()
        vyjimka.zaloha.vyjimka = IllegalStateException("x")
        val vm = export(vyjimka)
        assertEquals(PrehledZalohyUi.Nezjisteno, vm.uiState.value.zaloha)
        assertEquals(PrehledZalohyUi.Nezjisteno, nabidka(vyjimka, nova = true).uiState.value.zaloha)
    }

    @Test
    fun tlacitkaOteviraDialogPrikazuZaloha() = testVmAndroid {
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
    fun odlozeneDbSePredavajiDoDialoguIPriZkusitZnovu() = testVmAndroid {
        for (odlozene in listOf(2, -1)) {
            val j = FakeJadro()
            j.zaloha.nastavPosledni(vytvoreno = 1_800_000_000, trzeb = 1, odlozene = odlozene)
            val vm = export(j)
            vm.zalohuj(CilAkce.ULOZIT)
            assertEquals(odlozene, assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).odlozeneDb)
            // chyba přípravy a „Zkusit znovu“: dialog znovu ukáže tentýž údaj
            vm.tok.zrusit()
            j.zaloha.vytvorVysledek = ZalohaVysledek.PrilisVelka
            vm.zalohuj(CilAkce.ULOZIT)
            vm.tok.pokracuj()
            assertIs<StavToku.Chyba>(vm.tok.stav.value)
            vm.zkusitZnovuTok()
            assertEquals(odlozene, assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).odlozeneDb)
        }
    }

    @Test
    fun poZalozeSePrehledNactouZnovu() = testVmAndroid {
        val j = FakeJadro()
        val vm = export(j)
        vm.zalohuj(CilAkce.ULOZIT)
        vm.tok.projdiUlozenim()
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

    // --- dva toky zálohy v jednom procesu ---

    @Test
    fun dvaTokyZalohySeSpolecnymDrzitelemNevytvoriDruhyZapis() = testVm {
        val j = FakeJadro()
        val bezici = BeziciExporty()
        val brana = CompletableDeferred<Unit>()
        val soubory1 = FakeSouboryExportu().apply { branaZapis = brana }
        val soubory2 = FakeSouboryExportu()
        val exportVm = export(j, bezici, soubory1)
        val nabidkaVm = nabidka(j, nova = true, bezici = bezici, soubory = soubory2)

        exportVm.zalohuj(CilAkce.ULOZIT)
        exportVm.tok.projdiUlozenim()
        assertEquals(StavToku.Zapisuje, exportVm.tok.stav.value)

        // nabídka po uzávěrce: druhý tok téhož příkazu skončí srozumitelnou chybou, nic nezapíše ani nepřevezme
        nabidkaVm.ulozit()
        nabidkaVm.tok.projdiUlozenim()
        assertEquals(ChybaToku.JizBezi, assertIs<StavToku.Chyba>(nabidkaVm.tok.stav.value).chyba)
        assertEquals(0, soubory2.pocetZapisu)

        brana.complete(Unit)
        assertEquals(VysledekToku.Ulozeno, assertIs<StavToku.Hotovo>(exportVm.tok.stav.value).vysledek)
        assertEquals(1, soubory1.pocetZapisu)
        assertEquals(0, soubory2.pocetZapisu)
    }

    // --- nabídka po uzávěrce ---

    @Test
    fun nabidkaUDriveUlozeneUzaverkySeNenacita() = testVm {
        val j = FakeJadro()
        val vm = nabidka(j, nova = false)
        assertEquals(PrehledZalohyUi.Skryto, vm.uiState.value.zaloha)
        assertTrue(j.zaloha.volani.isEmpty())
    }

    @Test
    fun nabidkaUNoveUzaverkyMaPrehledATedNeJiZavre() = testVmAndroid {
        val j = FakeJadro()
        j.zaloha.nastavPosledni(1_800_000_000, 214)
        val handle = SavedStateHandle()
        val vm = nabidka(j, nova = true, handle = handle)
        assertEquals(214, vm.uiState.value.zaloha.zname().trzebOdPosledni)
        vm.tedNe()
        assertTrue(vm.uiState.value.zavrena)
        // po návratu na obrazovku (nová instance nad uloženým stavem) zůstane zavřená
        assertTrue(nabidka(j, nova = true, handle = handle).uiState.value.zavrena)
    }

    @Test
    fun nabidkaVJenOvereniNeniVidet() = testVm {
        val j = FakeJadro()
        j.zaloha.prehled = ZalohaVysledek.JenOvereni
        assertEquals(PrehledZalohyUi.Skryto, nabidka(j, nova = true).uiState.value.zaloha)
    }

    @Test
    fun nabidkaPredavaOdlozeneDbDoDialoguAPriZkusitZnovu() = testVmAndroid {
        for (odlozene in listOf(3, -1)) {
            val j = FakeJadro()
            j.zaloha.nastavPosledni(1_800_000_000, 5, odlozene = odlozene)
            val vm = nabidka(j, nova = true)
            vm.poslat()
            assertEquals(odlozene, assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).odlozeneDb)
            vm.tok.zrusit()
            j.zaloha.vytvorVysledek = ZalohaVysledek.PrilisVelka
            vm.ulozit()
            vm.tok.pokracuj()
            assertIs<StavToku.Chyba>(vm.tok.stav.value)
            vm.zkusitZnovu()
            assertEquals(odlozene, assertIs<StavToku.PotvrditUdaje>(vm.tok.stav.value).odlozeneDb)
        }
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
    fun ulozeniZNabidkyDoKonceObnoviPrehledAZalohovano() = testVmAndroid {
        val j = FakeJadro()
        j.zaloha.nastavPosledni(1_800_000_000, 214)
        val vm = nabidka(j, nova = true)
        assertEquals(214, vm.uiState.value.zaloha.zname().trzebOdPosledni)
        assertEquals(false, vm.uiState.value.zalohovano)

        vm.ulozit()
        // do potvrzení dialogu se nic nevytváří
        assertEquals(listOf("posledni"), j.zaloha.volani)
        // po uložení se přehled načte znovu: nyní „žádné tržby od poslední zálohy“
        j.zaloha.nastavPosledni(1_800_000_100, 0)
        vm.tok.projdiUlozenim()
        assertEquals(VysledekToku.Ulozeno, assertIs<StavToku.Hotovo>(vm.tok.stav.value).vysledek)
        assertEquals(listOf("posledni", "vytvor", "zkontrolujUlozenou:1", "posledni"), j.zaloha.volani.take(4))
        assertEquals(0, vm.uiState.value.zaloha.zname().trzebOdPosledni)
        // nabídka se znovu neukáže, jen „Zálohováno.“
        assertTrue(vm.uiState.value.zalohovano)
        vm.tok.zavri()
        assertEquals(StavToku.Klid, vm.tok.stav.value)
        assertTrue(vm.uiState.value.zalohovano)
    }

    @Test
    fun anoPoSdileniZNabidkyOznaciZalohovano() = testVm {
        val j = FakeJadro()
        val vm = nabidka(j, nova = true)
        vm.poslat()
        vm.tok.pokracuj()
        assertEquals(false, vm.uiState.value.zalohovano)
        vm.tok.potvrdSdileni(ano = true)
        assertEquals(StavToku.Klid, vm.tok.stav.value)
        assertTrue(vm.uiState.value.zalohovano)
        assertEquals("potvrdSdilenou:1", j.zaloha.volani.last { it.startsWith("potvrd") })
    }

    @Test
    fun anoSChybouJadraNechaKartuAZalohovanoNeni() = testVm {
        val j = FakeJadro()
        j.zaloha.potvrdVysledek = ZalohaVysledek.Chyba("X")
        val vm = nabidka(j, nova = true)
        vm.poslat()
        vm.tok.pokracuj()
        val karta = vm.tok.stav.value
        assertEquals(VysledekToku.Sdileno(ptatSe = true, velikostBajtu = 32), assertIs<StavToku.Hotovo>(karta).vysledek)
        vm.tok.potvrdSdileni(ano = true)
        // karta zůstává a lze odpovědět znovu
        assertEquals(karta, vm.tok.stav.value)
        assertEquals(false, vm.uiState.value.zalohovano)
        j.zaloha.potvrdVysledek = ZalohaVysledek.Ok(Unit)
        vm.tok.potvrdSdileni(ano = true)
        assertEquals(StavToku.Klid, vm.tok.stav.value)
        assertTrue(vm.uiState.value.zalohovano)
    }

    @Test
    fun smrtProcesuUKartyPoSdileniAnoPotvrdiPuvodniOtisk() = testVm {
        val handle = SavedStateHandle()
        val j1 = FakeJadro()
        val prvni = nabidka(j1, nova = true, handle = handle)
        prvni.poslat()
        prvni.tok.pokracuj()
        assertIs<StavToku.Hotovo>(prvni.tok.stav.value)
        assertEquals(1, j1.zaloha.pocetVytvoreni)

        // nový proces: jiné jádro (jiné počítadlo vytvoření), karta se obnoví a „Ano“ potvrdí původní otisk ("…1")
        val j2 = FakeJadro()
        j2.zaloha.pocetVytvoreni = 8
        val druhy = nabidka(j2, nova = true, handle = handle)
        assertEquals(
            VysledekToku.Sdileno(ptatSe = true),
            assertIs<StavToku.Hotovo>(druhy.tok.stav.value).vysledek,
        )
        druhy.tok.potvrdSdileni(ano = true)
        assertEquals(StavToku.Klid, druhy.tok.stav.value)
        assertEquals(0, j2.zaloha.volani.count { it == "vytvor" })
        assertEquals("potvrdSdilenou:1", j2.zaloha.volani.last { it.startsWith("potvrd") })
    }
}
