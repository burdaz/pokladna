@file:OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)

package cz.ok3nko.pokladna.mazani

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.certifikat.ZkusebniSpravaKlicu
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.export.BeziciExporty
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.ExportViewModel
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.OperaceExportuCore
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.export.TestoveUmisteni
import cz.ok3nko.pokladna.historie.ChybaHistorie
import cz.ok3nko.pokladna.historie.DetailViewModel
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.jadro.JadroCore
import cz.ok3nko.pokladna.jadro.MazaniVypnute
import cz.ok3nko.pokladna.jadro.polozka
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.overeneProTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

/** Mazaný rok; musí být po `KontrolaHodin.MIN_CAS_KODU_S`, které se s vydáními posouvá. */
private const val ROK = 2036
private const val DALSI = ROK + 1
private const val LETOS = ROK + 2
private const val EIC = "CZ00000019"
private const val PLATNOST_NAVRHU_S = 30 * 60L
private const val BEZ_CERTIFIKATU = "UPDATE certifikat SET aktivni = 0"
private val LIMIT = 30.seconds

private fun cas(iso: String): Long = Instant.parse(iso).epochSeconds

private suspend fun <T> StateFlow<T>.cekej(podminka: (T) -> Boolean): T = withTimeout(LIMIT) { first { podminka(it) } }

/**
 * Celý tok ročního mazání nad skutečným `PokladnaCore` (docs/48 kap. 8, 11.1; PLAYGROUND, falešný čas): prodeje
 * dvou let službou prodeje, přijetí FS surovým SQL, další rok export přes `TokUlozeni`, kontrola uložené kopie
 * a smazání přes [MazaniViewModel]. Potřebuje skutečný driver SQLite, který hostitelský test Androidu nemá: spouští
 * se z potomka na zařízení.
 */
abstract class MazaniCelyTok {
    /** Úložiště v adresáři testu, pokaždé totéž. */
    protected abstract fun uloziste(): UlozisteDb

    /** Provede [prikazy] nad zavřenou DB playgroundu z [uloziste]; triggery schématu platí. */
    protected abstract fun sqlDoZavreneDb(prikazy: List<String>)

    /** Úklid adresáře testu po zavření pokladny. */
    protected abstract fun poZavreni()

    private class FalesneHodiny : Hodiny {
        var cas = cas("$ROK-12-29T10:00:00Z")
        override fun ted(): Long = cas
        override fun monotonicMs(): Long = cas * 1_000
    }

    private object BezTrezoru : ZarizeniTrezor {
        override fun znackaInstalace(prostredi: EetEnvironment) = Trezor.Chybi
        override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String) = false
        override val podporujeStavRady = false
        override fun stavyRady(prostredi: EetEnvironment) = Trezor.Nalezeno(emptyList<StavRady>())
        override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady) = false
        override fun casFs(prostredi: EetEnvironment) = Trezor.Chybi
        override fun ulozCasFs(prostredi: EetEnvironment, cas: Long) = false
        override fun existujeAlias(alias: String, instalace: String) = Trezor.Nalezeno(false)
    }

    private object BezPlanovani : PlanovacOdesilani {
        override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) = Unit
        override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) = Unit
        override fun zrusUpozorneni(prostredi: EetEnvironment) = Unit
    }

    private val hlavni = newSingleThreadContext("hlavni")
    private val aplikace = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val hodiny = FalesneHodiny()
    private lateinit var core: PokladnaCore

    @BeforeTest
    fun hlavniVlakno() = Dispatchers.setMain(hlavni)

    @AfterTest
    fun zavriPokladnu() {
        aplikace.cancel()
        if (::core.isInitialized) runBlocking { core.zavri() }
        Dispatchers.resetMain()
        hlavni.close()
        poZavreni()
    }

    // --- příprava dat ---

    private suspend fun otevri() {
        val v = PokladnaCore.otevri(
            OtevreniParametry(
                prostredi = EetEnvironment.PLAYGROUND,
                rezim = RezimDb.PLNY,
                uloziste = uloziste(),
                trezor = BezTrezoru,
                hodiny = hodiny,
                zalozeni = Zalozeni.ZALOZIT,
                eet = ParametryEet.bezOdesilani(BezPlanovani, verzeAplikace = 1),
            ),
        )
        core = assertIs<OtevreniVysledek.Ok>(v, "$v").core
    }

    private fun jadro(zkusebni: Boolean = false) =
        JadroCore(core, ZkusebniSpravaKlicu, { _, _, _, _, _ -> error("bez QR") }, zkusebni)

    private suspend fun prodej(kdy: String, kc: Long): HotovaTrzba {
        hodiny.cas = cas(kdy)
        val v = jadro().prodej.prodejHotove(listOf(polozka(kc)), Halere(kc * 100))
        return assertIs<ProdejVysledek.Ok<HotovaTrzba>>(v, "$v").hodnota
    }

    /** [ROK]: dva prodeje, [DALSI]: jeden, vše přijaté; hodiny 1. 2. [LETOS]. Vrací prodeje mazaného roku. */
    private suspend fun trzbyDvouLet(): List<HotovaTrzba> {
        otevri()
        val zmena = core.konfigurace.zalozPokladnu(
            volba = null,
            udaje = UdajePokladny(EIC, 1, "TEST-1", 2_000),
            z = 0,
            onboarding = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni()),
            potvrzenaVarovani = VarovaniUdaju.entries.toSet(),
        )
        assertIs<ZmenaZVysledek.Zmeneno>(zmena, "$zmena")
        // druhý prodej v poslední sekundě roku v Praze
        val stare = listOf(prodej("$ROK-12-29T10:00:00Z", 100), prodej("$ROK-12-31T22:59:59Z", 50))
        val pozdejsi = prodej("$DALSI-06-01T10:00:00Z", 70)
        core.zavri()
        sqlDoZavreneDb(certifikat() + (stare + pozdejsi).flatMap(::prijeti) + BEZ_CERTIFIKATU)
        hodiny.cas = cas("$LETOS-02-01T10:00:00Z")
        otevri()
        return stare
    }

    private fun certifikat(): List<String> {
        val otisk = "0000000000000001".padEnd(64, 'a')
        val od = cas("$ROK-01-01T00:00:00Z")
        return listOf(
            "INSERT INTO certifikat (alias, der, otisk_sha256, subjekt, vydavatel, platny_od, platny_do, importovan) " +
                "VALUES ('eet-pg-0000000000000001', zeroblob(400), '$otisk', 'CN=Test', 'CN=Test', $od, " +
                "${od + 100_000_000}, $od)",
            "INSERT INTO udalost (cas, typ, detail) VALUES ($od, 'CERTIFIKAT_AKTIVACE', " +
                "'id=1;predchozi=-;zmena=NOVY;pokus=0')",
            "UPDATE certifikat SET aktivni = 1",
        )
    }

    /** Pokus přijatý FS dvě sekundy po prodeji a potvrzení tržby (playground: POK končí „-ff“). */
    private fun prijeti(t: HotovaTrzba): List<String> {
        val id = t.id.hodnota
        val uuid = Uuid.random().toString()
        val prijato = t.datTrzby + 2
        return listOf(
            "INSERT INTO pokus_odeslani (trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, certifikat_id, " +
                "stav) VALUES ($id, '$uuid', 1, ${t.datTrzby + 1}, 'PRODEJ', 1, 'PROBIHA')",
            "UPDATE pokus_odeslani SET stav = 'PRIJATO', pok = '$uuid-ff', dat_prij = $prijato, test = 1, " +
                "ukonceno = $prijato WHERE trzba_id = $id",
            "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$uuid-ff', dat_prij = $prijato WHERE id = $id",
        )
    }

    private suspend fun rokyEvidence(): List<Int> =
        assertIs<ExportVysledek.Ok<List<RokEvidence>>>(core.export.roky()).hodnota.map { it.rok }.sorted()

    private suspend fun smazane(): List<Int> =
        assertIs<MazaniVysledek.Ok<List<SmazanyRok>>>(core.mazani.smazane()).hodnota.map { it.rok }

    // --- obrazovka ---

    private inner class Obrazovka(rok: Int = ROK, handle: SavedStateHandle = SavedStateHandle()) {
        val soubory = FakeSouboryExportu()
        val zdroj = FakeZdroj(jadro())
        val operace = OperaceExportuCore(zdroj)
        val vm = MazaniViewModel(
            rok,
            zdroj,
            operace,
            soubory,
            aplikace,
            handle,
            BeziciExporty(),
            BeziciMazani(),
        )

        suspend fun problem(p: ProblemMazani) = vm.uiState.cekej { it.problem == p }

        suspend inline fun <reified T : FazeMazani> naFazi(): T =
            assertIs<T>(vm.uiState.cekej { it.faze is T || it.faze is FazeMazani.Nelze }.faze)

        suspend fun ulozKopii() {
            naFazi<FazeMazani.Kopie>()
            vm.ulozKopii()
            vm.tok.pokracuj()
            vm.tok.stav.cekej { it is StavToku.VybratUmisteni }
            vm.tok.launcherSpusten()
            vm.tok.umisteniVybrano(TestoveUmisteni)
        }

        suspend fun souhrn(): FazeMazani.Souhrn {
            ulozKopii()
            return naFazi()
        }

        fun potvrd() {
            vm.otevriDialog()
            vm.opsat("$ROK")
            vm.smazat()
        }
    }

    private fun vTestu(blok: suspend () -> Unit) = runBlocking { withContext(hlavni) { blok() } }

    // --- testy ---

    @Test
    fun smazaniPotvrzenehoRoku() = vTestu {
        val stare = trzbyDvouLet()
        val o = Obrazovka()
        val export = ExportViewModel(
            null,
            o.zdroj,
            o.operace,
            FakeSouboryExportu(),
            aplikace,
            SavedStateHandle(),
            sdilet = {},
        )
        assertEquals(listOf(DALSI, ROK), export.uiState.cekej { !it.nacita }.karty.map { it.rok })
        val detail = DetailViewModel(stare[0].id.hodnota, o.zdroj, SestaveniInfo(overeneProTest(true)))
        detail.uiState.cekej { it.detail != null }

        val souhrn = o.souhrn()
        assertEquals(Halere(15_000), souhrn.navrh.prehled.castka)
        assertEquals(2, souhrn.navrh.prehled.pocetTrzeb)
        assertEquals(listOf(ROK, DALSI), rokyEvidence())
        o.potvrd()
        val hotovo = o.naFazi<FazeMazani.Hotovo>()
        assertEquals(2, hotovo.smazany.pocetTrzeb)
        assertEquals(souhrn.navrh.nazevSouboru, hotovo.smazany.nazevSouboru)
        assertNull(o.vm.uiState.value.problem)

        assertEquals(listOf(DALSI), rokyEvidence())
        assertEquals(listOf(ROK), smazane())
        // otevřený detail smazané tržby skončí „nenalezeno“, karta roku zmizí a přibude doklad
        detail.uiState.cekej { it.detail == null && it.chyba == ChybaHistorie.NENALEZENO }
        export.obnov()
        val e = export.uiState.cekej { it.smazane.isNotEmpty() }
        assertEquals(listOf(DALSI), e.karty.map { it.rok })
        assertEquals(hotovo.smazany.otisk8, e.smazane.single().otisk8)

        // prodává se dál; po novém otevření je i se značkou přerušeného mazání rok hotový, ne přerušený
        prodej("$LETOS-02-01T11:00:00Z", 10)
        core.zavri()
        otevri()
        val znovu = Obrazovka(handle = SavedStateHandle(mapOf("mazani.maze" to "1")))
        assertEquals(2, znovu.naFazi<FazeMazani.Hotovo>().smazany.pocetTrzeb)
        assertNull(znovu.vm.uiState.value.problem)
    }

    @Test
    fun poskozenaKopieNicNesmaze() = vTestu {
        trzbyDvouLet()
        val o = Obrazovka()
        val poskozeni = listOf<(ByteArray) -> ByteArray>(
            { b -> b.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() } },
            { b -> b.copyOf(b.size - 1) },
            { ByteArray(0) },
        )
        for (poskod in poskozeni) {
            o.soubory.cteni = { CteniSouboru.Ok(poskod(o.soubory.zapsane.last())) }
            o.ulozKopii()
            o.problem(ProblemMazani.Nesouhlasi)
            o.potvrd()
            assertIs<FazeMazani.Kopie>(o.vm.uiState.value.faze)
        }
        assertEquals(listOf(ROK, DALSI), rokyEvidence())
        assertTrue(smazane().isEmpty())
        // celý soubor projde
        o.soubory.cteni = null
        o.souhrn()
        o.potvrd()
        o.naFazi<FazeMazani.Hotovo>()
        assertEquals(listOf(ROK), smazane())
    }

    /** Prodej letošního roku mezi kontrolou kopie a potvrzením export mazaného roku nemění; nový prodej zůstane. */
    @Test
    fun prodejMeziNavrhemAPotvrzenim() = vTestu {
        trzbyDvouLet()
        val o = Obrazovka()
        o.souhrn()
        val novy = prodej("$LETOS-02-01T10:05:00Z", 30)
        o.potvrd()
        assertEquals(2, o.naFazi<FazeMazani.Hotovo>().smazany.pocetTrzeb)
        assertEquals(listOf(DALSI, LETOS), rokyEvidence())
        val posledni = assertIs<ProdejVysledek.Ok<HotovaTrzba?>>(jadro().prodej.posledniTrzba()).hodnota
        assertEquals(novy.poradCis, posledni?.poradCis)
    }

    /** Návrh přesně 30 minut starý platí, o sekundu starší ne; po něm stačí nová kopie. */
    @Test
    fun proslyNavrh() = vTestu {
        trzbyDvouLet()
        val o = Obrazovka()
        hodiny.cas = o.souhrn().navrh.kontrolovano + PLATNOST_NAVRHU_S + 1
        o.potvrd()
        o.problem(ProblemMazani.Vyprsel)
        assertTrue(smazane().isEmpty())
        hodiny.cas = o.souhrn().navrh.kontrolovano + PLATNOST_NAVRHU_S
        o.potvrd()
        o.naFazi<FazeMazani.Hotovo>()
    }

    /** Zkušební proces k mazání `core` nepustí ani nad DB, kde by rok smazat šel. */
    @Test
    fun zkusebniJadroNemaze() = vTestu {
        trzbyDvouLet()
        val mazani = jadro(zkusebni = true).mazani
        assertSame(MazaniVypnute, mazani)
        assertEquals(MazaniVysledek.JenOvereni, mazani.prehled(ROK))
        assertEquals(listOf(ROK, DALSI), rokyEvidence())
    }

    /** Mladší rok, dokud je v pokladně starší: skutečné překážky `core` a jejich důvod. */
    @Test
    fun mladsiRokCekaNaStarsi() = vTestu {
        trzbyDvouLet()
        val o = Obrazovka(rok = DALSI)
        val duvody = o.naFazi<FazeMazani.Nelze>().duvody
        assertTrue(DuvodNelze.NejdrivStarsi(ROK) in duvody, "$duvody")
        o.vm.ulozKopii()
        assertEquals(StavToku.Klid, o.vm.tok.stav.value)
    }
}
