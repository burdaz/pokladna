package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.OTISKY
import cz.ok3nko.pokladna.core.db.OtiskSchematu
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pouzij
import cz.ok3nko.pokladna.core.db.pragma
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.userVersion
import cz.ok3nko.pokladna.core.db.vAdresari
import cz.ok3nko.pokladna.core.db.vTransakci
import cz.ok3nko.pokladna.core.export.audit
import cz.ok3nko.pokladna.core.export.cisloV
import cz.ok3nko.pokladna.core.export.trzbaV
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Ověření DDL v2 naostro (docs/48 kap. 14 (a)): vydaná v1 s daty → skutečná migrace `1.sqm` → tok ročního mazání
 * surovým SQL. Úspěch a každá překážka zvlášť; za každou překážkou se ukáže, že po jejím odstranění mazání projde,
 * takže odmítnutí způsobila právě ona.
 */
class MazaniSchemaV2Test {
    private val neplatny = "rocni mazani: neplatny audit"
    private val y = 2026
    private val cas = zacatekRoku(2027) + 30 * DEN

    /** Rok 2026 celý, 2027 s přijatým prodejem, stornem k prodeji z 2026 (čeká) a posledním přijatým prodejem. */
    private fun zaklad(t: TestDb) {
        val b = t.celyRok(y)
        t.prijatyProdej(2027)
        val s = t.stornoV(b, -1_000, 2027, zacatekRoku(2027) + 11 * DEN)
        t.ukonci(t.pokus(s), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
        t.prijatyProdej(2027, den = 12)
    }

    private fun sZakladem(blok: (TestDb) -> Unit) = poMigraciV1(napln = ::zaklad, blok = blok)

    private fun TestDb.neprojde(rok: Int = y, kdy: Long = cas) =
        odmitne(neplatny, "udalost") { TokMazani(this, rok, kdy).opravneni() }

    private fun TestDb.projde(rok: Int = y, kdy: Long = cas) {
        TokMazani(this, rok, kdy).cele()
        assertEquals(0L, pocet("ciselna_rada", "rok = $rok"))
        assertEquals(0L, pocet("cislo_dokladu", "rok = $rok"))
        assertEquals(emptyList(), d.pragma("PRAGMA foreign_key_check", 4))
    }

    /** Bod 4: rok nejvyššího čísla (`rowid`), tržby a pokusu – překážku má dělat právě jeden z nich. */
    private fun TestDb.rokyNejvyssich(): List<String> {
        val cislo = "SELECT rok FROM cislo_dokladu WHERE rowid = (SELECT max(rowid) FROM cislo_dokladu)"
        val trzba = "SELECT rok FROM cislo_dokladu JOIN trzba USING (porad_cis) WHERE id = "
        val pokus = "(SELECT trzba_id FROM pokus_odeslani WHERE id = (SELECT max(id) FROM pokus_odeslani))"
        return d.radky("SELECT ($cislo), ($trzba (SELECT max(id) FROM trzba)), ($trzba $pokus)", 3).single().split("|")
    }

    /** Export mimo podmínky `export_dat_vznik` (překážka, kterou by jinak zachytil už on). */
    private fun TestDb.exportNavzdory(rok: Int = y) = bezTriggeru("export_dat_vznik") { exportRoku(rok) }

    @Test
    fun migraceVydaneV1() = vAdresari { adresar ->
        val p = parametry()
        val tabulky = VSECHNY - "udalost" - "nastaveni"
        var pred = emptyList<String>()
        var udalosti = 0L
        zalozV1(adresar, p) { t ->
            zaklad(t)
            assertEquals(1L, t.d.userVersion())
            assertNull(OtiskSchematu.over(t.d, 1, OTISKY))
            pred = tabulky.map { t.tabulka(it) }
            udalosti = t.maxId("udalost")
        }
        otevriSMigraci(adresar, p).pouzij { d ->
            val t = TestDb(d, p.prostredi)
            assertEquals(2L, d.userVersion())
            assertNull(OtiskSchematu.over(d, 2, OTISKY), "otisk migrované v1")
            assertEquals(pred, tabulky.map { t.tabulka(it) })
            assertEquals(udalosti + 1, t.maxId("udalost"))
            assertTrue(d.dotazString("SELECT detail FROM udalost ORDER BY id DESC LIMIT 1")!!.startsWith("z=1;na=2;"))
            assertEquals(listOf("ok"), d.pragma("PRAGMA integrity_check", 1))
        }
        assertTrue(platforma.existuje(cesta(adresar, p.soubor.snimek(1, 1).nazev)))
    }

    @Test
    fun celyTokSmazeJenRok() = sZakladem { t ->
        t.exportRoku(y)
        val smazane = t.d.radky("SELECT id FROM trzba WHERE ${vRoce(y)}", 1).joinToString()
        val prevadene = t.d.dotazLong("SELECT id FROM trzba WHERE typ = 'STORNO' AND NOT ${vRoce(y)}")!!
        val dataXml = "SELECT data_xml FROM trzba WHERE id = $prevadene"
        val xmlPred = t.d.dotazString(dataXml)
        // co musí zůstat bajtově shodné (včetně rowid)
        val zbyva = listOf(
            "trzba" to "id NOT IN ($smazane) AND id <> $prevadene",
            "polozka" to "trzba_id NOT IN ($smazane)",
            "pokus_odeslani" to "trzba_id NOT IN ($smazane)",
            "varovani" to "pokus_id IN (SELECT id FROM pokus_odeslani WHERE trzba_id NOT IN ($smazane))",
            "vydana_uctenka" to "trzba_id NOT IN ($smazane)",
            "cislo_dokladu" to "rok <> $y",
            "rezervace_qr" to "substr(porad_cis, 1, 2) <> '26'",
            "rezervace_polozka" to "substr(porad_cis, 1, 2) <> '26'",
            "ciselna_rada" to "rok <> $y",
            "udalost" to "typ <> 'ROCNI_MAZANI'",
        ) + listOf("export_dat", "uzaverka", "predvolba", "certifikat", "nastaveni", "pokladna", "db_info", "prodejce")
            .map { it to "1 = 1" }
        val pred = zbyva.map { (tab, kde) -> t.radek(tab, kde) }
        for (tab in listOf("polozka", "varovani", "vydana_uctenka", "rezervace_qr", "rezervace_polozka", "predvolba")) {
            assertTrue(t.pocet(tab) > 0, "fixtura nemá řádky $tab")
        }

        t.projde()

        assertEquals(pred, zbyva.map { (tab, kde) -> t.radek(tab, kde) })
        assertEquals(0L, t.pocet("trzba", "id IN ($smazane)"))
        // kaskády: po smazaných tržbách a číslech nic nezůstalo
        for (tab in listOf("polozka", "pokus_odeslani", "vydana_uctenka")) {
            assertEquals(0L, t.pocet(tab, "trzba_id IN ($smazane)"), tab)
        }
        assertEquals(0L, t.pocet("varovani", "pokus_id NOT IN (SELECT id FROM pokus_odeslani)"))
        assertEquals(0L, t.pocet("rezervace_qr") + t.pocet("rezervace_polozka"))
        // N11: storno z pozdějšího roku bez vazby, číslo prodeje a data_xml beze změny, dál čeká
        assertEquals(
            listOf("∅|PRODEJ_NEDOSTUPNY|CEKA|1"),
            t.d.radky(
                "SELECT puvodni_trzba_id, duvod_bez_vazby, stav_eet, puvodni_porad_cis LIKE '26%' FROM trzba " +
                    "WHERE id = $prevadene",
                4,
            ),
        )
        assertEquals(xmlPred, t.d.dotazString(dataXml))
        assertEquals(
            listOf("rok=2026;trzba_max=${t.maxId("trzba")}", "hotovo;rok=2026;trzeb=6;cisel=8;rady=0:8"),
            t.d.radky("SELECT detail FROM udalost WHERE typ = 'ROCNI_MAZANI' ORDER BY id", 1),
        )
        assertEquals(listOf("ok"), t.d.pragma("PRAGMA integrity_check", 1))
        // číslo smazaného roku nevznikne znovu, prodej dál ano
        t.odmitne("rok byl smazan", "ciselna_rada") { t.rada(y) }
        t.prijatyProdej(2027, den = 40)
        t.exportNavzdoryNelze()
    }

    /** Po smazání už rok v řadě není: druhé oprávnění téhož roku neprojde. */
    private fun TestDb.exportNavzdoryNelze() {
        exportNavzdory()
        neprojde()
    }

    @Test
    fun vProdukciSDvemaRadami() = poMigraciV1(
        EetEnvironment.PRODUKCE,
        napln = { t ->
            t.celyRok(y)
            // druhá řada téhož roku (změna Z)
            t.potvrdV(t.trzbaV(t.cisloV(y, zacatekRoku(y) + 300 * DEN, z = 2), zacatekRoku(y) + 300 * DEN), cas)
            t.prijatyProdej(2027)
        },
    ) { t ->
        t.exportRoku(y)
        t.odmitne(neplatny, "udalost", "trzba", "ciselna_rada") {
            vTransakci(t.d) {
                val tok = TokMazani(t, y, cas)
                tok.doHotovo()
                tok.hotovo(t.hotovoText(y, rady = "1:8"))
            }
        }
        // na pořadí řad nezáleží
        vTransakci(t.d) {
            val tok = TokMazani(t, y, cas)
            tok.doHotovo()
            tok.hotovo(t.hotovoText(y, rady = "2:1,1:8"))
            tok.smazRady()
        }
        assertEquals(0L, t.pocet("ciselna_rada", "rok = $y"))
    }

    /**
     * Kontrola cizího klíče `puvodni_trzba_id` při mazání prodeje čte částečný index `trzba_storna`, ne celou tabulku
     * (jinak by mazání bylo kvadratické, docs/48 kap. 12). Program `EXPLAIN`: addr, opcode, p1, p2 = kořen stromu.
     */
    @Test
    fun ciziKlicStornaCteCastecnyIndex() = sZakladem { t ->
        val koren = t.d.dotazLong("SELECT rootpage FROM sqlite_master WHERE name = 'trzba_storna'")
        val cteni = t.d.radky("EXPLAIN DELETE FROM trzba WHERE id = 1", 4).map { it.split("|") }
            .filter { it[1] == "OpenRead" }.map { it[3].toLong() }
        assertTrue(koren in cteni, "OpenRead $cteni neobsahuje kořen indexu trzba_storna $koren")
    }

    // --- audit OPRAVA_PLATBY kombinované platby (docs/48 kap. 14) ---

    @Test
    fun opravaPlatbyProjdeIPoSmazani() = sZakladem { t ->
        val tvary = listOf("hotovost", "obnova").map { "$it;zaevidovano=2700000001;puvodni=2600000007" }
        for (d in tvary) t.audit(TypUdalosti.OPRAVA_PLATBY, d, cas)
        t.exportRoku(y)
        for (d in tvary) t.audit(TypUdalosti.OPRAVA_PLATBY, d, cas)
        t.projde()
        for (d in tvary) t.audit(TypUdalosti.OPRAVA_PLATBY, d, cas)
        assertEquals(6L, t.pocet("udalost", "typ = 'OPRAVA_PLATBY'"))
    }

    // --- překážky (čísla podle docs/48 kap. 2) ---

    /** Bod 1: hranice roku přesně o půlnoci v Praze. */
    @Test
    fun rokNeskoncil() = sZakladem { t ->
        t.exportRoku(y)
        t.neprojde(kdy = zacatekRoku(2027) - 1)
        t.projde(kdy = zacatekRoku(2027))
    }

    /** Bod 1: režim. */
    @Test
    fun jenOvereni() = sZakladem { t ->
        t.exportRoku(y)
        t.bezTriggeru("db_info_nemenne") { t.sql("UPDATE db_info SET rezim = 'JEN_OVERENI'") }
        t.neprojde()
        t.bezTriggeru("db_info_nemenne") { t.sql("UPDATE db_info SET rezim = 'PLNY'") }
        t.projde()
    }

    /** Bod 2 a zastarání exportu po `hotovo`: roky jen vzestupně, poslední rok nikdy. */
    @Test
    fun rokyJenVzestupne() = poMigraciV1(
        napln = { t ->
            val b = t.celyRok(y)
            t.potvrdV(t.stornoV(b, -100, 2027, zacatekRoku(2027) + DEN), zacatekRoku(2027) + DEN)
            t.celyRok(2027)
            t.prijatyProdej(2028)
        },
    ) { t ->
        val v2028 = zacatekRoku(2028) + 30 * DEN
        t.exportRoku(y)
        t.exportRoku(2027)
        t.neprojde(rok = 2027, kdy = v2028)
        t.projde(rok = y, kdy = v2028)
        // export roku 2027 zastaral smazáním roku 2026
        t.neprojde(rok = 2027, kdy = v2028)
        t.exportRoku(2027)
        t.projde(rok = 2027, kdy = v2028)
        // poslední rok nemá pozdější
        t.exportRoku(2028)
        t.neprojde(rok = 2028, kdy = zacatekRoku(2029) + DEN)
    }

    /** Bod 3: přijetí tržby pozdějšího roku a hranice `dat_prij`. */
    @Test
    fun fsNeprijalaPozdejsiRok() = poMigraciV1(
        napln = { t ->
            t.celyRok(y)
            t.ukonci(t.pokus(t.prodejV(2027, cas)), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
        },
    ) { t ->
        t.exportRoku(y)
        t.neprojde()
        t.potvrdV(t.prodejV(2027, cas), zacatekRoku(2027) - 1)
        t.neprojde()
        t.potvrdV(t.prodejV(2027, cas), zacatekRoku(2027))
        t.projde()
    }

    /** Bod 3 v PRODUKCI: jen přijetí s ověřeným podpisem. */
    @Test
    fun prijetiBezOverenehoPodpisu() = poMigraciV1(
        EetEnvironment.PRODUKCE,
        napln = { t ->
            t.celyRok(y)
            t.potvrdV(t.prodejV(2027, cas), cas, podpis = null)
        },
    ) { t ->
        t.exportRoku(y)
        t.neprojde()
        t.prijatyProdej(2027)
        t.projde()
    }

    /** Bod 4: nejvyšší pokus patří mazanému roku (doslaná prosincová tržba). */
    @Test
    fun nejvyssiPokusZMazanehoRoku() = poMigraciV1(
        napln = { t ->
            t.celyRok(y)
            val prosincova = t.prodejV(y, zacatekRoku(2027) - 60)
            t.prijatyProdej(2027)
            t.potvrdV(prosincova, cas)
        },
    ) { t ->
        assertEquals(listOf("2027", "2027", "2026"), t.rokyNejvyssich())
        t.exportRoku(y)
        t.neprojde()
        t.prijatyProdej(2027, den = 20)
        t.projde()
    }

    /** Bod 4: nejvyšší id tržby patří mazanému roku (číslo i pokus už ne). */
    @Test
    fun nejvyssiTrzbaZMazanehoRoku() = poMigraciV1(
        napln = { t ->
            t.celyRok(y)
            val porad = t.cisloV(y, zacatekRoku(2027) - 60)
            val letosni = t.prodejV(2027, zacatekRoku(2027) + DEN)
            t.potvrdV(t.trzbaV(porad, zacatekRoku(2027) - 60), cas)
            t.potvrdV(letosni, cas)
        },
    ) { t ->
        assertEquals(listOf("2027", "2026", "2027"), t.rokyNejvyssich())
        t.exportRoku(y)
        t.neprojde()
        t.prijatyProdej(2027)
        t.projde()
    }

    /** Bod 4: nejvyšší `rowid` čísla patří mazanému roku (propadlé číslo po vrácení hodin). */
    @Test
    fun nejvyssiCisloZMazanehoRoku() = sZakladem { t ->
        val p = t.rezervaceV(y, zacatekRoku(2027) - 60)
        t.db.ciselnaRadaQueries.propadnout(zacatekRoku(2027) - 30, DuvodPropadnuti.ZRUSENO, p)
        assertEquals(listOf("2026", "2027", "2027"), t.rokyNejvyssich())
        t.exportRoku(y)
        t.neprojde()
        t.prijatyProdej(2027, den = 20)
        t.projde()
    }

    /** Bod 5: čekající tržba. */
    @Test
    fun cekajiciTrzba() {
        var ceka = 0L
        poMigraciV1(
            napln = { t ->
                t.celyRok(y)
                ceka = t.prodejV(y, zacatekRoku(2027) - 60)
                t.prijatyProdej(2027)
            },
        ) { t ->
            t.exportNavzdory()
            t.neprojde()
            t.potvrdV(ceka, cas)
            t.prijatyProdej(2027, den = 20)
            t.projde()
        }
    }

    /** Bod 5: odmítnutá tržba. */
    @Test
    fun odmitnutaTrzba() {
        var odmitnuta = 0L
        poMigraciV1(
            napln = { t ->
                t.celyRok(y)
                odmitnuta = t.prodejV(y, zacatekRoku(2027) - 60)
                t.odmitni(odmitnuta)
                t.prijatyProdej(2027)
            },
        ) { t ->
            t.exportNavzdory()
            t.neprojde()
            t.znovuZarad(odmitnuta)
            t.potvrdV(odmitnuta, cas)
            t.prijatyProdej(2027, den = 20)
            t.projde()
        }
    }

    /** Bod 5: QR zaplacená před restartem řady a nevyřízená. */
    @Test
    fun nevyrizenaQr() {
        var p = ""
        poMigraciV1(
            napln = { t ->
                t.celyRok(y)
                p = t.nevyrizenaQrV(y, zacatekRoku(2027) - 600)
                t.prijatyProdej(2027)
            },
        ) { t ->
            t.exportNavzdory()
            t.neprojde()
            t.audit(TypUdalosti.QR_PO_RESTARTU, "odmitnuto;puvodni=$p")
            t.projde()
        }
    }

    /** Bod 6: letošní otevřená rezervace QR. */
    @Test
    fun otevrenaRezervace() = sZakladem { t ->
        t.exportRoku(y)
        val r = t.rezervaceV(2027, cas - 60)
        t.neprojde()
        t.db.ciselnaRadaQueries.propadnout(cas, DuvodPropadnuti.ZRUSENO, r)
        t.projde()
    }

    /** Bod 8: QR s číslem mazaného roku zaplacená po půlnoci; o rok později projde. */
    @Test
    fun qrPresSilvestra() {
        for ((posun, letosProjde) in listOf(-1L to true, 0L to false)) {
            poMigraciV1(
                napln = { t ->
                    t.celyRok(y)
                    val zaplaceno = zacatekRoku(2027) + posun
                    t.potvrdV(t.qrProdejV(y, zacatekRoku(2027) - 60, zaplaceno).second, zaplaceno)
                    t.prijatyProdej(2027)
                },
            ) { t ->
                t.exportRoku(y)
                if (!letosProjde) t.neprojde()
                t.projde(kdy = if (letosProjde) cas else zacatekRoku(2028))
            }
        }
    }

    /** Bod 9: storno s číslem mazaného roku k prodeji pozdějšího roku; stejné storno k prodeji téhož roku projde. */
    @Test
    fun stornoKPozdejsimuProdeji() {
        for (pozdejsi in listOf(true, false)) {
            poMigraciV1(
                napln = { t ->
                    val b = t.celyRok(y)
                    val letosni = t.prijatyProdej(2027)
                    val s = t.stornoV(if (pozdejsi) letosni else b, -100, y, zacatekRoku(2027) - 60)
                    t.potvrdV(s, cas)
                    t.prijatyProdej(2027, den = 20)
                },
            ) { t ->
                t.exportRoku(y)
                if (pozdejsi) t.neprojde() else t.projde()
            }
        }
    }

    /** Bod 10: export chybí, není ověřený, má jiný počet čísel nebo tržeb, zastaral obnovou. */
    @Test
    fun export() = sZakladem { t ->
        t.neprojde()
        val id = t.exportRoku(y, overeny = false)
        t.neprojde()
        t.db.exportQueries.overit(cas, id)
        // přibylo číslo roku 2026 (a pak letošní prodej, aby nešlo o bod 4)
        val p = t.rezervaceV(y, zacatekRoku(2027) - 60)
        t.db.ciselnaRadaQueries.propadnout(zacatekRoku(2027) - 30, DuvodPropadnuti.ZRUSENO, p)
        t.prijatyProdej(2027, den = 20)
        t.neprojde()
        // jen počet tržeb nesedí
        t.bezTriggeru("export_dat_vznik") {
            t.sql(
                "INSERT INTO export_dat (rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, " +
                    "vytvoreno) SELECT $y, 1, ${t.maxId("trzba")}, ${t.maxId("udalost")}, " +
                    "(SELECT count(*) FROM trzba WHERE ${vRoce(y)}) - 1, " +
                    "(SELECT count(*) FROM cislo_dokladu WHERE rok = $y), $cas",
            )
        }
        t.db.exportQueries.doplnitOtisk("0b".repeat(32), t.maxId("export_dat"))
        t.db.exportQueries.overit(cas, t.maxId("export_dat"))
        t.neprojde()
        t.exportRoku(y)
        t.audit(TypUdalosti.OBNOVA_ZALOHY, "test", cas)
        t.neprojde()
        t.exportRoku(y)
        t.projde()
    }

    // --- tvar auditů a řádkové stráže ---

    @Test
    fun tvarOpravneni() = sZakladem { t ->
        t.exportRoku(y)
        val max = t.maxId("trzba")
        val spatne = listOf(
            "NULL", "''", "'rok=2026'", "'rok=2026;trzba_max='", "'rok=2026;trzba_max=${max - 1}'",
            "'rok=2026;trzba_max=${max + 1}'", "'rok=2026;trzba_max=0$max'", "'rok=2026;trzba_max=$max;x'",
            "'rok=2026;trzba_max=$max '", "' rok=2026;trzba_max=$max'", "'ROK=2026;trzba_max=$max'",
            "'rok=02026;trzba_max=$max'", "'rok=2025;trzba_max=$max'", "'rok=2027;trzba_max=$max'",
            "'rok=2026;trzba_max=$max' || char(0)", "'rok=2026;trzba_max=$max' || char(0) || 'x'",
            "'hotovo'", "'${t.hotovoText(y)}'",
        )
        for (d in spatne) {
            val sql = "INSERT INTO udalost (cas, typ, detail) VALUES ($cas, 'ROCNI_MAZANI', $d)"
            t.odmitneSql(neplatny, sql, "udalost")
        }
        t.projde()
    }

    @Test
    fun tvarHotovo() = sZakladem { t ->
        t.exportRoku(y)
        val spravne = t.hotovoText(y)
        assertEquals("hotovo;rok=2026;trzeb=6;cisel=8;rady=0:8", spravne)
        val spatne = listOf(
            "hotovo;rok=2026;trzeb=5;cisel=8;rady=0:8", "hotovo;rok=2026;trzeb=6;cisel=7;rady=0:8",
            "hotovo;rok=2027;trzeb=6;cisel=8;rady=0:8", "hotovo;rok=2026;trzeb=6;cisel=8;rady=",
            "hotovo;rok=2026;trzeb=6;cisel=8;rady=0:9", "hotovo;rok=2026;trzeb=6;cisel=8;rady=1:8",
            "hotovo;rok=2026;trzeb=6;cisel=8;rady=0:8,0:8", "hotovo;rok=2026;trzeb=6;cisel=8;rady=0:8,1:3",
            "hotovo;rok=2026;trzeb=6;cisel=8;rady=0:8,", "hotovo;rok=2026;trzeb=6;cisel=8;rady=,0:8",
            "hotovo;rok=2026;trzeb=6;cisel=8", "hotovo;rok=2099",
        )
        for (d in spatne) {
            t.odmitne(neplatny, "udalost", "trzba", "cislo_dokladu") {
                vTransakci(t.d) {
                    val tok = TokMazani(t, y, cas)
                    tok.doHotovo()
                    tok.hotovo(d)
                }
            }
        }
        // dřív, než zmizí čísla; a s cizím záznamem mezi audity
        t.odmitne(neplatny, "udalost") {
            vTransakci(t.d) {
                TokMazani(t, y, cas).opravneni()
                TokMazani(t, y, cas).hotovo(spravne)
            }
        }
        t.odmitne(neplatny, "udalost", "trzba") {
            vTransakci(t.d) {
                TokMazani(t, y, cas).doHotovo()
                t.udalost(TypUdalosti.MIGRACE)
                TokMazani(t, y, cas).hotovo(spravne)
            }
        }
        t.projde()
        t.odmitne(neplatny, "udalost") { TokMazani(t, y, cas).hotovo(spravne) }
    }

    @Test
    fun radkoveStraze() = sZakladem { t ->
        t.exportRoku(y)
        val tok = TokMazani(t, y, cas)
        val vse = arrayOf("trzba", "cislo_dokladu", "rezervace_qr", "ciselna_rada", "udalost")
        fun nicNejde() {
            t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE NOT ${vRoce(y)}", *vse)
            t.odmitneSql("cislo nelze smazat", "DELETE FROM cislo_dokladu WHERE rok = 2027", *vse)
            t.odmitneSql("radu nelze smazat", "DELETE FROM ciselna_rada WHERE rok = 2027", *vse)
        }
        // bez auditu
        nicNejde()
        t.odmitne("trzbu nelze smazat", *vse) { tok.smazTrzby() }
        t.odmitne("rezervaci nelze smazat", *vse) { tok.smazRezervace() }
        t.odmitne("cislo nelze smazat", *vse) { tok.smazCisla() }
        t.odmitne("radu nelze smazat", *vse) { tok.smazRady() }
        // s oprávněním: jiný rok, řada před 'hotovo', číslo s tržbou, prodej bez svého storna
        tok.opravneni()
        nicNejde()
        t.odmitne("radu nelze smazat", *vse) { tok.smazRady() }
        t.odmitne("FOREIGN KEY constraint failed", *vse) { tok.smazCisla() }
        t.odmitneSql(
            "FOREIGN KEY constraint failed",
            "DELETE FROM trzba WHERE id = (SELECT min(puvodni_trzba_id) FROM trzba)",
            *vse,
        )
        // storno z pozdějšího roku bez převodu N11 drží prodej
        t.odmitne("FOREIGN KEY constraint failed", *vse) { tok.smazTrzby() }
        // staré oprávnění (není poslední záznam) nestačí
        t.udalost(TypUdalosti.MIGRACE)
        t.odmitne("trzbu nelze smazat", *vse) { tok.smazTrzby() }
        t.projde()
        // po dokončení
        nicNejde()
    }

    private companion object {
        val VSECHNY = listOf(
            "ciselna_rada", "cislo_dokladu", "rezervace_qr", "rezervace_polozka", "trzba", "polozka", "pokus_odeslani",
            "varovani", "certifikat", "db_info", "vydana_uctenka", "uzaverka", "export_dat", "predvolba", "pokladna",
            "prodejce", "udalost", "nastaveni",
        )
    }
}
