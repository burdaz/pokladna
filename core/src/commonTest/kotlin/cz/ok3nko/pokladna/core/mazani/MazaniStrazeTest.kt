package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.pragma
import cz.ok3nko.pokladna.core.db.vTransakci
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Řádkové stráže mazání bez triggeru auditu (docs/48 kap. 15): po `DROP TRIGGER udalost_rocni_mazani` stojí
 * s podvrženým `ROCNI_MAZANI` jen ony. Ukazuje, co drží samy a co hlídá pouze trigger auditu.
 */
class MazaniStrazeTest {
    private val y = 2026
    private val vRoce = zacatekRoku(2026) + 300 * DEN
    private val vse = arrayOf("trzba", "cislo_dokladu", "rezervace_qr", "ciselna_rada")

    private fun bezAuditu(napln: (TestDb) -> Unit = { it.dvaRoky() }, blok: (TestDb) -> Unit) =
        poMigraciV1(napln = napln) { t -> t.bezTriggeru("udalost_rocni_mazani") { blok(t) } }

    private fun TestDb.podvrh(detail: String = opravneniText(y)) =
        db.udalostQueries.zapsat(CAS_MAZANI, TypUdalosti.ROCNI_MAZANI, detail)

    private fun TestDb.exportNavzdory() = bezTriggeru("export_dat_vznik") { exportRoku(y) }

    @Test
    fun nepotvrzenaTrzba() {
        for (odmitnout in listOf(false, true)) {
            var id = 0L
            bezAuditu({ t ->
                id = t.prodejV(y, vRoce)
                if (odmitnout) t.odmitni(id)
                t.dvaRoky()
            }) { t ->
                t.exportNavzdory()
                t.podvrh()
                t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = $id", *vse)
                t.sql("DELETE FROM trzba WHERE id = ${volna(t)}")
            }
        }
    }

    /** Potvrzená tržba mazaného roku, na kterou neodkazuje storno. */
    private fun volna(t: TestDb): Long {
        val sql = "SELECT max(id) FROM trzba WHERE ${vRoce(y)} AND stav_eet = 'POTVRZENA' " +
            "AND id NOT IN (SELECT puvodni_trzba_id FROM trzba WHERE puvodni_trzba_id IS NOT NULL)"
        return checkNotNull(t.d.dotazLong(sql))
    }

    @Test
    fun trzbaNadMaximem() = bezAuditu { t ->
        t.exportRoku(y)
        t.podvrh("rok=$y;trzba_max=1")
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = ${volna(t)}", *vse)
        t.podvrh()
        t.sql("DELETE FROM trzba WHERE id = ${volna(t)}")
    }

    @Test
    fun rezervovaneCislo() = bezAuditu { t ->
        t.exportRoku(y)
        val r = t.rezervaceV(y, vRoce)
        t.prijatyProdej(2027, den = 20) // rezervace nesmí být nejvyšší číslo, jinak by ji držela jiná podmínka
        t.podvrh()
        t.odmitneSql("rezervaci nelze smazat", "DELETE FROM rezervace_qr WHERE porad_cis = '$r'", *vse)
        t.odmitneSql("cislo nelze smazat", "DELETE FROM cislo_dokladu WHERE porad_cis = '$r'", *vse)
        t.db.ciselnaRadaQueries.propadnout(vRoce + 1, DuvodPropadnuti.ZRUSENO, r)
        t.podvrh()
        t.sql("DELETE FROM rezervace_qr WHERE porad_cis = '$r'")
        t.sql("DELETE FROM cislo_dokladu WHERE porad_cis = '$r'")
    }

    @Test
    fun nejvyssiRowidCisla() = bezAuditu { t ->
        t.exportRoku(y)
        val r = t.rezervaceV(y, vRoce)
        t.db.ciselnaRadaQueries.propadnout(vRoce + 1, DuvodPropadnuti.ZRUSENO, r)
        t.podvrh()
        t.sql("DELETE FROM rezervace_qr WHERE porad_cis = '$r'")
        val smaz = "DELETE FROM cislo_dokladu WHERE porad_cis = '$r'"
        t.odmitneSql("cislo nelze smazat", smaz, *vse)
        t.prijatyProdej(2027, den = 20)
        t.podvrh()
        t.sql(smaz)
    }

    /** Bez ověřeného exportu nesmí zmizet tržba ani řada; propadlé číslo bez tržby hlídá jen trigger auditu. */
    @Test
    fun rokBezOverenehoExportu() = bezAuditu { t ->
        for (neovereny in listOf(false, true)) {
            if (neovereny) t.exportRoku(y, overeny = false)
            t.podvrh()
            t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = ${volna(t)}", *vse)
            t.podvrh("hotovo;rok=$y;trzeb=6;cisel=8;rady=0:8")
            t.odmitneSql("radu nelze smazat", "DELETE FROM ciselna_rada WHERE rok = $y", *vse)
        }
        t.podvrh()
        val propadla = "stav = 'PROPADLO' AND ${vRoce(y)}"
        t.sql("DELETE FROM rezervace_qr WHERE porad_cis IN (SELECT porad_cis FROM cislo_dokladu WHERE $propadla)")
        t.sql("DELETE FROM cislo_dokladu WHERE $propadla")
        assertEquals(0L, t.pocet("cislo_dokladu", propadla))
    }

    /** Řadu s čísly drží cizí klíč i po podvrženém `hotovo`. */
    @Test
    fun radaSCisly() = bezAuditu { t ->
        t.exportRoku(y)
        val smaz = "DELETE FROM ciselna_rada WHERE rok = $y"
        t.podvrh("hotovo;rok=$y;trzeb=6;cisel=8;rady=0:8")
        t.odmitneSql("FOREIGN KEY constraint failed", smaz, *vse)
        // jiný rok a podobný začátek
        for (detail in listOf("hotovo;rok=2027;x", "hotovo;rok=${y}x", "hotovo;rok=$y")) {
            t.podvrh(detail)
            t.odmitneSql("radu nelze smazat", smaz, *vse)
        }
    }

    /** Zastaralý export (obnova po něm) stráže propustí: jeho platnost hlídá jen trigger auditu. */
    @Test
    fun zastaralyExportProjde() = bezAuditu { t ->
        t.exportRoku(y)
        t.udalost(TypUdalosti.OBNOVA_ZALOHY)
        vTransakci(t.d) {
            val tok = TokMazani(t, y, CAS_MAZANI)
            tok.doHotovo()
            tok.hotovo("hotovo;rok=$y;x")
            tok.smazRady()
        }
        assertEquals(0L, t.pocet("ciselna_rada", "rok = $y"))
        assertEquals(emptyList(), t.d.pragma("PRAGMA foreign_key_check", 4))
    }

    /**
     * `REPLACE` s platným oprávněním: tržbu ani číslo jiného roku nepřepíše. Poslední číslo řady mazaného roku ano
     * (oprávnění jeho smazání dovoluje), ale dokud v roce číslo je, závěrečný audit neprojde a transakce se vrátí.
     */
    @Test
    fun replaceSOpravnenim() = poMigraciV1(napln = { it.dvaRoky() }) { t ->
        t.exportRoku(y)
        fun replace(tabulka: String, kde: String) = "INSERT OR REPLACE INTO $tabulka SELECT * FROM $tabulka WHERE $kde"
        fun posledni(rok: Int) = "rok = $rok AND poradi = (SELECT max(poradi) FROM cislo_dokladu WHERE rok = $rok)"
        t.odmitne("rocni mazani: neplatny audit", "udalost", *vse) {
            vTransakci(t.d) {
                val tok = TokMazani(t, y, CAS_MAZANI)
                tok.opravneni()
                t.odmitneSql("trzba vznika jen jako CEKA", replace("trzba", "id = ${volna(t)}"), *vse)
                t.odmitneSql("cislo nelze smazat", replace("cislo_dokladu", posledni(2027)), *vse)
                t.sql(replace("cislo_dokladu", posledni(y)))
                tok.hotovo()
            }
        }
        TokMazani(t, y, CAS_MAZANI).cele()
    }

    /**
     * `REPLACE` potvrzené tržby novou ve stavu `CEKA` se stejným číslem: původní smí zmizet díky oprávnění, nová už
     * smazat nejde a závěrečný audit ji v roce najde.
     */
    @Test
    fun replaceTrzbyVeStavuCeka() = poMigraciV1(napln = { it.dvaRoky() }) { t ->
        t.exportRoku(y)
        val sloupce = "prostredi, typ, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, celk_trzba, " +
            "castka_hotove, castka_qr, data_xml, vytvoreno"
        val prodej = "SELECT max(id) FROM trzba WHERE typ = 'PRODEJ' AND ${vRoce(y)}"
        val porad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE id = ($prodej)")
        t.odmitne("rocni mazani: neplatny audit", "udalost", *vse) {
            vTransakci(t.d) {
                val tok = TokMazani(t, y, CAS_MAZANI)
                tok.opravneni()
                tok.prevedStorna()
                tok.smazRezervace()
                t.sql("INSERT OR REPLACE INTO trzba ($sloupce) SELECT $sloupce FROM trzba WHERE id = ($prodej)")
                assertEquals(1L, t.pocet("trzba", "porad_cis = '$porad' AND stav_eet = 'CEKA'"), "REPLACE prošel")
                t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE porad_cis = '$porad'", *vse)
                t.sql("DELETE FROM trzba WHERE ${vRoce(y)} AND stav_eet = 'POTVRZENA'")
                t.sql("DELETE FROM cislo_dokladu WHERE rok = $y AND porad_cis <> '$porad'")
                tok.hotovo()
            }
        }
        TokMazani(t, y, CAS_MAZANI).cele()
    }
}
