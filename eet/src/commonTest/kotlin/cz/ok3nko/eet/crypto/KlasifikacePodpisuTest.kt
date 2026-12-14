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

    private fun fakta(transient: Boolean = false, klicNeexistuje: Boolean = false) =
        KeystoreFakta(transient, klicNeexistuje)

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

    /** Hranice 8–10 číslic a celé tokeny (doplněk testera). */
    @Test
    fun eicZeSubjektuHraniceATokeny() {
        assertEquals("CZ683555118", eicFromSubject("CN=CZ683555118")) // 9 číslic
        assertEquals("CZ12345678", eicFromSubject("CN=CZ12345678,O=x")) // 8 číslic, hned oddělovač
        assertNull(eicFromSubject("CN=1CZ00000019")) // začíná uprostřed čísla
        assertNull(eicFromSubject("CN=ČCZ00000019")) // začíná uprostřed slova (ne-ASCII písmeno)
        assertNull(eicFromSubject("CN=cz00000019")) // jen velké CZ
        assertNull(eicFromSubject("CN=CZ 00000019"))
        assertNull(eicFromSubject(""))
        // první platný token vyhrává, neplatné předchozí (11 číslic, uprostřed slova) se přeskočí
        assertEquals("CZ683555118", eicFromSubject("OU=CZ12345678901, O=ACZ00000019, CN=CZ683555118, SN=CZ00000019"))
    }

    @Test
    fun androidKlicChybiMaPrednostPredDocasnym() {
        // klicNenalezen přebije i transient na 33+ (docs/20 kap. 3.3: pořadí pravidel)
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.android(33, fakta(transient = true), klicNenalezen = true))
        // hranice 32/33 i pro nulová fakta a staré API
        assertEquals(PODPIS, KlasifikacePodpisu.android(32, null, false))
    }

    @Test
    fun iosJenPresneKody() {
        assertEquals(PODPIS, KlasifikacePodpisu.ios(25308, null)) // kladná varianta není errSecInteractionNotAllowed
        assertEquals(PODPIS, KlasifikacePodpisu.ios(-25309, null))
        assertEquals(PODPIS, KlasifikacePodpisu.ios(-25301, null))
        assertEquals(KLIC_CHYBI, KlasifikacePodpisu.ios(-25300, false))
        assertEquals(PODPIS, KlasifikacePodpisu.ios(null, false))
    }
}
