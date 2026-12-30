package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.FakePlanovac
import cz.ok3nko.pokladna.core.platform.ParametryEet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * docs/56 kap. 3.4: registr vydá otevřenou instanci jen grafu téhož druhu. Instance nese `ParametryEet` toho, kdo ji
 * otevřel, takže zkouška by jinak získala odesílač a ostrý graf by přestal odesílat.
 */
class NesouladEetTest {
    private val nesoulad = OtevreniVysledek.NeocekavanaChyba("NesouladEet")

    private fun sOdesilanim(adresar: String) = Otevirac(adresar)

    private fun bezOdesilani(adresar: String) =
        Otevirac(adresar).also { it.eet = ParametryEet.bezOdesilani(FakePlanovac(), 7) }

    @Test
    fun jadroSOdesilanimZkouskaNedostane() = sCore { a -> overDrzitele(sOdesilanim(a), bezOdesilani(a), true) }

    @Test
    fun jadroBezOdesilaniOstryGrafNedostane() = sCore { a -> overDrzitele(bezOdesilani(a), sOdesilanim(a), false) }

    private suspend fun overDrzitele(drzitel: Otevirac, cizi: Otevirac, odesila: Boolean) {
        val core = drzitel.prodejni()
        assertEquals(odesila, core.maOdesilani)

        // i opakovaně: odmítnutí drží stejného držitele otevřeného a zdravého
        repeat(2) { assertEquals(nesoulad, cizi.otevri()) }
        assertEquals(ZdraviDb.OK, core.zdravi.value)
        core.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(1L, core.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertSame(core, drzitel.ok(), "stejný druh dostane tutéž instanci jako dřív")

        // po zavření jde otevřít opačně; původní druh je teď cizí
        core.zavri()
        val druhe = cizi.ok()
        assertNotSame(core, druhe)
        assertEquals(!odesila, druhe.maOdesilani)
        assertEquals(nesoulad, drzitel.otevri())
        druhe.zavri()

        // a znovu stejně jako na začátku
        val treti = drzitel.ok()
        assertEquals(odesila, treti.maOdesilani)
        assertEquals(1L, treti.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /** Rozhoduje druh, ne konkrétní objekt parametrů: nový graf téhož druhu (jiná instance) DB sdílí. */
    @Test
    fun jineParametryTehozDruhuInstanciSdili() = sCore { a ->
        val zkouska = bezOdesilani(a).ok()
        assertFalse(zkouska.maOdesilani)
        assertSame(zkouska, bezOdesilani(a).ok())
        zkouska.zavri()
        val ostre = sOdesilanim(a).ok()
        assertTrue(ostre.maOdesilani)
        assertSame(ostre, sOdesilanim(a).ok())
    }
}
