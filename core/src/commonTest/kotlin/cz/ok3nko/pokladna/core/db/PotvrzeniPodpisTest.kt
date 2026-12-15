package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Q-d A (autor 15. 12. 2026; 4. pojistka brány B-2, F6, docs/26 D11): trigger `trzba_potvrzeni_podpis` – mimo
 * PLAYGROUND potvrdit tržbu jen z přijatého pokusu s `podpis_overen = 1` (NULL i 0 = neověřeno, fail-closed).
 */
class PotvrzeniPodpisTest {

    private val bezPodpisu = "potvrzeni bez overeneho podpisu"

    /** Přijatý pokus tržby [trzba] s [podpis]; vrací POK. */
    private fun TestDb.prijato(trzba: Long, podpis: Long?): String {
        val p = pokus(trzba)
        val pk = pokProstredi(uuid(p))
        ukonci(p, StavPokusu.PRIJATO, pok = pk, datPrij = cas, podpisOveren = podpis)
        return pk
    }

    private fun TestDb.stav(id: Long) = d.dotazString("SELECT stav_eet FROM trzba WHERE id = $id")

    /**
     * Diferenciál proti orákulu: prostředí × podpis_overen (NULL, 0, 1) přes label `potvrdit` i přímé UPDATE.
     * Projde právě tehdy, když je DB PLAYGROUND, nebo podpis_overen = 1.
     */
    @Test
    fun maticeProstrediAPodpisu() {
        for (prostredi in EetEnvironment.entries) {
            sDb(prostredi) { t ->
                for (podpis in listOf(null, 0L, 1L)) {
                    val ocekavano = prostredi == EetEnvironment.PLAYGROUND || podpis == 1L
                    for (cesta in listOf("label", "update")) {
                        val tr = t.trzba()
                        val pk = t.prijato(tr, podpis)
                        val potvrd = {
                            if (cesta == "label") {
                                t.db.trzbaQueries.potvrdit(pk, t.cas, tr)
                            } else {
                                t.sql(
                                    "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$pk', dat_prij = ${t.cas} " +
                                        "WHERE id = $tr",
                                )
                            }
                        }
                        if (ocekavano) {
                            potvrd()
                            assertEquals("POTVRZENA", t.stav(tr), "$prostredi $podpis $cesta")
                        } else {
                            t.odmitne(bezPodpisu, "trzba") { potvrd() }
                            assertEquals("CEKA", t.stav(tr), "$prostredi $podpis $cesta")
                        }
                    }
                }
            }
        }
    }

    /** Rozhoduje pokus, ze kterého potvrzení vychází (stejný POK a dat_prij), ne jiný ověřený pokus téže tržby. */
    @Test
    fun rozhodujePokusPotvrzeni() = sDb(EetEnvironment.PRODUKCE) { t ->
        val tr = t.trzba()
        val overeny = t.prijato(tr, 1)
        val neovereny = t.prijato(tr, null)
        t.odmitne(bezPodpisu, "trzba") { t.db.trzbaQueries.potvrdit(neovereny, t.cas, tr) }
        // jiné dat_prij ověřeného pokusu ne (odmítne i trzba_potvrzeni)
        t.odmitneNekterou(
            listOf(bezPodpisu, "potvrzeni bez prijateho pokusu"),
            "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$overeny', dat_prij = ${t.cas + 1} WHERE id = $tr",
            "trzba",
        )
        t.db.trzbaQueries.potvrdit(overeny, t.cas, tr)
        assertEquals("POTVRZENA", t.stav(tr))
    }

    /** Obejití konfliktní klauzulí a UPSERTem (DO UPDATE) v PRODUKCI. */
    @Test
    fun obejitiOrReplaceAUpsert() = sDb(EetEnvironment.PRODUKCE) { t ->
        val tr = t.trzba()
        val pk = t.prijato(tr, null)
        val set = "stav_eet = 'POTVRZENA', pok = '$pk', dat_prij = ${t.cas}"
        for (k in listOf("UPDATE OR REPLACE", "UPDATE OR IGNORE", "UPDATE OR FAIL", "UPDATE OR ROLLBACK")) {
            t.odmitneSql(bezPodpisu, "$k trzba SET $set WHERE id = $tr", "trzba")
        }
        t.odmitneSql(bezPodpisu, "UPDATE OR REPLACE trzba SET rowid = rowid, $set WHERE id = $tr", "trzba")
        val porad = t.d.dotazString("SELECT porad_cis FROM trzba WHERE id = $tr")!!
        val upsert = t.insert("trzba", t.trzbaRadek(porad)) + " ON CONFLICT (porad_cis) DO UPDATE SET $set"
        t.odmitneSql(bezPodpisu, upsert, "trzba")
        assertEquals("CEKA", t.stav(tr))
    }

    /** Fail-closed: bez db_info (ani PLAYGROUND nejde prokázat) se potvrzení bez ověřeného podpisu odmítne. */
    @Test
    fun bezDbInfoJakoProdukce() = sDb(EetEnvironment.PLAYGROUND) { t ->
        val tr = t.trzba()
        val pk = t.prijato(tr, null)
        // jen pro test: řádek db_info pryč a trzba_potvrzeni (vyžaduje db_info) mimo hru
        t.sql("DROP TRIGGER db_info_nemazat")
        t.sql("DROP TRIGGER trzba_potvrzeni")
        t.sql("DELETE FROM db_info")
        t.odmitne(bezPodpisu, "trzba") { t.db.trzbaQueries.potvrdit(pk, t.cas, tr) }
        assertEquals("CEKA", t.stav(tr))
    }
}
