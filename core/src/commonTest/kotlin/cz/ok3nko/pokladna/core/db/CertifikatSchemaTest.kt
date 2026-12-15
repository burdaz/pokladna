package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals

/** `certifikat` (docs/16 kap. 4.3; D2, D5, D12/Q2). */
class CertifikatSchemaTest {

    private val chk = "CHECK constraint failed"
    private val prostredi = "certifikat neodpovida prostredi databaze"

    @Test
    fun check() = sDb { t ->
        for (prepis in listOf(
            "der" to "zeroblob(299)",
            "der" to "zeroblob(8193)",
            "otisk_sha256" to "'${"a".repeat(63)}'",
            "otisk_sha256" to "'${"A".repeat(64)}'",
            "otisk_sha256" to "'${"g".repeat(64)}'",
            "otisk_sha256" to "'${"a".repeat(63)} '",
            "platny_do" to "1700000000",
        )) {
            t.odmitneSql(chk, t.insert("certifikat", t.certifikatRadek() + prepis), "certifikat")
        }
        // aktivni mimo 0/1: vznik jen neaktivní (certifikat_vznik_neaktivni) i CHECK – pořadí není dané
        t.odmitneNekterou(
            listOf(chk, "certifikat vznika jen neaktivni"),
            t.insert("certifikat", t.certifikatRadek() + ("aktivni" to "2")),
            "certifikat",
        )
        t.vloz("certifikat", t.certifikatRadek() + ("der" to "zeroblob(300)"))
        t.vloz("certifikat", t.certifikatRadek() + ("der" to "zeroblob(8192)"))
        assertEquals(2L, t.pocet("certifikat"))
    }

    @Test
    fun unikatnost() = sDb { t ->
        t.certifikat("eet-pg-0000000000000001")
        val jinyOtisk = "otisk_sha256" to "'${"b".repeat(64)}'"
        t.odmitneSql(
            "UNIQUE constraint failed",
            t.insert(
                "certifikat",
                t.certifikatRadek("eet-pg-0000000000000001") + jinyOtisk,
            ),
            "certifikat",
        )
        t.odmitneSql(
            "UNIQUE constraint failed",
            t.insert(
                "certifikat",
                t.certifikatRadek(
                    "eet-pg-0000000000000002",
                ) + ("otisk_sha256" to "'${"a".repeat(48)}0000000000000001'"),
            ),
            "certifikat",
        )
    }

    @Test
    fun jedenAktivni() = sDb { t ->
        val a = t.certifikat(aktivni = true)
        val b = t.certifikat(aktivni = false)
        // aktivní nevzniká nikdy (docs/31 kap. 5.2), aktivace jen s auditem (certifikat_aktivace_audit)
        t.odmitneSql(
            "certifikat vznika jen neaktivni",
            t.insert("certifikat", t.certifikatRadek(aktivni = true)),
            "certifikat",
        )
        t.odmitneSql("aktivace certifikatu bez auditu", "UPDATE certifikat SET aktivni = 1 WHERE id = $b", "certifikat")
        // s auditem pro b, ale a je pořád aktivní → index certifikat_jeden_aktivni
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.CERTIFIKAT_AKTIVACE, t.auditAktivace(b))
        t.odmitneSql("UNIQUE constraint failed", "UPDATE certifikat SET aktivni = 1 WHERE id = $b", "certifikat")
        t.sql("UPDATE certifikat SET aktivni = 0 WHERE id = $a")
        t.sql("UPDATE certifikat SET aktivni = 1 WHERE id = $b")
        assertEquals(b, t.d.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1"))
    }

    @Test
    fun nemenny() = sDb { t ->
        val c = t.certifikat()
        for (s in listOf(
            "alias", "der", "otisk_sha256", "subjekt", "eic", "vydavatel", "vydavatel_aki", "root_otisk",
            "politika_oid", "platny_od", "platny_do", "importovan",
        )) {
            t.odmitneSql("certifikat je nemenny", "UPDATE certifikat SET $s = $s WHERE id = $c", "certifikat")
        }
        t.odmitneSql("id certifikatu je nemenne", "UPDATE certifikat SET id = 99 WHERE id = $c", "certifikat")
        t.odmitneSql("id certifikatu je nemenne", "UPDATE certifikat SET rowid = 99 WHERE id = $c", "certifikat")
        t.odmitneSql("id certifikatu je nemenne", "UPDATE certifikat SET _rowid_ = 99 WHERE id = $c", "certifikat")
        t.odmitneSql("id certifikatu je nemenne", "UPDATE certifikat SET oid = 99 WHERE id = $c", "certifikat")
        t.odmitneSql("certifikat nelze smazat", "DELETE FROM certifikat WHERE id = $c", "certifikat")
        t.odmitneSql("certifikat nelze smazat", "DELETE FROM certifikat", "certifikat")
    }

    /** D12 (Q2): alias jiného prostředí, alias instalace a DB bez db_info se odmítnou. */
    @Test
    fun aliasPodleProstredi() {
        sDb { t ->
            for (alias in listOf("eet-prod-0000000000000001", "eet-instalace-pg-x", "eet-x", "eetpg-1", "EET-PG-1")) {
                t.odmitneSql(prostredi, t.insert("certifikat", t.certifikatRadek(alias)), "certifikat")
            }
            t.certifikat("eet-pg-0000000000000001")
        }
        sDb(EetEnvironment.PRODUKCE) { t ->
            for (alias in listOf("eet-pg-0000000000000001", "eet-instalace-prod-x")) {
                t.odmitneSql(prostredi, t.insert("certifikat", t.certifikatRadek(alias)), "certifikat")
            }
            t.certifikat("eet-prod-0000000000000001")
        }
        sDbBezDbInfo { t ->
            for (alias in listOf("eet-pg-0000000000000001", "eet-prod-0000000000000001")) {
                t.odmitneSql(prostredi, t.insert("certifikat", t.certifikatRadek(alias)), "certifikat")
            }
        }
    }
}
