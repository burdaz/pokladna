package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `export_dat` (docs/35 kap. 3.6, 7.6). Základ (happy path + odmítnutí na trigger); důkladné negativní testy
 * včetně QRC (op Z2) dopíše tester.
 */
class ExportDatSchemaTest {

    private val vznik = "export neodpovida stavu databaze"
    private val zmena = "export: neplatna zmena"
    private val tab = "export_dat"

    /** 1. 1. 2028 00:00 v Praze (= 31. 12. 2027 23:00 UTC): první okamžik, kdy rok [ROK] skončil. */
    private val novyRok = 1_830_297_600L - 3600

    private fun radek(rok: Int = ROK, trzbaMax: Long = 0, trzeb: Long = 0, cisel: Long = 0, vytvoreno: Long = novyRok) =
        mapOf(
            "rok" to "$rok",
            "verze_formatu" to "1",
            "trzba_max" to "$trzbaMax",
            "udalost_max" to "0",
            "pocet_trzeb" to "$trzeb",
            "pocet_cisel" to "$cisel",
            "vytvoreno" to "$vytvoreno",
        )

    private val otisk = "ab".repeat(32)

    /** Rok [ROK] s jednou potvrzenou tržbou a jedním propadlým číslem: export (trzba_max, 1 tržba, 2 čísla) projde. */
    @Test
    fun uplnyRocniExport() = sDb { t ->
        val tr = t.trzba()
        t.potvrd(tr)
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO)
        // rok neskončil (o sekundu dřív v Praze ještě 2027)
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 2, vytvoreno = novyRok - 1)), tab)
        // počty nesedí
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 1)), tab)
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 2, cisel = 2)), tab)
        // trzba_max nad stavem DB i pod tržbou roku
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr + 1, trzeb = 1, cisel = 2)), tab)
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr - 1, trzeb = 1, cisel = 2)), tab)
        // otisk ani potvrzení při vzniku ne
        val sOtiskem = radek(trzbaMax = tr, trzeb = 1, cisel = 2) + ("otisk_sha256" to lit(otisk))
        t.odmitneSql(vznik, t.insert(tab, sOtiskem), tab)
        t.db.exportQueries.vlozit(ROK.toLong(), 1, tr, 0, 1, 2, novyRok)
        val e = t.db.exportQueries.podleId(t.maxId(tab)).executeAsOne()
        assertEquals(listOf(ROK.toLong(), tr, 1L, 2L), listOf(e.rok, e.trzba_max, e.pocet_trzeb, e.pocet_cisel))
    }

    /** Nepotvrzená tržba a otevřená rezervace roku export blokují; rok bez čísel projde (obnova smazaného roku). */
    @Test
    fun neuplnyRokARokBezCisel() = sDb { t ->
        val tr = t.trzba()
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 1)), tab)
        t.potvrd(tr)
        t.rezervace()
        t.odmitneSql(vznik, t.insert(tab, radek(trzbaMax = tr, trzeb = 1, cisel = 2)), tab)
        t.vloz(tab, radek(rok = STARSI, trzbaMax = tr, trzeb = 7, cisel = 7, vytvoreno = t.cas))
        assertEquals(1L, t.pocet(tab))
    }

    /** op D8: jen v režimu PLNY; bez db_info fail-closed. */
    @Test
    fun jenPlny() {
        sDb(rezim = RezimDb.JEN_OVERENI) { t -> t.odmitneSql(vznik, t.insert(tab, radek(rok = STARSI)), tab) }
        sDbBezDbInfo { t -> t.odmitneSql(vznik, t.insert(tab, radek(rok = STARSI)), tab) }
    }

    /** Otisk jednou, pak potvrzení a ověření každé jednou; ostatní sloupce, id a mazání ne. */
    @Test
    fun doplneniANemennost() = sDb { t ->
        t.vloz(tab, radek(rok = STARSI))
        t.odmitneSql(zmena, "UPDATE export_dat SET potvrzeno = 1", tab)
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = '$otisk', overeno = 1", tab)
        t.sql("UPDATE export_dat SET otisk_sha256 = '$otisk'")
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = '${"cd".repeat(32)}'", tab)
        t.odmitneSql(zmena, "UPDATE export_dat SET otisk_sha256 = otisk_sha256", tab)
        t.sql("UPDATE export_dat SET potvrzeno = 2")
        t.odmitneSql(zmena, "UPDATE export_dat SET potvrzeno = 3", tab)
        t.sql("UPDATE export_dat SET overeno = 4")
        t.odmitneSql(zmena, "UPDATE export_dat SET overeno = 5", tab)
        for (s in "rok verze_formatu trzba_max udalost_max pocet_trzeb pocet_cisel vytvoreno".split(" ")) {
            t.odmitneSql("export je nemenny", "UPDATE export_dat SET $s = $s", tab)
        }
        for (s in listOf("id", "rowid")) t.odmitneSql("id exportu je nemenne", "UPDATE export_dat SET $s = 99", tab)
        t.odmitneSql("export nelze smazat", "DELETE FROM export_dat", tab)
        assertEquals(listOf("$otisk|2|4"), t.d.radky("SELECT otisk_sha256, potvrzeno, overeno FROM export_dat", 3))
    }
}
