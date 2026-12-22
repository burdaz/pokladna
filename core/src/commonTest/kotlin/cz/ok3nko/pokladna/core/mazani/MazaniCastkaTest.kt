package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.export.cisloV
import cz.ok3nko.pokladna.core.export.trzbaV
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.BEZ_OVERENEHO_EXPORTU
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.zaloha.vlozCertifikat
import kotlin.test.Test
import kotlin.test.assertEquals

/** `PrehledMazani.castka`: součet `celk_trzba` právě té množiny, kterou `smaz` smaže (rok podle čísla dokladu). */
class MazaniCastkaTest {
    private val y = 2026
    private val vRoce = zacatekRoku(2026) + 300 * DEN

    private suspend fun PokladnaCore.soucet(): Halere = mazani.prehled(y).ok().castka

    private fun PokladnaCore.soucetTrzeb() = driver.dotazLong("SELECT coalesce(sum(celk_trzba), 0) FROM trzba")!!

    /** QR s číslem 2026 zaplacená v roce 2027 patří do součtu, prodej s číslem 2027 ne. */
    @Test
    fun qrPresSilvestraAnoJinyRokNe() = sCore { a ->
        val (_, c) = pokladnaSDaty(a) { t ->
            t.prijatyProdej(y)
            val (_, id) = t.qrProdejV(y, zacatekRoku(2027) - 60, zaplaceno = zacatekRoku(2027) + 60)
            t.potvrdV(id, zacatekRoku(2027) + 90)
            t.prijatyProdej(2027)
        }
        assertEquals(Halere(20_000), c.soucet())
    }

    /** Storno s číslem roku se odečte; storno z pozdějšího roku k prodeji roku se nezapočítá. */
    @Test
    fun stornoPresRoky() = sCore { a ->
        val (_, c) = pokladnaSDaty(a) { t ->
            val prodej = t.prijatyProdej(y)
            t.potvrdV(t.stornoV(prodej, -3_000, y, vRoce), vRoce)
            t.potvrdV(t.stornoV(prodej, -2_000, 2027, zacatekRoku(2027) + DEN), zacatekRoku(2027) + DEN)
            t.prijatyProdej(2027)
        }
        assertEquals(Halere(7_000), c.soucet())
    }

    /**
     * Kombinovaná platba (REQ 22) je jedna tržba s celou částkou. Když QR nepřišla a zaevidovala se jen převzatá
     * hotovost (docs/50), počítá se jen ta; propadlé číslo tržbu nemá.
     */
    @Test
    fun kombinovanaPlatba() = sCore { a ->
        val (_, c) = pokladnaSDaty(a) { t ->
            val zaplacena = t.kombinovanaRezervace(vRoce)
            t.db.ciselnaRadaQueries.pouzitRezervaci(vRoce + 60, zaplacena)
            t.potvrdV(t.trzbaV(zaplacena, vRoce + 60, celkem = 10_000, hotove = 4_000), vRoce + 90)
            val nezaplacena = t.kombinovanaRezervace(vRoce + 120)
            t.db.ciselnaRadaQueries.propadnout(vRoce + 180, DuvodPropadnuti.ZRUSENO, nezaplacena)
            t.potvrdV(t.prodejV(y, vRoce + 180, celkem = 4_000), vRoce + 200)
            t.prijatyProdej(2027)
        }
        val p = c.mazani.prehled(y).ok()
        assertEquals(listOf(2, 3), listOf(p.pocetTrzeb, p.pocetCisel))
        assertEquals(Halere(14_000), p.castka)
    }

    /** QR na 60 Kč z prodeje za 100 Kč. */
    private fun TestDb.kombinovanaRezervace(cas: Long): String {
        val porad = cisloV(y, cas, UcelCisla.QR, StavCisla.REZERVOVANO)
        db.ciselnaRadaQueries.vlozitRezervaci(porad, 6_000, 10_000)
        db.ciselnaRadaQueries.vlozitRezervacniPolozku(porad, 1, "Položka", 1000, 10_000, 10_000, null)
        return porad
    }

    @Test
    fun rokBezTrzeb() = sCore { a ->
        val (_, c) = pokladnaSDaty(a) { t ->
            vlozCertifikat(t)
            val zrusena = t.rezervaceV(y, zacatekRoku(2027) - DEN)
            t.db.ciselnaRadaQueries.propadnout(zacatekRoku(2027) - DEN + 60, DuvodPropadnuti.ZRUSENO, zrusena)
            t.prijatyProdej(2027)
        }
        assertEquals(Halere(0), c.soucet())
    }

    @Test
    fun shodaSeSkutecneSmazanouMnozinou() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val castka = c.soucet()
        val pred = c.soucetTrzeb()
        c.smazRok(y)
        assertEquals(castka, Halere(pred - c.soucetTrzeb()))
    }

    /** Součet se po návrhu změní jen novým dokladem roku; ten zastará export a nic se nesmaže. */
    @Test
    fun zmenaSoucetuPoNavrhuSeZachyti() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        val t = TestDb(c.driver, c.prostredi)
        t.potvrdV(t.prodejV(y, vRoce), vRoce)
        t.prijatyProdej(2027, den = 20)
        assertEquals(Halere(n.prehled.castka.hodnota + 10_000), c.soucet())
        val pred = c.obsah()
        assertEquals(MazaniVysledek.Odmitnuto(setOf(BEZ_OVERENEHO_EXPORTU)), c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah())
    }
}
