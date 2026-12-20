package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.ViewModel
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** docs/45 kap. 3.5, 4: ostrá navigace se po zkoušce nesloží v žádném stavu evidence. */
class BranaNavratuTest {
    private val zalozeni = listOf(null, false, true)

    @Test
    fun ostraNavigaceJenKdyzZnackaPrukazneNeni() {
        for (znacka in StavZnacky.entries) {
            for (z in zalozeni) {
                assertEquals(znacka == StavZnacky.NENI, brana(znacka, z) == Brana.OTEVRENA, "$znacka × $z")
            }
        }
    }

    @Test
    fun predOverenimZnackySeJenNacita() {
        zalozeni.forEach { assertEquals(Brana.NACITAM, brana(StavZnacky.NEZJISTENO, it), "$it") }
    }

    @Test
    fun poZkousceRozhodneStavOstrePokladny() {
        assertEquals(Brana.NACITAM, brana(StavZnacky.JE, null))
        assertEquals(Brana.NENASTAVENO, brana(StavZnacky.JE, false))
        assertEquals(Brana.PRECHOD, brana(StavZnacky.JE, true))
    }

    /** Pokladna založená až po prvním návratu (stav Startu se nepřepočítá): příště už „teď jste v ostrém provozu“. */
    @Test
    fun zalozeniPokladnySeVzdyCteZnovu() = runTest {
        val jadro = FakeJadro().apply { cteniPokladny = CtenaPokladna.Zadna }
        val zdroj = FakeZdroj(StavJadra.ZadnaDb())
        assertFalse(ostraPokladnaZalozena(zdroj))
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro)
        assertFalse(ostraPokladnaZalozena(zdroj))
        jadro.cteniPokladny = CtenaPokladna.Existuje(UdajePokladny("CZ00000019", 1, "MOBIL-ABCD", 2_000))
        assertTrue(ostraPokladnaZalozena(zdroj))
        // nečitelná pokladna ani chyba evidence nesmí vést na „pokladna není nastavená“
        jadro.cteniPokladny = CtenaPokladna.Nedostupna
        assertTrue(ostraPokladnaZalozena(zdroj))
        zdroj.stavFlow.value = StavJadra.Chyba(OtevreniVysledek.Poskozena("x", true))
        assertTrue(ostraPokladnaZalozena(zdroj))
    }

    @Test
    fun zalozeniCekaNaOtevreniEvidence() = runTest {
        val zdroj = FakeZdroj(StavJadra.Otevira)
        val vysledek = async { ostraPokladnaZalozena(zdroj) }
        testScheduler.runCurrent()
        assertFalse(vysledek.isCompleted)
        zdroj.stavFlow.value = StavJadra.Otevreno(FakeJadro())
        assertTrue(vysledek.await())
    }

    /** Starý `ProdejViewModel` by po návratu ze zkoušky dál odebíral společnou `ProdejRelace`. */
    @Test
    fun poZkousceSeViewModelyOstreCastiZahodi() {
        class Vm : ViewModel() {
            var zrusen = false

            override fun onCleared() {
                zrusen = true
            }
        }
        val drzak = DrzakOstreCasti()
        val puvodni = drzak.vlastnik
        val vm = Vm()
        puvodni.viewModelStore.put("prodej", vm)
        assertSame(puvodni, drzak.vlastnik)
        drzak.zahod()
        assertTrue(vm.zrusen)
        assertNotSame(puvodni, drzak.vlastnik)
        assertNull(drzak.vlastnik.viewModelStore["prodej"])
    }
}
