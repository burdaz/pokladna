package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.vTransakci
import cz.ok3nko.pokladna.core.export.audit
import cz.ok3nko.pokladna.core.export.cisloV
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Doplněk [MazaniSchemaV2Test]: podmínky triggeru auditu a stráží, které by jinak zakryla jiná podmínka. Každý test
 * porušuje jen jednu (ověřeno mutacemi triggerů).
 */
class MazaniOpravneniTest {
    private val y = 2026
    private val cas = CAS_MAZANI
    private val neplatny = "rocni mazani: neplatny audit"
    private val vse = arrayOf("trzba", "cislo_dokladu", "rezervace_qr", "ciselna_rada", "udalost")

    private fun TestDb.neprojde(rok: Int = y, kdy: Long = cas) =
        odmitne(neplatny, *vse) { TokMazani(this, rok, kdy).opravneni() }

    private fun TestDb.projde(rok: Int = y, kdy: Long = cas) {
        TokMazani(this, rok, kdy).cele()
        assertEquals(0L, pocet("ciselna_rada", "rok = $rok"))
    }

    private fun TestDb.propadleCislo(rok: Int, kdy: Long) =
        db.ciselnaRadaQueries.propadnout(kdy + 60, DuvodPropadnuti.ZRUSENO, rezervaceV(rok, kdy))

    /** Rok běží a nemá tržbu, kterou by zachytila podmínka `dat_trzby` v běžícím roce. */
    @Test
    fun beziciRokBezTrzeb() = poMigraciV1(
        napln = { t ->
            t.propadleCislo(y, zacatekRoku(2027) - DEN)
            t.prijatyProdej(2027)
        },
    ) { t ->
        t.exportRoku(y)
        t.neprojde(kdy = zacatekRoku(2027) - 1)
        t.projde(kdy = zacatekRoku(2027))
    }

    /** V novém roce FS přijala jen doslanou starou tržbu; letošní prodej zatím ne. */
    @Test
    fun prijataJenDoslanaStaraTrzba() = poMigraciV1(
        napln = { t ->
            t.celyRok(y)
            val stara = t.prodejV(y, zacatekRoku(2027) - 60)
            val letosni = t.prodejV(2027, zacatekRoku(2027) + DEN)
            t.potvrdV(stara, cas)
            t.ukonci(t.pokus(letosni), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
        },
    ) { t ->
        t.exportRoku(y)
        t.neprojde()
        t.prijatyProdej(2027, den = 20)
        t.projde()
    }

    /** QR propadlá po restartu řady, kterou nikdo nezaplatil, mazání nebrání. */
    @Test
    fun nezaplacenaQrPoRestartuNevadi() = poMigraciV1(
        napln = { t ->
            t.celyRok(y)
            val p = t.rezervaceV(y, zacatekRoku(2027) - 600)
            t.audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
            t.audit(TypUdalosti.RESTART_RADY, "situace=${"a".repeat(16)};duvod=TEST")
            t.db.ciselnaRadaQueries.propadnout(zacatekRoku(2027) - 500, DuvodPropadnuti.NEDOKONCENO, p)
            t.prijatyProdej(2027)
        },
    ) { t ->
        t.exportRoku(y)
        t.projde()
    }

    /** Ověřený export jiného roku se stejnými počty nestačí. */
    @Test
    fun exportJinehoRokuSeStejnymiPocty() = poMigraciV1(
        napln = { t ->
            t.potvrdV(t.prodejV(y, zacatekRoku(2027) - DEN), zacatekRoku(2027) - DEN)
            t.prijatyProdej(2027)
        },
    ) { t ->
        t.bezTriggeru("export_dat_vznik") { t.exportRoku(2027) }
        t.neprojde()
        t.exportRoku(y)
        t.projde()
    }

    // --- závěrečný audit ---

    /** Export roku 2026 s počtem tržeb o jednu nižším (vznikne jen mimo trigger). */
    private fun TestDb.exportOTrzbuMene(overeny: Boolean) {
        bezTriggeru("export_dat_vznik") {
            sql(
                "INSERT INTO export_dat (rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, " +
                    "vytvoreno) SELECT $y, 1, ${maxId("trzba")}, ${maxId("udalost")}, " +
                    "(SELECT count(*) FROM trzba WHERE ${vRoce(y)}) - 1, " +
                    "(SELECT count(*) FROM cislo_dokladu WHERE rok = $y), $cas",
            )
        }
        val id = maxId("export_dat")
        db.exportQueries.doplnitOtisk("0c".repeat(32), id)
        if (overeny) db.exportQueries.overit(cas, id)
    }

    private fun TestDb.hotovoNeprojde(detail: String, pred: (TestDb) -> Unit = {}) = odmitne(neplatny, *vse) {
        vTransakci(d) {
            val tok = TokMazani(this, y, cas)
            tok.doHotovo()
            pred(this)
            tok.hotovo(detail)
        }
    }

    /** Počty smí vzít jen z ověřeného exportu, který nezastaral obnovou. */
    @Test
    fun hotovoPodleNeplatnehoExportu() {
        for (overeny in listOf(false, true)) {
            poMigraciV1(napln = { it.dvaRoky() }) { t ->
                t.exportOTrzbuMene(overeny)
                if (overeny) t.audit(TypUdalosti.OBNOVA_ZALOHY, "test", cas)
                t.exportRoku(y)
                val spravne = t.hotovoText(y)
                assertEquals("hotovo;rok=2026;trzeb=6;cisel=8;rady=0:8", spravne)
                t.hotovoNeprojde(spravne.replace("trzeb=6", "trzeb=5"))
                t.projde()
            }
        }
    }

    /** Export roku 2027 založený před smazáním roku 2026 nesmí dodat počty ani závěrečnému auditu. */
    @Test
    fun hotovoPodleExportuPredMazanim() = poMigraciV1(
        napln = { t ->
            t.celyRok(y)
            t.celyRok(2027)
            t.prijatyProdej(2028)
        },
    ) { t ->
        val kdy = zacatekRoku(2028) + 30 * DEN
        t.exportRoku(y)
        // export 2027 s jiným počtem tržeb, než jaký v roce je
        t.bezTriggeru("export_dat_vznik") {
            t.sql(
                "INSERT INTO export_dat (rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, " +
                    "vytvoreno) VALUES (2027, 1, 1, 1, 5, 8, $kdy)",
            )
        }
        t.db.exportQueries.doplnitOtisk("0d".repeat(32), t.maxId("export_dat"))
        t.db.exportQueries.overit(kdy, t.maxId("export_dat"))
        t.projde(kdy = kdy)
        t.exportRoku(2027)
        val spravne = t.hotovoText(2027)
        assertEquals("hotovo;rok=2027;trzeb=6;cisel=8;rady=0:8", spravne)
        t.odmitne(neplatny, *vse) {
            vTransakci(t.d) {
                val tok = TokMazani(t, 2027, kdy)
                tok.doHotovo()
                tok.hotovo(spravne.replace("trzeb=6", "trzeb=5"))
            }
        }
        t.projde(rok = 2027, kdy = kdy)
    }

    /** Znak NUL za správným textem a oprávnění pod jiným typem události. */
    @Test
    fun hotovoSNulAPoJinemTypu() = poMigraciV1(napln = { it.dvaRoky() }) { t ->
        t.exportRoku(y)
        val spravne = t.hotovoText(y)
        t.odmitne(neplatny, *vse) {
            vTransakci(t.d) {
                TokMazani(t, y, cas).doHotovo()
                val hodnoty = "$cas, 'ROCNI_MAZANI', '$spravne' || char(0) || 'x'"
                t.sql("INSERT INTO udalost (cas, typ, detail) VALUES ($hodnoty)")
            }
        }
        t.hotovoNeprojde(spravne) { it.audit(TypUdalosti.MIGRACE, it.opravneniText(y), cas) }
        t.projde()
    }

    // --- stráže ---

    /** Text oprávnění pod jiným typem události nic smazat nedovolí. */
    @Test
    fun opravneniPodJinymTypem() = poMigraciV1(napln = { it.dvaRoky() }) { t ->
        t.exportRoku(y)
        val tok = TokMazani(t, y, cas)
        t.audit(TypUdalosti.MIGRACE, t.opravneniText(y), cas)
        val potvrzena = "SELECT min(id) FROM trzba WHERE typ = 'STORNO' AND ${vRoce(y)}"
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = ($potvrzena)", *vse)
        t.odmitne("rezervaci nelze smazat", *vse) { tok.smazRezervace() }
        val zrusene = "SELECT min(porad_cis) FROM cislo_dokladu WHERE rok = $y AND stav = 'PROPADLO'"
        t.odmitneSql("cislo nelze smazat", "DELETE FROM cislo_dokladu WHERE porad_cis = ($zrusene)", *vse)
        t.odmitne("radu nelze smazat", *vse) {
            vTransakci(t.d) {
                tok.doHotovo()
                t.audit(TypUdalosti.MIGRACE, t.hotovoText(y), cas)
                tok.smazRady()
            }
        }
        t.projde()
    }

    /** Potvrzená tržba bez vazeb, vyřízená rezervace a propadlé číslo roku [rok], každé samostatně. */
    private fun TestDb.nejdeJednotlive(rok: Int) {
        val trzba = "SELECT min(id) FROM trzba WHERE typ = 'STORNO' AND stav_eet = 'POTVRZENA' AND ${vRoce(rok)}"
        odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = ($trzba)", *vse)
        val propadle = "SELECT min(porad_cis) FROM cislo_dokladu WHERE rok = $rok AND stav = 'PROPADLO'"
        odmitneSql("rezervaci nelze smazat", "DELETE FROM rezervace_qr WHERE porad_cis = ($propadle)", *vse)
        odmitneSql("cislo nelze smazat", "DELETE FROM cislo_dokladu WHERE porad_cis = ($propadle)", *vse)
    }

    /** Oprávnění roku 2026 nedovolí smazat řádek roku 2027 a po dalším záznamu už ani řádek roku 2026. */
    @Test
    fun jinyRokAStareOpravneni() = poMigraciV1(
        napln = { t ->
            t.celyRok(y)
            t.celyRok(2027)
            t.prijatyProdej(2028)
        },
    ) { t ->
        val kdy = zacatekRoku(2028) + 30 * DEN
        t.exportRoku(y)
        t.bezTriggeru("export_dat_vznik") { t.exportRoku(2027) }
        TokMazani(t, y, kdy).opravneni()
        t.nejdeJednotlive(2027)
        t.audit(TypUdalosti.MIGRACE, "x", kdy)
        t.nejdeJednotlive(y)
        t.projde(kdy = kdy)
    }

    /** Ověřený export jiného roku tržby ani řadu mazaného roku neuvolní (podvržený audit bez triggeru). */
    @Test
    fun strazeChtejiExportTehozRoku() = poMigraciV1(napln = { it.dvaRoky() }) { t ->
        t.bezTriggeru("export_dat_vznik") { t.exportRoku(2027) }
        t.bezTriggeru("udalost_rocni_mazani") {
            t.audit(TypUdalosti.ROCNI_MAZANI, t.opravneniText(y), cas)
            val trzba = "SELECT min(id) FROM trzba WHERE typ = 'STORNO' AND ${vRoce(y)}"
            t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = ($trzba)", *vse)
            t.audit(TypUdalosti.ROCNI_MAZANI, "hotovo;rok=$y;trzeb=6;cisel=8;rady=0:8", cas)
            t.odmitneSql("radu nelze smazat", "DELETE FROM ciselna_rada WHERE rok = $y", *vse)
        }
    }

    /** Po smazání roku nevznikne řada jeho ani staršího roku, pozdější ano. */
    @Test
    fun radaStarsihoRoku() = poMigraciV1(
        napln = { t ->
            t.celyRok(2027)
            t.prijatyProdej(2028)
        },
    ) { t ->
        t.exportRoku(2027)
        t.projde(rok = 2027, kdy = zacatekRoku(2028) + 30 * DEN)
        for (rok in listOf(2026, 2027)) t.odmitne("rok byl smazan", "ciselna_rada") { t.rada(rok) }
        t.cisloV(2029, zacatekRoku(2029) + DEN, UcelCisla.HOTOVE)
        assertEquals(1L, t.pocet("ciselna_rada", "rok = 2029"))
    }
}
