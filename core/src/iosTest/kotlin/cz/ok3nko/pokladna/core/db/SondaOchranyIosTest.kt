package cz.ok3nko.pokladna.core.db

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Sonda chráněných dat (docs/52 kap. 3.4, 5.5, Q5 A): `true` u čitelné sondy (založí se, vyloučená ze zálohy),
 * `false` při odepřeném přístupu, `null` při jiné chybě a při neopravitelné třídě souboru DB (B5, test
 * v [OchranaSouboruIosTest]).
 */
class SondaOchranyIosTest {
    @AfterTest
    fun reset() = OchranaSouboruIos.resetProTest()

    @Test
    fun sondaSeZalozIAJeCitelna() = sCore { a ->
        val cesta = "$a/podpora/sonda-ochrany"
        assertEquals(true, sonda(cesta))
        assertTrue(platforma.jeSoubor(cesta))
        assertEquals(1, platforma.cti(cesta).size)
        assertEquals(true, OchranaSouboruIos.SystemoveOperace.vyloucenoZeZalohy(cesta), "vyloučená ze zálohy")
        assertEquals(true, sonda(cesta), "opakované volání")
    }

    @Test
    fun odeprenyPristupJeFalse() = sCore { a ->
        val cesta = "$a/sonda-ochrany"
        assertEquals(true, sonda(cesta))
        platforma.chmod(cesta, 0)
        assertEquals(false, sonda(cesta), "EACCES = jako před prvním odemčením")
    }

    @Test
    fun jinaChybaJeNull() = sCore { a ->
        platforma.zapis("$a/soubor", byteArrayOf(1))
        assertEquals(null, sonda("$a/soubor/sonda-ochrany"), "ENOTDIR")
        platforma.mkdir("$a/adresar")
        assertEquals(null, sonda("$a/adresar"), "místo souboru adresář")
    }

    @Test
    fun verejnaSondaVAplikaci() {
        assertEquals(true, chranenaDataDostupnaIos())
    }
}
