@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Kopie pro systémové uložení (iOS, docs/53 Q14 B, rozhodnutí autora 26. 12. 2026): tok ji připraví před výběrem,
 * po výběru ji smaže **před** ověřením a bez smazání ověření nespustí. Android (výchozí no-op) se nemění.
 */
class TokUlozeniKopieTest {
    private val rocni = PrikazExportu.Rocni(2027, null)
    private val nazev = "pokladna_TEST_2027_e11_v1.csv"

    private fun TestScope.tok(
        soubory: FakeSouboryExportu,
        bezici: BeziciExporty = BeziciExporty(),
        handle: SavedStateHandle = SavedStateHandle(),
    ) = TokUlozeni(
        operace = OperaceExportuCore(FakeZdroj(FakeJadro()), null, Dispatchers.Unconfined),
        soubory = soubory,
        vmScope = backgroundScope,
        aplikace = backgroundScope,
        handle = handle,
        sdilet = {},
        io = Dispatchers.Unconfined,
        bezici = bezici,
    )

    private fun ios() = FakeSouboryExportu().apply { pripravaVysledek = VysledekSouboru.Ok() }

    private fun TokUlozeni.doVyberu(cil: CilAkce = CilAkce.ULOZIT) {
        zahaj(rocni, cil)
        pokracuj()
    }

    @Test
    fun kopieSePripraviPredVyberemASmazePredOverenim() = testVm {
        val s = ios()
        val t = tok(s)
        t.doVyberu()
        assertIs<StavToku.VybratUmisteni>(t.stav.value)
        assertEquals(1, s.udalosti.size)
        assertTrue(s.udalosti.single().startsWith("priprav:$nazev:"))
        t.launcherSpusten()
        t.umisteniVybrano(TestoveUmisteni)
        assertEquals(VysledekToku.Overeno("3fa81c0e"), assertIs<StavToku.Hotovo>(t.stav.value).vysledek)
        assertEquals(listOf("uvolni:$nazev", "zapis", "precti"), s.udalosti.drop(1))
        assertFalse(t.drziBajty)
    }

    @Test
    fun kopieKteraNejdeSmazatOvereniNespusti() = testVm {
        val s = ios().apply { uvolneniVysledek = false }
        val t = tok(s)
        t.doVyberu()
        t.launcherSpusten()
        t.umisteniVybrano(TestoveUmisteni)
        assertEquals(ChybaToku.Zapis, assertIs<StavToku.Chyba>(t.stav.value).chyba)
        assertEquals(0, s.pocetZapisu)
        assertEquals(0, s.pocetPrecti)
        assertFalse(t.drziBajty)
    }

    @Test
    fun chybaPripravyKopieJeChybaPripravyBezVyberu() = testVm {
        for ((vysledek, chyba) in listOf(
            VysledekSouboru.Chyba("Zapis") to ChybaToku.Priprava,
            VysledekSouboru.NeplatnyNazev to ChybaToku.NeplatnyNazev,
            VysledekSouboru.NeplatnyCil to ChybaToku.Priprava,
            VysledekSouboru.Chyba(TYP_NEPODPOROVANO) to ChybaToku.Nepodporovano,
        )) {
            val s = FakeSouboryExportu().apply { pripravaVysledek = vysledek }
            val t = tok(s)
            t.doVyberu()
            assertEquals(chyba, assertIs<StavToku.Chyba>(t.stav.value).chyba, "$vysledek")
            assertFalse(t.drziBajty)
            assertEquals(0, s.pocetZapisu)
        }
    }

    @Test
    fun zrusenyVyberKopiiSmaze() = testVm {
        val s = ios()
        val t = tok(s)
        t.doVyberu()
        t.launcherSpusten()
        t.umisteniVybrano(null)
        assertEquals(StavToku.Klid, t.stav.value)
        assertEquals("uvolni:$nazev", s.udalosti.last())
        assertEquals(0, s.pocetZapisu)
    }

    @Test
    fun jizBeziPoVyberuKopiiSmazeANicNecte() = testVm {
        val bezici = BeziciExporty()
        val brana = CompletableDeferred<Unit>()
        val prvniSoubory = FakeSouboryExportu().apply { branaZapis = brana }
        val prvni = tok(prvniSoubory, bezici)
        prvni.doVyberu()
        val s = ios()
        val druha = tok(s, bezici)
        // druhá obrazovka se dostane do výběru dřív, než první zaregistruje zápis
        druha.doVyberu()
        assertIs<StavToku.VybratUmisteni>(druha.stav.value)
        prvni.launcherSpusten()
        prvni.umisteniVybrano(TestoveUmisteni)
        druha.launcherSpusten()
        druha.umisteniVybrano(TestoveUmisteni)
        assertEquals(ChybaToku.JizBezi, assertIs<StavToku.Chyba>(druha.stav.value).chyba)
        assertEquals("uvolni:$nazev", s.udalosti.last())
        assertEquals(0, s.pocetPrecti)
        brana.complete(Unit)
    }

    @Test
    fun sdileniKopiiProUlozeniNepripravuje() = testVm {
        val s = ios()
        val t = tok(s)
        t.doVyberu(CilAkce.SDILET)
        assertIs<StavToku.Hotovo>(t.stav.value)
        assertTrue(s.udalosti.isEmpty())
        assertEquals(1, s.kopie.size)
    }

    @Test
    fun obnovaVeFaziVybratPripraviKopiiZnovu() = testVm {
        val handle = SavedStateHandle()
        val s = ios()
        tok(s, handle = handle).doVyberu()
        // smrt procesu ve výběru: nový tok obsah i kopii připraví znovu
        val s2 = ios()
        val obnoveny = tok(s2, handle = handle)
        assertIs<StavToku.VybratUmisteni>(obnoveny.stav.value)
        assertEquals(1, s2.udalosti.count { it.startsWith("priprav:$nazev:") })
    }

    @Test
    fun vyjimkaPripravyJePripravaAVyjimkaUvolneniJeZapisBezCteni() = testVm {
        val s1 = ios().apply { pripravaVyjimka = IllegalStateException("x") }
        val t1 = tok(s1)
        t1.doVyberu()
        assertEquals(ChybaToku.Priprava, assertIs<StavToku.Chyba>(t1.stav.value).chyba)
        assertFalse(t1.drziBajty)
        val s2 = ios().apply { uvolneniVyjimka = IllegalStateException("x") }
        val t2 = tok(s2)
        t2.doVyberu()
        t2.launcherSpusten()
        t2.umisteniVybrano(TestoveUmisteni)
        assertEquals(ChybaToku.Zapis, assertIs<StavToku.Chyba>(t2.stav.value).chyba)
        assertEquals(0, s2.pocetZapisu)
        assertEquals(0, s2.pocetPrecti)
    }

    @Test
    fun zanikViewModeluVeVyberuKopiiSmaze() = testVm {
        val s = ios()
        val vm = CoroutineScope(backgroundScope.coroutineContext + Job())
        val t = TokUlozeni(
            operace = OperaceExportuCore(FakeZdroj(FakeJadro()), null, Dispatchers.Unconfined),
            soubory = s,
            vmScope = vm,
            aplikace = backgroundScope,
            handle = SavedStateHandle(),
            sdilet = {},
            io = Dispatchers.Unconfined,
        )
        t.doVyberu()
        assertIs<StavToku.VybratUmisteni>(t.stav.value)
        vm.cancel()
        assertEquals("uvolni:$nazev", s.udalosti.last())
    }

    @Test
    fun zanikViewModeluPoVyberuKopiiNemazeZnovu() = testVm {
        val s = ios()
        val vm = CoroutineScope(backgroundScope.coroutineContext + Job())
        val t = TokUlozeni(
            operace = OperaceExportuCore(FakeZdroj(FakeJadro()), null, Dispatchers.Unconfined),
            soubory = s,
            vmScope = vm,
            aplikace = backgroundScope,
            handle = SavedStateHandle(),
            sdilet = {},
            io = Dispatchers.Unconfined,
        )
        t.doVyberu()
        t.launcherSpusten()
        t.umisteniVybrano(TestoveUmisteni)
        vm.cancel()
        assertEquals(1, s.udalosti.count { it.startsWith("uvolni:") })
    }

    @Test
    fun androidVychoziNoOpPoradiBezeZmeny() = testVm {
        val s = FakeSouboryExportu()
        val t = tok(s)
        t.doVyberu()
        assertIs<StavToku.VybratUmisteni>(t.stav.value)
        t.launcherSpusten()
        t.umisteniVybrano(TestoveUmisteni)
        assertIs<StavToku.Hotovo>(t.stav.value)
        assertTrue(s.udalosti.isEmpty())
        assertEquals(1, s.pocetZapisu)
        assertEquals(1, s.pocetPrecti)
    }
}
