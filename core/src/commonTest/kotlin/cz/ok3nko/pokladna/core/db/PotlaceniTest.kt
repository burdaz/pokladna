package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Potlačení jen s podkladem vázaným na zařízení (docs/24 kap. 7.3, [ŘS 1]), [K2 A] import certifikátu
 * a playground (kap. 9) – `PotlaceniTest`, `ImportCertifikatuTest`, `PlaygroundZarizeniTest`.
 */
class PotlaceniTest {

    /** op V2, ke B1: klon DB s auditem vyřešení `ZNACKA_CHYBI` (PUVODNI i NOVE_Z) se ptá znovu. */
    @Test
    fun znackaChybiSeNepotlacuje() = sCore { adresar ->
        for (volba in listOf("PUVODNI", "NOVE_Z")) {
            val a = cesta(adresar, volba)
            platforma.mkdir(a)
            pripravProdukci(a) { t ->
                t.provoz()
                t.vyreseni(Podklad.ZnackaChybi(t.d.dbInfo().instalace), "ZNACKA_CHYBI", volba)
            }
            val o = Otevirac(a)
            assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod, volba)
            assertEquals(0, o.trezor.zapisyZnacky)
        }
    }

    /** op S1: ř. 4 → vyřešení → prodej → ř. 5 se stejným podkladem je potlačen a zkusí zapsat značku. */
    @Test
    fun ciziZnackaPoVyreseniPotlacena() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.NOVA_DB, c.krok7.rozhodnuti!!.duvod)
        c.zavri()
        // vyřešení (PR 5) a první prodej; zápis značky selhal (trezor drží cizí značku)
        pripravDb(adresar, PROD) { t ->
            t.vyreseni(Podklad.CiziZnacka(t.d.dbInfo().instalace, "cizi"), "NOVA_DB")
            t.provoz(certifikat = false)
        }
        o.trezor.zapisUspeje = false
        val inv = InvariantKroku7()
        val c2 = o.prod(haky = inv.haky())
        assertNull(c2.krok7.rozhodnuti, "ř. 5 se stejným podkladem je potlačen")
        assertEquals(StavZnacky.CEKA_BLOKUJE, c2.krok7.znacka)
        assertEquals(listOf("TREZOR_NEDOSTUPNY|op=ZAPIS;kod=0"), inv.nove)
        inv.over(o.trezor)
        c2.zavri()
        o.trezor.zapisUspeje = true
        val c3 = o.prod()
        assertNull(c3.krok7.rozhodnuti)
        assertEquals(StavZnacky.ZAPSANA, c3.krok7.znacka)
        assertTrue(c3.udalosti().contains("TREZOR_ZNACKA_OBNOVENA|duvod=PO_ROZHODNUTI"))
        assertTrue(c3.udalosti().none { it.startsWith("KLON_INSTALACE") }, "potlačená situace nezapisuje zjištění")
        c3.zavri()
        // značka zapsaná → ř. 6
        assertNull(o.krok7Prod().rozhodnuti)
    }

    /** Jiná cizí značka = jiná situace → nepotlačeno. */
    @Test
    fun jinaZnackaJinaSituace() = sCore { adresar ->
        pripravProdukci(adresar) { t ->
            t.provoz()
            t.vyreseni(Podklad.CiziZnacka(t.d.dbInfo().instalace, "cizi"), "JINA_INSTALACE")
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("jina")
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, o.krok7Prod().rozhodnuti!!.duvod)
        assertEquals(0, o.trezor.zapisyZnacky)
    }

    /** Ř. 3 se nepotlačuje: audit vyřešení nestačí, zmizí až zápisem značky (nález 10). */
    @Test
    fun novaDbOdlozeneJenZnackou() = sCore { adresar ->
        val odlozeny = odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.NOVA_DB, c.krok7.rozhodnuti!!.duvod)
        val inst = c.driver.dbInfo().instalace
        c.zavri()
        // audit vyřešení s **přesně** touto situací (podklad z instalace a skutečného odloženého souboru)
        pripravDb(adresar, PROD) { t -> t.vyreseni(Podklad.NovaDbOdlozene(inst, listOf(odlozeny)), "NOVA_DB") }
        assertEquals(DuvodRozhodnuti.NOVA_DB, o.krok7Prod().rozhodnuti!!.duvod)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        assertNull(o.krok7Prod().rozhodnuti)
    }

    // --- [K2 A] import certifikátu (op V1) ---

    @Test
    fun importCertifikatuNevypereKlon() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
        // simulovaný import téhož .p12 (deterministický alias) – klíč se objeví
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        val dotazy = o.trezor.dotazyAlias
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
        assertEquals(dotazy, o.trezor.dotazyAlias, "s nevyřešeným klonem se alias nezjišťuje")
        assertEquals(0, o.trezor.zapisyZnacky)
        assertEquals(1, udalostiProdukce(adresar).count { it.startsWith("KLON_INSTALACE|zjisteno;") })
        // po vyřešení ř. 9 znovu platí
        pripravDb(adresar, PROD) { t -> t.vyreseni(Podklad.ZnackaChybi(inst), "ZNACKA_CHYBI", "PUVODNI") }
        val k = o.krok7Prod()
        assertNull(k.rozhodnuti)
        assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
        assertTrue(udalostiProdukce(adresar).contains("TREZOR_ZNACKA_OBNOVENA|duvod=ALIAS"))
    }

    // --- playground a JEN_OVERENI (kap. 9) ---

    @Test
    fun playgroundBezRozhodnutiAZapisuDoDb() = sCore { adresar ->
        for (rezim in RezimDb.entries) {
            val a = cesta(adresar, rezim.kod)
            platforma.mkdir(a)
            platforma.zapis(cesta(a, SouborDb(EetEnvironment.PLAYGROUND).odlozeny(1, 1).nazev), ByteArray(10))
            val o = Otevirac(a)
            o.trezor.znacka = Trezor.Nalezeno("cizi")
            o.trezor.stavy[EetEnvironment.PLAYGROUND] = mutableListOf()
            val c = o.ok(rezim = rezim)
            assertNull(c.krok7.rozhodnuti, rezim.kod)
            assertEquals(
                Trezor.Nalezeno(c.driver.dbInfo().instalace),
                o.trezor.znackaInstalace(EetEnvironment.PLAYGROUND),
            )
            assertEquals(emptyList(), c.udalosti())
            assertEquals(0, o.trezor.cteniStavu)
            assertEquals(0, o.trezor.dotazyAlias)
            c.zavri()
            // selhání zápisu se ignoruje, nic se nezapíše do DB
            o.trezor.znacka = Trezor.Chybi
            o.trezor.zapisUspeje = false
            val c2 = o.ok(rezim = rezim)
            assertNull(c2.krok7.rozhodnuti)
            assertEquals(emptyList(), c2.udalosti())
            assertEquals(
                0,
                c2.driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = '${TypUdalosti.TREZOR_NEDOSTUPNY.kod}'"),
            )
            c2.zavri()
        }
    }
}
