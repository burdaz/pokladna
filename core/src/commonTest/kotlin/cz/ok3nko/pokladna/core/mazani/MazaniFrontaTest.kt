@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.nedoruceno
import cz.ok3nko.pokladna.core.fronta.odmitnuto
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.konfigurace.FakeSpravaKlicu
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.PG_A
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

/** Storno čekající přes roční mazání (N11, docs/48 kap. 15): Data se nemění, obálka zprávy je nová. */
class MazaniFrontaTest {
    /** Rok 2026 celý, storno roku 2027 k prodeji z 2026 (bez pokusu) a poslední přijatý prodej. Vrací id storna. */
    private fun TestDb.sCekajicimStornem(): Long {
        val b = celyRok(2026)
        prijatyProdej(2027)
        val s = stornoV(b, -1_000, 2027, zacatekRoku(2027) + 11 * DEN)
        prijatyProdej(2027, den = 12)
        return s
    }

    private fun PokladnaCore.storno(id: Long) =
        driver.dotazString("SELECT hex(data_xml) || stav_eet FROM trzba WHERE id = $id")!!

    private fun PokladnaCore.pokusyStorna(id: Long): List<List<String>> {
        val sloupce = "uuid_zpravy, prvni_zaslani, stav, dat_odesl"
        return driver.radky("SELECT $sloupce FROM pokus_odeslani WHERE trzba_id = $id ORDER BY id", 4)
            .map { it.split("|") }
    }

    private fun FrontaTest.dataStorna() = odesilac.pripravene.load().map { it.second }.distinct()

    /** Pokus před smazáním zařízení opustil → po smazání `prvni_zaslani = false`, nové UUID a čas, stejná Data. */
    @Test
    fun poPokusuOpakovani() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.cas = CAS_MAZANI
        var id = 0L
        val c = f.otevri(trzeb = 0) { t ->
            id = t.sCekajicimStornem()
            t.ukonci(t.pokus(id), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
        }
        val pred = c.storno(id)
        c.smazRok(2026)
        assertEquals(pred, c.storno(id))
        f.hodiny.posun(3_600)
        f.odesilac.skript(prijatoPg())
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val (prvni, druhy) = c.pokusyStorna(id)
        assertEquals(listOf("0", "PRIJATO"), druhy.subList(1, 3))
        assertNotEquals(prvni[0], druhy[0])
        assertNotEquals(prvni[3], druhy[3])
        assertEquals(listOf(c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = $id")), f.dataStorna())
        assertEquals(1, f.odesilac.pocet, "odešlo jen storno")
    }

    /** Storno, které zařízení ještě neopustilo (bez pokusu, nebo jen lokální chyba), jde jako první zaslání. */
    @Test
    fun bezPokusuPrvniZaslani() = sCore { a ->
        for (lokalni in listOf(false, true)) {
            val adresar = platforma.novyAdresar()
            val f = FrontaTest(adresar)
            f.hodiny.cas = CAS_MAZANI
            var id = 0L
            val c = f.otevri(trzeb = 0) { t ->
                id = t.sCekajicimStornem()
                if (lokalni) t.lokalniChyba(t.pokus(id), DuvodPokusu.PRED_ODESLANIM)
            }
            c.smazRok(2026)
            f.hodiny.posun(3_600)
            f.odesilac.skript(prijatoPg())
            realne { c.fronta.zpracuj(Spoustec.RUCNE) }
            assertEquals(listOf("1", "PRIJATO"), c.pokusyStorna(id).last().subList(1, 3), "$lokalni ($a)")
            c.zavri()
            platforma.smaz(adresar)
        }
    }

    /** Kód 4: tržba čeká a blokace trvá i po smazání; po výměně certifikátu odejde s týmiž Daty. */
    @Test
    fun kod4PresMazani() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.cas = CAS_MAZANI
        var id = 0L
        val c = f.otevri(trzeb = 0) { t -> id = t.sCekajicimStornem() }
        f.odesilac.skript(odmitnuto(4), nedoruceno, prijatoPg())
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(1, f.odesilac.pocet)
        val pred = c.storno(id)
        c.smazRok(2026)
        assertEquals(pred, c.storno(id))
        f.hodiny.posun(3_600)
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(1, f.odesilac.pocet, "blokace trvá")

        val sprava = c.spravaCertifikatu(FakeSpravaKlicu())
        val r = sprava.importuj(PG_A)
        val v = if (r is ImportVysledek.VyzadujePotvrzeni) sprava.importuj(PG_A, r.varovani) else r
        assertIs<ImportVysledek.Aktivovan>(v, "$v")
        repeat(3) {
            f.hodiny.posun(3_600)
            realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        }
        val pokusy = c.pokusyStorna(id)
        assertEquals("PRIJATO", pokusy.last()[2])
        assertEquals(pokusy.size, pokusy.map { it[0] }.distinct().size, "UUID se neopakuje")
        assertEquals(listOf("1") + List(pokusy.size - 1) { "0" }, pokusy.map { it[1] })
        assertEquals(1, f.dataStorna().size, "Data beze změny")
    }
}
