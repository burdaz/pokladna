@file:OptIn(JenProTesty::class, ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Kdy tok smí říct „ověřeno“ nebo „potvrzeno“ (docs/40 kap. 4.2–4.8; podklad pro pozdější mazání roku). `overUlozeny`
 * tu porovnává bajty jako `core` ([cz.ok3nko.pokladna.jadro.FakeExport.overujObsah]), obrazovka a aplikace mají
 * oddělený scope.
 */
class TokUlozeniOvereniTest {
    private class T(
        val tok: TokUlozeni,
        val j: FakeJadro,
        val zdroj: FakeZdroj,
        val soubory: FakeSouboryExportu,
        val handle: SavedStateHandle,
        val obrazovka: CoroutineScope,
        val sdilene: MutableList<String>,
    )

    private fun TestScope.sestav(
        handle: SavedStateHandle = SavedStateHandle(),
        soubory: FakeSouboryExportu = FakeSouboryExportu(),
        sdilet: (suspend (String) -> Unit)? = null,
        bezici: BeziciExporty = BeziciExporty(),
        priprav: FakeJadro.() -> Unit = {},
    ): T {
        val j = FakeJadro()
        j.export.overujObsah = true
        j.priprav()
        val zdroj = FakeZdroj(j)
        val sdilene = mutableListOf<String>()
        val obrazovka = CoroutineScope(Dispatchers.Main + Job())
        val tok = TokUlozeni(
            operace = OperaceExportuCore(zdroj, null, Dispatchers.Unconfined),
            soubory = soubory,
            vmScope = obrazovka,
            aplikace = backgroundScope,
            handle = handle,
            sdilet = sdilet ?: { sdilene += it },
            io = Dispatchers.Unconfined,
            bezici = bezici,
        )
        return T(tok, j, zdroj, soubory, handle, obrazovka, sdilene)
    }

    private val rocni = PrikazExportu.Rocni(2027, null)
    private val soubor = PlatformFile("x")

    private fun T.uloz(prikaz: PrikazExportu = rocni) {
        tok.zahaj(prikaz, CilAkce.ULOZIT)
        tok.pokracuj()
        tok.launcherSpusten()
        tok.umisteniVybrano(soubor)
    }

    private fun T.sdilej(prikaz: PrikazExportu = rocni) {
        tok.zahaj(prikaz, CilAkce.SDILET)
        tok.pokracuj()
    }

    private fun T.chyba(): ChybaToku = assertIs<StavToku.Chyba>(tok.stav.value).chyba

    private fun T.volani(predpona: String) = j.export.volani.count { it.startsWith(predpona) }

    /** Přečtený obsah, který se od zapsaného liší: zbytek, uříznutí, prázdný soubor, jediný změněný bajt. */
    private val porusene: Map<String, (ByteArray) -> ByteArray> = mapOf(
        "zbytek" to { it + byteArrayOf(7, 7) },
        "uriznuty" to { it.copyOf(it.size - 1) },
        "prazdny" to { ByteArray(0) },
        "zmeneny bajt" to { b -> b.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() } },
    )

    private fun cteniSUpravou(uprava: (ByteArray) -> ByteArray) = FakeSouboryExportu().apply {
        cteni = { CteniSouboru.Ok(uprava(zapsane.last())) }
    }

    // --- ověření rozhoduje skutečně přečtený obsah ---

    @Test
    fun rocniJeOverenyJenSeShodnymPrectenymObsahem() = testVm {
        val ok = sestav()
        ok.uloz()
        assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(ok.tok.stav.value).vysledek)

        for ((nazev, uprava) in porusene) {
            val t = sestav(soubory = cteniSUpravou(uprava))
            t.uloz()
            assertEquals(ChybaToku.UlozenyNeodpovida, t.chyba(), nazev)
            // `core` dostalo přečtené bajty, ne zapsané
            assertTrue(t.j.export.overene.single().contentEquals(uprava(t.soubory.zapsane.single())), nazev)
        }
    }

    @Test
    fun exportBezZaznamuHlidaDelkuObemaSmery() = testVm {
        for (prikaz in listOf(PrikazExportu.RocniNeuplny(2027), PrikazExportu.Uzaverky)) {
            for (nazev in listOf("zbytek", "uriznuty", "prazdny")) {
                val t = sestav(soubory = cteniSUpravou(porusene.getValue(nazev)))
                t.uloz(prikaz)
                assertEquals(ChybaToku.Zbytek, t.chyba(), "$prikaz $nazev")
                assertEquals(0, t.volani("overUlozeny") + t.volani("potvrd"))
            }
        }
    }

    @Test
    fun selhaniOvereniVCoreNikdyNeniHotovo() = testVm {
        val pamet = sestav { export.vyjimkaPotvrzeni = OutOfMemoryError() }
        pamet.uloz()
        assertEquals(ChybaToku.PrilisVelkyPriOvereni, pamet.chyba())

        val vyjimka = sestav { export.vyjimkaPotvrzeni = IllegalStateException("x") }
        vyjimka.uloz()
        assertEquals(ChybaToku.Neocekavana, vyjimka.chyba())
    }

    @Test
    fun zavreniDbPredOverenimJeChyba() = testVm {
        lateinit var t: T
        val soubory = FakeSouboryExportu().apply {
            cteni = {
                t.zdroj.stavFlow.value = StavJadra.Neotevreno
                CteniSouboru.Ok(zapsane.last())
            }
        }
        t = sestav(soubory = soubory)
        t.uloz()
        assertEquals(ChybaToku.DbNedostupna, t.chyba())
        assertEquals(0, t.volani("overUlozeny"))
    }

    @Test
    fun odmitnuteCteniNevolaCore() = testVm {
        val ocekavane = mapOf(
            CteniSouboru.NeplatnyCil to ChybaToku.NeplatnyCil,
            CteniSouboru.Chyba(TYP_NEPODPOROVANO) to ChybaToku.Nepodporovano,
            CteniSouboru.Chyba("SecurityException") to ChybaToku.Cteni,
        )
        for ((vysledek, chyba) in ocekavane) {
            val t = sestav(soubory = FakeSouboryExportu().apply { cteni = { vysledek } })
            t.uloz()
            assertEquals(chyba, t.chyba())
            assertEquals(0, t.volani("overUlozeny"))
        }
    }

    /** Limit 60 s platí i pro výpočet otisku v `core`, nejen pro čtení souboru. */
    @Test
    fun casovyLimitPlatiIProOvereniVCore() = testVm {
        val t = sestav { export.branaPotvrzeni = CompletableDeferred() }
        t.uloz()
        assertEquals(1, t.volani("overUlozeny"))
        advanceTimeBy(61.seconds)
        assertEquals(ChybaToku.Vyprselo, t.chyba())
        // dobíhající `core` už výsledek nezmění
        t.j.export.branaPotvrzeni?.complete(Unit)
        advanceTimeBy(1.seconds)
        assertEquals(ChybaToku.Vyprselo, t.chyba())
    }

    // --- životní cyklus ---

    @Test
    fun odchodZObrazovkyZapisAniOvereniNezrusi() = testVm {
        val brana = CompletableDeferred<Unit>()
        val t = sestav(soubory = FakeSouboryExportu().apply { branaZapis = brana })
        t.uloz()
        assertEquals(StavToku.Zapisuje, t.tok.stav.value)
        t.obrazovka.cancel()
        brana.complete(Unit)
        assertEquals(1, t.volani("overUlozeny"))
        assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(t.tok.stav.value).vysledek)
    }

    @Test
    fun zruseneSdileniPriOdchoduNenechaKartu() = testVm {
        val t = sestav(sdilet = { awaitCancellation() })
        t.sdilej()
        assertEquals(StavToku.Pripravuje, t.tok.stav.value)
        t.obrazovka.cancel()
        // nové otevření obrazovky: nic se nesdílelo, karta „Uložili jste…“ se neptá
        val po = sestav(handle = t.handle)
        assertEquals(StavToku.Klid, po.tok.stav.value)
        po.tok.potvrdSdileni(ano = true)
        assertTrue(po.j.export.volani.isEmpty())
    }

    @Test
    fun porusenyUlozenyStavVedeDoKliduBezVolani() = testVm {
        val stavy = listOf(
            mapOf("export.prikaz" to "R:2027:11"),
            mapOf("export.prikaz" to "R:2027:11", "export.faze" to "OVERENO"),
            mapOf("export.prikaz" to "R:x:11", "export.faze" to "SDILENO_ANO"),
            mapOf("export.faze" to "SDILENO_ANO"),
        )
        for (s in stavy) {
            val t = sestav(handle = SavedStateHandle(s))
            assertEquals(StavToku.Klid, t.tok.stav.value, s.toString())
            t.tok.potvrdSdileni(ano = true)
            assertTrue(t.j.export.volani.isEmpty(), s.toString())
            assertTrue(t.handle.keys().isEmpty(), s.toString())
        }
    }

    @Test
    fun ulozenyStavNeseJenPrikazAFazi() = testVm {
        val brana = CompletableDeferred<CteniSouboru>()
        val t = sestav(soubory = FakeSouboryExportu().apply { cteni = { brana.await() } })
        t.uloz()
        assertEquals(StavToku.Overuje, t.tok.stav.value)
        val ulozene = t.handle.keys().associateWith { t.handle.get<Any?>(it) }
        // jen příkaz, fáze, stav přípravy a příznak spuštěného výběru; žádné URI, cesty ani bajty
        val ocekavane = mapOf(
            "export.prikaz" to "R:2027:11",
            "export.faze" to "OVERUJE",
            "export.stav" to null,
            "export.spusteno" to "1",
        )
        assertEquals(ocekavane, ulozene)
    }

    @Test
    fun neuplnyPoSmrtiProcesuSeVygenerujeZnovuAZkontroluje() = testVm {
        val prvni = sestav()
        prvni.tok.zahaj(PrikazExportu.RocniNeuplny(2027), CilAkce.ULOZIT)
        prvni.tok.pokracuj()
        // po obnově smí být obsah jiný (přibyla tržba): délka se bere z nového zápisu
        val druhy = sestav(handle = prvni.handle) { export.obsah = "a;b\n1;2\n3;4\n".encodeToByteArray() }
        druhy.tok.launcherSpusten()
        druhy.tok.umisteniVybrano(soubor)
        assertEquals(VysledekToku.Ulozeno, assertIs<StavToku.Hotovo>(druhy.tok.stav.value).vysledek)
        assertEquals(listOf("zapisRocniNeuplny:2027"), druhy.j.export.volani)
        assertEquals(12, druhy.soubory.zapsane.single().size)
    }

    // --- dvojí akce ---

    @Test
    fun dvojiStiskAPrekryvSeNeprovede() = testVm {
        val priprava = CompletableDeferred<Unit>()
        val zapis = CompletableDeferred<Unit>()
        val soubory = FakeSouboryExportu().apply { branaZapis = zapis }
        val t = sestav(soubory = soubory) { export.branaZapisRocni = priprava }
        t.tok.zahaj(rocni, CilAkce.ULOZIT)
        t.tok.pokracuj()
        t.tok.pokracuj()
        t.tok.zahaj(PrikazExportu.RocniNeuplny(2026), CilAkce.ULOZIT)
        assertEquals(StavToku.Pripravuje, t.tok.stav.value)
        priprava.complete(Unit)
        assertEquals(listOf("zalozRocni:2027", "zapisRocni:11"), t.j.export.volani)

        t.tok.umisteniVybrano(soubor)
        t.tok.umisteniVybrano(soubor)
        t.tok.umisteniVybrano(null)
        t.tok.zahaj(PrikazExportu.RocniNeuplny(2026), CilAkce.ULOZIT)
        assertEquals(StavToku.Zapisuje, t.tok.stav.value)
        assertFalse(t.tok.neulozeno.value)
        zapis.complete(Unit)
        assertEquals(1, t.soubory.pocetZapisu)
        assertEquals(1, t.volani("overUlozeny"))
        val hotovo = assertIs<StavToku.Hotovo>(t.tok.stav.value)
        assertIs<VysledekToku.Overeno>(hotovo.vysledek)
        assertEquals(2027, hotovo.prikaz?.rokNeboNull())
    }

    // --- potvrzení sdílení ---

    @Test
    fun potvrzeniKazdaChybovaVetevNeniKlid() = testVm {
        val ocekavane: List<Pair<ExportVysledek<ExportInfo>, ChybaToku>> = listOf(
            ExportVysledek.Neexistuje to ChybaToku.Neexistuje,
            ExportVysledek.Zastaraly to ChybaToku.Zastaraly,
            ExportVysledek.NekonzistentniExport to ChybaToku.ObsahSeZmenil,
            ExportVysledek.JenOvereni to ChybaToku.JenOvereni,
            ExportVysledek.DbNedostupna(ZdraviDb.OK) to ChybaToku.DbNedostupna,
            ExportVysledek.Chyba("X") to ChybaToku.Neocekavana,
        )
        for ((vstup, chyba) in ocekavane) {
            val t = sestav { export.potvrdVysledek = vstup }
            t.sdilej()
            t.tok.potvrdSdileni(ano = true)
            // neúspěšné potvrzení kartu neruší: obsluha může odpovědět znovu (není to Klid)
            assertEquals(VysledekToku.Sdileno(ptatSe = true), assertIs<StavToku.Hotovo>(t.tok.stav.value).vysledek)
            // druh chyby určuje operace; karta o něm nerozhoduje
            val operace = OperaceExportuCore(t.zdroj, null, Dispatchers.Unconfined)
            assertEquals(chyba, operace.potvrdSdileni(PrikazExportu.Rocni(2027, 11), null), vstup.toString())
        }
        val v = sestav { export.vyjimkaPotvrzeni = IllegalStateException("x") }
        v.sdilej()
        v.tok.potvrdSdileni(ano = true)
        assertEquals(VysledekToku.Sdileno(ptatSe = true), assertIs<StavToku.Hotovo>(v.tok.stav.value).vysledek)
        val operaceV = OperaceExportuCore(v.zdroj, null, Dispatchers.Unconfined)
        assertEquals(ChybaToku.Neocekavana, operaceV.potvrdSdileni(PrikazExportu.Rocni(2027, 11), null))
    }

    @Test
    fun dvojiAnoPotvrdiJednouAAnoPoNeUzNic() = testVm {
        val brana = CompletableDeferred<Unit>()
        val t = sestav { export.branaPotvrzeni = brana }
        t.sdilej()
        t.tok.potvrdSdileni(ano = true)
        t.tok.potvrdSdileni(ano = true)
        brana.complete(Unit)
        assertEquals(1, t.volani("potvrd"))
        assertEquals(StavToku.Klid, t.tok.stav.value)

        val ne = sestav()
        ne.sdilej()
        ne.tok.potvrdSdileni(ano = false)
        ne.tok.potvrdSdileni(ano = true)
        assertEquals(0, ne.volani("potvrd"))
    }

    @Test
    fun neuspesneSdileniNemaKartuAniPotvrzeni() = testVm {
        fun sKopii(v: VysledekSouboru) = sestav(soubory = FakeSouboryExportu().apply { kopieVysledek = v })
        val kopie = sKopii(VysledekSouboru.Chyba("IOException"))
        val bezCesty = sKopii(VysledekSouboru.Ok())
        val vyjimka = sestav(sdilet = { throw IllegalStateException("x") })
        val ocekavane = listOf(
            kopie to ChybaToku.Priprava,
            bezCesty to ChybaToku.Priprava,
            vyjimka to ChybaToku.SdileniSelhalo,
        )
        for ((t, chyba) in ocekavane) {
            t.sdilej()
            assertEquals(chyba, t.chyba())
            assertTrue(t.sdilene.isEmpty())
            t.tok.potvrdSdileni(ano = true)
            assertEquals(0, t.volani("potvrd"))
            // ani po obnově obrazovky se karta neobjeví
            assertEquals(StavToku.Klid, sestav(handle = t.handle).tok.stav.value)
        }
    }

    @Test
    fun zavritKartuSdileniNepotvrdiAniNezavre() = testVm {
        val t = sestav()
        t.sdilej()
        t.tok.zavri()
        assertEquals(VysledekToku.Sdileno(ptatSe = true), assertIs<StavToku.Hotovo>(t.tok.stav.value).vysledek)
        assertEquals(0, t.volani("potvrd"))
    }

    // --- chybové větve exportů bez záznamu ---

    @Test
    fun neuplnyAUzaverkyKazdaChybovaVetev() = testVm {
        val ocekavane: List<Pair<ExportVysledek<Unit>, ChybaToku>> = listOf(
            ExportVysledek.NeplatneObdobi to ChybaToku.ChybaProgramu,
            ExportVysledek.PrilisVelky to ChybaToku.PrilisVelky,
            ExportVysledek.NekonzistentniRada(2027, 3) to ChybaToku.NekonzistentniRada(2027, 3),
            ExportVysledek.NekonzistentniData(9) to ChybaToku.NekonzistentniData,
            ExportVysledek.ChybaZapisu to ChybaToku.Priprava,
            ExportVysledek.JenOvereni to ChybaToku.JenOvereni,
            ExportVysledek.DbNedostupna(ZdraviDb.OK) to ChybaToku.DbNedostupna,
            ExportVysledek.Chyba("X") to ChybaToku.Neocekavana,
        )
        for (prikaz in listOf(PrikazExportu.RocniNeuplny(2027), PrikazExportu.Uzaverky)) {
            for ((vstup, chyba) in ocekavane) {
                val t = sestav {
                    export.neuplnyVysledek = vstup
                    export.uzaverkyVysledek = vstup
                }
                t.uloz(prikaz)
                assertEquals(chyba, t.chyba(), "$prikaz $vstup")
                assertEquals(0, t.soubory.pocetZapisu)
            }
        }
    }

    // --- známé chyby produkčního kódu (testy ukazují správné chování; po opravě odstranit @Ignore) ---

    /** Systém vrátí výsledek výběru hned po obnově obrazovky, kdy se obsah teprve generuje. */
    @Test
    fun vysledekVyberuBehemObnovenePripravySeNeztrati() = testVm {
        val prvni = sestav()
        prvni.tok.zahaj(rocni, CilAkce.ULOZIT)
        prvni.tok.pokracuj()
        prvni.tok.launcherSpusten()

        val brana = CompletableDeferred<Unit>()
        val druhy = sestav(handle = prvni.handle) { export.branaZapisRocni = brana }
        assertEquals(StavToku.Pripravuje, druhy.tok.stav.value)
        druhy.tok.umisteniVybrano(soubor)
        brana.complete(Unit)
        assertEquals(1, druhy.soubory.pocetZapisu, "vybraný soubor zůstal prázdný, stav ${druhy.tok.stav.value}")
        assertIs<VysledekToku.Overeno>(assertIs<StavToku.Hotovo>(druhy.tok.stav.value).vysledek)
    }

    /** `core` vrátí `Ok` s `zastaraly = true`, když export zastaral během ověření. */
    @Test
    fun exportZastaralyBehemOvereniNeniOvereny() = testVm {
        val t = sestav {
            export.overVysledek = ExportVysledek.Ok(
                TestovaciTovarny.exportInfo(id = 11, overeno = 1, otisk = "3fa81c0e", zastaraly = true),
            )
        }
        t.uloz()
        assertEquals(ChybaToku.Zastaraly, t.chyba())
    }

    /** Zápis běží dál v aplikačním scope, ale nová instance obrazovky radí soubor smazat; pak se zapíše `overeno`. */
    @Test
    fun obnovaObrazovkyZaBehuZapisuNeradiSmazatOverovanySoubor() = testVm {
        val brana = CompletableDeferred<Unit>()
        // držitel běžících operací je jeden na proces: sdílí ho stará i nová instance obrazovky
        val bezici = BeziciExporty()
        val prvni = sestav(soubory = FakeSouboryExportu().apply { branaZapis = brana }, bezici = bezici)
        prvni.uloz()
        prvni.obrazovka.cancel()
        val druhy = sestav(handle = prvni.handle, bezici = bezici)
        brana.complete(Unit)
        assertEquals(1, prvni.volani("overUlozeny"))
        assertNotEquals<StavToku>(
            StavToku.Chyba(ChybaToku.Preruseno, PrikazExportu.Rocni(2027, 11)),
            druhy.tok.stav.value,
        )
        assertIs<StavToku.Hotovo>(druhy.tok.stav.value)
    }

    /** Blokující čtení (`InputStream.read` vzdáleného úložiště) se zrušením nepřeruší, limit 60 s se neuplatní. */
    @Test
    fun casovyLimitPlatiIProNeprerusitelneCteni() = testVm {
        val soubory = FakeSouboryExportu().apply {
            cteni = {
                withContext(NonCancellable) { delay(10.minutes) }
                CteniSouboru.Ok(zapsane.last())
            }
        }
        val t = sestav(soubory = soubory)
        t.uloz()
        advanceTimeBy(61.seconds)
        assertEquals(ChybaToku.Vyprselo, t.chyba())
    }

    /** Nedostatek paměti při generování má být chyba toku, ne pád aplikace. */
    @Test
    fun nedostatekPametiPriPripraveNeshodiAplikaci() = testVm {
        val t = sestav { export.vyjimka = OutOfMemoryError() }
        t.tok.zahaj(rocni, CilAkce.ULOZIT)
        t.tok.pokracuj()
        assertEquals(ChybaToku.PrilisVelky, t.chyba())
    }
}
