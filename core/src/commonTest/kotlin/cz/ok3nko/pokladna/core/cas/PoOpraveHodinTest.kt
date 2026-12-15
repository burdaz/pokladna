package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/29 kap. 4.4 (O-C8 A): po opravě hodin kotva sama splní pravidlo 3; Q7 bez zápisu; cizí kotva ne. */
class PoOpraveHodinTest {
    private suspend fun PokladnaCore.prodej2(): ProdejVysledek<NovaTrzba> = prodej.prodejHotove(listOf(pol()), h(4_500))

    /** Hodiny +1 h → měření → PIN → prodej v budoucnu; vrací token zpět ke stavu před opravou. */
    private suspend fun Otevirac.hodinyNapredAProdej(c: PokladnaCore, trzbaId: Long = 1) {
        mereni(c, napredS = 3_600, trzbaId = trzbaId)
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, n.duvod)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        c.prodej2().ok() // tržba s časem o hodinu napřed
    }

    @Test
    fun poOpraveHodinKotvaSplniPravidlo3AutomatickyAZapiseAudit() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.hodinyNapredAProdej(c)
        o.hodiny.skok(-3_600) // obsluha hodiny opravila
        c.hlidaniCasu.prepocitej()
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        c.prodej2().ok()
        val audit = c.auditTypu("NEVEROHODNY_CAS").last()
        val vzor = "^potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=\\d+;idT=\\d+;idC=\\d+;zdroj=FS;pokus=1$"
        assertTrue(Regex(vzor).matches(audit), audit)
        // snímek chrání dál: další prodej bez nového zápisu
        val pred = c.auditTypu("NEVEROHODNY_CAS").size
        c.prodej2().ok()
        assertEquals(pred, c.auditTypu("NEVEROHODNY_CAS").size)
    }

    @Test
    fun poRestartuBezKotvyDalSplnenoSnimkem() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.hodinyNapredAProdej(c)
        o.hodiny.skok(-3_600)
        c.prodej2().ok() // automatické potvrzení zapsáno
        c.zavri()
        val c2 = o.core()
        assertEquals(PasmoCasu.NEOVERENO, c2.cas.value.pasmo) // kotva jen v paměti
        c2.prodej2().ok()
    }

    @Test
    fun kotvaZTrzbyPredStartemNesplni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        // tržba id 0 = „před startem“ (max id při startu je 0): obnovená kopie nesmí potvrzovat (H9)
        o.hodinyNapredAProdej(c, trzbaId = 0)
        o.hodiny.skok(-3_600)
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, n.duvod)
        assertNotNull(n.potvrzeni) // PIN jako dnes (P2 A)
        c.prodej.potvrdCasTelefonu(n.potvrzeni!!).ok()
        c.prodej2().ok()
    }

    @Test
    fun hodinyBezAudituAutomatickeSplneniJenVyhodnotiNicNezapise() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.hodinyNapredAProdej(c)
        o.hodiny.skok(-3_600)
        val pred = c.pocetUdalosti()
        val v = withContext(c.zapis.dispatcher) {
            c.zapis.zapisovaTransakce { with(c.prideleniCisla) { hodinyBezAuditu(c.ted()) } }
        }
        assertNull(v)
        assertEquals(pred, c.pocetUdalosti())
    }

    @Test
    fun bezKotvyAHodinyOpraveneJePinPodleP2A() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        c.prodej2().ok()
        o.hodiny.cas -= 86_400
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, n.duvod)
        assertNotNull(n.potvrzeni)
    }

    @Test
    fun odhadVTransakciNikdyNehazi() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 30)
        // bez příznaku spánku `odhad` není (zivy = false), výjimka nehrozí; mono mimo rozsah → null bez výjimky
        assertNull(c.hlidaniCasu.odhadProKontrolu(o.hodiny.cas, -5))
        assertNull(c.hlidaniCasu.odhadProKontrolu(Long.MAX_VALUE, Long.MAX_VALUE))
    }
}
