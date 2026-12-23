package cz.ok3nko.pokladna.core.db

import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Doplňky k [SondaOchranyIosTest] (docs/52 kap. 3.4, 5.1): veřejná sonda leží v `Application Support/sonda-ochrany`
 * mimo adresář DB, má 1 B a je vyloučená ze zálohy; odepřený přístup soubor nepřepíše ani nesmaže a po obnovení
 * práv vrátí `true`; odkaz místo sondy = `null` (jiná chyba, ne „před odemčením“); příznak B5 má přednost.
 */
class SondaOchranyOkrajeIosTest {
    @AfterTest
    fun reset() = OchranaSouboruIos.resetProTest()

    private fun podpora(): String {
        val url = NSFileManager.defaultManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask)
            .first() as NSURL
        return checkNotNull(url.path)
    }

    @Test
    fun verejnaSondaMimoAdresarDbAVyloucenaZeZalohy() {
        assertEquals(true, chranenaDataDostupnaIos())
        val cesta = "${podpora()}/sonda-ochrany"
        assertTrue(platforma.jeSoubor(cesta), "sonda v Application Support")
        assertEquals(1, platforma.cti(cesta).size)
        assertEquals(true, OchranaSouboruIos.SystemoveOperace.zalohaVyloucena(cesta))
        assertFalse(platforma.existuje("${podpora()}/pokladna/sonda-ochrany"), "ne v adresáři DB")
        assertEquals(true, chranenaDataDostupnaIos(), "opakovaně")
    }

    @Test
    fun odeprenyPristupNicNemeniAPoObnoveTrue() = sCore { a ->
        val cesta = "$a/sonda-ochrany"
        assertEquals(true, sonda(cesta))
        platforma.chmod(cesta, 0)
        assertEquals(false, sonda(cesta))
        assertEquals(false, sonda(cesta), "opakovaně false, sonda se nezakládá znovu")
        assertTrue(platforma.jeSoubor(cesta), "soubor nesmazán")
        platforma.chmod(cesta, PRAVA_RW)
        assertEquals(1, platforma.cti(cesta).size, "obsah nepřepsán")
        assertEquals(true, sonda(cesta), "po zpřístupnění dat")
    }

    @Test
    fun odkazMistoSondyJeNull() = sCore { a ->
        platforma.zapis("$a/cil", byteArrayOf(1))
        platforma.symlink("$a/sonda-ochrany", "$a/cil")
        assertEquals(null, sonda("$a/sonda-ochrany"), "odkaz se nenásleduje")
        platforma.symlink("$a/visici", "$a/neexistuje")
        assertEquals(null, sonda("$a/visici"), "visící odkaz se nepřepíše novou sondou")
        assertFalse(platforma.existuje("$a/neexistuje"))
    }

    @Test
    fun priznakB5MaPrednostPredCitelnouSondou() = sCore { a ->
        platforma.zapis("$a/x.db", byteArrayOf(1))
        assertEquals(true, chranenaDataDostupnaIos())
        val spatna = object : OperaceOchrany by OchranaSouboruIos.SystemoveOperace {
            override fun nastavTridu(cesta: String) = !cesta.endsWith("x.db")
        }
        assertEquals(listOf(Problem.SOUBOR_TRIDA), OchranaSouboruIos.zajistiSoubory(a, spatna))
        assertEquals(null, chranenaDataDostupnaIos())
        OchranaSouboruIos.resetProTest()
        assertEquals(true, chranenaDataDostupnaIos(), "nový běh procesu")
    }

    private companion object {
        const val PRAVA_RW = 0x180 // 0600
    }
}
