package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** docs/45 kap. 3.3: náhrada fronty ve zkoušce, nic nečeká, nic neblokuje, nic se neodesílá. */
class ZkusebniFrontaTest {
    private val f = ZkusebniFronta()

    @Test
    fun stavJeNepotrebnyAPrepocteny() = runTest {
        val s = f.stav.value
        assertTrue(s.prepocteno)
        assertEquals(0, s.cekajici + s.odmitnute + s.po24h + s.po48h + s.vBudoucnosti + s.opakovana8)
        assertTrue(s.blokace.isEmpty())
        assertEquals(null, s.posledniPrijeti)
        // chip fronty by jinak ukázal „Čeká“ nebo „Zjišťuji stav“
        assertEquals(ChipFronty.NicNeceka, chipFronty(s, ZdraviDb.OK))
        assertTrue(!s.odesilaniStoji())
        assertEquals(0, s.cekajiciPres24h())
    }

    @Test
    fun stavTrzbyNikdyNekonciAJeBezKodu() = runTest {
        // flow, který skončí, by Potvrzení vyložilo jako „Načítám“ (docs: onCompletion → null)
        assertEquals(StavEetTrzby.Neexistuje, f.stavTrzby(TrzbaId(1)).first())
    }

    @Test
    fun nicSeNeodesilaAZasahyNicNedelaji() = runTest {
        assertIs<VysledekDavky.Neaktivni>(f.zpracuj(Spoustec.RUCNE))
        assertEquals(ZasahVysledek.NeniCo, f.znovuZaradit(TrzbaId(1)))
        assertEquals(0, f.znovuZaraditVse().pocet)
    }
}
