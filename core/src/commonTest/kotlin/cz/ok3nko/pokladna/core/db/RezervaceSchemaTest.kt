package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/** `rezervace_qr`, `rezervace_polozka` (docs/16 kap. 4.3, 5.4 T2–T2b; D3, D4, D-c). */
class RezervaceSchemaTest {

    private val vznik = "rezervace jen k rezervovanemu cislu QR"

    private fun rez(porad: String, qr: Long = 100, celkem: Long = qr) =
        mapOf("porad_cis" to lit(porad), "castka_qr" to "$qr", "celkem" to "$celkem")

    @Test
    fun vznikJenKRezervovanemuCisluQr() = sDb { t ->
        t.odmitneSql(vznik, t.insert("rezervace_qr", rez(t.cislo())), "rezervace_qr")
        t.odmitneSql(vznik, t.insert("rezervace_qr", rez(t.cislo(UcelCisla.QR))), "rezervace_qr")
        t.odmitneSql(vznik, t.insert("rezervace_qr", rez(t.cislo(UcelCisla.QR, StavCisla.PROPADLO))), "rezervace_qr")
        t.odmitneSql(vznik, t.insert("rezervace_qr", rez("2700009999")), "rezervace_qr")
        val r = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        t.odmitneSql("CHECK constraint failed", t.insert("rezervace_qr", rez(r, qr = 0)), "rezervace_qr")
        t.odmitneSql("CHECK constraint failed", t.insert("rezervace_qr", rez(r, qr = 100, celkem = 99)), "rezervace_qr")
        t.vloz("rezervace_qr", rez(r, qr = 60, celkem = 100))
        assertEquals(1L, t.pocet("rezervace_qr"))
    }

    @Test
    fun rezervaceNemennaANesmazatelna() = sDb { t ->
        val r = t.rezervace()
        t.odmitneSql("rezervace je nemenna", "UPDATE rezervace_qr SET castka_qr = castka_qr", "rezervace_qr")
        t.odmitneSql("rezervaci nelze smazat", "DELETE FROM rezervace_qr", "rezervace_qr", "rezervace_polozka")
        t.db.ciselnaRadaQueries.propadnout(t.cas, DuvodPropadnuti.ZRUSENO, r)
        t.db.ciselnaRadaQueries.smazatRezervacniPolozky(r)
        t.odmitneSql("rezervaci nelze smazat", "DELETE FROM rezervace_qr", "rezervace_qr")
    }

    @Test
    fun polozkyRezervace() = sDb { t ->
        val r = t.rezervace(polozek = 2)
        val radek = mapOf(
            "porad_cis" to lit(r),
            "poradi" to "3",
            "nazev" to "'X'",
            "mnozstvi_tisicin" to "1000",
            "cena_jednotkova" to "1",
            "cena_celkem" to "1",
        )
        t.odmitneSql(
            "polozky rezervace jsou nemenne",
            "UPDATE rezervace_polozka SET nazev = nazev",
            "rezervace_polozka",
        )
        t.odmitneSql(
            "polozky aktivni rezervace nelze smazat",
            "DELETE FROM rezervace_polozka WHERE poradi = 1",
            "rezervace_polozka",
        )
        t.odmitne("polozky aktivni rezervace nelze smazat", "rezervace_polozka") {
            t.db.ciselnaRadaQueries.smazatRezervacniPolozky(r)
        }
        t.vloz("rezervace_polozka", radek)

        // T2a: nejdřív pouzitRezervaci, pak smazat položky
        t.db.ciselnaRadaQueries.pouzitRezervaci(t.cas, r)
        t.odmitneSql(
            "polozky jen k rezervovanemu cislu",
            t.insert("rezervace_polozka", radek + ("poradi" to "4")),
            "rezervace_polozka",
        )
        t.db.ciselnaRadaQueries.smazatRezervacniPolozky(r)
        assertEquals(0L, t.pocet("rezervace_polozka"))

        // T2b: propadnout, pak smazat
        val r2 = t.rezervace(polozek = 1)
        t.db.ciselnaRadaQueries.propadnout(t.cas, DuvodPropadnuti.ZRUSENO, r2)
        t.db.ciselnaRadaQueries.smazatRezervacniPolozky(r2)
        assertEquals(0L, t.pocet("rezervace_polozka"))
        assertEquals(2L, t.pocet("rezervace_qr"))
    }

    @Test
    fun polozkyJenKRezervovanemuCislu() = sDb { t ->
        val radek = { porad: String ->
            mapOf(
                "porad_cis" to lit(porad),
                "poradi" to "1",
                "nazev" to "'X'",
                "mnozstvi_tisicin" to "1000",
                "cena_jednotkova" to "1",
                "cena_celkem" to "1",
            )
        }
        t.odmitneSql(
            "polozky jen k rezervovanemu cislu",
            t.insert("rezervace_polozka", radek(t.cislo())),
            "rezervace_polozka",
        )
        t.odmitneSql(
            "polozky jen k rezervovanemu cislu",
            t.insert("rezervace_polozka", radek("2700009999")),
            "rezervace_polozka",
        )
        // REZERVOVANO bez rezervace_qr: FK
        val r = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        t.odmitneSql("FOREIGN KEY constraint failed", t.insert("rezervace_polozka", radek(r)), "rezervace_polozka")
    }
}
