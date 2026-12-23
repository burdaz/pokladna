@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.pokladna.certifikat.SpravaKlicuPlatforma
import cz.ok3nko.pokladna.certifikat.ZkusebniSpravaKlicu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.SestavovacQr
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadraRelace
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import cz.ok3nko.pokladna.uctenka.ZdrojTextuUctenky
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Dva grafy podle provozu (docs/45 kap. 3.2, 4): zkušební nemá klíče, továrnu na odesílač ani úložiště klíčů,
 * vývoj a ostrý provoz je mají; QR vybírá graf.
 */
class GrafyProvozuTest {
    private val vyvoj = VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI)
    private val ostry = VstupyPojistky(ladiciBinarka = false, idAplikace = ID_PRODUKCE)
    private val zkouska = VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.ZKOUSKA)

    private fun <T> sGrafem(vstupy: VstupyPojistky, test: (Koin) -> T): T {
        val stav = OvereneProstredi.vyhodnot(vstupy)
        val app = koinApplication {
            modules(modulyGrafu(stav) + platformniModulPovoleno(stav, falesnaPlatforma(false), emptyList()))
        }
        return try {
            test(app.koin)
        } finally {
            app.close()
        }
    }

    @Test
    fun zkusebniGrafNemaUlozisteKlicuAZakazujeOdesilani() = sGrafem(zkouska) { koin ->
        assertNull(koin.getOrNull<UlozisteKlicu>())
        assertSame(ZkusebniSpravaKlicu, koin.get<SpravaKlicu>())
        val eet = koin.get<FabrikaEet>().vytvor(koin.get<PlanovacOdesilani>(), 7)
        for (prostredi in EetEnvironment.entries) {
            assertFailsWith<IllegalArgumentException> { eet.odesilace.vytvor(prostredi) }
            assertFailsWith<IllegalArgumentException> { eet.klice.podepisovac(prostredi, "a", ByteArray(1)) }
        }
        assertEquals(7, eet.verzeAplikace)
        assertSame(SESTAVOVAC_QR_UKAZKA, koin.get<SestavovacQr>())
    }

    /**
     * QR ze zkušebního grafu s platným IBAN: obsah kódu (nová i obnovená rezervace jdou tímtéž sestavovačem
     * v `JadroCore`) nemá SPD, IBAN, částku ani VS; skutečný graf naproti tomu SPAYD nese.
     */
    @Test
    fun zkusebniQrNemaPlatebniUdajeASkutecneMa() {
        val rezervace = listOf(
            TestovaciTovarny.rezervaceQr(poradCis = "2710000042", castkaQr = Halere(123_456)),
            TestovaciTovarny.rezervaceQr(poradCis = "2710000043", castkaQr = Halere(500)),
        )
        val iban = "CZ6508000000192000145399"
        sGrafem(zkouska) { koin ->
            for (r in rezervace) {
                val ok = assertIs<VysledekQrPlatby.Ok>(
                    koin.get<SestavovacQr>().sestav(iban, r, "Dík", EetEnvironment.PLAYGROUND, true),
                )
                for (zakazano in listOf("SPD", iban, "19-2000145399", "1234.56", "5.00", r.poradCis)) {
                    assertFalse(zakazano in ok.spayd, zakazano)
                }
                assertEquals("ZKUSEBNI REZIM - NELZE ZAPLATIT", ok.spayd)
            }
        }
        sGrafem(ostry) { koin ->
            val ok = assertIs<VysledekQrPlatby.Ok>(
                koin.get<SestavovacQr>().sestav(iban, rezervace[0], "Dík", EetEnvironment.PRODUKCE, true),
            )
            assertTrue(ok.spayd.startsWith("SPD*1.0*"), ok.spayd)
        }
    }

    @Test
    fun ostryAVyvojovyGrafMajiKliceAUlozisteKlicu() {
        for (vstupy in listOf(vyvoj, ostry)) {
            sGrafem(vstupy) { koin ->
                assertNotNull(koin.getOrNull<UlozisteKlicu>())
                assertIs<SpravaKlicuPlatforma>(koin.get<SpravaKlicu>())
                assertNotNull(koin.get<FabrikaEet>())
                assertSame(SESTAVOVAC_QR_SKUTECNY, koin.get<SestavovacQr>())
            }
        }
    }

    /** Přehozený příznak by v ostré pokladně skryl čekající tržby i zálohu a změnil účtenku na výtisk. */
    @Test
    fun nahraduFrontyAZalohyDostaneJenZkouska() {
        for ((vstupy, ocekavano) in listOf(vyvoj to false, ostry to false, zkouska to true)) {
            sGrafem(vstupy) { koin ->
                assertEquals(ocekavano, assertIs<ZdrojJadraRelace>(koin.get<ZdrojJadra>()).zkusebni)
                assertEquals(ocekavano, koin.get<ZdrojTextuUctenky>().zkusebni)
            }
        }
    }

    /** Zkouška nikdy nečte vlastní logo a texty účtenky z DB (docs/51 kap. 9); ostatní provozy ano. */
    @Test
    fun vzhledUctenkySeCtePouzeMimoZkousku() {
        fun overene(v: VstupyPojistky) = assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(v)).overene
        assertFalse(cistVzhledUctenky(overene(zkouska)))
        assertTrue(cistVzhledUctenky(overene(vyvoj)))
        assertTrue(cistVzhledUctenky(overene(ostry)))
    }

    @Test
    fun zkusebniGrafOdmitaKazdyImportKlice() = sGrafem(zkouska) { koin ->
        val klice = koin.get<SpravaKlicu>()
        assertEquals(emptySet(), klice.zapsaneVTomtoBehu())
        assertEquals(false, klice.smaz(EetEnvironment.PLAYGROUND, "alias"))
        // žádný uložený klíč neexistuje ani nepodepisuje
        assertTrue(klice.overUlozeny(EetEnvironment.PLAYGROUND, "alias", ByteArray(1)) is OvereniKlice.Chyba)
        // `uloz` se tu zavolat nedá: OverenyCertifikat a NactenyP12 mají v `eet` interní konstruktor bez testovací
        // továrny (změna `eet` je mimo rozsah T1); odmítnutí je jediný řádek `ZkusebniSpravaKlicu.uloz`
    }

    @Test
    fun zablokovanoGrafNeobsahujeAniJedenZGrafu() {
        val stav = StavStartu.Zablokovano(cz.ok3nko.pokladna.prostredi.DuvodBlokace.JINY_PROCES, "release")
        val app = koinApplication { modules(modulyGrafu(stav)) }
        try {
            assertNull(app.koin.getOrNull<SpravaKlicu>())
            assertNull(app.koin.getOrNull<SestavovacQr>())
            assertNull(app.koin.getOrNull<FabrikaEet>())
        } finally {
            app.close()
        }
    }
}
