package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

/**
 * REPLACE (konfliktní klauzule) nesmí přepsat evidenci (návrh PR 2 kap. 10, O11, V1; D1, D2):
 * přísně, bez výjimek, pro každou tabulku evidence a každý klíč (PK, UNIQUE i částečné indexy),
 * u řádků aktuálního i staršího roku. REPLACE maže kolidující řádek → spustí stráž mazání
 * (`recursive_triggers`). Kontroluje se, že **žádná** tabulka evidence se nezměnila.
 */
class ZadneReplaceTest {

    private val evidence = arrayOf(
        "db_info", "ciselna_rada", "cislo_dokladu", "rezervace_qr", "rezervace_polozka", "trzba", "polozka",
        "pokus_odeslani", "varovani", "certifikat", "udalost", "vydana_uctenka", "uzaverka", "export_dat",
    )

    private class Data(
        val certA: Long,
        val certB: Long,
        val ts: Long,
        val tr: Long,
        val t3: Long,
        val pokusTsPrijato: Long,
        val pokusTrPreruseno: Long,
        val pokusTrBezi: Long,
        val polozkaTr: Long,
        val rezervace: String,
        val udalost: Long,
    )

    /** Evidence ve všech stavech: starší rok (potvrzená), aktuální rok (čekající s běžícím pokusem), rezervace. */
    private fun naplnit(t: TestDb): Data {
        val certA = t.certifikat(aktivni = true)
        val certB = t.certifikat(aktivni = false)
        val ts = t.trzba(porad = t.cislo(rok = STARSI))
        t.polozka(ts, 1)
        t.potvrd(ts)
        val pokusTsPrijato = t.maxId("pokus_odeslani")
        t.varovani(pokusTsPrijato, 1)
        val tr = t.trzba()
        val polozkaTr = t.polozka(tr, 1)
        t.polozka(tr, 2)
        val p1 = t.pokus(tr)
        t.prerus(p1)
        val p2 = t.pokus(tr)
        val t3 = t.trzba()
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO)
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO, STARSI)
        val rez = t.rezervace(polozek = 2)
        val u = t.udalost()
        // fáze 4 (docs/35 kap. 3): vydání obou tržeb, dvě navazující uzávěrky, úplný export roku STARSI s otiskem
        t.db.vydanaUctenkaQueries.vlozit(ts, 1, KanalUctenky.DISPLEJ, t.cas, null)
        t.db.vydanaUctenkaQueries.vlozit(ts, 2, KanalUctenky.PDF, t.cas, null)
        t.db.vydanaUctenkaQueries.vlozit(tr, 1, KanalUctenky.TISK, t.cas, null)
        t.vloz("uzaverka", uzaverkaRadek(t, 0, 0))
        t.vloz("uzaverka", uzaverkaRadek(t, 0, ts))
        t.vloz("export_dat", exportRadek(t))
        t.sql("UPDATE export_dat SET otisk_sha256 = '${"0a".repeat(32)}'")
        return Data(certA, certB, ts, tr, t3, pokusTsPrijato, p1, p2, polozkaTr, rez, u)
    }

    /** Prázdná uzávěrka (po, do] (CHECKy fronty i času splněné nulami). */
    private fun uzaverkaRadek(t: TestDb, po: Long, doId: Long) = mapOf(
        "vytvoreno" to "${t.cas}", "trzba_po" to "$po", "trzba_do" to "$doId", "pocet_prodeju" to "0",
        "pocet_storen" to "0", "prodej_hotove" to "0", "prodej_qr" to "0", "storno_hotove" to "0",
        "storno_prevod" to "0", "vratky_bez_vazby" to "0", "pocet_propadlych" to "0", "eet_potvrzeno" to "0",
        "eet_ceka" to "0", "eet_odmitnuto" to "0", "fronta_ceka" to "0", "fronta_odmitnuto" to "0",
        "fronta_po24h" to "0", "fronta_po48h" to "0", "verze" to "1",
    )

    /** Úplný export roku STARSI podle stavu DB (počty, maxima). */
    private fun exportRadek(t: TestDb) = mapOf(
        "rok" to "$STARSI",
        "verze_formatu" to "1",
        "trzba_max" to "${t.d.dotazLong("SELECT max(id) FROM trzba")}",
        "udalost_max" to "${t.d.dotazLong("SELECT max(id) FROM udalost")}",
        "pocet_trzeb" to "${t.d.dotazLong(
            "SELECT count(*) FROM trzba t JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis WHERE c.rok = $STARSI",
        )}",
        "pocet_cisel" to "${t.d.dotazLong("SELECT count(*) FROM cislo_dokladu WHERE rok = $STARSI")}",
        "vytvoreno" to "${t.cas}",
    )

    private fun TestDb.odmitnuto(sql: String, vararg zpravy: String) = odmitneNekterou(zpravy.toList(), sql, *evidence)

    private fun TestDb.porad(trzbaId: Long) = d.dotazString("SELECT porad_cis FROM trzba WHERE id = $trzbaId")!!

    private fun TestDb.rowid(tabulka: String, kde: String) = d.dotazLong("SELECT rowid FROM $tabulka WHERE $kde")!!

    @Test
    fun ciselnaRada() = sDb { t ->
        naplnit(t)
        val msg = "radu nelze smazat"
        for (rok in listOf(ROK, STARSI)) {
            t.odmitnuto("INSERT OR REPLACE INTO ciselna_rada (rok, zarizeni, posledni) VALUES ($rok, 0, 0)", msg)
            t.odmitnuto("REPLACE INTO ciselna_rada (rok, zarizeni, posledni) VALUES ($rok, 0, 0)", msg)
            val jiny = if (rok == ROK) STARSI else ROK
            t.odmitnuto(
                "UPDATE OR REPLACE ciselna_rada SET rok = $rok WHERE rok = $jiny",
                "identita rady je nemenna",
                msg,
            )
            t.odmitnuto(
                "UPDATE OR REPLACE ciselna_rada SET rowid = ${t.rowid("ciselna_rada", "rok = $rok")} WHERE rok = $jiny",
                msg,
            )
        }
    }

    @Test
    fun cisloDokladu() = sDb { t ->
        naplnit(t)
        val msg = "cislo nelze smazat"
        for (rok in listOf(ROK, STARSI)) {
            val kde = "rok = $rok AND stav = 'POUZITO' AND ucel = 'HOTOVE'"
            val porad = t.d.dotazString("SELECT porad_cis FROM cislo_dokladu WHERE $kde LIMIT 1")!!
            val sloupce = "porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren, duvod_propadnuti"
            t.odmitnuto(
                "INSERT OR REPLACE INTO cislo_dokladu ($sloupce) SELECT $sloupce FROM cislo_dokladu WHERE porad_cis = '$porad'",
                msg,
                "cislo neni posledni v rade", // cislo_z_rady (docs/25 kap. 2.5); pořadí triggerů nezaručeno
            )
            t.odmitnuto(
                "UPDATE OR REPLACE cislo_dokladu SET porad_cis = '$porad' WHERE rok = $rok AND stav = 'PROPADLO'",
                "identita cisla je nemenna",
                msg,
            )
            t.odmitnuto(
                "UPDATE OR REPLACE cislo_dokladu SET rowid = ${t.rowid("cislo_dokladu", "porad_cis = '$porad'")} " +
                    "WHERE rok = $rok AND stav = 'PROPADLO'",
                msg,
            )
            t.odmitnuto(
                "UPDATE OR REPLACE cislo_dokladu SET stav = 'REZERVOVANO', uzavren = NULL, duvod_propadnuti = NULL " +
                    "WHERE rok = $rok AND stav = 'PROPADLO'",
                "cislo dokladu je uzavrene",
                msg,
            )
        }
        // částečný index cislo_jedna_rezervace: druhá rezervace přes REPLACE
        val n = t.dalsiPoradi()
        t.odmitnuto(
            t.insert("cislo_dokladu", t.cisloRadek(poradi = n, ucel = "QR", stav = "REZERVOVANO"), "INSERT OR REPLACE"),
            msg,
        )
    }

    @Test
    fun rezervace() = sDb { t ->
        val x = naplnit(t)
        t.odmitnuto(
            "INSERT OR REPLACE INTO rezervace_qr (porad_cis, castka_qr, celkem) VALUES ('${x.rezervace}', 1, 1)",
            "rezervaci nelze smazat",
        )
        t.odmitnuto("UPDATE OR REPLACE rezervace_qr SET rowid = 99", "rezervace je nemenna")
        t.odmitnuto(
            "INSERT OR REPLACE INTO rezervace_polozka (porad_cis, poradi, nazev, mnozstvi_tisicin, " +
                "cena_jednotkova, cena_celkem) VALUES ('${x.rezervace}', 1, 'X', 1, 1, 1)",
            "polozky aktivni rezervace nelze smazat",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE rezervace_polozka SET poradi = 2 WHERE poradi = 1",
            "polozky rezervace jsou nemenne",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE rezervace_polozka SET rowid = ${t.rowid("rezervace_polozka", "poradi = 2")} " +
                "WHERE poradi = 1",
            "polozky rezervace jsou nemenne",
        )
    }

    @Test
    fun trzba() = sDb { t ->
        val x = naplnit(t)
        val msg = "trzbu nelze smazat"
        for (id in listOf(x.ts, x.tr)) {
            t.odmitnuto(t.insert("trzba", mapOf("id" to "$id") + t.trzbaRadek(), "INSERT OR REPLACE"), msg)
            // UNIQUE porad_cis: číslo tržby je POUZITO a HOTOVE, trzba_vznik projde
            t.odmitnuto(t.insert("trzba", t.trzbaRadek(t.porad(id)), "INSERT OR REPLACE"), msg)
            val jina = if (id == x.ts) x.tr else x.ts
            t.odmitnuto(
                "UPDATE OR REPLACE trzba SET porad_cis = '${t.porad(id)}' WHERE id = $jina",
                "data trzby jsou nemenna",
            )
            t.odmitnuto("UPDATE OR REPLACE trzba SET rowid = $id WHERE id = $jina", "id trzby je nemenne")
            t.odmitnuto("UPDATE OR REPLACE trzba SET id = $id WHERE id = $jina", "id trzby je nemenne")
        }
    }

    @Test
    fun polozka() = sDb { t ->
        val x = naplnit(t)
        val msg = "polozku nelze smazat"
        val sloupce = "trzba_id, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem"
        for (tr in listOf(x.ts, x.tr)) {
            t.odmitnuto("INSERT OR REPLACE INTO polozka ($sloupce) VALUES ($tr, 1, 'X', 1, 1, 1)", msg)
            val id = t.d.dotazLong("SELECT id FROM polozka WHERE trzba_id = $tr AND poradi = 1")!!
            t.odmitnuto("INSERT OR REPLACE INTO polozka (id, $sloupce) VALUES ($id, ${x.t3}, 1, 'X', 1, 1, 1)", msg)
        }
        t.odmitnuto(
            "UPDATE OR REPLACE polozka SET poradi = 1 WHERE trzba_id = ${x.tr} AND poradi = 2",
            "polozky jsou nemenne",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE polozka SET rowid = ${x.polozkaTr} WHERE trzba_id = ${x.tr} AND poradi = 2",
            "id polozky je nemenne",
        )
    }

    @Test
    fun pokus() = sDb { t ->
        val x = naplnit(t)
        val msg = "pokus nelze smazat"
        val pr = "pokus_odeslani"
        // pokus_jeden_bezici: druhý PROBIHA k tr (prvni = 0 odpovídá historii)
        t.odmitnuto(t.insert(pr, t.pokusRadek(x.tr), "INSERT OR REPLACE"), msg)
        // UNIQUE uuid_zpravy (aktuální i starší rok), PK id
        for (p in listOf(x.pokusTrPreruseno, x.pokusTsPrijato)) {
            t.odmitnuto(t.insert(pr, t.pokusRadek(x.t3) + ("uuid_zpravy" to lit(t.uuid(p))), "INSERT OR REPLACE"), msg)
            t.odmitnuto(t.insert(pr, mapOf("id" to "$p") + t.pokusRadek(x.t3), "INSERT OR REPLACE"), msg)
        }
        // pokus_jeden_prvni: prvni = 1 při existujícím odeslaném prvním pokusu zastaví už pokus_vznik
        t.odmitnuto(
            t.insert(pr, t.pokusRadek(x.tr, prvni = true), "INSERT OR REPLACE"),
            "prvni_zaslani neodpovida historii pokusu",
        )
        t.odmitnuto(
            t.insert(pr, t.pokusRadek(x.ts), "INSERT OR REPLACE"),
            "pokus vznika jen jako PROBIHA k cekajici trzbe",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE pokus_odeslani SET prvni_zaslani = 1 WHERE id = ${x.pokusTrBezi}",
            "hlavicka pokusu je nemenna",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE pokus_odeslani SET rowid = ${x.pokusTrPreruseno} WHERE id = ${x.pokusTrBezi}",
            "id pokusu je nemenne",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE pokus_odeslani SET rowid = ${x.pokusTsPrijato} WHERE id = ${x.pokusTrPreruseno}",
            "id pokusu je nemenne",
            "ukonceny pokus je nemenny",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE pokus_odeslani SET stav = 'PROBIHA', ukonceno = NULL WHERE id = ${x.pokusTrPreruseno}",
            "ukonceny pokus je nemenny",
        )
        // varování
        t.odmitnuto(
            "INSERT OR REPLACE INTO varovani (pokus_id, poradi, kod, text) VALUES (${x.pokusTsPrijato}, 1, 2, 'X')",
            "varovani nelze smazat",
        )
        t.varovani(x.pokusTsPrijato, 2)
        t.odmitnuto("UPDATE OR REPLACE varovani SET poradi = 1 WHERE poradi = 2", "varovani je nemenne")
        t.odmitnuto("UPDATE OR REPLACE varovani SET rowid = 1 WHERE poradi = 2", "varovani je nemenne")
        // pokus s LOKALNI_CHYBA nic nemění (kontrola, že fixture odpovídá D6)
        t.lokalniChyba(x.pokusTrBezi, DuvodPokusu.PODPIS)
        t.ukonci(t.pokus(x.tr), StavPokusu.NEDORUCENO, DuvodPokusu.SIT)
    }

    @Test
    fun certifikat() = sDb { t ->
        val x = naplnit(t)
        val msg = "certifikat nelze smazat"
        // částečný index certifikat_jeden_aktivni (V1); s auditem aktivace B, aby certifikat_aktivace_audit
        // pustil UPDATE až ke konfliktu na indexu
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.CERTIFIKAT_AKTIVACE, t.auditAktivace(x.certB))
        t.odmitnuto("UPDATE OR REPLACE certifikat SET aktivni = 1 WHERE id = ${x.certB}", msg)
        // aktivní nevzniká vůbec (certifikat_vznik_neaktivni), pořadí triggerů není dané
        t.odmitnuto(
            t.insert("certifikat", t.certifikatRadek(aktivni = true), "INSERT OR REPLACE"),
            msg,
            "certifikat vznika jen neaktivni",
        )
        val aliasA = t.d.dotazString("SELECT alias FROM certifikat WHERE id = ${x.certA}")!!
        val otiskA = t.d.dotazString("SELECT otisk_sha256 FROM certifikat WHERE id = ${x.certA}")!!
        // konflikt jen na aliasu: jiný otisk se stejným otiskem16 (projde certifikat_alias_presny)
        t.odmitnuto(
            t.insert(
                "certifikat",
                t.certifikatRadek(aliasA) + ("otisk_sha256" to lit(otiskA.take(16) + "f".repeat(48))),
                "INSERT OR REPLACE",
            ),
            msg,
        )
        // konflikt jen na otisku: s jiným aliasem ho odmítne už certifikat_alias_presny (docs/35 kap. 3.7)
        t.odmitnuto(
            t.insert("certifikat", t.certifikatRadek() + ("otisk_sha256" to lit(otiskA)), "INSERT OR REPLACE"),
            msg,
            "alias certifikatu neodpovida otisku",
        )
        t.odmitnuto(t.insert("certifikat", mapOf("id" to "${x.certA}") + t.certifikatRadek(), "INSERT OR REPLACE"), msg)
        t.odmitnuto(
            "UPDATE OR REPLACE certifikat SET rowid = ${x.certA} WHERE id = ${x.certB}",
            "id certifikatu je nemenne",
        )
        t.odmitnuto("UPDATE OR REPLACE certifikat SET alias = '$aliasA' WHERE id = ${x.certB}", "certifikat je nemenny")
    }

    @Test
    fun udalostADbInfo() = sDb { t ->
        val x = naplnit(t)
        t.odmitnuto(
            "INSERT OR REPLACE INTO udalost (id, cas, typ) VALUES (${x.udalost}, 1, 'MIGRACE')",
            "udalost je jen pro pripis",
        )
        t.odmitnuto("UPDATE OR REPLACE udalost SET rowid = 99", "udalost je jen pro pripis")
        t.odmitnuto(
            "INSERT OR REPLACE INTO db_info (id, prostredi, rezim, instalace, vytvoreno) VALUES (1, 'PLAYGROUND', 'PLNY', 'x', 0)",
            "db_info uz existuje",
        )
    }

    /**
     * Kolize skrytého `rowid` (tester): INSERT OR REPLACE s výslovným `rowid`/`_rowid_`/`oid`
     * u tabulek bez INTEGER PRIMARY KEY (nový platný klíč, shoduje se jen rowid) i u tabulek,
     * kde je `rowid` aliasem `id`. REPLACE smaže kolidující řádek → stráž mazání.
     */
    @Test
    fun kolizeRowid() = sDb { t ->
        val x = naplnit(t)
        val rRada = t.rowid("ciselna_rada", "rok = $ROK")
        for (rok in listOf(ROK, STARSI)) {
            val rCislo = t.rowid("cislo_dokladu", "rok = $rok AND stav = 'POUZITO' AND ucel = 'HOTOVE'")
            // bez zvýšení řady (rada_po_jedne: další zvýšení jen s číslem k předchozímu posledni)
            val posledni = t.d.dotazLong("SELECT posledni FROM ciselna_rada WHERE rok = $rok")!!
            t.odmitnuto(
                t.insert(
                    "cislo_dokladu",
                    mapOf("rowid" to "$rCislo") + t.cisloRadek(rok = rok, poradi = posledni),
                    "INSERT OR REPLACE",
                ),
                "cislo nelze smazat",
            )
        }
        val rVar = t.rowid("varovani", "pokus_id = ${x.pokusTsPrijato}")
        val rPol = t.rowid("rezervace_polozka", "poradi = 1")
        for (sl in listOf("rowid", "_rowid_", "oid")) {
            t.odmitnuto(
                "INSERT OR REPLACE INTO ciselna_rada ($sl, rok, zarizeni, posledni) VALUES ($rRada, 2030, 0, 0)",
                "radu nelze smazat",
            )
            t.odmitnuto(
                "INSERT OR REPLACE INTO varovani ($sl, pokus_id, poradi, kod, text) VALUES ($rVar, ${x.pokusTsPrijato}, 9, 1, 'x')",
                "varovani nelze smazat",
            )
            t.odmitnuto(
                "INSERT OR REPLACE INTO rezervace_polozka ($sl, porad_cis, poradi, nazev, mnozstvi_tisicin, " +
                    "cena_jednotkova, cena_celkem) VALUES ($rPol, '${x.rezervace}', 9, 'X', 1, 1, 1)",
                "polozky aktivni rezervace nelze smazat",
            )
            // rowid = alias id
            t.odmitnuto(
                t.insert("trzba", mapOf(sl to "${x.ts}") + t.trzbaRadek(), "INSERT OR REPLACE"),
                "trzbu nelze smazat",
            )
            t.odmitnuto(
                "INSERT OR REPLACE INTO polozka ($sl, trzba_id, poradi, nazev, mnozstvi_tisicin, " +
                    "cena_jednotkova, cena_celkem) VALUES (${x.polozkaTr}, ${x.t3}, 9, 'X', 1, 1, 1)",
                "polozku nelze smazat",
            )
            t.odmitnuto(
                t.insert(
                    "pokus_odeslani",
                    mapOf(sl to "${x.pokusTsPrijato}") + t.pokusRadek(x.t3),
                    "INSERT OR REPLACE",
                ),
                "pokus nelze smazat",
            )
            t.odmitnuto(
                t.insert("certifikat", mapOf(sl to "${x.certA}") + t.certifikatRadek(), "INSERT OR REPLACE"),
                "certifikat nelze smazat",
            )
            t.odmitnuto(
                "INSERT OR REPLACE INTO udalost ($sl, cas, typ) VALUES (${x.udalost}, 1, 'MIGRACE')",
                "udalost je jen pro pripis",
            )
        }
    }

    /** `rezervace_qr`: nová platná rezervace s rowid staré (stará po propadnutí čísla). */
    @Test
    fun kolizeRowidRezervace() = sDb { t ->
        val x = naplnit(t)
        val r = t.rowid("rezervace_qr", "porad_cis = '${x.rezervace}'")
        t.db.ciselnaRadaQueries.propadnout(t.cas, DuvodPropadnuti.ZRUSENO, x.rezervace)
        val nove = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        for (sl in listOf("rowid", "_rowid_", "oid")) {
            t.odmitnuto(
                "INSERT OR REPLACE INTO rezervace_qr ($sl, porad_cis, castka_qr, celkem) VALUES ($r, '$nove', 1, 1)",
                "rezervaci nelze smazat",
            )
        }
    }

    /** Zkratka `REPLACE INTO` (= INSERT OR REPLACE) pro každou tabulku evidence. */
    @Test
    fun replaceIntoZkratka() = sDb { t ->
        val x = naplnit(t)
        val porad = t.d.dotazString("SELECT porad_cis FROM cislo_dokladu WHERE rok = $STARSI AND stav = 'POUZITO'")!!
        val sloupceCisla = "porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren, duvod_propadnuti"
        t.odmitnuto(
            "REPLACE INTO ciselna_rada (rok, zarizeni, posledni) VALUES ($STARSI, 0, 0)",
            "radu nelze smazat",
        )
        t.odmitnuto(
            "REPLACE INTO cislo_dokladu ($sloupceCisla) SELECT $sloupceCisla FROM cislo_dokladu WHERE porad_cis = '$porad'",
            "cislo nelze smazat",
            "cislo neni posledni v rade",
        )
        t.odmitnuto(
            "REPLACE INTO rezervace_qr (porad_cis, castka_qr, celkem) VALUES ('${x.rezervace}', 1, 1)",
            "rezervaci nelze smazat",
        )
        t.odmitnuto(
            "REPLACE INTO rezervace_polozka (porad_cis, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) VALUES ('${x.rezervace}', 1, 'X', 1, 1, 1)",
            "polozky aktivni rezervace nelze smazat",
        )
        t.odmitnuto(t.insert("trzba", mapOf("id" to "${x.ts}") + t.trzbaRadek(), "REPLACE"), "trzbu nelze smazat")
        t.odmitnuto(
            "REPLACE INTO polozka (trzba_id, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) VALUES (${x.ts}, 1, 'X', 1, 1, 1)",
            "polozku nelze smazat",
        )
        t.odmitnuto(
            t.insert(
                "pokus_odeslani",
                t.pokusRadek(x.t3) + ("uuid_zpravy" to lit(t.uuid(x.pokusTsPrijato))),
                "REPLACE",
            ),
            "pokus nelze smazat",
        )
        t.odmitnuto(
            "REPLACE INTO varovani (pokus_id, poradi, kod, text) VALUES (${x.pokusTsPrijato}, 1, 2, 'X')",
            "varovani nelze smazat",
        )
        // certA je aktivní: kopie s aktivni = 1 odmítne i certifikat_vznik_neaktivni (pořadí není dané)
        t.odmitnuto(
            "REPLACE INTO certifikat SELECT * FROM certifikat WHERE id = ${x.certA}",
            "certifikat nelze smazat",
            "certifikat vznika jen neaktivni",
        )
        t.odmitnuto("REPLACE INTO certifikat SELECT * FROM certifikat WHERE id = ${x.certB}", "certifikat nelze smazat")
        t.odmitnuto(
            "REPLACE INTO udalost (id, cas, typ) VALUES (${x.udalost}, 1, 'MIGRACE')",
            "udalost je jen pro pripis",
        )
        t.odmitnuto(
            "REPLACE INTO db_info (id, prostredi, rezim, instalace, vytvoreno) VALUES (1, 'PLAYGROUND', 'PLNY', 'x', 0)",
            "db_info uz existuje",
        )
    }

    /**
     * Fáze 4 (docs/35 kap. 3.8): `vydana_uctenka`, `uzaverka`, `export_dat` – REPLACE na PK (i skryté rowid,
     * _rowid_, oid) a UNIQUE (trzba_id, poradi), zkratka REPLACE INTO, UPDATE OR REPLACE; evidence se nezmění.
     */
    @Test
    fun faze4() = sDb { t ->
        val x = naplnit(t)
        val vu = "vydana_uctenka"
        val sloupceVu = "trzba_id, poradi, kanal, cas, popis_sortimentu"
        for (pr in listOf("INSERT OR REPLACE", "REPLACE")) {
            for (sl in listOf("id", "rowid", "_rowid_", "oid")) {
                // platné další pořadí tr (2) – projde stráží pořadí, kolize jen na id
                t.odmitnuto(
                    "$pr INTO $vu ($sl, $sloupceVu) VALUES (1, ${x.tr}, 2, 'PDF', 1, NULL)",
                    "vydanou uctenku nelze smazat",
                )
                t.odmitnuto(
                    t.insert("uzaverka", mapOf(sl to "1") + uzaverkaRadek(t, x.ts, x.ts), pr),
                    "uzaverku nelze smazat",
                )
                t.odmitnuto(t.insert("export_dat", mapOf(sl to "1") + exportRadek(t), pr), "export nelze smazat")
            }
            // UNIQUE (trzba_id, poradi): stráž souvislosti dřív než konflikt
            t.odmitnuto("$pr INTO $vu ($sloupceVu) VALUES (${x.ts}, 1, 'PDF', 1, NULL)", "poradi vydani neni souvisle")
        }
        t.odmitnuto(
            "UPDATE OR REPLACE $vu SET poradi = 1 WHERE trzba_id = ${x.ts} AND poradi = 2",
            "vydana uctenka je nemenna",
        )
        t.odmitnuto("UPDATE OR REPLACE $vu SET rowid = 1 WHERE trzba_id = ${x.tr}", "vydana uctenka je nemenna")
        t.odmitnuto("UPDATE OR REPLACE uzaverka SET id = 1 WHERE id = 2", "uzaverka je nemenna")
        t.odmitnuto("UPDATE OR REPLACE export_dat SET rowid = 9", "id exportu je nemenne")
        // kontrola: řádky bez kolize projdou (REPLACE výše tedy došel ke konfliktu)
        t.db.vydanaUctenkaQueries.vlozit(x.tr, 2, KanalUctenky.PDF, t.cas, null)
        t.vloz("uzaverka", uzaverkaRadek(t, x.ts, x.ts))
        t.vloz("export_dat", exportRadek(t))
        assertEquals(
            listOf("4|3|2"),
            t.d.radky(
                "SELECT (SELECT count(*) FROM $vu), (SELECT count(*) FROM uzaverka), (SELECT count(*) FROM export_dat)",
                3,
            ),
        )
    }

    /**
     * `pokus_jeden_prvni` jako druhá vrstva: se zrušeným `pokus_vznik` (testovací DB) zastaví druhý
     * první pokus index; REPLACE na něm narazí na stráž mazání. Pokus s LOKALNI_CHYBA se nepočítá.
     */
    @Test
    fun pokusJedenPrvniDruhaVrstva() = sDb { t ->
        val tr = t.trzba()
        t.prerus(t.pokus(tr)) // prvni = 1, odeslán (PRERUSENO)
        t.sql("DROP TRIGGER pokus_vznik")
        val pr = "pokus_odeslani"
        t.odmitneSql("UNIQUE constraint failed", t.insert(pr, t.pokusRadek(tr, prvni = true)), *evidence)
        t.odmitnuto(t.insert(pr, t.pokusRadek(tr, prvni = true), "INSERT OR REPLACE"), "pokus nelze smazat")
        t.odmitnuto(t.insert(pr, t.pokusRadek(tr, prvni = true), "REPLACE"), "pokus nelze smazat")
        // pozitivní kontrola: po LOKALNI_CHYBA index další první pokus pustí
        val tr2 = t.trzba()
        t.lokalniChyba(t.pokus(tr2), DuvodPokusu.PODPIS)
        t.vloz(pr, t.pokusRadek(tr2, prvni = true))
        assertEquals(2L, t.pocet(pr, "trzba_id = $tr2 AND prvni_zaslani = 1"))
    }

    /**
     * DELETE + INSERT v jedné transakci (náhrada řádku „ručně“): smazání selže na stráži,
     * transakce se odvolá a evidence je beze změny (i dočasná kopie zmizí).
     */
    @Test
    fun smazaniAZnovuVlozeniVTransakci() = sDb { t ->
        val x = naplnit(t)
        val pred = evidence.map { t.tabulka(it) }
        val pripady = listOf(
            Triple("trzba", "id = ${x.ts}", "data_xml = '<v4:Data jina=\"1\"/>'"),
            Triple("polozka", "trzba_id = ${x.ts}", "cena_celkem = 1"),
            Triple("pokus_odeslani", "id = ${x.pokusTsPrijato}", "dat_prij = 1"),
            Triple("varovani", "pokus_id = ${x.pokusTsPrijato}", "text = 'jine'"),
            Triple("cislo_dokladu", "rok = $STARSI AND stav = 'POUZITO'", "pridelen = 1"),
            Triple("ciselna_rada", "rok = $STARSI", "posledni = 0"),
            Triple("certifikat", "id = ${x.certA}", "subjekt = 'CN=Jiny'"),
            Triple("rezervace_qr", "1 = 1", "castka_qr = 1"),
            Triple("udalost", "id = ${x.udalost}", "detail = 'jiny'"),
            Triple("vydana_uctenka", "trzba_id = ${x.ts}", "kanal = 'TISK'"),
            Triple("uzaverka", "id = 2", "hotovost_konec = 1"),
            Triple("export_dat", "1 = 1", "potvrzeno = 1"),
        )
        for ((tab, kde, zmena) in pripady) {
            val z = assertFails {
                vTransakci(t.d) {
                    t.sql("CREATE TEMP TABLE kopie AS SELECT * FROM $tab WHERE $kde")
                    t.sql("UPDATE kopie SET $zmena")
                    t.sql("DELETE FROM $tab WHERE $kde")
                    t.sql("INSERT INTO $tab SELECT * FROM kopie")
                }
            }.zpravy()
            assertTrue(z.contains("nelze smazat") || z.contains("jen pro pripis"), "$tab: $z")
            assertEquals(
                0L,
                t.d.dotazLong("SELECT count(*) FROM sqlite_temp_master WHERE name = 'kopie'"),
                "$tab: kopie po rollbacku",
            )
        }
        assertEquals(pred, evidence.map { t.tabulka(it) })
    }
}
