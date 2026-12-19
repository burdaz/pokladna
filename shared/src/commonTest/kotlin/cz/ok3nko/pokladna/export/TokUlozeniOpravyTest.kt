@file:OptIn(JenProTesty::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Opravy po review (docs/40 EX1a): obnova výběru, limit nad blokujícím čtením, držení bajtů, E4–E7. */
class TokUlozeniOpravyTest {
    /** Simulace `java.lang.OutOfMemoryError` v common kódu (pozná se podle `simpleName`). */
    private class OutOfMemoryError : Error()

    private class T(
        val tok: TokUlozeni,
        val operace: FakeOperaceExportu,
        val soubory: FakeSouboryExportu,
        val handle: SavedStateHandle,
        val sdilene: MutableList<String>,
    )

    private fun TestScope.sestav(
        handle: SavedStateHandle = SavedStateHandle(),
        operace: FakeOperaceExportu = FakeOperaceExportu(),
        soubory: FakeSouboryExportu = FakeSouboryExportu(),
    ): T {
        val sdilene = mutableListOf<String>()
        val tok = TokUlozeni(
            operace = operace,
            soubory = soubory,
            vmScope = backgroundScope,
            aplikace = backgroundScope,
            handle = handle,
            sdilet = { sdilene += it },
            io = Dispatchers.Unconfined,
        )
        return T(tok, operace, soubory, handle, sdilene)
    }

    private val rocni = PrikazExportu.Rocni(2027, null)
    private val soubor = PlatformFile("x")

    private fun T.doVyberu(prikaz: PrikazExportu = rocni) {
        tok.zahaj(prikaz, CilAkce.ULOZIT)
        tok.pokracuj()
    }

    // --- 1. obnova ve výběru ---

    @Test
    fun vysledekVyberuDorucenyBehemPripravyPoObnoveSePouzijePoNi() = testVm {
        val handle = SavedStateHandle()
        val prvni = sestav(handle = handle)
        prvni.doVyberu()
        prvni.tok.launcherSpusten()
        assertTrue(assertIs<StavToku.VybratUmisteni>(prvni.tok.stav.value).spusteno)

        val brana = CompletableDeferred<Unit>()
        val druhy = sestav(handle = handle, operace = FakeOperaceExportu().apply { branaPripravy = brana })
        assertEquals(StavToku.Pripravuje, druhy.tok.stav.value)
        // výsledek systémového výběru přijde dřív, než je obsah znovu připravený
        druhy.tok.umisteniVybrano(soubor)
        assertEquals(StavToku.Pripravuje, druhy.tok.stav.value)
        assertEquals(0, druhy.soubory.pocetZapisu)

        brana.complete(Unit)
        assertIs<StavToku.Hotovo>(druhy.tok.stav.value)
        assertEquals(1, druhy.soubory.pocetZapisu)
    }

    @Test
    fun zruseniDorucenePoObnoveVedeDoKlidu() = testVm {
        val handle = SavedStateHandle()
        sestav(handle = handle).doVyberu()
        val brana = CompletableDeferred<Unit>()
        val druhy = sestav(handle = handle, operace = FakeOperaceExportu().apply { branaPripravy = brana })
        druhy.tok.umisteniVybrano(null)
        brana.complete(Unit)
        assertEquals(StavToku.Klid, druhy.tok.stav.value)
        assertTrue(druhy.tok.neulozeno.value)
        assertEquals(0, druhy.soubory.pocetZapisu)
    }

    @Test
    fun spustenyVyberSeAutomatickyNespustiAJdeZnovuTlacitkem() = testVm {
        val handle = SavedStateHandle()
        val prvni = sestav(handle = handle)
        prvni.doVyberu()
        prvni.tok.launcherSpusten()

        val druhy = sestav(handle = handle)
        val s = assertIs<StavToku.VybratUmisteni>(druhy.tok.stav.value)
        assertTrue(s.spusteno) // UI ho znovu nespustí
        druhy.tok.znovuVybrat()
        assertFalse(assertIs<StavToku.VybratUmisteni>(druhy.tok.stav.value).spusteno)

        // výběr, který ještě nebyl spuštěn, zůstane k automatickému spuštění
        val treti = sestav(handle = SavedStateHandle())
        treti.doVyberu()
        assertFalse(assertIs<StavToku.VybratUmisteni>(treti.tok.stav.value).spusteno)
    }

    // --- 2. limit nad blokujícím čtením ---

    @Test
    fun limitZabereIKdyzCteniNejdeZrusitAPozdniVysledekSeZahodi() = testVm {
        val brana = CompletableDeferred<CteniSouboru>()
        val soubory = FakeSouboryExportu().apply {
            // blokující čtení, které zrušení neovlivní
            cteni = { withContext(NonCancellable) { brana.await() } }
        }
        val t = sestav(soubory = soubory)
        t.doVyberu()
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        assertEquals(StavToku.Overuje, t.tok.stav.value)
        advanceTimeBy(61.seconds)
        assertEquals(ChybaToku.Vyprselo, assertIs<StavToku.Chyba>(t.tok.stav.value).chyba)
        // pozdní výsledek čtení stav nezmění ani nezavolá kontrolu
        brana.complete(CteniSouboru.Ok(byteArrayOf(1, 2, 3)))
        assertEquals(ChybaToku.Vyprselo, assertIs<StavToku.Chyba>(t.tok.stav.value).chyba)
        assertTrue(t.operace.kontrolaStavy.isEmpty())
    }

    @Test
    fun vyjimkaZeCteniSeNepropagujeDoScope() = testVm {
        val t = sestav(soubory = FakeSouboryExportu().apply { cteni = { error("boom") } })
        t.doVyberu()
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        assertEquals(ChybaToku.Cteni, assertIs<StavToku.Chyba>(t.tok.stav.value).chyba)
    }

    // --- 3. bajty ---

    @Test
    fun poZapisuBajtyNedrziNikdoAniBehemZapisu() = testVm {
        val brana = CompletableDeferred<Unit>()
        val t = sestav(soubory = FakeSouboryExportu().apply { branaZapis = brana })
        t.doVyberu()
        assertTrue(t.tok.drziBajty)
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        assertEquals(StavToku.Zapisuje, t.tok.stav.value)
        assertFalse(t.tok.drziBajty)
        brana.complete(Unit)
    }

    // --- 5. E4/E6/E7: stav přípravy ---

    @Test
    fun poObnoveJeKontrolaSeStavemPosledniPripravy() = testVm {
        val handle = SavedStateHandle()
        val prvni = sestav(handle = handle)
        prvni.doVyberu()
        assertEquals(listOf<String?>(null), prvni.operace.predchoziStavy)

        // obnova: příprava dostane stav 1. přípravy a dá nový; kontrola musí dostat ten nový
        val druhy = sestav(handle = handle, operace = FakeOperaceExportu().apply { pocetPriprav = 5 })
        assertEquals(listOf<String?>("priprava1"), druhy.operace.predchoziStavy)
        druhy.tok.launcherSpusten()
        druhy.tok.umisteniVybrano(soubor)
        assertEquals(listOf<String?>("priprava6"), druhy.operace.kontrolaStavy)
    }

    @Test
    fun potvrzeniSdileniDostaneStavPosledniPripravy() = testVm {
        val handle = SavedStateHandle()
        sestav(handle = handle).apply {
            tok.zahaj(rocni, CilAkce.SDILET)
            tok.pokracuj()
        }
        val po = sestav(handle = handle)
        po.tok.potvrdSdileni(ano = true)
        assertEquals(listOf<String?>("priprava1"), po.operace.potvrdStavy)
    }

    // --- 6. a 7. příkaz ve výsledcích, opakování ---

    @Test
    fun hotovoAChybaNesouPrikazACil() = testVm {
        val t = sestav()
        t.doVyberu()
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        assertEquals(PrikazExportu.Rocni(2027, 11), assertIs<StavToku.Hotovo>(t.tok.stav.value).prikaz)

        val selhani = FakeOperaceExportu().apply { pripravaVysledek = VysledekPripravy.Chyba(ChybaToku.Priprava) }
        val chyba = sestav(operace = selhani)
        chyba.tok.zahaj(rocni, CilAkce.SDILET)
        chyba.tok.pokracuj()
        val s = assertIs<StavToku.Chyba>(chyba.tok.stav.value)
        assertEquals(rocni, s.prikaz)
        assertEquals(CilAkce.SDILET, s.cil)
    }

    @Test
    fun zkusitZnovuZopakujePuvodniAkci() = testVm {
        val selhani = FakeOperaceExportu().apply { pripravaVysledek = VysledekPripravy.Chyba(ChybaToku.Priprava) }
        val t = sestav(operace = selhani)
        t.tok.zahaj(rocni, CilAkce.SDILET)
        t.tok.pokracuj()
        t.tok.zkusitZnovu()
        val d = assertIs<StavToku.PotvrditUdaje>(t.tok.stav.value)
        assertEquals(CilAkce.SDILET, d.cil)
        assertEquals(rocni, d.prikaz)
    }

    @Test
    fun idZalozenehoExportuPrezijeChybuAOpakovaniNezalozyDalsi() = testVm {
        val j = FakeJadro()
        j.export.zapisVysledek = ExportVysledek.ChybaZapisu
        val zdroj = FakeZdroj(j)
        val operace = OperaceExportuCore(zdroj, generovani = Dispatchers.Unconfined)
        val tok = TokUlozeni(
            operace,
            FakeSouboryExportu(),
            backgroundScope,
            backgroundScope,
            SavedStateHandle(),
            {},
            io = Dispatchers.Unconfined,
        )
        tok.zahaj(rocni, CilAkce.ULOZIT)
        tok.pokracuj()
        val chyba = assertIs<StavToku.Chyba>(tok.stav.value)
        assertEquals(PrikazExportu.Rocni(2027, 11), chyba.prikaz)
        // opakování: stejné id, žádné další zalozRocni
        j.export.zapisVysledek = null
        tok.zkusitZnovu()
        tok.pokracuj()
        assertEquals(1, j.export.volani.count { it.startsWith("zalozRocni") })
        assertEquals(2, j.export.volani.count { it == "zapisRocni:11" })
        assertIs<StavToku.VybratUmisteni>(tok.stav.value)
    }

    @Test
    fun nedostatekPametiPriPripraveJePrilisVelky() = testVm {
        val j = FakeJadro()
        j.export.vyjimka = OutOfMemoryError()
        val operace = OperaceExportuCore(FakeZdroj(j), generovani = Dispatchers.Unconfined)
        val v = operace.priprav(rocni, null)
        assertEquals(VysledekPripravy.Chyba(ChybaToku.PrilisVelky), v)
    }

    // --- 4. a 8. karta po sdílení ---

    @Test
    fun neuspesnePotvrzeniNechaKartu() = testVm {
        val operace = FakeOperaceExportu().apply { potvrdVysledek = ChybaToku.DbNedostupna }
        val t = sestav(operace = operace)
        t.tok.zahaj(rocni, CilAkce.SDILET)
        t.tok.pokracuj()
        val karta = t.tok.stav.value
        t.tok.potvrdSdileni(ano = true)
        assertEquals(karta, t.tok.stav.value)
        // jde odpovědět znovu
        operace.potvrdVysledek = null
        t.tok.potvrdSdileni(ano = true)
        assertEquals(StavToku.Klid, t.tok.stav.value)
        assertEquals(2, operace.potvrzeno)
    }

    @Test
    fun kartaUvadiRokAZruseniJineAkceJiObnovi() = testVm {
        val handle = SavedStateHandle()
        val t = sestav(handle = handle)
        t.tok.zahaj(rocni, CilAkce.SDILET)
        t.tok.pokracuj()
        val karta = assertIs<StavToku.Hotovo>(t.tok.stav.value)
        assertEquals(2027, karta.prikaz?.rokNeboNull())

        // jiná akce: dialog, jeho zrušení vrátí kartu
        t.tok.zahaj(PrikazExportu.RocniNeuplny(2026), CilAkce.ULOZIT)
        assertIs<StavToku.PotvrditUdaje>(t.tok.stav.value)
        t.tok.zrusit()
        assertEquals(karta, t.tok.stav.value)

        // zrušený systémový výběr jiné akce ji také vrátí (včetně zápisu do SavedStateHandle)
        t.tok.zahaj(PrikazExportu.RocniNeuplny(2026), CilAkce.ULOZIT)
        t.tok.pokracuj()
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(null)
        assertEquals(karta, t.tok.stav.value)
        val po = sestav(handle = handle)
        assertEquals(karta.vysledek, assertIs<StavToku.Hotovo>(po.tok.stav.value).vysledek)
    }
}
