package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.volba
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Po obnově v PRODUKCI (docs/43 kap. 2.4, 6.2): rozhodnutí `OBNOVA` je první a vždy nové Z, prodej stojí do volby i po
 * restartu, příznak mizí se změnou Z a Z původního telefonu je vyloučené. Na iOS (balení stub) se přeskočí.
 */
class ObnovaVolbaZTest {
    private val prod = EetEnvironment.PRODUKCE

    /** Záloha PRODUKCE z telefonu s Z = 1 a čas zálohy; `null` na platformě bez balení. */
    private suspend fun zalohaProdukce(adresar: String): Pair<ByteArray, FakeHodiny>? {
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            vlozCertifikat(t)
            t.trzba(porad = t.cislo(z = 1))
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        val z = c.vytvorNeboNull()?.bajty
        c.zavri()
        return z?.let { it to o.hodiny }
    }

    /** Nový telefon: prázdná DB PRODUKCE (jako po prvním otevření), trezor bez značky. */
    private suspend fun novyTelefon(hodiny: FakeHodiny): Pair<String, Otevirac> {
        val novy = platforma.novyAdresar()
        val o = Otevirac(novy, hodiny)
        o.prod().zavri()
        return novy to o
    }

    private suspend fun obnov(novy: String, hodiny: FakeHodiny, zip: ByteArray): ObnovaVysledek<VysledekObnovy> {
        val ob = ObnovaZalohyDb(platforma.uloziste(novy), prod, hodiny, 0, null)
        val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
        assertTrue(1 in n.vyloucenaZ.map { it.z }, "Z původního telefonu je ve vyloučených")
        return ob.obnov(n.token)
    }

    @Test
    fun poObnoveCekaVolbaZAProdejStoji() = sCore { a ->
        val (zip, hodiny) = zalohaProdukce(a) ?: return@sCore
        val (novy, o) = novyTelefon(hodiny)
        try {
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(obnov(novy, hodiny, zip))
            // první otevření: OBNOVA před značkou i trezorem; prodej stojí
            var c: PokladnaCore = o.prod()
            val r = assertNotNull(c.rozhodnutiZarizeni.value)
            assertEquals(DuvodRozhodnuti.OBNOVA, r.duvod)
            assertFalse(c.prodej.prodejHotove(listOf(pol()), h(4_500)) is ProdejVysledek.Ok<*>)
            // restart před volbou: příznak zůstává
            c.zavri()
            c = o.prod()
            val r2 = assertNotNull(c.rozhodnutiZarizeni.value)
            assertEquals(DuvodRozhodnuti.OBNOVA, r2.duvod)
            // Z původního telefonu (1) se nenabízí; po volbě příznak mizí
            val volba = c.volba(r2)
            assertFalse(1 in volba.volnaZ, "Z původního telefonu se nesmí znovu použít")
            val z = volba.volnaZ.first()
            assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(volba, z, "MOBIL-NEW1", OdpovediVolby(null, false)))
            assertNull(c.rozhodnutiZarizeni.value)
            c.zavri()
            c = o.prod()
            assertNull(c.rozhodnutiZarizeni.value, "příznak čekající volby je smazaný")
            c.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun obnovaUPlaygroundNevoliAPriznakSeSmaze() = sCore { a ->
        pripravNaplnenou(a)
        val o = Otevirac(a)
        val c = assertIs<OtevreniVysledek.Ok>(o.otevri()).core
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore
        val novy = platforma.novyAdresar()
        try {
            val n0 = Otevirac(novy, o.hodiny)
            assertIs<OtevreniVysledek.Ok>(n0.otevri()).core.zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, o.hodiny, 0, null)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token))
            val c2 = assertIs<OtevreniVysledek.Ok>(n0.otevri()).core
            assertNull(c2.rozhodnutiZarizeni.value)
            c2.zavri()
            assertTrue(platforma.vypis(novy).any { it == SouborDb(EetEnvironment.PLAYGROUND).nazev })
            // druhé otevření: příznak `obnova.ceka_volba` už v PLAYGROUNDu není
            assertNull(assertIs<OtevreniVysledek.Ok>(n0.otevri()).core.rozhodnutiZarizeni.value)
        } finally {
            platforma.smaz(novy)
        }
    }
}
