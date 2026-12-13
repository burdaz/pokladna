package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Obnova po pádu (krok 8, T8; docs/22 kap. 9, 11 `ObnovaPoPaduTest`) a trvalá `NedokoncenaQr`
 * z DB při každém otevření (ke V4). Data tržby se nemění (CLAUDE.md: `<v4:Data>` se při opakování nemění).
 */
class ObnovaPoPaduTest {
    private val trzbaSloupce =
        "id, prostredi, typ, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, celk_trzba, " +
            "castka_hotove, castka_qr, data_xml, puvodni_trzba_id, stav_eet, pok, dat_prij, dalsi_pokus_po, vytvoreno"

    /** Každý `PROBIHA` → `PRERUSENO` (`ukonceno` = teď, `duvod` NULL) + audit s pokusem a tržbou; ostatní pokusy a tržby beze změny. */
    @Test
    fun prerusenePokusyAuditAData() = sCore { adresar ->
        val bezici = mutableListOf<Pair<Long, Long>>()
        var ukonceny = 0L
        pripravDb(adresar) { t ->
            val t1 = t.trzba(celkem = 12_345)
            val t2 = t.trzba(celkem = 1, hotove = 0, qr = 1)
            val t3 = t.trzba()
            ukonceny = t.pokus(t3)
            t.ukonci(ukonceny, StavPokusu.DOCASNA_CHYBA)
            bezici += t.pokus(t1) to t1
            bezici += t.pokus(t2) to t2
            bezici += t.pokus(t3) to t3
        }
        val trzbyPred = otevriDb(platforma.tovarna(adresar), parametry()).pouzij {
            it.radky("SELECT $trzbaSloupce FROM trzba ORDER BY id", 18)
        }
        val o = Otevirac(adresar)
        o.hodiny.cas = 1_900_000_123L
        val c = o.ok()
        assertEquals(listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PrerusenePokusy(3)), c.upozorneni.value)
        assertEquals(
            bezici.map { (p, _) -> "$p|PRERUSENO|1900000123|∅" },
            c.driver.radky(
                "SELECT id, stav, ukonceno, duvod FROM pokus_odeslani WHERE id IN (${bezici.joinToString {
                    "${it.first}"
                }}) ORDER BY id",
                4,
            ),
        )
        assertEquals(
            listOf("$ukonceny|DOCASNA_CHYBA"),
            c.driver.radky("SELECT id, stav FROM pokus_odeslani WHERE id = $ukonceny", 2),
        )
        assertEquals(
            bezici.map { (p, t) -> "1900000123|pokus=$p;trzba=$t" },
            c.driver.radky("SELECT cas, detail FROM udalost WHERE typ = 'PRERUSENY_POKUS' ORDER BY id", 2),
        )
        assertEquals(
            trzbyPred,
            c.driver.radky("SELECT $trzbaSloupce FROM trzba ORDER BY id", 18),
            "tržby (vč. Data) se změnily",
        )
        // další otevření (po zavření) nic nepřerušuje ani neaudituje znovu
        c.zavri()
        val c2 = o.ok()
        assertEquals(emptyList(), c2.upozorneni.value)
        assertEquals(3L, c2.driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'PRERUSENY_POKUS'"))
        assertEquals(trzbyPred, c2.driver.radky("SELECT $trzbaSloupce FROM trzba ORDER BY id", 18))
    }

    /** Bez běžících pokusů žádné upozornění ani audit. */
    @Test
    fun bezBezicichNic() = sCore { adresar ->
        pripravDb(adresar) { t -> t.potvrd(t.trzba()) }
        val c = Otevirac(adresar).ok()
        assertEquals(emptyList(), c.upozorneni.value)
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'PRERUSENY_POKUS'"))
    }

    /**
     * `NedokoncenaQr` se odvozuje z DB při **každém** `otevri`, i u instance z registru (ke V4): po propadnutí
     * rezervace zmizí, nové číslo bez rezervace (LEFT JOIN) se hlásí s `null` částkami. Trvalé nejde potvrdit.
     */
    @Test
    fun nedokoncenaQrPriKazdemOtevreni() = sCore { adresar ->
        var prvni = ""
        pripravDb(adresar) { t -> prvni = t.rezervace(castkaQr = 2_500, celkem = 4_000) }
        val o = Otevirac(adresar)
        val c = o.ok()
        val qr1 = UpozorneniPriOtevreni.NedokoncenaQr(prvni, 1_800_000_000L, 2_500, 4_000)
        assertEquals(listOf<UpozorneniPriOtevreni>(qr1), c.upozorneni.value)
        c.potvrd(qr1)
        assertEquals(listOf<UpozorneniPriOtevreni>(qr1), c.upozorneni.value, "trvalé nejde potvrdit")
        // rezervace propadne → při dalším otevření (z registru) zmizí
        c.zapis.zapis { ciselnaRadaQueries.propadnout(1_800_000_100L, DuvodPropadnuti.ZRUSENO, prvni) }
        assertTrue(o.ok() === c)
        assertEquals(emptyList(), c.upozorneni.value)
        // nové číslo REZERVOVANO bez rezervace_qr → hlásí se s null částkami
        var bezRezervace = ""
        c.zapis.zapis { bezRezervace = TestDb(c.driver, c.prostredi).cislo(UcelCisla.QR, StavCisla.REZERVOVANO) }
        assertTrue(o.ok() === c)
        assertEquals(
            listOf<UpozorneniPriOtevreni>(
                UpozorneniPriOtevreni.NedokoncenaQr(bezRezervace, 1_800_000_000L, null, null),
            ),
            c.upozorneni.value,
        )
        // jednorázová vedle trvalých zůstávají do potvrd, trvalá se přepočítají
        c.zavri()
        val c2 = o.ok()
        assertEquals(listOf(UpozorneniPriOtevreni.NedokoncenaQr::class), c2.upozorneni.value.map { it::class })
    }
}
