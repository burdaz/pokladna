package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.ZnameKliceNastaveni
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Klíče `nastaveni` po obnově (docs/43 kap. 2.4, řádek 1): neznámé se zahodí a spočítají, `doslani.*` jen platného
 * tvaru, stav obnovy a poslední záloha starého telefonu pryč. Seznam známých klíčů je v [ZnameKliceNastaveni].
 */
class ObnovaKliceTest {
    @Test
    fun znamyKlicAPrefixyDoslani() {
        assertTrue(ZnameKliceNastaveni.znamy("uctenka.eic", "1"))
        assertTrue(ZnameKliceNastaveni.znamy("qr.okamzita", "0"))
        assertTrue(ZnameKliceNastaveni.znamy("vratka.limit_bez_dokladu", "100000"))
        assertTrue(ZnameKliceNastaveni.znamy("kontrola_po_migraci", "0"))
        assertTrue(ZnameKliceNastaveni.znamy("pripominka_exportu.2027", "1"))
        assertTrue(ZnameKliceNastaveni.znamy("doslani.d.0123456789abcdef", "1;PRODUKCE;x"))
        assertFalse(ZnameKliceNastaveni.znamy("doslani.d.0123456789abcdef", "2;x"), "neznámá verze tvaru")
        assertFalse(ZnameKliceNastaveni.znamy("doslani.x.0123456789abcdef", "1;x"))
        assertFalse(ZnameKliceNastaveni.znamy("doslani.d.zz", "1;x"))
        assertFalse(ZnameKliceNastaveni.znamy("cizi.klic", "1"))
    }

    @Test
    fun poObnoveJenZnameKlice() = sCore { a ->
        pripravDb(a) { t ->
            naplnVsechnyTabulky(t)
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('cizi.klic', 'x'), ('doslani.d.zz', '1;x')")
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('doslani.s.0123456789abcdef', '1;POTVRZENA')")
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('obnova.ceka_volba', 'stary')")
        }
        if (!platforma.uloziste(a).baleni.podporovano) return@sCore
        val zip = zabalDb(a)
        val novy = platforma.novyAdresar()
        try {
            val hodiny = FakeHodiny(CAS_ZALOHY)
            assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core.zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), EetEnvironment.PLAYGROUND, hodiny, 0, null)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
            val v = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token)).hodnota
            assertEquals(2, v.zahozenychKlicu, "cizí klíč a doslání vadného tvaru")
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                fun pocet(w: String) = c.driver.dotazLong("SELECT count(*) FROM nastaveni WHERE $w")
                assertEquals(0L, pocet("klic = 'cizi.klic' OR klic = 'doslani.d.zz'"))
                assertEquals(1L, pocet("klic = 'doslani.s.0123456789abcdef'"))
                assertEquals(0L, pocet("klic = 'obnova.ceka_volba' AND hodnota = 'stary'"))
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }
}
