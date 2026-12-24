@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import platform.posix.lstat
import platform.posix.stat
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Proudový zápis kopie obnovy na iOS (docs/53 kap. 4.2): `O_CREAT | O_EXCL | O_NOFOLLOW`, práva 0600, celé bloky,
 * třída ochrany `CompleteUntilFirstUserAuthentication` po vytvoření i po přejmenování na DB.
 */
class ZapisProudoveIosTest {
    private val soubor = SouborDb(EetEnvironment.PLAYGROUND)
    private val tmp = soubor.obnovaTmp

    private fun prava(cesta: String): Int = memScoped {
        val st = alloc<stat>()
        check(lstat(cesta, st.ptr) == 0)
        st.st_mode.toInt() and 0x1FF
    }

    @Test
    fun zapiseBlokyNaZadanychPozicichAVratiVysledek() = vAdresari { a ->
        val u = UpravySouboruIos(a)
        val data = ByteArray(300_000) { (it % 253).toByte() }
        val v = u.zapisProudove(tmp) { z ->
            z.zapis(data, 0, 0)
            var i = 0
            while (i < data.size) {
                val n = minOf(70_001, data.size - i)
                z.zapis(data, i, n)
                i += n
            }
            "hotovo"
        }
        assertEquals("hotovo", v)
        val cesta = "$a/${tmp.nazev}"
        assertContentEquals(data, platforma.cti(cesta))
        assertEquals(0x180, prava(cesta), "0600")
    }

    @Test
    fun existujiciSouborSeNeprepise() = vAdresari { a ->
        val u = UpravySouboruIos(a)
        val cesta = "$a/${tmp.nazev}"
        platforma.zapis(cesta, byteArrayOf(1, 2, 3))
        val e = assertFailsWith<ChybaSouboruException> { u.zapisProudove(tmp) { it.zapis(ByteArray(10), 0, 10) } }
        assertEquals(ChybaSouboruException.EEXIST, e.kod)
        assertEquals(ChybaSouboruException.POSIX, e.domena)
        assertContentEquals(byteArrayOf(1, 2, 3), platforma.cti(cesta))
    }

    @Test
    fun podstrcenyOdkazSeNeotevre() = vAdresari { a ->
        val u = UpravySouboruIos(a)
        val cil = "$a/cizi.db"
        platforma.zapis(cil, byteArrayOf(7))
        platforma.symlink("$a/${tmp.nazev}", cil)
        assertFailsWith<ChybaSouboruException> { u.zapisProudove(tmp) { it.zapis(ByteArray(10), 0, 10) } }
        assertContentEquals(byteArrayOf(7), platforma.cti(cil), "cíl odkazu beze změny")
        // ani odkaz na neexistující soubor (O_CREAT by jinak soubor založil v cíli odkazu)
        val prazdny = "$a/neni.db"
        val tmp2 = soubor.obnovaTmpVse[1]
        platforma.symlink("$a/${tmp2.nazev}", prazdny)
        assertFailsWith<ChybaSouboruException> { u.zapisProudove(tmp2) { it.zapis(ByteArray(1), 0, 1) } }
        assertTrue(!platforma.existuje(prazdny), "v cíli odkazu nic nevzniklo")
    }

    @Test
    fun chybaVBlokuSouborNechaAPropustiVyjimku() = vAdresari { a ->
        val u = UpravySouboruIos(a)
        assertFailsWith<IllegalStateException> {
            u.zapisProudove(tmp) {
                it.zapis(ByteArray(5), 0, 5)
                error("přerušeno")
            }
        }
        assertEquals(5, platforma.cti("$a/${tmp.nazev}").size, "soubor zůstane, smaže ho volající")
        u.smaz(tmp)
        assertTrue(!u.existuje(tmp))
    }

    /**
     * `ObnovaTmp` i DB po přejmenování leží v adresáři DB vyloučeném ze zálohy (iOS-A: `ulozisteDb` a každé otevření
     * driveru adresář vylučují, `NSURLIsExcludedFromBackupKey` platí pro obsah adresáře).
     */
    @Test
    fun kopieObnovyJeVAdresariVyloucenemZeZalohy() = vAdresari { a ->
        OchranaSouboruIos.zajistiAdresar(a)
        val u = UpravySouboruIos(a)
        u.zapisProudove(tmp) { it.zapis(ByteArray(10), 0, 10) }
        assertEquals(true, OchranaSouboruIos.SystemoveOperace.zalohaVyloucena(a))
        assertTrue(platforma.vypis(a).contains(tmp.nazev))
        assertTrue(u.presun(tmp, soubor.db))
        assertEquals(true, OchranaSouboruIos.SystemoveOperace.zalohaVyloucena(a))
        assertTrue(platforma.vypis(a).contains(soubor.nazev))
    }

    /**
     * Třída ochrany po vytvoření a po přejmenování na DB (výměna při obnově, `presun`). Simulátor atribut nevrací,
     * plné ověření je na zařízení ([assertOchranaDb]).
     */
    @Test
    fun tridaOchranyPoVytvoreniIPoPrejmenovani() = vAdresari { a ->
        val u = UpravySouboruIos(a)
        u.zapisProudove(tmp) { it.zapis(ByteArray(100), 0, 100) }
        assertOchranaDb("$a/${tmp.nazev}")
        assertTrue(u.presun(tmp, soubor.db))
        assertOchranaDb("$a/${soubor.nazev}")
    }
}
