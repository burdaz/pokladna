@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.mkfifo
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `ctiSmazatelny` na iOS: FIFO ani adresář místo záznamu nezablokují čtení (`O_NONBLOCK` + `fstat`). */
class CtiSmazatelnyIosTest {
    private val nazev = SouborDb(EetEnvironment.PRODUKCE).neshodaSchematu

    @Test
    fun regularniSouborSeNacte() = vAdresari { adresar ->
        val u = UpravySouboruIos(adresar)
        assertNull(u.ctiSmazatelny(nazev))
        platforma.zapis(cesta(adresar, nazev.nazev), "v1;cas=1;rozdilu=1".encodeToByteArray())
        assertContentEquals("v1;cas=1;rozdilu=1".encodeToByteArray(), u.ctiSmazatelny(nazev))
    }

    @Test
    fun fifoNeblokuje() = vAdresari { adresar ->
        val u = UpravySouboruIos(adresar)
        assertEquals(0, mkfifo(cesta(adresar, nazev.nazev), 420u)) // 0644
        val e = assertFailsWith<ChybaSouboruException> { u.ctiSmazatelny(nazev) }
        assertEquals(ChybaSouboruException.KOD_NENI_SOUBOR, e.kod)
    }

    @Test
    fun adresarJeNeniSoubor() = vAdresari { adresar ->
        val u = UpravySouboruIos(adresar)
        platforma.mkdir(cesta(adresar, nazev.nazev))
        val e = assertFailsWith<ChybaSouboruException> { u.ctiSmazatelny(nazev) }
        assertTrue(e.kod == ChybaSouboruException.KOD_NENI_SOUBOR)
    }
}
