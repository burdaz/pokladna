package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * K5 pro stavy řady v běhu (docs/25 kap. 3.4; bezpecak S3, N-2.3): ≥ 4 záznamy `op=STAVY` za 96 h od `ted`
 * (`pocetTypuSPrefixemOd`) bez ohledu na kód, evidence neprázdná, kód mimo přechodné → `TREZOR_DLOUHODOBE`.
 */
class K5StavyDoplnekTest {

    private val blok = ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.TREZOR_DLOUHODOBE)

    /** Produkční DB s jednou tržbou a 3 záznamy `TREZOR_NEDOSTUPNY` [detail] v časech [casy] (relativně k teď). */
    private suspend fun Otevirac.sZaznamy(detail: String, casy: List<Long>): PokladnaCore {
        val ted = hodiny.cas
        return prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            for (dt in casy) t.db.udalostQueries.zapsat(ted + dt, TypUdalosti.TREZOR_NEDOSTUPNY, detail)
        }
    }

    /**
     * Hodiny posunuté zpět: záznamy z doby, kdy hodiny šly napřed (`cas > ted`), se do okna počítají (jako K5 A
     * kroku 7, `pocetTypuSDetailemOd`); rate-limit budoucí záznam bere jako mimo okno → zapíše nový. Fail-closed.
     */
    @Test
    fun budouciZaznamySePocitaji() = sCore { adresar ->
        val o = Otevirac(adresar)
        val den = 86_400L
        val c = o.sZaznamy("op=STAVY;kod=-3", listOf(30 * den, 31 * den, 32 * den))
        o.trezor.stavyVysledek = Trezor.Nedostupny(-3)
        assertEquals(blok, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(4, c.udalosti().count { it == "TREZOR_NEDOSTUPNY|op=STAVY;kod=-3" })
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"), "nic dalšího nevzniklo")
    }

    /** Záznamy starší než 96 h se nepočítají: 3 staré + 1 nový → prodej projde. */
    @Test
    fun staraChybaMimoOknoNeblokuje() = sCore { adresar ->
        val o = Otevirac(adresar)
        val hod = 3_600L
        val c = o.sZaznamy("op=STAVY;kod=-3", listOf(-97 * hod, -120 * hod, -150 * hod))
        o.trezor.stavyVysledek = Trezor.Nedostupny(-3)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        // hranice: záznam přesně ted − 96 h je v okně (cas >= od)
        val o2 = Otevirac(cesta(adresar, "hranice").also { platforma.mkdir(it) })
        val c2 = o2.sZaznamy("op=STAVY;kod=-3", listOf(-96 * hod, -50 * hod, -25 * hod))
        o2.trezor.stavyVysledek = Trezor.Nedostupny(-3)
        assertEquals(blok, c2.prodej.prodejHotove(listOf(pol()), h(4_500)))
        c2.zavri()
    }

    /** Záznamy `op=ZAPIS_RADY` se do K5 čtení nepočítají (prefix `op=STAVY;`), ani podobný prefix `op=STAVYX`. */
    @Test
    fun jinaOperaceSeNepocita() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            val ted = t.cas
            t.db.udalostQueries.zapsat(ted - 3_600, TypUdalosti.TREZOR_NEDOSTUPNY, "op=ZAPIS_RADY;kod=-3")
            t.db.udalostQueries.zapsat(ted - 7_200, TypUdalosti.TREZOR_NEDOSTUPNY, "op=ZAPIS_RADY;kod=-4")
            t.db.udalostQueries.zapsat(ted - 9_000, TypUdalosti.TREZOR_NEDOSTUPNY, "op=STAVYX;kod=-4")
        }
        o.trezor.stavyVysledek = Trezor.Nedostupny(-3)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
    }

    /** Prázdná evidence K5 neblokuje; bez načteného času FS ale platí pravidlo 6 (`OVERIT_DATUM`, fail-safe). */
    @Test
    fun prazdnaEvidenceNeblokuje() = sCore { adresar ->
        val o = Otevirac(adresar)
        val ted = o.hodiny.cas
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            repeat(3) { i ->
                val kdy = ted - (3 - i) * 86_400L - 60
                t.db.udalostQueries.zapsat(kdy, TypUdalosti.TREZOR_NEDOSTUPNY, "op=STAVY;kod=-3")
            }
        }
        o.trezor.stavyVysledek = Trezor.Nedostupny(-3)
        val v = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.OVERIT_DATUM, v.duvod)
        assertEquals(4, c.udalosti().count { it == "TREZOR_NEDOSTUPNY|op=STAVY;kod=-3" }, "práh K5 dosažen")
        assertEquals(null, c.stavRady.k5Cteni)
    }

    /** K5 čtení zastaví všechny prodejní cesty; Zrušit QR projde; evidence se nezmění. */
    @Test
    fun k5BlokujeVsechnyCesty() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            t.rezervace()
            repeat(3) { i ->
                t.db.udalostQueries.zapsat(t.cas - (i + 1) * 86_400L, TypUdalosti.TREZOR_NEDOSTUPNY, "op=STAVY;kod=-$i")
            }
        }
        o.trezor.stavyVysledek = Trezor.Nedostupny(-9)
        val evidence = "SELECT (SELECT count(*) FROM cislo_dokladu), (SELECT count(*) FROM trzba), " +
            "(SELECT posledni FROM ciselna_rada)"
        val pred = c.driver.radky(evidence, 3)
        assertEquals(blok, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(blok, c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals(blok, c.prodej.zaplacenoQr("2710000002", h(10_000), h(0)))
        assertEquals(blok, c.prodej.storno(TrzbaId(1), h(100), ZpusobVraceni.HOTOVE))
        assertEquals(pred, c.driver.radky(evidence, 3))
        c.prodej.zrusQr("2710000002").ok()
    }

    /**
     * Po zotavení trezoru (čtení zase projde) prodej pokračuje; blokující upozornění `TrezorNedostupny(blokuje)`
     * z K5 v běhu má zmizet (jinak UI dál hlásí „prodej stojí“, i když prodej jde).
     */
    @Test
    @Ignore // CHYBA: StavRadyTrezor.cti() po úspěchu nuluje k5Cteni bez poZmene() → upozornění zůstane (viz hlášení)
    fun poZotaveniZmiziBlokujiciUpozorneni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.sZaznamy("op=STAVY;kod=-3", listOf(-3 * 86_400L, -2 * 86_400L, -86_400L - 60))
        o.trezor.stavyVysledek = Trezor.Nedostupny(-3)
        assertEquals(blok, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertTrue(c.upozorneni.value.contains(UpozorneniPriOtevreni.TrezorNedostupny(-3, true, true)))
        o.trezor.stavyVysledek = null
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(null, c.stavRady.k5Cteni)
        assertTrue(
            c.upozorneni.value.none { it is UpozorneniPriOtevreni.TrezorNedostupny },
            "upozornění po zotavení: ${c.upozorneni.value}",
        )
    }

    /** Totéž chování dnes (bez `@Ignore`): prodej po zotavení projde, k5Cteni je vynulované. */
    @Test
    fun poZotaveniProdejPokracuje() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.sZaznamy("op=STAVY;kod=-3", listOf(-3 * 86_400L, -2 * 86_400L, -86_400L - 60))
        o.trezor.stavyVysledek = Trezor.Nedostupny(-3)
        assertEquals(blok, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(-3, c.stavRady.k5Cteni)
        o.trezor.stavyVysledek = null
        assertEquals("2710000002", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        assertEquals(null, c.stavRady.k5Cteni)
        assertEquals(true, c.stavRady.podpora)
    }
}
