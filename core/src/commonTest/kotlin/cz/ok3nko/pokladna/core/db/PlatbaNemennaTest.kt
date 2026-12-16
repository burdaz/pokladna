package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `trzba_platba_oprava` (docs/35 kap. 3.5, 12; Q2 A): rozpad platby (castka_hotove, castka_qr) je neměnný ve všech
 * stavech EET a pro každou cestu zápisu (UPDATE s konfliktní klauzulí, UPSERT); ostatní povolené UPDATE tržby (fronta:
 * potvrzení, odmítnutí, znovuzařazení, backoff) fungují dál.
 */
class PlatbaNemennaTest {

    private val platba = "zpusob platby nelze zmenit"

    /** Tržby ve všech stavech: prodej CEKA (kombinovaná), POTVRZENA (QR), ODMITNUTA (hotově), storno CEKA. */
    private fun TestDb.vsechnyStavy(): List<Long> {
        val ceka = trzba(10_000, 4_000, 6_000)
        val potvrzena = trzba(10_000, 0, 10_000)
        potvrd(potvrzena)
        val odmitnuta = trzba(10_000)
        odmitni(odmitnuta)
        val storno = storno(potvrzena, -10_000)
        return listOf(ceka, potvrzena, odmitnuta, storno)
    }

    /** UPSERT tržby s číslem [porad]; s [id] konflikt na id (jinak na porad_cis). */
    private fun TestDb.upsert(porad: String, hotove: Long, qr: Long, id: Long? = null): String {
        val radek = (if (id == null) emptyMap() else mapOf("id" to "$id")) + trzbaRadek(porad, hotove + qr) +
            ("castka_hotove" to "$hotove") + ("castka_qr" to "$qr")
        val cil = if (id == null) "porad_cis" else "id"
        return insert("trzba", radek) +
            " ON CONFLICT ($cil) DO UPDATE SET castka_hotove = excluded.castka_hotove, castka_qr = excluded.castka_qr"
    }

    @Test
    fun updateVeVsechStavech() = sDb { t ->
        val ids = t.vsechnyStavy()
        for (id in ids) {
            val zmeny = listOf(
                "castka_hotove = castka_hotove",
                "castka_qr = castka_qr",
                "castka_hotove = castka_qr, castka_qr = castka_hotove",
                "castka_hotove = celk_trzba, castka_qr = 0",
                "castka_hotove = 0, castka_qr = celk_trzba",
            )
            val prikazy =
                listOf("UPDATE", "UPDATE OR IGNORE", "UPDATE OR REPLACE", "UPDATE OR FAIL", "UPDATE OR ROLLBACK")
            for (z in zmeny) {
                for (pr in prikazy) t.odmitneSql(platba, "$pr trzba SET $z WHERE id = $id", "trzba")
            }
            // spolu s povolenou změnou (backoff) odmítnuto celé
            t.odmitneSql(
                platba,
                "UPDATE trzba SET dalsi_pokus_po = 1, castka_hotove = castka_hotove WHERE id = $id",
                "trzba",
            )
        }
        // hromadně
        t.odmitneSql(platba, "UPDATE trzba SET castka_qr = castka_qr", "trzba")
        assertEquals(
            listOf("CEKA|4000|6000", "POTVRZENA|0|10000", "ODMITNUTA|10000|0", "CEKA|-10000|0"),
            t.d.radky("SELECT stav_eet, castka_hotove, castka_qr FROM trzba ORDER BY id", 3),
        )
    }

    /**
     * UPSERT (INSERT … ON CONFLICT DO UPDATE) na číslo i id existující tržby: vznik projde (číslo POUZITO), DO UPDATE
     * narazí na stráž. Kontrolně bez stráže stejný UPSERT rozpad změní – cesta tedy UPDATE skutečně spouští.
     */
    @Test
    fun upsert() {
        sDb { t ->
            val ids = t.vsechnyStavy().take(3)
            for (id in ids) {
                val porad = t.poradTrzby(id)!!
                t.odmitneSql(platba, t.upsert(porad, 10_000, 0), "trzba")
                t.odmitneSql(platba, t.upsert(porad, 0, 10_000), "trzba")
                // konflikt na id s novým platným číslem (trzba_shoda_cisla projde)
                t.odmitneSql(platba, t.upsert(t.cislo(), 5_000, 5_000, id), "trzba")
            }
        }
        sDb { t ->
            val id = t.trzba(10_000)
            t.sql("DROP TRIGGER trzba_platba_oprava")
            t.sql(t.upsert(t.poradTrzby(id)!!, 3_000, 7_000))
            assertEquals(listOf("3000|7000"), t.d.radky("SELECT castka_hotove, castka_qr FROM trzba", 2))
        }
    }

    /** Fronta dál funguje: backoff, zrušení backoffu kódu 8, odmítnutí, znovuzařazení s auditem, potvrzení. */
    @Test
    fun ostatniZmenyTrzbyFunguji() = sDb { t ->
        val q = t.db.trzbaQueries
        val a = t.trzba(10_000, 2_500, 7_500)
        val b = t.trzba(10_000)
        // backoff a jeho zrušení po kódu 8 (N10)
        q.neuspech(t.cas + 60, a)
        t.ukonci(t.pokus(a), StavPokusu.DOCASNA_CHYBA, kodChyby = 8)
        q.zrusitBackoffKodu8()
        assertEquals(listOf("CEKA|∅"), t.d.radky("SELECT stav_eet, dalsi_pokus_po FROM trzba WHERE id = $a", 2))
        q.neuspech(t.cas + 120, a)
        // odmítnutí labelem (T4), znovuzařazení s auditem, potvrzení
        t.ukonci(t.pokus(b), StavPokusu.ODMITNUTO, kodChyby = 3)
        q.odmitnout(b)
        t.zasahOdmitnuta(t.auditTrzby(b))
        q.znovuZaradit(b)
        t.potvrd(b)
        assertEquals(
            listOf("$a|CEKA|${t.cas + 120}|2500|7500", "$b|POTVRZENA|∅|10000|0"),
            t.d.radky("SELECT id, stav_eet, dalsi_pokus_po, castka_hotove, castka_qr FROM trzba ORDER BY id", 5),
        )
    }
}
