package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Volba Z bez rozhodnutí a ruční vyloučení (docs/25 kap. 6.1 [D], 6.2; [K3 A], [K6]): onboarding a nastavení
 * čtou stejně jako volba s rozhodnutím; `ZdrojZ.OBSLUHA` tvrdě (poslední číslo pro rok ≥ aktuální − 1), čtení
 * zpět z auditu volby, ověření vstupu, `navrhZ`.
 */
class VolbaZRucneTest {

    /** Onboarding PRODUKCE (ř. 7, nová DB): volba bez rozhodnutí je úplná, 1–9 volná, nic se nezapíše. */
    @Test
    fun bezRozhodnutiOnboarding() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        val pred = c.udalosti()
        val v = c.volba(null)
        assertTrue(v.uplne, "${v.neuplnost}")
        assertEquals((1..9).toList(), v.volnaZ)
        val t = assertNotNull(v.token)
        assertNull(t.r)
        assertEquals(ROK, t.rok)
        assertEquals(pred, c.udalosti(), "volba nic nezapisuje")
    }

    /** Dříve použitá Z a poslední číslo (rok ≥ aktuální − 1) → `OBSLUHA` tvrdě; starší číslo se ignoruje. */
    @Test
    fun rucniVylouceni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        val v = c.volba(null, RucniVylouceni(setOf(2, 3), "2741234567"))
        assertTrue(v.uplne)
        assertEquals(
            setOf(
                VyloucenaZ(2, ROK, ZdrojZ.OBSLUHA, true),
                VyloucenaZ(3, ROK, ZdrojZ.OBSLUHA, true),
                VyloucenaZ(4, ROK, ZdrojZ.OBSLUHA, true),
            ),
            v.vyloucena.toSet(),
        )
        assertEquals(listOf(1, 5, 6, 7, 8, 9), v.volnaZ)
        // předchozí rok tvrdě (ne měkce jako řady), starší než rok − 1 se ignoruje
        assertEquals(
            listOf(VyloucenaZ(5, STARSI, ZdrojZ.OBSLUHA, true)),
            c.volba(null, RucniVylouceni(posledniCislo = "2651234567")).vyloucena,
        )
        o.hodiny.cas = LEDEN_2028
        assertEquals(emptyList(), c.volba(null, RucniVylouceni(posledniCislo = "2661234567")).vyloucena)
    }

    /** Dřívější ruční vyloučení se čtou z auditu volby (oponent 15); neplatné hodnoty v auditu se ignorují. */
    @Test
    fun zAudituVolby() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.auditZ("zmena;z=1->1;rucne=5,6;posledni=2771234567")
            t.auditZ("zmena;z=1->1;rucne=0,10,x;posledni=2701234567,abc", TypUdalosti.KLON_INSTALACE)
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value)
        val v = c.volba(null)
        val obsluha = v.vyloucena.filter { it.zdroj == ZdrojZ.OBSLUHA }.toSet()
        assertEquals(
            setOf(
                VyloucenaZ(5, ROK, ZdrojZ.OBSLUHA, true),
                VyloucenaZ(6, ROK, ZdrojZ.OBSLUHA, true),
                VyloucenaZ(7, ROK, ZdrojZ.OBSLUHA, true),
            ),
            obsluha,
        )
        assertEquals(listOf(2, 3, 4, 8, 9), v.volnaZ)
    }

    /** Volba bez rozhodnutí při trvajícím rozhodnutí a v PLAYGROUNDU → `Neaktualni`. */
    @Test
    fun neaktualniBezRozhodnuti() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c.rozhodnutiZarizeni.value?.duvod)
        assertEquals(VolbaZVysledek.Neaktualni, c.nactiVolbuZ())
        c.zavri()
        val pg = o.ok()
        assertEquals(VolbaZVysledek.Neaktualni, pg.nactiVolbuZ())
    }

    /** Neplatný vstup obsluhy se odmítne už při vzniku – do auditu jde jen ověřené číslo (bezpecak). */
    @Test
    fun overeniVstupu() {
        for (z in listOf(0, 10, -1)) {
            assertFailsWith<IllegalArgumentException>("$z") { RucniVylouceni(drivePouzitaZ = setOf(1, z)) }
        }
        val neplatna = listOf(
            "2701234567", // Z = 0 (playground)
            "2510000001", // rok 2025
            "2710000000", // pořadí 0
            "271000000",
            "27100000001",
            "27a0000001",
            "27١0000001", // jiná číslice než ASCII
            " 2710000001",
        )
        for (c in neplatna) {
            assertFalse(RucniVylouceni.platneCislo(c), c)
            assertFailsWith<IllegalArgumentException>(c) { RucniVylouceni(posledniCislo = c) }
        }
        for (c in listOf("2610000001", "2791234567", "9999999999")) {
            assertTrue(RucniVylouceni.platneCislo(c), c)
            assertEquals(c, RucniVylouceni(posledniCislo = c).posledniCislo)
        }
        assertFailsWith<IllegalArgumentException> { RucniVylouceni().copy(posledniCislo = "2700000001") }
    }

    /** `navrhZ` náhodně z volných (ne nejnižší, docs/24 kap. 14); neúplná volba ani vyčerpání nic nenavrhnou. */
    @Test
    fun navrhZ() {
        val v = VolbaZVysledek.Volba(listOf(tvrde(1), tvrde(2)), emptyList())
        assertEquals(v.navrhZ(Random(7)), v.navrhZ(Random(7)), "deterministické se semínkem")
        val navrhy = (0 until 200).map { v.navrhZ(Random(it)) }
        assertTrue(navrhy.all { it in v.volnaZ }, "$navrhy")
        assertTrue(navrhy.toSet().size > 3, "ne vždy totéž Z: ${navrhy.toSet()}")
        assertNull(VolbaZVysledek.Volba(emptyList(), listOf(Neuplnost.HodinyNeverohodne)).navrhZ(Random(1)))
        val vycerpano = VolbaZVysledek.Volba((1..9).map { tvrde(it) }, emptyList())
        assertEquals(emptyList(), vycerpano.volnaZ)
        assertNull(vycerpano.navrhZ(Random(1)))
    }

    /**
     * Rozhodnutí autora 14. 12. 2026 (Q6 A): ruční vyloučení Z platí pro rok auditu stejně jako poslední číslo –
     * překlep v onboardingu v roce R vylučuje tvrdě v R a R + 1, v R + 2 je Z znovu volné.
     */
    @Test
    fun rucneVazanaNaRokAuditu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        val onb = OdpovediOnboardingu(true, RucniVylouceni(setOf(5)))
        val udaje = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.konfigurace.zalozPokladnu(c.volba(null), udaje, 1, onb, emptySet()),
        )
        assertTrue(VyloucenaZ(5, ROK, ZdrojZ.OBSLUHA, true) in c.volba(null).vyloucena)
        o.hodiny.cas = LEDEN_2028
        assertTrue(VyloucenaZ(5, ROK, ZdrojZ.OBSLUHA, true) in c.volba(null).vyloucena, "R + 1: dál tvrdě")
        o.hodiny.cas = LEDEN_2028 + 366L * 86_400
        val v = c.volba(null)
        assertTrue(v.vyloucena.none { it.zdroj == ZdrojZ.OBSLUHA }, "R + 2: ${v.vyloucena}")
        assertTrue(5 in v.volnaZ)
    }

    private fun tvrde(z: Int) = VyloucenaZ(z, ROK, ZdrojZ.DB_RADA, true)

    private companion object {
        /** 10. 1. 2028 12:00 UTC. */
        const val LEDEN_2028 = 1_831_118_400L
    }
}
