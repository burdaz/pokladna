@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.obnova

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
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zaloha.ObnovaZalohy
import cz.ok3nko.pokladna.core.zaloha.VytvorenaZaloha
import cz.ok3nko.pokladna.core.zaloha.ZalohaVysledek
import cz.ok3nko.pokladna.di.kodVerze
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.Koordinator
import cz.ok3nko.pokladna.export.SouboryExportuIos
import cz.ok3nko.pokladna.export.UmisteniFileKit
import cz.ok3nko.pokladna.export.VysledekSouboru
import cz.ok3nko.pokladna.export.kopieProVyber
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.StartovniUklid
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.pozadi.SystemovePozadi
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.posix.setenv
import platform.posix.unsetenv
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Celý tok záloha → obnova na iOS přes `SouboryExportuIos` (docs/53 kap. 11.1; vzor core `ObnovaCelyTokIosTest` a
 * `ObnovaCelyTokAndroidTest`): skutečná DB (PLAYGROUND, produkční `ulozisteDb()` s ZIP kontejnerem nad zlib) →
 * `Zaloha.vytvor` → `SouboryExportuIos.zapis` do „vybraného“ souboru mimo kontejner → `SpravceObnovy.vybrano` čte přes
 * `SouboryExportuIos.precti` → náhled → obnova přes skutečné `RelaceDb` a `ObnovaZalohy`. Koordinace souborů je
 * v testu přímá (`filecoordinationd` v testovací binárce nejede), systémová úloha na pozadí je falešná.
 * Domovský adresář se přesměruje přes `CFFIXED_USER_HOME` (vzor `MazaniCelyTokIosTest`).
 */
class ObnovaCelyTokIosTest {
    private val fm = NSFileManager.defaultManager
    private val koren = NSTemporaryDirectory().trimEnd('/') + "/obnova-tok-" + NSUUID().UUIDString
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val pg = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)
    private val hodiny = systemoveHodiny()
    private val verze = checkNotNull(kodVerze("0.3.0"))

    @AfterTest
    fun uklid() {
        scope.cancel()
        unsetenv("CFFIXED_USER_HOME")
        fm.removeItemAtPath(koren, null)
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

    private object BezUlohy : SystemovePozadi {
        override fun zacni(priVypsreni: () -> Unit): ULong? = null

        override fun skonci(id: ULong) = Unit

        override fun zbyvaS(): Double = 30.0
    }

    private class PrimyKoordinator : Koordinator {
        override fun koordinuj(url: NSURL, blok: (NSURL) -> Unit): String? {
            blok(url)
            return null
        }

        override fun cancel() = Unit
    }

    private fun parametry(uloziste: UlozisteDb) = OtevreniParametry(
        prostredi = EetEnvironment.PLAYGROUND,
        rezim = RezimDb.PLNY,
        uloziste = uloziste,
        trezor = Trezor0,
        hodiny = hodiny,
        zalozeni = Zalozeni.ZALOZIT,
        eet = ParametryEet(
            ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND)),
            UlozisteKlicu { _, _, _ -> error("podpis se v tomto testu nepoužije") },
            PlanovacNic,
            verze,
        ),
    )

    /** Produkční úložiště DB v domově [nazev] (`Library/Application Support/pokladna`). */
    private fun noveUloziste(nazev: String): UlozisteDb {
        val domov = "$koren/$nazev"
        check(fm.createDirectoryAtPath(domov, true, null, null))
        setenv("CFFIXED_USER_HOME", domov, 1)
        return ulozisteDb()
    }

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
    fun zalohaPresSouboryExportuIosKObnovenePokladne() = runBlocking<Unit> {
        val zaloha = zalohaZeSkutecneDb()
        // „vybraný“ soubor leží mimo kontejner (jako ve Souborech); kontejner = domov cíle obnovy
        val vyber = "$koren/vyber"
        check(fm.createDirectoryAtPath(vyber, true, null, null))
        val cil = noveUloziste("cil")
        val soubory = SouboryExportuIos(
            adresar = "$koren/tmp/export-csv",
            tmpKoren = "$koren/tmp",
            kontejner = "$koren/cil",
            pozadi = BezUlohy,
            koordinace = ::PrimyKoordinator,
            adresarUlozeni = "$koren/tmp/export-ulozeni",
        )
        // uložení jako v aplikaci: hotová kopie → systémový výběr ji zkopíruje (asCopy) → kopie se smaže → ověření
        val nazev = "pokladna_TEST_zaloha_20261224_1015_v1.zip"
        assertIs<VysledekSouboru.Ok>(soubory.pripravUlozeni(nazev, zaloha.bajty))
        val kopie = assertNotNull(kopieProVyber(nazev, "$koren/tmp/export-ulozeni")?.path)
        check(fm.copyItemAtPath(kopie, "$vyber/zaloha.zip", null))
        check(soubory.uvolniUlozeni(nazev))
        val soubor = UmisteniFileKit(PlatformFile(NSURL.fileURLWithPath("$vyber/zaloha.zip")))
        assertIs<VysledekSouboru.Ok>(soubory.zapis(soubor, zaloha.bajty))
        // zpětné čtení (jako ověření v TokUlozeni) vrátí bajt po bajtu totéž
        val zpet = assertIs<CteniSouboru.Ok>(soubory.precti(soubor, 64 * 1024 * 1024))
        assertContentEquals(zaloha.bajty, zpet.bajty)

        val relace = RelaceDb(
            povolene = setOf(pg),
            produkcePovolena = true,
            scope = scope,
            logger = null,
            startovniUklid = object : StartovniUklid {
                override suspend fun predOtevrenim() = Unit

                override suspend fun poOtevreni() = Unit
            },
        ) { _, _ -> PokladnaCore.otevri(parametry(cil)) }
        assertIs<OtevreniVysledek.Ok>(relace.znovuOtevrit())
        val stare = assertNotNull(relace.otevrena(EetEnvironment.PLAYGROUND))
        assertEquals(ProdejVysledek.Ok(null), stare.konfigurace.pokladna())

        val obnova = ObnovaPristupCore(ObnovaZalohy.vytvor(cil, EetEnvironment.PLAYGROUND, hodiny, verze))
        val spravce = SpravceObnovy(obnova, soubory, relace, scope)
        spravce.vybrano(soubor)
        val nahled = assertIs<StavObnovy.Nahled>(spravce.cekejNa { it is StavObnovy.Nahled || it is StavObnovy.Chyba })
        assertEquals(EIC, nahled.nahled.pokladna?.eic)
        spravce.obnov(udajeSpravne = !nahled.nahled.casTelefonuDoUvahy)
        val hotovo = assertIs<StavObnovy.Hotovo>(spravce.cekejNa { it is StavObnovy.Hotovo || it is StavObnovy.Chyba })
        assertEquals(false, hotovo.produkce)

        val nove = assertNotNull(relace.otevrena(EetEnvironment.PLAYGROUND))
        assertNotSame(stare, nove)
        assertIs<StavRelace.Otevreno>(relace.stav.value)
        val p = assertIs<ProdejVysledek.Ok<*>>(nove.konfigurace.pokladna()).hodnota
        val obnovena = assertIs<cz.ok3nko.pokladna.core.model.Pokladna>(p)
        assertEquals(EIC, obnovena.eicPopl)
        assertEquals(1, obnovena.idJednotky)
        assertEquals("MOBIL-TEST", obnovena.idPokl)
        assertEquals(2_000L, obnovena.mezniDobaMs)
        nove.zavri()
    }

    private companion object {
        const val EIC = "CZ00000019"
        const val POLL_MS = 50L
        val LIMIT = 60.seconds
    }
}
