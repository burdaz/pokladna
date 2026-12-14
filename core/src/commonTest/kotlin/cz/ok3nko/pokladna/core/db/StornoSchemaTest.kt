package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/** Storno (`trzba_storno`, CHECK typu; docs/16 kap. 4.3, 4.6, 13 O10 a N11). */
class StornoSchemaTest {

    private val prevysuje = "storno prevysuje puvodni trzbu"
    private val chk = "CHECK constraint failed"

    @Test
    fun limitSouctu() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        t.storno(prodej, -60)
        t.storno(prodej, -40)
        t.odmitne(prevysuje, "trzba") { t.storno(prodej, -1) }
        assertEquals(-100L, t.d.dotazLong("SELECT sum(celk_trzba) FROM trzba WHERE puvodni_trzba_id = $prodej"))

        val druhy = t.trzba(celkem = 100)
        t.odmitne(prevysuje, "trzba") { t.storno(druhy, -101) }
        t.storno(druhy, -100)
    }

    @Test
    fun jenNaProdej() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        val s = t.storno(prodej, -10)
        t.odmitne("storno musi odkazovat na prodej", "trzba") { t.storno(s, -1) }
        t.odmitne("storno musi odkazovat na prodej", "trzba") { t.storno(9999, -1) }
        // storno bez odkazu, kladné storno, storno na číslo HOTOVE
        val r = t.trzbaRadek(t.cislo(UcelCisla.STORNO), celkem = -10) + ("typ" to "'STORNO'")
        t.selze(t.insert("trzba", r), "trzba")
        t.selze(
            t.insert(
                "trzba",
                t.trzbaRadek(t.cislo(UcelCisla.STORNO)) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej"),
            ),
            "trzba",
        )
        t.odmitneSql(
            "cislo dokladu neni pouzito nebo neodpovida typu",
            t.insert(
                "trzba",
                t.trzbaRadek(t.cislo(), celkem = -1) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej"),
            ),
            "trzba",
        )
        t.vloz(
            "trzba",
            t.trzbaRadek(t.cislo(UcelCisla.STORNO), celkem = -5) + ("typ" to "'STORNO'") +
                ("puvodni_trzba_id" to "$prodej"),
        )
        assertEquals(2L, t.pocet("trzba", "typ = 'STORNO'"))
    }

    /** Částky v haléřích (tester): znaménka po složkách, hranice abs(celk_trzba) < 10^10, 1 haléř. */
    @Test
    fun castkyAZnamenka() = sDb { t ->
        val prodej = t.trzba(celkem = 9_999_999_999, hotove = 9_999_999_998, qr = 1)
        val storno = { celk: Long, hot: Long, qr: Long ->
            t.trzbaRadek(t.cislo(UcelCisla.STORNO), celkem = celk) + mapOf(
                "typ" to "'STORNO'",
                "puvodni_trzba_id" to "$prodej",
                "castka_hotove" to "$hot",
                "castka_qr" to "$qr",
            )
        }
        // smíšená znaménka při správném součtu
        t.odmitneSql(chk, t.insert("trzba", storno(-10, -20, 10)), "trzba")
        t.odmitneSql(chk, t.insert("trzba", storno(-10, 10, -20)), "trzba")
        // nulové storno, kladné storno
        t.odmitneSql(chk, t.insert("trzba", storno(0, 0, 0)), "trzba")
        // abs(celk_trzba) = 10^10 (převýší i původní tržbu → stačí kterékoli odmítnutí)
        t.odmitneNekterou(
            listOf(chk, "storno prevysuje puvodni trzbu"),
            t.insert("trzba", storno(-10_000_000_000, -10_000_000_000, 0)),
            "trzba",
        )
        // prodej: záporná složka, nulový prodej
        t.odmitneSql(
            chk,
            t.insert(
                "trzba",
                t.trzbaRadek(celkem = 100) + ("castka_hotove" to "101") + ("castka_qr" to "-1"),
            ),
            "trzba",
        )
        // pozitivní: 1 haléř, rozpad na hotově + QR, maximum
        t.vloz("trzba", storno(-1, 0, -1))
        t.vloz("trzba", storno(-3, -2, -1))
        t.vloz("trzba", storno(-9_999_999_995, -9_999_999_995, 0))
        assertEquals(0L, t.d.dotazLong("SELECT sum(celk_trzba) FROM trzba"))
        t.odmitne("storno prevysuje puvodni trzbu", "trzba") { t.storno(prodej, -1) }
        t.vloz("trzba", t.trzbaRadek(celkem = 1))
    }

    private val vazba = "storno ma bud vazbu na prodej, nebo duvod bez vazby"

    /** O10 (docs/16 kap. 13, docs/30 kap. 8): vratka bez vazby s důvodem z výčtu; obojí, ani jedno, cizí důvod → ne. */
    @Test
    fun bezVazby() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        val porad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE id = $prodej")!!
        // každý důvod, bez i s číslem prodeje, které v DB není
        t.stornoBezVazby(-500, "JINE_ZARIZENI")
        t.stornoBezVazby(-500, "PRODEJ_NEDOSTUPNY", "2610000001")
        t.stornoBezVazby(-1, "JINE_ZARIZENI", "2719999999")
        // bez vazby se do limitu storen prodeje nepočítá; prodej s vazbou dál jen do své částky
        t.storno(prodej, -100)
        t.odmitne(prevysuje, "trzba") { t.storno(prodej, -1) }
        // cizí a malými písmeny
        t.odmitne("duvod storna bez vazby mimo vycet", "trzba") { t.stornoBezVazby(-10, "VRATNY_OBAL") }
        t.odmitne("duvod storna bez vazby mimo vycet", "trzba") { t.stornoBezVazby(-10, "jine_zarizeni") }
        // obojí
        t.odmitneSql(
            vazba,
            t.insert(
                "trzba",
                t.stornoRadek(-10) + ("puvodni_trzba_id" to "$prodej") + ("duvod_bez_vazby" to "'JINE_ZARIZENI'"),
            ),
            "trzba",
        )
        // ani jedno (i s puvodni_porad_cis)
        t.odmitneSql(vazba, t.insert("trzba", t.stornoRadek(-10)), "trzba")
        t.odmitneSql(vazba, t.insert("trzba", t.stornoRadek(-10) + ("puvodni_porad_cis" to lit(porad))), "trzba")
        // prodej je v DB → jen s vazbou (dvojí vratka, obejití zbytku); i když je to storno, ne prodej
        t.odmitne("storno bez vazby k prodeji v databazi", "trzba") { t.stornoBezVazby(-10, "JINE_ZARIZENI", porad) }
        t.odmitne("storno bez vazby k prodeji v databazi", "trzba") {
            t.stornoBezVazby(-10, "PRODEJ_NEDOSTUPNY", porad)
        }
        val stornoPorad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE puvodni_trzba_id = $prodej")!!
        t.odmitne("storno bez vazby k prodeji v databazi", "trzba") {
            t.stornoBezVazby(-10, "JINE_ZARIZENI", stornoPorad)
        }
        // kladná a nulová částka i bez vazby (CHECK)
        t.odmitne(chk, "trzba") { t.stornoBezVazby(10, "JINE_ZARIZENI") }
        t.odmitne(chk, "trzba") { t.stornoBezVazby(0, "JINE_ZARIZENI") }
        assertEquals(3L, t.pocet("trzba", "duvod_bez_vazby IS NOT NULL"))
    }

    /** O10: puvodni_porad_cis – 10 číslic; s vazbou = číslo odkazovaného prodeje; u prodeje nic z vazby. */
    @Test
    fun puvodniPoradCis() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        val porad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE id = $prodej")!!
        val format = "puvodni porad_cis neni 10 cislic"
        for (spatne in listOf("271000001", "27100000011", "27100000x1", " 2710000001", "")) {
            t.odmitne(format, "trzba") { t.stornoBezVazby(-10, "JINE_ZARIZENI", spatne) }
        }
        val sVazbou = { p: String? ->
            t.stornoRadek(-10) + ("puvodni_trzba_id" to "$prodej") + ("puvodni_porad_cis" to lit(p))
        }
        t.odmitneSql("puvodni porad_cis neodpovida prodeji", t.insert("trzba", sVazbou("2710000099")), "trzba")
        t.odmitneSql(format, t.insert("trzba", sVazbou("27")), "trzba")
        t.vloz("trzba", sVazbou(porad))
        t.vloz("trzba", sVazbou(null))
        // prodej nemá vazbu, důvod ani původní číslo (CHECK)
        t.odmitneSql(chk, t.insert("trzba", t.trzbaRadek() + ("duvod_bez_vazby" to "'JINE_ZARIZENI'")), "trzba")
        t.odmitneSql(chk, t.insert("trzba", t.trzbaRadek() + ("puvodni_porad_cis" to lit(porad))), "trzba")
        // sloupce O10 jsou neměnné (trzba_data_nemenna)
        val s = t.stornoBezVazby(-10, "JINE_ZARIZENI", "2610000001")
        for (set in listOf(
            "duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY'",
            "duvod_bez_vazby = NULL, puvodni_trzba_id = $prodej",
            "puvodni_porad_cis = '2610000002'",
            "puvodni_porad_cis = puvodni_porad_cis",
        )) {
            t.odmitneSql("data trzby jsou nemenna", "UPDATE trzba SET $set WHERE id = $s", "trzba")
        }
    }

    /**
     * N11 (docs/16 kap. 13 O10, fáze 4): před smazáním roku Y převede storno z pozdějšího roku vazbu na „bez vazby“
     * (PRODEJ_NEDOSTUPNY, puvodni_porad_cis zůstává) – jen s auditem ROCNI_MAZANI 'rok=<Y>' jako posledním záznamem.
     */
    @Test
    fun rocniMazaniPrevodStorna() = sDb { t ->
        val nemenna = "data trzby jsou nemenna"
        val prevod = "puvodni_trzba_id = NULL, duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY'"
        val prodej = t.trzba(celkem = 1000, porad = t.cislo(rok = STARSI))
        val porad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE id = $prodej")!!
        fun storno(rok: Int = ROK, puvodniPorad: String? = porad, pro: Long = prodej): Long {
            t.vloz(
                "trzba",
                t.stornoRadek(-10, rok) + ("puvodni_trzba_id" to "$pro") + ("puvodni_porad_cis" to lit(puvodniPorad)),
            )
            return t.maxId("trzba")
        }
        fun audit(detail: String, typ: TypUdalosti = TypUdalosti.ROCNI_MAZANI) =
            t.db.udalostQueries.zapsat(t.cas, typ, detail)

        val s = storno()
        // bez auditu
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        // audit jiného roku, jiného typu, nebo ne jako poslední záznam
        audit("rok=$ROK")
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        audit("rok=$STARSI", TypUdalosti.ZASAH_BLOKACE)
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        audit("rok=$STARSI")
        t.udalost(TypUdalosti.MIGRACE)
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        audit("rok=$STARSI;x")
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")

        audit("rok=$STARSI")
        // i s auditem: jiný důvod, změna dalšího sloupce, ponechaná vazba, změna původního čísla
        for (set in listOf(
            "puvodni_trzba_id = NULL, duvod_bez_vazby = 'JINE_ZARIZENI'",
            "$prevod, celk_trzba = -9",
            "$prevod, data_xml = data_xml || ' '",
            "duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY'",
            "puvodni_trzba_id = NULL",
            "$prevod, puvodni_porad_cis = NULL",
            "$prevod, puvodni_porad_cis = '2610000099'",
        )) {
            t.odmitneNekterou(listOf(nemenna, chk), "UPDATE trzba SET $set WHERE id = $s", "trzba")
        }
        // storno bez puvodni_porad_cis převést nejde (ztratilo by vazbu úplně)
        val bezCisla = storno(puvodniPorad = null)
        // storno ze stejného roku jako prodej (smaže se s ním)
        val stejnyRok = storno(rok = STARSI)
        // prodej sám se nemění
        audit("rok=$STARSI")
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $bezCisla", "trzba")
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $stejnyRok", "trzba")
        t.odmitneSql(nemenna, "UPDATE trzba SET duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY' WHERE id = $prodej", "trzba")

        // povolený převod (víc storen jedním auditem), pak zpět ne
        val s2 = storno()
        t.sql("UPDATE trzba SET $prevod WHERE id IN ($s, $s2)")
        assertEquals(
            listOf("∅|PRODEJ_NEDOSTUPNY|$porad", "∅|PRODEJ_NEDOSTUPNY|$porad"),
            t.d.radky(
                "SELECT puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis FROM trzba WHERE id IN ($s, $s2)",
                3,
            ),
        )
        t.odmitneSql(
            nemenna,
            "UPDATE trzba SET puvodni_trzba_id = $prodej, duvod_bez_vazby = NULL WHERE id = $s",
            "trzba",
        )
        // mazání dál zakázané (D1; roční mazání přidá fáze 4)
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = $prodej", "trzba")
    }
}
