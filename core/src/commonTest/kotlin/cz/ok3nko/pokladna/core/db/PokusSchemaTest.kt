package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlin.test.Test
import kotlin.test.assertEquals

/** `pokus_odeslani`, `varovani` (docs/16 kap. 4.3, 5.1, 5.4; R24, R27, D2, D5–D7, D10). */
class PokusSchemaTest {

    private val chk = "CHECK constraint failed"
    private val vznik = "pokus vznika jen jako PROBIHA k cekajici trzbe"
    private val prvni = "prvni_zaslani neodpovida historii pokusu"
    private val vysl = "vysledek pokusu je nekonzistentni"
    private val cert = "pokus jen s aktivnim certifikatem platnym po odeslani"

    @Test
    fun checkVzniku() = sDb { t ->
        val tr = t.trzba()
        t.odmitneSql(
            chk,
            t.insert("pokus_odeslani", t.pokusRadek(tr) + ("uuid_zpravy" to "'kratke'")),
            "pokus_odeslani",
        )
        // S1/R27: pri_blokaci jen u prvního pokusu z prodeje
        t.odmitneSql(
            chk,
            t.insert("pokus_odeslani", t.pokusRadek(tr) + ("pri_blokaci" to "1") + ("spoustec" to "'SIT'")),
            "pokus_odeslani",
        )
        t.odmitneSql(chk, t.insert("pokus_odeslani", t.pokusRadek(tr) + ("pri_blokaci" to "2")), "pokus_odeslani")
        val p = t.pokus(tr, priBlokaci = true)
        t.prerus(p)
        t.odmitneSql(chk, t.insert("pokus_odeslani", t.pokusRadek(tr) + ("pri_blokaci" to "1")), "pokus_odeslani")
        t.odmitneSql(
            "UNIQUE constraint failed",
            t.insert(
                "pokus_odeslani",
                t.pokusRadek(tr) + ("uuid_zpravy" to lit(t.uuid(p))),
            ),
            "pokus_odeslani",
        )
        t.pokus(tr, Spoustec.SIT)
        assertEquals(
            listOf("1|1", "0|0"),
            t.d.radky("SELECT prvni_zaslani, pri_blokaci FROM pokus_odeslani ORDER BY id", 2),
        )
    }

    @Test
    fun checkUkonceni() = sDb { t ->
        val tr = t.trzba()
        val p = t.pokus(tr)
        val u = pok(t.uuid(p))
        val pr = "pokus_odeslani"
        t.odmitne(chk, pr) { t.ukonci(p, StavPokusu.DOCASNA_CHYBA, text = "x".repeat(301)) }
        t.odmitne(chk, pr) { t.ukonci(p, StavPokusu.DOCASNA_CHYBA, transactionId = "x".repeat(65)) }
        t.odmitne(chk, pr) { t.ukonci(p, StavPokusu.PRIJATO) }
        t.odmitne(chk, pr) { t.ukonci(p, StavPokusu.PRIJATO, pok = u) }
        t.odmitne(chk, pr) { t.ukonci(p, StavPokusu.ODMITNUTO, pok = u, datPrij = 1) }
        t.odmitne(vysl, pr) { t.ukonci(p, StavPokusu.LOKALNI_CHYBA) }
        t.odmitne(vysl, pr) { t.ukonci(p, StavPokusu.NEPLATNA_ODPOVED) }
        t.odmitneNekterou(listOf(chk, vysl), "UPDATE pokus_odeslani SET stav = 'NEDORUCENO' WHERE id = $p", pr)
        t.odmitneSql(chk, "UPDATE pokus_odeslani SET ukonceno = 1 WHERE id = $p", pr)
        t.odmitneSql(chk, "UPDATE pokus_odeslani SET test = 2 WHERE id = $p", pr)
        t.odmitneSql(chk, "UPDATE pokus_odeslani SET podpis_overen = 2 WHERE id = $p", pr)
        t.ukonci(
            p,
            StavPokusu.NEPLATNA_ODPOVED,
            DuvodPokusu.POK_NEPLATNY,
            text = "x".repeat(300),
            transactionId = "x".repeat(64),
        )
        val p2 = t.pokus(tr)
        t.ukonci(p2, StavPokusu.PRIJATO, pok = pok(t.uuid(p2)), datPrij = t.cas)
        assertEquals(listOf("NEPLATNA_ODPOVED", "PRIJATO"), t.d.radky("SELECT stav FROM pokus_odeslani ORDER BY id", 1))
    }

    /** D6: pokus vzniká jen jako PROBIHA k CEKA tržbě. */
    @Test
    fun vznikJenProbihaKCekajici() = sDb { t ->
        val tr = t.trzba()
        // důvod konzistentní se stavem, aby odmítla právě stráž vzniku (ne konzistence výsledku)
        for ((s, d) in listOf("PRIJATO" to "NULL", "PRERUSENO" to "NULL", "LOKALNI_CHYBA" to "'PODPIS'")) {
            t.odmitneSql(
                vznik,
                t.insert(
                    "pokus_odeslani",
                    t.pokusRadek(tr) + ("stav" to lit(s)) + ("ukonceno" to "1") + ("duvod" to d),
                ),
                "pokus_odeslani",
            )
        }
        t.odmitneSql(vznik, t.insert("pokus_odeslani", t.pokusRadek(9999)), "pokus_odeslani")
        val odm = t.trzba()
        t.odmitni(odm)
        t.odmitne(vznik, "pokus_odeslani") { t.pokus(odm) }
        val pot = t.trzba()
        t.potvrd(pot)
        t.odmitne(vznik, "pokus_odeslani") { t.pokus(pot) }
        t.znovuZarad(odm)
        t.pokus(odm)
    }

    /** D6, R24: prvni_zaslani = žádný pokus, který mohl opustit zařízení (stav ≠ LOKALNI_CHYBA). */
    @Test
    fun prvniZaslaniPodleHistorie() = sDb { t ->
        val tr = t.trzba()
        val pr = "pokus_odeslani"
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = false)), pr)
        val p1 = t.pokus(tr) // prvni = 1
        t.lokalniChyba(p1, DuvodPokusu.PODPIS)
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = false)), pr)
        val p2 = t.pokus(tr) // po LOKALNI_CHYBA opět prvni = 1
        t.prerus(p2)
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = true)), pr)
        val p3 = t.pokus(tr) // po PRERUSENO prvni = 0
        t.ukonci(p3, StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = true)), pr)
        t.pokus(tr)
        assertEquals(listOf("1", "1", "0", "0"), t.d.radky("SELECT prvni_zaslani FROM pokus_odeslani ORDER BY id", 1))

        val tr2 = t.trzba()
        val q = t.pokus(tr2)
        t.ukonci(q, StavPokusu.NEDORUCENO, DuvodPokusu.SIT)
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr2, prvni = true)), pr)
    }

    @Test
    fun jedenBezici() = sDb { t ->
        val tr = t.trzba()
        t.pokus(tr)
        t.odmitne("UNIQUE constraint failed", "pokus_odeslani") { t.pokus(tr) }
        t.pokus(t.trzba()) // jiná tržba projde
    }

    /** K3, D-b: ukončený pokus je neměnný v každém konečném stavu. */
    @Test
    fun ukoncenyNemenny() = sDb { t ->
        val msg = "ukonceny pokus je nemenny"
        val konecne = StavPokusu.entries.filter { it != StavPokusu.PROBIHA }
        for (s in konecne) {
            val p = t.pokus(t.trzba())
            val duvod = t.vychoziDuvod(s)
            val pok = if (s == StavPokusu.PRIJATO) pok(t.uuid(p)) else null
            t.ukonci(p, s, duvod, pok, if (pok != null) t.cas else null)
            for (sql in listOf("stav = stav", "text = 'x'", "kod_chyby = 1", "ukonceno = ukonceno")) {
                t.odmitneSql(msg, "UPDATE pokus_odeslani SET $sql WHERE id = $p", "pokus_odeslani")
            }
            // labely mění jen PROBIHA
            t.ukonci(p, StavPokusu.DOCASNA_CHYBA)
            t.prerus(p)
            t.lokalniChyba(p, DuvodPokusu.PODPIS)
            assertEquals(s.kod, t.d.dotazString("SELECT stav FROM pokus_odeslani WHERE id = $p"))
        }
    }

    /** D7, D5: hlavička běžícího pokusu je neměnná. */
    @Test
    fun hlavickaNemenna() = sDb { t ->
        val p = t.pokus(t.trzba())
        for (s in listOf(
            "trzba_id",
            "uuid_zpravy",
            "prvni_zaslani",
            "dat_odesl",
            "spoustec",
            "pri_blokaci",
            "certifikat_id",
        )) {
            t.odmitneSql(
                "hlavicka pokusu je nemenna",
                "UPDATE pokus_odeslani SET $s = $s WHERE id = $p",
                "pokus_odeslani",
            )
        }
        for (s in listOf("id", "rowid", "_rowid_", "oid")) {
            t.odmitneSql("id pokusu je nemenne", "UPDATE pokus_odeslani SET $s = 99 WHERE id = $p", "pokus_odeslani")
        }
    }

    @Test
    fun nesmazatelny() = sDb { t ->
        val tr = t.trzba()
        val a = t.pokus(tr)
        t.prerus(a)
        t.pokus(tr)
        t.odmitneSql("pokus nelze smazat", "DELETE FROM pokus_odeslani WHERE id = $a", "pokus_odeslani")
        t.odmitneSql("pokus nelze smazat", "DELETE FROM pokus_odeslani", "pokus_odeslani")
    }

    /** D10, D2: varování je neměnné a nesmazatelné. */
    @Test
    fun varovani() = sDb { t ->
        val tr = t.trzba()
        val p = t.pokus(tr)
        t.ukonci(p, StavPokusu.PRIJATO, pok = pok(t.uuid(p)), datPrij = t.cas)
        t.varovani(p, 1)
        t.varovani(p, 2)
        t.odmitne("UNIQUE constraint failed", "varovani") { t.varovani(p, 1) }
        t.odmitneSql(
            "FOREIGN KEY constraint failed",
            "INSERT INTO varovani (pokus_id, poradi, kod, text) VALUES (9999, 1, 1, 'x')",
            "varovani",
        )
        for (sql in listOf("text = text", "kod = 2", "poradi = 3", "pokus_id = pokus_id", "rowid = 99")) {
            t.odmitneSql("varovani je nemenne", "UPDATE varovani SET $sql", "varovani")
        }
        t.odmitneSql("varovani nelze smazat", "DELETE FROM varovani WHERE poradi = 1", "varovani")
        t.odmitneSql("varovani nelze smazat", "DELETE FROM varovani", "varovani")
    }

    /**
     * D6, R24 (tester): po každém stavu, kterým zpráva mohla opustit zařízení (vše kromě
     * LOKALNI_CHYBA), je další pokus `prvni_zaslani = 0` a hodnota 1 se odmítne.
     */
    @Test
    fun prvniPoKazdemOdeslanemStavu() = sDb { t ->
        val pr = "pokus_odeslani"
        for (s in StavPokusu.entries.filter { it != StavPokusu.PROBIHA && it != StavPokusu.LOKALNI_CHYBA }) {
            val tr = t.trzba()
            val p = t.pokus(tr)
            val duvod = t.vychoziDuvod(s)
            val pok = if (s == StavPokusu.PRIJATO) pok(t.uuid(p)) else null
            t.ukonci(p, s, duvod, pok, if (pok != null) t.cas else null)
            t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = true)), pr)
            t.vloz(pr, t.pokusRadek(tr, prvni = false))
            assertEquals(
                listOf("1", "0"),
                t.d.radky("SELECT prvni_zaslani FROM $pr WHERE trzba_id = $tr ORDER BY id", 1),
                s.kod,
            )
        }
    }

    /** D6: víc LOKALNI_CHYBA za sebou → stále první; LOKALNI_CHYBA po odeslaném pokusu → už ne první. */
    @Test
    fun prvniPoOpakovaneLokalniChybe() = sDb { t ->
        val tr = t.trzba()
        val pr = "pokus_odeslani"
        for (dv in listOf(DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY, DuvodPokusu.PODPIS, DuvodPokusu.SESTAVENI)) {
            t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = false)), pr)
            t.vloz(pr, t.pokusRadek(tr, prvni = true))
            t.lokalniChyba(t.maxId(pr), dv)
        }
        t.vloz(pr, t.pokusRadek(tr, prvni = true))
        t.ukonci(t.maxId(pr), StavPokusu.DOCASNA_CHYBA)
        t.vloz(pr, t.pokusRadek(tr, prvni = false))
        t.lokalniChyba(t.maxId(pr), DuvodPokusu.ZASTARALA)
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = true)), pr)
        t.vloz(pr, t.pokusRadek(tr, prvni = false))
        assertEquals(listOf("1", "1", "1", "1", "0", "0"), t.d.radky("SELECT prvni_zaslani FROM $pr ORDER BY id", 1))
    }

    /** D6: historie se počítá jen v rámci jedné tržby. */
    @Test
    fun prvniPodleHistorieTeTrzby() = sDb { t ->
        val a = t.trzba()
        t.prerus(t.pokus(a))
        val b = t.trzba()
        val pr = "pokus_odeslani"
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(b, prvni = false)), pr)
        t.vloz(pr, t.pokusRadek(b, prvni = true))
        assertEquals(1L, t.pocet(pr, "trzba_id = $b AND prvni_zaslani = 1"))
    }

    /**
     * D6 a pokus_jeden_bezici: běžící pokus se počítá jako odeslaný (druhý pokus má `prvni = 0`
     * a zastaví ho až index); NULL a hodnoty mimo 0/1 odmítne stráž nebo CHECK.
     */
    @Test
    fun prvniPriBezicimAMimoRozsah() = sDb { t ->
        val tr = t.trzba()
        t.pokus(tr)
        val pr = "pokus_odeslani"
        t.odmitneSql(prvni, t.insert(pr, t.pokusRadek(tr, prvni = true)), pr)
        t.odmitneSql("UNIQUE constraint failed", t.insert(pr, t.pokusRadek(tr, prvni = false)), pr)
        val tr2 = t.trzba()
        for (h in listOf(
            "NULL",
            "2",
            "-1",
            "'1x'",
        )) {
            t.selze(t.insert(pr, t.pokusRadek(tr2) + ("prvni_zaslani" to h)), pr)
        }
        t.odmitneNekterou(listOf(vznik, vysl), t.insert(pr, t.pokusRadek(tr2) + ("stav" to "NULL")), pr)
        assertEquals(0L, t.pocet(pr, "trzba_id = $tr2"))
    }

    /** Hlavička: pokus s certifikátem; certifikat_id nejde dodatečně doplnit ani změnit. */
    @Test
    fun certifikatPokusuNemenny() = sDb { t ->
        val c = t.certifikat()
        val tr = t.trzba()
        val p = t.pokus(tr)
        t.odmitneSql(
            "hlavicka pokusu je nemenna",
            "UPDATE pokus_odeslani SET certifikat_id = $c WHERE id = $p",
            "pokus_odeslani",
        )
        t.odmitneSql(
            "hlavicka pokusu je nemenna",
            "UPDATE pokus_odeslani SET certifikat_id = NULL WHERE id = $p",
            "pokus_odeslani",
        )
    }

    private data class P(val stav: StavPokusu, val kod: Long?, val duvod: DuvodPokusu?)

    /** Kontrolor bod 3: stav × kod_chyby × duvod (docs/16 kap. 5.2, docs/18 kap. 4). */
    @Test
    fun konzistenceStavuKoduADuvodu() = sDb { t ->
        val pr = "pokus_odeslani"
        val platne = listOf(
            P(StavPokusu.ODMITNUTO, 2L, null),
            P(StavPokusu.ODMITNUTO, 4L, null),
            P(StavPokusu.ODMITNUTO, 6L, null),
            P(StavPokusu.ODMITNUTO, 99L, null),
            P(StavPokusu.ODMITNUTO, null, DuvodPokusu.FAULT_CLIENT),
            P(StavPokusu.DOCASNA_CHYBA, -1L, null),
            P(StavPokusu.DOCASNA_CHYBA, -999L, null),
            P(StavPokusu.DOCASNA_CHYBA, 8L, null),
            P(StavPokusu.DOCASNA_CHYBA, null, DuvodPokusu.FAULT_SERVER),
            P(StavPokusu.NEDORUCENO, null, DuvodPokusu.TIMEOUT),
            P(StavPokusu.NEDORUCENO, null, DuvodPokusu.TELO_PRILIS_VELKE),
            P(StavPokusu.NEPLATNA_ODPOVED, null, DuvodPokusu.STRUKTURA),
            P(StavPokusu.NEPLATNA_ODPOVED, 3L, DuvodPokusu.UUID_NESOUHLASI),
            P(StavPokusu.LOKALNI_CHYBA, null, DuvodPokusu.ZASTARALA),
            P(StavPokusu.LOKALNI_CHYBA, null, DuvodPokusu.SESTAVENI),
            P(StavPokusu.LOKALNI_CHYBA, null, DuvodPokusu.PRED_ODESLANIM),
            P(StavPokusu.NEPLATNA_ODPOVED, null, DuvodPokusu.PODPIS_NEOVEREN),
            P(StavPokusu.PRERUSENO, null, null),
        )
        val neplatne = listOf(
            P(StavPokusu.ODMITNUTO, null, null),
            P(StavPokusu.ODMITNUTO, 0L, null),
            P(StavPokusu.ODMITNUTO, 8L, null),
            P(StavPokusu.ODMITNUTO, -1L, null),
            P(StavPokusu.ODMITNUTO, 3L, DuvodPokusu.FAULT_CLIENT),
            P(StavPokusu.ODMITNUTO, null, DuvodPokusu.FAULT_SERVER),
            P(StavPokusu.ODMITNUTO, 3L, DuvodPokusu.TIMEOUT),
            P(StavPokusu.DOCASNA_CHYBA, null, null),
            P(StavPokusu.DOCASNA_CHYBA, 0L, null),
            P(StavPokusu.DOCASNA_CHYBA, -1000L, null),
            P(StavPokusu.DOCASNA_CHYBA, 7L, null),
            P(StavPokusu.DOCASNA_CHYBA, -1L, DuvodPokusu.FAULT_SERVER),
            P(StavPokusu.DOCASNA_CHYBA, null, DuvodPokusu.FAULT_CLIENT),
            P(StavPokusu.NEDORUCENO, null, null),
            P(StavPokusu.NEDORUCENO, null, DuvodPokusu.PODPIS),
            P(StavPokusu.NEDORUCENO, null, DuvodPokusu.FAULT_SERVER),
            P(StavPokusu.NEPLATNA_ODPOVED, null, null),
            P(StavPokusu.NEPLATNA_ODPOVED, null, DuvodPokusu.TIMEOUT),
            P(StavPokusu.NEPLATNA_ODPOVED, null, DuvodPokusu.ZASTARALA),
            P(StavPokusu.LOKALNI_CHYBA, null, null),
            P(StavPokusu.LOKALNI_CHYBA, null, DuvodPokusu.POK_NEPLATNY),
            P(StavPokusu.LOKALNI_CHYBA, null, DuvodPokusu.SIT),
            P(StavPokusu.PRERUSENO, null, DuvodPokusu.TIMEOUT),
            // O9 [F1]: PRED_ODESLANIM jen u LOKALNI_CHYBA; PODPIS_NEOVEREN jen u NEPLATNA_ODPOVED
            P(StavPokusu.PRERUSENO, null, DuvodPokusu.PRED_ODESLANIM),
            P(StavPokusu.NEDORUCENO, null, DuvodPokusu.PRED_ODESLANIM),
            P(StavPokusu.NEPLATNA_ODPOVED, null, DuvodPokusu.PRED_ODESLANIM),
            P(StavPokusu.LOKALNI_CHYBA, null, DuvodPokusu.PODPIS_NEOVEREN),
            P(StavPokusu.ODMITNUTO, 3L, DuvodPokusu.PODPIS_NEOVEREN),
        )
        for ((stav, kod, duvod) in neplatne) {
            val p = t.pokus(t.trzba())
            t.odmitne(vysl, pr) { t.ukonci(p, stav, duvod, kodChyby = kod) }
        }
        for ((stav, kod, duvod) in platne) {
            val p = t.pokus(t.trzba())
            t.ukonci(p, stav, duvod, kodChyby = kod)
            assertEquals(stav.kod, t.d.dotazString("SELECT stav FROM $pr WHERE id = $p"))
        }
        // PRIJATO a PROBIHA bez důvodu
        val p = t.pokus(t.trzba())
        t.odmitne(vysl, pr) { t.ukonci(p, StavPokusu.PRIJATO, DuvodPokusu.TIMEOUT, pok(t.uuid(p)), t.cas) }
        t.odmitneSql(vysl, "UPDATE $pr SET duvod = 'PODPIS' WHERE id = $p", pr)
        t.odmitne(vysl, pr) { t.lokalniChyba(p, DuvodPokusu.FAULT_SERVER) }
    }

    /** Kontrolor bod 4: certifikat_id je povinné; bod 5: POK pokusu má délku 39. */
    @Test
    fun certifikatPovinnyAPokDelka() = sDb { t ->
        val pr = "pokus_odeslani"
        val tr = t.trzba()
        // stráž certifikátu v pokus_vznik (BEFORE) předběhne NOT NULL i FK (FK bez triggeru: CiziKliceTest)
        t.odmitneNekterou(
            listOf("NOT NULL constraint failed", cert),
            t.insert(pr, t.pokusRadek(tr) + ("certifikat_id" to "NULL")),
            pr,
        )
        t.odmitneNekterou(
            listOf("FOREIGN KEY constraint failed", cert),
            t.insert(pr, t.pokusRadek(tr) + ("certifikat_id" to "9999")),
            pr,
        )
        val p = t.pokus(tr)
        val u = t.uuid(p)
        t.odmitne(chk, pr) { t.ukonci(p, StavPokusu.PRIJATO, pok = pok(u) + "0", datPrij = t.cas) }
        t.odmitne(chk, pr) { t.ukonci(p, StavPokusu.PRIJATO, pok = pok(u).dropLast(1), datPrij = t.cas) }
        t.ukonci(p, StavPokusu.PRIJATO, pok = pok(u), datPrij = t.cas)
        assertEquals(39L, t.d.dotazLong("SELECT length(pok) FROM $pr WHERE id = $p"))
    }
}
