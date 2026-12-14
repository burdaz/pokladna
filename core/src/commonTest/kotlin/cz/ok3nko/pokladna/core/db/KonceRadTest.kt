package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodNecitelnosti
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.rada.AuditVolby
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Snímek konců starých řad (rozhodnutí autora 14. 12. 2026, Q8 A; `26` D6): u `NOVA_DB` a onboardingu audit
 * `ZMENA_POKLADNY("konce;rady=…[;neuplna=1]")` z čitelných odložených DB a stavů řady v trezoru (dolní mez), za
 * rok(teď) a rok − 1, před auditem vyřešení.
 */
class KonceRadTest {

    /** `NOVA_DB` ř. 3 s čitelnou odloženou DB: konce řad z odložené DB, snímek hned před auditem vyřešení. */
    @Test
    fun novaDbSOdlozenouDb() = sCore { adresar ->
        odlozCitelnou(adresar, 1_700_000_000) { t ->
            t.provoz(z = 3, trzeb = 2)
            t.cislo(rok = STARSI, z = 5)
        }
        val o = Otevirac(adresar)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 3, 1)) // trezor pozadu: vyhraje vyšší (DB)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r.duvod)
        val v = c.volba(r)
        assertTrue(v.uplne, "${v.neuplnost}")
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 2, ONB, emptySet()))
        assertEquals(
            listOf(
                "ZMENA_POKLADNY|konce;rady=2650000001,2730000002",
                "ROZHODNUTI_ZARIZENI|situace=${r.situace};duvod=NOVA_DB;volba=NOVE_Z;z=->2;drivePouzivano=0;" +
                    "rokOdl=$ROK",
            ),
            c.udalosti().takeLast(2),
        )
    }

    /** Onboarding bez rozhodnutí (ř. 7) jen se stavy řady v trezoru: dolní mez za rok a rok − 1 (starší ne). */
    @Test
    fun jenTrezor() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 6, 4), StavRady(STARSI, 7, 2), StavRady(ROK + 1, 8, 1))
        val c = o.prod()
        assertEquals(null, c.rozhodnutiZarizeni.value)
        val v0 = c.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v0, UDAJE, 2, ONB, emptySet()))
        assertEquals(
            listOf("ZMENA_POKLADNY|konce;rady=2670000002,2760000004", "ZMENA_POKLADNY|prvni;z=->2;drivePouzivano=0"),
            c.udalosti().takeLast(2),
        )
    }

    /** Nečitelná odložená DB: zapíše se jen přečtené (tady nic) s příznakem neúplnosti. */
    @Test
    fun necitelnaOdlozena() = sCore { adresar ->
        odlozProdukci(adresar)
        val c = Otevirac(adresar).prod()
        val v = c.volba()
        val onb = OdpovediOnboardingu(false, RucniVylouceni(), potvrzeniNeuplne = true)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 4, onb, emptySet()))
        val posledni = c.udalosti().takeLast(2)
        assertEquals("ZMENA_POKLADNY|konce;rady=;neuplna=1", posledni[0])
        assertTrue(posledni[1].startsWith("ROZHODNUTI_ZARIZENI|situace="), posledni[1])
    }

    /**
     * Oponent R-b, kontrolor N3: čitelná, ale nevěrohodná odložená DB (2 řádky `pokladna`) – její konce řad se
     * nepoužijí; neúplná volba bez čitelných zdrojů zapíše i tak `konce;rady=;neuplna=1`.
     */
    @Test
    fun neverohodnaOdlozena() = sCore { adresar ->
        odlozCitelnou(adresar, 1_700_000_000) { it.provoz(z = 3, trzeb = 2) }
        val o = Otevirac(adresar)
        o.neduveryhodne = { puvodni ->
            { n, i, r ->
                val s = puvodni(n, i, r)
                object : CteciSpojeni {
                    override fun dotaz(sql: String) =
                        if (sql.contains("FROM pokladna")) listOf(listOf("3"), listOf("4")) else s.dotaz(sql)

                    override fun close() = s.close()
                }
            }
        }
        val c = o.prod()
        val v = c.volba()
        assertTrue(
            v.neuplnost.any { it is Neuplnost.OdlozenaNecitelna && it.duvod == DuvodNecitelnosti.NEVEROHODNA_DATA },
            "${v.neuplnost}",
        )
        val onb = OdpovediOnboardingu(false, RucniVylouceni(), potvrzeniNeuplne = true)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, UDAJE, 5, onb, emptySet()))
        assertEquals("ZMENA_POKLADNY|konce;rady=;neuplna=1", c.udalosti().takeLast(2).first())
    }

    /** Onboarding ř. 7 s prázdným trezorem a bez odložených DB: snímek nevzniká. */
    @Test
    fun bezZdrojuNic() = sCore { adresar ->
        val c = Otevirac(adresar).prod()
        val v0 = c.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v0, UDAJE, 2, ONB, emptySet()))
        assertTrue(c.udalosti().none { it.contains("konce;") }, "${c.udalosti()}")
    }

    /** `zvolZ` u `NOVA_DB` s nakonfigurovanou pokladnou: snímek před auditem vyřešení, trigger Z projde. */
    @Test
    fun zvolZNovaDb() = sCore { adresar ->
        pripravProdukci(adresar) { it.pokladna(1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 5, 3))
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        val posledni = c.udalosti().takeLast(2)
        assertEquals("ZMENA_POKLADNY|konce;rady=2750000003", posledni[0])
        assertTrue(posledni[1].startsWith("ROZHODNUTI_ZARIZENI|situace=${r.situace};duvod=NOVA_DB;"), posledni[1])
        assertEquals(2L, c.zDb())
    }

    /** Limit délky: nejvýš 16 čísel na záznam (ASCII ≤ 200), víc → víc záznamů; jen ověřená čísla. */
    @Test
    fun limitDelky() {
        val cisla = (1..9).flatMap { z -> listOf(2026, 2027).map { r -> "${r % 100}${z}0000123" } } +
            listOf("abc", "2700000001")
        val d = AuditVolby.snimekKoncu(cisla, neuplna = true)
        assertEquals(2, d.size)
        assertTrue(d.all { it.length <= 200 && it.all { ch -> ch in ' '..'~' } && it.endsWith(";neuplna=1") }, "$d")
        assertEquals(18, d.sumOf { it.removePrefix("konce;rady=").removeSuffix(";neuplna=1").split(',').size })
        assertEquals(listOf("konce;rady=2610000001"), AuditVolby.snimekKoncu(listOf("2610000001"), neuplna = false))
        assertEquals(emptyList(), AuditVolby.snimekKoncu(emptyList(), neuplna = false))
    }

    private companion object {
        val UDAJE = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
        val ONB = OdpovediOnboardingu(false, RucniVylouceni())
    }
}
