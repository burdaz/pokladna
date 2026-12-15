package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** docs/29 kap. 4.3 (O-C7 A): 2a platí i na Zaplaceno (T2a), obsluha potvrdí PINem; hotově blokováno. */
class ZaplacenoPriOdchylceTest {
    @Test
    fun zaplacenoPriOdchylceMaTokenAPoPinuTrzbaVznikne() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        // QR zobrazena (číslo přiděleno) při správných hodinách; mezi QR a stiskem přijde měření z dávky fronty
        val r = c.prodej.rezervujQr(listOf(pol(cena = 7_000)), h(7_000)).ok()
        o.mereni(c, napredS = 900)
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.zaplacenoQr(r.poradCis, h(7_000), h(0)))
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, n.duvod)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        val t = c.prodej.zaplacenoQr(r.poradCis, h(7_000), h(0)).ok()
        assertEquals(r.poradCis, t.poradCis)
    }

    @Test
    fun hotovePriOdchylceBlokovano() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(0L, c.pocetTrzeb())
    }

    @Test
    fun rezervaceQrBlokovanaStejne() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.rezervujQr(listOf(pol()), h(4_500)))
    }

    private fun PokladnaCore.pocetTrzeb(): Long = driver.dotazLong("SELECT count(*) FROM trzba")!!
}
