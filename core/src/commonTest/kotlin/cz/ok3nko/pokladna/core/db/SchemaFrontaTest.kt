package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * Schéma pro frontu EET (docs/28 kap. 3.2): stráž certifikátu v `pokus_vznik`, `trzba_odmitnuti` (U5, op 10),
 * `trzba_znovu_audit` (op 11, bz 10) a index `trzba_odmitnute`.
 */
class SchemaFrontaTest {

    private val cert = "pokus jen s aktivnim certifikatem platnym po odeslani"
    private val odmitnuti = "odmitnuti bez odmitnuteho pokusu"
    private val bezAuditu = "znovuzarazeni bez auditu"
    private val pr = "pokus_odeslani"

    /** Certifikát pokusu musí být aktivní a platný déle než dat_odesl + 600 s (fail-closed). */
    @Test
    fun strazCertifikatu() = sDb { t ->
        val tr = t.trzba()

        // bez TestDb.certPokusu (ten by založil aktivní certifikát)
        fun radek(c: Long, datOdesl: Long = t.cas) = mapOf(
            "trzba_id" to "$tr",
            "uuid_zpravy" to lit(Uuid.random().toString()),
            "prvni_zaslani" to "1",
            "dat_odesl" to "$datOdesl",
            "spoustec" to "'PRODEJ'",
            "pri_blokaci" to "0",
            "certifikat_id" to "$c",
            "stav" to "'PROBIHA'",
        )
        // neaktivní certifikát
        val neaktivni = t.certifikat(aktivni = false)
        t.odmitneSql(cert, t.insert(pr, radek(neaktivni)), pr)
        // aktivní, ale končí přesně 10 min po dat_odesl (= t.cas)
        t.vloz("certifikat", t.certifikatRadek(aktivni = true) + ("platny_do" to "${t.cas + 600}"))
        val konci = t.maxId("certifikat")
        t.odmitneSql(cert, t.insert(pr, radek(konci)), pr)
        t.sql("UPDATE certifikat SET aktivni = 0 WHERE id = $konci")
        t.vloz("certifikat", t.certifikatRadek(aktivni = true) + ("platny_do" to "${t.cas + 601}"))
        val platny = t.maxId("certifikat")
        // dat_odesl o 1 s později: mez už nesplní
        t.odmitneSql(cert, t.insert(pr, radek(platny, t.cas + 1)), pr)
        // aktivní je jiný certifikát, než na který pokus odkazuje
        t.odmitneSql(cert, t.insert(pr, radek(neaktivni)), pr)
        t.odmitneSql(cert, t.insert(pr, radek(konci)), pr)
        assertEquals(0L, t.pocet(pr))
        // o 1 s déle než mez: projde
        t.vloz(pr, radek(platny))
        assertEquals(1L, t.pocet(pr))
    }

    /** CEKA → ODMITNUTA jen s posledním ukončeným pokusem ODMITNUTO a kódem ≠ 4 (FAULT_CLIENT s NULL projde). */
    @Test
    fun odmitnutiJenSOdmitnutymPokusem() = sDb { t ->
        val odm = "UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = "
        // bez pokusu
        val a = t.trzba()
        t.odmitneSql(odmitnuti, odm + a, "trzba")
        // běžící pokus není ukončený
        val p = t.pokus(a)
        t.odmitneSql(odmitnuti, odm + a, "trzba")
        // poslední ukončený je dočasná chyba
        t.ukonci(p, StavPokusu.DOCASNA_CHYBA)
        t.odmitneSql(odmitnuti, odm + a, "trzba")
        // kód 4 – tržba čeká (R17)
        t.ukonci(t.pokus(a), StavPokusu.ODMITNUTO, kodChyby = 4)
        t.odmitneSql(odmitnuti, odm + a, "trzba")
        // ODMITNUTO s kódem 3, ale po něm ještě NEDORUCENO
        t.ukonci(t.pokus(a), StavPokusu.ODMITNUTO, kodChyby = 3)
        t.ukonci(t.pokus(a), StavPokusu.NEDORUCENO, DuvodPokusu.SIT)
        t.odmitneSql(odmitnuti, odm + a, "trzba")
        // label odmitnout (docs/28 kap. 3.4) po ODMITNUTO s kódem 3
        t.ukonci(t.pokus(a), StavPokusu.ODMITNUTO, kodChyby = 3)
        t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA', dalsi_pokus_po = NULL WHERE id = $a AND stav_eet = 'CEKA'")
        assertEquals("ODMITNUTA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $a"))
        // ODMITNUTA → ODMITNUTA (jen z CEKA)
        t.odmitneSql(odmitnuti, odm + a, "trzba")

        // FAULT_CLIENT: kod_chyby NULL, IS NOT 4 → projde
        val b = t.trzba()
        t.ukonci(t.pokus(b), StavPokusu.ODMITNUTO, DuvodPokusu.FAULT_CLIENT, kodChyby = null)
        t.sql(odm + b)
        // každý jiný kladný kód kromě 4 a 8 (8 je DOCASNA_CHYBA)
        for (kod in listOf(2L, 3L, 5L, 6L, 7L, 99L)) {
            val c = t.trzba()
            t.ukonci(t.pokus(c), StavPokusu.ODMITNUTO, kodChyby = kod)
            t.sql(odm + c)
        }
        // pokus jiné tržby se nepočítá
        val d = t.trzba()
        t.odmitneSql(odmitnuti, odm + d, "trzba")
        // z POTVRZENA ne (reaguje i trzba_potvrzena_konecna)
        val e = t.trzba()
        t.potvrd(e)
        t.odmitneNekterou(listOf(odmitnuti, "potvrzena trzba je konecna"), odm + e, "trzba")
        assertEquals(8L, t.pocet("trzba", "stav_eet = 'ODMITNUTA'"))
    }

    /** ODMITNUTA → CEKA jen s posledním auditem ZASAH_ODMITNUTA 'trzba=<id>' nebo 'vse;do=<maxId>' (id ≤ maxId). */
    @Test
    fun znovuZarazeniJenSAuditem() = sDb { t ->
        val zpet = "UPDATE trzba SET stav_eet = 'CEKA', dalsi_pokus_po = NULL WHERE id = "
        val a = t.trzba()
        val b = t.trzba()
        t.odmitni(a)
        t.odmitni(b)
        // bez auditu
        t.odmitneSql(bezAuditu, zpet + a, "trzba")
        // audit pro jinou tržbu
        t.zasahOdmitnuta("trzba=$b")
        t.odmitneSql(bezAuditu, zpet + a, "trzba")
        // audit správné tržby, ale není poslední
        t.zasahOdmitnuta("trzba=$a")
        t.udalost(TypUdalosti.BLOKACE)
        t.odmitneSql(bezAuditu, zpet + a, "trzba")
        // jiný typ se stejným detailem
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.ZASAH_BLOKACE, "trzba=$a")
        t.odmitneSql(bezAuditu, zpet + a, "trzba")
        // detail s doplňkem
        t.zasahOdmitnuta("trzba=$a;x")
        t.odmitneSql(bezAuditu, zpet + a, "trzba")
        // správně
        t.zasahOdmitnuta("trzba=$a")
        t.sql(zpet + a)
        assertEquals("CEKA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $a"))
        // b pořád jen se svým auditem
        t.odmitneSql(bezAuditu, zpet + b, "trzba")
        // vse;do=<maxId>: neplatné tvary
        for (detail in listOf("vse;do=", "vse;do=x", "vse;do=1x", "vse;do=-5", "vse;do= $b", "vse;do=${b - 1}")) {
            t.zasahOdmitnuta(detail)
            t.odmitneSql(bezAuditu, zpet + b, "trzba")
        }
        // hromadné zařazení: do=b pustí b, novější odmítnutou ne
        val c = t.trzba()
        t.odmitni(c)
        t.zasahOdmitnuta("vse;do=$b")
        t.sql(zpet + b)
        t.odmitneSql(bezAuditu, zpet + c, "trzba")
        // hromadně víc tržeb jedním příkazem
        t.odmitni(b)
        t.zasahOdmitnuta("vse;do=$c")
        t.sql("UPDATE trzba SET stav_eet = 'CEKA' WHERE stav_eet = 'ODMITNUTA'")
        assertEquals(0L, t.pocet("trzba", "stav_eet = 'ODMITNUTA'"))
        // z ODMITNUTA rovnou do POTVRZENA ne ani s auditem (trzba_potvrzeni)
        val d = t.trzba()
        val p = t.pokus(d)
        val pk = t.pokProstredi(t.uuid(p))
        t.ukonci(p, StavPokusu.PRIJATO, pok = pk, datPrij = t.cas)
        t.ukonci(t.pokus(d), StavPokusu.ODMITNUTO)
        t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $d")
        t.zasahOdmitnuta("trzba=$d")
        t.odmitneSql(
            "potvrzeni bez prijateho pokusu",
            "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$pk', dat_prij = ${t.cas} WHERE id = $d",
            "trzba",
        )
    }

    /** Index trzba_odmitnute (docs/28 kap. 3.2): dotazy na ODMITNUTA s literálem podmínky ho použijí (S4). */
    @Test
    fun indexOdmitnute() = sDb { t ->
        val plan = t.d.radky(
            "EXPLAIN QUERY PLAN SELECT count(*), min(dat_trzby) FROM trzba WHERE stav_eet = 'ODMITNUTA'",
            4,
        ).joinToString("\n")
        assertTrue(plan.contains("trzba_odmitnute"), plan)
    }
}
