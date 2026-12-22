package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.export.CilExportu
import cz.ok3nko.pokladna.core.export.ExportDb
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Rozdělané čtení evidence, do kterého přijde roční mazání: export bez záznamu a návrh uzávěrky. */
class MazaniCtenariTest {
    private val y = 2026

    private suspend fun overExportBezZaznamu(zapis: suspend PokladnaCore.(CilExportu) -> ExportVysledek<Unit>) {
        // počet čtení DB a bajty bez zásahu; poslední čtení je kontrola zastaralosti
        var cteni = 0
        val cely = SbirkaCile()
        vPokladne { c ->
            (c.export as ExportDb).poCteni = { cteni++ }
            assertIs<ExportVysledek.Ok<Unit>>(c.zapis(cely))
        }
        assertTrue(cteni > 3, "čtení po stránkách: $cteni")
        for (po in 1..cteni) {
            vPokladne { c ->
                val n = c.navrhOk(y)
                val export = c.export as ExportDb
                var volani = 0
                export.poCteni = {
                    if (++volani == po) {
                        export.poCteni = null
                        c.mazani.smaz(n, "$y").ok()
                    }
                }
                val cil = SbirkaCile()
                val v = c.zapis(cil)
                if (po < cteni) {
                    assertEquals(ExportVysledek.Zastaraly, v, "smazání po čtení $po z $cteni")
                    assertEquals(0, cil.zapisu, "nic se nezapsalo ($po)")
                } else {
                    assertIs<ExportVysledek.Ok<Unit>>(v, "smazání po kontrole: soubor je celý")
                    assertEquals(cely.bajty.size, cil.bajty.size)
                }
            }
        }
    }

    private suspend fun vPokladne(blok: suspend (PokladnaCore) -> Unit) {
        val adresar = platforma.novyAdresar()
        val (_, c) = pokladnaSDaty(adresar)
        try {
            blok(c)
        } finally {
            c.zavri()
            platforma.smaz(adresar)
        }
    }

    @Test
    fun neuplnyRocniExport() = sCore { _ -> overExportBezZaznamu { export.zapisRocniNeuplny(y, it) } }

    @Test
    fun prubeznyExport() = sCore { _ ->
        overExportBezZaznamu { export.zapisObdobi(zacatekRoku(y), CAS_MAZANI, it) }
    }

    /** Export uzávěrek čte jediným dotazem a mazání uzávěrky nemění: zůstává stejný. */
    @Test
    fun exportUzaverek() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        c.uzavri(c.navrhUzaverky())
        val n = c.navrhOk(y)
        val pred = SbirkaCile().also { assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisUzaverky(null, null, it)) }
        val export = c.export as ExportDb
        export.poCteni = {
            export.poCteni = null
            c.mazani.smaz(n, "$y").ok()
        }
        val po = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(export.zapisUzaverky(null, null, po))
        assertContentEquals(pred.bajty, po.bajty)
        assertEquals(listOf(y), c.mazani.smazane().ok().map { it.rok })
    }

    // --- uzávěrka ---

    private suspend fun PokladnaCore.navrhUzaverky(): NavrhUzaverky =
        assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(uzaverky.navrh()).hodnota

    private suspend fun PokladnaCore.uzavri(n: NavrhUzaverky): Uzaverka =
        assertIs<UzaverkaVysledek.Ok<Uzaverka>>(uzaverky.uzavri(n, null, null)).hodnota

    /** Rozsah `(po, do]` se smazáním nezmění, součty ano: starý návrh se neuzavře, nový odpovídá zbylým tržbám. */
    @Test
    fun navrhUzaverkyPredMazanim() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val stary = c.navrhUzaverky()
        c.smazRok(y)
        assertEquals(UzaverkaVysledek.Neaktualni, c.uzaverky.uzavri(stary, null, null))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM uzaverka"))
        val novy = c.navrhUzaverky()
        assertEquals(stary.trzbaDo, novy.trzbaDo, "stejný rozsah")
        assertTrue(novy.souhrn.pocetProdeju < stary.souhrn.pocetProdeju)
        assertEquals(novy.souhrn.pocetProdeju, c.uzavri(novy).souhrn.pocetProdeju)
    }

    /** Změna jen propadlých čísel (rok bez tržeb) návrh také zneplatní; potvrzení tržby frontou ne. */
    @Test
    fun propadlaCislaAStavEet() = sCore { a ->
        var ceka = 0L
        val (_, c) = pokladnaSDaty(a) { t ->
            val zrusena = t.rezervaceV(y, zacatekRoku(2027) - DEN)
            t.db.ciselnaRadaQueries.propadnout(zacatekRoku(2027) - DEN + 60, DuvodPropadnuti.ZRUSENO, zrusena)
            ceka = t.prodejV(2027, zacatekRoku(2027) + DEN)
            t.prijatyProdej(2027)
        }
        val stary = c.navrhUzaverky()
        c.smazRok(y)
        assertEquals(UzaverkaVysledek.Neaktualni, c.uzaverky.uzavri(stary, null, null))
        val novy = c.navrhUzaverky()
        TestDb(c.driver, c.prostredi).potvrdV(ceka, CAS_MAZANI)
        assertEquals(novy.souhrn.eetPotvrzeno + 1, c.uzavri(novy).souhrn.eetPotvrzeno)
    }
}
