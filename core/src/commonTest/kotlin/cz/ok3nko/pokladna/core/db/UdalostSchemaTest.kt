package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals

/** `udalost` je jen pro připis (docs/16 kap. 4.3). */
class UdalostSchemaTest {

    @Test
    fun appendOnly() = sDb { t ->
        val a = t.udalost(TypUdalosti.BLOKACE)
        t.udalost(TypUdalosti.ZASAH_BLOKACE)
        t.odmitneSql("typ udalosti mimo vycet", "INSERT INTO udalost (cas, typ) VALUES (1, 'migrace')", "udalost")
        t.odmitneSql("NOT NULL constraint failed", "INSERT INTO udalost (cas, typ) VALUES (NULL, 'MIGRACE')", "udalost")
        val msg = "udalost je jen pro pripis"
        for (sql in listOf("detail = 'x'", "typ = typ", "cas = cas", "id = 99", "rowid = 99")) {
            t.odmitneSql(msg, "UPDATE udalost SET $sql WHERE id = $a", "udalost")
        }
        t.odmitneSql(msg, "DELETE FROM udalost WHERE id = $a", "udalost")
        t.odmitneSql(msg, "DELETE FROM udalost", "udalost")
        assertEquals(2L, t.pocet("udalost"))
        // typ mimo výčet ani UPDATE (udalost_typ_u; reaguje i append-only)
        t.odmitneNekterou(listOf(msg, "typ udalosti mimo vycet"), "UPDATE udalost SET typ = 'JINY'", "udalost")
    }

    /**
     * Rozhodnutí autora 16. 12. 2026 (varianta A, docs/32 kap. 5.6): audit po nápravě neshody otisku má vlastní typ
     * NESHODA_SCHEMATU. Výčet v udalost_typ_i/_u ho přijme (s detailem i bez), podobné neznámé typy dál odmítne.
     */
    @Test
    fun neshodaSchematuVeVyctu() = sDb { t ->
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.NESHODA_SCHEMATU, "rozdilu=2;zjisteno=7")
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.NESHODA_SCHEMATU, null)
        assertEquals(2L, t.pocet("udalost", "typ = 'NESHODA_SCHEMATU'"))
        val mimo = "typ udalosti mimo vycet"
        for (typ in listOf("'NESHODA'", "'neshoda_schematu'", "'NESHODA_SCHEMATU '", "'JINY'", "NULL")) {
            t.odmitneSql(mimo, "INSERT INTO udalost (cas, typ) VALUES (1, $typ)", "udalost")
        }
        // UPDATE (udalost_typ_u) bez append-only: nový typ projde, neznámý ne
        t.sql("DROP TRIGGER udalost_append_only_u")
        t.sql("UPDATE udalost SET typ = 'NESHODA_SCHEMATU' WHERE typ = 'NESHODA_SCHEMATU'")
        t.odmitneSql(mimo, "UPDATE udalost SET typ = 'NESHODA'", "udalost")
        assertEquals(2L, t.pocet("udalost", "typ = 'NESHODA_SCHEMATU'"))
    }

    private val neplatny = "overeni spojeni: neplatny detail"
    private val uuid = "0123abcd-4567-89ef-0123-456789abcdef"

    private fun TestDb.overeni(detail: String?) = db.udalostQueries.zapsat(cas, TypUdalosti.OVERENI_SPOJENI, detail)

    /**
     * O12 B (docs/16 kap. 13): detail OVERENI_SPOJENI jen v pevném tvaru, certifikát z téže DB; kod povinný jen u OK,
     * ODMITNUTO a DOCASNA_CHYBA, kod=0 právě u OK (review op 7).
     */
    @Test
    fun overeniSpojeniPlatne() = sDb { t ->
        val c = t.certifikat(aktivni = false)
        val bezKodu = listOf("NEDORUCENO", "NEPLATNA_ODPOVED", "PRERUSENO", "LOKALNI_CHYBA", "PROSTREDI")
        val platne = bezKodu.map { "vysledek=$it;cert=$c" } + bezKodu.map { "vysledek=$it;kod=-1;cert=$c" } + listOf(
            "vysledek=OK;kod=0;cert=$c",
            "vysledek=OK;kod=0;cert=$c;uuid=$uuid",
            "vysledek=ODMITNUTO;kod=3;cert=$c;uuid=$uuid",
            "vysledek=DOCASNA_CHYBA;kod=-1;cert=$c",
            "vysledek=DOCASNA_CHYBA;kod=-999;cert=$c",
            "vysledek=DOCASNA_CHYBA;kod=8;cert=$c",
            "vysledek=ODMITNUTO;kod=999;cert=$c",
            "vysledek=PROSTREDI;cert=$c;uuid=$uuid",
            "vysledek=NEPLATNA_ODPOVED;kod=3;cert=$c;uuid=$uuid",
        )
        for (d in platne) t.overeni(d)
        assertEquals(platne, t.d.radky("SELECT detail FROM udalost WHERE typ = 'OVERENI_SPOJENI' ORDER BY id", 1))
    }

    @Test
    fun overeniSpojeniNeplatne() = sDb { t ->
        val c = t.certifikat(aktivni = false)
        val neplatne = listOf(
            null,
            "",
            "vysledek=OK;kod=0;cert=9999", // neexistující certifikát
            "vysledek=OK;kod=0;cert=0$c", // úvodní nula
            "vysledek=OK;kod=0", // chybějící klíč
            "vysledek=OK;cert=$c",
            "kod=0;cert=$c",
            "vysledek=;kod=0;cert=$c",
            "vysledek=PRIJATO;kod=0;cert=$c", // mimo výčet výsledku
            "vysledek=PROBIHA;kod=0;cert=$c",
            "vysledek=ok;kod=0;cert=$c",
            "Vysledek=OK;kod=0;cert=$c",
            // tvar kódu (u výsledku, který nenulový kód připouští)
            "vysledek=ODMITNUTO;kod=1000;cert=$c", // kód nejvýš 3 číslice
            "vysledek=ODMITNUTO;kod=+1;cert=$c",
            "vysledek=ODMITNUTO;kod=;cert=$c",
            "vysledek=ODMITNUTO;kod=--1;cert=$c",
            "vysledek=ODMITNUTO;kod=1-;cert=$c",
            // OK jen s kódem 0 (kód 0 = jen diagnostika, O12)
            "vysledek=OK;kod=1;cert=$c",
            "vysledek=OK;kod=-1;cert=$c",
            "vysledek=OK;kod=8;cert=$c;uuid=$uuid",
            "vysledek=OK;kod=00;cert=$c",
            "vysledek=OK;kod=-0;cert=$c",
            // kod povinný u OK, ODMITNUTO a DOCASNA_CHYBA; kod=0 jen u OK (review op 7)
            "vysledek=ODMITNUTO;cert=$c",
            "vysledek=DOCASNA_CHYBA;cert=$c;uuid=$uuid",
            "vysledek=ODMITNUTO;kod=0;cert=$c",
            "vysledek=DOCASNA_CHYBA;kod=0;cert=$c",
            "vysledek=PROSTREDI;kod=0;cert=$c",
            "vysledek=NEDORUCENO;kod=0;cert=$c",
            "vysledek=NEDORUCENO;kod=-0;cert=$c",
            "vysledek=NEDORUCENO;kod=01;cert=$c",
            // NUL a ne-ASCII (review bz 1) – přes SQL níže
            "vysledek=OK;cert=$c;kod=0", // pořadí klíčů
            "vysledek=OK;kod=0;uuid=$uuid;cert=$c",
            "vysledek=OK;kod=0;cert=$c;x=1", // cizí klíč / znaky
            "vysledek=OK;kod=0;cert=$c@",
            "vysledek=OK;kod=0;cert=$c;uuid=$uuid;eic=CZ00000019",
            "vysledek=OK;kod=0;cert=$c;uuid=${uuid.uppercase()}", // jen malé hex
            "vysledek=OK;kod=0;cert=$c;uuid=${uuid.replace('-', 'x')}",
            "vysledek=OK;kod=0;cert=$c;uuid=${uuid.drop(1)}",
            "vysledek=OK;kod=0;cert=$c;uuid=${uuid}0",
            "vysledek=OK;kod=0;cert=$c;uuid=${uuid.replace("0123abcd-", "0123abcd4")}",
            "vysledek=OK;kod=0;cert=$c;uuid=${uuid.replace('a', 'g')}",
            "vysledek=OK;kod=0;cert=$c;uuid=",
            "vysledek=OK;kod=0;cert=$c;uuid=$uuid" + "a".repeat(100), // příliš dlouhý
            " vysledek=OK;kod=0;cert=$c",
            "vysledek=OK;kod=0;cert=$c ",
        )
        for (d in neplatne) t.odmitne(neplatny, "udalost") { t.overeni(d) }
        // NUL za uuid, za cert, za kódem a ne-ASCII (SQL char(), aby se NUL nezkrátil při vázání parametru)
        for (sqlDetail in listOf(
            "'vysledek=OK;kod=0;cert=$c;uuid=$uuid' || char(0) || 'CZ00000019 POK text FS'",
            "'vysledek=OK;kod=0;cert=$c' || char(0) || ';eic=CZ00000019'",
            "'vysledek=OK;kod=0' || char(0) || 'x;cert=$c'",
            "'vysledek=NEDORUCENO;cert=$c' || char(0)",
            "'vysledek=OK;kod=0;cert=$c;uuid=$uuid' || char(160)",
            "'vysledek=OK;kod=0;cert=$c' || char(269)",
        )) {
            t.odmitneSql(
                neplatny,
                "INSERT INTO udalost (cas, typ, detail) VALUES (${t.cas}, 'OVERENI_SPOJENI', $sqlDetail)",
                "udalost",
            )
        }
        assertEquals(0L, t.pocet("udalost"))
    }

    /** O12: ověřovací zpráva v DB JEN_OVERENI nesahá na řadu, čísla, tržby ani pokusy. */
    @Test
    fun overeniSpojeniVJenOvereni() = sDb(rezim = RezimDb.JEN_OVERENI) { t ->
        val c = t.certifikat(aktivni = true)
        val evidence = listOf("ciselna_rada", "cislo_dokladu", "trzba", "pokus_odeslani", "varovani")
        val pred = evidence.map { t.tabulka(it) }
        t.overeni("vysledek=OK;kod=0;cert=$c;uuid=$uuid")
        t.overeni("vysledek=PROSTREDI;cert=$c")
        assertEquals(pred, evidence.map { t.tabulka(it) })
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L), evidence.map { t.pocet(it) })
        assertEquals(2L, t.pocet("udalost", "typ = 'OVERENI_SPOJENI'"))
    }
}
