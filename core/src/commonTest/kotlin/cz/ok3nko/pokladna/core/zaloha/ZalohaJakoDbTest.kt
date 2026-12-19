package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.provoz
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Záloha jde otevřít jako DB (docs/41 kap. 4.1 bod 2); na iOS (balení zatím stub) se přeskočí. */
class ZalohaJakoDbTest {
    /** Rozbalená DB v prázdném adresáři s prázdným trezorem jde otevřít a aplikace žádá rozhodnutí o zařízení. */
    @Test
    fun zalohaJdeOtevritAZadaRozhodnutiOZarizeni() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(trzeb = 3) }
        val c = Otevirac(adresar).prod()
        val z = c.vytvorNeboNull() ?: return@sCore
        val (_, novy) = rozbalDoAdresare(c.uloziste, z.bajty, EetEnvironment.PRODUKCE)
        try {
            // nový telefon: prázdný trezor (bez značky instalace i stavů řady), DB ze zálohy
            val kopie = Otevirac(novy).prod()
            assertNotNull(kopie.rozhodnutiZarizeni.value, "aplikace musí žádat rozhodnutí o zařízení")
            assertEquals(3L, TestDb(kopie.driver, EetEnvironment.PRODUKCE).pocet("trzba"))
            kopie.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }
}
