@file:OptIn(ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.zaloha.InfoZalohy
import cz.ok3nko.pokladna.core.zaloha.VytvorenaZaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Příkaz `Zaloha` v toku uložení a sdílení (docs/41 kap. 4.3, 6, 8.3): příprava, kontrola, potvrzení, obnova, log. */
class ZalohaTokTest {
    private class T(
        val tok: TokUlozeni,
        val j: FakeJadro,
        val soubory: FakeSouboryExportu,
        val handle: SavedStateHandle,
        val sdilene: MutableList<String>,
    )

    private fun TestScope.sestav(
        handle: SavedStateHandle = SavedStateHandle(),
        j: FakeJadro = FakeJadro(),
        soubory: FakeSouboryExportu = FakeSouboryExportu(),
        log: MutableList<String>? = null,
    ): T {
        val sdilene = mutableListOf<String>()
        val logger = log?.let { Logger(StaticConfig(logWriterList = listOf(ZachytLogu(it))), "Test") }
        val tok = TokUlozeni(
            operace = OperaceExportuCore(FakeZdroj(j), logger, Dispatchers.Unconfined),
            soubory = soubory,
            vmScope = backgroundScope,
            aplikace = backgroundScope,
            handle = handle,
            sdilet = { sdilene += it },
            logger = logger,
            io = Dispatchers.Unconfined,
        )
        return T(tok, j, soubory, handle, sdilene)
    }

    private val soubor = PlatformFile("x")

    private fun T.doVyberu(cil: CilAkce = CilAkce.ULOZIT) {
        tok.zahaj(PrikazExportu.Zaloha, cil)
        tok.pokracuj()
    }

    private fun T.ulozDo() {
        doVyberu()
        tok.launcherSpusten()
        tok.umisteniVybrano(soubor)
    }

    private fun T.chyba(): ChybaToku = assertIs<StavToku.Chyba>(tok.stav.value).chyba

    @Test
    fun zakodovaniPrikazuAStavuPripravy() {
        assertEquals("Z", PrikazExportu.Zaloha.zakoduj())
        assertEquals(PrikazExportu.Zaloha, PrikazExportu.dekoduj("Z"))
        assertEquals(DruhTextuExportu.ZALOHA, PrikazExportu.Zaloha.druhTextu)
        assertNull(PrikazExportu.Zaloha.rokNeboNull())
        val info = InfoZalohy("pokladna_TEST_zaloha_20261219_1805_v1.zip", 1_800_000_000L, "ab12cd", 41L)
        val d = assertIs<InfoZalohy>(OperaceZalohy.dekoduj(OperaceZalohy.zakoduj(info)))
        assertEquals(info.nazevSouboru, d.nazevSouboru)
        assertEquals(info.vytvoreno, d.vytvoreno)
        assertEquals(info.otisk, d.otisk)
        assertEquals(info.trzbaMax, d.trzbaMax)
        listOf(null, "", "1;2", "x;ab;3;n.zip", "1;;3;n.zip", "1;ab;x;n.zip", "1;ab;3;").forEach {
            assertNull(OperaceZalohy.dekoduj(it), it)
        }
    }

    @Test
    fun ulozeniZalohyPripravaZapisKontrola() = testVm {
        val t = sestav()
        t.tok.zahaj(PrikazExportu.Zaloha, CilAkce.ULOZIT)
        // do potvrzení dialogu se nic nevolá
        assertTrue(t.j.zaloha.volani.isEmpty())
        t.tok.pokracuj()
        assertEquals(listOf("vytvor"), t.j.zaloha.volani)
        val vyber = assertIs<StavToku.VybratUmisteni>(t.tok.stav.value)
        assertEquals("pokladna_TEST_zaloha_20261219_1805_v1.zip", vyber.nazev)
        assertEquals("zip", priponaNazvu(vyber.nazev))
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        val hotovo = assertIs<StavToku.Hotovo>(t.tok.stav.value)
        assertEquals(VysledekToku.Ulozeno, hotovo.vysledek)
        assertEquals(PrikazExportu.Zaloha, hotovo.prikaz)
        assertEquals(listOf("vytvor", "zkontrolujUlozenou:1"), t.j.zaloha.volani)
        assertEquals(LIMIT_64_MIB, t.soubory.poslednLimit)
        assertFalse(t.tok.drziBajty)
        // žádný export CSV se nevolal
        assertTrue(t.j.export.volani.isEmpty())
    }

    @Test
    fun kazdaVetevVytvorProdukujeSvujText() = testVm {
        val ocekavane: List<Pair<ZalohaVysledek<VytvorenaZaloha>, ChybaToku>> = listOf(
            ZalohaVysledek.JenOvereni to ChybaToku.JenOvereni,
            ZalohaVysledek.Nepodporovano to ChybaToku.Nepodporovano,
            ZalohaVysledek.MaloMista(2_500_001) to ChybaToku.MaloMista(3),
            ZalohaVysledek.PrilisVelka to ChybaToku.ZalohaPrilisVelka,
            ZalohaVysledek.KontrolaSelhala to ChybaToku.ZalohaKontrola,
            ZalohaVysledek.DbNedostupna(ZdraviDb.OK) to ChybaToku.DbNedostupna,
            ZalohaVysledek.Chyba("X") to ChybaToku.Neocekavana,
        )
        for ((vstup, chyba) in ocekavane) {
            val t = sestav()
            t.j.zaloha.vytvorVysledek = vstup
            t.doVyberu()
            assertEquals(chyba, t.chyba(), vstup.toString())
            // chyba přípravy nikdy nespustí výběr ani zápis
            assertEquals(0, t.soubory.pocetZapisu)
        }
    }

    @Test
    fun kazdaVetevKontrolyAUlozeniNeniHotovo() = testVm {
        val ocekavane: List<Pair<ZalohaVysledek<Unit>, ChybaToku>> = listOf(
            ZalohaVysledek.Neshoda to ChybaToku.ZalohaNeshoda,
            // při kontrole uloženého souboru: „uložený soubor je pro ověření příliš velký“, ne chyba vytvoření
            ZalohaVysledek.PrilisVelka to ChybaToku.PrilisVelkyPriOvereni,
            ZalohaVysledek.KontrolaSelhala to ChybaToku.ZalohaKontrola,
            ZalohaVysledek.JenOvereni to ChybaToku.JenOvereni,
            ZalohaVysledek.Chyba("X") to ChybaToku.Neocekavana,
        )
        for ((vstup, chyba) in ocekavane) {
            val t = sestav()
            t.j.zaloha.kontrolaVysledek = vstup
            t.ulozDo()
            assertEquals(chyba, t.chyba(), vstup.toString())
        }
    }

    @Test
    fun vyjimkaZJadraNeshodiTokALogNemaUriOtiskAniNazev() = testVm {
        val log = mutableListOf<String>()
        val tajne = "content://com.google.android.apps.docs.storage/document/acc%40gmail.com/9876"
        val t = sestav(log = log)
        t.j.zaloha.vyjimka = IllegalStateException(tajne)
        t.doVyberu()
        assertEquals(ChybaToku.Neocekavana, t.chyba())

        // celý úspěšný tok a pak neshoda: v logu nesmí být otisk, název souboru ani cesta
        val u = sestav(log = log)
        u.j.zaloha.kontrolaVysledek = ZalohaVysledek.Neshoda
        u.ulozDo()
        val vsechno = log.joinToString("\n")
        assertTrue(vsechno.contains("IllegalStateException"), vsechno)
        listOf("content://", "gmail", "9876", "ab12", "pokladna_", ".zip", "/cache/").forEach {
            assertFalse(vsechno.contains(it), "log obsahuje '$it': $vsechno")
        }
    }

    @Test
    fun sdileniMaKartuAPotvrdiJenAno() = testVm {
        val t = sestav()
        t.j.zaloha.obsah = ByteArray(16 * 1024 * 1024)
        t.doVyberu(CilAkce.SDILET)
        val hotovo = assertIs<StavToku.Hotovo>(t.tok.stav.value)
        assertEquals(VysledekToku.Sdileno(ptatSe = true, velikostBajtu = 16L * 1024 * 1024), hotovo.vysledek)
        assertEquals(1, t.soubory.kopie.size)
        assertTrue(t.soubory.kopie.single().first.endsWith(".zip"))
        assertEquals(listOf("vytvor"), t.j.zaloha.volani)

        t.tok.potvrdSdileni(ano = true)
        assertEquals(StavToku.Klid, t.tok.stav.value)
        assertEquals(listOf("vytvor", "potvrdSdilenou:1"), t.j.zaloha.volani)
    }

    @Test
    fun sdileniNePotvrdiNic() = testVm {
        val t = sestav()
        t.doVyberu(CilAkce.SDILET)
        t.tok.potvrdSdileni(ano = false)
        assertEquals(StavToku.Klid, t.tok.stav.value)
        assertEquals(listOf("vytvor"), t.j.zaloha.volani)
    }

    @Test
    fun smrtProcesuVeVyberuVytvoriZalohuZnovuAKontrolaDostaneOtiskPosledniPripravy() = testVm {
        val handle = SavedStateHandle()
        val prvni = sestav(handle = handle)
        prvni.doVyberu()
        assertIs<StavToku.VybratUmisteni>(prvni.tok.stav.value)
        assertEquals(1, prvni.j.zaloha.pocetVytvoreni)

        // nový proces: záloha se vytvoří znovu (jiný snímek, jiný otisk) a kontrola se porovná s tím novým
        val druhy = sestav(handle = handle, j = FakeJadro().also { it.zaloha.pocetVytvoreni = 4 })
        assertIs<StavToku.VybratUmisteni>(druhy.tok.stav.value)
        assertEquals(5, druhy.j.zaloha.pocetVytvoreni)
        druhy.tok.launcherSpusten()
        druhy.tok.umisteniVybrano(soubor)
        assertIs<StavToku.Hotovo>(druhy.tok.stav.value)
        assertEquals(listOf("vytvor", "zkontrolujUlozenou:5"), druhy.j.zaloha.volani)
    }

    @Test
    fun obnovaVZapisujeJePrerusenoBezNovehoVytvoreni() = testVm {
        val handle = SavedStateHandle()
        val brana = CompletableDeferred<Unit>()
        val prvni = sestav(handle = handle, soubory = FakeSouboryExportu().apply { branaZapis = brana })
        prvni.ulozDo()
        assertEquals(StavToku.Zapisuje, prvni.tok.stav.value)

        val druhy = sestav(handle = handle)
        assertEquals(ChybaToku.Preruseno, druhy.chyba())
        assertEquals(0, druhy.j.zaloha.pocetVytvoreni)
        brana.complete(Unit)
    }
}
