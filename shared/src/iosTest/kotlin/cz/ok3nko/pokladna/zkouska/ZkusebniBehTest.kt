package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.drziZkusebniInstanci
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.db.zavriZkusebniInstanci
import cz.ok3nko.pokladna.core.platform.NepodporovanyTrezor
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.platform.zarizeniTrezor
import cz.ok3nko.pokladna.di.FabrikaEet
import cz.ok3nko.pokladna.di.FalesnyTrezor
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.di.PlatformaPozadi
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.StavStartu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import org.koin.core.error.NoDefinitionFoundException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * docs/56 kap. 3.1–3.4: zkušební graf vznikne jen za podmínek pojistky, neobsahuje nic, co odesílá nebo podepisuje,
 * a jeho konec po sobě v procesu nic nenechá. Je v `iosTest`, protože úložiště DB umí vytvořit jen platforma.
 */
class ZkusebniBehTest {
    private val domov = TestovaciDomov()
    private val behy = mutableListOf<ZkusebniBeh>()

    @AfterTest
    fun uklid() {
        vRealnemCase {
            behy.forEach {
                it.zavriEvidenci()
                it.zavriGraf()
            }
            ulozisteDbZkousky().zavriZkusebniInstanci()
        }
        domov.smaz()
    }

    private fun ZkusebniBeh?.vznikl(): ZkusebniBeh = assertNotNull(this).also { behy += it }

    private fun platforma(
        uloziste: () -> UlozisteDb = ::ulozisteDbZkousky,
        trezor: ZarizeniTrezor = NepodporovanyTrezor,
        produkcePovolena: Boolean = false,
        prepinac: PrepinacZkousky = PrepinacNedostupny,
    ) = PlatformaPozadi(
        ulozisteDb = uloziste,
        trezor = { trezor },
        hodiny = RucniHodiny(),
        stavPopredi = RizenePopredi(),
        pozadi = PlanovacPozadiLog(null),
        verzeAplikace = { 1 },
        produkcePovolena = produkcePovolena,
        prepinacZkousky = prepinac,
    )

    // --- vznik ---

    @Test
    fun vznikneJenZeZkusebnihoProstredi() {
        val zakazane = listOf(
            stavHlavni(ladici = true),
            stavHlavni(ladici = false),
            StavStartu.Zablokovano(DuvodBlokace.PRODUKCE_NA_SIMULATORU, "release"),
        )
        for (stav in zakazane) assertNull(novyZkusebniBeh(stav), "$stav")
        for (ladici in listOf(true, false)) novyZkusebniBeh(stavZkousky(ladici)).vznikl()
        assertFalse(domov.existuje("zkouska"), "sestavení grafu nic neotevírá")
    }

    @Test
    fun nevznikneSPlatformouKteraNeniZkusebni() {
        // protikus: tatáž platforma bez jediné odchylky projde
        novyZkusebniBeh(platforma = platforma()).vznikl()
        val odchylky = mapOf(
            "stejný adresář" to platforma(uloziste = ::ulozisteDb),
            "jiný trezor" to platforma(trezor = FalesnyTrezor),
            "Keychain" to platforma(trezor = zarizeniTrezor()),
            "PRODUKCE" to platforma(produkcePovolena = true),
            "zkouška ve zkoušce" to platforma(prepinac = PrepinacZkouskyOstry(FakeOperaceZkousky())),
        )
        for ((co, p) in odchylky) {
            for (ladici in listOf(true, false)) {
                assertNull(novyZkusebniBeh(stavZkousky(ladici), platforma = p), "$co, ladicí=$ladici")
            }
        }
        // rozhoduje adresář ostré evidence, ne jméno `pokladna`
        assertNull(novyZkusebniBeh(platforma = platforma(), ostra = ulozisteDbZkousky()))
    }

    // --- obsah grafu ---

    @Test
    fun grafNicNeodesilaAniNepodepisuje() {
        for (ladici in listOf(true, false)) {
            val koin = novyZkusebniBeh(stavZkousky(ladici)).vznikl().koin
            assertNull(koin.getOrNull<UlozisteKlicu>())
            val eet = koin.get<FabrikaEet>().vytvor(koin.get<PlanovacOdesilani>(), 7)
            for (p in EetEnvironment.entries) {
                assertFailsWith<IllegalArgumentException> { eet.odesilace.vytvor(p) }
                assertFailsWith<IllegalArgumentException> { eet.klice.podepisovac(p, "a", ByteArray(1)) }
            }
            assertIs<PlanovacPozadiLog>(koin.get<PlanovacPozadi>())
            assertSame<ZarizeniTrezor>(NepodporovanyTrezor, koin.get())
            assertEquals(EetEnvironment.PLAYGROUND, koin.get<RelaceDb>().prostredi)
            assertSame(StavRelace.Neotevreno, koin.get<RelaceDb>().stav.value)
            // chybějící služba je chyba, nikdy náhrada odjinud
            assertFailsWith<NoDefinitionFoundException> { koin.get<BehZkousky>() }
        }
    }

    // --- konec ---

    private class Vm(private val priKonci: () -> Unit = {}) : ViewModel() {
        var vycisteno = 0

        override fun onCleared() {
            vycisteno++
            priKonci()
        }
    }

    private suspend fun otevreny(): Pair<ZkusebniBeh, StavRelace.Otevreno> {
        val b = novyZkusebniBeh(popredi = RizenePopredi(viditelne = true)).vznikl()
        val stav = b.koin.get<RelaceDb>().stav
        b.start()
        cekejAz("otevření zkušební DB") { stav.value is StavRelace.Otevreno || stav.value is StavRelace.Chyba }
        return b to assertIs<StavRelace.Otevreno>(stav.value)
    }

    @Test
    fun konecZavreDbViewModelyIScope() = vRealnemCase {
        val (b, otevreno) = otevreny()
        assertTrue(domov.existuje("zkouska/pokladna-playground.db"))
        assertFalse(domov.existuje("pokladna"), "zkouška založila jen svůj adresář")
        val relace = b.koin.get<RelaceDb>()
        val scope = b.koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
        val vm = Vm()
        b.vlastnikVm.viewModelStore.put("vm", vm)

        // graf musí po zavření evidence ještě žít: nad ním může být složený strom
        repeat(2) { b.zavriEvidenci() }
        assertEquals(ZdraviDb.ZAVRENA, otevreno.core.zdravi.value)
        assertFalse(ulozisteDbZkousky().drziZkusebniInstanci())
        assertNull(relace.otevrena(EetEnvironment.PLAYGROUND))
        assertEquals(1, vm.vycisteno)
        assertEquals(emptySet(), b.vlastnikVm.viewModelStore.nazvy())
        assertFalse(scope.isActive)
        assertEquals(OtevreniVysledek.NeocekavanaChyba("RelaceUkoncena"), relace.znovuOtevrit())
        assertFalse(b.zavreny)
        assertSame(relace, b.koin.get<RelaceDb>())

        // strom, který konec evidence přežil, založí nový ViewModel; ten musí skončit s grafem
        val pozdni = Vm()
        b.vlastnikVm.viewModelStore.put("vm", pozdni)
        repeat(2) { b.zavriGraf() }
        assertTrue(b.zavreny)
        assertEquals(1, pozdni.vycisteno)
        b.zavriEvidenci() // pozdní volání nad zavřeným grafem
    }

    private fun ViewModelStore.nazvy(): Set<String> = setOf("vm").filter { get(it) != null }.toSet()

    /** Neotevřená zkouška (selhání, okamžitý konec) se zavře stejně. */
    @Test
    fun konecBezOtevreneDb() = vRealnemCase {
        val b = novyZkusebniBeh().vznikl()
        val scope = b.koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
        b.zavriEvidenci()
        assertFalse(scope.isActive)
        b.zavriGraf()
        assertTrue(b.zavreny)
        assertFalse(domov.existuje("zkouska"))
    }

    /** Chyba při úklidu ViewModelů nesmí shodit proces s ostrou evidencí ani přeskočit zbytek konce. */
    @Test
    fun chybaViewModeluKonecNezastavi() = vRealnemCase {
        val (b, otevreno) = otevreny()
        val scope = b.koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
        b.vlastnikVm.viewModelStore.put("vm", Vm { error("onCleared") })
        b.zavriEvidenci()
        assertEquals(ZdraviDb.ZAVRENA, otevreno.core.zdravi.value)
        assertFalse(scope.isActive)
        b.zavriGraf()
        assertTrue(b.zavreny)
    }

    /** Každý běh má vlastní ViewModely a graf. */
    @Test
    fun dvaBehyNicNesdili() {
        val a = novyZkusebniBeh().vznikl()
        val b = novyZkusebniBeh().vznikl()
        val vm = Vm()
        a.vlastnikVm.viewModelStore.put("vm", vm)
        assertNull(b.vlastnikVm.viewModelStore["vm"])
        assertNotSame(a.koin.get<RelaceDb>(), b.koin.get<RelaceDb>())
        // potvrzený konec jednoho běhu nesmí ukončit druhý
        a.koin.get<KonecZkousky>().ukonci()
        assertTrue(a.ukonceno.value)
        assertFalse(b.ukonceno.value, "běhy sdílejí KonecZkousky")
    }
}
