@file:OptIn(JenProTesty::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Simulace `java.lang.OutOfMemoryError` v common kódu: tok pozná chybu podle `simpleName`. */
internal class OutOfMemoryError : Error()

class TokUlozeniTest {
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
        sdilet: (suspend (String) -> Unit)? = null,
    ): T {
        val sdilene = mutableListOf<String>()
        val logger = log?.let { Logger(StaticConfig(logWriterList = listOf(ZachytLogu(it))), "Test") }
        val tok = TokUlozeni(
            operace = OperaceExportuCore(FakeZdroj(j), logger, Dispatchers.Unconfined),
            soubory = soubory,
            vmScope = backgroundScope,
            aplikace = backgroundScope,
            handle = handle,
            sdilet = sdilet ?: { sdilene += it },
            logger = logger,
            io = Dispatchers.Unconfined,
        )
        return T(tok, j, soubory, handle, sdilene)
    }

    private val rocni = PrikazExportu.Rocni(2027, null)
    private val soubor = PlatformFile("x")

    /** Zahájí a potvrdí dialog; tok skončí ve `VybratUmisteni` (nebo v chybě). */
    private fun T.doVyberu(prikaz: PrikazExportu = rocni) {
        tok.zahaj(prikaz, CilAkce.ULOZIT)
        tok.pokracuj()
    }

    private fun T.ulozDo() {
        doVyberu()
        tok.launcherSpusten()
        tok.umisteniVybrano(soubor)
    }

    private fun T.chyba(): ChybaToku = assertIs<StavToku.Chyba>(tok.stav.value).chyba

    private fun T.vysledek(): VysledekToku = assertIs<StavToku.Hotovo>(tok.stav.value).vysledek

    // --- dialog je jediná autorizace ---

    @Test
    fun dialogBezPotvrzeniNevolaCoreAniLauncher() = testVm {
        val t = sestav()
        t.tok.zahaj(rocni, CilAkce.ULOZIT, odlozeneDb = 2)
        assertEquals(StavToku.PotvrditUdaje(rocni, CilAkce.ULOZIT, 2), t.tok.stav.value)
        assertTrue(t.j.export.volani.isEmpty())
        assertEquals(0, t.soubory.pocetZapisu)
        t.tok.zrusit()
        assertEquals(StavToku.Klid, t.tok.stav.value)
        // bez dialogu žádná akce nic neudělá
        t.tok.pokracuj()
        t.tok.umisteniVybrano(soubor)
        assertEquals(StavToku.Klid, t.tok.stav.value)
        assertTrue(t.j.export.volani.isEmpty())
    }

    // --- úplný roční export ---

    @Test
    fun rocniOverenoVsechnyKroky() = testVm {
        val t = sestav()
        t.doVyberu()
        assertEquals(listOf("zalozRocni:2027", "zapisRocni:11"), t.j.export.volani)
        val vyber = assertIs<StavToku.VybratUmisteni>(t.tok.stav.value)
        assertEquals("pokladna_TEST_2027_e11_v1.csv", vyber.nazev)
        assertFalse(vyber.spusteno)
        t.tok.launcherSpusten()
        assertTrue(assertIs<StavToku.VybratUmisteni>(t.tok.stav.value).spusteno)
        t.tok.umisteniVybrano(soubor)
        val hotovo = assertIs<StavToku.Hotovo>(t.tok.stav.value)
        assertEquals(VysledekToku.Overeno("3fa81c0e"), hotovo.vysledek)
        assertEquals(PrikazExportu.Rocni(2027, 11), hotovo.prikaz)
        assertEquals(listOf("zalozRocni:2027", "zapisRocni:11", "overUlozeny:11"), t.j.export.volani)
        assertTrue(t.j.export.obsah.contentEquals(t.j.export.overene.single()))
        assertEquals(LIMIT_64_MIB, t.soubory.poslednLimit)
        // stav po dokončení nic nedrží
        assertFalse(t.tok.drziBajty)
        assertEquals(null, t.handle.get<String>("export.faze"))
    }

    @Test
    fun existujiciExportNeZakladaNovy() = testVm {
        val t = sestav()
        t.doVyberu(PrikazExportu.Rocni(2027, 5))
        assertEquals(listOf("zapisRocni:5"), t.j.export.volani)
        assertIs<StavToku.VybratUmisteni>(t.tok.stav.value)
    }

    @Test
    fun zruseniVyberuVedeDoKlidu() = testVm {
        val t = sestav()
        t.doVyberu()
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(null)
        assertEquals(StavToku.Klid, t.tok.stav.value)
        assertTrue(t.tok.neulozeno.value)
        assertEquals(0, t.soubory.pocetZapisu)
        assertFalse(t.tok.drziBajty)
        assertEquals(null, t.handle.get<String>("export.faze"))
        t.tok.zavriNeulozeno()
        assertFalse(t.tok.neulozeno.value)
    }

    @Test
    fun chybaZapisuNectePrecti() = testVm {
        val t = sestav(soubory = FakeSouboryExportu().apply { zapisVysledek = VysledekSouboru.Chyba("IOException") })
        t.ulozDo()
        assertEquals(ChybaToku.Zapis, t.chyba())
        assertEquals(0, t.soubory.pocetPrecti)
        assertFalse(t.j.export.volani.any { it.startsWith("overUlozeny") })
    }

    @Test
    fun vyjimkaZapisuJeChybaZapisu() = testVm {
        val t = sestav(soubory = FakeSouboryExportu().apply { zapisVyjimka = IllegalStateException("x") })
        t.ulozDo()
        assertEquals(ChybaToku.Zapis, t.chyba())
        assertEquals(0, t.soubory.pocetPrecti)
    }

    @Test
    fun chybaCteniPoUspesnemZapisu() = testVm {
        val t = sestav(soubory = FakeSouboryExportu().apply { cteni = { CteniSouboru.Chyba("IOException") } })
        t.ulozDo()
        assertEquals(ChybaToku.Cteni, t.chyba())
        assertFalse(t.j.export.volani.any { it.startsWith("overUlozeny") })
    }

    @Test
    fun vetsiNez64MiBNevolaCore() = testVm {
        val t = sestav(soubory = FakeSouboryExportu().apply { cteni = { CteniSouboru.PrilisVelky } })
        t.ulozDo()
        assertEquals(ChybaToku.PrilisVelkyPriOvereni, t.chyba())
        assertFalse(t.j.export.volani.any { it.startsWith("overUlozeny") })
    }

    @Test
    fun nedostatekPametiPriCteniJePrilisVelky() = testVm {
        val t = sestav(soubory = FakeSouboryExportu().apply { cteni = { throw OutOfMemoryError() } })
        t.ulozDo()
        assertEquals(ChybaToku.PrilisVelkyPriOvereni, t.chyba())
    }

    @Test
    fun casovyLimitOvereni() = testVm {
        val brana = CompletableDeferred<CteniSouboru>()
        val t = sestav(soubory = FakeSouboryExportu().apply { cteni = { brana.await() } })
        t.ulozDo()
        assertEquals(StavToku.Overuje, t.tok.stav.value)
        advanceTimeBy(59.seconds)
        assertEquals(StavToku.Overuje, t.tok.stav.value)
        advanceTimeBy(2.seconds)
        assertEquals(ChybaToku.Vyprselo, t.chyba())
    }

    @Test
    fun bajtySeBehemOvereniNedrzi() = testVm {
        var drzel: Boolean? = null
        lateinit var t: T
        val soubory = FakeSouboryExportu().apply {
            cteni = {
                drzel = t.tok.drziBajty
                CteniSouboru.Ok(zapsane.last())
            }
        }
        t = sestav(soubory = soubory)
        t.ulozDo()
        assertEquals(false, drzel)
    }

    @Test
    fun neplatnyCilAIosStub() = testVm {
        val a = sestav(soubory = FakeSouboryExportu().apply { zapisVysledek = VysledekSouboru.NeplatnyCil })
        a.ulozDo()
        assertEquals(ChybaToku.NeplatnyCil, a.chyba())
        val ios = FakeSouboryExportu().apply { zapisVysledek = VysledekSouboru.Chyba(TYP_NEPODPOROVANO) }
        val b = sestav(soubory = ios)
        b.ulozDo()
        assertEquals(ChybaToku.Nepodporovano, b.chyba())
    }

    // --- neúplný export a uzávěrky ---

    @Test
    fun neuplnyExportSKontrolouDelkyNikdyNePotvrdiAniNeOveri() = testVm {
        val t = sestav()
        t.doVyberu(PrikazExportu.RocniNeuplny(2027))
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        assertEquals(VysledekToku.Ulozeno, t.vysledek())
        assertEquals(listOf("zapisRocniNeuplny:2027"), t.j.export.volani)
    }

    @Test
    fun neuplnyExportSNesedicimDelkou() = testVm {
        val delsi = FakeSouboryExportu().apply { cteni = { CteniSouboru.Ok(zapsane.last() + byteArrayOf(1)) } }
        val t = sestav(soubory = delsi)
        t.doVyberu(PrikazExportu.RocniNeuplny(2027))
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        assertEquals(ChybaToku.Zbytek, t.chyba())
        assertEquals(listOf("zapisRocniNeuplny:2027"), t.j.export.volani)
    }

    @Test
    fun uzaverkyUlozeniAKontrolaDelky() = testVm {
        val t = sestav()
        t.doVyberu(PrikazExportu.Uzaverky)
        assertEquals(
            "pokladna_TEST_uzaverky_zacatek_dosud_v1.csv",
            assertIs<StavToku.VybratUmisteni>(t.tok.stav.value).nazev,
        )
        t.tok.launcherSpusten()
        t.tok.umisteniVybrano(soubor)
        assertEquals(VysledekToku.Ulozeno, t.vysledek())
        assertEquals(listOf("zapisUzaverky"), t.j.export.volani)
    }

    // --- každá větev ExportVysledek ---

    @Test
    fun zalozRocniKazdaVetev() = testVm {
        val prekazky = setOf(PrekazkaUplnosti.NEPOTVRZENE_TRZBY)
        val ocekavane: List<Pair<ExportVysledek<*>, ChybaToku>> = listOf(
            ExportVysledek.Neexistuje to ChybaToku.Neexistuje,
            ExportVysledek.NeniUplny(prekazky) to ChybaToku.NeniUplny(prekazky),
            ExportVysledek.Zastaraly to ChybaToku.Zastaraly,
            ExportVysledek.NeplatneObdobi to ChybaToku.ChybaProgramu,
            ExportVysledek.PrilisVelky to ChybaToku.PrilisVelky,
            ExportVysledek.NekonzistentniExport to ChybaToku.ObsahSeZmenil,
            ExportVysledek.NekonzistentniRada(2027, 3) to ChybaToku.NekonzistentniRada(2027, 3),
            ExportVysledek.NekonzistentniData(9) to ChybaToku.NekonzistentniData,
            ExportVysledek.ChybaZapisu to ChybaToku.Priprava,
            ExportVysledek.JenOvereni to ChybaToku.JenOvereni,
            ExportVysledek.NeverohodnyCas to ChybaToku.NeverohodnyCas,
            ExportVysledek.DbNedostupna(ZdraviDb.OK) to ChybaToku.DbNedostupna,
            ExportVysledek.Chyba("X") to ChybaToku.Neocekavana,
        )
        for ((vstup, chyba) in ocekavane) {
            val t = sestav()
            @Suppress("UNCHECKED_CAST")
            t.j.export.zalozVysledek = vstup as ExportVysledek<ExportInfo>
            t.doVyberu()
            assertEquals(chyba, t.chyba(), vstup.toString())
            // chyba přípravy nikdy nespustí launcher ani zápis
            assertEquals(0, t.soubory.pocetZapisu)
            assertFalse(t.j.export.volani.any { it.startsWith("zapisRocni") })
        }
    }

    @Test
    fun zapisRocniKazdaChybovaVetev() = testVm {
        val ocekavane: List<Pair<ExportVysledek<*>, ChybaToku>> = listOf(
            ExportVysledek.Neexistuje to ChybaToku.Neexistuje,
            ExportVysledek.Zastaraly to ChybaToku.Zastaraly,
            ExportVysledek.NekonzistentniExport to ChybaToku.ObsahSeZmenil,
            ExportVysledek.PrilisVelky to ChybaToku.PrilisVelky,
            ExportVysledek.NekonzistentniRada(2027, 1) to ChybaToku.NekonzistentniRada(2027, 1),
            ExportVysledek.NekonzistentniData(9) to ChybaToku.NekonzistentniData,
            ExportVysledek.ChybaZapisu to ChybaToku.Priprava,
            ExportVysledek.JenOvereni to ChybaToku.JenOvereni,
            ExportVysledek.DbNedostupna(ZdraviDb.OK) to ChybaToku.DbNedostupna,
            ExportVysledek.Chyba("X") to ChybaToku.Neocekavana,
        )
        for ((vstup, chyba) in ocekavane) {
            val t = sestav()
            @Suppress("UNCHECKED_CAST")
            t.j.export.zapisVysledek = vstup as ExportVysledek<ExportInfo>
            t.doVyberu(PrikazExportu.Rocni(2027, 5))
            assertEquals(chyba, t.chyba(), vstup.toString())
            assertEquals(0, t.soubory.pocetZapisu)
        }
    }

    @Test
    fun overUlozenyKazdaChybovaVetev() = testVm {
        val ocekavane: List<Pair<ExportVysledek<*>, ChybaToku>> = listOf(
            ExportVysledek.NekonzistentniExport to ChybaToku.UlozenyNeodpovida,
            ExportVysledek.PrilisVelky to ChybaToku.PrilisVelkyPriOvereni,
            ExportVysledek.Zastaraly to ChybaToku.Zastaraly,
            ExportVysledek.Neexistuje to ChybaToku.Neexistuje,
            ExportVysledek.JenOvereni to ChybaToku.JenOvereni,
            ExportVysledek.DbNedostupna(ZdraviDb.OK) to ChybaToku.DbNedostupna,
            ExportVysledek.Chyba("X") to ChybaToku.Neocekavana,
        )
        for ((vstup, chyba) in ocekavane) {
            val t = sestav()
            @Suppress("UNCHECKED_CAST")
            t.j.export.overVysledek = vstup as ExportVysledek<ExportInfo>
            t.ulozDo()
            assertEquals(chyba, t.chyba(), vstup.toString())
        }
    }

    @Test
    fun jenOvereniLauncherSeNespusti() = testVm {
        val t = sestav()
        t.j.export.zalozVysledek = ExportVysledek.JenOvereni
        val videne = mutableListOf<StavToku>()
        val job = backgroundScope.launch { t.tok.stav.collect { videne += it } }
        t.doVyberu()
        assertEquals(ChybaToku.JenOvereni, t.chyba())
        assertTrue(videne.none { it is StavToku.VybratUmisteni })
        job.cancel()
    }

    @Test
    fun vyjimkaZCoreNeshodiTok() = testVm {
        val t = sestav()
        t.j.export.vyjimka = IllegalStateException("tajne")
        t.doVyberu()
        assertEquals(ChybaToku.Neocekavana, t.chyba())
    }

    // --- smrt procesu ---

    @Test
    fun smrtProcesuVeVyberuUmisteniGenerujeZnovuSeStejnymId() = testVm {
        val handle = SavedStateHandle()
        val prvni = sestav(handle = handle)
        prvni.doVyberu()
        assertIs<StavToku.VybratUmisteni>(prvni.tok.stav.value)
        assertEquals("zalozRocni:2027", prvni.j.export.volani.first())

        // nový proces: nová instance nad stejným handle; launcher výsledek přijde do nové instance
        val druhy = sestav(handle = handle)
        assertIs<StavToku.VybratUmisteni>(druhy.tok.stav.value)
        assertEquals(listOf("zapisRocni:11"), druhy.j.export.volani)
        druhy.tok.launcherSpusten()
        druhy.tok.umisteniVybrano(soubor)
        assertEquals(VysledekToku.Overeno("3fa81c0e"), assertIs<StavToku.Hotovo>(druhy.tok.stav.value).vysledek)
    }

    @Test
    fun obnovaVeZapisujeJePreruseno() = testVm {
        val handle = SavedStateHandle()
        val brana = CompletableDeferred<Unit>()
        val prvni = sestav(handle = handle, soubory = FakeSouboryExportu().apply { branaZapis = brana })
        prvni.ulozDo()
        assertEquals(StavToku.Zapisuje, prvni.tok.stav.value)

        val druhy = sestav(handle = handle)
        assertEquals(StavToku.Chyba(ChybaToku.Preruseno, PrikazExportu.Rocni(2027, 11)), druhy.tok.stav.value)
        // zápis ani launcher se neopakují, core se nevolá
        assertEquals(0, druhy.soubory.pocetZapisu)
        assertTrue(druhy.j.export.volani.isEmpty())
        // a stav se neobnovuje podruhé
        assertEquals(null, handle.get<String>("export.faze"))
        brana.complete(Unit)
    }

    @Test
    fun obnovaVOverujeJePreruseno() = testVm {
        val handle = SavedStateHandle()
        val brana = CompletableDeferred<CteniSouboru>()
        val prvni = sestav(handle = handle, soubory = FakeSouboryExportu().apply { cteni = { brana.await() } })
        prvni.ulozDo()
        assertEquals(StavToku.Overuje, prvni.tok.stav.value)
        val druhy = sestav(handle = handle)
        assertEquals(ChybaToku.Preruseno, druhy.chyba())
        assertEquals(0, druhy.soubory.pocetZapisu)
        assertEquals(0, druhy.soubory.pocetPrecti)
        assertTrue(druhy.j.export.volani.isEmpty())
    }

    // --- sdílení ---

    @Test
    fun sdileniRocnihoJeTrvalaKartaAPotvrdiJenAno() = testVm {
        val handle = SavedStateHandle()
        val t = sestav(handle = handle)
        t.tok.zahaj(rocni, CilAkce.SDILET)
        // do potvrzení dialogu se nic nevolá
        assertTrue(t.j.export.volani.isEmpty())
        t.tok.pokracuj()
        assertEquals(VysledekToku.Sdileno(ptatSe = true), t.vysledek())
        assertEquals(1, t.soubory.kopie.size)
        assertEquals(listOf("/cache/export-csv/" + t.soubory.kopie.single().first), t.sdilene)
        assertFalse(t.j.export.volani.any { it.startsWith("potvrd") || it.startsWith("overUlozeny") })
        assertFalse(t.tok.drziBajty)

        // přežije smrt procesu
        val po = sestav(handle = handle)
        assertEquals(VysledekToku.Sdileno(ptatSe = true), po.vysledek())
        po.tok.potvrdSdileni(ano = true)
        assertEquals(StavToku.Klid, po.tok.stav.value)
        assertEquals(listOf("potvrd:11"), po.j.export.volani)
        assertEquals(null, handle.get<String>("export.faze"))
    }

    @Test
    fun sdileniNePotvrdiNic() = testVm {
        val t = sestav()
        t.tok.zahaj(rocni, CilAkce.SDILET)
        t.tok.pokracuj()
        t.tok.potvrdSdileni(ano = false)
        assertEquals(StavToku.Klid, t.tok.stav.value)
        assertFalse(t.j.export.volani.any { it.startsWith("potvrd") })
    }

    @Test
    fun sdileniNeuplnehoAUzaverekNemaKartuANepotvrzuje() = testVm {
        for (p in listOf(PrikazExportu.RocniNeuplny(2027), PrikazExportu.Uzaverky)) {
            val t = sestav()
            t.tok.zahaj(p, CilAkce.SDILET)
            t.tok.pokracuj()
            assertEquals(VysledekToku.Sdileno(ptatSe = false), t.vysledek())
            assertFalse(t.j.export.volani.any { it.startsWith("potvrd") || it.startsWith("overUlozeny") })
            assertEquals(null, t.handle.get<String>("export.faze"))
        }
    }

    @Test
    fun selhaniKopieASdileni() = testVm {
        val a = sestav(soubory = FakeSouboryExportu().apply { kopieVysledek = VysledekSouboru.NeplatnyNazev })
        a.tok.zahaj(rocni, CilAkce.SDILET)
        a.tok.pokracuj()
        assertEquals(ChybaToku.NeplatnyNazev, a.chyba())

        val b = sestav(sdilet = { throw IllegalStateException("content://secret") })
        b.tok.zahaj(rocni, CilAkce.SDILET)
        b.tok.pokracuj()
        assertEquals(ChybaToku.SdileniSelhalo, b.chyba())
    }

    // --- log ---

    @Test
    fun logBezUriCestACastek() = testVm {
        val log = mutableListOf<String>()
        val tajne = "content://com.google.android.apps.docs.storage/document/acc%40gmail.com/9876"
        val t = sestav(
            log = log,
            soubory = FakeSouboryExportu().apply { zapisVyjimka = IllegalStateException(tajne) },
        )
        t.ulozDo()
        assertEquals(ChybaToku.Zapis, t.chyba())
        val s = sestav(log = log, sdilet = { throw IllegalStateException(tajne) })
        s.tok.zahaj(rocni, CilAkce.SDILET)
        s.tok.pokracuj()
        val cteniSVyjimkou = FakeSouboryExportu().apply { cteni = { throw IllegalStateException(tajne) } }
        val o = sestav(log = log, soubory = cteniSVyjimkou)
        o.ulozDo()
        val vsechno = log.joinToString("\n")
        assertTrue(vsechno.contains("IllegalStateException"), vsechno)
        listOf("content://", "gmail", "9876", "/cache/", "pokladna_", ".csv").forEach {
            assertFalse(vsechno.contains(it), "log obsahuje '$it': $vsechno")
        }
    }
}
