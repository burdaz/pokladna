package cz.ok3nko.pokladna.core.log

import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ZaznamPaduTest {
    @Test
    fun prevezmeZaznamPraveJednou() = vAdresari { adresar ->
        val zaznam = ZaznamPadu(adresar.toString())
        assertNull(zaznam.prevezmi())
        zaznam.zapis("starý a delší")
        zaznam.zapis("nový")
        assertEquals("nový", zaznam.prevezmi())
        assertNull(zaznam.prevezmi())
        assertFalse(SystemFileSystem.exists(Path(adresar, ZaznamPadu.NAZEV)))
    }

    @Test
    fun obriSouborPrecteJenZacatekASmazeHo() = vAdresari { adresar ->
        zapis(Path(adresar, ZaznamPadu.NAZEV), "x".repeat(200_000))
        val zaznam = ZaznamPadu(adresar.toString())
        assertEquals(ZaznamPadu.MAX_DELKA, zaznam.prevezmi()?.length?.toLong())
        assertNull(zaznam.prevezmi())
    }

    @Test
    fun zaznamNeniSouborLoguAniExportu() = vAdresari { adresar ->
        ZaznamPadu(adresar.toString()).zapis("pad")
        val soubory = ExportLogu.souboryLogu(NastaveniLogu(adresar.toString(), ladiciBuild = false))
        assertTrue(soubory.none { it.name == ZaznamPadu.NAZEV })
    }
}
