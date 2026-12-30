package cz.ok3nko.pokladna.oznameni

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Kroky povolení oznámení (docs/44 kap. 8). */
class OznameniStavTest {
    private class Fake(var ted: StavOznameni, var nastaveniJde: Boolean = true) : OznameniPlatformy {
        var zadosti = 0
        var nastaveni = 0
        override fun stav() = ted
        override fun zadej() {
            zadosti++
        }

        override fun otevriNastaveni(): Boolean {
            nastaveni++
            return nastaveniJde
        }
    }

    /** iPhone „evidence neběží“ neposílá, texty ji nesmějí slibovat (docs/54 kap. 6). */
    @Test
    fun rozsahOznameniUrcujePlatforma() {
        assertFalse(OznameniStav(Fake(StavOznameni.ZAPNUTA)).jenCekajiciTrzby)
        val iphone = object : OznameniPlatformy by Fake(StavOznameni.ZAPNUTA) {
            override val jenCekajiciTrzby = true
        }
        assertTrue(OznameniStav(iphone).jenCekajiciTrzby)
    }

    @Test
    fun nejdrivVysvetleniPakZadost() {
        val p = Fake(StavOznameni.CHYBI_OPRAVNENI)
        val o = OznameniStav(p)
        o.povolit() // bez dialogu se nežádá
        o.zmenit()
        assertTrue(o.dialog)
        assertEquals(0, p.zadosti)
        o.tedNe()
        assertFalse(o.dialog)
        assertEquals(0, p.zadosti)
        o.zmenit()
        o.povolit()
        o.povolit() // dvojí ťuknutí
        assertEquals(1, p.zadosti)
        p.ted = StavOznameni.ZAPNUTA
        o.poZadosti()
        assertFalse(o.vypnuta || o.odmitnuto)
    }

    /** Odmítnutí přidá cestu do nastavení telefonu; žádost jde zkusit znovu a po zapnutí v telefonu vše zmizí. */
    @Test
    fun odmitnutiAZapnutiVTelefonu() {
        val p = Fake(StavOznameni.CHYBI_OPRAVNENI)
        val o = OznameniStav(p)
        o.zmenit()
        o.povolit()
        o.poZadosti()
        assertTrue(o.odmitnuto && o.vypnuta)
        o.obnov() // ON_RESUME po systémovém dialogu cestu neschová
        assertTrue(o.odmitnuto)
        o.zmenit()
        assertTrue(o.dialog, "žádost jde zopakovat")
        o.tedNe()
        o.otevriNastaveni()
        assertEquals(1, p.nastaveni)
        p.ted = StavOznameni.ZAPNUTA
        o.obnov()
        assertFalse(o.odmitnuto || o.vypnuta)
    }

    /** Android 12 nebo vypnutý kanál: žádost by nepomohla, vede se rovnou do nastavení. */
    @Test
    fun vypnutaVTelefonuVedeDoNastaveni() {
        val p = Fake(StavOznameni.VYPNUTA_V_TELEFONU, nastaveniJde = false)
        val o = OznameniStav(p)
        assertTrue(o.vypnuta)
        o.zmenit()
        assertFalse(o.dialog)
        assertEquals(0, p.zadosti)
        assertEquals(1, p.nastaveni)
        assertTrue(o.nastaveniSelhalo)
        p.nastaveniJde = true
        o.zmenit()
        assertFalse(o.nastaveniSelhalo)
    }

    @Test
    fun nepodporovanoSeNeukazuje() = assertFalse(OznameniStav(Fake(StavOznameni.NEPODPOROVANO)).vypnuta)
}
