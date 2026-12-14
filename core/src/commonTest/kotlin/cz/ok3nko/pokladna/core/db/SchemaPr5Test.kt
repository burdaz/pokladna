package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Schéma PR 5 (docs/25 kap. 2.5, test `SchemaPr5Test` a DB část `ZJenPresVolbuTest`, `QrRezervaceTest`):
 * 9 triggerů (fail-closed bez db_info), 2 indexy (plán dotazů), monotónní `rowid` čísel.
 */
class SchemaPr5Test {

    private val plny = "jen v rezimu PLNY"
    private val zRady = "cislo neni posledni v rade"
    private val poJedne = "rada roste po jedne"
    private val shoda = "trzba neodpovida cislu dokladu"
    private val auditZ = "zmena cisla zarizeni bez auditu"
    private val auditZIns = "nastaveni cisla zarizeni bez auditu"
    private val auditInst = "zmena instalace bez auditu"
    private val radaSql = "INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES ($ROK, 0, 0)"

    // --- rada_jen_plny, cislo_jen_plny ---

    @Test
    fun radaACisloJenVRezimuPlny() = sDb(rezim = RezimDb.JEN_OVERENI) { t ->
        t.odmitne("rada $plny", "ciselna_rada") { t.rada() }
        t.odmitneSql("rada $plny", radaSql, "ciselna_rada")
        // číslo: cislo_z_rady (řada neexistuje) by zakrylo cislo_jen_plny
        t.sql("DROP TRIGGER cislo_z_rady")
        t.odmitneSql("cislo $plny", t.insert("cislo_dokladu", t.cisloRadek(poradi = 1)), "cislo_dokladu")
    }

    @Test
    fun jenPlnyFailClosedBezDbInfo() = sDbBezDbInfo { t ->
        t.sql("DROP TRIGGER rada_z_prostredi")
        t.odmitneSql("rada $plny", radaSql, "ciselna_rada")
        t.sql("DROP TRIGGER cislo_z_rady")
        t.odmitneSql("cislo $plny", t.insert("cislo_dokladu", t.cisloRadekBezRady()), "cislo_dokladu")
    }

    // --- cislo_z_rady, rada_po_jedne ---

    @Test
    fun cisloJenPosledniVRade() = sDb { t ->
        t.rada()
        t.odmitneSql(zRady, t.insert("cislo_dokladu", t.cisloRadek(poradi = 1)), "cislo_dokladu", "ciselna_rada")
        t.sql("UPDATE ciselna_rada SET posledni = posledni + 1")
        t.vloz("cislo_dokladu", t.cisloRadek(poradi = 1))
        // další číslo bez zvýšení řady, číslo „dopředu“ i „zpět“
        t.odmitneSql(zRady, t.insert("cislo_dokladu", t.cisloRadek(poradi = 2)), "cislo_dokladu")
        t.sql("UPDATE ciselna_rada SET posledni = posledni + 1")
        t.odmitneSql(zRady, t.insert("cislo_dokladu", t.cisloRadek(poradi = 3)), "cislo_dokladu")
        // řada jiného roku neexistuje → posledni IS NULL → odmítnuto
        t.odmitneSql(zRady, t.insert("cislo_dokladu", t.cisloRadek(rok = STARSI, poradi = 1)), "cislo_dokladu")
        t.vloz("cislo_dokladu", t.cisloRadek(poradi = 2))
        val stav = "SELECT (SELECT count(*) FROM cislo_dokladu), posledni FROM ciselna_rada"
        assertEquals(listOf("2|2"), t.d.radky(stav, 2))
    }

    @Test
    fun radaRosteJenPoJedne() = sDb { t ->
        t.rada()
        t.odmitneSql(poJedne, "UPDATE ciselna_rada SET posledni = posledni + 2", "ciselna_rada")
        t.odmitneSql(poJedne, "UPDATE ciselna_rada SET posledni = posledni", "ciselna_rada")
        // bezpecak 4: další zvýšení jen s číslem k předchozímu posledni (dvě zvýšení bez čísla = mezera bez PROPADLO)
        t.db.ciselnaRadaQueries.zvysitRadu(ROK.toLong(), 0)
        t.odmitne(poJedne, "ciselna_rada") { t.db.ciselnaRadaQueries.zvysitRadu(ROK.toLong(), 0) }
        t.vloz("cislo_dokladu", t.cisloRadek(poradi = 1))
        t.db.ciselnaRadaQueries.zvysitRadu(ROK.toLong(), 0)
        assertEquals(2L, t.db.ciselnaRadaQueries.posledniVRade(ROK.toLong(), 0).executeAsOne())
    }

    /** Bezpecak 4: řada vzniká s posledni = 0 (jinak by count = posledni neplatilo). */
    @Test
    fun radaVznikaOdNuly() = sDb { t ->
        val sql = "INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES ($ROK, 0, 5)"
        t.odmitneSql("rada vznika s posledni 0", sql, "ciselna_rada")
        t.rada()
        assertEquals(0L, t.db.ciselnaRadaQueries.posledniVRade(ROK.toLong(), 0).executeAsOne())
    }

    // --- rezervace_polozka_kontrola ---

    @Test
    fun polozkaRezervaceKontrola() = sDb { t ->
        val porad = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        t.db.ciselnaRadaQueries.vlozitRezervaci(porad, 1000, 1000)
        fun polozka(poradi: Int, nazev: String, mnozstvi: Long) = "INSERT INTO rezervace_polozka " +
            "(porad_cis, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) " +
            "VALUES ('$porad', $poradi, ${lit(nazev)}, $mnozstvi, 1000, 1000)"
        val msg = "polozka rezervace je neplatna"
        t.odmitneSql(msg, polozka(1, "", 1000), "rezervace_polozka")
        t.odmitneSql(msg, polozka(1, "x".repeat(101), 1000), "rezervace_polozka")
        t.odmitneSql(msg, polozka(1, "Káva", 0), "rezervace_polozka")
        t.sql(polozka(1, "x".repeat(100), 1000))
        t.sql(polozka(2, "Káva", -1000))
        assertEquals(2L, t.pocet("rezervace_polozka"))
    }

    // --- trzba_shoda_cisla (P8 A) ---

    @Test
    fun trzbaHotoveShodaCasu() = sDb { t ->
        val porad = t.cislo()
        t.odmitneSql(shoda, t.insert("trzba", t.trzbaRadek(porad) + ("dat_trzby" to "${t.cas + 1}")), "trzba")
        t.vloz("trzba", t.trzbaRadek(porad))
        assertEquals(1L, t.pocet("trzba"))
    }

    /** Kontrolor N4 (a): jiné číslo se stejným časem nestačí – shoda se hledá jen u čísla tržby. */
    @Test
    fun trzbaJineCisloSeStejnymCasem() = sDb { t ->
        t.cislo() // číslo s pridelen = cas
        val porad = t.cislo()
        t.sql("DROP TRIGGER cislo_identita_nemenna")
        t.sql("UPDATE cislo_dokladu SET pridelen = ${t.cas - 100} WHERE porad_cis = '$porad'")
        t.odmitneSql(shoda, t.insert("trzba", t.trzbaRadek(porad)), "trzba")
    }

    @Test
    fun trzbaQrShodaCasuACastek() = sDb { t ->
        val uzavren = t.cas + 60
        val porad = t.rezervace(castkaQr = 6_000, celkem = 10_000)
        t.db.ciselnaRadaQueries.pouzitRezervaci(uzavren, porad)
        fun radek(dat: Long = uzavren, celk: Long = 10_000, hot: Long = 4_000, qr: Long = 6_000) =
            t.trzbaRadek(porad, celk) + mapOf(
                "dat_trzby" to "$dat",
                "castka_hotove" to "$hot",
                "castka_qr" to "$qr",
                "data_xml" to lit(dataXml(porad, celk)),
            )
        t.odmitneSql(shoda, t.insert("trzba", radek(dat = t.cas)), "trzba") // pridelen místo uzavren
        t.odmitneSql(shoda, t.insert("trzba", radek(celk = 9_000, hot = 3_000)), "trzba")
        t.odmitneSql(shoda, t.insert("trzba", radek(hot = 5_000, qr = 5_000)), "trzba")
        t.vloz("trzba", radek())
        assertEquals(1L, t.pocet("trzba"))
    }

    /** P8 A: druhou tržbu k témuž číslu (náprava R17 (a)) trigger nespouští; dnes ji odmítne trzba_porad_cis. */
    @Test
    fun trzbaShodaJenProPrvniTrzbu() = sDb { t ->
        val porad = t.cislo()
        t.trzba(porad = porad)
        t.odmitne("UNIQUE constraint failed", "trzba") {
            t.vloz("trzba", t.trzbaRadek(porad) + ("dat_trzby" to "${t.cas + 3600}"))
        }
        t.sql("DROP INDEX trzba_porad_cis")
        t.vloz("trzba", t.trzbaRadek(porad) + ("dat_trzby" to "${t.cas + 3600}"))
        assertEquals(2L, t.pocet("trzba", "porad_cis = '$porad'"))
    }

    // --- pokladna_z_audit, pokladna_z_audit_insert ---

    @Test
    fun prvniNastaveniZJenSAuditem() = sDb(EetEnvironment.PRODUKCE) { t ->
        val q = t.db.konfiguraceQueries
        fun zaloz(z: Long = 3, kdy: Long = t.cas) = q.zalozitPokladnu(EIC, 1, ID_POKL, z, 2000, kdy)
        t.odmitne(auditZIns, "pokladna") { zaloz() }
        t.auditZ("prvni;z=->3", kdy = t.cas - 1) // jiný čas
        t.odmitne(auditZIns, "pokladna") { zaloz() }
        t.auditZ("prvni;z=->4") // jiné Z
        t.odmitne(auditZIns, "pokladna") { zaloz() }
        t.auditZ("prvni;z=->3", typ = TypUdalosti.KLON_INSTALACE) // typ, který první nastavení nepovoluje
        t.odmitne(auditZIns, "pokladna") { zaloz() }
        t.auditZ("prvni;z=->3")
        t.udalost(TypUdalosti.MIGRACE) // audit už není poslední
        t.odmitne(auditZIns, "pokladna") { zaloz() }
        t.auditZ("situace=0123456789abcdef;duvod=NOVA_DB;volba=NOVE_Z;z=->3", typ = TypUdalosti.ROZHODNUTI_ZARIZENI)
        zaloz()
        assertEquals(3L, t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna"))
    }

    @Test
    fun prvniNastaveniVPlaygrounduSAuditem() = sDb { t ->
        t.odmitne(auditZIns, "pokladna") { t.db.konfiguraceQueries.zalozitPokladnu(EIC, 1, ID_POKL, 0, 2000, t.cas) }
        t.auditZ("prvni;z=->0")
        t.db.konfiguraceQueries.zalozitPokladnu(EIC, 1, ID_POKL, 0, 2000, t.cas)
        assertEquals(1L, t.pocet("pokladna"))
    }

    @Test
    fun zmenaZJenSAuditem() = sDb(EetEnvironment.PRODUKCE) { t ->
        t.pokladna(z = 3)
        val q = t.db.konfiguraceQueries
        val kdy = t.cas + 100
        t.odmitne(auditZ, "pokladna") { q.zmenitZarizeni(5, ID_POKL, kdy) }
        t.odmitneSql(auditZ, "UPDATE pokladna SET cislo_zarizeni = 5", "pokladna")
        t.auditZ("zmena;z=3->6", kdy = kdy) // jiné cílové Z
        t.odmitne(auditZ, "pokladna") { q.zmenitZarizeni(5, ID_POKL, kdy) }
        t.auditZ("zmena;z=3->5", kdy = kdy + 1) // jiný čas
        t.odmitne(auditZ, "pokladna") { q.zmenitZarizeni(5, ID_POKL, kdy) }
        t.auditZ("zmena;z=3->5", typ = TypUdalosti.MIGRACE, kdy = kdy) // typ mimo audit volby
        t.odmitne(auditZ, "pokladna") { q.zmenitZarizeni(5, ID_POKL, kdy) }
        for (typ in listOf(TypUdalosti.ROZHODNUTI_ZARIZENI, TypUdalosti.KLON_INSTALACE, TypUdalosti.RESTART_RADY)) {
            val z = t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna")!!
            t.auditZ("situace=0123456789abcdef;duvod=X;volba=NOVE_Z;z=$z->${z + 1}", typ = typ, kdy = kdy)
            q.zmenitZarizeni(z + 1, ID_POKL, kdy)
        }
        t.auditZ("zmena;z=6->7", kdy = kdy)
        q.zmenitZarizeni(7, ID_POKL, kdy)
        assertEquals(7L, t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna"))
        // stejné Z a úprava bez Z audit nepotřebují
        q.zmenitZarizeni(7, "pokl-2", kdy + 5)
        q.upravitPokladnu(EIC, 2, "pokl-3", 3000, kdy + 6)
        assertEquals(listOf("7|pokl-3|2"), t.d.radky("SELECT cislo_zarizeni, id_pokl, id_jednotky FROM pokladna", 3))
    }

    /** Oponent N2: bez db_info vyhraje deterministicky fail-closed hláška Z ↔ prostředí. */
    @Test
    fun bezDbInfoDeterministickaHlaska() = sDb(EetEnvironment.PRODUKCE) { t ->
        t.pokladna(z = 3)
        t.sql("DROP TRIGGER db_info_nemazat")
        t.sql("DELETE FROM db_info")
        val z = "cislo zarizeni neodpovida prostredi"
        repeat(3) { t.odmitneSql(z, "UPDATE pokladna SET cislo_zarizeni = 5", "pokladna") }
        t.sql("DELETE FROM pokladna")
        repeat(3) { t.odmitneSql(z, t.insert("pokladna", t.pokladnaRadek(3)), "pokladna") }
    }

    // --- db_info_instalace_audit ---

    @Test
    fun novaInstalaceJenPoAudituKlonu() = sDb(EetEnvironment.PRODUKCE) { t ->
        t.pokladna(z = 3)
        val q = t.db.dbInfoQueries
        val kdy = t.cas + 100
        t.odmitne(auditInst, "db_info") { q.novaInstalace("nova-1") }
        // klon zjištěn (ne vyřešení) nestačí
        t.auditZ("zjisteno;situace=0123456789abcdef", typ = TypUdalosti.KLON_INSTALACE, kdy = t.cas)
        t.odmitne(auditInst, "db_info") { q.novaInstalace("nova-1") }
        // vyřešení klonu: audit → změna Z (zmeneno = čas auditu) → nová instalace
        t.auditZ("situace=0123456789abcdef;duvod=JINA_INSTALACE;volba=NOVE_Z;z=3->4", TypUdalosti.KLON_INSTALACE, kdy)
        t.db.konfiguraceQueries.zmenitZarizeni(4, "pokl-2", kdy)
        q.novaInstalace("nova-1")
        assertEquals("nova-1", t.d.dbInfo().instalace)
        // bezpecak N-2.1: starý audit vyřešení pozdější změnu nepovolí
        t.udalost(TypUdalosti.MIGRACE)
        t.odmitne(auditInst, "db_info") { q.novaInstalace("nova-2") }
        t.auditZ("situace=0123456789abcdef;duvod=JINA_INSTALACE;volba=NOVE_Z;z=4->5", TypUdalosti.KLON_INSTALACE, kdy)
        t.db.konfiguraceQueries.upravitPokladnu(EIC, 1, ID_POKL, 2000, kdy + 1) // zmeneno ≠ čas auditu
        t.odmitne(auditInst, "db_info") { q.novaInstalace("nova-2") }
        // OBNOVA_ZALOHY (fáze 4)
        t.udalost(TypUdalosti.OBNOVA_ZALOHY)
        q.novaInstalace("nova-3")
        assertEquals("nova-3", t.d.dbInfo().instalace)
    }

    /**
     * Rozhodnutí autora 14. 12. 2026 (docs/25 kap. 0.9, Q2 A): audit povolí právě jednu změnu instalace – trigger
     * `db_info_instalace_spotreba` po ní zapíše značku spotřebování s časem auditu; druhá změna hned poté (bez
     * nového auditu) neprojde. Stejná instalace (bez změny) značku nepíše.
     */
    @Test
    fun auditPovoliJenJednuZmenuInstalace() = sDb(EetEnvironment.PRODUKCE) { t ->
        t.pokladna(z = 3)
        val q = t.db.dbInfoQueries
        val kdy = t.cas + 100
        t.auditZ("situace=0123456789abcdef;duvod=JINA_INSTALACE;volba=NOVE_Z;z=3->4", TypUdalosti.KLON_INSTALACE, kdy)
        t.db.konfiguraceQueries.zmenitZarizeni(4, "pokl-2", kdy)
        q.novaInstalace("nova-1")
        assertEquals(
            listOf("$kdy|KLON_INSTALACE|spotrebovano;instalace"),
            t.d.radky("SELECT cas, typ, detail FROM udalost ORDER BY id DESC LIMIT 1", 3),
        )
        t.odmitne(auditInst, "db_info", "udalost") { q.novaInstalace("nova-2") }
        val pocet = t.pocet("udalost")
        q.novaInstalace("nova-1") // beze změny: trigger auditu ani značka se nespustí
        assertEquals(pocet, t.pocet("udalost"))
        // OBNOVA_ZALOHY povolí také jen jednu změnu (značka není OBNOVA_ZALOHY)
        t.udalost(TypUdalosti.OBNOVA_ZALOHY)
        q.novaInstalace("nova-3")
        t.odmitne(auditInst, "db_info", "udalost") { q.novaInstalace("nova-4") }
        assertEquals("nova-3", t.d.dbInfo().instalace)
    }

    // --- indexy ---

    @Test
    fun planDotazuPouzivaNoveIndexy() = sDb { t ->
        fun plan(sql: String) = t.d.radky("EXPLAIN QUERY PLAN $sql", 4).joinToString(" ")
        assertTrue(
            plan("SELECT pridelen FROM cislo_dokladu WHERE rowid > 5 ORDER BY pridelen DESC LIMIT 1")
                .contains("cislo_pridelen"),
        )
        assertTrue(plan("SELECT max(pridelen) FROM cislo_dokladu WHERE pridelen <= 5").contains("cislo_pridelen"))
        assertTrue(
            plan(
                "SELECT dat_prij FROM pokus_odeslani WHERE stav = 'PRIJATO' AND abs(dat_prij - dat_odesl) <= 600 " +
                    "ORDER BY dat_prij DESC LIMIT 1",
            ).contains("pokus_prijato"),
        )
        val trzbyPo = "SELECT dat_trzby FROM trzba WHERE id > 5 ORDER BY dat_trzby DESC LIMIT 1"
        assertTrue(plan(trzbyPo).contains("trzba_cas"))
    }

    /** `rowid` čísel roste monotónně (snímek idC při potvrzení času, docs/25 kap. 4.5). */
    @Test
    fun rowidCislaMonotonni() = sDb { t ->
        val porady = (1..20).map {
            t.cislo(if (it % 3 == 0) UcelCisla.STORNO else UcelCisla.HOTOVE, rok = if (it > 10) STARSI else ROK)
        }
        val rowid = porady.map { t.d.dotazLong("SELECT rowid FROM cislo_dokladu WHERE porad_cis = '$it'")!! }
        assertEquals(rowid.sorted(), rowid)
        assertEquals(rowid.size, rowid.toSet().size)
        assertEquals(listOf("${rowid.last()}"), t.d.radky("SELECT max(rowid) FROM cislo_dokladu", 1))
    }
}

/** Číslo bez řady (jen pro fail-closed testy bez db_info). */
private fun TestDb.cisloRadekBezRady() = mapOf(
    "porad_cis" to lit(poradCis(ROK, 0, 1)),
    "rok" to "$ROK",
    "zarizeni" to "0",
    "poradi" to "1",
    "ucel" to "'HOTOVE'",
    "stav" to "'POUZITO'",
    "pridelen" to "$cas",
    "uzavren" to "$cas",
)
