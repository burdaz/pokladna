package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** docs/32 kap. 3.1 [O-8a-2]: PRODUKCE se s trezorem bez `produkcni` neotevře (bez I/O); PG projde. */
class OtevreniNeprodukcniTrezorTest {
    @Test
    fun produkceSNahradouTrezoruSeOdmitne() = sCore { a ->
        val o = Otevirac(a, trezor = FakeTrezor(produkcni = false))
        val v = o.otevri(EetEnvironment.PRODUKCE)
        assertEquals(OtevreniVysledek.NeocekavanaChyba("NeprodukcniTrezor"), v)
        assertTrue(platforma.vypis(a).isEmpty(), "žádný soubor nevznikl")
        assertEquals(0, o.trezor.cteniZnacky, "trezor se nečte")
        assertEquals(0, o.trezor.zapisyZnacky)
    }

    /** Výjimka při čtení příznaku = `false` (obal), `odlozVadnyStav` při výjimce `false`. */
    @Test
    fun obalPrevedeVyjimkuNaFalse() {
        val hazejici = object : ZarizeniTrezor by FakeTrezor(produkcni = true) {
            override val produkcni: Boolean get() = error("tajne")
            override fun odlozVadnyStav(prostredi: EetEnvironment): Boolean = error("tajne")
        }
        val obal = BezpecnyTrezor(hazejici, null)
        assertFalse(obal.produkcni)
        assertFalse(obal.odlozVadnyStav(EetEnvironment.PRODUKCE))
    }

    @Test
    fun playgroundSNahradouProjde() = sCore { a ->
        val o = Otevirac(a, trezor = FakeTrezor(produkcni = false))
        val v = o.otevri(EetEnvironment.PLAYGROUND)
        assertIs<OtevreniVysledek.Ok>(v)
        v.core.zavri()
    }
}
