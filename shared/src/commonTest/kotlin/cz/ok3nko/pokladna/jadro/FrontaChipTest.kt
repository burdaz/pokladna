@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlin.test.Test
import kotlin.test.assertEquals

class FrontaChipTest {
    private val klid = TestovaciTovarny.stavFronty { it.copy(posledniPrijeti = 100) }

    @Test
    fun pocatecniStavJeNeutralniNeZeleny() {
        // před prvním přepočtem (REQ 14) hodnoty nic netvrdí: „Zjišťuji stav…“
        assertEquals(ChipFronty.Zjistuji, chipFronty(StavFronty.POCATECNI))
        assertEquals(BarvaChipu.NEUTRALNI, chipFronty(StavFronty.POCATECNI).barva)
    }

    @Test
    fun prepocteneAPrazdneJeNicNeceka() {
        assertEquals(ChipFronty.NicNeceka, chipFronty(TestovaciTovarny.stavFronty()))
    }

    @Test
    fun nepripocteneZachovavaVypnuteOdesilani() {
        val f = StavFronty.POCATECNI.copy(aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.POSKOZENA))
        assertEquals(ChipFronty.OdesilaniVypnuto, chipFronty(f))
    }

    @Test
    fun zelenaJenPriUplnePodmince() {
        assertEquals(ChipFronty.VseEvidovano, chipFronty(klid))
        assertEquals(BarvaChipu.ZELENA, chipFronty(klid).barva)
    }

    @Test
    fun cervenaPrebijiZelenou() {
        assertEquals(ChipFronty.ZasahNutny, chipFronty(klid.copy(odmitnute = 1)))
        assertEquals(ChipFronty.ZasahNutny, chipFronty(klid.copy(blokace = setOf(Blokace.PODPIS))))
        assertEquals(ChipFronty.ZasahNutny, chipFronty(klid.copy(po48h = 1, cekajici = 1)))
        assertEquals(
            ChipFronty.OdesilaniVypnuto,
            chipFronty(klid.copy(aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.POSKOZENA), odmitnute = 1)),
        )
    }

    @Test
    fun zlutaANeutralniPocet() {
        assertEquals(ChipFronty.CekaPres24h(2), chipFronty(klid.copy(po24h = 2, cekajici = 2)))
        assertEquals(ChipFronty.CekaPres24h(1), chipFronty(klid.copy(opakovana8 = 1, cekajici = 1)))
        assertEquals(ChipFronty.Ceka(3), chipFronty(klid.copy(cekajici = 3)))
        assertEquals(BarvaChipu.ZLUTA, chipFronty(klid.copy(po24h = 1)).barva)
    }
}
