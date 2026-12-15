@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.cas

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Testy z review PR 8: fail-closed start, kontrola spánku s příznakem, log zahození, varování FS, přes frontu. */
class HlidaniCasuRecenzeTest {
    /** Selhání `nactiPriOtevreni` (paměť zůstane výchozí): žádná kotva není „z tohoto běhu“ (O-C8, H9). */
    @Test
    fun bezNactiPriOtevreniJeKotvaCizi() = runTest {
        val hod = FakeHodiny(TED).also {
            it.monotonicVcetneSpanku = true
            it.monotonic = 100_000
        }
        val hl = HlidaniCasuZaklad({ _, _ -> }, null, EetEnvironment.PLAYGROUND, hod)
        val p = prijeti(datPrij = TED - 10, trzbaId = 5)
        hl.poZapisu(p, hl.vyhodnot(p, KontextCasu(null, false)))
        val o = assertNotNull(hl.odhadProKontrolu(TED, 100_000))
        assertFalse(o.kotvaZTohotoBehu)
    }

    /** Selhalo-li načtení při otevření, převezme se potvrzení z DB; existující paměť se nepřepíše. */
    @Test
    fun potvrzeniSePrevezmeZDbKdyzPametChybi() {
        val hl = HlidaniCasuZaklad({ _, _ -> }, null, EetEnvironment.PLAYGROUND)
        val a = PotvrzeniOdchylky(1, TED, 900_000, false)
        hl.prevezmiPotvrzeni(null)
        assertEquals(null, hl.potvrzeni())
        hl.prevezmiPotvrzeni(a)
        assertEquals(a, hl.potvrzeni())
        hl.prevezmiPotvrzeni(a.copy(id = 2))
        assertEquals(a, hl.potvrzeni())
    }

    /**
     * Spotřeba jen v paměti (`prepocitej`) + T5 s dobrým pásmem do hodiny od posledního OK auditu: audit spotřeby
     * se do DB zapíše (anti-flap ho nesmí potlačit); po zabití aplikace a dalším skoku hodin PIN neplatí.
     */
    @Test
    fun spotrebaZPrepocitejSeVT5ZapiseDoDb() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        fun okAudity() = c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;pasmo=OK;") }
        suspend fun pin() {
            val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
            c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        }
        o.mereni(c, napredS = 900)
        pin()
        o.hodiny.skok(-900)
        o.mereni(c, napredS = 0, pokusId = 2, trzbaId = 2) // první audit OK (anti-flap se zapne)
        o.hodiny.skok(900)
        o.mereni(c, napredS = 900, pokusId = 3, trzbaId = 3)
        pin()
        o.hodiny.skok(-900)
        c.hlidaniCasu.prepocitej() // spotřeba jen v paměti
        assertEquals(1, okAudity())
        o.mereni(c, napredS = 0, pokusId = 4, trzbaId = 4) // do hodiny od OK auditu, přesto se zapíše
        assertEquals(2, okAudity())
        c.zavri()
        val c2 = o.core()
        o.hodiny.skok(900)
        o.mereni(c2, napredS = 900, pokusId = 5, trzbaId = 5)
        assertIs<ProdejVysledek.NeverohodnyCas>(c2.prodej.prodejHotove(listOf(pol()), h(4_500)))
    }

    /** Bez příznaku `monotonicVcetneSpanku` se spánek nekontroluje: uspání nedá falešné `mono=NESPOLEHLIVE`. */
    @Test
    fun spanekBezPriznakuNedaFalesnyAudit() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni() // příznak výchozí false (do PR 7)
        o.mereni(c, napredS = 30)
        o.hodiny.spanek(8 * 3_600, monoPocita = false)
        o.mereni(c, napredS = 30, pokusId = 2, trzbaId = 2)
        assertTrue(c.auditTypu("ODCHYLKA_CASU").none { it.contains("mono=NESPOLEHLIVE") })
        assertFalse(c.cas.value.zivy)
    }

    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$tag $message"
        }
    }

    @Test
    fun zahozeniMereniSeLogujeJenDuvod() = sCore { a ->
        val z = Zachyt()
        val o = Otevirac(a, logger = Logger(StaticConfig(Severity.Verbose, listOf(z))))
        val c = o.core(EetEnvironment.PRODUKCE)
        o.mereni(c, napredS = 900, podpis = null)
        assertTrue(z.zaznamy.any { it == "Cas Cas: měření zahozeno, důvod PODPIS" }, "${z.zaznamy}")
        c.stavRady.dokonci()
    }

    @Test
    fun varovaniFsVProdukciJenZOvereneOdpovedi() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core(EetEnvironment.PRODUKCE)
        o.mereni(c, napredS = 0, podpis = null, varovani = setOf(4, 5))
        assertEquals(emptySet(), c.cas.value.varovaniFs)
        o.mereni(c, napredS = 0, podpis = true, varovani = setOf(4), pokusId = 2)
        assertEquals(setOf(4), c.cas.value.varovaniFs)
        c.stavRady.dokonci()
    }

    /** 2a + PIN + spotřeba potvrzení jednou přes skutečnou frontu (`fronta.zpracuj`, T5 včetně `pokus_odeslani`). */
    @Test
    fun odchylkaPinASpotrebaPresSkutecnouFrontu() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.monotonicVcetneSpanku = true
        f.hodiny.cas += 2_000 // fixture tržba (T) je starší než „teď“, takže po opravě hodin nezasáhne pravidlo 3
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(pasivni = true))
        val ted = f.hodiny.cas
        f.odesilac.skript(prijatoPg(datPrij = ted - 900))
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertTrue(c.cas.value.blokujeProdej, "${c.cas.value}")
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, n.duvod)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        // oprava hodin → první prodej zapíše audit spotřeby (jednou); další posun o +15 min znovu blokuje
        f.hodiny.skok(-900)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        f.hodiny.posun(1)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(1, c.auditTypu("ODCHYLKA_CASU").count { it.startsWith("zdroj=FS;pasmo=OK;") })
        f.hodiny.skok(900)
        assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
    }
}
