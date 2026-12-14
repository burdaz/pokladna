package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [MERGE] Prodej v PRODUKCI stojí do vyřešení rozhodnutí o zařízení (docs/24 kap. 14 ř. 1, docs/25 kap. 3.2):
 * `overZarizeniProProdej()` uvnitř zápisové transakce na všech prodejních cestách; Zrušit projde, PG neblokuje.
 */
class OverZarizeniProdejTest {

    /** Evidence (vše kromě `udalost`) beze změny. */
    private fun evidence(c: PokladnaCore): String = sha(
        listOf("ciselna_rada", "cislo_dokladu", "rezervace_qr", "rezervace_polozka", "trzba", "polozka")
            .joinToString("\n") { TestDb(c.driver, PROD).tabulka(it) }.encodeToByteArray(),
    )

    private suspend fun vsechnyCesty(c: PokladnaCore): List<ProdejVysledek<*>> = listOf(
        c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        c.prodej.rezervujQr(listOf(pol()), h(4_500)),
        c.prodej.zaplacenoQr("2710000002", h(10_000), h(0)),
        c.prodej.storno(TrzbaId(1), h(100), ZpusobVraceni.HOTOVE),
    )

    @Test
    fun rozhodnutiBlokujeVsechnyCesty() = sCore { adresar ->
        pripravProdukci(adresar) { t ->
            t.provoz()
            t.rezervace()
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("jina")
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c.rozhodnutiZarizeni.value?.duvod)
        val pred = evidence(c)
        val blok = ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI)
        assertEquals(List(4) { blok }, vsechnyCesty(c))
        // pořadí (oponent N4): zařízení se ověřuje před kontrolou storna – neexistující původní tržba nic nezmění
        assertEquals(blok, c.prodej.storno(TrzbaId(999), h(100), ZpusobVraceni.HOTOVE))
        assertEquals(pred, evidence(c), "evidence beze změny")
        // Zrušit projde i při rozhodnutí (nic neeviduje)
        c.prodej.zrusQr("2710000002").ok()
    }

    /** Ř. 7: nová DB se značkou nezapsanou (`CEKA_BLOKUJE`) → `ZNACKA_NEZAPSANA` (před „nenakonfigurováno“). */
    @Test
    fun cekajiciZnackaBlokuje() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        assertEquals(
            List(4) { ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA) },
            vsechnyCesty(c),
        )
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA),
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        )
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }

    /** PLAYGROUND neblokuje ani s cizí značkou (rozhodnutí v PG nevzniká). */
    @Test
    fun playgroundNeblokuje() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val c = o.prodejni(EetEnvironment.PLAYGROUND)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
    }

    /** Souběh: prodeje a vyřešení na dispečeru – po vyřešení prodej projde, žádný se „neprotlačí“ před ním. */
    @Test
    fun soubehSPotvrzenim() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        // iOS volbu „původní telefon“ záměrně nenabízí ([K1 A]); jinde musí být povolena (oponent N4)
        val ios = platforma.uloziste(adresar).jeIos
        assertEquals(!ios, r.puvodniTelefonPovolen)
        if (ios) return@sCore
        val pred = (1..10).map { async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) } }
        c.potvrdPuvodniTelefon(r)
        val vysledky = realne { pred.awaitAll() }
        val ok = vysledky.count { it is ProdejVysledek.Ok }
        assertTrue(vysledky.all { it is ProdejVysledek.Ok || it is ProdejVysledek.ZarizeniNeovereno })
        assertEquals(ok.toLong() + 1, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        overInvariantRady(c.driver)
    }
}
