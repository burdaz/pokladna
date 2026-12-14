package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Oponent S1 (docs/25 kap. 4.3, 0.8): rok odložených DB pro kontrolu hodin jen z věrohodných DB a jen do
 * rok(teď) + 1 – nevěrohodná odložená DB s řadou příštího roku ani DB s rokem 2099 prodej nezablokují.
 */
class RokOdlozenychTest {

    /** Kopie DB PRODUKCE (připravená v podadresáři) jako odložený soubor. */
    private fun odlozKopii(adresar: String, cas: Long, blok: (TestDb) -> Unit) {
        val zdroj = cesta(adresar, "zdroj-$cas")
        platforma.mkdir(zdroj)
        pripravDb(zdroj, PROD, blok = blok)
        val n = SouborDb(PROD).odlozeny(cas, 1).nazev
        platforma.zapis(cesta(adresar, n), platforma.cti(cesta(zdroj, SouborDb(PROD).nazev)))
    }

    @Test
    fun neverohodnaANadPristimRokemNeblokuji() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        // nevěrohodná DB (podvržená: pokladna se Z 0 v PRODUKCI) s věrohodně vypadající řadou 2028 = rok(teď) + 1
        odlozKopii(adresar, 1_700_000_001) { t ->
            t.sql("DROP TRIGGER pokladna_z_insert")
            t.sql("DROP TRIGGER pokladna_z_audit_insert")
            t.vloz("pokladna", t.pokladnaRadek(0))
            t.rada(2028, 2)
        }
        // věrohodná DB s rokem 2099
        odlozKopii(adresar, 1_700_000_002) { t -> t.rada(2099, 3) }
        val o = Otevirac(adresar)
        o.trezor.casyFs[PROD] = o.hodiny.cas - 60
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, r.duvod)
        assertIs<cz.ok3nko.pokladna.core.VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertNull(c.rokyOdlozenych, "nevěrohodná DB ani rok 2099 rok odložených neurčují")
        prodejPoPotvrzeni(c, r, platforma.uloziste(adresar).jeIos)
    }

    @Test
    fun verohodnaVRokuPristimSeZapocita() {
        assertEquals(2028, PokladnaCore.rokOdlozenychProKontrolu(listOf(2026, 2028, 2099), 2027))
        assertNull(PokladnaCore.rokOdlozenychProKontrolu(listOf(2099), 2027))
        assertNull(PokladnaCore.rokOdlozenychProKontrolu(listOf(2027), null))
    }

    /** Jen Android/JVM (iOS volbu „původní telefon“ nenabízí – ověřuje se jen rok odložených výše). */
    private suspend fun prodejPoPotvrzeni(
        c: PokladnaCore,
        r: cz.ok3nko.pokladna.core.RozhodnutiZarizeni,
        ios: Boolean,
    ) {
        assertEquals(!ios, r.puvodniTelefonPovolen)
        if (ios) return
        assertEquals(PotvrzeniZarizeni.Potvrzeno(true), c.potvrdPuvodniTelefon(r))
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
    }
}
