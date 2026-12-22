package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pouzij
import cz.ok3nko.pokladna.core.db.vAdresari
import cz.ok3nko.pokladna.core.db.vTransakci
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * Měření migrace v1 → v2 a ročního mazání (docs/48 kap. 12; cíl 15 s pro 50 000 tržeb na Androidu 12). Mazaný i
 * následující rok mají stejně tržeb. Opt-in: JVM `POKLADNA_MERENI=1 … --tests '*MereniMazani*'`, iOS
 * `SIMCTL_CHILD_POKLADNA_MERENI=1`, Android `-Pandroid.testInstrumentationRunnerArguments.mereni=1`.
 */
class MereniMazaniTest {
    @Test
    fun mereni() {
        if (!platforma.mereni) {
            println("MereniMazani PŘESKOČENO (opt-in)")
            return
        }
        for (trzeb in listOf(10_000, 50_000)) vAdresari { adresar -> zmer(adresar, trzeb) }
    }

    private fun zmer(adresar: String, trzeb: Int) {
        val p = parametry(EetEnvironment.PRODUKCE)
        val soubor = cesta(adresar, p.soubor.nazev)
        val priprava = TimeSource.Monotonic.markNow()
        zalozV1(adresar, p) { t ->
            t.pokladna()
            vTransakci(t.d) {
                val starsi = t.rok(2026, trzeb)
                t.rok(2027, trzeb)
                // 20 storen z nového roku k prodejům mazaného (převod N11)
                for (i in 1..20) t.potvrdV(t.stornoV(starsi - i, -100, 2027, zacatekRoku(2027) + 300 * DEN), CAS)
                t.prijatyProdej(2027, den = 301)
            }
        }
        val tPriprava = priprava.elapsedNow()
        val velikost = platforma.cti(soubor).size

        val m = TimeSource.Monotonic.markNow()
        val d = otevriSMigraci(adresar, p)
        val tMigrace = m.elapsedNow()
        d.pouzij {
            val t = TestDb(d, EetEnvironment.PRODUKCE)
            t.exportRoku(2026)
            val smazat = t.pocet("trzba", vRoce(2026))
            val tok = TokMazani(t, 2026, CAS)
            val kroky = mutableListOf<Pair<String, Duration>>()
            fun krok(nazev: String, blok: () -> Unit) {
                val z = TimeSource.Monotonic.markNow()
                blok()
                kroky += nazev to z.elapsedNow()
            }
            krok("celkem s COMMIT") {
                vTransakci(d) {
                    krok("oprávnění") { tok.opravneni() }
                    krok("N11") { tok.prevedStorna() }
                    krok("rezervace") { tok.smazRezervace() }
                    krok("tržby") { tok.smazTrzby() }
                    krok("čísla") { tok.smazCisla() }
                    krok("hotovo") { tok.hotovo() }
                    krok("řady") { tok.smazRady() }
                }
            }
            assertEquals(0L, t.pocet("cislo_dokladu", "rok = 2026"))
            println(
                "MereniMazani ${platforma.nazev}: příprava $tPriprava, DB ${velikost / 1024} KiB, tržeb $smazat " +
                    "z ${smazat + t.pocet("trzba")}; otevření s migrací a snímkem $tMigrace; mazání " +
                    kroky.joinToString { (n, c) -> "$n $c" } +
                    "; volných stránek ${d.dotazLong("PRAGMA freelist_count")} z ${d.dotazLong("PRAGMA page_count")}",
            )
        }
    }

    /**
     * Rok podle složení stánku: 30 % QR, 3 položky na tržbu, 5 % s neúspěšným pokusem, 2 % s varováním, 10 % s vydanou
     * účtenkou, 1 % storen a 1 % zrušených QR. Vrací id posledního prodeje.
     */
    private fun TestDb.rok(rok: Int, trzeb: Int): Long {
        var c = zacatekRoku(rok) + DEN
        val krok = 280 * DEN / trzeb
        var prodej = 0L
        repeat(trzeb) { i ->
            c += krok
            if (i % 100 == 99) {
                db.ciselnaRadaQueries.propadnout(c, DuvodPropadnuti.ZRUSENO, rezervaceV(rok, c - 1))
                potvrdV(stornoV(prodej, -100, rok, c), c + 3)
            } else {
                prodej = if (i % 10 < 3) qrProdejV(rok, c, c + 60).second else prodejV(rok, c)
                for (n in 1L..3L) polozka(prodej, n)
                if (i % 20 == 0) ukonci(pokus(prodej), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
                potvrdV(prodej, c + 63)
                if (i % 50 == 0) varovani(maxId("pokus_odeslani"))
                if (i % 10 == 5) db.vydanaUctenkaQueries.vlozit(prodej, 1, KanalUctenky.DISPLEJ, c, null)
            }
        }
        return prodej
    }

    private companion object {
        val CAS = zacatekRoku(2027) + 310 * DEN
    }
}
