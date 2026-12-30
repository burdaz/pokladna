package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.db.maSouboryProstredi
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.pozadi.DB_PG
import cz.ok3nko.pokladna.pozadi.DruhUlohy
import cz.ok3nko.pokladna.pozadi.FakeDokonceni
import cz.ok3nko.pokladna.pozadi.KoinZdrojKontextuUlohy
import cz.ok3nko.pokladna.pozadi.ObsluhaUlohy
import cz.ok3nko.pokladna.pozadi.OtevreniProUlohu
import cz.ok3nko.pokladna.pozadi.PG
import org.koin.mp.KoinPlatform
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * docs/56 kap. 5.1: úloha `BGTaskScheduler` během zkoušky pracuje s ostrým grafem. Zkušební graf nemá iOS plánovač;
 * kdyby se obsluha dostala k němu, zrušila by všechny naplánované úlohy a tržby by se na pozadí nedoslaly.
 */
class ObsluhaUlohyPriZkouseTest {
    private val domov = TestovaciDomov()

    @AfterTest
    fun uklid() = domov.smaz()

    @Test
    fun ulohaBehemZkouskyPouzijeOstryGraf() = vRealnemCase {
        val graf = OstryGrafIos(globalni = true)
        try {
            val ostra = graf.otevri()
            ostra.prodejKavu()
            val beh = graf.zacniZkousku()
            val zkouska = beh.cekejNaJadro()

            // týž zdroj grafu jako v registraci úloh
            val zdroj = KoinZdrojKontextuUlohy { KoinPlatform.getKoinOrNull() }
            val kontext = assertNotNull(zdroj.kontext())
            assertSame(graf.planovac, kontext.planovac)
            assertSame(ostra.fronta, assertIs<OtevreniProUlohu.Ok>(kontext.otevri(DB_PG)).fronta)

            for (druh in DruhUlohy.entries) {
                val dokonceni = FakeDokonceni()
                ObsluhaUlohy(zdroj, graf.ulohy, { true }, { 0 }, null).obsluz(druh, dokonceni.uloha)
                assertEquals(listOf(true), dokonceni.konce, "$druh")
            }
            assertEquals(0, graf.ulohy.zruseno)
            assertSame(ostra, graf.relace.otevrena(PG))
            assertEquals(1, ostra.pocetTrzeb())
            assertEquals(0, zkouska.pocetTrzeb())

            // protikus: ze zkušebního grafu by obsluha kontext nedostala a úlohy zrušila
            assertNull(KoinZdrojKontextuUlohy { beh.koin }.kontext())
            ObsluhaUlohy(KoinZdrojKontextuUlohy { beh.koin }, graf.ulohy, { true }, { 0 }, null)
                .obsluz(DruhUlohy.OBNOVA, FakeDokonceni().uloha)
            assertEquals(1, graf.ulohy.zruseno)
            assertEquals(true, ulozisteDbZkousky().maSouboryProstredi(PG))
        } finally {
            graf.zavri()
        }
    }
}
