package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.ViewModel
import cz.ok3nko.pokladna.start.DruhChybyEvidence
import cz.ok3nko.pokladna.start.StartStav
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** docs/45 kap. 3.5, 4: ostrá navigace se po zkoušce nesloží v žádném stavu evidence. */
class BranaNavratuTest {
    private val evidence = DruhChybyEvidence.entries.map { StartStav.Evidence(it, null) }
    private val stavy =
        listOf(StartStav.Nacitam, StartStav.Onboarding, StartStav.Prodej, StartStav.BlokaceDb) + evidence

    @Test
    fun ostraNavigaceJenKdyzZnackaPrukazneNeni() {
        for (znacka in StavZnacky.entries) {
            for (start in stavy) {
                val otevrena = brana(znacka, start) == Brana.OTEVRENA
                assertEquals(znacka == StavZnacky.NENI, otevrena, "$znacka × $start")
            }
        }
    }

    @Test
    fun predOverenimZnackySeJenNacita() {
        stavy.forEach { assertEquals(Brana.NACITAM, brana(StavZnacky.NEZJISTENO, it), "$it") }
    }

    @Test
    fun poZkousceRozhodneStavOstrePokladny() {
        assertEquals(Brana.NACITAM, brana(StavZnacky.JE, StartStav.Nacitam))
        assertEquals(Brana.NENASTAVENO, brana(StavZnacky.JE, StartStav.Onboarding))
        // pokladna existuje, nebo ji nejde přečíst: vždy „teď jste v ostrém provozu“
        (listOf(StartStav.Prodej, StartStav.BlokaceDb) + evidence).forEach {
            assertEquals(Brana.PRECHOD, brana(StavZnacky.JE, it), "$it")
        }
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
