package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OpravaTrezoru
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.KOD_TREZOR_VADNY
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * docs/32 kap. 3.4, 11.2: `PokladnaCore.opravTrezor` – opětovné čtení pod zámkem, `NeniCo` pro jiné kódy a PG,
 * audit s výsledkem i při selhání, `op=OPRAVA` se nepočítá do K5; další prodej načte trezor znovu.
 */
class OpravaTrezoruTest {
    private val vadny = Trezor.Nedostupny(KOD_TREZOR_VADNY)

    private suspend fun Otevirac.produkce() = prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }

    @Test
    fun opravaOdlozisouborAProdejNacteTrezorZnovu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // prodej běží i s vadným trezorem (K5 až po 72 h)
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=$KOD_TREZOR_VADNY"))
        val cteniPred = o.trezor.cteniStavu
        assertEquals(OpravaTrezoru.Ok, c.opravTrezor())
        assertEquals(1, o.trezor.odlozeno)
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=OK"))
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertTrue(o.trezor.cteniStavu > cteniPred, "další prodej načte trezor znovu")
        // podruhé už není co opravovat (nová čtení nejsou vadná)
        assertEquals(OpravaTrezoru.NeniCo, c.opravTrezor())
        assertEquals(1, o.trezor.odlozeno)
    }

    @Test
    fun selhaniOdlozeniSeAuditujeSVysledkem() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        o.trezor.odlozitUspeje = false
        assertEquals(OpravaTrezoru.Selhalo(KOD_TREZOR_VADNY), c.opravTrezor())
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=OPRAVA;kod=$KOD_TREZOR_VADNY;vysledek=SELHALO"))
        // i opakovaná oprava se auditují (každá je výslovná akce obsluhy)
        assertEquals(OpravaTrezoru.Selhalo(KOD_TREZOR_VADNY), c.opravTrezor())
        assertEquals(2, c.udalosti().count { it.startsWith("TREZOR_NEDOSTUPNY|op=OPRAVA;") })
    }

    @Test
    fun neniCoProJineKodyAPlayground() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        // jiný kód než KOD_TREZOR_VADNY
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        assertEquals(OpravaTrezoru.NeniCo, c.opravTrezor())
        // čitelný trezor
        o.trezor.stavyVysledek = null
        assertEquals(OpravaTrezoru.NeniCo, c.opravTrezor())
        assertEquals(0, o.trezor.odlozeno)
        assertEquals(0, c.udalosti().count { it.contains("op=OPRAVA") })
    }

    /** PLAYGROUND: i s vadným trezorem `NeniCo` a trezor se nevolá. */
    @Test
    fun playgroundNeniCo() = sCore { a ->
        val o = Otevirac(a)
        val pg = o.prodejni(EetEnvironment.PLAYGROUND)
        o.trezor.stavyVysledek = vadny
        val cteni = o.trezor.cteniStavu
        assertEquals(OpravaTrezoru.NeniCo, pg.opravTrezor())
        assertEquals(cteni, o.trezor.cteniStavu)
        assertEquals(0, o.trezor.odlozeno)
    }

    /** K5 počítá podle prefixu operace: opravy (`op=OPRAVA`) mezi chyby čtení (`op=STAVY`) nepatří. */
    @Test
    fun k5NepocitaOpravu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.produkce()
        o.trezor.stavyVysledek = vadny
        o.trezor.odlozitUspeje = false
        repeat(4) { assertEquals(OpravaTrezoru.Selhalo(KOD_TREZOR_VADNY), c.opravTrezor()) }
        val pocet = c.driver.dotazLong(
            "SELECT count(*) FROM udalost WHERE typ = '${TypUdalosti.TREZOR_NEDOSTUPNY}' AND detail LIKE 'op=STAVY;%'",
        )
        assertEquals(0L, pocet)
        o.trezor.odlozitUspeje = true
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // K5 neblokuje: prodej běží
    }
}
