package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Migrace se snímkem (docs/22 kap. 7, 11 `MigraceTest`); na [FALESNA_VERZE] jen testovacím DDL. */
class MigraceTest {
    private val s = SouborDb(EetEnvironment.PLAYGROUND)
    private val falesna = hakyFalesneMigrace()

    @Test
    fun migraceSeSnimkem() = sCore { adresar ->
        pripravDb(adresar) { t -> t.trzba() }
        val pred = platforma.cti(cesta(adresar, s.nazev))
        val c = Otevirac(adresar).ok(haky = falesna)
        val snimek = s.snimek(VERZE_KODU, 1).nazev
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.Migrace(VERZE_KODU, FALESNA_VERZE, snimek)),
            c.upozorneni.value,
        )
        assertEquals(FALESNA_VERZE, c.driver.userVersion())
        assertEquals(
            "z=$VERZE_KODU;na=$FALESNA_VERZE;snimek=$snimek",
            c.db.udalostQueries.posledniTypu(TypUdalosti.MIGRACE).executeAsOne().detail,
        )
        // R5: značka vynulovaná po úspěšné kontrole
        assertEquals("0", c.db.konfiguraceQueries.nastaveni(ZalozeniDb.KONTROLA_PO_MIGRACI).executeAsOne())
        val sn = platforma.cti(cesta(adresar, snimek))
        assertEquals(VERZE_KODU, userVersionZHlavicky(sn))
        assertTrue(platforma.vypis(adresar).none { it.endsWith(".tmp") })
        // snímek je čitelná DB se stejnou evidencí jako zdroj
        CteciDb(platforma.uloziste(adresar).otevriJenProCteni(s.snimek(VERZE_KODU, 1))).use { cdb ->
            assertEquals(VERZE_KODU, cdb.userVersion())
            assertEquals(1, cdb.otiskObsahu().split("trzba=1/1").size - 1)
        }
        assertTrue(pred.isNotEmpty())
    }

    /**
     * Kontrolor (docs/16 kap. 8): obsah tabulek evidence (vč. `data_xml`) má po migraci stejný SHA-256 jako
     * před ní; jediná změna je nový řádek `udalost(MIGRACE)`.
     */
    @Test
    fun migraceNemeniEvidenci() = sCore { adresar ->
        var pred = ""
        pripravDb(adresar) { t ->
            t.certifikat()
            val id = t.trzba()
            t.polozka(id)
            t.potvrd(id)
            val id2 = t.trzba()
            t.polozka(id2)
            val pokus = t.pokus(id2)
            t.varovani(pokus)
            // ukončený pokus: PROBIHA by krok 8 (obnova po pádu) legitimně změnil
            t.ukonci(pokus, StavPokusu.NEDORUCENO, t.vychoziDuvod(StavPokusu.NEDORUCENO))
            t.rezervace()
            t.udalost(TypUdalosti.RESTART_RADY)
            // fáze 4 (docs/35 kap. 3.8): vydání, uzávěrka a export roku bez čísel (obnova)
            t.db.vydanaUctenkaQueries.vlozit(id, 1, KanalUctenky.DISPLEJ, t.cas, null)
            t.db.vydanaUctenkaQueries.vlozit(id, 2, KanalUctenky.PDF, t.cas, null)
            t.db.uzaverkaQueries.vlozit(
                t.cas, 0, id, t.cas, t.cas, 1, 0, 10_000, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, null, 0, 10_000, 1,
            )
            t.db.exportQueries.vlozit(STARSI.toLong(), 1, id2, 0, 0, 0, t.cas)
            t.sql("UPDATE export_dat SET otisk_sha256 = '${"0a".repeat(32)}'")
            pred = otiskEvidence(t)
        }
        val c = Otevirac(adresar).ok(haky = falesna)
        val t = TestDb(c.driver, EetEnvironment.PLAYGROUND)
        assertEquals(pred, otiskEvidence(t))
        assertEquals(1L, t.pocet("udalost", "typ = 'MIGRACE'"))
        assertTrue(t.tabulka("trzba").contains("v4:Data"), "data_xml chybí v otisku")
    }

    private fun otiskEvidence(t: TestDb): String {
        val obsah = EVIDENCE.map { "$it:" + t.tabulka(it) } + ("udalost:" + t.radek("udalost", "typ <> 'MIGRACE'"))
        check(obsah.none { it.endsWith(":") }) { "prázdná tabulka evidence v otisku: $obsah" }
        return Sha256.digest(obsah.joinToString("\n#\n").encodeToByteArray()).joinToString("") {
            (it.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }

    private companion object {
        /** Tabulky evidence (docs/16 kap. 8) kromě `udalost` (ta dostane řádek MIGRACE). */
        val EVIDENCE = listOf(
            "ciselna_rada", "cislo_dokladu", "rezervace_qr", "trzba", "polozka", "pokus_odeslani", "varovani",
            "certifikat", "db_info", "vydana_uctenka", "uzaverka", "export_dat",
        )
    }

    /** Selhání migrace → rollback, `user_version` beze změny, snímek zůstal, `MigraceSelhala`. */
    @Test
    fun selhaniMigrace() = sCore { adresar ->
        pripravDb(adresar)
        val r = Otevirac(adresar).otevri(
            haky = HakyOtevreni(verze = FALESNA_VERZE, migrace = { d, _, _ ->
                d.execute(null, "CREATE TABLE test_v2 (a INTEGER)", 0)
                error("chyba migrace")
            }),
        )
        assertEquals(OtevreniVysledek.MigraceSelhala(VERZE_KODU, FALESNA_VERZE), r)
        assertEquals(VERZE_KODU, userVersionZHlavicky(platforma.cti(cesta(adresar, s.nazev))))
        assertTrue(platforma.existuje(cesta(adresar, s.snimek(VERZE_KODU, 1).nazev)))
        // po opravě (kód původní verze) DB otevře beze změny
        val c = Otevirac(adresar).ok()
        assertEquals(VERZE_KODU, c.driver.userVersion())
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM sqlite_master WHERE name = 'test_v2'"))
    }

    /** Existující cizí snímek (jiná instalace) → nový `-2`; zbylý `.tmp` se smaže (bz S3). */
    @Test
    fun ciziSnimekNeniPouzit() = sCore { adresar ->
        vAdresari { jinde ->
            pripravDb(jinde)
            platforma.zapis(cesta(adresar, s.snimek(VERZE_KODU, 1).nazev), platforma.cti(cesta(jinde, s.nazev)))
        }
        platforma.zapis(cesta(adresar, s.snimekTmp(VERZE_KODU, 2).nazev), byteArrayOf(1, 2, 3))
        val cizi = platforma.cti(cesta(adresar, s.snimek(VERZE_KODU, 1).nazev))
        pripravDb(adresar)
        val c = Otevirac(adresar).ok(haky = falesna)
        assertEquals(
            UpozorneniPriOtevreni.Migrace(VERZE_KODU, FALESNA_VERZE, s.snimek(VERZE_KODU, 2).nazev),
            c.upozorneni.value.single(),
        )
        assertContentEquals(cizi, platforma.cti(cesta(adresar, s.snimek(VERZE_KODU, 1).nazev)))
        assertFalse(platforma.existuje(cesta(adresar, s.snimekTmp(VERZE_KODU, 2).nazev)))
    }

    /** Snímek, který nejde otevřít (trvalá chyba čtení) → nový `-2`. */
    @Test
    fun necitelnySnimekNeniPouzit() = sCore { adresar ->
        platforma.zapis(cesta(adresar, s.snimek(VERZE_KODU, 1).nazev), deterministickeBajty(4096, 7))
        pripravDb(adresar)
        val c = Otevirac(adresar).ok(haky = falesna)
        assertEquals(
            UpozorneniPriOtevreni.Migrace(VERZE_KODU, FALESNA_VERZE, s.snimek(VERZE_KODU, 2).nazev),
            c.upozorneni.value.single(),
        )
    }

    /** Opakovaný háček (Android O5): vyhovující existující snímek se použije znovu. */
    @Test
    fun snimekJeIdempotentni() = sCore { adresar ->
        pripravDb(adresar)
        val u = platforma.uloziste(adresar)
        val d = otevriDb(platforma.tovarna(adresar), parametry())
        try {
            val sn = Snimkovac(u, s) { false }
            assertEquals(s.snimek(VERZE_KODU, 1).nazev, sn.snimek(d, VERZE_KODU).nazev)
            assertEquals(s.snimek(VERZE_KODU, 1).nazev, sn.snimek(d, VERZE_KODU).nazev)
        } finally {
            d.close()
        }
    }

    /** Málo místa → `ChybaIo(13)`, bez snímku i migrace (bz N-g). */
    @Test
    fun maloMista() = sCore { adresar ->
        pripravDb(adresar)
        val o = Otevirac(adresar, upravy = { u ->
            object : UpravySouboruDb by u {
                override fun volneMisto() = 1024L
            }
        })
        assertEquals(OtevreniVysledek.ChybaIo(13), o.otevri(haky = falesna))
        assertEquals(VERZE_KODU, userVersionZHlavicky(platforma.cti(cesta(adresar, s.nazev))))
        assertTrue(platforma.vypis(adresar).none { "pred-migraci" in it })
    }

    /** Značka R5 zůstala (kontrola po migraci neproběhla) → další start kontroluje synchronně a značku nuluje. */
    @Test
    fun znackaR5() = sCore { adresar ->
        pripravDb(adresar) { t -> t.db.konfiguraceQueries.ulozitNastaveni(ZalozeniDb.KONTROLA_PO_MIGRACI, "1") }
        val c = Otevirac(adresar).ok()
        assertEquals("0", c.db.konfiguraceQueries.nastaveni(ZalozeniDb.KONTROLA_PO_MIGRACI).executeAsOne())
    }
}
