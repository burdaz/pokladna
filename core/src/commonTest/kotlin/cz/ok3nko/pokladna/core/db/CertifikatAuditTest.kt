package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * docs/31 kap. 5.2, 5.5 a 14 (autor schválil PR 4 15. 12. 2026): aktivace certifikátu jen s auditem
 * (`certifikat_aktivace_audit`), certifikát vzniká neaktivní (`certifikat_vznik_neaktivni`) a tvar detailu
 * `CERTIFIKAT_IMPORT` / `CERTIFIKAT_AKTIVACE` (`udalost_certifikat_detail`).
 */
class CertifikatAuditTest {

    private val bezAuditu = "aktivace certifikatu bez auditu"
    private val neaktivni = "certifikat vznika jen neaktivni"
    private val neplatny = "audit certifikatu: neplatny detail"
    private val otisk = "0123456789abcdef"

    private fun TestDb.aktivace(detail: String?) =
        db.udalostQueries.zapsat(cas, TypUdalosti.CERTIFIKAT_AKTIVACE, detail)

    private fun TestDb.import(detail: String?) = db.udalostQueries.zapsat(cas, TypUdalosti.CERTIFIKAT_IMPORT, detail)

    private fun TestDb.aktivni() = d.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1")

    private fun aktivuj(id: Long) = "UPDATE certifikat SET aktivni = 1 WHERE id = $id AND aktivni = 0"

    /** Aktivace bez auditu, s auditem jiného id, jiného typu nebo ne posledním se odmítne. */
    @Test
    fun aktivaceJenSAuditem() = sDb { t ->
        // 11 certifikátů: audit 'id=11;' nesmí aktivovat id 1 (prefix s ';')
        val c = (1..11).map { t.certifikat(aktivni = false) }
        val prvni = c.first()
        val jedenacty = c.last()
        assertEquals(11L, jedenacty)
        t.odmitneSql(bezAuditu, aktivuj(prvni), "certifikat")
        // audit jiného id
        t.aktivace("id=$jedenacty;predchozi=-;zmena=NOVY;pokus=0")
        t.odmitneSql(bezAuditu, aktivuj(prvni), "certifikat")
        // audit importu se stejným id
        t.import("id=$prvni;otisk=$otisk;zdroj=ROOT;potvrzeno=-")
        t.odmitneSql(bezAuditu, aktivuj(prvni), "certifikat")
        // audit aktivace správného id, ale není poslední
        t.aktivace("id=$prvni;predchozi=-;zmena=NOVY;pokus=0")
        t.udalost(TypUdalosti.MIGRACE)
        t.odmitneSql(bezAuditu, aktivuj(prvni), "certifikat")
        assertEquals(null, t.aktivni())
        // správně (pořadí docs/31 kap. 5.2: audit, pak aktivovat)
        t.aktivace("id=$prvni;predchozi=-;zmena=NOVY;pokus=0")
        t.sql(aktivuj(prvni))
        assertEquals(prvni, t.aktivni())
        // výměna: deaktivace audit nepotřebuje, aktivace dalšího ano
        t.sql("UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1")
        t.odmitneSql(bezAuditu, aktivuj(jedenacty), "certifikat")
        t.aktivace("id=$jedenacty;predchozi=$prvni;zmena=NOVY;pokus=0")
        t.sql(aktivuj(jedenacty))
        assertEquals(jedenacty, t.aktivni())
    }

    /** Obejití přes konfliktní klauzule, UPSERT a vznik rovnou aktivní. */
    @Test
    fun obejitiOrReplaceUpsertAVznik() = sDb { t ->
        val a = t.certifikat(aktivni = false)
        for (k in listOf("UPDATE", "UPDATE OR REPLACE", "UPDATE OR IGNORE", "UPDATE OR FAIL", "UPDATE OR ROLLBACK")) {
            t.odmitneSql(bezAuditu, "$k certifikat SET aktivni = 1 WHERE id = $a", "certifikat")
        }
        t.odmitneSql(
            bezAuditu,
            "UPDATE OR REPLACE certifikat SET rowid = rowid, aktivni = 1 WHERE id = $a",
            "certifikat",
        )
        val alias = t.d.dotazString("SELECT alias FROM certifikat WHERE id = $a")!!
        val upsert = t.insert("certifikat", t.certifikatRadek(alias)) + " ON CONFLICT (alias) DO UPDATE SET aktivni = 1"
        t.odmitneSql(bezAuditu, upsert, "certifikat")
        // vznik rovnou aktivní ani s auditem posledního id (id nového řádku v BEFORE INSERT není známé)
        t.aktivace("id=$a;predchozi=-;zmena=NOVY;pokus=0")
        for (k in listOf("INSERT", "INSERT OR REPLACE", "INSERT OR IGNORE", "REPLACE")) {
            t.odmitneSql(neaktivni, t.insert("certifikat", t.certifikatRadek(aktivni = true), k), "certifikat")
            t.odmitneSql(
                neaktivni,
                t.insert("certifikat", t.certifikatRadek() + ("aktivni" to "NULL"), k),
                "certifikat",
            )
        }
        val idNovy = t.d.dotazLong("SELECT max(id) FROM certifikat")!! + 1
        t.aktivace("id=$a;predchozi=-;zmena=NOVY;pokus=0")
        t.odmitneSql(
            neaktivni,
            t.insert("certifikat", mapOf("id" to "$idNovy") + t.certifikatRadek(aktivni = true)),
            "certifikat",
        )
        assertEquals(null, t.aktivni())
    }

    /**
     * UPDATE OR REPLACE s platným auditem, když je aktivní jiný certifikát: REPLACE by smazal konfliktní aktivní
     * řádek (index certifikat_jeden_aktivni) – odmítne ho certifikat_nemazat, oba řádky zůstanou beze změny.
     */
    @Test
    fun orReplaceSAuditemPriJinemAktivnim() = sDb { t ->
        val a = t.certifikat(aktivni = true)
        val b = t.certifikat(aktivni = false)
        t.aktivace(t.auditAktivace(b))
        t.odmitneNekterou(
            listOf("certifikat nelze smazat", "UNIQUE constraint failed"),
            "UPDATE OR REPLACE certifikat SET aktivni = 1 WHERE id = $b",
            "certifikat",
        )
        assertEquals(listOf("$a|1", "$b|0"), t.d.radky("SELECT id, aktivni FROM certifikat ORDER BY id", 2))
    }

    /**
     * Řez 'pokus=' u AKTIVACE a opakovaného IMPORTu nesmí mířit nad poslední pokus (udalost_certifikat_rez,
     * nevyměnitelný; bezpecak VYSOKÉ): max + 1 a 10^17 selžou, max a 0 projdou; nový import řez nemá.
     */
    @Test
    fun rezNejvysPoslednimPokusem() = sDb { t ->
        val rez = "audit certifikatu: rez nad poslednim pokusem"
        val a = t.certifikat(aktivni = false)
        // bez pokusů: max = 0
        t.odmitne(rez, "udalost") { t.aktivace("id=$a;predchozi=-;zmena=NOVY;pokus=1") }
        t.aktivace("id=$a;predchozi=-;zmena=NOVY;pokus=0")
        // s pokusy (certPokusu = aktivní certifikát, aktivace s auditem)
        val tr = t.trzba()
        t.ukonci(t.pokus(tr), StavPokusu.DOCASNA_CHYBA)
        t.pokus(tr)
        val max = t.d.dotazLong("SELECT max(id) FROM pokus_odeslani")!!
        val e17 = "1" + "0".repeat(17)
        for (n in listOf("${max + 1}", e17)) {
            t.odmitne(rez, "udalost") { t.aktivace("id=$a;predchozi=-;zmena=ZNOVU;pokus=$n") }
            t.odmitne(rez, "udalost") { t.import("id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=$n") }
        }
        for (n in listOf("$max", "0")) {
            t.aktivace("id=$a;predchozi=-;zmena=ZNOVU;pokus=$n")
            t.import("id=$a;otisk=$otisk;opakovany=1;klic=EXISTOVAL;pokus=$n")
        }
        t.import("id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=-")
        // i kdyby tvar detailu (vyměnitelný trigger) chyběl, řez bez 'pokus=' ani s cizím číslem neprojde
        t.sql("DROP TRIGGER udalost_certifikat_detail")
        t.odmitne(rez, "udalost") { t.aktivace("id=$a") }
        t.odmitne(rez, "udalost") { t.aktivace(null) }
        t.odmitne(rez, "udalost") { t.aktivace("id=$a;pokus=${max + 1};x") }
        t.odmitne(rez, "udalost") { t.import("id=$a;opakovany=1;pokus=$e17") }
    }

    /** Všechny tvary z docs/31 kap. 5.5 projdou. */
    @Test
    fun platneTvary() = sDb { t ->
        val a = t.certifikat(aktivni = false)
        val b = t.certifikat(aktivni = false)
        val n18 = "9".repeat(18)
        // pokus s id 9×18, aby řez s 18 číslicemi nemířil nad poslední pokus (udalost_certifikat_rez)
        t.vloz("pokus_odeslani", t.pokusRadek(t.trzba()) + ("id" to n18))
        val odUdalosti = t.maxId("udalost")
        val importy = listOf("ROOT", "SUBCA", "AKI", "ZNAK_TESTU").map { "id=$a;otisk=$otisk;zdroj=$it;potvrzeno=-" } +
            listOf(
                "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=OID_NEZNAME",
                "id=$a;otisk=$otisk;zdroj=AKI;potvrzeno=EIC_JINY_NEZ_POKLADNA,EIC_FRONTA_JINY",
                "id=$a;otisk=$otisk;zdroj=SUBCA;potvrzeno=BRZY_KONCI,VYDAVATEL_PG_NEZNAMY,OID_NEZNAME," +
                    "EIC_FRONTA_JINY,EIC_JINY_NEZ_POKLADNA",
                "id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=0",
                "id=$a;otisk=$otisk;opakovany=1;klic=EXISTOVAL;pokus=$n18",
            )
        val aktivace = listOf(
            "id=$a;predchozi=-;zmena=NOVY;pokus=0",
            "id=$a;predchozi=$b;zmena=ZNOVU;pokus=17",
            "id=$b;predchozi=$a;zmena=NOVY;pokus=$n18",
        )
        for (d in importy) t.import(d)
        for (d in aktivace) t.aktivace(d)
        assertEquals(
            importy + aktivace,
            t.d.radky("SELECT detail FROM udalost WHERE typ LIKE 'CERTIFIKAT_%' AND id > $odUdalosti ORDER BY id", 1),
        )
        // jiné typy událostí trigger neřeší
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.MIGRACE, "id=x;cokoli")
    }

    /** Špatné tvary, neexistující certifikát, NUL, ne-ASCII a délka se odmítnou. */
    @Test
    fun neplatneTvary() = sDb { t ->
        val a = t.certifikat(aktivni = false)
        val b = t.certifikat(aktivni = false)
        // jen tvar (udalost_certifikat_detail); horní mez řezu testuje rezNejvysPoslednimPokusem – jinak by u tvarů
        // s velkým 'pokus=' záleželo na pořadí triggerů
        t.sql("DROP TRIGGER udalost_certifikat_rez")
        val importy = listOf(
            null,
            "",
            "id=$a",
            "id=999;otisk=$otisk;zdroj=ROOT;potvrzeno=-", // neexistující certifikát
            "id=0$a;otisk=$otisk;zdroj=ROOT;potvrzeno=-", // úvodní nula
            "id=;otisk=$otisk;zdroj=ROOT;potvrzeno=-",
            "id=$a;otisk=${otisk.uppercase()};zdroj=ROOT;potvrzeno=-",
            "id=$a;otisk=${otisk.drop(1)};zdroj=ROOT;potvrzeno=-",
            "id=$a;otisk=${otisk}0;zdroj=ROOT;potvrzeno=-",
            "id=$a;otisk=${otisk.replace('a', 'g')};zdroj=ROOT;potvrzeno=-",
            "id=$a;otisk=$otisk;zdroj=JINY;potvrzeno=-",
            "id=$a;otisk=$otisk;zdroj=root;potvrzeno=-",
            "id=$a;otisk=$otisk;zdroj=ROOT",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=JINE",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=OID_NEZNAME,",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=,OID_NEZNAME",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=OID_NEZNAME,,BRZY_KONCI",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=OID_NEZNAME,OID_NEZNAME",
            // duplicita s jiným názvem mezi (replace bez překryvu ji neodhalí – kontrola délky ano)
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=OID_NEZNAME,BRZY_KONCI,OID_NEZNAME",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=BRZY_KONCI,OID_NEZNAME,EIC_FRONTA_JINY,BRZY_KONCI",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=OID_NEZNAMEBRZY_KONCI",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=-;eic=CZ00000019",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=--",
            "id=$a;otisk=$otisk;potvrzeno=-;zdroj=ROOT",
            "id=$a;zdroj=ROOT;otisk=$otisk;potvrzeno=-",
            "id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN",
            "id=$a;otisk=$otisk;opakovany=1;klic=JINY;pokus=0",
            "id=$a;otisk=$otisk;opakovany=2;klic=OBNOVEN;pokus=0",
            "id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=",
            "id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=-1",
            "id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=01",
            "id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=${"9".repeat(19)}",
            "id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=1;x",
            "id=$a;otisk=$otisk;opakovany=1;pokus=1;klic=OBNOVEN",
            "id=$a;predchozi=-;zmena=NOVY;pokus=0", // tvar aktivace u importu
            " id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=-",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=- ",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=" + "OID_NEZNAME,".repeat(20) + "BRZY_KONCI", // příliš dlouhý
        )
        for (d in importy) t.odmitne(neplatny, "udalost") { t.import(d) }
        val aktivace = listOf(
            null,
            "",
            "id=$a;predchozi=-;zmena=NOVY",
            "id=$a;predchozi=$a;zmena=NOVY;pokus=0", // předchozí = týž certifikát
            "id=$a;predchozi=999;zmena=NOVY;pokus=0", // neexistující předchozí
            "id=$a;predchozi=0$b;zmena=NOVY;pokus=0",
            "id=$a;predchozi=;zmena=NOVY;pokus=0",
            "id=$a;predchozi=-;zmena=KLIC_OBNOVEN;pokus=0",
            "id=$a;predchozi=-;zmena=novy;pokus=0",
            "id=$a;predchozi=-;zmena=NOVY;pokus=00",
            "id=$a;predchozi=-;zmena=NOVY;pokus=+1",
            "id=$a;predchozi=-;zmena=NOVY;pokus=1;x",
            "id=$a;zmena=NOVY;predchozi=-;pokus=0",
            "id=$a;predchozi=-;pokus=0;zmena=NOVY",
            "id=999;predchozi=-;zmena=NOVY;pokus=0",
            "id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=-", // tvar importu u aktivace
        )
        for (d in aktivace) t.odmitne(neplatny, "udalost") { t.aktivace(d) }
        // NUL a ne-ASCII přes SQL char() (vázaný parametr by NUL mohl zkrátit)
        for ((typ, sqlDetail) in listOf(
            "CERTIFIKAT_IMPORT" to "'id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=-' || char(0) || 'CZ00000019'",
            "CERTIFIKAT_IMPORT" to "'id=$a' || char(0) || ';otisk=$otisk;zdroj=ROOT;potvrzeno=-'",
            "CERTIFIKAT_IMPORT" to "'id=$a;otisk=$otisk;opakovany=1;klic=OBNOVEN;pokus=0' || char(0)",
            "CERTIFIKAT_AKTIVACE" to "'id=$a;predchozi=-;zmena=NOVY;pokus=0' || char(0) || 'x'",
            "CERTIFIKAT_AKTIVACE" to "'id=$a;predchozi=-;zmena=NOVY;pokus=0' || char(269)",
            "CERTIFIKAT_IMPORT" to "'id=$a;otisk=$otisk;zdroj=ROOT;potvrzeno=-' || char(160)",
        )) {
            t.odmitneSql(
                neplatny,
                "INSERT INTO udalost (cas, typ, detail) VALUES (${t.cas}, '$typ', $sqlDetail)",
                "udalost",
            )
        }
        // OR REPLACE / OR IGNORE trigger neobejde
        for (k in listOf("INSERT OR REPLACE", "INSERT OR IGNORE", "REPLACE")) {
            t.odmitneSql(
                neplatny,
                "$k INTO udalost (cas, typ, detail) VALUES (1, 'CERTIFIKAT_AKTIVACE', 'id=$a;x')",
                "udalost",
            )
        }
        assertEquals(0L, t.pocet("udalost"))
    }
}
