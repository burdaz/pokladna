@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * docs/29 kap. 5, 10, 13 přes skutečnou frontu a `HlidaniCasuZaklad` (PG, fake odesílač): `odchylka_casu_s` z prvního
 * zaslání, audit `zdroj=FS`, duplicita (opakování se neměří), signály z tržeb, `StavCasu` po T5.
 */
class HlidaniCasuT5Test {
    private val ted = 1_800_000_000L

    @Test
    fun odchylkaVT5AuditPasmaAKotva() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.monotonicVcetneSpanku = true
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(prijatoPg(datPrij = ted - 900))
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        // hodiny o 900 s napřed (kladné znaménko), jen z platného měření prvního zaslání
        assertEquals(900L, c.driver.dotazLong("SELECT odchylka_casu_s FROM pokus_odeslani"))
        val audit = c.udalostiTypu("ODCHYLKA_CASU")
        assertTrue(audit.contains("zdroj=FS;pasmo=KRITICKE;odchylka=900000;nejistota=1000;pokus=1"), "$audit")
        // dat_trzby (= ted) − dat_prij (= ted − 900) > 120 s: hodiny byly při prodeji napřed
        assertTrue(audit.contains("zdroj=TRZBA;pokus=1;napred=900"), "$audit")
        val s = c.cas.value
        assertEquals(PasmoCasu.KRITICKE, s.pasmo)
        assertTrue(s.zivy)
        assertTrue(s.blokujeProdej)
        assertEquals(900L, s.trzbaNapredS)
    }

    /** Duplicita (docs/29 kap. 1.3): opakování s původním `dat_prij` se neměří – žádná kotva, audit pásma ani casFs. */
    @Test
    fun opakovaniSeNemeriAleSignalTrzbyFunguje() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.monotonicVcetneSpanku = true
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(nedoruceno, prijatoPg(datPrij = ted - 1_800)) // původní `dat_prij` o 30 min starší
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("NEDORUCENO|SIT||1", "PRIJATO|||0"), c.pokusy())
        assertNull(c.driver.dotazLong("SELECT odchylka_casu_s FROM pokus_odeslani WHERE stav = 'PRIJATO'"))
        val audit = c.udalostiTypu("ODCHYLKA_CASU")
        assertTrue(audit.none { it.startsWith("zdroj=FS") }, "$audit")
        assertEquals(listOf("zdroj=TRZBA;pokus=2;napred=1800"), audit) // původní dat_prij ≥ skutečný okamžik tržby
        assertEquals(PasmoCasu.NEOVERENO, c.cas.value.pasmo)
        assertEquals(1_800L, c.cas.value.trzbaNapredS)
        // pravidlo 4 nemá zdroj: label datPrijOvereny opakování nepočítá
        assertNull(c.driver.dotazLong("SELECT dat_prij FROM pokus_odeslani WHERE odchylka_casu_s IS NOT NULL"))
    }

    @Test
    fun sHodinamiBezPriznakuSpankuJenPasmoPoslednihoMereni() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1) // monotonicVcetneSpanku = false (výchozí do PR 7)
        f.odesilac.skript(prijatoPg(datPrij = ted - 900))
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val s = c.cas.value
        assertEquals(PasmoCasu.KRITICKE, s.pasmo)
        assertEquals(false, s.zivy)
        assertEquals(false, s.blokujeProdej)
        assertEquals(900L, s.odchylkaS)
    }

    @Test
    fun varovaniFs4A5ZPrijateOdpovedi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val varovani = listOf(Varovani(4, "v4"), Varovani(5, "v5"), Varovani(1, "v1"))
        f.odesilac.skript({ z -> f.odesilac.prijato(z, varovani = varovani).result })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(setOf(4, 5), c.cas.value.varovaniFs)
    }
}
