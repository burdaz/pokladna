package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.NavrhMazani
import cz.ok3nko.pokladna.core.mazani.PrehledMazani
import cz.ok3nko.pokladna.core.mazani.RocniMazani
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

/** Výběr mazání, který používá `JadroCore` (docs/48 kap. 10): zkouška se k `core` nedostane. */
class ZkusebniMazaniTest {
    private var volani = 0

    private val skutecne = object : RocniMazani {
        override suspend fun prehled(rok: Int): MazaniVysledek<PrehledMazani> = zavolano()

        override suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray): MazaniVysledek<NavrhMazani> = zavolano()

        override suspend fun smaz(navrh: NavrhMazani, opsanyRok: String): MazaniVysledek<SmazanyRok> = zavolano()

        override suspend fun smazane(): MazaniVysledek<List<SmazanyRok>> = zavolano()

        private fun zavolano(): MazaniVysledek<Nothing> {
            volani++
            return MazaniVysledek.NeverohodnyCas
        }
    }

    @Test
    fun zkouskaDostaneVypnute() = testVm {
        val m = mazaniProUi(zkusebni = true, skutecne = skutecne)
        assertSame(MazaniVypnute, m)
        assertEquals(MazaniVysledek.JenOvereni, m.prehled(2027))
        assertEquals(MazaniVysledek.Ok(emptyList()), m.smazane())
        assertEquals(0, volani)
    }

    @Test
    fun ostryProvozVolaCore() = testVm {
        val m = mazaniProUi(zkusebni = false, skutecne = skutecne)
        assertIs<MazaniCore>(m)
        assertEquals(MazaniVysledek.NeverohodnyCas, m.prehled(2027))
        assertEquals(1, volani)
    }
}
