package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals

/** `uzaverka` (docs/35 kap. 3.5, 6; Q3 A). Základ (happy path + odmítnutí na trigger); zbytek tester. */
class UzaverkaSchemaTest {

    private val chk = "CHECK constraint failed"
    private val nenavazuje = "uzaverka nenavazuje"
    private val tab = "uzaverka"

    /** Prázdná uzávěrka (po, do]; [prodeju] tržeb CEKA placených hotově po [castka]. */
    private fun TestDb.radek(po: Long, doId: Long, prodeju: Long = 0, castka: Long = 10_000) = mapOf(
        "vytvoreno" to "$cas", "trzba_po" to "$po", "trzba_do" to "$doId",
        "cas_od" to if (prodeju > 0) "$cas" else "NULL", "cas_do" to if (prodeju > 0) "$cas" else "NULL",
        "pocet_prodeju" to "$prodeju", "pocet_storen" to "0", "prodej_hotove" to "${prodeju * castka}",
        "prodej_qr" to "0",
        "storno_hotove" to "0", "storno_prevod" to "0", "vratky_bez_vazby" to "0", "pocet_propadlych" to "0",
        "eet_potvrzeno" to "0", "eet_ceka" to "$prodeju", "eet_odmitnuto" to "0", "fronta_ceka" to "$prodeju",
        "fronta_odmitnuto" to "0", "fronta_po24h" to "0", "fronta_po48h" to "0", "fronta_blokace" to "NULL",
        "hotovost_pocatek" to "NULL", "hotovost_konec" to "NULL", "verze" to "1",
    )

    @Test
    fun navaznostAHorniMez() = sDb { t ->
        // prázdná první uzávěrka (label vlozit)
        t.db.uzaverkaQueries.vlozit(
            t.cas, 0, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, 1000, 1000, 1,
        )
        t.trzba()
        val druha = t.trzba()
        // horní mez: nad max(trzba.id) ne
        t.odmitneSql(nenavazuje, t.insert(tab, t.radek(0, druha + 1, prodeju = 3)), tab)
        // navázání: trzba_po = trzba_do poslední uzávěrky
        t.odmitneSql(nenavazuje, t.insert(tab, t.radek(1, druha, prodeju = 1)), tab)
        t.vloz(tab, t.radek(0, druha, prodeju = 2))
        t.odmitneSql(nenavazuje, t.insert(tab, t.radek(0, druha, prodeju = 2)), tab)
        // prázdná navazující uzávěrka (trzba_do = trzba_po) projde vždy
        t.vloz(tab, t.radek(druha, druha))
        assertEquals(
            listOf("0|0", "0|$druha", "$druha|$druha"),
            t.d.radky("SELECT trzba_po, trzba_do FROM uzaverka ORDER BY id", 2),
        )
    }

    /** op D8: jen v režimu PLNY; bez db_info fail-closed. */
    @Test
    fun jenPlny() {
        sDb(rezim = RezimDb.JEN_OVERENI) { t -> t.odmitneSql(nenavazuje, t.insert(tab, t.radek(0, 0)), tab) }
        sDbBezDbInfo { t -> t.odmitneSql(nenavazuje, t.insert(tab, t.radek(0, 0)), tab) }
    }

    @Test
    fun check() = sDb { t ->
        val tr = t.trzba()
        for (prepis in listOf(
            "eet_ceka" to "0",
            "cas_od" to "NULL",
            "fronta_po48h" to "1",
            "fronta_blokace" to "'blokace'",
            "fronta_blokace" to "'KOD_4'",
            "fronta_blokace" to "''",
            "hotovost_konec" to "-1",
            "storno_hotove" to "1",
            "verze" to "0",
        )) {
            t.odmitneSql(chk, t.insert(tab, t.radek(0, tr, prodeju = 1) + prepis), tab)
        }
        t.vloz(tab, t.radek(0, tr, prodeju = 1) + ("fronta_blokace" to "'CERTIFIKAT,KOD_CTYRI'"))
        assertEquals(1L, t.pocet(tab))
    }

    @Test
    fun nemennaANesmazatelna() = sDb { t ->
        t.vloz(tab, t.radek(0, 0))
        for (s in listOf("trzba_do", "hotovost_konec", "id", "rowid")) {
            t.odmitneSql("uzaverka je nemenna", "UPDATE uzaverka SET $s = $s", tab)
        }
        t.odmitneSql("uzaverku nelze smazat", "DELETE FROM uzaverka", tab)
    }
}
