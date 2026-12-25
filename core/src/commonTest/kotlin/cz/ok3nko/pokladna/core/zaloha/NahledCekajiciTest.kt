package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Součty a období čekajících tržeb v náhledu celé obnovy (docs/43 kap. 2.8, R11). Vstupem je skutečná záloha evidence,
 * do které prodávala skutečná služba; náhled prochází celou cestou `nacti` (`CteniZdroje`, `NahledSestaveni`).
 */
class NahledCekajiciTest {
    private fun cas(s: String) = assertNotNull(EetFormat.parseDateTime(s), s)

    private suspend fun PokladnaCore.prodej(halere: Long): NovaTrzba =
        prodej.prodejHotove(listOf(pol(cena = halere)), h(halere)).ok()

    /** Prodeje [provoz] od času [zacatek], záloha a náhled v novém telefonu; `null` na platformě bez balení. */
    private suspend fun nahledPo(
        adresar: String,
        zacatek: String,
        provoz: suspend PokladnaCore.(FakeHodiny) -> Unit,
    ): NahledObnovy? {
        val o = Otevirac(adresar)
        o.hodiny.cas = cas(zacatek)
        val c = o.prodejni { t -> vlozCertifikat(t) }
        c.provoz(o.hodiny)
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return null
        val (v, novy) = nactiDoNovehoTelefonu(zip, cas = o.hodiny.cas)
        platforma.smaz(novy)
        return assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v, kodVysledku(v)).hodnota
    }

    private fun assertCekajici(kladne: Long, zaporne: Long, od: String, doo: String, n: NahledObnovy) {
        val c = assertNotNull(n.cekajici)
        assertEquals(listOf(kladne, zaporne, cas(od), cas(doo)), listOf(c.kladne, c.zaporne, c.od, c.doo))
    }

    @Test
    fun kladneAZaporneSeScitajiZvlast() = sCore { a ->
        val n = nahledPo(a, "2027-03-01T10:00:00+01:00") { hodiny ->
            val prvni = prodej(12_340)
            hodiny.cas = cas("2027-03-02T11:00:00+01:00")
            prodej(5_000)
            hodiny.cas = cas("2027-03-04T12:30:00+01:00")
            prodej.storno(prvni.id, h(2_340), ZpusobVraceni.HOTOVE).ok()
        } ?: return@sCore
        assertEquals(3L, n.ceka)
        assertCekajici(17_340, -2_340, "2027-03-01T10:00:00+01:00", "2027-03-04T12:30:00+01:00", n)
    }

    @Test
    fun bezTrzebNeniSoucetAniObdobi() = sCore { a ->
        val n = nahledPo(a, "2027-03-01T10:00:00+01:00") {} ?: return@sCore
        assertEquals(0L, n.ceka)
        assertNull(n.cekajici)
    }

    @Test
    fun jednaTrzbaMaStejnyZacatekIKonec() = sCore { a ->
        val n = nahledPo(a, "2027-03-01T10:00:00+01:00") { prodej(4_500) } ?: return@sCore
        assertEquals(1L, n.ceka)
        assertCekajici(4_500, 0, "2027-03-01T10:00:00+01:00", "2027-03-01T10:00:00+01:00", n)
    }

    @Test
    fun obdobiPresPrelomRoku() = sCore { a ->
        val n = nahledPo(a, "2027-12-31T23:50:00+01:00") { hodiny ->
            prodej(1_000)
            hodiny.cas = cas("2028-01-01T00:10:00+01:00")
            prodej(2_000)
        } ?: return@sCore
        assertEquals(2L, n.ceka)
        assertCekajici(3_000, 0, "2027-12-31T23:50:00+01:00", "2028-01-01T00:10:00+01:00", n)
    }

    /** Fixtura: potvrzená a odmítnutá po 10 000, čekající 10 000 a čekající storno −5 000. */
    @Test
    fun potvrzeneAOdmitnuteSeNepocitaji() = sCore { a ->
        pripravNaplnenou(a)
        val c = Otevirac(a).ok()
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        val (v, novy) = nactiDoNovehoTelefonu(zip ?: return@sCore)
        platforma.smaz(novy)
        val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v).hodnota
        assertEquals(4L, n.pocetTrzeb)
        assertEquals(2L, n.ceka)
        val cekajici = assertNotNull(n.cekajici)
        assertEquals(10_000L to -5_000L, cekajici.kladne to cekajici.zaporne)
        assertFalse("000" in cekajici.toString(), "toString nesmí vypsat částky")
    }
}
