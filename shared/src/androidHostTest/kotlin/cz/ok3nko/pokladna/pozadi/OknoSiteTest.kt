package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OknoSiteTest {
    private var cas = 1_000_000L
    private val okno = OknoSite({ cas })
    private val p = EetEnvironment.PLAYGROUND

    @Test
    fun prvniZadostSpustiHned() {
        assertEquals(RozhodnutiOkna.Hned, okno.zadost(p))
    }

    @Test
    fun zadostVOkneSeOdloziNaKonecOkna() {
        okno.zadost(p)
        cas += 10_000
        assertEquals(RozhodnutiOkna.Odlozit(20_000), okno.zadost(p))
    }

    @Test
    fun cekajiciJenJedno() {
        okno.zadost(p)
        cas += 5_000
        assertTrue(okno.zadost(p) is RozhodnutiOkna.Odlozit)
        cas += 5_000
        assertEquals(RozhodnutiOkna.Zahodit, okno.zadost(p))
    }

    @Test
    fun poOkneSpustiHned() {
        okno.zadost(p)
        cas += OKNO_SITE_MS
        assertEquals(RozhodnutiOkna.Hned, okno.zadost(p))
    }

    @Test
    fun odlozenaAkceZacinaNoveOkno() {
        okno.zadost(p)
        cas += 10_000
        okno.zadost(p)
        cas += 20_000
        okno.odlozeneSpusteno(p)
        cas += 1_000
        assertEquals(RozhodnutiOkna.Odlozit(29_000), okno.zadost(p))
    }

    @Test
    fun prostrediMajiOknaNezavisle() {
        okno.zadost(p)
        assertEquals(RozhodnutiOkna.Hned, okno.zadost(EetEnvironment.PRODUKCE))
    }
}

class SledovaniSiteTest {
    @Test
    fun startOfflineAPrvniValidaceJeObnoveni() {
        val s = SledovaniSite(dostupnaPriRegistraci = false)
        assertFalse(s.kapacity(maInternet = true, jeValidovana = false))
        assertTrue(s.kapacity(maInternet = true, jeValidovana = true))
    }

    @Test
    fun sitValidovanaPriRegistraciPrvniCallbackIgnoruje() {
        val s = SledovaniSite(dostupnaPriRegistraci = true)
        assertFalse(s.kapacity(maInternet = true, jeValidovana = true))
        assertFalse(s.kapacity(maInternet = true, jeValidovana = true))
    }

    @Test
    fun ztrataAZnovuValidaceJeObnoveni() {
        val s = SledovaniSite(true)
        s.ztrata()
        assertTrue(s.kapacity(true, true))
        assertFalse(s.kapacity(true, true))
    }

    @Test
    fun blokovanaSitNeniDostupna() {
        val s = SledovaniSite(false)
        assertFalse(s.blokovano(true))
        assertFalse(s.kapacity(true, true))
        assertTrue(s.blokovano(false))
    }

    @Test
    fun ztrataValidaceAZnovuJeObnoveni() {
        val s = SledovaniSite(true)
        assertFalse(s.kapacity(true, false))
        assertTrue(s.kapacity(true, true))
    }
}
