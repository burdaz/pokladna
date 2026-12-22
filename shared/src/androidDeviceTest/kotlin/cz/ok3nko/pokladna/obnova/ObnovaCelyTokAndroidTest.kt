@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.obnova

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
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
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.ulozisteDbProTesty
import cz.ok3nko.pokladna.core.zaloha.ObnovaZalohy
import cz.ok3nko.pokladna.core.zaloha.VytvorenaZaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.StartovniUklid
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Celý tok obnovy se skutečnou zálohou a skutečným `PokladnaCore` (docs/43 kap. 6.3, PLAYGROUND, API 31): záloha
 * vznikne přes `Zaloha.vytvor` ze skutečné DB v izolovaném adresáři (`ulozisteDbProTesty`, data ladicí aplikace se
 * nedotknou), obnovu provede `SpravceObnovy` přes skutečné `RelaceDb` a `ObnovaZalohy`. Ověřuje se větev `Ok` v relaci:
 * zahození starého jádra, znovuotevření nové instance s obnovenou pokladnou a jediné volání `poOtevreni`.
 * PRODUKCE (volba Z, neúplná volba, zaplacená QR) tu nejde: potřebuje trezor zařízení, viz scénář průchodu.
 */
class ObnovaCelyTokAndroidTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val koren = File(ctx.noBackupFilesDir, "obnova-test-" + UUID.randomUUID())
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val pg = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)

    @AfterTest
    fun uklid() {
        scope.cancel()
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

    private fun parametry(uloziste: UlozisteDb) = OtevreniParametry(
        prostredi = EetEnvironment.PLAYGROUND,
        rezim = RezimDb.PLNY,
        uloziste = uloziste,
        trezor = Trezor0,
        hodiny = Hodinky,
        zalozeni = Zalozeni.ZALOZIT,
        eet = ParametryEet(
            ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND)),
            UlozisteKlicu { _, _, _ -> error("podpis se v tomto testu nepoužije") },
            PlanovacNic,
            VERZE,
        ),
    )

    private fun noveUloziste(nazev: String): UlozisteDb =
        ulozisteDbProTesty(ctx, File(koren, nazev).also { check(it.mkdirs()) })

    /** Skutečná záloha: PG DB s nakonfigurovanou pokladnou, `Zaloha.vytvor`, jádro zavřené. */
    private suspend fun zalohaZeSkutecneDb(): VytvorenaZaloha {
        val ok = assertIs<OtevreniVysledek.Ok>(PokladnaCore.otevri(parametry(noveUloziste("zdroj"))))
        val core = ok.core
        val zmena = core.konfigurace.zalozPokladnu(
            volba = null,
            udaje = UdajePokladny(EIC, 1, "MOBIL-TEST", 2_000),
            z = 0,
            onboarding = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni()),
            potvrzenaVarovani = VarovaniUdaju.entries.toSet(),
        )
        assertIs<ZmenaZVysledek.Zmeneno>(zmena)
        val v = assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(core.zaloha.vytvor())
        core.zavri()
        return v.hodnota
    }

    private suspend fun SpravceObnovy.cekejNa(podminka: (StavObnovy) -> Boolean): StavObnovy {
        val zacatek = TimeSource.Monotonic.markNow()
        while (!podminka(stav.value)) {
            check(zacatek.elapsedNow() < LIMIT) { "obnova nedošla do cílového stavu: ${stav.value}" }
            delay(POLL_MS)
        }
        return stav.value
    }

    @Test
    fun zeSkutecneZalohyKObnovenePokladneVNoveInstanciJadra() = runBlocking<Unit> {
        val zaloha = zalohaZeSkutecneDb()
        val cil = noveUloziste("cil")
        val poOtevreni = AtomicInteger(0)
        val predOtevrenim = AtomicInteger(0)
        val relace = RelaceDb(
            povolene = setOf(pg),
            produkcePovolena = true,
            scope = scope,
            logger = null,
            startovniUklid = object : StartovniUklid {
                override suspend fun predOtevrenim() {
                    predOtevrenim.incrementAndGet()
                }

                override suspend fun poOtevreni() {
                    poOtevreni.incrementAndGet()
                }
            },
        ) { _, _ -> PokladnaCore.otevri(parametry(cil)) }

        // telefon bez pokladny: PG se založí prázdná DB
        assertIs<OtevreniVysledek.Ok>(relace.znovuOtevrit())
        val stare = assertNotNull(relace.otevrena(EetEnvironment.PLAYGROUND))
        assertEquals(ProdejVysledek.Ok(null), stare.konfigurace.pokladna())

        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(zaloha.bajty.copyOf()) } }
        val obnova = ObnovaPristupCore(ObnovaZalohy.vytvor(cil, EetEnvironment.PLAYGROUND, Hodinky, VERZE))
        val spravce = SpravceObnovy(obnova, soubory, relace, scope)

        spravce.vybrano(umisteni())
        val nahled = assertIs<StavObnovy.Nahled>(spravce.cekejNa { it is StavObnovy.Nahled || it is StavObnovy.Chyba })
        assertEquals(EIC, nahled.nahled.pokladna?.eic)
        spravce.obnov(udajeSpravne = nahled.nahled.casTelefonuDoUvahy.not())
        val hotovo = assertIs<StavObnovy.Hotovo>(spravce.cekejNa { it is StavObnovy.Hotovo || it is StavObnovy.Chyba })
        assertEquals(false, hotovo.produkce)

        // staré jádro je zahozené, DB se znovu otevřela a nese obnovenou pokladnu
        val nove = assertNotNull(relace.otevrena(EetEnvironment.PLAYGROUND))
        assertNotSame(stare, nove)
        assertIs<StavRelace.Otevreno>(relace.stav.value)
        val p = assertIs<ProdejVysledek.Ok<*>>(nove.konfigurace.pokladna()).hodnota
        assertNotNull(p)
        // `poOtevreni` se volá jednou za proces (první úspěšné otevření), obnova ho neopakuje
        assertEquals(1, predOtevrenim.get())
        assertEquals(1, poOtevreni.get())
        assertSame(nove, relace.otevrena(EetEnvironment.PLAYGROUND))
        nove.zavri()
    }

    private companion object {
        const val VERZE = 1
        const val EIC = "CZ00000019"
        const val MS = 1000L
        const val NS_NA_MS = 1_000_000L
        const val POLL_MS = 50L
        val LIMIT = 60.seconds
    }
}
