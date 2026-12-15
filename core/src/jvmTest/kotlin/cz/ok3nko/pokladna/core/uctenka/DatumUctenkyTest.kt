package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Datum na účtence = `dat_trzby` v `data_xml` uložené tržby (docs/34 kap. 10, „ke 4“). */
class DatumUctenkyTest {
    private fun overDatum(iso: String, ocekavane: String) = sCore { adresar ->
        val cas = assertNotNull(EetFormat.parseDateTime(iso), iso)
        val o = Otevirac(adresar)
        o.hodiny.cas = cas
        val c = o.prodejni()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val radek = c.driver.radky("SELECT dat_trzby, data_xml FROM trzba", 2).single()
        val (datTrzby, dataXml) = radek.split("|", limit = 2)
        assertEquals(cas, datTrzby.toLong())
        val atribut = dataXml.substringAfter(" dat_trzby=\"").substringBefore("\"")
        assertEquals(iso, atribut, "atribut v uložených Datech")
        assertEquals(atribut, PragueTime.format(cas))
        assertEquals(ocekavane, FormatUctenky.datum(datTrzby.toLong()))
    }

    @Test
    fun zimniCas() = overDatum("2027-01-07T15:32:00+01:00", "7. 1. 2027 15:32")

    @Test
    fun letniCas() = overDatum("2027-07-15T08:05:09+02:00", "15. 7. 2027 08:05")

    @Test
    fun poslediMinutaPredPrechodemNaLetniCas() = overDatum("2027-03-28T01:59:59+01:00", "28. 3. 2027 01:59")

    @Test
    fun prvniMinutaPoPrechoduNaLetniCas() = overDatum("2027-03-28T03:00:00+02:00", "28. 3. 2027 03:00")

    @Test
    fun poPrechoduNaZimniCas() = overDatum("2027-10-31T02:30:00+01:00", "31. 10. 2027 02:30")

    @Test
    fun poslediSekundaRoku() = overDatum("2027-12-31T23:59:59+01:00", "31. 12. 2027 23:59")

    @Test
    fun prvniSekundaRoku() = overDatum("2028-01-01T00:00:00+01:00", "1. 1. 2028 00:00")
}
