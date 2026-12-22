package cz.ok3nko.pokladna.pozadi

import kotlin.test.Test
import kotlin.test.assertEquals

/** Do logu jde jen typ prvotní příčiny a kód SQLite, nikdy text zprávy (cesty, SQL). */
class PopisChybyPraceTest {
    private class ChybaDb(zprava: String?) : RuntimeException(zprava)

    @Test
    fun typAKodPrvotniPricinyBezTextuZpravy() {
        val pricina = ChybaDb("database or disk is full (code 13 SQLITE_FULL): /data/tajna/cesta")
        val obal = IllegalStateException("The file system on the device is in a bad state.", pricina)
        assertEquals("ChybaDb kod=13", popisChybyPrace(obal))
    }

    @Test
    fun rozsirenyKod() {
        assertEquals("ChybaDb kod=4874", popisChybyPrace(ChybaDb("disk I/O error (code 4874 SQLITE_IOERR_SHMSIZE)")))
    }

    @Test
    fun bezKoduABezZpravy() {
        assertEquals("IllegalStateException kod=-", popisChybyPrace(IllegalStateException("direct boot")))
        assertEquals("ChybaDb kod=-", popisChybyPrace(ChybaDb(null)))
    }

    @Test
    fun cyklusPricinNezacykli() {
        val a = ChybaDb("a")
        a.initCause(IllegalStateException("b", a))
        popisChybyPrace(a)
    }
}
