@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
import cz.ok3nko.pokladna.certifikat.ZkusebniSpravaKlicu
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.zaokrouhlenaHotovost
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.ulozisteDbProTesty
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration

/**
 * Zaokrouhlení hotovosti (U9) přes [JadroCore] nad skutečným `PokladnaCore` (PLAYGROUND, izolovaný adresář): fake jádro
 * v `commonTest` neověří, že se `Doplnek.Zaokrouhleni` do `core` opravdu předá. Certifikát není, nic se neodesílá.
 */
class ZaokrouhleniHotoveAndroidTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val koren = File(ctx.noBackupFilesDir, "zaokrouhleni-test-" + UUID.randomUUID())

    @AfterTest
    fun uklid() {
        koren.deleteRecursively()
    }

    private object Hodinky : Hodiny {
        override fun ted(): Long = System.currentTimeMillis() / MS
        override fun monotonicMs(): Long = System.nanoTime() / NS_NA_MS
    }

    private object Trezor0 : ZarizeniTrezor {
        override fun znackaInstalace(prostredi: EetEnvironment) = Trezor.Chybi
        override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String) = false
        override val podporujeStavRady = false
        override fun stavyRady(prostredi: EetEnvironment) = Trezor.Nalezeno(emptyList<StavRady>())
        override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady) = false
        override fun casFs(prostredi: EetEnvironment) = Trezor.Chybi
        override fun ulozCasFs(prostredi: EetEnvironment, cas: Long) = false
        override fun existujeAlias(alias: String, instalace: String) = Trezor.Nalezeno(false)
    }

    private object PlanovacNic : PlanovacOdesilani {
        override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) = Unit
        override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) = Unit
        override fun zrusUpozorneni(prostredi: EetEnvironment) = Unit
    }

    private suspend fun otevri(): PokladnaCore {
        val parametry = OtevreniParametry(
            prostredi = EetEnvironment.PLAYGROUND,
            rezim = RezimDb.PLNY,
            uloziste = ulozisteDbProTesty(ctx, koren.also { check(it.mkdirs()) }),
            trezor = Trezor0,
            hodiny = Hodinky,
            zalozeni = Zalozeni.ZALOZIT,
            eet = ParametryEet(
                ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND)),
                UlozisteKlicu { _, _, _ -> error("podpis se v tomto testu nepoužije") },
                PlanovacNic,
                1,
            ),
        )
        val core = assertIs<OtevreniVysledek.Ok>(PokladnaCore.otevri(parametry)).core
        val zmena = core.konfigurace.zalozPokladnu(
            volba = null,
            udaje = UdajePokladny("CZ00000019", 1, "MOBIL-TEST", 2_000),
            z = 0,
            onboarding = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni()),
            potvrzenaVarovani = VarovaniUdaju.entries.toSet(),
        )
        assertIs<ZmenaZVysledek.Zmeneno>(zmena)
        return core
    }

    private suspend fun JadroCore.detail(id: TrzbaId): DetailTrzby =
        assertIs<HistorieVysledek.Ok<DetailTrzby>>(historie.detail(id)).hodnota

    @Test
    fun prodejHotoveUloziZaokrouhlenouCastkuAPolozku() = runBlocking<Unit> {
        val core = otevri()
        try {
            val jadro = JadroCore(core, ZkusebniSpravaKlicu, { _, _, _, _, _ -> error("QR se nepoužije") }, false)
            val pripady = listOf(2_450L to 50L, 2_449L to -49L, 2_451L to 49L, 2_400L to null)
            for ((cena, doplnek) in pripady) {
                val zbozi = NovaPolozka("Zboží", 1_000, Halere(cena), Halere(cena))
                val hotove = zaokrouhlenaHotovost(Halere(cena))
                val t = assertIs<ProdejVysledek.Ok<HotovaTrzba>>(jadro.prodej.prodejHotove(listOf(zbozi), hotove))
                assertEquals(hotove, t.hodnota.celkem)
                val d = jadro.detail(t.hodnota.id)
                assertEquals(
                    listOfNotNull("Zboží" to cena, doplnek?.let { "Zaokrouhlení" to it }),
                    d.polozky.map { it.nazev to it.cenaCelkem.hodnota },
                    "cena $cena",
                )

                // celá přijatá částka jde vrátit hotově (záporná tržba v celých Kč), nic nezbude
                assertEquals(hotove, d.zbytekKStornu)
                val storno = jadro.prodej.storno(t.hodnota.id, hotove, ZpusobVraceni.HOTOVE)
                assertEquals(Halere(-hotove.hodnota), assertIs<ProdejVysledek.Ok<HotovaTrzba>>(storno).hodnota.celkem)
                assertEquals(Halere(0), jadro.detail(t.hodnota.id).zbytekKStornu)
            }
        } finally {
            core.zavri()
        }
    }

    /** Haléřové zboží a tři stejné ruční částky (docs/57): součet položek = `celkem` hotově i QR. */
    @Test
    fun rucniRadkySHalerovymZbozimSediSouctemHotoveIQr() = runBlocking<Unit> {
        val core = otevri()
        try {
            val jadro = JadroCore(core, ZkusebniSpravaKlicu, { _, _, _, _, _ -> error("QR se nesestavuje") }, false)
            val polozky = listOf("Med" to 2_450L, "Zboží" to 6_000L, "Zboží" to 6_000L, "Zboží" to 6_000L)
            val nove = polozky.map { (nazev, cena) -> NovaPolozka(nazev, 1_000, Halere(cena), Halere(cena)) }
            val celkem = Halere(20_450)

            val hotove = jadro.prodej.prodejHotove(nove, zaokrouhlenaHotovost(celkem))
            val h = assertIs<ProdejVysledek.Ok<HotovaTrzba>>(hotove).hodnota
            assertEquals(Halere(20_500), h.celkem)
            assertEquals(polozky + ("Zaokrouhlení" to 50L), jadro.detail(h.id).radky())

            val rezervace = assertIs<ProdejVysledek.Ok<QrRezervace>>(jadro.prodej.rezervujQr(nove, celkem)).hodnota
            val zaplaceno = jadro.prodej.zaplacenoQr(rezervace.poradCis, celkem, Halere(0))
            val q = assertIs<ProdejVysledek.Ok<HotovaTrzba>>(zaplaceno).hodnota
            assertEquals(celkem, q.celkem)
            assertEquals(polozky, jadro.detail(q.id).radky())
        } finally {
            core.zavri()
        }
    }

    /**
     * Největší košík z obrazovky Prodej (199 řádků a naťukaná částka) s haléři: `core` ho přijme a „Zaokrouhlení“
     * uloží jako 201. řádek, QR tentýž košík bez něj.
     */
    @Test
    fun plnyKosikSHaleriProjdeHotoveIQr() = runBlocking<Unit> {
        val core = otevri()
        try {
            val jadro = JadroCore(core, ZkusebniSpravaKlicu, { _, _, _, _, _ -> error("QR se nesestavuje") }, false)
            val polozky = listOf("Med" to 2_450L) + List(198) { "Zboží" to 6_000L } + ("Zboží" to 700L)
            assertEquals(200, polozky.size)
            val nove = polozky.map { (nazev, cena) -> NovaPolozka(nazev, 1_000, Halere(cena), Halere(cena)) }
            val celkem = Halere(1_191_150)

            val hotove = jadro.prodej.prodejHotove(nove, zaokrouhlenaHotovost(celkem))
            val h = assertIs<ProdejVysledek.Ok<HotovaTrzba>>(hotove).hodnota
            assertEquals(Halere(1_191_200), h.celkem)
            assertEquals(polozky + ("Zaokrouhlení" to 50L), jadro.detail(h.id).radky())

            val rezervace = assertIs<ProdejVysledek.Ok<QrRezervace>>(jadro.prodej.rezervujQr(nove, celkem)).hodnota
            val zaplaceno = jadro.prodej.zaplacenoQr(rezervace.poradCis, celkem, Halere(0))
            val q = assertIs<ProdejVysledek.Ok<HotovaTrzba>>(zaplaceno).hodnota
            assertEquals(celkem, q.celkem)
            assertEquals(polozky, jadro.detail(q.id).radky())
        } finally {
            core.zavri()
        }
    }

    private fun DetailTrzby.radky() = this.polozky.map { it.nazev to it.cenaCelkem.hodnota }

    private companion object {
        const val MS = 1000L
        const val NS_NA_MS = 1_000_000L
    }
}
