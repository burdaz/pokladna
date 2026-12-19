@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** docs/44 kap. 7: oprava evidenční jednotky a ID pokladny při čekající tržbě. */
class UpravaPokladnyFrontaTest {
    /**
     * Čekající tržba odejde s původní jednotkou a ID (stejná `Data` při každém pokusu), nová s novými; číselná řada
     * pokračuje, takže se šestice pro jednoznačnost u FS nemůže zopakovat.
     */
    @Test
    fun cekajiciTrzbaMaPuvodniUdajeNovaNove() = sCore { a ->
        val f = FrontaTest(a)
        f.odesilac.skript(nedoruceno)
        val c = f.otevri(trzeb = 0)
        val stara = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { f.odesilac.pocet >= 1 && !c.frontaImpl.pruchodBezi }

        val nove = UdajePokladny(EIC, 21, "STANEK2", 2000)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(nove, emptySet()))

        f.odesilac.skript(prijatoPg())
        val nova = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        realne { c.fronta.zpracuj(cz.ok3nko.pokladna.core.model.Spoustec.RUCNE) }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }

        val data = f.odesilac.pripravene.load().map { it.second }
        val dataStare = data.filter { "porad_cis=\"${stara.poradCis}\"" in it }
        val dataNove = data.filter { "porad_cis=\"${nova.poradCis}\"" in it }
        assertTrue(dataStare.size >= 2, "nedoručená se opakovala")
        assertEquals(1, dataStare.toSet().size)
        assertTrue("id_jednotky=\"1\"" in dataStare.first() && "id_pokl=\"pokl-1\"" in dataStare.first())
        assertTrue("id_jednotky=\"21\"" in dataNove.single() && "id_pokl=\"STANEK2\"" in dataNove.single())
        assertEquals(stara.poradCis.toLong() + 1, nova.poradCis.toLong())
    }
}
