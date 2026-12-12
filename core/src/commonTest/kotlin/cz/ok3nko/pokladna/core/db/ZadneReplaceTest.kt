package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test

/**
 * REPLACE (konfliktní klauzule) nesmí přepsat evidenci (návrh PR 2 kap. 10, O11, V1; D1, D2):
 * přísně, bez výjimek, pro každou tabulku evidence a každý klíč (PK, UNIQUE i částečné indexy),
 * u řádků aktuálního i staršího roku. REPLACE maže kolidující řádek → spustí stráž mazání
 * (`recursive_triggers`). Kontroluje se, že **žádná** tabulka evidence se nezměnila.
 */
class ZadneReplaceTest {

    private val evidence = arrayOf(
        "db_info", "ciselna_rada", "cislo_dokladu", "rezervace_qr", "rezervace_polozka", "trzba", "polozka",
        "pokus_odeslani", "varovani", "certifikat", "udalost",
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
        return Data(certA, certB, ts, tr, t3, pokusTsPrijato, p1, p2, polozkaTr, rez, u)
    }

    private fun TestDb.odmitnuto(sql: String, vararg zpravy: String) = odmitneNekterou(zpravy.toList(), sql, *evidence)

    private fun TestDb.porad(trzbaId: Long) = d.dotazString("SELECT porad_cis FROM trzba WHERE id = $trzbaId")!!

    private fun TestDb.rowid(tabulka: String, kde: String) = d.dotazLong("SELECT rowid FROM $tabulka WHERE $kde")!!

    @Test
    fun ciselnaRada() = sDb { t ->
        naplnit(t)
        val msg = "radu nelze smazat"
        for (rok in listOf(ROK, STARSI)) {
            t.odmitnuto("INSERT OR REPLACE INTO ciselna_rada (rok, zarizeni, posledni) VALUES ($rok, 0, 9000)", msg)
            t.odmitnuto("REPLACE INTO ciselna_rada (rok, zarizeni, posledni) VALUES ($rok, 0, 9000)", msg)
            val jiny = if (rok == ROK) STARSI else ROK
            t.odmitnuto("UPDATE OR REPLACE ciselna_rada SET rok = $rok WHERE rok = $jiny", "identita rady je nemenna", msg)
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
            t.odmitnuto("INSERT OR REPLACE INTO cislo_dokladu ($sloupce) SELECT $sloupce FROM cislo_dokladu WHERE porad_cis = '$porad'", msg)
            t.odmitnuto(
                "UPDATE OR REPLACE cislo_dokladu SET porad_cis = '$porad' WHERE rok = $rok AND stav = 'PROPADLO'",
                "identita cisla je nemenna", msg,
            )
            t.odmitnuto(
                "UPDATE OR REPLACE cislo_dokladu SET rowid = ${t.rowid("cislo_dokladu", "porad_cis = '$porad'")} " +
                    "WHERE rok = $rok AND stav = 'PROPADLO'",
                msg,
            )
            t.odmitnuto(
                "UPDATE OR REPLACE cislo_dokladu SET stav = 'REZERVOVANO', uzavren = NULL, duvod_propadnuti = NULL " +
                    "WHERE rok = $rok AND stav = 'PROPADLO'",
                "cislo dokladu je uzavrene", msg,
            )
        }
        // částečný index cislo_jedna_rezervace: druhá rezervace přes REPLACE
        val n = t.dalsiPoradi()
        t.odmitnuto(t.insert("cislo_dokladu", t.cisloRadek(poradi = n, ucel = "QR", stav = "REZERVOVANO"), "INSERT OR REPLACE"), msg)
    }

    @Test
    fun rezervace() = sDb { t ->
        val x = naplnit(t)
        t.odmitnuto("INSERT OR REPLACE INTO rezervace_qr (porad_cis, castka_qr, celkem) VALUES ('${x.rezervace}', 1, 1)", "rezervaci nelze smazat")
        t.odmitnuto("UPDATE OR REPLACE rezervace_qr SET rowid = 99", "rezervace je nemenna")
        t.odmitnuto(
            "INSERT OR REPLACE INTO rezervace_polozka (porad_cis, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) " +
                "VALUES ('${x.rezervace}', 1, 'X', 1, 1, 1)",
            "polozky aktivni rezervace nelze smazat",
        )
        t.odmitnuto("UPDATE OR REPLACE rezervace_polozka SET poradi = 2 WHERE poradi = 1", "polozky rezervace jsou nemenne")
        t.odmitnuto(
            "UPDATE OR REPLACE rezervace_polozka SET rowid = ${t.rowid("rezervace_polozka", "poradi = 2")} WHERE poradi = 1",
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
            t.odmitnuto("UPDATE OR REPLACE trzba SET porad_cis = '${t.porad(id)}' WHERE id = $jina", "data trzby jsou nemenna")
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
        t.odmitnuto("UPDATE OR REPLACE polozka SET poradi = 1 WHERE trzba_id = ${x.tr} AND poradi = 2", "polozky jsou nemenne")
        t.odmitnuto("UPDATE OR REPLACE polozka SET rowid = ${x.polozkaTr} WHERE trzba_id = ${x.tr} AND poradi = 2", "id polozky je nemenne")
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
        t.odmitnuto(t.insert(pr, t.pokusRadek(x.tr, prvni = true), "INSERT OR REPLACE"), "prvni_zaslani neodpovida historii pokusu")
        t.odmitnuto(t.insert(pr, t.pokusRadek(x.ts), "INSERT OR REPLACE"), "pokus vznika jen jako PROBIHA k cekajici trzbe")
        t.odmitnuto("UPDATE OR REPLACE pokus_odeslani SET prvni_zaslani = 1 WHERE id = ${x.pokusTrBezi}", "hlavicka pokusu je nemenna")
        t.odmitnuto("UPDATE OR REPLACE pokus_odeslani SET rowid = ${x.pokusTrPreruseno} WHERE id = ${x.pokusTrBezi}", "id pokusu je nemenne")
        t.odmitnuto(
            "UPDATE OR REPLACE pokus_odeslani SET rowid = ${x.pokusTsPrijato} WHERE id = ${x.pokusTrPreruseno}",
            "id pokusu je nemenne", "ukonceny pokus je nemenny",
        )
        t.odmitnuto(
            "UPDATE OR REPLACE pokus_odeslani SET stav = 'PROBIHA', ukonceno = NULL WHERE id = ${x.pokusTrPreruseno}",
            "ukonceny pokus je nemenny",
        )
        // varování
        t.odmitnuto("INSERT OR REPLACE INTO varovani (pokus_id, poradi, kod, text) VALUES (${x.pokusTsPrijato}, 1, 2, 'X')", "varovani nelze smazat")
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
        // částečný index certifikat_jeden_aktivni (V1)
        t.odmitnuto("UPDATE OR REPLACE certifikat SET aktivni = 1 WHERE id = ${x.certB}", msg)
        t.odmitnuto(t.insert("certifikat", t.certifikatRadek(aktivni = true), "INSERT OR REPLACE"), msg)
        val aliasA = t.d.dotazString("SELECT alias FROM certifikat WHERE id = ${x.certA}")!!
        val otiskA = t.d.dotazString("SELECT otisk_sha256 FROM certifikat WHERE id = ${x.certA}")!!
        t.odmitnuto(t.insert("certifikat", t.certifikatRadek(aliasA) + ("otisk_sha256" to lit("f".repeat(64))), "INSERT OR REPLACE"), msg)
        t.odmitnuto(t.insert("certifikat", t.certifikatRadek() + ("otisk_sha256" to lit(otiskA)), "INSERT OR REPLACE"), msg)
        t.odmitnuto(t.insert("certifikat", mapOf("id" to "${x.certA}") + t.certifikatRadek(), "INSERT OR REPLACE"), msg)
        t.odmitnuto("UPDATE OR REPLACE certifikat SET rowid = ${x.certA} WHERE id = ${x.certB}", "id certifikatu je nemenne")
        t.odmitnuto("UPDATE OR REPLACE certifikat SET alias = '$aliasA' WHERE id = ${x.certB}", "certifikat je nemenny")
    }

    @Test
    fun udalostADbInfo() = sDb { t ->
        val x = naplnit(t)
        t.odmitnuto("INSERT OR REPLACE INTO udalost (id, cas, typ) VALUES (${x.udalost}, 1, 'MIGRACE')", "udalost je jen pro pripis")
        t.odmitnuto("UPDATE OR REPLACE udalost SET rowid = 99", "udalost je jen pro pripis")
        t.odmitnuto(
            "INSERT OR REPLACE INTO db_info (id, prostredi, rezim, instalace, vytvoreno) VALUES (1, 'PLAYGROUND', 'PLNY', 'x', 0)",
            "db_info uz existuje",
        )
    }
}
