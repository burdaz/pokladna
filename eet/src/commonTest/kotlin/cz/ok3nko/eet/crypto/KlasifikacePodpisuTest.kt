package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.crypto.DruhChybyPodpisu.KLIC_CHYBI
import cz.ok3nko.eet.crypto.DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY
import cz.ok3nko.eet.crypto.DruhChybyPodpisu.PODPIS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Klasifikace chyb podpisu a bezpečný původ výjimky (docs/20 kap. 3.3, test 6.4). */
class KlasifikacePodpisuTest {

    private fun fakta(transient: Boolean = false, klicNeexistuje: Boolean = false) = KeystoreFakta(transient, klicNeexistuje)

    @Test
    fun android() {
        assertEquals(KLIC_DOCASNE_NEDOSTUPNY, KlasifikacePodpisu.android(33, fakta(transient = true), false))
        assertEquals(KLIC_DOCASNE_NEDOSTUPNY, KlasifikacePodpisu.android(36, fakta(transient = true), false))
        assertEquals(PODPIS, KlasifikacePodpisu.android(32, fakta(transient = true), false))
        assertEquals(PODPIS, KlasifikacePodpisu.android(31, fakta(transient = true), false))
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.android(33, fakta(klicNeexistuje = true), false))
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.android(33, fakta(transient = true, klicNeexistuje = true), false))
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.android(31, null, klicNenalezen = true))
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.android(33, null, klicNenalezen = true))
        assertEquals(PODPIS, KlasifikacePodpisu.android(33, null, false))
        assertEquals(PODPIS, KlasifikacePodpisu.android(33, fakta(), false))
    }

    @Test
    fun ios() {
        assertEquals(KLIC_DOCASNE_NEDOSTUPNY, KlasifikacePodpisu.ios(-25300, chranenaDataNedostupna = true))
        assertEquals(KLIC_DOCASNE_NEDOSTUPNY, KlasifikacePodpisu.ios(null, chranenaDataNedostupna = true))
        assertEquals(KLIC_DOCASNE_NEDOSTUPNY, KlasifikacePodpisu.ios(-25308, null))
        assertEquals(KLIC_DOCASNE_NEDOSTUPNY, KlasifikacePodpisu.ios(-25308, false))
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.ios(-25300, null))
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.ios(-25300, false))
        assertEquals(PODPIS, KlasifikacePodpisu.ios(-50, null))
        assertEquals(PODPIS, KlasifikacePodpisu.ios(0, null))
        assertEquals(PODPIS, KlasifikacePodpisu.ios(null, null))
    }

    private class Retez(m: String, var dalsi: Throwable? = null) : Exception(m) {
        override val cause: Throwable? get() = dalsi
    }

    @Test
    fun puvodMaskaUrovneACyklus() {
        assertEquals("IllegalStateException", PuvodChyby.z(IllegalStateException("TAJNE")))
        val tri = RuntimeException("a", IllegalStateException("b", IllegalArgumentException("c", Exception("d"))))
        assertEquals("RuntimeException<IllegalStateException<IllegalArgumentException", PuvodChyby.z(tri))

        val a = Retez("a")
        val b = Retez("b", a)
        a.dalsi = b
        assertEquals("Retez<Retez<Retez", PuvodChyby.z(a))

        assertEquals("ab_c\$d<e.f", PuvodChyby.maska("a b=_c\$d<e.f!\"'\n‮"))
        assertEquals(120, PuvodChyby.maska("x".repeat(500)).length)
    }

    @Test
    fun vyjimkaPodpisuBezCauseSMaskou() {
        val e = EetPodpisException(PODPIS, -25308, "Selhalo: heslo=TAJNE 123 \"<x>")
        assertNull(e.cause)
        assertEquals("SelhalohesloTAJNE123<x", e.puvod)
        assertTrue(e.message!!.startsWith("Podpis: PODPIS, kód -25308, "), e.message)
        assertTrue(e.message!!.endsWith("SelhalohesloTAJNE123<x"), e.message)
        assertEquals("Podpis: KLIC_CHYBI, kód -, x", EetPodpisException(KLIC_CHYBI, null, "x").message)
    }

    @Test
    fun eicZeSubjektu() {
        assertEquals("CZ00000019", eicFromSubject("CN=CZ00000019, O=Test"))
        assertEquals("CZ00000019", eicFromSubject("CZ00000019"))
        assertEquals("CZ8551015704", eicFromSubject("SERIALNUMBER=1,CN=CZ8551015704"))
        assertNull(eicFromSubject("CN=CZ1234567")) // 7 číslic
        assertNull(eicFromSubject("CN=CZ12345678901")) // 11 číslic: dříve uříznuto na 10
        assertNull(eicFromSubject("CN=XCZ00000019"))
        assertNull(eicFromSubject("CN=CZ١٢٣٤٥٦٧٨")) // arabsko-indické číslice
        assertEquals("CZ00000019", eicFromSubject("O=CZ1, CN=CZ00000019"))
    }
}
