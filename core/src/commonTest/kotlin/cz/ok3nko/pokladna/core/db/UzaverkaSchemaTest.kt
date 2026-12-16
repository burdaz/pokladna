package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `uzaverka` (docs/35 kap. 3.5, 6, 12; Q3 A): navázání (trzba_po = trzba_do předchozí), horní mez
 * trzba_do ≤ max(trzba.id), jen PLNY (fail-closed), CHECKy včetně fronty 24/48 h, neměnnost, nemazatelnost, REPLACE.
 */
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

    /**
     * Platná uzávěrka (0, 3] se všemi sloupci na hranicích: 2 prodeje (kombinovaná platba), 1 storno, vratka bez vazby,
     * EET potvrzeno/čeká/odmítnuto po jedné, fronta celá po 48 h, hotovost 0 a 9 999 999 999, verze 99.
     */
    private fun TestDb.plny() = mapOf(
        "vytvoreno" to "$cas", "trzba_po" to "0", "trzba_do" to "3", "cas_od" to "${cas - 100}", "cas_do" to "$cas",
        "pocet_prodeju" to "2", "pocet_storen" to "1", "prodej_hotove" to "15000", "prodej_qr" to "5000",
        "storno_hotove" to "-3000", "storno_prevod" to "-2000", "vratky_bez_vazby" to "-1000",
        "pocet_propadlych" to "1",
        "eet_potvrzeno" to "1", "eet_ceka" to "1", "eet_odmitnuto" to "1", "fronta_ceka" to "2",
        "fronta_odmitnuto" to "1", "fronta_po24h" to "3", "fronta_po48h" to "3",
        "fronta_blokace" to lit("KOD_CTYRI,CERTIFIKAT"), "hotovost_pocatek" to "0", "hotovost_konec" to "9999999999",
        "verze" to "99",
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

    /** První uzávěrka začíná od 0; další navazuje přesně na trzba_do poslední (bez mezery i překryvu). */
    @Test
    fun navaznostPrvniAPosledni() = sDb { t ->
        repeat(4) { t.trzba() }
        for (po in listOf(1L, -1L)) t.odmitneSql(nenavazuje, t.insert(tab, t.radek(po, 4, prodeju = 1)), tab)
        t.vloz(tab, t.radek(0, 1, prodeju = 1))
        t.vloz(tab, t.radek(1, 3, prodeju = 2))
        // přeskočení (po > předchozí do) ani překryv (po < předchozí do) ne
        for (po in listOf(4L, 2L, 1L, 0L)) t.odmitneSql(nenavazuje, t.insert(tab, t.radek(po, 4, prodeju = 1)), tab)
        // NULL v trzba_po/trzba_do: fail-closed triggerem (běží před NOT NULL)
        t.odmitneNekterou(
            listOf(nenavazuje, "NOT NULL"),
            t.insert(
                tab,
                t.radek(3, 4, prodeju = 1) + ("trzba_po" to "NULL"),
            ),
            tab,
        )
        t.odmitneNekterou(
            listOf(nenavazuje, "NOT NULL"),
            t.insert(
                tab,
                t.radek(3, 4, prodeju = 1) + ("trzba_do" to "NULL"),
            ),
            tab,
        )
        // trzba_do < trzba_po projde triggerem (≤ max), odmítne CHECK
        t.odmitneSql(chk, t.insert(tab, t.radek(3, 2, prodeju = 1)), tab)
        t.vloz(tab, t.radek(3, 4, prodeju = 1))
        assertEquals(
            listOf("0|1", "1|3", "3|4"),
            t.d.radky("SELECT trzba_po, trzba_do FROM uzaverka ORDER BY id", 2),
        )
    }

    /**
     * Horní mez je max(trzba.id), ne sqlite_sequence: po smazání poslední tržby (roční mazání, zde se zrušenou stráží)
     * projde jen prázdná uzávěrka; nová tržba dostane vyšší id (AUTOINCREMENT) a mez se posune.
     */
    @Test
    fun horniMezPoSmazaniPosledniTrzby() = sDb { t ->
        t.trzba()
        val druha = t.trzba()
        t.vloz(tab, t.radek(0, 1, prodeju = 1))
        t.sql("DROP TRIGGER trzba_nemazat")
        t.sql("DELETE FROM trzba WHERE id = $druha")
        assertEquals(
            listOf("1|$druha"),
            t.d.radky("SELECT (SELECT max(id) FROM trzba), seq FROM sqlite_sequence WHERE name = 'trzba'", 2),
        )
        t.odmitneSql(nenavazuje, t.insert(tab, t.radek(1, druha, prodeju = 1)), tab)
        val treti = t.trzba()
        assertEquals(druha + 1, treti)
        t.vloz(tab, t.radek(1, treti, prodeju = 1))
        assertEquals(listOf("0|1", "1|$treti"), t.d.radky("SELECT trzba_po, trzba_do FROM uzaverka ORDER BY id", 2))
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
            "fronta_blokace" to "'KOD-4'",
            "fronta_blokace" to "''",
            "hotovost_konec" to "-1",
            "storno_hotove" to "1",
            "verze" to "0",
        )) {
            t.odmitneSql(chk, t.insert(tab, t.radek(0, tr, prodeju = 1) + prepis), tab)
        }
        // oponent D2: číslice v kódu blokace projdou (KOD_4)
        t.vloz(tab, t.radek(0, tr, prodeju = 1) + ("fronta_blokace" to "'CERTIFIKAT,KOD_4'"))
        assertEquals(listOf("CERTIFIKAT,KOD_4"), t.d.radky("SELECT fronta_blokace FROM uzaverka", 1))
    }

    /**
     * kontrolor-eet: žádný křížový CHECK mezi údaji rozsahu (eet_*) a stavem fronty (fronta_*) – náprava R17/D1
     * nahrazenou tržbu do odmítnutých fronty nepočítá (docs/26 D1, docs/28 kap. 5.4). Kontrolu dělá core (PR C).
     */
    @Test
    fun eetNadFrontouProjde() = sDb { t ->
        repeat(3) { t.trzba() }
        t.vloz(tab, t.plny() + ("fronta_odmitnuto" to "0") + ("fronta_ceka" to "3"))
        t.vloz(tab, t.radek(3, 3) + ("fronta_ceka" to "0") + ("fronta_odmitnuto" to "0"))
        assertEquals(
            listOf("1|0|1|3", "0|0|0|0"),
            t.d.radky("SELECT eet_odmitnuto, fronta_odmitnuto, eet_ceka, fronta_ceka FROM uzaverka ORDER BY id", 4),
        )
    }

    /** eet_ceka > fronta_ceka (fronta mezitím odeslala) také projde. */
    @Test
    fun eetCekaNadFrontouProjde() = sDb { t ->
        repeat(3) { t.trzba() }
        t.vloz(tab, t.plny() + ("fronta_ceka" to "0") + ("fronta_odmitnuto" to "3"))
        assertEquals(1L, t.pocet(tab, "eet_ceka > fronta_ceka"))
    }

    /** Každý CHECK samostatně: platný řádek s jedinou změnou (případně dvojicí, aby se porušila jen jedna podmínka). */
    @Test
    fun checkVsechny() = sDb { t ->
        repeat(3) { t.trzba() }
        val pripady: List<Map<String, String>> = listOf(
            // sloupcové meze
            mapOf("pocet_prodeju" to "-1"), mapOf("pocet_storen" to "-1"), mapOf("prodej_hotove" to "-1"),
            mapOf("prodej_qr" to "-1"), mapOf("storno_hotove" to "1"), mapOf("storno_prevod" to "1"),
            mapOf("vratky_bez_vazby" to "1"), mapOf("pocet_propadlych" to "-1"),
            mapOf("eet_potvrzeno" to "-1", "eet_ceka" to "3"), mapOf("eet_ceka" to "-1", "eet_potvrzeno" to "3"),
            mapOf("eet_odmitnuto" to "-1", "eet_potvrzeno" to "3"),
            mapOf("fronta_ceka" to "-1"), mapOf("fronta_odmitnuto" to "-1"),
            mapOf("fronta_po24h" to "-1", "fronta_po48h" to "-1"), mapOf("fronta_po48h" to "-1"),
            mapOf("hotovost_pocatek" to "-1"), mapOf("hotovost_pocatek" to "10000000000"),
            mapOf("hotovost_konec" to "-1"), mapOf("hotovost_konec" to "10000000000"),
            mapOf("verze" to "0"), mapOf("verze" to "100"),
            // fronta_blokace: jen A–Z, 0–9, _ a čárka, 1–200 znaků
            mapOf(
                "fronta_blokace" to "''",
            ),
            mapOf("fronta_blokace" to lit("kod_4")), mapOf("fronta_blokace" to lit("KOD 4")),
            mapOf("fronta_blokace" to lit("KOD-4")), mapOf("fronta_blokace" to lit("KOD;CERT")),
            mapOf("fronta_blokace" to lit("KÓD")), mapOf("fronta_blokace" to lit("A".repeat(201))),
            // čas: obojí nebo nic, od ≤ do, vyplněný právě když jsou tržby
            mapOf("cas_od" to "NULL"), mapOf("cas_do" to "NULL"), mapOf("cas_od" to "NULL", "cas_do" to "NULL"),
            mapOf("cas_od" to "${t.cas + 1}"),
            // součet EET = počet tržeb
            mapOf("eet_potvrzeno" to "2"), mapOf("eet_potvrzeno" to "0"),
            // 48 h ≤ 24 h ≤ fronta celkem
            mapOf("fronta_po24h" to "2"), mapOf("fronta_po24h" to "4", "fronta_po48h" to "0"),
            // vratky bez vazby ≥ součet storen (záporné)
            mapOf("vratky_bez_vazby" to "-5001"),
        )
        for (p in pripady) t.odmitneSql(chk, t.insert(tab, t.plny() + p), tab)
        // NOT NULL sloupce (trigger je nehlídá)
        for (s in t.plny().keys -
            setOf("trzba_po", "trzba_do", "cas_od", "cas_do", "fronta_blokace", "hotovost_pocatek", "hotovost_konec")) {
            t.odmitneSql("NOT NULL", t.insert(tab, t.plny() + (s to "NULL")), tab)
        }
        // prázdná uzávěrka s časem ne
        t.odmitneSql(chk, t.insert(tab, t.radek(0, 0) + ("cas_od" to "${t.cas}") + ("cas_do" to "${t.cas}")), tab)
        // hranice projdou: vratky = součet storen, fronta_blokace 200 znaků, hotovost NULL
        t.vloz(tab, t.plny() + ("vratky_bez_vazby" to "-5000") + ("fronta_blokace" to lit("A,".repeat(100))))
        t.vloz(tab, t.radek(3, 3) + ("hotovost_pocatek" to "NULL"))
        assertEquals(
            listOf("-5000|200|0|9999999999|99", "0|∅|∅|∅|1"),
            t.d.radky(
                "SELECT vratky_bez_vazby, length(fronta_blokace), hotovost_pocatek, hotovost_konec, verze " +
                    "FROM uzaverka ORDER BY id",
                5,
            ),
        )
    }

    /** fronta_po24h / po48h: po48h ≤ po24h ≤ čekající + odmítnuté (hranice rovností projde). */
    @Test
    fun fronta24A48() = sDb { t ->
        repeat(3) { t.trzba() }
        val zaklad = t.plny() + ("fronta_ceka" to "5") + ("fronta_odmitnuto" to "2")
        t.odmitneSql(chk, t.insert(tab, zaklad + ("fronta_po24h" to "8") + ("fronta_po48h" to "0")), tab)
        t.odmitneSql(chk, t.insert(tab, zaklad + ("fronta_po24h" to "3") + ("fronta_po48h" to "4")), tab)
        t.vloz(tab, zaklad + ("fronta_po24h" to "7") + ("fronta_po48h" to "7"))
        t.vloz(tab, t.radek(3, 3) + ("fronta_ceka" to "4") + ("fronta_po24h" to "4") + ("fronta_po48h" to "0"))
        assertEquals(
            listOf("5|2|7|7", "4|0|4|0"),
            t.d.radky("SELECT fronta_ceka, fronta_odmitnuto, fronta_po24h, fronta_po48h FROM uzaverka ORDER BY id", 4),
        )
    }

    @Test
    fun nemennaANesmazatelna() = sDb { t ->
        t.vloz(tab, t.radek(0, 0))
        for (s in listOf("trzba_do", "hotovost_konec", "id", "rowid")) {
            t.odmitneSql("uzaverka je nemenna", "UPDATE uzaverka SET $s = $s", tab)
        }
        t.odmitneSql("uzaverku nelze smazat", "DELETE FROM uzaverka", tab)
    }

    /** Každý sloupec (podle table_info) i rowid/_rowid_/oid neměnný; mazání ani podmíněné. */
    @Test
    fun nemennostVsechSloupcu() = sDb { t ->
        repeat(3) { t.trzba() }
        t.vloz(tab, t.plny())
        val sloupce = t.d.pragma("PRAGMA table_info(uzaverka)", 6).map { it.split("|")[1] }
        assertEquals(25, sloupce.size, "$sloupce")
        for (s in sloupce + listOf("rowid", "_rowid_", "oid")) {
            t.odmitneSql("uzaverka je nemenna", "UPDATE uzaverka SET $s = $s", tab)
            t.odmitneSql("uzaverka je nemenna", "UPDATE OR REPLACE uzaverka SET $s = $s", tab)
        }
        t.odmitneSql("uzaverku nelze smazat", "DELETE FROM uzaverka WHERE id = 1", tab)
    }

    /** REPLACE (recursive_triggers): kolize na id přes navazující řádek narazí na stráž mazání. */
    @Test
    fun replace() = sDb { t ->
        t.trzba()
        t.vloz(tab, t.radek(0, 0))
        t.vloz(tab, t.radek(0, 1, prodeju = 1))
        val navazujici = t.radek(1, 1)
        for (prikaz in listOf("INSERT OR REPLACE", "REPLACE")) {
            for (sl in listOf("id", "rowid")) {
                t.odmitneSql("uzaverku nelze smazat", t.insert(tab, mapOf(sl to "1") + navazujici, prikaz), tab)
            }
        }
        t.odmitneSql("uzaverka je nemenna", "UPDATE OR REPLACE uzaverka SET id = 1 WHERE id = 2", tab)
        // kontrola: týž řádek bez kolize projde
        t.vloz(tab, navazujici)
        assertEquals(
            listOf("1|0|0", "2|0|1", "3|1|1"),
            t.d.radky("SELECT id, trzba_po, trzba_do FROM uzaverka ORDER BY id", 3),
        )
    }
}
