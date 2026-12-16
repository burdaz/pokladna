package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals

/** `certifikat` (docs/16 kap. 4.3; D2, D5, D12/Q2). */
class CertifikatSchemaTest {

    private val chk = "CHECK constraint failed"
    private val prostredi = "certifikat neodpovida prostredi databaze"

    /** Řádek s otiskem [otisk] a aliasem odvozeným z něj (prošel by certifikat_alias_presny, docs/35 kap. 3.7). */
    private fun TestDb.radekSOtiskem(otisk: String) = radekCert("eet-pg-" + otisk.take(16), otisk)

    private fun TestDb.radekCert(alias: String, otisk: String?) =
        certifikatRadek() + ("alias" to lit(alias)) + ("otisk_sha256" to lit(otisk))

    @Test
    fun check() = sDb { t ->
        for (prepis in listOf("der" to "zeroblob(299)", "der" to "zeroblob(8193)", "platny_do" to "1700000000")) {
            t.odmitneSql(chk, t.insert("certifikat", t.certifikatRadek() + prepis), "certifikat")
        }
        for (otisk in listOf("a".repeat(63), "A".repeat(64), "g".repeat(64), "a".repeat(63) + " ")) {
            t.odmitneSql(chk, t.insert("certifikat", t.radekSOtiskem(otisk)), "certifikat")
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
        // stejný otisk16 = stejný alias (certifikat_alias_presny): UNIQUE alias
        val stejnyOtisk16 = "otisk_sha256" to "'0000000000000001${"b".repeat(48)}'"
        t.odmitneSql(
            "UNIQUE constraint failed",
            t.insert("certifikat", t.certifikatRadek("eet-pg-0000000000000001") + stejnyOtisk16),
            "certifikat",
        )
        // UNIQUE otisku samostatně jen bez stráže přesného aliasu (s ní stejný otisk = stejný alias)
        t.sql("DROP TRIGGER certifikat_alias_presny")
        t.odmitneSql(
            "UNIQUE constraint failed",
            t.insert(
                "certifikat",
                t.certifikatRadek(
                    "eet-pg-0000000000000002",
                ) + ("otisk_sha256" to "'0000000000000001${"a".repeat(48)}'"),
            ),
            "certifikat",
        )
    }

    /** docs/35 kap. 3.7: alias = AliasKlice.pro (prefix + prvních 16 znaků otisku), jinak odmítnut (fail-closed). */
    @Test
    fun aliasPresny() {
        val presny = "alias certifikatu neodpovida otisku"
        sDb { t ->
            val otisk = "0123456789abcdef" + "c".repeat(48)
            for (alias in listOf(
                "eet-pg-0123456789abcde",
                "eet-pg-0123456789abcdef0",
                "eet-pg-0123456789ABCDEF",
                "eet-pg-fedcba9876543210",
                "eet-pg-${"c".repeat(16)}",
                "eet-pg-x",
            )) {
                t.odmitneSql(presny, t.insert("certifikat", t.radekCert(alias, otisk)), "certifikat")
            }
            // NULL otisk: přesný alias nejde odvodit (stráž dřív než NOT NULL)
            t.odmitneSql(presny, t.insert("certifikat", t.radekCert("eet-pg-0123456789abcdef", null)), "certifikat")
            t.vloz("certifikat", t.radekCert("eet-pg-0123456789abcdef", otisk))
            assertEquals(1L, t.pocet("certifikat"))
        }
        sDb(EetEnvironment.PRODUKCE) { t ->
            val otisk = "fedcba9876543210" + "d".repeat(48)
            t.odmitneSql(presny, t.insert("certifikat", t.radekCert("eet-prod-fedcba987654321", otisk)), "certifikat")
            t.vloz("certifikat", t.radekCert("eet-prod-fedcba9876543210", otisk))
            assertEquals(1L, t.pocet("certifikat"))
        }
    }

    /**
     * docs/35 kap. 3.7 (op Z6): trigger se shoduje s [AliasKlice.pro] pro obě prostředí; alias s přívěskem (mezera,
     * NUL, nový řádek), velkým prefixem, otiskem16 jiného certifikátu (i prvních 15 znaků shodných) nebo z konce
     * otisku se odmítne. Velký prefix odmítne i certifikat_prostredi – stačí kterákoli stráž.
     */
    @Test
    fun aliasPodleAliasKlice() {
        val presny = "alias certifikatu neodpovida otisku"
        val otisky =
            listOf(
                "0".repeat(64),
                "f".repeat(64),
                "0123456789abcdef".repeat(4),
                "fedcba98765432100123456789abcdef".repeat(2),
            )
        for (p in EetEnvironment.entries) {
            sDb(p) { t ->
                for (otisk in otisky) {
                    val alias = AliasKlice.pro(p, otisk)
                    val cizi = otisky.first { it.take(16) != otisk.take(16) }
                    for (spatny in listOf(
                        "$alias ",
                        " $alias",
                        "$alias\n",
                        alias.uppercase(),
                        alias.dropLast(1) + "x",
                        alias.substringBeforeLast('-') + "-" + otisk.takeLast(16),
                        alias.substringBeforeLast('-') + "-" + cizi.take(16),
                        alias.substringBeforeLast('-') + "-" + otisk.take(15) + (if (otisk[15] == '0') "1" else "0"),
                    )) {
                        if (spatny == alias) continue
                        t.odmitneNekterou(
                            listOf(presny, prostredi),
                            t.insert("certifikat", t.radekCert(spatny, otisk)),
                            "certifikat",
                        )
                    }
                    t.odmitneSql(
                        presny,
                        t.insert("certifikat", t.radekCert(alias, otisk) + ("alias" to "${lit(alias)} || char(0)")),
                        "certifikat",
                    )
                    t.vloz("certifikat", t.radekCert(alias, otisk))
                }
                assertEquals(
                    otisky.map { AliasKlice.pro(p, it) },
                    t.d.radky("SELECT alias FROM certifikat ORDER BY id", 1),
                )
            }
        }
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

    /**
     * D12 (Q2): alias jiného prostředí, alias instalace a DB bez db_info se odmítnou. Alias, který neodpovídá ani
     * tvaru otisku, odmítne i certifikat_alias_presny – pořadí triggerů SQLite nezaručuje.
     */
    @Test
    fun aliasPodleProstredi() {
        sDb { t ->
            val prod = t.certifikatRadek("eet-prod-0000000000000001")
            t.odmitneSql(prostredi, t.insert("certifikat", prod), "certifikat")
            for (alias in listOf("eet-instalace-pg-x", "eet-x", "eetpg-1", "EET-PG-1")) {
                t.odmitneNekterou(
                    listOf(prostredi, "alias certifikatu neodpovida otisku"),
                    t.insert("certifikat", t.certifikatRadek(alias)),
                    "certifikat",
                )
            }
            t.certifikat("eet-pg-0000000000000001")
        }
        sDb(EetEnvironment.PRODUKCE) { t ->
            t.odmitneSql(prostredi, t.insert("certifikat", t.certifikatRadek("eet-pg-0000000000000001")), "certifikat")
            t.odmitneNekterou(
                listOf(prostredi, "alias certifikatu neodpovida otisku"),
                t.insert("certifikat", t.certifikatRadek("eet-instalace-prod-x")),
                "certifikat",
            )
            t.certifikat("eet-prod-0000000000000001")
        }
        sDbBezDbInfo { t ->
            for (alias in listOf("eet-pg-0000000000000001", "eet-prod-0000000000000001")) {
                t.odmitneSql(prostredi, t.insert("certifikat", t.certifikatRadek(alias)), "certifikat")
            }
        }
    }
}
