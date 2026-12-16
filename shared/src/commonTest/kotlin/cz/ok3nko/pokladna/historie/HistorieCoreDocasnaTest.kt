package cz.ok3nko.pokladna.historie

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.jadro.FakeFronta
import cz.ok3nko.pokladna.jadro.historie.FiltrHistorie
import cz.ok3nko.pokladna.jadro.historie.HistorieCoreDocasna
import cz.ok3nko.pokladna.jadro.historie.HistorieVysledek
import cz.ok3nko.pokladna.jadro.testVm
import kotlin.test.Test
import kotlin.test.assertEquals

class HistorieCoreDocasnaTest {
    @Test
    fun ctenaNejsouNapojena() = testVm {
        val h = HistorieCoreDocasna(FakeFronta())
        assertEquals(HistorieVysledek.Nenapojeno, h.seznam(FiltrHistorie(), null, 30))
        assertEquals(HistorieVysledek.Nenapojeno, h.detail(TrzbaId(1)))
    }

    @Test
    fun zasahyJdouDoFrontySkutecne() = testVm {
        val f = FakeFronta()
        val h = HistorieCoreDocasna(f)
        f.vysledekZnovu = ZasahVysledek.Ok
        assertEquals(ZasahVysledek.Ok, h.znovuZaradit(TrzbaId(9)))
        assertEquals(listOf(TrzbaId(9)), f.znovuZarazene)
        assertEquals(ZasahVysledek.Ok, h.uvolnitBlokaci(Blokace.SYSTEMOVA))
        assertEquals(listOf(Blokace.SYSTEMOVA), f.uvolnene)
    }

    @Test
    fun hromadneZatimNejde() = testVm {
        val v = HistorieCoreDocasna(FakeFronta()).znovuZaraditVse()
        assertEquals(0, v.pocet)
        assertEquals(ZasahVysledek.Chyba("Nenapojeno"), v.vysledek)
    }
}
