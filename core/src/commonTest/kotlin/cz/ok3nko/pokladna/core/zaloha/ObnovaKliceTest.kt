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
        assertTrue(ZnameKliceNastaveni.znamyKlic("qr.okamzita"))
        assertTrue(ZnameKliceNastaveni.znamyKlic("vratka.limit_bez_dokladu"))
        assertTrue(ZnameKliceNastaveni.znamyKlic("kontrola_po_migraci"))
        assertTrue(ZnameKliceNastaveni.znamyKlic("pripominka_exportu.2027"))
        assertTrue(ZnameKliceNastaveni.znamyKlic("uctenka.text.konec"))
        // `doslani.*` ze zálohy se zahodí úplně, dokud ho Z2 neumí ověřit (i platný tvar)
        assertFalse(ZnameKliceNastaveni.znamyKlic("doslani.d.0123456789abcdef"))
        assertFalse(ZnameKliceNastaveni.znamyKlic("doslani.d.zz"))
        assertFalse(ZnameKliceNastaveni.znamyKlic("cizi.klic"))
        // zrušená volba (EIČ se na účtenku nikdy netiskne, docs/34 kap. 9.3)
        assertFalse(ZnameKliceNastaveni.znamyKlic("uctenka.eic"))
        // vzhled účtenky: hodnota se ověřuje, ostatní známé klíče ne
        assertTrue(ZnameKliceNastaveni.platnaHodnota("uctenka.text.konec", "T1"))
        assertTrue(ZnameKliceNastaveni.platnaHodnota("uctenka.text.konec", "T1;M0C5:Ahoj."))
        assertFalse(ZnameKliceNastaveni.platnaHodnota("uctenka.text.konec", "T2"))
        assertFalse(ZnameKliceNastaveni.platnaHodnota("uctenka.text.konec", "1;x"))
        assertTrue(ZnameKliceNastaveni.platnaHodnota("qr.okamzita", "1;x"))
    }

    @Test
    fun poObnoveNeplatnyVzhledSeSmazeAPocitaSeZvlast() = sCore { a ->
        pripravDb(a) { t ->
            naplnVsechnyTabulky(t)
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('uctenka.text.konec', 'T1;X0Z9:tohle neni platne')")
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('cizi.klic', 'x')")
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
            assertEquals(1, v.zahozenychKlicu, "jen cizí klíč")
            assertEquals(1, v.zahozenyVzhled, "neplatný vzhled se počítá zvlášť")
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM nastaveni WHERE klic = 'cizi.klic'"))
                val sql = "SELECT count(*) FROM nastaveni WHERE klic = 'uctenka.text.konec' AND hodnota = 'T1'"
                assertEquals(1L, c.driver.dotazLong(sql), "neplatný vzhled je přepsán na výslovně prázdný")
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun poObnovePlatnyVzhledZustane() = sCore { a ->
        pripravDb(a) { t ->
            naplnVsechnyTabulky(t)
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('uctenka.text.konec', 'T1;L1C5:Ahoj!;M0L5:Vlevo')")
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
            assertEquals(0, v.zahozenyVzhled)
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun poObnoveJenZnameKlice() = sCore { a ->
        pripravDb(a) { t ->
            naplnVsechnyTabulky(t)
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('cizi.klic', 'x'), ('doslani.d.zz', '1;x')")
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('doslani.s.0123456789abcdef', '1;POTVRZENA')")
            t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('obnova.ceka_volba', 'stary'), ('uctenka.eic', '1')")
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
            assertEquals(4, v.zahozenychKlicu, "cizí klíč, všechna doslání a zrušená volba EIČ")
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                fun pocet(w: String) = c.driver.dotazLong("SELECT count(*) FROM nastaveni WHERE $w")
                assertEquals(0L, pocet("klic IN ('cizi.klic', 'uctenka.eic') OR klic LIKE 'doslani.%'"))
                assertEquals(0L, pocet("klic = 'obnova.ceka_volba' AND hodnota = 'stary'"))
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }
}
