@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.platform.ParametryEet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** docs/45 kap. 3.2, 4: zkušební režim nikdy neodesílá ani nepodepisuje, ani při uměle vloženém certifikátu. */
class BezOdesilaniTest {
    @Test
    fun tovarnaAPodepisovacHodiIllegalArgument() {
        val p = ParametryEet.bezOdesilani(FakePlanovac(), 7)
        for (prostredi in EetEnvironment.entries) {
            assertFailsWith<IllegalArgumentException> { p.odesilace.vytvor(prostredi) }
            assertFailsWith<IllegalArgumentException> { p.klice.podepisovac(prostredi, "alias", ByteArray(1)) }
        }
        assertEquals(7, p.verzeAplikace)
    }

    /** Prodej s certifikátem v DB: žádné volání odesílače ani podpisu a žádný řádek `pokus_odeslani`. */
    @Test
    fun prodejSUmeleVlozenymCertifikatemNicNeodesle() = sCore { a ->
        val f = FrontaTest(a)
        f.o.eet = ParametryEet.bezOdesilani(f.eet.planovac, 7)
        val c = f.otevri(trzeb = 0, cert = true)
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        val v = realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertIs<VysledekDavky.Blokovano>(v)
        assertEquals(VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO), v)
        assertEquals(emptyList(), c.pokusy())
        assertEquals(0, f.odesilac.pocet)
        assertEquals(0, f.eet.klice.podepisovacu.load())
        assertEquals(0, f.eet.tovarna.vytvoreni.load())
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
    }
}
