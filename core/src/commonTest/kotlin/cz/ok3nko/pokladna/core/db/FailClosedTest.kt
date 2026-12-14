package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Fail-closed stráže (S7, N1, D8, D12; návrh PR 2 kap. 3.1) i nad DB s daty, ze které `db_info`
 * zmizel (simulace poškození: v testovací DB se zruší `db_info_nemazat`). Doplňuje testy nad
 * schématem bez `db_info` (`sDbBezDbInfo`), kde žádná data vzniknout nemohou.
 */
class FailClosedTest {

    private fun TestDb.smazDbInfo() {
        sql("DROP TRIGGER db_info_nemazat")
        sql("DELETE FROM db_info")
        assertEquals(0L, pocet("db_info"))
    }

    @Test
    fun bezDbInfoSelzouVsechnyStraze() {
        for (p in EetEnvironment.entries) {
            sDb(p) { t ->
                t.pokladna()
                val cislo = t.cislo() // platné číslo POUZITO ještě s db_info
                t.smazDbInfo()

                val z = "cislo zarizeni neodpovida prostredi"
                t.odmitneSql(z, "UPDATE pokladna SET cislo_zarizeni = cislo_zarizeni", "pokladna")
                t.odmitne(z, "pokladna") { t.pokladna() }
                for (zz in 0..9) t.odmitneSql(z, "UPDATE pokladna SET cislo_zarizeni = $zz", "pokladna")
                for (zz in 0..9) {
                    // bez db_info odmítne i rada_jen_plny (docs/25 kap. 2.5); pořadí triggerů nezaručeno (S8)
                    t.odmitneNekterou(
                        listOf("rada neodpovida prostredi", "rada jen v rezimu PLNY"),
                        "INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2030, $zz, 0)",
                        "ciselna_rada",
                    )
                }
                for (alias in listOf("eet-pg-0000000000000009", "eet-prod-0000000000000009")) {
                    t.odmitneSql(
                        "certifikat neodpovida prostredi databaze",
                        t.insert("certifikat", t.certifikatRadek(alias)),
                        "certifikat",
                    )
                }
                // tržba s platným číslem: první stráž trzba_vznik po stavu je prostředí (pořadí příkazů v triggeru je dané)
                for (prostredi in listOf("PLAYGROUND", "PRODUKCE")) {
                    t.odmitneSql(
                        "prostredi trzby neodpovida databazi",
                        t.insert("trzba", t.trzbaRadek(cislo) + ("prostredi" to lit(prostredi))),
                        "trzba",
                    )
                }
                // pozitivní kontrola: číslo je platné, chybí jen db_info
                assertEquals("POUZITO", t.d.dotazString("SELECT stav FROM cislo_dokladu WHERE porad_cis = '$cislo'"))
            }
        }
    }

    /** Pozitivní kontrola k [bezDbInfoSelzouVsechnyStraze]: s `db_info` tytéž příkazy projdou. */
    @Test
    fun sDbInfoTytezPrikazyProjdou() = sDb { t ->
        t.pokladna()
        val cislo = t.cislo()
        t.sql("UPDATE pokladna SET cislo_zarizeni = cislo_zarizeni")
        t.pokladna()
        t.sql("INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2030, 0, 0)")
        t.vloz("certifikat", t.certifikatRadek("eet-pg-0000000000000009"))
        t.vloz("trzba", t.trzbaRadek(cislo))
        assertEquals(1L, t.pocet("trzba"))
    }
}
