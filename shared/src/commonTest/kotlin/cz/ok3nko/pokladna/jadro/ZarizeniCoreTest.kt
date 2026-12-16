@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Adaptér `ZarizeniCore` (U10a): cizí volba, předání rozhodnutí, `Neaktualni` (skutečná `Volba` jen v `core`). */
class ZarizeniCoreTest {
    private class Zaznam {
        val nacti = mutableListOf<Pair<RozhodnutiZarizeni?, RucniVylouceni>>()
        var volanoZaloz = 0
        var volanoZvol = 0
        var volanoZnacka = 0
        var vysledekZnacka = true
        var potvrzeno: RozhodnutiZarizeni? = null
        var vysledekNacti: VolbaZVysledek = VolbaZVysledek.Neaktualni

        fun adapter() = ZarizeniCore(
            nacti = { r, rucne ->
                nacti += r to rucne
                vysledekNacti
            },
            zaloz = { _, _, _, _, _ ->
                volanoZaloz++
                ZmenaZVysledek.Zmeneno(true)
            },
            zvol = { _, _, _, _ ->
                volanoZvol++
                ZmenaZVysledek.Zmeneno(true)
            },
            potvrd = {
                potvrzeno = it
                PotvrzeniZarizeni.Potvrzeno(true)
            },
            znacka = {
                volanoZnacka++
                vysledekZnacka
            },
        )
    }

    private val udaje = UdajePokladny("CZ12345678", 1, "MOBIL-ABCD", 3_000)
    private val cizi = VolbaZ(emptyList(), emptyList(), listOf(1, 2, 3)) // bez tokenu z `core`

    @Test
    fun cizaVolbaJeChybaACoreSeNevola() = kotlinx.coroutines.test.runTest {
        val z = Zaznam()
        val a = z.adapter()
        val zaloz = a.zalozPokladnu(cizi, udaje, 1, OdpovediOnboardingu(false, RucniVylouceni()), emptySet())
        assertEquals(ZmenaZVysledek.Chyba("CiziVolba"), zaloz)
        assertEquals(ZmenaZVysledek.Chyba("CiziVolba"), a.zvolZ(cizi, 1, "MOBIL-ABCD", OdpovediVolby(null, false)))
        assertEquals(0, z.volanoZaloz)
        assertEquals(0, z.volanoZvol)
    }

    @Test
    fun rozhodnutiSePredavaVyslovneSIBezNeho() = kotlinx.coroutines.test.runTest {
        val z = Zaznam()
        val a = z.adapter()
        val r = TestovaciTovarny.rozhodnutiZarizeni()
        val rucne = RucniVylouceni(setOf(2))
        assertNull(a.nactiVolbuZ(r, rucne)) // `Neaktualni` → null
        assertNull(a.nactiVolbuZ(null, RucniVylouceni()))
        assertTrue(z.nacti[0].first === r)
        assertEquals(rucne, z.nacti[0].second)
        assertNull(z.nacti[1].first)
    }

    @Test
    fun potvrzeniPuvodnihoTelefonuPredaRozhodnuti() = kotlinx.coroutines.test.runTest {
        val z = Zaznam()
        val r = TestovaciTovarny.rozhodnutiZarizeni()
        assertEquals(PotvrzeniZarizeni.Potvrzeno(true), z.adapter().potvrdPuvodniTelefon(r))
        assertTrue(z.potvrzeno === r)
    }

    @Test
    fun zkusZapsatZnackuDelegujeNaCore() = kotlinx.coroutines.test.runTest {
        val z = Zaznam()
        val a = z.adapter()
        assertTrue(a.zkusZapsatZnacku())
        z.vysledekZnacka = false
        assertEquals(false, a.zkusZapsatZnacku())
        assertEquals(2, z.volanoZnacka)
    }

    @Test
    fun navrhZUCizeVolbyJenUUplneAZVolnych() {
        assertTrue(cizi.navrhZ(Random(1)) in cizi.volnaZ)
        val neuplna = VolbaZ(
            emptyList(),
            listOf(cz.ok3nko.pokladna.core.Neuplnost.HodinyNeverohodne),
            listOf(1, 2),
        )
        assertNull(neuplna.navrhZ(Random(1)))
        assertNull(VolbaZ(emptyList(), emptyList(), emptyList()).navrhZ(Random(1)))
    }
}
