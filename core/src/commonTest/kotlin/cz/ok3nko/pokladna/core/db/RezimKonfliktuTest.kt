package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Ostatní konfliktní klauzule (OR IGNORE, OR FAIL, OR ROLLBACK) a náhrada NULL výchozí hodnotou
 * u OR REPLACE (návrh PR 2 kap. 10; tester). Kontrola SQL je v produkčním kódu zakazuje (Z1),
 * schéma ale musí obstát i bez ní:
 * - `RAISE(ABORT)` v triggeru konfliktní klauzule neobejde;
 * - OR IGNORE u porušeného CHECK/UNIQUE řádek jen přeskočí – nic se nezapíše ani nezmění;
 * - OR REPLACE u NOT NULL dosadí DEFAULT až po BEFORE triggerech (stráže vidí NULL → fail-closed).
 */
class RezimKonfliktuTest {

    private val klauzule = listOf("OR IGNORE", "OR FAIL", "OR ROLLBACK", "OR ABORT", "OR REPLACE")

    /** Stráže vzniku (RAISE ABORT) platí pro každou konfliktní klauzuli. */
    @Test
    fun strazeVznikuNeobejdeZadnaKlauzule() = sDb { t ->
        val tr = t.trzba()
        val p = t.pokus(tr)
        t.prerus(p)
        for (k in klauzule) {
            t.odmitneSql(
                "trzba vznika jen jako CEKA",
                t.insert("trzba", t.trzbaRadek() + ("stav_eet" to "'ODMITNUTA'"), "INSERT $k"),
                "trzba",
                "cislo_dokladu",
            )
            t.odmitneSql(
                "prvni_zaslani neodpovida historii pokusu",
                t.insert("pokus_odeslani", t.pokusRadek(tr, prvni = true), "INSERT $k"),
                "pokus_odeslani",
            )
            t.odmitneSql(
                "certifikat neodpovida prostredi databaze",
                t.insert("certifikat", t.certifikatRadek("eet-prod-0000000000000001"), "INSERT $k"),
                "certifikat",
            )
            t.odmitneSql(
                "rada neodpovida prostredi",
                "INSERT $k INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2030, 1, 0)",
                "ciselna_rada",
            )
        }
    }

    /** Stráže změn a mazání (RAISE ABORT) platí pro každou konfliktní klauzuli. */
    @Test
    fun strazeZmenNeobejdeZadnaKlauzule() = sDb { t ->
        val tr = t.trzba()
        t.potvrd(tr)
        val p = t.maxId("pokus_odeslani")
        t.udalost()
        for (k in klauzule) {
            t.odmitneSql("data trzby jsou nemenna", "UPDATE $k trzba SET celk_trzba = 1 WHERE id = $tr", "trzba")
            t.odmitneSql(
                "potvrzena trzba je konecna",
                "UPDATE $k trzba SET stav_eet = 'CEKA', pok = NULL, dat_prij = NULL WHERE id = $tr",
                "trzba",
            )
            t.odmitneSql(
                "ukonceny pokus je nemenny",
                "UPDATE $k pokus_odeslani SET text = 'x' WHERE id = $p",
                "pokus_odeslani",
            )
            t.odmitneNekterou(
                listOf("ciselna rada nesmi klesnout", "rada roste po jedne"),
                "UPDATE $k ciselna_rada SET posledni = 0",
                "ciselna_rada",
            )
            t.odmitneSql("udalost je jen pro pripis", "UPDATE $k udalost SET detail = 'x'", "udalost")
        }
    }

    /** OR IGNORE u porušeného CHECK řádek přeskočí bez chyby: nic se nezapíše (ani pro evidenci, ani částečně). */
    @Test
    fun orIgnoreSCheckNicNezapise() = sDb { t ->
        val tr = t.trzba(celkem = 10_000)
        val pred = t.tabulka("trzba")
        // součet částek, data_xml, znaménko
        t.sql(t.insert("trzba", t.trzbaRadek() + ("castka_qr" to "1"), "INSERT OR IGNORE"))
        t.sql(t.insert("trzba", t.trzbaRadek() + ("data_xml" to "'<x/>'"), "INSERT OR IGNORE"))
        // rozpad platby: RAISE(ABORT) z trzba_platba_oprava (docs/35 Q2 A) OR IGNORE nepotlačí
        val platba = "zpusob platby nelze zmenit"
        t.odmitneSql(platba, "UPDATE OR IGNORE trzba SET castka_hotove = 4001 WHERE id = $tr", "trzba")
        t.odmitneSql(platba, "UPDATE OR IGNORE trzba SET castka_hotove = -1, castka_qr = 10001 WHERE id = $tr", "trzba")
        assertEquals(pred, t.tabulka("trzba"))

        // číslo: uzavren u rezervace, porad_cis neodpovídá (rok, Z, pořadí)
        val rez = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        val spatne = t.cisloRadek() + ("porad_cis" to "'2701234567'")
        val predCislo = t.tabulka("cislo_dokladu")
        t.sql("UPDATE OR IGNORE cislo_dokladu SET uzavren = 5 WHERE porad_cis = '$rez'")
        t.sql(t.insert("cislo_dokladu", spatne, "INSERT OR IGNORE"))
        assertEquals(predCislo, t.tabulka("cislo_dokladu"))

        val p = t.pokus(tr)
        val predPokus = t.tabulka("pokus_odeslani")
        // PRIJATO bez POK a dat_prij, text > 300
        t.sql("UPDATE OR IGNORE pokus_odeslani SET stav = 'PRIJATO', ukonceno = 1 WHERE id = $p")
        t.sql("UPDATE OR IGNORE pokus_odeslani SET text = '${"x".repeat(301)}' WHERE id = $p")
        assertEquals(predPokus, t.tabulka("pokus_odeslani"))
    }

    /** OR IGNORE u UNIQUE (i částečného indexu) kolidující řádek nepřepíše a nový nevloží. */
    @Test
    fun orIgnoreSUniqueNicNezmeni() = sDb { t ->
        val a = t.certifikat(aktivni = true)
        val b = t.certifikat(aktivni = false)
        val tr = t.trzba()
        t.pokus(tr)
        // audit aktivace b (jinak by UPDATE odmítl certifikat_aktivace_audit dřív, než OR IGNORE narazí na index)
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.CERTIFIKAT_AKTIVACE, t.auditAktivace(b))
        val pred = listOf(t.tabulka("certifikat"), t.tabulka("trzba"), t.tabulka("pokus_odeslani"))
        t.sql("UPDATE OR IGNORE certifikat SET aktivni = 1 WHERE id = $b")
        // vzniká jen neaktivní (certifikat_vznik_neaktivni): kolize na aliasu a
        val aliasA = t.d.dotazString("SELECT alias FROM certifikat WHERE id = $a")!!
        t.sql(t.insert("certifikat", t.certifikatRadek(aliasA), "INSERT OR IGNORE"))
        t.sql(t.insert("trzba", mapOf("id" to "$tr") + t.trzbaRadek(), "INSERT OR IGNORE"))
        t.sql(t.insert("pokus_odeslani", t.pokusRadek(tr), "INSERT OR IGNORE")) // pokus_jeden_bezici
        assertEquals(pred, listOf(t.tabulka("certifikat"), t.tabulka("trzba"), t.tabulka("pokus_odeslani")))
        assertEquals(a, t.d.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1"))
    }

    /**
     * OR REPLACE u NOT NULL dosadí DEFAULT až po BEFORE triggerech: `trzba_vznik` vidí NULL
     * (ne výchozí 'CEKA') a odmítne (N1, fail-closed).
     */
    @Test
    fun orReplaceNotNullStrazeVidiNull() = sDb { t ->
        t.odmitneSql(
            "trzba vznika jen jako CEKA",
            t.insert("trzba", t.trzbaRadek() + ("stav_eet" to "NULL"), "INSERT OR REPLACE"),
            "trzba",
        )
        val tr = t.trzba()
        // stav NULL vidí i konzistence výsledku (pokus_vysledek_i, fail-closed); pořadí triggerů není dané
        t.odmitneNekterou(
            listOf("pokus vznika jen jako PROBIHA k cekajici trzbe", "vysledek pokusu je nekonzistentni"),
            t.insert("pokus_odeslani", t.pokusRadek(tr) + ("stav" to "NULL"), "INSERT OR REPLACE"),
            "pokus_odeslani",
        )
        // potvrzená tržba: stav NULL → DEFAULT 'CEKA' by obešel konečnost, stráž ale vidí OLD = POTVRZENA
        t.potvrd(tr)
        t.odmitneSql(
            "potvrzena trzba je konecna",
            "UPDATE OR REPLACE trzba SET stav_eet = NULL WHERE id = $tr",
            "trzba",
        )
        // ukončený pokus: stav NULL
        val p = t.maxId("pokus_odeslani")
        t.odmitneNekterou(
            listOf("ukonceny pokus je nemenny", "vysledek pokusu je nekonzistentni"),
            "UPDATE OR REPLACE pokus_odeslani SET stav = NULL WHERE id = $p",
            "pokus_odeslani",
        )
        // hlavička: pri_blokaci NULL → DEFAULT 0
        val tr2 = t.trzba()
        val p2 = t.pokus(tr2, priBlokaci = true)
        t.odmitneSql(
            "hlavicka pokusu je nemenna",
            "UPDATE OR REPLACE pokus_odeslani SET pri_blokaci = NULL WHERE id = $p2",
            "pokus_odeslani",
        )
    }

    /**
     * Zdokumentované chování: OR REPLACE s NULL ve `stav_eet` u ODMITNUTA tržby dosadí 'CEKA'. Přechod ODMITNUTA → CEKA
     * (zásah, R20) hlídá trigger trzba_znovu_audit už v BEFORE (vidí NULL): bez auditu selže, s auditem projde.
     */
    @Test
    fun orReplaceNotNullUOdmitnuteJePovolenyPrechod() = sDb { t ->
        val tr = t.trzba()
        t.odmitni(tr)
        t.odmitneSql("znovuzarazeni bez auditu", "UPDATE OR REPLACE trzba SET stav_eet = NULL WHERE id = $tr", "trzba")
        t.zasahOdmitnuta(t.auditTrzby(tr))
        t.sql("UPDATE OR REPLACE trzba SET stav_eet = NULL WHERE id = $tr")
        assertEquals("CEKA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $tr"))
        // a dál platí: potvrdit jen s přijatým pokusem
        val p = t.pokus(tr)
        t.ukonci(p, StavPokusu.DOCASNA_CHYBA)
        t.odmitneSql(
            "potvrzeni bez prijateho pokusu",
            "UPDATE OR REPLACE trzba SET stav_eet = 'POTVRZENA', pok = '${pok(t.uuid(p))}', " +
                "dat_prij = ${t.cas} WHERE id = $tr",
            "trzba",
        )
    }
}
