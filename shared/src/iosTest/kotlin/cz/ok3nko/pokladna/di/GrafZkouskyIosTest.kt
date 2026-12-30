package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.SpousteciNastaveni
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.stejneUloziste
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.NepodporovanyTrezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazku
import cz.ok3nko.pokladna.obnova.ObnovaPristup
import cz.ok3nko.pokladna.obnova.ObnovaPristupNepodporovana
import cz.ok3nko.pokladna.pozadi.FakeZdrojAplikace
import cz.ok3nko.pokladna.pozadi.NezhasinaniDispleje
import cz.ok3nko.pokladna.pozadi.NezhasinaniNedostupne
import cz.ok3nko.pokladna.pozadi.OznameniEvidenceIos
import cz.ok3nko.pokladna.pozadi.PlanovacBgTask
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.pozadi.StavPozadiPlatformy
import cz.ok3nko.pokladna.pozadi.StavPozadiVzdyDostupne
import cz.ok3nko.pokladna.pozadi.spustPraciNaPozadiIos
import cz.ok3nko.pokladna.printing.CentralBluetooth
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.FakeUloziste
import cz.ok3nko.pokladna.printing.OpravneniBt
import cz.ok3nko.pokladna.printing.PlatformaBleIos
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.StavRadia
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.ZadaniTisku
import cz.ok3nko.pokladna.printing.zamekTiskuProcesu
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.logovaniProTest
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.zkouska.BehZkousky
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import cz.ok3nko.pokladna.zkouska.PrepinacZkousky
import cz.ok3nko.pokladna.zkouska.RizenePopredi
import cz.ok3nko.pokladna.zkouska.RucniHodiny
import cz.ok3nko.pokladna.zkouska.TestovaciDomov
import cz.ok3nko.pokladna.zkouska.cekejAz
import cz.ok3nko.pokladna.zkouska.loggerZkousky
import cz.ok3nko.pokladna.zkouska.stavHlavni
import cz.ok3nko.pokladna.zkouska.stavZkousky
import cz.ok3nko.pokladna.zkouska.vRealnemCase
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** docs/56 kap. 3.1, 3.2: co dostane zkušební graf od platformy iOS a co ne. */
class GrafZkouskyIosTest {
    private val domov = TestovaciDomov()
    private val sdilene = SdileneSluzbyIos(RucniHodiny(), RizenePopredi(viditelne = true))

    @AfterTest
    fun uklid() = domov.smaz()

    private fun <T> sGrafem(
        stav: StavStartu,
        zaklad: Module = zakladniModulIos(null),
        dodatecne: List<Module> = listOf(modulTiskuIos()),
        test: (Koin) -> T,
    ): T {
        val platforma = platformaPozadiZkousky(sdilene)
        val app = koinApplication {
            modules(modulyGrafu(stav) + zaklad + platformniModulPovoleno(stav, platforma, dodatecne))
        }
        return try {
            test(app.koin)
        } finally {
            app.close()
        }
    }

    /** Ladicí verze má skutečný Keychain se stejnou službou jako ostrý graf, zkouška ho proto nesmí dostat ani tam. */
    @Test
    fun zkouskaNemaKeychainOznameniAniUlohyNaPozadi() = listOf(true, false).forEach { ladici ->
        sGrafem(stavZkousky(ladici)) { koin ->
            assertSame<ZarizeniTrezor>(NepodporovanyTrezor, koin.get())
            assertIs<PlanovacPozadiLog>(koin.get<PlanovacPozadi>())
            assertNull(koin.getOrNull<PlanovacBgTask>())
            assertNull(koin.getOrNull<OznameniEvidenceIos>())
            assertNull(koin.getOrNull<BehZkousky>())
            assertSame(PrepinacNedostupny, koin.get<PrepinacZkousky>())
            assertSame(ObnovaPristupNepodporovana, koin.get<ObnovaPristup>())
            assertSame(StavPozadiVzdyDostupne, koin.get<StavPozadiPlatformy>())
            assertSame(NezhasinaniNedostupne, koin.get<NezhasinaniDispleje>())
            // sdílené jen ke čtení
            assertSame(sdilene.hodiny, koin.get<Hodiny>())
            assertSame(sdilene.stavPopredi, koin.get<StavPopredi>())
        }
    }

    @Test
    fun platformaZkouskyMaVlastniAdresarABezProdukce() {
        val p = platformaPozadiZkousky(sdilene)
        assertFalse(p.produkcePovolena)
        assertNull(p.behZkousky)
        assertTrue(p.ulozisteDb().stejneUloziste(ulozisteDbZkousky()))
        assertFalse(p.ulozisteDb().stejneUloziste(ulozisteDb()))
        assertEquals(true, p.chranenaDataDostupna(), "sonda čte skutečný stav, ne výchozí null")
    }

    /** Omylem spuštěná práce na pozadí by zkoušku přihlásila k odchodu z aplikace a k síti. */
    @Test
    fun praceNaPozadiSeNadZkouskouNespusti() = sGrafem(stavZkousky()) { koin ->
        val aplikace = FakeZdrojAplikace()
        spustPraciNaPozadiIos(koin, aplikace)
        assertEquals(0, aplikace.pocet)
    }

    @Test
    fun zkouskaMaZakladniSluzby() {
        val udalosti = mutableListOf<String>()
        val logovani = logovaniProTest(udalosti)
        val zaklad = zakladniModulIos(logovani, loggerZkousky(logovani))
        sGrafem(stavZkousky(), zaklad, listOf(modulNastaveniCasu(), modulTiskuIos())) { koin ->
            assertNotNull(koin.get<PdfUctenky>())
            assertNotNull(koin.get<SouboryExportu>())
            assertNotNull(koin.get<DekoderObrazku>())
            assertNotNull(koin.get<SpousteciNastaveni>())
            assertNotNull(koin.get<TiskPlatformy>())
            assertSame(logovani, koin.get<Logovani>())
            koin.get<Logger>().i(tag = "DB") { "x" }
        }
        assertEquals(listOf("log:Info:Zkouska.DB:x"), udalosti)
    }

    // --- tisk ---

    /** Obě služby tisku drží týž zámek procesu: tiskárna je jedna, dvě připojení by se rušila. */
    @Test
    fun tiskOstryAZkouskaSdiliZamekProcesu() {
        val central = CentralBluetooth({ OpravneniBt.POVOLENO }) { ohlas ->
            ohlas(StavRadia.ZAPNUTO)
            Any()
        }
        // neplatná adresa: s volným zámkem tisk skončí na připojení, bez Bluetooth
        val profil = ProfilTiskarny(druh = DruhPripojeni.BLE, adresa = "neni-uuid", nazev = "x")
        val tisk = { modulTiskuIos(central, { PlatformaBleIos(central, it) }, { FakeUloziste(profil) }) }
        for (stav in listOf(stavHlavni(), stavZkousky())) {
            sGrafem(stav, dodatecne = listOf(tisk())) { koin ->
                val sluzba = koin.get<TiskPlatformy>().sluzba
                vRealnemCase {
                    assertTrue(zamekTiskuProcesu.tryLock(), "tiskne druhý graf")
                    try {
                        assertEquals(ChybaTisku.TISKNE_JINDE, sluzba.vytiskni(), "$stav")
                    } finally {
                        zamekTiskuProcesu.unlock()
                    }
                    assertEquals(ChybaTisku.NEKOMPATIBILNI, sluzba.vytiskni(), "$stav")
                    assertFalse(zamekTiskuProcesu.isLocked)
                }
            }
        }
    }

    private suspend fun TiskovaSluzba.vytiskni(): ChybaTisku {
        potvrd(ZadaniTisku.ZkusebniStranka)
        assertTrue(tiskni(ZadaniTisku.ZkusebniStranka))
        cekejAz("konec tisku") { stav.value is StavTisku.Chyba }
        return assertIs<StavTisku.Chyba>(stav.value).druh
    }
}
