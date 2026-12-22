package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.StavCisla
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
                t.trzbaRadek(t.cislo(), celkem = -1) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej") +
                    ("puvodni_porad_cis" to lit(t.poradTrzby(prodej))),
            ),
            "trzba",
        )
        t.vloz("trzba", t.stornoSVazbouRadek(prodej, -5))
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
                "puvodni_porad_cis" to lit(t.poradTrzby(prodej)),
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
        // číslo z této DB bez tržby (propadlé, rezervované QR) – review op 6
        val propadle = t.cislo(UcelCisla.QR, StavCisla.PROPADLO)
        val rezervovane = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        for (c in listOf(propadle, rezervovane)) {
            t.odmitne("storno bez vazby k prodeji v databazi", "trzba") {
                t.stornoBezVazby(-10, "PRODEJ_NEDOSTUPNY", c)
            }
            t.odmitne("storno bez vazby k prodeji v databazi", "trzba") { t.stornoBezVazby(-10, "JINE_ZARIZENI", c) }
        }
        // kladná a nulová částka i bez vazby (CHECK)
        t.odmitne(chk, "trzba") { t.stornoBezVazby(10, "JINE_ZARIZENI") }
        t.odmitne(chk, "trzba") { t.stornoBezVazby(0, "JINE_ZARIZENI") }
        assertEquals(3L, t.pocet("trzba", "duvod_bez_vazby IS NOT NULL"))
    }

    /**
     * O10: puvodni_porad_cis – s vazbou povinně = číslo odkazovaného prodeje (review op 1, bz 2); bez vazby
     * PRODEJ_NEDOSTUPNY 10 číslic, JINE_ZARIZENI porad_cis podle XSD (1–25 znaků, kontrolor); u prodeje nic z vazby.
     */
    @Test
    fun puvodniPoradCis() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        val porad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE id = $prodej")!!
        val format = "puvodni porad_cis neni 10 cislic"
        val xsd = "puvodni porad_cis neni porad_cis podle XSD"
        for (spatne in listOf("271000001", "27100000011", "27100000x1", " 2710000001", "", "２７１０００００01")) {
            t.odmitne(format, "trzba") { t.stornoBezVazby(-10, "PRODEJ_NEDOSTUPNY", spatne) }
        }
        // cizí pokladna: XSD string25 [0-9a-zA-Z.,:;/#\-_ ]
        for (dobre in listOf("1", "271000001", "A-1/2026#3", "x".repeat(25), "a.b,c:d;e/f#g-h_i j", "0000000000")) {
            t.stornoBezVazby(-1, "JINE_ZARIZENI", dobre)
        }
        for (spatne in listOf("", "x".repeat(26), "a@b", "č1", "a\tb", "a'b", "a\"b", "a*b", "a[b")) {
            t.odmitne(xsd, "trzba") { t.stornoBezVazby(-1, "JINE_ZARIZENI", spatne) }
        }
        t.odmitneSql(
            xsd,
            t.insert(
                "trzba",
                t.stornoRadek(-1) + ("duvod_bez_vazby" to "'JINE_ZARIZENI'") +
                    ("puvodni_porad_cis" to "'A1' || char(0) || 'x@y'"),
            ),
            "trzba",
        )
        val sVazbou = { p: String? ->
            t.stornoRadek(-10) + ("puvodni_trzba_id" to "$prodej") + ("puvodni_porad_cis" to lit(p))
        }
        t.odmitneSql("puvodni porad_cis neodpovida prodeji", t.insert("trzba", sVazbou("2710000099")), "trzba")
        // s vazbou bez čísla prodeje ne (předpoklad převodu N11)
        t.odmitneSql("puvodni porad_cis neodpovida prodeji", t.insert("trzba", sVazbou(null)), "trzba")
        t.odmitneNekterou(
            listOf(format, "puvodni porad_cis neodpovida prodeji"),
            t.insert("trzba", sVazbou("27")),
            "trzba",
        )
        t.vloz("trzba", sVazbou(porad))
        // prodej nemá vazbu, důvod ani původní číslo (CHECK)
        t.odmitneSql(chk, t.insert("trzba", t.trzbaRadek() + ("duvod_bez_vazby" to "'JINE_ZARIZENI'")), "trzba")
        t.odmitneSql(chk, t.insert("trzba", t.trzbaRadek() + ("puvodni_porad_cis" to lit(porad))), "trzba")
        // sloupce O10 jsou neměnné (trzba_vazba_nemenna)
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
     * (PRODEJ_NEDOSTUPNY, puvodni_porad_cis zůstává) – jen s auditem ROCNI_MAZANI 'rok=<Y>;trzba_max=<n>' jako
     * posledním záznamem a jen u storen s id ≤ n (vzniklých před auditem).
     */
    @Test
    fun rocniMazaniPrevodStorna() = sDb { t ->
        val nemenna = "data trzby jsou nemenna"
        val prevod = "puvodni_trzba_id = NULL, duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY'"
        val prodej = t.trzba(celkem = 1000, porad = t.cislo(rok = STARSI))
        val porad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE id = $prodej")!!
        fun storno(rok: Int = ROK): Long {
            t.vloz("trzba", t.stornoSVazbouRadek(prodej, -10, rok))
            return t.maxId("trzba")
        }

        // tvar i podmínky auditu hlídá od v2 udalost_rocni_mazani (MazaniSchemaV2Test); tady jen řádková stráž
        fun audit(detail: String, typ: TypUdalosti = TypUdalosti.ROCNI_MAZANI) =
            t.bezTriggeru("udalost_rocni_mazani") { t.db.udalostQueries.zapsat(t.cas, typ, detail) }
        val max = { "trzba_max=${t.maxId("trzba")}" }

        val s = storno()
        // bez auditu
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        // audit jiného roku, jiného typu, ne jako poslední záznam, starý tvar, trzba_max před stornem, NUL
        for ((detail, typ) in listOf(
            "rok=$ROK;${max()}" to TypUdalosti.ROCNI_MAZANI,
            "rok=$STARSI;${max()}" to TypUdalosti.ZASAH_BLOKACE,
            "rok=$STARSI" to TypUdalosti.ROCNI_MAZANI,
            "rok=$STARSI;x" to TypUdalosti.ROCNI_MAZANI,
            "rok=$STARSI;trzba_max=${s - 1}" to TypUdalosti.ROCNI_MAZANI,
            "rok=$STARSI;trzba_max=" to TypUdalosti.ROCNI_MAZANI,
            "rok=$STARSI;trzba_max=${"9".repeat(19)}" to TypUdalosti.ROCNI_MAZANI,
            "rok=$STARSI;${max()};x" to TypUdalosti.ROCNI_MAZANI,
        )) {
            audit(detail, typ)
            t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        }
        audit("rok=$STARSI;${max()}")
        t.udalost(TypUdalosti.MIGRACE)
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        t.bezTriggeru("udalost_rocni_mazani") {
            t.sql(
                "INSERT INTO udalost (cas, typ, detail) " +
                    "VALUES (1, 'ROCNI_MAZANI', 'rok=$STARSI;${max()}' || char(0) || 'x')",
            )
        }
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")

        audit("rok=$STARSI;${max()}")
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
        // storno ze stejného roku jako prodej (smaže se s ním)
        val stejnyRok = storno(rok = STARSI)
        // storno vzniklé po auditu (id > trzba_max) audit nepovolí
        audit("rok=$STARSI;${max()}")
        val poAuditu = storno()
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $poAuditu", "trzba")
        // prodej sám se nemění
        audit("rok=$STARSI;${max()}")
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $stejnyRok", "trzba")
        t.odmitneSql(nemenna, "UPDATE trzba SET duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY' WHERE id = $prodej", "trzba")

        // povolený převod (víc storen jedním auditem), pak zpět ne
        val s2 = poAuditu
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
        // smazat tržbu nejde ani s tímto auditem: chybí ověřený export roku (docs/48 kap. 3.2)
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = $prodej", "trzba")
    }
}
