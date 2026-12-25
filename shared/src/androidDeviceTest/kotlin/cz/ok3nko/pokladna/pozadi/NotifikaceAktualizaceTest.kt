package cz.ok3nko.pokladna.pozadi

import android.app.NotificationManager
import cz.ok3nko.eet.api.EetEnvironment
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import kotlin.test.assertTrue

/** Notifikace „aktualizujte aplikaci“ přes skutečný plánovač a texty ze zdrojů (docs/49 kap. 13). */
class NotifikaceAktualizaceTest {
    private val p = EetEnvironment.PRODUKCE
    private val id = idNotifikace(p, DuvodNotifikace.AKTUALIZACE)
    private val nm = testCtx().getSystemService(NotificationManager::class.java)

    @Before
    fun priprava() {
        // bez oprávnění POST_NOTIFICATIONS (API 33+) systém nic nezobrazí
        assumeTrue(nm.areNotificationsEnabled())
        nm.cancelAll()
    }

    @After
    fun uklid() = nm.cancelAll()

    private fun aktivni() = nm.activeNotifications.any { it.id == id }

    private fun cekejNa(stav: Boolean): Boolean {
        val konec = System.currentTimeMillis() + 5_000
        while (aktivni() != stav && System.currentTimeMillis() < konec) Thread.sleep(20)
        return aktivni() == stav
    }

    @Test
    fun zobraziAZrusi() {
        val planovac = testPlanovac(testWorkManager())
        planovac.vyzvaAktualizace(p, plati = true)
        assertTrue(cekejNa(true), "nezobrazila se")
        planovac.zrusUpozorneni(p)
        assertTrue(aktivni(), "zrušení upozornění 24 h ji neruší")
        planovac.vyzvaAktualizace(p, plati = false)
        assertTrue(cekejNa(false), "nezrušila se")
    }

    /** Zrušení zadané hned po zobrazení ho nepředběhne. */
    @Test
    fun poradiZobrazeniAZruseni() {
        val planovac = testPlanovac(testWorkManager())
        repeat(5) {
            planovac.vyzvaAktualizace(p, plati = true)
            planovac.vyzvaAktualizace(p, plati = false)
        }
        planovac.vyzvaAktualizace(p, plati = true)
        assertTrue(cekejNa(true))
        planovac.vyzvaAktualizace(p, plati = false)
        assertTrue(cekejNa(false))
    }
}
